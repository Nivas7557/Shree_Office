package shree.office.officesuite

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.InlineSpan
import shree.office.model.PageMarginPreset
import shree.office.model.PageSetup
import shree.office.model.PaperTheme
import shree.office.model.TextFormatStyle
import shree.office.model.newUid
import shree.office.ui.theme.OfficeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Complete desktop document editor options, Paragraph Tools (all 12 commands),
// Equation gallery, Styles, Themes, Change Case, Proofing/Editor analyzer, and rich inline rendering.

enum class WsWriterDrawKind(val label: String) {
    SELECT("Select"),
    PEN("Pen"),
    PENCIL("Pencil"),
    HIGHLIGHTER("Highlighter"),
    ERASER("Eraser")
}

data class WsWriterThemePreset(
    val id: String,
    val name: String,
    val primaryHex: String,
    val accentHex: String,
    val bodyHex: String,
    val mutedHex: String,
    val headingFont: String,
    val bodyFont: String,
    val swatches: List<Color>
)

val WsWriterThemes = listOf(
    WsWriterThemePreset(
        "craft", "Craft", "#1F4E79", "#2E75B6", "#1F2937", "#64748B", "Calibri", "Calibri",
        listOf(Color(0xFF1F4E79), Color(0xFF2E75B6), Color(0xFF5B9BD5), Color(0xFFED7D31))
    ),
    WsWriterThemePreset(
        "studio", "Studio", "#1E293B", "#0F766E", "#0F172A", "#475569", "Georgia", "Calibri",
        listOf(Color(0xFF1E293B), Color(0xFF0F766E), Color(0xFF14B8A6), Color(0xFFF59E0B))
    ),
    WsWriterThemePreset(
        "gallery", "Gallery", "#7C2D12", "#C2410C", "#292524", "#78716C", "Georgia", "Georgia",
        listOf(Color(0xFF7C2D12), Color(0xFFC2410C), Color(0xFFFB923C), Color(0xFF0EA5E9))
    ),
    WsWriterThemePreset(
        "atelier", "Atelier", "#4C1D95", "#7C3AED", "#1E1B4B", "#6D28D9", "Calibri", "Calibri",
        listOf(Color(0xFF4C1D95), Color(0xFF7C3AED), Color(0xFFA78BFA), Color(0xFFEC4899))
    ),
    WsWriterThemePreset(
        "darkroom", "Darkroom", "#111827", "#374151", "#1F2937", "#6B7280", "Courier New", "Calibri",
        listOf(Color(0xFF111827), Color(0xFF374151), Color(0xFF6B7280), Color(0xFF2563EB))
    ),
    WsWriterThemePreset(
        "sketchbook", "Sketchbook", "#14532D", "#15803D", "#1A2E05", "#4D7C0F", "Georgia", "Calibri",
        listOf(Color(0xFF14532D), Color(0xFF15803D), Color(0xFF4ADE80), Color(0xFFEAB308))
    )
)

data class WsWriterStyleSet(
    val id: String,
    val name: String,
    val lineSpacing: Float,
    val spaceAfterDp: Int,
    val headingBold: Boolean,
    val justifyBody: Boolean,
    val bodySizeSp: Float
)

val WsWriterStyleSets = listOf(
    WsWriterStyleSet("default", "Default (Office)", 1.15f, 6, true, false, 11f),
    WsWriterStyleSet("no_spacing", "No Spacing", 1.0f, 0, true, false, 11f),
    WsWriterStyleSet("formal", "Formal Report", 1.35f, 8, true, true, 11f),
    WsWriterStyleSet("academic", "Academic (APA)", 1.85f, 6, true, false, 12f),
    WsWriterStyleSet("compact", "Compact Memo", 1.08f, 3, true, false, 10.5f),
    WsWriterStyleSet("editorial", "Editorial", 1.5f, 10, true, true, 11.5f)
)

data class WsWriterEquationPreset(
    val name: String,
    val formula: String,
    val description: String
)

val WsWriterEquations = listOf(
    WsWriterEquationPreset("Area of Circle", "A = πr²", "Geometry circle area"),
    WsWriterEquationPreset("Pythagorean Theorem", "a² + b² = c²", "Right triangle sides"),
    WsWriterEquationPreset("Quadratic Formula", "x = (−b ± √(b² − 4ac)) / 2a", "Roots of ax²+bx+c=0"),
    WsWriterEquationPreset("Binomial Theorem", "(x + a)ⁿ = Σ C(n, k) xᵏ aⁿ⁻ᵏ", "Algebraic expansion"),
    WsWriterEquationPreset("Euler's Identity", "e^(iπ) + 1 = 0", "Complex analysis"),
    WsWriterEquationPreset("Standard Deviation", "σ = √( Σ(xᵢ − μ)² / N )", "Population spread"),
    WsWriterEquationPreset("Compound Interest", "A = P(1 + r/n)^(nt)", "Financial growth"),
    WsWriterEquationPreset("Fourier Series", "f(x) = a₀ + Σ [aₙcos(nx) + bₙsin(nx)]", "Periodic waves"),
    WsWriterEquationPreset("Taylor Expansion", "eˣ = 1 + x + x²/2! + x³/3! + …", "Power series"),
    WsWriterEquationPreset("Force Law", "F = m · a", "Newton's second law")
)

val WsWriterSymbolGroups = listOf(
    "Currency & Marks" to listOf("₹", "$", "€", "£", "¥", "©", "®", "™", "§", "¶", "†", "‡", "•", "–", "—", "…"),
    "Math & Science" to listOf("±", "×", "÷", "≠", "≈", "≤", "≥", "∞", "√", "∑", "∏", "∫", "∂", "∆", "π", "Ω", "μ", "σ", "α", "β", "θ", "λ", "°"),
    "Arrows & Checks" to listOf("←", "→", "↑", "↓", "↔", "⇒", "⇔", "✓", "✔", "✗", "✘", "★", "☆", "◆", "▶", "■")
)

