package shree.office.officesuite

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable
import shree.office.engine.CrashLogger
import shree.office.engine.EvalValue
import shree.office.engine.FormulaDependencyGraph
import shree.office.engine.FormulaEngine
import shree.office.model.FileEntry
import shree.office.model.SheetWorkbook
import kotlin.coroutines.cancellation.CancellationException
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class WsSuiteApp(val label: String) {
    WRITER("Word"),
    SLIDES("PowerPoint"),
    SHEETS("Excel"),
    PDF("PDF")
}

enum class WsSheetsRibbonTab(val label: String) {
    FILE("File"),
    HOME("Home"),
    INSERT("Insert"),
    DRAW("Draw"),
    PAGE_LAYOUT("Page Layout"),
    FORMULAS("Formulas"),
    DATA("Data"),
    REVIEW("Review"),
    VIEW("View")
}

enum class WsWriterRibbonTab(val label: String) {
    FILE("File"),
    HOME("Home"),
    INSERT("Insert"),
    DRAW("Draw"),
    DESIGN("Design"),
    LAYOUT("Layout"),
    REFERENCES("References"),
    REVIEW("Review"),
    VIEW("View")
}

enum class WsWriterViewMode(val label: String) {
    PRINT_LAYOUT("Print Layout"),
    PAGE_BREAK("Page Break"),
    READ_MODE("Read Mode"),
    WEB_LAYOUT("Web Layout")
}

enum class WsSlidesViewMode(val label: String) {
    NORMAL("Normal"),
    PAGE_BREAK("Page Break")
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

// Sections inside the left-side File backstage drawer overlay
enum class WsBackstageSection(val label: String) {
    RECENT("Recent"),
    NEW("New"),
    OPEN("Open"),
    SAVE("Save"),
    SAVE_AS("Save As"),
    PRINT_PREVIEW("Print"),
    SHARE("Share"),
    INFO("Info"),
    CLOSE("Close")
}

enum class WsSheetViewMode {
    NORMAL,
    PAGE_LAYOUT,
    PAGE_BREAK
}

enum class WsHAlign { LEFT, CENTER, RIGHT }
enum class WsVAlign { TOP, MIDDLE, BOTTOM }

enum class WsBorderMode {
    NONE, ALL, OUTSIDE, THICK_BOX, BOTTOM, TOP, LEFT, RIGHT, DOUBLE_BOTTOM, TOP_BOTTOM, TOP_DOUBLE_BOTTOM
}

enum class WsCondRuleType(val label: String) {
    HIGHLIGHT_GT("Greater Than"),
    HIGHLIGHT_LT("Less Than / Negative"),
    TOP_3("Top 3 Values"),
    DATA_BARS("Data Bars"),
    COLOR_SCALE("Color Scale")
}

data class WsCondRule(
    val type: WsCondRuleType,
    val colIndex: Int = -1, // -1 means whole sheet
    val threshold: Double = 100.0
)

enum class WsChartType(val label: String) {
    COLUMN("Column"),
    BAR("Bar"),
    LINE("Line"),
    PIE("Pie"),
    SCATTER("Scatter"),
    AREA("Area")
}

data class WsEmbeddedChart(
    val id: String,
    val type: WsChartType,
    val title: String,
    val labels: List<String>,
    val values: List<Double>,
    val sourceCol: Int
)

data class WsFloatingShape(
    val id: String,
    val kind: String,
    val label: String,
    val colorHex: Long = 0xFF2563EB
)

data class WsDataValidation(
    val type: String, // "LIST" | "NUMBER"
    val minVal: Double? = null,
    val maxVal: Double? = null,
    val options: List<String> = emptyList()
)

data class WsFormControl(
    val id: String,
    val kind: String, // "BUTTON" | "SLIDER" | "SPIN"
    val targetCell: String,
    val label: String,
    val minVal: Float = 0f,
    val maxVal: Float = 100f
)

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
    val strikethrough: Boolean = false,
    val hAlign: WsHAlign = WsHAlign.LEFT,
    val vAlign: WsVAlign = WsVAlign.MIDDLE,
    val textRotationDeg: Float = 0f,
    val wrapText: Boolean = false,
    val textColor: Color? = null,
    val fillColor: Color? = null,
    val borderAll: Boolean = false,
    val borderMode: WsBorderMode = WsBorderMode.NONE,
    val numberFormat: String = "General",
    val currencySymbol: String = "$",
    val decimals: Int = 2,
    val indent: Int = 0,
    val borderTop: String = "",
    val borderRight: String = "",
    val borderBottom: String = "",
    val borderLeft: String = "",
    val customFormatCode: String = "",
    val shrinkToFit: Boolean = false
)

// Tracks freehand ink stroke coordinates and zero-based page/slide index
data class WsInkStroke(
    val color: Color,
    val widthPx: Float,
    val isHighlighter: Boolean,
    val points: List<Offset>,
    val pageIndex: Int = 0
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

// Represents a rectangular multi-cell selection (e.g., B3:E7) anchored at startRow/startCol
@Immutable
data class WsCellRange(
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int
) {
    fun normalized(): WsCellRange = WsCellRange(
        startRow = minOf(startRow, endRow).coerceAtLeast(0),
        startCol = minOf(startCol, endCol).coerceAtLeast(0),
        endRow = maxOf(startRow, endRow).coerceAtLeast(0),
        endCol = maxOf(startCol, endCol).coerceAtLeast(0)
    )

    val rowCount: Int get() = abs(endRow - startRow) + 1
    val colCount: Int get() = abs(endCol - startCol) + 1
    val isSingleCell: Boolean get() = startRow == endRow && startCol == endCol

    fun contains(row: Int, col: Int): Boolean {
        val n = normalized()
        return row in n.startRow..n.endRow && col in n.startCol..n.endCol
    }

    fun formatRef(): String {
        val n = normalized()
        return if (n.isSingleCell) wsCellKey(n.startRow, n.startCol)
        else "${wsCellKey(n.startRow, n.startCol)}:${wsCellKey(n.endRow, n.endCol)}"
    }

    fun cellKeys(): Set<String> {
        val n = normalized()
        val out = LinkedHashSet<String>(n.rowCount * n.colCount)
        for (r in n.startRow..n.endRow) {
            for (c in n.startCol..n.endCol) {
                out.add(wsCellKey(r, c))
            }
        }
        return out
    }
}

// Holds interactive worksheet state including protection and metadata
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
    val isProtected: Boolean = false,
    val hasFilter: Boolean = false,
    val filterHeaderRow: Int = 0, // 0-indexed row hosting AutoFilter dropdown buttons
    val filterColumn: Int? = null,
    val filterValue: String? = null,
    val filterQuery: String? = null,
    val filterSelectedValues: Set<String>? = null,
    val advancedFilters: List<shree.office.model.AdvancedFilterRule> = emptyList(),
    val slicerColumn: Int? = null,
    val comments: Map<String, String> = emptyMap(),
    val links: Map<String, String> = emptyMap(),
    val checkboxes: Set<String> = emptySet(),
    val sparklines: Map<String, List<Float>> = emptyMap(),
    val condRules: List<WsCondRule> = emptyList(),
    val namedRanges: Map<String, String> = emptyMap(),
    val validations: Map<String, WsDataValidation> = emptyMap(),
    val hiddenRows: Set<Int> = emptySet(),
    val hiddenCols: Set<Int> = emptySet(),
    val groupedRows: Set<Int> = emptySet(),
    val groupCollapsed: Boolean = false,
    val groupedCols: Set<Int> = emptySet(),
    val colGroupCollapsed: Boolean = false,
    val charts: List<WsEmbeddedChart> = emptyList(),
    val shapes: List<WsFloatingShape> = emptyList(),
    val textBoxes: List<String> = emptyList(),
    val formControls: List<WsFormControl> = emptyList(),
    val pictureUris: List<String> = emptyList(),
    val headerText: String = "",
    val footerText: String = "",
    val strokes: List<WsInkStroke> = emptyList(),
    val frozenRows: Int = 0,
    val frozenCols: Int = 0,
    val pageSetup: WsPageSetup = WsPageSetup(),
    val tabColorHex: Long? = null
)

const val WS_MAX_GRID_ROWS = 20_000
const val WS_MAX_GRID_COLS = 512

// Zero-allocation single-pass (rowCount, colCount) computation capped against malformed Excel OOM/ANR coordinates
fun WsSheetData.effectiveGridBounds(): Pair<Int, Int> {
    var maxR = 0
    var maxC = 0
    val buf = IntArray(2)
    for (k in cells.keys) {
        if (wsParseCellKeyInto(k, buf)) {
            if (buf[0] > maxR) maxR = buf[0]
            if (buf[1] > maxC) maxC = buf[1]
        }
    }
    var styleMaxR = 0
    var styleMaxC = 0
    for (k in styles.keys) {
        if (wsParseCellKeyInto(k, buf)) {
            if (buf[0] > styleMaxR) styleMaxR = buf[0]
            if (buf[1] > styleMaxC) styleMaxC = buf[1]
        }
    }
    var mergeMaxR = 0
    var mergeMaxC = 0
    for (m in merged) {
        val er = m.endRow.coerceIn(0, WS_MAX_GRID_ROWS - 1)
        val ec = m.endCol.coerceIn(0, WS_MAX_GRID_COLS - 1)
        if (er > mergeMaxR) mergeMaxR = er
        if (ec > mergeMaxC) mergeMaxC = ec
    }
    var heightMax = 0
    for (r in rowHeightsDp.keys) {
        val cr = r.coerceIn(0, WS_MAX_GRID_ROWS - 1)
        if (cr > heightMax) heightMax = cr
    }
    var widthMax = 0
    for (c in colWidthsDp.keys) {
        val cc = c.coerceIn(0, WS_MAX_GRID_COLS - 1)
        if (cc > widthMax) widthMax = cc
    }
    val rowCount = maxOf(45, maxR + 5, styleMaxR + 2, mergeMaxR + 2, heightMax + 2).coerceAtMost(WS_MAX_GRID_ROWS)
    val colCount = maxOf(16, maxC + 3, styleMaxC + 2, mergeMaxC + 2, widthMax + 2).coerceAtMost(WS_MAX_GRID_COLS)
    return rowCount to colCount
}

