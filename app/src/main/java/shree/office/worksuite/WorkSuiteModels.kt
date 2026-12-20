package shree.office.worksuite

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

enum class WsSuiteApp(val label: String) {
    WRITER("Writer"),
    SLIDES("Slides"),
    SHEETS("Sheets")
}

enum class WsSheetsRibbonTab(val label: String) {
    FILE("File"),
    HOME("Home"),
    INSERT("Insert"),
    DRAW("Draw"),
    PAGE_LAYOUT("Page Layout"),
    FORMULAS("Formulas"),
    DATA("Data")
}

enum class WsWriterRibbonTab(val label: String) {
    FILE("File"),
    HOME("Home"),
    INSERT("Insert"),
    DRAW("Draw"),
    DESIGN("Design"),
    LAYOUT("Layout")
}

enum class WsSlidesRibbonTab(val label: String) {
    FILE("File"),
    HOME("Home"),
    INSERT("Insert"),
    DRAW("Draw"),
    DESIGN("Design"),
    TRANSITIONS("Transitions"),
    SLIDE_SHOW("Slide Show")
}

enum class WsBackstageSection(val label: String) {
    HOME("Home"),
    NEW("New"),
    OPEN("Open"),
    SAVE("Save"),
    SAVE_AS("Save As"),
    EXPORT("Export"),
    CLOSE("Close")
}

enum class WsSheetViewMode {
    NORMAL,
    PAGE_LAYOUT,
    PAGE_BREAK
}

enum class WsHAlign { LEFT, CENTER, RIGHT }
enum class WsVAlign { TOP, MIDDLE, BOTTOM }

enum class WsDrawTool(val label: String) {
    SELECT("Select\nObjects"),
    PEN_BLUE("Pen\nBlue"),
    PEN_BLACK("Pen\nBlack"),
    PEN_RED("Pen\nRed"),
    HIGHLIGHTER("Highlighter"),
    ERASER("Eraser"),
    INK_TO_SHAPE("Ink to\nShape")
}

enum class WsPageOrder { DOWN_THEN_OVER, OVER_THEN_DOWN }

data class WsCellStyle(
    val fontFamily: String = "Calibri",
    val fontSize: Int = 11,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val hAlign: WsHAlign = WsHAlign.LEFT,
    val vAlign: WsVAlign = WsVAlign.MIDDLE,
    val wrapText: Boolean = false,
    val textColor: Color? = null,
    val fillColor: Color? = null,
    val borderAll: Boolean = false,
    val numberFormat: String = "General",
    val decimals: Int = 2,
    val indent: Int = 0
)

data class WsInkStroke(
    val color: Color,
    val widthPx: Float,
    val isHighlighter: Boolean,
    val points: List<Offset>
)

data class WsMergedRegion(
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int
) {
    fun contains(r: Int, c: Int): Boolean = r in startRow..endRow && c in startCol..endCol
    val isOrigin: (Int, Int) -> Boolean get() = { r, c -> r == startRow && c == startCol }
}

data class WsSheetData(
    val id: String,
    val name: String,
    val cells: Map<String, String> = emptyMap(),
    val styles: Map<String, WsCellStyle> = emptyMap(),
    val merged: List<WsMergedRegion> = emptyList(),
    val colWidthsDp: Map<Int, Float> = emptyMap(),
    val rowHeightsDp: Map<Int, Float> = emptyMap(),
    val showGridlines: Boolean = true,
    val showHeadings: Boolean = true,
    val hasFilter: Boolean = false,
    val strokes: List<WsInkStroke> = emptyList()
)

data class WsPageSetup(
    val marginPreset: String = "Normal",
    val leftIn: Float = 0.7f,
    val rightIn: Float = 0.7f,
    val topIn: Float = 0.75f,
    val bottomIn: Float = 0.75f,
    val headerIn: Float = 0.3f,
    val footerIn: Float = 0.3f,
    val pageOrder: WsPageOrder = WsPageOrder.DOWN_THEN_OVER,
    val orientation: String = "Portrait",
    val paperSize: String = "Letter",
    val themeName: String = "Craft",
    val printArea: String? = null,
    val pageBreaks: Set<Int> = emptySet()
)

data class WsRecentDoc(
    val id: String,
    val title: String,
    val suite: WsSuiteApp,
    val subtitle: String,
    val timestampLabel: String
)

data class WsWriterDoc(
    val title: String = "Document1",
    val body: String = ""
)

data class WsSlideItem(
    val title: String = "Click to add title",
    val subtitle: String = "Click to add subtitle",
    val accentHex: Long = 0xFFD24726
)