val WsWriterPaperSpecs = listOf(
    Triple("A4", "210 × 297 mm", 595.3f to 841.9f),
    Triple("Letter", "8.5 × 11 in", 612f to 792f),
    Triple("Legal", "8.5 × 14 in", 612f to 1008f),
    Triple("Executive", "7.25 × 10.5 in", 522f to 756f),
    Triple("A3", "297 × 420 mm", 841.9f to 1190.6f),
    Triple("A5", "148 × 210 mm", 419.5f to 595.3f),
    Triple("B4", "250 × 353 mm", 708.7f to 1000.6f),
    Triple("B5", "176 × 250 mm", 498.9f to 708.7f),
    Triple("Tabloid", "11 × 17 in", 792f to 1224f)
)

data class WsWriterColorPaletteItem(val name: String, val hex: String, val color: Color)

val WsWriterInkColors = listOf(
    WsWriterColorPaletteItem("Auto", "", Color(0xFF111827)),
    WsWriterColorPaletteItem("Slate", "#334155", Color(0xFF334155)),
    WsWriterColorPaletteItem("Navy", "#1E3A8A", Color(0xFF1E3A8A)),
    WsWriterColorPaletteItem("Royal Blue", "#185ABD", Color(0xFF185ABD)),
    WsWriterColorPaletteItem("Sky", "#0284C7", Color(0xFF0284C7)),
    WsWriterColorPaletteItem("Teal", "#0F766E", Color(0xFF0F766E)),
    WsWriterColorPaletteItem("Green", "#15803D", Color(0xFF15803D)),
    WsWriterColorPaletteItem("Amber", "#B45309", Color(0xFFB45309)),
    WsWriterColorPaletteItem("Orange", "#C2410C", Color(0xFFC2410C)),
    WsWriterColorPaletteItem("Crimson", "#B91C1C", Color(0xFFB91C1C)),
    WsWriterColorPaletteItem("Purple", "#6D28D9", Color(0xFF6D28D9)),
    WsWriterColorPaletteItem("Gray", "#6B7280", Color(0xFF6B7280))
)

val WsWriterHighlightColors = listOf(
    WsWriterColorPaletteItem("None", "", Color.Transparent),
    WsWriterColorPaletteItem("Yellow", "#FEF08A", Color(0xFFFEF08A)),
    WsWriterColorPaletteItem("Bright Green", "#BBF7D0", Color(0xFFBBF7D0)),
    WsWriterColorPaletteItem("Turquoise", "#A5F3FC", Color(0xFFA5F3FC)),
    WsWriterColorPaletteItem("Pink", "#FBCFE8", Color(0xFFFBCFE8)),
    WsWriterColorPaletteItem("Blue", "#BFDBFE", Color(0xFFBFDBFE)),
    WsWriterColorPaletteItem("Amber", "#FDE68A", Color(0xFFFDE68A)),
    WsWriterColorPaletteItem("Lavender", "#DDD6FE", Color(0xFFDDD6FE)),
    WsWriterColorPaletteItem("Gray", "#E5E7EB", Color(0xFFE5E7EB))
)

val WsWriterPageColors = listOf(
    WsWriterColorPaletteItem("Crisp White", "CRISP", Color(0xFFFFFFFF)),
    WsWriterColorPaletteItem("Warm Sepia", "SEPIA", Color(0xFFFBF3E4)),
    WsWriterColorPaletteItem("Midnight Slate", "SLATE", Color(0xFF1E293B)),
    WsWriterColorPaletteItem("Obsidian", "DARK", Color(0xFF0F172A))
)

// Exact 12 Paragraph Tools for the desktop document editor
enum class WsParagraphToolAction(val label: String, val wholeDoc: Boolean = false) {
    SPLIT_LINES("Split Lines into Paragraphs"),
    ADD_BLANK_BETWEEN("Add Blank Paragraphs Between"),
    SEPARATE_PARAGRAPHS("Separate Paragraphs"),
    DELETE_BLANKS("Delete Blank Paragraphs"),
    REMOVE_LEADING_SPACES("Remove Leading Spaces"),
    REMOVE_EXTRA_SPACES("Remove Extra Spaces"),
    INDENT_LEADING_SPACES("Indent Leading Spaces"),
    INDENTS_TO_LEADING_SPACES("Indents to Leading Spaces"),
    JOIN_LINES("Join Lines"),
    DELETE_BLANKS_DOC("Delete Blank Paragraphs in Whole Document", true),
    REMOVE_LEADING_SPACES_DOC("Remove Leading Spaces in Whole Document", true),
    REMOVE_EXTRA_SPACES_DOC("Remove Extra Spaces in Whole Document", true)
}

enum class WsChangeCaseMode(val label: String) {
    SENTENCE("Sentence case."),
    LOWER("lowercase"),
    UPPER("UPPERCASE"),
    CAPITALIZE("Capitalize Each Word"),
    TOGGLE("tOGGLE cASE")
}

