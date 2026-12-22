package shree.office.officesuite

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import shree.office.model.RibbonDockPosition
import shree.office.model.SheetWorkbook
import shree.office.model.SuiteRibbonConfig
import shree.office.engine.PrintEngine
import shree.office.ui.components.WsAiFloatingFab
import shree.office.ui.components.twoFingerPinchZoom
import kotlin.math.roundToInt

// Stable state-holder bridge isolating Sheets workspace composables from OfficeSuiteApp.kt so cell taps recompose only affected grid/bar subtrees.
@Stable
internal class WsSheetsHostBridge(
    val context: Context,
    val clipboardManager: ClipboardManager,
    initialKeyboard: SoftwareKeyboardController?,
    initialFocusManager: FocusManager,
    initialPalette: WsPalette,
    initialExcelRibbonConfig: SuiteRibbonConfig,
    initialRibbonDockPosition: RibbonDockPosition,
    initialVisibleSheetsTabs: List<WsSheetsRibbonTab>,
    initialWorkbook: SheetWorkbook,
    val onUpdateWorkbookAction: (SheetWorkbook) -> Unit,
    val onToggleRibbonDock: () -> Unit,
    val onOpenBackstageRecent: () -> Unit,
    val onOpenPrintPreview: () -> Unit,
    val onOpenLinkDialog: (String?) -> Unit,
    val onOpenCommentDialog: (String) -> Unit,
    val onOpenTextBoxDialog: () -> Unit,
    val onOpenHeaderFooterDialog: () -> Unit,
    val onOpenPageSetupDialog: () -> Unit,
    val onOpenFunctionPicker: () -> Unit,
    val onOpenNameManager: () -> Unit,
    val onOpenErrorCheckDialog: () -> Unit,
    val onOpenEvaluateDialog: () -> Unit,
    val onOpenFindDialog: (Boolean) -> Unit,
    val onOpenGoToDialog: () -> Unit,
    val onOpenAdvFilterDialog: () -> Unit,
    val onOpenTextToColsDialog: () -> Unit,
    val onOpenValidationDialog: () -> Unit,
    val onOpenGoalSeekDialog: () -> Unit,
    val onOpenRowHeightDialog: () -> Unit,
    val onOpenColWidthDialog: () -> Unit,
    val onOpenRenameSheetDialog: (Int) -> Unit,
    val onOpenFormatCellsDialog: (Int, Int) -> Unit,
    val onOpenAiCopilot: () -> Unit,
    val onPickPicture: () -> Unit,
    val onImportFile: () -> Unit,
    val onShare: () -> Unit,
    val onToast: (String) -> Unit
) {
    // Host-synchronized UI services & theme props
    var keyboard by mutableStateOf(initialKeyboard)
    var focusManager by mutableStateOf(initialFocusManager)
    var palette by mutableStateOf(initialPalette)
    var excelRibbonConfig by mutableStateOf(initialExcelRibbonConfig)
    var ribbonDockPosition by mutableStateOf(initialRibbonDockPosition)
    var visibleSheetsTabs by mutableStateOf(initialVisibleSheetsTabs)
    var isImeOpen by mutableStateOf(false)

    // Ribbon chrome & toolbar state
    var ribbonPinned by mutableStateOf(true)
    var transientRibbonOpen by mutableStateOf(false)
    var sheetsTab by mutableStateOf(WsSheetsRibbonTab.HOME)

    // Workbook & active sheet data state
    var workbook by mutableStateOf(initialWorkbook)
    var lastPushedWorkbook: SheetWorkbook? = null
    val sheets: SnapshotStateList<WsSheetData> = mutableStateListOf<WsSheetData>().apply {
        addAll(initialWorkbook.sheets.map { it.toWsSheetData(initialWorkbook.namedRanges) }.ifEmpty { listOf(WsSheetData("s1", "Sheet1")) })
    }
    var activeSheetIndex by mutableIntStateOf(
        initialWorkbook.activeSheetIndex.coerceIn(0, (sheets.size - 1).coerceAtLeast(0))
    )
    val currentSheet: WsSheetData
        get() = sheets.getOrElse(activeSheetIndex) { sheets.first() }

    // Active cell & range selection state
    var selectedRow by mutableIntStateOf(0)
    var selectedCol by mutableIntStateOf(0)
    val selectedKey: String
        get() = wsCellKey(selectedRow, selectedCol)
    val selectedStyle: WsCellStyle
        get() = currentSheet.styles[selectedKey] ?: WsCellStyle()
    val selectedFullRow: Int?
        get() = selectedRowRange?.first
    val selectedFullCol: Int?
        get() = selectedColRange?.first
    var selectedRowRange by mutableStateOf<IntRange?>(null)
    var selectedColRange by mutableStateOf<IntRange?>(null)
    var selectedCellRange by mutableStateOf<WsCellRange?>(null)
    var selectAll by mutableStateOf(false)
    var isInlineEditing by mutableStateOf(false)
    var isFormulaBarFocused by mutableStateOf(false)
    var isSheetContextMenuOpen by mutableStateOf(false)
    var formulaText by mutableStateOf(currentSheet.cells[selectedKey].orEmpty())

    // Incremental DAG formula evaluation state updated strictly on sheet content changes
    val incrementalEvaluator = WsIncrementalFormulaEvaluator()
    var evaluatedValues by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    // Internal clipboard & format painter state
    var clipboardVal by mutableStateOf("")
    var clipboardComputed by mutableStateOf("")
    var clipboardStyle by mutableStateOf<WsCellStyle?>(null)
    var sheetFormatPainterStyle by mutableStateOf<WsCellStyle?>(null)
    val lastInsertRowCounts: SnapshotStateMap<String, Int> = mutableStateMapOf()
    val lastInsertColCounts: SnapshotStateMap<String, Int> = mutableStateMapOf()

    // Grid view, draw & audit overlay state
    var activeDrawTool by mutableStateOf(WsDrawTool.SELECT)
    var viewMode by mutableStateOf(WsSheetViewMode.NORMAL)
    var zoomPercent by mutableIntStateOf(100)
    var showFormulas by mutableStateOf(false)
    val pageSetup: WsPageSetup
        get() = currentSheet.pageSetup
    var tracePrecedents by mutableStateOf<Set<String>>(emptySet())
    var traceDependents by mutableStateOf<Set<String>>(emptySet())
    var escDismissSignal by mutableIntStateOf(0)
    var customStatusMsg by mutableStateOf<String?>(null)

    init {
        // Evaluate initial workbook formulas once without triggering extra passes
        recomputeEvaluated(workbook)
    }

    // Computes live selection math summary dynamically for the bottom status bar
    val liveSelectionStatus: String
        get() = customStatusMsg ?: currentSheet.computeSelectionStatus(
            selectedRow = selectedRow,
            selectedCol = selectedCol,
            selectedFullRow = selectedFullRow,
            selectedFullCol = selectedFullCol,
            selectAll = selectAll,
            evaluated = evaluatedValues,
            selectedRowRange = selectedRowRange,
            selectedColRange = selectedColRange,
            selectedCellRange = selectedCellRange
        )

    // Re-evaluates active sheet formulas only when workbook data or active sheet changes
    fun recomputeEvaluated(sourceWb: SheetWorkbook = workbook.updateFromWsSheets(sheets.toList(), activeSheetIndex)) {
        val active = currentSheet
        evaluatedValues = incrementalEvaluator.evaluate(
            workbook = sourceWb,
            sheetIndex = activeSheetIndex,
            cells = active.cells,
            namedRanges = active.namedRanges
        )
    }

    // Applies external workbook updates (such as Undo/Redo) while skipping self-pushed echoes
    fun syncFromExternalWorkbook(nextWb: SheetWorkbook) {
        workbook = nextWb
        if (nextWb === lastPushedWorkbook) return
        val mapped = nextWb.sheets.map { it.toWsSheetData(nextWb.namedRanges) }
        if (mapped.isNotEmpty() && mapped != sheets.toList()) {
            sheets.clear()
            sheets.addAll(mapped)
            activeSheetIndex = nextWb.activeSheetIndex.coerceIn(0, sheets.lastIndex)
            formulaText = sheets[activeSheetIndex].cells[wsCellKey(selectedRow, selectedCol)].orEmpty()
            isInlineEditing = false
            selectedCellRange = null
            recomputeEvaluated(nextWb)
        }
    }

    // Mutates workbook state, refreshes evaluated values, and notifies persistent tab storage
    fun pushWorkbook() {
        val nextWb = workbook.updateFromWsSheets(sheets.toList(), activeSheetIndex)
        lastPushedWorkbook = nextWb
        workbook = nextWb
        recomputeEvaluated(nextWb)
        onUpdateWorkbookAction(nextWb)
    }

    // Applies an immutable transform to the active worksheet and commits to workbook history
    fun mutateSheet(transform: (WsSheetData) -> WsSheetData) {
        val next = transform(sheets[activeSheetIndex])
        sheets[activeSheetIndex] = next
        pushWorkbook()
    }

    // Applies a page setup mutation cleanly to the active worksheet
    fun mutatePageSetup(transform: (WsPageSetup) -> WsPageSetup) {
        mutateSheet { s -> s.copy(pageSetup = transform(s.pageSetup)) }
    }

    // Blocks cell/structure edits when active worksheet protection is enabled
    fun guardEditable(): Boolean {
        if (currentSheet.isProtected) {
            onToast("Sheet is protected — unprotect in Review tab to edit")
            return false
        }
        return true
    }

    // Commits pending formula/inline edit into the worksheet if valid and changed
    fun commitPendingCell(row: Int = selectedRow, col: Int = selectedCol) {
        val key = wsCellKey(row, col)
        val latest = currentSheet
        val existing = latest.cells[key].orEmpty()
        if (formulaText != existing && latest.isProtected) {
            formulaText = existing
            isInlineEditing = false
            onToast("Sheet is protected — unprotect in Review tab to edit")
            return
        }
        val rule = latest.validations[key]
        if (rule?.type == "NUMBER" && formulaText.isNotBlank()) {
            val v = formulaText.toDoubleOrNull()
            if (v == null || (rule.minVal != null && v < rule.minVal) || (rule.maxVal != null && v > rule.maxVal)) {
                onToast("Invalid value (allowed ${rule.minVal ?: "-∞"}..${rule.maxVal ?: "∞"})")
                return
            }
        }
        if (formulaText != existing) {
            mutateSheet { s ->
                val map = s.cells.toMutableMap()
                if (formulaText.isEmpty()) map.remove(key) else map[key] = formulaText
                s.copy(cells = map)
            }
        }
        isInlineEditing = false
    }

    // Selects target cell immediately with pending edit commit & optional Format Painter apply
    fun selectCell(r: Int, c: Int) {
        if (r != selectedRow || c != selectedCol) {
            commitPendingCell(selectedRow, selectedCol)
        }
        val latest = currentSheet
        val maxR = (latest.effectiveRowCount() - 1).coerceAtLeast(0)
        val maxC = (latest.effectiveColCount() - 1).coerceAtLeast(0)
        val nextR = r.coerceIn(0, maxR)
        val nextC = c.coerceIn(0, maxC)
        selectedRow = nextR
        selectedCol = nextC
        selectedRowRange = null
        selectedColRange = null
        selectedCellRange = null
        selectAll = false
        customStatusMsg = null
        val targetKey = wsCellKey(nextR, nextC)
        val paintStyle = sheetFormatPainterStyle
        if (paintStyle != null && !latest.isProtected) {
            mutateSheet { s -> s.copy(styles = s.styles + (targetKey to paintStyle)) }
            sheetFormatPainterStyle = null
            onToast("Applied format to $targetKey")
        }
        formulaText = currentSheet.cells[targetKey].orEmpty()
    }

    // Reverts active edit, dismisses contextual menus, and clears selections
    fun performEscKey() {
        escDismissSignal++
        if (isInlineEditing || isFormulaBarFocused || formulaText != currentSheet.cells[selectedKey].orEmpty()) {
            formulaText = currentSheet.cells[selectedKey].orEmpty()
            isInlineEditing = false
        }
        selectedRowRange = null
        selectedColRange = null
        selectedCellRange = null
        selectAll = false
        sheetFormatPainterStyle = null
        isFormulaBarFocused = false
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    // Commits current cell and advances selection rightward across columns
    fun performTabKey() {
        val keepInlineEdit = isInlineEditing
        escDismissSignal++
        commitPendingCell()
        val maxC = (currentSheet.effectiveColCount() - 1).coerceAtLeast(0)
        val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
        val (nextR, nextC) = if (selectedCol < maxC) {
            selectedRow to (selectedCol + 1)
        } else {
            (selectedRow + 1).coerceAtMost(maxR) to 0
        }
        selectCell(nextR, nextC)
        if (keepInlineEdit && !currentSheet.isProtected) {
            isInlineEditing = true
        }
    }

    // Commits pending cell input and advances selection down one row
    fun performEnterKey() {
        val keepInlineEdit = isInlineEditing
        escDismissSignal++
        commitPendingCell()
        val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
        val nextR = (selectedRow + 1).coerceAtMost(maxR)
        selectCell(nextR, selectedCol)
        if (keepInlineEdit && !currentSheet.isProtected) {
            isInlineEditing = true
        }
    }

    // Copies rectangular range values to internal & Android clipboards
    fun copyCellRangeToClipboard(rng: WsCellRange) {
        val n = rng.normalized()
        val originKey = wsCellKey(n.startRow, n.startCol)
        clipboardVal = currentSheet.cells[originKey].orEmpty()
        clipboardComputed = evaluatedValues[originKey] ?: clipboardVal
        clipboardStyle = currentSheet.styles[originKey]
        val tsv = buildString {
            for (r in n.startRow..n.endRow) {
                if (r > n.startRow) append('\n')
                for (c in n.startCol..n.endCol) {
                    if (c > n.startCol) append('\t')
                    val k = wsCellKey(r, c)
                    append(evaluatedValues[k] ?: currentSheet.cells[k].orEmpty())
                }
            }
        }
        clipboardManager.setText(AnnotatedString(tsv))
        onToast("Copied ${n.formatRef()}")
    }

    // Copies populated cells from a full row into internal & Android clipboards
    fun copyRowToClipboard(rowIdx: Int) {
        val maxCol = (currentSheet.cells.keys.mapNotNull { wsParseCellKey(it) }
            .filter { it.first == rowIdx }.maxOfOrNull { it.second } ?: 0).coerceAtMost(25)
        val firstPopCol = (0..maxCol).firstOrNull { !currentSheet.cells[wsCellKey(rowIdx, it)].isNullOrBlank() } ?: 0
        val seedKey = wsCellKey(rowIdx, firstPopCol)
        clipboardVal = currentSheet.cells[seedKey].orEmpty()
        clipboardComputed = evaluatedValues[seedKey] ?: clipboardVal
        clipboardStyle = currentSheet.styles[seedKey]
        val tsv = (0..maxCol).joinToString("\t") { cc ->
            val k = wsCellKey(rowIdx, cc)
            evaluatedValues[k] ?: currentSheet.cells[k].orEmpty()
        }
        clipboardManager.setText(AnnotatedString(tsv))
        onToast("Copied Row ${rowIdx + 1}")
    }

    // Copies populated cells from a full column into internal & Android clipboards
    fun copyColToClipboard(colIdx: Int) {
        val maxRow = (currentSheet.cells.keys.mapNotNull { wsParseCellKey(it) }
            .filter { it.second == colIdx }.maxOfOrNull { it.first } ?: 0).coerceAtMost(60)
        val firstPopRow = (0..maxRow).firstOrNull { !currentSheet.cells[wsCellKey(it, colIdx)].isNullOrBlank() } ?: 0
        val seedKey = wsCellKey(firstPopRow, colIdx)
        clipboardVal = currentSheet.cells[seedKey].orEmpty()
        clipboardComputed = evaluatedValues[seedKey] ?: clipboardVal
        clipboardStyle = currentSheet.styles[seedKey]
        val tsv = (0..maxRow).joinToString("\n") { rr ->
            val k = wsCellKey(rr, colIdx)
            evaluatedValues[k] ?: currentSheet.cells[k].orEmpty()
        }
        clipboardManager.setText(AnnotatedString(tsv))
        onToast("Copied Column ${wsColLetter(colIdx)}")
    }

    // Inserts auto-detected formula helper expression into selected cell
    fun insertFormulaHelper(rawFn: String) {
        val isAuto = rawFn.startsWith("AUTO_")
        val fn = rawFn.removePrefix("AUTO_")
        val expr = if (isAuto) {
            val range = currentSheet.autoDetectRange(selectedRow, selectedCol, evaluatedValues)
            "=$fn($range)"
        } else {
            when (fn) {
                "SUM", "AVERAGE", "COUNT", "MIN", "MAX", "MEDIAN", "STDEV", "UNIQUE" -> {
                    val range = currentSheet.autoDetectRange(selectedRow, selectedCol, evaluatedValues)
                    "=$fn($range)"
                }
                "IF" -> "=IF(A1>0, \"Yes\", \"No\")"
                "PMT" -> "=PMT(0.08/12, 12, -10000)"
                "TODAY" -> "=TODAY()"
                "NOW" -> "=NOW()"
                else -> "=$fn()"
            }
        }
        formulaText = expr
        if (isAuto || fn in setOf("TODAY", "NOW", "SUM", "AVERAGE", "COUNT", "MIN", "MAX")) {
            commitPendingCell()
            onToast("Applied $expr")
        } else {
            isInlineEditing = true
        }
    }

    // Setter helpers preserving clean sub-pane call sites
    val onSetRibbonPinned: (Boolean) -> Unit = { ribbonPinned = it }
    val onSetTransientRibbonOpen: (Boolean) -> Unit = { transientRibbonOpen = it }
    val onSetSheetsTab: (WsSheetsRibbonTab) -> Unit = { sheetsTab = it }
    val onSetActiveSheetIndex: (Int) -> Unit = { activeSheetIndex = it }
    val onSetSelectedRow: (Int) -> Unit = { selectedRow = it }
    val onSetSelectedCol: (Int) -> Unit = { selectedCol = it }
    val onSetSelectedRowRange: (IntRange?) -> Unit = { selectedRowRange = it }
    val onSetSelectedColRange: (IntRange?) -> Unit = { selectedColRange = it }
    val onSetSelectedCellRange: (WsCellRange?) -> Unit = { selectedCellRange = it }
    val onSetSelectAll: (Boolean) -> Unit = { selectAll = it }
    val onSetIsInlineEditing: (Boolean) -> Unit = { isInlineEditing = it }
    val onSetIsFormulaBarFocused: (Boolean) -> Unit = { isFormulaBarFocused = it }
    val onSetIsSheetContextMenuOpen: (Boolean) -> Unit = { isSheetContextMenuOpen = it }
    val onSetFormulaText: (String) -> Unit = { formulaText = it }
    val onSetClipboard: (String, String, WsCellStyle?) -> Unit = { valStr, computedStr, st ->
        clipboardVal = valStr
        clipboardComputed = computedStr
        clipboardStyle = st
    }
    val onSetSheetFormatPainterStyle: (WsCellStyle?) -> Unit = { sheetFormatPainterStyle = it }
    val onSetActiveDrawTool: (WsDrawTool) -> Unit = { activeDrawTool = it }
    val onSetViewMode: (WsSheetViewMode) -> Unit = { viewMode = it }
    val onSetZoomPercent: (Int) -> Unit = { zoomPercent = it }
    val onSetShowFormulas: (Boolean) -> Unit = { showFormulas = it }
    val onSetTracePrecedents: (Set<String>) -> Unit = { tracePrecedents = it }
    val onSetTraceDependents: (Set<String>) -> Unit = { traceDependents = it }
    val onSetCustomStatusMsg: (String?) -> Unit = { customStatusMsg = it }
    val onPushWorkbook: () -> Unit = ::pushWorkbook
    val onGuardEditable: () -> Boolean = ::guardEditable
    val onCommitPendingCell: () -> Unit = { commitPendingCell() }
    val onSelectCell: (Int, Int) -> Unit = ::selectCell
    val onPerformEscKey: () -> Unit = ::performEscKey
    val onPerformTabKey: () -> Unit = ::performTabKey
    val onPerformEnterKey: () -> Unit = ::performEnterKey
    val onCopyCellRangeToClipboard: (WsCellRange) -> Unit = ::copyCellRangeToClipboard
    val onCopyRowToClipboard: (Int) -> Unit = ::copyRowToClipboard
    val onCopyColToClipboard: (Int) -> Unit = ::copyColToClipboard
    val onInsertFormulaHelper: (String) -> Unit = ::insertFormulaHelper
}

@Composable
internal fun WsSheetsWorkspacePane(
    bridge: WsSheetsHostBridge,
    modifier: Modifier = Modifier
) {
    val baseDensity = LocalDensity.current
    val sheetsRibbonScale = (bridge.zoomPercent / 100f).coerceIn(0.76f, 1.28f)
    val scaledSheetsDensity = remember(baseDensity, sheetsRibbonScale) {
        Density(baseDensity.density * sheetsRibbonScale, baseDensity.fontScale)
    }
    val isBottomDocked = bridge.ribbonDockPosition == RibbonDockPosition.BOTTOM

    Column(modifier = modifier) {
        // Unified pinch-zoom region scaling ribbon & grid together while keeping tabs/QAT/status bar fixed
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .twoFingerPinchZoom { factor ->
                    bridge.onSetZoomPercent((bridge.zoomPercent * factor).roundToInt().coerceIn(50, 200))
                }
        ) {
            if (!isBottomDocked) {
                WsSheetsRibbonChrome(
                    bridge = bridge,
                    scaledDensity = scaledSheetsDensity,
                    isBottomDocked = false
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                WsSheetsGridSection(bridge = bridge, modifier = Modifier.fillMaxSize())

                WsAiFloatingFab(
                    accent = bridge.palette.themeAccent,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 14.dp),
                    onClick = bridge.onOpenAiCopilot
                )
                if (!bridge.ribbonPinned && bridge.transientRibbonOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.08f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { bridge.onSetTransientRibbonOpen(false) }
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = bridge.transientRibbonOpen,
                        enter = fadeIn() + slideInVertically { if (isBottomDocked) it / 4 else -it / 4 },
                        exit = fadeOut() + slideOutVertically { if (isBottomDocked) it / 4 else -it / 4 },
                        modifier = Modifier.align(if (isBottomDocked) Alignment.BottomCenter else Alignment.TopCenter)
                    ) {
                        CompositionLocalProvider(LocalDensity provides scaledSheetsDensity) {
                            WsSheetsRibbonSection(bridge = bridge)
                        }
                    }
                }
            }

            if (isBottomDocked) {
                WsSheetsRibbonChrome(
                    bridge = bridge,
                    scaledDensity = scaledSheetsDensity,
                    isBottomDocked = true
                )
            }
        }

        WsSheetsSelectionBarSection(bridge = bridge)
        WsSheetsBottomBarSection(bridge = bridge)
    }
}

