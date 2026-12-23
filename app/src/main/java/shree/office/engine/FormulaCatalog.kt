package shree.office.engine

import shree.office.model.CellStyle
import shree.office.model.NumberFormatType
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val US_DECIMAL_SYMBOLS: DecimalFormatSymbols by lazy { DecimalFormatSymbols(Locale.US) }

// Describes an Excel function entry shown in the interactive `fx` Function Picker dialog
data class FormulaFunctionInfo(
    val name: String,
    val category: String,
    val syntax: String,
    val description: String
)

// Represents the typed runtime result produced by evaluating a spreadsheet cell or expression.
// EvalValue.Matrix holds genuine 2D MS Excel Dynamic Array outputs that spill into adjacent cells.
sealed class EvalValue {
    data class Num(val value: Double) : EvalValue()
    data class Str(val value: String) : EvalValue()
    data class Bool(val value: Boolean) : EvalValue()
    data object Empty : EvalValue()
    data class Err(val code: String) : EvalValue()
    data class Matrix(val rows: List<List<EvalValue>>) : EvalValue() {
        val rowCount: Int get() = rows.size
        val colCount: Int get() = rows.firstOrNull()?.size ?: 0
        fun topLeft(): EvalValue = rows.firstOrNull()?.firstOrNull() ?: Empty
        fun flatten(): List<EvalValue> = rows.flatten()
    }

    // Unwraps top-left scalar if this is a Matrix (implicit intersection, exact MS Excel semantics)
    fun toScalar(): EvalValue = if (this is Matrix) topLeft().toScalar() else this

    // Converts any evaluated value into a numeric Double when possible
    fun toDoubleOrNull(): Double? = when (val s = toScalar()) {
        is Num -> s.value
        is Bool -> if (s.value) 1.0 else 0.0
        is Str -> s.value.trim().toDoubleOrNull()
        Empty -> 0.0
        is Err -> null
        is Matrix -> s.topLeft().toDoubleOrNull()
    }

    // Converts any evaluated value into a Boolean following Excel truthiness rules
    fun toBooleanOrNull(): Boolean? = when (val s = toScalar()) {
        is Bool -> s.value
        is Num -> s.value != 0.0
        is Str -> when (s.value.trim().uppercase(Locale.US)) {
            "TRUE" -> true
            "FALSE" -> false
            else -> null
        }
        Empty -> false
        is Err -> null
        is Matrix -> s.topLeft().toBooleanOrNull()
    }

    // Converts any evaluated value into an unformatted display string
    fun asPlainString(): String = when (val s = toScalar()) {
        is Num -> {
            if (s.value.isNaN() || s.value.isInfinite()) "#NUM!"
            else if (s.value == s.value.toLong().toDouble() && abs(s.value) < 1e12) s.value.toLong().toString()
            else DecimalFormat("0.######", US_DECIMAL_SYMBOLS).format(s.value)
        }
        is Str -> s.value
        is Bool -> if (s.value) "TRUE" else "FALSE"
        Empty -> ""
        is Err -> s.code
        is Matrix -> s.topLeft().asPlainString()
    }
}

// Bounding rectangle of a live dynamic array spill anchored at (startRow, startCol)
data class SpillRect(
    val anchorKey: String,
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int
) {
    fun contains(r: Int, c: Int): Boolean = r in startRow..endRow && c in startCol..endCol
}

// Complete evaluated worksheet snapshot including spilled cell values & dynamic array spill ownership
data class WorksheetEvalResult(
    val values: Map<String, EvalValue> = emptyMap(),
    val spillOwners: Map<String, String> = emptyMap(), // childCellKey -> anchorCellKey
    val spillRects: Map<String, SpillRect> = emptyMap() // anchorCellKey -> SpillRect
)

// Column/Row coordinate helpers & MS Excel cell formatting utilities
object SpreadsheetUtils {