fun applyChangeCase(text: String, mode: WsChangeCaseMode): String = when (mode) {
    WsChangeCaseMode.LOWER -> text.lowercase(Locale.getDefault())
    WsChangeCaseMode.UPPER -> text.uppercase(Locale.getDefault())
    WsChangeCaseMode.CAPITALIZE -> text.split(" ").joinToString(" ") { w ->
        w.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    WsChangeCaseMode.TOGGLE -> buildString {
        text.forEach { ch ->
            append(if (ch.isUpperCase()) ch.lowercaseChar() else ch.uppercaseChar())
        }
    }
    WsChangeCaseMode.SENTENCE -> {
        var capNext = true
        buildString {
            text.forEach { ch ->
                if (capNext && ch.isLetter()) {
                    append(ch.uppercaseChar())
                    capNext = false
                } else {
                    append(ch.lowercaseChar())
                }
                if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') capNext = true
            }
        }
    }
}

// Execute any of the 12 exact Paragraph Tools on either selected block or whole DocDocument
fun DocDocument.applyParagraphTool(action: WsParagraphToolAction, activeBlockIdx: Int): Pair<DocDocument, String> {
    val safeIdx = activeBlockIdx.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
    val next = blocks.toMutableList()
    if (next.isEmpty()) return this to "Nothing to format"

    when (action) {
        WsParagraphToolAction.SPLIT_LINES -> {
            val blk = next[safeIdx]
            val parts = blk.text.split("\n").filter { it.isNotEmpty() }
            if (parts.size <= 1) return this to "Single line paragraph — no split needed"
            next.removeAt(safeIdx)
            parts.reversed().forEach { line ->
                next.add(safeIdx, blk.copy(id = newUid("blk"), text = line))
            }
            return copy(blocks = next) to "Split into ${parts.size} paragraphs"
        }
        WsParagraphToolAction.ADD_BLANK_BETWEEN -> {
            val out = mutableListOf<DocBlock>()
            next.forEachIndexed { idx, b ->
                out.add(b)
                if (idx < next.lastIndex && b.text.isNotBlank() && next[idx + 1].text.isNotBlank() && b.type != DocBlockType.PAGE_BREAK) {
                    out.add(DocBlock(type = DocBlockType.PARAGRAPH, text = ""))
                }
            }
            return copy(blocks = out) to "Added blank paragraphs between blocks"
        }
        WsParagraphToolAction.SEPARATE_PARAGRAPHS -> {
            val out = next.map { b ->
                if (b.type in listOf(DocBlockType.PARAGRAPH, DocBlockType.BULLET, DocBlockType.NUMBERED, DocBlockType.QUOTE)) {
                    b.copy(style = b.style.copy(spaceAfterDp = (b.style.spaceAfterDp + 6).coerceAtMost(28)))
                } else b
            }
            return copy(blocks = out) to "Increased paragraph separation"
        }
        WsParagraphToolAction.DELETE_BLANKS -> {
            val cur = next[safeIdx]
            if (cur.text.isBlank() && next.size > 1) {
                next.removeAt(safeIdx)
                return copy(blocks = next) to "Deleted blank paragraph"
            }
            val cleaned = cur.text.lines().filter { it.isNotBlank() }.joinToString("\n")
            next[safeIdx] = cur.copy(text = cleaned)
            return copy(blocks = next) to "Removed blank lines"
        }
        WsParagraphToolAction.DELETE_BLANKS_DOC -> {
            val filtered = next.filter { it.text.isNotBlank() || it.type in listOf(DocBlockType.DIVIDER, DocBlockType.PAGE_BREAK, DocBlockType.IMAGE, DocBlockType.TABLE) }
            val removed = next.size - filtered.size
            return copy(blocks = filtered.ifEmpty { listOf(DocBlock()) }) to "Deleted $removed blank paragraph(s)"
        }
        WsParagraphToolAction.REMOVE_LEADING_SPACES -> {
            val cur = next[safeIdx]
            next[safeIdx] = cur.copy(text = cur.text.lines().joinToString("\n") { it.trimStart(' ', '\t', '\u00A0') })
            return copy(blocks = next) to "Removed leading spaces"
        }
        WsParagraphToolAction.REMOVE_LEADING_SPACES_DOC -> {
            val out = next.map { b -> b.copy(text = b.text.lines().joinToString("\n") { it.trimStart(' ', '\t', '\u00A0') }) }
            return copy(blocks = out) to "Removed leading spaces across document"
        }
        WsParagraphToolAction.REMOVE_EXTRA_SPACES -> {
            val cur = next[safeIdx]
            next[safeIdx] = cur.copy(text = cur.text.replace(Regex("[ ]{2,}"), " ").trim())
            return copy(blocks = next) to "Removed extra spaces"
        }
        WsParagraphToolAction.REMOVE_EXTRA_SPACES_DOC -> {
            val out = next.map { b -> b.copy(text = b.text.replace(Regex("[ ]{2,}"), " ").trimEnd()) }
            return copy(blocks = out) to "Removed extra spaces across document"
        }
        WsParagraphToolAction.INDENT_LEADING_SPACES -> {
            val cur = next[safeIdx]
            val leadSpaces = cur.text.takeWhile { it == ' ' || it == '\t' }.length
            val nextIndent = (cur.style.firstLineIndentDp + if (leadSpaces > 0) leadSpaces * 4 else 24).coerceAtMost(72)
            next[safeIdx] = cur.copy(text = cur.text.trimStart(' ', '\t'), style = cur.style.copy(firstLineIndentDp = nextIndent))
            return copy(blocks = next) to "Converted leading spaces to ${nextIndent}dp indent"
        }
        WsParagraphToolAction.INDENTS_TO_LEADING_SPACES -> {
            val cur = next[safeIdx]
            val spaces = " ".repeat(((cur.style.firstLineIndentDp + cur.style.leftIndentDp.toInt()) / 6).coerceIn(2, 12))
            next[safeIdx] = cur.copy(text = "$spaces${cur.text.trimStart()}", style = cur.style.copy(firstLineIndentDp = 0, leftIndentDp = 0f))
            return copy(blocks = next) to "Converted indent to leading spaces"
        }
        WsParagraphToolAction.JOIN_LINES -> {
            val cur = next[safeIdx]
            if (cur.text.contains("\n")) {
                next[safeIdx] = cur.copy(text = cur.text.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" "))
                return copy(blocks = next) to "Joined wrapped lines in paragraph"
            } else if (safeIdx < next.lastIndex && next[safeIdx + 1].type == DocBlockType.PARAGRAPH) {
                val merged = "${cur.text.trimEnd()} ${next[safeIdx + 1].text.trimStart()}".trim()
                next[safeIdx] = cur.copy(text = merged)
                next.removeAt(safeIdx + 1)
                return copy(blocks = next) to "Joined with next paragraph"
            }
            return this to "No adjacent lines to join"
        }
    }
}

