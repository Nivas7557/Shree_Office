package shree.office.officesuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

// Pure JVM-testable math helpers for floating vertical & horizontal fast-scroll slider thumbs
internal object WsFastScrollMath {
    const val DEFAULT_TIMEOUT_MS = 5000
    const val MIN_TIMEOUT_MS = 1000
    const val MAX_TIMEOUT_MS = 10_000

    fun clampSliderTimeoutMs(ms: Int): Int =
        if (ms <= 0) 0 else ms.coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS)

    fun computeThumbFraction(scrollValue: Int, maxValue: Int): Float =
        if (maxValue <= 0) 0f else (scrollValue.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)

    fun computeTargetScrollPx(fraction: Float, maxValue: Int): Int {
        val safeMax = maxValue.coerceAtLeast(0)
        return (fraction.coerceIn(0f, 1f) * safeMax).roundToInt().coerceIn(0, safeMax)
    }

    fun computeThumbLengthPx(
        trackLengthPx: Float,
        viewportPx: Float,
        maxScrollPx: Int,
        minThumbPx: Float
    ): Float {
        if (trackLengthPx <= 0f || maxScrollPx <= 0) return minThumbPx.coerceAtMost(trackLengthPx.coerceAtLeast(0f))
        val contentPx = viewportPx.coerceAtLeast(1f) + maxScrollPx.toFloat()
        val ratio = (viewportPx.coerceAtLeast(1f) / contentPx).coerceIn(0.05f, 0.65f)
        val maxAllowed = (trackLengthPx * 0.65f).coerceAtLeast(minThumbPx.coerceAtMost(trackLengthPx))
        return (trackLengthPx * ratio).coerceIn(minThumbPx.coerceAtMost(trackLengthPx), maxAllowed)
    }

    fun shouldShowVerticalSlider(maxScrollPx: Int, viewportHeightPx: Float): Boolean =
        maxScrollPx > (viewportHeightPx * 0.35f).coerceAtLeast(120f)

    fun shouldShowHorizontalSlider(maxScrollPx: Int, viewportWidthPx: Float): Boolean =
        maxScrollPx > (viewportWidthPx * 0.25f).coerceAtLeast(100f)

    fun computeColIndexAtOffsetDp(colLeftOffsetsDp: FloatArray, numCols: Int, offsetDp: Float): Int {
        if (numCols <= 0 || colLeftOffsetsDp.isEmpty()) return 0
        var lo = 0
        var hi = (numCols - 1).coerceAtMost((colLeftOffsetsDp.size - 2).coerceAtLeast(0))
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (colLeftOffsetsDp[mid] <= offsetDp) lo = mid else hi = mid - 1
        }
        return lo.coerceIn(0, numCols - 1)
    }
}

