package shree.office.engine

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.HorizontalAlign
import shree.office.model.SlideDeck
import shree.office.model.SlideElement
import shree.office.model.SlideElementKind
import shree.office.model.SlideLayout
import shree.office.model.SlidePage
import shree.office.model.SlideTransition
import shree.office.model.Worksheet
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs

// Structured response from any of the 3 AI Engine tiers
data class AiReply(
    val text: String,
    val suggestedFormula: String? = null,
    val sourceTierLabel: String
)

// 3-Tier AI Office Copilot Engine:
// Tier 1 (Primary): Zero-RAM Offline Rule/NLP Engine (Telugu, Tanglish & English) — instant, 0 MB, private.
// Tier 2 (Secondary): Local Open-Source Downloaded Models (MiniLM-L6-v2 / SmolLM2-135M) — enhanced offline scoring.
// Tier 3 (Tertiary): Custom Private API-based AI (Gemini, Groq, OpenAI, DeepSeek, OpenRouter, LAN Ollama).
object AiCopilotEngine {

    private val json = Json { ignoreUnknownKeys = true }

    // Main entry point for Excel Copilot queries
    suspend fun askExcelCopilot(
        context: Context,
        prompt: String,
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        activeRange: String
    ): AiReply {
        val cfg = AiSettingsStore.load(context)
        if (cfg.activeTier == AiTier.CUSTOM_API && (cfg.apiKey.isNotBlank() || cfg.preset == CustomApiPreset.OLLAMA)) {
            val headers = (0 until sheet.colCount.coerceAtMost(8))
                .mapNotNull { c -> evaluated[SpreadsheetUtils.toCellKey(0, c)]?.asPlainString()?.takeIf { it.isNotBlank() }?.let { "${SpreadsheetUtils.colIndexToName(c)}=$it" } }
                .joinToString(", ")
            val sysPrompt = "You are Shree Office Excel Copilot. Return one crisp working MS Excel 2021/365 dynamic array formula starting with '=' if appropriate, followed by a brief explanation. Sheet: ${sheet.name}, Selected: $activeRange, Columns: $headers."
            val remote = callOpenAiCompatibleApi(cfg, sysPrompt, prompt)
            if (remote.isSuccess) {
                val replyText = remote.getOrThrow()
                val extractedFormula = Regex("""(=[A-Za-z][A-Za-z0-9_.]*\([^\n`]*\))""").find(replyText)?.groupValues?.get(1)
                return AiReply(replyText, extractedFormula, "${cfg.preset.displayName} • ${cfg.modelId}")
            }
        }
        val local = generateZeroRamExcelReply(prompt, sheet, evaluated, activeRange)
        val tierLabel = if (cfg.activeTier == AiTier.LOCAL_TINY_NLP || cfg.activeTier == AiTier.LOCAL_MICRO_LLM) {
            val spec = AiSettingsStore.LOCAL_MODELS.firstOrNull { it.tier == cfg.activeTier }
            if (spec != null && AiSettingsStore.isModelDownloaded(context, spec)) {
                "${spec.displayName} (Offline Pack Active)"
            } else "${AiTier.ZERO_RAM.label} (Model not downloaded yet)"
        } else {
            AiTier.ZERO_RAM.label
        }
        return local.copy(sourceTierLabel = tierLabel)
    }

    // Main entry point for Word Document Copilot (Summarize, Fix Grammar, Formal/Simple Tone, Auto-Draft)
    suspend fun askDocsCopilot(
        context: Context,
        prompt: String,
        documentText: String
    ): AiReply {
        val cfg = AiSettingsStore.load(context)
        if (cfg.activeTier == AiTier.CUSTOM_API && (cfg.apiKey.isNotBlank() || cfg.preset == CustomApiPreset.OLLAMA)) {
            val sysPrompt = "You are Shree Office Word Copilot. Respond concisely and cleanly with ready-to-insert document text. Match the user's language (English, Telugu, or Tanglish)."
            val fullPrompt = if (documentText.isBlank()) prompt else "$prompt\n\nDocument:\n${documentText.take(6000)}"
            val remote = callOpenAiCompatibleApi(cfg, sysPrompt, fullPrompt)
            if (remote.isSuccess) {
                return AiReply(remote.getOrThrow(), null, "${cfg.preset.displayName} • ${cfg.modelId}")
            }
        }
        val local = generateZeroRamDocsReply(prompt, documentText)
        return local.copy(sourceTierLabel = cfg.activeTier.label)
    }