// Auto-builds a clean Table of Contents block by scanning all Headings in the document
fun DocDocument.buildTocBlock(): DocBlock {
    val lines = mutableListOf<String>()
    blocks.forEach { b ->
        when (b.type) {
            DocBlockType.HEADING_1 -> if (b.text.isNotBlank()) lines.add("• ${b.text.trim()}")
            DocBlockType.HEADING_2 -> if (b.text.isNotBlank()) lines.add("    ◦ ${b.text.trim()}")
            DocBlockType.HEADING_3 -> if (b.text.isNotBlank()) lines.add("        ▪ ${b.text.trim()}")
            else -> Unit
        }
    }
    val body = if (lines.isEmpty()) "(Add Heading 1 / Heading 2 styles to populate Table of Contents)" else lines.joinToString("\n")
    return DocBlock(
        type = DocBlockType.TOC,
        text = "Table of Contents\n$body",
        style = TextFormatStyle(fontSizeSp = 10.5f, lineSpacing = 1.4f, spaceAfterDp = 10)
    )
}

// Document Editor / Proofing Analyzer
data class WsEditorIssue(
    val blockIndex: Int,
    val kind: String, // "Spacing", "Repeated Word", "Long Sentence", "Capitalization"
    val message: String,
    val suggestion: String
)

data class WsEditorReport(
    val wordCount: Int,
    val charCount: Int,
    val paragraphCount: Int,
    val sentenceCount: Int,
    val readingMinutes: Int,
    val readabilityLabel: String,
    val issues: List<WsEditorIssue>
)

fun DocDocument.analyzeDocument(): WsEditorReport {
    val allText = blocks.joinToString("\n") { b ->
        if (b.type == DocBlockType.TABLE) b.tableRows.flatten().joinToString(" ") else b.text
    }
    val words = allText.split(Regex("\\s+")).filter { it.isNotBlank() }
    val sentences = allText.split(Regex("[.!?]+")).filter { it.isNotBlank() }
    val paragraphs = blocks.count { it.text.isNotBlank() || it.type == DocBlockType.TABLE }
    val readMin = (words.size / 200f).let { if (it < 1f) 1 else kotlin.math.ceil(it).toInt() }
    val avgWords = if (sentences.isNotEmpty()) words.size.toFloat() / sentences.size else 0f
    val readability = when {
        words.size < 10 -> "Draft"
        avgWords <= 14 -> "Crisp & Clear"
        avgWords <= 22 -> "Standard Business"
        else -> "Dense / Academic"
    }

    val issues = mutableListOf<WsEditorIssue>()
    val repeatedWordRegex = Regex("\\b([a-zA-Z]{2,})\\s+\\1\\b", RegexOption.IGNORE_CASE)
    blocks.forEachIndexed { idx, blk ->
        val t = blk.text
        if (t.contains("  ")) {
            issues.add(WsEditorIssue(idx, "Spacing", "Multiple consecutive spaces found", "Remove Extra Spaces"))
        }
        repeatedWordRegex.find(t)?.let { m ->
            issues.add(WsEditorIssue(idx, "Repeated Word", "Repeated word \"${m.groupValues[1]}\"", "Remove duplicate"))
        }
        if (blk.type == DocBlockType.PARAGRAPH && t.isNotBlank()) {
            val first = t.trimStart().firstOrNull()
            if (first != null && first.isLetter() && first.isLowerCase() && t.length > 8) {
                issues.add(WsEditorIssue(idx, "Capitalization", "Paragraph starts with lowercase letter", "Capitalize first letter"))
            }
            if (t.split(Regex("\\s+")).size > 42 && !t.contains(".")) {
                issues.add(WsEditorIssue(idx, "Long Sentence", "Long sentence (>42 words without break)", "Consider splitting"))
            }
        }
    }

    return WsEditorReport(
        wordCount = words.size,
        charCount = allText.length,
        paragraphCount = paragraphs,
        sentenceCount = sentences.size,
        readingMinutes = readMin,
        readabilityLabel = readability,
        issues = issues.take(25)
    )
}

fun DocDocument.countWords(): Int = blocks.sumOf { b ->
    val txt = if (b.type == DocBlockType.TABLE) b.tableRows.flatten().joinToString(" ") else b.text
    txt.split(Regex("\\s+")).count { it.isNotBlank() }
}

