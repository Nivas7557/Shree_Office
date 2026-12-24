package shree.office.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.DocBlock
import shree.office.model.DocDocument
import shree.office.model.PageSetup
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
import java.util.zip.ZipInputStream

// Unit tests covering DOCX watermark VML/titlePg/pgBorders, XLSX print metadata,
// PPTX speaker notes round-trip, and LegacyOle2Reader safety guards.
class DesktopParityAndOoxmlTest {

    private fun readZipEntries(bytes: ByteArray): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    out[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                }
                entry = zis.nextEntry
            }
        }
        return out
    }

    @Test
    fun exportDocx_emitsWatermarkVmlTitlePgAndPageBorders() {
        val doc = DocDocument(
            blocks = listOf(DocBlock(text = "Quarterly Board Memo")),
            pageSetup = PageSetup(
                headerText = "",
                watermarkText = "CONFIDENTIAL",
                showPageBorder = true,
                differentFirstPage = true,
                firstPageHeaderText = "Cover Header",
                firstPageFooterText = "Cover Footer"
            )
        )
        val baos = ByteArrayOutputStream()
        OoxmlEngine.exportDocx(doc, baos)
        val entries = readZipEntries(baos.toByteArray())

        assertTrue("header1.xml must be emitted for watermark even when headerText is blank", entries.containsKey("word/header1.xml"))
        assertTrue(entries["word/header1.xml"].orEmpty().contains("PowerPlusWaterMarkObject1"))
        assertTrue(entries["word/header1.xml"].orEmpty().contains("CONFIDENTIAL"))
        assertTrue(entries.containsKey("word/header2.xml"))
        assertTrue(entries["word/header2.xml"].orEmpty().contains("Cover Header"))
        assertTrue(entries.containsKey("word/footer2.xml"))
        assertTrue(entries["word/footer2.xml"].orEmpty().contains("Cover Footer"))
        val docXml = entries["word/document.xml"].orEmpty()
        assertTrue(docXml.contains("<w:titlePg/>"))
        assertTrue(docXml.contains("<w:pgBorders"))
    }

    @Test
    fun exportXlsx_emitsPrintAreaPrintTitlesBreaksAndHeaderFooter() {
        val wb = SheetWorkbook(
            sheets = listOf(
                Worksheet(
                    name = "Sales",
                    cells = mapOf("A1" to SheetCell(rawValue = "Item"), "B1" to SheetCell(rawValue = "Qty")),
                    pageSetup = SheetPageSetup(
                        printArea = "A1:B20",
                        repeatHeaderRow = true,
                        repeatHeaderCol = true,
                        manualRowBreaks = setOf(10, 25),
                        manualColBreaks = setOf(4),
                        headerText = "Sales Report",
                        footerText = "Internal Use"
                    )
                )
            )
        )
        val tmp = File.createTempFile("shree_print_meta", ".xlsx")
        try {
            OoxmlEngine.exportXlsx(wb, tmp)
            val entries = readZipEntries(tmp.readBytes())
            val wbXml = entries["xl/workbook.xml"].orEmpty()
            val sheetXml = entries["xl/worksheets/sheet1.xml"].orEmpty()

            assertTrue(wbXml.contains("_xlnm.Print_Area"))
            assertTrue(wbXml.contains("A1:B20"))
            assertTrue(wbXml.contains("_xlnm.Print_Titles"))
            assertTrue(sheetXml.contains("<headerFooter>"))
            assertTrue(sheetXml.contains("Sales Report"))
            assertTrue(sheetXml.contains("Internal Use"))
            assertTrue(sheetXml.contains("<rowBreaks"))
            assertTrue(sheetXml.contains("<colBreaks"))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun pptx_roundTripsSpeakerNotesAndHiddenFlag() {
        val deck = SlideDeck(
            aspectRatio = SlideAspectRatio.STD_4_3,
            slides = listOf(
                SlidePage(
                    isHidden = true,
                    speakerNotes = "Remember to emphasize Q4 growth.\nPause for questions.",
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, text = "Executive Summary")
                    )
                )
            )
        )
        val tmp = File.createTempFile("shree_notes_test", ".pptx")
        try {
            OoxmlEngine.exportPptx(deck, tmp)
            val rawBytes = tmp.readBytes()
            val entries = readZipEntries(rawBytes)
            assertTrue(entries.containsKey("ppt/notesSlides/notesSlide1.xml"))
            assertTrue(entries["ppt/slides/slide1.xml"].orEmpty().contains("""show="0""""))
            assertTrue(entries["[Content_Types].xml"].orEmpty().contains("notesSlide1.xml"))

            val imported = OoxmlEngine.importPptx(ByteArrayInputStream(rawBytes))
            assertEquals(1, imported.slides.size)
            assertEquals("Remember to emphasize Q4 growth.\nPause for questions.", imported.slides[0].speakerNotes)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun legacyOle2Reader_detectsMagicAndFailsSafelyOnTruncatedBytes() {
        val oleMagic = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A.toByte(), 0xE1.toByte()
        )
        assertTrue(LegacyOle2Reader.isOle2(oleMagic))
        assertFalse(LegacyOle2Reader.isOle2("PK\u0003\u0004".toByteArray()))

        // Truncated OLE2 buffers must return safe fallback documents without throwing
        val doc = LegacyOle2Reader.parseDoc(oleMagic, "broken.doc")
        assertTrue(doc.blocks.isNotEmpty())
        val wb = LegacyOle2Reader.parseXls(oleMagic, "broken.xls")
        assertTrue(wb.sheets.isNotEmpty())
        val deck = LegacyOle2Reader.parsePpt(oleMagic, "broken.ppt", "Broken Deck")
        assertTrue(deck.slides.isNotEmpty())
    }
}
