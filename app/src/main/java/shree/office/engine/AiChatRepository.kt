package shree.office.engine

import android.content.Context
import shree.office.model.SlideDeck
import shree.office.model.SlidePage
import shree.office.model.Worksheet
import java.util.Locale
import java.util.UUID

enum class AiChatRole {
    USER,
    ASSISTANT
}

// Single turn inside a persistent per-document multi-turn AI Copilot conversation
data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: AiChatRole,
    val text: String,
    val sourceLabel: String? = null,
    val suggestedFormula: String? = null,
    val suggestedSheetAction: AiSheetAction? = null,
    val suggestedDocAction: AiDocAction? = null,
    val suggestedSlide: SlidePage? = null,
    val suggestedNotes: String? = null,
    val errorNotice: String? = null,
    val isStreaming: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

// Clean repository abstraction routing all Copilot chat turns according to user settings preference
interface AiChatRepository {
    suspend fun sendSheetTurn(
        context: Context,
        prompt: String,
        history: List<AiChatMessage>,
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        activeRange: String,
        onStreamDelta: (String) -> Unit = {}
    ): AiReply

    suspend fun sendDocsTurn(
        context: Context,
        prompt: String,
        history: List<AiChatMessage>,
        documentText: String,
        onStreamDelta: (String) -> Unit = {}
    ): AiReply

    suspend fun sendSlidesTurn(
        context: Context,
        prompt: String,
        history: List<AiChatMessage>,
        deck: SlideDeck,
        activeSlideIndex: Int,
        onStreamDelta: (String) -> Unit = {}
    ): AiReply
}

// Preference-aware router supporting Offline Only, Local Models, Smart Hybrid, direct Gemini REST API (no Firebase), and Private API keys.
object LocalCopilotChatRepository : AiChatRepository {

    private val FORMULA_EXTRACT_REGEX = Regex("""(=[A-Za-z][A-Za-z0-9_.]*\([^\n`]*\))""")

    private fun buildStyleHint(cfg: AiConfig, isSheets: Boolean = false): String {
        val base = when (cfg.responseStyle) {
            AiResponseStyle.PRECISE -> "Be strictly factual, deterministic, and concise."
            AiResponseStyle.CONCISE -> "Keep responses crisp and compact (prefer short bullets)."
            AiResponseStyle.BALANCED -> "Give a clear direct answer followed by a concise summary."
            AiResponseStyle.DETAILED -> "Provide a thorough, well-structured response."
        }
        return if (isSheets && cfg.preciseFormulaMode) {
            "$base When returning a spreadsheet formula, include one exact Excel-compatible formula starting with '='."
        } else base
    }

    private fun summarizeSheetContext(sheet: Worksheet, evaluated: Map<String, EvalValue>, activeRange: String): String {
        val sampleEntries = sheet.cells.entries.take(24).joinToString(", ") { (k, c) ->
            val v = evaluated[k]?.asPlainString()?.takeIf { it.isNotBlank() } ?: c.rawValue
            "$k=${v.take(24)}"
        }
        return "Sheet: ${sheet.name}, Selected: $activeRange, Non-empty cells: ${sheet.cells.size}. Sample: $sampleEntries"
    }

    // Returns true when Custom Private API points to native Gemini REST API (supports SSE streaming + multi-model failover)
    private fun shouldUseDirectGeminiStream(cfg: AiConfig): Boolean {
        val url = cfg.apiBaseUrl.trim()
        val isOpenAiCompat = url.contains("/openai", ignoreCase = true) ||
            url.contains("/chat/completions", ignoreCase = true)
        if (isOpenAiCompat) return false
        return cfg.preset == CustomApiPreset.GEMINI ||
            url.contains("generativelanguage.googleapis.com", ignoreCase = true)
    }

