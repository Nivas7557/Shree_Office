package shree.office.officesuite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet

class WsIncrementalFormulaEvaluatorTest {

    private fun buildWorkbook(rawCells: Map<String, String>): SheetWorkbook = SheetWorkbook(
        sheets = listOf(
            Worksheet(
                id = "s1",
                name = "Sheet1",
                cells = rawCells.mapValues { (_, v) -> SheetCell(rawValue = v) }
            )
        )
    )

    @Test
    fun recalculatesChangedDependentsIncrementallyAndClearsRemovedCells() {
        val evaluator = WsIncrementalFormulaEvaluator()
        val initialCells = mapOf(
            "A1" to "10",
            "A2" to "20",
            "B1" to "=SUM(A1:A2)",
            "C1" to "=B1*2",
            "D1" to "999"
        )
        val initialResult = evaluator.evaluate(buildWorkbook(initialCells), 0, initialCells, emptyMap())
        assertEquals("30", initialResult["B1"])
        assertEquals("60", initialResult["C1"])
        assertEquals("999", initialResult["D1"])

        // Edit A1 only -> B1 and C1 update via DAG, D1 stays intact
        val editedCells = initialCells + ("A1" to "25")
        val editedResult = evaluator.evaluate(buildWorkbook(editedCells), 0, editedCells, emptyMap())
        assertEquals("45", editedResult["B1"])
        assertEquals("90", editedResult["C1"])
        assertEquals("999", editedResult["D1"])

        // Delete D1 -> removed from cache cleanly
        val deletedCells = editedCells - "D1"
        val deletedResult = evaluator.evaluate(buildWorkbook(deletedCells), 0, deletedCells, emptyMap())
        assertNull(deletedResult["D1"])
        assertEquals("90", deletedResult["C1"])
    }

    @Test
    fun detectsCircularReferenceCycleErrorOnIncrementalEdit() {
        val evaluator = WsIncrementalFormulaEvaluator()
        val initialCells = mapOf(
            "A1" to "5",
            "B1" to "=A1+1"
        )
        val first = evaluator.evaluate(buildWorkbook(initialCells), 0, initialCells, emptyMap())
        assertEquals("6", first["B1"])

        // Introduce A1 = B1 -> cycle between A1 and B1
        val cycleCells = mapOf(
            "A1" to "=B1",
            "B1" to "=A1+1"
        )
        val second = evaluator.evaluate(buildWorkbook(cycleCells), 0, cycleCells, emptyMap())
        assertEquals("#CYCLE!", second["A1"])
        assertEquals("#CYCLE!", second["B1"])
    }
}
