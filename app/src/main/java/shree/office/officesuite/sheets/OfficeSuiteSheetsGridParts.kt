package shree.office.officesuite

import android.os.SystemClock
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import shree.office.ui.components.LocalSelectionTintOpacityPct
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import shree.office.engine.SheetPageBreakPlan
import shree.office.ui.components.CrystalFloatingPopup
import shree.office.ui.components.renderNodeScrollLayer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

// Stable mutable tap-state holder so recording tap timestamps never recomposes grid cells
@Stable
internal class WsGridTapTracker {
    var lastCellKey: String? = null
    var lastUptimeMs: Long = 0L
    var delayedMenuJob: Job? = null
}

// Smooth simultaneous X+Y 2D grid panning & momentum fling without single-axis scroll locking
internal fun Modifier.wsSheet2DPanGesture(
    enabled: Boolean,
    hScroll: ScrollState,
    vScroll: ScrollState
): Modifier = composed {
    if (!enabled) return@composed this
    val panScope = rememberCoroutineScope()
    val latestH by rememberUpdatedState(hScroll)
    val latestV by rememberUpdatedState(vScroll)
    var activeFlingJob by remember { mutableStateOf<Job?>(null) }

    this.pointerInput(Unit) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            activeFlingJob?.cancel()
            activeFlingJob = null
            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(down.uptimeMillis, down.position)
            var pastSlop = false
            var totalDx = 0f
            var totalDy = 0f

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                if (event.changes.count { it.pressed } > 1) {
                    // Multi-touch gesture (two-finger pinch zoom): release pan cleanly
                    break
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                    if (pastSlop) {
                        val vel = velocityTracker.calculateVelocity()
                        val vx = vel.x
                        val vy = vel.y
                        if (abs(vx) > 65f || abs(vy) > 65f) {
                            activeFlingJob = panScope.launch {
                                val decaySpec = exponentialDecay<Float>(frictionMultiplier = 1.45f)
                                val hJob = if (abs(vx) > 65f) launch {
                                    var prev = 0f
                                    AnimationState(initialValue = 0f, initialVelocity = -vx)
                                        .animateDecay(decaySpec) {
                                            val step = value - prev
                                            prev = value
                                            val consumed = latestH.dispatchRawDelta(step)
                                            if (abs(step) > 0.5f && abs(consumed) < 0.05f) cancelAnimation()
                                        }
                                } else null
                                val vJob = if (abs(vy) > 65f) launch {
                                    var prev = 0f
                                    AnimationState(initialValue = 0f, initialVelocity = -vy)
                                        .animateDecay(decaySpec) {
                                            val step = value - prev
                                            prev = value
                                            val consumed = latestV.dispatchRawDelta(step)
                                            if (abs(step) > 0.5f && abs(consumed) < 0.05f) cancelAnimation()
                                        }
                                } else null
                                hJob?.join()
                                vJob?.join()
                            }
                        }
                    }
                    break
                }
                // Yield immediately if a child drag handle (resize grip, range corner, page break handle) consumed the pointer
                if (change.isConsumed) {
                    break
                }
                val delta = change.position - change.previousPosition
                if (!pastSlop) {
                    totalDx += delta.x
                    totalDy += delta.y
                    val dist = hypot(totalDx, totalDy)
                    val panThreshold = touchSlop * 1.15f
                    if (dist > panThreshold) {
                        pastSlop = true
                        change.consume()
                        val excess = ((dist - panThreshold) / dist).coerceIn(0f, 1f)
                        latestH.dispatchRawDelta(-totalDx * excess)
                        latestV.dispatchRawDelta(-totalDy * excess)
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                    }
                } else {
                    change.consume()
                    if (delta.x != 0f) latestH.dispatchRawDelta(-delta.x)
                    if (delta.y != 0f) latestV.dispatchRawDelta(-delta.y)
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                }
            }
        }
    }
}