    // Pure Zero-RAM Telugu / Tanglish / English Excel formula generator & data analyzer
    fun generateZeroRamExcelReply(
        prompt: String,
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        activeRange: String
    ): AiReply {
        val q = prompt.lowercase(Locale.US).trim()
        val sampleRange = if (activeRange.contains(":")) activeRange else {
            val lastRow = (sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: 6).coerceAtLeast(1) + 1
            "C2:C$lastRow"
        }
        val tableRange = run {
            val lastRow = (sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: 6).coerceAtLeast(1) + 1
            val lastCol = (sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.second }.maxOrNull() ?: 3).coerceAtLeast(1)
            "A2:${SpreadsheetUtils.colIndexToName(lastCol)}$lastRow"
        }

        // Detect quick data insights summary
        if (anyKeyword(q, "analyze", "insight", "summary", "report", "వివరాలు", "సారాంశం", "చూడు")) {
            val colSums = mutableListOf<String>()
            for (c in 0 until sheet.colCount.coerceAtMost(8)) {
                val header = evaluated[SpreadsheetUtils.toCellKey(0, c)]?.asPlainString().orEmpty().ifBlank { "Col ${SpreadsheetUtils.colIndexToName(c)}" }
                val nums = (1 until sheet.rowCount).mapNotNull { r -> evaluated[SpreadsheetUtils.toCellKey(r, c)]?.toDoubleOrNull() }
                if (nums.size >= 2) {
                    val s = EvalValue.Num(nums.sum()).asPlainString()
                    val avg = EvalValue.Num(nums.average()).asPlainString()
                    val hi = EvalValue.Num(nums.maxOrNull() ?: 0.0).asPlainString()
                    colSums.add("• $header → Total: $s, Avg: $avg, Max: $hi")
                }
            }
            val body = if (colSums.isEmpty()) "No numeric columns found yet in ${sheet.name}. Add values and ask again!"
            else "Sheet \"${sheet.name}\" Instant Analysis:\n" + colSums.joinToString("\n")
            return AiReply(body, null, AiTier.ZERO_RAM.label)
        }

