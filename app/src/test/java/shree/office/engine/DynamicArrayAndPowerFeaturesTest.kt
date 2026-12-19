package shree.office.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.CellStyle
import shree.office.model.ConditionalRule
import shree.office.model.NumberFormatType
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet
import java.util.Locale

class DynamicArrayAndPowerFeaturesTest {

    private fun eval(ws: Worksheet): WorksheetEvalResult =
        FormulaEngine.evaluateWorksheetFull(SheetWorkbook(sheets = listOf(ws)), 0)

    @Test
    fun uniqueSpillsAcrossMultipleRows() {
        val ws = Worksheet(
            name = "Test",
            cells = mapOf(
                "A1" to SheetCell("Category"),
                "A2" to SheetCell("Apple"),
                "A3" to SheetCell("Banana"),
                "A4" to SheetCell("Apple"),
                "A5" to SheetCell("Cherry"),
                "C2" to SheetCell("=UNIQUE(A2:A5)")
            )
        )
        val res = eval(ws)
        assertEquals("Apple", res.values["C2"]?.asPlainString())
        assertEquals("Banana", res.values["C3"]?.asPlainString())
        assertEquals("Cherry", res.values["C4"]?.asPlainString())
        assertTrue(res.spillRects.containsKey("C2"))
        assertEquals("C2", res.spillOwners["C3"])
        assertEquals("C2", res.spillOwners["C4"])
    }

    @Test
    fun uniqueDetectsSpillCollision() {
        val ws = Worksheet(
            name = "Test",
            cells = mapOf(
                "A1" to SheetCell("Apple"),
                "A2" to SheetCell("Banana"),
                "C1" to SheetCell("=UNIQUE(A1:A2)"),
                "C2" to SheetCell("BLOCKER")
            )
        )
        val res = eval(ws)
        assertEquals("#SPILL!", res.values["C1"]?.asPlainString())
        assertEquals("BLOCKER", res.values["C2"]?.asPlainString())
    }

