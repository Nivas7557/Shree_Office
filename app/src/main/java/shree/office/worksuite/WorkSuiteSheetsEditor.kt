package shree.office.worksuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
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
import shree.office.engine.PrintEngine
import shree.office.model.SheetCell
import shree.office.model.Worksheet
import kotlin.math.abs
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

        Box(Modifier.size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onCancel), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = p.textMuted, modifier = Modifier.size(15.dp))
        }
        Box(Modifier.size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onCommit), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, contentDescription = "Enter", tint = p.sheetsGreen, modifier = Modifier.size(15.dp))
        }
        Box(Modifier.size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onInsertFx), contentAlignment = Alignment.Center) {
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
        WsDialogShell("Go To Cell", { showJumpDialog = false }) {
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
                    onClick = { onJumpToCell(addr.trim()); showJumpDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)
                ) { Text("Go") }
            }
        }
    }
}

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
    onAddInkStroke: (WsInkStroke) -> Unit,
    onEraseNear: (Offset) -> Unit,
    onZoomFactor: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val scale = (zoomPercent / 100f).coerceIn(0.5f, 2.0f)
    val defaultRowH = 24f
    val defaultColW = 74f
    val rowHeaderWidthDp = (36f * scale).dp
    val colHeaderHeightDp = (24f * scale).dp
    // Dynamically compute grid bounds so imported/large workbooks render all populated rows and columns
    val numRows = remember(sheet.cells, sheet.styles, sheet.merged, sheet.rowHeightsDp) {
        sheet.effectiveRowCount()
    }
    val numCols = remember(sheet.cells, sheet.styles, sheet.merged, sheet.colWidthsDp) {
        sheet.effectiveColCount()
    }

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val livePoints = remember { mutableStateListOf<Offset>() }

    var contextCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var contextRow by remember { mutableStateOf<Int?>(null) }
    var contextCol by remember { mutableStateOf<Int?>(null) }
    var openFilterCol by remember { mutableStateOf<Int?>(null) }
    var openValidationKey by remember { mutableStateOf<String?>(null) }

    val inlineFocus = remember { FocusRequester() }
    LaunchedEffect(isInlineEditing, selectedRow, selectedCol) {
        if (isInlineEditing) {
            try { inlineFocus.requestFocus() } catch (_: Exception) {}
        }
    }

    // Precompute conditional formatting stats once per sheet/eval update
    val allNums = remember(sheet.cells, evaluatedValues) {
        sheet.cells.keys.mapNotNull { k -> (evaluatedValues[k] ?: sheet.cells[k])?.toDoubleOrNull() }
    }
    val maxAll = remember(allNums) { allNums.maxOrNull() ?: 1.0 }
    val minAll = remember(allNums) { allNums.minOrNull() ?: 0.0 }
    val top3Cutoff = remember(allNums) { allNums.sortedDescending().getOrNull(2) ?: Double.MAX_VALUE }

    // Determine visible rows based on real Filter / Slicer / Collapsed Group and dynamic row bounds
    val visibleRows = remember(numRows, sheet.cells, sheet.filterColumn, sheet.filterValue, sheet.filterQuery, sheet.slicerColumn, sheet.groupedRows, sheet.groupCollapsed, evaluatedValues) {
        val activeCol = sheet.filterColumn ?: sheet.slicerColumn
        (0 until numRows).filter { r ->
            if (sheet.groupCollapsed && r in sheet.groupedRows) return@filter false
            if (r == 0) return@filter true
            if (activeCol != null && !sheet.filterValue.isNullOrBlank()) {
                val cellVal = (evaluatedValues[wsCellKey(r, activeCol)] ?: sheet.cells[wsCellKey(r, activeCol)]).orEmpty()
                if (!cellVal.equals(sheet.filterValue, ignoreCase = true)) return@filter false
            }
            if (activeCol != null && !sheet.filterQuery.isNullOrBlank()) {
                val q = sheet.filterQuery.trim()
                val cellVal = (evaluatedValues[wsCellKey(r, activeCol)] ?: sheet.cells[wsCellKey(r, activeCol)]).orEmpty()
                val numVal = cellVal.toDoubleOrNull()
                when {
                    q.startsWith(">") -> if (numVal == null || numVal <= (q.drop(1).toDoubleOrNull() ?: 0.0)) return@filter false
                    q.startsWith("<") -> if (numVal == null || numVal >= (q.drop(1).toDoubleOrNull() ?: 0.0)) return@filter false
                    else -> if (!cellVal.contains(q, ignoreCase = true)) return@filter false
                }
            }
            true
        }
    }

    // Compute authentic dynamic Page Break Plan from real paper size, orientation, margins, and col/row dimensions
    val breakPlan = remember(
        numRows,
        numCols,
        sheet.cells,
        sheet.colWidthsDp,
        sheet.rowHeightsDp,
        sheet.hiddenRows,
        pageSetup,
        viewMode
    ) {
        val modelSheet = Worksheet(
            id = sheet.id,
            name = sheet.name,
            rowCount = numRows,
            colCount = numCols,
            cells = sheet.cells.mapValues { SheetCell(rawValue = it.value) },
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
                        .background(p.sheetsGreen.copy(alpha = 0.14f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = "Page Setup", tint = p.sheetsGreen, modifier = Modifier.size(12.dp))
                    Text("Setup", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = p.sheetsGreen)
                }
            }
            if (pageSetup.printTitleRows.isNotBlank() || pageSetup.printTitleCols.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.sheetsGreen.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pageSetup.printTitleRows.isNotBlank()) {
                        Text("Repeat Rows: ${pageSetup.printTitleRows}", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = p.sheetsGreen)
                    }
                    if (pageSetup.printTitleCols.isNotBlank()) {
                        Text("Repeat Cols: ${pageSetup.printTitleCols}", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = p.sheetsGreen)
                    }
                }
            }
            HorizontalDivider(thickness = 0.6.dp, color = p.divider)
        } else if (viewMode == WsSheetViewMode.PAGE_BREAK) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E3A8A).copy(alpha = if (p.isDark) 0.35f else 0.10f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.InsertPageBreak, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(14.dp))
                    Text(
                        text = "Page Break Preview • ${breakPlan.pageLabel}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (p.isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                    )
                }
                if (!pageSetup.printArea.isNullOrBlank()) {
                    Text(
                        text = "Print Area ${pageSetup.printArea}",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2563EB)
                    )
                }
            }
            HorizontalDivider(thickness = 0.6.dp, color = Color(0xFF2563EB).copy(alpha = 0.3f))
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
                                drawPath(tri, color = if (selectAll) p.sheetsGreen else p.strongDivider)
                            }
                        }

                        Row(modifier = Modifier.horizontalScroll(hScroll)) {
                            for (c in 0 until numCols) {
                                val colW = ((sheet.colWidthsDp[c] ?: defaultColW) * scale).dp
                                val isSelectedCol = c == selectedCol || c == selectedFullCol || selectAll
                                Box(contentAlignment = Alignment.BottomCenter) {
                                    Row(
                                        modifier = Modifier
                                            .width(colW)
                                            .height(colHeaderHeightDp)
                                            .background(if (isSelectedCol) p.gridHeaderSelectedBg else p.gridHeaderBg)
                                            .border(0.5.dp, p.gridLine)
                                            .combinedClickable(
                                                onClick = { onSelectCol(c) },
                                                onLongClick = { onSelectCol(c); contextCol = c }
                                            )
                                            .padding(horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = wsColLetter(c),
                                            fontSize = (11f * scale).sp,
                                            fontWeight = if (isSelectedCol) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelectedCol) p.sheetsGreen else p.textSecondary
                                        )
                                        if (sheet.hasFilter) {
                                            Spacer(Modifier.width(2.dp))
                                            Icon(
                                                imageVector = Icons.Outlined.FilterAlt,
                                                contentDescription = "Filter ${wsColLetter(c)}",
                                                tint = if (sheet.filterColumn == c && !sheet.filterValue.isNullOrBlank()) p.sheetsGreen else p.textMuted,
                                                modifier = Modifier.size(11.dp).clickable { openFilterCol = c }
                                            )
                                        }
                                    }
                                    DropdownMenu(expanded = contextCol == c, onDismissRequest = { contextCol = null }, containerColor = p.elevatedBg) {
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
                                    DropdownMenu(expanded = openFilterCol == c, onDismissRequest = { openFilterCol = null }, containerColor = p.elevatedBg) {
                                        val uniques = sheet.uniqueValuesInCol(c, evaluatedValues)
                                        WsMenuItem("(Show All)", { onSetFilter(null, null); openFilterCol = null }, selected = sheet.filterColumn != c || sheet.filterValue == null)
                                        HorizontalDivider(color = p.divider)
                                        if (uniques.isEmpty()) {
                                            WsMenuItem("No values in column", { openFilterCol = null })
                                        } else {
                                            uniques.forEach { v ->
                                                WsMenuItem(v, { onSetFilter(c, v); openFilterCol = null }, selected = sheet.filterColumn == c && sheet.filterValue == v)
                                            }
                                        }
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
                            visibleRows.forEach { r ->
                                val rowH = ((sheet.rowHeightsDp[r] ?: defaultRowH) * scale).dp
                                val isSelectedRow = r == selectedRow || r == selectedFullRow || selectAll
                                val isGrouped = r in sheet.groupedRows
                                Box(contentAlignment = Alignment.CenterEnd) {
                                    Box(
                                        modifier = Modifier
                                            .width(rowHeaderWidthDp)
                                            .height(rowH)
                                            .background(if (isSelectedRow) p.gridHeaderSelectedBg else p.gridHeaderBg)
                                            .border(0.5.dp, p.gridLine)
                                            .combinedClickable(
                                                onClick = { onSelectRow(r) },
                                                onLongClick = { onSelectRow(r); contextRow = r }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (isGrouped) {
                                                Box(Modifier.width(3.dp).height(10.dp).background(p.sheetsGreen))
                                                Spacer(Modifier.width(2.dp))
                                            }
                                            Text(
                                                text = "${r + 1}",
                                                fontSize = (10.5f * scale).sp,
                                                fontWeight = if (isSelectedRow) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isSelectedRow) p.sheetsGreen else p.textSecondary
                                            )
                                        }
                                    }
                                    DropdownMenu(expanded = contextRow == r, onDismissRequest = { contextRow = null }, containerColor = p.elevatedBg) {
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
                        visibleRows.forEach { r ->
                            val rowH = ((sheet.rowHeightsDp[r] ?: defaultRowH) * scale).dp
                            val isManualBreak = r in pageSetup.pageBreaks
                            Row {
                                for (c in 0 until numCols) {
                                    // Skip non-origin cells inside merged regions
                                    val merge = sheet.merged.find { it.contains(r, c) }
                                    if (merge != null && !merge.isOrigin(r, c)) continue
                                    val spanCols = if (merge != null) merge.endCol - merge.startCol + 1 else 1
                                    var colWVal = 0f
                                    for (mc in c until (c + spanCols).coerceAtMost(numCols)) {
                                        colWVal += (sheet.colWidthsDp[mc] ?: defaultColW) * scale
                                    }
                                    val colW = colWVal.dp
                                    val key = wsCellKey(r, c)
                                    val raw = sheet.cells[key].orEmpty()
                                    val style = sheet.styles[key]
                                    val isSelected = r == selectedRow && c == selectedCol
                                    val inHighlightRange = selectAll || selectedFullRow == r || selectedFullCol == c
                                    val isPrecedent = key in precedents
                                    val isDependent = key in dependents
                                    val hasComment = !sheet.comments[key].isNullOrBlank()
                                    val linkUrl = sheet.links[key]
                                    val isCheckbox = key in sheet.checkboxes
                                    val sparkData = sheet.sparklines[key]
                                    val validation = sheet.validations[key]

                                    val effectiveRaw = if (isSelected) liveFormulaText else raw
                                    val evalVal = evaluatedValues[key]
                                    val display = remember(effectiveRaw, style, showFormulas, sheet.cells, isSelected, evalVal, sheet.namedRanges) {
                                        if (isSelected && !effectiveRaw.startsWith("=")) effectiveRaw
                                        else wsFormatDisplayValue(effectiveRaw, style, showFormulas, sheet.cells, evalVal, sheet.namedRanges)
                                    }

                                    // Compute real conditional formatting visuals
                                    val numVal = (evalVal ?: effectiveRaw).toDoubleOrNull()
                                    var condBg: Color? = null
                                    var dataBarRatio = 0f
                                    sheet.condRules.forEach { rule ->
                                        if (rule.colIndex != -1 && rule.colIndex != c) return@forEach
                                        if (numVal == null) return@forEach
                                        when (rule.type) {
                                            WsCondRuleType.HIGHLIGHT_GT -> if (numVal > rule.threshold) condBg = Color(0xFFC6EFCE)
                                            WsCondRuleType.HIGHLIGHT_LT -> if (numVal < 0.0) condBg = Color(0xFFFFC7CE)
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

                                    val inPrintArea = r in breakPlan.printMinRow..breakPlan.printMaxRow &&
                                        c in breakPlan.printMinCol..breakPlan.printMaxCol
                                    val isPageBreakMode = viewMode == WsSheetViewMode.PAGE_BREAK
                                    val isAutoColBreak = isPageBreakMode && (c in breakPlan.autoColBreakAfter || c in breakPlan.paperEdgeCols)
                                    val isManualColBreak = isPageBreakMode && (c in breakPlan.manualColBreakAfter)
                                    val isAutoRowBreak = isPageBreakMode && (r in breakPlan.autoRowBreakAfter || r in breakPlan.paperEdgeRows)
                                    val isManualRowBreak = isPageBreakMode && (r in breakPlan.manualRowBreakAfter || isManualBreak)
                                    val isPrintLeft = isPageBreakMode && breakPlan.isPrintAreaEdgeLeft(r, c)
                                    val isPrintRight = isPageBreakMode && breakPlan.isPrintAreaEdgeRight(r, c)
                                    val isPrintTop = isPageBreakMode && breakPlan.isPrintAreaEdgeTop(r, c)
                                    val isPrintBottom = isPageBreakMode && breakPlan.isPrintAreaEdgeBottom(r, c)
                                    val pageCornerNumber: Int? = if (isPageBreakMode && inPrintArea) {
                                        val rChunk = breakPlan.rowChunks.firstOrNull { r == it.first }
                                        val cChunk = breakPlan.colChunks.firstOrNull { c == it.first }
                                        if (rChunk != null && cChunk != null) breakPlan.pageNumberFor(r, c) else null
                                    } else null

                                    val outerDimBg = if (p.isDark) Color(0xFF0A0D14) else Color(0xFFE2E8F0).copy(alpha = 0.72f)
                                    val cellBg = style?.fillColor
                                        ?: condBg
                                        ?: if (inHighlightRange && !isSelected) p.selectionTint
                                        else if (isPageBreakMode && !inPrintArea) outerDimBg
                                        else p.gridBg

                                    val hAlign = when (style?.hAlign) {
                                        WsHAlign.CENTER -> TextAlign.Center
                                        WsHAlign.RIGHT -> TextAlign.End
                                        else -> if (effectiveRaw.toDoubleOrNull() != null) TextAlign.End else TextAlign.Start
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
                                        effectiveRaw.toDoubleOrNull() != null -> Alignment.CenterEnd
                                        else -> Alignment.CenterStart
                                    }

                                    val blueBreakColor = Color(0xFF2563EB)
                                    val breakOverlayMod = if (isAutoColBreak || isManualColBreak || isAutoRowBreak || isManualRowBreak ||
                                        isPrintLeft || isPrintRight || isPrintTop || isPrintBottom
                                    ) {
                                        Modifier.drawBehind {
                                            val dashFx = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                                            if (isManualRowBreak || isPrintBottom) {
                                                drawLine(blueBreakColor, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), strokeWidth = 3f)
                                            } else if (isAutoRowBreak) {
                                                drawLine(blueBreakColor, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), strokeWidth = 2.2f, pathEffect = dashFx)
                                            }
                                            if (isManualColBreak || isPrintRight) {
                                                drawLine(blueBreakColor, Offset(size.width - 1f, 0f), Offset(size.width - 1f, size.height), strokeWidth = 3f)
                                            } else if (isAutoColBreak) {
                                                drawLine(blueBreakColor, Offset(size.width - 1f, 0f), Offset(size.width - 1f, size.height), strokeWidth = 2.2f, pathEffect = dashFx)
                                            }
                                            if (isPrintTop) {
                                                drawLine(blueBreakColor, Offset(0f, 1f), Offset(size.width, 1f), strokeWidth = 2.8f)
                                            }
                                            if (isPrintLeft) {
                                                drawLine(blueBreakColor, Offset(1f, 0f), Offset(1f, size.height), strokeWidth = 2.8f)
                                            }
                                        }
                                    } else Modifier

                                    val borderMod = when {
                                        isSelected -> Modifier.border(2.dp, p.sheetsGreen)
                                        isPrecedent -> Modifier.border(1.8.dp, blueBreakColor)
                                        isDependent -> Modifier.border(1.8.dp, Color(0xFFD97706))
                                        style?.borderMode == WsBorderMode.THICK_BOX -> Modifier.border(1.6.dp, p.textPrimary)
                                        style?.borderMode == WsBorderMode.ALL || style?.borderAll == true -> Modifier.border(0.9.dp, p.textPrimary.copy(alpha = 0.72f))
                                        style?.borderMode == WsBorderMode.BOTTOM -> Modifier.drawBehind {
                                            drawLine(p.textPrimary, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), strokeWidth = 2f)
                                        }
                                        sheet.showGridlines -> Modifier.border(0.5.dp, p.gridLine)
                                        else -> Modifier
                                    }

                                    Box(contentAlignment = Alignment.BottomStart) {
                                        Box(
                                            modifier = Modifier
                                                .width(colW)
                                                .height(rowH)
                                                .background(cellBg)
                                                .then(
                                                    if (dataBarRatio > 0f) Modifier.drawBehind {
                                                        drawRect(Color(0x5510B981), size = androidx.compose.ui.geometry.Size(size.width * dataBarRatio, size.height))
                                                    } else Modifier
                                                )
                                                .then(borderMod)
                                                .then(breakOverlayMod)
                                                .then(
                                                    if (activeDrawTool == WsDrawTool.SELECT) {
                                                        Modifier.combinedClickable(
                                                            onClick = {
                                                                if (isCheckbox) {
                                                                    val next = if (raw.equals("TRUE", true)) "FALSE" else "TRUE"
                                                                    onSetCellValueDirect(r, c, next)
                                                                } else if (validation?.type == "LIST" && isSelected && !sheet.isProtected) {
                                                                    openValidationKey = key
                                                                } else {
                                                                    onSelectCell(r, c)
                                                                }
                                                            },
                                                            onDoubleClick = { onStartInlineEdit(r, c) },
                                                            onLongClick = { onSelectCell(r, c); contextCell = r to c }
                                                        )
                                                    } else Modifier
                                                )
                                                .padding(start = (4 + (style?.indent ?: 0) * 6).dp, end = 4.dp),
                                            contentAlignment = contentAlign
                                        ) {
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
                                                        drawPath(path, color = p.sheetsGreen, style = Stroke(width = 2.5f))
                                                    }
                                                }
                                                isCheckbox -> {
                                                    val checked = raw.equals("TRUE", true)
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(13.dp)
                                                                .clip(RoundedCornerShape(3.dp))
                                                                .background(if (checked) p.sheetsGreen else Color.Transparent)
                                                                .border(1.2.dp, if (checked) p.sheetsGreen else p.strongDivider, RoundedCornerShape(3.dp)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (checked) Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                                                        }
                                                        Text(if (checked) "TRUE" else "FALSE", fontSize = 9.5.sp, color = p.textSecondary)
                                                    }
                                                }
                                                isSelected && isInlineEditing -> {
                                                    BasicTextField(
                                                        value = liveFormulaText,
                                                        onValueChange = onInlineTextChange,
                                                        singleLine = true,
                                                        textStyle = TextStyle(
                                                            fontFamily = wsComposeFontFamily(style?.fontFamily ?: "Calibri"),
                                                            fontSize = ((style?.fontSize ?: 11) * scale * 0.96f).sp,
                                                            fontWeight = if (style?.bold == true) FontWeight.Bold else FontWeight.Normal,
                                                            fontStyle = if (style?.italic == true) FontStyle.Italic else FontStyle.Normal,
                                                            color = style?.textColor ?: p.textPrimary
                                                        ),
                                                        cursorBrush = SolidColor(p.sheetsGreen),
                                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                                        keyboardActions = KeyboardActions(onDone = { onCommitInlineEdit() }),
                                                        modifier = Modifier.fillMaxWidth().focusRequester(inlineFocus)
                                                    )
                                                }
                                                display.isNotEmpty() -> {
                                                    val decorations = buildList {
                                                        if (!linkUrl.isNullOrBlank() || style?.underline == true) add(TextDecoration.Underline)
                                                        if (style?.strikethrough == true) add(TextDecoration.LineThrough)
                                                    }
                                                    val rotDeg = style?.textRotationDeg ?: 0f
                                                    Text(
                                                        text = display,
                                                        fontFamily = wsComposeFontFamily(style?.fontFamily ?: "Calibri"),
                                                        fontSize = ((style?.fontSize ?: 11) * scale * 0.96f).sp,
                                                        fontWeight = if (style?.bold == true) FontWeight.Bold else FontWeight.Normal,
                                                        fontStyle = if (style?.italic == true) FontStyle.Italic else FontStyle.Normal,
                                                        textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
                                                        color = when {
                                                            !linkUrl.isNullOrBlank() -> Color(0xFF2563EB)
                                                            display.startsWith("#") -> Color(0xFFDC2626)
                                                            else -> style?.textColor ?: p.textPrimary
                                                        },
                                                        textAlign = hAlign,
                                                        maxLines = if (style?.wrapText == true) 3 else 1,
                                                        overflow = TextOverflow.Clip,
                                                        modifier = if (rotDeg != 0f) Modifier.rotate(rotDeg) else Modifier
                                                    )
                                                }
                                            }
                                            // Red note corner triangle indicator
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
                                            // Data Validation dropdown arrow on selected cell
                                            if (isSelected && validation?.type == "LIST") {
                                                Icon(
                                                    Icons.Outlined.KeyboardArrowDown,
                                                    contentDescription = "Pick value",
                                                    tint = p.sheetsGreen,
                                                    modifier = Modifier
                                                        .align(Alignment.CenterEnd)
                                                        .size(14.dp)
                                                        .clickable { openValidationKey = key }
                                                )
                                            }
                                            // Page number pill in top-left cell of each printable page in Page Break Preview
                                            if (pageCornerNumber != null) {
                                                Text(
                                                    text = "Pg $pageCornerNumber",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF2563EB),
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .background(Color(0xFF2563EB).copy(alpha = 0.14f), RoundedCornerShape(3.dp))
                                                        .padding(horizontal = 3.dp, vertical = 1.dp)
                                                )
                                            }
                                            // Fill handle dot
                                            if (isSelected && !isInlineEditing) {
                                                Box(Modifier.align(Alignment.BottomEnd).size(5.dp).background(p.sheetsGreen))
                                            }
                                        }

                                        // Data Validation List Picker
                                        DropdownMenu(
                                            expanded = openValidationKey == key && validation?.type == "LIST",
                                            onDismissRequest = { openValidationKey = null },
                                            containerColor = p.elevatedBg
                                        ) {
                                            validation?.options?.forEach { opt ->
                                                WsMenuItem(opt, {
                                                    onSetCellValueDirect(r, c, opt)
                                                    openValidationKey = null
                                                }, selected = raw == opt)
                                            }
                                        }

                                        // Hybrid icon-strip + icon/label Long-press Cell Context Menu
                                        DropdownMenu(expanded = contextCell == (r to c), onDismissRequest = { contextCell = null }, containerColor = p.elevatedBg) {
                                            // Top quick-action icon bar (Cut, Copy, Paste, Format Painter, Clear)
                                            Row(
                                                modifier = Modifier
                                                    .width(214.dp)
                                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                listOf(
                                                    Triple(Icons.Outlined.ContentCut, "Cut") { onCellAction("CUT", r, c) },
                                                    Triple(Icons.Outlined.ContentCopy, "Copy") { onCellAction("COPY", r, c) },
                                                    Triple(Icons.Outlined.ContentPaste, "Paste") { onCellAction("PASTE", r, c) },
                                                    Triple(Icons.Outlined.FormatPaint, "Format") { onCellAction("PAINTER", r, c) },
                                                    Triple(Icons.Outlined.DeleteOutline, "Clear") { onCellAction("CLEAR", r, c) }
                                                ).forEach { (ico, lbl, act) ->
                                                    Column(
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .clickable { act(); contextCell = null }
                                                            .padding(horizontal = 5.dp, vertical = 4.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                                    ) {
                                                        Icon(ico, contentDescription = lbl, tint = if (lbl == "Clear") Color(0xFFDC2626) else p.textPrimary, modifier = Modifier.size(16.dp))
                                                        Text(lbl, fontSize = 8.5.sp, color = p.textSecondary, maxLines = 1)
                                                    }
                                                }
                                            }
                                            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                                            WsHybridMenuItem(Icons.Outlined.Edit, "Edit Cell", p.sheetsGreen) { onStartInlineEdit(r, c); contextCell = null }
                                            WsHybridMenuItem(Icons.Outlined.ChatBubbleOutline, if (hasComment) "Edit Comment" else "Add Comment", p.textPrimary) { onOpenComment(r, c); contextCell = null }
                                            if (!linkUrl.isNullOrBlank()) {
                                                WsHybridMenuItem(Icons.Outlined.Link, "Open Link", Color(0xFF2563EB)) { onOpenLink(linkUrl); contextCell = null }
                                            }
                                            WsHybridMenuItem(Icons.Outlined.FormatBold, "Bold Toggle", p.textPrimary) { onCellAction("BOLD", r, c); contextCell = null }
                                            WsHybridMenuItem(Icons.Outlined.WrapText, "Wrap Text", p.textPrimary) { onCellAction("WRAP", r, c); contextCell = null }
                                            WsHybridMenuItem(Icons.Outlined.Tune, "Page Setup...", p.textPrimary) { onCellAction("PAGE_SETUP", r, c); contextCell = null }
                                            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                                            WsHybridMenuItem(Icons.Outlined.Add, "Insert Row Above", p.sheetsGreen) { onRowAction("INSERT_ABOVE", r); contextCell = null }
                                            WsHybridMenuItem(Icons.Outlined.Remove, "Delete Row", Color(0xFFDC2626)) { onRowAction("DELETE", r); contextCell = null }
                                            WsHybridMenuItem(Icons.Outlined.Add, "Insert Col Left", p.sheetsGreen) { onColAction("INSERT_LEFT", c); contextCell = null }
                                            WsHybridMenuItem(Icons.Outlined.Remove, "Delete Column", Color(0xFFDC2626)) { onColAction("DELETE", c); contextCell = null }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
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

        // Real Page Layout Footer banner
        if (viewMode == WsSheetViewMode.PAGE_LAYOUT) {
            HorizontalDivider(thickness = 0.6.dp, color = p.divider)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.surfaceBg)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = sheet.footerText.ifBlank { "Page 1  •  Shree Office" },
                    fontSize = 10.sp,
                    color = p.textMuted
                )
            }
        }
    }
}

// Glossy theme-synced Sheet Tabs Strip with Rename / Duplicate / Delete / Jump List!
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WsSheetTabStrip(
    sheets: List<WsSheetData>,
    activeIndex: Int,
    onSelectSheet: (Int) -> Unit,
    onAddSheet: () -> Unit,
    onRenameSheet: (Int) -> Unit = {},
    onDuplicateSheet: (Int) -> Unit = {},
    onDeleteSheet: (Int) -> Unit = {}
) {
    val p = LocalWsPalette.current
    var showSheetList by remember { mutableStateOf(false) }
    var tabContextIdx by remember { mutableStateOf<Int?>(null) }

    HorizontalDivider(thickness = 0.7.dp, color = p.divider)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(p.chromeBrush)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Icon(
                Icons.AutoMirrored.Outlined.FormatListBulleted,
                contentDescription = "All sheets",
                tint = p.textMuted,
                modifier = Modifier.size(18.dp).clickable { showSheetList = true }.padding(end = 2.dp)
            )
            DropdownMenu(expanded = showSheetList, onDismissRequest = { showSheetList = false }, containerColor = p.elevatedBg) {
                sheets.forEachIndexed { idx, s ->
                    WsMenuItem(s.name, { onSelectSheet(idx); showSheetList = false }, selected = idx == activeIndex)
                }
            }
        }
        Spacer(Modifier.width(6.dp))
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
        Spacer(Modifier.width(6.dp))
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Bottom
        ) {
            sheets.forEachIndexed { idx, s ->
                val active = idx == activeIndex
                Box {
                    Column(
                        modifier = Modifier
                            .height(32.dp)
                            .background(if (active) p.surfaceBg else Color.Transparent)
                            .combinedClickable(
                                onClick = { onSelectSheet(idx) },
                                onLongClick = { tabContextIdx = idx }
                            )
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
                    DropdownMenu(expanded = tabContextIdx == idx, onDismissRequest = { tabContextIdx = null }, containerColor = p.elevatedBg) {
                        WsMenuItem("Rename", { onRenameSheet(idx); tabContextIdx = null })
                        WsMenuItem("Duplicate", { onDuplicateSheet(idx); tabContextIdx = null })
                        if (sheets.size > 1) {
                            WsMenuItem("Delete Sheet", { onDeleteSheet(idx); tabContextIdx = null })
                        }
                    }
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

// Glossy theme-synced Bottom Status Bar with centered Reset 100% zoom trigger
@Composable
fun WsStatusBar(
    statusText: String = "Ready",
    viewMode: WsSheetViewMode,
    zoomPercent: Int,
    onSetViewMode: (WsSheetViewMode) -> Unit,
    onZoomChange: (Int) -> Unit,
    slidesViewMode: WsSlidesViewMode? = null,
    onSetSlidesViewMode: ((WsSlidesViewMode) -> Unit)? = null
) {
    val p = LocalWsPalette.current
    val isOutOfResetRange = zoomPercent != 100
    val accent = if (slidesViewMode != null) p.slidesOrange else p.themeAccent

    HorizontalDivider(thickness = 0.55.dp, color = p.divider)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.chromeBrush)
            .navigationBarsPadding()
            .height(38.dp)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val showSlider = maxWidth >= 460.dp || !isOutOfResetRange
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left section: active selection or slide status
            Text(
                text = statusText,
                fontSize = 10.5.sp,
                color = p.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // Center section: Reset 100% pill rendered whenever zoom differs from 100%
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
                        .background(accent.copy(alpha = 0.14f))
                        .border(0.55.dp, accent.copy(alpha = 0.45f), CircleShape)
                        .clickable { onZoomChange(100) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("status_reset_zoom_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset 100%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1
                    )
                }
            }

            // Right section: view mode icons + zoom control
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (slidesViewMode != null && onSetSlidesViewMode != null) {
                    listOf(
                        Triple(WsSlidesViewMode.NORMAL, Icons.Outlined.Slideshow, "Normal Slide"),
                        Triple(WsSlidesViewMode.PAGE_BREAK, Icons.Outlined.InsertPageBreak, "Page Break View")
                    ).forEach { (mode, icon, desc) ->
                        val active = slidesViewMode == mode
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(26.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (active) p.activeTabBg else Color.Transparent)
                                .clickable { onSetSlidesViewMode(mode) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = desc, tint = if (active) accent else p.textMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                } else {
                    listOf(
                        Triple(WsSheetViewMode.NORMAL, Icons.Outlined.GridOn, "Normal"),
                        Triple(WsSheetViewMode.PAGE_LAYOUT, Icons.Outlined.AutoAwesomeMosaic, "Page Layout"),
                        Triple(WsSheetViewMode.PAGE_BREAK, Icons.Outlined.InsertPageBreak, "Page Break Preview")
                    ).forEach { (mode, icon, desc) ->
                        val active = viewMode == mode
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(26.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (active) p.activeTabBg else Color.Transparent)
                                .clickable { onSetViewMode(mode) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = desc, tint = if (active) accent else p.textMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable { onZoomChange((zoomPercent - 10).coerceAtLeast(50)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Zoom out", tint = p.textSecondary, modifier = Modifier.size(13.dp))
                }
                if (showSlider) {
                    Slider(
                        value = zoomPercent.toFloat().coerceIn(50f, 200f),
                        onValueChange = { onZoomChange(it.roundToInt()) },
                        valueRange = 50f..200f,
                        modifier = Modifier.width(68.dp).height(18.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = p.strongDivider
                        )
                    )
                }
                Text(
                    text = "$zoomPercent%",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textSecondary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onZoomChange(100) }
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable { onZoomChange((zoomPercent + 10).coerceAtMost(200)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Zoom in", tint = p.textSecondary, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

@Composable
private fun WsHybridMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .width(214.dp)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(label, fontSize = 11.5.sp, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// Excel-style 4-tab Page Setup dialog: Page, Margins, Header/Footer, Sheet (with Print Titles)
@Composable
fun WsPageSetupDialog(
    initial: WsPageSetup,
    onDismiss: () -> Unit,
    onOpenPrintPreview: (() -> Unit)? = null,
    onApply: (WsPageSetup) -> Unit
) {
    val p = LocalWsPalette.current
    val tabs = listOf("Page", "Margins", "Header/Footer", "Sheet")
    var activeTab by remember { mutableStateOf(3) } // Default to Sheet when opened for Print Titles or quick tweak

    var orientation by remember { mutableStateOf(initial.orientation) }
    var paperSize by remember { mutableStateOf(initial.paperSize) }
    var showPaperMenu by remember { mutableStateOf(false) }
    var scaleModeFit by remember { mutableStateOf(initial.fitWidthPages > 0 || initial.fitHeightPages > 0 || initial.fitToOnePage) }
    var scalePctText by remember { mutableStateOf(initial.fitScalePct.toString()) }
    var fitWText by remember { mutableStateOf((if (initial.fitWidthPages > 0) initial.fitWidthPages else 1).toString()) }
    var fitHText by remember { mutableStateOf((if (initial.fitHeightPages > 0) initial.fitHeightPages else 1).toString()) }

    var marginPreset by remember { mutableStateOf(initial.marginPreset) }
    var showMarginMenu by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(initial.leftIn.toString()) }
    var right by remember { mutableStateOf(initial.rightIn.toString()) }
    var top by remember { mutableStateOf(initial.topIn.toString()) }
    var bottom by remember { mutableStateOf(initial.bottomIn.toString()) }
    var headerIn by remember { mutableStateOf(initial.headerIn.toString()) }
    var footerIn by remember { mutableStateOf(initial.footerIn.toString()) }

    var headerText by remember { mutableStateOf(initial.headerText) }
    var footerText by remember { mutableStateOf(initial.footerText) }

    var printArea by remember { mutableStateOf(initial.printArea.orEmpty()) }
    var titleRows by remember { mutableStateOf(initial.printTitleRows.ifBlank { if (initial.repeatHeaderRow) "1:1" else "" }) }
    var titleCols by remember { mutableStateOf(initial.printTitleCols.ifBlank { if (initial.repeatHeaderCol) "A:A" else "" }) }
    var printGridlines by remember { mutableStateOf(initial.printGridlines) }
    var printHeadings by remember { mutableStateOf(initial.printHeadings) }
    var order by remember { mutableStateOf(initial.pageOrder) }

    fun buildResult(): WsPageSetup {
        val cleanRows = titleRows.trim()
        val cleanCols = titleCols.trim()
        return initial.copy(
            orientation = orientation,
            paperSize = paperSize,
            fitToOnePage = scaleModeFit && fitWText.toIntOrNull() == 1 && fitHText.toIntOrNull() == 1,
            fitScalePct = (scalePctText.toIntOrNull() ?: initial.fitScalePct).coerceIn(10, 400),
            fitWidthPages = if (scaleModeFit) (fitWText.toIntOrNull() ?: 1).coerceIn(0, 10) else 0,
            fitHeightPages = if (scaleModeFit) (fitHText.toIntOrNull() ?: 1).coerceIn(0, 10) else 0,
            marginPreset = marginPreset,
            leftIn = (left.toFloatOrNull() ?: initial.leftIn).coerceIn(0.1f, 2.5f),
            rightIn = (right.toFloatOrNull() ?: initial.rightIn).coerceIn(0.1f, 2.5f),
            topIn = (top.toFloatOrNull() ?: initial.topIn).coerceIn(0.1f, 2.5f),
            bottomIn = (bottom.toFloatOrNull() ?: initial.bottomIn).coerceIn(0.1f, 2.5f),
            headerIn = (headerIn.toFloatOrNull() ?: initial.headerIn).coerceIn(0.0f, 1.5f),
            footerIn = (footerIn.toFloatOrNull() ?: initial.footerIn).coerceIn(0.0f, 1.5f),
            headerText = headerText,
            footerText = footerText,
            printArea = printArea.trim().ifBlank { null },
            printTitleRows = cleanRows,
            printTitleCols = cleanCols,
            repeatHeaderRow = cleanRows.isNotBlank(),
            repeatHeaderCol = cleanCols.isNotBlank(),
            printGridlines = printGridlines,
            printHeadings = printHeadings,
            pageOrder = order
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(p.elevatedBg)
                .border(0.7.dp, p.divider, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Dialog Title
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Page Setup", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = p.textMuted, modifier = Modifier.size(19.dp).clickable(onClick = onDismiss))
            }

            // Desktop Excel-style tab strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.inputBg)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val sel = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) p.elevatedBg else Color.Transparent)
                            .border(if (sel) 0.7.dp else 0.dp, if (sel) p.sheetsGreen.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(6.dp))
                            .clickable { activeTab = idx }
                            .padding(vertical = 7.dp)
                            .testTag("page_setup_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) p.sheetsGreen else p.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Tab body content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(255.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        // Page Tab: Orientation, Scaling, Paper Size
                        Text("Orientation", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("Portrait", "Landscape").forEach { mode ->
                                val sel = orientation.equals(mode, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (sel) p.sheetsGreen.copy(alpha = 0.14f) else p.inputBg)
                                        .border(if (sel) 1.dp else 0.6.dp, if (sel) p.sheetsGreen else p.divider, RoundedCornerShape(7.dp))
                                        .clickable { orientation = mode }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(if (mode == "Landscape") 18.dp else 12.dp, if (mode == "Landscape") 12.dp else 16.dp)
                                            .background(Color.White, RoundedCornerShape(1.5.dp))
                                            .border(1.dp, if (sel) p.sheetsGreen else p.strongDivider, RoundedCornerShape(1.5.dp))
                                    )
                                    Text(mode, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = p.textPrimary)
                                }
                            }
                        }

                        Text("Paper size", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(p.inputBg)
                                    .border(0.7.dp, p.divider, RoundedCornerShape(7.dp))
                                    .clickable { showPaperMenu = true }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(paperSize, fontSize = 12.sp, color = p.textPrimary)
                                Icon(Icons.Outlined.KeyboardArrowDown, null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(expanded = showPaperMenu, onDismissRequest = { showPaperMenu = false }, containerColor = p.elevatedBg) {
                                listOf("A4", "Letter", "Legal", "A5", "A3").forEach { sz ->
                                    WsMenuItem(sz, { paperSize = sz; showPaperMenu = false }, selected = sz.equals(paperSize, true))
                                }
                            }
                        }

                        Text("Scaling", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { scaleModeFit = false }) {
                            RadioButton(selected = !scaleModeFit, onClick = { scaleModeFit = false }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                            Text("Adjust to", fontSize = 11.5.sp, color = p.textPrimary, modifier = Modifier.width(66.dp))
                            OutlinedTextField(
                                value = scalePctText,
                                onValueChange = { scalePctText = it.filter(Char::isDigit).take(3) },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 11.5.sp, color = p.textPrimary),
                                modifier = Modifier.width(68.dp).height(48.dp)
                            )
                            Text(" % normal", fontSize = 11.sp, color = p.textSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { scaleModeFit = true }) {
                            RadioButton(selected = scaleModeFit, onClick = { scaleModeFit = true }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                            Text("Fit to", fontSize = 11.5.sp, color = p.textPrimary, modifier = Modifier.width(42.dp))
                            OutlinedTextField(
                                value = fitWText,
                                onValueChange = { fitWText = it.filter(Char::isDigit).take(2) },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 11.5.sp, color = p.textPrimary),
                                modifier = Modifier.width(52.dp).height(48.dp)
                            )
                            Text(" W × ", fontSize = 11.sp, color = p.textSecondary)
                            OutlinedTextField(
                                value = fitHText,
                                onValueChange = { fitHText = it.filter(Char::isDigit).take(2) },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 11.5.sp, color = p.textPrimary),
                                modifier = Modifier.width(52.dp).height(48.dp)
                            )
                            Text(" H", fontSize = 11.sp, color = p.textSecondary)
                        }
                    }

                    1 -> {
                        // Margins Tab: Preset dropdown + 6 numeric margin fields
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(p.inputBg)
                                    .border(0.7.dp, p.divider, RoundedCornerShape(7.dp))
                                    .clickable { showMarginMenu = true }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Preset: $marginPreset", fontSize = 11.5.sp, color = p.textPrimary)
                                Icon(Icons.Outlined.KeyboardArrowDown, null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(expanded = showMarginMenu, onDismissRequest = { showMarginMenu = false }, containerColor = p.elevatedBg) {
                                listOf(
                                    "Normal" to listOf("0.7", "0.7", "0.75", "0.75"),
                                    "Narrow" to listOf("0.25", "0.25", "0.35", "0.35"),
                                    "Wide" to listOf("1.0", "1.0", "1.0", "1.0")
                                ).forEach { (preset, vals) ->
                                    WsMenuItem(preset, {
                                        marginPreset = preset
                                        left = vals[0]; right = vals[1]; top = vals[2]; bottom = vals[3]
                                        showMarginMenu = false
                                    }, selected = marginPreset == preset)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                WsMarginRow("Top (in):", top) { top = it; marginPreset = "Custom" }
                                WsMarginRow("Left (in):", left) { left = it; marginPreset = "Custom" }
                                WsMarginRow("Header:", headerIn) { headerIn = it }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                WsMarginRow("Bottom:", bottom) { bottom = it; marginPreset = "Custom" }
                                WsMarginRow("Right:", right) { right = it; marginPreset = "Custom" }
                                WsMarginRow("Footer:", footerIn) { footerIn = it }
                            }
                        }
                    }

                    2 -> {
                        // Header / Footer Tab
                        Text("Custom Header", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        OutlinedTextField(
                            value = headerText,
                            onValueChange = { headerText = it },
                            placeholder = { Text("Sheet title, date, or company", fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = p.textPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("&Sheet", "&Date", "&Title").forEach { token ->
                                Text(
                                    token,
                                    fontSize = 10.sp,
                                    color = p.sheetsGreen,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(p.sheetsGreen.copy(alpha = 0.12f))
                                        .clickable { headerText = (headerText + " $token").trim() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text("Custom Footer", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        OutlinedTextField(
                            value = footerText,
                            onValueChange = { footerText = it },
                            placeholder = { Text("Page &P of &N  •  Shree Office", fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = p.textPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> {
                        // Sheet Tab: Print Area, Print Titles, Print Options, Page Order (matching Excel video)
                        WsMarginRow("Print area:", printArea, placeholder = "e.g. A1:F20") { printArea = it }
                        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                        Text("Print titles", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                        WsMarginRow("Rows to repeat at top:", titleRows, placeholder = "e.g. 1:1") { titleRows = it }
                        WsMarginRow("Columns to repeat at left:", titleCols, placeholder = "e.g. A:A") { titleCols = it }
                        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                        Text("Print", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { printGridlines = !printGridlines }) {
                                Checkbox(checked = printGridlines, onCheckedChange = { printGridlines = it }, colors = CheckboxDefaults.colors(checkedColor = p.sheetsGreen))
                                Text("Gridlines", fontSize = 11.5.sp, color = p.textPrimary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { printHeadings = !printHeadings }) {
                                Checkbox(checked = printHeadings, onCheckedChange = { printHeadings = it }, colors = CheckboxDefaults.colors(checkedColor = p.sheetsGreen))
                                Text("Row & col headings", fontSize = 11.5.sp, color = p.textPrimary)
                            }
                        }
                        Text("Page order", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { order = WsPageOrder.DOWN_THEN_OVER }) {
                                    RadioButton(selected = order == WsPageOrder.DOWN_THEN_OVER, onClick = { order = WsPageOrder.DOWN_THEN_OVER }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                                    Text("Down, then over", fontSize = 11.5.sp, color = p.textPrimary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { order = WsPageOrder.OVER_THEN_DOWN }) {
                                    RadioButton(selected = order == WsPageOrder.OVER_THEN_DOWN, onClick = { order = WsPageOrder.OVER_THEN_DOWN }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                                    Text("Over, then down", fontSize = 11.5.sp, color = p.textPrimary)
                                }
                            }
                            WsPageOrderDiagram(downThenOver = order == WsPageOrder.DOWN_THEN_OVER, size = 44.dp)
                        }
                    }
                }
            }

            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (onOpenPrintPreview != null) {
                    OutlinedButton(
                        onClick = {
                            onApply(buildResult())
                            onOpenPrintPreview()
                        },
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.testTag("page_setup_preview_btn")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, tint = p.sheetsGreen, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Preview", fontSize = 11.5.sp, color = p.textPrimary)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(7.dp)) {
                        Text("Cancel", fontSize = 11.5.sp, color = p.textPrimary)
                    }
                    Button(
                        onClick = { onApply(buildResult()) },
                        shape = RoundedCornerShape(7.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White),
                        modifier = Modifier.testTag("page_setup_ok_btn")
                    ) {
                        Text("OK", fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun WsMarginRow(
    label: String,
    value: String,
    placeholder: String = "",
    onChange: (String) -> Unit
) {
    val p = LocalWsPalette.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.sp, color = p.textSecondary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder, fontSize = 10.sp) }) else null,
            singleLine = true,
            textStyle = TextStyle(fontSize = 11.5.sp, color = p.textPrimary),
            modifier = Modifier.width(96.dp).height(48.dp)
        )
    }
}
