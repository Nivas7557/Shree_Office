package shree.office.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.engine.EvalValue
import shree.office.engine.SpreadsheetUtils
import shree.office.model.*
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import java.util.Locale

enum class FlashFillMode(val label: String) {
    FIRST_WORD("First Word"),
    LAST_WORD("Last Word"),
    TITLE_CASE("Title Case"),
    UPPER("UPPER"),
    LOWER("lower"),
    TRIM("Trim"),
    DIGITS_ONLY("Digits"),
    COMBINE_NEXT("Combine + Next"),
    SERIES("Series ↓")
}

enum class PivotAggMode(val label: String) {
    SUM("Sum"),
    AVG("Avg"),
    COUNT("Count"),
    MAX("Max"),
    MIN("Min")
}

data class ColumnStatsSummary(
    val colIndex: Int,
    val headerLabel: String,
    val totalRows: Int,
    val nonEmptyCount: Int,
    val emptyCount: Int,
    val uniqueCount: Int,
    val numericCount: Int,
    val sum: Double?,
    val avg: Double?,
    val min: Double?,
    val max: Double?,
    val topValues: List<Pair<String, Int>>
)

data class PivotRowResult(
    val label: String,
    val count: Int,
    val value: Double
)

// Pure Kotlin data-tool engine powering Flash Fill, Text-to-Columns, Advanced Filter, Column Stats & Pivot Wizard
object SheetsDataToolsEngine {

    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val QUARTERS = listOf("Q1", "Q2", "Q3", "Q4")

    fun matchesAdvancedFilters(
        rowIndex: Int,
        rules: List<AdvancedFilterRule>,
        evaluatedMap: Map<String, EvalValue>,
        duplicateCache: Map<Int, Set<String>>
    ): Boolean {
        if (rules.isEmpty()) return true
        var acc = evaluateSingleRule(rowIndex, rules.first(), evaluatedMap, duplicateCache)
        for (i in 1 until rules.size) {
            val rule = rules[i]
            val cur = evaluateSingleRule(rowIndex, rule, evaluatedMap, duplicateCache)
            acc = if (rule.logic.equals("OR", ignoreCase = true)) (acc || cur) else (acc && cur)
        }
        return acc
    }

    fun buildDuplicateValueCache(
        rules: List<AdvancedFilterRule>,
        rowCount: Int,
        evaluatedMap: Map<String, EvalValue>
    ): Map<Int, Set<String>> {
        val dupCols = rules.filter { it.operator == "DUPLICATES" }.map { it.colIndex }.toSet()
        if (dupCols.isEmpty()) return emptyMap()
        val out = mutableMapOf<Int, Set<String>>()
        for (col in dupCols) {
            val counts = mutableMapOf<String, Int>()
            for (r in 1 until rowCount) {
                val txt = evaluatedMap[SpreadsheetUtils.toCellKey(r, col)]?.asPlainString()?.trim()?.lowercase(Locale.US).orEmpty()
                if (txt.isNotEmpty()) counts[txt] = (counts[txt] ?: 0) + 1
            }
            out[col] = counts.filterValues { it > 1 }.keys
        }
        return out
    }

    private fun evaluateSingleRule(
        rowIndex: Int,
        rule: AdvancedFilterRule,
        evaluatedMap: Map<String, EvalValue>,
        duplicateCache: Map<Int, Set<String>>
    ): Boolean {
        val ev = evaluatedMap[SpreadsheetUtils.toCellKey(rowIndex, rule.colIndex)]
        val text = ev?.asPlainString()?.trim().orEmpty()
        val num = ev?.toDoubleOrNull()
        val q = rule.value.trim()
        val qNum = q.toDoubleOrNull()
        return when (rule.operator) {
            "CONTAINS" -> q.isEmpty() || text.contains(q, ignoreCase = true)
            "EQUALS" -> if (num != null && qNum != null) num == qNum else text.equals(q, ignoreCase = true)
            "NOT_EQUALS" -> if (num != null && qNum != null) num != qNum else !text.equals(q, ignoreCase = true)
            "STARTS_WITH" -> q.isEmpty() || text.startsWith(q, ignoreCase = true)
            "GREATER_THAN" -> if (num != null && qNum != null) num > qNum else false
            "LESS_THAN" -> if (num != null && qNum != null) num < qNum else false
            "NOT_EMPTY" -> text.isNotEmpty()
            "DUPLICATES" -> text.lowercase(Locale.US) in (duplicateCache[rule.colIndex] ?: emptySet())
            else -> true
        }
    }