@Composable
private fun WsSheetsRibbonChrome(
    bridge: WsSheetsHostBridge,
    scaledDensity: Density,
    isBottomDocked: Boolean
) {
    val sheetsTabsWithFile = remember(bridge.visibleSheetsTabs) {
        listOf(WsSheetsRibbonTab.FILE) + bridge.visibleSheetsTabs
    }
    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        if (isBottomDocked && bridge.ribbonPinned) {
            WsSheetsRibbonSection(bridge = bridge)
        }
        WsRibbonTabStrip(
            tabs = sheetsTabsWithFile.map { it.label },
            selectedIndex = sheetsTabsWithFile.indexOf(bridge.sheetsTab).coerceAtLeast(0),
            isPinned = bridge.ribbonPinned,
            isOverlayOpen = bridge.transientRibbonOpen,
            onTogglePin = {
                bridge.onSetRibbonPinned(!bridge.ribbonPinned)
                bridge.onSetTransientRibbonOpen(false)
            },
            onToggleDock = bridge.onToggleRibbonDock,
            isBottomDocked = isBottomDocked,
            onFileClick = {
                bridge.onSetTransientRibbonOpen(false)
                bridge.onCommitPendingCell()
                bridge.onOpenBackstageRecent()
            },
            onSelectTab = { idx ->
                val chosen = sheetsTabsWithFile.getOrElse(idx) { WsSheetsRibbonTab.HOME }
                if (!bridge.ribbonPinned) {
                    if (bridge.transientRibbonOpen && bridge.sheetsTab == chosen) {
                        bridge.onSetTransientRibbonOpen(false)
                    } else {
                        bridge.onSetSheetsTab(chosen)
                        bridge.onSetTransientRibbonOpen(true)
                    }
                } else {
                    bridge.onSetSheetsTab(chosen)
                }
                if (chosen != WsSheetsRibbonTab.DRAW) bridge.onSetActiveDrawTool(WsDrawTool.SELECT)
            }
        )
        if (!isBottomDocked && bridge.ribbonPinned) {
            WsSheetsRibbonSection(bridge = bridge)
        }
    }
}

