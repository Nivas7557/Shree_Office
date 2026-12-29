package shree.office.officesuite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import shree.office.data.cache.BinarySnapshotCache
import shree.office.model.ChartKind
import shree.office.model.SheetCell
import shree.office.model.SheetChart
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet

class ExcelOpenCrashGuardTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parseCellKeyRejectsOverflowAndInvalidCoordinates() {
        val out = IntArray(2)
        assertTrue(wsParseCellKeyInto("A1", out))
        assertEquals(0, out[0])
        assertEquals(0, out[1])

        assertTrue(wsParseCellKeyInto("XFD1048576", out))
        assertEquals(1_048_575, out[0])
        assertEquals(16_383, out[1])

        assertFalse(wsParseCellKeyInto("A99999999999", out))
        assertFalse(wsParseCellKeyInto("XFE1", out))
        assertFalse(wsParseCellKeyInto("A1048577", out))
        assertFalse(wsParseCellKeyInto("A0", out))
        assertFalse(wsParseCellKeyInto("ZZZZZZZ1", out))
        assertFalse(wsParseCellKeyInto("B-5", out))
    }

    @Test
    fun effectiveGridBoundsCapsExtremeExcelRanges() {
        val extreme = WsSheetData(
            id = "s_extreme",
            name = "Extreme",
            cells = mapOf("XFD1048576" to "val"),
            merged = listOf(WsMergedRegion(0, 0, 1_048_575, 16_383)),
            rowHeightsDp = mapOf(999_999 to 28f, -5 to 28f),
            colWidthsDp = mapOf(50_000 to 90f, -2 to 90f)
        )
        val (rows, cols) = extreme.effectiveGridBounds()
        assertEquals(WS_MAX_GRID_ROWS, rows)
        assertEquals(WS_MAX_GRID_COLS, cols)
    }

    @Test
    fun chartConversionSurvivesExtremeRowRange() {
        val ws = Worksheet(
            id = "s_chart",
            name = "Charts",
            cells = mapOf(
                "A1" to SheetCell(rawValue = "Jan"),
                "B1" to SheetCell(rawValue = "42"),
                "A2" to SheetCell(rawValue = "Feb"),
                "B2" to SheetCell(rawValue = "84")
            ),
            charts = listOf(
                SheetChart(
                    id = "c1",
                    title = "HugeRange",
                    kind = ChartKind.BAR,
                    labelCol = 0,
                    valueCol = 1,
                    startRow = -10,
                    endRow = 1_000_000
                )
            )
        )
        val converted = ws.toWsSheetData(emptyMap())
        assertEquals(1, converted.charts.size)
        assertEquals(listOf("Jan", "Feb"), converted.charts.first().labels)
        assertEquals(listOf(42.0, 84.0), converted.charts.first().values)
    }

    @Test
    fun duplicateSheetIdsPreserveDistinctSheetsByIndex() {
        val orig = SheetWorkbook(
            sheets = listOf(
                Worksheet(id = "dup", name = "First", cells = mapOf("A1" to SheetCell(rawValue = "1"))),
                Worksheet(id = "dup", name = "Second", cells = mapOf("A1" to SheetCell(rawValue = "2")))
            ),
            activeSheetIndex = 0
        )
        val wsSheets = listOf(
            WsSheetData(id = "dup", name = "First", cells = mapOf("A1" to "10")),
            WsSheetData(id = "dup", name = "Second", cells = mapOf("A1" to "2"))
        )
        val updatedHydrated = orig.updateSheetsWithHydration(wsSheets, activeIdx = 0, hydratedIds = setOf("dup"))
        assertEquals("First", updatedHydrated.sheets[0].name)
        assertEquals("10", updatedHydrated.sheets[0].cells["A1"]?.rawValue)
        assertEquals("Second", updatedHydrated.sheets[1].name)
        assertEquals("2", updatedHydrated.sheets[1].cells["A1"]?.rawValue)

        val updatedFull = orig.updateFromWsSheets(wsSheets, activeIdx = 1)
        assertEquals("First", updatedFull.sheets[0].name)
        assertEquals("Second", updatedFull.sheets[1].name)
    }

    @Test
    fun binarySnapshotCacheRejectsEmptyAndReopensValidWorkbook() {
        val cache = BinarySnapshotCache(tempFolder.newFolder("snap_guard"))
        val file = tempFolder.newFile("book.xlsx").apply {
            writeBytes("PK-test-bytes".toByteArray())
        }

        // Empty workbook must never be cached
        assertFalse(cache.putSheet(file, SheetWorkbook(sheets = emptyList())))
        assertNull(cache.getFreshSheet(file))

        val valid = SheetWorkbook(
            sheets = listOf(
                Worksheet(
                    id = "s1",
                    name = "Sales",
                    cells = mapOf(
                        "A1" to SheetCell(rawValue = "50"),
                        "A2" to SheetCell(rawValue = "=A1*3")
                    )
                )
            )
        )
        assertTrue(cache.putSheet(file, valid))
        val firstOpen = cache.getFreshSheet(file)
        val secondOpen = cache.getFreshSheet(file)
        assertNotNull(firstOpen)
        assertNotNull(secondOpen)
        assertEquals("Sales", secondOpen!!.sheets.first().name)
        assertEquals("=A1*3", secondOpen.sheets.first().cells["A2"]?.rawValue)
    }

    @Test
    fun formulaEvaluationHandlesOutOfRangeSheetIndexAndValidFormulas() {
        val wb = SheetWorkbook(
            sheets = listOf(
                Worksheet(
                    id = "s1",
                    name = "Main",
                    cells = mapOf(
                        "A1" to SheetCell(rawValue = "10"),
                        "A2" to SheetCell(rawValue = "=A1+5")
                    )
                )
            )
        )
        val evaluated = wsEvaluateSheetWithEngine(wb, 0)
        assertEquals("15", evaluated["A2"])
        assertTrue(wsEvaluateSheetWithEngine(wb, 99).isEmpty())
    }
}