    override suspend fun sendSheetTurn(
        context: Context,
        prompt: String,
        history: List<AiChatMessage>,
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        activeRange: String,
        onStreamDelta: (String) -> Unit
    ): AiReply {
        val cfg = AiSettingsStore.load(context)
        val isConnected = if (cfg.executionMode == AiExecutionMode.OFFLINE_FIRST) false else AiCopilotEngine.isNetworkConnected(context)
        val route = resolveChatEngineRoute(
            config = cfg,
            isConnected = isConnected,
            hasCustomRemote = AiCopilotEngine.hasConfiguredRemote(cfg),
            isComplex = AiCopilotEngine.isComplexPrompt(prompt)
        )
        val directAction = AiCopilotEngine.detectDirectSheetAction(prompt, sheet, evaluated, activeRange)

        return when {
            route == AiRouteTarget.BUILTIN_GEMINI || (route == AiRouteTarget.CUSTOM_PRIVATE_API && shouldUseDirectGeminiStream(cfg)) -> {
                val sysPrompt = "You are Shree Office Sheets Copilot. Match the user's language (English, Telugu, or Tanglish). ${buildStyleHint(cfg, isSheets = true)} ${summarizeSheetContext(sheet, evaluated, activeRange)}"
                val result = DirectGeminiChatService.streamChat(
                    config = cfg,
                    systemInstruction = sysPrompt,
                    history = history,
                    userMessage = prompt,
                    onDelta = onStreamDelta
                )
                result.fold(
                    onSuccess = { (replyText, usedModel) ->
                        val formula = FORMULA_EXTRACT_REGEX.find(replyText)?.groupValues?.get(1)
                        val tierPrefix = if (route == AiRouteTarget.CUSTOM_PRIVATE_API) {
                            "✨ Cloud (${cfg.preset.displayName} • $usedModel)"
                        } else {
                            "✨ Gemini Cloud ($usedModel)"
                        }
                        AiReply(
                            text = replyText,
                            suggestedFormula = formula,
                            sourceTierLabel = tierPrefix,
                            suggestedAction = directAction
                        )
                    },
                    onFailure = { err ->
                        val reason = err.localizedMessage ?: "Connection failed"
                        if (route == AiRouteTarget.CUSTOM_PRIVATE_API) {
                            AiCopilotEngine.generateZeroRamExcelReply(prompt, sheet, evaluated, activeRange).copy(
                                sourceTierLabel = "⚡ Local (Offline Fallback)",
                                errorNotice = "Cloud API failed ($reason). Showing offline AI result."
                            )
                        } else {
                            AiReply(
                                text = reason,
                                sourceTierLabel = "Gemini Cloud • Error",
                                suggestedAction = directAction,
                                errorNotice = "Gemini API error: $reason"
                            )
                        }
                    }
                )
            }
            route == AiRouteTarget.CUSTOM_PRIVATE_API -> {
                val contextualPrompt = buildContextualFollowUpPrompt(prompt, history)
                AiCopilotEngine.askExcelCopilot(context, contextualPrompt, sheet, evaluated, activeRange)
            }
            else -> {
                val followUp = resolveLocalFollowUp(prompt, history)
                if (followUp != null) {
                    AiReply(text = followUp, sourceTierLabel = "⚡ Local (Chat Follow-Up)")
                } else {
                    AiCopilotEngine.askExcelCopilot(context, prompt, sheet, evaluated, activeRange)
                }
            }
        }
    }

