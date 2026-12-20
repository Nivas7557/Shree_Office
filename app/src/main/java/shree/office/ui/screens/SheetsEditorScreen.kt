package shree.office.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import shree.office.engine.CompiledPattern
import shree.office.engine.DesktopGridlinesMode
import shree.office.engine.EvalValue
import shree.office.engine.FormulaCatalog
import shree.office.engine.FormulaEngine
import shree.office.engine.PrintEngine
import shree.office.engine.SearchEngine
import shree.office.engine.SearchOptions
import shree.office.engine.SheetPageBreakPlan
import shree.office.engine.SpreadsheetUtils
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.rememberAdaptiveAccent

private val SHEET_STATUS_FORMAT by lazy { DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US)) }

// Desktop MS Excel spreadsheet editor with Dynamic 4-to-8 Col Glossy Roll-Up Ribbons, 100+ Formula Engine,
// Multi-Cell Range Selection, Paste Special, Fill Series, Quick Cell Styles, Borders, Vertical Align & Rotation,
// Sparklines, Name Manager, Trace Precedents & Dependents, Goal Seek, Pivot, Validation, Protect Sheet & Hide Row/Col
@OptIn(ExperimentalFoundationApi::class)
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
    onPrintClick: (() -> Unit)? = null,
    excelRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(),
    onOpenRibbonSettings: (() -> Unit)? = null,
    ribbonDockPosition: RibbonDockPosition = RibbonDockPosition.TOP,
    onToggleRibbonDockPosition: () -> Unit = {}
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
    var rangeLockArmed by remember { mutableStateOf(false) }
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
    var ribbonExpanded by remember { mutableStateOf(true) }
    var showBackstage by remember { mutableStateOf(false) }
    var showFormulasMode by remember { mutableStateOf(false) }
    var tracePrecedents by remember { mutableStateOf(false) }
    var traceDependents by remember { mutableStateOf(false) }
    var colWidthScale by remember { mutableFloatStateOf(94f) }
    var rowHeightScale by remember { mutableFloatStateOf(34f) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var isPageBreakView by remember { mutableStateOf(false) }
    var showFormulaBar by remember { mutableStateOf(true) }
    var showHeadings by remember { mutableStateOf(true) }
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
    var showCustomMarginsDialog by remember { mutableStateOf(false) }
    var showHeaderFooterDialog by remember { mutableStateOf(false) }
    var showErrorCheckerDialog by remember { mutableStateOf(false) }
    var showQuickFormatStrip by remember { mutableStateOf(false) }
    var showFlashFillDialog by remember { mutableStateOf(false) }
    var showTextToColsDialog by remember { mutableStateOf(false) }
    var showAdvFilterDialog by remember { mutableStateOf(false) }
    var showColumnStatsDialog by remember { mutableStateOf(false) }
    var colMenuIndex by remember { mutableStateOf<Int?>(null) }
    var rowMenuIndex by remember { mutableStateOf<Int?>(null) }
    var activeResizeInfo by remember { mutableStateOf<String?>(null) }
    var activeColExtendAnchor by remember { mutableStateOf<Int?>(null) }
    var activeRowExtendAnchor by remember { mutableStateOf<Int?>(null) }
    var manualCalcRev by remember { mutableIntStateOf(0) }
    var desktopViewMode by remember(tab.tabId) { mutableStateOf(true) }
    var desktopDarkPaper by remember(tab.tabId) { mutableStateOf(false) }
    var showLayoutMenu by remember { mutableStateOf(false) }
    var showExactDesktopMonitor by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    // Single source of truth for per-column widths and per-row heights (scaled by zoom)
    val colWidthForDp: (Int) -> Float = { c -> ((sheet.colWidthsDp[c] ?: colWidthScale) * zoomScale).coerceIn(48f, 320f) }
    val rowHeightForDp: (Int) -> Float = { r -> ((sheet.rowHeightsDp[r] ?: rowHeightScale) * zoomScale).coerceIn(22f, 160f) }

    // Other open Excel workbooks available for live cross-file references (`'[OtherBook]Sheet1'!A1:B5`)
    val otherOpenExcelTabs = remember(openTabs, tab.tabId) {
        openTabs.filter { it.type == OfficeFileType.SHEET && it.tabId != tab.tabId && it.sheetWorkbook != null }
    }
    val externalWorkbooksMap = remember(otherOpenExcelTabs) {
        otherOpenExcelTabs.associate { it.fileEntry.title to it.sheetWorkbook!! }
    }

    // Full 2-pass worksheet evaluation respecting Automatic vs Manual calculation mode
    val evalResult = remember(
        if (workbook.manualCalc) manualCalcRev else workbook.sheets,
        if (workbook.manualCalc) manualCalcRev else workbook.namedRanges,
        activeSheetIdx,
        externalWorkbooksMap
    ) {
        FormulaEngine.evaluateWorksheetFull(workbook, activeSheetIdx, externalWorkbooksMap)
    }
    val evaluatedMap = evalResult.values
    val spillOwners = evalResult.spillOwners
    val spillOwnerKey = remember(activeKey, spillOwners) { spillOwners[activeKey] }
    val spillDisplayRaw = remember(activeCell.rawValue, spillOwnerKey, sheet.cells) {
        if (activeCell.rawValue.isNotEmpty() || spillOwnerKey == null) activeCell.rawValue
        else sheet.cells[spillOwnerKey]?.rawValue.orEmpty()
    }
    LaunchedEffect(activeSheetIdx, activeKey, spillDisplayRaw, formulaState.isFormulaMode, formulaState.isDirtyByUser) {
        // Never resurrect a formula the user just cleared or edited with Backspace
        if (!formulaState.isFormulaMode && !formulaState.isDirtyByUser) {
            formulaState.set(spillDisplayRaw)
        }
    }
    val spillRects = evalResult.spillRects
    val spillMaxRow = remember(spillRects) { spillRects.values.maxOfOrNull { it.endRow + 2 } ?: 0 }
    val effectiveRowCount = maxOf(sheet.rowCount, spillMaxRow).coerceAtMost(200)

    // Zoom-invariant dynamic Page Break Plan computed from real paper size, orientation, margins, scaling & print area
    val pageBreakPlan = remember(sheet, sheet.pageSetup, colWidthScale, rowHeightScale, effectiveRowCount, isPageBreakView) {
        if (!isPageBreakView) null
        else PrintEngine.computeSheetPageBreakPlan(
            sheet = sheet,
            baseColWidthDp = colWidthScale,
            baseRowHeightDp = rowHeightScale,
            effectiveRowCount = effectiveRowCount
        )
    }
    val sheetBgTint = remember(sheet.pageSetup.bgTintHex) {
        OfficeTokens.parseHexColor(sheet.pageSetup.bgTintHex, Color.Transparent)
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

    // Shared AutoFit helpers reused by both long-press menus and border double-tap gestures
    val autoFitColumnWidth: (Int) -> Unit = { cIdx ->
        val maxChars = (0 until effectiveRowCount).maxOfOrNull { r ->
            evaluatedMap[SpreadsheetUtils.toCellKey(r, cIdx)]?.asPlainString()?.lines()?.maxOfOrNull { it.length } ?: 0
        } ?: 6
        val fitDp = (maxChars * 7.6f + 22f).coerceIn(58f, 280f)
        mutateActiveSheet(true) { ws -> ws.copy(colWidthsDp = ws.colWidthsDp + (cIdx to fitDp)) }
        Toast.makeText(context, "AutoFit Col ${SpreadsheetUtils.colIndexToName(cIdx)} (${fitDp.toInt()}dp)", Toast.LENGTH_SHORT).show()
    }
    val autoFitRowHeight: (Int) -> Unit = { rIdx ->
        val maxLines = (0 until sheet.colCount).maxOfOrNull { c ->
            val k = SpreadsheetUtils.toCellKey(rIdx, c)
            val lines = evaluatedMap[k]?.asPlainString()?.lines()?.size ?: 1
            if (sheet.cells[k]?.style?.wrapText == true) maxOf(lines, 2) else lines
        } ?: 1
        val fitH = (maxLines * 22f + 12f).coerceIn(28f, 140f)
        mutateActiveSheet(true) { ws -> ws.copy(rowHeightsDp = ws.rowHeightsDp + (rIdx to fitH)) }
        Toast.makeText(context, "AutoFit Row ${rIdx + 1} (${fitH.toInt()}dp)", Toast.LENGTH_SHORT).show()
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
        val targetSheet = workbook.sheets.getOrElse(targetSheetIdx) { sheet }
        val rawTargetKey = if (formulaState.isFormulaMode) formulaState.originCellKey else activeKey
        // If user clears a formula shown on a spilled child cell, delete its spill owner formula too so it never persists!
        val resolvedSpillOwner = if (value.isEmpty() && targetSheet.cells[rawTargetKey]?.rawValue.isNullOrEmpty()) {
            spillOwners[rawTargetKey]
        } else null
        val targetKey = resolvedSpillOwner ?: rawTargetKey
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
        formulaState.set(value)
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
        if (resolvedSpillOwner != null) {
            Toast.makeText(context, "Cleared formula at $resolvedSpillOwner", Toast.LENGTH_SHORT).show()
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

    // Concise status summary: single cell stays clean; multi-cell range shows rounded Sum/Avg/Cnt
    val liveStatusSummary = remember(evaluatedMap, minSelRow, maxSelRow, minSelCol, maxSelCol, isMultiRange, activeKey, spillOwnerKey, sheet.isProtected, pageBreakPlan) {
        val lockTag = if (sheet.isProtected) "🔒 " else ""
        if (isMultiRange) {
            val nums = mutableListOf<Double>()
            for (r in minSelRow..maxSelRow) {
                for (c in minSelCol..maxSelCol) {
                    (evaluatedMap[SpreadsheetUtils.toCellKey(r, c)] as? EvalValue.Num)?.let { nums.add(it.value) }
                }
            }
            if (nums.isNotEmpty()) {
                val sum = nums.sum()
                val avg = sum / nums.size
                "${lockTag}$rangeLabel • Sum ${SHEET_STATUS_FORMAT.format(sum)} • Avg ${SHEET_STATUS_FORMAT.format(avg)} • Cnt ${nums.size}"
            } else "${lockTag}$rangeLabel • ${(maxSelRow - minSelRow + 1) * (maxSelCol - minSelCol + 1)} cells"
        } else if (pageBreakPlan != null) {
            "${lockTag}${pageBreakPlan.pageLabel}"
        } else if (spillOwnerKey != null) {
            "${lockTag}$activeKey (from $spillOwnerKey)"
        } else {
            "${lockTag}$activeKey"
        }
    }

    // Computes visible rows applying AutoFilter, multi-condition Advanced Filter, interactive Slicers, grouped collapse, and hiddenRows
    val visibleRows = remember(effectiveRowCount, sheet.filterCol, sheet.filterQuery, sheet.advancedFilters, sheet.slicerSelectedValues, sheet.hiddenRows, sheet.groupedRows, sheet.collapsedGroups, evaluatedMap) {
        val fCol = sheet.filterCol
        val fQuery = sheet.filterQuery.trim()
        val advRules = sheet.advancedFilters
        val dupCache = SheetsDataToolsEngine.buildDuplicateValueCache(advRules, effectiveRowCount, evaluatedMap)
        val activeSlicers = sheet.slicerSelectedValues.filterValues { it.isNotEmpty() }
        buildList {
            for (r in 0 until effectiveRowCount) {
                if (r in sheet.hiddenRows) continue
                if (sheet.collapsedGroups && r in sheet.groupedRows) continue
                if (r == 0) { add(r); continue }
                if (fCol != null && fQuery.isNotEmpty()) {
                    val v = evaluatedMap[SpreadsheetUtils.toCellKey(r, fCol)]?.asPlainString() ?: ""
                    if (!v.contains(fQuery, ignoreCase = true)) continue
                }
                if (advRules.isNotEmpty() && !SheetsDataToolsEngine.matchesAdvancedFilters(r, advRules, evaluatedMap, dupCache)) {
                    continue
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

    // Dynamic MS Excel Ribbon Tabs computed live from Essential / Pro / Custom checkbox state
    val activeExcelTabSpecs = remember(excelRibbonConfig) {
        excelRibbonConfig.activeTabsFor(RibbonRegistry.EXCEL_TREE)
    }
    val excelTabs = remember(activeExcelTabSpecs) {
        activeExcelTabSpecs.map { spec ->
            val icon = when (spec.name) {
                "File" -> Icons.Default.FolderOpen
                "Home" -> Icons.Default.FormatShapes
                "Insert" -> Icons.Default.AddBox
                "Page Layout" -> Icons.Default.DashboardCustomize
                "Formulas" -> Icons.Default.Functions
                "Data" -> Icons.Default.FilterList
                "Review" -> Icons.Default.RateReview
                "View" -> Icons.Default.Visibility
                else -> Icons.Default.Apps
            }
            spec.name to icon
        }
    }
    val safeExcelTabIdx = ribbonTabIndex.coerceIn(0, (excelTabs.size - 1).coerceAtLeast(0))
    val activeExcelTabName = excelTabs.getOrNull(safeExcelTabIdx)?.first ?: "Home"

    val colors = MaterialTheme.colorScheme

    Box(modifier = Modifier.fillMaxSize()) {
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
                onEscape = { if (formulaState.isFormulaMode) cancelFormulaEdit() else { rangeSelecting = false; rangeLockArmed = false } },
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
            secondaryActionIcon = Icons.Default.DesktopWindows,
            secondaryActionDesc = "Sheet Layout & Monitor",
            secondaryActionTestTag = "sheets_exact_view_btn",
            secondaryActionActive = showLayoutMenu || desktopViewMode,
            onSecondaryAction = { showLayoutMenu = !showLayoutMenu },
            secondaryActionMenu = {
                ContextualBubbleMenu(
                    expanded = showLayoutMenu,
                    onDismissRequest = { showLayoutMenu = false },
                    title = "Sheet Layout",
                    direction = BubbleDirection.ROLL_DOWN,
                    layoutMode = BubbleLayoutMode.COMPACT_LIST,
                    accentColor = OfficeTokens.SheetGreen,
                    options = listOf(
                        BubbleOption(
                            label = "Desktop Print View",
                            subtitle = "Exact multi-page desktop sheet canvas",
                            icon = Icons.Default.DesktopWindows,
                            selected = desktopViewMode && !isPageBreakView
                        ) {
                            desktopViewMode = true
                            isPageBreakView = false
                        },
                        BubbleOption(
                            label = "Grid Editor",
                            subtitle = "Interactive high-speed cell editor",
                            icon = Icons.Default.EditNote,
                            selected = !desktopViewMode && !isPageBreakView
                        ) {
                            desktopViewMode = false
                            isPageBreakView = false
                        },
                        BubbleOption(
                            label = "Page Break Preview",
                            subtitle = "Print boundaries & page splits",
                            icon = Icons.Default.InsertPageBreak,
                            selected = isPageBreakView
                        ) {
                            isPageBreakView = !isPageBreakView
                        },
                        BubbleOption(
                            label = "Gridlines",
                            icon = Icons.Default.BorderAll,
                            selected = sheet.showGridlines
                        ) {
                            mutateActiveSheet(false) { ws -> ws.copy(showGridlines = !ws.showGridlines) }
                        },
                        BubbleOption(
                            label = "Row & Col Headings",
                            icon = Icons.Default.ViewHeadline,
                            selected = showHeadings
                        ) {
                            showHeadings = !showHeadings
                        },
                        BubbleOption(
                            label = if (desktopDarkPaper) "Light Sheet Theme" else "Dark Sheet Theme",
                            icon = if (desktopDarkPaper) Icons.Default.LightMode else Icons.Default.DarkMode,
                            selected = desktopDarkPaper
                        ) {
                            desktopDarkPaper = !desktopDarkPaper
                        },
                        BubbleOption(
                            label = "Fullscreen Monitor",
                            subtitle = "Dedicated full-screen workbook preview",
                            icon = Icons.Default.Fullscreen,
                            selected = showExactDesktopMonitor
                        ) {
                            showExactDesktopMonitor = true
                        }
                    )
                )
            },
            ribbonModeBadge = excelRibbonConfig.mode.label,
            onOpenRibbonSettings = onOpenRibbonSettings
        )

        val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
        val dangerAccent = rememberAdaptiveAccent(OfficeTokens.DangerRed)

        // Cancel active formula point-mode or close inline Find bar before leaving Sheets on Back press
        BackHandler(enabled = formulaState.isFormulaMode || showInlineFind) {
            if (formulaState.isFormulaMode) {
                cancelFormulaEdit()
                focusManager.clearFocus()
            } else if (showInlineFind) {
                showInlineFind = false
            }
        }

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
                                        isSelected -> sheetAccent.copy(alpha = 0.22f)
                                        isOriginSheet -> OfficeTokens.AccentCyan.copy(alpha = 0.16f)
                                        else -> colors.surface
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        isSelected -> sheetAccent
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
                                .padding(horizontal = 10.dp, vertical = 3.dp),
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
                                    isSelected -> sheetAccent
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
                                accentColor = sheetAccent,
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
                                        add(BubbleOption("Delete Sheet", icon = Icons.Default.DeleteOutline, accent = dangerAccent) {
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
            ) { Icon(Icons.Default.Add, contentDescription = "Add Worksheet", tint = sheetAccent) }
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
                        color = sheetAccent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { showValidationPicker = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }

        val sheetImeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        var imeFormatExpanded by remember { mutableStateOf(false) }
        LaunchedEffect(sheetImeOpen) {
            if (!sheetImeOpen) imeFormatExpanded = false
        }
        val isMergedNow = sheet.merges.any { it.startRow == minSelRow && it.startCol == minSelCol }
        val excelRibbonState = ExcelRibbonStateSnapshot(
            sheet = sheet,
            activeCell = activeCell,
            activeKey = activeKey,
            isMerged = isMergedNow,
            painterActive = painterStyle != null,
            showInlineFind = showInlineFind,
            selectedCol = selectedCol,
            selectedRow = selectedRow,
            colWidthScale = colWidthScale,
            rowHeightScale = rowHeightScale,
            tracePrecedents = tracePrecedents,
            traceDependents = traceDependents,
            showFormulasMode = showFormulasMode,
            isPageBreakView = isPageBreakView,
            showFormulaBar = showFormulaBar,
            showHeadings = showHeadings,
            manualCalc = workbook.manualCalc,
            quickFormatOpen = showQuickFormatStrip,
            workbookProtected = workbook.isProtected
        )
        val excelRibbonCallbacks = buildSheetsRibbonCallbacks(
            context = context,
            workbook = workbook,
            sheet = sheet,
            activeSheetIdx = activeSheetIdx,
            activeCell = activeCell,
            activeKey = activeKey,
            selectedRow = selectedRow,
            selectedCol = selectedCol,
            minSelRow = minSelRow,
            maxSelRow = maxSelRow,
            minSelCol = minSelCol,
            maxSelCol = maxSelCol,
            isMultiRange = isMultiRange,
            rangeLabel = rangeLabel,
            effectiveRowCount = effectiveRowCount,
            evaluatedMap = evaluatedMap,
            formulaState = formulaState,
            ensureEditable = ::ensureEditable,
            selectedCellKeys = ::selectedCellKeys,
            mutateActiveSheet = ::mutateActiveSheet,
            mutateSelectedRangeStyle = ::mutateSelectedRangeStyle,
            applyQuickCellStyle = ::applyQuickCellStyle,
            onUpdateWorkbook = onUpdateWorkbook,
            insertRowAtSelected = ::insertRowAtSelected,
            deleteRowAtSelected = ::deleteRowAtSelected,
            insertColAtSelected = ::insertColAtSelected,
            deleteColAtSelected = ::deleteColAtSelected,
            performAutoSum = ::performAutoSum,
            sortByActiveColumn = ::sortByActiveColumn,
            performFillSeriesDown = ::performFillSeriesDown,
            removeDuplicateRows = ::removeDuplicateRows,
            commitFormula = ::commitFormula,
            onPrintClick = onPrintClick,
            onExportFormat = onExportFormat,
            getCopiedCell = { copiedCell },
            setCopiedCell = { copiedCell = it },
            getCopiedEvaluatedValue = { copiedEvaluatedValue },
            setCopiedEvaluatedValue = { copiedEvaluatedValue = it },
            getPainterStyle = { painterStyle },
            setPainterStyle = { painterStyle = it },
            onCloseMenu = { rollupMenuOpen = false },
            onOpenColors = { showColorDialog = true },
            onOpenCondFmt = { showCondFormatDialog = true },
            onOpenFilter = { showFilterDialog = true },
            onOpenFind = { showInlineFind = true },
            onOpenPivot = { showPivotDialog = true },
            onOpenChart = { kind -> requestedChartKind = kind; showChartDialog = true },
            onOpenSparkline = { showSparklineDialog = true },
            onOpenNote = { showNoteDialog = true },
            onSetColWidth = { w -> colWidthScale = w },
            onSetRowHeight = { h -> rowHeightScale = h },
            onOpenFxPicker = { showFxPicker = true },
            onOpenNameManager = { showNameManagerDialog = true },
            onTogglePrecedents = { tracePrecedents = !tracePrecedents },
            onToggleDependents = { traceDependents = !traceDependents },
            onToggleShowFormulas = { showFormulasMode = !showFormulasMode },
            onTextToCols = { showTextToColsDialog = true },
            onOpenValidation = { showValidationDialog = true },
            onOpenGoalSeek = { showGoalSeekDialog = true },
            onOpenStats = { showDocPropertiesDialog = true },
            onTogglePageBreakView = { isPageBreakView = !isPageBreakView },
            onSetPageBreakView = { isPageBreakView = it },
            onToggleFormulaBar = { showFormulaBar = !showFormulaBar },
            onToggleHeadings = { showHeadings = !showHeadings },
            onOpenAiCopilot = { showAiCopilotDialog = true },
            onOpenCustomMargins = { showCustomMarginsDialog = true },
            onOpenHeaderFooter = { showHeaderFooterDialog = true },
            onOpenErrorChecker = { showErrorCheckerDialog = true },
            onIncrementManualCalcRev = { manualCalcRev++ },
            onOpenPasteSpecial = { showPasteSpecialDialog = true },
            onToggleQuickFormatStrip = { showQuickFormatStrip = !showQuickFormatStrip },
            onOpenFlashFill = { showFlashFillDialog = true },
            onOpenAdvancedFilter = { showAdvFilterDialog = true },
            onOpenColumnStats = { showColumnStatsDialog = true }
        )
        val renderFormulaBarAndQuickStrip: @Composable () -> Unit = {
            val renderFormatStrip = !sheet.isProtected && (if (sheetImeOpen) imeFormatExpanded else showQuickFormatStrip)
            Column(modifier = Modifier.fillMaxWidth()) {
                if (renderFormatStrip) {
                    SheetsQuickFormatStrip(
                        style = activeCell.style,
                        isMerged = isMergedNow,
                        accentColor = OfficeTokens.SheetGreen,
                        onMutateStyle = { fn -> mutateSelectedRangeStyle(fn) },
                        onToggleMerge = {
                            if (ensureEditable()) {
                                val existing = sheet.merges.find { it.startRow == minSelRow && it.startCol == minSelCol }
                                val spanRows = (maxSelRow - minSelRow + 1).coerceAtLeast(1)
                                val spanCols = if (spanRows > 1) (maxSelCol - minSelCol + 1).coerceAtLeast(1) else (maxSelCol - minSelCol + 1).coerceAtLeast(2)
                                mutateActiveSheet(true) { ws ->
                                    if (existing != null) ws.copy(merges = ws.merges.filterNot { it == existing })
                                    else ws.copy(merges = ws.merges + CellMerge(minSelRow, minSelCol, spanRows, spanCols))
                                }
                            }
                        },
                        onOpenColors = { showColorDialog = true }
                    )
                }
                if (showFormulaBar) {
                    SheetsFormulaBarDock(
                        formulaState = formulaState,
                        activeSheetIdx = activeSheetIdx,
                        activeCellKey = activeKey,
                        activeCellOriginalRaw = activeCell.rawValue,
                        rangeLabel = if (formulaState.isFormulaMode) formulaState.originCellKey else rangeLabel,
                        rangeSelecting = rangeSelecting,
                        hasListValidation = activeCell.validation?.type == "LIST" && activeCell.validation.allowedValues.isNotEmpty(),
                        isProtected = sheet.isProtected,
                        showKeyboardButton = excelRibbonConfig.showFormulaKeyboardBtn,
                        isRibbonOpen = if (sheetImeOpen) rollupMenuOpen else ribbonExpanded,
                        onOpenRibbonTabs = {
                            if (sheetImeOpen) rollupMenuOpen = !rollupMenuOpen
                            else ribbonExpanded = !ribbonExpanded
                        },
                        showImeFormatToggle = sheetImeOpen && !sheet.isProtected,
                        isImeFormatOpen = imeFormatExpanded,
                        onToggleImeFormat = { imeFormatExpanded = !imeFormatExpanded },
                        onTapCellRefChip = {
                            if (formulaState.isFormulaMode) {
                                formulaState.rangeBuildArmed = !formulaState.rangeBuildArmed
                            } else if (activeCell.validation?.type == "LIST" && activeCell.validation.allowedValues.isNotEmpty()) {
                                showValidationPicker = true
                            } else if (rangeSelecting) {
                                rangeSelecting = false
                                rangeLockArmed = false
                                rangeEndRow = selectedRow; rangeEndCol = selectedCol
                            } else {
                                scope.launch { gridListState.animateScrollToItem(selectedRow.coerceAtLeast(0)) }
                            }
                        },
                        onOpenFxPicker = { showFxPicker = true },
                        onOpenAiCopilot = { showAiCopilotDialog = true },
                        onClearCell = {
                            if (ensureEditable()) {
                                commitFormula("")
                                focusManager.clearFocus()
                            }
                        },
                        onCommit = { text ->
                            commitFormula(text)
                            focusManager.clearFocus()
                        }
                    )
                }
            }
        }
        val handleExcelRibbonTabClick: (Int) -> Unit = { idx ->
            val tappedName = excelTabs.getOrNull(idx)?.first ?: "Home"
            if (tappedName == "File") {
                showBackstage = true
                rollupMenuOpen = false
            } else if (idx == safeExcelTabIdx && ribbonExpanded && !showBackstage) {
                ribbonExpanded = false
            } else {
                ribbonTabIndex = idx
                ribbonExpanded = true
                showBackstage = false
            }
        }
        val renderExcelDeck: @Composable (Boolean, () -> Unit) -> Unit = { winOpen, onToggleWin ->
            ExcelWorkSuiteDeckBar(
                tabs = excelTabs,
                selectedTabIndex = safeExcelTabIdx,
                activeTabName = activeExcelTabName,
                ribbonExpanded = ribbonExpanded,
                dockPosition = ribbonDockPosition,
                isBackstageOpen = showBackstage,
                isImeOpen = sheetImeOpen,
                openTabCount = openTabs.size,
                windowSwitcherOpen = winOpen,
                onToggleWindowSwitcher = onToggleWin,
                onSelectTab = handleExcelRibbonTabClick,
                onToggleExpanded = { ribbonExpanded = !ribbonExpanded },
                onToggleDockPosition = onToggleRibbonDockPosition,
                config = excelRibbonConfig,
                state = excelRibbonState,
                callbacks = excelRibbonCallbacks,
                formulaBarContent = renderFormulaBarAndQuickStrip
            )
        }

        // Full-height spreadsheet pane + Hybrid WorkSuite Two-Tier Ribbon + Floating Undo/Redo
        OverlayThumbRibbonHost(
            modifier = Modifier.weight(1f),
            tabs = excelTabs,
            selectedTabIndex = safeExcelTabIdx,
            isMenuOpen = rollupMenuOpen,
            accentColor = OfficeTokens.SheetGreen,
            openTabs = openTabs,
            activeTabId = tab.tabId,
            onGoHome = onGoHome,
            onSelectOpenTab = onSelectOpenTab,
            onCloseOpenTab = onCloseOpenTab,
            onQuickCreateTab = onQuickCreateTab,
            onSelectTab = { idx ->
                val name = excelTabs.getOrNull(idx)?.first ?: "Home"
                if (name == "File") {
                    rollupMenuOpen = false
                    showBackstage = true
                } else {
                    ribbonTabIndex = idx
                    rollupMenuOpen = true
                }
            },
            onDismissMenu = { rollupMenuOpen = false },
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            topChrome = if (ribbonDockPosition == RibbonDockPosition.TOP) renderExcelDeck else null,
            bottomRibbonOverride = if (ribbonDockPosition == RibbonDockPosition.BOTTOM && !sheetImeOpen) renderExcelDeck else null,
            hideFloatingStatusBar = false,
            statusBarText = null,
            statusTrailingActions = {
                SheetsViewTrailingActions(
                    desktopDarkPaper = desktopDarkPaper,
                    isPageBreakView = isPageBreakView,
                    showGridlines = sheet.showGridlines,
                    showHeadings = showHeadings,
                    zoomScale = zoomScale,
                    onToggleDarkPaper = { desktopDarkPaper = !desktopDarkPaper },
                    onSetPageBreakView = { isPageBreakView = it },
                    onToggleGridlines = { mutateActiveSheet(false) { ws -> ws.copy(showGridlines = !ws.showGridlines) } },
                    onToggleHeadings = { showHeadings = !showHeadings },
                    onCycleZoom = {
                        zoomScale = when {
                            zoomScale < 0.9f -> 1f
                            zoomScale < 1.15f -> 1.2f
                            zoomScale < 1.35f -> 1.4f
                            else -> 0.75f
                        }
                    }
                )
            },
            hideBottomDockWhenImeVisible = true,
            bottomAccessoryBar = {
                if (sheetImeOpen) {
                    renderFormulaBarAndQuickStrip()
                }
            },
            mainCanvas = {
                if (desktopViewMode) {
                    EmbeddedDesktopWebCanvas(
                        sourceFilePath = tab.fileEntry.path,
                        isDirty = tab.isDirty,
                        isSpreadsheet = true,
                        accentColor = OfficeTokens.SheetGreen,
                        darkPaper = desktopDarkPaper,
                        singlePageMode = isPageBreakView,
                        gridlinesMode = if (sheet.showGridlines) DesktopGridlinesMode.SOFT else DesktopGridlinesMode.NONE,
                        showHeadings = showHeadings,
                        zoomPercent = (zoomScale * 100).roundToInt(),
                        activeSheetIndex = activeSheetIdx,
                        activeRow = selectedRow,
                        activeCol = selectedCol,
                        sheetWorkbook = workbook,
                        onSheetCellSelected = { r, c ->
                            rangeSelecting = false
                            rangeLockArmed = false
                            selectedRow = r
                            selectedCol = c
                            rangeEndRow = r
                            rangeEndCol = c
                            activeColExtendAnchor = null
                            activeRowExtendAnchor = null
                        },
                        onSheetColSelected = { c ->
                            selectedRow = 0
                            selectedCol = c
                            rangeEndRow = (sheet.rowCount - 1).coerceAtLeast(0)
                            rangeEndCol = c
                            rangeSelecting = true
                            rangeLockArmed = false
                            activeColExtendAnchor = c
                            activeRowExtendAnchor = null
                        },
                        onSheetRowSelected = { r ->
                            selectedRow = r
                            selectedCol = 0
                            rangeEndRow = r
                            rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                            rangeSelecting = true
                            rangeLockArmed = false
                            activeRowExtendAnchor = r
                            activeColExtendAnchor = null
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .twoFingerPinchZoom { factor ->
                                zoomScale = (zoomScale * factor).coerceIn(0.6f, 2.2f)
                            }
                    )
                } else {
                val outerCrystal = LocalCrystalTheme.current
                val gridPaperScheme = remember(desktopDarkPaper) {
                    if (desktopDarkPaper) {
                        darkColorScheme(
                            primary = OfficeTokens.SheetGreenSoft,
                            onPrimary = Color(0xFF032116),
                            background = Color(0xFF0E1420),
                            onBackground = Color(0xFFF8FAFC),
                            surface = Color(0xFF111827),
                            onSurface = Color(0xFFF8FAFC),
                            surfaceVariant = Color(0xFF1E293B),
                            onSurfaceVariant = Color(0xFFCBD5E1),
                            outline = Color(0xFF334155)
                        )
                    } else {
                        lightColorScheme(
                            primary = OfficeTokens.SheetGreen,
                            onPrimary = Color.White,
                            background = Color(0xFFFFFFFF),
                            onBackground = Color(0xFF0F172A),
                            surface = Color(0xFFFFFFFF),
                            onSurface = Color(0xFF0F172A),
                            surfaceVariant = Color(0xFFF1F5F9),
                            onSurfaceVariant = Color(0xFF475569),
                            outline = Color(0xFFCBD5E1)
                        )
                    }
                }
                val gridCrystalTokens = remember(outerCrystal, desktopDarkPaper) {
                    outerCrystal.copy(isDark = desktopDarkPaper)
                }
                CompositionLocalProvider(LocalCrystalTheme provides gridCrystalTokens) {
                    MaterialTheme(colorScheme = gridPaperScheme) {
                        val colors = MaterialTheme.colorScheme
                        val sheetAccent = colors.primary
                        val dangerAccent = rememberAdaptiveAccent(OfficeTokens.DangerRed)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (sheetBgTint != Color.Transparent) sheetBgTint.copy(alpha = 0.22f) else colors.surface)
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

                    if ((sheet.filterCol != null && sheet.filterQuery.isNotBlank()) || sheet.advancedFilters.isNotEmpty()) {
                        val filterLabel = buildString {
                            if (sheet.filterCol != null && sheet.filterQuery.isNotBlank()) {
                                append("Filter: Col ${SpreadsheetUtils.colIndexToName(sheet.filterCol)} contains \"${sheet.filterQuery}\"")
                            }
                            if (sheet.advancedFilters.isNotEmpty()) {
                                if (isNotEmpty()) append("  •  ")
                                append("Adv Filter: ${sheet.advancedFilters.size} rule(s)")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().background(sheetAccent.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(filterLabel, fontSize = 11.sp, color = sheetAccent, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                            Text(
                                "Clear",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = dangerAccent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { mutateActiveSheet(true) { it.copy(filterCol = null, filterQuery = "", advancedFilters = emptyList()) } }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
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

                    // Sticky Column Header Row (A, B, C...) respecting showHeadings, hiddenCols, frozenCols & dynamic page breaks
                    val isFullColSelectionMode = rangeSelecting && minSelRow == 0 && maxSelRow >= effectiveRowCount - 1
                    val isFullRowSelectionMode = rangeSelecting && minSelCol == 0 && maxSelCol >= sheet.colCount - 1
                    val allSheetSelected = isFullColSelectionMode && isFullRowSelectionMode
                    if (showHeadings) {
                        Row(modifier = Modifier.fillMaxWidth().background(colors.surfaceVariant.copy(alpha = 0.85f))) {
                            Box(
                                modifier = Modifier
                                    .width(38.dp).height(26.dp)
                                    .background(if (allSheetSelected) sheetAccent.copy(alpha = 0.25f) else Color.Transparent)
                                    .border(0.5.dp, colors.outline.copy(alpha = 0.45f))
                                    .clickable {
                                        selectedRow = 0; selectedCol = 0
                                        rangeEndRow = (effectiveRowCount - 1).coerceAtLeast(0)
                                        rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                                        rangeSelecting = true
                                        rangeLockArmed = false
                                    }
                                    .testTag("sheet_select_all_corner"),
                                contentAlignment = Alignment.Center
                            ) { Text("#", fontSize = 10.sp, color = if (allSheetSelected) sheetAccent else colors.onSurfaceVariant, fontWeight = FontWeight.Bold) }
                            if (sheet.frozenCols > 0 && 0 !in sheet.hiddenCols) {
                                val isCol0Sel = 0 in minSelCol..maxSelCol
                                Box(
                                    modifier = Modifier
                                        .width(colWidthForDp(0).dp).height(26.dp)
                                        .background(if (isCol0Sel) sheetAccent.copy(alpha = 0.24f) else Color.Transparent)
                                        .border(0.8.dp, sheetAccent.copy(alpha = 0.5f))
                                        .combinedClickable(
                                            onClick = {
                                                selectedRow = 0; selectedCol = 0
                                                rangeEndRow = (effectiveRowCount - 1).coerceAtLeast(0); rangeEndCol = 0
                                                rangeSelecting = true
                                                rangeLockArmed = false
                                            },
                                            onLongClick = {
                                                selectedRow = 0; selectedCol = 0
                                                rangeEndRow = (effectiveRowCount - 1).coerceAtLeast(0); rangeEndCol = 0
                                                rangeSelecting = true
                                                rangeLockArmed = false
                                                colMenuIndex = 0
                                            }
                                        )
                                        .testTag("col_header_0")
                                ) {
                                    Text("A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isCol0Sel) sheetAccent else colors.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
                                    if (0 == selectedCol && !isFullRowSelectionMode) {
                                        Text("↔", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = sheetAccent, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .width(14.dp)
                                            .fillMaxHeight()
                                        .pointerInput(0, zoomScale) {
                                            detectTapGestures(onDoubleTap = { autoFitColumnWidth(0) })
                                        }
                                        .pointerInput(zoomScale) {
                                            detectDragGestures(
                                                onDragEnd = { activeResizeInfo = null },
                                                onDragCancel = { activeResizeInfo = null }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                val deltaDp = (dragAmount.x / density.density) / zoomScale.coerceAtLeast(0.4f)
                                                val cur = sheet.colWidthsDp[0] ?: colWidthScale
                                                val nextW = (cur + deltaDp).coerceIn(48f, 320f)
                                                activeResizeInfo = "↔ Col A: ${nextW.toInt()}dp"
                                                mutateActiveSheet(false) { ws ->
                                                    val cW = ws.colWidthsDp[0] ?: colWidthScale
                                                    ws.copy(colWidthsDp = ws.colWidthsDp + (0 to (cW + deltaDp).coerceIn(48f, 320f)))
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                val startCol = if (sheet.frozenCols > 0) 1 else 0
                                for (c in startCol until sheet.colCount) {
                                    if (c in sheet.hiddenCols) continue
                                    val isColSelected = c in minSelCol..maxSelCol
                                    val isFullColSelected = isColSelected && isFullColSelectionMode
                                    val showColWpsExtendHandle = (isFullColSelectionMode && !allSheetSelected && c == maxSelCol) || activeColExtendAnchor == c
                                    val latestMinSelCol by rememberUpdatedState(minSelCol)
                                    val isManualColEdge = pageBreakPlan != null && pageBreakPlan.isManualColBreak(c)
                                    val isAutoColEdge = pageBreakPlan != null && c in pageBreakPlan.autoColBreakAfter
                                    val isPaperWidthEdge = pageBreakPlan != null && c in pageBreakPlan.paperEdgeCols && c !in pageBreakPlan.colBreakAfter
                                    val isPrintAreaRight = pageBreakPlan != null && c == pageBreakPlan.printMaxCol
                                    val colHeaderBlue = Color(0xFF2563EB)
                                    val colW = colWidthForDp(c)
                                    val colName = SpreadsheetUtils.colIndexToName(c)
                                    Box(
                                        modifier = Modifier
                                            .width(colW.dp).height(26.dp)
                                            .background(if (isFullColSelected) sheetAccent.copy(alpha = 0.30f) else if (isColSelected) sheetAccent.copy(alpha = 0.18f) else Color.Transparent)
                                            .border(width = 0.5.dp, color = colors.outline.copy(alpha = 0.35f))
                                            .drawWithContent {
                                                drawContent()
                                                // Subtle vertical divider grip indicator on every column edge so users never drag blindly
                                                drawLine(
                                                    color = if (isColSelected) sheetAccent.copy(alpha = 0.85f) else colors.outline.copy(alpha = 0.55f),
                                                    start = Offset(size.width - 2f, size.height * 0.25f),
                                                    end = Offset(size.width - 2f, size.height * 0.75f),
                                                    strokeWidth = with(density) { (if (isColSelected) 2.2f else 1.2f).dp.toPx() }
                                                )
                                                if (isManualColEdge || isPrintAreaRight) {
                                                    drawLine(
                                                        color = colHeaderBlue,
                                                        start = Offset(size.width - 1.5f, 0f),
                                                        end = Offset(size.width - 1.5f, size.height),
                                                        strokeWidth = with(density) { 2.6.dp.toPx() }
                                                    )
                                                } else if (isAutoColEdge) {
                                                    drawLine(
                                                        color = Color(0xFF3B82F6),
                                                        start = Offset(size.width - 1.5f, 0f),
                                                        end = Offset(size.width - 1.5f, size.height),
                                                        strokeWidth = with(density) { 2.2.dp.toPx() },
                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                                                    )
                                                } else if (isPaperWidthEdge) {
                                                    drawLine(
                                                        color = Color(0xFF3B82F6).copy(alpha = 0.72f),
                                                        start = Offset(size.width - 1.5f, 0f),
                                                        end = Offset(size.width - 1.5f, size.height),
                                                        strokeWidth = with(density) { 1.6.dp.toPx() },
                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
                                                    )
                                                }
                                            }
                                            .pointerInput(c, sheet.colCount, effectiveRowCount, sheet.colWidthsDp, sheet.hiddenCols, zoomScale) {
                                                val touchSlop = viewConfiguration.touchSlop
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    val startX = down.position.x
                                                    val startY = down.position.y
                                                    var movedEarly = false
                                                    var releasedEarly = false
                                                    try {
                                                        withTimeout(viewConfiguration.longPressTimeoutMillis) {
                                                            while (true) {
                                                                val ev = awaitPointerEvent()
                                                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                                if (!ch.pressed) {
                                                                    releasedEarly = true
                                                                    break
                                                                }
                                                                if (abs(ch.position.x - startX) > touchSlop || abs(ch.position.y - startY) > touchSlop) {
                                                                    movedEarly = true
                                                                    break
                                                                }
                                                            }
                                                        }
                                                    } catch (_: PointerEventTimeoutCancellationException) {
                                                        // Held past long-press threshold: enter sweep-or-menu mode
                                                    }
                                                    if (releasedEarly && !movedEarly) {
                                                        selectedRow = 0; selectedCol = c
                                                        rangeEndRow = (effectiveRowCount - 1).coerceAtLeast(0); rangeEndCol = c
                                                        rangeSelecting = true
                                                        rangeLockArmed = false
                                                        return@awaitEachGesture
                                                    }
                                                    if (movedEarly) {
                                                        // Let horizontal scroll handle normal swipes
                                                        return@awaitEachGesture
                                                    }
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    var swept = false
                                                    var currentTarget = c
                                                    selectedRow = 0
                                                    rangeEndRow = (effectiveRowCount - 1).coerceAtLeast(0)
                                                    selectedCol = c
                                                    rangeEndCol = c
                                                    rangeSelecting = true
                                                    rangeLockArmed = false
                                                    while (true) {
                                                        val ev = awaitPointerEvent()
                                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                        if (!ch.pressed) break
                                                        val totalDx = ch.position.x - startX
                                                        if (swept || abs(totalDx) > touchSlop) {
                                                            swept = true
                                                            ch.consume()
                                                            // Map cumulative horizontal drag to target column index
                                                            var targetCol = c
                                                            var rem = totalDx
                                                            if (rem > 0f) {
                                                                var next = c + 1
                                                                while (next < sheet.colCount) {
                                                                    if (next in sheet.hiddenCols) { next++; continue }
                                                                    val wPx = colWidthForDp(next) * density.density
                                                                    if (rem >= wPx * 0.45f) {
                                                                        targetCol = next
                                                                        rem -= wPx
                                                                        next++
                                                                    } else break
                                                                }
                                                            } else if (rem < 0f) {
                                                                var prev = c - 1
                                                                while (prev >= 0) {
                                                                    if (prev in sheet.hiddenCols) { prev--; continue }
                                                                    val wPx = colWidthForDp(prev) * density.density
                                                                    if (-rem >= wPx * 0.45f) {
                                                                        targetCol = prev
                                                                        rem += wPx
                                                                        prev--
                                                                    } else break
                                                                }
                                                            }
                                                            if (targetCol != currentTarget) {
                                                                currentTarget = targetCol
                                                                selectedCol = minOf(c, targetCol)
                                                                rangeEndCol = maxOf(c, targetCol)
                                                                rangeSelecting = true
                                                            }
                                                            val lo = SpreadsheetUtils.colIndexToName(minOf(c, currentTarget))
                                                            val hi = SpreadsheetUtils.colIndexToName(maxOf(c, currentTarget))
                                                            activeResizeInfo = if (lo == hi) "↔ Col $lo selected" else "↔ Cols $lo:$hi"
                                                        }
                                                    }
                                                    if (swept) {
                                                        activeResizeInfo = null
                                                    } else {
                                                        colMenuIndex = c
                                                    }
                                                }
                                            }
                                            .testTag("col_header_$c")
                                    ) {
                                        Text(
                                            colName,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isColSelected) sheetAccent else colors.onSurfaceVariant,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                        if (showColWpsExtendHandle) {
                                            // WPS Mobile-style 0ms circular selection-extend handle on the right edge of selected columns
                                            var accDx by remember(c) { mutableFloatStateOf(0f) }
                                            var dragAnchorCol by remember(c) { mutableIntStateOf(latestMinSelCol) }
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .width(22.dp)
                                                    .fillMaxHeight()
                                                    .testTag("col_wps_extend_handle_$c")
                                                    .pointerInput(c, sheet.colCount, sheet.hiddenCols, sheet.colWidthsDp, zoomScale, effectiveRowCount) {
                                                        detectDragGestures(
                                                            onDragStart = {
                                                                accDx = 0f
                                                                dragAnchorCol = latestMinSelCol
                                                                activeColExtendAnchor = c
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            },
                                                            onDragEnd = { activeColExtendAnchor = null; activeResizeInfo = null; accDx = 0f },
                                                            onDragCancel = { activeColExtendAnchor = null; activeResizeInfo = null; accDx = 0f }
                                                        ) { change, dragAmount ->
                                                            change.consume()
                                                            accDx += dragAmount.x
                                                            var targetCol = c
                                                            var rem = accDx
                                                            if (rem > 0f) {
                                                                var next = c + 1
                                                                while (next < sheet.colCount) {
                                                                    if (next in sheet.hiddenCols) { next++; continue }
                                                                    val wPx = colWidthForDp(next) * density.density
                                                                    if (rem >= wPx * 0.4f) {
                                                                        targetCol = next
                                                                        rem -= wPx
                                                                        next++
                                                                    } else break
                                                                }
                                                            } else if (rem < 0f) {
                                                                var prev = c - 1
                                                                while (prev >= dragAnchorCol) {
                                                                    if (prev in sheet.hiddenCols) { prev--; continue }
                                                                    val wPx = colWidthForDp(prev + 1) * density.density
                                                                    if (-rem >= wPx * 0.4f) {
                                                                        targetCol = prev
                                                                        rem += wPx
                                                                        prev--
                                                                    } else break
                                                                }
                                                            }
                                                            selectedRow = 0
                                                            rangeEndRow = (effectiveRowCount - 1).coerceAtLeast(0)
                                                            selectedCol = dragAnchorCol
                                                            rangeEndCol = targetCol.coerceIn(dragAnchorCol, sheet.colCount - 1)
                                                            rangeSelecting = true
                                                            rangeLockArmed = false
                                                            val lo = SpreadsheetUtils.colIndexToName(dragAnchorCol)
                                                            val hi = SpreadsheetUtils.colIndexToName(rangeEndCol)
                                                            activeResizeInfo = if (lo == hi) "Col $lo selected" else "Cols $lo:$hi selected"
                                                        }
                                                    },
                                                contentAlignment = Alignment.CenterEnd
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(end = 2.dp)
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(sheetAccent)
                                                        .border(1.2.dp, Color.White, CircleShape)
                                                )
                                            }
                                        } else {
                                            // Double-tap AutoFit & generous drag handle for column width resize
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .width(16.dp)
                                                    .fillMaxHeight()
                                                    .testTag("col_resize_handle_$c")
                                                    .pointerInput(c, zoomScale) {
                                                        detectTapGestures(onDoubleTap = { autoFitColumnWidth(c) })
                                                    }
                                                    .pointerInput(c, zoomScale) {
                                                        detectDragGestures(
                                                            onDragEnd = { activeResizeInfo = null },
                                                            onDragCancel = { activeResizeInfo = null }
                                                        ) { change, dragAmount ->
                                                            change.consume()
                                                            val deltaDp = (dragAmount.x / density.density) / zoomScale.coerceAtLeast(0.4f)
                                                            val cur = sheet.colWidthsDp[c] ?: colWidthScale
                                                            val nextW = (cur + deltaDp).coerceIn(48f, 320f)
                                                            activeResizeInfo = "↔ Col $colName: ${nextW.toInt()}dp"
                                                            mutateActiveSheet(false) { ws ->
                                                                val wCur = ws.colWidthsDp[c] ?: colWidthScale
                                                                ws.copy(colWidthsDp = ws.colWidthsDp + (c to (wCur + deltaDp).coerceIn(48f, 320f)))
                                                            }
                                                        }
                                                    },
                                                contentAlignment = Alignment.CenterEnd
                                            ) {
                                                if (c == selectedCol && !isFullRowSelectionMode) {
                                                    Text(
                                                        "↔",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = sheetAccent,
                                                        modifier = Modifier.padding(end = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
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
                            // Only auto-commit when user explicitly modified the draft; never commit spilled child preview formulas!
                            if (formulaState.isFormulaMode) {
                                commitFormula(formulaState.text)
                            } else if (
                                formulaState.isDirtyByUser &&
                                formulaState.text != activeCell.rawValue &&
                                formulaState.text != spillDisplayRaw &&
                                !sheet.isProtected
                            ) {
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
                            if (rangeLockArmed) {
                                rangeEndRow = nr; rangeEndCol = nc
                                rangeSelecting = true
                                rangeLockArmed = false
                            } else {
                                selectedRow = nr; selectedCol = nc; rangeEndRow = nr; rangeEndCol = nc
                                rangeSelecting = false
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
                            rangeLockArmed = false
                            rangeEndRow = nr
                            rangeEndCol = nc
                        }
                    }

                    val frozenRowList = if (sheet.frozenRows > 0) visibleRows.take(1) else emptyList()
                    val bodyRowList = if (sheet.frozenRows > 0) visibleRows.drop(1) else visibleRows

                    val handleRightClickCell: (Int, Int) -> Unit = { nr, nc ->
                        selectedRow = nr; selectedCol = nc; rangeEndRow = nr; rangeEndCol = nc
                        rangeSelecting = false; rangeLockArmed = false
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

                    val gridAreaContent: @Composable () -> Unit = {
                        Column(modifier = Modifier.fillMaxSize()) {
                            frozenRowList.forEach { r ->
                                SpreadsheetGridRow(
                                    rowIndex = r, sheet = sheet, evaluatedMap = evaluatedMap, spillOwners = spillOwners,
                                    precedentCells = precedentCells, dependentCells = dependentCells,
                                    findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                                    selectedRow = selectedRow, selectedCol = selectedCol,
                                    minSelRow = minSelRow, maxSelRow = maxSelRow, minSelCol = minSelCol, maxSelCol = maxSelCol,
                                    colWidthForDp = colWidthForDp, rowHeightForDp = rowHeightForDp,
                                    showFormulas = showFormulasMode, showHeadings = showHeadings,
                                    pageBreakPlan = pageBreakPlan, hScroll = hScroll, isFrozen = true,
                                    onSelectCell = handleSelectCell,
                                    onLongPressCell = handleLongPressCell,
                                    onRightClickCell = handleRightClickCell,
                                    onDragRangeStep = handleDragRangeStep,
                                    onFillHandleDragEnd = ::performFillHandleDrag,
                                    onSelectRow = { rowIdx ->
                                        selectedRow = rowIdx; selectedCol = 0
                                        rangeEndRow = rowIdx; rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                                        rangeSelecting = true
                                        rangeLockArmed = false
                                    },
                                    onLongPressRow = { rowIdx ->
                                        val already = rowIdx in minSelRow..maxSelRow && isFullRowSelectionMode
                                        if (!already) {
                                            selectedRow = rowIdx; selectedCol = 0
                                            rangeEndRow = rowIdx; rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                                            rangeSelecting = true
                                            rangeLockArmed = false
                                        }
                                        rowMenuIndex = rowIdx
                                    },
                                    onResizeRow = { rowIdx, deltaPx ->
                                        val deltaDp = (deltaPx / density.density) / zoomScale.coerceAtLeast(0.4f)
                                        val curH = sheet.rowHeightsDp[rowIdx] ?: rowHeightScale
                                        val nextH = (curH + deltaDp).coerceIn(22f, 160f)
                                        activeResizeInfo = "↕ Row ${rowIdx + 1}: ${nextH.toInt()}dp"
                                        mutateActiveSheet(false) { ws ->
                                            val cur = ws.rowHeightsDp[rowIdx] ?: rowHeightScale
                                            ws.copy(rowHeightsDp = ws.rowHeightsDp + (rowIdx to (cur + deltaDp).coerceIn(22f, 160f)))
                                        }
                                    },
                                    onResizeRowEnd = { activeResizeInfo = null },
                                    onAutoFitRow = autoFitRowHeight,
                                    onSweepRowRange = { anchorR, targetR, isFinished ->
                                        val lo = minOf(anchorR, targetR).coerceAtLeast(0)
                                        val hi = maxOf(anchorR, targetR).coerceAtMost((effectiveRowCount - 1).coerceAtLeast(0))
                                        selectedRow = lo; selectedCol = 0
                                        rangeEndRow = hi; rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                                        rangeSelecting = true
                                        rangeLockArmed = false
                                        activeResizeInfo = if (isFinished) null else if (lo == hi) "Row ${lo + 1} selected" else "Rows ${lo + 1}:${hi + 1} selected"
                                    },
                                    isFullColSelectionMode = isFullColSelectionMode,
                                    isFullRowSelectionMode = isFullRowSelectionMode && !allSheetSelected,
                                    isRowExtendOrigin = activeRowExtendAnchor == r,
                                    onRowExtendDragActive = { activeRowExtendAnchor = it },
                                    effectiveRowCount = effectiveRowCount
                                )
                            }

                            LazyColumn(
                                state = gridListState,
                                modifier = Modifier.weight(1f).fillMaxWidth().gpu120HzScrollLayer()
                            ) {
                                items(bodyRowList, key = { it }, contentType = { "grid_row" }) { r ->
                                    SpreadsheetGridRow(
                                        rowIndex = r, sheet = sheet, evaluatedMap = evaluatedMap, spillOwners = spillOwners,
                                        precedentCells = precedentCells, dependentCells = dependentCells,
                                        findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                                        selectedRow = selectedRow, selectedCol = selectedCol,
                                        minSelRow = minSelRow, maxSelRow = maxSelRow, minSelCol = minSelCol, maxSelCol = maxSelCol,
                                        colWidthForDp = colWidthForDp, rowHeightForDp = rowHeightForDp,
                                        showFormulas = showFormulasMode, showHeadings = showHeadings,
                                        pageBreakPlan = pageBreakPlan, hScroll = hScroll, isFrozen = false,
                                        onSelectCell = handleSelectCell,
                                        onLongPressCell = handleLongPressCell,
                                        onRightClickCell = handleRightClickCell,
                                        onDragRangeStep = handleDragRangeStep,
                                        onFillHandleDragEnd = ::performFillHandleDrag,
                                        onSelectRow = { rowIdx ->
                                            selectedRow = rowIdx; selectedCol = 0
                                            rangeEndRow = rowIdx; rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                                            rangeSelecting = true
                                            rangeLockArmed = false
                                        },
                                        onLongPressRow = { rowIdx ->
                                            val already = rowIdx in minSelRow..maxSelRow && isFullRowSelectionMode
                                            if (!already) {
                                                selectedRow = rowIdx; selectedCol = 0
                                                rangeEndRow = rowIdx; rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                                                rangeSelecting = true
                                                rangeLockArmed = false
                                            }
                                            rowMenuIndex = rowIdx
                                        },
                                        onResizeRow = { rowIdx, deltaPx ->
                                            val deltaDp = (deltaPx / density.density) / zoomScale.coerceAtLeast(0.4f)
                                            val curH = sheet.rowHeightsDp[rowIdx] ?: rowHeightScale
                                            val nextH = (curH + deltaDp).coerceIn(22f, 160f)
                                            activeResizeInfo = "↕ Row ${rowIdx + 1}: ${nextH.toInt()}dp"
                                            mutateActiveSheet(false) { ws ->
                                                val cur = ws.rowHeightsDp[rowIdx] ?: rowHeightScale
                                                ws.copy(rowHeightsDp = ws.rowHeightsDp + (rowIdx to (cur + deltaDp).coerceIn(22f, 160f)))
                                            }
                                        },
                                        onResizeRowEnd = { activeResizeInfo = null },
                                        onAutoFitRow = autoFitRowHeight,
                                        onSweepRowRange = { anchorR, targetR, isFinished ->
                                            val lo = minOf(anchorR, targetR).coerceAtLeast(0)
                                            val hi = maxOf(anchorR, targetR).coerceAtMost((effectiveRowCount - 1).coerceAtLeast(0))
                                            selectedRow = lo; selectedCol = 0
                                            rangeEndRow = hi; rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                                            rangeSelecting = true
                                            rangeLockArmed = false
                                            activeResizeInfo = if (isFinished) null else if (lo == hi) "Row ${lo + 1} selected" else "Rows ${lo + 1}:${hi + 1} selected"
                                        },
                                        isFullColSelectionMode = isFullColSelectionMode,
                                        isFullRowSelectionMode = isFullRowSelectionMode && !allSheetSelected,
                                        isRowExtendOrigin = activeRowExtendAnchor == r,
                                        onRowExtendDragActive = { activeRowExtendAnchor = it },
                                        effectiveRowCount = effectiveRowCount
                                    )
                                }
                                // Bottom breathing space so last rows never sit behind the floating transparent icons
                                item(key = "grid_spacer", contentType = "spacer") { Spacer(Modifier.height(84.dp)) }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        gridAreaContent()

                        // Floating live dimension pill shown ONLY while dragging a column (↔) or row (↕) border
                        activeResizeInfo?.let { info ->
                            Surface(
                                color = colors.surface.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(10.dp),
                                shadowElevation = 6.dp,
                                border = androidx.compose.foundation.BorderStroke(1.dp, sheetAccent.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp)
                                    .testTag("sheet_resize_readout_pill")
                            ) {
                                Text(
                                    text = info,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = sheetAccent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }

                        // Desktop-PC Excel Formula Auditing arrows (Precedents in Cyan, Dependents in Orange)
                        if (tracePrecedents || traceDependents) {
                            val wrapRowH: (Int) -> Float = { rIdx ->
                                val anyWrapped = (0 until sheet.colCount).any { c -> sheet.cells[SpreadsheetUtils.toCellKey(rIdx, c)]?.style?.wrapText == true }
                                val base = rowHeightForDp(rIdx)
                                with(density) { (if (anyWrapped) base + 18f else base).dp.toPx() }
                            }
                            SheetsFormulaAuditOverlay(
                                sheet = sheet,
                                activeKey = activeKey,
                                precedentKeys = if (tracePrecedents && activeCell.rawValue.startsWith("=")) extractPrecedentCellKeys(activeCell.rawValue) else emptySet(),
                                dependentKeys = dependentCells,
                                frozenRowList = frozenRowList,
                                bodyRowList = bodyRowList,
                                colWidthPxAt = { c -> with(density) { colWidthForDp(c).dp.toPx() } },
                                rowHeightPxAt = wrapRowH,
                                rowHeaderPx = with(density) { (if (showHeadings) 38f else 0f).dp.toPx() },
                                hScroll = hScroll,
                                gridListState = gridListState
                            )
                        }

                        // Desktop-PC interactive Page Break Preview Overlay (centered Page 1/2 watermarks, paper width guides, draggable blue lines)
                        val activePlan = pageBreakPlan
                        if (activePlan != null) {
                            val overlayRowHeightDp: (Int) -> Float = { rIdx ->
                                val anyWrapped = (0 until sheet.colCount).any { c -> sheet.cells[SpreadsheetUtils.toCellKey(rIdx, c)]?.style?.wrapText == true }
                                val base = rowHeightForDp(rIdx)
                                if (anyWrapped) base + 18f else base
                            }
                            SheetsPageBreakOverlay(
                                sheet = sheet,
                                plan = activePlan,
                                frozenRowList = frozenRowList,
                                bodyRowList = bodyRowList,
                                colWidthForDp = colWidthForDp,
                                rowHeightForDp = overlayRowHeightDp,
                                rowHeaderWidthDp = if (showHeadings) 38f else 0f,
                                colHeaderHeightDp = 0f,
                                effectiveRowCount = effectiveRowCount,
                                hScroll = hScroll,
                                gridListState = gridListState,
                                onMoveColBreak = { oldColAfter, newColAfter ->
                                    mutateActiveSheet(true) { ws ->
                                        val next = ws.pageSetup.manualColBreaks.toMutableSet()
                                        next.remove(oldColAfter)
                                        next.add(newColAfter)
                                        ws.copy(pageSetup = ws.pageSetup.copy(manualColBreaks = next, fitToOnePage = false))
                                    }
                                    Toast.makeText(context, "Column break moved after Col ${SpreadsheetUtils.colIndexToName(newColAfter)}", Toast.LENGTH_SHORT).show()
                                },
                                onMoveRowBreak = { oldRowAfter, newRowAfter ->
                                    mutateActiveSheet(true) { ws ->
                                        val next = ws.pageSetup.manualRowBreaks.toMutableSet()
                                        next.remove(oldRowAfter)
                                        next.add(newRowAfter)
                                        ws.copy(pageSetup = ws.pageSetup.copy(manualRowBreaks = next, fitToOnePage = false))
                                    }
                                    Toast.makeText(context, "Row break moved after Row ${newRowAfter + 1}", Toast.LENGTH_SHORT).show()
                                },
                                onResizePrintArea = { newMaxRow, newMaxCol ->
                                    val newArea = PrintEngine.formatPrintAreaBounds(activePlan.printMinRow, newMaxRow, activePlan.printMinCol, newMaxCol)
                                    mutateActiveSheet(true) { ws ->
                                        ws.copy(pageSetup = ws.pageSetup.copy(printArea = newArea))
                                    }
                                    Toast.makeText(context, "Print Area → $newArea", Toast.LENGTH_SHORT).show()
                                },
                                onOpenPageSetup = { showCustomMarginsDialog = true },
                                onResetBreaksAndArea = {
                                    mutateActiveSheet(true) { ws ->
                                        ws.copy(pageSetup = ws.pageSetup.copy(manualRowBreaks = emptySet(), manualColBreaks = emptySet(), printArea = null))
                                    }
                                    Toast.makeText(context, "Page breaks & print area reset", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
                    }
                }
                } // end !desktopViewMode Column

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
                        BubbleOption("Cell Note", icon = Icons.AutoMirrored.Filled.StickyNote2) { showNoteDialog = true },
                        BubbleOption("Clear Cell", icon = Icons.AutoMirrored.Filled.Backspace, accent = OfficeTokens.DangerRed) {
                            if (ensureEditable()) { mutateActiveSheet(true) { ws -> ws.copy(cells = ws.cells - activeKey) }; formulaState.set("") }
                        }
                    )
                )

                // Long-Press Column Header Action Menu (multi-column select, resize, hide, sort, filter, stats, freeze)
                colMenuIndex?.let { cIdx ->
                    val colName = SpreadsheetUtils.colIndexToName(cIdx)
                    ContextualBubbleMenu(
                        expanded = true,
                        onDismissRequest = { colMenuIndex = null },
                        title = "Column $colName" + if (maxSelCol > minSelCol) " (${SpreadsheetUtils.colIndexToName(minSelCol)}–${SpreadsheetUtils.colIndexToName(maxSelCol)})" else "",
                        accentColor = OfficeTokens.SheetGreen,
                        layoutMode = BubbleLayoutMode.COMPACT_LIST,
                        options = listOf(
                            BubbleOption("Extend Selection →", icon = Icons.Default.East) {
                                rangeEndCol = (maxSelCol + 1).coerceAtMost(sheet.colCount - 1)
                                rangeEndRow = (effectiveRowCount - 1).coerceAtLeast(0)
                                rangeSelecting = true
                            },
                            BubbleOption("Extend Selection ←", icon = Icons.Default.West) {
                                selectedCol = (minSelCol - 1).coerceAtLeast(0)
                                rangeEndRow = (effectiveRowCount - 1).coerceAtLeast(0)
                                rangeSelecting = true
                            },
                            BubbleOption("Insert Column Left", icon = Icons.Default.ViewColumn) { selectedCol = cIdx; insertColAtSelected() },
                            BubbleOption("Delete Column", icon = Icons.Default.DeleteSweep, accent = OfficeTokens.DangerRed) { selectedCol = cIdx; deleteColAtSelected() },
                            BubbleOption("AutoFit Width", icon = Icons.Default.SwapHoriz) {
                                autoFitColumnWidth(cIdx)
                            },
                            BubbleOption("Wider (+16dp)", icon = Icons.Default.UnfoldMore) {
                                mutateActiveSheet(false) { ws ->
                                    val next = ((ws.colWidthsDp[cIdx] ?: colWidthScale) + 16f).coerceIn(48f, 320f)
                                    ws.copy(colWidthsDp = ws.colWidthsDp + (cIdx to next))
                                }
                            },
                            BubbleOption("Narrower (-16dp)", icon = Icons.Default.UnfoldLess) {
                                mutateActiveSheet(false) { ws ->
                                    val next = ((ws.colWidthsDp[cIdx] ?: colWidthScale) - 16f).coerceIn(48f, 320f)
                                    ws.copy(colWidthsDp = ws.colWidthsDp + (cIdx to next))
                                }
                            },
                            BubbleOption("Sort A → Z", icon = Icons.Default.ArrowUpward) { selectedCol = cIdx; sortByActiveColumn(true) },
                            BubbleOption("Sort Z → A", icon = Icons.Default.ArrowDownward) { selectedCol = cIdx; sortByActiveColumn(false) },
                            BubbleOption("Column Stats", icon = Icons.Default.Analytics) { selectedCol = cIdx; showColumnStatsDialog = true },
                            BubbleOption("Advanced Filter", icon = Icons.Default.FilterList) { selectedCol = cIdx; showAdvFilterDialog = true },
                            BubbleOption(if (cIdx in sheet.hiddenCols) "Unhide All Cols" else "Hide Column", icon = Icons.Default.VisibilityOff) {
                                mutateActiveSheet(true) { ws ->
                                    if (cIdx in ws.hiddenCols) ws.copy(hiddenCols = emptySet()) else ws.copy(hiddenCols = ws.hiddenCols + cIdx)
                                }
                            },
                            BubbleOption(if (sheet.frozenCols > cIdx) "Unfreeze Columns" else "Freeze Through $colName", icon = Icons.Default.PushPin) {
                                mutateActiveSheet(true) { ws ->
                                    ws.copy(frozenCols = if (ws.frozenCols > cIdx) 0 else (cIdx + 1).coerceAtMost(2))
                                }
                            },
                            BubbleOption("Clear Column", icon = Icons.AutoMirrored.Filled.Backspace, accent = OfficeTokens.DangerRed) {
                                if (ensureEditable()) {
                                    mutateActiveSheet(true) { ws ->
                                        val next = ws.cells.filterKeys { SpreadsheetUtils.parseCellKey(it)?.second !in minSelCol..maxSelCol }
                                        ws.copy(cells = next)
                                    }
                                }
                            }
                        )
                    )
                }

                // Long-Press Row Header Action Menu (multi-row select, resize, hide, group, page break, freeze)
                rowMenuIndex?.let { rIdx ->
                    ContextualBubbleMenu(
                        expanded = true,
                        onDismissRequest = { rowMenuIndex = null },
                        title = "Row ${rIdx + 1}" + if (maxSelRow > minSelRow) " (${minSelRow + 1}–${maxSelRow + 1})" else "",
                        accentColor = OfficeTokens.SheetGreen,
                        layoutMode = BubbleLayoutMode.COMPACT_LIST,
                        options = listOf(
                            BubbleOption("Extend Selection ↓", icon = Icons.Default.South) {
                                rangeEndRow = (maxSelRow + 1).coerceAtMost(effectiveRowCount - 1)
                                rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                                rangeSelecting = true
                            },
                            BubbleOption("Extend Selection ↑", icon = Icons.Default.North) {
                                selectedRow = (minSelRow - 1).coerceAtLeast(0)
                                rangeEndCol = (sheet.colCount - 1).coerceAtLeast(0)
                                rangeSelecting = true
                            },
                            BubbleOption("Insert Row Above", icon = Icons.Default.TableRows) { selectedRow = rIdx; insertRowAtSelected() },
                            BubbleOption("Delete Row", icon = Icons.Default.DeleteSweep, accent = OfficeTokens.DangerRed) { selectedRow = rIdx; deleteRowAtSelected() },
                            BubbleOption("AutoFit Height", icon = Icons.Default.SwapVert) {
                                autoFitRowHeight(rIdx)
                            },
                            BubbleOption("Taller (+10dp)", icon = Icons.Default.UnfoldMore) {
                                mutateActiveSheet(false) { ws ->
                                    val next = ((ws.rowHeightsDp[rIdx] ?: rowHeightScale) + 10f).coerceIn(22f, 160f)
                                    ws.copy(rowHeightsDp = ws.rowHeightsDp + (rIdx to next))
                                }
                            },
                            BubbleOption("Shorter (-10dp)", icon = Icons.Default.UnfoldLess) {
                                mutateActiveSheet(false) { ws ->
                                    val next = ((ws.rowHeightsDp[rIdx] ?: rowHeightScale) - 10f).coerceIn(22f, 160f)
                                    ws.copy(rowHeightsDp = ws.rowHeightsDp + (rIdx to next))
                                }
                            },
                            BubbleOption(if (rIdx in sheet.groupedRows) "Ungroup Row" else "Group Row", icon = Icons.AutoMirrored.Filled.FormatIndentIncrease) {
                                mutateActiveSheet(true) { ws ->
                                    val next = if (rIdx in ws.groupedRows) ws.groupedRows - rIdx else ws.groupedRows + rIdx
                                    ws.copy(groupedRows = next)
                                }
                            },
                            BubbleOption(if (rIdx in sheet.pageSetup.manualRowBreaks) "Remove Page Break" else "Insert Page Break Below", icon = Icons.Default.InsertPageBreak) {
                                mutateActiveSheet(true) { ws ->
                                    val cur = ws.pageSetup.manualRowBreaks
                                    val next = if (rIdx in cur) cur - rIdx else cur + rIdx
                                    ws.copy(pageSetup = ws.pageSetup.copy(manualRowBreaks = next))
                                }
                            },
                            BubbleOption(if (rIdx in sheet.hiddenRows) "Unhide All Rows" else "Hide Row", icon = Icons.Default.VisibilityOff) {
                                mutateActiveSheet(true) { ws ->
                                    if (rIdx in ws.hiddenRows) ws.copy(hiddenRows = emptySet()) else ws.copy(hiddenRows = ws.hiddenRows + rIdx)
                                }
                            },
                            BubbleOption(if (sheet.frozenRows > rIdx) "Unfreeze Rows" else "Freeze Through Row ${rIdx + 1}", icon = Icons.Default.PushPin) {
                                mutateActiveSheet(true) { ws ->
                                    ws.copy(frozenRows = if (ws.frozenRows > rIdx) 0 else (rIdx + 1).coerceAtMost(5))
                                }
                            },
                            BubbleOption("Clear Row", icon = Icons.AutoMirrored.Filled.Backspace, accent = OfficeTokens.DangerRed) {
                                if (ensureEditable()) {
                                    mutateActiveSheet(true) { ws ->
                                        val next = ws.cells.filterKeys { SpreadsheetUtils.parseCellKey(it)?.first !in minSelRow..maxSelRow }
                                        ws.copy(cells = next)
                                    }
                                }
                            }
                        )
                    )
                }

                // Glossy Transparent Vertical Roll-Up Formula Suggestions List hovering over the workspace canvas (NO buttons!)
                FormulaSuggestionsRollupOverlay(
                    formulaState = formulaState,
                    isMenuOpen = rollupMenuOpen
                )
            },
            rollupMenuContent = {
                if (activeExcelTabName == "File") {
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
                } else {
                    val groups = buildExcelRibbonGroups(
                        tabName = activeExcelTabName,
                        config = excelRibbonConfig,
                        st = excelRibbonState,
                        cb = excelRibbonCallbacks
                    )
                    GroupedRibbonStrip(groups = groups, defaultAccent = OfficeTokens.SheetGreen)
                }
            }
        )
    }

    // Exact WorkSuite full-screen File Backstage overlay
    OfficeBackstageOverlay(
        visible = showBackstage,
        tab = tab,
        liveStatsSummary = "${workbook.sheets.size} sheet(s) • ${sheet.cells.size} cells",
        nativeExtLabel = "XLSX",
        onBack = { showBackstage = false },
        onGoHome = { showBackstage = false; onGoHome() },
        onSave = { onSave(); showBackstage = false },
        onSaveCopy = { onSaveCopy(); showBackstage = false },
        onExportPdfShare = { showBackstage = false; onExportFormat("PDF") },
        onSavePdfToDevice = { showBackstage = false; onSavePdfToDevice() },
        onExportNative = { showBackstage = false; onExportFormat("XLSX") },
        onExportCsv = { showBackstage = false; onExportFormat("CSV") },
        onOpenExportDialog = { showBackstage = false; onExportClick() },
        onRenameClick = { renameWorkbookDraft = tab.fileEntry.title; showBackstage = false; showRenameWorkbookDialog = true },
        onPropertiesClick = { showBackstage = false; showDocPropertiesDialog = true },
        onNewSameType = { showBackstage = false; onQuickCreateTab(OfficeFileType.SHEET) },
        onLocalShare = onOpenLocalShare?.let { cb -> { showBackstage = false; cb() } },
        onPrintClick = onPrintClick?.let { cb -> { showBackstage = false; cb() } },
        onCloseTab = { showBackstage = false; onCloseOpenTab(tab.tabId) }
    )

    }

    // Primary sub-dialogs extracted for JVM method-size headroom
    SheetsPrimaryDialogsHost(
        tab = tab,
        workbook = workbook,
        sheet = sheet,
        activeSheetIdx = activeSheetIdx,
        activeKey = activeKey,
        activeCell = activeCell,
        selectedRow = selectedRow,
        selectedCol = selectedCol,
        minSelRow = minSelRow,
        minSelCol = minSelCol,
        rangeLabel = rangeLabel,
        evaluatedMap = evaluatedMap,
        otherOpenExcelTabs = otherOpenExcelTabs,
        externalWorkbooksMap = externalWorkbooksMap,
        formulaState = formulaState,
        requestedChartKind = requestedChartKind,
        copiedCell = copiedCell,
        copiedEvaluatedValue = copiedEvaluatedValue,
        renameWorkbookDraft = renameWorkbookDraft,
        flags = SheetsPrimaryDialogFlags(
            docProperties = showDocPropertiesDialog,
            renameWorkbook = showRenameWorkbookDialog,
            fxPicker = showFxPicker,
            externalRefPicker = showExternalRefPicker,
            chart = showChartDialog,
            color = showColorDialog,
            condFormat = showCondFormatDialog,
            validation = showValidationDialog,
            validationPicker = showValidationPicker,
            find = showFindDialog,
            pivot = showPivotDialog,
            flashFill = showFlashFillDialog,
            textToCols = showTextToColsDialog,
            advFilter = showAdvFilterDialog,
            columnStats = showColumnStatsDialog,
            note = showNoteDialog,
            nameManager = showNameManagerDialog,
            goalSeek = showGoalSeekDialog,
            sparkline = showSparklineDialog,
            pasteSpecial = showPasteSpecialDialog,
            aiCopilot = showAiCopilotDialog,
            aiSettings = showAiSettingsDialog
        ),
        ensureEditable = ::ensureEditable,
        selectedCellKeys = ::selectedCellKeys,
        mutateActiveSheet = ::mutateActiveSheet,
        mutateSelectedRangeStyle = ::mutateSelectedRangeStyle,
        commitFormula = ::commitFormula,
        onUpdateWorkbook = onUpdateWorkbook,
        onRenameTab = onRenameTab,
        onRenameWorkbookDraftChange = { renameWorkbookDraft = it },
        onDismiss = { id ->
            when (id) {
                SheetPrimaryDialogId.DOC_PROPERTIES -> showDocPropertiesDialog = false
                SheetPrimaryDialogId.RENAME_WORKBOOK -> showRenameWorkbookDialog = false
                SheetPrimaryDialogId.FX_PICKER -> showFxPicker = false
                SheetPrimaryDialogId.EXTERNAL_REF -> showExternalRefPicker = false
                SheetPrimaryDialogId.CHART -> showChartDialog = false
                SheetPrimaryDialogId.COLOR -> showColorDialog = false
                SheetPrimaryDialogId.COND_FORMAT -> showCondFormatDialog = false
                SheetPrimaryDialogId.VALIDATION -> showValidationDialog = false
                SheetPrimaryDialogId.VALIDATION_PICKER -> showValidationPicker = false
                SheetPrimaryDialogId.FIND -> showFindDialog = false
                SheetPrimaryDialogId.PIVOT -> showPivotDialog = false
                SheetPrimaryDialogId.FLASH_FILL -> showFlashFillDialog = false
                SheetPrimaryDialogId.TEXT_TO_COLS -> showTextToColsDialog = false
                SheetPrimaryDialogId.ADV_FILTER -> showAdvFilterDialog = false
                SheetPrimaryDialogId.COLUMN_STATS -> showColumnStatsDialog = false
                SheetPrimaryDialogId.NOTE -> showNoteDialog = false
                SheetPrimaryDialogId.NAME_MANAGER -> showNameManagerDialog = false
                SheetPrimaryDialogId.GOAL_SEEK -> showGoalSeekDialog = false
                SheetPrimaryDialogId.SPARKLINE -> showSparklineDialog = false
                SheetPrimaryDialogId.PASTE_SPECIAL -> showPasteSpecialDialog = false
                SheetPrimaryDialogId.AI_COPILOT -> showAiCopilotDialog = false
                SheetPrimaryDialogId.AI_SETTINGS -> showAiSettingsDialog = false
            }
        },
        onOpenAiSettings = { showAiSettingsDialog = true }
    )

    SheetsSecondaryDialogsHost(
        tab = tab,
        workbook = workbook,
        sheet = sheet,
        activeSheetIdx = activeSheetIdx,
        selectedCol = selectedCol,
        manualCalcRev = manualCalcRev,
        desktopDarkPaper = desktopDarkPaper,
        isPageBreakView = isPageBreakView,
        showFilterDialog = showFilterDialog,
        showRenameSheetDialog = showRenameSheetDialog,
        showExactDesktopMonitor = showExactDesktopMonitor,
        showCustomMarginsDialog = showCustomMarginsDialog,
        showHeaderFooterDialog = showHeaderFooterDialog,
        showErrorCheckerDialog = showErrorCheckerDialog,
        onMutateSheet = { rec, fn -> mutateActiveSheet(rec, fn) },
        onUpdateWorkbook = onUpdateWorkbook,
        onSetPageBreakView = { isPageBreakView = it },
        onJumpToCell = { sheetIdx, r, c ->
            if (sheetIdx != activeSheetIdx) onUpdateWorkbook(false) { it.copy(activeSheetIndex = sheetIdx) }
            selectedRow = r; selectedCol = c; rangeEndRow = r; rangeEndCol = c; rangeSelecting = false
        },
        onDismissFilter = { showFilterDialog = false },
        onDismissRenameSheet = { showRenameSheetDialog = false },
        onDismissMonitor = { showExactDesktopMonitor = false },
        onDismissMargins = { showCustomMarginsDialog = false },
        onDismissHeaderFooter = { showHeaderFooterDialog = false },
        onDismissErrorChecker = { showErrorCheckerDialog = false }
    )
}

private enum class SheetPrimaryDialogId {
    DOC_PROPERTIES, RENAME_WORKBOOK, FX_PICKER, EXTERNAL_REF, CHART, COLOR,
    COND_FORMAT, VALIDATION, VALIDATION_PICKER, FIND, PIVOT, FLASH_FILL,
    TEXT_TO_COLS, ADV_FILTER, COLUMN_STATS, NOTE, NAME_MANAGER, GOAL_SEEK,
    SPARKLINE, PASTE_SPECIAL, AI_COPILOT, AI_SETTINGS
}

@Immutable
private data class SheetsPrimaryDialogFlags(
    val docProperties: Boolean,
    val renameWorkbook: Boolean,
    val fxPicker: Boolean,
    val externalRefPicker: Boolean,
    val chart: Boolean,
    val color: Boolean,
    val condFormat: Boolean,
    val validation: Boolean,
    val validationPicker: Boolean,
    val find: Boolean,
    val pivot: Boolean,
    val flashFill: Boolean,
    val textToCols: Boolean,
    val advFilter: Boolean,
    val columnStats: Boolean,
    val note: Boolean,
    val nameManager: Boolean,
    val goalSeek: Boolean,
    val sparkline: Boolean,
    val pasteSpecial: Boolean,
    val aiCopilot: Boolean,
    val aiSettings: Boolean
)

private fun buildSheetsRibbonCallbacks(
    context: android.content.Context,
    workbook: SheetWorkbook,
    sheet: Worksheet,
    activeSheetIdx: Int,
    activeCell: SheetCell,
    activeKey: String,
    selectedRow: Int,
    selectedCol: Int,
    minSelRow: Int,
    maxSelRow: Int,
    minSelCol: Int,
    maxSelCol: Int,
    isMultiRange: Boolean,
    rangeLabel: String,
    effectiveRowCount: Int,
    evaluatedMap: Map<String, EvalValue>,
    formulaState: FormulaDraftState,
    ensureEditable: () -> Boolean,
    selectedCellKeys: () -> List<String>,
    mutateActiveSheet: (Boolean, (Worksheet) -> Worksheet) -> Unit,
    mutateSelectedRangeStyle: ((CellStyle) -> CellStyle) -> Unit,
    applyQuickCellStyle: (String) -> Unit,
    onUpdateWorkbook: (Boolean, (SheetWorkbook) -> SheetWorkbook) -> Unit,
    insertRowAtSelected: () -> Unit,
    deleteRowAtSelected: () -> Unit,
    insertColAtSelected: () -> Unit,
    deleteColAtSelected: () -> Unit,
    performAutoSum: () -> Unit,
    sortByActiveColumn: (Boolean) -> Unit,
    performFillSeriesDown: () -> Unit,
    removeDuplicateRows: () -> Unit,
    commitFormula: (String) -> Unit,
    onPrintClick: (() -> Unit)?,
    onExportFormat: (String) -> Unit,
    getCopiedCell: () -> SheetCell?,
    setCopiedCell: (SheetCell?) -> Unit,
    getCopiedEvaluatedValue: () -> String,
    setCopiedEvaluatedValue: (String) -> Unit,
    getPainterStyle: () -> CellStyle?,
    setPainterStyle: (CellStyle?) -> Unit,
    onCloseMenu: () -> Unit,
    onOpenColors: () -> Unit,
    onOpenCondFmt: () -> Unit,
    onOpenFilter: () -> Unit,
    onOpenFind: () -> Unit,
    onOpenPivot: () -> Unit,
    onOpenChart: (ChartKind) -> Unit,
    onOpenSparkline: () -> Unit,
    onOpenNote: () -> Unit,
    onSetColWidth: (Float) -> Unit,
    onSetRowHeight: (Float) -> Unit,
    onOpenFxPicker: () -> Unit,
    onOpenNameManager: () -> Unit,
    onTogglePrecedents: () -> Unit,
    onToggleDependents: () -> Unit,
    onToggleShowFormulas: () -> Unit,
    onTextToCols: () -> Unit,
    onOpenValidation: () -> Unit,
    onOpenGoalSeek: () -> Unit,
    onOpenStats: () -> Unit,
    onTogglePageBreakView: () -> Unit,
    onSetPageBreakView: (Boolean) -> Unit,
    onToggleFormulaBar: () -> Unit,
    onToggleHeadings: () -> Unit,
    onOpenAiCopilot: () -> Unit,
    onOpenCustomMargins: () -> Unit,
    onOpenHeaderFooter: () -> Unit,
    onOpenErrorChecker: () -> Unit,
    onIncrementManualCalcRev: () -> Unit,
    onOpenPasteSpecial: () -> Unit,
    onToggleQuickFormatStrip: () -> Unit,
    onOpenFlashFill: () -> Unit,
    onOpenAdvancedFilter: () -> Unit,
    onOpenColumnStats: () -> Unit
): ExcelRibbonCallbacks = ExcelRibbonCallbacks(
    onMutateSheet = { rec, fn -> mutateActiveSheet(rec, fn) },
    onMutateStyle = { fn -> mutateSelectedRangeStyle(fn) },
    onApplyQuickStyle = { code -> applyQuickCellStyle(code) },
    onToast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
    onCloseMenu = onCloseMenu,
    onCut = {
        if (ensureEditable()) {
            setCopiedCell(activeCell)
            setCopiedEvaluatedValue(evaluatedMap[activeKey]?.asPlainString().orEmpty())
            formulaState.set("")
            commitFormula("")
        }
    },
    onCopy = {
        setCopiedCell(activeCell)
        setCopiedEvaluatedValue(evaluatedMap[activeKey]?.asPlainString().orEmpty())
        Toast.makeText(context, "Copied $activeKey", Toast.LENGTH_SHORT).show()
    },
    onPaste = {
        if (ensureEditable()) {
            getCopiedCell()?.let { src ->
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    selectedCellKeys().forEach { k -> next[k] = src }
                    ws.copy(cells = next)
                }
                formulaState.set(src.rawValue)
            }
        }
    },
    onTogglePainter = { setPainterStyle(if (getPainterStyle() == null) activeCell.style else null) },
    onOpenColors = onOpenColors,
    onToggleMerge = {
        if (ensureEditable()) {
            val existing = sheet.merges.find { it.startRow == minSelRow && it.startCol == minSelCol }
            val spanCols = (maxSelCol - minSelCol + 1).coerceAtLeast(2)
            mutateActiveSheet(true) { ws ->
                if (existing != null) ws.copy(merges = ws.merges.filterNot { it == existing })
                else ws.copy(merges = ws.merges + CellMerge(minSelRow, minSelCol, 1, spanCols))
            }
        }
    },
    onOpenCondFmt = onOpenCondFmt,
    onInsertRow = insertRowAtSelected,
    onDeleteRow = deleteRowAtSelected,
    onInsertCol = insertColAtSelected,
    onDeleteCol = deleteColAtSelected,
    onAutoSum = performAutoSum,
    onSort = sortByActiveColumn,
    onOpenFilter = onOpenFilter,
    onOpenFind = onOpenFind,
    onFillSeries = performFillSeriesDown,
    onClearSelected = {
        if (ensureEditable()) {
            mutateActiveSheet(true) { ws ->
                val next = ws.cells.toMutableMap()
                selectedCellKeys().forEach { next.remove(it) }
                ws.copy(cells = next)
            }
            formulaState.set("")
        }
    },
    onOpenPivot = onOpenPivot,
    onOpenChart = onOpenChart,
    onOpenSparkline = onOpenSparkline,
    onToggleSlicer = {
        mutateActiveSheet(true) { ws ->
            val nextCols = if (selectedCol in ws.slicerCols) ws.slicerCols - selectedCol else ws.slicerCols + selectedCol
            ws.copy(slicerCols = nextCols)
        }
    },
    onOpenNote = onOpenNote,
    onOpenPrint = { onPrintClick?.invoke() ?: onExportFormat("PDF") },
    onSetColWidth = onSetColWidth,
    onSetRowHeight = onSetRowHeight,
    onOpenFxPicker = onOpenFxPicker,
    onOpenNameManager = onOpenNameManager,
    onTogglePrecedents = onTogglePrecedents,
    onToggleDependents = onToggleDependents,
    onToggleShowFormulas = onToggleShowFormulas,
    onDedup = removeDuplicateRows,
    onTextToCols = onTextToCols,
    onOpenValidation = onOpenValidation,
    onOpenGoalSeek = onOpenGoalSeek,
    onOpenStats = onOpenStats,
    onTogglePageBreakView = onTogglePageBreakView,
    onToggleFormulaBar = onToggleFormulaBar,
    onToggleHeadings = onToggleHeadings,
    onOpenAiCopilot = onOpenAiCopilot,
    onDuplicateSheet = {
        onUpdateWorkbook(true) { wb ->
            wb.copy(sheets = wb.sheets + sheet.copy(id = newUid("sh"), name = "${sheet.name} (2)"), activeSheetIndex = wb.sheets.size)
        }
    },
    onInsertFormulaText = { expr ->
        if (ensureEditable()) {
            formulaState.set(expr)
            commitFormula(expr)
        }
    },
    onSetPrintArea = {
        val nextArea = if (isMultiRange) rangeLabel else "A1:${SpreadsheetUtils.toCellKey(maxOf(selectedRow, 10), maxOf(selectedCol, 4))}"
        mutateActiveSheet(true) { it.copy(pageSetup = it.pageSetup.copy(printArea = nextArea)) }
        onSetPageBreakView(true)
        Toast.makeText(context, "Print area set to $nextArea", Toast.LENGTH_SHORT).show()
    },
    onClearPrintArea = {
        mutateActiveSheet(true) { it.copy(pageSetup = it.pageSetup.copy(printArea = null)) }
        Toast.makeText(context, "Print area cleared", Toast.LENGTH_SHORT).show()
    },
    onToggleManualRowBreak = {
        mutateActiveSheet(true) { ws ->
            val next = ws.pageSetup.manualRowBreaks.toMutableSet()
            if (!next.add(selectedRow)) next.remove(selectedRow)
            ws.copy(pageSetup = ws.pageSetup.copy(manualRowBreaks = next))
        }
        onSetPageBreakView(true)
    },
    onToggleManualColBreak = {
        mutateActiveSheet(true) { ws ->
            val next = ws.pageSetup.manualColBreaks.toMutableSet()
            if (!next.add(selectedCol)) next.remove(selectedCol)
            ws.copy(pageSetup = ws.pageSetup.copy(manualColBreaks = next))
        }
        onSetPageBreakView(true)
    },
    onResetPageBreaks = {
        mutateActiveSheet(true) { it.copy(pageSetup = it.pageSetup.copy(manualRowBreaks = emptySet(), manualColBreaks = emptySet())) }
        Toast.makeText(context, "Manual page breaks reset", Toast.LENGTH_SHORT).show()
    },
    onOpenCustomMargins = onOpenCustomMargins,
    onOpenHeaderFooter = onOpenHeaderFooter,
    onOpenErrorChecker = onOpenErrorChecker,
    onToggleCalcMode = {
        val nextManual = !workbook.manualCalc
        onUpdateWorkbook(false) { it.copy(manualCalc = nextManual) }
        if (!nextManual) onIncrementManualCalcRev()
        Toast.makeText(context, if (nextManual) "Calculation mode: Manual" else "Calculation mode: Automatic", Toast.LENGTH_SHORT).show()
    },
    onGroupRows = {
        val targetRows = (minSelRow.coerceAtLeast(1)..maxSelRow.coerceAtLeast(1)).toSet()
        mutateActiveSheet(true) { it.copy(groupedRows = it.groupedRows + targetRows, collapsedGroups = false) }
        Toast.makeText(context, "Grouped ${targetRows.size} row(s)", Toast.LENGTH_SHORT).show()
    },
    onUngroupRows = {
        mutateActiveSheet(true) { it.copy(groupedRows = emptySet(), collapsedGroups = false) }
        Toast.makeText(context, "Row groups cleared", Toast.LENGTH_SHORT).show()
    },
    onToggleCollapseGroups = {
        mutateActiveSheet(false) { it.copy(collapsedGroups = !it.collapsedGroups) }
    },
    onAutoFitCol = {
        val maxChars = (0 until effectiveRowCount).maxOfOrNull { r ->
            val k = SpreadsheetUtils.toCellKey(r, selectedCol)
            val evalStr = evaluatedMap[k]?.asPlainString().orEmpty()
            evalStr.length
        } ?: 8
        val fitDp = (maxChars * 8.2f + 22f).coerceIn(58f, 280f)
        mutateActiveSheet(true) { it.copy(colWidthsDp = it.colWidthsDp + (selectedCol to fitDp)) }
        Toast.makeText(context, "AutoFit Col ${SpreadsheetUtils.colIndexToName(selectedCol)} (${fitDp.toInt()}dp)", Toast.LENGTH_SHORT).show()
    },
    onCycleSheets = {
        if (workbook.sheets.size > 1) {
            val next = (activeSheetIdx + 1) % workbook.sheets.size
            onUpdateWorkbook(false) { it.copy(activeSheetIndex = next) }
        } else {
            Toast.makeText(context, "Add another sheet tab to arrange", Toast.LENGTH_SHORT).show()
        }
    },
    onRefreshCalc = {
        onIncrementManualCalcRev()
        Toast.makeText(context, "Workbook recalculated", Toast.LENGTH_SHORT).show()
    },
    onOpenPasteSpecial = {
        if (getCopiedCell() != null) onOpenPasteSpecial()
        else Toast.makeText(context, "Copy a cell first", Toast.LENGTH_SHORT).show()
    },
    onPasteMode = { mode ->
        if (ensureEditable()) {
            val src = getCopiedCell()
            if (src == null) Toast.makeText(context, "Copy a cell first", Toast.LENGTH_SHORT).show()
            else {
                mutateActiveSheet(true) { ws -> applySheetPasteMode(ws, mode, src, getCopiedEvaluatedValue(), selectedCellKeys(), minSelRow, minSelCol) }
                Toast.makeText(context, "Pasted ($mode)", Toast.LENGTH_SHORT).show()
            }
        }
    },
    onToggleQuickFormatStrip = onToggleQuickFormatStrip,
    onOpenFlashFill = onOpenFlashFill,
    onOpenAdvancedFilter = onOpenAdvancedFilter,
    onTrimWhitespace = {
        if (ensureEditable()) {
            var trimmedCount = 0
            mutateActiveSheet(true) { ws ->
                val next = ws.cells.mapValues { (k, c) ->
                    val rc = SpreadsheetUtils.parseCellKey(k)
                    if (rc != null && rc.second == selectedCol && !c.rawValue.startsWith("=")) {
                        val cleaned = c.rawValue.trim().replace(Regex("\\s+"), " ")
                        if (cleaned != c.rawValue) trimmedCount++
                        c.copy(rawValue = cleaned)
                    } else c
                }
                ws.copy(cells = next)
            }
            Toast.makeText(context, "Trimmed $trimmedCount cell(s) in Col ${SpreadsheetUtils.colIndexToName(selectedCol)}", Toast.LENGTH_SHORT).show()
        }
    },
    onOpenColumnStats = onOpenColumnStats,
    onInsertCheckbox = {
        if (ensureEditable()) {
            val nextVal = if (activeCell.rawValue == "☑") "☐" else "☑"
            mutateActiveSheet(true) { ws ->
                val next = ws.cells.toMutableMap()
                selectedCellKeys().forEach { k ->
                    val cur = next[k] ?: SheetCell()
                    next[k] = cur.copy(rawValue = nextVal, style = cur.style.copy(align = HorizontalAlign.CENTER))
                }
                ws.copy(cells = next)
            }
            formulaState.set(nextVal)
        }
    },
    onClearMode = { mode ->
        if (ensureEditable()) {
            mutateActiveSheet(true) { ws -> applySheetClearMode(ws, mode, selectedCellKeys()) }
            if (mode == "ALL" || mode == "CONTENTS") formulaState.set("")
        }
    },
    onMergeMode = { mode ->
        if (ensureEditable()) {
            mutateActiveSheet(true) { ws -> applySheetMergeMode(ws, mode, minSelRow, maxSelRow, minSelCol, maxSelCol) }
        }
    },
    onFillRight = {
        if (ensureEditable()) {
            val srcRaw = activeCell.rawValue
            val srcStyle = activeCell.style
            val targetCount = if (maxSelCol > minSelCol) (maxSelCol - minSelCol) else 3
            mutateActiveSheet(true) { ws ->
                val next = ws.cells.toMutableMap()
                for (i in 1..targetCount) {
                    val c = minSelCol + i
                    if (c < ws.colCount) {
                        val k = SpreadsheetUtils.toCellKey(selectedRow, c)
                        next[k] = (next[k] ?: SheetCell()).copy(rawValue = srcRaw, style = srcStyle)
                    }
                }
                ws.copy(cells = next)
            }
            Toast.makeText(context, "Filled $targetCount cell(s) right", Toast.LENGTH_SHORT).show()
        }
    },
    onToggleProtectWorkbook = {
        val nextProt = !workbook.isProtected
        onUpdateWorkbook(true) { it.copy(isProtected = nextProt) }
        Toast.makeText(context, if (nextProt) "Workbook structure locked" else "Workbook structure unlocked", Toast.LENGTH_SHORT).show()
    },
    onAutoFitRow = {
        val maxLines = (0 until sheet.colCount).maxOfOrNull { c ->
            val k = SpreadsheetUtils.toCellKey(selectedRow, c)
            evaluatedMap[k]?.asPlainString()?.lines()?.size ?: 1
        } ?: 1
        val fitH = (maxLines * 22f + 12f).coerceIn(28f, 120f)
        mutateActiveSheet(true) { it.copy(rowHeightsDp = it.rowHeightsDp + (selectedRow to fitH)) }
        Toast.makeText(context, "AutoFit Row ${selectedRow + 1} (${fitH.toInt()}dp)", Toast.LENGTH_SHORT).show()
    },
    onHideCol = {
        if (selectedCol < sheet.colCount) {
            mutateActiveSheet(true) { it.copy(hiddenCols = it.hiddenCols + selectedCol) }
            Toast.makeText(context, "Hidden Col ${SpreadsheetUtils.colIndexToName(selectedCol)}", Toast.LENGTH_SHORT).show()
        }
    }
)

@Composable
private fun SheetsPrimaryDialogsHost(
    tab: OpenTab,
    workbook: SheetWorkbook,
    sheet: Worksheet,
    activeSheetIdx: Int,
    activeKey: String,
    activeCell: SheetCell,
    selectedRow: Int,
    selectedCol: Int,
    minSelRow: Int,
    minSelCol: Int,
    rangeLabel: String,
    evaluatedMap: Map<String, EvalValue>,
    otherOpenExcelTabs: List<OpenTab>,
    externalWorkbooksMap: Map<String, SheetWorkbook>,
    formulaState: FormulaDraftState,
    requestedChartKind: ChartKind,
    copiedCell: SheetCell?,
    copiedEvaluatedValue: String,
    renameWorkbookDraft: String,
    flags: SheetsPrimaryDialogFlags,
    ensureEditable: () -> Boolean,
    selectedCellKeys: () -> List<String>,
    mutateActiveSheet: (Boolean, (Worksheet) -> Worksheet) -> Unit,
    mutateSelectedRangeStyle: ((CellStyle) -> CellStyle) -> Unit,
    commitFormula: (String) -> Unit,
    onUpdateWorkbook: (Boolean, (SheetWorkbook) -> SheetWorkbook) -> Unit,
    onRenameTab: (String) -> Unit,
    onRenameWorkbookDraftChange: (String) -> Unit,
    onDismiss: (SheetPrimaryDialogId) -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val context = LocalContext.current
    if (flags.docProperties) {
        DocumentPropertiesDialog(
            tab = tab,
            liveStatsSummary = "${workbook.sheets.size} worksheet(s) • ${sheet.cells.size} populated cells • ${workbook.namedRanges.size} named range(s)",
            onDismiss = { onDismiss(SheetPrimaryDialogId.DOC_PROPERTIES) }
        )
    }
    if (flags.renameWorkbook) {
        AlertDialog(
            onDismissRequest = { onDismiss(SheetPrimaryDialogId.RENAME_WORKBOOK) },
            title = { Text("Rename Workbook") },
            text = {
                OutlinedTextField(
                    value = renameWorkbookDraft,
                    onValueChange = onRenameWorkbookDraftChange,
                    singleLine = true,
                    label = { Text("Workbook name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameWorkbookDraft.isNotBlank()) onRenameTab(renameWorkbookDraft)
                    onDismiss(SheetPrimaryDialogId.RENAME_WORKBOOK)
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { onDismiss(SheetPrimaryDialogId.RENAME_WORKBOOK) }) { Text("Cancel") } }
        )
    }
    if (flags.fxPicker) {
        FunctionPickerDialog(
            onDismiss = { onDismiss(SheetPrimaryDialogId.FX_PICKER) },
            onInsertFormula = { fnTemplate ->
                formulaState.ensureFormulaMode(activeSheetIdx, activeKey, activeCell.rawValue)
                formulaState.applyUserEdit(fnTemplate)
            }
        )
    }
    if (flags.externalRefPicker) {
        ExternalWorkbookRefPickerDialog(
            otherExcelTabs = otherOpenExcelTabs,
            externalWorkbooksMap = externalWorkbooksMap,
            onDismiss = { onDismiss(SheetPrimaryDialogId.EXTERNAL_REF) },
            onInsertReference = { extRef ->
                formulaState.ensureFormulaMode(activeSheetIdx, activeKey, activeCell.rawValue)
                if (!formulaState.text.trimStart().startsWith("=")) {
                    formulaState.applyUserEdit("=$extRef")
                } else {
                    formulaState.insertRawReference(extRef)
                }
            }
        )
    }
    if (flags.chart) {
        SheetChartDialog(
            sheet = sheet,
            evaluated = evaluatedMap,
            initialKind = requestedChartKind,
            onDismiss = { onDismiss(SheetPrimaryDialogId.CHART) },
            onSaveChart = { chart -> mutateActiveSheet(true) { it.copy(charts = listOf(chart)) } }
        )
    }
    if (flags.color) {
        SheetColorDialog(
            currentTextHex = activeCell.style.textColorHex,
            currentBgHex = activeCell.style.bgColorHex,
            onDismiss = { onDismiss(SheetPrimaryDialogId.COLOR) },
            onApply = { txtHex, bgHex -> mutateSelectedRangeStyle { it.copy(textColorHex = txtHex, bgColorHex = bgHex) } }
        )
    }
    if (flags.condFormat) {
        SheetConditionalFormatDialog(
            activeCol = selectedCol,
            rules = sheet.conditionalRules,
            onDismiss = { onDismiss(SheetPrimaryDialogId.COND_FORMAT) },
            onAddRule = { rule -> mutateActiveSheet(true) { it.copy(conditionalRules = it.conditionalRules + rule) } },
            onDeleteRule = { rid -> mutateActiveSheet(true) { it.copy(conditionalRules = it.conditionalRules.filterNot { r -> r.id == rid }) } }
        )
    }
    if (flags.validation) {
        SheetDataValidationDialog(
            cellKey = activeKey,
            current = activeCell.validation,
            onDismiss = { onDismiss(SheetPrimaryDialogId.VALIDATION) },
            onSave = { rule ->
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    next[activeKey] = (next[activeKey] ?: SheetCell()).copy(validation = rule)
                    ws.copy(cells = next)
                }
            }
        )
    }
    if (flags.validationPicker && activeCell.validation?.allowedValues?.isNotEmpty() == true) {
        SheetValidationPickerDialog(
            cellKey = activeKey,
            options = activeCell.validation.allowedValues,
            onDismiss = { onDismiss(SheetPrimaryDialogId.VALIDATION_PICKER) },
            onSelect = { chosen -> formulaState.set(chosen); commitFormula(chosen) }
        )
    }
    if (flags.find) {
        SheetFindReplaceDialog(
            sheet = sheet,
            onDismiss = { onDismiss(SheetPrimaryDialogId.FIND) },
            onReplaceAll = { find, replace ->
                if (!ensureEditable()) return@SheetFindReplaceDialog
                val regex = Regex(Regex.escape(find), RegexOption.IGNORE_CASE)
                mutateActiveSheet(true) { ws -> ws.copy(cells = ws.cells.mapValues { (_, c) -> c.copy(rawValue = regex.replace(c.rawValue, replace)) }) }
            }
        )
    }
    if (flags.pivot) {
        SheetPivotWizardDialog(
            sheet = sheet,
            evaluated = evaluatedMap,
            onDismiss = { onDismiss(SheetPrimaryDialogId.PIVOT) },
            onCreatePivotSheet = { title, rows, agg, grandTotal ->
                onUpdateWorkbook(true) { wb ->
                    val cells = mutableMapOf<String, SheetCell>()
                    val hdrStyle = CellStyle(bold = true, bgColorHex = "#064E3B", textColorHex = "#ECFDF5")
                    cells["A1"] = SheetCell("Category", hdrStyle)
                    cells["B1"] = SheetCell("Count", hdrStyle)
                    cells["C1"] = SheetCell(agg.label, hdrStyle)
                    rows.forEachIndexed { idx, row ->
                        val rNum = idx + 2
                        cells["A$rNum"] = SheetCell(row.label)
                        cells["B$rNum"] = SheetCell(row.count.toString())
                        cells["C$rNum"] = SheetCell(EvalValue.Num(row.value).asPlainString())
                    }
                    val totalRow = rows.size + 2
                    val totStyle = CellStyle(bold = true, borderStyle = CellBorderStyle.BOTTOM_DOUBLE)
                    cells["A$totalRow"] = SheetCell("Grand Total", totStyle)
                    cells["C$totalRow"] = SheetCell(EvalValue.Num(grandTotal).asPlainString(), totStyle)
                    val newSheet = Worksheet(name = title, cells = cells, frozenRows = 1)
                    wb.copy(sheets = wb.sheets + newSheet, activeSheetIndex = wb.sheets.size)
                }
                Toast.makeText(context, "Created Pivot sheet: $title", Toast.LENGTH_SHORT).show()
            }
        )
    }
    if (flags.flashFill) {
        SheetFlashFillDialog(
            sheet = sheet,
            evaluated = evaluatedMap,
            selectedRow = selectedRow,
            selectedCol = selectedCol,
            onDismiss = { onDismiss(SheetPrimaryDialogId.FLASH_FILL) },
            onApply = { destCol, updates ->
                if (!ensureEditable()) return@SheetFlashFillDialog
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    updates.forEach { (r, v) ->
                        val k = SpreadsheetUtils.toCellKey(r, destCol)
                        next[k] = (next[k] ?: SheetCell()).copy(rawValue = v)
                    }
                    ws.copy(cells = next)
                }
                Toast.makeText(context, "Flash Fill applied to ${updates.size} row(s)", Toast.LENGTH_SHORT).show()
            }
        )
    }
    if (flags.textToCols) {
        SheetTextToColumnsDialog(
            sheet = sheet,
            selectedRow = selectedRow,
            selectedCol = selectedCol,
            onDismiss = { onDismiss(SheetPrimaryDialogId.TEXT_TO_COLS) },
            onApply = { delim, wholeCol, trimSpaces ->
                if (!ensureEditable()) return@SheetTextToColumnsDialog
                var splitCount = 0
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    val targetRows = if (wholeCol) {
                        ws.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it) }
                            .filter { it.second == selectedCol }
                            .map { it.first }
                    } else listOf(selectedRow)
                    targetRows.forEach { r ->
                        val raw = ws.cells[SpreadsheetUtils.toCellKey(r, selectedCol)]?.rawValue.orEmpty()
                        val parts = SheetsDataToolsEngine.splitTextValue(raw, delim, trimSpaces)
                        if (parts.size > 1) {
                            splitCount++
                            parts.forEachIndexed { off, tok ->
                                val c = selectedCol + off
                                if (c < ws.colCount) {
                                    val k = SpreadsheetUtils.toCellKey(r, c)
                                    next[k] = (next[k] ?: SheetCell()).copy(rawValue = tok)
                                }
                            }
                        }
                    }
                    ws.copy(cells = next)
                }
                Toast.makeText(context, "Split $splitCount row(s)", Toast.LENGTH_SHORT).show()
            }
        )
    }
    if (flags.advFilter) {
        SheetAdvancedFilterDialog(
            sheet = sheet,
            evaluated = evaluatedMap,
            selectedCol = selectedCol,
            onDismiss = { onDismiss(SheetPrimaryDialogId.ADV_FILTER) },
            onApply = { rules ->
                mutateActiveSheet(true) { it.copy(advancedFilters = rules) }
                Toast.makeText(context, if (rules.isEmpty()) "Advanced filters cleared" else "Applied ${rules.size} filter rule(s)", Toast.LENGTH_SHORT).show()
            }
        )
    }
    if (flags.columnStats) {
        SheetColumnStatsDialog(
            sheet = sheet,
            evaluated = evaluatedMap,
            selectedCol = selectedCol,
            onDismiss = { onDismiss(SheetPrimaryDialogId.COLUMN_STATS) }
        )
    }
    if (flags.note) {
        SheetCellNoteDialog(
            cellKey = activeKey,
            currentNote = activeCell.note,
            onDismiss = { onDismiss(SheetPrimaryDialogId.NOTE) },
            onSave = { noteText ->
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    next[activeKey] = (next[activeKey] ?: SheetCell()).copy(note = noteText)
                    ws.copy(cells = next)
                }
            }
        )
    }
    if (flags.nameManager) {
        SheetNameManagerDialog(
            namedRanges = workbook.namedRanges,
            suggestedRef = rangeLabel,
            onDismiss = { onDismiss(SheetPrimaryDialogId.NAME_MANAGER) },
            onAddNamedRange = { name, ref -> onUpdateWorkbook(true) { it.copy(namedRanges = it.namedRanges + (name to ref)) } },
            onDeleteNamedRange = { name -> onUpdateWorkbook(true) { it.copy(namedRanges = it.namedRanges - name) } }
        )
    }
    if (flags.goalSeek) {
        SheetGoalSeekDialog(
            workbook = workbook,
            activeSheetIdx = activeSheetIdx,
            defaultTargetCell = activeKey,
            onDismiss = { onDismiss(SheetPrimaryDialogId.GOAL_SEEK) },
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
    if (flags.sparkline) {
        SheetSparklineDialog(
            cellKey = activeKey,
            currentRange = sheet.sparklines[activeKey].orEmpty(),
            onDismiss = { onDismiss(SheetPrimaryDialogId.SPARKLINE) },
            onSave = { rangeStr ->
                mutateActiveSheet(true) { ws ->
                    val next = ws.sparklines.toMutableMap()
                    if (rangeStr == null) next.remove(activeKey) else next[activeKey] = rangeStr
                    ws.copy(sparklines = next)
                }
            }
        )
    }
    if (flags.pasteSpecial && copiedCell != null) {
        SheetPasteSpecialDialog(
            onDismiss = { onDismiss(SheetPrimaryDialogId.PASTE_SPECIAL) },
            onChoose = { mode ->
                if (!ensureEditable()) return@SheetPasteSpecialDialog
                mutateActiveSheet(true) { ws -> applySheetPasteMode(ws, mode, copiedCell, copiedEvaluatedValue, selectedCellKeys(), minSelRow, minSelCol) }
            }
        )
    }
    if (flags.aiCopilot) {
        SheetAiCopilotDialog(
            sheet = sheet,
            evaluated = evaluatedMap,
            activeRange = rangeLabel,
            onInsertFormula = { f ->
                formulaState.ensureFormulaMode(activeSheetIdx, activeKey, activeCell.rawValue)
                formulaState.set(f)
                commitFormula(f)
            },
            onOpenSettings = onOpenAiSettings,
            onDismiss = { onDismiss(SheetPrimaryDialogId.AI_COPILOT) }
        )
    }
    if (flags.aiSettings) {
        AiEngineSettingsDialog(onDismiss = { onDismiss(SheetPrimaryDialogId.AI_SETTINGS) })
    }
}

@Composable
private fun RowScope.SheetsViewTrailingActions(
    desktopDarkPaper: Boolean,
    isPageBreakView: Boolean,
    showGridlines: Boolean,
    showHeadings: Boolean,
    zoomScale: Float,
    onToggleDarkPaper: () -> Unit,
    onSetPageBreakView: (Boolean) -> Unit,
    onToggleGridlines: () -> Unit,
    onToggleHeadings: () -> Unit,
    onCycleZoom: () -> Unit
) {
    val sheetViewAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
    IconButton(onClick = onToggleDarkPaper, modifier = Modifier.testTag("sheets_view_paper_theme_btn")) {
        Icon(
            if (desktopDarkPaper) Icons.Default.LightMode else Icons.Default.DarkMode,
            contentDescription = if (desktopDarkPaper) "Light Paper" else "Dark Paper",
            tint = sheetViewAccent,
            modifier = Modifier.size(18.dp)
        )
    }
    IconButton(onClick = { onSetPageBreakView(false) }, modifier = Modifier.testTag("sheets_view_grid_btn")) {
        Icon(
            Icons.Default.GridOn,
            contentDescription = "Normal Grid View",
            tint = if (!isPageBreakView) sheetViewAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
    IconButton(onClick = { onSetPageBreakView(true) }, modifier = Modifier.testTag("sheets_view_page_break_btn")) {
        Icon(
            Icons.Default.InsertPageBreak,
            contentDescription = "Page Break View",
            tint = if (isPageBreakView) sheetViewAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
    IconButton(onClick = onToggleGridlines, modifier = Modifier.testTag("sheets_view_gridlines_btn")) {
        Icon(
            Icons.Default.BorderAll,
            contentDescription = "Toggle Gridlines",
            tint = if (showGridlines) sheetViewAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
    IconButton(onClick = onToggleHeadings, modifier = Modifier.testTag("sheets_view_headings_btn")) {
        Icon(
            Icons.Default.ViewHeadline,
            contentDescription = "Toggle Row and Column Headings",
            tint = if (showHeadings) sheetViewAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
    TextButton(onClick = onCycleZoom, modifier = Modifier.testTag("sheets_view_zoom_btn")) {
        Text("${(zoomScale * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = sheetViewAccent)
    }
}

@Composable
private fun SheetsSecondaryDialogsHost(
    tab: OpenTab,
    workbook: SheetWorkbook,
    sheet: Worksheet,
    activeSheetIdx: Int,
    selectedCol: Int,
    manualCalcRev: Int,
    desktopDarkPaper: Boolean,
    isPageBreakView: Boolean,
    showFilterDialog: Boolean,
    showRenameSheetDialog: Boolean,
    showExactDesktopMonitor: Boolean,
    showCustomMarginsDialog: Boolean,
    showHeaderFooterDialog: Boolean,
    showErrorCheckerDialog: Boolean,
    onMutateSheet: (Boolean, (Worksheet) -> Worksheet) -> Unit,
    onUpdateWorkbook: (Boolean, (SheetWorkbook) -> SheetWorkbook) -> Unit,
    onSetPageBreakView: (Boolean) -> Unit,
    onJumpToCell: (Int, Int, Int) -> Unit,
    onDismissFilter: () -> Unit,
    onDismissRenameSheet: () -> Unit,
    onDismissMonitor: () -> Unit,
    onDismissMargins: () -> Unit,
    onDismissHeaderFooter: () -> Unit,
    onDismissErrorChecker: () -> Unit
) {
    val context = LocalContext.current
    if (showFilterDialog) {
        var filterInput by remember { mutableStateOf(sheet.filterQuery) }
        AlertDialog(
            onDismissRequest = onDismissFilter,
            title = { Text("AutoFilter Col ${SpreadsheetUtils.colIndexToName(selectedCol)}") },
            text = { OutlinedTextField(value = filterInput, onValueChange = { filterInput = it }, label = { Text("Show rows containing...") }, singleLine = true) },
            confirmButton = {
                Button(onClick = { onMutateSheet(true) { it.copy(filterCol = selectedCol, filterQuery = filterInput) }; onDismissFilter() }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { onMutateSheet(true) { it.copy(filterCol = null, filterQuery = "") }; onDismissFilter() }) { Text("Clear") }
            }
        )
    }

    if (showRenameSheetDialog) {
        var nameInput by remember { mutableStateOf(sheet.name) }
        AlertDialog(
            onDismissRequest = onDismissRenameSheet,
            title = { Text("Worksheet Options") },
            text = { OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Sheet name") }, singleLine = true) },
            confirmButton = {
                Button(onClick = { if (nameInput.isNotBlank()) onMutateSheet(true) { it.copy(name = nameInput.trim()) }; onDismissRenameSheet() }) { Text("Rename") }
            },
            dismissButton = {
                if (workbook.sheets.size > 1) {
                    TextButton(onClick = {
                        onUpdateWorkbook(true) { wb -> wb.copy(sheets = wb.sheets.filterIndexed { i, _ -> i != activeSheetIdx }, activeSheetIndex = (activeSheetIdx - 1).coerceAtLeast(0)) }
                        onDismissRenameSheet()
                    }) { Text("Delete", color = OfficeTokens.DangerRed) }
                }
            }
        )
    }

    if (showExactDesktopMonitor) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = onDismissMonitor,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            ExactDesktopViewer(
                title = tab.fileEntry.title,
                sourceFilePath = tab.fileEntry.path,
                isDirty = tab.isDirty,
                isSpreadsheet = true,
                accentColor = OfficeTokens.SheetGreen,
                sheetWorkbook = workbook,
                initialDarkPaper = desktopDarkPaper,
                initialSinglePage = isPageBreakView,
                onDismiss = onDismissMonitor
            )
        }
    }

    if (showCustomMarginsDialog) {
        SheetCustomMarginsDialog(
            sheet = sheet,
            onDismiss = onDismissMargins,
            onApply = { newSetup ->
                onMutateSheet(true) { it.copy(pageSetup = newSetup) }
                onSetPageBreakView(true)
                Toast.makeText(context, "Page Setup & Margins updated • Page Break View Active", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showHeaderFooterDialog) {
        var hdrDraft by remember(sheet.id) { mutableStateOf(sheet.pageSetup.headerText) }
        var ftrDraft by remember(sheet.id) { mutableStateOf(sheet.pageSetup.footerText) }
        AlertDialog(
            onDismissRequest = onDismissHeaderFooter,
            title = { Text("Sheet Header & Footer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = hdrDraft, onValueChange = { hdrDraft = it }, singleLine = true, label = { Text("Header Text (Printed top)") })
                    OutlinedTextField(value = ftrDraft, onValueChange = { ftrDraft = it }, singleLine = true, label = { Text("Footer Text (Printed bottom)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onMutateSheet(true) { it.copy(pageSetup = it.pageSetup.copy(headerText = hdrDraft, footerText = ftrDraft)) }
                    onDismissHeaderFooter()
                    Toast.makeText(context, "Header & Footer saved", Toast.LENGTH_SHORT).show()
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = onDismissHeaderFooter) { Text("Cancel") } }
        )
    }

    if (showErrorCheckerDialog) {
        val workbookErrors = remember(workbook.sheets, workbook.namedRanges, manualCalcRev) {
            FormulaEngine.findWorkbookErrors(workbook)
        }
        SheetErrorCheckerDialog(
            errors = workbookErrors,
            onJumpToError = { err -> onJumpToCell(err.sheetIndex, err.row, err.col) },
            onDismiss = onDismissErrorChecker
        )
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
    val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant.copy(alpha = 0.65f))
            .border(0.5.dp, sheetAccent.copy(alpha = 0.4f))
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
                    color = sheetAccent
                )
                uniqueVals.forEach { v ->
                    val sel = v in activeSet
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) sheetAccent else colors.surface)
                            .border(0.8.dp, if (sel) sheetAccent else colors.outline.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .clickable { onToggleValue(sCol, v) }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            v,
                            fontSize = 10.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) OfficeTokens.contrastInkOn(sheetAccent) else colors.onSurface,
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onClearCol(sCol) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                IconButton(onClick = { onRemoveSlicer(sCol) }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Remove slicer",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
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
// Dynamic Spilled Arrays, Zoom-Invariant Page Breaks, Fill Handle, Right-Click, Data Bars & Sparklines
@OptIn(ExperimentalFoundationApi::class)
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
    colWidthForDp: (Int) -> Float,
    rowHeightForDp: (Int) -> Float,
    showFormulas: Boolean,
    showHeadings: Boolean,
    pageBreakPlan: SheetPageBreakPlan?,
    hScroll: androidx.compose.foundation.ScrollState,
    isFrozen: Boolean,
    onSelectCell: (row: Int, col: Int) -> Unit,
    onLongPressCell: (row: Int, col: Int) -> Unit,
    onRightClickCell: (row: Int, col: Int) -> Unit,
    onDragRangeStep: (anchorR: Int, anchorC: Int, curR: Int, curC: Int) -> Unit,
    onFillHandleDragEnd: (deltaRows: Int, deltaCols: Int) -> Unit,
    onSelectRow: (rowIndex: Int) -> Unit,
    onLongPressRow: (rowIndex: Int) -> Unit,
    onResizeRow: (rowIndex: Int, deltaPx: Float) -> Unit,
    onResizeRowEnd: () -> Unit = {},
    onAutoFitRow: (rowIndex: Int) -> Unit = {},
    onSweepRowRange: (anchorRow: Int, targetRow: Int, isFinished: Boolean) -> Unit = { _, _, _ -> },
    isFullColSelectionMode: Boolean = false,
    isFullRowSelectionMode: Boolean = false,
    isRowExtendOrigin: Boolean = false,
    onRowExtendDragActive: (Int?) -> Unit = {},
    effectiveRowCount: Int = 200
) {
    val colors = MaterialTheme.colorScheme
    val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
    val rowHaptic = LocalHapticFeedback.current
    val isRowSelected = rowIndex in minSelRow..maxSelRow
    val isRowBreakAfter = pageBreakPlan != null && rowIndex in pageBreakPlan.rowBreakAfter
    val isGroupedRow = rowIndex in sheet.groupedRows
    val baseRowHeightDp = rowHeightForDp(rowIndex)
    val rowHeightDp = remember(rowIndex, sheet.cells, sheet.merges, evaluatedMap, baseRowHeightDp) {
        var maxNeeded = baseRowHeightDp
        for (c in 0 until sheet.colCount) {
            val key = SpreadsheetUtils.toCellKey(rowIndex, c)
            val cell = sheet.cells[key] ?: continue
            if (!cell.style.wrapText) continue
            val merge = sheet.merges.find { it.startRow == rowIndex && it.startCol == c }
            val availW = if (merge != null) {
                (c until (c + merge.colSpan).coerceAtMost(sheet.colCount)).sumOf { colWidthForDp(it).toDouble() }.toFloat()
            } else {
                colWidthForDp(c)
            }
            val displayTxt = evaluatedMap[key]?.let { SpreadsheetUtils.formatValue(it, cell.style) } ?: cell.rawValue
            if (displayTxt.isEmpty()) continue
            val fSp = cell.style.fontSizeSp.coerceIn(8f, 36f)
            val charsPerLine = ((availW - 10f) / (fSp * 0.56f)).toInt().coerceAtLeast(4)
            val lineCount = displayTxt.split('\n').sumOf { part ->
                ((part.length + charsPerLine - 1) / charsPerLine).coerceAtLeast(1)
            }.coerceAtLeast(1)
            val rowSpanDiv = (merge?.rowSpan ?: 1).coerceAtLeast(1)
            val needed = (lineCount * (fSp * 1.32f) + 10f) / rowSpanDiv
            if (needed > maxNeeded) maxNeeded = needed
        }
        maxNeeded.coerceIn(baseRowHeightDp, 240f).dp
    }

    Row(modifier = Modifier.fillMaxWidth().background(if (isFrozen) colors.surfaceVariant.copy(alpha = 0.35f) else Color.Transparent)) {
        if (showHeadings) {
            val isManualRow = pageBreakPlan != null && pageBreakPlan.isManualRowBreak(rowIndex)
            val isPrintBottom = pageBreakPlan != null && rowIndex == pageBreakPlan.printMaxRow
            val isPaperRowEdge = pageBreakPlan != null && rowIndex in pageBreakPlan.paperEdgeRows && rowIndex !in pageBreakPlan.rowBreakAfter
            val rowDensity = LocalDensity.current
            Box(
                modifier = Modifier
                    .width(38.dp).height(rowHeightDp)
                    .background(if (isRowSelected) sheetAccent.copy(alpha = 0.24f) else colors.surfaceVariant.copy(alpha = 0.85f))
                    .border(0.5.dp, colors.outline.copy(alpha = 0.35f))
                    .pointerInput(rowIndex, effectiveRowCount, sheet.rowHeightsDp, sheet.hiddenRows, rowHeightDp) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x
                            val startY = down.position.y
                            var movedEarly = false
                            var releasedEarly = false
                            try {
                                withTimeout(viewConfiguration.longPressTimeoutMillis) {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) {
                                            releasedEarly = true
                                            break
                                        }
                                        if (abs(ch.position.x - startX) > touchSlop || abs(ch.position.y - startY) > touchSlop) {
                                            movedEarly = true
                                            break
                                        }
                                    }
                                }
                            } catch (_: PointerEventTimeoutCancellationException) {
                                // Long-press reached: enter sweep-or-menu mode
                            }
                            if (releasedEarly && !movedEarly) {
                                onSelectRow(rowIndex)
                                return@awaitEachGesture
                            }
                            if (movedEarly) {
                                return@awaitEachGesture
                            }
                            rowHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            var swept = false
                            var currentTarget = rowIndex
                            onSweepRowRange(rowIndex, rowIndex, false)
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                val totalDy = ch.position.y - startY
                                if (swept || abs(totalDy) > touchSlop) {
                                    swept = true
                                    ch.consume()
                                    var targetRow = rowIndex
                                    var rem = totalDy
                                    if (rem > 0f) {
                                        var next = rowIndex + 1
                                        while (next < effectiveRowCount) {
                                            if (next in sheet.hiddenRows) { next++; continue }
                                            val hPx = rowHeightForDp(next) * rowDensity.density
                                            if (rem >= hPx * 0.45f) {
                                                targetRow = next
                                                rem -= hPx
                                                next++
                                            } else break
                                        }
                                    } else if (rem < 0f) {
                                        var prev = rowIndex - 1
                                        while (prev >= 0) {
                                            if (prev in sheet.hiddenRows) { prev--; continue }
                                            val hPx = rowHeightForDp(prev) * rowDensity.density
                                            if (-rem >= hPx * 0.45f) {
                                                targetRow = prev
                                                rem += hPx
                                                prev--
                                            } else break
                                        }
                                    }
                                    currentTarget = targetRow
                                    onSweepRowRange(rowIndex, currentTarget, false)
                                }
                            }
                            if (swept) {
                                onSweepRowRange(rowIndex, currentTarget, true)
                            } else {
                                onSweepRowRange(rowIndex, rowIndex, true)
                                onLongPressRow(rowIndex)
                            }
                        }
                    }
                    .drawWithContent {
                        drawContent()
                        // Subtle bottom divider grip so users never drag row borders blindly
                        drawLine(
                            color = if (isRowSelected) sheetAccent.copy(alpha = 0.85f) else colors.outline.copy(alpha = 0.45f),
                            start = Offset(size.width * 0.22f, size.height - 1.5f),
                            end = Offset(size.width * 0.78f, size.height - 1.5f),
                            strokeWidth = with(rowDensity) { (if (isRowSelected) 2f else 1f).dp.toPx() }
                        )
                        if (isGroupedRow) {
                            drawLine(
                                color = OfficeTokens.DocBlue,
                                start = Offset(3f, 0f),
                                end = Offset(3f, size.height),
                                strokeWidth = with(rowDensity) { 2.5.dp.toPx() }
                            )
                        }
                        if (isManualRow || isPrintBottom) {
                            drawLine(
                                color = Color(0xFF2563EB),
                                start = Offset(0f, size.height - 1.5f),
                                end = Offset(size.width, size.height - 1.5f),
                                strokeWidth = with(rowDensity) { 2.6.dp.toPx() }
                            )
                        } else if (isRowBreakAfter) {
                            drawLine(
                                color = Color(0xFF3B82F6),
                                start = Offset(0f, size.height - 1.5f),
                                end = Offset(size.width, size.height - 1.5f),
                                strokeWidth = with(rowDensity) { 2.2.dp.toPx() },
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                            )
                        } else if (isPaperRowEdge) {
                            drawLine(
                                color = Color(0xFF3B82F6).copy(alpha = 0.55f),
                                start = Offset(0f, size.height - 1.5f),
                                end = Offset(size.width, size.height - 1.5f),
                                strokeWidth = with(rowDensity) { 1.4.dp.toPx() },
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
                            )
                        }
                    }
                    .testTag("row_header_$rowIndex")
            ) {
                Text(
                    "${rowIndex + 1}",
                    fontSize = 11.sp,
                    fontWeight = if (isRowSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isRowSelected) sheetAccent else colors.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
                )
                val showRowWpsExtendHandle = (isFullRowSelectionMode && rowIndex == maxSelRow) || isRowExtendOrigin
                val latestMinSelRow by rememberUpdatedState(minSelRow)
                if (showRowWpsExtendHandle) {
                    // WPS Mobile-style 0ms circular selection-extend handle on the bottom edge of selected rows
                    var accDy by remember(rowIndex) { mutableFloatStateOf(0f) }
                    var dragAnchorRow by remember(rowIndex) { mutableIntStateOf(latestMinSelRow) }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(18.dp)
                            .testTag("row_wps_extend_handle_$rowIndex")
                            .pointerInput(rowIndex, effectiveRowCount, sheet.rowHeightsDp, sheet.hiddenRows) {
                                detectDragGestures(
                                    onDragStart = {
                                        accDy = 0f
                                        dragAnchorRow = latestMinSelRow
                                        onRowExtendDragActive(rowIndex)
                                        rowHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    onDragEnd = {
                                        onRowExtendDragActive(null)
                                        onSweepRowRange(dragAnchorRow, maxSelRow, true)
                                        accDy = 0f
                                    },
                                    onDragCancel = {
                                        onRowExtendDragActive(null)
                                        onSweepRowRange(dragAnchorRow, maxSelRow, true)
                                        accDy = 0f
                                    }
                                ) { change, dragAmount ->
                                    change.consume()
                                    accDy += dragAmount.y
                                    var targetRow = rowIndex
                                    var rem = accDy
                                    if (rem > 0f) {
                                        var next = rowIndex + 1
                                        while (next < effectiveRowCount) {
                                            if (next in sheet.hiddenRows) { next++; continue }
                                            val hPx = rowHeightForDp(next) * rowDensity.density
                                            if (rem >= hPx * 0.4f) {
                                                targetRow = next
                                                rem -= hPx
                                                next++
                                            } else break
                                        }
                                    } else if (rem < 0f) {
                                        var prev = rowIndex - 1
                                        while (prev >= dragAnchorRow) {
                                            if (prev in sheet.hiddenRows) { prev--; continue }
                                            val hPx = rowHeightForDp(prev + 1) * rowDensity.density
                                            if (-rem >= hPx * 0.4f) {
                                                targetRow = prev
                                                rem += hPx
                                                prev--
                                            } else break
                                        }
                                    }
                                    onSweepRowRange(dragAnchorRow, targetRow.coerceIn(dragAnchorRow, effectiveRowCount - 1), false)
                                }
                            },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 1.dp)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(sheetAccent)
                                .border(1.2.dp, Color.White, CircleShape)
                        )
                    }
                } else {
                    // Visible ↕ resize indicator ONLY on single-selected row (never noisy across full column selection)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(12.dp)
                            .testTag("row_resize_handle_$rowIndex")
                            .pointerInput(rowIndex) {
                                detectTapGestures(onDoubleTap = { onAutoFitRow(rowIndex) })
                            }
                            .pointerInput(rowIndex) {
                                detectDragGestures(
                                    onDragEnd = onResizeRowEnd,
                                    onDragCancel = onResizeRowEnd
                                ) { change, dragAmount ->
                                    change.consume()
                                    onResizeRow(rowIndex, dragAmount.y)
                                }
                            },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (rowIndex == selectedRow && !isFullColSelectionMode && rowHeightDp >= 26.dp) {
                            Text(
                                "↕",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = sheetAccent,
                                lineHeight = 8.sp
                            )
                        }
                    }
                }
            }
        }

        if (sheet.frozenCols > 0 && 0 !in sheet.hiddenCols) {
            SpreadsheetCellBox(
                rowIndex = rowIndex, colIndex = 0, colSpan = 1, rowHeightDp = rowHeightDp, colWidthDp = colWidthForDp(0),
                sheet = sheet, evaluatedMap = evaluatedMap, spillOwners = spillOwners,
                precedentCells = precedentCells, dependentCells = dependentCells,
                findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                selectedRow = selectedRow, selectedCol = selectedCol,
                inRange = rowIndex in minSelRow..maxSelRow && 0 in minSelCol..maxSelCol,
                isFillCorner = rowIndex == maxSelRow && 0 == maxSelCol,
                showFormulas = showFormulas, pageBreakPlan = pageBreakPlan,
                onSelectCell = onSelectCell, onLongPressCell = onLongPressCell,
                onRightClickCell = onRightClickCell, onDragRangeStep = onDragRangeStep,
                onFillHandleDragEnd = onFillHandleDragEnd
            )
        }

        Row(modifier = Modifier.horizontalScroll(hScroll)) {
            var c = if (sheet.frozenCols > 0) 1 else 0
            while (c < sheet.colCount) {
                if (c in sheet.hiddenCols) { c++; continue }
                val coveringMerge = sheet.merges.find {
                    rowIndex in it.startRow until (it.startRow + it.rowSpan) &&
                        c in it.startCol until (it.startCol + it.colSpan)
                }
                val span = coveringMerge?.let { (it.startCol + it.colSpan - c).coerceIn(1, sheet.colCount - c) } ?: 1
                val isMergeContinuation = coveringMerge != null && (coveringMerge.startRow != rowIndex || coveringMerge.startCol != c)
                val hideMergeBottomSeam = coveringMerge != null && rowIndex < (coveringMerge.startRow + coveringMerge.rowSpan - 1)
                val spanWidthDp = (c until (c + span)).sumOf { colWidthForDp(it).toDouble() }.toFloat() / span
                SpreadsheetCellBox(
                    rowIndex = rowIndex, colIndex = c, colSpan = span, rowHeightDp = rowHeightDp, colWidthDp = spanWidthDp,
                    sheet = sheet, evaluatedMap = evaluatedMap, spillOwners = spillOwners,
                    precedentCells = precedentCells, dependentCells = dependentCells,
                    findMatchedCells = findMatchedCells, activeFindCellKey = activeFindCellKey,
                    selectedRow = selectedRow, selectedCol = selectedCol,
                    inRange = rowIndex in minSelRow..maxSelRow && c in minSelCol..maxSelCol,
                    isFillCorner = rowIndex == maxSelRow && c == maxSelCol,
                    showFormulas = showFormulas, pageBreakPlan = pageBreakPlan,
                    mergeAnchorRow = coveringMerge?.startRow ?: rowIndex,
                    mergeAnchorCol = coveringMerge?.startCol ?: c,
                    isMergeContinuation = isMergeContinuation,
                    hideMergeBottomSeam = hideMergeBottomSeam,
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
    pageBreakPlan: SheetPageBreakPlan?,
    mergeAnchorRow: Int = rowIndex,
    mergeAnchorCol: Int = colIndex,
    isMergeContinuation: Boolean = false,
    hideMergeBottomSeam: Boolean = false,
    onSelectCell: (row: Int, col: Int) -> Unit,
    onLongPressCell: (row: Int, col: Int) -> Unit,
    onRightClickCell: (row: Int, col: Int) -> Unit,
    onDragRangeStep: (anchorR: Int, anchorC: Int, curR: Int, curC: Int) -> Unit,
    onFillHandleDragEnd: (deltaRows: Int, deltaCols: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
    val dangerAccent = rememberAdaptiveAccent(OfficeTokens.DangerRed)
    val docBlueAccent = rememberAdaptiveAccent(OfficeTokens.DocBlue)
    val isDark = colors.background.luminance() < 0.5f
    val key = SpreadsheetUtils.toCellKey(rowIndex, colIndex)
    val anchorKey = if (isMergeContinuation) SpreadsheetUtils.toCellKey(mergeAnchorRow, mergeAnchorCol) else key
    val cell = sheet.cells[key]
    val styleCell = if (isMergeContinuation) sheet.cells[anchorKey] ?: cell else cell
    val evalVal = if (isMergeContinuation) EvalValue.Empty else (evaluatedMap[key] ?: EvalValue.Empty)
    val isSpilledChild = key in spillOwners
    val style = styleCell?.style ?: CellStyle()
    val isSelected = (rowIndex == selectedRow && colIndex == selectedCol) ||
        (isMergeContinuation && mergeAnchorRow == selectedRow && mergeAnchorCol == selectedCol)
    val isPrecedent = key in precedentCells
    val isDependent = key in dependentCells
    val isActiveFindMatch = key == activeFindCellKey
    val isFindMatch = key in findMatchedCells
    val sparkSpec = sheet.sparklines[key]

    val insidePrintArea = pageBreakPlan == null ||
        (rowIndex in pageBreakPlan.printMinRow..pageBreakPlan.printMaxRow && colIndex in pageBreakPlan.printMinCol..pageBreakPlan.printMaxCol)

    val condVisual = remember(sheet.conditionalRules, rowIndex, colIndex, evalVal, evaluatedMap) {
        if (evalVal !is EvalValue.Empty) FormulaEngine.evaluateConditionalVisual(sheet, rowIndex, colIndex, evalVal, evaluatedMap) else null
    }
    val baseBg = OfficeTokens.parseHexColor(condVisual?.fillHex ?: style.bgColorHex, Color.Transparent)
    val cellBg = when {
        isActiveFindMatch -> OfficeTokens.SlideOrange.copy(alpha = 0.36f)
        isFindMatch -> OfficeTokens.FolderAmber.copy(alpha = 0.28f)
        baseBg != Color.Transparent -> baseBg
        inRange && !isSelected -> sheetAccent.copy(alpha = 0.14f)
        isPrecedent -> OfficeTokens.AccentCyan.copy(alpha = 0.14f)
        isDependent -> OfficeTokens.SlideOrange.copy(alpha = 0.14f)
        isSpilledChild -> OfficeTokens.AccentCyan.copy(alpha = 0.08f)
        pageBreakPlan != null && !insidePrintArea -> if (isDark) Color.Black.copy(alpha = 0.44f) else Color(0xFF64748B).copy(alpha = 0.24f)
        else -> Color.Transparent
    }
    // Contrast-safe ink adaptation so imported Excel fills & black-font cells are ALWAYS readable in light & dark modes
    val rawInkHex = condVisual?.textHex ?: style.textColorHex
    val parsedInk = OfficeTokens.parseHexColor(rawInkHex, Color.Unspecified)
    val defaultInk = when {
        evalVal is EvalValue.Err -> dangerAccent
        baseBg != Color.Transparent && baseBg.luminance() > 0.55f -> Color(0xFF0F172A)
        baseBg != Color.Transparent && baseBg.luminance() <= 0.55f -> Color(0xFFF8FAFC)
        else -> colors.onSurface
    }
    val ink = when {
        parsedInk == Color.Unspecified -> defaultInk
        baseBg == Color.Transparent && isDark && parsedInk.luminance() < 0.14f -> colors.onSurface
        baseBg == Color.Transparent && !isDark && parsedInk.luminance() > 0.90f -> colors.onSurface
        else -> parsedInk
    }.let {
        if (pageBreakPlan != null && !insidePrintArea) it.copy(alpha = 0.45f) else it
    }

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
        isSelected -> sheetAccent
        isFindMatch -> OfficeTokens.FolderAmber
        isPrecedent -> OfficeTokens.AccentCyan
        isDependent -> OfficeTokens.SlideOrange
        isSpilledChild -> OfficeTokens.AccentCyan.copy(alpha = 0.55f)
        style.borderStyle in listOf(CellBorderStyle.ALL, CellBorderStyle.THICK_BOX) -> colors.onSurface.copy(alpha = 0.7f)
        sheet.showGridlines -> colors.outline.copy(alpha = 0.32f)
        else -> Color.Transparent
    }
    val hasExplicitSideBorders = style.borderTop.isNotBlank() || style.borderRight.isNotBlank() ||
        style.borderBottom.isNotBlank() || style.borderLeft.isNotBlank()

    fun parseGridSideBorder(spec: String): Triple<Float, Color, String>? {
        if (spec.isBlank()) return null
        val parts = spec.trim().split(Regex("\\s+"))
        val stName = parts.firstOrNull().orEmpty().lowercase()
        if (stName.isEmpty() || stName == "none") return null
        val rawCol = OfficeTokens.parseHexColor(parts.getOrNull(1), Color.Unspecified)
        val col = when {
            rawCol == Color.Unspecified -> colors.onSurface.copy(alpha = 0.78f)
            baseBg == Color.Transparent && isDark && rawCol.luminance() < 0.14f -> colors.onSurface.copy(alpha = 0.82f)
            else -> rawCol
        }
        val wDp = when (stName) {
            "hair" -> 0.7f
            "thin", "dashed", "dotted", "dashdot", "dashdotdot" -> 1.1f
            "medium", "mediumdashed", "mediumdashdot", "mediumdashdotdot", "slantdashdot" -> 2.0f
            "thick" -> 2.8f
            "double" -> 1.0f
            else -> 1.1f
        }
        return Triple(wDp, col, stName)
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
            .let {
                if (borderWidth > 0.dp && !isMergeContinuation && !hideMergeBottomSeam) it.border(borderWidth, borderColor)
                else it
            }
            .drawBehind {
                if (borderWidth > 0.dp && (isMergeContinuation || hideMergeBottomSeam)) {
                    val bw = borderWidth.toPx()
                    val half = bw / 2f
                    // Left & Right borders always
                    drawLine(borderColor, Offset(half, 0f), Offset(half, size.height), strokeWidth = bw)
                    drawLine(borderColor, Offset(size.width - half, 0f), Offset(size.width - half, size.height), strokeWidth = bw)
                    if (!isMergeContinuation) {
                        drawLine(borderColor, Offset(0f, half), Offset(size.width, half), strokeWidth = bw)
                    }
                    if (!hideMergeBottomSeam) {
                        drawLine(borderColor, Offset(0f, size.height - half), Offset(size.width, size.height - half), strokeWidth = bw)
                    }
                }
                if (hasExplicitSideBorders) {
                    fun drawSide(spec: String, isHoriz: Boolean, edgeEnd: Boolean) {
                        val parsed = parseGridSideBorder(spec) ?: return
                        val (wDp, bCol, stName) = parsed
                        val sw = wDp.dp.toPx()
                        val effect = when {
                            "dotted" in stName -> PathEffect.dashPathEffect(floatArrayOf(2f, 3f))
                            "dash" in stName -> PathEffect.dashPathEffect(floatArrayOf(7f, 4f))
                            else -> null
                        }
                        if (stName == "double") {
                            val o1 = 1.5f
                            val o2 = 5.0f
                            if (isHoriz) {
                                val yA = if (edgeEnd) size.height - o1 else o1
                                val yB = if (edgeEnd) size.height - o2 else o2
                                drawLine(bCol, Offset(0f, yA), Offset(size.width, yA), strokeWidth = 1.4f)
                                drawLine(bCol, Offset(0f, yB), Offset(size.width, yB), strokeWidth = 1.4f)
                            } else {
                                val xA = if (edgeEnd) size.width - o1 else o1
                                val xB = if (edgeEnd) size.width - o2 else o2
                                drawLine(bCol, Offset(xA, 0f), Offset(xA, size.height), strokeWidth = 1.4f)
                                drawLine(bCol, Offset(xB, 0f), Offset(xB, size.height), strokeWidth = 1.4f)
                            }
                        } else {
                            val half = sw / 2f
                            if (isHoriz) {
                                val y = if (edgeEnd) size.height - half else half
                                drawLine(bCol, Offset(0f, y), Offset(size.width, y), strokeWidth = sw, pathEffect = effect)
                            } else {
                                val x = if (edgeEnd) size.width - half else half
                                drawLine(bCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = sw, pathEffect = effect)
                            }
                        }
                    }
                    if (!isMergeContinuation && style.borderTop.isNotBlank()) drawSide(style.borderTop, isHoriz = true, edgeEnd = false)
                    if (!hideMergeBottomSeam && style.borderBottom.isNotBlank()) drawSide(style.borderBottom, isHoriz = true, edgeEnd = true)
                    if (style.borderLeft.isNotBlank()) drawSide(style.borderLeft, isHoriz = false, edgeEnd = false)
                    if (style.borderRight.isNotBlank()) drawSide(style.borderRight, isHoriz = false, edgeEnd = true)
                }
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
                // Accounting double bottom border for Total cells (only if explicit borderBottom didn't already draw double)
                if (style.borderStyle == CellBorderStyle.BOTTOM_DOUBLE && style.borderBottom.isBlank() && !hideMergeBottomSeam) {
                    val y1 = size.height - 2f
                    val y2 = size.height - 6f
                    drawLine(OfficeTokens.SheetGreen, Offset(0f, y1), Offset(size.width, y1), strokeWidth = 1.6f)
                    drawLine(OfficeTokens.SheetGreen, Offset(0f, y2), Offset(size.width, y2), strokeWidth = 1.6f)
                }
            }
            .drawWithContent {
                drawContent()
                // Desktop-Excel-grade Page Break Preview lines drawn ON TOP of cell borders with crisp dp thickness
                if (pageBreakPlan != null) {
                    val solidW = with(density) { 2.8.dp.toPx() }
                    val dashW = with(density) { 2.2.dp.toPx() }
                    val dash = PathEffect.dashPathEffect(floatArrayOf(with(density) { 7.dp.toPx() }, with(density) { 5.dp.toPx() }))
                    val autoBlue = if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
                    val manualBlue = if (isDark) Color(0xFF3B82F6) else Color(0xFF1D4ED8)
                    val endCol = colIndex + colSpan - 1

                    if (!insidePrintArea) {
                        // Subtle Excel-style slate veil across unprintable cells outside Print Area
                        drawRect(if (isDark) Color(0x52020617) else Color(0x2E475569))
                    }
                    if (endCol in pageBreakPlan.colBreakAfter) {
                        val isMan = pageBreakPlan.isManualColBreak(endCol)
                        drawLine(
                            color = if (isMan) manualBlue else autoBlue,
                            start = Offset(size.width - solidW / 2f, 0f),
                            end = Offset(size.width - solidW / 2f, size.height),
                            strokeWidth = if (isMan) solidW else dashW,
                            pathEffect = if (isMan) null else dash
                        )
                    }
                    if (rowIndex in pageBreakPlan.rowBreakAfter && colIndex in pageBreakPlan.printMinCol..pageBreakPlan.printMaxCol) {
                        val isMan = pageBreakPlan.isManualRowBreak(rowIndex)
                        drawLine(
                            color = if (isMan) manualBlue else autoBlue,
                            start = Offset(0f, size.height - solidW / 2f),
                            end = Offset(size.width, size.height - solidW / 2f),
                            strokeWidth = if (isMan) solidW else dashW,
                            pathEffect = if (isMan) null else dash
                        )
                    }
                    if (pageBreakPlan.isPrintAreaEdgeTop(rowIndex, colIndex)) {
                        drawLine(manualBlue, Offset(0f, solidW / 2f), Offset(size.width, solidW / 2f), strokeWidth = solidW)
                    }
                    if (pageBreakPlan.isPrintAreaEdgeBottom(rowIndex, colIndex)) {
                        drawLine(manualBlue, Offset(0f, size.height - solidW / 2f), Offset(size.width, size.height - solidW / 2f), strokeWidth = solidW)
                    }
                    if (pageBreakPlan.isPrintAreaEdgeLeft(rowIndex, colIndex)) {
                        drawLine(manualBlue, Offset(solidW / 2f, 0f), Offset(solidW / 2f, size.height), strokeWidth = solidW)
                    }
                    if (pageBreakPlan.isPrintAreaEdgeRight(rowIndex, endCol)) {
                        drawLine(manualBlue, Offset(size.width - solidW / 2f, 0f), Offset(size.width - solidW / 2f, size.height), strokeWidth = solidW)
                    }
                }
            }
            .onRightClick { onRightClickCell(mergeAnchorRow, mergeAnchorCol) }
            .combinedClickable(
                onClick = { onSelectCell(mergeAnchorRow, mergeAnchorCol) },
                onLongClick = { onLongPressCell(mergeAnchorRow, mergeAnchorCol) }
            )
            .padding(
                start = (5 + style.indent * 8).dp,
                end = 5.dp,
                top = 2.dp,
                bottom = 2.dp
            ),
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
            val cellFontFamily = when {
                evalVal is EvalValue.Num || showFormulas -> JetBrainsMonoFamily
                style.fontFamily.contains("Times", true) || style.fontFamily.contains("Cambria", true) ||
                    style.fontFamily.contains("Georgia", true) || style.fontFamily.contains("Caladea", true) ||
                    style.fontFamily.contains("Tinos", true) || style.fontFamily.contains("Serif", true) ->
                    OfficeTokens.resolveFontFamily("Merriweather")
                style.fontFamily.contains("Mono", true) || style.fontFamily.contains("Consolas", true) ||
                    style.fontFamily.contains("Courier", true) -> JetBrainsMonoFamily
                else -> MaterialTheme.typography.bodyMedium.fontFamily
            }
            val effectiveFontSp = if (style.shrinkToFit && !style.wrapText && display.isNotEmpty()) {
                val estW = display.length * style.fontSizeSp * 0.56f
                val availW = (colWidthDp * colSpan - 12f).coerceAtLeast(24f)
                if (estW > availW) (style.fontSizeSp * (availW / estW)).coerceAtLeast(7.5f) else style.fontSizeSp
            } else style.fontSizeSp
            Text(
                text = display,
                color = ink,
                fontSize = effectiveFontSp.sp,
                fontFamily = cellFontFamily,
                fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
                maxLines = if (style.wrapText) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (style.textRotationDeg != 0f) Modifier.rotate(style.textRotationDeg) else Modifier
            )
        }

        // Page watermarks ("Page 1", "Page 2"...) are now centered across each page tile by SheetsPageBreakOverlay

        if (!cell?.note.isNullOrBlank()) {
            Box(modifier = Modifier.align(Alignment.TopEnd).size(6.dp).background(OfficeTokens.SlideOrange))
        }

        // Desktop-style Corner Fill / Range Handle with generous 30dp invisible grab target and crisp cross dot
        if (isFillCorner) {
            var dragAccX by remember(rowIndex, colIndex) { mutableFloatStateOf(0f) }
            var dragAccY by remember(rowIndex, colIndex) { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 4.dp)
                    .size(30.dp)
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
                    },
                contentAlignment = Alignment.BottomEnd
            ) {
                Box(
                    modifier = Modifier
                        .padding(end = 5.dp, bottom = 3.dp)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(OfficeTokens.SheetGreen)
                        .border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Drag to fill or extend range",
                        tint = Color.White,
                        modifier = Modifier.size(8.dp)
                    )
                }
            }
        }
    }
}

// Compact keyboard-attached bottom Formula Bar with thumb-zone AI Copilot & quick Clear cell button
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
    showKeyboardButton: Boolean = true,
    isRibbonOpen: Boolean = false,
    onOpenRibbonTabs: () -> Unit = {},
    showImeFormatToggle: Boolean = false,
    isImeFormatOpen: Boolean = false,
    onToggleImeFormat: () -> Unit = {},
    onTapCellRefChip: () -> Unit,
    onOpenFxPicker: () -> Unit,
    onOpenAiCopilot: () -> Unit,
    onClearCell: () -> Unit,
    onCommit: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
    val draftText = formulaState.text
    val cursorPos = formulaState.cursor
    val isFormulaActive = formulaState.isFormulaMode
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val hasPendingEdit = isFormulaActive || (formulaState.isDirtyByUser && draftText != activeCellOriginalRaw)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant.copy(alpha = 0.86f))
            .border(0.5.dp, if (isFormulaActive) OfficeTokens.AccentCyan.copy(alpha = 0.65f) else colors.outline.copy(alpha = 0.35f))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(
            onClick = onOpenRibbonTabs,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (isRibbonOpen) sheetAccent.copy(alpha = 0.20f) else Color.Transparent)
                .then(
                    if (isRibbonOpen) Modifier.border(0.8.dp, sheetAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    else Modifier
                )
                .testTag("sheets_ime_ribbon_btn")
        ) {
            Icon(
                imageVector = Icons.Default.DashboardCustomize,
                contentDescription = if (isRibbonOpen) "Close Ribbon Tabs" else "Open Ribbon Tabs",
                tint = if (isRibbonOpen) sheetAccent else colors.onSurface.copy(alpha = 0.88f),
                modifier = Modifier.size(19.dp)
            )
        }

        if (showImeFormatToggle) {
            IconButton(
                onClick = onToggleImeFormat,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isImeFormatOpen) sheetAccent.copy(alpha = 0.20f) else Color.Transparent)
                    .testTag("sheets_ime_fmt_toggle_btn")
            ) {
                Text(
                    text = "Aa",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isImeFormatOpen) sheetAccent else colors.onSurface.copy(alpha = 0.88f)
                )
            }
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(7.dp))
                .background(Color.Transparent)
                .border(
                    width = 0.8.dp,
                    color = if (rangeSelecting || isFormulaActive) OfficeTokens.AccentCyan.copy(alpha = 0.65f) else sheetAccent.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(7.dp)
                )
                .clickable(onClick = onTapCellRefChip)
                .padding(horizontal = 7.dp, vertical = 4.dp)
        ) {
            Text(
                text = rangeLabel + if (hasListValidation && !isFormulaActive) " ▾" else "",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                fontFamily = JetBrainsMonoFamily,
                color = if (rangeSelecting || isFormulaActive) OfficeTokens.AccentCyan else sheetAccent
            )
        }

        IconButton(onClick = onOpenAiCopilot, modifier = Modifier.testTag("sheets_bottom_ai_btn")) {
            Icon(Icons.Default.AutoAwesome, contentDescription = "AI Copilot", tint = sheetAccent, modifier = Modifier.size(18.dp))
        }

        IconButton(onClick = onOpenFxPicker, modifier = Modifier.testTag("sheets_fx_button")) {
            Text("fx", fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, color = sheetAccent, fontSize = 15.sp)
        }

        val safeCursor = cursorPos.coerceIn(0, draftText.length)
        val tfValue = TextFieldValue(text = draftText, selection = TextRange(safeCursor))
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface.copy(alpha = 0.85f))
                .border(0.8.dp, if (isFormulaActive) OfficeTokens.AccentCyan.copy(alpha = 0.7f) else colors.outline.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                .padding(start = 8.dp, end = if (draftText.isNotEmpty() && !isProtected) 0.dp else 8.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f).padding(vertical = 4.dp)) {
                BasicTextField(
                    value = tfValue,
                    onValueChange = { next ->
                        val nextText = next.text
                        if (nextText.trimStart().startsWith("=")) {
                            formulaState.ensureFormulaMode(activeSheetIdx, activeCellKey, activeCellOriginalRaw)
                        } else if (formulaState.isFormulaMode && nextText.isEmpty()) {
                            // Leave formula mode cleanly while keeping dirty=true so Backspace never resurrects old formula!
                            formulaState.isFormulaMode = false
                            formulaState.clearPointAnchor()
                        }
                        if (nextText != formulaState.text) {
                            formulaState.applyUserEdit(nextText, next.selection.end)
                        } else {
                            formulaState.cursor = next.selection.end
                        }
                    },
                    readOnly = isProtected,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onCommit(formulaState.text) }),
                    cursorBrush = SolidColor(sheetAccent),
                    textStyle = TextStyle(color = colors.onSurface, fontFamily = JetBrainsMonoFamily, fontSize = 12.5.sp),
                    decorationBox = { inner ->
                        if (draftText.isEmpty()) Text("Value or =FORMULA(...)", color = colors.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 11.5.sp)
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("sheets_formula_input")
                )
            }
            if (draftText.isNotEmpty() && !isProtected) {
                IconButton(
                    onClick = onClearCell,
                    modifier = Modifier.testTag("sheets_clear_formula_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Clear cell or formula",
                        tint = colors.onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Show OK tick mark whenever there are pending edits; otherwise show Keyboard toggle (if enabled in Settings)
        when {
            hasPendingEdit && !isProtected -> {
                IconButton(
                    onClick = { onCommit(formulaState.text) },
                    modifier = Modifier.testTag("sheets_commit_formula_btn")
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Apply Formula", tint = sheetAccent, modifier = Modifier.size(20.dp))
                }
            }
            showKeyboardButton && !isProtected -> {
                IconButton(
                    onClick = {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    },
                    modifier = Modifier.testTag("sheets_open_keyboard_btn")
                ) {
                    Icon(Icons.Default.Keyboard, contentDescription = "Open Keyboard to edit cell", tint = sheetAccent, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