@Composable
private fun WsSheetsRibbonSection(bridge: WsSheetsHostBridge) {
    // Derive active sheet and style cleanly so moving between similarly styled cells skips ribbon recomposition
    val currentSheet by remember(bridge) { derivedStateOf { bridge.currentSheet } }
    val activeStyle by remember(bridge) { derivedStateOf { bridge.selectedStyle } }
    val sheets = bridge.sheets

    AnimatedContent(
        targetState = bridge.sheetsTab,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "ws_sheets_ribbon_switch"
    ) { currentRibbon ->
        WsSheetsRibbon(
            tab = currentRibbon,
            ribbonConfig = bridge.excelRibbonConfig,
            activeStyle = activeStyle,
            activeDrawTool = bridge.activeDrawTool,
            pageSetup = bridge.pageSetup,
            showGridlines = currentSheet.showGridlines,
            showHeadings = currentSheet.showHeadings,
            showFormulas = bridge.showFormulas,
            hasFilter = currentSheet.hasFilter,
            isProtected = currentSheet.isProtected,
            formatPainterActive = bridge.sheetFormatPainterStyle != null,
            namedRanges = currentSheet.namedRanges,
            onPasteMode = { mode ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { s ->
                    val nextCells = s.cells.toMutableMap()
                    val nextStyles = s.styles.toMutableMap()
                    when (mode) {
                        "ALL" -> {
                            if (bridge.clipboardVal.isEmpty()) nextCells.remove(bridge.selectedKey) else nextCells[bridge.selectedKey] = bridge.clipboardVal
                            bridge.clipboardStyle?.let { nextStyles[bridge.selectedKey] = it }
                        }
                        "VALUES" -> {
                            if (bridge.clipboardComputed.isEmpty()) nextCells.remove(bridge.selectedKey) else nextCells[bridge.selectedKey] = bridge.clipboardComputed
                        }
                        "FORMULAS" -> {
                            if (bridge.clipboardVal.isEmpty()) nextCells.remove(bridge.selectedKey) else nextCells[bridge.selectedKey] = bridge.clipboardVal
                        }
                        "FORMAT" -> {
                            bridge.clipboardStyle?.let { nextStyles[bridge.selectedKey] = it }
                        }
                    }
                    s.copy(cells = nextCells, styles = nextStyles)
                }
                bridge.onSetFormulaText(sheets[bridge.activeSheetIndex].cells[bridge.selectedKey].orEmpty())
                bridge.onToast("Pasted ($mode)")
            },
            onCut = {
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                val raw = currentSheet.cells[bridge.selectedKey].orEmpty()
                bridge.onSetClipboard(raw, bridge.evaluatedValues[bridge.selectedKey] ?: raw, currentSheet.styles[bridge.selectedKey])
                bridge.mutateSheet { it.copy(cells = it.cells - bridge.selectedKey) }
                bridge.onSetFormulaText("")
            },
            onCopy = {
                val rng = bridge.selectedCellRange?.takeUnless { it.isSingleCell }
                if (rng != null) {
                    bridge.onCopyCellRangeToClipboard(rng)
                } else {
                    val raw = currentSheet.cells[bridge.selectedKey].orEmpty()
                    val comp = bridge.evaluatedValues[bridge.selectedKey] ?: raw
                    bridge.onSetClipboard(raw, comp, currentSheet.styles[bridge.selectedKey])
                    bridge.clipboardManager.setText(AnnotatedString(comp))
                    bridge.onToast("Copied ${bridge.selectedKey}")
                }
            },
            onToggleFormatPainter = {
                if (bridge.sheetFormatPainterStyle != null) {
                    bridge.onSetSheetFormatPainterStyle(null)
                    bridge.onToast("Format Painter canceled")
                } else {
                    bridge.onSetSheetFormatPainterStyle(currentSheet.styles[bridge.selectedKey] ?: WsCellStyle())
                    bridge.onToast("Format Painter ready — tap a cell to apply")
                }
            },
            onUpdateStyle = { transform ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { s ->
                    val next = s.styles.toMutableMap()
                    val cellRange = bridge.selectedCellRange
                    val rowRange = bridge.selectedRowRange
                    val colRange = bridge.selectedColRange
                    val targets = when {
                        bridge.selectAll -> {
                            val maxR = minOf(maxOf(s.effectiveRowCount(), 45), 80)
                            val maxC = minOf(maxOf(s.effectiveColCount(), 16), 26)
                            buildSet {
                                addAll(s.cells.keys)
                                addAll(s.styles.keys)
                                for (rr in 0 until maxR) {
                                    for (cc in 0 until maxC) add(wsCellKey(rr, cc))
                                }
                            }
                        }
                        cellRange != null -> cellRange.cellKeys()
                        rowRange != null -> {
                            val maxC = maxOf(s.effectiveColCount(), 16)
                            buildSet {
                                for (rr in rowRange) {
                                    for (cc in 0 until maxC) add(wsCellKey(rr, cc))
                                }
                                s.cells.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.forEach(::add)
                                s.styles.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.forEach(::add)
                            }
                        }
                        colRange != null -> {
                            val maxR = maxOf(s.effectiveRowCount(), 45)
                            buildSet {
                                for (cc in colRange) {
                                    for (rr in 0 until maxR) add(wsCellKey(rr, cc))
                                }
                                s.cells.keys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.forEach(::add)
                                s.styles.keys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.forEach(::add)
                            }
                        }
                        else -> setOf(bridge.selectedKey)
                    }
                    targets.forEach { key ->
                        val cur = next[key] ?: WsCellStyle()
                        next[key] = cur.transform()
                    }
                    s.copy(styles = next)
                }
            },
            onMergeAction = { act ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                val maxC = (currentSheet.effectiveColCount() - 1).coerceAtLeast(0)
                val normRange = bridge.selectedCellRange?.normalized()?.takeUnless { it.isSingleCell }
                bridge.mutateSheet { s ->
                    when {
                        act == "UNMERGE" -> {
                            if (normRange != null) {
                                s.copy(merged = s.merged.filterNot { m ->
                                    m.startRow <= normRange.endRow && m.endRow >= normRange.startRow &&
                                        m.startCol <= normRange.endCol && m.endCol >= normRange.startCol
                                })
                            } else {
                                s.copy(merged = s.merged.filterNot { it.contains(bridge.selectedRow, bridge.selectedCol) })
                            }
                        }
                        normRange != null -> s.mergeCellRange(normRange, centerAlign = act == "MERGE_CENTER")
                        act == "MERGE_CENTER" || act == "MERGE_ACROSS" -> {
                            val region = WsMergedRegion(bridge.selectedRow, bridge.selectedCol, bridge.selectedRow, (bridge.selectedCol + 1).coerceAtMost(maxC))
                            val st = s.styles.toMutableMap()
                            val cur = st[bridge.selectedKey] ?: WsCellStyle()
                            st[bridge.selectedKey] = if (act == "MERGE_CENTER") cur.copy(hAlign = WsHAlign.CENTER) else cur
                            s.copy(merged = s.merged.filterNot { it.contains(bridge.selectedRow, bridge.selectedCol) } + region, styles = st)
                        }
                        act == "MERGE_BLOCK" -> {
                            val region = WsMergedRegion(bridge.selectedRow, bridge.selectedCol, (bridge.selectedRow + 1).coerceAtMost(maxR), (bridge.selectedCol + 1).coerceAtMost(maxC))
                            s.copy(merged = s.merged.filterNot { it.contains(bridge.selectedRow, bridge.selectedCol) } + region)
                        }
                        else -> s.copy(merged = s.merged.filterNot { it.contains(bridge.selectedRow, bridge.selectedCol) })
                    }
                }
                bridge.onToast(if (act == "UNMERGE") "Unmerged" else "Cells merged")
            },
            onInsertFunction = { if (bridge.onGuardEditable()) bridge.onInsertFormulaHelper(it) },
            onCondRule = { ruleType ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { s ->
                    if (ruleType == null) s.copy(condRules = emptyList())
                    else s.copy(condRules = s.condRules + WsCondRule(ruleType, colIndex = -1, threshold = 100.0))
                }
                bridge.onToast(if (ruleType == null) "Conditional rules cleared" else "Applied ${ruleType.label}")
            },
            onFormatTable = { hBg, hFg, sBg ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { it.applyFormattedTable(hBg, hFg, sBg) }
                bridge.onToast("Formatted as Table")
            },
            onInsertAction = { act ->
                when {
                    act == "PIVOT" -> {
                        val labelCol = (bridge.selectedCol - 1).coerceAtLeast(0)
                        val pivot = currentSheet.buildPivotSheet("Pivot_${sheets.size}", labelCol, bridge.selectedCol, bridge.evaluatedValues)
                        sheets.add(pivot)
                        bridge.onSetActiveSheetIndex(sheets.lastIndex)
                        bridge.onPushWorkbook()
                        bridge.onToast("Created Pivot sheet")
                    }
                    act == "TABLE" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        bridge.mutateSheet { it.applyFormattedTable(Color(0xFF107C41), Color.White, Color(0xFFE6F4EA)) }
                        bridge.onToast("Table formatted with filter")
                    }
                    act == "PICTURE_PICK" -> if (bridge.onGuardEditable()) bridge.onPickPicture()
                    act.startsWith("SHAPE:") -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val kind = act.removePrefix("SHAPE:")
                        bridge.mutateSheet { it.copy(shapes = it.shapes + WsFloatingShape("sh_${System.currentTimeMillis()}", kind, kind)) }
                        bridge.onToast("Inserted $kind")
                    }
                    act == "SLICER" -> {
                        bridge.mutateSheet { it.copy(slicerColumn = if (it.slicerColumn == bridge.selectedCol) null else bridge.selectedCol) }
                        bridge.onToast(if (currentSheet.slicerColumn == bridge.selectedCol) "Slicer removed" else "Slicer added for Col ${wsColLetter(bridge.selectedCol)}")
                    }
                    act == "SPARKLINE" -> {
                        val pts = (0 until bridge.selectedCol).mapNotNull { cc ->
                            (bridge.evaluatedValues[wsCellKey(bridge.selectedRow, cc)] ?: currentSheet.cells[wsCellKey(bridge.selectedRow, cc)])?.toFloatOrNull()
                        }.ifEmpty { listOf(10f, 25f, 18f, 32f, 28f, 45f) }
                        bridge.mutateSheet { it.copy(sparklines = it.sparklines + (bridge.selectedKey to pts)) }
                        bridge.onToast("Sparkline added in ${bridge.selectedKey}")
                    }
                    act == "CTRL_BUTTON" || act == "CTRL_SLIDER" || act == "CTRL_SPIN" -> {
                        val kind = act.removePrefix("CTRL_")
                        bridge.mutateSheet { it.copy(formControls = it.formControls + WsFormControl("fc_${System.currentTimeMillis()}", kind, bridge.selectedKey, "$kind → ${bridge.selectedKey}")) }
                        bridge.onToast("$kind linked to ${bridge.selectedKey}")
                    }
                    act == "CHECKBOX" -> {
                        bridge.mutateSheet { s ->
                            val togglingOff = bridge.selectedKey in s.checkboxes
                            val nextChecks = if (togglingOff) s.checkboxes - bridge.selectedKey else s.checkboxes + bridge.selectedKey
                            val nextCells = if (!togglingOff && s.cells[bridge.selectedKey].isNullOrBlank()) s.cells + (bridge.selectedKey to "FALSE") else s.cells
                            s.copy(checkboxes = nextChecks, cells = nextCells)
                        }
                    }
                    act == "LINK" -> bridge.onOpenLinkDialog(null)
                    act == "COMMENT" -> bridge.onOpenCommentDialog(bridge.selectedKey)
                    act == "TEXTBOX" -> bridge.onOpenTextBoxDialog()
                    act == "HEADER_FOOTER" -> bridge.onOpenHeaderFooterDialog()
                    act == "EQUATION" -> {
                        bridge.onSetFormulaText("=SQRT(A1^2+B1^2)")
                        bridge.onSetIsInlineEditing(true)
                    }
                }
            },
            onInsertChart = { cType ->
                val chart = currentSheet.buildChartFromColumn(cType, bridge.selectedCol, bridge.evaluatedValues)
                bridge.mutateSheet { it.copy(charts = it.charts + chart) }
                bridge.onToast("${cType.label} chart created")
            },
            onInsertSymbol = { sym ->
                bridge.onSetFormulaText(bridge.formulaText + sym)
                bridge.onCommitPendingCell()
                bridge.onToast("Inserted $sym")
            },
            onSelectDrawTool = bridge.onSetActiveDrawTool,
            onUpdatePageSetup = { transform -> bridge.mutatePageSetup(transform) },
            onOpenPageSetupDialog = bridge.onOpenPageSetupDialog,
            onOpenPrintPreview = { bridge.onCommitPendingCell(); bridge.onOpenPrintPreview() },
            onPageBreakOp = { op ->
                when (op) {
                    "INSERT" -> { bridge.mutatePageSetup { it.copy(pageBreaks = it.pageBreaks + bridge.selectedRow) }; bridge.onSetViewMode(WsSheetViewMode.PAGE_BREAK); bridge.onToast("Page break at row ${bridge.selectedRow + 1}") }
                    "REMOVE" -> { bridge.mutatePageSetup { it.copy(pageBreaks = it.pageBreaks - bridge.selectedRow, colPageBreaks = it.colPageBreaks - bridge.selectedCol) }; bridge.onToast("Break removed") }
                    "RESET" -> { bridge.mutatePageSetup { it.copy(pageBreaks = emptySet(), colPageBreaks = emptySet()) }; bridge.onToast("All breaks reset") }
                }
            },
            onPrintAreaOp = { set ->
                val area = bridge.selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef()
                    ?: bridge.selectedRowRange?.let { "A${it.first + 1}:${wsColLetter((currentSheet.effectiveColCount() - 1).coerceAtLeast(0))}${it.last + 1}" }
                    ?: bridge.selectedColRange?.let { "${wsColLetter(it.first)}1:${wsColLetter(it.last)}${currentSheet.effectiveRowCount()}" }
                    ?: "A1:${bridge.selectedKey}"
                bridge.mutatePageSetup { it.copy(printArea = if (set) area else null) }
                bridge.onToast(if (set) "Print Area: $area" else "Print Area cleared")
            },
            onToggleGridlines = { bridge.mutateSheet { it.copy(showGridlines = !it.showGridlines) } },
            onToggleHeadings = { bridge.mutateSheet { it.copy(showHeadings = !it.showHeadings) } },
            onToggleShowFormulas = {
                val next = !bridge.showFormulas
                bridge.onSetShowFormulas(next)
                bridge.onToast(if (next) "Showing formulas" else "Showing values")
            },
            onFormulaAction = { act ->
                when {
                    act == "PICK_FUNCTION" -> bridge.onOpenFunctionPicker()
                    act == "NAME_MANAGER" -> bridge.onOpenNameManager()
                    act.startsWith("USE_NAME:") -> {
                        val n = act.removePrefix("USE_NAME:")
                        bridge.onSetFormulaText(if (bridge.formulaText.isEmpty()) "=$n" else "${bridge.formulaText}$n")
                        bridge.onSetIsInlineEditing(true)
                    }
                    act == "CREATE_FROM_HEADERS" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val added = mutableMapOf<String, String>()
                        val colLimit = currentSheet.effectiveColCount()
                        for (c in 0 until colLimit) {
                            val h = currentSheet.cells[wsCellKey(0, c)]?.trim()?.replace(" ", "_")
                            if (!h.isNullOrBlank() && h.first().isLetter()) {
                                added[h] = "${wsColLetter(c)}2:${wsColLetter(c)}20"
                            }
                        }
                        bridge.mutateSheet { it.copy(namedRanges = it.namedRanges + added) }
                        bridge.onToast("Created ${added.size} named range(s)")
                    }
                    act == "TRACE_PREC" -> {
                        val precs = wsExtractPrecedents(currentSheet.cells[bridge.selectedKey].orEmpty())
                        bridge.onSetTracePrecedents(precs)
                        bridge.onToast(if (precs.isEmpty()) "No precedents for ${bridge.selectedKey}" else "Tracing ${precs.size} precedent(s)")
                    }
                    act == "TRACE_DEP" -> {
                        val deps = currentSheet.findDependents(bridge.selectedKey)
                        bridge.onSetTraceDependents(deps)
                        bridge.onToast(if (deps.isEmpty()) "No dependents for ${bridge.selectedKey}" else "Tracing ${deps.size} dependent(s)")
                    }
                    act == "CLEAR_TRACE" -> {
                        bridge.onSetTracePrecedents(emptySet())
                        bridge.onSetTraceDependents(emptySet())
                        bridge.onToast("Trace highlights cleared")
                    }
                    act == "CHECK_ERRORS" -> bridge.onOpenErrorCheckDialog()
                    act == "EVALUATE" -> bridge.onOpenEvaluateDialog()
                }
            },
            onSortColumn = { asc ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { it.sortByColumn(bridge.selectedCol, asc) }
                bridge.onToast(if (asc) "Sorted ${wsColLetter(bridge.selectedCol)} A–Z" else "Sorted ${wsColLetter(bridge.selectedCol)} Z–A")
            },
            onToggleFilter = {
                val targetHeader = currentSheet.detectBestFilterHeaderRow(bridge.selectedRow)
                bridge.mutateSheet { s ->
                    val enabling = !s.hasFilter
                    s.copy(
                        hasFilter = enabling,
                        filterHeaderRow = if (enabling) targetHeader else 0,
                        filterColumn = null,
                        filterValue = null,
                        filterQuery = null
                    )
                }
                if (!currentSheet.hasFilter) {
                    bridge.onToast("AutoFilter added on Row ${targetHeader + 1}")
                }
            },
            onDataAction = { act ->
                when (act) {
                    "IMPORT_CSV" -> bridge.onImportFile()
                    "CLEAR_FILTERS" -> { bridge.mutateSheet { it.copy(filterColumn = null, filterValue = null, filterQuery = null, slicerColumn = null) }; bridge.onToast("Filters cleared") }
                    "REAPPLY_FILTER" -> { bridge.mutateSheet { it.copy(hasFilter = true) }; bridge.onToast("Filters reapplied") }
                    "ADVANCED_FILTER" -> bridge.onOpenAdvFilterDialog()
                    "TEXT_TO_COLS" -> if (bridge.onGuardEditable()) bridge.onOpenTextToColsDialog()
                    "FLASH_FILL" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val (next, cnt) = currentSheet.flashFillColumn(bridge.selectedCol)
                        if (cnt > 0) { bridge.mutateSheet { next }; bridge.onToast("Flash filled $cnt row(s)") }
                        else bridge.onToast("Add 1 example in ${bridge.selectedKey} beside source column")
                    }
                    "REMOVE_DUPES" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val (next, cnt) = currentSheet.removeDuplicateRows()
                        if (cnt > 0) { bridge.mutateSheet { next }; bridge.onToast("Removed $cnt duplicate row(s)") }
                        else bridge.onToast("No duplicate rows found")
                    }
                    "VALIDATION" -> if (bridge.onGuardEditable()) bridge.onOpenValidationDialog()
                    "GOAL_SEEK" -> if (bridge.onGuardEditable()) bridge.onOpenGoalSeekDialog()
                    "FORECAST" -> {
                        val fc = currentSheet.buildForecastSheet("Forecast_${sheets.size}", bridge.selectedCol, bridge.evaluatedValues)
                        sheets.add(fc)
                        bridge.onSetActiveSheetIndex(sheets.lastIndex)
                        bridge.onPushWorkbook()
                        bridge.onToast("Forecast sheet created")
                    }
                    "GROUP" -> {
                        val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                        val rng = (bridge.selectedRow..(bridge.selectedRow + 3).coerceAtMost(maxR)).toSet()
                        bridge.mutateSheet { it.copy(groupedRows = it.groupedRows + rng) }
                        bridge.onToast("Grouped rows ${bridge.selectedRow + 1}–${(bridge.selectedRow + 4).coerceAtMost(maxR + 1)}")
                    }
                    "UNGROUP" -> { bridge.mutateSheet { it.copy(groupedRows = emptySet(), groupCollapsed = false) }; bridge.onToast("Ungrouped rows") }
                    "SUBTOTAL" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val range = currentSheet.autoDetectRange(bridge.selectedRow, bridge.selectedCol, bridge.evaluatedValues)
                        val targetRow = (currentSheet.cells.keys.mapNotNull { wsParseCellKey(it)?.first }.maxOrNull() ?: 0) + 1
                        val key = wsCellKey(targetRow, bridge.selectedCol)
                        bridge.mutateSheet { s ->
                            s.copy(
                                cells = s.cells + (key to "=SUM($range)") + (wsCellKey(targetRow, (bridge.selectedCol - 1).coerceAtLeast(0)) to "Subtotal"),
                                styles = s.styles + (key to WsCellStyle(bold = true, borderMode = WsBorderMode.THICK_BOX, fillColor = Color(0xFFF3F4F6)))
                            )
                        }
                        bridge.onToast("Subtotal inserted at $key")
                    }
                    "SHOW_DETAIL" -> { bridge.mutateSheet { it.copy(groupCollapsed = false) }; bridge.onToast("Details expanded") }
                    "HIDE_DETAIL" -> { bridge.mutateSheet { it.copy(groupCollapsed = true) }; bridge.onToast("Grouped rows collapsed") }
                    "OUTLINE_SETTINGS" -> bridge.onOpenPageSetupDialog()
                    "STATS" -> {
                        val st = currentSheet.buildStatsSheet("Stats_${sheets.size}", bridge.selectedCol, bridge.evaluatedValues)
                        sheets.add(st)
                        bridge.onSetActiveSheetIndex(sheets.lastIndex)
                        bridge.onPushWorkbook()
                        bridge.onToast("Descriptive Statistics sheet created")
                    }
                }
            },
            onInsertRowOrCol = { op ->
                if (op != "SHEET_INSERT" && !bridge.onGuardEditable()) return@WsSheetsRibbon
                when (op) {
                    "ROW_INSERT" -> { bridge.mutateSheet { it.insertRowAt(bridge.selectedRow) }; bridge.onToast("Inserted row") }
                    "ROW_DELETE" -> {
                        val rRng = bridge.selectedRowRange ?: (bridge.selectedRow..bridge.selectedRow)
                        bridge.mutateSheet { it.deleteRowRange(rRng) }
                        bridge.onSetSelectedRowRange(null)
                        bridge.onToast("Deleted row(s)")
                    }
                    "COL_INSERT" -> { bridge.mutateSheet { it.insertColAt(bridge.selectedCol) }; bridge.onToast("Inserted column") }
                    "COL_DELETE" -> {
                        val cRng = bridge.selectedColRange ?: (bridge.selectedCol..bridge.selectedCol)
                        bridge.mutateSheet { it.deleteColRange(cRng) }
                        bridge.onSetSelectedColRange(null)
                        bridge.onToast("Deleted column(s)")
                    }
                    "CLEAR_CELL" -> {
                        bridge.mutateSheet { s ->
                            val cellRange = bridge.selectedCellRange
                            val rowRange = bridge.selectedRowRange
                            val colRange = bridge.selectedColRange
                            val targets = when {
                                bridge.selectAll -> s.cells.keys
                                cellRange != null -> cellRange.cellKeys()
                                rowRange != null -> s.cells.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.toSet()
                                colRange != null -> s.cells.keys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.toSet()
                                else -> setOf(bridge.selectedKey)
                            }
                            s.copy(cells = s.cells - targets)
                        }
                        bridge.onSetFormulaText("")
                    }
                    "CLEAR_FORMAT" -> {
                        bridge.mutateSheet { s ->
                            val cellRange = bridge.selectedCellRange
                            val rowRange = bridge.selectedRowRange
                            val colRange = bridge.selectedColRange
                            val targets = when {
                                bridge.selectAll -> s.styles.keys
                                cellRange != null -> cellRange.cellKeys()
                                rowRange != null -> s.styles.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.toSet()
                                colRange != null -> s.styles.keys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.toSet()
                                else -> setOf(bridge.selectedKey)
                            }
                            s.copy(styles = s.styles - targets)
                        }
                        bridge.onToast("Formatting cleared")
                    }
                    "CLEAR_ALL" -> {
                        bridge.mutateSheet { s ->
                            val allKeys = (s.cells.keys + s.styles.keys + s.comments.keys)
                            val cellRange = bridge.selectedCellRange
                            val rowRange = bridge.selectedRowRange
                            val colRange = bridge.selectedColRange
                            val targets = when {
                                bridge.selectAll -> allKeys
                                cellRange != null -> cellRange.cellKeys()
                                rowRange != null -> allKeys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.toSet()
                                colRange != null -> allKeys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.toSet()
                                else -> setOf(bridge.selectedKey)
                            }
                            s.copy(cells = s.cells - targets, styles = s.styles - targets, comments = s.comments - targets)
                        }
                        bridge.onSetFormulaText("")
                        bridge.onToast("Cleared content, format & notes")
                    }
                    "SHEET_INSERT" -> {
                        val nextIdx = sheets.size + 1
                        sheets.add(WsSheetData("s_$nextIdx", "Sheet$nextIdx"))
                        bridge.onSetActiveSheetIndex(sheets.lastIndex)
                        bridge.onPushWorkbook()
                    }
                }
            },
            onFillAction = { act ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                when (act) {
                    "FILL_DOWN" -> {
                        if (bridge.selectedRow <= 0) {
                            bridge.onToast("No cell above to fill from")
                        } else {
                            val aboveKey = wsCellKey(bridge.selectedRow - 1, bridge.selectedCol)
                            val aboveVal = currentSheet.cells[aboveKey].orEmpty()
                            bridge.mutateSheet { s ->
                                val next = s.cells.toMutableMap()
                                if (aboveVal.isEmpty()) next.remove(bridge.selectedKey) else next[bridge.selectedKey] = aboveVal
                                s.copy(cells = next)
                            }
                            bridge.onSetFormulaText(aboveVal)
                            bridge.onToast("Filled down from $aboveKey")
                        }
                    }
                    "FILL_RIGHT" -> {
                        if (bridge.selectedCol <= 0) {
                            bridge.onToast("No cell to the left to fill from")
                        } else {
                            val leftKey = wsCellKey(bridge.selectedRow, bridge.selectedCol - 1)
                            val leftVal = currentSheet.cells[leftKey].orEmpty()
                            bridge.mutateSheet { s ->
                                val next = s.cells.toMutableMap()
                                if (leftVal.isEmpty()) next.remove(bridge.selectedKey) else next[bridge.selectedKey] = leftVal
                                s.copy(cells = next)
                            }
                            bridge.onSetFormulaText(leftVal)
                            bridge.onToast("Filled right from $leftKey")
                        }
                    }
                    "FLASH_FILL" -> {
                        val (next, cnt) = currentSheet.flashFillColumn(bridge.selectedCol)
                        if (cnt > 0) { bridge.mutateSheet { next }; bridge.onToast("Flash filled $cnt row(s)") }
                        else bridge.onToast("Add 1 example in ${bridge.selectedKey} beside source column")
                    }
                }
            },
            onCellFormatAction = { act ->
                when (act) {
                    "ROW_HEIGHT" -> bridge.onOpenRowHeightDialog()
                    "COL_WIDTH" -> bridge.onOpenColWidthDialog()
                    "AUTOFIT" -> { bridge.mutateSheet { it.autoFitCol(bridge.selectedCol).autoFitRow(bridge.selectedRow) }; bridge.onToast("AutoFit applied") }
                }
            },
            onFindAction = { act ->
                when (act) {
                    "FIND" -> bridge.onOpenFindDialog(false)
                    "REPLACE" -> bridge.onOpenFindDialog(true)
                    "GOTO" -> bridge.onOpenGoToDialog()
                }
            },
            sheetViewMode = bridge.viewMode,
            onSetSheetViewMode = bridge.onSetViewMode,
            onFreezeAction = { act ->
                when (act) {
                    "TOP_ROW" -> { bridge.mutateSheet { it.copy(frozenRows = 1, frozenCols = 0) }; bridge.onToast("Top row frozen") }
                    "FIRST_COL" -> { bridge.mutateSheet { it.copy(frozenRows = 0, frozenCols = 1) }; bridge.onToast("First column frozen") }
                    "AT_CELL" -> { bridge.mutateSheet { it.copy(frozenRows = bridge.selectedRow, frozenCols = bridge.selectedCol) }; bridge.onToast("Frozen at ${bridge.selectedKey}") }
                    else -> { bridge.mutateSheet { it.copy(frozenRows = 0, frozenCols = 0) }; bridge.onToast("Panes unfrozen") }
                }
            },
            onZoomPreset = bridge.onSetZoomPercent,
            onReviewAction = { act ->
                when (act) {
                    "PROTECT_SHEET" -> {
                        val nextProtected = !currentSheet.isProtected
                        bridge.mutateSheet { it.copy(isProtected = nextProtected) }
                        bridge.onToast(if (nextProtected) "Sheet protected (read-only)" else "Sheet unprotected")
                    }
                    "TOGGLE_FILTER_LOCK" -> {
                        val targetHeader = currentSheet.detectBestFilterHeaderRow(bridge.selectedRow)
                        bridge.mutateSheet { s ->
                            val enabling = !s.hasFilter
                            s.copy(hasFilter = enabling, filterHeaderRow = if (enabling) targetHeader else 0)
                        }
                        bridge.onToast("Filter toggled")
                    }
                    "LOCK_FORMULAS" -> {
                        val next = !bridge.showFormulas
                        bridge.onSetShowFormulas(next)
                        bridge.onToast(if (next) "Formulas highlighted" else "Values shown")
                    }
                    "SHARE" -> bridge.onShare()
                }
            },
            onCommandExecuted = { if (!bridge.ribbonPinned) bridge.onSetTransientRibbonOpen(false) }
        )
    }
}

