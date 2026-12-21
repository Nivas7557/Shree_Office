package shree.office.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import shree.office.data.OfficeRepository
import shree.office.model.*
import shree.office.ui.theme.AppThemeMode
import shree.office.ui.theme.AppThemePalette
import java.io.File
import java.util.concurrent.ConcurrentHashMap

// Top-level bottom navigation destinations inside the Home Shell (Left: Home, Right: Tools)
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

// Customizable Ribbon & Menu density mode selectable in Settings
enum class RibbonLayoutMode(val label: String, val subtitle: String) {
    ESSENTIAL("Essential", "Core everyday tools"),
    ADVANCED("Advanced", "Full desktop suite tree");

    companion object {
        fun fromId(id: String?): RibbonLayoutMode =
            entries.find { it.name.equals(id, ignoreCase = true) } ?: ESSENTIAL
    }
}

// Immutable UI state snapshot driving the entire Shree Office workspace
data class OfficeUiState(
    val isDarkTheme: Boolean = true,
    val glossyPolymorphic: Boolean = true,
    val themePalette: AppThemePalette = AppThemePalette.AURORA_MIST,
    val ribbonLayoutMode: RibbonLayoutMode = RibbonLayoutMode.ESSENTIAL,
    val ribbonDockPosition: RibbonDockPosition = RibbonDockPosition.TOP,
    val wordRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(),
    val excelRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(),
    val autoSaveEnabled: Boolean = true,
    val defaultPaperTheme: PaperTheme = PaperTheme.CRISP,
    val selectedHomeTab: HomeNavTab = HomeNavTab.HOME,
    val homeSubView: HomeSubView = HomeSubView.RECENT,
    val isViewingEditor: Boolean = false,
    val openTabs: List<OpenTab> = emptyList(),
    val activeTabId: String? = null,
    val recentFiles: List<FileEntry> = emptyList(),
    val currentFolder: String = "",
    val folderEntries: List<FileEntry> = emptyList(),
    val allFolders: List<String> = listOf(""),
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
    val exportingLabel: String? = null
) {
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

    companion object {
        // Bounded undo stack size keeps RAM usage tight even with multiple open documents
        private const val MAX_HISTORY = 25
        private const val AUTOSAVE_DEBOUNCE_MS = 750L
    }

    init {
        // Restore persisted crystal theme, paper, auto-save & ribbon preferences immediately so first frame matches user choice
        val savedDark = repository.getIsDarkTheme()
        val savedGlossy = repository.getGlossyPolymorphic()
        val savedPalette = AppThemePalette.fromId(repository.getThemePaletteId())
        val savedLayout = RibbonLayoutMode.fromId(repository.getRibbonLayoutMode())
        val savedDockPos = repository.getRibbonDockPosition()
        val savedWordCfg = repository.getWordRibbonConfig()
        val savedExcelCfg = repository.getExcelRibbonConfig()
        val savedAutoSave = repository.getAutoSaveEnabled()
        val savedDefaultPaper = repository.getDefaultPaperTheme()
        _uiState.update {
            it.copy(
                isDarkTheme = savedDark,
                glossyPolymorphic = savedGlossy,
                themePalette = savedPalette,
                ribbonLayoutMode = savedLayout,
                ribbonDockPosition = savedDockPos,
                wordRibbonConfig = savedWordCfg,
                excelRibbonConfig = savedExcelCfg,
                autoSaveEnabled = savedAutoSave,
                defaultPaperTheme = savedDefaultPaper
            )
        }

        // Seed starter templates on first launch and load initial file listings
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureStarterWorkspace()
            refreshFilesSync()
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
        val recents = repository.listAllRecentFiles()
        val entries = repository.listFolderContents(folder)
        val folders = repository.listAllFolders()
        _uiState.update {
            it.copy(
                recentFiles = recents,
                folderEntries = entries,
                allFolders = folders
            )
        }
    }

    // Toggles between Dark and Light polarity (preserves Glossy Polymorphic state) and persists preference
    fun toggleDarkTheme() {
        val next = !_uiState.value.isDarkTheme
        repository.setIsDarkTheme(next)
        _uiState.update { it.copy(isDarkTheme = next) }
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

    // Selects one of the 4 Solid or 4 Gradient crystal theme palettes and persists preference
    fun setThemePalette(palette: AppThemePalette) {
        repository.setThemePaletteId(palette.name)
        _uiState.update { it.copy(themePalette = palette) }
    }

    // Switches between Essential (clean beginner tools) and Advanced (full MS Office menu tree)
    fun setRibbonLayoutMode(mode: RibbonLayoutMode) {
        repository.setRibbonLayoutMode(mode.name)
        val mapped = if (mode == RibbonLayoutMode.ADVANCED) WorkspaceRibbonMode.PRO else WorkspaceRibbonMode.ESSENTIAL
        val nextWord = _uiState.value.wordRibbonConfig.withMode(mapped)
        val nextExcel = _uiState.value.excelRibbonConfig.withMode(mapped)
        repository.setWordRibbonConfig(nextWord)
        repository.setExcelRibbonConfig(nextExcel)
        _uiState.update {
            it.copy(ribbonLayoutMode = mode, wordRibbonConfig = nextWord, excelRibbonConfig = nextExcel)
        }
    }

    // Switches Hybrid Ribbon dock position between TOP (Desktop WorkSuite) and BOTTOM (Thumb Zone)
    fun setRibbonDockPosition(position: RibbonDockPosition) {
        repository.setRibbonDockPosition(position)
        _uiState.update { it.copy(ribbonDockPosition = position) }
    }

    fun toggleRibbonDockPosition() {
        setRibbonDockPosition(_uiState.value.ribbonDockPosition.toggled())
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

    // Sets the preferred default paper theme applied to newly created Word documents and persists preference
    fun setDefaultPaperTheme(theme: PaperTheme) {
        repository.setDefaultPaperTheme(theme)
        _uiState.update { it.copy(defaultPaperTheme = theme) }
    }

    // Switches the active bottom Home navigation tab (Home or Tools) and returns to the Home shell
    fun selectHomeNav(tab: HomeNavTab) {
        flushActiveTabSave()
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
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repository.createFolder(_uiState.value.currentFolder, name)
            refreshFilesSync()
            _uiState.update { it.copy(statusBanner = if (ok) "Folder created" else "Folder already exists") }
        }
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

    // Imports an external file (.pdf, .docx, .xlsx, .pptx, .csv, .txt) via SAF URI or system Open With intent and opens it immediately
    fun importExternalFile(uri: Uri) {
        handleIncomingIntentUri(uri)
    }

    // Handles an incoming ACTION_VIEW / ACTION_EDIT URI from Android Files, WhatsApp, Gmail, or Downloads
    fun handleIncomingIntentUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val imported = try {
                repository.importFromUri(uri, _uiState.value.currentFolder)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "Open failed: ${e.message ?: "Unsupported file"}") }
                return@launch
            }
            refreshFilesSync()
            if (imported != null) {
                openFileEntry(imported)
                _uiState.update { it.copy(statusBanner = "Opened ${imported.title}") }
            } else {
                _uiState.update { it.copy(statusBanner = "Could not open selected file") }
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

    // Opens a GlobalSearchHit and jumps directly to its matched Excel sheet or PowerPoint slide!
    fun openSearchHit(hit: shree.office.engine.GlobalSearchHit) {
        val entry = hit.entry
        flushActiveTabSave()
        val existing = _uiState.value.openTabs.find { it.fileEntry.path == entry.path }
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
                val dedup = state.openTabs.find { it.fileEntry.path == entry.path }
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
                    state.copy(
                        openTabs = state.openTabs + newTab,
                        activeTabId = newTab.tabId,
                        isViewingEditor = true
                    )
                }
            }
        }
    }

    // Opens a FileEntry in the active window stack (or activates it if already open)
    fun openFileEntry(entry: FileEntry) {
        if (entry.isFolder) {
            val nextFolder = if (_uiState.value.currentFolder.isEmpty()) entry.name else "${_uiState.value.currentFolder}/${entry.name}"
            openFolder(nextFolder)
            return
        }
        flushActiveTabSave()
        val existing = _uiState.value.openTabs.find { it.fileEntry.path == entry.path }
        if (existing != null) {
            _uiState.update { it.copy(activeTabId = existing.tabId, isViewingEditor = true) }
            return
        }
        val type = entry.type ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val f = File(entry.path)
            val newTab = when (type) {
                OfficeFileType.DOC -> OpenTab(fileEntry = entry, type = type, docDocument = repository.loadDoc(f))
                OfficeFileType.SHEET -> OpenTab(fileEntry = entry, type = type, sheetWorkbook = repository.loadSheet(f))
                OfficeFileType.SLIDE -> OpenTab(fileEntry = entry, type = type, slideDeck = repository.loadSlideDeck(f))
                OfficeFileType.PDF -> OpenTab(fileEntry = entry, type = type)
            }
            _uiState.update { state ->
                val dedup = state.openTabs.find { it.fileEntry.path == entry.path }
                if (dedup != null) {
                    state.copy(activeTabId = dedup.tabId, isViewingEditor = true)
                } else {
                    state.copy(
                        openTabs = state.openTabs + newTab,
                        activeTabId = newTab.tabId,
                        isViewingEditor = true
                    )
                }
            }
        }
    }

    // Activates a specific open window from the bottom-left roll-up window stack
    fun selectTab(tabId: String) {
        if (tabId == _uiState.value.activeTabId && _uiState.value.isViewingEditor) return
        flushActiveTabSave()
        _uiState.update { it.copy(activeTabId = tabId, isViewingEditor = true) }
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

    // Saves the currently active document window immediately and notifies the user
    fun saveActiveTab() {
        val tab = _uiState.value.activeTab ?: return
        pendingSaveJobs.remove(tab.tabId)?.cancel()
        persistTabImmediately(tab, refreshAfter = true)
        _uiState.update { state ->
            state.copy(
                openTabs = state.openTabs.map { if (it.tabId == tab.tabId) it.copy(isDirty = false) else it },
                statusBanner = "Saved ${tab.fileEntry.title}"
            )
        }
    }

    // Exports and shares the active window in DOCX, XLSX, PPTX, CSV, or PDF format with smooth non-blocking progress
    fun exportActiveTab(format: String) {
        val tab = _uiState.value.activeTab ?: return
        pendingSaveJobs.remove(tab.tabId)?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(exportingLabel = "Converting ${tab.fileEntry.title} to ${format.uppercase()}...") }
            try {
                persistTabSync(tab)
                repository.exportAndShare(tab, format)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "Export failed: ${e.message}") }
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

    // Renames the currently active document from the File Backstage ribbon tab
    fun renameActiveTab(newTitle: String) {
        val tab = _uiState.value.activeTab ?: return
        renameEntry(tab.fileEntry, newTitle)
    }

    // ========================================================================
    // DOCUMENT / WORKBOOK / DECK MUTATIONS WITH ZERO-LAG DEBOUNCED AUTO-SAVE
    // ========================================================================

    // Updates the active DocDocument, pushing the previous snapshot onto its bounded undo stack and scheduling debounced save
    fun updateActiveDoc(recordUndo: Boolean = true, transform: (DocDocument) -> DocDocument) {
        val tabId = _uiState.value.activeTabId ?: return
        var updatedTab: OpenTab? = null
        _uiState.update { state ->
            val nextTabs = state.openTabs.map { tab ->
                if (tab.tabId == tabId && tab.docDocument != null && !tab.docDocument.hasLoadError) {
                    val prev = tab.docDocument
                    val nextDoc = transform(prev)
                    if (nextDoc == prev) tab
                    else {
                        val nextUndo = if (recordUndo) (tab.undoStack + prev).takeLast(MAX_HISTORY) else tab.undoStack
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
        updatedTab?.let { scheduleDebouncedSave(it) }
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
                            tab.copy(docDocument = prevDoc, isDirty = true, undoStack = newUndo, redoStack = tab.redoStack + cur).also { restoredTab = it }
                        }
                        OfficeFileType.SHEET -> {
                            val cur = tab.sheetWorkbook ?: return@map tab
                            val prevWb = previous as? SheetWorkbook ?: return@map tab
                            tab.copy(sheetWorkbook = prevWb, isDirty = true, undoStack = newUndo, redoStack = tab.redoStack + cur).also { restoredTab = it }
                        }
                        OfficeFileType.SLIDE -> {
                            val cur = tab.slideDeck ?: return@map tab
                            val prevDeck = previous as? SlideDeck ?: return@map tab
                            tab.copy(slideDeck = prevDeck, isDirty = true, undoStack = newUndo, redoStack = tab.redoStack + cur).also { restoredTab = it }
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
                            tab.copy(docDocument = nextDoc, isDirty = true, undoStack = tab.undoStack + cur, redoStack = newRedo).also { restoredTab = it }
                        }
                        OfficeFileType.SHEET -> {
                            val cur = tab.sheetWorkbook ?: return@map tab
                            val nextWb = nextItem as? SheetWorkbook ?: return@map tab
                            tab.copy(sheetWorkbook = nextWb, isDirty = true, undoStack = tab.undoStack + cur, redoStack = newRedo).also { restoredTab = it }
                        }
                        OfficeFileType.SLIDE -> {
                            val cur = tab.slideDeck ?: return@map tab
                            val nextDeck = nextItem as? SlideDeck ?: return@map tab
                            tab.copy(slideDeck = nextDeck, isDirty = true, undoStack = tab.undoStack + cur, redoStack = newRedo).also { restoredTab = it }
                        }
                        OfficeFileType.PDF -> tab
                    }
                } else tab
            }
            state.copy(openTabs = nextTabs)
        }
        restoredTab?.let { scheduleDebouncedSave(it) }
    }

    // Schedules a debounced background write so rapid typing never causes disk or GC lag
    private fun scheduleDebouncedSave(tab: OpenTab) {
        if (!_uiState.value.autoSaveEnabled) return
        pendingSaveJobs[tab.tabId]?.cancel()
        pendingSaveJobs[tab.tabId] = viewModelScope.launch(Dispatchers.IO) {
            delay(AUTOSAVE_DEBOUNCE_MS)
            val latestTab = _uiState.value.openTabs.find { it.tabId == tab.tabId } ?: return@launch
            persistTabSync(latestTab)
            _uiState.update { state ->
                state.copy(openTabs = state.openTabs.map { if (it.tabId == latestTab.tabId) it.copy(isDirty = false) else it })
            }
            pendingSaveJobs.remove(tab.tabId)
        }
    }

    // Immediately flushes any pending debounced write for the active tab (called on tab switch or returning Home)
    private fun flushActiveTabSave() {
        val active = _uiState.value.activeTab ?: return
        val pending = pendingSaveJobs.remove(active.tabId)
        if (pending != null || active.isDirty) {
            pending?.cancel()
            persistTabImmediately(active, refreshAfter = false)
            _uiState.update { state ->
                state.copy(openTabs = state.openTabs.map { if (it.tabId == active.tabId) it.copy(isDirty = false) else it })
            }
        }
    }

    // Writes an OpenTab to disk immediately on Dispatchers.IO
    private fun persistTabImmediately(tab: OpenTab, refreshAfter: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            persistTabSync(tab)
            if (refreshAfter) refreshFilesSync()
        }
    }

    // Synchronously flushes an OpenTab to disk while skipping unparsed DOCX recovery tabs
    private fun persistTabSync(tab: OpenTab) {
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

    override fun onCleared() {
        globalSearchJob?.cancel()
        pendingSaveJobs.values.forEach { it.cancel() }
        pendingSaveJobs.clear()
        val dirtyTabs = _uiState.value.openTabs.filter { it.isDirty }
        if (dirtyTabs.isNotEmpty()) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                dirtyTabs.forEach { tab -> runCatching { persistTabSync(tab) } }
            }
        }
        super.onCleared()
    }
}
