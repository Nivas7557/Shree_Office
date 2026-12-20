package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.engine.EvalValue
import shree.office.engine.PrintEngine
import shree.office.engine.SpreadsheetUtils
import shree.office.model.CellValidation
import shree.office.model.PrintMarginPreset
import shree.office.model.PrintPaperSize
import shree.office.model.SheetPageSetup
import shree.office.model.Worksheet
import shree.office.ui.components.SubmenuGrid
import shree.office.ui.components.SubmenuTile
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens
import kotlin.math.roundToInt

// MS Excel Data -> Data Validation dialog supporting Number Range and Dropdown List rules
@Composable
fun SheetDataValidationDialog(
    cellKey: String,
    current: CellValidation?,
    onDismiss: () -> Unit,
    onSave: (CellValidation?) -> Unit
) {
    var mode by remember { mutableStateOf(current?.type ?: "NONE") }
    var minStr by remember { mutableStateOf(current?.minVal?.toString() ?: "0") }
    var maxStr by remember { mutableStateOf(current?.maxVal?.toString() ?: "100") }
    var listStr by remember { mutableStateOf(current?.allowedValues?.joinToString(", ") ?: "Approved, Pending, Rejected") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Data Validation ($cellKey)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SubmenuGrid {
                    SubmenuTile("None", accent = OfficeTokens.SheetGreen, active = mode == "NONE") { mode = "NONE" }
                    SubmenuTile("Number Range", accent = OfficeTokens.SheetGreen, active = mode == "NUMBER_RANGE") { mode = "NUMBER_RANGE" }
                    SubmenuTile("Dropdown List", accent = OfficeTokens.SheetGreen, active = mode == "LIST") { mode = "LIST" }
                }
                when (mode) {
                    "NUMBER_RANGE" -> {
                        OutlinedTextField(value = minStr, onValueChange = { minStr = it }, label = { Text("Minimum value") }, singleLine = true)
                        OutlinedTextField(value = maxStr, onValueChange = { maxStr = it }, label = { Text("Maximum value") }, singleLine = true)
                    }
                    "LIST" -> {
                        OutlinedTextField(
                            value = listStr,
                            onValueChange = { listStr = it },
                            label = { Text("Dropdown choices (comma separated)") },
                            minLines = 2
                        )
                    }
                    else -> Text("Allow any value in cell $cellKey.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val rule = when (mode) {
                    "NUMBER_RANGE" -> CellValidation(type = "NUMBER_RANGE", minVal = minStr.toDoubleOrNull(), maxVal = maxStr.toDoubleOrNull())
                    "LIST" -> CellValidation(
                        type = "LIST",
                        allowedValues = listStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    )
                    else -> null
                }
                onSave(rule)
                onDismiss()
            }) { Text("Save Rule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// MS Excel Find & Replace dialog operating across all cells of the active worksheet
@Composable
fun SheetFindReplaceDialog(
    sheet: Worksheet,
    onDismiss: () -> Unit,
    onReplaceAll: (find: String, replace: String) -> Unit
) {
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }

    val matchCount = remember(find, sheet.cells) {
        if (find.isEmpty()) 0
        else sheet.cells.values.count { it.rawValue.contains(find, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find & Replace in ${sheet.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = find,
                    onValueChange = { find = it },
                    label = { Text("Find cell text or formula") },
                    supportingText = { if (find.isNotEmpty()) Text("$matchCount matching cells") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = replace,
                    onValueChange = { replace = it },
                    label = { Text("Replace with") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = find.isNotEmpty() && matchCount > 0,
                onClick = { onReplaceAll(find, replace); onDismiss() }
            ) { Text("Replace All ($matchCount)") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// MS Excel Pivot Summary Table dialog grouping rows by a Category column and aggregating a Value column
@Composable
fun SheetPivotSummaryDialog(
    sheet: Worksheet,
    evaluated: Map<String, EvalValue>,
    onDismiss: () -> Unit
) {
    var groupCol by remember { mutableIntStateOf(0) }
    var valueCol by remember { mutableIntStateOf(1) }

    val groupedStats = remember(sheet.cells, evaluated, groupCol, valueCol) {
        val buckets = linkedMapOf<String, MutableList<Double>>()
        for (r in 1 until sheet.rowCount) {
            val gVal = evaluated[SpreadsheetUtils.toCellKey(r, groupCol)]?.asPlainString()?.trim().orEmpty()
            val nVal = evaluated[SpreadsheetUtils.toCellKey(r, valueCol)]?.toDoubleOrNull()
            if (gVal.isNotEmpty() && !gVal.equals("TOTAL", ignoreCase = true) && nVal != null) {
                buckets.getOrPut(gVal) { mutableListOf() }.add(nVal)
            }
        }
        buckets.map { (k, nums) ->
            val sum = nums.sum()
            val avg = sum / nums.size
            Triple(k, nums.size, sum to avg)
        }
    }

    val grandTotal = remember(groupedStats) { groupedStats.sumOf { it.third.first } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pivot Summary • ${sheet.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubmenuTile("Group: Col ${SpreadsheetUtils.colIndexToName(groupCol)}", accent = OfficeTokens.SheetGreen) {
                        groupCol = (groupCol + 1) % sheet.colCount.coerceAtMost(8)
                    }
                    SubmenuTile("Value: Col ${SpreadsheetUtils.colIndexToName(valueCol)}", accent = OfficeTokens.SheetGreen) {
                        valueCol = (valueCol + 1) % sheet.colCount.coerceAtMost(8)
                    }
                }

                if (groupedStats.isEmpty()) {
                    Text("No numeric groups found. Tap Group/Value columns above to select your label & numeric columns.", fontSize = 12.sp)
                } else {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("Category", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
                        Text("Cnt", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.5f))
                        Text("Sum", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("Avg", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider()
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(groupedStats, key = { it.first }) { (label, count, pair) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.2f), maxLines = 1)
                                Text("$count", fontSize = 12.sp, fontFamily = JetBrainsMonoFamily, modifier = Modifier.weight(0.5f))
                                Text(EvalValue.Num(pair.first).asPlainString(), fontSize = 12.sp, fontFamily = JetBrainsMonoFamily, color = OfficeTokens.SheetGreen, modifier = Modifier.weight(1f))
                                Text(EvalValue.Num(pair.second).asPlainString(), fontSize = 12.sp, fontFamily = JetBrainsMonoFamily, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Grand Total", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(EvalValue.Num(grandTotal).asPlainString(), fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = JetBrainsMonoFamily, color = OfficeTokens.SheetGreen)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// MS Excel Insert -> Cell Note / Comment dialog
@Composable
fun SheetCellNoteDialog(
    cellKey: String,
    currentNote: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var draft by remember { mutableStateOf(currentNote) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cell Note ($cellKey)") },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Attach note or formula explanation") },
                minLines = 3
            )
        },
        confirmButton = {
            Button(onClick = { onSave(draft.trim()); onDismiss() }) { Text("Save Note") }
        },
        dismissButton = {
            Row {
                if (currentNote.isNotBlank()) {
                    TextButton(onClick = { onSave(""); onDismiss() }) { Text("Delete", color = OfficeTokens.DangerRed) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

// Dropdown value selector dialog triggered when editing a cell with a LIST Data Validation rule
@Composable
fun SheetValidationPickerDialog(
    cellKey: String,
    options: List<String>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Value ($cellKey)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onSelect(opt); onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(opt, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// Full Excel-grade Page Setup & Custom Margins modal dialog with real-time dynamic page break preview
@Composable
fun SheetCustomMarginsDialog(
    sheet: Worksheet,
    onDismiss: () -> Unit,
    onApply: (SheetPageSetup) -> Unit
) {
    var paperSize by remember { mutableStateOf(sheet.pageSetup.paperSize) }
    var isLandscape by remember { mutableStateOf(sheet.pageSetup.isLandscape) }
    var preset by remember { mutableStateOf(sheet.pageSetup.marginPreset) }
    var topPt by remember { mutableFloatStateOf(sheet.pageSetup.marginTopPt) }
    var bottomPt by remember { mutableFloatStateOf(sheet.pageSetup.marginBottomPt) }
    var leftPt by remember { mutableFloatStateOf(sheet.pageSetup.marginLeftPt) }
    var rightPt by remember { mutableFloatStateOf(sheet.pageSetup.marginRightPt) }
    var fitToOnePage by remember { mutableStateOf(sheet.pageSetup.fitToOnePage) }
    var repeatHeaderRow by remember { mutableStateOf(sheet.pageSetup.repeatHeaderRow) }

    val candidateSetup = remember(paperSize, isLandscape, preset, topPt, bottomPt, leftPt, rightPt, fitToOnePage, repeatHeaderRow) {
        sheet.pageSetup.copy(
            paperSize = paperSize,
            isLandscape = isLandscape,
            marginPreset = preset,
            marginTopPt = topPt,
            marginBottomPt = bottomPt,
            marginLeftPt = leftPt,
            marginRightPt = rightPt,
            fitToOnePage = fitToOnePage,
            repeatHeaderRow = repeatHeaderRow
        )
    }

    // Real-time dynamic page break plan preview derived from live draft values
    val livePlan = remember(candidateSetup, sheet) {
        PrintEngine.computeSheetPageBreakPlan(sheet.copy(pageSetup = candidateSetup))
    }

    fun applyPreset(newPreset: String, p: PrintMarginPreset) {
        preset = newPreset
        topPt = p.topPt
        bottomPt = p.bottomPt
        leftPt = p.leftPt
        rightPt = p.rightPt
    }

    fun adjustMargin(current: Float, deltaInches: Float): Float {
        preset = "CUSTOM"
        val ptDelta = deltaInches * 72f
        return (current + ptDelta).coerceIn(10f, 180f)
    }

    fun formatMargin(pt: Float): String {
        val inches = (pt / 72f * 100f).roundToInt() / 100f
        val cm = (pt / 72f * 2.54f * 10f).roundToInt() / 10f
        return "${inches}\" (${cm}cm)"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = shree.office.ui.theme.LocalCrystalTheme.current.popoverBg,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Padding, contentDescription = null, tint = OfficeTokens.SheetGreen)
                    Text("Page Margins & Setup", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Real-time Live Page Break Status Banner
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = OfficeTokens.SheetGreen.copy(alpha = 0.12f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AutoAwesomeMosaic, contentDescription = null, tint = OfficeTokens.SheetGreen, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Live Breakdown: ${livePlan.pageLabel}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = OfficeTokens.SheetGreen
                            )
                        }
                        Text(
                            text = "Grid layout: ${livePlan.colChunks.size} Col chunk(s) × ${livePlan.rowChunks.size} Row chunk(s) • ~${livePlan.colsPerPage} cols/pg",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (livePlan.colBreakAfter.isNotEmpty()) {
                            Text(
                                text = "Col breaks after: ${livePlan.colBreakAfter.joinToString { SpreadsheetUtils.colIndexToName(it) }}",
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFamily,
                                color = OfficeTokens.SheetGreen
                            )
                        }
                        if (livePlan.rowBreakAfter.isNotEmpty()) {
                            Text(
                                text = "Row breaks after: ${livePlan.rowBreakAfter.map { it + 1 }.joinToString()}",
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFamily,
                                color = OfficeTokens.SheetGreen
                            )
                        }
                    }
                }

                // 1. Paper Size Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Paper Size", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("A4", "LETTER", "LEGAL", "A5").forEach { sz ->
                            val isSel = paperSize.equals(sz, ignoreCase = true)
                            FilterChip(
                                selected = isSel,
                                onClick = { paperSize = sz },
                                label = { Text(if (sz == "LETTER") "Letter" else sz, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = OfficeTokens.SheetGreen.copy(alpha = 0.22f),
                                    selectedLabelColor = OfficeTokens.SheetGreen
                                )
                            )
                        }
                    }
                }

                // 2. Orientation Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Orientation", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !isLandscape,
                            onClick = { isLandscape = false },
                            label = { Text("Portrait (Vertical)", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.StayCurrentPortrait, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = OfficeTokens.SheetGreen.copy(alpha = 0.22f),
                                selectedLabelColor = OfficeTokens.SheetGreen
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = isLandscape,
                            onClick = { isLandscape = true },
                            label = { Text("Landscape (Wide)", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.StayCurrentLandscape, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = OfficeTokens.SheetGreen.copy(alpha = 0.22f),
                                selectedLabelColor = OfficeTokens.SheetGreen
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 3. Margin Presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Margin Preset", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple("NORMAL", "Normal", PrintMarginPreset.NORMAL),
                            Triple("NARROW", "Narrow", PrintMarginPreset.NARROW),
                            Triple("WIDE", "Wide", PrintMarginPreset.WIDE)
                        ).forEach { (key, lbl, p) ->
                            FilterChip(
                                selected = preset == key,
                                onClick = { applyPreset(key, p) },
                                label = { Text(lbl, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = OfficeTokens.SheetGreen.copy(alpha = 0.22f),
                                    selectedLabelColor = OfficeTokens.SheetGreen
                                )
                            )
                        }
                        FilterChip(
                            selected = preset == "CUSTOM",
                            onClick = { preset = "CUSTOM" },
                            label = { Text("Custom", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = OfficeTokens.SheetGreen.copy(alpha = 0.22f),
                                selectedLabelColor = OfficeTokens.SheetGreen
                            )
                        )
                    }
                }

                // 4. Custom Margin Steppers (Top, Bottom, Left, Right)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Custom Margins (Inches / cm)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        MarginStepperRow(
                            label = "Top Margin",
                            valueDisplay = formatMargin(topPt),
                            onDec = { topPt = adjustMargin(topPt, -0.1f) },
                            onInc = { topPt = adjustMargin(topPt, 0.1f) }
                        )
                        MarginStepperRow(
                            label = "Bottom Margin",
                            valueDisplay = formatMargin(bottomPt),
                            onDec = { bottomPt = adjustMargin(bottomPt, -0.1f) },
                            onInc = { bottomPt = adjustMargin(bottomPt, 0.1f) }
                        )
                        MarginStepperRow(
                            label = "Left Margin",
                            valueDisplay = formatMargin(leftPt),
                            onDec = { leftPt = adjustMargin(leftPt, -0.1f) },
                            onInc = { leftPt = adjustMargin(leftPt, 0.1f) }
                        )
                        MarginStepperRow(
                            label = "Right Margin",
                            valueDisplay = formatMargin(rightPt),
                            onDec = { rightPt = adjustMargin(rightPt, -0.1f) },
                            onInc = { rightPt = adjustMargin(rightPt, 0.1f) }
                        )
                    }
                }

                // 5. Fit & Header Repeat Options
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fit Sheet on 1 Page", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Auto-scale columns and rows to single page", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = fitToOnePage,
                        onCheckedChange = { fitToOnePage = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = OfficeTokens.SheetGreen)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Repeat Row 1 (Header)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Print titles: repeat top header across pages", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = repeatHeaderRow,
                        onCheckedChange = { repeatHeaderRow = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = OfficeTokens.SheetGreen)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(candidateSetup)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SheetGreen),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Apply & Update Breaks", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun MarginStepperRow(
    label: String,
    valueDisplay: String,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
                onClick = onDec,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(14.dp))
            }
            Text(
                text = valueDisplay,
                fontSize = 12.sp,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 96.dp)
            )
            IconButton(
                onClick = onInc,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase", modifier = Modifier.size(14.dp))
            }
        }
    }
}
