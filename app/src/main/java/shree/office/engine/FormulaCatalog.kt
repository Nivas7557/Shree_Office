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
        FormulaFunctionInfo("FIXED", "Text", "FIXED(1234.567,2)", "Formats number as text with fixed decimals"),
        FormulaFunctionInfo("UNIQUE", "Lookup", "UNIQUE(A1:A10)", "Returns distinct unique values from a range"),
        FormulaFunctionInfo("COUNTUNIQUE", "Stats", "COUNTUNIQUE(A1:A10)", "Counts distinct unique values in a range"),
        FormulaFunctionInfo("UNICHAR", "Text", "UNICHAR(9733)", "Returns Unicode character for a code point"),
        FormulaFunctionInfo("UNICODE", "Text", "UNICODE(\"★\")", "Returns Unicode code point of first character"),

        // MS Office 2021 Dynamic Arrays, LET, Lookup & Multi-Criteria
        FormulaFunctionInfo("LET", "Logical", "LET(x,10,y,x*2,x+y)", "Assigns local names to intermediate calculations"),
        FormulaFunctionInfo("XMATCH", "Lookup", "XMATCH(\"East\",A2:A10,0)", "Modern Excel 2021 relative position match"),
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
        FormulaFunctionInfo("TIME", "Date", "TIME(14,30,0)", "Constructs Excel time serial fraction"),
        FormulaFunctionInfo("HOUR", "Date", "HOUR(NOW())", "Extracts hour (0-23) from time serial"),
        FormulaFunctionInfo("MINUTE", "Date", "MINUTE(NOW())", "Extracts minute (0-59) from time serial"),
        FormulaFunctionInfo("SECOND", "Date", "SECOND(NOW())", "Extracts second (0-59) from time serial"),
        FormulaFunctionInfo("DATEVALUE", "Date", "DATEVALUE(\"2026-12-19\")", "Parses date text into Excel serial date"),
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
        FormulaFunctionInfo("XIRR", "Financial", "XIRR(B2:B6,A2:A6)", "Internal rate of return for irregular dates")
    )

    // Represents an active autocomplete suggestion match inside a formula being typed
    data class AutocompleteResult(
        val tokenStart: Int,
        val tokenEnd: Int,
        val prefix: String,
        val suggestions: List<FormulaFunctionInfo>
    )

    // Returns live Excel function autocomplete matches for the identifier token right before cursorPos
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

        // Skip plain cell references like A1, B12 when user has finished typing digits (unless matching e.g. LOG10, DEC2BIN)
        val upper = token.uppercase(Locale.US)
        val startsWithMatches = FUNCTIONS.filter { it.name.startsWith(upper) }.sortedBy { it.name }
        val containsMatches = if (upper.length >= 2) {
            FUNCTIONS.filter { !it.name.startsWith(upper) && it.name.contains(upper) }.sortedBy { it.name }
        } else emptyList()
        val combined = (startsWithMatches + containsMatches).take(10)
        if (combined.isEmpty()) return null

        return AutocompleteResult(
            tokenStart = start,
            tokenEnd = safeCursor,
            prefix = token,
            suggestions = combined
        )
    }

    // Finds the innermost unclosed function call (e.g. `=SUM(A1,` -> SUM) for live syntax tooltip
    fun activeFunctionHint(formula: String, cursorPos: Int = formula.length): FormulaFunctionInfo? {
        val safeCursor = cursorPos.coerceIn(0, formula.length)
        if (!formula.trimStart().startsWith("=")) return null
        val before = formula.substring(0, safeCursor)
        var depth = 0
        for (i in before.lastIndex downTo 0) {
            when (before[i]) {
                ')' -> depth++
                '(' -> {
                    if (depth == 0) {
                        var end = i
                        var start = i
                        while (start > 0 && (before[start - 1].isLetterOrDigit() || before[start - 1] == '.')) start--
                        val fnName = before.substring(start, end).uppercase(Locale.US)
                        return FUNCTIONS.find { it.name.equals(fnName, ignoreCase = true) }
                    } else depth--
                }
            }
        }
        return null
    }
}
