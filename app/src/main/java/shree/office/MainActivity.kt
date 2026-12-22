package shree.office

import android.content.Context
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
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import shree.office.engine.CrashLogger
import shree.office.engine.configureAppCheck
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.navigation.AppRoute
import shree.office.ui.components.HomeCreateRollupOverlay
import shree.office.ui.components.LocalGlassPopupsEnabled
import shree.office.ui.components.LocalHighContrastOverlayText
import shree.office.ui.components.LocalOverlayTransparencyPct
import shree.office.ui.components.LocalShareDialog
import shree.office.ui.components.LocalSpringMotionEnabled
import shree.office.ui.components.LocalTapAgainContextEnabled
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.PdfExportStatusOverlay
import shree.office.ui.components.RibbonSettingsModal
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.springPressScale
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
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        CrashLogger.install(applicationContext)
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
            var pendingDocExport by remember { mutableStateOf<PendingDocExport?>(null) }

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

            val saveDocFormatLauncher = rememberLauncherForActivityResult(
                contract = SaveDocFormatContract()
            ) { uri ->
                val req = pendingDocExport
                pendingDocExport = null
                if (uri != null && req != null) {
                    vm.saveEntryAsFormatToUri(
                        entry = req.entry,
                        format = req.format,
                        destinationUri = uri,
                        includeHeaderFooter = req.includeHeaderFooter,
                        includeComments = req.includeComments
                    )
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

            // Edge-to-edge handles light/dark system bar icon contrast natively across API 26-34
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

            CompositionLocalProvider(
                LocalSpringMotionEnabled provides state.springAnimationsEnabled,
                LocalGlassPopupsEnabled provides state.glassPopupsEnabled,
                LocalOverlayTransparencyPct provides state.overlayTransparencyPct,
                LocalHighContrastOverlayText provides state.highContrastOverlayText,
                LocalTapAgainContextEnabled provides state.tapAgainContextMenuEnabled
            ) {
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

                // Sync active tab when navigating back or switching routes via NavController
                DisposableEffect(navController) {
                    var wasEditor = false
                    val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
                        val nowEditor = destination.hasRoute<AppRoute.Editor>()
                        val landedTab = if (destination.hasRoute<AppRoute.Tools>()) {
                            HomeNavTab.TOOLS
                        } else {
                            HomeNavTab.HOME
                        }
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

                // Lightweight breadcrumb tracking decoupled from navigation route transitions
                LaunchedEffect(state.isViewingEditor, state.activeTabId, state.selectedHomeTab, state.homeSubView) {
                    val active = state.activeTab
                    CrashLogger.setBreadcrumb(
                        if (state.isViewingEditor && active != null) {
                            "Editor: ${active.fileEntry.title} (${active.type.shortBadge})"
                        } else when (state.selectedHomeTab) {
                            HomeNavTab.TOOLS -> "Tools / Settings"
                            HomeNavTab.HOME -> "Home (${state.homeSubView.name})"
                        }
                    )
                }

                // Drive NavController routes only when editor/tab/top-level destination actually changes
                LaunchedEffect(state.isViewingEditor, state.activeTabId, state.selectedHomeTab) {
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
                        val targetRoute: AppRoute = when (state.selectedHomeTab) {
                            HomeNavTab.HOME -> AppRoute.Home
                            HomeNavTab.TOOLS -> AppRoute.Tools
                        }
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
                val showHomeChrome = !isEditorRoute && !state.isViewingEditor

                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize().crystalBackground(),
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            if (showHomeChrome) {
                                // Lightweight floating crystal bottom dock pairing Home & Tools tabs with inline New action
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 460.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val homeSelected = !isToolsRoute && state.selectedHomeTab == HomeNavTab.HOME
                                        val toolsSelected = isToolsRoute || state.selectedHomeTab == HomeNavTab.TOOLS
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                                .shadow(
                                                    elevation = if (crystalChrome.isDark) 6.dp else 8.dp,
                                                    shape = RoundedCornerShape(25.dp),
                                                    ambientColor = Color.Black.copy(alpha = 0.16f),
                                                    spotColor = fabAccent.copy(alpha = 0.14f)
                                                )
                                                .clip(RoundedCornerShape(25.dp))
                                                .background(crystalChrome.popoverBg.copy(alpha = if (crystalChrome.isDark) 0.90f else 0.95f))
                                                .border(0.55.dp, crystalChrome.hairlineBorder, RoundedCornerShape(25.dp))
                                                .padding(horizontal = 3.dp, vertical = 1.dp)
                                                .testTag("home_bottom_nav"),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StudioBottomDockItem(
                                                label = "Home",
                                                selectedIcon = Icons.Default.Home,
                                                unselectedIcon = Icons.Outlined.Home,
                                                selected = homeSelected,
                                                accent = fabAccent,
                                                tag = "nav_home",
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    createRollupOpen = false
                                                    vm.selectHomeNav(HomeNavTab.HOME)
                                                }
                                            )
                                            StudioBottomDockItem(
                                                label = "Tools",
                                                selectedIcon = Icons.Default.Build,
                                                unselectedIcon = Icons.Outlined.Build,
                                                selected = toolsSelected,
                                                accent = fabAccent,
                                                tag = "nav_tools",
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    createRollupOpen = false
                                                    vm.selectHomeNav(HomeNavTab.TOOLS)
                                                }
                                            )
                                        }

                                        // Sleek Create action pill aligned on the same bottom baseline
                                        Row(
                                            modifier = Modifier
                                                .height(50.dp)
                                                .minimumInteractiveComponentSize()
                                                .springPressScale()
                                                .shadow(
                                                    elevation = 6.dp,
                                                    shape = RoundedCornerShape(25.dp),
                                                    spotColor = fabAccent.copy(alpha = 0.32f)
                                                )
                                                .glossyPill(
                                                    shape = RoundedCornerShape(25.dp),
                                                    colors = listOf(
                                                        fabAccent,
                                                        state.themePalette.swatchStops.lastOrNull() ?: fabAccent
                                                    ),
                                                    borderColor = Color.White.copy(alpha = if (crystalChrome.isDark) 0.28f else 0.55f),
                                                    borderWidth = 0.55.dp
                                                )
                                                .clickable { createRollupOpen = !createRollupOpen }
                                                .padding(horizontal = 16.dp)
                                                .testTag("home_create_fab"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = if (createRollupOpen) "Close create menu" else "Create Document, Sheet, or Slide",
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp).rotate(fabRotation)
                                            )
                                            Text(
                                                text = if (createRollupOpen) "Close" else "New",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                        }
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

                        // Map top-level routes to directional tab indices for horizontal shared-axis transitions
                        fun routeIndex(dest: androidx.navigation.NavDestination?): Int = when {
                            dest?.hasRoute<AppRoute.Tools>() == true -> 1
                            else -> 0
                        }

                        NavHost(
                            navController = navController,
                            startDestination = AppRoute.Home,
                            modifier = contentModifier,
                            enterTransition = {
                                val forward = routeIndex(targetState.destination) >= routeIndex(initialState.destination)
                                MotionTokens.horizontalTabEnter(forward)
                            },
                            exitTransition = {
                                val forward = routeIndex(targetState.destination) >= routeIndex(initialState.destination)
                                MotionTokens.horizontalTabExit(forward)
                            },
                            popEnterTransition = {
                                val forward = routeIndex(targetState.destination) >= routeIndex(initialState.destination)
                                MotionTokens.horizontalTabEnter(forward)
                            },
                            popExitTransition = {
                                val forward = routeIndex(targetState.destination) >= routeIndex(initialState.destination)
                                MotionTokens.horizontalTabExit(forward)
                            }
                        ) {
                            composable<AppRoute.Home> {
                                HomeScreen(
                                    state = state,
                                    onSelectSubView = { vm.selectHomeSubView(it) },
                                    onResumeActiveTab = {
                                        val targetId = state.activeTabId ?: state.openTabs.lastOrNull()?.tabId
                                        if (targetId != null) vm.selectTab(targetId)
                                    },
                                    onSelectOpenTab = { vm.selectTab(it) },
                                    onQuickCreate = { quickCreateAndOpen(it) },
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
                            }

                            composable<AppRoute.Tools> {
                                ToolsScreen(
                                    state = state,
                                    onSetDarkTheme = { vm.setDarkTheme(it) },
                                    onSetGlossyPolymorphic = { vm.setGlossyPolymorphic(it) },
                                    onSelectThemePalette = { vm.setThemePalette(it) },
                                    onSelectRibbonLayoutMode = { vm.setRibbonLayoutMode(it) },
                                    onSetMaxOpenTabs = { vm.setMaxOpenTabs(it) },
                                    onSelectTabSleepMode = { vm.setTabSleepMode(it) },
                                    onToggleAutoSave = { vm.toggleAutoSave() },
                                    onSetAutoSaveIntervalSec = { vm.setAutoSaveIntervalSec(it) },
                                    onSetAutoSaveOnTabSwitch = { vm.setAutoSaveOnTabSwitch(it) },
                                    onSetAiAutoNamingEnabled = { vm.setAiAutoNamingEnabled(it) },
                                    onSelectDefaultPaper = { vm.setDefaultPaperTheme(it) },
                                    onSelectTemplate = { tpl ->
                                        vm.createAndOpenFile(tpl.title, tpl.type, tpl.id, inCurrentFolder = false)
                                    },
                                    onSelectOpenTab = { vm.selectTab(it) },
                                    onCloseOpenTab = { vm.closeTab(it) },
                                    onCloseAllTabs = { vm.closeAllTabs() },
                                    onOpenLocalShare = { showLocalShareDialog = true },
                                    onOpenRibbonSettings = { showRibbonSettings = true },
                                    onSetSpringAnimations = { vm.setSpringAnimationsEnabled(it) },
                                    onSetGlassPopups = { vm.setGlassPopupsEnabled(it) },
                                    onSetOverlayTransparencyPct = { vm.setOverlayTransparencyPct(it) },
                                    onSetHighContrastOverlayText = { vm.setHighContrastOverlayText(it) },
                                    onSetTapAgainContext = { vm.setTapAgainContextMenuEnabled(it) }
                                )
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
                                                // Use title without extension so .pdf is not appended twice
                                                savePdfLauncher.launch("${tab.fileEntry.title}.pdf")
                                            },
                                            // Wire native system print dialog for active PDF document
                                            onPrintClick = {
                                                shree.office.engine.PrintEngine.printWithSystemManager(
                                                    context = context,
                                                    jobName = tab.fileEntry.title,
                                                    pdfFile = java.io.File(tab.fileEntry.path),
                                                    settings = shree.office.model.PrintSettings()
                                                )
                                            }
                                        )
                                    } else {
                                        WorkSuiteEditorHost(
                                            openTabs = state.openTabs,
                                            activeTab = tab,
                                            recentFiles = state.recentFiles,
                                            autoSave = state.autoSaveEnabled,
                                            isDark = state.isDarkTheme,
                                            excelRibbonConfig = state.excelRibbonConfig,
                                            wordRibbonConfig = state.wordRibbonConfig,
                                            ribbonDockPosition = state.ribbonDockPosition,
                                            onToggleRibbonDock = { vm.toggleRibbonDockPosition() },
                                            onHomeClick = { vm.showDashboard() },
                                            onSelectTab = { vm.selectTab(it) },
                                            onOpenFileEntry = { vm.openFileEntry(it) },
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
                                            onExportDocFormat = { fmt, incHf, incCmt ->
                                                vm.exportActiveTab(fmt, incHf, incCmt)
                                            },
                                            onSaveDocFormat = { fmt, mime, ext, incHf, incCmt ->
                                                pendingDocExport = PendingDocExport(
                                                    entry = tab.fileEntry,
                                                    format = fmt,
                                                    includeHeaderFooter = incHf,
                                                    includeComments = incCmt
                                                )
                                                saveDocFormatLauncher.launch("${tab.fileEntry.title}.$ext" to mime)
                                            },
                                            onUpdateWorkbook = { wb -> vm.updateActiveSheet { wb } },
                                            onUpdateDoc = { doc -> vm.updateActiveDoc { doc } },
                                            onUpdateSlides = { deck -> vm.updateActiveSlides { deck } },
                                            onCreateSlidesDeck = { title, deck -> vm.createAndOpenSlideDeck(title, deck) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Render quick-create roll-up menu cleanly above the floating bottom dock when in Home/Tools
                    if (showHomeChrome) {
                        HomeCreateRollupOverlay(
                            visible = createRollupOpen,
                            onDismiss = { createRollupOpen = false },
                            onCreateDoc = { quickCreateAndOpen(OfficeFileType.DOC) },
                            onCreateSheet = { quickCreateAndOpen(OfficeFileType.SHEET) },
                            onCreateSlide = { quickCreateAndOpen(OfficeFileType.SLIDE) },
                            onImportFile = { importLauncher.launch(arrayOf("*/*")) }
                        )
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
}

// Single animated pill tab inside the floating crystal bottom navigation capsule
@Composable
private fun StudioBottomDockItem(
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    selected: Boolean,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val pillBg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = if (crystal.isDark) 0.24f else 0.14f) else Color.Transparent,
        animationSpec = spring(stiffness = 500f),
        label = "dock_pill_bg"
    )
    val contentTint by animateColorAsState(
        targetValue = if (selected) accent else colors.onSurfaceVariant,
        animationSpec = spring(stiffness = 500f),
        label = "dock_pill_tint"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = MotionTokens.FloatingPillSpring,
        label = "dock_icon_scale"
    )

    Row(
        modifier = modifier
            .height(48.dp)
            .minimumInteractiveComponentSize()
            .springPressScale()
            .clip(CircleShape)
            .background(pillBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = contentTint,
            modifier = Modifier.size(18.dp).scale(iconScale)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentTint,
            maxLines = 1
        )
    }
}

private data class PendingDocExport(
    val entry: FileEntry,
    val format: String,
    val includeHeaderFooter: Boolean,
    val includeComments: Boolean
)

private class SaveDocFormatContract : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent {
        return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = input.second
            putExtra(Intent.EXTRA_TITLE, input.first)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
    }
}

