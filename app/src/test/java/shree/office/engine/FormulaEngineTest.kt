package shree.office.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.data.OfficeTemplates
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet

// JVM unit tests verifying core Excel formula engine accuracy across math, lookup, logical, text, financial, and cross-sheet refs
class FormulaEngineTest {

    @Test
    fun testMathStatsAndBudgetTemplate() {
        val wb = OfficeTemplates.createSheet("xl_budget")
        val sheet0 = FormulaEngine.evaluateWorksheet(wb, 0)
        val sheet1 = FormulaEngine.evaluateWorksheet(wb, 1)

        // Verify SUM totals on Monthly Budget sheet
        assertEquals(53000.0, (sheet0["B7"] as EvalValue.Num).value, 0.01)
        assertEquals(51700.0, (sheet0["C7"] as EvalValue.Num).value, 0.01)
        assertEquals(1300.0, (sheet0["D7"] as EvalValue.Num).value, 0.01)

        // Verify IF status & COUNTIF string concatenation
        assertEquals("Over", (sheet0["F4"] as EvalValue.Str).value)
        assertEquals("1 Over", (sheet0["F7"] as EvalValue.Str).value)

        // Verify cross-sheet quoted references on Summary sheet ('Monthly Budget'!B7)
        assertEquals(53000.0, (sheet1["B2"] as EvalValue.Num).value, 0.01)
        assertEquals(1300.0, (sheet1["B4"] as EvalValue.Num).value, 0.01)
    }

    @Test
    fun testLookupLogicalTextAndFinancialFormulas() {
        val wb = SheetWorkbook(
            sheets = listOf(
                Worksheet(
                    name = "Test",
                    cells = mapOf(
                        "A1" to SheetCell("North"), "B1" to SheetCell("120"),
                        "A2" to SheetCell("South"), "B2" to SheetCell("250"),
                        "A3" to SheetCell("West"),  "B3" to SheetCell("310"),
                        "C1" to SheetCell("=VLOOKUP(\"South\",A1:B3,2,FALSE)"),
                        "C2" to SheetCell("=XLOOKUP(\"West\",A1:A3,B1:B3,0)"),
                        "C3" to SheetCell("=INDEX(B1:B3,MATCH(\"North\",A1:A3,0),1)"),
                        "C4" to SheetCell("=SUMIF(B1:B3,\">200\")"),
                        "C5" to SheetCell("=PROPER(TRIM(\"  shree   office  \"))"),
                        "C6" to SheetCell("=ROUND(ABS(PMT(0.12/12,12,12000)),2)"),
                        "C7" to SheetCell("=IFERROR(10/0,\"Safe\")"),
                        "D1" to SheetCell("=D2+1"),
                        "D2" to SheetCell("=D1+1")
                    )
                )
            )
        )
        val res = FormulaEngine.evaluateWorksheet(wb, 0)

        assertEquals(250.0, (res["C1"] as EvalValue.Num).value, 0.01)
        assertEquals(310.0, (res["C2"] as EvalValue.Num).value, 0.01)
        assertEquals(120.0, (res["C3"] as EvalValue.Num).value, 0.01)
        assertEquals(560.0, (res["C4"] as EvalValue.Num).value, 0.01)
        assertEquals("Shree Office", (res["C5"] as EvalValue.Str).value)
        assertEquals(1066.19, (res["C6"] as EvalValue.Num).value, 0.05)
        assertEquals("Safe", (res["C7"] as EvalValue.Str).value)
        assertTrue(res["D1"] is EvalValue.Err && (res["D1"] as EvalValue.Err).code == "#CYCLE!")
    }
}
