package shree.office.officesuite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.ui.screens.PdfExtractedPage
import shree.office.ui.screens.PdfTextSearchEngine
import shree.office.ui.screens.PdfTextSpan

class ProductionCrashFixesTest {

    @Test
    fun pdfSearchNearRightMarginNeverThrowsEmptyRange() {
        // Reproduces production crash: hitX = 0.89616114f -> old code ran coerceIn(0.07f, 0.94f - hitX = 0.04383886f)
        val (hitX, hitW) = PdfTextSearchEngine.clampSearchHighlightBounds(
            normX = 0.89616114f,
            normW = 0.25f,
            fracStart = 0.0f,
            fracLen = 0.4f
        )
        assertTrue(hitX in 0.02f..0.90f)
        assertTrue(hitW >= 0.02f)
        assertTrue(hitX + hitW <= 0.99f)

        val pages = listOf(
            PdfExtractedPage(
                pageIndex = 0,
                spans = listOf(
                    PdfTextSpan(text = "APDASCAC_PENSIONER_CODE_99", normX = 0.94f, normY = 0.5f, normW = 0.85f, normH = 0.03f),
                    PdfTextSpan(text = "OK", normX = 0.90f, normY = 0.6f, normW = 0.05f, normH = 0.03f)
                ),
                fullText = "APDASCAC_PENSIONER_CODE_99 OK"
            )
        )
        val hits = PdfTextSearchEngine.search("99", pages, pageCount = 1)
        assertEquals(1, hits.size)
        assertTrue(hits[0].normW > 0f)
        assertTrue(hits[0].normX + hits[0].normW <= 0.99f)
    }

    @Test
    fun pdfSearchHandlesNonFiniteInputsGracefully() {
        val (x, w) = PdfTextSearchEngine.clampSearchHighlightBounds(
            normX = Float.NaN,
            normW = Float.POSITIVE_INFINITY,
            fracStart = Float.NEGATIVE_INFINITY,
            fracLen = Float.NaN
        )
        assertTrue(x.isFinite() && w.isFinite())
        assertTrue(w > 0f)
        assertTrue(x + w <= 0.99f)
    }

    @Test
    fun largeSheetBinarySearchHandlesTenThousandRows() {
        val rows = 10_000
        val rowH = 24f
        val offsets = FloatArray(rows + 1) { it * rowH }
        assertEquals(0, wsFindRowIndexAtOffsetDp(offsets, rows, -50f))
        assertEquals(0, wsFindRowIndexAtOffsetDp(offsets, rows, 0f))
        assertEquals(0, wsFindRowIndexAtOffsetDp(offsets, rows, 23.9f))
        assertEquals(1, wsFindRowIndexAtOffsetDp(offsets, rows, 24f))
        assertEquals(5_000, wsFindRowIndexAtOffsetDp(offsets, rows, 5_000 * rowH))
        assertEquals(rows - 1, wsFindRowIndexAtOffsetDp(offsets, rows, 999_999f))
        assertEquals(0, wsFindRowIndexAtOffsetDp(offsets, rows, Float.NaN))
        assertEquals(0, wsFindRowIndexAtOffsetDp(FloatArray(0), 0, 100f))
    }

    @Test
    fun clippedViewportRectPreventsConstraintsOverflowOnHugeExcelSheet() {
        // Reproduces ~478,298 px tall sheet (e.g., 6,643 rows * 24dp * 3.0 density)
        val totalHeightDp = 159_432f
        val maxSafeDp = 8192f / 3f // ~2730 dp

        val topClip = wsComputeClippedViewportRect(
            docLeftDp = 0f,
            docTopDp = 0f,
            docRightDp = 1200f,
            docBotDp = totalHeightDp,
            scrollLeftDp = 0f,
            scrollTopDp = 0f,
            viewportWidthDp = 400f,
            viewportHeightDp = 800f,
            maxSafeDp = maxSafeDp
        )
        assertNotNull(topClip)
        topClip!!
        assertTrue(topClip.heightDp <= maxSafeDp)
        assertTrue(topClip.widthDp <= maxSafeDp)
        assertTrue(topClip.drawTop)
        assertFalse(topClip.drawBottom) // clipped at bottom — must not draw fake closing edge

        val midClip = wsComputeClippedViewportRect(
            docLeftDp = 0f,
            docTopDp = 0f,
            docRightDp = 1200f,
            docBotDp = totalHeightDp,
            scrollLeftDp = 0f,
            scrollTopDp = 80_000f,
            viewportWidthDp = 400f,
            viewportHeightDp = 800f,
            maxSafeDp = maxSafeDp
        )
        assertNotNull(midClip)
        midClip!!
        assertFalse(midClip.drawTop)
        assertFalse(midClip.drawBottom)
        assertTrue(midClip.heightDp <= maxSafeDp)

        val botClip = wsComputeClippedViewportRect(
            docLeftDp = 0f,
            docTopDp = 0f,
            docRightDp = 1200f,
            docBotDp = totalHeightDp,
            scrollLeftDp = 0f,
            scrollTopDp = totalHeightDp - 800f,
            viewportWidthDp = 400f,
            viewportHeightDp = 800f,
            maxSafeDp = maxSafeDp
        )
        assertNotNull(botClip)
        botClip!!
        assertFalse(botClip.drawTop)
        assertTrue(botClip.drawBottom)

        val offscreen = wsComputeClippedViewportRect(
            docLeftDp = 0f,
            docTopDp = 0f,
            docRightDp = 200f,
            docBotDp = 100f,
            scrollLeftDp = 0f,
            scrollTopDp = 80_000f,
            viewportWidthDp = 400f,
            viewportHeightDp = 800f,
            maxSafeDp = maxSafeDp
        )
        assertNull(offscreen)
    }

    @Test
    fun safeDpToPxGuardsHugeAndNonFiniteValues() {
        assertEquals(0, wsSafeDpToPx(Float.NaN, 3f))
        assertEquals(0, wsSafeDpToPx(-10f, 3f))
        assertEquals(478_296, wsSafeDpToPx(159_432f, 3f))
        assertEquals(0, wsSafeDpToPx(Float.POSITIVE_INFINITY, 3f))
        assertEquals(100_000_000, wsSafeDpToPx(500_000_000f, 3f))
    }
}
