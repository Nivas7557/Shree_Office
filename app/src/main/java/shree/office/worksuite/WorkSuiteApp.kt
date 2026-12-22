package shree.office.worksuite

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import android.app.Activity
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.DisposableEffect
import shree.office.engine.AiCopilotEngine
import shree.office.engine.FormulaEngine
import shree.office.engine.PrintEngine
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocComment
import shree.office.model.DocDocument
import shree.office.model.DocRevision
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.model.RibbonDockPosition
import shree.office.model.SheetWorkbook
import shree.office.model.SlideDeck
import shree.office.model.SuiteRibbonConfig
import shree.office.model.TextFormatStyle
import shree.office.model.WorkspaceRibbonMode
import shree.office.model.newUid
import shree.office.engine.AiChatMessage
import shree.office.engine.AiSheetAction
import shree.office.engine.AiDocAction
import shree.office.engine.SpreadsheetUtils
import shree.office.ui.components.AiEngineInteractivePanel
import shree.office.ui.components.DocsAiCopilotDialog
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.SheetAiCopilotDialog
import shree.office.ui.components.SlidesAiCopilotDialog
import shree.office.ui.components.WsAiFloatingFab
import shree.office.ui.components.twoFingerPinchZoom
import shree.office.ui.screens.PdfViewerArea
import shree.office.ui.theme.LocalCrystalTheme
import java.util.Locale
import kotlin.math.roundToInt

