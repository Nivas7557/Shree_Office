package shree.office.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.OfficeFileType
import shree.office.model.SheetWorkbook
import shree.office.model.SlideDeck
import shree.office.model.SlideElement
import shree.office.model.SlideElementKind
import shree.office.model.SlideLayout
import shree.office.model.SlidePage
import shree.office.model.SlideThemes
import shree.office.model.SlideTransition
import shree.office.model.Worksheet
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.ln
import kotlin.math.sqrt

// Direct executable actions parsed from natural user intents across Telugu, Tanglish & English
sealed class AiSheetAction {
    abstract val label: String
    data class ApplyFilter(val headerRow: Int, override val label: String) : AiSheetAction()
    data class StyleRow(
        val rowIndex: Int,
        val colStart: Int,
        val colEnd: Int,
        val bgColorHex: Long,
        val textColorHex: Long,
        val bold: Boolean,
        override val label: String
    ) : AiSheetAction()
    data class InsertRows(val atRow: Int, val count: Int, override val label: String) : AiSheetAction()
    data class InsertCols(val atCol: Int, val count: Int, override val label: String) : AiSheetAction()
    data class DeleteRows(val range: IntRange, override val label: String) : AiSheetAction()
    data class DeleteCols(val range: IntRange, override val label: String) : AiSheetAction()
    data class SortColumn(val colIndex: Int, val ascending: Boolean, override val label: String) : AiSheetAction()
    data class AutoFit(val isCol: Boolean, val index: Int, override val label: String) : AiSheetAction()
    data class ClearFormat(override val label: String) : AiSheetAction()
}

sealed class AiDocAction {
    abstract val label: String
    data class InsertTable(val rows: Int, val cols: Int, override val label: String) : AiDocAction()
    data class InsertPageBreak(override val label: String) : AiDocAction()
    data class ClearFormatting(override val label: String) : AiDocAction()
}

// Structured response from any of the 3 AI Engine tiers
data class AiReply(
    val text: String,
    val suggestedFormula: String? = null,
    val sourceTierLabel: String,
    val errorNotice: String? = null,
    val suggestedSlide: SlidePage? = null,
    val suggestedNotes: String? = null,
    val suggestedAction: AiSheetAction? = null,
    val suggestedDocAction: AiDocAction? = null
)

private data class SheetColumnInfo(
    val colIndex: Int,
    val colLetter: String,
    val header: String,
    val lastRowOneBased: Int,
    val numericValues: List<Double>,
    val textSamples: List<String>
)

private data class SheetSchema(
    val headerRowIndex: Int,
    val firstDataRowOneBased: Int,
    val lastRowOneBased: Int,
    val lastColIndex: Int,
    val columns: List<SheetColumnInfo>,
    val primaryNumericCol: SheetColumnInfo?,
    val primaryTextCol: SheetColumnInfo?
)

// 3-Tier AI Office Copilot Engine:
// Tier 1 (Primary): Zero-RAM Offline Rule/TF-IDF Semantic Engine (Telugu, Tanglish & English) — instant, 0 MB, private.
// Tier 2 (Secondary): Local Open-Source Downloaded Models (MiniLM-L6-v2 / SmolLM2-135M) — enhanced offline scoring.
// Tier 3 (Tertiary): Custom Private API-based AI (Gemini, Groq, OpenAI, DeepSeek, OpenRouter, LAN Ollama).
object AiCopilotEngine {

    private val json = Json { ignoreUnknownKeys = true }

    private val stopWords = setOf(
        "the", "is", "at", "which", "on", "a", "an", "and", "or", "for", "of", "to", "in", "by",
        "with", "from", "as", "it", "this", "that", "are", "was", "were", "be", "been", "has",
        "have", "had", "do", "does", "did", "can", "could", "will", "would", "should", "may",
        "might", "what", "who", "when", "where", "why", "how", "about", "into", "please", "me",
        "my", "our", "your", "their", "give", "show", "tell", "find", "make", "write", "create"
    )

    private fun styleInstruction(cfg: AiConfig, isSheets: Boolean = false): String {
        val base = when (cfg.responseStyle) {
            AiResponseStyle.PRECISE -> "Be strictly factual, deterministic, and concise. Avoid filler or speculation."
            AiResponseStyle.CONCISE -> "Keep the response crisp, short, and immediately pasteable (prefer compact bullets)."
            AiResponseStyle.BALANCED -> "Provide a clear direct answer followed by a concise helpful summary."
            AiResponseStyle.DETAILED -> "Provide a well-structured, thorough breakdown covering edge cases and next steps."
        }
        return if (isSheets && cfg.preciseFormulaMode) {
            "$base Prefer exact single-line Excel-compatible formulas starting with '=' and double-check cell ranges."
        } else base
    }

    private fun resolveTemperature(cfg: AiConfig, isSheets: Boolean = false): Double {
        if (isSheets && cfg.preciseFormulaMode) return 0.15
        return when (cfg.responseStyle) {
            AiResponseStyle.PRECISE -> 0.15
            AiResponseStyle.CONCISE -> 0.25
            AiResponseStyle.BALANCED -> 0.40
            AiResponseStyle.DETAILED -> 0.55
        }
    }

