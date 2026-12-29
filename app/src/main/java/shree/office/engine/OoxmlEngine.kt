package shree.office.engine

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import shree.office.model.*
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

// Handles real OOXML (.docx, .xlsx, .pptx), CSV, and multi-page PDF export & import offline
object OoxmlEngine {

    // Escapes XML special characters safely before writing OOXML XML entries
    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    // Writes a UTF-8 XML entry into an open ZipOutputStream
    private fun writeZipEntry(zos: ZipOutputStream, path: String, content: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    // ========================================================================
    // 1. REAL .DOCX EXPORT & IMPORT
    // ========================================================================

    // Exports a Shree DocDocument into a valid Microsoft Word OOXML (.docx) ZIP archive
    fun exportDocx(doc: DocDocument, outFile: File) {
        FileOutputStream(outFile).use { exportDocx(doc, it) }
    }

    // Stream overload enabling direct SAF URI export for .docx files
    fun exportDocx(doc: DocDocument, output: java.io.OutputStream) {
        fun dpToTwips(dp: Float): Int = ((dp / 0.78f) * 20f).roundToInt().coerceAtLeast(0)
        fun mapExportFont(raw: String): String = when (raw) {
            "JetBrains" -> "Consolas"
            "Jakarta" -> "Plus Jakarta Sans"
            else -> raw.ifBlank { "Calibri" }
        }
        fun hexToWordHighlight(hex: String): String? = when (hex.uppercase()) {
            "#FEF08A" -> "yellow"
            "#BBF7D0" -> "green"
            "#A5F3FC" -> "cyan"
            "#FBCFE8", "#F5D0FE" -> "magenta"
            "#BFDBFE" -> "blue"
            "#FECACA" -> "red"
            "#E2E8F0" -> "lightGray"
            "#CBD5E1" -> "darkGray"
            "#0F172A" -> "black"
            else -> null
        }

        val bodyXml = StringBuilder()
        var numberedCounter = 0
        // Group comments by target block ID so exported DOCX keeps anchored Word comments intact
        val commentIdByObj = linkedMapOf<DocComment, Int>()
        doc.comments.forEachIndexed { idx, cmt -> commentIdByObj[cmt] = idx }
        val commentsByBlockId = doc.comments.groupBy { it.blockId }
        val anchoredCommentIds = mutableSetOf<Int>()

        for (blk in doc.blocks) {
            if (blk.type == DocBlockType.NUMBERED) numberedCounter++ else numberedCounter = 0
            when (blk.type) {
                DocBlockType.TABLE -> {
                    val useRich = blk.tableCells.isNotEmpty()
                    val numCols = if (useRich) (blk.tableCells.maxOfOrNull { row -> row.sumOf { it.colSpan.coerceAtLeast(1) } } ?: 1)
                    else (blk.tableRows.maxOfOrNull { it.size } ?: 1)
                    val tblBorderColor = blk.tableBorderColorHex.removePrefix("#").takeIf { it.length == 6 } ?: "CBD5E1"
                    val tblBorderVal = if (blk.tableHasBorders) "single" else "none"
                    val tblBorderSz = ((blk.tableBorderWidthDp * 8f).roundToInt()).coerceIn(2, 24)
                    bodyXml.append("<w:tbl><w:tblPr>")
                    if (blk.tableWidthPct > 0f && blk.tableWidthPct != 100f) {
                        val pct50 = (blk.tableWidthPct.coerceIn(10f, 100f) * 50f).roundToInt()
                        bodyXml.append("""<w:tblW w:w="$pct50" w:type="pct"/>""")
                    }
                    bodyXml.append("<w:tblBorders>")
                    listOf("top", "bottom", "left", "right", "insideH", "insideV").forEach { side ->
                        bodyXml.append("""<w:$side w:val="$tblBorderVal" w:sz="$tblBorderSz" w:color="$tblBorderColor"/>""")
                    }
                    bodyXml.append("</w:tblBorders></w:tblPr>")
                    if (blk.tableColWidthsPct.size == numCols && numCols > 0) {
                        bodyXml.append("<w:tblGrid>")
                        blk.tableColWidthsPct.forEach { pct ->
                            val tw = ((pct / 100f) * 9000f).roundToInt().coerceAtLeast(240)
                            bodyXml.append("""<w:gridCol w:w="$tw"/>""")
                        }
                        bodyXml.append("</w:tblGrid>")
                    }
                    if (useRich) {
                        blk.tableCells.forEachIndexed { rIdx, row ->
                            bodyXml.append("<w:tr>")
                            row.forEach { cell ->
                                bodyXml.append("<w:tc><w:tcPr>")
                                if (cell.colSpan > 1) bodyXml.append("""<w:gridSpan w:val="${cell.colSpan}"/>""")
                                if (cell.isMergedContinuation) bodyXml.append("""<w:vMerge/>""")
                                else if (cell.rowSpan > 1) bodyXml.append("""<w:vMerge w:val="restart"/>""")
                                val fill6 = cell.bgColorHex.removePrefix("#").takeIf { it.length == 6 }?.uppercase()
                                if (fill6 != null) bodyXml.append("""<w:shd w:val="clear" w:color="auto" w:fill="$fill6"/>""")
                                val vAlignStr = when (cell.vAlign) {
                                    VerticalAlign.MIDDLE -> "center"
                                    VerticalAlign.BOTTOM -> "bottom"
                                    VerticalAlign.TOP -> "top"
                                }
                                bodyXml.append("""<w:vAlign w:val="$vAlignStr"/>""")
                                bodyXml.append("</w:tcPr>")
                                val cJc = when (cell.align) {
                                    HorizontalAlign.CENTER -> "center"
                                    HorizontalAlign.RIGHT -> "right"
                                    HorizontalAlign.JUSTIFY -> "both"
                                    HorizontalAlign.LEFT -> "left"
                                }
                                val cBold = cell.bold || (rIdx == 0 && blk.tableHeaderStyled)
                                val cCol = cell.textColorHex.removePrefix("#").takeIf { it.length == 6 }?.uppercase()
                                val cSz = if (cell.fontSizeSp > 0f) (cell.fontSizeSp * 2f).roundToInt().coerceIn(12, 96) else 0
                                val cFont = cell.fontFamily.takeIf { it.isNotBlank() }?.let(::mapExportFont)
                                bodyXml.append("""<w:p><w:pPr><w:jc w:val="$cJc"/></w:pPr><w:r><w:rPr>""")
                                if (cFont != null) bodyXml.append("""<w:rFonts w:ascii="${xmlEscape(cFont)}" w:hAnsi="${xmlEscape(cFont)}"/>""")
                                if (cBold) bodyXml.append("<w:b/>")
                                if (cell.italic) bodyXml.append("<w:i/>")
                                if (cell.underline) bodyXml.append("""<w:u w:val="single"/>""")
                                if (cSz > 0) bodyXml.append("""<w:sz w:val="$cSz"/>""")
                                if (cCol != null) bodyXml.append("""<w:color w:val="$cCol"/>""")
                                bodyXml.append("</w:rPr><w:t xml:space=\"preserve\">${xmlEscape(cell.text)}</w:t></w:r></w:p></w:tc>")
                            }
                            bodyXml.append("</w:tr>")
                        }
                    } else {
                        blk.tableRows.forEachIndexed { rIdx, row ->
                            bodyXml.append("<w:tr>")
                            for (cellText in row) {
                                val boldTag = if (rIdx == 0 && blk.tableHeaderStyled) "<w:b/>" else ""
                                bodyXml.append("<w:tc><w:p><w:r><w:rPr>$boldTag</w:rPr><w:t xml:space=\"preserve\">${xmlEscape(cellText)}</w:t></w:r></w:p></w:tc>")
                            }
                            bodyXml.append("</w:tr>")
                        }
                    }
                    bodyXml.append("</w:tbl>")
                }
                DocBlockType.PAGE_BREAK -> {
                    bodyXml.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
                }
                DocBlockType.DIVIDER -> {
                    bodyXml.append("<w:p><w:pPr><w:pBdr><w:bottom w:val=\"single\" w:sz=\"6\" w:color=\"94A3B8\"/></w:pBdr></w:pPr></w:p>")
                }
                else -> {
                    val prefix = when (blk.type) {
                        DocBlockType.BULLET -> when (blk.style.indentLevel % 3) { 0 -> "• "; 1 -> "◦ "; else -> "▪ " }
                        DocBlockType.NUMBERED -> "$numberedCounter. "
                        DocBlockType.CHECKLIST -> if (blk.checked) "☑ " else "☐ "
                        DocBlockType.QUOTE -> "“"
                        else -> ""
                    }
                    val suffix = if (blk.type == DocBlockType.QUOTE) "”" else ""
                    val jc = when (blk.style.align) {
                        HorizontalAlign.CENTER -> "center"
                        HorizontalAlign.RIGHT -> "right"
                        HorizontalAlign.JUSTIFY -> "both"
                        HorizontalAlign.LEFT -> "left"
                    }
                    val colorClean = blk.style.textColorHex.removePrefix("#").takeIf { it.length == 6 }
                    val hlClean = blk.style.highlightColorHex.takeIf { it.removePrefix("#").length == 6 }
                    val leftTwips = (blk.style.indentLevel * 360) + dpToTwips(blk.style.leftIndentDp)
                    val rightTwips = dpToTwips(blk.style.rightIndentDp)
                    // Preserve signed first-line indent so negative values emit w:hanging instead of being dropped
                    val firstLineTwips = ((blk.style.firstLineIndentDp.toFloat() / 0.78f) * 20f).roundToInt()
                    val indXml = if (leftTwips > 0 || rightTwips > 0 || firstLineTwips != 0) {
                        buildString {
                            append("<w:ind")
                            if (leftTwips > 0) append(" w:left=\"$leftTwips\"")
                            if (rightTwips > 0) append(" w:right=\"$rightTwips\"")
                            if (firstLineTwips > 0) append(" w:firstLine=\"$firstLineTwips\"")
                            else if (firstLineTwips < 0) append(" w:hanging=\"${-firstLineTwips}\"")
                            append("/>")
                        }
                    } else ""
                    // Emit custom paragraph tab stops so DOCX retains ruler alignment
                    val tabsXml = if (blk.style.tabStopsDp.isNotEmpty()) {
                        "<w:tabs>" + blk.style.tabStopsDp.joinToString("") { tabDp ->
                            """<w:tab w:val="left" w:pos="${dpToTwips(tabDp)}"/>"""
                        } + "</w:tabs>"
                    } else ""
                    val beforeTwips = dpToTwips(blk.style.spaceBeforeDp)
                    val afterTwips = dpToTwips(blk.style.spaceAfterDp.toFloat())
                    val lineTwips = (blk.style.lineSpacing.coerceIn(1f, 3f) * 240f).roundToInt()
                    val spacingXml = "<w:spacing w:before=\"$beforeTwips\" w:after=\"$afterTwips\" w:line=\"$lineTwips\" w:lineRule=\"auto\"/>"
                    val shdXml = blk.style.paragraphShadingHex.removePrefix("#").takeIf { it.length == 6 }?.let {
                        "<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"$it\"/>"
                    }.orEmpty()
                    val pBdrXml = if (blk.style.paragraphBorder) {
                        "<w:pBdr><w:top w:val=\"single\" w:sz=\"4\" w:color=\"94A3B8\"/><w:bottom w:val=\"single\" w:sz=\"4\" w:color=\"94A3B8\"/><w:left w:val=\"single\" w:sz=\"4\" w:color=\"94A3B8\"/><w:right w:val=\"single\" w:sz=\"4\" w:color=\"94A3B8\"/></w:pBdr>"
                    } else ""

                    val blockComments = commentsByBlockId[blk.id].orEmpty()
                    bodyXml.append("<w:p><w:pPr><w:jc w:val=\"$jc\"/>$tabsXml$spacingXml$indXml$shdXml$pBdrXml</w:pPr>")
                    blockComments.forEach { cmt ->
                        val cid = commentIdByObj[cmt] ?: return@forEach
                        bodyXml.append("""<w:commentRangeStart w:id="$cid"/>""")
                    }
                    val baseBold = blk.style.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)
                    val baseItalic = blk.style.italic || blk.type == DocBlockType.QUOTE
                    val baseUnder = blk.style.underline
                    val baseStrike = blk.style.strikethrough
                    val baseFont = mapExportFont(blk.style.fontFamily)

                    fun appendRun(
                        textSeg: String,
                        b: Boolean,
                        it: Boolean,
                        u: Boolean,
                        s: Boolean,
                        col: String?,
                        hl: String?,
                        fontSp: Float,
                        fontFam: String,
                        sup: Boolean,
                        sub: Boolean
                    ) {
                        if (textSeg.isEmpty()) return
                        val runHalfPts = (fontSp * 2f).roundToInt().coerceIn(16, 144)
                        val escFont = xmlEscape(fontFam)
                        bodyXml.append("<w:r><w:rPr>")
                        bodyXml.append("<w:rFonts w:ascii=\"$escFont\" w:hAnsi=\"$escFont\"/>")
                        if (b) bodyXml.append("<w:b/>")
                        if (it) bodyXml.append("<w:i/>")
                        if (u) bodyXml.append("<w:u w:val=\"single\"/>")
                        if (s) bodyXml.append("<w:strike/>")
                        if (blk.style.allCaps) bodyXml.append("<w:caps/>")
                        if (sup) bodyXml.append("<w:vertAlign w:val=\"superscript\"/>")
                        else if (sub) bodyXml.append("<w:vertAlign w:val=\"subscript\"/>")
                        bodyXml.append("<w:sz w:val=\"$runHalfPts\"/>")
                        if (col != null) bodyXml.append("<w:color w:val=\"$col\"/>")
                        if (!hl.isNullOrBlank()) {
                            val namedHl = hexToWordHighlight(hl)
                            if (namedHl != null) {
                                bodyXml.append("<w:highlight w:val=\"$namedHl\"/>")
                            } else {
                                val hl6 = hl.removePrefix("#").takeIf { it.length == 6 }
                                if (hl6 != null) bodyXml.append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"$hl6\"/>")
                            }
                        }
                        bodyXml.append("</w:rPr><w:t xml:space=\"preserve\">${xmlEscape(textSeg)}</w:t></w:r>")
                    }

                    if (blk.inlineSpans.isEmpty()) {
                        appendRun(
                            prefix + blk.text + suffix,
                            baseBold, baseItalic, baseUnder, baseStrike,
                            colorClean, hlClean, blk.style.fontSizeSp, baseFont,
                            blk.style.superscript, blk.style.subscript
                        )
                    } else {
                        if (prefix.isNotEmpty()) {
                            appendRun(
                                prefix,
                                baseBold, baseItalic, baseUnder, baseStrike,
                                colorClean, hlClean, blk.style.fontSizeSp, baseFont,
                                blk.style.superscript, blk.style.subscript
                            )
                        }
                        val cuts = sortedSetOf(0, blk.text.length)
                        blk.inlineSpans.forEach { sp ->
                            cuts.add(sp.start.coerceIn(0, blk.text.length))
                            cuts.add(sp.end.coerceIn(0, blk.text.length))
                        }
                        val pts = cuts.toList()
                        for (i in 0 until pts.lastIndex) {
                            val a = pts[i]; val b = pts[i + 1]
                            if (a >= b) continue
                            val active = blk.inlineSpans.filter { it.start <= a && it.end >= b }
                            val rb = active.lastOrNull { it.bold != null }?.bold ?: baseBold
                            val ri = active.lastOrNull { it.italic != null }?.italic ?: baseItalic
                            val ru = active.lastOrNull { it.underline != null }?.underline ?: baseUnder
                            val rs = active.lastOrNull { it.strikethrough != null }?.strikethrough ?: baseStrike
                            val rc = active.lastOrNull { !it.textColorHex.isNullOrBlank() }?.textColorHex?.removePrefix("#")?.takeIf { it.length == 6 } ?: colorClean
                            val rhl = active.lastOrNull { !it.highlightColorHex.isNullOrBlank() }?.highlightColorHex?.takeIf { it.removePrefix("#").length == 6 } ?: hlClean
                            val rsz = active.lastOrNull { it.fontSizeSp != null }?.fontSizeSp ?: blk.style.fontSizeSp
                            val rff = active.lastOrNull { !it.fontFamily.isNullOrBlank() }?.fontFamily?.let(::mapExportFont) ?: baseFont
                            val rsup = active.lastOrNull { it.superscript != null }?.superscript ?: blk.style.superscript
                            val rsub = active.lastOrNull { it.subscript != null }?.subscript ?: blk.style.subscript
                            appendRun(blk.text.substring(a, b), rb, ri, ru, rs, rc, rhl, rsz, rff, rsup, rsub)
                        }
                        if (suffix.isNotEmpty()) {
                            appendRun(
                                suffix,
                                baseBold, baseItalic, baseUnder, baseStrike,
                                colorClean, hlClean, blk.style.fontSizeSp, baseFont,
                                blk.style.superscript, blk.style.subscript
                            )
                        }
                    }
                    blockComments.forEach { cmt ->
                        val cid = commentIdByObj[cmt] ?: return@forEach
                        bodyXml.append("""<w:commentRangeEnd w:id="$cid"/><w:r><w:commentReference w:id="$cid"/></w:r>""")
                        anchoredCommentIds.add(cid)
                    }
                    bodyXml.append("</w:p>")
                }
            }
        }

