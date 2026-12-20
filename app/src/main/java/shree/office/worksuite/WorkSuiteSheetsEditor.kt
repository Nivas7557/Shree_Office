package shree.office.worksuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt

// Exact Formula Bar synced to Glossy/Light/Dark theme with live editing sync
@Composable
fun WsFormulaBar(
    cellAddress: String,
    formulaText: String,
    onFormulaChange: (String) -> Unit,
    onCommit: () -> Unit,
    onCancel: () -> Unit,
    onInsertFx: () -> Unit,
    onJumpToCell: ((String) -> Unit)? = null
) {
    val p = LocalWsPalette.current
    var showJumpDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.surfaceBg)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Clickable Name Box (tap to jump to any cell address like G25)
        Row(
            modifier = Modifier
                .width(74.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(p.inputBg)
                .border(0.8.dp, p.inputBorder, RoundedCornerShape(6.dp))
                .clickable { if (onJumpToCell != null) showJumpDialog = true }
                .padding(horizontal = 8.dp)
                .testTag("ws_name_box"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(cellAddress, fontSize = 12.sp, color = p.textPrimary, fontWeight = FontWeight.Medium)
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(14.dp))
        }

        Box(
            Modifier.size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onCancel),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = p.textMuted, modifier = Modifier.size(15.dp))
        }
        Box(
            Modifier.size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onCommit),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Check, contentDescription = "Enter", tint = p.sheetsGreen, modifier = Modifier.size(15.dp))
        }
        Box(
            Modifier.size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onInsertFx),
            contentAlignment = Alignment.Center
        ) {
            Text("fx", fontSize = 13.sp, fontStyle = FontStyle.Italic, fontFamily = FontFamily.Serif, color = p.textSecondary)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(p.inputBg)
                .border(0.8.dp, p.inputBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = formulaText,
                onValueChange = onFormulaChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 12.5.sp, color = p.textPrimary),
                cursorBrush = SolidColor(p.sheetsGreen),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onCommit() }),
                modifier = Modifier.fillMaxWidth().testTag("ws_formula_input")
            )
        }
    }
    HorizontalDivider(thickness = 0.75.dp, color = p.divider)

    if (showJumpDialog && onJumpToCell != null) {
        var addr by remember { mutableStateOf(cellAddress) }
        Dialog(onDismissRequest = { showJumpDialog = false }) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.elevatedBg)
                    .border(0.8.dp, p.divider, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Go To Cell", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = p.textPrimary)
                OutlinedTextField(
                    value = addr,
                    onValueChange = { addr = it.uppercase() },
                    singleLine = true,
                    placeholder = { Text("e.g., D12") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = { showJumpDialog = false }) { Text("Cancel", color = p.textPrimary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onJumpToCell(addr.trim())
                            showJumpDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)
                    ) { Text("Go") }
                }
            }
        }
    }
}

