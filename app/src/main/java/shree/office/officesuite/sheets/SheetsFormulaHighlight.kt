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
    val color: Color,
    val sheetName: String? = null
)

private val FORMULA_REF_REGEX = Regex(
    """"(?:[^"]|"")*"|(?:('(?:[^']|'')+'|[A-Za-z0-9_]+)!)?(\$?[A-Za-z]{1,3}\$?\d+):(?:(?:'(?:[^']|'')+'|[A-Za-z0-9_]+)!)?(\$?[A-Za-z]{1,3}\$?\d+)|(?:('(?:[^']|'')+'|[A-Za-z0-9_]+)!)?(\$?[A-Za-z]{1,3}\$?\d+)(?!\s*\()"""
)

private val SIMPLE_SHEET_NAME_REGEX = Regex("""^[A-Za-z_][A-Za-z0-9_]*$""")
private val CELL_LOOKALIKE_REGEX = Regex("""^[A-Za-z]{1,3}\d+$""")

internal fun formatSheetPrefix(sheetName: String): String {
    val clean = sheetName.trim()
    val looksLikeCell = CELL_LOOKALIKE_REGEX.matches(clean) &&
        SpreadsheetUtils.parseCellKey(clean.uppercase(Locale.US))
            ?.let { (row, col) -> row in 0..1_048_575 && col in 0..16_383 } == true
    val needsQuotes = clean.isEmpty() ||
        !SIMPLE_SHEET_NAME_REGEX.matches(clean) ||
        looksLikeCell
    return if (needsQuotes) "'${clean.replace("'", "''")}'!" else "$clean!"
}

internal fun matchesFormulaRefSheet(
    refSheetName: String?,
    displayedSheetName: String,
    originSheetName: String
): Boolean {
    return if (refSheetName == null) {
        displayedSheetName.equals(originSheetName, ignoreCase = true)
    } else {
        displayedSheetName.equals(refSheetName, ignoreCase = true)
    }
}

private fun cleanSheetRefToken(rawSheet: String?): String? =
    rawSheet?.trim()?.removeSurrounding("'")?.replace("''", "'")