// Extracted from WsSheetsGrid to keep each composable's DEX method compact and prevent ART VerifyError register spills.
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WsSheetsRowHeadersColumn(
    sheet: WsSheetData,
    pageSetup: WsPageSetup,
    breakPlan: SheetPageBreakPlan,
    windowRows: List<Int>,
    visibleRows: List<Int>,
    visibleRowIndexMap: Map<Int, Int>,
    rowTopOffsetsDp: FloatArray,
    numRows: Int,
    defaultRowH: Float,
    rowHeaderWidthDp: Dp,
    topSpacerDp: Dp,
    bottomSpacerDp: Dp,
    scale: Float,
    viewMode: WsSheetViewMode,
    selectedRow: Int,
    effectiveRowRange: IntRange?,
    normCellRange: WsCellRange?,
    selectAll: Boolean,
    tapAgainEnabled: Boolean,
    contextRow: Int?,
    onSetContextRow: (Int?) -> Unit,
    hasClipboard: Boolean,
    lastInsertRowCount: Int,
    onSelectRow: (Int) -> Unit,
    onSelectRowRange: ((IntRange) -> Unit)?,
    onRowAction: (String, Int) -> Unit,
    onInsertRowsCount: ((Int, Int) -> Unit)?,
    onSetRowHeight: ((Int, Float) -> Unit)?,
    onUpdatePageBreak: ((Boolean, Int, Int) -> Unit)?,
    onClearSelection: (() -> Unit)?,
    onSetActiveResizingRow: (Pair<Int, Float>?) -> Unit
) {
    val p = LocalWsPalette.current
    val density = LocalDensity.current

    val minGroupedRow = remember(sheet.groupedRows) { sheet.groupedRows.minOrNull() }
    val maxGroupedRow = remember(sheet.groupedRows) { sheet.groupedRows.maxOrNull() }
    val expandRowTarget = remember(sheet.groupedRows, sheet.groupCollapsed, visibleRows) {
        if (!sheet.groupCollapsed || minGroupedRow == null || visibleRows.isEmpty()) null
        else {
            (minGroupedRow - 1).takeIf { it >= 0 && it in visibleRows }
                ?: visibleRows.firstOrNull { it > (maxGroupedRow ?: -1) }
                ?: visibleRows.firstOrNull()
        }
    }

    Column(modifier = Modifier.width(rowHeaderWidthDp)) {
        if (topSpacerDp > 0.dp) key("hdr_top_spacer") { WsVirtualSpacer(heightDp = topSpacerDp) }
        windowRows.forEach { r ->
            key(r) {
                WsSheetsRowHeaderCell(
                    r = r,
                    sheet = sheet,
                    pageSetup = pageSetup,
                    breakPlan = breakPlan,
                    visibleRows = visibleRows,
                    visibleRowIndexMap = visibleRowIndexMap,
                    rowTopOffsetsDp = rowTopOffsetsDp,
                    numRows = numRows,
                    defaultRowH = defaultRowH,
                    rowHeaderWidthDp = rowHeaderWidthDp,
                    scale = scale,
                    viewMode = viewMode,
                    selectedRow = selectedRow,
                    effectiveRowRange = effectiveRowRange,
                    normCellRange = normCellRange,
                    selectAll = selectAll,
                    tapAgainEnabled = tapAgainEnabled,
                    minGroupedRow = minGroupedRow,
                    maxGroupedRow = maxGroupedRow,
                    expandRowTarget = expandRowTarget,
                    isContextOpen = contextRow == r,
                    onSetContextRow = onSetContextRow,
                    hasClipboard = hasClipboard,
                    lastInsertRowCount = lastInsertRowCount,
                    onSelectRow = onSelectRow,
                    onRowAction = onRowAction,
                    onInsertRowsCount = onInsertRowsCount,
                    onSetRowHeight = onSetRowHeight,
                    onUpdatePageBreak = onUpdatePageBreak,
                    onClearSelection = onClearSelection,
                    onSetActiveResizingRow = onSetActiveResizingRow
                )
            }
        }
        if (bottomSpacerDp > 0.dp) key("hdr_bot_spacer") { WsVirtualSpacer(heightDp = bottomSpacerDp) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WsSheetsRowHeaderCell(
    r: Int,
    sheet: WsSheetData,
    pageSetup: WsPageSetup,
    breakPlan: SheetPageBreakPlan,
    visibleRows: List<Int>,
    visibleRowIndexMap: Map<Int, Int>,
    rowTopOffsetsDp: FloatArray,
    numRows: Int,
    defaultRowH: Float,
    rowHeaderWidthDp: Dp,
    scale: Float,
    viewMode: WsSheetViewMode,
    selectedRow: Int,
    effectiveRowRange: IntRange?,
    normCellRange: WsCellRange?,
    selectAll: Boolean,
    tapAgainEnabled: Boolean,
    minGroupedRow: Int?,
    maxGroupedRow: Int?,
    expandRowTarget: Int?,
    isContextOpen: Boolean,
    onSetContextRow: (Int?) -> Unit,
    hasClipboard: Boolean,
    lastInsertRowCount: Int,
    onSelectRow: (Int) -> Unit,
    onRowAction: (String, Int) -> Unit,
    onInsertRowsCount: ((Int, Int) -> Unit)?,
    onSetRowHeight: ((Int, Float) -> Unit)?,
    onUpdatePageBreak: ((Boolean, Int, Int) -> Unit)?,
    onClearSelection: (() -> Unit)?,
    onSetActiveResizingRow: (Pair<Int, Float>?) -> Unit
) {
    val p = LocalWsPalette.current
    val density = LocalDensity.current
    val rawRowH = sheet.rowHeightsDp[r] ?: defaultRowH
    val rowH = (rawRowH * scale).dp
    val isInBlueRowRange = effectiveRowRange != null && r in effectiveRowRange
    val isInCellRangeRow = normCellRange != null && r in normCellRange.startRow..normCellRange.endRow
    val isSelectedRow = r == selectedRow || isInCellRangeRow || isInBlueRowRange || selectAll
    val isFullBlueRow = isInBlueRowRange || selectAll
    val showRowResizeGrip = if (effectiveRowRange != null) r == effectiveRowRange.last else r == selectedRow
    val isGrouped = r in sheet.groupedRows
    val showCollapseBadge = !sheet.groupCollapsed && isGrouped && r == minGroupedRow
    val showExpandBadge = sheet.groupCollapsed && r == expandRowTarget
    val isRowBreakEdge = viewMode == WsSheetViewMode.PAGE_BREAK &&
        (r in breakPlan.manualRowBreakAfter || r in pageSetup.pageBreaks || r in breakPlan.autoRowBreakAfter || r in breakPlan.paperEdgeRows)
    var rowDragAccumPx by remember(r) { mutableFloatStateOf(0f) }
    val latestRawRowH by rememberUpdatedState(rawRowH)
    val blueTint = Color(0xFF2563EB)
    val headerTintAlpha = LocalSelectionTintOpacityPct.current.coerceIn(1, 30) / 100f

    Box(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier.zIndex(if (showRowResizeGrip || isRowBreakEdge || showCollapseBadge || showExpandBadge) 6f else 0f)
    ) {
        Box(modifier = Modifier.width(rowHeaderWidthDp).height(rowH)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        when {
                            isFullBlueRow -> blueTint.copy(alpha = headerTintAlpha)
                            isSelectedRow -> p.gridHeaderSelectedBg
                            else -> p.gridHeaderBg
                        }
                    )
                    .border(
                        width = if (isFullBlueRow) 1.15.dp else 0.5.dp,
                        color = if (isFullBlueRow) blueTint.copy(alpha = 0.88f) else p.gridLine
                    )
                    .then(
                        if (isGrouped && !sheet.groupCollapsed) {
                            Modifier.drawBehind {
                                val lineX = 2.5.dp.toPx()
                                val lineColor = p.themeAccent
                                val stroke = 1.8.dp.toPx()
                                drawLine(lineColor, Offset(lineX, 0f), Offset(lineX, size.height), strokeWidth = stroke)
                                if (r == minGroupedRow) {
                                    drawLine(lineColor, Offset(lineX, 1f), Offset(lineX + 5.dp.toPx(), 1f), strokeWidth = stroke)
                                }
                                if (r == maxGroupedRow) {
                                    drawLine(lineColor, Offset(lineX, size.height - 1f), Offset(lineX + 5.dp.toPx(), size.height - 1f), strokeWidth = stroke)
                                }
                            }
                        } else Modifier
                    )
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (tapAgainEnabled && effectiveRowRange != null && r in effectiveRowRange && effectiveRowRange.first == effectiveRowRange.last) {
                                onSetContextRow(r)
                            } else {
                                onSelectRow(r)
                            }
                        },
                        onLongClick = {
                            if (effectiveRowRange == null || r !in effectiveRowRange) {
                                onSelectRow(r)
                            }
                            onSetContextRow(r)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${r + 1}",
                    fontSize = (10.5f * scale).sp,
                    fontWeight = if (isSelectedRow) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        isFullBlueRow -> if (p.isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                        isSelectedRow -> p.themeAccent
                        else -> p.gridTextSecondary
                    },
                    modifier = Modifier.padding(start = if (showCollapseBadge || showExpandBadge) 15.dp else 0.dp)
                )
            }

            // Desktop Excel-style elevated floating outline level toggle badge (zero overlap with row label)
            if (showCollapseBadge || showExpandBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 2.dp)
                        .minimumInteractiveComponentSize()
                        .clickable { onRowAction("TOGGLE_GROUP_ROWS", r) }
                        .testTag("ws_row_group_toggle_$r"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .shadow(2.dp, RoundedCornerShape(3.dp))
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (showExpandBadge) p.themeAccent else p.elevatedBg)
                            .border(1.dp, p.themeAccent, RoundedCornerShape(3.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (showExpandBadge) "+" else "−",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (showExpandBadge) Color.White else p.themeAccent,
                            lineHeight = 10.sp
                        )
                    }
                }
            }

            // Vertical double-rail <=> row resize arrow straddling the bottom border seam without covering the row number
            if (showRowResizeGrip && !isRowBreakEdge && onSetRowHeight != null) {
                var resizeStartH by remember(r) { mutableFloatStateOf(rawRowH) }
                var resizeAccumPx by remember(r) { mutableFloatStateOf(0f) }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(20.dp)
                        .graphicsLayer { translationY = 10.dp.toPx() }
                        .combinedClickable(
                            onClick = {},
                            onDoubleClick = { onRowAction("AUTOFIT_ROW", r) }
                        )
                        .pointerInput(r, scale) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    resizeStartH = latestRawRowH
                                    resizeAccumPx = 0f
                                    onSetActiveResizingRow(r to latestRawRowH)
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    resizeAccumPx += dragAmount
                                    val deltaDp = resizeAccumPx / density.density / scale
                                    val nextH = (resizeStartH + deltaDp).coerceIn(16f, 140f)
                                    onSetActiveResizingRow(r to nextH)
                                    onSetRowHeight(r, nextH)
                                },
                                onDragEnd = { onSetActiveResizingRow(null) },
                                onDragCancel = { onSetActiveResizingRow(null) }
                            )
                        }
                        .testTag("ws_row_resize_arrows_$r"),
                    contentAlignment = Alignment.Center
                ) {
                    val arrowTint = if (isFullBlueRow) blueTint else p.themeAccent
                    val rowHalo = if (p.isDark) Color.Black.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.94f)
                    Canvas(modifier = Modifier.width(14.dp).height(15.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val y0 = 1.4f
                        val y1 = size.height - 1.4f
                        val headX = 3.6f
                        val headY = 3.5f
                        val rail = 1.7f
                        // Contrasting halo
                        drawLine(rowHalo, Offset(cx - rail, y0 + 2.2f), Offset(cx - rail, y1 - 2.2f), strokeWidth = 3.2f, cap = StrokeCap.Round)
                        drawLine(rowHalo, Offset(cx + rail, y0 + 2.2f), Offset(cx + rail, y1 - 2.2f), strokeWidth = 3.2f, cap = StrokeCap.Round)
                        drawLine(rowHalo, Offset(cx - 4.4f, cy), Offset(cx + 4.4f, cy), strokeWidth = 3.0f, cap = StrokeCap.Round)
                        drawLine(rowHalo, Offset(cx - headX, y0 + headY), Offset(cx, y0), strokeWidth = 3.4f, cap = StrokeCap.Round)
                        drawLine(rowHalo, Offset(cx + headX, y0 + headY), Offset(cx, y0), strokeWidth = 3.4f, cap = StrokeCap.Round)
                        drawLine(rowHalo, Offset(cx - headX, y1 - headY), Offset(cx, y1), strokeWidth = 3.4f, cap = StrokeCap.Round)
                        drawLine(rowHalo, Offset(cx + headX, y1 - headY), Offset(cx, y1), strokeWidth = 3.4f, cap = StrokeCap.Round)
                        // Vertical double-rail <=> resize glyph with horizontal seam divider
                        drawLine(arrowTint, Offset(cx - rail, y0 + 2.2f), Offset(cx - rail, y1 - 2.2f), strokeWidth = 1.45f, cap = StrokeCap.Round)
                        drawLine(arrowTint, Offset(cx + rail, y0 + 2.2f), Offset(cx + rail, y1 - 2.2f), strokeWidth = 1.45f, cap = StrokeCap.Round)
                        drawLine(arrowTint, Offset(cx - 4.2f, cy), Offset(cx + 4.2f, cy), strokeWidth = 1.35f, cap = StrokeCap.Round)
                        drawLine(arrowTint, Offset(cx - headX, y0 + headY), Offset(cx, y0), strokeWidth = 1.75f, cap = StrokeCap.Round)
                        drawLine(arrowTint, Offset(cx + headX, y0 + headY), Offset(cx, y0), strokeWidth = 1.75f, cap = StrokeCap.Round)
                        drawLine(arrowTint, Offset(cx - headX, y1 - headY), Offset(cx, y1), strokeWidth = 1.75f, cap = StrokeCap.Round)
                        drawLine(arrowTint, Offset(cx + headX, y1 - headY), Offset(cx, y1), strokeWidth = 1.75f, cap = StrokeCap.Round)
                    }
                }
            }

        }

        if (isContextOpen) {
            WsSheetsRowContextMenu(
                row = r,
                expanded = true,
                initialRowHeightDp = sheet.rowHeightsDp[r] ?: defaultRowH,
                lastInsertRowCount = lastInsertRowCount,
                hasClipboard = hasClipboard,
                selectedRowRange = effectiveRowRange,
                selectAll = selectAll,
                hasHiddenRows = sheet.hiddenRows.isNotEmpty(),
                isFrozenAtRow = sheet.frozenRows > 0 && sheet.frozenRows >= r + 1,
                isRowGrouped = r in sheet.groupedRows,
                hasGroupedRows = sheet.groupedRows.isNotEmpty(),
                isRowGroupCollapsed = sheet.groupCollapsed,
                onDismiss = { onSetContextRow(null) },
                onRowAction = onRowAction,
                onInsertRowsCount = onInsertRowsCount,
                onSetRowHeight = onSetRowHeight,
                onClearSelection = onClearSelection
            )
        }
    }
}