    // Checks live network availability using ConnectivityManager (requires ACCESS_NETWORK_STATE)
    fun isNetworkConnected(context: Context): Boolean = runCatching {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching false
        val active = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    // Returns true if user has either a local Ollama endpoint or a non-blank API key saved
    fun hasConfiguredRemote(cfg: AiConfig): Boolean =
        cfg.preset == CustomApiPreset.OLLAMA || cfg.apiKey.isNotBlank()

    // Lightweight heuristic classifying quick local commands vs deep reasoning/language queries
    fun isComplexPrompt(prompt: String): Boolean {
        val q = prompt.trim().lowercase(Locale.US)
        if (q.isEmpty()) return false
        // Complex indicators: Telugu script, deep analysis, drafting, translation, or advanced formulas
        val hasTeluguScript = prompt.any { it in '\u0C00'..'\u0C7F' }
        val complexKeywords = listOf(
            "analyze", "analyse", "summarize", "summary", "translate", "rewrite", "rephrase",
            "proposal", "report", "executive", "explain", "compare", "insights", "audit",
            "trend", "forecast", "recommendation", "strategy", "email", "letter", "draft",
            "vlookup", "xlookup", "hlookup", "sumifs", "countifs", "averageifs",
            "index", "match", "lambda", "nested", "multi-condition", "regex", "script"
        )
        if (hasTeluguScript || complexKeywords.any { q.contains(it) }) return true
        // Simple structural/basic formula ops stay instant and local
        val simpleKeywords = listOf(
            "add row", "insert row", "delete row", "remove row",
            "add col", "insert col", "delete col", "remove col",
            "autofit", "sort ", "filter", "clear format", "bold", "italic",
            "page break", "sum ", "total ", "average ", "avg ", "count ", "min ", "max "
        )
        if (simpleKeywords.any { q.contains(it) } && q.length <= 72) return false
        return q.length > 90
    }

    // Pure routing decision helper used across Excel, Word, and Slides copilots
    fun shouldRouteToCloud(cfg: AiConfig, prompt: String, isConnected: Boolean): Boolean = when (cfg.executionMode) {
        AiExecutionMode.OFFLINE_FIRST -> false
        AiExecutionMode.HYBRID_AUTO -> isConnected && hasConfiguredRemote(cfg) && isComplexPrompt(prompt)
        AiExecutionMode.CLOUD_FIRST -> isConnected && hasConfiguredRemote(cfg)
    }

    private fun resolveOfflineTierMeta(context: Context, cfg: AiConfig): Pair<String, String?> {
        if (cfg.activeTier in setOf(
                AiTier.LOCAL_TINY_NLP,
                AiTier.LOCAL_MICRO_LLM,
                AiTier.LOCAL_QWEN_SMALL,
                AiTier.LOCAL_LLAMA_1B
            )
        ) {
            val spec = AiSettingsStore.LOCAL_MODELS.firstOrNull { it.tier == cfg.activeTier }
            if (spec != null && AiSettingsStore.isModelDownloaded(context, spec)) {
                LocalModelRuntimeBridge.markUsed(spec.displayName)
                val runtimeTag = if (LocalModelRuntimeBridge.isNativeRuntimeAvailable()) "Native C++" else "Semantic Profile"
                return "⚡ Local (Offline) • ${spec.displayName} ($runtimeTag)" to null
            }
            val name = spec?.displayName ?: cfg.activeTier.label
            return "⚡ Local (Offline) • ${AiTier.ZERO_RAM.label}" to
                "$name isn't downloaded yet — running built-in Zero-RAM AI instead."
        }
        if (cfg.autoUnloadIdle) {
            LocalModelRuntimeBridge.unloadIfIdle()
        }
        return "⚡ Local (Offline) • ${AiTier.ZERO_RAM.label}" to null
    }

    private fun buildCloudFallbackNotice(cfg: AiConfig, isConnected: Boolean): String? = when {
        cfg.executionMode == AiExecutionMode.OFFLINE_FIRST -> null
        !isConnected && hasConfiguredRemote(cfg) ->
            "Device is offline — running local AI instantly."
        !hasConfiguredRemote(cfg) && (cfg.executionMode == AiExecutionMode.CLOUD_FIRST || cfg.activeTier == AiTier.CUSTOM_API) ->
            "No API key saved for ${cfg.preset.displayName}. Tap Engine to configure cloud AI (using offline AI for now)."
        else -> null
    }

    // Main entry point for Excel Copilot queries
    suspend fun askExcelCopilot(
        context: Context,
        prompt: String,
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        activeRange: String
    ): AiReply {
        val cfg = AiSettingsStore.load(context)
        val isConnected = if (cfg.executionMode == AiExecutionMode.OFFLINE_FIRST) false else isNetworkConnected(context)
        var fallbackNotice: String? = null
        var fallbackTierLabel: String? = null

        if (shouldRouteToCloud(cfg, prompt, isConnected)) {
            val schema = inspectSheetSchema(sheet, evaluated)
            val colsSummary = schema.columns.take(8).joinToString(", ") {
                "${it.colLetter} (${it.header}${if (it.numericValues.isNotEmpty()) ", numeric" else ""})"
            }
            val sysPrompt = "You are Shree Office Sheets Copilot. Return one crisp working spreadsheet formula starting with '=' if appropriate, followed by a brief explanation. ${styleInstruction(cfg, isSheets = true)} Sheet: ${sheet.name}, Selected: $activeRange, Rows: 1..${schema.lastRowOneBased}, Columns: $colsSummary."
            val remote = callOpenAiCompatibleApi(cfg, sysPrompt, prompt, temperature = resolveTemperature(cfg, isSheets = true))
            if (remote.isSuccess) {
                val replyText = remote.getOrThrow()
                val extractedFormula = Regex("""(=[A-Za-z][A-Za-z0-9_.]*\([^\n`]*\))""").find(replyText)?.groupValues?.get(1)
                val directAction = detectDirectSheetAction(prompt, sheet, evaluated, activeRange)
                return AiReply(
                    text = replyText,
                    suggestedFormula = extractedFormula,
                    sourceTierLabel = "✨ Cloud (${cfg.preset.displayName} • ${cfg.modelId})",
                    suggestedAction = directAction
                )
            } else {
                val reason = remote.exceptionOrNull()?.message ?: "Connection failed"
                fallbackNotice = "Cloud API failed ($reason). Showing offline AI result."
                fallbackTierLabel = "⚡ Local (Offline Fallback)"
            }
        } else {
            fallbackNotice = buildCloudFallbackNotice(cfg, isConnected)
        }

        val local = generateZeroRamExcelReply(prompt, sheet, evaluated, activeRange)
        val (resolvedLabel, modelNotice) = if (fallbackTierLabel != null) {
            fallbackTierLabel to fallbackNotice
        } else {
            val meta = resolveOfflineTierMeta(context, cfg)
            meta.first to (fallbackNotice ?: meta.second)
        }
        return local.copy(sourceTierLabel = resolvedLabel, errorNotice = modelNotice)
    }

    // Main entry point for Word Document Copilot (Summarize, Action Items, Fix Grammar, Q&A, Auto-Draft)
    suspend fun askDocsCopilot(
        context: Context,
        prompt: String,
        documentText: String
    ): AiReply {
        val cfg = AiSettingsStore.load(context)
        val isConnected = if (cfg.executionMode == AiExecutionMode.OFFLINE_FIRST) false else isNetworkConnected(context)
        var fallbackNotice: String? = null
        var fallbackTierLabel: String? = null

        if (shouldRouteToCloud(cfg, prompt, isConnected)) {
            val sysPrompt = "You are Shree Office Writer Copilot. Respond cleanly with ready-to-insert document text matching the user's language (English, Telugu, or Tanglish). ${styleInstruction(cfg)}"
            val fullPrompt = if (documentText.isBlank()) prompt else "$prompt\n\nDocument:\n${documentText.take(6500)}"
            val remote = callOpenAiCompatibleApi(cfg, sysPrompt, fullPrompt, temperature = resolveTemperature(cfg))
            val directDocAction = detectDirectDocAction(prompt)
            if (remote.isSuccess) {
                return AiReply(
                    text = remote.getOrThrow(),
                    sourceTierLabel = "✨ Cloud (${cfg.preset.displayName} • ${cfg.modelId})",
                    suggestedDocAction = directDocAction
                )
            } else {
                val reason = remote.exceptionOrNull()?.message ?: "Connection failed"
                fallbackNotice = "Cloud API failed ($reason). Showing offline AI result."
                fallbackTierLabel = "⚡ Local (Offline Fallback)"
            }
        } else {
            fallbackNotice = buildCloudFallbackNotice(cfg, isConnected)
        }

        val local = generateZeroRamDocsReply(prompt, documentText)
        val (resolvedLabel, modelNotice) = if (fallbackTierLabel != null) {
            fallbackTierLabel to fallbackNotice
        } else {
            val meta = resolveOfflineTierMeta(context, cfg)
            meta.first to (fallbackNotice ?: meta.second)
        }
        return local.copy(sourceTierLabel = resolvedLabel, errorNotice = modelNotice)
    }

    // Main entry point for PowerPoint Slides Copilot (Speaker Notes, New Slide, Tighten Bullets, Deck Audit)
    suspend fun askSlidesCopilot(
        context: Context,
        prompt: String,
        deck: SlideDeck,
        activeSlideIndex: Int
    ): AiReply {
        val cfg = AiSettingsStore.load(context)
        val isConnected = if (cfg.executionMode == AiExecutionMode.OFFLINE_FIRST) false else isNetworkConnected(context)
        val safeIdx = activeSlideIndex.coerceIn(0, (deck.slides.size - 1).coerceAtLeast(0))
        val activeSlide = deck.slides.getOrElse(safeIdx) { SlidePage() }
        val slideText = activeSlide.elements.mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }.joinToString("\n")
        var fallbackNotice: String? = null
        var fallbackTierLabel: String? = null

        if (shouldRouteToCloud(cfg, prompt, isConnected)) {
            val deckOutline = deck.slides.mapIndexed { idx, s ->
                val heading = s.elements.firstOrNull { it.text.isNotBlank() }?.text?.lines()?.firstOrNull()?.take(60) ?: "Untitled Slide"
                "Slide ${idx + 1}: $heading"
            }.joinToString("\n")
            val sysPrompt = "You are Shree Office Slides Copilot. Keep responses presentation-ready (max 5 bullets per slide, under 12 words per bullet). If asked to create a slide, format line 1 as 'Title: <title>' followed by bullet points starting with '• '. ${styleInstruction(cfg)}"
            val fullPrompt = "Request: $prompt\n\nActive Slide (${safeIdx + 1}/${deck.slides.size}):\n$slideText\n\nSpeaker Notes:\n${activeSlide.speakerNotes}\n\nDeck Outline:\n$deckOutline"
            val remote = callOpenAiCompatibleApi(cfg, sysPrompt, fullPrompt, temperature = resolveTemperature(cfg))
            if (remote.isSuccess) {
                val replyText = remote.getOrThrow()
                val q = prompt.lowercase(Locale.US)
                val parsedSlide = if (anyKeyword(q, "new slide", "create slide", "add slide", "make slide", "slide on", "slide about")) {
                    buildSlideFromReply(replyText, deck.themeId)
                } else null
                val parsedNotes = if (anyKeyword(q, "speaker note", "notes", "talking point", "script")) replyText else null
                return AiReply(
                    text = replyText,
                    sourceTierLabel = "✨ Cloud (${cfg.preset.displayName} • ${cfg.modelId})",
                    suggestedSlide = parsedSlide,
                    suggestedNotes = parsedNotes
                )
            } else {
                val reason = remote.exceptionOrNull()?.message ?: "Connection failed"
                fallbackNotice = "Cloud API failed ($reason). Showing offline AI result."
                fallbackTierLabel = "⚡ Local (Offline Fallback)"
            }
        } else {
            fallbackNotice = buildCloudFallbackNotice(cfg, isConnected)
        }

        val local = generateZeroRamSlidesReply(prompt, deck, safeIdx)
        val (resolvedLabel, modelNotice) = if (fallbackTierLabel != null) {
            fallbackTierLabel to fallbackNotice
        } else {
            val meta = resolveOfflineTierMeta(context, cfg)
            meta.first to (fallbackNotice ?: meta.second)
        }
        return local.copy(sourceTierLabel = resolvedLabel, errorNotice = modelNotice)
    }

