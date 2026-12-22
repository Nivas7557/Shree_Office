package shree.office.officesuite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetsFormulaHighlightTest {

    @Test
    fun extractFormulaRefHighlightsIgnoresStringsAndFunctionNames() {
        val hl = extractFormulaRefHighlights("""=SUM(A1:B3,"C1:D4")+C5""")
        assertEquals(2, hl.size)
        assertEquals(WsCellRange(0, 0, 2, 1), hl[0].range)
        assertEquals(WsCellRange(4, 2, 4, 2), hl[1].range)
        assertTrue("Distinct refs should receive distinct colors", hl[0].color != hl[1].color)
    }

    @Test
    fun autoFillHandlesNumbersDatesWeekdaysLabelsAndAbsoluteFormulas() {
        assertEquals("30", computeAutoFillNextValue(listOf("10", "20"), stepIndex = 1, dRowPerStep = 1, dColPerStep = 0))
        assertEquals("40", computeAutoFillNextValue(listOf("10", "20"), stepIndex = 2, dRowPerStep = 1, dColPerStep = 0))
        assertEquals("2026-12-03", computeAutoFillNextValue(listOf("2026-12-01"), stepIndex = 2, dRowPerStep = 1, dColPerStep = 0))
        assertEquals("Wed", computeAutoFillNextValue(listOf("Mon"), stepIndex = 2, dRowPerStep = 1, dColPerStep = 0))
        assertEquals("March", computeAutoFillNextValue(listOf("January"), stepIndex = 2, dRowPerStep = 1, dColPerStep = 0))
        assertEquals("Q3", computeAutoFillNextValue(listOf("Q1"), stepIndex = 2, dRowPerStep = 1, dColPerStep = 0))
        assertEquals("=A2+\$B\$1", computeAutoFillNextValue(listOf("=A1+\$B\$1"), stepIndex = 1, dRowPerStep = 1, dColPerStep = 0))
        assertEquals("=B1+\$B\$1", computeAutoFillNextValue(listOf("=A1+\$B\$1"), stepIndex = 1, dRowPerStep = 0, dColPerStep = 1))
    }
}
