package shree.office.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.engine.*
import shree.office.model.*
import shree.office.ui.components.ColorSwatchRow
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.rememberAdaptiveAccent
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

// Searchable & categorized fx Function Picker dialog covering all 75+ built-in Excel formulas
@Composable
fun FunctionPickerDialog(
    onDismiss: () -> Unit,
    onInsertFormula: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }

    val filtered = remember(search, category) {
        FormulaCatalog.FUNCTIONS.filter { fn ->
            val matchCat = category == "All" || fn.category == category
            val matchText = search.isBlank() ||
                fn.name.contains(search, ignoreCase = true) ||
                fn.description.contains(search, ignoreCase = true)
            matchCat && matchText
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Function (fx • ${FormulaCatalog.FUNCTIONS.size} Functions)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search SUM, VLOOKUP, PMT, IF...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FormulaCatalog.CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.name }) { fn ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    onInsertFormula("=${fn.syntax}")
                                    onDismiss()
                                }
                                .padding(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
                                Text(fn.name, fontWeight = FontWeight.Bold, color = sheetAccent, fontFamily = JetBrainsMonoFamily)
                                Text(fn.category, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(fn.syntax, fontSize = 11.sp, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.primary)
                            Text(fn.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// Live native Jetpack Compose Canvas Chart Dialog supporting Bar, Line, and Pie charts from spreadsheet cells
@Composable
fun SheetChartDialog(
    sheet: Worksheet,
    evaluated: Map<String, EvalValue>,
    initialKind: ChartKind,
    onDismiss: () -> Unit,
    onSaveChart: (SheetChart) -> Unit
) {
    val existing = sheet.charts.firstOrNull()
    var kind by remember { mutableStateOf(existing?.kind ?: initialKind) }
    var title by remember { mutableStateOf(existing?.title ?: "${sheet.name} Chart") }
    var labelCol by remember { mutableIntStateOf(existing?.labelCol ?: 0) }
    var valueCol by remember { mutableIntStateOf(existing?.valueCol ?: 1) }

    // Extracts (label, numericValue) points dynamically from evaluated worksheet cells
    val dataPoints = remember(sheet.cells, evaluated, labelCol, valueCol) {
        val pts = mutableListOf<Pair<String, Double>>()
        for (r in 1 until sheet.rowCount) {
            val lKey = SpreadsheetUtils.toCellKey(r, labelCol)
            val vKey = SpreadsheetUtils.toCellKey(r, valueCol)
            val label = evaluated[lKey]?.asPlainString()?.trim().orEmpty()
            val num = evaluated[vKey]?.toDoubleOrNull()
            if (label.isNotEmpty() && !label.equals("TOTAL", ignoreCase = true) && num != null) {
                pts.add(label to num)
            }
        }
        pts.take(10)
    }

    val chartColors = listOf(
        OfficeTokens.SheetGreen, OfficeTokens.DocBlue, OfficeTokens.SlideOrange,
        OfficeTokens.AccentViolet, OfficeTokens.AccentCyan, OfficeTokens.FolderAmber,
        OfficeTokens.DangerRed, Color(0xFFEC4899)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Live Sheet Chart") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Chart title") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChartKind.entries.forEach { ck ->
                        FilterChip(
                            selected = kind == ck,
                            onClick = { kind = ck },
                            label = { Text(ck.label.substringBefore(" "), fontSize = 11.sp) }
                        )
                    }
                }
                val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Label Col: ${SpreadsheetUtils.colIndexToName(labelCol)}",
                        fontSize = 12.sp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { labelCol = (labelCol + 1) % 6 }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Text(
                        "Value Col: ${SpreadsheetUtils.colIndexToName(valueCol)}",
                        fontSize = 12.sp,
                        color = sheetAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { valueCol = (valueCol + 1) % 6 }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }

                if (dataPoints.isEmpty()) {
                    Text("No numeric data found in column ${SpreadsheetUtils.colIndexToName(valueCol)}. Tap Value Col above to pick a numeric column.", fontSize = 12.sp)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(12.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val maxVal = (dataPoints.maxOfOrNull { kotlin.math.abs(it.second) } ?: 1.0).coerceAtLeast(1.0)
                            when (kind) {
                                ChartKind.BAR -> {
                                    val barSpace = size.width / dataPoints.size
                                    val barW = barSpace * 0.62f
                                    dataPoints.forEachIndexed { idx, (_, value) ->
                                        val ratio = (kotlin.math.abs(value) / maxVal).toFloat()
                                        val barH = size.height * 0.85f * ratio
                                        val left = idx * barSpace + (barSpace - barW) / 2f
                                        drawRect(
                                            color = chartColors[idx % chartColors.size],
                                            topLeft = Offset(left, size.height - barH),
                                            size = Size(barW, barH)
                                        )
                                    }
                                }
                                ChartKind.LINE -> {
                                    val stepX = if (dataPoints.size > 1) size.width / (dataPoints.size - 1) else size.width / 2f
                                    val path = Path()
                                    dataPoints.forEachIndexed { idx, (_, value) ->
                                        val x = idx * stepX
                                        val y = size.height - (kotlin.math.abs(value) / maxVal).toFloat() * size.height * 0.85f - 8f
                                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        drawCircle(color = OfficeTokens.AccentCyan, radius = 7f, center = Offset(x, y))
                                    }
                                    drawPath(path = path, color = OfficeTokens.SheetGreenSoft, style = Stroke(width = 5f))
                                }
                                ChartKind.PIE -> {
                                    val sum = dataPoints.sumOf { kotlin.math.abs(it.second) }.coerceAtLeast(1.0)
                                    val diameter = minOf(size.width, size.height) * 0.88f
                                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                                    var startAngle = -90f
                                    dataPoints.forEachIndexed { idx, (_, value) ->
                                        val sweep = ((kotlin.math.abs(value) / sum) * 360.0).toFloat()
                                        drawArc(
                                            color = chartColors[idx % chartColors.size],
                                            startAngle = startAngle,
                                            sweepAngle = sweep,
                                            useCenter = true,
                                            topLeft = topLeft,
                                            size = Size(diameter, diameter)
                                        )
                                        startAngle += sweep
                                    }
                                }
                            }
                        }
                    }

                    // Chart Legend
                    val legendFmt = remember { DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US)) }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        dataPoints.take(6).forEachIndexed { idx, (lbl, value) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(chartColors[idx % chartColors.size]))
                                Spacer(Modifier.width(6.dp))
                                Text("$lbl: ${legendFmt.format(value)}", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSaveChart(SheetChart(title = title, kind = kind, labelCol = labelCol, valueCol = valueCol))
                onDismiss()
            }) { Text("Save Chart") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// Dialog for selecting cell font color and fill background color
@Composable
fun SheetColorDialog(
    currentTextHex: String,
    currentBgHex: String,
    onDismiss: () -> Unit,
    onApply: (textHex: String, bgHex: String) -> Unit
) {
    var txt by remember { mutableStateOf(currentTextHex) }
    var bg by remember { mutableStateOf(currentBgHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cell Colors") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Text Color", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ColorSwatchRow(selectedHex = txt, onSelectHex = { txt = it })
                Text("Fill Background", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ColorSwatchRow(selectedHex = bg, onSelectHex = { bg = it })
            }
        },
        confirmButton = { Button(onClick = { onApply(txt, bg); onDismiss() }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// Dialog for managing live Conditional Formatting rules (Data Bars, 3-Color Heatmaps, Duplicates, Top-N & threshold rules)
@Composable
fun SheetConditionalFormatDialog(
    activeCol: Int,
    rules: List<ConditionalRule>,
    onDismiss: () -> Unit,
    onAddRule: (ConditionalRule) -> Unit,
    onDeleteRule: (String) -> Unit
) {
    var op by remember { mutableStateOf("DATA_BAR") }
    var threshold by remember { mutableStateOf("3") }
    var fillHex by remember { mutableStateOf("#10B981") }
    val operators = listOf(
        "DATA_BAR" to "Data Bar",
        "HEATMAP" to "Heatmap",
        "TOP_N" to "Top N",
        "DUPLICATES" to "Duplicates",
        ">" to ">",
        "<" to "<",
        ">=" to ">=",
        "<=" to "<=",
        "=" to "=",
        "CONTAINS" to "Text"
    )
    val needsThreshold = op !in setOf("DATA_BAR", "HEATMAP", "DUPLICATES")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conditional Formatting (Col ${SpreadsheetUtils.colIndexToName(activeCol)})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    operators.forEach { (code, label) ->
                        FilterChip(
                            selected = op == code,
                            onClick = {
                                op = code
                                if (code == "TOP_N" && threshold.toIntOrNull() == null) threshold = "3"
                                if (code == "DUPLICATES") fillHex = "#991B1B"
                                if (code == "DATA_BAR") fillHex = "#10B981"
                            },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
                if (needsThreshold) {
                    OutlinedTextField(
                        value = threshold,
                        onValueChange = { threshold = it },
                        label = { Text(if (op == "TOP_N") "Top N count (e.g., 3)" else "Threshold value or text") },
                        singleLine = true
                    )
                } else {
                    val hint = when (op) {
                        "DATA_BAR" -> "Draws proportional horizontal progress bars inside numeric cells."
                        "HEATMAP" -> "Smooth 3-color Red → Yellow → Green scale across column values."
                        else -> "Highlights duplicate values appearing more than once in this column."
                    }
                    Text(hint, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (op != "HEATMAP") {
                    ColorSwatchRow(selectedHex = fillHex, allowClear = false, onSelectHex = { fillHex = it })
                }
                Button(
                    onClick = {
                        val ruleThresh = when (op) {
                            "DATA_BAR" -> "BAR"
                            "HEATMAP" -> "3COLOR"
                            "DUPLICATES" -> "DUP"
                            else -> threshold.ifBlank { "0" }
                        }
                        val textHex = if (op == "DATA_BAR") "#F8FAFC" else "#FFFFFF"
                        onAddRule(ConditionalRule(colIndex = activeCol, operator = op, threshold = ruleThresh, fillHex = fillHex, textHex = textHex))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        when (op) {
                            "DATA_BAR" -> "Apply Data Bars"
                            "HEATMAP" -> "Apply 3-Color Heatmap"
                            "DUPLICATES" -> "Highlight Duplicates"
                            "TOP_N" -> "Highlight Top $threshold"
                            else -> "Add Highlight Rule"
                        }
                    )
                }

                if (rules.isNotEmpty()) {
                    HorizontalDivider()
                    rules.forEach { r ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (r.operator == "HEATMAP") OfficeTokens.FolderAmber
                                        else OfficeTokens.parseHexColor(r.fillHex, OfficeTokens.SheetGreen)
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                            val desc = when (r.operator) {
                                "DATA_BAR" -> "Data Bars"
                                "HEATMAP" -> "3-Color Heatmap"
                                "DUPLICATES" -> "Duplicates"
                                "TOP_N" -> "Top ${r.threshold}"
                                else -> "${r.operator} ${r.threshold}"
                            }
                            Text(
                                "Col ${if (r.colIndex < 0) "All" else SpreadsheetUtils.colIndexToName(r.colIndex)} • $desc",
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteRule(r.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Rule", tint = OfficeTokens.DangerRed)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}
