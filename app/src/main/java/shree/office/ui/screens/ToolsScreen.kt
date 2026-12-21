package shree.office.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import shree.office.data.OfficeTemplateItem
import shree.office.data.OfficeTemplates
import shree.office.engine.CrashLogger
import shree.office.engine.FormulaCatalog
import shree.office.model.PaperTheme
import shree.office.ui.components.AiEngineInteractivePanel
import shree.office.ui.components.CrashLoggerDialog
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
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.glossyPill
import shree.office.viewmodel.OfficeUiState
import java.util.Locale

private enum class SettingsHubTab(val label: String, val icon: ImageVector) {
    THEMES("Appearance", Icons.Default.Palette),
    TOOLS("Workspace", Icons.Default.Tune),
    AI("Assistant", Icons.Default.AutoAwesome)
}

// Open Layered Studio for Appearance, Workspace Utilities & AI Assistant (zero boxed 2x2 tile clutter).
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
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    var activeTab by remember { mutableStateOf(SettingsHubTab.THEMES) }
    var paletteCategoryGradient by remember(state.themePalette) { mutableStateOf(state.themePalette.isGradient) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showFormulaRefDialog by remember { mutableStateOf(false) }
    var showCrashLoggerDialog by remember { mutableStateOf(false) }

    val crashLogs by CrashLogger.logs.collectAsStateWithLifecycle()

    val totalBytes = remember(state.recentFiles) { state.recentFiles.sumOf { it.sizeBytes } }
    val storageText = remember(totalBytes) {
        when {
            totalBytes < 1024 -> "$totalBytes B"
            totalBytes < 1024 * 1024 -> "${totalBytes / 1024} KB"
            else -> String.format(Locale.US, "%.1f MB", totalBytes / (1024f * 1024f))
        }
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
                .widthIn(max = 760.dp)
        ) {
            // Editorial Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (activeTab) {
                            SettingsHubTab.THEMES -> "Studio Appearance"
                            SettingsHubTab.TOOLS -> "Workspace Tools"
                            SettingsHubTab.AI -> "Smart Assistant"
                        },
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                        color = colors.onBackground
                    )
                    Text(
                        text = "${state.recentFiles.size} files • $storageText • ${if (state.openTabs.isEmpty()) "Memory Idle" else "${state.openTabs.size} active"}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (crashLogs.isNotEmpty()) {
                val latest = crashLogs.first()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                        .padding(bottom = 8.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(OfficeTokens.DangerRed.copy(alpha = 0.13f))
                        .clickable { showCrashLoggerDialog = true }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("tools_crash_alert_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.BugReport, contentDescription = null, tint = OfficeTokens.DangerRed, modifier = Modifier.size(19.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${crashLogs.size} crash log(s) captured",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = OfficeTokens.DangerRed
                        )
                        Text(
                            text = "${latest.rootCauseClass.substringAfterLast('.')} at ${latest.appLocation}",
                            fontSize = 11.sp,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("Inspect", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DangerRed)
                }
            }

            // Clean Top Underline Tabs — keeps bottom edge uncluttered above FAB & NavigationBar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                SettingsHubTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { activeTab = tab }
                            .padding(top = 4.dp)
                            .testTag("settings_tab_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tab.label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.onBackground else colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(if (selected) colors.primary else Color.Transparent)
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.65.dp, color = crystal.hairlineBorder.copy(alpha = 0.55f))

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
                    contentPadding = PaddingValues(top = 14.dp, bottom = 96.dp)
                ) {
                    when (currentTab) {
                        SettingsHubTab.THEMES -> {
                            // 1) Open Hero Appearance Studio Banner (no outer border box!)
                            item(key = "appearance_studio") {
                                StudioAppearanceStrip(
                                    currentMode = state.appThemeMode,
                                    isDarkPolarity = state.isDarkTheme,
                                    accent = colors.primary,
                                    paletteStops = state.themePalette.swatchStops,
                                    hPad = hPad,
                                    onSelectMode = onSelectThemeMode,
                                    onTogglePolarity = onToggleTheme
                                )
                            }

                            // 2) Open Palette Orb Rail
                            item(key = "palette_rail") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "COLOR PALETTE",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.9.sp,
                                            color = colors.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(false to "Solid", true to "Gradient").forEach { (isGrad, label) ->
                                                val active = paletteCategoryGradient == isGrad
                                                Text(
                                                    text = label,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (active) colors.primary else colors.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .background(if (active) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
                                                        .clickable { paletteCategoryGradient = isGrad }
                                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }

                                    val palettes = if (paletteCategoryGradient) AppThemePalette.GRADIENTS else AppThemePalette.SOLIDS
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        palettes.forEach { pal ->
                                            PaletteOrbItem(
                                                palette = pal,
                                                selected = state.themePalette == pal,
                                                isDark = state.isDarkTheme,
                                                onClick = { onSelectThemePalette(pal) }
                                            )
                                        }
                                    }
                                }
                            }

                            // 3) Open Miniature Paper Swatches Row
                            item(key = "paper_strip") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "DEFAULT DOCUMENT PAPER",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.9.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        PaperTheme.entries.forEach { preset ->
                                            PaperSheetSwatch(
                                                preset = preset,
                                                selected = state.defaultPaperTheme == preset,
                                                accent = colors.primary,
                                                modifier = Modifier.weight(1f),
                                                onClick = { onSelectDefaultPaper(preset) }
                                            )
                                        }
                                    }
                                }
                            }

                            // 4) Divider-Separated Workspace Preferences
                            item(key = "prefs_header") {
                                Text(
                                    text = "BEHAVIOR & LAYOUT",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(start = hPad, end = hPad, top = 12.dp, bottom = 4.dp)
                                )
                            }
                            item(key = "autosave_row") {
                                OpenPreferenceSwitchRow(
                                    icon = Icons.Default.SaveAs,
                                    accent = OfficeTokens.SheetGreen,
                                    title = "Smart Auto-Save",
                                    subtitle = "Persist document edits automatically in the background",
                                    checked = state.autoSaveEnabled,
                                    switchTag = "settings_autosave_switch",
                                    hPad = hPad,
                                    onToggle = onToggleAutoSave
                                )
                                HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.45f), modifier = Modifier.padding(start = hPad + 52.dp, end = hPad))
                            }
                            if (onOpenRibbonSettings != null) {
                                item(key = "ribbon_settings_row") {
                                    OpenDirectoryRow(
                                        icon = Icons.Default.Tune,
                                        accent = OfficeTokens.DocBlue,
                                        title = "Ribbon & Workspace",
                                        subtitle = "${state.ribbonDockPosition.label} • Writer: ${state.wordRibbonConfig.mode.label} • Sheets: ${state.excelRibbonConfig.mode.label}",
                                        trailingBadge = "Customize",
                                        testTag = "settings_ribbon_workspace_row",
                                        hPad = hPad,
                                        onClick = onOpenRibbonSettings
                                    )
                                }
                            }
                        }

                        SettingsHubTab.TOOLS -> {
                            // Open Active Windows Rail
                            item(key = "ram_strip") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (state.openTabs.isEmpty()) "ACTIVE WINDOWS (IDLE)" else "ACTIVE WINDOWS (${state.openTabs.size})",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.9.sp,
                                            color = colors.onSurfaceVariant
                                        )
                                        if (state.openTabs.isNotEmpty()) {
                                            val freeAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DangerRed, crystal.isDark)
                                            Text(
                                                text = "Close All",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = freeAccent,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .clickable(onClick = onCloseAllTabs)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                                    .testTag("tools_close_all_tabs")
                                            )
                                        }
                                    }

                                    if (state.openTabs.isEmpty()) {
                                        Text(
                                            text = "No documents held in memory right now.",
                                            fontSize = 12.5.sp,
                                            color = colors.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = hPad)
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = hPad),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            state.openTabs.forEach { tab ->
                                                val accent = suiteAccentColor(tab.type)
                                                Row(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .background(accent.copy(alpha = if (crystal.isDark) 0.18f else 0.11f))
                                                        .clickable { onSelectOpenTab(tab.tabId) }
                                                        .padding(start = 12.dp, end = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(suiteIcon(tab.type), contentDescription = tab.type.displayName, tint = accent, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = tab.fileEntry.title,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.widthIn(max = 120.dp)
                                                    )
                                                    IconButton(onClick = { onCloseOpenTab(tab.tabId) }) {
                                                        Icon(Icons.Default.Close, contentDescription = "Close ${tab.fileEntry.title}", tint = colors.onSurfaceVariant, modifier = Modifier.size(15.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = hPad))
                            }

                            item(key = "tools_section_label") {
                                Text(
                                    text = "SUITE UTILITIES",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(start = hPad, end = hPad, top = 14.dp, bottom = 4.dp)
                                )
                            }

                            item(key = "tools_list") {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    OpenDirectoryRow(
                                        icon = Icons.Default.AutoAwesomeMosaic,
                                        accent = OfficeTokens.SlideOrange,
                                        title = "Template Studio",
                                        subtitle = "Ready-to-edit letters, resumes, invoices & spreadsheets",
                                        trailingBadge = "${OfficeTemplates.CATALOG.size}",
                                        testTag = "tools_templates_card",
                                        hPad = hPad,
                                        onClick = { showTemplatesSheet = true }
                                    )
                                    HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.42f), modifier = Modifier.padding(start = hPad + 52.dp, end = hPad))

                                    OpenDirectoryRow(
                                        icon = Icons.Default.UploadFile,
                                        accent = OfficeTokens.DocBlue,
                                        title = "Import Document",
                                        subtitle = "Open DOCX, XLSX, PPTX, or PDF files from device storage",
                                        testTag = "tools_import_card",
                                        hPad = hPad,
                                        onClick = onImportClick
                                    )
                                    HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.42f), modifier = Modifier.padding(start = hPad + 52.dp, end = hPad))

                                    OpenDirectoryRow(
                                        icon = Icons.Default.FolderOpen,
                                        accent = OfficeTokens.FolderAmber,
                                        title = "Folder Explorer",
                                        subtitle = "Browse directories, create folders & organize files",
                                        trailingBadge = "${state.allFolders.size}",
                                        testTag = "tools_folders_card",
                                        hPad = hPad,
                                        onClick = onOpenFolders
                                    )
                                    HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.42f), modifier = Modifier.padding(start = hPad + 52.dp, end = hPad))

                                    OpenDirectoryRow(
                                        icon = Icons.Default.Functions,
                                        accent = OfficeTokens.SheetGreen,
                                        title = "Formula Catalog",
                                        subtitle = "Browse syntax & examples across all spreadsheet functions",
                                        trailingBadge = "${FormulaCatalog.FUNCTIONS.size}",
                                        testTag = "tools_fx_card",
                                        hPad = hPad,
                                        onClick = { showFormulaRefDialog = true }
                                    )
                                    if (onOpenLocalShare != null) {
                                        HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.42f), modifier = Modifier.padding(start = hPad + 52.dp, end = hPad))
                                        OpenDirectoryRow(
                                            icon = Icons.Default.WifiTethering,
                                            accent = OfficeTokens.SheetGreen,
                                            title = "Local Wi-Fi Share",
                                            subtitle = "Transfer documents offline over LAN with QR code",
                                            testTag = "tools_wifi_share_card",
                                            hPad = hPad,
                                            onClick = onOpenLocalShare
                                        )
                                    }
                                    if (onOpenRibbonSettings != null) {
                                        HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.42f), modifier = Modifier.padding(start = hPad + 52.dp, end = hPad))
                                        OpenDirectoryRow(
                                            icon = Icons.Default.DashboardCustomize,
                                            accent = OfficeTokens.DocBlue,
                                            title = "Ribbon & Dock Layout",
                                            subtitle = "Configure toolbar density, tabs & quick access items",
                                            testTag = "tools_ribbon_layout_row",
                                            hPad = hPad,
                                            onClick = onOpenRibbonSettings
                                        )
                                    }
                                    HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.42f), modifier = Modifier.padding(start = hPad + 52.dp, end = hPad))
                                    val latestCrash = crashLogs.firstOrNull()
                                    OpenDirectoryRow(
                                        icon = Icons.Default.BugReport,
                                        accent = if (crashLogs.isEmpty()) OfficeTokens.SheetGreen else OfficeTokens.DangerRed,
                                        title = "Crash Logs & Diagnostics",
                                        subtitle = if (latestCrash == null) {
                                            "No crashes recorded • tap for device diagnostics"
                                        } else {
                                            "Latest: ${latestCrash.rootCauseClass.substringAfterLast('.')} at ${latestCrash.appLocation}"
                                        },
                                        trailingBadge = if (crashLogs.isEmpty()) "OK" else "${crashLogs.size}",
                                        testTag = "tools_crash_logger_row",
                                        hPad = hPad,
                                        onClick = { showCrashLoggerDialog = true }
                                    )
                                }
                            }
                        }

                        SettingsHubTab.AI -> {
                            item(key = "ai_inline_panel") {
                                Box(modifier = Modifier.padding(horizontal = hPad)) {
                                    AiEngineInteractivePanel()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTemplatesSheet) {
        TemplatesGalleryDialog(
            onDismiss = { showTemplatesSheet = false },
            onSelectTemplate = onSelectTemplate
        )
    }

    if (showFormulaRefDialog) {
        FormulaCatalogModal(onDismiss = { showFormulaRefDialog = false })
    }

    if (showCrashLoggerDialog) {
        CrashLoggerDialog(
            openTabCount = state.openTabs.size,
            onDismiss = { showCrashLoggerDialog = false }
        )
    }
}

@Composable
private fun StudioAppearanceStrip(
    currentMode: AppThemeMode,
    isDarkPolarity: Boolean,
    accent: Color,
    paletteStops: List<Color>,
    hPad: androidx.compose.ui.unit.Dp,
    onSelectMode: (AppThemeMode) -> Unit,
    onTogglePolarity: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = hPad),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "THEME SURFACE",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = when (currentMode) {
                        AppThemeMode.LIGHT -> "Clean flat daylight workspace"
                        AppThemeMode.DARK -> "Focused low-glare studio dark"
                        AppThemeMode.GLOSSY -> if (isDarkPolarity) "Luminous dark polymorphic glass" else "Luminous light polymorphic glass"
                    },
                    fontSize = 12.sp,
                    color = colors.onSurface
                )
            }
            if (currentMode == AppThemeMode.GLOSSY) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .clickable(onClick = onTogglePolarity)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("settings_glossy_polarity_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isDarkPolarity) Icons.Default.DarkMode else Icons.Default.LightMode,
                        contentDescription = if (isDarkPolarity) "Switch glossy to light" else "Switch glossy to dark",
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isDarkPolarity) "Dark Glass" else "Light Glass",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }
        }

        // Seamless pill selector (no outer bordered rectangle)
        val trackBg = if (crystal.isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.055f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(trackBg)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AppThemeMode.entries.forEach { mode ->
                val selected = currentMode == mode
                val icon = when (mode) {
                    AppThemeMode.LIGHT -> Icons.Default.LightMode
                    AppThemeMode.DARK -> Icons.Default.DarkMode
                    AppThemeMode.GLOSSY -> Icons.Default.AutoAwesome
                }
                val ink = if (selected) {
                    if (mode == AppThemeMode.GLOSSY) Color.White else OfficeTokens.contrastInkOn(accent)
                } else colors.onSurfaceVariant

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .then(
                            if (selected) {
                                if (mode == AppThemeMode.GLOSSY) {
                                    Modifier.glossyPill(
                                        shape = CircleShape,
                                        colors = paletteStops,
                                        borderColor = Color.White.copy(alpha = 0.35f),
                                        borderWidth = 0.6.dp
                                    )
                                } else {
                                    Modifier.clip(CircleShape).background(accent)
                                }
                            } else Modifier.clip(CircleShape)
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                        .testTag("settings_theme_mode_${mode.name.lowercase()}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = mode.label, tint = ink, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(mode.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = ink, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PaletteOrbItem(
    palette: AppThemePalette,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "orb_scale"
    )
    val ringColor = if (isDark) Color.White else Color(0xFF0F172A)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("palette_${palette.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(Brush.linearGradient(palette.swatchStops))
                .then(if (selected) Modifier.border(2.2.dp, ringColor, CircleShape) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = "Selected ${palette.label}", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            text = palette.label.substringBefore(" "),
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun PaperSheetSwatch(
    preset: PaperTheme,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val pageBg = when (preset) {
        PaperTheme.CRISP -> OfficeTokens.PaperCrisp
        PaperTheme.SEPIA -> OfficeTokens.PaperSepia
        PaperTheme.SLATE -> OfficeTokens.PaperSlate
        PaperTheme.DARK -> OfficeTokens.PaperDark
    }
    val paperInk = if (preset == PaperTheme.SEPIA) Color(0xFF451A03) else OfficeTokens.contrastInkOn(pageBg)
    val shortName = when (preset) {
        PaperTheme.DARK -> "Obsidian"
        PaperTheme.CRISP -> "Crisp"
        PaperTheme.SEPIA -> "Sepia"
        PaperTheme.SLATE -> "Slate"
    }
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(pageBg)
                .border(
                    width = if (selected) 2.dp else 0.7.dp,
                    color = if (selected) accent else Color.Gray.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(8.dp)
        ) {
            Text("Aa", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = paperInk, modifier = Modifier.align(Alignment.TopStart))
            if (selected) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Selected ${preset.label}", tint = accent, modifier = Modifier.size(15.dp).align(Alignment.BottomEnd))
            }
        }
        Text(
            text = shortName,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun OpenDirectoryRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    hPad: androidx.compose.ui.unit.Dp,
    testTag: String,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = hPad, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onSurface, maxLines = 1)
            Text(subtitle, fontSize = 11.5.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailingBadge != null) {
            Text(
                text = trailingBadge,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun OpenPreferenceSwitchRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    switchTag: String,
    hPad: androidx.compose.ui.unit.Dp,
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggle)
            .padding(horizontal = hPad, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onSurface)
            Text(subtitle, fontSize = 11.5.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = colors.onSurfaceVariant,
                uncheckedTrackColor = colors.surfaceVariant
            ),
            modifier = Modifier.testTag(switchTag)
        )
    }
}

@Composable
private fun FormulaCatalogModal(onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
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
        onDismissRequest = onDismiss,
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
                    IconButton(onClick = onDismiss) {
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
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(filtered, key = { it.name }) { fn ->
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(fn.name, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFamily, fontSize = 12.5.sp, color = sheetAccent)
                                Text(fn.category, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.primary)
                            }
                            Text(fn.syntax, fontSize = 11.sp, fontFamily = JetBrainsMonoFamily, color = colors.onSurface)
                            Text(fn.description, fontSize = 11.sp, color = colors.onSurfaceVariant)
                        }
                        HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}
