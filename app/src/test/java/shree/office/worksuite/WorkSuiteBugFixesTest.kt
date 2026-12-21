package shree.office.worksuite

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.CellValidation
import shree.office.model.ChartKind
import shree.office.model.ConditionalRule
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.InlineSpan
import shree.office.model.ShapeKind
import shree.office.model.SheetCell
import shree.office.model.SheetChart
import shree.office.model.SheetPageSetup
import shree.office.model.SheetWorkbook
import shree.office.model.SlideDeck
import shree.office.model.SlideElement
import shree.office.model.SlideElementKind
import shree.office.model.SlidePage
import shree.office.model.SlideTransition
import shree.office.model.SuiteRibbonConfig
import shree.office.model.WorkspaceRibbonMode
import shree.office.model.Worksheet
import shree.office.model.WorksheetFormControl
import shree.office.model.WorksheetShape

// JVM unit tests verifying WorkSuite data bridge round-trips, dynamic grid bounds, and rich-text span alignment
class WorkSuiteBugFixesTest {

    // Verifies that Worksheet metadata, rules, charts, validation, named ranges, protection, and cleared headers survive round-trip
    @Test
    fun sheetWorkbookRoundTripPreservesMetadataAndClearedHeaders() {
        val originalSheet = Worksheet(
            id = "sh_1",
            name = "Q4Budget",
            rowCount = 65,
            colCount = 24,
            isProtected = true,
            hiddenRows = setOf(4, 7),
            groupedRows = setOf(2, 3),
            collapsedGroups = true,
            slicerCols = listOf(1),
            filterCol = 0,
            filterQuery = "Travel",
            conditionalRules = listOf(
                ConditionalRule(id = "r1", colIndex = 1, operator = ">", threshold = "500.0")
            ),
            charts = listOf(
                SheetChart(
                    id = "ch_1",
                    title = "Spend",
                    kind = ChartKind.LINE,
                    labelCol = 0,
                    valueCol = 1,
                    startRow = 1,
                    endRow = 2
                )
            ),
            pageSetup = SheetPageSetup(headerText = "Draft Header", footerText = "Page 1"),
            cells = mapOf(
                "A1" to SheetCell("Category"),
                "B1" to SheetCell("Amount"),
                "A2" to SheetCell("Travel"),
                "B2" to SheetCell("750", validation = CellValidation(type = "LIST", allowedValues = listOf("750", "900"))),
                "T60" to SheetCell("FarCell")
            )
        )
        val originalWorkbook = SheetWorkbook(
            sheets = listOf(originalSheet),
            activeSheetIndex = 0,
            namedRanges = mapOf("TAX_RATE" to "B2")
        )

        // Convert to live WorkSuite DTO and simulate clearing header/footer + adding a comment
        val live = originalSheet.toWsSheetData(originalWorkbook.namedRanges)
        assertTrue(live.isProtected)
        assertEquals(mapOf("TAX_RATE" to "B2"), live.namedRanges)
        assertEquals(1, live.condRules.size)
        assertEquals(WsCondRuleType.HIGHLIGHT_GT, live.condRules.first().type)
        assertEquals(1, live.charts.size)
        assertEquals(WsChartType.LINE, live.charts.first().type)
        assertEquals("LIST", live.validations["B2"]?.type)
        assertEquals(setOf(4, 7), live.hiddenRows)
        assertEquals(setOf(2, 3), live.groupedRows)
        assertTrue(live.groupCollapsed)
        assertEquals(1, live.slicerColumn)
        assertEquals("Travel", live.filterQuery)

        // Clear header and footer explicitly to ensure blank strings override old values
        val edited = live.copy(headerText = "", footerText = "")
        val persistedWorkbook = originalWorkbook.updateFromWsSheets(listOf(edited), activeIdx = 0)
        val persistedSheet = persistedWorkbook.sheets.first()

        assertTrue(persistedSheet.isProtected)
        assertEquals(mapOf("TAX_RATE" to "B2"), persistedWorkbook.namedRanges)
        assertEquals(1, persistedSheet.conditionalRules.size)
        assertEquals(1, persistedSheet.charts.size)
        assertEquals(ChartKind.LINE, persistedSheet.charts.first().kind)
        assertEquals(listOf("750", "900"), persistedSheet.cells["B2"]?.validation?.allowedValues)
        assertEquals("", persistedSheet.pageSetup.headerText)
        assertEquals("", persistedSheet.pageSetup.footerText)
        assertTrue("Expected rowCount >= 64 for row 59 zero-based T60", persistedSheet.rowCount >= 64)
        assertTrue("Expected colCount >= 22 for column T", persistedSheet.colCount >= 22)
    }

