package shree.office.officesuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val RULER_DP_PER_INCH = 72f

private fun formatInchesLabel(name: String, canonicalDp: Float): String {
    val inches = (canonicalDp / RULER_DP_PER_INCH).coerceAtLeast(0f)
    return String.format(Locale.US, "%s: %.2f in", name, inches)
}

@Composable
fun WsHorizontalRuler(
    canonicalPageWidthDp: Float,
    effectiveScale: Float,
    marginLeftDp: Float,
    marginRightDp: Float,
    activeLeftIndentDp: Float,
    activeRightIndentDp: Float,
    activeFirstLineDp: Int,
    tabStopsDp: List<Float>,
    leftSpacerDp: Float,
    hScrollOffset: Int,
    onSetLeftMarginDp: (Float) -> Unit,
    onSetRightMarginDp: (Float) -> Unit,
    onSetIndents: (leftDp: Float, rightDp: Float, firstLineDp: Int) -> Unit,
    onToggleTabStopDp: (Float) -> Unit,
    onGuideChange: (WsRulerGuideState?) -> Unit
) {
    val p = LocalWsPalette.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val bg = if (p.isDark) Color(0xFF1A202C) else Color(0xFFF1F5F9)
    val marginShade = if (p.isDark) Color(0xFF2D394B) else Color(0xFFD7E0EB)
    val tickCol = if (p.isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val numStyle = remember(tickCol) {
        TextStyle(color = tickCol, fontSize = 8.5.sp, fontWeight = FontWeight.Medium)
    }
    val accent = p.writerBlue
    val scaledPageW = (canonicalPageWidthDp * effectiveScale).coerceAtLeast(180f)

    // Latest state refs prevent pointerInput restart mid-drag
    val latestScale by rememberUpdatedState(effectiveScale.coerceAtLeast(0.25f))
    val latestCanonW by rememberUpdatedState(canonicalPageWidthDp.coerceAtLeast(120f))
    val latestMl by rememberUpdatedState(marginLeftDp)
    val latestMr by rememberUpdatedState(marginRightDp)
    val latestLeftInd by rememberUpdatedState(activeLeftIndentDp)
    val latestRightInd by rememberUpdatedState(activeRightIndentDp)
    val latestFirstInd by rememberUpdatedState(activeFirstLineDp)

    var activeHandle by remember { mutableStateOf<WsRulerHandle?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .background(bg)
            .border(0.5.dp, p.divider)
    ) {
        if (leftSpacerDp > 0f) {
            Box(
                modifier = Modifier
                    .width(leftSpacerDp.dp)
                    .fillMaxHeight()
                    .background(bg)
                    .border(0.4.dp, p.divider),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "in",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = tickCol
                )
            }
        }
        // Clip ruler track and align pixel-for-pixel with either centered or horizontally scrolled page
        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxHeight().clipToBounds(),
            contentAlignment = Alignment.CenterStart
        ) {
            val trackW = maxWidth.value
            val pageXOffsetPx = with(density) {
                if (scaledPageW + 20f <= trackW) {
                    ((trackW - scaledPageW) / 2f).dp.toPx()
                } else {
                    10.dp.toPx() - hScrollOffset.toFloat()
                }
            }
            Canvas(
                modifier = Modifier
                    .width(scaledPageW.dp)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = pageXOffsetPx }
                    .pointerInput(Unit) {
                        detectTapGestures { tapOffset ->
                            val scale = latestScale
                            val tapCanonDp = with(density) { tapOffset.x.toDp().value } / scale
                            val maxBody = (latestCanonW - latestMr - 8f).coerceAtLeast(latestMl + 16f)
                            if (tapCanonDp in (latestMl + 6f)..maxBody) {
                                onToggleTabStopDp(tapCanonDp - latestMl)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        var dragging: WsRulerHandle? = null
                        var startMl = 0f
                        var startMr = 0f
                        var startLeftInd = 0f
                        var startRightInd = 0f
                        var startFirstInd = 0
                        var accumCanonDx = 0f

                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                val scale = latestScale
                                val touchDp = with(density) { startOffset.x.toDp().value }
                                val touchYDp = with(density) { startOffset.y.toDp().value }
                                val mlScaled = latestMl * scale
                                val mrEdgeScaled = (latestCanonW - latestMr) * scale
                                val leftBaseScaled = (latestMl + latestLeftInd) * scale
                                val firstLineScaled = (latestMl + latestLeftInd + latestFirstInd.coerceAtLeast(0)) * scale
                                val hangingScaled = (latestMl + latestLeftInd + (-latestFirstInd).coerceAtLeast(0)) * scale
                                val rightIndScaled = (latestCanonW - latestMr - latestRightInd) * scale

                                val candidates = listOf(
                                    WsRulerHandle.FIRST_LINE_INDENT to (abs(touchDp - firstLineScaled) + if (touchYDp < 14f) 0f else 6f),
                                    WsRulerHandle.HANGING_INDENT to (abs(touchDp - hangingScaled) + if (touchYDp in 9f..21f) 0f else 6f),
                                    WsRulerHandle.LEFT_INDENT to (abs(touchDp - leftBaseScaled) + if (touchYDp > 15f) 0f else 6f),
                                    WsRulerHandle.RIGHT_INDENT to abs(touchDp - rightIndScaled),
                                    WsRulerHandle.LEFT_MARGIN to (abs(touchDp - mlScaled) + 3f),
                                    WsRulerHandle.RIGHT_MARGIN to (abs(touchDp - mrEdgeScaled) + 3f)
                                )
                                val best = candidates.minByOrNull { it.second }
                                dragging = if (best != null && best.second <= 36f) best.first else null
                                activeHandle = dragging
                                startMl = latestMl
                                startMr = latestMr
                                startLeftInd = latestLeftInd
                                startRightInd = latestRightInd
                                startFirstInd = latestFirstInd
                                accumCanonDx = 0f

                                dragging?.let { h ->
                                    val axisDp = when (h) {
                                        WsRulerHandle.LEFT_MARGIN -> mlScaled
                                        WsRulerHandle.RIGHT_MARGIN -> mrEdgeScaled
                                        WsRulerHandle.FIRST_LINE_INDENT -> firstLineScaled
                                        WsRulerHandle.HANGING_INDENT -> hangingScaled
                                        WsRulerHandle.LEFT_INDENT -> leftBaseScaled
                                        WsRulerHandle.RIGHT_INDENT -> rightIndScaled
                                        else -> touchDp
                                    }
                                    val valDp = when (h) {
                                        WsRulerHandle.LEFT_MARGIN -> startMl
                                        WsRulerHandle.RIGHT_MARGIN -> startMr
                                        WsRulerHandle.FIRST_LINE_INDENT -> startLeftInd + startFirstInd.coerceAtLeast(0)
                                        WsRulerHandle.HANGING_INDENT -> startLeftInd + (-startFirstInd).coerceAtLeast(0)
                                        WsRulerHandle.LEFT_INDENT -> startLeftInd
                                        WsRulerHandle.RIGHT_INDENT -> startRightInd
                                        else -> 0f
                                    }
                                    onGuideChange(WsRulerGuideState(h, axisDp, false, formatInchesLabel(h.displayName, valDp)))
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                val h = dragging ?: return@detectHorizontalDragGestures
                                change.consume()
                                val scale = latestScale
                                accumCanonDx += with(density) { dragAmount.toDp().value } / scale
                                when (h) {
                                    WsRulerHandle.LEFT_MARGIN -> {
                                        val nextMl = (startMl + accumCanonDx).coerceIn(8f, 96f)
                                        onSetLeftMarginDp(nextMl)
                                        onGuideChange(WsRulerGuideState(h, nextMl * scale, false, formatInchesLabel(h.displayName, nextMl)))
                                    }
                                    WsRulerHandle.RIGHT_MARGIN -> {
                                        val nextMr = (startMr - accumCanonDx).coerceIn(8f, 96f)
                                        onSetRightMarginDp(nextMr)
                                        val edgeDp = (latestCanonW - nextMr) * scale
                                        onGuideChange(WsRulerGuideState(h, edgeDp, false, formatInchesLabel(h.displayName, nextMr)))
                                    }
                                    WsRulerHandle.LEFT_INDENT -> {
                                        val nextLeft = (startLeftInd + accumCanonDx).coerceIn(0f, 140f)
                                        onSetIndents(nextLeft, startRightInd, startFirstInd)
                                        onGuideChange(WsRulerGuideState(h, (startMl + nextLeft) * scale, false, formatInchesLabel(h.displayName, nextLeft)))
                                    }
                                    WsRulerHandle.FIRST_LINE_INDENT -> {
                                        val nextFirst = (startFirstInd + accumCanonDx.roundToInt()).coerceIn(-48, 64)
                                        onSetIndents(startLeftInd, startRightInd, nextFirst)
                                        val posDp = startMl + startLeftInd + nextFirst
                                        onGuideChange(WsRulerGuideState(h, posDp * scale, false, formatInchesLabel(h.displayName, startLeftInd + nextFirst)))
                                    }
                                    WsRulerHandle.HANGING_INDENT -> {
                                        val nextFirst = (startFirstInd - accumCanonDx.roundToInt()).coerceIn(-48, 64)
                                        onSetIndents(startLeftInd, startRightInd, nextFirst)
                                        val posDp = startMl + startLeftInd + (-nextFirst).coerceAtLeast(0)
                                        onGuideChange(WsRulerGuideState(h, posDp * scale, false, formatInchesLabel(h.displayName, (-nextFirst).coerceAtLeast(0).toFloat())))
                                    }
                                    WsRulerHandle.RIGHT_INDENT -> {
                                        val nextRight = (startRightInd - accumCanonDx).coerceIn(0f, 120f)
                                        onSetIndents(startLeftInd, nextRight, startFirstInd)
                                        val edgeDp = (latestCanonW - startMr - nextRight) * scale
                                        onGuideChange(WsRulerGuideState(h, edgeDp, false, formatInchesLabel(h.displayName, nextRight)))
                                    }
                                    else -> Unit
                                }
                            },
                            onDragEnd = {
                                dragging = null
                                activeHandle = null
                                onGuideChange(null)
                            },
                            onDragCancel = {
                                dragging = null
                                activeHandle = null
                                onGuideChange(null)
                            }
                        )
                    }
                    .testTag("ws_writer_horizontal_ruler")
            ) {
                drawHorizontalRulerTrack(
                    canonicalPageWidthDp = canonicalPageWidthDp,
                    marginLeftDp = marginLeftDp,
                    marginRightDp = marginRightDp,
                    activeLeftIndentDp = activeLeftIndentDp,
                    activeRightIndentDp = activeRightIndentDp,
                    activeFirstLineDp = activeFirstLineDp,
                    tabStopsDp = tabStopsDp,
                    isDark = p.isDark,
                    marginShade = marginShade,
                    tickCol = tickCol,
                    accent = accent,
                    activeHandle = activeHandle,
                    textMeasurer = textMeasurer,
                    numStyle = numStyle
                )
            }
        }
    }
}