@Composable
private fun WsSheetsGridSection(
    bridge: WsSheetsHostBridge,
    modifier: Modifier = Modifier
) {
    val currentSheet = bridge.currentSheet
    val evaluatedValues = bridge.evaluatedValues
    val selectedKey = bridge.selectedKey
    val palette = bridge.palette

    Column(modifier = modifier) {
        WsFormulaBar(
            cellAddress = bridge.selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef() ?: selectedKey,
            formulaText = bridge.formulaText,
            onFormulaChange = bridge.onSetFormulaText,
            onCommit = { bridge.onCommitPendingCell(); bridge.focusManager.clearFocus(); bridge.keyboard?.hide() },
            onCancel = bridge.onPerformEscKey,
            onInsertFx = bridge.onOpenFunctionPicker,
            onJumpToCell = { addr -> wsParseCellKey(addr)?.let { (r, c) -> bridge.onSelectCell(r, c) } },
            onFocusChanged = bridge.onSetIsFormulaBarFocused,
            onEscKey = bridge.onPerformEscKey,
            onTabKey = bridge.onPerformTabKey,
            showFormulaKeyboardBtn = bridge.excelRibbonConfig.showFormulaKeyboardBtn
        )

        WsSheetsSlicerAndObjectsStrip(bridge = bridge)

        WsSheetsGrid(
            sheet = currentSheet,
            evaluatedValues = evaluatedValues,
            pageSetup = bridge.pageSetup,
            selectedRow = bridge.selectedRow,
            selectedCol = bridge.selectedCol,
            selectedFullRow = bridge.selectedFullRow,
            selectedFullCol = bridge.selectedFullCol,
            selectedRowRange = bridge.selectedRowRange,
            selectedColRange = bridge.selectedColRange,
            selectAll = bridge.selectAll,
            precedents = bridge.tracePrecedents,
            dependents = bridge.traceDependents,
            liveFormulaText = bridge.formulaText,
            isInlineEditing = bridge.isInlineEditing,
            showFormulas = bridge.showFormulas,
            zoomPercent = bridge.zoomPercent,
            viewMode = bridge.viewMode,
            activeDrawTool = bridge.activeDrawTool,
            onSelectCell = bridge.onSelectCell,
            onStartInlineEdit = { r, c ->
                if (bridge.onGuardEditable()) { bridge.onSelectCell(r, c); bridge.onSetIsInlineEditing(true) }
                else bridge.onSelectCell(r, c)
            },
            onInlineTextChange = bridge.onSetFormulaText,
            onCommitInlineEdit = {
                bridge.onCommitPendingCell()
                val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                bridge.onSelectCell((bridge.selectedRow + 1).coerceAtMost(maxR), bridge.selectedCol)
            },
            onSetCellValueDirect = { r, c, v ->
                if (!bridge.onGuardEditable()) return@WsSheetsGrid
                val k = wsCellKey(r, c)
                bridge.mutateSheet { s -> s.copy(cells = s.cells + (k to v)) }
                if (k == selectedKey) bridge.onSetFormulaText(v)
            },
            onOpenComment = { r, c -> bridge.onOpenCommentDialog(wsCellKey(r, c)) },
            onOpenLink = { url ->
                try {
                    bridge.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Exception) { bridge.onToast("Invalid URL: $url") }
            },
            onSelectRow = { r ->
                bridge.onCommitPendingCell(); bridge.onSetSelectedRow(r); bridge.onSetSelectedRowRange(r..r)
                bridge.onSetSelectedColRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            onSelectCol = { c ->
                bridge.onCommitPendingCell(); bridge.onSetSelectedCol(c); bridge.onSetSelectedColRange(c..c)
                bridge.onSetSelectedRowRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            onSelectRowRange = { rng ->
                bridge.onSetSelectedRow(rng.first); bridge.onSetSelectedRowRange(rng)
                bridge.onSetSelectedColRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            onSelectColRange = { rng ->
                bridge.onSetSelectedCol(rng.first); bridge.onSetSelectedColRange(rng)
                bridge.onSetSelectedRowRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            selectedCellRange = bridge.selectedCellRange,
            onSelectCellRange = { rng ->
                bridge.onSetSelectedCellRange(rng); bridge.onSetSelectedRowRange(null); bridge.onSetSelectedColRange(null)
                bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            onSelectAll = {
                bridge.onCommitPendingCell(); bridge.onSetSelectAll(!bridge.selectAll); bridge.onSetSelectedRowRange(null)
                bridge.onSetSelectedColRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetCustomStatusMsg(null)
            },
            onCellAction = { action, r, c ->
                if (action != "COPY" && !bridge.onGuardEditable()) return@WsSheetsGrid
                val k = wsCellKey(r, c)
                when (action) {
                    "CUT" -> {
                        val raw = currentSheet.cells[k].orEmpty()
                        bridge.onSetClipboard(raw, evaluatedValues[k] ?: raw, currentSheet.styles[k])
                        bridge.mutateSheet { it.copy(cells = it.cells - k) }; bridge.onSetFormulaText("")
                    }
                    "COPY" -> {
                        val raw = currentSheet.cells[k].orEmpty()
                        val comp = evaluatedValues[k] ?: raw
                        bridge.onSetClipboard(raw, comp, currentSheet.styles[k])
                        bridge.clipboardManager.setText(AnnotatedString(comp))
                        bridge.onToast("Copied $k")
                    }
                    "PASTE" -> {
                        bridge.mutateSheet { s ->
                            val nc = s.cells.toMutableMap().apply { if (bridge.clipboardVal.isEmpty()) remove(k) else put(k, bridge.clipboardVal) }
                            val ns = s.styles.toMutableMap().apply { bridge.clipboardStyle?.let { put(k, it) } }
                            s.copy(cells = nc, styles = ns)
                        }
                        bridge.onSetFormulaText(bridge.clipboardVal)
                    }
                    "CLEAR" -> { bridge.mutateSheet { it.copy(cells = it.cells - k) }; bridge.onSetFormulaText("") }
                    "CLEAR_FORMAT" -> { bridge.mutateSheet { it.copy(styles = it.styles - k) }; bridge.onToast("Formatting cleared") }
                    "PAINTER" -> {
                        bridge.onSetSheetFormatPainterStyle(currentSheet.styles[k] ?: WsCellStyle())
                        bridge.onToast("Format Painter copied from $k")
                    }
                    "PAGE_SETUP" -> bridge.onOpenPageSetupDialog()
                    "BOLD" -> bridge.mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(bold = !cur.bold))) }
                    "ITALIC" -> bridge.mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(italic = !cur.italic))) }
                    "WRAP" -> bridge.mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(wrapText = !cur.wrapText))) }
                }
            },
            onRowAction = { action, r ->
                if (action != "COPY_ROW" && !bridge.onGuardEditable()) return@WsSheetsGrid
                when (action) {
                    "COPY_ROW" -> bridge.onCopyRowToClipboard(r)
                    "PASTE_ROW" -> {
                        if (bridge.clipboardVal.isEmpty() && bridge.clipboardStyle == null) return@WsSheetsGrid
                        bridge.mutateSheet { s ->
                            val nc = s.cells.toMutableMap()
                            val ns = s.styles.toMutableMap()
                            val cols = s.effectiveColCount().coerceAtMost(20)
                            for (cc in 0 until cols) {
                                val kk = wsCellKey(r, cc)
                                if (bridge.clipboardVal.isNotEmpty()) nc[kk] = bridge.clipboardVal
                                bridge.clipboardStyle?.let { ns[kk] = it }
                            }
                            s.copy(cells = nc, styles = ns)
                        }
                        bridge.onToast("Pasted into Row ${r + 1}")
                    }
                    "INSERT_ABOVE" -> { bridge.mutateSheet { it.insertRowAt(r) }; bridge.onToast("Row inserted") }
                    "INSERT_ABOVE_3" -> { bridge.mutateSheet { it.insertRowsAt(r, 3) }; bridge.onToast("3 rows inserted") }
                    "INSERT_ABOVE_5" -> { bridge.mutateSheet { it.insertRowsAt(r, 5) }; bridge.onToast("5 rows inserted") }
                    "INSERT_BELOW" -> { bridge.mutateSheet { it.insertRowAt(r + 1) }; bridge.onToast("Row inserted below") }
                    "DELETE" -> { bridge.mutateSheet { it.deleteRowAt(r) }; bridge.onToast("Row ${r + 1} deleted") }
                    "CLEAR" -> { bridge.mutateSheet { it.clearRowAt(r) }; bridge.onSetFormulaText(""); bridge.onToast("Row ${r + 1} cleared") }
                    "CLEAR_FORMAT" -> { bridge.mutateSheet { it.clearRowFormat(r) }; bridge.onToast("Row ${r + 1} formatting cleared") }
                    "AUTOFIT_ROW" -> { bridge.mutateSheet { it.autoFitRow(r) }; bridge.onToast("Row ${r + 1} auto-fitted") }
                    "TALLER" -> bridge.mutateSheet { s -> val cur = s.rowHeightsDp[r] ?: 24f; s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur + 8f).coerceAtMost(96f))) }
                    "SHORTER" -> bridge.mutateSheet { s -> val cur = s.rowHeightsDp[r] ?: 24f; s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur - 8f).coerceAtLeast(18f))) }
                }
            },
            onColAction = { action, c ->
                if (action != "COPY_COL" && !bridge.onGuardEditable()) return@WsSheetsGrid
                when (action) {
                    "COPY_COL" -> bridge.onCopyColToClipboard(c)
                    "PASTE_COL" -> {
                        if (bridge.clipboardVal.isEmpty() && bridge.clipboardStyle == null) return@WsSheetsGrid
                        bridge.mutateSheet { s ->
                            val nc = s.cells.toMutableMap()
                            val ns = s.styles.toMutableMap()
                            val rows = s.effectiveRowCount().coerceAtMost(40)
                            for (rr in 0 until rows) {
                                val kk = wsCellKey(rr, c)
                                if (bridge.clipboardVal.isNotEmpty()) nc[kk] = bridge.clipboardVal
                                bridge.clipboardStyle?.let { ns[kk] = it }
                            }
                            s.copy(cells = nc, styles = ns)
                        }
                        bridge.onToast("Pasted into Column ${wsColLetter(c)}")
                    }
                    "INSERT_LEFT" -> { bridge.mutateSheet { it.insertColAt(c) }; bridge.onToast("Column inserted") }
                    "INSERT_LEFT_3" -> { bridge.mutateSheet { it.insertColsAt(c, 3) }; bridge.onToast("3 columns inserted") }
                    "INSERT_LEFT_5" -> { bridge.mutateSheet { it.insertColsAt(c, 5) }; bridge.onToast("5 columns inserted") }
                    "INSERT_RIGHT" -> { bridge.mutateSheet { it.insertColAt(c + 1) }; bridge.onToast("Column inserted right") }
                    "DELETE" -> { bridge.mutateSheet { it.deleteColAt(c) }; bridge.onToast("Column deleted") }
                    "CLEAR" -> { bridge.mutateSheet { it.clearColAt(c) }; bridge.onSetFormulaText(""); bridge.onToast("Column cleared") }
                    "CLEAR_FORMAT" -> { bridge.mutateSheet { it.clearColFormat(c) }; bridge.onToast("Column ${wsColLetter(c)} formatting cleared") }
                    "SORT_ASC" -> { bridge.mutateSheet { it.sortByColumn(c, true) }; bridge.onToast("Sorted A → Z") }
                    "SORT_DESC" -> { bridge.mutateSheet { it.sortByColumn(c, false) }; bridge.onToast("Sorted Z → A") }
                    "WIDER" -> bridge.mutateSheet { s -> val cur = s.colWidthsDp[c] ?: 74f; s.copy(colWidthsDp = s.colWidthsDp + (c to (cur + 20f).coerceAtMost(240f))) }
                    "NARROWER" -> bridge.mutateSheet { s -> val cur = s.colWidthsDp[c] ?: 74f; s.copy(colWidthsDp = s.colWidthsDp + (c to (cur - 20f).coerceAtLeast(44f))) }
                    "AUTOFIT" -> { bridge.mutateSheet { it.autoFitCol(c) }; bridge.onToast("Column auto-fitted") }
                }
            },
            onSetFilter = { col, value ->
                bridge.mutateSheet { it.copy(filterColumn = col, filterValue = value, filterQuery = null) }
            },
            onAddInkStroke = { stroke -> if (bridge.onGuardEditable()) bridge.mutateSheet { it.copy(strokes = it.strokes + stroke) } },
            onEraseNear = { pos: Offset ->
                if (bridge.onGuardEditable()) bridge.mutateSheet { s -> s.copy(strokes = s.strokes.filterNot { st -> st.points.any { (it - pos).getDistance() < 28f } }) }
            },
            onZoomFactor = { factor ->
                bridge.onSetZoomPercent((bridge.zoomPercent * factor).roundToInt().coerceIn(50, 200))
            },
            hasClipboard = bridge.clipboardVal.isNotEmpty() || bridge.clipboardStyle != null,
            onUpdatePageBreak = { isRow, fromIdx, toIdx ->
                bridge.mutatePageSetup { ps ->
                    if (isRow) ps.copy(pageBreaks = (ps.pageBreaks - fromIdx) + toIdx)
                    else ps.copy(colPageBreaks = (ps.colPageBreaks - fromIdx) + toIdx)
                }
                bridge.onToast(if (isRow) "Row break moved to Row ${toIdx + 1}" else "Col break moved to ${wsColLetter(toIdx)}")
            },
            onAddPageBreakAt = { isRow, idx ->
                bridge.mutatePageSetup { ps ->
                    if (isRow) ps.copy(pageBreaks = if (idx in ps.pageBreaks) ps.pageBreaks - idx else ps.pageBreaks + idx)
                    else ps.copy(colPageBreaks = if (idx in ps.colPageBreaks) ps.colPageBreaks - idx else ps.colPageBreaks + idx)
                }
                bridge.onToast(if (isRow) "Toggled row break at Row ${idx + 1}" else "Toggled col break at ${wsColLetter(idx)}")
            },
            onResetPageBreaks = {
                bridge.mutatePageSetup { it.copy(pageBreaks = emptySet(), colPageBreaks = emptySet()) }
                bridge.onToast("All page breaks reset")
            },
            onToggleOrientation = {
                val nextOri = if (bridge.pageSetup.orientation.equals("Landscape", true)) "Portrait" else "Landscape"
                bridge.mutatePageSetup { it.copy(orientation = nextOri) }
                bridge.onToast("Orientation: $nextOri")
            },
            onCyclePaperSize = {
                val sizes = listOf("A4", "Letter", "Legal", "A3")
                val idx = sizes.indexOfFirst { it.equals(bridge.pageSetup.paperSize, true) }
                val nextSize = sizes[(idx + 1) % sizes.size]
                bridge.mutatePageSetup { it.copy(paperSize = nextSize) }
                bridge.onToast("Paper Size: $nextSize")
            },
            onCycleMarginPreset = {
                val nextPreset = when (bridge.pageSetup.marginPreset) {
                    "Normal" -> "Narrow"
                    "Narrow" -> "Wide"
                    else -> "Normal"
                }
                bridge.mutatePageSetup { ps ->
                    when (nextPreset) {
                        "Narrow" -> ps.copy(marginPreset = "Narrow", leftIn = 0.25f, rightIn = 0.25f, topIn = 0.45f, bottomIn = 0.45f)
                        "Wide" -> ps.copy(marginPreset = "Wide", leftIn = 1.0f, rightIn = 1.0f, topIn = 1.0f, bottomIn = 1.0f)
                        else -> ps.copy(marginPreset = "Normal", leftIn = 0.7f, rightIn = 0.7f, topIn = 0.75f, bottomIn = 0.75f)
                    }
                }
                bridge.onToast("Margins: $nextPreset")
            },
            onToggleFitToOnePage = {
                val nextFit = !bridge.pageSetup.fitToOnePage
                bridge.mutatePageSetup { ps ->
                    ps.copy(
                        fitToOnePage = nextFit,
                        fitWidthPages = if (nextFit) 1 else 0,
                        fitHeightPages = if (nextFit) 1 else 0
                    )
                }
                bridge.onToast(if (nextFit) "Fit to 1 Page enabled" else "Auto scaling restored")
            },
            onSetPrintAreaToSelection = {
                val area = bridge.selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef()
                    ?: bridge.selectedRowRange?.let { "A${it.first + 1}:${wsColLetter((currentSheet.effectiveColCount() - 1).coerceAtLeast(0))}${it.last + 1}" }
                    ?: bridge.selectedColRange?.let { "${wsColLetter(it.first)}1:${wsColLetter(it.last)}${currentSheet.effectiveRowCount()}" }
                    ?: "A1:$selectedKey"
                bridge.mutatePageSetup { it.copy(printArea = area) }
                bridge.onToast("Print Area: $area")
            },
            onCopySelection = {
                val cellRange = bridge.selectedCellRange
                val rowRange = bridge.selectedRowRange
                val colRange = bridge.selectedColRange
                when {
                    cellRange != null && !cellRange.isSingleCell -> bridge.onCopyCellRangeToClipboard(cellRange)
                    rowRange != null -> bridge.onCopyRowToClipboard(rowRange.first)
                    colRange != null -> bridge.onCopyColToClipboard(colRange.first)
                    else -> {
                        val raw = currentSheet.cells[selectedKey].orEmpty()
                        val comp = evaluatedValues[selectedKey] ?: raw
                        bridge.onSetClipboard(raw, comp, currentSheet.styles[selectedKey])
                        bridge.clipboardManager.setText(AnnotatedString(comp))
                        bridge.onToast("Copied $selectedKey")
                    }
                }
            },
            onMergeCellRange = { rng ->
                if (bridge.onGuardEditable()) {
                    bridge.mutateSheet { it.mergeCellRange(rng, centerAlign = true) }
                    bridge.onToast("Merged ${rng.formatRef()}")
                }
            },
            onClearSelection = {
                bridge.onSetSelectedRowRange(null); bridge.onSetSelectedColRange(null)
                bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false)
            },
            lastInsertRowCount = bridge.lastInsertRowCounts[currentSheet.id] ?: 1,
            lastInsertColCount = bridge.lastInsertColCounts[currentSheet.id] ?: 1,
            onInsertRowsCount = { r, cnt ->
                if (bridge.onGuardEditable()) {
                    val safe = cnt.coerceIn(1, 99)
                    bridge.lastInsertRowCounts[currentSheet.id] = safe
                    bridge.mutateSheet { it.insertRowsAt(r, safe) }
                    bridge.onToast("Inserted $safe row(s)")
                }
            },
            onInsertColsCount = { c, cnt ->
                if (bridge.onGuardEditable()) {
                    val safe = cnt.coerceIn(1, 99)
                    bridge.lastInsertColCounts[currentSheet.id] = safe
                    bridge.mutateSheet { it.insertColsAt(c, safe) }
                    bridge.onToast("Inserted $safe column(s)")
                }
            },
            onSetRowHeight = { r, h ->
                if (bridge.onGuardEditable()) {
                    bridge.mutateSheet { s -> s.copy(rowHeightsDp = s.rowHeightsDp + (r to h.coerceIn(16f, 140f))) }
                }
            },
            onSetColWidth = { c, w ->
                if (bridge.onGuardEditable()) {
                    bridge.mutateSheet { s -> s.copy(colWidthsDp = s.colWidthsDp + (c to w.coerceIn(36f, 280f))) }
                }
            },
            onSetCellFillColor = { r, c, col ->
                if (bridge.onGuardEditable()) {
                    val k = wsCellKey(r, c)
                    bridge.mutateSheet { s ->
                        val cur = s.styles[k] ?: WsCellStyle()
                        s.copy(styles = s.styles + (k to cur.copy(fillColor = col)))
                    }
                }
            },
            onSetCellTextColor = { r, c, col ->
                if (bridge.onGuardEditable()) {
                    val k = wsCellKey(r, c)
                    bridge.mutateSheet { s ->
                        val cur = s.styles[k] ?: WsCellStyle()
                        s.copy(styles = s.styles + (k to cur.copy(textColor = col)))
                    }
                }
            },
            onOpenFormatCells = { r, c ->
                if (bridge.onGuardEditable()) {
                    bridge.onSelectCell(r, c)
                    bridge.onOpenFormatCellsDialog(r, c)
                }
            },
            onOpenHyperlink = { r, c ->
                if (bridge.onGuardEditable()) {
                    bridge.onSelectCell(r, c)
                    bridge.onOpenLinkDialog(wsCellKey(r, c))
                }
            },
            onUpdatePrintAreaBounds = { minR, maxR, minC, maxC ->
                val area = PrintEngine.formatPrintAreaBounds(minR, maxR, minC, maxC)
                bridge.mutatePageSetup { it.copy(printArea = area) }
                bridge.onToast("Print Area: $area")
            },
            escDismissSignal = bridge.escDismissSignal,
            onContextMenuOpenChanged = bridge.onSetIsSheetContextMenuOpen,
            onEscKey = bridge.onPerformEscKey,
            onTabKey = bridge.onPerformTabKey,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }
}