// Fully Dynamic Spreadsheet Grid:
// - Live preview inside active cell while typing in Formula Bar
// - Single-tap cell selects & commits previous edit
// - Double-tap cell opens inline editor right inside the cell with auto-focus keyboard
// - Long-press cell opens Cell Context Menu (Cut/Copy/Paste/Clear/Insert/Delete/Bold/Wrap)
// - Row header tap selects whole row; long-press opens Row Context Menu (Insert/Delete/Clear/Height)
// - Col header tap selects whole col; long-press opens Col Context Menu (Insert/Delete/Clear/Sort/Width/AutoFit)
// - Corner triangle tap selects all
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WsSheetsGrid(
    sheet: WsSheetData,
    selectedRow: Int,
    selectedCol: Int,
    selectedFullRow: Int?,
    selectedFullCol: Int?,
    selectAll: Boolean,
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
    onSelectRow: (Int) -> Unit,
    onSelectCol: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onCellAction: (action: String, row: Int, col: Int) -> Unit,
    onRowAction: (action: String, row: Int) -> Unit,
    onColAction: (action: String, col: Int) -> Unit,
    onAddInkStroke: (WsInkStroke) -> Unit,
    onEraseNear: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val scale = (zoomPercent / 100f).coerceIn(0.6f, 1.8f)
    val defaultRowH = 24f
    val defaultColW = 74f
    val rowHeaderWidthDp = (36f * scale).dp
    val colHeaderHeightDp = (24f * scale).dp
    val numRows = 45
    val numCols = 16

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val livePoints = remember { mutableStateListOf<Offset>() }

    var contextCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var contextRow by remember { mutableStateOf<Int?>(null) }
    var contextCol by remember { mutableStateOf<Int?>(null) }

    val inlineFocus = remember { FocusRequester() }
    LaunchedEffect(isInlineEditing, selectedRow, selectedCol) {
        if (isInlineEditing) {
            try { inlineFocus.requestFocus() } catch (_: Exception) {}
        }
    }

    Box(modifier = modifier.background(p.gridBg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Column Header Row
            if (sheet.showHeadings) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(colHeaderHeightDp)
                        .background(p.gridHeaderBg)
                ) {
                    // Select-All Corner Box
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
                            drawPath(tri, color = if (selectAll) p.sheetsGreen else p.strongDivider)
                        }
                    }

                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                        for (c in 0 until numCols) {
                            val colW = ((sheet.colWidthsDp[c] ?: defaultColW) * scale).dp
                            val isSelectedCol = c == selectedCol || c == selectedFullCol || selectAll
                            Box(contentAlignment = Alignment.BottomCenter) {
                                Box(
                                    modifier = Modifier
                                        .width(colW)
                                        .height(colHeaderHeightDp)
                                        .background(if (isSelectedCol) p.gridHeaderSelectedBg else p.gridHeaderBg)
                                        .border(0.5.dp, p.gridLine)
                                        .combinedClickable(
                                            onClick = { onSelectCol(c) },
                                            onLongClick = {
                                                onSelectCol(c)
                                                contextCol = c
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = wsColLetter(c),
                                        fontSize = (11f * scale).sp,
                                        fontWeight = if (isSelectedCol) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelectedCol) p.sheetsGreen else p.textSecondary
                                    )
                                }
                                DropdownMenu(
                                    expanded = contextCol == c,
                                    onDismissRequest = { contextCol = null },
                                    containerColor = p.elevatedBg
                                ) {
                                    WsMenuItem("Insert Column Left", { onColAction("INSERT_LEFT", c); contextCol = null })
                                    WsMenuItem("Insert Column Right", { onColAction("INSERT_RIGHT", c); contextCol = null })
                                    WsMenuItem("Delete Column", { onColAction("DELETE", c); contextCol = null })
                                    WsMenuItem("Clear Column", { onColAction("CLEAR", c); contextCol = null })
                                    HorizontalDivider(color = p.divider)
                                    WsMenuItem("Sort A → Z", { onColAction("SORT_ASC", c); contextCol = null })
                                    WsMenuItem("Sort Z → A", { onColAction("SORT_DESC", c); contextCol = null })
                                    HorizontalDivider(color = p.divider)
                                    WsMenuItem("Wider (+20dp)", { onColAction("WIDER", c); contextCol = null })
                                    WsMenuItem("Narrower (-20dp)", { onColAction("NARROWER", c); contextCol = null })
                                    WsMenuItem("AutoFit Column", { onColAction("AUTOFIT", c); contextCol = null })
                                }
                            }
                        }
                    }
                }
            }

            // Scrollable Grid Rows
            Row(modifier = Modifier.weight(1f).verticalScroll(vScroll)) {
                if (sheet.showHeadings) {
                    Column(modifier = Modifier.width(rowHeaderWidthDp)) {
                        for (r in 0 until numRows) {
                            val rowH = ((sheet.rowHeightsDp[r] ?: defaultRowH) * scale).dp
                            val isSelectedRow = r == selectedRow || r == selectedFullRow || selectAll
                            Box(contentAlignment = Alignment.CenterEnd) {
                                Box(
                                    modifier = Modifier
                                        .width(rowHeaderWidthDp)
                                        .height(rowH)
                                        .background(if (isSelectedRow) p.gridHeaderSelectedBg else p.gridHeaderBg)
                                        .border(0.5.dp, p.gridLine)
                                        .combinedClickable(
                                            onClick = { onSelectRow(r) },
                                            onLongClick = {
                                                onSelectRow(r)
                                                contextRow = r
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${r + 1}",
                                        fontSize = (10.5f * scale).sp,
                                        fontWeight = if (isSelectedRow) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelectedRow) p.sheetsGreen else p.textSecondary
                                    )
                                }
                                DropdownMenu(
                                    expanded = contextRow == r,
                                    onDismissRequest = { contextRow = null },
                                    containerColor = p.elevatedBg
                                ) {
                                    WsMenuItem("Insert Row Above", { onRowAction("INSERT_ABOVE", r); contextRow = null })
                                    WsMenuItem("Insert Row Below", { onRowAction("INSERT_BELOW", r); contextRow = null })
                                    WsMenuItem("Delete Row", { onRowAction("DELETE", r); contextRow = null })
                                    WsMenuItem("Clear Row", { onRowAction("CLEAR", r); contextRow = null })
                                    HorizontalDivider(color = p.divider)
                                    WsMenuItem("Row Taller (+8dp)", { onRowAction("TALLER", r); contextRow = null })
                                    WsMenuItem("Row Shorter (-8dp)", { onRowAction("SHORTER", r); contextRow = null })
                                }
                            }
                        }
                    }
                }

                Column(modifier = Modifier.horizontalScroll(hScroll)) {
                    for (r in 0 until numRows) {
                        val rowH = ((sheet.rowHeightsDp[r] ?: defaultRowH) * scale).dp
                        Row {
                            for (c in 0 until numCols) {
                                val colW = ((sheet.colWidthsDp[c] ?: defaultColW) * scale).dp
                                val key = wsCellKey(r, c)
                                val raw = sheet.cells[key].orEmpty()
                                val style = sheet.styles[key]
                                val isSelected = r == selectedRow && c == selectedCol
                                val inHighlightRange = selectAll || selectedFullRow == r || selectedFullCol == c
                                // Show LIVE text inside active cell while user types in Formula Bar!
                                val effectiveRaw = if (isSelected) liveFormulaText else raw
                                val display = remember(effectiveRaw, style, showFormulas, sheet.cells, isSelected) {
                                    if (isSelected && !effectiveRaw.startsWith("=")) effectiveRaw
                                    else wsFormatDisplayValue(effectiveRaw, style, showFormulas, sheet.cells)
                                }
                                val isPageBreakEdge = viewMode == WsSheetViewMode.PAGE_BREAK && ((r + 1) % 24 == 0 || (c + 1) % 6 == 0)
                                val cellBg = style?.fillColor
                                    ?: if (inHighlightRange && !isSelected) p.selectionTint else p.gridBg

                                val hAlign = when (style?.hAlign) {
                                    WsHAlign.CENTER -> TextAlign.Center
                                    WsHAlign.RIGHT -> TextAlign.End
                                    else -> if (effectiveRaw.toDoubleOrNull() != null) TextAlign.End else TextAlign.Start
                                }
                                val contentAlign = when (style?.hAlign) {
                                    WsHAlign.CENTER -> Alignment.Center
                                    WsHAlign.RIGHT -> Alignment.CenterEnd
                                    else -> if (effectiveRaw.toDoubleOrNull() != null) Alignment.CenterEnd else Alignment.CenterStart
                                }

                                Box(contentAlignment = Alignment.BottomStart) {
                                    Box(
                                        modifier = Modifier
                                            .width(colW)
                                            .height(rowH)
                                            .background(cellBg)
                                            .then(
                                                when {
                                                    isSelected -> Modifier.border(2.dp, p.sheetsGreen)
                                                    style?.borderAll == true -> Modifier.border(0.9.dp, p.textPrimary.copy(alpha = 0.72f))
                                                    isPageBreakEdge -> Modifier.border(1.dp, Color(0xFF2563EB).copy(alpha = 0.55f))
                                                    sheet.showGridlines -> Modifier.border(0.5.dp, p.gridLine)
                                                    else -> Modifier
                                                }
                                            )
                                            .then(
                                                if (activeDrawTool == WsDrawTool.SELECT) {
                                                    Modifier.combinedClickable(
                                                        onClick = { onSelectCell(r, c) },
                                                        onDoubleClick = { onStartInlineEdit(r, c) },
                                                        onLongClick = {
                                                            onSelectCell(r, c)
                                                            contextCell = r to c
                                                        }
                                                    )
                                                } else Modifier
                                            )
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = contentAlign
                                    ) {
                                        if (isSelected && isInlineEditing) {
                                            BasicTextField(
                                                value = liveFormulaText,
                                                onValueChange = onInlineTextChange,
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    fontSize = ((style?.fontSize ?: 11) * scale * 0.96f).sp,
                                                    fontWeight = if (style?.bold == true) FontWeight.Bold else FontWeight.Normal,
                                                    fontStyle = if (style?.italic == true) FontStyle.Italic else FontStyle.Normal,
                                                    color = style?.textColor ?: p.textPrimary
                                                ),
                                                cursorBrush = SolidColor(p.sheetsGreen),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                                keyboardActions = KeyboardActions(onDone = { onCommitInlineEdit() }),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(inlineFocus)
                                            )
                                        } else if (display.isNotEmpty()) {
                                            Text(
                                                text = display,
                                                fontSize = ((style?.fontSize ?: 11) * scale * 0.96f).sp,
                                                fontWeight = if (style?.bold == true) FontWeight.Bold else FontWeight.Normal,
                                                fontStyle = if (style?.italic == true) FontStyle.Italic else FontStyle.Normal,
                                                textDecoration = if (style?.underline == true) TextDecoration.Underline else TextDecoration.None,
                                                color = style?.textColor ?: p.textPrimary,
                                                textAlign = hAlign,
                                                maxLines = if (style?.wrapText == true) 3 else 1,
                                                overflow = TextOverflow.Clip
                                            )
                                        }
                                        if (isSelected && !isInlineEditing) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .size(5.dp)
                                                    .background(p.sheetsGreen)
                                            )
                                        }
                                    }

                                    // Long-press Cell Context Menu
                                    DropdownMenu(
                                        expanded = contextCell == (r to c),
                                        onDismissRequest = { contextCell = null },
                                        containerColor = p.elevatedBg
                                    ) {
                                        WsMenuItem("Edit Cell", { onStartInlineEdit(r, c); contextCell = null })
                                        WsMenuItem("Cut", { onCellAction("CUT", r, c); contextCell = null })
                                        WsMenuItem("Copy", { onCellAction("COPY", r, c); contextCell = null })
                                        WsMenuItem("Paste", { onCellAction("PASTE", r, c); contextCell = null })
                                        WsMenuItem("Clear Content", { onCellAction("CLEAR", r, c); contextCell = null })
                                        HorizontalDivider(color = p.divider)
                                        WsMenuItem("Bold Toggle", { onCellAction("BOLD", r, c); contextCell = null })
                                        WsMenuItem("Wrap Text", { onCellAction("WRAP", r, c); contextCell = null })
                                        HorizontalDivider(color = p.divider)
                                        WsMenuItem("Insert Row Above", { onRowAction("INSERT_ABOVE", r); contextCell = null })
                                        WsMenuItem("Delete Row", { onRowAction("DELETE", r); contextCell = null })
                                        WsMenuItem("Insert Column Left", { onColAction("INSERT_LEFT", c); contextCell = null })
                                        WsMenuItem("Delete Column", { onColAction("DELETE", c); contextCell = null })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Ink Draw overlay when any Draw pen / highlighter / eraser tool is active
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
                                        val color = when (activeDrawTool) {
                                            WsDrawTool.PEN_BLUE -> Color(0xFF2563EB)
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
                                                points = livePoints.toList()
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
                    WsDrawTool.PEN_BLUE -> Color(0xFF2563EB)
                    WsDrawTool.PEN_BLACK -> Color(0xFF1F2937)
                    WsDrawTool.PEN_RED -> Color(0xFFDC2626)
                    WsDrawTool.HIGHLIGHTER -> Color(0xFFFACC15).copy(alpha = 0.42f)
                    else -> Color(0xFF2563EB)
                }
                drawStroke(livePoints, c, if (activeDrawTool == WsDrawTool.HIGHLIGHTER) 24f else 5f)
            }
        }
    }
}

