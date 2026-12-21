package shree.office.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.PageMarginPreset
import shree.office.model.PageSetup
import shree.office.model.TextFormatStyle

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

    // Verifies a standard 1-page official A4 letter (~25 short/medium paragraphs + spacing) stays on Page 1
    @Test
    fun officialOnePageGovernmentLetterFitsOnSingleA4Page() {
        val metrics = computeDocPageMetrics(PageSetup(paperSize = "A4", margin = PageMarginPreset.NORMAL))
        val blocks = listOf(
            DocBlock(text = ""),
            DocBlock(text = "To:"),
            DocBlock(text = "The Mandal Parishad Development Officer (MPDO),"),
            DocBlock(text = "Bhogapuram Mandal,"),
            DocBlock(text = "Vizianagaram District."),
            DocBlock(text = ""),
            DocBlock(text = "Through:"),
            DocBlock(text = "The Panchayat Development Officer,", style = TextFormatStyle(leftIndentDp = 90f)),
            DocBlock(text = "Bhogapuram Mandal.", style = TextFormatStyle(leftIndentDp = 90f)),
            DocBlock(text = ""),
            DocBlock(
                text = "Sub: Establishment – Panchayat Secretaries – Request for sanction of 6 Years Special Grade Scale under Automatic Advancement Scheme (AAS) – Ravada GP – Forwarding of proposals to DPO – Reg.",
                style = TextFormatStyle(leftIndentDp = 36f, firstLineIndentDp = -36)
            ),
            DocBlock(text = ""),
            DocBlock(text = "Ref: 1. G.O.Ms.No.68, Finance (PC-II) Dept., dt. 12.06.2015."),
            DocBlock(text = "2. G.O.Ms.No.1, Fin (PC-TA) Dept., dt. 17.01.2022.", style = TextFormatStyle(leftIndentDp = 28f)),
            DocBlock(text = "3. Date of Joining: 21-11-2019.", style = TextFormatStyle(leftIndentDp = 28f)),
            DocBlock(text = "4. Cir.Memo.No.3452198/CPR&RD/B1/2026, 08-10-2026", style = TextFormatStyle(leftIndentDp = 28f)),
            DocBlock(text = ""),
            DocBlock(text = "Respected Sir / Madam,"),
            DocBlock(text = ""),
            DocBlock(
                text = "I submit that I am KALEPU SUNEETHA working as Panchayat Secretary, Grade-VI (Digital Assistant) at RAVADA Gram Panchayat of Bhogapuram Mandal. I joined duty on the FN of 21-11-2019. I have completed 06 years of continuous, regular service by 21-11-2025 with a clear record. As per the government orders in references 1 and 2, I am eligible for the sanction of Special Grade Post Scale under the Automatic Advancement Scheme.",
                style = TextFormatStyle(firstLineIndentDp = 24)
            ),
            DocBlock(
                text = "Therefore, I request you to kindly verify my service register and forward the AAS proposals to the District Panchayat Officer (DPO) for early sanction of the 6 Years Automatic Advancement Scale.",
                style = TextFormatStyle(firstLineIndentDp = 24)
            ),
            DocBlock(text = "Thank you, Sir/Madam."),
            DocBlock(text = ""),
            DocBlock(text = "Yours faithfully,", style = TextFormatStyle(leftIndentDp = 220f)),
            DocBlock(text = "Panchayat Secretary GR VI -(DA), Ravada GP.", style = TextFormatStyle(leftIndentDp = 200f)),
            DocBlock(text = "From:"),
            DocBlock(text = "KALEPU SUNEETHA"),
            DocBlock(text = "Panchayat Secretary, Gr-VI (Digital Assistant),"),
            DocBlock(text = "Ravada Gram Panchayat, Bhogapuram Mandal."),
            DocBlock(text = "Email ID: kalepusuni74@gmail.com, Cell: 8142093383.")
        )
        val pages = paginateDocBlocks(blocks, metrics, columnCount = 1)
        assertEquals("Expected official 1-page A4 letter to fit on 1 page without spilling, got ${pages.size}", 1, pages.size)
    }
}