@Composable
internal fun WsSheetsCellsViewport(
    hScroll: ScrollState,
    vScroll: ScrollState? = null,
    sheet: WsSheetData,
    evaluatedValues: Map<String, String>,
    pageSetup: WsPageSetup,
    breakPlan: SheetPageBreakPlan,
    windowRows: List<Int>,
    visibleRows: List<Int>,
    visibleRowIndexMap: Map<Int, Int>,
    colLeftOffsetsDp: FloatArray,
    rowTopOffsetsDp: FloatArray,
    mergedAt: Map<Long, WsMergedRegion>,
    liveFormulaRefs: List<FormulaRefHighlight>,
    numCols: Int,
    numRows: Int,
    defaultColW: Float,
    defaultRowH: Float,
    topSpacerDp: Dp,
    bottomSpacerDp: Dp,
    scale: Float,
    viewMode: WsSheetViewMode,
    activeDrawTool: WsDrawTool,
    selectedRow: Int,
    selectedCol: Int,
    effectiveRowRange: IntRange?,
    effectiveColRange: IntRange?,
    normCellRange: WsCellRange?,
    selectAll: Boolean,
    precedents: Set<String>,
    dependents: Set<String>,
    liveFormulaText: String,
    isInlineEditing: Boolean,
    isFormulaBarFocused: Boolean,
    formulaCursorPos: Int,
    editingTargetRow: Int = selectedRow,
    editingTargetCol: Int = selectedCol,
    isEditingOnOriginSheet: Boolean = true,
    originSheetName: String = sheet.name,
    onInterceptSoftChange: ((oldText: String, newText: String, newCursor: Int) -> Pair<String, Int>?)? = null,
    showFormulas: Boolean,
    maxAll: Double,
    minAll: Double,
    top3Cutoff: Double,
    tapAgainEnabled: Boolean,
    doubleTapEnabled: Boolean,
    doubleTapWindowMs: Int,
    delayedTapMs: Int,
    inlineFocus: FocusRequester,
    activeResizingCol: Pair<Int, Float>?,
    activeResizingRow: Pair<Int, Float>?,
    contextCell: Pair<Int, Int>?,
    onSetContextCell: (Pair<Int, Int>?) -> Unit,
    openValidationKey: String?,
    onSetOpenValidationKey: (String?) -> Unit,
    onSetOpenFilterCol: (Int?) -> Unit,
    showQuickPageLayoutMenu: Boolean,
    onSetShowQuickPageLayoutMenu: (Boolean) -> Unit,
    lastInsertRowCount: Int,
    hasClipboard: Boolean = false,
    onSelectCell: (Int, Int) -> Unit,
    onSelectCellRange: ((WsCellRange?) -> Unit)?,
    onStartInlineEdit: (Int, Int) -> Unit,
    onInlineTextChange: (String) -> Unit,
    onFormulaCursorPosChange: ((Int) -> Unit)?,
    onCommitInlineEdit: () -> Unit,
    onInsertFormulaCellRef: ((String) -> Unit)?,
    onSetCellValueDirect: (Int, Int, String) -> Unit,
    onBatchSetCells: ((Map<String, String>) -> Unit)?,
    onCellAction: (String, Int, Int) -> Unit,
    onRowAction: (String, Int) -> Unit,
    onColAction: (String, Int) -> Unit,
    onSetCellFillColor: ((Int, Int, Color?) -> Unit)?,
    onSetCellTextColor: ((Int, Int, Color?) -> Unit)?,
    onInsertRowsCount: ((Int, Int) -> Unit)?,
    onInsertColsCount: ((Int, Int) -> Unit)?,
    onOpenFormatCells: ((Int, Int) -> Unit)?,
    onOpenHyperlink: ((Int, Int) -> Unit)?,
    onOpenComment: ((Int, Int) -> Unit)? = null,
    onOpenLink: (String) -> Unit,
    onUpdatePageBreak: ((Boolean, Int, Int) -> Unit)?,
    onUpdatePrintAreaBounds: ((Int, Int, Int, Int) -> Unit)?,
    onToggleOrientation: (() -> Unit)?,
    onCyclePaperSize: (() -> Unit)?,
    onCycleMarginPreset: (() -> Unit)?,
    onToggleFitToOnePage: (() -> Unit)?,
    onSetPrintAreaToSelection: (() -> Unit)?,
    onResetPageBreaks: (() -> Unit)?,
    onEscKey: (() -> Unit)?,
    onTabKey: (() -> Unit)?,
    viewportWidthDp: Float = 0f,
    viewportHeightDp: Float = 0f,
    onDragActiveChange: ((Boolean) -> Unit)? = null
) {
    val p = LocalWsPalette.current
    val dottedStroke = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f) }
    val tapTracker = remember { WsGridTapTracker() }
    val tapScope = rememberCoroutineScope()

    LaunchedEffect(isInlineEditing, contextCell) {
        if (isInlineEditing || contextCell != null) {
            tapTracker.delayedMenuJob?.cancel()
            tapTracker.delayedMenuJob = null
        }
    }

    val density = LocalDensity.current
    val horizontalWindow by remember(hScroll, viewportWidthDp, colLeftOffsetsDp, numCols, density, sheet.merged) {
        derivedStateOf {
            if (numCols <= 16 || viewportWidthDp <= 0f || colLeftOffsetsDp.size < numCols + 1) {
                Triple(0 until numCols, 0f, 0f)
            } else {
                val viewLeftDp = hScroll.value / density.density.coerceAtLeast(0.5f)
                val viewRightDp = viewLeftDp + viewportWidthDp
                val rawStart = WsFastScrollMath.computeColIndexAtOffsetDp(colLeftOffsetsDp, numCols, viewLeftDp)
                val rawEnd = WsFastScrollMath.computeColIndexAtOffsetDp(colLeftOffsetsDp, numCols, viewRightDp)
                val overscanCols = 6
                val chunkCols = 4
                var startCol = (((rawStart - overscanCols).coerceAtLeast(0)) / chunkCols) * chunkCols
                var endCol = ((((rawEnd + overscanCols).coerceAtMost(numCols - 1)) / chunkCols) + 1) * chunkCols - 1
                endCol = endCol.coerceAtMost(numCols - 1)
                // Keep any merged region that spans across the left/right window boundary intact
                var expanded = true
                while (expanded && sheet.merged.isNotEmpty()) {
                    expanded = false
                    sheet.merged.forEach { m ->
                        if (m.startCol <= endCol && m.endCol >= startCol) {
                            val nextStart = m.startCol.coerceAtLeast(0)
                            val nextEnd = m.endCol.coerceAtMost(numCols - 1)
                            if (nextStart < startCol) { startCol = nextStart; expanded = true }
                            if (nextEnd > endCol) { endCol = nextEnd; expanded = true }
                        }
                    }
                }
                val leftSpacer = colLeftOffsetsDp[startCol].coerceAtLeast(0f)
                val rightSpacer = (colLeftOffsetsDp[numCols] - colLeftOffsetsDp[endCol + 1]).coerceAtLeast(0f)
                Triple(startCol..endCol, leftSpacer, rightSpacer)
            }
        }
    }

    Box(modifier = Modifier.renderNodeScrollLayer().horizontalScroll(hScroll, enabled = false)) {
        Column {
            if (topSpacerDp > 0.dp) key("cells_top_spacer") { WsVirtualSpacer(heightDp = topSpacerDp) }
            windowRows.forEach { r ->
                key(r) {
                    WsSheetsGridRow(
                        r = r,
                        sheet = sheet,
                        evaluatedValues = evaluatedValues,
                        breakPlan = breakPlan,
                        mergedAt = mergedAt,
                        liveFormulaRefs = liveFormulaRefs,
                        numCols = numCols,
                        colRange = horizontalWindow.first,
                        leftColSpacerDp = horizontalWindow.second.dp,
                        rightColSpacerDp = horizontalWindow.third.dp,
                        defaultColW = defaultColW,
                        defaultRowH = defaultRowH,
                        scale = scale,
                        viewMode = viewMode,
                        activeDrawTool = activeDrawTool,
                        selectedRow = selectedRow,
                        selectedCol = selectedCol,
                        effectiveRowRange = effectiveRowRange,
                        effectiveColRange = effectiveColRange,
                        normCellRange = normCellRange,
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
                        dottedStroke = dottedStroke,
                        tapAgainEnabled = tapAgainEnabled,
                        doubleTapEnabled = doubleTapEnabled,
                        doubleTapWindowMs = doubleTapWindowMs,
                        delayedTapMs = delayedTapMs,
                        inlineFocus = inlineFocus,
                        tapTracker = tapTracker,
                        tapScope = tapScope,
                        contextCell = contextCell,
                        onSetContextCell = onSetContextCell,
                        openValidationKey = openValidationKey,
                        onSetOpenValidationKey = onSetOpenValidationKey,
                        onSetOpenFilterCol = onSetOpenFilterCol,
                        lastInsertRowCount = lastInsertRowCount,
                        hasClipboard = hasClipboard,
                        onSelectCell = onSelectCell,
                        onStartInlineEdit = onStartInlineEdit,
                        onInlineTextChange = onInlineTextChange,
                        onFormulaCursorPosChange = onFormulaCursorPosChange,
                        onCommitInlineEdit = onCommitInlineEdit,
                        onInsertFormulaCellRef = onInsertFormulaCellRef,
                        onSetCellValueDirect = onSetCellValueDirect,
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
                        onEscKey = onEscKey,
                        onTabKey = onTabKey
                    )
                }
            }
            if (bottomSpacerDp > 0.dp) key("cells_bot_spacer") { WsVirtualSpacer(heightDp = bottomSpacerDp) }
        }

        WsSheetsCellRangeOverlay(
            normCellRange = normCellRange,
            hScroll = hScroll,
            vScroll = vScroll,
            viewportWidthDp = viewportWidthDp,
            viewportHeightDp = viewportHeightDp,
            onDragActiveChange = onDragActiveChange,
            effectiveRowRange = effectiveRowRange,
            effectiveColRange = effectiveColRange,
            selectAll = selectAll,
            selectedRow = selectedRow,
            selectedCol = selectedCol,
            numCols = numCols,
            visibleRows = visibleRows,
            visibleRowIndexMap = visibleRowIndexMap,
            colLeftOffsetsDp = colLeftOffsetsDp,
            rowTopOffsetsDp = rowTopOffsetsDp,
            activeResizingCol = activeResizingCol,
            activeResizingRow = activeResizingRow,
            isInlineEditing = isInlineEditing,
            hasHeaderRangeSelection = effectiveRowRange != null || effectiveColRange != null || selectAll,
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
            }
        )

        // Unified Google Sheets-style dashed colored borders filtered to the currently visible sheet
        val visibleFormulaRefs = remember(liveFormulaRefs, sheet.name, originSheetName) {
            liveFormulaRefs.filter { matchesFormulaRefSheet(it.sheetName, sheet.name, originSheetName) }
        }
        if (visibleFormulaRefs.isNotEmpty() && (isInlineEditing || isFormulaBarFocused)) {
            WsFormulaRefRangeOverlay(
                refs = visibleFormulaRefs,
                formulaText = liveFormulaText,
                formulaCursorPos = formulaCursorPos,
                numCols = numCols,
                visibleRows = visibleRows,
                visibleRowIndexMap = visibleRowIndexMap,
                colLeftOffsetsDp = colLeftOffsetsDp,
                rowTopOffsetsDp = rowTopOffsetsDp,
                dashedEffect = dottedStroke,
                hScroll = hScroll,
                vScroll = vScroll,
                viewportWidthDp = viewportWidthDp,
                viewportHeightDp = viewportHeightDp,
                canDragRange = onInsertFormulaCellRef != null &&
                    isInFormulaRefMode(liveFormulaText, isInlineEditing || isFormulaBarFocused, formulaCursorPos),
                onResizeRange = { resizedRange ->
                    onInsertFormulaCellRef?.invoke(resizedRange.formatRef())
                    if (isInlineEditing) {
                        try { inlineFocus.requestFocus() } catch (_: Exception) {}
                    }
                }
            )
        }

        if (viewMode == WsSheetViewMode.PAGE_BREAK) {
            WsSheetsPageBreakOverlay(
                sheet = sheet,
                pageSetup = pageSetup,
                breakPlan = breakPlan,
                numCols = numCols,
                numRows = numRows,
                visibleRows = visibleRows,
                visibleRowIndexMap = visibleRowIndexMap,
                colLeftOffsetsDp = colLeftOffsetsDp,
                rowTopOffsetsDp = rowTopOffsetsDp,
                defaultColW = defaultColW,
                defaultRowH = defaultRowH,
                scale = scale,
                selectedRow = selectedRow,
                selectedCol = selectedCol,
                showQuickPageLayoutMenu = showQuickPageLayoutMenu,
                onSetShowQuickPageLayoutMenu = onSetShowQuickPageLayoutMenu,
                onUpdatePageBreak = onUpdatePageBreak,
                onUpdatePrintAreaBounds = onUpdatePrintAreaBounds,
                onToggleOrientation = onToggleOrientation,
                onCyclePaperSize = onCyclePaperSize,
                onCycleMarginPreset = onCycleMarginPreset,
                onToggleFitToOnePage = onToggleFitToOnePage,
                onSetPrintAreaToSelection = onSetPrintAreaToSelection,
                onResetPageBreaks = onResetPageBreaks,
                onOpenPageSetup = { onCellAction("PAGE_SETUP", selectedRow, selectedCol) },
                hScroll = hScroll,
                vScroll = vScroll,
                viewportWidthDp = viewportWidthDp,
                viewportHeightDp = viewportHeightDp,
                onDragActiveChange = onDragActiveChange
            )
        }
    }
}