    fun splitTextValue(raw: String, delimiter: String, trimSpaces: Boolean): List<String> {
        if (delimiter.isEmpty()) return listOf(if (trimSpaces) raw.trim() else raw)
        val tokens = raw.split(delimiter)
        return tokens.map { if (trimSpaces) it.trim() else it }
    }

    fun generateSeriesValues(seed: String, prevSeed: String, count: Int): List<String> {
        val s = seed.trim()
        val p = prevSeed.trim()
        return when {
            s.toDoubleOrNull() != null -> {
                val cur = s.toDouble()
                val step = p.toDoubleOrNull()?.let { cur - it } ?: 1.0
                (1..count).map { i ->
                    val v = cur + step * i
                    if (v == v.toLong().toDouble()) v.toLong().toString() else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
                }
            }
            MONTHS.indexOfFirst { it.equals(s, ignoreCase = true) } >= 0 -> {
                val idx = MONTHS.indexOfFirst { it.equals(s, ignoreCase = true) }
                (1..count).map { MONTHS[(idx + it) % 12] }
            }
            DAYS.indexOfFirst { it.equals(s, ignoreCase = true) } >= 0 -> {
                val idx = DAYS.indexOfFirst { it.equals(s, ignoreCase = true) }
                (1..count).map { DAYS[(idx + it) % 7] }
            }
            QUARTERS.indexOfFirst { it.equals(s, ignoreCase = true) } >= 0 -> {
                val idx = QUARTERS.indexOfFirst { it.equals(s, ignoreCase = true) }
                (1..count).map { QUARTERS[(idx + it) % 4] }
            }
            else -> List(count) { s }
        }
    }

