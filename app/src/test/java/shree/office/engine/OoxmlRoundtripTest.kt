package shree.office.engine

import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.InlineSpan
import shree.office.model.PageSetup
import shree.office.model.TextFormatStyle
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

class OoxmlRoundtripTest {

    @Test
    fun exportDocxEmitsWellFormedOoxmlWithPageSetupAndRichStyling() {
        val doc = DocDocument(
            pageSetup = PageSetup(
                paperSize = "Letter",
                isLandscape = true,
                columnCount = 2,
                headerText = "Quarterly Review",
                footerText = "Confidential",
                customMarginTopDp = 31.2f,
                customMarginLeftDp = 39.0f
            ),
            blocks = listOf(
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Executive Summary Highlight",
                    style = TextFormatStyle(
                        fontFamily = "Merriweather",
                        fontSizeSp = 14f,
                        bold = true,
                        align = HorizontalAlign.CENTER,
                        highlightColorHex = "#FEF08A",
                        spaceBeforeDp = 12f,
                        spaceAfterDp = 8,
                        lineSpacing = 1.5f,
                        leftIndentDp = 15.6f,
                        firstLineIndentDp = 10
                    ),
                    inlineSpans = listOf(
                        InlineSpan(start = 10, end = 17, textColorHex = "#DC2626", superscript = true)
                    )
                ),
                DocBlock(type = DocBlockType.NUMBERED, text = "First action item"),
                DocBlock(type = DocBlockType.NUMBERED, text = "Second action item")
            )
        )

        val tmp = File.createTempFile("shree_docx_export_", ".docx")
        try {
            OoxmlEngine.exportDocx(doc, tmp)
            ZipFile(tmp).use { zip ->
                val docEntry = zip.getEntry("word/document.xml")
                val hdrEntry = zip.getEntry("word/header1.xml")
                val ftrEntry = zip.getEntry("word/footer1.xml")
                assertTrue(docEntry != null && hdrEntry != null && ftrEntry != null)

                val docXml = zip.getInputStream(docEntry).bufferedReader().readText()
                // Validate strict XML well-formedness via JDK parser
                DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                    .newDocumentBuilder()
                    .parse(ByteArrayInputStream(docXml.toByteArray(Charsets.UTF_8)))

                assertTrue(docXml.contains("w:orient=\"landscape\""))
                assertTrue(docXml.contains("<w:pgSz w:w=\"15840\" w:h=\"12240\""))
                assertTrue(docXml.contains("<w:pgMar "))
                assertTrue(docXml.contains("<w:cols w:num=\"2\""))
                assertTrue(docXml.contains("w:ascii=\"Merriweather\""))
                assertTrue(docXml.contains("<w:highlight w:val=\"yellow\"/>"))
                assertTrue(docXml.contains("<w:vertAlign w:val=\"superscript\"/>"))
                assertTrue(docXml.contains("<w:color w:val=\"DC2626\"/>"))
                assertTrue(docXml.contains("1. First action item"))
                assertTrue(docXml.contains("2. Second action item"))

                val hdrXml = zip.getInputStream(hdrEntry).bufferedReader().readText()
                val ftrXml = zip.getInputStream(ftrEntry).bufferedReader().readText()
                assertTrue(hdrXml.contains("Quarterly Review"))
                assertTrue(ftrXml.contains("Confidential"))
            }
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun wordFidelityCleansMojibakeMapsWingdingsAndRendersTextBoxModel() {
        val dirty = "Reading\u00C2\u00A0Material \uF0FC\u00C2\tDone"
        val cleanImport = OoxmlImportFidelity.cleanWordText(dirty)
        val cleanDesktop = WordDesktopEngine.sanitizeWordText(dirty)
        org.junit.Assert.assertFalse(cleanImport.contains('\u00C2'))
        org.junit.Assert.assertFalse(cleanDesktop.contains('\u00C2'))
        assertTrue(cleanImport.contains('✓'))
        assertTrue(cleanDesktop.contains('✓'))
        assertTrue(OoxmlImportFidelity.mapWordSymbolGlyph("F0B7") == "•")
        assertTrue(WordDesktopEngine.mapSymbolGlyph("F0FC", "Wingdings") == "✓")

        val doc = DocDocument(
            pageSetup = PageSetup(showPageBorder = true),
            blocks = listOf(
                DocBlock(type = DocBlockType.TEXT_BOX, text = "MS WORD\u00C2\u00A0BOX"),
                DocBlock(type = DocBlockType.IMAGE, text = "Chart Caption", imageUri = "content://media/chart_1.png"),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Bullet \uF0B7 Item")
            )
        )
        val rendered = WordDesktopEngine.renderModel(doc, darkPaper = false, singlePage = false)
        assertTrue(rendered.html.contains("MS WORD"))
        assertTrue(rendered.html.contains("doc-txbx"))
        assertTrue(rendered.html.contains("<img src=\"content://media/chart_1.png\""))
        assertTrue(!rendered.html.contains("\u00C2"))
        assertTrue(rendered.html.contains("Bullet • Item"))
    }

    @Test
    fun pptxRoundtripPreservesNumericOrderBackgroundAndColors() {
        val slides = (1..11).map { num ->
            shree.office.model.SlidePage(
                backgroundHex = if (num == 10) "#FFFFFF" else "#1E293B",
                elements = listOf(
                    shree.office.model.SlideElement(
                        kind = shree.office.model.SlideElementKind.TEXT,
                        text = "Slide $num Title",
                        textColorHex = if (num == 10) "#111827" else "#F8FAFC",
                        bold = true,
                        fontSizeSp = 24f
                    )
                )
            )
        }
        val deck = shree.office.model.SlideDeck(slides = slides)
        val tmp = File.createTempFile("shree_pptx_roundtrip_", ".pptx")
        try {
            OoxmlEngine.exportPptx(deck, tmp)
            val reimported = tmp.inputStream().use { OoxmlEngine.importPptx(it) }
            org.junit.Assert.assertEquals(11, reimported.slides.size)
            org.junit.Assert.assertEquals("Slide 2 Title", reimported.slides[1].elements.first().text)
            org.junit.Assert.assertEquals("Slide 10 Title", reimported.slides[9].elements.first().text)
            org.junit.Assert.assertEquals("#FFFFFF", reimported.slides[9].backgroundHex)
            org.junit.Assert.assertEquals("#111827", reimported.slides[9].elements.first().textColorHex)
            org.junit.Assert.assertEquals("#1E293B", reimported.slides[0].backgroundHex)
        } finally {
            tmp.delete()
        }
    }
}
