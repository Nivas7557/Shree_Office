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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.suiteIcon
import shree.office.ui.theme.OfficeTokens
import shree.office.viewmodel.FileSortMode
import shree.office.viewmodel.HomeSubView
import shree.office.viewmodel.OfficeUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Clean WPS-inspired Home Hub combining Recent documents, active window jump pill, search, filters, and Folders toggle
@Composable
fun HomeScreen(
    state: OfficeUiState,
    onSelectSubView: (HomeSubView) -> Unit,
    onResumeActiveTab: () -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onSearchChange: (String) -> Unit,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // Brand Header + Active Windows quick-return pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Shree Office",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
                Text(
                    text = "Word • Excel • PowerPoint",
                    fontSize = 12.sp,
                    color = colors.primary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.openTabs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.16f))
                            .border(1.dp, colors.primary.copy(alpha = 0.5f), CircleShape)
                            .clickable(onClick = onResumeActiveTab)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("home_resume_windows_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.FilterNone, contentDescription = "Open Windows", tint = colors.primary, modifier = Modifier.size(15.dp))
                        Text(
                            text = "${state.openTabs.size} Open",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                    }
                }
                IconButton(onClick = onImportClick, modifier = Modifier.testTag("home_import_btn")) {
                    Icon(Icons.Default.UploadFile, contentDescription = "Import Office File", tint = colors.onBackground)
                }
            }
        }

        // Compact Recent | Folders Segmented Switcher inside Home
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceVariant.copy(alpha = 0.7f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HomeSubView.entries.forEach { sub ->
                val selected = state.homeSubView == sub
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (selected) colors.surface else colors.surface.copy(alpha = 0f))
                        .clickable { onSelectSubView(sub) }
                        .padding(vertical = 8.dp)
                        .testTag("home_sub_${sub.name.lowercase()}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (sub == HomeSubView.RECENT) Icons.Default.History else Icons.Default.Folder,
                        contentDescription = sub.label,
                        tint = if (selected) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = sub.label,
                        fontSize = 13.sp,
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
                        .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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

                // Search Bar
                item(key = "search_bar") {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search Word, Excel, PowerPoint files...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear Search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("home_search_field")
                    )
                }

                // Suite & Pinned Filter Chips + Sort dropdown
                item(key = "filter_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = state.typeFilter == null && !state.pinnedOnly,
                            onClick = { onTypeFilterChange(null) },
                            label = { Text("All (${state.recentFiles.size})") }
                        )
                        FilterChip(
                            selected = state.pinnedOnly,
                            onClick = onTogglePinnedOnly,
                            leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Pinned") }
                        )
                        OfficeFileType.entries.forEach { t ->
                            FilterChip(
                                selected = state.typeFilter == t,
                                onClick = { onTypeFilterChange(if (state.typeFilter == t) null else t) },
                                label = { Text(t.shortBadge) }
                            )
                        }
                        var sortMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            AssistChip(
                                onClick = { sortMenuOpen = true },
                                leadingIcon = { Icon(Icons.Default.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(state.sortMode.label) }
                            )
                            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                FileSortMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode.label) },
                                        onClick = { onSortModeChange(mode); sortMenuOpen = false }
                                    )
                                }
                            }
                        }
                    }
                }

                // Recent Files List or Empty State
                if (filteredFiles.isEmpty()) {
                    item(key = "empty_state") {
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
                    items(filteredFiles, key = { it.path }) { entry ->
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
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = entry.title, tint = accent, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (entry.isPinned) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = colors.primary, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${entry.type?.shortBadge ?: "Folder"} • ${entry.relativeFolder} • $sizeStr • $dateStr",
                fontSize = 11.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Quick 1-tap Convert to PDF button directly on Word, Excel & PowerPoint file cards
        if (!entry.isFolder && onExportPdfShare != null) {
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
                        leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null) },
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