    // Scans top rows to locate real multi-column table header row even when title banners occupy rows 1-2
    private fun inspectSheetSchema(
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>
    ): SheetSchema {
        val parsedKeys = sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it) }
        val maxDataRowIdx = parsedKeys.maxOfOrNull { it.first } ?: 5
        val maxDataColIdx = (parsedKeys.maxOfOrNull { it.second } ?: 2).coerceIn(0, (sheet.colCount - 1).coerceAtLeast(0))
        val scanLimit = minOf(15, maxDataRowIdx)
        val detectedMultiColHeader = (0..scanLimit).firstOrNull { r ->
            val nonNumTextCount = (0..maxDataColIdx).count { c ->
                val v = evaluated[SpreadsheetUtils.toCellKey(r, c)]
                v != null && v.asPlainString().isNotBlank() && v.toDoubleOrNull() == null
            }
            nonNumTextCount >= 2
        }
        val singleColRow0Header = if (detectedMultiColHeader == null && (0..maxDataColIdx).any { c ->
                val v = evaluated[SpreadsheetUtils.toCellKey(0, c)]
                v != null && v.asPlainString().isNotBlank() && v.toDoubleOrNull() == null
            }) 0 else null
        val headerRowIdx = detectedMultiColHeader ?: singleColRow0Header ?: -1
        val firstDataRowIdx = if (headerRowIdx >= 0 && headerRowIdx < maxDataRowIdx) headerRowIdx + 1 else 0

        val cols = (0..maxDataColIdx.coerceAtMost(11)).mapNotNull { c ->
            val letter = SpreadsheetUtils.colIndexToName(c)
            val headerVal = if (headerRowIdx >= 0) {
                evaluated[SpreadsheetUtils.toCellKey(headerRowIdx, c)]?.asPlainString()?.trim().orEmpty()
            } else ""
            val header = if (headerVal.isNotBlank()) headerVal else "Column $letter"
            val nums = mutableListOf<Double>()
            val texts = mutableListOf<String>()
            var lastColRow = 0
            for (r in firstDataRowIdx..maxDataRowIdx) {
                val ev = evaluated[SpreadsheetUtils.toCellKey(r, c)]
                if (ev != null && ev.asPlainString().isNotBlank()) {
                    lastColRow = r + 1
                    val d = ev.toDoubleOrNull()
                    if (d != null) nums.add(d) else texts.add(ev.asPlainString().trim())
                }
            }
            if (lastColRow == 0 && headerVal.isBlank()) null
            else SheetColumnInfo(
                colIndex = c,
                colLetter = letter,
                header = header,
                lastRowOneBased = lastColRow.coerceAtLeast(firstDataRowIdx + 1),
                numericValues = nums,
                textSamples = texts
            )
        }

        val lastRowOneBased = (maxDataRowIdx + 1).coerceAtLeast(firstDataRowIdx + 1)
        val primaryNum = cols.maxByOrNull { it.numericValues.size }?.takeIf { it.numericValues.isNotEmpty() }
        val primaryTxt = cols.firstOrNull { it.textSamples.isNotEmpty() && it.numericValues.isEmpty() }
            ?: cols.firstOrNull { it.textSamples.isNotEmpty() }

        return SheetSchema(
            headerRowIndex = headerRowIdx,
            firstDataRowOneBased = firstDataRowIdx + 1,
            lastRowOneBased = lastRowOneBased,
            lastColIndex = maxDataColIdx,
            columns = cols,
            primaryNumericCol = primaryNum,
            primaryTextCol = primaryTxt
        )
    }

    // Selects a high-contrast header/row color palette based on user prompt cues
    private fun pickRowPalette(q: String): Triple<Long, Long, String> = when {
        anyKeyword(q, "green", "emerald", "పచ్చ", "గ్రీన్") -> Triple(0xFF1B5E20L, 0xFFFFFFFFL, "Forest Green")
        anyKeyword(q, "teal", "cyan", "aqua", "టీల్") -> Triple(0xFF0F766EL, 0xFFFFFFFFL, "Deep Teal")
        anyKeyword(q, "blue", "navy", "indigo", "నీలం", "బ్లూ") -> Triple(0xFF1E3A8AL, 0xFFFFFFFFL, "Slate Navy")
        anyKeyword(q, "yellow", "amber", "gold", "పసుపు", "గోల్డ్") -> Triple(0xFFFEF3C7L, 0xFF78350FL, "Warm Amber")
        anyKeyword(q, "orange", "coral", "ఆరెంజ్") -> Triple(0xFFC2410CL, 0xFFFFFFFFL, "Deep Terracotta")
        anyKeyword(q, "purple", "violet", "పర్పుల్") -> Triple(0xFF4338CAL, 0xFFFFFFFFL, "Royal Indigo")
        anyKeyword(q, "red", "maroon", "ఎరుపు", "రెడ్") -> Triple(0xFF991B1BL, 0xFFFFFFFFL, "Crimson")
        anyKeyword(q, "gray", "grey", "slate", "dark", "గ్రే") -> Triple(0xFF334155L, 0xFFFFFFFFL, "Executive Slate")
        else -> Triple(0xFF1E3A8AL, 0xFFFFFFFFL, "Slate Navy")
    }

    // Parses direct executable sheet commands (row styling, AutoFilter, row/col insert, sort, AutoFit, clear format)
    fun detectDirectSheetAction(
        prompt: String,
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        activeRange: String
    ): AiSheetAction? {
        val q = prompt.lowercase(Locale.US).trim()
        if (q.isEmpty()) return null
        val schema = inspectSheetSchema(sheet, evaluated)
        val firstRow = schema.firstDataRowOneBased
        val lastRow = schema.lastRowOneBased.coerceAtLeast(firstRow)

        val matchedCol = schema.columns.firstOrNull { col ->
            col.header.length >= 2 &&
                !col.header.startsWith("Column ") &&
                q.contains(col.header.lowercase(Locale.US))
        } ?: Regex("""\bcol(?:umn)?\s+([a-z]{1,2})\b""").find(q)?.groupValues?.get(1)?.uppercase(Locale.US)?.let { letter ->
            schema.columns.firstOrNull { it.colLetter == letter }
        }
        val targetNumCol = matchedCol?.takeIf { it.numericValues.isNotEmpty() }
            ?: matchedCol
            ?: schema.primaryNumericCol
            ?: schema.columns.lastOrNull()

        // 1. Direct Intent: Style / Color Header or Target Row (check before InsertRows to avoid "row + పెట్టు" collisions)
        val hasStylingCue = anyKeyword(
            q,
            "color", "colour", "background", "bg", "highlight", "fill", "shading", "style",
            "రంగు", "కలర్", "బ్యాక్‌గ్రౌండ్", "బ్యాక్ గ్రౌండ్", "హైలైట్"
        )
        val hasRowOrHeaderCue = anyKeyword(
            q,
            "header", "row", "title", "titles", "heading", "headings", "banner",
            "హెడర్", "రో", "టైటిల్", "టైటిల్స్"
        )
        if (hasStylingCue && hasRowOrHeaderCue && !q.contains("formula") && !q.contains("ఫార్ములా")) {
            val explicitRow = Regex("""(?:at|on|row|రో)\s*(\d+)(?:st|nd|rd|th|వ)?|\b(\d+)(?:st|nd|rd|th|వ)\s*(?:row|రో)""")
                .find(q)
                ?.let { m -> (m.groupValues[1].ifEmpty { m.groupValues[2] }).toIntOrNull() }
            val activeCellRow = SpreadsheetUtils.parseCellKey(activeRange.substringBefore(":"))?.first
            val targetRowIdx = when {
                explicitRow != null -> (explicitRow - 1).coerceAtLeast(0)
                anyKeyword(q, "header", "title", "titles", "heading", "headings", "హెడర్", "టైటిల్", "టైటిల్స్") ->
                    schema.headerRowIndex.takeIf { it >= 0 } ?: (firstRow - 1).coerceAtLeast(0)
                else -> activeCellRow ?: schema.headerRowIndex.takeIf { it >= 0 } ?: 0
            }
            // Span across all populated columns on that row (or overall table columns)
            val rowCols = sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it) }
                .filter { it.first == targetRowIdx }
                .map { it.second }
            val colStart = rowCols.minOrNull() ?: 0
            val colEnd = maxOf(rowCols.maxOrNull() ?: schema.lastColIndex, schema.lastColIndex).coerceAtLeast(colStart)
            val (bgHex, fgHex, colorLabel) = pickRowPalette(q)
            val rowTitle = if (targetRowIdx == schema.headerRowIndex) "Header Row ${targetRowIdx + 1}" else "Row ${targetRowIdx + 1}"
            return AiSheetAction.StyleRow(
                rowIndex = targetRowIdx,
                colStart = colStart,
                colEnd = colEnd,
                bgColorHex = bgHex,
                textColorHex = fgHex,
                bold = true,
                label = "Style $rowTitle ($colorLabel + Bold)"
            )
        }

        // 2. Direct Intent: AutoFilter Header (e.g., "3rd row lo filter pettu")
        val isHeaderFilterIntent = (q.contains("filter") || q.contains("ఫిల్టర్")) &&
            (anyKeyword(q, "row", "రో", "header", "add", "చేయి", "cheyyi", "పెట్టు", "pettu", "at", "on", "3rd", "2nd", "1st", "4th") ||
                Regex("""(\d+)(?:st|nd|rd|th|వ)?\s*(?:row|రో)?""").containsMatchIn(q)) &&
            !anyKeyword(q, "above", "greater", ">", "below", "less", "<", "ekkuva", "filter formula")
        if (isHeaderFilterIntent) {
            val rowNum = Regex("""(\d+)""").find(q)?.groupValues?.get(1)?.toIntOrNull()
                ?: (schema.headerRowIndex.takeIf { it >= 0 }?.plus(1) ?: firstRow)
            val target0Idx = (rowNum - 1).coerceAtLeast(0)
            return AiSheetAction.ApplyFilter(target0Idx, "Apply Filter at Row $rowNum")
        }

        // 3. Direct Intent: Insert Rows (guarded against styling, header, or filter keywords)
        val hasExplicitRowAction = anyKeyword(q, "add", "insert", "యాడ్", "ఇన్సర్ట్", "create", "కొత్త", "పెట్టుకో") ||
            Regex("""\b\d+\s*(?:rows?|రో|రోలు|రోస్)\b""").containsMatchIn(q) ||
            (anyKeyword(q, "పెట్టు", "pettu", "చేయి", "cheyyi") && !anyKeyword(q, "header", "హెడర్", "title", "color", "background"))
        val isInsertRowsIntent = anyKeyword(q, "row", "rows", "రో", "రోలు", "రోస్") &&
            hasExplicitRowAction &&
            !hasStylingCue &&
            !q.contains("formula") && !q.contains("ఫార్ములా") && !q.contains("filter") && !q.contains("ఫిల్టర్")
        if (isInsertRowsIntent) {
            val countMatch = Regex("""(\d+)\s*(?:rows?|రో|రోలు|రోస్)""").find(q)
            val count = countMatch?.groupValues?.get(1)?.toIntOrNull()
                ?: Regex("""\b(?:add|insert|యాడ్)\s+(\d+)\b""").find(q)?.groupValues?.get(1)?.toIntOrNull()
                ?: 1
            val explicitRow = Regex("""(?:at|on|after|row|రో)\s*(\d+)(?:st|nd|rd|th|వ)?""").findAll(q)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .firstOrNull { it != count || countMatch == null }
            val targetRow = (explicitRow?.let { it - 1 } ?: (lastRow - 1)).coerceAtLeast(0)
            val safeCount = count.coerceIn(1, 50)
            return AiSheetAction.InsertRows(targetRow, safeCount, "Insert $safeCount Rows at Row ${targetRow + 1}")
        }

        // 4. Direct Intent: Insert Columns
        val isInsertColsIntent = anyKeyword(q, "col", "cols", "column", "columns", "కాలమ్", "కాలమ్స్") &&
            (anyKeyword(q, "add", "insert", "యాడ్", "ఇన్సర్ట్", "create") ||
                Regex("""\b\d+\s*(?:cols?|columns?|కాలమ్|కాలమ్స్)\b""").containsMatchIn(q)) &&
            !hasStylingCue &&
            !q.contains("formula") && !q.contains("ఫార్ములా") && !q.contains("filter") && !q.contains("ఫిల్టర్")
        if (isInsertColsIntent) {
            val countMatch = Regex("""(\d+)\s*(?:cols?|columns?|కాలమ్|కాలమ్స్)""").find(q)
            val count = countMatch?.groupValues?.get(1)?.toIntOrNull()
                ?: Regex("""\b(?:add|insert|యాడ్)\s+(\d+)\b""").find(q)?.groupValues?.get(1)?.toIntOrNull()
                ?: 1
            val safeCount = count.coerceIn(1, 20)
            val targetCol = (schema.lastColIndex + 1).coerceAtLeast(0)
            return AiSheetAction.InsertCols(targetCol, safeCount, "Insert $safeCount Columns")
        }

        // 5. Direct Intent: Sort Column
        if ((anyKeyword(q, "sort", "సార్ట్", "arrange") && anyKeyword(q, "col", "column", "కాలమ్", "రో", "table", "data")) &&
            !q.contains("formula") && !q.contains("ఫార్ములా")
        ) {
            val desc = anyKeyword(q, "desc", "descending", "high", "top", "తగ్గు", "reverse")
            val colIdx = targetNumCol?.colIndex ?: 0
            val colName = targetNumCol?.colLetter ?: "A"
            return AiSheetAction.SortColumn(colIdx, !desc, "Sort Column $colName (${if (desc) "Z-A" else "A-Z"})")
        }

        // 6. Direct Intent: AutoFit
        if (anyKeyword(q, "autofit", "auto fit", "ఆటోఫిట్")) {
            val isCol = !q.contains("row") && !q.contains("రో")
            val idx = if (isCol) (targetNumCol?.colIndex ?: 0) else (lastRow - 1).coerceAtLeast(0)
            return AiSheetAction.AutoFit(isCol, idx, if (isCol) "AutoFit Column ${targetNumCol?.colLetter ?: "A"}" else "AutoFit Row ${idx + 1}")
        }

        // 7. Direct Intent: Clear Format
        if (anyKeyword(q, "clear format", "clear formatting", "ఫార్మాట్ క్లియర్", "ఫార్మాటింగ్ క్లియర్", "format remove")) {
            return AiSheetAction.ClearFormat("Clear Formatting")
        }

        return null
    }

    // Direct Intent detector for Word documents (Insert Table, Page Break, Clear Formatting)
    fun detectDirectDocAction(prompt: String): AiDocAction? {
        val q = prompt.lowercase(Locale.US).trim()
        if (q.isEmpty()) return null

        // 1. Table Intent (e.g., "insert 3x4 table", "table pettu", "టేబుల్ యాడ్ చెయ్యి")
        if (anyKeyword(q, "table", "టేబుల్", "tabular", "గ్రిడ్")) {
            val dimensions = Regex("""(\d+)\s*(?:x|by|\*|×|కాలమ్స్?|రోస్?)\s*(\d+)""").find(q)
            val rows = dimensions?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 20)
                ?: Regex("""(\d+)\s*(?:rows?|రో|రోలు)""").find(q)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 20)
                ?: 3
            val cols = dimensions?.groupValues?.get(2)?.toIntOrNull()?.coerceIn(1, 10)
                ?: Regex("""(\d+)\s*(?:cols?|columns?|కాలమ్|కాలమ్స్)""").find(q)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 10)
                ?: 3
            return AiDocAction.InsertTable(rows, cols, "Insert ${rows}×${cols} Table")
        }

        // 2. Page Break Intent
        if (anyKeyword(q, "page break", "పేజ్ బ్రేక్", "పేజీ విభజన", "break", "new page", "కొత్త పేజీ")) {
            return AiDocAction.InsertPageBreak("Insert Page Break")
        }

        // 3. Clear Formatting Intent
        if (anyKeyword(q, "clear format", "clear formatting", "ఫార్మాట్ క్లియర్", "ఫార్మాటింగ్ క్లియర్", "format remove", "remove styling")) {
            return AiDocAction.ClearFormatting("Clear Formatting")
        }

        return null
    }

    // Pure Zero-RAM Telugu / Tanglish / English Excel formula generator & schema-aware data analyzer
    fun generateZeroRamExcelReply(
        prompt: String,
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        activeRange: String
    ): AiReply {
        val q = prompt.lowercase(Locale.US).trim()
        val schema = inspectSheetSchema(sheet, evaluated)
        val firstRow = schema.firstDataRowOneBased
        val lastRow = schema.lastRowOneBased.coerceAtLeast(firstRow)

        // Match column explicitly mentioned by header name or column letter (e.g., "total sales", "avg price")
        val matchedCol = schema.columns.firstOrNull { col ->
            col.header.length >= 2 &&
                !col.header.startsWith("Column ") &&
                q.contains(col.header.lowercase(Locale.US))
        } ?: Regex("""\bcol(?:umn)?\s+([a-z]{1,2})\b""").find(q)?.groupValues?.get(1)?.uppercase(Locale.US)?.let { letter ->
            schema.columns.firstOrNull { it.colLetter == letter }
        }

        val targetNumCol = matchedCol?.takeIf { it.numericValues.isNotEmpty() }
            ?: matchedCol
            ?: schema.primaryNumericCol
            ?: schema.columns.lastOrNull()
        val targetColLetter = targetNumCol?.colLetter ?: "C"
        val targetEndRow = (targetNumCol?.lastRowOneBased ?: lastRow).coerceAtLeast(firstRow)

        // Execute direct worksheet intents parsed from English, Telugu, or Tanglish prompts
        detectDirectSheetAction(prompt, sheet, evaluated, activeRange)?.let { action ->
            val description = when (action) {
                is AiSheetAction.StyleRow -> {
                    val startRef = SpreadsheetUtils.toCellKey(action.rowIndex, action.colStart)
                    val endRef = SpreadsheetUtils.toCellKey(action.rowIndex, action.colEnd)
                    "Row ${action.rowIndex + 1} ($startRef:$endRef) హెడర్ టైటిల్స్‌కు బ్యాక్‌గ్రౌండ్ కలర్ & బోల్డ్ ఫార్మాట్ అప్లై చేయడానికి సిద్ధం.\nక్రింది '⚡ Run' బటన్ నొక్కితే వెంటనే షీట్‌లో కలర్ మారుతుంది!"
                }
                is AiSheetAction.ApplyFilter ->
                    "Row ${action.headerRow + 1} వద్ద AutoFilter dropdown ఏర్పాటు చేయడానికి సిద్ధం.\nక్రింది '⚡ Run' బటన్ నొక్కితే వెంటనే షీట్‌లో ఫిల్టర్ యాక్టివేట్ అవుతుంది!"
                is AiSheetAction.InsertRows ->
                    "Row ${action.atRow + 1} వద్ద ${action.count} కొత్త రో(లు) ఇన్సర్ట్ చేయడానికి సిద్ధంగా ఉంది.\nక్రింది '⚡ Run' బటన్ నొక్కితే నేరుగా షీట్‌లో రోస్ యాడ్ అవుతాయి."
                is AiSheetAction.InsertCols ->
                    "${action.count} కొత్త కాలమ్(లు) ఇన్సర్ట్ చేయడానికి సిద్ధంగా ఉంది.\nక్రింది '⚡ Run' బటన్ నొక్కితే నేరుగా కాలమ్స్ యాడ్ అవుతాయి."
                is AiSheetAction.SortColumn -> {
                    val colName = SpreadsheetUtils.colIndexToName(action.colIndex)
                    "Column $colName ని ${if (!action.ascending) "Descending (Z-A)" else "Ascending (A-Z)"} ఆర్డర్‌లో సార్ట్ చేయడానికి సిద్ధం.\nక్రింది '⚡ Run' బటన్ నొక్కండి."
                }
                is AiSheetAction.AutoFit ->
                    "${if (action.isCol) "Column ${SpreadsheetUtils.colIndexToName(action.index)}" else "Row ${action.index + 1}"} పరిమాణాన్ని కంటెంట్‌కి తగ్గట్టుగా AutoFit చేయడానికి సిద్ధం.\nక్రింది '⚡ Run' బటన్ నొక్కండి."
                is AiSheetAction.ClearFormat ->
                    "సెల్స్‌లోని రంగులు, బోర్డర్ల ఫార్మాటింగ్‌ను మాత్రమే క్లియర్ చేసి అసలైన డేటాను భద్రపరచడానికి సిద్ధం.\nక్రింది '⚡ Run' బటన్ నొక్కండి."
                is AiSheetAction.DeleteRows ->
                    "ఎంచుకున్న రోస్ తొలగించడానికి సిద్ధం.\nక్రింది '⚡ Run' బటన్ నొక్కండి."
                is AiSheetAction.DeleteCols ->
                    "ఎంచుకున్న కాలమ్స్ తొలగించడానికి సిద్ధం.\nక్రింది '⚡ Run' బటన్ నొక్కండి."
            }
            return AiReply(
                text = description,
                sourceTierLabel = AiTier.ZERO_RAM.label,
                suggestedAction = action
            )
        }

        val sampleRange = if (activeRange.contains(":")) {
            activeRange
        } else {
            "$targetColLetter$firstRow:$targetColLetter$targetEndRow"
        }

        val textCol = schema.primaryTextCol
        val textColLetter = textCol?.colLetter ?: "A"
        val textEndRow = (textCol?.lastRowOneBased ?: lastRow).coerceAtLeast(firstRow)
        val textRange = "$textColLetter$firstRow:$textColLetter$textEndRow"
        val sampleCategory = textCol?.textSamples?.firstOrNull()?.replace("\"", "") ?: "Item"

        val tableEndCol = SpreadsheetUtils.colIndexToName(schema.lastColIndex.coerceAtLeast(1))
        val tableRange = "A$firstRow:$tableEndCol$lastRow"

        // Detect quick data insights summary
        if (anyKeyword(q, "analyze", "insight", "summary", "report", "overview", "వివరాలు", "సారాంశం", "చూడు")) {
            val colSums = schema.columns.mapNotNull { col ->
                if (col.numericValues.size < 2) null
                else {
                    val s = EvalValue.Num(col.numericValues.sum()).asPlainString()
                    val avg = EvalValue.Num(col.numericValues.average()).asPlainString()
                    val hi = EvalValue.Num(col.numericValues.maxOrNull() ?: 0.0).asPlainString()
                    val lo = EvalValue.Num(col.numericValues.minOrNull() ?: 0.0).asPlainString()
                    "• ${col.header} (${col.colLetter}$firstRow:${col.colLetter}${col.lastRowOneBased}) → Total: $s | Avg: $avg | Min: $lo | Max: $hi"
                }
            }
            val body = if (colSums.isEmpty()) {
                "No numeric columns found yet in ${sheet.name}. Add numeric data and ask again!"
            } else {
                "Sheet \"${sheet.name}\" Instant Analysis ($lastRow rows):\n" + colSums.joinToString("\n")
            }
            val suggested = targetNumCol?.let { "=SUM(${it.colLetter}$firstRow:${it.colLetter}${it.lastRowOneBased})" }
            return AiReply(body, suggested, AiTier.ZERO_RAM.label)
        }

        val liveTotal = targetNumCol?.numericValues?.takeIf { it.isNotEmpty() }?.let { EvalValue.Num(it.sum()).asPlainString() }
        val liveAvg = targetNumCol?.numericValues?.takeIf { it.isNotEmpty() }?.let { EvalValue.Num(it.average()).asPlainString() }
        val liveMax = targetNumCol?.numericValues?.takeIf { it.isNotEmpty() }?.let { EvalValue.Num(it.maxOrNull() ?: 0.0).asPlainString() }
        val liveMin = targetNumCol?.numericValues?.takeIf { it.isNotEmpty() }?.let { EvalValue.Num(it.minOrNull() ?: 0.0).asPlainString() }
        val sortColIndex = ((targetNumCol?.colIndex ?: 1) + 1).coerceAtLeast(1)

        val (formula, explanation) = when {
            anyKeyword(q, "unique", "distinct", "duplicates remove", "యూనిక్", "విడిగా") -> {
                val uRange = if (activeRange.contains(":")) activeRange else textRange
                "=UNIQUE($uRange)" to "Spills all unique values from $uRange across separate rows (dynamic array)."
            }
            anyKeyword(q, "sort", "order", "rank", "desc", "ఆర్డర్", "సార్ట్") -> {
                val desc = anyKeyword(q, "desc", "high", "top", "పెద్ద", "తగ్గు")
                "=SORT($tableRange, $sortColIndex, ${if (desc) -1 else 1})" to "Sorts $tableRange dynamically by column $sortColIndex (${if (desc) "highest first" else "lowest first"})."
            }
            anyKeyword(q, "filter", "above", "greater", "ekkuva", "ఎక్కువ", "ఫిల్టర్") -> {
                val isHeaderFilterRequest = Regex("""\b(at|on|row|header|add\s+filter|enable\s+filter|turn\s+on\s+filter)\b""").containsMatchIn(q) &&
                    !anyKeyword(q, "above", "greater", ">", "below", "less", "<", "ekkuva")
                if (isHeaderFilterRequest) {
                    val rowNum = Regex("""(\d+)""").find(q)?.groupValues?.get(1) ?: firstRow.toString()
                    return AiReply(
                        "To add AutoFilter arrows on Row $rowNum without causing #SPILL!, tap any cell in Row $rowNum (e.g. A$rowNum) and tap Data → Filter. All rows above Row $rowNum stay locked as title rows.",
                        null,
                        AiTier.ZERO_RAM.label
                    )
                }
                val numMatch = Regex("""(\d+(?:\.\d+)?)""").find(q)?.groupValues?.get(1)
                if (numMatch != null) {
                    "=FILTER($tableRange, $sampleRange>$numMatch, \"No Match\")" to "Dynamically spills every row from $tableRange where $sampleRange exceeds $numMatch. Insert into an empty cell to avoid #SPILL!."
                } else {
                    // Extract literal text filter term (e.g., "filter bhogapuram") and match against sheet text columns
                    val filterTerm = prompt.trim()
                        .replace(Regex("""\b(filter|only|rows|row|for|where|with|show|equals|is|in|the|by|values?|records?|data)\b""", RegexOption.IGNORE_CASE), " ")
                        .replace(Regex("""[=:"'`]+"""), " ")
                        .trim()
                        .replace(Regex("""\s+"""), " ")
                    if (filterTerm.isNotBlank()) {
                        val termCol = schema.columns.firstOrNull { col ->
                            col.textSamples.any { it.contains(filterTerm, ignoreCase = true) }
                        } ?: schema.primaryTextCol ?: textCol
                        val colLetter = termCol?.colLetter ?: textColLetter
                        val colEndRow = (termCol?.lastRowOneBased ?: lastRow).coerceAtLeast(firstRow)
                        val exactSample = termCol?.textSamples?.firstOrNull { it.equals(filterTerm, ignoreCase = true) } ?: filterTerm
                        val safeTerm = exactSample.replace("\"", "")
                        "=FILTER($tableRange, ISNUMBER(SEARCH(\"$safeTerm\", $colLetter$firstRow:$colLetter$colEndRow)), \"No Match\")" to
                            "Dynamically spills every row from $tableRange where $colLetter$firstRow:$colLetter$colEndRow contains \"$safeTerm\". Insert into an empty cell to avoid #SPILL!."
                    } else {
                        "=FILTER($tableRange, $sampleRange>5000, \"No Match\")" to "Dynamically spills every row from $tableRange where $sampleRange exceeds 5000. Insert into an empty cell to avoid #SPILL!."
                    }
                }
            }
            anyKeyword(q, "sequence", "serial", "1 to", "number list", "సీక్వెన్స్") -> {
                val count = Regex("""(\d+)""").find(q)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 50) ?: 10
                "=SEQUENCE($count, 1, 1, 1)" to "Spills serial numbers 1 through $count vertically."
            }
            anyKeyword(q, "transpose", "flip", "rotate", "row to col", "తిప్పు") ->
                "=TRANSPOSE($tableRange)" to "Flips rows into columns dynamically for $tableRange."
            anyKeyword(q, "textsplit", "split", "comma", "విభజించు") ->
                "=TEXTSPLIT(${activeRange.substringBefore(":")}, \",\")" to "Splits comma-separated text in ${activeRange.substringBefore(":")} across separate cells."
            anyKeyword(q, "vstack", "combine", "merge tables", "కలుపు") -> {
                val half = ((firstRow + lastRow) / 2).coerceAtLeast(firstRow + 1)
                "=VSTACK(A$firstRow:$tableEndCol$half, A${half + 1}:$tableEndCol$lastRow)" to "Stacks two table ranges vertically into one dynamic spilled range."
            }
            anyKeyword(q, "index", "match", "two way", "reverse lookup") ->
                "=INDEX($sampleRange, MATCH(\"$sampleCategory\", $textRange, 0))" to "Precision INDEX/MATCH lookup finding \"$sampleCategory\" in $textRange and returning the matching cell from $sampleRange."
            anyKeyword(q, "xlookup", "vlookup", "lookup", "search", "వెతుకు", "కనుక్కో") ->
                "=XLOOKUP(\"$sampleCategory\", $textRange, $sampleRange, \"Not Found\")" to "Exact modern lookup finding \"$sampleCategory\" in $textRange and returning $sampleRange."
            anyKeyword(q, "cagr", "growth rate", "annual growth") -> {
                val firstCell = "$targetColLetter$firstRow"
                val lastCell = "$targetColLetter$targetEndRow"
                val periods = (targetEndRow - firstRow).coerceAtLeast(1)
                "=ROUND((POWER($lastCell/$firstCell, 1/$periods)-1)*100, 2)" to "Calculates Compound Annual Growth Rate (%) between $firstCell and $lastCell over $periods period(s)."
            }
            anyKeyword(q, "datedif", "days between", "age", "tenure", "duration") -> {
                val ref = activeRange.substringBefore(":")
                "=DATEDIF($ref, TODAY(), \"D\")" to "Calculates exact elapsed days between $ref and today's date."
            }
            anyKeyword(q, "clean text", "trim", "proper", "capitalize") -> {
                val ref = activeRange.substringBefore(":")
                "=PROPER(TRIM($ref))" to "Trims extra whitespace and applies Title Case formatting to $ref."
            }
            anyKeyword(q, "gst", "tax", "18%", "జీఎస్టీ") -> {
                val rate = Regex("""(\d{1,2})\s*%""").find(q)?.groupValues?.get(1)?.toDoubleOrNull()?.div(100.0) ?: 0.18
                val ref = activeRange.substringBefore(":")
                "=ROUND($ref*$rate, 2)" to "Calculates ${(rate * 100).toInt()}% GST tax on $ref rounded to 2 decimal places."
            }
            anyKeyword(q, "emi", "loan", "pmt", "లోన్", "వడ్డీ") ->
                "=ROUND(ABS(PMT(0.095/12, 60, 500000)), 2)" to "Monthly loan EMI for ₹5,00,000 at 9.5% p.a. over 60 months."
            anyKeyword(q, "countifs", "multi count") ->
                "=COUNTIFS($textRange, \"$sampleCategory\", $sampleRange, \">0\")" to "Counts rows where $textRange matches \"$sampleCategory\" and $sampleRange is positive."
            anyKeyword(q, "countif", "how many", "frequency", "occurrences") ->
                "=COUNTIF($textRange, \"$sampleCategory\")" to "Counts rows in $textRange matching \"$sampleCategory\"."
            anyKeyword(q, "sumifs", "multi sum") ->
                "=SUMIFS($sampleRange, $textRange, \"$sampleCategory\", $sampleRange, \">0\")" to "Sums positive values in $sampleRange where $textRange matches \"$sampleCategory\"."
            anyKeyword(q, "sumif", "condition sum", "if total", "category total") ->
                "=SUMIF($textRange, \"$sampleCategory\", $sampleRange)" to "Sums $sampleRange where $textRange equals \"$sampleCategory\"."
            anyKeyword(q, "if condition", "pass fail", "check status", "grade") -> {
                val ref = activeRange.substringBefore(":")
                "=IF($ref>=50, \"Pass\", \"Review\")" to "Returns \"Pass\" when $ref is 50 or more, otherwise \"Review\"."
            }
            anyKeyword(q, "sum", "total", "add", "mottam", "మొత్తం", "కూడు") -> {
                val extra = if (liveTotal != null) " (Current value: $liveTotal)" else ""
                "=SUM($sampleRange)" to "Adds all numeric values inside $sampleRange$extra."
            }
            anyKeyword(q, "avg", "average", "mean", "సగటు") -> {
                val extra = if (liveAvg != null) " (Current value: $liveAvg)" else ""
                "=AVERAGE($sampleRange)" to "Calculates the arithmetic average of $sampleRange$extra."
            }
            anyKeyword(q, "max", "highest", "largest", "biggest", "గరిష్టం", "పెద్దది") -> {
                val extra = if (liveMax != null) " (Current value: $liveMax)" else ""
                "=MAX($sampleRange)" to "Returns the largest number in $sampleRange$extra."
            }
            anyKeyword(q, "min", "lowest", "smallest", "గనిష్టం", "కనిష్టం", "చిన్నది") -> {
                val extra = if (liveMin != null) " (Current value: $liveMin)" else ""
                "=MIN($sampleRange)" to "Returns the smallest number in $sampleRange$extra."
            }
            anyKeyword(q, "count", "entries", "rows", "లెక్కించు") ->
                "=COUNTA($sampleRange)" to "Counts all non-empty entries in $sampleRange."
            else ->
                "=SUM($sampleRange)" to "Try asking in English, Telugu, or Tanglish (e.g., \"total ${targetNumCol?.header ?: "sales"}\", \"unique values\", \"filter > 5000\", \"sort desc\", \"gst 18%\", \"loan emi\", or \"analyze sheet\")."
        }

        return AiReply(
            text = "$explanation\nTap \"Insert Formula\" to place $formula directly into the active cell.",
            suggestedFormula = formula,
            sourceTierLabel = AiTier.ZERO_RAM.label
        )
    }

    // Pure Zero-RAM Word assistant using pure-Kotlin TF-IDF sentence/paragraph ranking, typo repair, action extraction & drafting
    fun generateZeroRamDocsReply(prompt: String, documentText: String): AiReply {
        val cleanPrompt = prompt.trim()
        val q = cleanPrompt.lowercase(Locale.US)
        val cleanDoc = documentText.trim()

        // 1. Direct Intent: Insert Table
        if (anyKeyword(q, "table", "టేబుల్", "insert table", "add table")) {
            val dimensionsMatch = Regex("""(\d+)\s*(?:x|by|\*)\s*(\d+)""", RegexOption.IGNORE_CASE).find(q)
            val rows = dimensionsMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 20)
                ?: Regex("""(\d+)\s*(?:rows?|రో|రోలు)""").find(q)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 20)
                ?: 3
            val cols = dimensionsMatch?.groupValues?.get(2)?.toIntOrNull()?.coerceIn(1, 10)
                ?: Regex("""(\d+)\s*(?:cols?|columns?|కాలమ్|కాలమ్స్)""").find(q)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 10)
                ?: 3
            val action = AiDocAction.InsertTable(rows, cols, "Insert ${rows}×${cols} Table")
            return AiReply(
                text = "${rows}×${cols} టేబుల్‌ను డాక్యుమెంట్‌లో ఇన్సర్ట్ చేయడానికి సిద్ధం.\nక్రింది '⚡ Execute' బటన్ నొక్కండి.",
                sourceTierLabel = AiTier.ZERO_RAM.label,
                suggestedDocAction = action
            )
        }

        // 2. Direct Intent: Insert Page Break
        if (anyKeyword(q, "page break", "break", "పేజ్ బ్రేక్", "పేజీ విభజన")) {
            val action = AiDocAction.InsertPageBreak("Insert Page Break")
            return AiReply(
                text = "కొత్త పేజీ విభజన (Page Break) జోడించడానికి సిద్ధం.\nక్రింది '⚡ Execute' బటన్ నొక్కండి.",
                sourceTierLabel = AiTier.ZERO_RAM.label,
                suggestedDocAction = action
            )
        }

        // 3. Direct Intent: Clear Formatting
        if (anyKeyword(q, "clear format", "clear formatting", "ఫార్మాట్ క్లియర్")) {
            val action = AiDocAction.ClearFormatting("Clear Formatting")
            return AiReply(
                text = "డాక్యుమెంట్‌లో ఫార్మాటింగ్ క్లియర్ చేయడానికి సిద్ధం.\nక్రింది '⚡ Execute' బటన్ నొక్కండి.",
                sourceTierLabel = AiTier.ZERO_RAM.label,
                suggestedDocAction = action
            )
        }

        val reply = when {
            anyKeyword(q, "summar", "short", "tl;dr", "executive", "సారాంశం") -> {
                if (cleanDoc.isBlank()) {
                    "Document is empty. Add paragraphs first and tap Summarize."
                } else {
                    val sentences = splitSentences(cleanDoc)
                    val ranked = rankSentencesTfIdf(sentences, limit = 4)
                    val words = cleanDoc.split(Regex("""\s+""")).count { it.isNotBlank() }
                    if (ranked.isEmpty()) cleanDoc
                    else "Executive Summary ($words words → ${ranked.size} key points):\n" +
                        ranked.joinToString("\n") { "• $it" }
                }
            }
            anyKeyword(q, "action item", "todo", "to-do", "task", "deadline", "next step") -> {
                if (cleanDoc.isBlank()) {
                    "Document is empty. Add notes or meeting minutes first to extract action items."
                } else {
                    val sentences = splitSentences(cleanDoc)
                    val actionMarkers = listOf(
                        "must", "need to", "should", "will ", "action", "todo", "deadline",
                        "due ", "by ", "assign", "complete", "submit", "review", "prepare", "send", "verify", "approve"
                    )
                    val dateRegex = Regex("""\b(?:\d{1,2}[-/]\d{1,2}[-/]\d{2,4}|\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*)\b""", RegexOption.IGNORE_CASE)
                    val picked = sentences.filter { s ->
                        val sl = s.lowercase(Locale.US)
                        actionMarkers.any { sl.contains(it) } || dateRegex.containsMatchIn(s)
                    }.take(6)
                    if (picked.isEmpty()) {
                        val fallback = rankSentencesTfIdf(sentences, limit = 3)
                        "Suggested Follow-Ups:\n" + fallback.joinToString("\n") { "• Review: $it" }
                    } else {
                        "Extracted Action Items & Dates:\n" + picked.joinToString("\n") { "☐ $it" }
                    }
                }
            }
            anyKeyword(q, "grammar", "fix", "proof", "polish", "clean", "spell") -> {
                if (cleanDoc.isBlank()) {
                    "Nothing to proofread yet."
                } else {
                    val fixed = proofreadText(cleanDoc)
                    fixed
                }
            }
            anyKeyword(q, "concise", "shorten", "tighten", "brief") -> {
                if (cleanDoc.isBlank()) {
                    "Add text to the document first so I can make it concise."
                } else {
                    val sentences = splitSentences(cleanDoc)
                    val top = rankSentencesTfIdf(sentences, limit = (sentences.size / 2).coerceIn(2, 5))
                    top.joinToString(" ")
                }
            }
            anyKeyword(q, "expand", "elaborate", "detail") -> {
                val base = cleanDoc.ifBlank { cleanPrompt }
                val keywords = extractTopKeywords(base, 4).joinToString(", ").ifBlank { "core objectives" }
                "$base\n\nDetailed Context:\nThis section outlines the key deliverables, timeline, and ownership for $keywords. Each milestone should include measurable acceptance criteria, clear review checkpoints, and stakeholder sign-off before final release."
            }
            anyKeyword(q, "formal", "letter", "leave", "email", "memo", "application", "request") -> {
                val topic = cleanPrompt
                    .replace(Regex("""^(write|draft|create|make)\s+(a|an)?\s*""", RegexOption.IGNORE_CASE), "")
                    .ifBlank { "official approval" }
                val contextHint = if (cleanDoc.isNotBlank()) {
                    val key = extractTopKeywords(cleanDoc, 3).joinToString(", ")
                    if (key.isNotBlank()) " Specifically, this covers $key as outlined in the attached notes." else ""
                } else ""
                "Subject: Formal Request — ${topic.replaceFirstChar { it.uppercase() }}\n\nRespected Sir/Madam,\n\nI am writing to formally request your consideration regarding $topic.$contextHint All relevant details and supporting records have been reviewed and attached for your reference.\n\nThank you for your time and support.\n\nSincerely,\n[Your Name]"
            }
            anyKeyword(q, "bullet", "points", "list", "outline", "పాయింట్లు") -> {
                val lines = splitSentences(cleanDoc)
                if (lines.isEmpty()) {
                    val topic = extractTopKeywords(cleanPrompt, 3).joinToString(" & ").ifBlank { cleanPrompt }
                    "• Objective: Define clear scope for $topic\n• Execution: Assign owners and target milestones\n• Verification: Review deliverables and finalize export"
                } else {
                    lines.take(8).joinToString("\n") { "• $it" }
                }
            }
            else -> {
                // Document-grounded Q&A via TF-IDF + token overlap when document has matching context
                val paragraphs = cleanDoc.split(Regex("""\n{2,}"""))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                val docMatches = if (paragraphs.isNotEmpty()) rankQueryMatches(cleanPrompt, paragraphs, limit = 3) else emptyList()
                val looksLikeQuestion = cleanPrompt.contains("?") || anyKeyword(
                    q, "what", "who", "when", "where", "why", "how", "which", "find", "explain", "tell me", "according"
                )
                if (docMatches.isNotEmpty() && (looksLikeQuestion || cleanDoc.length > 80)) {
                    "Based on your document:\n\n" + docMatches.joinToString("\n\n") { "• $it" }
                } else {
                    val keywords = extractTopKeywords(cleanPrompt, 4).joinToString(", ").ifBlank { cleanPrompt }
                    "Draft — ${cleanPrompt.replaceFirstChar { it.uppercase() }}\n\nOverview:\nEstablish clear goals, responsibilities, and measurable outcomes for $keywords.\n\nKey Action Plan:\n• Scope & Requirements: Finalize core specifications and priorities\n• Timeline & Ownership: Assign owners with clear target dates\n• Review & Delivery: Validate quality and share final document"
                }
            }
        }
        return AiReply(reply, null, AiTier.ZERO_RAM.label)
    }

    // Pure Zero-RAM PowerPoint assistant: Speaker Notes, Condensed Bullets, New Slide Creation, Deck Review
    fun generateZeroRamSlidesReply(
        prompt: String,
        deck: SlideDeck,
        activeSlideIndex: Int
    ): AiReply {
        val cleanPrompt = prompt.trim()
        val q = cleanPrompt.lowercase(Locale.US)
        val safeIdx = activeSlideIndex.coerceIn(0, (deck.slides.size - 1).coerceAtLeast(0))
        val slide = deck.slides.getOrElse(safeIdx) { SlidePage() }
        val textPieces = slide.elements.mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }
        val titleLine = textPieces.firstOrNull()?.lines()?.firstOrNull()?.take(70) ?: "Slide ${safeIdx + 1}"
        val bodyLines = textPieces.drop(1).flatMap { it.lines() }.map { it.trim().removePrefix("•").trim() }.filter { it.isNotBlank() }

        return when {
            anyKeyword(q, "speaker note", "notes", "talking point", "script", "narrate") -> {
                val points = if (bodyLines.isNotEmpty()) bodyLines.take(4) else listOf("Introduce $titleLine", "Highlight the key impact", "Transition smoothly to the next slide")
                val notes = buildString {
                    append("Opening: Start by framing \"$titleLine\" for the audience.\n")
                    points.forEachIndexed { idx, p ->
                        append("${idx + 1}. Expand on: $p\n")
                    }
                    append("Closing: Summarize the main takeaway before advancing.")
                }.trim()
                AiReply(
                    text = notes,
                    sourceTierLabel = AiTier.ZERO_RAM.label,
                    suggestedNotes = notes
                )
            }
            anyKeyword(q, "review", "audit", "check", "feedback", "summar") -> {
                val totalSlides = deck.slides.size
                val hiddenCount = deck.slides.count { it.isHidden }
                val missingNotes = deck.slides.count { it.speakerNotes.isBlank() }
                val denseSlides = deck.slides.mapIndexedNotNull { idx, s ->
                    val words = s.elements.sumOf { el -> el.text.split(Regex("""\s+""")).count { it.isNotBlank() } }
                    if (words > 65) "Slide ${idx + 1} ($words words)" else null
                }
                val review = buildString {
                    append("Deck Audit (${deck.slides.size} slides • ${deck.aspectRatio.label}):\n")
                    append("• Missing speaker notes: $missingNotes / $totalSlides slides\n")
                    if (hiddenCount > 0) append("• Hidden slides: $hiddenCount\n")
                    if (denseSlides.isNotEmpty()) append("• Text-heavy slides to tighten: ${denseSlides.joinToString(", ")}\n")
                    else append("• Text density looks clean and scannable across slides!\n")
                    append("Tip: Tap \"Speaker Notes\" or \"Tighten Bullets\" to polish Slide ${safeIdx + 1}.")
                }.trim()
                AiReply(text = review, sourceTierLabel = AiTier.ZERO_RAM.label)
            }
            anyKeyword(q, "tighten", "bullet", "condense", "polish", "short", "improve") -> {
                val allLines = textPieces.flatMap { splitSentences(it) }.ifEmpty { listOf("Define core objective", "Show measurable impact", "Confirm next steps") }
                val concise = allLines.take(5).joinToString("\n") { line ->
                    val trimmed = line.removePrefix("•").trim()
                    val words = trimmed.split(Regex("""\s+""")).take(12).joinToString(" ")
                    "• $words"
                }
                AiReply(
                    text = concise,
                    sourceTierLabel = AiTier.ZERO_RAM.label
                )
            }
            else -> {
                // Generate a ready-to-insert SlidePage tailored to the prompt topic
                val topic = cleanPrompt
                    .replace(Regex("""^(create|add|make|generate|build)\s+(a\s+)?(new\s+)?slide\s*(on|about|for)?\s*""", RegexOption.IGNORE_CASE), "")
                    .trim()
                    .ifBlank { "Key Highlights" }
                    .replaceFirstChar { it.uppercase() }
                val kws = extractTopKeywords(topic, 3)
                val bullets = listOf(
                    "Core Focus: Clear overview of $topic",
                    "Key Drivers: ${kws.joinToString(" • ").ifBlank { "Strategy, Execution & Quality" }}",
                    "Impact & Metrics: Track measurable milestones weekly",
                    "Next Action: Finalize owners and timeline"
                )
                val bodyText = bullets.joinToString("\n") { "• $it" }
                val preset = SlideThemes.byId(deck.themeId)
                val generatedSlide = SlidePage(
                    layout = SlideLayout.TITLE_CONTENT,
                    backgroundHex = preset.bgHex,
                    transition = SlideTransition.SLIDE,
                    speakerNotes = "Walk through $topic covering strategy, metrics, and immediate next steps.",
                    elements = listOf(
                        SlideElement(
                            kind = SlideElementKind.TEXT,
                            x = 0.07f, y = 0.10f, width = 0.86f, height = 0.16f,
                            text = topic.take(64),
                            fontSizeSp = 22f,
                            bold = true,
                            textColorHex = preset.titleHex
                        ),
                        SlideElement(
                            kind = SlideElementKind.TEXT,
                            x = 0.07f, y = 0.30f, width = 0.86f, height = 0.56f,
                            text = bodyText,
                            fontSizeSp = 14f,
                            textColorHex = preset.bodyHex
                        )
                    )
                )
                AiReply(
                    text = "Title: $topic\n$bodyText",
                    sourceTierLabel = AiTier.ZERO_RAM.label,
                    suggestedSlide = generatedSlide,
                    suggestedNotes = generatedSlide.speakerNotes
                )
            }
        }
    }

    private fun buildSlideFromReply(replyText: String, themeId: String): SlidePage {
        val lines = replyText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val title = lines.firstOrNull()
            ?.removePrefix("Title:")
            ?.removePrefix("#")
            ?.trim()
            ?.take(72)
            ?: "Generated Slide"
        val bodyLines = lines.drop(1).take(6).map { l ->
            val cleaned = l.removePrefix("- ").removePrefix("* ").removePrefix("• ").trim()
            "• $cleaned"
        }.ifEmpty { listOf("• ${replyText.take(140)}") }
        val preset = SlideThemes.byId(themeId)
        return SlidePage(
            layout = SlideLayout.TITLE_CONTENT,
            backgroundHex = preset.bgHex,
            transition = SlideTransition.SLIDE,
            elements = listOf(
                SlideElement(
                    kind = SlideElementKind.TEXT,
                    x = 0.07f, y = 0.10f, width = 0.86f, height = 0.16f,
                    text = title,
                    fontSizeSp = 22f,
                    bold = true,
                    textColorHex = preset.titleHex
                ),
                SlideElement(
                    kind = SlideElementKind.TEXT,
                    x = 0.07f, y = 0.30f, width = 0.86f, height = 0.56f,
                    text = bodyLines.joinToString("\n"),
                    fontSizeSp = 14f,
                    textColorHex = preset.bodyHex
                )
            )
        )
    }

    private fun splitSentences(text: String): List<String> =
        text.split(Regex("""(?<=[.!?।])\s+|\n+"""))
            .map { it.trim() }
            .filter { it.length > 6 }

    private fun tokenize(text: String): List<String> =
        text.lowercase(Locale.US)
            .split(Regex("""[^\p{L}\p{N}]+"""))
            .filter { it.length >= 2 && it !in stopWords }

    private fun extractTopKeywords(text: String, limit: Int): List<String> {
        val counts = mutableMapOf<String, Int>()
        tokenize(text).forEach { t -> counts[t] = (counts[t] ?: 0) + 1 }
        return counts.entries.sortedByDescending { it.value }.take(limit).map { it.key }
    }

    // Pure-Kotlin TF-IDF sentence scoring preserving original narrative order
    private fun rankSentencesTfIdf(sentences: List<String>, limit: Int): List<String> {
        if (sentences.size <= limit) return sentences
        val tokenized = sentences.map { tokenize(it) }
        val df = mutableMapOf<String, Int>()
        tokenized.forEach { tokens ->
            tokens.distinct().forEach { t -> df[t] = (df[t] ?: 0) + 1 }
        }
        val n = sentences.size.toDouble()
        val scored = sentences.mapIndexed { idx, s ->
            val tokens = tokenized[idx]
            val tf = mutableMapOf<String, Int>()
            tokens.forEach { t -> tf[t] = (tf[t] ?: 0) + 1 }
            val tfidf = tf.entries.sumOf { (term, count) ->
                val idf = ln((n + 1.0) / ((df[term] ?: 1) + 0.5)) + 1.0
                count * idf
            }
            val lengthNorm = if (tokens.isEmpty()) 0.0 else tfidf / sqrt(tokens.size.toDouble())
            val positionBoost = if (idx == 0) 1.25 else if (idx == sentences.lastIndex) 1.1 else 1.0
            Triple(idx, s, lengthNorm * positionBoost)
        }
        return scored.sortedByDescending { it.third }
            .take(limit)
            .sortedBy { it.first }
            .map { it.second }
    }

    // Pure-Kotlin TF-IDF + bigram cosine matching for document-grounded Q&A
    private fun rankQueryMatches(query: String, segments: List<String>, limit: Int): List<String> {
        val qTokens = tokenize(query)
        if (qTokens.isEmpty() || segments.isEmpty()) return emptyList()
        val qSet = qTokens.toSet()
        val segTokensList = segments.map { tokenize(it) }
        val df = mutableMapOf<String, Int>()
        segTokensList.forEach { toks ->
            toks.distinct().forEach { t -> df[t] = (df[t] ?: 0) + 1 }
        }
        val n = segments.size.toDouble()
        return segments.mapIndexedNotNull { idx, seg ->
            val toks = segTokensList[idx]
            if (toks.isEmpty()) return@mapIndexedNotNull null
            var score = 0.0
            var matchedTerms = 0
            qSet.forEach { qt ->
                val tf = toks.count { it == qt }
                if (tf > 0) {
                    matchedTerms++
                    val idf = ln((n + 1.0) / ((df[qt] ?: 1) + 0.5)) + 1.0
                    score += tf * idf
                } else if (toks.any { it.startsWith(qt) || qt.startsWith(it) }) {
                    matchedTerms++
                    score += 0.65
                }
            }
            if (matchedTerms == 0) null
            else (seg to (score / sqrt(toks.size.toDouble()) + matchedTerms * 0.4))
        }.sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun proofreadText(text: String): String {
        val typoFixes = listOf(
            Regex("""\bteh\b""", RegexOption.IGNORE_CASE) to "the",
            Regex("""\brecieve\b""", RegexOption.IGNORE_CASE) to "receive",
            Regex("""\bseperate\b""", RegexOption.IGNORE_CASE) to "separate",
            Regex("""\bdefinately\b""", RegexOption.IGNORE_CASE) to "definitely",
            Regex("""\boccured\b""", RegexOption.IGNORE_CASE) to "occurred",
            Regex("""\buntill\b""", RegexOption.IGNORE_CASE) to "until",
            Regex("""\bwich\b""", RegexOption.IGNORE_CASE) to "which",
            Regex("""\bbecuase\b""", RegexOption.IGNORE_CASE) to "because",
            Regex("""\baccomodate\b""", RegexOption.IGNORE_CASE) to "accommodate",
            Regex("""\bgoverment\b""", RegexOption.IGNORE_CASE) to "government"
        )
        var cleaned = text
            .replace(Regex("""[ \t]+"""), " ")
            .replace(Regex("""\s+([,.;:!?])"""), "$1")
            .replace(Regex("""([,.;:!?])([A-Za-z])"""), "$1 $2")
            .replace(Regex("""\bi\b"""), "I")
            .replace(Regex("""\b(\w+)\s+\1\b""", RegexOption.IGNORE_CASE), "$1")
        typoFixes.forEach { (pat, rep) -> cleaned = pat.replace(cleaned, rep) }
        return cleaned.lines().joinToString("\n") { line ->
            val t = line.trim()
            if (t.isNotEmpty() && t[0].isLowerCase()) t[0].uppercaseChar() + t.substring(1) else t
        }
    }

    // One-Click Zero-RAM Word -> PowerPoint Auto-Deck Generator
    fun convertDocBlocksToSlideDeck(title: String, blocks: List<DocBlock>): SlideDeck {
        val slides = mutableListOf<SlidePage>()
        val cleanTitle = title.ifBlank { "Presentation" }

        // Title Slide
        slides.add(
            SlidePage(
                layout = SlideLayout.TITLE,
                backgroundHex = "#0F172A",
                transition = SlideTransition.FADE,
                elements = listOf(
                    SlideElement(
                        kind = SlideElementKind.TEXT,
                        x = 0.08f, y = 0.26f, width = 0.84f, height = 0.24f,
                        text = cleanTitle, fontSizeSp = 28f, bold = true,
                        textColorHex = "#F8FAFC", align = HorizontalAlign.CENTER
                    ),
                    SlideElement(
                        kind = SlideElementKind.TEXT,
                        x = 0.12f, y = 0.56f, width = 0.76f, height = 0.16f,
                        text = "Auto-generated from Word Document • Shree Office", fontSizeSp = 13.5f,
                        textColorHex = "#94A3B8", align = HorizontalAlign.CENTER
                    )
                )
            )
        )

        var currentHeading = "Overview"
        val bucket = mutableListOf<String>()
        val accents = listOf("#1E293B", "#0F2942", "#1A2E25", "#2E1A2E")

        fun flushSlide() {
            if (bucket.isEmpty()) return
            val bg = accents[slides.size % accents.size]
            val bulletText = bucket.take(5).joinToString("\n") { "• $it" }
            slides.add(
                SlidePage(
                    layout = SlideLayout.TITLE_CONTENT,
                    backgroundHex = bg,
                    transition = SlideTransition.SLIDE,
                    elements = listOf(
                        SlideElement(
                            kind = SlideElementKind.TEXT,
                            x = 0.07f, y = 0.10f, width = 0.86f, height = 0.14f,
                            text = currentHeading, fontSizeSp = 20f, bold = true,
                            textColorHex = "#38BDF8"
                        ),
                        SlideElement(
                            kind = SlideElementKind.TEXT,
                            x = 0.07f, y = 0.28f, width = 0.86f, height = 0.60f,
                            text = bulletText, fontSizeSp = 13.5f,
                            textColorHex = "#F8FAFC"
                        )
                    )
                )
            )
            bucket.clear()
        }

        for (b in blocks) {
            val txt = b.text.trim()
            if (txt.isEmpty()) continue
            when (b.type) {
                DocBlockType.TITLE -> {
                    if (slides.size == 1 && bucket.isEmpty()) currentHeading = txt.take(48)
                }
                DocBlockType.HEADING_1, DocBlockType.HEADING_2 -> {
                    flushSlide()
                    currentHeading = txt.take(48)
                }
                else -> {
                    bucket.add(txt.take(120))
                    if (bucket.size >= 4) flushSlide()
                }
            }
        }
        flushSlide()

        if (slides.size == 1) {
            slides.add(
                SlidePage(
                    layout = SlideLayout.TITLE_CONTENT,
                    backgroundHex = "#1E293B",
                    transition = SlideTransition.FADE,
                    elements = listOf(
                        SlideElement(
                            kind = SlideElementKind.TEXT,
                            x = 0.07f, y = 0.12f, width = 0.86f, height = 0.14f,
                            text = "Key Takeaways", fontSizeSp = 20f, bold = true,
                            textColorHex = "#38BDF8"
                        ),
                        SlideElement(
                            kind = SlideElementKind.TEXT,
                            x = 0.07f, y = 0.30f, width = 0.86f, height = 0.56f,
                            text = "• Add headings in Writer to split slides automatically\n• Export directly to crisp PDF or PPTX",
                            fontSizeSp = 13.5f, textColorHex = "#F8FAFC"
                        )
                    )
                )
            )
        }
        return SlideDeck(slides = slides, activeSlideIndex = 0)
    }

    // Real HTTP AI client supporting both OpenAI-compatible (/chat/completions) & native Gemini (:generateContent)
    // Includes generous mobile timeouts and automatic single retry on transient timeout/network hiccups.
    suspend fun callOpenAiCompatibleApi(
        config: AiConfig,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.3
    ): Result<String> = withContext(Dispatchers.IO) {
        val rawEndpoint = config.apiBaseUrl.trim().ifBlank { config.preset.baseUrl }
        val modelId = config.modelId.trim().ifBlank { config.preset.defaultModel }
        val cleanModelId = modelId.removePrefix("models/").trim('/')
        val isGeminiHost = rawEndpoint.contains("generativelanguage.googleapis.com", ignoreCase = true)
        val isOpenAiPath = rawEndpoint.contains("/openai", ignoreCase = true) || rawEndpoint.contains("/chat/completions", ignoreCase = true)
        val isNativeGemini = rawEndpoint.contains(":generateContent", ignoreCase = true) || (isGeminiHost && !isOpenAiPath)

        val resolvedEndpoint = if (isNativeGemini) {
            if (rawEndpoint.contains(":generateContent", ignoreCase = true)) {
                rawEndpoint
            } else {
                var base = rawEndpoint.trimEnd('/')
                if (!base.contains("/v1beta") && !base.contains("/v1")) {
                    base = "$base/v1beta"
                }
                when {
                    base.contains("/models/") -> "$base:generateContent"
                    base.endsWith("/models") -> "$base/$cleanModelId:generateContent"
                    else -> "$base/models/$cleanModelId:generateContent"
                }
            }
        } else {
            rawEndpoint
        }

        val payload = if (isNativeGemini) {
            buildJsonObject {
                put("systemInstruction", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", systemPrompt) })
                    })
                })
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", userPrompt) })
                        })
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("temperature", temperature)
                })
            }.toString()
        } else {
            buildJsonObject {
                put("model", modelId)
                put("temperature", temperature)
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "system")
                        put("content", systemPrompt)
                    })
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", userPrompt)
                    })
                })
            }.toString()
        }

        var lastResult: Result<String> = Result.failure(Exception("Request failed"))
        repeat(2) { attempt ->
            var conn: HttpURLConnection? = null
            try {
                val url = URL(resolvedEndpoint)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 25_000
                    readTimeout = 60_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    if (config.apiKey.isNotBlank()) {
                        val key = config.apiKey.trim()
                        if (isNativeGemini) {
                            setRequestProperty("x-goog-api-key", key)
                        } else {
                            setRequestProperty("Authorization", "Bearer $key")
                            if (isGeminiHost) {
                                setRequestProperty("x-goog-api-key", key)
                            }
                        }
                    }
                }

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
                if (code !in 200..299) {
                    val parsedMsg = runCatching {
                        val root = json.parseToJsonElement(body)
                        when {
                            root is JsonArray -> root.firstOrNull()?.jsonObject?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.content
                            else -> root.jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                        }
                    }.getOrNull()
                    val detail = parsedMsg?.take(120)?.let { " ($it)" }.orEmpty()
                    val hint = when (code) {
                        401, 403 -> "Invalid or unauthorized API key$detail"
                        404 -> "Model or endpoint URL not found$detail"
                        429 -> "Rate limit reached — retry shortly$detail"
                        else -> parsedMsg ?: body.take(140).ifBlank { "HTTP $code" }
                    }
                    lastResult = Result.failure(Exception("HTTP $code: $hint"))
                    if ((code == 429 || code in 500..599) && attempt == 0) {
                        return@repeat
                    }
                    return@withContext lastResult
                }

                val parsed = json.parseToJsonElement(body).jsonObject
                val content = if (isNativeGemini) {
                    parsed["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("content")?.jsonObject
                        ?.get("parts")?.jsonArray
                        ?.mapNotNull { part -> part.jsonObject["text"]?.jsonPrimitive?.content }
                        ?.joinToString("\n")
                        ?.takeIf { it.isNotBlank() }
                } else {
                    val firstChoice = parsed["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                    val msgContent = firstChoice?.get("message")?.jsonObject?.get("content")
                    when (msgContent) {
                        is JsonPrimitive -> msgContent.content
                        is JsonArray -> msgContent.mapNotNull { part ->
                            part.jsonObject["text"]?.jsonPrimitive?.content
                        }.joinToString("\n").takeIf { it.isNotBlank() }
                        else -> firstChoice?.get("text")?.jsonPrimitive?.content
                    }
                } ?: return@withContext Result.failure(Exception("Unexpected API response format"))

                return@withContext Result.success(content.trim())
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: java.io.IOException) {
                lastResult = Result.failure(e)
                if (attempt == 0) return@repeat
                return@withContext lastResult
            } catch (e: Exception) {
                return@withContext Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }
        lastResult
    }

    // Fetches working chat/generation model IDs live from any supported provider (Gemini, Groq, OpenAI, DeepSeek, OpenRouter, Ollama)
    suspend fun fetchAvailableModels(config: AiConfig): Result<List<String>> = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank() && config.preset != CustomApiPreset.OLLAMA) {
            return@withContext Result.failure(Exception("Enter API key first to fetch live models"))
        }
        val rawEndpoint = config.apiBaseUrl.trim().ifBlank { config.preset.baseUrl }
        val isGeminiHost = rawEndpoint.contains("generativelanguage.googleapis.com", ignoreCase = true) ||
            config.preset == CustomApiPreset.GEMINI
        val isOpenAiCompatPath = rawEndpoint.contains("/openai", ignoreCase = true) ||
            rawEndpoint.contains("/chat/completions", ignoreCase = true)
        val isOllama = config.preset == CustomApiPreset.OLLAMA || rawEndpoint.contains(":11434")

        var conn: HttpURLConnection? = null
        try {
            val modelsUrl = when {
                isGeminiHost && !isOpenAiCompatPath -> {
                    var base = rawEndpoint.trimEnd('/')
                    if (base.contains(":")) base = base.substringBefore(":")
                    if (base.contains("/models")) base = base.substringBefore("/models")
                    if (!base.contains("/v1beta") && !base.contains("/v1")) base = "$base/v1beta"
                    "$base/models?pageSize=60"
                }
                isOllama -> {
                    val baseRoot = rawEndpoint.trimEnd('/')
                        .removeSuffix("/v1/chat/completions")
                        .removeSuffix("/chat/completions")
                        .removeSuffix("/v1")
                    "$baseRoot/api/tags"
                }
                else -> {
                    val baseRoot = rawEndpoint.trimEnd('/')
                        .removeSuffix("/chat/completions")
                        .removeSuffix("/completions")
                    if (baseRoot.endsWith("/models")) baseRoot else "$baseRoot/models"
                }
            }

            conn = (URL(modelsUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 18_000
                setRequestProperty("Accept", "application/json")
                if (config.apiKey.isNotBlank()) {
                    val key = config.apiKey.trim()
                    if (isGeminiHost && !isOpenAiCompatPath) {
                        setRequestProperty("x-goog-api-key", key)
                    } else {
                        setRequestProperty("Authorization", "Bearer $key")
                    }
                }
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            if (code !in 200..299) {
                return@withContext Result.failure(Exception("HTTP $code fetching models"))
            }

            val root = json.parseToJsonElement(body).jsonObject
            val parsedList = when {
                isGeminiHost && !isOpenAiCompatPath -> {
                    root["models"]?.jsonArray?.mapNotNull { el ->
                        val obj = el.jsonObject
                        val methods = obj["supportedGenerationMethods"]?.jsonArray
                            ?.mapNotNull { it.jsonPrimitive.content }
                            .orEmpty()
                        if (methods.isNotEmpty() && "generateContent" !in methods) return@mapNotNull null
                        val id = obj["name"]?.jsonPrimitive?.content?.removePrefix("models/")?.trim().orEmpty()
                        if (id.isBlank() || id.contains("embedding") || id.contains("imagen") || id.contains("veo") || id.contains("aqa") || id.contains("tts")) {
                            null
                        } else id
                    }.orEmpty()
                }
                isOllama -> {
                    val ollamaTags = root["models"]?.jsonArray?.mapNotNull { el ->
                        el.jsonObject["name"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() }
                    }.orEmpty()
                    if (ollamaTags.isNotEmpty()) ollamaTags else {
                        root["data"]?.jsonArray?.mapNotNull { el ->
                            el.jsonObject["id"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() }
                        }.orEmpty()
                    }
                }
                else -> {
                    root["data"]?.jsonArray?.mapNotNull { el ->
                        val id = el.jsonObject["id"]?.jsonPrimitive?.content?.trim().orEmpty()
                        val lower = id.lowercase(Locale.US)
                        val skip = lower.contains("whisper") ||
                            lower.contains("tts") ||
                            lower.contains("dall-e") ||
                            lower.contains("embedding") ||
                            lower.contains("moderation") ||
                            lower.contains("realtime") ||
                            lower.contains("transcribe")
                        if (id.isBlank() || skip) null else id
                    }.orEmpty()
                }
            }.distinct()

            if (parsedList.isEmpty()) {
                Result.failure(Exception("No compatible chat models returned"))
            } else {
                Result.success(parsedList)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun testConnection(config: AiConfig): Result<String> {
        if (config.apiKey.isBlank() && config.preset != CustomApiPreset.OLLAMA) {
            return Result.failure(Exception("Please enter your API key first"))
        }
        val res = callOpenAiCompatibleApi(
            config = config,
            systemPrompt = "Reply with OK and your model name in 6 words or less.",
            userPrompt = "Ping"
        )
        if (res.isSuccess) return res
        val errMsg = res.exceptionOrNull()?.message.orEmpty()
        if (errMsg.contains("404")) {
            val liveModels = fetchAvailableModels(config).getOrNull().orEmpty()
            if (liveModels.isNotEmpty()) {
                val hint = liveModels.take(3).joinToString(", ")
                return Result.failure(Exception("Model '${config.modelId}' unavailable (404). Try: $hint"))
            }
        }
        return res
    }

    // Generates a clean content-aware filename title for untitled documents on save/rename
    fun suggestSmartTitle(
        type: OfficeFileType,
        doc: DocDocument? = null,
        workbook: SheetWorkbook? = null,
        deck: SlideDeck? = null
    ): String? {
        val rawCandidate = when (type) {
            OfficeFileType.DOC, OfficeFileType.PDF -> {
                val blocks = doc?.blocks.orEmpty()
                val titleBlock = blocks.firstOrNull {
                    it.type in setOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2) &&
                        it.text.isNotBlank()
                }
                val firstText = blocks.firstOrNull { it.text.trim().length >= 3 }
                (titleBlock?.text ?: firstText?.text)?.lineSequence()?.firstOrNull()
            }

            OfficeFileType.SHEET -> {
                val ws = workbook?.sheets?.getOrNull(workbook.activeSheetIndex)
                    ?: workbook?.sheets?.firstOrNull()
                if (ws == null) null
                else {
                    val topRowTitle = listOf("A1", "B1", "A2")
                        .mapNotNull { ws.cells[it]?.rawValue?.trim() }
                        .firstOrNull { it.length >= 3 && !it.startsWith("=") && it.toDoubleOrNull() == null }
                    topRowTitle ?: ws.name.takeIf { it.isNotBlank() && !it.equals("Sheet1", ignoreCase = true) }
                }
            }

            OfficeFileType.SLIDE -> {
                val firstSlide = deck?.slides?.firstOrNull()
                firstSlide?.elements
                    ?.firstOrNull { it.kind == SlideElementKind.TEXT && it.text.trim().length >= 3 }
                    ?.text
                    ?.lineSequence()
                    ?.firstOrNull()
            }
        } ?: return null

        val cleaned = rawCandidate
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.', '-', '_')

        if (cleaned.length < 3) return null
        return if (cleaned.length <= 42) cleaned else cleaned.take(42).substringBeforeLast(' ').ifBlank { cleaned.take(42) }
    }

    private fun anyKeyword(text: String, vararg keys: String): Boolean =
        keys.any { text.contains(it, ignoreCase = true) }
}
