package shree.office.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.engine.GlobalSearchHit
import shree.office.engine.SearchEngine
import shree.office.engine.SearchOptions
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.ui.components.BubbleDirection
import shree.office.ui.components.BubbleOption
import shree.office.ui.components.ContextualBubbleMenu
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.gpu120HzScrollLayer
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.suiteIcon
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import shree.office.viewmodel.FileSortMode
import shree.office.viewmodel.HomeSubView
import shree.office.viewmodel.OfficeUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Clean WPS-inspired Home Hub combining Recent documents, lightning-fast Global Regex Search across all local files,
// active window jump pill, contextual bubble sort menu, and Folders toggle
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
    onSavePdfToDevice: (FileEntry) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameText by remember { mutableStateOf("") }

    // Apply search, type/pin filters, and sort order to the recent files list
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

    val crystal = LocalCrystalTheme.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .crystalBackground()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val hPad = (maxWidth * 0.04f).coerceIn(12.dp, 28.dp)

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .widthIn(max = 720.dp)
    ) {
        // Crisp Compact Header + Open Tabs badge + Import action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.primary.copy(alpha = if (crystal.isDark) 0.24f else 0.14f))
                        .border(0.8.dp, colors.primary.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Workspaces, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                }
                Column {
                    Text(
                        text = "Shree Office",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )
                    Text(
                        text = "${state.recentFiles.size} files • ${state.allFolders.size} folders",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (state.openTabs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .crystalSurface(shape = RoundedCornerShape(9.dp), accentTint = colors.primary)
                            .clickable(onClick = onResumeActiveTab)
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("home_resume_windows_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.FilterNone, contentDescription = "Open Windows", tint = colors.primary, modifier = Modifier.size(13.dp))
                        Text(
                            text = "${state.openTabs.size} Open",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                    }
                }
                IconButton(onClick = onImportClick, modifier = Modifier.testTag("home_import_btn")) {
                    Icon(Icons.Default.UploadFile, contentDescription = "Import Office or PDF File", tint = colors.onBackground, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Compact 4-tile Suite Counter & Quick Filter Grid (Word | Excel | PPT | PDF)
        val docCount = remember(state.recentFiles) { state.recentFiles.count { it.type == OfficeFileType.DOC } }
        val xlCount = remember(state.recentFiles) { state.recentFiles.count { it.type == OfficeFileType.SHEET } }
        val pptCount = remember(state.recentFiles) { state.recentFiles.count { it.type == OfficeFileType.SLIDE } }
        val pdfCount = remember(state.recentFiles) { state.recentFiles.count { it.type == OfficeFileType.PDF } }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad)
                .padding(bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple(OfficeFileType.DOC, "Word", docCount),
                Triple(OfficeFileType.SHEET, "Excel", xlCount),
                Triple(OfficeFileType.SLIDE, "Slides", pptCount),
                Triple(OfficeFileType.PDF, "PDF", pdfCount)
            ).forEach { (type, lbl, cnt) ->
                val accent = suiteAccentColor(type)
                val active = state.typeFilter == type && state.homeSubView == HomeSubView.RECENT
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) accent.copy(alpha = 0.20f) else crystal.cardBg)
                        .border(if (active) 1.dp else 0.7.dp, if (active) accent.copy(alpha = 0.65f) else crystal.hairlineBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            onSelectSubView(HomeSubView.RECENT)
                            onTypeFilterChange(if (state.typeFilter == type) null else type)
                        }
                        .padding(horizontal = 7.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(lbl, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (active) accent else colors.onSurfaceVariant, maxLines = 1)
                        Text("$cnt", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    }
                    Icon(suiteIcon(type), contentDescription = lbl, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Sleek compact crystal Recent | Folders Segmented Switcher inside Home
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad)
                .padding(bottom = 6.dp)
                .crystalSurface(shape = RoundedCornerShape(11.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            HomeSubView.entries.forEach { sub ->
                val selected = state.homeSubView == sub
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (selected) {
                                if (crystal.isDark) colors.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.94f)
                            } else Color.Transparent
                        )
                        .border(
                            width = if (selected) 0.8.dp else 0.dp,
                            color = if (selected) colors.primary.copy(alpha = 0.45f) else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelectSubView(sub) }
                        .padding(vertical = 5.dp)
                        .testTag("home_sub_${sub.name.lowercase()}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (sub == HomeSubView.RECENT) Icons.Default.History else Icons.Default.Folder,
                        contentDescription = sub.label,
                        tint = if (selected) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = sub.label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) colors.onSurface else colors.onSurfaceVariant
                    )
                }
            }
        }

        // Hardware-accelerated spring switch between Recent Files and Local Folders File Manager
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
                    onDelete = onDeleteFile
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = hPad),
                contentPadding = PaddingValues(top = 2.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Active Windows quick chips if multiple docs are open in RAM
                if (state.openTabs.isNotEmpty()) {
                    item(key = "active_windows_strip") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.openTabs.forEach { tab ->
                                val accent = suiteAccentColor(tab.type)
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accent.copy(alpha = 0.14f))
                                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .clickable { onSelectOpenTab(tab.tabId) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(suiteIcon(tab.type), contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = tab.fileEntry.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 130.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Global Search Bar with Regex (.*) and Case-Sensitive (Aa) toggles
                item(key = "search_bar", contentType = "search") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = {
                                Text(
                                    text = if (state.searchUseRegex) "Regex search..." else "Search files & content...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 12.5.sp
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = ".*",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = if (state.searchUseRegex) colors.primary else colors.onSurfaceVariant,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(if (state.searchUseRegex) colors.primary.copy(alpha = 0.20f) else Color.Transparent)
                                            .clickable(onClick = onToggleSearchRegex)
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("home_search_regex_btn")
                                    )
                                    Text(
                                        text = "Aa",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = if (state.searchMatchCase) colors.primary else colors.onSurfaceVariant,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(if (state.searchMatchCase) colors.primary.copy(alpha = 0.20f) else Color.Transparent)
                                            .clickable(onClick = onToggleSearchCase)
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("home_search_case_btn")
                                    )
                                    if (state.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchChange("") }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear Search")
                                        }
                                    }
                                }
                            },
                            isError = state.globalSearchError != null,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            shape = RoundedCornerShape(11.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = crystal.cardElevatedBg,
                                unfocusedContainerColor = crystal.cardBg,
                                focusedBorderColor = colors.primary.copy(alpha = 0.70f),
                                unfocusedBorderColor = crystal.hairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("home_search_field")
                        )
                        if (state.globalSearchError != null) {
                            Text(
                                text = "Regex error: ${state.globalSearchError}",
                                fontSize = 11.sp,
                                color = OfficeTokens.DangerRed,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }
                }

                // Instant Global Content Matches across all local Word, Excel & PowerPoint files
                if (state.searchQuery.isNotBlank() && (state.globalSearchHits.isNotEmpty() || state.isGlobalSearching)) {
                    val compiledForHighlight = SearchEngine.compile(
                        SearchOptions(
                            query = state.searchQuery.trim(),
                            useRegex = state.searchUseRegex,
                            matchCase = state.searchMatchCase
                        )
                    )
                    item(key = "global_hits_header", contentType = "header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (state.isGlobalSearching) "SEARCHING ALL LOCAL FILES..." else "CONTENT MATCHES (${state.globalSearchHits.size})",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                color = colors.primary
                            )
                            if (state.isGlobalSearching) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                    items(state.globalSearchHits, key = { it.id }, contentType = { "global_hit" }) { hit ->
                        val accent = suiteAccentColor(hit.entry.type ?: OfficeFileType.DOC)
                        val highlightedSnippet = remember(hit.snippet, state.searchQuery, state.searchUseRegex, state.searchMatchCase) {
                            SearchEngine.buildHighlightedString(
                                text = hit.snippet,
                                compiled = compiledForHighlight,
                                highlightBg = OfficeTokens.FolderAmber.copy(alpha = 0.42f),
                                highlightInk = colors.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .gpu120HzScrollLayer()
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.10f))
                                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .clickable { onOpenSearchHit(hit) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("global_hit_${hit.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = suiteIcon(hit.entry.type ?: OfficeFileType.DOC),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = hit.entry.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text(
                                        text = hit.locationLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = accent
                                    )
                                }
                                Text(
                                    text = highlightedSnippet,
                                    fontSize = 11.5.sp,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${hit.matchCount}×",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    }
                }

                // Compact Suite & Pinned Filter Strip + Contextual Bubble Sort Menu
                item(key = "filter_chips", contentType = "filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allSelected = state.typeFilter == null && !state.pinnedOnly
                        HomeCompactPill(
                            label = "All (${state.recentFiles.size})",
                            selected = allSelected,
                            accent = colors.primary,
                            onClick = { onTypeFilterChange(null) }
                        )
                        HomeCompactPill(
                            label = "Pinned",
                            icon = Icons.Default.PushPin,
                            selected = state.pinnedOnly,
                            accent = colors.primary,
                            onClick = onTogglePinnedOnly
                        )
                        OfficeFileType.entries.forEach { t ->
                            HomeCompactPill(
                                label = t.shortBadge,
                                selected = state.typeFilter == t,
                                accent = suiteAccentColor(t),
                                onClick = { onTypeFilterChange(if (state.typeFilter == t) null else t) }
                            )
                        }
                        var sortBubbleOpen by remember { mutableStateOf(false) }
                        Box {
                            HomeCompactPill(
                                label = "${state.sortMode.label} ▾",
                                icon = Icons.AutoMirrored.Filled.Sort,
                                selected = false,
                                accent = colors.primary,
                                onClick = { sortBubbleOpen = true }
                            )
                            ContextualBubbleMenu(
                                expanded = sortBubbleOpen,
                                onDismissRequest = { sortBubbleOpen = false },
                                title = "Sort Files",
                                direction = BubbleDirection.ROLL_DOWN,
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
                }

                // Recent Files List or Empty State
                if (filteredFiles.isEmpty()) {
                    item(key = "empty_state", contentType = "empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("No matching files", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Tap the + button at bottom-right to create Word, Excel, or PPT.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filteredFiles, key = { it.path }, contentType = { "file_row" }) { entry ->
                        Box(modifier = Modifier.gpu120HzScrollLayer()) {
                            OfficeFileRowCard(
                                entry = entry,
                                onOpen = { onOpenFile(entry) },
                                onTogglePin = { onTogglePin(entry) },
                                onRename = { renameTarget = entry; renameText = entry.title },
                                onDuplicate = { onDuplicateFile(entry) },
                                onExportPdfShare = { onExportPdfShare(entry) },
                                onSavePdfToDevice = { onSavePdfToDevice(entry) },
                                onDelete = { onDeleteFile(entry) }
                            )
                        }
                    }
                }
            }
            }
        }
    }
    }

    // Rename Dialog
    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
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
}