// Computes dynamic visible row count so large imported sheets are never clipped at 45 rows
fun WsSheetData.effectiveRowCount(): Int = effectiveGridBounds().first

// Computes dynamic visible column count so wide imported sheets are never clipped at 16 columns
fun WsSheetData.effectiveColCount(): Int = effectiveGridBounds().second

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
    val paperSize: String = "A4",
    val themeName: String = "Craft",
    val printArea: String? = null,
    val pageBreaks: Set<Int> = emptySet(),
    val colPageBreaks: Set<Int> = emptySet(),
    val repeatHeaderRow: Boolean = false,
    val repeatHeaderCol: Boolean = false,
    val printTitleRows: String = "",
    val printTitleCols: String = "",
    val headerText: String = "",
    val footerText: String = "",
    val fitToOnePage: Boolean = false,
    val printGridlines: Boolean = true,
    val printHeadings: Boolean = false,
    val fitScalePct: Int = 100,
    val fitWidthPages: Int = 0,
    val fitHeightPages: Int = 0
)

data class WsRecentDoc(
    val id: String,
    val title: String,
    val suite: WsSuiteApp,
    val subtitle: String,
    val timestampLabel: String,
    val fileEntry: FileEntry? = null
)

data class WsWriterDoc(
    val title: String = "Document1",
    val body: String = ""
)

data class WsWriterStyle(
    val fontFamily: String = "Calibri",
    val fontSize: Int = 14,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val textColor: Color? = null,
    val highlightColor: Color? = null,
    val hAlign: WsHAlign = WsHAlign.LEFT,
    val lineSpacing: Float = 1.45f,
    val watermark: String = "",
    val themeName: String = "Craft",
    val marginsDp: Int = 28,
    val orientation: String = "Portrait",
    val paperSize: String = "A4",
    val showBorder: Boolean = false
)

enum class WsSlideTransition(val label: String) {
    NONE("None"),
    FADE("Fade"),
    SLIDE("Slide")
}

// Holds slide UI model fields synced with persisted SlidePage and elements
data class WsSlideItem(
    val title: String = "Click to add title",
    val subtitle: String = "Click to add subtitle",
    val extraNotes: List<String> = emptyList(),
    val shapes: List<String> = emptyList(),
    val tableSummary: String? = null,
    val pictureUri: String? = null,
    val accentHex: Long = 0xFFD24726,
    val bgHex: Long = 0xFFFFFFFF,
    val textHex: Long? = null,
    val transition: WsSlideTransition = WsSlideTransition.FADE,
    val speakerNotes: String = "",
    val isHidden: Boolean = false,
    val showSlideNumber: Boolean = true,
    val id: String = ""
)

// Helper for column index -> spreadsheet letter (0 -> A, 25 -> Z, 26 -> AA)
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

// Zero-allocation A1-style key parser writing (row, col) into out[0], out[1] with overflow & Excel-limit guards
fun wsParseCellKeyInto(key: String, out: IntArray): Boolean {
    var start = 0
    var end = key.length
    while (start < end && key[start] <= ' ') start++
    while (end > start && key[end - 1] <= ' ') end--
    if (end - start > 16) return false
    var i = start
    var col = 0
    while (i < end) {
        val ch = key[i]
        val uc = when {
            ch in 'A'..'Z' -> ch
            ch in 'a'..'z' -> ch - 32
            else -> break
        }
        col = col * 26 + (uc - 'A' + 1)
        if (col > 16_384) return false
        i++
    }
    if (i == start || i >= end) return false
    var row = 0
    while (i < end) {
        val ch = key[i]
        if (ch !in '0'..'9') return false
        if (row > 104_857 && (row > 104_857 || ch > '6')) return false
        row = row * 10 + (ch - '0')
        if (row > 1_048_576) return false
        i++
    }
    if (row <= 0 || col <= 0) return false
    out[0] = (row - 1).coerceAtLeast(0)
    out[1] = (col - 1).coerceAtLeast(0)
    return true
}

fun wsParseCellKey(key: String): Pair<Int, Int>? {
    val out = IntArray(2)
    return if (wsParseCellKeyInto(key, out)) out[0] to out[1] else null
}

private fun wsFormatEvalValue(v: EvalValue): String = when (v) {
    is EvalValue.Num -> formatCleanNum(v.value)
    is EvalValue.Str -> v.value
    is EvalValue.Bool -> if (v.value) "TRUE" else "FALSE"
    is EvalValue.Err -> v.code
    EvalValue.Empty -> ""
    is EvalValue.Matrix -> v.topLeft().asPlainString()
}

// Evaluates entire worksheet using Shree Office's 190+ formula engine
fun wsEvaluateSheetWithEngine(workbook: SheetWorkbook, sheetIndex: Int): Map<String, String> {
    return try {
        val result = FormulaEngine.evaluateWorksheetFull(workbook, sheetIndex)
        result.values.mapValues { (_, v) -> wsFormatEvalValue(v) }
    } catch (c: CancellationException) {
        throw c
    } catch (oom: OutOfMemoryError) {
        throw oom
    } catch (t: Throwable) {
        CrashLogger.recordThrowable(t, isFatal = false, tag = "WsEvalEngine")
        emptyMap()
    }
}

// Stateful DAG-backed evaluator: recalculates only changed cells and their topological dependents
// during live typing/editing, falling back to full rebuild on sheet switch or bulk paste (>25 cells).
class WsIncrementalFormulaEvaluator {
    private val graph = FormulaDependencyGraph()
    private var hasInitialized: Boolean = false
    private var hasFormulas: Boolean = false
    private var lastSheetId: String? = null
    private var lastSheetCount: Int = -1
    private var lastNamedRanges: Map<String, String> = emptyMap()
    private var lastCellsSnapshot: Map<String, String> = emptyMap()
    private var rawEvalCache: Map<String, EvalValue> = emptyMap()
    private var formattedCache: Map<String, String> = emptyMap()

    fun evaluate(
        workbook: SheetWorkbook,
        sheetIndex: Int,
        cells: Map<String, String>,
        namedRanges: Map<String, String>
    ): Map<String, String> {
        val sheet = workbook.sheets.getOrNull(sheetIndex) ?: return emptyMap()
        val sheetId = sheet.id
        val needsFullRebuild = !hasInitialized ||
            lastSheetId != sheetId ||
            lastSheetCount != workbook.sheets.size ||
            lastNamedRanges != namedRanges

        return try {
            if (needsFullRebuild) {
                runFullRebuild(workbook, sheetIndex, sheetId, cells, namedRanges)
            } else {
                val changedKeys = diffChangedKeys(lastCellsSnapshot, cells)
                if (changedKeys.isEmpty()) {
                    formattedCache
                } else if (!hasFormulas) {
                    val introducedFormula = changedKeys.any { cells[it]?.trimStart()?.startsWith("=") == true }
                    if (introducedFormula) {
                        runFullRebuild(workbook, sheetIndex, sheetId, cells, namedRanges)
                    } else {
                        lastCellsSnapshot = HashMap(cells)
                        emptyMap()
                    }
                } else if (changedKeys.size > BULK_REBUILD_THRESHOLD) {
                    runFullRebuild(workbook, sheetIndex, sheetId, cells, namedRanges)
                } else {
                    val updatedRaw = graph.recalculateIncremental(
                        workbook = workbook,
                        sheetIndex = sheetIndex,
                        changedKeys = changedKeys,
                        previousValues = rawEvalCache
                    )
                    val nextFormatted = formattedCache.toMutableMap()
                    val removedKeys = rawEvalCache.keys - updatedRaw.keys
                    for (rk in removedKeys) nextFormatted.remove(rk)
                    for ((k, v) in updatedRaw) {
                        if (rawEvalCache[k] != v) {
                            nextFormatted[k] = wsFormatEvalValue(v)
                        }
                    }
                    lastCellsSnapshot = HashMap(cells)
                    rawEvalCache = updatedRaw
                    formattedCache = nextFormatted
                    nextFormatted
                }
            }
        } catch (c: CancellationException) {
            throw c
        } catch (oom: OutOfMemoryError) {
            throw oom
        } catch (t: Throwable) {
            CrashLogger.recordThrowable(t, isFatal = false, tag = "WsIncrementalEval")
            formattedCache
        }
    }

    private fun runFullRebuild(
        workbook: SheetWorkbook,
        sheetIndex: Int,
        sheetId: String,
        cells: Map<String, String>,
        namedRanges: Map<String, String>
    ): Map<String, String> {
        val sheet = workbook.sheets[sheetIndex]
        val hasAnyFormula = cells.values.any { it.trimStart().startsWith("=") }
        lastSheetId = sheetId
        lastSheetCount = workbook.sheets.size
        lastNamedRanges = HashMap(namedRanges)
        lastCellsSnapshot = HashMap(cells)
        hasInitialized = true
        hasFormulas = hasAnyFormula
        if (!hasAnyFormula) {
            // Fast path: literal-only worksheets (e.g. large directories/pensioner lists) need zero formula evaluation
            graph.clear()
            rawEvalCache = emptyMap()
            formattedCache = emptyMap()
            return emptyMap()
        }
        graph.rebuild(sheet)
        val result = FormulaEngine.evaluateWorksheetFull(workbook, sheetIndex)
        val nextFormatted = result.values.mapValues { (_, v) -> wsFormatEvalValue(v) }
        rawEvalCache = result.values
        formattedCache = nextFormatted
        return nextFormatted
    }

    private fun diffChangedKeys(prev: Map<String, String>, curr: Map<String, String>): Set<String> {
        val changed = HashSet<String>()
        for ((k, v) in curr) {
            if (prev[k] != v) changed.add(k)
        }
        for (k in prev.keys) {
            if (!curr.containsKey(k)) changed.add(k)
        }
        return changed
    }