private fun DrawScope.drawHorizontalRulerTrack(
    canonicalPageWidthDp: Float,
    marginLeftDp: Float,
    marginRightDp: Float,
    activeLeftIndentDp: Float,
    activeRightIndentDp: Float,
    activeFirstLineDp: Int,
    tabStopsDp: List<Float>,
    isDark: Boolean,
    marginShade: Color,
    tickCol: Color,
    accent: Color,
    activeHandle: WsRulerHandle?,
    textMeasurer: TextMeasurer,
    numStyle: TextStyle
) {
    val w = size.width
    val h = size.height
    val canonW = canonicalPageWidthDp.coerceAtLeast(1f)
    val pxPerCanonDp = w / canonW
    val mlPx = (marginLeftDp * pxPerCanonDp).coerceIn(0f, w)
    val mrPx = (marginRightDp * pxPerCanonDp).coerceIn(0f, w)
    val rightEdgePx = (w - mrPx).coerceAtLeast(mlPx + 4f)

    // Shaded left & right margin zones + crisp white/tinted printable track
    drawRect(marginShade, Offset.Zero, Size(mlPx, h))
    drawRect(marginShade, Offset(rightEdgePx, 0f), Size(mrPx, h))
    drawRect(
        Color.White.copy(alpha = if (isDark) 0.14f else 0.94f),
        Offset(mlPx, 3.dp.toPx()),
        Size((rightEdgePx - mlPx).coerceAtLeast(1f), h - 6.dp.toPx())
    )

    // Origin-aligned inch ruler ticks (1/8" steps, numbered every 1 inch = 72 canonical dp)
    val stepDp = RULER_DP_PER_INCH / 8f
    var stepIdx = 0
    while (true) {
        val xPos = mlPx + stepIdx * stepDp * pxPerCanonDp
        if (xPos > w - 2f) break
        drawHorizontalTick(xPos, h, stepIdx, tickCol, textMeasurer, numStyle)
        stepIdx++
    }
    var leftStepIdx = 1
    while (true) {
        val xPos = mlPx - leftStepIdx * stepDp * pxPerCanonDp
        if (xPos < 2f) break
        drawHorizontalTick(xPos, h, leftStepIdx, tickCol.copy(alpha = 0.72f), textMeasurer, numStyle, drawNumber = false)
        leftStepIdx++
    }

    // Subtle margin boundary bars
    val mlActive = activeHandle == WsRulerHandle.LEFT_MARGIN
    val mrActive = activeHandle == WsRulerHandle.RIGHT_MARGIN
    drawLine(if (mlActive) accent else accent.copy(alpha = 0.45f), Offset(mlPx, 2f), Offset(mlPx, h - 2f), strokeWidth = if (mlActive) 2.2.dp.toPx() else 1.2.dp.toPx())
    drawLine(if (mrActive) accent else accent.copy(alpha = 0.45f), Offset(rightEdgePx, 2f), Offset(rightEdgePx, h - 2f), strokeWidth = if (mrActive) 2.2.dp.toPx() else 1.2.dp.toPx())

    // Custom left tab-stop L markers
    tabStopsDp.forEach { stopDp ->
        val tx = (mlPx + stopDp * pxPerCanonDp).coerceIn(mlPx, rightEdgePx)
        val tabColor = tickCol
        drawLine(tabColor, Offset(tx, h - 8.dp.toPx()), Offset(tx, h - 2.dp.toPx()), strokeWidth = 1.6.dp.toPx())
        drawLine(tabColor, Offset(tx, h - 2.dp.toPx()), Offset(tx + 4.5.dp.toPx(), h - 2.dp.toPx()), strokeWidth = 1.6.dp.toPx())
    }

    // Desktop Word markers: First Line (top ▼), Hanging (middle ▲), Left Indent (bottom ■), Right Indent (bottom-right ▲)
    val leftBasePx = (mlPx + activeLeftIndentDp * pxPerCanonDp).coerceIn(0f, w)
    val firstLinePx = (leftBasePx + activeFirstLineDp.coerceAtLeast(0) * pxPerCanonDp).coerceIn(0f, w)
    val hangingPx = (leftBasePx + (-activeFirstLineDp).coerceAtLeast(0) * pxPerCanonDp).coerceIn(0f, w)
    val rightIndPx = (rightEdgePx - activeRightIndentDp * pxPerCanonDp).coerceIn(minOf(mlPx + 4f, w), w)

    val halfTri = 4.8.dp.toPx()
    val firstPath = Path().apply {
        moveTo(firstLinePx - halfTri, 1.5.dp.toPx())
        lineTo(firstLinePx + halfTri, 1.5.dp.toPx())
        lineTo(firstLinePx, 8.5.dp.toPx())
        close()
    }
    drawPath(firstPath, if (activeHandle == WsRulerHandle.FIRST_LINE_INDENT) Color(0xFFF97316) else accent)

    val hangPath = Path().apply {
        moveTo(hangingPx, h - 13.5.dp.toPx())
        lineTo(hangingPx - halfTri, h - 7.dp.toPx())
        lineTo(hangingPx + halfTri, h - 7.dp.toPx())
        close()
    }
    drawPath(hangPath, if (activeHandle == WsRulerHandle.HANGING_INDENT) Color(0xFFF97316) else accent)

    val sqW = 8.dp.toPx()
    drawRect(
        color = if (activeHandle == WsRulerHandle.LEFT_INDENT) Color(0xFFF97316) else accent,
        topLeft = Offset(leftBasePx - sqW / 2f, h - 6.dp.toPx()),
        size = Size(sqW, 5.dp.toPx())
    )

    val rightIndPath = Path().apply {
        moveTo(rightIndPx, h - 9.5.dp.toPx())
        lineTo(rightIndPx - halfTri, h - 1.5.dp.toPx())
        lineTo(rightIndPx + halfTri, h - 1.5.dp.toPx())
        close()
    }
    drawPath(rightIndPath, if (activeHandle == WsRulerHandle.RIGHT_INDENT) Color(0xFFF97316) else accent)
}

