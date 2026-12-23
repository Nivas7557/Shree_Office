package shree.office.officesuite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetsFormulaHighlightTest {

    @Test
    fun extractFormulaRefHighlightsIgnoresStringsAndFunctionNames() {
        val hl = extractFormulaRefHighlights("""=SUM(A1:B3,"C1:D4")+C5""")
        assertEquals(2, hl.size)
        assertEquals(WsCellRange(0, 0, 2, 1), hl[0].range)
        assertEquals(WsCellRange(4, 2, 4, 2), hl[1].range)
        assertNull(hl[0].sheetName)
        assertTrue("Distinct refs should receive distinct colors", hl[0].color != hl[1].color)
    }

    @Test
    fun extractFormulaRefHighlightsParsesCrossSheetAndQuotedSheetRefs() {
        val hl = extractFormulaRefHighlights("""=SUM(Sheet2!B2:D6) + 'Monthly Budget'!A10 + C3""")
        assertEquals(3, hl.size)
        assertEquals("Sheet2", hl[0].sheetName)
        assertEquals(WsCellRange(1, 1, 5, 3), hl[0].range)
        assertEquals("Monthly Budget", hl[1].sheetName)
        assertEquals(WsCellRange(9, 0, 9, 0), hl[1].range)
        assertNull(hl[2].sheetName)
        assertEquals(WsCellRange(2, 2, 2, 2), hl[2].range)
    }

    @Test
    fun formatSheetPrefixAndMatchesSheetScopeCorrectly() {
        assertEquals("Sheet2!", formatSheetPrefix("Sheet2"))
        assertEquals("'Monthly Budget'!", formatSheetPrefix("Monthly Budget"))
        assertEquals("'A1'!", formatSheetPrefix("A1"))
        assertEquals("'2026'!", formatSheetPrefix("2026"))

        // Unqualified ref matches only origin sheet
        assertTrue(matchesFormulaRefSheet(null, displayedSheetName = "Sheet1", originSheetName = "Sheet1"))
        assertFalse(matchesFormulaRefSheet(null, displayedSheetName = "Sheet2", originSheetName = "Sheet1"))

        // Cross-sheet ref matches only the target sheet
        assertTrue(matchesFormulaRefSheet("Sheet2", displayedSheetName = "Sheet2", originSheetName = "Sheet1"))
        assertFalse(matchesFormulaRefSheet("Sheet2", displayedSheetName = "Sheet1", originSheetName = "Sheet1"))
    }

    @Test
    fun insertOrReplaceFormulaRefPreservesSheetPrefixAndHandlesRangeColon() {
        val first = insertOrReplaceFormulaRef("=UNIQUE(", cursorPos = 8, ref = "Sheet2!D2", lastInsertedSpan = null)
        assertEquals("=UNIQUE(Sheet2!D2", first.text)
        assertEquals(17, first.cursorPos)

        // Tapping another cell on Sheet2 updates the just-inserted reference cleanly
        val replaced = insertOrReplaceFormulaRef(first.text, cursorPos = first.cursorPos, ref = "Sheet2!E4", lastInsertedSpan = first.insertedSpan)
        assertEquals("=UNIQUE(Sheet2!E4", replaced.text)

        // Typing ':' and picking range end avoids duplicating Sheet2!
        val afterColon = replaced.text + ":"
        val rangeRes = insertOrReplaceFormulaRef(afterColon, cursorPos = afterColon.length, ref = "Sheet2!E16", lastInsertedSpan = null)
        assertEquals("=UNIQUE(Sheet2!E4:E16", rangeRes.text)
    }

    @Test
    fun bottomPanelSizePresetsAndDefaultConfigStayConsistent() {
        assertEquals(5, WsBottomBarSizePreset.entries.size)
        assertTrue(WsBottomBarSizePreset.TINY.scale < WsBottomBarSizePreset.COMPACT.scale)
        assertTrue(WsBottomBarSizePreset.COMPACT.scale < WsBottomBarSizePreset.NORMAL.scale)
        assertTrue(WsBottomBarSizePreset.NORMAL.scale < WsBottomBarSizePreset.LARGE.scale)
        assertTrue(WsBottomBarSizePreset.LARGE.scale < WsBottomBarSizePreset.LARGER.scale)
        val cfg = WsBottomPanelConfig()
        assertTrue(cfg.showStatusAltKey)
        assertTrue(cfg.showQatBar)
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
