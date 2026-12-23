package shree.office.officesuite

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

// JVM unit tests verifying OfficeSuite data bridge round-trips, dynamic grid bounds, and rich-text span alignment
class OfficeSuiteBugFixesTest {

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

        // Convert to live OfficeSuite DTO and simulate clearing header/footer + adding a comment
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

    // Verifies SlideDeck <-> OfficeSuite slide conversion preserves geometry, shapes, pictures, charts, and transitions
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

        // Update transition and title through OfficeSuite and persist back to SlideDeck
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

    // Verifies rectangular multi-cell WsCellRange helpers, clear format only, mergeCellRange, and math stats
    @Test
    fun cellRangeSelectionFormatClearingMergeAndStatsWork() {
        val reversed = WsCellRange(startRow = 4, startCol = 3, endRow = 1, endCol = 1)
        val norm = reversed.normalized()
        assertEquals(1, norm.startRow)
        assertEquals(1, norm.startCol)
        assertEquals(4, norm.endRow)
        assertEquals(3, norm.endCol)
        assertEquals(4, norm.rowCount)
        assertEquals(3, norm.colCount)
        assertEquals("B2:D5", reversed.formatRef())
        assertTrue(reversed.contains(2, 2))
        assertFalse(reversed.contains(0, 1))

        val sheet = WsSheetData(
            id = "rng_1",
            name = "RangeTest",
            cells = mapOf(
                "A1" to "KeepVal",
                "B2" to "10",
                "C2" to "20",
                "B3" to "30",
                "C3" to "40",
                "D4" to "99"
            ),
            styles = mapOf(
                "A1" to WsCellStyle(bold = true),
                "B2" to WsCellStyle(bold = true, fillColor = Color.Yellow),
                "C2" to WsCellStyle(italic = true),
                "D4" to WsCellStyle(bold = true)
            )
        )

        val stats = sheet.computeRangeMathStats(
            selectedRowRange = null,
            selectedColRange = null,
            selectAll = false,
            evaluated = emptyMap(),
            selectedCellRange = WsCellRange(1, 1, 2, 2)
        )
        assertEquals(4, stats?.count)
        assertEquals(4, stats?.numericCount)
        assertEquals(100.0, stats?.sum ?: 0.0, 0.001)
        assertEquals(25.0, stats?.avg ?: 0.0, 0.001)
        assertEquals(10.0, stats?.min ?: 0.0, 0.001)
        assertEquals(40.0, stats?.max ?: 0.0, 0.001)

        // Clear Format Only preserves values while stripping styles inside the target scope
        val clearedRangeFmt = sheet.clearCellRangeFormat(WsCellRange(1, 1, 2, 2))
        assertEquals("10", clearedRangeFmt.cells["B2"])
        assertNull(clearedRangeFmt.styles["B2"])
        assertNull(clearedRangeFmt.styles["C2"])
        assertTrue(clearedRangeFmt.styles["A1"]?.bold == true)

        val clearedRowFmt = sheet.clearRowFormat(0)
        assertEquals("KeepVal", clearedRowFmt.cells["A1"])
        assertNull(clearedRowFmt.styles["A1"])
        assertTrue(clearedRowFmt.styles["B2"]?.bold == true)

        val clearedColFmt = sheet.clearColFormat(1)
        assertEquals("10", clearedColFmt.cells["B2"])
        assertNull(clearedColFmt.styles["B2"])
        assertTrue(clearedColFmt.styles["C2"]?.italic == true)

        // Clear Cell Range strips cell values inside B2:C3 only
        val clearedCells = sheet.clearCellRange(WsCellRange(1, 1, 2, 2))
        assertNull(clearedCells.cells["B2"])
        assertNull(clearedCells.cells["C3"])
        assertEquals("KeepVal", clearedCells.cells["A1"])
        assertEquals("99", clearedCells.cells["D4"])

        // Merge rectangular range B2:C3 centers B2 and registers merged region
        val merged = sheet.mergeCellRange(WsCellRange(1, 1, 2, 2), centerAlign = true)
        assertEquals(1, merged.merged.size)
        assertEquals(WsMergedRegion(1, 1, 2, 2), merged.merged.first())
        assertEquals(WsHAlign.CENTER, merged.styles["B2"]?.hAlign)
    }

    @Test
    fun hiddenRowsAndAdvancedFiltersVisibleRowsAndSlideStrokeRemappingWork() {
        val modelSheet = Worksheet(
            id = "adv_1",
            name = "Adv",
            hiddenRows = setOf(2),
            advancedFilters = listOf(
                shree.office.model.AdvancedFilterRule(colIndex = 1, operator = "GREATER_THAN", value = "100")
            ),
            cells = mapOf(
                "A1" to SheetCell("Item"),
                "B1" to SheetCell("Amount"),
                "A2" to SheetCell("Desk"),
                "B2" to SheetCell("150"),
                "A3" to SheetCell("HiddenRow"),
                "B3" to SheetCell("300"),
                "A4" to SheetCell("Pen"),
                "B4" to SheetCell("20")
            )
        )
        val live = modelSheet.toWsSheetData()
        assertEquals(1, live.advancedFilters.size)

        val visible = computeVisibleSheetRows(live, numRows = 5, evaluatedValues = emptyMap())
        // Row 0 is header (kept if not hidden), row 1 (150 > 100) matches, row 2 is hiddenRows, row 3 (20 <= 100) excluded, row 4 empty
        assertEquals(listOf(0, 1), visible)

        val persisted = SheetWorkbook(sheets = listOf(modelSheet)).updateFromWsSheets(listOf(live), 0).sheets.first()
        assertEquals(1, persisted.advancedFilters.size)

        val s0 = WsInkStroke(Color.Black, 2f, false, listOf(androidx.compose.ui.geometry.Offset(0.1f, 0.1f)), pageIndex = 0)
        val s1 = WsInkStroke(Color.Blue, 2f, false, listOf(androidx.compose.ui.geometry.Offset(0.2f, 0.2f)), pageIndex = 1)
        val s2 = WsInkStroke(Color.Green, 2f, false, listOf(androidx.compose.ui.geometry.Offset(0.3f, 0.3f)), pageIndex = 2)

        val afterDup = remapWsStrokesOnDuplicate(listOf(s0, s1, s2), duplicatedIdx = 1)
        assertEquals(listOf(0, 1, 2, 3), afterDup.map { it.pageIndex })

        val afterDel = remapWsStrokesOnDelete(afterDup, deletedIdx = 1)
        assertEquals(listOf(0, 1, 2), afterDel.map { it.pageIndex })

        val afterMove = remapWsStrokesOnMove(listOf(s0, s1, s2), fromIdx = 0, toIdx = 2)
        assertEquals(2, afterMove[0].pageIndex)
        assertEquals(0, afterMove[1].pageIndex)
        assertEquals(1, afterMove[2].pageIndex)
    }

