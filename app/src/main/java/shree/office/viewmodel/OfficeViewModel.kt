package shree.office.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import shree.office.data.OfficeRepository
import shree.office.data.cache.RoomCacheSyncState
import shree.office.model.*
import shree.office.officesuite.WsBottomBarSizePreset
import shree.office.officesuite.WsBottomPanelConfig
import shree.office.ui.theme.AppThemeMode
import shree.office.ui.theme.AppThemePalette
import shree.office.ui.theme.CustomDiyTheme
import java.io.File
import java.util.concurrent.ConcurrentHashMap

// Top-level bottom navigation destinations inside the Home Shell (Home, Tools)
enum class HomeNavTab(val label: String) {
    HOME("Home"),
    TOOLS("Tools")
}

// Sub-views inside the Home screen allowing seamless switching between Recent files and local File Manager
enum class HomeSubView(val label: String) {
    RECENT("Recent"),
    FILES("Folders")
}

// Sort criteria for the Recent & File Manager lists
enum class FileSortMode(val label: String) {
    DATE_DESC("Recent First"),
    NAME_ASC("Name A-Z"),
    SIZE_DESC("Largest First"),
    TYPE("By Type")
}

// Unified 3-tier Suite Profile selectable in App Settings (Essentials, Advanced, Custom)
enum class RibbonLayoutMode(val label: String, val subtitle: String) {
    ESSENTIAL("Essentials", "Clean everyday toolbar"),
    ADVANCED("Advanced", "Full desktop suite power"),
    CUSTOM("Custom", "Tailor Writer & Sheets tools");

    companion object {
        // Parses a saved suite profile safely
        fun fromId(id: String?): RibbonLayoutMode =
            entries.find { it.name.equals(id, ignoreCase = true) } ?: ESSENTIAL
    }
}

// Immutable UI state snapshot driving the entire Shree Office workspace
data class OfficeUiState(
    val isDarkTheme: Boolean = true,
    val glossyPolymorphic: Boolean = true,
    val themePalette: AppThemePalette = AppThemePalette.AURORA_MIST,
    val customDiyThemes: List<CustomDiyTheme> = emptyList(),
    val activeDiyThemeId: String? = null,
    val ribbonLayoutMode: RibbonLayoutMode = RibbonLayoutMode.ESSENTIAL,
    val ribbonDockPosition: RibbonDockPosition = RibbonDockPosition.TOP,
    val maxOpenTabs: Int = 6,
    val tabSleepMode: TabSleepMode = TabSleepMode.SMART,
    val wordRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(),
    val excelRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(),
    val autoSaveEnabled: Boolean = true,
    val autoSaveIntervalSec: Int = 1,
    val autoSaveOnTabSwitch: Boolean = true,
    val aiAutoNamingEnabled: Boolean = true,
    val showAiFloatingBubble: Boolean = true,
    val defaultPaperTheme: PaperTheme = PaperTheme.CRISP,
    val springAnimationsEnabled: Boolean = true,
    val glassPopupsEnabled: Boolean = true,
    val overlayTransparencyPct: Int = 22,
    val highContrastOverlayText: Boolean = true,
    val tapAgainContextMenuEnabled: Boolean = true,
    val excelDoubleTapToEditEnabled: Boolean = true,
    val excelDoubleTapWindowMs: Int = 500,
    val excelDelayedTapMs: Int = 2000,
    val excelScrollSliderTimeoutMs: Int = 5000,
    val selectionTintOpacityPct: Int = 7,
    val bottomBarSizePreset: WsBottomBarSizePreset = WsBottomBarSizePreset.NORMAL,
    val bottomPanelConfig: WsBottomPanelConfig = WsBottomPanelConfig(),
    val maxRecentFiles: Int = 25,
    val hiddenRecentsCount: Int = 0,
    val storageBreakdown: StorageBreakdown = StorageBreakdown(),
    val isOpeningExternal: Boolean = false,
    val externalOpenStage: String = "",
    val externalOpenFileName: String = "",
    val externalOpenFileType: OfficeFileType? = null,
    val selectedHomeTab: HomeNavTab = HomeNavTab.HOME,
    val homeSubView: HomeSubView = HomeSubView.RECENT,
    val isViewingEditor: Boolean = false,
    val openTabs: List<OpenTab> = emptyList(),
    val activeTabId: String? = null,
    val recentFiles: List<FileEntry> = emptyList(),
    val currentFolder: String = "",
    val folderEntries: List<FileEntry> = emptyList(),
    val allFolders: List<String> = listOf(""),
    val mountedTreeUris: List<String> = emptyList(),
    val deviceStorageStats: shree.office.data.DeviceStorageStats = shree.office.data.DeviceStorageStats(),
    val searchQuery: String = "",
    val searchUseRegex: Boolean = false,
    val searchMatchCase: Boolean = false,
    val globalSearchHits: List<shree.office.engine.GlobalSearchHit> = emptyList(),
    val globalSearchError: String? = null,
    val isGlobalSearching: Boolean = false,
    val typeFilter: OfficeFileType? = null, // null = All types
    val pinnedOnly: Boolean = false,
    val sortMode: FileSortMode = FileSortMode.DATE_DESC,
    val statusBanner: String? = null,
    val exportingLabel: String? = null,
    val activeRoomSync: RoomCacheSyncState = RoomCacheSyncState()
) {
    // Returns the active DIY custom theme if one is selected
    val activeDiyTheme: CustomDiyTheme?
        get() = activeDiyThemeId?.let { id -> customDiyThemes.find { it.id == id } }

    // Returns the currently active OpenTab when in editor mode
    val activeTab: OpenTab?
        get() = openTabs.find { it.tabId == activeTabId }

    // Derived 3-way theme mode for compact Settings switcher
    val appThemeMode: AppThemeMode
        get() = when {
            glossyPolymorphic -> AppThemeMode.GLOSSY
            isDarkTheme -> AppThemeMode.DARK
            else -> AppThemeMode.LIGHT
        }

    // Human-readable active surface name shown beside the Theme Surface controls
    val surfaceModeBadge: String
        get() = when {
            isDarkTheme && glossyPolymorphic -> "Dark Glass"
            !isDarkTheme && glossyPolymorphic -> "Light Glass"
            isDarkTheme -> "Dark"
            else -> "Light"
        }
}

// Central MVVM ViewModel coordinating multi-tab document sessions, debounced low-RAM persistence, undo/redo, and File Manager storage
class OfficeViewModel(application: Application) : AndroidViewModel(application) {

    val repository = OfficeRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(OfficeUiState())
    val uiState: StateFlow<OfficeUiState> = _uiState.asStateFlow()

    // Debounced per-tab save jobs to prevent disk I/O and folder rescans on every keystroke (zero-lag editing)
    private val pendingSaveJobs = ConcurrentHashMap<String, Job>()
    // Debounced background global content search job across all local files
    private var globalSearchJob: Job? = null
    // Tracks rapid typing bursts per block so undo retains whole-edit steps without heap churn
    private var lastDocEditTabId: String? = null
    private var lastDocEditKey: String? = null
    private var lastDocEditAtMs: Long = 0L

    companion object {
        // Bounded undo stack (12 deep snapshots per active tab) cuts peak RAM usage by over 50%.
        private const val MAX_HISTORY = 12
        private const val AUTOSAVE_DEBOUNCE_MS = 850L
        private const val UNDO_COALESCE_WINDOW_MS = 1200L
    }

    init {
        // Restore persisted theme, ribbon profile, tab limit, and sleep mode preferences before first frame
        val savedDark = repository.getIsDarkTheme()
        val savedGlossy = repository.getGlossyPolymorphic()
        val savedPalette = AppThemePalette.fromId(repository.getThemePaletteId())
        val savedDiyThemes = repository.getCustomDiyThemes()
        val savedActiveDiyId = repository.getActiveDiyThemeId()?.takeIf { id -> savedDiyThemes.any { it.id == id } }
        val savedLayout = RibbonLayoutMode.fromId(repository.getRibbonLayoutMode())
        val savedDockPos = repository.getRibbonDockPosition()
        val savedMaxTabs = repository.getMaxOpenTabs()
        val savedSleepMode = repository.getTabSleepMode()
        val savedWordCfg = repository.getWordRibbonConfig()
        val savedExcelCfg = repository.getExcelRibbonConfig()
        val savedAutoSave = repository.getAutoSaveEnabled()
        val savedAutoSaveInterval = repository.getAutoSaveIntervalSec()
        val savedAutoSaveOnSwitch = repository.getAutoSaveOnTabSwitch()
        val savedAiAutoNaming = repository.getAiAutoNamingEnabled()
        val savedDefaultPaper = repository.getDefaultPaperTheme()
        val savedSpringAnim = repository.getSpringAnimationsEnabled()
        val savedGlassPopups = repository.getGlassPopupsEnabled()
        val savedTransparencyPct = repository.getOverlayTransparencyPct()
        val savedHighContrastText = repository.getHighContrastOverlayText()
        val savedTapAgainCtx = repository.getTapAgainContextMenuEnabled()
        val savedDoubleTapEdit = repository.getExcelDoubleTapToEditEnabled()
        val savedDoubleTapWindow = repository.getExcelDoubleTapWindowMs()
        val savedDelayedTapMs = repository.getExcelDelayedTapMs().let { d ->
            if (savedDoubleTapEdit && d < savedDoubleTapWindow) savedDoubleTapWindow.coerceIn(500, 5000) else d
        }
        val savedScrollSliderTimeoutMs = repository.getExcelScrollSliderTimeoutMs()
        val savedSelectionTintPct = repository.getSelectionTintOpacityPct()
        val savedBottomBarSize = repository.getBottomBarSizePreset()
        val savedBottomPanelCfg = repository.getBottomPanelConfig()
        val savedMaxRecents = repository.getMaxRecentFiles()
        val savedShowAiBubble = repository.getShowAiFloatingBubble()
        _uiState.update {
            it.copy(
                isDarkTheme = savedDark,
                glossyPolymorphic = savedGlossy,
                themePalette = savedPalette,
                customDiyThemes = savedDiyThemes,
                activeDiyThemeId = savedActiveDiyId,
                ribbonLayoutMode = savedLayout,
                ribbonDockPosition = savedDockPos,
                maxOpenTabs = savedMaxTabs,
                tabSleepMode = savedSleepMode,
                wordRibbonConfig = savedWordCfg,
                excelRibbonConfig = savedExcelCfg,
                autoSaveEnabled = savedAutoSave,
                autoSaveIntervalSec = savedAutoSaveInterval,
                autoSaveOnTabSwitch = savedAutoSaveOnSwitch,
                aiAutoNamingEnabled = savedAiAutoNaming,
                showAiFloatingBubble = savedShowAiBubble,
                defaultPaperTheme = savedDefaultPaper,
                springAnimationsEnabled = savedSpringAnim,
                glassPopupsEnabled = savedGlassPopups,
                overlayTransparencyPct = savedTransparencyPct,
                highContrastOverlayText = savedHighContrastText,
                tapAgainContextMenuEnabled = savedTapAgainCtx,
                excelDoubleTapToEditEnabled = savedDoubleTapEdit,
                excelDoubleTapWindowMs = savedDoubleTapWindow,
                excelDelayedTapMs = savedDelayedTapMs,
                excelScrollSliderTimeoutMs = savedScrollSliderTimeoutMs,
                selectionTintOpacityPct = savedSelectionTintPct,
                bottomBarSizePreset = savedBottomBarSize,
                bottomPanelConfig = savedBottomPanelCfg,
                maxRecentFiles = savedMaxRecents
            )
        }

        // Seed starter templates on first launch and load initial file listings
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureStarterWorkspace()
            refreshFilesSync()
        }

