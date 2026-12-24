package shree.office.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet
import java.util.ArrayDeque
import java.util.Locale

// Incremental Formula Dependency Graph (DAG) enabling O(affected) recalculation
// using Kahn's topological sort and exact circular-reference (#CYCLE!) detection.
class FormulaDependencyGraph {

    // Maps formulaCell -> set of precedent cells it reads (e.g., B1 -> {A1, A2})
    val dependencies: MutableMap<String, MutableSet<String>> = HashMap()

    // Maps precedentCell -> set of formula cells that depend on it (e.g., A1 -> {B1, C1})
    val dependents: MutableMap<String, MutableSet<String>> = HashMap()

    // Tracks cells containing volatile functions (TODAY, NOW, RAND, RANDBETWEEN) that must always recalculate
    val volatileCells: MutableSet<String> = HashSet()

    // Tracks cells that reference another sheet (e.g., Sheet2!A1) so cross-sheet edits know to recalculate
    val crossSheetFormulaCells: MutableSet<String> = HashSet()

    fun clear() {
        dependencies.clear()
        dependents.clear()
        volatileCells.clear()
        crossSheetFormulaCells.clear()
    }

    // Rebuilds the complete dependency graph for a worksheet in a single O(cells) pass
    fun rebuild(sheet: Worksheet) {
        clear()
        for ((key, cell) in sheet.cells) {
            val raw = cell.rawValue.trim()
            if (raw.startsWith("=")) {
                updateCellFormula(key, raw)
            }
        }
    }

    // Incrementally updates edges when a single cell's formula or value changes
    fun updateCellFormula(cellKey: String, rawValue: String) {
        val normCell = normalizeCellKey(cellKey)
        // Detach old outgoing edges (cell -> previous precedents)
        val oldDeps = dependencies.remove(normCell)
        if (oldDeps != null) {
            for (prec in oldDeps) {
                dependents[prec]?.let { set ->
                    set.remove(normCell)
                    if (set.isEmpty()) dependents.remove(prec)
                }
            }
        }

        volatileCells.remove(normCell)
        crossSheetFormulaCells.remove(normCell)

        val trimmed = rawValue.trim()
        if (!trimmed.startsWith("=")) return

        // Flag volatile formulas and cross-sheet formulas for guaranteed recalculation
        if (VOLATILE_REGEX.containsMatchIn(trimmed)) {
            volatileCells.add(normCell)
        }
        if (hasCrossSheetReference(trimmed)) {
            crossSheetFormulaCells.add(normCell)
        }

        val newDeps = extractLocalReferences(trimmed).toMutableSet()
        if (newDeps.isEmpty()) return

        dependencies[normCell] = newDeps
        for (prec in newDeps) {
            dependents.getOrPut(prec) { HashSet() }.add(normCell)
        }
    }

    // Returns (orderedAffectedCells, cycleCells) via BFS reachability + Kahn's topological sort
    fun topologicalDependents(changedKeys: Set<String>): Pair<List<String>, Set<String>> {
        if (changedKeys.isEmpty()) return emptyList<String>() to emptySet()
        val seeds = changedKeys.map(::normalizeCellKey).toSet()

        // 1. Collect all transitively affected formula cells via BFS
        val affected = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()
        for (seed in seeds) {
            // Include the seed itself if it is a formula or has self-loop
            if (dependencies.containsKey(seed) && affected.add(seed)) {
                queue.add(seed)
            }
            dependents[seed]?.forEach { dep ->
                if (affected.add(dep)) queue.add(dep)
            }
        }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            dependents[cur]?.forEach { next ->
                if (affected.add(next)) queue.add(next)
            }
        }
        if (affected.isEmpty()) return emptyList<String>() to emptySet()

        // 2. Compute in-degrees strictly inside the affected subgraph
        val inDegree = HashMap<String, Int>(affected.size)
        for (node in affected) {
            val depsInSub = dependencies[node]?.count { it in affected } ?: 0
            inDegree[node] = depsInSub
        }

        // 3. Kahn's topological ordering
        val ready = ArrayDeque<String>()
        for ((node, deg) in inDegree) {
            if (deg == 0) ready.add(node)
        }
        val ordered = ArrayList<String>(affected.size)
        while (ready.isNotEmpty()) {
            val cur = ready.removeFirst()
            ordered.add(cur)
            dependents[cur]?.forEach { next ->
                val curDeg = inDegree[next] ?: return@forEach
                val nextDeg = curDeg - 1
                inDegree[next] = nextDeg
                if (nextDeg == 0) ready.add(next)
            }
        }