    // Verifies Google Sheets-style autocomplete ranks popular functions first and highlights the exact active argument
    @Test
    fun formulaCatalogRanksPopularFunctionsAndTracksActiveArgIndex() {
        val suggestions = shree.office.engine.FormulaCatalog.suggestFunctions("=S")!!.suggestions
        assertEquals("SUM", suggestions.first().name)

        val call0 = shree.office.engine.FormulaCatalog.activeFunctionCall("=SUMIF(A1:A5")
        assertNotNull(call0)
        assertEquals("SUMIF", call0!!.info.name)
        assertEquals(0, call0.activeArgIndex)

        val call1 = shree.office.engine.FormulaCatalog.activeFunctionCall("=SUMIF(A1:A5, \">10\", ")
        assertNotNull(call1)
        assertEquals(2, call1!!.activeArgIndex)

        // Nested call commas must not advance outer function's argument index
        val nested = shree.office.engine.FormulaCatalog.activeFunctionCall("=IF(SUM(A1,B1)>5, ")
        assertNotNull(nested)
        assertEquals("IF", nested!!.info.name)
        assertEquals(1, nested.activeArgIndex)

        // Commas inside quotes must not advance argument index
        val quoted = shree.office.engine.FormulaCatalog.activeFunctionCall("=IF(A1=\"a,b,c\", ")
        assertNotNull(quoted)
        assertEquals(1, quoted!!.activeArgIndex)
    }

    // Verifies point-and-click cell reference mode inserts/replaces refs without leaving editing mode
    @Test
    fun formulaRefModeAndInsertReplaceWorkAcrossOperatorsAndRanges() {
        assertTrue(isInFormulaRefMode("=SUM(", isActivelyEditing = true))
        assertTrue(isInFormulaRefMode("=A1+", isActivelyEditing = true))
        assertTrue(isInFormulaRefMode("=SUM(A1:", isActivelyEditing = true))
        assertFalse(isInFormulaRefMode("=SUM(A1:A5)", isActivelyEditing = true))
        assertFalse(isInFormulaRefMode("=SUM(", isActivelyEditing = false))
        assertFalse(isInFormulaRefMode("=\"hello ", isActivelyEditing = true))

        val r1 = insertOrReplaceFormulaRef("=SUM(", 5, "A2")
        assertEquals("=SUM(A2", r1.text)
        assertEquals(7, r1.cursorPos)

        // Tapping another cell right after inserting replaces A2 -> B2 instead of appending
        val r2 = insertOrReplaceFormulaRef(r1.text, r1.cursorPos, "B2", r1.insertedSpan)
        assertEquals("=SUM(B2", r2.text)

        // After ':', tapping appends the end of the range without clobbering the start cell
        val r3 = insertOrReplaceFormulaRef("=SUM(A2:", 8, "A10")
        assertEquals("=SUM(A2:A10", r3.text)

        // Inserting after an operator appends cleanly
        val r4 = insertOrReplaceFormulaRef("=A1+", 4, "C3")
        assertEquals("=A1+C3", r4.text)

        // Cursor immediately after operand B1 replaces B1 cleanly
        val r5 = insertOrReplaceFormulaRef("=A1+B1", 6, "C3")
        assertEquals("=A1+C3", r5.text)
    }

    // Verifies smart one-tap Autofill detects contiguous adjacent rows and shifts relative refs while locking $ anchors
    @Test
    fun smartFormulaAutofillDetectsContiguousRowsAndPreservesAbsoluteAnchors() {
        val cells = mapOf(
            "A2" to "10", "B2" to "2", "C2" to "=A2*B2*\$D\$1",
            "A3" to "20", "B3" to "3",
            "A4" to "30", "B4" to "4",
            "A5" to "40", "B5" to "5",
            // Row 6 blank stops autofill cleanly
            "A7" to "50", "B7" to "6"
        )
        val suggestion = computeSmartFormulaAutofillSuggestion(cells, editedRow = 1, editedCol = 2)
        assertNotNull(suggestion)
        assertEquals("C3", suggestion!!.startKey)
        assertEquals("C5", suggestion.endKey)
        assertEquals(3, suggestion.rowCount)

        val updates = buildSmartFormulaAutofillUpdates(suggestion)
        assertEquals(3, updates.size)
        assertEquals("=A3*B3*\$D\$1", updates["C3"])
        assertEquals("=A4*B4*\$D\$1", updates["C4"])
        assertEquals("=A5*B5*\$D\$1", updates["C5"])
    }
}
