package shree.office.officesuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import shree.office.ui.theme.LocalCrystalTheme
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

private enum class WsFixedDragMode { NONE, RANGE, AUTOFILL }

// English: Binary-search column index whose cell bounds contain or are closest to docXDp.
private fun wsFindColAtDocX(docXDp: Float, colLeftOffsetsDp: FloatArray, numCols: Int): Int {
    if (numCols <= 0 || colLeftOffsetsDp.size <= 1) return 0
    val clamped = docXDp.coerceIn(colLeftOffsetsDp.first(), colLeftOffsetsDp.last())
    var lo = 0
    var hi = (numCols - 1).coerceAtMost(colLeftOffsetsDp.size - 2)
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (clamped >= colLeftOffsetsDp[mid + 1]) {
            lo = mid + 1
        } else {
            hi = mid
        }
    }
    return lo.coerceIn(0, (numCols - 1).coerceAtLeast(0))
}

// English: Binary-search visible row index whose cell bounds contain or are closest to docYDp.
private fun wsFindVisRowAtDocY(docYDp: Float, rowTopOffsetsDp: FloatArray, visCount: Int): Int {
    if (visCount <= 0 || rowTopOffsetsDp.size <= 1) return 0
    val clamped = docYDp.coerceIn(rowTopOffsetsDp.first(), rowTopOffsetsDp.last())
    var lo = 0
    var hi = (visCount - 1).coerceAtMost(rowTopOffsetsDp.size - 2)
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (clamped >= rowTopOffsetsDp[mid + 1]) {
            lo = mid + 1
        } else {
            hi = mid
        }
    }
    return lo.coerceIn(0, (visCount - 1).coerceAtLeast(0))
}

/**
 * English: Stationary viewport-anchored overlay for Excel cell range selection & smart auto-fill.
 * The full-viewport Box carries NO pointerInput so 100% of cell taps, inline editing, context menus,
 * and 2D pan gestures pass through natively. Only the two small handle hit-targets listen for drag,
 * and each handle freezes its own layout offset while dragging (mapping local -> viewport coords via
 * localPositionOf) so drag never oscillates, detaches, or cancels during auto-scroll.
 */
