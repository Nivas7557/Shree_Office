package shree.office.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.engine.EvalValue
import shree.office.engine.FormulaEngine
import shree.office.engine.SpreadsheetUtils
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens

// Desktop MS Excel spreadsheet editor featuring 75+ Formula Engine, Clipboard, Fill Down/Right, Format Painter,
// Merge & Center, Insert/Delete Row & Col, Trace Precedents, Pivot Summary, Data Validation, Remove Duplicates,
// Text-to-Columns, Cell Notes, Freeze Row/Col, Charts & Glossy Roll-Up Ribbons
@Composable
fun SheetsEditorScreen(
    tab: OpenTab,
    openTabs: List<OpenTab>,
    onGoHome: () -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onCloseOpenTab: (String) -> Unit,
    onQuickCreateTab: (OfficeFileType) -> Unit,
    onUpdateWorkbook: (recordUndo: Boolean, transform: (SheetWorkbook) -> SheetWorkbook) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onExportClick: () -> Unit
) {
    val context = LocalContext.current
    val workbook = tab.sheetWorkbook ?: SheetWorkbook()
    val activeSheetIdx = workbook.activeSheetIndex.coerceIn(0, (workbook.sheets.size - 1).coerceAtLeast(0))
    val sheet = workbook.sheets.getOrElse(activeSheetIdx) { Worksheet() }

    // Synchronized horizontal scroll state connecting Column Headers, Frozen Header Row, and Data Rows
    val hScroll = rememberScrollState()

    var selectedRow by remember(tab.tabId, activeSheetIdx) { mutableIntStateOf(0) }
    var selectedCol by remember(tab.tabId, activeSheetIdx) { mutableIntStateOf(0) }
    val activeKey = SpreadsheetUtils.toCellKey(selectedRow, selectedCol)
    val activeCell = sheet.cells[activeKey] ?: SheetCell()

    var formulaDraft by remember(activeKey, activeCell.rawValue) { mutableStateOf(activeCell.rawValue) }
    var ribbonTabIndex by remember { mutableIntStateOf(0) }
    var rollupMenuOpen by remember { mutableStateOf(false) }
    var showFormulasMode by remember { mutableStateOf(false) }
    var tracePrecedents by remember { mutableStateOf(false) }
    var colWidthScale by remember { mutableFloatStateOf(96f) }

    // Clipboard & Format Painter state
    var copiedCell by remember { mutableStateOf<SheetCell?>(null) }
    var painterStyle by remember { mutableStateOf<CellStyle?>(null) }

    // Sub-dialogs
    var showFxPicker by remember { mutableStateOf(false) }
    var showChartDialog by remember { mutableStateOf(false) }
    var requestedChartKind by remember { mutableStateOf(ChartKind.BAR) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showCondFormatDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showRenameSheetDialog by remember { mutableStateOf(false) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var showFindDialog by remember { mutableStateOf(false) }
    var showPivotDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showValidationPicker by remember { mutableStateOf(false) }

    // Re-evaluates all cells across the active worksheet only when worksheet data changes
    val evaluatedMap = remember(workbook.sheets, activeSheetIdx) {
        FormulaEngine.evaluateWorksheet(workbook, activeSheetIdx)
    }

    // Extracts precedent cell keys referenced by the active cell's formula when Trace Precedents is enabled
    val precedentCells = remember(tracePrecedents, activeCell.rawValue) {
        if (!tracePrecedents || !activeCell.rawValue.startsWith("=")) emptySet()
        else extractPrecedentCellKeys(activeCell.rawValue)
    }

    // Helper: updates the active worksheet inside the workbook cleanly
    fun mutateActiveSheet(recordUndo: Boolean = true, transform: (Worksheet) -> Worksheet) {
        onUpdateWorkbook(recordUndo) { wb ->
            wb.copy(sheets = wb.sheets.mapIndexed { idx, ws -> if (idx == activeSheetIdx) transform(ws) else ws })
        }
    }

    // Commits the current Formula Bar draft text into the active cell (enforcing Data Validation if configured)
    fun commitFormula(value: String) {
        val rule = activeCell.validation
        if (rule != null && value.isNotBlank() && !value.startsWith("=")) {
            when (rule.type) {
                "NUMBER_RANGE" -> {
                    val num = value.trim().toDoubleOrNull()
                    if (num == null || (rule.minVal != null && num < rule.minVal) || (rule.maxVal != null && num > rule.maxVal)) {
                        Toast.makeText(context, "Validation failed: enter ${rule.minVal ?: "-∞"} to ${rule.maxVal ?: "∞"}", Toast.LENGTH_SHORT).show()
                        return
                    }
                }
                "LIST" -> {
                    if (rule.allowedValues.isNotEmpty() && rule.allowedValues.none { it.equals(value.trim(), ignoreCase = true) }) {
                        Toast.makeText(context, "Allowed values: ${rule.allowedValues.joinToString(", ")}", Toast.LENGTH_SHORT).show()
                        return
                    }
                }
            }
        }
        mutateActiveSheet(true) { ws ->
            val nextCells = ws.cells.toMutableMap()
            val cur = nextCells[activeKey] ?: SheetCell()
            if (value.isEmpty() && cur.style == CellStyle() && cur.note.isEmpty() && cur.validation == null) nextCells.remove(activeKey)
            else nextCells[activeKey] = cur.copy(rawValue = value)
            ws.copy(cells = nextCells)
        }
    }

    // Updates formatting style of the active cell
    fun mutateActiveCellStyle(transform: (CellStyle) -> CellStyle) {
        mutateActiveSheet(true) { ws ->
            val nextCells = ws.cells.toMutableMap()
            val cur = nextCells[activeKey] ?: SheetCell()
            nextCells[activeKey] = cur.copy(style = transform(cur.style))
            ws.copy(cells = nextCells)
        }
    }

    // One-tap Excel AutoSum: detects contiguous numeric cells directly above the selected cell
    fun performAutoSum() {
        var topRow = selectedRow - 1
        while (topRow >= 0) {
            val k = SpreadsheetUtils.toCellKey(topRow, selectedCol)
            if (evaluatedMap[k]?.toDoubleOrNull() == null) break
            topRow--
        }
        val startRow = (topRow + 1).coerceAtMost(selectedRow - 1).coerceAtLeast(0)
        val formula = if (selectedRow > 0) {
            "=SUM(${SpreadsheetUtils.toCellKey(startRow, selectedCol)}:${SpreadsheetUtils.toCellKey(selectedRow - 1, selectedCol)})"
        } else {
            "=SUM(A1:A5)"
        }
        formulaDraft = formula
        commitFormula(formula)
    }

    // Inserts or deletes a row at selectedRow and shifts all below cells smoothly
    fun insertRowAtSelected() {
        mutateActiveSheet(true) { ws ->
            val shifted = mutableMapOf<String, SheetCell>()
            ws.cells.forEach { (k, cell) ->
                val rc = SpreadsheetUtils.parseCellKey(k) ?: return@forEach
                val newR = if (rc.first >= selectedRow) rc.first + 1 else rc.first
                shifted[SpreadsheetUtils.toCellKey(newR, rc.second)] = cell
            }
            ws.copy(rowCount = (ws.rowCount + 1).coerceAtMost(200), cells = shifted)
        }
    }

    fun deleteRowAtSelected() {
        if (sheet.rowCount <= 2) return
        mutateActiveSheet(true) { ws ->
            val shifted = mutableMapOf<String, SheetCell>()
            ws.cells.forEach { (k, cell) ->
                val rc = SpreadsheetUtils.parseCellKey(k) ?: return@forEach
                when {
                    rc.first < selectedRow -> shifted[k] = cell
                    rc.first > selectedRow -> shifted[SpreadsheetUtils.toCellKey(rc.first - 1, rc.second)] = cell
                }
            }
            ws.copy(rowCount = (ws.rowCount - 1).coerceAtLeast(10), cells = shifted)
        }
    }

    // Inserts or deletes a column at selectedCol and shifts right-hand cells smoothly
    fun insertColAtSelected() {
        mutateActiveSheet(true) { ws ->
            val shifted = mutableMapOf<String, SheetCell>()
            ws.cells.forEach { (k, cell) ->
                val rc = SpreadsheetUtils.parseCellKey(k) ?: return@forEach
                val newC = if (rc.second >= selectedCol) rc.second + 1 else rc.second
                shifted[SpreadsheetUtils.toCellKey(rc.first, newC)] = cell
            }
            ws.copy(colCount = (ws.colCount + 1).coerceAtMost(36), cells = shifted)
        }
    }

    fun deleteColAtSelected() {
        if (sheet.colCount <= 2) return
        mutateActiveSheet(true) { ws ->
            val shifted = mutableMapOf<String, SheetCell>()
            ws.cells.forEach { (k, cell) ->
                val rc = SpreadsheetUtils.parseCellKey(k) ?: return@forEach
                when {
                    rc.second < selectedCol -> shifted[k] = cell
                    rc.second > selectedCol -> shifted[SpreadsheetUtils.toCellKey(rc.first, rc.second - 1)] = cell
                }
            }
            ws.copy(colCount = (ws.colCount - 1).coerceAtLeast(6), cells = shifted)
        }
    }

    // MS Excel Data -> Remove Duplicates on active column (preserving row 0 header)
    fun removeDuplicateRows() {
        var removedCount = 0
        mutateActiveSheet(true) { ws ->
            val maxRow = ws.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: 0
            if (maxRow < 1) return@mutateActiveSheet ws
            val seen = mutableSetOf<String>()
            val keptRows = mutableListOf<Int>()
            for (r in 1..maxRow) {
                val keyVal = (evaluatedMap[SpreadsheetUtils.toCellKey(r, selectedCol)]?.asPlainString() ?: "").trim().lowercase()
                if (keyVal.isEmpty() || seen.add(keyVal)) keptRows.add(r)
                else removedCount++
            }
            val nextCells = mutableMapOf<String, SheetCell>()
            for (c in 0 until ws.colCount) {
                ws.cells[SpreadsheetUtils.toCellKey(0, c)]?.let { nextCells[SpreadsheetUtils.toCellKey(0, c)] = it }
            }
            keptRows.forEachIndexed { idx, oldR ->
                val destR = idx + 1
                for (c in 0 until ws.colCount) {
                    ws.cells[SpreadsheetUtils.toCellKey(oldR, c)]?.let { nextCells[SpreadsheetUtils.toCellKey(destR, c)] = it }
                }
            }
            ws.copy(cells = nextCells)
        }
        Toast.makeText(context, if (removedCount > 0) "Removed $removedCount duplicate row(s)" else "No duplicate rows found", Toast.LENGTH_SHORT).show()
    }

    // MS Excel Data -> Text to Columns splits comma/semicolon/tab delimited text across right-hand cells
    fun splitTextToColumns() {
        val raw = activeCell.rawValue.trim()
        val parts = raw.split(",", ";", "\t").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size <= 1) {
            Toast.makeText(context, "Cell needs comma/semicolon values to split", Toast.LENGTH_SHORT).show()
            return
        }
        mutateActiveSheet(true) { ws ->
            val nextCells = ws.cells.toMutableMap()
            parts.forEachIndexed { offset, token ->
                val c = selectedCol + offset
                if (c < ws.colCount) {
                    val k = SpreadsheetUtils.toCellKey(selectedRow, c)
                    nextCells[k] = (nextCells[k] ?: SheetCell()).copy(rawValue = token)
                }
            }
            ws.copy(cells = nextCells)
        }
        Toast.makeText(context, "Split into ${parts.size} columns", Toast.LENGTH_SHORT).show()
    }

    // Sorts all data rows (preserving row 0 header) ascending or descending by the active column
    fun sortByActiveColumn(ascending: Boolean) {
        mutateActiveSheet(true) { ws ->
            val maxRow = ws.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: 0
            if (maxRow < 1) return@mutateActiveSheet ws
            val rowIndices = (1..maxRow).toList()
            val sortedRows = rowIndices.sortedWith { r1, r2 ->
                val v1 = evaluatedMap[SpreadsheetUtils.toCellKey(r1, selectedCol)] ?: EvalValue.Empty
                val v2 = evaluatedMap[SpreadsheetUtils.toCellKey(r2, selectedCol)] ?: EvalValue.Empty
                val n1 = v1.toDoubleOrNull()
                val n2 = v2.toDoubleOrNull()
                val cmp = if (n1 != null && n2 != null) n1.compareTo(n2)
                else v1.asPlainString().compareTo(v2.asPlainString(), ignoreCase = true)
                if (ascending) cmp else -cmp
            }
            val nextCells = mutableMapOf<String, SheetCell>()
            for (c in 0 until ws.colCount) {
                val k = SpreadsheetUtils.toCellKey(0, c)
                ws.cells[k]?.let { nextCells[k] = it }
            }
            sortedRows.forEachIndexed { newIdx, oldRow ->
                val destRow = newIdx + 1
                for (c in 0 until ws.colCount) {
                    ws.cells[SpreadsheetUtils.toCellKey(oldRow, c)]?.let {
                        nextCells[SpreadsheetUtils.toCellKey(destRow, c)] = it
                    }
                }
            }
            ws.copy(cells = nextCells)
        }
    }

    // Computes quick Excel status bar summary (Sum, Avg & Count) for the active column
    val colQuickSum = remember(evaluatedMap, selectedCol, sheet.rowCount) {
        var sum = 0.0
        var count = 0
        for (r in 0 until sheet.rowCount) {
            val v = evaluatedMap[SpreadsheetUtils.toCellKey(r, selectedCol)]
            if (v is EvalValue.Num) { sum += v.value; count++ }
        }
        if (count > 0) "Col ${SpreadsheetUtils.colIndexToName(selectedCol)}: Sum ${EvalValue.Num(sum).asPlainString()} • Avg ${EvalValue.Num(sum / count).asPlainString()}"
        else "${sheet.name} • Cell $activeKey"
    }

    // Computes visible row indices after applying optional AutoFilter
    val visibleRows = remember(sheet.rowCount, sheet.filterCol, sheet.filterQuery, evaluatedMap) {
        val fCol = sheet.filterCol
        val fQuery = sheet.filterQuery.trim()
        if (fCol == null || fQuery.isEmpty()) (0 until sheet.rowCount).toList()
        else {
            buildList {
                add(0)
                for (r in 1 until sheet.rowCount) {
                    val v = evaluatedMap[SpreadsheetUtils.toCellKey(r, fCol)]?.asPlainString() ?: ""
                    if (v.contains(fQuery, ignoreCase = true)) add(r)
                }
            }
        }
    }

    // Authentic MS Excel Desktop Ribbon Titles
    val excelTabs = remember {
        listOf(
            "Home" to Icons.Default.FormatShapes,
            "Insert" to Icons.Default.AddBox,
            "Formulas" to Icons.Default.Functions,
            "Data" to Icons.Default.FilterList,
            "View" to Icons.Default.Visibility
        )
    }

    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        // Editor Header
        EditorTopActionBar(
            title = tab.fileEntry.title,
            subtitle = colQuickSum,
            accentColor = OfficeTokens.SheetGreen,
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            onSave = onSave,
            onExport = onExportClick,
            extraActionIcon = Icons.Default.BarChart,
            extraActionDesc = "View Live Chart",
            onExtraAction = { showChartDialog = true }
        )

        // Excel Formula Bar (Cell Ref + fx Picker + Monospace Formula Input + Check)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceVariant)
                .border(0.5.dp, colors.outline.copy(alpha = 0.5f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(OfficeTokens.SheetGreen.copy(alpha = 0.18f))
                    .clickable {
                        if (activeCell.validation?.type == "LIST" && activeCell.validation.allowedValues.isNotEmpty()) {
                            showValidationPicker = true
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = activeKey + if (activeCell.validation?.type == "LIST") " ▾" else "",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMonoFamily,
                    color = OfficeTokens.SheetGreen
                )
            }

            IconButton(
                onClick = { showFxPicker = true },
                modifier = Modifier.testTag("sheets_fx_button")
            ) {
                Text("fx", fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, color = OfficeTokens.SheetGreen, fontSize = 15.sp)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.outline.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                BasicTextField(
                    value = formulaDraft,
                    onValueChange = { formulaDraft = it },
                    singleLine = true,
                    cursorBrush = SolidColor(OfficeTokens.SheetGreen),
                    textStyle = TextStyle(
                        color = colors.onSurface,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 13.sp
                    ),
                    decorationBox = { inner ->
                        if (formulaDraft.isEmpty()) {
                            Text("Enter value or =FORMULA(...)", color = colors.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 12.sp)
                        }
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("sheets_formula_input")
                )
            }

            IconButton(
                onClick = { commitFormula(formulaDraft) },
                modifier = Modifier.testTag("sheets_commit_formula_btn")
            ) {
                Icon(Icons.Default.Check, contentDescription = "Apply Formula", tint = OfficeTokens.SheetGreen)
            }
        }

        // Inline banner when active cell has an attached Excel Note or Dropdown Validation
        if (activeCell.note.isNotBlank() || activeCell.validation?.type == "LIST") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OfficeTokens.FolderAmber.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (activeCell.note.isNotBlank()) "Note ($activeKey): ${activeCell.note}" else "Dropdown validation active on $activeKey",
                    fontSize = 11.sp,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (activeCell.validation?.type == "LIST") {
                    Text(
                        "Pick Value",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfficeTokens.SheetGreen,
                        modifier = Modifier.clickable { showValidationPicker = true }.padding(start = 8.dp)
                    )
                }
            }
        }

        // Stable full-height spreadsheet pane + WPS Window Switcher + MS Excel Glossy Roll-Up Ribbons
        OverlayThumbRibbonHost(
            modifier = Modifier.weight(1f),
            tabs = excelTabs,
            selectedTabIndex = ribbonTabIndex,
            isMenuOpen = rollupMenuOpen,
            accentColor = OfficeTokens.SheetGreen,
            openTabs = openTabs,
            activeTabId = tab.tabId,
            onGoHome = onGoHome,
            onSelectOpenTab = onSelectOpenTab,
            onCloseOpenTab = onCloseOpenTab,
            onQuickCreateTab = onQuickCreateTab,
            onSelectTab = { idx -> ribbonTabIndex = idx; rollupMenuOpen = true },
            onDismissMenu = { rollupMenuOpen = false },
            mainCanvas = {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (sheet.filterCol != null && sheet.filterQuery.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().background(OfficeTokens.SheetGreen.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Filter: Col ${SpreadsheetUtils.colIndexToName(sheet.filterCol)} contains \"${sheet.filterQuery}\"",
                                fontSize = 11.sp,
                                color = OfficeTokens.SheetGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Clear",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = OfficeTokens.DangerRed,
                                modifier = Modifier.clickable { mutateActiveSheet(true) { it.copy(filterCol = null, filterQuery = "") } }
                            )
                        }
                    }

                    // Sticky Column Header Row (A, B, C...) with optional Frozen Col A
                    Row(modifier = Modifier.fillMaxWidth().background(colors.surfaceVariant)) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(28.dp)
                                .border(0.5.dp, colors.outline.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("#", fontSize = 10.sp, color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        }
                        if (sheet.frozenCols > 0) {
                            val isCol0Sel = selectedCol == 0
                            Box(
                                modifier = Modifier
                                    .width(colWidthScale.dp)
                                    .height(28.dp)
                                    .background(if (isCol0Sel) OfficeTokens.SheetGreen.copy(alpha = 0.24f) else colors.surfaceVariant)
                                    .border(1.dp, OfficeTokens.SheetGreen.copy(alpha = 0.5f))
                                    .clickable { selectedCol = 0 },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isCol0Sel) OfficeTokens.SheetGreen else colors.onSurfaceVariant)
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(hScroll)) {
                            val startCol = if (sheet.frozenCols > 0) 1 else 0
                            for (c in startCol until sheet.colCount) {
                                val isColSelected = c == selectedCol
                                Box(
                                    modifier = Modifier
                                        .width(colWidthScale.dp)
                                        .height(28.dp)
                                        .background(if (isColSelected) OfficeTokens.SheetGreen.copy(alpha = 0.22f) else Color.Transparent)
                                        .border(0.5.dp, colors.outline.copy(alpha = 0.45f))
                                        .clickable { selectedCol = c },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = SpreadsheetUtils.colIndexToName(c),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isColSelected) OfficeTokens.SheetGreen else colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Cell tap handler supporting Format Painter + auto-commit
                    val handleSelectCell: (Int, Int) -> Unit = { nr, nc ->
                        if (formulaDraft != activeCell.rawValue) commitFormula(formulaDraft)
                        if (painterStyle != null) {
                            val pStyle = painterStyle!!
                            val targetKey = SpreadsheetUtils.toCellKey(nr, nc)
                            mutateActiveSheet(true) { ws ->
                                val next = ws.cells.toMutableMap()
                                next[targetKey] = (next[targetKey] ?: SheetCell()).copy(style = pStyle)
                                ws.copy(cells = next)
                            }
                            painterStyle = null
                            Toast.makeText(context, "Style painted to $targetKey", Toast.LENGTH_SHORT).show()
                        }
                        selectedRow = nr
                        selectedCol = nc
                    }

                    // Frozen Header Row (Row 1) when frozenRows > 0
                    val frozenRowList = if (sheet.frozenRows > 0) visibleRows.take(1) else emptyList()
                    val bodyRowList = if (sheet.frozenRows > 0) visibleRows.drop(1) else visibleRows

                    frozenRowList.forEach { r ->
                        SpreadsheetGridRow(
                            rowIndex = r,
                            sheet = sheet,
                            evaluatedMap = evaluatedMap,
                            precedentCells = precedentCells,
                            selectedRow = selectedRow,
                            selectedCol = selectedCol,
                            colWidthDp = colWidthScale,
                            showFormulas = showFormulasMode,
                            hScroll = hScroll,
                            isFrozen = true,
                            onSelectCell = handleSelectCell
                        )
                    }

                    // Vertically Scrollable Spreadsheet Rows
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        items(bodyRowList, key = { it }) { r ->
                            SpreadsheetGridRow(
                                rowIndex = r,
                                sheet = sheet,
                                evaluatedMap = evaluatedMap,
                                precedentCells = precedentCells,
                                selectedRow = selectedRow,
                                selectedCol = selectedCol,
                                colWidthDp = colWidthScale,
                                showFormulas = showFormulasMode,
                                hScroll = hScroll,
                                isFrozen = false,
                                onSelectCell = handleSelectCell
                            )
                        }
                    }

                    // Multi-Sheet Bottom Tab Bar (Sheet1, Sheet2, + Add Sheet)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceVariant.copy(alpha = 0.7f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            workbook.sheets.forEachIndexed { idx, ws ->
                                val isSelected = idx == activeSheetIdx
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) OfficeTokens.SheetGreen.copy(alpha = 0.22f) else colors.surface)
                                        .border(1.dp, if (isSelected) OfficeTokens.SheetGreen else colors.outline.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (isSelected) showRenameSheetDialog = true
                                            else onUpdateWorkbook(false) { it.copy(activeSheetIndex = idx) }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ws.name,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) OfficeTokens.SheetGreen else colors.onSurface
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                onUpdateWorkbook(true) { wb ->
                                    val nextIdx = wb.sheets.size + 1
                                    wb.copy(
                                        sheets = wb.sheets + Worksheet(name = "Sheet$nextIdx"),
                                        activeSheetIndex = wb.sheets.size
                                    )
                                }
                            },
                            modifier = Modifier.testTag("sheets_add_sheet_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Worksheet", tint = OfficeTokens.SheetGreen)
                        }
                    }
                }
            },
            rollupMenuContent = {
                val style = activeCell.style
                when (ribbonTabIndex) {
                    0 -> {
                        // HOME ROLL-UP SUBMENU: Clipboard, Fill, Font, Alignment, Merge, Number Format
                        SubmenuSectionLabel("Clipboard, Fill & Painter")
                        SubmenuGrid {
                            SubmenuTile("Cut", Icons.Default.ContentCut, OfficeTokens.SheetGreen) {
                                copiedCell = activeCell
                                formulaDraft = ""; commitFormula("")
                                Toast.makeText(context, "Cut $activeKey", Toast.LENGTH_SHORT).show()
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Copy", Icons.Default.ContentCopy, OfficeTokens.SheetGreen) {
                                copiedCell = activeCell
                                Toast.makeText(context, "Copied $activeKey", Toast.LENGTH_SHORT).show()
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Paste", Icons.Default.ContentPaste, OfficeTokens.SheetGreen) {
                                copiedCell?.let { src ->
                                    mutateActiveSheet(true) { ws ->
                                        val next = ws.cells.toMutableMap()
                                        next[activeKey] = src
                                        ws.copy(cells = next)
                                    }
                                    formulaDraft = src.rawValue
                                }
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Fill Down", Icons.Default.ArrowDownward, OfficeTokens.SheetGreen) {
                                if (selectedRow + 1 < sheet.rowCount) {
                                    val destKey = SpreadsheetUtils.toCellKey(selectedRow + 1, selectedCol)
                                    mutateActiveSheet(true) { ws ->
                                        val next = ws.cells.toMutableMap()
                                        next[destKey] = activeCell
                                        ws.copy(cells = next)
                                    }
                                    selectedRow += 1
                                }
                            }
                            SubmenuTile("Fill Right", Icons.Default.ArrowForward, OfficeTokens.SheetGreen) {
                                if (selectedCol + 1 < sheet.colCount) {
                                    val destKey = SpreadsheetUtils.toCellKey(selectedRow, selectedCol + 1)
                                    mutateActiveSheet(true) { ws ->
                                        val next = ws.cells.toMutableMap()
                                        next[destKey] = activeCell
                                        ws.copy(cells = next)
                                    }
                                    selectedCol += 1
                                }
                            }
                            SubmenuTile("Painter", Icons.Default.FormatPaint, OfficeTokens.SheetGreen, active = painterStyle != null) {
                                painterStyle = if (painterStyle == null) activeCell.style else null
                                Toast.makeText(context, if (painterStyle != null) "Tap any cell to paint style" else "Painter off", Toast.LENGTH_SHORT).show()
                                rollupMenuOpen = false
                            }
                        }

                        SubmenuSectionLabel("Font, Alignment & Merge")
                        SubmenuGrid {
                            RibbonToggleBtn(Icons.Default.FormatBold, "Bold", style.bold, OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(bold = !it.bold) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatItalic, "Italic", style.italic, OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(italic = !it.italic) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatUnderlined, "Underline", style.underline, OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(underline = !it.underline) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatStrikethrough, "Strike", style.strikethrough, OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(strikethrough = !it.strikethrough) }
                            }
                            SubmenuTile("A+", accent = OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(fontSizeSp = (it.fontSizeSp + 1.5f).coerceAtMost(24f)) }
                            }
                            SubmenuTile("A-", accent = OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(fontSizeSp = (it.fontSizeSp - 1.5f).coerceAtLeast(9f)) }
                            }
                            RibbonToggleBtn(Icons.AutoMirrored.Filled.FormatAlignLeft, "Left", style.align == HorizontalAlign.LEFT, OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(align = HorizontalAlign.LEFT) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatAlignCenter, "Center", style.align == HorizontalAlign.CENTER, OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(align = HorizontalAlign.CENTER) }
                            }
                            RibbonToggleBtn(Icons.AutoMirrored.Filled.FormatAlignRight, "Right", style.align == HorizontalAlign.RIGHT, OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(align = HorizontalAlign.RIGHT) }
                            }
                            SubmenuTile("Wrap", Icons.Default.WrapText, OfficeTokens.SheetGreen, active = style.wrapText) {
                                mutateActiveCellStyle { it.copy(wrapText = !it.wrapText) }
                            }
                            val existingMerge = sheet.merges.find { it.startRow == selectedRow && it.startCol == selectedCol }
                            SubmenuTile(
                                label = if (existingMerge != null) "Unmerge" else "Merge 2 Cols",
                                icon = Icons.Default.MergeType,
                                accent = OfficeTokens.SheetGreen,
                                active = existingMerge != null
                            ) {
                                mutateActiveSheet(true) { ws ->
                                    if (existingMerge != null) {
                                        ws.copy(merges = ws.merges.filterNot { it == existingMerge })
                                    } else {
                                        val nextCells = ws.cells.toMutableMap()
                                        val cur = nextCells[activeKey] ?: SheetCell()
                                        nextCells[activeKey] = cur.copy(style = cur.style.copy(align = HorizontalAlign.CENTER))
                                        ws.copy(
                                            merges = ws.merges + CellMerge(selectedRow, selectedCol, 1, 2),
                                            cells = nextCells
                                        )
                                    }
                                }
                            }
                            SubmenuTile("Colors", Icons.Default.FormatColorFill, OfficeTokens.SheetGreen) { rollupMenuOpen = false; showColorDialog = true }
                            SubmenuTile("Clear Cell", Icons.Default.Backspace, OfficeTokens.DangerRed) {
                                formulaDraft = ""; commitFormula(""); rollupMenuOpen = false
                            }
                        }

                        SubmenuSectionLabel("Number Formatting")
                        SubmenuGrid {
                            SubmenuTile("Fmt: ${style.numberFormat.label}", accent = OfficeTokens.SheetGreen) {
                                val next = NumberFormatType.entries[(style.numberFormat.ordinal + 1) % NumberFormatType.entries.size]
                                mutateActiveCellStyle { it.copy(numberFormat = next) }
                            }
                            SubmenuTile("₹ INR", accent = OfficeTokens.SheetGreen, active = style.numberFormat == NumberFormatType.CURRENCY_INR) {
                                mutateActiveCellStyle { it.copy(numberFormat = NumberFormatType.CURRENCY_INR, align = HorizontalAlign.RIGHT) }
                            }
                            SubmenuTile("$ USD", accent = OfficeTokens.SheetGreen, active = style.numberFormat == NumberFormatType.CURRENCY_USD) {
                                mutateActiveCellStyle { it.copy(numberFormat = NumberFormatType.CURRENCY_USD, align = HorizontalAlign.RIGHT) }
                            }
                            SubmenuTile("Percent %", accent = OfficeTokens.SheetGreen, active = style.numberFormat == NumberFormatType.PERCENT) {
                                mutateActiveCellStyle { it.copy(numberFormat = NumberFormatType.PERCENT, align = HorizontalAlign.RIGHT) }
                            }
                            SubmenuTile(".0+", accent = OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(decimals = (it.decimals + 1).coerceAtMost(6)) }
                            }
                            SubmenuTile(".0-", accent = OfficeTokens.SheetGreen) {
                                mutateActiveCellStyle { it.copy(decimals = (it.decimals - 1).coerceAtLeast(0)) }
                            }
                        }
                    }
                    1 -> {
                        // INSERT ROLL-UP SUBMENU: Charts, Pivot, Notes, Rows & Columns
                        SubmenuSectionLabel("Charts, Pivot & Notes")
                        SubmenuGrid {
                            SubmenuTile("Bar Chart", Icons.Default.BarChart, OfficeTokens.SheetGreen) {
                                requestedChartKind = ChartKind.BAR; rollupMenuOpen = false; showChartDialog = true
                            }
                            SubmenuTile("Line Chart", Icons.Default.ShowChart, OfficeTokens.SheetGreen) {
                                requestedChartKind = ChartKind.LINE; rollupMenuOpen = false; showChartDialog = true
                            }
                            SubmenuTile("Pie Chart", Icons.Default.PieChart, OfficeTokens.SheetGreen) {
                                requestedChartKind = ChartKind.PIE; rollupMenuOpen = false; showChartDialog = true
                            }
                            SubmenuTile("Pivot Summary", Icons.Default.PivotTableChart, OfficeTokens.SheetGreen) {
                                rollupMenuOpen = false; showPivotDialog = true
                            }
                            SubmenuTile(
                                label = if (activeCell.note.isNotBlank()) "Edit Note" else "Cell Note",
                                icon = Icons.Default.StickyNote2,
                                accent = OfficeTokens.SheetGreen,
                                active = activeCell.note.isNotBlank()
                            ) { rollupMenuOpen = false; showNoteDialog = true }
                        }

                        SubmenuSectionLabel("Insert & Delete Rows / Columns")
                        SubmenuGrid {
                            SubmenuTile("+ Row Above", Icons.Default.TableRows, OfficeTokens.SheetGreen) { insertRowAtSelected(); rollupMenuOpen = false }
                            SubmenuTile("- Delete Row", Icons.Default.DeleteSweep, OfficeTokens.DangerRed) { deleteRowAtSelected(); rollupMenuOpen = false }
                            SubmenuTile("+ Col Left", Icons.Default.ViewColumn, OfficeTokens.SheetGreen) { insertColAtSelected(); rollupMenuOpen = false }
                            SubmenuTile("- Delete Col", Icons.Default.DeleteOutline, OfficeTokens.DangerRed) { deleteColAtSelected(); rollupMenuOpen = false }
                            SubmenuTile("+5 Rows", accent = OfficeTokens.SheetGreen) {
                                mutateActiveSheet(true) { it.copy(rowCount = (it.rowCount + 5).coerceAtMost(200)) }
                                rollupMenuOpen = false
                            }
                            SubmenuTile("+3 Cols", accent = OfficeTokens.SheetGreen) {
                                mutateActiveSheet(true) { it.copy(colCount = (it.colCount + 3).coerceAtMost(36)) }
                                rollupMenuOpen = false
                            }
                        }
                    }
                    2 -> {
                        // FORMULAS ROLL-UP SUBMENU: 75+ fx, AutoSum, Quick Functions, Formula Auditing
                        SubmenuSectionLabel("Function Library & Auditing")
                        SubmenuGrid {
                            SubmenuTile("fx Catalog (75+)", Icons.Default.Functions, OfficeTokens.SheetGreen) { rollupMenuOpen = false; showFxPicker = true }
                            SubmenuTile("Σ AutoSum", accent = OfficeTokens.SheetGreen) { performAutoSum(); rollupMenuOpen = false }
                            SubmenuTile("Trace Precedents", Icons.Default.AccountTree, OfficeTokens.AccentCyan, active = tracePrecedents) {
                                tracePrecedents = !tracePrecedents
                            }
                            SubmenuTile("Show Formulas", Icons.Default.Code, OfficeTokens.SheetGreen, active = showFormulasMode) {
                                showFormulasMode = !showFormulasMode
                            }
                        }
                        SubmenuSectionLabel("Quick Insert Formulas")
                        SubmenuGrid {
                            SubmenuTile("AVERAGE", accent = OfficeTokens.SheetGreen) { formulaDraft = "=AVERAGE(B2:B6)"; rollupMenuOpen = false }
                            SubmenuTile("IF()", accent = OfficeTokens.SheetGreen) { formulaDraft = "=IF(A2>100,\"High\",\"Low\")"; rollupMenuOpen = false }
                            SubmenuTile("VLOOKUP", accent = OfficeTokens.SheetGreen) { formulaDraft = "=VLOOKUP(\"West\",A2:D5,4,FALSE)"; rollupMenuOpen = false }
                            SubmenuTile("XLOOKUP", accent = OfficeTokens.SheetGreen) { formulaDraft = "=XLOOKUP(\"West\",A2:A5,D2:D5,\"N/A\")"; rollupMenuOpen = false }
                            SubmenuTile("INDEX/MATCH", accent = OfficeTokens.SheetGreen) { formulaDraft = "=INDEX(B2:B10,MATCH(\"Key\",A2:A10,0))"; rollupMenuOpen = false }
                            SubmenuTile("COUNTIF", accent = OfficeTokens.SheetGreen) { formulaDraft = "=COUNTIF(A2:A10,\">0\")"; rollupMenuOpen = false }
                            SubmenuTile("SUMIF", accent = OfficeTokens.SheetGreen) { formulaDraft = "=SUMIF(A2:A10,\">0\",B2:B10)"; rollupMenuOpen = false }
                            SubmenuTile("PMT (EMI)", accent = OfficeTokens.SheetGreen) { formulaDraft = "=ABS(PMT(0.085/12,60,1000000))"; rollupMenuOpen = false }
                            SubmenuTile("TODAY()", accent = OfficeTokens.SheetGreen) { formulaDraft = "=TODAY()"; commitFormula("=TODAY()"); rollupMenuOpen = false }
                        }
                    }
                    3 -> {
                        // DATA ROLL-UP SUBMENU: Sort, Filter, Validation, Remove Duplicates, Text-to-Columns, Find, Pivot
                        SubmenuSectionLabel("Sort, Filter & Clean Data")
                        SubmenuGrid {
                            SubmenuTile("Sort A→Z", Icons.Default.ArrowUpward, OfficeTokens.SheetGreen) { sortByActiveColumn(true); rollupMenuOpen = false }
                            SubmenuTile("Sort Z→A", Icons.Default.ArrowDownward, OfficeTokens.SheetGreen) { sortByActiveColumn(false); rollupMenuOpen = false }
                            SubmenuTile("AutoFilter", Icons.Default.FilterAlt, OfficeTokens.SheetGreen, active = sheet.filterCol != null) {
                                rollupMenuOpen = false; showFilterDialog = true
                            }
                            SubmenuTile("Remove Dups", Icons.Default.CleaningServices, OfficeTokens.SheetGreen) { removeDuplicateRows(); rollupMenuOpen = false }
                            SubmenuTile("Text→Cols", Icons.Default.CallSplit, OfficeTokens.SheetGreen) { splitTextToColumns(); rollupMenuOpen = false }
                        }
                        SubmenuSectionLabel("Validation, Rules & Analysis")
                        SubmenuGrid {
                            SubmenuTile(
                                label = "Validation",
                                icon = Icons.Default.Rule,
                                accent = OfficeTokens.SheetGreen,
                                active = activeCell.validation != null
                            ) { rollupMenuOpen = false; showValidationDialog = true }
                            SubmenuTile("Find & Replace", Icons.Default.FindReplace, OfficeTokens.SheetGreen) { rollupMenuOpen = false; showFindDialog = true }
                            SubmenuTile("Cond. Format (${sheet.conditionalRules.size})", Icons.Default.FormatPaint, OfficeTokens.SheetGreen) {
                                rollupMenuOpen = false; showCondFormatDialog = true
                            }
                            SubmenuTile("Pivot Summary", Icons.Default.PivotTableChart, OfficeTokens.SheetGreen) { rollupMenuOpen = false; showPivotDialog = true }
                        }
                    }
                    else -> {
                        // VIEW ROLL-UP SUBMENU: Freeze Panes, Gridlines, Formulas, Width, Sheet Copy
                        SubmenuSectionLabel("Window & Freeze Panes")
                        SubmenuGrid {
                            SubmenuTile(
                                label = if (sheet.frozenRows > 0) "Unfreeze Row 1" else "Freeze Row 1",
                                icon = Icons.Default.PushPin,
                                accent = OfficeTokens.SheetGreen,
                                active = sheet.frozenRows > 0
                            ) {
                                mutateActiveSheet(true) { it.copy(frozenRows = if (it.frozenRows > 0) 0 else 1) }
                            }
                            SubmenuTile(
                                label = if (sheet.frozenCols > 0) "Unfreeze Col A" else "Freeze Col A",
                                icon = Icons.Default.ViewWeek,
                                accent = OfficeTokens.SheetGreen,
                                active = sheet.frozenCols > 0
                            ) {
                                mutateActiveSheet(true) { it.copy(frozenCols = if (it.frozenCols > 0) 0 else 1) }
                            }
                            SubmenuTile(
                                label = if (sheet.showGridlines) "Gridlines On" else "Gridlines Off",
                                icon = Icons.Default.GridOn,
                                accent = OfficeTokens.SheetGreen,
                                active = sheet.showGridlines
                            ) {
                                mutateActiveSheet(true) { it.copy(showGridlines = !it.showGridlines) }
                            }
                            SubmenuTile(
                                label = if (showFormulasMode) "Values View" else "Show Formulas",
                                icon = Icons.Default.Code,
                                accent = OfficeTokens.SheetGreen,
                                active = showFormulasMode
                            ) { showFormulasMode = !showFormulasMode }
                            SubmenuTile("Col Width: ${colWidthScale.toInt()}dp", Icons.Default.WidthNormal, OfficeTokens.SheetGreen) {
                                colWidthScale = when (colWidthScale) {
                                    80f -> 96f
                                    96f -> 124f
                                    else -> 80f
                                }
                            }
                            SubmenuTile("Duplicate Sheet", Icons.Default.ContentCopy, OfficeTokens.SheetGreen) {
                                onUpdateWorkbook(true) { wb ->
                                    val copy = sheet.copy(id = newUid("sh"), name = "${sheet.name} (2)")
                                    wb.copy(sheets = wb.sheets + copy, activeSheetIndex = wb.sheets.size)
                                }
                                rollupMenuOpen = false
                            }
                        }
                    }
                }
            }
        )
    }

    // Sub-dialogs
    if (showFxPicker) {
        FunctionPickerDialog(
            onDismiss = { showFxPicker = false },
            onInsertFormula = { templateFormula -> formulaDraft = templateFormula }
        )
    }

    if (showChartDialog) {
        SheetChartDialog(
            sheet = sheet,
            evaluated = evaluatedMap,
            initialKind = requestedChartKind,
            onDismiss = { showChartDialog = false },
            onSaveChart = { chart -> mutateActiveSheet(true) { it.copy(charts = listOf(chart)) } }
        )
    }

    if (showColorDialog) {
        SheetColorDialog(
            currentTextHex = activeCell.style.textColorHex,
            currentBgHex = activeCell.style.bgColorHex,
            onDismiss = { showColorDialog = false },
            onApply = { txtHex, bgHex -> mutateActiveCellStyle { it.copy(textColorHex = txtHex, bgColorHex = bgHex) } }
        )
    }

    if (showCondFormatDialog) {
        SheetConditionalFormatDialog(
            activeCol = selectedCol,
            rules = sheet.conditionalRules,
            onDismiss = { showCondFormatDialog = false },
            onAddRule = { rule -> mutateActiveSheet(true) { it.copy(conditionalRules = it.conditionalRules + rule) } },
            onDeleteRule = { rid -> mutateActiveSheet(true) { it.copy(conditionalRules = it.conditionalRules.filterNot { r -> r.id == rid }) } }
        )
    }

    if (showValidationDialog) {
        SheetDataValidationDialog(
            cellKey = activeKey,
            current = activeCell.validation,
            onDismiss = { showValidationDialog = false },
            onSave = { rule ->
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    next[activeKey] = (next[activeKey] ?: SheetCell()).copy(validation = rule)
                    ws.copy(cells = next)
                }
            }
        )
    }

    if (showValidationPicker && activeCell.validation?.allowedValues?.isNotEmpty() == true) {
        SheetValidationPickerDialog(
            cellKey = activeKey,
            options = activeCell.validation.allowedValues,
            onDismiss = { showValidationPicker = false },
            onSelect = { chosen ->
                formulaDraft = chosen
                commitFormula(chosen)
            }
        )
    }

    if (showFindDialog) {
        SheetFindReplaceDialog(
            sheet = sheet,
            onDismiss = { showFindDialog = false },
            onReplaceAll = { find, replace ->
                val regex = Regex(Regex.escape(find), RegexOption.IGNORE_CASE)
                mutateActiveSheet(true) { ws ->
                    ws.copy(cells = ws.cells.mapValues { (_, c) -> c.copy(rawValue = regex.replace(c.rawValue, replace)) })
                }
            }
        )
    }

    if (showPivotDialog) {
        SheetPivotSummaryDialog(sheet = sheet, evaluated = evaluatedMap, onDismiss = { showPivotDialog = false })
    }

    if (showNoteDialog) {
        SheetCellNoteDialog(
            cellKey = activeKey,
            currentNote = activeCell.note,
            onDismiss = { showNoteDialog = false },
            onSave = { noteText ->
                mutateActiveSheet(true) { ws ->
                    val next = ws.cells.toMutableMap()
                    next[activeKey] = (next[activeKey] ?: SheetCell()).copy(note = noteText)
                    ws.copy(cells = next)
                }
            }
        )
    }

    if (showFilterDialog) {
        var filterInput by remember { mutableStateOf(sheet.filterQuery) }
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text("AutoFilter Column ${SpreadsheetUtils.colIndexToName(selectedCol)}") },
            text = {
                OutlinedTextField(
                    value = filterInput,
                    onValueChange = { filterInput = it },
                    label = { Text("Show rows containing...") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    mutateActiveSheet(true) { it.copy(filterCol = selectedCol, filterQuery = filterInput) }
                    showFilterDialog = false
                }) { Text("Apply Filter") }
            },
            dismissButton = {
                TextButton(onClick = {
                    mutateActiveSheet(true) { it.copy(filterCol = null, filterQuery = "") }
                    showFilterDialog = false
                }) { Text("Clear") }
            }
        )
    }

    if (showRenameSheetDialog) {
        var nameInput by remember { mutableStateOf(sheet.name) }
        AlertDialog(
            onDismissRequest = { showRenameSheetDialog = false },
            title = { Text("Worksheet Options") },
            text = {
                OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Sheet name") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    if (nameInput.isNotBlank()) mutateActiveSheet(true) { it.copy(name = nameInput.trim()) }
                    showRenameSheetDialog = false
                }) { Text("Rename") }
            },
            dismissButton = {
                if (workbook.sheets.size > 1) {
                    TextButton(onClick = {
                        onUpdateWorkbook(true) { wb ->
                            val next = wb.sheets.filterIndexed { i, _ -> i != activeSheetIdx }
                            wb.copy(sheets = next, activeSheetIndex = (activeSheetIdx - 1).coerceAtLeast(0))
                        }
                        showRenameSheetDialog = false
                    }) { Text("Delete Sheet", color = OfficeTokens.DangerRed) }
                }
            }
        )
    }
}

