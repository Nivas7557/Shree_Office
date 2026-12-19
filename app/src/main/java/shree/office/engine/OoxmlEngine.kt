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
        val bodyXml = StringBuilder()
        for (blk in doc.blocks) {
            when (blk.type) {
                DocBlockType.TABLE -> {
                    bodyXml.append("<w:tbl><w:tblPr><w:tblBorders>")
                    bodyXml.append("<w:top w:val=\"single\" w:sz=\"4\" w:color=\"CBD5E1\"/>")
                    bodyXml.append("<w:bottom w:val=\"single\" w:sz=\"4\" w:color=\"CBD5E1\"/>")
                    bodyXml.append("<w:left w:val=\"single\" w:sz=\"4\" w:color=\"CBD5E1\"/>")
                    bodyXml.append("<w:right w:val=\"single\" w:sz=\"4\" w:color=\"CBD5E1\"/>")
                    bodyXml.append("<w:insideH w:val=\"single\" w:sz=\"4\" w:color=\"CBD5E1\"/>")
                    bodyXml.append("<w:insideV w:val=\"single\" w:sz=\"4\" w:color=\"CBD5E1\"/>")
                    bodyXml.append("</w:tblBorders></w:tblPr>")
                    blk.tableRows.forEachIndexed { rIdx, row ->
                        bodyXml.append("<w:tr>")
                        for (cellText in row) {
                            val boldTag = if (rIdx == 0 && blk.tableHeaderStyled) "<w:b/>" else ""
                            bodyXml.append("<w:tc><w:p><w:r><w:rPr>$boldTag</w:rPr><w:t xml:space=\"preserve\">${xmlEscape(cellText)}</w:t></w:r></w:p></w:tc>")
                        }
                        bodyXml.append("</w:tr>")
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
                        DocBlockType.BULLET -> "• "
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
                    val halfPts = (blk.style.fontSizeSp * 2).toInt().coerceIn(16, 144)
                    val colorClean = blk.style.textColorHex.removePrefix("#").takeIf { it.length == 6 }
                    bodyXml.append("<w:p><w:pPr><w:jc w:val=\"$jc\"/></w:pPr><w:r><w:rPr>")
                    if (blk.style.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)) {
                        bodyXml.append("<w:b/>")
                    }
                    if (blk.style.italic || blk.type == DocBlockType.QUOTE) bodyXml.append("<w:i/>")
                    if (blk.style.underline) bodyXml.append("<w:u w:val=\"single\"/>")
                    if (blk.style.strikethrough) bodyXml.append("<w:strike/>")
                    bodyXml.append("<w:sz w:val=\"$halfPts\"/>")
                    if (colorClean != null) bodyXml.append("<w:color w:val=\"$colorClean\"/>")
                    bodyXml.append("</w:rPr><w:t xml:space=\"preserve\">${xmlEscape(prefix + blk.text + suffix)}</w:t></w:r></w:p>")
                }
            }
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>$bodyXml<w:sectPr/></w:body>
</w:document>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", contentTypes)
            writeZipEntry(zos, "_rels/.rels", rels)
            writeZipEntry(zos, "word/document.xml", documentXml)
        }
    }

    // Imports an external .docx ZIP archive by parsing word/document.xml paragraphs and tables
    fun importDocx(input: InputStream): DocDocument {
        var docXmlBytes: ByteArray? = null
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                    docXmlBytes = zis.readBytes()
                    break
                }
                entry = zis.nextEntry
            }
        }
        val bytes = docXmlBytes ?: return DocDocument()
        val blocks = mutableListOf<DocBlock>()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var currentPara = StringBuilder()
        var isBold = false
        var isItalic = false
        var inParagraph = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfter(':')
                    when (local) {
                        "p" -> { inParagraph = true; currentPara = StringBuilder(); isBold = false; isItalic = false }
                        "b" -> if (inParagraph) isBold = true
                        "i" -> if (inParagraph) isItalic = true
                        "t" -> if (inParagraph) currentPara.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.substringAfter(':') == "p" && inParagraph) {
                        val txt = currentPara.toString()
                        if (txt.isNotBlank()) {
                            blocks.add(
                                DocBlock(
                                    type = if (isBold && txt.length < 65) DocBlockType.HEADING_2 else DocBlockType.PARAGRAPH,
                                    text = txt,
                                    style = TextFormatStyle(bold = isBold, italic = isItalic)
                                )
                            )
                        }
                        inParagraph = false
                    }
                }
            }
            event = parser.next()
        }
        return DocDocument(blocks = if (blocks.isEmpty()) listOf(DocBlock()) else blocks)
    }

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

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  $sheetsOverride
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>$wbSheetsXml</sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  $wbRelsXml
</Relationships>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", contentTypes)
            writeZipEntry(zos, "_rels/.rels", rootRels)
            writeZipEntry(zos, "xl/workbook.xml", workbookXml)
            writeZipEntry(zos, "xl/_rels/workbook.xml.rels", workbookRels)

            workbook.sheets.forEachIndexed { sIdx, sheet ->
                val evaluated = FormulaEngine.evaluateWorksheet(workbook, sIdx)
                val rowsGrouped = sheet.cells.entries
                    .mapNotNull { (k, v) -> SpreadsheetUtils.parseCellKey(k)?.let { Triple(it.first, it.second, k to v) } }
                    .groupBy { it.first }
                    .toSortedMap()

                val sheetData = StringBuilder()
                for ((rowIdx, items) in rowsGrouped) {
                    sheetData.append("<row r=\"${rowIdx + 1}\">")
                    for ((_, _, pair) in items.sortedBy { it.second }) {
                        val (key, cell) = pair
                        val raw = cell.rawValue.trim()
                        val eval = evaluated[key] ?: EvalValue.Empty
                        if (raw.startsWith("=")) {
                            val vTag = if (eval is EvalValue.Num) "<v>${eval.value}</v>" else ""
                            sheetData.append("<c r=\"$key\"><f>${xmlEscape(raw.substring(1))}</f>$vTag</c>")
                        } else if (raw.toDoubleOrNull() != null) {
                            sheetData.append("<c r=\"$key\"><v>$raw</v></c>")
                        } else if (raw.isNotEmpty()) {
                            sheetData.append("<c r=\"$key\" t=\"inlineStr\"><is><t>${xmlEscape(raw)}</t></is></c>")
                        }
                    }
                    sheetData.append("</row>")
                }
                val sheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>$sheetData</sheetData>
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

    // Imports a CSV text stream into a SheetWorkbook
    fun importCsv(input: InputStream, sheetName: String = "Imported"): SheetWorkbook {
        val text = input.bufferedReader().readText()
        val cells = mutableMapOf<String, SheetCell>()
        text.lines().forEachIndexed { rIdx, line ->
            if (line.isBlank()) return@forEachIndexed
            val parts = parseCsvLine(line)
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

    // Parses one CSV line while respecting quoted values containing commas
    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"'); i++
                    } else inQuotes = !inQuotes
                }
                ch == ',' && !inQuotes -> { out.add(cur.toString()); cur.clear() }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }

    // Imports an external .xlsx ZIP archive (sharedStrings + worksheet XML cells and formulas)
    fun importXlsx(input: InputStream): SheetWorkbook {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.endsWith(".xml", ignoreCase = true)) {
                    entries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        // Parse sharedStrings.xml if present
        val sharedStrings = mutableListOf<String>()
        entries["xl/sharedStrings.xml"]?.let { bytes ->
            val p = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(ByteArrayInputStream(bytes), "UTF-8") }
            var ev = p.eventType
            val sb = StringBuilder()
            var inSi = false
            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> {
                        when (p.name.substringAfter(':')) {
                            "si" -> { inSi = true; sb.clear() }
                            "t" -> if (inSi) sb.append(p.nextText())
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (p.name.substringAfter(':') == "si" && inSi) {
                            sharedStrings.add(sb.toString()); inSi = false
                        }
                    }
                }
                ev = p.next()
            }
        }
        // Parse each worksheet XML
        val sheetEntries = entries.filterKeys { it.startsWith("xl/worksheets/sheet") }.toSortedMap()
        val worksheets = mutableListOf<Worksheet>()
        sheetEntries.entries.forEachIndexed { idx, (_, bytes) ->
            val cells = mutableMapOf<String, SheetCell>()
            val p = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(ByteArrayInputStream(bytes), "UTF-8") }
            var ev = p.eventType
            var curRef = ""
            var curType = ""
            var curFormula: String? = null
            var curVal: String? = null
            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> {
                        when (p.name.substringAfter(':')) {
                            "c" -> {
                                curRef = p.getAttributeValue(null, "r") ?: ""
                                curType = p.getAttributeValue(null, "t") ?: ""
                                curFormula = null
                                curVal = null
                            }
                            "f" -> curFormula = p.nextText()
                            "v", "t" -> curVal = p.nextText()
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (p.name.substringAfter(':') == "c" && curRef.isNotEmpty()) {
                            val raw = when {
                                !curFormula.isNullOrBlank() -> "=$curFormula"
                                curType == "s" -> curVal?.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                                else -> curVal ?: ""
                            }
                            if (raw.isNotEmpty()) cells[curRef] = SheetCell(rawValue = raw)
                            curRef = ""
                        }
                    }
                }
                ev = p.next()
            }
            worksheets.add(Worksheet(name = "Sheet${idx + 1}", cells = cells))
        }
        return SheetWorkbook(sheets = if (worksheets.isEmpty()) listOf(Worksheet()) else worksheets)
    }

    // ========================================================================
    // 3. REAL .PPTX EXPORT & IMPORT
    // ========================================================================

    // Exports a SlideDeck into a valid Microsoft PowerPoint OOXML (.pptx) ZIP archive
    fun exportPptx(deck: SlideDeck, outFile: File) {
        val slideOverrides = StringBuilder()
        val sldIdLst = StringBuilder()
        val presRels = StringBuilder()

        deck.slides.forEachIndexed { idx, _ ->
            val num = idx + 1
            slideOverrides.append("""<Override PartName="/ppt/slides/slide$num.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
            sldIdLst.append("""<p:sldId id="${256 + idx}" r:id="rId$num"/>""")
            presRels.append("""<Relationship Id="rId$num" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$num.xml"/>""")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  $slideOverrides
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        val presentationXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldIdLst>$sldIdLst</p:sldIdLst>
  <p:sldSz cx="12192000" cy="6858000"/>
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

            deck.slides.forEachIndexed { idx, slide ->
                val shapes = StringBuilder()
                slide.elements.forEachIndexed { eIdx, el ->
                    val xEmu = (el.x * 12192000).toLong()
                    val yEmu = (el.y * 6858000).toLong()
                    val cxEmu = (el.width * 12192000).toLong().coerceAtLeast(500000)
                    val cyEmu = (el.height * 6858000).toLong().coerceAtLeast(300000)
                    val fontSz = (el.fontSizeSp * 100).toInt().coerceIn(800, 7200)
                    shapes.append(
                        """<p:sp><p:nvSpPr><p:cNvPr id="${eIdx + 2}" name="El${eIdx + 1}"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
                        <p:spPr><a:xfrm><a:off x="$xEmu" y="$yEmu"/><a:ext cx="$cxEmu" cy="$cyEmu"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
                        <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:rPr sz="$fontSz" b="${if (el.bold) 1 else 0}"/><a:t>${xmlEscape(el.text)}</a:t></a:r></a:p></p:txBody></p:sp>"""
                    )
                }
                val slideXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/>$shapes</p:spTree></p:cSld>
</p:sld>"""
                writeZipEntry(zos, "ppt/slides/slide${idx + 1}.xml", slideXml)
            }
        }
    }

    // Imports an external .pptx ZIP archive by parsing text elements from ppt/slides/slide*.xml
    fun importPptx(input: InputStream): SlideDeck {
        val slideEntries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.startsWith("ppt/slides/slide") && entry.name.endsWith(".xml")) {
                    slideEntries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        val slides = slideEntries.toSortedMap().values.map { bytes ->
            val texts = mutableListOf<String>()
            val p = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(ByteArrayInputStream(bytes), "UTF-8") }
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && p.name.substringAfter(':') == "t") {
                    val t = p.nextText().trim()
                    if (t.isNotEmpty()) texts.add(t)
                }
                ev = p.next()
            }
            val elements = texts.take(6).mapIndexed { idx, txt ->
                SlideElement(
                    kind = SlideElementKind.TEXT,
                    x = 0.08f,
                    y = (0.10f + idx * 0.14f).coerceAtMost(0.80f),
                    width = 0.84f,
                    height = 0.13f,
                    text = txt,
                    fontSizeSp = if (idx == 0) 24f else 14f,
                    bold = idx == 0,
                    textColorHex = "#F8FAFC"
                )
            }
            SlidePage(layout = SlideLayout.TITLE_CONTENT, elements = elements)
        }
        return SlideDeck(slides = if (slides.isEmpty()) listOf(SlidePage()) else slides)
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
            val marginX = (doc.pageSetup.margin.dpValue * 1.9f).coerceIn(24f, 80f)
            val maxTextW = pageWidth - marginX * 2f
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var y = 62f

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
                y = 62f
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
                if (blk.type == DocBlockType.TABLE && blk.tableRows.isNotEmpty()) {
                    val cols = blk.tableRows.maxOf { it.size }.coerceAtLeast(1)
                    val colW = maxTextW / cols
                    val borderPaint = Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 0.7f }
                    val headerFill = Paint().apply { color = Color.rgb(219, 234, 254); style = Paint.Style.FILL }
                    val bandFill = Paint().apply { color = Color.rgb(248, 250, 252); style = Paint.Style.FILL }
                    val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42); textSize = 9.5f }
                    blk.tableRows.forEachIndexed { rIdx, row ->
                        if (y + 24f > pageHeight - 48f) nextPage()
                        cellPaint.typeface = if (rIdx == 0 && blk.tableHeaderStyled) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                        for (cIdx in 0 until cols) {
                            val left = marginX + cIdx * colW
                            if (rIdx == 0 && blk.tableHeaderStyled) {
                                page.canvas.drawRect(left, y, left + colW, y + 22f, headerFill)
                            } else if (blk.tableBandedRows && rIdx % 2 == 1) {
                                page.canvas.drawRect(left, y, left + colW, y + 22f, bandFill)
                            }
                            page.canvas.drawRect(left, y, left + colW, y + 22f, borderPaint)
                            val txt = row.getOrElse(cIdx) { "" }
                            val maxChars = ((colW - 8f) / 5.4f).toInt().coerceAtLeast(4)
                            page.canvas.drawText(txt.take(maxChars), left + 4f, y + 14.5f, cellPaint)
                        }
                        y += 22f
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
                val innerPad = if (blk.type in listOf(DocBlockType.CALLOUT, DocBlockType.CODE_BLOCK, DocBlockType.EQUATION, DocBlockType.QUOTE) || blk.style.paragraphBorder) 10f else 0f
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

                // Optional shaded container for Callout, Code Block, Equation, Quote, Highlight, or Paragraph Border
                val topBoxY = y - paint.textSize + 2f
                val bgPaintColor = when {
                    blk.style.highlightColorHex.isNotBlank() -> parseCanvasColor(blk.style.highlightColorHex, Color.rgb(254, 249, 195))
                    blk.type == DocBlockType.CALLOUT -> Color.rgb(239, 246, 255)
                    blk.type == DocBlockType.CODE_BLOCK -> Color.rgb(241, 245, 249)
                    blk.type == DocBlockType.EQUATION -> Color.rgb(248, 250, 252)
                    blk.type == DocBlockType.TOC -> Color.rgb(248, 250, 252)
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
                if (blk.style.paragraphBorder || blk.type == DocBlockType.EQUATION) {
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
                val totalCols = (maxCol + 1).coerceIn(4, 12)
                val totalRows = (maxRow + 1).coerceIn(6, 120)
                val rowsPerPage = 23
                val colW = (pageW - margin * 2f) / totalCols

                var rStart = 0
                while (rStart < totalRows) {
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
                    for (c in 0 until totalCols) {
                        val left = margin + c * colW
                        page.canvas.drawRect(left, y, left + colW, y + 18f, hdrFill)
                        page.canvas.drawRect(left, y, left + colW, y + 18f, gridPaint)
                        cellPaint.typeface = Typeface.DEFAULT_BOLD
                        cellPaint.color = Color.rgb(6, 95, 70)
                        val colLbl = SpreadsheetUtils.colIndexToName(c)
                        page.canvas.drawText(colLbl, left + colW / 2f - 4f, y + 12.5f, cellPaint)
                    }
                    y += 18f

                    val rEnd = (rStart + rowsPerPage).coerceAtMost(totalRows)
                    for (r in rStart until rEnd) {
                        for (c in 0 until totalCols) {
                            val left = margin + c * colW
                            val key = SpreadsheetUtils.toCellKey(r, c)
                            val cell = sheet.cells[key]
                            if (cell?.style?.bgColorHex?.isNotBlank() == true) {
                                val bgP = Paint().apply { color = parseCanvasColor(cell.style.bgColorHex, Color.WHITE) }
                                page.canvas.drawRect(left, y, left + colW, y + 21f, bgP)
                            }
                            page.canvas.drawRect(left, y, left + colW, y + 21f, gridPaint)
                            val evalVal = evaluated[key]
                            val display = evalVal?.let { SpreadsheetUtils.formatValue(it, cell?.style ?: CellStyle()) } ?: ""
                            cellPaint.typeface = if (cell?.style?.bold == true || r == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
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
                    if (el.text.isNotBlank()) {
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
                        var ty = rect.top + txtP.textSize + 8f
                        for (line in el.text.split("\n")) {
                            val tw = txtP.measureText(line)
                            val tx = when (el.align) {
                                HorizontalAlign.CENTER -> rect.left + ((rect.width() - tw) / 2f).coerceAtLeast(8f)
                                HorizontalAlign.RIGHT -> (rect.right - tw - 10f).coerceAtLeast(rect.left + 8f)
                                else -> rect.left + 12f
                            }
                            page.canvas.drawText(line, tx, ty, txtP)
                            ty += txtP.textSize * 1.35f
                        }
                    }
                }
                if (slide.showSlideNumber) {
                    val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = parseCanvasColor(theme.bodyHex, Color.LTGRAY)
                        textSize = 11f
                    }
                    page.canvas.drawText("${idx + 1} / ${exportSlides.size}", w - 48f, h - 16f, numP)
                }
                pdf.finishPage(page)
            }
            pdf.writeTo(output)
        } finally {
            pdf.close()
        }
    }
}