        // 4. Any affected node still having in-degree > 0 participates in or waits on a cycle
        val cycleNodes = if (ordered.size < affected.size) {
            inDegree.filterValues { it > 0 }.keys.toSet()
        } else {
            emptySet()
        }
        return ordered to cycleNodes
    }

    // Recalculates ONLY the changed cells and their topologically ordered dependents
    fun recalculateIncremental(
        workbook: SheetWorkbook,
        sheetIndex: Int,
        changedKeys: Set<String>,
        previousValues: Map<String, EvalValue>,
        externalWorkbooks: Map<String, SheetWorkbook> = emptyMap()
    ): Map<String, EvalValue> {
        val sheet = workbook.sheets.getOrNull(sheetIndex) ?: return previousValues
        val updated = HashMap<String, EvalValue>(previousValues.size + changedKeys.size)
        updated.putAll(previousValues)

        val normSeeds = changedKeys.map(::normalizeCellKey).toSet()
        for (seed in normSeeds) {
            val raw = sheet.cells[seed]?.rawValue.orEmpty()
            updateCellFormula(seed, raw)
        }

        // Include volatile cells in the recalculation wave so RAND/TODAY/NOW stay fresh
        val combinedSeeds = LinkedHashSet<String>(normSeeds.size + volatileCells.size).apply {
            addAll(normSeeds)
            addAll(volatileCells)
        }
        val (ordered, cycleNodes) = topologicalDependents(combinedSeeds)
        val engine = FormulaEngine(workbook, externalWorkbooks)

        // Update plain literal seeds directly without touching unrelated cells
        for (seed in normSeeds) {
            if (seed !in ordered && seed !in cycleNodes) {
                val raw = sheet.cells[seed]?.rawValue?.trim().orEmpty()
                if (raw.isEmpty()) updated.remove(seed)
                else updated[seed] = engine.evaluateCell(sheetIndex, seed)
            }
        }

        // Evaluate affected formulas strictly in topological dependency order
        for (key in ordered) {
            val raw = sheet.cells[key]?.rawValue?.trim().orEmpty()
            if (raw.isEmpty()) {
                updated.remove(key)
            } else {
                updated[key] = engine.evaluateCell(sheetIndex, key)
            }
        }

        // Recalculate zero-precedent volatile formulas (e.g., =RAND(), =TODAY(), =NOW())
        for (vKey in volatileCells) {
            if (vKey !in ordered && vKey !in cycleNodes) {
                val raw = sheet.cells[vKey]?.rawValue?.trim().orEmpty()
                if (raw.isNotEmpty()) {
                    updated[vKey] = engine.evaluateCell(sheetIndex, vKey)
                }
            }
        }

        // Mark circular-reference nodes cleanly with #CYCLE!
        for (cyc in cycleNodes) {
            updated[cyc] = EvalValue.Err("#CYCLE!")
        }

        return updated
    }

    // Off-main-thread wrapper suitable for large 1k–10k row formula cascades
    suspend fun recalculateIncrementalAsync(
        workbook: SheetWorkbook,
        sheetIndex: Int,
        changedKeys: Set<String>,
        previousValues: Map<String, EvalValue>,
        externalWorkbooks: Map<String, SheetWorkbook> = emptyMap()
    ): Map<String, EvalValue> = withContext(Dispatchers.Default) {
        recalculateIncremental(workbook, sheetIndex, changedKeys, previousValues, externalWorkbooks)
    }

    companion object {
        // Matches cell/range tokens (A1, $B$2:C10) while skipping quoted strings and cross-sheet prefixes
        private val TOKEN_REGEX = Regex(
            """"(?:[^"]|"")*"|(?:'[^']+'|[A-Za-z0-9_]+)!(\$?[A-Za-z]{1,3}\$?\d+(?::\$?[A-Za-z]{1,3}\$?\d+)?)|(\$?[A-Za-z]{1,3}\$?\d+):(\$?[A-Za-z]{1,3}\$?\d+)|(\$?[A-Za-z]{1,3}\$?\d+)(?!\s*\()"""
        )

        // Matches volatile Excel functions whose outputs depend on clock or randomness
        private val VOLATILE_REGEX = Regex("""\b(TODAY|NOW|RAND|RANDBETWEEN)\s*\(""", RegexOption.IGNORE_CASE)

        // Matches cross-sheet references such as Sheet2!A1 or 'Sales Q1'!B2:C5
        private val CROSS_SHEET_REGEX = Regex("""(?:'[^']+'|[A-Za-z0-9_]+)!\$?[A-Za-z]{1,3}\$?\d+""")

        private const val MAX_EXPANDED_RANGE_CELLS = 5000

        // Returns true if the formula references any cell/range on another worksheet
        fun hasCrossSheetReference(formula: String): Boolean {
            if (!formula.startsWith("=")) return false
            val withoutStrings = formula.replace(Regex(""""(?:[^"]|"")*""""), "")
            return CROSS_SHEET_REGEX.containsMatchIn(withoutStrings)
        }

        fun normalizeCellKey(key: String): String =
            key.trim().uppercase(Locale.US).replace("$", "")

        // Extracts all local same-sheet precedent cell keys referenced in a formula
        fun extractLocalReferences(formula: String): Set<String> {
            val body = if (formula.startsWith("=")) formula.substring(1) else formula
            if (body.isBlank()) return emptySet()
            val out = LinkedHashSet<String>()
            for (match in TOKEN_REGEX.findAll(body)) {
                val rangeStart = match.groups[2]?.value
                val rangeEnd = match.groups[3]?.value
                val singleRef = match.groups[4]?.value
                when {
                    rangeStart != null && rangeEnd != null -> {
                        val p1 = SpreadsheetUtils.parseCellKey(normalizeCellKey(rangeStart))
                        val p2 = SpreadsheetUtils.parseCellKey(normalizeCellKey(rangeEnd))
                        if (p1 != null && p2 != null) {
                            val rMin = minOf(p1.first, p2.first)
                            val rMax = maxOf(p1.first, p2.first)
                            val cMin = minOf(p1.second, p2.second)
                            val cMax = maxOf(p1.second, p2.second)
                            var added = 0
                            outer@ for (r in rMin..rMax) {
                                for (c in cMin..cMax) {
                                    out.add(SpreadsheetUtils.toCellKey(r, c))
                                    added++
                                    if (added >= MAX_EXPANDED_RANGE_CELLS) break@outer
                                }
                            }
                        }
                    }
                    singleRef != null -> {
                        val norm = normalizeCellKey(singleRef)
                        if (SpreadsheetUtils.parseCellKey(norm) != null) {
                            out.add(norm)
                        }
                    }
                }
            }
            return out
        }
    }
}
