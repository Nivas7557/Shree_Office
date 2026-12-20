package shree.office.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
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
import shree.office.ui.components.TemplatesGalleryDialog
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.suiteIcon
import shree.office.ui.theme.AppThemeMode
import shree.office.ui.theme.AppThemePalette
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import shree.office.ui.theme.glossyPill
import shree.office.ui.theme.glossySurface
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
    onSelectThemeMode: (AppThemeMode) -> Unit,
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
                    contentPadding = PaddingValues(top = 2.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    when (currentTab) {
                        SettingsHubTab.THEMES -> {
                            // 1) Compact 3-way Theme Mode Selector: Light | Dark | Glossy Polymorphic
                            item(key = "theme_mode_card") {
                                CompactThemeModeCard(
                                    currentMode = state.appThemeMode,
                                    isDarkPolarity = state.isDarkTheme,
                                    accent = colors.primary,
                                    paletteStops = state.themePalette.swatchStops,
                                    onSelectMode = onSelectThemeMode,
                                    onTogglePolarity = onToggleTheme
                                )
                            }

                            // 1b) Compact Glossy Ribbon & Workspace Settings launcher
                            if (onOpenRibbonSettings != null) {
                                item(key = "ribbon_settings_row") {
                                    val ribbonAccent = if (crystal.isDark) OfficeTokens.DocBlueSoft else OfficeTokens.DocBlue
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .glossySurface(shape = RoundedCornerShape(13.dp))
                                            .minimumInteractiveComponentSize()
                                            .clickable(onClick = onOpenRibbonSettings)
                                            .padding(horizontal = 11.dp, vertical = 8.dp)
                                            .testTag("settings_ribbon_workspace_row"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GlossyJewelIcon(
                                            icon = Icons.Default.Tune,
                                            colors = listOf(OfficeTokens.DocBlueSoft, OfficeTokens.DocBlue),
                                            contentDescription = "Ribbon and Workspace"
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Ribbon & Workspace",
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.5.sp,
                                                color = colors.onSurface
                                            )
                                            Text(
                                                text = "${state.ribbonDockPosition.label} • Word: ${state.wordRibbonConfig.mode.label} • Excel: ${state.excelRibbonConfig.mode.label}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = ribbonAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // 2) Full-Fill Glossy Color Palette Swatch Strip (Solid 4 / Gradient 4)
                            item(key = "palette_strip") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glossySurface(shape = RoundedCornerShape(13.dp))
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Palette,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Color Palette",
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.onSurface
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (crystal.isDark) Color.Black.copy(alpha = 0.24f)
                                                    else Color(0xFF0F172A).copy(alpha = 0.06f)
                                                )
                                                .padding(2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            listOf(false to "Solid", true to "Gradient").forEach { (isGrad, label) ->
                                                val active = paletteCategoryGradient == isGrad
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(if (active) colors.primary else Color.Transparent)
                                                        .clickable { paletteCategoryGradient = isGrad }
                                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (active) OfficeTokens.contrastInkOn(colors.primary) else colors.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    val displayPalettes = if (paletteCategoryGradient) AppThemePalette.GRADIENTS else AppThemePalette.SOLIDS
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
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

                            // 3) Full-Paper Glossy Preview Picker (compact height, auto-contrast ink on every paper)
                            item(key = "paper_strip") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glossySurface(shape = RoundedCornerShape(13.dp))
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Description,
                                            contentDescription = null,
                                            tint = if (crystal.isDark) OfficeTokens.DocBlueSoft else OfficeTokens.DocBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Default Word Paper",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        PaperTheme.entries.forEach { preset ->
                                            val selected = state.defaultPaperTheme == preset
                                            val pageBg = when (preset) {
                                                PaperTheme.CRISP -> OfficeTokens.PaperCrisp
                                                PaperTheme.SEPIA -> OfficeTokens.PaperSepia
                                                PaperTheme.SLATE -> OfficeTokens.PaperSlate
                                                PaperTheme.DARK -> OfficeTokens.PaperDark
                                            }
                                            val paperInk = if (preset == PaperTheme.SEPIA) Color(0xFF451A03) else OfficeTokens.contrastInkOn(pageBg)
                                            val tileScale by animateFloatAsState(
                                                targetValue = if (selected) 1.03f else 1f,
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                label = "paper_scale"
                                            )
                                            val shortName = when (preset) {
                                                PaperTheme.DARK -> "Obsidian"
                                                PaperTheme.CRISP -> "Crisp"
                                                PaperTheme.SEPIA -> "Sepia"
                                                PaperTheme.SLATE -> "Slate"
                                            }
                                            val selectedRing = colors.primary
                                            val defaultRim = if (pageBg == OfficeTokens.PaperDark || pageBg == OfficeTokens.PaperSlate) {
                                                Color.White.copy(alpha = 0.28f)
                                            } else {
                                                Color(0xFF0F172A).copy(alpha = 0.16f)
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .scale(tileScale)
                                                    .minimumInteractiveComponentSize()
                                                    .height(40.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(pageBg)
                                                    .border(
                                                        width = if (selected) 1.8.dp else 0.75.dp,
                                                        color = if (selected) selectedRing else defaultRim,
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable { onSelectDefaultPaper(preset) }
                                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    verticalArrangement = Arrangement.SpaceBetween,
                                                    horizontalAlignment = Alignment.Start
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "Aa",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = paperInk
                                                        )
                                                        if (selected) {
                                                            Icon(
                                                                imageVector = Icons.Default.CheckCircle,
                                                                contentDescription = "Selected ${preset.label}",
                                                                tint = selectedRing,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = shortName,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                        color = paperInk,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4) Compact Glossy Auto-Save Toggle Row
                            item(key = "autosave_row") {
                                CompactToggleRow(
                                    icon = Icons.Default.SaveAs,
                                    iconAccent = OfficeTokens.SheetGreen,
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
                                        .crystalSurface(shape = RoundedCornerShape(13.dp))
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Icon(
                                                Icons.Default.Memory,
                                                contentDescription = null,
                                                tint = OfficeTokens.adaptiveAccent(OfficeTokens.SheetGreen, crystal.isDark),
                                                modifier = Modifier.size(18.dp)
                                            )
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
                                            val freeRamAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DangerRed, crystal.isDark)
                                            Text(
                                                text = "Free RAM",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = freeRamAccent,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .background(freeRamAccent.copy(alpha = 0.14f))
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

                            // Compact 2-Column Organized Utility Tiles Grid
                            item(key = "tools_section_label") {
                                Text(
                                    text = "SUITE UTILITIES",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                                )
                            }
                            item(key = "tools_grid") {
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                                        CompactGridToolTile(
                                            title = "Import File",
                                            subtitle = "DOCX • XLSX • PPTX",
                                            icon = Icons.Default.UploadFile,
                                            accent = OfficeTokens.DocBlue,
                                            testTag = "tools_import_card",
                                            modifier = Modifier.weight(1f),
                                            onClick = onImportClick
                                        )
                                        CompactGridToolTile(
                                            title = "Templates",
                                            subtitle = "${OfficeTemplates.CATALOG.size} layouts",
                                            icon = Icons.Default.AutoAwesomeMosaic,
                                            accent = OfficeTokens.SlideOrange,
                                            testTag = "tools_templates_card",
                                            modifier = Modifier.weight(1f),
                                            onClick = { showTemplatesSheet = true }
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                                        CompactGridToolTile(
                                            title = "File Manager",
                                            subtitle = "${state.allFolders.size} folder(s)",
                                            icon = Icons.Default.FolderOpen,
                                            accent = OfficeTokens.FolderAmber,
                                            testTag = "tools_folders_card",
                                            modifier = Modifier.weight(1f),
                                            onClick = onOpenFolders
                                        )
                                        CompactGridToolTile(
                                            title = "Formulas",
                                            subtitle = "${FormulaCatalog.FUNCTIONS.size} functions",
                                            icon = Icons.Default.Functions,
                                            accent = OfficeTokens.SheetGreen,
                                            testTag = "tools_fx_card",
                                            modifier = Modifier.weight(1f),
                                            onClick = { showFormulaRefDialog = true }
                                        )
                                    }
                                    if (onOpenLocalShare != null) {
                                        CompactToolRow(
                                            title = "Local Wi-Fi Share",
                                            subtitle = "QR code • offline transfer between devices",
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

            // Sleek Compact Bottom Thumb-Zone Pill Switcher (Themes | Tools | AI) with clear right-side FAB spacing
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 74.dp, bottom = 8.dp, top = 2.dp)
                    .glossySurface(shape = RoundedCornerShape(13.dp), elevated = true)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                SettingsHubTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val activeGradient = state.themePalette.swatchStops
                    val contentTint by animateColorAsState(
                        targetValue = if (selected) {
                            if (crystal.glossyPolymorphic) Color.White else OfficeTokens.contrastInkOn(colors.primary)
                        } else colors.onSurfaceVariant,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "hub_bottom_tab_ink"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .then(
                                if (selected) {
                                    if (crystal.glossyPolymorphic) {
                                        Modifier.glossyPill(
                                            shape = RoundedCornerShape(9.dp),
                                            colors = activeGradient,
                                            borderColor = Color.White.copy(alpha = 0.40f),
                                            borderWidth = 0.7.dp
                                        )
                                    } else {
                                        Modifier
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(colors.primary)
                                    }
                                } else {
                                    Modifier.clip(RoundedCornerShape(9.dp))
                                }
                            )
                            .clickable { activeTab = tab }
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                            .testTag("settings_tab_${tab.name.lowercase()}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = contentTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = tab.label,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = contentTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // Crystal Templates Gallery Modal (%-based)
    if (showTemplatesSheet) {
        TemplatesGalleryDialog(
            onDismiss = { showTemplatesSheet = false },
            onSelectTemplate = onSelectTemplate
        )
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
                    val sheetAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SheetGreen, crystal.isDark)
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
                            focusedBorderColor = sheetAccent,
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
                                    Text(fn.name, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = sheetAccent)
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
private fun GlossyJewelIcon(
    icon: ImageVector,
    colors: List<Color>,
    contentDescription: String? = null
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .glossyPill(
                shape = RoundedCornerShape(9.dp),
                colors = colors,
                borderColor = Color.White.copy(alpha = 0.50f),
                borderWidth = 0.85.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun CompactToggleRow(
    icon: ImageVector,
    iconAccent: Color,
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
            .glossySurface(shape = RoundedCornerShape(13.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlossyJewelIcon(
            icon = icon,
            colors = listOf(iconAccent, iconAccent.copy(alpha = 0.72f))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.onSurface)
            Text(subtitle, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = iconAccent,
                uncheckedThumbColor = colors.onSurfaceVariant,
                uncheckedTrackColor = colors.surfaceVariant
            ),
            modifier = Modifier.testTag(switchTag)
        )
    }
}

@Composable
private fun CompactThemeModeCard(
    currentMode: AppThemeMode,
    isDarkPolarity: Boolean,
    accent: Color,
    paletteStops: List<Color>,
    onSelectMode: (AppThemeMode) -> Unit,
    onTogglePolarity: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .crystalSurface(shape = RoundedCornerShape(13.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = when (currentMode) {
                        AppThemeMode.LIGHT -> Icons.Default.LightMode
                        AppThemeMode.DARK -> Icons.Default.DarkMode
                        AppThemeMode.GLOSSY -> Icons.Default.AutoAwesome
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Appearance",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = when (currentMode) {
                            AppThemeMode.LIGHT -> "Clean flat studio light"
                            AppThemeMode.DARK -> "Clean matte desktop dark"
                            AppThemeMode.GLOSSY -> if (isDarkPolarity) "Custom dark glossy polymorphic" else "Custom light glossy polymorphic"
                        },
                        fontSize = 10.5.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (currentMode == AppThemeMode.GLOSSY) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (crystal.isDark) Color.White.copy(alpha = 0.08f)
                            else Color(0xFF0F172A).copy(alpha = 0.06f)
                        )
                        .clickable(onClick = onTogglePolarity)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                        .testTag("settings_glossy_polarity_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isDarkPolarity) Icons.Default.DarkMode else Icons.Default.LightMode,
                        contentDescription = if (isDarkPolarity) "Switch glossy to light" else "Switch glossy to dark",
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isDarkPolarity) "Dark" else "Light",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                }
            }
        }

        // Compact 3-way segmented bar: Light | Dark | Glossy
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (crystal.isDark) Color.Black.copy(alpha = 0.28f)
                    else Color(0xFF0F172A).copy(alpha = 0.06f)
                )
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            AppThemeMode.entries.forEach { mode ->
                val selected = currentMode == mode
                val icon = when (mode) {
                    AppThemeMode.LIGHT -> Icons.Default.LightMode
                    AppThemeMode.DARK -> Icons.Default.DarkMode
                    AppThemeMode.GLOSSY -> Icons.Default.AutoAwesome
                }
                val contentInk = if (selected) {
                    if (mode == AppThemeMode.GLOSSY) Color.White
                    else OfficeTokens.contrastInkOn(accent)
                } else {
                    colors.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .then(
                            if (selected) {
                                if (mode == AppThemeMode.GLOSSY) {
                                    Modifier.glossyPill(
                                        shape = RoundedCornerShape(7.dp),
                                        colors = paletteStops,
                                        borderColor = Color.White.copy(alpha = 0.38f),
                                        borderWidth = 0.7.dp
                                    )
                                } else {
                                    Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(accent)
                                }
                            } else {
                                Modifier.clip(RoundedCornerShape(7.dp))
                            }
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("settings_theme_mode_${mode.name.lowercase()}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = mode.label,
                        tint = contentInk,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = mode.label,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = contentInk,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// Compact full-palette glossy swatch tile (4 across — entire tile filled with rich palette gradient, single clean border)
@Composable
private fun CompactPaletteChip(
    palette: AppThemePalette,
    selected: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalTheme.current
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "palette_scale"
    )
    val swatchBrush = Brush.linearGradient(palette.swatchStops)
    val rimColor = if (selected) {
        if (isDark) Color.White else Color(0xFF0F172A)
    } else {
        crystal.hairlineBorder
    }

    Box(
        modifier = modifier
            .scale(scale)
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(swatchBrush)
            .drawWithCache {
                val bottomScrim = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.38f)),
                    startY = size.height * 0.48f,
                    endY = size.height
                )
                onDrawBehind {
                    drawRect(brush = bottomScrim)
                }
            }
            .border(
                width = if (selected) 1.8.dp else 0.75.dp,
                color = rimColor,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag("palette_${palette.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (palette.isGradient) Icons.Default.Gradient else Icons.Default.Lens,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(12.dp)
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.95f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected ${palette.label}",
                        tint = palette.swatchStops.last(),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        Text(
            text = palette.label.substringBefore(" "),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart)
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
            .glossySurface(shape = RoundedCornerShape(13.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlossyJewelIcon(
            icon = icon,
            colors = listOf(accent, accent.copy(alpha = 0.72f)),
            contentDescription = title
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.onSurface, maxLines = 1)
            Text(subtitle, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun CompactGridToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .glossySurface(shape = RoundedCornerShape(13.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlossyJewelIcon(
                icon = icon,
                colors = listOf(accent, accent.copy(alpha = 0.72f)),
                contentDescription = title
            )
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(15.dp))
        }
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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