// Reusable rich file card shared between HomeScreen and FileManagerScreen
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
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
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
            .crystalSurface(shape = RoundedCornerShape(13.dp))
            .clickable(onClick = onOpen)
            .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = entry.title, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = colors.primary, modifier = Modifier.size(12.dp))
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = "${entry.type?.shortBadge ?: "Folder"} • ${entry.relativeFolder} • $sizeStr • $dateStr",
                fontSize = 10.5.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Quick 1-tap Convert to PDF button directly on Word, Excel & PowerPoint file cards
        if (!entry.isFolder && entry.type != OfficeFileType.PDF && onExportPdfShare != null) {
            IconButton(
                onClick = onExportPdfShare,
                modifier = Modifier.testTag("file_quick_pdf_${entry.title}")
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = "Convert ${entry.title} to PDF",
                    tint = OfficeTokens.DangerRed.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "File options for ${entry.title}", tint = colors.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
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
}

@Composable
private fun HomeCompactPill(
    label: String,
    selected: Boolean,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(
                when {
                    selected && crystal.isDark -> accent.copy(alpha = 0.24f)
                    selected -> accent.copy(alpha = 0.14f)
                    crystal.isDark -> Color.White.copy(alpha = 0.06f)
                    else -> Color.White.copy(alpha = 0.56f)
                }
            )
            .border(
                width = if (selected) 0.9.dp else 0.7.dp,
                color = if (selected) accent.copy(alpha = 0.65f) else crystal.hairlineBorder,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else colors.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else colors.onSurface,
            maxLines = 1
        )
    }
}
