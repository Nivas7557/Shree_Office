package shree.office.officesuite

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import shree.office.engine.SpreadsheetUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

// Classic MS Excel color palette used to pair formula references with grid cell borders
private val FORMULA_REF_PALETTE = listOf(
    Color(0xFF2563EB), // Blue
    Color(0xFFDC2626), // Red
    Color(0xFF7C3AED), // Purple
    Color(0xFF059669), // Emerald
    Color(0xFFD97706), // Amber
    Color(0xFF0891B2)  // Cyan
)

internal data class FormulaRefHighlight(
    val textStart: Int,
    val textEnd: Int,
    val range: WsCellRange,
    val color: Color
)

private val FORMULA_REF_REGEX = Regex(
    """"(?:[^"]|"")*"|(\$?[A-Za-z]{1,3}\$?\d+):(\$?[A-Za-z]{1,3}\$?\d+)|(\$?[A-Za-z]{1,3}\$?\d+)(?!\s*\()"""
)

// Parses local cell and range references inside a live formula (ignoring quoted strings & function names)
internal fun extractFormulaRefHighlights(formulaText: String): List<FormulaRefHighlight> {
    if (!formulaText.trimStart().startsWith("=")) return emptyList()
    val out = mutableListOf<FormulaRefHighlight>()
    var colorIdx = 0
    val refColorMap = mutableMapOf<String, Color>()

    for (m in FORMULA_REF_REGEX.findAll(formulaText)) {
        val g1 = m.groups[1]?.value
        val g2 = m.groups[2]?.value
        val g3 = m.groups[3]?.value
        val token = when {
            g1 != null && g2 != null -> {
                val p1 = SpreadsheetUtils.parseCellKey(g1.uppercase(Locale.US).replace("$", ""))
                val p2 = SpreadsheetUtils.parseCellKey(g2.uppercase(Locale.US).replace("$", ""))
                if (p1 != null && p2 != null) {
                    val range = WsCellRange(p1.first, p1.second, p2.first, p2.second).normalized()
                    val key = "${range.startRow}:${range.startCol}:${range.endRow}:${range.endCol}"
                    val col = refColorMap.getOrPut(key) {
                        FORMULA_REF_PALETTE[colorIdx++ % FORMULA_REF_PALETTE.size]
                    }
                    out.add(FormulaRefHighlight(m.range.first, m.range.last + 1, range, col))
                }
                true
            }
            g3 != null -> {
                val p1 = SpreadsheetUtils.parseCellKey(g3.uppercase(Locale.US).replace("$", ""))
                if (p1 != null) {
                    val range = WsCellRange(p1.first, p1.second, p1.first, p1.second)
                    val key = "${p1.first}:${p1.second}"
                    val col = refColorMap.getOrPut(key) {
                        FORMULA_REF_PALETTE[colorIdx++ % FORMULA_REF_PALETTE.size]
                    }
                    out.add(FormulaRefHighlight(m.range.first, m.range.last + 1, range, col))
                }
                true
            }
            else -> false
        }
        if (token && out.size > 40) break
    }
    return out
}

// Builds color-coded AnnotatedString for the formula bar with exact length parity for OffsetMapping.Identity
internal fun buildColoredFormulaAnnotatedString(
    formulaText: String,
    highlights: List<FormulaRefHighlight>,
    baseColor: Color
): AnnotatedString {
    if (highlights.isEmpty()) return AnnotatedString(formulaText)
    return buildAnnotatedString {
        append(formulaText)
        addStyle(SpanStyle(color = baseColor), 0, formulaText.length)
        highlights.forEach { hl ->
            val start = hl.textStart.coerceIn(0, formulaText.length)
            val end = hl.textEnd.coerceIn(start, formulaText.length)
            if (end > start) {
                addStyle(
                    SpanStyle(color = hl.color, fontWeight = FontWeight.SemiBold),
                    start,
                    end
                )
            }
        }
    }
}

private val DAYS_SHORT = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val DAYS_LONG = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
private val MONTHS_SHORT = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val MONTHS_LONG = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)
private val TRAILING_NUM_REGEX = Regex("^(.*?)(\\d+)$")
private val ISO_DATE_REGEX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