    companion object {
        private const val BULK_REBUILD_THRESHOLD = 25
    }
}

// Formats a cell value for display using the real FormulaEngine output when available
fun wsFormatDisplayValue(
    raw: String,
    style: WsCellStyle?,
    showFormulas: Boolean,
    sheetCells: Map<String, String>,
    evaluatedValue: String? = null,
    namedRanges: Map<String, String> = emptyMap()
): String {
    if (raw.isEmpty()) return ""
    if (showFormulas && raw.startsWith("=")) return raw

    val evaluated = if (raw.startsWith("=")) {
        if (evaluatedValue != null) {
            evaluatedValue
        } else {
            try {
                // Expand any named ranges before fallback evaluation
                var expanded = raw
                namedRanges.forEach { (name, ref) ->
                    expanded = Regex("\\b${Regex.escape(name)}\\b", RegexOption.IGNORE_CASE)
                        .replace(expanded, ref)
                }
                val normalized = mutableMapOf<String, String>()
                sheetCells.forEach { (k, v) -> normalized[k.uppercase()] = v }
                evaluateSimpleFormula(expanded, normalized) ?: raw
            } catch (_: Exception) {
                "#VALUE!"
            }
        }
    } else raw

    val num = evaluated.toDoubleOrNull() ?: return evaluated
    val fmt = style?.numberFormat ?: "General"
    val dec = (style?.decimals ?: 2).coerceIn(0, 6)
    val sym = style?.currencySymbol ?: "$"
    return when (fmt) {
        "Currency", "Accounting" -> "$sym${"%,.${dec}f".format(Locale.US, num)}"
        "Percent" -> "${"%.${dec}f".format(Locale.US, num * 100)}%"
        "Comma" -> "%,.${dec}f".format(Locale.US, num)
        "Number" -> "%.${dec}f".format(Locale.US, num)
        "Integer" -> num.roundToInt().toString()
        else -> if (raw.startsWith("=") && num % 1.0 == 0.0 && evaluated.contains('.') && abs(num) < 1e12) {
            num.toLong().toString()
        } else evaluated
    }
}

private fun evaluateSimpleFormula(formula: String, cells: Map<String, String>, depth: Int = 0): String? {
    if (depth > 8) return "#REF!"
    val expr = formula.removePrefix("=").trim()
    if (expr.isEmpty()) return ""
    val upper = expr.uppercase()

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
        arg.trim().toDoubleOrNull()?.let { return listOf(it) }
        val raw = cells[arg.trim().uppercase()] ?: return emptyList()
        val resolved = if (raw.startsWith("=")) evaluateSimpleFormula(raw, cells, depth + 1) else raw
        return listOfNotNull(resolved?.toDoubleOrNull())
    }

    fun matchFunc(name: String): String? {
        if (!upper.startsWith("$name(") || !upper.endsWith(")")) return null
        return expr.substring(name.length + 1, expr.length - 1)
    }

    matchFunc("SUM")?.let { return formatCleanNum(it.split(",").flatMap(::resolveRange).sum()) }
    matchFunc("AVERAGE")?.let {
        val nums = it.split(",").flatMap(::resolveRange)
        return if (nums.isEmpty()) "#DIV/0!" else formatCleanNum(nums.average())
    }
    matchFunc("COUNT")?.let { return it.split(",").flatMap(::resolveRange).size.toString() }
    matchFunc("MIN")?.let {
        val nums = it.split(",").flatMap(::resolveRange)
        return if (nums.isEmpty()) "0" else formatCleanNum(nums.min())
    }
    matchFunc("MAX")?.let {
        val nums = it.split(",").flatMap(::resolveRange)
        return if (nums.isEmpty()) "0" else formatCleanNum(nums.max())
    }
    matchFunc("ROUND")?.let {
        val parts = it.split(",")
        val v = resolveRange(parts.getOrNull(0) ?: return "#VALUE!").firstOrNull() ?: return "#VALUE!"
        val d = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
        val factor = 10.0.pow(d.toDouble())
        return formatCleanNum((v * factor).roundToInt() / factor)
    }
    matchFunc("ABS")?.let {
        val v = resolveRange(it).firstOrNull() ?: return "#VALUE!"
        return formatCleanNum(abs(v))
    }
    matchFunc("SQRT")?.let {
        val v = resolveRange(it).firstOrNull() ?: return "#VALUE!"
        return if (v < 0) "#NUM!" else formatCleanNum(sqrt(v))
    }

    val tokenReplaced = Regex("[A-Za-z]+[0-9]+").replace(expr) { m ->
        val ref = cells[m.value.uppercase()] ?: "0"
        val res = if (ref.startsWith("=")) evaluateSimpleFormula(ref, cells, depth + 1) ?: "0" else ref
        res.toDoubleOrNull()?.toString() ?: "0"
    }
    return evalArithmetic(tokenReplaced)?.let(::formatCleanNum) ?: expr
}

private fun formatCleanNum(v: Double): String =
    if (v % 1.0 == 0.0 && abs(v) < 1e12) v.toLong().toString()
    else String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')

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
                    '^' -> { idx++; x = x.pow(parseFactor()) }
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

// ---------- Real Spreadsheet Manipulation & Analytics Helpers ----------

// Generates a collision-free sheet name (e.g. Sheet3) even after intermediate sheets are deleted
fun wsGenerateUniqueSheetName(existingNames: Collection<String>, basePrefix: String = "Sheet"): String {
    val taken = existingNames.map { it.lowercase() }.toSet()
    var idx = 1
    while ("$basePrefix$idx".lowercase() in taken) {
        idx++
    }
    return "$basePrefix$idx"
}

// Rewrites cross-sheet references when a worksheet tab is renamed (e.g., Sheet1!A1 -> Revenue!A1)
fun wsRewriteCrossSheetRefs(formula: String, oldName: String, newName: String): String {
    if (!formula.startsWith("=") || oldName == newName || oldName.isBlank()) return formula
    val escapedOldQuoted = Regex.escape(oldName.replace("'", "''"))
    val escapedOldBare = Regex.escape(oldName)
    val safeNew = if (newName.any { !it.isLetterOrDigit() && it != '_' }) "'${newName.replace("'", "''")}'" else newName
    val pattern = Regex(
        """("(?:[^"]|"")*")|(?:'$escapedOldQuoted'|\b$escapedOldBare)(?=!)""",
        RegexOption.IGNORE_CASE
    )
    return pattern.replace(formula) { match ->
        if (match.groups[1] != null) match.value else safeNew
    }
}

// Shifts same-sheet cell and range references inside a formula after a row/column insert (delta=+1) or delete (delta=-1)
fun wsShiftFormulaRefs(formula: String, isRow: Boolean, atIndex: Int, delta: Int): String {
    if (!formula.startsWith("=") || delta == 0) return formula
    val tokenRegex = Regex(
        """"(?:[^"]|"")*"|(?:'[^']+'|[A-Za-z0-9_]+)!(\$?[A-Za-z]{1,3}\$?\d+(?::\$?[A-Za-z]{1,3}\$?\d+)?)|(\$?[A-Za-z]{1,3}\$?\d+):(\$?[A-Za-z]{1,3}\$?\d+)|(\$?[A-Za-z]{1,3}\$?\d+)(?!\s*\()"""
    )
    fun parseRefParts(ref: String): Quad? {
        val m = Regex("""^(\$?)([A-Za-z]{1,3})(\$?)(\d+)$""").matchEntire(ref) ?: return null
        val colAnchor = m.groupValues[1]
        val colIdx = wsParseCellKey("${m.groupValues[2]}1")?.second ?: return null
        val rowAnchor = m.groupValues[3]
        val rowIdx = (m.groupValues[4].toIntOrNull() ?: return null) - 1
        return Quad(colAnchor, colIdx, rowAnchor, rowIdx)
    }
    fun formatRef(colAnchor: String, colIdx: Int, rowAnchor: String, rowIdx: Int): String =
        "$colAnchor${wsColLetter(colIdx.coerceAtLeast(0))}$rowAnchor${(rowIdx + 1).coerceAtLeast(1)}"
    fun shiftAxis(idx: Int): Int? = when {
        delta > 0 && idx >= atIndex -> idx + delta
        delta < 0 && idx == atIndex -> null
        delta < 0 && idx > atIndex -> idx + delta
        else -> idx
    }
    return tokenRegex.replace(formula) { match ->
        val raw = match.value
        // Preserve quoted string literals and cross-sheet references verbatim
        if (raw.startsWith("\"") || match.groups[1] != null) return@replace raw
        val rStart = match.groups[2]?.value
        val rEnd = match.groups[3]?.value
        val single = match.groups[4]?.value
        when {
            rStart != null && rEnd != null -> {
                val p1 = parseRefParts(rStart) ?: return@replace raw
                val p2 = parseRefParts(rEnd) ?: return@replace raw
                var r1 = p1.rowIdx
                var r2 = p2.rowIdx
                var c1 = p1.colIdx
                var c2 = p2.colIdx
                if (isRow) {
                    val low = minOf(r1, r2)
                    val high = maxOf(r1, r2)
                    if (delta < 0 && low == atIndex && high == atIndex) return@replace "#REF!"
                    val newLow = when {
                        delta > 0 && low >= atIndex -> low + delta
                        delta < 0 && low > atIndex -> low + delta
                        else -> low
                    }
                    val newHigh = when {
                        delta > 0 && high >= atIndex -> high + delta
                        delta < 0 && high >= atIndex -> high + delta
                        else -> high
                    }
                    if (r1 <= r2) { r1 = newLow; r2 = newHigh } else { r2 = newLow; r1 = newHigh }
                } else {
                    val low = minOf(c1, c2)
                    val high = maxOf(c1, c2)
                    if (delta < 0 && low == atIndex && high == atIndex) return@replace "#REF!"
                    val newLow = when {
                        delta > 0 && low >= atIndex -> low + delta
                        delta < 0 && low > atIndex -> low + delta
                        else -> low
                    }
                    val newHigh = when {
                        delta > 0 && high >= atIndex -> high + delta
                        delta < 0 && high >= atIndex -> high + delta
                        else -> high
                    }
                    if (c1 <= c2) { c1 = newLow; c2 = newHigh } else { c2 = newLow; c1 = newHigh }
                }
                "${formatRef(p1.colAnchor, c1, p1.rowAnchor, r1)}:${formatRef(p2.colAnchor, c2, p2.rowAnchor, r2)}"
            }
            single != null -> {
                val p = parseRefParts(single) ?: return@replace raw
                if (isRow) {
                    val nr = shiftAxis(p.rowIdx) ?: return@replace "#REF!"
                    formatRef(p.colAnchor, p.colIdx, p.rowAnchor, nr)
                } else {
                    val nc = shiftAxis(p.colIdx) ?: return@replace "#REF!"
                    formatRef(p.colAnchor, nc, p.rowAnchor, p.rowIdx)
                }
            }
            else -> raw
        }
    }
}