    // Converts 0-based column index (0 -> "A", 25 -> "Z", 26 -> "AA") to Excel column letters
    fun colIndexToName(col: Int): String {
        var n = col + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    // Converts Excel column letters ("A" -> 0, "AA" -> 26) back into 0-based column index
    fun colNameToIndex(name: String): Int {
        var result = 0
        for (ch in name.uppercase(Locale.US)) {
            if (ch !in 'A'..'Z') return -1
            result = result * 26 + (ch - 'A' + 1)
        }
        return result - 1
    }

    // Formats 0-based (row, col) coordinates into an Excel A1 reference string
    fun toCellKey(row: Int, col: Int): String = "${colIndexToName(col)}${row + 1}"

    // Parses an A1 reference (supporting optional $ anchors like "$B$4") into (row, col)
    fun parseCellKey(ref: String): Pair<Int, Int>? {
        val cleaned = ref.trim().replace("$", "")
        var splitIdx = 0
        while (splitIdx < cleaned.length && cleaned[splitIdx].isLetter()) splitIdx++
        if (splitIdx == 0 || splitIdx == cleaned.length) return null
        val col = colNameToIndex(cleaned.substring(0, splitIdx))
        val row = cleaned.substring(splitIdx).toIntOrNull()?.minus(1) ?: return null
        if (col < 0 || row < 0) return null
        return row to col
    }

    // Formats an evaluated EvalValue according to custom Excel formatCode or NumberFormatType
    fun formatValue(value: EvalValue, style: CellStyle): String {
        val scalar = value.toScalar()
        if (scalar is EvalValue.Err) return scalar.code
        if (scalar is EvalValue.Empty) return ""
        if (scalar !is EvalValue.Num) return scalar.asPlainString()

        val num = scalar.value
        if (num.isNaN() || num.isInfinite()) return "#NUM!"

        val rawCode = style.customFormatCode.trim()
        if (rawCode.isNotEmpty() && !rawCode.equals("General", ignoreCase = true) && rawCode != "@") {
            formatWithExcelCode(num, rawCode)?.let { return it }
        }

        val dec = style.decimals.coerceIn(0, 6)
        val decPattern = if (dec > 0) "." + "0".repeat(dec) else ""

        return when (style.numberFormat) {
            NumberFormatType.GENERAL -> scalar.asPlainString()
            NumberFormatType.NUMBER -> DecimalFormat("#,##0$decPattern", US_DECIMAL_SYMBOLS).format(num)
            NumberFormatType.CURRENCY_INR -> "₹" + DecimalFormat("#,##0$decPattern", US_DECIMAL_SYMBOLS).format(num)
            NumberFormatType.CURRENCY_USD -> "$" + DecimalFormat("#,##0$decPattern", US_DECIMAL_SYMBOLS).format(num)
            NumberFormatType.PERCENT -> DecimalFormat("0$decPattern", US_DECIMAL_SYMBOLS).format(num * 100.0) + "%"
            NumberFormatType.SCIENTIFIC -> DecimalFormat("0.${"0".repeat(dec.coerceAtLeast(1))}E0", US_DECIMAL_SYMBOLS).format(num)
            NumberFormatType.DATE -> formatExcelSerialDate(num, "dd-MMM-yyyy")
        }
    }

    private fun formatExcelSerialDate(serial: Double, pattern: String): String {
        // Excel serial date epoch offset (days since 1899-12-30)
        val millis = ((serial - 25569.0) * 86400000.0).toLong()
        return SimpleDateFormat(pattern, Locale.US).format(Date(millis))
    }

    private fun formatWithExcelCode(num: Double, fullCode: String): String? {
        val sections = fullCode.split(";")
        val sect = when {
            num < 0 && sections.size >= 2 -> sections[1]
            num == 0.0 && sections.size >= 3 -> sections[2]
            else -> sections.first()
        }
        val clean = sect
            .replace(Regex("""\[[^\]]*\]"""), "")
            .replace(Regex("""\\."""), "")
            .replace(Regex("""_.|\*."""), "")
            .trim()
        if (clean.isEmpty() || clean.equals("General", true)) return null

        val absVal = if (num < 0 && sections.size >= 2) -num else num

        // 1) Date / Time detection (outside quoted literals)
        val unquoted = clean.replace(Regex("\"[^\"]*\""), "")
        val hasDateTokens = unquoted.contains(Regex("""[ymdhs]{1,4}""", RegexOption.IGNORE_CASE)) &&
            !unquoted.contains("0") && !unquoted.contains("#") && !unquoted.contains("E+", ignoreCase = true)
        if (hasDateTokens && absVal >= 0.0 && absVal < 2958466.0) {
            var pat = unquoted
                .replace("mmmm", "MMMM").replace("mmm", "MMM").replace("mm", "MM")
                .replace("dddd", "EEEE").replace("ddd", "EEE").replace("dd", "dd")
                .replace("yyyy", "yyyy").replace("yy", "yy")
                .replace("hh", "HH").replace("ss", "ss")
            if (pat.contains("AM/PM", ignoreCase = true)) {
                pat = pat.replace(Regex("""AM/PM""", RegexOption.IGNORE_CASE), "a").replace("HH", "hh")
            }
            if (pat.contains("M") || pat.contains("d") || pat.contains("y") || pat.contains("H") || pat.contains("h")) {
                return runCatching { formatExcelSerialDate(absVal, pat.trim()) }.getOrNull()
            }
        }

        // 2) Scientific
        if (unquoted.contains("E+", ignoreCase = true) || unquoted.contains("E-", ignoreCase = true)) {
            val decCount = unquoted.substringAfter('.', "").takeWhile { it == '0' || it == '#' }.length.coerceIn(1, 6)
            return DecimalFormat("0.${"0".repeat(decCount)}E0", US_DECIMAL_SYMBOLS).format(num)
        }

        // 3) Percentage
        if ('%' in unquoted) {
            val decCount = unquoted.substringAfter('.', "").takeWhile { it == '0' || it == '#' }.length.coerceIn(0, 6)
            val dp = if (decCount > 0) "." + "0".repeat(decCount) else ""
            return DecimalFormat("#,##0$dp", US_DECIMAL_SYMBOLS).format(num * 100.0) + "%"
        }

        // 4) Zero-padded fixed integers (e.g. 0000)
        if (unquoted.all { it == '0' } && unquoted.length >= 2) {
            return String.format(Locale.US, "%0${unquoted.length}d", num.toLong())
        }

        // 5) Numeric with comma grouping, Indian grouping, & currency symbol extraction
        val prefix = buildString {
            for (sym in listOf("₹", "$", "€", "£", "¥")) {
                if (sym in clean) { append(sym); break }
            }
            val quoteMatch = Regex("\"([^\"]+)\"").find(clean)
            if (isEmpty() && quoteMatch != null && clean.indexOf('"') < clean.indexOfAny(charArrayOf('0', '#'))) {
                append(quoteMatch.groupValues[1])
            }
        }
        val useGrouping = ',' in unquoted
        val isIndianGrouping = "##,##0" in unquoted
        val fracPart = unquoted.substringAfter('.', "")
        val decCount = fracPart.takeWhile { it == '0' || it == '#' }.length.coerceIn(0, 6)
        val dp = if (decCount > 0) "." + "0".repeat(decCount) else ""

        val formattedNum = if (isIndianGrouping) {
            formatIndianNumber(absVal, decCount)
        } else {
            val pat = if (useGrouping) "#,##0$dp" else "0$dp"
            DecimalFormat(pat, US_DECIMAL_SYMBOLS).format(absVal)
        }
        return if (num < 0 && sections.size < 2 && !formattedNum.startsWith("-")) "-$prefix$formattedNum"
        else "$prefix$formattedNum"
    }

    private fun formatIndianNumber(value: Double, decimals: Int): String {
        val raw = String.format(Locale.US, "%.${decimals}f", value)
        val parts = raw.split('.')
        val intPart = parts[0].removePrefix("-")
        val sign = if (raw.startsWith("-")) "-" else ""
        val grouped = if (intPart.length <= 3) intPart else {
            val last3 = intPart.takeLast(3)
            val rest = intPart.dropLast(3)
            rest.reversed().chunked(2).joinToString(",").reversed() + "," + last3
        }
        return if (parts.size > 1 && decimals > 0) "$sign$grouped.${parts[1]}" else "$sign$grouped"
    }

    // Shifts relative cell references inside an Excel formula by (rowDelta, colDelta) during Fill Handle drag or Copy/Paste,
    // while strictly preserving absolute `$` anchors (`$A$1`, `$A1`, `A$1`) and ignoring double-quoted string literals.
    fun shiftFormulaReferences(formula: String, rowDelta: Int, colDelta: Int): String {
        if (!formula.trimStart().startsWith("=") || (rowDelta == 0 && colDelta == 0)) return formula
        val sb = StringBuilder()
        var i = 0
        val n = formula.length
        var inDoubleQuote = false
        var inSingleQuote = false

        val cellRefRegex = Regex("""^(\$?)([A-Za-z]{1,2})(\$?)([0-9]{1,4})(?![A-Za-z0-9_(])""")

        while (i < n) {
            val ch = formula[i]
            if (ch == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote
                sb.append(ch); i++; continue
            }
            if (ch == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote
                sb.append(ch); i++; continue
            }
            if (inDoubleQuote || inSingleQuote) {
                sb.append(ch); i++; continue
            }

            // Only attempt cell reference match at valid token boundary
            val prevOk = i == 0 || formula[i - 1] !in 'A'..'Z' && formula[i - 1] !in 'a'..'z' && formula[i - 1] !in '0'..'9' && formula[i - 1] != '_'
            if (prevOk && (ch == '$' || ch.isLetter())) {
                val match = cellRefRegex.find(formula.substring(i))
                if (match != null) {
                    val colAnchor = match.groupValues[1]
                    val colLetters = match.groupValues[2].uppercase(Locale.US)
                    val rowAnchor = match.groupValues[3]
                    val rowDigits = match.groupValues[4].toIntOrNull()
                    val baseCol = colNameToIndex(colLetters)
                    if (rowDigits != null && rowDigits >= 1 && baseCol >= 0) {
                        val newCol = if (colAnchor == "$") baseCol else (baseCol + colDelta).coerceAtLeast(0)
                        val newRow = if (rowAnchor == "$") rowDigits else (rowDigits + rowDelta).coerceAtLeast(1)
                        sb.append(colAnchor).append(colIndexToName(newCol)).append(rowAnchor).append(newRow)
                        i += match.value.length
                        continue
                    }
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }
}

// Complete categorized catalog of 75+ built-in Excel functions for the fx Function Picker UI
object FormulaCatalog {
    val CATEGORIES = listOf("All", "Math", "Logical", "Lookup", "Stats", "Text", "Date", "Financial")

    val FUNCTIONS = listOf(
        // Math & Trig
        FormulaFunctionInfo("SUM", "Math", "SUM(A1:A10)", "Adds all numbers in a range"),
        FormulaFunctionInfo("SUMIF", "Math", "SUMIF(A1:A10,\">50\",B1:B10)", "Sums cells that meet a condition"),
        FormulaFunctionInfo("SUMIFS", "Math", "SUMIFS(C1:C10,A1:A10,\"East\",B1:B10,\">10\")", "Sums cells meeting multiple criteria"),
        FormulaFunctionInfo("SUMPRODUCT", "Math", "SUMPRODUCT(A1:A5,B1:B5)", "Sums products of corresponding ranges"),
        FormulaFunctionInfo("PRODUCT", "Math", "PRODUCT(A1:A5)", "Multiplies all numeric arguments"),
        FormulaFunctionInfo("ABS", "Math", "ABS(-42)", "Returns the absolute value of a number"),
        FormulaFunctionInfo("ROUND", "Math", "ROUND(3.14159,2)", "Rounds a number to specified digits"),
        FormulaFunctionInfo("ROUNDUP", "Math", "ROUNDUP(3.12,1)", "Rounds a number up, away from zero"),
        FormulaFunctionInfo("ROUNDDOWN", "Math", "ROUNDDOWN(3.98,1)", "Rounds a number down, toward zero"),
        FormulaFunctionInfo("INT", "Math", "INT(7.8)", "Rounds a number down to nearest integer"),
        FormulaFunctionInfo("TRUNC", "Math", "TRUNC(7.89,1)", "Truncates a number to specified decimals"),
        FormulaFunctionInfo("MOD", "Math", "MOD(10,3)", "Returns the remainder after division"),
        FormulaFunctionInfo("POWER", "Math", "POWER(2,8)", "Raises a number to a power"),
        FormulaFunctionInfo("SQRT", "Math", "SQRT(144)", "Returns the square root"),
        FormulaFunctionInfo("CEILING", "Math", "CEILING(4.3,1)", "Rounds up to the nearest multiple"),
        FormulaFunctionInfo("FLOOR", "Math", "FLOOR(4.7,1)", "Rounds down to the nearest multiple"),
        FormulaFunctionInfo("SIGN", "Math", "SIGN(-5)", "Returns sign (-1, 0, or 1)"),
        FormulaFunctionInfo("PI", "Math", "PI()", "Returns mathematical constant Pi"),
        FormulaFunctionInfo("EXP", "Math", "EXP(1)", "Returns e raised to a power"),
        FormulaFunctionInfo("LN", "Math", "LN(10)", "Returns natural logarithm"),
        FormulaFunctionInfo("LOG", "Math", "LOG(100,10)", "Returns logarithm to specified base"),
        FormulaFunctionInfo("LOG10", "Math", "LOG10(1000)", "Returns base-10 logarithm"),
        FormulaFunctionInfo("SIN", "Math", "SIN(0.5)", "Returns sine of radians"),
        FormulaFunctionInfo("COS", "Math", "COS(0.5)", "Returns cosine of radians"),
        FormulaFunctionInfo("TAN", "Math", "TAN(0.5)", "Returns tangent of radians"),
        FormulaFunctionInfo("RAND", "Math", "RAND()", "Returns random number between 0 and 1"),
        FormulaFunctionInfo("RANDBETWEEN", "Math", "RANDBETWEEN(1,100)", "Returns random integer in range"),

        // Statistical & Counting
        FormulaFunctionInfo("AVERAGE", "Stats", "AVERAGE(A1:A10)", "Returns arithmetic mean of numbers"),
        FormulaFunctionInfo("AVERAGEIF", "Stats", "AVERAGEIF(A1:A10,\">0\")", "Averages cells matching a criterion"),
        FormulaFunctionInfo("MEDIAN", "Stats", "MEDIAN(A1:A10)", "Returns median value of numbers"),
        FormulaFunctionInfo("MODE", "Stats", "MODE(A1:A10)", "Returns most frequent number"),
        FormulaFunctionInfo("MIN", "Stats", "MIN(A1:A10)", "Returns smallest value in range"),
        FormulaFunctionInfo("MAX", "Stats", "MAX(A1:A10)", "Returns largest value in range"),
        FormulaFunctionInfo("COUNT", "Stats", "COUNT(A1:A10)", "Counts cells containing numbers"),
        FormulaFunctionInfo("COUNTA", "Stats", "COUNTA(A1:A10)", "Counts non-empty cells"),
        FormulaFunctionInfo("COUNTBLANK", "Stats", "COUNTBLANK(A1:A10)", "Counts empty cells in range"),
        FormulaFunctionInfo("COUNTIF", "Stats", "COUNTIF(A1:A10,\"Over\")", "Counts cells matching a condition"),
        FormulaFunctionInfo("COUNTIFS", "Stats", "COUNTIFS(A1:A10,\"East\",B1:B10,\">100\")", "Counts cells meeting multiple criteria"),
        FormulaFunctionInfo("STDEV", "Stats", "STDEV(A1:A10)", "Sample standard deviation"),
        FormulaFunctionInfo("VAR", "Stats", "VAR(A1:A10)", "Sample variance"),
        FormulaFunctionInfo("LARGE", "Stats", "LARGE(A1:A10,2)", "Returns k-th largest value"),
        FormulaFunctionInfo("SMALL", "Stats", "SMALL(A1:A10,2)", "Returns k-th smallest value"),
        FormulaFunctionInfo("RANK", "Stats", "RANK(B2,B2:B10)", "Returns rank of a number in a list"),

        // Logical
        FormulaFunctionInfo("IF", "Logical", "IF(A1>100,\"High\",\"Low\")", "Checks condition and returns true/false value"),
        FormulaFunctionInfo("IFS", "Logical", "IFS(A1>90,\"A\",A1>80,\"B\",TRUE,\"C\")", "Checks multiple conditions in order"),
        FormulaFunctionInfo("IFERROR", "Logical", "IFERROR(A1/B1,0)", "Returns fallback if formula evaluates to error"),
        FormulaFunctionInfo("IFNA", "Logical", "IFNA(VLOOKUP(...),\"Not Found\")", "Returns fallback on #N/A error"),
        FormulaFunctionInfo("AND", "Logical", "AND(A1>0,B1>0)", "TRUE if all arguments are TRUE"),
        FormulaFunctionInfo("OR", "Logical", "OR(A1>10,B1>10)", "TRUE if any argument is TRUE"),
        FormulaFunctionInfo("NOT", "Logical", "NOT(A1=0)", "Reverses logical value"),
        FormulaFunctionInfo("XOR", "Logical", "XOR(A1>0,B1>0)", "Exclusive OR of logical arguments"),
        FormulaFunctionInfo("SWITCH", "Logical", "SWITCH(A1,1,\"One\",2,\"Two\",\"Other\")", "Matches expression against value list"),
        FormulaFunctionInfo("ISBLANK", "Logical", "ISBLANK(A1)", "TRUE if referenced cell is empty"),
        FormulaFunctionInfo("ISNUMBER", "Logical", "ISNUMBER(A1)", "TRUE if value is numeric"),
        FormulaFunctionInfo("ISTEXT", "Logical", "ISTEXT(A1)", "TRUE if value is text"),
        FormulaFunctionInfo("ISERROR", "Logical", "ISERROR(A1)", "TRUE if value is any error"),

        // Lookup & Reference
        FormulaFunctionInfo("VLOOKUP", "Lookup", "VLOOKUP(\"West\",A2:D10,4,FALSE)", "Vertical lookup in leftmost column"),
        FormulaFunctionInfo("HLOOKUP", "Lookup", "HLOOKUP(\"Q1\",A1:E5,3,FALSE)", "Horizontal lookup in top row"),
        FormulaFunctionInfo("XLOOKUP", "Lookup", "XLOOKUP(\"West\",A2:A10,D2:D10,\"N/A\")", "Modern flexible lookup with default fallback"),
        FormulaFunctionInfo("INDEX", "Lookup", "INDEX(A1:D10,2,3)", "Returns value at row & column in range"),
        FormulaFunctionInfo("MATCH", "Lookup", "MATCH(\"West\",A1:A10,0)", "Returns relative position of value in range"),
        FormulaFunctionInfo("CHOOSE", "Lookup", "CHOOSE(2,\"Red\",\"Green\",\"Blue\")", "Picks value from list by 1-based index"),
        FormulaFunctionInfo("ROWS", "Lookup", "ROWS(A1:C10)", "Returns number of rows in range"),
        FormulaFunctionInfo("COLUMNS", "Lookup", "COLUMNS(A1:C10)", "Returns number of columns in range"),

        // Text
        FormulaFunctionInfo("CONCAT", "Text", "CONCAT(A1,\" \",B1)", "Joins multiple text items"),
        FormulaFunctionInfo("TEXTJOIN", "Text", "TEXTJOIN(\", \",TRUE,A1:A5)", "Joins text with delimiter"),
        FormulaFunctionInfo("LEFT", "Text", "LEFT(A1,4)", "Returns leftmost characters"),
        FormulaFunctionInfo("RIGHT", "Text", "RIGHT(A1,4)", "Returns rightmost characters"),
        FormulaFunctionInfo("MID", "Text", "MID(A1,2,5)", "Extracts substring from middle"),
        FormulaFunctionInfo("LEN", "Text", "LEN(A1)", "Returns character length of text"),
        FormulaFunctionInfo("UPPER", "Text", "UPPER(A1)", "Converts text to UPPERCASE"),
        FormulaFunctionInfo("LOWER", "Text", "LOWER(A1)", "Converts text to lowercase"),
        FormulaFunctionInfo("PROPER", "Text", "PROPER(A1)", "Capitalizes Each Word"),
        FormulaFunctionInfo("TRIM", "Text", "TRIM(A1)", "Removes extra leading/trailing/inner spaces"),
        FormulaFunctionInfo("SUBSTITUTE", "Text", "SUBSTITUTE(A1,\"old\",\"new\")", "Replaces occurrences of text"),
        FormulaFunctionInfo("FIND", "Text", "FIND(\"a\",A1)", "Case-sensitive substring position (1-based)"),
        FormulaFunctionInfo("SEARCH", "Text", "SEARCH(\"a\",A1)", "Case-insensitive substring position (1-based)"),
        FormulaFunctionInfo("REPT", "Text", "REPT(\"★\",5)", "Repeats text N times"),
        FormulaFunctionInfo("EXACT", "Text", "EXACT(A1,B1)", "TRUE if two strings match exactly"),
        FormulaFunctionInfo("VALUE", "Text", "VALUE(\"123.45\")", "Parses numeric string into number"),

        // Date & Time
        FormulaFunctionInfo("TODAY", "Date", "TODAY()", "Returns today's date serial number"),
        FormulaFunctionInfo("NOW", "Date", "NOW()", "Returns current date & time serial"),
        FormulaFunctionInfo("DATE", "Date", "DATE(2026,12,18)", "Constructs date serial number"),
        FormulaFunctionInfo("YEAR", "Date", "YEAR(TODAY())", "Extracts 4-digit year from date"),
        FormulaFunctionInfo("MONTH", "Date", "MONTH(TODAY())", "Extracts month (1-12) from date"),
        FormulaFunctionInfo("DAY", "Date", "DAY(TODAY())", "Extracts day of month (1-31)"),
        FormulaFunctionInfo("WEEKDAY", "Date", "WEEKDAY(TODAY())", "Returns day of week (1=Sun..7=Sat)"),

        // Financial
        FormulaFunctionInfo("PMT", "Financial", "PMT(0.08/12,60,100000)", "Calculates loan periodic payment (EMI)"),
        FormulaFunctionInfo("FV", "Financial", "FV(0.08/12,60,-5000)", "Calculates future value of investment"),
        FormulaFunctionInfo("PV", "Financial", "PV(0.08/12,60,-2000)", "Calculates present value of annuity"),
        FormulaFunctionInfo("NPV", "Financial", "NPV(0.1,B2:B6)", "Calculates net present value of cash flows"),
        FormulaFunctionInfo("IRR", "Financial", "IRR(B2:B6)", "Internal rate of return for cash flows"),
        FormulaFunctionInfo("NPER", "Financial", "NPER(0.08/12,-2500,100000)", "Number of payment periods for a loan"),
        FormulaFunctionInfo("SLN", "Financial", "SLN(100000,10000,5)", "Straight-line depreciation per period"),

        // Extended Desktop Math, Stats, Date & Text (100+ Catalog)
        FormulaFunctionInfo("DEGREES", "Math", "DEGREES(PI())", "Converts radians to degrees"),
        FormulaFunctionInfo("RADIANS", "Math", "RADIANS(180)", "Converts degrees to radians"),
        FormulaFunctionInfo("FACT", "Math", "FACT(5)", "Returns factorial of a number"),
        FormulaFunctionInfo("COMBIN", "Math", "COMBIN(10,3)", "Number of combinations for k items from n"),
        FormulaFunctionInfo("GCD", "Math", "GCD(24,36)", "Greatest common divisor"),
        FormulaFunctionInfo("LCM", "Math", "LCM(12,18)", "Least common multiple"),
        FormulaFunctionInfo("MROUND", "Math", "MROUND(13,5)", "Rounds to nearest specified multiple"),
        FormulaFunctionInfo("EVEN", "Math", "EVEN(3.2)", "Rounds up to nearest even integer"),
        FormulaFunctionInfo("ODD", "Math", "ODD(2.4)", "Rounds up to nearest odd integer"),
        FormulaFunctionInfo("SUMSQ", "Math", "SUMSQ(3,4)", "Returns sum of squares of arguments"),
        FormulaFunctionInfo("ROMAN", "Math", "ROMAN(2026)", "Converts Arabic numeral to Roman"),
        FormulaFunctionInfo("DEC2BIN", "Math", "DEC2BIN(42)", "Converts decimal number to binary"),
        FormulaFunctionInfo("BIN2DEC", "Math", "BIN2DEC(\"101010\")", "Converts binary string to decimal"),
        FormulaFunctionInfo("PERCENTILE", "Stats", "PERCENTILE(A1:A10,0.9)", "Returns k-th percentile of values"),
        FormulaFunctionInfo("CORREL", "Stats", "CORREL(A1:A10,B1:B10)", "Pearson correlation coefficient"),
        FormulaFunctionInfo("DAYS", "Date", "DAYS(B2,A2)", "Number of days between two dates"),
        FormulaFunctionInfo("EDATE", "Date", "EDATE(TODAY(),3)", "Date N months before or after start date"),
        FormulaFunctionInfo("EOMONTH", "Date", "EOMONTH(TODAY(),1)", "Last day of the month N months away"),
        FormulaFunctionInfo("NETWORKDAYS", "Date", "NETWORKDAYS(A2,B2)", "Working weekdays between two dates"),
        FormulaFunctionInfo("REPLACE", "Text", "REPLACE(A1,1,3,\"NEW\")", "Replaces part of text by position"),
        FormulaFunctionInfo("CHAR", "Text", "CHAR(65)", "Returns character from ASCII code"),
        FormulaFunctionInfo("CODE", "Text", "CODE(\"A\")", "Returns numeric code for first character"),
        FormulaFunctionInfo("FIXED", "Text", "FIXED(1234.567,2)", "Formats number as text with fixed decimals"),
        FormulaFunctionInfo("UNIQUE", "Lookup", "UNIQUE(A1:A10)", "Returns distinct unique values from a range"),
        FormulaFunctionInfo("COUNTUNIQUE", "Stats", "COUNTUNIQUE(A1:A10)", "Counts distinct unique values in a range"),
        FormulaFunctionInfo("UNICHAR", "Text", "UNICHAR(9733)", "Returns Unicode character for a code point"),
        FormulaFunctionInfo("UNICODE", "Text", "UNICODE(\"★\")", "Returns Unicode code point of first character"),

        // MS Office 2021 Dynamic Arrays, LET, Lookup & Multi-Criteria
        FormulaFunctionInfo("LET", "Logical", "LET(x,10,y,x*2,x+y)", "Assigns local names to intermediate calculations"),
        FormulaFunctionInfo("XMATCH", "Lookup", "XMATCH(\"East\",A2:A10,0)", "Dynamic relative position match"),
        FormulaFunctionInfo("FILTER", "Lookup", "FILTER(A2:A10,B2:B10>50)", "Filters range values by include criteria"),
        FormulaFunctionInfo("SORT", "Lookup", "SORT(A2:A10,1,1)", "Sorts range values ascending or descending"),
        FormulaFunctionInfo("SORTBY", "Lookup", "SORTBY(A2:A10,B2:B10,-1)", "Sorts range based on another range"),
        FormulaFunctionInfo("SEQUENCE", "Math", "SEQUENCE(5,1,1,1)", "Generates a sequence of numbers"),
        FormulaFunctionInfo("RANDARRAY", "Math", "RANDARRAY(3,1,1,100,TRUE)", "Generates array of random numbers"),
        FormulaFunctionInfo("LOOKUP", "Lookup", "LOOKUP(85,A2:A6,B2:B6)", "Vector lookup returning matching result"),
        FormulaFunctionInfo("INDIRECT", "Lookup", "INDIRECT(\"B\"&2)", "Returns reference specified by text string"),
        FormulaFunctionInfo("ADDRESS", "Lookup", "ADDRESS(2,3)", "Builds cell reference text from row & column"),
        FormulaFunctionInfo("TRANSPOSE", "Lookup", "TRANSPOSE(A1:C1)", "Transposes rows and columns of a range"),
        FormulaFunctionInfo("AVERAGEIFS", "Stats", "AVERAGEIFS(C2:C10,A2:A10,\"East\")", "Averages cells meeting multiple criteria"),
        FormulaFunctionInfo("MAXIFS", "Stats", "MAXIFS(C2:C10,A2:A10,\"East\")", "Maximum value meeting multiple criteria"),
        FormulaFunctionInfo("MINIFS", "Stats", "MINIFS(C2:C10,A2:A10,\"East\")", "Minimum value meeting multiple criteria"),
        FormulaFunctionInfo("STDEV.P", "Stats", "STDEV.P(A1:A10)", "Population standard deviation"),
        FormulaFunctionInfo("VAR.P", "Stats", "VAR.P(A1:A10)", "Population variance"),
        FormulaFunctionInfo("QUARTILE", "Stats", "QUARTILE(A1:A10,3)", "Returns quartile (0..4) of a dataset"),
        FormulaFunctionInfo("GEOMEAN", "Stats", "GEOMEAN(A1:A10)", "Geometric mean of positive numbers"),
        FormulaFunctionInfo("HARMEAN", "Stats", "HARMEAN(A1:A10)", "Harmonic mean of positive numbers"),
        FormulaFunctionInfo("TRIMMEAN", "Stats", "TRIMMEAN(A1:A10,0.2)", "Mean excluding outlier percentage"),
        FormulaFunctionInfo("DEVSQ", "Stats", "DEVSQ(A1:A10)", "Sum of squares of deviations from mean"),
        FormulaFunctionInfo("AVEDEV", "Stats", "AVEDEV(A1:A10)", "Average of absolute deviations from mean"),
        FormulaFunctionInfo("SLOPE", "Stats", "SLOPE(B2:B10,A2:A10)", "Slope of linear regression line"),
        FormulaFunctionInfo("INTERCEPT", "Stats", "INTERCEPT(B2:B10,A2:A10)", "Y-intercept of linear regression line"),
        FormulaFunctionInfo("FORECAST", "Stats", "FORECAST(12,B2:B10,A2:A10)", "Predicts future value via linear regression"),
        FormulaFunctionInfo("SUBTOTAL", "Math", "SUBTOTAL(9,B2:B10)", "Subtotal calculation (9=SUM, 1=AVG, 4=MAX)"),
        FormulaFunctionInfo("AGGREGATE", "Math", "AGGREGATE(9,4,B2:B10)", "Aggregate function with error/hidden options"),
        FormulaFunctionInfo("QUOTIENT", "Math", "QUOTIENT(10,3)", "Integer portion of a division"),
        FormulaFunctionInfo("PERMUT", "Math", "PERMUT(10,3)", "Number of permutations for k from n"),
        FormulaFunctionInfo("SQRTPI", "Math", "SQRTPI(2)", "Square root of (number * pi)"),
        FormulaFunctionInfo("SUMX2MY2", "Math", "SUMX2MY2(A1:A5,B1:B5)", "Sum of difference of squares"),
        FormulaFunctionInfo("SUMX2PY2", "Math", "SUMX2PY2(A1:A5,B1:B5)", "Sum of sum of squares"),
        FormulaFunctionInfo("SUMXMY2", "Math", "SUMXMY2(A1:A5,B1:B5)", "Sum of squares of differences"),
        FormulaFunctionInfo("ASIN", "Math", "ASIN(0.5)", "Arcsine in radians"),
        FormulaFunctionInfo("ACOS", "Math", "ACOS(0.5)", "Arccosine in radians"),
        FormulaFunctionInfo("ATAN", "Math", "ATAN(1)", "Arctangent in radians"),
        FormulaFunctionInfo("ATAN2", "Math", "ATAN2(1,1)", "Arctangent from x and y coordinates"),
        FormulaFunctionInfo("SINH", "Math", "SINH(1)", "Hyperbolic sine"),
        FormulaFunctionInfo("COSH", "Math", "COSH(1)", "Hyperbolic cosine"),
        FormulaFunctionInfo("TANH", "Math", "TANH(1)", "Hyperbolic tangent"),
        FormulaFunctionInfo("COT", "Math", "COT(0.5)", "Cotangent of an angle"),
        FormulaFunctionInfo("SEC", "Math", "SEC(0.5)", "Secant of an angle"),
        FormulaFunctionInfo("CSC", "Math", "CSC(0.5)", "Cosecant of an angle"),
        FormulaFunctionInfo("BASE", "Math", "BASE(255,16,4)", "Converts number to text in given radix"),
        FormulaFunctionInfo("DECIMAL", "Math", "DECIMAL(\"FF\",16)", "Converts text in given radix to decimal"),
        FormulaFunctionInfo("DEC2HEX", "Math", "DEC2HEX(255)", "Converts decimal to hexadecimal"),
        FormulaFunctionInfo("HEX2DEC", "Math", "HEX2DEC(\"FF\")", "Converts hexadecimal to decimal"),
        FormulaFunctionInfo("DEC2OCT", "Math", "DEC2OCT(64)", "Converts decimal to octal"),
        FormulaFunctionInfo("OCT2DEC", "Math", "OCT2DEC(\"100\")", "Converts octal to decimal"),
        FormulaFunctionInfo("ARABIC", "Math", "ARABIC(\"MMXXVI\")", "Converts Roman numeral to Arabic number"),
        FormulaFunctionInfo("TEXT", "Text", "TEXT(1234.5,\"#,##0.00\")", "Formats number or date using format string"),
        FormulaFunctionInfo("CONCATENATE", "Text", "CONCATENATE(A1,\" \",B1)", "Joins several text strings into one"),
        FormulaFunctionInfo("NUMBERVALUE", "Text", "NUMBERVALUE(\"1,250.50\")", "Converts locale-formatted text to number"),
        FormulaFunctionInfo("CLEAN", "Text", "CLEAN(A1)", "Removes non-printable characters from text"),
        FormulaFunctionInfo("DOLLAR", "Text", "DOLLAR(1234.56,2)", "Formats number as US dollar currency text"),
        FormulaFunctionInfo("T", "Text", "T(A1)", "Returns text if value is text, else empty"),
        FormulaFunctionInfo("N", "Logical", "N(A1)", "Converts value to a number"),
        FormulaFunctionInfo("TYPE", "Logical", "TYPE(A1)", "Returns type code (1=Num, 2=Text, 4=Bool, 16=Err)"),
        FormulaFunctionInfo("ISODD", "Logical", "ISODD(7)", "TRUE if number is odd"),
        FormulaFunctionInfo("ISEVEN", "Logical", "ISEVEN(8)", "TRUE if number is even"),
        FormulaFunctionInfo("ISLOGICAL", "Logical", "ISLOGICAL(A1)", "TRUE if value is a boolean"),
        FormulaFunctionInfo("ISNA", "Logical", "ISNA(A1)", "TRUE if value is #N/A error"),
        FormulaFunctionInfo("ISNONTEXT", "Logical", "ISNONTEXT(A1)", "TRUE if value is not text"),
        FormulaFunctionInfo("NA", "Logical", "NA()", "Returns the #N/A error value"),
        FormulaFunctionInfo("DATEDIF", "Date", "DATEDIF(A2,B2,\"Y\")", "Difference between dates in Y, M, or D"),
        FormulaFunctionInfo("WORKDAY", "Date", "WORKDAY(TODAY(),10)", "Date after N working weekdays"),
        FormulaFunctionInfo("WEEKNUM", "Date", "WEEKNUM(TODAY())", "Week number of the year"),
        FormulaFunctionInfo("ISOWEEKNUM", "Date", "ISOWEEKNUM(TODAY())", "ISO week number of the year"),
        FormulaFunctionInfo("YEARFRAC", "Date", "YEARFRAC(A2,B2)", "Fraction of year between two dates"),
        FormulaFunctionInfo("DAYS360", "Date", "DAYS360(A2,B2)", "Days between dates on 360-day year basis"),
        FormulaFunctionInfo("TIME", "Date", "TIME(14,30,0)", "Constructs time serial fraction"),
        FormulaFunctionInfo("HOUR", "Date", "HOUR(NOW())", "Extracts hour (0-23) from time serial"),
        FormulaFunctionInfo("MINUTE", "Date", "MINUTE(NOW())", "Extracts minute (0-59) from time serial"),
        FormulaFunctionInfo("SECOND", "Date", "SECOND(NOW())", "Extracts second (0-59) from time serial"),
        FormulaFunctionInfo("DATEVALUE", "Date", "DATEVALUE(\"2026-12-19\")", "Parses date text into serial date"),
        FormulaFunctionInfo("RATE", "Financial", "RATE(60,-2000,100000)", "Interest rate per period of an annuity"),
        FormulaFunctionInfo("IPMT", "Financial", "IPMT(0.08/12,1,60,100000)", "Interest portion of a loan payment"),
        FormulaFunctionInfo("PPMT", "Financial", "PPMT(0.08/12,1,60,100000)", "Principal portion of a loan payment"),
        FormulaFunctionInfo("EFFECT", "Financial", "EFFECT(0.08,12)", "Effective annual interest rate"),
        FormulaFunctionInfo("NOMINAL", "Financial", "NOMINAL(0.083,12)", "Nominal annual interest rate"),
        FormulaFunctionInfo("MIRR", "Financial", "MIRR(B2:B6,0.1,0.12)", "Modified internal rate of return"),
        FormulaFunctionInfo("DB", "Financial", "DB(100000,10000,5,1)", "Fixed-declining balance depreciation"),
        FormulaFunctionInfo("DDB", "Financial", "DDB(100000,10000,5,1)", "Double-declining balance depreciation"),
        FormulaFunctionInfo("SYD", "Financial", "SYD(100000,10000,5,1)", "Sum-of-years digits depreciation"),
        FormulaFunctionInfo("XNPV", "Financial", "XNPV(0.1,B2:B6,A2:A6)", "Net present value for irregular dates"),
        FormulaFunctionInfo("XIRR", "Financial", "XIRR(B2:B6,A2:A6)", "Internal rate of return for irregular dates"),

        // Modern Excel 365/2021 True Spilling Dynamic Array & Reference Functions
        FormulaFunctionInfo("TEXTSPLIT", "Text", "TEXTSPLIT(A1,\",\")", "Splits text by delimiters and spills across cells"),
        FormulaFunctionInfo("TEXTBEFORE", "Text", "TEXTBEFORE(A1,\"-\")", "Returns text occurring before a delimiter"),
        FormulaFunctionInfo("TEXTAFTER", "Text", "TEXTAFTER(A1,\"-\")", "Returns text occurring after a delimiter"),
        FormulaFunctionInfo("TOCOL", "Lookup", "TOCOL(A1:C3,1)", "Reshapes a 2D array into a single vertical column"),
        FormulaFunctionInfo("TOROW", "Lookup", "TOROW(A1:C3,1)", "Reshapes a 2D array into a single horizontal row"),
        FormulaFunctionInfo("VSTACK", "Lookup", "VSTACK(A1:B3,A5:B7)", "Stacks arrays vertically into one spilled range"),
        FormulaFunctionInfo("HSTACK", "Lookup", "HSTACK(A1:A5,C1:C5)", "Stacks arrays horizontally side-by-side"),
        FormulaFunctionInfo("TAKE", "Lookup", "TAKE(A1:C10,3)", "Returns first or last N rows/columns from an array"),
        FormulaFunctionInfo("DROP", "Lookup", "DROP(A1:C10,1)", "Excludes first or last N rows/columns from an array"),
        FormulaFunctionInfo("CHOOSECOLS", "Lookup", "CHOOSECOLS(A1:D10,1,4)", "Extracts specified columns from a range"),
        FormulaFunctionInfo("CHOOSEROWS", "Lookup", "CHOOSEROWS(A1:D10,1,3)", "Extracts specified rows from a range"),
        FormulaFunctionInfo("WRAPROWS", "Lookup", "WRAPROWS(A1:F1,3)", "Wraps a 1D vector into rows of fixed width"),
        FormulaFunctionInfo("WRAPCOLS", "Lookup", "WRAPCOLS(A1:A6,2)", "Wraps a 1D vector into columns of fixed height"),
        FormulaFunctionInfo("EXPAND", "Lookup", "EXPAND(A1:B2,4,3,0)", "Expands an array to target rows & columns with padding"),
        FormulaFunctionInfo("OFFSET", "Lookup", "OFFSET(A1,2,1,3,1)", "Returns a dynamic offset cell or range"),
        FormulaFunctionInfo("ROW", "Lookup", "ROW(B5)", "Returns the 1-based row number of a reference"),
        FormulaFunctionInfo("COLUMN", "Lookup", "COLUMN(C2)", "Returns the 1-based column number of a reference"),
        FormulaFunctionInfo("FORMULATEXT", "Lookup", "FORMULATEXT(B7)", "Returns the formula string stored in a cell"),
        FormulaFunctionInfo("FREQUENCY", "Stats", "FREQUENCY(B2:B10,E2:E4)", "Calculates frequency distribution array across bins"),
        FormulaFunctionInfo("MMULT", "Math", "MMULT(A1:B2,D1:E2)", "Returns matrix product of two 2D arrays"),
        FormulaFunctionInfo("MDETERM", "Math", "MDETERM(A1:C3)", "Returns determinant of a square matrix"),
        FormulaFunctionInfo("MINVERSE", "Math", "MINVERSE(A1:B2)", "Returns inverse matrix of a square array"),
        FormulaFunctionInfo("LAMBDA", "Logical", "LAMBDA(x,y,x+y)(2,3)", "Defines and evaluates a reusable custom formula function"),
        FormulaFunctionInfo("MAP", "Lookup", "MAP(A1:A5,LAMBDA(x,x*2))", "Applies a LAMBDA to every element across arrays"),
        FormulaFunctionInfo("BYROW", "Lookup", "BYROW(A1:C5,LAMBDA(r,SUM(r)))", "Applies a LAMBDA to each row and returns a column array"),
        FormulaFunctionInfo("BYCOL", "Lookup", "BYCOL(A1:C5,LAMBDA(c,AVERAGE(c)))", "Applies a LAMBDA to each column and returns a row array"),
        FormulaFunctionInfo("REDUCE", "Lookup", "REDUCE(0,A1:A5,LAMBDA(a,v,a+v))", "Reduces an array to an accumulated value using LAMBDA"),
        FormulaFunctionInfo("SCAN", "Lookup", "SCAN(0,A1:A5,LAMBDA(a,v,a+v))", "Returns intermediate accumulated values (running total)"),
        FormulaFunctionInfo("MAKEARRAY", "Lookup", "MAKEARRAY(3,3,LAMBDA(r,c,r*c))", "Generates a rows×cols matrix using a LAMBDA generator"),
        FormulaFunctionInfo("REGEXTEST", "Text", "REGEXTEST(A1,\"[0-9]+\")", "Tests whether text matches a regular expression"),
        FormulaFunctionInfo("REGEXEXTRACT", "Text", "REGEXEXTRACT(A1,\"\\d+\",0)", "Extracts first match, all matches (1), or capture groups (2)"),
        FormulaFunctionInfo("REGEXREPLACE", "Text", "REGEXREPLACE(A1,\"\\s+\",\" \")", "Replaces regex pattern matches with replacement text"),
        FormulaFunctionInfo("VALUETOTEXT", "Text", "VALUETOTEXT(A1,0)", "Converts any cell value to text (1=strict quotes)"),
        FormulaFunctionInfo("ARRAYTOTEXT", "Text", "ARRAYTOTEXT(A1:B2,0)", "Joins an array into text (1=strict matrix syntax)"),
        FormulaFunctionInfo("PERCENTOF", "Math", "PERCENTOF(A1,A1:A10)", "Returns sum of subset divided by sum of full dataset"),
        FormulaFunctionInfo("TRIMRANGE", "Lookup", "TRIMRANGE(A1:Z50)", "Strips leading and trailing blank rows and columns"),
        FormulaFunctionInfo("ISOMITTED", "Info", "ISOMITTED(x)", "Checks whether a LAMBDA parameter was omitted")
    )

    // Represents an active autocomplete suggestion match inside a formula being typed
    data class AutocompleteResult(
        val tokenStart: Int,
        val tokenEnd: Int,
        val prefix: String,
        val suggestions: List<FormulaFunctionInfo>
    )

    // Represents the active function call around cursorPos including the 0-based argument index being edited
    data class ActiveFunctionCall(
        val info: FormulaFunctionInfo,
        val activeArgIndex: Int,
        val openParenIndex: Int,
        val argLabels: List<String>
    )

    private val POPULAR_ORDER: Map<String, Int> = listOf(
        "SUM", "AVERAGE", "COUNT", "IF", "SUMIF", "SUMIFS", "COUNTIF", "COUNTIFS",
        "COUNTA", "MAX", "MIN", "VLOOKUP", "XLOOKUP", "INDEX", "MATCH", "IFERROR",
        "IFS", "ROUND", "CONCAT", "TEXTJOIN", "FILTER", "SORT", "UNIQUE", "HLOOKUP",
        "LEFT", "RIGHT", "MID", "LEN", "TRIM", "UPPER", "LOWER", "TEXT", "VALUE",
        "DATE", "TODAY", "NOW", "DATEDIF", "AND", "OR", "NOT", "PMT", "SUMPRODUCT",
        "AVERAGEIF", "MEDIAN", "STDEV", "RANK", "SUBSTITUTE", "FIND", "SEARCH", "SWITCH"
    ).withIndex().associate { (i, name) -> name to i }

    // Returns live Excel/Sheets function autocomplete matches for the identifier token right before cursorPos
    fun suggestFunctions(formula: String, cursorPos: Int = formula.length): AutocompleteResult? {
        val safeCursor = cursorPos.coerceIn(0, formula.length)
        val trimmedStart = formula.trimStart()
        if (!trimmedStart.startsWith("=")) return null

        // Do not autocomplete when the cursor is inside a double-quoted string literal
        val beforeCursor = formula.substring(0, safeCursor)
        val quoteCount = beforeCursor.count { it == '"' }
        if (quoteCount % 2 != 0) return null

        // Walk backward from cursor across valid Excel function identifier characters (letters, digits, dot)
        var start = safeCursor
        while (start > 0 && (beforeCursor[start - 1].isLetterOrDigit() || beforeCursor[start - 1] == '.')) {
            start--
        }
        val token = beforeCursor.substring(start, safeCursor)
        if (token.isEmpty() || !token.first().isLetter()) return null

        // Verify token starts after `=` or a formula operator/delimiter (not after a letter/digit/cell range)
        val prevChar = if (start > 0) beforeCursor[start - 1] else ' '
        val validBoundary = prevChar in charArrayOf('=', '(', ',', ';', '+', '-', '*', '/', '&', '^', '<', '>', ' ')
        if (!validBoundary) return null

        val upper = token.uppercase(Locale.US)
        val rankComparator = compareBy<FormulaFunctionInfo>(
            { POPULAR_ORDER[it.name.uppercase(Locale.US)] ?: Int.MAX_VALUE },
            { it.name.length },
            { it.name }
        )
        val startsWithMatches = FUNCTIONS.filter { it.name.startsWith(upper) }.sortedWith(rankComparator)
        val containsMatches = if (upper.length >= 2) {
            FUNCTIONS.filter { !it.name.startsWith(upper) && it.name.contains(upper) }.sortedWith(rankComparator)
        } else emptyList()
        val combined = (startsWithMatches + containsMatches).take(12)
        if (combined.isEmpty()) return null

        return AutocompleteResult(
            tokenStart = start,
            tokenEnd = safeCursor,
            prefix = token,
            suggestions = combined
        )
    }

    // Finds the innermost unclosed function call and calculates the active argument index for live parameter highlighting
    fun activeFunctionCall(formula: String, cursorPos: Int = formula.length): ActiveFunctionCall? {
        val safeCursor = cursorPos.coerceIn(0, formula.length)
        if (!formula.trimStart().startsWith("=")) return null
        val before = formula.substring(0, safeCursor)
        var depth = 0
        var inQuote = false
        var argIndex = 0
        for (i in before.lastIndex downTo 0) {
            val ch = before[i]
            if (ch == '"') {
                inQuote = !inQuote
                continue
            }
            if (inQuote) continue
            when (ch) {
                ')' -> depth++
                ',' , ';' -> if (depth == 0) argIndex++
                '(' -> {
                    if (depth == 0) {
                        var start = i
                        while (start > 0 && (before[start - 1].isLetterOrDigit() || before[start - 1] == '.')) start--
                        val fnName = before.substring(start, i).uppercase(Locale.US)
                        val info = FUNCTIONS.find { it.name.equals(fnName, ignoreCase = true) } ?: return null
                        return ActiveFunctionCall(
                            info = info,
                            activeArgIndex = argIndex,
                            openParenIndex = i,
                            argLabels = parseSyntaxArgs(info.syntax)
                        )
                    } else {
                        depth--
                    }
                }
            }
        }
        return null
    }

    // Splits a function syntax string like "SUMIF(range, criteria, [sum_range])" into individual argument labels
    internal fun parseSyntaxArgs(syntax: String): List<String> {
        val openIdx = syntax.indexOf('(')
        val closeIdx = syntax.lastIndexOf(')')
        if (openIdx < 0 || closeIdx <= openIdx) return emptyList()
        val inner = syntax.substring(openIdx + 1, closeIdx).trim()
        if (inner.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var depth = 0
        var inQuote = false
        for (ch in inner) {
            when {
                ch == '"' -> { inQuote = !inQuote; cur.append(ch) }
                !inQuote && ch == '(' -> { depth++; cur.append(ch) }
                !inQuote && ch == ')' -> { depth = (depth - 1).coerceAtLeast(0); cur.append(ch) }
                !inQuote && depth == 0 && (ch == ',' || ch == ';') -> {
                    out.add(cur.toString().trim())
                    cur.setLength(0)
                }
                else -> cur.append(ch)
            }
        }
        val tail = cur.toString().trim()
        if (tail.isNotEmpty()) out.add(tail)
        return out
    }

    // Finds the innermost unclosed function call (e.g. `=SUM(A1,` -> SUM) for live syntax tooltip
    fun activeFunctionHint(formula: String, cursorPos: Int = formula.length): FormulaFunctionInfo? {
        return activeFunctionCall(formula, cursorPos)?.info
    }
}
