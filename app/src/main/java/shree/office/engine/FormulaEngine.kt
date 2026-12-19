package shree.office.engine

import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet
import java.util.Calendar
import java.util.Locale
import kotlin.math.*
import kotlin.random.Random

// Full desktop-compatible Excel formula evaluator supporting 190+ functions, ranges, cross-sheet & cross-workbook refs
class FormulaEngine(
    private val workbook: SheetWorkbook,
    private val externalWorkbooks: Map<String, SheetWorkbook> = emptyMap()
) {

    // Memoization cache per evaluation pass (key = "sheetIndex!CELLKEY") to avoid redundant recomputation
    private val cache = mutableMapOf<String, EvalValue>()

    // Sub-engines for external open workbooks so cross-file formula chains evaluate once and stay cached
    private val externalEngines = mutableMapOf<SheetWorkbook, FormulaEngine>()

    // Active recursion stack used to detect circular references cleanly (#CYCLE!)
    private val evaluating = mutableSetOf<String>()

    // Evaluates a specific cell by (sheetIndex, cellKey) and returns its typed EvalValue
    fun evaluateCell(sheetIndex: Int, cellKey: String): EvalValue {
        val sheet = workbook.sheets.getOrNull(sheetIndex) ?: return EvalValue.Err("#REF!")
        val normalizedKey = cellKey.uppercase(Locale.US).replace("$", "")
        val cacheId = "$sheetIndex!$normalizedKey"
        cache[cacheId]?.let { return it }
        if (cacheId in evaluating) return EvalValue.Err("#CYCLE!")

        val cell = sheet.cells[normalizedKey] ?: return EvalValue.Empty
        val raw = cell.rawValue.trim()
        if (raw.isEmpty()) return EvalValue.Empty

        evaluating.add(cacheId)
        val result = try {
            if (raw.startsWith("=")) {
                evaluateExpression(sheetIndex, raw.substring(1))
            } else {
                parseLiteral(raw)
            }
        } catch (_: Exception) {
            EvalValue.Err("#VALUE!")
        } finally {
            evaluating.remove(cacheId)
        }
        cache[cacheId] = result
        return result
    }

    // Evaluates a standalone formula expression (without leading '=') in the context of sheetIndex
    fun evaluateExpression(sheetIndex: Int, expression: String): EvalValue {
        val tokens = tokenize(expression)
        if (tokens.isEmpty()) return EvalValue.Empty
        val parser = Parser(tokens, sheetIndex)
        val value = parser.parseComparison()
        return value
    }

    // Parses a non-formula raw string into Bool, Num, or Str
    private fun parseLiteral(raw: String): EvalValue {
        if (raw.equals("TRUE", ignoreCase = true)) return EvalValue.Bool(true)
        if (raw.equals("FALSE", ignoreCase = true)) return EvalValue.Bool(false)
        val cleanedNum = raw.replace(",", "")
        if (cleanedNum.endsWith("%")) {
            cleanedNum.dropLast(1).toDoubleOrNull()?.let { return EvalValue.Num(it / 100.0) }
        }
        cleanedNum.toDoubleOrNull()?.let { return EvalValue.Num(it) }
        return EvalValue.Str(raw)
    }

    // Resolves a sheet name (optional quotes stripped) into its 0-based index in the current workbook
    private fun findSheetIndex(name: String): Int {
        val clean = name.trim().removeSurrounding("'")
        return workbook.sheets.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
    }

    // Normalizes a workbook title by trimming whitespace and optional spreadsheet file extensions
    private fun normalizeBookName(raw: String): String {
        return raw.trim()
            .removeSuffix(".xlsx")
            .removeSuffix(".XLSX")
            .removeSuffix(".omnixl")
            .removeSuffix(".xls")
            .trim()
    }

    // Resolves a sheet prefix (either "Sheet2", "'Monthly Budget'", "[Sales]Sheet1", or "'[Sales Report]Q1'")
    private fun resolveTargetWorkbookAndSheet(prefix: String): Pair<SheetWorkbook, Int>? {
        val clean = prefix.trim().removeSurrounding("'")
        if (clean.startsWith("[")) {
            val closeIdx = clean.indexOf(']')
            if (closeIdx > 1) {
                val bookKey = normalizeBookName(clean.substring(1, closeIdx))
                val sheetName = clean.substring(closeIdx + 1).trim()
                val extWb = externalWorkbooks.entries.firstOrNull { (title, _) ->
                    normalizeBookName(title).equals(bookKey, ignoreCase = true)
                }?.value ?: return null
                val sIdx = if (sheetName.isEmpty()) {
                    0
                } else {
                    extWb.sheets.indexOfFirst { it.name.equals(sheetName, ignoreCase = true) }
                }
                return if (sIdx in extWb.sheets.indices) extWb to sIdx else null
            }
        }
        val localIdx = findSheetIndex(clean)
        return if (localIdx >= 0) workbook to localIdx else null
    }

    // Evaluates a cell either in the current workbook or in a referenced external open workbook
    private fun evaluateTargetCell(targetWb: SheetWorkbook, targetSheetIdx: Int, cellKey: String): EvalValue {
        if (targetWb === workbook) return evaluateCell(targetSheetIdx, cellKey)
        val subEngine = externalEngines.getOrPut(targetWb) { FormulaEngine(targetWb, externalWorkbooks) }
        return subEngine.evaluateCell(targetSheetIdx, cellKey)
    }

    // Represents an evaluated argument which may be either a single scalar or a 2D cell range matrix
    private sealed class Arg {
        data class Scalar(val value: EvalValue) : Arg()
        data class Range(val matrix: List<List<EvalValue>>, val sheetIndex: Int) : Arg() {
            fun flatten(): List<EvalValue> = matrix.flatten()
        }
    }

    // Lexical token types for the recursive-descent Excel formula parser
    private enum class TokType { NUMBER, STRING, IDENT, REF, OP, LPAREN, RPAREN, COMMA, COLON, EOF }
    private data class Token(val type: TokType, val text: String)

    // Tokenizes an Excel formula expression including quoted strings, sheet prefixes, and operators
    private fun tokenize(expr: String): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        val n = expr.length
        while (i < n) {
            val c = expr[i]
            when {
                c.isWhitespace() -> i++
                c == '"' -> {
                    // Double-quoted string literal (supports "" escape)
                    val sb = StringBuilder()
                    i++
                    while (i < n) {
                        if (expr[i] == '"') {
                            if (i + 1 < n && expr[i + 1] == '"') {
                                sb.append('"')
                                i += 2
                            } else {
                                i++
                                break
                            }
                        } else {
                            sb.append(expr[i++])
                        }
                    }
                    out.add(Token(TokType.STRING, sb.toString()))
                }
                c == '\'' -> {
                    // Quoted cross-sheet or cross-workbook prefix such as 'Monthly Budget'!B7 or '[Sales Report]Q1'!B7
                    val start = i++
                    while (i < n && expr[i] != '\'') i++
                    if (i < n) i++ // consume closing quote
                    if (i < n && expr[i] == '!') {
                        i++
                        while (i < n && (expr[i].isLetterOrDigit() || expr[i] == '$')) i++
                        out.add(Token(TokType.REF, expr.substring(start, i)))
                    } else {
                        out.add(Token(TokType.STRING, expr.substring(start, i)))
                    }
                }
                c == '[' -> {
                    // Unquoted external workbook reference such as [Budget]Sheet1!B7 or [Sales.xlsx]Q1!A1
                    val start = i++
                    while (i < n && expr[i] != ']') i++
                    if (i < n) i++ // consume ']'
                    while (i < n && expr[i] != '!' && expr[i] != ',' && expr[i] != ')' && expr[i] != ':') i++
                    if (i < n && expr[i] == '!') {
                        i++
                        while (i < n && (expr[i].isLetterOrDigit() || expr[i] == '$')) i++
                        out.add(Token(TokType.REF, expr.substring(start, i)))
                    } else {
                        out.add(Token(TokType.IDENT, expr.substring(start, i)))
                    }
                }
                c.isDigit() || (c == '.' && i + 1 < n && expr[i + 1].isDigit()) -> {
                    val start = i
                    while (i < n && (expr[i].isDigit() || expr[i] == '.')) i++
                    if (i < n && (expr[i] == 'e' || expr[i] == 'E')) {
                        i++
                        if (i < n && (expr[i] == '+' || expr[i] == '-')) i++
                        while (i < n && expr[i].isDigit()) i++
                    }
                    out.add(Token(TokType.NUMBER, expr.substring(start, i)))
                }
                c.isLetter() || c == '$' || c == '_' -> {
                    val start = i
                    while (i < n && (expr[i].isLetterOrDigit() || expr[i] == '_' || expr[i] == '$' || expr[i] == '.')) i++
                    if (i < n && expr[i] == '!') {
                        // Unquoted sheet reference such as Sheet2!A1
                        i++
                        while (i < n && (expr[i].isLetterOrDigit() || expr[i] == '$')) i++
                        out.add(Token(TokType.REF, expr.substring(start, i)))
                    } else {
                        val word = expr.substring(start, i)
                        if (i < n && expr[i] == '(') {
                            out.add(Token(TokType.IDENT, word.uppercase(Locale.US)))
                        } else if (SpreadsheetUtils.parseCellKey(word) != null) {
                            out.add(Token(TokType.REF, word))
                        } else {
                            out.add(Token(TokType.IDENT, word.uppercase(Locale.US)))
                        }
                    }
                }
                c == '(' -> { out.add(Token(TokType.LPAREN, "(")); i++ }
                c == ')' -> { out.add(Token(TokType.RPAREN, ")")); i++ }
                c == ',' || c == ';' -> { out.add(Token(TokType.COMMA, ",")); i++ }
                c == ':' -> { out.add(Token(TokType.COLON, ":")); i++ }
                c == '<' || c == '>' || c == '=' -> {
                    if (i + 1 < n && (expr.substring(i, i + 2) in listOf("<=", ">=", "<>"))) {
                        out.add(Token(TokType.OP, expr.substring(i, i + 2)))
                        i += 2
                    } else {
                        out.add(Token(TokType.OP, c.toString()))
                        i++
                    }
                }
                c in "+-*/^&%" -> { out.add(Token(TokType.OP, c.toString())); i++ }
                else -> i++
            }
        }
        out.add(Token(TokType.EOF, ""))
        return out
    }

    // Recursive-descent parser following Excel operator precedence:
    // Comparison (=,<>,<,<=,>,>=) -> Concat (&) -> Add/Sub (+,-) -> Mul/Div (*,/) -> Power (^) -> Unary/Percent -> Primary
    private inner class Parser(private val tokens: List<Token>, private val currentSheetIdx: Int) {
        private var pos = 0
        // Scoped variable bindings created by MS Excel 2021 LET(name1, value1, ..., calculation)
        private val localVars = mutableMapOf<String, EvalValue>()

        private fun peek(): Token = tokens.getOrElse(pos) { Token(TokType.EOF, "") }
        private fun consume(): Token = tokens[pos++]

        fun parseComparison(): EvalValue {
            var left = parseConcat()
            while (peek().type == TokType.OP && peek().text in listOf("=", "<>", "<", "<=", ">", ">=")) {
                val op = consume().text
                val right = parseConcat()
                left = compareValues(left, right, op)
            }
            return left
        }

        private fun parseConcat(): EvalValue {
            var left = parseAddSub()
            while (peek().type == TokType.OP && peek().text == "&") {
                consume()
                val right = parseAddSub()
                if (left is EvalValue.Err) return left
                if (right is EvalValue.Err) return right
                left = EvalValue.Str(left.asPlainString() + right.asPlainString())
            }
            return left
        }

        private fun parseAddSub(): EvalValue {
            var left = parseMulDiv()
            while (peek().type == TokType.OP && (peek().text == "+" || peek().text == "-")) {
                val op = consume().text
                val right = parseMulDiv()
                left = numericBinaryOp(left, right) { a, b -> if (op == "+") a + b else a - b }
            }
            return left
        }

        private fun parseMulDiv(): EvalValue {
            var left = parsePower()
            while (peek().type == TokType.OP && (peek().text == "*" || peek().text == "/")) {
                val op = consume().text
                val right = parsePower()
                left = if (op == "*") {
                    numericBinaryOp(left, right) { a, b -> a * b }
                } else {
                    if (left is EvalValue.Err) left
                    else if (right is EvalValue.Err) right
                    else {
                        val a = left.toDoubleOrNull()
                        val b = right.toDoubleOrNull()
                        if (a == null || b == null) EvalValue.Err("#VALUE!")
                        else if (b == 0.0) EvalValue.Err("#DIV/0!")
                        else EvalValue.Num(a / b)
                    }
                }
            }
            return left
        }

        private fun parsePower(): EvalValue {
            var left = parseUnary()
            while (peek().type == TokType.OP && peek().text == "^") {
                consume()
                val right = parseUnary()
                left = numericBinaryOp(left, right) { a, b -> a.pow(b) }
            }
            return left
        }

        private fun parseUnary(): EvalValue {
            if (peek().type == TokType.OP && (peek().text == "+" || peek().text == "-")) {
                val op = consume().text
                val inner = parseUnary()
                if (inner is EvalValue.Err) return inner
                val num = inner.toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                return EvalValue.Num(if (op == "-") -num else num)
            }
            var value = parsePrimary()
            while (peek().type == TokType.OP && peek().text == "%") {
                consume()
                val num = value.toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                value = EvalValue.Num(num / 100.0)
            }
            return value
        }

        private fun parsePrimary(): EvalValue {
            val tok = peek()
            return when (tok.type) {
                TokType.NUMBER -> {
                    consume()
                    EvalValue.Num(tok.text.toDoubleOrNull() ?: 0.0)
                }
                TokType.STRING -> {
                    consume()
                    EvalValue.Str(tok.text)
                }
                TokType.LPAREN -> {
                    consume()
                    val v = parseComparison()
                    if (peek().type == TokType.RPAREN) consume()
                    v
                }
                TokType.REF -> {
                    val refTok = consume()
                    resolveSingleRef(refTok.text)
                }
                TokType.IDENT -> {
                    val word = consume().text
                    when {
                        peek().type == TokType.LPAREN -> parseFunctionCall(word)
                        word == "TRUE" -> EvalValue.Bool(true)
                        word == "FALSE" -> EvalValue.Bool(false)
                        else -> resolveNamedScalar(word)
                    }
                }
                else -> EvalValue.Empty
            }
        }

        // Resolves a local LET variable or workbook Named Range (e.g., TAXRATE -> B2) as a scalar value
        private fun resolveNamedScalar(name: String): EvalValue {
            localVars.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.let { return it.value }
            val target = workbook.namedRanges.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
                ?: return EvalValue.Err("#NAME?")
            return if (target.contains(":")) {
                val parts = target.split(":")
                resolveRange(parts[0].trim(), parts[1].trim()).flatten().firstOrNull() ?: EvalValue.Empty
            } else {
                resolveSingleRef(target.trim())
            }
        }

        // Parses a function call argument list, natively handling Excel 2021 LET(...) bindings & ranges
        private fun parseFunctionCall(fnName: String): EvalValue {
            consume() // '('
            // MS Excel 2021 LET(name1, val1, [name2, val2, ...], calculation)
            if (fnName.equals("LET", ignoreCase = true)) {
                val savedVars = localVars.toMap()
                var lastResult: EvalValue = EvalValue.Err("#VALUE!")
                try {
                    while (peek().type != TokType.RPAREN && peek().type != TokType.EOF) {
                        // Look ahead: if current token is an identifier followed immediately by ',', it's a binding name
                        if (peek().type == TokType.IDENT && pos + 1 < tokens.size && tokens[pos + 1].type == TokType.COMMA) {
                            val varName = consume().text
                            consume() // ','
                            val boundVal = parseComparison()
                            localVars[varName] = boundVal
                            if (peek().type == TokType.COMMA) consume()
                        } else {
                            lastResult = parseComparison()
                            break
                        }
                    }
                    if (peek().type == TokType.RPAREN) consume()
                } finally {
                    localVars.clear()
                    localVars.putAll(savedVars)
                }
                return lastResult
            }
            val args = mutableListOf<Arg>()
            if (peek().type != TokType.RPAREN) {
                while (true) {
                    args.add(parseArgument())
                    if (peek().type == TokType.COMMA) {
                        consume()
                    } else {
                        break
                    }
                }
            }
            if (peek().type == TokType.RPAREN) consume()
            return executeFunction(fnName, args, currentSheetIdx)
        }

        // Parses a single argument, expanding `REF:REF` or a Named Range into a 2D Arg.Range matrix
        private fun parseArgument(): Arg {
            if (peek().type == TokType.REF && pos + 2 < tokens.size && tokens[pos + 1].type == TokType.COLON && tokens[pos + 2].type == TokType.REF) {
                val startRef = consume().text
                consume() // ':'
                val endRef = consume().text
                return resolveRange(startRef, endRef)
            }
            // Check if a standalone identifier matches a workbook Named Range pointing to a range (e.g., SUM(SALES))
            if (peek().type == TokType.IDENT && (pos + 1 >= tokens.size || tokens[pos + 1].type in listOf(TokType.COMMA, TokType.RPAREN))) {
                val candidate = workbook.namedRanges.entries.firstOrNull { it.key.equals(peek().text, ignoreCase = true) }?.value
                if (candidate != null && candidate.contains(":")) {
                    consume()
                    val parts = candidate.split(":")
                    return resolveRange(parts[0].trim(), parts[1].trim())
                }
            }
            return Arg.Scalar(parseComparison())
        }

        // Resolves a single cell reference (same-sheet, cross-sheet Sheet2!A1, or external '[Book]Sheet1'!A1)
        private fun resolveSingleRef(ref: String): EvalValue {
            val bangIdx = ref.lastIndexOf('!')
            return if (bangIdx >= 0) {
                val target = resolveTargetWorkbookAndSheet(ref.substring(0, bangIdx))
                    ?: return EvalValue.Err("#REF!")
                evaluateTargetCell(target.first, target.second, ref.substring(bangIdx + 1))
            } else {
                evaluateCell(currentSheetIdx, ref)
            }
        }

        // Expands an Excel range such as A1:C5, Sheet2!B2:D6, or '[Budget]Sheet1'!B2:B6 into a 2D matrix
        private fun resolveRange(startRef: String, endRef: String): Arg.Range {
            val bangIdx = startRef.lastIndexOf('!')
            val targetPair = if (bangIdx >= 0) {
                resolveTargetWorkbookAndSheet(startRef.substring(0, bangIdx))
            } else {
                workbook to currentSheetIdx
            }
            val startKey = if (bangIdx >= 0) startRef.substring(bangIdx + 1) else startRef
            val endKey = endRef.substringAfterLast('!')

            val p1 = SpreadsheetUtils.parseCellKey(startKey)
            val p2 = SpreadsheetUtils.parseCellKey(endKey)
            if (targetPair == null || targetPair.second < 0 || p1 == null || p2 == null) {
                return Arg.Range(listOf(listOf(EvalValue.Err("#REF!"))), currentSheetIdx)
            }
            val (targetWb, targetSheetIdx) = targetPair
            val rMin = min(p1.first, p2.first)
            val rMax = max(p1.first, p2.first)
            val cMin = min(p1.second, p2.second)
            val cMax = max(p1.second, p2.second)

            val matrix = (rMin..rMax).map { r ->
                (cMin..cMax).map { c ->
                    evaluateTargetCell(targetWb, targetSheetIdx, SpreadsheetUtils.toCellKey(r, c))
                }
            }
            return Arg.Range(matrix, targetSheetIdx)
        }
    }

    // Executes numeric binary operations with error propagation
    private fun numericBinaryOp(left: EvalValue, right: EvalValue, op: (Double, Double) -> Double): EvalValue {
        if (left is EvalValue.Err) return left
        if (right is EvalValue.Err) return right
        val a = left.toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
        val b = right.toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
        return EvalValue.Num(op(a, b))
    }

    // Compares two EvalValues according to Excel comparison rules (numeric vs case-insensitive text)
    private fun compareValues(left: EvalValue, right: EvalValue, op: String): EvalValue {
        if (left is EvalValue.Err) return left
        if (right is EvalValue.Err) return right
        val aNum = left.toDoubleOrNull()
        val bNum = right.toDoubleOrNull()
        val cmp = if (aNum != null && bNum != null && left !is EvalValue.Str && right !is EvalValue.Str) {
            aNum.compareTo(bNum)
        } else {
            left.asPlainString().compareTo(right.asPlainString(), ignoreCase = true)
        }
        val res = when (op) {
            "=" -> cmp == 0
            "<>" -> cmp != 0
            "<" -> cmp < 0
            "<=" -> cmp <= 0
            ">" -> cmp > 0
            ">=" -> cmp >= 0
            else -> false
        }
        return EvalValue.Bool(res)
    }

    // Extracts all numeric values from a list of scalar/range arguments (ignoring text inside ranges like Excel)
    private fun collectNumbers(args: List<Arg>): Pair<List<Double>, EvalValue.Err?> {
        val nums = mutableListOf<Double>()
        for (arg in args) {
            when (arg) {
                is Arg.Scalar -> {
                    if (arg.value is EvalValue.Err) return emptyList<Double>() to arg.value
                    arg.value.toDoubleOrNull()?.let { nums.add(it) }
                }
                is Arg.Range -> {
                    for (v in arg.flatten()) {
                        if (v is EvalValue.Err) return emptyList<Double>() to v
                        if (v is EvalValue.Num) nums.add(v.value)
                    }
                }
            }
        }
        return nums to null
    }

    // Flattens all arguments into a flat list of EvalValues
    private fun flattenAll(args: List<Arg>): List<EvalValue> =
        args.flatMap { when (it) { is Arg.Scalar -> listOf(it.value); is Arg.Range -> it.flatten() } }

    // Extracts a single scalar EvalValue at index i
    private fun scalarAt(args: List<Arg>, idx: Int): EvalValue =
        when (val a = args.getOrNull(idx)) {
            is Arg.Scalar -> a.value
            is Arg.Range -> a.matrix.firstOrNull()?.firstOrNull() ?: EvalValue.Empty
            null -> EvalValue.Empty
        }

    // Tests whether a cell value satisfies an Excel criterion string (e.g., ">50", "<=10", "<>0", "Over")
    private fun matchesCriterion(cellVal: EvalValue, criterion: EvalValue): Boolean {
        val critStr = criterion.asPlainString().trim()
        val ops = listOf(">=", "<=", "<>", ">", "<", "=")
        for (op in ops) {
            if (critStr.startsWith(op)) {
                val rhsRaw = critStr.substring(op.length).trim()
                val rhs = parseLiteral(rhsRaw)
                val cmp = compareValues(cellVal, rhs, op)
                return (cmp as? EvalValue.Bool)?.value == true
            }
        }
        return cellVal.asPlainString().equals(critStr, ignoreCase = true) ||
            (cellVal.toDoubleOrNull() != null && criterion.toDoubleOrNull() != null && cellVal.toDoubleOrNull() == criterion.toDoubleOrNull())
    }

    // Converts a Calendar date into an Excel serial date number (days since 1899-12-30)
    private fun calendarToSerial(cal: Calendar): Double =
        (cal.timeInMillis / 86400000.0) + 25569.0

    // Converts an Excel serial date number back into a Calendar instance
    private fun serialToCalendar(serial: Double): Calendar =
        Calendar.getInstance().apply {
            timeInMillis = ((serial - 25569.0) * 86400000.0).toLong()
        }

    // Dispatches all 75+ built-in MS Excel desktop functions
    private fun executeFunction(name: String, args: List<Arg>, sheetIndex: Int): EvalValue {
        return when (name) {
            // ---------- MATH & TRIG ----------
            "SUM" -> {
                val (nums, err) = collectNumbers(args)
                err ?: EvalValue.Num(nums.sum())
            }
            "PRODUCT" -> {
                val (nums, err) = collectNumbers(args)
                err ?: EvalValue.Num(if (nums.isEmpty()) 0.0 else nums.fold(1.0) { acc, v -> acc * v })
            }
            "SUMPRODUCT" -> {
                val lists = args.map { arg ->
                    when (arg) {
                        is Arg.Range -> arg.flatten().map { it.toDoubleOrNull() ?: 0.0 }
                        is Arg.Scalar -> listOf(arg.value.toDoubleOrNull() ?: 0.0)
                    }
                }
                if (lists.isEmpty()) EvalValue.Num(0.0)
                else {
                    val len = lists.minOf { it.size }
                    var total = 0.0
                    for (i in 0 until len) {
                        var prod = 1.0
                        for (l in lists) prod *= l[i]
                        total += prod
                    }
                    EvalValue.Num(total)
                }
            }
            "SUMIF" -> {
                val range = (args.getOrNull(0) as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val criteria = scalarAt(args, 1)
                val sumRange = (args.getOrNull(2) as? Arg.Range)?.flatten() ?: range
                var sum = 0.0
                for (i in range.indices) {
                    if (matchesCriterion(range[i], criteria)) {
                        sum += sumRange.getOrNull(i)?.toDoubleOrNull() ?: 0.0
                    }
                }
                EvalValue.Num(sum)
            }
            "SUMIFS" -> {
                val sumRange = (args.getOrNull(0) as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                var sum = 0.0
                for (i in sumRange.indices) {
                    var ok = true
                    var p = 1
                    while (p + 1 < args.size) {
                        val cRange = (args[p] as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                        val crit = scalarAt(args, p + 1)
                        if (!matchesCriterion(cRange.getOrElse(i) { EvalValue.Empty }, crit)) {
                            ok = false; break
                        }
                        p += 2
                    }
                    if (ok) sum += sumRange[i].toDoubleOrNull() ?: 0.0
                }
                EvalValue.Num(sum)
            }
            "ABS" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(abs(it)) } ?: EvalValue.Err("#VALUE!")
            "ROUND" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val d = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 0
                val factor = 10.0.pow(d)
                EvalValue.Num(round(v * factor) / factor)
            }
            "ROUNDUP" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val d = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 0
                val factor = 10.0.pow(d)
                EvalValue.Num((if (v >= 0) ceil(v * factor) else floor(v * factor)) / factor)
            }
            "ROUNDDOWN", "TRUNC" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val d = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 0
                val factor = 10.0.pow(d)
                EvalValue.Num(truncate(v * factor) / factor)
            }
            "INT" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(floor(it)) } ?: EvalValue.Err("#VALUE!")
            "MOD" -> {
                val a = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val b = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (b == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(a - b * floor(a / b))
            }
            "POWER" -> {
                val a = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val b = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                EvalValue.Num(a.pow(b))
            }
            "SQRT" -> {
                val a = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (a < 0) EvalValue.Err("#NUM!") else EvalValue.Num(sqrt(a))
            }
            "CEILING" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val s = scalarAt(args, 1).toDoubleOrNull() ?: 1.0
                if (s == 0.0) EvalValue.Num(0.0) else EvalValue.Num(ceil(v / s) * s)
            }
            "FLOOR" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val s = scalarAt(args, 1).toDoubleOrNull() ?: 1.0
                if (s == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(floor(v / s) * s)
            }
            "SIGN" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(sign(it)) } ?: EvalValue.Err("#VALUE!")
            "PI" -> EvalValue.Num(PI)
            "EXP" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(exp(it)) } ?: EvalValue.Err("#VALUE!")
            "LN" -> scalarAt(args, 0).toDoubleOrNull()?.let { if (it <= 0) EvalValue.Err("#NUM!") else EvalValue.Num(ln(it)) } ?: EvalValue.Err("#VALUE!")
            "LOG10" -> scalarAt(args, 0).toDoubleOrNull()?.let { if (it <= 0) EvalValue.Err("#NUM!") else EvalValue.Num(log10(it)) } ?: EvalValue.Err("#VALUE!")
            "LOG" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val base = scalarAt(args, 1).toDoubleOrNull() ?: 10.0
                if (v <= 0 || base <= 0 || base == 1.0) EvalValue.Err("#NUM!") else EvalValue.Num(log(v, base))
            }
            "SIN" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(sin(it)) } ?: EvalValue.Err("#VALUE!")
            "COS" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(cos(it)) } ?: EvalValue.Err("#VALUE!")
            "TAN" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(tan(it)) } ?: EvalValue.Err("#VALUE!")
            "RAND" -> EvalValue.Num(Random.nextDouble())
            "RANDBETWEEN" -> {
                val lo = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val hi = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (lo > hi) EvalValue.Err("#NUM!") else EvalValue.Num(Random.nextInt(lo, hi + 1).toDouble())
            }

            // ---------- STATISTICAL & COUNTING ----------
            "AVERAGE" -> {
                val (nums, err) = collectNumbers(args)
                err ?: if (nums.isEmpty()) EvalValue.Err("#DIV/0!") else EvalValue.Num(nums.average())
            }
            "AVERAGEIF" -> {
                val range = (args.getOrNull(0) as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val crit = scalarAt(args, 1)
                val avgRange = (args.getOrNull(2) as? Arg.Range)?.flatten() ?: range
                val matched = range.indices.mapNotNull { i ->
                    if (matchesCriterion(range[i], crit)) avgRange.getOrNull(i)?.toDoubleOrNull() else null
                }
                if (matched.isEmpty()) EvalValue.Err("#DIV/0!") else EvalValue.Num(matched.average())
            }
            "MEDIAN" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                if (nums.isEmpty()) return EvalValue.Err("#NUM!")
                val s = nums.sorted()
                val m = s.size / 2
                EvalValue.Num(if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2.0)
            }
            "MODE" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                val top = nums.groupingBy { it }.eachCount().maxByOrNull { it.value }
                if (top == null || top.value < 2) EvalValue.Err("#N/A") else EvalValue.Num(top.key)
            }
            "MIN" -> {
                val (nums, err) = collectNumbers(args)
                err ?: EvalValue.Num(nums.minOrNull() ?: 0.0)
            }
            "MAX" -> {
                val (nums, err) = collectNumbers(args)
                err ?: EvalValue.Num(nums.maxOrNull() ?: 0.0)
            }
            "COUNT" -> {
                val (nums, _) = collectNumbers(args)
                EvalValue.Num(nums.size.toDouble())
            }
            "COUNTA" -> EvalValue.Num(flattenAll(args).count { it !is EvalValue.Empty && it.asPlainString().isNotEmpty() }.toDouble())
            "COUNTBLANK" -> EvalValue.Num(flattenAll(args).count { it is EvalValue.Empty || it.asPlainString().isEmpty() }.toDouble())
            "COUNTIF" -> {
                val range = (args.getOrNull(0) as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val crit = scalarAt(args, 1)
                EvalValue.Num(range.count { matchesCriterion(it, crit) }.toDouble())
            }
            "COUNTIFS" -> {
                val first = (args.getOrNull(0) as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                var count = 0
                for (i in first.indices) {
                    var ok = true
                    var p = 0
                    while (p + 1 < args.size) {
                        val cRange = (args[p] as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                        val crit = scalarAt(args, p + 1)
                        if (!matchesCriterion(cRange.getOrElse(i) { EvalValue.Empty }, crit)) {
                            ok = false; break
                        }
                        p += 2
                    }
                    if (ok) count++
                }
                EvalValue.Num(count.toDouble())
            }
            "STDEV", "STDEV.S" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                if (nums.size < 2) return EvalValue.Err("#DIV/0!")
                val mean = nums.average()
                val variance = nums.sumOf { (it - mean).pow(2) } / (nums.size - 1)
                EvalValue.Num(sqrt(variance))
            }
            "VAR", "VAR.S" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                if (nums.size < 2) return EvalValue.Err("#DIV/0!")
                val mean = nums.average()
                EvalValue.Num(nums.sumOf { (it - mean).pow(2) } / (nums.size - 1))
            }
            "LARGE" -> {
                val (nums, err) = collectNumbers(args.take(1))
                if (err != null) return err
                val k = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val sorted = nums.sortedDescending()
                sorted.getOrNull(k - 1)?.let { EvalValue.Num(it) } ?: EvalValue.Err("#NUM!")
            }
            "SMALL" -> {
                val (nums, err) = collectNumbers(args.take(1))
                if (err != null) return err
                val k = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val sorted = nums.sorted()
                sorted.getOrNull(k - 1)?.let { EvalValue.Num(it) } ?: EvalValue.Err("#NUM!")
            }
            "RANK" -> {
                val target = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val (nums, err) = collectNumbers(listOfNotNull(args.getOrNull(1)))
                if (err != null) return err
                val asc = (scalarAt(args, 2).toDoubleOrNull() ?: 0.0) != 0.0
                val sorted = if (asc) nums.sorted() else nums.sortedDescending()
                val idx = sorted.indexOfFirst { it == target }
                if (idx < 0) EvalValue.Err("#N/A") else EvalValue.Num((idx + 1).toDouble())
            }

            // ---------- LOGICAL & INFO ----------
            "IF" -> {
                val cond = scalarAt(args, 0)
                if (cond is EvalValue.Err) return cond
                val isTrue = cond.toBooleanOrNull() ?: return EvalValue.Err("#VALUE!")
                if (isTrue) scalarAt(args, 1) else if (args.size > 2) scalarAt(args, 2) else EvalValue.Bool(false)
            }
            "IFS" -> {
                var i = 0
                while (i + 1 < args.size) {
                    val cond = scalarAt(args, i)
                    if (cond is EvalValue.Err) return cond
                    if (cond.toBooleanOrNull() == true) return scalarAt(args, i + 1)
                    i += 2
                }
                EvalValue.Err("#N/A")
            }
            "IFERROR" -> {
                val v = scalarAt(args, 0)
                if (v is EvalValue.Err) scalarAt(args, 1) else v
            }
            "IFNA" -> {
                val v = scalarAt(args, 0)
                if (v is EvalValue.Err && v.code == "#N/A") scalarAt(args, 1) else v
            }
            "AND" -> {
                val bools = flattenAll(args).mapNotNull { it.toBooleanOrNull() }
                if (bools.isEmpty()) EvalValue.Err("#VALUE!") else EvalValue.Bool(bools.all { it })
            }
            "OR" -> {
                val bools = flattenAll(args).mapNotNull { it.toBooleanOrNull() }
                if (bools.isEmpty()) EvalValue.Err("#VALUE!") else EvalValue.Bool(bools.any { it })
            }
            "XOR" -> {
                val bools = flattenAll(args).mapNotNull { it.toBooleanOrNull() }
                if (bools.isEmpty()) EvalValue.Err("#VALUE!") else EvalValue.Bool(bools.count { it } % 2 == 1)
            }
            "NOT" -> scalarAt(args, 0).toBooleanOrNull()?.let { EvalValue.Bool(!it) } ?: EvalValue.Err("#VALUE!")
            "TRUE" -> EvalValue.Bool(true)
            "FALSE" -> EvalValue.Bool(false)
            "SWITCH" -> {
                val exprVal = scalarAt(args, 0)
                var i = 1
                while (i + 1 < args.size) {
                    if (matchesCriterion(exprVal, scalarAt(args, i))) return scalarAt(args, i + 1)
                    i += 2
                }
                if (i < args.size) scalarAt(args, i) else EvalValue.Err("#N/A")
            }
            "ISBLANK" -> EvalValue.Bool(scalarAt(args, 0) is EvalValue.Empty)
            "ISNUMBER" -> EvalValue.Bool(scalarAt(args, 0) is EvalValue.Num)
            "ISTEXT" -> EvalValue.Bool(scalarAt(args, 0) is EvalValue.Str)
            "ISERROR" -> EvalValue.Bool(scalarAt(args, 0) is EvalValue.Err)
            "ISNA" -> {
                val v = scalarAt(args, 0)
                EvalValue.Bool(v is EvalValue.Err && v.code == "#N/A")
            }

            // ---------- LOOKUP & REFERENCE ----------
            "VLOOKUP" -> {
                val lookup = scalarAt(args, 0)
                val table = (args.getOrNull(1) as? Arg.Range)?.matrix ?: return EvalValue.Err("#VALUE!")
                val colIdx = (scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")) - 1
                val approx = scalarAt(args, 3).toBooleanOrNull() ?: true
                if (colIdx < 0) return EvalValue.Err("#VALUE!")
                for (row in table) {
                    val keyCell = row.firstOrNull() ?: continue
                    if (matchesCriterion(keyCell, lookup)) {
                        return row.getOrNull(colIdx) ?: EvalValue.Err("#REF!")
                    }
                }
                if (approx) {
                    val numLookup = lookup.toDoubleOrNull()
                    if (numLookup != null) {
                        var bestRow: List<EvalValue>? = null
                        for (row in table) {
                            val k = row.firstOrNull()?.toDoubleOrNull() ?: continue
                            if (k <= numLookup) bestRow = row
                        }
                        if (bestRow != null) return bestRow.getOrNull(colIdx) ?: EvalValue.Err("#REF!")
                    }
                }
                EvalValue.Err("#N/A")
            }
            "HLOOKUP" -> {
                val lookup = scalarAt(args, 0)
                val table = (args.getOrNull(1) as? Arg.Range)?.matrix ?: return EvalValue.Err("#VALUE!")
                val rowIdx = (scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")) - 1
                val topRow = table.firstOrNull() ?: return EvalValue.Err("#N/A")
                val foundCol = topRow.indexOfFirst { matchesCriterion(it, lookup) }
                if (foundCol < 0) EvalValue.Err("#N/A") else table.getOrNull(rowIdx)?.getOrNull(foundCol) ?: EvalValue.Err("#REF!")
            }
            "XLOOKUP" -> {
                val lookup = scalarAt(args, 0)
                val searchArr = (args.getOrNull(1) as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val returnArr = (args.getOrNull(2) as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val fallback = if (args.size > 3) scalarAt(args, 3) else EvalValue.Err("#N/A")
                val idx = searchArr.indexOfFirst { matchesCriterion(it, lookup) }
                if (idx >= 0) returnArr.getOrElse(idx) { fallback } else fallback
            }
            "INDEX" -> {
                val matrix = (args.getOrNull(0) as? Arg.Range)?.matrix ?: return EvalValue.Err("#VALUE!")
                val r = (scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 1) - 1
                val c = (scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: 1) - 1
                matrix.getOrNull(r)?.getOrNull(c) ?: EvalValue.Err("#REF!")
            }
            "MATCH" -> {
                val lookup = scalarAt(args, 0)
                val arr = (args.getOrNull(1) as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val idx = arr.indexOfFirst { matchesCriterion(it, lookup) }
                if (idx < 0) EvalValue.Err("#N/A") else EvalValue.Num((idx + 1).toDouble())
            }
            "CHOOSE" -> {
                val idx = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (idx < 1 || idx >= args.size) EvalValue.Err("#VALUE!") else scalarAt(args, idx)
            }
            "ROWS" -> {
                val matrix = (args.getOrNull(0) as? Arg.Range)?.matrix ?: return EvalValue.Num(1.0)
                EvalValue.Num(matrix.size.toDouble())
            }
            "COLUMNS" -> {
                val matrix = (args.getOrNull(0) as? Arg.Range)?.matrix ?: return EvalValue.Num(1.0)
                EvalValue.Num((matrix.firstOrNull()?.size ?: 1).toDouble())
            }

            // ---------- TEXT ----------
            "CONCAT", "CONCATENATE" -> EvalValue.Str(flattenAll(args).joinToString("") { it.asPlainString() })
            "TEXTJOIN" -> {
                val delim = scalarAt(args, 0).asPlainString()
                val ignoreEmpty = scalarAt(args, 1).toBooleanOrNull() ?: true
                val parts = flattenAll(args.drop(2)).map { it.asPlainString() }.filter { !ignoreEmpty || it.isNotEmpty() }
                EvalValue.Str(parts.joinToString(delim))
            }
            "LEFT" -> {
                val s = scalarAt(args, 0).asPlainString()
                val n = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 1
                EvalValue.Str(s.take(n.coerceAtLeast(0)))
            }
            "RIGHT" -> {
                val s = scalarAt(args, 0).asPlainString()
                val n = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 1
                EvalValue.Str(s.takeLast(n.coerceAtLeast(0)))
            }
            "MID" -> {
                val s = scalarAt(args, 0).asPlainString()
                val start = (scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 1) - 1
                val len = scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: 0
                if (start < 0 || start >= s.length) EvalValue.Str("")
                else EvalValue.Str(s.substring(start, (start + len).coerceAtMost(s.length)))
            }
            "LEN" -> EvalValue.Num(scalarAt(args, 0).asPlainString().length.toDouble())
            "UPPER" -> EvalValue.Str(scalarAt(args, 0).asPlainString().uppercase(Locale.getDefault()))
            "LOWER" -> EvalValue.Str(scalarAt(args, 0).asPlainString().lowercase(Locale.getDefault()))
            "PROPER" -> {
                val s = scalarAt(args, 0).asPlainString()
                val result = buildString {
                    var cap = true
                    for (ch in s) {
                        if (!ch.isLetter()) { append(ch); cap = true }
                        else { append(if (cap) ch.uppercaseChar() else ch.lowercaseChar()); cap = false }
                    }
                }
                EvalValue.Str(result)
            }
            "TRIM" -> EvalValue.Str(scalarAt(args, 0).asPlainString().trim().replace(Regex("\\s+"), " "))
            "SUBSTITUTE" -> {
                val s = scalarAt(args, 0).asPlainString()
                val old = scalarAt(args, 1).asPlainString()
                val rep = scalarAt(args, 2).asPlainString()
                EvalValue.Str(if (old.isEmpty()) s else s.replace(old, rep))
            }
            "FIND" -> {
                val needle = scalarAt(args, 0).asPlainString()
                val hay = scalarAt(args, 1).asPlainString()
                val start = ((scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: 1) - 1).coerceAtLeast(0)
                val idx = hay.indexOf(needle, startIndex = start, ignoreCase = false)
                if (idx < 0) EvalValue.Err("#VALUE!") else EvalValue.Num((idx + 1).toDouble())
            }
            "SEARCH" -> {
                val needle = scalarAt(args, 0).asPlainString()
                val hay = scalarAt(args, 1).asPlainString()
                val start = ((scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: 1) - 1).coerceAtLeast(0)
                val idx = hay.indexOf(needle, startIndex = start, ignoreCase = true)
                if (idx < 0) EvalValue.Err("#VALUE!") else EvalValue.Num((idx + 1).toDouble())
            }
            "REPT" -> {
                val s = scalarAt(args, 0).asPlainString()
                val n = (scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 0).coerceIn(0, 500)
                EvalValue.Str(s.repeat(n))
            }
            "EXACT" -> EvalValue.Bool(scalarAt(args, 0).asPlainString() == scalarAt(args, 1).asPlainString())
            "VALUE" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(it) } ?: EvalValue.Err("#VALUE!")

            // ---------- DATE & TIME ----------
            "TODAY" -> {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                EvalValue.Num(floor(calendarToSerial(cal)))
            }
            "NOW" -> EvalValue.Num(calendarToSerial(Calendar.getInstance()))
            "DATE" -> {
                val y = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val m = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val d = scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val cal = Calendar.getInstance().apply { set(y, m - 1, d, 0, 0, 0); set(Calendar.MILLISECOND, 0) }
                EvalValue.Num(floor(calendarToSerial(cal)))
            }
            "YEAR" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(serialToCalendar(it).get(Calendar.YEAR).toDouble()) } ?: EvalValue.Err("#VALUE!")
            "MONTH" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num((serialToCalendar(it).get(Calendar.MONTH) + 1).toDouble()) } ?: EvalValue.Err("#VALUE!")
            "DAY" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(serialToCalendar(it).get(Calendar.DAY_OF_MONTH).toDouble()) } ?: EvalValue.Err("#VALUE!")
            "WEEKDAY" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(serialToCalendar(it).get(Calendar.DAY_OF_WEEK).toDouble()) } ?: EvalValue.Err("#VALUE!")

            // ---------- FINANCIAL ----------
            "PMT" -> {
                val rate = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val nper = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val pv = scalarAt(args, 2).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val fv = scalarAt(args, 3).toDoubleOrNull() ?: 0.0
                if (nper == 0.0) return EvalValue.Err("#DIV/0!")
                val pmt = if (rate == 0.0) -(pv + fv) / nper
                else {
                    val pvif = (1.0 + rate).pow(nper)
                    -(rate * (pv * pvif + fv)) / (pvif - 1.0)
                }
                EvalValue.Num(pmt)
            }
            "FV" -> {
                val rate = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val nper = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val pmt = scalarAt(args, 2).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val pv = scalarAt(args, 3).toDoubleOrNull() ?: 0.0
                val fv = if (rate == 0.0) -(pv + pmt * nper)
                else {
                    val factor = (1.0 + rate).pow(nper)
                    -(pv * factor + pmt * (factor - 1.0) / rate)
                }
                EvalValue.Num(fv)
            }
            "PV" -> {
                val rate = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val nper = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val pmt = scalarAt(args, 2).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val fv = scalarAt(args, 3).toDoubleOrNull() ?: 0.0
                val pv = if (rate == 0.0) -(fv + pmt * nper)
                else {
                    val factor = (1.0 + rate).pow(nper)
                    -(fv + pmt * (factor - 1.0) / rate) / factor
                }
                EvalValue.Num(pv)
            }
            "NPV" -> {
                val rate = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val (flows, err) = collectNumbers(args.drop(1))
                if (err != null) return err
                var npv = 0.0
                flows.forEachIndexed { idx, cf -> npv += cf / (1.0 + rate).pow(idx + 1) }
                EvalValue.Num(npv)
            }
            "SLN" -> {
                val cost = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val salvage = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val life = scalarAt(args, 2).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (life == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num((cost - salvage) / life)
            }

            // ---------- EXTENDED DESKTOP EXCEL FORMULAS (100+ SUITE) ----------
            "DEGREES" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(Math.toDegrees(it)) } ?: EvalValue.Err("#VALUE!")
            "RADIANS" -> scalarAt(args, 0).toDoubleOrNull()?.let { EvalValue.Num(Math.toRadians(it)) } ?: EvalValue.Err("#VALUE!")
            "FACT" -> {
                val n = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (n < 0 || n > 170) EvalValue.Err("#NUM!") else {
                    var r = 1.0; for (k in 2..n) r *= k; EvalValue.Num(r)
                }
            }
            "COMBIN" -> {
                val n = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val k = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (k < 0 || n < 0 || k > n) EvalValue.Err("#NUM!") else {
                    val m = min(k, n - k)
                    var res = 1.0
                    for (i in 1..m) res = res * (n - m + i) / i
                    EvalValue.Num(res)
                }
            }
            "GCD" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                fun gcd(a: Long, b: Long): Long = if (b == 0L) abs(a) else gcd(b, a % b)
                val ints = nums.map { abs(it.toLong()) }
                if (ints.isEmpty()) EvalValue.Err("#VALUE!") else EvalValue.Num(ints.reduce { acc, v -> gcd(acc, v) }.toDouble())
            }
            "LCM" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                fun gcd(a: Long, b: Long): Long = if (b == 0L) abs(a) else gcd(b, a % b)
                val ints = nums.map { abs(it.toLong()) }
                if (ints.isEmpty()) EvalValue.Err("#VALUE!")
                else if (ints.any { it == 0L }) EvalValue.Num(0.0)
                else EvalValue.Num(ints.reduce { acc, v -> (acc / gcd(acc, v)) * v }.toDouble())
            }
            "MROUND" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val m = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (m == 0.0) EvalValue.Num(0.0) else EvalValue.Num(round(v / m) * m)
            }
            "EVEN" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val c = ceil(abs(v) / 2.0) * 2.0
                EvalValue.Num(if (v < 0) -c else c)
            }
            "ODD" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (v == 0.0) EvalValue.Num(1.0) else {
                    var i = ceil(abs(v)).toLong()
                    if (i % 2L == 0L) i++
                    EvalValue.Num(if (v < 0) -i.toDouble() else i.toDouble())
                }
            }
            "SUMSQ" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                EvalValue.Num(nums.sumOf { it * it })
            }
            "DEC2BIN" -> {
                val n = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                EvalValue.Str(Integer.toBinaryString(n))
            }
            "BIN2DEC" -> {
                val s = scalarAt(args, 0).asPlainString().trim()
                s.toIntOrNull(2)?.let { EvalValue.Num(it.toDouble()) } ?: EvalValue.Err("#NUM!")
            }
            "ROMAN" -> {
                var n = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (n !in 1..3999) EvalValue.Err("#VALUE!") else {
                    val vals = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
                    val syms = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
                    val sb = StringBuilder()
                    for (i in vals.indices) { while (n >= vals[i]) { n -= vals[i]; sb.append(syms[i]) } }
                    EvalValue.Str(sb.toString())
                }
            }
            "DAYS" -> {
                val end = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val start = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                EvalValue.Num(floor(end) - floor(start))
            }
            "EDATE" -> {
                val start = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val months = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val cal = serialToCalendar(start).apply { add(Calendar.MONTH, months) }
                EvalValue.Num(floor(calendarToSerial(cal)))
            }
            "EOMONTH" -> {
                val start = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val months = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val cal = serialToCalendar(start).apply {
                    add(Calendar.MONTH, months)
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                EvalValue.Num(floor(calendarToSerial(cal)))
            }
            "NETWORKDAYS" -> {
                val s = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val e = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val startDay = floor(min(s, e)).toInt()
                val endDay = floor(max(s, e)).toInt()
                var work = 0
                for (d in startDay..endDay) {
                    val dow = serialToCalendar(d.toDouble()).get(Calendar.DAY_OF_WEEK)
                    if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) work++
                }
                EvalValue.Num(if (e >= s) work.toDouble() else -work.toDouble())
            }
            "PERCENTILE" -> {
                val (nums, err) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                if (err != null) return err
                val k = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (nums.isEmpty() || k < 0.0 || k > 1.0) EvalValue.Err("#NUM!") else {
                    val sorted = nums.sorted()
                    val posIdx = k * (sorted.size - 1)
                    val lo = floor(posIdx).toInt()
                    val hi = ceil(posIdx).toInt()
                    val frac = posIdx - lo
                    EvalValue.Num(sorted[lo] + frac * (sorted[hi] - sorted[lo]))
                }
            }
            "CORREL" -> {
                val (xs, e1) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                val (ys, e2) = collectNumbers(listOfNotNull(args.getOrNull(1)))
                if (e1 != null) return e1; if (e2 != null) return e2
                val len = min(xs.size, ys.size)
                if (len < 2) EvalValue.Err("#DIV/0!") else {
                    val mx = xs.take(len).average(); val my = ys.take(len).average()
                    var num = 0.0; var dx = 0.0; var dy = 0.0
                    for (i in 0 until len) {
                        val ax = xs[i] - mx; val ay = ys[i] - my
                        num += ax * ay; dx += ax * ax; dy += ay * ay
                    }
                    val denom = sqrt(dx * dy)
                    if (denom == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(num / denom)
                }
            }
            "IRR" -> {
                val (flows, err) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                if (err != null) return err
                var guess = scalarAt(args, 1).toDoubleOrNull() ?: 0.1
                if (flows.size < 2) return EvalValue.Err("#NUM!")
                // Newton-Raphson solver for Internal Rate of Return
                for (iter in 0 until 80) {
                    var npv = 0.0; var dNpv = 0.0
                    flows.forEachIndexed { t, cf ->
                        val denom = (1.0 + guess).pow(t)
                        npv += cf / denom
                        if (t > 0) dNpv -= t * cf / (1.0 + guess).pow(t + 1)
                    }
                    if (abs(dNpv) < 1e-12) break
                    val next = guess - npv / dNpv
                    if (abs(next - guess) < 1e-7) { guess = next; break }
                    guess = next
                }
                if (guess.isNaN() || guess.isInfinite()) EvalValue.Err("#NUM!") else EvalValue.Num(guess)
            }
            "NPER" -> {
                val rate = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val pmt = scalarAt(args, 1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val pv = scalarAt(args, 2).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val fv = scalarAt(args, 3).toDoubleOrNull() ?: 0.0
                if (rate == 0.0) {
                    if (pmt == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(-(pv + fv) / pmt)
                } else {
                    val num = pmt - fv * rate
                    val den = pv * rate + pmt
                    if (num / den <= 0.0) EvalValue.Err("#NUM!") else EvalValue.Num(ln(num / den) / ln(1.0 + rate))
                }
            }
            "REPLACE" -> {
                val old = scalarAt(args, 0).asPlainString()
                val start = ((scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 1) - 1).coerceIn(0, old.length)
                val count = (scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: 0).coerceAtLeast(0)
                val rep = scalarAt(args, 3).asPlainString()
                val end = (start + count).coerceAtMost(old.length)
                EvalValue.Str(old.substring(0, start) + rep + old.substring(end))
            }
            "CHAR" -> {
                val code = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (code !in 1..255) EvalValue.Err("#VALUE!") else EvalValue.Str(code.toChar().toString())
            }
            "CODE" -> {
                val s = scalarAt(args, 0).asPlainString()
                if (s.isEmpty()) EvalValue.Err("#VALUE!") else EvalValue.Num(s[0].code.toDouble())
            }
            "FIXED" -> {
                val v = scalarAt(args, 0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val dec = (scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 2).coerceIn(0, 6)
                val pattern = if (dec > 0) "#,##0." + "0".repeat(dec) else "#,##0"
                EvalValue.Str(java.text.DecimalFormat(pattern).format(v))
            }
            "UNIQUE" -> {
                val items = flattenAll(args)
                    .filter { it !is EvalValue.Empty && it.asPlainString().isNotBlank() }
                    .map { it.asPlainString() }
                    .distinct()
                EvalValue.Str(items.joinToString(", "))
            }
            "COUNTUNIQUE" -> {
                val count = flattenAll(args)
                    .filter { it !is EvalValue.Empty && it.asPlainString().isNotBlank() }
                    .map { it.asPlainString().lowercase(Locale.US) }
                    .distinct()
                    .size
                EvalValue.Num(count.toDouble())
            }
            "UNICHAR" -> {
                val cp = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (cp < 1 || !Character.isValidCodePoint(cp)) EvalValue.Err("#VALUE!")
                else EvalValue.Str(String(Character.toChars(cp)))
            }
            "UNICODE" -> {
                val s = scalarAt(args, 0).asPlainString()
                if (s.isEmpty()) EvalValue.Err("#VALUE!")
                else EvalValue.Num(s.codePointAt(0).toDouble())
            }

            else -> {
                val mappedArgs = args.map {
                    when (it) {
                        is Arg.Scalar -> FormulaArg.Scalar(it.value)
                        is Arg.Range -> FormulaArg.Range(it.matrix, it.sheetIndex)
                    }
                }
                FormulaEngine2021.evaluate(
                    name = name,
                    args = mappedArgs,
                    resolveIndirect = { refStr ->
                        val bangIdx = refStr.lastIndexOf('!')
                        if (bangIdx >= 0) {
                            val target = resolveTargetWorkbookAndSheet(refStr.substring(0, bangIdx))
                            if (target == null) EvalValue.Err("#REF!")
                            else evaluateTargetCell(target.first, target.second, refStr.substring(bangIdx + 1))
                        } else {
                            evaluateCell(sheetIndex, refStr)
                        }
                    },
                    matchesCriterion = ::matchesCriterion,
                    serialToCalendar = ::serialToCalendar,
                    calendarToSerial = ::calendarToSerial
                )
            }
        }
    }

    companion object {
        // Evaluates all non-empty cells in a single worksheet into a fast lookup map of (cellKey -> EvalValue)
        fun evaluateWorksheet(
            workbook: SheetWorkbook,
            sheetIndex: Int,
            externalWorkbooks: Map<String, SheetWorkbook> = emptyMap()
        ): Map<String, EvalValue> {
            val engine = FormulaEngine(workbook, externalWorkbooks)
            val sheet = workbook.sheets.getOrNull(sheetIndex) ?: return emptyMap()
            val out = mutableMapOf<String, EvalValue>()
            for (key in sheet.cells.keys) {
                out[key] = engine.evaluateCell(sheetIndex, key)
            }
            return out
        }

        // Checks whether a cell's evaluated value matches any conditional formatting rule on its column
        fun matchConditionalRule(
            sheet: Worksheet,
            col: Int,
            value: EvalValue
        ): Pair<String, String>? {
            for (rule in sheet.conditionalRules) {
                if (rule.colIndex != -1 && rule.colIndex != col) continue
                val numVal = value.toDoubleOrNull()
                val numThresh = rule.threshold.toDoubleOrNull()
                val matched = when (rule.operator) {
                    ">" -> numVal != null && numThresh != null && numVal > numThresh
                    "<" -> numVal != null && numThresh != null && numVal < numThresh
                    ">=" -> numVal != null && numThresh != null && numVal >= numThresh
                    "<=" -> numVal != null && numThresh != null && numVal <= numThresh
                    "=" -> value.asPlainString().equals(rule.threshold, ignoreCase = true) ||
                        (numVal != null && numThresh != null && numVal == numThresh)
                    "CONTAINS" -> value.asPlainString().contains(rule.threshold, ignoreCase = true)
                    else -> false
                }
                if (matched) return rule.fillHex to rule.textHex
            }
            return null
        }
    }
}