// Parses balanced *bold* / **bold** inline markers cleanly and maps InlineSpan offsets accurately across tabs and formatting marks
fun buildStyledBlockAnnotatedString(
    block: DocBlock,
    baseColor: Color,
    defaultFont: FontFamily,
    showFormattingMarks: Boolean,
    searchQuery: String = "",
    searchHighlightBg: Color = Color(0xFFFEF08A)
): AnnotatedString {
    val raw0 = if (block.style.allCaps) block.text.uppercase(Locale.getDefault()) else block.text
    val rawBuilder = StringBuilder(raw0.length + 16)
    val raw0ToRaw = IntArray(raw0.length + 1)
    for (j in raw0.indices) {
        raw0ToRaw[j] = rawBuilder.length
        when (raw0[j]) {
            ' ' -> rawBuilder.append(if (showFormattingMarks) '·' else ' ')
            '\t' -> rawBuilder.append(if (showFormattingMarks) "→   " else "    ")
            else -> rawBuilder.append(raw0[j])
        }
    }
    raw0ToRaw[raw0.length] = rawBuilder.length
    if (showFormattingMarks && block.type != DocBlockType.DIVIDER) {
        rawBuilder.append("¶")
    }
    val raw = rawBuilder.toString()

    return buildAnnotatedString {
        // Detect balanced **bold** or *bold* markers ONLY when not in formatting-mark mode while tracking index mapping
        val displayBuilder = StringBuilder(raw.length)
        val rawToFinal = IntArray(raw.length + 1)
        val autoBoldRanges = mutableListOf<IntRange>()
        var i = 0
        while (i < raw.length) {
            // Check double-asterisk **bold** before single *bold*
            if (!showFormattingMarks && !block.isExplicitStyle && raw.startsWith("**", i)) {
                val close = raw.indexOf("**", i + 2)
                if (close > i + 2 && close - i < 160) {
                    val startOut = displayBuilder.length
                    rawToFinal[i] = startOut
                    rawToFinal[i + 1] = startOut
                    for (k in (i + 2) until close) {
                        rawToFinal[k] = displayBuilder.length
                        displayBuilder.append(raw[k])
                    }
                    val endOut = displayBuilder.length
                    rawToFinal[close] = endOut
                    rawToFinal[close + 1] = endOut
                    autoBoldRanges.add(startOut until endOut)
                    i = close + 2
                    continue
                }
            }
            if (!showFormattingMarks && !block.isExplicitStyle && raw[i] == '*' && i + 1 < raw.length && raw[i + 1] != ' ' && raw[i + 1] != '*') {
                val close = raw.indexOf('*', i + 1)
                if (close > i + 1 && raw[close - 1] != ' ' && close - i < 120) {
                    val startOut = displayBuilder.length
                    rawToFinal[i] = startOut
                    for (k in (i + 1) until close) {
                        rawToFinal[k] = displayBuilder.length
                        displayBuilder.append(raw[k])
                    }
                    val endOut = displayBuilder.length
                    rawToFinal[close] = endOut
                    autoBoldRanges.add(startOut until endOut)
                    i = close + 1
                    continue
                }
            }
            rawToFinal[i] = displayBuilder.length
            displayBuilder.append(raw[i])
            i++
        }
        rawToFinal[raw.length] = displayBuilder.length

        val finalText = displayBuilder.toString()
        append(finalText)

        // Apply auto-detected balanced *bold* spans cleanly!
        autoBoldRanges.forEach { range ->
            if (range.first >= 0 && range.last < finalText.length) {
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1)
            }
        }

        // Apply persisted InlineSpans mapped cleanly through raw0 -> raw -> finalText offsets
        block.inlineSpans.forEach { sp: InlineSpan ->
            val raw0Start = sp.start.coerceIn(0, raw0.length)
            val raw0End = sp.end.coerceIn(raw0Start, raw0.length)
            val s = rawToFinal[raw0ToRaw[raw0Start]].coerceIn(0, finalText.length)
            val e = rawToFinal[raw0ToRaw[raw0End]].coerceIn(s, finalText.length)
            if (e > s) {
                val col = sp.textColorHex?.let { hexToColor(it) }
                val bg = sp.highlightColorHex?.let { hexToColor(it) }
                val decoList = mutableListOf<TextDecoration>()
                if (sp.underline == true) decoList.add(TextDecoration.Underline)
                if (sp.strikethrough == true) decoList.add(TextDecoration.LineThrough)
                addStyle(
                    SpanStyle(
                        fontWeight = when (sp.bold) { true -> FontWeight.Bold; false -> FontWeight.Normal; null -> null },
                        fontStyle = when (sp.italic) { true -> FontStyle.Italic; false -> FontStyle.Normal; null -> null },
                        textDecoration = if (decoList.isNotEmpty()) TextDecoration.combine(decoList) else null,
                        color = col ?: baseColor,
                        background = bg ?: Color.Transparent,
                        fontSize = sp.fontSizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                        fontFamily = sp.fontFamily?.let { wsComposeFontFamily(it) } ?: defaultFont,
                        baselineShift = when {
                            sp.superscript == true -> BaselineShift.Superscript
                            sp.subscript == true -> BaselineShift.Subscript
                            else -> null
                        }
                    ),
                    s,
                    e
                )
            }
        }

        // Apply live Search highlight
        if (searchQuery.isNotBlank()) {
            var idx = finalText.indexOf(searchQuery, ignoreCase = true)
            while (idx >= 0) {
                addStyle(SpanStyle(background = searchHighlightBg, color = Color(0xFF111827)), idx, (idx + searchQuery.length).coerceAtMost(finalText.length))
                idx = finalText.indexOf(searchQuery, idx + searchQuery.length, ignoreCase = true)
            }
        }
    }
}

// Always clamps both mapping directions so Compose ValidatingOffsetMapping can never throw
// IllegalStateException during transient IME composing spans or state lag (e.g. 1 -> 1 in [0, 0])
fun safeIdentityOffsetMapping(originalLength: Int, transformedLength: Int): OffsetMapping {
    val maxO = originalLength.coerceAtLeast(0)
    val maxT = transformedLength.coerceAtLeast(0)
    return object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int = offset.coerceIn(0, maxT)
        override fun transformedToOriginal(offset: Int): Int = offset.coerceIn(0, maxO)
    }
}