// Glossy theme-synced Sheet Tabs Strip
@Composable
fun WsSheetTabStrip(
    sheets: List<WsSheetData>,
    activeIndex: Int,
    onSelectSheet: (Int) -> Unit,
    onAddSheet: () -> Unit
) {
    val p = LocalWsPalette.current
    HorizontalDivider(thickness = 0.7.dp, color = p.divider)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(p.chromeBrush)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, contentDescription = "Sheets", tint = p.textMuted, modifier = Modifier.size(16.dp).padding(end = 2.dp))
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = "Previous sheet",
            tint = p.textMuted,
            modifier = Modifier.size(17.dp).clickable { if (activeIndex > 0) onSelectSheet(activeIndex - 1) }
        )
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Next sheet",
            tint = p.textMuted,
            modifier = Modifier.size(17.dp).clickable { if (activeIndex < sheets.lastIndex) onSelectSheet(activeIndex + 1) }
        )
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Bottom
        ) {
            sheets.forEachIndexed { idx, s ->
                val active = idx == activeIndex
                Column(
                    modifier = Modifier
                        .height(32.dp)
                        .background(if (active) p.surfaceBg else Color.Transparent)
                        .clickable { onSelectSheet(idx) }
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = s.name,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) p.sheetsGreen else p.textSecondary
                    )
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(2.dp)
                            .background(if (active) p.sheetsGreen else Color.Transparent)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAddSheet),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add sheet", tint = p.textSecondary, modifier = Modifier.size(17.dp))
            }
        }
    }
}