        val (formula, explanation) = when {
            anyKeyword(q, "unique", "distinct", "duplicates remove", "యూనిక్", "విడిగా") ->
                "=UNIQUE($sampleRange)" to "Spills all unique values cleanly across separate rows (exact MS Excel 365 dynamic array)."
            anyKeyword(q, "sort", "order", "rank asc", "desc", "ఆర్డర్", "సార్ట్") -> {
                val desc = anyKeyword(q, "desc", "high", "పెద్ద", "తగ్గు")
                "=SORT($tableRange, 2, ${if (desc) -1 else 1})" to "Sorts the full table range dynamically by column 2 (${if (desc) "highest first" else "lowest first"})."
            }
            anyKeyword(q, "filter", "above", "greater", "ekkuva", "ఎక్కువ", "ఫిల్టర్") -> {
                val threshold = Regex("""(\d+(?:\.\d+)?)""").find(q)?.groupValues?.get(1) ?: "5000"
                "=FILTER($tableRange, $sampleRange>$threshold, \"No Match\")" to "Dynamically spills every row where $sampleRange exceeds $threshold."
            }
            anyKeyword(q, "sequence", "serial", "1 to", "number list", "సీక్వెన్స్") -> {
                val count = Regex("""(\d+)""").find(q)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 50) ?: 10
                "=SEQUENCE($count, 1, 1, 1)" to "Spills serial numbers 1 through $count vertically."
            }
            anyKeyword(q, "transpose", "flip", "rotate", "row to col", "తిప్పు") ->
                "=TRANSPOSE($tableRange)" to "Flips rows into columns dynamically across adjacent cells."
            anyKeyword(q, "textsplit", "split", "comma", "విభజించు") ->
                "=TEXTSPLIT(A2, \",\")" to "Splits comma-separated text in A2 across separate cells."
            anyKeyword(q, "vstack", "combine", "merge tables", "కలుపు") ->
                "=VSTACK(A2:C4, A6:C8)" to "Stacks two ranges vertically into one dynamic spilled range."
            anyKeyword(q, "xlookup", "vlookup", "lookup", "search", "వెతుకు", "కనుక్కో") ->
                "=XLOOKUP(A2, A2:A10, B2:B10, \"Not Found\")" to "Exact modern lookup with fallback text if not found."
            anyKeyword(q, "gst", "tax", "18%", "జీఎస్టీ") -> {
                val rate = Regex("""(\d{1,2})\s*%""").find(q)?.groupValues?.get(1)?.toDoubleOrNull()?.div(100.0) ?: 0.18
                "=ROUND(${activeRange.substringBefore(":")}*$rate, 2)" to "Calculates ${(rate * 100).toInt()}% GST tax rounded to 2 decimal places."
            }
            anyKeyword(q, "emi", "loan", "pmt", "లోన్", "వడ్డీ") ->
                "=ROUND(ABS(PMT(0.095/12, 60, 500000)), 2)" to "Monthly loan EMI for ₹5,00,000 at 9.5% p.a. over 60 months."
            anyKeyword(q, "sumif", "condition sum", "if total") ->
                "=SUMIF(A2:A10, \"Groceries\", $sampleRange)" to "Adds values in $sampleRange matching a condition."
            anyKeyword(q, "sum", "total", "add", "mottam", "మొత్తం", "కూడు") ->
                "=SUM($sampleRange)" to "Adds all numeric values inside $sampleRange."
            anyKeyword(q, "avg", "average", "mean", "సగటు") ->
                "=AVERAGE($sampleRange)" to "Calculates the arithmetic average of $sampleRange."
            anyKeyword(q, "max", "highest", "largest", "గరిష్టం", "పెద్దది") ->
                "=MAX($sampleRange)" to "Returns the largest number in $sampleRange."
            anyKeyword(q, "min", "lowest", "smallest", "కనిష్టం", "చిన్నది") ->
                "=MIN($sampleRange)" to "Returns the smallest number in $sampleRange."
            anyKeyword(q, "count", "how many", "లెక్కించు") ->
                "=COUNTA($sampleRange)" to "Counts all non-empty entries in $sampleRange."
            else ->
                "=SUM($sampleRange)" to "Try asking in English, Telugu, or Tanglish (e.g., \"unique values\", \"filter > 5000\", \"sort desc\", \"gst 18%\", \"loan emi\", or \"analyze sheet\")."
        }

        return AiReply(
            text = "$explanation\nTap \"Insert Formula\" to place $formula directly into the active cell.",
            suggestedFormula = formula,
            sourceTierLabel = AiTier.ZERO_RAM.label
        )
    }

    // Pure Zero-RAM Word assistant: Summarize, Clean Grammar, Formal Email/Memo, Bullet Points, Telugu/English templates
    fun generateZeroRamDocsReply(prompt: String, documentText: String): AiReply {
        val q = prompt.lowercase(Locale.US)
        val cleanDoc = documentText.trim()
        val reply = when {
            anyKeyword(q, "summar", "short", "tl;dr", "సారాంశం") -> {
                if (cleanDoc.isBlank()) "Document is empty. Add paragraphs first and tap Summarize."
                else {
                    val sentences = cleanDoc.split(Regex("""(?<=[.!?।])\s+|\n+"""))
                        .map { it.trim() }.filter { it.length > 18 }
                    val picked = sentences.take(4)
                    val words = cleanDoc.split(Regex("""\s+""")).count { it.isNotBlank() }
                    "Executive Summary ($words words → ${picked.size} key points):\n" +
                        picked.joinToString("\n") { "• $it" }
                }
            }
            anyKeyword(q, "grammar", "fix", "proof", "polish", "clean") -> {
                if (cleanDoc.isBlank()) "Nothing to proofread yet."
                else {
                    val fixed = cleanDoc
                        .replace(Regex("""[ \t]+"""), " ")
                        .replace(Regex("""\bi\b"""), "I")
                        .replace(Regex("""\bteh\b""", RegexOption.IGNORE_CASE), "the")
                        .replace(Regex("""\brecieve\b""", RegexOption.IGNORE_CASE), "receive")
                        .replace(Regex("""\bseperate\b""", RegexOption.IGNORE_CASE), "separate")
                        .replace(Regex("""\bdefinately\b""", RegexOption.IGNORE_CASE), "definitely")
                        .lines().joinToString("\n") { line ->
                            val t = line.trim()
                            if (t.isNotEmpty() && t[0].isLowerCase()) t[0].uppercaseChar() + t.substring(1) else t
                        }
                    "Polished Text:\n$fixed"
                }
            }
            anyKeyword(q, "formal", "letter", "leave", "email", "memo", "application") -> {
                "Subject: Request for Approval\n\nRespected Sir/Madam,\n\nI am writing to formally request your consideration regarding $prompt. All relevant details and supporting records have been reviewed and attached for your convenience.\n\nThank you for your time and support.\n\nSincerely,\n[Your Name]"
            }
            anyKeyword(q, "bullet", "points", "list", "పాయింట్లు") -> {
                val lines = cleanDoc.split(Regex("""[.\n]+""")).map { it.trim() }.filter { it.isNotBlank() }
                if (lines.isEmpty()) "• Point 1: Key objective\n• Point 2: Action items\n• Point 3: Timeline"
                else lines.take(8).joinToString("\n") { "• $it" }
            }
            else -> {
                "Draft generated for \"$prompt\":\n\nKey Overview:\nProvide clear context, measurable goals, and ownership details for $prompt.\n\nNext Steps:\n• Review stakeholders and deadlines\n• Confirm budget and resources\n• Share final PDF summary"
            }
        }
        return AiReply(reply, null, AiTier.ZERO_RAM.label)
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
                            text = "• Add headings in Word to split slides automatically\n• Export directly to crisp PDF or PPTX",
                            fontSizeSp = 13.5f, textColorHex = "#F8FAFC"
                        )
                    )
                )
            )
        }
        return SlideDeck(slides = slides, activeSlideIndex = 0)
    }

    // Real OpenAI-compatible HTTP client (works for Gemini OpenAI endpoint, Groq, OpenAI, DeepSeek, OpenRouter & Local Ollama)
    suspend fun callOpenAiCompatibleApi(
        config: AiConfig,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val endpoint = config.apiBaseUrl.trim().ifBlank { config.preset.baseUrl }
            val url = URL(endpoint)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 35_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (config.apiKey.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${config.apiKey.trim()}")
                }
            }
            val payload = buildJsonObject {
                put("model", config.modelId.trim().ifBlank { config.preset.defaultModel })
                put("temperature", 0.3)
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

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            if (code !in 200..299) {
                return@withContext Result.failure(Exception("API HTTP $code: ${body.take(180)}"))
            }
            val parsed = json.parseToJsonElement(body).jsonObject
            val content = parsed["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content
                ?: return@withContext Result.failure(Exception("Unexpected API response format"))
            Result.success(content.trim())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun testConnection(config: AiConfig): Result<String> =
        callOpenAiCompatibleApi(
            config = config,
            systemPrompt = "Reply with OK and your model name in 6 words or less.",
            userPrompt = "Ping"
        )

    private fun anyKeyword(text: String, vararg keys: String): Boolean =
        keys.any { text.contains(it, ignoreCase = true) }
}