// Clamps selection and clears/clamps IME composing range so TextFieldValue stays strictly inside [0, targetText.length]
fun sanitizeTextFieldValue(current: TextFieldValue, targetText: String): TextFieldValue {
    val len = targetText.length
    val safeSel = TextRange(
        current.selection.start.coerceIn(0, len),
        current.selection.end.coerceIn(0, len)
    )
    val safeComp = if (current.text != targetText) {
        null
    } else {
        current.composition?.let { c ->
            val s = c.start.coerceIn(0, len)
            val e = c.end.coerceIn(0, len)
            if (s < e) TextRange(s, e) else null
        }
    }
    return if (current.text == targetText && current.selection == safeSel && current.composition == safeComp) {
        current
    } else {
        TextFieldValue(text = targetText, selection = safeSel, composition = safeComp)
    }
}

// Builds a 1:1 character-aligned AnnotatedString for active BasicTextField VisualTransformation
// so inline spans and search highlights stay visible while editing without shifting cursor offsets
fun buildEditableBlockAnnotatedString(
    block: DocBlock,
    baseColor: Color,
    defaultFont: FontFamily,
    searchQuery: String = "",
    searchHighlightBg: Color = Color(0xFFFEF08A),
    overrideText: String? = null
): AnnotatedString {
    val raw = overrideText ?: block.text
    return buildAnnotatedString {
        append(raw)
        block.inlineSpans.forEach { sp ->
            val s = sp.start.coerceIn(0, raw.length)
            val e = sp.end.coerceIn(s, raw.length)
            if (e > s) {
                val col = sp.textColorHex?.let { hexToColor(it) }
                val bg = sp.highlightColorHex?.let { hexToColor(it) }
                val decoList = mutableListOf<TextDecoration>()
                if (sp.underline == true) decoList.add(TextDecoration.Underline)
                if (sp.strikethrough == true) decoList.add(TextDecoration.LineThrough)
                addStyle(
                    SpanStyle(
                        fontWeight = when (sp.bold) { true -> FontWeight.Bold; false -> FontWeight.Normal; null -> null },
                        fontStyle = when (sp.italic) { true -> FontStyle.Italic; false -> FontStyle.Normal; null -> null },
                        textDecoration = if (decoList.isNotEmpty()) TextDecoration.combine(decoList) else null,
                        color = col ?: baseColor,
                        background = bg ?: Color.Transparent,
                        fontSize = sp.fontSizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                        fontFamily = sp.fontFamily?.let { wsComposeFontFamily(it) } ?: defaultFont,
                        baselineShift = when {
                            sp.superscript == true -> BaselineShift.Superscript
                            sp.subscript == true -> BaselineShift.Subscript
                            else -> null
                        }
                    ),
                    s,
                    e
                )
            }
        }
        if (searchQuery.isNotBlank()) {
            var idx = raw.indexOf(searchQuery, ignoreCase = true)
            while (idx >= 0) {
                addStyle(
                    SpanStyle(background = searchHighlightBg, color = Color(0xFF111827)),
                    idx,
                    (idx + searchQuery.length).coerceAtMost(raw.length)
                )
                idx = raw.indexOf(searchQuery, idx + searchQuery.length, ignoreCase = true)
            }
        }
    }
}

// Resolves effective character style for either a collapsed cursor (paragraph style) or a selected range (inline + paragraph fallback)
fun resolveEffectiveStyleForSelection(
    block: DocBlock,
    selStart: Int,
    selEnd: Int
): TextFormatStyle {
    val base = block.style
    val s = minOf(selStart, selEnd).coerceIn(0, block.text.length)
    val e = maxOf(selStart, selEnd).coerceIn(0, block.text.length)
    if (s >= e || block.inlineSpans.isEmpty()) return base
    val overlapping = block.inlineSpans.filter { it.end > s && it.start < e }
    if (overlapping.isEmpty()) return base
    return base.copy(
        bold = overlapping.lastOrNull { it.bold != null }?.bold ?: base.bold,
        italic = overlapping.lastOrNull { it.italic != null }?.italic ?: base.italic,
        underline = overlapping.lastOrNull { it.underline != null }?.underline ?: base.underline,
        strikethrough = overlapping.lastOrNull { it.strikethrough != null }?.strikethrough ?: base.strikethrough,
        textColorHex = overlapping.lastOrNull { it.textColorHex != null }?.textColorHex ?: base.textColorHex,
        highlightColorHex = overlapping.lastOrNull { it.highlightColorHex != null }?.highlightColorHex ?: base.highlightColorHex,
        fontSizeSp = overlapping.lastOrNull { it.fontSizeSp != null }?.fontSizeSp ?: base.fontSizeSp,
        fontFamily = overlapping.lastOrNull { it.fontFamily != null }?.fontFamily ?: base.fontFamily,
        superscript = overlapping.lastOrNull { it.superscript != null }?.superscript ?: base.superscript,
        subscript = overlapping.lastOrNull { it.subscript != null }?.subscript ?: base.subscript
    )
}