    fun computeFlashFillPairs(
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        sourceCol: Int,
        startRow: Int,
        mode: FlashFillMode,
        separator: String = " "
    ): List<Pair<Int, String>> {
        if (mode == FlashFillMode.SERIES) {
            val seed = sheet.cells[SpreadsheetUtils.toCellKey(startRow, sourceCol)]?.rawValue.orEmpty()
            val prev = if (startRow > 0) sheet.cells[SpreadsheetUtils.toCellKey(startRow - 1, sourceCol)]?.rawValue.orEmpty() else ""
            val vals = generateSeriesValues(seed, prev, count = 5)
            return vals.mapIndexedNotNull { idx, v ->
                val r = startRow + idx + 1
                if (r < sheet.rowCount) r to v else null
            }
        }
        val maxDataRow = sheet.cells.keys
            .mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }
            .maxOrNull() ?: startRow
        val results = mutableListOf<Pair<Int, String>>()
        for (r in 1..maxDataRow.coerceAtLeast(1)) {
            val src = evaluated[SpreadsheetUtils.toCellKey(r, sourceCol)]?.asPlainString()
                ?: sheet.cells[SpreadsheetUtils.toCellKey(r, sourceCol)]?.rawValue.orEmpty()
            if (src.isBlank()) continue
            val transformed = when (mode) {
                FlashFillMode.FIRST_WORD -> src.trim().substringBefore(" ")
                FlashFillMode.LAST_WORD -> src.trim().substringAfterLast(" ")
                FlashFillMode.TITLE_CASE -> src.trim().split(Regex("\\s+")).joinToString(" ") { w ->
                    w.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
                }
                FlashFillMode.UPPER -> src.uppercase(Locale.US)
                FlashFillMode.LOWER -> src.lowercase(Locale.US)
                FlashFillMode.TRIM -> src.trim().replace(Regex("\\s+"), " ")
                FlashFillMode.DIGITS_ONLY -> src.filter { it.isDigit() || it == '.' }
                FlashFillMode.COMBINE_NEXT -> {
                    val nextTxt = evaluated[SpreadsheetUtils.toCellKey(r, sourceCol + 1)]?.asPlainString().orEmpty()
                    if (nextTxt.isBlank()) src.trim() else "${src.trim()}$separator${nextTxt.trim()}"
                }
                FlashFillMode.SERIES -> src
            }
            results.add(r to transformed)
        }
        return results
    }

    fun computeColumnStats(
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        colIndex: Int
    ): ColumnStatsSummary {
        val header = evaluated[SpreadsheetUtils.toCellKey(0, colIndex)]?.asPlainString()
            ?.takeIf { it.isNotBlank() } ?: "Col ${SpreadsheetUtils.colIndexToName(colIndex)}"
        val maxRow = (sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: 1).coerceAtLeast(1)
        val nonEmpty = mutableListOf<String>()
        val nums = mutableListOf<Double>()
        var emptyCount = 0
        for (r in 1..maxRow) {
            val ev = evaluated[SpreadsheetUtils.toCellKey(r, colIndex)]
            val txt = ev?.asPlainString()?.trim().orEmpty()
            if (txt.isEmpty()) emptyCount++ else {
                nonEmpty.add(txt)
                ev?.toDoubleOrNull()?.let { nums.add(it) }
            }
        }
        val freq = nonEmpty.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6).map { it.key to it.value }
        return ColumnStatsSummary(
            colIndex = colIndex,
            headerLabel = header,
            totalRows = maxRow,
            nonEmptyCount = nonEmpty.size,
            emptyCount = emptyCount,
            uniqueCount = nonEmpty.map { it.lowercase(Locale.US) }.toSet().size,
            numericCount = nums.size,
            sum = if (nums.isNotEmpty()) nums.sum() else null,
            avg = if (nums.isNotEmpty()) nums.average() else null,
            min = nums.minOrNull(),
            max = nums.maxOrNull(),
            topValues = freq
        )
    }

    fun computePivot(
        sheet: Worksheet,
        evaluated: Map<String, EvalValue>,
        groupCol: Int,
        valueCol: Int,
        agg: PivotAggMode
    ): Pair<List<PivotRowResult>, Double> {
        val buckets = linkedMapOf<String, MutableList<Double>>()
        for (r in 1 until sheet.rowCount) {
            val gVal = evaluated[SpreadsheetUtils.toCellKey(r, groupCol)]?.asPlainString()?.trim().orEmpty()
            if (gVal.isEmpty() || gVal.equals("TOTAL", ignoreCase = true)) continue
            val nVal = evaluated[SpreadsheetUtils.toCellKey(r, valueCol)]?.toDoubleOrNull()
            if (agg == PivotAggMode.COUNT) {
                buckets.getOrPut(gVal) { mutableListOf() }.add(nVal ?: 1.0)
            } else if (nVal != null) {
                buckets.getOrPut(gVal) { mutableListOf() }.add(nVal)
            }
        }
        val rows = buckets.map { (k, nums) ->
            val aggVal = when (agg) {
                PivotAggMode.SUM -> nums.sum()
                PivotAggMode.AVG -> if (nums.isNotEmpty()) nums.average() else 0.0
                PivotAggMode.COUNT -> nums.size.toDouble()
                PivotAggMode.MAX -> nums.maxOrNull() ?: 0.0
                PivotAggMode.MIN -> nums.minOrNull() ?: 0.0
            }
            PivotRowResult(label = k, count = nums.size, value = aggVal)
        }
        val grandTotal = when (agg) {
            PivotAggMode.SUM, PivotAggMode.COUNT -> rows.sumOf { it.value }
            PivotAggMode.AVG -> if (rows.isNotEmpty()) rows.map { it.value }.average() else 0.0
            PivotAggMode.MAX -> rows.maxOfOrNull { it.value } ?: 0.0
            PivotAggMode.MIN -> rows.minOfOrNull { it.value } ?: 0.0
        }
        return rows to grandTotal
    }
}

