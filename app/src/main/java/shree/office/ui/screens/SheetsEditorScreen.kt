package shree.office.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import shree.office.engine.CompiledPattern
import shree.office.engine.EvalValue
import shree.office.engine.FormulaCatalog
import shree.office.engine.FormulaEngine
import shree.office.engine.SearchEngine
import shree.office.engine.SearchOptions
import shree.office.engine.SpreadsheetUtils
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens

// Desktop MS Excel spreadsheet editor with Dynamic 4-to-8 Col Glossy Roll-Up Ribbons, 100+ Formula Engine,
// Multi-Cell Range Selection, Paste Special, Fill Series, Quick Cell Styles, Borders, Vertical Align & Rotation,
// Sparklines, Name Manager, Trace Precedents & Dependents, Goal Seek, Pivot, Validation, Protect Sheet & Hide Row/Col
@Composable
fun SheetsEditorScreen(
    tab: OpenTab,
    openTabs: List<OpenTab>,
    onGoHome: () -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onCloseOpenTab: (String) -> Unit,
    onQuickCreateTab: (OfficeFileType) -> Unit,
    onUpdateWorkbook: (recordUndo: Boolean, transform: (SheetWorkbook) -> SheetWorkbook) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onSaveCopy: () -> Unit,
    onExportFormat: (String) -> Unit,
    onSavePdfToDevice: () -> Unit,
    onRenameTab: (String) -> Unit,
    onExportClick: () -> Unit
) {
    val context = LocalContext.current
    val workbook = tab.sheetWorkbook ?: SheetWorkbook()
    val activeSheetIdx = workbook.activeSheetIndex.coerceIn(0, (workbook.sheets.size - 1).coerceAtLeast(0))
    val sheet = workbook.sheets.getOrElse(activeSheetIdx) { Worksheet() }

    val hScroll = rememberScrollState()
    val gridListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Active anchor cell & optional multi-cell range selection end coordinates
    var selectedRow by remember(tab.tabId, activeSheetIdx) { mutableIntStateOf(0) }
    var selectedCol by remember(tab.tabId, activeSheetIdx) { mutableIntStateOf(0) }
    var rangeSelecting by remember { mutableStateOf(false) }
    var rangeEndRow by remember(tab.tabId, activeSheetIdx) { mutableIntStateOf(0) }
    var rangeEndCol by remember(tab.tabId, activeSheetIdx) { mutableIntStateOf(0) }

    val minSelRow = minOf(selectedRow, if (rangeSelecting) rangeEndRow else selectedRow)
    val maxSelRow = maxOf(selectedRow, if (rangeSelecting) rangeEndRow else selectedRow)
    val minSelCol = minOf(selectedCol, if (rangeSelecting) rangeEndCol else selectedCol)
    val maxSelCol = maxOf(selectedCol, if (rangeSelecting) rangeEndCol else selectedCol)
    val isMultiRange = rangeSelecting && (minSelRow != maxSelRow || minSelCol != maxSelCol)

    val activeKey = SpreadsheetUtils.toCellKey(selectedRow, selectedCol)
    val rangeLabel = if (isMultiRange) {
        "${SpreadsheetUtils.toCellKey(minSelRow, minSelCol)}:${SpreadsheetUtils.toCellKey(maxSelRow, maxSelCol)}"
    } else activeKey
    val activeCell = sheet.cells[activeKey] ?: SheetCell()

    val focusManager = LocalFocusManager.current
    // Persistent isolated draft holder so typing NEVER recomposes the grid and switching sheets during
    // Formula Point Mode keeps the in-progress formula alive across sheets & external Excel files!
    val formulaState = remember(tab.tabId) { FormulaDraftState(activeCell.rawValue) }
    LaunchedEffect(activeSheetIdx, activeKey, activeCell.rawValue, formulaState.isFormulaMode) {
        if (!formulaState.isFormulaMode) {
            formulaState.set(activeCell.rawValue)
        }
    }

    var ribbonTabIndex by remember { mutableIntStateOf(1) } // 0 = File, 1 = Home
    var rollupMenuOpen by remember { mutableStateOf(false) }
    var showFormulasMode by remember { mutableStateOf(false) }
    var tracePrecedents by remember { mutableStateOf(false) }
    var traceDependents by remember { mutableStateOf(false) }
    var colWidthScale by remember { mutableFloatStateOf(94f) }
    var rowHeightScale by remember { mutableFloatStateOf(34f) }
    var activeSheetBubbleOpen by remember { mutableStateOf(false) }

    // Live Regex Find & Replace state for active worksheet
    var showInlineFind by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var findUseRegex by remember { mutableStateOf(false) }
    var findMatchCase by remember { mutableStateOf(false) }
    var currentFindIdx by remember { mutableIntStateOf(0) }

    // Clipboard & Format Painter state
    var copiedCell by remember { mutableStateOf<SheetCell?>(null) }
    var copiedEvaluatedValue by remember { mutableStateOf<String>("") }
    var painterStyle by remember { mutableStateOf<CellStyle?>(null) }

    // Sub-dialogs
    var showFxPicker by remember { mutableStateOf(false) }
    var showExternalRefPicker by remember { mutableStateOf(false) }
    var showChartDialog by remember { mutableStateOf(false) }
    var requestedChartKind by remember { mutableStateOf(ChartKind.BAR) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showCondFormatDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showRenameSheetDialog by remember { mutableStateOf(false) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var showFindDialog by remember { mutableStateOf(false) }
    var showPivotDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showValidationPicker by remember { mutableStateOf(false) }
    var showNameManagerDialog by remember { mutableStateOf(false) }
    var showGoalSeekDialog by remember { mutableStateOf(false) }
    var showSparklineDialog by remember { mutableStateOf(false) }
    var showPasteSpecialDialog by remember { mutableStateOf(false) }
    var showDocPropertiesDialog by remember { mutableStateOf(false) }
    var showRenameWorkbookDialog by remember { mutableStateOf(false) }
    var renameWorkbookDraft by remember { mutableStateOf("") }

    // Other open Excel workbooks available for live cross-file references (`'[OtherBook]Sheet1'!A1:B5`)
    val otherOpenExcelTabs = remember(openTabs, tab.tabId) {
        openTabs.filter { it.type == OfficeFileType.SHEET && it.tabId != tab.tabId && it.sheetWorkbook != null }
    }
    val externalWorkbooksMap = remember(otherOpenExcelTabs) {
        otherOpenExcelTabs.associate { it.fileEntry.title to it.sheetWorkbook!! }
    }

    // Re-evaluates all cells across the active worksheet (including cross-workbook refs) when workbook data changes
    val evaluatedMap = remember(workbook.sheets, workbook.namedRanges, activeSheetIdx, externalWorkbooksMap) {
        FormulaEngine.evaluateWorksheet(workbook, activeSheetIdx, externalWorkbooksMap)
    }

    // Live Cyan highlight on cells/ranges referenced while actively building a formula (same sheet OR other sheet)
    val liveFormulaRefCells = remember(formulaState.isFormulaMode, formulaState.text, sheet.name, activeSheetIdx, formulaState.originSheetIdx) {
        if (!formulaState.isFormulaMode) emptySet()
        else extractLiveFormulaRefsForSheet(
            formula = formulaState.text,
            viewedSheetName = sheet.name,
            isOriginSheet = activeSheetIdx == formulaState.originSheetIdx
        )
    }

    // Extracts precedent cell keys referenced by active cell's formula + live formula point-selection highlights
    val precedentCells = remember(tracePrecedents, activeCell.rawValue, liveFormulaRefCells) {
        val traced = if (!tracePrecedents || !activeCell.rawValue.startsWith("=")) emptySet()
        else extractPrecedentCellKeys(activeCell.rawValue)
        traced + liveFormulaRefCells
    }

    // Extracts dependent cell keys whose formulas reference the active cell
    val dependentCells = remember(traceDependents, activeKey, sheet.cells) {
        if (!traceDependents) emptySet()
        else sheet.cells.entries.filter { (_, cell) ->
            cell.rawValue.startsWith("=") && activeKey in extractPrecedentCellKeys(cell.rawValue)
        }.map { it.key }.toSet()
    }

    // Guard against editing when Sheet Protection is enabled
    fun ensureEditable(): Boolean {
        if (sheet.isProtected) {
            Toast.makeText(context, "Sheet is protected — unlock in View ribbon", Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }

    // Helper: updates the active worksheet cleanly
    fun mutateActiveSheet(recordUndo: Boolean = true, transform: (Worksheet) -> Worksheet) {
        onUpdateWorkbook(recordUndo) { wb ->
            wb.copy(sheets = wb.sheets.mapIndexed { idx, ws -> if (idx == activeSheetIdx) transform(ws) else ws })
        }
    }

    // Enumerates all cell keys in the current selection (single cell or multi-cell range)
    fun selectedCellKeys(): List<String> = buildList {
        for (r in minSelRow..maxSelRow) {
            for (c in minSelCol..maxSelCol) add(SpreadsheetUtils.toCellKey(r, c))
        }
    }

    // Commits the current Formula Bar draft into the origin cell (even after cross-sheet point selection!)
    fun commitFormula(value: String) {
        val targetSheetIdx = if (formulaState.isFormulaMode) {
            formulaState.originSheetIdx.coerceIn(0, (workbook.sheets.size - 1).coerceAtLeast(0))
        } else activeSheetIdx
        val targetKey = if (formulaState.isFormulaMode) formulaState.originCellKey else activeKey
        val targetSheet = workbook.sheets.getOrElse(targetSheetIdx) { sheet }
        if (targetSheet.isProtected) {
            Toast.makeText(context, "Sheet is protected — unlock in View ribbon", Toast.LENGTH_SHORT).show()
            return
        }
        val targetCell = targetSheet.cells[targetKey] ?: SheetCell()
        val rule = targetCell.validation
        if (rule != null && value.isNotBlank() && !value.startsWith("=")) {
            when (rule.type) {
                "NUMBER_RANGE" -> {
                    val num = value.trim().toDoubleOrNull()
                    if (num == null || (rule.minVal != null && num < rule.minVal) || (rule.maxVal != null && num > rule.maxVal)) {
                        Toast.makeText(context, "Validation failed: enter ${rule.minVal ?: "-∞"} to ${rule.maxVal ?: "∞"}", Toast.LENGTH_SHORT).show()
                        return
                    }
                }
                "LIST" -> {
                    if (rule.allowedValues.isNotEmpty() && rule.allowedValues.none { it.equals(value.trim(), ignoreCase = true) }) {
                        Toast.makeText(context, "Allowed: ${rule.allowedValues.joinToString(", ")}", Toast.LENGTH_SHORT).show()
                        return
                    }
                }
            }
        }
        val wasFormulaMode = formulaState.isFormulaMode
        formulaState.exitFormulaMode()
        onUpdateWorkbook(true) { wb ->
            val updatedSheets = wb.sheets.mapIndexed { idx, ws ->
                if (idx != targetSheetIdx) ws
                else {
                    val nextCells = ws.cells.toMutableMap()
                    val cur = nextCells[targetKey] ?: SheetCell()
                    if (value.isEmpty() && cur.style == CellStyle() && cur.note.isEmpty() && cur.validation == null) nextCells.remove(targetKey)
                    else nextCells[targetKey] = cur.copy(rawValue = value)
                    ws.copy(cells = nextCells)
                }
            }
            wb.copy(sheets = updatedSheets, activeSheetIndex = if (wasFormulaMode) targetSheetIdx else wb.activeSheetIndex)
        }
        if (wasFormulaMode) {
            SpreadsheetUtils.parseCellKey(targetKey)?.let { (r, c) ->
                selectedRow = r; selectedCol = c; rangeEndRow = r; rangeEndCol = c; rangeSelecting = false
            }
        }
    }

    // Cancels an in-progress formula edit cleanly and jumps back to the origin sheet/cell
    fun cancelFormulaEdit() {
        val originSheet = formulaState.originSheetIdx.coerceIn(0, (workbook.sheets.size - 1).coerceAtLeast(0))
        val originKey = formulaState.originCellKey
        val restored = formulaState.originOriginalRaw
        formulaState.exitFormulaMode()
        formulaState.set(restored)
        if (activeSheetIdx != originSheet) {
            onUpdateWorkbook(false) { it.copy(activeSheetIndex = originSheet) }
        }
        SpreadsheetUtils.parseCellKey(originKey)?.let { (r, c) ->
            selectedRow = r; selectedCol = c; rangeEndRow = r; rangeEndCol = c
        }
        focusManager.clearFocus()
    }

    // Applies formatting transformation across the active cell OR entire multi-cell selected range
    fun mutateSelectedRangeStyle(transform: (CellStyle) -> CellStyle) {
        if (!ensureEditable()) return
        val targets = selectedCellKeys()
        mutateActiveSheet(true) { ws ->
            val nextCells = ws.cells.toMutableMap()
            targets.forEach { key ->
                val cur = nextCells[key] ?: SheetCell()
                nextCells[key] = cur.copy(style = transform(cur.style))
            }
            ws.copy(cells = nextCells)
        }
    }

    // Applies desktop MS Excel preset Cell Style (Header, Total, Good, Bad, Input, Accent) across selected range
    fun applyQuickCellStyle(preset: String) {
        mutateSelectedRangeStyle { cur ->
            when (preset) {
                "HEADER" -> cur.copy(bold = true, bgColorHex = "#1E3A8A", textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER, borderStyle = CellBorderStyle.ALL)
                "TOTAL" -> cur.copy(bold = true, bgColorHex = "#064E3B", textColorHex = "#A7F3D0", borderStyle = CellBorderStyle.BOTTOM_DOUBLE)
                "GOOD" -> cur.copy(bold = false, bgColorHex = "#14532D", textColorHex = "#86EFAC")
                "BAD" -> cur.copy(bold = false, bgColorHex = "#7F1D1D", textColorHex = "#FCA5A5")
                "INPUT" -> cur.copy(bold = false, bgColorHex = "#78350F", textColorHex = "#FDE68A")
                else -> CellStyle()
            }
        }
    }

    // Smart Excel AutoFill Series down 5 rows (numbers, arithmetic step, Months, Weekdays, Q1..Q4)
    fun performFillSeriesDown() {
        if (!ensureEditable()) return
        val raw = activeCell.rawValue.trim()
        val prevRaw = if (selectedRow > 0) sheet.cells[SpreadsheetUtils.toCellKey(selectedRow - 1, selectedCol)]?.rawValue?.trim().orEmpty() else ""
        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val quarters = listOf("Q1", "Q2", "Q3", "Q4")

        val generated: List<String> = when {
            raw.toDoubleOrNull() != null -> {
                val cur = raw.toDouble()
                val step = prevRaw.toDoubleOrNull()?.let { cur - it } ?: 1.0
                (1..5).map { i ->
                    val v = cur + step * i
                    if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
                }
            }
            months.indexOfFirst { it.equals(raw, ignoreCase = true) } >= 0 -> {
                val idx = months.indexOfFirst { it.equals(raw, ignoreCase = true) }
                (1..5).map { months[(idx + it) % 12] }
            }
            days.indexOfFirst { it.equals(raw, ignoreCase = true) } >= 0 -> {
                val idx = days.indexOfFirst { it.equals(raw, ignoreCase = true) }
                (1..5).map { days[(idx + it) % 7] }
            }
            quarters.indexOfFirst { it.equals(raw, ignoreCase = true) } >= 0 -> {
                val idx = quarters.indexOfFirst { it.equals(raw, ignoreCase = true) }
                (1..5).map { quarters[(idx + it) % 4] }
            }
            else -> List(5) { raw }
        }
        mutateActiveSheet(true) { ws ->
            val next = ws.cells.toMutableMap()
            generated.forEachIndexed { idx, value ->
                val targetR = selectedRow + idx + 1
                if (targetR < ws.rowCount) {
                    val k = SpreadsheetUtils.toCellKey(targetR, selectedCol)
                    next[k] = (next[k] ?: SheetCell()).copy(rawValue = value, style = activeCell.style)
                }
            }
            ws.copy(cells = next)
        }
        Toast.makeText(context, "Filled 5 series cells below $activeKey", Toast.LENGTH_SHORT).show()
    }

    // One-tap Excel AutoSum (sums selected range if multi-selected, else contiguous cells above)
    fun performAutoSum() {
        if (!ensureEditable()) return
        if (isMultiRange) {
            val sumRow = (maxSelRow + 1).coerceAtMost(sheet.rowCount - 1)
            val formula = "=SUM($rangeLabel)"
            val destKey = SpreadsheetUtils.toCellKey(sumRow, minSelCol)
            mutateActiveSheet(true) { ws ->
                val next = ws.cells.toMutableMap()
                next[destKey] = (next[destKey] ?: SheetCell()).copy(rawValue = formula)
                ws.copy(cells = next)
            }
            selectedRow = sumRow; selectedCol = minSelCol; rangeSelecting = false; formulaState.set(formula)
            return
        }
        var topRow = selectedRow - 1
        while (topRow >= 0) {
            val k = SpreadsheetUtils.toCellKey(topRow, selectedCol)
            if (evaluatedMap[k]?.toDoubleOrNull() == null) break
            topRow--
        }
        val startRow = (topRow + 1).coerceAtMost(selectedRow - 1).coerceAtLeast(0)
        val formula = if (selectedRow > 0) {
            "=SUM(${SpreadsheetUtils.toCellKey(startRow, selectedCol)}:${SpreadsheetUtils.toCellKey(selectedRow - 1, selectedCol)})"
        } else "=SUM(A1:A5)"
        formulaState.set(formula)
        commitFormula(formula)
    }

    fun insertRowAtSelected() {
        if (!ensureEditable()) return
        mutateActiveSheet(true) { ws ->
            val shifted = mutableMapOf<String, SheetCell>()
            ws.cells.forEach { (k, cell) ->
                val rc = SpreadsheetUtils.parseCellKey(k) ?: return@forEach
                shifted[SpreadsheetUtils.toCellKey(if (rc.first >= selectedRow) rc.first + 1 else rc.first, rc.second)] = cell
            }
            ws.copy(rowCount = (ws.rowCount + 1).coerceAtMost(200), cells = shifted)
        }
    }

    fun deleteRowAtSelected() {
        if (!ensureEditable() || sheet.rowCount <= 2) return
        mutateActiveSheet(true) { ws ->
            val shifted = mutableMapOf<String, SheetCell>()
            ws.cells.forEach { (k, cell) ->
                val rc = SpreadsheetUtils.parseCellKey(k) ?: return@forEach
                when {
                    rc.first < selectedRow -> shifted[k] = cell
                    rc.first > selectedRow -> shifted[SpreadsheetUtils.toCellKey(rc.first - 1, rc.second)] = cell
                }
            }
            ws.copy(rowCount = (ws.rowCount - 1).coerceAtLeast(10), cells = shifted)
        }
    }

    fun insertColAtSelected() {
        if (!ensureEditable()) return
        mutateActiveSheet(true) { ws ->
            val shifted = mutableMapOf<String, SheetCell>()
            ws.cells.forEach { (k, cell) ->
                val rc = SpreadsheetUtils.parseCellKey(k) ?: return@forEach
                shifted[SpreadsheetUtils.toCellKey(rc.first, if (rc.second >= selectedCol) rc.second + 1 else rc.second)] = cell
            }
            ws.copy(colCount = (ws.colCount + 1).coerceAtMost(36), cells = shifted)
        }
    }

    fun deleteColAtSelected() {
        if (!ensureEditable() || sheet.colCount <= 2) return
        mutateActiveSheet(true) { ws ->
            val shifted = mutableMapOf<String, SheetCell>()
            ws.cells.forEach { (k, cell) ->
                val rc = SpreadsheetUtils.parseCellKey(k) ?: return@forEach
                when {
                    rc.second < selectedCol -> shifted[k] = cell
                    rc.second > selectedCol -> shifted[SpreadsheetUtils.toCellKey(rc.first, rc.second - 1)] = cell
                }
            }
            ws.copy(colCount = (ws.colCount - 1).coerceAtLeast(6), cells = shifted)
        }
    }

    fun removeDuplicateRows() {
        if (!ensureEditable()) return
        var removedCount = 0
        mutateActiveSheet(true) { ws ->
            val maxRow = ws.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: 0
            if (maxRow < 1) return@mutateActiveSheet ws
            val seen = mutableSetOf<String>()
            val keptRows = mutableListOf<Int>()
            for (r in 1..maxRow) {
                val keyVal = (evaluatedMap[SpreadsheetUtils.toCellKey(r, selectedCol)]?.asPlainString() ?: "").trim().lowercase()
                if (keyVal.isEmpty() || seen.add(keyVal)) keptRows.add(r) else removedCount++
            }
            val nextCells = mutableMapOf<String, SheetCell>()
            for (c in 0 until ws.colCount) ws.cells[SpreadsheetUtils.toCellKey(0, c)]?.let { nextCells[SpreadsheetUtils.toCellKey(0, c)] = it }
            keptRows.forEachIndexed { idx, oldR ->
                for (c in 0 until ws.colCount) ws.cells[SpreadsheetUtils.toCellKey(oldR, c)]?.let { nextCells[SpreadsheetUtils.toCellKey(idx + 1, c)] = it }
            }
            ws.copy(cells = nextCells)
        }
        Toast.makeText(context, if (removedCount > 0) "Removed $removedCount duplicate(s)" else "No duplicates found", Toast.LENGTH_SHORT).show()
    }

    fun splitTextToColumns() {
        if (!ensureEditable()) return
        val parts = activeCell.rawValue.trim().split(",", ";", "\t").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size <= 1) { Toast.makeText(context, "Cell needs comma/semicolon values", Toast.LENGTH_SHORT).show(); return }
        mutateActiveSheet(true) { ws ->
            val nextCells = ws.cells.toMutableMap()
            parts.forEachIndexed { offset, token ->
                val c = selectedCol + offset
                if (c < ws.colCount) {
                    val k = SpreadsheetUtils.toCellKey(selectedRow, c)
                    nextCells[k] = (nextCells[k] ?: SheetCell()).copy(rawValue = token)
                }
            }
            ws.copy(cells = nextCells)
        }
        Toast.makeText(context, "Split into ${parts.size} columns", Toast.LENGTH_SHORT).show()
    }

    fun sortByActiveColumn(ascending: Boolean) {
        if (!ensureEditable()) return
        mutateActiveSheet(true) { ws ->
            val maxRow = ws.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: 0
            if (maxRow < 1) return@mutateActiveSheet ws
            val sortedRows = (1..maxRow).sortedWith { r1, r2 ->
                val v1 = evaluatedMap[SpreadsheetUtils.toCellKey(r1, selectedCol)] ?: EvalValue.Empty
                val v2 = evaluatedMap[SpreadsheetUtils.toCellKey(r2, selectedCol)] ?: EvalValue.Empty
                val n1 = v1.toDoubleOrNull(); val n2 = v2.toDoubleOrNull()
                val cmp = if (n1 != null && n2 != null) n1.compareTo(n2) else v1.asPlainString().compareTo(v2.asPlainString(), ignoreCase = true)
                if (ascending) cmp else -cmp
            }
            val nextCells = mutableMapOf<String, SheetCell>()
            for (c in 0 until ws.colCount) ws.cells[SpreadsheetUtils.toCellKey(0, c)]?.let { nextCells[SpreadsheetUtils.toCellKey(0, c)] = it }
            sortedRows.forEachIndexed { newIdx, oldRow ->
                for (c in 0 until ws.colCount) ws.cells[SpreadsheetUtils.toCellKey(oldRow, c)]?.let { nextCells[SpreadsheetUtils.toCellKey(newIdx + 1, c)] = it }
            }
            ws.copy(cells = nextCells)
        }
    }

    // Live Excel Status Bar summary (shows Sum, Avg, Min, Max & Count for multi-cell range or active column)
    val liveStatusSummary = remember(evaluatedMap, minSelRow, maxSelRow, minSelCol, maxSelCol, isMultiRange, sheet.rowCount, sheet.isProtected) {
        val nums = mutableListOf<Double>()
        if (isMultiRange) {
            for (r in minSelRow..maxSelRow) {
                for (c in minSelCol..maxSelCol) {
                    (evaluatedMap[SpreadsheetUtils.toCellKey(r, c)] as? EvalValue.Num)?.let { nums.add(it.value) }
                }
            }
            if (nums.isNotEmpty()) {
                val sum = nums.sum()
                "$rangeLabel • Sum ${EvalValue.Num(sum).asPlainString()} • Avg ${EvalValue.Num(sum / nums.size).asPlainString()} • Cnt ${nums.size}"
            } else "$rangeLabel • ${(maxSelRow - minSelRow + 1) * (maxSelCol - minSelCol + 1)} cells"
        } else {
            for (r in 0 until sheet.rowCount) {
                (evaluatedMap[SpreadsheetUtils.toCellKey(r, selectedCol)] as? EvalValue.Num)?.let { nums.add(it.value) }
            }
            val lockTag = if (sheet.isProtected) "🔒 " else ""
            if (nums.isNotEmpty()) {
                val sum = nums.sum()
                "${lockTag}Col ${SpreadsheetUtils.colIndexToName(selectedCol)}: Sum ${EvalValue.Num(sum).asPlainString()} • Avg ${EvalValue.Num(sum / nums.size).asPlainString()}"
            } else "${lockTag}${sheet.name} • Cell $activeKey"
        }
    }

    // Computes visible rows applying both AutoFilter and hiddenRows
    val visibleRows = remember(sheet.rowCount, sheet.filterCol, sheet.filterQuery, sheet.hiddenRows, evaluatedMap) {
        val fCol = sheet.filterCol
        val fQuery = sheet.filterQuery.trim()
        buildList {
            for (r in 0 until sheet.rowCount) {
                if (r in sheet.hiddenRows) continue
                if (r == 0 || fCol == null || fQuery.isEmpty()) add(r)
                else {
                    val v = evaluatedMap[SpreadsheetUtils.toCellKey(r, fCol)]?.asPlainString() ?: ""
                    if (v.contains(fQuery, ignoreCase = true)) add(r)
                }
            }
        }
    }

    // Live Regex Find & Highlight computation across all cells in active sheet (raw formula + evaluated display)
    val findOptions = remember(findQuery, findUseRegex, findMatchCase) {
        SearchOptions(query = findQuery, useRegex = findUseRegex, matchCase = findMatchCase)
    }
    val compiledFind = remember(findOptions, showInlineFind) {
        if (!showInlineFind) CompiledPattern.Empty else SearchEngine.compile(findOptions)
    }
    val sheetFindMatches = remember(sheet.cells, evaluatedMap, compiledFind) {
        if (compiledFind !is CompiledPattern.Valid) emptyList()
        else sheet.cells.entries.mapNotNull { (cellKey, cell) ->
            val evalStr = evaluatedMap[cellKey]?.asPlainString().orEmpty()
            val hitRaw = SearchEngine.findRanges(cell.rawValue, compiledFind).isNotEmpty()
            val hitEval = evalStr.isNotEmpty() && SearchEngine.findRanges(evalStr, compiledFind).isNotEmpty()
            if (hitRaw || hitEval) {
                val rc = SpreadsheetUtils.parseCellKey(cellKey) ?: (0 to 0)
                Triple(rc.first, rc.second, cellKey)
            } else null
        }.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
    }
    val findMatchedCells = remember(sheetFindMatches) { sheetFindMatches.toSet() }
    val safeFindIdx = if (sheetFindMatches.isEmpty()) 0 else currentFindIdx.coerceIn(0, sheetFindMatches.lastIndex)
    val activeFindCellKey = sheetFindMatches.getOrNull(safeFindIdx)

    // Authentic ALL 9 MS Excel Desktop Ribbon Main Tabs (File, Home, Edit, Insert, Layout, Formulas, Data, Review, View)
    val excelTabs = remember {
        listOf(
            "File" to Icons.Default.FolderOpen,
            "Home" to Icons.Default.FormatShapes,
            "Edit" to Icons.Default.EditNote,
            "Insert" to Icons.Default.AddBox,
            "Layout" to Icons.Default.DashboardCustomize,
            "Formulas" to Icons.Default.Functions,
            "Data" to Icons.Default.FilterList,
            "Review" to Icons.Default.RateReview,
            "View" to Icons.Default.Visibility
        )
    }

    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        EditorTopActionBar(
            title = tab.fileEntry.title,
            subtitle = liveStatusSummary,
            accentColor = OfficeTokens.SheetGreen,
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            onSave = onSave,
            onExport = onExportClick,
            extraActionIcon = Icons.Default.BarChart,
            extraActionDesc = "View Live Chart",
            onExtraAction = { showChartDialog = true }
        )

        // Top Multi-Sheet Tab Bar placed directly under header (Sheet1, Sheet2, + Add Sheet)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceVariant.copy(alpha = 0.78f))
                .border(0.5.dp, colors.outline.copy(alpha = 0.45f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                workbook.sheets.forEachIndexed { idx, ws ->
                    val isSelected = idx == activeSheetIdx
                    val isOriginSheet = formulaState.isFormulaMode && idx == formulaState.originSheetIdx
                    Box {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isSelected -> OfficeTokens.SheetGreen.copy(alpha = 0.22f)
                                        isOriginSheet -> OfficeTokens.AccentCyan.copy(alpha = 0.16f)
                                        else -> colors.surface
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        isSelected -> OfficeTokens.SheetGreen
                                        isOriginSheet -> OfficeTokens.AccentCyan
                                        else -> colors.outline.copy(alpha = 0.4f)
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    if (isSelected) {
                                        if (!formulaState.isFormulaMode) activeSheetBubbleOpen = true
                                    } else {
                                        // In Formula Point Mode, switching tabs keeps the formula alive for cross-sheet refs!
                                        onUpdateWorkbook(false) { it.copy(activeSheetIndex = idx) }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    isOriginSheet && !isSelected -> "${ws.name} •"
                                    isSelected && !formulaState.isFormulaMode -> "${ws.name} ▾"
                                    else -> ws.name
                                },
                                fontSize = 12.sp,
                                fontWeight = if (isSelected || isOriginSheet) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isSelected -> OfficeTokens.SheetGreen
                                    isOriginSheet -> OfficeTokens.AccentCyan
                                    else -> colors.onSurface
                                }
                            )
                        }
                        if (isSelected) {
                            ContextualBubbleMenu(
                                expanded = activeSheetBubbleOpen,
                                onDismissRequest = { activeSheetBubbleOpen = false },
                                title = ws.name,
                                accentColor = OfficeTokens.SheetGreen,
                                direction = BubbleDirection.ROLL_DOWN,
                                options = buildList {
                                    add(BubbleOption("Rename Sheet", icon = Icons.Default.DriveFileRenameOutline) {
                                        showRenameSheetDialog = true
                                    })
                                    add(BubbleOption("Duplicate Sheet", icon = Icons.Default.ContentCopy) {
                                        onUpdateWorkbook(true) { wb ->
                                            wb.copy(sheets = wb.sheets + ws.copy(id = newUid("sh"), name = "${ws.name} (2)"), activeSheetIndex = wb.sheets.size)
                                        }
                                    })
                                    add(BubbleOption(if (ws.isProtected) "Unlock Sheet" else "Protect Sheet", icon = Icons.Default.Lock) {
                                        mutateActiveSheet(true) { it.copy(isProtected = !it.isProtected) }
                                    })
                                    if (workbook.sheets.size > 1) {
                                        add(BubbleOption("Delete Sheet", icon = Icons.Default.DeleteOutline, accent = OfficeTokens.DangerRed) {
                                            onUpdateWorkbook(true) { wb ->
                                                wb.copy(sheets = wb.sheets.filterIndexed { i, _ -> i != activeSheetIdx }, activeSheetIndex = (activeSheetIdx - 1).coerceAtLeast(0))
                                            }
                                        })
                                    }
                                }
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = {
                    onUpdateWorkbook(true) { wb ->
                        wb.copy(sheets = wb.sheets + Worksheet(name = "Sheet${wb.sheets.size + 1}"), activeSheetIndex = wb.sheets.size)
                    }
                },
                modifier = Modifier.testTag("sheets_add_sheet_btn")
            ) { Icon(Icons.Default.Add, contentDescription = "Add Worksheet", tint = OfficeTokens.SheetGreen) }
        }

        // Live Non-Blocking Regex Find & Replace Bar with Instant Cell Highlighting
        InlineFindReplaceBar(
            visible = showInlineFind,
            accentColor = OfficeTokens.SheetGreen,
            findQuery = findQuery,
            replaceQuery = replaceQuery,
            useRegex = findUseRegex,
            matchCase = findMatchCase,
            matchCount = sheetFindMatches.size,
            currentMatchIndex = safeFindIdx,
            regexError = (compiledFind as? CompiledPattern.Invalid)?.message,
            onFindChange = { findQuery = it; currentFindIdx = 0 },
            onReplaceChange = { replaceQuery = it },
            onToggleRegex = { findUseRegex = !findUseRegex; currentFindIdx = 0 },
            onToggleCase = { findMatchCase = !findMatchCase; currentFindIdx = 0 },
            onPrevMatch = {
                if (sheetFindMatches.isNotEmpty()) {
                    val prev = if (safeFindIdx <= 0) sheetFindMatches.lastIndex else safeFindIdx - 1
                    currentFindIdx = prev
                    SpreadsheetUtils.parseCellKey(sheetFindMatches[prev])?.let { (r, c) ->
                        selectedRow = r; selectedCol = c; rangeEndRow = r; rangeEndCol = c; rangeSelecting = false
                        scope.launch { gridListState.animateScrollToItem(r.coerceAtLeast(0)) }
                    }
                }
            },
            onNextMatch = {
                if (sheetFindMatches.isNotEmpty()) {
                    val next = (safeFindIdx + 1) % sheetFindMatches.size
                    currentFindIdx = next
                    SpreadsheetUtils.parseCellKey(sheetFindMatches[next])?.let { (r, c) ->
                        selectedRow = r; selectedCol = c; rangeEndRow = r; rangeEndCol = c; rangeSelecting = false
                        scope.launch { gridListState.animateScrollToItem(r.coerceAtLeast(0)) }
                    }
                }
            },
            onReplaceCurrent = {
                if (!ensureEditable()) return@InlineFindReplaceBar
                val key = activeFindCellKey ?: return@InlineFindReplaceBar
                mutateActiveSheet(true) { ws ->
                    val cell = ws.cells[key] ?: return@mutateActiveSheet ws
                    val (replaced, _) = SearchEngine.replaceAll(cell.rawValue, replaceQuery, findOptions)
                    ws.copy(cells = ws.cells + (key to cell.copy(rawValue = replaced)))
                }
            },
            onReplaceAll = {
                if (!ensureEditable() || sheetFindMatches.isEmpty()) return@InlineFindReplaceBar
                var totalReplaced = 0
                mutateActiveSheet(true) { ws ->
                    val nextCells = ws.cells.mapValues { (_, c) ->
                        val (rep, cnt) = SearchEngine.replaceAll(c.rawValue, replaceQuery, findOptions)
                        totalReplaced += cnt
                        if (cnt > 0) c.copy(rawValue = rep) else c
                    }
                    ws.copy(cells = nextCells)
                }
                Toast.makeText(context, "Replaced $totalReplaced matches", Toast.LENGTH_SHORT).show()
            },
            onClose = { showInlineFind = false }
        )

        // Inline banner for Cell Note / Dropdown Validation / Protected Sheet
        if (activeCell.note.isNotBlank() || activeCell.validation?.type == "LIST" || sheet.isProtected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OfficeTokens.FolderAmber.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        sheet.isProtected -> "Protected Sheet (Read-Only) — unlock via View ribbon"
                        activeCell.note.isNotBlank() -> "Note ($activeKey): ${activeCell.note}"
                        else -> "Dropdown validation active on $activeKey"
                    },
                    fontSize = 11.sp,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (activeCell.validation?.type == "LIST" && !sheet.isProtected) {
                    Text(
                        "Pick Value",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfficeTokens.SheetGreen,
                        modifier = Modifier.clickable { showValidationPicker = true }.padding(start = 8.dp)
                    )
                }
            }
        }

        // Full-height spreadsheet pane + Floating Bottom-Right Undo/Redo + Keyboard-Attached Formula Bar + Roll-Up Ribbons
        OverlayThumbRibbonHost(
            modifier = Modifier.weight(1f),
            tabs = excelTabs,
            selectedTabIndex = ribbonTabIndex,
            isMenuOpen = rollupMenuOpen,
            accentColor = OfficeTokens.SheetGreen,
            openTabs = openTabs,
            activeTabId = tab.tabId,
            onGoHome = onGoHome,
            onSelectOpenTab = onSelectOpenTab,
            onCloseOpenTab = onCloseOpenTab,
            onQuickCreateTab = onQuickCreateTab,
            onSelectTab = { idx -> ribbonTabIndex = idx; rollupMenuOpen = true },
            onDismissMenu = { rollupMenuOpen = false },
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            hideBottomDockWhenImeVisible = true,
            bottomAccessoryBar = {
                // Scoped composable reading formulaState — zero grid recompositions while typing!
                SheetsFormulaBarDock(
                    formulaState = formulaState,
                    activeSheetIdx = activeSheetIdx,
                    activeCellKey = activeKey,
                    activeCellOriginalRaw = activeCell.rawValue,
                    rangeLabel = if (formulaState.isFormulaMode) formulaState.originCellKey else rangeLabel,
                    rangeSelecting = rangeSelecting,
                    hasListValidation = activeCell.validation?.type == "LIST" && activeCell.validation.allowedValues.isNotEmpty(),
                    isProtected = sheet.isProtected,
                    onTapCellRefChip = {
                        if (formulaState.isFormulaMode) {
                            formulaState.rangeBuildArmed = !formulaState.rangeBuildArmed
                        } else if (activeCell.validation?.type == "LIST" && activeCell.validation.allowedValues.isNotEmpty()) {
                            showValidationPicker = true
                        } else {
                            rangeSelecting = !rangeSelecting
                            rangeEndRow = selectedRow; rangeEndCol = selectedCol
                            Toast.makeText(context, if (rangeSelecting) "Range mode ON: tap end cell" else "Single cell mode", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenFxPicker = { showFxPicker = true },
                    onCommit = { text ->
                        commitFormula(text)
                        focusManager.clearFocus()
                    }
                )
            },
            mainCanvas = {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Live Formula Point-Mode bar: shows origin cell, Range(:) extender, Other Excel picker & Cancel
                    if (formulaState.isFormulaMode) {
                        val originName = workbook.sheets.getOrNull(formulaState.originSheetIdx)?.name ?: sheet.name
                        FormulaPointModeBanner(
                            originSheetName = originName,
                            originCellKey = formulaState.originCellKey,
                            isOnDifferentSheet = activeSheetIdx != formulaState.originSheetIdx,
                            rangeBuildArmed = formulaState.rangeBuildArmed,
                            hasAnchorRef = formulaState.lastRefAnchorKey != null,
                            otherExcelCount = otherOpenExcelTabs.size,
                            onToggleRangeExtend = { formulaState.rangeBuildArmed = !formulaState.rangeBuildArmed },
                            onOpenExternalPicker = { showExternalRefPicker = true },
                            onReturnToOrigin = {
                                onUpdateWorkbook(false) { it.copy(activeSheetIndex = formulaState.originSheetIdx) }
                            },
                            onCancelFormula = { cancelFormulaEdit() }
                        )
                    }

                    if (sheet.filterCol != null && sheet.filterQuery.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().background(OfficeTokens.SheetGreen.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Filter: Col ${SpreadsheetUtils.colIndexToName(sheet.filterCol)} contains \"${sheet.filterQuery}\"", fontSize = 11.sp, color = OfficeTokens.SheetGreen, fontWeight = FontWeight.SemiBold)
                            Text("Clear", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DangerRed, modifier = Modifier.clickable { mutateActiveSheet(true) { it.copy(filterCol = null, filterQuery = "") } })
                        }
                    }

                    // Sticky Column Header Row (A, B, C...) respecting hiddenCols & frozenCols
                    Row(modifier = Modifier.fillMaxWidth().background(colors.surfaceVariant)) {
                        Box(
                            modifier = Modifier.width(40.dp).height(26.dp).border(0.5.dp, colors.outline.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) { Text("#", fontSize = 10.sp, color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold) }
                        if (sheet.frozenCols > 0 && 0 !in sheet.hiddenCols) {
                            val isCol0Sel = 0 in minSelCol..maxSelCol
                            Box(
                                modifier = Modifier
                                    .width(colWidthScale.dp).height(26.dp)
                                    .background(if (isCol0Sel) OfficeTokens.SheetGreen.copy(alpha = 0.24f) else colors.surfaceVariant)
                                    .border(1.dp, OfficeTokens.SheetGreen.copy(alpha = 0.5f))
                                    .clickable { selectedCol = 0; rangeEndCol = 0 },
                                contentAlignment = Alignment.Center
                            ) { Text("A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isCol0Sel) OfficeTokens.SheetGreen else colors.onSurfaceVariant) }
                        }
                        Row(modifier = Modifier.horizontalScroll(hScroll)) {
                            val startCol = if (sheet.frozenCols > 0) 1 else 0
                            for (c in startCol until sheet.colCount) {
                                if (c in sheet.hiddenCols) continue
                                val isColSelected = c in minSelCol..maxSelCol
                                Box(
                                    modifier = Modifier
                                        .width(colWidthScale.dp).height(26.dp)
                                        .background(if (isColSelected) OfficeTokens.SheetGreen.copy(alpha = 0.22f) else Color.Transparent)
                                        .border(0.5.dp, colors.outline.copy(alpha = 0.45f))
                                        .clickable { selectedCol = c; rangeEndCol = c },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(SpreadsheetUtils.colIndexToName(c), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isColSelected) OfficeTokens.SheetGreen else colors.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    // Dynamic Formula Point-Mode tap & long-press handlers (same-sheet & cross-sheet cells + ranges!)
                    val handleSelectCell: (Int, Int) -> Unit = { nr, nc ->
                        val tappedKey = SpreadsheetUtils.toCellKey(nr, nc)
                        val isSelfOrigin = formulaState.isFormulaMode &&
                            activeSheetIdx == formulaState.originSheetIdx &&
                            tappedKey == formulaState.originCellKey

                        if (formulaState.isFormulaMode && formulaState.canAcceptPointRef() && !isSelfOrigin) {
                            val prefix = if (activeSheetIdx == formulaState.originSheetIdx) "" else formatSheetPrefix(sheet.name)
                            formulaState.applyPointSelection(prefix = prefix, cellKey = tappedKey, forceRangeExtend = false)
                        } else {
                            if (formulaState.isFormulaMode) {
                                commitFormula(formulaState.text)
                            } else if (formulaState.text != activeCell.rawValue && !sheet.isProtected) {
                                commitFormula(formulaState.text)
                            }
                            if (painterStyle != null && ensureEditable()) {
                                val pStyle = painterStyle!!
                                mutateActiveSheet(true) { ws ->
                                    val next = ws.cells.toMutableMap()
                                    next[tappedKey] = (next[tappedKey] ?: SheetCell()).copy(style = pStyle)
                                    ws.copy(cells = next)
                                }
                                painterStyle = null
                                Toast.makeText(context, "Style painted to $tappedKey", Toast.LENGTH_SHORT).show()
                            }
                            if (rangeSelecting) {
                                rangeEndRow = nr; rangeEndCol = nc
                            } else {
                                selectedRow = nr; selectedCol = nc; rangeEndRow = nr; rangeEndCol = nc
                            }
                        }
                    }

                    val handleLongPressCell: (Int, Int) -> Unit = { nr, nc ->
                        val tappedKey = SpreadsheetUtils.toCellKey(nr, nc)
                        if (formulaState.isFormulaMode && formulaState.canAcceptPointRef()) {
                            // Long-press dynamically extends the last tapped cell into an A1:B10 range (same or other sheet)!
                            val prefix = if (activeSheetIdx == formulaState.originSheetIdx) "" else formatSheetPrefix(sheet.name)
                            formulaState.applyPointSelection(prefix = prefix, cellKey = tappedKey, forceRangeExtend = true)
                        } else {
                            // Outside formula mode, long-pressing a cell selects a multi-cell range from anchor to tapped cell
                            rangeSelecting = true
                            rangeEndRow = nr
                            rangeEndCol = nc
                        }
                    }

                    val frozenRowList = if (sheet.frozenRows > 0) visibleRows.take(1) else emptyList()
                    val bodyRowList = if (sheet.frozenRows > 0) visibleRows.drop(1) else visibleRows

                    frozenRowList.forEach { r ->
                        SpreadsheetGridRow(
                            rowIndex = r, sheet = sheet, evaluatedMap = evaluatedMap,
                            precedentCells = precedentCells, dependentCells = dependentCells,
                            findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                            selectedRow = selectedRow, selectedCol = selectedCol,
                            minSelRow = minSelRow, maxSelRow = maxSelRow, minSelCol = minSelCol, maxSelCol = maxSelCol,
                            colWidthDp = colWidthScale, baseRowHeightDp = rowHeightScale,
                            showFormulas = showFormulasMode, hScroll = hScroll, isFrozen = true,
                            onSelectCell = handleSelectCell,
                            onLongPressCell = handleLongPressCell
                        )
                    }

                    LazyColumn(
                        state = gridListState,
                        modifier = Modifier.weight(1f).fillMaxWidth().gpu120HzScrollLayer()
                    ) {
                        items(bodyRowList, key = { it }, contentType = { "grid_row" }) { r ->
                            SpreadsheetGridRow(
                                rowIndex = r, sheet = sheet, evaluatedMap = evaluatedMap,
                                precedentCells = precedentCells, dependentCells = dependentCells,
                                findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                                selectedRow = selectedRow, selectedCol = selectedCol,
                                minSelRow = minSelRow, maxSelRow = maxSelRow, minSelCol = minSelCol, maxSelCol = maxSelCol,
                                colWidthDp = colWidthScale, baseRowHeightDp = rowHeightScale,
                                showFormulas = showFormulasMode, hScroll = hScroll, isFrozen = false,
                                onSelectCell = handleSelectCell,
                                onLongPressCell = handleLongPressCell
                            )
                        }
                        // Bottom breathing space so the last rows never sit behind the floating Undo/Redo capsule
                        item(key = "grid_spacer", contentType = "spacer") { Spacer(Modifier.height(64.dp)) }
                    }
                }

                // Glossy Transparent Vertical Roll-Up Formula Suggestions List hovering over the workspace canvas (NO buttons!)
                FormulaSuggestionsRollupOverlay(
                    formulaState = formulaState,
                    isMenuOpen = rollupMenuOpen
                )
            },
            rollupMenuContent = {
                val style = activeCell.style
                when (ribbonTabIndex) {
                    0 -> {
                        // FILE BACKSTAGE: Save, Save Copy, Export/Save PDF, XLSX/CSV, Rename, Info & Close
                        FileBackstageRibbonContent(
                            tab = tab,
                            accentColor = OfficeTokens.SheetGreen,
                            liveStatsSummary = "${workbook.sheets.size} sheet(s) • ${sheet.cells.size} cells",
                            onSave = { onSave(); rollupMenuOpen = false },
                            onSaveCopy = { onSaveCopy(); rollupMenuOpen = false },
                            onExportPdfShare = { rollupMenuOpen = false; onExportFormat("PDF") },
                            onSavePdfToDevice = { rollupMenuOpen = false; onSavePdfToDevice() },
                            onExportNative = { rollupMenuOpen = false; onExportFormat("XLSX") },
                            onExportCsv = { rollupMenuOpen = false; onExportFormat("CSV") },
                            onOpenExportDialog = { rollupMenuOpen = false; onExportClick() },
                            onRenameClick = { renameWorkbookDraft = tab.fileEntry.title; rollupMenuOpen = false; showRenameWorkbookDialog = true },
                            onPropertiesClick = { rollupMenuOpen = false; showDocPropertiesDialog = true },
                            onNewSameType = { rollupMenuOpen = false; onQuickCreateTab(OfficeFileType.SHEET) },
                            onCloseTab = { rollupMenuOpen = false; onCloseOpenTab(tab.tabId) }
                        )
                    }
                    1 -> {
                        // HOME: Font, Alignment, Borders, Number Format & Quick Styles with Dynamic Contextual Bubbles
                        SubmenuSectionLabel("Font, Alignment & Borders")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction(
                                    label = "${style.fontSizeSp.toInt()}pt",
                                    glyph = "Aa",
                                    bubbleTitle = "Cell Font Size",
                                    bubbleOptions = listOf(10f, 11f, 12f, 14f, 16f, 20f).map { sz ->
                                        BubbleOption("${sz.toInt()} pt", selected = style.fontSizeSp.toInt() == sz.toInt()) {
                                            mutateSelectedRangeStyle { it.copy(fontSizeSp = sz) }
                                        }
                                    }
                                ),
                                RibbonAction("Bold", Icons.Default.FormatBold, active = style.bold) { mutateSelectedRangeStyle { it.copy(bold = !it.bold) } },
                                RibbonAction("Italic", Icons.Default.FormatItalic, active = style.italic) { mutateSelectedRangeStyle { it.copy(italic = !it.italic) } },
                                RibbonAction("Under", Icons.Default.FormatUnderlined, active = style.underline) { mutateSelectedRangeStyle { it.copy(underline = !it.underline) } },
                                RibbonAction("Strike", Icons.Default.FormatStrikethrough, active = style.strikethrough) { mutateSelectedRangeStyle { it.copy(strikethrough = !it.strikethrough) } },
                                RibbonAction("Colors", Icons.Default.FormatColorFill) { rollupMenuOpen = false; showColorDialog = true },
                                RibbonAction(
                                    label = "Bdr",
                                    icon = Icons.Default.BorderAll,
                                    active = style.borderStyle != CellBorderStyle.DEFAULT,
                                    bubbleTitle = "Cell Border Style",
                                    bubbleOptions = CellBorderStyle.entries.map { b ->
                                        BubbleOption(b.label, selected = style.borderStyle == b) {
                                            mutateSelectedRangeStyle { it.copy(borderStyle = b) }
                                        }
                                    }
                                ),
                                RibbonAction("Left", Icons.AutoMirrored.Filled.FormatAlignLeft, active = style.align == HorizontalAlign.LEFT) { mutateSelectedRangeStyle { it.copy(align = HorizontalAlign.LEFT) } },
                                RibbonAction("Center", Icons.Default.FormatAlignCenter, active = style.align == HorizontalAlign.CENTER) { mutateSelectedRangeStyle { it.copy(align = HorizontalAlign.CENTER) } },
                                RibbonAction("Right", Icons.AutoMirrored.Filled.FormatAlignRight, active = style.align == HorizontalAlign.RIGHT) { mutateSelectedRangeStyle { it.copy(align = HorizontalAlign.RIGHT) } },
                                RibbonAction(
                                    label = "V:${style.vAlign.label}",
                                    icon = Icons.Default.VerticalAlignCenter,
                                    bubbleTitle = "Vertical Alignment",
                                    bubbleOptions = VerticalAlign.entries.map { va ->
                                        BubbleOption(va.label, selected = style.vAlign == va) {
                                            mutateSelectedRangeStyle { it.copy(vAlign = va) }
                                        }
                                    }
                                ),
                                RibbonAction(
                                    label = "Rot ${style.textRotationDeg.toInt()}°",
                                    icon = Icons.Default.TextRotationAngleup,
                                    active = style.textRotationDeg != 0f,
                                    bubbleTitle = "Text Orientation",
                                    bubbleOptions = listOf(0f to "Horizontal 0°", -45f to "Angle Up -45°", -90f to "Vertical -90°").map { (deg, lbl) ->
                                        BubbleOption(lbl, selected = style.textRotationDeg.toInt() == deg.toInt()) {
                                            mutateSelectedRangeStyle { it.copy(textRotationDeg = deg) }
                                        }
                                    }
                                ),
                                RibbonAction("Wrap", Icons.Default.WrapText, active = style.wrapText) { mutateSelectedRangeStyle { it.copy(wrapText = !it.wrapText) } },
                                RibbonAction(
                                    label = if (sheet.merges.any { it.startRow == minSelRow && it.startCol == minSelCol }) "Unmerge" else "Merge",
                                    icon = Icons.Default.MergeType,
                                    active = sheet.merges.any { it.startRow == minSelRow && it.startCol == minSelCol }
                                ) {
                                    if (!ensureEditable()) return@RibbonAction
                                    val existing = sheet.merges.find { it.startRow == minSelRow && it.startCol == minSelCol }
                                    val spanCols = (maxSelCol - minSelCol + 1).coerceAtLeast(2)
                                    mutateActiveSheet(true) { ws ->
                                        if (existing != null) ws.copy(merges = ws.merges.filterNot { it == existing })
                                        else ws.copy(merges = ws.merges + CellMerge(minSelRow, minSelCol, 1, spanCols))
                                    }
                                }
                            )
                        )

                        SubmenuSectionLabel("Number Format, AutoSum & Cell Styles")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction("AutoSum", glyph = "Σ") { performAutoSum(); rollupMenuOpen = false },
                                RibbonAction(
                                    label = style.numberFormat.label.take(7),
                                    glyph = "#",
                                    bubbleTitle = "Number Format",
                                    bubbleOptions = NumberFormatType.entries.map { fmt ->
                                        BubbleOption(fmt.label, selected = style.numberFormat == fmt) {
                                            mutateSelectedRangeStyle {
                                                it.copy(
                                                    numberFormat = fmt,
                                                    align = if (fmt != NumberFormatType.GENERAL) HorizontalAlign.RIGHT else it.align
                                                )
                                            }
                                        }
                                    }
                                ),
                                RibbonAction("INR", glyph = "₹", active = style.numberFormat == NumberFormatType.CURRENCY_INR) {
                                    mutateSelectedRangeStyle { it.copy(numberFormat = NumberFormatType.CURRENCY_INR, align = HorizontalAlign.RIGHT) }
                                },
                                RibbonAction("USD", glyph = "$", active = style.numberFormat == NumberFormatType.CURRENCY_USD) {
                                    mutateSelectedRangeStyle { it.copy(numberFormat = NumberFormatType.CURRENCY_USD, align = HorizontalAlign.RIGHT) }
                                },
                                RibbonAction("Pct", glyph = "%", active = style.numberFormat == NumberFormatType.PERCENT) {
                                    mutateSelectedRangeStyle { it.copy(numberFormat = NumberFormatType.PERCENT, align = HorizontalAlign.RIGHT) }
                                },
                                RibbonAction("Dec +", glyph = ".0+") { mutateSelectedRangeStyle { it.copy(decimals = (it.decimals + 1).coerceAtMost(6)) } },
                                RibbonAction("Dec -", glyph = ".0-") { mutateSelectedRangeStyle { it.copy(decimals = (it.decimals - 1).coerceAtLeast(0)) } },
                                RibbonAction(
                                    label = "Styles",
                                    icon = Icons.Default.Style,
                                    bubbleTitle = "Quick Cell Styles",
                                    bubbleOptions = listOf(
                                        Triple("Header Banner", "HEADER", Color(0xFF1E3A8A)),
                                        Triple("Total Row", "TOTAL", Color(0xFF064E3B)),
                                        Triple("Good / Positive", "GOOD", Color(0xFF16A34A)),
                                        Triple("Bad / Alert", "BAD", Color(0xFFDC2626)),
                                        Triple("Input Highlight", "INPUT", Color(0xFFD97706)),
                                        Triple("Reset to Normal", "RESET", Color.Transparent)
                                    ).map { (lbl, code, dot) ->
                                        BubbleOption(lbl, colorDot = dot) { applyQuickCellStyle(code) }
                                    }
                                ),
                                RibbonAction("Cond(${sheet.conditionalRules.size})", Icons.Default.FormatPaint) { rollupMenuOpen = false; showCondFormatDialog = true }
                            )
                        )
                    }
                    2 -> {
                        // EDIT: Undo/Redo, Live Regex Find/Replace, Range Select, Clipboard, Paste Special, Fill, Series, Painter, Clear
                        SubmenuSectionLabel("Edit, Clipboard, Fill & Regex Find/Replace")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction("Undo", Icons.Default.Undo) { onUndo() },
                                RibbonAction("Redo", Icons.Default.Redo) { onRedo() },
                                RibbonAction("Find/Rep", Icons.Default.FindReplace, active = showInlineFind) {
                                    rollupMenuOpen = false; showInlineFind = true
                                },
                                RibbonAction("Range", Icons.Default.SelectAll, active = rangeSelecting) {
                                    rangeSelecting = !rangeSelecting
                                    rangeEndRow = selectedRow; rangeEndCol = selectedCol
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Cut", Icons.Default.ContentCut) {
                                    if (!ensureEditable()) return@RibbonAction
                                    copiedCell = activeCell; copiedEvaluatedValue = evaluatedMap[activeKey]?.asPlainString().orEmpty()
                                    formulaState.set(""); commitFormula("")
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Copy", Icons.Default.ContentCopy) {
                                    copiedCell = activeCell; copiedEvaluatedValue = evaluatedMap[activeKey]?.asPlainString().orEmpty()
                                    Toast.makeText(context, "Copied $activeKey", Toast.LENGTH_SHORT).show()
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Paste", Icons.Default.ContentPaste) {
                                    if (!ensureEditable()) return@RibbonAction
                                    copiedCell?.let { src ->
                                        mutateActiveSheet(true) { ws ->
                                            val next = ws.cells.toMutableMap()
                                            selectedCellKeys().forEach { k -> next[k] = src }
                                            ws.copy(cells = next)
                                        }
                                        formulaState.set(src.rawValue)
                                    }
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Paste Sp", Icons.Default.ContentPasteGo) {
                                    if (copiedCell != null) { rollupMenuOpen = false; showPasteSpecialDialog = true }
                                    else Toast.makeText(context, "Copy a cell first", Toast.LENGTH_SHORT).show()
                                },
                                RibbonAction("Fill ↓", Icons.Default.ArrowDownward) {
                                    if (!ensureEditable()) return@RibbonAction
                                    if (selectedRow + 1 < sheet.rowCount) {
                                        val destKey = SpreadsheetUtils.toCellKey(selectedRow + 1, selectedCol)
                                        mutateActiveSheet(true) { ws ->
                                            val next = ws.cells.toMutableMap(); next[destKey] = activeCell; ws.copy(cells = next)
                                        }
                                        selectedRow += 1
                                    }
                                },
                                RibbonAction("Series", Icons.Default.AutoAwesome) { performFillSeriesDown(); rollupMenuOpen = false },
                                RibbonAction("Painter", Icons.Default.FormatPaint, active = painterStyle != null) {
                                    painterStyle = if (painterStyle == null) activeCell.style else null
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Clear", Icons.Default.Backspace, accent = OfficeTokens.DangerRed) {
                                    if (!ensureEditable()) return@RibbonAction
                                    mutateActiveSheet(true) { ws ->
                                        val next = ws.cells.toMutableMap()
                                        selectedCellKeys().forEach { next.remove(it) }
                                        ws.copy(cells = next)
                                    }
                                    formulaState.set(""); rollupMenuOpen = false
                                }
                            )
                        )
                    }
                    3 -> {
                        // INSERT: Charts, Sparkline, Pivot, Notes, Rows & Columns
                        SubmenuSectionLabel("Charts, Sparklines, Pivot & Cells")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction("Bar", Icons.Default.BarChart) { requestedChartKind = ChartKind.BAR; rollupMenuOpen = false; showChartDialog = true },
                                RibbonAction("Line", Icons.Default.ShowChart) { requestedChartKind = ChartKind.LINE; rollupMenuOpen = false; showChartDialog = true },
                                RibbonAction("Pie", Icons.Default.PieChart) { requestedChartKind = ChartKind.PIE; rollupMenuOpen = false; showChartDialog = true },
                                RibbonAction("Spark", Icons.Default.Timeline, active = sheet.sparklines.containsKey(activeKey)) { rollupMenuOpen = false; showSparklineDialog = true },
                                RibbonAction("Pivot", Icons.Default.PivotTableChart) { rollupMenuOpen = false; showPivotDialog = true },
                                RibbonAction("Note", Icons.Default.StickyNote2, active = activeCell.note.isNotBlank()) { rollupMenuOpen = false; showNoteDialog = true },
                                RibbonAction("+ Row", Icons.Default.TableRows) { insertRowAtSelected(); rollupMenuOpen = false },
                                RibbonAction("- Row", Icons.Default.DeleteSweep, accent = OfficeTokens.DangerRed) { deleteRowAtSelected(); rollupMenuOpen = false },
                                RibbonAction("+ Col", Icons.Default.ViewColumn) { insertColAtSelected(); rollupMenuOpen = false },
                                RibbonAction("- Col", Icons.Default.DeleteOutline, accent = OfficeTokens.DangerRed) { deleteColAtSelected(); rollupMenuOpen = false },
                                RibbonAction("+5 Row", glyph = "+5R") { mutateActiveSheet(true) { it.copy(rowCount = (it.rowCount + 5).coerceAtMost(200)) }; rollupMenuOpen = false },
                                RibbonAction("+3 Col", glyph = "+3C") { mutateActiveSheet(true) { it.copy(colCount = (it.colCount + 3).coerceAtMost(36)) }; rollupMenuOpen = false }
                            )
                        )
                    }
                    4 -> {
                        // PAGE LAYOUT: Print/PDF Export, Gridlines, Freeze Panes, Dynamic Col Width & Row Height Bubbles, Sheet Styles
                        SubmenuSectionLabel("Page Setup, Scale, Gridlines & Themes")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction("PDF", Icons.Default.PictureAsPdf, accent = OfficeTokens.DangerRed) { rollupMenuOpen = false; onExportFormat("PDF") },
                                RibbonAction("Save PDF", Icons.Default.DownloadForOffline, accent = OfficeTokens.DocBlue) { rollupMenuOpen = false; onSavePdfToDevice() },
                                RibbonAction("Grid", Icons.Default.GridOn, active = sheet.showGridlines) {
                                    mutateActiveSheet(true) { it.copy(showGridlines = !it.showGridlines) }
                                },
                                RibbonAction("Frz Row", Icons.Default.PushPin, active = sheet.frozenRows > 0) {
                                    mutateActiveSheet(true) { it.copy(frozenRows = if (it.frozenRows > 0) 0 else 1) }
                                },
                                RibbonAction("Frz Col", Icons.Default.ViewWeek, active = sheet.frozenCols > 0) {
                                    mutateActiveSheet(true) { it.copy(frozenCols = if (it.frozenCols > 0) 0 else 1) }
                                },
                                RibbonAction(
                                    label = "W:${colWidthScale.toInt()}",
                                    icon = Icons.Default.WidthNormal,
                                    bubbleTitle = "Column Width",
                                    bubbleOptions = listOf(74f to "Compact (74dp)", 94f to "Standard (94dp)", 122f to "Wide (122dp)", 156f to "Extra Wide (156dp)").map { (w, lbl) ->
                                        BubbleOption(lbl, selected = colWidthScale.toInt() == w.toInt()) { colWidthScale = w }
                                    }
                                ),
                                RibbonAction(
                                    label = "H:${rowHeightScale.toInt()}",
                                    icon = Icons.Default.Height,
                                    bubbleTitle = "Row Height",
                                    bubbleOptions = listOf(28f to "Compact (28dp)", 34f to "Standard (34dp)", 46f to "Tall (46dp)", 58f to "Extra Tall (58dp)").map { (h, lbl) ->
                                        BubbleOption(lbl, selected = rowHeightScale.toInt() == h.toInt()) { rowHeightScale = h }
                                    }
                                ),
                                RibbonAction(
                                    label = "Theme",
                                    icon = Icons.Default.Palette,
                                    bubbleTitle = "Quick Range Theme",
                                    bubbleOptions = listOf(
                                        Triple("Header Style", "HEADER", Color(0xFF1E3A8A)),
                                        Triple("Total Style", "TOTAL", Color(0xFF064E3B)),
                                        Triple("Positive Green", "GOOD", Color(0xFF16A34A)),
                                        Triple("Clear Style", "RESET", Color.Transparent)
                                    ).map { (lbl, code, dot) ->
                                        BubbleOption(lbl, colorDot = dot) { applyQuickCellStyle(code) }
                                    }
                                )
                            )
                        )
                    }
                    5 -> {
                        // FORMULAS: Authentic MS Excel Formulas Tab (complements the keyboard-attached fx bar!)
                        SubmenuSectionLabel("Function Library, Defined Names & Auditing")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction("AutoSum", glyph = "Σ") { performAutoSum(); rollupMenuOpen = false },
                                RibbonAction("Insert fx", Icons.Default.Functions) { rollupMenuOpen = false; showFxPicker = true },
                                RibbonAction("Other XL", Icons.Default.TableView, accent = OfficeTokens.AccentCyan) {
                                    rollupMenuOpen = false; showExternalRefPicker = true
                                },
                                RibbonAction("Names", Icons.Default.Bookmark) { rollupMenuOpen = false; showNameManagerDialog = true },
                                RibbonAction("Preced.", Icons.Default.AccountTree, accent = OfficeTokens.AccentCyan, active = tracePrecedents) { tracePrecedents = !tracePrecedents },
                                RibbonAction("Depend.", Icons.Default.CallMade, accent = OfficeTokens.SlideOrange, active = traceDependents) { traceDependents = !traceDependents },
                                RibbonAction("Show fx", Icons.Default.Code, active = showFormulasMode) { showFormulasMode = !showFormulasMode },
                                RibbonAction("GoalSeek", Icons.Default.TrackChanges) { rollupMenuOpen = false; showGoalSeekDialog = true }
                            )
                        )
                    }
                    6 -> {
                        // DATA: Sort Bubble, AutoFilter, Duplicates, Text-to-Columns, Validation, Cond Format, Pivot, Goal Seek
                        SubmenuSectionLabel("Sort, Filter, Data Tools & What-If")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction(
                                    label = "Sort",
                                    icon = Icons.Default.SortByAlpha,
                                    bubbleTitle = "Sort Active Column",
                                    bubbleOptions = listOf(
                                        BubbleOption("Sort A → Z (Ascending)", icon = Icons.Default.ArrowUpward) { sortByActiveColumn(true); rollupMenuOpen = false },
                                        BubbleOption("Sort Z → A (Descending)", icon = Icons.Default.ArrowDownward) { sortByActiveColumn(false); rollupMenuOpen = false }
                                    )
                                ),
                                RibbonAction("Filter", Icons.Default.FilterAlt, active = sheet.filterCol != null) { rollupMenuOpen = false; showFilterDialog = true },
                                RibbonAction("No Dups", Icons.Default.CleaningServices) { removeDuplicateRows(); rollupMenuOpen = false },
                                RibbonAction("Txt→Col", Icons.Default.CallSplit) { splitTextToColumns(); rollupMenuOpen = false },
                                RibbonAction("Validate", Icons.Default.Rule, active = activeCell.validation != null) { rollupMenuOpen = false; showValidationDialog = true },
                                RibbonAction("GoalSeek", Icons.Default.TrackChanges) { rollupMenuOpen = false; showGoalSeekDialog = true },
                                RibbonAction("Cond(${sheet.conditionalRules.size})", Icons.Default.FormatPaint) { rollupMenuOpen = false; showCondFormatDialog = true },
                                RibbonAction("Pivot", Icons.Default.PivotTableChart) { rollupMenuOpen = false; showPivotDialog = true }
                            )
                        )
                    }
                    7 -> {
                        // REVIEW: Cell Notes, Data Validation, Protect/Unlock Sheet, Live Regex Find/Replace, Workbook Info
                        SubmenuSectionLabel("Comments, Protection & Workbook Review")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction("Note", Icons.Default.StickyNote2, active = activeCell.note.isNotBlank()) { rollupMenuOpen = false; showNoteDialog = true },
                                RibbonAction(if (sheet.isProtected) "Unlock" else "Protect", Icons.Default.Lock, accent = OfficeTokens.FolderAmber, active = sheet.isProtected) {
                                    mutateActiveSheet(true) { it.copy(isProtected = !it.isProtected) }
                                },
                                RibbonAction("Validate", Icons.Default.Rule, active = activeCell.validation != null) { rollupMenuOpen = false; showValidationDialog = true },
                                RibbonAction("Find/Rep", Icons.Default.FindReplace, active = showInlineFind) { rollupMenuOpen = false; showInlineFind = true },
                                RibbonAction("Stats", Icons.Default.Info) { rollupMenuOpen = false; showDocPropertiesDialog = true }
                            )
                        )
                    }
                    else -> {
                        // VIEW: Freeze Panes, Gridlines, Hide/Show Rows & Cols, Dynamic Col/Row Size Bubbles, Show Formulas, Duplicate Sheet
                        SubmenuSectionLabel("Window, Freeze, Hide & Sizing")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction("Frz Row", Icons.Default.PushPin, active = sheet.frozenRows > 0) {
                                    mutateActiveSheet(true) { it.copy(frozenRows = if (it.frozenRows > 0) 0 else 1) }
                                },
                                RibbonAction("Frz Col", Icons.Default.ViewWeek, active = sheet.frozenCols > 0) {
                                    mutateActiveSheet(true) { it.copy(frozenCols = if (it.frozenCols > 0) 0 else 1) }
                                },
                                RibbonAction("Grid", Icons.Default.GridOn, active = sheet.showGridlines) {
                                    mutateActiveSheet(true) { it.copy(showGridlines = !it.showGridlines) }
                                },
                                RibbonAction("Hide R", Icons.Default.VisibilityOff) {
                                    if (selectedRow > 0) mutateActiveSheet(true) { it.copy(hiddenRows = it.hiddenRows + selectedRow) }
                                },
                                RibbonAction("Hide C", Icons.Default.HideSource) {
                                    mutateActiveSheet(true) { it.copy(hiddenCols = it.hiddenCols + selectedCol) }
                                },
                                RibbonAction("Show All", Icons.Default.Visibility, active = sheet.hiddenRows.isNotEmpty() || sheet.hiddenCols.isNotEmpty()) {
                                    mutateActiveSheet(true) { it.copy(hiddenRows = emptySet(), hiddenCols = emptySet()) }
                                },
                                RibbonAction(
                                    label = "W:${colWidthScale.toInt()}",
                                    icon = Icons.Default.WidthNormal,
                                    bubbleTitle = "Column Width",
                                    bubbleOptions = listOf(74f to "Compact (74dp)", 94f to "Standard (94dp)", 122f to "Wide (122dp)", 156f to "Extra Wide (156dp)").map { (w, lbl) ->
                                        BubbleOption(lbl, selected = colWidthScale.toInt() == w.toInt()) { colWidthScale = w }
                                    }
                                ),
                                RibbonAction(
                                    label = "H:${rowHeightScale.toInt()}",
                                    icon = Icons.Default.Height,
                                    bubbleTitle = "Row Height",
                                    bubbleOptions = listOf(28f to "Compact (28dp)", 34f to "Standard (34dp)", 46f to "Tall (46dp)", 58f to "Extra Tall (58dp)").map { (h, lbl) ->
                                        BubbleOption(lbl, selected = rowHeightScale.toInt() == h.toInt()) { rowHeightScale = h }
                                    }
                                ),
                                RibbonAction("Formulas", Icons.Default.Code, active = showFormulasMode) { showFormulasMode = !showFormulasMode },
                                RibbonAction("Dup Sht", Icons.Default.ContentCopy) {
                                    onUpdateWorkbook(true) { wb ->
                                        wb.copy(sheets = wb.sheets + sheet.copy(id = newUid("sh"), name = "${sheet.name} (2)"), activeSheetIndex = wb.sheets.size)
                                    }
                                    rollupMenuOpen = false
                                }
                            )
                        )
                    }
                }
            }
        )
    }

    // Sub-dialogs
    if (showDocPropertiesDialog) {
        DocumentPropertiesDialog(
            tab = tab,
            liveStatsSummary = "${workbook.sheets.size} worksheet(s) • ${sheet.cells.size} populated cells • ${workbook.namedRanges.size} named range(s)",
            onDismiss = { showDocPropertiesDialog = false }
        )
    }
    if (showRenameWorkbookDialog) {
        AlertDialog(
            onDismissRequest = { showRenameWorkbookDialog = false },
            title = { Text("Rename Workbook") },
            text = {
                OutlinedTextField(
                    value = renameWorkbookDraft,
                    onValueChange = { renameWorkbookDraft = it },
                    singleLine = true,
                    label = { Text("Workbook name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameWorkbookDraft.isNotBlank()) onRenameTab(renameWorkbookDraft)
                    showRenameWorkbookDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRenameWorkbookDialog = false }) { Text("Cancel") } }
        )
    }
    if (showFxPicker) {
        FunctionPickerDialog(
            onDismiss = { showFxPicker = false },
            onInsertFormula = { fnTemplate ->
                formulaState.ensureFormulaMode(activeSheetIdx, activeKey, activeCell.rawValue)
                formulaState.set(fnTemplate)
            }
        )
    }

    if (showExternalRefPicker) {
        ExternalWorkbookRefPickerDialog(
            otherExcelTabs = otherOpenExcelTabs,
            externalWorkbooksMap = externalWorkbooksMap,
            onDismiss = { showExternalRefPicker = false },
            onInsertReference = { extRef ->
                formulaState.ensureFormulaMode(activeSheetIdx, activeKey, activeCell.rawValue)
                if (!formulaState.text.trimStart().startsWith("=")) {
                    formulaState.set("=$extRef")
                } else {
                    formulaState.insertRawReference(extRef)
                }
            }
        )
    }

    if (showChartDialog) {
        SheetChartDialog(
            sheet = sheet, evaluated = evaluatedMap, initialKind = requestedChartKind,
            onDismiss = { showChartDialog = false },
            onSaveChart = { chart -> mutateActiveSheet(true) { it.copy(charts = listOf(chart)) } }
        )
    }

    if (showColorDialog) {
        SheetColorDialog(
            currentTextHex = activeCell.style.textColorHex, currentBgHex = activeCell.style.bgColorHex,
            onDismiss = { showColorDialog = false },
            onApply = { txtHex, bgHex -> mutateSelectedRangeStyle { it.copy(textColorHex = txtHex, bgColorHex = bgHex) } }
        )
    }

    if (showCondFormatDialog) {
        SheetConditionalFormatDialog(
            activeCol = selectedCol, rules = sheet.conditionalRules, onDismiss = { showCondFormatDialog = false },
            onAddRule = { rule -> mutateActiveSheet(true) { it.copy(conditionalRules = it.conditionalRules + rule) } },
            onDeleteRule = { rid -> mutateActiveSheet(true) { it.copy(conditionalRules = it.conditionalRules.filterNot { r -> r.id == rid }) } }
        )
    }

    if (showValidationDialog) {
        SheetDataValidationDialog(
            cellKey = activeKey, current = activeCell.validation, onDismiss = { showValidationDialog = false },
            onSave = { rule ->
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    next[activeKey] = (next[activeKey] ?: SheetCell()).copy(validation = rule)
                    ws.copy(cells = next)
                }
            }
        )
    }

    if (showValidationPicker && activeCell.validation?.allowedValues?.isNotEmpty() == true) {
        SheetValidationPickerDialog(
            cellKey = activeKey, options = activeCell.validation.allowedValues,
            onDismiss = { showValidationPicker = false },
            onSelect = { chosen -> formulaState.set(chosen); commitFormula(chosen) }
        )
    }

    if (showFindDialog) {
        SheetFindReplaceDialog(
            sheet = sheet, onDismiss = { showFindDialog = false },
            onReplaceAll = { find, replace ->
                if (!ensureEditable()) return@SheetFindReplaceDialog
                val regex = Regex(Regex.escape(find), RegexOption.IGNORE_CASE)
                mutateActiveSheet(true) { ws -> ws.copy(cells = ws.cells.mapValues { (_, c) -> c.copy(rawValue = regex.replace(c.rawValue, replace)) }) }
            }
        )
    }

    if (showPivotDialog) SheetPivotSummaryDialog(sheet = sheet, evaluated = evaluatedMap, onDismiss = { showPivotDialog = false })

    if (showNoteDialog) {
        SheetCellNoteDialog(
            cellKey = activeKey, currentNote = activeCell.note, onDismiss = { showNoteDialog = false },
            onSave = { noteText ->
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    next[activeKey] = (next[activeKey] ?: SheetCell()).copy(note = noteText)
                    ws.copy(cells = next)
                }
            }
        )
    }

    if (showNameManagerDialog) {
        SheetNameManagerDialog(
            namedRanges = workbook.namedRanges,
            suggestedRef = rangeLabel,
            onDismiss = { showNameManagerDialog = false },
            onAddNamedRange = { name, ref -> onUpdateWorkbook(true) { it.copy(namedRanges = it.namedRanges + (name to ref)) } },
            onDeleteNamedRange = { name -> onUpdateWorkbook(true) { it.copy(namedRanges = it.namedRanges - name) } }
        )
    }

    if (showGoalSeekDialog) {
        SheetGoalSeekDialog(
            workbook = workbook,
            activeSheetIdx = activeSheetIdx,
            defaultTargetCell = activeKey,
            onDismiss = { showGoalSeekDialog = false },
            onApplySolution = { changeKey, solved ->
                if (!ensureEditable()) return@SheetGoalSeekDialog
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    next[changeKey] = (next[changeKey] ?: SheetCell()).copy(rawValue = solved.toString())
                    ws.copy(cells = next)
                }
                Toast.makeText(context, "Goal Seek solved: $changeKey = $solved", Toast.LENGTH_LONG).show()
            }
        )
    }

    if (showSparklineDialog) {
        SheetSparklineDialog(
            cellKey = activeKey,
            currentRange = sheet.sparklines[activeKey].orEmpty(),
            onDismiss = { showSparklineDialog = false },
            onSave = { rangeStr ->
                mutateActiveSheet(true) { ws ->
                    val next = ws.sparklines.toMutableMap()
                    if (rangeStr == null) next.remove(activeKey) else next[activeKey] = rangeStr
                    ws.copy(sparklines = next)
                }
            }
        )
    }

    if (showPasteSpecialDialog && copiedCell != null) {
        SheetPasteSpecialDialog(
            onDismiss = { showPasteSpecialDialog = false },
            onChoose = { mode ->
                if (!ensureEditable()) return@SheetPasteSpecialDialog
                val src = copiedCell!!
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    selectedCellKeys().forEach { k ->
                        val cur = next[k] ?: SheetCell()
                        next[k] = when (mode) {
                            "VALUES" -> cur.copy(rawValue = copiedEvaluatedValue)
                            "FORMULAS" -> cur.copy(rawValue = src.rawValue)
                            "FORMAT" -> cur.copy(style = src.style)
                            else -> src
                        }
                    }
                    ws.copy(cells = next)
                }
            }
        )
    }

    if (showFilterDialog) {
        var filterInput by remember { mutableStateOf(sheet.filterQuery) }
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text("AutoFilter Col ${SpreadsheetUtils.colIndexToName(selectedCol)}") },
            text = { OutlinedTextField(value = filterInput, onValueChange = { filterInput = it }, label = { Text("Show rows containing...") }, singleLine = true) },
            confirmButton = {
                Button(onClick = { mutateActiveSheet(true) { it.copy(filterCol = selectedCol, filterQuery = filterInput) }; showFilterDialog = false }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { mutateActiveSheet(true) { it.copy(filterCol = null, filterQuery = "") }; showFilterDialog = false }) { Text("Clear") }
            }
        )
    }

    if (showRenameSheetDialog) {
        var nameInput by remember { mutableStateOf(sheet.name) }
        AlertDialog(
            onDismissRequest = { showRenameSheetDialog = false },
            title = { Text("Worksheet Options") },
            text = { OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Sheet name") }, singleLine = true) },
            confirmButton = {
                Button(onClick = { if (nameInput.isNotBlank()) mutateActiveSheet(true) { it.copy(name = nameInput.trim()) }; showRenameSheetDialog = false }) { Text("Rename") }
            },
            dismissButton = {
                if (workbook.sheets.size > 1) {
                    TextButton(onClick = {
                        onUpdateWorkbook(true) { wb -> wb.copy(sheets = wb.sheets.filterIndexed { i, _ -> i != activeSheetIdx }, activeSheetIndex = (activeSheetIdx - 1).coerceAtLeast(0)) }
                        showRenameSheetDialog = false
                    }) { Text("Delete", color = OfficeTokens.DangerRed) }
                }
            }
        )
    }
}