// Parses local & cross-sheet cell and range references inside a live formula (ignoring quoted strings & function names)
internal fun extractFormulaRefHighlights(formulaText: String): List<FormulaRefHighlight> {
    if (!formulaText.trimStart().startsWith("=")) return emptyList()
    val out = mutableListOf<FormulaRefHighlight>()
    var colorIdx = 0
    val refColorMap = mutableMapOf<String, Color>()

    for (m in FORMULA_REF_REGEX.findAll(formulaText)) {
        val gSheetRange = m.groups[1]?.value
        val g1 = m.groups[2]?.value
        val g2 = m.groups[3]?.value
        val gSheetSingle = m.groups[4]?.value
        val g3 = m.groups[5]?.value
        val token = when {
            g1 != null && g2 != null -> {
                val p1 = SpreadsheetUtils.parseCellKey(g1.uppercase(Locale.US).replace("$", ""))
                val p2 = SpreadsheetUtils.parseCellKey(g2.uppercase(Locale.US).replace("$", ""))
                if (p1 != null && p2 != null) {
                    val range = WsCellRange(p1.first, p1.second, p2.first, p2.second).normalized()
                    val sheetName = cleanSheetRefToken(gSheetRange)
                    val key = "${sheetName?.lowercase(Locale.US) ?: ""}:${range.startRow}:${range.startCol}:${range.endRow}:${range.endCol}"
                    val col = refColorMap.getOrPut(key) {
                        FORMULA_REF_PALETTE[colorIdx++ % FORMULA_REF_PALETTE.size]
                    }
                    out.add(FormulaRefHighlight(m.range.first, m.range.last + 1, range, col, sheetName))
                }
                true
            }
            g3 != null -> {
                val p1 = SpreadsheetUtils.parseCellKey(g3.uppercase(Locale.US).replace("$", ""))
                if (p1 != null) {
                    val range = WsCellRange(p1.first, p1.second, p1.first, p1.second)
                    val sheetName = cleanSheetRefToken(gSheetSingle)
                    val key = "${sheetName?.lowercase(Locale.US) ?: ""}:${p1.first}:${p1.second}"
                    val col = refColorMap.getOrPut(key) {
                        FORMULA_REF_PALETTE[colorIdx++ % FORMULA_REF_PALETTE.size]
                    }
                    out.add(FormulaRefHighlight(m.range.first, m.range.last + 1, range, col, sheetName))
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
// Builds rich color-coded AnnotatedString for the formula bar (Google Sheets/Excel style)
// with exact length parity for OffsetMapping.Identity:
// - '=' formula marker in bold accent
// - Built-in function names in bold emerald/teal
// - Cell & range references in distinct formula ref palette colors
// - Quoted string literals in warm amber
// - Numeric constants in cyan
// - Depth-colored matching parentheses
internal fun buildColoredFormulaAnnotatedString(
    formulaText: String,
    highlights: List<FormulaRefHighlight>,
    baseColor: Color
): AnnotatedString {
    if (formulaText.isEmpty()) return AnnotatedString("")
    if (!formulaText.trimStart().startsWith("=")) {
        return AnnotatedString(formulaText)
    }

    return buildAnnotatedString {
        append(formulaText)
        addStyle(SpanStyle(color = baseColor), 0, formulaText.length)

        // 1. Highlight '=' sign
        val eqIdx = formulaText.indexOf('=')
        if (eqIdx >= 0) {
            addStyle(SpanStyle(color = Color(0xFF10B981), fontWeight = FontWeight.Bold), eqIdx, eqIdx + 1)
        }

        // 2. Highlight quoted string literals
        var inQuote = false
        var quoteStart = -1
        for (i in formulaText.indices) {
            if (formulaText[i] == '"') {
                if (!inQuote) {
                    inQuote = true
                    quoteStart = i
                } else {
                    inQuote = false
                    addStyle(SpanStyle(color = Color(0xFFD97706), fontWeight = FontWeight.Medium), quoteStart, i + 1)
                }
            }
        }
        if (inQuote && quoteStart >= 0) {
            addStyle(SpanStyle(color = Color(0xFFD97706), fontWeight = FontWeight.Medium), quoteStart, formulaText.length)
        }

        // 3. Highlight function names before '('
        val fnRegex = Regex("""(?<=[=(,;\s+*\-/&^<>])([A-Za-z_][A-Za-z0-9_.]*)(?=\s*\()""")
        for (m in fnRegex.findAll(formulaText)) {
            val fnStart = m.range.first
            val fnEnd = m.range.last + 1
            addStyle(SpanStyle(color = Color(0xFF059669), fontWeight = FontWeight.Bold), fnStart, fnEnd)
        }

        // 4. Highlight cell and range references (paired with grid cell borders)
        highlights.forEach { hl ->
            val start = hl.textStart.coerceIn(0, formulaText.length)
            val end = hl.textEnd.coerceIn(start, formulaText.length)
            if (end > start) {
                addStyle(
                    SpanStyle(color = hl.color, fontWeight = FontWeight.Bold),
                    start,
                    end
                )
            }
        }

        // 5. Highlight parentheses with rainbow depth colors
        val parenColors = listOf(Color(0xFF2563EB), Color(0xFF7C3AED), Color(0xFFD97706), Color(0xFF059669))
        var depth = 0
        for (i in formulaText.indices) {
            when (formulaText[i]) {
                '(' -> {
                    val c = parenColors[depth % parenColors.size]
                    addStyle(SpanStyle(color = c, fontWeight = FontWeight.Bold), i, i + 1)
                    depth++
                }
                ')' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    val c = parenColors[depth % parenColors.size]
                    addStyle(SpanStyle(color = c, fontWeight = FontWeight.Bold), i, i + 1)
                }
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

// Returns true when tapping another cell should insert/replace a cell reference instead of committing and closing edit mode
internal fun isInFormulaRefMode(
    formulaText: String,
    isActivelyEditing: Boolean,
    cursorPos: Int = formulaText.length
): Boolean {
    if (!isActivelyEditing) return false
    val trimmed = formulaText.trimStart()
    if (!trimmed.startsWith("=")) return false
    val safeCursor = cursorPos.coerceIn(0, formulaText.length)
    val before = formulaText.substring(0, safeCursor)
    // Do not hijack taps when cursor is inside a quoted string literal
    if (before.count { it == '"' } % 2 != 0) return false
    val tail = before.trimEnd()
    if (tail.isEmpty()) return false
    val last = tail.last()
    return last in charArrayOf('=', '(', ',', ';', ':', '+', '-', '*', '/', '^', '&', '<', '>') ||
        // Also allow replacing a just-inserted reference token immediately before the cursor
        TRAILING_CELL_REF_REGEX.containsMatchIn(tail)
}

private val TRAILING_CELL_REF_REGEX = Regex(
    """((?:(?:'(?:[^']|'')+'|[A-Za-z0-9_]+)!)?\$?[A-Za-z]{1,3}\$?\d+(?::(?:(?:'(?:[^']|'')+'|[A-Za-z0-9_]+)!)?\$?[A-Za-z]{1,3}\$?\d+)?)$"""
)

internal data class FormulaRefInsertResult(
    val text: String,
    val cursorPos: Int,
    val insertedSpan: IntRange
)

// Inserts or replaces a cell/range reference (preserving cross-sheet prefix casing) at cursorPos inside a formula
internal fun insertOrReplaceFormulaRef(
    formulaText: String,
    cursorPos: Int,
    ref: String,
    lastInsertedSpan: IntRange? = null
): FormulaRefInsertResult {
    val safeCursor = cursorPos.coerceIn(0, formulaText.length)
    val rawTrimmed = ref.trim()
    val bangIdx = rawTrimmed.lastIndexOf('!')
    val formattedRef = if (bangIdx >= 0) {
        rawTrimmed.substring(0, bangIdx + 1) + rawTrimmed.substring(bangIdx + 1).uppercase(Locale.US)
    } else {
        rawTrimmed.uppercase(Locale.US)
    }
    val before = formulaText.substring(0, safeCursor)
    val cleanRef = if (before.endsWith(":") && bangIdx >= 0) {
        formattedRef.substring(bangIdx + 1)
    } else {
        formattedRef
    }
    val replaceSpan: IntRange = when {
        lastInsertedSpan != null &&
            lastInsertedSpan.first >= 0 &&
            lastInsertedSpan.last < formulaText.length &&
            safeCursor in lastInsertedSpan.first..(lastInsertedSpan.last + 1) -> lastInsertedSpan
        else -> {
            // If cursor is immediately right after a cell ref preceded by a range operator ':' keep ':' and append/replace right side
            if (before.endsWith(":")) {
                safeCursor until safeCursor
            } else {
                val match = TRAILING_CELL_REF_REGEX.find(before)
                if (match != null && match.range.last == safeCursor - 1) {
                    val startCharBefore = if (match.range.first > 0) before[match.range.first - 1] else ' '
                    if (startCharBefore in charArrayOf('=', '(', ',', ';', ':', '+', '-', '*', '/', '^', '&', '<', '>', ' ')) {
                        match.range
                    } else {
                        safeCursor until safeCursor
                    }
                } else {
                    safeCursor until safeCursor
                }
            }
        }
    }

    val startIdx = replaceSpan.first.coerceIn(0, formulaText.length)
    val endIdx = if (replaceSpan.isEmpty()) startIdx else (replaceSpan.last + 1).coerceIn(startIdx, formulaText.length)
    val nextText = formulaText.substring(0, startIdx) + cleanRef + formulaText.substring(endIdx)
    val newCursor = startIdx + cleanRef.length
    val span = startIdx until newCursor
    return FormulaRefInsertResult(text = nextText, cursorPos = newCursor, insertedSpan = span)
}

// Formats a function syntax string with the currently active argument highlighted in bold accent color (Google Sheets style)
internal fun buildFormulaSyntaxAnnotatedString(
    call: shree.office.engine.FormulaCatalog.ActiveFunctionCall,
    baseColor: Color,
    activeColor: Color,
    activeBgColor: Color
): AnnotatedString {
    val fnName = call.info.name
    val args = call.argLabels
    if (args.isEmpty()) {
        return buildAnnotatedString {
            append(call.info.syntax)
            addStyle(SpanStyle(color = activeColor, fontWeight = FontWeight.Bold), 0, fnName.length.coerceAtMost(call.info.syntax.length))
        }
    }
    val highlightIdx = call.activeArgIndex.coerceIn(0, args.lastIndex)
    return buildAnnotatedString {
        pushStyle(SpanStyle(color = activeColor, fontWeight = FontWeight.Bold))
        append(fnName)
        pop()
        pushStyle(SpanStyle(color = baseColor, fontWeight = FontWeight.SemiBold))
        append("(")
        pop()
        args.forEachIndexed { idx, label ->
            if (idx > 0) {
                pushStyle(SpanStyle(color = baseColor))
                append(", ")
                pop()
            }
            if (idx == highlightIdx) {
                pushStyle(SpanStyle(color = activeColor, fontWeight = FontWeight.ExtraBold, background = activeBgColor))
                append(label)
                pop()
            } else {
                pushStyle(SpanStyle(color = baseColor))
                append(label)
                pop()
            }
        }
        pushStyle(SpanStyle(color = baseColor, fontWeight = FontWeight.SemiBold))
        append(")")
        pop()
    }
}

internal data class SmartAutofillSuggestion(
    val sourceRow: Int,
    val targetCol: Int,
    val targetEndRow: Int,
    val formula: String
) {
    val rowCount: Int get() = (targetEndRow - sourceRow).coerceAtLeast(0)
    val startKey: String get() = SpreadsheetUtils.toCellKey(sourceRow + 1, targetCol)
    val endKey: String get() = SpreadsheetUtils.toCellKey(targetEndRow, targetCol)
}

// Detects Google Sheets-style one-tap Autofill down when a formula is entered beside contiguous populated rows
internal fun computeSmartFormulaAutofillSuggestion(
    cells: Map<String, String>,
    editedRow: Int,
    editedCol: Int,
    maxRows: Int = 500
): SmartAutofillSuggestion? {
    val formula = cells[SpreadsheetUtils.toCellKey(editedRow, editedCol)]?.trim().orEmpty()
    if (!formula.startsWith("=") || editedRow >= maxRows - 1) return null

    // Skip if the cell directly below already contains data/formula
    if (!cells[SpreadsheetUtils.toCellKey(editedRow + 1, editedCol)].isNullOrBlank()) return null

    // Prefer left adjacent column first, then right adjacent column
    val candidateAdjCols = listOfNotNull(
        (editedCol - 1).takeIf { it >= 0 },
        editedCol + 1
    )
    var bestEndRow = editedRow
    for (adjCol in candidateAdjCols) {
        if (cells[SpreadsheetUtils.toCellKey(editedRow, adjCol)].isNullOrBlank()) continue
        var r = editedRow + 1
        while (r < maxRows) {
            val adjVal = cells[SpreadsheetUtils.toCellKey(r, adjCol)]
            val targetVal = cells[SpreadsheetUtils.toCellKey(r, editedCol)]
            if (adjVal.isNullOrBlank() || !targetVal.isNullOrBlank()) break
            r++
        }
        val endRow = r - 1
        if (endRow > bestEndRow) bestEndRow = endRow
    }

    if (bestEndRow <= editedRow) return null
    return SmartAutofillSuggestion(
        sourceRow = editedRow,
        targetCol = editedCol,
        targetEndRow = bestEndRow,
        formula = formula
    )
}

// Generates shifted formulas for all target rows in a smart autofill suggestion (ready for single batched sheet mutation)
internal fun buildSmartFormulaAutofillUpdates(suggestion: SmartAutofillSuggestion): Map<String, String> {
    if (suggestion.targetEndRow <= suggestion.sourceRow) return emptyMap()
    val out = LinkedHashMap<String, String>(suggestion.rowCount)
    for (r in (suggestion.sourceRow + 1)..suggestion.targetEndRow) {
        val dRow = r - suggestion.sourceRow
        val key = SpreadsheetUtils.toCellKey(r, suggestion.targetCol)
        out[key] = shiftFormulaReferences(suggestion.formula, dRow = dRow, dCol = 0)
    }
    return out
}