        // Observe live Room DB sync timestamp and chunk count for whichever document tab is currently active
        @OptIn(ExperimentalCoroutinesApi::class)
        viewModelScope.launch {
            _uiState
                .map { it.activeTab?.fileEntry?.path }
                .distinctUntilChanged()
                .flatMapLatest { path ->
                    if (path.isNullOrBlank()) flowOf(RoomCacheSyncState())
                    else repository.observeFileSyncState(path)
                }
                .collect { syncState ->
                    _uiState.update { it.copy(activeRoomSync = syncState) }
                }
        }
    }

    // Refreshes recent files and current File Manager folder contents from disk
    fun refreshFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            refreshFilesSync()
        }
    }

    private fun refreshFilesSync() {
        val folder = _uiState.value.currentFolder
        val allFiles = repository.listAllRecentFiles()
        val hiddenPaths = repository.getHiddenRecentPaths()
        val maxRecents = repository.getMaxRecentFiles()
        val visibleRecents = allFiles.filter { it.path !in hiddenPaths }.take(maxRecents)
        val hiddenCount = allFiles.count { it.path in hiddenPaths }
        val entries = repository.listFolderContents(folder)
        val folders = repository.listAllFolders()
        val breakdown = repository.computeStorageBreakdown(allFiles)
        val mountedTrees = repository.getMountedTreeUris()
        val deviceStats = repository.getDeviceStorageStats()
        _uiState.update {
            it.copy(
                recentFiles = visibleRecents,
                hiddenRecentsCount = hiddenCount,
                maxRecentFiles = maxRecents,
                folderEntries = entries,
                allFolders = folders,
                storageBreakdown = breakdown,
                mountedTreeUris = mountedTrees,
                deviceStorageStats = deviceStats
            )
        }
    }

    // Toggles between Dark and Light polarity (preserves Glossy Polymorphic state) and persists preference
    fun toggleDarkTheme() {
        setDarkTheme(!_uiState.value.isDarkTheme)
    }

    // Explicitly sets Dark or Light polarity independently of Glossy surface state
    fun setDarkTheme(dark: Boolean) {
        repository.setIsDarkTheme(dark)
        _uiState.update { it.copy(isDarkTheme = dark) }
    }

    // Explicitly enables or disables Glossy glass surface independently of Dark/Light polarity
    fun setGlossyPolymorphic(enabled: Boolean) {
        repository.setGlossyPolymorphic(enabled)
        _uiState.update { it.copy(glossyPolymorphic = enabled) }
    }

    // Switches between clean Light, clean Dark, and custom Glossy Polymorphic themes
    fun setThemeMode(mode: AppThemeMode) {
        when (mode) {
            AppThemeMode.LIGHT -> {
                repository.setIsDarkTheme(false)
                repository.setGlossyPolymorphic(false)
                _uiState.update { it.copy(isDarkTheme = false, glossyPolymorphic = false) }
            }
            AppThemeMode.DARK -> {
                repository.setIsDarkTheme(true)
                repository.setGlossyPolymorphic(false)
                _uiState.update { it.copy(isDarkTheme = true, glossyPolymorphic = false) }
            }
            AppThemeMode.GLOSSY -> {
                repository.setGlossyPolymorphic(true)
                _uiState.update { it.copy(glossyPolymorphic = true) }
            }
        }
    }

    // Selects one of the Solid or Gradient crystal theme palettes and clears any active DIY override
    fun setThemePalette(palette: AppThemePalette) {
        repository.setThemePaletteId(palette.name)
        repository.setActiveDiyThemeId(null)
        _uiState.update { it.copy(themePalette = palette, activeDiyThemeId = null) }
    }

    // Activates a saved Custom DIY theme by ID
    fun selectDiyTheme(themeId: String) {
        val match = _uiState.value.customDiyThemes.find { it.id == themeId } ?: return
        repository.setActiveDiyThemeId(match.id)
        _uiState.update { it.copy(activeDiyThemeId = match.id) }
    }

    // Creates or updates a Custom DIY theme slot (max 6 slots) and optionally activates it
    fun saveDiyTheme(theme: CustomDiyTheme, applyImmediately: Boolean = true) {
        val current = _uiState.value.customDiyThemes
        val existingIdx = current.indexOfFirst { it.id == theme.id }
        val updated = when {
            existingIdx >= 0 -> current.mapIndexed { idx, item -> if (idx == existingIdx) theme else item }
            current.size < 6 -> current + theme
            else -> current.dropLast(1) + theme
        }
        repository.saveCustomDiyThemes(updated)
        val nextActiveId = if (applyImmediately) theme.id else _uiState.value.activeDiyThemeId
        if (applyImmediately) repository.setActiveDiyThemeId(theme.id)
        _uiState.update {
            it.copy(
                customDiyThemes = updated,
                activeDiyThemeId = nextActiveId,
                statusBanner = "Saved DIY theme: ${theme.name}"
            )
        }
    }

    // Deletes a Custom DIY theme slot and falls back cleanly if it was active
    fun deleteDiyTheme(themeId: String) {
        val updated = _uiState.value.customDiyThemes.filterNot { it.id == themeId }
        val wasActive = _uiState.value.activeDiyThemeId == themeId
        val nextActive = if (wasActive) null else _uiState.value.activeDiyThemeId
        repository.saveCustomDiyThemes(updated)
        if (wasActive) repository.setActiveDiyThemeId(null)
        _uiState.update {
            it.copy(
                customDiyThemes = updated,
                activeDiyThemeId = nextActive,
                statusBanner = "Removed DIY theme"
            )
        }
    }

    // Switches unified Suite Profile across Essentials, Advanced, and Custom modes
    fun setRibbonLayoutMode(mode: RibbonLayoutMode) {
        repository.setRibbonLayoutMode(mode.name)
        val mapped = when (mode) {
            RibbonLayoutMode.ESSENTIAL -> WorkspaceRibbonMode.ESSENTIAL
            RibbonLayoutMode.ADVANCED -> WorkspaceRibbonMode.PRO
            RibbonLayoutMode.CUSTOM -> WorkspaceRibbonMode.CUSTOM
        }
        val nextWord = _uiState.value.wordRibbonConfig.withMode(mapped)
        val nextExcel = _uiState.value.excelRibbonConfig.withMode(mapped)
        repository.setWordRibbonConfig(nextWord)
        repository.setExcelRibbonConfig(nextExcel)
        _uiState.update {
            it.copy(ribbonLayoutMode = mode, wordRibbonConfig = nextWord, excelRibbonConfig = nextExcel)
        }
    }

    // Updates max open tabs count (2..12) and trims oldest inactive tabs if currently above the limit
    fun setMaxOpenTabs(count: Int) {
        val clamped = count.coerceIn(2, 12)
        repository.setMaxOpenTabs(clamped)
        val evicted = mutableListOf<OpenTab>()
        _uiState.update { state ->
            var list = state.openTabs
            while (list.size > clamped) {
                val victim = list.filter { it.tabId != state.activeTabId }.minByOrNull { it.lastAccessedAt }
                    ?: break
                evicted.add(victim)
                list = list.filterNot { it.tabId == victim.tabId }
            }
            state.copy(
                maxOpenTabs = clamped,
                openTabs = list,
                statusBanner = if (evicted.isNotEmpty()) "Trimmed ${evicted.size} oldest tab(s) for $clamped-tab limit" else state.statusBanner
            )
        }
        if (evicted.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                evicted.forEach { tab ->
                    pendingSaveJobs.remove(tab.tabId)?.cancel()
                    persistTabSync(tab)
                }
            }
        }
    }

    // Updates background Tab Sleep mode and immediately applies hibernation rules
    fun setTabSleepMode(mode: TabSleepMode) {
        repository.setTabSleepMode(mode)
        _uiState.update { it.copy(tabSleepMode = mode) }
        enforceSleepPolicyAsync()
    }

    // Applies background tab sleep rules on a worker thread after flushing dirty tabs
    private fun enforceSleepPolicyAsync() {
        val snap = _uiState.value
        val activeId = snap.activeTabId
        val mode = snap.tabSleepMode
        val keepAwakeCount = when (mode) {
            TabSleepMode.OFF -> Int.MAX_VALUE
            TabSleepMode.SMART -> 2
            TabSleepMode.LOW_RAM -> 1
        }
        val awakeIds = snap.openTabs
            .sortedByDescending { if (it.tabId == activeId) Long.MAX_VALUE else it.lastAccessedAt }
            .take(keepAwakeCount)
            .map { it.tabId }
            .toSet()

        val dirtyTabs = snap.openTabs.filter { it.tabId !in awakeIds && it.isDirty }
        val dirtyIds = dirtyTabs.map { it.tabId }.toSet()

        // Immediately put clean background tabs to sleep; delay dirty tab eviction until IO flush completes
        _uiState.update { state ->
            val updated = state.openTabs.map { tab ->
                when {
                    mode == TabSleepMode.OFF || tab.tabId in awakeIds ->
                        if (tab.isSleeping) tab.copy(isSleeping = false) else tab
                    tab.tabId in dirtyIds -> tab
                    else -> tab.copy(
                        isSleeping = true,
                        isDirty = false,
                        undoStack = emptyList(),
                        redoStack = emptyList(),
                        docDocument = if (mode == TabSleepMode.LOW_RAM) null else tab.docDocument,
                        sheetWorkbook = if (mode == TabSleepMode.LOW_RAM) null else tab.sheetWorkbook,
                        slideDeck = if (mode == TabSleepMode.LOW_RAM) null else tab.slideDeck
                    )
                }
            }
            state.copy(openTabs = updated)
        }

        if (dirtyTabs.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                val flushedIds = mutableSetOf<String>()
                dirtyTabs.forEach { tab ->
                    pendingSaveJobs.remove(tab.tabId)?.cancel()
                    persistTabSync(tab)
                    flushedIds.add(tab.tabId)
                }
                if (flushedIds.isNotEmpty()) {
                    _uiState.update { state ->
                        val updated = state.openTabs.map { tab ->
                            val stillActiveOrAwake = state.tabSleepMode == TabSleepMode.OFF ||
                                tab.tabId == state.activeTabId ||
                                tab.tabId in awakeIds
                            if (!stillActiveOrAwake && tab.tabId in flushedIds && !tab.isSleeping) {
                                val dropPayload = state.tabSleepMode == TabSleepMode.LOW_RAM
                                tab.copy(
                                    isSleeping = true,
                                    isDirty = false,
                                    undoStack = emptyList(),
                                    redoStack = emptyList(),
                                    docDocument = if (dropPayload) null else tab.docDocument,
                                    sheetWorkbook = if (dropPayload) null else tab.sheetWorkbook,
                                    slideDeck = if (dropPayload) null else tab.slideDeck
                                )
                            } else tab
                        }
                        state.copy(openTabs = updated)
                    }
                }
            }
        }
    }

    // Switches Hybrid Ribbon dock position between TOP (Desktop OfficeSuite) and BOTTOM (Thumb Zone)
    fun setRibbonDockPosition(position: RibbonDockPosition) {
        repository.setRibbonDockPosition(position)
        _uiState.update { it.copy(ribbonDockPosition = position) }
    }

    fun toggleRibbonDockPosition() {
        setRibbonDockPosition(_uiState.value.ribbonDockPosition.toggled())
    }

    // Persists floating AI shortcut bubble visibility across Sheets, Writer, and Slides
    fun setShowAiFloatingBubble(enabled: Boolean) {
        repository.setShowAiFloatingBubble(enabled)
        _uiState.update { it.copy(showAiFloatingBubble = enabled) }
    }

    fun toggleAiFloatingBubble() {
        setShowAiFloatingBubble(!_uiState.value.showAiFloatingBubble)
    }

    // Independent Word Ribbon & Workspace Mode mutations (real-time + persisted)
    fun setWordRibbonMode(mode: WorkspaceRibbonMode) {
        val next = _uiState.value.wordRibbonConfig.withMode(mode)
        repository.setWordRibbonConfig(next)
        _uiState.update { it.copy(wordRibbonConfig = next) }
    }

    fun toggleWordProTool(toolId: String) {
        val next = _uiState.value.wordRibbonConfig.withToggledProTool(toolId)
        repository.setWordRibbonConfig(next)
        _uiState.update { it.copy(wordRibbonConfig = next) }
    }

    fun toggleWordProToolsBatch(toolIds: Collection<String>, enable: Boolean) {
        val next = _uiState.value.wordRibbonConfig.withProToolsBatch(toolIds, enable)
        repository.setWordRibbonConfig(next)
        _uiState.update { it.copy(wordRibbonConfig = next) }
    }

    fun selectAllWordPro() {
        val next = _uiState.value.wordRibbonConfig.withAllProSelected(RibbonRegistry.WORD_TREE)
        repository.setWordRibbonConfig(next)
        _uiState.update { it.copy(wordRibbonConfig = next) }
    }

    fun resetWordToEssential() {
        val next = _uiState.value.wordRibbonConfig.resetToEssential()
        repository.setWordRibbonConfig(next)
        _uiState.update { it.copy(wordRibbonConfig = next) }
    }

    // Independent Excel Ribbon & Workspace Mode mutations (real-time + persisted)
    fun setExcelRibbonMode(mode: WorkspaceRibbonMode) {
        val next = _uiState.value.excelRibbonConfig.withMode(mode)
        repository.setExcelRibbonConfig(next)
        _uiState.update { it.copy(excelRibbonConfig = next) }
    }

    fun toggleExcelProTool(toolId: String) {
        val next = _uiState.value.excelRibbonConfig.withToggledProTool(toolId)
        repository.setExcelRibbonConfig(next)
        _uiState.update { it.copy(excelRibbonConfig = next) }
    }

    fun toggleExcelProToolsBatch(toolIds: Collection<String>, enable: Boolean) {
        val next = _uiState.value.excelRibbonConfig.withProToolsBatch(toolIds, enable)
        repository.setExcelRibbonConfig(next)
        _uiState.update { it.copy(excelRibbonConfig = next) }
    }

    fun selectAllExcelPro() {
        val next = _uiState.value.excelRibbonConfig.withAllProSelected(RibbonRegistry.EXCEL_TREE)
        repository.setExcelRibbonConfig(next)
        _uiState.update { it.copy(excelRibbonConfig = next) }
    }

    fun resetExcelToEssential() {
        val next = _uiState.value.excelRibbonConfig.resetToEssential()
        repository.setExcelRibbonConfig(next)
        _uiState.update { it.copy(excelRibbonConfig = next) }
    }

    fun toggleExcelFormulaKeyboardBtn() {
        val cur = _uiState.value.excelRibbonConfig
        val next = cur.copy(showFormulaKeyboardBtn = !cur.showFormulaKeyboardBtn)
        repository.setExcelRibbonConfig(next)
        _uiState.update { it.copy(excelRibbonConfig = next) }
    }

    // Toggles smart debounced background auto-save and persists preference
    fun toggleAutoSave() {
        val next = !_uiState.value.autoSaveEnabled
        repository.setAutoSaveEnabled(next)
        _uiState.update { it.copy(autoSaveEnabled = next) }
    }

    // Sets custom background auto-save cadence (1=Instant, 5s, 15s, 30s)
    fun setAutoSaveIntervalSec(seconds: Int) {
        val safe = if (seconds in listOf(1, 5, 15, 30)) seconds else 1
        repository.setAutoSaveIntervalSec(safe)
        _uiState.update { it.copy(autoSaveIntervalSec = safe) }
    }

    // Toggles automatic flush when switching between tabs or leaving the editor
    fun setAutoSaveOnTabSwitch(enabled: Boolean) {
        repository.setAutoSaveOnTabSwitch(enabled)
        _uiState.update { it.copy(autoSaveOnTabSwitch = enabled) }
    }

    // Toggles AI-assisted automatic naming when saving untitled new files
    fun setAiAutoNamingEnabled(enabled: Boolean) {
        repository.setAiAutoNamingEnabled(enabled)
        _uiState.update { it.copy(aiAutoNamingEnabled = enabled) }
    }

    // Sets the preferred default paper theme applied to newly created Word documents and persists preference
    fun setDefaultPaperTheme(theme: PaperTheme) {
        repository.setDefaultPaperTheme(theme)
        _uiState.update { it.copy(defaultPaperTheme = theme) }
    }

    // Toggles 0.95->1.0 spring micro-animations across controls (zero haptics)
    fun setSpringAnimationsEnabled(enabled: Boolean) {
        repository.setSpringAnimationsEnabled(enabled)
        _uiState.update { it.copy(springAnimationsEnabled = enabled) }
    }

    // Toggles translucent crystal frosted glass styling across rounded popups
    fun setGlassPopupsEnabled(enabled: Boolean) {
        repository.setGlassPopupsEnabled(enabled)
        _uiState.update { it.copy(glassPopupsEnabled = enabled) }
    }

    // Sets overlay background transparency (10%..90%) so underlying workspace stays visible
    fun setOverlayTransparencyPct(pct: Int) {
        val clamped = pct.coerceIn(10, 90)
        repository.setOverlayTransparencyPct(clamped)
        _uiState.update { it.copy(overlayTransparencyPct = clamped) }
    }

    // Toggles adaptive high-contrast text halo + ink boost over transparent floating overlays
    fun setHighContrastOverlayText(enabled: Boolean) {
        repository.setHighContrastOverlayText(enabled)
        _uiState.update { it.copy(highContrastOverlayText = enabled) }
    }

    // Toggles tap-again quick contextual bubble on already-selected spreadsheet cells
    fun setTapAgainContextMenuEnabled(enabled: Boolean) {
        repository.setTapAgainContextMenuEnabled(enabled)
        _uiState.update { it.copy(tapAgainContextMenuEnabled = enabled) }
    }

    // Toggles double-tap to start inline cell editing in Excel/Sheets (keeps delayed-tap non-overlapping)
    fun setExcelDoubleTapToEditEnabled(enabled: Boolean) {
        repository.setExcelDoubleTapToEditEnabled(enabled)
        _uiState.update { st ->
            val safeDelayed = if (enabled && st.excelDelayedTapMs < st.excelDoubleTapWindowMs) {
                st.excelDoubleTapWindowMs.coerceIn(500, 5000)
            } else st.excelDelayedTapMs
            if (safeDelayed != st.excelDelayedTapMs) repository.setExcelDelayedTapMs(safeDelayed)
            st.copy(excelDoubleTapToEditEnabled = enabled, excelDelayedTapMs = safeDelayed)
        }
    }

    // Sets double-tap recognition timeout window (100..1000ms) and ensures delayed-tap starts at or after it
    fun setExcelDoubleTapWindowMs(ms: Int) {
        val safe = ms.coerceIn(100, 1000)
        repository.setExcelDoubleTapWindowMs(safe)
        _uiState.update { st ->
            val safeDelayed = if (st.excelDoubleTapToEditEnabled && st.excelDelayedTapMs < safe) {
                safe.coerceIn(500, 5000)
            } else st.excelDelayedTapMs
            if (safeDelayed != st.excelDelayedTapMs) repository.setExcelDelayedTapMs(safeDelayed)
            st.copy(excelDoubleTapWindowMs = safe, excelDelayedTapMs = safeDelayed)
        }
    }

    // Sets delayed-tap window (500..5000ms) on the unified non-overlapping tap timeline
    fun setExcelDelayedTapMs(ms: Int) {
        val st = _uiState.value
        val minBound = if (st.excelDoubleTapToEditEnabled) st.excelDoubleTapWindowMs.coerceAtLeast(500) else 500
        val safe = ms.coerceIn(minBound, 5000)
        repository.setExcelDelayedTapMs(safe)
        _uiState.update { it.copy(excelDelayedTapMs = safe) }
    }

    // Sets Excel/Sheets floating fast-scroll slider auto-hide timeout (0 = Off, 1000..10000ms, default 5000ms)
    fun setExcelScrollSliderTimeoutMs(ms: Int) {
        val safe = if (ms <= 0) 0 else ms.coerceIn(1000, 10000)
        repository.setExcelScrollSliderTimeoutMs(safe)
        _uiState.update { it.copy(excelScrollSliderTimeoutMs = safe) }
    }

    // Sets Sheets row/column/range selection tint opacity percentage (1%..30%, default 7%)
    fun setSelectionTintOpacityPct(pct: Int) {
        val clamped = pct.coerceIn(1, 30)
        repository.setSelectionTintOpacityPct(clamped)
        _uiState.update { it.copy(selectionTintOpacityPct = clamped) }
    }

    // Sets bottom panel height preset (Tiny .. Larger) across editor chrome bars
    fun setBottomBarSizePreset(preset: WsBottomBarSizePreset) {
        repository.setBottomBarSizePreset(preset)
        _uiState.update { it.copy(bottomBarSizePreset = preset) }
    }

    // Updates optional bottom panel button visibility while core tabs/Esc/Tab/Keyboard stay always enabled
    fun updateBottomPanelConfig(transform: (WsBottomPanelConfig) -> WsBottomPanelConfig) {
        val next = transform(_uiState.value.bottomPanelConfig)
        repository.setBottomPanelConfig(next)
        _uiState.update { it.copy(bottomPanelConfig = next) }
    }

    // Removes a file from the Home Recents feed without deleting the underlying document from disk
    fun removeFromRecents(entry: FileEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.hideFromRecents(entry.path)
            refreshFilesSync()
            _uiState.update { it.copy(statusBanner = "Removed ${entry.title} from Recents (file kept in Folders)") }
        }
    }

    // Clears all items from Home Recents; optionally permanently deletes all workspace files from storage
    fun clearAllRecents(deleteFromStorage: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            if (deleteFromStorage) {
                _uiState.value.openTabs.forEach { tab ->
                    pendingSaveJobs.remove(tab.tabId)?.cancel()
                }
                _uiState.update {
                    it.copy(
                        openTabs = emptyList(),
                        activeTabId = null,
                        isViewingEditor = false
                    )
                }
                val deletedCount = repository.deleteAllWorkspaceFiles()
                refreshFilesSync()
                _uiState.update {
                    it.copy(statusBanner = "Deleted $deletedCount file(s) permanently from storage")
                }
            } else {
                val allPaths = repository.listAllRecentFiles().map { it.path }
                repository.clearAllRecents(allPaths)
                refreshFilesSync()
                _uiState.update { it.copy(statusBanner = "Cleared Recent list (files kept safely in Folders)") }
            }
        }
    }

    // Restores hidden files back into the Home Recents feed
    fun restoreAllRecents() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.restoreAllRecents()
            refreshFilesSync()
            _uiState.update { it.copy(statusBanner = "Restored files to Recents") }
        }
    }

    // Updates max recent files displayed on Home Recents (5, 10, 15, 25, 50)
    fun setMaxRecentFiles(limit: Int) {
        repository.setMaxRecentFiles(limit)
        viewModelScope.launch(Dispatchers.IO) {
            refreshFilesSync()
        }
    }

    // Refreshes overall workspace & cache disk usage breakdown
    fun refreshStorageBreakdown() {
        viewModelScope.launch(Dispatchers.IO) {
            val all = repository.listAllRecentFiles()
            val breakdown = repository.computeStorageBreakdown(all)
            _uiState.update { it.copy(storageBreakdown = breakdown) }
        }
    }

    // Clears mmap binary snapshots, Room parse cache, and temporary export/media caches
    fun clearAllCaches() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = repository.clearAllCaches()
            val all = repository.listAllRecentFiles()
            val breakdown = repository.computeStorageBreakdown(all)
            val label = when {
                freed < 1024L -> "$freed B"
                freed < 1024L * 1024L -> "${freed / 1024L} KB"
                else -> String.format(java.util.Locale.US, "%.1f MB", freed / (1024f * 1024f))
            }
            _uiState.update {
                it.copy(
                    storageBreakdown = breakdown,
                    statusBanner = "Cleared app cache ($label freed)"
                )
            }
        }
    }

    // Switches the active bottom Home navigation tab (Home or Tools) and returns to the Home shell
    fun selectHomeNav(tab: HomeNavTab) {
        if (_uiState.value.autoSaveOnTabSwitch) flushActiveTabSave()
        _uiState.update { it.copy(selectedHomeTab = tab, isViewingEditor = false) }
    }

    // Switches between Recent files and Hierarchical Folders inside the Home tab
    fun selectHomeSubView(view: HomeSubView) {
        _uiState.update { it.copy(homeSubView = view) }
    }

    // Returns from an open editor to the Home dashboard while keeping all open document windows alive
    fun showDashboard() {
        flushActiveTabSave()
        _uiState.update { it.copy(isViewingEditor = false) }
        refreshFiles()
    }

    // Called when Navigation Compose pops back from Editor -> Home/Tools via system Back
    fun syncBackFromNavEditor(landedTab: HomeNavTab) {
        if (_uiState.value.isViewingEditor) {
            flushActiveTabSave()
            _uiState.update { it.copy(isViewingEditor = false, selectedHomeTab = landedTab) }
            refreshFiles()
        }
    }

    // Called when Navigation Compose pops back between Tools <-> Home via system Back
    fun syncHomeTabFromNav(landedTab: HomeNavTab) {
        if (!_uiState.value.isViewingEditor && _uiState.value.selectedHomeTab != landedTab) {
            _uiState.update { it.copy(selectedHomeTab = landedTab) }
        }
    }

    // Updates search text and triggers lightning-fast debounced global search across all local Docs, Sheets & Slides
    fun setSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
        triggerGlobalSearch()
    }

    // Toggles Regex (.*) mode for global file search
    fun toggleSearchRegex() {
        _uiState.update { it.copy(searchUseRegex = !it.searchUseRegex) }
        triggerGlobalSearch()
    }

    // Toggles Case-Sensitive (Aa) mode for global file search
    fun toggleSearchMatchCase() {
        _uiState.update { it.copy(searchMatchCase = !it.searchMatchCase) }
        triggerGlobalSearch()
    }

    private fun triggerGlobalSearch() {
        globalSearchJob?.cancel()
        val snap = _uiState.value
        val q = snap.searchQuery.trim()
        if (q.isEmpty()) {
            _uiState.update { it.copy(globalSearchHits = emptyList(), globalSearchError = null, isGlobalSearching = false) }
            return
        }
        _uiState.update { it.copy(isGlobalSearching = true) }
        globalSearchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(110L)
            val opts = shree.office.engine.SearchOptions(
                query = q,
                useRegex = snap.searchUseRegex,
                matchCase = snap.searchMatchCase
            )
            val (hits, err) = repository.searchAllLocalFiles(opts, _uiState.value.openTabs)
            _uiState.update {
                it.copy(
                    globalSearchHits = hits,
                    globalSearchError = err,
                    isGlobalSearching = false
                )
            }
        }
    }

    // Filters Home recent list by suite type (null = All)
    fun setTypeFilter(type: OfficeFileType?) {
        _uiState.update { it.copy(typeFilter = type, pinnedOnly = false) }
    }

    // Filters Home recent list to pinned/starred files only
    fun togglePinnedOnly() {
        _uiState.update { it.copy(pinnedOnly = !it.pinnedOnly, typeFilter = null) }
    }

    // Changes sorting order for file lists
    fun setSortMode(mode: FileSortMode) {
        _uiState.update { it.copy(sortMode = mode) }
    }

    // Clears transient status toast/banner message
    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    // ========================================================================
    // FILE MANAGER OPERATIONS
    // ========================================================================

    // Navigates into a relative folder path inside File Manager
    fun openFolder(relativeFolder: String) {
        _uiState.update { it.copy(currentFolder = relativeFolder.trim('/')) }
        refreshFiles()
    }

    // Navigates one level up in the File Manager directory hierarchy
    fun navigateUpFolder() {
        val cur = _uiState.value.currentFolder
        if (cur.isEmpty()) return
        val parent = cur.substringBeforeLast('/', "")
        openFolder(parent)
    }

    // Creates a new subfolder in the active File Manager directory
    fun createFolder(name: String) {
        createFolderIn(_uiState.value.currentFolder, name)
    }

    // Creates a new subfolder inside an explicit parent folder (used by Save As folder picker too)
    fun createFolderIn(parentFolder: String, name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repository.createFolder(parentFolder, name)
            refreshFilesSync()
            _uiState.update { it.copy(statusBanner = if (ok) "Folder created" else "Folder already exists") }
        }
    }

    // Persists a newly granted SAF system/SD folder tree URI for browsing inside File Manager
    fun addMountedTreeUri(uriString: String) {
        repository.addMountedTreeUri(uriString)
        _uiState.update { it.copy(mountedTreeUris = repository.getMountedTreeUris(), statusBanner = "System folder added") }
    }

    // Removes a mounted SAF system folder shortcut from File Manager
    fun removeMountedTreeUri(uriString: String) {
        repository.removeMountedTreeUri(uriString)
        _uiState.update { it.copy(mountedTreeUris = repository.getMountedTreeUris(), statusBanner = "Removed folder shortcut") }
    }

    // Creates a new Word, Excel, or PowerPoint file and opens it immediately as an active window
    fun createAndOpenFile(
        title: String,
        type: OfficeFileType,
        templateId: String = "",
        inCurrentFolder: Boolean = false
    ) {
        val paperPref = _uiState.value.defaultPaperTheme
        viewModelScope.launch(Dispatchers.IO) {
            val targetFolder = if (inCurrentFolder) _uiState.value.currentFolder else ""
            val entry = repository.createFile(title, type, templateId, targetFolder)
            // Apply user's default paper theme preference for newly created blank Docs
            if (type == OfficeFileType.DOC && paperPref != PaperTheme.CRISP) {
                val f = File(entry.path)
                val doc = repository.loadDoc(f)
                repository.saveDoc(f, doc.copy(pageSetup = doc.pageSetup.copy(paperTheme = paperPref)))
            }
            refreshFilesSync()
            openFileEntry(entry)
        }
    }

    // Saves a Word-to-Slides Auto-Deck presentation and immediately opens it as a new active window
    fun createAndOpenSlideDeck(title: String, deck: SlideDeck) {
        viewModelScope.launch(Dispatchers.IO) {
            val entry = repository.createCustomSlideDeckFile(title, deck)
            refreshFilesSync()
            openFileEntry(entry)
            _uiState.update { it.copy(statusBanner = "Created ${entry.title} (${deck.slides.size} slides)") }
        }
    }

    // Creates a populated Writer document directly from AI-generated content and opens it immediately
    fun createDocumentFromText(title: String, body: String) {
        val paperPref = _uiState.value.defaultPaperTheme
        viewModelScope.launch(Dispatchers.IO) {
            val cleanTitle = title.trim().ifBlank { "AI Draft" }.take(40)
            val entry = repository.createFile(cleanTitle, OfficeFileType.DOC, "doc_blank", "")
            val f = File(entry.path)
            val paragraphs = body.split(Regex("""\n{2,}"""))
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf(body.trim()) }
            val blocks = buildList {
                add(DocBlock(type = DocBlockType.TITLE, text = cleanTitle))
                paragraphs.forEach { para ->
                    add(DocBlock(type = DocBlockType.PARAGRAPH, text = para))
                }
            }
            val doc = DocDocument(
                blocks = blocks,
                pageSetup = PageSetup(paperTheme = paperPref)
            )
            repository.saveDoc(f, doc)
            refreshFilesSync()
            openFileEntry(entry)
            _uiState.update { it.copy(statusBanner = "Draft opened in Writer") }
        }
    }

    // Marks an incoming Open With transition active immediately so cold start avoids Home flash
    fun beginExternalOpen() {
        _uiState.update {
            it.copy(
                isOpeningExternal = true,
                externalOpenStage = "Reading file…",
                externalOpenFileName = "",
                externalOpenFileType = null
            )
        }
    }

    // Imports an external file (.pdf, .docx, .xlsx, .pptx, .csv, .txt) via SAF URI or system Open With intent and opens it immediately
    fun importExternalFile(uri: Uri) {
        handleIncomingIntentUri(uri)
    }

    // Handles an incoming ACTION_VIEW / ACTION_EDIT URI from Android Files, WhatsApp, Gmail, or Downloads cleanly without Home flicker
    fun handleIncomingIntentUri(uri: Uri) {
        _uiState.update {
            it.copy(
                isOpeningExternal = true,
                externalOpenStage = "Reading file…",
                externalOpenFileName = "",
                externalOpenFileType = null
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            // Frame-1 title & suite-badge hint so the Crystal loading card feels instant and grounded
            val (hintName, hintType) = runCatching { repository.queryDisplayNameHint(uri) }.getOrDefault("" to null)
            if (hintName.isNotBlank() || hintType != null) {
                _uiState.update {
                    it.copy(
                        externalOpenFileName = hintName,
                        externalOpenFileType = hintType,
                        externalOpenStage = "Importing file…"
                    )
                }
            }
            val imported = try {
                repository.importFromUri(uri, _uiState.value.currentFolder)
            } catch (ce: CancellationException) {
                _uiState.update {
                    it.copy(
                        isOpeningExternal = false,
                        externalOpenStage = "",
                        externalOpenFileName = "",
                        externalOpenFileType = null
                    )
                }
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isOpeningExternal = false,
                        externalOpenStage = "",
                        externalOpenFileName = "",
                        externalOpenFileType = null,
                        statusBanner = "Open failed: ${e.message ?: "Unsupported file"}"
                    )
                }
                return@launch
            }
            if (imported != null) {
                _uiState.update {
                    it.copy(
                        externalOpenFileName = imported.title,
                        externalOpenFileType = imported.type,
                        externalOpenStage = "Preparing workspace…"
                    )
                }
                repository.unhideFromRecents(imported.path)
                val opened = openFileEntrySync(imported)
                _uiState.update {
                    it.copy(
                        externalOpenStage = "Opening editor…"
                    )
                }
                _uiState.update {
                    it.copy(
                        isOpeningExternal = false,
                        externalOpenStage = "",
                        externalOpenFileName = "",
                        externalOpenFileType = null,
                        statusBanner = if (opened) "Opened ${imported.title}" else "Could not open ${imported.title}"
                    )
                }
                // Refresh Recents/storage stats in the background so it never competes with editor first-frame boot
                viewModelScope.launch(Dispatchers.IO) { refreshFilesSync() }
            } else {
                _uiState.update {
                    it.copy(
                        isOpeningExternal = false,
                        externalOpenStage = "",
                        externalOpenFileName = "",
                        externalOpenFileType = null,
                        statusBanner = "Could not open selected file"
                    )
                }
            }
        }
    }

    // Pins or unpins a file in Recents
    fun togglePin(entry: FileEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.togglePin(entry.path)
            refreshFilesSync()
        }
    }

    // Renames a file or folder and updates any open window referencing it
    fun renameEntry(entry: FileEntry, newTitle: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val matchingTabs = cancelPendingSavesForPath(entry.path)
            matchingTabs.forEach { tab -> if (tab.isDirty) persistTabSync(tab) }
            val renamed = repository.renameEntry(entry.path, newTitle)
            if (renamed != null) {
                _uiState.update { state ->
                    val oldPrefix = entry.path + File.separator
                    // Recompute both disk path and display relativeFolder when an ancestor folder is renamed
                    state.copy(
                        openTabs = state.openTabs.map { tab ->
                            when {
                                tab.fileEntry.path == entry.path -> tab.copy(fileEntry = renamed, isDirty = false)
                                entry.isFolder && tab.fileEntry.path.startsWith(oldPrefix) -> {
                                    val updatedPath = renamed.path + File.separator + tab.fileEntry.path.removePrefix(oldPrefix)
                                    val updatedSubDir = File(updatedPath).parentFile
                                    val oldFolderBase = entry.relativeFolder.trim('/').let { if (it == "My Files" || it.isEmpty()) entry.name else "$it/${entry.name}" }
                                    val newFolderBase = renamed.relativeFolder.trim('/').let { if (it == "My Files" || it.isEmpty()) renamed.name else "$it/${renamed.name}" }
                                    val relAfter = tab.fileEntry.relativeFolder.removePrefix(oldFolderBase).trimStart('/')
                                    val updatedRel = if (relAfter.isEmpty()) newFolderBase else "$newFolderBase/$relAfter"
                                    tab.copy(fileEntry = tab.fileEntry.copy(path = updatedPath, relativeFolder = updatedRel.ifEmpty { updatedSubDir?.name ?: "My Files" }))
                                }
                                else -> tab
                            }
                        },
                        statusBanner = "Renamed to ${renamed.title}"
                    )
                }
                refreshFilesSync()
            }
        }
    }

    // Duplicates a file inside its folder
    fun duplicateFile(entry: FileEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            val copy = repository.duplicateFile(entry.path)
            refreshFilesSync()
            if (copy != null) {
                _uiState.update { it.copy(statusBanner = "Duplicated as ${copy.title}") }
            }
        }
    }

    // Moves a file into another folder
    fun moveFile(entry: FileEntry, targetFolder: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val matchingTabs = cancelPendingSavesForPath(entry.path)
            matchingTabs.forEach { tab -> if (tab.isDirty) persistTabSync(tab) }
            if (repository.moveFile(entry.path, targetFolder)) {
                closeTabsForPath(entry.path)
                refreshFilesSync()
                _uiState.update { it.copy(statusBanner = "Moved to ${targetFolder.ifEmpty { "My Files" }}") }
            }
        }
    }

    // Deletes a file or folder and closes any open windows referencing it
    fun deleteEntry(entry: FileEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            cancelPendingSavesForPath(entry.path)
            if (repository.deleteEntry(entry.path)) {
                closeTabsForPath(entry.path)
                refreshFilesSync()
                _uiState.update { it.copy(statusBanner = "Deleted ${entry.title}") }
            }
        }
    }

    // ========================================================================
    // MULTI-WINDOW DOCUMENT WORKSPACE OPERATIONS (WPS ROLL-UP WINDOW STACK)
    // ========================================================================

    // Compares file paths canonically so symlink/normalized duplicates map to the same open tab
    private fun samePath(a: String, b: String): Boolean =
        runCatching { File(a).canonicalPath == File(b).canonicalPath }.getOrDefault(a == b)

    // Opens a GlobalSearchHit and jumps directly to its matched Excel sheet or PowerPoint slide!
    fun openSearchHit(hit: shree.office.engine.GlobalSearchHit) {
        val entry = hit.entry
        flushActiveTabSave()
        val existing = _uiState.value.openTabs.find { samePath(it.fileEntry.path, entry.path) }
        if (existing != null) {
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map { t ->
                        if (t.tabId != existing.tabId) t
                        else when (t.type) {
                            OfficeFileType.SHEET -> if (hit.targetSheetIndex != null && t.sheetWorkbook != null) {
                                t.copy(sheetWorkbook = t.sheetWorkbook.copy(activeSheetIndex = hit.targetSheetIndex))
                            } else t
                            OfficeFileType.SLIDE -> if (hit.targetSlideIndex != null && t.slideDeck != null) {
                                t.copy(slideDeck = t.slideDeck.copy(activeSlideIndex = hit.targetSlideIndex))
                            } else t
                            OfficeFileType.DOC, OfficeFileType.PDF -> t
                        }
                    },
                    activeTabId = existing.tabId,
                    isViewingEditor = true
                )
            }
            return
        }
        val type = entry.type ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val f = File(entry.path)
            val newTab = when (type) {
                OfficeFileType.DOC -> OpenTab(fileEntry = entry, type = type, docDocument = repository.loadDoc(f))
                OfficeFileType.SHEET -> {
                    val wb = repository.loadSheet(f)
                    val adjusted = if (hit.targetSheetIndex != null) wb.copy(activeSheetIndex = hit.targetSheetIndex) else wb
                    OpenTab(fileEntry = entry, type = type, sheetWorkbook = adjusted)
                }
                OfficeFileType.SLIDE -> {
                    val deck = repository.loadSlideDeck(f)
                    val adjusted = if (hit.targetSlideIndex != null) deck.copy(activeSlideIndex = hit.targetSlideIndex) else deck
                    OpenTab(fileEntry = entry, type = type, slideDeck = adjusted)
                }
                OfficeFileType.PDF -> OpenTab(fileEntry = entry, type = type)
            }
            _uiState.update { state ->
                val dedup = state.openTabs.find { samePath(it.fileEntry.path, entry.path) }
                if (dedup != null) {
                    state.copy(
                        openTabs = state.openTabs.map { t ->
                            if (t.tabId != dedup.tabId) t
                            else when (t.type) {
                                OfficeFileType.SHEET -> if (hit.targetSheetIndex != null && t.sheetWorkbook != null) {
                                    t.copy(sheetWorkbook = t.sheetWorkbook.copy(activeSheetIndex = hit.targetSheetIndex))
                                } else t
                                OfficeFileType.SLIDE -> if (hit.targetSlideIndex != null && t.slideDeck != null) {
                                    t.copy(slideDeck = t.slideDeck.copy(activeSlideIndex = hit.targetSlideIndex))
                                } else t
                                OfficeFileType.DOC, OfficeFileType.PDF -> t
                            }
                        },
                        activeTabId = dedup.tabId,
                        isViewingEditor = true
                    )
                } else {
                    val now = System.currentTimeMillis()
                    var nextTabs = state.openTabs + newTab.copy(lastAccessedAt = now)
                    var notice: String? = null
                    while (nextTabs.size > state.maxOpenTabs) {
                        val victim = nextTabs.filter { it.tabId != newTab.tabId }.minByOrNull { it.lastAccessedAt } ?: break
                        pendingSaveJobs.remove(victim.tabId)?.cancel()
                        persistTabSync(victim)
                        nextTabs = nextTabs.filterNot { it.tabId == victim.tabId }
                        notice = "Max tabs (${state.maxOpenTabs}) reached — saved & closed ${victim.fileEntry.title}"
                    }
                    state.copy(
                        openTabs = nextTabs,
                        activeTabId = newTab.tabId,
                        isViewingEditor = true,
                        statusBanner = notice ?: state.statusBanner
                    )
                }
            }
            enforceSleepPolicyAsync()
        }
    }

    // Opens a FileEntry in the active window stack (enforcing maxOpenTabs and waking sleeping tabs)
    fun openFileEntry(entry: FileEntry) {
        if (entry.isFolder) {
            val nextFolder = if (_uiState.value.currentFolder.isEmpty()) entry.name else "${_uiState.value.currentFolder}/${entry.name}"
            openFolder(nextFolder)
            return
        }
        flushActiveTabSave()
        val existing = _uiState.value.openTabs.find { samePath(it.fileEntry.path, entry.path) }
        if (existing != null) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.unhideFromRecents(entry.path)
                repository.markRecentlyOpened(entry.path)
            }
            selectTab(existing.tabId)
            return
        }
        if (entry.type == null) return
        val fileType = entry.type
        if (fileType == OfficeFileType.PDF) {
            val pdfTab = OpenTab(fileEntry = entry, type = fileType, isLoadingContent = false, lastAccessedAt = System.currentTimeMillis())
            _uiState.update { state ->
                val dedup = state.openTabs.find { samePath(it.fileEntry.path, entry.path) }
                if (dedup != null) {
                    state.copy(
                        openTabs = state.openTabs.map {
                            if (it.tabId == dedup.tabId) it.copy(isSleeping = false, lastAccessedAt = System.currentTimeMillis()) else it
                        },
                        activeTabId = dedup.tabId,
                        isViewingEditor = true
                    )
                } else {
                    state.copy(
                        openTabs = state.openTabs + pdfTab,
                        activeTabId = pdfTab.tabId,
                        isViewingEditor = true
                    )
                }
            }
            viewModelScope.launch(Dispatchers.IO) {
                repository.unhideFromRecents(entry.path)
                repository.markRecentlyOpened(entry.path)
                enforceSleepPolicyAsync()
            }
            return
        }

        // Immediately open the tab in a lightweight loading state so Home never freezes on tap (mirrors PDF UX)
        val placeholderTab = OpenTab(
            fileEntry = entry,
            type = fileType,
            isLoadingContent = true,
            lastAccessedAt = System.currentTimeMillis()
        )
        var targetTabId = placeholderTab.tabId
        val evictedVictims = mutableListOf<OpenTab>()
        _uiState.update { state ->
            evictedVictims.clear()
            val dedup = state.openTabs.find { samePath(it.fileEntry.path, entry.path) }
            if (dedup != null) {
                targetTabId = dedup.tabId
                state.copy(
                    openTabs = state.openTabs.map {
                        if (it.tabId == dedup.tabId) it.copy(isSleeping = false, lastAccessedAt = System.currentTimeMillis()) else it
                    },
                    activeTabId = dedup.tabId,
                    isViewingEditor = true
                )
            } else {
                var nextTabs = state.openTabs + placeholderTab
                var notice: String? = null
                while (nextTabs.size > state.maxOpenTabs) {
                    val victim = nextTabs.filter { it.tabId != placeholderTab.tabId }.minByOrNull { it.lastAccessedAt } ?: break
                    evictedVictims.add(victim)
                    nextTabs = nextTabs.filterNot { it.tabId == victim.tabId }
                    notice = "Max tabs (${state.maxOpenTabs}) reached — saved & closed ${victim.fileEntry.title}"
                }
                state.copy(
                    openTabs = nextTabs,
                    activeTabId = placeholderTab.tabId,
                    isViewingEditor = true,
                    statusBanner = notice ?: state.statusBanner
                )
            }
        }
        evictedVictims.forEach { victim ->
            pendingSaveJobs.remove(victim.tabId)?.cancel()
            if (!victim.isLoadingContent) {
                viewModelScope.launch(Dispatchers.IO) { runCatching { persistTabSync(victim) } }
            }
        }

        val loadTabId = targetTabId
        viewModelScope.launch(Dispatchers.IO) {
            repository.unhideFromRecents(entry.path)
            repository.markRecentlyOpened(entry.path)
            val existingTab = _uiState.value.openTabs.find { it.tabId == loadTabId } ?: return@launch
            if (!existingTab.isLoadingContent) {
                // Already hydrated tab was focused — nothing to re-parse
                enforceSleepPolicyAsync()
                return@launch
            }
            val f = File(entry.path)
            if (fileType == OfficeFileType.DOC && f.extension.equals("docx", ignoreCase = true)) {
                repository.loadDocProgressive(f).collect { chunk ->
                    _uiState.update { state ->
                        val cur = state.openTabs.find { it.tabId == loadTabId } ?: return@update state
                        if (cur.isDirty) return@update state
                        state.copy(
                            openTabs = state.openTabs.map { t ->
                                if (t.tabId == loadTabId) {
                                    t.copy(docDocument = chunk.document, isLoadingContent = false)
                                } else t
                            }
                        )
                    }
                    if (chunk.isComplete) enforceSleepPolicyAsync()
                }
                return@launch
            }
            if (fileType == OfficeFileType.SHEET) {
                repository.loadSheetProgressive(f).collect { chunk ->
                    _uiState.update { state ->
                        val cur = state.openTabs.find { it.tabId == loadTabId } ?: return@update state
                        if (cur.isDirty) return@update state
                        state.copy(
                            openTabs = state.openTabs.map { t ->
                                if (t.tabId == loadTabId) {
                                    t.copy(
                                        sheetWorkbook = chunk.workbook,
                                        isLoadingContent = false,
                                        isSleeping = false,
                                        isBackgroundChunking = !chunk.isComplete
                                    )
                                } else t
                            }
                        )
                    }
                    if (chunk.isComplete) enforceSleepPolicyAsync()
                }
                return@launch
            }
            val loadedDoc = if (fileType == OfficeFileType.DOC) repository.loadDoc(f) else null
            val loadedSheet = if (fileType == OfficeFileType.SHEET) repository.loadSheet(f) else null
            val loadedDeck = if (fileType == OfficeFileType.SLIDE) repository.loadSlideDeck(f) else null
            _uiState.update { state ->
                val cur = state.openTabs.find { it.tabId == loadTabId } ?: return@update state
                if (cur.isDirty) return@update state
                state.copy(
                    openTabs = state.openTabs.map { t ->
                        if (t.tabId == loadTabId) {
                            t.copy(
                                isLoadingContent = false,
                                isSleeping = false,
                                docDocument = loadedDoc ?: t.docDocument,
                                sheetWorkbook = loadedSheet ?: t.sheetWorkbook,
                                slideDeck = loadedDeck ?: t.slideDeck
                            )
                        } else t
                    }
                )
            }
            enforceSleepPolicyAsync()
        }
    }

    // Suspends inside caller's IO coroutine until the tab is inserted and active, preventing UI flash on external intents
    private suspend fun openFileEntrySync(entry: FileEntry): Boolean {
        val type = entry.type ?: return false
        val existing = _uiState.value.openTabs.find { samePath(it.fileEntry.path, entry.path) }
        if (existing != null) {
            selectTab(existing.tabId)
            return true
        }
        val f = File(entry.path)
        if (type == OfficeFileType.DOC && f.extension.equals("docx", ignoreCase = true)) {
            var openedTabId: String? = null
            repository.loadDocProgressive(f).collect { chunk ->
                if (openedTabId == null) {
                    val newTab = OpenTab(fileEntry = entry, type = type, docDocument = chunk.document)
                    openedTabId = newTab.tabId
                    _uiState.update { state ->
                        val dedup = state.openTabs.find { samePath(it.fileEntry.path, entry.path) }
                        if (dedup != null) {
                            openedTabId = dedup.tabId
                            state.copy(
                                openTabs = state.openTabs.map {
                                    if (it.tabId == dedup.tabId) it.copy(isSleeping = false, lastAccessedAt = System.currentTimeMillis()) else it
                                },
                                activeTabId = dedup.tabId,
                                isViewingEditor = true
                            )
                        } else {
                            val now = System.currentTimeMillis()
                            var nextTabs = state.openTabs + newTab.copy(lastAccessedAt = now)
                            var notice: String? = null
                            while (nextTabs.size > state.maxOpenTabs) {
                                val victim = nextTabs.filter { it.tabId != newTab.tabId }.minByOrNull { it.lastAccessedAt } ?: break
                                pendingSaveJobs.remove(victim.tabId)?.cancel()
                                persistTabSync(victim)
                                nextTabs = nextTabs.filterNot { it.tabId == victim.tabId }
                                notice = "Max tabs (${state.maxOpenTabs}) reached — saved & closed ${victim.fileEntry.title}"
                            }
                            state.copy(
                                openTabs = nextTabs,
                                activeTabId = newTab.tabId,
                                isViewingEditor = true,
                                statusBanner = notice ?: state.statusBanner
                            )
                        }
                    }
                    if (chunk.isComplete) enforceSleepPolicyAsync()
                } else {
                    val targetId = openedTabId
                    _uiState.update { state ->
                        val existingTab = state.openTabs.find { it.tabId == targetId } ?: return@update state
                        // Never clobber edits the user already started while background chunks streamed in
                        if (existingTab.isDirty) return@update state
                        state.copy(
                            openTabs = state.openTabs.map { t ->
                                if (t.tabId == targetId) t.copy(docDocument = chunk.document) else t
                            }
                        )
                    }
                    if (chunk.isComplete) enforceSleepPolicyAsync()
                }
            }
            return true
        }
        if (type == OfficeFileType.SHEET) {
            val firstChunkReady = CompletableDeferred<Boolean>()
            viewModelScope.launch(Dispatchers.IO) {
                var openedTabId: String? = null
                try {
                    repository.loadSheetProgressive(f).collect { chunk ->
                        if (openedTabId == null) {
                            val newTab = OpenTab(
                                fileEntry = entry,
                                type = type,
                                sheetWorkbook = chunk.workbook,
                                isBackgroundChunking = !chunk.isComplete
                            )
                            openedTabId = newTab.tabId
                            _uiState.update { state ->
                                val dedup = state.openTabs.find { samePath(it.fileEntry.path, entry.path) }
                                if (dedup != null) {
                                    openedTabId = dedup.tabId
                                    state.copy(
                                        openTabs = state.openTabs.map {
                                            if (it.tabId == dedup.tabId) it.copy(isSleeping = false, lastAccessedAt = System.currentTimeMillis()) else it
                                        },
                                        activeTabId = dedup.tabId,
                                        isViewingEditor = true
                                    )
                                } else {
                                    val now = System.currentTimeMillis()
                                    var nextTabs = state.openTabs + newTab.copy(lastAccessedAt = now)
                                    var notice: String? = null
                                    while (nextTabs.size > state.maxOpenTabs) {
                                        val victim = nextTabs.filter { it.tabId != newTab.tabId }.minByOrNull { it.lastAccessedAt } ?: break
                                        pendingSaveJobs.remove(victim.tabId)?.cancel()
                                        persistTabSync(victim)
                                        nextTabs = nextTabs.filterNot { it.tabId == victim.tabId }
                                        notice = "Max tabs (${state.maxOpenTabs}) reached — saved & closed ${victim.fileEntry.title}"
                                    }
                                    state.copy(
                                        openTabs = nextTabs,
                                        activeTabId = newTab.tabId,
                                        isViewingEditor = true,
                                        statusBanner = notice ?: state.statusBanner
                                    )
                                }
                            }
                            if (!firstChunkReady.isCompleted) firstChunkReady.complete(true)
                            if (chunk.isComplete) enforceSleepPolicyAsync()
                        } else {
                            val targetId = openedTabId
                            _uiState.update { state ->
                                val existingTab = state.openTabs.find { it.tabId == targetId } ?: return@update state
                                // Never clobber edits the user already started while background chunks streamed in
                                if (existingTab.isDirty) return@update state
                                state.copy(
                                    openTabs = state.openTabs.map { t ->
                                        if (t.tabId == targetId) {
                                            t.copy(
                                                sheetWorkbook = chunk.workbook,
                                                isBackgroundChunking = !chunk.isComplete
                                            )
                                        } else t
                                    }
                                )
                            }
                            if (chunk.isComplete) enforceSleepPolicyAsync()
                        }
                    }
                    if (!firstChunkReady.isCompleted) firstChunkReady.complete(false)
                } catch (ce: CancellationException) {
                    if (!firstChunkReady.isCompleted) firstChunkReady.complete(false)
                    throw ce
                } catch (_: Throwable) {
                    if (!firstChunkReady.isCompleted) firstChunkReady.complete(false)
                }
            }
            return firstChunkReady.await()
        }
        val newTab = when (type) {
            OfficeFileType.DOC -> OpenTab(fileEntry = entry, type = type, docDocument = repository.loadDoc(f))
            OfficeFileType.SHEET -> OpenTab(fileEntry = entry, type = type, sheetWorkbook = repository.loadSheet(f))
            OfficeFileType.SLIDE -> OpenTab(fileEntry = entry, type = type, slideDeck = repository.loadSlideDeck(f))
            OfficeFileType.PDF -> OpenTab(fileEntry = entry, type = type)
        }
        _uiState.update { state ->
            val dedup = state.openTabs.find { samePath(it.fileEntry.path, entry.path) }
            if (dedup != null) {
                state.copy(
                    openTabs = state.openTabs.map {
                        if (it.tabId == dedup.tabId) it.copy(isSleeping = false, lastAccessedAt = System.currentTimeMillis()) else it
                    },
                    activeTabId = dedup.tabId,
                    isViewingEditor = true
                )
            } else {
                val now = System.currentTimeMillis()
                var nextTabs = state.openTabs + newTab.copy(lastAccessedAt = now)
                var notice: String? = null
                while (nextTabs.size > state.maxOpenTabs) {
                    val victim = nextTabs.filter { it.tabId != newTab.tabId }.minByOrNull { it.lastAccessedAt } ?: break
                    pendingSaveJobs.remove(victim.tabId)?.cancel()
                    persistTabSync(victim)
                    nextTabs = nextTabs.filterNot { it.tabId == victim.tabId }
                    notice = "Max tabs (${state.maxOpenTabs}) reached — saved & closed ${victim.fileEntry.title}"
                }
                state.copy(
                    openTabs = nextTabs,
                    activeTabId = newTab.tabId,
                    isViewingEditor = true,
                    statusBanner = notice ?: state.statusBanner
                )
            }
        }
        enforceSleepPolicyAsync()
        return true
    }

    // Activates a specific open tab and transparently wakes sleeping or deep-hibernated tabs from disk
    fun selectTab(tabId: String) {
        val target = _uiState.value.openTabs.find { it.tabId == tabId } ?: return
        if (tabId == _uiState.value.activeTabId && _uiState.value.isViewingEditor && !target.isSleeping) return
        if (_uiState.value.autoSaveOnTabSwitch) flushActiveTabSave()

        val needsDiskWake = when (target.type) {
            OfficeFileType.DOC -> target.docDocument == null
            OfficeFileType.SHEET -> target.sheetWorkbook == null
            OfficeFileType.SLIDE -> target.slideDeck == null
            OfficeFileType.PDF -> false
        }
        if (needsDiskWake) {
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map { t ->
                        if (t.tabId == tabId) {
                            t.copy(
                                isSleeping = false,
                                isLoadingContent = true,
                                lastAccessedAt = System.currentTimeMillis()
                            )
                        } else t
                    },
                    activeTabId = tabId,
                    isViewingEditor = true
                )
            }
            viewModelScope.launch(Dispatchers.IO) {
                val f = File(target.fileEntry.path)
                if (target.type == OfficeFileType.SHEET) {
                    repository.loadSheetProgressive(f).collect { chunk ->
                        _uiState.update { state ->
                            val cur = state.openTabs.find { it.tabId == tabId } ?: return@update state
                            if (cur.isDirty) return@update state
                            state.copy(
                                openTabs = state.openTabs.map { t ->
                                    if (t.tabId != tabId) t
                                    else t.copy(
                                        isSleeping = false,
                                        isLoadingContent = false,
                                        isBackgroundChunking = !chunk.isComplete,
                                        lastAccessedAt = System.currentTimeMillis(),
                                        sheetWorkbook = chunk.workbook
                                    )
                                }
                            )
                        }
                        if (chunk.isComplete) enforceSleepPolicyAsync()
                    }
                    return@launch
                }
                val wokenDoc = if (target.type == OfficeFileType.DOC) repository.loadDoc(f) else null
                val wokenSheet = if (target.type == OfficeFileType.SHEET) repository.loadSheet(f) else null
                val wokenDeck = if (target.type == OfficeFileType.SLIDE) repository.loadSlideDeck(f) else null
                _uiState.update { state ->
                    val cur = state.openTabs.find { it.tabId == tabId } ?: return@update state
                    if (cur.isDirty) return@update state
                    state.copy(
                        openTabs = state.openTabs.map { t ->
                            if (t.tabId != tabId) t
                            else t.copy(
                                isSleeping = false,
                                isLoadingContent = false,
                                lastAccessedAt = System.currentTimeMillis(),
                                docDocument = wokenDoc ?: t.docDocument,
                                sheetWorkbook = wokenSheet ?: t.sheetWorkbook,
                                slideDeck = wokenDeck ?: t.slideDeck
                            )
                        }
                    )
                }
                enforceSleepPolicyAsync()
            }
        } else {
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map { t ->
                        if (t.tabId == tabId) t.copy(isSleeping = false, lastAccessedAt = System.currentTimeMillis()) else t
                    },
                    activeTabId = tabId,
                    isViewingEditor = true
                )
            }
            enforceSleepPolicyAsync()
        }
    }

    // Closes an open window (auto-saving first) and switches to a neighbor window or Home
    fun closeTab(tabId: String) {
        pendingSaveJobs.remove(tabId)?.cancel()
        val closing = _uiState.value.openTabs.find { it.tabId == tabId }
        if (closing != null) persistTabImmediately(closing, refreshAfter = true)
        _uiState.update { state ->
            val idx = state.openTabs.indexOfFirst { it.tabId == tabId }
            val remaining = state.openTabs.filterNot { it.tabId == tabId }
            val nextActive = when {
                remaining.isEmpty() -> null
                state.activeTabId != tabId -> state.activeTabId
                else -> remaining[idx.coerceAtMost(remaining.lastIndex)].tabId
            }
            state.copy(
                openTabs = remaining,
                activeTabId = nextActive,
                isViewingEditor = nextActive != null && state.isViewingEditor
            )
        }
    }

    // Saves and closes all open document windows to immediately release editor memory
    fun closeAllTabs() {
        val tabsToSave = _uiState.value.openTabs
        pendingSaveJobs.values.forEach { it.cancel() }
        pendingSaveJobs.clear()
        viewModelScope.launch(Dispatchers.IO) {
            tabsToSave.forEach { persistTabSync(it) }
            refreshFilesSync()
        }
        _uiState.update {
            it.copy(
                openTabs = emptyList(),
                activeTabId = null,
                isViewingEditor = false,
                statusBanner = if (tabsToSave.isNotEmpty()) "Closed ${tabsToSave.size} window(s) & freed RAM" else null
            )
        }
    }

    private fun cancelPendingSavesForPath(path: String): List<OpenTab> {
        val prefix = path + File.separator
        val matched = _uiState.value.openTabs.filter {
            it.fileEntry.path == path || it.fileEntry.path.startsWith(prefix)
        }
        matched.forEach { tab -> pendingSaveJobs.remove(tab.tabId)?.cancel() }
        return matched
    }

    private fun closeTabsForPath(path: String) {
        cancelPendingSavesForPath(path)
        val prefix = path + File.separator
        _uiState.update { state ->
            val remaining = state.openTabs.filterNot {
                it.fileEntry.path == path || it.fileEntry.path.startsWith(prefix)
            }
            val nextActive = if (state.activeTabId in remaining.map { it.tabId }) state.activeTabId else remaining.firstOrNull()?.tabId
            state.copy(
                openTabs = remaining,
                activeTabId = nextActive,
                isViewingEditor = nextActive != null && state.isViewingEditor
            )
        }
    }

    // Returns true if the filename is an auto-generated default placeholder suitable for AI auto-naming
    private fun isDefaultUntitledName(title: String): Boolean {
        val t = title.trim()
        return t.isEmpty() ||
            t.startsWith("Untitled_", ignoreCase = true) ||
            t.equals("Untitled", ignoreCase = true) ||
            t.matches(Regex("^(Document|Workbook|Spreadsheet|Presentation|Book|AutoDeck)[ _0-9]*$", RegexOption.IGNORE_CASE))
    }

    // Saves the currently active document window immediately and auto-names untitled files when enabled
    fun saveActiveTab() {
        val snap = _uiState.value
        val tab = snap.activeTab ?: return
        pendingSaveJobs.remove(tab.tabId)?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            persistTabSync(tab)
            var finalTitle = tab.fileEntry.title
            // Derive a content-aware title via AI if user saves an untitled file without naming it
            if (snap.aiAutoNamingEnabled && isDefaultUntitledName(tab.fileEntry.title)) {
                val suggested = shree.office.engine.AiCopilotEngine.suggestSmartTitle(
                    type = tab.type,
                    doc = tab.docDocument,
                    workbook = tab.sheetWorkbook,
                    deck = tab.slideDeck
                )
                if (!suggested.isNullOrBlank()) {
                    val renamed = repository.renameEntryUnique(tab.fileEntry.path, suggested)
                    if (renamed != null) {
                        finalTitle = renamed.title
                        val savedNow = System.currentTimeMillis()
                        _uiState.update { state ->
                            state.copy(
                                openTabs = state.openTabs.map {
                                    if (it.tabId == tab.tabId) it.copy(fileEntry = renamed, isDirty = false, lastSavedAtMs = savedNow) else it
                                },
                                statusBanner = "AI auto-named & saved: $finalTitle"
                            )
                        }
                        refreshFilesSync()
                        return@launch
                    }
                }
            }
            refreshFilesSync()
            val savedNow = System.currentTimeMillis()
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map {
                        if (it.tabId == tab.tabId) it.copy(isDirty = false, lastSavedAtMs = savedNow) else it
                    },
                    statusBanner = "Saved $finalTitle"
                )
            }
        }
    }

    // Exports and shares the active window in DOCX, PDF, HTML, MD, TXT, XLSX, PPTX, or CSV format
    fun exportActiveTab(
        format: String,
        includeHeaderFooter: Boolean = true,
        includeComments: Boolean = false
    ) {
        val tab = _uiState.value.activeTab ?: return
        pendingSaveJobs.remove(tab.tabId)?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(exportingLabel = "Converting ${tab.fileEntry.title} to ${format.uppercase()}...") }
            try {
                persistTabSync(tab)
                repository.exportAndShare(tab, format, includeHeaderFooter, includeComments)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "Export failed: ${e.message}") }
            } finally {
                _uiState.update { it.copy(exportingLabel = null) }
            }
        }
    }

    // Saves any rich text document in PDF, DOCX, HTML, MD, or TXT directly to a user-chosen SAF URI
    fun saveEntryAsFormatToUri(
        entry: FileEntry,
        format: String,
        destinationUri: Uri,
        includeHeaderFooter: Boolean = true,
        includeComments: Boolean = false
    ) {
        if (entry.isFolder || entry.type == null) return
        val ext = format.lowercase()
        val liveTab = _uiState.value.openTabs.find { it.fileEntry.path == entry.path }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(exportingLabel = "Saving ${entry.title}.$ext...") }
            try {
                if (liveTab != null) persistTabSync(liveTab)
                val ok = repository.exportDocumentToUri(
                    entry = entry,
                    format = format,
                    destinationUri = destinationUri,
                    openTab = liveTab,
                    includeHeaderFooter = includeHeaderFooter,
                    includeComments = includeComments
                )
                _uiState.update {
                    it.copy(statusBanner = if (ok) "Saved ${entry.title}.$ext" else "Could not write .$ext file")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "Export save failed: ${e.message}") }
            } finally {
                _uiState.update { it.copy(exportingLabel = null) }
            }
        }
    }

    // Converts any workspace file from Home/Editor directly into a PDF and opens Share Sheet
    fun exportFileEntryToPdf(entry: FileEntry) {
        if (entry.isFolder || entry.type == null) return
        val liveTab = _uiState.value.openTabs.find { it.fileEntry.path == entry.path }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(exportingLabel = "Converting ${entry.title} to PDF...") }
            try {
                if (liveTab != null) persistTabSync(liveTab)
                repository.exportFileEntryToPdfShare(entry, liveTab)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "PDF conversion failed: ${e.message}") }
            } finally {
                _uiState.update { it.copy(exportingLabel = null) }
            }
        }
    }

    // Shares the native document/sheet/slide/pdf file directly
    fun shareFileEntryOriginal(entry: FileEntry) {
        if (entry.isFolder || entry.type == null) return
        val liveTab = _uiState.value.openTabs.find { it.fileEntry.path == entry.path }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(exportingLabel = "Preparing ${entry.title}...") }
            try {
                if (liveTab != null) persistTabSync(liveTab)
                repository.shareFileEntryOriginal(entry, liveTab)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "Share failed: ${e.message}") }
            } finally {
                _uiState.update { it.copy(exportingLabel = null) }
            }
        }
    }

    // Saves any FileEntry or active tab as a crisp .pdf file directly to a user-chosen SAF destination URI
    fun saveEntryAsPdfToUri(entry: FileEntry, destinationUri: Uri) {
        if (entry.isFolder || entry.type == null) return
        val liveTab = _uiState.value.openTabs.find { it.fileEntry.path == entry.path }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(exportingLabel = "Saving ${entry.title}.pdf...") }
            try {
                if (liveTab != null) persistTabSync(liveTab)
                val ok = repository.exportPdfToUri(entry, destinationUri, liveTab)
                _uiState.update {
                    it.copy(statusBanner = if (ok) "Saved ${entry.title}.pdf" else "Could not write PDF file")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "PDF save failed: ${e.message}") }
            } finally {
                _uiState.update { it.copy(exportingLabel = null) }
            }
        }
    }

    // Duplicates the currently active document and opens the copy (File Backstage -> Save Copy)
    fun duplicateActiveTab() {
        val tab = _uiState.value.activeTab ?: return
        pendingSaveJobs.remove(tab.tabId)?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            persistTabSync(tab)
            val copy = repository.duplicateFile(tab.fileEntry.path)
            refreshFilesSync()
            if (copy != null) {
                _uiState.update { it.copy(statusBanner = "Saved copy as ${copy.title}") }
            }
        }
    }

    // Renames the active document; falls back to AI title generation when user leaves the name blank
    fun renameActiveTab(newTitle: String) {
        val snap = _uiState.value
        val tab = snap.activeTab ?: return
        val resolvedTitle = newTitle.trim().ifBlank {
            if (snap.aiAutoNamingEnabled) {
                shree.office.engine.AiCopilotEngine.suggestSmartTitle(
                    type = tab.type,
                    doc = tab.docDocument,
                    workbook = tab.sheetWorkbook,
                    deck = tab.slideDeck
                ).orEmpty()
            } else ""
        }
        if (resolvedTitle.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Enter a file name first") }
            return
        }
        renameEntry(tab.fileEntry, resolvedTitle)
    }

    // Saves, renames, and moves the active document into a chosen File Manager folder atomically
    fun saveAsActiveTabToFolder(newTitle: String, targetFolder: String) {
        val snap = _uiState.value
        val tab = snap.activeTab ?: return
        val resolvedTitle = newTitle.trim().ifBlank { tab.fileEntry.title }
        val cleanFolder = targetFolder.trim('/')
        viewModelScope.launch(Dispatchers.IO) {
            // 1. Flush current in-memory content to disk first
            persistTabSync(tab)
            // 2. Rename if title changed
            val oldPath = tab.fileEntry.path
            val renamedEntry = if (!resolvedTitle.equals(tab.fileEntry.title, ignoreCase = false)) {
                repository.renameEntryUnique(oldPath, resolvedTitle)
            } else null
            val currentPath = renamedEntry?.path ?: oldPath
            // 3. Move to target folder (auto-creates target folder if needed)
            val movedEntry = repository.moveFileUnique(currentPath, cleanFolder)
            val finalEntry = movedEntry ?: renamedEntry ?: tab.fileEntry
            // 4. Sync active tab, File Manager folder, and Recents immediately
            val savedNow = System.currentTimeMillis()
            _uiState.update { st ->
                val updatedTabs = st.openTabs.map { t ->
                    if (t.tabId == tab.tabId) {
                        t.copy(fileEntry = finalEntry, isDirty = false, lastSavedAtMs = savedNow)
                    } else t
                }
                st.copy(
                    openTabs = updatedTabs,
                    currentFolder = cleanFolder,
                    statusBanner = "Saved to ${cleanFolder.ifEmpty { "App Workspace" }}/${finalEntry.title}"
                )
            }
            refreshFilesSync()
        }
    }

    // ========================================================================
    // DOCUMENT / WORKBOOK / DECK MUTATIONS WITH ZERO-LAG DEBOUNCED AUTO-SAVE
    // ========================================================================

    // Updates the active DocDocument, pushing a bounded undo snapshot while coalescing rapid typing bursts
    fun updateActiveDoc(
        recordUndo: Boolean = true,
        coalesceKey: String? = null,
        transform: (DocDocument) -> DocDocument
    ) {
        val tabId = _uiState.value.activeTabId ?: return
        val nowMs = System.currentTimeMillis()
        val shouldCoalesce = recordUndo &&
            coalesceKey != null &&
            coalesceKey == lastDocEditKey &&
            tabId == lastDocEditTabId &&
            (nowMs - lastDocEditAtMs) < UNDO_COALESCE_WINDOW_MS
        var updatedTab: OpenTab? = null
        _uiState.update { state ->
            val nextTabs = state.openTabs.map { tab ->
                if (tab.tabId == tabId && tab.docDocument != null && !tab.docDocument.hasLoadError) {
                    val prev = tab.docDocument
                    val nextDoc = transform(prev)
                    if (nextDoc == prev) tab
                    else {
                        val pushUndo = recordUndo && (!shouldCoalesce || tab.undoStack.isEmpty())
                        val nextUndo = if (pushUndo) (tab.undoStack + prev).takeLast(MAX_HISTORY) else tab.undoStack
                        tab.copy(
                            docDocument = nextDoc,
                            isDirty = true,
                            undoStack = nextUndo,
                            redoStack = if (recordUndo) emptyList() else tab.redoStack
                        ).also { updatedTab = it }
                    }
                } else tab
            }
            state.copy(openTabs = nextTabs)
        }
        if (updatedTab != null) {
            if (recordUndo) {
                lastDocEditTabId = tabId
                lastDocEditKey = coalesceKey
                lastDocEditAtMs = nowMs
            }
            scheduleDebouncedSave(updatedTab!!)
        }
    }

    // Updates the active SheetWorkbook, pushing the previous snapshot onto its bounded undo stack and scheduling debounced save
    fun updateActiveSheet(recordUndo: Boolean = true, transform: (SheetWorkbook) -> SheetWorkbook) {
        val tabId = _uiState.value.activeTabId ?: return
        var updatedTab: OpenTab? = null
        _uiState.update { state ->
            val nextTabs = state.openTabs.map { tab ->
                if (tab.tabId == tabId && tab.sheetWorkbook != null) {
                    val prev = tab.sheetWorkbook
                    val nextWb = transform(prev)
                    if (nextWb == prev) tab
                    else {
                        val nextUndo = if (recordUndo) (tab.undoStack + prev).takeLast(MAX_HISTORY) else tab.undoStack
                        tab.copy(
                            sheetWorkbook = nextWb,
                            isDirty = true,
                            isBackgroundChunking = false,
                            undoStack = nextUndo,
                            redoStack = if (recordUndo) emptyList() else tab.redoStack
                        ).also { updatedTab = it }
                    }
                } else tab
            }
            state.copy(openTabs = nextTabs)
        }
        updatedTab?.let { scheduleDebouncedSave(it) }
    }

    // Updates the active SlideDeck, pushing the previous snapshot onto its bounded undo stack and scheduling debounced save
    fun updateActiveSlides(recordUndo: Boolean = true, transform: (SlideDeck) -> SlideDeck) {
        val tabId = _uiState.value.activeTabId ?: return
        var updatedTab: OpenTab? = null
        _uiState.update { state ->
            val nextTabs = state.openTabs.map { tab ->
                if (tab.tabId == tabId && tab.slideDeck != null) {
                    val prev = tab.slideDeck
                    val nextDeck = transform(prev)
                    if (nextDeck == prev) tab
                    else {
                        val nextUndo = if (recordUndo) (tab.undoStack + prev).takeLast(MAX_HISTORY) else tab.undoStack
                        tab.copy(
                            slideDeck = nextDeck,
                            isDirty = true,
                            undoStack = nextUndo,
                            redoStack = if (recordUndo) emptyList() else tab.redoStack
                        ).also { updatedTab = it }
                    }
                } else tab
            }
            state.copy(openTabs = nextTabs)
        }
        updatedTab?.let { scheduleDebouncedSave(it) }
    }

    // Steps backward one state in the active window's Undo stack and marks tab dirty so restored state persists
    fun undoActiveTab() {
        val tabId = _uiState.value.activeTabId ?: return
        lastDocEditKey = null
        var restoredTab: OpenTab? = null
        _uiState.update { state ->
            val nextTabs = state.openTabs.map { tab ->
                if (tab.tabId == tabId && tab.undoStack.isNotEmpty()) {
                    val previous = tab.undoStack.last()
                    val newUndo = tab.undoStack.dropLast(1)
                    when (tab.type) {
                        OfficeFileType.DOC -> {
                            val cur = tab.docDocument ?: return@map tab
                            val prevDoc = previous as? DocDocument ?: return@map tab
                            tab.copy(docDocument = prevDoc, isDirty = true, undoStack = newUndo, redoStack = (tab.redoStack + cur).takeLast(MAX_HISTORY)).also { restoredTab = it }
                        }
                        OfficeFileType.SHEET -> {
                            val cur = tab.sheetWorkbook ?: return@map tab
                            val prevWb = previous as? SheetWorkbook ?: return@map tab
                            tab.copy(sheetWorkbook = prevWb, isDirty = true, isBackgroundChunking = false, undoStack = newUndo, redoStack = (tab.redoStack + cur).takeLast(MAX_HISTORY)).also { restoredTab = it }
                        }
                        OfficeFileType.SLIDE -> {
                            val cur = tab.slideDeck ?: return@map tab
                            val prevDeck = previous as? SlideDeck ?: return@map tab
                            tab.copy(slideDeck = prevDeck, isDirty = true, undoStack = newUndo, redoStack = (tab.redoStack + cur).takeLast(MAX_HISTORY)).also { restoredTab = it }
                        }
                        OfficeFileType.PDF -> tab
                    }
                } else tab
            }
            state.copy(openTabs = nextTabs)
        }
        restoredTab?.let { scheduleDebouncedSave(it) }
    }

    // Steps forward one state in the active window's Redo stack and marks tab dirty so reapplied state persists
    fun redoActiveTab() {
        val tabId = _uiState.value.activeTabId ?: return
        lastDocEditKey = null
        var restoredTab: OpenTab? = null
        _uiState.update { state ->
            val nextTabs = state.openTabs.map { tab ->
                if (tab.tabId == tabId && tab.redoStack.isNotEmpty()) {
                    val nextItem = tab.redoStack.last()
                    val newRedo = tab.redoStack.dropLast(1)
                    when (tab.type) {
                        OfficeFileType.DOC -> {
                            val cur = tab.docDocument ?: return@map tab
                            val nextDoc = nextItem as? DocDocument ?: return@map tab
                            tab.copy(docDocument = nextDoc, isDirty = true, undoStack = (tab.undoStack + cur).takeLast(MAX_HISTORY), redoStack = newRedo).also { restoredTab = it }
                        }
                        OfficeFileType.SHEET -> {
                            val cur = tab.sheetWorkbook ?: return@map tab
                            val nextWb = nextItem as? SheetWorkbook ?: return@map tab
                            tab.copy(sheetWorkbook = nextWb, isDirty = true, isBackgroundChunking = false, undoStack = (tab.undoStack + cur).takeLast(MAX_HISTORY), redoStack = newRedo).also { restoredTab = it }
                        }
                        OfficeFileType.SLIDE -> {
                            val cur = tab.slideDeck ?: return@map tab
                            val nextDeck = nextItem as? SlideDeck ?: return@map tab
                            tab.copy(slideDeck = nextDeck, isDirty = true, undoStack = (tab.undoStack + cur).takeLast(MAX_HISTORY), redoStack = newRedo).also { restoredTab = it }
                        }
                        OfficeFileType.PDF -> tab
                    }
                } else tab
            }
            state.copy(openTabs = nextTabs)
        }
        restoredTab?.let { scheduleDebouncedSave(it) }
    }

    // Schedules a debounced background write honoring the user's configured auto-save interval
    private fun scheduleDebouncedSave(tab: OpenTab) {
        val snap = _uiState.value
        if (!snap.autoSaveEnabled) return
        val delayMs = when (snap.autoSaveIntervalSec) {
            1 -> AUTOSAVE_DEBOUNCE_MS
            else -> snap.autoSaveIntervalSec * 1000L
        }
        pendingSaveJobs[tab.tabId]?.cancel()
        pendingSaveJobs[tab.tabId] = viewModelScope.launch(Dispatchers.IO) {
            delay(delayMs)
            val latestTab = _uiState.value.openTabs.find { it.tabId == tab.tabId } ?: return@launch
            persistTabSync(latestTab)
            val savedNow = System.currentTimeMillis()
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map {
                        if (it.tabId == latestTab.tabId) it.copy(isDirty = false, lastSavedAtMs = savedNow) else it
                    }
                )
            }
            pendingSaveJobs.remove(tab.tabId)
        }
    }

    // Immediately flushes any pending debounced write for the active tab and clears isDirty only after disk write completes.
    private fun flushActiveTabSave() {
        val active = _uiState.value.activeTab ?: return
        if (active.isLoadingContent) return
        val pending = pendingSaveJobs.remove(active.tabId)
        if (pending != null || active.isDirty) {
            pending?.cancel()
            // Capture current snapshots to avoid marking newer edits as clean when IO completes later.
            val docSnap = active.docDocument
            val sheetSnap = active.sheetWorkbook
            val deckSnap = active.slideDeck
            persistTabImmediately(active, refreshAfter = false) {
                val savedNow = System.currentTimeMillis()
                _uiState.update { state ->
                    state.copy(
                        openTabs = state.openTabs.map { t ->
                            if (t.tabId == active.tabId &&
                                t.docDocument === docSnap &&
                                t.sheetWorkbook === sheetSnap &&
                                t.slideDeck === deckSnap
                            ) {
                                t.copy(isDirty = false, lastSavedAtMs = savedNow)
                            } else t
                        }
                    )
                }
            }
        }
    }

    // Writes an OpenTab to disk immediately on Dispatchers.IO and invokes optional completion callback on success.
    private fun persistTabImmediately(
        tab: OpenTab,
        refreshAfter: Boolean,
        onSaved: (() -> Unit)? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = runCatching {
                persistTabSync(tab)
                true
            }.getOrDefault(false)
            if (saved) {
                onSaved?.invoke()
            }
            if (refreshAfter) refreshFilesSync()
        }
    }

    // Synchronously flushes an OpenTab to disk while skipping unparsed DOCX recovery tabs.
    private fun persistTabSync(tab: OpenTab) {
        if (tab.isLoadingContent) return
        val file = File(tab.fileEntry.path)
        if (!tab.isDirty && file.exists()) return
        when (tab.type) {
            OfficeFileType.DOC -> tab.docDocument?.let { doc ->
                if (!doc.hasLoadError) repository.saveDoc(file, doc)
            }
            OfficeFileType.SHEET -> tab.sheetWorkbook?.let { repository.saveSheet(file, it) }
            OfficeFileType.SLIDE -> tab.slideDeck?.let { repository.saveSlideDeck(file, it) }
            OfficeFileType.PDF -> Unit
        }
    }

    // Cancels pending ViewModel jobs and flushes remaining dirty tabs on application scope without leaking this ViewModel.
    override fun onCleared() {
        globalSearchJob?.cancel()
        pendingSaveJobs.values.forEach { it.cancel() }
        pendingSaveJobs.clear()
        val dirtyTabs = _uiState.value.openTabs.filter { it.isDirty }
        val repo = repository
        if (dirtyTabs.isNotEmpty()) {
            shree.office.ShreeOfficeApplication.appScope.launch {
                dirtyTabs.forEach { tab ->
                    runCatching {
                        val file = File(tab.fileEntry.path)
                        when (tab.type) {
                            OfficeFileType.DOC -> tab.docDocument?.let { doc ->
                                if (!doc.hasLoadError) repo.saveDoc(file, doc)
                            }
                            OfficeFileType.SHEET -> tab.sheetWorkbook?.let { repo.saveSheet(file, it) }
                            OfficeFileType.SLIDE -> tab.slideDeck?.let { repo.saveSlideDeck(file, it) }
                            OfficeFileType.PDF -> Unit
                        }
                    }
                }
                repo.close()
            }
        } else {
            repo.close()
        }
        super.onCleared()
    }
}