// Single-tap horizontal mobile formatting strip (replaces clunky 6-tab Format Cells desktop modal)
@Composable
fun SheetsQuickFormatStrip(
    style: CellStyle,
    isMerged: Boolean,
    accentColor: Color,
    onMutateStyle: ((CellStyle) -> CellStyle) -> Unit,
    onToggleMerge: () -> Unit,
    onOpenColors: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerHigh.copy(alpha = 0.96f),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sheets_quick_format_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            FormatChipButton(label = "B", bold = true, active = style.bold, accent = accentColor, tag = "fmt_bold") {
                onMutateStyle { it.copy(bold = !it.bold) }
            }
            FormatChipButton(label = "I", italic = true, active = style.italic, accent = accentColor, tag = "fmt_italic") {
                onMutateStyle { it.copy(italic = !it.italic) }
            }
            FormatChipButton(label = "U", active = style.underline, accent = accentColor, tag = "fmt_underline") {
                onMutateStyle { it.copy(underline = !it.underline) }
            }
            FormatIconButton(
                icon = when (style.align) {
                    HorizontalAlign.CENTER -> Icons.Default.FormatAlignCenter
                    HorizontalAlign.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
                    else -> Icons.AutoMirrored.Filled.FormatAlignLeft
                },
                desc = "Cycle Alignment",
                active = style.align != HorizontalAlign.LEFT,
                accent = accentColor,
                tag = "fmt_align"
            ) {
                onMutateStyle { cur ->
                    val next = when (cur.align) {
                        HorizontalAlign.LEFT -> HorizontalAlign.CENTER
                        HorizontalAlign.CENTER -> HorizontalAlign.RIGHT
                        else -> HorizontalAlign.LEFT
                    }
                    cur.copy(align = next)
                }
            }
            FormatIconButton(icon = Icons.AutoMirrored.Filled.WrapText, desc = "Wrap Text", active = style.wrapText, accent = accentColor, tag = "fmt_wrap") {
                onMutateStyle { it.copy(wrapText = !it.wrapText) }
            }
            FormatIconButton(icon = Icons.AutoMirrored.Filled.MergeType, desc = "Merge", active = isMerged, accent = accentColor, tag = "fmt_merge", onClick = onToggleMerge)
            VerticalDivider(modifier = Modifier.height(20.dp).padding(horizontal = 2.dp))
            FormatChipButton(label = "₹", active = style.numberFormat == NumberFormatType.CURRENCY_INR, accent = accentColor, tag = "fmt_inr") {
                onMutateStyle { it.copy(numberFormat = if (it.numberFormat == NumberFormatType.CURRENCY_INR) NumberFormatType.GENERAL else NumberFormatType.CURRENCY_INR, align = HorizontalAlign.RIGHT) }
            }
            FormatChipButton(label = "%", active = style.numberFormat == NumberFormatType.PERCENT, accent = accentColor, tag = "fmt_pct") {
                onMutateStyle { it.copy(numberFormat = if (it.numberFormat == NumberFormatType.PERCENT) NumberFormatType.GENERAL else NumberFormatType.PERCENT, align = HorizontalAlign.RIGHT) }
            }
            FormatChipButton(label = ",", active = style.numberFormat == NumberFormatType.NUMBER, accent = accentColor, tag = "fmt_comma") {
                onMutateStyle { it.copy(numberFormat = if (it.numberFormat == NumberFormatType.NUMBER) NumberFormatType.GENERAL else NumberFormatType.NUMBER, align = HorizontalAlign.RIGHT) }
            }
            FormatChipButton(label = ".0+", active = false, accent = accentColor, tag = "fmt_dec_inc") {
                onMutateStyle { it.copy(decimals = (it.decimals + 1).coerceAtMost(6)) }
            }
            FormatChipButton(label = ".0-", active = false, accent = accentColor, tag = "fmt_dec_dec") {
                onMutateStyle { it.copy(decimals = (it.decimals - 1).coerceAtLeast(0)) }
            }
            FormatIconButton(icon = Icons.Default.BorderAll, desc = "Cycle Border", active = style.borderStyle != CellBorderStyle.DEFAULT, accent = accentColor, tag = "fmt_border") {
                onMutateStyle { cur ->
                    val all = CellBorderStyle.entries
                    cur.copy(borderStyle = all[(all.indexOf(cur.borderStyle) + 1) % all.size])
                }
            }
            FormatIconButton(icon = Icons.Default.FormatColorFill, desc = "Fill & Text Color", active = style.bgColorHex.isNotBlank() || style.textColorHex.isNotBlank(), accent = accentColor, tag = "fmt_colors", onClick = onOpenColors)
        }
    }
}