// Glossy theme-synced Bottom Status Bar
@Composable
fun WsStatusBar(
    statusText: String = "Ready",
    viewMode: WsSheetViewMode,
    zoomPercent: Int,
    onSetViewMode: (WsSheetViewMode) -> Unit,
    onZoomChange: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    HorizontalDivider(thickness = 0.7.dp, color = p.divider)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.chromeBrush)
            .navigationBarsPadding()
            .height(32.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(statusText, fontSize = 11.sp, color = p.textSecondary)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(WsSheetViewMode.NORMAL, Icons.Outlined.GridOn, "Normal"),
                Triple(WsSheetViewMode.PAGE_LAYOUT, Icons.Outlined.AutoAwesomeMosaic, "Page Layout"),
                Triple(WsSheetViewMode.PAGE_BREAK, Icons.Outlined.InsertPageBreak, "Page Break Preview")
            ).forEach { (mode, icon, desc) ->
                val active = viewMode == mode
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) p.activeTabBg else Color.Transparent)
                        .clickable { onSetViewMode(mode) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = desc, tint = if (active) p.themeAccent else p.textMuted, modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Outlined.Remove,
                contentDescription = "Zoom out",
                tint = p.textSecondary,
                modifier = Modifier.size(15.dp).clickable { onZoomChange((zoomPercent - 10).coerceAtLeast(60)) }
            )
            Slider(
                value = zoomPercent.toFloat(),
                onValueChange = { onZoomChange(it.roundToInt()) },
                valueRange = 60f..180f,
                modifier = Modifier.width(86.dp).height(18.dp),
                colors = SliderDefaults.colors(
                    thumbColor = p.themeAccent,
                    activeTrackColor = p.themeAccent,
                    inactiveTrackColor = p.strongDivider
                )
            )
            Icon(
                Icons.Outlined.Add,
                contentDescription = "Zoom in",
                tint = p.textSecondary,
                modifier = Modifier.size(15.dp).clickable { onZoomChange((zoomPercent + 10).coerceAtMost(180)) }
            )
            Text(
                text = "$zoomPercent%",
                fontSize = 11.sp,
                color = p.textSecondary,
                modifier = Modifier.clickable { onZoomChange(100) }
            )
        }
    }
}

