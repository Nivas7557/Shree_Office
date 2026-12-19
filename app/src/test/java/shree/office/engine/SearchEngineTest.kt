package shree.office.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.*

class SearchEngineTest {

    @Test
    fun regexAndCaseSensitiveMatchingWorksSafely() {
        val opts = SearchOptions(query = "Q[1-4]-\\d{4}", useRegex = true, matchCase = true)
        val compiled = SearchEngine.compile(opts)
        assertTrue(compiled is CompiledPattern.Valid)

        val text = "Revenue Q1-2026 grew vs q2-2026 and Q4-2026"
        val ranges = SearchEngine.findRanges(text, compiled)
        assertEquals(2, ranges.size)
        assertEquals("Q1-2026", text.substring(ranges[0]))
        assertEquals("Q4-2026", text.substring(ranges[1]))
    }

    @Test
    fun invalidRegexReturnsGracefulErrorInsteadOfCrashing() {
        val compiled = SearchEngine.compile(SearchOptions(query = "[unclosed(", useRegex = true))
        assertTrue(compiled is CompiledPattern.Invalid)
        assertEquals(0, SearchEngine.countMatches("hello [unclosed(", compiled))
    }

    @Test
    fun replaceAllSupportsRegexCaptureGroupsAndLiteralMode() {
        val regexOpts = SearchOptions(query = "(\\w+)=(\\d+)", useRegex = true)
        val (replaced, count) = SearchEngine.replaceAll("A=10, B=25", "$1:[$2]", regexOpts)
        assertEquals(2, count)
        assertEquals("A:[10], B:[25]", replaced)

        val literalOpts = SearchOptions(query = "$100", useRegex = false)
        val (litReplaced, litCount) = SearchEngine.replaceAll("Cost is $100 today", "$200", literalOpts)
        assertEquals(1, litCount)
        assertEquals("Cost is $200 today", litReplaced)
    }

    @Test
    fun replaceSingleOnlyReplacesTargetOccurrence() {
        val opts = SearchOptions(query = "foo", useRegex = false, matchCase = false)
        val result = SearchEngine.replaceSingle("foo bar FOO baz", 1, "QUX", opts)
        assertEquals("foo bar QUX baz", result)
    }

    @Test
    fun globalSearchFindsHitsAcrossDocsSheetsAndSlides() {
        val compiled = SearchEngine.compile(SearchOptions(query = "budget\\s+\\d+", useRegex = true, matchCase = false))
        val docEntry = FileEntry("/tmp/r.omnidoc", "r.omnidoc", "Report", "", false, OfficeFileType.DOC)
        val doc = DocDocument(
            blocks = listOf(
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Annual Budget 2026 approved"),
                DocBlock(type = DocBlockType.TABLE, tableRows = listOf(listOf("Item", "Budget 2027")))
            )
        )
        val docHits = SearchEngine.searchDocument(docEntry, doc, compiled)
        assertEquals(2, docHits.size)

        val sheetEntry = FileEntry("/tmp/f.omnixl", "f.omnixl", "Finance", "", false, OfficeFileType.SHEET)
        val wb = SheetWorkbook(
            sheets = listOf(
                Worksheet(name = "Summary", cells = mapOf("B2" to SheetCell(rawValue = "Budget 2026 Total")))
            )
        )
        val sheetHits = SearchEngine.searchWorkbook(sheetEntry, wb, compiled)
        assertEquals(1, sheetHits.size)
        assertEquals(0, sheetHits.first().targetSheetIndex)
        assertEquals("Summary!B2", sheetHits.first().locationLabel)

        val slideEntry = FileEntry("/tmp/d.omnippt", "d.omnippt", "Deck", "", false, OfficeFileType.SLIDE)
        val deck = SlideDeck(
            slides = listOf(
                SlidePage(elements = listOf(SlideElement(text = "Q4 Budget 2026 Plan")), speakerNotes = "Review budget 2027 next")
            )
        )
        val slideHits = SearchEngine.searchSlideDeck(slideEntry, deck, compiled)
        assertEquals(2, slideHits.size)
        assertEquals(0, slideHits.first().targetSlideIndex)
    }
}
