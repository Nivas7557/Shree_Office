package shree.office.officesuite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.engine.FormulaEngine
import shree.office.engine.OoxmlEngine
import shree.office.model.CellStyle
import shree.office.model.NumberFormatType
import shree.office.model.ShapeKind
import shree.office.model.SheetCell
import shree.office.model.SheetPageSetup
import shree.office.model.SheetWorkbook
import shree.office.model.SlideAspectRatio
import shree.office.model.SlideDeck
import shree.office.model.SlideElement
import shree.office.model.SlideElementKind
import shree.office.model.SlidePage
import shree.office.model.Worksheet
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class DesktopParityAuditFixesTest {

    @Test
    fun formulaEngineHandlesErrorLiteralsAndMultiCellNamedRanges() {
        val ws = Worksheet(
            name = "Data",
            cells = mapOf(
                "A1" to SheetCell("10"),
                "A2" to SheetCell("20"),
                "A3" to SheetCell("30"),
                "B1" to SheetCell("=#REF!*2"),
                "B2" to SheetCell("=SUM(#DIV/0!, 5)"),
                "B3" to SheetCell("=SUM(Sales)")
            )
        )
        val wb = SheetWorkbook(
            sheets = listOf(ws),
            namedRanges = mapOf("Sales" to "A1:A3")
        )
        val eval = FormulaEngine.evaluateWorksheet(wb, 0)
        assertEquals("#REF!", eval["B1"]?.asPlainString())
        assertEquals("#DIV/0!", eval["B2"]?.asPlainString())
        assertEquals("60", eval["B3"]?.asPlainString())
    }

    @Test
    fun sheetDataFixesBlankDupesHeaderSortEmptyDelimGoalSeekAndFilterDelete() {
        val withBlanks = WsSheetData(
            id = "s1",
            name = "Sheet1",
            cells = mapOf(
                "A1" to "Item", "B1" to "Amount",
                "A2" to "Apples", "B2" to "30",
                "A3" to "Bananas", "B3" to "10",
                "A5" to "Apples", "B5" to "30",
                "A7" to "Cherries", "B7" to "20"
            ),
            hasFilter = true,
            filterHeaderRow = 0,
            filterColumn = 0,
            filterQuery = "a"
        )

        // sortByColumn preserves header row 0 when filter is active
        val sorted = withBlanks.sortByColumn(targetCol = 1, ascending = true)
        assertEquals("Item", sorted.cells["A1"])
        assertEquals("Bananas", sorted.cells["A2"])
        assertEquals("Cherries", sorted.cells["A3"])

        // deleteRowAt clearing filter metadata when header row itself is deleted
        val afterHeaderDel = withBlanks.deleteRowAt(0)
        assertFalse(afterHeaderDel.hasFilter)
        assertNull(afterHeaderDel.filterQuery)

        // removeDuplicateRows preserves blank rows (row 4 and row 6 stay blank, duplicate row 5 removed)
        val (deduped, removedCount) = withBlanks.removeDuplicateRows()
        assertEquals(1, removedCount)
        assertEquals("Apples", deduped.cells["A2"])
        assertEquals("Bananas", deduped.cells["A3"])
        assertEquals("Cherries", deduped.cells["A6"])

        // textToColumns guards empty delimiter without splitting into characters
        val (unchanged, splitRows) = withBlanks.textToColumns(0, "")
        assertEquals(0, splitRows)
        assertEquals(withBlanks.cells, unchanged.cells)

        // solveGoalSeek rejects non-converged equations (x^2 = -10 has no real root)
        val noRootSheet = WsSheetData(
            id = "s2",
            name = "GS",
            cells = mapOf("A1" to "2", "B1" to "=A1*A1")
        )
        assertNull(noRootSheet.solveGoalSeek("B1", "A1", -10.0))
    }

    @Test
    fun rewriteCrossSheetRefsIsCaseInsensitiveAndSkipsStringLiterals() {
        assertEquals(
            "='Q1 Sales'!A1+\"Sheet1!B1\"",
            wsRewriteCrossSheetRefs("=sheet1!A1+\"Sheet1!B1\"", "Sheet1", "Q1 Sales")
        )
        assertEquals(
            "=Revenue!C3",
            wsRewriteCrossSheetRefs("='O''Brien'!C3", "O'Brien", "Revenue")
        )
    }

    @Test
    fun dataBridgePreservesPerSideBordersFormatsAndMatchesById() {
        val sh1 = Worksheet(
            id = "ws_a",
            name = "Alpha",
            cells = mapOf(
                "A1" to SheetCell(
                    rawValue = "45000",
                    style = CellStyle(
                        numberFormat = NumberFormatType.DATE,
                        borderBottom = "double:#000000",
                        borderTop = "thin:#000000",
                        customFormatCode = "yyyy-mm-dd",
                        shrinkToFit = true
                    )
                ),
                "B1" to SheetCell(
                    rawValue = "12345",
                    style = CellStyle(
                        numberFormat = NumberFormatType.SCIENTIFIC,
                        borderLeft = "thin:#000000"
                    )
                )
            )
        )
        val sh2 = Worksheet(id = "ws_b", name = "Beta", cells = mapOf("A1" to SheetCell("Stay")))
        val wb = SheetWorkbook(sheets = listOf(sh1, sh2))

        val wsLive1 = sh1.toWsSheetData()
        val wsLive2 = sh2.toWsSheetData()
        assertEquals("Date", wsLive1.styles["A1"]?.numberFormat)
        assertEquals(WsBorderMode.TOP_DOUBLE_BOTTOM, wsLive1.styles["A1"]?.borderMode)
        assertEquals("yyyy-mm-dd", wsLive1.styles["A1"]?.customFormatCode)
        assertTrue(wsLive1.styles["A1"]?.shrinkToFit == true)
        assertEquals("Scientific", wsLive1.styles["B1"]?.numberFormat)
        assertEquals(WsBorderMode.LEFT, wsLive1.styles["B1"]?.borderMode)

        // Reorder sheets and verify ID matching preserves each worksheet's identity
        val updatedWb = wb.updateFromWsSheets(listOf(wsLive2, wsLive1), activeIdx = 0)
        assertEquals("ws_b", updatedWb.sheets[0].id)
        assertEquals("ws_a", updatedWb.sheets[1].id)
        assertEquals(NumberFormatType.DATE, updatedWb.sheets[1].cells["A1"]?.style?.numberFormat)
        assertEquals("double:#000000", updatedWb.sheets[1].cells["A1"]?.style?.borderBottom)
        assertEquals("thin:#000000", updatedWb.sheets[1].cells["A1"]?.style?.borderTop)
        assertEquals(NumberFormatType.SCIENTIFIC, updatedWb.sheets[1].cells["B1"]?.style?.numberFormat)
        assertEquals("yyyy-mm-dd", updatedWb.sheets[1].cells["A1"]?.style?.customFormatCode)
        assertTrue(updatedWb.sheets[1].cells["A1"]?.style?.shrinkToFit == true)

        // Verify SlideDeck ID matching & shape fill color preservation on reorder
        val p1 = SlidePage(
            id = "sld_1",
            elements = listOf(
                SlideElement(kind = SlideElementKind.TEXT, text = "First"),
                SlideElement(kind = SlideElementKind.SHAPE, text = "Badge", shapeKind = ShapeKind.ROUNDED_RECT, fillColorHex = "#10B981")
            )
        )
        val p2 = SlidePage(
            id = "sld_2",
            elements = listOf(SlideElement(kind = SlideElementKind.TEXT, text = "Second"))
        )
        val deck = SlideDeck(slides = listOf(p1, p2))
        val wsSlides = deck.toWsSlides()
        val reorderedDeck = deck.withUpdatedWsSlides(listOf(wsSlides[1], wsSlides[0]), activeIdx = 1)
        assertEquals("sld_2", reorderedDeck.slides[0].id)
        assertEquals("sld_1", reorderedDeck.slides[1].id)
        val badgeShape = reorderedDeck.slides[1].elements.first { it.kind == SlideElementKind.SHAPE }
        assertEquals("#10B981", badgeShape.fillColorHex)
    }

    @Test
    fun csvImportHandlesBomAndMultilineQuotedFields() {
        val csv = "\uFEFFName,Notes,Amount\r\n\"Alice\",\"Line 1\nLine 2\",100\r\n\"Bob\",\"He said \"\"Hi\"\"\",200"
        val wb = OoxmlEngine.importCsv(ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)), "CsvTest")
        val cells = wb.sheets.first().cells
        assertEquals("Name", cells["A1"]?.rawValue)
        assertEquals("Line 1\nLine 2", cells["B2"]?.rawValue)
        assertEquals("100", cells["C2"]?.rawValue)
        assertEquals("He said \"Hi\"", cells["B3"]?.rawValue)
    }

    @Test
    fun xlsxExportNormalizesPrintAreaPrintTitlesAndNonFiniteValues() {
        val ws = Worksheet(
            name = "Q1 Sales",
            cells = mapOf(
                "A1" to SheetCell("Header"),
                "A2" to SheetCell("=0/0"),
                "A3" to SheetCell("=1/0")
            ),
            pageSetup = SheetPageSetup(
                printArea = "'Q1 Sales'!\$A\$1:\$B\$10",
                printTitleRows = "\$1:\$1"
            )
        )
        val wb = SheetWorkbook(sheets = listOf(ws))
        val tmp = File.createTempFile("parity_test_", ".xlsx")
        try {
            OoxmlEngine.exportXlsx(wb, tmp)
            ZipFile(tmp).use { zf ->
                val wbXml = zf.getInputStream(zf.getEntry("xl/workbook.xml")).bufferedReader().readText()
                val sheetXml = zf.getInputStream(zf.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
                // No double sheet prefix or double $$
                assertFalse("Should not contain duplicate sheet prefix: $wbXml", wbXml.contains("!!"))
                assertFalse("Should not contain double dollar sign: $wbXml", wbXml.contains("$$"))
                assertTrue(wbXml.contains("\$1:\$1"))
                // No NaN or Infinity emitted in XML <v>
                assertFalse(sheetXml.contains("<v>NaN</v>"))
                assertFalse(sheetXml.contains("<v>Infinity</v>"))
                assertTrue(sheetXml.contains("t=\"e\""))
            }
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun pptxImportDetects4x3AspectHiddenSlideBorderVsFillAndTable() {
        val bytes = ByteArrayOutputStream().use { bos ->
            ZipOutputStream(bos).use { zos ->
                fun put(name: String, xml: String) {
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(xml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
                put(
                    "ppt/presentation.xml",
                    """<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                        <p:sldSz cx="9144000" cy="6858000" type="screen4x3"/>
                    </p:presentation>"""
                )
                put(
                    "ppt/slides/slide1.xml",
                    """<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" show="0">
                        <p:cSld><p:spTree>
                            <p:sp>
                                <p:nvSpPr><p:cNvPr id="1" name="Shape"/></p:nvSpPr>
                                <p:spPr>
                                    <a:xfrm rot="5400000" flipH="1"><a:off x="914400" y="685800"/><a:ext cx="1828800" cy="1371600"/></a:xfrm>
                                    <a:prstGeom prst="ellipse"/>
                                    <a:solidFill><a:srgbClr val="00FF00"/></a:solidFill>
                                    <a:ln><a:solidFill><a:srgbClr val="FF0000"/></a:solidFill></a:ln>
                                </p:spPr>
                                <p:txBody><a:p><a:r><a:t>Hello</a:t></a:r></a:p></p:txBody>
                            </p:sp>
                            <p:graphicFrame>
                                <p:xfrm><a:off x="914400" y="2743200"/><a:ext cx="4572000" cy="1371600"/></p:xfrm>
                                <a:graphic><a:graphicData><a:tbl>
                                    <a:tr><a:tc><a:txBody><a:p><a:r><a:t>ColA</a:t></a:r></a:p></a:txBody></a:tc><a:tc><a:txBody><a:p><a:r><a:t>ColB</a:t></a:r></a:p></a:txBody></a:tc></a:tr>
                                    <a:tr><a:tc><a:txBody><a:p><a:r><a:t>10</a:t></a:r></a:p></a:txBody></a:tc><a:tc><a:txBody><a:p><a:r><a:t>20</a:t></a:r></a:p></a:txBody></a:tc></a:tr>
                                </a:tbl></a:graphicData></a:graphic>
                            </p:graphicFrame>
                        </p:spTree></p:cSld>
                    </p:sld>"""
                )
            }
            bos.toByteArray()
        }
        val deck = OoxmlEngine.importPptx(ByteArrayInputStream(bytes))
        assertEquals(SlideAspectRatio.STD_4_3, deck.aspectRatio)
        val slide = deck.slides.first()
        assertTrue(slide.isHidden)
        val shape = slide.elements.firstOrNull { it.text == "Hello" }
        assertTrue(shape != null)
        assertEquals("#00FF00", shape!!.fillColorHex)
        assertEquals("#FF0000", shape.borderColorHex)
        assertEquals(90f, shape.rotationDeg, 0.01f)
        assertTrue(shape.flipH)
        assertEquals(ShapeKind.OVAL, shape.shapeKind)
        val table = slide.elements.firstOrNull { it.kind == SlideElementKind.TABLE }
        assertTrue(table != null)
        assertEquals(2, table!!.tableRows.size)
        assertEquals(listOf("ColA", "ColB"), table.tableRows[0])
        assertEquals(listOf("10", "20"), table.tableRows[1])
    }
}