private data class Quad(val colAnchor: String, val colIdx: Int, val rowAnchor: String, val rowIdx: Int)

// Shifts a printArea reference string like "A1:F10" when inserting or deleting rows/columns
private fun shiftPrintAreaRef(printArea: String?, isRow: Boolean, atIndex: Int, delta: Int): String? {
    if (printArea.isNullOrBlank()) return printArea
    val shifted = wsShiftFormulaRefs("=$printArea", isRow, atIndex, delta).removePrefix("=")
    return if (shifted.contains("#REF!")) null else shifted
}

// Shifts merged regions cleanly across insert/delete row operations
private fun shiftMergedRows(merged: List<WsMergedRegion>, atRow: Int, delta: Int): List<WsMergedRegion> {
    return merged.mapNotNull { m ->
        if (delta > 0) {
            when {
                m.endRow < atRow -> m
                m.startRow >= atRow -> m.copy(startRow = m.startRow + delta, endRow = m.endRow + delta)
                else -> m.copy(endRow = m.endRow + delta)
            }
        } else {
            when {
                m.endRow < atRow -> m
                m.startRow == atRow && m.endRow == atRow -> null
                m.startRow > atRow -> m.copy(startRow = m.startRow - 1, endRow = m.endRow - 1)
                else -> m.copy(endRow = (m.endRow - 1).coerceAtLeast(m.startRow))
            }
        }
    }.filterNot { it.startRow == it.endRow && it.startCol == it.endCol }
}

// Shifts merged regions cleanly across insert/delete column operations
private fun shiftMergedCols(merged: List<WsMergedRegion>, atCol: Int, delta: Int): List<WsMergedRegion> {
    return merged.mapNotNull { m ->
        if (delta > 0) {
            when {
                m.endCol < atCol -> m
                m.startCol >= atCol -> m.copy(startCol = m.startCol + delta, endCol = m.endCol + delta)
                else -> m.copy(endCol = m.endCol + delta)
            }
        } else {
            when {
                m.endCol < atCol -> m
                m.startCol == atCol && m.endCol == atCol -> null
                m.startCol > atCol -> m.copy(startCol = m.startCol - 1, endCol = m.endCol - 1)
                else -> m.copy(endCol = (m.endCol - 1).coerceAtLeast(m.startCol))
            }
        }
    }.filterNot { it.startRow == it.endRow && it.startCol == it.endCol }
}

// Shifts a row/col index set when inserting (delta=+1) or deleting (delta=-1)
private fun shiftIndexSet(indices: Set<Int>, atIndex: Int, delta: Int): Set<Int> {
    return indices.mapNotNull { idx ->
        when {
            delta > 0 && idx >= atIndex -> idx + delta
            delta < 0 && idx == atIndex -> null
            delta < 0 && idx > atIndex -> idx + delta
            else -> idx
        }
    }.toSet()
}

fun WsSheetData.insertRowAt(targetRow: Int): WsSheetData {
    // Shift cell key down by one row for all rows at or below targetRow
    fun shiftKey(k: String): String? {
        val pos = wsParseCellKey(k) ?: return null
        val newR = if (pos.first >= targetRow) pos.first + 1 else pos.first
        return wsCellKey(newR, pos.second)
    }
    val nextCells = cells.mapNotNull { (k, v) ->
        shiftKey(k)?.let { nk -> nk to if (v.startsWith("=")) wsShiftFormulaRefs(v, isRow = true, atIndex = targetRow, delta = 1) else v }
    }.toMap()
    val nextStyles = styles.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextComments = comments.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextLinks = links.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextChecks = checkboxes.mapNotNull(::shiftKey).toSet()
    val nextValidations = validations.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextSparklines = sparklines.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextMerged = shiftMergedRows(merged, targetRow, 1)
    val nextHiddenRows = shiftIndexSet(hiddenRows, targetRow, 1)
    val nextGroupedRows = shiftIndexSet(groupedRows, targetRow, 1)
    val nextFormControls = formControls.map { fc ->
        shiftKey(fc.targetCell)?.let { fc.copy(targetCell = it) } ?: fc
    }
    val nextHeights = rowHeightsDp.mapKeys { (r, _) -> if (r >= targetRow) r + 1 else r }
    val nextFilterRow = if (filterHeaderRow >= targetRow) filterHeaderRow + 1 else filterHeaderRow
    val nextPageSetup = pageSetup.copy(
        printArea = shiftPrintAreaRef(pageSetup.printArea, isRow = true, atIndex = targetRow, delta = 1),
        pageBreaks = shiftIndexSet(pageSetup.pageBreaks, targetRow, 1)
    )
    return copy(
        cells = nextCells, styles = nextStyles, comments = nextComments, links = nextLinks,
        checkboxes = nextChecks, validations = nextValidations, sparklines = nextSparklines,
        merged = nextMerged, hiddenRows = nextHiddenRows, groupedRows = nextGroupedRows,
        formControls = nextFormControls, rowHeightsDp = nextHeights, filterHeaderRow = nextFilterRow,
        pageSetup = nextPageSetup
    )
}

fun WsSheetData.deleteRowAt(targetRow: Int): WsSheetData {
    // Drop keys on targetRow and shift lower rows up by one
    fun shiftKey(k: String): String? {
        val pos = wsParseCellKey(k) ?: return null
        if (pos.first == targetRow) return null
        val newR = if (pos.first > targetRow) pos.first - 1 else pos.first
        return wsCellKey(newR, pos.second)
    }
    val nextCells = cells.mapNotNull { (k, v) ->
        shiftKey(k)?.let { nk -> nk to if (v.startsWith("=")) wsShiftFormulaRefs(v, isRow = true, atIndex = targetRow, delta = -1) else v }
    }.toMap()
    val nextStyles = styles.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextComments = comments.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextLinks = links.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextChecks = checkboxes.mapNotNull(::shiftKey).toSet()
    val nextValidations = validations.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextSparklines = sparklines.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextMerged = shiftMergedRows(merged, targetRow, -1)
    val nextHiddenRows = shiftIndexSet(hiddenRows, targetRow, -1)
    val nextGroupedRows = shiftIndexSet(groupedRows, targetRow, -1)
    val nextFormControls = formControls.mapNotNull { fc ->
        shiftKey(fc.targetCell)?.let { fc.copy(targetCell = it) }
    }
    val nextHeights = rowHeightsDp.entries.filter { it.key != targetRow }.associate { (r, h) ->
        (if (r > targetRow) r - 1 else r) to h
    }
    val deletedFilterHeader = hasFilter && targetRow == filterHeaderRow
    val nextFilterRow = if (filterHeaderRow > targetRow) filterHeaderRow - 1 else filterHeaderRow
    val nextPageSetup = pageSetup.copy(
        printArea = shiftPrintAreaRef(pageSetup.printArea, isRow = true, atIndex = targetRow, delta = -1),
        pageBreaks = shiftIndexSet(pageSetup.pageBreaks, targetRow, -1)
    )
    return copy(
        cells = nextCells, styles = nextStyles, comments = nextComments, links = nextLinks,
        checkboxes = nextChecks, validations = nextValidations, sparklines = nextSparklines,
        merged = nextMerged, hiddenRows = nextHiddenRows, groupedRows = nextGroupedRows,
        formControls = nextFormControls, rowHeightsDp = nextHeights,
        hasFilter = if (deletedFilterHeader) false else hasFilter,
        filterHeaderRow = if (deletedFilterHeader) 0 else nextFilterRow,
        filterColumn = if (deletedFilterHeader) null else filterColumn,
        filterQuery = if (deletedFilterHeader) null else filterQuery,
        filterSelectedValues = if (deletedFilterHeader) null else filterSelectedValues,
        pageSetup = nextPageSetup
    )
}

fun WsSheetData.insertColAt(targetCol: Int): WsSheetData {
    // Shift cell key right by one column for all columns at or right of targetCol
    fun shiftKey(k: String): String? {
        val pos = wsParseCellKey(k) ?: return null
        val newC = if (pos.second >= targetCol) pos.second + 1 else pos.second
        return wsCellKey(pos.first, newC)
    }
    val nextCells = cells.mapNotNull { (k, v) ->
        shiftKey(k)?.let { nk -> nk to if (v.startsWith("=")) wsShiftFormulaRefs(v, isRow = false, atIndex = targetCol, delta = 1) else v }
    }.toMap()
    val nextStyles = styles.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextComments = comments.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextLinks = links.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextChecks = checkboxes.mapNotNull(::shiftKey).toSet()
    val nextValidations = validations.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextSparklines = sparklines.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextMerged = shiftMergedCols(merged, targetCol, 1)
    val nextHiddenCols = shiftIndexSet(hiddenCols, targetCol, 1)
    val nextGroupedCols = shiftIndexSet(groupedCols, targetCol, 1)
    val nextCondRules = condRules.map { rule ->
        if (rule.colIndex >= targetCol) rule.copy(colIndex = rule.colIndex + 1) else rule
    }
    val nextFormControls = formControls.map { fc ->
        shiftKey(fc.targetCell)?.let { fc.copy(targetCell = it) } ?: fc
    }
    val nextWidths = colWidthsDp.mapKeys { (c, _) -> if (c >= targetCol) c + 1 else c }
    val nextFilterCol = filterColumn?.let { if (it >= targetCol) it + 1 else it }
    val nextSlicerCol = slicerColumn?.let { if (it >= targetCol) it + 1 else it }
    val nextPageSetup = pageSetup.copy(
        printArea = shiftPrintAreaRef(pageSetup.printArea, isRow = false, atIndex = targetCol, delta = 1),
        colPageBreaks = shiftIndexSet(pageSetup.colPageBreaks, targetCol, 1)
    )
    return copy(
        cells = nextCells, styles = nextStyles, comments = nextComments, links = nextLinks,
        checkboxes = nextChecks, validations = nextValidations, sparklines = nextSparklines,
        merged = nextMerged, hiddenCols = nextHiddenCols, groupedCols = nextGroupedCols,
        condRules = nextCondRules, formControls = nextFormControls, colWidthsDp = nextWidths,
        filterColumn = nextFilterCol, slicerColumn = nextSlicerCol, pageSetup = nextPageSetup
    )
}

