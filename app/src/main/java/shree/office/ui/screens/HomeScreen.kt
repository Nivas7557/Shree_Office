package shree.office.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
    @Suppress("UNUSED_PARAMETER") onQuickCreate: ((OfficeFileType) -> Unit)? = null,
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
    val crystal = LocalCrystalTheme.current
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameText by remember { mutableStateOf("") }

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
            .crystalBackground()
            .statusBarsPadding(),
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
                if (state.openTabs.isNotEmpty()) {
                    val sleepingCount = state.openTabs.count { it.isSleeping }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .crystalAuraSurface(shape = CircleShape, accent = colors.primary, selected = true)
                            .clickable(onClick = onResumeActiveTab)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("home_resume_windows_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(colors.primary))
                        Text(
                            text = if (sleepingCount > 0) "${state.openTabs.size}/${state.maxOpenTabs} Tabs" else "${state.openTabs.size} Open",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                    }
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
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Active Open Tabs Horizontal Rail
                        if (state.openTabs.isNotEmpty()) {
                            item(key = "active_windows_strip") {
                                Column(modifier = Modifier.padding(bottom = 2.dp)) {
                                    Text(
                                        text = "CONTINUE EDITING (${state.openTabs.size}/${state.maxOpenTabs})",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.9.sp,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = hPad, vertical = 4.dp)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        state.openTabs.forEach { tab ->
                                            val accent = suiteAccentColor(tab.type)
                                            Row(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .crystalAuraSurface(shape = CircleShape, accent = accent, selected = tab.tabId == state.activeTabId)
                                                    .clickable { onSelectOpenTab(tab.tabId) }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp),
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
                                                    modifier = Modifier.widthIn(max = 135.dp)
                                                )
                                                if (tab.isSleeping) {
                                                    Icon(
                                                        Icons.Default.Bedtime,
                                                        contentDescription = "Sleeping tab",
                                                        tint = OfficeTokens.adaptiveAccent(OfficeTokens.FolderAmber, crystal.isDark),
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Global Full-Text Search Matches
                        if (state.searchQuery.isNotBlank() && (state.globalSearchHits.isNotEmpty() || state.isGlobalSearching)) {
                            val compiled = SearchEngine.compile(
                                SearchOptions(
                                    query = state.searchQuery.trim(),
                                    useRegex = state.searchUseRegex,
                                    matchCase = state.searchMatchCase
                                )
                            )
                            item(key = "global_hits_header", contentType = "header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 4.dp),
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
                                        .padding(horizontal = hPad)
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

                        // Modern Elevated Document List
                        if (filteredFiles.isEmpty()) {
                            item(key = "empty_state", contentType = "empty") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad, vertical = 28.dp)
                                        .crystalSurface(shape = RoundedCornerShape(22.dp))
                                        .padding(horizontal = 24.dp, vertical = 34.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = colors.primary, modifier = Modifier.size(32.dp))
                                    }
                                    Text("No matching documents", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Tap + New below to create Docs, Sheets, Slides or adjust filters.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(filteredFiles, key = { it.path }, contentType = { "file_row" }) { entry ->
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = hPad)
                                        .gpu120HzScrollLayer()
                                ) {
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

            // Bottom Thumb Zone Dock: Filters + Search & Import + Segmented Recent/Folders Switcher
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (state.homeSubView == HomeSubView.RECENT) {
                    // Fluid Type Filter & Sort Pills within thumb reach
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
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

                    // Bottom Frosted Search Capsule (Regex .*, Match Case Aa) + Import action
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .crystalSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    elevated = true,
                                    accentTint = if (state.globalSearchError != null) OfficeTokens.DangerRed else null
                                )
                                .padding(start = 13.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (state.searchQuery.isEmpty()) {
                                    Text(
                                        text = if (state.searchUseRegex) "Regex search..." else "Search docs, sheets, slides...",
                                        fontSize = 13.sp,
                                        color = colors.onSurfaceVariant.copy(alpha = 0.78f),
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
                        }

                        IconButton(
                            onClick = onImportClick,
                            modifier = Modifier
                                .clip(RoundedCornerShape(15.dp))
                                .background(crystal.cardBg)
                                .border(0.55.dp, crystal.hairlineBorder, RoundedCornerShape(15.dp))
                                .testTag("home_import_btn")
                        ) {
                            Icon(
                                Icons.Default.UploadFile,
                                contentDescription = "Import Office or PDF File",
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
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

                // Segmented Frosted Pill Switcher (Recent | Folders) anchored right at the thumb base
                val switcherBg = if (crystal.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.045f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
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
                                .clickable { onSelectSubView(sub) }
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
                Text(
                    text = "${entry.relativeFolder} • $sizeStr • $dateStr",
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
                            text = "${entry.type?.shortBadge ?: "Folder"} • ${entry.relativeFolder} • $sizeStr",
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
                        icon = Icons.Default.OpenInNew,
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
                    if (!entry.isFolder && entry.type != OfficeFileType.PDF && onExportPdfShare != null) {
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
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .springPressScale()
            .crystalAuraSurface(shape = CircleShape, accent = accent, selected = selected)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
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
            color = if (selected) accent else colors.onSurface,
            maxLines = 1
        )
    }
}
