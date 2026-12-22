package shree.office.engine

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val GEMINI_TAG = "FirebaseGeminiChat"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

// Built-in Firebase AI Logic (Gemini) streaming chat service with split-timeout failover.
// No API key is required — requests authenticate via Firebase App Check.
object FirebaseGeminiChatService {

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(GEMINI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(GEMINI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    // Streams multi-turn chat reply deltas using gemini-4-hydrogen (LOW) with automatic gemini-3.5-flash-lite (MINIMAL) failover.
    // Surfaces authentic error messages on failure — never substitutes mock placeholder strings.
    suspend fun streamChat(
        systemInstruction: String,
        history: List<AiChatMessage>,
        userMessage: String,
        onDelta: (String) -> Unit
    ): Result<Pair<String, String>> {
        val firebaseReady = try {
            FirebaseApp.getInstance()
            true
        } catch (_: IllegalStateException) {
            false
        }
        if (!firebaseReady) {
            return Result.failure(
                IllegalStateException(
                    "Built-in Gemini Cloud is not configured in this build (google-services.json missing). " +
                        "Switch to Offline/Local or Private API in AI Settings."
                )
            )
        }

        val primary by lazy {
            createModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstruction)
        }
        val fallback by lazy {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)
        }

        val sanitizedHistory = history
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .takeLast(8)
            .dropWhile { it.role != AiChatRole.USER }
        val firebaseHistory: List<Content> = sanitizedHistory.map { msg ->
            val role = if (msg.role == AiChatRole.USER) "user" else "model"
            content(role) { text(msg.text.take(2000)) }
        }

        return try {
            var usedModel = "gemini-4-hydrogen"
            val fullText = try {
                runWithFallback(primary, fallback) { model ->
                    usedModel = if (model === primary) "gemini-4-hydrogen" else "gemini-3.5-flash-lite"
                    val chat = model.startChat(history = firebaseHistory)
                    val buffer = StringBuilder()
                    chat.sendMessageStream(userMessage).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            onDelta(buffer.toString())
                        }
                    }
                    buffer.toString()
                }
            } catch (e: TimeoutCancellationException) {
                throw e
            }
            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty response."))
            } else {
                Result.success(fullText to usedModel)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(GEMINI_TAG, "Gemini streaming timed out after fallback attempt", e)
            Result.failure(IllegalStateException("Gemini request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(GEMINI_TAG, "Firebase Gemini streaming failed", e)
            Result.failure(e)
        }
    }
}
