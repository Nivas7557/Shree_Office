package shree.office.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.crystalBackground
import shree.office.viewmodel.OfficeUiState
import java.io.File

// Compact flat-line File Manager with Storage Hub, device/SD volumes, SAF mounting, bottom-right filter badge, and 300ms parallel push-pop slide transitions
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FileManagerScreen(
    state: OfficeUiState,
    embeddedInHome: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    onOpenEntry: (FileEntry) -> Unit,
    onOpenFolder: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onImportClick: () -> Unit,
    onTogglePin: (FileEntry) -> Unit,
    onRename: (FileEntry, String) -> Unit,
    onDuplicate: (FileEntry) -> Unit,
    onMove: (FileEntry, String) -> Unit,
    onExportPdfShare: (FileEntry) -> Unit,
    onSavePdfToDevice: (FileEntry) -> Unit,
    onPreviewPdf: ((FileEntry) -> Unit)? = null,
    onDelete: (FileEntry) -> Unit,
    onAddMountedTreeUri: (String) -> Unit = {},
    onRemoveMountedTreeUri: (String) -> Unit = {},
    onRefreshStorage: () -> Unit = {},
    onOpenExternalUri: (Uri) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    var location by remember {
        mutableStateOf<FmLocation>(
            if (state.currentFolder.isNotBlank()) FmLocation.Workspace(state.currentFolder)
            else FmLocation.StorageHub
        )
    }
    var navDirection by remember { mutableIntStateOf(1) }
    var typeFilter by remember { mutableStateOf(FmTypeFilter.ALL) }
    var sortMode by remember { mutableStateOf(FmSortMode.DATE) }
    var showHiddenFiles by remember { mutableStateOf(false) }
    var showStorageGauge by remember { mutableStateOf(true) }
    var filterDialogOpen by remember { mutableStateOf(false) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var moveTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<FileEntry?>(null) }
    var openMenuPath by remember { mutableStateOf<String?>(null) }

    // Keep workspace location aligned when ViewModel updates currentFolder externally (e.g. Save As)
    LaunchedEffect(state.currentFolder) {
        val loc = location
        if (loc is FmLocation.Workspace && loc.relFolder != state.currentFolder) {
            navDirection = if (state.currentFolder.length >= loc.relFolder.length) 1 else -1
            location = FmLocation.Workspace(state.currentFolder)
        }
    }

    fun navigateTo(next: FmLocation) {
        val curDepth = location.depth
        val nextDepth = next.depth
        navDirection = when {
            nextDepth > curDepth -> 1
            nextDepth < curDepth -> -1
            next.navKey != location.navKey -> 1
            else -> navDirection
        }
        location = next
        if (next is FmLocation.Workspace) {
            onOpenFolder(next.relFolder)
        }
    }

    fun navigateBackOneLevel() {
        when (val loc = location) {
            is FmLocation.StorageHub -> Unit
            is FmLocation.Workspace -> {
                if (loc.relFolder.isBlank()) navigateTo(FmLocation.StorageHub)
                else {
                    val parent = loc.relFolder.substringBeforeLast('/', "")
                    navigateTo(FmLocation.Workspace(parent))
                }
            }
            is FmLocation.SystemDir -> {
                if (loc.currentPath == loc.rootPath) navigateTo(FmLocation.StorageHub)
                else {
                    val parent = File(loc.currentPath).parentFile?.absolutePath ?: loc.rootPath
                    val clamped = if (parent.startsWith(loc.rootPath)) parent else loc.rootPath
                    navigateTo(loc.copy(currentPath = clamped))
                }
            }
            is FmLocation.SafTree -> {
                if (loc.stack.size <= 1) navigateTo(FmLocation.StorageHub)
                else navigateTo(loc.copy(stack = loc.stack.dropLast(1)))
            }
        }
    }

    BackHandler(enabled = location !is FmLocation.StorageHub) {
        navigateBackOneLevel()
    }

    // SAF folder picker launcher with persisted read/write URI permission
    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(treeUri, flags) }
                .onFailure {
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
            val uriStr = treeUri.toString()
            onAddMountedTreeUri(uriStr)
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val label = resolveSafTreeDisplayName(uriStr)
            navigateTo(FmLocation.SafTree(rootUri = uriStr, rootLabel = label, stack = listOf(rootDocId to label)))
        }
    }

    val systemVolumes = remember(state.deviceStorageStats.usedBytes) {
        buildSystemVolumeShortcuts(context)
    }
    val dotColor = crystal.hairlineBorder.copy(alpha = if (crystal.isDark) 0.55f else 0.78f)
    val activeFilterCount = (if (typeFilter != FmTypeFilter.ALL) 1 else 0) +
        (if (sortMode != FmSortMode.DATE) 1 else 0) +
        (if (showHiddenFiles) 1 else 0)

    val breadcrumbs: List<Pair<String, () -> Unit>> = remember(location) {
        when (val loc = location) {
            is FmLocation.StorageHub -> listOf("Storage" to {})
            is FmLocation.Workspace -> buildList {
                add("Storage" to { navigateTo(FmLocation.StorageHub) })
                add("Workspace" to { navigateTo(FmLocation.Workspace("")) })
                if (loc.relFolder.isNotBlank()) {
                    var acc = ""
                    loc.relFolder.split('/').filter { it.isNotBlank() }.forEach { part ->
                        acc = if (acc.isEmpty()) part else "$acc/$part"
                        val target = acc
                        add(part to { navigateTo(FmLocation.Workspace(target)) })
                    }
                }
            }
            is FmLocation.SystemDir -> buildList {
                add("Storage" to { navigateTo(FmLocation.StorageHub) })
                add(loc.rootLabel to { navigateTo(loc.copy(currentPath = loc.rootPath)) })
                val rel = loc.currentPath.removePrefix(loc.rootPath).trim('/')
                if (rel.isNotEmpty()) {
                    var acc = loc.rootPath
                    rel.split('/').filter { it.isNotBlank() }.forEach { part ->
                        acc = "$acc/$part"
                        val target = acc
                        add(part to { navigateTo(loc.copy(currentPath = target)) })
                    }
                }
            }
            is FmLocation.SafTree -> buildList {
                add("Storage" to { navigateTo(FmLocation.StorageHub) })
                loc.stack.forEachIndexed { idx, (_, name) ->
                    val prefix = loc.stack.take(idx + 1)
                    add(name to { navigateTo(loc.copy(stack = prefix)) })
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .let { if (!embeddedInHome) it.crystalBackground().statusBarsPadding() else it },
        contentAlignment = Alignment.TopCenter
    ) {
        val hPad = (maxWidth * 0.045f).coerceIn(14.dp, 28.dp)
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = 780.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = hPad)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (embeddedInHome) 4.dp else 10.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (location !is FmLocation.StorageHub) {
                        IconButton(
                            onClick = { navigateBackOneLevel() },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(crystal.cardBg)
                                .border(0.6.dp, crystal.hairlineBorder, CircleShape)
                                .testTag("fm_up_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Up one folder", tint = colors.onSurface)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = breadcrumbs.last().first,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitleText = when (location) {
                            is FmLocation.StorageHub -> "Internal • SD Card • App Workspace"
                            is FmLocation.Workspace -> "App Workspace • Read/Write"
                            is FmLocation.SystemDir -> "Device Storage • System Folder"
                            is FmLocation.SafTree -> "Mounted Folder (SAF)"
                        }
                        Text(subtitleText, fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 1)
                    }
                    if (location is FmLocation.Workspace) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .crystalAuraSurface(shape = CircleShape, accent = colors.primary, selected = false)
                                .clickable { newFolderName = ""; showNewFolderDialog = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("fm_new_folder_btn"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = "Create New Folder", tint = colors.primary, modifier = Modifier.size(16.dp))
                            Text("Folder", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                    } else if (!embeddedInHome) {
                        IconButton(onClick = onImportClick, modifier = Modifier.testTag("fm_import_btn")) {
                            Icon(Icons.Default.UploadFile, contentDescription = "Import External File", tint = colors.primary)
                        }
                    }
                }

                // Breadcrumb trail (compact flat pills)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    breadcrumbs.forEachIndexed { idx, (label, onClick) ->
                        val isCurrent = idx == breadcrumbs.lastIndex
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (isCurrent) colors.primary.copy(alpha = 0.13f) else Color.Transparent)
                                .clickable(enabled = !isCurrent, onClick = onClick)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (idx == 0) {
                                Icon(Icons.Default.Home, contentDescription = null, tint = if (isCurrent) colors.primary else colors.onSurfaceVariant, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) colors.primary else colors.onSurfaceVariant
                            )
                        }
                        if (!isCurrent) {
                            Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.onSurfaceVariant.copy(alpha = 0.6f))
                        }
                    }
                }

                // Device Storage Capacity Gauge (shown at StorageHub or toggled)
                val stats = state.deviceStorageStats
                if (showStorageGauge && stats.totalBytes > 0L && location is FmLocation.StorageHub) {
                    val usedFraction = (stats.usedBytes.toFloat() / stats.totalBytes.toFloat()).coerceIn(0.02f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${formatFmBytes(stats.usedBytes)} used of ${formatFmBytes(stats.totalBytes)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "${formatFmBytes(stats.freeBytes)} free",
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(crystal.hairlineBorder.copy(alpha = 0.35f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(usedFraction)
                                    .clip(CircleShape)
                                    .background(colors.primary)
                            )
                        }
                    }
                    FmDottedDivider(color = dotColor, modifier = Modifier.padding(bottom = 4.dp))
                }

                // 300ms parallel push-pop horizontal slide transition (forward: root left + nested from right; back: reversed)
                AnimatedContent(
                    targetState = location,
                    contentKey = { it.navKey },
                    transitionSpec = {
                        val isForward = navDirection >= 0
                        val spec = tween<androidx.compose.ui.unit.IntOffset>(durationMillis = 300, easing = FastOutSlowInEasing)
                        val fadeSpec = tween<Float>(durationMillis = 260, easing = FastOutSlowInEasing)
                        if (isForward) {
                            (slideInHorizontally(animationSpec = spec) { it } +
                                fadeIn(animationSpec = fadeSpec) +
                                scaleIn(initialScale = 0.97f, animationSpec = tween(300)))
                                .togetherWith(
                                    slideOutHorizontally(animationSpec = spec) { -it } +
                                        fadeOut(animationSpec = tween(220)) +
                                        scaleOut(targetScale = 0.97f, animationSpec = tween(300))
                                )
                        } else {
                            (slideInHorizontally(animationSpec = spec) { -it } +
                                fadeIn(animationSpec = fadeSpec) +
                                scaleIn(initialScale = 0.97f, animationSpec = tween(300)))
                                .togetherWith(
                                    slideOutHorizontally(animationSpec = spec) { it } +
                                        fadeOut(animationSpec = tween(220)) +
                                        scaleOut(targetScale = 0.97f, animationSpec = tween(300))
                                )
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = "fm_folder_push_pop"
                ) { activeLoc ->
                    when (activeLoc) {
                        is FmLocation.StorageHub -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 2.dp, bottom = 78.dp)
                            ) {
                                item(key = "sec_ws") {
                                    Text(
                                        text = "SHREE OFFICE STORAGE",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                                    )
                                }
                                item(key = "hub_workspace") {
                                    FmCompactRow(
                                        title = "App Workspace",
                                        subtitle = "${state.allFolders.size - 1} folders • ${state.recentFiles.size} recent docs • Synced with Save As",
                                        icon = Icons.Default.FolderCopy,
                                        accent = colors.primary,
                                        isFolder = true,
                                        onClick = { navigateTo(FmLocation.Workspace("")) }
                                    )
                                    FmDottedDivider(color = dotColor)
                                }

                                item(key = "sec_device") {
                                    Text(
                                        text = "DEVICE & EXTERNAL VOLUMES",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                    )
                                }
                                itemsIndexed(systemVolumes, key = { _, v -> v.id }) { idx, vol ->
                                    FmCompactRow(
                                        title = vol.label,
                                        subtitle = vol.subtitle,
                                        icon = vol.icon,
                                        accent = vol.accent,
                                        isFolder = true,
                                        onClick = {
                                            if (vol.readable) {
                                                navigateTo(FmLocation.SystemDir(vol.label, vol.path, vol.path))
                                            } else {
                                                safTreeLauncher.launch(null)
                                            }
                                        }
                                    )
                                    if (idx < systemVolumes.lastIndex || state.mountedTreeUris.isNotEmpty()) {
                                        FmDottedDivider(color = dotColor)
                                    }
                                }

                                // Persisted user-mounted SAF system folders
                                if (state.mountedTreeUris.isNotEmpty()) {
                                    item(key = "sec_mounted") {
                                        Text(
                                            text = "GRANTED SYSTEM FOLDERS",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.8.sp,
                                            color = colors.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                        )
                                    }
                                    itemsIndexed(state.mountedTreeUris, key = { _, u -> u }) { idx, uriStr ->
                                        val label = resolveSafTreeDisplayName(uriStr)
                                        FmCompactRow(
                                            title = label,
                                            subtitle = "Mounted via System Access",
                                            icon = Icons.Default.Storage,
                                            accent = OfficeTokens.FolderAmber,
                                            isFolder = true,
                                            showMenu = true,
                                            onClick = {
                                                runCatching {
                                                    val docId = DocumentsContract.getTreeDocumentId(Uri.parse(uriStr))
                                                    navigateTo(FmLocation.SafTree(uriStr, label, listOf(docId to label)))
                                                }
                                            },
                                            onMenuClick = { openMenuPath = "saf_root:$uriStr" },
                                            menuContent = {
                                                DropdownMenu(
                                                    expanded = openMenuPath == "saf_root:$uriStr",
                                                    onDismissRequest = { openMenuPath = null },
                                                    containerColor = crystal.popoverBg
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text("Remove Shortcut") },
                                                        leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = OfficeTokens.DangerRed) },
                                                        onClick = {
                                                            openMenuPath = null
                                                            onRemoveMountedTreeUri(uriStr)
                                                        }
                                                    )
                                                }
                                            }
                                        )
                                        if (idx < state.mountedTreeUris.lastIndex) FmDottedDivider(color = dotColor)
                                    }
                                }

                                item(key = "add_saf_folder") {
                                    Spacer(Modifier.height(6.dp))
                                    FmCompactRow(
                                        title = "Add System Folder / SD Card…",
                                        subtitle = "Grant persistent access to any device folder",
                                        icon = Icons.Default.Add,
                                        accent = colors.primary,
                                        isFolder = false,
                                        onClick = { safTreeLauncher.launch(null) }
                                    )
                                }
                            }
                        }

                        is FmLocation.Workspace -> {
                            val items = remember(state.folderEntries, typeFilter, sortMode, showHiddenFiles) {
                                val vis = if (showHiddenFiles) state.folderEntries else state.folderEntries.filterNot { it.name.startsWith(".") }
                                filterAndSortFmEntries(vis, typeFilter, sortMode)
                            }
                            if (items.isEmpty()) {
                                EmptyFolderPlaceholder(
                                    title = if (typeFilter == FmTypeFilter.ALL) "This folder is empty" else "No matching ${typeFilter.label} files",
                                    subtitle = "Tap + Folder above, import a file, or adjust bottom-right filters."
                                )
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 2.dp, bottom = 78.dp)
                                ) {
                                    itemsIndexed(items, key = { _, e -> e.path }) { idx, entry ->
                                        val (accent, icon) = entryAccentAndIcon(entry)
                                        val meta = if (entry.isFolder) {
                                            "${entry.childCount} items • ${formatFmDate(entry.lastModified)}"
                                        } else {
                                            listOfNotNull(entry.type?.shortBadge, formatFmBytes(entry.sizeBytes), formatFmDate(entry.lastModified))
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • ")
                                        }
                                        FmCompactRow(
                                            title = entry.title,
                                            subtitle = meta,
                                            icon = icon,
                                            accent = accent,
                                            isPinned = entry.isPinned,
                                            isFolder = entry.isFolder,
                                            showQuickPreview = !entry.isFolder && entry.type == OfficeFileType.PDF && onPreviewPdf != null,
                                            showMenu = true,
                                            onClick = {
                                                if (entry.isFolder) {
                                                    val nextRel = if (activeLoc.relFolder.isBlank()) entry.name else "${activeLoc.relFolder}/${entry.name}"
                                                    navigateTo(FmLocation.Workspace(nextRel))
                                                } else {
                                                    onOpenEntry(entry)
                                                }
                                            },
                                            onQuickPreview = onPreviewPdf?.let { cb -> { cb(entry) } },
                                            onMenuClick = { openMenuPath = entry.path },
                                            menuContent = {
                                                DropdownMenu(
                                                    expanded = openMenuPath == entry.path,
                                                    onDismissRequest = { openMenuPath = null },
                                                    containerColor = crystal.popoverBg
                                                ) {
                                                    if (!entry.isFolder) {
                                                        DropdownMenuItem(
                                                            text = { Text(if (entry.isPinned) "Unpin" else "Pin") },
                                                            leadingIcon = { Icon(Icons.Default.PushPin, null) },
                                                            onClick = { openMenuPath = null; onTogglePin(entry) }
                                                        )
                                                    }
                                                    DropdownMenuItem(
                                                        text = { Text("Rename") },
                                                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                                                        onClick = { openMenuPath = null; renameTarget = entry; renameValue = entry.title }
                                                    )
                                                    if (!entry.isFolder) {
                                                        DropdownMenuItem(
                                                            text = { Text("Duplicate") },
                                                            leadingIcon = { Icon(Icons.Default.FileCopy, null) },
                                                            onClick = { openMenuPath = null; onDuplicate(entry) }
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text("Move to Folder") },
                                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null) },
                                                            onClick = { openMenuPath = null; moveTarget = entry }
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text("Share / Export PDF") },
                                                            leadingIcon = { Icon(Icons.Default.PictureAsPdf, null, tint = OfficeTokens.DangerRed) },
                                                            onClick = { openMenuPath = null; onExportPdfShare(entry) }
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text("Save PDF to Device") },
                                                            leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
                                                            onClick = { openMenuPath = null; onSavePdfToDevice(entry) }
                                                        )
                                                    }
                                                    HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder)
                                                    DropdownMenuItem(
                                                        text = { Text("Delete from Storage", color = OfficeTokens.DangerRed) },
                                                        leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = OfficeTokens.DangerRed) },
                                                        onClick = { openMenuPath = null; deleteTarget = entry }
                                                    )
                                                }
                                            }
                                        )
                                        if (idx < items.lastIndex) FmDottedDivider(color = dotColor)
                                    }
                                }
                            }
                        }

                        is FmLocation.SystemDir -> {
                            val items = remember(activeLoc.currentPath, typeFilter, sortMode, showHiddenFiles) {
                                filterAndSortFmEntries(listReadableSystemDir(activeLoc.currentPath, showHiddenFiles), typeFilter, sortMode)
                            }
                            if (items.isEmpty()) {
                                EmptyFolderPlaceholder(
                                    title = "No visible files",
                                    subtitle = "Grant system folder access via + Add Folder if Android scoped storage restricts this folder."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 2.dp, bottom = 78.dp)
                                ) {
                                    itemsIndexed(items, key = { _, e -> e.path }) { idx, entry ->
                                        val (accent, icon) = entryAccentAndIcon(entry)
                                        val meta = if (entry.isFolder) {
                                            "${entry.childCount} items • ${formatFmDate(entry.lastModified)}"
                                        } else {
                                            listOfNotNull(entry.type?.shortBadge ?: File(entry.name).extension.uppercase(), formatFmBytes(entry.sizeBytes), formatFmDate(entry.lastModified))
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • ")
                                        }
                                        FmCompactRow(
                                            title = entry.title,
                                            subtitle = meta,
                                            icon = icon,
                                            accent = accent,
                                            isFolder = entry.isFolder,
                                            onClick = {
                                                if (entry.isFolder) {
                                                    navigateTo(activeLoc.copy(currentPath = entry.path))
                                                } else {
                                                    val targetFile = File(entry.path)
                                                    // Use FileProvider URI for app-private files to prevent FileUriExposedException when shared externally.
                                                    val safeUri = runCatching {
                                                        androidx.core.content.FileProvider.getUriForFile(
                                                            context,
                                                            "shree.office.fileprovider",
                                                            targetFile
                                                        )
                                                    }.getOrElse { Uri.fromFile(targetFile) }
                                                    onOpenExternalUri(safeUri)
                                                }
                                            }
                                        )
                                        if (idx < items.lastIndex) FmDottedDivider(color = dotColor)
                                    }
                                }
                            }
                        }

                        is FmLocation.SafTree -> {
                            val curDocId = activeLoc.stack.lastOrNull()?.first.orEmpty()
                            val rawSaf = remember(activeLoc.rootUri, curDocId, showHiddenFiles) {
                                querySafChildren(context, activeLoc.rootUri, curDocId, showHiddenFiles)
                            }
                            val items = remember(rawSaf, typeFilter, sortMode) {
                                val filtered = rawSaf.filter { item ->
                                    if (item.isFolder) true
                                    else {
                                        val ext = item.name.substringAfterLast('.', "")
                                        val t = OfficeFileType.fromExtension(ext)
                                        when (typeFilter) {
                                            FmTypeFilter.ALL -> true
                                            FmTypeFilter.FOLDERS -> false
                                            FmTypeFilter.DOC -> t == OfficeFileType.DOC
                                            FmTypeFilter.SHEET -> t == OfficeFileType.SHEET
                                            FmTypeFilter.SLIDE -> t == OfficeFileType.SLIDE
                                            FmTypeFilter.PDF -> t == OfficeFileType.PDF
                                        }
                                    }
                                }
                                filtered.sortedWith(
                                    when (sortMode) {
                                        FmSortMode.NAME -> compareByDescending<SafFileItem> { it.isFolder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                                        FmSortMode.DATE -> compareByDescending<SafFileItem> { it.isFolder }.thenByDescending { it.lastModified }
                                        FmSortMode.SIZE -> compareByDescending<SafFileItem> { it.isFolder }.thenByDescending { it.sizeBytes }
                                        FmSortMode.TYPE -> compareByDescending<SafFileItem> { it.isFolder }.thenBy { it.name.substringAfterLast('.', "") }
                                    }
                                )
                            }
                            if (items.isEmpty()) {
                                EmptyFolderPlaceholder(
                                    title = "No matching items",
                                    subtitle = "This system folder is empty or filtered out."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 2.dp, bottom = 78.dp)
                                ) {
                                    itemsIndexed(items, key = { _, e -> e.documentId }) { idx, item ->
                                        val ext = item.name.substringAfterLast('.', "")
                                        val t = OfficeFileType.fromExtension(ext)
                                        val entryProxy = FileEntry(
                                            path = item.uri.toString(),
                                            name = item.name,
                                            title = item.name,
                                            relativeFolder = activeLoc.rootLabel,
                                            isFolder = item.isFolder,
                                            type = t,
                                            sizeBytes = item.sizeBytes,
                                            lastModified = item.lastModified
                                        )
                                        val (accent, icon) = entryAccentAndIcon(entryProxy)
                                        val meta = if (item.isFolder) {
                                            "Folder • ${formatFmDate(item.lastModified)}"
                                        } else {
                                            listOfNotNull(t?.shortBadge ?: ext.uppercase(), formatFmBytes(item.sizeBytes), formatFmDate(item.lastModified))
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • ")
                                        }
                                        FmCompactRow(
                                            title = item.name,
                                            subtitle = meta,
                                            icon = icon,
                                            accent = accent,
                                            isFolder = item.isFolder,
                                            onClick = {
                                                if (item.isFolder) {
                                                    navigateTo(activeLoc.copy(stack = activeLoc.stack + (item.documentId to item.name)))
                                                } else {
                                                    onOpenExternalUri(item.uri)
                                                }
                                            }
                                        )
                                        if (idx < items.lastIndex) FmDottedDivider(color = dotColor)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom-Right Floating Filter & Storage Settings Badge (thumb zone)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = hPad, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .shadow(elevation = 8.dp, shape = CircleShape, spotColor = colors.primary.copy(alpha = 0.32f))
                        .clip(CircleShape)
                        .background(crystal.popoverBg.copy(alpha = if (crystal.isDark) 0.94f else 0.97f))
                        .border(0.9.dp, colors.primary.copy(alpha = 0.52f), CircleShape)
                        .clickable { filterDialogOpen = true }
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                        .testTag("fm_filter_settings_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "File Manager filters and settings", tint = colors.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }

    // Glass Popover Dialog for Filters, Sort & Storage Controls
    if (filterDialogOpen) {
        Dialog(onDismissRequest = { filterDialogOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(crystal.popoverBg)
                    .border(0.75.dp, crystal.hairlineBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filters & Storage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    TextButton(onClick = {
                        typeFilter = FmTypeFilter.ALL
                        sortMode = FmSortMode.DATE
                        showHiddenFiles = false
                    }) {
                        Text("Reset", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Text("FILE TYPE", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp, color = colors.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FmTypeFilter.entries.forEach { f ->
                        val selected = typeFilter == f
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (selected) colors.primary.copy(alpha = 0.16f) else Color.Transparent)
                                .border(0.7.dp, if (selected) colors.primary else crystal.hairlineBorder, CircleShape)
                                .clickable { typeFilter = f }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(f.label, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) colors.primary else colors.onSurfaceVariant)
                        }
                    }
                }

                Text("SORT BY", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp, color = colors.onSurfaceVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FmSortMode.entries.forEach { m ->
                        val selected = sortMode == m
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (selected) colors.primary.copy(alpha = 0.16f) else Color.Transparent)
                                .border(0.7.dp, if (selected) colors.primary else crystal.hairlineBorder, CircleShape)
                                .clickable { sortMode = m }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(m.label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) colors.primary else colors.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder)

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Show Hidden Files (.)", fontSize = 12.5.sp, color = colors.onSurface)
                    Switch(checked = showHiddenFiles, onCheckedChange = { showHiddenFiles = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Show Storage Gauge", fontSize = 12.5.sp, color = colors.onSurface)
                    Switch(checked = showStorageGauge, onCheckedChange = { showStorageGauge = it })
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { filterDialogOpen = false; onRefreshStorage() },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary.copy(alpha = 0.14f), contentColor = colors.primary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Refresh", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { filterDialogOpen = false; safTreeLauncher.launch(null) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("System Dir", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Create Folder Dialog
    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    singleLine = true,
                    label = { Text("Folder name") },
                    placeholder = { Text("e.g., Projects") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateFolder(newFolderName)
                    showNewFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    // Rename Entry Dialog
    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    label = { Text("New name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    renameTarget?.let { onRename(it, renameValue) }
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    // Move to Folder Dialog
    if (moveTarget != null) {
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            title = { Text("Move \"${moveTarget?.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.allFolders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant)
                                .clickable {
                                    moveTarget?.let { onMove(it, folder) }
                                    moveTarget = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = colors.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(folder.ifEmpty { "App Workspace (Root)" }, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { moveTarget = null }) { Text("Cancel") } }
        )
    }

    // Permanent Storage Delete Confirmation Dialog with Warning Disclaimer
    val pendingDelete = deleteTarget
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            icon = {
                Icon(Icons.Default.WarningAmber, contentDescription = "Warning", tint = OfficeTokens.DangerRed, modifier = Modifier.size(28.dp))
            },
            title = {
                Text(if (pendingDelete.isFolder) "Delete Folder Permanently?" else "Delete File from Storage?", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "\"${pendingDelete.title}\"${if (pendingDelete.isFolder) " (${pendingDelete.childCount} item(s))" else ""}",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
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
                        Icon(Icons.Default.Warning, contentDescription = null, tint = OfficeTokens.DangerRed, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                        Text(
                            text = if (pendingDelete.isFolder) {
                                "Warning Disclaimer: Permanently deletes this folder and ALL files inside it from storage. Any open tabs for these files will close. This cannot be undone."
                            } else {
                                "Warning Disclaimer: Permanently deletes this file from storage and removes it from Recents and open tabs. This action cannot be undone or recovered."
                            },
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = OfficeTokens.DangerRed
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onDelete(pendingDelete); deleteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.DangerRed, contentColor = Color.White),
                    modifier = Modifier.testTag("fm_confirm_delete_btn")
                ) { Text("Delete Permanently", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }, modifier = Modifier.testTag("fm_cancel_delete_btn")) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EmptyFolderPlaceholder(title: String, subtitle: String) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.FolderCopy, contentDescription = null, modifier = Modifier.size(26.dp), tint = colors.primary)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text(subtitle, fontSize = 12.sp, color = colors.onSurfaceVariant)
        }
    }
}
