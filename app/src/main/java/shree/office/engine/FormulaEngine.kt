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

    // Dynamic array spill maps populated whenever a formula returns EvalValue.Matrix (key = "sheetIndex!CELLKEY")
    private val spilledValues = mutableMapOf<String, EvalValue>()
    private val spillOwners = mutableMapOf<String, String>() // childCacheId -> anchorCacheId
    private val spillRects = mutableMapOf<String, SpillRect>() // anchorCacheId -> SpillRect (1 sheet scope)
    private val rawFormulas = mutableMapOf<String, String>()

    // Sub-engines for external open workbooks so cross-file formula chains evaluate once and stay cached
    private val externalEngines = mutableMapOf<SheetWorkbook, FormulaEngine>()

    // Active recursion stack used to detect circular references cleanly (#CYCLE!)
    private val evaluating = mutableSetOf<String>()

    // Evaluates a specific cell by (sheetIndex, cellKey) and returns its typed EvalValue (unwrapping Matrix for scalar display unless raw)
    fun evaluateCell(sheetIndex: Int, cellKey: String): EvalValue = evaluateCellInternal(sheetIndex, cellKey, unwrapMatrix = true)

    // Evaluates a cell returning the full EvalValue including EvalValue.Matrix for spill anchors or `#` spill range refs
    internal fun evaluateCellRaw(sheetIndex: Int, cellKey: String): EvalValue = evaluateCellInternal(sheetIndex, cellKey, unwrapMatrix = false)

    private fun evaluateCellInternal(sheetIndex: Int, cellKey: String, unwrapMatrix: Boolean): EvalValue {
        val sheet = workbook.sheets.getOrNull(sheetIndex) ?: return EvalValue.Err("#REF!")
        val normalizedKey = cellKey.uppercase(Locale.US).replace("$", "")
        val cacheId = "$sheetIndex!$normalizedKey"
        cache[cacheId]?.let { cached ->
            return if (unwrapMatrix && cached is EvalValue.Matrix) cached.topLeft() else cached
        }
        if (cacheId in evaluating) return EvalValue.Err("#CYCLE!")

        val cell = sheet.cells[normalizedKey]
        val raw = cell?.rawValue?.trim().orEmpty()
        if (raw.isEmpty()) {
            // Check if this empty cell is occupied by a live dynamic array spill
            val spilled = spilledValues[cacheId]
            return if (spilled != null) spilled else EvalValue.Empty
        }

        if (raw.startsWith("=")) rawFormulas[cacheId] = raw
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
        if (result is EvalValue.Matrix) {
            registerSpill(sheetIndex, normalizedKey, result)
            val updated = cache[cacheId] ?: result
            return if (unwrapMatrix && updated is EvalValue.Matrix) updated.topLeft() else updated
        }
        return result
    }

    // Registers a 2D EvalValue.Matrix spill starting at anchorKey, checking for #SPILL! collisions against non-empty cells
    private fun registerSpill(sheetIndex: Int, anchorKey: String, matrix: EvalValue.Matrix) {
        val sheet = workbook.sheets.getOrNull(sheetIndex) ?: return
        val anchorPos = SpreadsheetUtils.parseCellKey(anchorKey) ?: return
        val anchorCacheId = "$sheetIndex!$anchorKey"
        val rCount = matrix.rowCount
        val cCount = matrix.colCount
        if (rCount <= 1 && cCount <= 1) return

        // Check every target spill cell (except anchor) for obstruction by authored data or another spill
        for (dr in 0 until rCount) {
            for (dc in 0 until cCount) {
                if (dr == 0 && dc == 0) continue
                val tr = anchorPos.first + dr
                val tc = anchorPos.second + dc
                val tKey = SpreadsheetUtils.toCellKey(tr, tc)
                val tCacheId = "$sheetIndex!$tKey"
                val blockerRaw = sheet.cells[tKey]?.rawValue?.trim().orEmpty()
                val existingOwner = spillOwners[tCacheId]
                if (blockerRaw.isNotEmpty() || (existingOwner != null && existingOwner != anchorCacheId)) {
                    cache[anchorCacheId] = EvalValue.Err("#SPILL!")
                    return
                }
            }
        }

        // No collisions — commit spilled child values and ownership rectangle
        for (dr in 0 until rCount) {
            for (dc in 0 until cCount) {
                if (dr == 0 && dc == 0) continue
                val tr = anchorPos.first + dr
                val tc = anchorPos.second + dc
                val tKey = SpreadsheetUtils.toCellKey(tr, tc)
                val tCacheId = "$sheetIndex!$tKey"
                val v = matrix.rows.getOrNull(dr)?.getOrNull(dc) ?: EvalValue.Empty
                spilledValues[tCacheId] = v
                spillOwners[tCacheId] = anchorCacheId
            }
        }
        spillRects[anchorCacheId] = SpillRect(
            anchorKey = anchorKey,
            startRow = anchorPos.first,
            startCol = anchorPos.second,
            endRow = anchorPos.first + rCount - 1,
            endCol = anchorPos.second + cCount - 1
        )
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
    private fun evaluateTargetCell(targetWb: SheetWorkbook, targetSheetIdx: Int, cellKey: String, unwrapMatrix: Boolean = true): EvalValue {
        if (targetWb === workbook) return evaluateCellInternal(targetSheetIdx, cellKey, unwrapMatrix)
        val subEngine = externalEngines.getOrPut(targetWb) { FormulaEngine(targetWb, externalWorkbooks) }
        return subEngine.evaluateCellInternal(targetSheetIdx, cellKey, unwrapMatrix)
    }

    // Represents an evaluated argument which may be either a single scalar (or Matrix) or a 2D cell range matrix
    private sealed class Arg {
        data class Scalar(val value: EvalValue) : Arg()
        data class Range(val matrix: List<List<EvalValue>>, val sheetIndex: Int, val originRow: Int = 0, val originCol: Int = 0) : Arg() {
            fun flatten(): List<EvalValue> = matrix.flatten()
        }
    }

    // Lexical token types for the recursive-descent Excel formula parser
    private enum class TokType { NUMBER, STRING, IDENT, REF, ERROR, OP, LPAREN, RPAREN, COMMA, COLON, HASH, EOF }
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
                c == '#' -> {
                    val knownErr = listOf("#DIV/0!", "#VALUE!", "#NAME?", "#REF!", "#NUM!", "#SPILL!", "#NULL!", "#CALC!", "#N/A")
                        .firstOrNull { expr.startsWith(it, startIndex = i, ignoreCase = true) }
                    if (knownErr != null) {
                        out.add(Token(TokType.ERROR, knownErr.uppercase(Locale.US)))
                        i += knownErr.length
                    } else {
                        out.add(Token(TokType.HASH, "#"))
                        i++
                    }
                }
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
    private inner class Parser(
        private val tokens: List<Token>,
        private val currentSheetIdx: Int,
        initialVars: Map<String, EvalValue> = emptyMap()
    ) {
        private var pos = 0
        // Scoped variable bindings created by MS Excel 2021 LET / 365 LAMBDA
        private val localVars = initialVars.toMutableMap()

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
                left = binaryMatrixOp(left, right) { a, b ->
                    if (a is EvalValue.Err) a
                    else if (b is EvalValue.Err) b
                    else EvalValue.Str(a.asPlainString() + b.asPlainString())
                }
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
                    binaryMatrixOp(left, right) { l, r ->
                        if (l is EvalValue.Err) l
                        else if (r is EvalValue.Err) r
                        else {
                            val a = l.toDoubleOrNull()
                            val b = r.toDoubleOrNull()
                            if (a == null || b == null) EvalValue.Err("#VALUE!")
                            else if (b == 0.0) EvalValue.Err("#DIV/0!")
                            else EvalValue.Num(a / b)
                        }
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
                return unaryMatrixOp(inner) { s ->
                    if (s is EvalValue.Err) s
                    else {
                        val num = s.toDoubleOrNull() ?: return@unaryMatrixOp EvalValue.Err("#VALUE!")
                        EvalValue.Num(if (op == "-") -num else num)
                    }
                }
            }
            var value = parsePrimary()
            while (peek().type == TokType.OP && peek().text == "%") {
                consume()
                value = unaryMatrixOp(value) { s ->
                    val num = s.toDoubleOrNull() ?: return@unaryMatrixOp EvalValue.Err("#VALUE!")
                    EvalValue.Num(num / 100.0)
                }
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
                    when {
                        // Direct range inside expression (enables C2:C6>5000, B2:B6-C2:C6, (A1:A5="x")*(B1:B5))
                        peek().type == TokType.COLON && pos + 1 < tokens.size && tokens[pos + 1].type == TokType.REF -> {
                            consume() // ':'
                            val endRef = consume().text
                            val r = resolveRange(refTok.text, endRef)
                            if (r.matrix.size == 1 && r.matrix[0].size == 1) r.matrix[0][0] else EvalValue.Matrix(r.matrix)
                        }
                        // Dynamic array spill range reference (e.g., C11# or Sheet2!C11#)
                        peek().type == TokType.HASH -> {
                            consume() // '#'
                            resolveSingleRef(refTok.text, unwrapMatrix = false)
                        }
                        else -> resolveSingleRef(refTok.text, unwrapMatrix = true)
                    }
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
                TokType.ERROR -> {
                    val errTok = consume()
                    EvalValue.Err(errTok.text)
                }
                else -> EvalValue.Empty
            }
        }

        // Resolves a local LET variable or workbook Named Range (e.g., TAXRATE -> B2 or Scores -> B2:B10)
        private fun resolveNamedScalar(name: String): EvalValue {
            localVars.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.let { return it.value }
            val target = workbook.namedRanges.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
                ?: return EvalValue.Err("#NAME?")
            return if (target.contains(":")) {
                val parts = target.split(":")
                val m = resolveRange(parts[0].trim(), parts[1].trim()).matrix
                if (m.size == 1 && m[0].size == 1) m[0][0] else EvalValue.Matrix(m)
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
            // MS Excel 365 LAMBDA(p1, [p2, ...], body)(arg1, [arg2, ...])
            if (fnName.equals("LAMBDA", ignoreCase = true)) {
                val rawSlices = collectRawArgSlices()
                if (rawSlices.isEmpty()) return EvalValue.Err("#VALUE!")
                val paramNames = rawSlices.dropLast(1).mapNotNull { sl ->
                    sl.firstOrNull()?.takeIf { it.type == TokType.IDENT }?.text
                }
                val bodySlice = rawSlices.last()
                return if (peek().type == TokType.LPAREN) {
                    consume() // '(' for immediate invocation
                    val invokeVals = mutableListOf<EvalValue>()
                    if (peek().type != TokType.RPAREN) {
                        while (true) {
                            invokeVals.add(parseComparison())
                            if (peek().type == TokType.COMMA) consume() else break
                        }
                    }
                    if (peek().type == TokType.RPAREN) consume()
                    evalLambdaSlice(paramNames, bodySlice, invokeVals)
                } else {
                    EvalValue.Err("#CALC!")
                }
            }
            // MS Excel 365 Higher-Order Array Lambda Functions: MAP, BYROW, BYCOL, REDUCE, SCAN, MAKEARRAY
            val upperFn = fnName.uppercase(Locale.US)
            if (upperFn in setOf("MAP", "BYROW", "BYCOL", "REDUCE", "SCAN", "MAKEARRAY")) {
                val rawSlices = collectRawArgSlices()
                if (rawSlices.size < 2) return EvalValue.Err("#VALUE!")
                val (paramNames, bodySlice) = parseLambdaFromSlice(rawSlices.last()) ?: return EvalValue.Err("#VALUE!")
                return when (upperFn) {
                    "MAP" -> {
                        val arrays = rawSlices.dropLast(1).map { sliceToMatrix(it) }
                        val rows = arrays.maxOf { it.size }.coerceAtLeast(1)
                        val cols = arrays.maxOf { m -> m.maxOfOrNull { it.size } ?: 1 }.coerceAtLeast(1)
                        val out = (0 until rows).map { r ->
                            (0 until cols).map { c ->
                                val vals = arrays.map { m -> m.getOrNull(r)?.getOrNull(c) ?: EvalValue.Err("#N/A") }
                                evalLambdaSlice(paramNames, bodySlice, vals)
                            }
                        }
                        if (out.size == 1 && out[0].size == 1) out[0][0] else EvalValue.Matrix(out)
                    }
                    "BYROW" -> {
                        val mat = sliceToMatrix(rawSlices[0])
                        val out = mat.map { row -> listOf(evalLambdaSlice(paramNames, bodySlice, listOf(EvalValue.Matrix(listOf(row))))) }
                        if (out.size == 1 && out[0].size == 1) out[0][0] else EvalValue.Matrix(out)
                    }
                    "BYCOL" -> {
                        val mat = sliceToMatrix(rawSlices[0])
                        val cols = mat.maxOfOrNull { it.size } ?: 0
                        val outRow = (0 until cols).map { c ->
                            val colMat = mat.map { row -> listOf(row.getOrElse(c) { EvalValue.Empty }) }
                            evalLambdaSlice(paramNames, bodySlice, listOf(EvalValue.Matrix(colMat)))
                        }
                        if (outRow.size == 1) outRow[0] else EvalValue.Matrix(listOf(outRow))
                    }
                    "REDUCE" -> {
                        if (rawSlices.size < 3) return EvalValue.Err("#VALUE!")
                        var acc = evalSlice(rawSlices[0], localVars)
                        val flat = sliceToMatrix(rawSlices[1]).flatten()
                        for (v in flat) acc = evalLambdaSlice(paramNames, bodySlice, listOf(acc, v))
                        acc
                    }
                    "SCAN" -> {
                        if (rawSlices.size < 3) return EvalValue.Err("#VALUE!")
                        var acc = evalSlice(rawSlices[0], localVars)
                        val mat = sliceToMatrix(rawSlices[1])
                        val out = mat.map { row ->
                            row.map { v ->
                                acc = evalLambdaSlice(paramNames, bodySlice, listOf(acc, v))
                                acc
                            }
                        }
                        if (out.size == 1 && out[0].size == 1) out[0][0] else EvalValue.Matrix(out)
                    }
                    "MAKEARRAY" -> {
                        if (rawSlices.size < 3) return EvalValue.Err("#VALUE!")
                        val rows = evalSlice(rawSlices[0], localVars).toDoubleOrNull()?.toInt()?.coerceIn(1, 200) ?: return EvalValue.Err("#VALUE!")
                        val cols = evalSlice(rawSlices[1], localVars).toDoubleOrNull()?.toInt()?.coerceIn(1, 50) ?: return EvalValue.Err("#VALUE!")
                        val out = (1..rows).map { r ->
                            (1..cols).map { c ->
                                evalLambdaSlice(paramNames, bodySlice, listOf(EvalValue.Num(r.toDouble()), EvalValue.Num(c.toDouble())))
                            }
                        }
                        if (out.size == 1 && out[0].size == 1) out[0][0] else EvalValue.Matrix(out)
                    }
                    else -> EvalValue.Err("#NAME?")
                }
            }
            val args = mutableListOf<Arg>()
            if (peek().type != TokType.RPAREN) {
                while (true) {
                    args.add(parseArgument(fnName))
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

        // Parses a single argument, preserving REF:REF, REF#, ROW/COLUMN/FORMULATEXT refs, and Named Ranges
        private fun parseArgument(fnName: String = ""): Arg {
            // Preserve raw reference token metadata for ROW(), COLUMN(), FORMULATEXT(), OFFSET()
            if (peek().type == TokType.REF && fnName in setOf("ROW", "COLUMN", "FORMULATEXT", "OFFSET")) {
                val rawRef = peek().text
                if (pos + 1 >= tokens.size || tokens[pos + 1].type in listOf(TokType.COMMA, TokType.RPAREN)) {
                    consume()
                    val bangIdx = rawRef.lastIndexOf('!')
                    val key = if (bangIdx >= 0) rawRef.substring(bangIdx + 1) else rawRef
                    val p = SpreadsheetUtils.parseCellKey(key)
                    if (fnName == "FORMULATEXT") {
                        val sIdx = if (bangIdx >= 0) findSheetIndex(rawRef.substring(0, bangIdx)) else currentSheetIdx
                        val normalized = key.uppercase(Locale.US).replace("$", "")
                        val stored = workbook.sheets.getOrNull(sIdx)?.cells?.get(normalized)?.rawValue?.trim().orEmpty()
                        return Arg.Scalar(if (stored.startsWith("=")) EvalValue.Str(stored) else EvalValue.Err("#N/A"))
                    }
                    if (p != null) {
                        val cellVal = resolveSingleRef(rawRef, unwrapMatrix = true)
                        return Arg.Range(listOf(listOf(cellVal)), currentSheetIdx, originRow = p.first, originCol = p.second)
                    }
                }
            }
            // Only consume bare REF:REF directly as Arg.Range if NOT followed by an operator (so C2:C6>5000 parses as Matrix comparison!)
            if (peek().type == TokType.REF && pos + 2 < tokens.size && tokens[pos + 1].type == TokType.COLON && tokens[pos + 2].type == TokType.REF) {
                val afterRangeType = tokens.getOrNull(pos + 3)?.type
                if (afterRangeType == null || afterRangeType in listOf(TokType.COMMA, TokType.RPAREN)) {
                    val startRef = consume().text
                    consume() // ':'
                    val endRef = consume().text
                    return resolveRange(startRef, endRef)
                }
            }
            // Standalone spill-range reference (e.g., SUM(C11#))
            if (peek().type == TokType.REF && pos + 1 < tokens.size && tokens[pos + 1].type == TokType.HASH) {
                val afterHash = tokens.getOrNull(pos + 2)?.type
                if (afterHash == null || afterHash in listOf(TokType.COMMA, TokType.RPAREN)) {
                    val refText = consume().text
                    consume() // '#'
                    val matVal = resolveSingleRef(refText, unwrapMatrix = false)
                    return if (matVal is EvalValue.Matrix) Arg.Range(matVal.rows, currentSheetIdx)
                    else Arg.Scalar(matVal)
                }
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
            val exprVal = parseComparison()
            return if (exprVal is EvalValue.Matrix) Arg.Range(exprVal.rows, currentSheetIdx) else Arg.Scalar(exprVal)
        }

        // Resolves a single cell reference (same-sheet, cross-sheet Sheet2!A1, or external '[Book]Sheet1'!A1)
        private fun resolveSingleRef(ref: String, unwrapMatrix: Boolean = true): EvalValue {
            val bangIdx = ref.lastIndexOf('!')
            return if (bangIdx >= 0) {
                val target = resolveTargetWorkbookAndSheet(ref.substring(0, bangIdx))
                    ?: return EvalValue.Err("#REF!")
                evaluateTargetCell(target.first, target.second, ref.substring(bangIdx + 1), unwrapMatrix)
            } else {
                evaluateCellInternal(currentSheetIdx, ref, unwrapMatrix)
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
                    evaluateTargetCell(targetWb, targetSheetIdx, SpreadsheetUtils.toCellKey(r, c), unwrapMatrix = true)
                }
            }
            return Arg.Range(matrix, targetSheetIdx, originRow = rMin, originCol = cMin)
        }

        // Captures top-level comma-separated raw token slices up to matching ')' for LAMBDA/MAP/REDUCE/SCAN
        private fun collectRawArgSlices(): List<List<Token>> {
            val slices = mutableListOf<List<Token>>()
            var cur = mutableListOf<Token>()
            var depth = 0
            while (peek().type != TokType.EOF) {
                val tok = peek()
                if (tok.type == TokType.RPAREN && depth == 0) {
                    consume()
                    if (cur.isNotEmpty() || slices.isNotEmpty()) slices.add(cur)
                    break
                }
                if (tok.type == TokType.COMMA && depth == 0) {
                    consume()
                    slices.add(cur)
                    cur = mutableListOf()
                    continue
                }
                if (tok.type == TokType.LPAREN) depth++
                else if (tok.type == TokType.RPAREN) depth--
                cur.add(consume())
            }
            return slices
        }

        private fun splitSlicesByComma(tokensList: List<Token>): List<List<Token>> {
            val slices = mutableListOf<List<Token>>()
            var cur = mutableListOf<Token>()
            var depth = 0
            for (tok in tokensList) {
                if (tok.type == TokType.COMMA && depth == 0) {
                    slices.add(cur); cur = mutableListOf()
                } else {
                    if (tok.type == TokType.LPAREN) depth++
                    else if (tok.type == TokType.RPAREN) depth--
                    cur.add(tok)
                }
            }
            if (cur.isNotEmpty()) slices.add(cur)
            return slices
        }

        private fun parseLambdaFromSlice(slice: List<Token>): Pair<List<String>, List<Token>>? {
            if (slice.size < 4) return null
            if (slice[0].type != TokType.IDENT || !slice[0].text.equals("LAMBDA", ignoreCase = true)) return null
            if (slice[1].type != TokType.LPAREN || slice.last().type != TokType.RPAREN) return null
            val inner = slice.subList(2, slice.lastIndex)
            val parts = splitSlicesByComma(inner)
            if (parts.size < 2) return null
            val params = parts.dropLast(1).mapNotNull { it.firstOrNull()?.takeIf { t -> t.type == TokType.IDENT }?.text }
            return params to parts.last()
        }

        private fun evalSlice(slice: List<Token>, vars: Map<String, EvalValue>): EvalValue {
            if (slice.isEmpty()) return EvalValue.Empty
            val eofTok = Token(TokType.EOF, "")
            return Parser(slice + eofTok, currentSheetIdx, vars).parseComparison()
        }

        private fun sliceToMatrix(slice: List<Token>): List<List<EvalValue>> {
            val v = evalSlice(slice, localVars)
            return when (v) {
                is EvalValue.Matrix -> v.rows
                else -> listOf(listOf(v))
            }
        }

        private fun evalLambdaSlice(params: List<String>, body: List<Token>, argsVals: List<EvalValue>): EvalValue {
            val bound = localVars.toMutableMap()
            params.forEachIndexed { idx, p ->
                bound[p] = argsVals.getOrElse(idx) { EvalValue.Empty }
            }
            return evalSlice(body, bound)
        }
    }

    // Applies a unary operation element-wise when given an EvalValue.Matrix (dynamic array broadcasting)
    private fun unaryMatrixOp(value: EvalValue, op: (EvalValue) -> EvalValue): EvalValue {
        if (value !is EvalValue.Matrix) return op(value)
        return EvalValue.Matrix(value.rows.map { row -> row.map { op(it.toScalar()) } })
    }

    // Applies a binary operation element-wise with full scalar-to-matrix and matrix-to-matrix broadcasting
    private fun binaryMatrixOp(left: EvalValue, right: EvalValue, op: (EvalValue, EvalValue) -> EvalValue): EvalValue {
        val lm = left as? EvalValue.Matrix
        val rm = right as? EvalValue.Matrix
        if (lm == null && rm == null) return op(left, right)
        val rows = max(lm?.rowCount ?: 1, rm?.rowCount ?: 1)
        val cols = max(lm?.colCount ?: 1, rm?.colCount ?: 1)
        val out = (0 until rows).map { r ->
            (0 until cols).map { c ->
                val lv = when {
                    lm == null -> left
                    lm.rowCount == 1 -> lm.rows[0].getOrElse(c) { lm.rows[0].lastOrNull() ?: EvalValue.Err("#N/A") }
                    lm.colCount == 1 -> lm.rows.getOrNull(r)?.getOrNull(0) ?: EvalValue.Err("#N/A")
                    else -> lm.rows.getOrNull(r)?.getOrNull(c) ?: EvalValue.Err("#N/A")
                }
                val rv = when {
                    rm == null -> right
                    rm.rowCount == 1 -> rm.rows[0].getOrElse(c) { rm.rows[0].lastOrNull() ?: EvalValue.Err("#N/A") }
                    rm.colCount == 1 -> rm.rows.getOrNull(r)?.getOrNull(0) ?: EvalValue.Err("#N/A")
                    else -> rm.rows.getOrNull(r)?.getOrNull(c) ?: EvalValue.Err("#N/A")
                }
                op(lv.toScalar(), rv.toScalar())
            }
        }
        return if (out.size == 1 && out[0].size == 1) out[0][0] else EvalValue.Matrix(out)
    }

    // Executes numeric binary operations with error propagation & element-wise Matrix broadcasting
    private fun numericBinaryOp(left: EvalValue, right: EvalValue, op: (Double, Double) -> Double): EvalValue =
        binaryMatrixOp(left, right) { l, r ->
            if (l is EvalValue.Err) l
            else if (r is EvalValue.Err) r
            else {
                val a = l.toDoubleOrNull() ?: return@binaryMatrixOp EvalValue.Err("#VALUE!")
                val b = r.toDoubleOrNull() ?: return@binaryMatrixOp EvalValue.Err("#VALUE!")
                EvalValue.Num(op(a, b))
            }
        }

    // Compares two EvalValues (or broadcasts over Matrix ranges like C2:C6>5000) according to Excel rules
    private fun compareValues(left: EvalValue, right: EvalValue, op: String): EvalValue =
        binaryMatrixOp(left, right) { l, r ->
            if (l is EvalValue.Err) l
            else if (r is EvalValue.Err) r
            else {
                val aNum = l.toDoubleOrNull()
                val bNum = r.toDoubleOrNull()
                val cmp = if (aNum != null && bNum != null && l !is EvalValue.Str && r !is EvalValue.Str) {
                    aNum.compareTo(bNum)
                } else {
                    l.asPlainString().compareTo(r.asPlainString(), ignoreCase = true)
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
                EvalValue.Bool(res)
            }
        }

    // Extracts all numeric values from a list of scalar/range arguments (ignoring text inside ranges like Excel)
    private fun collectNumbers(args: List<Arg>): Pair<List<Double>, EvalValue.Err?> {
        val nums = mutableListOf<Double>()
        for (arg in args) {
            when (arg) {
                is Arg.Scalar -> {
                    val vals = if (arg.value is EvalValue.Matrix) arg.value.flatten() else listOf(arg.value)
                    for (v in vals) {
                        if (v is EvalValue.Err) return emptyList<Double>() to v
                        if (arg.value is EvalValue.Matrix) {
                            if (v is EvalValue.Num) nums.add(v.value)
                        } else {
                            v.toDoubleOrNull()?.let { nums.add(it) }
                        }
                    }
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
        args.flatMap {
            when (it) {
                is Arg.Scalar -> if (it.value is EvalValue.Matrix) it.value.flatten() else listOf(it.value)
                is Arg.Range -> it.flatten()
            }
        }

    // Extracts a single scalar EvalValue at index i
    private fun scalarAt(args: List<Arg>, idx: Int): EvalValue =
        when (val a = args.getOrNull(idx)) {
            is Arg.Scalar -> a.value.toScalar()
            is Arg.Range -> a.matrix.firstOrNull()?.firstOrNull()?.toScalar() ?: EvalValue.Empty
            null -> EvalValue.Empty
        }

    // Extracts a raw EvalValue (preserving EvalValue.Matrix) for element-wise functions
    private fun rawOrMatrixAt(args: List<Arg>, idx: Int): EvalValue =
        when (val a = args.getOrNull(idx)) {
            is Arg.Scalar -> a.value
            is Arg.Range -> if (a.matrix.size == 1 && a.matrix[0].size == 1) a.matrix[0][0] else EvalValue.Matrix(a.matrix)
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
                val searchMat = (args.getOrNull(1) as? Arg.Range)?.matrix ?: return EvalValue.Err("#VALUE!")
                val searchArr = searchMat.flatten()
                val retArg = args.getOrNull(2) as? Arg.Range ?: return EvalValue.Err("#VALUE!")
                val retMat = retArg.matrix
                val fallback = if (args.size > 3) rawOrMatrixAt(args, 3) else EvalValue.Err("#N/A")
                val matchMode = scalarAt(args, 4).toDoubleOrNull()?.toInt() ?: 0 // 0=exact, -1=next smaller, 1=next larger, 2=wildcard
                val searchMode = scalarAt(args, 5).toDoubleOrNull()?.toInt() ?: 1 // 1=first-to-last, -1=last-to-first
                val indices = if (searchMode == -1) searchArr.indices.reversed() else searchArr.indices
                val foundIdx = when (matchMode) {
                    -1 -> {
                        val target = lookup.toDoubleOrNull() ?: return fallback
                        var best = -1; var bestVal = Double.NEGATIVE_INFINITY
                        for (i in indices) {
                            val d = searchArr[i].toDoubleOrNull()
                            if (d != null && d <= target && d >= bestVal) { bestVal = d; best = i }
                        }
                        best
                    }
                    1 -> {
                        val target = lookup.toDoubleOrNull() ?: return fallback
                        var best = -1; var bestVal = Double.POSITIVE_INFINITY
                        for (i in indices) {
                            val d = searchArr[i].toDoubleOrNull()
                            if (d != null && d >= target && d <= bestVal) { bestVal = d; best = i }
                        }
                        best
                    }
                    2 -> {
                        val regex = FormulaEngine2021.wildcardToRegex(lookup.asPlainString())
                        indices.firstOrNull { regex.matches(searchArr[it].asPlainString()) } ?: -1
                    }
                    else -> indices.firstOrNull { matchesCriterion(searchArr[it], lookup) } ?: -1
                }
                if (foundIdx < 0) return fallback
                // Multi-column horizontal return spills full row; single-col or horizontal lookup returns scalar
                val isVerticalLookup = searchMat.size >= (searchMat.firstOrNull()?.size ?: 1)
                if (isVerticalLookup && retMat.firstOrNull()?.size ?: 1 > 1) {
                    val rowVals = retMat.getOrNull(foundIdx) ?: return fallback
                    EvalValue.Matrix(listOf(rowVals))
                } else if (!isVerticalLookup && retMat.size > 1) {
                    val colVals = retMat.map { listOf(it.getOrElse(foundIdx) { EvalValue.Empty }) }
                    EvalValue.Matrix(colVals)
                } else {
                    retMat.flatten().getOrElse(foundIdx) { fallback }
                }
            }
            "INDEX" -> {
                val matrix = (args.getOrNull(0) as? Arg.Range)?.matrix ?: return EvalValue.Err("#VALUE!")
                val rowArg = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: 0
                val colArg = if (args.size > 2) scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: 0 else 1
                when {
                    rowArg == 0 && colArg == 0 -> EvalValue.Matrix(matrix)
                    rowArg == 0 -> {
                        val c = colArg - 1
                        if (c !in 0 until (matrix.firstOrNull()?.size ?: 0)) EvalValue.Err("#REF!")
                        else EvalValue.Matrix(matrix.map { listOf(it[c]) })
                    }
                    colArg == 0 -> {
                        val r = rowArg - 1
                        if (r !in matrix.indices) EvalValue.Err("#REF!")
                        else EvalValue.Matrix(listOf(matrix[r]))
                    }
                    else -> matrix.getOrNull(rowArg - 1)?.getOrNull(colArg - 1) ?: EvalValue.Err("#REF!")
                }
            }
            "OFFSET" -> {
                val baseRange = args.getOrNull(0) as? Arg.Range ?: return EvalValue.Err("#VALUE!")
                val dRow = scalarAt(args, 1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val dCol = scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val h = (if (args.size > 3) scalarAt(args, 3).toDoubleOrNull()?.toInt() else baseRange.matrix.size)?.coerceAtLeast(1) ?: 1
                val w = (if (args.size > 4) scalarAt(args, 4).toDoubleOrNull()?.toInt() else (baseRange.matrix.firstOrNull()?.size ?: 1))?.coerceAtLeast(1) ?: 1
                val startR = baseRange.originRow + dRow
                val startC = baseRange.originCol + dCol
                if (startR < 0 || startC < 0) return EvalValue.Err("#REF!")
                val targetIdx = baseRange.sheetIndex
                if (h == 1 && w == 1) {
                    evaluateCellInternal(targetIdx, SpreadsheetUtils.toCellKey(startR, startC), unwrapMatrix = true)
                } else {
                    val rows = (startR until startR + h).map { r ->
                        (startC until startC + w).map { c ->
                            evaluateCellInternal(targetIdx, SpreadsheetUtils.toCellKey(r, c), unwrapMatrix = true)
                        }
                    }
                    EvalValue.Matrix(rows)
                }
            }
            "ROW" -> {
                val r = args.getOrNull(0) as? Arg.Range
                if (r != null) EvalValue.Num((r.originRow + 1).toDouble()) else EvalValue.Num(1.0)
            }
            "COLUMN" -> {
                val r = args.getOrNull(0) as? Arg.Range
                if (r != null) EvalValue.Num((r.originCol + 1).toDouble()) else EvalValue.Num(1.0)
            }
            "FORMULATEXT" -> scalarAt(args, 0)
            "MATCH" -> {
                val lookup = scalarAt(args, 0)
                val arr = (args.getOrNull(1) as? Arg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val matchType = scalarAt(args, 2).toDoubleOrNull()?.toInt() ?: 1
                val idx = if (matchType == 0) {
                    arr.indexOfFirst { matchesCriterion(it, lookup) }
                } else {
                    val exact = arr.indexOfFirst { matchesCriterion(it, lookup) }
                    if (exact >= 0) exact else {
                        val tNum = lookup.toDoubleOrNull()
                        if (tNum != null) {
                            var best = -1
                            arr.forEachIndexed { i, v ->
                                val d = v.toDoubleOrNull() ?: return@forEachIndexed
                                if (matchType > 0 && d <= tNum) best = i
                                if (matchType < 0 && d >= tNum) best = i
                            }
                            best
                        } else -1
                    }
                }
                if (idx < 0) EvalValue.Err("#N/A") else EvalValue.Num((idx + 1).toDouble())
            }
            "CHOOSE" -> {
                val idx = scalarAt(args, 0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (idx < 1 || idx >= args.size) EvalValue.Err("#VALUE!") else rawOrMatrixAt(args, idx)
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
                EvalValue.Str(java.text.DecimalFormat(pattern, java.text.DecimalFormatSymbols(Locale.US)).format(v))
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

    // Visual rendering descriptor returned by evaluateConditionalVisual for Data Bars, Heatmaps, Duplicates & Top-N
    data class ConditionalCellVisual(
        val fillHex: String? = null,
        val textHex: String? = null,
        val dataBarRatio: Float? = null, // 0f..1f for in-cell Excel Data Bar
        val dataBarHex: String? = null
    )

    companion object {
        // Full 2-pass worksheet evaluation returning values (including spilled children), spill owners & spill rectangles.
        // Pass 1 evaluates all authored cells (registering dynamic array spills); Pass 2 re-evaluates formulas referencing spilled cells.
        fun evaluateWorksheetFull(
            workbook: SheetWorkbook,
            sheetIndex: Int,
            externalWorkbooks: Map<String, SheetWorkbook> = emptyMap()
        ): WorksheetEvalResult {
            val engine = FormulaEngine(workbook, externalWorkbooks)
            val sheet = workbook.sheets.getOrNull(sheetIndex) ?: return WorksheetEvalResult()
            val prefix = "$sheetIndex!"

            // Fast path: when a sheet contains zero formulas, evaluate literals in a single O(N) pass with no sort overhead
            val hasFormulas = sheet.cells.values.any { it.rawValue.trimStart().startsWith("=") }
            if (!hasFormulas) {
                for (key in sheet.cells.keys) {
                    engine.evaluateCellRaw(sheetIndex, key)
                }
            } else {
                // Pass 1: Evaluate all authored cells in numeric (row, col) order so C9 always registers spills before C10+
                val orderedKeys = sheet.cells.keys.map { key ->
                    val p = SpreadsheetUtils.parseCellKey(key)
                    Triple(p?.first ?: Int.MAX_VALUE, p?.second ?: Int.MAX_VALUE, key)
                }.sortedWith(compareBy({ it.first }, { it.second }, { it.third }))
                for (entry in orderedKeys) {
                    engine.evaluateCellRaw(sheetIndex, entry.third)
                }
            }

            // Pass 2: If any spill occurred, clear formula cells referencing spill ranges/children & refresh once
            if (engine.spilledValues.isNotEmpty()) {
                val formulaKeys = sheet.cells.entries
                    .filter { it.value.rawValue.trimStart().startsWith("=") }
                    .map { it.key }
                for (key in formulaKeys) {
                    val cid = "$prefix$key"
                    // Only re-evaluate non-anchor formulas that may depend on a spilled child cell (e.g. =SUM(C11#) or =C12*2)
                    if (cid !in engine.spillRects && engine.cache[cid] !is EvalValue.Matrix) {
                        engine.cache.remove(cid)
                        engine.evaluateCellRaw(sheetIndex, key)
                    }
                }
            }

            val finalValues = mutableMapOf<String, EvalValue>()
            for ((key, _) in sheet.cells) {
                val cid = "$prefix$key"
                val v = engine.cache[cid] ?: continue
                finalValues[key] = if (v is EvalValue.Matrix) v.topLeft() else v
            }
            // Merge spilled child values into finalValues so every spilled cell renders & formats normally
            for ((cid, spillVal) in engine.spilledValues) {
                if (cid.startsWith(prefix)) {
                    val key = cid.removePrefix(prefix)
                    if (sheet.cells[key]?.rawValue?.trim().orEmpty().isEmpty()) {
                        finalValues[key] = spillVal
                    }
                }
            }
            val owners = engine.spillOwners.entries
                .filter { it.key.startsWith(prefix) && it.value.startsWith(prefix) }
                .associate { it.key.removePrefix(prefix) to it.value.removePrefix(prefix) }
            val rects = engine.spillRects.entries
                .filter { it.key.startsWith(prefix) }
                .associate { it.key.removePrefix(prefix) to it.value }
            return WorksheetEvalResult(values = finalValues, spillOwners = owners, spillRects = rects)
        }

        // Backwards-compatible wrapper returning the evaluated (cellKey -> EvalValue) map including spilled values
        fun evaluateWorksheet(
            workbook: SheetWorkbook,
            sheetIndex: Int,
            externalWorkbooks: Map<String, SheetWorkbook> = emptyMap()
        ): Map<String, EvalValue> = evaluateWorksheetFull(workbook, sheetIndex, externalWorkbooks).values

        // Checks whether a cell's evaluated value matches any simple conditional formatting rule on its column
        fun matchConditionalRule(
            sheet: Worksheet,
            col: Int,
            value: EvalValue
        ): Pair<String, String>? {
            val visual = evaluateConditionalVisual(sheet, row = -1, col = col, value = value, evaluatedMap = emptyMap())
            return if (visual?.fillHex != null && visual.textHex != null) visual.fillHex to visual.textHex else null
        }

        // Evaluates rich Excel conditional formatting including DATA_BAR, HEATMAP (3-color), DUPLICATES, TOP_N, and threshold rules
        fun evaluateConditionalVisual(
            sheet: Worksheet,
            row: Int,
            col: Int,
            value: EvalValue,
            evaluatedMap: Map<String, EvalValue>
        ): ConditionalCellVisual? {
            if (sheet.conditionalRules.isEmpty()) return null
            val numVal = value.toDoubleOrNull()
            val plainVal = value.asPlainString().trim()

            for (rule in sheet.conditionalRules) {
                if (rule.colIndex != -1 && rule.colIndex != col) continue
                when (rule.operator) {
                    "DATA_BAR" -> {
                        if (numVal == null || plainVal.isEmpty() || row == 0) continue
                        val colNums = collectColumnNumericValues(sheet, rule.colIndex, col, evaluatedMap)
                        val maxVal = colNums.maxOrNull()?.coerceAtLeast(0.0) ?: continue
                        val minVal = colNums.minOrNull()?.coerceAtMost(0.0) ?: 0.0
                        val span = (maxVal - minVal).takeIf { it > 0.0 } ?: continue
                        val ratio = ((numVal - minVal) / span).toFloat().coerceIn(0.03f, 1f)
                        return ConditionalCellVisual(dataBarRatio = ratio, dataBarHex = rule.fillHex.ifBlank { "#10B981" })
                    }
                    "HEATMAP" -> {
                        if (numVal == null || plainVal.isEmpty() || row == 0) continue
                        val colNums = collectColumnNumericValues(sheet, rule.colIndex, col, evaluatedMap)
                        val minVal = colNums.minOrNull() ?: continue
                        val maxVal = colNums.maxOrNull() ?: continue
                        val span = (maxVal - minVal).takeIf { it > 0.0 } ?: continue
                        val t = ((numVal - minVal) / span).toFloat().coerceIn(0f, 1f)
                        val hex = interpolateHeatmapHex(t)
                        return ConditionalCellVisual(fillHex = hex, textHex = if (t in 0.35f..0.72f) "#111827" else "#F8FAFC")
                    }
                    "DUPLICATES" -> {
                        if (plainVal.isEmpty() || row == 0) continue
                        val matches = countColumnMatches(sheet, rule.colIndex, col, plainVal, evaluatedMap)
                        if (matches > 1) return ConditionalCellVisual(fillHex = rule.fillHex, textHex = rule.textHex)
                    }
                    "TOP_N" -> {
                        if (numVal == null || plainVal.isEmpty() || row == 0) continue
                        val topN = (rule.threshold.toIntOrNull() ?: 3).coerceAtLeast(1)
                        val colNums = collectColumnNumericValues(sheet, rule.colIndex, col, evaluatedMap).sortedDescending()
                        val cutoff = colNums.getOrElse(topN - 1) { colNums.lastOrNull() ?: Double.POSITIVE_INFINITY }
                        if (numVal >= cutoff) return ConditionalCellVisual(fillHex = rule.fillHex, textHex = rule.textHex)
                    }
                    else -> {
                        val numThresh = rule.threshold.toDoubleOrNull()
                        val matched = when (rule.operator) {
                            ">" -> numVal != null && numThresh != null && numVal > numThresh
                            "<" -> numVal != null && numThresh != null && numVal < numThresh
                            ">=" -> numVal != null && numThresh != null && numVal >= numThresh
                            "<=" -> numVal != null && numThresh != null && numVal <= numThresh
                            "=" -> plainVal.equals(rule.threshold, ignoreCase = true) ||
                                (numVal != null && numThresh != null && numVal == numThresh)
                            "CONTAINS" -> plainVal.contains(rule.threshold, ignoreCase = true)
                            else -> false
                        }
                        if (matched) return ConditionalCellVisual(fillHex = rule.fillHex, textHex = rule.textHex)
                    }
                }
            }
            return null
        }

        private fun collectColumnNumericValues(
            sheet: Worksheet,
            ruleCol: Int,
            targetCol: Int,
            evaluatedMap: Map<String, EvalValue>
        ): List<Double> {
            val out = mutableListOf<Double>()
            for ((k, v) in evaluatedMap) {
                val pos = SpreadsheetUtils.parseCellKey(k) ?: continue
                if (pos.first == 0) continue // skip header row
                if (ruleCol != -1 && pos.second != targetCol) continue
                v.toDoubleOrNull()?.let { out.add(it) }
            }
            return out
        }

        private fun countColumnMatches(
            sheet: Worksheet,
            ruleCol: Int,
            targetCol: Int,
            needle: String,
            evaluatedMap: Map<String, EvalValue>
        ): Int {
            var count = 0
            for ((k, v) in evaluatedMap) {
                val pos = SpreadsheetUtils.parseCellKey(k) ?: continue
                if (pos.first == 0) continue
                if (ruleCol != -1 && pos.second != targetCol) continue
                if (v.asPlainString().trim().equals(needle, ignoreCase = true)) count++
            }
            return count
        }

        // Smooth 3-color Excel heatmap interpolation: Low (Red #991B1B) -> Mid (Amber #FACC15) -> High (Emerald #059669)
        private fun interpolateHeatmapHex(t: Float): String {
            val (r, g, b) = if (t < 0.5f) {
                val f = t / 0.5f
                Triple((153 + (250 - 153) * f).toInt(), (27 + (204 - 27) * f).toInt(), (27 + (21 - 27) * f).toInt())
            } else {
                val f = (t - 0.5f) / 0.5f
                Triple((250 + (5 - 250) * f).toInt(), (204 + (150 - 204) * f).toInt(), (21 + (105 - 21) * f).toInt())
            }
            return String.format(Locale.US, "#%02X%02X%02X", r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        }

        fun findWorkbookErrors(workbook: SheetWorkbook): List<FormulaErrorEntry> {
            val errors = mutableListOf<FormulaErrorEntry>()
            workbook.sheets.forEachIndexed { sIdx, sheet ->
                val evalRes = evaluateWorksheetFull(workbook, sIdx)
                for ((key, valObj) in evalRes.values) {
                    if (valObj is EvalValue.Err) {
                        val pos = SpreadsheetUtils.parseCellKey(key) ?: continue
                        val raw = sheet.cells[key]?.rawValue.orEmpty()
                        val hint = when (valObj.code) {
                            "#DIV/0!" -> "Division by zero or empty divisor"
                            "#REF!" -> "Invalid or deleted cell reference"
                            "#NAME?" -> "Unrecognized function or named range"
                            "#VALUE!" -> "Wrong argument or data type"
                            "#N/A" -> "Lookup value not found"
                            "#NUM!" -> "Numeric value out of valid domain"
                            "#SPILL!" -> "Blocked spill range — clear obstructing cells"
                            "#CALC!" -> "Dynamic array calculation returned empty"
                            "#CYCLE!" -> "Circular cell reference detected"
                            else -> "Formula evaluation error"
                        }
                        errors.add(FormulaErrorEntry(sheet.name, sIdx, key, pos.first, pos.second, raw, valObj.code, hint))
                    }
                }
            }
            return errors.sortedWith(compareBy({ it.sheetIndex }, { it.row }, { it.col }))
        }
    }

    // Structured formula error descriptor surfaced by the Excel Error Checker dialog
    data class FormulaErrorEntry(
        val sheetName: String,
        val sheetIndex: Int,
        val cellKey: String,
        val row: Int,
        val col: Int,
        val rawFormula: String,
        val errorCode: String,
        val hint: String
    )
}
