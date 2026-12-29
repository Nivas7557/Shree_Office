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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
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
import shree.office.ui.components.LocalBottomPanelConfig
import shree.office.ui.components.LocalSelectionTintOpacityPct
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import shree.office.model.Worksheet
import shree.office.model.WorkspaceRibbonMode
import shree.office.model.newUid
import shree.office.engine.AiChatMessage
import shree.office.engine.AiSheetAction
import shree.office.engine.AiDocAction
import shree.office.engine.SpreadsheetUtils
import shree.office.ui.components.AiEngineSettingsDialog
import shree.office.ui.components.DocsAiCopilotDialog
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.SheetAiCopilotDialog
import shree.office.ui.components.SlidesAiCopilotDialog
import androidx.compose.runtime.snapshots.SnapshotStateList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shree.office.ui.screens.PdfTextSearchEngine
import shree.office.ui.theme.LocalCrystalTheme
import java.io.File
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
    autoSaveIntervalSec: Int = 1,
    activeRoomSync: shree.office.data.cache.RoomCacheSyncState = shree.office.data.cache.RoomCacheSyncState(),
    isDark: Boolean,
    excelRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(mode = WorkspaceRibbonMode.PRO),
    wordRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(mode = WorkspaceRibbonMode.PRO),
    ribbonDockPosition: RibbonDockPosition = RibbonDockPosition.TOP,
    maxOpenTabs: Int = 6,
    showAiFloatingBubble: Boolean = true,
    onToggleRibbonDock: () -> Unit = {},
    onHomeClick: () -> Unit,
    onSelectTab: (String) -> Unit,
    onOpenFileEntry: (FileEntry) -> Unit = {},
    onCloseTab: (String) -> Unit,
    onCloseAllTabs: (() -> Unit)? = null,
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
    onUpdateDocWithCoalesce: ((DocDocument, String?) -> Unit)? = null,
    onUpdateSlides: (SlideDeck) -> Unit,
    onCreateSlidesDeck: (String, SlideDeck) -> Unit = { _, _ -> },
    allFolders: List<String> = listOf(""),
    onSaveAsToFolder: ((newTitle: String, targetFolder: String) -> Unit)? = null,
    onCreateFolderIn: (parentFolder: String, folderName: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val isImeOpen = WindowInsets.isImeVisible
    val crystal = LocalCrystalTheme.current
    val selectionTintPct = LocalSelectionTintOpacityPct.current
    val palette = remember(crystal, selectionTintPct) { wsPaletteFromCrystal(crystal, selectionTintPct) }
    val saveableStateHolder = rememberSaveableStateHolder()

    // Persistent multi-turn AI Copilot conversation histories keyed per tab so switching tabs preserves chat
    val sheetChatMap = remember { mutableStateMapOf<String, SnapshotStateList<AiChatMessage>>() }
    val docsChatMap = remember { mutableStateMapOf<String, SnapshotStateList<AiChatMessage>>() }
    val slidesChatMap = remember { mutableStateMapOf<String, SnapshotStateList<AiChatMessage>>() }

    // Evict closed tab scroll/saveable state and AI chat histories so closed documents leak zero state
    var knownTabIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(openTabs) {
        val liveIds = openTabs.mapTo(HashSet(openTabs.size)) { it.tabId }
        val closedIds = knownTabIds - liveIds
        closedIds.forEach { closedId ->
            saveableStateHolder.removeState(closedId)
            sheetChatMap.remove(closedId)
            docsChatMap.remove(closedId)
            slidesChatMap.remove(closedId)
        }
        knownTabIds = liveIds
    }

    val activeSuite = when (activeTab.type) {
        OfficeFileType.DOC -> WsSuiteApp.WRITER
        OfficeFileType.SLIDE -> WsSuiteApp.SLIDES
        OfficeFileType.PDF -> WsSuiteApp.PDF
        else -> WsSuiteApp.SHEETS
    }

    var showBackstage by remember { mutableStateOf(false) }
    var showOpenTabsDrawer by remember { mutableStateOf(false) }
    var backstageSection by remember { mutableStateOf(WsBackstageSection.RECENT) }
    val visibleSheetsTabs = remember(excelRibbonConfig) { wsSheetsVisibleTabs(excelRibbonConfig) }

    // Bind the active tab's persistent AI Copilot chat list without mutating SnapshotStateMap inside composition
    val sheetChatMessages = remember(activeTab.tabId) { sheetChatMap[activeTab.tabId] ?: mutableStateListOf() }
    val docsChatMessages = remember(activeTab.tabId) { docsChatMap[activeTab.tabId] ?: mutableStateListOf() }
    val slidesChatMessages = remember(activeTab.tabId) { slidesChatMap[activeTab.tabId] ?: mutableStateListOf() }
    LaunchedEffect(activeTab.tabId) {
        if (!sheetChatMap.containsKey(activeTab.tabId)) sheetChatMap[activeTab.tabId] = sheetChatMessages
        if (!docsChatMap.containsKey(activeTab.tabId)) docsChatMap[activeTab.tabId] = docsChatMessages
        if (!slidesChatMap.containsKey(activeTab.tabId)) slidesChatMap[activeTab.tabId] = slidesChatMessages
    }

    // Track active Toast so rapid feedback replaces cleanly without stacking delays
    var activeToast by remember { mutableStateOf<Toast?>(null) }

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
    var slideshowStartIndex by remember { mutableIntStateOf(0) }
    var showMasterCommands by remember { mutableStateOf(false) }
    var showGoToDialog by remember { mutableStateOf(false) }
    var showSlideSearchDialog by remember { mutableStateOf(false) }
    var showAiCopilot by remember { mutableStateOf(false) }
    var showAiEngineModal by remember { mutableStateOf(false) }
    var showPrintPreview by remember { mutableStateOf(false) }
    var showDocExportDialog by remember { mutableStateOf(false) }

    // Tab-scoped @Stable Writer, Sheets & Slides bridges isolating canvas state from host recompositions
    lateinit var sheetsBridgeRef: WsSheetsHostBridge
    lateinit var slidesBridgeRef: WsSlidesHostBridge
    lateinit var writerBridgeRef: WsWriterHostBridge

    // Lazily allocate Android TextToSpeech with applicationContext only when Read Aloud is triggered
    val ttsController = remember(context.applicationContext) {
        object {
            var engine: TextToSpeech? = null
            var isReady: Boolean = false
            var pendingText: String? = null
        }
    }
    DisposableEffect(ttsController) {
        onDispose {
            ttsController.engine?.let { eng ->
                runCatching { eng.stop() }
                runCatching { eng.shutdown() }
            }
            ttsController.engine = null
            ttsController.isReady = false
            ttsController.pendingText = null
        }
    }

    // Real Android Speech-to-Text Dictation for Home -> Voice
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                val targetIdx = writerBridgeRef.safeBlockIndex
                if (writerBridgeRef.mutateDoc("Voice dictation") { d ->
                    val list = d.blocks.toMutableList()
                    val cur = list.getOrElse(targetIdx) { DocBlock() }
                    val merged = if (cur.text.isBlank()) spoken else "${cur.text} $spoken"
                    if (list.isEmpty()) list.add(cur.copy(text = merged)) else list[targetIdx] = cur.copy(text = merged)
                    d.copy(blocks = list)
                }) {
                    Toast.makeText(context, "Dictated: $spoken", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Shows single non-stacking Toast feedback and updates Sheets status message if active
    fun toast(msg: String) {
        activeToast?.cancel()
        if (activeSuite == WsSuiteApp.SHEETS) {
            sheetsBridgeRef.customStatusMsg = msg
        }
        val t = Toast.makeText(context, msg, Toast.LENGTH_SHORT)
        activeToast = t
        t.show()
    }

    // Deferred photo picker callback populated after launcher registration below
    var photoPickerLaunch: () -> Unit = {}

    val sheetsBridge = remember(activeTab.tabId, activeTab.isLoadingContent) {
        WsSheetsHostBridge(
            context = context,
            clipboardManager = clipboardManager,
            initialKeyboard = keyboard,
            initialFocusManager = focusManager,
            initialPalette = palette,
            initialExcelRibbonConfig = excelRibbonConfig,
            initialRibbonDockPosition = ribbonDockPosition,
            initialVisibleSheetsTabs = visibleSheetsTabs,
            initialWorkbook = if (activeSuite == WsSuiteApp.SHEETS && !activeTab.isLoadingContent) (activeTab.sheetWorkbook ?: SheetWorkbook()) else SheetWorkbook(sheets = emptyList()),
            onUpdateWorkbookAction = onUpdateWorkbook,
            onToggleRibbonDock = onToggleRibbonDock,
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
            onPickPicture = { photoPickerLaunch() },
            onImportFile = onImportFile,
            onShare = onShare,
            onToast = ::toast
        )
    }
    sheetsBridgeRef = sheetsBridge

    val slidesBridge = remember(activeTab.tabId, activeTab.isLoadingContent) {
        WsSlidesHostBridge(
            initialPalette = palette,
            initialDeck = if (activeSuite == WsSuiteApp.SLIDES && !activeTab.isLoadingContent) (activeTab.slideDeck ?: SlideDeck(slides = listOf())) else SlideDeck(slides = emptyList()),
            initialRibbonDockPosition = ribbonDockPosition,
            onUpdateSlidesAction = onUpdateSlides,
            onToggleRibbonDock = onToggleRibbonDock,
            onOpenBackstageRecent = {
                backstageSection = WsBackstageSection.RECENT
                showBackstage = true
            },
            onPickPicture = { photoPickerLaunch() },
            onStartSlideshow = {
                slideshowStartIndex = 0
                showSlideshow = true
            },
            onStartSlideshowFromCurrent = {
                slideshowStartIndex = slidesBridgeRef.activeSlideIndex
                showSlideshow = true
            },
            onOpenAiCopilot = { showAiCopilot = true },
            onToast = ::toast
        )
    }
    slidesBridgeRef = slidesBridge

    val writerBridge = remember(activeTab.tabId, activeTab.isLoadingContent) {
        WsWriterHostBridge(
            initialDoc = if (activeSuite == WsSuiteApp.WRITER && !activeTab.isLoadingContent) (activeTab.docDocument ?: DocDocument()) else DocDocument(),
            initialTitle = activeTab.fileEntry.title,
            initialCanUndo = activeTab.undoStack.isNotEmpty(),
            initialCanRedo = activeTab.redoStack.isNotEmpty(),
            initialWordRibbonConfig = wordRibbonConfig,
            initialRibbonDockPosition = ribbonDockPosition,
            clipboardManager = clipboardManager,
            onUpdateDocAction = { nextDoc, coalesceKey ->
                val coalescer = onUpdateDocWithCoalesce
                if (coalescer != null) coalescer(nextDoc, coalesceKey) else onUpdateDoc(nextDoc)
            },
            onToggleRibbonDock = onToggleRibbonDock,
            onOpenBackstageRecent = {
                backstageSection = WsBackstageSection.RECENT
                showBackstage = true
            },
            onOpenExportDialog = { showDocExportDialog = true },
            onOpenAiStudio = { showAiCopilot = true },
            onOpenMasterCommands = { showMasterCommands = true },
            onPickPicture = { photoPickerLaunch() },
            onStartVoiceDictationAction = {
                if (writerBridgeRef.doc.hasLoadError) {
                    toast("Recovery mode is read-only")
                } else if (writerBridgeRef.doc.isReadOnly) {
                    toast("Document is read-only")
                } else {
                    try {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to dictate into document...")
                        }
                        speechLauncher.launch(intent)
                    } catch (_: Exception) {
                        toast("Speech recognition unavailable on device")
                    }
                }
            },
            onReadAloudAction = { txt ->
                val existing = ttsController.engine
                if (existing != null && ttsController.isReady) {
                    existing.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "ws_read_aloud")
                    toast("Reading aloud...")
                } else {
                    ttsController.pendingText = txt
                    if (existing == null) {
                        var created: TextToSpeech? = null
                        created = TextToSpeech(context.applicationContext) { status ->
                            if (status == TextToSpeech.SUCCESS) {
                                created?.language = Locale.getDefault()
                                ttsController.isReady = true
                                ttsController.pendingText?.let { queued ->
                                    ttsController.pendingText = null
                                    created?.speak(queued, TextToSpeech.QUEUE_FLUSH, null, "ws_read_aloud")
                                }
                            }
                        }
                        ttsController.engine = created
                    }
                    toast("Starting Read Aloud...")
                }
            },
            onUndoAction = onUndo,
            onRedoAction = onRedo,
            onToast = ::toast
        )
    }
    writerBridgeRef = writerBridge

    // Synchronize host props cleanly into bridges without recreating bridge objects
    SideEffect {
        sheetsBridge.keyboard = keyboard
        sheetsBridge.focusManager = focusManager
        sheetsBridge.palette = palette
        sheetsBridge.excelRibbonConfig = excelRibbonConfig
        sheetsBridge.ribbonDockPosition = ribbonDockPosition
        sheetsBridge.visibleSheetsTabs = visibleSheetsTabs
        sheetsBridge.isImeOpen = isImeOpen
        sheetsBridge.canUndo = activeTab.undoStack.isNotEmpty()
        sheetsBridge.canRedo = activeTab.redoStack.isNotEmpty()
        sheetsBridge.showAiFloatingBubble = showAiFloatingBubble
        sheetsBridge.openTabsCount = openTabs.size
        sheetsBridge.onUndoAction = { onUndo(); sheetsBridge.customStatusMsg = "Undone" }
        sheetsBridge.onRedoAction = { onRedo(); sheetsBridge.customStatusMsg = "Redone" }
        sheetsBridge.onSearchAction = { findStartReplace = false; showFindDialog = true }
        sheetsBridge.onOpenTabsDrawer = {
            sheetsBridge.commitPendingCell()
            keyboard?.hide()
            showBackstage = false
            showOpenTabsDrawer = true
        }
        slidesBridge.palette = palette
        slidesBridge.ribbonDockPosition = ribbonDockPosition
        slidesBridge.showAiFloatingBubble = showAiFloatingBubble
        writerBridge.documentTitle = activeTab.fileEntry.title
        writerBridge.canUndo = activeTab.undoStack.isNotEmpty()
        writerBridge.canRedo = activeTab.redoStack.isNotEmpty()
        writerBridge.wordRibbonConfig = wordRibbonConfig
        writerBridge.ribbonDockPosition = ribbonDockPosition
        writerBridge.showAiFloatingBubble = showAiFloatingBubble
    }

    LaunchedEffect(visibleSheetsTabs) {
        if (sheetsBridge.sheetsTab !in visibleSheetsTabs) {
            sheetsBridge.sheetsTab = visibleSheetsTabs.firstOrNull() ?: WsSheetsRibbonTab.HOME
        }
    }
    var wasBackgroundChunking by remember(activeTab.tabId) { mutableStateOf(false) }
    LaunchedEffect(activeTab.sheetWorkbook, activeSuite, activeTab.isLoadingContent) {
        if (activeSuite == WsSuiteApp.SHEETS && !activeTab.isLoadingContent) {
            activeTab.sheetWorkbook?.let {
                sheetsBridge.syncFromExternalWorkbook(
                    it,
                    preserveUserNavigation = activeTab.isBackgroundChunking || wasBackgroundChunking
                )
                wasBackgroundChunking = activeTab.isBackgroundChunking
            }
        }
    }
    LaunchedEffect(sheetsBridge, activeSuite, activeTab.isLoadingContent) {
        if (activeSuite == WsSuiteApp.SHEETS && !activeTab.isLoadingContent) {
            sheetsBridge.runPendingInitialEvaluation()
        }
    }
    LaunchedEffect(activeTab.slideDeck, activeSuite, activeTab.isLoadingContent) {
        if (activeSuite == WsSuiteApp.SLIDES && !activeTab.isLoadingContent) {
            activeTab.slideDeck?.let { slidesBridge.syncFromExternalDeck(it) }
        }
    }
    LaunchedEffect(activeTab.docDocument, activeSuite, activeTab.isLoadingContent) {
        if (activeSuite == WsSuiteApp.WRITER && !activeTab.isLoadingContent) {
            activeTab.docDocument?.let { writerBridge.syncFromExternalDoc(it) }
        }
    }

    // Zero-Permission Android Photo Picker for Pictures button across Sheets / Writer / Slides
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            when (activeSuite) {
                WsSuiteApp.SHEETS -> {
                    if (sheetsBridge.guardEditable()) {
                        sheetsBridge.mutateSheet { it.copy(pictureUris = it.pictureUris + uri.toString(), textBoxes = it.textBoxes + "📷 Image attached (${uri.lastPathSegment?.takeLast(12) ?: "Photo"})") }
                        toast("Image added to sheet")
                    }
                }
                WsSuiteApp.WRITER -> {
                    val idx = writerBridge.safeBlockIndex
                    if (writerBridge.mutateDoc("Inserted image") { d ->
                        val next = d.blocks.toMutableList()
                        val ins = (idx + 1).coerceIn(0, next.size)
                        next.add(ins, DocBlock(type = DocBlockType.IMAGE, text = uri.lastPathSegment ?: "Inserted Photo", imageUri = uri.toString()))
                        d.copy(blocks = next)
                    }) {
                        writerBridge.activeBlockIndex = idx + 1
                        toast("Image inserted")
                    }
                }
                WsSuiteApp.SLIDES -> {
                    if (slidesBridge.slideItems.isEmpty()) return@rememberLauncherForActivityResult
                    val idx = slidesBridge.activeSlideIndex.coerceIn(0, slidesBridge.slideItems.lastIndex)
                    slidesBridge.slideItems[idx] = slidesBridge.slideItems[idx].copy(pictureUri = uri.toString(), shapes = slidesBridge.slideItems[idx].shapes + "📷 Photo")
                    slidesBridge.syncSlidesToDeck()
                    toast("Image added to slide")
                }
                WsSuiteApp.PDF -> { /* Read-only PDF mode */ }
            }
        }
    }
    photoPickerLaunch = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    BackHandler(enabled = true) {
        when {
            showAiEngineModal -> showAiEngineModal = false
            showAiCopilot -> showAiCopilot = false
            showMasterCommands -> showMasterCommands = false
            showDocExportDialog -> showDocExportDialog = false
            showPrintPreview -> showPrintPreview = false
            writerBridge.writerDialog != null -> writerBridge.writerDialog = null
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
            showOpenTabsDrawer -> showOpenTabsDrawer = false
            sheetsBridge.isInlineEditing -> { sheetsBridge.commitPendingCell(); keyboard?.hide() }
            else -> { if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell(); onHomeClick() }
        }
    }

    val workspaceSyncUiState = remember(
        activeTab.isBackgroundChunking,
        activeTab.isDirty,
        activeTab.lastSavedAtMs,
        activeSuite,
        autoSave,
        autoSaveIntervalSec,
        activeRoomSync
    ) {
        WsRoomSyncPillUiState(
            isActiveSession = true,
            isRoomSyncing = activeTab.isBackgroundChunking || activeRoomSync.isWriting,
            isDirty = activeTab.isDirty && activeSuite != WsSuiteApp.PDF,
            autoSaveEnabled = autoSave,
            autoSaveIntervalSec = autoSaveIntervalSec,
            lastSavedAtMs = activeTab.lastSavedAtMs,
            roomCachedAtMs = activeRoomSync.cachedAtMs,
            roomChunkCount = activeRoomSync.chunkCount,
            onSaveNow = {
                if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell()
                onSaveNow()
                toast("Saved ${activeTab.fileEntry.title}")
            }
        )
    }

    CompositionLocalProvider(
        LocalWsPalette provides palette,
        LocalWorkspaceSyncStatus provides workspaceSyncUiState
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.chromeBrush)
                    .statusBarsPadding()
                    .imePadding()
            ) {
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
                    if (slotTabId != activeTab.tabId) {
                        // Exiting slot renders a lightweight themed backdrop instead of double-mounting the new tab's live bridge
                        Box(modifier = Modifier.fillMaxSize().background(palette.surfaceBg))
                    } else if (slotTab.isLoadingContent && slotSuite != WsSuiteApp.PDF) {
                        val accentColor = when (slotSuite) {
                            WsSuiteApp.SHEETS -> palette.sheetsGreen
                            WsSuiteApp.WRITER -> palette.writerBlue
                            WsSuiteApp.SLIDES -> palette.slidesOrange
                            WsSuiteApp.PDF -> palette.themeAccent
                        }
                        val statusLabel = when (slotSuite) {
                            WsSuiteApp.SHEETS -> "Opening Excel workbook…"
                            WsSuiteApp.WRITER -> "Opening document…"
                            WsSuiteApp.SLIDES -> "Opening presentation…"
                            WsSuiteApp.PDF -> "Opening PDF…"
                        }
                        Box(
                            modifier = Modifier.fillMaxSize().background(palette.surfaceBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 32.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = accentColor,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = statusLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = slotTab.fileEntry.title,
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    } else {
                        // Preserve per-tab scroll positions across tab switches via SaveableStateProvider
                        saveableStateHolder.SaveableStateProvider(slotTabId) {
                            when (slotSuite) {
                                WsSuiteApp.SHEETS -> WsSheetsWorkspacePane(
                                    bridge = sheetsBridge,
                                    modifier = Modifier.fillMaxSize()
                                )
                                WsSuiteApp.WRITER -> WsWriterWorkspacePane(
                                    bridge = writerBridge,
                                    modifier = Modifier.fillMaxSize()
                                )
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
                }

                // Allow bottom chrome to roll down smoothly in all sheet views (including Page Break View)
                // in exact 1:1 lockstep with grid scrolling.
                val bottomTabsVisible = activeSuite != WsSuiteApp.SHEETS || sheetsBridge.bottomChromeVisible
                val bottomTabsScrubbing = activeSuite == WsSuiteApp.SHEETS && !isImeOpen && sheetsBridge.isBottomChromeScrubbing

                val bottomPanelConfig = LocalBottomPanelConfig.current
                // English: Unify Quick Access Bar and Open Tabs Bar into one smooth roll-down/roll-up deck matching Sheets status deck (zero alpha ghosting).
                WsSmoothRollDownDeck(
                    expanded = !isImeOpen && bottomTabsVisible,
                    isScrubbing = bottomTabsScrubbing,
                    scrubFraction = if (activeSuite == WsSuiteApp.SHEETS) ({ sheetsBridge.bottomChromeFraction }) else null
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (activeSuite != WsSuiteApp.PDF && bottomPanelConfig.showQatBar) {
                            WsQuickAccessBar(
                                autoSave = autoSave,
                                canUndo = activeTab.undoStack.isNotEmpty(),
                                canRedo = activeTab.redoStack.isNotEmpty(),
                                isDark = isDark,
                                onToggleAutoSave = { onToggleAutoSave(); toast(if (!autoSave) "AutoSave On" else "AutoSave Off") },
                                onUndo = { onUndo(); if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.customStatusMsg = "Undone" },
                                onRedo = { onRedo(); if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.customStatusMsg = "Redone" },
                                onSave = { if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell(); onSaveNow(); toast("Saved ${activeTab.fileEntry.title}") },
                                onPrint = { showPrintPreview = true },
                                onComments = {
                                    when (activeSuite) {
                                        WsSuiteApp.SHEETS -> { commentTargetKey = sheetsBridge.selectedKey; showCommentDialog = true }
                                        WsSuiteApp.WRITER -> { writerBridge.writerDialog = "ADD_COMMENT" }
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
                                        WsSuiteApp.WRITER -> { writerBridge.writerDialog = "FIND" }
                                        WsSuiteApp.SLIDES -> showSlideSearchDialog = true
                                        WsSuiteApp.PDF -> Unit
                                    }
                                }
                            )
                        }

                        WsOpenTabsBar(
                            openTabs = openTabs,
                            activeTabId = activeTab.tabId,
                            onHomeClick = { if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell(); onHomeClick() },
                            onSelectTab = { targetId -> if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell(); onSelectTab(targetId) },
                            onCloseTab = onCloseTab,
                            onCreateNew = { type -> if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell(); onCreateNew(type) }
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
                        .background(LocalCrystalTheme.current.scrimColor(0.44f))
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
                    // Compute Backstage summaries and recent docs only when overlay is visible
                    val backstageSheetSnapshot = sheetsBridge.currentSheet
                    val backstageRecentDocs = remember(openTabs, recentFiles, activeTab.type, activeSuite) {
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
                    val writerSnapshotDoc = writerBridge.doc
                    val backstageDocSummary = remember(activeSuite, writerSnapshotDoc, sheetsBridge.sheets.size, slidesBridge.slideItems.size, activeTab.fileEntry, openTabs.size) {
                        val kbSize = "${(activeTab.fileEntry.sizeBytes / 1024L).coerceAtLeast(1)} KB"
                        when (activeSuite) {
                            WsSuiteApp.WRITER -> {
                                val words = writerSnapshotDoc.countWords()
                                "Format: ${activeTab.type.displayName}\nParagraphs: ${writerSnapshotDoc.blocks.size} • Words: $words\nSize: $kbSize • Open Tabs: ${openTabs.size}"
                            }
                            WsSuiteApp.SHEETS -> {
                                val cellCount = sheetsBridge.workbook.sheets.sumOf { it.cells.size }
                                "Format: ${activeTab.type.displayName}\nWorksheets: ${sheetsBridge.sheets.size} • Populated Cells: $cellCount\nSize: $kbSize • Open Tabs: ${openTabs.size}"
                            }
                            WsSuiteApp.SLIDES -> {
                                "Format: ${activeTab.type.displayName}\nSlides: ${slidesBridge.slideItems.size} • Ratio: ${slidesBridge.slideDeck.aspectRatio.label}\nSize: $kbSize • Open Tabs: ${openTabs.size}"
                            }
                            WsSuiteApp.PDF -> {
                                "Format: PDF Document (.pdf)\nViewer: PDF Studio (Read, Warm/Night, Rotate)\nSize: $kbSize • Open Tabs: ${openTabs.size}"
                            }
                        }
                    }
                    val backstagePageSummary = remember(activeSuite, writerSnapshotDoc.pageSetup, backstageSheetSnapshot.pageSetup, backstageSheetSnapshot.showGridlines, slidesBridge.slideItems.size, slidesBridge.slideDeck.aspectRatio) {
                        when (activeSuite) {
                            WsSuiteApp.WRITER -> "Paper: ${writerSnapshotDoc.pageSetup.paperSize} (${if (writerSnapshotDoc.pageSetup.isLandscape) "Landscape" else "Portrait"})\nMargins: ${writerSnapshotDoc.pageSetup.margin.label} • Columns: ${writerSnapshotDoc.pageSetup.columnCount}"
                            WsSuiteApp.SHEETS -> "Paper: ${backstageSheetSnapshot.pageSetup.paperSize} (${backstageSheetSnapshot.pageSetup.orientation})\nMargins: ${backstageSheetSnapshot.pageSetup.marginPreset} • Gridlines: ${if (backstageSheetSnapshot.showGridlines) "Shown" else "Hidden"}"
                            WsSuiteApp.SLIDES -> "Output: ${slidesBridge.slideDeck.aspectRatio.label} Slide Deck\nTotal Slides: ${slidesBridge.slideItems.size} • Fit to Page Enabled"
                            WsSuiteApp.PDF -> "Output: Standard PDF Document\nScale: 100% Vector Fit • High Definition Rendering"
                        }
                    }
                    WsBackstageView(
                        suite = activeSuite,
                        documentTitle = activeTab.fileEntry.title,
                        documentSummary = backstageDocSummary,
                        pageSetupSummary = backstagePageSummary,
                        autoSave = autoSave,
                        activeSection = backstageSection,
                        recentDocs = backstageRecentDocs,
                        onBack = { showBackstage = false },
                        onSelectSection = { backstageSection = it },
                        onOpenRecentDoc = { tabId ->
                            if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell()
                            onSelectTab(tabId)
                        },
                        onOpenRecentFile = { entry ->
                            if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell()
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
                            if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell()
                            onSaveNow()
                            toast("Saved ${activeTab.fileEntry.title}")
                        },
                        onRenameSaveAs = { newTitle ->
                            if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell()
                            onRenameActiveDoc(newTitle)
                            onSaveNow()
                            toast("Saved as $newTitle")
                        },
                        onOpenSaveAsFolderPicker = { showSaveAsDialog = true },
                        currentFolderLabel = activeTab.fileEntry.relativeFolder.ifBlank { "App Workspace" },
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

            // Compact bottom-up left-side Open Tabs overlay drawer
            AnimatedVisibility(
                visible = showOpenTabsDrawer,
                enter = fadeIn(tween(180, easing = MotionTokens.FluidDecelEasing)),
                exit = fadeOut(tween(145, easing = MotionTokens.FluidExitEasing))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LocalCrystalTheme.current.scrimColor(0.48f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showOpenTabsDrawer = false }
                        )
                )
            }

            AnimatedVisibility(
                visible = showOpenTabsDrawer,
                enter = slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = MotionTokens.RibbonSlideSpring
                ) + fadeIn(tween(170, easing = MotionTokens.FluidDecelEasing)),
                exit = slideOutVertically(
                    targetOffsetY = { it / 2 },
                    animationSpec = tween(155, easing = MotionTokens.FluidExitEasing)
                ) + fadeOut(tween(125, easing = MotionTokens.FluidExitEasing)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 10.dp, bottom = 10.dp)
                    .gpuAcceleratedLayer()
            ) {
                WsOpenTabsOverlayDrawer(
                    openTabs = openTabs,
                    activeTabId = activeTab.tabId,
                    maxOpenTabs = maxOpenTabs,
                    onSelectTab = { targetId ->
                        if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell()
                        onSelectTab(targetId)
                    },
                    onCloseTab = onCloseTab,
                    onCloseAllTabs = onCloseAllTabs,
                    onCreateNew = { type ->
                        if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell()
                        onCreateNew(type)
                    },
                    onGoHome = {
                        if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell()
                        onHomeClick()
                    },
                    onDismiss = { showOpenTabsDrawer = false }
                )
            }
        }

        // ---------- All Interactive Desktop Office Dialogs ----------
        if (showPageSetupDialog) {
            WsPageSetupDialog(
                initial = sheetsBridge.pageSetup,
                onDismiss = { showPageSetupDialog = false },
                onOpenPrintPreview = {
                    sheetsBridge.commitPendingCell()
                    showPageSetupDialog = false
                    showPrintPreview = true
                }
            ) {
                sheetsBridge.mutatePageSetup { _ -> it }
                sheetsBridge.mutateSheet { s -> s.copy(headerText = it.headerText, footerText = it.footerText) }
                showPageSetupDialog = false
                toast("Page Setup applied (${it.paperSize}, ${it.orientation})")
            }
        }
        if (showFindDialog) {
            WsFindReplaceDialog(
                sheet = sheetsBridge.currentSheet,
                initialTabReplace = findStartReplace,
                onDismiss = { showFindDialog = false },
                onJumpToMatch = { r, c -> sheetsBridge.selectCell(r, c) },
                onReplaceOne = { key, find, repl ->
                    if (find.isEmpty()) return@WsFindReplaceDialog
                    if (sheetsBridge.guardEditable()) {
                        sheetsBridge.mutateSheet { s ->
                            val replaced = s.cells[key].orEmpty().replace(find, repl, ignoreCase = true)
                            val next = if (replaced.isEmpty()) s.cells - key else s.cells + (key to replaced)
                            s.copy(cells = next)
                        }
                        sheetsBridge.formulaText = sheetsBridge.currentSheet.cells[sheetsBridge.selectedKey].orEmpty()
                    }
                },
                onReplaceAll = { find, repl ->
                    if (find.isEmpty()) return@WsFindReplaceDialog
                    if (sheetsBridge.guardEditable()) {
                        var count = 0
                        sheetsBridge.mutateSheet { s ->
                            val next = s.cells.mapValues { (_, v) ->
                                if (v.contains(find, ignoreCase = true)) { count++; v.replace(find, repl, ignoreCase = true) } else v
                            }.filterValues { it.isNotEmpty() }
                            s.copy(cells = next)
                        }
                        sheetsBridge.formulaText = sheetsBridge.currentSheet.cells[sheetsBridge.selectedKey].orEmpty()
                        toast("Replaced $count occurrence(s)")
                    }
                }
            )
        }
        if (showFunctionPicker) {
            WsInsertFunctionDialog({ showFunctionPicker = false }) { fn -> sheetsBridge.insertFormulaHelper(fn) }
        }
        if (showNameManager) {
            WsNameManagerDialog(
                namedRanges = sheetsBridge.currentSheet.namedRanges,
                defaultRef = "${sheetsBridge.selectedKey}:${sheetsBridge.selectedKey}",
                onDismiss = { showNameManager = false },
                onAdd = { n, r ->
                    if (sheetsBridge.guardEditable()) {
                        sheetsBridge.mutateSheet { it.copy(namedRanges = it.namedRanges + (n to r)) }
                        toast("Defined $n")
                    }
                },
                onDelete = { n ->
                    if (sheetsBridge.guardEditable()) {
                        sheetsBridge.mutateSheet { it.copy(namedRanges = it.namedRanges - n) }
                    }
                },
                onJump = { ref -> wsParseCellKey(ref.substringBefore(":"))?.let { (r, c) -> sheetsBridge.selectCell(r, c) } }
            )
        }
        if (showCommentDialog) {
            WsCommentDialog(
                cellKey = commentTargetKey,
                initial = sheetsBridge.currentSheet.comments[commentTargetKey].orEmpty(),
                onDismiss = { showCommentDialog = false },
                onSave = { note ->
                    if (sheetsBridge.guardEditable()) {
                        sheetsBridge.mutateSheet { s ->
                            val nc = if (note.isEmpty()) s.comments - commentTargetKey else s.comments + (commentTargetKey to note)
                            s.copy(comments = nc)
                        }
                    }
                }
            )
        }
        if (showLinkDialog) {
            val tgtKey = linkTargetKey ?: sheetsBridge.selectedKey
            WsHyperlinkDialog(
                cellKey = tgtKey,
                initialText = sheetsBridge.currentSheet.cells[tgtKey].orEmpty(),
                initialUrl = sheetsBridge.currentSheet.links[tgtKey].orEmpty(),
                onDismiss = { showLinkDialog = false; linkTargetKey = null },
                onSave = { lbl, url ->
                    if (sheetsBridge.guardEditable()) {
                        sheetsBridge.mutateSheet { s -> s.copy(cells = s.cells + (tgtKey to lbl), links = s.links + (tgtKey to url)) }
                        if (tgtKey == sheetsBridge.selectedKey) sheetsBridge.formulaText = lbl
                    }
                    linkTargetKey = null
                }
            )
        }
        if (showFormatCellsDialog) {
            val tgtKey = wsCellKey(formatCellsTarget.first, formatCellsTarget.second)
            WsFormatCellsDialog(
                cellKey = tgtKey,
                initial = sheetsBridge.currentSheet.styles[tgtKey] ?: WsCellStyle(),
                onDismiss = { showFormatCellsDialog = false },
                onApply = { updatedStyle ->
                    if (sheetsBridge.guardEditable()) {
                        sheetsBridge.mutateSheet { s -> s.copy(styles = s.styles + (tgtKey to updatedStyle)) }
                        toast("Formatted $tgtKey")
                    }
                }
            )
        }
        if (showRowHeightDialog) {
            val targetRow = sheetsBridge.selectedRow
            WsRowColSizeDialog("Row ${targetRow + 1} Height", sheetsBridge.currentSheet.rowHeightsDp[targetRow] ?: 24f, { showRowHeightDialog = false }) { h ->
                if (sheetsBridge.guardEditable()) {
                    sheetsBridge.mutateSheet { it.copy(rowHeightsDp = it.rowHeightsDp + (targetRow to h.coerceIn(18f, 120f))) }
                }
            }
        }
        if (showColWidthDialog) {
            val targetCol = sheetsBridge.selectedCol
            WsRowColSizeDialog("Column ${wsColLetter(targetCol)} Width", sheetsBridge.currentSheet.colWidthsDp[targetCol] ?: 74f, { showColWidthDialog = false }) { w ->
                if (sheetsBridge.guardEditable()) {
                    sheetsBridge.mutateSheet { it.copy(colWidthsDp = it.colWidthsDp + (targetCol to w.coerceIn(44f, 260f))) }
                }
            }
        }
        if (showValidationDialog) {
            val targetKey = sheetsBridge.selectedKey
            WsDataValidationDialog(targetKey, sheetsBridge.currentSheet.validations[targetKey], { showValidationDialog = false }) { rule ->
                if (sheetsBridge.guardEditable()) {
                    sheetsBridge.mutateSheet { s ->
                        s.copy(validations = if (rule == null) s.validations - targetKey else s.validations + (targetKey to rule))
                    }
                    toast(if (rule == null) "Validation cleared" else "Validation applied to $targetKey")
                }
            }
        }
        if (showGoalSeekDialog) {
            WsGoalSeekDialog(sheetsBridge.selectedKey, { showGoalSeekDialog = false }) { fKey, target, iKey ->
                if (sheetsBridge.guardEditable()) {
                    val solved = sheetsBridge.currentSheet.solveGoalSeek(fKey, iKey, target)
                    if (solved != null) {
                        sheetsBridge.mutateSheet { s -> s.copy(cells = s.cells + (iKey to solved.toString())) }
                        if (iKey == sheetsBridge.selectedKey) sheetsBridge.formulaText = solved.toString()
                        toast("Goal Seek set $iKey = $solved")
                    } else {
                        toast("Ensure $fKey is a formula referencing $iKey")
                    }
                }
            }
        }
        if (showTextToColsDialog) {
            val targetCol = sheetsBridge.selectedCol
            WsTextToColumnsDialog(wsColLetter(targetCol), { showTextToColsDialog = false }) { delim ->
                if (sheetsBridge.guardEditable()) {
                    val (next, cnt) = sheetsBridge.currentSheet.textToColumns(targetCol, delim)
                    sheetsBridge.mutateSheet { next }
                    toast("Split $cnt row(s)")
                }
            }
        }
        if (showAdvFilterDialog) {
            val targetCol = sheetsBridge.selectedCol
            WsAdvancedFilterDialog(wsColLetter(targetCol), sheetsBridge.currentSheet.filterQuery.orEmpty(), { showAdvFilterDialog = false }) { q ->
                if (sheetsBridge.guardEditable()) {
                    sheetsBridge.mutateSheet { it.copy(hasFilter = q.isNotBlank(), filterColumn = if (q.isNotBlank()) targetCol else null, filterQuery = q.ifBlank { null }) }
                }
            }
        }
        if (showHeaderFooterDialog) {
            WsHeaderFooterDialog(sheetsBridge.currentSheet.headerText, sheetsBridge.currentSheet.footerText, { showHeaderFooterDialog = false }) { h, f ->
                if (sheetsBridge.guardEditable()) {
                    sheetsBridge.mutateSheet { it.copy(headerText = h, footerText = f) }
                    sheetsBridge.viewMode = WsSheetViewMode.PAGE_LAYOUT
                }
            }
        }
        if (showEvaluateDialog) {
            val targetKey = sheetsBridge.selectedKey
            val raw = sheetsBridge.currentSheet.cells[targetKey].orEmpty()
            val ev = sheetsBridge.evaluatedValues[targetKey] ?: raw
            WsEvaluateFormulaDialog(targetKey, raw, ev, wsExtractPrecedents(raw)) { showEvaluateDialog = false }
        }
        if (showErrorCheckDialog) {
            val errs = wsFindFormulaErrors(sheetsBridge.currentSheet, sheetsBridge.evaluatedValues)
            WsErrorCheckDialog(errs, { showErrorCheckDialog = false }) { key ->
                wsParseCellKey(key)?.let { (r, c) -> sheetsBridge.selectCell(r, c) }
            }
        }
        if (showTextBoxDialog) {
            WsSingleTextDialog("Insert Text Box", "Note text", "", { showTextBoxDialog = false }) { txt ->
                if (txt.isNotBlank()) {
                    if (activeSuite == WsSuiteApp.SHEETS) {
                        if (sheetsBridge.guardEditable()) {
                            sheetsBridge.mutateSheet { it.copy(textBoxes = it.textBoxes + txt) }
                        }
                    } else if (activeSuite == WsSuiteApp.WRITER) {
                        val idx = writerBridge.safeBlockIndex
                        if (writerBridge.mutateDoc("Inserted text box") { d ->
                            val list = d.blocks.toMutableList()
                            list.add((idx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.TEXT_BOX, text = txt))
                            d.copy(blocks = list)
                        }) {
                            writerBridge.activeBlockIndex = idx + 1
                        }
                    } else {
                        val cur = slidesBridge.slideItems.getOrNull(slidesBridge.activeSlideIndex) ?: return@WsSingleTextDialog
                        slidesBridge.slideItems[slidesBridge.activeSlideIndex] = cur.copy(extraNotes = cur.extraNotes + txt)
                        slidesBridge.syncSlidesToDeck()
                    }
                }
            }
        }
        if (showRenameSheetDialog) {
            val curName = sheetsBridge.sheets.getOrNull(renameSheetIdx)?.name.orEmpty()
            WsSingleTextDialog("Rename Sheet", "Sheet name", curName, { showRenameSheetDialog = false }) { newName ->
                if (renameSheetIdx !in sheetsBridge.sheets.indices) return@WsSingleTextDialog
                val invalidChars = charArrayOf('\\', '/', '?', '*', '[', ']', ':')
                val cleanName = newName.trim().filterNot { it in invalidChars }.take(31).trim()
                if (cleanName.isEmpty()) {
                    toast("Enter a valid sheet name (no \\ / ? * [ ] :)")
                    return@WsSingleTextDialog
                }
                val isDuplicate = sheetsBridge.sheets.withIndex().any { (i, s) ->
                    i != renameSheetIdx && s.name.equals(cleanName, ignoreCase = true)
                }
                if (isDuplicate) {
                    toast("Sheet \"$cleanName\" already exists")
                    return@WsSingleTextDialog
                }
                val targetSheet = sheetsBridge.sheets[renameSheetIdx]
                if (targetSheet.isProtected) {
                    toast("Sheet is protected")
                    return@WsSingleTextDialog
                }
                val oldName = targetSheet.name
                if (oldName != cleanName) {
                    sheetsBridge.ensureAllSheetsHydrated()
                }
                for (i in sheetsBridge.sheets.indices) {
                    val s = sheetsBridge.sheets[i]
                    val rewrittenCells = if (oldName != cleanName) {
                        s.cells.mapValues { (_, v) ->
                            if (v.startsWith("=")) wsRewriteCrossSheetRefs(v, oldName, cleanName) else v
                        }
                    } else s.cells
                    val rewrittenNamed = if (oldName != cleanName) {
                        s.namedRanges.mapValues { (_, ref) ->
                            if (ref.contains("!")) wsRewriteCrossSheetRefs("=$ref", oldName, cleanName).removePrefix("=") else ref
                        }
                    } else s.namedRanges
                    sheetsBridge.sheets[i] = if (i == renameSheetIdx) {
                        s.copy(name = cleanName, cells = rewrittenCells, namedRanges = rewrittenNamed)
                    } else {
                        s.copy(cells = rewrittenCells, namedRanges = rewrittenNamed)
                    }
                }
                sheetsBridge.pushWorkbook(structuralChange = true)
                toast("Renamed sheet to $cleanName")
            }
        }
        if (showSaveAsDialog) {
            val initFolder = activeTab.fileEntry.relativeFolder
                .takeUnless { it.equals("My Files", ignoreCase = true) }
                .orEmpty()
            WsSaveAsFolderPickerDialog(
                initialTitle = activeTab.fileEntry.title,
                initialFolder = initFolder,
                allFolders = allFolders,
                onDismiss = { showSaveAsDialog = false },
                onCreateFolder = onCreateFolderIn,
                onConfirm = { newTitle, targetFolder ->
                    if (activeSuite == WsSuiteApp.SHEETS) sheetsBridge.commitPendingCell()
                    if (onSaveAsToFolder != null) {
                        onSaveAsToFolder(newTitle, targetFolder)
                    } else {
                        onRenameActiveDoc(newTitle)
                        onSaveNow()
                    }
                    showBackstage = false
                    toast("Saved to ${targetFolder.ifEmpty { "App Workspace" }}/$newTitle")
                }
            )
        }
        if (showWatermarkDialog) {
            WsWriterWatermarkDialog(writerBridge.doc.pageSetup.watermarkText, { showWatermarkDialog = false }) { wm ->
                writerBridge.mutateDoc("Updated watermark") { it.copy(pageSetup = it.pageSetup.copy(watermarkText = wm)) }
            }
        }
        // Go To Cell dialog for Find & Select -> Go To Cell
        if (showGoToDialog) {
            WsSingleTextDialog("Go To Cell", "Cell address (e.g. C12)", sheetsBridge.selectedKey, { showGoToDialog = false }) { addr ->
                val parsed = wsParseCellKey(addr.trim())
                if (parsed != null) sheetsBridge.selectCell(parsed.first, parsed.second)
                else toast("Invalid cell reference: $addr")
            }
        }
        // Search / Jump across slide titles, subtitles, and speaker notes
        if (showSlideSearchDialog) {
            WsSingleTextDialog("Find in Slides", "Search title, subtitle, or notes", "", { showSlideSearchDialog = false }) { query ->
                val q = query.trim()
                if (q.isNotEmpty()) {
                    val found = slidesBridge.slideItems.indexOfFirst { s ->
                        s.title.contains(q, ignoreCase = true) ||
                            s.subtitle.contains(q, ignoreCase = true) ||
                            s.speakerNotes.contains(q, ignoreCase = true) ||
                            s.extraNotes.any { it.contains(q, ignoreCase = true) }
                    }
                    if (found >= 0) {
                        slidesBridge.activeSlideIndex = found
                        toast("Jumped to Slide ${found + 1}")
                    } else {
                        toast("No slide matched \"$q\"")
                    }
                }
            }
        }
        // ---------- All Desktop Document Dialogs ----------
        val activeWriterDoc = writerBridge.doc
        val activeWriterIdx = writerBridge.safeBlockIndex
        val activeWriterBlk = writerBridge.activeBlock
        when (val dlgMode = writerBridge.writerDialog) {
            "FIND", "REPLACE", "GOTO" -> WsWriterFindReplaceDialog(
                doc = activeWriterDoc,
                initialMode = dlgMode,
                totalPages = writerBridge.writerTotalPages,
                onDismiss = { writerBridge.writerDialog = null },
                onQueryChange = { writerBridge.writerSearchQuery = it },
                onJumpToBlock = { writerBridge.activeBlockIndex = it },
                onJumpToPage = { writerBridge.writerJumpPage = it },
                onReplaceAll = { find, repl ->
                    if (find.isEmpty()) return@WsWriterFindReplaceDialog
                    var count = 0
                    if (writerBridge.mutateDoc("Replaced '$find'") { d ->
                        d.copy(blocks = d.blocks.map { b ->
                            if (b.text.contains(find, ignoreCase = true)) {
                                count++
                                val nextText = b.text.replace(find, repl, ignoreCase = true)
                                val nextSpans = adjustInlineSpansOnTextEdit(b.inlineSpans, b.text, nextText)
                                b.copy(text = nextText, inlineSpans = nextSpans)
                            } else b
                        })
                    }) {
                        toast("Replaced in $count paragraph(s)")
                    }
                }
            )
            "PARAGRAPH_OPTIONS" -> WsWriterParagraphDialog(activeWriterBlk.style, { writerBridge.writerDialog = null }) { nextSt ->
                writerBridge.mutateDoc("Paragraph settings") { d ->
                    val list = d.blocks.toMutableList()
                    if (list.isNotEmpty()) list[activeWriterIdx] = list[activeWriterIdx].copy(style = nextSt)
                    d.copy(blocks = list)
                }
            }
            "PAGE_SETUP" -> WsWriterPageSetupDialog(activeWriterDoc.pageSetup, { writerBridge.writerDialog = null }) { nextSetup ->
                writerBridge.mutateDoc("Page setup") { it.copy(pageSetup = nextSetup) }
                toast("Page Setup applied")
            }
            "HEADER_FOOTER" -> WsWriterHeaderFooterDialog(
                setup = activeWriterDoc.pageSetup,
                docTitle = activeTab.fileEntry.title,
                onDismiss = { writerBridge.writerDialog = null },
                onApplyExtended = { nextSetup ->
                    writerBridge.mutateDoc("Header & Footer") { it.copy(pageSetup = nextSetup) }
                }
            ) { h, f, nums ->
                writerBridge.mutateDoc("Header & Footer") { it.copy(pageSetup = it.pageSetup.copy(headerText = h, footerText = f, showPageNumbers = nums)) }
            }
            "WATERMARK" -> WsWriterWatermarkDialog(activeWriterDoc.pageSetup.watermarkText, { writerBridge.writerDialog = null }) { wm ->
                writerBridge.mutateDoc("Watermark") { it.copy(pageSetup = it.pageSetup.copy(watermarkText = wm)) }
            }
            "INSERT_TABLE" -> WsWriterInsertTableDialog({ writerBridge.writerDialog = null }) { r, c ->
                val rows = List(r) { ri -> List(c) { ci -> if (ri == 0) "Col ${ci + 1}" else "" } }
                if (writerBridge.mutateDoc("Inserted $r×$c table") { d ->
                    val list = d.blocks.toMutableList()
                    list.add((activeWriterIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.TABLE, tableRows = rows))
                    d.copy(blocks = list)
                }) {
                    writerBridge.activeBlockIndex = activeWriterIdx + 1
                }
            }
            "EQUATION" -> WsWriterEquationDialog({ writerBridge.writerDialog = null }) { eq ->
                writerBridge.mutateDoc("Inserted equation") { d ->
                    val list = d.blocks.toMutableList()
                    list.add((activeWriterIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.EQUATION, text = eq))
                    d.copy(blocks = list)
                }
            }
            "SYMBOL" -> WsWriterSymbolDialog({ writerBridge.writerDialog = null }) { sym ->
                val sel = writerBridge.writerSelection
                var cursorAfter = sel.min + sym.length
                if (writerBridge.mutateDoc("Inserted symbol") { d ->
                    val list = d.blocks.toMutableList()
                    if (list.isNotEmpty()) {
                        val cur = list[activeWriterIdx]
                        val s = sel.min.coerceIn(0, cur.text.length)
                        val e = sel.max.coerceIn(s, cur.text.length)
                        val nextText = cur.text.substring(0, s) + sym + cur.text.substring(e)
                        cursorAfter = s + sym.length
                        val nextSpans = adjustInlineSpansOnTextEdit(cur.inlineSpans, cur.text, nextText)
                        list[activeWriterIdx] = cur.copy(text = nextText, inlineSpans = nextSpans)
                    }
                    d.copy(blocks = list)
                }) {
                    writerBridge.writerSelection = androidx.compose.ui.text.TextRange(cursorAfter)
                }
            }
            "EDITOR" -> WsWriterEditorReportDialog(activeWriterDoc.analyzeDocument(), { writerBridge.writerDialog = null }) { idx ->
                writerBridge.activeBlockIndex = idx
            }
            "NAV_PANE" -> WsWriterNavPaneDialog(activeWriterDoc.blocks, { writerBridge.writerDialog = null }) { idx ->
                writerBridge.activeBlockIndex = idx
            }
            "ADD_COMMENT" -> WsSingleTextDialog("New Comment", "Comment on paragraph ${activeWriterIdx + 1}", "", { writerBridge.writerDialog = null }) { msg ->
                if (msg.isNotBlank()) {
                    writerBridge.mutateDoc("Added comment") { d ->
                        d.copy(comments = d.comments + DocComment(blockId = activeWriterBlk.id, message = msg))
                    }
                    toast("Comment added")
                }
            }
            "VIEW_COMMENTS" -> WsWriterCommentsDialog(
                comments = activeWriterDoc.comments,
                onDismiss = { writerBridge.writerDialog = null },
                onDelete = { cid -> writerBridge.mutateDoc { d -> d.copy(comments = d.comments.filterNot { it.id == cid }) } },
                onJumpToBlockId = { bid -> val idx = activeWriterDoc.blocks.indexOfFirst { it.id == bid }; if (idx >= 0) writerBridge.activeBlockIndex = idx }
            )
            "HYPERLINK" -> WsSingleTextDialog("Insert Link URL", "https://...", activeWriterBlk.hyperlinkUrl.orEmpty(), { writerBridge.writerDialog = null }) { url ->
                writerBridge.mutateDoc("Updated link") { d ->
                    val list = d.blocks.toMutableList()
                    if (list.isNotEmpty()) list[activeWriterIdx] = list[activeWriterIdx].copy(hyperlinkUrl = url.ifBlank { null })
                    d.copy(blocks = list)
                }
            }
            "WORDART" -> WsSingleTextDialog("Insert Styled Banner", "Display title text", "ANNUAL REPORT", { writerBridge.writerDialog = null }) { txt ->
                if (txt.isNotBlank()) {
                    writerBridge.mutateDoc("Inserted Styled Banner") { d ->
                        val list = d.blocks.toMutableList()
                        list.add((activeWriterIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.TITLE, text = txt.uppercase(), style = TextFormatStyle(fontSizeSp = 24f, bold = true, textColorHex = "#185ABD", paragraphShadingHex = "#EEF2FF", align = shree.office.model.HorizontalAlign.CENTER)))
                        d.copy(blocks = list)
                    }
                }
            }
            "CITATION" -> WsSingleTextDialog("Insert Citation (APA/MLA)", "Author (Year). Title.", "(Smith, 2026)", { writerBridge.writerDialog = null }) { cite ->
                if (cite.isNotBlank()) {
                    writerBridge.mutateDoc("Inserted citation") { d ->
                        val list = d.blocks.toMutableList()
                        list.add((activeWriterIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.CITATION, text = cite))
                        d.copy(blocks = list)
                    }
                }
            }
            "REVISIONS" -> WsWriterCommentsDialog(
                comments = activeWriterDoc.revisions.map { DocComment(id = it.id, blockId = "", author = it.author, message = it.summary) },
                onDismiss = { writerBridge.writerDialog = null },
                onDelete = { rid -> writerBridge.mutateDoc { d -> d.copy(revisions = d.revisions.filterNot { it.id == rid }) } },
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
                doc = activeWriterDoc,
                documentTitle = activeTab.fileEntry.title,
                pageCount = writerBridge.writerTotalPages,
                onShareFormat = onExportDocFormat,
                onSaveFormatToDevice = onSaveDocFormat,
                onOpenPrintPreview = { showPrintPreview = true },
                onDismiss = { showDocExportDialog = false }
            )
        }
        if (showSlideshow) {
            WsSlideshowPlayer(
                slides = slidesBridge.slideItems,
                transition = slidesBridge.slideTransition,
                startIndex = slideshowStartIndex,
                aspectRatio = slidesBridge.slideDeck.aspectRatio,
                footerText = slidesBridge.slideDeck.footerText,
                onExit = { showSlideshow = false }
            )
        }
        if (showMasterCommands) {
            val isDocMode = activeSuite == WsSuiteApp.WRITER
            val cmdList = remember(isDocMode, activeWriterDoc, activeWriterIdx, sheetsBridge.activeSheetIndex) {
                if (isDocMode) {
                    buildWriterMasterCommands(
                        uiState = writerBridge.canvasUiState,
                        onSave = { onSaveNow(); toast("Saved") },
                        onShare = onShare,
                        onPrintPreview = { showPrintPreview = true },
                        onOpenSaveAs = { showSaveAsDialog = true },
                        onCommitCellToast = ::toast
                    )
                } else {
                    buildSheetsMasterCommands(
                        currentSheet = sheetsBridge.currentSheet,
                        selectedRow = sheetsBridge.selectedRow,
                        selectedCol = sheetsBridge.selectedCol,
                        selectedKey = sheetsBridge.selectedKey,
                        evaluatedValues = sheetsBridge.evaluatedValues,
                        pageSetup = sheetsBridge.pageSetup,
                        viewMode = sheetsBridge.viewMode,
                        showFormulas = sheetsBridge.showFormulas,
                        zoomPercent = sheetsBridge.zoomPercent,
                        onPrintPreview = { showPrintPreview = true },
                        onSave = { sheetsBridge.commitPendingCell(); onSaveNow(); toast("Saved") },
                        onShare = onShare,
                        onImportCsv = onImportFile,
                        onOpenFindReplace = { repl -> findStartReplace = repl; showFindDialog = true },
                        onMutateSheet = { t ->
                            val prev = sheetsBridge.currentSheet
                            val probe = t(prev)
                            if (probe.isProtected != prev.isProtected || sheetsBridge.guardEditable()) {
                                sheetsBridge.mutateSheet { probe }
                            }
                        },
                        onAddPivotSheet = {
                            val p = sheetsBridge.currentSheet.buildPivotSheet(
                                "Pivot_${sheetsBridge.sheets.size}",
                                (sheetsBridge.selectedCol - 1).coerceAtLeast(0),
                                sheetsBridge.selectedCol,
                                sheetsBridge.evaluatedValues
                            )
                            sheetsBridge.markSheetHydrated(p.id)
                            sheetsBridge.sheets.add(p)
                            sheetsBridge.activeSheetIndex = sheetsBridge.sheets.lastIndex
                            sheetsBridge.pushWorkbook(structuralChange = true)
                            toast("Created Pivot sheet")
                        },
                        onAddStatsSheet = {
                            val st = sheetsBridge.currentSheet.buildStatsSheet("Stats_${sheetsBridge.sheets.size}", sheetsBridge.selectedCol, sheetsBridge.evaluatedValues)
                            sheetsBridge.markSheetHydrated(st.id)
                            sheetsBridge.sheets.add(st)
                            sheetsBridge.activeSheetIndex = sheetsBridge.sheets.lastIndex
                            sheetsBridge.pushWorkbook(structuralChange = true)
                            toast("Descriptive Statistics sheet created")
                        },
                        onAddForecastSheet = {
                            val fc = sheetsBridge.currentSheet.buildForecastSheet("Forecast_${sheetsBridge.sheets.size}", sheetsBridge.selectedCol, sheetsBridge.evaluatedValues)
                            sheetsBridge.markSheetHydrated(fc.id)
                            sheetsBridge.sheets.add(fc)
                            sheetsBridge.activeSheetIndex = sheetsBridge.sheets.lastIndex
                            sheetsBridge.pushWorkbook(structuralChange = true)
                            toast("Forecast sheet created")
                        },
                        onOpenDialog = { dlg ->
                            when (dlg) {
                                "LINK" -> if (sheetsBridge.guardEditable()) showLinkDialog = true
                                "COMMENT" -> if (sheetsBridge.guardEditable()) { commentTargetKey = sheetsBridge.selectedKey; showCommentDialog = true }
                                "TEXTBOX" -> if (sheetsBridge.guardEditable()) showTextBoxDialog = true
                                "PAGE_SETUP" -> showPageSetupDialog = true
                                "FUNCTIONS" -> showFunctionPicker = true
                                "NAMES" -> if (sheetsBridge.guardEditable()) showNameManager = true
                                "EVALUATE" -> showEvaluateDialog = true
                                "ERRORS" -> showErrorCheckDialog = true
                                "TEXT_TO_COLS" -> if (sheetsBridge.guardEditable()) showTextToColsDialog = true
                                "VALIDATION" -> if (sheetsBridge.guardEditable()) showValidationDialog = true
                                "GOAL_SEEK" -> if (sheetsBridge.guardEditable()) showGoalSeekDialog = true
                            }
                        },
                        onInsertFormula = sheetsBridge::insertFormulaHelper,
                        onUpdatePageSetup = { transform -> sheetsBridge.mutatePageSetup(transform) },
                        onSetViewMode = { sheetsBridge.viewMode = it },
                        onToggleShowFormulas = { sheetsBridge.showFormulas = !sheetsBridge.showFormulas },
                        onSetZoom = { sheetsBridge.zoomPercent = it },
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
            val openSettingsClean: () -> Unit = {
                showAiCopilot = false
                showAiEngineModal = true
            }
            when (activeSuite) {
                WsSuiteApp.SHEETS -> {
                    val tempWb = remember(sheetsBridge.sheets.toList(), sheetsBridge.activeSheetIndex) {
                        sheetsBridge.workbook.updateSheetsWithHydration(
                            sheetsBridge.sheets.toList(),
                            sheetsBridge.activeSheetIndex,
                            sheetsBridge.hydratedIdsSnapshot()
                        )
                    }
                    val modelSheet = tempWb.sheets.getOrElse(sheetsBridge.activeSheetIndex) { tempWb.sheets.firstOrNull() ?: Worksheet() }
                    val evalTyped = remember(tempWb, sheetsBridge.activeSheetIndex) {
                        FormulaEngine.evaluateWorksheet(tempWb, sheetsBridge.activeSheetIndex)
                    }
                    SheetAiCopilotDialog(
                        sheet = modelSheet,
                        evaluated = evalTyped,
                        activeRange = sheetsBridge.selectedKey,
                        onInsertFormula = { formula ->
                            if (sheetsBridge.guardEditable()) {
                                sheetsBridge.formulaText = formula
                                sheetsBridge.commitPendingCell()
                                showAiCopilot = false
                                toast("Inserted $formula")
                            }
                        },
                        onExecuteAction = { action ->
                            if (sheetsBridge.guardEditable()) {
                                when (action) {
                                    is AiSheetAction.ApplyFilter -> {
                                        sheetsBridge.mutateSheet {
                                            it.copy(hasFilter = true, filterHeaderRow = action.headerRow)
                                        }
                                        showAiCopilot = false
                                        toast("Applied AutoFilter at Row ${action.headerRow + 1} ⚡")
                                    }
                                    is AiSheetAction.StyleRow -> {
                                        // Apply fill color, contrasting text color, and bold formatting across the target row range
                                        val bgColor = Color(action.bgColorHex)
                                        val fgColor = Color(action.textColorHex)
                                        sheetsBridge.mutateSheet { s ->
                                            val updatedStyles = s.styles.toMutableMap()
                                            val endCol = maxOf(action.colStart, action.colEnd)
                                            for (c in action.colStart..endCol) {
                                                val key = wsCellKey(action.rowIndex, c)
                                                val cur = updatedStyles[key] ?: WsCellStyle()
                                                updatedStyles[key] = cur.copy(
                                                    fillColor = bgColor,
                                                    textColor = fgColor,
                                                    bold = action.bold
                                                )
                                            }
                                            s.copy(styles = updatedStyles)
                                        }
                                        showAiCopilot = false
                                        toast("Styled Row ${action.rowIndex + 1} ⚡")
                                    }
                                    is AiSheetAction.InsertRows -> {
                                        sheetsBridge.mutateSheet {
                                            it.insertRowsAt(action.atRow, action.count)
                                        }
                                        showAiCopilot = false
                                        toast("Inserted ${action.count} rows at Row ${action.atRow + 1} ⚡")
                                    }
                                    is AiSheetAction.InsertCols -> {
                                        sheetsBridge.mutateSheet {
                                            it.insertColsAt(action.atCol, action.count)
                                        }
                                        showAiCopilot = false
                                        toast("Inserted ${action.count} columns ⚡")
                                    }
                                    is AiSheetAction.DeleteRows -> {
                                        sheetsBridge.mutateSheet {
                                            it.deleteRowRange(action.range)
                                        }
                                        showAiCopilot = false
                                        toast("Deleted rows ⚡")
                                    }
                                    is AiSheetAction.DeleteCols -> {
                                        sheetsBridge.mutateSheet {
                                            it.deleteColRange(action.range)
                                        }
                                        showAiCopilot = false
                                        toast("Deleted columns ⚡")
                                    }
                                    is AiSheetAction.SortColumn -> {
                                        val colName = SpreadsheetUtils.colIndexToName(action.colIndex)
                                        sheetsBridge.mutateSheet {
                                            it.sortByColumn(action.colIndex, action.ascending)
                                        }
                                        showAiCopilot = false
                                        toast("Sorted column $colName ⚡")
                                    }
                                    is AiSheetAction.AutoFit -> {
                                        sheetsBridge.mutateSheet {
                                            if (action.isCol) it.autoFitCol(action.index) else it.autoFitRow(action.index)
                                        }
                                        showAiCopilot = false
                                        toast("AutoFit applied ⚡")
                                    }
                                    is AiSheetAction.ClearFormat -> {
                                        sheetsBridge.mutateSheet {
                                            it.copy(styles = emptyMap())
                                        }
                                        showAiCopilot = false
                                        toast("Cleared formatting ⚡")
                                    }
                                }
                            }
                        },
                        onOpenSettings = openSettingsClean,
                        onMinimize = { showAiCopilot = false },
                        onDismiss = { showAiCopilot = false },
                        chatMessages = sheetChatMessages
                    )
                }

                WsSuiteApp.WRITER -> {
                    val copilotDoc = writerBridge.doc
                    val plainText = remember(copilotDoc.blocks) {
                        copilotDoc.blocks.joinToString("\n") { it.text }
                    }
                    DocsAiCopilotDialog(
                        documentText = plainText,
                        onInsertText = { generated ->
                            val currentIdx = writerBridge.safeBlockIndex
                            val parsedBlocks = parseAiGeneratedTextToBlocks(generated)
                            if (writerBridge.mutateDoc("Inserted AI content") { d ->
                                val list = d.blocks.toMutableList()
                                val insertAt = (currentIdx + 1).coerceIn(0, list.size)
                                list.addAll(insertAt, parsedBlocks)
                                d.copy(blocks = list)
                            }) {
                                writerBridge.activeBlockIndex = (currentIdx + parsedBlocks.size).coerceAtLeast(0)
                                showAiCopilot = false
                                toast("Inserted ${parsedBlocks.size} paragraphs ⚡")
                            }
                        },
                        onReplaceBlock = { generated ->
                            val currentIdx = writerBridge.safeBlockIndex
                            val parsedBlocks = parseAiGeneratedTextToBlocks(generated)
                            if (writerBridge.mutateDoc("Replaced block with AI text") { d ->
                                val list = d.blocks.toMutableList()
                                if (list.isNotEmpty() && currentIdx in list.indices) {
                                    list.removeAt(currentIdx)
                                    list.addAll(currentIdx, parsedBlocks)
                                } else {
                                    list.addAll(parsedBlocks)
                                }
                                d.copy(blocks = list)
                            }) {
                                writerBridge.activeBlockIndex = currentIdx
                                showAiCopilot = false
                                toast("Updated paragraph ⚡")
                            }
                        },
                        onGenerateSlidesDeck = {
                            val deck = AiCopilotEngine.convertDocBlocksToSlideDeck(activeTab.fileEntry.title, copilotDoc.blocks)
                            onCreateSlidesDeck("${activeTab.fileEntry.title} Deck", deck)
                            showAiCopilot = false
                            toast("Generated Slides deck")
                        },
                        onExecuteDocAction = { docAction ->
                            val currentIdx = writerBridge.safeBlockIndex
                            when (docAction) {
                                is AiDocAction.InsertTable -> {
                                    if (writerBridge.mutateDoc("Inserted ${docAction.rows}×${docAction.cols} table") { d ->
                                        val list = d.blocks.toMutableList()
                                        val emptyTable = List(docAction.rows) { List(docAction.cols) { "" } }
                                        list.add((currentIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.TABLE, tableRows = emptyTable))
                                        d.copy(blocks = list)
                                    }) {
                                        writerBridge.activeBlockIndex = currentIdx + 1
                                        showAiCopilot = false
                                        toast("Inserted ${docAction.rows}×${docAction.cols} Table ⚡")
                                    }
                                }
                                is AiDocAction.InsertPageBreak -> {
                                    if (writerBridge.mutateDoc("Inserted page break") { d ->
                                        val list = d.blocks.toMutableList()
                                        list.add((currentIdx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.PAGE_BREAK))
                                        d.copy(blocks = list)
                                    }) {
                                        writerBridge.activeBlockIndex = currentIdx + 1
                                        showAiCopilot = false
                                        toast("Inserted Page Break ⚡")
                                    }
                                }
                                is AiDocAction.ClearFormatting -> {
                                    if (writerBridge.mutateDoc("Cleared formatting") { d ->
                                        val list = d.blocks.map { it.copy(style = TextFormatStyle(), inlineSpans = emptyList()) }
                                        d.copy(blocks = list)
                                    }) {
                                        showAiCopilot = false
                                        toast("Cleared formatting ⚡")
                                    }
                                }
                            }
                        },
                        onOpenSettings = openSettingsClean,
                        onMinimize = { showAiCopilot = false },
                        onDismiss = { showAiCopilot = false },
                        chatMessages = docsChatMessages
                    )
                }

                WsSuiteApp.SLIDES -> {
                    val latestDeck = remember(slidesBridge.slideItems.toList(), slidesBridge.activeSlideIndex) {
                        slidesBridge.slideDeck.withUpdatedWsSlides(slidesBridge.slideItems.toList(), slidesBridge.activeSlideIndex)
                    }
                    SlidesAiCopilotDialog(
                        deck = latestDeck,
                        activeSlideIndex = slidesBridge.activeSlideIndex,
                        onInsertSlide = { slidePage ->
                            val updatedSlides = latestDeck.slides.toMutableList().apply {
                                add((slidesBridge.activeSlideIndex + 1).coerceIn(0, size), slidePage)
                            }
                            val nextIdx = (slidesBridge.activeSlideIndex + 1).coerceIn(0, updatedSlides.lastIndex)
                            onUpdateSlides(latestDeck.copy(slides = updatedSlides, activeSlideIndex = nextIdx))
                            slidesBridge.activeSlideIndex = nextIdx
                            toast("Added AI slide")
                        },
                        onSaveSpeakerNotes = { notes ->
                            val cur = slidesBridge.slideItems.getOrNull(slidesBridge.activeSlideIndex) ?: return@SlidesAiCopilotDialog
                            val mergedNotes = if (cur.speakerNotes.isBlank()) notes else "${cur.speakerNotes}\n$notes"
                            slidesBridge.slideItems[slidesBridge.activeSlideIndex] = cur.copy(speakerNotes = mergedNotes)
                            slidesBridge.syncSlidesToDeck()
                            toast("Saved speaker notes")
                        },
                        onAddTextToSlide = { txt ->
                            val cur = slidesBridge.slideItems.getOrNull(slidesBridge.activeSlideIndex) ?: return@SlidesAiCopilotDialog
                            slidesBridge.slideItems[slidesBridge.activeSlideIndex] = cur.copy(extraNotes = cur.extraNotes + txt)
                            slidesBridge.syncSlidesToDeck()
                            toast("Added text to slide")
                        },
                        onOpenSettings = openSettingsClean,
                        onDismiss = { showAiCopilot = false },
                        chatMessages = slidesChatMessages
                    )
                }

                WsSuiteApp.PDF -> {
                    // Extract real PDF page text asynchronously so AI Copilot can analyze the actual document
                    var pdfExtractedContext by remember(activeTab.fileEntry.path) {
                        mutableStateOf("Document Title: ${activeTab.fileEntry.title}\nFormat: PDF\n(Extracting text...)")
                    }
                    LaunchedEffect(showAiCopilot, activeTab.fileEntry.path, activeSuite) {
                        if (!showAiCopilot) return@LaunchedEffect
                        val path = activeTab.fileEntry.path
                        val title = activeTab.fileEntry.title
                        val extracted = withContext(Dispatchers.IO) {
                            runCatching {
                                val file = File(path)
                                if (!file.exists()) {
                                    "Document Title: $title\nFormat: PDF\n(File unavailable on disk.)"
                                } else {
                                    val pages = PdfTextSearchEngine.extractPages(file, maxPages = 30)
                                    val combined = buildString {
                                        append("Document Title: ").append(title).append("\nFormat: PDF\n\n")
                                        var chars = 0
                                        for (pg in pages) {
                                            val body = pg.fullText.trim()
                                            if (body.isEmpty()) continue
                                            val section = "--- Page ${pg.pageIndex + 1} ---\n$body\n\n"
                                            if (chars + section.length > 16_000) {
                                                append(section.take((16_000 - chars).coerceAtLeast(0)))
                                                append("\n...[truncated for context limit]")
                                                break
                                            }
                                            append(section)
                                            chars += section.length
                                        }
                                    }.trim()
                                    if (combined.lines().size <= 2) {
                                        "Document Title: $title\nFormat: PDF\n(No embedded text found; this PDF may be scanned images.)"
                                    } else {
                                        combined
                                    }
                                }
                            }.getOrElse {
                                "Document Title: $title\nFormat: PDF\n(Unable to read PDF text.)"
                            }
                        }
                        pdfExtractedContext = extracted
                    }
                    DocsAiCopilotDialog(
                        documentText = pdfExtractedContext,
                        onInsertText = { toast("PDF is view-only") },
                        onReplaceBlock = { toast("PDF is view-only") },
                        onGenerateSlidesDeck = { /* no-op */ },
                        onExecuteDocAction = { /* no-op */ },
                        onOpenSettings = openSettingsClean,
                        onMinimize = { showAiCopilot = false },
                        onDismiss = { showAiCopilot = false },
                        chatMessages = docsChatMessages
                    )
                }
            }
        }

        // Unified AI Engine Studio modal with explicit Done button and zero ghost-dialog freeze
        if (showAiEngineModal) {
            AiEngineSettingsDialog(onDismiss = { showAiEngineModal = false })
        }
    }
}

// Parses multi-paragraph AI generated text (markdown headers, bullets, numbers) into structured DocBlocks
private fun parseAiGeneratedTextToBlocks(raw: String): List<DocBlock> {
    val clean = raw.trim()
    if (clean.isEmpty()) return emptyList()
    val lines = clean.split("\n\n", "\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (lines.isEmpty()) return listOf(DocBlock(text = clean, type = DocBlockType.PARAGRAPH))

    return lines.map { line ->
        when {
            line.startsWith("### ") -> DocBlock(text = line.removePrefix("### ").trim(), type = DocBlockType.HEADING_2)
            line.startsWith("## ") -> DocBlock(text = line.removePrefix("## ").trim(), type = DocBlockType.HEADING_1)
            line.startsWith("# ") -> DocBlock(text = line.removePrefix("# ").trim(), type = DocBlockType.TITLE)
            line.startsWith("• ") || line.startsWith("- ") || line.startsWith("* ") ->
                DocBlock(text = line.drop(2).trim(), type = DocBlockType.BULLET)
            Regex("""^\d+\.\s+""").containsMatchIn(line) -> {
                val text = line.replaceFirst(Regex("""^\d+\.\s+"""), "").trim()
                DocBlock(text = text, type = DocBlockType.NUMBERED)
            }
            else -> DocBlock(text = line, type = DocBlockType.PARAGRAPH)
        }
    }
}