// Parses cell references and A1:B5 ranges from a formula string to support MS Excel Trace Precedents highlighting
private fun extractPrecedentCellKeys(formula: String): Set<String> {
    val result = mutableSetOf<String>()
    val rangeRegex = Regex("([A-Z]{1,2}[0-9]{1,3}):([A-Z]{1,2}[0-9]{1,3})", RegexOption.IGNORE_CASE)
    rangeRegex.findAll(formula).forEach { m ->
        val start = SpreadsheetUtils.parseCellKey(m.groupValues[1].uppercase())
        val end = SpreadsheetUtils.parseCellKey(m.groupValues[2].uppercase())
        if (start != null && end != null) {
            for (r in minOf(start.first, end.first)..maxOf(start.first, end.first)) {
                for (c in minOf(start.second, end.second)..maxOf(start.second, end.second)) {
                    result.add(SpreadsheetUtils.toCellKey(r, c))
                }
            }
        }
    }
    val cellRegex = Regex("(?<![A-Z0-9_])([A-Z]{1,2}[0-9]{1,3})(?![A-Z0-9_(])", RegexOption.IGNORE_CASE)
    cellRegex.findAll(formula).forEach { m ->
        result.add(m.groupValues[1].uppercase())
    }
    return result
}

// Renders a single synchronized spreadsheet row supporting Frozen Col A, Merged Spans, Trace Precedents, Notes & Wrap Text
@Composable
private fun SpreadsheetGridRow(
    rowIndex: Int,
    sheet: Worksheet,
    evaluatedMap: Map<String, EvalValue>,
    precedentCells: Set<String>,
    selectedRow: Int,
    selectedCol: Int,
    colWidthDp: Float,
    showFormulas: Boolean,
    hScroll: androidx.compose.foundation.ScrollState,
    isFrozen: Boolean,
    onSelectCell: (row: Int, col: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isRowSelected = rowIndex == selectedRow
    val rowHeightDp = remember(rowIndex, sheet.cells) {
        val anyWrapped = (0 until sheet.colCount).any { c ->
            sheet.cells[SpreadsheetUtils.toCellKey(rowIndex, c)]?.style?.wrapText == true
        }
        if (anyWrapped) 52.dp else 34.dp
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isFrozen) colors.surfaceVariant.copy(alpha = 0.35f) else Color.Transparent)
    ) {
        // Row number header (1, 2, 3...)
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(rowHeightDp)
                .background(if (isRowSelected) OfficeTokens.SheetGreen.copy(alpha = 0.22f) else colors.surfaceVariant)
                .border(0.5.dp, colors.outline.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${rowIndex + 1}",
                fontSize = 11.sp,
                fontWeight = if (isRowSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isRowSelected) OfficeTokens.SheetGreen else colors.onSurfaceVariant
            )
        }

        // Optional Frozen Column A
        if (sheet.frozenCols > 0) {
            SpreadsheetCellBox(
                rowIndex = rowIndex,
                colIndex = 0,
                colSpan = 1,
                rowHeightDp = rowHeightDp,
                colWidthDp = colWidthDp,
                sheet = sheet,
                evaluatedMap = evaluatedMap,
                precedentCells = precedentCells,
                selectedRow = selectedRow,
                selectedCol = selectedCol,
                showFormulas = showFormulas,
                onSelectCell = onSelectCell
            )
        }

        // Horizontally scrollable cells synchronized with column headers
        Row(modifier = Modifier.horizontalScroll(hScroll)) {
            var c = if (sheet.frozenCols > 0) 1 else 0
            while (c < sheet.colCount) {
                val merge = sheet.merges.find { it.startRow == rowIndex && it.startCol == c }
                val span = merge?.colSpan?.coerceIn(1, sheet.colCount - c) ?: 1
                SpreadsheetCellBox(
                    rowIndex = rowIndex,
                    colIndex = c,
                    colSpan = span,
                    rowHeightDp = rowHeightDp,
                    colWidthDp = colWidthDp,
                    sheet = sheet,
                    evaluatedMap = evaluatedMap,
                    precedentCells = precedentCells,
                    selectedRow = selectedRow,
                    selectedCol = selectedCol,
                    showFormulas = showFormulas,
                    onSelectCell = onSelectCell
                )
                c += span
            }
        }
    }
}

