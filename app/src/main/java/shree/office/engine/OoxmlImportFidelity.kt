package shree.office.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.yield
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import shree.office.model.*
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.math.roundToInt

// Progressive chunk emitted during lazy spreadsheet load / Room chunked background streaming
data class SheetLoadChunk(
    val workbook: SheetWorkbook,
    val isComplete: Boolean,
    val loadedCells: Int,
    val isInitialChunk: Boolean = false
)

// High-fidelity offline OOXML importer for .docx and .xlsx archives.
// Preserves exact run-level formatting (InlineSpan), paragraph spacing/indents/tabs/alignment,
// styles.xml inheritance, numbering.xml lists, page geometry/margins, workbook sheet order/names,
// theme/tint colors, borders, alignments, and rich sharedStrings.
internal object OoxmlImportFidelity {

    private val parserFactory = ThreadLocal.withInitial { XmlPullParserFactory.newInstance() }

    private fun newParser(bytes: ByteArray): XmlPullParser =
        (parserFactory.get() ?: XmlPullParserFactory.newInstance()).newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }

    // Zero-allocation local XML tag name (avoids substringAfter allocation when no namespace prefix is present)
    private fun localName(rawName: String): String {
        val colon = rawName.indexOf(':')
        return if (colon < 0) rawName else rawName.substring(colon + 1)
    }

    // Zero-allocation A1-style cell coordinate parser writing (row, col) into out[0], out[1] with overflow guards
    private fun parseCellRowCol(ref: String, out: IntArray): Boolean {
        val len = ref.length
        if (len == 0 || len > 16) return false
        var i = 0
        var col = 0
        while (i < len) {
            val ch = ref[i]
            val uc = when {
                ch in 'A'..'Z' -> ch
                ch in 'a'..'z' -> ch - 32
                else -> break
            }
            col = col * 26 + (uc - 'A' + 1)
            if (col > 16_384) return false
            i++
        }
        if (i == 0 || i >= len) return false
        var row = 0
        while (i < len) {
            val ch = ref[i]
            if (ch !in '0'..'9') return false
            row = row * 10 + (ch - '0')
            if (row > 1_048_576) return false
            i++
        }
        if (row <= 0 || col <= 0) return false
        out[0] = row - 1
        out[1] = col - 1
        return true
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

    // ========================================================================
    // 1. .DOCX IMPORT (DELEGATED TO CLEAN ECMA-376 DocxModelImporter)
    // ========================================================================

    internal fun cleanWordText(raw: String): String = DocxThemeAndStyles.cleanWordText(raw)

    internal fun mapWordSymbolGlyph(charHex: String?): String = DocxThemeAndStyles.mapWordSymbolGlyph(charHex)

    internal fun isDecorativeTextureText(text: String): Boolean = DocxThemeAndStyles.isDecorativeTextureText(text)

    fun importDocx(input: InputStream, mediaCacheDir: java.io.File? = null): DocDocument =
        DocxModelImporter.importDocx(input, mediaCacheDir)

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

    // Streams .xlsx directly from disk via ZipFile (no full-archive InputStream buffering)
    fun importXlsx(file: File): SheetWorkbook {
        return try {
            val entries = mutableMapOf<String, ByteArray>()
            ZipFile(file).use { zip ->
                val enumEntries = zip.entries()
                while (enumEntries.hasMoreElements()) {
                    val ze = enumEntries.nextElement()
                    if (ze.isDirectory) continue
                    val nm = ze.name.replace('\\', '/')
                    if (nm.endsWith(".xml", ignoreCase = true) || nm.endsWith(".rels", ignoreCase = true)) {
                        zip.getInputStream(ze).use { ins -> entries[nm] = ins.readBytes() }
                    }
                }
            }
            parseXlsxFromEntries(entries)
        } catch (_: Exception) {
            // Fallback for rare archives missing a standard ZIP central directory
            file.inputStream().use { importXlsx(it) }
        }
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
        return parseXlsxFromEntries(entries)
    }

    fun importXlsxProgressive(
        file: File,
        initialCellBatch: Int = 350,
        chunkCellBatch: Int = 600
    ): Flow<SheetLoadChunk> = flow {
        val entries = mutableMapOf<String, ByteArray>()
        var zipOk = false
        try {
            ZipFile(file).use { zip ->
                val enumEntries = zip.entries()
                while (enumEntries.hasMoreElements()) {
                    val ze = enumEntries.nextElement()
                    if (ze.isDirectory) continue
                    val nm = ze.name.replace('\\', '/')
                    if (nm.endsWith(".xml", ignoreCase = true) || nm.endsWith(".rels", ignoreCase = true)) {
                        zip.getInputStream(ze).use { ins -> entries[nm] = ins.readBytes() }
                    }
                }
            }
            zipOk = true
        } catch (_: Exception) {
            zipOk = false
        }
        if (!zipOk) {
            file.inputStream().use { input ->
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
            }
        }

        val prep = prepareXlsxSharedState(entries)
        if (prep.orderedSheets.isEmpty()) {
            emit(SheetLoadChunk(SheetWorkbook(sheets = listOf(Worksheet())), isComplete = true, loadedCells = 0, isInitialChunk = true))
            return@flow
        }

        // Parse sheet 0 first so the active view opens immediately with its first rows + merges + widths
        val (firstName, firstPath) = prep.orderedSheets[0]
        val firstWs = entries[firstPath]?.let { parseSingleWorksheet(firstName, it, prep.sharedStrings, prep.parsedStyles) }
            ?: Worksheet(name = firstName)

        val siblingSkeletons = prep.orderedSheets.drop(1).map { (nm, _) -> Worksheet(name = nm) }
        val totalExpectedCellsQuick = firstWs.cells.size

        if (prep.orderedSheets.size == 1 && firstWs.cells.size <= initialCellBatch) {
            val wb = SheetWorkbook(sheets = listOf(firstWs))
            emit(SheetLoadChunk(wb, isComplete = true, loadedCells = firstWs.cells.size, isInitialChunk = true))
            return@flow
        }

        val sortedFirstEntries = firstWs.cells.entries
            .map { (k, v) ->
                val out = IntArray(2)
                val sortKey = if (parseCellRowCol(k, out)) ((out[0].toLong() shl 20) or (out[1].toLong() and 0xFFFFFL)) else Long.MAX_VALUE
                Triple(sortKey, k, v)
            }
            .sortedBy { it.first }

        val workingFirstCells = LinkedHashMap<String, SheetCell>(initialCellBatch.coerceAtMost(sortedFirstEntries.size.coerceAtLeast(16)))
        val firstLimit = minOf(initialCellBatch, sortedFirstEntries.size)
        for (i in 0 until firstLimit) {
            val (_, k, v) = sortedFirstEntries[i]
            workingFirstCells[k] = v
        }

        val hasMoreWork = firstLimit < sortedFirstEntries.size || siblingSkeletons.isNotEmpty()
        val initialSheetsList = ArrayList<Worksheet>(1 + siblingSkeletons.size).apply {
            add(firstWs.copy(cells = HashMap(workingFirstCells)))
            addAll(siblingSkeletons)
        }
        var currentWb = SheetWorkbook(sheets = initialSheetsList, activeSheetIndex = 0)
        emit(
            SheetLoadChunk(
                workbook = currentWb,
                isComplete = !hasMoreWork,
                loadedCells = workingFirstCells.size,
                isInitialChunk = true
            )
        )
        if (!hasMoreWork) return@flow
        yield()

        // Background chunking of remaining cells in sheet 0
        var cursor = firstLimit
        var loadedCount = workingFirstCells.size
        while (cursor < sortedFirstEntries.size) {
            val end = minOf(cursor + chunkCellBatch, sortedFirstEntries.size)
            for (i in cursor until end) {
                val (_, k, v) = sortedFirstEntries[i]
                workingFirstCells[k] = v
            }
            loadedCount += (end - cursor)
            cursor = end
            val moreChunksOrSheets = cursor < sortedFirstEntries.size || siblingSkeletons.isNotEmpty()
            val updatedList = currentWb.sheets.toMutableList().apply {
                set(0, firstWs.copy(cells = HashMap(workingFirstCells)))
            }
            currentWb = currentWb.copy(sheets = updatedList)
            emit(
                SheetLoadChunk(
                    workbook = currentWb,
                    isComplete = !moreChunksOrSheets,
                    loadedCells = loadedCount,
                    isInitialChunk = false
                )
            )
            if (moreChunksOrSheets) yield()
        }

        // Background parsing of sibling worksheets (only after visible active sheet is complete)
        for (idx in 1 until prep.orderedSheets.size) {
            val (sName, sPath) = prep.orderedSheets[idx]
            val parsedSibling = entries[sPath]?.let { parseSingleWorksheet(sName, it, prep.sharedStrings, prep.parsedStyles) }
                ?: Worksheet(name = sName)
            loadedCount += parsedSibling.cells.size
            val updatedList = currentWb.sheets.toMutableList().apply {
                val stableSibling = parsedSibling.copy(id = currentWb.sheets[idx].id)
                set(idx, stableSibling)
            }
            val isLast = idx == prep.orderedSheets.lastIndex
            currentWb = currentWb.copy(sheets = updatedList)
            emit(
                SheetLoadChunk(
                    workbook = currentWb,
                    isComplete = isLast,
                    loadedCells = loadedCount,
                    isInitialChunk = false
                )
            )
            if (!isLast) yield()
        }
    }.flowOn(Dispatchers.IO)

    private class PreparedXlsxState(
        val orderedSheets: List<Pair<String, String>>,
        val sharedStrings: List<String>,
        val parsedStyles: List<CellStyle>
    )

    private fun parseXlsxFromEntries(entries: Map<String, ByteArray>): SheetWorkbook {
        val prep = prepareXlsxSharedState(entries)
        val worksheets = mutableListOf<Worksheet>()
        prep.orderedSheets.forEach { (sheetName, zipPath) ->
            val bytes = entries[zipPath] ?: return@forEach
            worksheets.add(parseSingleWorksheet(sheetName, bytes, prep.sharedStrings, prep.parsedStyles))
        }
        return SheetWorkbook(sheets = if (worksheets.isEmpty()) listOf(Worksheet()) else worksheets)
    }

    private fun prepareXlsxSharedState(entries: Map<String, ByteArray>): PreparedXlsxState {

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
                    XmlPullParser.START_TAG -> when (localName(p.name)) {
                        "si" -> { inSi = true; sb.setLength(0) }
                        "rPh" -> inPhonetic = true
                        "t" -> if (inSi && !inPhonetic) sb.append(p.nextText())
                    }
                    XmlPullParser.END_TAG -> when (localName(p.name)) {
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

        return PreparedXlsxState(
            orderedSheets = orderedSheets,
            sharedStrings = sharedStrings,
            parsedStyles = parsedStyles
        )
    }

    // 5) Parse a single worksheet in TRUE tab order with exact names, merges, shared formulas, breaks & page setup
    private fun parseSingleWorksheet(
        sheetName: String,
        bytes: ByteArray,
        sharedStrings: List<String>,
        parsedStyles: List<CellStyle>
    ): Worksheet {
        val cells = HashMap<String, SheetCell>((bytes.size / 64).coerceIn(64, 65_536))
        val colWidths = mutableMapOf<Int, Float>()
        val rowHeights = mutableMapOf<Int, Float>()
        val hiddenRows = mutableSetOf<Int>()
        val hiddenCols = mutableSetOf<Int>()
        val merges = mutableListOf<CellMerge>()
        val manualRowBreaks = mutableSetOf<Int>()
        val manualColBreaks = mutableSetOf<Int>()
        val sharedMasters = mutableMapOf<Int, Triple<Int, Int, String>>()
        val coordBuf = IntArray(2)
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
                    XmlPullParser.START_TAG -> when (localName(p.name)) {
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
                            val minC = ((p.getAttributeValue(null, "min")?.toIntOrNull() ?: 1) - 1).coerceIn(0, 511)
                            val maxColR = ((p.getAttributeValue(null, "max")?.toIntOrNull() ?: (minC + 1)) - 1).coerceIn(minC, 511)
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
                            curRowIdx = ((p.getAttributeValue(null, "r")?.toIntOrNull() ?: (curRowIdx + 2)) - 1).coerceAtLeast(0)
                            if (curRowIdx < 20_000) {
                                val ht = p.getAttributeValue(null, "ht")?.toFloatOrNull()
                                if (ht != null) rowHeights[curRowIdx] = (ht * 1.33f).coerceIn(20f, 220f)
                                if (p.getAttributeValue(null, "hidden") == "1") hiddenRows.add(curRowIdx)
                                if (curRowIdx + 1 > maxR) maxR = curRowIdx + 1
                            }
                        }
                        "mergeCell" -> {
                            val parts = p.getAttributeValue(null, "ref").orEmpty().split(":")
                            if (parts.size == 2) {
                                val p1 = SpreadsheetUtils.parseCellKey(parts[0])
                                val p2 = SpreadsheetUtils.parseCellKey(parts[1])
                                if (p1 != null && p2 != null) {
                                    val r1 = minOf(p1.first, p2.first).coerceIn(0, 19_999)
                                    val r2 = maxOf(p1.first, p2.first).coerceIn(r1, 19_999)
                                    val c1 = minOf(p1.second, p2.second).coerceIn(0, 511)
                                    val c2 = maxOf(p1.second, p2.second).coerceIn(c1, 511)
                                    val rSpan = (r2 - r1 + 1).coerceIn(1, 2_000)
                                    val cSpan = (c2 - c1 + 1).coerceIn(1, 256)
                                    merges.add(CellMerge(r1, c1, rSpan, cSpan))
                                    if (r1 + rSpan > maxR) maxR = (r1 + rSpan).coerceAtMost(20_000)
                                    if (c1 + cSpan > maxC) maxC = (c1 + cSpan).coerceAtMost(512)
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
                            curStyleIdx = (p.getAttributeValue(null, "s")?.toIntOrNull() ?: 0).coerceAtLeast(0)
                            curFormula = null; curVal = null
                            if (parseCellRowCol(curRef, coordBuf)) {
                                curCellRow = coordBuf[0]; curCellCol = coordBuf[1]
                                if (curCellRow < 20_000 && curCellRow + 1 > maxR) maxR = curCellRow + 1
                                if (curCellCol < 512 && curCellCol + 1 > maxC) maxC = curCellCol + 1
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
                    XmlPullParser.END_TAG -> when (localName(p.name)) {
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

        return Worksheet(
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
