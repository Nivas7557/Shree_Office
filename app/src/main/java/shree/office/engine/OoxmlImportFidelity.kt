package shree.office.engine

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import shree.office.model.*
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlin.math.roundToInt

// High-fidelity offline OOXML importer for .docx and .xlsx archives.
// Preserves exact run-level formatting (InlineSpan), paragraph spacing/indents/tabs/alignment,
// styles.xml inheritance, numbering.xml lists, page geometry/margins, workbook sheet order/names,
// theme/tint colors, borders, alignments, and rich sharedStrings.
internal object OoxmlImportFidelity {

    private fun newParser(bytes: ByteArray): XmlPullParser =
        XmlPullParserFactory.newInstance().newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }

    private fun attr(p: XmlPullParser, name: String): String? =
        p.getAttributeValue(null, "w:$name")
            ?: p.getAttributeValue(null, "r:$name")
            ?: p.getAttributeValue(null, name)

    private fun parseOoxmlBool(raw: String?): Boolean {
        if (raw == null) return true // Presence of <w:b/> without val means true
        val v = raw.trim().lowercase()
        return v != "0" && v != "false" && v != "off" && v != "none"
    }

    private fun mapWordFontFamily(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val n = raw.lowercase()
        return when {
            "times" in n || "georgia" in n || "garamond" in n || "cambria" in n || "merriweather" in n || "serif" in n -> "Merriweather"
            "consolas" in n || "courier" in n || "mono" in n || "jetbrains" in n -> "JetBrains"
            else -> "Jakarta"
        }
    }

    private fun mapWordHighlight(raw: String?): String? = when (raw?.lowercase()) {
        "yellow" -> "#FEF08A"
        "green" -> "#BBF7D0"
        "cyan" -> "#A5F3FC"
        "magenta" -> "#FBCFE8"
        "blue" -> "#BFDBFE"
        "red" -> "#FECACA"
        "lightgray", "lightGray" -> "#E2E8F0"
        "darkgray", "darkGray" -> "#CBD5E1"
        "black" -> "#0F172A"
        else -> null
    }

    private fun normalizeHex6(raw: String?): String? {
        val clean = raw?.trim()?.removePrefix("#").orEmpty()
        if (clean.equals("auto", ignoreCase = true) || clean.isEmpty()) return null
        return when (clean.length) {
            6 -> if (clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) "#${clean.uppercase()}" else null
            8 -> if (clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) "#${clean.substring(2).uppercase()}" else null
            else -> null
        }
    }

    // Converts OOXML twips (1/20 pt) into proportional logical dp used by DocsPageLayoutEngine (ptToDp = 0.78)
    private fun twipsToDp(twips: Float): Float = (twips / 20f) * 0.78f

    // Normalize UTF-8/Latin-1 NBSP mojibake (Â) and Wingdings/Symbol PUA codepoints
    internal fun cleanWordText(raw: String): String {
        if (raw.isEmpty()) return raw
        val fixedNbsp = raw
            .replace("\u00C2\u00A0", "\u00A0")
            .replace("\u00C2 ", " ")
            .replace("\u00C2\t", "\t")
        return buildString(fixedNbsp.length) {
            for (i in fixedNbsp.indices) {
                val ch = fixedNbsp[i]
                when {
                    ch == '\u00C2' -> {
                        val next = fixedNbsp.getOrNull(i + 1)
                        if (next != null && !next.isLetterOrDigit()) Unit else append(ch)
                    }
                    ch in '\uF000'..'\uF0FF' -> append(mapWordPuaChar(ch.code))
                    else -> append(ch)
                }
            }
        }
    }

    // Map OOXML <w:sym w:char="..."/> hex glyph to crisp Unicode character
    internal fun mapWordSymbolGlyph(charHex: String?): String {
        val code = charHex?.trim()?.toIntOrNull(16) ?: return "•"
        return if (code in 0xF000..0xF0FF) mapWordPuaChar(code).toString()
        else if (code >= 0x20) code.toChar().toString()
        else "•"
    }

    private fun mapWordPuaChar(code: Int): Char = when (code and 0xFF) {
        0xB7, 0x9F, 0xA8 -> '•'
        0xA7, 0x6E -> '▪'
        0x6F -> '□'
        0x76 -> '❖'
        0xD8, 0xE8 -> '➢'
        0xFC -> '✓'
        0xFE -> '☑'
        0xFB -> '✗'
        0x2D -> '-'
        0x20 -> ' '
        0xE0 -> '→'
        else -> '•'
    }

    // ========================================================================
    // 1. HIGH-FIDELITY .DOCX IMPORT
    // ========================================================================

    private data class RunProps(
        val bold: Boolean? = null,
        val italic: Boolean? = null,
        val underline: Boolean? = null,
        val strikethrough: Boolean? = null,
        val fontSizePt: Float? = null,
        val fontFamily: String? = null,
        val colorHex: String? = null,
        val highlightHex: String? = null,
        val superscript: Boolean? = null,
        val subscript: Boolean? = null
    ) {
        fun merge(override: RunProps): RunProps = RunProps(
            bold = override.bold ?: bold,
            italic = override.italic ?: italic,
            underline = override.underline ?: underline,
            strikethrough = override.strikethrough ?: strikethrough,
            fontSizePt = override.fontSizePt ?: fontSizePt,
            fontFamily = override.fontFamily ?: fontFamily,
            colorHex = override.colorHex ?: colorHex,
            highlightHex = override.highlightHex ?: highlightHex,
            superscript = override.superscript ?: superscript,
            subscript = override.subscript ?: subscript
        )
    }

    private data class ParaProps(
        val styleId: String? = null,
        val align: HorizontalAlign? = null,
        val spaceBeforePt: Float? = null,
        val spaceAfterPt: Float? = null,
        val lineMult: Float? = null,
        val leftIndTwips: Float? = null,
        val rightIndTwips: Float? = null,
        val firstLineTwips: Float? = null,
        val hangingTwips: Float? = null,
        val numId: String? = null,
        val numLevel: Int? = null,
        val shadingHex: String? = null,
        val hasBoxBorder: Boolean? = null,
        val hasBottomBorder: Boolean? = null
    ) {
        fun merge(override: ParaProps): ParaProps = ParaProps(
            styleId = override.styleId ?: styleId,
            align = override.align ?: align,
            spaceBeforePt = override.spaceBeforePt ?: spaceBeforePt,
            spaceAfterPt = override.spaceAfterPt ?: spaceAfterPt,
            lineMult = override.lineMult ?: lineMult,
            leftIndTwips = override.leftIndTwips ?: leftIndTwips,
            rightIndTwips = override.rightIndTwips ?: rightIndTwips,
            firstLineTwips = override.firstLineTwips ?: firstLineTwips,
            hangingTwips = override.hangingTwips ?: hangingTwips,
            numId = override.numId ?: numId,
            numLevel = override.numLevel ?: numLevel,
            shadingHex = override.shadingHex ?: shadingHex,
            hasBoxBorder = override.hasBoxBorder ?: hasBoxBorder,
            hasBottomBorder = override.hasBottomBorder ?: hasBottomBorder
        )
    }

    private data class WordStyleDef(
        val id: String,
        val basedOn: String? = null,
        val name: String = "",
        val rPr: RunProps = RunProps(),
        val pPr: ParaProps = ParaProps()
    )

    private data class RawRun(val text: String, val rPr: RunProps)

    fun importDocx(input: InputStream): DocDocument {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val lower = entry.name.lowercase()
                if (lower == "word/document.xml" ||
                    lower == "word/styles.xml" ||
                    lower == "word/numbering.xml" ||
                    lower.startsWith("word/header") ||
                    lower.startsWith("word/footer")
                ) {
                    entries[lower] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        val docBytes = entries["word/document.xml"] ?: return DocDocument()

        // 1) Parse styles.xml (docDefaults + named paragraph styles with inheritance)
        val (defaultRPr, defaultPPr, styleDefs) = parseDocxStyles(entries["word/styles.xml"])
        fun resolveStyle(styleId: String?): Pair<RunProps, ParaProps> {
            if (styleId.isNullOrBlank()) return defaultRPr to defaultPPr
            val chain = mutableListOf<WordStyleDef>()
            val seen = mutableSetOf<String>()
            var curId: String? = styleId
            while (!curId.isNullOrBlank() && seen.add(curId)) {
                val def = styleDefs[curId] ?: break
                chain.add(def)
                curId = def.basedOn
            }
            var r = defaultRPr
            var p = defaultPPr
            chain.asReversed().forEach { def ->
                r = r.merge(def.rPr)
                p = p.merge(def.pPr)
            }
            return r to p
        }

        // 2) Parse numbering.xml (map numId -> isBullet)
        val numIsBullet = parseDocxNumbering(entries["word/numbering.xml"])

        // 3) Parse header / footer plain text
        val headerText = entries.entries.firstOrNull { it.key.startsWith("word/header") }?.value?.let(::extractPlainXmlText).orEmpty()
        val footerText = entries.entries.firstOrNull { it.key.startsWith("word/footer") }?.value?.let(::extractPlainXmlText).orEmpty()

        // 4) Parse document.xml body paragraph-by-paragraph and run-by-run
        val blocks = mutableListOf<DocBlock>()
        var pageWidthPt: Float? = null
        var pageHeightPt: Float? = null
        var isLandscape = false
        var marginTopDp: Float? = null
        var marginBottomDp: Float? = null
        var marginLeftDp: Float? = null
        var marginRightDp: Float? = null
        var hasPageBorder = false
        var docxWatermarkText = ""

        val p = newParser(docBytes)
        var ev = p.eventType
        var inTable = false
        var tableDepth = 0
        var inCell = false
        var curTable = mutableListOf<MutableList<String>>()
        var curRow = mutableListOf<String>()
        var curCellBuf = StringBuilder()

        var inParagraph = false
        var inPPr = false
        var inPBdr = false
        var inNumPr = false
        var inRun = false
        var inRPr = false
        var inSectPr = false
        var inPgBorders = false
        var txbxDepth = 0
        val txbxParaLines = mutableListOf<String>()
        var curTxbxLine = StringBuilder()

        var curParaProps = ParaProps()
        var curRunProps = RunProps()
        val curRuns = mutableListOf<RawRun>()
        var curRunText = StringBuilder()
        var pendingPageBreakInPara = false
        var borderSides = mutableSetOf<String>()

        fun flushRun() {
            if (curRunText.isNotEmpty()) {
                curRuns.add(RawRun(curRunText.toString(), curRunProps))
                curRunText = StringBuilder()
            }
        }

        fun finalizeParagraph() {
            if (pendingPageBreakInPara && curRuns.all { it.text.isBlank() }) {
                blocks.add(DocBlock(type = DocBlockType.PAGE_BREAK))
                pendingPageBreakInPara = false
                return
            }

            val fullRawText = buildString { curRuns.forEach { append(it.text) } }
            if (fullRawText.isNotEmpty() && isDecorativeTextureText(fullRawText)) {
                // Word cover page keyboard texture pattern — skip adding as document body block
                if (docxWatermarkText.isBlank()) {
                    docxWatermarkText = "DRAFT"
                }
                pendingPageBreakInPara = false
                return
            }

            val (styleRPr, stylePPr) = resolveStyle(curParaProps.styleId)
            val effPPr = stylePPr.merge(curParaProps)
            val styleName = styleDefs[curParaProps.styleId]?.name?.lowercase().orEmpty()
            val sidLow = curParaProps.styleId?.lowercase().orEmpty()

            // Horizontal divider paragraph (empty text with bottom border only)
            if (fullRawText.isBlank() && effPPr.hasBottomBorder == true && effPPr.hasBoxBorder != true) {
                blocks.add(DocBlock(type = DocBlockType.DIVIDER))
                return
            }

            // Detect block type faithfully from OOXML styleId / numbering ONLY (never guess from bold!)
            val isListNum = !effPPr.numId.isNullOrBlank() && effPPr.numId != "0"
            val blockType = when {
                isListNum -> if (numIsBullet[effPPr.numId] == true) DocBlockType.BULLET else DocBlockType.NUMBERED
                sidLow == "title" || styleName == "title" -> DocBlockType.TITLE
                sidLow == "subtitle" || styleName == "subtitle" -> DocBlockType.SUBTITLE
                sidLow == "heading1" || sidLow == "heading 1" || styleName == "heading 1" -> DocBlockType.HEADING_1
                sidLow == "heading2" || sidLow == "heading 2" || styleName == "heading 2" -> DocBlockType.HEADING_2
                sidLow == "heading3" || sidLow == "heading 3" || styleName == "heading 3" -> DocBlockType.HEADING_3
                sidLow == "quote" || sidLow == "intensequote" -> DocBlockType.QUOTE
                else -> DocBlockType.PARAGRAPH
            }

            // Compute resolved per-run styles
            val resolvedRuns = curRuns.map { it.text to styleRPr.merge(it.rPr) }
            val visibleRuns = resolvedRuns.filter { it.first.isNotBlank() }

            // Compute base paragraph typography from visible runs (use most common/uniform only!)
            val baseFontSizePt = visibleRuns.mapNotNull { it.second.fontSizePt }
                .takeIf { it.isNotEmpty() }
                ?.groupBy { it }
                ?.maxByOrNull { it.value.size }
                ?.key
                ?: styleRPr.fontSizePt
                ?: 11f
            val baseFontFamily = visibleRuns.mapNotNull { it.second.fontFamily }
                .takeIf { it.isNotEmpty() }
                ?.groupBy { it }
                ?.maxByOrNull { it.value.size }
                ?.key
                ?: styleRPr.fontFamily
                ?: "Jakarta"

            // Hoist boolean/color ONLY if EVERY visible run shares the exact same value
            val allBold = visibleRuns.isNotEmpty() && visibleRuns.all { it.second.bold == true }
            val allItalic = visibleRuns.isNotEmpty() && visibleRuns.all { it.second.italic == true }
            val allUnder = visibleRuns.isNotEmpty() && visibleRuns.all { it.second.underline == true }
            val allStrike = visibleRuns.isNotEmpty() && visibleRuns.all { it.second.strikethrough == true }
            val uniqueColors = visibleRuns.map { it.second.colorHex }.distinct()
            val baseColorHex = if (uniqueColors.size == 1) uniqueColors.first().orEmpty() else ""

            // Build exact character-range InlineSpans ONLY for runs that differ from paragraph base style
            val inlineSpans = mutableListOf<InlineSpan>()
            var cursor = 0
            for ((segText, r) in resolvedRuns) {
                val len = segText.length
                if (len > 0 && segText.isNotEmpty()) {
                    val rBold = r.bold == true
                    val rItalic = r.italic == true
                    val rUnder = r.underline == true
                    val rStrike = r.strikethrough == true
                    val rCol = r.colorHex.orEmpty()
                    val rHl = r.highlightHex.orEmpty()
                    val rSize = r.fontSizePt
                    val rFam = r.fontFamily
                    val rSup = r.superscript == true
                    val rSub = r.subscript == true

                    val diffBold = if (rBold != allBold) rBold else null
                    val diffItalic = if (rItalic != allItalic) rItalic else null
                    val diffUnder = if (rUnder != allUnder) rUnder else null
                    val diffStrike = if (rStrike != allStrike) rStrike else null
                    val diffColor = if (rCol.isNotEmpty() && rCol != baseColorHex) rCol else null
                    val diffHl = if (rHl.isNotEmpty()) rHl else null
                    val diffSize = if (rSize != null && kotlin.math.abs(rSize - baseFontSizePt) >= 0.5f) (rSize * 0.96f).coerceIn(7f, 48f) else null
                    val diffFam = if (rFam != null && rFam != baseFontFamily) rFam else null
                    val diffSup = if (rSup) true else null
                    val diffSub = if (rSub) true else null

                    if (diffBold != null || diffItalic != null || diffUnder != null || diffStrike != null ||
                        diffColor != null || diffHl != null || diffSize != null || diffFam != null ||
                        diffSup != null || diffSub != null
                    ) {
                        inlineSpans.add(
                            InlineSpan(
                                start = cursor,
                                end = cursor + len,
                                bold = diffBold,
                                italic = diffItalic,
                                underline = diffUnder,
                                strikethrough = diffStrike,
                                textColorHex = diffColor,
                                highlightColorHex = diffHl,
                                fontSizeSp = diffSize,
                                fontFamily = diffFam,
                                superscript = diffSup,
                                subscript = diffSub
                            )
                        )
                    }
                    cursor += len
                }
            }

            // Convert Word spacing/indent accurately (0pt means 0dp — NO artificial bloat!)
            val spaceBeforeDp = twipsToDp((effPPr.spaceBeforePt ?: 0f) * 20f).coerceIn(0f, 36f)
            val spaceAfterDp = twipsToDp((effPPr.spaceAfterPt ?: 0f) * 20f).roundToInt().coerceIn(0, 32)
            val lineSpacing = (effPPr.lineMult ?: 1.12f).coerceIn(1.0f, 2.5f)
            val leftIndDp = twipsToDp(effPPr.leftIndTwips ?: 0f).coerceIn(0f, 180f)
            val rightIndDp = twipsToDp(effPPr.rightIndTwips ?: 0f).coerceIn(0f, 140f)
            val firstLineDp = when {
                effPPr.hangingTwips != null && effPPr.hangingTwips > 0f -> -twipsToDp(effPPr.hangingTwips).roundToInt().coerceIn(0, 80)
                effPPr.firstLineTwips != null && effPPr.firstLineTwips > 0f -> twipsToDp(effPPr.firstLineTwips).roundToInt().coerceIn(0, 80)
                else -> 0
            }
            val listIndentLevel = if (isListNum) (effPPr.numLevel ?: 0).coerceIn(0, 4) else 0

            // Preserve exact base point size cleanly
            val finalFontSizeSp = baseFontSizePt.coerceIn(7.5f, 48f)
            blocks.add(
                DocBlock(
                    type = blockType,
                    text = fullRawText,
                    style = TextFormatStyle(
                        fontFamily = baseFontFamily,
                        fontSizeSp = finalFontSizeSp,
                        bold = allBold,
                        italic = allItalic,
                        underline = allUnder,
                        strikethrough = allStrike,
                        textColorHex = baseColorHex,
                        paragraphShadingHex = effPPr.shadingHex.orEmpty(),
                        paragraphBorder = effPPr.hasBoxBorder == true,
                        align = effPPr.align ?: HorizontalAlign.LEFT,
                        lineSpacing = lineSpacing,
                        firstLineIndentDp = firstLineDp,
                        leftIndentDp = leftIndDp,
                        rightIndentDp = rightIndDp,
                        spaceBeforeDp = spaceBeforeDp,
                        spaceAfterDp = spaceAfterDp,
                        indentLevel = listIndentLevel
                    ),
                    inlineSpans = inlineSpans
                )
            )
            if (pendingPageBreakInPara) {
                blocks.add(DocBlock(type = DocBlockType.PAGE_BREAK))
                pendingPageBreakInPara = false
            }
        }

        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    val local = p.name.substringAfter(':')
                    // Isolate nested <w:txbxContent> so text-box paragraphs/runs never mutate outer paragraph state
                    if (local == "txbxContent") {
                        txbxDepth++
                        if (txbxDepth == 1) {
                            txbxParaLines.clear()
                            curTxbxLine = StringBuilder()
                        }
                        ev = p.next()
                        continue
                    }
                    if (txbxDepth > 0) {
                        when (local) {
                            "p" -> if (curTxbxLine.isNotEmpty()) {
                                txbxParaLines.add(curTxbxLine.toString().trim())
                                curTxbxLine = StringBuilder()
                            }
                            "tab" -> curTxbxLine.append('\t')
                            "br" -> curTxbxLine.append('\n')
                            "sym" -> curTxbxLine.append(mapWordSymbolGlyph(attr(p, "char")))
                            "t" -> curTxbxLine.append(cleanWordText(p.nextText()))
                        }
                        ev = p.next()
                        continue
                    }
                    when (local) {
                        "sectPr" -> inSectPr = true
                        "pgBorders" -> if (inSectPr) inPgBorders = true
                        "pgSz" -> if (inSectPr) {
                            attr(p, "w")?.toFloatOrNull()?.let { pageWidthPt = it / 20f }
                            attr(p, "h")?.toFloatOrNull()?.let { pageHeightPt = it / 20f }
                            isLandscape = attr(p, "orient").equals("landscape", ignoreCase = true)
                        }
                        "pgMar" -> if (inSectPr) {
                            attr(p, "top")?.toFloatOrNull()?.let { marginTopDp = twipsToDp(it).coerceIn(10f, 80f) }
                            attr(p, "bottom")?.toFloatOrNull()?.let { marginBottomDp = twipsToDp(it).coerceIn(10f, 80f) }
                            attr(p, "left")?.toFloatOrNull()?.let { marginLeftDp = twipsToDp(it).coerceIn(10f, 80f) }
                            attr(p, "right")?.toFloatOrNull()?.let { marginRightDp = twipsToDp(it).coerceIn(10f, 80f) }
                        }
                        "tbl" -> {
                            tableDepth++
                            if (tableDepth == 1) { inTable = true; curTable = mutableListOf() }
                        }
                        "tr" -> if (inTable && tableDepth == 1) curRow = mutableListOf()
                        "tc" -> if (inTable && tableDepth == 1) { inCell = true; curCellBuf = StringBuilder() }
                        "p" -> if (inCell) {
                            if (curCellBuf.isNotEmpty() && !curCellBuf.endsWith("\n")) curCellBuf.append("\n")
                        } else if (!inTable) {
                            inParagraph = true
                            curParaProps = ParaProps()
                            curRuns.clear()
                            pendingPageBreakInPara = false
                        }
                        "pPr" -> if (inParagraph && !inCell) inPPr = true
                        "pBdr" -> if (inPPr) { inPBdr = true; borderSides.clear() }
                        "top", "bottom", "left", "right" -> {
                            if (inPgBorders) {
                                val v = attr(p, "val").orEmpty()
                                if (v.isNotEmpty() && !v.equals("none", ignoreCase = true) && !v.equals("nil", ignoreCase = true)) {
                                    hasPageBorder = true
                                }
                            } else if (inPBdr) {
                                val v = attr(p, "val").orEmpty()
                                if (v.isNotEmpty() && !v.equals("none", ignoreCase = true) && !v.equals("nil", ignoreCase = true)) {
                                    borderSides.add(local)
                                }
                            }
                        }
                        "numPr" -> if (inPPr) inNumPr = true
                        "ilvl" -> if (inNumPr) attr(p, "val")?.toIntOrNull()?.let { curParaProps = curParaProps.copy(numLevel = it) }
                        "numId" -> if (inNumPr) attr(p, "val")?.let { curParaProps = curParaProps.copy(numId = it) }
                        "pStyle" -> if (inPPr) curParaProps = curParaProps.copy(styleId = attr(p, "val"))
                        "jc" -> if (inPPr) {
                            val jc = when (attr(p, "val")?.lowercase().orEmpty()) {
                                "center" -> HorizontalAlign.CENTER
                                "right", "end" -> HorizontalAlign.RIGHT
                                "both", "justify", "distribute" -> HorizontalAlign.JUSTIFY
                                else -> HorizontalAlign.LEFT
                            }
                            curParaProps = curParaProps.copy(align = jc)
                        }
                        "spacing" -> if (inPPr) {
                            val beforePt = attr(p, "before")?.toFloatOrNull()?.div(20f)
                            val afterPt = attr(p, "after")?.toFloatOrNull()?.div(20f)
                            val lineVal = attr(p, "line")?.toFloatOrNull()
                            val lineRule = attr(p, "lineRule")?.lowercase().orEmpty()
                            val lineMult = when {
                                lineVal == null -> null
                                lineRule == "exact" || lineRule == "atleast" -> (lineVal / 240f).coerceIn(0.95f, 2.5f)
                                else -> (lineVal / 240f).coerceIn(1.0f, 2.5f)
                            }
                            curParaProps = curParaProps.copy(
                                spaceBeforePt = beforePt ?: curParaProps.spaceBeforePt,
                                spaceAfterPt = afterPt ?: curParaProps.spaceAfterPt,
                                lineMult = lineMult ?: curParaProps.lineMult
                            )
                        }
                        "ind" -> if (inPPr) {
                            val left = (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull()
                            val right = (attr(p, "right") ?: attr(p, "end"))?.toFloatOrNull()
                            val firstLine = attr(p, "firstLine")?.toFloatOrNull()
                            val hanging = attr(p, "hanging")?.toFloatOrNull()
                            curParaProps = curParaProps.copy(
                                leftIndTwips = left ?: curParaProps.leftIndTwips,
                                rightIndTwips = right ?: curParaProps.rightIndTwips,
                                firstLineTwips = firstLine ?: curParaProps.firstLineTwips,
                                hangingTwips = hanging ?: curParaProps.hangingTwips
                            )
                        }
                        "shd" -> {
                            val fill = normalizeHex6(attr(p, "fill"))?.takeUnless { it == "#FFFFFF" || it == "#000000" }
                            if (fill != null) {
                                if (inRPr) curRunProps = curRunProps.copy(highlightHex = fill)
                                else if (inPPr) curParaProps = curParaProps.copy(shadingHex = fill)
                            }
                        }
                        "r" -> if (inParagraph && !inCell) {
                            inRun = true
                            curRunProps = RunProps()
                            curRunText = StringBuilder()
                        }
                        "rPr" -> if (inRun && !inCell) inRPr = true
                        "b" -> if (inRPr) curRunProps = curRunProps.copy(bold = parseOoxmlBool(attr(p, "val")))
                        "i" -> if (inRPr) curRunProps = curRunProps.copy(italic = parseOoxmlBool(attr(p, "val")))
                        "u" -> if (inRPr) {
                            val uVal = attr(p, "val")
                            curRunProps = curRunProps.copy(underline = uVal == null || !uVal.equals("none", ignoreCase = true))
                        }
                        "strike", "dstrike" -> if (inRPr) curRunProps = curRunProps.copy(strikethrough = parseOoxmlBool(attr(p, "val")))
                        "sz" -> if (inRPr) attr(p, "val")?.toFloatOrNull()?.let { curRunProps = curRunProps.copy(fontSizePt = it / 2f) }
                        "rFonts" -> if (inRPr) {
                            val fam = mapWordFontFamily(attr(p, "ascii") ?: attr(p, "hAnsi") ?: attr(p, "cs"))
                            if (fam != null) curRunProps = curRunProps.copy(fontFamily = fam)
                        }
                        "color" -> if (inRPr) {
                            normalizeHex6(attr(p, "val"))?.let { curRunProps = curRunProps.copy(colorHex = it) }
                        }
                        "highlight" -> if (inRPr) {
                            mapWordHighlight(attr(p, "val"))?.let { curRunProps = curRunProps.copy(highlightHex = it) }
                        }
                        "vertAlign" -> if (inRPr) {
                            when (attr(p, "val")?.lowercase()) {
                                "superscript" -> curRunProps = curRunProps.copy(superscript = true)
                                "subscript" -> curRunProps = curRunProps.copy(subscript = true)
                            }
                        }
                        "tab" -> {
                            if (inCell) curCellBuf.append("\t")
                            else if (inRun) curRunText.append("\t")
                            else if (inParagraph) { curRuns.add(RawRun("\t", RunProps())) }
                        }
                        "br" -> {
                            val brType = attr(p, "type")?.lowercase()
                            if (brType == "page") {
                                if (!inCell) pendingPageBreakInPara = true
                            } else {
                                if (inCell) curCellBuf.append("\n")
                                else if (inRun) curRunText.append("\n")
                            }
                        }
                        "sym" -> {
                            val glyph = mapWordSymbolGlyph(attr(p, "char"))
                            if (inCell) curCellBuf.append(glyph)
                            else if (inRun) curRunText.append(glyph)
                            else if (inParagraph) curRuns.add(RawRun(glyph, RunProps()))
                        }
                        "t" -> {
                            val txt = cleanWordText(p.nextText())
                            if (inCell) curCellBuf.append(txt)
                            else if (inRun) curRunText.append(txt)
                            else if (inParagraph) curRuns.add(RawRun(txt, RunProps()))
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endLocal = p.name.substringAfter(':')
                    if (endLocal == "txbxContent" && txbxDepth > 0) {
                        txbxDepth--
                        if (txbxDepth == 0) {
                            if (curTxbxLine.isNotEmpty()) {
                                txbxParaLines.add(curTxbxLine.toString().trim())
                                curTxbxLine = StringBuilder()
                            }
                            val boxText = txbxParaLines.filter { it.isNotBlank() }.joinToString("\n")
                            if (boxText.isNotEmpty()) {
                                if (isDecorativeTextureText(boxText)) {
                                    // Decorative keyboard texture watermark from Word cover templates — skip foreground block
                                    if (docxWatermarkText.isBlank()) {
                                        docxWatermarkText = "DRAFT"
                                    }
                                } else {
                                    val isCoverTitle = blocks.isEmpty() || blocks.all { it.text.isBlank() }
                                    blocks.add(
                                        DocBlock(
                                            type = if (isCoverTitle) DocBlockType.TITLE else DocBlockType.TEXT_BOX,
                                            text = boxText,
                                            style = TextFormatStyle(
                                                align = HorizontalAlign.CENTER,
                                                bold = isCoverTitle,
                                                fontSizeSp = if (isCoverTitle) 22f else 11.5f,
                                                paragraphBorder = isCoverTitle
                                            )
                                        )
                                    )
                                }
                            }
                        }
                        ev = p.next()
                        continue
                    }
                    if (txbxDepth > 0) {
                        ev = p.next()
                        continue
                    }
                    when (endLocal) {
                        "pgBorders" -> inPgBorders = false
                        "sectPr" -> inSectPr = false
                        "pBdr" -> if (inPBdr) {
                            if (borderSides.containsAll(listOf("top", "bottom", "left", "right"))) {
                                curParaProps = curParaProps.copy(hasBoxBorder = true)
                            } else if ("bottom" in borderSides) {
                                curParaProps = curParaProps.copy(hasBottomBorder = true)
                            }
                            inPBdr = false
                        }
                        "numPr" -> inNumPr = false
                        "pPr" -> inPPr = false
                        "rPr" -> inRPr = false
                        "r" -> if (inRun) { flushRun(); inRun = false }
                        "tc" -> if (inCell) { curRow.add(curCellBuf.toString().trim()); inCell = false }
                        "tr" -> if (inTable && tableDepth == 1) { if (curRow.isNotEmpty()) curTable.add(curRow) }
                        "tbl" -> {
                            if (tableDepth == 1 && curTable.isNotEmpty()) {
                                blocks.add(DocBlock(type = DocBlockType.TABLE, tableRows = curTable.map { it.toList() }))
                                inTable = false
                            }
                            tableDepth = (tableDepth - 1).coerceAtLeast(0)
                        }
                        "p" -> if (inParagraph && !inCell && !inTable) {
                            finalizeParagraph()
                            inParagraph = false
                        }
                    }
                }
            }
            ev = p.next()
        }

        // Trim trailing empty blank blocks added at the very end by Word
        val cleaned = blocks.dropLastWhile { it.type == DocBlockType.PARAGRAPH && it.text.isEmpty() }
            .ifEmpty { listOf(DocBlock()) }

        // Detect closest PaperSize preset label from OOXML pgSz
        val paperSize = when {
            pageWidthPt == null || pageHeightPt == null -> "A4"
            else -> {
                val shortSide = minOf(pageWidthPt, pageHeightPt)
                val longSide = maxOf(pageWidthPt, pageHeightPt)
                when {
                    kotlin.math.abs(shortSide - 420f) < 25f -> "A5"
                    kotlin.math.abs(longSide - 1008f) < 30f -> "Legal"
                    kotlin.math.abs(shortSide - 612f) < 16f && kotlin.math.abs(longSide - 792f) < 20f -> "Letter"
                    else -> "A4"
                }
            }
        }

        return DocDocument(
            blocks = cleaned,
            pageSetup = PageSetup(
                isLandscape = isLandscape,
                paperSize = paperSize,
                paperTheme = PaperTheme.CRISP,
                watermarkText = docxWatermarkText,
                headerText = headerText,
                footerText = footerText,
                showPageNumbers = footerText.isBlank(),
                showPageBorder = hasPageBorder,
                customMarginTopDp = marginTopDp,
                customMarginBottomDp = marginBottomDp,
                customMarginLeftDp = marginLeftDp,
                customMarginRightDp = marginRightDp,
                customPageWidthPt = pageWidthPt,
                customPageHeightPt = pageHeightPt
            )
        )
    }

    internal fun isDecorativeTextureText(text: String): Boolean {
        val clean = text.filter { it.isLetter() }.lowercase(java.util.Locale.US)
        if (clean.length < 25) return false
        val keyboardRows = listOf("qwerty", "asdfgh", "zxcvbn", "yuiop", "ghjkl", "cvbnm")
        var rowHits = 0
        for (row in keyboardRows) {
            if (clean.contains(row)) rowHits++
        }
        val qwertyCount = clean.windowed(6, 1).count { it == "qwerty" }
        return rowHits >= 2 || qwertyCount >= 2 || (clean.length >= 40 && clean.contains("qwertyuiop"))
    }

    private fun parseDocxStyles(bytes: ByteArray?): Triple<RunProps, ParaProps, Map<String, WordStyleDef>> {
        if (bytes == null) return Triple(RunProps(), ParaProps(), emptyMap())
        var defaultRPr = RunProps(fontSizePt = 11f, fontFamily = "Jakarta")
        var defaultPPr = ParaProps(spaceAfterPt = 0f, lineMult = 1.12f)
        val styles = mutableMapOf<String, WordStyleDef>()

        val p = newParser(bytes)
        var ev = p.eventType
        var inDocDefaults = false
        var inStyle = false
        var inRPr = false
        var inPPr = false
        var curStyleId = ""; var curBasedOn: String? = null; var curName = ""
        var curRPr = RunProps(); var curPPr = ParaProps()

        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    when (p.name.substringAfter(':')) {
                        "docDefaults" -> inDocDefaults = true
                        "style" -> {
                            inStyle = true
                            curStyleId = attr(p, "styleId").orEmpty()
                            curBasedOn = null; curName = ""
                            curRPr = RunProps(); curPPr = ParaProps()
                        }
                        "name" -> if (inStyle) curName = attr(p, "val").orEmpty()
                        "basedOn" -> if (inStyle) curBasedOn = attr(p, "val")
                        "rPr" -> inRPr = true
                        "pPr" -> inPPr = true
                        "b" -> if (inRPr) curRPr = curRPr.copy(bold = parseOoxmlBool(attr(p, "val")))
                        "i" -> if (inRPr) curRPr = curRPr.copy(italic = parseOoxmlBool(attr(p, "val")))
                        "u" -> if (inRPr) {
                            val v = attr(p, "val")
                            curRPr = curRPr.copy(underline = v == null || !v.equals("none", ignoreCase = true))
                        }
                        "strike" -> if (inRPr) curRPr = curRPr.copy(strikethrough = parseOoxmlBool(attr(p, "val")))
                        "sz" -> if (inRPr) attr(p, "val")?.toFloatOrNull()?.let { curRPr = curRPr.copy(fontSizePt = it / 2f) }
                        "rFonts" -> if (inRPr) mapWordFontFamily(attr(p, "ascii") ?: attr(p, "hAnsi"))?.let { curRPr = curRPr.copy(fontFamily = it) }
                        "color" -> if (inRPr) normalizeHex6(attr(p, "val"))?.let { curRPr = curRPr.copy(colorHex = it) }
                        "jc" -> if (inPPr) {
                            val jc = when (attr(p, "val")?.lowercase().orEmpty()) {
                                "center" -> HorizontalAlign.CENTER
                                "right", "end" -> HorizontalAlign.RIGHT
                                "both", "justify" -> HorizontalAlign.JUSTIFY
                                else -> HorizontalAlign.LEFT
                            }
                            curPPr = curPPr.copy(align = jc)
                        }
                        "spacing" -> if (inPPr) {
                            val beforePt = attr(p, "before")?.toFloatOrNull()?.div(20f)
                            val afterPt = attr(p, "after")?.toFloatOrNull()?.div(20f)
                            val lineVal = attr(p, "line")?.toFloatOrNull()?.div(240f)?.coerceIn(1.0f, 2.5f)
                            curPPr = curPPr.copy(
                                spaceBeforePt = beforePt ?: curPPr.spaceBeforePt,
                                spaceAfterPt = afterPt ?: curPPr.spaceAfterPt,
                                lineMult = lineVal ?: curPPr.lineMult
                            )
                        }
                        "ind" -> if (inPPr) {
                            curPPr = curPPr.copy(
                                leftIndTwips = (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull() ?: curPPr.leftIndTwips,
                                rightIndTwips = (attr(p, "right") ?: attr(p, "end"))?.toFloatOrNull() ?: curPPr.rightIndTwips,
                                firstLineTwips = attr(p, "firstLine")?.toFloatOrNull() ?: curPPr.firstLineTwips,
                                hangingTwips = attr(p, "hanging")?.toFloatOrNull() ?: curPPr.hangingTwips
                            )
                        }
                    }
                }
                XmlPullParser.END_TAG -> when (p.name.substringAfter(':')) {
                    "rPr" -> {
                        if (inDocDefaults && !inStyle) defaultRPr = defaultRPr.merge(curRPr)
                        inRPr = false
                    }
                    "pPr" -> {
                        if (inDocDefaults && !inStyle) defaultPPr = defaultPPr.merge(curPPr)
                        inPPr = false
                    }
                    "docDefaults" -> { inDocDefaults = false; curRPr = RunProps(); curPPr = ParaProps() }
                    "style" -> {
                        if (inStyle && curStyleId.isNotEmpty()) {
                            styles[curStyleId] = WordStyleDef(curStyleId, curBasedOn, curName, curRPr, curPPr)
                        }
                        inStyle = false
                    }
                }
            }
            ev = p.next()
        }
        return Triple(defaultRPr, defaultPPr, styles)
    }

    private fun parseDocxNumbering(bytes: ByteArray?): Map<String, Boolean> {
        if (bytes == null) return emptyMap()
        val abstractIsBullet = mutableMapOf<String, Boolean>()
        val numToAbstract = mutableMapOf<String, String>()
        val p = newParser(bytes)
        var ev = p.eventType
        var curAbsId = ""; var curNumId = ""
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> when (p.name.substringAfter(':')) {
                    "abstractNum" -> curAbsId = attr(p, "abstractNumId").orEmpty()
                    "numFmt" -> if (curAbsId.isNotEmpty() && curAbsId !in abstractIsBullet) {
                        abstractIsBullet[curAbsId] = attr(p, "val").equals("bullet", ignoreCase = true)
                    }
                    "num" -> curNumId = attr(p, "numId").orEmpty()
                    "abstractNumId" -> if (curNumId.isNotEmpty()) {
                        attr(p, "val")?.let { numToAbstract[curNumId] = it }
                    }
                }
                XmlPullParser.END_TAG -> when (p.name.substringAfter(':')) {
                    "abstractNum" -> curAbsId = ""
                    "num" -> curNumId = ""
                }
            }
            ev = p.next()
        }
        return numToAbstract.mapValues { (_, abs) -> abstractIsBullet[abs] ?: true }
    }

    private fun extractPlainXmlText(xmlBytes: ByteArray): String {
        val sb = StringBuilder()
        val p = newParser(xmlBytes)
        var e = p.eventType
        while (e != XmlPullParser.END_DOCUMENT) {
            if (e == XmlPullParser.START_TAG && p.name.substringAfter(':') == "t") sb.append(p.nextText())
            e = p.next()
        }
        return sb.toString().trim()
    }

    // ========================================================================
    // 2. HIGH-FIDELITY .XLSX IMPORT
    // ========================================================================

    private val EXCEL_DEFAULT_THEME = listOf(
        "#FFFFFF", "#000000", "#E7E6E6", "#44546A", "#4472C4",
        "#ED7D31", "#A5A5A5", "#FFC000", "#5B9BD5", "#70AD47"
    )

    private val EXCEL_INDEXED_COLORS = mapOf(
        0 to "#000000", 1 to "#FFFFFF", 2 to "#FF0000", 3 to "#00FF00", 4 to "#0000FF",
        5 to "#FFFF00", 6 to "#FF00FF", 7 to "#00FFFF", 8 to "#000000", 9 to "#FFFFFF",
        10 to "#FF0000", 11 to "#00FF00", 12 to "#0000FF", 13 to "#FFFF00", 14 to "#FF00FF",
        15 to "#00FFFF", 16 to "#800000", 17 to "#008000", 18 to "#000080", 19 to "#808000",
        20 to "#800080", 21 to "#008080", 22 to "#C0C0C0", 23 to "#808080", 24 to "#9999FF",
        25 to "#993366", 26 to "#FFFFCC", 27 to "#CCFFFF", 28 to "#660066", 29 to "#FF8080",
        30 to "#0066CC", 31 to "#CCCCFF", 32 to "#000080", 33 to "#FF00FF", 34 to "#FFFF00",
        35 to "#00FFFF", 36 to "#800080", 37 to "#800000", 38 to "#008080", 39 to "#0000FF",
        40 to "#00CCFF", 41 to "#CCFFFF", 42 to "#CCFFCC", 43 to "#FFFF99", 44 to "#99CCFF",
        45 to "#FF99CC", 46 to "#CC99FF", 47 to "#FFCC99", 48 to "#3366FF", 49 to "#33CCCC",
        50 to "#99CC00", 51 to "#FFCC00", 52 to "#FF9900", 53 to "#FF6600", 54 to "#666699",
        55 to "#969696", 56 to "#003366", 57 to "#339966", 58 to "#003300", 59 to "#333300",
        60 to "#993300", 61 to "#993366", 62 to "#333399", 63 to "#333333"
    )

    private fun applyTint(hex: String, tint: Double): String {
        val clean = hex.removePrefix("#")
        if (clean.length != 6 || kotlin.math.abs(tint) < 0.01) return hex
        val r = clean.substring(0, 2).toInt(16)
        val g = clean.substring(2, 4).toInt(16)
        val b = clean.substring(4, 6).toInt(16)
        fun adj(c: Int): Int = if (tint < 0) (c * (1.0 + tint)).roundToInt().coerceIn(0, 255)
        else (c * (1.0 - tint) + 255.0 * tint).roundToInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", adj(r), adj(g), adj(b))
    }

    private fun parseExcelColor(p: XmlPullParser, themePalette: List<String>): String? {
        val rgb = p.getAttributeValue(null, "rgb")
        if (!rgb.isNullOrBlank()) return normalizeHex6(rgb)
        val themeIdx = p.getAttributeValue(null, "theme")?.toIntOrNull()
        if (themeIdx != null) {
            val base = themePalette.getOrNull(themeIdx) ?: return null
            val tint = p.getAttributeValue(null, "tint")?.toDoubleOrNull() ?: 0.0
            return applyTint(base, tint)
        }
        val indexed = p.getAttributeValue(null, "indexed")?.toIntOrNull()
        if (indexed != null && indexed != 64 && indexed != 65) return EXCEL_INDEXED_COLORS[indexed]
        return null
    }

    fun importXlsx(input: InputStream): SheetWorkbook {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val nm = entry.name.replace('\\', '/')
                if (nm.endsWith(".xml", ignoreCase = true) || nm.endsWith(".rels", ignoreCase = true)) {
                    entries[nm] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        // 1) Parse theme1.xml palette
        val themePalette = parseXlsxTheme(entries["xl/theme/theme1.xml"]).ifEmpty { EXCEL_DEFAULT_THEME }

        // 2) Parse workbook.xml + workbook.xml.rels for TRUE sheet names & tab order
        val relTargets = mutableMapOf<String, String>()
        entries["xl/_rels/workbook.xml.rels"]?.let { bytes ->
            val p = newParser(bytes)
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && p.name.substringAfter(':') == "Relationship") {
                    val id = p.getAttributeValue(null, "Id").orEmpty()
                    val target = p.getAttributeValue(null, "Target").orEmpty().trimStart('/')
                    if (id.isNotEmpty() && target.isNotEmpty()) {
                        relTargets[id] = if (target.startsWith("xl/")) target else "xl/$target"
                    }
                }
                ev = p.next()
            }
        }
        val orderedSheets = mutableListOf<Pair<String, String>>() // (sheetName, zipPath)
        entries["xl/workbook.xml"]?.let { bytes ->
            val p = newParser(bytes)
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && p.name.substringAfter(':') == "sheet") {
                    val name = p.getAttributeValue(null, "name").orEmpty().ifBlank { "Sheet${orderedSheets.size + 1}" }
                    val rId = p.getAttributeValue(null, "r:id") ?: p.getAttributeValue(null, "id")
                    val path = rId?.let { relTargets[it] } ?: "xl/worksheets/sheet${orderedSheets.size + 1}.xml"
                    orderedSheets.add(name to path)
                }
                ev = p.next()
            }
        }
        if (orderedSheets.isEmpty()) {
            entries.keys.filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                .sortedBy { it.filter(Char::isDigit).toIntOrNull() ?: 999 }
                .forEachIndexed { idx, path -> orderedSheets.add("Sheet${idx + 1}" to path) }
        }

        // 3) Parse sharedStrings.xml preserving multi-run text concatenation
        val sharedStrings = mutableListOf<String>()
        entries["xl/sharedStrings.xml"]?.let { bytes ->
            val p = newParser(bytes)
            var ev = p.eventType
            val sb = StringBuilder()
            var inSi = false; var inPhonetic = false
            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> when (p.name.substringAfter(':')) {
                        "si" -> { inSi = true; sb.clear() }
                        "rPh" -> inPhonetic = true
                        "t" -> if (inSi && !inPhonetic) sb.append(p.nextText())
                    }
                    XmlPullParser.END_TAG -> when (p.name.substringAfter(':')) {
                        "rPh" -> inPhonetic = false
                        "si" -> if (inSi) { sharedStrings.add(sb.toString()); inSi = false }
                    }
                }
                ev = p.next()
            }
        }

        // 4) Parse xl/styles.xml (fonts, solid patternFills, per-side borders+colors, numFmts, cellXfs with apply* flags)
        data class ParsedFont(val bold: Boolean = false, val italic: Boolean = false, val underline: Boolean = false, val strike: Boolean = false, val sizeSp: Float = 11f, val colorHex: String = "", val family: String = "")
        data class ParsedBorder(val legacy: CellBorderStyle = CellBorderStyle.DEFAULT, val top: String = "", val right: String = "", val bottom: String = "", val left: String = "")
        val parsedFonts = mutableListOf<ParsedFont>()
        val parsedFills = mutableListOf<String>()
        val parsedBorders = mutableListOf<ParsedBorder>()
        val customNumFmts = mutableMapOf<Int, String>()
        val parsedStyles = mutableListOf<CellStyle>()

        entries["xl/styles.xml"]?.let { bytes ->
            val p = newParser(bytes)
            var ev = p.eventType
            var inFonts = false; var inFills = false; var inBorders = false; var inXfs = false
            var inFont = false; var inFill = false; var inBorder = false; var inXf = false
            var fb = false; var fi = false; var fu = false; var fs = false; var fsz = 11f; var fcol = ""; var ffam = ""
            var fillHex = ""; var fillPattern = "none"
            var borderSides = 0; var borderThick = false; var borderDoubleBottom = false
            var curBorderSide = ""; var curSideStyle = ""; var curSideColor = ""
            var bTop = ""; var bRight = ""; var bBottom = ""; var bLeft = ""
            var curNumFmt = 0; var curFontId = 0; var curFillId = 0; var curBorderId = 0
            var applyFont = true; var applyFill = true; var applyBorder = true; var applyNumFmt = true
            var curAlign = HorizontalAlign.LEFT; var curVAlign = VerticalAlign.MIDDLE
            var curWrap = false; var curShrink = false; var curIndent = 0; var curRot = 0f

            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> when (p.name.substringAfter(':')) {
                        "numFmt" -> {
                            val id = p.getAttributeValue(null, "numFmtId")?.toIntOrNull()
                            val code = p.getAttributeValue(null, "formatCode").orEmpty()
                            if (id != null) customNumFmts[id] = code
                        }
                        "fonts" -> inFonts = true
                        "fills" -> inFills = true
                        "borders" -> inBorders = true
                        "cellXfs" -> inXfs = true
                        "font" -> if (inFonts) { inFont = true; fb = false; fi = false; fu = false; fs = false; fsz = 11f; fcol = ""; ffam = "" }
                        "b" -> if (inFont) fb = parseOoxmlBool(p.getAttributeValue(null, "val"))
                        "i" -> if (inFont) fi = parseOoxmlBool(p.getAttributeValue(null, "val"))
                        "u" -> if (inFont) {
                            val v = p.getAttributeValue(null, "val")
                            fu = v == null || !v.equals("none", ignoreCase = true)
                        }
                        "strike" -> if (inFont) fs = parseOoxmlBool(p.getAttributeValue(null, "val"))
                        "sz" -> if (inFont) fsz = (p.getAttributeValue(null, "val")?.toFloatOrNull() ?: 11f).coerceIn(8f, 36f)
                        "name" -> if (inFont) ffam = p.getAttributeValue(null, "val").orEmpty()
                        "color" -> {
                            if (inFont) fcol = parseExcelColor(p, themePalette).orEmpty()
                            else if (inBorder && curBorderSide.isNotEmpty()) curSideColor = parseExcelColor(p, themePalette).orEmpty()
                        }
                        "fill" -> if (inFills) { inFill = true; fillHex = ""; fillPattern = "none" }
                        "patternFill" -> if (inFill) {
                            fillPattern = p.getAttributeValue(null, "patternType").orEmpty().lowercase()
                        }
                        "fgColor" -> if (inFill && fillPattern != "none" && fillPattern != "gray125" && fillPattern != "gray0625") {
                            fillHex = parseExcelColor(p, themePalette).orEmpty()
                        }
                        "bgColor" -> if (inFill && fillHex.isEmpty() && fillPattern != "none" && fillPattern != "gray125" && fillPattern != "gray0625") {
                            fillHex = parseExcelColor(p, themePalette).orEmpty()
                        }
                        "border" -> if (inBorders) {
                            inBorder = true; borderSides = 0; borderThick = false; borderDoubleBottom = false
                            curBorderSide = ""; curSideStyle = ""; curSideColor = ""
                            bTop = ""; bRight = ""; bBottom = ""; bLeft = ""
                        }
                        "left", "right", "top", "bottom" -> if (inBorder) {
                            curBorderSide = p.name.substringAfter(':')
                            curSideStyle = p.getAttributeValue(null, "style").orEmpty().lowercase()
                            curSideColor = ""
                        }
                        "xf" -> if (inXfs) {
                            inXf = true
                            curNumFmt = p.getAttributeValue(null, "numFmtId")?.toIntOrNull() ?: 0
                            curFontId = p.getAttributeValue(null, "fontId")?.toIntOrNull() ?: 0
                            curFillId = p.getAttributeValue(null, "fillId")?.toIntOrNull() ?: 0
                            curBorderId = p.getAttributeValue(null, "borderId")?.toIntOrNull() ?: 0
                            applyFont = p.getAttributeValue(null, "applyFont") != "0"
                            applyFill = p.getAttributeValue(null, "applyFill") != "0"
                            applyBorder = p.getAttributeValue(null, "applyBorder") != "0"
                            applyNumFmt = p.getAttributeValue(null, "applyNumberFormat") != "0"
                            curAlign = HorizontalAlign.LEFT; curVAlign = VerticalAlign.MIDDLE
                            curWrap = false; curShrink = false; curIndent = 0; curRot = 0f
                        }
                        "alignment" -> if (inXf) {
                            curAlign = when (p.getAttributeValue(null, "horizontal").orEmpty().lowercase()) {
                                "center", "centercontinuous" -> HorizontalAlign.CENTER
                                "right" -> HorizontalAlign.RIGHT
                                "justify" -> HorizontalAlign.JUSTIFY
                                else -> HorizontalAlign.LEFT
                            }
                            curVAlign = when (p.getAttributeValue(null, "vertical").orEmpty().lowercase()) {
                                "top" -> VerticalAlign.TOP
                                "bottom" -> VerticalAlign.BOTTOM
                                else -> VerticalAlign.MIDDLE
                            }
                            curWrap = parseOoxmlBool(p.getAttributeValue(null, "wrapText") ?: "0")
                            curShrink = parseOoxmlBool(p.getAttributeValue(null, "shrinkToFit") ?: "0")
                            curIndent = p.getAttributeValue(null, "indent")?.toIntOrNull()?.coerceIn(0, 12) ?: 0
                            curRot = (p.getAttributeValue(null, "textRotation")?.toFloatOrNull() ?: 0f).let {
                                if (it in 91f..180f) -(it - 90f) else it.coerceIn(-90f, 90f)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> when (p.name.substringAfter(':')) {
                        "fonts" -> inFonts = false
                        "fills" -> inFills = false
                        "borders" -> inBorders = false
                        "cellXfs" -> inXfs = false
                        "font" -> if (inFont) { parsedFonts.add(ParsedFont(fb, fi, fu, fs, fsz, fcol, ffam)); inFont = false }
                        "fill" -> if (inFill) {
                            val effectiveFill = if (fillPattern == "none" || fillPattern == "gray125" || fillPattern == "gray0625") "" else fillHex
                            parsedFills.add(effectiveFill)
                            inFill = false
                        }
                        "left", "right", "top", "bottom" -> if (inBorder && curBorderSide.isNotEmpty()) {
                            if (curSideStyle.isNotEmpty() && curSideStyle != "none") {
                                borderSides++
                                if (curSideStyle in listOf("medium", "thick")) borderThick = true
                                if (curBorderSide == "bottom" && curSideStyle == "double") borderDoubleBottom = true
                                val spec = "$curSideStyle ${curSideColor.ifEmpty { "#000000" }}"
                                when (curBorderSide) {
                                    "top" -> bTop = spec
                                    "right" -> bRight = spec
                                    "bottom" -> bBottom = spec
                                    "left" -> bLeft = spec
                                }
                            }
                            curBorderSide = ""
                        }
                        "border" -> if (inBorder) {
                            val leg = when {
                                borderDoubleBottom -> CellBorderStyle.BOTTOM_DOUBLE
                                borderThick && borderSides >= 4 -> CellBorderStyle.THICK_BOX
                                borderSides >= 4 -> CellBorderStyle.ALL
                                else -> CellBorderStyle.DEFAULT
                            }
                            parsedBorders.add(ParsedBorder(leg, bTop, bRight, bBottom, bLeft))
                            inBorder = false
                        }
                        "xf" -> if (inXf) {
                            val f = if (applyFont) parsedFonts.getOrNull(curFontId) else parsedFonts.firstOrNull()
                            val bg = if (applyFill) parsedFills.getOrNull(curFillId).orEmpty() else ""
                            val fmtCode = if (applyNumFmt) customNumFmts[curNumFmt].orEmpty() else ""
                            val effNumFmt = if (applyNumFmt) curNumFmt else 0
                            val builtInCode = when (effNumFmt) {
                                1 -> "0"
                                2 -> "0.00"
                                3 -> "#,##0"
                                4 -> "#,##0.00"
                                9 -> "0%"
                                10 -> "0.00%"
                                11 -> "0.00E+00"
                                14 -> "dd-mm-yyyy"
                                15 -> "dd-mmm-yy"
                                16 -> "dd-mmm"
                                17 -> "mmm-yy"
                                18 -> "h:mm AM/PM"
                                19 -> "h:mm:ss AM/PM"
                                20 -> "h:mm"
                                21 -> "h:mm:ss"
                                22 -> "dd-mm-yyyy h:mm"
                                49 -> "@"
                                else -> ""
                            }
                            val effCode = fmtCode.ifEmpty { builtInCode }
                            val nFmt = when {
                                "₹" in effCode || "INR" in effCode.uppercase() -> NumberFormatType.CURRENCY_INR
                                "$" in effCode || "USD" in effCode.uppercase() -> NumberFormatType.CURRENCY_USD
                                "%" in effCode -> NumberFormatType.PERCENT
                                effNumFmt in listOf(9, 10) -> NumberFormatType.PERCENT
                                effNumFmt in listOf(1, 2, 3, 4) -> NumberFormatType.NUMBER
                                effNumFmt == 11 -> NumberFormatType.SCIENTIFIC
                                effNumFmt in 14..22 -> NumberFormatType.DATE
                                effNumFmt == 164 -> NumberFormatType.CURRENCY_INR
                                effNumFmt == 165 -> NumberFormatType.CURRENCY_USD
                                else -> NumberFormatType.GENERAL
                            }
                            val decDigits = if ('.' in effCode.substringBefore(';')) {
                                effCode.substringBefore(';').substringAfter('.', "").takeWhile { it == '0' || it == '#' }.length.coerceIn(0, 6)
                            } else 2
                            val bdr = if (applyBorder) parsedBorders.getOrNull(curBorderId) else null
                            parsedStyles.add(
                                CellStyle(
                                    bold = f?.bold ?: false,
                                    italic = f?.italic ?: false,
                                    underline = f?.underline ?: false,
                                    strikethrough = f?.strike ?: false,
                                    fontSizeSp = (f?.sizeSp ?: 11f).coerceIn(8f, 36f),
                                    fontFamily = f?.family.orEmpty(),
                                    textColorHex = f?.colorHex.orEmpty(),
                                    bgColorHex = bg,
                                    align = curAlign,
                                    vAlign = curVAlign,
                                    textRotationDeg = curRot,
                                    wrapText = curWrap,
                                    shrinkToFit = curShrink,
                                    indent = curIndent,
                                    numberFormat = nFmt,
                                    customFormatCode = effCode,
                                    decimals = decDigits,
                                    borderStyle = bdr?.legacy ?: CellBorderStyle.DEFAULT,
                                    borderTop = bdr?.top.orEmpty(),
                                    borderRight = bdr?.right.orEmpty(),
                                    borderBottom = bdr?.bottom.orEmpty(),
                                    borderLeft = bdr?.left.orEmpty()
                                )
                            )
                            inXf = false
                        }
                    }
                }
                ev = p.next()
            }
        }

        // 5) Parse worksheets in TRUE tab order with exact names, merges, shared formulas, breaks & page setup
        val worksheets = mutableListOf<Worksheet>()
        orderedSheets.forEach { (sheetName, zipPath) ->
            val bytes = entries[zipPath] ?: return@forEach
            val cells = mutableMapOf<String, SheetCell>()
            val colWidths = mutableMapOf<Int, Float>()
            val rowHeights = mutableMapOf<Int, Float>()
            val hiddenRows = mutableSetOf<Int>()
            val hiddenCols = mutableSetOf<Int>()
            val merges = mutableListOf<CellMerge>()
            val manualRowBreaks = mutableSetOf<Int>()
            val manualColBreaks = mutableSetOf<Int>()
            val sharedMasters = mutableMapOf<Int, Triple<Int, Int, String>>()
            var frozenRows = 0; var frozenCols = 0; var showGridlines = true
            var maxR = 25; var maxC = 12
            var defaultColW: Float? = null; var defaultRowH: Float? = null
            var inRowBreaks = false; var inColBreaks = false
            var psLandscape = false; var psPaper = "A4"; var psFitOne = false
            var psTopPt = 36f; var psBottomPt = 36f; var psLeftPt = 32f; var psRightPt = 32f

            val p = newParser(bytes)
            var ev = p.eventType
            var curRef = ""; var curType = ""; var curStyleIdx = 0
            var curCellRow = 0; var curCellCol = 0
            var curFormula: String? = null; var curVal: String? = null
            var curRowIdx = -1

            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> when (p.name.substringAfter(':')) {
                        "sheetView" -> showGridlines = p.getAttributeValue(null, "showGridLines") != "0"
                        "sheetFormatPr" -> {
                            p.getAttributeValue(null, "defaultColWidth")?.toFloatOrNull()?.let { defaultColW = (it * 7.6f + 8f).coerceIn(52f, 340f) }
                            p.getAttributeValue(null, "defaultRowHeight")?.toFloatOrNull()?.let { defaultRowH = (it * 1.33f).coerceIn(22f, 160f) }
                        }
                        "pane" -> {
                            frozenRows = p.getAttributeValue(null, "ySplit")?.toDoubleOrNull()?.toInt() ?: 0
                            frozenCols = p.getAttributeValue(null, "xSplit")?.toDoubleOrNull()?.toInt() ?: 0
                        }
                        "col" -> {
                            val minC = (p.getAttributeValue(null, "min")?.toIntOrNull() ?: 1) - 1
                            val maxColR = (p.getAttributeValue(null, "max")?.toIntOrNull() ?: (minC + 1)) - 1
                            val w = p.getAttributeValue(null, "width")?.toFloatOrNull()
                            val isHid = p.getAttributeValue(null, "hidden") == "1"
                            if (maxColR - minC > 60 && w != null && defaultColW == null) {
                                defaultColW = (w * 7.6f + 8f).coerceIn(52f, 340f)
                            } else {
                                for (c in minC..maxColR.coerceAtMost(minC + 100)) {
                                    if (w != null) colWidths[c] = (w * 7.6f + 8f).coerceIn(52f, 360f)
                                    if (isHid) hiddenCols.add(c)
                                }
                            }
                        }
                        "row" -> {
                            curRowIdx = (p.getAttributeValue(null, "r")?.toIntOrNull() ?: (curRowIdx + 2)) - 1
                            val ht = p.getAttributeValue(null, "ht")?.toFloatOrNull()
                            if (ht != null) rowHeights[curRowIdx] = (ht * 1.33f).coerceIn(20f, 220f)
                            if (p.getAttributeValue(null, "hidden") == "1") hiddenRows.add(curRowIdx)
                            if (curRowIdx + 1 > maxR) maxR = curRowIdx + 1
                        }
                        "mergeCell" -> {
                            val parts = p.getAttributeValue(null, "ref").orEmpty().split(":")
                            if (parts.size == 2) {
                                val p1 = SpreadsheetUtils.parseCellKey(parts[0])
                                val p2 = SpreadsheetUtils.parseCellKey(parts[1])
                                if (p1 != null && p2 != null) {
                                    val rSpan = (p2.first - p1.first + 1).coerceAtLeast(1)
                                    val cSpan = (p2.second - p1.second + 1).coerceAtLeast(1)
                                    merges.add(CellMerge(p1.first, p1.second, rSpan, cSpan))
                                    if (p2.first + 1 > maxR) maxR = p2.first + 1
                                    if (p2.second + 1 > maxC) maxC = p2.second + 1
                                }
                            }
                        }
                        "rowBreaks" -> inRowBreaks = true
                        "colBreaks" -> inColBreaks = true
                        "brk" -> {
                            val brkId = p.getAttributeValue(null, "id")?.toIntOrNull()
                            if (brkId != null && brkId > 0) {
                                if (inRowBreaks) manualRowBreaks.add(brkId - 1)
                                else if (inColBreaks) manualColBreaks.add(brkId - 1)
                            }
                        }
                        "pageMargins" -> {
                            p.getAttributeValue(null, "top")?.toFloatOrNull()?.let { psTopPt = (it * 72f).coerceIn(10f, 108f) }
                            p.getAttributeValue(null, "bottom")?.toFloatOrNull()?.let { psBottomPt = (it * 72f).coerceIn(10f, 108f) }
                            p.getAttributeValue(null, "left")?.toFloatOrNull()?.let { psLeftPt = (it * 72f).coerceIn(10f, 108f) }
                            p.getAttributeValue(null, "right")?.toFloatOrNull()?.let { psRightPt = (it * 72f).coerceIn(10f, 108f) }
                        }
                        "pageSetup" -> {
                            psLandscape = p.getAttributeValue(null, "orientation").equals("landscape", ignoreCase = true)
                            psPaper = when (p.getAttributeValue(null, "paperSize")?.toIntOrNull()) {
                                1 -> "LETTER"
                                5 -> "LEGAL"
                                8 -> "A3"
                                11 -> "A5"
                                else -> "A4"
                            }
                            psFitOne = p.getAttributeValue(null, "fitToWidth") == "1" && p.getAttributeValue(null, "fitToHeight") == "1"
                        }
                        "c" -> {
                            curRef = p.getAttributeValue(null, "r").orEmpty()
                            curType = p.getAttributeValue(null, "t").orEmpty()
                            curStyleIdx = p.getAttributeValue(null, "s")?.toIntOrNull() ?: 0
                            curFormula = null; curVal = null
                            SpreadsheetUtils.parseCellKey(curRef)?.let { (r, c) ->
                                curCellRow = r; curCellCol = c
                                if (r + 1 > maxR) maxR = r + 1
                                if (c + 1 > maxC) maxC = c + 1
                            }
                        }
                        "f" -> {
                            val fType = p.getAttributeValue(null, "t")
                            val fSi = p.getAttributeValue(null, "si")?.toIntOrNull()
                            val fBody = p.nextText().trim()
                            curFormula = when {
                                fType.equals("shared", true) && fSi != null && fBody.isNotEmpty() -> {
                                    sharedMasters[fSi] = Triple(curCellRow, curCellCol, fBody)
                                    fBody
                                }
                                fType.equals("shared", true) && fSi != null && fBody.isEmpty() -> {
                                    val m = sharedMasters[fSi]
                                    if (m != null) {
                                        SpreadsheetUtils.shiftFormulaReferences("=${m.third}", curCellRow - m.first, curCellCol - m.second).removePrefix("=")
                                    } else null
                                }
                                fBody.isNotEmpty() -> fBody
                                else -> null
                            }
                        }
                        "v", "t" -> {
                            val txt = p.nextText()
                            curVal = if (curVal == null) txt else curVal + txt
                        }
                    }
                    XmlPullParser.END_TAG -> when (p.name.substringAfter(':')) {
                        "rowBreaks" -> inRowBreaks = false
                        "colBreaks" -> inColBreaks = false
                        "c" -> if (curRef.isNotEmpty()) {
                            val raw = when {
                                !curFormula.isNullOrBlank() -> "=$curFormula"
                                curType == "s" -> curVal?.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                curType == "b" -> if (curVal == "1") "TRUE" else "FALSE"
                                else -> curVal.orEmpty()
                            }
                            val st = parsedStyles.getOrNull(curStyleIdx) ?: CellStyle()
                            if (raw.isNotEmpty() || st != CellStyle()) {
                                cells[curRef] = SheetCell(rawValue = raw, style = st)
                            }
                            curRef = ""
                        }
                    }
                }
                ev = p.next()
            }

            // Consolidate outer right/bottom borders onto merged cell anchors
            merges.forEach { m ->
                val anchorKey = SpreadsheetUtils.toCellKey(m.startRow, m.startCol)
                val anchor = cells[anchorKey] ?: SheetCell()
                val topRight = cells[SpreadsheetUtils.toCellKey(m.startRow, m.startCol + m.colSpan - 1)]?.style
                val botLeft = cells[SpreadsheetUtils.toCellKey(m.startRow + m.rowSpan - 1, m.startCol)]?.style
                val rBdr = anchor.style.borderRight.ifEmpty { topRight?.borderRight.orEmpty() }
                val bBdr = anchor.style.borderBottom.ifEmpty { botLeft?.borderBottom.orEmpty() }
                if (rBdr != anchor.style.borderRight || bBdr != anchor.style.borderBottom) {
                    cells[anchorKey] = anchor.copy(style = anchor.style.copy(borderRight = rBdr, borderBottom = bBdr))
                }
            }

            if (defaultColW != null) {
                for (c in 0 until maxC.coerceAtMost(40)) if (c !in colWidths) colWidths[c] = defaultColW!!
            }
            if (defaultRowH != null) {
                for (r in 0 until maxR.coerceAtMost(120)) if (r !in rowHeights) rowHeights[r] = defaultRowH!!
            }

            worksheets.add(
                Worksheet(
                    name = sheetName,
                    rowCount = maxR.coerceIn(40, 500),
                    colCount = maxC.coerceIn(16, 60),
                    cells = cells,
                    colWidthsDp = colWidths,
                    rowHeightsDp = rowHeights,
                    frozenRows = frozenRows,
                    frozenCols = frozenCols,
                    showGridlines = showGridlines,
                    hiddenRows = hiddenRows,
                    hiddenCols = hiddenCols,
                    merges = merges,
                    pageSetup = SheetPageSetup(
                        isLandscape = psLandscape,
                        paperSize = psPaper,
                        marginTopPt = psTopPt,
                        marginBottomPt = psBottomPt,
                        marginLeftPt = psLeftPt,
                        marginRightPt = psRightPt,
                        fitToOnePage = psFitOne,
                        manualRowBreaks = manualRowBreaks,
                        manualColBreaks = manualColBreaks
                    )
                )
            )
        }
        return SheetWorkbook(sheets = if (worksheets.isEmpty()) listOf(Worksheet()) else worksheets)
    }

    private fun parseXlsxTheme(bytes: ByteArray?): List<String> {
        if (bytes == null) return emptyList()
        val colors = mutableMapOf<String, String>()
        val p = newParser(bytes)
        var ev = p.eventType
        var currentKey = ""
        val keys = setOf("dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6")
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    val loc = p.name.substringAfter(':')
                    when {
                        loc in keys -> currentKey = loc
                        currentKey.isNotEmpty() && loc == "srgbClr" -> {
                            normalizeHex6(p.getAttributeValue(null, "val"))?.let { colors[currentKey] = it }
                        }
                        currentKey.isNotEmpty() && loc == "sysClr" -> {
                            normalizeHex6(p.getAttributeValue(null, "lastClr") ?: p.getAttributeValue(null, "val"))?.let { colors[currentKey] = it }
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (p.name.substringAfter(':') == currentKey) currentKey = ""
            }
            ev = p.next()
        }
        // OOXML theme index mapping: 0=lt1, 1=dk1, 2=lt2, 3=dk2, 4..9=accent1..accent6
        return listOf(
            colors["lt1"] ?: "#FFFFFF",
            colors["dk1"] ?: "#000000",
            colors["lt2"] ?: "#E7E6E6",
            colors["dk2"] ?: "#44546A",
            colors["accent1"] ?: "#4472C4",
            colors["accent2"] ?: "#ED7D31",
            colors["accent3"] ?: "#A5A5A5",
            colors["accent4"] ?: "#FFC000",
            colors["accent5"] ?: "#5B9BD5",
            colors["accent6"] ?: "#70AD47"
        )
    }
}