// Extracted per-row composable so Compose keys and skips rows cleanly during 2D scrolling
@Composable
private fun WsSheetsGridRow(
    r: Int,
    sheet: WsSheetData,
    evaluatedValues: Map<String, String>,
    breakPlan: SheetPageBreakPlan,
    mergedAt: Map<Long, WsMergedRegion>,
    liveFormulaRefs: List<FormulaRefHighlight>,
    numCols: Int,
    colRange: IntRange = 0 until numCols,
    leftColSpacerDp: Dp = 0.dp,
    rightColSpacerDp: Dp = 0.dp,
    defaultColW: Float,
    defaultRowH: Float,
    scale: Float,
    viewMode: WsSheetViewMode,
    activeDrawTool: WsDrawTool,
    selectedRow: Int,
    selectedCol: Int,
    effectiveRowRange: IntRange?,
    effectiveColRange: IntRange?,
    normCellRange: WsCellRange?,
    selectAll: Boolean,
    precedents: Set<String>,
    dependents: Set<String>,
    liveFormulaText: String,
    isInlineEditing: Boolean,
    isFormulaBarFocused: Boolean,
    formulaCursorPos: Int,
    editingTargetRow: Int,
    editingTargetCol: Int,
    isEditingOnOriginSheet: Boolean,
    originSheetName: String,
    onInterceptSoftChange: ((oldText: String, newText: String, newCursor: Int) -> Pair<String, Int>?)?,
    showFormulas: Boolean,
    maxAll: Double,
    minAll: Double,
    top3Cutoff: Double,
    dottedStroke: PathEffect,
    tapAgainEnabled: Boolean,
    doubleTapEnabled: Boolean,
    doubleTapWindowMs: Int,
    delayedTapMs: Int,
    inlineFocus: FocusRequester,
    tapTracker: WsGridTapTracker,
    tapScope: kotlinx.coroutines.CoroutineScope,
    contextCell: Pair<Int, Int>?,
    onSetContextCell: (Pair<Int, Int>?) -> Unit,
    openValidationKey: String?,
    onSetOpenValidationKey: (String?) -> Unit,
    onSetOpenFilterCol: (Int?) -> Unit,
    lastInsertRowCount: Int,
    hasClipboard: Boolean,
    onSelectCell: (Int, Int) -> Unit,
    onStartInlineEdit: (Int, Int) -> Unit,
    onInlineTextChange: (String) -> Unit,
    onFormulaCursorPosChange: ((Int) -> Unit)?,
    onCommitInlineEdit: () -> Unit,
    onInsertFormulaCellRef: ((String) -> Unit)?,
    onSetCellValueDirect: (Int, Int, String) -> Unit,
    onCellAction: (String, Int, Int) -> Unit,
    onRowAction: (String, Int) -> Unit,
    onColAction: (String, Int) -> Unit,
    onSetCellFillColor: ((Int, Int, Color?) -> Unit)?,
    onSetCellTextColor: ((Int, Int, Color?) -> Unit)?,
    onInsertRowsCount: ((Int, Int) -> Unit)?,
    onInsertColsCount: ((Int, Int) -> Unit)?,
    onOpenFormatCells: ((Int, Int) -> Unit)?,
    onOpenHyperlink: ((Int, Int) -> Unit)?,
    onOpenComment: ((Int, Int) -> Unit)?,
    onOpenLink: (String) -> Unit,
    onEscKey: (() -> Unit)?,
    onTabKey: (() -> Unit)?
) {
    val p = LocalWsPalette.current
    val rowH = ((sheet.rowHeightsDp[r] ?: defaultRowH) * scale).dp
    fun isColHidden(colIdx: Int): Boolean =
        colIdx in sheet.hiddenCols || (sheet.colGroupCollapsed && colIdx in sheet.groupedCols)

    Row {
        if (leftColSpacerDp > 0.dp) WsVirtualSpacer(widthDp = leftColSpacerDp)
        for (c in colRange) {
            if (isColHidden(c)) continue
            val merge = mergedAt[(r.toLong() shl 20) or (c.toLong() and 0xFFFFFL)]
            if (merge != null && !merge.isOrigin(r, c)) {
                if (r > merge.startRow && c == merge.startCol) {
                    var skipWVal = 0f
                    for (mc in merge.startCol..merge.endCol.coerceAtMost(numCols - 1)) {
                        if (!isColHidden(mc)) skipWVal += (sheet.colWidthsDp[mc] ?: defaultColW) * scale
                    }
                    if (skipWVal > 0f) {
                        val originStyle = sheet.styles[wsCellKey(merge.startRow, merge.startCol)]
                        Spacer(
                            Modifier
                                .width(skipWVal.dp)
                                .height(rowH)
                                .background(originStyle?.fillColor ?: p.gridBg)
                        )
                    }
                }
                continue
            }
            val spanCols = if (merge != null) merge.endCol - merge.startCol + 1 else 1
            var colWVal = 0f
            for (mc in c until (c + spanCols).coerceAtMost(numCols)) {
                if (!isColHidden(mc)) colWVal += (sheet.colWidthsDp[mc] ?: defaultColW) * scale
            }
            if (colWVal <= 0f) continue
            WsSheetsGridCellItem(
                r = r,
                c = c,
                colW = colWVal.dp,
                rowH = rowH,
                sheet = sheet,
                evaluatedValues = evaluatedValues,
                breakPlan = breakPlan,
                liveFormulaRefs = liveFormulaRefs,
                viewMode = viewMode,
                activeDrawTool = activeDrawTool,
                selectedRow = selectedRow,
                selectedCol = selectedCol,
                effectiveRowRange = effectiveRowRange,
                effectiveColRange = effectiveColRange,
                normCellRange = normCellRange,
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
                scale = scale,
                maxAll = maxAll,
                minAll = minAll,
                top3Cutoff = top3Cutoff,
                dottedStroke = dottedStroke,
                tapAgainEnabled = tapAgainEnabled,
                doubleTapEnabled = doubleTapEnabled,
                doubleTapWindowMs = doubleTapWindowMs,
                delayedTapMs = delayedTapMs,
                inlineFocus = inlineFocus,
                tapTracker = tapTracker,
                tapScope = tapScope,
                isContextOpen = contextCell == (r to c),
                onSetContextCell = onSetContextCell,
                isValidationOpen = openValidationKey == wsCellKey(r, c),
                onSetOpenValidationKey = onSetOpenValidationKey,
                onSetOpenFilterCol = onSetOpenFilterCol,
                lastInsertRowCount = lastInsertRowCount,
                hasClipboard = hasClipboard,
                isMergedAtCell = merge != null,
                onSelectCell = onSelectCell,
                onStartInlineEdit = onStartInlineEdit,
                onInlineTextChange = onInlineTextChange,
                onFormulaCursorPosChange = onFormulaCursorPosChange,
                onCommitInlineEdit = onCommitInlineEdit,
                onInsertFormulaCellRef = onInsertFormulaCellRef,
                onSetCellValueDirect = onSetCellValueDirect,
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
                onEscKey = onEscKey,
                onTabKey = onTabKey
            )
        }
        if (rightColSpacerDp > 0.dp) WsVirtualSpacer(widthDp = rightColSpacerDp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WsSheetsGridCellItem(
    r: Int,
    c: Int,
    colW: Dp,
    rowH: Dp,
    sheet: WsSheetData,
    evaluatedValues: Map<String, String>,
    breakPlan: SheetPageBreakPlan,
    liveFormulaRefs: List<FormulaRefHighlight>,
    viewMode: WsSheetViewMode,
    activeDrawTool: WsDrawTool,
    selectedRow: Int,
    selectedCol: Int,
    effectiveRowRange: IntRange?,
    effectiveColRange: IntRange?,
    normCellRange: WsCellRange?,
    selectAll: Boolean,
    precedents: Set<String>,
    dependents: Set<String>,
    liveFormulaText: String,
    isInlineEditing: Boolean,
    isFormulaBarFocused: Boolean,
    formulaCursorPos: Int,
    editingTargetRow: Int,
    editingTargetCol: Int,
    isEditingOnOriginSheet: Boolean,
    originSheetName: String,
    onInterceptSoftChange: ((oldText: String, newText: String, newCursor: Int) -> Pair<String, Int>?)?,
    showFormulas: Boolean,
    scale: Float,
    maxAll: Double,
    minAll: Double,
    top3Cutoff: Double,
    dottedStroke: PathEffect,
    tapAgainEnabled: Boolean,
    doubleTapEnabled: Boolean,
    doubleTapWindowMs: Int,
    delayedTapMs: Int,
    inlineFocus: FocusRequester,
    tapTracker: WsGridTapTracker,
    tapScope: kotlinx.coroutines.CoroutineScope,
    isContextOpen: Boolean,
    onSetContextCell: (Pair<Int, Int>?) -> Unit,
    isValidationOpen: Boolean,
    onSetOpenValidationKey: (String?) -> Unit,
    onSetOpenFilterCol: (Int?) -> Unit,
    lastInsertRowCount: Int,
    hasClipboard: Boolean,
    isMergedAtCell: Boolean,
    onSelectCell: (Int, Int) -> Unit,
    onStartInlineEdit: (Int, Int) -> Unit,
    onInlineTextChange: (String) -> Unit,
    onFormulaCursorPosChange: ((Int) -> Unit)?,
    onCommitInlineEdit: () -> Unit,
    onInsertFormulaCellRef: ((String) -> Unit)?,
    onSetCellValueDirect: (Int, Int, String) -> Unit,
    onCellAction: (String, Int, Int) -> Unit,
    onRowAction: (String, Int) -> Unit,
    onColAction: (String, Int) -> Unit,
    onSetCellFillColor: ((Int, Int, Color?) -> Unit)?,
    onSetCellTextColor: ((Int, Int, Color?) -> Unit)?,
    onInsertRowsCount: ((Int, Int) -> Unit)?,
    onInsertColsCount: ((Int, Int) -> Unit)?,
    onOpenFormatCells: ((Int, Int) -> Unit)?,
    onOpenHyperlink: ((Int, Int) -> Unit)?,
    onOpenComment: ((Int, Int) -> Unit)?,
    onOpenLink: (String) -> Unit,
    onEscKey: (() -> Unit)?,
    onTabKey: (() -> Unit)?
) {
    val p = LocalWsPalette.current
    val key = wsCellKey(r, c)
    val raw = sheet.cells[key].orEmpty()
    val style = sheet.styles[key]
    val isSelected = r == selectedRow && c == selectedCol
    val inCellRectRange = normCellRange?.contains(r, c) == true
    val inHighlightRange = selectAll ||
        inCellRectRange ||
        (effectiveRowRange != null && r in effectiveRowRange) ||
        (effectiveColRange != null && c in effectiveColRange)
    val isPrecedent = key in precedents
    val isDependent = key in dependents
    val hasComment = !sheet.comments[key].isNullOrBlank()
    val linkUrl = sheet.links[key]
    val isCheckbox = key in sheet.checkboxes
    val sparkData = sheet.sparklines[key]
    val validation = sheet.validations[key]
    val keyboard = LocalSoftwareKeyboardController.current

    val isEditingAny = isInlineEditing || isFormulaBarFocused
    val isEditingThisCell = isEditingAny && isEditingOnOriginSheet && r == editingTargetRow && c == editingTargetCol
    val effectiveRaw = if (isEditingThisCell) liveFormulaText else raw
    val evalVal = if (isEditingThisCell) null else evaluatedValues[key]
    val fallbackCells = if (effectiveRaw.startsWith("=") && evalVal == null) sheet.cells else emptyMap()
    val display = remember(effectiveRaw, style, showFormulas, fallbackCells, isEditingThisCell, evalVal, sheet.namedRanges) {
        if (isEditingThisCell) effectiveRaw
        else wsFormatDisplayValue(effectiveRaw, style, showFormulas, fallbackCells, evalVal, sheet.namedRanges)
    }

    val numVal = remember(effectiveRaw, evalVal) { (evalVal ?: effectiveRaw).toDoubleOrNull() }
    val rawIsNumeric = remember(effectiveRaw, numVal) {
        if (evalVal == null) numVal != null else effectiveRaw.toDoubleOrNull() != null
    }
    var condBg: Color? = null
    var dataBarRatio = 0f
    if (sheet.condRules.isNotEmpty() && numVal != null) {
        sheet.condRules.forEach { rule ->
            if (rule.colIndex != -1 && rule.colIndex != c) return@forEach
            when (rule.type) {
                WsCondRuleType.HIGHLIGHT_GT -> if (numVal > rule.threshold) condBg = Color(0xFFC6EFCE)
                WsCondRuleType.HIGHLIGHT_LT -> if (numVal < rule.threshold) condBg = Color(0xFFFFC7CE)
                WsCondRuleType.TOP_3 -> if (numVal >= top3Cutoff) condBg = Color(0xFFFFEB9C)
                WsCondRuleType.DATA_BARS -> {
                    val span = (maxAll - minAll.coerceAtMost(0.0)).takeIf { it > 0.0 } ?: 1.0
                    dataBarRatio = ((numVal - minAll.coerceAtMost(0.0)) / span).toFloat().coerceIn(0.05f, 1f)
                }
                WsCondRuleType.COLOR_SCALE -> {
                    val span = (maxAll - minAll).takeIf { it > 0.0 } ?: 1.0
                    val t = ((numVal - minAll) / span).toFloat().coerceIn(0f, 1f)
                    condBg = lerp(Color(0xFFFCA5A5), Color(0xFF86EFAC), t)
                }
            }
        }
    }

    val inPrintArea = r in breakPlan.printMinRow..breakPlan.printMaxRow &&
        c in breakPlan.printMinCol..breakPlan.printMaxCol
    val isPageBreakMode = viewMode == WsSheetViewMode.PAGE_BREAK
    val cellBg = style?.fillColor
        ?: condBg
        ?: if (inHighlightRange && !isSelected) p.selectionTint
        else if (isPageBreakMode && !inPrintArea) Color(0xFF94A3B8).copy(alpha = 0.28f)
        else p.gridBg

    val hAlign = when (style?.hAlign) {
        WsHAlign.CENTER -> TextAlign.Center
        WsHAlign.RIGHT -> TextAlign.End
        else -> if (rawIsNumeric) TextAlign.End else TextAlign.Start
    }
    val contentAlign = when {
        style?.vAlign == WsVAlign.TOP && style.hAlign == WsHAlign.CENTER -> Alignment.TopCenter
        style?.vAlign == WsVAlign.TOP && style.hAlign == WsHAlign.RIGHT -> Alignment.TopEnd
        style?.vAlign == WsVAlign.TOP -> Alignment.TopStart
        style?.vAlign == WsVAlign.BOTTOM && style.hAlign == WsHAlign.CENTER -> Alignment.BottomCenter
        style?.vAlign == WsVAlign.BOTTOM && style.hAlign == WsHAlign.RIGHT -> Alignment.BottomEnd
        style?.vAlign == WsVAlign.BOTTOM -> Alignment.BottomStart
        style?.hAlign == WsHAlign.CENTER -> Alignment.Center
        style?.hAlign == WsHAlign.RIGHT -> Alignment.CenterEnd
        rawIsNumeric -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }

    val matchingFormulaRef = liveFormulaRefs.firstOrNull {
        matchesFormulaRefSheet(it.sheetName, sheet.name, originSheetName) && it.range.contains(r, c)
    }
    val borderMod = when {
        isSelected && isEditingOnOriginSheet -> Modifier.border(2.dp, p.themeAccent)
        isSelected -> Modifier.border(1.5.dp, p.themeAccent.copy(alpha = 0.55f))
        // Unified dashed border is drawn by WsFormulaRefRangeOverlay; keep only subtle cell fill tint here
        matchingFormulaRef != null -> Modifier
            .background(matchingFormulaRef.color.copy(alpha = 0.08f))
            .then(if (sheet.showGridlines) Modifier.border(0.5.dp, p.gridLine) else Modifier)
        isPrecedent -> Modifier.border(1.8.dp, Color(0xFF2563EB))
        isDependent -> Modifier.border(1.8.dp, Color(0xFFD97706))
        style?.borderMode == WsBorderMode.THICK_BOX -> Modifier.border(1.6.dp, p.gridTextPrimary)
        style?.borderMode == WsBorderMode.ALL || style?.borderAll == true -> Modifier.border(0.9.dp, p.gridTextPrimary.copy(alpha = 0.78f))
        style?.borderMode == WsBorderMode.OUTSIDE -> Modifier.border(1.2.dp, p.gridTextPrimary)
        style?.borderMode == WsBorderMode.BOTTOM -> Modifier.drawBehind {
            drawLine(p.gridTextPrimary, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), strokeWidth = 2.2f)
        }
        style?.borderMode == WsBorderMode.TOP -> Modifier.drawBehind {
            drawLine(p.gridTextPrimary, Offset(0f, 1f), Offset(size.width, 1f), strokeWidth = 2.2f)
        }
        style?.borderMode == WsBorderMode.LEFT -> Modifier.drawBehind {
            drawLine(p.gridTextPrimary, Offset(1f, 0f), Offset(1f, size.height), strokeWidth = 2.2f)
        }
        style?.borderMode == WsBorderMode.RIGHT -> Modifier.drawBehind {
            drawLine(p.gridTextPrimary, Offset(size.width - 1f, 0f), Offset(size.width - 1f, size.height), strokeWidth = 2.2f)
        }
        style?.borderMode == WsBorderMode.DOUBLE_BOTTOM -> Modifier.drawBehind {
            drawLine(p.gridTextPrimary, Offset(0f, size.height - 3.5f), Offset(size.width, size.height - 3.5f), strokeWidth = 1.4f)
            drawLine(p.gridTextPrimary, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), strokeWidth = 1.4f)
        }
        style?.borderMode == WsBorderMode.TOP_BOTTOM -> Modifier.drawBehind {
            drawLine(p.gridTextPrimary, Offset(0f, 1f), Offset(size.width, 1f), strokeWidth = 1.6f)
            drawLine(p.gridTextPrimary, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), strokeWidth = 1.6f)
        }
        style?.borderMode == WsBorderMode.TOP_DOUBLE_BOTTOM -> Modifier.drawBehind {
            drawLine(p.gridTextPrimary, Offset(0f, 1f), Offset(size.width, 1f), strokeWidth = 1.6f)
            drawLine(p.gridTextPrimary, Offset(0f, size.height - 3.5f), Offset(size.width, size.height - 3.5f), strokeWidth = 1.4f)
            drawLine(p.gridTextPrimary, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), strokeWidth = 1.4f)
        }
        sheet.showGridlines -> Modifier.border(0.5.dp, p.gridLine)
        else -> Modifier
    }

    val hasCustomCellFill = style?.fillColor != null || condBg != null

    Box(contentAlignment = Alignment.BottomStart) {
        Box(
            modifier = Modifier
                .width(colW)
                .height(rowH)
                .background(cellBg)
                .then(
                    if (inHighlightRange && !isSelected && hasCustomCellFill) Modifier.drawBehind {
                        drawRect(p.selectionTint)
                    } else Modifier
                )
                .then(
                    if (dataBarRatio > 0f) Modifier.drawBehind {
                        drawRect(Color(0x5510B981), size = Size(size.width * dataBarRatio, size.height))
                    } else Modifier
                )
                .then(borderMod)
                .then(
                    if (activeDrawTool == WsDrawTool.SELECT) {
                        val latestIsSelected by rememberUpdatedState(isSelected)
                        val latestIsEditingTarget by rememberUpdatedState(isEditingOnOriginSheet && r == editingTargetRow && c == editingTargetCol)
                        val latestIsInlineEditing by rememberUpdatedState(isInlineEditing)
                        val latestEffRowRange by rememberUpdatedState(effectiveRowRange)
                        val latestEffColRange by rememberUpdatedState(effectiveColRange)
                        val latestSelectAll by rememberUpdatedState(selectAll)
                        val latestTapAgain by rememberUpdatedState(tapAgainEnabled)
                        val latestDoubleTap by rememberUpdatedState(doubleTapEnabled)
                        val latestDoubleWindowMs by rememberUpdatedState(doubleTapWindowMs)
                        val latestDelayedTapMs by rememberUpdatedState(delayedTapMs)
                        val latestFormulaText by rememberUpdatedState(liveFormulaText)
                        val latestFormulaFocused by rememberUpdatedState(isFormulaBarFocused)
                        val latestFormulaCursor by rememberUpdatedState(formulaCursorPos)
                        val latestRaw by rememberUpdatedState(raw)
                        val latestIsCheckbox by rememberUpdatedState(isCheckbox)
                        val latestValidation by rememberUpdatedState(validation)
                        val latestProtected by rememberUpdatedState(sheet.isProtected)
                        val latestOnSelectCell by rememberUpdatedState(onSelectCell)
                        val latestOnStartInlineEdit by rememberUpdatedState(onStartInlineEdit)
                        val latestOnInsertRef by rememberUpdatedState(onInsertFormulaCellRef)
                        val latestOnSetCellDirect by rememberUpdatedState(onSetCellValueDirect)
                        val latestOnSetContextCell by rememberUpdatedState(onSetContextCell)
                        val latestOnSetValidationKey by rememberUpdatedState(onSetOpenValidationKey)
                        Modifier.combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                val now = SystemClock.uptimeMillis()
                                val sameCell = tapTracker.lastCellKey == key && tapTracker.lastUptimeMs > 0L
                                val elapsed = if (sameCell) now - tapTracker.lastUptimeMs else Long.MAX_VALUE
                                val doubleWindow = latestDoubleWindowMs.coerceIn(100, 1000).toLong()
                                val delayedStart = if (latestDoubleTap) doubleWindow + 1L else 0L
                                val delayedEnd = maxOf(latestDelayedTapMs.toLong(), delayedStart)
                                val isDoubleTap = latestDoubleTap && sameCell && elapsed in 0L..doubleWindow
                                val isDelayedTap = latestTapAgain &&
                                    latestIsSelected &&
                                    !latestIsInlineEditing &&
                                    latestEffRowRange == null &&
                                    latestEffColRange == null &&
                                    !latestSelectAll &&
                                    sameCell &&
                                    elapsed in delayedStart..delayedEnd
                                val insertRefFn = latestOnInsertRef
                                val canInsertRef = insertRefFn != null &&
                                    !latestIsEditingTarget &&
                                    isInFormulaRefMode(
                                        latestFormulaText,
                                        latestIsInlineEditing || latestFormulaFocused,
                                        latestFormulaCursor
                                    )
                                when {
                                    canInsertRef -> {
                                        tapTracker.delayedMenuJob?.cancel()
                                        tapTracker.lastCellKey = null
                                        tapTracker.lastUptimeMs = 0L
                                        insertRefFn?.invoke(key)
                                        keyboard?.hide()
                                        if (latestIsInlineEditing) {
                                            runCatching { inlineFocus.requestFocus() }
                                        }
                                    }
                                    latestIsCheckbox -> {
                                        tapTracker.delayedMenuJob?.cancel()
                                        tapTracker.lastCellKey = null
                                        tapTracker.lastUptimeMs = 0L
                                        val next = if (latestRaw.equals("TRUE", true)) "FALSE" else "TRUE"
                                        latestOnSetCellDirect(r, c, next)
                                    }
                                    isDoubleTap && !latestProtected -> {
                                        tapTracker.delayedMenuJob?.cancel()
                                        tapTracker.delayedMenuJob = null
                                        tapTracker.lastCellKey = null
                                        tapTracker.lastUptimeMs = 0L
                                        latestOnSetContextCell(null)
                                        latestOnStartInlineEdit(r, c)
                                    }
                                    latestIsSelected && latestValidation?.type == "LIST" && !latestProtected -> {
                                        tapTracker.delayedMenuJob?.cancel()
                                        tapTracker.lastCellKey = null
                                        tapTracker.lastUptimeMs = 0L
                                        latestOnSetValidationKey(key)
                                    }
                                    isDelayedTap -> {
                                        // Delayed tap in (doubleWindow+1..delayedTapMs) opens quick context menu without timer overlap
                                        tapTracker.delayedMenuJob?.cancel()
                                        tapTracker.delayedMenuJob = null
                                        tapTracker.lastCellKey = null
                                        tapTracker.lastUptimeMs = 0L
                                        latestOnSetContextCell(r to c)
                                    }
                                    else -> {
                                        tapTracker.delayedMenuJob?.cancel()
                                        tapTracker.lastCellKey = key
                                        tapTracker.lastUptimeMs = now
                                        latestOnSetContextCell(null)
                                        latestOnSelectCell(r, c)
                                    }
                                }
                            },
                            onLongClick = {
                                // Long press invalidates both double-tap and delayed-tap gestures on this cell
                                tapTracker.delayedMenuJob?.cancel()
                                tapTracker.delayedMenuJob = null
                                tapTracker.lastCellKey = null
                                tapTracker.lastUptimeMs = 0L
                                latestOnSelectCell(r, c)
                                latestOnSetContextCell(r to c)
                            }
                        )
                    } else Modifier
                )
                .padding(start = (4 + (style?.indent ?: 0) * 6).dp, end = 4.dp),
            contentAlignment = contentAlign
        ) {
            WsSheetsGridCellContent(
                r = r,
                c = c,
                key = key,
                raw = raw,
                display = display,
                style = style,
                sheet = sheet,
                linkUrl = linkUrl,
                isCheckbox = isCheckbox,
                sparkData = sparkData,
                hasComment = hasComment,
                validation = validation,
                isSelected = isSelected,
                isEditingThisCell = isEditingThisCell,
                isInlineEditing = isInlineEditing,
                liveFormulaText = liveFormulaText,
                formulaCursorPos = formulaCursorPos,
                onInterceptSoftChange = onInterceptSoftChange,
                scale = scale,
                hAlign = hAlign,
                inlineFocus = inlineFocus,
                onInlineTextChange = onInlineTextChange,
                onFormulaCursorPosChange = onFormulaCursorPosChange,
                onCommitInlineEdit = onCommitInlineEdit,
                onSetOpenFilterCol = onSetOpenFilterCol,
                onSetOpenValidationKey = onSetOpenValidationKey,
                onEscKey = onEscKey,
                onTabKey = onTabKey
            )
        }

        if (isValidationOpen && validation?.type == "LIST") {
            CrystalFloatingPopup(
                expanded = true,
                onDismissRequest = { onSetOpenValidationKey(null) }
            ) {
                validation.options.forEach { opt ->
                    WsMenuItem(opt, {
                        onSetCellValueDirect(r, c, opt)
                        onSetOpenValidationKey(null)
                    }, selected = raw == opt)
                }
            }
        }

        if (isContextOpen) {
            WsSheetsCellContextMenu(
                row = r,
                col = c,
                expanded = true,
                style = style,
                linkUrl = linkUrl,
                rawValue = raw,
                hasComment = hasComment,
                hasClipboard = hasClipboard,
                selectedCellRange = normCellRange,
                isMergedAtCell = isMergedAtCell,
                lastInsertRowCount = lastInsertRowCount,
                onDismiss = { onSetContextCell(null) },
                onCellAction = onCellAction,
                onRowAction = onRowAction,
                onColAction = onColAction,
                onStartInlineEdit = onStartInlineEdit,
                onSetCellFillColor = onSetCellFillColor,
                onSetCellTextColor = onSetCellTextColor,
                onInsertRowsCount = onInsertRowsCount,
                onInsertColsCount = onInsertColsCount,
                onOpenFormatCells = onOpenFormatCells,
                onOpenHyperlink = onOpenHyperlink,
                onOpenComment = onOpenComment,
                onOpenLink = onOpenLink
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.WsSheetsGridCellContent(
    r: Int,
    c: Int,
    key: String,
    raw: String,
    display: String,
    style: WsCellStyle?,
    sheet: WsSheetData,
    linkUrl: String?,
    isCheckbox: Boolean,
    sparkData: List<Float>?,
    hasComment: Boolean,
    validation: WsDataValidation?,
    isSelected: Boolean,
    isEditingThisCell: Boolean,
    isInlineEditing: Boolean,
    liveFormulaText: String,
    formulaCursorPos: Int,
    onInterceptSoftChange: ((oldText: String, newText: String, newCursor: Int) -> Pair<String, Int>?)?,
    scale: Float,
    hAlign: TextAlign,
    inlineFocus: FocusRequester,
    onInlineTextChange: (String) -> Unit,
    onFormulaCursorPosChange: ((Int) -> Unit)?,
    onCommitInlineEdit: () -> Unit,
    onSetOpenFilterCol: (Int?) -> Unit,
    onSetOpenValidationKey: (String?) -> Unit,
    onEscKey: (() -> Unit)?,
    onTabKey: (() -> Unit)?
) {
    val p = LocalWsPalette.current
    val hasDarkFill = style?.fillColor != null && style.fillColor.luminance() < 0.35f
    val resolvedTextColor = when {
        style?.textColor == null -> if (hasDarkFill) Color.White else p.gridTextPrimary
        hasDarkFill && style.textColor.luminance() < 0.35f -> Color.White
        !hasDarkFill && style.textColor.luminance() > 0.85f -> p.gridTextPrimary
        else -> style.textColor
    }

    when {
        sparkData != null && sparkData.size >= 2 -> {
            Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                val mn = sparkData.minOrNull() ?: 0f
                val mx = (sparkData.maxOrNull() ?: 1f).coerceAtLeast(mn + 0.01f)
                val step = size.width / (sparkData.size - 1)
                val path = Path().apply {
                    sparkData.forEachIndexed { idx, v ->
                        val y = size.height - ((v - mn) / (mx - mn)) * size.height
                        if (idx == 0) moveTo(0f, y) else lineTo(idx * step, y)
                    }
                }
                drawPath(path, color = p.themeAccent, style = Stroke(width = 2.5f))
            }
        }
        isCheckbox -> {
            val checked = raw.equals("TRUE", true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (checked) p.themeAccent else Color.Transparent)
                        .border(1.2.dp, if (checked) p.themeAccent else p.strongDivider, RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (checked) Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                }
                Text(if (checked) "TRUE" else "FALSE", fontSize = 9.5.sp, color = p.gridTextSecondary)
            }
        }
        isEditingThisCell && isInlineEditing -> {
            val inlineKeyboard = LocalSoftwareKeyboardController.current
            val safeInlineCursor = formulaCursorPos.coerceIn(0, liveFormulaText.length)
            var inlineFieldValue by remember {
                mutableStateOf(TextFieldValue(liveFormulaText, TextRange(safeInlineCursor)))
            }
            // Wait one frame after BasicTextField attaches so requestFocus always succeeds and opens IME
            LaunchedEffect(key, isInlineEditing) {
                if (isInlineEditing) {
                    withFrameNanos { }
                    runCatching { inlineFocus.requestFocus() }
                    inlineKeyboard?.show()
                }
            }
            LaunchedEffect(liveFormulaText, safeInlineCursor) {
                if (inlineFieldValue.text != liveFormulaText || inlineFieldValue.selection.end != safeInlineCursor) {
                    inlineFieldValue = TextFieldValue(
                        text = liveFormulaText,
                        selection = TextRange(safeInlineCursor.coerceIn(0, liveFormulaText.length))
                    )
                }
            }
            val inlineRefHighlights = remember(liveFormulaText) {
                if (liveFormulaText.trimStart().startsWith("=")) extractFormulaRefHighlights(liveFormulaText)
                else emptyList()
            }
            val inlineFormulaTransform = remember(inlineRefHighlights, resolvedTextColor) {
                if (inlineRefHighlights.isEmpty()) {
                    VisualTransformation.None
                } else {
                    VisualTransformation { input ->
                        val styled = buildColoredFormulaAnnotatedString(input.text, inlineRefHighlights, resolvedTextColor)
                        val out = if (styled.length == input.text.length) styled else input
                        TransformedText(out, safeIdentityOffsetMapping(input.text.length, out.length))
                    }
                }
            }
            BasicTextField(
                value = inlineFieldValue,
                onValueChange = { nextTv ->
                    val intercepted = if (onInterceptSoftChange != null && nextTv.text != inlineFieldValue.text) {
                        onInterceptSoftChange(inlineFieldValue.text, nextTv.text, nextTv.selection.end)
                    } else {
                        nextTv.text to nextTv.selection.end
                    }
                    if (intercepted != null) {
                        val (resolvedText, resolvedCursor) = intercepted
                        val updatedTv = if (resolvedText == nextTv.text && resolvedCursor == nextTv.selection.end) {
                            nextTv
                        } else {
                            TextFieldValue(resolvedText, TextRange(resolvedCursor.coerceIn(0, resolvedText.length)))
                        }
                        val changed = updatedTv.text != liveFormulaText
                        inlineFieldValue = updatedTv
                        onFormulaCursorPosChange?.invoke(updatedTv.selection.end)
                        if (changed) onInlineTextChange(updatedTv.text)
                    }
                },
                singleLine = false,
                maxLines = 1,
                visualTransformation = inlineFormulaTransform,
                textStyle = TextStyle(
                    fontFamily = wsComposeFontFamily(style?.fontFamily ?: "Calibri"),
                    fontSize = ((style?.fontSize ?: 11) * scale * 0.96f).sp,
                    fontWeight = if (style?.bold == true) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (style?.italic == true) FontStyle.Italic else FontStyle.Normal,
                    color = resolvedTextColor
                ),
                cursorBrush = SolidColor(p.themeAccent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                keyboardActions = KeyboardActions.Default,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(inlineFocus)
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown) {
                            when (ev.key) {
                                Key.Escape -> { onEscKey?.invoke(); true }
                                Key.Tab -> { onTabKey?.invoke(); true }
                                Key.Enter, Key.NumPadEnter -> {
                                    if (ev.isAltPressed) {
                                        val curText = inlineFieldValue.text
                                        val pos = inlineFieldValue.selection.end.coerceIn(0, curText.length)
                                        val nextText = curText.substring(0, pos) + "\n" + curText.substring(pos)
                                        inlineFieldValue = TextFieldValue(nextText, TextRange(pos + 1))
                                        onFormulaCursorPosChange?.invoke(pos + 1)
                                        onInlineTextChange(nextText)
                                        true
                                    } else {
                                        onCommitInlineEdit()
                                        true
                                    }
                                }
                                else -> false
                            }
                        } else false
                    }
            )
        }
        display.isNotEmpty() -> {
            val decorations = buildList {
                if (!linkUrl.isNullOrBlank() || style?.underline == true) add(TextDecoration.Underline)
                if (style?.strikethrough == true) add(TextDecoration.LineThrough)
            }
            val rotDeg = style?.textRotationDeg ?: 0f
            val annotatedDisplay = remember(display, isEditingThisCell, resolvedTextColor) {
                if (isEditingThisCell && display.trimStart().startsWith("=")) {
                    val hls = extractFormulaRefHighlights(display)
                    buildColoredFormulaAnnotatedString(display, hls, resolvedTextColor)
                } else {
                    null
                }
            }
            val resolvedColor = when {
                !linkUrl.isNullOrBlank() -> Color(0xFF2563EB)
                !isEditingThisCell && display.startsWith("#") -> Color(0xFFDC2626)
                else -> resolvedTextColor
            }
            val textMod = Modifier
                .then(if (sheet.hasFilter && r == sheet.filterHeaderRow) Modifier.padding(end = 15.dp) else Modifier)
                .then(if (rotDeg != 0f) Modifier.rotate(rotDeg) else Modifier)
            if (annotatedDisplay != null) {
                Text(
                    text = annotatedDisplay,
                    fontFamily = wsComposeFontFamily(style?.fontFamily ?: "Calibri"),
                    fontSize = ((style?.fontSize ?: 11) * scale * 0.96f).sp,
                    fontWeight = if (style?.bold == true) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (style?.italic == true) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
                    color = resolvedColor,
                    textAlign = hAlign,
                    maxLines = if (style?.wrapText == true) 3 else 1,
                    overflow = TextOverflow.Clip,
                    modifier = textMod
                )
            } else {
                Text(
                    text = display,
                    fontFamily = wsComposeFontFamily(style?.fontFamily ?: "Calibri"),
                    fontSize = ((style?.fontSize ?: 11) * scale * 0.96f).sp,
                    fontWeight = if (style?.bold == true) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (style?.italic == true) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
                    color = resolvedColor,
                    textAlign = hAlign,
                    maxLines = if (style?.wrapText == true) 3 else 1,
                    overflow = TextOverflow.Clip,
                    modifier = textMod
                )
            }
        }
    }

    if (hasComment) {
        Canvas(Modifier.align(Alignment.TopEnd).size(7.dp)) {
            val tri = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(tri, Color(0xFFDC2626))
        }
    }

    if (sheet.hasFilter && r == sheet.filterHeaderRow) {
        val isColFiltered = sheet.filterColumn == c && !sheet.filterValue.isNullOrBlank()
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .minimumInteractiveComponentSize()
                .size(18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (isColFiltered) p.themeAccent else p.surfaceBg.copy(alpha = 0.94f))
                .border(0.7.dp, if (isColFiltered) p.themeAccent else p.strongDivider, RoundedCornerShape(4.dp))
                .clickable { onSetOpenFilterCol(c) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isColFiltered) Icons.Outlined.FilterAlt else Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Filter ${wsColLetter(c)}",
                tint = if (isColFiltered) Color.White else p.textPrimary,
                modifier = Modifier.size(12.dp)
            )
        }
    }

    if (isSelected && validation?.type == "LIST") {
        Icon(
            Icons.Outlined.KeyboardArrowDown,
            contentDescription = "Pick value",
            tint = p.themeAccent,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(14.dp)
                .clickable { onSetOpenValidationKey(key) }
        )
    }
}

