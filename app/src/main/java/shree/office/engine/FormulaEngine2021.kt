package shree.office.engine

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.*

// Extended Microsoft Office 2021 / 365 Advanced Formula Evaluator with TRUE 2D Dynamic Array Spilling:
// UNIQUE, FILTER, SORT, SORTBY, SEQUENCE, RANDARRAY, TRANSPOSE, TEXTSPLIT, TEXTBEFORE, TEXTAFTER,
// TOCOL, TOROW, VSTACK, HSTACK, TAKE, DROP, CHOOSECOLS, CHOOSEROWS, WRAPROWS, WRAPCOLS, EXPAND,
// FREQUENCY, MMULT, MDETERM, MINVERSE, XMATCH, Multi-Criteria Stats, Trig/Hyperbolic, Engineering Base
// Conversions, Financial PMT/RATE/IPMT/PPMT/XNPV/XIRR/Depreciation, Date/Time & Info functions.
internal object FormulaEngine2021 {

    internal fun evaluate(
        name: String,
        args: List<FormulaArg>,
        resolveIndirect: (String) -> EvalValue,
        matchesCriterion: (EvalValue, EvalValue) -> Boolean,
        serialToCalendar: (Double) -> Calendar,
        calendarToSerial: (Calendar) -> Double
    ): EvalValue {
        fun scalarAt(i: Int): EvalValue = when (val a = args.getOrNull(i)) {
            is FormulaArg.Scalar -> a.value.toScalar()
            is FormulaArg.Range -> a.matrix.firstOrNull()?.firstOrNull()?.toScalar() ?: EvalValue.Empty
            null -> EvalValue.Empty
        }

        fun matrixAt(i: Int): List<List<EvalValue>>? = when (val a = args.getOrNull(i)) {
            is FormulaArg.Range -> a.matrix
            is FormulaArg.Scalar -> when (val v = a.value) {
                is EvalValue.Matrix -> v.rows
                else -> listOf(listOf(v))
            }
            null -> null
        }

        fun flattenArg(a: FormulaArg?): List<EvalValue> = when (a) {
            is FormulaArg.Range -> a.flatten().flatMap { if (it is EvalValue.Matrix) it.flatten() else listOf(it) }
            is FormulaArg.Scalar -> if (a.value is EvalValue.Matrix) a.value.flatten() else listOf(a.value)
            null -> emptyList()
        }

        fun flattenAll(list: List<FormulaArg>): List<EvalValue> = list.flatMap { flattenArg(it) }

        fun collectNumbers(list: List<FormulaArg>): Pair<List<Double>, EvalValue.Err?> {
            val out = mutableListOf<Double>()
            for (arg in list) {
                when (arg) {
                    is FormulaArg.Scalar -> {
                        val vals = if (arg.value is EvalValue.Matrix) arg.value.flatten() else listOf(arg.value)
                        for (v in vals) {
                            if (v is EvalValue.Err) return emptyList<Double>() to v
                            val d = v.toDoubleOrNull()
                            if (d != null && v !is EvalValue.Empty && (arg.value !is EvalValue.Matrix || v is EvalValue.Num)) {
                                out.add(d)
                            }
                        }
                    }
                    is FormulaArg.Range -> {
                        for (v in arg.flatten()) {
                            if (v is EvalValue.Err) return emptyList<Double>() to v
                            if (v is EvalValue.Num) out.add(v.value)
                        }
                    }
                }
            }
            return out to null
        }

        fun compareEval(a: EvalValue, b: EvalValue): Int {
            val sa = a.toScalar(); val sb = b.toScalar()
            val na = sa.toDoubleOrNull(); val nb = sb.toDoubleOrNull()
            return if (na != null && nb != null && sa !is EvalValue.Str && sb !is EvalValue.Str) {
                na.compareTo(nb)
            } else {
                sa.asPlainString().compareTo(sb.asPlainString(), ignoreCase = true)
            }
        }

        fun wrapMatrix(rows: List<List<EvalValue>>): EvalValue {
            if (rows.isEmpty() || rows.all { it.isEmpty() }) return EvalValue.Err("#CALC!")
            val maxCols = rows.maxOf { it.size }.coerceAtLeast(1)
            val normalized = rows.map { row ->
                if (row.size == maxCols) row else row + List(maxCols - row.size) { EvalValue.Err("#N/A") }
            }
            return if (normalized.size == 1 && normalized[0].size == 1) normalized[0][0]
            else EvalValue.Matrix(normalized)
        }

        fun transposeMatrix(m: List<List<EvalValue>>): List<List<EvalValue>> {
            if (m.isEmpty()) return emptyList()
            val maxCols = m.maxOf { it.size }
            return (0 until maxCols).map { c ->
                m.map { row -> row.getOrElse(c) { EvalValue.Empty } }
            }
        }

        return when (name) {
            // =========================================================================
            // TRUE 2D SPILLING DYNAMIC ARRAYS (MS EXCEL 2021 / 365 EXACT SEMANTICS)
            // =========================================================================
            "UNIQUE" -> {
                val rawMat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val byCol = scalarAt(1).toBooleanOrNull() ?: false
                val exactlyOnce = scalarAt(2).toBooleanOrNull() ?: false

                val working = if (byCol) transposeMatrix(rawMat) else rawMat
                // Excel preserves row tuples when comparing multi-column ranges and skips trailing completely-empty rows
                val filteredRows = working.filter { row -> row.any { it !is EvalValue.Empty && it.asPlainString().isNotEmpty() } }
                if (filteredRows.isEmpty()) return EvalValue.Err("#CALC!")

                fun rowKey(row: List<EvalValue>): String =
                    row.joinToString("\u0001") { it.asPlainString().trim().lowercase(Locale.US) }

                val counts = linkedMapOf<String, Int>()
                val firstByKey = linkedMapOf<String, List<EvalValue>>()
                for (row in filteredRows) {
                    val k = rowKey(row)
                    counts[k] = (counts[k] ?: 0) + 1
                    if (k !in firstByKey) firstByKey[k] = row
                }
                val resultRows = firstByKey.entries
                    .filter { !exactlyOnce || (counts[it.key] ?: 0) == 1 }
                    .map { it.value }

                if (resultRows.isEmpty()) return EvalValue.Err("#CALC!")
                val finalMat = if (byCol) transposeMatrix(resultRows) else resultRows
                wrapMatrix(finalMat)
            }

            "FILTER" -> {
                val dataMat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val includeMat = matrixAt(1) ?: return EvalValue.Err("#VALUE!")
                val fallback = if (args.size > 2) scalarAt(2) else EvalValue.Err("#CALC!")

                val dataRows = dataMat.size
                val dataCols = dataMat.firstOrNull()?.size ?: 0
                val incRows = includeMat.size
                val incCols = includeMat.firstOrNull()?.size ?: 0

                // Filter by rows (vertical mask) or by columns (horizontal mask) matching exact Excel rules
                val result = if (incRows == dataRows && incCols == 1) {
                    dataMat.filterIndexed { r, _ -> includeMat[r].firstOrNull()?.toBooleanOrNull() == true }
                } else if (incRows == 1 && incCols == dataCols) {
                    val keptCols = (0 until dataCols).filter { c -> includeMat[0][c].toBooleanOrNull() == true }
                    if (keptCols.isEmpty()) emptyList()
                    else dataMat.map { row -> keptCols.map { c -> row.getOrElse(c) { EvalValue.Empty } } }
                } else {
                    val flatInc = includeMat.flatten()
                    dataMat.filterIndexed { r, _ -> flatInc.getOrNull(r)?.toBooleanOrNull() == true }
                }
                if (result.isEmpty()) fallback else wrapMatrix(result)
            }

            "SORT" -> {
                val rawMat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val sortIndex = (scalarAt(1).toDoubleOrNull()?.toInt() ?: 1).coerceAtLeast(1) - 1
                val sortOrder = scalarAt(2).toDoubleOrNull()?.toInt() ?: 1 // 1 = asc, -1 = desc
                val byCol = scalarAt(3).toBooleanOrNull() ?: false

                val working = if (byCol) transposeMatrix(rawMat) else rawMat
                val nonEmpty = working.filter { row -> row.any { it !is EvalValue.Empty && it.asPlainString().isNotEmpty() } }
                if (nonEmpty.isEmpty()) return EvalValue.Err("#CALC!")

                val sorted = nonEmpty.sortedWith { r1, r2 ->
                    val a = r1.getOrElse(sortIndex) { EvalValue.Empty }
                    val b = r2.getOrElse(sortIndex) { EvalValue.Empty }
                    val cmp = compareEval(a, b)
                    if (sortOrder < 0) -cmp else cmp
                }
                val finalMat = if (byCol) transposeMatrix(sorted) else sorted
                wrapMatrix(finalMat)
            }

            "SORTBY" -> {
                val dataMat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                if (args.size < 2) return EvalValue.Err("#VALUE!")

                // Collect all (byArray, sortOrder) pairs — supports multi-level sorting like desktop Excel!
                val keys = mutableListOf<Pair<List<EvalValue>, Int>>()
                var idx = 1
                while (idx < args.size) {
                    val byFlat = flattenArg(args[idx])
                    val order = if (idx + 1 < args.size) (scalarAt(idx + 1).toDoubleOrNull()?.toInt() ?: 1) else 1
                    keys.add(byFlat to order)
                    idx += 2
                }
                val indices = dataMat.indices.sortedWith { i1, i2 ->
                    var result = 0
                    for ((byVec, ord) in keys) {
                        val a = byVec.getOrElse(i1) { EvalValue.Empty }
                        val b = byVec.getOrElse(i2) { EvalValue.Empty }
                        val cmp = compareEval(a, b)
                        if (cmp != 0) {
                            result = if (ord < 0) -cmp else cmp
                            break
                        }
                    }
                    result
                }
                wrapMatrix(indices.map { dataMat[it] })
            }

            "SEQUENCE" -> {
                val rows = (scalarAt(0).toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 200)
                val cols = (scalarAt(1).toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 36)
                val start = scalarAt(2).toDoubleOrNull() ?: 1.0
                val step = scalarAt(3).toDoubleOrNull() ?: 1.0
                var k = 0
                val mat = List(rows) {
                    List(cols) {
                        val v = start + k * step
                        k++
                        EvalValue.Num(v)
                    }
                }
                wrapMatrix(mat)
            }

            "RANDARRAY" -> {
                val rows = (scalarAt(0).toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 100)
                val cols = (scalarAt(1).toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 26)
                val lo = scalarAt(2).toDoubleOrNull() ?: 0.0
                val hi = scalarAt(3).toDoubleOrNull() ?: 1.0
                val whole = scalarAt(4).toBooleanOrNull() ?: false
                if (lo > hi) return EvalValue.Err("#VALUE!")
                val mat = List(rows) {
                    List(cols) {
                        val raw = if (whole) {
                            floor(lo + Math.random() * (hi - lo + 1.0)).coerceAtMost(hi)
                        } else {
                            lo + Math.random() * (hi - lo)
                        }
                        EvalValue.Num(raw)
                    }
                }
                wrapMatrix(mat)
            }

            "TRANSPOSE" -> {
                val mat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                wrapMatrix(transposeMatrix(mat))
            }

            "TEXTSPLIT" -> {
                val text = scalarAt(0).asPlainString()
                val colDelim = if (args.size > 1) scalarAt(1).asPlainString() else ""
                val rowDelim = if (args.size > 2) scalarAt(2).asPlainString() else ""
                val ignoreEmpty = if (args.size > 3) (scalarAt(3).toBooleanOrNull() ?: false) else false

                val rowStrings = if (rowDelim.isNotEmpty()) text.split(rowDelim) else listOf(text)
                val rows = rowStrings.mapNotNull { rowStr ->
                    val cols = if (colDelim.isNotEmpty()) rowStr.split(colDelim) else listOf(rowStr)
                    val filtered = if (ignoreEmpty) cols.filter { it.isNotEmpty() } else cols
                    if (ignoreEmpty && filtered.isEmpty()) null else filtered.map { EvalValue.Str(it.trim()) }
                }
                wrapMatrix(rows)
            }

            "TEXTBEFORE" -> {
                val text = scalarAt(0).asPlainString()
                val delim = scalarAt(1).asPlainString()
                val inst = scalarAt(2).toDoubleOrNull()?.toInt() ?: 1
                if (delim.isEmpty()) return EvalValue.Str(text)
                val idx = findNthOccurrence(text, delim, inst)
                if (idx < 0) EvalValue.Err("#N/A") else EvalValue.Str(text.substring(0, idx))
            }

            "TEXTAFTER" -> {
                val text = scalarAt(0).asPlainString()
                val delim = scalarAt(1).asPlainString()
                val inst = scalarAt(2).toDoubleOrNull()?.toInt() ?: 1
                if (delim.isEmpty()) return EvalValue.Str(text)
                val idx = findNthOccurrence(text, delim, inst)
                if (idx < 0) EvalValue.Err("#N/A") else EvalValue.Str(text.substring(idx + delim.length))
            }

            "TOCOL", "TOROW" -> {
                val mat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val ignore = scalarAt(1).toDoubleOrNull()?.toInt() ?: 0 // 0=keep all, 1=ignore blanks, 2=ignore errors, 3=both
                val scanByCol = scalarAt(2).toBooleanOrNull() ?: false
                val ordered = (if (scanByCol) transposeMatrix(mat) else mat).flatten().filter { v ->
                    val isBlank = v is EvalValue.Empty || v.asPlainString().isEmpty()
                    val isErr = v is EvalValue.Err
                    when (ignore) {
                        1 -> !isBlank
                        2 -> !isErr
                        3 -> !isBlank && !isErr
                        else -> true
                    }
                }
                if (ordered.isEmpty()) return EvalValue.Err("#CALC!")
                if (name == "TOCOL") wrapMatrix(ordered.map { listOf(it) })
                else wrapMatrix(listOf(ordered))
            }

            "VSTACK" -> {
                val mats = args.indices.mapNotNull { matrixAt(it) }
                if (mats.isEmpty()) return EvalValue.Err("#VALUE!")
                val maxCols = mats.maxOf { m -> m.maxOfOrNull { it.size } ?: 0 }.coerceAtLeast(1)
                val stacked = mats.flatMap { m ->
                    m.map { row ->
                        if (row.size == maxCols) row else row + List(maxCols - row.size) { EvalValue.Err("#N/A") }
                    }
                }
                wrapMatrix(stacked)
            }

            "HSTACK" -> {
                val mats = args.indices.mapNotNull { matrixAt(it) }
                if (mats.isEmpty()) return EvalValue.Err("#VALUE!")
                val maxRows = mats.maxOf { it.size }.coerceAtLeast(1)
                val stacked = (0 until maxRows).map { r ->
                    mats.flatMap { m ->
                        val cols = m.firstOrNull()?.size ?: 1
                        if (r < m.size) m[r] else List(cols) { EvalValue.Err("#N/A") }
                    }
                }
                wrapMatrix(stacked)
            }

            "TAKE" -> {
                val mat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val rowArg = if (args.size > 1 && scalarAt(1) !is EvalValue.Empty) scalarAt(1).toDoubleOrNull()?.toInt() else null
                val colArg = if (args.size > 2 && scalarAt(2) !is EvalValue.Empty) scalarAt(2).toDoubleOrNull()?.toInt() else null
                val slicedRows = when {
                    rowArg == null -> mat
                    rowArg > 0 -> mat.take(rowArg)
                    rowArg < 0 -> mat.takeLast(-rowArg)
                    else -> return EvalValue.Err("#CALC!")
                }
                val sliced = slicedRows.map { row ->
                    when {
                        colArg == null -> row
                        colArg > 0 -> row.take(colArg)
                        colArg < 0 -> row.takeLast(-colArg)
                        else -> emptyList()
                    }
                }
                wrapMatrix(sliced)
            }

            "DROP" -> {
                val mat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val rowArg = if (args.size > 1 && scalarAt(1) !is EvalValue.Empty) scalarAt(1).toDoubleOrNull()?.toInt() ?: 0 else 0
                val colArg = if (args.size > 2 && scalarAt(2) !is EvalValue.Empty) scalarAt(2).toDoubleOrNull()?.toInt() ?: 0 else 0
                val keptRows = when {
                    rowArg > 0 -> mat.drop(rowArg)
                    rowArg < 0 -> mat.dropLast(-rowArg)
                    else -> mat
                }
                val kept = keptRows.map { row ->
                    when {
                        colArg > 0 -> row.drop(colArg)
                        colArg < 0 -> row.dropLast(-colArg)
                        else -> row
                    }
                }
                wrapMatrix(kept)
            }

            "CHOOSECOLS" -> {
                val mat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val colCount = mat.firstOrNull()?.size ?: return EvalValue.Err("#VALUE!")
                val colIndices = (1 until args.size).map { i ->
                    val raw = scalarAt(i).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                    val resolved = if (raw < 0) colCount + raw else raw - 1
                    if (resolved !in 0 until colCount) return EvalValue.Err("#VALUE!")
                    resolved
                }
                wrapMatrix(mat.map { row -> colIndices.map { c -> row.getOrElse(c) { EvalValue.Empty } } })
            }

            "CHOOSEROWS" -> {
                val mat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val rowCount = mat.size
                val rowIndices = (1 until args.size).map { i ->
                    val raw = scalarAt(i).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                    val resolved = if (raw < 0) rowCount + raw else raw - 1
                    if (resolved !in 0 until rowCount) return EvalValue.Err("#VALUE!")
                    resolved
                }
                wrapMatrix(rowIndices.map { r -> mat[r] })
            }

            "WRAPROWS", "WRAPCOLS" -> {
                val vec = flattenArg(args.getOrNull(0))
                val wrapCount = scalarAt(1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val pad = if (args.size > 2) scalarAt(2) else EvalValue.Err("#N/A")
                if (wrapCount < 1) return EvalValue.Err("#NUM!")
                val chunks = vec.chunked(wrapCount).map { chunk ->
                    if (chunk.size == wrapCount) chunk else chunk + List(wrapCount - chunk.size) { pad }
                }
                wrapMatrix(if (name == "WRAPROWS") chunks else transposeMatrix(chunks))
            }

            "EXPAND" -> {
                val mat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val targetRows = (scalarAt(1).toDoubleOrNull()?.toInt() ?: mat.size).coerceAtMost(200)
                val targetCols = (scalarAt(2).toDoubleOrNull()?.toInt() ?: (mat.firstOrNull()?.size ?: 1)).coerceAtMost(36)
                val pad = if (args.size > 3) scalarAt(3) else EvalValue.Err("#N/A")
                if (targetRows < mat.size || targetCols < (mat.firstOrNull()?.size ?: 0)) return EvalValue.Err("#VALUE!")
                val expanded = (0 until targetRows).map { r ->
                    (0 until targetCols).map { c ->
                        mat.getOrNull(r)?.getOrNull(c) ?: pad
                    }
                }
                wrapMatrix(expanded)
            }

            "FREQUENCY" -> {
                val (dataNums, e1) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                val (bins, e2) = collectNumbers(listOfNotNull(args.getOrNull(1)))
                if (e1 != null) return e1; if (e2 != null) return e2
                val sortedBins = bins.sorted()
                val counts = IntArray(sortedBins.size + 1)
                for (d in dataNums) {
                    var placed = false
                    for (b in sortedBins.indices) {
                        if (d <= sortedBins[b]) { counts[b]++; placed = true; break }
                    }
                    if (!placed) counts[sortedBins.size]++
                }
                wrapMatrix(counts.map { listOf(EvalValue.Num(it.toDouble())) })
            }

            "MMULT" -> {
                val m1 = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val m2 = matrixAt(1) ?: return EvalValue.Err("#VALUE!")
                val r1 = m1.size; val c1 = m1.firstOrNull()?.size ?: 0
                val r2 = m2.size; val c2 = m2.firstOrNull()?.size ?: 0
                if (c1 == 0 || c1 != r2 || c2 == 0) return EvalValue.Err("#VALUE!")
                val prod = List(r1) { i ->
                    List(c2) { j ->
                        var sum = 0.0
                        for (k in 0 until c1) {
                            val a = m1[i][k].toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                            val b = m2[k][j].toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                            sum += a * b
                        }
                        EvalValue.Num(sum)
                    }
                }
                wrapMatrix(prod)
            }

            "MDETERM" -> {
                val m = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val n = m.size
                if (n == 0 || m.any { it.size != n }) return EvalValue.Err("#VALUE!")
                val a = Array(n) { r -> DoubleArray(n) { c -> m[r][c].toDoubleOrNull() ?: return EvalValue.Err("#VALUE!") } }
                EvalValue.Num(determinant(a))
            }

            "MINVERSE" -> {
                val m = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val n = m.size
                if (n == 0 || m.any { it.size != n }) return EvalValue.Err("#VALUE!")
                val a = Array(n) { r -> DoubleArray(n) { c -> m[r][c].toDoubleOrNull() ?: return EvalValue.Err("#VALUE!") } }
                val inv = invertMatrix(a) ?: return EvalValue.Err("#NUM!")
                wrapMatrix(inv.map { row -> row.map { EvalValue.Num(it) } })
            }

            // ---------- EXCEL 2021 MODERN LOOKUP ----------
            "XMATCH" -> {
                val lookup = scalarAt(0)
                val range = flattenArg(args.getOrNull(1))
                if (range.isEmpty()) return EvalValue.Err("#VALUE!")
                val matchMode = scalarAt(2).toDoubleOrNull()?.toInt() ?: 0
                val searchMode = scalarAt(3).toDoubleOrNull()?.toInt() ?: 1
                val order = if (searchMode == -1) range.indices.reversed() else range.indices
                val idx = when (matchMode) {
                    0 -> order.firstOrNull { i ->
                        val it = range[i]
                        it.asPlainString().equals(lookup.asPlainString(), ignoreCase = true) ||
                            (it.toDoubleOrNull() != null && it.toDoubleOrNull() == lookup.toDoubleOrNull())
                    } ?: -1
                    -1 -> {
                        val target = lookup.toDoubleOrNull() ?: return EvalValue.Err("#N/A")
                        var bestIdx = -1; var bestVal = Double.NEGATIVE_INFINITY
                        for (i in order) {
                            val d = range[i].toDoubleOrNull()
                            if (d != null && d <= target && d >= bestVal) { bestVal = d; bestIdx = i }
                        }
                        bestIdx
                    }
                    1 -> {
                        val target = lookup.toDoubleOrNull() ?: return EvalValue.Err("#N/A")
                        var bestIdx = -1; var bestVal = Double.POSITIVE_INFINITY
                        for (i in order) {
                            val d = range[i].toDoubleOrNull()
                            if (d != null && d >= target && d <= bestVal) { bestVal = d; bestIdx = i }
                        }
                        bestIdx
                    }
                    2 -> {
                        val regex = wildcardToRegex(lookup.asPlainString())
                        order.firstOrNull { i -> regex.matches(range[i].asPlainString()) } ?: -1
                    }
                    else -> order.firstOrNull { i -> matchesCriterion(range[i], lookup) } ?: -1
                }
                if (idx < 0) EvalValue.Err("#N/A") else EvalValue.Num((idx + 1).toDouble())
            }

            "LOOKUP" -> {
                val target = scalarAt(0)
                val lookupVec = flattenArg(args.getOrNull(1))
                if (lookupVec.isEmpty()) return EvalValue.Err("#VALUE!")
                val resultVec = if (args.size > 2) flattenArg(args.getOrNull(2)) else lookupVec
                val tNum = target.toDoubleOrNull()
                var matchIdx = -1
                lookupVec.forEachIndexed { idx, v ->
                    val vn = v.toDoubleOrNull()
                    if (tNum != null && vn != null) {
                        if (vn <= tNum) matchIdx = idx
                    } else if (v.asPlainString().compareTo(target.asPlainString(), ignoreCase = true) <= 0) {
                        matchIdx = idx
                    }
                }
                if (matchIdx < 0) EvalValue.Err("#N/A") else resultVec.getOrElse(matchIdx) { EvalValue.Err("#N/A") }
            }

            "INDIRECT" -> {
                val refStr = scalarAt(0).asPlainString().trim()
                if (refStr.isEmpty()) EvalValue.Err("#REF!") else resolveIndirect(refStr)
            }

            "ADDRESS" -> {
                val r = scalarAt(0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val c = scalarAt(1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val absNum = scalarAt(2).toDoubleOrNull()?.toInt() ?: 1
                if (r < 1 || c < 1) EvalValue.Err("#VALUE!") else {
                    val colStr = SpreadsheetUtils.colIndexToName(c - 1)
                    val formatted = when (absNum) {
                        1 -> "$$colStr$$r"
                        2 -> "$colStr$$r"
                        3 -> "$$colStr$r"
                        else -> "$colStr$r"
                    }
                    EvalValue.Str(formatted)
                }
            }

            // ---------- EXCEL 2021 MULTI-CRITERIA & ADVANCED STATISTICS ----------
            "AVERAGEIFS" -> {
                val avgRange = flattenArg(args.getOrNull(0))
                if (avgRange.isEmpty()) return EvalValue.Err("#VALUE!")
                var sum = 0.0; var cnt = 0
                for (i in avgRange.indices) {
                    var ok = true; var p = 1
                    while (p + 1 < args.size) {
                        val cRange = flattenArg(args[p])
                        if (!matchesCriterion(cRange.getOrElse(i) { EvalValue.Empty }, scalarAt(p + 1))) { ok = false; break }
                        p += 2
                    }
                    if (ok) avgRange[i].toDoubleOrNull()?.let { sum += it; cnt++ }
                }
                if (cnt == 0) EvalValue.Err("#DIV/0!") else EvalValue.Num(sum / cnt)
            }
            "MAXIFS" -> {
                val maxRange = flattenArg(args.getOrNull(0))
                if (maxRange.isEmpty()) return EvalValue.Err("#VALUE!")
                var best: Double? = null
                for (i in maxRange.indices) {
                    var ok = true; var p = 1
                    while (p + 1 < args.size) {
                        val cRange = flattenArg(args[p])
                        if (!matchesCriterion(cRange.getOrElse(i) { EvalValue.Empty }, scalarAt(p + 1))) { ok = false; break }
                        p += 2
                    }
                    if (ok) maxRange[i].toDoubleOrNull()?.let { v -> if (best == null || v > best!!) best = v }
                }
                EvalValue.Num(best ?: 0.0)
            }
            "MINIFS" -> {
                val minRange = flattenArg(args.getOrNull(0))
                if (minRange.isEmpty()) return EvalValue.Err("#VALUE!")
                var best: Double? = null
                for (i in minRange.indices) {
                    var ok = true; var p = 1
                    while (p + 1 < args.size) {
                        val cRange = flattenArg(args[p])
                        if (!matchesCriterion(cRange.getOrElse(i) { EvalValue.Empty }, scalarAt(p + 1))) { ok = false; break }
                        p += 2
                    }
                    if (ok) minRange[i].toDoubleOrNull()?.let { v -> if (best == null || v < best!!) best = v }
                }
                EvalValue.Num(best ?: 0.0)
            }
            "STDEV.P", "STDEVP" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                if (nums.isEmpty()) EvalValue.Err("#DIV/0!") else {
                    val m = nums.average()
                    EvalValue.Num(sqrt(nums.sumOf { (it - m).pow(2) } / nums.size))
                }
            }
            "VAR.P", "VARP" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                if (nums.isEmpty()) EvalValue.Err("#DIV/0!") else {
                    val m = nums.average()
                    EvalValue.Num(nums.sumOf { (it - m).pow(2) } / nums.size)
                }
            }
            "QUARTILE", "QUARTILE.INC" -> {
                val (nums, err) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                if (err != null) return err
                val quart = scalarAt(1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (nums.isEmpty() || quart !in 0..4) EvalValue.Err("#NUM!") else {
                    val k = quart / 4.0
                    val sorted = nums.sorted()
                    val posIdx = k * (sorted.size - 1)
                    val lo = floor(posIdx).toInt(); val hi = ceil(posIdx).toInt()
                    EvalValue.Num(sorted[lo] + (posIdx - lo) * (sorted[hi] - sorted[lo]))
                }
            }
            "GEOMEAN" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                if (nums.isEmpty() || nums.any { it <= 0.0 }) EvalValue.Err("#NUM!")
                else EvalValue.Num(exp(nums.sumOf { ln(it) } / nums.size))
            }
            "HARMEAN" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                if (nums.isEmpty() || nums.any { it <= 0.0 }) EvalValue.Err("#NUM!")
                else EvalValue.Num(nums.size / nums.sumOf { 1.0 / it })
            }
            "TRIMMEAN" -> {
                val (nums, err) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                if (err != null) return err
                val pct = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (nums.isEmpty() || pct < 0.0 || pct >= 1.0) EvalValue.Err("#NUM!") else {
                    val dropEach = floor(nums.size * pct / 2.0).toInt()
                    val trimmed = nums.sorted().drop(dropEach).dropLast(dropEach)
                    if (trimmed.isEmpty()) EvalValue.Err("#NUM!") else EvalValue.Num(trimmed.average())
                }
            }
            "DEVSQ" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                if (nums.isEmpty()) EvalValue.Num(0.0) else {
                    val m = nums.average()
                    EvalValue.Num(nums.sumOf { (it - m).pow(2) })
                }
            }
            "AVEDEV" -> {
                val (nums, err) = collectNumbers(args)
                if (err != null) return err
                if (nums.isEmpty()) EvalValue.Err("#NUM!") else {
                    val m = nums.average()
                    EvalValue.Num(nums.sumOf { abs(it - m) } / nums.size)
                }
            }
            "SLOPE", "INTERCEPT" -> {
                val (ys, e1) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                val (xs, e2) = collectNumbers(listOfNotNull(args.getOrNull(1)))
                if (e1 != null) return e1; if (e2 != null) return e2
                val n = min(xs.size, ys.size)
                if (n < 2) EvalValue.Err("#DIV/0!") else {
                    val mx = xs.take(n).average(); val my = ys.take(n).average()
                    var num = 0.0; var den = 0.0
                    for (i in 0 until n) { num += (xs[i] - mx) * (ys[i] - my); den += (xs[i] - mx).pow(2) }
                    if (den == 0.0) EvalValue.Err("#DIV/0!") else {
                        val slope = num / den
                        EvalValue.Num(if (name == "SLOPE") slope else my - slope * mx)
                    }
                }
            }
            "FORECAST", "FORECAST.LINEAR" -> {
                val x = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val (ys, e1) = collectNumbers(listOfNotNull(args.getOrNull(1)))
                val (xs, e2) = collectNumbers(listOfNotNull(args.getOrNull(2)))
                if (e1 != null) return e1; if (e2 != null) return e2
                val n = min(xs.size, ys.size)
                if (n < 2) EvalValue.Err("#DIV/0!") else {
                    val mx = xs.take(n).average(); val my = ys.take(n).average()
                    var num = 0.0; var den = 0.0
                    for (i in 0 until n) { num += (xs[i] - mx) * (ys[i] - my); den += (xs[i] - mx).pow(2) }
                    if (den == 0.0) EvalValue.Err("#DIV/0!") else {
                        val slope = num / den
                        EvalValue.Num((my - slope * mx) + slope * x)
                    }
                }
            }
            "SUBTOTAL", "AGGREGATE" -> {
                val fnNum = (scalarAt(0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")) % 100
                val dataArgs = if (name == "AGGREGATE") args.drop(2) else args.drop(1)
                val (nums, _) = collectNumbers(dataArgs)
                when (fnNum) {
                    1 -> if (nums.isEmpty()) EvalValue.Err("#DIV/0!") else EvalValue.Num(nums.average())
                    2 -> EvalValue.Num(nums.size.toDouble())
                    3 -> EvalValue.Num(flattenAll(dataArgs).count { it !is EvalValue.Empty && it.asPlainString().isNotEmpty() }.toDouble())
                    4 -> EvalValue.Num(nums.maxOrNull() ?: 0.0)
                    5 -> EvalValue.Num(nums.minOrNull() ?: 0.0)
                    6 -> EvalValue.Num(if (nums.isEmpty()) 0.0 else nums.fold(1.0) { a, b -> a * b })
                    7 -> if (nums.size < 2) EvalValue.Err("#DIV/0!") else { val m = nums.average(); EvalValue.Num(sqrt(nums.sumOf { (it - m).pow(2) } / (nums.size - 1))) }
                    8 -> if (nums.isEmpty()) EvalValue.Err("#DIV/0!") else { val m = nums.average(); EvalValue.Num(sqrt(nums.sumOf { (it - m).pow(2) } / nums.size)) }
                    9 -> EvalValue.Num(nums.sum())
                    10 -> if (nums.size < 2) EvalValue.Err("#DIV/0!") else { val m = nums.average(); EvalValue.Num(nums.sumOf { (it - m).pow(2) } / (nums.size - 1)) }
                    11 -> if (nums.isEmpty()) EvalValue.Err("#DIV/0!") else { val m = nums.average(); EvalValue.Num(nums.sumOf { (it - m).pow(2) } / nums.size) }
                    else -> EvalValue.Err("#VALUE!")
                }
            }

            // ---------- EXCEL 2021 MATH, TRIG & BASE CONVERSIONS ----------
            "QUOTIENT" -> {
                val a = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val b = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (b == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(truncate(a / b))
            }
            "PERMUT" -> {
                val n = scalarAt(0).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val k = scalarAt(1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (n < 0 || k < 0 || k > n) EvalValue.Err("#NUM!") else {
                    var res = 1.0
                    for (i in 0 until k) res *= (n - i)
                    EvalValue.Num(res)
                }
            }
            "SQRTPI" -> {
                val v = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (v < 0.0) EvalValue.Err("#NUM!") else EvalValue.Num(sqrt(v * PI))
            }
            "SUMX2MY2", "SUMX2PY2", "SUMXMY2" -> {
                val (xs, e1) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                val (ys, e2) = collectNumbers(listOfNotNull(args.getOrNull(1)))
                if (e1 != null) return e1; if (e2 != null) return e2
                val n = min(xs.size, ys.size)
                var sum = 0.0
                for (i in 0 until n) {
                    sum += when (name) {
                        "SUMX2MY2" -> xs[i] * xs[i] - ys[i] * ys[i]
                        "SUMX2PY2" -> xs[i] * xs[i] + ys[i] * ys[i]
                        else -> (xs[i] - ys[i]).pow(2)
                    }
                }
                EvalValue.Num(sum)
            }
            "ASIN" -> scalarAt(0).toDoubleOrNull()?.let { if (it !in -1.0..1.0) EvalValue.Err("#NUM!") else EvalValue.Num(asin(it)) } ?: EvalValue.Err("#VALUE!")
            "ACOS" -> scalarAt(0).toDoubleOrNull()?.let { if (it !in -1.0..1.0) EvalValue.Err("#NUM!") else EvalValue.Num(acos(it)) } ?: EvalValue.Err("#VALUE!")
            "ATAN" -> scalarAt(0).toDoubleOrNull()?.let { EvalValue.Num(atan(it)) } ?: EvalValue.Err("#VALUE!")
            "ATAN2" -> {
                val x = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val y = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (x == 0.0 && y == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(atan2(y, x))
            }
            "SINH" -> scalarAt(0).toDoubleOrNull()?.let { EvalValue.Num(sinh(it)) } ?: EvalValue.Err("#VALUE!")
            "COSH" -> scalarAt(0).toDoubleOrNull()?.let { EvalValue.Num(cosh(it)) } ?: EvalValue.Err("#VALUE!")
            "TANH" -> scalarAt(0).toDoubleOrNull()?.let { EvalValue.Num(tanh(it)) } ?: EvalValue.Err("#VALUE!")
            "COT" -> scalarAt(0).toDoubleOrNull()?.let { val t = tan(it); if (t == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(1.0 / t) } ?: EvalValue.Err("#VALUE!")
            "SEC" -> scalarAt(0).toDoubleOrNull()?.let { val c = cos(it); if (c == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(1.0 / c) } ?: EvalValue.Err("#VALUE!")
            "CSC" -> scalarAt(0).toDoubleOrNull()?.let { val s = sin(it); if (s == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(1.0 / s) } ?: EvalValue.Err("#VALUE!")
            "BASE" -> {
                val num = scalarAt(0).toDoubleOrNull()?.toLong() ?: return EvalValue.Err("#VALUE!")
                val radix = scalarAt(1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val minLen = scalarAt(2).toDoubleOrNull()?.toInt() ?: 0
                if (num < 0 || radix !in 2..36) EvalValue.Err("#NUM!") else {
                    EvalValue.Str(num.toString(radix).uppercase(Locale.US).padStart(minLen.coerceIn(0, 64), '0'))
                }
            }
            "DECIMAL" -> {
                val txt = scalarAt(0).asPlainString().trim()
                val radix = scalarAt(1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (radix !in 2..36) EvalValue.Err("#NUM!") else txt.toLongOrNull(radix)?.let { EvalValue.Num(it.toDouble()) } ?: EvalValue.Err("#NUM!")
            }
            "DEC2HEX" -> scalarAt(0).toDoubleOrNull()?.toLong()?.let { EvalValue.Str(it.toString(16).uppercase(Locale.US)) } ?: EvalValue.Err("#VALUE!")
            "HEX2DEC" -> scalarAt(0).asPlainString().trim().toLongOrNull(16)?.let { EvalValue.Num(it.toDouble()) } ?: EvalValue.Err("#VALUE!")
            "DEC2OCT" -> scalarAt(0).toDoubleOrNull()?.toLong()?.let { EvalValue.Str(it.toString(8)) } ?: EvalValue.Err("#VALUE!")
            "OCT2DEC" -> scalarAt(0).asPlainString().trim().toLongOrNull(8)?.let { EvalValue.Num(it.toDouble()) } ?: EvalValue.Err("#VALUE!")
            "ARABIC" -> {
                val rom = scalarAt(0).asPlainString().trim().uppercase(Locale.US)
                val map = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
                if (rom.isEmpty()) EvalValue.Num(0.0) else {
                    var total = 0; var prev = 0
                    for (ch in rom.reversed()) {
                        val v = map[ch] ?: return EvalValue.Err("#VALUE!")
                        if (v < prev) total -= v else total += v
                        prev = v
                    }
                    EvalValue.Num(total.toDouble())
                }
            }

            // ---------- EXCEL 2021 TEXT & INFORMATION ----------
            "CONCATENATE" -> EvalValue.Str(flattenAll(args).joinToString("") { it.asPlainString() })
            "TEXT" -> {
                val v = scalarAt(0)
                val fmt = scalarAt(1).asPlainString()
                val n = v.toDoubleOrNull()
                if (n == null) EvalValue.Str(v.asPlainString()) else {
                    when {
                        fmt.contains("yyyy", ignoreCase = true) || fmt.contains("mmm", ignoreCase = true) || fmt.contains("dd", ignoreCase = true) -> {
                            val millis = ((n - 25569.0) * 86400000.0).toLong()
                            val javaFmt = fmt.replace("mm", "MM").replace("mmmm", "MMMM").replace("mmm", "MMM")
                            runCatching { SimpleDateFormat(javaFmt, Locale.US).format(Date(millis)) }.getOrElse { v.asPlainString() }
                        }
                        fmt.contains("%") -> DecimalFormat(fmt, java.text.DecimalFormatSymbols(Locale.US)).format(n)
                        else -> runCatching { DecimalFormat(fmt, java.text.DecimalFormatSymbols(Locale.US)).format(n) }.getOrElse { v.asPlainString() }
                    }.let { EvalValue.Str(it) }
                }
            }
            "NUMBERVALUE" -> {
                val raw = scalarAt(0).asPlainString().trim()
                val decSep = scalarAt(1).asPlainString().ifEmpty { "." }
                val grpSep = scalarAt(2).asPlainString().ifEmpty { "," }
                val norm = raw.replace(grpSep, "").replace(decSep, ".").replace(" ", "")
                norm.toDoubleOrNull()?.let { EvalValue.Num(it) } ?: EvalValue.Err("#VALUE!")
            }
            "CLEAN" -> EvalValue.Str(scalarAt(0).asPlainString().filter { it.code >= 32 })
            "DOLLAR" -> {
                val v = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val dec = (scalarAt(1).toDoubleOrNull()?.toInt() ?: 2).coerceIn(0, 6)
                val pattern = if (dec > 0) "#,##0." + "0".repeat(dec) else "#,##0"
                EvalValue.Str("$" + DecimalFormat(pattern, java.text.DecimalFormatSymbols(Locale.US)).format(v))
            }
            "T" -> when (val v = scalarAt(0)) {
                is EvalValue.Str -> v
                else -> EvalValue.Str("")
            }
            "N" -> when (val v = scalarAt(0)) {
                is EvalValue.Num -> v
                is EvalValue.Bool -> EvalValue.Num(if (v.value) 1.0 else 0.0)
                is EvalValue.Err -> v
                else -> EvalValue.Num(0.0)
            }
            "TYPE" -> {
                val arg0 = args.getOrNull(0)
                val code = when {
                    arg0 is FormulaArg.Range -> 64.0
                    arg0 is FormulaArg.Scalar && arg0.value is EvalValue.Matrix -> 64.0
                    else -> when (scalarAt(0)) {
                        is EvalValue.Num, EvalValue.Empty -> 1.0
                        is EvalValue.Str -> 2.0
                        is EvalValue.Bool -> 4.0
                        is EvalValue.Err -> 16.0
                        is EvalValue.Matrix -> 64.0
                    }
                }
                EvalValue.Num(code)
            }
            "ISODD" -> scalarAt(0).toDoubleOrNull()?.let { EvalValue.Bool(abs(truncate(it).toLong()) % 2L == 1L) } ?: EvalValue.Err("#VALUE!")
            "ISEVEN" -> scalarAt(0).toDoubleOrNull()?.let { EvalValue.Bool(abs(truncate(it).toLong()) % 2L == 0L) } ?: EvalValue.Err("#VALUE!")
            "ISLOGICAL" -> EvalValue.Bool(scalarAt(0) is EvalValue.Bool)
            "ISNA" -> EvalValue.Bool((scalarAt(0) as? EvalValue.Err)?.code == "#N/A")
            "ISNONTEXT" -> EvalValue.Bool(scalarAt(0) !is EvalValue.Str)
            "NA" -> EvalValue.Err("#N/A")

            // ---------- EXCEL 2021 DATE & TIME ----------
            "DATEDIF" -> {
                val s = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val e = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val unit = scalarAt(2).asPlainString().trim().uppercase(Locale.US)
                if (e < s) return EvalValue.Err("#NUM!")
                val c1 = serialToCalendar(s); val c2 = serialToCalendar(e)
                var years = c2.get(Calendar.YEAR) - c1.get(Calendar.YEAR)
                var months = c2.get(Calendar.MONTH) - c1.get(Calendar.MONTH)
                var days = c2.get(Calendar.DAY_OF_MONTH) - c1.get(Calendar.DAY_OF_MONTH)
                if (days < 0) { months--; days += 30 }
                if (months < 0) { years--; months += 12 }
                when (unit) {
                    "Y" -> EvalValue.Num(years.toDouble())
                    "M" -> EvalValue.Num((years * 12 + months).toDouble())
                    "D" -> EvalValue.Num(floor(e - s))
                    "YM" -> EvalValue.Num(months.toDouble())
                    "MD" -> EvalValue.Num(days.toDouble())
                    "YD" -> EvalValue.Num(floor(e - s) % 365.0)
                    else -> EvalValue.Err("#NUM!")
                }
            }
            "WORKDAY" -> {
                val start = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val delta = scalarAt(1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val step = if (delta >= 0) 1 else -1
                var remaining = abs(delta)
                var cur = floor(start)
                while (remaining > 0) {
                    cur += step
                    val dow = serialToCalendar(cur).get(Calendar.DAY_OF_WEEK)
                    if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) remaining--
                }
                EvalValue.Num(cur)
            }
            "WEEKNUM", "ISOWEEKNUM" -> {
                val serial = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val cal = serialToCalendar(serial)
                if (name == "ISOWEEKNUM") cal.firstDayOfWeek = Calendar.MONDAY
                EvalValue.Num(cal.get(Calendar.WEEK_OF_YEAR).toDouble())
            }
            "YEARFRAC" -> {
                val s = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val e = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                EvalValue.Num(abs(e - s) / 365.25)
            }
            "DAYS360" -> {
                val s = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val e = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val c1 = serialToCalendar(s); val c2 = serialToCalendar(e)
                val d1 = min(c1.get(Calendar.DAY_OF_MONTH), 30)
                val d2 = min(c2.get(Calendar.DAY_OF_MONTH), 30)
                val diff = (c2.get(Calendar.YEAR) - c1.get(Calendar.YEAR)) * 360 +
                    (c2.get(Calendar.MONTH) - c1.get(Calendar.MONTH)) * 30 + (d2 - d1)
                EvalValue.Num(diff.toDouble())
            }
            "TIME" -> {
                val h = scalarAt(0).toDoubleOrNull() ?: 0.0
                val m = scalarAt(1).toDoubleOrNull() ?: 0.0
                val s = scalarAt(2).toDoubleOrNull() ?: 0.0
                EvalValue.Num(((h * 3600.0 + m * 60.0 + s) / 86400.0).mod(1.0))
            }
            "HOUR" -> scalarAt(0).toDoubleOrNull()?.let { EvalValue.Num(floor((it.mod(1.0)) * 24.0)) } ?: EvalValue.Err("#VALUE!")
            "MINUTE" -> scalarAt(0).toDoubleOrNull()?.let { EvalValue.Num(floor(((it.mod(1.0)) * 1440.0) % 60.0)) } ?: EvalValue.Err("#VALUE!")
            "SECOND" -> scalarAt(0).toDoubleOrNull()?.let { EvalValue.Num(round(((it.mod(1.0)) * 86400.0) % 60.0)) } ?: EvalValue.Err("#VALUE!")
            "DATEVALUE" -> {
                val text = scalarAt(0).asPlainString().trim()
                val patterns = listOf("yyyy-MM-dd", "dd-MMM-yyyy", "MM/dd/yyyy", "dd/MM/yyyy")
                var parsed: Date? = null
                for (p in patterns) {
                    parsed = runCatching { SimpleDateFormat(p, Locale.US).apply { isLenient = false }.parse(text) }.getOrNull()
                    if (parsed != null) break
                }
                if (parsed == null) EvalValue.Err("#VALUE!") else {
                    val cal = Calendar.getInstance().apply { time = parsed }
                    EvalValue.Num(floor(calendarToSerial(cal)))
                }
            }

            // ---------- EXCEL 2021 FINANCIAL ----------
            "RATE" -> {
                val nper = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val pmt = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val pv = scalarAt(2).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val fv = scalarAt(3).toDoubleOrNull() ?: 0.0
                var rate = scalarAt(4).toDoubleOrNull() ?: 0.1
                if (nper <= 0.0) return EvalValue.Err("#NUM!")
                for (iter in 0 until 80) {
                    val f = if (abs(rate) < 1e-10) pv + pmt * nper + fv
                    else pv * (1 + rate).pow(nper) + pmt * ((1 + rate).pow(nper) - 1) / rate + fv
                    val eps = 1e-6
                    val r2 = rate + eps
                    val f2 = pv * (1 + r2).pow(nper) + pmt * ((1 + r2).pow(nper) - 1) / r2 + fv
                    val df = (f2 - f) / eps
                    if (abs(df) < 1e-12) break
                    val next = rate - f / df
                    if (abs(next - rate) < 1e-8) { rate = next; break }
                    rate = next
                }
                if (rate.isNaN() || rate.isInfinite()) EvalValue.Err("#NUM!") else EvalValue.Num(rate)
            }
            "IPMT", "PPMT" -> {
                val rate = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val per = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val nper = scalarAt(2).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val pv = scalarAt(3).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val fv = scalarAt(4).toDoubleOrNull() ?: 0.0
                if (per < 1 || per > nper || nper <= 0) return EvalValue.Err("#NUM!")
                val pmt = if (rate == 0.0) -(pv + fv) / nper else {
                    val factor = (1.0 + rate).pow(nper)
                    -(pv * rate * factor + fv * rate) / (factor - 1.0)
                }
                val balBefore = if (rate == 0.0) pv + pmt * (per - 1.0) else {
                    val fPrev = (1.0 + rate).pow(per - 1.0)
                    pv * fPrev + pmt * (fPrev - 1.0) / rate
                }
                val ipmt = -balBefore * rate
                EvalValue.Num(if (name == "IPMT") ipmt else pmt - ipmt)
            }
            "EFFECT" -> {
                val nom = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val npery = scalarAt(1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (nom <= 0.0 || npery < 1) EvalValue.Err("#NUM!") else EvalValue.Num((1.0 + nom / npery).pow(npery) - 1.0)
            }
            "NOMINAL" -> {
                val eff = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val npery = scalarAt(1).toDoubleOrNull()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (eff <= 0.0 || npery < 1) EvalValue.Err("#NUM!") else EvalValue.Num(npery * ((1.0 + eff).pow(1.0 / npery) - 1.0))
            }
            "MIRR" -> {
                val (flows, err) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                if (err != null) return err
                val finRate = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val reinvRate = scalarAt(2).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val n = flows.size
                if (n < 2) return EvalValue.Err("#DIV/0!")
                var pvNeg = 0.0; var fvPos = 0.0
                flows.forEachIndexed { t, cf ->
                    if (cf < 0) pvNeg += cf / (1.0 + finRate).pow(t)
                    else fvPos += cf * (1.0 + reinvRate).pow(n - 1 - t)
                }
                if (pvNeg == 0.0 || fvPos == 0.0) EvalValue.Err("#DIV/0!")
                else EvalValue.Num((-fvPos / pvNeg).pow(1.0 / (n - 1)) - 1.0)
            }
            "DB", "DDB", "SYD" -> {
                val cost = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val salvage = scalarAt(1).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val life = scalarAt(2).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val per = scalarAt(3).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                if (life <= 0 || per < 1 || per > life) return EvalValue.Err("#NUM!")
                when (name) {
                    "SYD" -> EvalValue.Num((cost - salvage) * (life - per + 1.0) * 2.0 / (life * (life + 1.0)))
                    "DDB" -> {
                        val factor = scalarAt(4).toDoubleOrNull() ?: 2.0
                        var book = cost; var dep = 0.0
                        for (p in 1..per.toInt()) {
                            dep = min(book * (factor / life), (book - salvage).coerceAtLeast(0.0))
                            book -= dep
                        }
                        EvalValue.Num(dep)
                    }
                    else -> {
                        val rate = round((1.0 - (salvage / cost.coerceAtLeast(1e-9)).pow(1.0 / life)) * 1000.0) / 1000.0
                        var book = cost; var dep = 0.0
                        for (p in 1..per.toInt()) {
                            dep = book * rate
                            book -= dep
                        }
                        EvalValue.Num(dep)
                    }
                }
            }
            "XNPV" -> {
                val rate = scalarAt(0).toDoubleOrNull() ?: return EvalValue.Err("#VALUE!")
                val (flows, e1) = collectNumbers(listOfNotNull(args.getOrNull(1)))
                val (dates, e2) = collectNumbers(listOfNotNull(args.getOrNull(2)))
                if (e1 != null) return e1; if (e2 != null) return e2
                val n = min(flows.size, dates.size)
                if (n == 0) return EvalValue.Err("#NUM!")
                val d0 = dates[0]
                var sum = 0.0
                for (i in 0 until n) sum += flows[i] / (1.0 + rate).pow((dates[i] - d0) / 365.0)
                EvalValue.Num(sum)
            }
            "XIRR" -> {
                val (flows, e1) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                val (dates, e2) = collectNumbers(listOfNotNull(args.getOrNull(1)))
                if (e1 != null) return e1; if (e2 != null) return e2
                val n = min(flows.size, dates.size)
                if (n < 2) return EvalValue.Err("#NUM!")
                val d0 = dates[0]
                var guess = scalarAt(2).toDoubleOrNull() ?: 0.1
                for (iter in 0 until 80) {
                    var f = 0.0; var df = 0.0
                    for (i in 0 until n) {
                        val yr = (dates[i] - d0) / 365.0
                        f += flows[i] / (1.0 + guess).pow(yr)
                        df -= yr * flows[i] / (1.0 + guess).pow(yr + 1.0)
                    }
                    if (abs(df) < 1e-12) break
                    val next = guess - f / df
                    if (abs(next - guess) < 1e-7) { guess = next; break }
                    guess = next
                }
                if (guess.isNaN() || guess.isInfinite()) EvalValue.Err("#NUM!") else EvalValue.Num(guess)
            }

            // =========================================================================
            // EXCEL 365 REGEX, TEXT SERIALIZATION & ARRAY HELPERS
            // =========================================================================
            "REGEXTEST" -> {
                val text = scalarAt(0).asPlainString()
                val pat = scalarAt(1).asPlainString()
                val caseInsensitive = (scalarAt(2).toDoubleOrNull()?.toInt() ?: 0) == 1
                val opts = if (caseInsensitive) setOf(RegexOption.IGNORE_CASE) else emptySet()
                val regex = runCatching { Regex(pat, opts) }.getOrNull() ?: return EvalValue.Err("#VALUE!")
                EvalValue.Bool(regex.containsMatchIn(text))
            }
            "REGEXEXTRACT" -> {
                val text = scalarAt(0).asPlainString()
                val pat = scalarAt(1).asPlainString()
                val returnMode = scalarAt(2).toDoubleOrNull()?.toInt() ?: 0 // 0=first match, 1=all matches, 2=capture groups
                val caseInsensitive = (scalarAt(3).toDoubleOrNull()?.toInt() ?: 0) == 1
                val opts = if (caseInsensitive) setOf(RegexOption.IGNORE_CASE) else emptySet()
                val regex = runCatching { Regex(pat, opts) }.getOrNull() ?: return EvalValue.Err("#VALUE!")
                when (returnMode) {
                    1 -> {
                        val all = regex.findAll(text).map { EvalValue.Str(it.value) }.toList()
                        if (all.isEmpty()) EvalValue.Err("#N/A") else EvalValue.Matrix(listOf(all))
                    }
                    2 -> {
                        val m = regex.find(text) ?: return EvalValue.Err("#N/A")
                        val groups = m.groupValues.drop(1).map { EvalValue.Str(it) }
                        if (groups.isEmpty()) EvalValue.Str(m.value) else EvalValue.Matrix(listOf(groups))
                    }
                    else -> regex.find(text)?.let { EvalValue.Str(it.value) } ?: EvalValue.Err("#N/A")
                }
            }
            "REGEXREPLACE" -> {
                val text = scalarAt(0).asPlainString()
                val pat = scalarAt(1).asPlainString()
                val repl = scalarAt(2).asPlainString()
                val occurrence = scalarAt(3).toDoubleOrNull()?.toInt() ?: 0 // 0 = all
                val caseInsensitive = (scalarAt(4).toDoubleOrNull()?.toInt() ?: 0) == 1
                val opts = if (caseInsensitive) setOf(RegexOption.IGNORE_CASE) else emptySet()
                val regex = runCatching { Regex(pat, opts) }.getOrNull() ?: return EvalValue.Err("#VALUE!")
                if (occurrence == 0) {
                    EvalValue.Str(regex.replace(text, repl))
                } else {
                    val matches = regex.findAll(text).toList()
                    val targetIdx = if (occurrence > 0) occurrence - 1 else matches.size + occurrence
                    val m = matches.getOrNull(targetIdx) ?: return EvalValue.Str(text)
                    val out = StringBuilder(text)
                    out.replace(m.range.first, m.range.last + 1, regex.replaceFirst(m.value, repl))
                    EvalValue.Str(out.toString())
                }
            }
            "VALUETOTEXT" -> {
                val v = scalarAt(0)
                val strict = (scalarAt(1).toDoubleOrNull()?.toInt() ?: 0) == 1
                when (v) {
                    is EvalValue.Str -> EvalValue.Str(if (strict) "\"${v.value}\"" else v.value)
                    else -> EvalValue.Str(v.asPlainString())
                }
            }
            "ARRAYTOTEXT" -> {
                val mat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                val strict = (scalarAt(1).toDoubleOrNull()?.toInt() ?: 0) == 1
                fun fmt(v: EvalValue): String = when (v) {
                    is EvalValue.Str -> if (strict) "\"${v.value}\"" else v.value
                    else -> v.asPlainString()
                }
                if (strict) {
                    EvalValue.Str("{" + mat.joinToString(";") { r -> r.joinToString(",") { fmt(it) } } + "}")
                } else {
                    EvalValue.Str(mat.flatten().joinToString(", ") { fmt(it) })
                }
            }
            "PERCENTOF" -> {
                val (sub, e1) = collectNumbers(listOfNotNull(args.getOrNull(0)))
                val (all, e2) = collectNumbers(listOfNotNull(args.getOrNull(1)))
                if (e1 != null) return e1; if (e2 != null) return e2
                val denom = all.sum()
                if (denom == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(sub.sum() / denom)
            }
            "TRIMRANGE" -> {
                val mat = matrixAt(0) ?: return EvalValue.Err("#VALUE!")
                var rStart = 0; var rEnd = mat.lastIndex
                while (rStart <= rEnd && mat[rStart].all { it is EvalValue.Empty || it.asPlainString().isEmpty() }) rStart++
                while (rEnd >= rStart && mat[rEnd].all { it is EvalValue.Empty || it.asPlainString().isEmpty() }) rEnd--
                if (rStart > rEnd) return EvalValue.Err("#CALC!")
                val subRows = mat.subList(rStart, rEnd + 1)
                val maxC = subRows.maxOfOrNull { it.size } ?: 0
                var cStart = 0; var cEnd = maxC - 1
                while (cStart <= cEnd && subRows.all { row -> row.getOrNull(cStart).let { it == null || it is EvalValue.Empty || it.asPlainString().isEmpty() } }) cStart++
                while (cEnd >= cStart && subRows.all { row -> row.getOrNull(cEnd).let { it == null || it is EvalValue.Empty || it.asPlainString().isEmpty() } }) cEnd--
                if (cStart > cEnd) return EvalValue.Err("#CALC!")
                wrapMatrix(subRows.map { it.subList(cStart, (cEnd + 1).coerceAtMost(it.size)) })
            }
            "ISOMITTED" -> EvalValue.Bool(args.isEmpty() || args[0] is FormulaArg.Scalar && (args[0] as FormulaArg.Scalar).value is EvalValue.Empty)

            else -> EvalValue.Err("#NAME?")
        }
    }

    // Finds 1-based Nth (or negative from end) occurrence of delimiter in text
    private fun findNthOccurrence(text: String, delim: String, instance: Int): Int {
        if (instance == 0) return -1
        if (instance > 0) {
            var from = 0; var count = 0
            while (from <= text.length) {
                val pos = text.indexOf(delim, from, ignoreCase = false)
                if (pos < 0) return -1
                count++
                if (count == instance) return pos
                from = pos + delim.length
            }
            return -1
        } else {
            var from = text.length; var count = 0
            val target = -instance
            while (from >= 0) {
                val pos = text.lastIndexOf(delim, from)
                if (pos < 0) return -1
                count++
                if (count == target) return pos
                from = pos - 1
            }
            return -1
        }
    }

    // Converts Excel wildcard pattern (*, ?, ~) into case-insensitive Regex
    internal fun wildcardToRegex(pattern: String): Regex {
        val sb = StringBuilder("^")
        var i = 0
        while (i < pattern.length) {
            when (val ch = pattern[i]) {
                '~' -> {
                    if (i + 1 < pattern.length) {
                        sb.append(Regex.escape(pattern[i + 1].toString()))
                        i += 2
                    } else {
                        sb.append("~"); i++
                    }
                }
                '*' -> { sb.append(".*"); i++ }
                '?' -> { sb.append("."); i++ }
                else -> { sb.append(Regex.escape(ch.toString())); i++ }
            }
        }
        sb.append("$")
        return Regex(sb.toString(), RegexOption.IGNORE_CASE)
    }

    // LU-style Gaussian elimination determinant for MDETERM
    private fun determinant(src: Array<DoubleArray>): Double {
        val n = src.size
        val a = Array(n) { src[it].copyOf() }
        var det = 1.0
        for (i in 0 until n) {
            var pivot = i
            for (r in i + 1 until n) if (abs(a[r][i]) > abs(a[pivot][i])) pivot = r
            if (abs(a[pivot][i]) < 1e-12) return 0.0
            if (pivot != i) {
                val tmp = a[i]; a[i] = a[pivot]; a[pivot] = tmp
                det = -det
            }
            det *= a[i][i]
            for (r in i + 1 until n) {
                val factor = a[r][i] / a[i][i]
                for (c in i + 1 until n) a[r][c] -= factor * a[i][c]
            }
        }
        return det
    }

    // Gauss-Jordan matrix inversion for MINVERSE
    private fun invertMatrix(src: Array<DoubleArray>): Array<DoubleArray>? {
        val n = src.size
        val aug = Array(n) { r ->
            DoubleArray(2 * n) { c -> if (c < n) src[r][c] else if (c - n == r) 1.0 else 0.0 }
        }
        for (i in 0 until n) {
            var pivot = i
            for (r in i + 1 until n) if (abs(aug[r][i]) > abs(aug[pivot][i])) pivot = r
            if (abs(aug[pivot][i]) < 1e-12) return null
            if (pivot != i) {
                val tmp = aug[i]; aug[i] = aug[pivot]; aug[pivot] = tmp
            }
            val div = aug[i][i]
            for (c in 0 until 2 * n) aug[i][c] /= div
            for (r in 0 until n) {
                if (r == i) continue
                val f = aug[r][i]
                for (c in 0 until 2 * n) aug[r][c] -= f * aug[i][c]
            }
        }
        return Array(n) { r -> DoubleArray(n) { c -> aug[r][c + n] } }
    }
}

// Public-within-module representation of evaluated formula arguments shared with FormulaEngine2021
internal sealed class FormulaArg {
    data class Scalar(val value: EvalValue) : FormulaArg()
    data class Range(val matrix: List<List<EvalValue>>, val sheetIdx: Int) : FormulaArg() {
        fun flatten(): List<EvalValue> = matrix.flatten()
    }
}