fun WsSheetData.deleteColAt(targetCol: Int): WsSheetData {
    // Drop keys on targetCol and shift columns to the right left by one
    fun shiftKey(k: String): String? {
        val pos = wsParseCellKey(k) ?: return null
        if (pos.second == targetCol) return null
        val newC = if (pos.second > targetCol) pos.second - 1 else pos.second
        return wsCellKey(pos.first, newC)
    }
    val nextCells = cells.mapNotNull { (k, v) ->
        shiftKey(k)?.let { nk -> nk to if (v.startsWith("=")) wsShiftFormulaRefs(v, isRow = false, atIndex = targetCol, delta = -1) else v }
    }.toMap()
    val nextStyles = styles.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextComments = comments.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextLinks = links.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextChecks = checkboxes.mapNotNull(::shiftKey).toSet()
    val nextValidations = validations.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextSparklines = sparklines.mapNotNull { (k, v) -> shiftKey(k)?.let { it to v } }.toMap()
    val nextMerged = shiftMergedCols(merged, targetCol, -1)
    val nextHiddenCols = shiftIndexSet(hiddenCols, targetCol, -1)
    val nextGroupedCols = shiftIndexSet(groupedCols, targetCol, -1)
    val nextCondRules = condRules.mapNotNull { rule ->
        when {
            rule.colIndex == targetCol -> null
            rule.colIndex > targetCol -> rule.copy(colIndex = rule.colIndex - 1)
            else -> rule
        }
    }
    val nextFormControls = formControls.mapNotNull { fc ->
        shiftKey(fc.targetCell)?.let { fc.copy(targetCell = it) }
    }
    val nextWidths = colWidthsDp.entries.filter { it.key != targetCol }.associate { (c, w) ->
        (if (c > targetCol) c - 1 else c) to w
    }
    val nextFilterCol = filterColumn?.let {
        when {
            it == targetCol -> null
            it > targetCol -> it - 1
            else -> it
        }
    }
    val nextSlicerCol = slicerColumn?.let {
        when {
            it == targetCol -> null
            it > targetCol -> it - 1
            else -> it
        }
    }
    val nextPageSetup = pageSetup.copy(
        printArea = shiftPrintAreaRef(pageSetup.printArea, isRow = false, atIndex = targetCol, delta = -1),
        colPageBreaks = shiftIndexSet(pageSetup.colPageBreaks, targetCol, -1)
    )
    return copy(
        cells = nextCells, styles = nextStyles, comments = nextComments, links = nextLinks,
        checkboxes = nextChecks, validations = nextValidations, sparklines = nextSparklines,
        merged = nextMerged, hiddenCols = nextHiddenCols, groupedCols = nextGroupedCols,
        condRules = nextCondRules, formControls = nextFormControls, colWidthsDp = nextWidths,
        filterColumn = nextFilterCol,
        filterSelectedValues = if (nextFilterCol == null) null else filterSelectedValues,
        slicerColumn = nextSlicerCol, pageSetup = nextPageSetup
    )
}

fun WsSheetData.clearRowAt(targetRow: Int): WsSheetData = copy(
    cells = cells.filterKeys { wsParseCellKey(it)?.first != targetRow }
)

fun WsSheetData.clearColAt(targetCol: Int): WsSheetData = copy(
    cells = cells.filterKeys { wsParseCellKey(it)?.second != targetCol }
)

fun WsSheetData.clearRowRange(range: IntRange): WsSheetData = copy(
    cells = cells.filterKeys { wsParseCellKey(it)?.first !in range }
)

fun WsSheetData.clearColRange(range: IntRange): WsSheetData = copy(
    cells = cells.filterKeys { wsParseCellKey(it)?.second !in range }
)

// Clears cell values inside a rectangular range without wiping formatting
fun WsSheetData.clearCellRange(range: WsCellRange): WsSheetData {
    val n = range.normalized()
    return copy(
        cells = cells.filterKeys { k ->
            val pos = wsParseCellKey(k) ?: return@filterKeys true
            !(pos.first in n.startRow..n.endRow && pos.second in n.startCol..n.endCol)
        }
    )
}

// Clears styles only inside a rectangular range while keeping cell values intact
fun WsSheetData.clearCellRangeFormat(range: WsCellRange): WsSheetData {
    val n = range.normalized()
    return copy(
        styles = styles.filterKeys { k ->
            val pos = wsParseCellKey(k) ?: return@filterKeys true
            !(pos.first in n.startRow..n.endRow && pos.second in n.startCol..n.endCol)
        }
    )
}

// Clears formatting only for a single row while preserving values
fun WsSheetData.clearRowFormat(targetRow: Int): WsSheetData = copy(
    styles = styles.filterKeys { wsParseCellKey(it)?.first != targetRow }
)

// Clears formatting only for a single column while preserving values
fun WsSheetData.clearColFormat(targetCol: Int): WsSheetData = copy(
    styles = styles.filterKeys { wsParseCellKey(it)?.second != targetCol }
)

// Clears formatting only across a row range while preserving values
fun WsSheetData.clearRowRangeFormat(range: IntRange): WsSheetData = copy(
    styles = styles.filterKeys { wsParseCellKey(it)?.first !in range }
)

// Clears formatting only across a column range while preserving values
fun WsSheetData.clearColRangeFormat(range: IntRange): WsSheetData = copy(
    styles = styles.filterKeys { wsParseCellKey(it)?.second !in range }
)

// Merges a rectangular range into a single spanned region, centering the origin cell when requested
fun WsSheetData.mergeCellRange(range: WsCellRange, centerAlign: Boolean = true): WsSheetData {
    val n = range.normalized()
    if (n.isSingleCell) return this
    val region = WsMergedRegion(n.startRow, n.startCol, n.endRow, n.endCol)
    val originKey = wsCellKey(n.startRow, n.startCol)
    val nextMerged = merged.filterNot { m ->
        m.startRow <= n.endRow && m.endRow >= n.startRow && m.startCol <= n.endCol && m.endCol >= n.startCol
    } + region
    val nextStyles = if (centerAlign) {
        val cur = styles[originKey] ?: WsCellStyle()
        styles + (originKey to cur.copy(hAlign = WsHAlign.CENTER))
    } else styles
    return copy(merged = nextMerged, styles = nextStyles)
}

fun WsSheetData.deleteRowRange(range: IntRange): WsSheetData {
    var cur = this
    for (r in range.sortedDescending()) {
        cur = cur.deleteRowAt(r)
    }
    return cur
}

fun WsSheetData.deleteColRange(range: IntRange): WsSheetData {
    var cur = this
    for (c in range.sortedDescending()) {
        cur = cur.deleteColAt(c)
    }
    return cur
}

fun WsSheetData.sortByColumn(targetCol: Int, ascending: Boolean): WsSheetData {
    val populatedRows = cells.keys.mapNotNull { wsParseCellKey(it)?.first }.distinct().sorted()
    if (populatedRows.size <= 1) return this
    // Keep header rows fixed when AutoFilter is active, row 0 has bold/fill header styling, or row 0 is text above numeric data
    val firstRow = populatedRows.first()
    val firstRowStyledHeader = firstRow == 0 && (
        styles.entries.any { (k, st) -> wsParseCellKey(k)?.first == 0 && (st.bold || st.fillColor != null) }
    )
    val hasNumericBelow = populatedRows.drop(1).any { cells[wsCellKey(it, targetCol)]?.toDoubleOrNull() != null }
    val hasHeader = (hasFilter && populatedRows.any { it <= filterHeaderRow }) ||
        firstRowStyledHeader ||
        (firstRow == 0 && cells[wsCellKey(0, targetCol)]?.toDoubleOrNull() == null && hasNumericBelow)
    val sortableRows = when {
        hasFilter -> populatedRows.filter { it > filterHeaderRow }
        hasHeader -> populatedRows.drop(1)
        else -> populatedRows
    }
    if (sortableRows.size <= 1) return this
    val rowValues = sortableRows.map { r -> r to cells[wsCellKey(r, targetCol)].orEmpty() }
    val sortedPairs = rowValues.sortedWith { a, b ->
        val an = a.second.toDoubleOrNull()
        val bn = b.second.toDoubleOrNull()
        val cmp = if (an != null && bn != null) an.compareTo(bn)
        else a.second.lowercase().compareTo(b.second.lowercase())
        if (ascending) cmp else -cmp
    }
    val rowMapping = sortedPairs.mapIndexed { idx, pair -> pair.first to sortableRows[idx] }.toMap()
    // Remap every row-keyed metadata map (cells, styles, comments, links, checkboxes, validations, sparklines)
    fun remapKey(k: String): String? {
        val pos = wsParseCellKey(k) ?: return null
        return wsCellKey(rowMapping[pos.first] ?: pos.first, pos.second)
    }
    val nextCells = cells.mapNotNull { (k, v) -> remapKey(k)?.let { it to v } }.toMap()
    val nextStyles = styles.mapNotNull { (k, v) -> remapKey(k)?.let { it to v } }.toMap()
    val nextComments = comments.mapNotNull { (k, v) -> remapKey(k)?.let { it to v } }.toMap()
    val nextLinks = links.mapNotNull { (k, v) -> remapKey(k)?.let { it to v } }.toMap()
    val nextChecks = checkboxes.mapNotNull(::remapKey).toSet()
    val nextValidations = validations.mapNotNull { (k, v) -> remapKey(k)?.let { it to v } }.toMap()
    val nextSparklines = sparklines.mapNotNull { (k, v) -> remapKey(k)?.let { it to v } }.toMap()
    return copy(
        cells = nextCells,
        styles = nextStyles,
        comments = nextComments,
        links = nextLinks,
        checkboxes = nextChecks,
        validations = nextValidations,
        sparklines = nextSparklines
    )
}