// Parses cell references and A1:B5 ranges from a formula string for Trace Precedents & Trace Dependents
private fun extractPrecedentCellKeys(formula: String): Set<String> {
    val result = mutableSetOf<String>()
    val rangeRegex = Regex("([A-Z]{1,2}[0-9]{1,3}):([A-Z]{1,2}[0-9]{1,3})", RegexOption.IGNORE_CASE)
    rangeRegex.findAll(formula).forEach { m ->
        val start = SpreadsheetUtils.parseCellKey(m.groupValues[1].uppercase())
        val end = SpreadsheetUtils.parseCellKey(m.groupValues[2].uppercase())
        if (start != null && end != null) {
            for (r in minOf(start.first, end.first)..maxOf(start.first, end.first)) {
                for (c in minOf(start.second, end.second)..maxOf(start.second, end.second)) result.add(SpreadsheetUtils.toCellKey(r, c))
            }
        }
    }
    val cellRegex = Regex("(?<![A-Z0-9_])([A-Z]{1,2}[0-9]{1,3})(?![A-Z0-9_(])", RegexOption.IGNORE_CASE)
    cellRegex.findAll(formula).forEach { m -> result.add(m.groupValues[1].uppercase()) }
    return result
}

// Extracts numeric values from a sparkline range string like "B2:E2"
private fun extractSparklineValues(rangeExpr: String, evaluated: Map<String, EvalValue>): List<Double> {
    val parts = rangeExpr.split(":")
    if (parts.size != 2) return emptyList()
    val p1 = SpreadsheetUtils.parseCellKey(parts[0].trim()) ?: return emptyList()
    val p2 = SpreadsheetUtils.parseCellKey(parts[1].trim()) ?: return emptyList()
    return buildList {
        for (r in minOf(p1.first, p2.first)..maxOf(p1.first, p2.first)) {
            for (c in minOf(p1.second, p2.second)..maxOf(p1.second, p2.second)) {
                evaluated[SpreadsheetUtils.toCellKey(r, c)]?.toDoubleOrNull()?.let { add(it) }
            }
        }
    }
}

