package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.engine.FormulaEngine
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens
import kotlin.math.abs

// MS Excel Formulas -> Name Manager dialog to define/delete workbook Named Ranges (e.g., TAXRATE -> B2, SALES -> B2:B10)
@Composable
fun SheetNameManagerDialog(
    namedRanges: Map<String, String>,
    suggestedRef: String,
    onDismiss: () -> Unit,
    onAddNamedRange: (name: String, ref: String) -> Unit,
    onDeleteNamedRange: (name: String) -> Unit
) {
    var nameDraft by remember { mutableStateOf("") }
    var refDraft by remember(suggestedRef) { mutableStateOf(suggestedRef) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Name Manager (${namedRanges.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Use named cells/ranges directly in formulas like =SUM(SALES) or =B2*TAXRATE", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' }.uppercase() },
                    label = { Text("Name (e.g., SALES)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = refDraft,
                    onValueChange = { refDraft = it.uppercase() },
                    label = { Text("Refers to (e.g., B2:B10)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = nameDraft.isNotBlank() && refDraft.isNotBlank(),
                    onClick = {
                        onAddNamedRange(nameDraft.trim(), refDraft.trim())
                        nameDraft = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Define Name") }

                if (namedRanges.isNotEmpty()) {
                    HorizontalDivider()
                    LazyColumn(modifier = Modifier.heightIn(max = 160.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(namedRanges.entries.toList(), key = { it.key }) { (k, v) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(k, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = JetBrainsMonoFamily, color = OfficeTokens.SheetGreen)
                                    Text("= $v", fontSize = 11.sp, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteNamedRange(k) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete $k", tint = OfficeTokens.DangerRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

// MS Excel Data -> What-If Analysis -> Goal Seek numerical solver (secant/Newton-Raphson)
@Composable
fun SheetGoalSeekDialog(
    workbook: SheetWorkbook,
    activeSheetIdx: Int,
    defaultTargetCell: String,
    onDismiss: () -> Unit,
    onApplySolution: (changingCell: String, solvedValue: Double) -> Unit
) {
    var setCell by remember { mutableStateOf(defaultTargetCell) }
    var targetValStr by remember { mutableStateOf("1000") }
    var byChangingCell by remember { mutableStateOf("B2") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    // Evaluates the formula cell with a candidate numeric input in changingCell
    fun evalAt(changingKey: String, x: Double): Double? {
        val sheet = workbook.sheets.getOrNull(activeSheetIdx) ?: return null
        val modCells = sheet.cells.toMutableMap()
        val existing = modCells[changingKey] ?: SheetCell()
        modCells[changingKey] = existing.copy(rawValue = x.toString())
        val testWb = workbook.copy(
            sheets = workbook.sheets.mapIndexed { idx, ws -> if (idx == activeSheetIdx) ws.copy(cells = modCells) else ws }
        )
        return FormulaEngine(testWb).evaluateCell(activeSheetIdx, setCell.trim().uppercase()).toDoubleOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What-If: Goal Seek") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Find the exact input value that produces your target formula result.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = setCell, onValueChange = { setCell = it.uppercase() }, label = { Text("Set Formula Cell (e.g. D6)") }, singleLine = true)
                OutlinedTextField(value = targetValStr, onValueChange = { targetValStr = it }, label = { Text("To Target Value (e.g. 5000)") }, singleLine = true)
                OutlinedTextField(value = byChangingCell, onValueChange = { byChangingCell = it.uppercase() }, label = { Text("By Changing Input Cell (e.g. B2)") }, singleLine = true)
                if (statusMsg != null) {
                    Text(statusMsg!!, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OfficeTokens.SheetGreen)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val target = targetValStr.trim().toDoubleOrNull()
                val changeKey = byChangingCell.trim().uppercase()
                if (target == null || changeKey.isEmpty() || setCell.isBlank()) {
                    statusMsg = "Enter valid cell keys and numeric target."
                    return@Button
                }
                val sheet = workbook.sheets.getOrNull(activeSheetIdx)
                val initialX = sheet?.cells?.get(changeKey)?.rawValue?.toDoubleOrNull() ?: 1.0
                var x0 = initialX
                var x1 = if (abs(initialX) < 1e-3) 1.0 else initialX * 1.15 + 1.0
                var f0 = (evalAt(changeKey, x0) ?: Double.NaN) - target
                var f1 = (evalAt(changeKey, x1) ?: Double.NaN) - target

                if (f0.isNaN() || f1.isNaN()) {
                    statusMsg = "Target cell must evaluate to a numeric formula."
                    return@Button
                }
                var solved = x1
                // Secant root-finding iteration (converges rapidly for linear & nonlinear financial formulas)
                for (iter in 0 until 60) {
                    if (abs(f1) < 1e-5) { solved = x1; break }
                    val denom = f1 - f0
                    if (abs(denom) < 1e-12) break
                    val x2 = x1 - f1 * (x1 - x0) / denom
                    val f2 = (evalAt(changeKey, x2) ?: break) - target
                    x0 = x1; f0 = f1; x1 = x2; f1 = f2; solved = x2
                }
                val rounded = kotlin.math.round(solved * 10000.0) / 10000.0
                onApplySolution(changeKey, rounded)
                onDismiss()
            }) { Text("Solve") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// MS Excel Insert -> Sparkline dialog attaching an inline Line, Column Bar, or Win/Loss mini-chart to the active cell
@Composable
fun SheetSparklineDialog(
    cellKey: String,
    currentRange: String,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit
) {
    val parsedPrefix = remember(currentRange) {
        when {
            currentRange.startsWith("BAR:", ignoreCase = true) -> "BAR" to currentRange.substringAfter(":")
            currentRange.startsWith("WINLOSS:", ignoreCase = true) -> "WINLOSS" to currentRange.substringAfter(":")
            currentRange.startsWith("LINE:", ignoreCase = true) -> "LINE" to currentRange.substringAfter(":")
            else -> "LINE" to currentRange
        }
    }
    var style by remember { mutableStateOf(parsedPrefix.first) }
    var rangeDraft by remember { mutableStateOf(parsedPrefix.second.ifBlank { "B2:E2" }) }
    val styles = listOf("LINE" to "Line", "BAR" to "Column", "WINLOSS" to "Win/Loss")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Sparkline ($cellKey)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Renders a live Excel mini-chart directly inside cell $cellKey.", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    styles.forEach { (code, lbl) ->
                        FilterChip(
                            selected = style == code,
                            onClick = { style = code },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = rangeDraft,
                    onValueChange = { rangeDraft = it.uppercase() },
                    label = { Text("Data Range (e.g., B2:E2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val cleaned = rangeDraft.trim()
                onSave(if (cleaned.isEmpty()) null else "$style:$cleaned")
                onDismiss()
            }) { Text("Apply") }
        },
        dismissButton = {
            Row {
                if (currentRange.isNotBlank()) {
                    TextButton(onClick = { onSave(null); onDismiss() }) { Text("Remove", color = OfficeTokens.DangerRed) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

// MS Excel Home -> Paste Special dialog (All, Values Only, Formulas Only, Format Only)
@Composable
fun SheetPasteSpecialDialog(
    onDismiss: () -> Unit,
    onChoose: (mode: String) -> Unit
) {
    val modes = listOf(
        "ALL" to "Paste All (Value + Formula + Style)",
        "VALUES" to "Values Only (Evaluated Result)",
        "FORMULAS" to "Formulas Only (Keep Target Style)",
        "FORMAT" to "Formatting Only (Colors, Bold, Borders)",
        "VALUES_FORMAT" to "Values & Formatting",
        "NO_BORDERS" to "All Except Borders",
        "TRANSPOSE" to "Transpose (Rows ↔ Columns)"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste Special") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { (key, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onChoose(key); onDismiss() }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
