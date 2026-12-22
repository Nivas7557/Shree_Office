package shree.office.engine

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import shree.office.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val GEMINI_TAG = "DirectGeminiChat"
private const val PRIMARY_MODEL = "gemini-2.5-flash"
private const val PRIMARY_TIMEOUT_MS = 45_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L
private const val GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"

// Pure Kotlin / HttpURLConnection streaming client for the direct Gemini REST API (SSE).
// Zero Firebase, zero google-services.json, and zero proprietary Google SDK dependencies.
object DirectGeminiChatService {

    private val json = Json { ignoreUnknownKeys = true }

    private fun isUsableApiKey(raw: String): Boolean {
        val k = raw.trim()
        if (k.isEmpty()) return false
        return k != "YOUR_API_KEY" &&
            k != "GEMINI_API_KEY_DEFAULT_VALUE" &&
            !k.startsWith("REPLACE_WITH", ignoreCase = true)
    }

    // Resolves the API key cleanly from user's in-app Gemini key first, then optional build-time BuildConfig.GEMINI_API_KEY.
    fun resolveApiKey(config: AiConfig): String? {
        val userKey = config.apiKey.trim()
        val isGeminiPresetOrUrl = config.preset == CustomApiPreset.GEMINI ||
            config.apiBaseUrl.contains("generativelanguage.googleapis.com", ignoreCase = true)
        if (isGeminiPresetOrUrl && isUsableApiKey(userKey)) {
            return userKey
        }
        val buildKey = BuildConfig.GEMINI_API_KEY.trim()
        if (isUsableApiKey(buildKey)) {
            return buildKey
        }
        return null
    }

    fun isConfigured(config: AiConfig): Boolean = resolveApiKey(config) != null

    // Normalizes Gemini API models base URL while preserving custom /v1 or /v1beta prefixes if provided
    private fun resolveModelsBaseUrl(config: AiConfig): String {
        val raw = config.apiBaseUrl.trim()
        if (!raw.contains("generativelanguage.googleapis.com", ignoreCase = true)) {
            return GEMINI_API_BASE
        }
        var base = raw.trimEnd('/')
        if (base.contains(":")) base = base.substringBefore(":")
        if (base.contains("/models/")) base = base.substringBefore("/models/") + "/models"
        if (!base.contains("/v1beta") && !base.contains("/v1")) base = "$base/v1beta"
        return if (base.endsWith("/models")) base else "$base/models"
    }

    // Builds ordered failover model chain starting with user's configured model followed by proven defaults
    private fun resolveCandidateModels(config: AiConfig): List<String> {
        val candidate = config.modelId.trim()
            .removePrefix("models/")
            .trim('/')
        val isGeminiTarget = config.preset == CustomApiPreset.GEMINI ||
            config.apiBaseUrl.contains("generativelanguage.googleapis.com", ignoreCase = true)
        val ordered = mutableListOf<String>()
        if (isGeminiTarget && candidate.isNotBlank()) {
            ordered.add(candidate)
        }
        ordered.add("gemini-2.5-flash")
        ordered.add("gemini-2.0-flash")
        ordered.add("gemini-2.5-flash-lite")
        return ordered.distinct()
    }

    private fun isTransientStatus(code: Int, message: String): Boolean {
        if (code == 429 || code == 503 || code == 504) return true
        val lower = message.lowercase()
        return lower.contains("overloaded") ||
            lower.contains("unavailable") ||
            lower.contains("high demand") ||
            lower.contains("resource_exhausted") ||
            lower.contains("quota") ||
            lower.contains("rate limit")
    }