    override suspend fun sendDocsTurn(
        context: Context,
        prompt: String,
        history: List<AiChatMessage>,
        documentText: String,
        onStreamDelta: (String) -> Unit
    ): AiReply {
        val cfg = AiSettingsStore.load(context)
        val isConnected = if (cfg.executionMode == AiExecutionMode.OFFLINE_FIRST) false else AiCopilotEngine.isNetworkConnected(context)
        val route = resolveChatEngineRoute(
            config = cfg,
            isConnected = isConnected,
            hasCustomRemote = AiCopilotEngine.hasConfiguredRemote(cfg),
            isComplex = AiCopilotEngine.isComplexPrompt(prompt)
        )

        return when {
            route == AiRouteTarget.BUILTIN_GEMINI || (route == AiRouteTarget.CUSTOM_PRIVATE_API && shouldUseDirectGeminiStream(cfg)) -> {
                val sysPrompt = "You are Shree Office Writer Copilot. Respond cleanly with ready-to-insert document text matching the user's language (English, Telugu, or Tanglish). ${buildStyleHint(cfg)}"
                val userMsg = if (documentText.isBlank() || history.isNotEmpty()) {
                    prompt
                } else {
                    "$prompt\n\nDocument:\n${documentText.take(6500)}"
                }
                val result = DirectGeminiChatService.streamChat(
                    config = cfg,
                    systemInstruction = sysPrompt,
                    history = history,
                    userMessage = userMsg,
                    onDelta = onStreamDelta
                )
                result.fold(
                    onSuccess = { (replyText, usedModel) ->
                        val tierPrefix = if (route == AiRouteTarget.CUSTOM_PRIVATE_API) {
                            "✨ Cloud (${cfg.preset.displayName} • $usedModel)"
                        } else {
                            "✨ Gemini Cloud ($usedModel)"
                        }
                        AiReply(
                            text = replyText,
                            sourceTierLabel = tierPrefix
                        )
                    },
                    onFailure = { err ->
                        val reason = err.localizedMessage ?: "Connection failed"
                        if (route == AiRouteTarget.CUSTOM_PRIVATE_API) {
                            AiCopilotEngine.generateZeroRamDocsReply(prompt, documentText).copy(
                                sourceTierLabel = "⚡ Local (Offline Fallback)",
                                errorNotice = "Cloud API failed ($reason). Showing offline AI result."
                            )
                        } else {
                            AiReply(
                                text = reason,
                                sourceTierLabel = "Gemini Cloud • Error",
                                errorNotice = "Gemini API error: $reason"
                            )
                        }
                    }
                )
            }
            route == AiRouteTarget.CUSTOM_PRIVATE_API -> {
                val contextualPrompt = buildContextualFollowUpPrompt(prompt, history)
                AiCopilotEngine.askDocsCopilot(context, contextualPrompt, documentText)
            }
            else -> {
                val followUp = resolveLocalFollowUp(prompt, history)
                if (followUp != null) {
                    AiReply(text = followUp, sourceTierLabel = "⚡ Local (Chat Follow-Up)")
                } else {
                    AiCopilotEngine.askDocsCopilot(context, prompt, documentText)
                }
            }
        }
    }

    override suspend fun sendSlidesTurn(
        context: Context,
        prompt: String,
        history: List<AiChatMessage>,
        deck: SlideDeck,
        activeSlideIndex: Int,
        onStreamDelta: (String) -> Unit
    ): AiReply {
        val cfg = AiSettingsStore.load(context)
        val isConnected = if (cfg.executionMode == AiExecutionMode.OFFLINE_FIRST) false else AiCopilotEngine.isNetworkConnected(context)
        val route = resolveChatEngineRoute(
            config = cfg,
            isConnected = isConnected,
            hasCustomRemote = AiCopilotEngine.hasConfiguredRemote(cfg),
            isComplex = AiCopilotEngine.isComplexPrompt(prompt)
        )

        return when {
            route == AiRouteTarget.BUILTIN_GEMINI || (route == AiRouteTarget.CUSTOM_PRIVATE_API && shouldUseDirectGeminiStream(cfg)) -> {
                val safeIdx = activeSlideIndex.coerceIn(0, (deck.slides.size - 1).coerceAtLeast(0))
                val activeSlide = deck.slides.getOrElse(safeIdx) { SlidePage() }
                val slideText = activeSlide.elements.mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }.joinToString("\n")
                val sysPrompt = "You are Shree Office Slides Copilot. Keep replies presentation-ready (max 5 short bullets per slide). Match user's language. ${buildStyleHint(cfg)}"
                val userMsg = "Request: $prompt\n\nActive Slide (${safeIdx + 1}/${deck.slides.size}):\n$slideText\nSpeaker Notes: ${activeSlide.speakerNotes}"
                val result = DirectGeminiChatService.streamChat(
                    config = cfg,
                    systemInstruction = sysPrompt,
                    history = history,
                    userMessage = userMsg,
                    onDelta = onStreamDelta
                )
                result.fold(
                    onSuccess = { (replyText, usedModel) ->
                        val q = prompt.lowercase(Locale.US)
                        val notes = if (q.contains("note") || q.contains("script") || q.contains("talking point")) replyText else null
                        val tierPrefix = if (route == AiRouteTarget.CUSTOM_PRIVATE_API) {
                            "✨ Cloud (${cfg.preset.displayName} • $usedModel)"
                        } else {
                            "✨ Gemini Cloud ($usedModel)"
                        }
                        AiReply(
                            text = replyText,
                            sourceTierLabel = tierPrefix,
                            suggestedNotes = notes
                        )
                    },
                    onFailure = { err ->
                        val reason = err.localizedMessage ?: "Connection failed"
                        if (route == AiRouteTarget.CUSTOM_PRIVATE_API) {
                            AiCopilotEngine.generateZeroRamSlidesReply(prompt, deck, safeIdx).copy(
                                sourceTierLabel = "⚡ Local (Offline Fallback)",
                                errorNotice = "Cloud API failed ($reason). Showing offline AI result."
                            )
                        } else {
                            AiReply(
                                text = reason,
                                sourceTierLabel = "Gemini Cloud • Error",
                                errorNotice = "Gemini API error: $reason"
                            )
                        }
                    }
                )
            }
            route == AiRouteTarget.CUSTOM_PRIVATE_API -> {
                val contextualPrompt = buildContextualFollowUpPrompt(prompt, history)
                AiCopilotEngine.askSlidesCopilot(context, contextualPrompt, deck, activeSlideIndex)
            }
            else -> {
                val followUp = resolveLocalFollowUp(prompt, history)
                if (followUp != null) {
                    AiReply(text = followUp, sourceTierLabel = "⚡ Local (Chat Follow-Up)")
                } else {
                    AiCopilotEngine.askSlidesCopilot(context, prompt, deck, activeSlideIndex)
                }
            }
        }
    }
}