fun WsSheetData.autoFitCol(targetCol: Int): WsSheetData {
    val maxLen = cells.entries
        .filter { wsParseCellKey(it.key)?.second == targetCol }
        .maxOfOrNull { it.value.length } ?: 6
    val fitted = (maxLen * 8.5f + 18f).coerceIn(56f, 220f)
    return copy(colWidthsDp = colWidthsDp + (targetCol to fitted))
}

fun WsSheetData.autoFitRow(targetRow: Int): WsSheetData {
    val maxLines = cells.entries
        .filter { wsParseCellKey(it.key)?.first == targetRow }
        .maxOfOrNull { it.value.count { ch -> ch == '\n' } + 1 } ?: 1
    val fontMax = styles.entries
        .filter { wsParseCellKey(it.key)?.first == targetRow }
        .maxOfOrNull { it.value.fontSize } ?: 11
    val fitted = (maxLines * (fontMax + 9f) + 6f).coerceIn(24f, 96f)
    return copy(rowHeightsDp = rowHeightsDp + (targetRow to fitted))
}

// Detects the true column-header row for AutoFilter when the user's cursor sits on an empty row or single-cell title banner
fun WsSheetData.detectBestFilterHeaderRow(selectedRow: Int): Int {
    val populatedByRow = mutableMapOf<Int, MutableSet<Int>>()
    cells.forEach { (key, value) ->
        if (value.isNotBlank()) {
            val pos = wsParseCellKey(key) ?: return@forEach
            populatedByRow.getOrPut(pos.first) { mutableSetOf() }.add(pos.second)
        }
    }
    if (populatedByRow.isEmpty()) return selectedRow
    val maxDistinctCols = populatedByRow.values.maxOfOrNull { it.size } ?: 1
    val requiredCols = if (maxDistinctCols >= 2) 2 else 1
    if ((populatedByRow[selectedRow]?.size ?: 0) >= requiredCols) {
        return selectedRow
    }
    // Scan top rows for the first multi-column header band (skipping single-cell title banners)
    val maxScanRow = minOf(15, populatedByRow.keys.maxOrNull() ?: 0)
    for (r in 0..maxScanRow) {
        val cols = populatedByRow[r] ?: continue
        if (cols.size >= requiredCols) {
            return r
        }
    }
    return populatedByRow.keys.minOrNull() ?: selectedRow
}

// Auto-detects contiguous numeric cells directly above or left of (row, col) for AutoSum
fun WsSheetData.autoDetectRange(row: Int, col: Int, evaluated: Map<String, String>): String {
    // Check directly above
    var top = row - 1
    while (top >= 0) {
        val k = wsCellKey(top, col)
        val v = evaluated[k] ?: cells[k]
        if (v?.toDoubleOrNull() != null) top-- else break
    }
    if (top < row - 1) {
        return "${wsCellKey(top + 1, col)}:${wsCellKey(row - 1, col)}"
    }
    // Otherwise check directly left
    var left = col - 1
    while (left >= 0) {
        val k = wsCellKey(row, left)
        val v = evaluated[k] ?: cells[k]
        if (v?.toDoubleOrNull() != null) left-- else break
    }
    if (left < col - 1) {
        return "${wsCellKey(row, left + 1)}:${wsCellKey(row, col - 1)}"
    }
    return "A1:A5"
}

// Finds all cell references referenced by a formula
fun wsExtractPrecedents(formula: String): Set<String> {
    if (!formula.startsWith("=")) return emptySet()
    val out = mutableSetOf<String>()
    // Ranges A1:B5
    Regex("([A-Za-z]+[0-9]+):([A-Za-z]+[0-9]+)").findAll(formula).forEach { m ->
        val s = wsParseCellKey(m.groupValues[1]) ?: return@forEach
        val e = wsParseCellKey(m.groupValues[2]) ?: return@forEach
        for (r in minOf(s.first, e.first)..maxOf(s.first, e.first)) {
            for (c in minOf(s.second, e.second)..maxOf(s.second, e.second)) {
                out.add(wsCellKey(r, c))
            }
        }
    }
    // Single refs
    Regex("\\b([A-Za-z]+[0-9]+)\\b").findAll(formula).forEach { m ->
        out.add(m.groupValues[1].uppercase())
    }
    return out
}

// Finds all formula cells depending on targetKey
fun WsSheetData.findDependents(targetKey: String): Set<String> {
    val clean = targetKey.uppercase()
    return cells.entries
        .filter { it.value.startsWith("=") && clean in wsExtractPrecedents(it.value) }
        .map { it.key.uppercase() }
        .toSet()
}

// Finds all cells evaluating to formula errors (#REF!, #DIV/0!, #VALUE!, #NAME?, #NUM!, #N/A)
fun wsFindFormulaErrors(sheet: WsSheetData, evaluated: Map<String, String>): List<Pair<String, String>> {
    val errorCodes = setOf("#REF!", "#DIV/0!", "#VALUE!", "#NAME?", "#NUM!", "#N/A", "#SPILL!")
    return sheet.cells.keys.mapNotNull { key ->
        val v = evaluated[key] ?: return@mapNotNull null
        if (errorCodes.any { v.startsWith(it) }) key to v else null
    }.sortedBy { wsParseCellKey(it.first)?.first ?: 0 }
}

// Removes duplicate rows based on content signature across all columns while preserving all metadata
fun WsSheetData.removeDuplicateRows(): Pair<WsSheetData, Int> {
    val rows = cells.keys.mapNotNull { wsParseCellKey(it)?.first }.distinct().sorted()
    val seen = mutableSetOf<String>()
    val duplicateRows = mutableListOf<Int>()
    val cols = cells.keys.mapNotNull { wsParseCellKey(it)?.second }.distinct().sorted()
    rows.forEach { r ->
        val vals = cols.map { c -> cells[wsCellKey(r, c)].orEmpty().trim().lowercase() }
        if (vals.none { it.isNotEmpty() }) return@forEach
        val sig = vals.joinToString("\u0001")
        if (!seen.add(sig)) {
            duplicateRows.add(r)
        }
    }
    if (duplicateRows.isEmpty()) return this to 0
    // Delete duplicates bottom-up using deleteRowAt so gaps, formulas, comments, links, and validations stay intact
    var updated = this
    for (dupRow in duplicateRows.sortedDescending()) {
        updated = updated.deleteRowAt(dupRow)
    }
    return updated to duplicateRows.size
}

// Splits a delimited column into adjacent columns without clipping past column P
fun WsSheetData.textToColumns(targetCol: Int, delimiter: String): Pair<WsSheetData, Int> {
    if (delimiter.isEmpty()) return this to 0
    val nextCells = cells.toMutableMap()
    var count = 0
    val maxTargetCol = 100
    val targetRows = cells.keys.mapNotNull { wsParseCellKey(it) }.filter { it.second == targetCol }.map { it.first }
    targetRows.forEach { r ->
        val raw = cells[wsCellKey(r, targetCol)] ?: return@forEach
        if (!raw.contains(delimiter)) return@forEach
        val parts = raw.split(delimiter).map { it.trim() }
        parts.forEachIndexed { offset, part ->
            if (targetCol + offset < maxTargetCol) {
                nextCells[wsCellKey(r, targetCol + offset)] = part
            }
        }
        count++
    }
    return copy(cells = nextCells) to count
}

// Pattern-aware Flash Fill (uppercase/lowercase/title-case or prefix/suffix from neighbor col)
fun WsSheetData.flashFillColumn(targetCol: Int): Pair<WsSheetData, Int> {
    val srcCol = (targetCol - 1).coerceAtLeast(0)
    if (srcCol == targetCol) return this to 0
    val sampleRow = cells.keys.mapNotNull { wsParseCellKey(it) }
        .filter { it.second == targetCol && cells[wsCellKey(it.first, srcCol)]?.isNotBlank() == true }
        .minByOrNull { it.first }?.first ?: return this to 0
    val srcSample = cells[wsCellKey(sampleRow, srcCol)].orEmpty()
    val dstSample = cells[wsCellKey(sampleRow, targetCol)].orEmpty()
    if (srcSample.isEmpty() || dstSample.isEmpty()) return this to 0

    val transform: (String) -> String = when {
        dstSample == srcSample.uppercase() -> { s -> s.uppercase() }
        dstSample == srcSample.lowercase() -> { s -> s.lowercase() }
        dstSample == srcSample.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } } ->
            { s -> s.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } } }
        dstSample.contains(" ") && srcSample.contains(" ") && dstSample == srcSample.substringBefore(" ") ->
            { s -> s.substringBefore(" ") }
        dstSample.contains(" ") && srcSample.contains(" ") && dstSample == srcSample.substringAfter(" ") ->
            { s -> s.substringAfter(" ") }
        else -> {
            val prefix = dstSample.substringBefore(srcSample, "")
            val suffix = dstSample.substringAfter(srcSample, "")
            val fn: (String) -> String = { s -> "$prefix$s$suffix" }
            fn
        }
    }

    val nextCells = cells.toMutableMap()
    var filled = 0
    cells.keys.mapNotNull { wsParseCellKey(it) }.filter { it.second == srcCol }.forEach { (r, _) ->
        if (r == sampleRow) return@forEach
        val v = cells[wsCellKey(r, srcCol)].orEmpty()
        if (v.isNotBlank() && nextCells[wsCellKey(r, targetCol)].isNullOrBlank()) {
            nextCells[wsCellKey(r, targetCol)] = transform(v)
            filled++
        }
    }
    return copy(cells = nextCells) to filled
}