// Computes the next auto-filled value given 1+ source values, stepping row/col offset for formulas, numbers, dates & names
internal fun computeAutoFillNextValue(
    sources: List<String>,
    stepIndex: Int,
    dRowPerStep: Int,
    dColPerStep: Int
): String {
    if (sources.isEmpty() || stepIndex <= 0) return ""
    val last = sources.last().trim()
    val srcCount = sources.size
    val totalOffset = srcCount - 1 + stepIndex

    // 1. Formula: shift relative cell references while preserving $ absolute anchors
    if (last.startsWith("=")) {
        val src = sources[(stepIndex - 1) % srcCount]
        val extraSteps = srcCount * ((stepIndex - 1) / srcCount) + (stepIndex - 1) % srcCount + 1
        return if (src.startsWith("=")) {
            shiftFormulaReferences(src, dRow = dRowPerStep * extraSteps, dCol = dColPerStep * extraSteps)
        } else {
            shiftFormulaReferences(last, dRow = dRowPerStep * stepIndex, dCol = dColPerStep * stepIndex)
        }
    }

    // 2. Numeric linear sequence (e.g., 10, 20 -> 30, 40; single number copies or increments cleanly)
    val nums = sources.map { it.trim().replace(",", "").toDoubleOrNull() }
    if (nums.all { it != null }) {
        val cleanNums = nums.filterNotNull()
        val delta = if (cleanNums.size >= 2) cleanNums.last() - cleanNums[cleanNums.size - 2] else 0.0
        val next = cleanNums.last() + delta * stepIndex
        val isIntLike = cleanNums.all { it % 1.0 == 0.0 } && delta % 1.0 == 0.0
        return if (isIntLike) next.roundToLong().toString()
        else String.format(Locale.US, "%.2f", next).trimEnd('0').trimEnd('.')
    }

    // 3. ISO date sequence (YYYY-MM-DD)
    val dateMatch = ISO_DATE_REGEX.matchEntire(last)
    if (dateMatch != null) {
        return runCatching {
            val base = LocalDate.parse(last, DateTimeFormatter.ISO_LOCAL_DATE)
            base.plusDays(stepIndex.toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
        }.getOrDefault(last)
    }

    // 4. Weekday / Month name cycling (preserving capitalization)
    listOf(DAYS_SHORT, DAYS_LONG, MONTHS_SHORT, MONTHS_LONG).forEach { seq ->
        val idx = seq.indexOfFirst { it.equals(last, ignoreCase = true) }
        if (idx >= 0) {
            val nextRaw = seq[(idx + stepIndex) % seq.size]
            return when {
                last.all { it.isUpperCase() } -> nextRaw.uppercase(Locale.US)
                last.first().isUpperCase() -> nextRaw
                else -> nextRaw.lowercase(Locale.US)
            }
        }
    }

    // 5. Text with trailing number (e.g. "Q1" -> "Q2", "Item 01" -> "Item 02")
    val numTail = TRAILING_NUM_REGEX.matchEntire(last)
    if (numTail != null) {
        val prefix = numTail.groupValues[1]
        val digits = numTail.groupValues[2]
        val startVal = digits.toLongOrNull()
        if (startVal != null) {
            val nextVal = (startVal + stepIndex).coerceAtLeast(0L)
            val formatted = if (digits.length > 1 && digits.startsWith("0")) {
                nextVal.toString().padStart(digits.length, '0')
            } else {
                nextVal.toString()
            }
            return "$prefix$formatted"
        }
    }

    // 6. Default: cycle source strings
    return sources[totalOffset % srcCount]
}

private val SHIFT_REF_REGEX = Regex(
    """"(?:[^"]|"")*"|(\$?)([A-Za-z]{1,3})(\$?)(\d+)(?!\s*\()"""
)

// Shifts unanchored Excel references in a formula by (dRow, dCol), keeping $A / $1 anchors locked
internal fun shiftFormulaReferences(formula: String, dRow: Int, dCol: Int): String {
    if (dRow == 0 && dCol == 0) return formula
    return SHIFT_REF_REGEX.replace(formula) { m ->
        val colAbs = m.groups[1]?.value ?: return@replace m.value
        val colStr = m.groups[2]?.value ?: return@replace m.value
        val rowAbs = m.groups[3]?.value ?: return@replace m.value
        val rowStr = m.groups[4]?.value ?: return@replace m.value

        val origCol = SpreadsheetUtils.parseCellKey("${colStr}1")?.second ?: return@replace m.value
        val origRow = rowStr.toIntOrNull()?.minus(1) ?: return@replace m.value
        val newCol = if (colAbs.isEmpty()) (origCol + dCol).coerceAtLeast(0) else origCol
        val newRow = if (rowAbs.isEmpty()) (origRow + dRow).coerceAtLeast(0) else origRow
        val newKey = SpreadsheetUtils.toCellKey(newRow, newCol)
        val newColLetters = newKey.takeWhile { it.isLetter() }
        val newRowNum = newKey.dropWhile { it.isLetter() }
        "$colAbs$newColLetters$rowAbs$newRowNum"
    }
}
