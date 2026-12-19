package shree.office.engine

import shree.office.model.CellStyle
import shree.office.model.NumberFormatType
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// Describes an Excel function entry shown in the interactive `fx` Function Picker dialog
data class FormulaFunctionInfo(
    val name: String,
    val category: String,
    val syntax: String,
    val description: String
)

// Represents the typed runtime result produced by evaluating a spreadsheet cell or expression
sealed class EvalValue {
    data class Num(val value: Double) : EvalValue()
    data class Str(val value: String) : EvalValue()
    data class Bool(val value: Boolean) : EvalValue()
    data object Empty : EvalValue()
    data class Err(val code: String) : EvalValue()

    // Converts any evaluated value into a numeric Double when possible
    fun toDoubleOrNull(): Double? = when (this) {
        is Num -> value
        is Bool -> if (value) 1.0 else 0.0
        is Str -> value.trim().toDoubleOrNull()
        Empty -> 0.0
        is Err -> null
    }

    // Converts any evaluated value into a Boolean following Excel truthiness rules
    fun toBooleanOrNull(): Boolean? = when (this) {
        is Bool -> value
        is Num -> value != 0.0
        is Str -> when (value.trim().uppercase(Locale.US)) {
            "TRUE" -> true
            "FALSE" -> false
            else -> null
        }
        Empty -> false
        is Err -> null
    }

    // Converts any evaluated value into an unformatted display string
    fun asPlainString(): String = when (this) {
        is Num -> {
            if (value.isNaN() || value.isInfinite()) "#NUM!"
            else if (value == value.toLong().toDouble() && abs(value) < 1e12) value.toLong().toString()
            else DecimalFormat("0.######").format(value)
        }
        is Str -> value
        is Bool -> if (value) "TRUE" else "FALSE"
        Empty -> ""
        is Err -> code
    }
}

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

    // Formats an evaluated EvalValue according to the cell's NumberFormatType and decimal precision
    fun formatValue(value: EvalValue, style: CellStyle): String {
        if (value is EvalValue.Err) return value.code
        if (value is EvalValue.Empty) return ""
        if (value !is EvalValue.Num) return value.asPlainString()

        val num = value.value
        if (num.isNaN() || num.isInfinite()) return "#NUM!"
        val dec = style.decimals.coerceIn(0, 6)
        val decPattern = if (dec > 0) "." + "0".repeat(dec) else ""

        return when (style.numberFormat) {
            NumberFormatType.GENERAL -> value.asPlainString()
            NumberFormatType.NUMBER -> DecimalFormat("#,##0$decPattern").format(num)
            NumberFormatType.CURRENCY_INR -> "₹" + DecimalFormat("#,##0$decPattern").format(num)
            NumberFormatType.CURRENCY_USD -> "$" + DecimalFormat("#,##0$decPattern").format(num)
            NumberFormatType.PERCENT -> DecimalFormat("0$decPattern").format(num * 100.0) + "%"
            NumberFormatType.SCIENTIFIC -> DecimalFormat("0.${"0".repeat(dec.coerceAtLeast(1))}E0").format(num)
            NumberFormatType.DATE -> {
                // Excel serial date epoch offset (days since 1899-12-30)
                val millis = ((num - 25569.0) * 86400000.0).toLong()
                SimpleDateFormat("dd-MMM-yyyy", Locale.US).format(Date(millis))
            }
        }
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
        FormulaFunctionInfo("TODAY", "Date", "TODAY()", "Returns today's Excel date serial"),
        FormulaFunctionInfo("NOW", "Date", "NOW()", "Returns current date & time serial"),
        FormulaFunctionInfo("DATE", "Date", "DATE(2026,12,18)", "Constructs Excel date serial"),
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
        FormulaFunctionInfo("FIXED", "Text", "FIXED(1234.567,2)", "Formats number as text with fixed decimals")
    )
}