// Draws one crisp dashed rounded border per referenced range (matching Google Sheets) plus a smooth draggable
// corner handle on the active formula reference so users can expand e.g. F9 -> F9:F15 without closing the keyboard.
@Composable
private fun WsFormulaRefRangeOverlay(
    refs: List<FormulaRefHighlight>,
    formulaText: String,
    formulaCursorPos: Int,
    numCols: Int,
    visibleRows: List<Int>,
    visibleRowIndexMap: Map<Int, Int>,
    colLeftOffsetsDp: FloatArray,
    rowTopOffsetsDp: FloatArray,
    dashedEffect: PathEffect,
    hScroll: ScrollState? = null,
    vScroll: ScrollState? = null,
    viewportWidthDp: Float = 0f,
    viewportHeightDp: Float = 0f,
    canDragRange: Boolean,
    onResizeRange: (WsCellRange) -> Unit
) {
    if (visibleRows.isEmpty() || colLeftOffsetsDp.size < 2 || rowTopOffsetsDp.size < 2) return
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val maxRowIdx = visibleRowIndexMap.size - 1
    val safeCursor = formulaCursorPos.coerceIn(0, formulaText.length)
    val activeRef = remember(refs, safeCursor) {
        refs.firstOrNull { safeCursor in it.textStart..it.textEnd } ?: refs.lastOrNull()
    }

    // Draw one dashed outline per referenced cell/range
    refs.forEach { hl ->
        val nr = hl.range.normalized()
        val visStart = visibleRowIndexMap[nr.startRow]
            ?: visibleRows.indexOfFirst { it >= nr.startRow }.takeIf { it >= 0 }
            ?: return@forEach
        val visEnd = visibleRowIndexMap[nr.endRow]
            ?: visibleRows.indexOfLast { it <= nr.endRow }.takeIf { it >= 0 }
            ?: return@forEach
        if (visStart > visEnd) return@forEach
        val sc = nr.startCol.coerceIn(0, numCols - 1)
        val ec = nr.endCol.coerceIn(sc, numCols - 1)
        val leftDp = colLeftOffsetsDp.getOrElse(sc) { 0f }
        val rightDp = colLeftOffsetsDp.getOrElse((ec + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)) { leftDp }
        val topDp = rowTopOffsetsDp.getOrElse(visStart) { 0f }
        val botDp = rowTopOffsetsDp.getOrElse((visEnd + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)) { topDp }

        WsViewportClippedRectBorder(
            leftDp = leftDp,
            topDp = topDp,
            rightDp = rightDp,
            botDp = botDp,
            borderColor = hl.color,
            strokeWidthDp = 1.4.dp,
            dashedEffect = dashedEffect,
            hScroll = hScroll,
            vScroll = vScroll,
            viewportWidthDp = viewportWidthDp,
            viewportHeightDp = viewportHeightDp,
            zIndex = 6f
        )
    }

    // Smooth draggable corner handle on the active formula reference (expands F9 -> F9:F15 live)
    if (canDragRange && activeRef != null) {
        val nr = activeRef.range.normalized()
        val visEnd = visibleRowIndexMap[nr.endRow]
            ?: visibleRows.indexOfLast { it <= nr.endRow }.takeIf { it >= 0 }
            ?: return
        val ec = nr.endCol.coerceIn(0, numCols - 1)
        val handleXDp = colLeftOffsetsDp.getOrElse((ec + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)) { 0f }
        val handleYDp = rowTopOffsetsDp.getOrElse((visEnd + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)) { 0f }
        val latestOnResize by rememberUpdatedState(onResizeRange)
        val latestAnchorRow by rememberUpdatedState(nr.startRow)
        val latestAnchorCol by rememberUpdatedState(nr.startCol)
        val latestHandleXDp by rememberUpdatedState(handleXDp)
        val latestHandleYDp by rememberUpdatedState(handleYDp)
        var dragXAccumPx by remember { mutableFloatStateOf(0f) }
        var dragYAccumPx by remember { mutableFloatStateOf(0f) }
        var startEndXDp by remember { mutableFloatStateOf(handleXDp) }
        var startEndYDp by remember { mutableFloatStateOf(handleYDp) }
        var lastEmittedRef by remember { mutableStateOf<WsCellRange?>(null) }

        Box(
            modifier = Modifier
                .offset(x = (handleXDp - 18f).coerceAtLeast(0f).dp, y = (handleYDp - 18f).coerceAtLeast(0f).dp)
                .size(36.dp)
                .zIndex(8f)
                .pointerInput(numCols, maxRowIdx, colLeftOffsetsDp, rowTopOffsetsDp) {
                    detectDragGestures(
                        onDragStart = {
                            dragXAccumPx = 0f
                            dragYAccumPx = 0f
                            startEndXDp = latestHandleXDp
                            startEndYDp = latestHandleYDp
                            lastEmittedRef = null
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragXAccumPx += dragAmount.x
                            dragYAccumPx += dragAmount.y
                            val targetXDp = startEndXDp + with(density) { dragXAccumPx.toDp().value }
                            val targetYDp = startEndYDp + with(density) { dragYAccumPx.toDp().value }
                            var bestCol = 0
                            for (cc in 0 until numCols) {
                                val mid = (colLeftOffsetsDp[cc] + colLeftOffsetsDp[cc + 1]) / 2f
                                if (targetXDp >= mid) bestCol = cc
                            }
                            var bestVisIdx = 0
                            for (vi in 0..maxRowIdx.coerceAtLeast(0)) {
                                val top = rowTopOffsetsDp.getOrElse(vi) { 0f }
                                val bot = rowTopOffsetsDp.getOrElse(vi + 1) { top }
                                if (targetYDp >= (top + bot) / 2f) bestVisIdx = vi
                            }
                            // Smooth auto-scroll when drag handle approaches viewport horizontal edges
                            if (hScroll != null) {
                                val curScrollDp = with(density) { hScroll.value.toDp().value }
                                if (targetXDp > curScrollDp + 260f) {
                                    hScroll.dispatchRawDelta(28f)
                                } else if (targetXDp < curScrollDp + 40f && hScroll.value > 0) {
                                    hScroll.dispatchRawDelta(-28f)
                                }
                            }
                            // Smooth auto-scroll when drag handle approaches visible row viewport bounds
                            if (vScroll != null) {
                                if (bestVisIdx >= visibleRows.size - 2) {
                                    vScroll.dispatchRawDelta(32f)
                                } else if (bestVisIdx <= 1 && vScroll.value > 0) {
                                    vScroll.dispatchRawDelta(-32f)
                                }
                            }
                            val bestRow = visibleRows.getOrElse(bestVisIdx) { latestAnchorRow }
                            val nextRange = WsCellRange(latestAnchorRow, latestAnchorCol, bestRow, bestCol).normalized()
                            if (nextRange != lastEmittedRef) {
                                lastEmittedRef = nextRange
                                latestOnResize(nextRange)
                            }
                        },
                        onDragEnd = { lastEmittedRef = null },
                        onDragCancel = { lastEmittedRef = null }
                    )
                }
                .testTag("ws_formula_ref_drag_handle"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(activeRef.color)
                    .border(1.8.dp, Color.White, CircleShape)
            )
        }
    }
}