@Composable
private fun WsSheetsSlicerAndObjectsStrip(bridge: WsSheetsHostBridge) {
    val currentSheet = bridge.currentSheet
    val evaluatedValues = bridge.evaluatedValues
    val palette = bridge.palette
    val selectedKey = bridge.selectedKey

    currentSheet.slicerColumn?.let { sCol ->
        val uniques = currentSheet.uniqueValuesInCol(sCol, evaluatedValues)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surfaceBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Slicer ${wsColLetter(sCol)}:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.sheetsGreen)
            Text(
                "All",
                fontSize = 11.sp,
                color = if (currentSheet.filterValue == null) Color.White else palette.textPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (currentSheet.filterValue == null) palette.sheetsGreen else palette.hoverBg)
                    .clickable { bridge.mutateSheet { it.copy(filterValue = null) } }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
            uniques.forEach { v ->
                val act = currentSheet.filterValue == v
                Text(
                    v,
                    fontSize = 11.sp,
                    color = if (act) Color.White else palette.textPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (act) palette.sheetsGreen else palette.hoverBg)
                        .clickable { bridge.mutateSheet { it.copy(filterColumn = sCol, filterValue = v) } }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Icon(Icons.Outlined.Close, contentDescription = "Close slicer", tint = palette.textMuted, modifier = Modifier.size(16.dp).clickable {
                bridge.mutateSheet { it.copy(slicerColumn = null, filterValue = null) }
            })
        }
    }

    currentSheet.charts.forEach { chart ->
        WsChartCard(
            chart = chart,
            onChangeType = { newType ->
                bridge.mutateSheet { s ->
                    s.copy(charts = s.charts.map { if (it.id == chart.id) it.copy(type = newType) else it })
                }
            },
            onClose = { bridge.mutateSheet { s -> s.copy(charts = s.charts.filterNot { it.id == chart.id }) } }
        )
    }

    if (currentSheet.shapes.isNotEmpty() || currentSheet.textBoxes.isNotEmpty() || currentSheet.formControls.isNotEmpty() || currentSheet.pictureUris.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surfaceBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            currentSheet.pictureUris.forEachIndexed { idx, uriStr ->
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.8.dp, palette.divider, RoundedCornerShape(8.dp))
                ) {
                    AsyncImage(
                        model = uriStr,
                        contentDescription = "Sheet picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Remove picture",
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                            .clickable {
                                if (bridge.onGuardEditable()) {
                                    bridge.mutateSheet { s -> s.copy(pictureUris = s.pictureUris.filterIndexed { i, _ -> i != idx }) }
                                }
                            }
                    )
                }
            }
            currentSheet.shapes.forEach { sh ->
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(sh.colorHex).copy(alpha = 0.16f)).border(0.8.dp, Color(sh.colorHex), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(sh.label, fontSize = 11.sp, color = palette.textPrimary)
                    Icon(Icons.Outlined.Close, contentDescription = "Remove shape", tint = palette.textMuted, modifier = Modifier.size(12.dp).clickable { bridge.mutateSheet { s -> s.copy(shapes = s.shapes.filterNot { it.id == sh.id }) } })
                }
            }
            currentSheet.textBoxes.forEachIndexed { idx, txt ->
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(palette.hoverBg).border(0.7.dp, palette.divider, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(txt, fontSize = 11.sp, color = palette.textPrimary)
                    Icon(Icons.Outlined.Close, contentDescription = "Remove note", tint = palette.textMuted, modifier = Modifier.size(12.dp).clickable { bridge.mutateSheet { s -> s.copy(textBoxes = s.textBoxes.filterIndexed { i, _ -> i != idx }) } })
                }
            }
            currentSheet.formControls.forEach { fc ->
                val curVal = currentSheet.cells[fc.targetCell]?.toFloatOrNull() ?: 0f
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(palette.sheetsPillBg).padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("${fc.targetCell}:", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = palette.sheetsGreen)
                    when (fc.kind) {
                        "SLIDER" -> Slider(
                            value = curVal.coerceIn(fc.minVal, fc.maxVal),
                            onValueChange = { nv ->
                                bridge.mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv.roundToInt().toString())) }
                                if (fc.targetCell == selectedKey) bridge.onSetFormulaText(nv.roundToInt().toString())
                            },
                            valueRange = fc.minVal..fc.maxVal,
                            modifier = Modifier.width(84.dp),
                            colors = SliderDefaults.colors(thumbColor = palette.sheetsGreen, activeTrackColor = palette.sheetsGreen)
                        )
                        else -> {
                            Text("-", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.sheetsGreen, modifier = Modifier.clickable {
                                val nv = (curVal - 1f).roundToInt().toString()
                                bridge.mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv)) }
                                if (fc.targetCell == selectedKey) bridge.onSetFormulaText(nv)
                            }.padding(horizontal = 4.dp))
                            Text(curVal.roundToInt().toString(), fontSize = 11.sp, color = palette.textPrimary)
                            Text("+", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.sheetsGreen, modifier = Modifier.clickable {
                                val nv = (curVal + 1f).roundToInt().toString()
                                bridge.mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv)) }
                                if (fc.targetCell == selectedKey) bridge.onSetFormulaText(nv)
                            }.padding(horizontal = 4.dp))
                        }
                    }
                    Icon(Icons.Outlined.Close, contentDescription = "Remove control", tint = palette.textMuted, modifier = Modifier.size(12.dp).clickable { bridge.mutateSheet { s -> s.copy(formControls = s.formControls.filterNot { it.id == fc.id }) } })
                }
            }
        }
    }
}