// Applies clean formatted Table styling to active data block
fun WsSheetData.applyFormattedTable(
    headerBg: Color,
    headerFg: Color,
    stripeBg: Color
): WsSheetData {
    val rows = cells.keys.mapNotNull { wsParseCellKey(it)?.first }
    val cols = cells.keys.mapNotNull { wsParseCellKey(it)?.second }
    val minR = rows.minOrNull() ?: 0
    val maxR = (rows.maxOrNull() ?: 4).coerceAtLeast(minR + 1)
    val minC = cols.minOrNull() ?: 0
    val maxC = (cols.maxOrNull() ?: 3).coerceAtLeast(minC + 1)
    val nextStyles = styles.toMutableMap()
    for (r in minR..maxR) {
        for (c in minC..maxC) {
            val k = wsCellKey(r, c)
            val prev = nextStyles[k] ?: WsCellStyle()
            nextStyles[k] = when {
                r == minR -> prev.copy(bold = true, fillColor = headerBg, textColor = headerFg, borderAll = true, borderMode = WsBorderMode.ALL)
                (r - minR) % 2 == 0 -> prev.copy(fillColor = stripeBg, borderAll = true, borderMode = WsBorderMode.ALL)
                else -> prev.copy(borderAll = true, borderMode = WsBorderMode.ALL)
            }
        }
    }
    return copy(styles = nextStyles, hasFilter = true)
}

// Builds a real live Chart from sheet numeric column (and optional label column to its left)
fun WsSheetData.buildChartFromColumn(
    type: WsChartType,
    targetCol: Int,
    evaluated: Map<String, String>
): WsEmbeddedChart {
    val labelCol = if (targetCol > 0) targetCol - 1 else 0
    val rows = cells.keys.mapNotNull { wsParseCellKey(it)?.first }.distinct().sorted()
    val labels = mutableListOf<String>()
    val values = mutableListOf<Double>()
    rows.forEach { r ->
        val k = wsCellKey(r, targetCol)
        val num = (evaluated[k] ?: cells[k])?.toDoubleOrNull() ?: return@forEach
        val lbl = if (labelCol != targetCol) (evaluated[wsCellKey(r, labelCol)] ?: cells[wsCellKey(r, labelCol)]).orEmpty().ifBlank { "R${r + 1}" }
        else "R${r + 1}"
        labels.add(lbl.take(10))
        values.add(num)
    }
    // Keep empty series honest instead of injecting placeholder sample numbers
    val header = cells[wsCellKey(0, targetCol)].takeIf { !it.isNullOrBlank() && it.toDoubleOrNull() == null }
        ?: "Col ${wsColLetter(targetCol)}"
    return WsEmbeddedChart(
        id = "chart_${System.currentTimeMillis()}",
        type = type,
        title = "$header (${type.label})",
        labels = labels.take(12),
        values = values.take(12),
        sourceCol = targetCol
    )
}

// Builds a real Pivot summary sheet grouping labelCol -> SUM & COUNT of valueCol
fun WsSheetData.buildPivotSheet(name: String, labelCol: Int, valueCol: Int, evaluated: Map<String, String>): WsSheetData {
    val grouped = linkedMapOf<String, MutableList<Double>>()
    val rows = cells.keys.mapNotNull { wsParseCellKey(it)?.first }.distinct().sorted()
    rows.forEach { r ->
        val num = (evaluated[wsCellKey(r, valueCol)] ?: cells[wsCellKey(r, valueCol)])?.toDoubleOrNull() ?: return@forEach
        val key = (evaluated[wsCellKey(r, labelCol)] ?: cells[wsCellKey(r, labelCol)]).orEmpty().ifBlank { "(Blank)" }
        grouped.getOrPut(key) { mutableListOf() }.add(num)
    }
    val outCells = mutableMapOf("A1" to "Category", "B1" to "Count", "C1" to "Sum", "D1" to "Average")
    val outStyles = mutableMapOf<String, WsCellStyle>()
    listOf("A1", "B1", "C1", "D1").forEach {
        outStyles[it] = WsCellStyle(bold = true, fillColor = Color(0xFFE6F4EA), borderAll = true, borderMode = WsBorderMode.ALL)
    }
    var r = 1
    grouped.forEach { (cat, nums) ->
        outCells[wsCellKey(r, 0)] = cat
        outCells[wsCellKey(r, 1)] = nums.size.toString()
        outCells[wsCellKey(r, 2)] = formatCleanNum(nums.sum())
        outCells[wsCellKey(r, 3)] = formatCleanNum(nums.average())
        r++
    }
    if (r > 1) {
        outCells[wsCellKey(r, 0)] = "Grand Total"
        outCells[wsCellKey(r, 1)] = "=SUM(B2:B$r)"
        outCells[wsCellKey(r, 2)] = "=SUM(C2:C$r)"
        // Compute true weighted overall average (total sum / total count) instead of averaging group averages
        outCells[wsCellKey(r, 3)] = "=IF(B${r + 1}=0,0,C${r + 1}/B${r + 1})"
        for (c in 0..3) {
            outStyles[wsCellKey(r, c)] = WsCellStyle(bold = true, fillColor = Color(0xFFF3F4F6), borderAll = true, borderMode = WsBorderMode.ALL)
        }
    }
    return WsSheetData(id = "pivot_${System.currentTimeMillis()}", name = name, cells = outCells, styles = outStyles)
}

// Builds a real Linear Regression Forecast sheet from numeric series
fun WsSheetData.buildForecastSheet(name: String, valueCol: Int, evaluated: Map<String, String>): WsSheetData {
    val rows = cells.keys.mapNotNull { wsParseCellKey(it)?.first }.distinct().sorted()
    val nums = rows.mapNotNull { r -> (evaluated[wsCellKey(r, valueCol)] ?: cells[wsCellKey(r, valueCol)])?.toDoubleOrNull() }
    val outCells = mutableMapOf("A1" to "Period", "B1" to "Actual", "C1" to "Forecast")
    val outStyles = mutableMapOf<String, WsCellStyle>()
    listOf("A1", "B1", "C1").forEach {
        outStyles[it] = WsCellStyle(bold = true, fillColor = Color(0xFFE8F0FE), borderAll = true, borderMode = WsBorderMode.ALL)
    }
    // Require at least 2 real numeric observations instead of fabricating dummy sample series
    if (nums.size < 2) {
        outCells["A2"] = "Note"
        outCells["B2"] = "Need at least 2 numeric values in column ${wsColLetter(valueCol)}"
        return WsSheetData(id = "fc_${System.currentTimeMillis()}", name = name, cells = outCells, styles = outStyles)
    }
    val n = nums.size.toDouble()
    val xs = nums.indices.map { it + 1.0 }
    val meanX = xs.average()
    val meanY = nums.average()
    val num = xs.zip(nums).sumOf { (x, y) -> (x - meanX) * (y - meanY) }
    val den = xs.sumOf { (it - meanX).pow(2) }.takeIf { it > 0.0 } ?: 1.0
    val slope = num / den
    val intercept = meanY - slope * meanX

    nums.forEachIndexed { idx, v ->
        outCells[wsCellKey(idx + 1, 0)] = "P${idx + 1}"
        outCells[wsCellKey(idx + 1, 1)] = formatCleanNum(v)
    }
    for (step in 1..4) {
        val x = n + step
        val row = nums.size + step
        outCells[wsCellKey(row, 0)] = "P${x.toInt()} (Est)"
        outCells[wsCellKey(row, 2)] = formatCleanNum(intercept + slope * x)
        outStyles[wsCellKey(row, 2)] = WsCellStyle(bold = true, textColor = Color(0xFF1D4ED8))
    }
    return WsSheetData(id = "fc_${System.currentTimeMillis()}", name = name, cells = outCells, styles = outStyles)
}

// Builds a real Descriptive Statistics sheet (Data Analysis ToolPak!)
fun WsSheetData.buildStatsSheet(name: String, valueCol: Int, evaluated: Map<String, String>): WsSheetData {
    val rows = cells.keys.mapNotNull { wsParseCellKey(it)?.first }.distinct().sorted()
    val nums = rows.mapNotNull { r -> (evaluated[wsCellKey(r, valueCol)] ?: cells[wsCellKey(r, valueCol)])?.toDoubleOrNull() }.sorted()
    val stats = if (nums.isEmpty()) {
        listOf("Note" to "No numeric values in column ${wsColLetter(valueCol)}")
    } else {
        val mean = nums.average()
        val median = if (nums.size % 2 == 1) nums[nums.size / 2] else (nums[nums.size / 2 - 1] + nums[nums.size / 2]) / 2.0
        val variance = if (nums.size > 1) nums.sumOf { (it - mean).pow(2) } / (nums.size - 1) else 0.0
        val stdDev = sqrt(variance)
        listOf(
            "Column" to wsColLetter(valueCol),
            "Count" to nums.size.toString(),
            "Sum" to formatCleanNum(nums.sum()),
            "Mean" to formatCleanNum(mean),
            "Median" to formatCleanNum(median),
            "Minimum" to formatCleanNum(nums.first()),
            "Maximum" to formatCleanNum(nums.last()),
            "Range" to formatCleanNum(nums.last() - nums.first()),
            "Std Dev" to formatCleanNum(stdDev),
            "Variance" to formatCleanNum(variance)
        )
    }
    val outCells = mutableMapOf("A1" to "Metric", "B1" to "Value")
    val outStyles = mutableMapOf(
        "A1" to WsCellStyle(bold = true, fillColor = Color(0xFFE6F4EA), borderAll = true),
        "B1" to WsCellStyle(bold = true, fillColor = Color(0xFFE6F4EA), borderAll = true)
    )
    stats.forEachIndexed { i, (m, v) ->
        outCells[wsCellKey(i + 1, 0)] = m
        outCells[wsCellKey(i + 1, 1)] = v
        outStyles[wsCellKey(i + 1, 0)] = WsCellStyle(bold = true)
    }
    return WsSheetData(id = "stat_${System.currentTimeMillis()}", name = name, cells = outCells, styles = outStyles)
}

