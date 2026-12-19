package shree.office.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import shree.office.data.OfficeTemplateItem
import shree.office.data.OfficeTemplates
import shree.office.engine.FormulaCatalog
import shree.office.model.OfficeFileType
import shree.office.model.PaperTheme
import shree.office.ui.components.AiEngineInteractivePanel
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.suiteIcon
import shree.office.ui.theme.AppThemePalette
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import shree.office.viewmodel.OfficeUiState
import java.util.Locale

private enum class SettingsHubTab(val label: String, val icon: ImageVector) {
    THEMES("Themes", Icons.Default.Palette),
    TOOLS("Tools", Icons.Default.GridView),
    AI("AI", Icons.Default.AutoAwesome)
}

// Compact Crystal Settings & Tools hub:
// - Bottom thumb-zone tab switcher (Themes | Tools | AI) for easy one-handed reach
// - First row in Themes is a clean Dark Mode ON/OFF toggle (zero giant preview banners)
// - Slim 4-across palette swatches & compact rows with zero duplicated controls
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
    onOpenLocalShare: (() -> Unit)? = null,
    onOpenRibbonSettings: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    var activeTab by remember { mutableStateOf(SettingsHubTab.THEMES) }
    var paletteCategoryGradient by remember(state.themePalette) { mutableStateOf(state.themePalette.isGradient) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showFormulaRefDialog by remember { mutableStateOf(false) }

    val totalWorkspaceBytes = remember(state.recentFiles) { state.recentFiles.sumOf { it.sizeBytes } }
    val storageText = remember(totalWorkspaceBytes) {
        when {
            totalWorkspaceBytes < 1024 -> "$totalWorkspaceBytes B"
            totalWorkspaceBytes < 1024 * 1024 -> "${totalWorkspaceBytes / 1024} KB"
            else -> String.format(Locale.US, "%.1f MB", totalWorkspaceBytes / (1024f * 1024f))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .crystalBackground()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val hPad = (maxWidth * 0.04f).coerceIn(12.dp, 26.dp)

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = hPad)
        ) {
            // Minimal single-line compact header (zero duplicate toggle buttons or bulky pills)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when (activeTab) {
                        SettingsHubTab.THEMES -> "Settings"
                        SettingsHubTab.TOOLS -> "Tools"
                        SettingsHubTab.AI -> "AI Studio"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
                Text(
                    text = "${state.recentFiles.size} files • $storageText • ${if (state.openTabs.isEmpty()) "RAM Clean" else "${state.openTabs.size} open"}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Smooth Hardware-Accelerated Main Content
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    MotionTokens.horizontalTabEnter(forward).togetherWith(MotionTokens.horizontalTabExit(forward))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .gpuAcceleratedLayer(),
                label = "settings_hub_content"
            ) { currentTab ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (currentTab) {
                        SettingsHubTab.THEMES -> {
                            // 1) First Row: Simple Dark Mode ON/OFF Toggle
                            item(key = "dark_mode_row") {
                                CompactToggleRow(
                                    icon = if (state.isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                    iconTint = colors.primary,
                                    title = "Dark Mode",
                                    subtitle = if (state.isDarkTheme) "On" else "Off",
                                    checked = state.isDarkTheme,
                                    switchTag = "settings_theme_switch",
                                    onToggle = onToggleTheme
                                )
                            }

                            // 1b) Compact Ribbon & Workspace Settings launcher (Word & Excel independent modes + Custom Builder)
                            if (onOpenRibbonSettings != null) {
                                item(key = "ribbon_settings_row") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .crystalSurface(shape = RoundedCornerShape(16.dp))
                                            .minimumInteractiveComponentSize()
                                            .clickable(onClick = onOpenRibbonSettings)
                                            .padding(horizontal = 14.dp, vertical = 11.dp)
                                            .testTag("settings_ribbon_workspace_row"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = null, tint = OfficeTokens.DocBlue, modifier = Modifier.size(20.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Ribbon & Workspace", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.onSurface)
                                            Text(
                                                "Word: ${state.wordRibbonConfig.mode.label} • Excel: ${state.excelRibbonConfig.mode.label}",
                                                fontSize = 10.5.sp,
                                                color = colors.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            // 2) Compact Palette Swatch Strip (Solid 4 / Gradient 4)
                            item(key = "palette_strip") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .crystalSurface(shape = RoundedCornerShape(16.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Color Palette",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface
                                        )
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (crystal.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f))
                                                .padding(2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            listOf(false to "Solid", true to "Gradient").forEach { (isGrad, label) ->
                                                val active = paletteCategoryGradient == isGrad
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .background(if (active) colors.primary.copy(alpha = 0.20f) else Color.Transparent)
                                                        .clickable { paletteCategoryGradient = isGrad }
                                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (active) colors.primary else colors.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    val displayPalettes = if (paletteCategoryGradient) AppThemePalette.GRADIENTS else AppThemePalette.SOLIDS
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        displayPalettes.forEach { pal ->
                                            CompactPaletteChip(
                                                palette = pal,
                                                selected = state.themePalette == pal,
                                                isDark = state.isDarkTheme,
                                                modifier = Modifier.weight(1f),
                                                onClick = { onSelectThemePalette(pal) }
                                            )
                                        }
                                    }
                                }
                            }

                            // 3) Compact Default Word Paper Picker (slim horizontal chips)
                            item(key = "paper_strip") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .crystalSurface(shape = RoundedCornerShape(16.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Default Word Paper",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        PaperTheme.entries.forEach { preset ->
                                            val selected = state.defaultPaperTheme == preset
                                            val pageBg = when (preset) {
                                                PaperTheme.CRISP -> OfficeTokens.PaperCrisp
                                                PaperTheme.SEPIA -> OfficeTokens.PaperSepia
                                                PaperTheme.SLATE -> OfficeTokens.PaperSlate
                                                PaperTheme.DARK -> OfficeTokens.PaperDark
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(if (selected) OfficeTokens.DocBlue.copy(alpha = 0.16f) else Color.Transparent)
                                                    .border(
                                                        width = if (selected) 1.2.dp else 0.7.dp,
                                                        color = if (selected) OfficeTokens.DocBlue else crystal.hairlineBorder,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .clickable { onSelectDefaultPaper(preset) }
                                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clip(CircleShape)
                                                        .background(pageBg)
                                                        .border(1.dp, colors.outline.copy(alpha = 0.35f), CircleShape)
                                                )
                                                Text(
                                                    text = preset.label,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) OfficeTokens.DocBlue else colors.onSurface,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 4) Compact Auto-Save Toggle Row
                            item(key = "autosave_row") {
                                CompactToggleRow(
                                    icon = Icons.Default.SaveAs,
                                    iconTint = OfficeTokens.SheetGreen,
                                    title = "Smart Auto-Save",
                                    subtitle = "Background save while editing",
                                    checked = state.autoSaveEnabled,
                                    switchTag = "settings_autosave_switch",
                                    onToggle = onToggleAutoSave
                                )
                            }
                        }

                        SettingsHubTab.TOOLS -> {
                            // Compact Active Windows / RAM Bar
                            item(key = "ram_strip") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .crystalSurface(shape = RoundedCornerShape(16.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Icon(Icons.Default.Memory, contentDescription = null, tint = OfficeTokens.SheetGreen, modifier = Modifier.size(18.dp))
                                            Column {
                                                Text("Active Windows", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.onSurface)
                                                Text(
                                                    if (state.openTabs.isEmpty()) "Zero background RAM used"
                                                    else "${state.openTabs.size} tab(s) open",
                                                    fontSize = 10.5.sp,
                                                    color = colors.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (state.openTabs.isNotEmpty()) {
                                            Text(
                                                text = "Free RAM",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OfficeTokens.DangerRed,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .background(OfficeTokens.DangerRed.copy(alpha = 0.14f))
                                                    .clickable(onClick = onCloseAllTabs)
                                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                                    .testTag("tools_close_all_tabs")
                                            )
                                        }
                                    }

                                    if (state.openTabs.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            state.openTabs.forEach { tab ->
                                                val accent = suiteAccentColor(tab.type)
                                                Row(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .background(accent.copy(alpha = 0.12f))
                                                        .border(0.6.dp, accent.copy(alpha = 0.35f), CircleShape)
                                                        .clickable { onSelectOpenTab(tab.tabId) }
                                                        .padding(start = 10.dp, end = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(suiteIcon(tab.type), contentDescription = tab.type.displayName, tint = accent, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(5.dp))
                                                    Text(
                                                        text = tab.fileEntry.title,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.widthIn(max = 110.dp)
                                                    )
                                                    IconButton(onClick = { onCloseOpenTab(tab.tabId) }) {
                                                        Icon(Icons.Default.Close, contentDescription = "Close ${tab.fileEntry.title}", tint = colors.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Slim Non-Duplicated Suite Tool Rows (no repeated AI Studio button)
                            item(key = "tools_list") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .crystalSurface(shape = RoundedCornerShape(16.dp))
                                        .padding(vertical = 4.dp)
                                ) {
                                    CompactToolRow(
                                        title = "Import File",
                                        subtitle = "DOCX • XLSX • PPTX • PDF",
                                        icon = Icons.Default.UploadFile,
                                        accent = OfficeTokens.DocBlue,
                                        testTag = "tools_import_card",
                                        onClick = onImportClick
                                    )
                                    HorizontalDivider(color = crystal.hairlineBorder, modifier = Modifier.padding(horizontal = 14.dp))
                                    CompactToolRow(
                                        title = "Templates",
                                        subtitle = "${OfficeTemplates.CATALOG.size} starter layouts",
                                        icon = Icons.Default.AutoAwesomeMosaic,
                                        accent = OfficeTokens.SlideOrange,
                                        testTag = "tools_templates_card",
                                        onClick = { showTemplatesSheet = true }
                                    )
                                    HorizontalDivider(color = crystal.hairlineBorder, modifier = Modifier.padding(horizontal = 14.dp))
                                    CompactToolRow(
                                        title = "File Manager",
                                        subtitle = "${state.allFolders.size} folder(s)",
                                        icon = Icons.Default.FolderOpen,
                                        accent = OfficeTokens.FolderAmber,
                                        testTag = "tools_folders_card",
                                        onClick = onOpenFolders
                                    )
                                    HorizontalDivider(color = crystal.hairlineBorder, modifier = Modifier.padding(horizontal = 14.dp))
                                    CompactToolRow(
                                        title = "Formula Reference",
                                        subtitle = "${FormulaCatalog.FUNCTIONS.size} Excel functions",
                                        icon = Icons.Default.Functions,
                                        accent = OfficeTokens.SheetGreen,
                                        testTag = "tools_fx_card",
                                        onClick = { showFormulaRefDialog = true }
                                    )
                                    if (onOpenLocalShare != null) {
                                        HorizontalDivider(color = crystal.hairlineBorder, modifier = Modifier.padding(horizontal = 14.dp))
                                        CompactToolRow(
                                            title = "Wi-Fi Share",
                                            subtitle = "QR code • offline transfer",
                                            icon = Icons.Default.WifiTethering,
                                            accent = OfficeTokens.SheetGreen,
                                            testTag = "tools_wifi_share_card",
                                            onClick = onOpenLocalShare
                                        )
                                    }
                                }
                            }
                        }

                        SettingsHubTab.AI -> {
                            item(key = "ai_inline_panel") {
                                AiEngineInteractivePanel()
                            }
                        }
                    }
                }
            }

            // Bottom Thumb-Zone Pill Switcher (Themes | Tools | AI) — easy single-thumb reach
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp, top = 4.dp)
                    .crystalSurface(shape = CircleShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SettingsHubTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val bg by animateColorAsState(
                        targetValue = if (selected) {
                            if (crystal.isDark) colors.primary.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.96f)
                        } else Color.Transparent,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "hub_bottom_tab_bg"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(bg)
                            .border(
                                width = if (selected) 0.8.dp else 0.dp,
                                color = if (selected) colors.primary.copy(alpha = 0.45f) else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { activeTab = tab }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag("settings_tab_${tab.name.lowercase()}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = tab.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    // Crystal Templates Gallery Modal (%-based)
    if (showTemplatesSheet) {
        var selectedSuite by remember { mutableStateOf<OfficeFileType?>(null) }
        val filteredTemplates = remember(selectedSuite) {
            if (selectedSuite == null) OfficeTemplates.CATALOG else OfficeTemplates.CATALOG.filter { it.type == selectedSuite }
        }
        Dialog(
            onDismissRequest = { showTemplatesSheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 520.dp)
                        .heightIn(max = maxHeight * 0.78f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(crystal.popoverBg)
                        .border(0.8.dp, crystal.specularRim, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Starter Templates", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.onSurface, modifier = Modifier.weight(1f))
                        IconButton(onClick = { showTemplatesSheet = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.onSurfaceVariant)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChipPill("All", selectedSuite == null, colors.primary) { selectedSuite = null }
                        OfficeFileType.entries.filter { it != OfficeFileType.PDF }.forEach { suite ->
                            FilterChipPill(suite.shortBadge, selectedSuite == suite, suiteAccentColor(suite)) {
                                selectedSuite = if (selectedSuite == suite) null else suite
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredTemplates, key = { it.id }) { tpl ->
                            val accent = suiteAccentColor(tpl.type)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .crystalAuraSurface(shape = RoundedCornerShape(14.dp), accent = accent)
                                    .clickable {
                                        showTemplatesSheet = false
                                        onSelectTemplate(tpl)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(suiteIcon(tpl.type), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.onSurface)
                                    Text(tpl.subtitle, fontSize = 10.5.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Crystal Excel Formula Reference Modal (%-based)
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
        Dialog(
            onDismissRequest = { showFormulaRefDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 520.dp)
                        .heightIn(max = maxHeight * 0.78f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(crystal.popoverBg)
                        .border(0.8.dp, crystal.specularRim, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Formula Catalog (${FormulaCatalog.FUNCTIONS.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showFormulaRefDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.onSurfaceVariant)
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search SUM, XLOOKUP, UNIQUE, PMT...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = crystal.cardBg,
                            unfocusedContainerColor = crystal.cardBg,
                            focusedBorderColor = OfficeTokens.SheetGreen,
                            unfocusedBorderColor = crystal.hairlineBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.name }) { fn ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .crystalSurface(shape = RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(fn.name, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = OfficeTokens.SheetGreen)
                                    Text(fn.category, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.primary)
                                }
                                Text(fn.syntax, fontSize = 10.5.sp, fontFamily = JetBrainsMonoFamily, color = colors.onSurface)
                                Text(fn.description, fontSize = 10.5.sp, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactToggleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    switchTag: String,
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .crystalSurface(shape = RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.onSurface)
            Text(subtitle, fontSize = 10.5.sp, color = colors.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(switchTag)
        )
    }
}

// Slim compact palette swatch chip (4 across on phone — replaces big bloated 2x2 cards)
@Composable
private fun CompactPaletteChip(
    palette: AppThemePalette,
    selected: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (isDark) palette.accentDark else palette.accentLight
    val swatchBrush = if (palette.isGradient) {
        Brush.linearGradient(listOf(accent, if (isDark) palette.previewColorsDark.last() else palette.previewColorsLight.last()))
    } else {
        Brush.linearGradient(listOf(accent, accent))
    }

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = if (selected) 1.3.dp else 0.7.dp,
                color = if (selected) accent else LocalCrystalTheme.current.hairlineBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("palette_${palette.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(swatchBrush)
                .border(1.2.dp, Color.White.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Selected ${palette.label}",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Text(
            text = palette.label.substringBefore(" "),
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactToolRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.onSurface, maxLines = 1)
            Text(subtitle, fontSize = 10.5.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .crystalAuraSurface(shape = CircleShape, accent = accent, selected = selected)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
