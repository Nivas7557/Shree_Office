package shree.office.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import shree.office.R
import shree.office.engine.GlobalSearchHit
import shree.office.engine.SearchEngine
import shree.office.engine.SearchOptions
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.ui.components.BubbleDirection
import shree.office.ui.components.BubbleOption
import shree.office.ui.components.ContextualBubbleMenu
import shree.office.ui.components.LocalGlassPopupsEnabled
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.gpu120HzScrollLayer
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.springPressScale
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.suiteIcon
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import shree.office.viewmodel.FileSortMode
import shree.office.viewmodel.HomeSubView
import shree.office.viewmodel.OfficeUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Modern thumb-zoned Home Hub keeping the document canvas spacious while placing Search, Import, Filters, Sort & View Switcher within thumb reach
@Composable
fun HomeScreen(
    state: OfficeUiState,
    onSelectSubView: (HomeSubView) -> Unit,
    onResumeActiveTab: () -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSearchRegex: () -> Unit,
    onToggleSearchCase: () -> Unit,
    onOpenSearchHit: (GlobalSearchHit) -> Unit,
    onTypeFilterChange: (OfficeFileType?) -> Unit,
    onTogglePinnedOnly: () -> Unit,
    onSortModeChange: (FileSortMode) -> Unit,
    onImportClick: () -> Unit,
    onOpenFile: (FileEntry) -> Unit,
    onTogglePin: (FileEntry) -> Unit,
    onRenameFile: (FileEntry, String) -> Unit,
    onDuplicateFile: (FileEntry) -> Unit,
    onDeleteFile: (FileEntry) -> Unit,
    onOpenFolder: (String) -> Unit,
    onNavigateUpFolder: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onMoveFile: (FileEntry, String) -> Unit,
    onExportPdfShare: (FileEntry) -> Unit,
    onSavePdfToDevice: (FileEntry) -> Unit,
    onCloseOpenTab: ((String) -> Unit)? = null,
    onCloseAllTabs: (() -> Unit)? = null,
    onPreviewPdf: ((FileEntry) -> Unit)? = null,
    onRemoveFromRecents: (FileEntry) -> Unit = {},
    onClearAllRecents: (Boolean) -> Unit = {},
    onRestoreAllRecents: () -> Unit = {},
    onSetMaxRecentFiles: (Int) -> Unit = {},
    onAddMountedTreeUri: (String) -> Unit = {},
    onRemoveMountedTreeUri: (String) -> Unit = {},
    onRefreshStorage: () -> Unit = {},
    onOpenExternalUri: (android.net.Uri) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameText by remember { mutableStateOf("") }
    var pendingRemovalEntry by remember { mutableStateOf<FileEntry?>(null) }
    var pendingRemovalDeleteStorage by remember { mutableStateOf(false) }
    var showClearRecentsConfirm by remember { mutableStateOf(false) }
    var clearRecentsDeleteStorage by remember { mutableStateOf(false) }
    var showOpenTabsOverlay by remember { mutableStateOf(false) }
    val recentListState = rememberLazyListState()
    val filesListState = rememberLazyListState()
    val compiledSearch = remember(state.searchQuery, state.searchUseRegex, state.searchMatchCase) {
        if (state.searchQuery.isBlank()) null
        else SearchEngine.compile(
            SearchOptions(
                query = state.searchQuery.trim(),
                useRegex = state.searchUseRegex,
                matchCase = state.searchMatchCase
            )
        )
    }

    BackHandler(enabled = showOpenTabsOverlay) {
        showOpenTabsOverlay = false
    }

    val filteredFiles = remember(state.recentFiles, state.searchQuery, state.typeFilter, state.pinnedOnly, state.sortMode) {
        val base = state.recentFiles.filter { entry ->
            val matchQuery = state.searchQuery.isBlank() ||
                entry.title.contains(state.searchQuery, ignoreCase = true) ||
                entry.relativeFolder.contains(state.searchQuery, ignoreCase = true)
            val matchType = state.typeFilter == null || entry.type == state.typeFilter
            val matchPin = !state.pinnedOnly || entry.isPinned
            matchQuery && matchType && matchPin
        }
        when (state.sortMode) {
            FileSortMode.DATE_DESC -> base.sortedWith(compareByDescending<FileEntry> { it.isPinned }.thenByDescending { it.lastModified })
            FileSortMode.NAME_ASC -> base.sortedBy { it.title.lowercase() }
            FileSortMode.SIZE_DESC -> base.sortedByDescending { it.sizeBytes }
            FileSortMode.TYPE -> base.sortedBy { it.type?.ordinal ?: 99 }
        }
    }

    val counts = remember(state.recentFiles) {
        OfficeFileType.entries.associateWith { type -> state.recentFiles.count { it.type == type } }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 66.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val hPad = (maxWidth * 0.045f).coerceIn(14.dp, 28.dp)

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = 780.dp)
        ) {
            // Clean architectural header with brand mark, live counts, and active-tabs resume pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.primary.copy(alpha = 0.22f),
                                    (state.themePalette.swatchStops.lastOrNull() ?: colors.primary).copy(alpha = 0.16f)
                                )
                            )
                        )
                        .border(0.8.dp, crystal.hairlineBorder, RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_shree_office_mark),
                        contentDescription = "Shree Office Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Shree Office",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        color = colors.onBackground
                    )
                    Text(
                        text = "${state.recentFiles.size} documents • ${state.allFolders.size} folders",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            // Main Content Canvas (Files & Open Sessions)
            AnimatedContent(
                targetState = state.homeSubView,
                transitionSpec = {
                    val forward = targetState == HomeSubView.FILES
                    MotionTokens.horizontalTabEnter(forward).togetherWith(MotionTokens.horizontalTabExit(forward))
                },
                modifier = Modifier.weight(1f).fillMaxWidth().gpuAcceleratedLayer(),
                label = "home_subview_spring"
            ) { subView ->
                if (subView == HomeSubView.FILES) {
                    FileManagerScreen(
                        state = state,
                        embeddedInHome = true,
                        listState = filesListState,
                        onOpenEntry = onOpenFile,
                        onOpenFolder = onOpenFolder,
                        onNavigateUp = onNavigateUpFolder,
                        onCreateFolder = onCreateFolder,
                        onImportClick = onImportClick,
                        onTogglePin = onTogglePin,
                        onRename = onRenameFile,
                        onDuplicate = onDuplicateFile,
                        onMove = onMoveFile,
                        onExportPdfShare = onExportPdfShare,
                        onSavePdfToDevice = onSavePdfToDevice,
                        onPreviewPdf = onPreviewPdf,
                        onDelete = onDeleteFile,
                        onAddMountedTreeUri = onAddMountedTreeUri,
                        onRemoveMountedTreeUri = onRemoveMountedTreeUri,
                        onRefreshStorage = onRefreshStorage,
                        onOpenExternalUri = onOpenExternalUri
                    )
                } else {
                    val dotColor = crystal.hairlineBorder.copy(alpha = if (crystal.isDark) 0.55f else 0.75f)
                    LazyColumn(
                        state = recentListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        // Compact Recents header bar with Clear & Restore controls
                        item(key = "recents_header_bar", contentType = "recents_header") {
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = hPad)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "RECENT (${filteredFiles.size}/${state.maxRecentFiles})",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (state.hiddenRecentsCount > 0) {
                                            Text(
                                                text = "Restore (${state.hiddenRecentsCount})",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.primary,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { onRestoreAllRecents() }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                                    .testTag("home_restore_recents_btn")
                                            )
                                        }
                                        if (filteredFiles.isNotEmpty()) {
                                            Text(
                                                text = "Clear",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = OfficeTokens.DangerRed,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clickable {
                                                        clearRecentsDeleteStorage = false
                                                        showClearRecentsConfirm = true
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                                    .testTag("home_clear_recents_btn")
                                            )
                                        }
                                    }
                                }
                                HomeDottedDivider(color = dotColor)
                            }
                        }

                        // Global Full-Text Search Matches
                        if (compiledSearch != null && (state.globalSearchHits.isNotEmpty() || state.isGlobalSearching)) {
                            val compiled = compiledSearch
                            item(key = "global_hits_header", contentType = "header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (state.isGlobalSearching) "SEARCHING DOCUMENTS..." else "CONTENT MATCHES (${state.globalSearchHits.size})",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp,
                                        color = colors.primary
                                    )
                                    if (state.isGlobalSearching) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                }
                            }
                            items(state.globalSearchHits, key = { it.id }, contentType = { "global_hit" }) { hit ->
                                val accent = suiteAccentColor(hit.entry.type ?: OfficeFileType.DOC)
                                val snippet = remember(hit.snippet, state.searchQuery, state.searchUseRegex, state.searchMatchCase) {
                                    SearchEngine.buildHighlightedString(
                                        text = hit.snippet,
                                        compiled = compiled,
                                        highlightBg = OfficeTokens.FolderAmber.copy(alpha = 0.42f),
                                        highlightInk = colors.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad, vertical = 4.dp)
                                        .gpu120HzScrollLayer()
                                        .crystalSurface(shape = RoundedCornerShape(16.dp), accentTint = accent)
                                        .clickable { onOpenSearchHit(hit) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("global_hit_${hit.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(suiteIcon(hit.entry.type ?: OfficeFileType.DOC), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(hit.entry.title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                            Text(hit.locationLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFamily = JetBrainsMonoFamily, color = accent)
                                        }
                                        Text(snippet, fontSize = 11.5.sp, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text("${hit.matchCount}×", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
                                }
                            }
                        }

                        // Sleek Compact Flat Document List separated by subtle dotted lines
                        if (filteredFiles.isEmpty()) {
                            item(key = "empty_state", contentType = "empty") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad, vertical = 28.dp)
                                        .padding(horizontal = 24.dp, vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = colors.primary, modifier = Modifier.size(28.dp))
                                    }
                                    Text(
                                        text = if (state.hiddenRecentsCount > 0) "Recent list is cleared" else "No matching documents",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (state.hiddenRecentsCount > 0) {
                                            "Files stay safely in Folders. Tap Restore above to bring them back."
                                        } else {
                                            "Tap + New below to create Docs, Sheets, Slides or adjust filters."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                    if (state.hiddenRecentsCount > 0) {
                                        TextButton(onClick = onRestoreAllRecents) {
                                            Text("Restore Hidden Files (${state.hiddenRecentsCount})", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(filteredFiles, key = { _, e -> e.path }, contentType = { _, _ -> "file_row" }) { idx, entry ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad)
                                ) {
                                    HomeCompactRecentRow(
                                        entry = entry,
                                        onOpen = { onOpenFile(entry) },
                                        onTogglePin = { onTogglePin(entry) },
                                        onRename = { renameTarget = entry; renameText = entry.title },
                                        onDuplicate = { onDuplicateFile(entry) },
                                        onExportPdfShare = { onExportPdfShare(entry) },
                                        onSavePdfToDevice = { onSavePdfToDevice(entry) },
                                        onPreviewPdf = { onPreviewPdf?.invoke(entry) },
                                        onRemoveFromRecents = {
                                            pendingRemovalEntry = entry
                                            pendingRemovalDeleteStorage = false
                                        },
                                        onDelete = {
                                            pendingRemovalEntry = entry
                                            pendingRemovalDeleteStorage = true
                                        }
                                    )
                                    if (idx < filteredFiles.lastIndex) {
                                        HomeDottedDivider(
                                            color = dotColor,
                                            modifier = Modifier.padding(start = 42.dp, end = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Thumb Zone Dock: Filters + Search & Import + Segmented Recent/Folders Switcher
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                AnimatedVisibility(
                    visible = state.homeSubView == HomeSubView.RECENT,
                    enter = MotionTokens.dockEnter(),
                    exit = MotionTokens.dockExit(),
                    modifier = Modifier.fillMaxWidth().gpuAcceleratedLayer()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Sleek flat filter & sort pill strip within thumb reach
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = hPad),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HomeEditorialFilterPill(
                                label = "All ${state.recentFiles.size}",
                                selected = state.typeFilter == null && !state.pinnedOnly,
                                accent = colors.primary,
                                onClick = { onTypeFilterChange(null) }
                            )
                            HomeEditorialFilterPill(
                                label = "Pinned",
                                icon = Icons.Default.PushPin,
                                selected = state.pinnedOnly,
                                accent = colors.primary,
                                onClick = onTogglePinnedOnly
                            )
                            OfficeFileType.entries.forEach { t ->
                                val cnt = counts[t] ?: 0
                                HomeEditorialFilterPill(
                                    label = "${t.shortBadge} $cnt",
                                    icon = suiteIcon(t),
                                    selected = state.typeFilter == t,
                                    accent = suiteAccentColor(t),
                                    onClick = { onTypeFilterChange(if (state.typeFilter == t) null else t) }
                                )
                            }
                            var sortBubbleOpen by remember { mutableStateOf(false) }
                            Box {
                                HomeEditorialFilterPill(
                                    label = "${state.sortMode.label} ▴",
                                    icon = Icons.AutoMirrored.Filled.Sort,
                                    selected = false,
                                    accent = colors.primary,
                                    onClick = { sortBubbleOpen = true }
                                )
                                ContextualBubbleMenu(
                                    expanded = sortBubbleOpen,
                                    onDismissRequest = { sortBubbleOpen = false },
                                    title = "Sort Files",
                                    direction = BubbleDirection.ROLL_UP,
                                    accentColor = colors.primary,
                                    options = FileSortMode.entries.map { mode ->
                                        BubbleOption(
                                            label = mode.label,
                                            selected = state.sortMode == mode,
                                            onClick = { onSortModeChange(mode) }
                                        )
                                    }
                                )
                            }
                        }

                        // Unified sleek tonal Search bar (Regex .*, Match Case Aa) + integrated Import button
                        val searchBg = if (crystal.isDark) Color.White.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.80f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = hPad)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(searchBg)
                                .border(
                                    width = 0.55.dp,
                                    color = if (state.globalSearchError != null) OfficeTokens.DangerRed else crystal.hairlineBorder,
                                    shape = RoundedCornerShape(15.dp)
                                )
                                .padding(start = 12.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (state.searchQuery.isEmpty()) {
                                    Text(
                                        text = if (state.searchUseRegex) "Regex search..." else "Search docs, sheets, slides...",
                                        fontSize = 13.sp,
                                        color = colors.onSurfaceVariant.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = state.searchQuery,
                                    onValueChange = onSearchChange,
                                    singleLine = true,
                                    cursorBrush = SolidColor(colors.primary),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, color = colors.onSurface),
                                    modifier = Modifier.fillMaxWidth().testTag("home_search_field")
                                )
                            }
                            HomeSearchToggle(".*", state.searchUseRegex, "Toggle Regex", "home_search_regex_btn", onToggleSearchRegex)
                            HomeSearchToggle("Aa", state.searchMatchCase, "Toggle Case", "home_search_case_btn", onToggleSearchCase)
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear Search", tint = colors.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                }
                            }
                            Box(modifier = Modifier.width(0.6.dp).height(22.dp).background(crystal.hairlineBorder))
                            IconButton(
                                onClick = onImportClick,
                                modifier = Modifier.testTag("home_import_btn")
                            ) {
                                Icon(
                                    Icons.Default.UploadFile,
                                    contentDescription = "Import Office or PDF File",
                                    tint = colors.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        if (state.globalSearchError != null) {
                            Text(
                                text = "Regex error: ${state.globalSearchError}",
                                fontSize = 11.sp,
                                color = OfficeTokens.DangerRed,
                                modifier = Modifier.padding(horizontal = hPad + 8.dp)
                            )
                        }
                    }
                }

                // Bottom dock row: Opened Files icon (left of Recent) + Segmented Pill Switcher (Recent | Folders)
                val switcherBg = if (crystal.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.045f)
                val hasOpenTabs = state.openTabs.isNotEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Opened Files icon anchored directly to the left of Recent
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                if (showOpenTabsOverlay || hasOpenTabs) {
                                    colors.primary.copy(alpha = if (showOpenTabsOverlay) 0.24f else 0.13f)
                                } else switcherBg
                            )
                            .border(
                                width = if (showOpenTabsOverlay) 1.1.dp else 0.6.dp,
                                color = if (showOpenTabsOverlay) colors.primary else crystal.hairlineBorder,
                                shape = RoundedCornerShape(15.dp)
                            )
                            .clickable(enabled = hasOpenTabs) {
                                showOpenTabsOverlay = !showOpenTabsOverlay
                            }
                            .testTag("home_opened_files_dock_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = if (hasOpenTabs) "Opened files (${state.openTabs.size})" else "No opened files",
                            tint = if (hasOpenTabs) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(21.dp)
                        )
                        if (hasOpenTabs) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 5.dp, end = 5.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${state.openTabs.size}",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.onPrimary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(15.dp))
                            .background(switcherBg)
                            .border(0.55.dp, crystal.hairlineBorder, RoundedCornerShape(15.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        HomeSubView.entries.forEach { sub ->
                            val selected = state.homeSubView == sub
                            val pillColor by animateColorAsState(
                                targetValue = if (selected) {
                                    if (crystal.isDark) colors.primary.copy(alpha = 0.24f) else Color.White
                                } else Color.Transparent,
                                animationSpec = spring(stiffness = 500f),
                                label = "subview_pill_bg"
                            )
                            val tintColor by animateColorAsState(
                                targetValue = if (selected) colors.primary else colors.onSurfaceVariant,
                                animationSpec = spring(stiffness = 500f),
                                label = "subview_pill_tint"
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(pillColor)
                                    .then(
                                        if (selected && !crystal.isDark) {
                                            Modifier.border(0.6.dp, crystal.hairlineBorder, RoundedCornerShape(12.dp))
                                        } else Modifier
                                    )
                                    .clickable {
                                        showOpenTabsOverlay = false
                                        onSelectSubView(sub)
                                    }
                                    .padding(vertical = 8.dp)
                                    .testTag("home_sub_${sub.name.lowercase()}"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (sub == HomeSubView.RECENT) Icons.Default.History else Icons.Default.FolderOpen,
                                    contentDescription = sub.label,
                                    tint = tintColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = sub.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.onBackground else colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Smooth GPU-accelerated bottom-to-top left-anchored overlapping list overlay for active/minimized open tabs
        val overlayVisible = showOpenTabsOverlay && state.openTabs.isNotEmpty()
        AnimatedVisibility(
            visible = overlayVisible,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(120)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(crystal.scrimColor(if (crystal.isDark) 0.50f else 0.25f))
                    .clickable { showOpenTabsOverlay = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = crystal.popoverBg,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, crystal.hairlineBorder),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .animateEnterExit(
                            enter = MotionTokens.rollupEnter(pivotY = 1f, pivotX = 0.2f),
                            exit = MotionTokens.rollupExit(pivotY = 1f, pivotX = 0.2f)
                        )
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 440.dp)
                        .padding(bottom = 76.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Header with Title, Clear All, and Dismiss 'X'
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Layers,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "OPEN TABS (${state.openTabs.size}/${state.maxOpenTabs})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = colors.onSurface
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (onCloseAllTabs != null && state.openTabs.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            showOpenTabsOverlay = false
                                            onCloseAllTabs()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            "Clear All",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OfficeTokens.DangerRed
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showOpenTabsOverlay = false }
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Close overlay",
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        val overlayDotColor = crystal.hairlineBorder.copy(alpha = if (crystal.isDark) 0.55f else 0.72f)
                        HomeDottedDivider(color = overlayDotColor)

                        // Plain borderless list of open tabs separated by dotted lines
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            itemsIndexed(state.openTabs, key = { _, t -> t.tabId }) { idx, tab ->
                                val accent = suiteAccentColor(tab.type)
                                val isActive = tab.tabId == state.activeTabId
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (isActive) accent.copy(alpha = if (crystal.isDark) 0.11f else 0.07f)
                                                else Color.Transparent
                                            )
                                            .clickable {
                                                showOpenTabsOverlay = false
                                                onSelectOpenTab(tab.tabId)
                                            }
                                            .padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.5.dp)
                                                .height(18.dp)
                                                .clip(CircleShape)
                                                .background(if (isActive) accent else Color.Transparent)
                                        )
                                        Icon(
                                            suiteIcon(tab.type),
                                            contentDescription = tab.type.displayName,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tab.fileEntry.title,
                                                fontSize = 13.sp,
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                                color = colors.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(tab.type.shortBadge)
                                                    if (tab.isSleeping) append(" • Sleeping")
                                                    else if (isActive) append(" • Active")
                                                    else append(" • Minimized")
                                                },
                                                fontSize = 10.5.sp,
                                                color = if (tab.isSleeping) OfficeTokens.FolderAmber else colors.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onCloseOpenTab?.invoke(tab.tabId)
                                                if (state.openTabs.size <= 1) {
                                                    showOpenTabsOverlay = false
                                                }
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Close ${tab.fileEntry.title}",
                                                tint = colors.onSurfaceVariant.copy(alpha = 0.75f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (idx < state.openTabs.lastIndex) {
                                        HomeDottedDivider(
                                            color = overlayDotColor,
                                            modifier = Modifier.padding(start = 28.dp, end = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("New name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    renameTarget?.let { onRenameFile(it, renameText) }
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Confirmation Dialog for Remove from Recents / Delete File with "Delete file from storage also" toggle & Warning Disclaimer
    val removalEntry = pendingRemovalEntry
    if (removalEntry != null) {
        AlertDialog(
            onDismissRequest = { pendingRemovalEntry = null },
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            icon = {
                Icon(
                    imageVector = if (pendingRemovalDeleteStorage) Icons.Default.WarningAmber else Icons.Default.HistoryToggleOff,
                    contentDescription = null,
                    tint = if (pendingRemovalDeleteStorage) OfficeTokens.DangerRed else colors.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = if (pendingRemovalDeleteStorage) "Delete File from Storage?" else "Remove from Recents?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "\"${removalEntry.title}\" (${removalEntry.relativeFolder.ifBlank { "My Files" }})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (pendingRemovalDeleteStorage) OfficeTokens.DangerRed.copy(alpha = 0.08f)
                                else colors.surfaceVariant.copy(alpha = 0.45f)
                            )
                            .clickable { pendingRemovalDeleteStorage = !pendingRemovalDeleteStorage }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("home_delete_storage_checkbox_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = pendingRemovalDeleteStorage,
                            onCheckedChange = { pendingRemovalDeleteStorage = it },
                            colors = CheckboxDefaults.colors(checkedColor = OfficeTokens.DangerRed),
                            modifier = Modifier.testTag("home_delete_storage_checkbox")
                        )
                        Text(
                            text = "Delete file from storage also",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (pendingRemovalDeleteStorage) OfficeTokens.DangerRed else colors.onSurface
                        )
                    }
                    if (pendingRemovalDeleteStorage) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(OfficeTokens.DangerRed.copy(alpha = 0.11f))
                                .border(0.7.dp, OfficeTokens.DangerRed.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = OfficeTokens.DangerRed,
                                modifier = Modifier.size(16.dp).padding(top = 1.dp)
                            )
                            Text(
                                text = "Warning Disclaimer: Permanently deletes this file from app/device storage and removes it from Folders and open tabs. This cannot be undone or recovered.",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = OfficeTokens.DangerRed
                            )
                        }
                    } else {
                        Text(
                            text = "Removes only from Recents. Your file remains safe in Folders and can be restored from Settings.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pendingRemovalDeleteStorage) {
                            onDeleteFile(removalEntry)
                        } else {
                            onRemoveFromRecents(removalEntry)
                        }
                        pendingRemovalEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (pendingRemovalDeleteStorage) OfficeTokens.DangerRed else colors.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("home_confirm_remove_delete_btn")
                ) {
                    Text(
                        text = if (pendingRemovalDeleteStorage) "Delete Permanently" else "Remove",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRemovalEntry = null },
                    modifier = Modifier.testTag("home_cancel_remove_delete_btn")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Confirmation Dialog for Clear All Recents with optional "Delete files from storage also" & Warning Disclaimer
    if (showClearRecentsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearRecentsConfirm = false },
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            icon = {
                Icon(
                    imageVector = if (clearRecentsDeleteStorage) Icons.Default.WarningAmber else Icons.Default.ClearAll,
                    contentDescription = null,
                    tint = if (clearRecentsDeleteStorage) OfficeTokens.DangerRed else colors.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = if (clearRecentsDeleteStorage) "Delete All Files from Storage?" else "Clear Recent Files List?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (clearRecentsDeleteStorage) OfficeTokens.DangerRed.copy(alpha = 0.08f)
                                else colors.surfaceVariant.copy(alpha = 0.45f)
                            )
                            .clickable { clearRecentsDeleteStorage = !clearRecentsDeleteStorage }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("home_clear_delete_storage_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = clearRecentsDeleteStorage,
                            onCheckedChange = { clearRecentsDeleteStorage = it },
                            colors = CheckboxDefaults.colors(checkedColor = OfficeTokens.DangerRed),
                            modifier = Modifier.testTag("home_clear_delete_storage_checkbox")
                        )
                        Text(
                            text = "Delete files from storage also",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (clearRecentsDeleteStorage) OfficeTokens.DangerRed else colors.onSurface
                        )
                    }
                    if (clearRecentsDeleteStorage) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(OfficeTokens.DangerRed.copy(alpha = 0.11f))
                                .border(0.7.dp, OfficeTokens.DangerRed.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = OfficeTokens.DangerRed,
                                modifier = Modifier.size(16.dp).padding(top = 1.dp)
                            )
                            Text(
                                text = "Warning Disclaimer: Permanently deletes ALL documents, spreadsheets, slides, and folders from app storage and closes any open tabs. Deleted files cannot be recovered!",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = OfficeTokens.DangerRed
                            )
                        }
                    } else {
                        Text(
                            text = "Clears entries from Recents only. Files stay safely stored in Folders and can be restored from Settings.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllRecents(clearRecentsDeleteStorage)
                        showClearRecentsConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (clearRecentsDeleteStorage) OfficeTokens.DangerRed else colors.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("home_confirm_clear_recents_btn")
                ) {
                    Text(
                        text = if (clearRecentsDeleteStorage) "Delete All Permanently" else "Clear Recents",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearRecentsConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// Modern frosted file card shared across HomeScreen & FileManagerScreen with 48dp touch targets
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OfficeFileRowCard(
    entry: FileEntry,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: (() -> Unit)? = null,
    onMove: (() -> Unit)? = null,
    onExportPdfShare: (() -> Unit)? = null,
    onSavePdfToDevice: (() -> Unit)? = null,
    onPreviewPdf: (() -> Unit)? = null,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    var menuOpen by remember { mutableStateOf(false) }
    var quickGlanceOpen by remember { mutableStateOf(false) }
    val dateStr = remember(entry.lastModified) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(entry.lastModified))
    }
    val sizeStr = remember(entry.sizeBytes, entry.isFolder, entry.childCount) {
        if (entry.isFolder) "${entry.childCount} items"
        else if (entry.sizeBytes < 1024) "${entry.sizeBytes} B"
        else "${entry.sizeBytes / 1024} KB"
    }
    val accent = if (entry.isFolder) OfficeTokens.FolderAmber else suiteAccentColor(entry.type ?: OfficeFileType.DOC)
    val icon = if (entry.isFolder) Icons.Default.Folder else suiteIcon(entry.type ?: OfficeFileType.DOC)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .springPressScale()
            .crystalSurface(
                shape = RoundedCornerShape(18.dp),
                elevated = entry.isPinned,
                accentTint = if (entry.isPinned) accent else null
            )
            .combinedClickable(
                onClick = onOpen,
                onLongClick = { quickGlanceOpen = true }
            )
            .padding(start = 12.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = if (crystal.isDark) 0.20f else 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = entry.title, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = entry.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (entry.isPinned) {
                    Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = colors.primary, modifier = Modifier.size(13.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = entry.type?.shortBadge ?: "Folder",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
                val metaText = remember(entry.relativeFolder, sizeStr, dateStr) {
                    listOf(entry.relativeFolder, sizeStr, dateStr)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                }
                Text(
                    text = metaText,
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!entry.isFolder && entry.type != OfficeFileType.PDF && onExportPdfShare != null) {
            IconButton(
                onClick = onExportPdfShare,
                modifier = Modifier.testTag("file_quick_pdf_${entry.title}")
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = "Convert ${entry.title} to PDF",
                    tint = OfficeTokens.DangerRed.copy(alpha = 0.88f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (!entry.isFolder && entry.type == OfficeFileType.PDF && onPreviewPdf != null) {
            IconButton(
                onClick = onPreviewPdf,
                modifier = Modifier.testTag("file_quick_preview_${entry.title}")
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = "Quick Preview ${entry.title}",
                    tint = OfficeTokens.DangerRed.copy(alpha = 0.88f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "File options for ${entry.title}", tint = colors.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (!entry.isFolder && entry.type == OfficeFileType.PDF && onPreviewPdf != null) {
                    DropdownMenuItem(
                        text = { Text("Quick Preview (Popup)", fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { Icon(Icons.Default.Visibility, contentDescription = null, tint = OfficeTokens.DangerRed) },
                        onClick = { menuOpen = false; onPreviewPdf() }
                    )
                }
                if (!entry.isFolder && onSavePdfToDevice != null) {
                    DropdownMenuItem(
                        text = { Text("Save as PDF (.pdf)", fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = OfficeTokens.DangerRed) },
                        onClick = { menuOpen = false; onSavePdfToDevice() }
                    )
                }
                if (!entry.isFolder && onExportPdfShare != null) {
                    DropdownMenuItem(
                        text = { Text("Convert & Share PDF") },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = OfficeTokens.DangerRed) },
                        onClick = { menuOpen = false; onExportPdfShare() }
                    )
                }
                if (!entry.isFolder) {
                    DropdownMenuItem(
                        text = { Text(if (entry.isPinned) "Unpin" else "Pin to Top") },
                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                        onClick = { menuOpen = false; onTogglePin() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = { menuOpen = false; onRename() }
                )
                if (!entry.isFolder && onDuplicate != null) {
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                        onClick = { menuOpen = false; onDuplicate() }
                    )
                }
                if (!entry.isFolder && onMove != null) {
                    DropdownMenuItem(
                        text = { Text("Move to Folder") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) },
                        onClick = { menuOpen = false; onMove() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Delete", color = OfficeTokens.DangerRed) },
                    leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = OfficeTokens.DangerRed) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }

    if (quickGlanceOpen) {
        val cardShape = RoundedCornerShape(20.dp)
        val popupFill = if (glassEnabled) crystal.glassPopoverBg else crystal.popoverBg
        val rimBrush = if (glassEnabled) crystal.specularRim else SolidColor(crystal.hairlineBorder)
        Dialog(onDismissRequest = { quickGlanceOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(popupFill)
                    .border(0.85.dp, rimBrush, cardShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = entry.title, tint = accent, modifier = Modifier.size(24.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = entry.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOf(entry.type?.shortBadge ?: "Folder", entry.relativeFolder, sizeStr)
                                .filter { it.isNotBlank() }
                                .joinToString(" • "),
                            fontSize = 11.5.sp,
                            color = colors.onSurfaceVariant
                        )
                        Text(
                            text = "Modified $dateStr",
                            fontSize = 10.5.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickGlancePill(
                        label = "Open",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = { quickGlanceOpen = false; onOpen() }
                    )
                    if (!entry.isFolder) {
                        QuickGlancePill(
                            label = if (entry.isPinned) "Unpin" else "Pin",
                            icon = Icons.Default.PushPin,
                            accent = colors.primary,
                            modifier = Modifier.weight(1f),
                            onClick = { quickGlanceOpen = false; onTogglePin() }
                        )
                    }
                    if (!entry.isFolder && entry.type == OfficeFileType.PDF && onPreviewPdf != null) {
                        QuickGlancePill(
                            label = "Preview",
                            icon = Icons.Default.Visibility,
                            accent = OfficeTokens.DangerRed,
                            modifier = Modifier.weight(1f),
                            onClick = { quickGlanceOpen = false; onPreviewPdf() }
                        )
                    } else if (!entry.isFolder && entry.type != OfficeFileType.PDF && onExportPdfShare != null) {
                        QuickGlancePill(
                            label = "PDF",
                            icon = Icons.Default.PictureAsPdf,
                            accent = OfficeTokens.DangerRed,
                            modifier = Modifier.weight(1f),
                            onClick = { quickGlanceOpen = false; onExportPdfShare() }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickGlancePill(
                        label = "Rename",
                        icon = Icons.Default.Edit,
                        accent = colors.onSurface,
                        modifier = Modifier.weight(1f),
                        onClick = { quickGlanceOpen = false; onRename() }
                    )
                    QuickGlancePill(
                        label = "Delete",
                        icon = Icons.Default.DeleteOutline,
                        accent = OfficeTokens.DangerRed,
                        modifier = Modifier.weight(1f),
                        onClick = { quickGlanceOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickGlancePill(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .springPressScale()
            .clip(RoundedCornerShape(13.dp))
            .background(accent.copy(alpha = 0.13f))
            .border(0.65.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(17.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
    }
}

@Composable
private fun HomeSearchToggle(
    label: String,
    active: Boolean,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics { this.contentDescription = contentDescription }
            .clip(CircleShape)
            .background(if (active) colors.primary.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = JetBrainsMonoFamily,
            color = if (active) colors.primary else colors.onSurfaceVariant
        )
    }
}

@Composable
private fun HomeEditorialFilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    val pillBg by animateColorAsState(
        targetValue = when {
            selected -> accent.copy(alpha = if (crystal.isDark) 0.22f else 0.13f)
            crystal.isDark -> Color.White.copy(alpha = 0.05f)
            else -> Color(0xFF0F172A).copy(alpha = 0.04f)
        },
        animationSpec = spring(stiffness = 500f),
        label = "home_filter_pill_bg"
    )
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .springPressScale()
            .clip(CircleShape)
            .background(pillBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else colors.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else colors.onSurfaceVariant,
            softWrap = false,
            maxLines = 1
        )
    }
}

@Composable
private fun HomeDottedDivider(
    color: Color,
    modifier: Modifier = Modifier
) {
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f) }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        val y = size.height / 2f
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect
        )
    }
}

// Compact borderless flat row for Home Recent files with dotted-line separation and Remove from Recents option
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeCompactRecentRow(
    entry: FileEntry,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onExportPdfShare: () -> Unit,
    onSavePdfToDevice: () -> Unit,
    onPreviewPdf: (() -> Unit)?,
    onRemoveFromRecents: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    var menuOpen by remember { mutableStateOf(false) }
    var quickGlanceOpen by remember { mutableStateOf(false) }

    val dateStr = remember(entry.lastModified) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(entry.lastModified))
    }
    val sizeStr = remember(entry.sizeBytes) {
        if (entry.sizeBytes < 1024) "${entry.sizeBytes} B" else "${entry.sizeBytes / 1024} KB"
    }
    val accent = suiteAccentColor(entry.type ?: OfficeFileType.DOC)
    val icon = suiteIcon(entry.type ?: OfficeFileType.DOC)
    val metaLine = remember(entry.type, entry.relativeFolder, sizeStr, dateStr) {
        listOfNotNull(
            entry.type?.shortBadge,
            entry.relativeFolder.takeIf { it.isNotBlank() },
            sizeStr,
            dateStr
        ).joinToString(" • ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .combinedClickable(
                onClick = onOpen,
                onLongClick = { quickGlanceOpen = true }
            )
            .padding(start = 2.dp, end = 0.dp, top = 7.dp, bottom = 7.dp)
            .testTag("recent_compact_row_${entry.title}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = if (crystal.isDark) 0.16f else 0.11f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = entry.title, tint = accent, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = entry.title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (entry.isPinned) {
                    Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = colors.primary, modifier = Modifier.size(12.dp))
                }
            }
            Text(
                text = metaLine,
                fontSize = 10.5.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (entry.type == OfficeFileType.PDF && onPreviewPdf != null) {
            IconButton(
                onClick = onPreviewPdf,
                modifier = Modifier.testTag("recent_quick_preview_${entry.title}")
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = "Quick Preview ${entry.title}",
                    tint = OfficeTokens.DangerRed.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        } else if (entry.type != OfficeFileType.PDF) {
            IconButton(
                onClick = onExportPdfShare,
                modifier = Modifier.testTag("recent_quick_pdf_${entry.title}")
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = "Convert ${entry.title} to PDF",
                    tint = OfficeTokens.DangerRed.copy(alpha = 0.82f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = "Options for ${entry.title}",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (entry.type == OfficeFileType.PDF && onPreviewPdf != null) {
                    DropdownMenuItem(
                        text = { Text("Quick Preview (Popup)", fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { Icon(Icons.Default.Visibility, contentDescription = null, tint = OfficeTokens.DangerRed) },
                        onClick = { menuOpen = false; onPreviewPdf() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Save as PDF (.pdf)", fontWeight = FontWeight.SemiBold) },
                    leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = OfficeTokens.DangerRed) },
                    onClick = { menuOpen = false; onSavePdfToDevice() }
                )
                DropdownMenuItem(
                    text = { Text("Convert & Share PDF") },
                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = OfficeTokens.DangerRed) },
                    onClick = { menuOpen = false; onExportPdfShare() }
                )
                DropdownMenuItem(
                    text = { Text(if (entry.isPinned) "Unpin" else "Pin to Top") },
                    leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                    onClick = { menuOpen = false; onTogglePin() }
                )
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = { menuOpen = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text("Duplicate") },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                    onClick = { menuOpen = false; onDuplicate() }
                )
                DropdownMenuItem(
                    text = { Text("Remove from Recents") },
                    leadingIcon = { Icon(Icons.Default.HistoryToggleOff, contentDescription = null) },
                    onClick = { menuOpen = false; onRemoveFromRecents() }
                )
                DropdownMenuItem(
                    text = { Text("Delete File", color = OfficeTokens.DangerRed) },
                    leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = OfficeTokens.DangerRed) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }

    if (quickGlanceOpen) {
        val cardShape = RoundedCornerShape(20.dp)
        val popupFill = if (glassEnabled) crystal.glassPopoverBg else crystal.popoverBg
        val rimBrush = if (glassEnabled) crystal.specularRim else SolidColor(crystal.hairlineBorder)
        Dialog(onDismissRequest = { quickGlanceOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(popupFill)
                    .border(0.85.dp, rimBrush, cardShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = entry.title, tint = accent, modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = entry.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(metaLine, fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                }
                HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.5f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickGlancePill(
                        label = "Open",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = { quickGlanceOpen = false; onOpen() }
                    )
                    QuickGlancePill(
                        label = if (entry.isPinned) "Unpin" else "Pin",
                        icon = Icons.Default.PushPin,
                        accent = colors.primary,
                        modifier = Modifier.weight(1f),
                        onClick = { quickGlanceOpen = false; onTogglePin() }
                    )
                    QuickGlancePill(
                        label = "Hide Recent",
                        icon = Icons.Default.HistoryToggleOff,
                        accent = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        onClick = { quickGlanceOpen = false; onRemoveFromRecents() }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickGlancePill(
                        label = "Rename",
                        icon = Icons.Default.Edit,
                        accent = colors.onSurface,
                        modifier = Modifier.weight(1f),
                        onClick = { quickGlanceOpen = false; onRename() }
                    )
                    QuickGlancePill(
                        label = "Delete",
                        icon = Icons.Default.DeleteOutline,
                        accent = OfficeTokens.DangerRed,
                        modifier = Modifier.weight(1f),
                        onClick = { quickGlanceOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}