// Safe Dp->Px conversion guarding non-finite floats and extreme sheet sizes (prevents Int overflow).
internal fun wsSafeDpToPx(dpValue: Float, density: Float): Int {
    if (!dpValue.isFinite() || dpValue <= 0f) return 0
    val safeDensity = if (density.isFinite() && density > 0f) density else 1f
    return (dpValue * safeDensity).coerceIn(0f, 100_000_000f).roundToInt()
}

// O(log N) binary search finding the last visible row whose top offset is <= targetDp.
internal fun wsFindRowIndexAtOffsetDp(
    rowTopOffsetsDp: FloatArray,
    rowCount: Int,
    targetDp: Float
): Int {
    if (rowCount <= 0 || rowTopOffsetsDp.size < 2) return 0
    val maxIdx = (rowCount - 1).coerceAtMost(rowTopOffsetsDp.size - 2)
    if (!targetDp.isFinite() || targetDp <= rowTopOffsetsDp[0]) return 0
    var lo = 0
    var hi = maxIdx
    while (lo < hi) {
        val mid = (lo + hi + 1) ushr 1
        if (rowTopOffsetsDp[mid] <= targetDp) {
            lo = mid
        } else {
            hi = mid - 1
        }
    }
    return lo
}

// Pure geometry result for clipping arbitrarily large sheet rectangles to a safe viewport window.
internal data class WsClippedViewportRect(
    val leftDp: Float,
    val topDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val drawLeft: Boolean,
    val drawRight: Boolean,
    val drawTop: Boolean,
    val drawBottom: Boolean
)