    // Verifies dynamic effectiveRowCount and effectiveColCount expand beyond legacy 45x16 grid limits
    @Test
    fun wsSheetDataEffectiveBoundsExpandBeyondMinimum45x16() {
        val emptySheet = WsSheetData(id = "s0", name = "Empty")
        assertEquals(45, emptySheet.effectiveRowCount())
        assertEquals(16, emptySheet.effectiveColCount())

        // AA is column index 26, row 80 is zero-based index 79
        val wideTallSheet = WsSheetData(
            id = "s1",
            name = "Large",
            cells = mapOf("AA80" to "End")
        )
        assertTrue(wideTallSheet.effectiveRowCount() >= 84)
        assertTrue(wideTallSheet.effectiveColCount() >= 29)
    }

    // Verifies SlideDeck <-> WorkSuite slide conversion preserves geometry, shapes, pictures, charts, and transitions
    @Test
    fun slideDeckRoundTripPreservesElementsAndTransition() {
        val deck = SlideDeck(
            themeId = "obsidian_glass",
            slides = listOf(
                SlidePage(
                    id = "p1",
                    transition = SlideTransition.SLIDE,
                    elements = listOf(
                        SlideElement(
                            id = "t1",
                            kind = SlideElementKind.TEXT,
                            x = 0.12f,
                            y = 0.18f,
                            fontSizeSp = 28f,
                            bold = true,
                            text = "Quarterly Review"
                        ),
                        SlideElement(
                            id = "t2",
                            kind = SlideElementKind.TEXT,
                            y = 0.40f,
                            text = "Highlights"
                        ),
                        SlideElement(
                            id = "sh1",
                            kind = SlideElementKind.SHAPE,
                            shapeKind = ShapeKind.STAR,
                            x = 0.25f,
                            y = 0.55f,
                            text = "Target"
                        ),
                        SlideElement(
                            id = "img1",
                            kind = SlideElementKind.IMAGE,
                            imageUri = "content://media/slide_img.png"
                        ),
                        SlideElement(
                            id = "tbl1",
                            kind = SlideElementKind.TABLE,
                            tableRows = listOf(listOf("Item", "Cost"), listOf("Cloud", "120"))
                        ),
                        SlideElement(
                            id = "cht1",
                            kind = SlideElementKind.CHART,
                            chartKind = ChartKind.PIE,
                            chartLabels = listOf("A", "B"),
                            chartValues = listOf(40.0, 60.0)
                        )
                    )
                )
            )
        )

        val wsSlides = deck.toWsSlides()
        assertEquals(1, wsSlides.size)
        val first = wsSlides.first()
        assertEquals("Quarterly Review", first.title)
        assertEquals("Highlights", first.subtitle)
        assertEquals(listOf("Target"), first.shapes)
        assertEquals("content://media/slide_img.png", first.pictureUri)
        assertEquals(WsSlideTransition.SLIDE, first.transition)

        // Update transition and title through WorkSuite and persist back to SlideDeck
        val edited = wsSlides.map { it.copy(title = "Updated Review", transition = WsSlideTransition.NONE) }
        val updatedDeck = deck.withUpdatedWsSlides(edited, activeIdx = 0)
        val updatedPage = updatedDeck.slides.first()

        assertEquals(SlideTransition.NONE, updatedPage.transition)
        val updatedTitle = updatedPage.elements.first { it.kind == SlideElementKind.TEXT }
        assertEquals("Updated Review", updatedTitle.text)
        assertEquals(28f, updatedTitle.fontSizeSp)
        assertEquals(0.12f, updatedTitle.x)
        val updatedShape = updatedPage.elements.first { it.kind == SlideElementKind.SHAPE }
        assertEquals(ShapeKind.STAR, updatedShape.shapeKind)
        assertEquals(0.25f, updatedShape.x)
        assertTrue(updatedPage.elements.any { it.kind == SlideElementKind.CHART })
        assertEquals(
            "content://media/slide_img.png",
            updatedPage.elements.firstOrNull { it.kind == SlideElementKind.IMAGE }?.imageUri
        )
        assertNull(updatedPage.elements.firstOrNull { it.kind == SlideElementKind.TEXT }?.imageUri)
    }

    // Verifies InlineSpan offsets stay aligned when tabs are expanded to 4 spaces and **bold** markers are stripped
    @Test
    fun buildStyledBlockAnnotatedStringKeepsInlineSpansAlignedAcrossTabsAndMarkers() {
        // raw0: "\tHello **world** tail" (length 21); "tail" sits at indices 17..21
        val block = DocBlock(
            type = DocBlockType.PARAGRAPH,
            text = "\tHello **world** tail",
            inlineSpans = listOf(
                InlineSpan(start = 17, end = 21, italic = true)
            )
        )

        val rendered = buildStyledBlockAnnotatedString(
            block = block,
            baseColor = Color.Black,
            defaultFont = FontFamily.SansSerif,
            showFormattingMarks = false
        )

        // "\t" -> 4 spaces, "**world**" -> "world", so rendered text is "    Hello world tail"
        assertEquals("    Hello world tail", rendered.text)

        val boldRange = rendered.spanStyles.firstOrNull { it.item.fontWeight == FontWeight.Bold }
        assertEquals("world", rendered.text.substring(boldRange!!.start, boldRange.end))

        val italicRange = rendered.spanStyles.firstOrNull { it.item.fontStyle == FontStyle.Italic }
        assertEquals("tail", rendered.text.substring(italicRange!!.start, italicRange.end))
    }

