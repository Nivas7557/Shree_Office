package shree.office.officesuite

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import shree.office.ui.components.LocalSelectionTintOpacityPct
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatShapes
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import shree.office.engine.FormulaCatalog
import shree.office.engine.PrintEngine
import shree.office.engine.SheetPageBreakPlan
import shree.office.model.SheetCell
import shree.office.model.Worksheet
import shree.office.ui.components.CrystalFloatingPopup
import shree.office.ui.components.LocalExcelDelayedTapMs
import shree.office.ui.components.LocalExcelDoubleTapEnabled
import shree.office.ui.components.LocalExcelDoubleTapWindowMs
import shree.office.ui.components.LocalExcelScrollSliderTimeoutMs
import shree.office.ui.components.LocalGlassPopupsEnabled
import shree.office.ui.components.LocalTapAgainContextEnabled
import shree.office.ui.components.renderNodeScrollLayer
import shree.office.ui.components.springPressScale
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.SrinivasSignatureWatermark
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt


// Fully Dynamic Spreadsheet Grid with 190+ FormulaEngine output, Conditional Formatting,
// Data Bars, Heatmaps, Comments, Links, Checkboxes, Sparklines, Validations, Filters, Slicers,
// Precedent/Dependent Auditing, Merged Cells, Page Breaks, and live Draw/Ink-to-Shape!
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WsSheetsGrid(
    sheet: WsSheetData,
    evaluatedValues: Map<String, String>,
    pageSetup: WsPageSetup,
    selectedRow: Int,
    selectedCol: Int,
    selectedFullRow: Int?,
    selectedFullCol: Int?,
    selectAll: Boolean,
    precedents: Set<String>,
    dependents: Set<String>,
    liveFormulaText: String,
    isInlineEditing: Boolean,
    showFormulas: Boolean,
    zoomPercent: Int,
    viewMode: WsSheetViewMode,
    activeDrawTool: WsDrawTool,
    onSelectCell: (Int, Int) -> Unit,
    onStartInlineEdit: (Int, Int) -> Unit,
    onInlineTextChange: (String) -> Unit,
    onCommitInlineEdit: () -> Unit,
    onSetCellValueDirect: (row: Int, col: Int, value: String) -> Unit,
    onOpenComment: (Int, Int) -> Unit,
    onOpenLink: (String) -> Unit,
    onSelectRow: (Int) -> Unit,
    onSelectCol: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onCellAction: (action: String, row: Int, col: Int) -> Unit,
    onRowAction: (action: String, row: Int) -> Unit,
    onColAction: (action: String, col: Int) -> Unit,
    onSetFilter: (col: Int?, value: String?) -> Unit,
    onSetMultiFilter: ((col: Int?, selectedValues: Set<String>?) -> Unit)? = null,
    onAddInkStroke: (WsInkStroke) -> Unit,
    onEraseNear: (Offset) -> Unit,
    onZoomFactor: (Float) -> Unit = {},
    hasClipboard: Boolean = false,
    onUpdatePageBreak: ((isRow: Boolean, fromIdx: Int, toIdx: Int) -> Unit)? = null,
    onAddPageBreakAt: ((isRow: Boolean, idx: Int) -> Unit)? = null,
    onResetPageBreaks: (() -> Unit)? = null,
    onClearSelection: (() -> Unit)? = null,
    lastInsertRowCount: Int = 1,
    lastInsertColCount: Int = 1,
    onInsertRowsCount: ((row: Int, count: Int) -> Unit)? = null,
    onInsertColsCount: ((col: Int, count: Int) -> Unit)? = null,
    onSetRowHeight: ((row: Int, heightDp: Float) -> Unit)? = null,
    onSetColWidth: ((col: Int, widthDp: Float) -> Unit)? = null,
    selectedRowRange: IntRange? = null,
    selectedColRange: IntRange? = null,
    onSelectRowRange: ((IntRange) -> Unit)? = null,
    onSelectColRange: ((IntRange) -> Unit)? = null,
    onSetCellFillColor: ((Int, Int, Color?) -> Unit)? = null,
    onSetCellTextColor: ((Int, Int, Color?) -> Unit)? = null,
    onOpenFormatCells: ((Int, Int) -> Unit)? = null,
    onOpenHyperlink: ((Int, Int) -> Unit)? = null,
    onUpdatePrintAreaBounds: ((minRow: Int, maxRow: Int, minCol: Int, maxCol: Int) -> Unit)? = null,
    selectedCellRange: WsCellRange? = null,
    onSelectCellRange: ((WsCellRange?) -> Unit)? = null,
    onToggleOrientation: (() -> Unit)? = null,
    onCyclePaperSize: (() -> Unit)? = null,
    onCycleMarginPreset: (() -> Unit)? = null,
    onToggleFitToOnePage: (() -> Unit)? = null,
    onSetPrintAreaToSelection: (() -> Unit)? = null,
    onCopySelection: (() -> Unit)? = null,
    onMergeCellRange: ((WsCellRange) -> Unit)? = null,
    escDismissSignal: Int = 0,
    onContextMenuOpenChanged: ((Boolean) -> Unit)? = null,
    onEscKey: (() -> Unit)? = null,
    onTabKey: (() -> Unit)? = null,
    isFormulaBarFocused: Boolean = false,
    formulaCursorPos: Int = liveFormulaText.length,
    onFormulaCursorPosChange: ((Int) -> Unit)? = null,
    onInsertFormulaCellRef: ((String) -> Unit)? = null,
    editingTargetRow: Int = selectedRow,
    editingTargetCol: Int = selectedCol,
    isEditingOnOriginSheet: Boolean = true,
    originSheetName: String = sheet.name,
    onInterceptSoftChange: ((oldText: String, newText: String, newCursor: Int) -> Pair<String, Int>?)? = null,
    onBatchSetCells: ((Map<String, String>) -> Unit)? = null,
    onOffscreenEditingChanged: ((Boolean) -> Unit)? = null,
    scrollToSelectedSignal: Int = 0,
    onScrollBottomChromeVisibleChanged: ((Boolean) -> Unit)? = null,
    onScrollBottomChromeScrub: ((fraction: Float, isScrubbing: Boolean, settledVisible: Boolean?) -> Unit)? = null,
    onDragActiveChange: ((Boolean) -> Unit)? = null,
    onMutatePageSetup: (((WsPageSetup) -> WsPageSetup) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val density = LocalDensity.current
    val tapAgainEnabled = LocalTapAgainContextEnabled.current
    val doubleTapEnabled = LocalExcelDoubleTapEnabled.current
    val doubleTapWindowMs = LocalExcelDoubleTapWindowMs.current
    val delayedTapMs = LocalExcelDelayedTapMs.current
    val scrollSliderTimeoutMs = LocalExcelScrollSliderTimeoutMs.current
    val effectiveRowRange = selectedRowRange ?: selectedFullRow?.let { it..it }
    val effectiveColRange = selectedColRange ?: selectedFullCol?.let { it..it }
    val normCellRange = remember(selectedCellRange) { selectedCellRange?.normalized()?.takeUnless { it.isSingleCell } }
    val scale = (zoomPercent / 100f).coerceIn(0.5f, 2.0f)
    val defaultRowH = 24f
    val defaultColW = 74f
    val rowHeaderWidthDp = (38f * scale).dp
    val colHeaderHeightDp = (26f * scale).dp
    // Single-pass grid bounds so imported/large workbooks avoid scanning cell keys twice
    val (numRows, numCols) = remember(sheet.cells, sheet.styles, sheet.merged, sheet.rowHeightsDp, sheet.colWidthsDp) {
        sheet.effectiveGridBounds()
    }

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val livePoints = remember { mutableStateListOf<Offset>() }

    // English: 1:1 scroll-linked relative deck collapse: scrolling down rolls the deck away progressively,
    // reversing up immediately rolls it back in parallel with the finger, and stopping settles smoothly.
    // Driven strictly by vScroll.value deltas so dispatchRawDelta 2D pan, fling, and auto-scroll all work identically.
    val latestOnBottomChromeChanged by rememberUpdatedState(onScrollBottomChromeVisibleChanged)
    val latestOnBottomChromeScrub by rememberUpdatedState(onScrollBottomChromeScrub)
    LaunchedEffect(vScroll, viewMode, density) {
        if (viewMode != WsSheetViewMode.NORMAL) {
            latestOnBottomChromeScrub?.invoke(1f, false, true)
            latestOnBottomChromeChanged?.invoke(true)
            return@LaunchedEffect
        }
        val travelPx = with(density) { 156.dp.toPx() }.coerceAtLeast(180f)
        var lastScrollY = vScroll.value
        var lastMaxY = vScroll.maxValue
        var curFraction = 1f
        var lastDir = 1 // +1 opening, -1 closing
        var lastVisible = true
        var settleJob: Job? = null

        snapshotFlow { vScroll.value to vScroll.maxValue }
            .distinctUntilChanged()
            .collect { (curY, curMaxY) ->
                // English: Guard against layout-resize feedback loop when bottom deck shrinks near maxValue.
                if (curMaxY < lastMaxY) {
                    lastScrollY = (lastScrollY + (curMaxY - lastMaxY)).coerceAtLeast(0)
                }
                val dy = curY - lastScrollY
                lastScrollY = curY
                lastMaxY = curMaxY

                val scrubCb = latestOnBottomChromeScrub
                if (scrubCb != null) {
                    if (curY <= 16) {
                        settleJob?.cancel()
                        if (curFraction < 0.999f || !lastVisible) {
                            curFraction = 1f
                            lastVisible = true
                            lastDir = 1
                            scrubCb(1f, false, true)
                        }
                    } else if (dy != 0) {
                        val nextFrac = (curFraction - dy / travelPx).coerceIn(0f, 1f)
                        lastDir = if (dy > 0) -1 else 1
                        if (abs(nextFrac - curFraction) > 0.002f) {
                            curFraction = nextFrac
                            lastVisible = curFraction >= 0.5f
                            scrubCb(curFraction, true, null)
                        }
                        // English: Once scroll deltas pause for 180ms, gently settle any partially rolled deck with spring physics.
                        settleJob?.cancel()
                        val frozenFrac = curFraction
                        val frozenDir = lastDir
                        settleJob = launch {
                            delay(180L)
                            val settleOpen = when {
                                frozenFrac <= 0.08f -> false
                                frozenFrac >= 0.92f -> true
                                frozenDir < 0 && frozenFrac < 0.72f -> false
                                frozenDir > 0 && frozenFrac > 0.28f -> true
                                else -> frozenFrac >= 0.5f
                            }
                            curFraction = if (settleOpen) 1f else 0f
                            lastVisible = settleOpen
                            latestOnBottomChromeScrub?.invoke(curFraction, false, settleOpen)
                        }
                    }
                } else {
                    val nextVisible = when {
                        curY <= 28 -> true
                        dy >= 42 -> false
                        dy <= -28 -> true
                        else -> lastVisible
                    }
                    if (nextVisible != lastVisible) {
                        lastVisible = nextVisible
                        latestOnBottomChromeChanged?.invoke(nextVisible)
                    }
                }
            }
    }

    var contextCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var contextRow by remember { mutableStateOf<Int?>(null) }
    var contextCol by remember { mutableStateOf<Int?>(null) }
    var openFilterCol by remember { mutableStateOf<Int?>(null) }
    var openValidationKey by remember { mutableStateOf<String?>(null) }
    var showQuickPageLayoutMenu by remember { mutableStateOf(false) }
    var activeResizingCol by remember { mutableStateOf<Pair<Int, Float>?>(null) }
    var activeResizingRow by remember { mutableStateOf<Pair<Int, Float>?>(null) }

    LaunchedEffect(escDismissSignal) {
        if (escDismissSignal > 0) {
            contextCell = null
            contextRow = null
            contextCol = null
            openFilterCol = null
            openValidationKey = null
            showQuickPageLayoutMenu = false
        }
    }

    LaunchedEffect(contextCell, contextRow, contextCol, openFilterCol, openValidationKey) {
        onContextMenuOpenChanged?.invoke(
            contextCell != null || contextRow != null || contextCol != null || openFilterCol != null || openValidationKey != null
        )
    }

    val inlineFocus = remember { FocusRequester() }

    // Precompute conditional formatting stats only when rules exist to skip full-sheet scans on normal edits
    val allNums = remember(sheet.cells, evaluatedValues, sheet.condRules) {
        if (sheet.condRules.isEmpty()) emptyList()
        else sheet.cells.keys.mapNotNull { k -> (evaluatedValues[k] ?: sheet.cells[k])?.toDoubleOrNull() }
    }
    val maxAll = remember(allNums) { allNums.maxOrNull() ?: 1.0 }
    val minAll = remember(allNums) { allNums.minOrNull() ?: 0.0 }
    val top3Cutoff = remember(allNums) {
        if (allNums.isEmpty()) Double.MAX_VALUE else allNums.sortedDescending().getOrNull(2) ?: Double.MAX_VALUE
    }
    // Precompute cell->merge lookup once per sheet.merged update with strict bounds against malformed Excel merges
    val mergedAt = remember(sheet.merged, numRows, numCols) {
        buildMap<Long, WsMergedRegion> {
            val maxR = (numRows - 1).coerceAtLeast(0)
            val maxC = (numCols - 1).coerceAtLeast(0)
            var totalIndexed = 0
            for (m in sheet.merged) {
                val sr = minOf(m.startRow, m.endRow).coerceIn(0, maxR)
                val er = maxOf(m.startRow, m.endRow).coerceIn(sr, maxR)
                val sc = minOf(m.startCol, m.endCol).coerceIn(0, maxC)
                val ec = maxOf(m.startCol, m.endCol).coerceIn(sc, maxC)
                val rCount = (er - sr + 1).coerceAtMost(2_000)
                val cCount = (ec - sc + 1).coerceAtMost(256)
                for (mr in sr until (sr + rCount).coerceAtMost(maxR + 1)) {
                    for (mc in sc until (sc + cCount).coerceAtMost(maxC + 1)) {
                        if (totalIndexed >= 50_000) return@buildMap
                        put((mr.toLong() shl 20) or (mc.toLong() and 0xFFFFFL), m)
                        totalIndexed++
                    }
                }
            }
        }
    }
    // Extract active formula references once per formula text change rather than inside the cell grid loop
    val liveFormulaRefs = remember(liveFormulaText) {
        if (liveFormulaText.trimStart().startsWith("=")) extractFormulaRefHighlights(liveFormulaText)
        else emptyList()
    }

    // Determine visible rows based on hiddenRows, collapsed groups, AutoFilter, Slicer, and advancedFilters
    val visibleRows = remember(
        numRows,
        sheet.cells,
        sheet.hasFilter,
        sheet.filterHeaderRow,
        sheet.filterColumn,
        sheet.filterValue,
        sheet.filterQuery,
        sheet.filterSelectedValues,
        sheet.advancedFilters,
        sheet.slicerColumn,
        sheet.hiddenRows,
        sheet.groupedRows,
        sheet.groupCollapsed,
        evaluatedValues
    ) {
        computeVisibleSheetRows(sheet, numRows, evaluatedValues)
    }

    // Compute Page Break Plan in both PAGE_BREAK and PAGE_LAYOUT modes; key on cell keys (not values) so typing never rebuilds breaks
    val needsPagePlan = viewMode == WsSheetViewMode.PAGE_BREAK || viewMode == WsSheetViewMode.PAGE_LAYOUT
    val populatedBoundsKey = remember(sheet.cells.keys, needsPagePlan) {
        if (!needsPagePlan) 0 to 0
        else {
            var mr = 0
            var mc = 0
            sheet.cells.keys.forEach { k ->
                val parsed = wsParseCellKey(k)
                if (parsed != null) {
                    if (parsed.first > mr) mr = parsed.first
                    if (parsed.second > mc) mc = parsed.second
                }
            }
            mr to mc
        }
    }
    val breakPlan = remember(
        numRows,
        numCols,
        populatedBoundsKey,
        sheet.colWidthsDp,
        sheet.rowHeightsDp,
        sheet.hiddenRows,
        pageSetup,
        needsPagePlan
    ) {
        if (!needsPagePlan) {
            SheetPageBreakPlan(
                colBreakAfter = emptySet(),
                rowBreakAfter = emptySet(),
                colChunks = emptyList(),
                rowChunks = emptyList(),
                printMinRow = 0,
                printMaxRow = (numRows - 1).coerceAtLeast(0),
                printMinCol = 0,
                printMaxCol = (numCols - 1).coerceAtLeast(0),
                colsPerPage = numCols,
                rowsPerPage = numRows,
                totalPages = 1,
                pageLabel = "Page 1"
            )
        } else {
            val stubCells = mapOf(wsCellKey(populatedBoundsKey.first, populatedBoundsKey.second) to SheetCell())
            val modelSheet = Worksheet(
                id = sheet.id,
                name = sheet.name,
                rowCount = numRows,
                colCount = numCols,
                cells = stubCells,
                colWidthsDp = sheet.colWidthsDp,
                rowHeightsDp = sheet.rowHeightsDp,
                hiddenRows = sheet.hiddenRows,
                pageSetup = pageSetup.toSheetPageSetup()
            )
            PrintEngine.computeSheetPageBreakPlan(
                sheet = modelSheet,
                baseColWidthDp = defaultColW,
                baseRowHeightDp = defaultRowH,
                effectiveRowCount = numRows
            )
        }
    }

    Column(modifier = modifier.background(p.gridBg)) {
        // Protected sheet indicator strip
        if (sheet.isProtected) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFEF3C7))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "Protected Sheet • Read-only (Review -> Protect Sheet to unlock)",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF92400E)
                )
            }
            HorizontalDivider(thickness = 0.6.dp, color = Color(0xFFF59E0B).copy(alpha = 0.4f))
        }

        // Real interactive Page Layout Header banner reflecting live setup & opening Page Setup on tap
        if (viewMode == WsSheetViewMode.PAGE_LAYOUT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surfaceBg)
                    .clickable { onCellAction("PAGE_SETUP", selectedRow, selectedCol) }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = sheet.headerText.ifBlank {
                        val scaleLbl = if (pageSetup.fitWidthPages > 0 || pageSetup.fitHeightPages > 0) {
                            "Fit ${if (pageSetup.fitWidthPages > 0) pageSetup.fitWidthPages else "Auto"}×${if (pageSetup.fitHeightPages > 0) pageSetup.fitHeightPages else "Auto"}"
                        } else "${pageSetup.fitScalePct}%"
                        "${sheet.name}  •  ${pageSetup.paperSize} ${pageSetup.orientation}  •  ${pageSetup.marginPreset}  •  $scaleLbl"
                    },
                    fontSize = 10.sp,
                    color = p.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(p.themeAccent.copy(alpha = 0.14f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = "Page Setup", tint = p.themeAccent, modifier = Modifier.size(12.dp))
                    Text("Setup", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = p.themeAccent)
                }
            }
            if (pageSetup.printTitleRows.isNotBlank() || pageSetup.printTitleCols.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.themeAccent.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pageSetup.printTitleRows.isNotBlank()) {
                        Text("Repeat Rows: ${pageSetup.printTitleRows}", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = p.themeAccent)
                    }
                    if (pageSetup.printTitleCols.isNotBlank()) {
                        Text("Repeat Cols: ${pageSetup.printTitleCols}", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = p.themeAccent)
                    }
                }
            }
            HorizontalDivider(thickness = 0.6.dp, color = p.divider)
        } else if (viewMode == WsSheetViewMode.PAGE_BREAK) {
            WsSheetsPageBreakHudStrip(
                breakPlan = breakPlan,
                pageSetup = pageSetup,
                selectedRow = selectedRow,
                selectedCol = selectedCol,
                onToggleOrientation = onToggleOrientation,
                onCyclePaperSize = onCyclePaperSize,
                onCycleMarginPreset = onCycleMarginPreset,
                onToggleFitToOnePage = onToggleFitToOnePage,
                onSetPrintAreaToSelection = onSetPrintAreaToSelection,
                onAddPageBreakAt = onAddPageBreakAt,
                onResetPageBreaks = onResetPageBreaks,
                onOpenPageSetup = { onCellAction("PAGE_SETUP", selectedRow, selectedCol) },
                onMutatePageSetup = onMutatePageSetup
            )
        }

        // Precompute exact cumulative column & row coordinates shared by headers, grid overlays, resize guides, and range handles
        val colWidthsScaled = remember(numCols, sheet.colWidthsDp, sheet.hiddenCols, sheet.groupedCols, sheet.colGroupCollapsed, scale) {
            List(numCols) { cc ->
                if (cc in sheet.hiddenCols || (sheet.colGroupCollapsed && cc in sheet.groupedCols)) 0f
                else (sheet.colWidthsDp[cc] ?: defaultColW) * scale
            }
        }
        val colLeftOffsetsDp = remember(colWidthsScaled) {
            val list = FloatArray(colWidthsScaled.size + 1)
            var acc = 0f
            colWidthsScaled.forEachIndexed { i, w ->
                list[i] = acc
                acc += w
            }
            list[colWidthsScaled.size] = acc
            list
        }
        val rowHeightsScaled = remember(visibleRows, sheet.rowHeightsDp, scale) {
            visibleRows.map { rr -> (sheet.rowHeightsDp[rr] ?: defaultRowH) * scale }
        }
        val rowTopOffsetsDp = remember(rowHeightsScaled) {
            val list = FloatArray(rowHeightsScaled.size + 1)
            var acc = 0f
            rowHeightsScaled.forEachIndexed { i, h ->
                list[i] = acc
                acc += h
            }
            list[rowHeightsScaled.size] = acc
            list
        }
        val visibleRowIndexMap = remember(visibleRows) {
            visibleRows.withIndex().associate { (visIdx, rr) -> rr to visIdx }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Sticky Column Header Row
                if (sheet.showHeadings) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(colHeaderHeightDp)
                            .background(p.gridHeaderBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(rowHeaderWidthDp)
                                .height(colHeaderHeightDp)
                                .background(if (selectAll) p.gridHeaderSelectedBg else p.gridHeaderBg)
                                .border(0.5.dp, p.gridLine)
                                .clickable(onClick = onSelectAll)
                                .testTag("ws_select_all_corner"),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            Canvas(Modifier.size(8.dp).padding(1.dp)) {
                                val tri = Path().apply {
                                    moveTo(size.width, 0f)
                                    lineTo(size.width, size.height)
                                    lineTo(0f, size.height)
                                    close()
                                }
                                drawPath(tri, color = if (selectAll) p.themeAccent else p.strongDivider)
                            }
                        }

                        val isColVisible: (Int) -> Boolean = { cc -> colWidthsScaled.getOrElse(cc) { 0f } > 0.01f }
                        val visibleGroupedCols = remember(numCols, sheet.groupedCols, colWidthsScaled) {
                            sheet.groupedCols.filter { it in 0 until numCols && colWidthsScaled.getOrElse(it) { 0f } > 0.01f }
                        }
                        val minVisGroupedCol = visibleGroupedCols.minOrNull()
                        val maxVisGroupedCol = visibleGroupedCols.maxOrNull()
                        val colExpandAnchor = remember(numCols, sheet.groupedCols, sheet.colGroupCollapsed, colWidthsScaled) {
                            if (!sheet.colGroupCollapsed || sheet.groupedCols.isEmpty()) null
                            else {
                                val minG = sheet.groupedCols.minOrNull() ?: 0
                                (0 until numCols).lastOrNull { it < minG && isColVisible(it) }
                                    ?: (0 until numCols).firstOrNull { isColVisible(it) }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.renderNodeScrollLayer().horizontalScroll(hScroll)) {
                                Row {
                                    for (c in 0 until numCols) {
                                        if (colWidthsScaled.getOrElse(c) { 0f } <= 0.01f) continue
                                    val rawColW = sheet.colWidthsDp[c] ?: defaultColW
                                    val colW = (rawColW * scale).dp
                                    val isInBlueColRange = effectiveColRange != null && c in effectiveColRange
                                    val isInCellRangeCol = normCellRange != null && c in normCellRange.startCol..normCellRange.endCol
                                    val isSelectedCol = c == selectedCol || isInCellRangeCol || isInBlueColRange || selectAll
                                    val isFullBlueCol = isInBlueColRange || selectAll
                                    val blueColTint = Color(0xFF2563EB)
                                    val headerTintAlpha = LocalSelectionTintOpacityPct.current.coerceIn(1, 30) / 100f
                                    val isColGrouped = c in sheet.groupedCols
                                    val showColCollapseBadge = isColGrouped && !sheet.colGroupCollapsed && c == minVisGroupedCol
                                    val showColExpandBadge = sheet.colGroupCollapsed && c == colExpandAnchor
                                    val showColResizeGrip = if (effectiveColRange != null) c == effectiveColRange.last else c == selectedCol
                                    val isColBreakEdge = viewMode == WsSheetViewMode.PAGE_BREAK &&
                                        (c in breakPlan.manualColBreakAfter || c in breakPlan.autoColBreakAfter || c in breakPlan.paperEdgeCols)
                                    var colDragAccumPx by remember(c) { mutableFloatStateOf(0f) }
                                    val latestRawColW by rememberUpdatedState(rawColW)
                                    Box(
                                        contentAlignment = Alignment.BottomCenter,
                                        modifier = Modifier.zIndex(if (showColResizeGrip || isColBreakEdge) 6f else 0f)
                                    ) {
                                        Box(modifier = Modifier.width(colW).height(colHeaderHeightDp)) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        when {
                                                            isFullBlueCol -> blueColTint.copy(alpha = headerTintAlpha)
                                                            isSelectedCol -> p.gridHeaderSelectedBg
                                                            else -> p.gridHeaderBg
                                                        }
                                                    )
                                                    .border(
                                                        width = if (isFullBlueCol) 1.15.dp else 0.5.dp,
                                                        color = if (isFullBlueCol) blueColTint.copy(alpha = 0.88f) else p.gridLine
                                                    )
                                                    .then(
                                                        if (isColGrouped && !sheet.colGroupCollapsed) {
                                                            Modifier.drawBehind {
                                                                val lineY = 2.5.dp.toPx()
                                                                val lineColor = p.themeAccent
                                                                val stroke = 1.8.dp.toPx()
                                                                drawLine(lineColor, Offset(0f, lineY), Offset(size.width, lineY), strokeWidth = stroke)
                                                                if (c == minVisGroupedCol) {
                                                                    drawLine(lineColor, Offset(1f, lineY), Offset(1f, lineY + 5.dp.toPx()), strokeWidth = stroke)
                                                                }
                                                                if (c == maxVisGroupedCol) {
                                                                    drawLine(lineColor, Offset(size.width - 1f, lineY), Offset(size.width - 1f, lineY + 5.dp.toPx()), strokeWidth = stroke)
                                                                }
                                                            }
                                                        } else Modifier
                                                    )
                                                    .combinedClickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = {
                                                            if (tapAgainEnabled && effectiveColRange != null && c in effectiveColRange && effectiveColRange.first == effectiveColRange.last) {
                                                                contextCol = c
                                                            } else {
                                                                onSelectCol(c)
                                                            }
                                                        },
                                                        onLongClick = {
                                                            if (effectiveColRange == null || c !in effectiveColRange) {
                                                                onSelectCol(c)
                                                            }
                                                            contextCol = c
                                                        }
                                                    )
                                                    .padding(horizontal = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = wsColLetter(c),
                                                    fontSize = (11f * scale).sp,
                                                    fontWeight = if (isSelectedCol) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = when {
                                                        isFullBlueCol -> if (p.isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                                                        isSelectedCol -> p.themeAccent
                                                        else -> p.gridTextSecondary
                                                    },
                                                    modifier = Modifier.padding(top = if (showColCollapseBadge || showColExpandBadge) 9.dp else 0.dp)
                                                )
                                            }
                                            // Desktop Excel-style elevated floating column outline level toggle badge
                                            if (showColCollapseBadge || showColExpandBadge) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopCenter)
                                                        .padding(top = 1.dp)
                                                        .minimumInteractiveComponentSize()
                                                        .clickable { onColAction("TOGGLE_GROUP_COLS", c) }
                                                        .testTag("ws_col_group_toggle_$c"),
                                                    contentAlignment = Alignment.TopCenter
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(13.dp)
                                                            .shadow(2.dp, RoundedCornerShape(3.dp))
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(if (showColExpandBadge) p.themeAccent else p.elevatedBg)
                                                            .border(1.dp, p.themeAccent, RoundedCornerShape(3.dp)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = if (showColExpandBadge) "+" else "−",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (showColExpandBadge) Color.White else p.themeAccent,
                                                            lineHeight = 10.sp
                                                        )
                                                    }
                                                }
                                            }
                                            // Double-rail <=> column resize arrow straddling the right border seam without covering the letter
                                            if (showColResizeGrip && !isColBreakEdge && onSetColWidth != null) {
                                                var resizeStartW by remember(c) { mutableFloatStateOf(rawColW) }
                                                var resizeAccumPx by remember(c) { mutableFloatStateOf(0f) }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.CenterEnd)
                                                        .width(24.dp)
                                                        .fillMaxHeight()
                                                        .graphicsLayer { translationX = 12.dp.toPx() }
                                                        .combinedClickable(
                                                            onClick = {},
                                                            onDoubleClick = { onColAction("AUTOFIT", c) }
                                                        )
                                                        .pointerInput(c, scale) {
                                                            detectHorizontalDragGestures(
                                                                onDragStart = {
                                                                    resizeStartW = latestRawColW
                                                                    resizeAccumPx = 0f
                                                                    activeResizingCol = c to latestRawColW
                                                                },
                                                                onHorizontalDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    resizeAccumPx += dragAmount
                                                                    val deltaDp = resizeAccumPx / density.density / scale
                                                                    val nextW = (resizeStartW + deltaDp).coerceIn(36f, 280f)
                                                                    activeResizingCol = c to nextW
                                                                    onSetColWidth(c, nextW)
                                                                },
                                                                onDragEnd = { activeResizingCol = null },
                                                                onDragCancel = { activeResizingCol = null }
                                                            )
                                                        }
                                                        .testTag("ws_col_resize_arrows_$c"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val colArrowTint = if (isFullBlueCol) blueColTint else p.themeAccent
                                                    val colHalo = if (p.isDark) Color.Black.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.94f)
                                                    Canvas(modifier = Modifier.width(15.dp).height(14.dp)) {
                                                        val cy = size.height / 2f
                                                        val cx = size.width / 2f
                                                        val x0 = 1.4f
                                                        val x1 = size.width - 1.4f
                                                        val headX = 3.5f
                                                        val headY = 3.6f
                                                        val rail = 1.7f
                                                        // Contrasting halo
                                                        drawLine(colHalo, Offset(x0 + 2.2f, cy - rail), Offset(x1 - 2.2f, cy - rail), strokeWidth = 3.2f, cap = StrokeCap.Round)
                                                        drawLine(colHalo, Offset(x0 + 2.2f, cy + rail), Offset(x1 - 2.2f, cy + rail), strokeWidth = 3.2f, cap = StrokeCap.Round)
                                                        drawLine(colHalo, Offset(cx, cy - 4.4f), Offset(cx, cy + 4.4f), strokeWidth = 3.0f, cap = StrokeCap.Round)
                                                        drawLine(colHalo, Offset(x0 + headX, cy - headY), Offset(x0, cy), strokeWidth = 3.4f, cap = StrokeCap.Round)
                                                        drawLine(colHalo, Offset(x0 + headX, cy + headY), Offset(x0, cy), strokeWidth = 3.4f, cap = StrokeCap.Round)
                                                        drawLine(colHalo, Offset(x1 - headX, cy - headY), Offset(x1, cy), strokeWidth = 3.4f, cap = StrokeCap.Round)
                                                        drawLine(colHalo, Offset(x1 - headX, cy + headY), Offset(x1, cy), strokeWidth = 3.4f, cap = StrokeCap.Round)
                                                        // Double-rail <=> resize glyph with center seam divider
                                                        drawLine(colArrowTint, Offset(x0 + 2.2f, cy - rail), Offset(x1 - 2.2f, cy - rail), strokeWidth = 1.45f, cap = StrokeCap.Round)
                                                        drawLine(colArrowTint, Offset(x0 + 2.2f, cy + rail), Offset(x1 - 2.2f, cy + rail), strokeWidth = 1.45f, cap = StrokeCap.Round)
                                                        drawLine(colArrowTint, Offset(cx, cy - 4.2f), Offset(cx, cy + 4.2f), strokeWidth = 1.35f, cap = StrokeCap.Round)
                                                        drawLine(colArrowTint, Offset(x0 + headX, cy - headY), Offset(x0, cy), strokeWidth = 1.75f, cap = StrokeCap.Round)
                                                        drawLine(colArrowTint, Offset(x0 + headX, cy + headY), Offset(x0, cy), strokeWidth = 1.75f, cap = StrokeCap.Round)
                                                        drawLine(colArrowTint, Offset(x1 - headX, cy - headY), Offset(x1, cy), strokeWidth = 1.75f, cap = StrokeCap.Round)
                                                        drawLine(colArrowTint, Offset(x1 - headX, cy + headY), Offset(x1, cy), strokeWidth = 1.75f, cap = StrokeCap.Round)
                                                    }
                                                }
                                            }
                                        }
                                        if (contextCol == c) {
                                            WsSheetsColContextMenu(
                                                col = c,
                                                expanded = true,
                                                initialColWidthDp = sheet.colWidthsDp[c] ?: defaultColW,
                                                lastInsertColCount = lastInsertColCount,
                                                hasClipboard = hasClipboard,
                                                showClearSelection = effectiveColRange != null || selectAll,
                                                selectedColRange = effectiveColRange,
                                                isFrozenAtCol = sheet.frozenCols > 0 && sheet.frozenCols >= c + 1,
                                                isFilteredOnCol = sheet.hasFilter && sheet.filterColumn == c && (sheet.filterValue != null || sheet.filterSelectedValues != null || sheet.filterQuery != null),
                                                hasHiddenCols = sheet.hiddenCols.isNotEmpty(),
                                                isColGrouped = c in sheet.groupedCols,
                                                hasGroupedCols = sheet.groupedCols.isNotEmpty(),
                                                isColGroupCollapsed = sheet.colGroupCollapsed,
                                                onDismiss = { contextCol = null },
                                                onColAction = onColAction,
                                                onInsertColsCount = onInsertColsCount,
                                                onSetColWidth = onSetColWidth,
                                                onClearSelection = onClearSelection
                                            )
                                        }
                                        if (openFilterCol == c) {
                                            CrystalFloatingPopup(expanded = true, onDismissRequest = { openFilterCol = null }) {
                                                WsDesktopFilterPopover(
                                                    sheet = sheet,
                                                    col = c,
                                                    evaluatedValues = evaluatedValues,
                                                    onApplyMultiFilter = { targetCol, values ->
                                                        if (onSetMultiFilter != null) {
                                                            onSetMultiFilter(targetCol, values)
                                                        } else {
                                                            onSetFilter(targetCol, values?.firstOrNull())
                                                        }
                                                    },
                                                    onSortCol = { targetCol, asc ->
                                                        onColAction(if (asc) "SORT_ASC" else "SORT_DESC", targetCol)
                                                    },
                                                    onClearFilter = {
                                                        if (onSetMultiFilter != null) {
                                                            onSetMultiFilter(null, null)
                                                        } else {
                                                            onSetFilter(null, null)
                                                        }
                                                    },
                                                    onDismiss = { openFilterCol = null }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            }
                            // Pinned sticky column headers overlay for frozen left columns so letters stay fixed while scrolling horizontally
                            val fColsHdr = sheet.frozenCols.coerceIn(0, numCols)
                            if (fColsHdr > 0 && hScroll.value > 0) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .height(colHeaderHeightDp)
                                        .background(p.gridHeaderBg)
                                        .zIndex(12f)
                                ) {
                                    for (c in 0 until fColsHdr) {
                                        val wScaled = colWidthsScaled.getOrElse(c) { 0f }
                                        if (wScaled <= 0.01f) continue
                                        val isSelCol = c == selectedCol || selectAll || (effectiveColRange != null && c in effectiveColRange)
                                        Box(
                                            modifier = Modifier
                                                .width(wScaled.dp)
                                                .height(colHeaderHeightDp)
                                                .background(if (isSelCol) p.gridHeaderSelectedBg else p.gridHeaderBg)
                                                .border(0.5.dp, p.gridLine)
                                                .clickable { onSelectCol(c) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = wsColLetter(c),
                                                fontSize = (11f * scale).sp,
                                                fontWeight = if (isSelCol) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isSelCol) p.themeAccent else p.gridTextSecondary
                                            )
                                        }
                                    }
                                    // Vertical accent divider marking frozen column boundary in header bar
                                    Box(Modifier.width(2.dp).fillMaxHeight().background(p.themeAccent.copy(alpha = 0.78f)))
                                }
                            }
                        }
                    }
                }

                // Scrollable Grid Rows windowed to active viewport height with simultaneous 2D pan gesture
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .wsSheet2DPanGesture(
                            enabled = activeDrawTool == WsDrawTool.SELECT,
                            hScroll = hScroll,
                            vScroll = vScroll
                        )
                ) {
                    val viewportHeightDp = maxHeight.value
                    val viewportWidthDp = (maxWidth.value - rowHeaderWidthDp.value).coerceAtLeast(100f)

                    // Smoothly scroll the actively edited cell into view when IME opens/resizes viewport and prevent spurious "Off-screen" flashes
                    var isSettlingImeViewport by remember { mutableStateOf(false) }
                    LaunchedEffect(isInlineEditing, isFormulaBarFocused) {
                        if (isInlineEditing || isFormulaBarFocused) {
                            isSettlingImeViewport = true
                            delay(520L)
                            isSettlingImeViewport = false
                        } else {
                            isSettlingImeViewport = false
                        }
                    }
                    LaunchedEffect(isInlineEditing, isFormulaBarFocused, viewportHeightDp, viewportWidthDp, selectedRow, selectedCol, isEditingOnOriginSheet) {
                        if ((isInlineEditing || isFormulaBarFocused) && isEditingOnOriginSheet && isSettlingImeViewport) {
                            val visIdx = visibleRowIndexMap[selectedRow] ?: 0
                            val cellTop = rowTopOffsetsDp.getOrElse(visIdx) { 0f }
                            val cellBot = rowTopOffsetsDp.getOrElse(visIdx + 1) { cellTop + defaultRowH }
                            val cellLeft = colLeftOffsetsDp.getOrElse(selectedCol) { 0f }
                            val cellRight = colLeftOffsetsDp.getOrElse(selectedCol + 1) { cellLeft + defaultColW }
                            val scrollTopDp = with(density) { vScroll.value.toDp().value }
                            val scrollBotDp = scrollTopDp + viewportHeightDp
                            val scrollLeftDp = with(density) { hScroll.value.toDp().value }
                            val scrollRightDp = scrollLeftDp + viewportWidthDp
                            if (cellBot > scrollBotDp - 8f || cellTop < scrollTopDp + 4f) {
                                val targetYDp = (cellTop - viewportHeightDp * 0.42f).coerceAtLeast(0f)
                                vScroll.animateScrollTo(with(density) { targetYDp.dp.roundToPx() })
                            }
                            if (cellRight > scrollRightDp - 8f || cellLeft < scrollLeftDp + 4f) {
                                val targetXDp = (cellLeft - viewportWidthDp * 0.25f).coerceAtLeast(0f)
                                hScroll.animateScrollTo(with(density) { targetXDp.dp.roundToPx() })
                            }
                        }
                    }

                    // Report whether the actively edited cell is scrolled outside the visible viewport
                    val isSelectedOffscreen by remember(
                        editingTargetRow, editingTargetCol, isInlineEditing, isFormulaBarFocused, isEditingOnOriginSheet,
                        isSettlingImeViewport, colLeftOffsetsDp, rowTopOffsetsDp, visibleRowIndexMap, viewportHeightDp, viewportWidthDp
                    ) {
                        derivedStateOf {
                            if ((!isInlineEditing && !isFormulaBarFocused) || !isEditingOnOriginSheet || isSettlingImeViewport) false
                            else {
                                val scrollTopDp = with(density) { vScroll.value.toDp().value }
                                val scrollBotDp = scrollTopDp + viewportHeightDp
                                val scrollLeftDp = with(density) { hScroll.value.toDp().value }
                                val scrollRightDp = scrollLeftDp + viewportWidthDp
                                val visIdx = visibleRowIndexMap[editingTargetRow] ?: 0
                                val cellTop = rowTopOffsetsDp.getOrElse(visIdx) { 0f }
                                val cellBot = rowTopOffsetsDp.getOrElse(visIdx + 1) { cellTop + defaultRowH }
                                val cellLeft = colLeftOffsetsDp.getOrElse(editingTargetCol) { 0f }
                                val cellRight = colLeftOffsetsDp.getOrElse(editingTargetCol + 1) { cellLeft + defaultColW }
                                cellBot < scrollTopDp + 4f || cellTop > scrollBotDp - 4f ||
                                    cellRight < scrollLeftDp + 4f || cellLeft > scrollRightDp - 4f
                            }
                        }
                    }
                    val latestOnOffscreenChanged by rememberUpdatedState(onOffscreenEditingChanged)
                    LaunchedEffect(isSelectedOffscreen) {
                        latestOnOffscreenChanged?.invoke(isSelectedOffscreen)
                    }

                    LaunchedEffect(scrollToSelectedSignal) {
                        if (scrollToSelectedSignal > 0) {
                            val visIdx = visibleRowIndexMap[selectedRow] ?: 0
                            val targetYDp = (rowTopOffsetsDp.getOrElse(visIdx) { 0f } - viewportHeightDp * 0.35f).coerceAtLeast(0f)
                            val targetXDp = (colLeftOffsetsDp.getOrElse(selectedCol) { 0f } - viewportWidthDp * 0.25f).coerceAtLeast(0f)
                            vScroll.animateScrollTo(with(density) { targetYDp.dp.roundToPx() })
                            hScroll.animateScrollTo(with(density) { targetXDp.dp.roundToPx() })
                        }
                    }

                    // Quantized 8-row chunk windowing with 14-row overscan eliminates vertical recomposition & jitter
                    val visWindow by remember(visibleRows, rowTopOffsetsDp, viewportHeightDp, sheet.merged) {
                        derivedStateOf {
                            if (visibleRows.isEmpty()) 0..-1
                            else {
                                val scrollTopDp = with(density) { vScroll.value.toDp().value }
                                val scrollBotDp = scrollTopDp + viewportHeightDp
                                val startIdx = wsFindRowIndexAtOffsetDp(rowTopOffsetsDp, visibleRows.size, scrollTopDp)
                                val endIdx = wsFindRowIndexAtOffsetDp(rowTopOffsetsDp, visibleRows.size, scrollBotDp)
                                val rawS = (startIdx - 14).coerceAtLeast(0)
                                var s = (rawS / 8) * 8
                                val rawE = (endIdx + 14).coerceAtMost(visibleRows.lastIndex)
                                val e = ((rawE / 8) * 8 + 7).coerceAtMost(visibleRows.lastIndex)
                                // Keep origin row in window when a vertical merge spans across the top window boundary
                                if (sheet.merged.isNotEmpty() && s > 0) {
                                    val firstRow = visibleRows[s]
                                    sheet.merged.forEach { m ->
                                        if (m.startRow < firstRow && m.endRow >= firstRow) {
                                            val mIdx = visibleRowIndexMap[m.startRow]
                                            if (mIdx != null && mIdx < s) s = mIdx
                                        }
                                    }
                                }
                                s..e
                            }
                        }
                    }
                    val windowRows = remember(visibleRows, visWindow) {
                        if (visWindow.isEmpty()) emptyList() else visibleRows.subList(visWindow.first, visWindow.last + 1)
                    }
                    val topSpacerDp = remember(rowTopOffsetsDp, visWindow) {
                        if (visWindow.isEmpty()) 0f.dp else rowTopOffsetsDp[visWindow.first.coerceIn(0, rowTopOffsetsDp.lastIndex)].dp
                    }
                    val bottomSpacerDp = remember(rowTopOffsetsDp, visWindow) {
                        if (visWindow.isEmpty()) 0f.dp
                        else (rowTopOffsetsDp[rowTopOffsetsDp.lastIndex] - rowTopOffsetsDp[(visWindow.last + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)]).coerceAtLeast(0f).dp
                    }

                    // English: Suppress static border and per-cell selection tint recomposition while WsFixedViewportRangeDragOverlay renders the 120fps Canvas preview.
                    var isRangeOverlayDragging by remember { mutableStateOf(false) }
                    Row(modifier = Modifier.fillMaxSize().renderNodeScrollLayer().verticalScroll(vScroll, enabled = false)) {
                        if (sheet.showHeadings) {
                            WsSheetsRowHeadersColumn(
                                sheet = sheet,
                                pageSetup = pageSetup,
                                breakPlan = breakPlan,
                                windowRows = windowRows,
                                visibleRows = visibleRows,
                                visibleRowIndexMap = visibleRowIndexMap,
                                rowTopOffsetsDp = rowTopOffsetsDp,
                                numRows = numRows,
                                defaultRowH = defaultRowH,
                                rowHeaderWidthDp = rowHeaderWidthDp,
                                topSpacerDp = topSpacerDp,
                                bottomSpacerDp = bottomSpacerDp,
                                scale = scale,
                                viewMode = viewMode,
                                selectedRow = selectedRow,
                                effectiveRowRange = effectiveRowRange,
                                normCellRange = normCellRange,
                                selectAll = selectAll,
                                tapAgainEnabled = tapAgainEnabled,
                                contextRow = contextRow,
                                onSetContextRow = { contextRow = it },
                                hasClipboard = hasClipboard,
                                lastInsertRowCount = lastInsertRowCount,
                                onSelectRow = onSelectRow,
                                onSelectRowRange = onSelectRowRange,
                                onRowAction = onRowAction,
                                onInsertRowsCount = onInsertRowsCount,
                                onSetRowHeight = onSetRowHeight,
                                onUpdatePageBreak = onUpdatePageBreak,
                                onClearSelection = onClearSelection,
                                onSetActiveResizingRow = { activeResizingRow = it }
                            )
                        }
                        WsSheetsCellsViewport(
                            hScroll = hScroll,
                            vScroll = vScroll,
                            sheet = sheet,
                            evaluatedValues = evaluatedValues,
                            pageSetup = pageSetup,
                            breakPlan = breakPlan,
                            windowRows = windowRows,
                            visibleRows = visibleRows,
                            visibleRowIndexMap = visibleRowIndexMap,
                            colLeftOffsetsDp = colLeftOffsetsDp,
                            rowTopOffsetsDp = rowTopOffsetsDp,
                            mergedAt = mergedAt,
                            liveFormulaRefs = liveFormulaRefs,
                            numCols = numCols,
                            numRows = numRows,
                            defaultColW = defaultColW,
                            defaultRowH = defaultRowH,
                            topSpacerDp = topSpacerDp,
                            bottomSpacerDp = bottomSpacerDp,
                            scale = scale,
                            viewMode = viewMode,
                            activeDrawTool = activeDrawTool,
                            selectedRow = selectedRow,
                            selectedCol = selectedCol,
                            effectiveRowRange = effectiveRowRange,
                            effectiveColRange = effectiveColRange,
                            normCellRange = if (isRangeOverlayDragging) null else normCellRange,
                            selectAll = selectAll,
                            precedents = precedents,
                            dependents = dependents,
                            liveFormulaText = liveFormulaText,
                            isInlineEditing = isInlineEditing,
                            isFormulaBarFocused = isFormulaBarFocused,
                            formulaCursorPos = formulaCursorPos,
                            editingTargetRow = editingTargetRow,
                            editingTargetCol = editingTargetCol,
                            isEditingOnOriginSheet = isEditingOnOriginSheet,
                            originSheetName = originSheetName,
                            onInterceptSoftChange = onInterceptSoftChange,
                            showFormulas = showFormulas,
                            maxAll = maxAll,
                            minAll = minAll,
                            top3Cutoff = top3Cutoff,
                            tapAgainEnabled = tapAgainEnabled,
                            doubleTapEnabled = doubleTapEnabled,
                            doubleTapWindowMs = doubleTapWindowMs,
                            delayedTapMs = delayedTapMs,
                            inlineFocus = inlineFocus,
                            activeResizingCol = activeResizingCol,
                            activeResizingRow = activeResizingRow,
                            contextCell = contextCell,
                            onSetContextCell = { contextCell = it },
                            openValidationKey = openValidationKey,
                            onSetOpenValidationKey = { openValidationKey = it },
                            onSetOpenFilterCol = { openFilterCol = it },
                            showQuickPageLayoutMenu = showQuickPageLayoutMenu,
                            onSetShowQuickPageLayoutMenu = { showQuickPageLayoutMenu = it },
                            lastInsertRowCount = lastInsertRowCount,
                            hasClipboard = hasClipboard,
                            onSelectCell = onSelectCell,
                            onSelectCellRange = onSelectCellRange,
                            onStartInlineEdit = onStartInlineEdit,
                            onInlineTextChange = onInlineTextChange,
                            onFormulaCursorPosChange = onFormulaCursorPosChange,
                            onCommitInlineEdit = onCommitInlineEdit,
                            onInsertFormulaCellRef = onInsertFormulaCellRef,
                            onSetCellValueDirect = onSetCellValueDirect,
                            onBatchSetCells = onBatchSetCells,
                            onCellAction = onCellAction,
                            onRowAction = onRowAction,
                            onColAction = onColAction,
                            onSetCellFillColor = onSetCellFillColor,
                            onSetCellTextColor = onSetCellTextColor,
                            onInsertRowsCount = onInsertRowsCount,
                            onInsertColsCount = onInsertColsCount,
                            onOpenFormatCells = onOpenFormatCells,
                            onOpenHyperlink = onOpenHyperlink,
                            onOpenComment = onOpenComment,
                            onOpenLink = onOpenLink,
                            onUpdatePageBreak = onUpdatePageBreak,
                            onUpdatePrintAreaBounds = onUpdatePrintAreaBounds,
                            onToggleOrientation = onToggleOrientation,
                            onCyclePaperSize = onCyclePaperSize,
                            onCycleMarginPreset = onCycleMarginPreset,
                            onToggleFitToOnePage = onToggleFitToOnePage,
                            onSetPrintAreaToSelection = onSetPrintAreaToSelection,
                            onResetPageBreaks = onResetPageBreaks,
                            onEscKey = onEscKey,
                            onTabKey = onTabKey,
                            viewportWidthDp = (viewportWidthDp - if (sheet.showHeadings) rowHeaderWidthDp.value else 0f).coerceAtLeast(120f),
                            viewportHeightDp = viewportHeightDp.coerceAtLeast(120f),
                            onDragActiveChange = onDragActiveChange
                        )
                    }

                    // Ultra-subtle theme-gradient signature watermark across worksheet paper (zero input blocking)
                    SrinivasSignatureWatermark(
                        alpha = 0.042f,
                        modifier = Modifier.zIndex(1.5f)
                    )

                    // English: Stationary viewport-anchored range selection & auto-fill drag overlay (zero feedback loops, zero ghosting).
                    WsFixedViewportRangeDragOverlay(
                        normCellRange = normCellRange,
                        selectedRow = selectedRow,
                        selectedCol = selectedCol,
                        numCols = numCols,
                        visibleRows = visibleRows,
                        visibleRowIndexMap = visibleRowIndexMap,
                        colLeftOffsetsDp = colLeftOffsetsDp,
                        rowTopOffsetsDp = rowTopOffsetsDp,
                        rowHeaderWidthDp = if (sheet.showHeadings) rowHeaderWidthDp else 0.dp,
                        hScroll = hScroll,
                        vScroll = vScroll,
                        viewportWidthDp = viewportWidthDp,
                        viewportHeightDp = viewportHeightDp,
                        isInlineEditing = isInlineEditing,
                        hasHeaderRangeSelection = effectiveRowRange != null || effectiveColRange != null || selectAll,
                        isContextMenuOpen = contextCell != null || contextRow != null || contextCol != null || openFilterCol != null || openValidationKey != null,
                        onSelectCellRange = onSelectCellRange,
                        onAutoFillRange = { srcRange, targetRange ->
                            val isVertical = targetRange.endRow > srcRange.endRow
                            val batchUpdates = LinkedHashMap<String, String>()
                            if (isVertical) {
                                for (cc in srcRange.startCol..srcRange.endCol) {
                                    val srcVals = (srcRange.startRow..srcRange.endRow).map { rr ->
                                        sheet.cells[wsCellKey(rr, cc)].orEmpty()
                                    }
                                    if (srcVals.all { it.isEmpty() }) continue
                                    var step = 1
                                    for (rr in (srcRange.endRow + 1)..targetRange.endRow) {
                                        batchUpdates[wsCellKey(rr, cc)] = computeAutoFillNextValue(srcVals, step, dRowPerStep = 1, dColPerStep = 0)
                                        step++
                                    }
                                }
                            } else if (targetRange.endCol > srcRange.endCol) {
                                for (rr in srcRange.startRow..srcRange.endRow) {
                                    val srcVals = (srcRange.startCol..srcRange.endCol).map { cc ->
                                        sheet.cells[wsCellKey(rr, cc)].orEmpty()
                                    }
                                    if (srcVals.all { it.isEmpty() }) continue
                                    var step = 1
                                    for (cc in (srcRange.endCol + 1)..targetRange.endCol) {
                                        batchUpdates[wsCellKey(rr, cc)] = computeAutoFillNextValue(srcVals, step, dRowPerStep = 0, dColPerStep = 1)
                                        step++
                                    }
                                }
                            }
                            if (batchUpdates.isNotEmpty()) {
                                if (onBatchSetCells != null) {
                                    onBatchSetCells(batchUpdates)
                                } else {
                                    batchUpdates.forEach { (k, v) ->
                                        wsParseCellKey(k)?.let { (rr, cc) -> onSetCellValueDirect(rr, cc, v) }
                                    }
                                }
                            }
                            onSelectCellRange?.invoke(targetRange)
                        },
                        onDragActiveChange = { active ->
                            isRangeOverlayDragging = active
                            onDragActiveChange?.invoke(active)
                        },
                        onTapCell = onSelectCell
                    )

                    // Centered viewport-edge capsule handles for active multi-row / multi-column ranges
                    if (effectiveRowRange != null || effectiveColRange != null) {
                        val edgeScrollLeftDp = with(density) { hScroll.value.toDp().value }
                        val edgeScrollTopDp = with(density) { vScroll.value.toDp().value }
                        WsHeaderRangeEdgeHandlesOverlay(
                            effectiveRowRange = effectiveRowRange,
                            effectiveColRange = effectiveColRange,
                            visibleRows = visibleRows,
                            visibleRowIndexMap = visibleRowIndexMap,
                            numRows = numRows,
                            numCols = numCols,
                            colLeftOffsetsDp = colLeftOffsetsDp,
                            rowTopOffsetsDp = rowTopOffsetsDp,
                            rowHeaderWidthDp = if (sheet.showHeadings) rowHeaderWidthDp else 0.dp,
                            scrollLeftDp = edgeScrollLeftDp,
                            scrollTopDp = edgeScrollTopDp,
                            viewportWidthDp = viewportWidthDp,
                            viewportHeightDp = viewportHeightDp,
                            isContextMenuOpen = contextCell != null || contextRow != null || contextCol != null || openFilterCol != null || openValidationKey != null,
                            onSelectRowRange = onSelectRowRange,
                            onSelectColRange = onSelectColRange
                        )
                    }

                    // True 4-quadrant sticky Frozen Panes overlay: keeps frozen rows, frozen columns, and corner locked during scrolling
                    val frozenRowCount = sheet.frozenRows.coerceIn(0, numRows)
                    val frozenColCount = sheet.frozenCols.coerceIn(0, numCols)
                    val frozenTopRowsList = remember(visibleRows, frozenRowCount) {
                        if (frozenRowCount <= 0) emptyList() else visibleRows.filter { it < frozenRowCount }
                    }
                    val rowHdrPadDp = if (sheet.showHeadings) rowHeaderWidthDp else 0.dp
                    val showFrozenRowsOverlay by remember(frozenTopRowsList, vScroll) {
                        derivedStateOf { frozenTopRowsList.isNotEmpty() && vScroll.value > 0 }
                    }
                    val showFrozenColsOverlay by remember(frozenColCount, hScroll) {
                        derivedStateOf { frozenColCount > 0 && hScroll.value > 0 }
                    }

                    if (showFrozenRowsOverlay) {
                        // Sticky top rows strip: vertically locked, horizontally synced with hScroll
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                                .zIndex(14f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(p.gridBg)
                            ) {
                                if (sheet.showHeadings) {
                                    Column(modifier = Modifier.width(rowHeaderWidthDp).background(p.gridHeaderBg)) {
                                        frozenTopRowsList.forEach { fr ->
                                            val rhDp = ((sheet.rowHeightsDp[fr] ?: defaultRowH) * scale).dp
                                            val isSelRow = fr == selectedRow || selectAll || (effectiveRowRange != null && fr in effectiveRowRange)
                                            Box(
                                                modifier = Modifier
                                                    .width(rowHeaderWidthDp)
                                                    .height(rhDp)
                                                    .background(if (isSelRow) p.gridHeaderSelectedBg else p.gridHeaderBg)
                                                    .border(0.5.dp, p.gridLine)
                                                    .clickable { onSelectRow(fr) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${fr + 1}",
                                                    fontSize = (10f * scale).sp,
                                                    fontWeight = if (isSelRow) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (isSelRow) p.themeAccent else p.gridTextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(hScroll, enabled = false)
                                ) {
                                    Column(modifier = Modifier.background(p.gridBg)) {
                                        frozenTopRowsList.forEach { fr ->
                                            val rhDp = ((sheet.rowHeightsDp[fr] ?: defaultRowH) * scale).dp
                                            Row {
                                                for (c in 0 until numCols) {
                                                    val cw = colWidthsScaled.getOrElse(c) { 0f }
                                                    if (cw <= 0.01f) continue
                                                    WsFrozenOverlayCell(
                                                        r = fr,
                                                        c = c,
                                                        widthDp = cw.dp,
                                                        heightDp = rhDp,
                                                        sheet = sheet,
                                                        evaluatedValues = evaluatedValues,
                                                        showFormulas = showFormulas,
                                                        scale = scale,
                                                        isSelected = fr == selectedRow && c == selectedCol,
                                                        onSelect = { onSelectCell(fr, c) },
                                                        onEdit = { onStartInlineEdit(fr, c) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            // Horizontal freeze pane divider bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(p.themeAccent.copy(alpha = 0.78f))
                            )
                        }
                    }

                    if (showFrozenColsOverlay) {
                        // Sticky left columns strip: horizontally locked, vertically synced with vScroll
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = rowHdrPadDp)
                                .fillMaxHeight()
                                .zIndex(15f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .verticalScroll(vScroll, enabled = false)
                                    .background(p.gridBg)
                            ) {
                                Column {
                                    if (topSpacerDp > 0.dp) WsVirtualSpacer(heightDp = topSpacerDp)
                                    windowRows.forEach { wr ->
                                        val rhDp = ((sheet.rowHeightsDp[wr] ?: defaultRowH) * scale).dp
                                        Row {
                                            for (fc in 0 until frozenColCount) {
                                                val cw = colWidthsScaled.getOrElse(fc) { 0f }
                                                if (cw <= 0.01f) continue
                                                WsFrozenOverlayCell(
                                                    r = wr,
                                                    c = fc,
                                                    widthDp = cw.dp,
                                                    heightDp = rhDp,
                                                    sheet = sheet,
                                                    evaluatedValues = evaluatedValues,
                                                    showFormulas = showFormulas,
                                                    scale = scale,
                                                    isSelected = wr == selectedRow && fc == selectedCol,
                                                    onSelect = { onSelectCell(wr, fc) },
                                                    onEdit = { onStartInlineEdit(wr, fc) }
                                                )
                                            }
                                        }
                                    }
                                    if (bottomSpacerDp > 0.dp) WsVirtualSpacer(heightDp = bottomSpacerDp)
                                }
                            }
                            // Vertical freeze pane divider bar
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(p.themeAccent.copy(alpha = 0.78f))
                            )
                        }
                    }

                    if (showFrozenRowsOverlay && showFrozenColsOverlay) {
                        // Sticky top-left frozen corner intersection: locked in both X and Y axes
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = rowHdrPadDp)
                                .background(p.gridBg)
                                .zIndex(16f)
                        ) {
                            frozenTopRowsList.forEach { fr ->
                                val rhDp = ((sheet.rowHeightsDp[fr] ?: defaultRowH) * scale).dp
                                Row {
                                    for (fc in 0 until frozenColCount) {
                                        val cw = colWidthsScaled.getOrElse(fc) { 0f }
                                        if (cw <= 0.01f) continue
                                        WsFrozenOverlayCell(
                                            r = fr,
                                            c = fc,
                                            widthDp = cw.dp,
                                            heightDp = rhDp,
                                            sheet = sheet,
                                            evaluatedValues = evaluatedValues,
                                            showFormulas = showFormulas,
                                            scale = scale,
                                            isSelected = fr == selectedRow && fc == selectedCol,
                                            onSelect = { onSelectCell(fr, fc) },
                                            onEdit = { onStartInlineEdit(fr, fc) }
                                        )
                                    }
                                    Box(Modifier.width(2.dp).height(rhDp).background(p.themeAccent.copy(alpha = 0.78f)))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .height(2.dp)
                                    .width((colLeftOffsetsDp.getOrElse(frozenColCount) { 0f } + 2f).coerceAtMost(4096f).dp)
                                    .background(p.themeAccent.copy(alpha = 0.78f))
                            )
                        }
                    }

                    // Floating edge fast-scroll sliders (right vertical + bottom horizontal) when no range selection is active
                    val hasRangeSelection = normCellRange != null || effectiveRowRange != null || effectiveColRange != null || selectAll
                    WsFastScrollSlidersOverlay(
                        vScroll = vScroll,
                        hScroll = hScroll,
                        viewportWidthDp = viewportWidthDp,
                        viewportHeightDp = viewportHeightDp,
                        rowHeaderWidthDp = rowHdrPadDp,
                        visibleRows = visibleRows,
                        rowTopOffsetsDp = rowTopOffsetsDp,
                        colLeftOffsetsDp = colLeftOffsetsDp,
                        numCols = numCols,
                        timeoutMs = scrollSliderTimeoutMs,
                        suppressed = hasRangeSelection ||
                            isRangeOverlayDragging ||
                            isInlineEditing ||
                            isFormulaBarFocused ||
                            contextCell != null ||
                            contextRow != null ||
                            contextCol != null ||
                            openFilterCol != null ||
                            openValidationKey != null ||
                            activeDrawTool != WsDrawTool.SELECT
                    )
                } // End BoxWithConstraints viewport windowing
            }

            // Ink Draw & Ink-to-Shape overlay
            val drawEnabled = activeDrawTool != WsDrawTool.SELECT
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (drawEnabled) {
                            Modifier.pointerInput(activeDrawTool) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        if (activeDrawTool == WsDrawTool.ERASER) onEraseNear(start)
                                        else {
                                            livePoints.clear()
                                            livePoints.add(start)
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (activeDrawTool == WsDrawTool.ERASER) onEraseNear(change.position)
                                        else livePoints.add(change.position)
                                    },
                                    onDragEnd = {
                                        if (activeDrawTool != WsDrawTool.ERASER && livePoints.size > 1) {
                                            val pts = if (activeDrawTool == WsDrawTool.INK_TO_SHAPE) {
                                                // Snap stroke to clean Rectangle or Line!
                                                val minX = livePoints.minOf { it.x }
                                                val maxX = livePoints.maxOf { it.x }
                                                val minY = livePoints.minOf { it.y }
                                                val maxY = livePoints.maxOf { it.y }
                                                if (abs(maxX - minX) < 30f || abs(maxY - minY) < 30f) {
                                                    listOf(livePoints.first(), livePoints.last())
                                                } else {
                                                    listOf(
                                                        Offset(minX, minY), Offset(maxX, minY),
                                                        Offset(maxX, maxY), Offset(minX, maxY),
                                                        Offset(minX, minY)
                                                    )
                                                }
                                            } else livePoints.toList()
                                            val color = when (activeDrawTool) {
                                                WsDrawTool.PEN_BLUE, WsDrawTool.INK_TO_SHAPE -> Color(0xFF2563EB)
                                                WsDrawTool.PEN_BLACK -> Color(0xFF1F2937)
                                                WsDrawTool.PEN_RED -> Color(0xFFDC2626)
                                                WsDrawTool.HIGHLIGHTER -> Color(0xFFFACC15).copy(alpha = 0.42f)
                                                else -> Color(0xFF2563EB)
                                            }
                                            val isHl = activeDrawTool == WsDrawTool.HIGHLIGHTER
                                            onAddInkStroke(
                                                WsInkStroke(
                                                    color = color,
                                                    widthPx = if (isHl) 24f else 5f,
                                                    isHighlighter = isHl,
                                                    points = pts
                                                )
                                            )
                                        }
                                        livePoints.clear()
                                    }
                                )
                            }
                        } else Modifier
                    )
            ) {
                fun drawStroke(stroke: List<Offset>, color: Color, width: Float) {
                    if (stroke.size < 2) return
                    val path = Path().apply {
                        moveTo(stroke.first().x, stroke.first().y)
                        for (i in 1 until stroke.size) lineTo(stroke[i].x, stroke[i].y)
                    }
                    drawPath(path, color = color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                sheet.strokes.forEach { drawStroke(it.points, it.color, it.widthPx) }
                if (livePoints.size > 1) {
                    val c = when (activeDrawTool) {
                        WsDrawTool.PEN_BLUE, WsDrawTool.INK_TO_SHAPE -> Color(0xFF2563EB)
                        WsDrawTool.PEN_BLACK -> Color(0xFF1F2937)
                        WsDrawTool.PEN_RED -> Color(0xFFDC2626)
                        WsDrawTool.HIGHLIGHTER -> Color(0xFFFACC15).copy(alpha = 0.42f)
                        else -> Color(0xFF2563EB)
                    }
                    drawStroke(livePoints, c, if (activeDrawTool == WsDrawTool.HIGHLIGHTER) 24f else 5f)
                }
            }
        }

        // Real interactive Page Layout Footer banner showing live page count, print area, and opening Page Setup on tap
        if (viewMode == WsSheetViewMode.PAGE_LAYOUT) {
            HorizontalDivider(thickness = 0.6.dp, color = p.divider)
            val areaSuffix = pageSetup.printArea?.takeIf { it.isNotBlank() }?.let { "  •  Print Area: $it" }.orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surfaceBg)
                    .clickable { onCellAction("PAGE_SETUP", selectedRow, selectedCol) }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = sheet.footerText.ifBlank {
                        "Page 1 of ${breakPlan.totalPages.coerceAtLeast(1)}$areaSuffix  •  Shree Office"
                    },
                    fontSize = 10.sp,
                    color = p.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Edit Footer",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.themeAccent
                )
            }
        }
    }
}

