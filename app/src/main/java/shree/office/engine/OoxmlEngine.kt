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
    // 4. MULTI-PAGE PDF EXPORT (DOCS, SHEETS & SLIDES)
    // ========================================================================

    // Renders a Shree DocDocument across multiple A4 PDF pages with headers, footers, watermarks & tables
    fun exportDocPdf(doc: DocDocument, outFile: File) {
        val pdf = PdfDocument()
        val pageWidth = if (doc.pageSetup.isLandscape) 842 else 595
        val pageHeight = if (doc.pageSetup.isLandscape) 595 else 842
        val marginX = doc.pageSetup.margin.dpValue * 2f
        val maxTextW = pageWidth - marginX * 2f
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var y = 64f

        fun drawChrome(c: android.graphics.Canvas, pNum: Int) {
            val chromePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 9f }
            if (doc.pageSetup.headerText.isNotBlank()) {
                c.drawText(doc.pageSetup.headerText, marginX, 32f, chromePaint)
            }
            if (doc.pageSetup.footerText.isNotBlank()) {
                c.drawText(doc.pageSetup.footerText, marginX, pageHeight - 24f, chromePaint)
            }
            if (doc.pageSetup.showPageNumbers) {
                c.drawText("Page $pNum", pageWidth - marginX - 38f, pageHeight - 24f, chromePaint)
            }
            if (doc.pageSetup.watermarkText.isNotBlank()) {
                val wm = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(30, 100, 116, 139)
                    textSize = 48f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                c.save()
                c.rotate(-32f, pageWidth / 2f, pageHeight / 2f)
                c.drawText(doc.pageSetup.watermarkText, pageWidth / 2f, pageHeight / 2f, wm)
                c.restore()
            }
        }

        fun nextPage() {
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            drawChrome(page.canvas, pageNum)
            y = 64f
        }

        drawChrome(page.canvas, pageNum)

        for (blk in doc.blocks) {
            if (blk.type == DocBlockType.PAGE_BREAK) {
                nextPage()
                continue
            }
            if (blk.type == DocBlockType.DIVIDER) {
                val linePaint = Paint().apply { color = Color.LTGRAY; strokeWidth = 1.2f }
                page.canvas.drawLine(marginX, y, pageWidth - marginX, y, linePaint)
                y += 18f
                continue
            }
            if (blk.type == DocBlockType.TABLE && blk.tableRows.isNotEmpty()) {
                val cols = blk.tableRows.maxOf { it.size }.coerceAtLeast(1)
                val colW = maxTextW / cols
                val borderPaint = Paint().apply { color = Color.GRAY; style = Paint.Style.STROKE; strokeWidth = 0.8f }
                val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 10f }
                blk.tableRows.forEachIndexed { rIdx, row ->
                    if (y + 24f > pageHeight - 48f) nextPage()
                    cellPaint.typeface = if (rIdx == 0 && blk.tableHeaderStyled) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    for (cIdx in 0 until cols) {
                        val left = marginX + cIdx * colW
                        page.canvas.drawRect(left, y, left + colW, y + 22f, borderPaint)
                        val txt = row.getOrElse(cIdx) { "" }.take(22)
                        page.canvas.drawText(txt, left + 5f, y + 15f, cellPaint)
                    }
                    y += 22f
                }
                y += 12f
                continue
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = when (blk.type) {
                    DocBlockType.TITLE -> 20f
                    DocBlockType.HEADING_1 -> 16f
                    DocBlockType.HEADING_2 -> 14f
                    DocBlockType.HEADING_3 -> 12.5f
                    else -> blk.style.fontSizeSp.coerceIn(9f, 22f) * 0.85f
                }
                val tfStyle = when {
                    (blk.style.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2)) && blk.style.italic -> Typeface.BOLD_ITALIC
                    blk.style.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2) -> Typeface.BOLD
                    blk.style.italic || blk.type == DocBlockType.QUOTE -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
                typeface = Typeface.create(Typeface.DEFAULT, tfStyle)
            }
            val prefix = when (blk.type) {
                DocBlockType.BULLET -> "• "
                DocBlockType.CHECKLIST -> if (blk.checked) "[x] " else "[ ] "
                else -> ""
            }
            val words = (prefix + blk.text).split(" ")
            val lineBuf = StringBuilder()
            val lineStep = paint.textSize * blk.style.lineSpacing
            for (word in words) {
                val candidate = if (lineBuf.isEmpty()) word else "$lineBuf $word"
                if (paint.measureText(candidate) > maxTextW && lineBuf.isNotEmpty()) {
                    if (y > pageHeight - 48f) nextPage()
                    page.canvas.drawText(lineBuf.toString(), marginX, y, paint)
                    y += lineStep
                    lineBuf.clear().append(word)
                } else {
                    lineBuf.clear().append(candidate)
                }
            }
            if (lineBuf.isNotEmpty()) {
                if (y > pageHeight - 48f) nextPage()
                page.canvas.drawText(lineBuf.toString(), marginX, y, paint)
                y += lineStep + 6f
            }
        }
        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    // Exports a Spreadsheet active worksheet into a clean tabular PDF
    fun exportSheetPdf(workbook: SheetWorkbook, outFile: File) {
        val pdf = PdfDocument()
        val sIdx = workbook.activeSheetIndex.coerceIn(0, (workbook.sheets.size - 1).coerceAtLeast(0))
        val sheet = workbook.sheets.getOrNull(sIdx) ?: return
        val evaluated = FormulaEngine.evaluateWorksheet(workbook, sIdx)
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(842, 595, 1).create())
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 15f; typeface = Typeface.DEFAULT_BOLD }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 9.5f }
        val gridPaint = Paint().apply { color = Color.LTGRAY; style = Paint.Style.STROKE; strokeWidth = 0.7f }

        page.canvas.drawText(sheet.name, 32f, 36f, titlePaint)
        val cols = 8
        val colW = (842f - 64f) / cols
        var y = 52f
        for (r in 0 until 24) {
            for (c in 0 until cols) {
                val left = 32f + c * colW
                page.canvas.drawRect(left, y, left + colW, y + 20f, gridPaint)
                val key = SpreadsheetUtils.toCellKey(r, c)
                val cell = sheet.cells[key]
                val display = evaluated[key]?.let { SpreadsheetUtils.formatValue(it, cell?.style ?: CellStyle()) } ?: ""
                cellPaint.typeface = if (cell?.style?.bold == true) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                page.canvas.drawText(display.take(16), left + 4f, y + 13f, cellPaint)
            }
            y += 20f
        }
        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    // Exports every slide in a SlideDeck to a landscape 16:9 multi-page PDF
    fun exportSlidesPdf(deck: SlideDeck, outFile: File) {
        val pdf = PdfDocument()
        val theme = SlideThemes.byId(deck.themeId)
        val w = 800
        val h = 450
        deck.slides.forEachIndexed { idx, slide ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, idx + 1).create())
            val bgPaint = Paint().apply {
                color = try { Color.parseColor(slide.backgroundHex ?: theme.bgHex) } catch (_: Exception) { Color.DKGRAY }
            }
            page.canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
            for (el in slide.elements) {
                val rect = RectF(el.x * w, el.y * h, (el.x + el.width) * w, (el.y + el.height) * h)
                if (el.fillColorHex.isNotBlank()) {
                    val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = try { Color.parseColor(el.fillColorHex) } catch (_: Exception) { Color.GRAY }
                    }
                    page.canvas.drawRoundRect(rect, 12f, 12f, fillP)
                }
                if (el.text.isNotBlank()) {
                    val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = try { Color.parseColor(el.textColorHex) } catch (_: Exception) { Color.WHITE }
                        textSize = el.fontSizeSp * 1.15f
                        typeface = if (el.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    }
                    var ty = rect.top + txtP.textSize + 8f
                    for (line in el.text.split("\n")) {
                        page.canvas.drawText(line, rect.left + 12f, ty, txtP)
                        ty += txtP.textSize * 1.35f
                    }
                }
            }
            pdf.finishPage(page)
        }
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }
}
