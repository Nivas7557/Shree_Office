package shree.office.engine

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.data.OfficeTemplates
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.model.SheetCell
import shree.office.model.SlideDeck
import shree.office.model.SlideElement
import shree.office.model.SlideElementKind
import shree.office.model.SlidePage
import shree.office.model.TabSleepMode
import shree.office.model.Worksheet
import shree.office.navigation.AppRoute
import shree.office.viewmodel.HomeNavTab
import shree.office.viewmodel.RibbonLayoutMode
import shree.office.officesuite.WsBackstageSection

class AiCopilotEngineAndRoutesTest {

    @Test
    fun appRoutesSerializeAndDeserializeCleanly() {
        // Verify serialization round-trips for all singleton top-level navigation routes.
        val homeJson = Json.encodeToString<AppRoute>(AppRoute.Home)
        val toolsJson = Json.encodeToString<AppRoute>(AppRoute.Tools)
        val editorJson = Json.encodeToString<AppRoute>(AppRoute.Editor)

        assertEquals(AppRoute.Home, Json.decodeFromString<AppRoute>(homeJson))
        assertEquals(AppRoute.Tools, Json.decodeFromString<AppRoute>(toolsJson))
        assertEquals(AppRoute.Editor, Json.decodeFromString<AppRoute>(editorJson))
    }