// Compact opaque cell rendered inside sticky frozen-pane overlays so frozen data stays legible and interactive
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WsFrozenOverlayCell(
    r: Int,
    c: Int,
    widthDp: androidx.compose.ui.unit.Dp,
    heightDp: androidx.compose.ui.unit.Dp,
    sheet: WsSheetData,
    evaluatedValues: Map<String, String>,
    showFormulas: Boolean,
    scale: Float,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit
) {
    val p = LocalWsPalette.current
    val key = wsCellKey(r, c)
    val raw = sheet.cells[key].orEmpty()
    val display = if (showFormulas && raw.startsWith("=")) raw else (evaluatedValues[key] ?: raw)
    val st = sheet.styles[key]
    val bgColor = st?.fillColor ?: p.gridBg
    val fgColor = st?.textColor ?: p.gridTextPrimary
    val textAlign = when (st?.hAlign) {
        WsHAlign.CENTER -> TextAlign.Center
        WsHAlign.RIGHT -> TextAlign.End
        else -> if (display.toDoubleOrNull() != null && st == null) TextAlign.End else TextAlign.Start
    }
    Box(
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
            .background(bgColor)
            .border(
                width = if (isSelected) 1.6.dp else 0.5.dp,
                color = if (isSelected) p.themeAccent else p.gridLine
            )
            .combinedClickable(
                onClick = onSelect,
                onDoubleClick = onEdit
            )
            .padding(horizontal = 4.dp),
        contentAlignment = when (textAlign) {
            TextAlign.Center -> Alignment.Center
            TextAlign.End -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }
    ) {
        if (display.isNotEmpty()) {
            Text(
                text = display,
                fontSize = ((st?.fontSize ?: 11).toFloat() * scale).sp,
                fontWeight = if (st?.bold == true) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (st?.italic == true) FontStyle.Italic else FontStyle.Normal,
                color = fgColor,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}


// Computes visible row indices honoring hiddenRows, collapsed groups, AutoFilter, Slicer, and advancedFilters
internal fun computeVisibleSheetRows(
    sheet: WsSheetData,
    numRows: Int,
    evaluatedValues: Map<String, String>
): List<Int> {
    val activeCol = sheet.filterColumn ?: sheet.slicerColumn
    val headerCutoff = if (sheet.hasFilter) sheet.filterHeaderRow else 0
    val advRules = sheet.advancedFilters
    val advEvalMap: Map<String, shree.office.engine.EvalValue>
    val advDupCache: Map<Int, Set<String>>
    if (advRules.isNotEmpty()) {
        val allKeys = sheet.cells.keys + evaluatedValues.keys
        advEvalMap = buildMap(allKeys.size) {
            allKeys.forEach { k ->
                val raw = (evaluatedValues[k] ?: sheet.cells[k]).orEmpty()
                val num = raw.toDoubleOrNull()
                put(
                    k,
                    when {
                        num != null -> shree.office.engine.EvalValue.Num(num)
                        raw.equals("TRUE", ignoreCase = true) -> shree.office.engine.EvalValue.Bool(true)
                        raw.equals("FALSE", ignoreCase = true) -> shree.office.engine.EvalValue.Bool(false)
                        else -> shree.office.engine.EvalValue.Str(raw)
                    }
                )
            }
        }
        advDupCache = shree.office.ui.screens.SheetsDataToolsEngine.buildDuplicateValueCache(advRules, numRows, advEvalMap)
    } else {
        advEvalMap = emptyMap()
        advDupCache = emptyMap()
    }

    return (0 until numRows).filter { r ->
        if (r in sheet.hiddenRows) return@filter false
        if (sheet.groupCollapsed && r in sheet.groupedRows) return@filter false
        if (r <= headerCutoff) return@filter true
        if (activeCol != null && sheet.filterSelectedValues != null) {
            val cellVal = (evaluatedValues[wsCellKey(r, activeCol)] ?: sheet.cells[wsCellKey(r, activeCol)]).orEmpty().trim()
            if (cellVal !in sheet.filterSelectedValues) return@filter false
        } else if (activeCol != null && !sheet.filterValue.isNullOrBlank()) {
            val cellVal = (evaluatedValues[wsCellKey(r, activeCol)] ?: sheet.cells[wsCellKey(r, activeCol)]).orEmpty()
            if (!cellVal.equals(sheet.filterValue, ignoreCase = true)) return@filter false
        }
        if (activeCol != null && !sheet.filterQuery.isNullOrBlank()) {
            val q = sheet.filterQuery.trim()
            val cellVal = (evaluatedValues[wsCellKey(r, activeCol)] ?: sheet.cells[wsCellKey(r, activeCol)]).orEmpty()
            val numVal = cellVal.toDoubleOrNull()
            when {
                q.startsWith("IN:") -> {
                    val allowed = q.removePrefix("IN:").split("|||").toSet()
                    if (cellVal.trim() !in allowed) return@filter false
                }
                q.startsWith(">") -> if (numVal == null || numVal <= (q.drop(1).toDoubleOrNull() ?: 0.0)) return@filter false
                q.startsWith("<") -> if (numVal == null || numVal >= (q.drop(1).toDoubleOrNull() ?: 0.0)) return@filter false
                else -> if (!cellVal.contains(q, ignoreCase = true)) return@filter false
            }
        }
        if (advRules.isNotEmpty() && !shree.office.ui.screens.SheetsDataToolsEngine.matchesAdvancedFilters(r, advRules, advEvalMap, advDupCache)) {
            return@filter false
        }
        true
    }
}

// English: Desktop Excel-style filter popover with Sort A-Z/Z-A, Clear Filter, live search, Select All, and unique item checkboxes
@Composable
internal fun WsDesktopFilterPopover(
    sheet: WsSheetData,
    col: Int,
    evaluatedValues: Map<String, String>,
    onApplyMultiFilter: (col: Int?, selectedValues: Set<String>?) -> Unit,
    onSortCol: (col: Int, ascending: Boolean) -> Unit,
    onClearFilter: () -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalWsPalette.current
    val allUniques = remember(sheet, col, evaluatedValues) {
        sheet.uniqueValuesInCol(col, evaluatedValues)
    }

    var searchQuery by remember { mutableStateOf("") }
    val initialSelected = remember(sheet, col, allUniques) {
        when {
            sheet.filterColumn == col && sheet.filterSelectedValues != null -> sheet.filterSelectedValues.intersect(allUniques.toSet())
            sheet.filterColumn == col && sheet.filterValue != null -> setOf(sheet.filterValue)
            else -> allUniques.toSet()
        }
    }
    var selectedItems by remember { mutableStateOf(initialSelected) }

    val filteredDisplayUniques = remember(allUniques, searchQuery) {
        if (searchQuery.isBlank()) allUniques
        else allUniques.filter { it.contains(searchQuery.trim(), ignoreCase = true) }
    }

    val isAllSelected = filteredDisplayUniques.isNotEmpty() && filteredDisplayUniques.all { it in selectedItems }

    Column(
        modifier = Modifier
            .width(260.dp)
            .padding(8.dp)
    ) {
        // Popover Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Filter: Column ${wsColLetter(col)}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = p.textPrimary
            )
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close",
                tint = p.textSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onDismiss)
            )
        }

        // Sort A to Z action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    onSortCol(col, true)
                    onDismiss()
                }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.SwapVert, contentDescription = null, tint = p.themeAccent, modifier = Modifier.size(16.dp))
            Text("Sort A to Z", fontSize = 11.5.sp, color = p.textPrimary)
        }

        // Sort Z to A action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    onSortCol(col, false)
                    onDismiss()
                }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.SwapVert, contentDescription = null, tint = p.themeAccent, modifier = Modifier.size(16.dp))
            Text("Sort Z to A", fontSize = 11.5.sp, color = p.textPrimary)
        }

        val hasActiveFilterOnCol = sheet.hasFilter && sheet.filterColumn == col && (sheet.filterValue != null || sheet.filterSelectedValues != null || sheet.filterQuery != null)
        if (hasActiveFilterOnCol) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onClearFilter()
                        onDismiss()
                    }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.FormatClear, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                Text("Clear Filter from ${wsColLetter(col)}", fontSize = 11.5.sp, color = Color(0xFFDC2626))
            }
        }

        HorizontalDivider(color = p.divider, modifier = Modifier.padding(vertical = 4.dp))

        // Search text input
        BasicTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            textStyle = TextStyle(fontSize = 11.sp, color = p.textPrimary),
            cursorBrush = SolidColor(p.themeAccent),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .background(p.inputBg, RoundedCornerShape(4.dp))
                        .border(0.5.dp, p.inputBorder, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(14.dp))
                    Box(Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text("Search items...", fontSize = 11.sp, color = p.textSecondary.copy(alpha = 0.6f))
                        }
                        innerTextField()
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear",
                            tint = p.textSecondary,
                            modifier = Modifier.size(14.dp).clickable { searchQuery = "" }
                        )
                    }
                }
            }
        )

        Spacer(Modifier.height(6.dp))

        // Multi-select list with checkboxes
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 160.dp),
            shape = RoundedCornerShape(4.dp),
            colors = CardDefaults.cardColors(containerColor = p.surfaceBg),
            border = BorderStroke(0.5.dp, p.divider)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(2.dp)
            ) {
                // (Select All)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedItems = if (isAllSelected) {
                                    selectedItems - filteredDisplayUniques.toSet()
                                } else {
                                    selectedItems + filteredDisplayUniques.toSet()
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = isAllSelected,
                            onCheckedChange = { chk ->
                                selectedItems = if (chk) {
                                    selectedItems + filteredDisplayUniques.toSet()
                                } else {
                                    selectedItems - filteredDisplayUniques.toSet()
                                }
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "(Select All)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.textPrimary
                        )
                    }
                }

                if (filteredDisplayUniques.isEmpty()) {
                    item {
                        Text(
                            text = "No matching items",
                            fontSize = 10.5.sp,
                            color = p.textSecondary,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                } else {
                    items(filteredDisplayUniques) { itemVal ->
                        val isChecked = itemVal in selectedItems
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedItems = if (isChecked) selectedItems - itemVal else selectedItems + itemVal
                                }
                                .padding(horizontal = 6.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { chk ->
                                    selectedItems = if (chk) selectedItems + itemVal else selectedItems - itemVal
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = itemVal.ifBlank { "(Blanks)" },
                                fontSize = 11.sp,
                                color = p.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Action Buttons: Cancel and Apply (OK)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.height(26.dp)
            ) {
                Text("Cancel", fontSize = 10.5.sp)
            }
            Button(
                onClick = {
                    if (selectedItems.size >= allUniques.size) {
                        onApplyMultiFilter(null, null)
                    } else {
                        onApplyMultiFilter(col, selectedItems)
                    }
                    onDismiss()
                },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = p.themeAccent)
            ) {
                Text("Apply", fontSize = 10.5.sp, color = Color.White)
            }
        }
    }
}