// Helper for column index -> Excel letter (0 -> A, 25 -> Z, 26 -> AA)
fun wsColLetter(col: Int): String {
    var n = col
    val sb = StringBuilder()
    while (n >= 0) {
        sb.append(('A'.code + (n % 26)).toChar())
        n = n / 26 - 1
    }
    return sb.reverse().toString()
}

fun wsCellKey(row: Int, col: Int): String = "${wsColLetter(col)}${row + 1}"

fun wsParseCellKey(key: String): Pair<Int, Int>? {
    val clean = key.trim().uppercase()
    var i = 0
    while (i < clean.length && clean[i] in 'A'..'Z') i++
    if (i == 0 || i >= clean.length) return null
    val letters = clean.substring(0, i)
    val rowNum = clean.substring(i).toIntOrNull() ?: return null
    var col = 0
    for (ch in letters) {
        col = col * 26 + (ch - 'A' + 1)
    }
    return (rowNum - 1).coerceAtLeast(0) to (col - 1).coerceAtLeast(0)
}

// Evaluates spreadsheet formulas cleanly using Shree Office's FormulaEngine
fun wsFormatDisplayValue(
    raw: String,
    style: WsCellStyle?,
    showFormulas: Boolean,
    sheetCells: Map<String, String>
): String {
    if (raw.isEmpty()) return ""
    if (showFormulas && raw.startsWith("=")) return raw

    val evaluated = if (raw.startsWith("=")) {
        try {
            val normalizedMap = mutableMapOf<String, String>()
            sheetCells.forEach { (k, v) -> normalizedMap[k.uppercase()] = v }
            evaluateSimpleFormula(raw, normalizedMap) ?: raw
        } catch (_: Exception) {
            "#VALUE!"
        }
    } else raw

    val num = evaluated.toDoubleOrNull() ?: return evaluated
    val fmt = style?.numberFormat ?: "General"
    val dec = (style?.decimals ?: 2).coerceIn(0, 6)
    return when (fmt) {
        "Currency", "Accounting" -> "$${"%,.${dec}f".format(num)}"
        "Percent" -> "${"%.${dec}f".format(num * 100)}%"
        "Comma" -> "%,.${dec}f".format(num)
        "Number" -> "%.${dec}f".format(num)
        "Integer" -> num.roundToInt().toString()
        else -> if (num % 1.0 == 0.0 && evaluated.contains('.') && raw.startsWith("=")) {
            num.toLong().toString()
        } else evaluated
    }
}

private fun evaluateSimpleFormula(formula: String, cells: Map<String, String>, depth: Int = 0): String? {
    if (depth > 8) return "#REF!"
    val expr = formula.removePrefix("=").trim()
    if (expr.isEmpty()) return ""
    val upper = expr.uppercase()

    // Range helper
    fun resolveRange(arg: String): List<Double> {
        val parts = arg.trim().split(":")
        if (parts.size == 2) {
            val s = wsParseCellKey(parts[0]) ?: return emptyList()
            val e = wsParseCellKey(parts[1]) ?: return emptyList()
            val out = mutableListOf<Double>()
            for (r in minOf(s.first, e.first)..maxOf(s.first, e.first)) {
                for (c in minOf(s.second, e.second)..maxOf(s.second, e.second)) {
                    val v = cells[wsCellKey(r, c)] ?: continue
                    val resolved = if (v.startsWith("=")) evaluateSimpleFormula(v, cells, depth + 1) else v
                    resolved?.toDoubleOrNull()?.let(out::add)
                }
            }
            return out
        }
        val literal = arg.trim().toDoubleOrNull()
        if (literal != null) return listOf(literal)
        val raw = cells[arg.trim().uppercase()] ?: return emptyList()
        val resolved = if (raw.startsWith("=")) evaluateSimpleFormula(raw, cells, depth + 1) else raw
        return listOfNotNull(resolved?.toDoubleOrNull())
    }

    fun matchFunc(name: String): String? {
        if (!upper.startsWith("$name(") || !upper.endsWith(")")) return null
        return expr.substring(name.length + 1, expr.length - 1)
    }

    matchFunc("SUM")?.let { inner ->
        val nums = inner.split(",").flatMap(::resolveRange)
        return formatCleanNum(nums.sum())
    }
    matchFunc("AVERAGE")?.let { inner ->
        val nums = inner.split(",").flatMap(::resolveRange)
        return if (nums.isEmpty()) "#DIV/0!" else formatCleanNum(nums.average())
    }
    matchFunc("AVG")?.let { inner ->
        val nums = inner.split(",").flatMap(::resolveRange)
        return if (nums.isEmpty()) "#DIV/0!" else formatCleanNum(nums.average())
    }
    matchFunc("COUNT")?.let { inner ->
        val nums = inner.split(",").flatMap(::resolveRange)
        return nums.size.toString()
    }
    matchFunc("MIN")?.let { inner ->
        val nums = inner.split(",").flatMap(::resolveRange)
        return if (nums.isEmpty()) "0" else formatCleanNum(nums.min())
    }
    matchFunc("MAX")?.let { inner ->
        val nums = inner.split(",").flatMap(::resolveRange)
        return if (nums.isEmpty()) "0" else formatCleanNum(nums.max())
    }
    matchFunc("ROUND")?.let { inner ->
        val parts = inner.split(",")
        val v = resolveRange(parts.getOrNull(0) ?: return "#VALUE!").firstOrNull() ?: return "#VALUE!"
        val d = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
        val factor = Math.pow(10.0, d.toDouble())
        return formatCleanNum((v * factor).roundToInt() / factor)
    }
    matchFunc("ABS")?.let { inner ->
        val v = resolveRange(inner).firstOrNull() ?: return "#VALUE!"
        return formatCleanNum(kotlin.math.abs(v))
    }
    matchFunc("SQRT")?.let { inner ->
        val v = resolveRange(inner).firstOrNull() ?: return "#VALUE!"
        return if (v < 0) "#NUM!" else formatCleanNum(kotlin.math.sqrt(v))
    }

    // Simple binary arithmetic with cell references (e.g. A1+B1, A2*2, 100/4)
    val tokenReplaced = Regex("[A-Za-z]+[0-9]+").replace(expr) { m ->
        val ref = cells[m.value.uppercase()] ?: "0"
        val res = if (ref.startsWith("=")) evaluateSimpleFormula(ref, cells, depth + 1) ?: "0" else ref
        res.toDoubleOrNull()?.toString() ?: "0"
    }
    return evalArithmetic(tokenReplaced)?.let(::formatCleanNum) ?: expr
}