@Composable
private fun WsSheetsSelectionBarSection(bridge: WsSheetsHostBridge) {
    val currentSheet = bridge.currentSheet
    val selectedKey = bridge.selectedKey
    WsSelectionContextualBar(
        sheet = currentSheet,
        evaluatedValues = bridge.evaluatedValues,
        selectedRowRange = bridge.selectedRowRange,
        selectedColRange = bridge.selectedColRange,
        selectAll = bridge.selectAll,
        lastInsertRowCount = bridge.lastInsertRowCounts[currentSheet.id] ?: 1,
        lastInsertColCount = bridge.lastInsertColCounts[currentSheet.id] ?: 1,
        hasClipboard = bridge.clipboardVal.isNotEmpty() || bridge.clipboardStyle != null,
        selectedCellRange = bridge.selectedCellRange,
        onCopySelectionRange = {
            val cellRange = bridge.selectedCellRange
            val rowRange = bridge.selectedRowRange
            val colRange = bridge.selectedColRange
            when {
                cellRange != null && !cellRange.isSingleCell -> bridge.onCopyCellRangeToClipboard(cellRange)
                rowRange != null -> bridge.onCopyRowToClipboard(rowRange.first)
                colRange != null -> bridge.onCopyColToClipboard(colRange.first)
            }
        },
        onMergeCellRange = { rng ->
            if (bridge.onGuardEditable()) {
                bridge.mutateSheet { it.mergeCellRange(rng, centerAlign = true) }
                bridge.onToast("Merged ${rng.formatRef()}")
            }
        },
        onClearSelectionFormatOnly = {
            if (bridge.onGuardEditable()) {
                val cellRange = bridge.selectedCellRange
                val rowRange = bridge.selectedRowRange
                val colRange = bridge.selectedColRange
                bridge.mutateSheet { s ->
                    when {
                        bridge.selectAll -> s.copy(styles = emptyMap())
                        cellRange != null -> s.clearCellRangeFormat(cellRange)
                        rowRange != null -> s.clearRowRangeFormat(rowRange)
                        colRange != null -> s.clearColRangeFormat(colRange)
                        else -> s
                    }
                }
                bridge.onToast("Formatting cleared")
            }
        },
        onSetPrintAreaSelection = {
            val area = bridge.selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef()
                ?: bridge.selectedRowRange?.let { "A${it.first + 1}:${wsColLetter((currentSheet.effectiveColCount() - 1).coerceAtLeast(0))}${it.last + 1}" }
                ?: bridge.selectedColRange?.let { "${wsColLetter(it.first)}1:${wsColLetter(it.last)}${currentSheet.effectiveRowCount()}" }
                ?: "A1:$selectedKey"
            bridge.mutatePageSetup { it.copy(printArea = area) }
            bridge.onToast("Print Area: $area")
        },
        onInsertRowsCount = { rng, cnt ->
            if (bridge.onGuardEditable()) {
                val safe = cnt.coerceIn(1, 99)
                bridge.lastInsertRowCounts[currentSheet.id] = safe
                bridge.mutateSheet { it.insertRowsAt(rng.first, safe) }
                bridge.onToast("Inserted $safe row(s)")
            }
        },
        onInsertColsCount = { rng, cnt ->
            if (bridge.onGuardEditable()) {
                val safe = cnt.coerceIn(1, 99)
                bridge.lastInsertColCounts[currentSheet.id] = safe
                bridge.mutateSheet { it.insertColsAt(rng.first, safe) }
                bridge.onToast("Inserted $safe column(s)")
            }
        },
        onSetRowHeightRange = { rng, h ->
            if (bridge.onGuardEditable()) {
                val safeH = h.coerceIn(16f, 140f)
                bridge.mutateSheet { s ->
                    val updates = rng.associateWith { safeH }
                    s.copy(rowHeightsDp = s.rowHeightsDp + updates)
                }
            }
        },
        onSetColWidthRange = { rng, w ->
            if (bridge.onGuardEditable()) {
                val safeW = w.coerceIn(36f, 280f)
                bridge.mutateSheet { s ->
                    val updates = rng.associateWith { safeW }
                    s.copy(colWidthsDp = s.colWidthsDp + updates)
                }
            }
        },
        onAutoFitColRange = { rng ->
            if (bridge.onGuardEditable()) {
                bridge.mutateSheet { s ->
                    var next = s
                    for (cc in rng) next = next.autoFitCol(cc)
                    next
                }
                bridge.onToast("Auto-fitted column(s)")
            }
        },
        onSortCol = { col, asc ->
            if (bridge.onGuardEditable()) {
                bridge.mutateSheet { it.sortByColumn(col, asc) }
                bridge.onToast(if (asc) "Sorted ${wsColLetter(col)} A–Z" else "Sorted ${wsColLetter(col)} Z–A")
            }
        },
        onPasteSelection = {
            if (bridge.onGuardEditable()) {
                bridge.mutateSheet { s ->
                    val nc = s.cells.toMutableMap()
                    val ns = s.styles.toMutableMap()
                    bridge.selectedCellRange?.cellKeys()?.forEach { k ->
                        if (bridge.clipboardVal.isNotEmpty()) nc[k] = bridge.clipboardVal
                        bridge.clipboardStyle?.let { ns[k] = it }
                    }
                    bridge.selectedRowRange?.forEach { rr ->
                        for (cc in 0 until s.effectiveColCount().coerceAtMost(20)) {
                            val k = wsCellKey(rr, cc)
                            if (bridge.clipboardVal.isNotEmpty()) nc[k] = bridge.clipboardVal
                            bridge.clipboardStyle?.let { ns[k] = it }
                        }
                    }
                    bridge.selectedColRange?.forEach { cc ->
                        for (rr in 0 until s.effectiveRowCount().coerceAtMost(40)) {
                            val k = wsCellKey(rr, cc)
                            if (bridge.clipboardVal.isNotEmpty()) nc[k] = bridge.clipboardVal
                            bridge.clipboardStyle?.let { ns[k] = it }
                        }
                    }
                    s.copy(cells = nc, styles = ns)
                }
                bridge.onToast("Pasted across selection")
            }
        },
        onClearSelectionCells = {
            if (bridge.onGuardEditable()) {
                val cellRange = bridge.selectedCellRange
                val rowRange = bridge.selectedRowRange
                val colRange = bridge.selectedColRange
                bridge.mutateSheet { s ->
                    when {
                        bridge.selectAll -> s.copy(cells = emptyMap())
                        cellRange != null -> s.clearCellRange(cellRange)
                        rowRange != null -> s.clearRowRange(rowRange)
                        colRange != null -> s.clearColRange(colRange)
                        else -> s
                    }
                }
                bridge.onSetFormulaText("")
                bridge.onToast("Cleared selection")
            }
        },
        onDeleteSelectionRange = {
            if (bridge.onGuardEditable()) {
                val rowRange = bridge.selectedRowRange
                val colRange = bridge.selectedColRange
                when {
                    rowRange != null -> {
                        bridge.mutateSheet { it.deleteRowRange(rowRange) }
                        bridge.onSetSelectedRowRange(null)
                        bridge.onToast("Deleted selected row(s)")
                    }
                    colRange != null -> {
                        bridge.mutateSheet { it.deleteColRange(colRange) }
                        bridge.onSetSelectedColRange(null)
                        bridge.onToast("Deleted selected column(s)")
                    }
                }
            }
        },
        onClearSelectionMode = {
            bridge.onSetSelectedRowRange(null); bridge.onSetSelectedColRange(null)
            bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false)
        },
        onToast = bridge.onToast
    )
}

