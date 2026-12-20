package shree.office.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import shree.office.engine.SheetPageBreakPlan
import shree.office.engine.SpreadsheetUtils
import shree.office.model.Worksheet
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens

// Represents an active drag gesture on a Desktop-Excel-style Page Break Preview blue line or Print Area edge
private sealed class ActiveBreakDrag {
    data class MoveColBreak(val oldColAfter: Int, val targetColAfter: Int, val liveXPx: Float) : ActiveBreakDrag()
    data class MoveRowBreak(val oldRowAfter: Int, val targetRowAfter: Int, val liveYPx: Float) : ActiveBreakDrag()
    data class ResizePrintRight(val targetMaxCol: Int, val liveXPx: Float) : ActiveBreakDrag()
    data class ResizePrintBottom(val targetMaxRow: Int, val liveYPx: Float) : ActiveBreakDrag()
    data class ResizePrintCorner(
        val targetMaxRow: Int,
        val targetMaxCol: Int,
        val liveXPx: Float,
        val liveYPx: Float
    ) : ActiveBreakDrag()
}

// Interactive Desktop-PC-style Page Break Preview overlay for Shree Sheets.
// Renders centered "Page 1 / Page 2" watermarks, real paper width & height ruler guides,
// and directly draggable blue break lines / Print Area edges synchronized precisely to grid scroll.
@Composable
fun SheetsPageBreakOverlay(
    sheet: Worksheet,
    plan: SheetPageBreakPlan,
    frozenRowList: List<Int>,
    bodyRowList: List<Int>,
    colWidthForDp: (Int) -> Float,
    rowHeightForDp: (Int) -> Float,
    rowHeaderWidthDp: Float,
    colHeaderHeightDp: Float,
    effectiveRowCount: Int,
    hScroll: ScrollState,
    gridListState: LazyListState,
    onMoveColBreak: (oldColAfter: Int, newColAfter: Int) -> Unit,
    onMoveRowBreak: (oldRowAfter: Int, newRowAfter: Int) -> Unit,
    onResizePrintArea: (newMaxRow: Int, newMaxCol: Int) -> Unit,
    onOpenPageSetup: () -> Unit,
    onResetBreaksAndArea: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val breakBlue = if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val manualBlue = if (isDark) Color(0xFF3B82F6) else Color(0xFF1D4ED8)
    val guideGlow = if (isDark) Color(0xFF93C5FD) else Color(0xFF1E40AF)

    val rowHeaderPx = with(density) { rowHeaderWidthDp.dp.toPx() }
    val colHeaderPx = with(density) { colHeaderHeightDp.dp.toPx() }

    val hasFrozenCol0 = sheet.frozenCols > 0 && 0 !in sheet.hiddenCols
    val frozenCol0Px = if (hasFrozenCol0) with(density) { colWidthForDp(0).dp.toPx() } else 0f
    val startScrollCol = if (sheet.frozenCols > 0) 1 else 0

    // Deterministic cumulative column pixel widths (unscrolled, after frozen col 0)
    val colScrollLeftPx = remember(sheet.colCount, sheet.hiddenCols, sheet.colWidthsDp, colWidthForDp(0), startScrollCol, density) {
        val map = mutableMapOf<Int, Float>()
        var acc = 0f
        for (c in startScrollCol until sheet.colCount) {
            if (c in sheet.hiddenCols) continue
            map[c] = acc
            acc += with(density) { colWidthForDp(c).dp.toPx() }
        }
        map
    }
    val colWidthPxMap = remember(sheet.colCount, sheet.hiddenCols, sheet.colWidthsDp, colWidthForDp(0), density) {
        val map = mutableMapOf<Int, Float>()
        for (c in 0 until sheet.colCount) {
            map[c] = with(density) { colWidthForDp(c).dp.toPx() }
        }
        map
    }

    // Deterministic cumulative row pixel offsets for frozen + body rows
    val frozenHeightPx = remember(frozenRowList, sheet.rowHeightsDp, sheet.cells, rowHeightForDp(0), density) {
        frozenRowList.sumOf { with(density) { rowHeightForDp(it).dp.toPx() }.toDouble() }.toFloat()
    }
    val frozenTopPxMap = remember(frozenRowList, sheet.rowHeightsDp, sheet.cells, rowHeightForDp(0), density) {
        val map = mutableMapOf<Int, Float>()
        var acc = 0f
        frozenRowList.forEach { r ->
            map[r] = acc
            acc += with(density) { rowHeightForDp(r).dp.toPx() }
        }
        map
    }
    val bodyTopPxMap = remember(bodyRowList, sheet.rowHeightsDp, sheet.cells, rowHeightForDp(0), density) {
        val map = mutableMapOf<Int, Float>()
        var acc = 0f
        bodyRowList.forEach { r ->
            map[r] = acc
            acc += with(density) { rowHeightForDp(r).dp.toPx() }
        }
        map
    }
    val rowHeightPxMap = remember(frozenRowList, bodyRowList, sheet.rowHeightsDp, sheet.cells, rowHeightForDp(0), density) {
        val map = mutableMapOf<Int, Float>()
        (frozenRowList + bodyRowList).forEach { r ->
            map[r] = with(density) { rowHeightForDp(r).dp.toPx() }
        }
        map
    }

    // Compute exact current vertical scroll offset of the LazyColumn in pixels
    val bodyScrollPx by remember {
        derivedStateOf {
            val firstIdx = gridListState.firstVisibleItemIndex
            val firstOffset = gridListState.firstVisibleItemScrollOffset
            val firstRow = bodyRowList.getOrNull(firstIdx)
            val baseTop = if (firstRow != null) bodyTopPxMap[firstRow] ?: 0f else 0f
            baseTop + firstOffset
        }
    }
    val hScrollPx by remember { derivedStateOf { hScroll.value.toFloat() } }

    fun colLeftX(col: Int): Float {
        if (hasFrozenCol0 && col == 0) return rowHeaderPx
        val rel = colScrollLeftPx[col] ?: return rowHeaderPx + frozenCol0Px - hScrollPx
        return rowHeaderPx + frozenCol0Px + rel - hScrollPx
    }

    fun colRightX(col: Int): Float {
        return colLeftX(col) + (colWidthPxMap[col] ?: 0f)
    }

    fun rowTopY(row: Int): Float {
        frozenTopPxMap[row]?.let { return colHeaderPx + it }
        val bodyTop = bodyTopPxMap[row] ?: 0f
        return colHeaderPx + frozenHeightPx + bodyTop - bodyScrollPx
    }

    fun rowBottomY(row: Int): Float {
        return rowTopY(row) + (rowHeightPxMap[row] ?: 0f)
    }

    var activeDrag by remember { mutableStateOf<ActiveBreakDrag?>(null) }

    val latestPlan by rememberUpdatedState(plan)
    val latestSheet by rememberUpdatedState(sheet)
    val latestHScrollPx by rememberUpdatedState(hScrollPx)
    val latestBodyScrollPx by rememberUpdatedState(bodyScrollPx)
    val latestColScrollLeftPx by rememberUpdatedState(colScrollLeftPx)
    val latestColWidthPxMap by rememberUpdatedState(colWidthPxMap)
    val latestFrozenTopPxMap by rememberUpdatedState(frozenTopPxMap)
    val latestBodyTopPxMap by rememberUpdatedState(bodyTopPxMap)
    val latestRowHeightPxMap by rememberUpdatedState(rowHeightPxMap)
    val latestFrozenHeightPx by rememberUpdatedState(frozenHeightPx)
    val latestHasFrozenCol0 by rememberUpdatedState(hasFrozenCol0)
    val latestFrozenCol0Px by rememberUpdatedState(frozenCol0Px)
    val latestOnMoveColBreak by rememberUpdatedState(onMoveColBreak)
    val latestOnMoveRowBreak by rememberUpdatedState(onMoveRowBreak)
    val latestOnResizePrintArea by rememberUpdatedState(onResizePrintArea)

    fun liveColRightX(col: Int): Float {
        val w = latestColWidthPxMap[col] ?: 0f
        if (latestHasFrozenCol0 && col == 0) return rowHeaderPx + w
        val rel = latestColScrollLeftPx[col] ?: return rowHeaderPx + latestFrozenCol0Px - latestHScrollPx + w
        return rowHeaderPx + latestFrozenCol0Px + rel - latestHScrollPx + w
    }

    fun liveRowBottomY(row: Int): Float {
        val h = latestRowHeightPxMap[row] ?: 0f
        latestFrozenTopPxMap[row]?.let { return colHeaderPx + it + h }
        val bodyTop = latestBodyTopPxMap[row] ?: 0f
        return colHeaderPx + latestFrozenHeightPx + bodyTop - latestBodyScrollPx + h
    }

    fun liveSnapColAfter(xPx: Float, minCol: Int, maxCol: Int): Int {
        var bestCol = minCol.coerceIn(0, latestSheet.colCount - 1)
        var bestDist = Float.MAX_VALUE
        for (c in minCol..maxCol.coerceAtMost(latestSheet.colCount - 1)) {
            if (c in latestSheet.hiddenCols) continue
            val d = abs(liveColRightX(c) - xPx)
            if (d < bestDist) {
                bestDist = d
                bestCol = c
            }
        }
        return bestCol
    }

    fun liveSnapRowAfter(yPx: Float, minRow: Int, maxRow: Int): Int {
        var bestRow = minRow.coerceIn(0, effectiveRowCount - 1)
        var bestDist = Float.MAX_VALUE
        for (r in minRow..maxRow.coerceAtMost(effectiveRowCount - 1)) {
            if (r in latestSheet.hiddenRows) continue
            val d = abs(liveRowBottomY(r) - yPx)
            if (d < bestDist) {
                bestDist = d
                bestRow = r
            }
        }
        return bestRow
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewW = constraints.maxWidth.toFloat()
        val viewH = constraints.maxHeight.toFloat()

        val printLeftX = colLeftX(plan.printMinCol).coerceIn(rowHeaderPx, viewW)
        val printRightX = colRightX(plan.printMaxCol).coerceIn(rowHeaderPx, viewW)
        val printTopY = rowTopY(plan.printMinRow).coerceIn(colHeaderPx, viewH)
        val printBottomY = rowBottomY(plan.printMaxRow).coerceIn(colHeaderPx, viewH)

        // 1. Desktop-style non-interactive watermarks ("Page 1", "Page 2"...), paper width guide & live drag guide
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle vertical paper-width boundary ruler beyond printMaxCol (shows exact A4/Letter/Legal width!)
            val dashGuide = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            plan.paperEdgeCols.forEach { edgeCol ->
                if (edgeCol > plan.printMaxCol) {
                    val gx = colRightX(edgeCol)
                    if (gx > rowHeaderPx && gx < size.width) {
                        drawLine(
                            color = breakBlue.copy(alpha = 0.58f),
                            start = Offset(gx, colHeaderPx),
                            end = Offset(gx, size.height),
                            strokeWidth = with(density) { 1.6.dp.toPx() },
                            pathEffect = dashGuide
                        )
                    }
                }
            }
            plan.paperEdgeRows.forEach { edgeRow ->
                if (edgeRow > plan.printMaxRow) {
                    val gy = rowBottomY(edgeRow)
                    if (gy > colHeaderPx && gy < size.height) {
                        drawLine(
                            color = breakBlue.copy(alpha = 0.42f),
                            start = Offset(rowHeaderPx, gy),
                            end = Offset(size.width, gy),
                            strokeWidth = with(density) { 1.4.dp.toPx() },
                            pathEffect = dashGuide
                        )
                    }
                }
            }

            // Live glowing blue line tracking the user's finger while dragging a break or Print Area edge
            val drag = activeDrag
            if (drag != null) {
                val guideStroke = with(density) { 3.dp.toPx() }
                when (drag) {
                    is ActiveBreakDrag.MoveColBreak -> {
                        val sx = colRightX(drag.targetColAfter)
                        drawLine(guideGlow, Offset(sx, colHeaderPx), Offset(sx, size.height), strokeWidth = guideStroke)
                        drawLine(manualBlue.copy(alpha = 0.35f), Offset(drag.liveXPx, colHeaderPx), Offset(drag.liveXPx, size.height), strokeWidth = with(density) { 1.5.dp.toPx() })
                    }
                    is ActiveBreakDrag.MoveRowBreak -> {
                        val sy = rowBottomY(drag.targetRowAfter)
                        drawLine(guideGlow, Offset(rowHeaderPx, sy), Offset(size.width, sy), strokeWidth = guideStroke)
                        drawLine(manualBlue.copy(alpha = 0.35f), Offset(rowHeaderPx, drag.liveYPx), Offset(size.width, drag.liveYPx), strokeWidth = with(density) { 1.5.dp.toPx() })
                    }
                    is ActiveBreakDrag.ResizePrintRight -> {
                        val sx = colRightX(drag.targetMaxCol)
                        drawLine(guideGlow, Offset(sx, printTopY), Offset(sx, printBottomY), strokeWidth = guideStroke)
                    }
                    is ActiveBreakDrag.ResizePrintBottom -> {
                        val sy = rowBottomY(drag.targetMaxRow)
                        drawLine(guideGlow, Offset(printLeftX, sy), Offset(printRightX, sy), strokeWidth = guideStroke)
                    }
                    is ActiveBreakDrag.ResizePrintCorner -> {
                        val sx = colRightX(drag.targetMaxCol)
                        val sy = rowBottomY(drag.targetMaxRow)
                        drawLine(guideGlow, Offset(sx, printTopY), Offset(sx, sy), strokeWidth = guideStroke)
                        drawLine(guideGlow, Offset(printLeftX, sy), Offset(sx, sy), strokeWidth = guideStroke)
                    }
                }
            }
        }

        // 2. Centered Desktop-PC "Page 1", "Page 2" Watermark labels inside every page tile
        plan.rowChunks.forEachIndexed { rIdx, rRange ->
            val tileTop = maxOf(rowTopY(rRange.first), colHeaderPx)
            val tileBottom = minOf(rowBottomY(rRange.last), viewH)
            if (tileBottom - tileTop < 28f) return@forEachIndexed

            plan.colChunks.forEachIndexed { cIdx, cRange ->
                val tileLeft = maxOf(colLeftX(cRange.first), rowHeaderPx)
                val tileRight = minOf(colRightX(cRange.last), viewW)
                if (tileRight - tileLeft < 48f) return@forEachIndexed

                val pageNum = rIdx * plan.colChunks.size + cIdx + 1
                val cx = ((tileLeft + tileRight) / 2f).roundToInt()
                val cy = ((tileTop + tileBottom) / 2f).roundToInt()

                Box(
                    modifier = Modifier
                        .offset { IntOffset(cx - with(density) { 46.dp.roundToPx() }, cy - with(density) { 18.dp.roundToPx() }) }
                        .width(92.dp)
                        .height(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Page $pageNum",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = breakBlue.copy(alpha = if (isDark) 0.20f else 0.14f),
                        maxLines = 1
                    )
                }
            }
        }

        // 3. Paper Width Guide Label near top of the first out-of-area paper-width edge (so width is unmistakable!)
        plan.paperEdgeCols.firstOrNull { it > plan.printMaxCol }?.let { edgeCol ->
            val gx = colRightX(edgeCol)
            if (gx > rowHeaderPx + 24f && gx < viewW - 12f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset((gx - with(density) { 30.dp.roundToPx() }).roundToInt(), (colHeaderPx + 4f).roundToInt()) }
                        .clip(RoundedCornerShape(6.dp))
                        .background(manualBlue.copy(alpha = 0.88f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${plan.paperShortLabel} W",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        // 4. Draggable VERTICAL Column Break Handles (move auto/manual column breaks left <-> right)
        plan.colBreakAfter.forEach { colAfter ->
            val bx = colRightX(colAfter)
            val topY = printTopY
            val botY = printBottomY
            if (bx > rowHeaderPx && bx < viewW && botY - topY > 24f) {
                val midY = (topY + botY) / 2f
                val isManual = plan.isManualColBreak(colAfter)
                var liveX by remember(colAfter) { mutableFloatStateOf(bx) }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (bx - with(density) { 16.dp.roundToPx() }).roundToInt(),
                                (midY - with(density) { 26.dp.roundToPx() }).roundToInt()
                            )
                        }
                        .size(width = 32.dp, height = 52.dp)
                        .testTag("drag_col_break_$colAfter")
                        .pointerInput(colAfter) {
                            detectDragGestures(
                                onDragStart = {
                                    liveX = liveColRightX(colAfter)
                                    activeDrag = ActiveBreakDrag.MoveColBreak(colAfter, colAfter, liveX)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    liveX = (liveX + dragAmount.x).coerceIn(rowHeaderPx, viewW)
                                    val snapped = liveSnapColAfter(
                                        liveX,
                                        minCol = latestPlan.printMinCol,
                                        maxCol = (latestPlan.printMaxCol - 1).coerceAtLeast(latestPlan.printMinCol)
                                    )
                                    activeDrag = ActiveBreakDrag.MoveColBreak(colAfter, snapped, liveX)
                                },
                                onDragEnd = {
                                    val cur = activeDrag as? ActiveBreakDrag.MoveColBreak
                                    if (cur != null && cur.targetColAfter != cur.oldColAfter) {
                                        latestOnMoveColBreak(cur.oldColAfter, cur.targetColAfter)
                                    }
                                    activeDrag = null
                                },
                                onDragCancel = { activeDrag = null }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 11.dp, height = 28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background((if (isManual) manualBlue else breakBlue).copy(alpha = 0.90f))
                            .border(1.dp, Color.White.copy(alpha = 0.92f), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("⋮", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 5. Draggable HORIZONTAL Row Break Handles (move auto/manual row breaks up <-> down)
        plan.rowBreakAfter.forEach { rowAfter ->
            val by = rowBottomY(rowAfter)
            val leftX = printLeftX
            val rightX = printRightX
            if (by > colHeaderPx && by < viewH && rightX - leftX > 24f) {
                val midX = (leftX + rightX) / 2f
                val isManual = plan.isManualRowBreak(rowAfter)
                var liveY by remember(rowAfter) { mutableFloatStateOf(by) }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (midX - with(density) { 26.dp.roundToPx() }).roundToInt(),
                                (by - with(density) { 16.dp.roundToPx() }).roundToInt()
                            )
                        }
                        .size(width = 52.dp, height = 32.dp)
                        .testTag("drag_row_break_$rowAfter")
                        .pointerInput(rowAfter) {
                            detectDragGestures(
                                onDragStart = {
                                    liveY = liveRowBottomY(rowAfter)
                                    activeDrag = ActiveBreakDrag.MoveRowBreak(rowAfter, rowAfter, liveY)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    liveY = (liveY + dragAmount.y).coerceIn(colHeaderPx, viewH)
                                    val snapped = liveSnapRowAfter(
                                        liveY,
                                        minRow = latestPlan.printMinRow,
                                        maxRow = (latestPlan.printMaxRow - 1).coerceAtLeast(latestPlan.printMinRow)
                                    )
                                    activeDrag = ActiveBreakDrag.MoveRowBreak(rowAfter, snapped, liveY)
                                },
                                onDragEnd = {
                                    val cur = activeDrag as? ActiveBreakDrag.MoveRowBreak
                                    if (cur != null && cur.targetRowAfter != cur.oldRowAfter) {
                                        latestOnMoveRowBreak(cur.oldRowAfter, cur.targetRowAfter)
                                    }
                                    activeDrag = null
                                },
                                onDragCancel = { activeDrag = null }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 28.dp, height = 11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background((if (isManual) manualBlue else breakBlue).copy(alpha = 0.90f))
                            .border(1.dp, Color.White.copy(alpha = 0.92f), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.DragHandle, contentDescription = "Drag row break", tint = Color.White, modifier = Modifier.size(11.dp))
                    }
                }
            }
        }

        // 6. Draggable Outer Print Area RIGHT Edge (resize page width inclusion live!)
        val rawRightX = colRightX(plan.printMaxCol)
        if (rawRightX > rowHeaderPx && rawRightX < viewW && printBottomY - printTopY > 28f) {
            val midY = (printTopY + printBottomY) / 2f
            var liveX by remember(plan.printMaxCol) { mutableFloatStateOf(rawRightX) }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (rawRightX - with(density) { 15.dp.roundToPx() }).roundToInt(),
                            (midY - with(density) { 24.dp.roundToPx() }).roundToInt()
                        )
                    }
                    .size(width = 30.dp, height = 48.dp)
                    .testTag("drag_print_area_right")
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                liveX = liveColRightX(latestPlan.printMaxCol)
                                activeDrag = ActiveBreakDrag.ResizePrintRight(latestPlan.printMaxCol, liveX)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                liveX = (liveX + dragAmount.x).coerceIn(rowHeaderPx, viewW)
                                val snapped = liveSnapColAfter(liveX, latestPlan.printMinCol, latestSheet.colCount - 1)
                                activeDrag = ActiveBreakDrag.ResizePrintRight(snapped, liveX)
                            },
                            onDragEnd = {
                                val cur = activeDrag as? ActiveBreakDrag.ResizePrintRight
                                if (cur != null) latestOnResizePrintArea(latestPlan.printMaxRow, cur.targetMaxCol)
                                activeDrag = null
                            },
                            onDragCancel = { activeDrag = null }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 8.dp, height = 26.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(manualBlue.copy(alpha = 0.90f))
                        .border(1.dp, Color.White, RoundedCornerShape(4.dp))
                )
            }
        }

        // 7. Draggable Outer Print Area BOTTOM Edge (resize page height inclusion live!)
        val rawBottomY = rowBottomY(plan.printMaxRow)
        if (rawBottomY > colHeaderPx && rawBottomY < viewH && printRightX - printLeftX > 28f) {
            val midX = (printLeftX + printRightX) / 2f
            var liveY by remember(plan.printMaxRow) { mutableFloatStateOf(rawBottomY) }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (midX - with(density) { 24.dp.roundToPx() }).roundToInt(),
                            (rawBottomY - with(density) { 15.dp.roundToPx() }).roundToInt()
                        )
                    }
                    .size(width = 48.dp, height = 30.dp)
                    .testTag("drag_print_area_bottom")
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                liveY = liveRowBottomY(latestPlan.printMaxRow)
                                activeDrag = ActiveBreakDrag.ResizePrintBottom(latestPlan.printMaxRow, liveY)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                liveY = (liveY + dragAmount.y).coerceIn(colHeaderPx, viewH)
                                val snapped = liveSnapRowAfter(liveY, latestPlan.printMinRow, effectiveRowCount - 1)
                                activeDrag = ActiveBreakDrag.ResizePrintBottom(snapped, liveY)
                            },
                            onDragEnd = {
                                val cur = activeDrag as? ActiveBreakDrag.ResizePrintBottom
                                if (cur != null) latestOnResizePrintArea(cur.targetMaxRow, latestPlan.printMaxCol)
                                activeDrag = null
                            },
                            onDragCancel = { activeDrag = null }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 26.dp, height = 8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(manualBlue.copy(alpha = 0.90f))
                        .border(1.dp, Color.White, RoundedCornerShape(4.dp))
                )
            }
        }

        // 8. Draggable Bottom-Right Print Area Corner Handle (resize BOTH width & height together!)
        if (rawRightX > rowHeaderPx && rawRightX < viewW && rawBottomY > colHeaderPx && rawBottomY < viewH) {
            var liveX by remember(plan.printMaxCol) { mutableFloatStateOf(rawRightX) }
            var liveY by remember(plan.printMaxRow) { mutableFloatStateOf(rawBottomY) }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (rawRightX - with(density) { 16.dp.roundToPx() }).roundToInt(),
                            (rawBottomY - with(density) { 16.dp.roundToPx() }).roundToInt()
                        )
                    }
                    .size(32.dp)
                    .testTag("drag_print_area_corner")
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                liveX = liveColRightX(latestPlan.printMaxCol)
                                liveY = liveRowBottomY(latestPlan.printMaxRow)
                                activeDrag = ActiveBreakDrag.ResizePrintCorner(
                                    latestPlan.printMaxRow, latestPlan.printMaxCol, liveX, liveY
                                )
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                liveX = (liveX + dragAmount.x).coerceIn(rowHeaderPx, viewW)
                                liveY = (liveY + dragAmount.y).coerceIn(colHeaderPx, viewH)
                                val sc = liveSnapColAfter(liveX, latestPlan.printMinCol, latestSheet.colCount - 1)
                                val sr = liveSnapRowAfter(liveY, latestPlan.printMinRow, effectiveRowCount - 1)
                                activeDrag = ActiveBreakDrag.ResizePrintCorner(sr, sc, liveX, liveY)
                            },
                            onDragEnd = {
                                val cur = activeDrag as? ActiveBreakDrag.ResizePrintCorner
                                if (cur != null) latestOnResizePrintArea(cur.targetMaxRow, cur.targetMaxCol)
                                activeDrag = null
                            },
                            onDragCancel = { activeDrag = null }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(manualBlue)
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.OpenInFull, contentDescription = "Resize print area", tint = Color.White, modifier = Modifier.size(9.dp))
                }
            }
        }

        // 9. Compact live drag tooltip chip floating at top-center while dragging any break line
        val dragLabel = when (val d = activeDrag) {
            is ActiveBreakDrag.MoveColBreak -> "Col Break → After Col ${SpreadsheetUtils.colIndexToName(d.targetColAfter)}"
            is ActiveBreakDrag.MoveRowBreak -> "Row Break → After Row ${d.targetRowAfter + 1}"
            is ActiveBreakDrag.ResizePrintRight -> "Print Width → Col ${SpreadsheetUtils.colIndexToName(d.targetMaxCol)}"
            is ActiveBreakDrag.ResizePrintBottom -> "Print Height → Row ${d.targetMaxRow + 1}"
            is ActiveBreakDrag.ResizePrintCorner -> {
                val tl = SpreadsheetUtils.toCellKey(plan.printMinRow, plan.printMinCol)
                val br = SpreadsheetUtils.toCellKey(d.targetMaxRow, d.targetMaxCol)
                "Print Area → $tl:$br"
            }
            null -> null
        }
        if (dragLabel != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = (colHeaderHeightDp + 6f).dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(manualBlue.copy(alpha = 0.94f))
                    .border(1.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = dragLabel,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFamily,
                    color = Color.White
                )
            }
        }

        // 10. Ultra-slim translucent Page Break quick controls (Setup / Reset) at top-right of canvas
        val hasOverrides = sheet.pageSetup.manualRowBreaks.isNotEmpty() ||
            sheet.pageSetup.manualColBreaks.isNotEmpty() ||
            sheet.pageSetup.printArea != null
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = (colHeaderHeightDp + 6f).dp, end = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface.copy(alpha = 0.94f))
                .border(0.8.dp, breakBlue.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenPageSetup)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("page_break_setup_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Default.Tune, contentDescription = "Page Setup & Margins", tint = breakBlue, modifier = Modifier.size(13.dp))
                Text(
                    text = "${plan.paperShortLabel} • ${plan.totalPages}pg",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = breakBlue
                )
            }
            if (hasOverrides) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onResetBreaksAndArea)
                        .testTag("page_break_reset_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset manual breaks", tint = OfficeTokens.DangerRed, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}
