package shree.office.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.InlineSpan
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet
import shree.office.ui.components.multiLevelBulletGlyph
import shree.office.ui.components.multiLevelNumberLabel
import shree.office.ui.components.shiftSpansOnTextEdit
import shree.office.ui.components.toggleInlineSpanAttr

class Excel365AndRichTextGapFillTest {

    private fun eval(ws: Worksheet): WorksheetEvalResult =
        FormulaEngine.evaluateWorksheetFull(SheetWorkbook(sheets = listOf(ws)), 0)

    @Test
    fun lambdaAndHigherOrderArrayFunctionsEvaluateCorrectly() {
        val ws = Worksheet(
            name = "Lambda365",
            cells = mapOf(
                "A1" to SheetCell("1"), "B1" to SheetCell("2"),
                "A2" to SheetCell("3"), "B2" to SheetCell("4"),
                "D1" to SheetCell("=LAMBDA(x, y, x*x + y)(3, 4)"),
                "D2" to SheetCell("=MAP(A1:A2, LAMBDA(v, v*10))"),
                "E1" to SheetCell("=BYROW(A1:B2, LAMBDA(r, SUM(r)))"),
                "F1" to SheetCell("=BYCOL(A1:B2, LAMBDA(c, SUM(c)))"),
                "D5" to SheetCell("=REDUCE(0, A1:B2, LAMBDA(acc, v, acc + v))"),
                "H1" to SheetCell("=SCAN(0, A1:A2, LAMBDA(acc, v, acc + v))"),
                "J1" to SheetCell("=MAKEARRAY(2, 2, LAMBDA(r, c, r*10 + c))")
            )
        )
        val res = eval(ws)
        assertEquals(13.0, res.values["D1"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(10.0, res.values["D2"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(30.0, res.values["D3"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(3.0, res.values["E1"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(7.0, res.values["E2"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(4.0, res.values["F1"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(6.0, res.values["G1"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(10.0, res.values["D5"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(1.0, res.values["H1"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(4.0, res.values["H2"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(11.0, res.values["J1"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(12.0, res.values["K1"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(21.0, res.values["J2"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals(22.0, res.values["K2"]?.toDoubleOrNull() ?: -1.0, 0.001)
    }

    @Test
    fun regexAndUtility365FunctionsWork() {
        val ws = Worksheet(
            name = "Regex365",
            cells = mapOf(
                "A1" to SheetCell("Invoice #4092"),
                "A2" to SheetCell("10"),
                "A3" to SheetCell("40"),
                "B1" to SheetCell("=REGEXTEST(A1, \"\\d+\")"),
                "B2" to SheetCell("=REGEXEXTRACT(A1, \"\\d+\")"),
                "B3" to SheetCell("=REGEXREPLACE(A1, \"\\d+\", \"XXXX\")"),
                "B4" to SheetCell("=VALUETOTEXT(A2)"),
                "B5" to SheetCell("=ARRAYTOTEXT(A2:A3)"),
                "B6" to SheetCell("=PERCENTOF(A2, A2:A3)"),
                "B7" to SheetCell("=ISOMITTED(A2)")
            )
        )
        val res = eval(ws)
        assertEquals("TRUE", res.values["B1"]?.asPlainString())
        assertEquals("4092", res.values["B2"]?.asPlainString())
        assertEquals("Invoice #XXXX", res.values["B3"]?.asPlainString())
        assertEquals("10", res.values["B4"]?.asPlainString())
        assertEquals("10, 40", res.values["B5"]?.asPlainString())
        assertEquals(0.2, res.values["B6"]?.toDoubleOrNull() ?: -1.0, 0.001)
        assertEquals("FALSE", res.values["B7"]?.asPlainString())
    }

    @Test
    fun trimRangeStripsLeadingAndTrailingBlankRows() {
        val ws = Worksheet(
            name = "Trim",
            cells = mapOf(
                "A1" to SheetCell(""),
                "A2" to SheetCell("Alpha"),
                "A3" to SheetCell("Beta"),
                "A4" to SheetCell(""),
                "C1" to SheetCell("=TRIMRANGE(A1:A4)")
            )
        )
        val res = eval(ws)
        assertEquals("Alpha", res.values["C1"]?.asPlainString())
        assertEquals("Beta", res.values["C2"]?.asPlainString())
    }

    @Test
    fun findWorkbookErrorsLocatesDivZeroAcrossSheets() {
        val wb = SheetWorkbook(
            sheets = listOf(
                Worksheet(name = "Sheet1", cells = mapOf("A1" to SheetCell("=10/0"), "B1" to SheetCell("42"))),
                Worksheet(name = "Sheet2", cells = mapOf("C3" to SheetCell("=BADFUNC(1)")))
            )
        )
        val errors = FormulaEngine.findWorkbookErrors(wb)
        assertEquals(2, errors.size)
        assertEquals("Sheet1", errors[0].sheetName)
        assertEquals("A1", errors[0].cellKey)
        assertEquals("#DIV/0!", errors[0].errorCode)
        assertEquals("Sheet2", errors[1].sheetName)
        assertEquals("C3", errors[1].cellKey)
    }

    @Test
    fun inlineRichTextSpanToggleAndShiftPreserveFormatting() {
        val initial = toggleInlineSpanAttr(emptyList(), selStart = 6, selEnd = 11, textLength = 16, bold = true)
        assertEquals(1, initial.size)
        assertEquals(true, initial[0].bold)
        assertEquals(6, initial[0].start)
        assertEquals(11, initial[0].end)

        // Toggling bold again over the exact same selection clears bold back to false
        val toggledOff = toggleInlineSpanAttr(initial, selStart = 6, selEnd = 11, textLength = 16, bold = true)
        assertEquals(false, toggledOff[0].bold)

        // Inserting prefix shifts span indices cleanly
        val shifted = shiftSpansOnTextEdit(
            spans = listOf(InlineSpan(start = 6, end = 11, bold = true)),
            oldText = "Hello World Test",
            newText = "Hi Hello World Test"
        )
        assertEquals(9, shifted[0].start)
        assertEquals(14, shifted[0].end)
        assertTrue(shifted[0].bold == true)

        // Deleting whole span drops it cleanly
        val dropped = shiftSpansOnTextEdit(
            spans = listOf(InlineSpan(start = 6, end = 11, italic = true)),
            oldText = "Hello World",
            newText = "Hello"
        )
        assertFalse(dropped.isNotEmpty())
    }

    @Test
    fun multiLevelListGlyphsAndNumberingCycleByIndent() {
        assertEquals("•", multiLevelBulletGlyph(0))
        assertEquals("◦", multiLevelBulletGlyph(1))
        assertEquals("▪", multiLevelBulletGlyph(2))
        assertEquals("•", multiLevelBulletGlyph(3))

        assertEquals("1.", multiLevelNumberLabel(1, 0))
        assertEquals("a.", multiLevelNumberLabel(1, 1))
        assertEquals("c.", multiLevelNumberLabel(3, 1))
        assertEquals("iv.", multiLevelNumberLabel(4, 2))
    }
}