// Renders a single synchronized spreadsheet row supporting Frozen Col A, Hidden Cols, Merged Spans, Range Selection, Sparklines & Borders
@Composable
private fun SpreadsheetGridRow(
    rowIndex: Int,
    sheet: Worksheet,
    evaluatedMap: Map<String, EvalValue>,
    precedentCells: Set<String>,
    dependentCells: Set<String>,
    findMatchedCells: Set<String>,
    activeFindCellKey: String?,
    selectedRow: Int,
    selectedCol: Int,
    minSelRow: Int,
    maxSelRow: Int,
    minSelCol: Int,
    maxSelCol: Int,
    colWidthDp: Float,
    baseRowHeightDp: Float,
    showFormulas: Boolean,
    hScroll: androidx.compose.foundation.ScrollState,
    isFrozen: Boolean,
    onSelectCell: (row: Int, col: Int) -> Unit,
    onLongPressCell: (row: Int, col: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isRowSelected = rowIndex in minSelRow..maxSelRow
    val rowHeightDp = remember(rowIndex, sheet.cells, baseRowHeightDp) {
        val anyWrapped = (0 until sheet.colCount).any { c -> sheet.cells[SpreadsheetUtils.toCellKey(rowIndex, c)]?.style?.wrapText == true }
        if (anyWrapped) (baseRowHeightDp + 18f).dp else baseRowHeightDp.dp
    }

    Row(modifier = Modifier.fillMaxWidth().background(if (isFrozen) colors.surfaceVariant.copy(alpha = 0.35f) else Color.Transparent)) {
        Box(
            modifier = Modifier
                .width(40.dp).height(rowHeightDp)
                .background(if (isRowSelected) OfficeTokens.SheetGreen.copy(alpha = 0.22f) else colors.surfaceVariant)
                .border(0.5.dp, colors.outline.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Text("${rowIndex + 1}", fontSize = 11.sp, fontWeight = if (isRowSelected) FontWeight.Bold else FontWeight.Normal, color = if (isRowSelected) OfficeTokens.SheetGreen else colors.onSurfaceVariant)
        }

        if (sheet.frozenCols > 0 && 0 !in sheet.hiddenCols) {
            SpreadsheetCellBox(
                rowIndex = rowIndex, colIndex = 0, colSpan = 1, rowHeightDp = rowHeightDp, colWidthDp = colWidthDp,
                sheet = sheet, evaluatedMap = evaluatedMap, precedentCells = precedentCells, dependentCells = dependentCells,
                findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                selectedRow = selectedRow, selectedCol = selectedCol,
                inRange = rowIndex in minSelRow..maxSelRow && 0 in minSelCol..maxSelCol,
                showFormulas = showFormulas, onSelectCell = onSelectCell, onLongPressCell = onLongPressCell
            )
        }

        Row(modifier = Modifier.horizontalScroll(hScroll)) {
            var c = if (sheet.frozenCols > 0) 1 else 0
            while (c < sheet.colCount) {
                if (c in sheet.hiddenCols) { c++; continue }
                val merge = sheet.merges.find { it.startRow == rowIndex && it.startCol == c }
                val span = merge?.colSpan?.coerceIn(1, sheet.colCount - c) ?: 1
                SpreadsheetCellBox(
                    rowIndex = rowIndex, colIndex = c, colSpan = span, rowHeightDp = rowHeightDp, colWidthDp = colWidthDp,
                    sheet = sheet, evaluatedMap = evaluatedMap, precedentCells = precedentCells, dependentCells = dependentCells,
                    findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                    selectedRow = selectedRow, selectedCol = selectedCol,
                    inRange = rowIndex in minSelRow..maxSelRow && c in minSelCol..maxSelCol,
                    showFormulas = showFormulas, onSelectCell = onSelectCell, onLongPressCell = onLongPressCell
                )
                c += span
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpreadsheetCellBox(
    rowIndex: Int,
    colIndex: Int,
    colSpan: Int,
    rowHeightDp: androidx.compose.ui.unit.Dp,
    colWidthDp: Float,
    sheet: Worksheet,
    evaluatedMap: Map<String, EvalValue>,
    precedentCells: Set<String>,
    dependentCells: Set<String>,
    findMatchedCells: Set<String>,
    activeFindCellKey: String?,
    selectedRow: Int,
    selectedCol: Int,
    inRange: Boolean,
    showFormulas: Boolean,
    onSelectCell: (row: Int, col: Int) -> Unit,
    onLongPressCell: (row: Int, col: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val key = SpreadsheetUtils.toCellKey(rowIndex, colIndex)
    val cell = sheet.cells[key]
    val evalVal = evaluatedMap[key] ?: EvalValue.Empty
    val style = cell?.style ?: CellStyle()
    val isSelected = rowIndex == selectedRow && colIndex == selectedCol
    val isPrecedent = key in precedentCells
    val isDependent = key in dependentCells
    val isActiveFindMatch = key == activeFindCellKey
    val isFindMatch = key in findMatchedCells
    val sparkRange = sheet.sparklines[key]

    val condMatch = if (evalVal !is EvalValue.Empty) FormulaEngine.matchConditionalRule(sheet, colIndex, evalVal) else null
    val baseBg = OfficeTokens.parseHexColor(condMatch?.first ?: style.bgColorHex, Color.Transparent)
    val cellBg = when {
        isActiveFindMatch -> OfficeTokens.SlideOrange.copy(alpha = 0.36f)
        isFindMatch -> OfficeTokens.FolderAmber.copy(alpha = 0.28f)
        baseBg != Color.Transparent -> baseBg
        inRange && !isSelected -> OfficeTokens.SheetGreen.copy(alpha = 0.14f)
        isPrecedent -> OfficeTokens.AccentCyan.copy(alpha = 0.14f)
        isDependent -> OfficeTokens.SlideOrange.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val defaultInk = if (evalVal is EvalValue.Err) OfficeTokens.DangerRed else colors.onSurface
    val ink = OfficeTokens.parseHexColor(condMatch?.second ?: style.textColorHex, defaultInk)

    val display = if (showFormulas && cell?.rawValue?.startsWith("=") == true) cell.rawValue else SpreadsheetUtils.formatValue(evalVal, style)
    val decorations = buildList {
        if (style.underline) add(TextDecoration.Underline)
        if (style.strikethrough) add(TextDecoration.LineThrough)
    }

    val borderWidth = when {
        isActiveFindMatch -> 2.dp
        isSelected -> 2.dp
        isFindMatch || isPrecedent || isDependent -> 1.5.dp
        style.borderStyle == CellBorderStyle.THICK_BOX -> 1.8.dp
        style.borderStyle == CellBorderStyle.ALL -> 1.dp
        style.borderStyle == CellBorderStyle.NONE -> 0.dp
        sheet.showGridlines -> 0.5.dp
        else -> 0.dp
    }
    val borderColor = when {
        isActiveFindMatch -> OfficeTokens.SlideOrange
        isSelected -> OfficeTokens.SheetGreen
        isFindMatch -> OfficeTokens.FolderAmber
        isPrecedent -> OfficeTokens.AccentCyan
        isDependent -> OfficeTokens.SlideOrange
        style.borderStyle in listOf(CellBorderStyle.ALL, CellBorderStyle.THICK_BOX) -> colors.onSurface.copy(alpha = 0.7f)
        sheet.showGridlines -> colors.outline.copy(alpha = 0.35f)
        else -> Color.Transparent
    }

    val boxAlignment = when (style.vAlign) {
        VerticalAlign.TOP -> when (style.align) {
            HorizontalAlign.CENTER -> Alignment.TopCenter; HorizontalAlign.RIGHT -> Alignment.TopEnd; else -> Alignment.TopStart
        }
        VerticalAlign.BOTTOM -> when (style.align) {
            HorizontalAlign.CENTER -> Alignment.BottomCenter; HorizontalAlign.RIGHT -> Alignment.BottomEnd; else -> Alignment.BottomStart
        }
        VerticalAlign.MIDDLE -> when (style.align) {
            HorizontalAlign.CENTER -> Alignment.Center; HorizontalAlign.RIGHT -> Alignment.CenterEnd; else -> Alignment.CenterStart
        }
    }

    Box(
        modifier = Modifier
            .width((colWidthDp * colSpan).dp)
            .height(rowHeightDp)
            .background(cellBg)
            .let { if (borderWidth > 0.dp) it.border(borderWidth, borderColor) else it }
            .drawBehind {
                // Accounting double bottom border for Total cells
                if (style.borderStyle == CellBorderStyle.BOTTOM_DOUBLE) {
                    val y1 = size.height - 2f
                    val y2 = size.height - 6f
                    drawLine(OfficeTokens.SheetGreen, Offset(0f, y1), Offset(size.width, y1), strokeWidth = 1.6f)
                    drawLine(OfficeTokens.SheetGreen, Offset(0f, y2), Offset(size.width, y2), strokeWidth = 1.6f)
                }
            }
            .combinedClickable(
                onClick = { onSelectCell(rowIndex, colIndex) },
                onLongClick = { onLongPressCell(rowIndex, colIndex) }
            )
            .padding(horizontal = 5.dp, vertical = 2.dp),
        contentAlignment = boxAlignment
    ) {
        if (!sparkRange.isNullOrBlank()) {
            // Inline MS Excel Sparkline mini trendline chart
            val pts = remember(sparkRange, evaluatedMap) { extractSparklineValues(sparkRange, evaluatedMap) }
            if (pts.size >= 2) {
                Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 3.dp)) {
                    val minV = pts.minOrNull() ?: 0.0
                    val maxV = pts.maxOrNull() ?: 1.0
                    val span = (maxV - minV).let { if (it == 0.0) 1.0 else it }
                    val path = Path()
                    pts.forEachIndexed { idx, v ->
                        val px = size.width * idx / (pts.size - 1).coerceAtLeast(1)
                        val py = size.height - ((v - minV) / span * size.height).toFloat()
                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(path, OfficeTokens.SheetGreen, style = Stroke(width = 2.4f))
                }
            } else {
                Text("Spark?", fontSize = 9.sp, color = OfficeTokens.SheetGreen)
            }
        } else {
            Text(
                text = display,
                color = ink,
                fontSize = style.fontSizeSp.sp,
                fontFamily = if (evalVal is EvalValue.Num || showFormulas) JetBrainsMonoFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
                maxLines = if (style.wrapText) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (style.textRotationDeg != 0f) Modifier.rotate(style.textRotationDeg) else Modifier
            )
        }

        if (!cell?.note.isNullOrBlank()) {
            Box(modifier = Modifier.align(Alignment.TopEnd).size(6.dp).background(OfficeTokens.SlideOrange))
        }
    }
}

// Clean keyboard-attached bottom Formula Bar (Formula suggestions float smoothly in translucent roll-up over canvas)
@Composable
private fun SheetsFormulaBarDock(
    formulaState: FormulaDraftState,
    activeSheetIdx: Int,
    activeCellKey: String,
    activeCellOriginalRaw: String,
    rangeLabel: String,
    rangeSelecting: Boolean,
    hasListValidation: Boolean,
    isProtected: Boolean,
    onTapCellRefChip: () -> Unit,
    onOpenFxPicker: () -> Unit,
    onCommit: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val draftText = formulaState.text
    val cursorPos = formulaState.cursor
    val isFormulaActive = formulaState.isFormulaMode

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant)
            .border(0.5.dp, if (isFormulaActive) OfficeTokens.AccentCyan.copy(alpha = 0.65f) else colors.outline.copy(alpha = 0.5f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        formulaState.rangeBuildArmed || rangeSelecting -> OfficeTokens.AccentCyan.copy(alpha = 0.24f)
                        isFormulaActive -> OfficeTokens.AccentCyan.copy(alpha = 0.16f)
                        else -> OfficeTokens.SheetGreen.copy(alpha = 0.18f)
                    }
                )
                .clickable(onClick = onTapCellRefChip)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = rangeLabel + if (hasListValidation && !isFormulaActive) " ▾" else "",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                fontFamily = JetBrainsMonoFamily,
                color = if (rangeSelecting || isFormulaActive) OfficeTokens.AccentCyan else OfficeTokens.SheetGreen
            )
        }

        IconButton(onClick = onOpenFxPicker, modifier = Modifier.testTag("sheets_fx_button")) {
            Text("fx", fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, color = OfficeTokens.SheetGreen, fontSize = 15.sp)
        }

        val safeCursor = cursorPos.coerceIn(0, draftText.length)
        val tfValue = TextFieldValue(text = draftText, selection = TextRange(safeCursor))
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface)
                .border(1.dp, if (isFormulaActive) OfficeTokens.AccentCyan.copy(alpha = 0.7f) else colors.outline.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            BasicTextField(
                value = tfValue,
                onValueChange = { next ->
                    val nextText = next.text
                    if (nextText.trimStart().startsWith("=")) {
                        formulaState.ensureFormulaMode(activeSheetIdx, activeCellKey, activeCellOriginalRaw)
                    } else if (formulaState.isFormulaMode && nextText.isEmpty()) {
                        formulaState.exitFormulaMode()
                    }
                    // Typing characters manually clears point-ref replacement span so subsequent taps insert cleanly
                    if (nextText != formulaState.text) {
                        formulaState.clearPointAnchor()
                    }
                    formulaState.text = nextText
                    formulaState.cursor = next.selection.end
                },
                readOnly = isProtected,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onCommit(formulaState.text) }),
                cursorBrush = SolidColor(OfficeTokens.SheetGreen),
                textStyle = TextStyle(color = colors.onSurface, fontFamily = JetBrainsMonoFamily, fontSize = 12.5.sp),
                decorationBox = { inner ->
                    if (draftText.isEmpty()) Text("Value or =FORMULA(...)", color = colors.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 11.5.sp)
                    inner()
                },
                modifier = Modifier.fillMaxWidth().testTag("sheets_formula_input")
            )
        }

        IconButton(
            onClick = { onCommit(formulaState.text) },
            modifier = Modifier.testTag("sheets_commit_formula_btn")
        ) {
            Icon(Icons.Default.Check, contentDescription = "Apply Formula", tint = OfficeTokens.SheetGreen)
        }
    }
}
