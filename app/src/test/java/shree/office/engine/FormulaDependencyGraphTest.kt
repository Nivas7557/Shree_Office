package shree.office.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet

class FormulaDependencyGraphTest {

    private fun sheetWith(vararg entries: Pair<String, String>): SheetWorkbook {
        val cells = entries.associate { (k, v) -> k to SheetCell(rawValue = v) }
        return SheetWorkbook(sheets = listOf(Worksheet(name = "Sheet1", cells = cells)))
    }

    @Test
    fun topologicalSortAndIncrementalRecalcUpdateOnlyAffectedChain() {
        val wb = sheetWith(
            "A1" to "10",
            "B1" to "=A1*2",
            "C1" to "=B1+5",
            "D1" to "=C1*3",
            "Z1" to "99"
        )
        val graph = FormulaDependencyGraph()
        graph.rebuild(wb.sheets.first())

        val (ordered, cycles) = graph.topologicalDependents(setOf("A1"))
        assertTrue("No cycles expected", cycles.isEmpty())
        assertEquals(listOf("B1", "C1", "D1"), ordered)
        assertTrue("Unrelated cell Z1 must not be recalculated", "Z1" !in ordered)

        val initialValues = FormulaEngine.evaluateWorksheet(wb, 0)
        val updatedWb = sheetWith(
            "A1" to "20",
            "B1" to "=A1*2",
            "C1" to "=B1+5",
            "D1" to "=C1*3",
            "Z1" to "99"
        )
        val nextValues = graph.recalculateIncremental(
            workbook = updatedWb,
            sheetIndex = 0,
            changedKeys = setOf("A1"),
            previousValues = initialValues
        )
        assertEquals(40.0, nextValues["B1"]!!.toDoubleOrNull()!!, 0.001)
        assertEquals(45.0, nextValues["C1"]!!.toDoubleOrNull()!!, 0.001)
        assertEquals(135.0, nextValues["D1"]!!.toDoubleOrNull()!!, 0.001)
        assertEquals(99.0, nextValues["Z1"]!!.toDoubleOrNull()!!, 0.001)
    }

    @Test
    fun circularReferenceFlagsCycleErrorCleanly() {
        val wb = sheetWith(
            "A1" to "=B1+1",
            "B1" to "=A1+1"
        )
        val graph = FormulaDependencyGraph()
        graph.rebuild(wb.sheets.first())

        val (ordered, cycles) = graph.topologicalDependents(setOf("A1"))
        assertTrue(ordered.isEmpty())
        assertEquals(setOf("A1", "B1"), cycles)

        val next = graph.recalculateIncremental(
            workbook = wb,
            sheetIndex = 0,
            changedKeys = setOf("A1"),
            previousValues = emptyMap()
        )
        assertEquals("#CYCLE!", (next["A1"] as EvalValue.Err).code)
        assertEquals("#CYCLE!", (next["B1"] as EvalValue.Err).code)
    }

    @Test
    fun sumRangeTracksAllPrecedentCells() {
        val wb = sheetWith(
            "A1" to "5",
            "A2" to "10",
            "A3" to "15",
            "B1" to "=SUM(A1:A3)"
        )
        val graph = FormulaDependencyGraph()
        graph.rebuild(wb.sheets.first())

        assertEquals(setOf("A1", "A2", "A3"), graph.dependencies["B1"])
        assertEquals(setOf("B1"), graph.dependents["A2"])
    }
}
