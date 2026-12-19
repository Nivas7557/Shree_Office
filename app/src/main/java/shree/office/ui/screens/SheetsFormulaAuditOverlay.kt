package shree.office.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import shree.office.engine.FormulaEngine
import shree.office.engine.SpreadsheetUtils
import shree.office.model.Worksheet
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens

// Desktop-PC Excel Formula Auditing arrows overlay:
// Draws crisp Cyan arrows from Precedents -> Active Cell and Orange arrows from Active Cell -> Dependents
@Composable
fun SheetsFormulaAuditOverlay(
    sheet: Worksheet,
    activeKey: String,
    precedentKeys: Set<String>,
    dependentKeys: Set<String>,
    frozenRowList: List<Int>,
    bodyRowList: List<Int>,
    colWidthPxAt: (Int) -> Float,
    rowHeightPxAt: (Int) -> Float,
    rowHeaderPx: Float,
    hScroll: ScrollState,
    gridListState: LazyListState,
    modifier: Modifier = Modifier
) {
    if (precedentKeys.isEmpty() && dependentKeys.isEmpty()) return
    val density = LocalDensity.current
    val cyan = OfficeTokens.AccentCyan
    val orange = OfficeTokens.SlideOrange

    val hasFrozenCol0 = sheet.frozenCols > 0 && 0 !in sheet.hiddenCols
    val frozenCol0Px = if (hasFrozenCol0) colWidthPxAt(0) else 0f
    val startScrollCol = if (sheet.frozenCols > 0) 1 else 0

    val colLeftMap = remember(sheet.colCount, sheet.hiddenCols, sheet.colWidthsDp, colWidthPxAt(0), startScrollCol) {
        val map = mutableMapOf<Int, Float>()
        var acc = 0f
        for (c in startScrollCol until sheet.colCount) {
            if (c in sheet.hiddenCols) continue
            map[c] = acc
            acc += colWidthPxAt(c)
        }
        map
    }
    val frozenHeightPx = remember(frozenRowList, sheet.rowHeightsDp, sheet.cells, rowHeightPxAt(0)) {
        frozenRowList.sumOf { rowHeightPxAt(it).toDouble() }.toFloat()
    }
    val frozenTopMap = remember(frozenRowList, sheet.rowHeightsDp, sheet.cells, rowHeightPxAt(0)) {
        val map = mutableMapOf<Int, Float>()
        var acc = 0f
        frozenRowList.forEach { r -> map[r] = acc; acc += rowHeightPxAt(r) }
        map
    }
    val bodyTopMap = remember(bodyRowList, sheet.rowHeightsDp, sheet.cells, rowHeightPxAt(0)) {
        val map = mutableMapOf<Int, Float>()
        var acc = 0f
        bodyRowList.forEach { r -> map[r] = acc; acc += rowHeightPxAt(r) }
        map
    }

    val bodyScrollPx by remember {
        derivedStateOf {
            val firstIdx = gridListState.firstVisibleItemIndex
            val firstRow = bodyRowList.getOrNull(firstIdx)
            (if (firstRow != null) bodyTopMap[firstRow] ?: 0f else 0f) + gridListState.firstVisibleItemScrollOffset
        }
    }
    val hScrollPx by remember { derivedStateOf { hScroll.value.toFloat() } }

    fun cellCenter(key: String): Offset? {
        val (r, c) = SpreadsheetUtils.parseCellKey(key) ?: return null
        if (c in sheet.hiddenCols || r in sheet.hiddenRows) return null
        val cw = colWidthPxAt(c)
        val cx = if (hasFrozenCol0 && c == 0) {
            rowHeaderPx + cw / 2f
        } else {
            val rel = colLeftMap[c] ?: return null
            rowHeaderPx + frozenCol0Px + rel - hScrollPx + cw / 2f
        }
        val rh = rowHeightPxAt(r)
        val cy = frozenTopMap[r]?.let { it + rh / 2f }
            ?: bodyTopMap[r]?.let { frozenHeightPx + it - bodyScrollPx + rh / 2f }
            ?: return null
        return Offset(cx, cy)
    }

    val strokePx = with(density) { 1.8.dp.toPx() }
    val arrowLen = with(density) { 7.5.dp.toPx() }
    val dotRadius = with(density) { 3.2.dp.toPx() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val anchor = cellCenter(activeKey) ?: return@Canvas

        fun drawArrow(from: Offset, to: Offset, color: Color) {
            val dx = to.x - from.x
            val dy = to.y - from.y
            val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (dist < 6f) return
            val angle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
            val endX = to.x - cos(angle) * (dotRadius + 2f)
            val endY = to.y - sin(angle) * (dotRadius + 2f)
            drawLine(color = color.copy(alpha = 0.88f), start = from, end = Offset(endX, endY), strokeWidth = strokePx, cap = StrokeCap.Round)
            drawCircle(color = color, radius = dotRadius, center = from)
            val spread = 0.48f
            val path = Path().apply {
                moveTo(endX, endY)
                lineTo(endX - arrowLen * cos(angle - spread), endY - arrowLen * sin(angle - spread))
                lineTo(endX - arrowLen * cos(angle + spread), endY - arrowLen * sin(angle + spread))
                close()
            }
            drawPath(path, color = color)
        }

        precedentKeys.forEach { pKey ->
            cellCenter(pKey)?.let { from -> drawArrow(from, anchor, cyan) }
        }
        dependentKeys.forEach { dKey ->
            cellCenter(dKey)?.let { to -> drawArrow(anchor, to, orange) }
        }
    }
}

// Interactive Excel Formula Error Checker Dialog listing every error cell across the workbook with tap-to-jump
@Composable
fun SheetErrorCheckerDialog(
    errors: List<FormulaEngine.FormulaErrorEntry>,
    onJumpToError: (FormulaEngine.FormulaErrorEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (errors.isEmpty()) Icons.Default.CheckCircle else Icons.Default.BugReport,
                    contentDescription = null,
                    tint = if (errors.isEmpty()) OfficeTokens.SheetGreen else OfficeTokens.DangerRed
                )
                Text(
                    text = if (errors.isEmpty()) "Error Check Passed" else "Formula Errors (${errors.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            if (errors.isEmpty()) {
                Text(
                    "Zero formula errors (#DIV/0!, #REF!, #VALUE!, #NAME?, #SPILL!, #N/A, #CYCLE!) found across all sheets.",
                    fontSize = 13.sp,
                    color = colors.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(errors, key = { "${it.sheetIndex}_${it.cellKey}" }) { err ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(OfficeTokens.DangerRed.copy(alpha = 0.08f))
                                .border(0.8.dp, OfficeTokens.DangerRed.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .clickable { onJumpToError(err); onDismiss() }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("error_check_item_${err.cellKey}"),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${err.sheetName} • ${err.cellKey}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    err.errorCode,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = OfficeTokens.DangerRed
                                )
                            }
                            if (err.rawFormula.isNotBlank()) {
                                Text(
                                    err.rawFormula,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Text(err.hint, fontSize = 10.5.sp, color = colors.onSurfaceVariant.copy(alpha = 0.85f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
