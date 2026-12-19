package shree.office.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.engine.EvalValue
import shree.office.model.AdvancedFilterRule
import shree.office.model.SheetCell
import shree.office.model.Worksheet

class SheetsDataToolsEngineTest {

    @Test
    fun textToColumnsSplitsAndTrims() {
        val parts = SheetsDataToolsEngine.splitTextValue(" Alpha , Beta , Gamma ", ",", true)
        assertEquals(listOf("Alpha", "Beta", "Gamma"), parts)

        val rawParts = SheetsDataToolsEngine.splitTextValue("A|B|C", "|", false)
        assertEquals(listOf("A", "B", "C"), rawParts)
    }

    @Test
    fun flashFillTransformsFirstLastAndDigits() {
        val ws = Worksheet(
            cells = mapOf(
                "A1" to SheetCell("Full Name"),
                "A2" to SheetCell("Ravi Kumar"),
                "A3" to SheetCell("Anita Sharma"),
                "B2" to SheetCell("INV-1042")
            )
        )
        val eval = mapOf(
            "A2" to EvalValue.Str("Ravi Kumar"),
            "A3" to EvalValue.Str("Anita Sharma"),
            "B2" to EvalValue.Str("INV-1042")
        )
        val firsts = SheetsDataToolsEngine.computeFlashFillPairs(ws, eval, sourceCol = 0, startRow = 1, mode = FlashFillMode.FIRST_WORD)
        assertEquals(listOf(1 to "Ravi", 2 to "Anita"), firsts)

        val lasts = SheetsDataToolsEngine.computeFlashFillPairs(ws, eval, sourceCol = 0, startRow = 1, mode = FlashFillMode.LAST_WORD)
        assertEquals(listOf(1 to "Kumar", 2 to "Sharma"), lasts)

        val digits = SheetsDataToolsEngine.computeFlashFillPairs(ws, eval, sourceCol = 1, startRow = 1, mode = FlashFillMode.DIGITS_ONLY)
        assertEquals(listOf(1 to "1042"), digits)
    }

    @Test
    fun advancedFilterSupportsAndOrAndDuplicates() {
        val eval = mapOf(
            "A2" to EvalValue.Str("East"), "B2" to EvalValue.Num(150.0),
            "A3" to EvalValue.Str("West"), "B3" to EvalValue.Num(80.0),
            "A4" to EvalValue.Str("East"), "B4" to EvalValue.Num(30.0)
        )
        val rulesAnd = listOf(
            AdvancedFilterRule(colIndex = 0, operator = "EQUALS", value = "East"),
            AdvancedFilterRule(colIndex = 1, operator = "GREATER_THAN", value = "100", logic = "AND")
        )
        assertTrue(SheetsDataToolsEngine.matchesAdvancedFilters(1, rulesAnd, eval, emptyMap()))
        assertFalse(SheetsDataToolsEngine.matchesAdvancedFilters(2, rulesAnd, eval, emptyMap()))
        assertFalse(SheetsDataToolsEngine.matchesAdvancedFilters(3, rulesAnd, eval, emptyMap()))

        val dupRule = listOf(AdvancedFilterRule(colIndex = 0, operator = "DUPLICATES"))
        val dupCache = SheetsDataToolsEngine.buildDuplicateValueCache(dupRule, 5, eval)
        assertTrue(SheetsDataToolsEngine.matchesAdvancedFilters(1, dupRule, eval, dupCache))
        assertFalse(SheetsDataToolsEngine.matchesAdvancedFilters(2, dupRule, eval, dupCache))
        assertTrue(SheetsDataToolsEngine.matchesAdvancedFilters(3, dupRule, eval, dupCache))
    }

    @Test
    fun columnStatsAndPivotComputeCorrectly() {
        val ws = Worksheet(
            cells = mapOf(
                "A1" to SheetCell("Region"), "B1" to SheetCell("Sales"),
                "A2" to SheetCell("North"), "B2" to SheetCell("100"),
                "A3" to SheetCell("North"), "B3" to SheetCell("50"),
                "A4" to SheetCell("South"), "B4" to SheetCell("200")
            )
        )
        val eval = mapOf(
            "A1" to EvalValue.Str("Region"), "B1" to EvalValue.Str("Sales"),
            "A2" to EvalValue.Str("North"), "B2" to EvalValue.Num(100.0),
            "A3" to EvalValue.Str("North"), "B3" to EvalValue.Num(50.0),
            "A4" to EvalValue.Str("South"), "B4" to EvalValue.Num(200.0)
        )
        val stats = SheetsDataToolsEngine.computeColumnStats(ws, eval, colIndex = 1)
        assertEquals(3, stats.nonEmptyCount)
        assertEquals(350.0, stats.sum ?: 0.0, 0.001)
        assertEquals(50.0, stats.min ?: 0.0, 0.001)
        assertEquals(200.0, stats.max ?: 0.0, 0.001)

        val (pivotRows, total) = SheetsDataToolsEngine.computePivot(ws, eval, groupCol = 0, valueCol = 1, agg = PivotAggMode.SUM)
        assertEquals(2, pivotRows.size)
        assertEquals(150.0, pivotRows[0].value, 0.001)
        assertEquals(200.0, pivotRows[1].value, 0.001)
        assertEquals(350.0, total, 0.001)
    }

    @Test
    fun generateSeriesHandlesNumbersMonthsAndQuarters() {
        assertEquals(listOf("30", "40", "50"), SheetsDataToolsEngine.generateSeriesValues("20", "10", 3))
        assertEquals(listOf("Feb", "Mar", "Apr"), SheetsDataToolsEngine.generateSeriesValues("Jan", "", 3))
        assertEquals(listOf("Q2", "Q3", "Q4", "Q1"), SheetsDataToolsEngine.generateSeriesValues("Q1", "", 4))
    }
}
