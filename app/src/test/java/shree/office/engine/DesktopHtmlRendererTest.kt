package shree.office.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.CellBorderStyle
import shree.office.model.CellStyle
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.InlineSpan
import shree.office.model.NumberFormatType
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.TextFormatStyle
import shree.office.model.Worksheet

class DesktopHtmlRendererTest {

    @Test
    fun renderWorkbookPagesIncludesHeadingsFrozenPanesNumericAlignAndBridgeAttrs() {
        val ws = Worksheet(
            name = "Ledger",
            frozenRows = 1,
            frozenCols = 1,
            cells = mapOf(
                "A1" to SheetCell("Item", style = CellStyle(bold = true)),
                "B1" to SheetCell("Amount", style = CellStyle(bold = true)),
                "C1" to SheetCell("Active", style = CellStyle(bold = true)),
                "A2" to SheetCell("Service Fee"),
                "B2" to SheetCell("1250.5", style = CellStyle(numberFormat = NumberFormatType.CURRENCY_INR, borderStyle = CellBorderStyle.ALL)),
                "C2" to SheetCell("=B2>1000")
            )
        )
        val wb = SheetWorkbook(sheets = listOf(ws))
        val pages = DesktopHtmlRenderer.renderWorkbookPages(
            workbook = wb,
            darkPaper = false,
            gridlines = DesktopGridlinesMode.SOFT,
            showHeadings = true,
            pageBreakView = true,
            activeRow = 1,
            activeCol = 1
        )

        assertTrue(pages.size == 1)
        val html = pages[0].html
        assertTrue(html.contains("class=\"col-hdr\""))
        assertTrue(html.contains("class=\"row-hdr\""))
        assertTrue(html.contains("position:sticky;"))
        assertTrue(html.contains("border-bottom:2px solid #107C41;"))
        assertTrue(html.contains("border-right:2px solid #107C41;"))
        assertTrue(html.contains("data-r=\"1\" data-c=\"1\""))
        assertTrue(html.contains("text-align:right;"))
        assertTrue(html.contains("text-align:center;"))
        assertTrue(html.contains("ShreeDeskBridge.onSelectCell"))
    }

    @Test
    fun renderWorkbookPagesHidesHeadingsWhenDisabled() {
        val ws = Worksheet(name = "Sheet1", cells = mapOf("A1" to SheetCell("Hello")))
        val wb = SheetWorkbook(sheets = listOf(ws))
        val pages = DesktopHtmlRenderer.renderWorkbookPages(
            workbook = wb,
            darkPaper = true,
            gridlines = DesktopGridlinesMode.NONE,
            showHeadings = false
        )
        val html = pages[0].html
        assertFalse(html.contains("<thead>"))
        assertFalse(html.contains("class=\"row-hdr\""))
    }

    @Test
    fun wordDesktopEngineRendersCarlitoMetricsTransformScaleRichSpansAndHangingIndent() {
        val doc = DocDocument(
            blocks = listOf(
                DocBlock(type = DocBlockType.HEADING_1, text = "Title Heading"),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Sub:\tHanging paragraph with bold highlight",
                    style = TextFormatStyle(leftIndentDp = 28f, firstLineIndentDp = -28),
                    inlineSpans = listOf(InlineSpan(start = 28, end = 32, bold = true, textColorHex = "#1D4ED8"))
                ),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(listOf("Col A", "Col B"), listOf("Val 1", "Val 2"))
                )
            )
        )
        val page = WordDesktopEngine.renderModel(doc, darkPaper = false, singlePage = false)
        assertTrue(page.html.contains("Title Heading"))
        assertTrue(page.html.contains("https://shree.local/font/carlito.ttf"))
        assertTrue(page.html.contains("https://shree.local/font/caladea.ttf"))
        assertTrue(page.html.contains("https://shree.local/font/tinos.ttf"))
        assertTrue(page.html.contains("white-space:pre-wrap"))
        assertTrue(page.html.contains("text-indent:-35.9pt"))
        assertTrue(page.html.contains("color:#1D4ED8"))
        assertTrue(page.html.contains("paginatePages()"))
        assertTrue(page.html.contains("solveTabs("))
        assertTrue(page.html.contains("applyViewportScale()"))
        assertTrue(page.html.contains("ShreeDeskBridge.onDocMetrics"))
    }
}
