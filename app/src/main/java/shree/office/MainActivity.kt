package shree.office

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import shree.office.engine.CrashLogger
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.navigation.AppRoute
import shree.office.ui.components.HomeCreateRollupOverlay
import shree.office.ui.components.LocalShareDialog
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.PdfExportStatusOverlay
import shree.office.ui.components.RibbonSettingsModal
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.screens.HomeScreen
import shree.office.ui.screens.PdfViewerScreen
import shree.office.ui.screens.ToolsScreen
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.ShreeOfficeTheme
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.glossyPill
import shree.office.viewmodel.HomeNavTab
import shree.office.viewmodel.HomeSubView
import shree.office.viewmodel.OfficeViewModel
import shree.office.worksuite.WorkSuiteEditorHost

class MainActivity : ComponentActivity() {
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
        extractIncomingUri(intent)?.let { pendingOpenUri.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashLogger.install(applicationContext)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            pendingOpenUri.value = extractIncomingUri(intent)
        }

        setContent {
            val vm: OfficeViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            val context = LocalContext.current

            var createRollupOpen by remember { mutableStateOf(false) }
            var showLocalShareDialog by remember { mutableStateOf(false) }
            var showRibbonSettings by remember { mutableStateOf(false) }
            var pendingPdfEntry by remember { mutableStateOf<FileEntry?>(null) }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) vm.importExternalFile(uri)
            }

            val savePdfLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/pdf")
            ) { uri ->
                val target = pendingPdfEntry
                pendingPdfEntry = null
                if (uri != null && target != null) {
                    vm.saveEntryAsPdfToUri(target, uri)
                }
            }

            LaunchedEffect(pendingOpenUri.value) {
                val incoming = pendingOpenUri.value ?: return@LaunchedEffect
                pendingOpenUri.value = null
                vm.importExternalFile(incoming)
            }

            LaunchedEffect(state.statusBanner) {
                val msg = state.statusBanner ?: return@LaunchedEffect
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                vm.clearStatusBanner()
            }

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

            BackHandler(
                enabled = createRollupOpen ||
                    (!state.isViewingEditor && state.selectedHomeTab == HomeNavTab.HOME && state.homeSubView == HomeSubView.FILES && state.currentFolder.isNotEmpty())
            ) {
                if (createRollupOpen) createRollupOpen = false else vm.navigateUpFolder()
            }

            @Suppress("DEPRECATION")
            val sysUi = rememberSystemUiController()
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
                sysUi.setSystemBarsColor(color = Color.Transparent, darkIcons = !state.isDarkTheme)
            }

            ShreeOfficeTheme(
                darkTheme = state.isDarkTheme,
                palette = state.themePalette,
                glossyPolymorphic = state.glossyPolymorphic
            ) {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination
                val isEditorRoute = currentDestination?.hasRoute<AppRoute.Editor>() == true
                val isToolsRoute = currentDestination?.hasRoute<AppRoute.Tools>() == true

                DisposableEffect(navController) {
                    var wasEditor = false
                    val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
                        val nowEditor = destination.hasRoute<AppRoute.Editor>()
                        val nowTools = destination.hasRoute<AppRoute.Tools>()
                        val landedTab = if (nowTools) HomeNavTab.TOOLS else HomeNavTab.HOME
                        if (wasEditor && !nowEditor) {
                            vm.syncBackFromNavEditor(landedTab)
                        } else if (!nowEditor) {
                            vm.syncHomeTabFromNav(landedTab)
                        }
                        wasEditor = nowEditor
                    }
                    navController.addOnDestinationChangedListener(listener)
                    onDispose { navController.removeOnDestinationChangedListener(listener) }
                }

                LaunchedEffect(state.isViewingEditor, state.activeTabId, state.selectedHomeTab, state.homeSubView) {
                    val active = state.activeTab
                    CrashLogger.setBreadcrumb(
                        if (state.isViewingEditor && active != null) {
                            "Editor: ${active.fileEntry.title} (${active.type.shortBadge})"
                        } else if (state.selectedHomeTab == HomeNavTab.TOOLS) {
                            "Tools / Settings"
                        } else {
                            "Home (${state.homeSubView.name})"
                        }
                    )
                    val targetTabId = state.activeTabId
                    if (state.isViewingEditor && targetTabId != null) {
                        val currentEntry = navController.currentBackStackEntry
                        val currentEditorId = if (currentEntry?.destination?.hasRoute<AppRoute.Editor>() == true) {
                            currentEntry.toRoute<AppRoute.Editor>().tabId
                        } else null
                        if (currentEditorId != targetTabId) {
                            navController.navigate(AppRoute.Editor(targetTabId)) {
                                popUpTo<AppRoute.Editor> { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    } else {
                        val targetRoute: AppRoute = if (state.selectedHomeTab == HomeNavTab.TOOLS) AppRoute.Tools else AppRoute.Home
                        val alreadyAtTarget = when (targetRoute) {
                            AppRoute.Home -> navController.currentDestination?.hasRoute<AppRoute.Home>() == true
                            AppRoute.Tools -> navController.currentDestination?.hasRoute<AppRoute.Tools>() == true
                            is AppRoute.Editor -> false
                        }
                        if (!alreadyAtTarget) {
                            if (navController.currentDestination?.hasRoute<AppRoute.Editor>() == true) {
                                navController.popBackStack<AppRoute.Editor>(inclusive = true)
                            }
                            val nowAtTarget = when (targetRoute) {
                                AppRoute.Home -> navController.currentDestination?.hasRoute<AppRoute.Home>() == true
                                AppRoute.Tools -> navController.currentDestination?.hasRoute<AppRoute.Tools>() == true
                                is AppRoute.Editor -> false
                            }
                            if (!nowAtTarget) {
                                navController.navigate(targetRoute) {
                                    popUpTo<AppRoute.Home> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    }
                }

                val fabRotation by animateFloatAsState(
                    targetValue = if (createRollupOpen) 45f else 0f,
                    animationSpec = MotionTokens.FloatingPillSpring,
                    label = "fab_rotation"
                )
                val crystalChrome = LocalCrystalTheme.current
                val fabAccent = MaterialTheme.colorScheme.primary
                val fabInk = OfficeTokens.contrastInkOn(fabAccent)
                val showHomeChrome = !isEditorRoute && !state.isViewingEditor

                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize().crystalBackground(),
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        floatingActionButton = {
                            if (showHomeChrome) {
                                FloatingActionButton(
                                    onClick = { createRollupOpen = !createRollupOpen },
                                    containerColor = Color.Transparent,
                                    contentColor = fabInk,
                                    elevation = FloatingActionButtonDefaults.elevation(
                                        defaultElevation = 4.dp,
                                        pressedElevation = 8.dp
                                    ),
                                    modifier = Modifier
                                        .glossyPill(
                                            shape = RoundedCornerShape(16.dp),
                                            colors = listOf(
                                                fabAccent,
                                                state.themePalette.swatchStops.lastOrNull() ?: fabAccent
                                            ),
                                            borderColor = Color.White.copy(alpha = if (crystalChrome.isDark) 0.40f else 0.65f),
                                            borderWidth = 0.9.dp
                                        )
                                        .testTag("home_create_fab")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = if (createRollupOpen) "Close create menu" else "Create Document, Sheet, or Slide",
                                        tint = Color.White,
                                        modifier = Modifier.rotate(fabRotation)
                                    )
                                }
                            }
                        },
                        bottomBar = {
                            if (showHomeChrome) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    HorizontalDivider(thickness = 0.65.dp, color = crystalChrome.hairlineBorder)
                                    NavigationBar(
                                        containerColor = crystalChrome.dockBg,
                                        tonalElevation = 0.dp,
                                        modifier = Modifier.testTag("home_bottom_nav")
                                    ) {
                                        NavigationBarItem(
                                            selected = !isToolsRoute && state.selectedHomeTab == HomeNavTab.HOME,
                                            onClick = {
                                                createRollupOpen = false
                                                vm.selectHomeNav(HomeNavTab.HOME)
                                            },
                                            icon = {
                                                Icon(
                                                    if (!isToolsRoute && state.selectedHomeTab == HomeNavTab.HOME) Icons.Default.Home else Icons.Outlined.Home,
                                                    contentDescription = "Home"
                                                )
                                            },
                                            label = { Text("Home") },
                                            modifier = Modifier.testTag("nav_home")
                                        )
                                        NavigationBarItem(
                                            selected = isToolsRoute || state.selectedHomeTab == HomeNavTab.TOOLS,
                                            onClick = {
                                                createRollupOpen = false
                                                vm.selectHomeNav(HomeNavTab.TOOLS)
                                            },
                                            icon = {
                                                Icon(
                                                    if (isToolsRoute || state.selectedHomeTab == HomeNavTab.TOOLS) Icons.Default.Build else Icons.Outlined.Build,
                                                    contentDescription = "Tools and Settings"
                                                )
                                            },
                                            label = { Text("Tools") },
                                            modifier = Modifier.testTag("nav_tools")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        val contentModifier = if (showHomeChrome) {
                            Modifier.fillMaxSize().padding(innerPadding).gpuAcceleratedLayer()
                        } else {
                            Modifier.fillMaxSize().gpuAcceleratedLayer()
                        }

                        NavHost(
                            navController = navController,
                            startDestination = AppRoute.Home,
                            modifier = contentModifier,
                            enterTransition = { MotionTokens.horizontalTabEnter(true) },
                            exitTransition = { MotionTokens.horizontalTabExit(true) },
                            popEnterTransition = { MotionTokens.horizontalTabEnter(false) },
                            popExitTransition = { MotionTokens.horizontalTabExit(false) }
                        ) {
                            composable<AppRoute.Home> {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    HomeScreen(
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
                                        onSavePdfToDevice = { entry ->
                                            pendingPdfEntry = entry
                                            savePdfLauncher.launch("${entry.title}.pdf")
                                        }
                                    )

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

                            composable<AppRoute.Tools> {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    ToolsScreen(
                                        state = state,
                                        onToggleTheme = { vm.toggleDarkTheme() },
                                        onSelectThemeMode = { vm.setThemeMode(it) },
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
                                        onOpenRibbonSettings = { showRibbonSettings = true }
                                    )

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

                            composable<AppRoute.Editor>(
                                enterTransition = { MotionTokens.documentWindowEnter() },
                                exitTransition = { MotionTokens.documentWindowExit() },
                                popEnterTransition = { MotionTokens.documentWindowEnter() },
                                popExitTransition = { MotionTokens.documentWindowExit() }
                            ) {
                                val tab = state.activeTab
                                if (tab != null) {
                                    if (tab.type == OfficeFileType.PDF) {
                                        PdfViewerScreen(
                                            tab = tab,
                                            onGoHome = { vm.showDashboard() },
                                            onSharePdf = { vm.exportFileEntryToPdf(tab.fileEntry) },
                                            onSavePdfCopy = {
                                                pendingPdfEntry = tab.fileEntry
                                                savePdfLauncher.launch("${tab.fileEntry.name}.pdf")
                                            }
                                        )
                                    } else {
                                        WorkSuiteEditorHost(
                                            openTabs = state.openTabs,
                                            activeTab = tab,
                                            autoSave = state.autoSaveEnabled,
                                            isDark = state.isDarkTheme,
                                            onHomeClick = { vm.showDashboard() },
                                            onSelectTab = { vm.selectTab(it) },
                                            onCloseTab = { vm.closeTab(it) },
                                            onCreateNew = { quickCreateAndOpen(it) },
                                            onCreateFromTemplate = { type, tplId ->
                                                vm.createAndOpenFile("", type, tplId, inCurrentFolder = false)
                                            },
                                            onImportFile = { importLauncher.launch(arrayOf("*/*")) },
                                            onRenameActiveDoc = { newTitle -> vm.renameActiveTab(newTitle) },
                                            onToggleAutoSave = { vm.toggleAutoSave() },
                                            onToggleDark = { vm.toggleDarkTheme() },
                                            onUndo = { vm.undoActiveTab() },
                                            onRedo = { vm.redoActiveTab() },
                                            onSaveNow = { vm.saveActiveTab() },
                                            onShare = { vm.exportFileEntryToPdf(tab.fileEntry) },
                                            onShareFile = { vm.shareFileEntryOriginal(tab.fileEntry) },
                                            onSavePdf = {
                                                pendingPdfEntry = tab.fileEntry
                                                savePdfLauncher.launch("${tab.fileEntry.title}.pdf")
                                            },
                                            onUpdateWorkbook = { wb -> vm.updateActiveSheet { wb } },
                                            onUpdateDoc = { doc -> vm.updateActiveDoc { doc } },
                                            onUpdateSlides = { deck -> vm.updateActiveSlides { deck } }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    state.exportingLabel?.let { label ->
                        PdfExportStatusOverlay(message = label)
                    }

                    if (showLocalShareDialog) {
                        LocalShareDialog(
                            repository = vm.repository,
                            onFilesChanged = { vm.refreshFiles() },
                            onDismiss = { showLocalShareDialog = false }
                        )
                    }

                    if (showRibbonSettings) {
                        RibbonSettingsModal(
                            initialSuite = OfficeFileType.DOC,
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
                            ribbonDockPosition = state.ribbonDockPosition,
                            onSetRibbonDockPosition = { vm.setRibbonDockPosition(it) },
                            onDismiss = { showRibbonSettings = false }
                        )
                    }
                }
            }
        }
    }
}
