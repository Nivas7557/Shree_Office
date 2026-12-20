package shree.office.worksuite

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocDocument
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.model.SheetWorkbook
import shree.office.model.SlideDeck
import shree.office.ui.components.MotionTokens
import shree.office.ui.theme.LocalCrystalTheme
import kotlin.math.roundToInt

// Complete, zero-dummy WorkSuite Desktop Editor Host connected to Shree Office's
// 190+ FormulaEngine, live file persistence, Undo/Redo, Photo Picker, and Glossy themes!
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
    onCreateFromTemplate: (OfficeFileType, String) -> Unit,
    onImportFile: () -> Unit,
    onRenameActiveDoc: (String) -> Unit,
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

    // Real 190+ Excel Formula Engine evaluation memoized per workbook update!
    val evaluatedValues = remember(sheets.toList(), activeSheetIndex, currentSheet.namedRanges) {
        val tempWb = wb.updateFromWsSheets(sheets.toList(), activeSheetIndex)
        wsEvaluateSheetWithEngine(tempWb, activeSheetIndex)
    }

    // Re-sync when Undo/Redo changes activeTab.sheetWorkbook externally
    LaunchedEffect(activeTab.sheetWorkbook) {
        val nextWb = activeTab.sheetWorkbook ?: return@LaunchedEffect
        val mapped = nextWb.sheets.map { it.toWsSheetData() }
        if (mapped.isNotEmpty() && mapped != sheets.toList()) {
            // Preserve transient UI-only metadata while syncing cell/style/structure undo
            val oldMap = sheets.associateBy { it.id }
            val merged = mapped.map { m ->
                val old = oldMap[m.id]
                if (old != null) m.copy(
                    condRules = old.condRules,
                    charts = old.charts,
                    shapes = old.shapes,
                    textBoxes = old.textBoxes,
                    formControls = old.formControls,
                    checkboxes = old.checkboxes,
                    sparklines = old.sparklines,
                    links = old.links,
                    namedRanges = old.namedRanges,
                    validations = old.validations,
                    groupedRows = old.groupedRows,
                    groupCollapsed = old.groupCollapsed,
                    slicerColumn = old.slicerColumn,
                    headerText = old.headerText,
                    footerText = old.footerText,
                    strokes = old.strokes
                ) else m
            }
            sheets.clear()
            sheets.addAll(merged)
            activeSheetIndex = nextWb.activeSheetIndex.coerceIn(0, sheets.lastIndex)
            formulaText = sheets[activeSheetIndex].cells[wsCellKey(selectedRow, selectedCol)].orEmpty()
            isInlineEditing = false
        }
    }

    var clipboardVal by remember { mutableStateOf("") }
    var clipboardComputed by remember { mutableStateOf("") }
    var clipboardStyle by remember { mutableStateOf<WsCellStyle?>(null) }

    var activeDrawTool by remember { mutableStateOf(WsDrawTool.SELECT) }
    var viewMode by remember { mutableStateOf(WsSheetViewMode.NORMAL) }
    var zoomPercent by remember { mutableIntStateOf(100) }
    var showFormulas by remember { mutableStateOf(false) }
    var pageSetup by remember { mutableStateOf(WsPageSetup()) }
    var tracePrecedents by remember { mutableStateOf<Set<String>>(emptySet()) }
    var traceDependents by remember { mutableStateOf<Set<String>>(emptySet()) }
    var customStatusMsg by remember { mutableStateOf<String?>(null) }

    // Interactive Dialog Flags
    var showPageSetupDialog by remember { mutableStateOf(false) }
    var showFindDialog by remember { mutableStateOf(false) }
    var findStartReplace by remember { mutableStateOf(false) }
    var showFunctionPicker by remember { mutableStateOf(false) }
    var showNameManager by remember { mutableStateOf(false) }
    var showCommentDialog by remember { mutableStateOf(false) }
    var commentTargetKey by remember { mutableStateOf("A1") }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showRowHeightDialog by remember { mutableStateOf(false) }
    var showColWidthDialog by remember { mutableStateOf(false) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var showGoalSeekDialog by remember { mutableStateOf(false) }
    var showTextToColsDialog by remember { mutableStateOf(false) }
    var showAdvFilterDialog by remember { mutableStateOf(false) }
    var showHeaderFooterDialog by remember { mutableStateOf(false) }
    var showEvaluateDialog by remember { mutableStateOf(false) }
    var showErrorCheckDialog by remember { mutableStateOf(false) }
    var showTextBoxDialog by remember { mutableStateOf(false) }
    var showRenameSheetDialog by remember { mutableStateOf(false) }
    var renameSheetIdx by remember { mutableIntStateOf(0) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showWatermarkDialog by remember { mutableStateOf(false) }
    var showSlideshow by remember { mutableStateOf(false) }

    // Writer & Slides live state
    val docModel = activeTab.docDocument ?: DocDocument()
    var writerBody by remember(activeTab.tabId, activeTab.docDocument) { mutableStateOf(docModel.toPlainEditorText()) }
    var writerStyle by remember(activeTab.tabId) { mutableStateOf(WsWriterStyle()) }
    val writerStrokes = remember(activeTab.tabId) { mutableStateListOf<WsInkStroke>() }

    val slideDeck = activeTab.slideDeck ?: SlideDeck(slides = listOf())
    val slideItems = remember(activeTab.tabId, activeTab.slideDeck) {
        mutableStateListOf<WsSlideItem>().apply { addAll(slideDeck.toWsSlides()) }
    }
    var activeSlideIndex by remember(activeTab.tabId) {
        mutableIntStateOf(slideDeck.activeSlideIndex.coerceIn(0, (slideItems.size - 1).coerceAtLeast(0)))
    }
    var slideTransition by remember(activeTab.tabId) { mutableStateOf(WsSlideTransition.FADE) }
    val slideStrokes = remember(activeTab.tabId) { mutableStateListOf<WsInkStroke>() }

    fun toast(msg: String) {
        customStatusMsg = msg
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

    // Zero-Permission Android Photo Picker for Pictures button across Sheets / Writer / Slides
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            when (activeSuite) {
                WsSuiteApp.SHEETS -> {
                    mutateSheet { it.copy(pictureUris = it.pictureUris + uri.toString(), textBoxes = it.textBoxes + "📷 Image attached (${uri.lastPathSegment?.takeLast(12) ?: "Photo"})") }
                    toast("Image added to sheet")
                }
                WsSuiteApp.WRITER -> {
                    val next = "$writerBody\n[Image: ${uri.lastPathSegment ?: "Photo"}]\n"
                    writerBody = next
                    onUpdateDoc(docModel.withUpdatedPlainText(next))
                    toast("Image inserted")
                }
                WsSuiteApp.SLIDES -> {
                    val idx = activeSlideIndex.coerceIn(0, slideItems.lastIndex)
                    slideItems[idx] = slideItems[idx].copy(pictureUri = uri.toString(), shapes = slideItems[idx].shapes + "📷 Photo")
                    onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                    toast("Image added to slide")
                }
            }
        }
    }

    fun commitPendingCell(row: Int = selectedRow, col: Int = selectedCol) {
        val key = wsCellKey(row, col)
        val latest = sheets.getOrElse(activeSheetIndex) { sheets.first() }
        val rule = latest.validations[key]
        if (rule?.type == "NUMBER" && formulaText.isNotBlank()) {
            val v = formulaText.toDoubleOrNull()
            if (v == null || (rule.minVal != null && v < rule.minVal) || (rule.maxVal != null && v > rule.maxVal)) {
                toast("Invalid value (allowed ${rule.minVal ?: "-∞"}..${rule.maxVal ?: "∞"})")
                return
            }
        }
        val existing = latest.cells[key].orEmpty()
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
        customStatusMsg = null
        val latest = sheets.getOrElse(activeSheetIndex) { sheets.first() }
        formulaText = latest.cells[wsCellKey(selectedRow, selectedCol)].orEmpty()
    }

    fun insertFormulaHelper(rawFn: String) {
        val isAuto = rawFn.startsWith("AUTO_")
        val fn = rawFn.removePrefix("AUTO_")
        val expr = if (isAuto) {
            val range = currentSheet.autoDetectRange(selectedRow, selectedCol, evaluatedValues)
            "=$fn($range)"
        } else {
            when (fn) {
                "SUM", "AVERAGE", "COUNT", "MIN", "MAX", "MEDIAN", "STDEV", "UNIQUE" -> {
                    val range = currentSheet.autoDetectRange(selectedRow, selectedCol, evaluatedValues)
                    "=$fn($range)"
                }
                "IF" -> "=IF(A1>0, \"Yes\", \"No\")"
                "PMT" -> "=PMT(0.08/12, 12, -10000)"
                "TODAY" -> "=TODAY()"
                "NOW" -> "=NOW()"
                else -> "=$fn()"
            }
        }
        formulaText = expr
        if (isAuto || fn in setOf("TODAY", "NOW", "SUM", "AVERAGE", "COUNT", "MIN", "MAX")) {
            commitPendingCell()
            toast("Applied $expr")
        } else {
            isInlineEditing = true
        }
    }

    val liveSelectionStatus = remember(currentSheet, selectedRow, selectedCol, selectedFullRow, selectedFullCol, selectAll, evaluatedValues, customStatusMsg) {
        customStatusMsg ?: currentSheet.computeSelectionStatus(selectedRow, selectedCol, selectedFullRow, selectedFullCol, selectAll, evaluatedValues)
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
            showSlideshow -> showSlideshow = false
            showPageSetupDialog -> showPageSetupDialog = false
            showFindDialog -> showFindDialog = false
            showFunctionPicker -> showFunctionPicker = false
            showNameManager -> showNameManager = false
            showCommentDialog -> showCommentDialog = false
            showLinkDialog -> showLinkDialog = false
            showBackstage -> showBackstage = false
            isInlineEditing -> { commitPendingCell(); keyboard?.hide() }
            else -> { if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell(); onHomeClick() }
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
            WsOpenTabsBar(
                openTabs = openTabs,
                activeTabId = activeTab.tabId,
                onHomeClick = { if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell(); onHomeClick() },
                onSelectTab = { targetId -> if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell(); onSelectTab(targetId) },
                onCloseTab = onCloseTab,
                onCreateNew = { type -> if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell(); onCreateNew(type) }
            )

            WsQuickAccessBar(
                autoSave = autoSave,
                canUndo = activeTab.undoStack.isNotEmpty(),
                canRedo = activeTab.redoStack.isNotEmpty(),
                isDark = isDark,
                onToggleAutoSave = { onToggleAutoSave(); toast(if (!autoSave) "AutoSave On" else "AutoSave Off") },
                onUndo = { onUndo(); customStatusMsg = "Undone" },
                onRedo = { onRedo(); customStatusMsg = "Redone" },
                onSave = { if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell(); onSaveNow(); toast("Saved ${activeTab.fileEntry.title}") },
                onPrint = { showPageSetupDialog = true },
                onComments = {
                    if (activeSuite == WsSuiteApp.SHEETS) {
                        commentTargetKey = selectedKey
                        showCommentDialog = true
                    } else {
                        showTextBoxDialog = true
                    }
                },
                onToggleDark = onToggleDark,
                onShare = onShare,
                onSearch = {
                    if (activeSuite == WsSuiteApp.SHEETS) {
                        findStartReplace = false
                        showFindDialog = true
                    } else {
                        toast("Use Find in Sheets or edit text directly")
                    }
                }
            )

            AnimatedContent(
                targetState = showBackstage to activeTab.tabId,
                transitionSpec = { MotionTokens.horizontalTabEnter(true).togetherWith(MotionTokens.horizontalTabExit(true)) },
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
                        onOpenRecentDoc = { tabId -> onSelectTab(tabId) },
                        onPickTemplate = { suite, tplId ->
                            showBackstage = false
                            val type = when (suite) {
                                WsSuiteApp.WRITER -> OfficeFileType.DOC
                                WsSuiteApp.SLIDES -> OfficeFileType.SLIDE
                                WsSuiteApp.SHEETS -> OfficeFileType.SHEET
                            }
                            onCreateFromTemplate(type, tplId)
                        },
                        onSaveNow = { onSaveNow(); toast("Saved ${activeTab.fileEntry.title}") },
                        onSaveAs = { showSaveAsDialog = true },
                        onExportPdf = onShare,
                        onActionToast = ::toast
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        when (activeSuite) {
                            WsSuiteApp.SHEETS -> {
                                WsRibbonTabStrip(
                                    tabs = WsSheetsRibbonTab.entries.map { it.label },
                                    selectedIndex = sheetsTab.ordinal,
                                    onFileClick = { commitPendingCell(); backstageSection = WsBackstageSection.HOME; showBackstage = true },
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
                                        namedRanges = currentSheet.namedRanges,
                                        onPasteMode = { mode ->
                                            mutateSheet { s ->
                                                val nextCells = s.cells.toMutableMap()
                                                val nextStyles = s.styles.toMutableMap()
                                                when (mode) {
                                                    "ALL" -> {
                                                        if (clipboardVal.isEmpty()) nextCells.remove(selectedKey) else nextCells[selectedKey] = clipboardVal
                                                        clipboardStyle?.let { nextStyles[selectedKey] = it }
                                                    }
                                                    "VALUES" -> {
                                                        if (clipboardComputed.isEmpty()) nextCells.remove(selectedKey) else nextCells[selectedKey] = clipboardComputed
                                                    }
                                                    "FORMULAS" -> {
                                                        if (clipboardVal.isEmpty()) nextCells.remove(selectedKey) else nextCells[selectedKey] = clipboardVal
                                                    }
                                                    "FORMAT" -> {
                                                        clipboardStyle?.let { nextStyles[selectedKey] = it }
                                                    }
                                                }
                                                s.copy(cells = nextCells, styles = nextStyles)
                                            }
                                            formulaText = sheets[activeSheetIndex].cells[selectedKey].orEmpty()
                                            toast("Pasted ($mode)")
                                        },
                                        onCut = {
                                            clipboardVal = currentSheet.cells[selectedKey].orEmpty()
                                            clipboardComputed = evaluatedValues[selectedKey] ?: clipboardVal
                                            clipboardStyle = currentSheet.styles[selectedKey]
                                            mutateSheet { it.copy(cells = it.cells - selectedKey) }
                                            formulaText = ""
                                        },
                                        onCopy = {
                                            clipboardVal = currentSheet.cells[selectedKey].orEmpty()
                                            clipboardComputed = evaluatedValues[selectedKey] ?: clipboardVal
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
                                        onMergeAction = { act ->
                                            mutateSheet { s ->
                                                when (act) {
                                                    "MERGE_CENTER", "MERGE_ACROSS" -> {
                                                        val region = WsMergedRegion(selectedRow, selectedCol, selectedRow, (selectedCol + 1).coerceAtMost(15))
                                                        val st = s.styles.toMutableMap()
                                                        val cur = st[selectedKey] ?: WsCellStyle()
                                                        st[selectedKey] = if (act == "MERGE_CENTER") cur.copy(hAlign = WsHAlign.CENTER) else cur
                                                        s.copy(merged = s.merged.filterNot { it.contains(selectedRow, selectedCol) } + region, styles = st)
                                                    }
                                                    "MERGE_BLOCK" -> {
                                                        val region = WsMergedRegion(selectedRow, selectedCol, (selectedRow + 1).coerceAtMost(44), (selectedCol + 1).coerceAtMost(15))
                                                        s.copy(merged = s.merged.filterNot { it.contains(selectedRow, selectedCol) } + region)
                                                    }
                                                    else -> s.copy(merged = s.merged.filterNot { it.contains(selectedRow, selectedCol) })
                                                }
                                            }
                                            toast(if (act == "UNMERGE") "Unmerged" else "Cells merged")
                                        },
                                        onInsertFunction = ::insertFormulaHelper,
                                        onCondRule = { ruleType ->
                                            mutateSheet { s ->
                                                if (ruleType == null) s.copy(condRules = emptyList())
                                                else s.copy(condRules = s.condRules + WsCondRule(ruleType, colIndex = -1, threshold = 100.0))
                                            }
                                            toast(if (ruleType == null) "Conditional rules cleared" else "Applied ${ruleType.label}")
                                        },
                                        onFormatTable = { hBg, hFg, sBg ->
                                            mutateSheet { it.applyFormattedTable(hBg, hFg, sBg) }
                                            toast("Formatted as Table")
                                        },
                                        onInsertAction = { act ->
                                            when {
                                                act == "PIVOT" -> {
                                                    val labelCol = (selectedCol - 1).coerceAtLeast(0)
                                                    val pivot = currentSheet.buildPivotSheet("Pivot_${sheets.size}", labelCol, selectedCol, evaluatedValues)
                                                    sheets.add(pivot)
                                                    activeSheetIndex = sheets.lastIndex
                                                    pushWorkbook()
                                                    toast("Created Pivot sheet")
                                                }
                                                act == "TABLE" -> {
                                                    mutateSheet { it.applyFormattedTable(Color(0xFF107C41), Color.White, Color(0xFFE6F4EA)) }
                                                    toast("Table formatted with filter")
                                                }
                                                act == "PICTURE_PICK" -> photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                act == "PICTURE_BADGE" -> {
                                                    mutateSheet { it.copy(textBoxes = it.textBoxes + "🖼 Sample Image Card") }
                                                    toast("Image badge added")
                                                }
                                                act.startsWith("SHAPE:") -> {
                                                    val kind = act.removePrefix("SHAPE:")
                                                    mutateSheet { it.copy(shapes = it.shapes + WsFloatingShape("sh_${System.currentTimeMillis()}", kind, kind)) }
                                                    toast("Inserted $kind")
                                                }
                                                act == "SLICER" -> {
                                                    mutateSheet { it.copy(slicerColumn = if (it.slicerColumn == selectedCol) null else selectedCol) }
                                                    toast(if (currentSheet.slicerColumn == selectedCol) "Slicer removed" else "Slicer added for Col ${wsColLetter(selectedCol)}")
                                                }
                                                act == "SPARKLINE" -> {
                                                    val pts = (0 until selectedCol).mapNotNull { cc ->
                                                        (evaluatedValues[wsCellKey(selectedRow, cc)] ?: currentSheet.cells[wsCellKey(selectedRow, cc)])?.toFloatOrNull()
                                                    }.ifEmpty { listOf(10f, 25f, 18f, 32f, 28f, 45f) }
                                                    mutateSheet { it.copy(sparklines = it.sparklines + (selectedKey to pts)) }
                                                    toast("Sparkline added in $selectedKey")
                                                }
                                                act == "CTRL_BUTTON" || act == "CTRL_SLIDER" || act == "CTRL_SPIN" -> {
                                                    val kind = act.removePrefix("CTRL_")
                                                    mutateSheet { it.copy(formControls = it.formControls + WsFormControl("fc_${System.currentTimeMillis()}", kind, selectedKey, "$kind → $selectedKey")) }
                                                    toast("$kind linked to $selectedKey")
                                                }
                                                act == "CHECKBOX" -> {
                                                    mutateSheet { s ->
                                                        val togglingOff = selectedKey in s.checkboxes
                                                        val nextChecks = if (togglingOff) s.checkboxes - selectedKey else s.checkboxes + selectedKey
                                                        val nextCells = if (!togglingOff && s.cells[selectedKey].isNullOrBlank()) s.cells + (selectedKey to "FALSE") else s.cells
                                                        s.copy(checkboxes = nextChecks, cells = nextCells)
                                                    }
                                                }
                                                act == "LINK" -> showLinkDialog = true
                                                act == "COMMENT" -> { commentTargetKey = selectedKey; showCommentDialog = true }
                                                act == "TEXTBOX" -> showTextBoxDialog = true
                                                act == "HEADER_FOOTER" -> showHeaderFooterDialog = true
                                                act == "EQUATION" -> {
                                                    formulaText = "=SQRT(A1^2+B1^2)"
                                                    isInlineEditing = true
                                                }
                                            }
                                        },
                                        onInsertChart = { cType ->
                                            val chart = currentSheet.buildChartFromColumn(cType, selectedCol, evaluatedValues)
                                            mutateSheet { it.copy(charts = it.charts + chart) }
                                            toast("${cType.label} chart created")
                                        },
                                        onInsertSymbol = { sym ->
                                            formulaText += sym
                                            commitPendingCell()
                                            toast("Inserted $sym")
                                        },
                                        onSelectDrawTool = { activeDrawTool = it },
                                        onUpdatePageSetup = { transform -> pageSetup = pageSetup.transform() },
                                        onOpenPageSetupDialog = { showPageSetupDialog = true },
                                        onPageBreakOp = { op ->
                                            when (op) {
                                                "INSERT" -> { pageSetup = pageSetup.copy(pageBreaks = pageSetup.pageBreaks + selectedRow); viewMode = WsSheetViewMode.PAGE_BREAK; toast("Page break at row ${selectedRow + 1}") }
                                                "REMOVE" -> { pageSetup = pageSetup.copy(pageBreaks = pageSetup.pageBreaks - selectedRow); toast("Break removed") }
                                                "RESET" -> { pageSetup = pageSetup.copy(pageBreaks = emptySet()); toast("All breaks reset") }
                                            }
                                        },
                                        onPrintAreaOp = { set ->
                                            pageSetup = pageSetup.copy(printArea = if (set) "A1:${selectedKey}" else null)
                                            toast(if (set) "Print Area: A1:$selectedKey" else "Print Area cleared")
                                        },
                                        onToggleGridlines = { mutateSheet { it.copy(showGridlines = !it.showGridlines) } },
                                        onToggleHeadings = { mutateSheet { it.copy(showHeadings = !it.showHeadings) } },
                                        onToggleShowFormulas = {
                                            showFormulas = !showFormulas
                                            toast(if (showFormulas) "Showing formulas" else "Showing values")
                                        },
                                        onFormulaAction = { act ->
                                            when {
                                                act == "PICK_FUNCTION" -> showFunctionPicker = true
                                                act == "NAME_MANAGER" -> showNameManager = true
                                                act.startsWith("USE_NAME:") -> {
                                                    val n = act.removePrefix("USE_NAME:")
                                                    formulaText = if (formulaText.isEmpty()) "=$n" else "$formulaText$n"
                                                    isInlineEditing = true
                                                }
                                                act == "CREATE_FROM_HEADERS" -> {
                                                    val added = mutableMapOf<String, String>()
                                                    for (c in 0 until 16) {
                                                        val h = currentSheet.cells[wsCellKey(0, c)]?.trim()?.replace(" ", "_")
                                                        if (!h.isNullOrBlank() && h.first().isLetter()) {
                                                            added[h] = "${wsColLetter(c)}2:${wsColLetter(c)}20"
                                                        }
                                                    }
                                                    mutateSheet { it.copy(namedRanges = it.namedRanges + added) }
                                                    toast("Created ${added.size} named range(s)")
                                                }
                                                act == "TRACE_PREC" -> {
                                                    val precs = wsExtractPrecedents(currentSheet.cells[selectedKey].orEmpty())
                                                    tracePrecedents = precs
                                                    toast(if (precs.isEmpty()) "No precedents for $selectedKey" else "Tracing ${precs.size} precedent(s)")
                                                }
                                                act == "TRACE_DEP" -> {
                                                    val deps = currentSheet.findDependents(selectedKey)
                                                    traceDependents = deps
                                                    toast(if (deps.isEmpty()) "No dependents for $selectedKey" else "Tracing ${deps.size} dependent(s)")
                                                }
                                                act == "CLEAR_TRACE" -> {
                                                    tracePrecedents = emptySet()
                                                    traceDependents = emptySet()
                                                    toast("Trace highlights cleared")
                                                }
                                                act == "CHECK_ERRORS" -> showErrorCheckDialog = true
                                                act == "EVALUATE" -> showEvaluateDialog = true
                                            }
                                        },
                                        onSortColumn = { asc ->
                                            mutateSheet { it.sortByColumn(selectedCol, asc) }
                                            toast(if (asc) "Sorted ${wsColLetter(selectedCol)} A–Z" else "Sorted ${wsColLetter(selectedCol)} Z–A")
                                        },
                                        onToggleFilter = {
                                            mutateSheet { it.copy(hasFilter = !it.hasFilter, filterColumn = null, filterValue = null, filterQuery = null) }
                                        },
                                        onDataAction = { act ->
                                            when (act) {
                                                "IMPORT_CSV" -> onImportFile()
                                                "CLEAR_FILTERS" -> { mutateSheet { it.copy(filterColumn = null, filterValue = null, filterQuery = null, slicerColumn = null) }; toast("Filters cleared") }
                                                "REAPPLY_FILTER" -> { mutateSheet { it.copy(hasFilter = true) }; toast("Filters reapplied") }
                                                "ADVANCED_FILTER" -> showAdvFilterDialog = true
                                                "TEXT_TO_COLS" -> showTextToColsDialog = true
                                                "FLASH_FILL" -> {
                                                    val (next, cnt) = currentSheet.flashFillColumn(selectedCol)
                                                    if (cnt > 0) { mutateSheet { next }; toast("Flash filled $cnt row(s)") }
                                                    else toast("Add 1 example in ${selectedKey} beside source column")
                                                }
                                                "REMOVE_DUPES" -> {
                                                    val (next, cnt) = currentSheet.removeDuplicateRows()
                                                    if (cnt > 0) { mutateSheet { next }; toast("Removed $cnt duplicate row(s)") }
                                                    else toast("No duplicate rows found")
                                                }
                                                "VALIDATION" -> showValidationDialog = true
                                                "GOAL_SEEK" -> showGoalSeekDialog = true
                                                "FORECAST" -> {
                                                    val fc = currentSheet.buildForecastSheet("Forecast_${sheets.size}", selectedCol, evaluatedValues)
                                                    sheets.add(fc)
                                                    activeSheetIndex = sheets.lastIndex
                                                    pushWorkbook()
                                                    toast("Forecast sheet created")
                                                }
                                                "GROUP" -> {
                                                    val rng = (selectedRow..(selectedRow + 3).coerceAtMost(44)).toSet()
                                                    mutateSheet { it.copy(groupedRows = it.groupedRows + rng) }
                                                    toast("Grouped rows ${selectedRow + 1}–${(selectedRow + 4).coerceAtMost(45)}")
                                                }
                                                "UNGROUP" -> { mutateSheet { it.copy(groupedRows = emptySet(), groupCollapsed = false) }; toast("Ungrouped rows") }
                                                "SUBTOTAL" -> {
                                                    val range = currentSheet.autoDetectRange(selectedRow, selectedCol, evaluatedValues)
                                                    val targetRow = (currentSheet.cells.keys.mapNotNull { wsParseCellKey(it)?.first }.maxOrNull() ?: 0) + 1
                                                    val key = wsCellKey(targetRow, selectedCol)
                                                    mutateSheet { s ->
                                                        s.copy(
                                                            cells = s.cells + (key to "=SUM($range)") + (wsCellKey(targetRow, (selectedCol - 1).coerceAtLeast(0)) to "Subtotal"),
                                                            styles = s.styles + (key to WsCellStyle(bold = true, borderMode = WsBorderMode.THICK_BOX, fillColor = Color(0xFFF3F4F6)))
                                                        )
                                                    }
                                                    toast("Subtotal inserted at $key")
                                                }
                                                "SHOW_DETAIL" -> { mutateSheet { it.copy(groupCollapsed = false) }; toast("Details expanded") }
                                                "HIDE_DETAIL" -> { mutateSheet { it.copy(groupCollapsed = true) }; toast("Grouped rows collapsed") }
                                                "OUTLINE_SETTINGS" -> showPageSetupDialog = true
                                                "STATS" -> {
                                                    val st = currentSheet.buildStatsSheet("Stats_${sheets.size}", selectedCol, evaluatedValues)
                                                    sheets.add(st)
                                                    activeSheetIndex = sheets.lastIndex
                                                    pushWorkbook()
                                                    toast("Descriptive Statistics sheet created")
                                                }
                                            }
                                        },
                                        onInsertRowOrCol = { op ->
                                            when (op) {
                                                "ROW_INSERT" -> { mutateSheet { it.insertRowAt(selectedRow) }; toast("Inserted row") }
                                                "ROW_DELETE" -> { mutateSheet { it.deleteRowAt(selectedRow) }; toast("Deleted row") }
                                                "COL_INSERT" -> { mutateSheet { it.insertColAt(selectedCol) }; toast("Inserted column") }
                                                "COL_DELETE" -> { mutateSheet { it.deleteColAt(selectedCol) }; toast("Deleted column") }
                                                "CLEAR_CELL" -> { mutateSheet { it.copy(cells = it.cells - selectedKey) }; formulaText = "" }
                                                "CLEAR_FORMAT" -> { mutateSheet { it.copy(styles = it.styles - selectedKey) }; toast("Formatting cleared") }
                                                "SHEET_INSERT" -> {
                                                    val nextIdx = sheets.size + 1
                                                    sheets.add(WsSheetData("s_$nextIdx", "Sheet$nextIdx"))
                                                    activeSheetIndex = sheets.lastIndex
                                                    pushWorkbook()
                                                }
                                            }
                                        },
                                        onCellFormatAction = { act ->
                                            when (act) {
                                                "ROW_HEIGHT" -> showRowHeightDialog = true
                                                "COL_WIDTH" -> showColWidthDialog = true
                                                "AUTOFIT" -> { mutateSheet { it.autoFitCol(selectedCol).autoFitRow(selectedRow) }; toast("AutoFit applied") }
                                            }
                                        },
                                        onFindAction = { act ->
                                            when (act) {
                                                "FIND" -> { findStartReplace = false; showFindDialog = true }
                                                "REPLACE" -> { findStartReplace = true; showFindDialog = true }
                                                "GOTO" -> toast("Tap the Name Box ($selectedKey) to jump")
                                            }
                                        }
                                    )
                                }

                                WsFormulaBar(
                                    cellAddress = selectedKey,
                                    formulaText = formulaText,
                                    onFormulaChange = { formulaText = it },
                                    onCommit = { commitPendingCell(); keyboard?.hide() },
                                    onCancel = { formulaText = currentSheet.cells[selectedKey].orEmpty(); isInlineEditing = false; keyboard?.hide() },
                                    onInsertFx = { showFunctionPicker = true },
                                    onJumpToCell = { addr ->
                                        wsParseCellKey(addr)?.let { (r, c) -> selectCell(r, c) }
                                    }
                                )

                                // Interactive Slicer Chip Bar (real live filtering!)
                                currentSheet.slicerColumn?.let { sCol ->
                                    val uniques = currentSheet.uniqueValuesInCol(sCol, evaluatedValues)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.surfaceBg)
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Slicer ${wsColLetter(sCol)}:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.sheetsGreen)
                                        Text(
                                            "All",
                                            fontSize = 11.sp,
                                            color = if (currentSheet.filterValue == null) Color.White else palette.textPrimary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (currentSheet.filterValue == null) palette.sheetsGreen else palette.hoverBg)
                                                .clickable { mutateSheet { it.copy(filterValue = null) } }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                        uniques.forEach { v ->
                                            val act = currentSheet.filterValue == v
                                            Text(
                                                v,
                                                fontSize = 11.sp,
                                                color = if (act) Color.White else palette.textPrimary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (act) palette.sheetsGreen else palette.hoverBg)
                                                    .clickable { mutateSheet { it.copy(filterColumn = sCol, filterValue = v) } }
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Icon(Icons.Outlined.Close, contentDescription = "Close slicer", tint = palette.textMuted, modifier = Modifier.size(16.dp).clickable {
                                            mutateSheet { it.copy(slicerColumn = null, filterValue = null) }
                                        })
                                    }
                                }

                                // Live Embedded Floating Chart Cards
                                currentSheet.charts.forEach { chart ->
                                    WsChartCard(
                                        chart = chart,
                                        onChangeType = { newType ->
                                            mutateSheet { s ->
                                                s.copy(charts = s.charts.map { if (it.id == chart.id) it.copy(type = newType) else it })
                                            }
                                        },
                                        onClose = { mutateSheet { s -> s.copy(charts = s.charts.filterNot { it.id == chart.id }) } }
                                    )
                                }

                                // Floating Shapes, Text Boxes & Interactive Form Controls
                                if (currentSheet.shapes.isNotEmpty() || currentSheet.textBoxes.isNotEmpty() || currentSheet.formControls.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.surfaceBg)
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        currentSheet.shapes.forEach { sh ->
                                            Row(
                                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(sh.colorHex).copy(alpha = 0.16f)).border(0.8.dp, Color(sh.colorHex), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(sh.label, fontSize = 11.sp, color = palette.textPrimary)
                                                Icon(Icons.Outlined.Close, contentDescription = "Remove shape", tint = palette.textMuted, modifier = Modifier.size(12.dp).clickable { mutateSheet { s -> s.copy(shapes = s.shapes.filterNot { it.id == sh.id }) } })
                                            }
                                        }
                                        currentSheet.textBoxes.forEachIndexed { idx, txt ->
                                            Row(
                                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(palette.hoverBg).border(0.7.dp, palette.divider, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(txt, fontSize = 11.sp, color = palette.textPrimary)
                                                Icon(Icons.Outlined.Close, contentDescription = "Remove note", tint = palette.textMuted, modifier = Modifier.size(12.dp).clickable { mutateSheet { s -> s.copy(textBoxes = s.textBoxes.filterIndexed { i, _ -> i != idx }) } })
                                            }
                                        }
                                        currentSheet.formControls.forEach { fc ->
                                            val curVal = currentSheet.cells[fc.targetCell]?.toFloatOrNull() ?: 0f
                                            Row(
                                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(palette.sheetsPillBg).padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text("${fc.targetCell}:", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = palette.sheetsGreen)
                                                when (fc.kind) {
                                                    "SLIDER" -> Slider(
                                                        value = curVal.coerceIn(fc.minVal, fc.maxVal),
                                                        onValueChange = { nv ->
                                                            mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv.roundToInt().toString())) }
                                                            if (fc.targetCell == selectedKey) formulaText = nv.roundToInt().toString()
                                                        },
                                                        valueRange = fc.minVal..fc.maxVal,
                                                        modifier = Modifier.width(84.dp),
                                                        colors = SliderDefaults.colors(thumbColor = palette.sheetsGreen, activeTrackColor = palette.sheetsGreen)
                                                    )
                                                    else -> {
                                                        Text("-", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.sheetsGreen, modifier = Modifier.clickable {
                                                            val nv = (curVal - 1f).roundToInt().toString()
                                                            mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv)) }
                                                            if (fc.targetCell == selectedKey) formulaText = nv
                                                        }.padding(horizontal = 4.dp))
                                                        Text(curVal.roundToInt().toString(), fontSize = 11.sp, color = palette.textPrimary)
                                                        Text("+", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.sheetsGreen, modifier = Modifier.clickable {
                                                            val nv = (curVal + 1f).roundToInt().toString()
                                                            mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv)) }
                                                            if (fc.targetCell == selectedKey) formulaText = nv
                                                        }.padding(horizontal = 4.dp))
                                                    }
                                                }
                                                Icon(Icons.Outlined.Close, contentDescription = "Remove control", tint = palette.textMuted, modifier = Modifier.size(12.dp).clickable { mutateSheet { s -> s.copy(formControls = s.formControls.filterNot { it.id == fc.id }) } })
                                            }
                                        }
                                    }
                                }

                                WsSheetsGrid(
                                    sheet = currentSheet,
                                    evaluatedValues = evaluatedValues,
                                    pageSetup = pageSetup,
                                    selectedRow = selectedRow,
                                    selectedCol = selectedCol,
                                    selectedFullRow = selectedFullRow,
                                    selectedFullCol = selectedFullCol,
                                    selectAll = selectAll,
                                    precedents = tracePrecedents,
                                    dependents = traceDependents,
                                    liveFormulaText = formulaText,
                                    isInlineEditing = isInlineEditing,
                                    showFormulas = showFormulas,
                                    zoomPercent = zoomPercent,
                                    viewMode = viewMode,
                                    activeDrawTool = activeDrawTool,
                                    onSelectCell = ::selectCell,
                                    onStartInlineEdit = { r, c -> selectCell(r, c); isInlineEditing = true },
                                    onInlineTextChange = { formulaText = it },
                                    onCommitInlineEdit = { commitPendingCell(); selectCell((selectedRow + 1).coerceAtMost(44), selectedCol) },
                                    onSetCellValueDirect = { r, c, v ->
                                        val k = wsCellKey(r, c)
                                        mutateSheet { s -> s.copy(cells = s.cells + (k to v)) }
                                        if (k == selectedKey) formulaText = v
                                    },
                                    onOpenComment = { r, c -> commentTargetKey = wsCellKey(r, c); showCommentDialog = true },
                                    onOpenLink = { url ->
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        } catch (_: Exception) { toast("Invalid URL: $url") }
                                    },
                                    onSelectRow = { r -> commitPendingCell(); selectedRow = r; selectedFullRow = r; selectedFullCol = null; selectAll = false; customStatusMsg = null },
                                    onSelectCol = { c -> commitPendingCell(); selectedCol = c; selectedFullCol = c; selectedFullRow = null; selectAll = false; customStatusMsg = null },
                                    onSelectAll = { commitPendingCell(); selectAll = !selectAll; selectedFullRow = null; selectedFullCol = null; customStatusMsg = null },
                                    onCellAction = { action, r, c ->
                                        val k = wsCellKey(r, c)
                                        when (action) {
                                            "CUT" -> {
                                                clipboardVal = currentSheet.cells[k].orEmpty()
                                                clipboardComputed = evaluatedValues[k] ?: clipboardVal
                                                clipboardStyle = currentSheet.styles[k]
                                                mutateSheet { it.copy(cells = it.cells - k) }; formulaText = ""
                                            }
                                            "COPY" -> {
                                                clipboardVal = currentSheet.cells[k].orEmpty()
                                                clipboardComputed = evaluatedValues[k] ?: clipboardVal
                                                clipboardStyle = currentSheet.styles[k]
                                                toast("Copied $k")
                                            }
                                            "PASTE" -> {
                                                mutateSheet { s ->
                                                    val nc = s.cells.toMutableMap().apply { if (clipboardVal.isEmpty()) remove(k) else put(k, clipboardVal) }
                                                    val ns = s.styles.toMutableMap().apply { clipboardStyle?.let { put(k, it) } }
                                                    s.copy(cells = nc, styles = ns)
                                                }
                                                formulaText = clipboardVal
                                            }
                                            "CLEAR" -> { mutateSheet { it.copy(cells = it.cells - k) }; formulaText = "" }
                                            "BOLD" -> mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(bold = !cur.bold))) }
                                            "WRAP" -> mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(wrapText = !cur.wrapText))) }
                                        }
                                    },
                                    onRowAction = { action, r ->
                                        when (action) {
                                            "INSERT_ABOVE" -> { mutateSheet { it.insertRowAt(r) }; toast("Row inserted") }
                                            "INSERT_BELOW" -> { mutateSheet { it.insertRowAt(r + 1) }; toast("Row inserted below") }
                                            "DELETE" -> { mutateSheet { it.deleteRowAt(r) }; toast("Row ${r + 1} deleted") }
                                            "CLEAR" -> { mutateSheet { it.clearRowAt(r) }; formulaText = ""; toast("Row ${r + 1} cleared") }
                                            "TALLER" -> mutateSheet { s -> val cur = s.rowHeightsDp[r] ?: 24f; s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur + 8f).coerceAtMost(96f))) }
                                            "SHORTER" -> mutateSheet { s -> val cur = s.rowHeightsDp[r] ?: 24f; s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur - 8f).coerceAtLeast(18f))) }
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
                                            "WIDER" -> mutateSheet { s -> val cur = s.colWidthsDp[c] ?: 74f; s.copy(colWidthsDp = s.colWidthsDp + (c to (cur + 20f).coerceAtMost(240f))) }
                                            "NARROWER" -> mutateSheet { s -> val cur = s.colWidthsDp[c] ?: 74f; s.copy(colWidthsDp = s.colWidthsDp + (c to (cur - 20f).coerceAtLeast(44f))) }
                                            "AUTOFIT" -> { mutateSheet { it.autoFitCol(c) }; toast("Column auto-fitted") }
                                        }
                                    },
                                    onSetFilter = { col, value ->
                                        mutateSheet { it.copy(filterColumn = col, filterValue = value, filterQuery = null) }
                                    },
                                    onAddInkStroke = { stroke -> mutateSheet { it.copy(strokes = it.strokes + stroke) } },
                                    onEraseNear = { pos: Offset ->
                                        mutateSheet { s -> s.copy(strokes = s.strokes.filterNot { st -> st.points.any { (it - pos).getDistance() < 28f } }) }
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
                                    },
                                    onRenameSheet = { idx -> renameSheetIdx = idx; showRenameSheetDialog = true },
                                    onDuplicateSheet = { idx ->
                                        val src = sheets[idx]
                                        sheets.add(src.copy(id = "dup_${System.currentTimeMillis()}", name = "${src.name} Copy"))
                                        activeSheetIndex = sheets.lastIndex
                                        pushWorkbook()
                                    },
                                    onDeleteSheet = { idx ->
                                        if (sheets.size > 1) {
                                            sheets.removeAt(idx)
                                            activeSheetIndex = idx.coerceAtMost(sheets.lastIndex)
                                            pushWorkbook()
                                        }
                                    }
                                )

                                WsStatusBar(
                                    statusText = liveSelectionStatus,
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
                                    onFileClick = { backstageSection = WsBackstageSection.HOME; showBackstage = true },
                                    onSelectTab = { idx ->
                                        val chosen = WsWriterRibbonTab.entries[idx]
                                        writerTab = chosen
                                        if (chosen != WsWriterRibbonTab.DRAW) activeDrawTool = WsDrawTool.SELECT
                                    }
                                )
                                WsWriterRibbon(
                                    tab = writerTab,
                                    style = writerStyle,
                                    drawTool = activeDrawTool,
                                    onUpdateStyle = { t -> writerStyle = writerStyle.t() },
                                    onClipboard = { op ->
                                        when (op) {
                                            "COPY" -> { clipboardVal = writerBody; toast("Document copied") }
                                            "CUT" -> { clipboardVal = writerBody; writerBody = ""; onUpdateDoc(docModel.withUpdatedPlainText("")); toast("Cut to clipboard") }
                                            "PASTE" -> { writerBody += clipboardVal; onUpdateDoc(docModel.withUpdatedPlainText(writerBody)) }
                                        }
                                    },
                                    onInsertSnippet = { sn ->
                                        writerBody += sn
                                        onUpdateDoc(docModel.withUpdatedPlainText(writerBody))
                                    },
                                    onPickPicture = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    onSelectDrawTool = { activeDrawTool = it },
                                    onOpenWatermark = { showWatermarkDialog = true }
                                )
                                WsWriterCanvas(
                                    doc = WsWriterDoc(activeTab.fileEntry.title, writerBody),
                                    style = writerStyle,
                                    drawTool = activeDrawTool,
                                    strokes = writerStrokes,
                                    zoomPercent = zoomPercent,
                                    onAddStroke = { writerStrokes.add(it) },
                                    onEraseNear = { pos -> writerStrokes.removeAll { st -> st.points.any { (it - pos).getDistance() < 28f } } },
                                    onBodyChange = {
                                        writerBody = it
                                        onUpdateDoc(docModel.withUpdatedPlainText(it))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                WsStatusBar(
                                    statusText = "${writerBody.split(Regex("\\s+")).count { it.isNotBlank() }} words • ${writerStyle.paperSize} ${writerStyle.orientation}",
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
                                    onFileClick = { backstageSection = WsBackstageSection.HOME; showBackstage = true },
                                    onSelectTab = { idx ->
                                        val chosen = WsSlidesRibbonTab.entries[idx]
                                        slidesTab = chosen
                                        if (chosen != WsSlidesRibbonTab.DRAW) activeDrawTool = WsDrawTool.SELECT
                                    }
                                )
                                WsSlidesRibbon(
                                    tab = slidesTab,
                                    drawTool = activeDrawTool,
                                    transition = slideTransition,
                                    canDeleteSlide = slideItems.size > 1,
                                    onAddSlide = {
                                        slideItems.add(WsSlideItem("Slide ${slideItems.size + 1}", "Add content"))
                                        activeSlideIndex = slideItems.lastIndex
                                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                    },
                                    onDuplicateSlide = {
                                        val cur = slideItems[activeSlideIndex]
                                        slideItems.add(activeSlideIndex + 1, cur.copy(title = "${cur.title} (Copy)"))
                                        activeSlideIndex += 1
                                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                    },
                                    onDeleteSlide = {
                                        if (slideItems.size > 1) {
                                            slideItems.removeAt(activeSlideIndex)
                                            activeSlideIndex = activeSlideIndex.coerceAtMost(slideItems.lastIndex)
                                            onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                        }
                                    },
                                    onAddTextBox = {
                                        val cur = slideItems[activeSlideIndex]
                                        slideItems[activeSlideIndex] = cur.copy(extraNotes = cur.extraNotes + "Key point ${cur.extraNotes.size + 1}")
                                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                    },
                                    onAddShape = { sh ->
                                        val cur = slideItems[activeSlideIndex]
                                        slideItems[activeSlideIndex] = cur.copy(shapes = cur.shapes + sh)
                                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                    },
                                    onAddTable = {
                                        val cur = slideItems[activeSlideIndex]
                                        slideItems[activeSlideIndex] = cur.copy(tableSummary = "Item | Q1 | Q2\nSales | 40 | 65")
                                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                    },
                                    onPickPicture = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    onSelectDrawTool = { activeDrawTool = it },
                                    onApplyTheme = { bg, fg, ac ->
                                        for (i in slideItems.indices) {
                                            slideItems[i] = slideItems[i].copy(bgHex = bg, textHex = fg, accentHex = ac)
                                        }
                                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                    },
                                    onSetTransition = { slideTransition = it; toast("Transition: ${it.label}") },
                                    onStartSlideshow = { showSlideshow = true }
                                )
                                WsSlidesCanvas(
                                    slides = slideItems,
                                    activeIndex = activeSlideIndex,
                                    transition = slideTransition,
                                    drawTool = activeDrawTool,
                                    strokes = slideStrokes,
                                    onAddStroke = { slideStrokes.add(it) },
                                    onEraseNear = { pos -> slideStrokes.removeAll { st -> st.points.any { (it - pos).getDistance() < 28f } } },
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
                                    statusText = "Slide ${activeSlideIndex + 1} of ${slideItems.size} • ${slideTransition.label}",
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

        // ---------- All Interactive Desktop Office Dialogs ----------
        if (showPageSetupDialog) {
            WsPageSetupDialog(pageSetup, { showPageSetupDialog = false }) {
                pageSetup = it; showPageSetupDialog = false; toast("Page Setup applied (${it.marginPreset})")
            }
        }
        if (showFindDialog) {
            WsFindReplaceDialog(
                sheet = currentSheet,
                initialTabReplace = findStartReplace,
                onDismiss = { showFindDialog = false },
                onJumpToMatch = { r, c -> selectCell(r, c) },
                onReplaceOne = { key, find, repl ->
                    mutateSheet { s -> s.copy(cells = s.cells + (key to s.cells[key].orEmpty().replace(find, repl, ignoreCase = true))) }
                    formulaText = sheets[activeSheetIndex].cells[selectedKey].orEmpty()
                },
                onReplaceAll = { find, repl ->
                    var count = 0
                    mutateSheet { s ->
                        val next = s.cells.mapValues { (_, v) ->
                            if (v.contains(find, ignoreCase = true)) { count++; v.replace(find, repl, ignoreCase = true) } else v
                        }
                        s.copy(cells = next)
                    }
                    formulaText = sheets[activeSheetIndex].cells[selectedKey].orEmpty()
                    toast("Replaced $count occurrence(s)")
                }
            )
        }
        if (showFunctionPicker) {
            WsInsertFunctionDialog({ showFunctionPicker = false }) { fn -> insertFormulaHelper(fn) }
        }
        if (showNameManager) {
            WsNameManagerDialog(
                namedRanges = currentSheet.namedRanges,
                defaultRef = "$selectedKey:$selectedKey",
                onDismiss = { showNameManager = false },
                onAdd = { n, r -> mutateSheet { it.copy(namedRanges = it.namedRanges + (n to r)) }; toast("Defined $n") },
                onDelete = { n -> mutateSheet { it.copy(namedRanges = it.namedRanges - n) } },
                onJump = { ref -> wsParseCellKey(ref.substringBefore(":"))?.let { (r, c) -> selectCell(r, c) } }
            )
        }
        if (showCommentDialog) {
            WsCommentDialog(
                cellKey = commentTargetKey,
                initial = currentSheet.comments[commentTargetKey].orEmpty(),
                onDismiss = { showCommentDialog = false },
                onSave = { note ->
                    mutateSheet { s ->
                        val nc = if (note.isEmpty()) s.comments - commentTargetKey else s.comments + (commentTargetKey to note)
                        s.copy(comments = nc)
                    }
                }
            )
        }
        if (showLinkDialog) {
            WsHyperlinkDialog(
                cellKey = selectedKey,
                initialText = currentSheet.cells[selectedKey].orEmpty(),
                initialUrl = currentSheet.links[selectedKey].orEmpty(),
                onDismiss = { showLinkDialog = false },
                onSave = { lbl, url ->
                    mutateSheet { s -> s.copy(cells = s.cells + (selectedKey to lbl), links = s.links + (selectedKey to url)) }
                    formulaText = lbl
                }
            )
        }
        if (showRowHeightDialog) {
            WsRowColSizeDialog("Row ${selectedRow + 1} Height", currentSheet.rowHeightsDp[selectedRow] ?: 24f, { showRowHeightDialog = false }) { h ->
                mutateSheet { it.copy(rowHeightsDp = it.rowHeightsDp + (selectedRow to h.coerceIn(18f, 120f))) }
            }
        }
        if (showColWidthDialog) {
            WsRowColSizeDialog("Column ${wsColLetter(selectedCol)} Width", currentSheet.colWidthsDp[selectedCol] ?: 74f, { showColWidthDialog = false }) { w ->
                mutateSheet { it.copy(colWidthsDp = it.colWidthsDp + (selectedCol to w.coerceIn(44f, 260f))) }
            }
        }
        if (showValidationDialog) {
            WsDataValidationDialog(selectedKey, currentSheet.validations[selectedKey], { showValidationDialog = false }) { rule ->
                mutateSheet { s ->
                    s.copy(validations = if (rule == null) s.validations - selectedKey else s.validations + (selectedKey to rule))
                }
                toast(if (rule == null) "Validation cleared" else "Validation applied to $selectedKey")
            }
        }
        if (showGoalSeekDialog) {
            WsGoalSeekDialog(selectedKey, { showGoalSeekDialog = false }) { fKey, target, iKey ->
                val solved = currentSheet.solveGoalSeek(fKey, iKey, target)
                if (solved != null) {
                    mutateSheet { s -> s.copy(cells = s.cells + (iKey to solved.toString())) }
                    if (iKey == selectedKey) formulaText = solved.toString()
                    toast("Goal Seek set $iKey = $solved")
                } else {
                    toast("Ensure $fKey is a formula referencing $iKey")
                }
            }
        }
        if (showTextToColsDialog) {
            WsTextToColumnsDialog(wsColLetter(selectedCol), { showTextToColsDialog = false }) { delim ->
                val (next, cnt) = currentSheet.textToColumns(selectedCol, delim)
                mutateSheet { next }
                toast("Split $cnt row(s)")
            }
        }
        if (showAdvFilterDialog) {
            WsAdvancedFilterDialog(wsColLetter(selectedCol), currentSheet.filterQuery.orEmpty(), { showAdvFilterDialog = false }) { q ->
                mutateSheet { it.copy(hasFilter = q.isNotBlank(), filterColumn = if (q.isNotBlank()) selectedCol else null, filterQuery = q.ifBlank { null }) }
            }
        }
        if (showHeaderFooterDialog) {
            WsHeaderFooterDialog(currentSheet.headerText, currentSheet.footerText, { showHeaderFooterDialog = false }) { h, f ->
                mutateSheet { it.copy(headerText = h, footerText = f) }
                viewMode = WsSheetViewMode.PAGE_LAYOUT
            }
        }
        if (showEvaluateDialog) {
            val raw = currentSheet.cells[selectedKey].orEmpty()
            val ev = evaluatedValues[selectedKey] ?: raw
            WsEvaluateFormulaDialog(selectedKey, raw, ev, wsExtractPrecedents(raw)) { showEvaluateDialog = false }
        }
        if (showErrorCheckDialog) {
            val errs = wsFindFormulaErrors(currentSheet, evaluatedValues)
            WsErrorCheckDialog(errs, { showErrorCheckDialog = false }) { key ->
                wsParseCellKey(key)?.let { (r, c) -> selectCell(r, c) }
            }
        }
        if (showTextBoxDialog) {
            WsSingleTextDialog("Insert Text Box", "Note text", "", { showTextBoxDialog = false }) { txt ->
                if (txt.isNotBlank()) {
                    if (activeSuite == WsSuiteApp.SHEETS) {
                        mutateSheet { it.copy(textBoxes = it.textBoxes + txt) }
                    } else if (activeSuite == WsSuiteApp.WRITER) {
                        writerBody += "\n[Note: $txt]\n"
                        onUpdateDoc(docModel.withUpdatedPlainText(writerBody))
                    } else {
                        val cur = slideItems[activeSlideIndex]
                        slideItems[activeSlideIndex] = cur.copy(extraNotes = cur.extraNotes + txt)
                        onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                    }
                }
            }
        }
        if (showRenameSheetDialog) {
            val curName = sheets.getOrNull(renameSheetIdx)?.name.orEmpty()
            WsSingleTextDialog("Rename Sheet", "Sheet name", curName, { showRenameSheetDialog = false }) { newName ->
                if (newName.isNotBlank()) {
                    sheets[renameSheetIdx] = sheets[renameSheetIdx].copy(name = newName)
                    pushWorkbook()
                }
            }
        }
        if (showSaveAsDialog) {
            WsSingleTextDialog("Save As / Rename Document", "Document title", activeTab.fileEntry.title, { showSaveAsDialog = false }) { newTitle ->
                if (newTitle.isNotBlank()) {
                    onRenameActiveDoc(newTitle)
                    onSaveNow()
                    showBackstage = false
                    toast("Saved as $newTitle")
                }
            }
        }
        if (showWatermarkDialog) {
            WsSingleTextDialog("Page Watermark", "Watermark text (blank to clear)", writerStyle.watermark, { showWatermarkDialog = false }) { wm ->
                writerStyle = writerStyle.copy(watermark = wm)
            }
        }
        if (showSlideshow) {
            WsSlideshowPlayer(slideItems, slideTransition) { showSlideshow = false }
        }
    }
}
