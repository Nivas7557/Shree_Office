package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.engine.EvalValue
import shree.office.engine.SpreadsheetUtils
import shree.office.model.CellValidation
import shree.office.model.Worksheet
import shree.office.ui.components.SubmenuGrid
import shree.office.ui.components.SubmenuTile
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens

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