@Composable
internal fun WsFixedViewportRangeDragOverlay(
    normCellRange: WsCellRange?,
    selectedRow: Int,
    selectedCol: Int,
    numCols: Int,
    visibleRows: List<Int>,
    visibleRowIndexMap: Map<Int, Int>,
    colLeftOffsetsDp: FloatArray,
    rowTopOffsetsDp: FloatArray,
    rowHeaderWidthDp: Dp,
    hScroll: ScrollState,
    vScroll: ScrollState,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    isInlineEditing: Boolean,
    hasHeaderRangeSelection: Boolean,
    isContextMenuOpen: Boolean,
    onSelectCellRange: ((WsCellRange?) -> Unit)?,
    onAutoFillRange: ((srcRange: WsCellRange, targetRange: WsCellRange) -> Unit)?,
    onDragActiveChange: ((Boolean) -> Unit)?,
    onTapCell: ((row: Int, col: Int) -> Unit)? = null
) {
    if (isInlineEditing || hasHeaderRangeSelection || isContextMenuOpen ||
        colLeftOffsetsDp.size <= 1 || rowTopOffsetsDp.size <= 1 ||
        visibleRows.isEmpty() || selectedCol !in 0 until numCols
    ) {
        return
    }
    val selVisIdx = visibleRowIndexMap[selectedRow] ?: return

    val p = LocalWsPalette.current
    val crystal = LocalCrystalTheme.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val rowHdrDp = rowHeaderWidthDp.value
    val brightRangeColor = lerp(p.sheetsGreen, Color.White, if (p.isDark) 0.24f else 0.16f)
    val fillBlue = Color(0xFF2563EB)

    val rMin = normCellRange?.startRow ?: selectedRow
    val rMax = normCellRange?.endRow ?: selectedRow
    val cMin = (normCellRange?.startCol ?: selectedCol).coerceIn(0, numCols - 1)
    val cMax = (normCellRange?.endCol ?: selectedCol).coerceIn(cMin, numCols - 1)
    val visMinR = (visibleRowIndexMap[rMin] ?: selVisIdx).coerceIn(0, visibleRows.lastIndex)
    val visMaxR = (visibleRowIndexMap[rMax] ?: selVisIdx).coerceIn(visMinR, visibleRows.lastIndex)

    val curScrollLeftDp = with(density) { hScroll.value.toDp().value }
    val curScrollTopDp = with(density) { vScroll.value.toDp().value }

    val selLeftDocDp = colLeftOffsetsDp[cMin]
    val selRightDocDp = colLeftOffsetsDp[(cMax + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)]
    val selTopDocDp = rowTopOffsetsDp[visMinR]
    val selBotDocDp = rowTopOffsetsDp[(visMaxR + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)]

    val rangeHandleViewX = rowHdrDp + (selRightDocDp - curScrollLeftDp)
    val rangeHandleViewY = selBotDocDp - curScrollTopDp
    val selWidthDp = selRightDocDp - selLeftDocDp
    val fillHandleViewX = if (selWidthDp < 92f) {
        (rowHdrDp + (selLeftDocDp + selRightDocDp) / 2f - curScrollLeftDp).coerceAtMost(rangeHandleViewX - 36f)
    } else {
        rowHdrDp + (selLeftDocDp + selRightDocDp) / 2f - curScrollLeftDp
    }
    val fillHandleViewY = rangeHandleViewY

    val rangeHitSizeDp = 36f
    val fillHitSizeDp = 32f
    val rangeBoxOffsetX = rangeHandleViewX - rangeHitSizeDp / 2f
    val rangeBoxOffsetY = rangeHandleViewY - rangeHitSizeDp / 2f
    val fillBoxOffsetX = fillHandleViewX - fillHitSizeDp / 2f
    val fillBoxOffsetY = fillHandleViewY - fillHitSizeDp / 2f

    var dragMode by remember { mutableStateOf(WsFixedDragMode.NONE) }
    var fingerPosPx by remember { mutableStateOf(Offset.Zero) }
    var startFingerPosPx by remember { mutableStateOf(Offset.Zero) }
    var dragAnchorR by remember { mutableStateOf(rMin) }
    var dragAnchorC by remember { mutableStateOf(cMin) }
    var fillSrcRange by remember { mutableStateOf(WsCellRange(rMin, cMin, rMax, cMax).normalized()) }
    var livePreviewRange by remember { mutableStateOf<WsCellRange?>(null) }

    // English: Freeze each handle's Box coordinates during active drag so layout never shifts underneath the pointer.
    var frozenRangeBoxOffsetDp by remember { mutableStateOf(Offset.Zero) }
    var frozenFillBoxOffsetDp by remember { mutableStateOf(Offset.Zero) }
    var viewportCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var rangeHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var fillHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val latestRangeBoxOffsetDp by rememberUpdatedState(Offset(rangeBoxOffsetX, rangeBoxOffsetY))
    val latestFillBoxOffsetDp by rememberUpdatedState(Offset(fillBoxOffsetX, fillBoxOffsetY))
    val latestRMin by rememberUpdatedState(rMin)
    val latestCMin by rememberUpdatedState(cMin)
    val latestRMax by rememberUpdatedState(rMax)
    val latestCMax by rememberUpdatedState(cMax)
    val latestVisMaxR by rememberUpdatedState(visMaxR)
    val latestColOffs by rememberUpdatedState(colLeftOffsetsDp)
    val latestRowOffs by rememberUpdatedState(rowTopOffsetsDp)
    val latestVisRows by rememberUpdatedState(visibleRows)
    val latestOnSelectRange by rememberUpdatedState(onSelectCellRange)
    val latestOnAutoFill by rememberUpdatedState(onAutoFillRange)
    val latestOnDragActive by rememberUpdatedState(onDragActiveChange)
    val latestOnTapCell by rememberUpdatedState(onTapCell)
    val latestViewportW by rememberUpdatedState(viewportWidthDp)
    val latestViewportH by rememberUpdatedState(viewportHeightDp)
    val latestRowHdrDp by rememberUpdatedState(rowHdrDp)

    // English: Map immobile viewport-space pixels + live scroll offsets to the cell under the finger.
    fun computeCellAtViewportPx(posPx: Offset): Pair<Int, Int>? {
        val cOffs = latestColOffs
        val rOffs = latestRowOffs
        val vRows = latestVisRows
        if (cOffs.size <= 1 || rOffs.size <= 1 || vRows.isEmpty()) return null
        val viewW = latestViewportW.coerceAtLeast(100f)
        val viewH = latestViewportH.coerceAtLeast(100f)
        val hdrDp = latestRowHdrDp
        val sxDp = hScroll.value / density.density
        val syDp = vScroll.value / density.density
        val fingerXDp = (posPx.x / density.density - hdrDp).coerceIn(0f, viewW)
        val fingerYDp = (posPx.y / density.density).coerceIn(0f, viewH)
        val docXDp = sxDp + fingerXDp
        val docYDp = syDp + fingerYDp
        val targetCol = wsFindColAtDocX(docXDp, cOffs, numCols)
        val targetVisR = wsFindVisRowAtDocY(docYDp, rOffs, vRows.size)
        return vRows[targetVisR] to targetCol
    }

    // English: Pure function mapping fixed viewport finger coordinates + current scroll offsets into target cell range.
    fun computeRangeFromFinger(fingerPx: Offset, mode: WsFixedDragMode): WsCellRange? {
        val cell = computeCellAtViewportPx(fingerPx) ?: return null
        val (targetRow, targetCol) = cell
        val cOffs = latestColOffs
        val rOffs = latestRowOffs
        if (cOffs.size < 2 || rOffs.size < 2) return null
        val hdrDp = latestRowHdrDp
        val sxDp = hScroll.value / density.density
        val syDp = vScroll.value / density.density
        val docXDp = sxDp + (fingerPx.x / density.density - hdrDp).coerceIn(0f, latestViewportW.coerceAtLeast(100f))
        val docYDp = syDp + (fingerPx.y / density.density).coerceIn(0f, latestViewportH.coerceAtLeast(100f))

        return if (mode == WsFixedDragMode.RANGE) {
            WsCellRange(dragAnchorR, dragAnchorC, targetRow, targetCol).normalized()
        } else {
            val base = fillSrcRange
            val startCenterX = (cOffs[base.startCol.coerceIn(0, cOffs.lastIndex)] +
                cOffs[(base.endCol + 1).coerceAtMost(cOffs.lastIndex)]) / 2f
            val baseBotY = rOffs[(visibleRowIndexMap[base.endRow] ?: latestVisMaxR).coerceIn(0, rOffs.lastIndex - 1) + 1]
            val dx = docXDp - startCenterX
            val dy = docYDp - baseBotY
            if (abs(dy) >= abs(dx) && targetRow > base.endRow) {
                WsCellRange(base.startRow, base.startCol, targetRow, base.endCol)
            } else if (abs(dx) > abs(dy) && targetCol > base.endCol) {
                WsCellRange(base.startRow, base.startCol, base.endRow, targetCol)
            } else {
                base
            }
        }
    }

    // English: Convert pointer position inside a handle Box into immobile viewport-space coordinates.
    fun toViewportPx(handlePos: Offset, handleCoords: LayoutCoordinates?, fallbackBoxOffsetDp: Offset): Offset {
        val vp = viewportCoords
        return if (vp != null && handleCoords != null && vp.isAttached && handleCoords.isAttached) {
            vp.localPositionOf(handleCoords, handlePos)
        } else {
            Offset(
                fallbackBoxOffsetDp.x * density.density + handlePos.x,
                fallbackBoxOffsetDp.y * density.density + handlePos.y
            )
        }
    }

    // English: Frame-synced edge auto-scroll & 120fps preview update driven solely from the stationary finger position.
    LaunchedEffect(dragMode) {
        if (dragMode == WsFixedDragMode.NONE) return@LaunchedEffect
        var lastFrameNanos = 0L
        var lastCommittedRef = ""
        var lastHapticRef = ""
        var lastLiveCommitNanos = 0L

        while (true) {
            val frameNanos = withFrameNanos { it }
            val dtFactor = if (lastFrameNanos == 0L) 1f
            else ((frameNanos - lastFrameNanos) / 16_666_667f).coerceIn(0.4f, 1.8f)
            lastFrameNanos = frameNanos

            val viewW = latestViewportW.coerceAtLeast(100f)
            val viewH = latestViewportH.coerceAtLeast(100f)
            val hdrDp = latestRowHdrDp
            val fingerXDp = fingerPosPx.x / density.density - hdrDp
            val fingerYDp = fingerPosPx.y / density.density
            val totalHorizMoveDp = abs(fingerPosPx.x - startFingerPosPx.x) / density.density

            // Deliberate edge zones:
            // - Bottom 24% starts gentle auto-scroll early so upcoming rows remain visible above the hand
            // - Top 14% scrolls up smoothly
            // - Left/Right 10% ONLY scroll horizontally after deliberate horizontal movement (>= 24dp)
            //   so straight vertical drags in columns like J/K never shoot sideways!
            val edgeBottomDp = (viewH * 0.24f).coerceIn(64f, 150f)
            val edgeTopDp = (viewH * 0.14f).coerceIn(44f, 92f)
            val edgeXDp = (viewW * 0.10f).coerceIn(26f, 48f)

            val minStepPx = with(density) { 1.8.dp.toPx() }
            val maxStepPx = with(density) { 24.dp.toPx() }

            var dyPx = 0f
            val distFromBottom = viewH - fingerYDp
            if (distFromBottom < edgeBottomDp) {
                val ratio = ((edgeBottomDp - distFromBottom) / edgeBottomDp).coerceIn(0f, 1.35f)
                dyPx = (minStepPx + (maxStepPx - minStepPx) * ratio.pow(1.65f)) * dtFactor
            } else if (fingerYDp < edgeTopDp) {
                val ratio = ((edgeTopDp - fingerYDp) / edgeTopDp).coerceIn(0f, 1.35f)
                dyPx = -(minStepPx + (maxStepPx - minStepPx) * ratio.pow(1.65f)) * dtFactor
            }

            var dxPx = 0f
            if (totalHorizMoveDp >= 24f) {
                val distFromRight = viewW - fingerXDp
                if (distFromRight < edgeXDp) {
                    val ratio = ((edgeXDp - distFromRight) / edgeXDp).coerceIn(0f, 1.25f)
                    dxPx = (minStepPx + (maxStepPx - minStepPx) * ratio.pow(1.6f)) * dtFactor
                } else if (fingerXDp < edgeXDp) {
                    val ratio = ((edgeXDp - fingerXDp) / edgeXDp).coerceIn(0f, 1.25f)
                    dxPx = -(minStepPx + (maxStepPx - minStepPx) * ratio.pow(1.6f)) * dtFactor
                }
            }

            if (abs(dyPx) > 0.25f) vScroll.scrollBy(dyPx)
            if (abs(dxPx) > 0.25f) hScroll.scrollBy(dxPx)

            val nextRange = computeRangeFromFinger(fingerPosPx, dragMode)
            if (nextRange != null) {
                val refKey = nextRange.formatRef()
                livePreviewRange = nextRange
                if (refKey != lastHapticRef) {
                    lastHapticRef = refKey
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                // English: Throttle parent range state commits (~110ms) to keep live status bar (SUM/AVG) updated without grid stutter.
                if (dragMode == WsFixedDragMode.RANGE &&
                    refKey != lastCommittedRef &&
                    (frameNanos - lastLiveCommitNanos) >= 110_000_000L
                ) {
                    lastCommittedRef = refKey
                    lastLiveCommitNanos = frameNanos
                    val committed = if (nextRange.isSingleCell) null else nextRange
                    latestOnSelectRange?.invoke(committed)
                }
            }
        }
    }

    // English: Full-viewport Box has NO pointerInput so touches pass 100% natively to cells, editing, menus, and 2D pan.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(8f)
            .onGloballyPositioned { viewportCoords = it }
    ) {
        val activeRange = livePreviewRange
        if (dragMode != WsFixedDragMode.NONE && activeRange != null) {
            val isFill = dragMode == WsFixedDragMode.AUTOFILL
            val accent = if (isFill) fillBlue else brightRangeColor
            val pVisMin = (visibleRowIndexMap[activeRange.startRow] ?: 0).coerceIn(0, visibleRows.lastIndex)
            val pVisMax = (visibleRowIndexMap[activeRange.endRow] ?: pVisMin).coerceIn(pVisMin, visibleRows.lastIndex)
            val rectLeftDp = rowHdrDp + (colLeftOffsetsDp[activeRange.startCol.coerceIn(0, colLeftOffsetsDp.lastIndex)] - curScrollLeftDp)
            val rectRightDp = rowHdrDp + (colLeftOffsetsDp[(activeRange.endCol + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)] - curScrollLeftDp)
            val rectTopDp = rowTopOffsetsDp[pVisMin] - curScrollTopDp
            val rectBotDp = rowTopOffsetsDp[(pVisMax + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)] - curScrollTopDp

            // English: Pure GPU Canvas draws the live 120fps selection/autofill frame directly in fixed viewport coordinates.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minX = rowHdrDp * density.density
                val l = (rectLeftDp * density.density).coerceAtLeast(minX)
                val r = (rectRightDp * density.density).coerceAtLeast(l + 2f)
                val t = (rectTopDp * density.density).coerceAtLeast(0f)
                val b = (rectBotDp * density.density).coerceAtLeast(t + 2f)
                drawRect(
                    color = accent.copy(alpha = if (isFill) 0.14f else 0.11f),
                    topLeft = Offset(l, t),
                    size = Size(r - l, b - t)
                )
                drawRect(
                    color = accent,
                    topLeft = Offset(l, t),
                    size = Size(r - l, b - t),
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }

            // Detached glowing handle circle locked 1:1 right under the user's finger (clamped inside viewport)
            val minDotX = rowHdrDp + 10f
            val maxDotX = (rowHdrDp + viewportWidthDp - 10f).coerceAtLeast(minDotX)
            val maxDotY = (viewportHeightDp - 10f).coerceAtLeast(10f)
            val dotXDp = (fingerPosPx.x / density.density).coerceIn(minDotX, maxDotX)
            val dotYDp = (fingerPosPx.y / density.density).coerceIn(10f, maxDotY)
            Box(
                modifier = Modifier
                    .offset(x = (dotXDp - 12f).dp, y = (dotYDp - 12f).dp)
                    .size(24.dp)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(accent)
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (!isFill) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "Active range drag handle",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Clamped dimension / target pill floating safely above the finger
            val badgeText = if (isFill) {
                "Fill → ${activeRange.formatRef()}"
            } else {
                "${activeRange.formatRef()} • ${activeRange.rowCount}R×${activeRange.colCount}C"
            }
            val tipXDp = (dotXDp - 68f).coerceIn(rowHdrDp + 6f, (rowHdrDp + viewportWidthDp - 138f).coerceAtLeast(rowHdrDp + 6f))
            val tipYDp = (dotYDp - 48f).coerceIn(8f, (viewportHeightDp - 38f).coerceAtLeast(8f))
            Text(
                text = badgeText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier
                    .offset(x = tipXDp.dp, y = tipYDp.dp)
                    .shadow(3.dp, RoundedCornerShape(7.dp))
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isFill) fillBlue else p.sheetsGreen)
                    .padding(horizontal = 8.dp, vertical = 3.5.dp)
            )
        }

        // English: Independent Green (+) Range Corner Handle — stays mounted & freezes layout while dragging.
        val isRangeDragging = dragMode == WsFixedDragMode.RANGE
        val showRange = onSelectCellRange != null && (isRangeDragging || (
            rangeHandleViewX >= rowHdrDp - 12f && rangeHandleViewX <= rowHdrDp + viewportWidthDp + 16f &&
                rangeHandleViewY >= -12f && rangeHandleViewY <= viewportHeightDp + 16f
            ))
        if (showRange) {
            val activeRangeOff = if (isRangeDragging) frozenRangeBoxOffsetDp else Offset(rangeBoxOffsetX, rangeBoxOffsetY)
            Box(
                modifier = Modifier
                    .offset(x = activeRangeOff.x.dp, y = activeRangeOff.y.dp)
                    .size(rangeHitSizeDp.dp)
                    .onGloballyPositioned { rangeHandleCoords = it }
                    .testTag("ws_cell_range_drag_handle")
                    .pointerInput(numCols) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val startBoxOff = latestRangeBoxOffsetDp
                            val startVpPx = toViewportPx(down.position, rangeHandleCoords, startBoxOff)
                            frozenRangeBoxOffsetDp = startBoxOff
                            startFingerPosPx = startVpPx
                            fingerPosPx = startVpPx
                            dragAnchorR = latestRMin
                            dragAnchorC = latestCMin
                            fillSrcRange = WsCellRange(latestRMin, latestCMin, latestRMax, latestCMax).normalized()
                            livePreviewRange = fillSrcRange
                            var movedPastSlop = false
                            var startedDrag = false

                            try {
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val ptr = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                    if (ptr != null && ptr.pressed) {
                                        val curVpPx = toViewportPx(ptr.position, rangeHandleCoords, frozenRangeBoxOffsetDp)
                                        if (!movedPastSlop && hypot(curVpPx.x - startVpPx.x, curVpPx.y - startVpPx.y) > touchSlop * 0.6f) {
                                            movedPastSlop = true
                                            startedDrag = true
                                            dragMode = WsFixedDragMode.RANGE
                                            latestOnDragActive?.invoke(true)
                                        }
                                        fingerPosPx = curVpPx
                                        ptr.consume()
                                    } else {
                                        break
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                if (startedDrag) {
                                    val finalRange = computeRangeFromFinger(fingerPosPx, WsFixedDragMode.RANGE) ?: livePreviewRange
                                    if (finalRange != null) {
                                        latestOnSelectRange?.invoke(if (finalRange.isSingleCell) null else finalRange)
                                    }
                                    dragMode = WsFixedDragMode.NONE
                                    livePreviewRange = null
                                    latestOnDragActive?.invoke(false)
                                } else {
                                    livePreviewRange = null
                                    // English: Forward quick taps inside the corner hit-target to the cell underneath so no dead zone exists.
                                    computeCellAtViewportPx(startVpPx)?.let { (r, c) ->
                                        latestOnTapCell?.invoke(r, c)
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (dragMode == WsFixedDragMode.NONE) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .shadow(2.5.dp, CircleShape)
                            .clip(CircleShape)
                            .background(crystal.dockBg)
                            .border(1.5.dp, p.sheetsGreen, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = "Drag to select cell range",
                            tint = p.sheetsGreen,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }

        // English: Independent Blue (•) Auto-Fill Handle — stays mounted & freezes layout while dragging.
        val isFillDragging = dragMode == WsFixedDragMode.AUTOFILL
        val showFill = onAutoFillRange != null && (isFillDragging || (
            fillHandleViewX >= rowHdrDp - 12f && fillHandleViewX <= rowHdrDp + viewportWidthDp + 16f &&
                fillHandleViewY >= -12f && fillHandleViewY <= viewportHeightDp + 16f
            ))
        if (showFill) {
            val activeFillOff = if (isFillDragging) frozenFillBoxOffsetDp else Offset(fillBoxOffsetX, fillBoxOffsetY)
            Box(
                modifier = Modifier
                    .offset(x = activeFillOff.x.dp, y = activeFillOff.y.dp)
                    .size(fillHitSizeDp.dp)
                    .onGloballyPositioned { fillHandleCoords = it }
                    .testTag("ws_cell_autofill_handle")
                    .pointerInput(numCols) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val startBoxOff = latestFillBoxOffsetDp
                            val startVpPx = toViewportPx(down.position, fillHandleCoords, startBoxOff)
                            frozenFillBoxOffsetDp = startBoxOff
                            startFingerPosPx = startVpPx
                            fingerPosPx = startVpPx
                            dragAnchorR = latestRMin
                            dragAnchorC = latestCMin
                            fillSrcRange = WsCellRange(latestRMin, latestCMin, latestRMax, latestCMax).normalized()
                            livePreviewRange = fillSrcRange
                            var movedPastSlop = false
                            var startedDrag = false

                            try {
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val ptr = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                    if (ptr != null && ptr.pressed) {
                                        val curVpPx = toViewportPx(ptr.position, fillHandleCoords, frozenFillBoxOffsetDp)
                                        if (!movedPastSlop && hypot(curVpPx.x - startVpPx.x, curVpPx.y - startVpPx.y) > touchSlop * 0.6f) {
                                            movedPastSlop = true
                                            startedDrag = true
                                            dragMode = WsFixedDragMode.AUTOFILL
                                            latestOnDragActive?.invoke(true)
                                        }
                                        fingerPosPx = curVpPx
                                        ptr.consume()
                                    } else {
                                        break
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                if (startedDrag) {
                                    val finalRange = computeRangeFromFinger(fingerPosPx, WsFixedDragMode.AUTOFILL) ?: livePreviewRange
                                    if (finalRange != null && finalRange != fillSrcRange) {
                                        latestOnAutoFill?.invoke(fillSrcRange, finalRange)
                                    }
                                    dragMode = WsFixedDragMode.NONE
                                    livePreviewRange = null
                                    latestOnDragActive?.invoke(false)
                                } else {
                                    livePreviewRange = null
                                    // English: Forward quick taps inside the autofill hit-target to the cell underneath.
                                    computeCellAtViewportPx(startVpPx)?.let { (r, c) ->
                                        latestOnTapCell?.invoke(r, c)
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (dragMode == WsFixedDragMode.NONE) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .shadow(2.dp, CircleShape)
                            .clip(CircleShape)
                            .background(fillBlue)
                            .border(1.4.dp, Color.White, CircleShape)
                    )
                }
            }
        }
    }
}