    @Test
    fun filterAndSortAndSpillHashReference() {
        val ws = Worksheet(
            name = "Sales",
            cells = mapOf(
                "A2" to SheetCell("East"), "B2" to SheetCell("3000"),
                "A3" to SheetCell("West"), "B3" to SheetCell("9000"),
                "A4" to SheetCell("South"), "B4" to SheetCell("7000"),
                "A5" to SheetCell("North"), "B5" to SheetCell("4000"),
                "D2" to SheetCell("=FILTER(A2:B5, B2:B5>5000)"),
                "G2" to SheetCell("=SORT(B2:B5, 1, -1)"),
                "H2" to SheetCell("=SUM(G2#)")
            )
        )
        val res = eval(ws)
        assertEquals("West", res.values["D2"]?.asPlainString())
        assertEquals(9000.0, res.values["E2"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals("South", res.values["D3"]?.asPlainString())
        assertEquals(7000.0, res.values["E3"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(9000.0, res.values["G2"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(3000.0, res.values["G5"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(23000.0, res.values["H2"]?.toDoubleOrNull() ?: 0.0, 0.001)
    }

    @Test
    fun matrixAndReshapeFunctionsSpillProperly() {
        val ws = Worksheet(
            name = "Matrix",
            cells = mapOf(
                "A1" to SheetCell("1"), "B1" to SheetCell("2"),
                "A2" to SheetCell("3"), "B2" to SheetCell("4"),
                "D1" to SheetCell("=TRANSPOSE(A1:B2)"),
                "G1" to SheetCell("=MDETERM(A1:B2)"),
                "H1" to SheetCell("=SEQUENCE(2,2,10,5)"),
                "K1" to SheetCell("=TEXTSPLIT(\"a,b,c\", \",\")"),
                "A6" to SheetCell("=VSTACK(A1:B1, A2:B2)"),
                "D6" to SheetCell("=TAKE(H1:I2, 1)")
            )
        )
        val res = eval(ws)
        assertEquals(1.0, res.values["D1"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(3.0, res.values["E1"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(2.0, res.values["D2"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(-2.0, res.values["G1"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(10.0, res.values["H1"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(15.0, res.values["I1"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(25.0, res.values["I2"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals("a", res.values["K1"]?.asPlainString())
        assertEquals("b", res.values["L1"]?.asPlainString())
        assertEquals("c", res.values["M1"]?.asPlainString())
        assertEquals(3.0, res.values["A7"]?.toDoubleOrNull() ?: 0.0, 0.001)
        assertEquals(10.0, res.values["D6"]?.toDoubleOrNull() ?: 0.0, 0.001)
    }

    @Test
    fun shiftFormulaReferencesRespectsDollarAnchorsAndQuotes() {
        val shifted = SpreadsheetUtils.shiftFormulaReferences("=SUM(A2:\$A\$5)+\$B2+C\$1+\"A2\"", 2, 1)
        assertEquals("=SUM(B4:\$A\$5)+\$B4+D\$1+\"A2\"", shifted)
    }

    @Test
    fun conditionalFormattingDataBarHeatmapAndDuplicates() {
        val ws = Worksheet(
            name = "CF",
            cells = mapOf(
                "A1" to SheetCell("Amount"), "B1" to SheetCell("Tag"),
                "A2" to SheetCell("10"), "B2" to SheetCell("Dup"),
                "A3" to SheetCell("50"), "B3" to SheetCell("Dup"),
                "A4" to SheetCell("100"), "B4" to SheetCell("Uni")
            ),
            conditionalRules = listOf(
                ConditionalRule(colIndex = 0, operator = "DATA_BAR", threshold = "", fillHex = "#10B981"),
                ConditionalRule(colIndex = 0, operator = "HEATMAP", threshold = ""),
                ConditionalRule(colIndex = 1, operator = "DUPLICATES", threshold = "", fillHex = "#7F1D1D")
            )
        )
        val res = eval(ws)
        val vBar = FormulaEngine.evaluateConditionalVisual(
            sheet = ws,
            row = 2,
            col = 0,
            value = res.values["A3"]!!,
            evaluatedMap = res.values
        )
        assertNotNull(vBar?.dataBarRatio)
        assertEquals(0.5f, vBar!!.dataBarRatio!!, 0.08f)

        val vDup = FormulaEngine.evaluateConditionalVisual(
            sheet = ws,
            row = 1,
            col = 1,
            value = res.values["B2"]!!,
            evaluatedMap = res.values
        )
        assertEquals("#7F1D1D", vDup?.fillHex)
    }

    @Test
    fun zeroRamAiCopilotHandlesEnglishAndTanglish() {
        val ws = Worksheet(
            name = "Budget",
            cells = mapOf(
                "A1" to SheetCell("Item"), "B1" to SheetCell("Amount"),
                "A2" to SheetCell("Rent"), "B2" to SheetCell("15000"),
                "A3" to SheetCell("Food"), "B3" to SheetCell("6000")
            )
        )
        val res = eval(ws)
        val replyUnique = AiCopilotEngine.generateZeroRamExcelReply("unique values in A2:A3", ws, res.values, "A2:A3")
        assertTrue(replyUnique.suggestedFormula?.startsWith("=UNIQUE(") == true)
        val replyTanglish = AiCopilotEngine.generateZeroRamExcelReply("mottam sum chey", ws, res.values, "B2:B3")
        assertTrue(replyTanglish.suggestedFormula?.startsWith("=SUM(") == true)
    }

    @Test
    fun qrCodeEncoderProducesValidFinderPatterns() {
        val matrix = QrCodeEncoder.encode("http://192.168.1.42:8080")
        assertNotNull(matrix)
        assertTrue(matrix.size >= 21 && (matrix.size - 21) % 4 == 0)
        // Top-left 7x7 finder outer corners are dark modules
        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
        assertTrue(matrix[6][6])
        assertTrue(matrix[3][3])
    }

    @Test
    fun spillEvaluatesInNumericRowOrderAcrossRow9AndRow10() {
        // Ensures C9 is evaluated before C10 (numeric row order rather than lexicographical "C10" < "C9")
        val ws = Worksheet(
            name = "Budget",
            cells = linkedMapOf(
                "C10" to SheetCell("=UNIQUE(C2:C4)"),
                "C2" to SheetCell("25000"),
                "C3" to SheetCell("12000"),
                "C4" to SheetCell("6000"),
                "C9" to SheetCell("=UNIQUE(C2:C3)")
            )
        )
        val res = eval(ws)
        assertEquals("#SPILL!", res.values["C9"]?.asPlainString())
        assertEquals("25000", res.values["C10"]?.asPlainString())
        assertEquals("12000", res.values["C11"]?.asPlainString())
        assertEquals("6000", res.values["C12"]?.asPlainString())
        assertEquals("C10", res.spillOwners["C11"])
        assertEquals("C10", res.spillOwners["C12"])

        val cleanWs = Worksheet(
            name = "BudgetClean",
            cells = mapOf(
                "C2" to SheetCell("25000"),
                "C3" to SheetCell("12000"),
                "C4" to SheetCell("6000"),
                "C9" to SheetCell("=UNIQUE(C2:C4)")
            )
        )
        val cleanRes = eval(cleanWs)
        assertEquals("25000", cleanRes.values["C9"]?.asPlainString())
        assertEquals("12000", cleanRes.values["C10"]?.asPlainString())
        assertEquals("6000", cleanRes.values["C11"]?.asPlainString())
        assertEquals("C9", cleanRes.spillOwners["C10"])
    }

    @Test
    fun numericAndCurrencyFormattingAlwaysUsesLocaleUs() {
        val prev = Locale.getDefault()
        Locale.setDefault(Locale.FRANCE)
        try {
            val ws = Worksheet(
                name = "Fmt",
                cells = mapOf(
                    "A1" to SheetCell("=FIXED(1234.567, 2)"),
                    "A2" to SheetCell("=DOLLAR(1234.5, 2)"),
                    "A3" to SheetCell("=TEXT(1234.5, \"#,##0.00\")")
                )
            )
            val res = eval(ws)
            assertEquals("1,234.57", res.values["A1"]?.asPlainString())
            assertEquals("$1,234.50", res.values["A2"]?.asPlainString())
            assertEquals("1,234.50", res.values["A3"]?.asPlainString())
            assertEquals(
                "₹1,234.50",
                SpreadsheetUtils.formatValue(
                    EvalValue.Num(1234.5),
                    CellStyle(numberFormat = NumberFormatType.CURRENCY_INR, decimals = 2)
                )
            )
        } finally {
            Locale.setDefault(prev)
        }
    }
}