@Composable
private fun WsSheetsBottomBarSection(bridge: WsSheetsHostBridge) {
    val sheets = bridge.sheets

    WsSheetTabStrip(
        sheets = sheets,
        activeIndex = bridge.activeSheetIndex,
        onSelectSheet = {
            bridge.onCommitPendingCell()
            bridge.onSetActiveSheetIndex(it)
            bridge.onSetSelectedRowRange(null)
            bridge.onSetSelectedColRange(null)
            bridge.onSetSelectedCellRange(null)
            bridge.onSetSelectAll(false)
            bridge.onSetFormulaText(sheets[it].cells[bridge.selectedKey].orEmpty())
            bridge.onPushWorkbook()
        },
        onAddSheet = {
            bridge.onCommitPendingCell()
            val nextNum = sheets.size + 1
            sheets.add(WsSheetData("s_$nextNum", "Sheet$nextNum"))
            bridge.onSetActiveSheetIndex(sheets.lastIndex)
            bridge.onSetSelectedRowRange(null)
            bridge.onSetSelectedColRange(null)
            bridge.onSetSelectedCellRange(null)
            bridge.onSetSelectAll(false)
            bridge.onSetFormulaText("")
            bridge.onPushWorkbook()
        },
        onRenameSheet = bridge.onOpenRenameSheetDialog,
        onDuplicateSheet = { idx ->
            val src = sheets[idx]
            sheets.add(src.copy(id = "dup_${System.currentTimeMillis()}", name = "${src.name} Copy"))
            bridge.onSetActiveSheetIndex(sheets.lastIndex)
            bridge.onPushWorkbook()
        },
        onDeleteSheet = { idx ->
            if (sheets.size > 1) {
                sheets.removeAt(idx)
                bridge.onSetActiveSheetIndex(idx.coerceAtMost(sheets.lastIndex))
                bridge.onPushWorkbook()
            }
        },
        onSetSheetTabColor = { idx, hex ->
            sheets[idx] = sheets[idx].copy(tabColorHex = hex)
            bridge.onPushWorkbook()
            bridge.onToast(if (hex == null) "Tab color reset" else "Tab color updated")
        },
        onMoveSheet = { fromIdx, toIdx ->
            if (fromIdx in sheets.indices && toIdx in sheets.indices && fromIdx != toIdx) {
                val curId = sheets[bridge.activeSheetIndex].id
                val moved = sheets.removeAt(fromIdx)
                sheets.add(toIdx, moved)
                bridge.onSetActiveSheetIndex(sheets.indexOfFirst { it.id == curId }.coerceAtLeast(0))
                bridge.onPushWorkbook()
            }
        }
    )

    // Isolate edit-key visibility and status text checks via derivedStateOf so sheet tabs don't recompose on every cell tap
    val sheetsShowEditKeys by remember(bridge) {
        derivedStateOf {
            bridge.isInlineEditing ||
                bridge.isFormulaBarFocused ||
                bridge.isImeOpen ||
                bridge.formulaText != bridge.currentSheet.cells[bridge.selectedKey].orEmpty() ||
                bridge.selectedRowRange != null ||
                bridge.selectedColRange != null ||
                bridge.selectedCellRange != null ||
                bridge.selectAll ||
                bridge.sheetFormatPainterStyle != null ||
                bridge.isSheetContextMenuOpen
        }
    }
    val liveStatus by remember(bridge) { derivedStateOf { bridge.liveSelectionStatus } }

    WsStatusBar(
        statusText = liveStatus,
        viewMode = bridge.viewMode,
        zoomPercent = bridge.zoomPercent,
        onSetViewMode = bridge.onSetViewMode,
        onZoomChange = bridge.onSetZoomPercent,
        showEditKeys = sheetsShowEditKeys,
        onEscKey = bridge.onPerformEscKey,
        onTabKey = bridge.onPerformTabKey,
        onEnterKey = bridge.onPerformEnterKey
    )
}