@Composable
private fun SpreadsheetCellBox(
    rowIndex: Int,
    colIndex: Int,
    colSpan: Int,
    rowHeightDp: androidx.compose.ui.unit.Dp,
    colWidthDp: Float,
    sheet: Worksheet,
    evaluatedMap: Map<String, EvalValue>,
    precedentCells: Set<String>,
    selectedRow: Int,
    selectedCol: Int,
    showFormulas: Boolean,
    onSelectCell: (row: Int, col: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val key = SpreadsheetUtils.toCellKey(rowIndex, colIndex)
    val cell = sheet.cells[key]
    val evalVal = evaluatedMap[key] ?: EvalValue.Empty
    val style = cell?.style ?: CellStyle()
    val isSelected = rowIndex == selectedRow && colIndex == selectedCol
    val isPrecedent = key in precedentCells

    // Resolve Conditional Formatting override if a rule matches this evaluated cell
    val condMatch = if (evalVal !is EvalValue.Empty) FormulaEngine.matchConditionalRule(sheet, colIndex, evalVal) else null
    val bg = OfficeTokens.parseHexColor(condMatch?.first ?: style.bgColorHex, Color.Transparent)
    val defaultInk = if (evalVal is EvalValue.Err) OfficeTokens.DangerRed else colors.onSurface
    val ink = OfficeTokens.parseHexColor(condMatch?.second ?: style.textColorHex, defaultInk)

    val display = when {
        showFormulas && cell?.rawValue?.startsWith("=") == true -> cell.rawValue
        else -> SpreadsheetUtils.formatValue(evalVal, style)
    }

    val decorations = buildList {
        if (style.underline) add(TextDecoration.Underline)
        if (style.strikethrough) add(TextDecoration.LineThrough)
    }

    val borderWidth = when {
        isSelected -> 2.dp
        isPrecedent -> 1.6.dp
        sheet.showGridlines -> 0.5.dp
        else -> 0.dp
    }
    val borderColor = when {
        isSelected -> OfficeTokens.SheetGreen
        isPrecedent -> OfficeTokens.AccentCyan
        sheet.showGridlines -> colors.outline.copy(alpha = 0.35f)
        else -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .width((colWidthDp * colSpan).dp)
            .height(rowHeightDp)
            .background(if (isPrecedent && bg == Color.Transparent) OfficeTokens.AccentCyan.copy(alpha = 0.12f) else bg)
            .let { if (borderWidth > 0.dp) it.border(borderWidth, borderColor) else it }
            .clickable { onSelectCell(rowIndex, colIndex) }
            .padding(horizontal = 6.dp),
        contentAlignment = when (style.align) {
            HorizontalAlign.CENTER -> Alignment.Center
            HorizontalAlign.RIGHT -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }
    ) {
        Text(
            text = display,
            color = ink,
            fontSize = style.fontSizeSp.sp,
            fontFamily = if (evalVal is EvalValue.Num || showFormulas) JetBrainsMonoFamily else MaterialTheme.typography.bodyMedium.fontFamily,
            fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
            maxLines = if (style.wrapText) 2 else 1,
            overflow = TextOverflow.Ellipsis
        )

        // Orange Excel corner marker indicating a Cell Note is attached
        if (!cell?.note.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(6.dp)
                    .background(OfficeTokens.SlideOrange)
            )
        }
    }
}