// Goal Seek solver: evaluates candidate values through the full FormulaEngine using secant iteration
fun WsSheetData.solveGoalSeek(formulaKey: String, inputKey: String, target: Double): Double? {
    val normFormulaKey = formulaKey.uppercase()
    val normInputKey = inputKey.uppercase()
    val formula = cells[normFormulaKey] ?: return null
    if (!formula.startsWith("=")) return null
    fun evalAt(x: Double): Double? {
        val updatedCells = cells.toMutableMap().apply { put(normInputKey, x.toString()) }
        return try {
            val tempSheet = shree.office.model.Worksheet(
                id = id,
                name = name,
                cells = updatedCells.mapValues { (_, v) -> shree.office.model.SheetCell(rawValue = v) }
            )
            val tempWb = shree.office.model.SheetWorkbook(
                sheets = listOf(tempSheet),
                namedRanges = namedRanges
            )
            val evaluated = FormulaEngine(tempWb).evaluateCell(0, normFormulaKey).asPlainString()
            evaluated.toDoubleOrNull() ?: evaluateSimpleFormula(formula, updatedCells)?.toDoubleOrNull()
        } catch (_: Exception) {
            evaluateSimpleFormula(formula, updatedCells)?.toDoubleOrNull()
        }
    }
    var x = cells[normInputKey]?.toDoubleOrNull() ?: 1.0
    var converged = false
    repeat(40) {
        val fx = evalAt(x) ?: return null
        val err = fx - target
        if (abs(err) < 1e-4) {
            converged = true
            return (x * 10000.0).roundToInt() / 10000.0
        }
        val h = maxOf(abs(x) * 1e-4, 1e-4)
        val fxh = evalAt(x + h) ?: return null
        val slope = (fxh - fx) / h
        if (abs(slope) < 1e-9 || slope.isNaN() || slope.isInfinite()) return null
        val nextX = x - err / slope
        if (nextX.isNaN() || nextX.isInfinite()) return null
        x = nextX
    }
    val finalFx = evalAt(x) ?: return null
    val tol = maxOf(1e-2, abs(target) * 1e-3)
    if (!converged && abs(finalFx - target) > tol) return null
    return (x * 10000.0).roundToInt() / 10000.0
}

// Inserts multiple blank rows at targetRow by reusing insertRowAt
fun WsSheetData.insertRowsAt(targetRow: Int, count: Int): WsSheetData {
    var cur = this
    repeat(count.coerceIn(1, 20)) { cur = cur.insertRowAt(targetRow) }
    return cur
}

// Inserts multiple blank columns at targetCol by reusing insertColAt
fun WsSheetData.insertColsAt(targetCol: Int, count: Int): WsSheetData {
    var cur = this
    repeat(count.coerceIn(1, 20)) { cur = cur.insertColAt(targetCol) }
    return cur
}

// Unique values in a column strictly below filterHeaderRow for Filter dropdown & Slicer chips
fun WsSheetData.uniqueValuesInCol(col: Int, evaluated: Map<String, String>): List<String> {
    val rows = cells.keys.mapNotNull { wsParseCellKey(it)?.first }.distinct().sorted()
    val startRow = (if (hasFilter) filterHeaderRow + 1 else if (rows.firstOrNull() == 0 && cells[wsCellKey(0, col)]?.toDoubleOrNull() == null) 1 else 0)
    return rows.filter { it >= startRow }
        .mapNotNull { r -> (evaluated[wsCellKey(r, col)] ?: cells[wsCellKey(r, col)])?.trim()?.takeIf { it.isNotEmpty() } }
        .distinct()
        .take(200)
}

fun wsFormatCleanNum(v: Double): String = formatCleanNum(v)

data class WsSelectionStats(
    val count: Int,
    val numericCount: Int,
    val sum: Double,
    val avg: Double,
    val min: Double,
    val max: Double
)

fun WsSheetData.computeRangeMathStats(
    selectedRowRange: IntRange?,
    selectedColRange: IntRange?,
    selectAll: Boolean,
    evaluated: Map<String, String>,
    selectedCellRange: WsCellRange? = null
): WsSelectionStats? {
    val normCellRange = selectedCellRange?.normalized()?.takeUnless { it.isSingleCell }
    val keys = when {
        selectAll -> cells.keys
        normCellRange != null -> cells.keys.filter { k ->
            val pos = wsParseCellKey(k) ?: return@filter false
            pos.first in normCellRange.startRow..normCellRange.endRow &&
                pos.second in normCellRange.startCol..normCellRange.endCol
        }
        selectedRowRange != null -> cells.keys.filter { wsParseCellKey(it)?.first in selectedRowRange }
        selectedColRange != null -> cells.keys.filter { wsParseCellKey(it)?.second in selectedColRange }
        else -> return null
    }
    val nonEmpty = keys.count { (evaluated[it] ?: cells[it]).orEmpty().isNotBlank() }
    val nums = keys.mapNotNull { k -> (evaluated[k] ?: cells[k])?.toDoubleOrNull() }
    if (nonEmpty == 0 && nums.isEmpty()) return null
    return if (nums.isNotEmpty()) {
        WsSelectionStats(
            count = nonEmpty,
            numericCount = nums.size,
            sum = nums.sum(),
            avg = nums.average(),
            min = nums.minOrNull() ?: 0.0,
            max = nums.maxOrNull() ?: 0.0
        )
    } else {
        WsSelectionStats(
            count = nonEmpty,
            numericCount = 0,
            sum = 0.0,
            avg = 0.0,
            min = 0.0,
            max = 0.0
        )
    }
}

// Live selection stats shown in Bottom Status Bar (Sum / Avg / Count)
fun WsSheetData.computeSelectionStatus(
    selectedRow: Int,
    selectedCol: Int,
    selectedFullRow: Int?,
    selectedFullCol: Int?,
    selectAll: Boolean,
    evaluated: Map<String, String>,
    selectedRowRange: IntRange? = null,
    selectedColRange: IntRange? = null,
    selectedCellRange: WsCellRange? = null
): String {
    val normCellRange = selectedCellRange?.normalized()?.takeUnless { it.isSingleCell }
    val effectiveRowRange = selectedRowRange ?: selectedFullRow?.let { it..it }
    val effectiveColRange = selectedColRange ?: selectedFullCol?.let { it..it }
    val keys = when {
        selectAll -> cells.keys
        normCellRange != null -> cells.keys.filter { k ->
            val pos = wsParseCellKey(k) ?: return@filter false
            pos.first in normCellRange.startRow..normCellRange.endRow &&
                pos.second in normCellRange.startCol..normCellRange.endCol
        }
        effectiveRowRange != null -> cells.keys.filter { wsParseCellKey(it)?.first in effectiveRowRange }
        effectiveColRange != null -> cells.keys.filter { wsParseCellKey(it)?.second in effectiveColRange }
        else -> {
            val k = wsCellKey(selectedRow, selectedCol)
            val note = comments[k]
            if (!note.isNullOrBlank()) return "Note: ${note.take(24)}"
            return "Ready • $k"
        }
    }
    val nums = keys.mapNotNull { k -> (evaluated[k] ?: cells[k])?.toDoubleOrNull() }
    val nonEmpty = keys.count { (evaluated[it] ?: cells[it]).orEmpty().isNotBlank() }
    val prefix = if (normCellRange != null) "${normCellRange.formatRef()}  " else ""
    return if (nums.size >= 2) {
        "${prefix}Avg: ${formatCleanNum(nums.average())}  Count: $nonEmpty  Sum: ${formatCleanNum(nums.sum())}"
    } else if (nonEmpty > 0) {
        "${prefix}Count: $nonEmpty"
    } else if (normCellRange != null) {
        "Range ${normCellRange.formatRef()} (${normCellRange.rowCount}R×${normCellRange.colCount}C)"
    } else {
        "Ready"
    }
}

// Configurable height scale presets for bottom editor bars (Open Tabs, QAT, Sheet Tabs, Status Bar)
enum class WsBottomBarSizePreset(val label: String, val scale: Float) {
    TINY("Tiny", 0.84f),
    COMPACT("Compact", 0.96f),
    NORMAL("Normal", 1.15f),
    LARGE("Large", 1.28f),
    LARGER("Larger", 1.40f);

    companion object {
        fun fromId(id: String?): WsBottomBarSizePreset =
            entries.find { it.name.equals(id, ignoreCase = true) } ?: NORMAL
    }
}

// User customization toggles for optional bottom-bar buttons (mandatory Home, Open Tabs, Sheet Tabs, Esc, Tab & Keyboard toggle stay always available)
@Serializable
@Immutable
data class WsBottomPanelConfig(
    val showQatBar: Boolean = true,
    val showQatAutoSave: Boolean = true,
    val showQatUndoRedo: Boolean = true,
    val showQatSave: Boolean = true,
    val showQatShare: Boolean = true,
    val showQatPrint: Boolean = true,
    val showQatComments: Boolean = true,
    val showQatThemeToggle: Boolean = true,
    val showQatSearch: Boolean = true,
    val showStatusAltKey: Boolean = true,
    val showStatusViewModes: Boolean = true,
    val showStatusZoomBadge: Boolean = true,
    val iconScalePct: Int = 100,
    val showBottomBarLabels: Boolean = true
) {
    fun effectiveIconScale(barScale: Float): Float =
        (barScale * (iconScalePct.coerceIn(75, 145) / 100f)).coerceIn(0.75f, 1.55f)
}

