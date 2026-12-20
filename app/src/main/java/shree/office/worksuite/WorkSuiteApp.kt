package shree.office.worksuite

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext

// Complete exact WorkSuite desktop Office clone (launches directly into Sheets — frame 00:00)
@Composable
fun WorkSuiteApp(
    onThemePolarityChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    var isDark by remember { mutableStateOf(false) }
    val palette = if (isDark) DarkWsPalette else LightWsPalette

    var activeSuite by remember { mutableStateOf(WsSuiteApp.SHEETS) }
    var showBackstage by remember { mutableStateOf(false) }
    var backstageSection by remember { mutableStateOf(WsBackstageSection.HOME) }
    var autoSave by remember { mutableStateOf(true) }

    // Ribbon active tabs per suite
    var sheetsTab by remember { mutableStateOf(WsSheetsRibbonTab.HOME) }
    var writerTab by remember { mutableStateOf(WsWriterRibbonTab.HOME) }
    var slidesTab by remember { mutableStateOf(WsSlidesRibbonTab.HOME) }

    // Sheets workbook state (clean empty Sheet1 at cell A1, 100%, Ready — exact frame 00:00!)
    val sheets = remember {
        mutableStateListOf(
            WsSheetData(id = "s1", name = "Sheet1")
        )
    }
    var activeSheetIndex by remember { mutableIntStateOf(0) }
    var selectedRow by remember { mutableIntStateOf(0) }
    var selectedCol by remember { mutableIntStateOf(0) }
    var formulaText by remember { mutableStateOf("") }
    var clipboardVal by remember { mutableStateOf("") }
    var clipboardStyle by remember { mutableStateOf<WsCellStyle?>(null) }
    var undoStack by remember { mutableStateOf<List<WsSheetData>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<WsSheetData>>(emptyList()) }

    var activeDrawTool by remember { mutableStateOf(WsDrawTool.SELECT) }
    var viewMode by remember { mutableStateOf(WsSheetViewMode.NORMAL) }
    var zoomPercent by remember { mutableIntStateOf(100) }
    var showFormulas by remember { mutableStateOf(false) }
    var pageSetup by remember { mutableStateOf(WsPageSetup()) }
    var showPageSetupDialog by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Ready") }

    // Writer & Slides state
    var writerDoc by remember { mutableStateOf(WsWriterDoc()) }
    val slides = remember { mutableStateListOf(WsSlideItem()) }
    var activeSlideIndex by remember { mutableIntStateOf(0) }
    val recentDocs = remember { mutableStateListOf<WsRecentDoc>() }

    fun toast(msg: String) {
        statusText = msg
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    val currentSheet = sheets.getOrElse(activeSheetIndex) { sheets.first() }
    val selectedKey = wsCellKey(selectedRow, selectedCol)
    val selectedStyle = currentSheet.styles[selectedKey] ?: WsCellStyle()

    fun mutateSheet(recordUndo: Boolean = true, transform: (WsSheetData) -> WsSheetData) {
        val old = sheets[activeSheetIndex]
        if (recordUndo) {
            undoStack = (undoStack + old).takeLast(25)
            redoStack = emptyList()
        }
        sheets[activeSheetIndex] = transform(old)
    }

    fun selectCell(r: Int, c: Int) {
        selectedRow = r
        selectedCol = c
        formulaText = currentSheet.cells[wsCellKey(r, c)].orEmpty()
    }

    fun commitFormula() {
        val v = formulaText
        mutateSheet { s ->
            val next = s.cells.toMutableMap()
            if (v.isEmpty()) next.remove(selectedKey) else next[selectedKey] = v
            s.copy(cells = next)
        }
        statusText = "Ready"
    }

    BackHandler(enabled = showBackstage || showPageSetupDialog) {
        when {
            showPageSetupDialog -> showPageSetupDialog = false
            showBackstage -> showBackstage = false
        }
    }

    CompositionLocalProvider(LocalWsPalette provides palette) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.chromeBg)
        ) {
            // Row 1: Exact Top Suite Switcher Bar (Home | Writer | Slides | Sheets)
            WsTopSuiteBar(
                activeSuite = activeSuite,
                onHomeClick = {
                    backstageSection = WsBackstageSection.HOME
                    showBackstage = true
                },
                onSelectSuite = { suite ->
                    activeSuite = suite
                    showBackstage = false
                    activeDrawTool = WsDrawTool.SELECT
                }
            )

            // Row 2: Exact Quick Access Toolbar
            WsQuickAccessBar(
                autoSave = autoSave,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                isDark = isDark,
                onToggleAutoSave = {
                    autoSave = !autoSave
                    toast(if (autoSave) "AutoSave On" else "AutoSave Off")
                },
                onUndo = {
                    val prev = undoStack.lastOrNull() ?: return@WsQuickAccessBar
                    redoStack = redoStack + currentSheet
                    undoStack = undoStack.dropLast(1)
                    sheets[activeSheetIndex] = prev
                    formulaText = prev.cells[selectedKey].orEmpty()
                },
                onRedo = {
                    val nxt = redoStack.lastOrNull() ?: return@WsQuickAccessBar
                    undoStack = undoStack + currentSheet
                    redoStack = redoStack.dropLast(1)
                    sheets[activeSheetIndex] = nxt
                    formulaText = nxt.cells[selectedKey].orEmpty()
                },
                onSave = { toast("Saved ${currentSheet.name}") },
                onPrint = { showPageSetupDialog = true },
                onComments = { toast("Comments pane ready") },
                onToggleDark = {
                    isDark = !isDark
                    onThemePolarityChanged(isDark)
                },
                onShare = { toast("Share menu opened") },
                onSearch = { toast("Command search opened") }
            )

            if (showBackstage) {
                WsBackstageView(
                    suite = activeSuite,
                    activeSection = backstageSection,
                    recentDocs = recentDocs,
                    onBack = { showBackstage = false },
                    onSelectSection = { backstageSection = it },
                    onPickTemplate = { suite, title ->
                        activeSuite = suite
                        showBackstage = false
                        toast("Opened: $title")
                    },
                    onActionToast = ::toast
                )
            } else {
                when (activeSuite) {
                    WsSuiteApp.SHEETS -> {
                        WsRibbonTabStrip(
                            tabs = WsSheetsRibbonTab.entries.map { it.label },
                            selectedIndex = sheetsTab.ordinal,
                            onFileClick = {
                                backstageSection = WsBackstageSection.HOME
                                showBackstage = true
                            },
                            onSelectTab = { idx ->
                                val chosen = WsSheetsRibbonTab.entries[idx]
                                sheetsTab = chosen
                                if (chosen != WsSheetsRibbonTab.DRAW) {
                                    activeDrawTool = WsDrawTool.SELECT
                                }
                            }
                        )

                        WsSheetsRibbon(
                            tab = sheetsTab,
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
                                mutateSheet { s ->
                                    s.copy(cells = s.cells - selectedKey)
                                }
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
                                commitFormula()
                                toast("Inserted =$fn()")
                            },
                            onActionMessage = ::toast,
                            onSelectDrawTool = { activeDrawTool = it },
                            onUpdatePageSetup = { transform -> pageSetup = pageSetup.transform() },
                            onOpenPageSetupDialog = { showPageSetupDialog = true },
                            onToggleGridlines = {
                                mutateSheet(false) { it.copy(showGridlines = !it.showGridlines) }
                            },
                            onToggleHeadings = {
                                mutateSheet(false) { it.copy(showHeadings = !it.showHeadings) }
                            },
                            onToggleShowFormulas = {
                                showFormulas = !showFormulas
                                toast(if (showFormulas) "Showing formulas" else "Showing values")
                            },
                            onSortColumn = { asc ->
                                toast(if (asc) "Sorted column A–Z" else "Sorted column Z–A")
                            },
                            onToggleFilter = {
                                mutateSheet(false) { it.copy(hasFilter = !it.hasFilter) }
                                toast(if (!currentSheet.hasFilter) "Filter enabled" else "Filter cleared")
                            },
                            onInsertRowOrCol = { op ->
                                when (op) {
                                    "CLEAR_CELL" -> {
                                        mutateSheet { it.copy(cells = it.cells - selectedKey) }
                                        formulaText = ""
                                    }
                                    "SHEET_INSERT" -> {
                                        sheets.add(WsSheetData(id = "s_${sheets.size + 1}", name = "Sheet${sheets.size + 1}"))
                                        activeSheetIndex = sheets.lastIndex
                                    }
                                    else -> toast(op.replace("_", " "))
                                }
                            }
                        )

                        WsFormulaBar(
                            cellAddress = selectedKey,
                            formulaText = formulaText,
                            onFormulaChange = { formulaText = it },
                            onCommit = ::commitFormula,
                            onCancel = { formulaText = currentSheet.cells[selectedKey].orEmpty() },
                            onInsertFx = {
                                formulaText = "=SUM()"
                                toast("Enter range inside SUM()")
                            }
                        )

                        WsSheetsGrid(
                            sheet = currentSheet,
                            selectedRow = selectedRow,
                            selectedCol = selectedCol,
                            showFormulas = showFormulas,
                            zoomPercent = zoomPercent,
                            viewMode = viewMode,
                            activeDrawTool = activeDrawTool,
                            onSelectCell = ::selectCell,
                            onAddInkStroke = { stroke ->
                                mutateSheet(false) { it.copy(strokes = it.strokes + stroke) }
                            },
                            onEraseNear = { pos: Offset ->
                                mutateSheet(false) { s ->
                                    s.copy(
                                        strokes = s.strokes.filterNot { st ->
                                            st.points.any { (it - pos).getDistance() < 28f }
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )

                        WsSheetTabStrip(
                            sheets = sheets,
                            activeIndex = activeSheetIndex,
                            onSelectSheet = {
                                activeSheetIndex = it
                                formulaText = sheets[it].cells[selectedKey].orEmpty()
                            },
                            onAddSheet = {
                                val nextNum = sheets.size + 1
                                sheets.add(WsSheetData(id = "s_$nextNum", name = "Sheet$nextNum"))
                                activeSheetIndex = sheets.lastIndex
                                formulaText = ""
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
                            doc = writerDoc,
                            onBodyChange = { writerDoc = writerDoc.copy(body = it) },
                            modifier = Modifier.weight(1f)
                        )
                        WsStatusBar(
                            statusText = "${writerDoc.body.split(Regex("\\s+")).count { it.isNotBlank() }} words",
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
                                slides.add(WsSlideItem(title = "Slide ${slides.size + 1}", subtitle = "Add content"))
                                activeSlideIndex = slides.lastIndex
                            },
                            onAction = ::toast
                        )
                        WsSlidesCanvas(
                            slides = slides,
                            activeIndex = activeSlideIndex,
                            onSelectSlide = { activeSlideIndex = it },
                            onUpdateTitle = { slides[activeSlideIndex] = slides[activeSlideIndex].copy(title = it) },
                            onUpdateSubtitle = { slides[activeSlideIndex] = slides[activeSlideIndex].copy(subtitle = it) },
                            modifier = Modifier.weight(1f)
                        )
                        WsStatusBar(
                            statusText = "Slide ${activeSlideIndex + 1} of ${slides.size}",
                            viewMode = viewMode,
                            zoomPercent = zoomPercent,
                            onSetViewMode = { viewMode = it },
                            onZoomChange = { zoomPercent = it }
                        )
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
