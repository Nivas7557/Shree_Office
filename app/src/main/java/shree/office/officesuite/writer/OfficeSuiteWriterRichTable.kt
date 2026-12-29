package shree.office.officesuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlock
import shree.office.model.DocTableCell
import shree.office.model.HorizontalAlign
import shree.office.model.VerticalAlign
import kotlin.math.roundToInt

private data class TableBorderSpec(val color: Color, val widthDp: Float)

private data class PlacedCellEntry(
    val rIdx: Int,
    val cIdx: Int,
    val colSpan: Int,
    val rowSpan: Int,
    val cell: DocTableCell,
    val gridCol: Int = cIdx
)

private fun parseCellBorderSpec(encoded: String, fallbackColor: Color, fallbackWidthDp: Float): TableBorderSpec? {
    val raw = encoded.trim()
    if (raw.equals("none", ignoreCase = true)) return null
    if (raw.isEmpty()) return null
    val parts = raw.split('|')
    val col = hexToColor(parts[0]) ?: fallbackColor
    val w = parts.getOrNull(1)?.toFloatOrNull()?.coerceIn(0.35f, 4f) ?: fallbackWidthDp.coerceIn(0.35f, 4f)
    return TableBorderSpec(col, w)
}

private fun buildTableCellAnnotatedString(
    cell: DocTableCell,
    baseColor: Color,
    defaultFont: FontFamily,
    searchQuery: String
): AnnotatedString = buildAnnotatedString {
    val text = cell.text
    append(text)
    cell.inlineSpans.forEach { sp ->
        val s = sp.start.coerceIn(0, text.length)
        val e = sp.end.coerceIn(s, text.length)
        if (e > s) {
            val decos = mutableListOf<TextDecoration>()
            if (sp.underline == true) decos.add(TextDecoration.Underline)
            if (sp.strikethrough == true) decos.add(TextDecoration.LineThrough)
            addStyle(
                SpanStyle(
                    fontWeight = when (sp.bold) { true -> FontWeight.Bold; false -> FontWeight.Normal; null -> null },
                    fontStyle = when (sp.italic) { true -> FontStyle.Italic; false -> FontStyle.Normal; null -> null },
                    textDecoration = if (decos.isNotEmpty()) TextDecoration.combine(decos) else null,
                    color = sp.textColorHex?.let { hexToColor(it) } ?: baseColor,
                    background = sp.highlightColorHex?.let { hexToColor(it) } ?: Color.Transparent,
                    fontSize = sp.fontSizeSp?.sp ?: TextUnit.Unspecified,
                    fontFamily = sp.fontFamily?.let { wsComposeFontFamily(it) } ?: defaultFont,
                    baselineShift = when {
                        sp.superscript == true -> BaselineShift.Superscript
                        sp.subscript == true -> BaselineShift.Subscript
                        else -> null
                    }
                ),
                s,
                e
            )
        }
    }
    if (searchQuery.isNotBlank()) {
        var idx = text.indexOf(searchQuery, ignoreCase = true)
        while (idx >= 0) {
            addStyle(
                SpanStyle(background = Color(0xFFFEF08A), color = Color(0xFF111827)),
                idx,
                (idx + searchQuery.length).coerceAtMost(text.length)
            )
            idx = text.indexOf(searchQuery, idx + searchQuery.length, ignoreCase = true)
        }
    }
}

@Composable
internal fun WsDocTableBlock(
    block: DocBlock,
    blockIndex: Int,
    fontFam: FontFamily,
    layout: WsPaperPageLayoutMetrics,
    spBefore: Dp,
    spAfter: Dp,
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier
) {
    val isSelected = blockIndex == uiState.safeActiveBlockIndex
    Column(modifier = modifier) {
        if (isSelected && !uiState.doc.isReadOnly && !uiState.doc.hasLoadError) {
            WsTableContextualToolsBar(block, blockIndex, uiState)
        }
        if (block.tableCells.isNotEmpty()) {
        WsRichMergedTableBlock(
            block = block,
            blockIndex = blockIndex,
            defaultFont = fontFam,
            layout = layout,
            spBefore = spBefore,
            spAfter = spAfter,
            uiState = uiState,
            modifier = modifier
        )
    } else {
        WsPlainTableBlock(
            block = block,
            blockIndex = blockIndex,
            fontFam = fontFam,
            layout = layout,
            spBefore = spBefore,
            spAfter = spAfter,
            uiState = uiState,
            modifier = modifier
        )
    }
    }
}