// Applies any character-level TextFormatStyle transformation to the selected range [selStart, selEnd) as persisted InlineSpans
fun applyStyleDeltaToRange(
    block: DocBlock,
    selStart: Int,
    selEnd: Int,
    transform: TextFormatStyle.() -> TextFormatStyle
): DocBlock {
    val s = minOf(selStart, selEnd).coerceIn(0, block.text.length)
    val e = maxOf(selStart, selEnd).coerceIn(0, block.text.length)
    if (s >= e) return block.copy(style = block.style.transform())

    val beforeSeed = resolveEffectiveStyleForSelection(block, s, e)
    val afterSeed = beforeSeed.transform()

    val newBold = if (afterSeed.bold != beforeSeed.bold) afterSeed.bold else null
    val newItalic = if (afterSeed.italic != beforeSeed.italic) afterSeed.italic else null
    val newUnder = if (afterSeed.underline != beforeSeed.underline) afterSeed.underline else null
    val newStrike = if (afterSeed.strikethrough != beforeSeed.strikethrough) afterSeed.strikethrough else null
    val newColor = if (afterSeed.textColorHex != beforeSeed.textColorHex) afterSeed.textColorHex else null
    val newHl = if (afterSeed.highlightColorHex != beforeSeed.highlightColorHex) afterSeed.highlightColorHex else null
    val newSize = if (afterSeed.fontSizeSp != beforeSeed.fontSizeSp) afterSeed.fontSizeSp else null
    val newFam = if (afterSeed.fontFamily != beforeSeed.fontFamily) afterSeed.fontFamily else null
    val newSup = if (afterSeed.superscript != beforeSeed.superscript) afterSeed.superscript else null
    val newSub = if (afterSeed.subscript != beforeSeed.subscript) afterSeed.subscript else null

    val hasInlineDelta = listOf(newBold, newItalic, newUnder, newStrike, newColor, newHl, newSize, newFam, newSup, newSub).any { it != null }
    if (!hasInlineDelta) {
        // Paragraph-only change (e.g., align, lineSpacing, indent) still applies to the block
        return block.copy(style = block.style.transform())
    }

    val updated = mutableListOf<InlineSpan>()
    var matchedExact = false
    for (sp in block.inlineSpans) {
        val spS = sp.start.coerceIn(0, block.text.length)
        val spE = sp.end.coerceIn(spS, block.text.length)
        if (spE <= spS) continue
        if (spE <= s || spS >= e) {
            updated.add(sp.copy(start = spS, end = spE))
        } else {
            if (spS < s) updated.add(sp.copy(start = spS, end = s))
            val ovS = maxOf(spS, s)
            val ovE = minOf(spE, e)
            if (ovS == s && ovE == e) matchedExact = true
            updated.add(
                sp.copy(
                    start = ovS,
                    end = ovE,
                    bold = newBold ?: sp.bold,
                    italic = newItalic ?: sp.italic,
                    underline = newUnder ?: sp.underline,
                    strikethrough = newStrike ?: sp.strikethrough,
                    textColorHex = newColor ?: sp.textColorHex,
                    highlightColorHex = newHl ?: sp.highlightColorHex,
                    fontSizeSp = newSize ?: sp.fontSizeSp,
                    fontFamily = newFam ?: sp.fontFamily,
                    superscript = newSup ?: sp.superscript,
                    subscript = newSub ?: sp.subscript
                )
            )
            if (spE > e) updated.add(sp.copy(start = e, end = spE))
        }
    }
    if (!matchedExact) {
        updated.add(
            InlineSpan(
                start = s,
                end = e,
                bold = newBold,
                italic = newItalic,
                underline = newUnder,
                strikethrough = newStrike,
                textColorHex = newColor,
                highlightColorHex = newHl,
                fontSizeSp = newSize,
                fontFamily = newFam,
                superscript = newSup,
                subscript = newSub
            )
        )
    }
    return block.copy(inlineSpans = updated.sortedWith(compareBy({ it.start }, { it.end })))
}

// Removes or trims inline formatting spans intersecting [selStart, selEnd)
fun clearInlineSpansInRange(
    block: DocBlock,
    selStart: Int,
    selEnd: Int
): DocBlock {
    val s = minOf(selStart, selEnd).coerceIn(0, block.text.length)
    val e = maxOf(selStart, selEnd).coerceIn(0, block.text.length)
    if (s >= e) return block.copy(style = TextFormatStyle(), inlineSpans = emptyList())
    val remaining = buildList {
        for (sp in block.inlineSpans) {
            if (sp.end <= s || sp.start >= e) {
                add(sp)
            } else {
                if (sp.start < s) add(sp.copy(end = s))
                if (sp.end > e) add(sp.copy(start = e))
            }
        }
    }
    return block.copy(inlineSpans = remaining)
}

// Adjusts persisted InlineSpan offsets cleanly when characters are inserted or deleted in block.text
fun adjustInlineSpansOnTextEdit(
    spans: List<InlineSpan>,
    oldText: String,
    newText: String
): List<InlineSpan> {
    if (spans.isEmpty() || oldText == newText) return spans
    var prefix = 0
    val minLen = minOf(oldText.length, newText.length)
    while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
    var suffix = 0
    while (
        suffix < (oldText.length - prefix) &&
        suffix < (newText.length - prefix) &&
        oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
    ) suffix++

    val oldEditEnd = oldText.length - suffix
    val delta = newText.length - oldText.length
    return spans.mapNotNull { sp ->
        val ns = when {
            sp.start < prefix -> sp.start
            sp.start >= oldEditEnd && (sp.start > prefix || delta > 0) -> sp.start + delta
            sp.start <= prefix -> sp.start
            else -> prefix
        }.coerceIn(0, newText.length)
        val ne = when {
            sp.end <= prefix -> sp.end
            sp.end >= oldEditEnd -> sp.end + delta
            else -> prefix + (newText.length - suffix - prefix).coerceAtLeast(0)
        }.coerceIn(ns, newText.length)
        if (ne > ns) sp.copy(start = ns, end = ne) else null
    }
}