// Packs up to the last `maxTurns` chat messages into a compact context block for multi-turn follow-ups
fun buildContextualFollowUpPrompt(
    currentPrompt: String,
    history: List<AiChatMessage>,
    maxTurns: Int = 4
): String {
    val cleanCurrent = currentPrompt.trim()
    val recent = history.takeLast(maxTurns).filter { it.text.isNotBlank() }
    if (recent.isEmpty()) return cleanCurrent
    val transcript = recent.joinToString("\n") { msg ->
        val speaker = if (msg.role == AiChatRole.USER) "User" else "Assistant"
        "$speaker: ${msg.text.trim().take(400)}"
    }
    return "Conversation context:\n$transcript\n\nFollow-up request: $cleanCurrent"
}

// Handles lightweight offline follow-up refinements referencing the previous assistant turn
fun resolveLocalFollowUp(
    prompt: String,
    history: List<AiChatMessage>
): String? {
    val q = prompt.trim().lowercase(Locale.US)
    val lastAssistant = history.lastOrNull { it.role == AiChatRole.ASSISTANT && it.text.isNotBlank() }
        ?: return null
    val prev = lastAssistant.text.trim()

    return when {
        q in setOf("shorter", "make it shorter", "concise", "make concise", "shorten", "tighten", "short") -> {
            val sentences = prev.split(Regex("(?<=[.!?\\n])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
            if (sentences.size <= 2) prev.take(180)
            else sentences.take(2).joinToString(" ")
        }
        q in setOf("bullets", "bullet points", "as bullets", "make bullets", "list it", "point wise") -> {
            val parts = prev.split(Regex("(?<=[.!?])\\s+|\\n+"))
                .map { it.trim().removePrefix("•").removePrefix("-").trim() }
                .filter { it.length > 3 }
            if (parts.isEmpty()) prev else parts.joinToString("\n") { "• $it" }
        }
        q in setOf("explain", "explain that", "explain this", "meaning", "how it works") && lastAssistant.suggestedFormula != null -> {
            val f = lastAssistant.suggestedFormula
            "Formula: $f\nStarts with '=' so Excel/Sheets evaluates it live. Any cell range inside references your sheet's current values and updates automatically when those cells change."
        }
        q in setOf("uppercase", "all caps", "caps") -> prev.uppercase(Locale.US)
        else -> null
    }
}