// English: Contextual desktop table tools bar for inserting/deleting rows & columns, styling, and deleting tables
@Composable
private fun WsTableContextualToolsBar(
    block: DocBlock,
    blockIndex: Int,
    uiState: DocsEditorUiState
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .shadow(2.dp, RoundedCornerShape(6.dp))
            .background(p.elevatedBg, RoundedCornerShape(6.dp))
            .border(0.5.dp, p.divider, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Table Tools Title Badge
        Row(
            modifier = Modifier
                .background(p.writerBlue.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Table Tools",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = p.writerBlue
            )
        }

        Box(Modifier.width(1.dp).height(16.dp).background(p.divider))

        WsTableQuickActionChip("+ Row ↑") {
            uiState.onMutateTable(blockIndex, "INSERT_ROW_ABOVE", 0, 0)
        }
        WsTableQuickActionChip("+ Row ↓") {
            uiState.onMutateTable(blockIndex, "INSERT_ROW_BELOW", 0, 0)
        }
        WsTableQuickActionChip("+ Col ←") {
            uiState.onMutateTable(blockIndex, "INSERT_COL_LEFT", 0, 0)
        }
        WsTableQuickActionChip("+ Col →") {
            uiState.onMutateTable(blockIndex, "INSERT_COL_RIGHT", 0, 0)
        }

        Box(Modifier.width(1.dp).height(16.dp).background(p.divider))

        WsTableQuickActionChip("− Row", isDestructive = true) {
            uiState.onMutateTable(blockIndex, "DELETE_ROW", 0, 0)
        }
        WsTableQuickActionChip("− Col", isDestructive = true) {
            uiState.onMutateTable(blockIndex, "DELETE_COL", 0, 0)
        }

        Box(Modifier.width(1.dp).height(16.dp).background(p.divider))

        WsTableToggleChip(
            label = "Header Row",
            active = block.tableHeaderStyled
        ) {
            uiState.onMutateTable(blockIndex, "TOGGLE_HEADER", 0, 0)
        }
        WsTableToggleChip(
            label = "Banded Rows",
            active = block.tableBandedRows
        ) {
            uiState.onMutateTable(blockIndex, "TOGGLE_BANDED", 0, 0)
        }

        Box(Modifier.width(1.dp).height(16.dp).background(p.divider))

        WsTableQuickActionChip("🗑 Delete Table", isDestructive = true) {
            uiState.onMutateTable(blockIndex, "DELETE_TABLE", 0, 0)
        }
    }
}

// English: Sleek compact action chip button for table operations
@Composable
private fun WsTableQuickActionChip(
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    val tint = if (isDestructive) Color(0xFFDC2626) else p.textPrimary
    val bg = if (isDestructive) Color(0xFFDC2626).copy(alpha = 0.08f) else p.inputBg
    val borderCol = if (isDestructive) Color(0xFFDC2626).copy(alpha = 0.35f) else p.inputBorder
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.5.dp, borderCol, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}

// English: Toggle chip for header and banded row states in Word tables
@Composable
private fun WsTableToggleChip(
    label: String,
    active: Boolean,
    onToggle: () -> Unit
) {
    val p = LocalWsPalette.current
    val bg = if (active) p.writerBlue.copy(alpha = 0.15f) else p.inputBg
    val borderCol = if (active) p.writerBlue else p.inputBorder
    val textCol = if (active) p.writerBlue else p.textPrimary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.5.dp, borderCol, RoundedCornerShape(4.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (active) {
                Text("✓", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = textCol)
            }
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = textCol
            )
        }
    }
}