internal fun wsComputeClippedViewportRect(
    docLeftDp: Float,
    docTopDp: Float,
    docRightDp: Float,
    docBotDp: Float,
    scrollLeftDp: Float,
    scrollTopDp: Float,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    maxSafeDp: Float,
    overscanDp: Float = 160f,
    minWidthDp: Float = 1f,
    minHeightDp: Float = 1f
): WsClippedViewportRect? {
    if (!docLeftDp.isFinite() || !docTopDp.isFinite() || !docRightDp.isFinite() || !docBotDp.isFinite()) return null
    val safeMax = maxSafeDp.coerceAtLeast(64f)
    val dLeft = minOf(docLeftDp, docRightDp)
    val dRight = maxOf(docLeftDp, docRightDp).coerceAtLeast(dLeft + minWidthDp)
    val dTop = minOf(docTopDp, docBotDp)
    val dBot = maxOf(docTopDp, docBotDp).coerceAtLeast(dTop + minHeightDp)

    val clipLeft = if (viewportWidthDp > 0f) maxOf(dLeft, scrollLeftDp - overscanDp) else dLeft
    val clipRight = if (viewportWidthDp > 0f) {
        minOf(dRight, scrollLeftDp + viewportWidthDp + overscanDp)
    } else {
        minOf(dRight, dLeft + safeMax)
    }
    val clipTop = if (viewportHeightDp > 0f) maxOf(dTop, scrollTopDp - overscanDp) else dTop
    val clipBot = if (viewportHeightDp > 0f) {
        minOf(dBot, scrollTopDp + viewportHeightDp + overscanDp)
    } else {
        minOf(dBot, dTop + safeMax)
    }
    if (clipRight <= clipLeft || clipBot <= clipTop) return null

    val clampedW = (clipRight - clipLeft).coerceIn(minOf(minWidthDp, safeMax), safeMax)
    val clampedH = (clipBot - clipTop).coerceIn(minOf(minHeightDp, safeMax), safeMax)
    return WsClippedViewportRect(
        leftDp = clipLeft,
        topDp = clipTop,
        widthDp = clampedW,
        heightDp = clampedH,
        drawLeft = clipLeft <= dLeft + 0.5f,
        drawRight = clipLeft + clampedW >= dRight - 0.5f,
        drawTop = clipTop <= dTop + 0.5f,
        drawBottom = clipTop + clampedH >= dBot - 0.5f
    )
}