private fun DrawScope.drawHorizontalTick(
    x: Float,
    h: Float,
    stepIdx: Int,
    tickCol: Color,
    textMeasurer: TextMeasurer,
    numStyle: TextStyle,
    drawNumber: Boolean = true
) {
    val isMajor = stepIdx % 8 == 0
    val isHalf = stepIdx % 4 == 0
    val isQuarter = stepIdx % 2 == 0
    val tickH = when {
        isMajor -> h * 0.44f
        isHalf -> h * 0.32f
        isQuarter -> h * 0.22f
        else -> h * 0.14f
    }
    drawLine(tickCol, Offset(x, h - tickH), Offset(x, h), strokeWidth = if (isMajor) 1.2f else 0.9f)
    if (isMajor && drawNumber && stepIdx > 0) {
        val inchLabel = (stepIdx / 8).toString()
        val measured = textMeasurer.measure(inchLabel, numStyle)
        val maxDrawX = (size.width - measured.size.width - 1f).coerceAtLeast(1f)
        val drawX = (x - measured.size.width / 2f).coerceIn(1f, maxDrawX)
        drawText(measured, topLeft = Offset(drawX, 1.dp.toPx()))
    }
}

@Composable
fun WsVerticalRuler(
    canonicalPageHeightDp: Float,
    effectiveScale: Float,
    marginTopDp: Float,
    marginBottomDp: Float,
    vScrollOffsetDp: Float,
    onSetTopMarginDp: (Float) -> Unit,
    onSetBottomMarginDp: (Float) -> Unit,
    onGuideChange: (WsRulerGuideState?) -> Unit
) {
    val p = LocalWsPalette.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val bg = if (p.isDark) Color(0xFF1A202C) else Color(0xFFF1F5F9)
    val marginShade = if (p.isDark) Color(0xFF2D394B) else Color(0xFFD7E0EB)
    val tickCol = if (p.isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val numStyle = remember(tickCol) {
        TextStyle(color = tickCol, fontSize = 7.5.sp, fontWeight = FontWeight.Medium)
    }
    val accent = p.writerBlue

    val latestScale by rememberUpdatedState(effectiveScale.coerceAtLeast(0.25f))
    val latestCanonH by rememberUpdatedState(canonicalPageHeightDp.coerceAtLeast(240f))
    val latestMt by rememberUpdatedState(marginTopDp)
    val latestMb by rememberUpdatedState(marginBottomDp)
    val latestVOffset by rememberUpdatedState(vScrollOffsetDp)

    var activeHandle by remember { mutableStateOf<WsRulerHandle?>(null) }

    Canvas(
        modifier = Modifier
            .width(22.dp)
            .fillMaxHeight()
            .clipToBounds()
            .background(bg)
            .border(0.4.dp, p.divider)
            .pointerInput(Unit) {
                var dragging: WsRulerHandle? = null
                var startMt = 0f
                var startMb = 0f
                var accumCanonDy = 0f

                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        val scale = latestScale
                        val touchYDp = with(density) { startOffset.y.toDp().value }
                        val pageTopDp = latestVOffset
                        val mtLineDp = pageTopDp + latestMt * scale
                        val mbLineDp = pageTopDp + (latestCanonH - latestMb) * scale
                        val distTop = abs(touchYDp - mtLineDp)
                        val distBot = abs(touchYDp - mbLineDp)
                        dragging = when {
                            distTop <= 28f && distTop <= distBot -> WsRulerHandle.TOP_MARGIN
                            distBot <= 28f -> WsRulerHandle.BOTTOM_MARGIN
                            touchYDp < size.height / 2f -> WsRulerHandle.TOP_MARGIN
                            else -> WsRulerHandle.BOTTOM_MARGIN
                        }
                        activeHandle = dragging
                        startMt = latestMt
                        startMb = latestMb
                        accumCanonDy = 0f
                        dragging?.let { h ->
                            val axis = if (h == WsRulerHandle.TOP_MARGIN) mtLineDp else mbLineDp
                            val valDp = if (h == WsRulerHandle.TOP_MARGIN) startMt else startMb
                            onGuideChange(WsRulerGuideState(h, axis, true, formatInchesLabel(h.displayName, valDp)))
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        val h = dragging ?: return@detectVerticalDragGestures
                        change.consume()
                        val scale = latestScale
                        accumCanonDy += with(density) { dragAmount.toDp().value } / scale
                        if (h == WsRulerHandle.TOP_MARGIN) {
                            val nextMt = (startMt + accumCanonDy).coerceIn(10f, 110f)
                            onSetTopMarginDp(nextMt)
                            val axis = latestVOffset + nextMt * scale
                            onGuideChange(WsRulerGuideState(h, axis, true, formatInchesLabel(h.displayName, nextMt)))
                        } else {
                            val nextMb = (startMb - accumCanonDy).coerceIn(10f, 110f)
                            onSetBottomMarginDp(nextMb)
                            val axis = latestVOffset + (latestCanonH - nextMb) * scale
                            onGuideChange(WsRulerGuideState(h, axis, true, formatInchesLabel(h.displayName, nextMb)))
                        }
                    },
                    onDragEnd = {
                        dragging = null
                        activeHandle = null
                        onGuideChange(null)
                    },
                    onDragCancel = {
                        dragging = null
                        activeHandle = null
                        onGuideChange(null)
                    }
                )
            }
            .testTag("ws_writer_vertical_ruler")
    ) {
        val w = size.width
        val h = size.height
        val topPx = vScrollOffsetDp.dp.toPx()
        val scaledPageH = (canonicalPageHeightDp * effectiveScale).dp.toPx()
        val mtPx = (marginTopDp * effectiveScale).dp.toPx()
        val mbPx = (marginBottomDp * effectiveScale).dp.toPx()
        val contentTop = topPx + mtPx
        val contentBot = (topPx + scaledPageH - mbPx).coerceAtLeast(contentTop + 4f)

        // Shaded top & bottom margin zones + printable page band
        drawRect(marginShade, Offset(0f, topPx.coerceAtLeast(0f)), Size(w, (contentTop - topPx.coerceAtLeast(0f)).coerceAtLeast(0f)))
        drawRect(marginShade, Offset(0f, contentBot.coerceAtLeast(0f)), Size(w, ((topPx + scaledPageH) - contentBot.coerceAtLeast(0f)).coerceAtLeast(0f)))
        drawRect(
            Color.White.copy(alpha = if (p.isDark) 0.14f else 0.94f),
            Offset(3.dp.toPx(), contentTop.coerceIn(0f, h)),
            Size(w - 6.dp.toPx(), (contentBot.coerceIn(0f, h) - contentTop.coerceIn(0f, h)).coerceAtLeast(0f))
        )

        val stepPx = (RULER_DP_PER_INCH / 4f * effectiveScale).dp.toPx().coerceAtLeast(6f)
        var idx = 0
        while (true) {
            val y = contentTop + idx * stepPx
            if (y > h) break
            if (y >= 0f) {
                val isMajor = idx % 4 == 0
                val isHalf = idx % 2 == 0
                val len = when {
                    isMajor -> w * 0.48f
                    isHalf -> w * 0.34f
                    else -> w * 0.22f
                }
                drawLine(tickCol, Offset(w - len, y), Offset(w, y), strokeWidth = if (isMajor) 1.2f else 0.9f)
                if (isMajor && idx > 0) {
                    val measured = textMeasurer.measure((idx / 4).toString(), numStyle)
                    val maxDrawY = (h - measured.size.height).coerceAtLeast(0f)
                    drawText(measured, topLeft = Offset(2.dp.toPx(), (y - measured.size.height / 2f).coerceIn(0f, maxDrawY)))
                }
            }
            idx++
        }

        // Top & Bottom margin drag boundary lines
        if (contentTop in 0f..h) {
            val active = activeHandle == WsRulerHandle.TOP_MARGIN
            drawLine(if (active) Color(0xFFF97316) else accent.copy(alpha = 0.65f), Offset(2f, contentTop), Offset(w - 2f, contentTop), strokeWidth = if (active) 2.2.dp.toPx() else 1.2.dp.toPx())
        }
        if (contentBot in 0f..h) {
            val active = activeHandle == WsRulerHandle.BOTTOM_MARGIN
            drawLine(if (active) Color(0xFFF97316) else accent.copy(alpha = 0.65f), Offset(2f, contentBot), Offset(w - 2f, contentBot), strokeWidth = if (active) 2.2.dp.toPx() else 1.2.dp.toPx())
        }
    }
}

