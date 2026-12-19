package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import shree.office.data.OfficeTemplateItem
import shree.office.data.OfficeTemplates
import shree.office.engine.AiSettingsStore
import shree.office.engine.FormulaCatalog
import shree.office.model.OfficeFileType
import shree.office.model.PaperTheme
import shree.office.ui.components.AiEngineSettingsDialog
import shree.office.ui.components.SubmenuGrid
import shree.office.ui.components.SubmenuTile
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.suiteIcon
import shree.office.ui.theme.AppThemePalette
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import shree.office.viewmodel.OfficeUiState

// WPS-inspired Tools & Settings hub hosting active RAM window cleanup, office utilities, starter templates, crystal theme palettes, and app settings
@Composable
fun ToolsScreen(
    state: OfficeUiState,
    onToggleTheme: () -> Unit,
    onSelectThemePalette: (AppThemePalette) -> Unit,
    onToggleAutoSave: () -> Unit,
    onSelectDefaultPaper: (PaperTheme) -> Unit,
    onImportClick: () -> Unit,
    onOpenFolders: () -> Unit,
    onSelectTemplate: (OfficeTemplateItem) -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onCloseOpenTab: (String) -> Unit,
    onCloseAllTabs: () -> Unit,
    onOpenLocalShare: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showFormulaRefDialog by remember { mutableStateOf(false) }
    var showAiSettingsDialog by remember { mutableStateOf(false) }
    val activeAiLabel = remember(showAiSettingsDialog) { AiSettingsStore.load(context).activeTier.label }

    val totalWorkspaceBytes = remember(state.recentFiles) {
        state.recentFiles.sumOf { it.sizeBytes }
    }
    val storageText = remember(totalWorkspaceBytes) {
        when {
            totalWorkspaceBytes < 1024 -> "$totalWorkspaceBytes B"
            totalWorkspaceBytes < 1024 * 1024 -> "${totalWorkspaceBytes / 1024} KB"
            else -> String.format("%.1f MB", totalWorkspaceBytes / (1024f * 1024f))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .crystalBackground()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val hPad = (maxWidth * 0.04f).coerceIn(12.dp, 28.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .padding(horizontal = hPad),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Column {
                Text(
                    text = "Tools & Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
                Text(
                    text = "${state.recentFiles.size} local files ($storageText) • ${state.openTabs.size} active window(s)",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant
                )
            }
        }

        // Quick Office Utilities Grid
        item {
            Text(
                text = "OFFICE UTILITIES",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToolActionCard(
                    title = "Import File",
                    subtitle = "DOCX • XLSX • PPTX",
                    icon = Icons.Default.UploadFile,
                    accent = OfficeTokens.DocBlue,
                    modifier = Modifier.weight(1f).testTag("tools_import_card"),
                    onClick = onImportClick
                )
                ToolActionCard(
                    title = "Templates",
                    subtitle = "${OfficeTemplates.CATALOG.size} Ready Layouts",
                    icon = Icons.Default.AutoAwesomeMosaic,
                    accent = OfficeTokens.SlideOrange,
                    modifier = Modifier.weight(1f).testTag("tools_templates_card"),
                    onClick = { showTemplatesSheet = true }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToolActionCard(
                    title = "File Manager",
                    subtitle = "${state.allFolders.size} Folder(s)",
                    icon = Icons.Default.FolderOpen,
                    accent = OfficeTokens.FolderAmber,
                    modifier = Modifier.weight(1f).testTag("tools_folders_card"),
                    onClick = onOpenFolders
                )
                ToolActionCard(
                    title = "fx Reference",
                    subtitle = "${FormulaCatalog.FUNCTIONS.size} Excel Formulas",
                    icon = Icons.Default.Functions,
                    accent = OfficeTokens.SheetGreen,
                    modifier = Modifier.weight(1f).testTag("tools_fx_card"),
                    onClick = { showFormulaRefDialog = true }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToolActionCard(
                    title = "AI Engine",
                    subtitle = activeAiLabel,
                    icon = Icons.Default.AutoAwesome,
                    accent = OfficeTokens.AccentViolet,
                    modifier = Modifier.weight(1f).testTag("tools_ai_settings_card"),
                    onClick = { showAiSettingsDialog = true }
                )
                if (onOpenLocalShare != null) {
                    ToolActionCard(
                        title = "Wi-Fi P2P Share",
                        subtitle = "QR • Zero Internet",
                        icon = Icons.Default.WifiTethering,
                        accent = OfficeTokens.SheetGreen,
                        modifier = Modifier.weight(1f).testTag("tools_wifi_share_card"),
                        onClick = onOpenLocalShare
                    )
                }
            }
        }

        // Active Windows & RAM Performance Manager
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .crystalSurface(shape = RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = OfficeTokens.SheetGreen, modifier = Modifier.size(20.dp))
                        Column {
                            Text("Active Windows & RAM", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.onSurface)
                            Text(
                                text = if (state.openTabs.isEmpty()) "Zero background windows — optimal RAM"
                                else "${state.openTabs.size} document(s) open in window switcher",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    if (state.openTabs.isNotEmpty()) {
                        TextButton(onClick = onCloseAllTabs, modifier = Modifier.testTag("tools_close_all_tabs")) {
                            Text("Free RAM", color = OfficeTokens.DangerRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                if (state.openTabs.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.openTabs.forEach { tab ->
                            val accent = suiteAccentColor(tab.type)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceVariant.copy(alpha = 0.65f))
                                    .clickable { onSelectOpenTab(tab.tabId) }
                                    .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(suiteIcon(tab.type), contentDescription = tab.type.displayName, tint = accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = tab.fileEntry.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (tab.isDirty) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
                                    Spacer(Modifier.width(6.dp))
                                }
                                IconButton(onClick = { onCloseOpenTab(tab.tabId) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close ${tab.fileEntry.title}", modifier = Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Settings Section
        item {
            Text(
                text = "SETTINGS & PREFERENCES",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .crystalSurface(shape = RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Dark / Light Theme toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(
                            if (state.isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = null,
                            tint = colors.primary
                        )
                        Column {
                            Text("Dark Crystal Mode", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onSurface)
                            Text("Switch between deep crystal dark or clear daylight", fontSize = 11.sp, color = colors.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = state.isDarkTheme,
                        onCheckedChange = { onToggleTheme() },
                        modifier = Modifier.testTag("settings_theme_switch")
                    )
                }

                HorizontalDivider(color = LocalCrystalTheme.current.hairlineBorder)

                // Theme Palettes: 4 Solid + 4 Gradient with guaranteed crisp readable contrast
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = colors.primary)
                        Column {
                            Text("Theme Palettes", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onSurface)
                            Text("Clear crystal themes • high-contrast readable text", fontSize = 11.sp, color = colors.onSurfaceVariant)
                        }
                    }

                    Text(
                        text = "SOLID (4)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        color = colors.onSurfaceVariant
                    )
                    PaletteSwatchRow(
                        palettes = AppThemePalette.SOLIDS,
                        selected = state.themePalette,
                        isDark = state.isDarkTheme,
                        onSelect = onSelectThemePalette
                    )

                    Text(
                        text = "GRADIENT (4)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        color = colors.onSurfaceVariant
                    )
                    PaletteSwatchRow(
                        palettes = AppThemePalette.GRADIENTS,
                        selected = state.themePalette,
                        isDark = state.isDarkTheme,
                        onSelect = onSelectThemePalette
                    )
                }

                HorizontalDivider(color = LocalCrystalTheme.current.hairlineBorder)

                // Debounced Smart Auto-Save toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.SaveAs, contentDescription = null, tint = OfficeTokens.SheetGreen)
                        Column {
                            Text("Smart Debounced Auto-Save", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onSurface)
                            Text("Saves changes in background without typing lag", fontSize = 11.sp, color = colors.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = state.autoSaveEnabled,
                        onCheckedChange = { onToggleAutoSave() },
                        modifier = Modifier.testTag("settings_autosave_switch")
                    )
                }

                HorizontalDivider(color = colors.outline.copy(alpha = 0.25f))

                // Default Word Paper Theme selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Article, contentDescription = null, tint = OfficeTokens.DocBlue)
                        Column {
                            Text("Default Word Paper Style", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onSurface)
                            Text("Applied automatically to newly created Word docs", fontSize = 11.sp, color = colors.onSurfaceVariant)
                        }
                    }
                    SubmenuGrid {
                        PaperTheme.entries.forEach { preset ->
                            SubmenuTile(
                                label = preset.label,
                                accent = OfficeTokens.DocBlue,
                                active = state.defaultPaperTheme == preset
                            ) { onSelectDefaultPaper(preset) }
                        }
                    }
                }
            }
        }

        // About Shree Office Suite
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .crystalSurface(shape = RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Shree Office Suite", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.onSurface)
                Text(
                    text = "Offline-first MS Office compatible Word (.docx), Excel (.xlsx / CSV), PowerPoint (.pptx), and native PDF viewer with clear crystal themes.",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
    }

    // Templates Gallery Modal Dialog
    if (showTemplatesSheet) {
        var selectedSuite by remember { mutableStateOf<OfficeFileType?>(null) }
        val filteredTemplates = remember(selectedSuite) {
            if (selectedSuite == null) OfficeTemplates.CATALOG else OfficeTemplates.CATALOG.filter { it.type == selectedSuite }
        }
        AlertDialog(
            onDismissRequest = { showTemplatesSheet = false },
            title = { Text("Starter Templates") },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubmenuGrid {
                        SubmenuTile("All", active = selectedSuite == null) { selectedSuite = null }
                        OfficeFileType.entries.filter { it != OfficeFileType.PDF }.forEach { suite ->
                            SubmenuTile(suite.shortBadge, accent = suiteAccentColor(suite), active = selectedSuite == suite) {
                                selectedSuite = if (selectedSuite == suite) null else suite
                            }
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredTemplates, key = { it.id }) { tpl ->
                            val accent = suiteAccentColor(tpl.type)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceVariant)
                                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        showTemplatesSheet = false
                                        onSelectTemplate(tpl)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(suiteIcon(tpl.type), contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(tpl.subtitle, fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTemplatesSheet = false }) { Text("Close") } }
        )
    }

    // Quick Excel Formula Reference Dialog
    if (showFormulaRefDialog) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(query) {
            if (query.isBlank()) FormulaCatalog.FUNCTIONS
            else FormulaCatalog.FUNCTIONS.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true) ||
                    it.description.contains(query, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { showFormulaRefDialog = false },
            title = { Text("Excel Formula Reference (${FormulaCatalog.FUNCTIONS.size})") },
            text = {
                Column(modifier = Modifier.heightIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search SUM, VLOOKUP, PMT...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.name }) { fn ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceVariant)
                                    .padding(8.dp)
                            ) {
                                Text("${fn.name}  •  ${fn.category}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = OfficeTokens.SheetGreen)
                                Text(fn.syntax, fontSize = 11.sp, color = colors.onSurface)
                                Text(fn.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFormulaRefDialog = false }) { Text("Close") } }
        )
    }

    if (showAiSettingsDialog) {
        AiEngineSettingsDialog(onDismiss = { showAiSettingsDialog = false })
    }
}

// Equal-width responsive row of 4 live crystal palette swatches with checkmark ring & crisp label
@Composable
private fun PaletteSwatchRow(
    palettes: List<AppThemePalette>,
    selected: AppThemePalette,
    isDark: Boolean,
    onSelect: (AppThemePalette) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        palettes.forEach { palette ->
            val isSelected = palette == selected
            val accent = if (isDark) palette.accentDark else palette.accentLight
            val swatchBrush = if (palette.isGradient) {
                androidx.compose.ui.graphics.Brush.linearGradient(
                    if (isDark) palette.previewColorsDark else palette.previewColorsLight
                )
            } else {
                val base = if (isDark) palette.previewColorsDark.first() else palette.previewColorsLight.first()
                androidx.compose.ui.graphics.Brush.linearGradient(listOf(base, accent.copy(alpha = 0.85f)))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) accent.copy(alpha = 0.16f) else Color.Transparent)
                    .border(
                        width = if (isSelected) 1.5.dp else 0.8.dp,
                        color = if (isSelected) accent else LocalCrystalTheme.current.hairlineBorder,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelect(palette) }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("palette_${palette.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(swatchBrush)
                        .border(1.5.dp, if (isSelected) accent else Color.White.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Selected ${palette.label}",
                            tint = if (isDark) Color.White else accent,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }
                Text(
                    text = palette.label,
                    fontSize = 10.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) accent else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// Tactile clear-crystal utility tile used on the Tools screen
@Composable
private fun ToolActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .crystalSurface(shape = RoundedCornerShape(18.dp), accentTint = accent)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.onSurface, maxLines = 1)
        Text(subtitle, fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
