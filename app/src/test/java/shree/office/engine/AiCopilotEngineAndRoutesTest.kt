package shree.office.engine

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.SheetCell
import shree.office.model.SlideDeck
import shree.office.model.SlideElement
import shree.office.model.SlideElementKind
import shree.office.model.SlidePage
import shree.office.model.Worksheet
import shree.office.navigation.AppRoute

class AiCopilotEngineAndRoutesTest {

    @Test
    fun appRoutesSerializeAndDeserializeCleanly() {
        val homeJson = Json.encodeToString<AppRoute>(AppRoute.Home)
        val toolsJson = Json.encodeToString<AppRoute>(AppRoute.Tools)
        val editorJson = Json.encodeToString<AppRoute>(AppRoute.Editor(tabId = "tab_42"))

        assertEquals(AppRoute.Home, Json.decodeFromString<AppRoute>(homeJson))
        assertEquals(AppRoute.Tools, Json.decodeFromString<AppRoute>(toolsJson))
        assertEquals(AppRoute.Editor("tab_42"), Json.decodeFromString<AppRoute>(editorJson))
    }

    @Test
    fun docsCopilotAnswersQuestionsFromDocumentContext() {
        val doc = """
            Quarterly Budget Plan
            The engineering budget for Q3 is Rs 14,50,000 allocated across cloud infrastructure and mobile testing.
            Marketing will launch the regional campaign on 18 October with Priya Nair leading partner outreach.
            Final vendor invoices must be approved by Finance before 25 October.
        """.trimIndent()

        val qaReply = AiCopilotEngine.generateZeroRamDocsReply("Who leads the regional campaign and when?", doc)
        assertTrue("Expected Priya Nair in context reply: ${qaReply.text}", qaReply.text.contains("Priya Nair"))
        assertTrue("Expected 18 October in context reply: ${qaReply.text}", qaReply.text.contains("18 October"))

        val actionReply = AiCopilotEngine.generateZeroRamDocsReply("Extract action items and deadlines", doc)
        assertTrue("Expected action items extracted: ${actionReply.text}", actionReply.text.contains("25 October"))

        val proofReply = AiCopilotEngine.generateZeroRamDocsReply("Fix grammar", "teh team will recieve seperate reports.")
        assertTrue("Expected fixed typos: ${proofReply.text}", proofReply.text.contains("The team will receive separate reports."))
    }

    @Test
    fun excelCopilotUsesActualSheetSchemaAndColumnHeaders() {
        val sheet = Worksheet(
            name = "Expenses",
            rowCount = 10,
            colCount = 5,
            cells = mapOf(
                "A1" to SheetCell("Item"),
                "B1" to SheetCell("Amount"),
                "A2" to SheetCell("Travel"),
                "B2" to SheetCell("1200"),
                "A3" to SheetCell("Supplies"),
                "B3" to SheetCell("3400"),
                "A4" to SheetCell("Catering"),
                "B4" to SheetCell("2400")
            )
        )
        val eval = mapOf(
            "A1" to EvalValue.Str("Item"),
            "B1" to EvalValue.Str("Amount"),
            "A2" to EvalValue.Str("Travel"),
            "B2" to EvalValue.Num(1200.0),
            "A3" to EvalValue.Str("Supplies"),
            "B3" to EvalValue.Num(3400.0),
            "A4" to EvalValue.Str("Catering"),
            "B4" to EvalValue.Num(2400.0)
        )

        val sumReply = AiCopilotEngine.generateZeroRamExcelReply("total Amount", sheet, eval, "D5")
        assertEquals("=SUM(B2:B4)", sumReply.suggestedFormula)
        assertTrue(sumReply.text.contains("7000"))

        val insightReply = AiCopilotEngine.generateZeroRamExcelReply("analyze sheet", sheet, eval, "D5")
        assertTrue(insightReply.text.contains("Amount"))
        assertTrue(insightReply.text.contains("3400"))
    }

    @Test
    fun slidesCopilotGeneratesNotesAndNewSlides() {
        val deck = SlideDeck(
            slides = listOf(
                SlidePage(
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, text = "Q4 Product Roadmap"),
                        SlideElement(kind = SlideElementKind.TEXT, text = "• Launch offline sync\n• Cut cold start by 30%")
                    )
                )
            )
        )

        val notesReply = AiCopilotEngine.generateZeroRamSlidesReply("Generate speaker notes", deck, 0)
        assertNotNull(notesReply.suggestedNotes)
        assertTrue(notesReply.text.contains("Q4 Product Roadmap"))

        val slideReply = AiCopilotEngine.generateZeroRamSlidesReply("Create slide on AI Security", deck, 0)
        assertNotNull(slideReply.suggestedSlide)
        assertTrue(slideReply.suggestedSlide!!.elements.any { it.text.contains("AI Security", ignoreCase = true) })
    }
}
