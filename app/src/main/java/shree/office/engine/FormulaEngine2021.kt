package shree.office.engine

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.*

// Extended Microsoft Office 2021 Advanced Formula Evaluator (Dynamic Arrays, Multi-Criteria Stats,
// Trig/Hyperbolic, Engineering Base Conversions, Financial PMT/RATE/IPMT/PPMT/XNPV/XIRR/Depreciation,
// Date/Time DATEDIF/WORKDAY/WEEKNUM/YEARFRAC, Text TEXT/NUMBERVALUE/CLEAN/DOLLAR & Info functions)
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
            is FormulaArg.Scalar -> a.value
            is FormulaArg.Range -> a.matrix.firstOrNull()?.firstOrNull() ?: EvalValue.Empty
            null -> EvalValue.Empty
        }

        fun flattenAll(list: List<FormulaArg>): List<EvalValue> = list.flatMap {
            when (it) {
                is FormulaArg.Scalar -> listOf(it.value)
                is FormulaArg.Range -> it.flatten()
            }
        }

        fun collectNumbers(list: List<FormulaArg>): Pair<List<Double>, EvalValue.Err?> {
            val out = mutableListOf<Double>()
            for (arg in list) {
                when (arg) {
                    is FormulaArg.Scalar -> {
                        val v = arg.value
                        if (v is EvalValue.Err) return emptyList<Double>() to v
                        val d = v.toDoubleOrNull()
                        if (d != null && v !is EvalValue.Empty) out.add(d)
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

        return when (name) {
            // ---------- EXCEL 2021 DYNAMIC ARRAYS & MODERN LOOKUP ----------
            "XMATCH" -> {
                val lookup = scalarAt(0)
                val range = (args.getOrNull(1) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val matchMode = scalarAt(2).toDoubleOrNull()?.toInt() ?: 0
                val idx = when (matchMode) {
                    0 -> range.indexOfFirst { it.asPlainString().equals(lookup.asPlainString(), ignoreCase = true) || (it.toDoubleOrNull() != null && it.toDoubleOrNull() == lookup.toDoubleOrNull()) }
                    -1 -> {
                        val target = lookup.toDoubleOrNull() ?: return EvalValue.Err("#N/A")
                        var bestIdx = -1; var bestVal = Double.NEGATIVE_INFINITY
                        range.forEachIndexed { i, v ->
                            val d = v.toDoubleOrNull()
                            if (d != null && d <= target && d >= bestVal) { bestVal = d; bestIdx = i }
                        }
                        bestIdx
                    }
                    1 -> {
                        val target = lookup.toDoubleOrNull() ?: return EvalValue.Err("#N/A")
                        var bestIdx = -1; var bestVal = Double.POSITIVE_INFINITY
                        range.forEachIndexed { i, v ->
                            val d = v.toDoubleOrNull()
                            if (d != null && d >= target && d <= bestVal) { bestVal = d; bestIdx = i }
                        }
                        bestIdx
                    }
                    else -> range.indexOfFirst { matchesCriterion(it, lookup) }
                }
                if (idx < 0) EvalValue.Err("#N/A") else EvalValue.Num((idx + 1).toDouble())
            }
            "FILTER" -> {
                val dataRange = (args.getOrNull(0) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val includeRange = (args.getOrNull(1) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val fallback = if (args.size > 2) scalarAt(2) else EvalValue.Err("#CALC!")
                val kept = dataRange.filterIndexed { idx, _ -> includeRange.getOrNull(idx)?.toBooleanOrNull() == true }
                if (kept.isEmpty()) fallback else EvalValue.Str(kept.joinToString(", ") { it.asPlainString() })
            }
            "SORT" -> {
                val range = (args.getOrNull(0) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val order = scalarAt(2).toDoubleOrNull()?.toInt() ?: 1
                val nonEmpty = range.filter { it !is EvalValue.Empty && it.asPlainString().isNotBlank() }
                val sorted = nonEmpty.sortedWith { a, b ->
                    val na = a.toDoubleOrNull(); val nb = b.toDoubleOrNull()
                    val cmp = if (na != null && nb != null) na.compareTo(nb) else a.asPlainString().compareTo(b.asPlainString(), ignoreCase = true)
                    if (order < 0) -cmp else cmp
                }
                EvalValue.Str(sorted.joinToString(", ") { it.asPlainString() })
            }
            "SORTBY" -> {
                val dataRange = (args.getOrNull(0) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val byRange = (args.getOrNull(1) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val order = scalarAt(2).toDoubleOrNull()?.toInt() ?: 1
                val paired = dataRange.mapIndexed { i, v -> v to (byRange.getOrNull(i) ?: EvalValue.Empty) }
                val sorted = paired.sortedWith { a, b ->
                    val na = a.second.toDoubleOrNull(); val nb = b.second.toDoubleOrNull()
                    val cmp = if (na != null && nb != null) na.compareTo(nb) else a.second.asPlainString().compareTo(b.second.asPlainString(), ignoreCase = true)
                    if (order < 0) -cmp else cmp
                }
                EvalValue.Str(sorted.map { it.first }.filter { it !is EvalValue.Empty }.joinToString(", ") { it.asPlainString() })
            }
            "SEQUENCE" -> {
                val rows = (scalarAt(0).toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 50)
                val cols = (scalarAt(1).toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 20)
                val start = scalarAt(2).toDoubleOrNull() ?: 1.0
                val step = scalarAt(3).toDoubleOrNull() ?: 1.0
                val total = (rows * cols).coerceAtMost(50)
                val vals = (0 until total).map { EvalValue.Num(start + it * step).asPlainString() }
                if (vals.size == 1) EvalValue.Num(start) else EvalValue.Str(vals.joinToString(", "))
            }
            "RANDARRAY" -> {
                val rows = (scalarAt(0).toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 20)
                val cols = (scalarAt(1).toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 10)
                val lo = scalarAt(2).toDoubleOrNull() ?: 0.0
                val hi = scalarAt(3).toDoubleOrNull() ?: 1.0
                val whole = scalarAt(4).toBooleanOrNull() ?: false
                val total = (rows * cols).coerceAtMost(20)
                if (total == 1) {
                    val v = lo + Math.random() * (hi - lo)
                    EvalValue.Num(if (whole) floor(v) else v)
                } else {
                    val vals = (0 until total).map {
                        val v = lo + Math.random() * (hi - lo)
                        EvalValue.Num(if (whole) floor(v) else round(v * 100.0) / 100.0).asPlainString()
                    }
                    EvalValue.Str(vals.joinToString(", "))
                }
            }
            "LOOKUP" -> {
                val target = scalarAt(0)
                val lookupVec = (args.getOrNull(1) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                val resultVec = (args.getOrNull(2) as? FormulaArg.Range)?.flatten() ?: lookupVec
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
            "TRANSPOSE" -> {
                val r = args.getOrNull(0) as? FormulaArg.Range ?: return EvalValue.Err("#VALUE!")
                EvalValue.Str(r.flatten().filter { it !is EvalValue.Empty }.joinToString(", ") { it.asPlainString() })
            }

            // ---------- EXCEL 2021 MULTI-CRITERIA & ADVANCED STATISTICS ----------
            "AVERAGEIFS" -> {
                val avgRange = (args.getOrNull(0) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                var sum = 0.0; var cnt = 0
                for (i in avgRange.indices) {
                    var ok = true; var p = 1
                    while (p + 1 < args.size) {
                        val cRange = (args[p] as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                        if (!matchesCriterion(cRange.getOrElse(i) { EvalValue.Empty }, scalarAt(p + 1))) { ok = false; break }
                        p += 2
                    }
                    if (ok) avgRange[i].toDoubleOrNull()?.let { sum += it; cnt++ }
                }
                if (cnt == 0) EvalValue.Err("#DIV/0!") else EvalValue.Num(sum / cnt)
            }
            "MAXIFS" -> {
                val maxRange = (args.getOrNull(0) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                var best: Double? = null
                for (i in maxRange.indices) {
                    var ok = true; var p = 1
                    while (p + 1 < args.size) {
                        val cRange = (args[p] as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                        if (!matchesCriterion(cRange.getOrElse(i) { EvalValue.Empty }, scalarAt(p + 1))) { ok = false; break }
                        p += 2
                    }
                    if (ok) maxRange[i].toDoubleOrNull()?.let { v -> if (best == null || v > best!!) best = v }
                }
                EvalValue.Num(best ?: 0.0)
            }
            "MINIFS" -> {
                val minRange = (args.getOrNull(0) as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
                var best: Double? = null
                for (i in minRange.indices) {
                    var ok = true; var p = 1
                    while (p + 1 < args.size) {
                        val cRange = (args[p] as? FormulaArg.Range)?.flatten() ?: return EvalValue.Err("#VALUE!")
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
            "HEX2DEC" -> scalarAt(0).asPlainString().trim().toLongOrNull(16)?.let { EvalValue.Num(it.toDouble()) } ?: EvalValue.Err("#NUM!")
            "DEC2OCT" -> scalarAt(0).toDoubleOrNull()?.toLong()?.let { EvalValue.Str(it.toString(8)) } ?: EvalValue.Err("#VALUE!")
            "OCT2DEC" -> scalarAt(0).asPlainString().trim().toLongOrNull(8)?.let { EvalValue.Num(it.toDouble()) } ?: EvalValue.Err("#NUM!")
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
                        fmt.contains("%") -> DecimalFormat(fmt).format(n)
                        else -> runCatching { DecimalFormat(fmt).format(n) }.getOrElse { v.asPlainString() }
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
                EvalValue.Str("$" + DecimalFormat(pattern).format(v))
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
            "TYPE" -> EvalValue.Num(
                when (scalarAt(0)) {
                    is EvalValue.Num, EvalValue.Empty -> 1.0
                    is EvalValue.Str -> 2.0
                    is EvalValue.Bool -> 4.0
                    is EvalValue.Err -> 16.0
                }
            )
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

            else -> EvalValue.Err("#NAME?")
        }
    }
}

// Public-within-module representation of evaluated formula arguments shared with FormulaEngine2021
internal sealed class FormulaArg {
    data class Scalar(val value: EvalValue) : FormulaArg()
    data class Range(val matrix: List<List<EvalValue>>, val sheetIdx: Int) : FormulaArg() {
        fun flatten(): List<EvalValue> = matrix.flatten()
    }
}