fun wsComposeFontFamily(name: String): FontFamily {
    val norm = name.trim().lowercase(Locale.ROOT)
    return when {
        norm.contains("courier") || norm.contains("consolas") || norm.contains("mono") || norm.contains("lucida console") ->
            OfficeTokens.resolveFontFamily("JetBrains Mono")
        norm.contains("georgia") || norm.contains("cambria") || norm.contains("caladea") || norm.contains("garamond") || norm.contains("palatino") ->
            OfficeTokens.resolveFontFamily("Cambria")
        norm.contains("times") || norm.contains("tinos") || norm.contains("serif") ->
            OfficeTokens.resolveFontFamily("Times New Roman")
        else -> OfficeTokens.resolveFontFamily(norm)
    }
}

fun DocDocument.applyWriterTheme(preset: WsWriterThemePreset): DocDocument {
    val updated = blocks.map { b ->
        when (b.type) {
            DocBlockType.TITLE, DocBlockType.HEADING_1 -> b.copy(style = b.style.copy(textColorHex = preset.primaryHex, fontFamily = preset.headingFont))
            DocBlockType.HEADING_2, DocBlockType.HEADING_3, DocBlockType.SUBTITLE -> b.copy(style = b.style.copy(textColorHex = preset.accentHex, fontFamily = preset.headingFont))
            DocBlockType.PARAGRAPH, DocBlockType.BULLET, DocBlockType.NUMBERED, DocBlockType.CHECKLIST -> b.copy(style = b.style.copy(fontFamily = preset.bodyFont, textColorHex = ""))
            else -> b
        }
    }
    return copy(blocks = updated)
}

fun DocDocument.applyWriterStyleSet(set: WsWriterStyleSet): DocDocument {
    val updated = blocks.map { b ->
        when (b.type) {
            DocBlockType.PARAGRAPH, DocBlockType.BULLET, DocBlockType.NUMBERED -> b.copy(
                style = b.style.copy(
                    fontSizeSp = set.bodySizeSp,
                    lineSpacing = set.lineSpacing,
                    spaceAfterDp = set.spaceAfterDp,
                    align = if (set.justifyBody && b.type == DocBlockType.PARAGRAPH) HorizontalAlign.JUSTIFY else b.style.align
                )
            )
            DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3 -> b.copy(
                style = b.style.copy(bold = set.headingBold, spaceBeforeDp = if (set.spaceAfterDp == 0) 2f else 8f)
            )
            else -> b
        }
    }
    return copy(blocks = updated)
}

fun DocDocument.applyQuickField(fieldKey: String, docTitle: String): String {
    val now = Date()
    return when (fieldKey) {
        "DATE" -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(now)
        "DATE_LONG" -> SimpleDateFormat("EEEE, MMMM dd, yyyy", Locale.getDefault()).format(now)
        "TIME" -> SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        "TITLE" -> docTitle
        "WORDS" -> "${countWords()} words"
        "AUTHOR" -> "Shree Office User"
        "BLOCKS" -> "${blocks.size} paragraphs"
        else -> fieldKey
    }
}

fun PageSetup.paperSizeLabel(): String = "$paperSize ${if (isLandscape) "Landscape" else "Portrait"}"

fun PageSetup.marginSummary(): String = when {
    customMarginLeftDp != null -> "Custom (${customMarginLeftDp.toInt()}dp)"
    else -> margin.label
}

fun PaperTheme.paperBgColor(): Color = when (this) {
    PaperTheme.CRISP -> Color(0xFFFFFFFF)
    PaperTheme.SEPIA -> Color(0xFFFBF3E4)
    PaperTheme.SLATE -> Color(0xFF1E293B)
    PaperTheme.DARK -> Color(0xFF0F172A)
}

fun PaperTheme.paperInkColor(): Color = when (this) {
    PaperTheme.CRISP -> Color(0xFF111827)
    PaperTheme.SEPIA -> Color(0xFF3E2723)
    PaperTheme.SLATE -> Color(0xFFF1F5F9)
    PaperTheme.DARK -> Color(0xFFE2E8F0)
}

fun PaperTheme.paperMutedInk(): Color = when (this) {
    PaperTheme.CRISP -> Color(0xFF64748B)
    PaperTheme.SEPIA -> Color(0xFF795548)
    PaperTheme.SLATE -> Color(0xFF94A3B8)
    PaperTheme.DARK -> Color(0xFF94A3B8)
}

fun DocDocument.applyMarginPreset(preset: String): DocDocument {
    val updated = when (preset) {
        "Normal" -> pageSetup.copy(margin = PageMarginPreset.NORMAL, customMarginTopDp = null, customMarginBottomDp = null, customMarginLeftDp = null, customMarginRightDp = null)
        "Narrow" -> pageSetup.copy(margin = PageMarginPreset.NARROW, customMarginTopDp = 18f, customMarginBottomDp = 18f, customMarginLeftDp = 18f, customMarginRightDp = 18f)
        "Moderate" -> pageSetup.copy(margin = PageMarginPreset.NORMAL, customMarginTopDp = 34f, customMarginBottomDp = 34f, customMarginLeftDp = 28f, customMarginRightDp = 28f)
        "Wide" -> pageSetup.copy(margin = PageMarginPreset.WIDE, customMarginTopDp = 42f, customMarginBottomDp = 42f, customMarginLeftDp = 56f, customMarginRightDp = 56f)
        "Mirrored" -> pageSetup.copy(margin = PageMarginPreset.NORMAL, customMarginTopDp = 36f, customMarginBottomDp = 36f, customMarginLeftDp = 42f, customMarginRightDp = 30f)
        else -> pageSetup
    }
    return copy(pageSetup = updated)
}