@Composable
fun WsPageSetupDialog(
    initial: WsPageSetup,
    onDismiss: () -> Unit,
    onApply: (WsPageSetup) -> Unit
) {
    val p = LocalWsPalette.current
    var left by remember { mutableStateOf(initial.leftIn.toString()) }
    var right by remember { mutableStateOf(initial.rightIn.toString()) }
    var top by remember { mutableStateOf(initial.topIn.toString()) }
    var bottom by remember { mutableStateOf(initial.bottomIn.toString()) }
    var header by remember { mutableStateOf(initial.headerIn.toString()) }
    var footer by remember { mutableStateOf(initial.footerIn.toString()) }
    var order by remember { mutableStateOf(initial.pageOrder) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(p.elevatedBg)
                .border(0.8.dp, p.divider, RoundedCornerShape(12.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Page Setup", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = p.textMuted, modifier = Modifier.size(20.dp).clickable(onClick = onDismiss))
            }
            WsMarginRow("Left margin (in):", left) { left = it }
            WsMarginRow("Right margin (in):", right) { right = it }
            WsMarginRow("Top margin (in):", top) { top = it }
            WsMarginRow("Bottom margin (in):", bottom) { bottom = it }
            WsMarginRow("Header (in):", header) { header = it }
            WsMarginRow("Footer (in):", footer) { footer = it }

            Text("Page order", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = p.textSecondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { order = WsPageOrder.DOWN_THEN_OVER }) {
                        RadioButton(selected = order == WsPageOrder.DOWN_THEN_OVER, onClick = { order = WsPageOrder.DOWN_THEN_OVER }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                        Text("Down, then over", fontSize = 12.5.sp, color = p.textPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { order = WsPageOrder.OVER_THEN_DOWN }) {
                        RadioButton(selected = order == WsPageOrder.OVER_THEN_DOWN, onClick = { order = WsPageOrder.OVER_THEN_DOWN }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                        Text("Over, then down", fontSize = 12.5.sp, color = p.textPrimary)
                    }
                }
                Spacer(Modifier.width(4.dp))
                WsPageOrderDiagram(downThenOver = order == WsPageOrder.DOWN_THEN_OVER, size = 50.dp)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(6.dp)) { Text("Cancel", color = p.textPrimary) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onApply(
                            initial.copy(
                                marginPreset = "Custom",
                                leftIn = left.toFloatOrNull() ?: initial.leftIn,
                                rightIn = right.toFloatOrNull() ?: initial.rightIn,
                                topIn = top.toFloatOrNull() ?: initial.topIn,
                                bottomIn = bottom.toFloatOrNull() ?: initial.bottomIn,
                                headerIn = header.toFloatOrNull() ?: initial.headerIn,
                                footerIn = footer.toFloatOrNull() ?: initial.footerIn,
                                pageOrder = order
                            )
                        )
                    },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)
                ) { Text("OK") }
            }
        }
    }
}

@Composable
private fun WsMarginRow(label: String, value: String, onChange: (String) -> Unit) {
    val p = LocalWsPalette.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.5.sp, color = p.textSecondary, modifier = Modifier.weight(1f))
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 12.5.sp, color = p.textPrimary),
            modifier = Modifier.width(84.dp).height(48.dp)
        )
    }
}
