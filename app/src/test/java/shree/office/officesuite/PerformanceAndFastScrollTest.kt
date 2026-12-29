package shree.office.officesuite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.CellStyle
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet

class PerformanceAndFastScrollTest {

    @Test
    fun effectiveGridBounds_matchesPopulatedCellsStylesMergesAndSizes() {
        val sheet = WsSheetData(
            id = "p1",
            name = "Pensioners",
            cells = mapOf(
                "A1" to "Name",
                "Z6643" to "End"
            ),
            styles = mapOf("AB10" to WsCellStyle(bold = true)),
            merged = listOf(WsMergedRegion(startRow = 0, startCol = 0, endRow = 5, endCol = 29)),
            rowHeightsDp = mapOf(12 to 32f),
            colWidthsDp = mapOf(30 to 120f)
        )

        val (rows, cols) = sheet.effectiveGridBounds()
        assertEquals(sheet.effectiveRowCount(), rows)
        assertEquals(sheet.effectiveColCount(), cols)
        assertTrue(rows >= 6643)
        assertTrue(cols >= 31)
    }

    @Test
    fun incrementalFormulaEvaluator_fastPathsFormulaLessSheetsAndEvaluatesFormulas() {
        val evaluator = WsIncrementalFormulaEvaluator()
        fun wbFor(cells: Map<String, String>): SheetWorkbook = SheetWorkbook(
            sheets = listOf(
                Worksheet(
                    id = "s1",
                    name = "Data",
                    cells = cells.mapValues { (_, v) -> SheetCell(rawValue = v) }
                )
            )
        )

        val step1 = mapOf("A1" to "10", "A2" to "20")
        assertTrue(evaluator.evaluate(wbFor(step1), 0, step1, emptyMap()).isEmpty())

        val step2 = mapOf("A1" to "15", "A2" to "20")
        assertTrue(evaluator.evaluate(wbFor(step2), 0, step2, emptyMap()).isEmpty())

        val step3 = mapOf("A1" to "15", "A2" to "20", "A3" to "=SUM(A1:A2)")
        assertEquals("35", evaluator.evaluate(wbFor(step3), 0, step3, emptyMap())["A3"])

        val step4 = mapOf("A1" to "25", "A2" to "20", "A3" to "=SUM(A1:A2)")
        assertEquals("45", evaluator.evaluate(wbFor(step4), 0, step4, emptyMap())["A3"])
    }

    @Test
    fun fastScrollMath_clampsTimeoutsComputesThumbsAndBinarySearchesCols() {
        assertEquals(0, WsFastScrollMath.clampSliderTimeoutMs(-100))
        assertEquals(0, WsFastScrollMath.clampSliderTimeoutMs(0))
        assertEquals(1000, WsFastScrollMath.clampSliderTimeoutMs(250))
        assertEquals(5000, WsFastScrollMath.clampSliderTimeoutMs(5000))
        assertEquals(10_000, WsFastScrollMath.clampSliderTimeoutMs(25_000))

        assertEquals(0f, WsFastScrollMath.computeThumbFraction(50, 0), 0.0001f)
        assertEquals(0.5f, WsFastScrollMath.computeThumbFraction(500, 1000), 0.0001f)
        assertEquals(1f, WsFastScrollMath.computeThumbFraction(1500, 1000), 0.0001f)

        assertEquals(250, WsFastScrollMath.computeTargetScrollPx(0.25f, 1000))
        assertEquals(0, WsFastScrollMath.computeTargetScrollPx(-0.5f, 1000))
        assertEquals(1000, WsFastScrollMath.computeTargetScrollPx(2.0f, 1000))

        val thumbLen = WsFastScrollMath.computeThumbLengthPx(
            trackLengthPx = 600f,
            viewportPx = 600f,
            maxScrollPx = 12_000,
            minThumbPx = 42f
        )
        assertTrue(thumbLen in 42f..390f)

        assertFalse(WsFastScrollMath.shouldShowVerticalSlider(100, 800f))
        assertTrue(WsFastScrollMath.shouldShowVerticalSlider(1500, 800f))
        assertFalse(WsFastScrollMath.shouldShowHorizontalSlider(50, 400f))
        assertTrue(WsFastScrollMath.shouldShowHorizontalSlider(600, 400f))

        val colOffsets = floatArrayOf(0f, 74f, 148f, 222f, 296f)
        assertEquals(0, WsFastScrollMath.computeColIndexAtOffsetDp(colOffsets, 4, 0f))
        assertEquals(1, WsFastScrollMath.computeColIndexAtOffsetDp(colOffsets, 4, 74f))
        assertEquals(2, WsFastScrollMath.computeColIndexAtOffsetDp(colOffsets, 4, 200f))
        assertEquals(3, WsFastScrollMath.computeColIndexAtOffsetDp(colOffsets, 4, 999f))
    }

