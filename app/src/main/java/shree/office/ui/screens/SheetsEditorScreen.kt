package shree.office.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import kotlin.math.roundToInt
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
    onExportClick: () -> Unit,
    onOpenLocalShare: (() -> Unit)? = null,
    onPrintClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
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

    var ribbonTabIndex by remember { mutableIntStateOf(1) } // 0 = File, 1 = Home
    var rollupMenuOpen by remember { mutableStateOf(false) }
    var showFormulasMode by remember { mutableStateOf(false) }
    var tracePrecedents by remember { mutableStateOf(false) }
    var traceDependents by remember { mutableStateOf(false) }
    var colWidthScale by remember { mutableFloatStateOf(94f) }
    var rowHeightScale by remember { mutableFloatStateOf(34f) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var isPageBreakView by remember { mutableStateOf(false) }
    var activeSheetBubbleOpen by remember { mutableStateOf(false) }

    val zoomedColWidth = (colWidthScale * zoomScale).coerceIn(52f, 260f)
    val zoomedRowHeight = (rowHeightScale * zoomScale).coerceIn(22f, 96f)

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
    var showAiCopilotDialog by remember { mutableStateOf(false) }
    var showAiSettingsDialog by remember { mutableStateOf(false) }
    var showCellContextMenu by remember { mutableStateOf(false) }

    // Other open Excel workbooks available for live cross-file references (`'[OtherBook]Sheet1'!A1:B5`)
    val otherOpenExcelTabs = remember(openTabs, tab.tabId) {
        openTabs.filter { it.type == OfficeFileType.SHEET && it.tabId != tab.tabId && it.sheetWorkbook != null }
    }
    val externalWorkbooksMap = remember(otherOpenExcelTabs) {
        otherOpenExcelTabs.associate { it.fileEntry.title to it.sheetWorkbook!! }
    }

    // Full 2-pass worksheet evaluation returning spilled values, spill ownership & bounding rectangles
    val evalResult = remember(workbook.sheets, workbook.namedRanges, activeSheetIdx, externalWorkbooksMap) {
        FormulaEngine.evaluateWorksheetFull(workbook, activeSheetIdx, externalWorkbooksMap)
    }
    val evaluatedMap = evalResult.values
    val spillOwners = evalResult.spillOwners
    val spillOwnerKey = remember(activeKey, spillOwners) { spillOwners[activeKey] }
    val spillDisplayRaw = remember(activeCell.rawValue, spillOwnerKey, sheet.cells) {
        if (activeCell.rawValue.isNotEmpty() || spillOwnerKey == null) activeCell.rawValue
        else sheet.cells[spillOwnerKey]?.rawValue.orEmpty()
    }
    LaunchedEffect(activeSheetIdx, activeKey, spillDisplayRaw, formulaState.isFormulaMode) {
        if (!formulaState.isFormulaMode) {
            formulaState.set(spillDisplayRaw)
        }
    }
    val spillRects = evalResult.spillRects
    val spillMaxRow = remember(spillRects) { spillRects.values.maxOfOrNull { it.endRow + 2 } ?: 0 }
    val effectiveRowCount = maxOf(sheet.rowCount, spillMaxRow).coerceAtMost(200)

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

    // Computes visible rows applying AutoFilter, interactive Slicers, spill auto-expand, and hiddenRows
    val visibleRows = remember(effectiveRowCount, sheet.filterCol, sheet.filterQuery, sheet.slicerSelectedValues, sheet.hiddenRows, evaluatedMap) {
        val fCol = sheet.filterCol
        val fQuery = sheet.filterQuery.trim()
        val activeSlicers = sheet.slicerSelectedValues.filterValues { it.isNotEmpty() }
        buildList {
            for (r in 0 until effectiveRowCount) {
                if (r in sheet.hiddenRows) continue
                if (r == 0) { add(r); continue }
                if (fCol != null && fQuery.isNotEmpty()) {
                    val v = evaluatedMap[SpreadsheetUtils.toCellKey(r, fCol)]?.asPlainString() ?: ""
                    if (!v.contains(fQuery, ignoreCase = true)) continue
                }
                val slicerOk = activeSlicers.all { (sCol, allowed) ->
                    val cellText = evaluatedMap[SpreadsheetUtils.toCellKey(r, sCol)]?.asPlainString()?.trim().orEmpty()
                    cellText in allowed
                }
                if (slicerOk) add(r)
            }
        }
    }

    // Smart Fill-Handle execution (shifts Excel formula refs with `$` preservation OR extends series)
    fun performFillHandleDrag(deltaRows: Int, deltaCols: Int) {
        if (!ensureEditable() || (deltaRows == 0 && deltaCols == 0)) return
        val srcRaw = activeCell.rawValue.trim()
        val srcStyle = activeCell.style
        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val quarters = listOf("Q1", "Q2", "Q3", "Q4")

        val stepCount = maxOf(kotlin.math.abs(deltaRows), kotlin.math.abs(deltaCols))
        val dR = if (deltaRows > 0) 1 else if (deltaRows < 0) -1 else 0
        val dC = if (deltaCols > 0) 1 else if (deltaCols < 0) -1 else 0

        mutateActiveSheet(true) { ws ->
            val next = ws.cells.toMutableMap()
            var lastR = selectedRow
            var lastC = selectedCol
            for (step in 1..stepCount) {
                val tr = (selectedRow + dR * step).coerceIn(0, ws.rowCount - 1)
                val tc = (selectedCol + dC * step).coerceIn(0, ws.colCount - 1)
                val tKey = SpreadsheetUtils.toCellKey(tr, tc)
                val newRaw = when {
                    srcRaw.startsWith("=") -> SpreadsheetUtils.shiftFormulaReferences(srcRaw, tr - selectedRow, tc - selectedCol)
                    srcRaw.toDoubleOrNull() != null -> {
                        val base = srcRaw.toDouble()
                        val v = base + step
                        if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
                    }
                    months.indexOfFirst { it.equals(srcRaw, ignoreCase = true) } >= 0 ->
                        months[(months.indexOfFirst { it.equals(srcRaw, ignoreCase = true) } + step) % 12]
                    days.indexOfFirst { it.equals(srcRaw, ignoreCase = true) } >= 0 ->
                        days[(days.indexOfFirst { it.equals(srcRaw, ignoreCase = true) } + step) % 7]
                    quarters.indexOfFirst { it.equals(srcRaw, ignoreCase = true) } >= 0 ->
                        quarters[(quarters.indexOfFirst { it.equals(srcRaw, ignoreCase = true) } + step) % 4]
                    else -> srcRaw
                }
                next[tKey] = (next[tKey] ?: SheetCell()).copy(rawValue = newRaw, style = srcStyle)
                lastR = tr; lastC = tc
            }
            rangeSelecting = true; rangeEndRow = lastR; rangeEndCol = lastC
            ws.copy(cells = next)
        }
        Toast.makeText(context, "Auto-filled $stepCount cell(s) from $activeKey", Toast.LENGTH_SHORT).show()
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .desktopShortcuts(
                onSave = onSave,
                onUndo = onUndo,
                onRedo = onRedo,
                onFind = { showInlineFind = true },
                onBold = { mutateSelectedRangeStyle { it.copy(bold = !it.bold) } },
                onItalic = { mutateSelectedRangeStyle { it.copy(italic = !it.italic) } },
                onUnderline = { mutateSelectedRangeStyle { it.copy(underline = !it.underline) } },
                onCopy = {
                    copiedCell = activeCell
                    copiedEvaluatedValue = evaluatedMap[activeKey]?.asPlainString().orEmpty()
                    Toast.makeText(context, "Copied $activeKey", Toast.LENGTH_SHORT).show()
                },
                onCut = {
                    if (ensureEditable()) {
                        copiedCell = activeCell
                        copiedEvaluatedValue = evaluatedMap[activeKey]?.asPlainString().orEmpty()
                        formulaState.set(""); commitFormula("")
                    }
                },
                onPaste = {
                    if (ensureEditable()) {
                        copiedCell?.let { src ->
                            mutateActiveSheet(true) { ws ->
                                val next = ws.cells.toMutableMap()
                                selectedCellKeys().forEach { k -> next[k] = src }
                                ws.copy(cells = next)
                            }
                            formulaState.set(src.rawValue)
                        }
                    }
                },
                onDelete = {
                    if (ensureEditable()) {
                        mutateActiveSheet(true) { ws ->
                            val next = ws.cells.toMutableMap()
                            selectedCellKeys().forEach { next.remove(it) }
                            ws.copy(cells = next)
                        }
                        formulaState.set("")
                    }
                },
                onEscape = { if (formulaState.isFormulaMode) cancelFormulaEdit() else rangeSelecting = false },
                onArrow = { dr, dc, extend ->
                    if (extend) {
                        rangeSelecting = true
                        rangeEndRow = (rangeEndRow + dr).coerceIn(0, effectiveRowCount - 1)
                        rangeEndCol = (rangeEndCol + dc).coerceIn(0, sheet.colCount - 1)
                    } else {
                        rangeSelecting = false
                        selectedRow = (selectedRow + dr).coerceIn(0, effectiveRowCount - 1)
                        selectedCol = (selectedCol + dc).coerceIn(0, sheet.colCount - 1)
                        rangeEndRow = selectedRow; rangeEndCol = selectedCol
                    }
                },
                onEnter = {
                    if (formulaState.isFormulaMode) commitFormula(formulaState.text)
                    selectedRow = (selectedRow + 1).coerceIn(0, effectiveRowCount - 1)
                    rangeEndRow = selectedRow; rangeEndCol = selectedCol; rangeSelecting = false
                },
                onTab = { shift ->
                    val dc = if (shift) -1 else 1
                    selectedCol = (selectedCol + dc).coerceIn(0, sheet.colCount - 1)
                    rangeEndRow = selectedRow; rangeEndCol = selectedCol; rangeSelecting = false
                }
            )
    ) {
        EditorTopActionBar(
            title = tab.fileEntry.title,
            subtitle = if (sheet.isProtected) "🔒 Protected • ${sheet.name}" else "${sheet.name} • Cell $activeKey",
            accentColor = OfficeTokens.SheetGreen,
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            onSave = onSave,
            onExport = onExportClick,
            extraActionIcon = Icons.Default.AutoAwesome,
            extraActionDesc = "AI Copilot",
            onExtraAction = { showAiCopilotDialog = true }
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
            statusBarText = if (isPageBreakView) "Page Break • $liveStatusSummary" else liveStatusSummary,
            statusTrailingActions = {
                EditorResetZoomChip(
                    zoomScale = zoomScale,
                    accentColor = OfficeTokens.SheetGreen,
                    onReset = { zoomScale = 1f }
                )
                EditorViewModeButton(
                    icon = Icons.Default.GridOn,
                    contentDescription = "Grid Normal View",
                    active = !isPageBreakView,
                    accentColor = OfficeTokens.SheetGreen,
                    testTag = "sheets_normal_view_btn",
                    onClick = { isPageBreakView = false }
                )
                EditorViewModeButton(
                    icon = Icons.Default.AutoAwesomeMosaic,
                    contentDescription = "Page Break View",
                    active = isPageBreakView,
                    accentColor = OfficeTokens.SheetGreen,
                    testTag = "sheets_page_break_view_btn",
                    onClick = { isPageBreakView = true }
                )
            },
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .twoFingerPinchZoom { factor ->
                            zoomScale = (zoomScale * factor).coerceIn(0.6f, 2.2f)
                        }
                ) {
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

                    // Interactive Excel Power Tools Slicers Strip (multi-select visual chips filtering rows live)
                    if (sheet.slicerCols.isNotEmpty()) {
                        SheetSlicerBar(
                            sheet = sheet,
                            evaluatedMap = evaluatedMap,
                            onToggleValue = { sCol, value ->
                                mutateActiveSheet(false) { ws ->
                                    val nextMap = ws.slicerSelectedValues.toMutableMap()
                                    val cur = nextMap[sCol]?.toMutableSet() ?: mutableSetOf()
                                    if (!cur.add(value)) cur.remove(value)
                                    if (cur.isEmpty()) nextMap.remove(sCol) else nextMap[sCol] = cur
                                    ws.copy(slicerSelectedValues = nextMap)
                                }
                            },
                            onClearCol = { sCol ->
                                mutateActiveSheet(false) { ws ->
                                    ws.copy(slicerSelectedValues = ws.slicerSelectedValues - sCol)
                                }
                            },
                            onRemoveSlicer = { sCol ->
                                mutateActiveSheet(true) { ws ->
                                    ws.copy(
                                        slicerCols = ws.slicerCols.filterNot { it == sCol },
                                        slicerSelectedValues = ws.slicerSelectedValues - sCol
                                    )
                                }
                            }
                        )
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
                                    .width(zoomedColWidth.dp).height(26.dp)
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
                                val isPageBreakColEdge = isPageBreakView && (c + 1) % 6 == 0
                                Box(
                                    modifier = Modifier
                                        .width(zoomedColWidth.dp).height(26.dp)
                                        .background(if (isColSelected) OfficeTokens.SheetGreen.copy(alpha = 0.22f) else Color.Transparent)
                                        .border(
                                            width = if (isPageBreakColEdge) 1.5.dp else 0.5.dp,
                                            color = if (isPageBreakColEdge) OfficeTokens.DocBlue else colors.outline.copy(alpha = 0.45f)
                                        )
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

                    val handleRightClickCell: (Int, Int) -> Unit = { nr, nc ->
                        selectedRow = nr; selectedCol = nc; rangeEndRow = nr; rangeEndCol = nc
                        showCellContextMenu = true
                    }

                    // Dynamic Touch-Drag Range Selection handler (supports both normal range selection AND live Formula Point Mode!)
                    val handleDragRangeStep: (Int, Int, Int, Int) -> Unit = { anchorR, anchorC, curR, curC ->
                        val clampedR = curR.coerceIn(0, effectiveRowCount - 1)
                        val clampedC = curC.coerceIn(0, sheet.colCount - 1)
                        if (formulaState.isFormulaMode && formulaState.canAcceptPointRef()) {
                            val prefix = if (activeSheetIdx == formulaState.originSheetIdx) "" else formatSheetPrefix(sheet.name)
                            formulaState.applyPointSelection(prefix = prefix, cellKey = SpreadsheetUtils.toCellKey(anchorR, anchorC), forceRangeExtend = false)
                            if (anchorR != clampedR || anchorC != clampedC) {
                                formulaState.applyPointSelection(prefix = prefix, cellKey = SpreadsheetUtils.toCellKey(clampedR, clampedC), forceRangeExtend = true)
                            }
                        } else {
                            selectedRow = anchorR; selectedCol = anchorC
                            rangeSelecting = anchorR != clampedR || anchorC != clampedC
                            rangeEndRow = clampedR; rangeEndCol = clampedC
                        }
                    }

                    frozenRowList.forEach { r ->
                        SpreadsheetGridRow(
                            rowIndex = r, sheet = sheet, evaluatedMap = evaluatedMap, spillOwners = spillOwners,
                            precedentCells = precedentCells, dependentCells = dependentCells,
                            findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                            selectedRow = selectedRow, selectedCol = selectedCol,
                            minSelRow = minSelRow, maxSelRow = maxSelRow, minSelCol = minSelCol, maxSelCol = maxSelCol,
                            colWidthDp = zoomedColWidth, baseRowHeightDp = zoomedRowHeight,
                            showFormulas = showFormulasMode, hScroll = hScroll, isFrozen = true,
                            onSelectCell = handleSelectCell,
                            onLongPressCell = handleLongPressCell,
                            onRightClickCell = handleRightClickCell,
                            onDragRangeStep = handleDragRangeStep,
                            onFillHandleDragEnd = ::performFillHandleDrag
                        )
                    }

                    LazyColumn(
                        state = gridListState,
                        modifier = Modifier.weight(1f).fillMaxWidth().gpu120HzScrollLayer()
                    ) {
                        items(bodyRowList, key = { it }, contentType = { "grid_row" }) { r ->
                            if (isPageBreakView && r > 0 && r % 12 == 0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(OfficeTokens.DocBlue.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(Modifier.weight(1f).height(1.dp).background(OfficeTokens.DocBlue.copy(alpha = 0.7f)))
                                    Text(
                                        text = "Page ${(r / 12) + 1}",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OfficeTokens.DocBlue
                                    )
                                    Box(Modifier.weight(1f).height(1.dp).background(OfficeTokens.DocBlue.copy(alpha = 0.7f)))
                                }
                            }
                            SpreadsheetGridRow(
                                rowIndex = r, sheet = sheet, evaluatedMap = evaluatedMap, spillOwners = spillOwners,
                                precedentCells = precedentCells, dependentCells = dependentCells,
                                findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                                selectedRow = selectedRow, selectedCol = selectedCol,
                                minSelRow = minSelRow, maxSelRow = maxSelRow, minSelCol = minSelCol, maxSelCol = maxSelCol,
                                colWidthDp = zoomedColWidth, baseRowHeightDp = zoomedRowHeight,
                                showFormulas = showFormulasMode, hScroll = hScroll, isFrozen = false,
                                onSelectCell = handleSelectCell,
                                onLongPressCell = handleLongPressCell,
                                onRightClickCell = handleRightClickCell,
                                onDragRangeStep = handleDragRangeStep,
                                onFillHandleDragEnd = ::performFillHandleDrag
                            )
                        }
                        // Bottom breathing space so the last rows never sit behind the bottom status bar
                        item(key = "grid_spacer", contentType = "spacer") { Spacer(Modifier.height(68.dp)) }
                    }
                }

                // Right-click / DeX Mouse Context Menu
                ContextualBubbleMenu(
                    expanded = showCellContextMenu,
                    onDismissRequest = { showCellContextMenu = false },
                    title = "Cell $activeKey",
                    accentColor = OfficeTokens.SheetGreen,
                    layoutMode = BubbleLayoutMode.COMPACT_LIST,
                    options = listOf(
                        BubbleOption("Cut", icon = Icons.Default.ContentCut) {
                            if (ensureEditable()) { copiedCell = activeCell; copiedEvaluatedValue = evaluatedMap[activeKey]?.asPlainString().orEmpty(); formulaState.set(""); commitFormula("") }
                        },
                        BubbleOption("Copy", icon = Icons.Default.ContentCopy) {
                            copiedCell = activeCell; copiedEvaluatedValue = evaluatedMap[activeKey]?.asPlainString().orEmpty()
                        },
                        BubbleOption("Paste", icon = Icons.Default.ContentPaste) {
                            if (ensureEditable()) copiedCell?.let { src ->
                                mutateActiveSheet(true) { ws -> ws.copy(cells = ws.cells + (activeKey to src)) }
                            }
                        },
                        BubbleOption("Paste Values Only", icon = Icons.Default.ContentPasteGo) {
                            if (ensureEditable() && copiedCell != null) {
                                mutateActiveSheet(true) { ws ->
                                    val cur = ws.cells[activeKey] ?: SheetCell()
                                    ws.copy(cells = ws.cells + (activeKey to cur.copy(rawValue = copiedEvaluatedValue)))
                                }
                            }
                        },
                        BubbleOption("Insert Row", icon = Icons.Default.TableRows) { insertRowAtSelected() },
                        BubbleOption("Delete Row", icon = Icons.Default.DeleteSweep, accent = OfficeTokens.DangerRed) { deleteRowAtSelected() },
                        BubbleOption("Insert Column", icon = Icons.Default.ViewColumn) { insertColAtSelected() },
                        BubbleOption("Cell Note", icon = Icons.Default.StickyNote2) { showNoteDialog = true },
                        BubbleOption("Clear Cell", icon = Icons.Default.Backspace, accent = OfficeTokens.DangerRed) {
                            if (ensureEditable()) { mutateActiveSheet(true) { ws -> ws.copy(cells = ws.cells - activeKey) }; formulaState.set("") }
                        }
                    )
                )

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
                            onLocalShare = onOpenLocalShare?.let { cb -> { rollupMenuOpen = false; cb() } },
                            onPrintClick = onPrintClick?.let { cb -> { rollupMenuOpen = false; cb() } },
                            onCloseTab = { rollupMenuOpen = false; onCloseOpenTab(tab.tabId) }
                        )
                    }
                    1 -> {
                        // HOME: Desktop MS Excel Icon-Based Popovers (NO ugly giant text lists!)
                        SubmenuSectionLabel("Font, Alignment & Borders")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction(
                                    label = "${style.fontSizeSp.toInt()}pt",
                                    glyph = "Aa",
                                    bubbleTitle = "Font Size",
                                    bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                    bubbleOptions = listOf(10f, 11f, 12f, 14f, 16f, 20f).map { sz ->
                                        BubbleOption("${sz.toInt()}pt", glyph = "${sz.toInt()}", selected = style.fontSizeSp.toInt() == sz.toInt()) {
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
                                    bubbleTitle = "Borders",
                                    bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                    bubbleOptions = CellBorderStyle.entries.map { b ->
                                        val bIcon = when (b) {
                                            CellBorderStyle.DEFAULT -> Icons.Default.GridOn
                                            CellBorderStyle.ALL -> Icons.Default.BorderAll
                                            CellBorderStyle.THICK_BOX -> Icons.Default.BorderOuter
                                            CellBorderStyle.BOTTOM_DOUBLE -> Icons.Default.BorderBottom
                                            CellBorderStyle.NONE -> Icons.Default.BorderClear
                                        }
                                        BubbleOption(b.label, icon = bIcon, selected = style.borderStyle == b) {
                                            mutateSelectedRangeStyle { it.copy(borderStyle = b) }
                                        }
                                    }
                                ),
                                RibbonAction("Left", Icons.AutoMirrored.Filled.FormatAlignLeft, active = style.align == HorizontalAlign.LEFT) { mutateSelectedRangeStyle { it.copy(align = HorizontalAlign.LEFT) } },
                                RibbonAction("Center", Icons.Default.FormatAlignCenter, active = style.align == HorizontalAlign.CENTER) { mutateSelectedRangeStyle { it.copy(align = HorizontalAlign.CENTER) } },
                                RibbonAction("Right", Icons.AutoMirrored.Filled.FormatAlignRight, active = style.align == HorizontalAlign.RIGHT) { mutateSelectedRangeStyle { it.copy(align = HorizontalAlign.RIGHT) } },
                                RibbonAction(
                                    label = "V:${style.vAlign.label}",
                                    icon = when (style.vAlign) {
                                        VerticalAlign.TOP -> Icons.Default.VerticalAlignTop
                                        VerticalAlign.MIDDLE -> Icons.Default.VerticalAlignCenter
                                        VerticalAlign.BOTTOM -> Icons.Default.VerticalAlignBottom
                                    },
                                    bubbleTitle = "Vertical Align",
                                    bubbleLayout = BubbleLayoutMode.ICON_STRIP,
                                    bubbleOptions = VerticalAlign.entries.map { va ->
                                        val vIcon = when (va) {
                                            VerticalAlign.TOP -> Icons.Default.VerticalAlignTop
                                            VerticalAlign.MIDDLE -> Icons.Default.VerticalAlignCenter
                                            VerticalAlign.BOTTOM -> Icons.Default.VerticalAlignBottom
                                        }
                                        BubbleOption(va.label, icon = vIcon, selected = style.vAlign == va) {
                                            mutateSelectedRangeStyle { it.copy(vAlign = va) }
                                        }
                                    }
                                ),
                                RibbonAction(
                                    label = "Rot ${style.textRotationDeg.toInt()}°",
                                    icon = Icons.Default.TextRotationAngleup,
                                    active = style.textRotationDeg != 0f,
                                    bubbleTitle = "Orientation",
                                    bubbleLayout = BubbleLayoutMode.ICON_STRIP,
                                    bubbleOptions = listOf(
                                        Triple(0f, "0°", Icons.Default.TextRotationNone),
                                        Triple(-45f, "-45°", Icons.Default.TextRotationAngleup),
                                        Triple(-90f, "-90°", Icons.Default.TextRotationDown)
                                    ).map { (deg, lbl, ic) ->
                                        BubbleOption(lbl, icon = ic, selected = style.textRotationDeg.toInt() == deg.toInt()) {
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
                                    bubbleLayout = BubbleLayoutMode.COMPACT_LIST,
                                    bubbleOptions = NumberFormatType.entries.map { fmt ->
                                        val g = when (fmt) {
                                            NumberFormatType.GENERAL -> "Ab"
                                            NumberFormatType.NUMBER -> "123"
                                            NumberFormatType.CURRENCY_INR -> "₹"
                                            NumberFormatType.CURRENCY_USD -> "$"
                                            NumberFormatType.PERCENT -> "%"
                                            NumberFormatType.DATE -> "📅"
                                            NumberFormatType.SCIENTIFIC -> "E"
                                        }
                                        BubbleOption(fmt.label, glyph = g, selected = style.numberFormat == fmt) {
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
                                    bubbleTitle = "Quick Styles",
                                    bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                    bubbleOptions = listOf(
                                        Triple("Header", "HEADER", Color(0xFF1E3A8A)),
                                        Triple("Total", "TOTAL", Color(0xFF064E3B)),
                                        Triple("Good", "GOOD", Color(0xFF16A34A)),
                                        Triple("Bad", "BAD", Color(0xFFDC2626)),
                                        Triple("Input", "INPUT", Color(0xFFD97706)),
                                        Triple("Clear", "RESET", Color.Transparent)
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
                                    bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                    bubbleOptions = listOf(74f to "74dp", 94f to "94dp", 122f to "122dp", 156f to "156dp").map { (w, lbl) ->
                                        BubbleOption(lbl, glyph = "${w.toInt()}", selected = colWidthScale.toInt() == w.toInt()) { colWidthScale = w }
                                    }
                                ),
                                RibbonAction(
                                    label = "H:${rowHeightScale.toInt()}",
                                    icon = Icons.Default.Height,
                                    bubbleTitle = "Row Height",
                                    bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                    bubbleOptions = listOf(28f to "28dp", 34f to "34dp", 46f to "46dp", 58f to "58dp").map { (h, lbl) ->
                                        BubbleOption(lbl, glyph = "${h.toInt()}", selected = rowHeightScale.toInt() == h.toInt()) { rowHeightScale = h }
                                    }
                                ),
                                RibbonAction(
                                    label = "Theme",
                                    icon = Icons.Default.Palette,
                                    bubbleTitle = "Range Theme",
                                    bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                    bubbleOptions = listOf(
                                        Triple("Header", "HEADER", Color(0xFF1E3A8A)),
                                        Triple("Total", "TOTAL", Color(0xFF064E3B)),
                                        Triple("Good", "GOOD", Color(0xFF16A34A)),
                                        Triple("Clear", "RESET", Color.Transparent)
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
                                RibbonAction("AI Help", Icons.Default.AutoAwesome, accent = OfficeTokens.AccentViolet) { rollupMenuOpen = false; showAiCopilotDialog = true },
                                RibbonAction("GoalSeek", Icons.Default.TrackChanges) { rollupMenuOpen = false; showGoalSeekDialog = true }
                            )
                        )
                    }
                    6 -> {
                        // DATA: Sort Bubble, AutoFilter, Slicer, Duplicates, Text-to-Columns, Validation, Cond Format, Pivot, Goal Seek
                        SubmenuSectionLabel("Sort, Filter, Slicers & Data Tools")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SheetGreen,
                            items = listOf(
                                RibbonAction(
                                    label = "Sort",
                                    icon = Icons.Default.SortByAlpha,
                                    bubbleTitle = "Sort Column",
                                    bubbleLayout = BubbleLayoutMode.ICON_STRIP,
                                    bubbleOptions = listOf(
                                        BubbleOption("A → Z", icon = Icons.Default.ArrowUpward) { sortByActiveColumn(true); rollupMenuOpen = false },
                                        BubbleOption("Z → A", icon = Icons.Default.ArrowDownward) { sortByActiveColumn(false); rollupMenuOpen = false }
                                    )
                                ),
                                RibbonAction("Filter", Icons.Default.FilterAlt, active = sheet.filterCol != null) { rollupMenuOpen = false; showFilterDialog = true },
                                RibbonAction(
                                    label = "Slicer",
                                    icon = Icons.Default.ViewCarousel,
                                    active = selectedCol in sheet.slicerCols
                                ) {
                                    mutateActiveSheet(true) { ws ->
                                        val nextCols = if (selectedCol in ws.slicerCols) ws.slicerCols - selectedCol else ws.slicerCols + selectedCol
                                        ws.copy(slicerCols = nextCols)
                                    }
                                    rollupMenuOpen = false
                                },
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
                                    bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                    bubbleOptions = listOf(74f to "74dp", 94f to "94dp", 122f to "122dp", 156f to "156dp").map { (w, lbl) ->
                                        BubbleOption(lbl, glyph = "${w.toInt()}", selected = colWidthScale.toInt() == w.toInt()) { colWidthScale = w }
                                    }
                                ),
                                RibbonAction(
                                    label = "H:${rowHeightScale.toInt()}",
                                    icon = Icons.Default.Height,
                                    bubbleTitle = "Row Height",
                                    bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                    bubbleOptions = listOf(28f to "28dp", 34f to "34dp", 46f to "46dp", 58f to "58dp").map { (h, lbl) ->
                                        BubbleOption(lbl, glyph = "${h.toInt()}", selected = rowHeightScale.toInt() == h.toInt()) { rowHeightScale = h }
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

    if (showAiCopilotDialog) {
        SheetAiCopilotDialog(
            sheet = sheet,
            evaluated = evaluatedMap,
            activeRange = rangeLabel,
            onInsertFormula = { f ->
                formulaState.ensureFormulaMode(activeSheetIdx, activeKey, activeCell.rawValue)
                formulaState.set(f)
                commitFormula(f)
            },
            onOpenSettings = { showAiSettingsDialog = true },
            onDismiss = { showAiCopilotDialog = false }
        )
    }

    if (showAiSettingsDialog) {
        AiEngineSettingsDialog(onDismiss = { showAiSettingsDialog = false })
    }
}

// Interactive Excel Power Tools Slicer bar rendering toggleable value chips per pinned slicer column
@Composable
private fun SheetSlicerBar(
    sheet: Worksheet,
    evaluatedMap: Map<String, EvalValue>,
    onToggleValue: (col: Int, value: String) -> Unit,
    onClearCol: (col: Int) -> Unit,
    onRemoveSlicer: (col: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant.copy(alpha = 0.65f))
            .border(0.5.dp, OfficeTokens.SheetGreen.copy(alpha = 0.4f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        sheet.slicerCols.forEach { sCol ->
            val colTitle = evaluatedMap[SpreadsheetUtils.toCellKey(0, sCol)]?.asPlainString()
                ?.takeIf { it.isNotBlank() } ?: "Col ${SpreadsheetUtils.colIndexToName(sCol)}"
            val uniqueVals = remember(sheet.cells, evaluatedMap, sCol, sheet.rowCount) {
                (1 until sheet.rowCount)
                    .mapNotNull { r -> evaluatedMap[SpreadsheetUtils.toCellKey(r, sCol)]?.asPlainString()?.trim() }
                    .filter { it.isNotEmpty() && !it.equals("TOTAL", ignoreCase = true) }
                    .distinct()
                    .take(18)
            }
            val activeSet = sheet.slicerSelectedValues[sCol].orEmpty()
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    "$colTitle:",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = OfficeTokens.SheetGreen
                )
                uniqueVals.forEach { v ->
                    val sel = v in activeSet
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) OfficeTokens.SheetGreen else colors.surface)
                            .border(0.8.dp, if (sel) OfficeTokens.SheetGreen else colors.outline.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .clickable { onToggleValue(sCol, v) }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            v,
                            fontSize = 10.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) Color(0xFF052E16) else colors.onSurface,
                            maxLines = 1
                        )
                    }
                }
                if (activeSet.isNotEmpty()) {
                    Text(
                        "Clear",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfficeTokens.FolderAmber,
                        modifier = Modifier.clickable { onClearCol(sCol) }.padding(horizontal = 4.dp)
                    )
                }
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Remove slicer",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.minimumInteractiveComponentSize().size(16.dp).clickable { onRemoveSlicer(sCol) }
                )
            }
        }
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

// Extracts (style, numericValues) from a sparkline spec like "B2:E2", "LINE:B2:E2", "BAR:B2:E2", or "WINLOSS:B2:E2"
private fun extractSparklineSpec(rawSpec: String, evaluated: Map<String, EvalValue>): Pair<String, List<Double>> {
    val style = when {
        rawSpec.startsWith("BAR:", ignoreCase = true) -> "BAR"
        rawSpec.startsWith("WINLOSS:", ignoreCase = true) -> "WINLOSS"
        else -> "LINE"
    }
    val rangeExpr = rawSpec.substringAfter(":", rawSpec)
    val parts = rangeExpr.split(":")
    if (parts.size != 2) return style to emptyList()
    val p1 = SpreadsheetUtils.parseCellKey(parts[0].trim()) ?: return style to emptyList()
    val p2 = SpreadsheetUtils.parseCellKey(parts[1].trim()) ?: return style to emptyList()
    val values = buildList {
        for (r in minOf(p1.first, p2.first)..maxOf(p1.first, p2.first)) {
            for (c in minOf(p1.second, p2.second)..maxOf(p1.second, p2.second)) {
                evaluated[SpreadsheetUtils.toCellKey(r, c)]?.toDoubleOrNull()?.let { add(it) }
            }
        }
    }
    return style to values
}

// Renders a single synchronized spreadsheet row supporting Frozen Col A, Hidden Cols, Merged Spans,
// Dynamic Spilled Arrays, Drag Range Selection, Fill Handle, Right-Click, Data Bars, Heatmaps & Sparklines
@Composable
private fun SpreadsheetGridRow(
    rowIndex: Int,
    sheet: Worksheet,
    evaluatedMap: Map<String, EvalValue>,
    spillOwners: Map<String, String>,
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
    onLongPressCell: (row: Int, col: Int) -> Unit,
    onRightClickCell: (row: Int, col: Int) -> Unit,
    onDragRangeStep: (anchorR: Int, anchorC: Int, curR: Int, curC: Int) -> Unit,
    onFillHandleDragEnd: (deltaRows: Int, deltaCols: Int) -> Unit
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
                sheet = sheet, evaluatedMap = evaluatedMap, spillOwners = spillOwners,
                precedentCells = precedentCells, dependentCells = dependentCells,
                findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                selectedRow = selectedRow, selectedCol = selectedCol,
                inRange = rowIndex in minSelRow..maxSelRow && 0 in minSelCol..maxSelCol,
                isFillCorner = rowIndex == maxSelRow && 0 == maxSelCol,
                showFormulas = showFormulas,
                onSelectCell = onSelectCell, onLongPressCell = onLongPressCell,
                onRightClickCell = onRightClickCell, onDragRangeStep = onDragRangeStep,
                onFillHandleDragEnd = onFillHandleDragEnd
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
                    sheet = sheet, evaluatedMap = evaluatedMap, spillOwners = spillOwners,
                    precedentCells = precedentCells, dependentCells = dependentCells,
                    findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                    selectedRow = selectedRow, selectedCol = selectedCol,
                    inRange = rowIndex in minSelRow..maxSelRow && c in minSelCol..maxSelCol,
                    isFillCorner = rowIndex == maxSelRow && c == maxSelCol,
                    showFormulas = showFormulas,
                    onSelectCell = onSelectCell, onLongPressCell = onLongPressCell,
                    onRightClickCell = onRightClickCell, onDragRangeStep = onDragRangeStep,
                    onFillHandleDragEnd = onFillHandleDragEnd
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
    spillOwners: Map<String, String>,
    precedentCells: Set<String>,
    dependentCells: Set<String>,
    findMatchedCells: Set<String>,
    activeFindCellKey: String?,
    selectedRow: Int,
    selectedCol: Int,
    inRange: Boolean,
    isFillCorner: Boolean,
    showFormulas: Boolean,
    onSelectCell: (row: Int, col: Int) -> Unit,
    onLongPressCell: (row: Int, col: Int) -> Unit,
    onRightClickCell: (row: Int, col: Int) -> Unit,
    onDragRangeStep: (anchorR: Int, anchorC: Int, curR: Int, curC: Int) -> Unit,
    onFillHandleDragEnd: (deltaRows: Int, deltaCols: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val key = SpreadsheetUtils.toCellKey(rowIndex, colIndex)
    val cell = sheet.cells[key]
    val evalVal = evaluatedMap[key] ?: EvalValue.Empty
    val isSpilledChild = key in spillOwners
    val style = cell?.style ?: CellStyle()
    val isSelected = rowIndex == selectedRow && colIndex == selectedCol
    val isPrecedent = key in precedentCells
    val isDependent = key in dependentCells
    val isActiveFindMatch = key == activeFindCellKey
    val isFindMatch = key in findMatchedCells
    val sparkSpec = sheet.sparklines[key]

    val condVisual = remember(sheet.conditionalRules, rowIndex, colIndex, evalVal, evaluatedMap) {
        if (evalVal !is EvalValue.Empty) FormulaEngine.evaluateConditionalVisual(sheet, rowIndex, colIndex, evalVal, evaluatedMap) else null
    }
    val baseBg = OfficeTokens.parseHexColor(condVisual?.fillHex ?: style.bgColorHex, Color.Transparent)
    val cellBg = when {
        isActiveFindMatch -> OfficeTokens.SlideOrange.copy(alpha = 0.36f)
        isFindMatch -> OfficeTokens.FolderAmber.copy(alpha = 0.28f)
        baseBg != Color.Transparent -> baseBg
        inRange && !isSelected -> OfficeTokens.SheetGreen.copy(alpha = 0.14f)
        isPrecedent -> OfficeTokens.AccentCyan.copy(alpha = 0.14f)
        isDependent -> OfficeTokens.SlideOrange.copy(alpha = 0.14f)
        isSpilledChild -> OfficeTokens.AccentCyan.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val defaultInk = if (evalVal is EvalValue.Err) OfficeTokens.DangerRed else colors.onSurface
    val ink = OfficeTokens.parseHexColor(condVisual?.textHex ?: style.textColorHex, defaultInk)

    val display = if (showFormulas && cell?.rawValue?.startsWith("=") == true) cell.rawValue else SpreadsheetUtils.formatValue(evalVal, style)
    val decorations = buildList {
        if (style.underline) add(TextDecoration.Underline)
        if (style.strikethrough) add(TextDecoration.LineThrough)
    }

    val borderWidth = when {
        isActiveFindMatch -> 2.dp
        isSelected -> 2.dp
        isFindMatch || isPrecedent || isDependent -> 1.5.dp
        isSpilledChild -> 0.8.dp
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
        isSpilledChild -> OfficeTokens.AccentCyan.copy(alpha = 0.55f)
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

    val cellWPx = with(density) { colWidthDp.dp.toPx().coerceAtLeast(1f) }
    val cellHPx = with(density) { rowHeightDp.toPx().coerceAtLeast(1f) }

    Box(
        modifier = Modifier
            .width((colWidthDp * colSpan).dp)
            .height(rowHeightDp)
            .background(cellBg)
            .let { if (borderWidth > 0.dp) it.border(borderWidth, borderColor) else it }
            .drawBehind {
                // In-cell Excel Data Bar (conditional formatting visual bar)
                val barRatio = condVisual?.dataBarRatio
                if (barRatio != null && barRatio > 0f) {
                    val barColor = OfficeTokens.parseHexColor(condVisual.dataBarHex.orEmpty(), OfficeTokens.SheetGreen).copy(alpha = 0.42f)
                    drawRect(
                        color = barColor,
                        topLeft = Offset(1f, 2f),
                        size = androidx.compose.ui.geometry.Size((size.width - 2f) * barRatio, (size.height - 4f).coerceAtLeast(2f))
                    )
                }
                // Accounting double bottom border for Total cells
                if (style.borderStyle == CellBorderStyle.BOTTOM_DOUBLE) {
                    val y1 = size.height - 2f
                    val y2 = size.height - 6f
                    drawLine(OfficeTokens.SheetGreen, Offset(0f, y1), Offset(size.width, y1), strokeWidth = 1.6f)
                    drawLine(OfficeTokens.SheetGreen, Offset(0f, y2), Offset(size.width, y2), strokeWidth = 1.6f)
                }
            }
            .onRightClick { onRightClickCell(rowIndex, colIndex) }
            .combinedClickable(
                onClick = { onSelectCell(rowIndex, colIndex) },
                onLongClick = { onLongPressCell(rowIndex, colIndex) }
            )
            .padding(horizontal = 5.dp, vertical = 2.dp),
        contentAlignment = boxAlignment
    ) {
        if (!sparkSpec.isNullOrBlank()) {
            // Upgraded Excel Sparklines supporting LINE, BAR (Column), and WINLOSS mini-charts
            val (spStyle, pts) = remember(sparkSpec, evaluatedMap) { extractSparklineSpec(sparkSpec, evaluatedMap) }
            if (pts.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 3.dp)) {
                    when (spStyle) {
                        "BAR" -> {
                            val maxAbs = pts.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1.0) ?: 1.0
                            val slotW = size.width / pts.size
                            val barW = (slotW * 0.72f).coerceAtLeast(2f)
                            pts.forEachIndexed { idx, v ->
                                val h = (kotlin.math.abs(v) / maxAbs * size.height).toFloat().coerceAtLeast(2f)
                                drawRect(
                                    color = if (v >= 0) OfficeTokens.SheetGreen else OfficeTokens.DangerRed,
                                    topLeft = Offset(idx * slotW + (slotW - barW) / 2f, size.height - h),
                                    size = androidx.compose.ui.geometry.Size(barW, h)
                                )
                            }
                        }
                        "WINLOSS" -> {
                            val midY = size.height / 2f
                            val slotW = size.width / pts.size
                            val barW = (slotW * 0.72f).coerceAtLeast(2f)
                            drawLine(colors.outline.copy(alpha = 0.5f), Offset(0f, midY), Offset(size.width, midY), 1f)
                            pts.forEachIndexed { idx, v ->
                                if (v >= 0) {
                                    drawRect(OfficeTokens.SheetGreen, Offset(idx * slotW + (slotW - barW) / 2f, 2f), androidx.compose.ui.geometry.Size(barW, midY - 3f))
                                } else {
                                    drawRect(OfficeTokens.DangerRed, Offset(idx * slotW + (slotW - barW) / 2f, midY + 1f), androidx.compose.ui.geometry.Size(barW, midY - 3f))
                                }
                            }
                        }
                        else -> {
                            if (pts.size >= 2) {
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
                        }
                    }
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

        // Real Draggable Excel Corner Fill Handle (auto-fills shifted formulas OR series across dragged cells!)
        if (isFillCorner) {
            var dragAccX by remember(rowIndex, colIndex) { mutableFloatStateOf(0f) }
            var dragAccY by remember(rowIndex, colIndex) { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(OfficeTokens.SheetGreen)
                    .border(1.dp, Color.White, CircleShape)
                    .pointerInput(rowIndex, colIndex, cellWPx, cellHPx) {
                        detectDragGestures(
                            onDragStart = { dragAccX = 0f; dragAccY = 0f },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccX += dragAmount.x
                                dragAccY += dragAmount.y
                                val dr = (dragAccY / cellHPx).roundToInt()
                                val dc = (dragAccX / cellWPx).roundToInt()
                                onDragRangeStep(rowIndex, colIndex, rowIndex + dr, colIndex + dc)
                            },
                            onDragEnd = {
                                val dr = (dragAccY / cellHPx).roundToInt()
                                val dc = (dragAccX / cellWPx).roundToInt()
                                if (dr != 0 || dc != 0) onFillHandleDragEnd(dr, dc)
                                dragAccX = 0f; dragAccY = 0f
                            }
                        )
                    }
            )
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