private fun formatCleanNum(v: Double): String =
    if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 1e12) v.toLong().toString()
    else String.format(java.util.Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')

private fun evalArithmetic(s: String): Double? {
    val clean = s.replace(" ", "")
    val parser = object {
        var idx = 0
        fun parseExpr(): Double {
            var x = parseTerm()
            while (idx < clean.length) {
                when (clean[idx]) {
                    '+' -> { idx++; x += parseTerm() }
                    '-' -> { idx++; x -= parseTerm() }
                    else -> return x
                }
            }
            return x
        }
        fun parseTerm(): Double {
            var x = parseFactor()
            while (idx < clean.length) {
                when (clean[idx]) {
                    '*' -> { idx++; x *= parseFactor() }
                    '/' -> { idx++; val d = parseFactor(); x = if (d == 0.0) Double.NaN else x / d }
                    else -> return x
                }
            }
            return x
        }
        fun parseFactor(): Double {
            if (idx < clean.length && clean[idx] == '+') { idx++; return parseFactor() }
            if (idx < clean.length && clean[idx] == '-') { idx++; return -parseFactor() }
            if (idx < clean.length && clean[idx] == '(') {
                idx++
                val v = parseExpr()
                if (idx < clean.length && clean[idx] == ')') idx++
                return v
            }
            val start = idx
            while (idx < clean.length && (clean[idx].isDigit() || clean[idx] == '.')) idx++
            return clean.substring(start, idx).toDoubleOrNull() ?: Double.NaN
        }
    }
    return try {
        val result = parser.parseExpr()
        if (result.isNaN() || result.isInfinite()) null else result
    } catch (_: Exception) { null }
}

// Dynamic row & column manipulation helpers used by grid tap/long-press menus & Ribbon actions

fun WsSheetData.insertRowAt(targetRow: Int): WsSheetData {
    val nextCells = mutableMapOf<String, String>()
    cells.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        val newR = if (pos.first >= targetRow) pos.first + 1 else pos.first
        nextCells[wsCellKey(newR, pos.second)] = v
    }
    val nextStyles = mutableMapOf<String, WsCellStyle>()
    styles.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        val newR = if (pos.first >= targetRow) pos.first + 1 else pos.first
        nextStyles[wsCellKey(newR, pos.second)] = v
    }
    val nextHeights = mutableMapOf<Int, Float>()
    rowHeightsDp.forEach { (r, h) ->
        nextHeights[if (r >= targetRow) r + 1 else r] = h
    }
    return copy(cells = nextCells, styles = nextStyles, rowHeightsDp = nextHeights)
}

fun WsSheetData.deleteRowAt(targetRow: Int): WsSheetData {
    val nextCells = mutableMapOf<String, String>()
    cells.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        if (pos.first == targetRow) return@forEach
        val newR = if (pos.first > targetRow) pos.first - 1 else pos.first
        nextCells[wsCellKey(newR, pos.second)] = v
    }
    val nextStyles = mutableMapOf<String, WsCellStyle>()
    styles.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        if (pos.first == targetRow) return@forEach
        val newR = if (pos.first > targetRow) pos.first - 1 else pos.first
        nextStyles[wsCellKey(newR, pos.second)] = v
    }
    val nextHeights = mutableMapOf<Int, Float>()
    rowHeightsDp.forEach { (r, h) ->
        if (r == targetRow) return@forEach
        nextHeights[if (r > targetRow) r - 1 else r] = h
    }
    return copy(cells = nextCells, styles = nextStyles, rowHeightsDp = nextHeights)
}