    // Verifies formatting-mark mode expands tabs and appends pilcrow while keeping InlineSpan aligned
    @Test
    fun buildStyledBlockAnnotatedStringKeepsInlineSpansAlignedInFormattingMarkMode() {
        val block = DocBlock(
            type = DocBlockType.PARAGRAPH,
            text = "\tHi",
            inlineSpans = listOf(InlineSpan(start = 1, end = 3, bold = true))
        )

        val rendered = buildStyledBlockAnnotatedString(
            block = block,
            baseColor = Color.Black,
            defaultFont = FontFamily.SansSerif,
            showFormattingMarks = true
        )

        assertEquals("→   Hi¶", rendered.text)
        assertFalse(rendered.spanStyles.isEmpty())
        val boldRange = rendered.spanStyles.first { it.item.fontWeight == FontWeight.Bold }
        assertEquals("Hi", rendered.text.substring(boldRange.start, boldRange.end))
    }

    // Verifies extended Worksheet items, SlideDeck ink strokes, AutoFilter header detection, and Word ribbon filtering
    @Test
    fun extendedPersistenceAutoFilterHeaderAndWriterRibbonFilteringWork() {
        val sheetWithExtended = Worksheet(
            id = "sh_ext",
            name = "Extended",
            filterHeaderRow = 2,
            filterCol = 1,
            checkboxes = setOf("A4"),
            links = mapOf("B4" to "https://example.org"),
            shapes = listOf(WorksheetShape(id = "s1", kind = "RECT", label = "Box")),
            textBoxes = listOf("Callout"),
            formControls = listOf(WorksheetFormControl(id = "fc1", kind = "SLIDER", targetCell = "C4")),
            pictureUris = listOf("content://img/1.png"),
            cells = mapOf(
                "A2" to SheetCell("Banner Title"),
                "A3" to SheetCell("Sl No"),
                "B3" to SheetCell("Mandal"),
                "C3" to SheetCell("Village"),
                "A4" to SheetCell("1")
            )
        )
        val wsSheet = sheetWithExtended.toWsSheetData()
        assertEquals(2, wsSheet.filterHeaderRow)
        assertEquals(setOf("A4"), wsSheet.checkboxes)
        assertEquals(mapOf("B4" to "https://example.org"), wsSheet.links)
        assertEquals(1, wsSheet.shapes.size)
        assertEquals(listOf("Callout"), wsSheet.textBoxes)
        assertEquals(1, wsSheet.formControls.size)
        assertEquals(listOf("content://img/1.png"), wsSheet.pictureUris)

        // Banner row 0/1 above 3-column header at row 2 should detect header row 2
        assertEquals(2, wsSheet.detectBestFilterHeaderRow(selectedRow = 0))

        val wbRoundTrip = SheetWorkbook(sheets = listOf(sheetWithExtended)).updateFromWsSheets(listOf(wsSheet), 0)
        val recovered = wbRoundTrip.sheets.first()
        assertEquals(2, recovered.filterHeaderRow)
        assertEquals(setOf("A4"), recovered.checkboxes)
        assertEquals(1, recovered.shapes.size)
        assertEquals(1, recovered.formControls.size)

        // Slide ink round-trip
        val baseDeck = SlideDeck(slides = listOf(SlidePage(id = "p1")))
        val strokes = listOf(
            WsInkStroke(
                color = Color.Red,
                widthPx = 3f,
                isHighlighter = false,
                points = listOf(androidx.compose.ui.geometry.Offset(0.1f, 0.2f), androidx.compose.ui.geometry.Offset(0.4f, 0.5f)),
                pageIndex = 0
            )
        )
        val deckWithInk = baseDeck.withUpdatedWsInkStrokes(strokes)
        val extracted = deckWithInk.extractWsInkStrokes()
        assertEquals(1, extracted.size)
        assertEquals(Color.Red, extracted.first().color)
        assertEquals(2, extracted.first().points.size)

        // Word Essential profile hides Design / References vs Pro profile
        val essentialTabs = wsWriterVisibleTabs(SuiteRibbonConfig(mode = WorkspaceRibbonMode.ESSENTIAL))
        val proTabs = wsWriterVisibleTabs(SuiteRibbonConfig(mode = WorkspaceRibbonMode.PRO))
        assertTrue(WsWriterRibbonTab.HOME in essentialTabs)
        assertFalse(WsWriterRibbonTab.REFERENCES in essentialTabs)
        assertTrue(WsWriterRibbonTab.REFERENCES in proTabs)
    }
}
