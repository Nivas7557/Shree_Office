package shree.office.worksuite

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
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import shree.office.engine.PrintEngine
import shree.office.model.SheetCell
import shree.office.model.Worksheet
import shree.office.ui.components.CrystalFloatingPopup
import shree.office.ui.components.LocalGlassPopupsEnabled
import shree.office.ui.components.LocalTapAgainContextEnabled
import shree.office.ui.components.springPressScale
import shree.office.ui.theme.LocalCrystalTheme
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
    onJumpToCell: ((String) -> Unit)? = null,
    onFocusChanged: (Boolean) -> Unit = {},
    onEscKey: () -> Unit = {},
    onTabKey: () -> Unit = {},
    showFormulaKeyboardBtn: Boolean = true
) {
    val p = LocalWsPalette.current
    var showJumpDialog by remember { mutableStateOf(false) }
    var showQuickKeys by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().background(p.surfaceBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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

            Box(
                Modifier.minimumInteractiveComponentSize().size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onCancel),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = p.textMuted, modifier = Modifier.size(15.dp))
            }
            Box(
                Modifier.minimumInteractiveComponentSize().size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onCommit),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Check, contentDescription = "Enter", tint = p.sheetsGreen, modifier = Modifier.size(15.dp))
            }
            Box(
                Modifier.minimumInteractiveComponentSize().size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onInsertFx),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown) {
                                when (ev.key) {
                                    Key.Escape -> { onEscKey(); true }
                                    Key.Tab -> { onTabKey(); true }
                                    else -> false
                                }
                            } else false
                        }
                        .testTag("ws_formula_input")
                )
            }

            // Optional quick formula symbol keypad toggle configured in Ribbon Settings
            if (showFormulaKeyboardBtn) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (showQuickKeys) p.sheetsPillBg else p.inputBg)
                        .border(0.8.dp, if (showQuickKeys) p.sheetsGreen else p.inputBorder, RoundedCornerShape(6.dp))
                        .clickable { showQuickKeys = !showQuickKeys }
                        .testTag("ws_formula_keypad_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = if (showQuickKeys) "Hide formula symbols" else "Show formula symbols",
                        tint = if (showQuickKeys) p.sheetsGreen else p.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = showFormulaKeyboardBtn && showQuickKeys) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("=", "(", ")", ":", ",", "$", "\"", "+", "-", "*", "/").forEach { token ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(p.hoverBg)
                            .border(0.6.dp, p.inputBorder, RoundedCornerShape(6.dp))
                            .clickable { onFormulaChange(formulaText + token) }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(token, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = p.divider)
    }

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
    escDismissSignal: Int = 0,
    onContextMenuOpenChanged: ((Boolean) -> Unit)? = null,
    onEscKey: (() -> Unit)? = null,
    onTabKey: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val density = LocalDensity.current
    val tapAgainEnabled = LocalTapAgainContextEnabled.current
    val effectiveRowRange = selectedRowRange ?: selectedFullRow?.let { it..it }
    val effectiveColRange = selectedColRange ?: selectedFullCol?.let { it..it }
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

    LaunchedEffect(escDismissSignal) {
        if (escDismissSignal > 0) {
            contextCell = null
            contextRow = null
            contextCol = null
            openFilterCol = null
            openValidationKey = null
        }
    }

    LaunchedEffect(contextCell, contextRow, contextCol, openFilterCol, openValidationKey) {
        onContextMenuOpenChanged?.invoke(
            contextCell != null || contextRow != null || contextCol != null || openFilterCol != null || openValidationKey != null
        )
    }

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

    // Determine visible rows based on real Filter (anchored at filterHeaderRow) / Slicer / Collapsed Group
    val visibleRows = remember(numRows, sheet.cells, sheet.hasFilter, sheet.filterHeaderRow, sheet.filterColumn, sheet.filterValue, sheet.filterQuery, sheet.slicerColumn, sheet.groupedRows, sheet.groupCollapsed, evaluatedValues) {
        val activeCol = sheet.filterColumn ?: sheet.slicerColumn
        val headerCutoff = if (sheet.hasFilter) sheet.filterHeaderRow else 0
        (0 until numRows).filter { r ->
            if (sheet.groupCollapsed && r in sheet.groupedRows) return@filter false
            if (r <= headerCutoff) return@filter true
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
            val hasFullSelection = selectedFullRow != null || selectedFullCol != null || selectAll
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E3A8A).copy(alpha = if (p.isDark) 0.36f else 0.10f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.InsertPageBreak, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(13.dp))
                    Text(
                        text = "${breakPlan.pageLabel} • Drag blue bars",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (p.isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (hasFullSelection && onClearSelection != null) {
                        Text(
                            text = "Clear Sel",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFF2563EB))
                                .clickable { onClearSelection() }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    if (onAddPageBreakAt != null) {
                        Text(
                            text = "+ Break",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (p.isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFF2563EB).copy(alpha = 0.14f))
                                .border(0.6.dp, Color(0xFF2563EB).copy(alpha = 0.45f), RoundedCornerShape(5.dp))
                                .clickable { onAddPageBreakAt(true, selectedRow) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    if (onResetPageBreaks != null) {
                        Text(
                            text = "Reset",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.textSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(p.inputBg)
                                .border(0.55.dp, p.divider, RoundedCornerShape(5.dp))
                                .clickable { onResetPageBreaks() }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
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
                                val rawColW = sheet.colWidthsDp[c] ?: defaultColW
                                val colW = (rawColW * scale).dp
                                val isInBlueColRange = effectiveColRange != null && c in effectiveColRange
                                val isSelectedCol = c == selectedCol || isInBlueColRange || selectAll
                                val isFullBlueCol = isInBlueColRange || selectAll
                                val isColLastHandle = effectiveColRange != null && c == effectiveColRange.last
                                val isColBreakEdge = viewMode == WsSheetViewMode.PAGE_BREAK &&
                                    (c in breakPlan.manualColBreakAfter || c in breakPlan.autoColBreakAfter || c in breakPlan.paperEdgeCols)
                                var colDragAccumPx by remember(c) { mutableFloatStateOf(0f) }
                                val latestRawColW by rememberUpdatedState(rawColW)
                                val latestColRange by rememberUpdatedState(effectiveColRange)
                                Box(
                                    contentAlignment = Alignment.BottomCenter,
                                    modifier = Modifier.zIndex(if (isColLastHandle || isColBreakEdge) 3f else 0f)
                                ) {
                                    Box(modifier = Modifier.width(colW).height(colHeaderHeightDp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    when {
                                                        isFullBlueCol -> Color(0xFF2563EB).copy(alpha = if (p.isDark) 0.35f else 0.18f)
                                                        isSelectedCol -> p.gridHeaderSelectedBg
                                                        else -> p.gridHeaderBg
                                                    }
                                                )
                                                .border(
                                                    width = if (isFullBlueCol) 1.dp else 0.5.dp,
                                                    color = if (isFullBlueCol) Color(0xFF2563EB) else p.gridLine
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        if (tapAgainEnabled && effectiveColRange != null && c in effectiveColRange && effectiveColRange.first == effectiveColRange.last) {
                                                            contextCol = c
                                                        } else {
                                                            onSelectCol(c)
                                                        }
                                                    },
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
                                                color = when {
                                                    isFullBlueCol -> Color(0xFF1D4ED8)
                                                    isSelectedCol -> p.sheetsGreen
                                                    else -> p.gridTextSecondary
                                                }
                                            )
                                        }
                                        // Live <|> Resize Arrow Pill & WPS Multi-Select Blue Grab Dot on selected col edge
                                        if (isColLastHandle && !isColBreakEdge) {
                                            if (onSetColWidth != null) {
                                                var resizeStartW by remember(c) { mutableFloatStateOf(rawColW) }
                                                var resizeAccumPx by remember(c) { mutableFloatStateOf(0f) }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(top = 1.dp, end = 1.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0xFF2563EB).copy(alpha = 0.90f))
                                                        .border(0.6.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                                        .combinedClickable(
                                                            onClick = {},
                                                            onDoubleClick = { onColAction("AUTOFIT", c) }
                                                        )
                                                        .pointerInput(c, scale) {
                                                            detectHorizontalDragGestures(
                                                                onDragStart = {
                                                                    resizeStartW = latestRawColW
                                                                    resizeAccumPx = 0f
                                                                },
                                                                onHorizontalDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    resizeAccumPx += dragAmount
                                                                    val deltaDp = resizeAccumPx / density.density / scale
                                                                    onSetColWidth(c, (resizeStartW + deltaDp).coerceIn(36f, 280f))
                                                                }
                                                            )
                                                        }
                                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                                        .testTag("ws_col_resize_arrows_$c"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "‹|›",
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color.White,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                            if (onSelectColRange != null) {
                                                var selAnchor by remember(c) { mutableIntStateOf(c) }
                                                var selAccumPx by remember(c) { mutableFloatStateOf(0f) }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .size(16.dp)
                                                        .pointerInput(c, numCols, scale) {
                                                            detectHorizontalDragGestures(
                                                                onDragStart = {
                                                                    selAnchor = latestColRange?.first ?: c
                                                                    selAccumPx = 0f
                                                                },
                                                                onHorizontalDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    selAccumPx += dragAmount
                                                                    val stepPx = with(density) { (latestRawColW * scale).dp.toPx() }.coerceAtLeast(28f)
                                                                    val deltaCols = (selAccumPx / stepPx).roundToInt()
                                                                    val endCol = (c + deltaCols).coerceIn(0, (numCols - 1).coerceAtLeast(0))
                                                                    onSelectColRange(minOf(selAnchor, endCol)..maxOf(selAnchor, endCol))
                                                                }
                                                            )
                                                        }
                                                        .testTag("ws_col_drag_handle_$c"),
                                                    contentAlignment = Alignment.BottomEnd
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(end = 1.dp, bottom = 1.dp)
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xFF2563EB))
                                                            .border(1.4.dp, Color.White, CircleShape)
                                                    )
                                                }
                                            }
                                        }
                                        // Draggable blue vertical page break grip in Page Break Preview
                                        if (isColBreakEdge && onUpdatePageBreak != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .width(12.dp)
                                                    .fillMaxHeight()
                                                    .pointerInput(c, numCols, scale) {
                                                        detectHorizontalDragGestures(
                                                            onDragStart = { colDragAccumPx = 0f },
                                                            onHorizontalDrag = { change, dragAmount ->
                                                                change.consume()
                                                                colDragAccumPx += dragAmount
                                                            },
                                                            onDragEnd = {
                                                                val stepPx = with(density) { ((sheet.colWidthsDp[c] ?: defaultColW) * scale).dp.toPx() }.coerceAtLeast(24f)
                                                                val deltaCols = (colDragAccumPx / stepPx).roundToInt()
                                                                if (deltaCols != 0) {
                                                                    val target = (c + deltaCols).coerceIn(0, (numCols - 1).coerceAtLeast(0))
                                                                    onUpdatePageBreak(false, c, target)
                                                                }
                                                                colDragAccumPx = 0f
                                                            }
                                                        )
                                                    },
                                                contentAlignment = Alignment.CenterEnd
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(6.dp)
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(Color(0xFF2563EB)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(Modifier.width(1.5.dp).height(10.dp).background(Color.White.copy(alpha = 0.9f), CircleShape))
                                                }
                                            }
                                        }
                                    }
                                    CrystalFloatingPopup(expanded = contextCol == c, onDismissRequest = { contextCol = null }) {
                                        var insCols by remember(contextCol, lastInsertColCount) { mutableStateOf(lastInsertColCount.coerceIn(1, 99)) }
                                        var colWVal by remember(contextCol, c) { mutableStateOf((sheet.colWidthsDp[c] ?: defaultColW).roundToInt()) }
                                        // Top compact icon+label strip
                                        Row(
                                            modifier = Modifier.width(236.dp).padding(horizontal = 6.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (hasClipboard) {
                                                WsContextMiniAction(Icons.Outlined.ContentPaste, "Paste", p.textPrimary) { onColAction("PASTE_COL", c); contextCol = null }
                                            }
                                            WsContextMiniAction(Icons.Outlined.SwapVert, "A→Z", p.textPrimary) { onColAction("SORT_ASC", c); contextCol = null }
                                            WsContextMiniAction(Icons.Outlined.SwapVert, "Z→A", p.textPrimary) { onColAction("SORT_DESC", c); contextCol = null }
                                            WsContextMiniAction(Icons.Outlined.DeleteOutline, "Clear", p.textPrimary) { onColAction("CLEAR", c); contextCol = null }
                                            WsContextMiniAction(Icons.Outlined.Remove, "Del", Color(0xFFDC2626)) { onColAction("DELETE", c); contextCol = null }
                                        }
                                        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                                        // Inline Insert - [N] + Col(s) row
                                        WsInlineStepperActionRow(
                                            label = "Insert",
                                            unit = "Col(s)",
                                            value = insCols,
                                            minVal = 1,
                                            maxVal = 99,
                                            accent = p.sheetsGreen,
                                            onValueChange = { insCols = it },
                                            onApply = {
                                                if (onInsertColsCount != null) onInsertColsCount(c, insCols)
                                                else repeat(insCols) { onColAction("INSERT_LEFT", c) }
                                                contextCol = null
                                            }
                                        )
                                        // Inline editable Width - [dp] + stepper
                                        WsInlineStepperActionRow(
                                            label = "Width",
                                            unit = "dp",
                                            value = colWVal,
                                            minVal = 36,
                                            maxVal = 280,
                                            accent = p.themeAccent,
                                            onValueChange = { next ->
                                                colWVal = next
                                                if (onSetColWidth != null) onSetColWidth(c, next.toFloat())
                                            },
                                            onApply = {
                                                if (onSetColWidth != null) onSetColWidth(c, colWVal.toFloat())
                                                contextCol = null
                                            }
                                        )
                                        WsHybridMenuItem(Icons.Outlined.Tune, "AutoFit Column", p.textPrimary) { onColAction("AUTOFIT", c); contextCol = null }
                                        if (onClearSelection != null && (effectiveColRange != null || selectAll)) {
                                            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                                            WsHybridMenuItem(Icons.Outlined.Close, "Clear Selection", Color(0xFF2563EB)) { onClearSelection(); contextCol = null }
                                        }
                                    }
                                    CrystalFloatingPopup(expanded = openFilterCol == c, onDismissRequest = { openFilterCol = null }) {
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
                                val rawRowH = sheet.rowHeightsDp[r] ?: defaultRowH
                                val rowH = (rawRowH * scale).dp
                                val isInBlueRowRange = effectiveRowRange != null && r in effectiveRowRange
                                val isSelectedRow = r == selectedRow || isInBlueRowRange || selectAll
                                val isFullBlueRow = isInBlueRowRange || selectAll
                                val isRowLastHandle = effectiveRowRange != null && r == effectiveRowRange.last
                                val isGrouped = r in sheet.groupedRows
                                val isRowBreakEdge = viewMode == WsSheetViewMode.PAGE_BREAK &&
                                    (r in breakPlan.manualRowBreakAfter || r in pageSetup.pageBreaks || r in breakPlan.autoRowBreakAfter || r in breakPlan.paperEdgeRows)
                                var rowDragAccumPx by remember(r) { mutableFloatStateOf(0f) }
                                val latestRawRowH by rememberUpdatedState(rawRowH)
                                val latestRowRange by rememberUpdatedState(effectiveRowRange)
                                Box(
                                    contentAlignment = Alignment.CenterEnd,
                                    modifier = Modifier.zIndex(if (isRowLastHandle || isRowBreakEdge) 3f else 0f)
                                ) {
                                    Box(modifier = Modifier.width(rowHeaderWidthDp).height(rowH)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    when {
                                                        isFullBlueRow -> Color(0xFF2563EB).copy(alpha = if (p.isDark) 0.35f else 0.18f)
                                                        isSelectedRow -> p.gridHeaderSelectedBg
                                                        else -> p.gridHeaderBg
                                                    }
                                                )
                                                .border(
                                                    width = if (isFullBlueRow) 1.dp else 0.5.dp,
                                                    color = if (isFullBlueRow) Color(0xFF2563EB) else p.gridLine
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        if (tapAgainEnabled && effectiveRowRange != null && r in effectiveRowRange && effectiveRowRange.first == effectiveRowRange.last) {
                                                            contextRow = r
                                                        } else {
                                                            onSelectRow(r)
                                                        }
                                                    },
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
                                                    color = when {
                                                        isFullBlueRow -> Color(0xFF1D4ED8)
                                                        isSelectedRow -> p.sheetsGreen
                                                        else -> p.gridTextSecondary
                                                    }
                                                )
                                            }
                                        }
                                        // Live ^v Resize Arrow Pill & WPS Multi-Select Blue Grab Dot on selected row edge
                                        if (isRowLastHandle && !isRowBreakEdge) {
                                            if (onSetRowHeight != null) {
                                                var resizeStartH by remember(r) { mutableFloatStateOf(rawRowH) }
                                                var resizeAccumPx by remember(r) { mutableFloatStateOf(0f) }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(start = 1.dp, bottom = 1.dp)
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(Color(0xFF2563EB).copy(alpha = 0.90f))
                                                        .border(0.6.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(5.dp))
                                                        .combinedClickable(
                                                            onClick = {},
                                                            onDoubleClick = { onSetRowHeight(r, defaultRowH) }
                                                        )
                                                        .pointerInput(r, scale) {
                                                            detectVerticalDragGestures(
                                                                onDragStart = {
                                                                    resizeStartH = latestRawRowH
                                                                    resizeAccumPx = 0f
                                                                },
                                                                onVerticalDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    resizeAccumPx += dragAmount
                                                                    val deltaDp = resizeAccumPx / density.density / scale
                                                                    onSetRowHeight(r, (resizeStartH + deltaDp).coerceIn(16f, 140f))
                                                                }
                                                            )
                                                        }
                                                        .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                                        .testTag("ws_row_resize_arrows_$r"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "⇅",
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color.White,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                            if (onSelectRowRange != null) {
                                                var selAnchor by remember(r) { mutableIntStateOf(r) }
                                                var selAccumPx by remember(r) { mutableFloatStateOf(0f) }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .size(15.dp)
                                                        .pointerInput(r, numRows, scale) {
                                                            detectVerticalDragGestures(
                                                                onDragStart = {
                                                                    selAnchor = latestRowRange?.first ?: r
                                                                    selAccumPx = 0f
                                                                },
                                                                onVerticalDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    selAccumPx += dragAmount
                                                                    val stepPx = with(density) { (latestRawRowH * scale).dp.toPx() }.coerceAtLeast(18f)
                                                                    val deltaRows = (selAccumPx / stepPx).roundToInt()
                                                                    val endRow = (r + deltaRows).coerceIn(0, (numRows - 1).coerceAtLeast(0))
                                                                    onSelectRowRange(minOf(selAnchor, endRow)..maxOf(selAnchor, endRow))
                                                                }
                                                            )
                                                        }
                                                        .testTag("ws_row_drag_handle_$r"),
                                                    contentAlignment = Alignment.BottomEnd
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(end = 1.dp, bottom = 1.dp)
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xFF2563EB))
                                                            .border(1.4.dp, Color.White, CircleShape)
                                                    )
                                                }
                                            }
                                        }
                                        // Draggable blue horizontal page break grip in Page Break Preview
                                        if (isRowBreakEdge && onUpdatePageBreak != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .height(10.dp)
                                                    .pointerInput(r, numRows, scale) {
                                                        detectVerticalDragGestures(
                                                            onDragStart = { rowDragAccumPx = 0f },
                                                            onVerticalDrag = { change, dragAmount ->
                                                                change.consume()
                                                                rowDragAccumPx += dragAmount
                                                            },
                                                            onDragEnd = {
                                                                val stepPx = with(density) { ((sheet.rowHeightsDp[r] ?: defaultRowH) * scale).dp.toPx() }.coerceAtLeast(18f)
                                                                val deltaRows = (rowDragAccumPx / stepPx).roundToInt()
                                                                if (deltaRows != 0) {
                                                                    val target = (r + deltaRows).coerceIn(0, (numRows - 1).coerceAtLeast(0))
                                                                    onUpdatePageBreak(true, r, target)
                                                                }
                                                                rowDragAccumPx = 0f
                                                            }
                                                        )
                                                    },
                                                contentAlignment = Alignment.BottomCenter
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(5.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(Color(0xFF2563EB)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(Modifier.width(12.dp).height(1.5.dp).background(Color.White.copy(alpha = 0.9f), CircleShape))
                                                }
                                            }
                                        }
                                    }
                                    CrystalFloatingPopup(expanded = contextRow == r, onDismissRequest = { contextRow = null }) {
                                        var insRows by remember(contextRow, lastInsertRowCount) { mutableStateOf(lastInsertRowCount.coerceIn(1, 99)) }
                                        var rowHVal by remember(contextRow, r) { mutableStateOf((sheet.rowHeightsDp[r] ?: defaultRowH).roundToInt()) }
                                        // Top compact icon+label strip
                                        Row(
                                            modifier = Modifier.width(236.dp).padding(horizontal = 6.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (hasClipboard) {
                                                WsContextMiniAction(Icons.Outlined.ContentPaste, "Paste", p.textPrimary) { onRowAction("PASTE_ROW", r); contextRow = null }
                                            }
                                            WsContextMiniAction(Icons.Outlined.Add, "Below", p.sheetsGreen) { onRowAction("INSERT_BELOW", r); contextRow = null }
                                            WsContextMiniAction(Icons.Outlined.DeleteOutline, "Clear", p.textPrimary) { onRowAction("CLEAR", r); contextRow = null }
                                            WsContextMiniAction(Icons.Outlined.Remove, "Del", Color(0xFFDC2626)) { onRowAction("DELETE", r); contextRow = null }
                                        }
                                        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                                        // Inline Insert - [N] + Row(s) row
                                        WsInlineStepperActionRow(
                                            label = "Insert",
                                            unit = "Row(s)",
                                            value = insRows,
                                            minVal = 1,
                                            maxVal = 99,
                                            accent = p.sheetsGreen,
                                            onValueChange = { insRows = it },
                                            onApply = {
                                                if (onInsertRowsCount != null) onInsertRowsCount(r, insRows)
                                                else repeat(insRows) { onRowAction("INSERT_ABOVE", r) }
                                                contextRow = null
                                            }
                                        )
                                        // Inline editable Height - [dp] + stepper
                                        WsInlineStepperActionRow(
                                            label = "Height",
                                            unit = "dp",
                                            value = rowHVal,
                                            minVal = 16,
                                            maxVal = 140,
                                            accent = p.themeAccent,
                                            onValueChange = { next ->
                                                rowHVal = next
                                                if (onSetRowHeight != null) onSetRowHeight(r, next.toFloat())
                                            },
                                            onApply = {
                                                if (onSetRowHeight != null) onSetRowHeight(r, rowHVal.toFloat())
                                                contextRow = null
                                            }
                                        )
                                        if (onClearSelection != null && (effectiveRowRange != null || selectAll)) {
                                            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                                            WsHybridMenuItem(Icons.Outlined.Close, "Clear Selection", Color(0xFF2563EB)) { onClearSelection(); contextRow = null }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val colWidthsScaled = remember(numCols, sheet.colWidthsDp, scale) {
                        List(numCols) { cc -> (sheet.colWidthsDp[cc] ?: defaultColW) * scale }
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

                    Box(modifier = Modifier.horizontalScroll(hScroll)) {
                        Column {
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
                                    val inHighlightRange = selectAll ||
                                        (effectiveRowRange != null && r in effectiveRowRange) ||
                                        (effectiveColRange != null && c in effectiveColRange)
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

                                    val outerDimBg = Color(0xFF94A3B8).copy(alpha = 0.28f)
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
                                    val breakOverlayMod = Modifier

                                    val borderMod = when {
                                        isSelected -> Modifier.border(2.dp, p.sheetsGreen)
                                        isPrecedent -> Modifier.border(1.8.dp, blueBreakColor)
                                        isDependent -> Modifier.border(1.8.dp, Color(0xFFD97706))
                                        style?.borderMode == WsBorderMode.THICK_BOX -> Modifier.border(1.6.dp, p.gridTextPrimary)
                                        style?.borderMode == WsBorderMode.ALL || style?.borderAll == true -> Modifier.border(0.9.dp, p.gridTextPrimary.copy(alpha = 0.78f))
                                        style?.borderMode == WsBorderMode.BOTTOM -> Modifier.drawBehind {
                                            drawLine(p.gridTextPrimary, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), strokeWidth = 2f)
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
                                                                } else if (tapAgainEnabled && isSelected && !isInlineEditing && effectiveRowRange == null && effectiveColRange == null && !selectAll) {
                                                                    // Re-tapping an already-selected cell opens its compact crystal bubble
                                                                    contextCell = r to c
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
                                            // Grid canvas stays readable light paper unless cell has dark explicit fill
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
                                                        Text(if (checked) "TRUE" else "FALSE", fontSize = 9.5.sp, color = p.gridTextSecondary)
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
                                                            color = resolvedTextColor
                                                        ),
                                                        cursorBrush = SolidColor(p.sheetsGreen),
                                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                                        keyboardActions = KeyboardActions(onDone = { onCommitInlineEdit() }),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .focusRequester(inlineFocus)
                                                            .onPreviewKeyEvent { ev ->
                                                                if (ev.type == KeyEventType.KeyDown) {
                                                                    when (ev.key) {
                                                                        Key.Escape -> { onEscKey?.invoke(); true }
                                                                        Key.Tab -> { onTabKey?.invoke(); true }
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
                                                            else -> resolvedTextColor
                                                        },
                                                        textAlign = hAlign,
                                                        maxLines = if (style?.wrapText == true) 3 else 1,
                                                        overflow = TextOverflow.Clip,
                                                        modifier = Modifier
                                                            .then(if (sheet.hasFilter && r == sheet.filterHeaderRow) Modifier.padding(end = 15.dp) else Modifier)
                                                            .then(if (rotDeg != 0f) Modifier.rotate(rotDeg) else Modifier)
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
                                            // AutoFilter dropdown arrow anchored directly on filterHeaderRow cells (Excel behavior)
                                            if (sheet.hasFilter && r == sheet.filterHeaderRow) {
                                                val isColFiltered = sheet.filterColumn == c && !sheet.filterValue.isNullOrBlank()
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.CenterEnd)
                                                        .minimumInteractiveComponentSize()
                                                        .size(18.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(if (isColFiltered) p.sheetsGreen else p.surfaceBg.copy(alpha = 0.94f))
                                                        .border(0.7.dp, if (isColFiltered) p.sheetsGreen else p.strongDivider, RoundedCornerShape(4.dp))
                                                        .clickable { openFilterCol = c },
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
                                            // Fill handle dot
                                            if (isSelected && !isInlineEditing) {
                                                Box(Modifier.align(Alignment.BottomEnd).size(5.dp).background(p.sheetsGreen))
                                            }
                                        }

                                        // Data Validation List Picker
                                        CrystalFloatingPopup(
                                            expanded = openValidationKey == key && validation?.type == "LIST",
                                            onDismissRequest = { openValidationKey = null }
                                        ) {
                                            validation?.options?.forEach { opt ->
                                                WsMenuItem(opt, {
                                                    onSetCellValueDirect(r, c, opt)
                                                    openValidationKey = null
                                                }, selected = raw == opt)
                                            }
                                        }

                                        // Hybrid Crystal Glass Cell Menu:
                                        // Top 2 Icon Strips (Clipboard + Quick Format/Colors) + Concise 5-Item Bottom List
                                        CrystalFloatingPopup(
                                            expanded = contextCell == (r to c),
                                            onDismissRequest = { contextCell = null }
                                        ) {
                                            var colorPanel by remember(contextCell) { mutableStateOf<String?>(null) } // "FILL" | "TEXT" | null
                                            var subPanel by remember(contextCell) { mutableStateOf<String?>(null) }   // "INSERT" | "DELETE" | null
                                            var insCnt by remember(contextCell, lastInsertRowCount) { mutableIntStateOf(lastInsertRowCount.coerceIn(1, 99)) }

                                            // Row 1: Clipboard & Painter
                                            Row(
                                                modifier = Modifier
                                                    .width(236.dp)
                                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                WsContextMiniAction(Icons.Outlined.ContentCut, "Cut", p.textPrimary) { onCellAction("CUT", r, c); contextCell = null }
                                                WsContextMiniAction(Icons.Outlined.ContentCopy, "Copy", p.textPrimary) { onCellAction("COPY", r, c); contextCell = null }
                                                WsContextMiniAction(Icons.Outlined.ContentPaste, "Paste", p.textPrimary) { onCellAction("PASTE", r, c); contextCell = null }
                                                WsContextMiniAction(Icons.Outlined.FormatPaint, "Format", p.textPrimary) { onCellAction("PAINTER", r, c); contextCell = null }
                                                WsContextMiniAction(Icons.Outlined.CleaningServices, "Clear", Color(0xFFDC2626)) { onCellAction("CLEAR", r, c); contextCell = null }
                                            }
                                            HorizontalDivider(color = p.divider, thickness = 0.55.dp)
                                            // Row 2: Quick Formatting & Color Toggles
                                            Row(
                                                modifier = Modifier
                                                    .width(236.dp)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                WsContextIconOnlyBtn(Icons.Outlined.Edit, "Edit Cell", p.sheetsGreen) { onStartInlineEdit(r, c); contextCell = null }
                                                WsContextIconOnlyBtn(Icons.Outlined.FormatBold, "Bold", if (style?.bold == true) p.sheetsGreen else p.textPrimary, active = style?.bold == true) { onCellAction("BOLD", r, c) }
                                                WsContextIconOnlyBtn(Icons.Outlined.FormatItalic, "Italic", if (style?.italic == true) p.sheetsGreen else p.textPrimary, active = style?.italic == true) { onCellAction("ITALIC", r, c) }
                                                WsContextIconOnlyBtn(Icons.Outlined.WrapText, "Wrap Text", if (style?.wrapText == true) p.sheetsGreen else p.textPrimary, active = style?.wrapText == true) { onCellAction("WRAP", r, c) }
                                                WsContextIconOnlyBtn(
                                                    Icons.Outlined.FormatColorFill,
                                                    "Fill Color",
                                                    style?.fillColor ?: p.sheetsGreen,
                                                    active = colorPanel == "FILL"
                                                ) { colorPanel = if (colorPanel == "FILL") null else "FILL" }
                                                WsContextIconOnlyBtn(
                                                    Icons.Outlined.FormatColorText,
                                                    "Font Color",
                                                    style?.textColor ?: p.textPrimary,
                                                    active = colorPanel == "TEXT"
                                                ) { colorPanel = if (colorPanel == "TEXT") null else "TEXT" }
                                            }

                                            // Inline Fill / Font Color Swatch Bar
                                            if (colorPanel != null) {
                                                val isFill = colorPanel == "FILL"
                                                val swatches = if (isFill) {
                                                    listOf<Color?>(null, Color(0xFFFEF08A), Color(0xFFDCFCE7), Color(0xFFDBEAFE), Color(0xFFFEE2E2), Color(0xFFF3E8FF), Color(0xFF1E293B))
                                                } else {
                                                    listOf<Color?>(null, Color(0xFF111827), Color(0xFFDC2626), Color(0xFF2563EB), Color(0xFF107C41), Color(0xFFD97706), Color(0xFF7C3AED))
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .width(236.dp)
                                                        .background(p.surfaceBg.copy(alpha = 0.45f))
                                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    swatches.forEach { swatch ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(22.dp)
                                                                .clip(CircleShape)
                                                                .background(swatch ?: p.inputBg)
                                                                .border(
                                                                    width = 1.dp,
                                                                    color = if (swatch == null) Color(0xFFDC2626).copy(alpha = 0.65f) else p.strongDivider,
                                                                    shape = CircleShape
                                                                )
                                                                .clickable {
                                                                    if (isFill) onSetCellFillColor?.invoke(r, c, swatch)
                                                                    else onSetCellTextColor?.invoke(r, c, swatch)
                                                                    colorPanel = null
                                                                    contextCell = null
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (swatch == null) {
                                                                Icon(Icons.Outlined.Close, contentDescription = "Reset color", tint = Color(0xFFDC2626), modifier = Modifier.size(12.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                                            // Concise 5-Item Bottom List (Options 5 Sort/Filter & 6 Comment removed)
                                            WsHybridMenuItem(Icons.Outlined.AddBox, "Insert...", p.sheetsGreen) {
                                                subPanel = if (subPanel == "INSERT") null else "INSERT"
                                            }
                                            if (subPanel == "INSERT") {
                                                Column(
                                                    modifier = Modifier
                                                        .width(236.dp)
                                                        .background(p.surfaceBg.copy(alpha = 0.45f))
                                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text("Count:", fontSize = 10.sp, color = p.textSecondary)
                                                        Box(
                                                            Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)).background(p.inputBg).clickable { insCnt = (insCnt - 1).coerceAtLeast(1) },
                                                            contentAlignment = Alignment.Center
                                                        ) { Icon(Icons.Outlined.Remove, null, tint = p.textPrimary, modifier = Modifier.size(12.dp)) }
                                                        Text("$insCnt", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, modifier = Modifier.padding(horizontal = 4.dp))
                                                        Box(
                                                            Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)).background(p.inputBg).clickable { insCnt = (insCnt + 1).coerceAtMost(99) },
                                                            contentAlignment = Alignment.Center
                                                        ) { Icon(Icons.Outlined.Add, null, tint = p.textPrimary, modifier = Modifier.size(12.dp)) }
                                                    }
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(
                                                            "+ $insCnt Row(s)",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = p.sheetsGreen,
                                                            textAlign = TextAlign.Center,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(p.sheetsGreen.copy(alpha = 0.14f))
                                                                .clickable {
                                                                    if (onInsertRowsCount != null) onInsertRowsCount(r, insCnt)
                                                                    else repeat(insCnt) { onRowAction("INSERT_ABOVE", r) }
                                                                    contextCell = null
                                                                }
                                                                .padding(vertical = 5.dp)
                                                        )
                                                        Text(
                                                            "+ $insCnt Col(s)",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = p.sheetsGreen,
                                                            textAlign = TextAlign.Center,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(p.sheetsGreen.copy(alpha = 0.14f))
                                                                .clickable {
                                                                    if (onInsertColsCount != null) onInsertColsCount(c, insCnt)
                                                                    else repeat(insCnt) { onColAction("INSERT_LEFT", c) }
                                                                    contextCell = null
                                                                }
                                                                .padding(vertical = 5.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            WsHybridMenuItem(Icons.Outlined.DeleteOutline, "Delete...", Color(0xFFDC2626)) {
                                                subPanel = if (subPanel == "DELETE") null else "DELETE"
                                            }
                                            if (subPanel == "DELETE") {
                                                Row(
                                                    modifier = Modifier
                                                        .width(236.dp)
                                                        .background(p.surfaceBg.copy(alpha = 0.45f))
                                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        "Delete Row",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFFDC2626),
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(Color(0xFFDC2626).copy(alpha = 0.12f))
                                                            .clickable { onRowAction("DELETE", r); contextCell = null }
                                                            .padding(vertical = 5.dp)
                                                    )
                                                    Text(
                                                        "Delete Col",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFFDC2626),
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(Color(0xFFDC2626).copy(alpha = 0.12f))
                                                            .clickable { onColAction("DELETE", c); contextCell = null }
                                                            .padding(vertical = 5.dp)
                                                    )
                                                }
                                            }
                                            WsHybridMenuItem(Icons.Outlined.CleaningServices, "Clear Contents", p.textPrimary) {
                                                onCellAction("CLEAR", r, c)
                                                contextCell = null
                                            }
                                            WsHybridMenuItem(Icons.Outlined.FormatShapes, "Format Cells...", p.themeAccent) {
                                                onOpenFormatCells?.invoke(r, c)
                                                contextCell = null
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .width(236.dp)
                                                    .minimumInteractiveComponentSize()
                                                    .clickable {
                                                        onOpenHyperlink?.invoke(r, c)
                                                        contextCell = null
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                                            ) {
                                                Icon(Icons.Outlined.Link, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(15.dp))
                                                Text("Hyperlink...", fontSize = 11.5.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
                                                if (!linkUrl.isNullOrBlank()) {
                                                    Text(
                                                        "Open",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF2563EB),
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(Color(0xFF2563EB).copy(alpha = 0.14f))
                                                            .clickable { onOpenLink(linkUrl); contextCell = null }
                                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        } // End cell Column

                        // Dedicated Interactive Page Break View Overlay (Blue Frame, Centered Page N Watermark, A4P Pill, Capsule & Corner Handles)
                        if (viewMode == WsSheetViewMode.PAGE_BREAK && colLeftOffsetsDp.size > 1 && rowTopOffsetsDp.size > 1) {
                            val minC = breakPlan.printMinCol.coerceIn(0, numCols - 1)
                            val baseMaxC = breakPlan.printMaxCol.coerceIn(minC, numCols - 1)
                            val minVisR = (visibleRowIndexMap[breakPlan.printMinRow] ?: 0).coerceIn(0, visibleRows.lastIndex)
                            val baseMaxVisR = (visibleRowIndexMap[breakPlan.printMaxRow] ?: visibleRows.lastIndex.coerceAtMost(11)).coerceIn(minVisR, visibleRows.lastIndex)

                            var dragAxis by remember { mutableStateOf<String?>(null) } // "RIGHT" | "BOTTOM" | "CORNER"
                            var dragDeltaPx by remember { mutableStateOf(Offset.Zero) }

                            val dragDxDp = with(density) { dragDeltaPx.x.toDp().value }
                            val dragDyDp = with(density) { dragDeltaPx.y.toDp().value }

                            val previewMaxC = remember(dragAxis, dragDxDp, baseMaxC, colLeftOffsetsDp) {
                                if (dragAxis == "RIGHT" || dragAxis == "CORNER") {
                                    val targetRight = (colLeftOffsetsDp[baseMaxC + 1] + dragDxDp).coerceAtLeast(colLeftOffsetsDp[minC + 1])
                                    var best = minC
                                    for (cc in minC until numCols) {
                                        val mid = (colLeftOffsetsDp[cc] + colLeftOffsetsDp[cc + 1]) / 2f
                                        if (targetRight >= mid) best = cc
                                    }
                                    best.coerceIn(minC, numCols - 1)
                                } else baseMaxC
                            }
                            val previewMaxVisR = remember(dragAxis, dragDyDp, baseMaxVisR, rowTopOffsetsDp) {
                                if (dragAxis == "BOTTOM" || dragAxis == "CORNER") {
                                    val targetBottom = (rowTopOffsetsDp[baseMaxVisR + 1] + dragDyDp).coerceAtLeast(rowTopOffsetsDp[minVisR + 1])
                                    var best = minVisR
                                    for (vi in minVisR until visibleRows.size) {
                                        val mid = (rowTopOffsetsDp[vi] + rowTopOffsetsDp[vi + 1]) / 2f
                                        if (targetBottom >= mid) best = vi
                                    }
                                    best.coerceIn(minVisR, visibleRows.lastIndex)
                                } else baseMaxVisR
                            }
                            val previewMaxRowActual = visibleRows[previewMaxVisR]

                            val boxLeftDp = colLeftOffsetsDp[minC].dp
                            val boxRightDp = colLeftOffsetsDp[previewMaxC + 1].dp
                            val boxTopDp = rowTopOffsetsDp[minVisR].dp
                            val boxBottomDp = rowTopOffsetsDp[previewMaxVisR + 1].dp
                            val boxWidthDp = (boxRightDp - boxLeftDp).coerceAtLeast(48.dp)
                            val boxHeightDp = (boxBottomDp - boxTopDp).coerceAtLeast(36.dp)
                            val pbBlue = Color(0xFF2563EB)

                            // 1) Page Chunk Watermarks ("Page 1", "Page 2", ...) + Internal Break Lines
                            breakPlan.rowChunks.forEachIndexed { rIdx, rChunk ->
                                val cTopIdx = visibleRowIndexMap[rChunk.first] ?: return@forEachIndexed
                                val cBotIdx = visibleRowIndexMap[rChunk.last] ?: return@forEachIndexed
                                val chunkTop = rowTopOffsetsDp[cTopIdx].dp
                                val chunkBot = rowTopOffsetsDp[(cBotIdx + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)].dp
                                breakPlan.colChunks.forEachIndexed { cIdx, cChunk ->
                                    val cLeft = colLeftOffsetsDp[cChunk.first.coerceIn(0, numCols - 1)].dp
                                    val cRight = colLeftOffsetsDp[(cChunk.last + 1).coerceIn(1, numCols)].dp
                                    val pgNum = rIdx * breakPlan.colChunks.size + cIdx + 1
                                    Box(
                                        modifier = Modifier
                                            .offset(x = cLeft, y = chunkTop)
                                            .width((cRight - cLeft).coerceAtLeast(40.dp))
                                            .height((chunkBot - chunkTop).coerceAtLeast(24.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Page $pgNum",
                                            fontSize = (22f * scale).coerceIn(14f, 34f).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF334155).copy(alpha = 0.24f),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // 2) Crisp Blue Outer Page Boundary + Internal Break Lines
                            Canvas(
                                modifier = Modifier
                                    .offset(x = boxLeftDp, y = boxTopDp)
                                    .width(boxWidthDp)
                                    .height(boxHeightDp)
                            ) {
                                val strokePx = 2.4.dp.toPx()
                                drawRect(
                                    color = pbBlue,
                                    style = Stroke(width = strokePx)
                                )
                                val dashFx = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                if (dragAxis == null) {
                                    breakPlan.colChunks.dropLast(1).forEach { cChunk ->
                                        val breakX = (colLeftOffsetsDp[(cChunk.last + 1).coerceIn(1, numCols)] - colLeftOffsetsDp[minC]).dp.toPx()
                                        val isManual = cChunk.last in breakPlan.manualColBreakAfter
                                        drawLine(
                                            color = pbBlue,
                                            start = Offset(breakX, 0f),
                                            end = Offset(breakX, size.height),
                                            strokeWidth = if (isManual) strokePx else 1.8.dp.toPx(),
                                            pathEffect = if (isManual) null else dashFx
                                        )
                                    }
                                    breakPlan.rowChunks.dropLast(1).forEach { rChunk ->
                                        val visEnd = (visibleRowIndexMap[rChunk.last] ?: baseMaxVisR) + 1
                                        val breakY = (rowTopOffsetsDp[visEnd.coerceAtMost(rowTopOffsetsDp.lastIndex)] - rowTopOffsetsDp[minVisR]).dp.toPx()
                                        val isManual = rChunk.last in breakPlan.manualRowBreakAfter || rChunk.last in pageSetup.pageBreaks
                                        drawLine(
                                            color = pbBlue,
                                            start = Offset(0f, breakY),
                                            end = Offset(size.width, breakY),
                                            strokeWidth = if (isManual) strokePx else 1.8.dp.toPx(),
                                            pathEffect = if (isManual) null else dashFx
                                        )
                                    }
                                }
                            }

                            // 3) Top-Right Floating Page Info Pill (⚙ A4P • 1pg)
                            Row(
                                modifier = Modifier
                                    .offset(
                                        x = (boxRightDp - 88.dp).coerceAtLeast(boxLeftDp + 6.dp),
                                        y = boxTopDp + 6.dp
                                    )
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xD80F172A))
                                    .border(0.8.dp, pbBlue.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                    .clickable { onCellAction("PAGE_SETUP", selectedRow, selectedCol) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = "Page Setup", tint = Color(0xFF93C5FD), modifier = Modifier.size(11.dp))
                                Text(
                                    text = "${breakPlan.paperShortLabel} • ${breakPlan.totalPages}pg",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }

                            // 4) Right Edge Center Vertical Capsule Handle ("0" shape)
                            Box(
                                modifier = Modifier
                                    .offset(x = boxRightDp - 20.dp, y = boxTopDp + boxHeightDp / 2 - 24.dp)
                                    .size(40.dp, 48.dp)
                                    .pointerInput(minC, baseMaxC, numCols) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { dragAxis = "RIGHT"; dragDeltaPx = Offset.Zero },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragDeltaPx += Offset(dragAmount, 0f)
                                            },
                                            onDragEnd = {
                                                onUpdatePrintAreaBounds?.invoke(breakPlan.printMinRow, previewMaxRowActual, minC, previewMaxC)
                                                dragAxis = null
                                                dragDeltaPx = Offset.Zero
                                            },
                                            onDragCancel = { dragAxis = null; dragDeltaPx = Offset.Zero }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(7.dp)
                                        .height(24.dp)
                                        .shadow(3.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(2.dp, pbBlue, CircleShape)
                                )
                            }

                            // 5) Bottom Edge Center Horizontal Capsule Handle ("0" shape)
                            Box(
                                modifier = Modifier
                                    .offset(x = boxLeftDp + boxWidthDp / 2 - 24.dp, y = boxBottomDp - 20.dp)
                                    .size(48.dp, 40.dp)
                                    .pointerInput(minVisR, baseMaxVisR, visibleRows.size) {
                                        detectVerticalDragGestures(
                                            onDragStart = { dragAxis = "BOTTOM"; dragDeltaPx = Offset.Zero },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragDeltaPx += Offset(0f, dragAmount)
                                            },
                                            onDragEnd = {
                                                onUpdatePrintAreaBounds?.invoke(breakPlan.printMinRow, previewMaxRowActual, minC, previewMaxC)
                                                dragAxis = null
                                                dragDeltaPx = Offset.Zero
                                            },
                                            onDragCancel = { dragAxis = null; dragDeltaPx = Offset.Zero }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(24.dp)
                                        .height(7.dp)
                                        .shadow(3.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(2.dp, pbBlue, CircleShape)
                                )
                            }

                            // 6) Bottom-Right Corner Circular Handle with ⤡ Diagonal Resize Arrow
                            Box(
                                modifier = Modifier
                                    .offset(x = boxRightDp - 20.dp, y = boxBottomDp - 20.dp)
                                    .size(40.dp)
                                    .pointerInput(minC, baseMaxC, minVisR, baseMaxVisR) {
                                        detectDragGestures(
                                            onDragStart = { dragAxis = "CORNER"; dragDeltaPx = Offset.Zero },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragDeltaPx += dragAmount
                                            },
                                            onDragEnd = {
                                                onUpdatePrintAreaBounds?.invoke(breakPlan.printMinRow, previewMaxRowActual, minC, previewMaxC)
                                                dragAxis = null
                                                dragDeltaPx = Offset.Zero
                                            },
                                            onDragCancel = { dragAxis = null; dragDeltaPx = Offset.Zero }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .shadow(4.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(pbBlue)
                                        .border(1.5.dp, Color.White, CircleShape)
                                ) {
                                    val pad = size.width * 0.28f
                                    val end = size.width - pad
                                    drawLine(Color.White, Offset(pad, pad), Offset(end, end), strokeWidth = 1.8f, cap = StrokeCap.Round)
                                    // Top-left arrowhead
                                    drawLine(Color.White, Offset(pad, pad), Offset(pad + 4.5f, pad), strokeWidth = 1.6f, cap = StrokeCap.Round)
                                    drawLine(Color.White, Offset(pad, pad), Offset(pad, pad + 4.5f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                                    // Bottom-right arrowhead
                                    drawLine(Color.White, Offset(end, end), Offset(end - 4.5f, end), strokeWidth = 1.6f, cap = StrokeCap.Round)
                                    drawLine(Color.White, Offset(end, end), Offset(end, end - 4.5f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                                }
                            }

                            // Live Range Pill while dragging Page Break handles
                            if (dragAxis != null) {
                                Text(
                                    text = "${wsColLetter(minC)}${breakPlan.printMinRow + 1}:${wsColLetter(previewMaxC)}${previewMaxRowActual + 1}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier
                                        .offset(x = (boxRightDp - 70.dp).coerceAtLeast(boxLeftDp + 4.dp), y = (boxBottomDp - 34.dp).coerceAtLeast(boxTopDp + 4.dp))
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(pbBlue)
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    } // End horizontalScroll Box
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

// Smart Thumb-Zone Contextual Bottom Bar (appears above Sheet Tab Strip on row/col/all selection)
@Composable
fun WsSelectionContextualBar(
    sheet: WsSheetData,
    evaluatedValues: Map<String, String>,
    selectedRowRange: IntRange?,
    selectedColRange: IntRange?,
    selectAll: Boolean,
    lastInsertRowCount: Int,
    lastInsertColCount: Int,
    hasClipboard: Boolean,
    onInsertRowsCount: (IntRange, Int) -> Unit,
    onInsertColsCount: (IntRange, Int) -> Unit,
    onSetRowHeightRange: (IntRange, Float) -> Unit,
    onSetColWidthRange: (IntRange, Float) -> Unit,
    onAutoFitColRange: (IntRange) -> Unit,
    onSortCol: (Int, Boolean) -> Unit,
    onPasteSelection: () -> Unit,
    onClearSelectionCells: () -> Unit,
    onDeleteSelectionRange: () -> Unit,
    onClearSelectionMode: () -> Unit,
    onToast: (String) -> Unit
) {
    val visible = selectedRowRange != null || selectedColRange != null || selectAll
    val p = LocalWsPalette.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    val clipboard = LocalClipboardManager.current

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut()
    ) {
        val barBg = if (glassEnabled) p.glassPopoverBg else p.elevatedBg
        val rim = if (glassEnabled) p.glassRimColor else p.divider
        val stats = remember(sheet.cells, evaluatedValues, selectedRowRange, selectedColRange, selectAll) {
            sheet.computeRangeMathStats(selectedRowRange, selectedColRange, selectAll, evaluatedValues)
        }
        val titleTag = when {
            selectAll -> "All"
            selectedRowRange != null -> if (selectedRowRange.first == selectedRowRange.last) "Row ${selectedRowRange.first + 1}" else "Rows ${selectedRowRange.first + 1}–${selectedRowRange.last + 1}"
            selectedColRange != null -> if (selectedColRange.first == selectedColRange.last) "Col ${wsColLetter(selectedColRange.first)}" else "Cols ${wsColLetter(selectedColRange.first)}–${wsColLetter(selectedColRange.last)}"
            else -> ""
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(barBg)
                .border(0.7.dp, rim)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Row A: Selection pill + Live Math Stats Pills (tap to copy) + Quick action icons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = titleTag,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF2563EB))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
                if (stats != null) {
                    val statPills = buildList {
                        if (stats.numericCount > 0) {
                            add("SUM ${wsFormatCleanNum(stats.sum)}" to wsFormatCleanNum(stats.sum))
                            add("AVG ${wsFormatCleanNum(stats.avg)}" to wsFormatCleanNum(stats.avg))
                            add("MIN ${wsFormatCleanNum(stats.min)}" to wsFormatCleanNum(stats.min))
                            add("MAX ${wsFormatCleanNum(stats.max)}" to wsFormatCleanNum(stats.max))
                        }
                        add("CNT ${stats.count}" to stats.count.toString())
                    }
                    statPills.forEach { (label, rawVal) ->
                        Text(
                            text = label,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.sheetsGreen,
                            modifier = Modifier
                                .springPressScale()
                                .clip(CircleShape)
                                .background(p.sheetsGreen.copy(alpha = 0.13f))
                                .border(0.55.dp, p.sheetsGreen.copy(alpha = 0.35f), CircleShape)
                                .clickable {
                                    clipboard.setText(AnnotatedString(rawVal))
                                    onToast("Copied $rawVal")
                                }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                if (hasClipboard && !selectAll) {
                    WsThumbBarChip("Paste", p.textPrimary, p.inputBg, onPasteSelection)
                }
                if (selectedColRange != null) {
                    WsThumbBarChip("A→Z", p.textPrimary, p.inputBg) { onSortCol(selectedColRange.first, true) }
                    WsThumbBarChip("Z→A", p.textPrimary, p.inputBg) { onSortCol(selectedColRange.first, false) }
                    WsThumbBarChip("AutoFit", p.sheetsGreen, p.sheetsGreen.copy(alpha = 0.12f)) { onAutoFitColRange(selectedColRange) }
                }
                WsThumbBarChip("Clear", p.textPrimary, p.inputBg, onClearSelectionCells)
                if (!selectAll) {
                    WsThumbBarChip("Del", Color(0xFFDC2626), Color(0xFFDC2626).copy(alpha = 0.12f), onDeleteSelectionRange)
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onClearSelectionMode)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear selection", tint = Color(0xFF2563EB), modifier = Modifier.size(15.dp))
                }
            }

            // Row B: Inline Insert Count & Height/Width steppers when row/col range is active
            if (selectedRowRange != null || selectedColRange != null) {
                val isRow = selectedRowRange != null
                val unit = if (isRow) "Row(s)" else "Col(s)"
                var insCount by remember(selectedRowRange, selectedColRange, lastInsertRowCount, lastInsertColCount) {
                    mutableIntStateOf((if (isRow) lastInsertRowCount else lastInsertColCount).coerceIn(1, 99))
                }
                val initialDim = if (isRow) {
                    (sheet.rowHeightsDp[selectedRowRange!!.first] ?: 24f).roundToInt()
                } else {
                    (sheet.colWidthsDp[selectedColRange!!.first] ?: 74f).roundToInt()
                }
                var dimVal by remember(selectedRowRange, selectedColRange) { mutableIntStateOf(initialDim) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact Insert − [N] + Row(s)/Col(s) [✓]
                    WsCompactBarStepper(
                        prefix = "+$unit",
                        value = insCount,
                        minVal = 1,
                        maxVal = 99,
                        accent = p.sheetsGreen,
                        onValueChange = { insCount = it },
                        onApply = {
                            if (isRow) onInsertRowsCount(selectedRowRange!!, insCount)
                            else onInsertColsCount(selectedColRange!!, insCount)
                        }
                    )
                    // Compact Height/Width − [dp] + [✓]
                    WsCompactBarStepper(
                        prefix = if (isRow) "H dp" else "W dp",
                        value = dimVal,
                        minVal = if (isRow) 16 else 36,
                        maxVal = if (isRow) 140 else 280,
                        accent = p.themeAccent,
                        onValueChange = { nv ->
                            dimVal = nv
                            if (isRow) onSetRowHeightRange(selectedRowRange!!, nv.toFloat())
                            else onSetColWidthRange(selectedColRange!!, nv.toFloat())
                        },
                        onApply = {
                            if (isRow) onSetRowHeightRange(selectedRowRange!!, dimVal.toFloat())
                            else onSetColWidthRange(selectedColRange!!, dimVal.toFloat())
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WsThumbBarChip(label: String, textColor: Color, bg: Color, onClick: () -> Unit) {
    val p = LocalWsPalette.current
    Text(
        text = label,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = textColor,
        modifier = Modifier
            .springPressScale()
            .clip(CircleShape)
            .background(bg)
            .border(0.55.dp, p.divider, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun WsCompactBarStepper(
    prefix: String,
    value: Int,
    minVal: Int,
    maxVal: Int,
    accent: Color,
    onValueChange: (Int) -> Unit,
    onApply: () -> Unit
) {
    val p = LocalWsPalette.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(p.inputBg)
            .border(0.6.dp, p.divider, RoundedCornerShape(9.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(prefix, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary, maxLines = 1)
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(p.surfaceBg)
                .clickable {
                    val nv = (value - 1).coerceIn(minVal, maxVal)
                    text = nv.toString()
                    onValueChange(nv)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Remove, contentDescription = "Decrease $prefix", tint = p.textPrimary, modifier = Modifier.size(12.dp))
        }
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(p.elevatedBg)
                .border(0.5.dp, p.strongDivider, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = text,
                onValueChange = { raw ->
                    val filtered = raw.filter(Char::isDigit).take(3)
                    text = filtered
                    filtered.toIntOrNull()?.let { onValueChange(it.coerceIn(minVal, maxVal)) }
                },
                singleLine = true,
                textStyle = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    val clamped = (text.toIntOrNull() ?: value).coerceIn(minVal, maxVal)
                    text = clamped.toString()
                    onValueChange(clamped)
                    onApply()
                }),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(p.surfaceBg)
                .clickable {
                    val nv = (value + 1).coerceIn(minVal, maxVal)
                    text = nv.toString()
                    onValueChange(nv)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Increase $prefix", tint = p.textPrimary, modifier = Modifier.size(12.dp))
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(accent)
                .clickable {
                    val clamped = (text.toIntOrNull() ?: value).coerceIn(minVal, maxVal)
                    text = clamped.toString()
                    onValueChange(clamped)
                    onApply()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Check, contentDescription = "Apply $prefix", tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}

// Glossy theme-synced Sheet Tabs Strip with Color Swatches, Reorder, Rename, Duplicate, Delete & Jump List!
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WsSheetTabStrip(
    sheets: List<WsSheetData>,
    activeIndex: Int,
    onSelectSheet: (Int) -> Unit,
    onAddSheet: () -> Unit,
    onRenameSheet: (Int) -> Unit = {},
    onDuplicateSheet: (Int) -> Unit = {},
    onDeleteSheet: (Int) -> Unit = {},
    onSetSheetTabColor: (Int, Long?) -> Unit = { _, _ -> },
    onMoveSheet: (Int, Int) -> Unit = { _, _ -> }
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
            CrystalFloatingPopup(expanded = showSheetList, onDismissRequest = { showSheetList = false }) {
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
                val customTabCol = s.tabColorHex?.let { Color(it) }
                val indicatorCol = customTabCol ?: p.sheetsGreen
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (customTabCol != null) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(customTabCol))
                            }
                            Text(
                                text = s.name,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) indicatorCol else p.textSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(2.2.dp)
                                .background(
                                    when {
                                        active -> indicatorCol
                                        customTabCol != null -> customTabCol.copy(alpha = 0.55f)
                                        else -> Color.Transparent
                                    }
                                )
                        )
                    }
                    CrystalFloatingPopup(expanded = tabContextIdx == idx, onDismissRequest = { tabContextIdx = null }) {
                        // Tab accent color dot row
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf<Long?>(null, 0xFF107C41L, 0xFF2563EBL, 0xFFEA580CL, 0xFF7C3AEDL, 0xFFE11D48L).forEach { hex ->
                                val col = hex?.let { Color(it) } ?: p.textMuted
                                val sel = s.tabColorHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (hex == null) p.inputBg else col)
                                        .border(if (sel) 2.dp else 0.8.dp, if (sel) p.textPrimary else p.strongDivider, CircleShape)
                                        .clickable { onSetSheetTabColor(idx, hex); tabContextIdx = null },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (hex == null) {
                                        Box(Modifier.size(6.dp).clip(CircleShape).background(p.textMuted))
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                        if (sheets.size > 1) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (idx > 0) {
                                    WsThumbBarChip("◀ Move", p.textPrimary, p.inputBg) { onMoveSheet(idx, idx - 1); tabContextIdx = null }
                                }
                                if (idx < sheets.lastIndex) {
                                    WsThumbBarChip("Move ▶", p.textPrimary, p.inputBg) { onMoveSheet(idx, idx + 1); tabContextIdx = null }
                                }
                            }
                        }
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

// Glossy theme-synced Bottom Status Bar with centered Reset 100% pill & contextual Esc/Tab keys
@Composable
fun WsStatusBar(
    statusText: String = "Ready",
    viewMode: WsSheetViewMode,
    zoomPercent: Int,
    onSetViewMode: (WsSheetViewMode) -> Unit,
    onZoomChange: (Int) -> Unit,
    slidesViewMode: WsSlidesViewMode? = null,
    onSetSlidesViewMode: ((WsSlidesViewMode) -> Unit)? = null,
    showEditKeys: Boolean = false,
    onEscKey: () -> Unit = {},
    onTabKey: () -> Unit = {}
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
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left section: contextual Esc/Tab edit keys when active, otherwise status text
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AnimatedVisibility(visible = showEditKeys, enter = fadeIn(), exit = fadeOut()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(p.inputBg)
                                .border(0.6.dp, p.strongDivider, RoundedCornerShape(6.dp))
                                .clickable(onClick = onEscKey)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("status_esc_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Esc", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, maxLines = 1)
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .border(0.6.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .clickable(onClick = onTabKey)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("status_tab_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Tab ⇥", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                        }
                    }
                }
                if (!showEditKeys) {
                    Text(
                        text = statusText,
                        fontSize = 10.5.sp,
                        color = p.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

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

            // Right section: view mode icons + compact read-only zoom % label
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
                        Triple(WsSheetViewMode.NORMAL, Icons.Outlined.GridOn, "Normal View"),
                        Triple(WsSheetViewMode.PAGE_BREAK, Icons.Outlined.InsertPageBreak, "Page Break View")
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
                Spacer(Modifier.width(4.dp))
                // Compact read-only zoom % badge (pinch-to-zoom zooms; centered pill resets to 100%)
                Text(
                    text = "$zoomPercent%",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isOutOfResetRange) accent else p.textSecondary,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { if (isOutOfResetRange) onZoomChange(100) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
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
            .width(236.dp)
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

// Compact vertical icon + short label button used in top context menu strips
@Composable
private fun WsContextMiniAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
        Text(label, fontSize = 8.5.sp, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// Compact icon-only toggle/action button for hybrid context menu quick strips
@Composable
private fun WsContextIconOnlyBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    tint: Color,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (active) tint.copy(alpha = 0.14f) else Color.Transparent)
                .border(
                    width = if (active) 0.8.dp else 0.dp,
                    color = if (active) tint.copy(alpha = 0.4f) else Color.Transparent,
                    shape = RoundedCornerShape(7.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = contentDesc, tint = if (active) tint else p.textPrimary, modifier = Modifier.size(16.dp))
        }
    }
}

// Inline editable numeric stepper row for Insert Row(s)/Col(s), Row Height, and Column Width
@Composable
private fun WsInlineStepperActionRow(
    label: String,
    unit: String,
    value: Int,
    minVal: Int,
    maxVal: Int,
    accent: Color,
    onValueChange: (Int) -> Unit,
    onApply: () -> Unit
) {
    val p = LocalWsPalette.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(
        modifier = Modifier
            .width(236.dp)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = p.textPrimary,
            maxLines = 1,
            modifier = Modifier.width(38.dp)
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    val next = (value - 1).coerceIn(minVal, maxVal)
                    text = next.toString()
                    onValueChange(next)
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.surfaceBg)
                    .border(0.6.dp, p.divider, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Remove, contentDescription = "Decrease $label", tint = p.textPrimary, modifier = Modifier.size(14.dp))
            }
        }
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(p.elevatedBg)
                .border(0.8.dp, p.strongDivider, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = text,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() }.take(3)
                    text = filtered
                    filtered.toIntOrNull()?.let { parsed ->
                        onValueChange(parsed.coerceIn(minVal, maxVal))
                    }
                },
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textPrimary,
                    textAlign = TextAlign.Center
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    val clamped = (text.toIntOrNull() ?: value).coerceIn(minVal, maxVal)
                    text = clamped.toString()
                    onValueChange(clamped)
                    onApply()
                }),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
            )
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    val next = (value + 1).coerceIn(minVal, maxVal)
                    text = next.toString()
                    onValueChange(next)
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.surfaceBg)
                    .border(0.6.dp, p.divider, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Increase $label", tint = p.textPrimary, modifier = Modifier.size(14.dp))
            }
        }
        Text(
            unit,
            fontSize = 10.sp,
            color = p.textSecondary,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    val clamped = (text.toIntOrNull() ?: value).coerceIn(minVal, maxVal)
                    text = clamped.toString()
                    onValueChange(clamped)
                    onApply()
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Check, contentDescription = "Apply $label", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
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

    val crystal = LocalCrystalTheme.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    val dialogShape = RoundedCornerShape(18.dp)
    val dialogBg = if (glassEnabled) p.glassPopoverBg else p.elevatedBg

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 360.dp)
                .shadow(14.dp, dialogShape, clip = false)
                .clip(dialogShape)
                .background(dialogBg)
                .then(
                    if (glassEnabled) {
                        Modifier
                            .background(crystal.cardGradient)
                            .border(1.dp, crystal.specularRim, dialogShape)
                    } else {
                        Modifier.border(0.8.dp, p.divider, dialogShape)
                    }
                )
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
                            CrystalFloatingPopup(expanded = showPaperMenu, onDismissRequest = { showPaperMenu = false }) {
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
                            CrystalFloatingPopup(expanded = showMarginMenu, onDismissRequest = { showMarginMenu = false }) {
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