    @Test
    fun suiteProfilesSleepModesBackstageAndStarterGuidesAreConfigured() {
        // Verify Essentials, Advanced, Custom suite profiles
        assertEquals(listOf(RibbonLayoutMode.ESSENTIAL, RibbonLayoutMode.ADVANCED, RibbonLayoutMode.CUSTOM), RibbonLayoutMode.entries)
        assertEquals(RibbonLayoutMode.ADVANCED, RibbonLayoutMode.fromId("ADVANCED"))

        // Verify HomeNavTab contains streamlined Home and Tools tabs (AI lives in Tools tab & workspace FAB)
        assertEquals(listOf(HomeNavTab.HOME, HomeNavTab.TOOLS), HomeNavTab.entries)

        // Verify TabSleepMode and OpenTab.isSleeping default/copy
        assertEquals(listOf(TabSleepMode.OFF, TabSleepMode.SMART, TabSleepMode.LOW_RAM), TabSleepMode.entries)
        val tab = OpenTab(
            fileEntry = FileEntry(
                path = "/tmp/guide.omnidoc",
                name = "guide.omnidoc",
                title = "Guide",
                relativeFolder = "",
                isFolder = false,
                type = OfficeFileType.DOC
            ),
            type = OfficeFileType.DOC,
            isSleeping = true
        )
        assertTrue(tab.isSleeping)

        // Verify left-side File overlay includes Recent, New, Open, Save, Save As, Print Preview, Share, Info, Close
        val sections = WsBackstageSection.entries.toSet()
        assertTrue(
            sections.containsAll(
                listOf(
                    WsBackstageSection.RECENT,
                    WsBackstageSection.NEW,
                    WsBackstageSection.OPEN,
                    WsBackstageSection.SAVE,
                    WsBackstageSection.SAVE_AS,
                    WsBackstageSection.PRINT_PREVIEW,
                    WsBackstageSection.SHARE,
                    WsBackstageSection.INFO,
                    WsBackstageSection.CLOSE
                )
            )
        )

        // Verify multi-page starter guides and fresh desktop templates exist for all 4 document types
        assertTrue(OfficeTemplates.createDoc("doc_welcome_guide").blocks.size >= 4)
        assertTrue(OfficeTemplates.createDoc("doc_exec_brief").blocks.size >= 4)
        assertTrue(OfficeTemplates.createDoc("pdf_welcome_guide").blocks.size >= 4)
        assertTrue(OfficeTemplates.createSheet("xl_project_tracker").sheets.size >= 2)
        assertTrue(OfficeTemplates.createSlideDeck("ppt_strategy_deck").slides.size >= 2)
        assertTrue(OfficeTemplates.CATALOG.any { it.id == "doc_welcome_guide" })
        assertTrue(OfficeTemplates.CATALOG.any { it.id == "xl_project_tracker" })
        assertTrue(OfficeTemplates.CATALOG.any { it.id == "ppt_strategy_deck" })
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

    @Test
    fun excelCopilotHandlesBannerHeaderRowsAndLiteralTextFilter() {
        val sheet = Worksheet(
            name = "WaterTroughs",
            rowCount = 12,
            colCount = 4,
            cells = mapOf(
                "A2" to SheetCell("Statement showing Water Troughs Details"),
                "A3" to SheetCell("Sl No"),
                "B3" to SheetCell("Mandal"),
                "C3" to SheetCell("Village"),
                "A4" to SheetCell("1"),
                "B4" to SheetCell("BHOGAPURAM"),
                "C4" to SheetCell("POLIPALLI"),
                "A5" to SheetCell("2"),
                "B5" to SheetCell("PUSAPATIREGA"),
                "C5" to SheetCell("KAVULAVADA")
            )
        )
        val eval = mapOf(
            "A2" to EvalValue.Str("Statement showing Water Troughs Details"),
            "A3" to EvalValue.Str("Sl No"),
            "B3" to EvalValue.Str("Mandal"),
            "C3" to EvalValue.Str("Village"),
            "A4" to EvalValue.Num(1.0),
            "B4" to EvalValue.Str("BHOGAPURAM"),
            "C4" to EvalValue.Str("POLIPALLI"),
            "A5" to EvalValue.Num(2.0),
            "B5" to EvalValue.Str("PUSAPATIREGA"),
            "C5" to EvalValue.Str("KAVULAVADA")
        )

        val filterReply = AiCopilotEngine.generateZeroRamExcelReply("filter bhogapuram", sheet, eval, "D4")
        assertNotNull(filterReply.suggestedFormula)
        assertTrue("Expected ISNUMBER(SEARCH(...)) FILTER formula: ${filterReply.suggestedFormula}", filterReply.suggestedFormula!!.contains("=FILTER("))
        assertTrue("Expected SEARCH(\"bhogapuram\", ...) case-insensitive match: ${filterReply.suggestedFormula}", filterReply.suggestedFormula!!.contains("bhogapuram", ignoreCase = true))
        assertTrue("Expected honest Zero-RAM Rule Engine label: ${filterReply.sourceTierLabel}", filterReply.sourceTierLabel.contains("Zero-RAM"))
    }

    @Test
    fun directAiActionsParsedCorrectlyForSheetsAndDocs() {
        val sheet = Worksheet(
            name = "TestSheet",
            rowCount = 10,
            colCount = 4,
            cells = mapOf(
                "A1" to SheetCell("Item"),
                "B1" to SheetCell("Qty"),
                "A2" to SheetCell("Apples"),
                "B2" to SheetCell("10")
            )
        )
        val eval = mapOf("A1" to EvalValue.Str("Item"), "B1" to EvalValue.Str("Qty"), "A2" to EvalValue.Str("Apples"), "B2" to EvalValue.Num(10.0))

        // 1. Filter at 3rd row (Telugu / Tanglish)
        val filterReply = AiCopilotEngine.generateZeroRamExcelReply("3rd row lo filter pettu", sheet, eval, "A1")
        val filterAction = filterReply.suggestedAction as? AiSheetAction.ApplyFilter
        assertNotNull("Expected ApplyFilter action", filterAction)
        assertEquals(2, filterAction!!.headerRow)

        // 2. Add 3 rows
        val addRowsReply = AiCopilotEngine.generateZeroRamExcelReply("add 3 rows", sheet, eval, "A1")
        val rowsAction = addRowsReply.suggestedAction as? AiSheetAction.InsertRows
        assertNotNull("Expected InsertRows action", rowsAction)
        assertEquals(3, rowsAction!!.count)

        // 3. Sort column B
        val sortReply = AiCopilotEngine.generateZeroRamExcelReply("sort column B desc", sheet, eval, "A1")
        val sortAction = sortReply.suggestedAction as? AiSheetAction.SortColumn
        assertNotNull("Expected SortColumn action", sortAction)
        assertEquals(1, sortAction!!.colIndex)
        assertEquals(false, sortAction.ascending)

        // 4. AutoFit
        val autoFitReply = AiCopilotEngine.generateZeroRamExcelReply("autofit", sheet, eval, "A1")
        val autoFitAction = autoFitReply.suggestedAction as? AiSheetAction.AutoFit
        assertNotNull("Expected AutoFit action", autoFitAction)

        // 5. Docs Insert Table
        val tableReply = AiCopilotEngine.generateZeroRamDocsReply("insert 4x3 table", "My Doc")
        val tableAction = tableReply.suggestedDocAction as? AiDocAction.InsertTable
        assertNotNull("Expected InsertTable action", tableAction)
        assertEquals(4, tableAction!!.rows)
        assertEquals(3, tableAction.cols)

        // 6. Docs Page Break
        val breakReply = AiCopilotEngine.generateZeroRamDocsReply("page break add cheyyi", "My Doc")
        val breakAction = breakReply.suggestedDocAction as? AiDocAction.InsertPageBreak
        assertNotNull("Expected InsertPageBreak action", breakAction)

        // 7. Verify decorative keyboard texture detection
        val textureSample = "qwertyuiopasdfghjklzxcvbnmqwertyuiopasdfghjklzxcvbnmqwertyuiopasdfghjkl"
        assertTrue(OoxmlImportFidelity.isDecorativeTextureText(textureSample))
        assertTrue(!OoxmlImportFidelity.isDecorativeTextureText("This is a clean paragraph about quarterly performance."))
    }

    @Test
    fun hybridRoutingEnforcesOfflineFirstAndComplexityHeuristic() {
        val offlineCfg = AiConfig(
            executionMode = AiExecutionMode.OFFLINE_FIRST,
            activeTier = AiTier.CUSTOM_API,
            preset = CustomApiPreset.GEMINI,
            apiKey = "test-key"
        )
        val hybridCfg = offlineCfg.copy(executionMode = AiExecutionMode.HYBRID_AUTO)
        val hybridNoKey = hybridCfg.copy(apiKey = "")
        val cloudCfg = offlineCfg.copy(executionMode = AiExecutionMode.CLOUD_FIRST)

        // Default config prioritizes offline mode and AUTO backend
        val defaults = AiConfig()
        assertEquals(AiExecutionMode.OFFLINE_FIRST, defaults.executionMode)
        assertEquals(AiBackend.AUTO, defaults.executionBackend)
        assertTrue(defaults.autoUnloadIdle)

        // OFFLINE_FIRST never routes to cloud regardless of connectivity or API key
        assertTrue(!AiCopilotEngine.shouldRouteToCloud(offlineCfg, "Summarize this executive report", isConnected = true))
        assertTrue(!AiCopilotEngine.shouldRouteToCloud(offlineCfg, "add 3 rows", isConnected = true))

        // HYBRID_AUTO routes simple ops locally and complex/Telugu/nested formula queries to cloud
        assertTrue(!AiCopilotEngine.isComplexPrompt("add 3 rows"))
        assertTrue(!AiCopilotEngine.isComplexPrompt("total Amount"))
        assertTrue(!AiCopilotEngine.isComplexPrompt("autofit"))
        assertTrue(AiCopilotEngine.isComplexPrompt("Summarize this quarterly report"))
        assertTrue(AiCopilotEngine.isComplexPrompt("Write SUMIFS with VLOOKUP formula"))
        assertTrue(AiCopilotEngine.isComplexPrompt("ఈ షీట్ లోని డేటాను విశ్లేషించు"))

        assertTrue(!AiCopilotEngine.shouldRouteToCloud(hybridCfg, "add 3 rows", isConnected = true))
        assertTrue(AiCopilotEngine.shouldRouteToCloud(hybridCfg, "Summarize this quarterly report", isConnected = true))
        assertTrue(!AiCopilotEngine.shouldRouteToCloud(hybridCfg, "Summarize this quarterly report", isConnected = false))
        assertTrue(!AiCopilotEngine.shouldRouteToCloud(hybridNoKey, "Summarize this quarterly report", isConnected = true))

        // CLOUD_FIRST uses cloud when online & configured, falls back offline when disconnected
        assertTrue(AiCopilotEngine.shouldRouteToCloud(cloudCfg, "add 3 rows", isConnected = true))
        assertTrue(!AiCopilotEngine.shouldRouteToCloud(cloudCfg, "add 3 rows", isConnected = false))
    }

    @Test
    fun overlayTransparencyAndContrastWorkAcross10To90Range() {
        assertEquals(0.90f, shree.office.ui.components.overlaySurfaceAlpha(10), 0.001f)
        assertEquals(0.50f, shree.office.ui.components.overlaySurfaceAlpha(50), 0.001f)
        assertEquals(0.10f, shree.office.ui.components.overlaySurfaceAlpha(90), 0.001f)
        assertEquals(0.90f, shree.office.ui.components.overlaySurfaceAlpha(0), 0.001f)
        assertEquals(0.10f, shree.office.ui.components.overlaySurfaceAlpha(100), 0.001f)

        val shadowAtHigh = shree.office.ui.components.overlayTextShadow(isDark = true, transparencyPct = 85, highContrast = true)
        assertNotNull(shadowAtHigh)
        val shadowDisabled = shree.office.ui.components.overlayTextShadow(isDark = true, transparencyPct = 85, highContrast = false)
        assertEquals(null, shadowDisabled)
    }

    @Test
    fun headerColorBackgroundIntentResolvesToStyleRowAndAllPresetsHaveModels() {
        // Verify all 6 custom API presets expose non-empty curated working model options
        CustomApiPreset.entries.forEach { preset ->
            assertTrue("Expected curated models for ${preset.name}", preset.recommendedModels.isNotEmpty())
            assertTrue(preset.recommendedModels.any { it.id == preset.defaultModel })
        }

        // Verify banner on Row 2 + table headers on Row 3 ("Sl .", "Name of the Mandal", "Name of the RSK")
        val sheet = Worksheet(
            name = "WaterTroughs",
            rowCount = 12,
            colCount = 4,
            cells = mapOf(
                "A2" to SheetCell("Statement showing requirement of New water trough"),
                "A3" to SheetCell("Sl ."),
                "B3" to SheetCell("Name of the Mandal"),
                "C3" to SheetCell("Name of the RSK"),
                "A4" to SheetCell("1"),
                "B4" to SheetCell("BHOGAPURAM"),
                "C4" to SheetCell("GUDIVADA")
            )
        )
        val eval = mapOf(
            "A2" to EvalValue.Str("Statement showing requirement of New water trough"),
            "A3" to EvalValue.Str("Sl ."),
            "B3" to EvalValue.Str("Name of the Mandal"),
            "C3" to EvalValue.Str("Name of the RSK"),
            "A4" to EvalValue.Num(1.0),
            "B4" to EvalValue.Str("BHOGAPURAM"),
            "C4" to EvalValue.Str("GUDIVADA")
        )

        // Ensure Telugu/Tanglish header color prompt maps to StyleRow (Row 3 / index 2) rather than InsertRows
        val styleReply = AiCopilotEngine.generateZeroRamExcelReply(
            "header row main item titles unna దానికి appropriate color background పెట్టు",
            sheet,
            eval,
            "C10"
        )
        val styleAction = styleReply.suggestedAction as? AiSheetAction.StyleRow
        assertNotNull("Expected StyleRow instead of ${styleReply.suggestedAction}", styleAction)
        assertEquals(2, styleAction!!.rowIndex)
        assertEquals(0, styleAction.colStart)
        assertEquals(2, styleAction.colEnd)
        assertTrue(styleAction.bold)
    }
}
