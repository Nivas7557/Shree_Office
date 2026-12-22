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
private const val FALLBACK_MODEL = "gemini-2.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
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

    private fun resolvePrimaryModel(config: AiConfig): String {
        val candidate = config.modelId.trim()
        return if (config.preset == CustomApiPreset.GEMINI && candidate.startsWith("gemini-", ignoreCase = true)) {
            candidate
        } else {
            PRIMARY_MODEL
        }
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

        val primaryModel = resolvePrimaryModel(config)
        val fallbackModel = if (primaryModel == FALLBACK_MODEL) PRIMARY_MODEL else FALLBACK_MODEL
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

        try {
            val primaryAttempt = runCatching {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    executeStreamRequest(apiKey, primaryModel, payload, onDelta)
                }
            }
            if (primaryAttempt.isSuccess) {
                val text = primaryAttempt.getOrThrow()
                return@withContext if (text.isBlank()) {
                    Result.failure(IllegalStateException("Gemini returned an empty response."))
                } else {
                    Result.success(text to primaryModel)
                }
            }

            val err = primaryAttempt.exceptionOrNull()!!
            if (err is CancellationException && err !is TimeoutCancellationException) throw err
            currentCoroutineContext().ensureActive()

            val shouldFailover = err is TimeoutCancellationException ||
                (err is TransientGeminiHttpException)
            if (!shouldFailover) {
                return@withContext Result.failure(err)
            }

            Log.w(GEMINI_TAG, "Primary model ($primaryModel) failed transiently; falling back to $fallbackModel", err)
            val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
                executeStreamRequest(apiKey, fallbackModel, payload, onDelta)
            }
            if (fallbackText.isBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty response."))
            } else {
                Result.success(fallbackText to fallbackModel)
            }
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

    private suspend fun executeStreamRequest(
        apiKey: String,
        modelName: String,
        payload: String,
        onDelta: (String) -> Unit
    ): String {
        val endpoint = "$GEMINI_API_BASE/$modelName:streamGenerateContent?alt=sse"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 35_000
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
                if (isTransientStatus(code, readable)) {
                    throw TransientGeminiHttpException("HTTP $code: $readable")
                }
                throw IllegalStateException("HTTP $code: $readable")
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
}