fun WsSheetData.insertColAt(targetCol: Int): WsSheetData {
    val nextCells = mutableMapOf<String, String>()
    cells.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        val newC = if (pos.second >= targetCol) pos.second + 1 else pos.second
        nextCells[wsCellKey(pos.first, newC)] = v
    }
    val nextStyles = mutableMapOf<String, WsCellStyle>()
    styles.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        val newC = if (pos.second >= targetCol) pos.second + 1 else pos.second
        nextStyles[wsCellKey(pos.first, newC)] = v
    }
    val nextWidths = mutableMapOf<Int, Float>()
    colWidthsDp.forEach { (c, w) ->
        nextWidths[if (c >= targetCol) c + 1 else c] = w
    }
    return copy(cells = nextCells, styles = nextStyles, colWidthsDp = nextWidths)
}

fun WsSheetData.deleteColAt(targetCol: Int): WsSheetData {
    val nextCells = mutableMapOf<String, String>()
    cells.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        if (pos.second == targetCol) return@forEach
        val newC = if (pos.second > targetCol) pos.second - 1 else pos.second
        nextCells[wsCellKey(pos.first, newC)] = v
    }
    val nextStyles = mutableMapOf<String, WsCellStyle>()
    styles.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        if (pos.second == targetCol) return@forEach
        val newC = if (pos.second > targetCol) pos.second - 1 else pos.second
        nextStyles[wsCellKey(pos.first, newC)] = v
    }
    val nextWidths = mutableMapOf<Int, Float>()
    colWidthsDp.forEach { (c, w) ->
        if (c == targetCol) return@forEach
        nextWidths[if (c > targetCol) c - 1 else c] = w
    }
    return copy(cells = nextCells, styles = nextStyles, colWidthsDp = nextWidths)
}

fun WsSheetData.clearRowAt(targetRow: Int): WsSheetData = copy(
    cells = cells.filterKeys { wsParseCellKey(it)?.first != targetRow }
)

fun WsSheetData.clearColAt(targetCol: Int): WsSheetData = copy(
    cells = cells.filterKeys { wsParseCellKey(it)?.second != targetCol }
)

fun WsSheetData.sortByColumn(targetCol: Int, ascending: Boolean): WsSheetData {
    val populatedRows = cells.keys.mapNotNull { wsParseCellKey(it)?.first }.distinct().sorted()
    if (populatedRows.size <= 1) return this
    val rowValues = populatedRows.map { r ->
        val sortKey = cells[wsCellKey(r, targetCol)].orEmpty()
        r to sortKey
    }
    val sortedPairs = if (ascending) {
        rowValues.sortedWith { a, b ->
            val an = a.second.toDoubleOrNull()
            val bn = b.second.toDoubleOrNull()
            if (an != null && bn != null) an.compareTo(bn)
            else a.second.lowercase().compareTo(b.second.lowercase())
        }
    } else {
        rowValues.sortedWith { a, b ->
            val an = a.second.toDoubleOrNull()
            val bn = b.second.toDoubleOrNull()
            if (an != null && bn != null) bn.compareTo(an)
            else b.second.lowercase().compareTo(a.second.lowercase())
        }
    }
    val rowMapping = sortedPairs.mapIndexed { idx, pair -> pair.first to populatedRows[idx] }.toMap()
    val nextCells = mutableMapOf<String, String>()
    cells.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        val dstR = rowMapping[pos.first] ?: pos.first
        nextCells[wsCellKey(dstR, pos.second)] = v
    }
    val nextStyles = mutableMapOf<String, WsCellStyle>()
    styles.forEach { (k, v) ->
        val pos = wsParseCellKey(k) ?: return@forEach
        val dstR = rowMapping[pos.first] ?: pos.first
        nextStyles[wsCellKey(dstR, pos.second)] = v
    }
    return copy(cells = nextCells, styles = nextStyles)
}

fun WsSheetData.autoFitCol(targetCol: Int): WsSheetData {
    val maxLen = cells.entries
        .filter { wsParseCellKey(it.key)?.second == targetCol }
        .maxOfOrNull { it.value.length } ?: 6
    val fitted = (maxLen * 8.5f + 18f).coerceIn(56f, 220f)
    return copy(colWidthsDp = colWidthsDp + (targetCol to fitted))
}