// Reserves arbitrarily large vertical or horizontal scroll extent without constructing Compose
// Constraints (which overflow and throw IllegalArgumentException past 65,535–262,143 px).
@Composable
internal fun WsVirtualSpacer(
    widthDp: Dp = 0.dp,
    heightDp: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val wPx = wsSafeDpToPx(widthDp.value, density)
    val hPx = wsSafeDpToPx(heightDp.value, density)
    if (wPx == 0 && hPx == 0) return
    Layout(content = {}, modifier = modifier) { _, _ ->
        layout(width = wPx, height = hPx) {}
    }
}

// Draws a solid or dashed rectangle border clipped to the active viewport so Compose Constraints
// never overflow even on 50,000+ row Excel sheets, omitting borders along clipped edges.
@Composable
internal fun WsViewportClippedRectBorder(
    leftDp: Float,
    topDp: Float,
    rightDp: Float,
    botDp: Float,
    borderColor: Color,
    strokeWidthDp: Dp = 2.2.dp,
    dashedEffect: PathEffect? = null,
    hScroll: ScrollState? = null,
    vScroll: ScrollState? = null,
    viewportWidthDp: Float = 0f,
    viewportHeightDp: Float = 0f,
    zIndex: Float = 0f
) {
    val density = LocalDensity.current
    val maxSafeDp = (8192f / density.density.coerceAtLeast(1f)).coerceAtLeast(1024f)
    val scrollLeftDp = if (hScroll != null) with(density) { hScroll.value.toDp().value } else 0f
    val scrollTopDp = if (vScroll != null) with(density) { vScroll.value.toDp().value } else 0f
    val rect = wsComputeClippedViewportRect(
        docLeftDp = leftDp,
        docTopDp = topDp,
        docRightDp = rightDp,
        docBotDp = botDp,
        scrollLeftDp = scrollLeftDp,
        scrollTopDp = scrollTopDp,
        viewportWidthDp = if (hScroll != null) viewportWidthDp else 0f,
        viewportHeightDp = if (vScroll != null) viewportHeightDp else 0f,
        maxSafeDp = maxSafeDp,
        minWidthDp = 16f,
        minHeightDp = 12f
    ) ?: return

    Canvas(
        modifier = Modifier
            .offset(x = rect.leftDp.dp, y = rect.topDp.dp)
            .width(rect.widthDp.dp)
            .height(rect.heightDp.dp)
            .zIndex(zIndex)
    ) {
        val strokePx = strokeWidthDp.toPx()
        val half = strokePx / 2f
        if (rect.drawTop) drawLine(borderColor, Offset(0f, half), Offset(size.width, half), strokePx, pathEffect = dashedEffect)
        if (rect.drawBottom) drawLine(borderColor, Offset(0f, size.height - half), Offset(size.width, size.height - half), strokePx, pathEffect = dashedEffect)
        if (rect.drawLeft) drawLine(borderColor, Offset(half, 0f), Offset(half, size.height), strokePx, pathEffect = dashedEffect)
        if (rect.drawRight) drawLine(borderColor, Offset(size.width - half, 0f), Offset(size.width - half, size.height), strokePx, pathEffect = dashedEffect)
    }
}