    @Test
    fun sheetListSearch_filtersCaseInsensitivelyAndShowsOnlyWhenScrollable() {
        val sheets = listOf(
            WsSheetData(id = "s1", name = "16-03-2026"),
            WsSheetData(id = "s2", name = "25-03-2026"),
            WsSheetData(id = "s3", name = "30-03-2026"),
            WsSheetData(id = "s4", name = "01-04-2026"),
            WsSheetData(id = "s5", name = "Summary")
        )

        assertEquals(listOf(0, 1, 2, 3, 4), filterWsSheetIndices(sheets, ""))
        assertEquals(listOf(0, 1, 2, 3, 4), filterWsSheetIndices(sheets, "   "))
        assertEquals(listOf(0, 1, 2), filterWsSheetIndices(sheets, "03-2026"))
        assertEquals(listOf(3), filterWsSheetIndices(sheets, "04-2026"))
        assertEquals(listOf(4), filterWsSheetIndices(sheets, "sum"))
        assertTrue(filterWsSheetIndices(sheets, "xyz").isEmpty())

        assertFalse(shouldShowWsSheetListSearch(sheetCount = 5, query = "", hasOverflowed = false))
        assertTrue(shouldShowWsSheetListSearch(sheetCount = 5, query = "sum", hasOverflowed = false))
        assertTrue(shouldShowWsSheetListSearch(sheetCount = 7, query = "", hasOverflowed = true))
        assertTrue(shouldShowWsSheetListSearch(sheetCount = 12, query = "", hasOverflowed = false))
    }

    @Test
    fun lazySheetBridge_skipsDefaultStylesBuildsLightweightShellsAndPreservesSiblings() {
        val sheetA = Worksheet(
            id = "sA",
            name = "16-03-2026",
            tabColorHex = 0xFF107C41L,
            cells = mapOf(
                "A1" to SheetCell(rawValue = "Plain"),
                "B1" to SheetCell(rawValue = "Bold", style = CellStyle(bold = true, bgColorHex = "#DDEEFF"))
            )
        )
        val sheetB = Worksheet(
            id = "sB",
            name = "17-03-2026",
            tabColorHex = 0xFF185ABDL,
            cells = mapOf("A1" to SheetCell(rawValue = "SiblingData"))
        )
        val wb = SheetWorkbook(sheets = listOf(sheetA, sheetB), activeSheetIndex = 0)

        // Default-styled cell A1 should not allocate an entry in ws.styles; formatted B1 must be preserved
        val wsA = sheetA.toWsSheetData()
        assertFalse(wsA.styles.containsKey("A1"))
        assertTrue(wsA.styles["B1"]?.bold == true)

        // Shell carries metadata without eagerly materializing cell maps
        val shellB = sheetB.toWsSheetShell()
        assertEquals("sB", shellB.id)
        assertEquals("17-03-2026", shellB.name)
        assertEquals(0xFF185ABDL, shellB.tabColorHex)
        assertTrue(shellB.cells.isEmpty())

        // Single-sheet edit updates active sheet while leaving sibling Worksheet instance untouched (referential equality)
        val editedWsA = wsA.copy(cells = wsA.cells + ("A1" to "Updated"))
        val updatedSingle = wb.updateSingleSheetFromWs(editedWsA, sheetIdx = 0, activeIdx = 0)
        assertEquals("Updated", updatedSingle.sheets[0].cells["A1"]?.rawValue)
        assertSame(sheetB, updatedSingle.sheets[1])

        // Structural update preserves unhydrated sibling cell data verbatim while applying tab color shell edits
        val recoloredShellB = shellB.copy(tabColorHex = 0xFFDC2626L)
        val updatedHydrated = wb.updateSheetsWithHydration(
            wsSheets = listOf(editedWsA, recoloredShellB),
            activeIdx = 0,
            hydratedIds = setOf("sA")
        )
        assertNotSame(sheetB, updatedHydrated.sheets[1])
        assertEquals(0xFFDC2626L, updatedHydrated.sheets[1].tabColorHex)
        assertEquals("SiblingData", updatedHydrated.sheets[1].cells["A1"]?.rawValue)
    }
}
