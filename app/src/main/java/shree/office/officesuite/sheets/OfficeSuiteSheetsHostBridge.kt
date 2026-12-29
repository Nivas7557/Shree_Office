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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import shree.office.engine.FormulaCatalog
import shree.office.engine.FormulaEngine
import shree.office.model.RibbonDockPosition
import shree.office.model.SheetWorkbook
import shree.office.model.SuiteRibbonConfig
import shree.office.engine.CrashLogger
import shree.office.engine.PrintEngine
import shree.office.ui.components.WsAiFloatingFab
import shree.office.ui.components.twoFingerPinchZoom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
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
    var canUndo by mutableStateOf(false)
    var canRedo by mutableStateOf(false)
    var showAiFloatingBubble by mutableStateOf(true)
    var openTabsCount by mutableIntStateOf(1)
    var onUndoAction: () -> Unit = {}
    var onRedoAction: () -> Unit = {}
    var onSearchAction: () -> Unit = {}
    var onOpenTabsDrawer: () -> Unit = {}

    // Ribbon chrome & toolbar state
    var ribbonPinned by mutableStateOf(true)
    var transientRibbonOpen by mutableStateOf(false)
    var sheetsTab by mutableStateOf(WsSheetsRibbonTab.HOME)

    // Workbook & active sheet data state (lazy per-sheet hydration keeps multi-sheet workbooks instant on open)
    var workbook by mutableStateOf(initialWorkbook)
    var lastPushedWorkbook: SheetWorkbook? = initialWorkbook
    private val hydratedSheetIds = HashSet<String>()
    private var initialEvalPending = false
    val sheets: SnapshotStateList<WsSheetData> = mutableStateListOf<WsSheetData>().apply {
        val rawSheets = initialWorkbook.sheets
        if (rawSheets.isEmpty()) {
            val fallback = WsSheetData("s1", "Sheet1")
            hydratedSheetIds.add(fallback.id)
            add(fallback)
        } else {
            val startIdx = initialWorkbook.activeSheetIndex.coerceIn(0, rawSheets.lastIndex)
            rawSheets.forEachIndexed { idx, ws ->
                if (idx == startIdx) {
                    hydratedSheetIds.add(ws.id)
                    add(ws.toWsSheetData(initialWorkbook.namedRanges))
                } else {
                    add(ws.toWsSheetShell(initialWorkbook.namedRanges))
                }
            }
        }
    }
    var activeSheetIndex by mutableIntStateOf(
        initialWorkbook.activeSheetIndex.coerceIn(0, (sheets.size - 1).coerceAtLeast(0))
    )
    val currentSheet: WsSheetData
        get() = sheets.getOrElse(activeSheetIndex) { sheets.firstOrNull() ?: WsSheetData("s1", "Sheet1") }

    fun hydratedIdsSnapshot(): Set<String> = hydratedSheetIds.toSet()

    // Lazily hydrates a single worksheet tab from workbook.sheets on first access (idempotent O(1) when already hydrated)
    fun ensureSheetHydrated(idx: Int) {
        if (idx !in sheets.indices) return
        val shell = sheets[idx]
        if (shell.id in hydratedSheetIds) return
        val source = workbook.sheets.getOrNull(idx)?.takeIf { it.id == shell.id }
            ?: workbook.sheets.firstOrNull { it.id == shell.id }
            ?: return
        val hydrated = source.toWsSheetData(workbook.namedRanges).let { converted ->
            if (shell.name != source.name || shell.tabColorHex != source.tabColorHex || shell.isProtected != source.isProtected) {
                converted.copy(name = shell.name, tabColorHex = shell.tabColorHex, isProtected = shell.isProtected)
            } else converted
        }
        hydratedSheetIds.add(hydrated.id)
        sheets[idx] = hydrated
    }

    // Hydrates all remaining worksheet shells (used only for rare cross-sheet rename ref rewrites)
    fun ensureAllSheetsHydrated() {
        for (i in sheets.indices) {
            ensureSheetHydrated(i)
        }
    }

    // Marks a newly created/duplicated worksheet ID as hydrated so edits persist directly
    fun markSheetHydrated(id: String) {
        hydratedSheetIds.add(id)
    }

    // Drops hydration tracking when a worksheet tab is deleted
    fun removeSheetHydration(id: String) {
        hydratedSheetIds.remove(id)
    }

    // Active cell & range selection state
    var selectedRow by mutableIntStateOf(0)
    var selectedCol by mutableIntStateOf(0)
    var editingTargetRow by mutableIntStateOf(0)
    var editingTargetCol by mutableIntStateOf(0)
    var formulaOriginSheetIndex by mutableIntStateOf(
        initialWorkbook.activeSheetIndex.coerceIn(0, (sheets.size - 1).coerceAtLeast(0))
    )
    val originSheetIndex: Int
        get() = formulaOriginSheetIndex.coerceIn(0, (sheets.size - 1).coerceAtLeast(0))
    val isEditingOnOriginSheet: Boolean
        get() = activeSheetIndex == originSheetIndex
    val selectedKey: String
        get() = wsCellKey(selectedRow, selectedCol)
    val editingTargetKey: String
        get() = wsCellKey(editingTargetRow, editingTargetCol)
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
    var formulaCursorPos by mutableIntStateOf(formulaText.length)
    var lastInsertedRefSpan by mutableStateOf<IntRange?>(null)
    var isEditingCellOffscreen by mutableStateOf(false)
    var scrollToSelectedSignal by mutableIntStateOf(0)
    var smartAutofillSuggestion by mutableStateOf<SmartAutofillSuggestion?>(null)
    var bottomChromeVisible by mutableStateOf(true)
    // English: Continuous 0f..1f bottom deck visibility (1f = expanded, 0f = hidden) driven 1:1 by grid scroll.
    var bottomChromeFraction by mutableFloatStateOf(1f)
    var isBottomChromeScrubbing by mutableStateOf(false)

    // English: Programmatically expand/collapse the bottom deck with spring settle instead of active scroll scrubbing.
    fun setBottomChromeExpanded(expanded: Boolean) {
        isBottomChromeScrubbing = false
        bottomChromeVisible = expanded
        bottomChromeFraction = if (expanded) 1f else 0f
    }
    // True while user drags cell range, auto-fill handle, page break line, or print area border
    var isSheetDragging by mutableStateOf(false)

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

    // Desktop Alt KeyTip & keyboard-shift range anchor state (hardware Ctrl shortcuts still work silently)
    var stickyAlt by mutableStateOf(false)
    var shiftRangeAnchor by mutableStateOf<Pair<Int, Int>?>(null)
    var altKeyTipTab by mutableStateOf<WsSheetsRibbonTab?>(null)

    init {
        val active = currentSheet
        val hasAnyFormula = active.cells.values.any { it.trimStart().startsWith("=") }
        if (hasAnyFormula) {
            // Defer formula DAG evaluation off the UI creation frame so large workbooks paint instantly
            initialEvalPending = true
        } else {
            // Formula-less sheet completes in O(1) without blocking frame 1
            evaluatedValues = incrementalEvaluator.evaluate(
                workbook = workbook,
                sheetIndex = activeSheetIndex,
                cells = active.cells,
                namedRanges = active.namedRanges
            )
        }
    }

    // Executes deferred initial formula evaluation on Dispatchers.Default so frame 1 stays stutter-free
    suspend fun runPendingInitialEvaluation() {
        if (!initialEvalPending) return
        initialEvalPending = false
        val snapshotWb = workbook
        val snapshotIdx = activeSheetIndex
        val snapshotSheet = currentSheet
        val snapshotCells = HashMap(snapshotSheet.cells)
        val snapshotNamed = HashMap(snapshotSheet.namedRanges)
        val computed = try {
            withContext(Dispatchers.Default) {
                WsIncrementalFormulaEvaluator().evaluate(
                    workbook = snapshotWb,
                    sheetIndex = snapshotIdx,
                    cells = snapshotCells,
                    namedRanges = snapshotNamed
                )
            }
        } catch (c: CancellationException) {
            throw c
        } catch (oom: OutOfMemoryError) {
            CrashLogger.recordThrowable(oom, isFatal = false, tag = "SheetsInitEvalOOM")
            return
        } catch (t: Throwable) {
            CrashLogger.recordThrowable(t, isFatal = false, tag = "SheetsInitEval")
            return
        }
        // Only publish if the user has not switched tabs or edited the workbook while computing
        if (workbook === snapshotWb && activeSheetIndex == snapshotIdx) {
            evaluatedValues = computed
        }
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
    fun recomputeEvaluated(
        sourceWb: SheetWorkbook = workbook.updateSheetsWithHydration(sheets.toList(), activeSheetIndex, hydratedSheetIds)
    ) {
        val active = currentSheet
        evaluatedValues = incrementalEvaluator.evaluate(
            workbook = sourceWb,
            sheetIndex = activeSheetIndex,
            cells = active.cells,
            namedRanges = active.namedRanges
        )
    }

    // Applies external workbook updates (Undo/Redo or background Room/OOXML chunks) while skipping self-pushed echoes and keeping off-screen sheets lazy
    fun syncFromExternalWorkbook(nextWb: SheetWorkbook, preserveUserNavigation: Boolean = false) {
        if (nextWb === lastPushedWorkbook) {
            workbook = nextWb
            return
        }
        workbook = nextWb
        initialEvalPending = false
        if (nextWb.sheets.isEmpty()) return
        val nextActive = if (preserveUserNavigation && sheets.isNotEmpty() && activeSheetIndex in nextWb.sheets.indices) {
            activeSheetIndex
        } else {
            nextWb.activeSheetIndex.coerceIn(0, nextWb.sheets.lastIndex)
        }
        val sameStructure = nextWb.sheets.size == sheets.size &&
            nextWb.sheets.indices.all { nextWb.sheets[it].id == sheets[it].id }
        val activeSource = nextWb.sheets[nextActive]
        val activeChanged = !sameStructure ||
            activeSource.id !in hydratedSheetIds ||
            activeSource.toWsSheetData(nextWb.namedRanges) != sheets.getOrNull(nextActive)
        if (!sameStructure) {
            hydratedSheetIds.clear()
            sheets.clear()
            nextWb.sheets.forEachIndexed { idx, ws ->
                if (idx == nextActive) {
                    hydratedSheetIds.add(ws.id)
                    sheets.add(ws.toWsSheetData(nextWb.namedRanges))
                } else {
                    sheets.add(ws.toWsSheetShell(nextWb.namedRanges))
                }
            }
            activeSheetIndex = nextActive
            formulaOriginSheetIndex = nextActive
            if (!isInlineEditing && !isFormulaBarFocused) {
                formulaText = sheets.getOrNull(nextActive)?.cells?.get(wsCellKey(selectedRow, selectedCol)).orEmpty()
            }
            if (!preserveUserNavigation) {
                isInlineEditing = false
                selectedCellRange = null
            }
            recomputeEvaluated(nextWb)
        } else if (activeChanged) {
            val hydratedActive = activeSource.toWsSheetData(nextWb.namedRanges)
            hydratedSheetIds.add(hydratedActive.id)
            if (nextActive in sheets.indices) {
                sheets[nextActive] = hydratedActive
            }
            nextWb.sheets.forEachIndexed { idx, ws ->
                if (idx != nextActive && idx in sheets.indices) {
                    if (ws.id in hydratedSheetIds && preserveUserNavigation) {
                        val existing = sheets[idx]
                        if (ws.cells.size > existing.cells.size) {
                            sheets[idx] = ws.toWsSheetData(nextWb.namedRanges)
                        }
                    } else if (ws.id !in hydratedSheetIds) {
                        val shell = sheets[idx]
                        if (shell.name != ws.name || shell.tabColorHex != ws.tabColorHex || shell.isProtected != ws.isProtected) {
                            sheets[idx] = ws.toWsSheetShell(nextWb.namedRanges)
                        }
                    }
                }
            }
            activeSheetIndex = nextActive
            formulaOriginSheetIndex = nextActive
            if (!isInlineEditing && !isFormulaBarFocused) {
                formulaText = sheets.getOrNull(nextActive)?.cells?.get(wsCellKey(selectedRow, selectedCol)).orEmpty()
            }
            if (!preserveUserNavigation) {
                isInlineEditing = false
                selectedCellRange = null
            }
            recomputeEvaluated(nextWb)
        } else if (preserveUserNavigation) {
            // Sibling sheet chunks may have finished hydrating even if the active sheet was already complete
            var updatedAnySibling = false
            nextWb.sheets.forEachIndexed { idx, ws ->
                if (idx != nextActive && idx in sheets.indices && ws.id in hydratedSheetIds) {
                    val existing = sheets[idx]
                    if (ws.cells.size > existing.cells.size) {
                        sheets[idx] = ws.toWsSheetData(nextWb.namedRanges)
                        updatedAnySibling = true
                    }
                }
            }
            if (updatedAnySibling) {
                recomputeEvaluated(nextWb)
            }
        }
    }

    // Mutates workbook state (O(1 sheet) on regular edits), refreshes evaluated values, and notifies persistent tab storage
    fun pushWorkbook() = pushWorkbook(structuralChange = false)

    fun pushWorkbook(structuralChange: Boolean) {
        initialEvalPending = false
        if (sheets.isEmpty()) return
        val safeActive = activeSheetIndex.coerceIn(0, sheets.lastIndex)
        if (safeActive != activeSheetIndex) activeSheetIndex = safeActive
        val canUseSingleSheetFastPath = !structuralChange &&
            workbook.sheets.size == sheets.size &&
            safeActive in workbook.sheets.indices &&
            workbook.sheets[safeActive].id == sheets[safeActive].id
        val nextWb = if (canUseSingleSheetFastPath) {
            workbook.updateSingleSheetFromWs(sheets[safeActive], safeActive, safeActive)
        } else {
            workbook.updateSheetsWithHydration(sheets.toList(), safeActive, hydratedSheetIds)
        }
        lastPushedWorkbook = nextWb
        workbook = nextWb
        recomputeEvaluated(nextWb)
        onUpdateWorkbookAction(nextWb)
    }

    // Applies an immutable transform to the active worksheet and commits to workbook history
    fun mutateSheet(transform: (WsSheetData) -> WsSheetData) {
        ensureSheetHydrated(activeSheetIndex)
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

    // Formats a cell or range ref with Sheet2! / 'Sheet 2'! when browsing another sheet while editing a formula
    fun formatRefForCurrentSheet(rawRef: String): String {
        val editing = isInlineEditing || isFormulaBarFocused
        return if (editing && activeSheetIndex != originSheetIndex && !rawRef.contains('!')) {
            "${formatSheetPrefix(currentSheet.name)}$rawRef"
        } else {
            rawRef
        }
    }

    // Switches active sheet tab, hydrating the target lazily while keeping cross-sheet formula editing live
    fun selectSheetTab(targetIdx: Int) {
        if (targetIdx !in sheets.indices) return
        val editingCrossSheetFormula = (isInlineEditing || isFormulaBarFocused) &&
            formulaText.trimStart().startsWith("=")
        if (!editingCrossSheetFormula && targetIdx == activeSheetIndex) return
        if (editingCrossSheetFormula) {
            ensureSheetHydrated(targetIdx)
            activeSheetIndex = targetIdx
            selectedRowRange = null
            selectedColRange = null
            selectedCellRange = null
            selectAll = false
            lastInsertedRefSpan = null
            recomputeEvaluated()
            return
        }
        commitPendingCell()
        if (targetIdx !in sheets.indices) return
        ensureSheetHydrated(targetIdx)
        activeSheetIndex = targetIdx
        formulaOriginSheetIndex = targetIdx
        selectedRowRange = null
        selectedColRange = null
        selectedCellRange = null
        selectAll = false
        formulaText = sheets.getOrNull(targetIdx)?.cells?.get(selectedKey).orEmpty()
        formulaCursorPos = formulaText.length
        lastInsertedRefSpan = null
        pushWorkbook()
    }

    // Inserts or replaces a tapped cell/range reference into the active formula and auto-hides soft keyboard
    fun insertFormulaCellRef(ref: String) {
        val qualifiedRef = formatRefForCurrentSheet(ref)
        val result = insertOrReplaceFormulaRef(
            formulaText = formulaText,
            cursorPos = formulaCursorPos,
            ref = qualifiedRef,
            lastInsertedSpan = lastInsertedRefSpan
        )
        formulaText = result.text
        formulaCursorPos = result.cursorPos
        lastInsertedRefSpan = result.insertedSpan
        keyboard?.hide()
    }

    // Auto-closes any unbalanced open parentheses in formulas upon commit or Enter/Tab
    fun autoCloseFormulaParentheses(formula: String): String {
        val trimmed = formula.trim()
        if (!trimmed.startsWith("=")) return formula
        var openCount = 0
        var inQuotes = false
        var i = 0
        while (i < trimmed.length) {
            val ch = trimmed[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < trimmed.length && trimmed[i + 1] == '"') {
                    // Excel escaped quote literal inside a string ("")
                    i += 2
                    continue
                }
                inQuotes = !inQuotes
            } else if (!inQuotes) {
                if (ch == '(') openCount++
                else if (ch == ')') openCount = (openCount - 1).coerceAtLeast(0)
            }
            i++
        }
        return if (openCount > 0) trimmed + ")".repeat(openCount) else trimmed
    }

    // Applies the pending Google Sheets-style one-tap Autofill suggestion in a single batched sheet mutation
    fun applySmartAutofill() {
        val suggestion = smartAutofillSuggestion ?: return
        if (!guardEditable()) return
        val updates = buildSmartFormulaAutofillUpdates(suggestion)
        if (updates.isNotEmpty()) {
            mutateSheet { s -> s.copy(cells = s.cells + updates) }
            onToast("Autofilled ${updates.size} row(s) (${suggestion.startKey}:${suggestion.endKey})")
        }
        smartAutofillSuggestion = null
    }

    // Intercepts soft-keyboard '\n' Return (commit vs Alt+Enter newline) and sticky Alt KeyTip characters BEFORE mutation
    fun handleSoftTextFieldChange(
        oldText: String,
        newText: String,
        newCursor: Int,
        onCommit: () -> Unit
    ): Pair<String, Int>? {
        if (newText.length == oldText.length + 1) {
            var diffIdx = 0
            while (diffIdx < oldText.length && oldText[diffIdx] == newText[diffIdx]) diffIdx++
            if (oldText.substring(diffIdx) == newText.substring(diffIdx + 1)) {
                val inserted = newText[diffIdx]
                if (inserted == '\n') {
                    if (stickyAlt) {
                        stickyAlt = false
                        altKeyTipTab = null
                        return newText to (diffIdx + 1)
                    }
                    onCommit()
                    return null
                }
                if (stickyAlt && !inserted.isWhitespace()) {
                    val handled = executeAltKeyTip(inserted)
                    if (!handled) {
                        stickyAlt = false
                        altKeyTipTab = null
                    }
                    return null
                }
            }
        } else if (newText.contains('\n') && !oldText.contains('\n')) {
            val cleaned = newText.replace("\n", "")
            val safeCursor = newCursor.coerceIn(0, cleaned.length)
            formulaText = cleaned
            formulaCursorPos = safeCursor
            onCommit()
            return null
        }
        return newText to newCursor.coerceIn(0, newText.length)
    }

    // Updates formula text from user typing while locking target cell + origin sheet coordinates
    fun updateFormulaText(next: String) {
        if (!isInlineEditing && !isFormulaBarFocused) {
            editingTargetRow = selectedRow
            editingTargetCol = selectedCol
            formulaOriginSheetIndex = activeSheetIndex
        }
        formulaText = next
        lastInsertedRefSpan = null
    }

    // Commits pending formula/inline edit into the locked origin sheet & target cell (restoring origin sheet if cross-sheet)
    fun commitPendingCell(
        row: Int = editingTargetRow,
        col: Int = editingTargetCol,
        targetSheetIdx: Int = if (isInlineEditing || isFormulaBarFocused) originSheetIndex else activeSheetIndex
    ) {
        val safeSheetIdx = targetSheetIdx.coerceIn(0, (sheets.size - 1).coerceAtLeast(0))
        val sanitizedFormula = autoCloseFormulaParentheses(formulaText)
        if (sanitizedFormula != formulaText) {
            formulaText = sanitizedFormula
            formulaCursorPos = sanitizedFormula.length
        }
        val key = wsCellKey(row, col)
        ensureSheetHydrated(safeSheetIdx)
        val latest = sheets[safeSheetIdx]
        val existing = latest.cells[key].orEmpty()
        if (sanitizedFormula != existing && latest.isProtected) {
            formulaText = existing
            formulaCursorPos = existing.length
            lastInsertedRefSpan = null
            isInlineEditing = false
            isFormulaBarFocused = false
            if (activeSheetIndex != safeSheetIdx) activeSheetIndex = safeSheetIdx
            formulaOriginSheetIndex = safeSheetIdx
            onToast("Sheet is protected — unprotect in Review tab to edit")
            return
        }
        val rule = latest.validations[key]
        if (rule != null && sanitizedFormula.isNotBlank()) {
            // Evaluate formulas before checking NUMBER constraints so valid formulas like =SUM(A1:A3) pass
            val candidateText = if (sanitizedFormula.trimStart().startsWith("=")) {
                try {
                    val tempWb = workbook.copy(
                        sheets = workbook.sheets.mapIndexed { idx, ws ->
                            if (idx != safeSheetIdx) ws
                            else ws.copy(cells = ws.cells + (key to shree.office.model.SheetCell(rawValue = sanitizedFormula)))
                        }
                    )
                    FormulaEngine(tempWb).evaluateCell(safeSheetIdx, key).asPlainString()
                } catch (_: Exception) {
                    sanitizedFormula
                }
            } else sanitizedFormula

            if (rule.type == "NUMBER") {
                val v = candidateText.toDoubleOrNull()
                if (v == null || (rule.minVal != null && v < rule.minVal) || (rule.maxVal != null && v > rule.maxVal)) {
                    onToast("Invalid value (allowed ${rule.minVal ?: "-∞"}..${rule.maxVal ?: "∞"})")
                    return
                }
            } else if (rule.type == "LIST" && rule.options.isNotEmpty()) {
                val allowed = rule.options.any { it.equals(candidateText.trim(), ignoreCase = true) }
                if (!allowed) {
                    onToast("Value must be one of: ${rule.options.joinToString(", ")}")
                    return
                }
            }
        }
        val wasCrossSheet = activeSheetIndex != safeSheetIdx
        if (wasCrossSheet) {
            activeSheetIndex = safeSheetIdx
        }
        formulaOriginSheetIndex = safeSheetIdx
        if (sanitizedFormula != existing) {
            val committedVal = sanitizedFormula
            val updatedCells = latest.cells.toMutableMap().apply {
                if (committedVal.isEmpty()) remove(key) else put(key, committedVal)
            }
            sheets[safeSheetIdx] = latest.copy(cells = updatedCells)
            pushWorkbook()
            smartAutofillSuggestion = if (committedVal.trimStart().startsWith("=")) {
                computeSmartFormulaAutofillSuggestion(
                    cells = updatedCells,
                    editedRow = row,
                    editedCol = col,
                    maxRows = latest.effectiveRowCount().coerceAtLeast(100)
                )
            } else {
                null
            }
        } else if (wasCrossSheet) {
            recomputeEvaluated()
        }
        selectedRow = row
        selectedCol = col
        editingTargetRow = row
        editingTargetCol = col
        lastInsertedRefSpan = null
        isInlineEditing = false
        isFormulaBarFocused = false
    }

    // Selects target cell immediately with pending edit commit & Format Painter apply
    fun selectCell(r: Int, c: Int) {
        val editingNow = isInlineEditing || isFormulaBarFocused
        val commitOriginIdx = if (editingNow) originSheetIndex else activeSheetIndex
        if (editingNow) {
            commitPendingCell(editingTargetRow, editingTargetCol, commitOriginIdx)
        } else if (r != selectedRow || c != selectedCol) {
            commitPendingCell(selectedRow, selectedCol, activeSheetIndex)
        }
        val postLatest = currentSheet
        val maxR = (postLatest.effectiveRowCount() - 1).coerceAtLeast(0)
        val maxC = (postLatest.effectiveColCount() - 1).coerceAtLeast(0)
        val nextR = r.coerceIn(0, maxR)
        val nextC = c.coerceIn(0, maxC)

        selectedRow = nextR
        selectedCol = nextC
        editingTargetRow = nextR
        editingTargetCol = nextC
        formulaOriginSheetIndex = activeSheetIndex
        selectedRowRange = null
        selectedColRange = null
        selectedCellRange = null
        selectAll = false
        customStatusMsg = null
        if (!isInlineEditing && !isFormulaBarFocused && viewMode == WsSheetViewMode.NORMAL) {
            setBottomChromeExpanded(true)
        }
        val targetKey = wsCellKey(nextR, nextC)
        val paintStyle = sheetFormatPainterStyle
        if (paintStyle != null && !postLatest.isProtected) {
            mutateSheet { s -> s.copy(styles = s.styles + (targetKey to paintStyle)) }
            sheetFormatPainterStyle = null
            onToast("Applied format to $targetKey")
        }
        formulaText = currentSheet.cells[targetKey].orEmpty()
        formulaCursorPos = formulaText.length
        lastInsertedRefSpan = null
    }

    // Reverts active edit (including cross-sheet browse), dismisses menus, disarms Alt KeyTips, and clears selections
    fun performEscKey() {
        escDismissSignal++
        stickyAlt = false
        shiftRangeAnchor = null
        altKeyTipTab = null
        val targetIdx = if (isInlineEditing || isFormulaBarFocused) originSheetIndex else activeSheetIndex
        ensureSheetHydrated(targetIdx)
        val originSheet = sheets[targetIdx]
        val targetKey = wsCellKey(editingTargetRow, editingTargetCol)
        val restored = originSheet.cells[targetKey].orEmpty()
        if (activeSheetIndex != targetIdx) {
            activeSheetIndex = targetIdx
            recomputeEvaluated()
        }
        formulaOriginSheetIndex = targetIdx
        if (isInlineEditing || isFormulaBarFocused || formulaText != restored) {
            formulaText = restored
            formulaCursorPos = restored.length
            isInlineEditing = false
        }
        selectedRow = editingTargetRow
        selectedCol = editingTargetCol
        selectedRowRange = null
        selectedColRange = null
        selectedCellRange = null
        selectAll = false
        sheetFormatPainterStyle = null
        isFormulaBarFocused = false
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    // Accepts top formula autocomplete suggestion on Tab; otherwise commits cell on origin sheet and moves right
    fun performTabKey() {
        val editingFormula = (isInlineEditing || isFormulaBarFocused) && formulaText.trimStart().startsWith("=")
        if (editingFormula) {
            val safeCursor = formulaCursorPos.coerceIn(0, formulaText.length)
            val autocomplete = FormulaCatalog.suggestFunctions(formulaText, safeCursor)
            val topSuggestion = autocomplete?.suggestions?.firstOrNull()
            if (autocomplete != null && topSuggestion != null) {
                val insertion = "${topSuggestion.name}("
                val before = formulaText.substring(0, autocomplete.tokenStart)
                val after = formulaText.substring(autocomplete.tokenEnd)
                val cleanAfter = after.removePrefix("(")
                formulaText = before + insertion + cleanAfter
                formulaCursorPos = before.length + insertion.length
                lastInsertedRefSpan = null
                return
            }
        }
        val targetR = editingTargetRow
        val targetC = editingTargetCol
        val targetIdx = if (isInlineEditing || isFormulaBarFocused) originSheetIndex else activeSheetIndex
        val keepInlineEdit = isInlineEditing
        escDismissSignal++
        commitPendingCell(targetR, targetC, targetIdx)
        val maxC = (currentSheet.effectiveColCount() - 1).coerceAtLeast(0)
        val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
        val (nextR, nextC) = if (targetC < maxC) {
            targetR to (targetC + 1)
        } else {
            (targetR + 1).coerceAtMost(maxR) to 0
        }
        selectCell(nextR, nextC)
        if (keepInlineEdit && !currentSheet.isProtected) {
            editingTargetRow = nextR
            editingTargetCol = nextC
            formulaOriginSheetIndex = activeSheetIndex
            isInlineEditing = true
        }
    }

    // Commits pending cell input on origin sheet and advances selection down one row
    fun performEnterKey() {
        val targetR = editingTargetRow
        val targetC = editingTargetCol
        val targetIdx = if (isInlineEditing || isFormulaBarFocused) originSheetIndex else activeSheetIndex
        val keepInlineEdit = isInlineEditing
        escDismissSignal++
        commitPendingCell(targetR, targetC, targetIdx)
        val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
        val nextR = (targetR + 1).coerceAtMost(maxR)
        selectCell(nextR, targetC)
        if (keepInlineEdit && !currentSheet.isProtected) {
            editingTargetRow = nextR
            editingTargetCol = targetC
            formulaOriginSheetIndex = activeSheetIndex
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

    // Moves selection left (Shift+Tab) with pending commit
    fun performShiftTabKey() {
        val targetR = editingTargetRow
        val targetC = editingTargetCol
        val targetIdx = if (isInlineEditing || isFormulaBarFocused) originSheetIndex else activeSheetIndex
        val keepInlineEdit = isInlineEditing
        escDismissSignal++
        commitPendingCell(targetR, targetC, targetIdx)
        val maxC = (currentSheet.effectiveColCount() - 1).coerceAtLeast(0)
        val (nextR, nextC) = if (targetC > 0) {
            targetR to (targetC - 1)
        } else if (targetR > 0) {
            (targetR - 1) to maxC.coerceAtMost(25)
        } else {
            0 to 0
        }
        shiftRangeAnchor = null
        selectCell(nextR, nextC)
        if (keepInlineEdit && !currentSheet.isProtected) {
            editingTargetRow = nextR
            editingTargetCol = nextC
            formulaOriginSheetIndex = activeSheetIndex
            isInlineEditing = true
        }
    }

    // Navigates or extends cell range by arrow deltas
    fun moveSelectionByArrow(dRow: Int, dCol: Int, extend: Boolean) {
        val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
        val maxC = (currentSheet.effectiveColCount() - 1).coerceAtLeast(0)
        if (extend) {
            val anchor = shiftRangeAnchor ?: (selectedRow to selectedCol)
            shiftRangeAnchor = anchor
            val nextR = (selectedRow + dRow).coerceIn(0, maxR)
            val nextC = (selectedCol + dCol).coerceIn(0, maxC)
            selectedRow = nextR
            selectedCol = nextC
            selectedRowRange = null
            selectedColRange = null
            selectAll = false
            selectedCellRange = if (anchor.first == nextR && anchor.second == nextC) null
            else WsCellRange(anchor.first, anchor.second, nextR, nextC).normalized()
            formulaText = currentSheet.cells[wsCellKey(nextR, nextC)].orEmpty()
            formulaCursorPos = formulaText.length
        } else {
            shiftRangeAnchor = null
            selectCell((selectedRow + dRow).coerceIn(0, maxR), (selectedCol + dCol).coerceIn(0, maxC))
        }
    }

    // Applies style toggle/update across active cell, rectangular range, row/col range, or entire sheet (selectAll)
    fun applyStyleToSelection(transform: (WsCellStyle) -> WsCellStyle) {
        if (!guardEditable()) return
        val rng = selectedCellRange
        val rRng = selectedRowRange
        val cRng = selectedColRange
        val isAll = selectAll
        mutateSheet { s ->
            val maxR = s.effectiveRowCount()
            val maxC = s.effectiveColCount()
            val keys = when {
                isAll -> {
                    val populated = s.cells.keys + s.styles.keys
                    if (populated.isNotEmpty()) populated
                    else (0 until maxR).flatMap { rr -> (0 until maxC).map { cc -> wsCellKey(rr, cc) } }
                }
                rng != null -> rng.cellKeys()
                rRng != null -> rRng.flatMap { rr -> (0 until maxC).map { cc -> wsCellKey(rr, cc) } }
                cRng != null -> cRng.flatMap { cc -> (0 until maxR).map { rr -> wsCellKey(rr, cc) } }
                else -> listOf(selectedKey)
            }
            val ns = s.styles.toMutableMap()
            keys.forEach { k -> ns[k] = transform(ns[k] ?: WsCellStyle()) }
            s.copy(styles = ns)
        }
    }

    // Executes standard Excel/Desktop Ctrl+<Key> shortcuts
    fun executeCtrlShortcut(rawChar: Char): Boolean {
        val ch = rawChar.uppercaseChar()
        return when (ch) {
            'C' -> {
                val rng = selectedCellRange
                val rRng = selectedRowRange
                val cRng = selectedColRange
                when {
                    rng != null -> copyCellRangeToClipboard(rng)
                    rRng != null -> copyRowToClipboard(rRng.first)
                    cRng != null -> copyColToClipboard(cRng.first)
                    else -> {
                        val raw = currentSheet.cells[selectedKey].orEmpty()
                        val comp = evaluatedValues[selectedKey] ?: raw
                        clipboardVal = raw
                        clipboardComputed = comp
                        clipboardStyle = currentSheet.styles[selectedKey]
                        clipboardManager.setText(AnnotatedString(comp))
                        onToast("Copied $selectedKey")
                    }
                }
                true
            }
            'X' -> {
                if (!guardEditable()) return true
                val rng = selectedCellRange
                if (rng != null) {
                    copyCellRangeToClipboard(rng)
                    mutateSheet { it.clearCellRange(rng) }
                    formulaText = ""
                    onToast("Cut ${rng.formatRef()}")
                } else {
                    val raw = currentSheet.cells[selectedKey].orEmpty()
                    val comp = evaluatedValues[selectedKey] ?: raw
                    clipboardVal = raw
                    clipboardComputed = comp
                    clipboardStyle = currentSheet.styles[selectedKey]
                    clipboardManager.setText(AnnotatedString(comp))
                    mutateSheet { it.copy(cells = it.cells - selectedKey) }
                    formulaText = ""
                    onToast("Cut $selectedKey")
                }
                true
            }
            'V' -> {
                if (!guardEditable()) return true
                val clipTsv = clipboardManager.getText()?.text.orEmpty()
                if (clipboardVal.isEmpty() && clipboardStyle == null && clipTsv.isEmpty()) {
                    onToast("Clipboard is empty")
                    return true
                }
                val isMultiCellTsv = clipTsv.contains('\t') || clipTsv.contains('\n')
                val rng = selectedCellRange
                if (isMultiCellTsv) {
                    // Paste 2D TSV matrix starting at top-left of selection (or active cell)
                    val originRow = rng?.normalized()?.startRow ?: selectedRow
                    val originCol = rng?.normalized()?.startCol ?: selectedCol
                    mutateSheet { s ->
                        val nc = s.cells.toMutableMap()
                        clipTsv.replace("\r\n", "\n").split('\n').forEachIndexed { dr, line ->
                            line.split('\t').forEachIndexed { dc, v ->
                                val tk = wsCellKey(originRow + dr, originCol + dc)
                                if (v.isEmpty()) nc.remove(tk) else nc[tk] = v
                            }
                        }
                        s.copy(cells = nc)
                    }
                    formulaText = currentSheet.cells[selectedKey].orEmpty()
                    onToast("Pasted range at ${wsCellKey(originRow, originCol)}")
                } else if (rng != null) {
                    // Fill rectangular range with single value/formula using relative reference shifting
                    val n = rng.normalized()
                    val fillVal = clipboardVal.ifEmpty { clipTsv }
                    mutateSheet { s ->
                        val nc = s.cells.toMutableMap()
                        val ns = s.styles.toMutableMap()
                        for (r in n.startRow..n.endRow) {
                            for (c in n.startCol..n.endCol) {
                                val k = wsCellKey(r, c)
                                if (fillVal.isNotEmpty()) {
                                    val shifted = if (fillVal.startsWith("=")) {
                                        shree.office.engine.SpreadsheetUtils.shiftFormulaReferences(
                                            fillVal,
                                            rowDelta = r - n.startRow,
                                            colDelta = c - n.startCol
                                        )
                                    } else fillVal
                                    nc[k] = shifted
                                }
                                clipboardStyle?.let { ns[k] = it }
                            }
                        }
                        s.copy(cells = nc, styles = ns)
                    }
                    onToast("Pasted into ${rng.formatRef()}")
                } else {
                    val fillVal = clipboardVal.ifEmpty { clipTsv }
                    mutateSheet { s ->
                        val nc = s.cells.toMutableMap().apply { if (fillVal.isEmpty()) remove(selectedKey) else put(selectedKey, fillVal) }
                        val ns = s.styles.toMutableMap().apply { clipboardStyle?.let { put(selectedKey, it) } }
                        s.copy(cells = nc, styles = ns)
                    }
                    formulaText = fillVal
                    onToast("Pasted into $selectedKey")
                }
                true
            }
            'Z' -> { onUndoAction(); true }
            'Y' -> { onRedoAction(); true }
            'B' -> {
                val targetBold = !(selectedStyle.bold)
                applyStyleToSelection { it.copy(bold = targetBold) }
                onToast(if (targetBold) "Bold on" else "Bold off")
                true
            }
            'I' -> {
                val targetItalic = !(selectedStyle.italic)
                applyStyleToSelection { it.copy(italic = targetItalic) }
                onToast(if (targetItalic) "Italic on" else "Italic off")
                true
            }
            'U' -> {
                val targetUnderline = !(selectedStyle.underline)
                applyStyleToSelection { it.copy(underline = targetUnderline) }
                onToast(if (targetUnderline) "Underline on" else "Underline off")
                true
            }
            'A' -> {
                commitPendingCell()
                selectAll = true
                selectedCellRange = null
                selectedRowRange = null
                selectedColRange = null
                onToast("Selected all cells")
                true
            }
            'F' -> { onOpenFindDialog(false); true }
            'H' -> { onOpenFindDialog(true); true }
            'G' -> { onOpenGoToDialog(); true }
            'P' -> { onOpenPrintPreview(); true }
            'S' -> {
                commitPendingCell()
                pushWorkbook()
                onToast("Saved workbook")
                true
            }
            'D' -> {
                if (!guardEditable()) return true
                val r = selectedRow
                val c = selectedCol
                val rng = selectedCellRange?.normalized()
                if (rng != null && rng.rowCount > 1) {
                    mutateSheet { s ->
                        val nc = s.cells.toMutableMap()
                        for (cc in rng.startCol..rng.endCol) {
                            val topVal = s.cells[wsCellKey(rng.startRow, cc)].orEmpty()
                            for (rr in (rng.startRow + 1)..rng.endRow) {
                                val tk = wsCellKey(rr, cc)
                                if (topVal.isEmpty()) nc.remove(tk) else nc[tk] = topVal
                            }
                        }
                        s.copy(cells = nc)
                    }
                    onToast("Filled down ${rng.formatRef()}")
                } else if (r > 0) {
                    val aboveVal = currentSheet.cells[wsCellKey(r - 1, c)].orEmpty()
                    mutateSheet { s ->
                        val nc = s.cells.toMutableMap().apply { if (aboveVal.isEmpty()) remove(selectedKey) else put(selectedKey, aboveVal) }
                        s.copy(cells = nc)
                    }
                    formulaText = aboveVal
                    onToast("Filled down into $selectedKey")
                }
                true
            }
            'R' -> {
                if (!guardEditable()) return true
                val r = selectedRow
                val c = selectedCol
                val rng = selectedCellRange?.normalized()
                if (rng != null && rng.colCount > 1) {
                    mutateSheet { s ->
                        val nc = s.cells.toMutableMap()
                        for (rr in rng.startRow..rng.endRow) {
                            val leftVal = s.cells[wsCellKey(rr, rng.startCol)].orEmpty()
                            for (cc in (rng.startCol + 1)..rng.endCol) {
                                val tk = wsCellKey(rr, cc)
                                if (leftVal.isEmpty()) nc.remove(tk) else nc[tk] = leftVal
                            }
                        }
                        s.copy(cells = nc)
                    }
                    onToast("Filled right ${rng.formatRef()}")
                } else if (c > 0) {
                    val leftVal = currentSheet.cells[wsCellKey(r, c - 1)].orEmpty()
                    mutateSheet { s ->
                        val nc = s.cells.toMutableMap().apply { if (leftVal.isEmpty()) remove(selectedKey) else put(selectedKey, leftVal) }
                        s.copy(cells = nc)
                    }
                    formulaText = leftVal
                    onToast("Filled right into $selectedKey")
                }
                true
            }
            else -> false
        }
    }

    // Executes Excel Desktop two-stage Alt letter KeyTips (Stage 1: Tab letter, Stage 2: Tab action letter)
    fun executeAltKeyTip(rawChar: Char): Boolean {
        val ch = rawChar.uppercaseChar()
        val stageTab = altKeyTipTab
        if (stageTab == null) {
            return when (ch) {
                'F' -> { stickyAlt = false; altKeyTipTab = null; commitPendingCell(); onOpenBackstageRecent(); true }
                'H' -> { sheetsTab = WsSheetsRibbonTab.HOME; altKeyTipTab = WsSheetsRibbonTab.HOME; if (!ribbonPinned) transientRibbonOpen = true; true }
                'N' -> { sheetsTab = WsSheetsRibbonTab.INSERT; altKeyTipTab = WsSheetsRibbonTab.INSERT; if (!ribbonPinned) transientRibbonOpen = true; true }
                'D' -> { sheetsTab = WsSheetsRibbonTab.DRAW; altKeyTipTab = WsSheetsRibbonTab.DRAW; if (!ribbonPinned) transientRibbonOpen = true; true }
                'P' -> { sheetsTab = WsSheetsRibbonTab.PAGE_LAYOUT; altKeyTipTab = WsSheetsRibbonTab.PAGE_LAYOUT; if (!ribbonPinned) transientRibbonOpen = true; true }
                'M' -> { sheetsTab = WsSheetsRibbonTab.FORMULAS; altKeyTipTab = WsSheetsRibbonTab.FORMULAS; if (!ribbonPinned) transientRibbonOpen = true; true }
                'A' -> { sheetsTab = WsSheetsRibbonTab.DATA; altKeyTipTab = WsSheetsRibbonTab.DATA; if (!ribbonPinned) transientRibbonOpen = true; true }
                'R' -> { sheetsTab = WsSheetsRibbonTab.REVIEW; altKeyTipTab = WsSheetsRibbonTab.REVIEW; if (!ribbonPinned) transientRibbonOpen = true; true }
                'W' -> { sheetsTab = WsSheetsRibbonTab.VIEW; altKeyTipTab = WsSheetsRibbonTab.VIEW; if (!ribbonPinned) transientRibbonOpen = true; true }
                '=' -> { stickyAlt = false; altKeyTipTab = null; insertFormulaHelper("AUTO_SUM"); true }
                else -> false
            }
        }
        var handled = true
        when (stageTab) {
            WsSheetsRibbonTab.HOME -> when (ch) {
                'X' -> executeCtrlShortcut('X')
                'C' -> executeCtrlShortcut('C')
                'V' -> executeCtrlShortcut('V')
                'B' -> executeCtrlShortcut('B')
                'I' -> executeCtrlShortcut('I')
                'U' -> executeCtrlShortcut('U')
                'S' -> applyStyleToSelection { it.copy(strikethrough = !it.strikethrough) }
                'W' -> applyStyleToSelection { it.copy(wrapText = !it.wrapText) }
                'M' -> {
                    val rng = selectedCellRange?.normalized()
                    if (rng != null && !rng.isSingleCell && guardEditable()) {
                        mutateSheet { it.mergeCellRange(rng, centerAlign = true) }
                        onToast("Merged ${rng.formatRef()}")
                    } else {
                        onToast("Select 2+ cells to merge")
                    }
                }
                'A' -> insertFormulaHelper("AUTO_SUM")
                'G' -> applyStyleToSelection {
                    val next = !it.borderAll
                    it.copy(borderAll = next, borderMode = if (next) WsBorderMode.ALL else WsBorderMode.NONE)
                }
                else -> handled = false
            }
            WsSheetsRibbonTab.INSERT -> when (ch) {
                'P' -> onPickPicture()
                'L' -> onOpenLinkDialog(selectedKey)
                'K' -> onOpenCommentDialog(selectedKey)
                'T' -> onOpenTextBoxDialog()
                'F' -> onOpenFunctionPicker()
                else -> handled = false
            }
            WsSheetsRibbonTab.PAGE_LAYOUT -> when (ch) {
                'O' -> if (guardEditable()) mutatePageSetup {
                    val nextOrient = if (it.orientation == "Landscape") "Portrait" else "Landscape"
                    onToast("Orientation: $nextOrient")
                    it.copy(orientation = nextOrient)
                }
                'B' -> if (guardEditable()) mutatePageSetup { it.copy(pageBreaks = if (selectedRow in it.pageBreaks) it.pageBreaks - selectedRow else it.pageBreaks + selectedRow) }
                'S' -> onOpenPageSetupDialog()
                'P' -> onOpenPrintPreview()
                else -> handled = false
            }
            WsSheetsRibbonTab.FORMULAS -> when (ch) {
                'U' -> insertFormulaHelper("AUTO_SUM")
                'F' -> onOpenFunctionPicker()
                'S' -> showFormulas = !showFormulas
                'N' -> onOpenNameManager()
                else -> handled = false
            }
            WsSheetsRibbonTab.DATA -> when (ch) {
                'A' -> if (guardEditable()) { mutateSheet { it.sortByColumn(selectedCol, true) }; onToast("Sorted A–Z") }
                'Z' -> if (guardEditable()) { mutateSheet { it.sortByColumn(selectedCol, false) }; onToast("Sorted Z–A") }
                'F' -> if (guardEditable()) mutateSheet { it.copy(hasFilter = !it.hasFilter) }
                'V' -> onOpenValidationDialog()
                else -> handled = false
            }
            WsSheetsRibbonTab.REVIEW -> when (ch) {
                'C' -> onOpenCommentDialog(selectedKey)
                'P' -> mutateSheet { it.copy(isProtected = !it.isProtected) }
                else -> handled = false
            }
            WsSheetsRibbonTab.VIEW -> when (ch) {
                'N' -> onSetViewMode(WsSheetViewMode.NORMAL)
                'I' -> onSetViewMode(WsSheetViewMode.PAGE_BREAK)
                'F' -> if (guardEditable()) mutateSheet { it.copy(frozenRows = if (it.frozenRows > 0) 0 else (selectedRow + 1).coerceAtMost(10)) }
                'G' -> if (guardEditable()) mutateSheet { it.copy(showGridlines = !it.showGridlines) }
                'H' -> if (guardEditable()) mutateSheet { it.copy(showHeadings = !it.showHeadings) }
                else -> handled = false
            }
            else -> handled = false
        }
        if (handled) {
            stickyAlt = false
            altKeyTipTab = null
        }
        return handled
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
    val onSetIsInlineEditing: (Boolean) -> Unit = { editing ->
        if (editing && !isInlineEditing && !isFormulaBarFocused) {
            editingTargetRow = selectedRow
            editingTargetCol = selectedCol
            formulaOriginSheetIndex = activeSheetIndex
        }
        isInlineEditing = editing
    }
    val onSetIsFormulaBarFocused: (Boolean) -> Unit = { focused ->
        if (focused && !isFormulaBarFocused && !isInlineEditing) {
            editingTargetRow = selectedRow
            editingTargetCol = selectedCol
            formulaOriginSheetIndex = activeSheetIndex
        }
        isFormulaBarFocused = focused
    }
    val onSetIsSheetContextMenuOpen: (Boolean) -> Unit = { isSheetContextMenuOpen = it }
    val onSetFormulaText: (String) -> Unit = ::updateFormulaText
    val onSetFormulaCursorPos: (Int) -> Unit = { formulaCursorPos = it }
    val onApplyFormulaSuggestion: (String, Int) -> Unit = { text, cursor ->
        formulaText = text
        formulaCursorPos = cursor
        lastInsertedRefSpan = null
    }
    val onInsertFormulaCellRef: (String) -> Unit = ::insertFormulaCellRef
    val onSetClipboard: (String, String, WsCellStyle?) -> Unit = { valStr, computedStr, st ->
        clipboardVal = valStr
        clipboardComputed = computedStr
        clipboardStyle = st
    }
    val onSetSheetFormatPainterStyle: (WsCellStyle?) -> Unit = { sheetFormatPainterStyle = it }
    val onSetActiveDrawTool: (WsDrawTool) -> Unit = { activeDrawTool = it }
    val onSetViewMode: (WsSheetViewMode) -> Unit = { viewMode = it; if (it != WsSheetViewMode.NORMAL) setBottomChromeExpanded(true) }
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
    val onToggleStickyAlt: () -> Unit = {
        stickyAlt = !stickyAlt
        altKeyTipTab = null
    }
    val onCopyCellRangeToClipboard: (WsCellRange) -> Unit = ::copyCellRangeToClipboard
    val onCopyRowToClipboard: (Int) -> Unit = ::copyRowToClipboard
    val onCopyColToClipboard: (Int) -> Unit = ::copyColToClipboard
    val onInsertFormulaHelper: (String) -> Unit = ::insertFormulaHelper
}

internal fun wsSheetsTabKeyTip(tab: WsSheetsRibbonTab): String = when (tab) {
    WsSheetsRibbonTab.FILE -> "F"
    WsSheetsRibbonTab.HOME -> "H"
    WsSheetsRibbonTab.INSERT -> "N"
    WsSheetsRibbonTab.DRAW -> "D"
    WsSheetsRibbonTab.PAGE_LAYOUT -> "P"
    WsSheetsRibbonTab.FORMULAS -> "M"
    WsSheetsRibbonTab.DATA -> "A"
    WsSheetsRibbonTab.REVIEW -> "R"
    WsSheetsRibbonTab.VIEW -> "W"
}

