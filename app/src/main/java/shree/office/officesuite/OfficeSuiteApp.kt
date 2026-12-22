package shree.office.officesuite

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
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.SheetAiCopilotDialog
import shree.office.ui.components.SlidesAiCopilotDialog
import shree.office.ui.components.WsAiFloatingFab
import shree.office.ui.components.twoFingerPinchZoom
import shree.office.ui.theme.LocalCrystalTheme
import java.util.Locale
import kotlin.math.roundToInt

// Complete, zero-dummy OfficeSuite Desktop Editor Host connected to Shree Office's
// 190+ FormulaEngine, live file persistence, Undo/Redo, Photo Picker, and Glossy themes!
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficeSuiteEditorHost(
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
                "Format: PDF Document (.pdf)\nViewer: PDF Studio (Read, Warm/Night, Rotate)\nSize: $kbSize • Open Tabs: ${openTabs.size}"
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

                if (activeSuite != WsSuiteApp.PDF) {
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
                                WsSuiteApp.PDF -> Unit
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
                                WsSuiteApp.PDF -> Unit
                            }
                        }
                    )
                }

                val sheetsBridge = WsSheetsHostBridge(
                    context = context,
                    clipboardManager = clipboardManager,
                    keyboard = keyboard,
                    focusManager = focusManager,
                    palette = palette,
                    excelRibbonConfig = excelRibbonConfig,
                    ribbonDockPosition = ribbonDockPosition,
                    ribbonPinned = ribbonPinned,
                    transientRibbonOpen = transientRibbonOpen,
                    sheetsTab = sheetsTab,
                    visibleSheetsTabs = visibleSheetsTabs,
                    sheets = sheets,
                    activeSheetIndex = activeSheetIndex,
                    currentSheet = currentSheet,
                    selectedRow = selectedRow,
                    selectedCol = selectedCol,
                    selectedKey = selectedKey,
                    selectedStyle = selectedStyle,
                    selectedFullRow = selectedFullRow,
                    selectedFullCol = selectedFullCol,
                    selectedRowRange = selectedRowRange,
                    selectedColRange = selectedColRange,
                    selectedCellRange = selectedCellRange,
                    selectAll = selectAll,
                    isInlineEditing = isInlineEditing,
                    isFormulaBarFocused = isFormulaBarFocused,
                    isImeOpen = isImeOpen,
                    isSheetContextMenuOpen = isSheetContextMenuOpen,
                    formulaText = formulaText,
                    evaluatedValues = evaluatedValues,
                    clipboardVal = clipboardVal,
                    clipboardComputed = clipboardComputed,
                    clipboardStyle = clipboardStyle,
                    sheetFormatPainterStyle = sheetFormatPainterStyle,
                    lastInsertRowCounts = lastInsertRowCounts,
                    lastInsertColCounts = lastInsertColCounts,
                    activeDrawTool = activeDrawTool,
                    viewMode = viewMode,
                    zoomPercent = zoomPercent,
                    showFormulas = showFormulas,
                    pageSetup = pageSetup,
                    tracePrecedents = tracePrecedents,
                    traceDependents = traceDependents,
                    escDismissSignal = escDismissSignal,
                    liveSelectionStatus = liveSelectionStatus,
                    onSetRibbonPinned = { ribbonPinned = it },
                    onSetTransientRibbonOpen = { transientRibbonOpen = it },
                    onToggleRibbonDock = onToggleRibbonDock,
                    onSetSheetsTab = { sheetsTab = it },
                    onSetActiveSheetIndex = { activeSheetIndex = it },
                    onSetSelectedRow = { selectedRow = it },
                    onSetSelectedCol = { selectedCol = it },
                    onSetSelectedRowRange = { selectedRowRange = it },
                    onSetSelectedColRange = { selectedColRange = it },
                    onSetSelectedCellRange = { selectedCellRange = it },
                    onSetSelectAll = { selectAll = it },
                    onSetIsInlineEditing = { isInlineEditing = it },
                    onSetIsFormulaBarFocused = { isFormulaBarFocused = it },
                    onSetIsSheetContextMenuOpen = { isSheetContextMenuOpen = it },
                    onSetFormulaText = { formulaText = it },
                    onSetClipboard = { valStr, computedStr, st ->
                        clipboardVal = valStr
                        clipboardComputed = computedStr
                        clipboardStyle = st
                    },
                    onSetSheetFormatPainterStyle = { sheetFormatPainterStyle = it },
                    onSetActiveDrawTool = { activeDrawTool = it },
                    onSetViewMode = { viewMode = it },
                    onSetZoomPercent = { zoomPercent = it },
                    onSetShowFormulas = { showFormulas = it },
                    onSetTracePrecedents = { tracePrecedents = it },
                    onSetTraceDependents = { traceDependents = it },
                    onSetCustomStatusMsg = { customStatusMsg = it },
                    onOpenBackstageRecent = {
                        backstageSection = WsBackstageSection.RECENT
                        showBackstage = true
                    },
                    onOpenPrintPreview = { showPrintPreview = true },
                    onOpenLinkDialog = { target -> linkTargetKey = target; showLinkDialog = true },
                    onOpenCommentDialog = { key -> commentTargetKey = key; showCommentDialog = true },
                    onOpenTextBoxDialog = { showTextBoxDialog = true },
                    onOpenHeaderFooterDialog = { showHeaderFooterDialog = true },
                    onOpenPageSetupDialog = { showPageSetupDialog = true },
                    onOpenFunctionPicker = { showFunctionPicker = true },
                    onOpenNameManager = { showNameManager = true },
                    onOpenErrorCheckDialog = { showErrorCheckDialog = true },
                    onOpenEvaluateDialog = { showEvaluateDialog = true },
                    onOpenFindDialog = { replace -> findStartReplace = replace; showFindDialog = true },
                    onOpenGoToDialog = { showGoToDialog = true },
                    onOpenAdvFilterDialog = { showAdvFilterDialog = true },
                    onOpenTextToColsDialog = { showTextToColsDialog = true },
                    onOpenValidationDialog = { showValidationDialog = true },
                    onOpenGoalSeekDialog = { showGoalSeekDialog = true },
                    onOpenRowHeightDialog = { showRowHeightDialog = true },
                    onOpenColWidthDialog = { showColWidthDialog = true },
                    onOpenRenameSheetDialog = { idx -> renameSheetIdx = idx; showRenameSheetDialog = true },
                    onOpenFormatCellsDialog = { r, c -> formatCellsTarget = r to c; showFormatCellsDialog = true },
                    onOpenAiCopilot = { showAiCopilot = true },
                    onPickPicture = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onImportFile = onImportFile,
                    onShare = onShare,
                    onToast = ::toast,
                    onPushWorkbook = ::pushWorkbook,
                    onMutateSheet = { transform -> mutateSheet(transform) },
                    onMutatePageSetup = { transform -> mutatePageSetup(transform) },
                    onGuardEditable = ::guardEditable,
                    onCommitPendingCell = { commitPendingCell() },
                    onSelectCell = ::selectCell,
                    onPerformEscKey = ::performEscKey,
                    onPerformTabKey = ::performTabKey,
                    onPerformEnterKey = ::performEnterKey,
                    onCopyCellRangeToClipboard = ::copyCellRangeToClipboard,
                    onCopyRowToClipboard = ::copyRowToClipboard,
                    onCopyColToClipboard = ::copyColToClipboard,
                    onInsertFormulaHelper = ::insertFormulaHelper
                )

                val slidesBridge = WsSlidesHostBridge(
                    palette = palette,
                    slidesTab = slidesTab,
                    activeDrawTool = activeDrawTool,
                    slideTransition = slideTransition,
                    slideItems = slideItems,
                    activeSlideIndex = activeSlideIndex,
                    slideStrokes = slideStrokes,
                    slideZoomPercent = slideZoomPercent,
                    slidesViewMode = slidesViewMode,
                    ribbonPinned = ribbonPinned,
                    transientRibbonOpen = transientRibbonOpen,
                    ribbonDockPosition = ribbonDockPosition,
                    onSetSlidesTab = { slidesTab = it },
                    onSetActiveDrawTool = { activeDrawTool = it },
                    onSetActiveSlideIndex = { activeSlideIndex = it },
                    onSetSlideZoomPercent = { slideZoomPercent = it },
                    onSetSlidesViewMode = { slidesViewMode = it },
                    onSetRibbonPinned = { ribbonPinned = it },
                    onSetTransientRibbonOpen = { transientRibbonOpen = it },
                    onToggleRibbonDock = onToggleRibbonDock,
                    onOpenBackstageRecent = {
                        backstageSection = WsBackstageSection.RECENT
                        showBackstage = true
                    },
                    onPickPicture = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onStartSlideshow = { showSlideshow = true },
                    onOpenAiCopilot = { showAiCopilot = true },
                    onSyncSlidesToDeck = {
                        onUpdateSlides(
                            slideDeck
                                .withUpdatedWsSlides(slideItems.toList(), activeSlideIndex)
                                .withUpdatedWsInkStrokes(slideStrokes.toList())
                        )
                    },
                    onToast = ::toast
                )

                // Keep the live workspace mounted even when the left-side File overlay drawer opens
                AnimatedContent(
                    targetState = activeTab.tabId,
                    transitionSpec = {
                        val fromIdx = openTabs.indexOfFirst { it.tabId == initialState }
                        val toIdx = openTabs.indexOfFirst { it.tabId == targetState }
                        val forward = if (fromIdx >= 0 && toIdx >= 0) toIdx >= fromIdx else true
                        MotionTokens.horizontalTabEnter(forward).togetherWith(MotionTokens.horizontalTabExit(forward))
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth().gpuAcceleratedLayer(),
                    label = "ws_workspace_transition"
                ) { slotTabId ->
                    val slotTab = openTabs.find { it.tabId == slotTabId } ?: activeTab
                    val slotSuite = when (slotTab.type) {
                        OfficeFileType.DOC -> WsSuiteApp.WRITER
                        OfficeFileType.SLIDE -> WsSuiteApp.SLIDES
                        OfficeFileType.PDF -> WsSuiteApp.PDF
                        else -> WsSuiteApp.SHEETS
                    }
                    when (slotSuite) {
                        WsSuiteApp.SHEETS -> WsSheetsWorkspacePane(
                            bridge = sheetsBridge,
                            modifier = Modifier.fillMaxSize()
                        )
                        WsSuiteApp.WRITER -> Column(modifier = Modifier.fillMaxSize()) {
                            DocsEditorScreen(uiState = docsUiState)
                        }
                        WsSuiteApp.PDF -> WsPdfWorkspacePane(
                            filePath = slotTab.fileEntry.path,
                            title = slotTab.fileEntry.title,
                            onOpenPrintPreview = { showPrintPreview = true },
                            onShareFile = onShareFile,
                            onSavePdfCopy = onSavePdf,
                            modifier = Modifier.fillMaxSize()
                        )
                        WsSuiteApp.SLIDES -> WsSlidesWorkspacePane(
                            bridge = slidesBridge,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Dimmed scrim over live editor + slide-in left-side File overlay drawer
            AnimatedVisibility(
                visible = showBackstage,
                enter = fadeIn(tween(200, easing = MotionTokens.FluidDecelEasing)),
                exit = fadeOut(tween(155, easing = MotionTokens.FluidExitEasing))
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
                    animationSpec = MotionTokens.ScreenSlideSpring
                ) + fadeIn(tween(180, easing = MotionTokens.FluidDecelEasing)),
                exit = slideOutHorizontally(
                    targetOffsetX = { -it },
                    animationSpec = tween(185, easing = MotionTokens.FluidExitEasing)
                ) + fadeOut(tween(145, easing = MotionTokens.FluidExitEasing)),
                modifier = Modifier.align(Alignment.CenterStart).gpuAcceleratedLayer()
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