// Editorial Mobile Read Mode Canvas with sticky reader controls, progress indicator, and rich block styling
@Composable
fun WsWriterReadModeCanvas(
    doc: DocDocument,
    paperBg: Color,
    paperInk: Color,
    paperMuted: Color,
    searchQuery: String,
    modifier: Modifier = Modifier,
    onSwitchToPrintLayout: (() -> Unit)? = null
) {
    val p = LocalWsPalette.current
    val scrollState = rememberScrollState()
    var readerFontScale by remember { mutableFloatStateOf(1.0f) }
    // 0 = Document Default, 1 = Warm Sepia, 2 = Night Slate
    var readerThemeIdx by remember { mutableIntStateOf(0) }

    val (effBg, effInk, effMuted) = when (readerThemeIdx) {
        1 -> Triple(Color(0xFFFBF5E8), Color(0xFF2D2218), Color(0xFF7B6753))
        2 -> Triple(Color(0xFF111827), Color(0xFFF1F5F9), Color(0xFF94A3B8))
        else -> Triple(paperBg, paperInk, paperMuted)
    }
    val chromeBg = when (readerThemeIdx) {
        1 -> Color(0xFFF3E9D4)
        2 -> Color(0xFF1E293B)
        else -> if (p.isDark) Color(0xFF1A2232) else Color(0xFFF1F5F9)
    }
    val chromeInk = when (readerThemeIdx) {
        1 -> Color(0xFF2D2218)
        2 -> Color(0xFFF1F5F9)
        else -> p.textPrimary
    }

    val totalWords = remember(doc.blocks) { doc.countWords() }
    val estMinutes = remember(totalWords) { ((totalWords + 179) / 180).coerceAtLeast(1) }
    val scrollFraction = if (scrollState.maxValue > 0) {
        (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
    } else 1f

    Column(modifier = modifier.fillMaxSize().background(effBg)) {
        // Sticky Mobile Reader Control Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(chromeBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, tint = p.writerBlue, modifier = Modifier.size(15.dp))
                Text(
                    text = "${totalWords}w • ~${estMinutes}m read",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = chromeInk,
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                // Paper Theme Pills
                listOf(
                    Triple(0, "Crisp", Color(0xFFFFFFFF)),
                    Triple(1, "Sepia", Color(0xFFFBF5E8)),
                    Triple(2, "Night", Color(0xFF111827))
                ).forEach { (idx, lbl, dotCol) ->
                    val sel = readerThemeIdx == idx
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(if (sel) p.writerBlue.copy(alpha = 0.16f) else Color.Transparent)
                            .border(0.7.dp, if (sel) p.writerBlue else effMuted.copy(alpha = 0.35f), CircleShape)
                            .clickable { readerThemeIdx = idx }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotCol)
                                .border(0.7.dp, effMuted.copy(alpha = 0.5f), CircleShape)
                        )
                        Text(
                            lbl,
                            fontSize = 10.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) p.writerBlue else chromeInk
                        )
                    }
                }
                // Reader Font Scale Stepper (A- / 100% / A+)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(effMuted.copy(alpha = 0.12f))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        "A−",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = chromeInk,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { readerFontScale = (readerFontScale - 0.1f).coerceIn(0.8f, 1.5f) }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                    Text(
                        "${(readerFontScale * 100).roundToInt()}%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.writerBlue
                    )
                    Text(
                        "A+",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = chromeInk,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { readerFontScale = (readerFontScale + 0.1f).coerceIn(0.8f, 1.5f) }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
                if (onSwitchToPrintLayout != null) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(p.writerBlue)
                            .clickable(onClick = onSwitchToPrintLayout)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Switch to Print View", tint = Color.White, modifier = Modifier.size(12.dp))
                        Text("Edit", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
            // Live reading progress strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(effMuted.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(scrollFraction.coerceAtLeast(0.03f))
                        .fillMaxHeight()
                        .background(p.writerBlue)
                )
            }
        }

        // Centered Editorial Document Stream
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                var pageSectionNum = 1
                doc.blocks.forEachIndexed { blkIdx, blk ->
                    val st = blk.style
                    when (blk.type) {
                        DocBlockType.DIVIDER -> {
                            HorizontalDivider(color = effMuted.copy(alpha = 0.30f), modifier = Modifier.padding(vertical = 8.dp))
                        }
                        DocBlockType.PAGE_BREAK -> {
                            pageSectionNum++
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f), color = effMuted.copy(alpha = 0.25f))
                                Text(
                                    "Page $pageSectionNum",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = effMuted,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(effMuted.copy(alpha = 0.12f))
                                        .padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f), color = effMuted.copy(alpha = 0.25f))
                            }
                        }
                        DocBlockType.IMAGE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(effMuted.copy(alpha = 0.08f))
                                    .border(0.7.dp, effMuted.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!blk.imageUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = blk.imageUri,
                                        contentDescription = blk.text.ifBlank { "Document image" },
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(210.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                if (blk.text.isNotBlank()) {
                                    Text(blk.text, fontSize = 11.5.sp, color = effMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        DocBlockType.TABLE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(0.8.dp, effMuted.copy(alpha = 0.32f), RoundedCornerShape(10.dp))
                            ) {
                                blk.tableRows.forEachIndexed { r, row ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(
                                                when {
                                                    r == 0 -> p.writerBlue.copy(alpha = 0.12f)
                                                    r % 2 == 1 -> effMuted.copy(alpha = 0.05f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                    ) {
                                        row.forEach { cell ->
                                            Text(
                                                text = cell,
                                                fontSize = (13.5f * readerFontScale).sp,
                                                fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal,
                                                color = effInk,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .border(0.4.dp, effMuted.copy(alpha = 0.22f))
                                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            if (blk.text.isBlank()) {
                                Spacer(Modifier.height((6f * readerFontScale).dp))
                                return@forEachIndexed
                            }
                            val baseSize = when (blk.type) {
                                DocBlockType.TITLE -> 23f
                                DocBlockType.HEADING_1 -> 19.5f
                                DocBlockType.HEADING_2 -> 17f
                                DocBlockType.HEADING_3 -> 15f
                                DocBlockType.FOOTNOTE -> 12.5f
                                else -> st.fontSizeSp.coerceIn(11f, 20f).let { if (it < 13f) 14.5f else it }
                            } * readerFontScale
                            val textAlign = when (st.align) {
                                HorizontalAlign.CENTER -> TextAlign.Center
                                HorizontalAlign.RIGHT -> TextAlign.End
                                HorizontalAlign.JUSTIFY -> TextAlign.Justify
                                HorizontalAlign.LEFT -> TextAlign.Start
                            }
                            val blockTextColor = hexToColor(st.textColorHex)?.let { col ->
                                // Ensure dark custom inks stay legible on Night Slate reader mode
                                if (readerThemeIdx == 2 && (col.red + col.green + col.blue) < 0.9f) effInk else col
                            } ?: effInk
                            val annotated = remember(blk, blockTextColor, searchQuery) {
                                buildStyledBlockAnnotatedString(blk, blockTextColor, wsComposeFontFamily(st.fontFamily), false, searchQuery)
                            }
                            val isCardBlock = blk.type in listOf(DocBlockType.QUOTE, DocBlockType.CALLOUT, DocBlockType.TEXT_BOX, DocBlockType.CODE_BLOCK)
                            val cardModifier = if (isCardBlock) {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(effMuted.copy(alpha = 0.09f))
                                    .border(0.6.dp, effMuted.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = (st.leftIndentDp * 0.75f).coerceIn(0f, 110f).dp,
                                        end = (st.rightIndentDp * 0.75f).coerceIn(0f, 90f).dp,
                                        top = (st.spaceBeforeDp * 0.6f).dp,
                                        bottom = (st.spaceAfterDp * 0.6f).dp
                                    )
                            }

                            Row(modifier = cardModifier, verticalAlignment = Alignment.Top) {
                                when (blk.type) {
                                    DocBlockType.QUOTE -> {
                                        Box(Modifier.width(3.dp).height(22.dp).background(p.writerBlue, RoundedCornerShape(2.dp)))
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    DocBlockType.BULLET -> {
                                        Text("•", fontSize = baseSize.sp, fontWeight = FontWeight.Bold, color = p.writerBlue, modifier = Modifier.padding(end = 8.dp))
                                    }
                                    DocBlockType.NUMBERED -> {
                                        val num = remember(doc.blocks, blkIdx) {
                                            var c = 1; var pv = blkIdx - 1
                                            while (pv >= 0 && doc.blocks.getOrNull(pv)?.type == DocBlockType.NUMBERED) { c++; pv-- }
                                            c
                                        }
                                        Text("$num.", fontSize = baseSize.sp, fontWeight = FontWeight.SemiBold, color = p.writerBlue, modifier = Modifier.padding(end = 8.dp))
                                    }
                                    DocBlockType.CHECKLIST -> {
                                        Icon(
                                            if (blk.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = if (blk.checked) p.writerBlue else effMuted,
                                            modifier = Modifier.padding(top = 3.dp, end = 8.dp).size(16.dp)
                                        )
                                    }
                                    else -> Unit
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = annotated,
                                        fontFamily = if (blk.type == DocBlockType.CODE_BLOCK) FontFamily.Monospace else wsComposeFontFamily(st.fontFamily),
                                        fontSize = baseSize.sp,
                                        lineHeight = (baseSize * st.lineSpacing.coerceIn(1.15f, 2.2f)).sp,
                                        fontWeight = if (st.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)) FontWeight.Bold else FontWeight.Normal,
                                        fontStyle = if (st.italic || blk.type == DocBlockType.QUOTE) FontStyle.Italic else FontStyle.Normal,
                                        textDecoration = if (st.underline) TextDecoration.Underline else TextDecoration.None,
                                        textAlign = textAlign,
                                        style = TextStyle(
                                            textIndent = when {
                                                st.firstLineIndentDp > 0 -> TextIndent(firstLine = (st.firstLineIndentDp * 0.75f).sp)
                                                st.firstLineIndentDp < 0 -> TextIndent(firstLine = 0.sp, restLine = (-st.firstLineIndentDp * 0.75f).sp)
                                                else -> TextIndent.None
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (!blk.hyperlinkUrl.isNullOrBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(top = 3.dp)
                                        ) {
                                            Icon(Icons.Outlined.Link, null, tint = p.writerBlue, modifier = Modifier.size(12.dp))
                                            Text(blk.hyperlinkUrl, fontSize = 11.sp, color = p.writerBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(36.dp))
            }
        }
    }
}

// Desktop Document Bottom Status Bar with centered Reset 100% zoom trigger and view mode toggles
@Composable
fun WsWriterStatusBar(
    currentPage: Int,
    totalPages: Int,
    wordCount: Int,
    viewMode: WsWriterViewMode,
    zoomPercent: Int,
    onOpenEditor: () -> Unit,
    onSetViewMode: (WsWriterViewMode) -> Unit,
    onZoomChange: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    val barScale = shree.office.ui.components.LocalBottomBarSizePreset.current.scale
    val panelConfig = shree.office.ui.components.LocalBottomPanelConfig.current
    val iconScale = panelConfig.effectiveIconScale(barScale)
    val showLabels = panelConfig.showBottomBarLabels
    val normalizedZoom = if (zoomPercent <= 0) 100 else zoomPercent
    val isOutOfResetRange = normalizedZoom != 100
    val barHeight = (if (showLabels) 36f else 28f) * barScale

    HorizontalDivider(thickness = 0.5.dp, color = p.divider)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.statusBarBg)
            .height(barHeight.dp)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left section: Page counter & clickable word count
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Pg $currentPage/$totalPages",
                    fontSize = (10f * barScale.coerceIn(0.88f, 1.18f)).sp,
                    color = p.textSecondary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                val readMinutes = kotlin.math.ceil(wordCount / 200f).toInt().coerceAtLeast(1)
                Text(
                    text = "${wordCount}w • ~${readMinutes}m",
                    fontSize = (10f * barScale.coerceIn(0.88f, 1.18f)).sp,
                    color = p.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenEditor)
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                        .testTag("writer_status_word_read_time")
                )
            }

            // Center section: Reset 100% pill shown only when zoom differs from 100%
            AnimatedVisibility(
                visible = isOutOfResetRange,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(p.themeAccent.copy(alpha = 0.14f))
                        .border(0.55.dp, p.themeAccent.copy(alpha = 0.45f), CircleShape)
                        .clickable { onZoomChange(100) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("status_reset_zoom_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset 100%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.themeAccent,
                        maxLines = 1
                    )
                }
            }

            // Right section: Read / Print / Page Break views + Zoom control (optional per Settings)
            if (panelConfig.showStatusViewModes || panelConfig.showStatusZoomBadge) {
                val statusIconDp = (13.5f * iconScale).coerceIn(12f, 22f).dp
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (panelConfig.showStatusViewModes) {
                        val modes = listOf(
                            Triple(WsWriterViewMode.READ_MODE, Icons.AutoMirrored.Outlined.MenuBook, "Read"),
                            Triple(WsWriterViewMode.PRINT_LAYOUT, Icons.Outlined.Description, "Print"),
                            Triple(WsWriterViewMode.PAGE_BREAK, Icons.Outlined.InsertPageBreak, "Break")
                        )
                        modes.forEach { (mode, icon, label) ->
                            val active = viewMode == mode
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (active) p.activeTabBg else Color.Transparent)
                                    .clickable { onSetViewMode(mode) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(icon, label, tint = if (active) p.themeAccent else p.textMuted, modifier = Modifier.size(statusIconDp))
                                if (showLabels) {
                                    Text(
                                        text = label,
                                        fontSize = 7.2.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) p.themeAccent else p.textMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    if (panelConfig.showStatusZoomBadge) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "$normalizedZoom%",
                            fontSize = (10f * barScale.coerceIn(0.88f, 1.18f)).sp,
                            color = if (isOutOfResetRange) p.themeAccent else p.textSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { if (isOutOfResetRange) onZoomChange(100) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
