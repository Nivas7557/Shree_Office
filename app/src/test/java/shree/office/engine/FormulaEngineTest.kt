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

    @Test
    fun testExcel2021AdvancedFormulasAndAutocomplete() {
        val wb = SheetWorkbook(
            sheets = listOf(
                Worksheet(
                    name = "Excel2021",
                    cells = mapOf(
                        "A1" to SheetCell("North"), "B1" to SheetCell("100"),
                        "A2" to SheetCell("South"), "B2" to SheetCell("250"),
                        "A3" to SheetCell("West"),  "B3" to SheetCell("310"),
                        "A4" to SheetCell("North"), "B4" to SheetCell("300"),
                        "A5" to SheetCell("South"), "B5" to SheetCell("150"),
                        // Excel 2021 LET local variables
                        "C1" to SheetCell("=LET(x,10,y,5,x*y+2)"),
                        // Dynamic array & unique functions (E1 spills into E1:E3)
                        "E1" to SheetCell("=UNIQUE(A1:A5)"),
                        "C3" to SheetCell("=COUNTUNIQUE(A1:A5)"),
                        "C4" to SheetCell("=XMATCH(\"West\",A1:A5,0)"),
                        // Conditional multi-criteria stats
                        "C5" to SheetCell("=MAXIFS(B1:B5,A1:A5,\"North\")"),
                        "C6" to SheetCell("=MINIFS(B1:B5,A1:A5,\"North\")"),
                        "C7" to SheetCell("=AVERAGEIFS(B1:B5,A1:A5,\"North\")"),
                        // Text, Unicode, Date, Subtotal, Financial
                        "C8" to SheetCell("=TEXT(1234.5,\"#,##0.00\")"),
                        "C9" to SheetCell("=DATEDIF(DATE(2020,1,1),DATE(2023,1,1),\"Y\")"),
                        "C10" to SheetCell("=UNICHAR(65)"),
                        "C11" to SheetCell("=UNICODE(\"A\")"),
                        "C12" to SheetCell("=SUBTOTAL(9,B1:B5)"),
                        "C13" to SheetCell("=SEQUENCE(4,1,10,5)")
                    )
                )
            )
        )
        val res = FormulaEngine.evaluateWorksheet(wb, 0)

        assertEquals(52.0, (res["C1"] as EvalValue.Num).value, 0.01)
        assertEquals("North", (res["E1"] as EvalValue.Str).value)
        assertEquals("South", (res["E2"] as EvalValue.Str).value)
        assertEquals("West", (res["E3"] as EvalValue.Str).value)
        assertEquals(3.0, (res["C3"] as EvalValue.Num).value, 0.01)
        assertEquals(3.0, (res["C4"] as EvalValue.Num).value, 0.01)
        assertEquals(300.0, (res["C5"] as EvalValue.Num).value, 0.01)
        assertEquals(100.0, (res["C6"] as EvalValue.Num).value, 0.01)
        assertEquals(200.0, (res["C7"] as EvalValue.Num).value, 0.01)
        assertEquals("1,234.50", (res["C8"] as EvalValue.Str).value)
        assertEquals(3.0, (res["C9"] as EvalValue.Num).value, 0.01)
        assertEquals("A", (res["C10"] as EvalValue.Str).value)
        assertEquals(65.0, (res["C11"] as EvalValue.Num).value, 0.01)
        assertEquals(1110.0, (res["C12"] as EvalValue.Num).value, 0.01)
        assertEquals(10.0, (res["C13"] as EvalValue.Num).value, 0.01)
        assertEquals(15.0, (res["C14"] as EvalValue.Num).value, 0.01)
        assertEquals(20.0, (res["C15"] as EvalValue.Num).value, 0.01)
        assertEquals(25.0, (res["C16"] as EvalValue.Num).value, 0.01)

        // Verify live autocomplete suggestions when user types "=uni"
        val uniSuggestions = FormulaCatalog.suggestFunctions("=uni")?.suggestions.orEmpty()
        assertTrue(uniSuggestions.isNotEmpty())
        assertTrue(uniSuggestions.any { it.name == "UNIQUE" })
        assertTrue(uniSuggestions.any { it.name == "UNICHAR" })
        assertTrue(uniSuggestions.any { it.name == "UNICODE" })
        assertTrue(uniSuggestions.any { it.name == "COUNTUNIQUE" })

        // Verify active function syntax hint inside nested expression
        val activeHint = FormulaCatalog.activeFunctionHint("=IF(A1>0,XLOOKUP(B1,", 20)
        assertEquals("XLOOKUP", activeHint?.name)
    }

    @Test
    fun testCrossWorkbookExternalReferences() {
        val externalSales = SheetWorkbook(
            sheets = listOf(
                Worksheet(
                    name = "Q1 Sales",
                    cells = mapOf(
                        "A1" to SheetCell("Region"), "B1" to SheetCell("100"),
                        "A2" to SheetCell("South"),  "B2" to SheetCell("250"),
                        "A3" to SheetCell("West"),   "B3" to SheetCell("150"),
                        "B4" to SheetCell("=SUM(B1:B3)")
                    )
                )
            )
        )
        val masterWb = SheetWorkbook(
            sheets = listOf(
                Worksheet(
                    name = "Master",
                    cells = mapOf(
                        "A1" to SheetCell("='[Sales 2026]Q1 Sales'!B4"),
                        "A2" to SheetCell("=SUM('[Sales 2026]Q1 Sales'!B1:B3)+50"),
                        "A3" to SheetCell("=[Sales 2026]Q1 Sales!B2*2")
                    )
                )
            )
        )

        val evaluated = FormulaEngine.evaluateWorksheet(
            workbook = masterWb,
            sheetIndex = 0,
            externalWorkbooks = mapOf("Sales 2026" to externalSales)
        )

        assertEquals(500.0, (evaluated["A1"] as EvalValue.Num).value, 0.01)
        assertEquals(550.0, (evaluated["A2"] as EvalValue.Num).value, 0.01)
        assertEquals(500.0, (evaluated["A3"] as EvalValue.Num).value, 0.01)
    }
}