        // Attach any unanchored comments to a trailing paragraph so no review comment is lost
        val orphanComments = commentIdByObj.entries.filter { it.value !in anchoredCommentIds }
        if (orphanComments.isNotEmpty()) {
            bodyXml.append("<w:p>")
            orphanComments.forEach { (_, cid) ->
                bodyXml.append("""<w:commentRangeStart w:id="$cid"/><w:commentRangeEnd w:id="$cid"/><w:r><w:commentReference w:id="$cid"/></w:r>""")
            }
            bodyXml.append("</w:p>")
        }

        val hasWatermark = doc.pageSetup.watermarkText.isNotBlank()
        val hasHeader = doc.pageSetup.headerText.isNotBlank() || hasWatermark
        val hasFooter = doc.pageSetup.footerText.isNotBlank() || doc.pageSetup.showPageNumbers
        val hasFirstHeader = doc.pageSetup.differentFirstPage && (doc.pageSetup.firstPageHeaderText.isNotBlank() || hasWatermark)
        val hasFirstFooter = doc.pageSetup.differentFirstPage && doc.pageSetup.firstPageFooterText.isNotBlank()
        val hasComments = doc.comments.isNotEmpty()
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  ${if (hasHeader) """<Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>""" else ""}
  ${if (hasFirstHeader) """<Override PartName="/word/header2.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>""" else ""}
  ${if (hasFooter) """<Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>""" else ""}
  ${if (hasFirstFooter) """<Override PartName="/word/footer2.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>""" else ""}
  ${if (hasComments) """<Override PartName="/word/comments.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.comments+xml"/>""" else ""}
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            if (hasHeader) append("""<Relationship Id="rIdHdr1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>""")
            if (hasFirstHeader) append("""<Relationship Id="rIdHdr2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header2.xml"/>""")
            if (hasFooter) append("""<Relationship Id="rIdFtr1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>""")
            if (hasFirstFooter) append("""<Relationship Id="rIdFtr2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer2.xml"/>""")
            if (hasComments) append("""<Relationship Id="rIdCmt1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/comments" Target="comments.xml"/>""")
            append("</Relationships>")
        }

        val footerBodyXml = buildString {
            if (doc.pageSetup.footerText.isNotBlank()) {
                append("""<w:r><w:t xml:space="preserve">${xmlEscape(doc.pageSetup.footerText)}</w:t></w:r>""")
                if (doc.pageSetup.showPageNumbers) {
                    append("""<w:r><w:t xml:space="preserve">  •  Page </w:t></w:r>""")
                }
            } else if (doc.pageSetup.showPageNumbers) {
                append("""<w:r><w:t xml:space="preserve">Page </w:t></w:r>""")
            }
            if (doc.pageSetup.showPageNumbers) {
                // Emit native Word PAGE field so page numbers update dynamically when opened in Word/Docs
                append("""<w:fldSimple w:instr="PAGE"/>""")
            }
        }

        val commentsXml = if (hasComments) {
            buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:comments xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""")
                commentIdByObj.forEach { (cmt, cid) ->
                    val isoDate = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                    }.format(java.util.Date(cmt.timestamp))
                    append("""<w:comment w:id="$cid" w:author="${xmlEscape(cmt.author)}" w:date="$isoDate"><w:p><w:r><w:t xml:space="preserve">${xmlEscape(cmt.message)}</w:t></w:r></w:p></w:comment>""")
                }
                append("</w:comments>")
            }
        } else ""

        val (presetW, presetH) = when (doc.pageSetup.paperSize.uppercase()) {
            "LETTER" -> 612f to 792f
            "LEGAL" -> 612f to 1008f
            "A5" -> 420f to 595f
            else -> 595f to 842f
        }
        val rawW = doc.pageSetup.customPageWidthPt ?: presetW
        val rawH = doc.pageSetup.customPageHeightPt ?: presetH
        val pgWTwips = ((if (doc.pageSetup.isLandscape) maxOf(rawW, rawH) else minOf(rawW, rawH)) * 20f).roundToInt()
        val pgHTwips = ((if (doc.pageSetup.isLandscape) minOf(rawW, rawH) else maxOf(rawW, rawH)) * 20f).roundToInt()
        val orientAttr = if (doc.pageSetup.isLandscape) " w:orient=\"landscape\"" else ""
        val defMarginDp = doc.pageSetup.margin.dpValue.toFloat()
        val mTop = dpToTwips(doc.pageSetup.customMarginTopDp ?: defMarginDp)
        val mBottom = dpToTwips(doc.pageSetup.customMarginBottomDp ?: defMarginDp)
        val mLeft = dpToTwips(doc.pageSetup.customMarginLeftDp ?: defMarginDp)
        val mRight = dpToTwips(doc.pageSetup.customMarginRightDp ?: defMarginDp)
        val colsXml = if (doc.pageSetup.columnCount > 1) "<w:cols w:num=\"${doc.pageSetup.columnCount.coerceIn(1, 3)}\" w:space=\"720\"/>" else ""

        // Emit Word-compatible diagonal VML watermark inside header XML when watermarkText is set
        val watermarkVml = if (hasWatermark) {
            val wm = xmlEscape(doc.pageSetup.watermarkText)
            """<w:r><w:pict><v:shapetype id="_x0000_t136" coordsize="21600,21600" path="m@7,l@8,m@5,21600l@6,21600e"><v:path textpathok="t" o:connecttype="custom" o:connectlocs="@9,0;@10,10800;@11,21600;@12,10800"/></v:shapetype><v:shape id="PowerPlusWaterMarkObject1" o:spid="_x0000_s2049" type="#_x0000_t136" style="position:absolute;margin-left:0;margin-top:0;width:468pt;height:117pt;rotation:315;z-index:-251658240;mso-position-horizontal:center;mso-position-horizontal-relative:margin;mso-position-vertical:center;mso-position-vertical-relative:margin" fillcolor="silver" stroked="f"><v:fill opacity=".35"/><v:textpath style="font-family:&quot;Calibri&quot;;font-size:1pt" string="$wm"/></v:shape></w:pict></w:r>"""
        } else ""
        val borderColor = doc.pageSetup.pageBorderColorHex.trim().removePrefix("#").takeIf { it.length == 6 } ?: "1F2937"
        val borderSz = (doc.pageSetup.pageBorderWidthDp * 8f).roundToInt().coerceIn(4, 48)
        val pgBordersXml = if (doc.pageSetup.showPageBorder) {
            """<w:pgBorders w:offsetFrom="page"><w:top w:val="single" w:sz="$borderSz" w:space="24" w:color="$borderColor"/><w:left w:val="single" w:sz="$borderSz" w:space="24" w:color="$borderColor"/><w:bottom w:val="single" w:sz="$borderSz" w:space="24" w:color="$borderColor"/><w:right w:val="single" w:sz="$borderSz" w:space="24" w:color="$borderColor"/></w:pgBorders>"""
        } else ""
        val titlePgXml = if (doc.pageSetup.differentFirstPage) "<w:titlePg/>" else ""

        val sectRefs = buildString {
            if (hasHeader) append("""<w:headerReference w:type="default" r:id="rIdHdr1"/>""")
            if (hasFirstHeader) append("""<w:headerReference w:type="first" r:id="rIdHdr2"/>""")
            if (hasFooter) append("""<w:footerReference w:type="default" r:id="rIdFtr1"/>""")
            if (hasFirstFooter) append("""<w:footerReference w:type="first" r:id="rIdFtr2"/>""")
            append("""<w:pgSz w:w="$pgWTwips" w:h="$pgHTwips"$orientAttr/>""")
            append("""<w:pgMar w:top="$mTop" w:right="$mRight" w:bottom="$mBottom" w:left="$mLeft" w:header="720" w:footer="720" w:gutter="0"/>""")
            append(pgBordersXml)
            append(colsXml)
            append(titlePgXml)
        }

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <w:body>$bodyXml<w:sectPr>$sectRefs</w:sectPr></w:body>
</w:document>"""

        fun buildHeaderXml(text: String): String =
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:hdr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:v="urn:schemas-microsoft-com:vml" xmlns:o="urn:schemas-microsoft-com:office:office"><w:p>$watermarkVml<w:r><w:t xml:space="preserve">${xmlEscape(text)}</w:t></w:r></w:p></w:hdr>"""

        ZipOutputStream(output).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", contentTypes)
            writeZipEntry(zos, "_rels/.rels", rels)
            writeZipEntry(zos, "word/document.xml", documentXml)
            if (hasHeader || hasFirstHeader || hasFooter || hasFirstFooter || hasComments) writeZipEntry(zos, "word/_rels/document.xml.rels", docRels)
            if (hasHeader) writeZipEntry(zos, "word/header1.xml", buildHeaderXml(doc.pageSetup.headerText))
            if (hasFirstHeader) writeZipEntry(zos, "word/header2.xml", buildHeaderXml(doc.pageSetup.firstPageHeaderText))
            if (hasFooter) writeZipEntry(zos, "word/footer1.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:p>$footerBodyXml</w:p></w:ftr>""")
            if (hasFirstFooter) writeZipEntry(zos, "word/footer2.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:p><w:r><w:t xml:space="preserve">${xmlEscape(doc.pageSetup.firstPageFooterText)}</w:t></w:r></w:p></w:ftr>""")
            if (hasComments) writeZipEntry(zos, "word/comments.xml", commentsXml)
        }
    }

    // Exports a DocDocument as a standalone, print-styled HTML5 file preserving inline spans, alignment, lists & tables
    fun exportDocHtml(
        doc: DocDocument,
        title: String,
        output: java.io.OutputStream,
        includeHeaderFooter: Boolean = true,
        includeComments: Boolean = false
    ) {
        fun htmlEsc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("\n", "<br/>")

        fun renderInlineHtml(blk: DocBlock): String {
            val txt = blk.text
            if (txt.isEmpty()) return "&nbsp;"
            if (blk.inlineSpans.isEmpty()) return htmlEsc(txt)
            val cuts = sortedSetOf(0, txt.length)
            blk.inlineSpans.forEach { sp ->
                cuts.add(sp.start.coerceIn(0, txt.length))
                cuts.add(sp.end.coerceIn(0, txt.length))
            }
            val pts = cuts.toList()
            return buildString {
                for (i in 0 until pts.lastIndex) {
                    val a = pts[i]
                    val b = pts[i + 1]
                    if (a >= b) continue
                    val active = blk.inlineSpans.filter { it.start <= a && it.end >= b }
                    var chunk = htmlEsc(txt.substring(a, b))
                    if (active.isEmpty()) {
                        append(chunk)
                        continue
                    }
                    val css = buildString {
                        active.lastOrNull { !it.textColorHex.isNullOrBlank() }?.textColorHex?.let { append("color:$it;") }
                        active.lastOrNull { !it.highlightColorHex.isNullOrBlank() }?.highlightColorHex?.let { append("background-color:$it;") }
                        active.lastOrNull { it.fontSizeSp != null }?.fontSizeSp?.let { append("font-size:${it}pt;") }
                        active.lastOrNull { !it.fontFamily.isNullOrBlank() }?.fontFamily?.let { append("font-family:'$it',sans-serif;") }
                    }
                    if (active.lastOrNull { it.bold != null }?.bold == true) chunk = "<strong>$chunk</strong>"
                    if (active.lastOrNull { it.italic != null }?.italic == true) chunk = "<em>$chunk</em>"
                    if (active.lastOrNull { it.underline != null }?.underline == true) chunk = "<u>$chunk</u>"
                    if (active.lastOrNull { it.strikethrough != null }?.strikethrough == true) chunk = "<s>$chunk</s>"
                    if (active.lastOrNull { it.superscript != null }?.superscript == true) chunk = "<sup>$chunk</sup>"
                    else if (active.lastOrNull { it.subscript != null }?.subscript == true) chunk = "<sub>$chunk</sub>"
                    if (css.isNotEmpty()) append("<span style=\"$css\">$chunk</span>") else append(chunk)
                }
            }
        }

        val setup = doc.pageSetup
        val (pageBg, pageInk, borderCol) = when (setup.paperTheme) {
            PaperTheme.SEPIA -> Triple("#FBF3E4", "#3E2723", "#D6C5A9")
            PaperTheme.SLATE -> Triple("#1E293B", "#F1F5F9", "#334155")
            PaperTheme.DARK -> Triple("#0F172A", "#E2E8F0", "#1E293B")
            PaperTheme.CRISP -> Triple("#FFFFFF", "#111827", "#E2E8F0")
        }
        val bodyHtml = buildString {
            var numIdx = 0
            for (blk in doc.blocks) {
                if (blk.type == DocBlockType.NUMBERED) numIdx++ else numIdx = 0
                val st = blk.style
                val alignCss = when (st.align) {
                    HorizontalAlign.CENTER -> "center"
                    HorizontalAlign.RIGHT -> "right"
                    HorizontalAlign.JUSTIFY -> "justify"
                    HorizontalAlign.LEFT -> "left"
                }
                val styleCss = buildString {
                    append("text-align:$alignCss;")
                    append("line-height:${st.lineSpacing.coerceIn(1f, 2.5f)};")
                    append("margin-top:${st.spaceBeforeDp}px;margin-bottom:${st.spaceAfterDp}px;")
                    val leftPx = (st.leftIndentDp + st.indentLevel * 18f)
                    if (leftPx > 0f) append("padding-left:${leftPx.roundToInt()}px;")
                    if (st.rightIndentDp > 0f) append("padding-right:${st.rightIndentDp.roundToInt()}px;")
                    if (st.firstLineIndentDp != 0) append("text-indent:${st.firstLineIndentDp}px;")
                    if (st.fontFamily.isNotBlank()) append("font-family:'${st.fontFamily}',sans-serif;")
                    append("font-size:${st.fontSizeSp}pt;")
                    if (st.bold) append("font-weight:700;")
                    if (st.italic) append("font-style:italic;")
                    if (st.underline || st.strikethrough) {
                        val dec = listOfNotNull(
                            if (st.underline) "underline" else null,
                            if (st.strikethrough) "line-through" else null
                        ).joinToString(" ")
                        append("text-decoration:$dec;")
                    }
                    if (st.textColorHex.isNotBlank()) append("color:${st.textColorHex};")
                    if (st.highlightColorHex.isNotBlank()) append("background-color:${st.highlightColorHex};")
                    else if (st.paragraphShadingHex.isNotBlank()) append("background-color:${st.paragraphShadingHex};padding:8px 12px;border-radius:6px;")
                    if (st.paragraphBorder) append("border:1px solid $borderCol;padding:8px 12px;border-radius:6px;")
                }
                val inner = renderInlineHtml(blk)
                val linked = if (!blk.hyperlinkUrl.isNullOrBlank()) {
                    "$inner <a href=\"${htmlEsc(blk.hyperlinkUrl)}\" style=\"font-size:0.88em;color:#2563EB;\">(${htmlEsc(blk.hyperlinkUrl)})</a>"
                } else inner
                when (blk.type) {
                    DocBlockType.TITLE -> append("<h1 style=\"$styleCss font-size:24pt;margin-bottom:12px;\">$linked</h1>\n")
                    DocBlockType.SUBTITLE -> append("<p style=\"$styleCss font-size:14pt;opacity:0.75;font-style:italic;\">$linked</p>\n")
                    DocBlockType.HEADING_1 -> append("<h1 style=\"$styleCss font-size:18pt;\">$linked</h1>\n")
                    DocBlockType.HEADING_2 -> append("<h2 style=\"$styleCss font-size:15pt;\">$linked</h2>\n")
                    DocBlockType.HEADING_3 -> append("<h3 style=\"$styleCss font-size:13pt;\">$linked</h3>\n")
                    DocBlockType.BULLET -> append("<p style=\"$styleCss\">&bull; $linked</p>\n")
                    DocBlockType.NUMBERED -> append("<p style=\"$styleCss\">$numIdx. $linked</p>\n")
                    DocBlockType.CHECKLIST -> append("<p style=\"$styleCss\">${if (blk.checked) "&#9745;" else "&#9744;"} $linked</p>\n")
                    DocBlockType.QUOTE -> append("<blockquote style=\"$styleCss border-left:3px solid #2563EB;padding-left:12px;opacity:0.88;\">$linked</blockquote>\n")
                    DocBlockType.CALLOUT, DocBlockType.TEXT_BOX -> append("<div style=\"$styleCss background:#EFF6FF;border-left:3px solid #2563EB;padding:10px 14px;border-radius:6px;\">$linked</div>\n")
                    DocBlockType.CODE_BLOCK -> append("<pre style=\"$styleCss font-family:monospace;background:rgba(100,116,139,0.12);padding:10px 14px;border-radius:6px;overflow-x:auto;\">$inner</pre>\n")
                    DocBlockType.DIVIDER -> append("<hr style=\"border:none;border-top:1px solid $borderCol;margin:14px 0;\"/>\n")
                    DocBlockType.PAGE_BREAK -> append("<div style=\"page-break-after:always;border-top:1px dashed $borderCol;margin:18px 0;\"></div>\n")
                    DocBlockType.TABLE -> {
                        append("<table style=\"width:100%;border-collapse:collapse;margin:10px 0;\">\n")
                        blk.tableRows.forEachIndexed { rIdx, row ->
                            val tag = if (rIdx == 0 && blk.tableHeaderStyled) "th" else "td"
                            val bg = if (rIdx == 0 && blk.tableHeaderStyled) "background:rgba(37,99,235,0.10);font-weight:700;" else ""
                            append("<tr>")
                            row.forEach { cell ->
                                append("<$tag style=\"border:1px solid $borderCol;padding:6px 10px;text-align:left;$bg\">${htmlEsc(cell)}</$tag>")
                            }
                            append("</tr>\n")
                        }
                        append("</table>\n")
                    }
                    else -> append("<p style=\"$styleCss\">$linked</p>\n")
                }
            }
            if (includeComments && doc.comments.isNotEmpty()) {
                append("<hr style=\"border:none;border-top:1px solid $borderCol;margin:20px 0 12px;\"/>")
                append("<h3 style=\"font-size:13pt;margin-bottom:8px;\">Comments</h3><ul style=\"padding-left:18px;\">")
                doc.comments.forEach { c ->
                    append("<li><strong>${htmlEsc(c.author)}</strong>: ${htmlEsc(c.message)}</li>")
                }
                append("</ul>")
            }
        }
        val hdrHtml = if (includeHeaderFooter && setup.headerText.isNotBlank()) {
            "<header style=\"font-size:10pt;opacity:0.65;border-bottom:1px solid $borderCol;padding-bottom:8px;margin-bottom:18px;\">${htmlEsc(setup.headerText)}</header>"
        } else ""
        val ftrHtml = if (includeHeaderFooter && (setup.footerText.isNotBlank() || setup.showPageNumbers)) {
            val ftrText = buildString {
                if (setup.footerText.isNotBlank()) append(htmlEsc(setup.footerText))
                if (setup.showPageNumbers) {
                    if (isNotEmpty()) append(" &bull; ")
                    append("Page 1")
                }
            }
            "<footer style=\"font-size:10pt;opacity:0.65;border-top:1px solid $borderCol;padding-top:8px;margin-top:24px;\">$ftrText</footer>"
        } else ""
        val wmHtml = if (setup.watermarkText.isNotBlank()) {
            "<div style=\"text-align:center;font-size:11pt;letter-spacing:3px;opacity:0.25;text-transform:uppercase;margin-bottom:12px;\">${htmlEsc(setup.watermarkText)}</div>"
        } else ""
        val html = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1.0"/>
<title>${htmlEsc(title)}</title>
<style>
  body { margin:0; padding:24px; background:#E2E8F0; font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif; }
  .sheet { max-width:794px; margin:0 auto; background:$pageBg; color:$pageInk; padding:42px 48px; box-shadow:0 8px 28px rgba(15,23,42,0.12); border-radius:4px; }
  @media print { body { background:#fff; padding:0; } .sheet { box-shadow:none; max-width:none; padding:24px; } }
</style>
</head>
<body>
  <article class="sheet">
    $wmHtml$hdrHtml$bodyHtml$ftrHtml
  </article>
</body>
</html>"""
        output.write(html.toByteArray(Charsets.UTF_8))
    }

    // Exports a DocDocument as clean GitHub-Flavored Markdown (.md)
    fun exportDocMarkdown(
        doc: DocDocument,
        output: java.io.OutputStream,
        includeComments: Boolean = false
    ) {
        fun renderInlineMd(blk: DocBlock): String {
            val txt = blk.text
            if (blk.inlineSpans.isEmpty()) return txt
            val cuts = sortedSetOf(0, txt.length)
            blk.inlineSpans.forEach { sp ->
                cuts.add(sp.start.coerceIn(0, txt.length))
                cuts.add(sp.end.coerceIn(0, txt.length))
            }
            val pts = cuts.toList()
            return buildString {
                for (i in 0 until pts.lastIndex) {
                    val a = pts[i]
                    val b = pts[i + 1]
                    if (a >= b) continue
                    var seg = txt.substring(a, b)
                    val active = blk.inlineSpans.filter { it.start <= a && it.end >= b }
                    val isB = active.lastOrNull { it.bold != null }?.bold == true
                    val isI = active.lastOrNull { it.italic != null }?.italic == true
                    val isS = active.lastOrNull { it.strikethrough != null }?.strikethrough == true
                    if (isB && isI) seg = "***$seg***"
                    else if (isB) seg = "**$seg**"
                    else if (isI) seg = "*$seg*"
                    if (isS) seg = "~~$seg~~"
                    append(seg)
                }
            }
        }

        val sb = StringBuilder()
        var numIdx = 0
        for (blk in doc.blocks) {
            if (blk.type == DocBlockType.NUMBERED) numIdx++ else numIdx = 0
            val content = renderInlineMd(blk)
            val withLink = if (!blk.hyperlinkUrl.isNullOrBlank()) "[$content](${blk.hyperlinkUrl})" else content
            when (blk.type) {
                DocBlockType.TITLE, DocBlockType.HEADING_1 -> sb.append("# $withLink\n\n")
                DocBlockType.HEADING_2 -> sb.append("## $withLink\n\n")
                DocBlockType.HEADING_3, DocBlockType.SUBTITLE -> sb.append("### $withLink\n\n")
                DocBlockType.BULLET -> {
                    val pad = "  ".repeat(blk.style.indentLevel.coerceIn(0, 4))
                    sb.append("$pad- $withLink\n")
                }
                DocBlockType.NUMBERED -> sb.append("$numIdx. $withLink\n")
                DocBlockType.CHECKLIST -> sb.append("- [${if (blk.checked) "x" else " "}] $withLink\n")
                DocBlockType.QUOTE, DocBlockType.CALLOUT -> {
                    withLink.lines().forEach { line -> sb.append("> $line\n") }
                    sb.append("\n")
                }
                DocBlockType.CODE_BLOCK -> sb.append("```\n${blk.text}\n```\n\n")
                DocBlockType.DIVIDER, DocBlockType.PAGE_BREAK -> sb.append("\n---\n\n")
                DocBlockType.TABLE -> {
                    blk.tableRows.forEachIndexed { rIdx, row ->
                        sb.append("| ").append(row.joinToString(" | ")).append(" |\n")
                        if (rIdx == 0) {
                            sb.append("| ").append(row.joinToString(" | ") { "---" }).append(" |\n")
                        }
                    }
                    sb.append("\n")
                }
                else -> {
                    if (withLink.isNotEmpty()) sb.append("$withLink\n\n")
                }
            }
        }
        if (includeComments && doc.comments.isNotEmpty()) {
            sb.append("\n---\n\n## Comments\n\n")
            doc.comments.forEach { c ->
                sb.append("- **${c.author}**: ${c.message}\n")
            }
        }
        output.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    // Exports a DocDocument as clean UTF-8 Plain Text (.txt)
    fun exportDocPlainText(
        doc: DocDocument,
        output: java.io.OutputStream,
        includeComments: Boolean = false
    ) {
        val sb = StringBuilder()
        var numIdx = 0
        for (blk in doc.blocks) {
            if (blk.type == DocBlockType.NUMBERED) numIdx++ else numIdx = 0
            when (blk.type) {
                DocBlockType.TABLE -> {
                    blk.tableRows.forEach { row ->
                        sb.append(row.joinToString("\t")).append("\n")
                    }
                    sb.append("\n")
                }
                DocBlockType.DIVIDER -> sb.append("----------------------------------------\n\n")
                DocBlockType.PAGE_BREAK -> sb.append("\n--- PAGE BREAK ---\n\n")
                DocBlockType.BULLET -> sb.append("• ${blk.text}\n")
                DocBlockType.NUMBERED -> sb.append("$numIdx. ${blk.text}\n")
                DocBlockType.CHECKLIST -> sb.append("${if (blk.checked) "[x]" else "[ ]"} ${blk.text}\n")
                else -> {
                    if (blk.text.isNotBlank()) {
                        sb.append(blk.text)
                        if (!blk.hyperlinkUrl.isNullOrBlank()) sb.append(" (${blk.hyperlinkUrl})")
                        sb.append("\n\n")
                    }
                }
            }
        }
        if (includeComments && doc.comments.isNotEmpty()) {
            sb.append("\n--- COMMENTS ---\n")
            doc.comments.forEach { c ->
                sb.append("${c.author}: ${c.message}\n")
            }
        }
        output.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    // Imports an external .docx ZIP archive preserving exact theme tints, styles.xml inheritance,
    // numbering.xml multi-level markers, rich merged tables, embedded media images, hyperlinks & titlePg headers/footers
    fun importDocx(file: File, mediaCacheDir: File? = null): DocDocument =
        DocxModelImporter.importDocx(file, mediaCacheDir)

    fun importDocx(input: InputStream, mediaCacheDir: File? = null): DocDocument =
        DocxModelImporter.importDocx(input, mediaCacheDir)

    // Progressive streaming importer: emits the initial block batch first so Page 1 renders instantly
    fun importDocxProgressive(
        file: File,
        mediaCacheDir: File? = null,
        initialBatchSize: Int = 60,
        chunkSize: Int = 80
    ): kotlinx.coroutines.flow.Flow<DocxLoadChunk> =
        DocxModelImporter.importDocxProgressive(file, mediaCacheDir, initialBatchSize, chunkSize)

    // ========================================================================
    // 2. REAL .XLSX & .CSV EXPORT & IMPORT
    // ========================================================================

    // Exports a multi-sheet SheetWorkbook into a valid Microsoft Excel OOXML (.xlsx) ZIP archive
    fun exportXlsx(workbook: SheetWorkbook, outFile: File) {
        val sheetsOverride = StringBuilder()
        val wbSheetsXml = StringBuilder()
        val wbRelsXml = StringBuilder()

        workbook.sheets.forEachIndexed { idx, sheet ->
            val num = idx + 1
            sheetsOverride.append("""<Override PartName="/xl/worksheets/sheet$num.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            wbSheetsXml.append("""<sheet name="${xmlEscape(sheet.name)}" sheetId="$num" r:id="rId$num"/>""")
            wbRelsXml.append("""<Relationship Id="rId$num" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$num.xml"/>""")
        }

        val wbRelsStylesId = "rId${workbook.sheets.size + 1}"
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  $sheetsOverride
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        // Emit workbook-level named ranges plus per-sheet Print_Area and Print_Titles defined names
        val definedEntries = buildList {
            workbook.namedRanges.entries.forEach { (name, ref) ->
                val activeName = workbook.sheets.getOrNull(workbook.activeSheetIndex)?.name ?: "Sheet1"
                val cleanRef = if (ref.contains("!")) ref else "'${activeName.replace("'", "''")}'!$ref"
                add("""<definedName name="${xmlEscape(name)}">${xmlEscape(cleanRef)}</definedName>""")
            }
            workbook.sheets.forEachIndexed { idx, sheet ->
                val escapedSheet = sheet.name.replace("'", "''")
                val ps = sheet.pageSetup
                val area = ps.printArea?.trim().orEmpty()
                if (area.isNotEmpty()) {
                    val areaRef = if (area.contains("!")) area else "'$escapedSheet'!$area"
                    add("""<definedName name="_xlnm.Print_Area" localSheetId="$idx">${xmlEscape(areaRef)}</definedName>""")
                }
                fun normalizeTitleSpec(raw: String): String {
                    val clean = raw.trim().replace("$", "")
                    if (clean.isEmpty()) return ""
                    return if (clean.contains(":")) {
                        val parts = clean.split(":", limit = 2)
                        "$${parts[0].trim()}:$${parts[1].trim()}"
                    } else "$$clean:$$clean"
                }
                val titleParts = buildList {
                    val rowsSpec = ps.printTitleRows.trim().ifEmpty { if (ps.repeatHeaderRow) "1:1" else "" }
                    val colsSpec = ps.printTitleCols.trim().ifEmpty { if (ps.repeatHeaderCol) "A:A" else "" }
                    val normRows = normalizeTitleSpec(rowsSpec)
                    val normCols = normalizeTitleSpec(colsSpec)
                    if (normRows.isNotEmpty()) add("'${xmlEscape(escapedSheet)}'!$normRows")
                    if (normCols.isNotEmpty()) add("'${xmlEscape(escapedSheet)}'!$normCols")
                }
                if (titleParts.isNotEmpty()) {
                    add("""<definedName name="_xlnm.Print_Titles" localSheetId="$idx">${titleParts.joinToString(",")}</definedName>""")
                }
            }
        }
        val definedNamesXml = if (definedEntries.isNotEmpty()) {
            "<definedNames>${definedEntries.joinToString("")}</definedNames>"
        } else ""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>$wbSheetsXml</sheets>
  $definedNamesXml
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  $wbRelsXml
  <Relationship Id="$wbRelsStylesId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        // Collect unique CellStyle entries into a real OOXML styles.xml table
        val fontKeys = mutableListOf<String>()
        val fontXmls = mutableListOf("""<font><sz val="11"/><name val="Calibri"/></font>""")
        val fillKeys = mutableListOf<String>()
        val fillXmls = mutableListOf("""<fill><patternFill patternType="none"/></fill>""", """<fill><patternFill patternType="gray125"/></fill>""")
        val borderKeys = mutableListOf<String>()
        val borderXmls = mutableListOf("""<border><left/><right/><top/><bottom/><diagonal/></border>""")
        val customFmtMap = linkedMapOf<String, Int>()
        var nextCustomFmtId = 166
        val xfIndexMap = mutableMapOf<CellStyle, Int>()
        val xfXmls = mutableListOf("""<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""")

        fun sideXml(tag: String, spec: String): String {
            if (spec.isBlank()) return "<$tag/>"
            val parts = spec.trim().split(Regex("\\s+"))
            val styleName = parts.firstOrNull().orEmpty().ifBlank { "thin" }
            val hex = parts.getOrNull(1)?.removePrefix("#")?.takeIf { it.length == 6 }?.uppercase()
            return if (hex != null) """<$tag style="$styleName"><color rgb="FF$hex"/></$tag>""" else """<$tag style="$styleName"/>"""
        }

        fun registerStyle(st: CellStyle): Int {
            xfIndexMap[st]?.let { return it }
            val fontName = st.fontFamily.ifBlank { "Calibri" }
            val colorHex = st.textColorHex.removePrefix("#").takeIf { it.length == 6 }?.uppercase()
            val fKey = "${st.bold}|${st.italic}|${st.underline}|${st.strikethrough}|${st.fontSizeSp.toInt()}|$fontName|$colorHex"
            val fontId = fontKeys.indexOf(fKey).let { idx ->
                if (idx >= 0) idx + 1 else {
                    fontKeys.add(fKey)
                    val fb = buildString {
                        append("<font>")
                        if (st.bold) append("<b/>")
                        if (st.italic) append("<i/>")
                        if (st.underline) append("<u/>")
                        if (st.strikethrough) append("<strike/>")
                        append("<sz val=\"${st.fontSizeSp.toInt().coerceIn(8, 36)}\"/>")
                        if (colorHex != null) append("<color rgb=\"FF$colorHex\"/>")
                        append("<name val=\"${xmlEscape(fontName)}\"/></font>")
                    }
                    fontXmls.add(fb)
                    fontXmls.lastIndex
                }
            }
            val bgHex = st.bgColorHex.removePrefix("#").takeIf { it.length == 6 }?.uppercase()
            val fillId = if (bgHex == null) 0 else fillKeys.indexOf(bgHex).let { idx ->
                if (idx >= 0) idx + 2 else {
                    fillKeys.add(bgHex)
                    fillXmls.add("""<fill><patternFill patternType="solid"><fgColor rgb="FF$bgHex"/></patternFill></fill>""")
                    fillXmls.lastIndex
                }
            }
            val numFmtId = if (st.customFormatCode.isNotBlank()) {
                customFmtMap.getOrPut(st.customFormatCode) { nextCustomFmtId++ }
            } else when (st.numberFormat) {
                NumberFormatType.CURRENCY_INR -> 164
                NumberFormatType.CURRENCY_USD -> 165
                NumberFormatType.PERCENT -> 10
                NumberFormatType.NUMBER -> 4
                NumberFormatType.DATE -> 14
                NumberFormatType.SCIENTIFIC -> 11
                else -> 0
            }
            val hAlign = when (st.align) {
                HorizontalAlign.CENTER -> "center"
                HorizontalAlign.RIGHT -> "right"
                HorizontalAlign.JUSTIFY -> "justify"
                else -> "left"
            }
            val vAlign = when (st.vAlign) {
                VerticalAlign.TOP -> "top"
                VerticalAlign.BOTTOM -> "bottom"
                VerticalAlign.MIDDLE -> "center"
            }
            val fallbackSide = when (st.borderStyle) {
                CellBorderStyle.ALL -> "thin"
                CellBorderStyle.THICK_BOX -> "medium"
                else -> ""
            }
            val effLeft = st.borderLeft.ifBlank { fallbackSide }
            val effRight = st.borderRight.ifBlank { fallbackSide }
            val effTop = st.borderTop.ifBlank { fallbackSide }
            val effBottom = st.borderBottom.ifBlank {
                if (st.borderStyle == CellBorderStyle.BOTTOM_DOUBLE) "double" else fallbackSide
            }
            val bKey = "$effLeft|$effRight|$effTop|$effBottom"
            val borderId = if (effLeft.isEmpty() && effRight.isEmpty() && effTop.isEmpty() && effBottom.isEmpty()) 0 else {
                borderKeys.indexOf(bKey).let { idx ->
                    if (idx >= 0) idx + 1 else {
                        borderKeys.add(bKey)
                        borderXmls.add(
                            "<border>${sideXml("left", effLeft)}${sideXml("right", effRight)}${sideXml("top", effTop)}${sideXml("bottom", effBottom)}<diagonal/></border>"
                        )
                        borderXmls.lastIndex
                    }
                }
            }
            val wrapAttr = if (st.wrapText) """ wrapText="1"""" else ""
            val shrinkAttr = if (st.shrinkToFit) """ shrinkToFit="1"""" else ""
            val indentAttr = if (st.indent > 0) """ indent="${st.indent}"""" else ""
            val rotVal = when {
                st.textRotationDeg > 0f -> st.textRotationDeg.roundToInt().coerceIn(0, 90)
                st.textRotationDeg < 0f -> (90 + (-st.textRotationDeg).roundToInt()).coerceIn(91, 180)
                else -> 0
            }
            val rotAttr = if (rotVal != 0) """ textRotation="$rotVal"""" else ""
            val xf = """<xf numFmtId="$numFmtId" fontId="$fontId" fillId="$fillId" borderId="$borderId" xfId="0" applyFont="1" applyFill="${if (fillId > 0) 1 else 0}" applyBorder="${if (borderId > 0) 1 else 0}" applyAlignment="1" applyNumberFormat="${if (numFmtId > 0) 1 else 0}"><alignment horizontal="$hAlign" vertical="$vAlign"$wrapAttr$shrinkAttr$indentAttr$rotAttr/></xf>"""
            xfXmls.add(xf)
            val id = xfXmls.lastIndex
            xfIndexMap[st] = id
            return id
        }

        // Pre-register styles across all sheets before writing xl/styles.xml
        val sheetStyleMaps = workbook.sheets.map { sheet ->
            sheet.cells.mapValues { (_, c) -> if (c.style == CellStyle()) 0 else registerStyle(c.style) }
        }

        val numFmtXmls = buildList {
            add("""<numFmt numFmtId="164" formatCode="₹#,##0.00"/>""")
            add("""<numFmt numFmtId="165" formatCode="$#,##0.00"/>""")
            customFmtMap.forEach { (code, id) ->
                add("""<numFmt numFmtId="$id" formatCode="${xmlEscape(code)}"/>""")
            }
        }

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="${numFmtXmls.size}">${numFmtXmls.joinToString("")}</numFmts>
  <fonts count="${fontXmls.size}">${fontXmls.joinToString("")}</fonts>
  <fills count="${fillXmls.size}">${fillXmls.joinToString("")}</fills>
  <borders count="${borderXmls.size}">${borderXmls.joinToString("")}</borders>
  <cellXfs count="${xfXmls.size}">${xfXmls.joinToString("")}</cellXfs>
</styleSheet>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", contentTypes)
            writeZipEntry(zos, "_rels/.rels", rootRels)
            writeZipEntry(zos, "xl/workbook.xml", workbookXml)
            writeZipEntry(zos, "xl/_rels/workbook.xml.rels", workbookRels)
            writeZipEntry(zos, "xl/styles.xml", stylesXml)

            workbook.sheets.forEachIndexed { sIdx, sheet ->
                val evaluated = FormulaEngine.evaluateWorksheet(workbook, sIdx)
                val styleIds = sheetStyleMaps[sIdx]
                val rowsGrouped = sheet.cells.entries
                    .mapNotNull { (k, v) -> SpreadsheetUtils.parseCellKey(k)?.let { Triple(it.first, it.second, k to v) } }
                    .groupBy { it.first }
                    .toSortedMap()

                val paneXml = if (sheet.frozenRows > 0 || sheet.frozenCols > 0) {
                    val topLeft = SpreadsheetUtils.toCellKey(sheet.frozenRows, sheet.frozenCols)
                    """<pane xSplit="${sheet.frozenCols}" ySplit="${sheet.frozenRows}" topLeftCell="$topLeft" state="frozen"/>"""
                } else ""
                val sheetViewsXml = """<sheetViews><sheetView workbookViewId="0" showGridLines="${if (sheet.showGridlines) 1 else 0}">$paneXml</sheetView></sheetViews>"""

                // Preserve both custom column widths and hidden column flags
                val allColIndices = (sheet.colWidthsDp.keys + sheet.hiddenCols).toSortedSet()
                val colsXml = if (allColIndices.isNotEmpty()) {
                    "<cols>" + allColIndices.joinToString("") { cIdx ->
                        val wDp = sheet.colWidthsDp[cIdx]
                        val wAttr = if (wDp != null) {
                            """ width="${(wDp / 7.2f).coerceIn(4f, 60f)}" customWidth="1""""
                        } else {
                            """ width="11.5""""
                        }
                        val hiddenAttr = if (cIdx in sheet.hiddenCols) """ hidden="1"""" else ""
                        """<col min="${cIdx + 1}" max="${cIdx + 1}"$wAttr$hiddenAttr/>"""
                    } + "</cols>"
                } else ""

                val sheetData = StringBuilder()
                // Include hidden rows even if empty so hidden row state survives round-trip export
                val allRowIndices = (rowsGrouped.keys + sheet.rowHeightsDp.keys + sheet.hiddenRows).toSortedSet()
                for (rowIdx in allRowIndices) {
                    val items = rowsGrouped[rowIdx].orEmpty()
                    val customH = sheet.rowHeightsDp[rowIdx]
                    val htAttr = if (customH != null) """ ht="${(customH * 0.75f).coerceIn(12f, 200f)}" customHeight="1"""" else ""
                    val hiddenRowAttr = if (rowIdx in sheet.hiddenRows) """ hidden="1"""" else ""
                    sheetData.append("<row r=\"${rowIdx + 1}\"$htAttr$hiddenRowAttr>")
                    for ((_, _, pair) in items.sortedBy { it.second }) {
                        val (key, cell) = pair
                        val raw = cell.rawValue.trim()
                        val eval = evaluated[key] ?: EvalValue.Empty
                        val sId = styleIds[key] ?: 0
                        val sAttr = if (sId > 0) """ s="$sId"""" else ""
                        if (raw.startsWith("=")) {
                            // Preserve numeric, string, and boolean cached formula evaluation results for XLSX compatibility
                            val (tAttr, vTag) = when (eval) {
                                is EvalValue.Num -> if (eval.value.isFinite()) "" to "<v>${eval.value}</v>" else """ t="e"""" to "<v>#NUM!</v>"
                                is EvalValue.Bool -> """ t="b"""" to "<v>${if (eval.value) 1 else 0}</v>"
                                is EvalValue.Str -> """ t="str"""" to "<v>${xmlEscape(eval.value)}</v>"
                                is EvalValue.Err -> """ t="e"""" to "<v>${xmlEscape(eval.code)}</v>"
                                is EvalValue.Matrix -> {
                                    val tl = eval.topLeft()
                                    when (tl) {
                                        is EvalValue.Num -> if (tl.value.isFinite()) "" to "<v>${tl.value}</v>" else """ t="e"""" to "<v>#NUM!</v>"
                                        else -> """ t="str"""" to "<v>${xmlEscape(tl.asPlainString())}</v>"
                                    }
                                }
                                EvalValue.Empty -> "" to ""
                            }
                            sheetData.append("<c r=\"$key\"$sAttr$tAttr><f>${xmlEscape(raw.substring(1))}</f>$vTag</c>")
                        } else if (raw.toDoubleOrNull() != null) {
                            sheetData.append("<c r=\"$key\"$sAttr><v>$raw</v></c>")
                        } else if (raw.isNotEmpty()) {
                            sheetData.append("<c r=\"$key\"$sAttr t=\"inlineStr\"><is><t>${xmlEscape(raw)}</t></is></c>")
                        } else if (sId > 0) {
                            sheetData.append("<c r=\"$key\"$sAttr/>")
                        }
                    }
                    sheetData.append("</row>")
                }

                // Emit OOXML <autoFilter> when filtering or slicers are configured on the worksheet
                val autoFilterXml = if (
                    sheet.filterCol != null || sheet.filterQuery.isNotBlank() ||
                    sheet.advancedFilters.isNotEmpty() || sheet.slicerCols.isNotEmpty()
                ) {
                    val maxC = (sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.second }.maxOrNull() ?: 0)
                    val maxR = (sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: sheet.filterHeaderRow)
                        .coerceAtLeast(sheet.filterHeaderRow)
                    val fTl = SpreadsheetUtils.toCellKey(sheet.filterHeaderRow, 0)
                    val fBr = SpreadsheetUtils.toCellKey(maxR, maxC)
                    """<autoFilter ref="$fTl:$fBr"/>"""
                } else ""

                val mergesXml = if (sheet.merges.isNotEmpty()) {
                    """<mergeCells count="${sheet.merges.size}">""" + sheet.merges.joinToString("") { m ->
                        val tl = SpreadsheetUtils.toCellKey(m.startRow, m.startCol)
                        val br = SpreadsheetUtils.toCellKey(m.startRow + m.rowSpan - 1, m.startCol + m.colSpan - 1)
                        """<mergeCell ref="$tl:$br"/>"""
                    } + "</mergeCells>"
                } else ""

                // Export cell-level data validation rules (number range / dropdown list)
                val validEntries = sheet.cells.entries.filter { (_, c) ->
                    c.validation != null && c.validation.type != "NONE"
                }
                val validationsXml = if (validEntries.isNotEmpty()) {
                    "<dataValidations count=\"${validEntries.size}\">" + validEntries.joinToString("") { (key, cell) ->
                        val v = cell.validation!!
                        when (v.type) {
                            "LIST" -> {
                                val listFormula = "\"${xmlEscape(v.allowedValues.joinToString(","))}\""
                                """<dataValidation type="list" allowBlank="1" showDropDown="0" sqref="$key"><formula1>$listFormula</formula1></dataValidation>"""
                            }
                            else -> {
                                val minF = v.minVal?.toString() ?: "-1E+307"
                                val maxF = v.maxVal?.toString() ?: "1E+307"
                                """<dataValidation type="decimal" operator="between" allowBlank="1" sqref="$key"><formula1>$minF</formula1><formula2>$maxF</formula2></dataValidation>"""
                            }
                        }
                    } + "</dataValidations>"
                } else ""

                // Export print margins and orientation from SheetPageSetup
                val ps = sheet.pageSetup
                val pageMarginsXml = """<pageMargins left="${ps.marginLeftPt / 72f}" right="${ps.marginRightPt / 72f}" top="${ps.marginTopPt / 72f}" bottom="${ps.marginBottomPt / 72f}" header="0.3" footer="0.3"/>"""
                val paperCode = when (ps.paperSize.uppercase()) {
                    "LETTER" -> 1
                    "LEGAL" -> 5
                    "A3" -> 8
                    "A5" -> 11
                    else -> 9 // A4
                }
                val orientStr = if (ps.isLandscape) "landscape" else "portrait"
                val pageSetupXml = """<pageSetup paperSize="$paperCode" orientation="$orientStr" scale="${ps.fitScalePct.coerceIn(10, 400)}"/>"""
                // Export sheet header/footer text and manual page breaks for desktop Excel print fidelity
                val headerFooterXml = if (ps.headerText.isNotBlank() || ps.footerText.isNotBlank()) {
                    val oddH = if (ps.headerText.isNotBlank()) "<oddHeader>${xmlEscape(ps.headerText)}</oddHeader>" else ""
                    val oddF = if (ps.footerText.isNotBlank()) "<oddFooter>${xmlEscape(ps.footerText)}</oddFooter>" else ""
                    "<headerFooter>$oddH$oddF</headerFooter>"
                } else ""
                val rowBreaksXml = if (ps.manualRowBreaks.isNotEmpty()) {
                    val sorted = ps.manualRowBreaks.sorted()
                    "<rowBreaks count=\"${sorted.size}\" manualBreakCount=\"${sorted.size}\">" +
                        sorted.joinToString("") { r -> """<brk id="${(r + 1).coerceAtLeast(1)}" max="16383" man="1"/>""" } +
                        "</rowBreaks>"
                } else ""
                val colBreaksXml = if (ps.manualColBreaks.isNotEmpty()) {
                    val sorted = ps.manualColBreaks.sorted()
                    "<colBreaks count=\"${sorted.size}\" manualBreakCount=\"${sorted.size}\">" +
                        sorted.joinToString("") { c -> """<brk id="${(c + 1).coerceAtLeast(1)}" max="1048575" man="1"/>""" } +
                        "</colBreaks>"
                } else ""

                val sheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  $sheetViewsXml
  $colsXml
  <sheetData>$sheetData</sheetData>
  $autoFilterXml
  $mergesXml
  $validationsXml
  $pageMarginsXml
  $pageSetupXml
  $headerFooterXml
  $rowBreaksXml
  $colBreaksXml
</worksheet>"""
                writeZipEntry(zos, "xl/worksheets/sheet${sIdx + 1}.xml", sheetXml)
            }
        }
    }

    // Exports the active worksheet to RFC-4180 compliant CSV format with evaluated values
    fun exportCsv(workbook: SheetWorkbook, outFile: File) {
        val sIdx = workbook.activeSheetIndex.coerceIn(0, (workbook.sheets.size - 1).coerceAtLeast(0))
        val sheet = workbook.sheets.getOrNull(sIdx) ?: return
        val evaluated = FormulaEngine.evaluateWorksheet(workbook, sIdx)
        val sb = StringBuilder()
        var maxRow = 0
        var maxCol = 0
        for (k in sheet.cells.keys) {
            SpreadsheetUtils.parseCellKey(k)?.let { (r, c) ->
                if (r > maxRow) maxRow = r
                if (c > maxCol) maxCol = c
            }
        }
        for (r in 0..maxRow) {
            val rowVals = (0..maxCol).map { c ->
                val key = SpreadsheetUtils.toCellKey(r, c)
                val v = evaluated[key]?.asPlainString() ?: ""
                if (v.contains(",") || v.contains("\"") || v.contains("\n")) "\"${v.replace("\"", "\"\"")}\"" else v
            }
            sb.appendLine(rowVals.joinToString(","))
        }
        outFile.writeText(sb.toString())
    }

    // Imports a CSV text stream into a SheetWorkbook (strips UTF-8 BOM and supports RFC-4180 multiline quoted cells)
    fun importCsv(input: InputStream, sheetName: String = "Imported"): SheetWorkbook {
        val rawText = input.bufferedReader(Charsets.UTF_8).readText().removePrefix("\uFEFF")
        val records = parseCsvRecords(rawText)
        val cells = mutableMapOf<String, SheetCell>()
        records.forEachIndexed { rIdx, parts ->
            if (parts.all { it.isBlank() }) return@forEachIndexed
            parts.forEachIndexed { cIdx, value ->
                if (value.isNotEmpty()) {
                    val key = SpreadsheetUtils.toCellKey(rIdx, cIdx)
                    val style = if (rIdx == 0) CellStyle(bold = true, bgColorHex = "#1E293B", textColorHex = "#FFFFFF") else CellStyle()
                    cells[key] = SheetCell(rawValue = value, style = style)
                }
            }
        }
        return SheetWorkbook(sheets = listOf(Worksheet(name = sheetName, cells = cells)))
    }

    // RFC-4180 streaming CSV record parser preserving embedded newlines and escaped quotes inside quoted fields
    private fun parseCsvRecords(text: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        val n = text.length
        while (i < n) {
            val ch = text[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < n && text[i + 1] == '"') {
                        cur.append('"'); i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    row.add(cur.toString())
                    cur.clear()
                }
                (ch == '\r' || ch == '\n') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < n && text[i + 1] == '\n') i++
                    row.add(cur.toString())
                    cur.clear()
                    if (row.any { it.isNotEmpty() }) records.add(row)
                    row = mutableListOf()
                }
                else -> cur.append(ch)
            }
            i++
        }
        if (cur.isNotEmpty() || row.isNotEmpty()) {
            row.add(cur.toString())
            if (row.any { it.isNotEmpty() }) records.add(row)
        }
        return records
    }

    // Imports an external .xlsx ZIP archive preserving true sheet names/order, theme/tint colors,
    // borders, alignments, number formats, rich sharedStrings, merges, freeze panes & hidden rows/cols
    fun importXlsx(file: File): SheetWorkbook = OoxmlImportFidelity.importXlsx(file)

    fun importXlsx(input: InputStream): SheetWorkbook = OoxmlImportFidelity.importXlsx(input)

    fun importXlsxProgressive(
        file: File,
        initialCellBatch: Int = 350,
        chunkCellBatch: Int = 600
    ) = OoxmlImportFidelity.importXlsxProgressive(file, initialCellBatch, chunkCellBatch)

    // ========================================================================
    // 3. REAL .PPTX EXPORT & IMPORT
    // ========================================================================

    // Exports a SlideDeck into a valid Microsoft PowerPoint OOXML (.pptx) ZIP archive
    fun exportPptx(deck: SlideDeck, outFile: File) {
        val slideOverrides = StringBuilder()
        val sldIdLst = StringBuilder()
        val presRels = StringBuilder()

        val notesOverrides = StringBuilder()
        deck.slides.forEachIndexed { idx, slide ->
            val num = idx + 1
            slideOverrides.append("""<Override PartName="/ppt/slides/slide$num.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
            if (slide.speakerNotes.isNotBlank()) {
                notesOverrides.append("""<Override PartName="/ppt/notesSlides/notesSlide$num.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.notesSlide+xml"/>""")
            }
            sldIdLst.append("""<p:sldId id="${256 + idx}" r:id="rId$num"/>""")
            presRels.append("""<Relationship Id="rId$num" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$num.xml"/>""")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  $slideOverrides
  $notesOverrides
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        // Match slide canvas dimensions to deck aspect ratio (4:3 vs 16:9 widescreen)
        val slideCxEmu = if (deck.aspectRatio == SlideAspectRatio.STD_4_3) 9144000L else 12192000L
        val slideCyEmu = 6858000L

        val presentationXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldIdLst>$sldIdLst</p:sldIdLst>
  <p:sldSz cx="$slideCxEmu" cy="$slideCyEmu"/>
</p:presentation>"""

        val presentationRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  $presRels
</Relationships>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", contentTypes)
            writeZipEntry(zos, "_rels/.rels", rootRels)
            writeZipEntry(zos, "ppt/presentation.xml", presentationXml)
            writeZipEntry(zos, "ppt/_rels/presentation.xml.rels", presentationRels)

            fun cleanHex6(raw: String?, fallback: String): String {
                val h = raw?.trim()?.removePrefix("#").orEmpty()
                return if (h.length == 6 && h.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) h.uppercase()
                else if (h.length == 8 && h.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) h.substring(2).uppercase()
                else fallback
            }

            deck.slides.forEachIndexed { idx, slide ->
                val bgHex = cleanHex6(slide.backgroundHex, "0F172A")
                val shapes = StringBuilder()
                slide.elements.forEachIndexed { eIdx, el ->
                    val xEmu = (el.x * slideCxEmu).toLong().coerceAtLeast(0)
                    val yEmu = (el.y * slideCyEmu).toLong().coerceAtLeast(0)
                    val cxEmu = (el.width * slideCxEmu).toLong().coerceAtLeast(500000)
                    val cyEmu = (el.height * slideCyEmu).toLong().coerceAtLeast(300000)
                    val fontSz = (el.fontSizeSp * 100).toInt().coerceIn(800, 7200)
                    val fgHex = cleanHex6(el.textColorHex, "F8FAFC")
                    val shapeFillXml = if (el.fillColorHex.isNotBlank()) {
                        """<a:solidFill><a:srgbClr val="${cleanHex6(el.fillColorHex, "3B82F6")}"/></a:solidFill>"""
                    } else {
                        "<a:noFill/>"
                    }
                    // Map element rotation (60000ths of degree), flips, and preset shape geometry
                    val rotAttr = if (el.rotationDeg != 0f) """ rot="${(el.rotationDeg * 60000f).roundToInt()}"""" else ""
                    val flipHAttr = if (el.flipH) """ flipH="1"""" else ""
                    val flipVAttr = if (el.flipV) """ flipV="1"""" else ""
                    val prstGeom = if (el.kind == SlideElementKind.SHAPE) {
                        when (el.shapeKind) {
                            ShapeKind.OVAL -> "ellipse"
                            ShapeKind.ROUNDED_RECT -> "roundRect"
                            ShapeKind.TRIANGLE -> "triangle"
                            ShapeKind.ARROW -> "rightArrow"
                            ShapeKind.STAR -> "star5"
                            ShapeKind.DIAMOND -> "diamond"
                            ShapeKind.CALLOUT -> "wedgeRectCallout"
                            ShapeKind.RECTANGLE -> "rect"
                        }
                    } else {
                        "rect"
                    }
                    val rawText = if (el.kind == SlideElementKind.TABLE && el.tableRows.isNotEmpty()) {
                        el.tableRows.joinToString("\n") { row -> row.joinToString(" | ") }
                    } else {
                        el.text
                    }
                    val parasXml = rawText.split("\n").joinToString("") { line ->
                        """<a:p><a:r><a:rPr sz="$fontSz" b="${if (el.bold) 1 else 0}" i="${if (el.italic) 1 else 0}"><a:solidFill><a:srgbClr val="$fgHex"/></a:solidFill></a:rPr><a:t>${xmlEscape(line)}</a:t></a:r></a:p>"""
                    }
                    shapes.append(
                        """<p:sp><p:nvSpPr><p:cNvPr id="${eIdx + 2}" name="${el.kind.name}_${eIdx + 1}"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
                        <p:spPr><a:xfrm$rotAttr$flipHAttr$flipVAttr><a:off x="$xEmu" y="$yEmu"/><a:ext cx="$cxEmu" cy="$cyEmu"/></a:xfrm><a:prstGeom prst="$prstGeom"><a:avLst/></a:prstGeom>$shapeFillXml</p:spPr>
                        <p:txBody><a:bodyPr/><a:lstStyle/>$parasXml</p:txBody></p:sp>"""
                    )
                }
                val bgXml = """<p:bg><p:bgPr><a:solidFill><a:srgbClr val="$bgHex"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>"""
                val showAttr = if (slide.isHidden) """ show="0"""" else ""
                val slideXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"$showAttr>
  <p:cSld>$bgXml<p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/>$shapes</p:spTree></p:cSld>
</p:sld>"""
                val sNum = idx + 1
                writeZipEntry(zos, "ppt/slides/slide$sNum.xml", slideXml)

                // Emit standard OOXML speaker notes part when presenter notes are present on the slide
                if (slide.speakerNotes.isNotBlank()) {
                    val notesParas = slide.speakerNotes.split("\n").joinToString("") { line ->
                        """<a:p><a:r><a:t>${xmlEscape(line)}</a:t></a:r></a:p>"""
                    }
                    val notesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:notes xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/>
    <p:sp><p:nvSpPr><p:cNvPr id="2" name="Notes Placeholder"/><p:cNvSpPr><a:spLocks noGrp="1"/></p:cNvSpPr><p:nvPr><p:ph type="body" idx="1"/></p:nvPr></p:nvSpPr>
      <p:spPr/><p:txBody><a:bodyPr/><a:lstStyle/>$notesParas</p:txBody></p:sp>
  </p:spTree></p:cSld>
</p:notes>"""
                    val slideRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rIdNotes1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/notesSlide" Target="../notesSlides/notesSlide$sNum.xml"/>
</Relationships>"""
                    val notesRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rIdSlide1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="../slides/slide$sNum.xml"/>
</Relationships>"""
                    writeZipEntry(zos, "ppt/notesSlides/notesSlide$sNum.xml", notesXml)
                    writeZipEntry(zos, "ppt/slides/_rels/slide$sNum.xml.rels", slideRelsXml)
                    writeZipEntry(zos, "ppt/notesSlides/_rels/notesSlide$sNum.xml.rels", notesRelsXml)
                }
            }
        }
    }

    // Imports a .pptx ZIP archive preserving slide size/aspect ratio, order, background, geometry, shapes, tables, rotations, hidden flags & notes
    fun importPptx(input: InputStream): SlideDeck {
        val slideNumRegex = Regex("""slide(\d+)\.xml$""", RegexOption.IGNORE_CASE)
        val notesNumRegex = Regex("""notesSlide(\d+)\.xml$""", RegexOption.IGNORE_CASE)
        val slideEntries = mutableListOf<Pair<Int, ByteArray>>()
        val notesEntries = mutableMapOf<Int, ByteArray>()
        var presentationXmlBytes: ByteArray? = null
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val nm = entry.name
                when {
                    !entry.isDirectory && nm.equals("ppt/presentation.xml", ignoreCase = true) -> {
                        presentationXmlBytes = zis.readBytes()
                    }
                    !entry.isDirectory && nm.startsWith("ppt/slides/slide", ignoreCase = true) && nm.endsWith(".xml", ignoreCase = true) -> {
                        val slideNum = slideNumRegex.find(nm)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        if (slideNum != null) slideEntries.add(slideNum to zis.readBytes())
                    }
                    !entry.isDirectory && nm.startsWith("ppt/notesSlides/notesSlide", ignoreCase = true) && nm.endsWith(".xml", ignoreCase = true) -> {
                        val noteNum = notesNumRegex.find(nm)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        if (noteNum != null) notesEntries[noteNum] = zis.readBytes()
                    }
                }
                entry = zis.nextEntry
            }
        }

        val saxFactory = javax.xml.parsers.SAXParserFactory.newInstance().apply {
            isNamespaceAware = true
        }

        // Read true slide canvas dimensions (16:9 vs 4:3) from ppt/presentation.xml
        var slideCxEmu = 12192000.0
        var slideCyEmu = 6858000.0
        presentationXmlBytes?.let { pBytes ->
            val pHandler = object : org.xml.sax.helpers.DefaultHandler() {
                override fun startElement(uri: String?, localName: String?, qName: String?, attrs: org.xml.sax.Attributes?) {
                    val tag = localName?.takeIf { it.isNotEmpty() } ?: qName?.substringAfter(':').orEmpty()
                    if (tag == "sldSz" && attrs != null) {
                        attrs.getValue("cx")?.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { slideCxEmu = it }
                        attrs.getValue("cy")?.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { slideCyEmu = it }
                    }
                }
            }
            runCatching { saxFactory.newSAXParser().parse(ByteArrayInputStream(pBytes), pHandler) }
        }
        val detectedAspect = if (slideCxEmu / slideCyEmu < 1.5) SlideAspectRatio.STD_4_3 else SlideAspectRatio.WIDE_16_9

        fun isDarkBg(hex: String): Boolean {
            val clean = hex.removePrefix("#")
            if (clean.length != 6) return true
            val r = clean.substring(0, 2).toIntOrNull(16) ?: return true
            val g = clean.substring(2, 4).toIntOrNull(16) ?: return true
            val b = clean.substring(4, 6).toIntOrNull(16) ?: return true
            return (0.299 * r + 0.587 * g + 0.114 * b) < 135.0
        }

        fun mapPrstGeom(prst: String): ShapeKind = when (prst.lowercase()) {
            "ellipse" -> ShapeKind.OVAL
            "roundrect" -> ShapeKind.ROUNDED_RECT
            "triangle", "rttriangle" -> ShapeKind.TRIANGLE
            "rightarrow", "leftarrow", "uparrow", "downarrow" -> ShapeKind.ARROW
            "star5", "star4", "star6" -> ShapeKind.STAR
            "diamond" -> ShapeKind.DIAMOND
            "wedgerectcallout", "wedgeroundrectcallout", "cloudcallout" -> ShapeKind.CALLOUT
            else -> ShapeKind.RECTANGLE
        }

        val slides = slideEntries.sortedBy { it.first }.map { (slideNum, bytes) ->
            var slideBgHex = "#0F172A"
            var slideIsHidden = false
            val parsedElements = mutableListOf<SlideElement>()

            val handler = object : org.xml.sax.helpers.DefaultHandler() {
                var inBg = false
                var inSp = false
                var inSpPr = false
                var inLn = false
                var inTxBody = false
                var inRPr = false
                var inText = false
                var inTbl = false
                var inTblRow = false
                var inTblCell = false
                var inGraphicFrame = false
                var spName = ""
                var spPrstGeom = "rect"
                var spRotDeg = 0f
                var spFlipH = false
                var spFlipV = false
                var xFrac: Float? = null
                var yFrac: Float? = null
                var wFrac: Float? = null
                var hFrac: Float? = null
                var spFillHex: String? = null
                var spBorderHex: String? = null
                var spTextColorHex: String? = null
                var spFontSizeSp: Float? = null
                var spBold = false
                var spItalic = false
                val paragraphs = mutableListOf<String>()
                val curPara = StringBuilder()
                val tblRows = mutableListOf<List<String>>()
                val curTblRow = mutableListOf<String>()
                val curTblCellText = StringBuilder()

                override fun startElement(uri: String?, localName: String?, qName: String?, attrs: org.xml.sax.Attributes?) {
                    val tag = localName?.takeIf { it.isNotEmpty() } ?: qName?.substringAfter(':').orEmpty()
                    when (tag) {
                        "sld" -> {
                            val show = attrs?.getValue("show")
                            if (show == "0" || show.equals("false", true)) slideIsHidden = true
                        }
                        "bg" -> inBg = true
                        "graphicFrame" -> {
                            inGraphicFrame = true
                            xFrac = null; yFrac = null; wFrac = null; hFrac = null
                        }
                        "tbl" -> if (inGraphicFrame) {
                            inTbl = true
                            tblRows.clear()
                        }
                        "tr" -> if (inTbl) {
                            inTblRow = true
                            curTblRow.clear()
                        }
                        "tc" -> if (inTblRow) {
                            inTblCell = true
                            curTblCellText.clear()
                        }
                        "sp" -> {
                            inSp = true
                            spName = ""
                            spPrstGeom = "rect"
                            spRotDeg = 0f; spFlipH = false; spFlipV = false
                            xFrac = null; yFrac = null; wFrac = null; hFrac = null
                            spFillHex = null; spBorderHex = null; spTextColorHex = null; spFontSizeSp = null
                            spBold = false; spItalic = false
                            paragraphs.clear(); curPara.clear()
                        }
                        "spPr" -> if (inSp) inSpPr = true
                        "ln" -> if (inSpPr) inLn = true
                        "prstGeom" -> if (inSpPr && attrs != null) {
                            attrs.getValue("prst")?.let { spPrstGeom = it }
                        }
                        "xfrm" -> if ((inSpPr || inGraphicFrame) && attrs != null) {
                            attrs.getValue("rot")?.toFloatOrNull()?.let { spRotDeg = it / 60000f }
                            spFlipH = attrs.getValue("flipH") == "1" || attrs.getValue("flipH").equals("true", true)
                            spFlipV = attrs.getValue("flipV") == "1" || attrs.getValue("flipV").equals("true", true)
                        }
                        "txBody" -> if (inSp) inTxBody = true
                        "cNvPr" -> if (inSp && attrs != null) spName = attrs.getValue("name").orEmpty()
                        "off" -> if ((inSpPr || inGraphicFrame) && attrs != null) {
                            attrs.getValue("x")?.toDoubleOrNull()?.let { xFrac = (it / slideCxEmu).toFloat().coerceIn(0f, 0.95f) }
                            attrs.getValue("y")?.toDoubleOrNull()?.let { yFrac = (it / slideCyEmu).toFloat().coerceIn(0f, 0.95f) }
                        }
                        "ext" -> if ((inSpPr || inGraphicFrame) && attrs != null) {
                            attrs.getValue("cx")?.toDoubleOrNull()?.let { wFrac = (it / slideCxEmu).toFloat().coerceIn(0.05f, 1f) }
                            attrs.getValue("cy")?.toDoubleOrNull()?.let { hFrac = (it / slideCyEmu).toFloat().coerceIn(0.05f, 1f) }
                        }
                        "p" -> if (inTxBody) curPara.clear()
                        "rPr" -> if (inTxBody) {
                            inRPr = true
                            attrs?.getValue("sz")?.toFloatOrNull()?.let { spFontSizeSp = (it / 100f).coerceIn(8f, 72f) }
                            attrs?.getValue("b")?.let { spBold = it == "1" || it.equals("true", true) }
                            attrs?.getValue("i")?.let { spItalic = it == "1" || it.equals("true", true) }
                        }
                        "srgbClr" -> {
                            val rawHex = attrs?.getValue("val")?.trim().orEmpty()
                            if (rawHex.length == 6) {
                                when {
                                    inBg -> slideBgHex = "#${rawHex.uppercase()}"
                                    inRPr -> spTextColorHex = "#${rawHex.uppercase()}"
                                    inLn -> spBorderHex = "#${rawHex.uppercase()}"
                                    inSpPr -> spFillHex = "#${rawHex.uppercase()}"
                                }
                            }
                        }
                        "t" -> if (inTxBody || inTblCell) inText = true
                    }
                }

                override fun characters(ch: CharArray, start: Int, length: Int) {
                    if (inText) {
                        if (inTblCell) curTblCellText.appendRange(ch, start, start + length)
                        else curPara.appendRange(ch, start, start + length)
                    }
                }

                override fun endElement(uri: String?, localName: String?, qName: String?) {
                    val tag = localName?.takeIf { it.isNotEmpty() } ?: qName?.substringAfter(':').orEmpty()
                    when (tag) {
                        "bg" -> inBg = false
                        "ln" -> inLn = false
                        "spPr" -> inSpPr = false
                        "rPr" -> inRPr = false
                        "t" -> inText = false
                        "p" -> if (inTxBody) paragraphs.add(curPara.toString())
                        "txBody" -> inTxBody = false
                        "tc" -> if (inTblCell) {
                            curTblRow.add(curTblCellText.toString().trim())
                            inTblCell = false
                        }
                        "tr" -> if (inTblRow) {
                            tblRows.add(curTblRow.toList())
                            inTblRow = false
                        }
                        "tbl" -> if (inTbl) {
                            if (tblRows.isNotEmpty()) {
                                parsedElements.add(
                                    SlideElement(
                                        kind = SlideElementKind.TABLE,
                                        x = xFrac ?: 0.08f,
                                        y = yFrac ?: 0.40f,
                                        width = wFrac ?: 0.84f,
                                        height = hFrac ?: 0.40f,
                                        tableRows = tblRows.toList()
                                    )
                                )
                            }
                            inTbl = false
                        }
                        "graphicFrame" -> inGraphicFrame = false
                        "sp" -> if (inSp) {
                            val txt = paragraphs.joinToString("\n").trim()
                            val isShape = spName.startsWith("SHAPE", ignoreCase = true) || (spFillHex != null && txt.isEmpty())
                            if (txt.isNotEmpty() || spFillHex != null) {
                                val elIdx = parsedElements.size
                                val defaultFg = if (isDarkBg(slideBgHex)) "#F8FAFC" else "#111827"
                                val kind = when {
                                    spName.startsWith("TABLE", ignoreCase = true) -> SlideElementKind.TABLE
                                    isShape -> SlideElementKind.SHAPE
                                    else -> SlideElementKind.TEXT
                                }
                                val tableRows = if (kind == SlideElementKind.TABLE && txt.isNotEmpty()) {
                                    txt.lines().map { row -> row.split("|").map { it.trim() } }
                                } else emptyList()
                                parsedElements.add(
                                    SlideElement(
                                        kind = kind,
                                        shapeKind = mapPrstGeom(spPrstGeom),
                                        x = xFrac ?: 0.08f,
                                        y = yFrac ?: (0.10f + elIdx * 0.14f).coerceAtMost(0.80f),
                                        width = wFrac ?: 0.84f,
                                        height = hFrac ?: 0.13f,
                                        text = if (kind == SlideElementKind.TABLE) "" else txt,
                                        fontSizeSp = spFontSizeSp ?: if (elIdx == 0) 24f else 14f,
                                        bold = spBold || (spFontSizeSp == null && elIdx == 0),
                                        italic = spItalic,
                                        textColorHex = spTextColorHex ?: defaultFg,
                                        fillColorHex = spFillHex.orEmpty(),
                                        borderColorHex = spBorderHex.orEmpty(),
                                        rotationDeg = spRotDeg,
                                        flipH = spFlipH,
                                        flipV = spFlipV,
                                        tableRows = tableRows
                                    )
                                )
                            }
                            inSp = false
                        }
                    }
                }
            }
            saxFactory.newSAXParser().parse(ByteArrayInputStream(bytes), handler)
            val parsedNotes = notesEntries[slideNum]?.let { nBytes ->
                val noteParas = mutableListOf<String>()
                val noteBuf = StringBuilder()
                var inNoteT = false
                val noteHandler = object : org.xml.sax.helpers.DefaultHandler() {
                    override fun startElement(uri: String?, localName: String?, qName: String?, attrs: org.xml.sax.Attributes?) {
                        val tag = localName?.takeIf { it.isNotEmpty() } ?: qName?.substringAfter(':').orEmpty()
                        if (tag == "t") inNoteT = true
                        if (tag == "p") noteBuf.clear()
                    }
                    override fun characters(ch: CharArray, start: Int, length: Int) {
                        if (inNoteT) noteBuf.appendRange(ch, start, start + length)
                    }
                    override fun endElement(uri: String?, localName: String?, qName: String?) {
                        val tag = localName?.takeIf { it.isNotEmpty() } ?: qName?.substringAfter(':').orEmpty()
                        if (tag == "t") inNoteT = false
                        if (tag == "p") {
                            val line = noteBuf.toString().trim()
                            if (line.isNotEmpty()) noteParas.add(line)
                        }
                    }
                }
                runCatching { saxFactory.newSAXParser().parse(ByteArrayInputStream(nBytes), noteHandler) }
                noteParas.joinToString("\n")
            }.orEmpty()
            SlidePage(
                layout = SlideLayout.TITLE_CONTENT,
                backgroundHex = slideBgHex,
                speakerNotes = parsedNotes,
                isHidden = slideIsHidden,
                elements = parsedElements
            )
        }
        return SlideDeck(
            aspectRatio = detectedAspect,
            slides = if (slides.isEmpty()) listOf(SlidePage()) else slides
        )
    }

    // ========================================================================
    // 4. HIGH-FIDELITY MULTI-PAGE PDF CONVERSION (DOCS, SHEETS & SLIDES)
    // ========================================================================

    // Helper: safely parses a hex color string for Android Canvas Paint
    private fun parseCanvasColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try { Color.parseColor(hex) } catch (_: Exception) { fallback }
    }

    // Convenience File overload for Word -> PDF
    fun exportDocPdf(doc: DocDocument, outFile: File) {
        FileOutputStream(outFile).use { exportDocPdf(doc, it) }
    }

    // Renders a Shree DocDocument across multiple crisp PDF pages supporting paper sizes, headers/footers,
    // watermarks, page borders, colors, highlights, quotes, callouts, code blocks, equations, signatures & styled tables
    fun exportDocPdf(doc: DocDocument, output: java.io.OutputStream) {
        val pdf = PdfDocument()
        try {
            val (baseW, baseH) = when (doc.pageSetup.paperSize.uppercase()) {
                "LETTER" -> 612 to 792
                "LEGAL" -> 612 to 1008
                "A5" -> 420 to 595
                else -> 595 to 842 // A4
            }
            val pageWidth = if (doc.pageSetup.isLandscape) baseH else baseW
            val pageHeight = if (doc.pageSetup.isLandscape) baseW else baseH
            // Use custom left/right/top margins when configured, otherwise fall back to preset spacing
            val marginX = ((doc.pageSetup.customMarginLeftDp ?: doc.pageSetup.margin.dpValue.toFloat()) * 1.35f).coerceIn(20f, 88f)
            val topStartY = ((doc.pageSetup.customMarginTopDp ?: doc.pageSetup.margin.dpValue.toFloat()) * 1.35f + 26f).coerceIn(48f, 110f)
            val maxTextW = pageWidth - marginX * 2f
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var y = topStartY

            fun drawChrome(c: android.graphics.Canvas, pNum: Int) {
                // Optional page border
                if (doc.pageSetup.showPageBorder) {
                    val bPaint = Paint().apply { color = Color.rgb(37, 99, 235); style = Paint.Style.STROKE; strokeWidth = 1.4f }
                    c.drawRect(18f, 18f, pageWidth - 18f, pageHeight - 18f, bPaint)
                }
                val chromePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 116, 139); textSize = 9f }
                if (doc.pageSetup.headerText.isNotBlank()) {
                    c.drawText(doc.pageSetup.headerText, marginX, 34f, chromePaint)
                    val hr = Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 0.6f }
                    c.drawLine(marginX, 40f, pageWidth - marginX, 40f, hr)
                }
                if (doc.pageSetup.footerText.isNotBlank()) {
                    c.drawText(doc.pageSetup.footerText, marginX, pageHeight - 24f, chromePaint)
                }
                if (doc.pageSetup.showPageNumbers) {
                    val label = "Page $pNum"
                    c.drawText(label, pageWidth - marginX - chromePaint.measureText(label), pageHeight - 24f, chromePaint)
                }
                if (doc.pageSetup.watermarkText.isNotBlank()) {
                    val wm = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(26, 100, 116, 139)
                        textSize = 48f
                        typeface = Typeface.DEFAULT_BOLD
                        textAlign = Paint.Align.CENTER
                    }
                    c.save()
                    c.rotate(-32f, pageWidth / 2f, pageHeight / 2f)
                    c.drawText(doc.pageSetup.watermarkText.uppercase(), pageWidth / 2f, pageHeight / 2f, wm)
                    c.restore()
                }
            }

            fun nextPage() {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                drawChrome(page.canvas, pageNum)
                y = topStartY
            }

            drawChrome(page.canvas, pageNum)
            var numberedCounter = 0

            for (blk in doc.blocks) {
                if (blk.type == DocBlockType.NUMBERED) numberedCounter++ else numberedCounter = 0

                if (blk.type == DocBlockType.PAGE_BREAK) {
                    nextPage()
                    continue
                }
                if (blk.type == DocBlockType.DIVIDER) {
                    val linePaint = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 1.2f }
                    page.canvas.drawLine(marginX, y, pageWidth - marginX, y, linePaint)
                    y += 16f
                    continue
                }
                if (blk.type == DocBlockType.TABLE && (blk.tableRows.isNotEmpty() || blk.tableCells.isNotEmpty())) {
                    val rowsData = if (blk.tableCells.isNotEmpty()) {
                        blk.tableCells.map { row -> row.map { it.text } }
                    } else blk.tableRows
                    val cols = rowsData.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                    val colW = maxTextW / cols
                    val borderPaint = Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 0.7f }
                    val headerFill = Paint().apply { color = Color.rgb(219, 234, 254); style = Paint.Style.FILL }
                    val bandFill = Paint().apply { color = Color.rgb(248, 250, 252); style = Paint.Style.FILL }
                    val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42); textSize = 9.2f }
                    rowsData.forEachIndexed { rIdx, row ->
                        val richRow = blk.tableCells.getOrNull(rIdx)
                        val cellWrapped = (0 until cols).map { cIdx ->
                            val rawTxt = row.getOrElse(cIdx) { "" }
                            val availCellW = (colW - 8f).coerceAtLeast(24f)
                            val lines = mutableListOf<String>()
                            for (srcLine in rawTxt.split("\n")) {
                                val buf = StringBuilder()
                                for (w in srcLine.split(" ")) {
                                    val cand = if (buf.isEmpty()) w else "$buf $w"
                                    if (cellPaint.measureText(cand) > availCellW && buf.isNotEmpty()) {
                                        lines.add(buf.toString())
                                        buf.clear().append(w)
                                    } else buf.clear().append(cand)
                                }
                                lines.add(buf.toString())
                            }
                            lines.ifEmpty { listOf("") }
                        }
                        val maxLines = cellWrapped.maxOf { it.size }.coerceIn(1, 12)
                        val rowH = (maxLines * 12.2f + 9f).coerceAtLeast(22f)
                        if (y + rowH > pageHeight - 48f) nextPage()
                        for (cIdx in 0 until cols) {
                            val left = marginX + cIdx * colW
                            val rc = richRow?.getOrNull(cIdx)
                            val customBg = rc?.bgColorHex?.takeIf { it.isNotBlank() }?.let { parseCanvasColor(it, Color.TRANSPARENT) }
                            when {
                                customBg != null && customBg != Color.TRANSPARENT -> page.canvas.drawRect(left, y, left + colW, y + rowH, Paint().apply { color = customBg; style = Paint.Style.FILL })
                                rIdx == 0 && blk.tableHeaderStyled -> page.canvas.drawRect(left, y, left + colW, y + rowH, headerFill)
                                blk.tableBandedRows && rIdx % 2 == 1 -> page.canvas.drawRect(left, y, left + colW, y + rowH, bandFill)
                            }
                            page.canvas.drawRect(left, y, left + colW, y + rowH, borderPaint)
                            cellPaint.typeface = if ((rIdx == 0 && blk.tableHeaderStyled) || rc?.bold == true) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                            cellPaint.color = parseCanvasColor(rc?.textColorHex, Color.rgb(15, 23, 42))
                            cellWrapped[cIdx].forEachIndexed { li, lText ->
                                page.canvas.drawText(lText, left + 4f, y + 13f + li * 12.2f, cellPaint)
                            }
                        }
                        y += rowH
                    }
                    y += 12f
                    continue
                }

                val indentPx = blk.style.indentLevel * 18f
                val blockLeft = marginX + indentPx
                val blockW = (maxTextW - indentPx).coerceAtLeast(120f)

                val baseFamily = when (blk.style.fontFamily) {
                    "Merriweather" -> Typeface.SERIF
                    "JetBrains" -> Typeface.MONOSPACE
                    else -> Typeface.SANS_SERIF
                }
                val tfStyle = when {
                    (blk.style.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)) &&
                        (blk.style.italic || blk.type == DocBlockType.QUOTE) -> Typeface.BOLD_ITALIC
                    blk.style.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3) -> Typeface.BOLD
                    blk.style.italic || blk.type == DocBlockType.QUOTE || blk.type == DocBlockType.SUBTITLE -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = parseCanvasColor(blk.style.textColorHex, Color.rgb(15, 23, 42))
                    textSize = when (blk.type) {
                        DocBlockType.TITLE -> 21f
                        DocBlockType.SUBTITLE -> 13.5f
                        DocBlockType.HEADING_1 -> 16.5f
                        DocBlockType.HEADING_2 -> 14f
                        DocBlockType.HEADING_3 -> 12f
                        DocBlockType.FOOTNOTE -> 9.5f
                        DocBlockType.CODE_BLOCK -> 9.5f
                        else -> blk.style.fontSizeSp.coerceIn(9f, 24f) * 0.82f
                    }
                    typeface = Typeface.create(if (blk.type == DocBlockType.CODE_BLOCK) Typeface.MONOSPACE else baseFamily, tfStyle)
                    isUnderlineText = blk.style.underline
                    isStrikeThruText = blk.style.strikethrough
                }

                val prefix = when (blk.type) {
                    DocBlockType.BULLET -> "• "
                    DocBlockType.NUMBERED -> "$numberedCounter. "
                    DocBlockType.CHECKLIST -> if (blk.checked) "☑ " else "☐ "
                    else -> ""
                }
                val rawText = if (blk.style.allCaps) (prefix + blk.text).uppercase() else (prefix + blk.text)

                // Word-wrap respecting explicit newlines
                val wrappedLines = mutableListOf<String>()
                val innerPad = if (blk.type in listOf(DocBlockType.CALLOUT, DocBlockType.CODE_BLOCK, DocBlockType.EQUATION, DocBlockType.QUOTE, DocBlockType.TEXT_BOX) || blk.style.paragraphBorder) 10f else 0f
                val availW = (blockW - innerPad * 2f).coerceAtLeast(80f)
                for (paraLine in rawText.split("\n")) {
                    val words = paraLine.split(" ")
                    val lineBuf = StringBuilder()
                    for (word in words) {
                        val candidate = if (lineBuf.isEmpty()) word else "$lineBuf $word"
                        if (paint.measureText(candidate) > availW && lineBuf.isNotEmpty()) {
                            wrappedLines.add(lineBuf.toString())
                            lineBuf.clear().append(word)
                        } else {
                            lineBuf.clear().append(candidate)
                        }
                    }
                    wrappedLines.add(lineBuf.toString())
                }

                val lineStep = paint.textSize * blk.style.lineSpacing.coerceIn(1.1f, 2.2f)
                val totalBlockH = wrappedLines.size * lineStep + if (innerPad > 0f) 12f else 0f
                if (y + totalBlockH > pageHeight - 48f && totalBlockH < pageHeight - 120f) nextPage()

                // Optional shaded container for Callout, Code Block, Equation, Quote, Text Box, Highlight, Shading, or Paragraph Border
                val topBoxY = y - paint.textSize + 2f
                val bgPaintColor = when {
                    blk.style.highlightColorHex.isNotBlank() -> parseCanvasColor(blk.style.highlightColorHex, Color.rgb(254, 249, 195))
                    blk.style.paragraphShadingHex.isNotBlank() -> parseCanvasColor(blk.style.paragraphShadingHex, Color.rgb(241, 245, 249))
                    blk.type == DocBlockType.CALLOUT -> Color.rgb(239, 246, 255)
                    blk.type == DocBlockType.CODE_BLOCK -> Color.rgb(241, 245, 249)
                    blk.type == DocBlockType.EQUATION -> Color.rgb(248, 250, 252)
                    blk.type == DocBlockType.TOC -> Color.rgb(248, 250, 252)
                    blk.type == DocBlockType.TEXT_BOX -> Color.rgb(248, 250, 252)
                    else -> null
                }
                if (bgPaintColor != null) {
                    val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgPaintColor }
                    page.canvas.drawRoundRect(RectF(blockLeft, topBoxY, blockLeft + blockW, topBoxY + totalBlockH), 6f, 6f, bgP)
                }
                if (blk.type == DocBlockType.QUOTE || blk.type == DocBlockType.CALLOUT) {
                    val barP = Paint().apply { color = Color.rgb(37, 99, 235) }
                    page.canvas.drawRect(blockLeft, topBoxY, blockLeft + 3.5f, topBoxY + totalBlockH, barP)
                }
                if (blk.style.paragraphBorder || blk.type == DocBlockType.EQUATION || blk.type == DocBlockType.TEXT_BOX) {
                    val bdr = Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 0.8f }
                    page.canvas.drawRoundRect(RectF(blockLeft, topBoxY, blockLeft + blockW, topBoxY + totalBlockH), 6f, 6f, bdr)
                }
                if (blk.type == DocBlockType.SIGNATURE) {
                    val sigLine = Paint().apply { color = Color.rgb(71, 85, 105); strokeWidth = 0.9f }
                    page.canvas.drawLine(blockLeft, y - paint.textSize - 2f, blockLeft + 180f, y - paint.textSize - 2f, sigLine)
                }

                if (innerPad > 0f) y += 4f
                for (line in wrappedLines) {
                    if (y > pageHeight - 48f) nextPage()
                    val textW = paint.measureText(line)
                    val drawX = when (blk.style.align) {
                        HorizontalAlign.CENTER -> blockLeft + innerPad + ((availW - textW) / 2f).coerceAtLeast(0f)
                        HorizontalAlign.RIGHT -> blockLeft + innerPad + (availW - textW).coerceAtLeast(0f)
                        else -> blockLeft + innerPad
                    }
                    page.canvas.drawText(line, drawX, y, paint)
                    y += lineStep
                }
                y += blk.style.spaceAfterDp.coerceIn(2, 24) * 0.9f
            }
            pdf.finishPage(page)
            pdf.writeTo(output)
        } finally {
            pdf.close()
        }
    }

    // Convenience File overload for Excel -> PDF
    fun exportSheetPdf(workbook: SheetWorkbook, outFile: File) {
        FileOutputStream(outFile).use { exportSheetPdf(workbook, it) }
    }

    // Exports ALL worksheets in a SheetWorkbook to a clean multi-page landscape tabular PDF with dynamic bounds & styling
    fun exportSheetPdf(workbook: SheetWorkbook, output: java.io.OutputStream) {
        val pdf = PdfDocument()
        try {
            val pageW = 842
            val pageH = 595
            val margin = 28f
            var pageNum = 1

            workbook.sheets.forEachIndexed { sIdx, sheet ->
                val evaluated = FormulaEngine.evaluateWorksheet(workbook, sIdx)
                var maxRow = 5
                var maxCol = 5
                for (k in sheet.cells.keys) {
                    SpreadsheetUtils.parseCellKey(k)?.let { (r, c) ->
                        if (r > maxRow) maxRow = r
                        if (c > maxCol) maxCol = c
                    }
                }
                // Paginate all rows and columns without hard 120-row or 12-column truncation
                val totalCols = (maxCol + 1).coerceAtLeast(4)
                val totalRows = (maxRow + 1).coerceAtLeast(6)
                val rowsPerPage = 23
                val colsPerPage = 12

                var rStart = 0
                while (rStart < totalRows) {
                    val rEnd = (rStart + rowsPerPage).coerceAtMost(totalRows)
                    var cStart = 0
                    while (cStart < totalCols) {
                        val cEnd = (cStart + colsPerPage).coerceAtMost(totalCols)
                        val visibleCols = (cEnd - cStart).coerceAtLeast(1)
                        val colW = (pageW - margin * 2f) / visibleCols

                        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42); textSize = 14f; typeface = Typeface.DEFAULT_BOLD }
                        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 116, 139); textSize = 9f }
                        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42); textSize = 9f }
                        val gridPaint = Paint().apply { color = Color.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 0.65f }
                        val hdrFill = Paint().apply { color = Color.rgb(220, 252, 231); style = Paint.Style.FILL }

                        page.canvas.drawText(sheet.name, margin, 32f, titlePaint)
                        page.canvas.drawText("Sheet ${sIdx + 1} of ${workbook.sheets.size} • Page $pageNum", pageW - margin - 120f, 32f, subPaint)

                        // Column letter header strip (A, B, C...)
                        var y = 44f
                        for (c in cStart until cEnd) {
                            val left = margin + (c - cStart) * colW
                            page.canvas.drawRect(left, y, left + colW, y + 18f, hdrFill)
                            page.canvas.drawRect(left, y, left + colW, y + 18f, gridPaint)
                            cellPaint.typeface = Typeface.DEFAULT_BOLD
                            cellPaint.color = Color.rgb(6, 95, 70)
                            val colLbl = SpreadsheetUtils.colIndexToName(c)
                            page.canvas.drawText(colLbl, left + colW / 2f - 4f, y + 12.5f, cellPaint)
                        }
                        y += 18f

                        for (r in rStart until rEnd) {
                            for (c in cStart until cEnd) {
                                val left = margin + (c - cStart) * colW
                                val key = SpreadsheetUtils.toCellKey(r, c)
                                val cell = sheet.cells[key]
                                if (cell?.style?.bgColorHex?.isNotBlank() == true) {
                                    val bgP = Paint().apply { color = parseCanvasColor(cell.style.bgColorHex, Color.WHITE) }
                                    page.canvas.drawRect(left, y, left + colW, y + 21f, bgP)
                                }
                                page.canvas.drawRect(left, y, left + colW, y + 21f, gridPaint)
                                val evalVal = evaluated[key]
                                val display = evalVal?.let { SpreadsheetUtils.formatValue(it, cell?.style ?: CellStyle()) } ?: ""
                                // Respect explicit bold style instead of forcing row 0 bold
                                cellPaint.typeface = if (cell?.style?.bold == true) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                cellPaint.color = parseCanvasColor(cell?.style?.textColorHex, Color.rgb(15, 23, 42))
                                val maxChars = ((colW - 8f) / 5.2f).toInt().coerceAtLeast(4)
                                val clipped = display.take(maxChars)
                                val isNum = evalVal is EvalValue.Num
                                val drawX = if (cell?.style?.align == HorizontalAlign.RIGHT || (isNum && cell?.style?.align != HorizontalAlign.LEFT)) {
                                    (left + colW - 4f - cellPaint.measureText(clipped)).coerceAtLeast(left + 4f)
                                } else left + 4f
                                page.canvas.drawText(clipped, drawX, y + 14f, cellPaint)
                            }
                            y += 21f
                        }

                        pdf.finishPage(page)
                        pageNum++
                        cStart = cEnd
                    }
                    rStart = rEnd
                }
            }
            pdf.writeTo(output)
        } finally {
            pdf.close()
        }
    }

    // Convenience File overload for PowerPoint -> PDF
    fun exportSlidesPdf(deck: SlideDeck, outFile: File) {
        FileOutputStream(outFile).use { exportSlidesPdf(deck, it) }
    }

    // Exports every visible slide in a SlideDeck to a crisp multi-page 16:9 / 4:3 PDF with shapes, text & slide numbers
    fun exportSlidesPdf(deck: SlideDeck, output: java.io.OutputStream) {
        val pdf = PdfDocument()
        try {
            val theme = SlideThemes.byId(deck.themeId)
            val w = 800
            val h = if (deck.aspectRatio == SlideAspectRatio.STD_4_3) 600 else 450
            val exportSlides = deck.slides.filterNot { it.isHidden }.ifEmpty { deck.slides }
            exportSlides.forEachIndexed { idx, slide ->
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, idx + 1).create())
                val startCol = parseCanvasColor(slide.backgroundHex ?: theme.bgHex, Color.DKGRAY)
                val endCol = slide.backgroundEndHex?.let { parseCanvasColor(it, startCol) } ?: startCol
                val bgPaint = Paint().apply {
                    shader = android.graphics.LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        startCol, endCol, android.graphics.Shader.TileMode.CLAMP
                    )
                }
                page.canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

                for (el in slide.elements) {
                    val rect = RectF(el.x * w, el.y * h, (el.x + el.width) * w, (el.y + el.height) * h)
                    if (el.fillColorHex.isNotBlank()) {
                        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = parseCanvasColor(el.fillColorHex, Color.GRAY)
                            alpha = (el.opacity * 255).toInt().coerceIn(25, 255)
                        }
                        when (el.shapeKind) {
                            ShapeKind.OVAL -> page.canvas.drawOval(rect, fillP)
                            ShapeKind.RECTANGLE -> page.canvas.drawRect(rect, fillP)
                            else -> page.canvas.drawRoundRect(rect, 12f, 12f, fillP)
                        }
                    }
                    if (el.borderColorHex.isNotBlank()) {
                        val bdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = parseCanvasColor(el.borderColorHex, Color.WHITE)
                            style = Paint.Style.STROKE
                            strokeWidth = 2f
                        }
                        page.canvas.drawRoundRect(rect, 12f, 12f, bdrP)
                    }
                    if (el.kind == SlideElementKind.TABLE && el.tableRows.isNotEmpty()) {
                        val cols = el.tableRows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                        val rows = el.tableRows.size.coerceAtLeast(1)
                        val cw = rect.width() / cols
                        val rh = (rect.height() / rows).coerceAtLeast(24f)
                        val bdrP = Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 1f }
                        val hFill = Paint().apply { color = Color.argb(60, 37, 99, 235); style = Paint.Style.FILL }
                        val cTextP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = parseCanvasColor(el.textColorHex, Color.rgb(15, 23, 42))
                            textSize = 11.5f
                        }
                        el.tableRows.forEachIndexed { rIdx, row ->
                            val ry = rect.top + rIdx * rh
                            for (cIdx in 0 until cols) {
                                val cx = rect.left + cIdx * cw
                                if (rIdx == 0) page.canvas.drawRect(cx, ry, cx + cw, ry + rh, hFill)
                                page.canvas.drawRect(cx, ry, cx + cw, ry + rh, bdrP)
                                cTextP.typeface = if (rIdx == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                val cellTxt = row.getOrElse(cIdx) { "" }
                                val maxChars = ((cw - 10f) / 6f).toInt().coerceAtLeast(3)
                                page.canvas.drawText(cellTxt.take(maxChars), cx + 5f, ry + rh * 0.62f, cTextP)
                            }
                        }
                    } else if (el.text.isNotBlank()) {
                        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = parseCanvasColor(el.textColorHex, Color.WHITE)
                            textSize = el.fontSizeSp * 1.12f
                            typeface = when {
                                el.bold && el.italic -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
                                el.bold -> Typeface.DEFAULT_BOLD
                                el.italic -> Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
                                else -> Typeface.DEFAULT
                            }
                        }
                        val availW = (rect.width() - 20f).coerceAtLeast(60f)
                        val wrapped = mutableListOf<String>()
                        for (srcLine in el.text.split("\n")) {
                            val buf = StringBuilder()
                            for (word in srcLine.split(" ")) {
                                val cand = if (buf.isEmpty()) word else "$buf $word"
                                if (txtP.measureText(cand) > availW && buf.isNotEmpty()) {
                                    wrapped.add(buf.toString())
                                    buf.clear().append(word)
                                } else buf.clear().append(cand)
                            }
                            wrapped.add(buf.toString())
                        }
                        var ty = rect.top + txtP.textSize + 8f
                        for (line in wrapped) {
                            if (ty > rect.bottom + txtP.textSize) break
                            val tw = txtP.measureText(line)
                            val tx = when (el.align) {
                                HorizontalAlign.CENTER -> rect.left + ((rect.width() - tw) / 2f).coerceAtLeast(8f)
                                HorizontalAlign.RIGHT -> (rect.right - tw - 10f).coerceAtLeast(rect.left + 8f)
                                else -> rect.left + 12f
                            }
                            page.canvas.drawText(line, tx, ty, txtP)
                            ty += txtP.textSize * 1.32f
                        }
                    }
                }
                val isDarkSlide = (0.299 * Color.red(startCol) + 0.587 * Color.green(startCol) + 0.114 * Color.blue(startCol)) < 135.0
                val chromeColor = if (isDarkSlide) Color.argb(190, 241, 245, 249) else Color.argb(175, 51, 65, 85)
                if (deck.footerText.isNotBlank()) {
                    val ftrP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chromeColor; textSize = 10.5f }
                    page.canvas.drawText(deck.footerText, 24f, h - 16f, ftrP)
                }
                if (slide.showSlideNumber) {
                    val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chromeColor; textSize = 11f }
                    val label = "${idx + 1} / ${exportSlides.size}"
                    page.canvas.drawText(label, w - 24f - numP.measureText(label), h - 16f, numP)
                }
                pdf.finishPage(page)
            }
            pdf.writeTo(output)
        } finally {
            pdf.close()
        }
    }
}