    // Streams multi-turn chat reply deltas via Gemini Developer API v1beta SSE (:streamGenerateContent?alt=sse).
    suspend fun streamChat(
        config: AiConfig,
        systemInstruction: String,
        history: List<AiChatMessage>,
        userMessage: String,
        onDelta: (String) -> Unit
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(config)
            ?: return@withContext Result.failure(
                IllegalStateException(
                    "No Gemini API key configured. Add GEMINI_API_KEY as a build secret or enter your key under Settings → AI Engine → Private API. Offline & Local AI remain available."
                )
            )

        val modelsBase = resolveModelsBaseUrl(config)
        val candidates = resolveCandidateModels(config)
        val sanitizedHistory = history
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .takeLast(8)
            .dropWhile { it.role != AiChatRole.USER }

        val payload = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemInstruction) })
                })
            })
            put("contents", buildJsonArray {
                sanitizedHistory.forEach { msg ->
                    val role = if (msg.role == AiChatRole.USER) "user" else "model"
                    add(buildJsonObject {
                        put("role", role)
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", msg.text.take(2000)) })
                        })
                    })
                }
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", userMessage) })
                    })
                })
            })
        }.toString()

        var lastError: Throwable? = null
        try {
            for ((index, modelName) in candidates.withIndex()) {
                currentCoroutineContext().ensureActive()
                val timeoutMs = if (index == 0) PRIMARY_TIMEOUT_MS else FALLBACK_TIMEOUT_MS
                val attempt = runCatching {
                    withTimeout(timeoutMs) {
                        val streamed = executeStreamRequest(modelsBase, apiKey, modelName, payload, onDelta)
                        if (streamed.isNotBlank()) streamed
                        else executeNonStreamFallback(modelsBase, apiKey, modelName, payload, onDelta)
                    }
                }
                if (attempt.isSuccess) {
                    val text = attempt.getOrThrow()
                    if (text.isNotBlank()) {
                        return@withContext Result.success(text to modelName)
                    }
                    lastError = IllegalStateException("Gemini ($modelName) returned an empty response.")
                    continue
                }

                val err = attempt.exceptionOrNull()!!
                if (err is CancellationException && err !is TimeoutCancellationException) throw err
                currentCoroutineContext().ensureActive()
                lastError = err

                // Stop retrying immediately if API key is unauthorized
                if (err is UnauthorizedGeminiException) {
                    return@withContext Result.failure(err)
                }

                // Failover on timeouts, network drops, transient 429/503, or unsupported/404 model IDs
                val shouldTryNext = err is TimeoutCancellationException ||
                    err is TransientGeminiHttpException ||
                    err is ModelNotFoundGeminiException ||
                    err is java.io.IOException
                if (!shouldTryNext) {
                    return@withContext Result.failure(err)
                }
                Log.w(GEMINI_TAG, "Model ($modelName) failed (${err.message}); trying next candidate if available")
            }
            Result.failure(lastError ?: IllegalStateException("Gemini request failed."))
        } catch (e: TimeoutCancellationException) {
            Log.e(GEMINI_TAG, "Direct Gemini streaming timed out", e)
            Result.failure(IllegalStateException("Gemini request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(GEMINI_TAG, "Direct Gemini streaming failed", e)
            Result.failure(e)
        }
    }

    private class TransientGeminiHttpException(message: String) : Exception(message)
    private class ModelNotFoundGeminiException(message: String) : Exception(message)
    private class UnauthorizedGeminiException(message: String) : Exception(message)

    // Parses Gemini API error responses into typed exceptions for smart failover decisions
    private fun throwTypedGeminiError(code: Int, modelName: String, errBody: String): Nothing {
        val apiMsg = runCatching {
            val root = json.parseToJsonElement(errBody)
            when (root) {
                is JsonArray -> root.firstOrNull()?.jsonObject?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.content
                else -> root.jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
            }
        }.getOrNull()
        val readable = when (code) {
            401, 403 -> "Invalid or unauthorized Gemini API key."
            404 -> "Gemini model '$modelName' not found."
            429 -> apiMsg ?: "Rate limit reached — please retry shortly."
            else -> apiMsg ?: errBody.take(160).ifBlank { "HTTP $code" }
        }
        when {
            code == 401 || code == 403 -> throw UnauthorizedGeminiException("HTTP $code: $readable")
            code == 404 -> throw ModelNotFoundGeminiException("HTTP $code: $readable")
            isTransientStatus(code, readable) -> throw TransientGeminiHttpException("HTTP $code: $readable")
            else -> throw IllegalStateException("HTTP $code: $readable")
        }
    }

    private suspend fun executeStreamRequest(
        modelsBase: String,
        apiKey: String,
        modelName: String,
        payload: String,
        onDelta: (String) -> Unit
    ): String {
        val endpoint = "$modelsBase/$modelName:streamGenerateContent?alt=sse"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 50_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.let {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
                }.orEmpty()
                throwTypedGeminiError(code, modelName, errBody)
            }

            val accumulated = StringBuilder()
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val chunkText = runCatching {
                        val obj = json.parseToJsonElement(data).jsonObject
                        obj["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("content")?.jsonObject
                            ?.get("parts")?.jsonArray
                            ?.mapNotNull { part -> part.jsonObject["text"]?.jsonPrimitive?.content }
                            ?.joinToString("")
                    }.getOrNull()
                    if (!chunkText.isNullOrEmpty()) {
                        accumulated.append(chunkText)
                        val snapshot = accumulated.toString()
                        withContext(Dispatchers.Main) {
                            onDelta(snapshot)
                        }
                    }
                }
            }
            return accumulated.toString()
        } finally {
            conn.disconnect()
        }
    }

    // Fallback non-streaming POST call when SSE completes without emitting text chunks
    private suspend fun executeNonStreamFallback(
        modelsBase: String,
        apiKey: String,
        modelName: String,
        payload: String,
        onDelta: (String) -> Unit
    ): String {
        val endpoint = "$modelsBase/$modelName:generateContent"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 50_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.let {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
                }.orEmpty()
                throwTypedGeminiError(code, modelName, errBody)
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val text = runCatching {
                val obj = json.parseToJsonElement(body).jsonObject
                obj["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray
                    ?.mapNotNull { part -> part.jsonObject["text"]?.jsonPrimitive?.content }
                    ?.joinToString("\n")
            }.getOrNull().orEmpty().trim()
            if (text.isNotEmpty()) {
                withContext(Dispatchers.Main) { onDelta(text) }
            }
            return text
        } finally {
            conn.disconnect()
        }
    }
}