// High-fidelity OOXML table renderer supporting proportional gridCol widths, gridSpan, vMerge rowSpan,
// per-side borders, cell fills, vertical/horizontal alignment, and rich inline runs.
@Composable
private fun WsRichMergedTableBlock(
    block: DocBlock,
    blockIndex: Int,
    defaultFont: FontFamily,
    layout: WsPaperPageLayoutMetrics,
    spBefore: Dp,
    spAfter: Dp,
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val isSelected = blockIndex == uiState.safeActiveBlockIndex
    val isReadOnly = uiState.doc.isReadOnly || uiState.doc.hasLoadError
    val scale = layout.scale
    val rows = block.tableCells
    val rowCount = rows.size
    val colCount = maxOf(
        block.tableColWidthsPct.size,
        rows.maxOfOrNull { row -> row.sumOf { it.colSpan.coerceAtLeast(1) } } ?: 1
    ).coerceAtLeast(1)

    val fallbackBorderColor = hexToColor(block.tableBorderColorHex) ?: layout.paperMuted.copy(alpha = 0.55f)
    val fallbackBorderWidth = block.tableBorderWidthDp.coerceIn(0.35f, 3f)
    val widthFraction = (block.tableWidthPct / 100f).coerceIn(0.25f, 1f)
    val outerAlignment = when (block.tableAlign) {
        HorizontalAlign.CENTER -> Alignment.Center
        HorizontalAlign.RIGHT -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    val padH = (block.tableCellPadH * scale).coerceAtLeast(2f).dp
    val padV = (block.tableCellPadV * scale).coerceAtLeast(2f).dp

    var editingKey by remember(block.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    if (!isSelected) editingKey = null

    val placedCells = remember(rows, colCount) {
        buildList {
            rows.forEachIndexed { rIdx, row ->
                var gridCol = 0
                row.forEachIndexed { rawColIdx, cell ->
                    val span = cell.colSpan.coerceIn(1, (colCount - gridCol).coerceAtLeast(1))
                    if (!cell.isMergedContinuation) {
                        add(
                            PlacedCellEntry(
                                rIdx = rIdx,
                                cIdx = rawColIdx,
                                colSpan = span,
                                rowSpan = cell.rowSpan.coerceIn(1, (rowCount - rIdx).coerceAtLeast(1)),
                                cell = cell,
                                gridCol = gridCol
                            )
                        )
                    }
                    gridCol += span
                }
            }
        }
    }

    val colWeights = remember(block.tableColWidthsPct, colCount) {
        val raw = if (block.tableColWidthsPct.size == colCount) {
            block.tableColWidthsPct.map { it.coerceAtLeast(0.01f) }
        } else {
            List(colCount) { 1f }
        }
        val total = raw.sum().coerceAtLeast(0.01f)
        raw.map { it / total }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = spBefore, bottom = spAfter),
        contentAlignment = outerAlignment
    ) {
        SubcomposeLayout(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .then(
                    if (isSelected && !isReadOnly) {
                        Modifier.border(1.1.dp, p.writerBlue.copy(alpha = 0.7f))
                    } else Modifier
                )
        ) { constraints ->
            val totalW = constraints.maxWidth.coerceAtLeast(colCount * 16)
            val colX = IntArray(colCount)
            val colW = IntArray(colCount)
            var cursorX = 0
            for (c in 0 until colCount) {
                colX[c] = cursorX
                val w = if (c == colCount - 1) {
                    (totalW - cursorX).coerceAtLeast(8)
                } else {
                    (totalW * colWeights[c]).roundToInt().coerceAtLeast(8)
                }
                colW[c] = w
                cursorX += w
            }

            // Subcompose and measure each visible cell against its exact spanned pixel width
            val cellMeasurables = subcompose("cells") {
                placedCells.forEach { entry ->
                    val cell = entry.cell
                    val cellFam = if (cell.fontFamily.isNotBlank()) wsComposeFontFamily(cell.fontFamily) else defaultFont
                    val cellSp = ((if (cell.fontSizeSp > 0f) cell.fontSizeSp else 10f) * 0.82f * scale).coerceAtLeast(6.5f)
                    val cellInk = hexToColor(cell.textColorHex) ?: layout.paperInk
                    val cellAlign = when (cell.align) {
                        HorizontalAlign.CENTER -> TextAlign.Center
                        HorizontalAlign.RIGHT -> TextAlign.End
                        HorizontalAlign.JUSTIFY -> TextAlign.Justify
                        HorizontalAlign.LEFT -> TextAlign.Start
                    }
                    val cellDeco = if (cell.underline) TextDecoration.Underline else TextDecoration.None
                    val isEditingThis = isSelected && !isReadOnly && editingKey == (entry.rIdx to entry.cIdx)

                    Box(
                        modifier = Modifier
                            .clickable(enabled = !isReadOnly) {
                                uiState.onSelectBlock(blockIndex)
                                if (isSelected) {
                                    editingKey = entry.rIdx to entry.cIdx
                                }
                            }
                            .padding(horizontal = padH, vertical = padV)
                    ) {
                        if (isEditingThis) {
                            BasicTextField(
                                value = cell.text,
                                onValueChange = { uiState.onUpdateTableCell(blockIndex, entry.rIdx, entry.cIdx, it) },
                                textStyle = TextStyle(
                                    fontFamily = cellFam,
                                    fontSize = cellSp.sp,
                                    lineHeight = (cellSp * 1.24f).sp,
                                    fontWeight = if (cell.bold) FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (cell.italic) FontStyle.Italic else FontStyle.Normal,
                                    textDecoration = cellDeco,
                                    textAlign = cellAlign,
                                    color = cellInk
                                ),
                                cursorBrush = SolidColor(p.writerBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            val annotated = remember(cell, cellInk, cellFam, uiState.searchQuery) {
                                buildTableCellAnnotatedString(cell, cellInk, cellFam, uiState.searchQuery)
                            }
                            Text(
                                text = annotated,
                                style = TextStyle(
                                    fontFamily = cellFam,
                                    fontSize = cellSp.sp,
                                    lineHeight = (cellSp * 1.24f).sp,
                                    fontWeight = if (cell.bold) FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (cell.italic) FontStyle.Italic else FontStyle.Normal,
                                    textDecoration = cellDeco,
                                    textAlign = cellAlign,
                                    color = cellInk
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            val placeables = placedCells.mapIndexed { idx, entry ->
                var spanW = 0
                for (c in entry.gridCol until (entry.gridCol + entry.colSpan).coerceAtMost(colCount)) {
                    spanW += colW[c]
                }
                val safeSpanW = spanW.coerceIn(0, 65_535)
                cellMeasurables[idx].measure(
                    Constraints(
                        minWidth = safeSpanW,
                        maxWidth = safeSpanW,
                        minHeight = 0,
                        maxHeight = Constraints.Infinity
                    )
                )
            }

            // Two-pass row height calculation so rowSpan > 1 cells never clip or inflate unrelated rows
            val minRowPx = (padV.toPx() * 2f + 10.dp.toPx()).roundToInt()
            val rowH = IntArray(rowCount) { minRowPx }
            placedCells.forEachIndexed { idx, entry ->
                if (entry.rowSpan == 1) {
                    val h = placeables[idx].height
                    if (h > rowH[entry.rIdx]) rowH[entry.rIdx] = h
                }
            }
            placedCells.forEachIndexed { idx, entry ->
                if (entry.rowSpan > 1) {
                    val endR = (entry.rIdx + entry.rowSpan).coerceAtMost(rowCount)
                    var curSum = 0
                    for (r in entry.rIdx until endR) curSum += rowH[r]
                    val need = placeables[idx].height
                    if (need > curSum && endR > entry.rIdx) {
                        rowH[endR - 1] += (need - curSum)
                    }
                }
            }

            val rowY = IntArray(rowCount)
            var cursorY = 0
            for (r in 0 until rowCount) {
                rowY[r] = cursorY
                cursorY += rowH[r]
            }
            val totalH = cursorY.coerceAtLeast(minRowPx)

            // Draw full cell backgrounds and exact per-side borders on a single Canvas beneath cell text
            val chromePlaceable = subcompose("chrome") {
                Canvas(modifier = Modifier) {
                    placedCells.forEach { entry ->
                        val x = colX[entry.gridCol].toFloat()
                        val y = rowY[entry.rIdx].toFloat()
                        var w = 0f
                        for (c in entry.gridCol until (entry.gridCol + entry.colSpan).coerceAtMost(colCount)) w += colW[c]
                        var h = 0f
                        for (r in entry.rIdx until (entry.rIdx + entry.rowSpan).coerceAtMost(rowCount)) h += rowH[r]

                        val fill = hexToColor(entry.cell.bgColorHex)
                        if (fill != null && fill != Color.Transparent) {
                            drawRect(color = fill, topLeft = Offset(x, y), size = Size(w, h))
                        }

                        val bTop = parseCellBorderSpec(entry.cell.borderTop, fallbackBorderColor, fallbackBorderWidth)
                        val bBot = parseCellBorderSpec(entry.cell.borderBottom, fallbackBorderColor, fallbackBorderWidth)
                        val bLeft = parseCellBorderSpec(entry.cell.borderLeft, fallbackBorderColor, fallbackBorderWidth)
                        val bRight = parseCellBorderSpec(entry.cell.borderRight, fallbackBorderColor, fallbackBorderWidth)

                        bTop?.let {
                            val sw = (it.widthDp * scale).dp.toPx().coerceAtLeast(0.75f)
                            drawLine(it.color, Offset(x, y + sw / 2f), Offset(x + w, y + sw / 2f), strokeWidth = sw)
                        }
                        bBot?.let {
                            val sw = (it.widthDp * scale).dp.toPx().coerceAtLeast(0.75f)
                            drawLine(it.color, Offset(x, y + h - sw / 2f), Offset(x + w, y + h - sw / 2f), strokeWidth = sw)
                        }
                        bLeft?.let {
                            val sw = (it.widthDp * scale).dp.toPx().coerceAtLeast(0.75f)
                            drawLine(it.color, Offset(x + sw / 2f, y), Offset(x + sw / 2f, y + h), strokeWidth = sw)
                        }
                        bRight?.let {
                            val sw = (it.widthDp * scale).dp.toPx().coerceAtLeast(0.75f)
                            drawLine(it.color, Offset(x + w - sw / 2f, y), Offset(x + w - sw / 2f, y + h), strokeWidth = sw)
                        }
                    }
                }
            }.first().measure(Constraints.fixed(totalW, totalH))

            layout(totalW, totalH) {
                chromePlaceable.placeRelative(0, 0)
                placedCells.forEachIndexed { idx, entry ->
                    val pCell = placeables[idx]
                    val x = colX[entry.gridCol]
                    val y = rowY[entry.rIdx]
                    var cellH = 0
                    for (r in entry.rIdx until (entry.rIdx + entry.rowSpan).coerceAtMost(rowCount)) cellH += rowH[r]
                    val vOffset = when (entry.cell.vAlign) {
                        VerticalAlign.MIDDLE -> ((cellH - pCell.height) / 2).coerceAtLeast(0)
                        VerticalAlign.BOTTOM -> (cellH - pCell.height).coerceAtLeast(0)
                        VerticalAlign.TOP -> 0
                    }
                    pCell.placeRelative(x, y + vOffset)
                }
            }
        }
    }
}

@Composable
private fun WsPlainTableBlock(
    block: DocBlock,
    blockIndex: Int,
    fontFam: FontFamily,
    layout: WsPaperPageLayoutMetrics,
    spBefore: Dp,
    spAfter: Dp,
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val isSelected = blockIndex == uiState.safeActiveBlockIndex
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = spBefore, bottom = spAfter)
            .border(
                if (isSelected) 1.2.dp else 0.7.dp,
                if (isSelected) p.writerBlue else layout.paperMuted.copy(alpha = 0.55f)
            )
            .clickable { uiState.onSelectBlock(blockIndex) }
    ) {
        block.tableRows.forEachIndexed { rIdx, row ->
            val isHdr = rIdx == 0 && block.tableHeaderStyled
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        when {
                            isHdr -> Color(0xFF1F4E79).copy(alpha = 0.12f)
                            block.tableBandedRows && rIdx % 2 == 0 -> Color(0xFFF8FAFC)
                            else -> Color.Transparent
                        }
                    )
            ) {
                row.forEachIndexed { cIdx, cellVal ->
                    BasicTextField(
                        value = cellVal,
                        readOnly = uiState.doc.isReadOnly || uiState.doc.hasLoadError,
                        onValueChange = { uiState.onUpdateTableCell(blockIndex, rIdx, cIdx, it) },
                        textStyle = TextStyle(
                            fontFamily = fontFam,
                            fontSize = (9.5f * layout.scale).coerceAtLeast(7.5f).sp,
                            fontWeight = if (isHdr) FontWeight.Bold else FontWeight.Normal,
                            color = layout.paperInk
                        ),
                        cursorBrush = SolidColor(p.writerBlue),
                        modifier = Modifier
                            .weight(1f)
                            .border(0.45.dp, layout.paperMuted.copy(alpha = 0.45f))
                            .padding(
                                horizontal = (4f * layout.scale).coerceAtLeast(3f).dp,
                                vertical = (4f * layout.scale).coerceAtLeast(3f).dp
                            )
                    )
                }
            }
        }
    }
}