@Composable
private fun FormatChipButton(
    label: String,
    active: Boolean,
    accent: Color,
    tag: String,
    bold: Boolean = false,
    italic: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (bold || active) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
            color = if (active) accent else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FormatIconButton(
    icon: ImageVector,
    desc: String,
    active: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = if (active) accent else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// #8 Editing: Mobile Flash Fill dialog with smart transforms & live column preview
@Composable
fun SheetFlashFillDialog(
    sheet: Worksheet,
    evaluated: Map<String, EvalValue>,
    selectedRow: Int,
    selectedCol: Int,
    onDismiss: () -> Unit,
    onApply: (destCol: Int, updates: List<Pair<Int, String>>) -> Unit
) {
    var mode by remember { mutableStateOf(FlashFillMode.FIRST_WORD) }
    var writeNextCol by remember { mutableStateOf(true) }
    var sep by remember { mutableStateOf(" ") }
    val destCol = if (mode == FlashFillMode.SERIES) selectedCol else if (writeNextCol) (selectedCol + 1).coerceAtMost(sheet.colCount - 1) else selectedCol

    val preview = remember(sheet.cells, evaluated, selectedCol, selectedRow, mode, sep) {
        SheetsDataToolsEngine.computeFlashFillPairs(sheet, evaluated, selectedCol, selectedRow, mode, sep)
    }

    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = crystal.popoverBg,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        title = { Text("Flash Fill & Pattern") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Source: Col ${SpreadsheetUtils.colIndexToName(selectedCol)} → Target: Col ${SpreadsheetUtils.colIndexToName(destCol)}",
                    fontSize = 11.5.sp,
                    color = OfficeTokens.SheetGreen,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlashFillMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label, fontSize = 11.5.sp) },
                            modifier = Modifier.testTag("flash_mode_${m.name.lowercase(Locale.US)}")
                        )
                    }
                }
                if (mode == FlashFillMode.COMBINE_NEXT) {
                    OutlinedTextField(
                        value = sep,
                        onValueChange = { sep = it },
                        label = { Text("Join separator (e.g. space, -, ,)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (mode != FlashFillMode.SERIES) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Write to adjacent Col ${SpreadsheetUtils.colIndexToName((selectedCol + 1).coerceAtMost(sheet.colCount - 1))}", fontSize = 12.sp)
                        Switch(checked = writeNextCol, onCheckedChange = { writeNextCol = it })
                    }
                }
                HorizontalDivider()
                Text("Live Preview (${preview.size} rows)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                if (preview.isEmpty()) {
                    Text("No populated rows found in this column.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    preview.take(6).forEach { (r, v) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Row ${r + 1}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = JetBrainsMonoFamily)
                            Text(v, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = preview.isNotEmpty(),
                onClick = { onApply(destCol, preview); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SheetGreen),
                modifier = Modifier.testTag("flash_fill_apply_btn")
            ) { Text("Apply (${preview.size})") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// #8 Editing: Mobile Text to Columns wizard with delimiter picker & live split preview
@Composable
fun SheetTextToColumnsDialog(
    sheet: Worksheet,
    selectedRow: Int,
    selectedCol: Int,
    onDismiss: () -> Unit,
    onApply: (delimiter: String, applyWholeCol: Boolean, trimSpaces: Boolean) -> Unit
) {
    val presets = listOf("," to "Comma (,)", ";" to "Semicolon (;)", "\t" to "Tab", " " to "Space", "|" to "Pipe (|)")
    var delimiter by remember { mutableStateOf(",") }
    var applyWholeCol by remember { mutableStateOf(true) }
    var trimSpaces by remember { mutableStateOf(true) }

    val previewRows = remember(sheet.cells, selectedRow, selectedCol, delimiter, applyWholeCol, trimSpaces) {
        val targetRows = if (applyWholeCol) {
            sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it) }
                .filter { it.second == selectedCol && it.first >= 0 }
                .map { it.first }
                .sorted()
                .take(5)
        } else listOf(selectedRow)
        targetRows.mapNotNull { r ->
            val raw = sheet.cells[SpreadsheetUtils.toCellKey(r, selectedCol)]?.rawValue.orEmpty()
            if (raw.isBlank()) null else r to SheetsDataToolsEngine.splitTextValue(raw, delimiter, trimSpaces)
        }
    }

    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = crystal.popoverBg,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        title = { Text("Text to Columns") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (d, lbl) ->
                        FilterChip(
                            selected = delimiter == d,
                            onClick = { delimiter = d },
                            label = { Text(lbl, fontSize = 11.5.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = if (delimiter == "\t") "\\t" else delimiter,
                    onValueChange = { delimiter = if (it == "\\t") "\t" else it.take(2) },
                    label = { Text("Custom delimiter") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Apply to entire Col ${SpreadsheetUtils.colIndexToName(selectedCol)}", fontSize = 12.sp)
                    Switch(checked = applyWholeCol, onCheckedChange = { applyWholeCol = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Trim whitespace", fontSize = 12.sp)
                    Switch(checked = trimSpaces, onCheckedChange = { trimSpaces = it })
                }
                HorizontalDivider()
                Text("Split Preview", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                previewRows.forEach { (r, parts) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("R${r + 1}:", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        parts.forEach { p ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = OfficeTokens.SheetGreen.copy(alpha = 0.14f)
                            ) {
                                Text(p, fontSize = 11.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(delimiter, applyWholeCol, trimSpaces); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SheetGreen),
                modifier = Modifier.testTag("t2c_apply_btn")
            ) { Text("Split") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// #8 Editing: Mobile multi-condition Advanced Filter dialog (AND/OR rules, numeric & duplicate filters)
@Composable
fun SheetAdvancedFilterDialog(
    sheet: Worksheet,
    evaluated: Map<String, EvalValue>,
    selectedCol: Int,
    onDismiss: () -> Unit,
    onApply: (List<AdvancedFilterRule>) -> Unit
) {
    val operators = listOf(
        "CONTAINS" to "Contains",
        "EQUALS" to "Equals",
        "NOT_EQUALS" to "Not Equal",
        "STARTS_WITH" to "Starts With",
        "GREATER_THAN" to ">",
        "LESS_THAN" to "<",
        "NOT_EMPTY" to "Not Empty",
        "DUPLICATES" to "Duplicates"
    )
    var rules by remember {
        mutableStateOf(
            if (sheet.advancedFilters.isNotEmpty()) sheet.advancedFilters
            else listOf(AdvancedFilterRule(colIndex = selectedCol, operator = "CONTAINS", value = sheet.filterQuery))
        )
    }

    val matchCount = remember(rules, evaluated, sheet.rowCount) {
        val dupCache = SheetsDataToolsEngine.buildDuplicateValueCache(rules, sheet.rowCount, evaluated)
        (1 until sheet.rowCount).count { r ->
            val rowHasData = (0 until sheet.colCount).any { c -> evaluated[SpreadsheetUtils.toCellKey(r, c)]?.asPlainString()?.isNotBlank() == true }
            rowHasData && SheetsDataToolsEngine.matchesAdvancedFilters(r, rules, evaluated, dupCache)
        }
    }

    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = crystal.popoverBg,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        title = { Text("Advanced Filter") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Matching data rows: $matchCount", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.SheetGreen)
                rules.forEachIndexed { idx, rule ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (idx > 0) {
                                        FilterChip(
                                            selected = rule.logic == "OR",
                                            onClick = {
                                                val nextLogic = if (rule.logic == "AND") "OR" else "AND"
                                                rules = rules.mapIndexed { i, r -> if (i == idx) r.copy(logic = nextLogic) else r }
                                            },
                                            label = { Text(rule.logic, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                                        )
                                    }
                                    FilterChip(
                                        selected = true,
                                        onClick = {
                                            val nextCol = (rule.colIndex + 1) % sheet.colCount.coerceAtMost(12)
                                            rules = rules.mapIndexed { i, r -> if (i == idx) r.copy(colIndex = nextCol) else r }
                                        },
                                        label = { Text("Col ${SpreadsheetUtils.colIndexToName(rule.colIndex)}", fontSize = 11.sp) }
                                    )
                                }
                                if (rules.size > 1) {
                                    IconButton(onClick = { rules = rules.filterIndexed { i, _ -> i != idx } }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Rule", tint = OfficeTokens.DangerRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                operators.forEach { (op, lbl) ->
                                    FilterChip(
                                        selected = rule.operator == op,
                                        onClick = { rules = rules.mapIndexed { i, r -> if (i == idx) r.copy(operator = op) else r } },
                                        label = { Text(lbl, fontSize = 10.5.sp) }
                                    )
                                }
                            }
                            if (rule.operator != "NOT_EMPTY" && rule.operator != "DUPLICATES") {
                                OutlinedTextField(
                                    value = rule.value,
                                    onValueChange = { v -> rules = rules.mapIndexed { i, r -> if (i == idx) r.copy(value = v) else r } },
                                    label = { Text("Value") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                TextButton(
                    onClick = { rules = rules + AdvancedFilterRule(colIndex = selectedCol, operator = "CONTAINS", logic = "AND") },
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Condition")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(rules); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SheetGreen),
                modifier = Modifier.testTag("adv_filter_apply_btn")
            ) { Text("Apply ($matchCount)") }
        },
        dismissButton = {
            TextButton(onClick = { onApply(emptyList()); onDismiss() }) {
                Text("Clear All", color = OfficeTokens.DangerRed)
            }
        }
    )
}

// Google Sheets Data -> Column Stats mobile dialog
@Composable
fun SheetColumnStatsDialog(
    sheet: Worksheet,
    evaluated: Map<String, EvalValue>,
    selectedCol: Int,
    onDismiss: () -> Unit
) {
    val stats = remember(sheet.cells, evaluated, selectedCol) {
        SheetsDataToolsEngine.computeColumnStats(sheet, evaluated, selectedCol)
    }

    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = crystal.popoverBg,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        title = { Text("Column Stats • ${SpreadsheetUtils.colIndexToName(selectedCol)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stats.headerLabel, fontWeight = FontWeight.Bold, color = OfficeTokens.SheetGreen)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatBadge("Non-empty", "${stats.nonEmptyCount}")
                    StatBadge("Empty", "${stats.emptyCount}")
                    StatBadge("Unique", "${stats.uniqueCount}")
                }
                if (stats.sum != null) {
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatBadge("Sum", EvalValue.Num(stats.sum).asPlainString())
                        StatBadge("Avg", EvalValue.Num(stats.avg ?: 0.0).asPlainString())
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatBadge("Min", EvalValue.Num(stats.min ?: 0.0).asPlainString())
                        StatBadge("Max", EvalValue.Num(stats.max ?: 0.0).asPlainString())
                    }
                }
                if (stats.topValues.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Top Values", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    val maxFreq = (stats.topValues.maxOfOrNull { it.second } ?: 1).toFloat()
                    stats.topValues.forEach { (label, count) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(label, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text("$count", fontSize = 11.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((count / maxFreq).coerceIn(0.05f, 1f))
                                        .fillMaxHeight()
                                        .background(OfficeTokens.SheetGreen)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun StatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFamily)
    }
}

// #4 Advanced PivotTable Step-by-Step Mobile Wizard (Rows -> Values -> Metric & Export to New Sheet)
@Composable
fun SheetPivotWizardDialog(
    sheet: Worksheet,
    evaluated: Map<String, EvalValue>,
    onDismiss: () -> Unit,
    onCreatePivotSheet: (title: String, rows: List<PivotRowResult>, agg: PivotAggMode, grandTotal: Double) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var groupCol by remember { mutableIntStateOf(0) }
    val maxColIdx = (sheet.colCount - 1).coerceAtLeast(0)
    var valueCol by remember { mutableIntStateOf(1.coerceAtMost(maxColIdx)) }
    var aggMode by remember { mutableStateOf(PivotAggMode.SUM) }

    val availableCols = remember(sheet.colCount, evaluated) {
        val maxUsed = sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.second }.maxOrNull() ?: 3
        val upperCol = maxUsed.coerceIn(minOf(2, maxColIdx), maxColIdx)
        (0..upperCol).map { c ->
            val hdr = evaluated[SpreadsheetUtils.toCellKey(0, c)]?.asPlainString()?.takeIf { it.isNotBlank() }
                ?: "Col ${SpreadsheetUtils.colIndexToName(c)}"
            c to hdr
        }
    }

    val (pivotRows, grandTotal) = remember(sheet.cells, evaluated, groupCol, valueCol, aggMode) {
        SheetsDataToolsEngine.computePivot(sheet, evaluated, groupCol, valueCol, aggMode)
    }

    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = crystal.popoverBg,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        title = {
            Column {
                Text("Pivot Wizard • Step ${step + 1}/3", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    when (step) {
                        0 -> "Choose Category / Row column"
                        1 -> "Choose Value column to aggregate"
                        else -> "Metric & live summary"
                    },
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            AnimatedContent(targetState = step, label = "pivot_step") { s ->
                when (s) {
                    0 -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableCols.forEach { (c, hdr) ->
                            WizardChoiceRow(
                                label = "${SpreadsheetUtils.colIndexToName(c)} • $hdr",
                                selected = groupCol == c
                            ) { groupCol = c }
                        }
                    }
                    1 -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableCols.forEach { (c, hdr) ->
                            WizardChoiceRow(
                                label = "${SpreadsheetUtils.colIndexToName(c)} • $hdr",
                                selected = valueCol == c
                            ) { valueCol = c }
                        }
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PivotAggMode.entries.forEach { m ->
                                FilterChip(
                                    selected = aggMode == m,
                                    onClick = { aggMode = m },
                                    label = { Text(m.label, fontSize = 11.5.sp) }
                                )
                            }
                        }
                        if (pivotRows.isEmpty()) {
                            Text("No matching rows found for this column pair.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 200.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                items(pivotRows, key = { it.label }) { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(item.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.3f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.count}", fontSize = 11.sp, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
                                        Text(EvalValue.Num(item.value).asPlainString(), fontSize = 12.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = OfficeTokens.SheetGreen)
                                    }
                                }
                            }
                            HorizontalDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Grand ${aggMode.label}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(EvalValue.Num(grandTotal).asPlainString(), fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = JetBrainsMonoFamily, color = OfficeTokens.SheetGreen)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step < 2) {
                Button(
                    onClick = { step++ },
                    colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SheetGreen)
                ) { Text("Next") }
            } else {
                Button(
                    enabled = pivotRows.isNotEmpty(),
                    onClick = {
                        val title = "Pivot_${SpreadsheetUtils.colIndexToName(groupCol)}"
                        onCreatePivotSheet(title, pivotRows, aggMode, grandTotal)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SheetGreen),
                    modifier = Modifier.testTag("pivot_create_sheet_btn")
                ) { Text("Create Sheet") }
            }
        },
        dismissButton = {
            Row {
                if (step > 0) TextButton(onClick = { step-- }) { Text("Back") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
private fun WizardChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) OfficeTokens.SheetGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) OfficeTokens.SheetGreen else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        if (selected) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OfficeTokens.SheetGreen, modifier = Modifier.size(18.dp))
    }
}
