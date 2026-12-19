package shree.office.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.PageMarginPreset
import shree.office.model.PageSetup

class DocsPageLayoutEngineTest {

    @Test
    fun pageMetricsMatchPaperRatiosAndMargins() {
        val narrow = computeDocPageMetrics(PageSetup(paperSize = "A4", margin = PageMarginPreset.NARROW))
        val normal = computeDocPageMetrics(PageSetup(paperSize = "A4", margin = PageMarginPreset.NORMAL))
        val wide = computeDocPageMetrics(PageSetup(paperSize = "A4", margin = PageMarginPreset.WIDE))

        assertTrue(narrow.usableWidthDp > normal.usableWidthDp)
        assertTrue(normal.usableWidthDp > wide.usableWidthDp)
        assertEquals(842f / 595f, normal.pageHeightDp / normal.pageWidthDp, 0.02f)

        val landscape = computeDocPageMetrics(PageSetup(paperSize = "A4", isLandscape = true))
        assertTrue(landscape.pageWidthDp > landscape.pageHeightDp)
    }

    @Test
    fun manualPageBreakSplitsIntoDiscretePages() {
        val metrics = computeDocPageMetrics(PageSetup(paperSize = "A4"))
        val blocks = listOf(
            DocBlock(type = DocBlockType.TITLE, text = "Executive Proposal"),
            DocBlock(type = DocBlockType.PARAGRAPH, text = "Page 1 content"),
            DocBlock(type = DocBlockType.PAGE_BREAK),
            DocBlock(type = DocBlockType.HEADING_1, text = "Budget Allocation")
        )
        val pages = paginateDocBlocks(blocks, metrics, columnCount = 1)
        assertEquals(2, pages.size)
        assertEquals(1, pages[0].pageNumber)
        assertEquals(2, pages[0].totalPages)
        assertTrue(pages[0].endedByManualBreak)
        assertEquals("Budget Allocation", pages[1].rows.first().first().second.text)
    }

    @Test
    fun overflowingContentAutomaticallyPaginatesAcrossSheets() {
        val metrics = computeDocPageMetrics(PageSetup(paperSize = "A4", margin = PageMarginPreset.NORMAL))
        val longPara = "This proposal outlines a complete mobile office suite with real physical A4 pagination and desktop formatting fidelity. ".repeat(5)
        val blocks = List(18) { DocBlock(type = DocBlockType.PARAGRAPH, text = longPara) }
        val pages = paginateDocBlocks(blocks, metrics, columnCount = 1)
        assertTrue("Expected overflow onto multiple physical sheets, got ${pages.size}", pages.size >= 2)
        pages.forEachIndexed { idx, pg ->
            assertEquals(idx + 1, pg.pageNumber)
            assertEquals(pages.size, pg.totalPages)
        }
    }
}
