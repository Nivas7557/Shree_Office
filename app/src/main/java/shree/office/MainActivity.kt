package shree.office

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.engine.AiCopilotEngine
import shree.office.ui.components.ExportDocumentDialog
import shree.office.ui.components.HomeCreateRollupOverlay
import shree.office.ui.components.LocalShareDialog
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.PdfExportStatusOverlay
import shree.office.ui.components.RibbonSettingsModal
import shree.office.ui.components.TemplatesGalleryDialog
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.screens.DocsEditorScreen
import shree.office.ui.screens.HomeScreen
import shree.office.ui.screens.PdfViewerScreen
import shree.office.ui.screens.PrintStudioDialog
import shree.office.ui.screens.SheetsEditorScreen
import shree.office.ui.screens.SlidesEditorScreen
import shree.office.ui.screens.ToolsScreen
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.ShreeOfficeTheme
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.glossyPill
import shree.office.viewmodel.HomeNavTab
import shree.office.viewmodel.HomeSubView
import shree.office.viewmodel.OfficeViewModel
import java.util.Locale

// Entry point Activity hosting Shree Office:
// - Home Shell with Left "Home 🏠" & Right "Tools" bottom navigation + bottom-right `+` glossy Word/Excel/PPT roll-up menu
// - Single-mounted active editor (zero RAM waste for background tabs) with WPS bottom-left roll-up Window Stack & MS Office Ribbons
class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private val pendingOpenUri = mutableStateOf<Uri?>(null)

    private fun extractIncomingUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> intent.data
            else -> null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingUri(intent)?.let { uri ->
            pendingOpenUri.value = uri
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            pendingOpenUri.value = extractIncomingUri(intent)
        }

        // Initialize system Text-To-Speech engine for Docs Read Aloud support
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
            }
        }

        setContent {
            val vm: OfficeViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            val context = LocalContext.current

            // Automatically import & open files tapped from Files, WhatsApp, Gmail, or Downloads
            val incomingUri by pendingOpenUri
            LaunchedEffect(incomingUri) {
                incomingUri?.let { uri ->
                    pendingOpenUri.value = null
                    vm.handleIncomingIntentUri(uri)
                }
            }

            // Show transient status notifications (saved, imported, renamed, RAM freed, etc.)
            LaunchedEffect(state.statusBanner) {
                state.statusBanner?.let { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    vm.clearStatusBanner()
                }
            }

            // Zero-permission Android Storage Access Framework document picker for importing .docx/.xlsx/.pptx/.csv/.txt
            val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) vm.importExternalFile(uri)
            }

            // Zero-permission SAF CreateDocument launcher for saving crisp converted .pdf files directly to device storage
            var pendingPdfEntry by remember { mutableStateOf<FileEntry?>(null) }
            val savePdfLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/pdf")
            ) { destUri ->
                val target = pendingPdfEntry
                pendingPdfEntry = null
                if (destUri != null && target != null) {
                    vm.saveEntryAsPdfToUri(target, destUri)
                }
            }
            fun launchSavePdfAs(entry: FileEntry) {
                pendingPdfEntry = entry
                savePdfLauncher.launch("${entry.title.ifBlank { "ShreeExport" }}.pdf")
            }

            var createRollupOpen by remember { mutableStateOf(false) }
            var showHomeTemplatesDialog by remember { mutableStateOf(false) }
            var showExportDialog by remember { mutableStateOf(false) }
            var showPrintStudio by remember { mutableStateOf(false) }
            var showLocalShareDialog by remember { mutableStateOf(false) }
            var showRibbonSettings by remember { mutableStateOf(false) }
            var ribbonSettingsInitialSuite by remember { mutableStateOf(OfficeFileType.DOC) }

            // Helper: creates and immediately opens a blank Word, Excel, or PowerPoint file
            fun quickCreateAndOpen(type: OfficeFileType) {
                val tpl = when (type) {
                    OfficeFileType.DOC -> "doc_blank"
                    OfficeFileType.SHEET -> "xl_blank"
                    OfficeFileType.SLIDE -> "ppt_blank"
                    OfficeFileType.PDF -> "doc_blank"
                }
                val inFolder = !state.isViewingEditor &&
                    state.selectedHomeTab == HomeNavTab.HOME &&
                    state.homeSubView == HomeSubView.FILES
                vm.createAndOpenFile("", type, tpl, inCurrentFolder = inFolder)
            }

            // Smart hardware Back handling: closes templates/create rollup -> returns from editor to Home -> navigates up folders -> returns from Tools to Home
            BackHandler(
                enabled = showHomeTemplatesDialog ||
                    createRollupOpen ||
                    state.isViewingEditor ||
                    (state.selectedHomeTab == HomeNavTab.HOME && state.homeSubView == HomeSubView.FILES && state.currentFolder.isNotEmpty()) ||
                    state.selectedHomeTab == HomeNavTab.TOOLS
            ) {
                when {
                    showHomeTemplatesDialog -> showHomeTemplatesDialog = false
                    createRollupOpen -> createRollupOpen = false
                    state.isViewingEditor -> vm.showDashboard()
                    state.selectedHomeTab == HomeNavTab.HOME && state.homeSubView == HomeSubView.FILES && state.currentFolder.isNotEmpty() -> vm.navigateUpFolder()
                    state.selectedHomeTab == HomeNavTab.TOOLS -> vm.selectHomeNav(HomeNavTab.HOME)
                }
            }

            LaunchedEffect(state.isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (state.isDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (state.isDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            ShreeOfficeTheme(darkTheme = state.isDarkTheme, palette = state.themePalette) {
                val activeTab = state.activeTab
                // Route key drives hardware-accelerated spring transitions between Home shell and single-mounted Editor windows
                val routeKey = if (state.isViewingEditor && activeTab != null) "editor_${activeTab.tabId}" else "home_shell"

                Box(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = routeKey,
                    transitionSpec = {
                        MotionTokens.documentWindowEnter().togetherWith(MotionTokens.documentWindowExit())
                    },
                    modifier = Modifier.fillMaxSize().gpuAcceleratedLayer(),
                    label = "root_navigation_transition"
                ) { targetRoute ->
                    // Resolve the exact tab matching targetRoute so outgoing windows never flicker during crossfades
                    val currentActiveTab = if (targetRoute.startsWith("editor_")) {
                        val id = targetRoute.removePrefix("editor_")
                        state.openTabs.find { it.tabId == id } ?: state.activeTab
                    } else null
                    if (targetRoute.startsWith("editor_") && currentActiveTab != null) {
                        // Mount ONLY the currently active editor tree in RAM for zero background lag
                        when (currentActiveTab.type) {
                            OfficeFileType.DOC -> DocsEditorScreen(
                                tab = currentActiveTab,
                                openTabs = state.openTabs,
                                onGoHome = { vm.showDashboard() },
                                onSelectOpenTab = { vm.selectTab(it) },
                                onCloseOpenTab = { vm.closeTab(it) },
                                onQuickCreateTab = { quickCreateAndOpen(it) },
                                onUpdateDoc = { rec, fn -> vm.updateActiveDoc(rec, fn) },
                                onUndo = { vm.undoActiveTab() },
                                onRedo = { vm.redoActiveTab() },
                                onSave = { vm.saveActiveTab() },
                                onSaveCopy = { vm.duplicateActiveTab() },
                                onExportFormat = { fmt -> vm.exportActiveTab(fmt) },
                                onSavePdfToDevice = { launchSavePdfAs(currentActiveTab.fileEntry) },
                                onRenameTab = { newName -> vm.renameActiveTab(newName) },
                                onExportClick = { showExportDialog = true },
                                onSpeak = { text -> tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "shree_tts") },
                                onOpenLocalShare = { showLocalShareDialog = true },
                                onGenerateSlidesDeck = { title, blocks ->
                                    val deck = AiCopilotEngine.convertDocBlocksToSlideDeck(title, blocks)
                                    vm.createAndOpenSlideDeck("${title}_Slides", deck)
                                },
                                onPrintClick = { showPrintStudio = true },
                                wordRibbonConfig = state.wordRibbonConfig,
                                onOpenRibbonSettings = {
                                    ribbonSettingsInitialSuite = OfficeFileType.DOC
                                    showRibbonSettings = true
                                }
                            )
                            OfficeFileType.SHEET -> SheetsEditorScreen(
                                tab = currentActiveTab,
                                openTabs = state.openTabs,
                                onGoHome = { vm.showDashboard() },
                                onSelectOpenTab = { vm.selectTab(it) },
                                onCloseOpenTab = { vm.closeTab(it) },
                                onQuickCreateTab = { quickCreateAndOpen(it) },
                                onUpdateWorkbook = { rec, fn -> vm.updateActiveSheet(rec, fn) },
                                onUndo = { vm.undoActiveTab() },
                                onRedo = { vm.redoActiveTab() },
                                onSave = { vm.saveActiveTab() },
                                onSaveCopy = { vm.duplicateActiveTab() },
                                onExportFormat = { fmt -> vm.exportActiveTab(fmt) },
                                onSavePdfToDevice = { launchSavePdfAs(currentActiveTab.fileEntry) },
                                onRenameTab = { newName -> vm.renameActiveTab(newName) },
                                onExportClick = { showExportDialog = true },
                                onOpenLocalShare = { showLocalShareDialog = true },
                                onPrintClick = { showPrintStudio = true },
                                excelRibbonConfig = state.excelRibbonConfig,
                                onOpenRibbonSettings = {
                                    ribbonSettingsInitialSuite = OfficeFileType.SHEET
                                    showRibbonSettings = true
                                }
                            )
                            OfficeFileType.SLIDE -> SlidesEditorScreen(
                                tab = currentActiveTab,
                                openTabs = state.openTabs,
                                onGoHome = { vm.showDashboard() },
                                onSelectOpenTab = { vm.selectTab(it) },
                                onCloseOpenTab = { vm.closeTab(it) },
                                onQuickCreateTab = { quickCreateAndOpen(it) },
                                onUpdateDeck = { rec, fn -> vm.updateActiveSlides(rec, fn) },
                                onUndo = { vm.undoActiveTab() },
                                onRedo = { vm.redoActiveTab() },
                                onSave = { vm.saveActiveTab() },
                                onSaveCopy = { vm.duplicateActiveTab() },
                                onExportFormat = { fmt -> vm.exportActiveTab(fmt) },
                                onSavePdfToDevice = { launchSavePdfAs(currentActiveTab.fileEntry) },
                                onRenameTab = { newName -> vm.renameActiveTab(newName) },
                                onExportClick = { showExportDialog = true },
                                onOpenLocalShare = { showLocalShareDialog = true },
                                onPrintClick = { showPrintStudio = true }
                            )
                            OfficeFileType.PDF -> PdfViewerScreen(
                                tab = currentActiveTab,
                                onGoHome = { vm.showDashboard() },
                                onSharePdf = { vm.exportActiveTab("PDF") },
                                onSavePdfCopy = { launchSavePdfAs(currentActiveTab.fileEntry) },
                                onPrintClick = { showPrintStudio = true }
                            )
                        }
                    } else {
                        // Home Shell: Left = Home, Right = Tools, plus Bottom-Right `+` FAB with Spring Glossy Roll-Up Menu
                        val fabRotation by animateFloatAsState(
                            targetValue = if (createRollupOpen) 45f else 0f,
                            animationSpec = MotionTokens.FloatingPillSpring,
                            label = "fab_rotation"
                        )

                    val crystalChrome = LocalCrystalTheme.current
                    val fabAccent = MaterialTheme.colorScheme.primary
                    val fabInk = OfficeTokens.contrastInkOn(fabAccent)
                    Scaffold(
                        modifier = Modifier.fillMaxSize().crystalBackground(),
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        floatingActionButton = {
                            FloatingActionButton(
                                onClick = { createRollupOpen = !createRollupOpen },
                                containerColor = Color.Transparent,
                                contentColor = fabInk,
                                elevation = FloatingActionButtonDefaults.elevation(
                                    defaultElevation = 6.dp,
                                    pressedElevation = 10.dp
                                ),
                                modifier = Modifier
                                    .glossyPill(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = listOf(
                                            fabAccent,
                                            state.themePalette.swatchStops.lastOrNull() ?: fabAccent
                                        ),
                                        borderColor = Color.White.copy(alpha = if (crystalChrome.isDark) 0.48f else 0.72f),
                                        borderWidth = 1.1.dp
                                    )
                                    .testTag("home_create_fab")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = if (createRollupOpen) "Close create menu" else "Create Word, Excel, or PowerPoint",
                                    tint = Color.White,
                                    modifier = Modifier.rotate(fabRotation)
                                )
                            }
                        },
                        bottomBar = {
                            NavigationBar(
                                containerColor = crystalChrome.dockBg,
                                tonalElevation = 0.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                                    .border(
                                        width = 0.9.dp,
                                        brush = crystalChrome.specularRim,
                                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                                    )
                                    .testTag("home_bottom_nav")
                            ) {
                                // Left: Home 🏠 (Recent & Folders)
                                NavigationBarItem(
                                    selected = state.selectedHomeTab == HomeNavTab.HOME,
                                    onClick = {
                                        createRollupOpen = false
                                        vm.selectHomeNav(HomeNavTab.HOME)
                                    },
                                    icon = {
                                        Icon(
                                            if (state.selectedHomeTab == HomeNavTab.HOME) Icons.Default.Home else Icons.Outlined.Home,
                                            contentDescription = "Home"
                                        )
                                    },
                                    label = { Text("Home") },
                                    modifier = Modifier.testTag("nav_home")
                                )
                                // Right: Tools (Settings, Templates, Utilities, RAM Window Manager)
                                NavigationBarItem(
                                    selected = state.selectedHomeTab == HomeNavTab.TOOLS,
                                    onClick = {
                                        createRollupOpen = false
                                        vm.selectHomeNav(HomeNavTab.TOOLS)
                                    },
                                    icon = {
                                        Icon(
                                            if (state.selectedHomeTab == HomeNavTab.TOOLS) Icons.Default.Build else Icons.Outlined.Build,
                                            contentDescription = "Tools and Settings"
                                        )
                                    },
                                    label = { Text("Tools") },
                                    modifier = Modifier.testTag("nav_tools")
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            AnimatedContent(
                                targetState = state.selectedHomeTab,
                                transitionSpec = {
                                    val forward = targetState == HomeNavTab.TOOLS
                                    MotionTokens.horizontalTabEnter(forward).togetherWith(MotionTokens.horizontalTabExit(forward))
                                },
                                modifier = Modifier.fillMaxSize().gpuAcceleratedLayer(),
                                label = "home_tab_transition"
                            ) { navTab ->
                                when (navTab) {
                                    HomeNavTab.HOME -> HomeScreen(
                                        state = state,
                                        onSelectSubView = { vm.selectHomeSubView(it) },
                                        onResumeActiveTab = {
                                            val targetId = state.activeTabId ?: state.openTabs.lastOrNull()?.tabId
                                            if (targetId != null) vm.selectTab(targetId)
                                        },
                                        onSelectOpenTab = { vm.selectTab(it) },
                                        onSearchChange = { vm.setSearchQuery(it) },
                                        onToggleSearchRegex = { vm.toggleSearchRegex() },
                                        onToggleSearchCase = { vm.toggleSearchMatchCase() },
                                        onOpenSearchHit = { vm.openSearchHit(it) },
                                        onTypeFilterChange = { vm.setTypeFilter(it) },
                                        onTogglePinnedOnly = { vm.togglePinnedOnly() },
                                        onSortModeChange = { vm.setSortMode(it) },
                                        onImportClick = { importLauncher.launch(arrayOf("*/*")) },
                                        onOpenFile = { vm.openFileEntry(it) },
                                        onTogglePin = { vm.togglePin(it) },
                                        onRenameFile = { e, n -> vm.renameEntry(e, n) },
                                        onDuplicateFile = { vm.duplicateFile(it) },
                                        onDeleteFile = { vm.deleteEntry(it) },
                                        onOpenFolder = { vm.openFolder(it) },
                                        onNavigateUpFolder = { vm.navigateUpFolder() },
                                        onCreateFolder = { vm.createFolder(it) },
                                        onMoveFile = { e, f -> vm.moveFile(e, f) },
                                        onExportPdfShare = { vm.exportFileEntryToPdf(it) },
                                        onSavePdfToDevice = { launchSavePdfAs(it) }
                                    )
                                    HomeNavTab.TOOLS -> ToolsScreen(
                                        state = state,
                                        onToggleTheme = { vm.toggleDarkTheme() },
                                        onSelectThemePalette = { vm.setThemePalette(it) },
                                        onToggleAutoSave = { vm.toggleAutoSave() },
                                        onSelectDefaultPaper = { vm.setDefaultPaperTheme(it) },
                                        onImportClick = { importLauncher.launch(arrayOf("*/*")) },
                                        onOpenFolders = {
                                            vm.selectHomeSubView(HomeSubView.FILES)
                                            vm.selectHomeNav(HomeNavTab.HOME)
                                        },
                                        onSelectTemplate = { tpl ->
                                            vm.createAndOpenFile(tpl.title, tpl.type, tpl.id, inCurrentFolder = false)
                                        },
                                        onSelectOpenTab = { vm.selectTab(it) },
                                        onCloseOpenTab = { vm.closeTab(it) },
                                        onCloseAllTabs = { vm.closeAllTabs() },
                                        onOpenLocalShare = { showLocalShareDialog = true },
                                        onOpenRibbonSettings = {
                                            ribbonSettingsInitialSuite = OfficeFileType.DOC
                                            showRibbonSettings = true
                                        }
                                    )
                                }
                            }

                            // Bottom-Left Quick Templates pill on Home (symmetric to bottom-right `+` FAB)
                            if (state.selectedHomeTab == HomeNavTab.HOME && !createRollupOpen) {
                                Surface(
                                    color = crystalChrome.popoverBg,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 6.dp,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 16.dp, bottom = 16.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, crystalChrome.specularRim, RoundedCornerShape(16.dp))
                                        .clickable {
                                            createRollupOpen = false
                                            showHomeTemplatesDialog = true
                                        }
                                        .testTag("home_templates_fab")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesomeMosaic,
                                            contentDescription = "Starter Templates",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Templates",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            // Glossy Translucent Roll-Up Menu hovering directly above the bottom-right `+` FAB
                            HomeCreateRollupOverlay(
                                visible = createRollupOpen,
                                onDismiss = { createRollupOpen = false },
                                onCreateDoc = { quickCreateAndOpen(OfficeFileType.DOC) },
                                onCreateSheet = { quickCreateAndOpen(OfficeFileType.SHEET) },
                                onCreateSlide = { quickCreateAndOpen(OfficeFileType.SLIDE) },
                                onImportFile = { importLauncher.launch(arrayOf("*/*")) }
                            )
                        }
                    }
                    }
                }

                // Floating hardware-accelerated progress pill while converting/saving PDFs in background
                PdfExportStatusOverlay(message = state.exportingLabel)
                }

                // Export / Share Dialog for the currently active document window
                if (showExportDialog && activeTab != null) {
                    ExportDocumentDialog(
                        type = activeTab.type,
                        title = activeTab.fileEntry.title,
                        onDismiss = { showExportDialog = false },
                        onExport = { fmt -> vm.exportActiveTab(fmt) },
                        onSavePdfAs = { launchSavePdfAs(activeTab.fileEntry) },
                        onPrintClick = { showPrintStudio = true }
                    )
                }

                // Full-screen tabbed Print Studio (Left: Print Setup | Right: Live Print Preview) for Excel, Word, PPT & PDF
                if (showPrintStudio && activeTab != null) {
                    PrintStudioDialog(
                        tab = activeTab,
                        onSavePdfToDevice = { launchSavePdfAs(activeTab.fileEntry) },
                        onDismiss = { showPrintStudio = false }
                    )
                }

                // Zero-Internet Local Wi-Fi / Hotspot P2P File Share Portal with QR Code
                if (showLocalShareDialog) {
                    LocalShareDialog(
                        repository = vm.repository,
                        onFilesChanged = { vm.refreshFiles() },
                        onDismiss = { showLocalShareDialog = false }
                    )
                }

                // Dynamic Ribbon & Workspace Settings Modal (independent Word & Excel: Essential | Pro | Custom)
                if (showRibbonSettings) {
                    RibbonSettingsModal(
                        initialSuite = ribbonSettingsInitialSuite,
                        wordConfig = state.wordRibbonConfig,
                        excelConfig = state.excelRibbonConfig,
                        onSetWordMode = { vm.setWordRibbonMode(it) },
                        onToggleWordProTool = { vm.toggleWordProTool(it) },
                        onToggleWordProBatch = { ids, en -> vm.toggleWordProToolsBatch(ids, en) },
                        onSelectAllWordPro = { vm.selectAllWordPro() },
                        onResetWordToEssential = { vm.resetWordToEssential() },
                        onSetExcelMode = { vm.setExcelRibbonMode(it) },
                        onToggleExcelProTool = { vm.toggleExcelProTool(it) },
                        onToggleExcelProBatch = { ids, en -> vm.toggleExcelProToolsBatch(ids, en) },
                        onSelectAllExcelPro = { vm.selectAllExcelPro() },
                        onResetExcelToEssential = { vm.resetExcelToEssential() },
                        onToggleExcelKeyboardBtn = { vm.toggleExcelFormulaKeyboardBtn() },
                        onDismiss = { showRibbonSettings = false }
                    )
                }

                // Starter Templates Gallery Modal opened from Home bottom-left Templates button
                if (showHomeTemplatesDialog) {
                    TemplatesGalleryDialog(
                        onDismiss = { showHomeTemplatesDialog = false },
                        onSelectTemplate = { tpl ->
                            val inFolder = state.homeSubView == HomeSubView.FILES
                            vm.createAndOpenFile(tpl.title, tpl.type, tpl.id, inCurrentFolder = inFolder)
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