// Complete, zero-dummy WorkSuite Desktop Editor Host connected to Shree Office's
// 190+ FormulaEngine, live file persistence, Undo/Redo, Photo Picker, and Glossy themes!
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkSuiteEditorHost(
    openTabs: List<OpenTab>,
    activeTab: OpenTab,
    recentFiles: List<FileEntry> = emptyList(),
    autoSave: Boolean,
    isDark: Boolean,
    excelRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(mode = WorkspaceRibbonMode.PRO),
    wordRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(mode = WorkspaceRibbonMode.PRO),
    ribbonDockPosition: RibbonDockPosition = RibbonDockPosition.TOP,
    onToggleRibbonDock: () -> Unit = {},
    onHomeClick: () -> Unit,
    onSelectTab: (String) -> Unit,
    onOpenFileEntry: (FileEntry) -> Unit = {},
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
    onShareFile: () -> Unit = onShare,
    onSavePdf: (() -> Unit)? = null,
    onExportDocFormat: (format: String, includeHeaderFooter: Boolean, includeComments: Boolean) -> Unit = { fmt, _, _ ->
        if (fmt.equals("PDF", true)) onShare() else onShareFile()
    },
    onSaveDocFormat: (format: String, mime: String, ext: String, includeHeaderFooter: Boolean, includeComments: Boolean) -> Unit = { fmt, _, _, _, _ ->
        if (fmt.equals("PDF", true)) onSavePdf?.invoke()
    },
    onUpdateWorkbook: (SheetWorkbook) -> Unit,
    onUpdateDoc: (DocDocument) -> Unit,
    onUpdateSlides: (SlideDeck) -> Unit,
    onCreateSlidesDeck: (String, SlideDeck) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val isImeOpen = WindowInsets.isImeVisible
    val crystal = LocalCrystalTheme.current
    val palette = remember(crystal) { wsPaletteFromCrystal(crystal) }

    val activeSuite = when (activeTab.type) {
        OfficeFileType.DOC -> WsSuiteApp.WRITER
        OfficeFileType.SLIDE -> WsSuiteApp.SLIDES
        OfficeFileType.PDF -> WsSuiteApp.PDF
        else -> WsSuiteApp.SHEETS
    }

    var showBackstage by remember { mutableStateOf(false) }
    var backstageSection by remember { mutableStateOf(WsBackstageSection.RECENT) }
    var sheetsTab by remember { mutableStateOf(WsSheetsRibbonTab.HOME) }
    val visibleSheetsTabs = remember(excelRibbonConfig) { wsSheetsVisibleTabs(excelRibbonConfig) }
    LaunchedEffect(visibleSheetsTabs) {
        if (sheetsTab !in visibleSheetsTabs) {
            sheetsTab = visibleSheetsTabs.firstOrNull() ?: WsSheetsRibbonTab.HOME
        }
    }
    var writerTab by remember { mutableStateOf(WsWriterRibbonTab.HOME) }
    var slidesTab by remember { mutableStateOf(WsSlidesRibbonTab.HOME) }
    var ribbonPinned by remember { mutableStateOf(true) }
    var transientRibbonOpen by remember { mutableStateOf(false) }

    // Sheets live state synced with activeTab.sheetWorkbook (including workbook namedRanges)
    val wb = activeTab.sheetWorkbook ?: SheetWorkbook()
    val sheets = remember(activeTab.tabId) {
        mutableStateListOf<WsSheetData>().apply {
            addAll(wb.sheets.map { it.toWsSheetData(wb.namedRanges) }.ifEmpty { listOf(WsSheetData("s1", "Sheet1")) })
        }
    }
    var activeSheetIndex by remember(activeTab.tabId) {
        mutableIntStateOf(wb.activeSheetIndex.coerceIn(0, (sheets.size - 1).coerceAtLeast(0)))
    }
    var selectedRow by remember(activeTab.tabId) { mutableIntStateOf(0) }
    var selectedCol by remember(activeTab.tabId) { mutableIntStateOf(0) }
    var selectedRowRange by remember(activeTab.tabId) { mutableStateOf<IntRange?>(null) }
    var selectedColRange by remember(activeTab.tabId) { mutableStateOf<IntRange?>(null) }
    var selectedCellRange by remember(activeTab.tabId) { mutableStateOf<WsCellRange?>(null) }
    val selectedFullRow = selectedRowRange?.first
    val selectedFullCol = selectedColRange?.first
    var selectAll by remember(activeTab.tabId) { mutableStateOf(false) }
    var isInlineEditing by remember(activeTab.tabId) { mutableStateOf(false) }

    val currentSheet = sheets.getOrElse(activeSheetIndex) { sheets.first() }
    val selectedKey = wsCellKey(selectedRow, selectedCol)
    var formulaText by remember(activeTab.tabId) { mutableStateOf(currentSheet.cells[selectedKey].orEmpty()) }

    // Incremental DAG-backed 190+ formula engine: recalculates only changed cells + topological dependents
    val incrementalEvaluator = remember(activeTab.tabId) { WsIncrementalFormulaEvaluator() }
    val evaluatedValues = remember(sheets.toList(), activeSheetIndex, currentSheet.namedRanges) {
        val tempWb = wb.updateFromWsSheets(sheets.toList(), activeSheetIndex)
        incrementalEvaluator.evaluate(
            workbook = tempWb,
            sheetIndex = activeSheetIndex,
            cells = currentSheet.cells,
            namedRanges = currentSheet.namedRanges
        )
    }

    // Re-sync when Undo/Redo changes activeTab.sheetWorkbook externally (all sheet items now persist end-to-end)
    LaunchedEffect(activeTab.sheetWorkbook) {
        val nextWb = activeTab.sheetWorkbook ?: return@LaunchedEffect
        val mapped = nextWb.sheets.map { it.toWsSheetData(nextWb.namedRanges) }
        if (mapped.isNotEmpty() && mapped != sheets.toList()) {
            sheets.clear()
            sheets.addAll(mapped)
            activeSheetIndex = nextWb.activeSheetIndex.coerceIn(0, sheets.lastIndex)
            formulaText = sheets[activeSheetIndex].cells[wsCellKey(selectedRow, selectedCol)].orEmpty()
            isInlineEditing = false
            selectedCellRange = null
        }
    }

    var clipboardVal by remember { mutableStateOf("") }
    var clipboardComputed by remember { mutableStateOf("") }
    var clipboardStyle by remember { mutableStateOf<WsCellStyle?>(null) }
    var sheetFormatPainterStyle by remember(activeTab.tabId) { mutableStateOf<WsCellStyle?>(null) }
    // Remember the last inserted row/column count independently for each sheet tab
    val lastInsertRowCounts = remember(activeTab.tabId) { mutableStateMapOf<String, Int>() }
    val lastInsertColCounts = remember(activeTab.tabId) { mutableStateMapOf<String, Int>() }

    // Persistent multi-turn AI Copilot conversation histories scoped to this open tab
    val sheetChatMessages = remember(activeTab.tabId) { mutableStateListOf<AiChatMessage>() }
    val docsChatMessages = remember(activeTab.tabId) { mutableStateListOf<AiChatMessage>() }
    val slidesChatMessages = remember(activeTab.tabId) { mutableStateListOf<AiChatMessage>() }

    var activeDrawTool by remember { mutableStateOf(WsDrawTool.SELECT) }
    var viewMode by remember { mutableStateOf(WsSheetViewMode.NORMAL) }
    var zoomPercent by remember { mutableIntStateOf(100) }
    var showFormulas by remember { mutableStateOf(false) }
    val pageSetup = currentSheet.pageSetup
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
    var linkTargetKey by remember { mutableStateOf<String?>(null) }
    var showFormatCellsDialog by remember { mutableStateOf(false) }
    var formatCellsTarget by remember { mutableStateOf(0 to 0) }
    var escDismissSignal by remember { mutableIntStateOf(0) }
    var isSheetContextMenuOpen by remember { mutableStateOf(false) }
    var isFormulaBarFocused by remember { mutableStateOf(false) }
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
    var showMasterCommands by remember { mutableStateOf(false) }
    var showGoToDialog by remember { mutableStateOf(false) }
    var showSlideSearchDialog by remember { mutableStateOf(false) }
    var showAiCopilot by remember { mutableStateOf(false) }
    var showAiEngineModal by remember { mutableStateOf(false) }
    var slidesViewMode by remember(activeTab.tabId) { mutableStateOf(WsSlidesViewMode.NORMAL) }

    // Rich desktop document editor state (zero plain-text flattening)
    val docModel = activeTab.docDocument ?: DocDocument()
    var activeBlockIndex by remember(activeTab.tabId) { mutableIntStateOf(0) }
    var writerViewMode by remember(activeTab.tabId) { mutableStateOf(WsWriterViewMode.PRINT_LAYOUT) }
    var writerShowRuler by remember(activeTab.tabId) { mutableStateOf(true) }
    var writerShowMarks by remember(activeTab.tabId) { mutableStateOf(false) }
    var writerZoomPercent by remember(activeTab.tabId) { mutableIntStateOf(100) } // 100 = auto-fit desktop page width!
    var writerCurrentPage by remember(activeTab.tabId) { mutableIntStateOf(1) }
    var writerTotalPages by remember(activeTab.tabId) { mutableIntStateOf(1) }
    var writerJumpPage by remember(activeTab.tabId) { mutableStateOf<Int?>(null) }
    var writerDrawKind by remember(activeTab.tabId) { mutableStateOf(WsWriterDrawKind.SELECT) }
    var writerDrawColorHex by remember(activeTab.tabId) { mutableStateOf("#185ABD") }
    var writerDrawWidthPt by remember(activeTab.tabId) { mutableStateOf(2.6f) }
    var writerSearchQuery by remember(activeTab.tabId) { mutableStateOf("") }
    var writerFormatPainter by remember(activeTab.tabId) { mutableStateOf<TextFormatStyle?>(null) }
    var writerDialog by remember(activeTab.tabId) { mutableStateOf<String?>(null) }
    var writerClipboardBlock by remember(activeTab.tabId) { mutableStateOf<DocBlock?>(null) }
    var writerSelection by remember(activeTab.tabId) { mutableStateOf(TextRange.Zero) }
    var showPrintPreview by remember { mutableStateOf(false) }
    var showDocExportDialog by remember { mutableStateOf(false) }

    val safeBlockIdx = activeBlockIndex.coerceIn(0, (docModel.blocks.size - 1).coerceAtLeast(0))
    val activeWriterBlock = docModel.blocks.getOrElse(safeBlockIdx) { DocBlock() }

    // Real Android TextToSpeech for Review -> Read Aloud (using local engine ref to avoid synchronous init race)
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) engine?.language = Locale.getDefault()
        }
        ttsEngine = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    // Real Android Speech-to-Text Dictation for Home -> Voice
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                val list = docModel.blocks.toMutableList()
                val cur = list.getOrElse(safeBlockIdx) { DocBlock() }
                val merged = if (cur.text.isBlank()) spoken else "${cur.text} $spoken"
                if (list.isEmpty()) list.add(cur.copy(text = merged)) else list[safeBlockIdx] = cur.copy(text = merged)
                onUpdateDoc(docModel.copy(blocks = list))
                Toast.makeText(context, "Dictated: $spoken", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val slideDeck = activeTab.slideDeck ?: SlideDeck(slides = listOf())
    val slideItems = remember(activeTab.tabId) {
        mutableStateListOf<WsSlideItem>().apply { addAll(slideDeck.toWsSlides()) }
    }
    var activeSlideIndex by remember(activeTab.tabId) {
        mutableIntStateOf(slideDeck.activeSlideIndex.coerceIn(0, (slideItems.size - 1).coerceAtLeast(0)))
    }
    val slideTransition = slideItems.getOrElse(activeSlideIndex) { WsSlideItem() }.transition
    var slideZoomPercent by remember(activeTab.tabId) { mutableIntStateOf(100) }
    val slideStrokes = remember(activeTab.tabId) {
        mutableStateListOf<WsInkStroke>().apply { addAll(slideDeck.extractWsInkStrokes()) }
    }
    LaunchedEffect(activeTab.slideDeck) {
        val nextDeck = activeTab.slideDeck ?: return@LaunchedEffect
        val mapped = nextDeck.toWsSlides()
        val mappedStrokes = nextDeck.extractWsInkStrokes()
        if (mapped != slideItems.toList()) {
            slideItems.clear()
            slideItems.addAll(mapped)
            activeSlideIndex = nextDeck.activeSlideIndex.coerceIn(0, (slideItems.size - 1).coerceAtLeast(0))
        }
        if (mappedStrokes != slideStrokes.toList()) {
            slideStrokes.clear()
            slideStrokes.addAll(mappedStrokes)
        }
    }

    fun toast(msg: String) {
        customStatusMsg = msg
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    fun mutateDoc(summary: String? = null, transform: (DocDocument) -> DocDocument) {
        val next = transform(docModel)
        val withRev = if (next.trackChangesEnabled && summary != null) {
            next.copy(revisions = (next.revisions + DocRevision(summary = summary)).takeLast(40))
        } else next
        onUpdateDoc(withRev)
    }

    fun pushWorkbook() {
        onUpdateWorkbook(wb.updateFromWsSheets(sheets.toList(), activeSheetIndex))
    }

    fun mutateSheet(transform: (WsSheetData) -> WsSheetData) {
        val next = transform(sheets[activeSheetIndex])
        sheets[activeSheetIndex] = next
        pushWorkbook()
    }

    fun mutatePageSetup(transform: (WsPageSetup) -> WsPageSetup) {
        mutateSheet { s -> s.copy(pageSetup = transform(s.pageSetup)) }
    }

    // Enforce active sheet protection before cell/structure mutations
    fun guardEditable(): Boolean {
        if (currentSheet.isProtected) {
            toast("Sheet is protected — unprotect in Review tab to edit")
            return false
        }
        return true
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
                    mutateDoc("Inserted image") { d ->
                        val next = d.blocks.toMutableList()
                        val ins = (safeBlockIdx + 1).coerceIn(0, next.size)
                        next.add(ins, DocBlock(type = DocBlockType.IMAGE, text = uri.lastPathSegment ?: "Inserted Photo", imageUri = uri.toString()))
                        d.copy(blocks = next)
                    }
                    activeBlockIndex = safeBlockIdx + 1
                    toast("Image inserted")
                }
                WsSuiteApp.SLIDES -> {
                    val idx = activeSlideIndex.coerceIn(0, slideItems.lastIndex)
                    slideItems[idx] = slideItems[idx].copy(pictureUri = uri.toString(), shapes = slideItems[idx].shapes + "📷 Photo")
                    onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex).withUpdatedWsInkStrokes(slideStrokes.toList()))
                    toast("Image added to slide")
                }
                WsSuiteApp.PDF -> { /* Read-only PDF mode */ }
            }
        }
    }

    fun commitPendingCell(row: Int = selectedRow, col: Int = selectedCol) {
        val key = wsCellKey(row, col)
        val latest = sheets.getOrElse(activeSheetIndex) { sheets.first() }
        val existing = latest.cells[key].orEmpty()
        if (formulaText != existing && latest.isProtected) {
            formulaText = existing
            isInlineEditing = false
            toast("Sheet is protected — unprotect in Review tab to edit")
            return
        }
        val rule = latest.validations[key]
        if (rule?.type == "NUMBER" && formulaText.isNotBlank()) {
            val v = formulaText.toDoubleOrNull()
            if (v == null || (rule.minVal != null && v < rule.minVal) || (rule.maxVal != null && v > rule.maxVal)) {
                toast("Invalid value (allowed ${rule.minVal ?: "-∞"}..${rule.maxVal ?: "∞"})")
                return
            }
        }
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
        val latest = sheets.getOrElse(activeSheetIndex) { sheets.first() }
        val maxR = (latest.effectiveRowCount() - 1).coerceAtLeast(0)
        val maxC = (latest.effectiveColCount() - 1).coerceAtLeast(0)
        selectedRow = r.coerceIn(0, maxR)
        selectedCol = c.coerceIn(0, maxC)
        selectedRowRange = null
        selectedColRange = null
        selectedCellRange = null
        selectAll = false
        customStatusMsg = null
        val targetKey = wsCellKey(selectedRow, selectedCol)
        // Apply pending single-shot Format Painter style when user taps destination cell
        val paintStyle = sheetFormatPainterStyle
        if (paintStyle != null && !latest.isProtected) {
            mutateSheet { s -> s.copy(styles = s.styles + (targetKey to paintStyle)) }
            sheetFormatPainterStyle = null
            toast("Applied format to $targetKey")
        }
        formulaText = latest.cells[targetKey].orEmpty()
    }

    fun performEscKey() {
        escDismissSignal++
        if (isInlineEditing || isFormulaBarFocused || formulaText != currentSheet.cells[selectedKey].orEmpty()) {
            formulaText = currentSheet.cells[selectedKey].orEmpty()
            isInlineEditing = false
        }
        selectedRowRange = null
        selectedColRange = null
        selectedCellRange = null
        selectAll = false
        sheetFormatPainterStyle = null
        isFormulaBarFocused = false
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    fun performTabKey() {
        val keepInlineEdit = isInlineEditing
        escDismissSignal++
        commitPendingCell()
        val maxC = (currentSheet.effectiveColCount() - 1).coerceAtLeast(0)
        val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
        val (nextR, nextC) = if (selectedCol < maxC) {
            selectedRow to (selectedCol + 1)
        } else {
            (selectedRow + 1).coerceAtMost(maxR) to 0
        }
        selectCell(nextR, nextC)
        if (keepInlineEdit && !currentSheet.isProtected) {
            isInlineEditing = true
        }
    }

    // Commits pending cell input and moves down one row (classic spreadsheet Enter behavior)
    fun performEnterKey() {
        val keepInlineEdit = isInlineEditing
        escDismissSignal++
        commitPendingCell()
        val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
        val nextR = (selectedRow + 1).coerceAtMost(maxR)
        selectCell(nextR, selectedCol)
        if (keepInlineEdit && !currentSheet.isProtected) {
            isInlineEditing = true
        }
    }

    // Copies rectangular range, row, col, or single cell into internal & Android clipboards
    fun copyCellRangeToClipboard(rng: WsCellRange) {
        val n = rng.normalized()
        val originKey = wsCellKey(n.startRow, n.startCol)
        clipboardVal = currentSheet.cells[originKey].orEmpty()
        clipboardComputed = evaluatedValues[originKey] ?: clipboardVal
        clipboardStyle = currentSheet.styles[originKey]
        val tsv = buildString {
            for (r in n.startRow..n.endRow) {
                if (r > n.startRow) append('\n')
                for (c in n.startCol..n.endCol) {
                    if (c > n.startCol) append('\t')
                    val k = wsCellKey(r, c)
                    append(evaluatedValues[k] ?: currentSheet.cells[k].orEmpty())
                }
            }
        }
        clipboardManager.setText(AnnotatedString(tsv))
        toast("Copied ${n.formatRef()}")
    }

    fun copyRowToClipboard(rowIdx: Int) {
        val maxCol = (currentSheet.cells.keys.mapNotNull { wsParseCellKey(it) }
            .filter { it.first == rowIdx }.maxOfOrNull { it.second } ?: 0).coerceAtMost(25)
        val firstPopCol = (0..maxCol).firstOrNull { !currentSheet.cells[wsCellKey(rowIdx, it)].isNullOrBlank() } ?: 0
        val seedKey = wsCellKey(rowIdx, firstPopCol)
        clipboardVal = currentSheet.cells[seedKey].orEmpty()
        clipboardComputed = evaluatedValues[seedKey] ?: clipboardVal
        clipboardStyle = currentSheet.styles[seedKey]
        val tsv = (0..maxCol).joinToString("\t") { cc ->
            val k = wsCellKey(rowIdx, cc)
            evaluatedValues[k] ?: currentSheet.cells[k].orEmpty()
        }
        clipboardManager.setText(AnnotatedString(tsv))
        toast("Copied Row ${rowIdx + 1}")
    }

    fun copyColToClipboard(colIdx: Int) {
        val maxRow = (currentSheet.cells.keys.mapNotNull { wsParseCellKey(it) }
            .filter { it.second == colIdx }.maxOfOrNull { it.first } ?: 0).coerceAtMost(60)
        val firstPopRow = (0..maxRow).firstOrNull { !currentSheet.cells[wsCellKey(it, colIdx)].isNullOrBlank() } ?: 0
        val seedKey = wsCellKey(firstPopRow, colIdx)
        clipboardVal = currentSheet.cells[seedKey].orEmpty()
        clipboardComputed = evaluatedValues[seedKey] ?: clipboardVal
        clipboardStyle = currentSheet.styles[seedKey]
        val tsv = (0..maxRow).joinToString("\n") { rr ->
            val k = wsCellKey(rr, colIdx)
            evaluatedValues[k] ?: currentSheet.cells[k].orEmpty()
        }
        clipboardManager.setText(AnnotatedString(tsv))
        toast("Copied Column ${wsColLetter(colIdx)}")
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

    val liveSelectionStatus = remember(currentSheet, selectedRow, selectedCol, selectedRowRange, selectedColRange, selectedCellRange, selectAll, evaluatedValues, customStatusMsg) {
        customStatusMsg ?: currentSheet.computeSelectionStatus(
            selectedRow = selectedRow,
            selectedCol = selectedCol,
            selectedFullRow = selectedFullRow,
            selectedFullCol = selectedFullCol,
            selectAll = selectAll,
            evaluated = evaluatedValues,
            selectedRowRange = selectedRowRange,
            selectedColRange = selectedColRange,
            selectedCellRange = selectedCellRange
        )
    }

    // Build suite-filtered recent files list combining active tabs and saved disk entries
    val recentDocs = remember(openTabs, recentFiles, activeTab.type, activeSuite) {
        fun fmtSize(bytes: Long): String = when {
            bytes >= 1024L * 1024L -> "${"%.1f".format(Locale.US, bytes / (1024.0 * 1024.0))} MB"
            bytes >= 1024L -> "${bytes / 1024L} KB"
            else -> "${bytes.coerceAtLeast(1)} B"
        }
        val openFilePaths = mutableSetOf<String>()
        val list = mutableListOf<WsRecentDoc>()
        openTabs.filter { it.type == activeTab.type }.forEach { t ->
            openFilePaths.add(t.fileEntry.path)
            list.add(
                WsRecentDoc(
                    id = t.tabId,
                    title = t.fileEntry.title,
                    suite = activeSuite,
                    subtitle = "Open tab • ${fmtSize(t.fileEntry.sizeBytes)}",
                    timestampLabel = if (t.isSleeping) "Sleeping" else "Active"
                )
            )
        }
        recentFiles.filter { it.type == activeTab.type && it.path !in openFilePaths }.forEach { entry ->
            list.add(
                WsRecentDoc(
                    id = entry.path,
                    title = entry.title,
                    suite = activeSuite,
                    subtitle = "${entry.relativeFolder.ifBlank { "Root" }} • ${fmtSize(entry.sizeBytes)}",
                    timestampLabel = "Saved",
                    fileEntry = entry
                )
            )
        }
        list
    }

    // Live metadata summary displayed inside File -> Info
    val docSummaryText = remember(activeSuite, docModel, sheets.toList(), slideItems.toList(), activeTab.fileEntry, openTabs.size) {
        val kbSize = "${(activeTab.fileEntry.sizeBytes / 1024L).coerceAtLeast(1)} KB"
        when (activeSuite) {
            WsSuiteApp.WRITER -> {
                val words = docModel.blocks.sumOf { b ->
                    b.text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                }
                "Format: ${activeTab.type.displayName}\nParagraphs: ${docModel.blocks.size} • Words: $words\nSize: $kbSize • Open Tabs: ${openTabs.size}"
            }
            WsSuiteApp.SHEETS -> {
                val cellCount = sheets.sumOf { it.cells.size }
                "Format: ${activeTab.type.displayName}\nWorksheets: ${sheets.size} • Populated Cells: $cellCount\nSize: $kbSize • Open Tabs: ${openTabs.size}"
            }
            WsSuiteApp.SLIDES -> {
                "Format: ${activeTab.type.displayName}\nSlides: ${slideItems.size} • Ratio: 16:9 Widescreen\nSize: $kbSize • Open Tabs: ${openTabs.size}"
            }
            WsSuiteApp.PDF -> {
                "Format: PDF Document\nPages: Rendered Vector\nSize: $kbSize • Open Tabs: ${openTabs.size}"
            }
        }
    }

    // Page setup summary displayed inside File -> Print
    val pageSetupSummaryText = remember(activeSuite, docModel.pageSetup, pageSetup, slideItems.size) {
        when (activeSuite) {
            WsSuiteApp.WRITER -> "Paper: ${docModel.pageSetup.paperSize} (${if (docModel.pageSetup.isLandscape) "Landscape" else "Portrait"})\nMargins: ${docModel.pageSetup.margin.label} • Columns: ${docModel.pageSetup.columnCount}"
            WsSuiteApp.SHEETS -> "Paper: ${pageSetup.paperSize} (${pageSetup.orientation})\nMargins: ${pageSetup.marginPreset} • Gridlines: ${if (currentSheet.showGridlines) "Shown" else "Hidden"}"
            WsSuiteApp.SLIDES -> "Output: 16:9 Landscape Slide Deck\nTotal Slides: ${slideItems.size} • Fit to Page Enabled"
            WsSuiteApp.PDF -> "Output: Standard PDF Document\nScale: 100% Vector Fit • High Definition Rendering"
        }
    }

    BackHandler(enabled = true) {
        when {
            showAiEngineModal -> showAiEngineModal = false
            showAiCopilot -> showAiCopilot = false
            showMasterCommands -> showMasterCommands = false
            showDocExportDialog -> showDocExportDialog = false
            showPrintPreview -> showPrintPreview = false
            writerDialog != null -> writerDialog = null
            showSlideshow -> showSlideshow = false
            showPageSetupDialog -> showPageSetupDialog = false
            showGoToDialog -> showGoToDialog = false
            showSlideSearchDialog -> showSlideSearchDialog = false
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

    val docsUiState = DocsEditorUiState(
        doc = docModel,
        documentTitle = activeTab.fileEntry.title,
        activeBlockIndex = safeBlockIdx,
        activeSelection = writerSelection,
        canUndo = activeTab.undoStack.isNotEmpty(),
        canRedo = activeTab.redoStack.isNotEmpty(),
        ribbonTab = writerTab,
        viewMode = writerViewMode,
        showRuler = writerShowRuler,
        showFormattingMarks = writerShowMarks,
        drawKind = writerDrawKind,
        drawColorHex = writerDrawColorHex,
        drawWidthPt = writerDrawWidthPt,
        searchQuery = writerSearchQuery,
        zoomPercent = writerZoomPercent,
        currentPage = writerCurrentPage,
        totalPages = writerTotalPages,
        jumpToPageRequest = writerJumpPage,
        hasFormatPainter = writerFormatPainter != null,
        wordRibbonConfig = wordRibbonConfig,
        ribbonDockPosition = ribbonDockPosition,
        onToggleRibbonDock = onToggleRibbonDock,
        onOpenBackstage = { backstageSection = WsBackstageSection.RECENT; showBackstage = true },
        onSelectRibbonTab = { writerTab = it },
        onJumpHandled = { writerJumpPage = null },
        onSelectBlock = { idx ->
            if (idx != activeBlockIndex) writerSelection = TextRange.Zero
            activeBlockIndex = idx
        },
        onSelectionChanged = { idx, rng ->
            if (idx == safeBlockIdx) writerSelection = rng
        },
        onUndo = { onUndo(); writerSelection = TextRange.Zero },
        onRedo = { onRedo(); writerSelection = TextRange.Zero },
        onOpenExportDialog = { showDocExportDialog = true },
        onUpdateBlockText = { idx, txt ->
            if (txt.contains('\n')) {
                val parts = txt.split('\n', limit = 2)
                mutateDoc("New paragraph") { d ->
                    val list = d.blocks.toMutableList()
                    if (idx in list.indices) {
                        val cur = list[idx]
                        val adjustedSpans = adjustInlineSpansOnTextEdit(cur.inlineSpans, cur.text, parts[0])
                        list[idx] = cur.copy(text = parts[0], inlineSpans = adjustedSpans)
                        val nextType = when (cur.type) {
                            DocBlockType.BULLET, DocBlockType.NUMBERED, DocBlockType.CHECKLIST -> cur.type
                            else -> DocBlockType.PARAGRAPH
                        }
                        list.add(idx + 1, DocBlock(type = nextType, text = parts[1], style = cur.style))
                    }
                    d.copy(blocks = list)
                }
                writerSelection = TextRange.Zero
                activeBlockIndex = idx + 1
            } else {
                val maxLen = txt.length
                writerSelection = TextRange(
                    writerSelection.start.coerceIn(0, maxLen),
                    writerSelection.end.coerceIn(0, maxLen)
                )
                val existing = docModel.blocks.getOrNull(idx)
                if (existing != null && existing.text != txt) {
                    mutateDoc { d ->
                        val cur = d.blocks.getOrNull(idx) ?: return@mutateDoc d
                        if (cur.text == txt) return@mutateDoc d
                        val list = d.blocks.toMutableList()
                        val adjustedSpans = adjustInlineSpansOnTextEdit(cur.inlineSpans, cur.text, txt)
                        list[idx] = cur.copy(text = txt, inlineSpans = adjustedSpans)
                        d.copy(blocks = list)
                    }
                }
            }
        },
        onUpdateTableCell = { blkIdx, r, c, v ->
            mutateDoc { d ->
                val list = d.blocks.toMutableList()
                val blk = list.getOrNull(blkIdx) ?: return@mutateDoc d
                val rows = blk.tableRows.mapIndexed { ri, row ->
                    if (ri == r) row.mapIndexed { ci, cell -> if (ci == c) v else cell } else row
                }
                list[blkIdx] = blk.copy(tableRows = rows)
                d.copy(blocks = list)
            }
        },
        onToggleChecklist = { idx ->
            mutateDoc { d ->
                val list = d.blocks.toMutableList()
                if (idx in list.indices) list[idx] = list[idx].copy(checked = !list[idx].checked)
                d.copy(blocks = list)
            }
        },
        onAddParagraphAfter = { idx ->
            mutateDoc("Added paragraph") { d ->
                val list = d.blocks.toMutableList()
                list.add((idx + 1).coerceIn(0, list.size), DocBlock())
                d.copy(blocks = list)
            }
            activeBlockIndex = idx + 1
        },
        onAddInkStroke = { stroke -> mutateDoc { it.copy(inkStrokes = it.inkStrokes + stroke) } },
        // Erase only ink strokes on the matching pageNumber
        onEraseInkNear = { nx, ny, pageNum ->
            mutateDoc { d ->
                d.copy(inkStrokes = d.inkStrokes.filterNot { st ->
                    st.pageNumber == pageNum &&
                        st.points.any { kotlin.math.hypot((it.x - nx).toDouble(), (it.y - ny).toDouble()) < 0.045 }
                })
            }
        },
        onPinchZoom = { factor ->
            val base = if (writerZoomPercent <= 0) 100f else writerZoomPercent.toFloat()
            writerZoomPercent = (base * factor).roundToInt().coerceIn(50, 180)
        },
        onPageChanged = { cur, tot -> writerCurrentPage = cur; writerTotalPages = tot },
        onUpdateBlockStyle = { transform ->
            val sel = writerSelection
            val applyInline = !sel.collapsed && sel.min < activeWriterBlock.text.length
            mutateDoc(if (applyInline) "Formatted selection" else "Formatted paragraph") { d ->
                val list = d.blocks.toMutableList()
                if (list.isEmpty()) list.add(DocBlock())
                val cur = list[safeBlockIdx]
                list[safeBlockIdx] = if (applyInline) {
                    applyStyleDeltaToRange(cur, sel.min, sel.max, transform)
                } else {
                    cur.copy(style = cur.style.transform())
                }
                d.copy(blocks = list)
            }
        },
        onApplyBlockType = { bt ->
            mutateDoc("Applied ${bt.label}") { d ->
                val list = d.blocks.toMutableList()
                if (list.isEmpty()) list.add(DocBlock())
                val cur = list[safeBlockIdx]
                val nextStyle = when (bt) {
                    DocBlockType.TITLE -> cur.style.copy(fontSizeSp = 22f, bold = true, align = shree.office.model.HorizontalAlign.CENTER)
                    DocBlockType.SUBTITLE -> cur.style.copy(fontSizeSp = 14f, italic = true, bold = false)
                    DocBlockType.HEADING_1 -> cur.style.copy(fontSizeSp = 17f, bold = true, spaceBeforeDp = 8f)
                    DocBlockType.HEADING_2 -> cur.style.copy(fontSizeSp = 14.5f, bold = true, spaceBeforeDp = 6f)
                    DocBlockType.HEADING_3 -> cur.style.copy(fontSizeSp = 13f, bold = true, spaceBeforeDp = 4f)
                    DocBlockType.PARAGRAPH -> cur.style.copy(fontSizeSp = 11f, bold = false, italic = false)
                    else -> cur.style
                }
                list[safeBlockIdx] = cur.copy(type = bt, style = nextStyle)
                d.copy(blocks = list)
            }
        },
        onClearFormatting = {
            val sel = writerSelection
            val clearInline = !sel.collapsed && sel.min < activeWriterBlock.text.length
            mutateDoc("Cleared formatting") { d ->
                val list = d.blocks.toMutableList()
                if (list.isNotEmpty()) {
                    val cur = list[safeBlockIdx]
                    list[safeBlockIdx] = if (clearInline) {
                        clearInlineSpansInRange(cur, sel.min, sel.max)
                    } else {
                        cur.copy(style = TextFormatStyle(), inlineSpans = emptyList())
                    }
                }
                d.copy(blocks = list)
            }
            toast(if (clearInline) "Selection formatting cleared" else "Formatting cleared")
        },
        onChangeCase = { mode ->
            mutateDoc("Changed case") { d ->
                val list = d.blocks.toMutableList()
                if (list.isNotEmpty()) list[safeBlockIdx] = list[safeBlockIdx].copy(text = applyChangeCase(list[safeBlockIdx].text, mode))
                d.copy(blocks = list)
            }
        },
        onClipboard = { op ->
            when (op) {
                "COPY" -> { writerClipboardBlock = activeWriterBlock; toast("Paragraph copied") }
                "CUT" -> {
                    writerClipboardBlock = activeWriterBlock
                    mutateDoc("Cut paragraph") { d ->
                        val list = d.blocks.toMutableList()
                        if (list.size > 1) list.removeAt(safeBlockIdx) else list[0] = DocBlock()
                        d.copy(blocks = list)
                    }
                    activeBlockIndex = (safeBlockIdx - 1).coerceAtLeast(0)
                    toast("Paragraph cut")
                }
                "PASTE", "PASTE_PLAIN" -> {
                    val src = writerClipboardBlock ?: DocBlock(text = clipboardVal)
                    val insertBlk = if (op == "PASTE_PLAIN") DocBlock(text = src.text) else src.copy(id = newUid("blk"))
                    mutateDoc("Pasted paragraph") { d ->
                        val list = d.blocks.toMutableList()
                        list.add((safeBlockIdx + 1).coerceIn(0, list.size), insertBlk)
                        d.copy(blocks = list)
                    }
                    activeBlockIndex = safeBlockIdx + 1
                    toast(if (op == "PASTE_PLAIN") "Pasted plain text" else "Pasted")
                }
                "FORMAT_PAINTER" -> {
                    if (writerFormatPainter == null) {
                        writerFormatPainter = activeWriterBlock.style
                        toast("Style copied — tap Format Painter again to apply")
                    } else {
                        val fp = writerFormatPainter!!
                        mutateDoc("Applied Format Painter") { d ->
                            val list = d.blocks.toMutableList()
                            if (list.isNotEmpty()) list[safeBlockIdx] = list[safeBlockIdx].copy(style = fp)
                            d.copy(blocks = list)
                        }
                        writerFormatPainter = null
                        toast("Style applied")
                    }
                }
            }
        },
        onParagraphTool = { action ->
            val (nextDoc, msg) = docModel.applyParagraphTool(action, safeBlockIdx)
            onUpdateDoc(nextDoc)
            toast(msg)
        },
        onSortParagraphs = { asc ->
            mutateDoc(if (asc) "Sorted A–Z" else "Sorted Z–A") { d ->
                val sorted = if (asc) d.blocks.sortedBy { it.text.lowercase() } else d.blocks.sortedByDescending { it.text.lowercase() }
                d.copy(blocks = sorted)
            }
            toast(if (asc) "Sorted A → Z" else "Sorted Z → A")
        },
        onToggleRuler = { writerShowRuler = !writerShowRuler },
        onToggleFormattingMarks = { writerShowMarks = !writerShowMarks },
        onSetViewMode = { writerViewMode = it; toast(it.label) },
        onSetZoom = { writerZoomPercent = it },
        onOpenDialog = { dlg -> writerDialog = dlg },
        onPickPicture = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onInsertBlock = { bt, txt ->
            mutateDoc("Inserted ${bt.label}") { d ->
                val list = d.blocks.toMutableList()
                list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(type = bt, text = txt))
                d.copy(blocks = list)
            }
            activeBlockIndex = safeBlockIdx + 1
        },
        onInsertField = { fKey ->
            val value = docModel.applyQuickField(fKey, activeTab.fileEntry.title)
            mutateDoc("Inserted field") { d ->
                val list = d.blocks.toMutableList()
                if (list.isEmpty()) list.add(DocBlock(text = value))
                else list[safeBlockIdx] = list[safeBlockIdx].copy(text = if (list[safeBlockIdx].text.isBlank()) value else "${list[safeBlockIdx].text} $value")
                d.copy(blocks = list)
            }
        },
        onInsertShapeBadge = { sh ->
            mutateDoc("Inserted $sh") { d ->
                val list = d.blocks.toMutableList()
                list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.CALLOUT, text = "■ $sh\nAdd details here."))
                d.copy(blocks = list)
            }
            activeBlockIndex = safeBlockIdx + 1
        },
        onSelectDrawKind = { writerDrawKind = it },
        onSelectDrawColor = { writerDrawColorHex = it },
        onSelectDrawWidth = { writerDrawWidthPt = it },
        onClearInk = { mutateDoc("Cleared ink") { it.copy(inkStrokes = emptyList()) }; toast("Ink cleared") },
        onApplyTheme = { preset -> mutateDoc("Theme ${preset.name}") { it.applyWriterTheme(preset) }; toast("Theme: ${preset.name}") },
        onApplyStyleSet = { ss -> mutateDoc("Style Set ${ss.name}") { it.applyWriterStyleSet(ss) }; toast("Style Set: ${ss.name}") },
        onApplyMarginPreset = { m -> mutateDoc("Margins $m") { it.applyMarginPreset(m) }; toast("Margins: $m") },
        onSetOrientation = { land -> mutateDoc("Orientation") { it.copy(pageSetup = it.pageSetup.copy(isLandscape = land)) } },
        onSetPaperSize = { sz -> mutateDoc("Paper $sz") { it.copy(pageSetup = it.pageSetup.copy(paperSize = sz)) } },
        onSetColumns = { cols -> mutateDoc("Columns $cols") { it.copy(pageSetup = it.pageSetup.copy(columnCount = cols)) } },
        onToggleLineNumbers = { mutateDoc("Line numbers") { it.copy(pageSetup = it.pageSetup.copy(showLineNumbers = !it.pageSetup.showLineNumbers)) } },
        onTogglePageBorder = { mutateDoc("Page border") { it.copy(pageSetup = it.pageSetup.copy(showPageBorder = !it.pageSetup.showPageBorder)) } },
        onSetPaperTheme = { pt -> mutateDoc("Page color") { it.copy(pageSetup = it.pageSetup.copy(paperTheme = pt)) } },
        onMoveActiveBlock = { delta ->
            val target = (safeBlockIdx + delta).coerceIn(0, (docModel.blocks.size - 1).coerceAtLeast(0))
            if (target != safeBlockIdx) {
                mutateDoc("Reordered paragraph") { d ->
                    val list = d.blocks.toMutableList()
                    val item = list.removeAt(safeBlockIdx)
                    list.add(target, item)
                    d.copy(blocks = list)
                }
                activeBlockIndex = target
            }
        },
        onDuplicateActiveBlock = {
            mutateDoc("Duplicated paragraph") { d ->
                val list = d.blocks.toMutableList()
                if (list.isNotEmpty()) list.add(safeBlockIdx + 1, list[safeBlockIdx].copy(id = newUid("blk")))
                d.copy(blocks = list)
            }
            activeBlockIndex = safeBlockIdx + 1
        },
        onDeleteActiveBlock = {
            mutateDoc("Deleted paragraph") { d ->
                val list = d.blocks.toMutableList()
                if (list.size > 1) list.removeAt(safeBlockIdx) else list[0] = DocBlock()
                d.copy(blocks = list)
            }
            activeBlockIndex = (safeBlockIdx - 1).coerceAtLeast(0)
        },
        onToggleTrackChanges = { mutateDoc { it.copy(trackChangesEnabled = !it.trackChangesEnabled) }; toast(if (!docModel.trackChangesEnabled) "Track Changes ON" else "Track Changes OFF") },
        onToggleReadOnly = { mutateDoc { it.copy(isReadOnly = !it.isReadOnly) }; toast(if (!docModel.isReadOnly) "Document locked (Read-Only)" else "Editing unlocked") },
        onStartVoiceDictation = {
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to dictate into document...")
                }
                speechLauncher.launch(intent)
            } catch (_: Exception) {
                toast("Speech recognition unavailable on device")
            }
        },
        onReadAloud = {
            val txt = docModel.blocks.joinToString(". ") { it.text }.take(3800)
            if (txt.isBlank()) toast("Document is empty")
            else {
                ttsEngine?.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "ws_read_aloud")
                toast("Reading aloud...")
            }
        },
        onInsertToc = {
            mutateDoc("Inserted Table of Contents") { d ->
                val toc = d.buildTocBlock()
                val list = d.blocks.toMutableList()
                list.add(0, toc)
                d.copy(blocks = list)
            }
            activeBlockIndex = 0
            toast("Table of Contents inserted")
        },
        onOpenMasterCommands = { showMasterCommands = true },
        onOpenAiStudio = { showAiCopilot = true },
        onAdjustPageHeightPt = { pt ->
            mutateDoc { d ->
                d.copy(pageSetup = d.pageSetup.copy(customPageHeightPt = if (pt <= 0f) null else pt))
            }
        },
        onAdjustIndentDp = { deltaDp ->
            mutateDoc("Adjusted indent") { d ->
                val list = d.blocks.toMutableList()
                if (list.isNotEmpty()) {
                    val cur = list[safeBlockIdx]
                    val nextIndent = (cur.style.leftIndentDp + deltaDp).coerceIn(0f, 120f)
                    list[safeBlockIdx] = cur.copy(style = cur.style.copy(leftIndentDp = nextIndent))
                }
                d.copy(blocks = list)
            }
        },
        onAdjustMarginDp = { deltaDp ->
            mutateDoc("Adjusted margin") { d ->
                val curM = d.pageSetup.customMarginLeftDp ?: d.pageSetup.margin.dpValue.toFloat()
                val nextM = (curM + deltaDp).coerceIn(10f, 64f)
                d.copy(pageSetup = d.pageSetup.copy(customMarginLeftDp = nextM, customMarginRightDp = nextM))
            }
        }
    )

    CompositionLocalProvider(LocalWsPalette provides palette) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                    onPrint = { showPrintPreview = true },
                    onComments = {
                        when (activeSuite) {
                            WsSuiteApp.SHEETS -> { commentTargetKey = selectedKey; showCommentDialog = true }
                            WsSuiteApp.WRITER -> { writerDialog = "ADD_COMMENT" }
                            WsSuiteApp.SLIDES -> { showTextBoxDialog = true }
                            WsSuiteApp.PDF -> { /* Comments not applicable in PDF view */ }
                        }
                    },
                    onToggleDark = onToggleDark,
                    onShare = onShare,
                    onShareFile = onShareFile,
                    onOpenExportOptions = if (activeSuite == WsSuiteApp.WRITER) ({ showDocExportDialog = true }) else null,
                    onSearch = {
                        when (activeSuite) {
                            WsSuiteApp.SHEETS -> { findStartReplace = false; showFindDialog = true }
                            WsSuiteApp.WRITER -> { writerDialog = "FIND" }
                            WsSuiteApp.SLIDES -> showSlideSearchDialog = true
                            WsSuiteApp.PDF -> { /* In-page viewer */ }
                        }
                    }
                )

                // Keep the live workspace mounted even when the left-side File overlay drawer opens
                AnimatedContent(
                    targetState = activeTab.tabId,
                    transitionSpec = { MotionTokens.horizontalTabEnter(true).togetherWith(MotionTokens.horizontalTabExit(true)) },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = "ws_workspace_transition"
                ) { slotTabId ->
                    val slotTab = openTabs.find { it.tabId == slotTabId } ?: activeTab
                    val slotSuite = when (slotTab.type) {
                        OfficeFileType.DOC -> WsSuiteApp.WRITER
                        OfficeFileType.SLIDE -> WsSuiteApp.SLIDES
                        OfficeFileType.PDF -> WsSuiteApp.PDF
                        else -> WsSuiteApp.SHEETS
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        when (slotSuite) {
                            WsSuiteApp.SHEETS -> {
                                val sheetsRibbonContent: @Composable () -> Unit = {
                                    AnimatedContent(
                                        targetState = sheetsTab,
                                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                                        label = "ws_sheets_ribbon_switch"
                                    ) { currentRibbon ->
                                        WsSheetsRibbon(
                                            tab = currentRibbon,
                                            ribbonConfig = excelRibbonConfig,
                                            activeStyle = selectedStyle,
                                            activeDrawTool = activeDrawTool,
                                            pageSetup = pageSetup,
                                            showGridlines = currentSheet.showGridlines,
                                            showHeadings = currentSheet.showHeadings,
                                            showFormulas = showFormulas,
                                            hasFilter = currentSheet.hasFilter,
                                            isProtected = currentSheet.isProtected,
                                            formatPainterActive = sheetFormatPainterStyle != null,
                                            namedRanges = currentSheet.namedRanges,
                                            onPasteMode = { mode ->
                                            if (!guardEditable()) return@WsSheetsRibbon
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
                                            if (!guardEditable()) return@WsSheetsRibbon
                                            clipboardVal = currentSheet.cells[selectedKey].orEmpty()
                                            clipboardComputed = evaluatedValues[selectedKey] ?: clipboardVal
                                            clipboardStyle = currentSheet.styles[selectedKey]
                                            mutateSheet { it.copy(cells = it.cells - selectedKey) }
                                            formulaText = ""
                                        },
                                        onCopy = {
                                            val rng = selectedCellRange?.takeUnless { it.isSingleCell }
                                            if (rng != null) {
                                                copyCellRangeToClipboard(rng)
                                            } else {
                                                clipboardVal = currentSheet.cells[selectedKey].orEmpty()
                                                clipboardComputed = evaluatedValues[selectedKey] ?: clipboardVal
                                                clipboardStyle = currentSheet.styles[selectedKey]
                                                clipboardManager.setText(AnnotatedString(clipboardComputed))
                                                toast("Copied $selectedKey")
                                            }
                                        },
                                        onToggleFormatPainter = {
                                            if (sheetFormatPainterStyle != null) {
                                                sheetFormatPainterStyle = null
                                                toast("Format Painter canceled")
                                            } else {
                                                sheetFormatPainterStyle = currentSheet.styles[selectedKey] ?: WsCellStyle()
                                                toast("Format Painter ready — tap a cell to apply")
                                            }
                                        },
                                        onUpdateStyle = { transform ->
                                            if (!guardEditable()) return@WsSheetsRibbon
                                            mutateSheet { s ->
                                                val next = s.styles.toMutableMap()
                                                // Apply formatting across rectangular range, row, column, or full sheet when selected
                                                val targets = when {
                                                    selectAll -> {
                                                        val maxR = minOf(maxOf(s.effectiveRowCount(), 45), 80)
                                                        val maxC = minOf(maxOf(s.effectiveColCount(), 16), 26)
                                                        buildSet {
                                                            addAll(s.cells.keys)
                                                            addAll(s.styles.keys)
                                                            for (rr in 0 until maxR) {
                                                                for (cc in 0 until maxC) add(wsCellKey(rr, cc))
                                                            }
                                                        }
                                                    }
                                                    selectedCellRange != null -> selectedCellRange!!.cellKeys()
                                                    selectedRowRange != null -> {
                                                        val rRange = selectedRowRange!!
                                                        val maxC = maxOf(s.effectiveColCount(), 16)
                                                        buildSet {
                                                            for (rr in rRange) {
                                                                for (cc in 0 until maxC) add(wsCellKey(rr, cc))
                                                            }
                                                            s.cells.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rRange }.forEach(::add)
                                                            s.styles.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rRange }.forEach(::add)
                                                        }
                                                    }
                                                    selectedColRange != null -> {
                                                        val cRange = selectedColRange!!
                                                        val maxR = maxOf(s.effectiveRowCount(), 45)
                                                        buildSet {
                                                            for (cc in cRange) {
                                                                for (rr in 0 until maxR) add(wsCellKey(rr, cc))
                                                            }
                                                            s.cells.keys.filter { (wsParseCellKey(it)?.second ?: -1) in cRange }.forEach(::add)
                                                            s.styles.keys.filter { (wsParseCellKey(it)?.second ?: -1) in cRange }.forEach(::add)
                                                        }
                                                    }
                                                    else -> setOf(selectedKey)
                                                }
                                                targets.forEach { key ->
                                                    val cur = next[key] ?: WsCellStyle()
                                                    next[key] = cur.transform()
                                                }
                                                s.copy(styles = next)
                                            }
                                        },
                                        onMergeAction = { act ->
                                            if (!guardEditable()) return@WsSheetsRibbon
                                            val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                                            val maxC = (currentSheet.effectiveColCount() - 1).coerceAtLeast(0)
                                            val normRange = selectedCellRange?.normalized()?.takeUnless { it.isSingleCell }
                                            mutateSheet { s ->
                                                when {
                                                    act == "UNMERGE" -> {
                                                        if (normRange != null) {
                                                            s.copy(merged = s.merged.filterNot { m ->
                                                                m.startRow <= normRange.endRow && m.endRow >= normRange.startRow &&
                                                                    m.startCol <= normRange.endCol && m.endCol >= normRange.startCol
                                                            })
                                                        } else {
                                                            s.copy(merged = s.merged.filterNot { it.contains(selectedRow, selectedCol) })
                                                        }
                                                    }
                                                    normRange != null -> s.mergeCellRange(normRange, centerAlign = act == "MERGE_CENTER")
                                                    act == "MERGE_CENTER" || act == "MERGE_ACROSS" -> {
                                                        val region = WsMergedRegion(selectedRow, selectedCol, selectedRow, (selectedCol + 1).coerceAtMost(maxC))
                                                        val st = s.styles.toMutableMap()
                                                        val cur = st[selectedKey] ?: WsCellStyle()
                                                        st[selectedKey] = if (act == "MERGE_CENTER") cur.copy(hAlign = WsHAlign.CENTER) else cur
                                                        s.copy(merged = s.merged.filterNot { it.contains(selectedRow, selectedCol) } + region, styles = st)
                                                    }
                                                    act == "MERGE_BLOCK" -> {
                                                        val region = WsMergedRegion(selectedRow, selectedCol, (selectedRow + 1).coerceAtMost(maxR), (selectedCol + 1).coerceAtMost(maxC))
                                                        s.copy(merged = s.merged.filterNot { it.contains(selectedRow, selectedCol) } + region)
                                                    }
                                                    else -> s.copy(merged = s.merged.filterNot { it.contains(selectedRow, selectedCol) })
                                                }
                                            }
                                            toast(if (act == "UNMERGE") "Unmerged" else "Cells merged")
                                        },
                                        onInsertFunction = { if (guardEditable()) insertFormulaHelper(it) },
                                        onCondRule = { ruleType ->
                                            if (!guardEditable()) return@WsSheetsRibbon
                                            mutateSheet { s ->
                                                if (ruleType == null) s.copy(condRules = emptyList())
                                                else s.copy(condRules = s.condRules + WsCondRule(ruleType, colIndex = -1, threshold = 100.0))
                                            }
                                            toast(if (ruleType == null) "Conditional rules cleared" else "Applied ${ruleType.label}")
                                        },
                                        onFormatTable = { hBg, hFg, sBg ->
                                            if (!guardEditable()) return@WsSheetsRibbon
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
                                                    if (!guardEditable()) return@WsSheetsRibbon
                                                    mutateSheet { it.applyFormattedTable(Color(0xFF107C41), Color.White, Color(0xFFE6F4EA)) }
                                                    toast("Table formatted with filter")
                                                }
                                                act == "PICTURE_PICK" -> if (guardEditable()) photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                act.startsWith("SHAPE:") -> {
                                                    if (!guardEditable()) return@WsSheetsRibbon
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
                                        onUpdatePageSetup = { transform -> mutatePageSetup(transform) },
                                        onOpenPageSetupDialog = { showPageSetupDialog = true },
                                        onOpenPrintPreview = { commitPendingCell(); showPrintPreview = true },
                                        onPageBreakOp = { op ->
                                            when (op) {
                                                "INSERT" -> { mutatePageSetup { it.copy(pageBreaks = it.pageBreaks + selectedRow) }; viewMode = WsSheetViewMode.PAGE_BREAK; toast("Page break at row ${selectedRow + 1}") }
                                                "REMOVE" -> { mutatePageSetup { it.copy(pageBreaks = it.pageBreaks - selectedRow, colPageBreaks = it.colPageBreaks - selectedCol) }; toast("Break removed") }
                                                "RESET" -> { mutatePageSetup { it.copy(pageBreaks = emptySet(), colPageBreaks = emptySet()) }; toast("All breaks reset") }
                                            }
                                        },
                                        onPrintAreaOp = { set ->
                                            val area = selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef()
                                                ?: selectedRowRange?.let { "A${it.first + 1}:${wsColLetter((currentSheet.effectiveColCount() - 1).coerceAtLeast(0))}${it.last + 1}" }
                                                ?: selectedColRange?.let { "${wsColLetter(it.first)}1:${wsColLetter(it.last)}${currentSheet.effectiveRowCount()}" }
                                                ?: "A1:$selectedKey"
                                            mutatePageSetup { it.copy(printArea = if (set) area else null) }
                                            toast(if (set) "Print Area: $area" else "Print Area cleared")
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
                                                    if (!guardEditable()) return@WsSheetsRibbon
                                                    val added = mutableMapOf<String, String>()
                                                    val colLimit = currentSheet.effectiveColCount()
                                                    for (c in 0 until colLimit) {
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
                                            if (!guardEditable()) return@WsSheetsRibbon
                                            mutateSheet { it.sortByColumn(selectedCol, asc) }
                                            toast(if (asc) "Sorted ${wsColLetter(selectedCol)} A–Z" else "Sorted ${wsColLetter(selectedCol)} Z–A")
                                        },
                                        onToggleFilter = {
                                            val targetHeader = currentSheet.detectBestFilterHeaderRow(selectedRow)
                                            mutateSheet { s ->
                                                val enabling = !s.hasFilter
                                                s.copy(
                                                    hasFilter = enabling,
                                                    filterHeaderRow = if (enabling) targetHeader else 0,
                                                    filterColumn = null,
                                                    filterValue = null,
                                                    filterQuery = null
                                                )
                                            }
                                            if (!currentSheet.hasFilter) {
                                                toast("AutoFilter added on Row ${targetHeader + 1}")
                                            }
                                        },
                                        onDataAction = { act ->
                                            when (act) {
                                                "IMPORT_CSV" -> onImportFile()
                                                "CLEAR_FILTERS" -> { mutateSheet { it.copy(filterColumn = null, filterValue = null, filterQuery = null, slicerColumn = null) }; toast("Filters cleared") }
                                                "REAPPLY_FILTER" -> { mutateSheet { it.copy(hasFilter = true) }; toast("Filters reapplied") }
                                                "ADVANCED_FILTER" -> showAdvFilterDialog = true
                                                "TEXT_TO_COLS" -> if (guardEditable()) showTextToColsDialog = true
                                                "FLASH_FILL" -> {
                                                    if (!guardEditable()) return@WsSheetsRibbon
                                                    val (next, cnt) = currentSheet.flashFillColumn(selectedCol)
                                                    if (cnt > 0) { mutateSheet { next }; toast("Flash filled $cnt row(s)") }
                                                    else toast("Add 1 example in ${selectedKey} beside source column")
                                                }
                                                "REMOVE_DUPES" -> {
                                                    if (!guardEditable()) return@WsSheetsRibbon
                                                    val (next, cnt) = currentSheet.removeDuplicateRows()
                                                    if (cnt > 0) { mutateSheet { next }; toast("Removed $cnt duplicate row(s)") }
                                                    else toast("No duplicate rows found")
                                                }
                                                "VALIDATION" -> if (guardEditable()) showValidationDialog = true
                                                "GOAL_SEEK" -> if (guardEditable()) showGoalSeekDialog = true
                                                "FORECAST" -> {
                                                    val fc = currentSheet.buildForecastSheet("Forecast_${sheets.size}", selectedCol, evaluatedValues)
                                                    sheets.add(fc)
                                                    activeSheetIndex = sheets.lastIndex
                                                    pushWorkbook()
                                                    toast("Forecast sheet created")
                                                }
                                                "GROUP" -> {
                                                    val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                                                    val rng = (selectedRow..(selectedRow + 3).coerceAtMost(maxR)).toSet()
                                                    mutateSheet { it.copy(groupedRows = it.groupedRows + rng) }
                                                    toast("Grouped rows ${selectedRow + 1}–${(selectedRow + 4).coerceAtMost(maxR + 1)}")
                                                }
                                                "UNGROUP" -> { mutateSheet { it.copy(groupedRows = emptySet(), groupCollapsed = false) }; toast("Ungrouped rows") }
                                                "SUBTOTAL" -> {
                                                    if (!guardEditable()) return@WsSheetsRibbon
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
                                            if (op != "SHEET_INSERT" && !guardEditable()) return@WsSheetsRibbon
                                            when (op) {
                                                "ROW_INSERT" -> { mutateSheet { it.insertRowAt(selectedRow) }; toast("Inserted row") }
                                                "ROW_DELETE" -> {
                                                    val rRng = selectedRowRange ?: (selectedRow..selectedRow)
                                                    mutateSheet { it.deleteRowRange(rRng) }
                                                    selectedRowRange = null
                                                    toast("Deleted row(s)")
                                                }
                                                "COL_INSERT" -> { mutateSheet { it.insertColAt(selectedCol) }; toast("Inserted column") }
                                                "COL_DELETE" -> {
                                                    val cRng = selectedColRange ?: (selectedCol..selectedCol)
                                                    mutateSheet { it.deleteColRange(cRng) }
                                                    selectedColRange = null
                                                    toast("Deleted column(s)")
                                                }
                                                "CLEAR_CELL" -> {
                                                    mutateSheet { s ->
                                                        val targets = when {
                                                            selectAll -> s.cells.keys
                                                            selectedCellRange != null -> selectedCellRange!!.cellKeys()
                                                            selectedRowRange != null -> s.cells.keys.filter { (wsParseCellKey(it)?.first ?: -1) in selectedRowRange!! }.toSet()
                                                            selectedColRange != null -> s.cells.keys.filter { (wsParseCellKey(it)?.second ?: -1) in selectedColRange!! }.toSet()
                                                            else -> setOf(selectedKey)
                                                        }
                                                        s.copy(cells = s.cells - targets)
                                                    }
                                                    formulaText = ""
                                                }
                                                "CLEAR_FORMAT" -> {
                                                    mutateSheet { s ->
                                                        val targets = when {
                                                            selectAll -> s.styles.keys
                                                            selectedCellRange != null -> selectedCellRange!!.cellKeys()
                                                            selectedRowRange != null -> s.styles.keys.filter { (wsParseCellKey(it)?.first ?: -1) in selectedRowRange!! }.toSet()
                                                            selectedColRange != null -> s.styles.keys.filter { (wsParseCellKey(it)?.second ?: -1) in selectedColRange!! }.toSet()
                                                            else -> setOf(selectedKey)
                                                        }
                                                        s.copy(styles = s.styles - targets)
                                                    }
                                                    toast("Formatting cleared")
                                                }
                                                "CLEAR_ALL" -> {
                                                    mutateSheet { s ->
                                                        val allKeys = (s.cells.keys + s.styles.keys + s.comments.keys)
                                                        val targets = when {
                                                            selectAll -> allKeys
                                                            selectedCellRange != null -> selectedCellRange!!.cellKeys()
                                                            selectedRowRange != null -> allKeys.filter { (wsParseCellKey(it)?.first ?: -1) in selectedRowRange!! }.toSet()
                                                            selectedColRange != null -> allKeys.filter { (wsParseCellKey(it)?.second ?: -1) in selectedColRange!! }.toSet()
                                                            else -> setOf(selectedKey)
                                                        }
                                                        s.copy(cells = s.cells - targets, styles = s.styles - targets, comments = s.comments - targets)
                                                    }
                                                    formulaText = ""
                                                    toast("Cleared content, format & notes")
                                                }
                                                "SHEET_INSERT" -> {
                                                    val nextIdx = sheets.size + 1
                                                    sheets.add(WsSheetData("s_$nextIdx", "Sheet$nextIdx"))
                                                    activeSheetIndex = sheets.lastIndex
                                                    pushWorkbook()
                                                }
                                            }
                                        },
                                        onFillAction = { act ->
                                            if (!guardEditable()) return@WsSheetsRibbon
                                            when (act) {
                                                "FILL_DOWN" -> {
                                                    if (selectedRow <= 0) {
                                                        toast("No cell above to fill from")
                                                    } else {
                                                        val aboveKey = wsCellKey(selectedRow - 1, selectedCol)
                                                        val aboveVal = currentSheet.cells[aboveKey].orEmpty()
                                                        mutateSheet { s ->
                                                            val next = s.cells.toMutableMap()
                                                            if (aboveVal.isEmpty()) next.remove(selectedKey) else next[selectedKey] = aboveVal
                                                            s.copy(cells = next)
                                                        }
                                                        formulaText = aboveVal
                                                        toast("Filled down from $aboveKey")
                                                    }
                                                }
                                                "FILL_RIGHT" -> {
                                                    if (selectedCol <= 0) {
                                                        toast("No cell to the left to fill from")
                                                    } else {
                                                        val leftKey = wsCellKey(selectedRow, selectedCol - 1)
                                                        val leftVal = currentSheet.cells[leftKey].orEmpty()
                                                        mutateSheet { s ->
                                                            val next = s.cells.toMutableMap()
                                                            if (leftVal.isEmpty()) next.remove(selectedKey) else next[selectedKey] = leftVal
                                                            s.copy(cells = next)
                                                        }
                                                        formulaText = leftVal
                                                        toast("Filled right from $leftKey")
                                                    }
                                                }
                                                "FLASH_FILL" -> {
                                                    val (next, cnt) = currentSheet.flashFillColumn(selectedCol)
                                                    if (cnt > 0) { mutateSheet { next }; toast("Flash filled $cnt row(s)") }
                                                    else toast("Add 1 example in $selectedKey beside source column")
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
                                                "GOTO" -> showGoToDialog = true
                                            }
                                        },
                                        sheetViewMode = viewMode,
                                        onSetSheetViewMode = { viewMode = it },
                                        onFreezeAction = { act ->
                                            when (act) {
                                                "TOP_ROW" -> { mutateSheet { it.copy(frozenRows = 1, frozenCols = 0) }; toast("Top row frozen") }
                                                "FIRST_COL" -> { mutateSheet { it.copy(frozenRows = 0, frozenCols = 1) }; toast("First column frozen") }
                                                "AT_CELL" -> { mutateSheet { it.copy(frozenRows = selectedRow, frozenCols = selectedCol) }; toast("Frozen at $selectedKey") }
                                                else -> { mutateSheet { it.copy(frozenRows = 0, frozenCols = 0) }; toast("Panes unfrozen") }
                                            }
                                        },
                                        onZoomPreset = { zoomPercent = it },
                                        onReviewAction = { act ->
                                            when (act) {
                                                "PROTECT_SHEET" -> {
                                                    val nextProtected = !currentSheet.isProtected
                                                    mutateSheet { it.copy(isProtected = nextProtected) }
                                                    toast(if (nextProtected) "Sheet protected (read-only)" else "Sheet unprotected")
                                                }
                                                "TOGGLE_FILTER_LOCK" -> {
                                                    val targetHeader = currentSheet.detectBestFilterHeaderRow(selectedRow)
                                                    mutateSheet { s ->
                                                        val enabling = !s.hasFilter
                                                        s.copy(hasFilter = enabling, filterHeaderRow = if (enabling) targetHeader else 0)
                                                    }
                                                    toast("Filter toggled")
                                                }
                                                "LOCK_FORMULAS" -> { showFormulas = !showFormulas; toast(if (showFormulas) "Formulas highlighted" else "Values shown") }
                                                "SHARE" -> onShare()
                                            }
                                        },
                                        onCommandExecuted = { if (!ribbonPinned) transientRibbonOpen = false }
                                    )
                                }
                                }

                                val baseDensity = LocalDensity.current
                                val sheetsRibbonScale = (zoomPercent / 100f).coerceIn(0.76f, 1.28f)
                                val scaledSheetsDensity = remember(baseDensity, sheetsRibbonScale) {
                                    Density(baseDensity.density * sheetsRibbonScale, baseDensity.fontScale)
                                }
                                val isBottomDocked = ribbonDockPosition == RibbonDockPosition.BOTTOM
                                val sheetsTabsWithFile = remember(visibleSheetsTabs) {
                                    listOf(WsSheetsRibbonTab.FILE) + visibleSheetsTabs
                                }
                                val sheetsRibbonChrome: @Composable () -> Unit = {
                                    CompositionLocalProvider(LocalDensity provides scaledSheetsDensity) {
                                        if (isBottomDocked && ribbonPinned) {
                                            sheetsRibbonContent()
                                        }
                                        WsRibbonTabStrip(
                                            tabs = sheetsTabsWithFile.map { it.label },
                                            selectedIndex = sheetsTabsWithFile.indexOf(sheetsTab).coerceAtLeast(0),
                                            isPinned = ribbonPinned,
                                            isOverlayOpen = transientRibbonOpen,
                                            onTogglePin = {
                                                ribbonPinned = !ribbonPinned
                                                transientRibbonOpen = false
                                            },
                                            onToggleDock = onToggleRibbonDock,
                                            isBottomDocked = isBottomDocked,
                                            onFileClick = {
                                                transientRibbonOpen = false
                                                commitPendingCell()
                                                backstageSection = WsBackstageSection.RECENT
                                                showBackstage = true
                                            },
                                            onSelectTab = { idx ->
                                                val chosen = sheetsTabsWithFile.getOrElse(idx) { WsSheetsRibbonTab.HOME }
                                                if (!ribbonPinned) {
                                                    if (transientRibbonOpen && sheetsTab == chosen) {
                                                        transientRibbonOpen = false
                                                    } else {
                                                        sheetsTab = chosen
                                                        transientRibbonOpen = true
                                                    }
                                                } else {
                                                    sheetsTab = chosen
                                                }
                                                if (chosen != WsSheetsRibbonTab.DRAW) activeDrawTool = WsDrawTool.SELECT
                                            }
                                        )
                                        if (!isBottomDocked && ribbonPinned) {
                                            sheetsRibbonContent()
                                        }
                                    }
                                }

                                // Unified pinch-zoom region scaling ribbon & grid together while keeping tabs/QAT/status bar fixed
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .twoFingerPinchZoom { factor ->
                                            zoomPercent = (zoomPercent * factor).roundToInt().coerceIn(50, 200)
                                        }
                                ) {
                                    if (!isBottomDocked) {
                                        sheetsRibbonChrome()
                                    }

                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                WsFormulaBar(
                                    cellAddress = selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef() ?: selectedKey,
                                    formulaText = formulaText,
                                    onFormulaChange = { formulaText = it },
                                    onCommit = { commitPendingCell(); focusManager.clearFocus(); keyboard?.hide() },
                                    onCancel = { performEscKey() },
                                    onInsertFx = { showFunctionPicker = true },
                                    onJumpToCell = { addr ->
                                        wsParseCellKey(addr)?.let { (r, c) -> selectCell(r, c) }
                                    },
                                    onFocusChanged = { isFormulaBarFocused = it },
                                    onEscKey = { performEscKey() },
                                    onTabKey = { performTabKey() },
                                    showFormulaKeyboardBtn = excelRibbonConfig.showFormulaKeyboardBtn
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

                                // Floating Shapes, Pictures, Text Boxes & Interactive Form Controls
                                if (currentSheet.shapes.isNotEmpty() || currentSheet.textBoxes.isNotEmpty() || currentSheet.formControls.isNotEmpty() || currentSheet.pictureUris.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.surfaceBg)
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        currentSheet.pictureUris.forEachIndexed { idx, uriStr ->
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .border(0.8.dp, palette.divider, RoundedCornerShape(8.dp))
                                            ) {
                                                AsyncImage(
                                                    model = uriStr,
                                                    contentDescription = "Sheet picture",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                Icon(
                                                    Icons.Outlined.Close,
                                                    contentDescription = "Remove picture",
                                                    tint = Color.White,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(16.dp)
                                                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                                        .clickable {
                                                            if (guardEditable()) {
                                                                mutateSheet { s -> s.copy(pictureUris = s.pictureUris.filterIndexed { i, _ -> i != idx }) }
                                                            }
                                                        }
                                                )
                                            }
                                        }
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
                                    selectedRowRange = selectedRowRange,
                                    selectedColRange = selectedColRange,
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
                                    onStartInlineEdit = { r, c ->
                                        if (guardEditable()) { selectCell(r, c); isInlineEditing = true } else selectCell(r, c)
                                    },
                                    onInlineTextChange = { formulaText = it },
                                    onCommitInlineEdit = {
                                        commitPendingCell()
                                        val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                                        selectCell((selectedRow + 1).coerceAtMost(maxR), selectedCol)
                                    },
                                    onSetCellValueDirect = { r, c, v ->
                                        if (!guardEditable()) return@WsSheetsGrid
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
                                    onSelectRow = { r -> commitPendingCell(); selectedRow = r; selectedRowRange = r..r; selectedColRange = null; selectedCellRange = null; selectAll = false; customStatusMsg = null },
                                    onSelectCol = { c -> commitPendingCell(); selectedCol = c; selectedColRange = c..c; selectedRowRange = null; selectedCellRange = null; selectAll = false; customStatusMsg = null },
                                    onSelectRowRange = { rng -> selectedRow = rng.first; selectedRowRange = rng; selectedColRange = null; selectedCellRange = null; selectAll = false; customStatusMsg = null },
                                    onSelectColRange = { rng -> selectedCol = rng.first; selectedColRange = rng; selectedRowRange = null; selectedCellRange = null; selectAll = false; customStatusMsg = null },
                                    selectedCellRange = selectedCellRange,
                                    onSelectCellRange = { rng -> selectedCellRange = rng; selectedRowRange = null; selectedColRange = null; selectAll = false; customStatusMsg = null },
                                    onSelectAll = { commitPendingCell(); selectAll = !selectAll; selectedRowRange = null; selectedColRange = null; selectedCellRange = null; customStatusMsg = null },
                                    onCellAction = { action, r, c ->
                                        if (action != "COPY" && !guardEditable()) return@WsSheetsGrid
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
                                                clipboardManager.setText(AnnotatedString(clipboardComputed))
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
                                            "CLEAR_FORMAT" -> { mutateSheet { it.copy(styles = it.styles - k) }; toast("Formatting cleared") }
                                            "PAINTER" -> {
                                                sheetFormatPainterStyle = currentSheet.styles[k] ?: WsCellStyle()
                                                toast("Format Painter copied from $k")
                                            }
                                            "PAGE_SETUP" -> showPageSetupDialog = true
                                            "BOLD" -> mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(bold = !cur.bold))) }
                                            "ITALIC" -> mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(italic = !cur.italic))) }
                                            "WRAP" -> mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(wrapText = !cur.wrapText))) }
                                        }
                                    },
                                    onRowAction = { action, r ->
                                        if (action != "COPY_ROW" && !guardEditable()) return@WsSheetsGrid
                                        when (action) {
                                            "COPY_ROW" -> copyRowToClipboard(r)
                                            "PASTE_ROW" -> {
                                                if (clipboardVal.isEmpty() && clipboardStyle == null) return@WsSheetsGrid
                                                mutateSheet { s ->
                                                    val nc = s.cells.toMutableMap()
                                                    val ns = s.styles.toMutableMap()
                                                    val cols = s.effectiveColCount().coerceAtMost(20)
                                                    for (cc in 0 until cols) {
                                                        val kk = wsCellKey(r, cc)
                                                        if (clipboardVal.isNotEmpty()) nc[kk] = clipboardVal
                                                        clipboardStyle?.let { ns[kk] = it }
                                                    }
                                                    s.copy(cells = nc, styles = ns)
                                                }
                                                toast("Pasted into Row ${r + 1}")
                                            }
                                            "INSERT_ABOVE" -> { mutateSheet { it.insertRowAt(r) }; toast("Row inserted") }
                                            "INSERT_ABOVE_3" -> { mutateSheet { it.insertRowsAt(r, 3) }; toast("3 rows inserted") }
                                            "INSERT_ABOVE_5" -> { mutateSheet { it.insertRowsAt(r, 5) }; toast("5 rows inserted") }
                                            "INSERT_BELOW" -> { mutateSheet { it.insertRowAt(r + 1) }; toast("Row inserted below") }
                                            "DELETE" -> { mutateSheet { it.deleteRowAt(r) }; toast("Row ${r + 1} deleted") }
                                            "CLEAR" -> { mutateSheet { it.clearRowAt(r) }; formulaText = ""; toast("Row ${r + 1} cleared") }
                                            "CLEAR_FORMAT" -> { mutateSheet { it.clearRowFormat(r) }; toast("Row ${r + 1} formatting cleared") }
                                            "AUTOFIT_ROW" -> { mutateSheet { it.autoFitRow(r) }; toast("Row ${r + 1} auto-fitted") }
                                            "TALLER" -> mutateSheet { s -> val cur = s.rowHeightsDp[r] ?: 24f; s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur + 8f).coerceAtMost(96f))) }
                                            "SHORTER" -> mutateSheet { s -> val cur = s.rowHeightsDp[r] ?: 24f; s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur - 8f).coerceAtLeast(18f))) }
                                        }
                                    },
                                    onColAction = { action, c ->
                                        if (action != "COPY_COL" && !guardEditable()) return@WsSheetsGrid
                                        when (action) {
                                            "COPY_COL" -> copyColToClipboard(c)
                                            "PASTE_COL" -> {
                                                if (clipboardVal.isEmpty() && clipboardStyle == null) return@WsSheetsGrid
                                                mutateSheet { s ->
                                                    val nc = s.cells.toMutableMap()
                                                    val ns = s.styles.toMutableMap()
                                                    val rows = s.effectiveRowCount().coerceAtMost(40)
                                                    for (rr in 0 until rows) {
                                                        val kk = wsCellKey(rr, c)
                                                        if (clipboardVal.isNotEmpty()) nc[kk] = clipboardVal
                                                        clipboardStyle?.let { ns[kk] = it }
                                                    }
                                                    s.copy(cells = nc, styles = ns)
                                                }
                                                toast("Pasted into Column ${wsColLetter(c)}")
                                            }
                                            "INSERT_LEFT" -> { mutateSheet { it.insertColAt(c) }; toast("Column inserted") }
                                            "INSERT_LEFT_3" -> { mutateSheet { it.insertColsAt(c, 3) }; toast("3 columns inserted") }
                                            "INSERT_LEFT_5" -> { mutateSheet { it.insertColsAt(c, 5) }; toast("5 columns inserted") }
                                            "INSERT_RIGHT" -> { mutateSheet { it.insertColAt(c + 1) }; toast("Column inserted right") }
                                            "DELETE" -> { mutateSheet { it.deleteColAt(c) }; toast("Column deleted") }
                                            "CLEAR" -> { mutateSheet { it.clearColAt(c) }; formulaText = ""; toast("Column cleared") }
                                            "CLEAR_FORMAT" -> { mutateSheet { it.clearColFormat(c) }; toast("Column ${wsColLetter(c)} formatting cleared") }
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
                                    onAddInkStroke = { stroke -> if (guardEditable()) mutateSheet { it.copy(strokes = it.strokes + stroke) } },
                                    onEraseNear = { pos: Offset ->
                                        if (guardEditable()) mutateSheet { s -> s.copy(strokes = s.strokes.filterNot { st -> st.points.any { (it - pos).getDistance() < 28f } }) }
                                    },
                                    onZoomFactor = { factor ->
                                        zoomPercent = (zoomPercent * factor).roundToInt().coerceIn(50, 200)
                                    },
                                    hasClipboard = clipboardVal.isNotEmpty() || clipboardStyle != null,
                                    onUpdatePageBreak = { isRow, fromIdx, toIdx ->
                                        mutatePageSetup { ps ->
                                            if (isRow) {
                                                ps.copy(pageBreaks = (ps.pageBreaks - fromIdx) + toIdx)
                                            } else {
                                                ps.copy(colPageBreaks = (ps.colPageBreaks - fromIdx) + toIdx)
                                            }
                                        }
                                        toast(if (isRow) "Row break moved to Row ${toIdx + 1}" else "Col break moved to ${wsColLetter(toIdx)}")
                                    },
                                    onAddPageBreakAt = { isRow, idx ->
                                        mutatePageSetup { ps ->
                                            if (isRow) {
                                                ps.copy(pageBreaks = if (idx in ps.pageBreaks) ps.pageBreaks - idx else ps.pageBreaks + idx)
                                            } else {
                                                ps.copy(colPageBreaks = if (idx in ps.colPageBreaks) ps.colPageBreaks - idx else ps.colPageBreaks + idx)
                                            }
                                        }
                                        toast(if (isRow) "Toggled row break at Row ${idx + 1}" else "Toggled col break at ${wsColLetter(idx)}")
                                    },
                                    onResetPageBreaks = {
                                        mutatePageSetup { it.copy(pageBreaks = emptySet(), colPageBreaks = emptySet()) }
                                        toast("All page breaks reset")
                                    },
                                    onToggleOrientation = {
                                        val nextOri = if (pageSetup.orientation.equals("Landscape", true)) "Portrait" else "Landscape"
                                        mutatePageSetup { it.copy(orientation = nextOri) }
                                        toast("Orientation: $nextOri")
                                    },
                                    onCyclePaperSize = {
                                        val sizes = listOf("A4", "Letter", "Legal", "A3")
                                        val idx = sizes.indexOfFirst { it.equals(pageSetup.paperSize, true) }
                                        val nextSize = sizes[(idx + 1) % sizes.size]
                                        mutatePageSetup { it.copy(paperSize = nextSize) }
                                        toast("Paper Size: $nextSize")
                                    },
                                    onCycleMarginPreset = {
                                        val nextPreset = when (pageSetup.marginPreset) {
                                            "Normal" -> "Narrow"
                                            "Narrow" -> "Wide"
                                            else -> "Normal"
                                        }
                                        mutatePageSetup { ps ->
                                            when (nextPreset) {
                                                "Narrow" -> ps.copy(marginPreset = "Narrow", leftIn = 0.25f, rightIn = 0.25f, topIn = 0.45f, bottomIn = 0.45f)
                                                "Wide" -> ps.copy(marginPreset = "Wide", leftIn = 1.0f, rightIn = 1.0f, topIn = 1.0f, bottomIn = 1.0f)
                                                else -> ps.copy(marginPreset = "Normal", leftIn = 0.7f, rightIn = 0.7f, topIn = 0.75f, bottomIn = 0.75f)
                                            }
                                        }
                                        toast("Margins: $nextPreset")
                                    },
                                    onToggleFitToOnePage = {
                                        val nextFit = !pageSetup.fitToOnePage
                                        mutatePageSetup { ps ->
                                            ps.copy(
                                                fitToOnePage = nextFit,
                                                fitWidthPages = if (nextFit) 1 else 0,
                                                fitHeightPages = if (nextFit) 1 else 0
                                            )
                                        }
                                        toast(if (nextFit) "Fit to 1 Page enabled" else "Auto scaling restored")
                                    },
                                    onSetPrintAreaToSelection = {
                                        val area = selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef()
                                            ?: selectedRowRange?.let { "A${it.first + 1}:${wsColLetter((currentSheet.effectiveColCount() - 1).coerceAtLeast(0))}${it.last + 1}" }
                                            ?: selectedColRange?.let { "${wsColLetter(it.first)}1:${wsColLetter(it.last)}${currentSheet.effectiveRowCount()}" }
                                            ?: "A1:$selectedKey"
                                        mutatePageSetup { it.copy(printArea = area) }
                                        toast("Print Area: $area")
                                    },
                                    onCopySelection = {
                                        when {
                                            selectedCellRange != null && !selectedCellRange!!.isSingleCell -> copyCellRangeToClipboard(selectedCellRange!!)
                                            selectedRowRange != null -> copyRowToClipboard(selectedRowRange!!.first)
                                            selectedColRange != null -> copyColToClipboard(selectedColRange!!.first)
                                            else -> {
                                                clipboardVal = currentSheet.cells[selectedKey].orEmpty()
                                                clipboardComputed = evaluatedValues[selectedKey] ?: clipboardVal
                                                clipboardStyle = currentSheet.styles[selectedKey]
                                                clipboardManager.setText(AnnotatedString(clipboardComputed))
                                                toast("Copied $selectedKey")
                                            }
                                        }
                                    },
                                    onMergeCellRange = { rng ->
                                        if (guardEditable()) {
                                            mutateSheet { it.mergeCellRange(rng, centerAlign = true) }
                                            toast("Merged ${rng.formatRef()}")
                                        }
                                    },
                                    onClearSelection = {
                                        selectedRowRange = null
                                        selectedColRange = null
                                        selectedCellRange = null
                                        selectAll = false
                                    },
                                    lastInsertRowCount = lastInsertRowCounts[currentSheet.id] ?: 1,
                                    lastInsertColCount = lastInsertColCounts[currentSheet.id] ?: 1,
                                    onInsertRowsCount = { r, cnt ->
                                        if (guardEditable()) {
                                            val safe = cnt.coerceIn(1, 99)
                                            lastInsertRowCounts[currentSheet.id] = safe
                                            mutateSheet { it.insertRowsAt(r, safe) }
                                            toast("Inserted $safe row(s)")
                                        }
                                    },
                                    onInsertColsCount = { c, cnt ->
                                        if (guardEditable()) {
                                            val safe = cnt.coerceIn(1, 99)
                                            lastInsertColCounts[currentSheet.id] = safe
                                            mutateSheet { it.insertColsAt(c, safe) }
                                            toast("Inserted $safe column(s)")
                                        }
                                    },
                                    onSetRowHeight = { r, h ->
                                        if (guardEditable()) {
                                            mutateSheet { s -> s.copy(rowHeightsDp = s.rowHeightsDp + (r to h.coerceIn(16f, 140f))) }
                                        }
                                    },
                                    onSetColWidth = { c, w ->
                                        if (guardEditable()) {
                                            mutateSheet { s -> s.copy(colWidthsDp = s.colWidthsDp + (c to w.coerceIn(36f, 280f))) }
                                        }
                                    },
                                    onSetCellFillColor = { r, c, col ->
                                        if (guardEditable()) {
                                            val k = wsCellKey(r, c)
                                            mutateSheet { s ->
                                                val cur = s.styles[k] ?: WsCellStyle()
                                                s.copy(styles = s.styles + (k to cur.copy(fillColor = col)))
                                            }
                                        }
                                    },
                                    onSetCellTextColor = { r, c, col ->
                                        if (guardEditable()) {
                                            val k = wsCellKey(r, c)
                                            mutateSheet { s ->
                                                val cur = s.styles[k] ?: WsCellStyle()
                                                s.copy(styles = s.styles + (k to cur.copy(textColor = col)))
                                            }
                                        }
                                    },
                                    onOpenFormatCells = { r, c ->
                                        if (guardEditable()) {
                                            selectCell(r, c)
                                            formatCellsTarget = r to c
                                            showFormatCellsDialog = true
                                        }
                                    },
                                    onOpenHyperlink = { r, c ->
                                        if (guardEditable()) {
                                            selectCell(r, c)
                                            linkTargetKey = wsCellKey(r, c)
                                            showLinkDialog = true
                                        }
                                    },
                                    onUpdatePrintAreaBounds = { minR, maxR, minC, maxC ->
                                        val area = PrintEngine.formatPrintAreaBounds(minR, maxR, minC, maxC)
                                        mutatePageSetup { it.copy(printArea = area) }
                                        toast("Print Area: $area")
                                    },
                                    escDismissSignal = escDismissSignal,
                                    onContextMenuOpenChanged = { isSheetContextMenuOpen = it },
                                    onEscKey = { performEscKey() },
                                    onTabKey = { performTabKey() },
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                )

                                        }
                                        WsAiFloatingFab(
                                            accent = palette.themeAccent,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 14.dp, bottom = 14.dp),
                                            onClick = { showAiCopilot = true }
                                        )
                                        if (!ribbonPinned && transientRibbonOpen) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.08f))
                                                    .clickable(
                                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                        indication = null
                                                    ) { transientRibbonOpen = false }
                                            )
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = transientRibbonOpen,
                                                enter = fadeIn() + slideInVertically { if (isBottomDocked) it / 4 else -it / 4 },
                                                exit = fadeOut() + slideOutVertically { if (isBottomDocked) it / 4 else -it / 4 },
                                                modifier = Modifier.align(if (isBottomDocked) Alignment.BottomCenter else Alignment.TopCenter)
                                            ) {
                                                CompositionLocalProvider(LocalDensity provides scaledSheetsDensity) {
                                                    sheetsRibbonContent()
                                                }
                                            }
                                        }
                                    }

                                    if (isBottomDocked) {
                                        sheetsRibbonChrome()
                                    }
                                }

                                // Smart Thumb-Zone Contextual Bar (Live Math Stats, Insert Row/Col Stepper, Height/Width)
                                WsSelectionContextualBar(
                                    sheet = currentSheet,
                                    evaluatedValues = evaluatedValues,
                                    selectedRowRange = selectedRowRange,
                                    selectedColRange = selectedColRange,
                                    selectAll = selectAll,
                                    lastInsertRowCount = lastInsertRowCounts[currentSheet.id] ?: 1,
                                    lastInsertColCount = lastInsertColCounts[currentSheet.id] ?: 1,
                                    hasClipboard = clipboardVal.isNotEmpty() || clipboardStyle != null,
                                    selectedCellRange = selectedCellRange,
                                    onCopySelectionRange = {
                                        when {
                                            selectedCellRange != null && !selectedCellRange!!.isSingleCell -> copyCellRangeToClipboard(selectedCellRange!!)
                                            selectedRowRange != null -> copyRowToClipboard(selectedRowRange!!.first)
                                            selectedColRange != null -> copyColToClipboard(selectedColRange!!.first)
                                        }
                                    },
                                    onMergeCellRange = { rng ->
                                        if (guardEditable()) {
                                            mutateSheet { it.mergeCellRange(rng, centerAlign = true) }
                                            toast("Merged ${rng.formatRef()}")
                                        }
                                    },
                                    onClearSelectionFormatOnly = {
                                        if (guardEditable()) {
                                            mutateSheet { s ->
                                                when {
                                                    selectAll -> s.copy(styles = emptyMap())
                                                    selectedCellRange != null -> s.clearCellRangeFormat(selectedCellRange!!)
                                                    selectedRowRange != null -> s.clearRowRangeFormat(selectedRowRange!!)
                                                    selectedColRange != null -> s.clearColRangeFormat(selectedColRange!!)
                                                    else -> s
                                                }
                                            }
                                            toast("Formatting cleared")
                                        }
                                    },
                                    onSetPrintAreaSelection = {
                                        val area = selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef()
                                            ?: selectedRowRange?.let { "A${it.first + 1}:${wsColLetter((currentSheet.effectiveColCount() - 1).coerceAtLeast(0))}${it.last + 1}" }
                                            ?: selectedColRange?.let { "${wsColLetter(it.first)}1:${wsColLetter(it.last)}${currentSheet.effectiveRowCount()}" }
                                            ?: "A1:$selectedKey"
                                        mutatePageSetup { it.copy(printArea = area) }
                                        toast("Print Area: $area")
                                    },
                                    onInsertRowsCount = { rng, cnt ->
                                        if (guardEditable()) {
                                            val safe = cnt.coerceIn(1, 99)
                                            lastInsertRowCounts[currentSheet.id] = safe
                                            mutateSheet { it.insertRowsAt(rng.first, safe) }
                                            toast("Inserted $safe row(s)")
                                        }
                                    },
                                    onInsertColsCount = { rng, cnt ->
                                        if (guardEditable()) {
                                            val safe = cnt.coerceIn(1, 99)
                                            lastInsertColCounts[currentSheet.id] = safe
                                            mutateSheet { it.insertColsAt(rng.first, safe) }
                                            toast("Inserted $safe column(s)")
                                        }
                                    },
                                    onSetRowHeightRange = { rng, h ->
                                        if (guardEditable()) {
                                            val safeH = h.coerceIn(16f, 140f)
                                            mutateSheet { s ->
                                                val updates = rng.associateWith { safeH }
                                                s.copy(rowHeightsDp = s.rowHeightsDp + updates)
                                            }
                                        }
                                    },
                                    onSetColWidthRange = { rng, w ->
                                        if (guardEditable()) {
                                            val safeW = w.coerceIn(36f, 280f)
                                            mutateSheet { s ->
                                                val updates = rng.associateWith { safeW }
                                                s.copy(colWidthsDp = s.colWidthsDp + updates)
                                            }
                                        }
                                    },
                                    onAutoFitColRange = { rng ->
                                        if (guardEditable()) {
                                            mutateSheet { s ->
                                                var next = s
                                                for (cc in rng) next = next.autoFitCol(cc)
                                                next
                                            }
                                            toast("Auto-fitted column(s)")
                                        }
                                    },
                                    onSortCol = { col, asc ->
                                        if (guardEditable()) {
                                            mutateSheet { it.sortByColumn(col, asc) }
                                            toast(if (asc) "Sorted ${wsColLetter(col)} A–Z" else "Sorted ${wsColLetter(col)} Z–A")
                                        }
                                    },
                                    onPasteSelection = {
                                        if (guardEditable()) {
                                            mutateSheet { s ->
                                                val nc = s.cells.toMutableMap()
                                                val ns = s.styles.toMutableMap()
                                                selectedCellRange?.cellKeys()?.forEach { k ->
                                                    if (clipboardVal.isNotEmpty()) nc[k] = clipboardVal
                                                    clipboardStyle?.let { ns[k] = it }
                                                }
                                                selectedRowRange?.forEach { rr ->
                                                    for (cc in 0 until s.effectiveColCount().coerceAtMost(20)) {
                                                        val k = wsCellKey(rr, cc)
                                                        if (clipboardVal.isNotEmpty()) nc[k] = clipboardVal
                                                        clipboardStyle?.let { ns[k] = it }
                                                    }
                                                }
                                                selectedColRange?.forEach { cc ->
                                                    for (rr in 0 until s.effectiveRowCount().coerceAtMost(40)) {
                                                        val k = wsCellKey(rr, cc)
                                                        if (clipboardVal.isNotEmpty()) nc[k] = clipboardVal
                                                        clipboardStyle?.let { ns[k] = it }
                                                    }
                                                }
                                                s.copy(cells = nc, styles = ns)
                                            }
                                            toast("Pasted across selection")
                                        }
                                    },
                                    onClearSelectionCells = {
                                        if (guardEditable()) {
                                            mutateSheet { s ->
                                                when {
                                                    selectAll -> s.copy(cells = emptyMap())
                                                    selectedCellRange != null -> s.clearCellRange(selectedCellRange!!)
                                                    selectedRowRange != null -> s.clearRowRange(selectedRowRange!!)
                                                    selectedColRange != null -> s.clearColRange(selectedColRange!!)
                                                    else -> s
                                                }
                                            }
                                            formulaText = ""
                                            toast("Cleared selection")
                                        }
                                    },
                                    onDeleteSelectionRange = {
                                        if (guardEditable()) {
                                            when {
                                                selectedRowRange != null -> {
                                                    val rng = selectedRowRange!!
                                                    mutateSheet { it.deleteRowRange(rng) }
                                                    selectedRowRange = null
                                                    toast("Deleted selected row(s)")
                                                }
                                                selectedColRange != null -> {
                                                    val rng = selectedColRange!!
                                                    mutateSheet { it.deleteColRange(rng) }
                                                    selectedColRange = null
                                                    toast("Deleted selected column(s)")
                                                }
                                            }
                                        }
                                    },
                                    onClearSelectionMode = {
                                        selectedRowRange = null
                                        selectedColRange = null
                                        selectedCellRange = null
                                        selectAll = false
                                    },
                                    onToast = ::toast
                                )

                                // Fixed unscaled sheet tab strip & bottom status bar
                                WsSheetTabStrip(
                                    sheets = sheets,
                                    activeIndex = activeSheetIndex,
                                    onSelectSheet = {
                                        commitPendingCell()
                                        activeSheetIndex = it
                                        selectedRowRange = null
                                        selectedColRange = null
                                        selectedCellRange = null
                                        selectAll = false
                                        formulaText = sheets[it].cells[selectedKey].orEmpty()
                                        pushWorkbook()
                                    },
                                    onAddSheet = {
                                        commitPendingCell()
                                        val nextNum = sheets.size + 1
                                        sheets.add(WsSheetData("s_$nextNum", "Sheet$nextNum"))
                                        activeSheetIndex = sheets.lastIndex
                                        selectedRowRange = null
                                        selectedColRange = null
                                        selectedCellRange = null
                                        selectAll = false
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
                                    },
                                    onSetSheetTabColor = { idx, hex ->
                                        sheets[idx] = sheets[idx].copy(tabColorHex = hex)
                                        pushWorkbook()
                                        toast(if (hex == null) "Tab color reset" else "Tab color updated")
                                    },
                                    onMoveSheet = { fromIdx, toIdx ->
                                        if (fromIdx in sheets.indices && toIdx in sheets.indices && fromIdx != toIdx) {
                                            val curId = sheets[activeSheetIndex].id
                                            val moved = sheets.removeAt(fromIdx)
                                            sheets.add(toIdx, moved)
                                            activeSheetIndex = sheets.indexOfFirst { it.id == curId }.coerceAtLeast(0)
                                            pushWorkbook()
                                        }
                                    }
                                )

                                val sheetsShowEditKeys = isInlineEditing ||
                                    isFormulaBarFocused ||
                                    isImeOpen ||
                                    formulaText != currentSheet.cells[selectedKey].orEmpty() ||
                                    selectedRowRange != null ||
                                    selectedColRange != null ||
                                    selectedCellRange != null ||
                                    selectAll ||
                                    sheetFormatPainterStyle != null ||
                                    isSheetContextMenuOpen
                                WsStatusBar(
                                    statusText = liveSelectionStatus,
                                    viewMode = viewMode,
                                    zoomPercent = zoomPercent,
                                    onSetViewMode = { viewMode = it },
                                    onZoomChange = { zoomPercent = it },
                                    showEditKeys = sheetsShowEditKeys,
                                    onEscKey = { performEscKey() },
                                    onTabKey = { performTabKey() },
                                    onEnterKey = { performEnterKey() }
                                )
                            }

                            WsSuiteApp.WRITER -> DocsEditorScreen(uiState = docsUiState)

                            WsSuiteApp.PDF -> {
                                val pdfFile = remember(slotTab.fileEntry.path) { java.io.File(slotTab.fileEntry.path) }
                                PdfViewerArea(
                                    file = pdfFile,
                                    title = slotTab.fileEntry.title,
                                    modifier = Modifier.fillMaxSize(),
                                    onPrintClick = { showPrintPreview = true },
                                    onSavePdfCopy = {
                                        toast("PDF file ready: ${slotTab.fileEntry.title}")
                                    },
                                    onSharePdf = {
                                        onShareFile()
                                    }
                                )
                            }

                            WsSuiteApp.SLIDES -> {
                                val slidesRibbonContent: @Composable () -> Unit = {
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
                                        onSetTransition = { tr ->
                                            slideItems[activeSlideIndex] = slideItems[activeSlideIndex].copy(transition = tr)
                                            onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                                            toast("Transition: ${tr.label}")
                                        },
                                        onStartSlideshow = { showSlideshow = true },
                                        onCommandExecuted = { if (!ribbonPinned) transientRibbonOpen = false }
                                    )
                                }
                                val baseDensity = LocalDensity.current
                                val slidesRibbonScale = (slideZoomPercent / 100f).coerceIn(0.76f, 1.28f)
                                val scaledSlidesDensity = remember(baseDensity, slidesRibbonScale) {
                                    Density(baseDensity.density * slidesRibbonScale, baseDensity.fontScale)
                                }
                                val isSlidesBottomDocked = ribbonDockPosition == RibbonDockPosition.BOTTOM
                                fun syncSlidesToDeck() {
                                    onUpdateSlides(
                                        slideDeck
                                            .withUpdatedWsSlides(slideItems.toList(), activeSlideIndex)
                                            .withUpdatedWsInkStrokes(slideStrokes.toList())
                                    )
                                }
                                val slidesRibbonChrome: @Composable () -> Unit = {
                                    CompositionLocalProvider(LocalDensity provides scaledSlidesDensity) {
                                        if (isSlidesBottomDocked && ribbonPinned) {
                                            slidesRibbonContent()
                                        }
                                        WsRibbonTabStrip(
                                            tabs = WsSlidesRibbonTab.entries.map { it.label },
                                            selectedIndex = slidesTab.ordinal,
                                            isPinned = ribbonPinned,
                                            isOverlayOpen = transientRibbonOpen,
                                            onTogglePin = {
                                                ribbonPinned = !ribbonPinned
                                                transientRibbonOpen = false
                                            },
                                            onToggleDock = onToggleRibbonDock,
                                            isBottomDocked = isSlidesBottomDocked,
                                            onFileClick = {
                                                transientRibbonOpen = false
                                                backstageSection = WsBackstageSection.RECENT
                                                showBackstage = true
                                            },
                                            onSelectTab = { idx ->
                                                val chosen = WsSlidesRibbonTab.entries[idx]
                                                if (!ribbonPinned) {
                                                    if (transientRibbonOpen && slidesTab == chosen) {
                                                        transientRibbonOpen = false
                                                    } else {
                                                        slidesTab = chosen
                                                        transientRibbonOpen = true
                                                    }
                                                } else {
                                                    slidesTab = chosen
                                                }
                                                if (chosen != WsSlidesRibbonTab.DRAW) activeDrawTool = WsDrawTool.SELECT
                                            }
                                        )
                                        if (!isSlidesBottomDocked && ribbonPinned) {
                                            slidesRibbonContent()
                                        }
                                    }
                                }

                                // Unified pinch-zoom region scaling Slides ribbon & canvas while keeping top bars and status bar fixed
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .twoFingerPinchZoom { factor ->
                                            slideZoomPercent = (slideZoomPercent * factor).roundToInt().coerceIn(50, 200)
                                        }
                                ) {
                                    if (!isSlidesBottomDocked) {
                                        slidesRibbonChrome()
                                    }
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        WsSlidesCanvas(
                                            slides = slideItems,
                                            activeIndex = activeSlideIndex,
                                            transition = slideTransition,
                                            drawTool = activeDrawTool,
                                            strokes = slideStrokes,
                                            zoomPercent = slideZoomPercent,
                                            viewMode = slidesViewMode,
                                            onAddStroke = {
                                                slideStrokes.add(it)
                                                syncSlidesToDeck()
                                            },
                                            onEraseNear = { pos ->
                                                // Erase only strokes belonging to the active slide
                                                slideStrokes.removeAll { st ->
                                                    st.pageIndex == activeSlideIndex && st.points.any { (it - pos).getDistance() < 28f }
                                                }
                                                syncSlidesToDeck()
                                            },
                                            onSelectSlide = { activeSlideIndex = it },
                                            onMoveSlide = { fromIdx, toIdx ->
                                                if (fromIdx in slideItems.indices && toIdx in slideItems.indices && fromIdx != toIdx) {
                                                    val moved = slideItems.removeAt(fromIdx)
                                                    slideItems.add(toIdx, moved)
                                                    activeSlideIndex = toIdx
                                                    syncSlidesToDeck()
                                                }
                                            },
                                            onUpdateTitle = {
                                                slideItems[activeSlideIndex] = slideItems[activeSlideIndex].copy(title = it)
                                                syncSlidesToDeck()
                                            },
                                            onUpdateSubtitle = {
                                                slideItems[activeSlideIndex] = slideItems[activeSlideIndex].copy(subtitle = it)
                                                syncSlidesToDeck()
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        WsAiFloatingFab(
                                            accent = palette.themeAccent,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 14.dp, bottom = 14.dp),
                                            onClick = { showAiCopilot = true }
                                        )
                                        if (!ribbonPinned && transientRibbonOpen) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.08f))
                                                    .clickable(
                                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                        indication = null
                                                    ) { transientRibbonOpen = false }
                                            )
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = transientRibbonOpen,
                                                enter = fadeIn() + slideInVertically { if (isSlidesBottomDocked) it / 4 else -it / 4 },
                                                exit = fadeOut() + slideOutVertically { if (isSlidesBottomDocked) it / 4 else -it / 4 },
                                                modifier = Modifier.align(if (isSlidesBottomDocked) Alignment.BottomCenter else Alignment.TopCenter)
                                            ) {
                                                CompositionLocalProvider(LocalDensity provides scaledSlidesDensity) {
                                                    slidesRibbonContent()
                                                }
                                            }
                                        }
                                    }
                                    if (isSlidesBottomDocked) {
                                        slidesRibbonChrome()
                                    }
                                }

                                // Fixed unscaled bottom status bar with Slides Page Break toggle & Reset 100% pill
                                WsStatusBar(
                                    statusText = "Slide ${activeSlideIndex + 1} of ${slideItems.size} • ${slideTransition.label}",
                                    viewMode = WsSheetViewMode.NORMAL,
                                    zoomPercent = slideZoomPercent,
                                    onSetViewMode = {},
                                    onZoomChange = { slideZoomPercent = it },
                                    slidesViewMode = slidesViewMode,
                                    onSetSlidesViewMode = { slidesViewMode = it }
                                )
                            }
                        }
                    }
                }
            }

            // Dimmed scrim over live editor + slide-in left-side File overlay drawer
            AnimatedVisibility(
                visible = showBackstage,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.44f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showBackstage = false }
                        )
                )
            }

            AnimatedVisibility(
                visible = showBackstage,
                enter = slideInHorizontally(
                    initialOffsetX = { -it },
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f)
                ) + fadeIn(tween(160)),
                exit = slideOutHorizontally(
                    targetOffsetX = { -it },
                    animationSpec = tween(180)
                ) + fadeOut(tween(140)),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.90f)
                        .widthIn(max = 520.dp)
                        .shadow(24.dp, RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp))
                        .clip(RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .testTag("file_backstage_overlay"),
                    color = palette.surfaceBg,
                    shape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp)
                ) {
                    WsBackstageView(
                        suite = activeSuite,
                        documentTitle = activeTab.fileEntry.title,
                        documentSummary = docSummaryText,
                        pageSetupSummary = pageSetupSummaryText,
                        autoSave = autoSave,
                        activeSection = backstageSection,
                        recentDocs = recentDocs,
                        onBack = { showBackstage = false },
                        onSelectSection = { backstageSection = it },
                        onOpenRecentDoc = { tabId ->
                            if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell()
                            onSelectTab(tabId)
                        },
                        onOpenRecentFile = { entry ->
                            if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell()
                            onOpenFileEntry(entry)
                        },
                        onImportDeviceFile = onImportFile,
                        onPickTemplate = { suite, tplId ->
                            showBackstage = false
                            val type = when (suite) {
                                WsSuiteApp.WRITER -> OfficeFileType.DOC
                                WsSuiteApp.SLIDES -> OfficeFileType.SLIDE
                                WsSuiteApp.SHEETS -> OfficeFileType.SHEET
                                WsSuiteApp.PDF -> OfficeFileType.PDF
                            }
                            onCreateFromTemplate(type, tplId)
                        },
                        onSaveNow = {
                            if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell()
                            onSaveNow()
                            toast("Saved ${activeTab.fileEntry.title}")
                        },
                        onRenameSaveAs = { newTitle ->
                            if (activeSuite == WsSuiteApp.SHEETS) commitPendingCell()
                            onRenameActiveDoc(newTitle)
                            onSaveNow()
                            toast("Saved as $newTitle")
                        },
                        onOpenPrintPreview = { showPrintPreview = true },
                        onShareOriginal = onShareFile,
                        onExportPdf = onShare,
                        onSavePdfCopy = onSavePdf,
                        onOpenExportOptions = if (activeSuite == WsSuiteApp.WRITER) ({ showDocExportDialog = true }) else null,
                        onToggleAutoSave = onToggleAutoSave,
                        onCloseDocument = {
                            showBackstage = false
                            onCloseTab(activeTab.tabId)
                        }
                    )
                }
            }
        }

        // ---------- All Interactive Desktop Office Dialogs ----------
        if (showPageSetupDialog) {
            WsPageSetupDialog(
                initial = pageSetup,
                onDismiss = { showPageSetupDialog = false },
                onOpenPrintPreview = {
                    commitPendingCell()
                    showPageSetupDialog = false
                    showPrintPreview = true
                }
            ) {
                mutatePageSetup { _ -> it }
                mutateSheet { s -> s.copy(headerText = it.headerText, footerText = it.footerText) }
                showPageSetupDialog = false
                toast("Page Setup applied (${it.paperSize}, ${it.orientation})")
            }
        }
        if (showFindDialog) {
            WsFindReplaceDialog(
                sheet = currentSheet,
                initialTabReplace = findStartReplace,
                onDismiss = { showFindDialog = false },
                onJumpToMatch = { r, c -> selectCell(r, c) },
                onReplaceOne = { key, find, repl ->
                    mutateSheet { s ->
                        val replaced = s.cells[key].orEmpty().replace(find, repl, ignoreCase = true)
                        val next = if (replaced.isEmpty()) s.cells - key else s.cells + (key to replaced)
                        s.copy(cells = next)
                    }
                    formulaText = sheets[activeSheetIndex].cells[selectedKey].orEmpty()
                },
                onReplaceAll = { find, repl ->
                    var count = 0
                    mutateSheet { s ->
                        val next = s.cells.mapValues { (_, v) ->
                            if (v.contains(find, ignoreCase = true)) { count++; v.replace(find, repl, ignoreCase = true) } else v
                        }.filterValues { it.isNotEmpty() }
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
            val tgtKey = linkTargetKey ?: selectedKey
            WsHyperlinkDialog(
                cellKey = tgtKey,
                initialText = currentSheet.cells[tgtKey].orEmpty(),
                initialUrl = currentSheet.links[tgtKey].orEmpty(),
                onDismiss = { showLinkDialog = false; linkTargetKey = null },
                onSave = { lbl, url ->
                    mutateSheet { s -> s.copy(cells = s.cells + (tgtKey to lbl), links = s.links + (tgtKey to url)) }
                    if (tgtKey == selectedKey) formulaText = lbl
                    linkTargetKey = null
                }
            )
        }
        if (showFormatCellsDialog) {
            val tgtKey = wsCellKey(formatCellsTarget.first, formatCellsTarget.second)
            WsFormatCellsDialog(
                cellKey = tgtKey,
                initial = currentSheet.styles[tgtKey] ?: WsCellStyle(),
                onDismiss = { showFormatCellsDialog = false },
                onApply = { updatedStyle ->
                    mutateSheet { s -> s.copy(styles = s.styles + (tgtKey to updatedStyle)) }
                    toast("Formatted $tgtKey")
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
                        mutateDoc("Inserted text box") { d ->
                            val list = d.blocks.toMutableList()
                            list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.TEXT_BOX, text = txt))
                            d.copy(blocks = list)
                        }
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
            WsWriterWatermarkDialog(docModel.pageSetup.watermarkText, { showWatermarkDialog = false }) { wm ->
                mutateDoc("Updated watermark") { it.copy(pageSetup = it.pageSetup.copy(watermarkText = wm)) }
            }
        }
        // Go To Cell dialog for Find & Select -> Go To Cell
        if (showGoToDialog) {
            WsSingleTextDialog("Go To Cell", "Cell address (e.g. C12)", selectedKey, { showGoToDialog = false }) { addr ->
                val parsed = wsParseCellKey(addr.trim())
                if (parsed != null) selectCell(parsed.first, parsed.second)
                else toast("Invalid cell reference: $addr")
            }
        }
        // Search / Jump across slide titles, subtitles, and speaker notes
        if (showSlideSearchDialog) {
            WsSingleTextDialog("Find in Slides", "Search title, subtitle, or notes", "", { showSlideSearchDialog = false }) { query ->
                val q = query.trim()
                if (q.isNotEmpty()) {
                    val found = slideItems.indexOfFirst { s ->
                        s.title.contains(q, ignoreCase = true) ||
                            s.subtitle.contains(q, ignoreCase = true) ||
                            s.extraNotes.any { it.contains(q, ignoreCase = true) }
                    }
                    if (found >= 0) {
                        activeSlideIndex = found
                        toast("Jumped to Slide ${found + 1}")
                    } else {
                        toast("No slide matched \"$q\"")
                    }
                }
            }
        }
        // ---------- All Desktop Document Dialogs ----------
        when (writerDialog) {
            "FIND", "REPLACE", "GOTO" -> WsWriterFindReplaceDialog(
                doc = docModel,
                initialMode = writerDialog!!,
                totalPages = writerTotalPages,
                onDismiss = { writerDialog = null },
                onQueryChange = { writerSearchQuery = it },
                onJumpToBlock = { activeBlockIndex = it },
                onJumpToPage = { writerJumpPage = it },
                onReplaceAll = { find, repl ->
                    var count = 0
                    mutateDoc("Replaced '$find'") { d ->
                        d.copy(blocks = d.blocks.map { b ->
                            if (b.text.contains(find, ignoreCase = true)) {
                                count++; b.copy(text = b.text.replace(find, repl, ignoreCase = true))
                            } else b
                        })
                    }
                    toast("Replaced in $count paragraph(s)")
                }
            )
            "PARAGRAPH_OPTIONS" -> WsWriterParagraphDialog(activeWriterBlock.style, { writerDialog = null }) { nextSt ->
                mutateDoc("Paragraph settings") { d ->
                    val list = d.blocks.toMutableList()
                    if (list.isNotEmpty()) list[safeBlockIdx] = list[safeBlockIdx].copy(style = nextSt)
                    d.copy(blocks = list)
                }
            }
            "PAGE_SETUP" -> WsWriterPageSetupDialog(docModel.pageSetup, { writerDialog = null }) { nextSetup ->
                mutateDoc("Page setup") { it.copy(pageSetup = nextSetup) }
                toast("Page Setup applied")
            }
            "HEADER_FOOTER" -> WsWriterHeaderFooterDialog(docModel.pageSetup, activeTab.fileEntry.title, { writerDialog = null }) { h, f, nums ->
                mutateDoc("Header & Footer") { it.copy(pageSetup = it.pageSetup.copy(headerText = h, footerText = f, showPageNumbers = nums)) }
            }
            "WATERMARK" -> WsWriterWatermarkDialog(docModel.pageSetup.watermarkText, { writerDialog = null }) { wm ->
                mutateDoc("Watermark") { it.copy(pageSetup = it.pageSetup.copy(watermarkText = wm)) }
            }
            "INSERT_TABLE" -> WsWriterInsertTableDialog({ writerDialog = null }) { r, c ->
                val rows = List(r) { ri -> List(c) { ci -> if (ri == 0) "Col ${ci + 1}" else "" } }
                mutateDoc("Inserted $r×$c table") { d ->
                    val list = d.blocks.toMutableList()
                    list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.TABLE, tableRows = rows))
                    d.copy(blocks = list)
                }
                activeBlockIndex = safeBlockIdx + 1
            }
            "EQUATION" -> WsWriterEquationDialog({ writerDialog = null }) { eq ->
                mutateDoc("Inserted equation") { d ->
                    val list = d.blocks.toMutableList()
                    list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.EQUATION, text = eq))
                    d.copy(blocks = list)
                }
            }
            "SYMBOL" -> WsWriterSymbolDialog({ writerDialog = null }) { sym ->
                mutateDoc { d ->
                    val list = d.blocks.toMutableList()
                    if (list.isNotEmpty()) list[safeBlockIdx] = list[safeBlockIdx].copy(text = list[safeBlockIdx].text + sym)
                    d.copy(blocks = list)
                }
            }
            "EDITOR" -> WsWriterEditorReportDialog(docModel.analyzeDocument(), { writerDialog = null }) { idx ->
                activeBlockIndex = idx
            }
            "NAV_PANE" -> WsWriterNavPaneDialog(docModel.blocks, { writerDialog = null }) { idx ->
                activeBlockIndex = idx
            }
            "ADD_COMMENT" -> WsSingleTextDialog("New Comment", "Comment on paragraph ${safeBlockIdx + 1}", "", { writerDialog = null }) { msg ->
                if (msg.isNotBlank()) {
                    mutateDoc("Added comment") { d ->
                        d.copy(comments = d.comments + DocComment(blockId = activeWriterBlock.id, message = msg))
                    }
                    toast("Comment added")
                }
            }
            "VIEW_COMMENTS" -> WsWriterCommentsDialog(
                comments = docModel.comments,
                onDismiss = { writerDialog = null },
                onDelete = { cid -> mutateDoc { d -> d.copy(comments = d.comments.filterNot { it.id == cid }) } },
                onJumpToBlockId = { bid -> val idx = docModel.blocks.indexOfFirst { it.id == bid }; if (idx >= 0) activeBlockIndex = idx }
            )
            "HYPERLINK" -> WsSingleTextDialog("Insert Link URL", "https://...", activeWriterBlock.hyperlinkUrl.orEmpty(), { writerDialog = null }) { url ->
                mutateDoc("Updated link") { d ->
                    val list = d.blocks.toMutableList()
                    if (list.isNotEmpty()) list[safeBlockIdx] = list[safeBlockIdx].copy(hyperlinkUrl = url.ifBlank { null })
                    d.copy(blocks = list)
                }
            }
            "WORDART" -> WsSingleTextDialog("Insert Styled Banner", "Display title text", "ANNUAL REPORT", { writerDialog = null }) { txt ->
                if (txt.isNotBlank()) {
                    mutateDoc("Inserted Styled Banner") { d ->
                        val list = d.blocks.toMutableList()
                        list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.TITLE, text = txt.uppercase(), style = TextFormatStyle(fontSizeSp = 24f, bold = true, textColorHex = "#185ABD", paragraphShadingHex = "#EEF2FF", align = shree.office.model.HorizontalAlign.CENTER)))
                        d.copy(blocks = list)
                    }
                }
            }
            "CITATION" -> WsSingleTextDialog("Insert Citation (APA/MLA)", "Author (Year). Title.", "(Smith, 2026)", { writerDialog = null }) { cite ->
                if (cite.isNotBlank()) {
                    mutateDoc("Inserted citation") { d ->
                        val list = d.blocks.toMutableList()
                        list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.CITATION, text = cite))
                        d.copy(blocks = list)
                    }
                }
            }
            "REVISIONS" -> WsWriterCommentsDialog(
                comments = docModel.revisions.map { DocComment(id = it.id, blockId = "", author = it.author, message = it.summary) },
                onDismiss = { writerDialog = null },
                onDelete = { rid -> mutateDoc { d -> d.copy(revisions = d.revisions.filterNot { it.id == rid }) } },
                onJumpToBlockId = {}
            )
        }
        if (showPrintPreview) {
            WsPrintPreviewDialog(
                tab = activeTab,
                onShareFile = onShareFile,
                onSharePdf = onShare,
                onSavePdf = onSavePdf,
                onDismiss = { showPrintPreview = false }
            )
        }
        if (showDocExportDialog && activeSuite == WsSuiteApp.WRITER) {
            WsDocumentExportDialog(
                doc = docModel,
                documentTitle = activeTab.fileEntry.title,
                pageCount = writerTotalPages,
                onShareFormat = onExportDocFormat,
                onSaveFormatToDevice = onSaveDocFormat,
                onOpenPrintPreview = { showPrintPreview = true },
                onDismiss = { showDocExportDialog = false }
            )
        }
        if (showSlideshow) {
            WsSlideshowPlayer(slideItems, slideTransition) { showSlideshow = false }
        }
        if (showMasterCommands) {
            val isDocMode = activeSuite == WsSuiteApp.WRITER
            val cmdList = remember(
                activeSuite,
                docModel,
                safeBlockIdx,
                writerViewMode,
                writerShowRuler,
                writerShowMarks,
                writerDrawKind,
                writerFormatPainter,
                currentSheet,
                selectedRow,
                selectedCol,
                pageSetup,
                viewMode,
                showFormulas,
                zoomPercent
            ) {
                if (isDocMode) {
                    buildWriterMasterCommands(
                        uiState = docsUiState,
                        onSave = { onSaveNow(); toast("Saved") },
                        onShare = onShare,
                        onPrintPreview = { showPrintPreview = true },
                        onOpenSaveAs = { showSaveAsDialog = true },
                        onCommitCellToast = ::toast
                    )
                } else {
                    buildSheetsMasterCommands(
                        currentSheet = currentSheet,
                        selectedRow = selectedRow,
                        selectedCol = selectedCol,
                        selectedKey = selectedKey,
                        evaluatedValues = evaluatedValues,
                        pageSetup = pageSetup,
                        viewMode = viewMode,
                        showFormulas = showFormulas,
                        zoomPercent = zoomPercent,
                        onPrintPreview = { showPrintPreview = true },
                        onSave = { commitPendingCell(); onSaveNow(); toast("Saved") },
                        onShare = onShare,
                        onImportCsv = onImportFile,
                        onOpenFindReplace = { repl -> findStartReplace = repl; showFindDialog = true },
                        onMutateSheet = ::mutateSheet,
                        onAddPivotSheet = {
                            val p = currentSheet.buildPivotSheet("Pivot_${sheets.size}", (selectedCol - 1).coerceAtLeast(0), selectedCol, evaluatedValues)
                            sheets.add(p)
                            activeSheetIndex = sheets.lastIndex
                            pushWorkbook()
                            toast("Created Pivot sheet")
                        },
                        onAddStatsSheet = {
                            val st = currentSheet.buildStatsSheet("Stats_${sheets.size}", selectedCol, evaluatedValues)
                            sheets.add(st)
                            activeSheetIndex = sheets.lastIndex
                            pushWorkbook()
                            toast("Descriptive Statistics sheet created")
                        },
                        onAddForecastSheet = {
                            val fc = currentSheet.buildForecastSheet("Forecast_${sheets.size}", selectedCol, evaluatedValues)
                            sheets.add(fc)
                            activeSheetIndex = sheets.lastIndex
                            pushWorkbook()
                            toast("Forecast sheet created")
                        },
                        onOpenDialog = { dlg ->
                            when (dlg) {
                                "LINK" -> showLinkDialog = true
                                "COMMENT" -> { commentTargetKey = selectedKey; showCommentDialog = true }
                                "TEXTBOX" -> showTextBoxDialog = true
                                "PAGE_SETUP" -> showPageSetupDialog = true
                                "FUNCTIONS" -> showFunctionPicker = true
                                "NAMES" -> showNameManager = true
                                "EVALUATE" -> showEvaluateDialog = true
                                "ERRORS" -> showErrorCheckDialog = true
                                "TEXT_TO_COLS" -> showTextToColsDialog = true
                                "VALIDATION" -> showValidationDialog = true
                                "GOAL_SEEK" -> showGoalSeekDialog = true
                            }
                        },
                        onInsertFormula = ::insertFormulaHelper,
                        onUpdatePageSetup = { transform -> mutatePageSetup(transform) },
                        onSetViewMode = { viewMode = it },
                        onToggleShowFormulas = { showFormulas = !showFormulas },
                        onSetZoom = { zoomPercent = it },
                        onToast = ::toast
                    )
                }
            }
            WsMasterCommandDialog(
                title = if (isDocMode) "Document Command Index" else "Spreadsheet Command Index",
                accent = if (isDocMode) palette.writerBlue else palette.sheetsGreen,
                commands = cmdList,
                onDismiss = { showMasterCommands = false }
            )
        }

        // In-editor AI Copilot modal wired directly to the floating workspace AI button
        if (showAiCopilot) {
            when (activeSuite) {
                WsSuiteApp.SHEETS -> {
                    val tempWb = remember(sheets.toList(), activeSheetIndex) {
                        wb.updateFromWsSheets(sheets.toList(), activeSheetIndex)
                    }
                    val modelSheet = tempWb.sheets.getOrElse(activeSheetIndex) { tempWb.sheets.first() }
                    val evalTyped = remember(tempWb, activeSheetIndex) {
                        FormulaEngine.evaluateWorksheet(tempWb, activeSheetIndex)
                    }
                    SheetAiCopilotDialog(
                        sheet = modelSheet,
                        evaluated = evalTyped,
                        activeRange = selectedKey,
                        onInsertFormula = { formula ->
                            if (guardEditable()) {
                                formulaText = formula
                                commitPendingCell()
                                toast("Inserted $formula")
                            }
                        },
                        onExecuteAction = { action ->
                            if (guardEditable()) {
                                when (action) {
                                    is AiSheetAction.ApplyFilter -> {
                                        mutateSheet {
                                            it.copy(hasFilter = true, filterHeaderRow = action.headerRow)
                                        }
                                        toast("Applied AutoFilter at Row ${action.headerRow + 1} ⚡")
                                    }
                                    is AiSheetAction.InsertRows -> {
                                        mutateSheet {
                                            it.insertRowsAt(action.atRow, action.count)
                                        }
                                        toast("Inserted ${action.count} rows at Row ${action.atRow + 1} ⚡")
                                    }
                                    is AiSheetAction.InsertCols -> {
                                        mutateSheet {
                                            it.insertColsAt(action.atCol, action.count)
                                        }
                                        toast("Inserted ${action.count} columns ⚡")
                                    }
                                    is AiSheetAction.DeleteRows -> {
                                        mutateSheet {
                                            it.deleteRowRange(action.range)
                                        }
                                        toast("Deleted rows ⚡")
                                    }
                                    is AiSheetAction.DeleteCols -> {
                                        mutateSheet {
                                            it.deleteColRange(action.range)
                                        }
                                        toast("Deleted columns ⚡")
                                    }
                                    is AiSheetAction.SortColumn -> {
                                        val colName = SpreadsheetUtils.colIndexToName(action.colIndex)
                                        mutateSheet {
                                            it.sortByColumn(action.colIndex, action.ascending)
                                        }
                                        toast("Sorted column $colName ⚡")
                                    }
                                    is AiSheetAction.AutoFit -> {
                                        mutateSheet {
                                            if (action.isCol) it.autoFitCol(action.index) else it.autoFitRow(action.index)
                                        }
                                        toast("AutoFit applied ⚡")
                                    }
                                    is AiSheetAction.ClearFormat -> {
                                        mutateSheet {
                                            it.copy(styles = emptyMap())
                                        }
                                        toast("Cleared formatting ⚡")
                                    }
                                }
                            }
                        },
                        onOpenSettings = { showAiEngineModal = true },
                        onMinimize = { showAiCopilot = false },
                        onDismiss = { showAiCopilot = false },
                        chatMessages = sheetChatMessages
                    )
                }

                WsSuiteApp.WRITER -> {
                    val plainText = remember(docModel.blocks) {
                        docModel.blocks.joinToString("\n") { it.text }
                    }
                    DocsAiCopilotDialog(
                        documentText = plainText,
                        onInsertText = { generated ->
                            mutateDoc("Inserted AI content") { d ->
                                val list = d.blocks.toMutableList()
                                list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(text = generated))
                                d.copy(blocks = list)
                            }
                            activeBlockIndex = safeBlockIdx + 1
                            toast("Inserted AI text")
                        },
                        onReplaceBlock = { generated ->
                            mutateDoc("Replaced block with AI text") { d ->
                                val list = d.blocks.toMutableList()
                                if (list.isNotEmpty()) list[safeBlockIdx] = list[safeBlockIdx].copy(text = generated)
                                d.copy(blocks = list)
                            }
                            toast("Updated paragraph")
                        },
                        onGenerateSlidesDeck = {
                            val deck = AiCopilotEngine.convertDocBlocksToSlideDeck(activeTab.fileEntry.title, docModel.blocks)
                            onCreateSlidesDeck("${activeTab.fileEntry.title} Deck", deck)
                            toast("Generated Slides deck")
                        },
                        onExecuteDocAction = { docAction ->
                            when (docAction) {
                                is AiDocAction.InsertTable -> {
                                    mutateDoc("Inserted ${docAction.rows}×${docAction.cols} table") { d ->
                                        val list = d.blocks.toMutableList()
                                        val emptyTable = List(docAction.rows) { List(docAction.cols) { "" } }
                                        list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.TABLE, tableRows = emptyTable))
                                        d.copy(blocks = list)
                                    }
                                    activeBlockIndex = safeBlockIdx + 1
                                    toast("Inserted ${docAction.rows}×${docAction.cols} Table ⚡")
                                }
                                is AiDocAction.InsertPageBreak -> {
                                    mutateDoc("Inserted page break") { d ->
                                        val list = d.blocks.toMutableList()
                                        list.add((safeBlockIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.PAGE_BREAK))
                                        d.copy(blocks = list)
                                    }
                                    activeBlockIndex = safeBlockIdx + 1
                                    toast("Inserted Page Break ⚡")
                                }
                                is AiDocAction.ClearFormatting -> {
                                    mutateDoc("Cleared formatting") { d ->
                                        val list = d.blocks.map { it.copy(style = TextFormatStyle(), inlineSpans = emptyList()) }
                                        d.copy(blocks = list)
                                    }
                                    toast("Cleared formatting ⚡")
                                }
                            }
                        },
                        onOpenSettings = { showAiEngineModal = true },
                        onMinimize = { showAiCopilot = false },
                        onDismiss = { showAiCopilot = false },
                        chatMessages = docsChatMessages
                    )
                }

                WsSuiteApp.SLIDES -> {
                    val latestDeck = remember(slideItems.toList(), activeSlideIndex) {
                        slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex)
                    }
                    SlidesAiCopilotDialog(
                        deck = latestDeck,
                        activeSlideIndex = activeSlideIndex,
                        onInsertSlide = { slidePage ->
                            val updatedSlides = latestDeck.slides.toMutableList().apply {
                                add((activeSlideIndex + 1).coerceIn(0, size), slidePage)
                            }
                            val nextIdx = (activeSlideIndex + 1).coerceIn(0, updatedSlides.lastIndex)
                            onUpdateSlides(latestDeck.copy(slides = updatedSlides, activeSlideIndex = nextIdx))
                            activeSlideIndex = nextIdx
                            toast("Added AI slide")
                        },
                        onSaveSpeakerNotes = { notes ->
                            val cur = slideItems[activeSlideIndex]
                            slideItems[activeSlideIndex] = cur.copy(extraNotes = cur.extraNotes + notes)
                            onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                            toast("Saved speaker notes")
                        },
                        onAddTextToSlide = { txt ->
                            val cur = slideItems[activeSlideIndex]
                            slideItems[activeSlideIndex] = cur.copy(extraNotes = cur.extraNotes + txt)
                            onUpdateSlides(slideDeck.withUpdatedWsSlides(slideItems.toList(), activeSlideIndex))
                            toast("Added text to slide")
                        },
                        onOpenSettings = { showAiEngineModal = true },
                        onDismiss = { showAiCopilot = false },
                        chatMessages = slidesChatMessages
                    )
                }

                WsSuiteApp.PDF -> {
                    DocsAiCopilotDialog(
                        documentText = "Document Title: ${activeTab.fileEntry.title}\nFormat: PDF",
                        onInsertText = { toast("PDF is view-only") },
                        onReplaceBlock = { toast("PDF is view-only") },
                        onGenerateSlidesDeck = { /* no-op */ },
                        onExecuteDocAction = { /* no-op */ },
                        onOpenSettings = { showAiEngineModal = true },
                        onMinimize = { showAiCopilot = false },
                        onDismiss = { showAiCopilot = false },
                        chatMessages = docsChatMessages
                    )
                }
            }
        }

        // Inline AI Engine Settings modal so users can switch Zero-RAM / Local / Private API without leaving the workspace
        if (showAiEngineModal) {
            Dialog(
                onDismissRequest = { showAiEngineModal = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = crystal.popoverBg,
                    shadowElevation = 14.dp,
                    border = androidx.compose.foundation.BorderStroke(0.55.dp, crystal.hairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 520.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(palette.themeAccent.copy(alpha = 0.14f))
                                    .border(0.55.dp, palette.themeAccent.copy(alpha = 0.30f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = palette.themeAccent, modifier = Modifier.size(18.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AI Profile Settings", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text("Zero-RAM • Local • Private API", fontSize = 11.sp, color = palette.textSecondary)
                            }
                            IconButton(onClick = { showAiEngineModal = false }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = palette.textSecondary)
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder)
                        AiEngineInteractivePanel()
                    }
                }
            }
        }
    }
}