// Floating edge fast-scroll sliders (right vertical + bottom horizontal) for large spreadsheets.
// Auto-show on scroll, stay pinned while dragging, display live Row/Col pills, and auto-hide after timeoutMs.
@Composable
internal fun BoxScope.WsFastScrollSlidersOverlay(
    vScroll: ScrollState,
    hScroll: ScrollState,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    rowHeaderWidthDp: Dp,
    visibleRows: List<Int>,
    rowTopOffsetsDp: FloatArray,
    colLeftOffsetsDp: FloatArray,
    numCols: Int,
    timeoutMs: Int,
    suppressed: Boolean
) {
    val safeTimeoutMs = WsFastScrollMath.clampSliderTimeoutMs(timeoutMs)
    if (safeTimeoutMs <= 0 || suppressed) return

    val p = LocalWsPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val viewportHeightPx = with(density) { viewportHeightDp.dp.toPx() }.coerceAtLeast(1f)
    val viewportWidthPx = with(density) { viewportWidthDp.dp.toPx() }.coerceAtLeast(1f)
    val minThumbPx = with(density) { 42.dp.toPx() }
    val rowHeaderWidthPx = with(density) { rowHeaderWidthDp.toPx() }
    val trackStartPadPx = with(density) { 8.dp.toPx() }
    val endReservePx = with(density) { 48.dp.toPx() } // Keeps vertical & horizontal touch strips disjoint

    var vShow by remember { mutableStateOf(false) }
    var hShow by remember { mutableStateOf(false) }
    var vDragging by remember { mutableStateOf(false) }
    var hDragging by remember { mutableStateOf(false) }
    var vFraction by remember { mutableFloatStateOf(0f) }
    var hFraction by remember { mutableFloatStateOf(0f) }
    var vMaxCache by remember { mutableStateOf(vScroll.maxValue) }
    var hMaxCache by remember { mutableStateOf(hScroll.maxValue) }
    var vValueCache by remember { mutableStateOf(vScroll.value) }
    var hValueCache by remember { mutableStateOf(hScroll.value) }

    val latestVDragging by rememberUpdatedState(vDragging)
    val latestHDragging by rememberUpdatedState(hDragging)
    val latestTimeoutMs by rememberUpdatedState(safeTimeoutMs)
    val latestViewportHPx by rememberUpdatedState(viewportHeightPx)
    val latestViewportWPx by rememberUpdatedState(viewportWidthPx)

    // Observe vertical scroll changes via snapshotFlow (zero parent grid recomposition while scrolling)
    LaunchedEffect(vScroll) {
        var hideJob: Job? = null
        var prevVal = vScroll.value
        snapshotFlow { vScroll.value to vScroll.maxValue }
            .distinctUntilChanged()
            .collect { (curVal, curMax) ->
                vValueCache = curVal
                vMaxCache = curMax
                vFraction = WsFastScrollMath.computeThumbFraction(curVal, curMax)
                val scrollable = WsFastScrollMath.shouldShowVerticalSlider(curMax, latestViewportHPx)
                val moved = curVal != prevVal
                prevVal = curVal
                if (!scrollable) {
                    hideJob?.cancel()
                    vShow = false
                } else if (moved || latestVDragging) {
                    vShow = true
                    hideJob?.cancel()
                    if (!latestVDragging) {
                        val waitMs = latestTimeoutMs.toLong()
                        hideJob = launch {
                            delay(waitMs)
                            if (!latestVDragging) vShow = false
                        }
                    }
                }
            }
    }

    // Re-arm auto-hide timer when user lifts finger off the vertical thumb
    LaunchedEffect(vDragging, safeTimeoutMs) {
        if (!vDragging && vShow) {
            delay(safeTimeoutMs.toLong())
            if (!vDragging) vShow = false
        }
    }

    // Observe horizontal scroll changes via snapshotFlow
    LaunchedEffect(hScroll) {
        var hideJob: Job? = null
        var prevVal = hScroll.value
        snapshotFlow { hScroll.value to hScroll.maxValue }
            .distinctUntilChanged()
            .collect { (curVal, curMax) ->
                hValueCache = curVal
                hMaxCache = curMax
                hFraction = WsFastScrollMath.computeThumbFraction(curVal, curMax)
                val scrollable = WsFastScrollMath.shouldShowHorizontalSlider(curMax, latestViewportWPx)
                val moved = curVal != prevVal
                prevVal = curVal
                if (!scrollable) {
                    hideJob?.cancel()
                    hShow = false
                } else if (moved || latestHDragging) {
                    hShow = true
                    hideJob?.cancel()
                    if (!latestHDragging) {
                        val waitMs = latestTimeoutMs.toLong()
                        hideJob = launch {
                            delay(waitMs)
                            if (!latestHDragging) hShow = false
                        }
                    }
                }
            }
    }

    // Re-arm auto-hide timer when user lifts finger off the horizontal thumb
    LaunchedEffect(hDragging, safeTimeoutMs) {
        if (!hDragging && hShow) {
            delay(safeTimeoutMs.toLong())
            if (!hDragging) hShow = false
        }
    }

    // Vertical Fast-Scroll Slider (right edge, 48.dp touch target)
    val canShowV = vShow && WsFastScrollMath.shouldShowVerticalSlider(vMaxCache, viewportHeightPx)
    AnimatedVisibility(
        visible = canShowV || vDragging,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(260)),
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 8.dp, bottom = 48.dp)
            .fillMaxHeight()
            .zIndex(22f)
    ) {
        val trackHeightPx = (viewportHeightPx - trackStartPadPx - endReservePx).coerceAtLeast(minThumbPx)
        val thumbHeightPx = WsFastScrollMath.computeThumbLengthPx(
            trackLengthPx = trackHeightPx,
            viewportPx = viewportHeightPx,
            maxScrollPx = vMaxCache,
            minThumbPx = minThumbPx
        )
        val maxThumbTravelPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val thumbTopPx = (vFraction * maxThumbTravelPx).roundToInt()

        fun jumpVerticalToPointer(pointerYPx: Float) {
            val frac = ((pointerYPx - thumbHeightPx * 0.5f) / maxThumbTravelPx).coerceIn(0f, 1f)
            vFraction = frac
            val targetPx = WsFastScrollMath.computeTargetScrollPx(frac, vScroll.maxValue)
            scope.launch { vScroll.scrollTo(targetPx) }
        }

        Box(modifier = Modifier.fillMaxHeight()) {
            // 48.dp accessible drag strip on the right edge
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .width(48.dp)
                    .fillMaxHeight()
                    .testTag("ws_fast_vscroll_slider")
                    .semantics { contentDescription = "Vertical fast scroll slider" }
                    .pointerInput(vScroll, maxThumbTravelPx, thumbHeightPx) {
                        detectTapGestures { offset ->
                            vShow = true
                            jumpVerticalToPointer(offset.y)
                        }
                    }
                    .pointerInput(vScroll, maxThumbTravelPx, thumbHeightPx) {
                        detectVerticalDragGestures(
                            onDragStart = { start ->
                                vDragging = true
                                vShow = true
                                jumpVerticalToPointer(start.y)
                            },
                            onDragEnd = { vDragging = false },
                            onDragCancel = { vDragging = false },
                            onVerticalDrag = { change, _ ->
                                change.consume()
                                jumpVerticalToPointer(change.position.y)
                            }
                        )
                    }
            ) {
                // Subtle vertical track rail
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 6.dp)
                        .width(if (vDragging) 8.dp else 4.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(p.gridTextPrimary.copy(alpha = if (vDragging) 0.14f else 0.06f))
                )
                // Sleek draggable pill thumb
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = if (vDragging) 4.dp else 5.dp)
                        .offset { IntOffset(0, thumbTopPx) }
                        .width(if (vDragging) 12.dp else 7.dp)
                        .height(with(density) { thumbHeightPx.toDp() })
                        .clip(CircleShape)
                        .background(p.themeAccent.copy(alpha = if (vDragging) 0.95f else 0.72f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                )
            }

            // Live floating row indicator pill while dragging
            if (vDragging && visibleRows.isNotEmpty()) {
                val curTopDp = with(density) { vValueCache.toDp().value }
                val visIdx = wsFindRowIndexAtOffsetDp(rowTopOffsetsDp, visibleRows.size, curTopDp)
                val activeRowNum = (visibleRows.getOrElse(visIdx) { 0 }) + 1
                val totalRows = (visibleRows.lastOrNull() ?: 0) + 1
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = p.themeAccent.copy(alpha = 0.94f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 52.dp)
                        .offset { IntOffset(0, thumbTopPx.coerceAtLeast(0)) }
                        .testTag("ws_fast_scroll_indicator")
                ) {
                    Text(
                        text = "Row ${numberFmt.format(activeRowNum)} / ${numberFmt.format(totalRows)}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }

    // Horizontal Fast-Scroll Slider (bottom edge, 48.dp touch target)
    val canShowH = hShow && WsFastScrollMath.shouldShowHorizontalSlider(hMaxCache, viewportWidthPx)
    AnimatedVisibility(
        visible = canShowH || hDragging,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(260)),
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = rowHeaderWidthDp + 8.dp, end = 48.dp)
            .fillMaxWidth()
            .zIndex(22f)
    ) {
        val trackWidthPx = (viewportWidthPx - rowHeaderWidthPx - trackStartPadPx - endReservePx).coerceAtLeast(minThumbPx)
        val thumbWidthPx = WsFastScrollMath.computeThumbLengthPx(
            trackLengthPx = trackWidthPx,
            viewportPx = viewportWidthPx,
            maxScrollPx = hMaxCache,
            minThumbPx = minThumbPx
        )
        val maxThumbTravelPx = (trackWidthPx - thumbWidthPx).coerceAtLeast(1f)
        val thumbLeftPx = (hFraction * maxThumbTravelPx).roundToInt()

        fun jumpHorizontalToPointer(pointerXPx: Float) {
            val frac = ((pointerXPx - thumbWidthPx * 0.5f) / maxThumbTravelPx).coerceIn(0f, 1f)
            hFraction = frac
            val targetPx = WsFastScrollMath.computeTargetScrollPx(frac, hScroll.maxValue)
            scope.launch { hScroll.scrollTo(targetPx) }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            // Live floating column indicator pill while dragging
            if (hDragging && numCols > 0) {
                val curLeftDp = with(density) { hValueCache.toDp().value }
                val activeColIdx = WsFastScrollMath.computeColIndexAtOffsetDp(colLeftOffsetsDp, numCols, curLeftDp)
                val activeColLabel = wsColLetter(activeColIdx)
                val lastColLabel = wsColLetter((numCols - 1).coerceAtLeast(0))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = p.themeAccent.copy(alpha = 0.94f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 50.dp)
                        .offset { IntOffset(thumbLeftPx.coerceAtLeast(0), 0) }
                        .testTag("ws_fast_scroll_indicator")
                ) {
                    Text(
                        text = "Col $activeColLabel / $lastColLabel",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 48.dp accessible drag strip on the bottom edge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ws_fast_hscroll_slider")
                    .semantics { contentDescription = "Horizontal fast scroll slider" }
                    .pointerInput(hScroll, maxThumbTravelPx, thumbWidthPx) {
                        detectTapGestures { offset ->
                            hShow = true
                            jumpHorizontalToPointer(offset.x)
                        }
                    }
                    .pointerInput(hScroll, maxThumbTravelPx, thumbWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { start ->
                                hDragging = true
                                hShow = true
                                jumpHorizontalToPointer(start.x)
                            },
                            onDragEnd = { hDragging = false },
                            onDragCancel = { hDragging = false },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                jumpHorizontalToPointer(change.position.x)
                            }
                        )
                    }
            ) {
                // Subtle horizontal track rail
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 6.dp)
                        .fillMaxWidth()
                        .height(if (hDragging) 8.dp else 4.dp)
                        .clip(CircleShape)
                        .background(p.gridTextPrimary.copy(alpha = if (hDragging) 0.14f else 0.06f))
                )
                // Sleek draggable pill thumb
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = if (hDragging) 4.dp else 5.dp)
                        .offset { IntOffset(thumbLeftPx, 0) }
                        .height(if (hDragging) 12.dp else 7.dp)
                        .width(with(density) { thumbWidthPx.toDp() })
                        .clip(CircleShape)
                        .background(p.themeAccent.copy(alpha = if (hDragging) 0.95f else 0.72f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                )
            }
        }
    }
}
