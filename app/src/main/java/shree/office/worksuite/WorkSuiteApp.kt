package shree.office.worksuite

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import shree.office.model.DocDocument
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.model.SheetWorkbook
import shree.office.model.SlideDeck
import shree.office.ui.components.MotionTokens
import shree.office.ui.theme.LocalCrystalTheme

// Full dynamic WorkSuite Editor Workspace connected to OfficeViewModel persistence & Shree Office themes
@Composable
fun WorkSuiteEditorHost(
    openTabs: List<OpenTab>,
    activeTab: OpenTab,
    autoSave: Boolean,
    isDark: Boolean,
    onHomeClick: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateNew: (OfficeFileType) -> Unit,
    onToggleAutoSave: () -> Unit,
    onToggleDark: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSaveNow: () -> Unit,
    onShare: () -> Unit,
    onUpdateWorkbook: (SheetWorkbook) -> Unit,
    onUpdateDoc: (DocDocument) -> Unit,
    onUpdateSlides: (SlideDeck) -> Unit
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val crystal = LocalCrystalTheme.current
    val palette = remember(crystal) { wsPaletteFromCrystal(crystal) }

    val activeSuite = when (activeTab.type) {
        OfficeFileType.DOC -> WsSuiteApp.WRITER
        OfficeFileType.SLIDE -> WsSuiteApp.SLIDES
        else -> WsSuiteApp.SHEETS
    }

    var showBackstage by remember { mutableStateOf(false) }
    var backstageSection by remember { mutableStateOf(WsBackstageSection.HOME) }
    var sheetsTab by remember { mutableStateOf(WsSheetsRibbonTab.HOME) }
    var writerTab by remember { mutableStateOf(WsWriterRibbonTab.HOME) }
    var slidesTab by remember { mutableStateOf(WsSlidesRibbonTab.HOME) }

    // Sheets live state synced with activeTab.sheetWorkbook
    val wb = activeTab.sheetWorkbook ?: SheetWorkbook()
    val sheets = remember(activeTab.tabId) {
        mutableStateListOf<WsSheetData>().apply {
            addAll(wb.sheets.map { it.toWsSheetData() }.ifEmpty { listOf(WsSheetData("s1", "Sheet1")) })
        }
    }
    var activeSheetIndex by remember(activeTab.tabId) {
        mutableIntStateOf(wb.activeSheetIndex.coerceIn(0, (sheets.size - 1).coerceAtLeast(0)))
    }
    var selectedRow by remember(activeTab.tabId) { mutableIntStateOf(0) }
    var selectedCol by remember(activeTab.tabId) { mutableIntStateOf(0) }
    var selectedFullRow by remember(activeTab.tabId) { mutableStateOf<Int?>(null) }
    var selectedFullCol by remember(activeTab.tabId) { mutableStateOf<Int?>(null) }
    var selectAll by remember(activeTab.tabId) { mutableStateOf(false) }
    var isInlineEditing by remember(activeTab.tabId) { mutableStateOf(false) }

    val currentSheet = sheets.getOrElse(activeSheetIndex) { sheets.first() }
    val selectedKey = wsCellKey(selectedRow, selectedCol)
    var formulaText by remember(activeTab.tabId) { mutableStateOf(currentSheet.cells[selectedKey].orEmpty()) }

    // Re-sync when Undo/Redo changes activeTab.sheetWorkbook externally
    LaunchedEffect(activeTab.sheetWorkbook) {
        val nextWb = activeTab.sheetWorkbook ?: return@LaunchedEffect
        val mapped = nextWb.sheets.map { it.toWsSheetData() }
        if (mapped.isNotEmpty() && mapped != sheets.toList()) {
            sheets.clear()
            sheets.addAll(mapped)
            activeSheetIndex = nextWb.activeSheetIndex.coerceIn(0, sheets.lastIndex)
            formulaText = sheets[activeSheetIndex].cells[wsCellKey(selectedRow, selectedCol)].orEmpty()
            isInlineEditing = false
        }
    }
    var clipboardVal by remember { mutableStateOf("") }
    var clipboardStyle by remember { mutableStateOf<WsCellStyle?>(null) }

    var activeDrawTool by remember { mutableStateOf(WsDrawTool.SELECT) }
    var viewMode by remember { mutableStateOf(WsSheetViewMode.NORMAL) }
    var zoomPercent by remember { mutableIntStateOf(100) }
    var showFormulas by remember { mutableStateOf(false) }
    var pageSetup by remember { mutableStateOf(WsPageSetup()) }
    var showPageSetupDialog by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Ready") }

    // Writer & Slides live state
    val docModel = activeTab.docDocument ?: DocDocument()
    var writerBody by remember(activeTab.tabId, activeTab.docDocument) { mutableStateOf(docModel.toPlainEditorText()) }
    val slideDeck = activeTab.slideDeck ?: SlideDeck(slides = listOf())
    val slideItems = remember(activeTab.tabId, activeTab.slideDeck) {
        mutableStateListOf<WsSlideItem>().apply { addAll(slideDeck.toWsSlides()) }
    }
    var activeSlideIndex by remember(activeTab.tabId) {
        mutableIntStateOf(slideDeck.activeSlideIndex.coerceIn(0, (slideItems.size - 1).coerceAtLeast(0)))
    }

    fun toast(msg: String) {
        statusText = msg
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    fun pushWorkbook() {
        onUpdateWorkbook(wb.updateFromWsSheets(sheets.toList(), activeSheetIndex))
    }

    fun mutateSheet(transform: (WsSheetData) -> WsSheetData) {
        val next = transform(sheets[activeSheetIndex])
        sheets[activeSheetIndex] = next
        pushWorkbook()
    }

    fun commitPendingCell(row: Int = selectedRow, col: Int = selectedCol) {
        val key = wsCellKey(row, col)
        val existing = currentSheet.cells[key].orEmpty()
        if (formulaText != existing) {
            mutateSheet { s ->
                val map = s.cells.toMutableMap()
                if (formulaText.isEmpty()) map.remove(key) else map[key] = formulaText
                s.copy(cells = map)
            }
        }
        isInlineEditing = false
    }

    fun selectCell(r: Int, c: Int) {
        if (r != selectedRow || c != selectedCol) {
            commitPendingCell(selectedRow, selectedCol)
        }
        selectedRow = r.coerceIn(0, 44)
        selectedCol = c.coerceIn(0, 15)
        selectedFullRow = null
        selectedFullCol = null
        selectAll = false
        val latest = sheets.getOrElse(activeSheetIndex) { sheets.first() }
        formulaText = latest.cells[wsCellKey(selectedRow, selectedCol)].orEmpty()
        statusText = "Ready"
    }

    val recentDocs = remember(openTabs) {
        openTabs.map {
            WsRecentDoc(
                id = it.tabId,
                title = it.fileEntry.title,
                suite = when (it.type) {
                    OfficeFileType.DOC -> WsSuiteApp.WRITER
                    OfficeFileType.SLIDE -> WsSuiteApp.SLIDES
                    else -> WsSuiteApp.SHEETS
                },
                subtitle = it.type.displayName,
                timestampLabel = "Open"
            )
        }
    }

    BackHandler(enabled = true) {
        when {
            showPageSetupDialog -> showPageSetupDialog = false
            showBackstage -> showBackstage = false
            isInlineEditing -> {
                commitPendingCell()
                keyboard?.hide()
            }
            else -> {
                if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell()
                onHomeClick()
            }
        }
    }

    val selectedStyle = currentSheet.styles[selectedKey] ?: WsCellStyle()

    CompositionLocalProvider(LocalWsPalette provides palette) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.chromeBrush)
                .imePadding()
        ) {
            // Row 1: Home button + Live Opened Document Tabs + `+` New Tab button
            WsOpenTabsBar(
                openTabs = openTabs,
                activeTabId = activeTab.tabId,
                onHomeClick = {
                    if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell()
                    onHomeClick()
                },
                onSelectTab = { targetId ->
                    if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell()
                    onSelectTab(targetId)
                },
                onCloseTab = onCloseTab,
                onCreateNew = { type ->
                    if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell()
                    onCreateNew(type)
                }
            )

            // Row 2: Glossy theme-synced Quick Access Bar
            WsQuickAccessBar(
                autoSave = autoSave,
                canUndo = activeTab.undoStack.isNotEmpty(),
                canRedo = activeTab.redoStack.isNotEmpty(),
                isDark = isDark,
                onToggleAutoSave = {
                    onToggleAutoSave()
                    toast(if (!autoSave) "AutoSave On" else "AutoSave Off")
                },
                onUndo = {
                    onUndo()
                    statusText = "Undone"
                },
                onRedo = {
                    onRedo()
                    statusText = "Redone"
                },
                onSave = {
                    if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell()
                    onSaveNow()
                    toast("Saved ${activeTab.fileEntry.title}")
                },
                onPrint = { showPageSetupDialog = true },
                onComments = { toast("Comments ready") },
                onToggleDark = onToggleDark,
                onShare = onShare,
                onSearch = { toast("Search ready") }
            )

            AnimatedContent(
                targetState = showBackstage to activeTab.tabId,
                transitionSpec = {
                    MotionTokens.horizontalTabEnter(true).togetherWith(MotionTokens.horizontalTabExit(true))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "ws_workspace_transition"
            ) { (backstageOpen, _) ->
                if (backstageOpen) {
                    WsBackstageView(
                        suite = activeSuite,
                        activeSection = backstageSection,
                        recentDocs = recentDocs,
                        onBack = { showBackstage = false },
                        onSelectSection = { backstageSection = it },
                        onPickTemplate = { suite, _ ->
                            showBackstage = false
                            val type = when (suite) {
                                WsSuiteApp.WRITER -> OfficeFileType.DOC
                                WsSuiteApp.SLIDES -> OfficeFileType.SLIDE
                                WsSuiteApp.SHEETS -> OfficeFileType.SHEET
                            }
                            onCreateNew(type)
                        },
                        onActionToast = ::toast
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        when (activeSuite) {
                            WsSuiteApp.SHEETS -> {
                                WsRibbonTabStrip(
                                    tabs = WsSheetsRibbonTab.entries.map { it.label },
                                    selectedIndex = sheetsTab.ordinal,
                                    onFileClick = {
                                        commitPendingCell()
                                        backstageSection = WsBackstageSection.HOME
                                        showBackstage = true
                                    },
                                    onSelectTab = { idx ->
                                        val chosen = WsSheetsRibbonTab.entries[idx]
                                        sheetsTab = chosen
                                        if (chosen != WsSheetsRibbonTab.DRAW) activeDrawTool = WsDrawTool.SELECT
                                    }
                                )

                                AnimatedContent(
                                    targetState = sheetsTab,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "ws_sheets_ribbon_switch"
                                ) { currentRibbon ->
                                    WsSheetsRibbon(
                                        tab = currentRibbon,
                                        activeStyle = selectedStyle,
                                        activeDrawTool = activeDrawTool,
                                        pageSetup = pageSetup,
                                        showGridlines = currentSheet.showGridlines,
                                        showHeadings = currentSheet.showHeadings,
                                        showFormulas = showFormulas,
                                        hasFilter = currentSheet.hasFilter,
                                        onPaste = {
                                            mutateSheet { s ->
                                                val nextCells = s.cells.toMutableMap().apply {
                                                    if (clipboardVal.isEmpty()) remove(selectedKey) else put(selectedKey, clipboardVal)
                                                }
                                                val nextStyles = s.styles.toMutableMap().apply {
                                                    clipboardStyle?.let { put(selectedKey, it) }
                                                }
                                                s.copy(cells = nextCells, styles = nextStyles)
                                            }
                                            formulaText = clipboardVal
                                        },
                                        onCut = {
                                            clipboardVal = currentSheet.cells[selectedKey].orEmpty()
                                            clipboardStyle = currentSheet.styles[selectedKey]
                                            mutateSheet { it.copy(cells = it.cells - selectedKey) }
                                            formulaText = ""
                                        },
                                        onCopy = {
                                            clipboardVal = currentSheet.cells[selectedKey].orEmpty()
                                            clipboardStyle = currentSheet.styles[selectedKey]
                                            toast("Copied $selectedKey")
                                        },
                                        onUpdateStyle = { transform ->
                                            mutateSheet { s ->
                                                val next = s.styles.toMutableMap()
                                                val cur = next[selectedKey] ?: WsCellStyle()
                                                next[selectedKey] = cur.transform()
                                                s.copy(styles = next)
                                            }
                                        },
                                        onMergeAction = { act -> toast(act) },
                                        onInsertFunction = { fn ->
                                            formulaText = "=$fn()"
                                            commitPendingCell()
                                            toast("Inserted =$fn()")
                                        },
                                        onActionMessage = ::toast,
                                        onSelectDrawTool = { activeDrawTool = it },
                                        onUpdatePageSetup = { transform -> pageSetup = pageSetup.transform() },
                                        onOpenPageSetupDialog = { showPageSetupDialog = true },
                                        onToggleGridlines = {
                                            mutateSheet { it.copy(showGridlines = !it.showGridlines) }
                                        },
                                        onToggleHeadings = {
                                            mutateSheet { it.copy(showHeadings = !it.showHeadings) }
                                        },
                                        onToggleShowFormulas = {
                                            showFormulas = !showFormulas
                                            toast(if (showFormulas) "Showing formulas" else "Showing values")
                                        },
                                        onSortColumn = { asc ->
                                            mutateSheet { it.sortByColumn(selectedCol, asc) }
                                            toast(if (asc) "Sorted ${wsColLetter(selectedCol)} A–Z" else "Sorted ${wsColLetter(selectedCol)} Z–A")
                                        },
                                        onToggleFilter = {
                                            mutateSheet { it.copy(hasFilter = !it.hasFilter) }
                                            toast(if (!currentSheet.hasFilter) "Filter enabled" else "Filter cleared")
                                        },
                                        onInsertRowOrCol = { op ->
                                            when (op) {
                                                "ROW_INSERT" -> { mutateSheet { it.insertRowAt(selectedRow) }; toast("Inserted row") }
                                                "ROW_DELETE" -> { mutateSheet { it.deleteRowAt(selectedRow) }; toast("Deleted row") }
                                                "COL_INSERT" -> { mutateSheet { it.insertColAt(selectedCol) }; toast("Inserted column") }
                                                "COL_DELETE" -> { mutateSheet { it.deleteColAt(selectedCol) }; toast("Deleted column") }
                                                "CLEAR_CELL" -> {
                                                    mutateSheet { it.copy(cells = it.cells - selectedKey) }
                                                    formulaText = ""
                                                }
                                                "SHEET_INSERT" -> {
                                                    val nextIdx = sheets.size + 1
                                                    sheets.add(WsSheetData("s_$nextIdx", "Sheet$nextIdx"))
                                                    activeSheetIndex = sheets.lastIndex
                                                    pushWorkbook()
                                                }
                                            }
                                        }
                                    )
                                }

                                WsFormulaBar(
                                    cellAddress = selectedKey,
                                    formulaText = formulaText,
                                    onFormulaChange = { formulaText = it },
                                    onCommit = {
                                        commitPendingCell()
                                        keyboard?.hide()
                                        toast("Updated $selectedKey")
                                    },
                                    onCancel = {
                                        formulaText = currentSheet.cells[selectedKey].orEmpty()
                                        isInlineEditing = false
                                        keyboard?.hide()
                                    },
                                    onInsertFx = {
                                        formulaText = "=SUM()"
                                        isInlineEditing = true
                                    },
                                    onJumpToCell = { addr ->
                                        wsParseCellKey(addr)?.let { (r, c) ->
                                            selectCell(r, c)
                                            toast("Jumped to ${wsCellKey(r, c)}")
                                        }
                                    }
                                )

                                WsSheetsGrid(
                                    sheet = currentSheet,
                                    selectedRow = selectedRow,
                                    selectedCol = selectedCol,
                                    selectedFullRow = selectedFullRow,
                                    selectedFullCol = selectedFullCol,
                                    selectAll = selectAll,
                                    liveFormulaText = formulaText,
                                    isInlineEditing = isInlineEditing,
                                    showFormulas = showFormulas,
                                    zoomPercent = zoomPercent,
                                    viewMode = viewMode,
                                    activeDrawTool = activeDrawTool,
                                    onSelectCell = ::selectCell,
                                    onStartInlineEdit = { r, c ->
                                        selectCell(r, c)
                                        isInlineEditing = true
                                    },
                                    onInlineTextChange = { formulaText = it },
                                    onCommitInlineEdit = {
                                        commitPendingCell()
                                        // Advance down one row just like Excel Enter!
                                        selectCell((selectedRow + 1).coerceAtMost(44), selectedCol)
                                    },
                                    onSelectRow = { r ->
                                        commitPendingCell()
                                        selectedRow = r
                                        selectedFullRow = r
                                        selectedFullCol = null
                                        selectAll = false
                                        statusText = "Row ${r + 1} selected"
                                    },
                                    onSelectCol = { c ->
                                        commitPendingCell()
                                        selectedCol = c
                                        selectedFullCol = c
                                        selectedFullRow = null
                                        selectAll = false
                                        statusText = "Column ${wsColLetter(c)} selected"
                                    },
                                    onSelectAll = {
                                        commitPendingCell()
                                        selectAll = !selectAll
                                        selectedFullRow = null
                                        selectedFullCol = null
                                        statusText = if (selectAll) "All cells selected" else "Ready"
                                    },
                                    onCellAction = { action, r, c ->
                                        val k = wsCellKey(r, c)
                                        when (action) {
                                            "CUT" -> {
                                                clipboardVal = currentSheet.cells[k].orEmpty()
                                                clipboardStyle = currentSheet.styles[k]
                                                mutateSheet { it.copy(cells = it.cells - k) }
                                                formulaText = ""
                                            }
                                            "COPY" -> {
                                                clipboardVal = currentSheet.cells[k].orEmpty()
                                                clipboardStyle = currentSheet.styles[k]
                                                toast("Copied $k")
                                            }
                                            "PASTE" -> {
                                                mutateSheet { s ->
                                                    val nc = s.cells.toMutableMap().apply {
                                                        if (clipboardVal.isEmpty()) remove(k) else put(k, clipboardVal)
                                                    }
                                                    val ns = s.styles.toMutableMap().apply {
                                                        clipboardStyle?.let { put(k, it) }
                                                    }
                                                    s.copy(cells = nc, styles = ns)
                                                }
                                                formulaText = clipboardVal
                                            }
                                            "CLEAR" -> {
                                                mutateSheet { it.copy(cells = it.cells - k) }
                                                formulaText = ""
                                            }
                                            "BOLD" -> mutateSheet { s ->
                                                val cur = s.styles[k] ?: WsCellStyle()
                                                s.copy(styles = s.styles + (k to cur.copy(bold = !cur.bold)))
                                            }
                                            "WRAP" -> mutateSheet { s ->
                                                val cur = s.styles[k] ?: WsCellStyle()
                                                s.copy(styles = s.styles + (k to cur.copy(wrapText = !cur.wrapText)))
                                            }
                                        }
                                    },
                                    onRowAction = { action, r ->
                                        when (action) {
                                            "INSERT_ABOVE" -> { mutateSheet { it.insertRowAt(r) }; toast("Row inserted") }
                                            "INSERT_BELOW" -> { mutateSheet { it.insertRowAt(r + 1) }; toast("Row inserted below") }
                                            "DELETE" -> { mutateSheet { it.deleteRowAt(r) }; toast("Row ${r + 1} deleted") }
                                            "CLEAR" -> { mutateSheet { it.clearRowAt(r) }; formulaText = ""; toast("Row ${r + 1} cleared") }
                                            "TALLER" -> mutateSheet { s ->
                                                val cur = s.rowHeightsDp[r] ?: 24f
                                                s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur + 8f).coerceAtMost(96f)))
                                            }
                                            "SHORTER" -> mutateSheet { s ->
                                                val cur = s.rowHeightsDp[r] ?: 24f
                                                s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur - 8f).coerceAtLeast(18f)))
                                            }
                                        }
                                    },
                                    onColAction = { action, c ->
                                        when (action) {
                                            "INSERT_LEFT" -> { mutateSheet { it.insertColAt(c) }; toast("Column inserted") }
                                            "INSERT_RIGHT" -> { mutateSheet { it.insertColAt(c + 1) }; toast("Column inserted right") }
                                            "DELETE" -> { mutateSheet { it.deleteColAt(c) }; toast("Column deleted") }
                                            "CLEAR" -> { mutateSheet { it.clearColAt(c) }; formulaText = ""; toast("Column cleared") }
                                            "SORT_ASC" -> { mutateSheet { it.sortByColumn(c, true) }; toast("Sorted A → Z") }
                                            "SORT_DESC" -> { mutateSheet { it.sortByColumn(c, false) }; toast("Sorted Z → A") }
                                            "WIDER" -> mutateSheet { s ->
                                                val cur = s.colWidthsDp[c] ?: 74f
                                                s.copy(colWidthsDp = s.colWidthsDp + (c to (cur + 20f).coerceAtMost(240f)))
                                            }
                                            "NARROWER" -> mutateSheet { s ->
                                                val cur = s.colWidthsDp[c] ?: 74f
                                                s.copy(colWidthsDp = s.colWidthsDp + (c to (cur - 20f).coerceAtLeast(44f)))
                                            }
                                            "AUTOFIT" -> { mutateSheet { it.autoFitCol(c) }; toast("Column auto-fitted") }
                                        }
                                    },
                                    onAddInkStroke = { stroke ->
                                        mutateSheet { it.copy(strokes = it.strokes + stroke) }
                                    },
                                    onEraseNear = { pos: Offset ->
                                        mutateSheet { s ->
                                            s.copy(strokes = s.strokes.filterNot { st -> st.points.any { (it - pos).getDistance() < 28f } })
                                        }
                                    },
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                )

                                WsSheetTabStrip(
                                    sheets = sheets,
                                    activeIndex = activeSheetIndex,
                                    onSelectSheet = {
                                        commitPendingCell()
                                        activeSheetIndex = it
                                        formulaText = sheets[it].cells[selectedKey].orEmpty()
                                        pushWorkbook()
                                    },
                                    onAddSheet = {
                                        commitPendingCell()
                                        val nextNum = sheets.size + 1
                                        sheets.add(WsSheetData("s_$nextNum", "Sheet$nextNum"))
                                        activeSheetIndex = sheets.lastIndex
                                        formulaText = ""
                                        pushWorkbook()
                                    }
                                )

                                WsStatusBar(
                                    statusText = statusText,
                                    viewMode = viewMode,
                                    zoomPercent = zoomPercent,
                                    onSetViewMode = { viewMode = it },
                                    onZoomChange = { zoomPercent = it }
                                )
                            }

                            WsSuiteApp.WRITER -> {
                                WsRibbonTabStrip(
                                    tabs = WsWriterRibbonTab.entries.map { it.label },
                                    selectedIndex = writerTab.ordinal,
                                    onFileClick = {
                                        backstageSection = WsBackstageSection.HOME
                                        showBackstage = true
                                    },
                                    onSelectTab = { idx -> writerTab = WsWriterRibbonTab.entries[idx] }
                                )
                                WsWriterRibbon(tab = writerTab, onAction = ::toast)
                                WsWriterCanvas(
                                    doc = WsWriterDoc(activeTab.fileEntry.title, writerBody),
                                    onBodyChange = {
                                        writerBody = it
                                        onUpdateDoc(docModel.withUpdatedPlainText(it))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                WsStatusBar(
                                    statusText = "${writerBody.split(Regex("\\s+")).count { it.isNotBlank() }} words",
                                    viewMode = viewMode,
                                    zoomPercent = zoomPercent,
                                    onSetViewMode = { viewMode = it },
                                    onZoomChange = { zoomPercent = it }
                                )
                            }

                            WsSuiteApp.SLIDES -> {
                                WsRibbonTabStrip(
                                    tabs = WsSlidesRibbonTab.entries.map { it.label },
                                    selectedIndex = slidesTab.ordinal,
                                    onFileClick = {
                                        backstageSection = WsBackstageSection.HOME
                                        showBackstage = true
                                    },
                                    onSelectTab = { idx -> slidesTab = WsSlidesRibbonTab.entries[idx] }
                                )
                                WsSlidesRibbon(
                                    tab = slidesTab,
                                    onAddSlide = {
                                        slideItems.add(WsSlideItem("Slide ${slideItems.size + 1}", "Add content"))
                                        activeSlideIndex = slideItems.lastIndex
                                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                    },
                                    onAction = ::toast
                                )
                                WsSlidesCanvas(
                                    slides = slideItems,
                                    activeIndex = activeSlideIndex,
                                    onSelectSlide = { activeSlideIndex = it },
                                    onUpdateTitle = {
                                        slideItems[activeSlideIndex] = slideItems[activeSlideIndex].copy(title = it)
                                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                    },
                                    onUpdateSubtitle = {
                                        slideItems[activeSlideIndex] = slideItems[activeSlideIndex].copy(subtitle = it)
                                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                WsStatusBar(
                                    statusText = "Slide ${activeSlideIndex + 1} of ${slideItems.size}",
                                    viewMode = viewMode,
                                    zoomPercent = zoomPercent,
                                    onSetViewMode = { viewMode = it },
                                    onZoomChange = { zoomPercent = it }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showPageSetupDialog) {
            WsPageSetupDialog(
                initial = pageSetup,
                onDismiss = { showPageSetupDialog = false },
                onApply = {
                    pageSetup = it
                    showPageSetupDialog = false
                    toast("Page Setup applied (${it.marginPreset})")
                }
            )
        }
    }
}
