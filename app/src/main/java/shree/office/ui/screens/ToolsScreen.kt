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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import shree.office.data.OfficeTemplateItem
import shree.office.data.OfficeTemplates
import shree.office.engine.AiSettingsStore
import shree.office.engine.CrashLogger
import shree.office.engine.FormulaCatalog
import shree.office.model.PaperTheme
import shree.office.model.TabSleepMode
import shree.office.ui.components.AiEngineInteractivePanel
import shree.office.ui.components.CrashLoggerDialog
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.TemplatesGalleryDialog
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.springPressScale
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.suiteIcon
import shree.office.ui.theme.AppThemePalette
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import shree.office.ui.theme.glossyPill
import shree.office.viewmodel.OfficeUiState
import shree.office.viewmodel.RibbonLayoutMode
import java.util.Locale

private enum class SettingsHubTab(val label: String, val icon: ImageVector) {
    SETTINGS("Settings", Icons.Default.Tune),
    THEMES("Themes", Icons.Default.Palette),
    AI("AI", Icons.Default.AutoAwesome)
}

// Thumb-zoned architectural Tools Studio combining App Settings (Profiles, Tabs, Auto-Save), Themes (Theme Surface + Palettes), and AI Profiles
@Composable
fun ToolsScreen(
    state: OfficeUiState,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetGlossyPolymorphic: (Boolean) -> Unit,
    onSelectThemePalette: (AppThemePalette) -> Unit,
    onSelectRibbonLayoutMode: (RibbonLayoutMode) -> Unit,
    onSetMaxOpenTabs: (Int) -> Unit,
    onSelectTabSleepMode: (TabSleepMode) -> Unit,
    onToggleAutoSave: () -> Unit,
    onSetAutoSaveIntervalSec: (Int) -> Unit,
    onSetAutoSaveOnTabSwitch: (Boolean) -> Unit,
    onSetAiAutoNamingEnabled: (Boolean) -> Unit,
    onSelectDefaultPaper: (PaperTheme) -> Unit,
    onSelectTemplate: (OfficeTemplateItem) -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onCloseOpenTab: (String) -> Unit,
    onCloseAllTabs: () -> Unit,
    onOpenLocalShare: (() -> Unit)? = null,
    onOpenRibbonSettings: (() -> Unit)? = null,
    onSetSpringAnimations: (Boolean) -> Unit = {},
    onSetGlassPopups: (Boolean) -> Unit = {},
    onSetTapAgainContext: (Boolean) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    var activeTab by remember { mutableStateOf(SettingsHubTab.SETTINGS) }
    var paletteCategoryGradient by remember(state.themePalette) { mutableStateOf(state.themePalette.isGradient) }
    var aiConfig by remember { mutableStateOf(AiSettingsStore.load(context)) }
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
                .widthIn(max = 780.dp)
        ) {
            // Clean lightweight header showing active section & status badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.primary.copy(alpha = 0.22f),
                                    (state.themePalette.swatchStops.lastOrNull() ?: colors.primary).copy(alpha = 0.12f)
                                )
                            )
                        )
                        .border(0.55.dp, crystal.hairlineBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(activeTab.icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(19.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (activeTab) {
                            SettingsHubTab.SETTINGS -> "Suite Settings"
                            SettingsHubTab.THEMES -> "Studio Themes"
                            SettingsHubTab.AI -> "AI Profile Settings"
                        },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        color = colors.onBackground
                    )
                    Text(
                        text = when (activeTab) {
                            SettingsHubTab.SETTINGS -> "${state.ribbonLayoutMode.label} • ${state.openTabs.size}/${state.maxOpenTabs} tabs • $storageText"
                            SettingsHubTab.THEMES -> "${state.surfaceModeBadge} • ${state.themePalette.label}"
                            SettingsHubTab.AI -> "Configure local or private API AI engine"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = when (activeTab) {
                        SettingsHubTab.SETTINGS -> state.tabSleepMode.label
                        SettingsHubTab.THEMES -> state.surfaceModeBadge
                        SettingsHubTab.AI -> aiConfig.activeTier.label
                    },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            if (crashLogs.isNotEmpty()) {
                val latest = crashLogs.first()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                        .padding(bottom = 8.dp)
                        .minimumInteractiveComponentSize()
                        .crystalAuraSurface(shape = RoundedCornerShape(15.dp), accent = OfficeTokens.DangerRed, selected = true)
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

            // Main scrollable canvas above bottom thumb switcher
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (currentTab) {
                        SettingsHubTab.SETTINGS -> {
                            // 1) Suite Experience Profile (Essentials | Advanced | Custom)
                            item(key = "suite_profile_card") {
                                SuiteProfileSelectorCard(
                                    currentMode = state.ribbonLayoutMode,
                                    dockLabel = state.ribbonDockPosition.label,
                                    hPad = hPad,
                                    onSelectMode = onSelectRibbonLayoutMode,
                                    onOpenCustomize = onOpenRibbonSettings
                                )
                            }

                            // 2) Tab Limits & Sleep Engine Card (Max Open Tabs + Sleep Mode + Active Memory Tabs)
                            item(key = "tab_sleep_engine_card") {
                                TabLimitAndSleepCard(
                                    maxOpenTabs = state.maxOpenTabs,
                                    sleepMode = state.tabSleepMode,
                                    openTabs = state.openTabs,
                                    activeTabId = state.activeTabId,
                                    hPad = hPad,
                                    onSetMaxOpenTabs = onSetMaxOpenTabs,
                                    onSelectSleepMode = onSelectTabSleepMode,
                                    onSelectOpenTab = onSelectOpenTab,
                                    onCloseOpenTab = onCloseOpenTab,
                                    onCloseAllTabs = onCloseAllTabs
                                )
                            }

                            // 3) Custom Auto-Save & Core Suite Utilities
                            item(key = "behavior_utilities") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "AUTO-SAVE & SMART NAMING",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.9.sp,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    AutoSaveCustomSettingsCard(
                                        autoSaveEnabled = state.autoSaveEnabled,
                                        intervalSec = state.autoSaveIntervalSec,
                                        saveOnTabSwitch = state.autoSaveOnTabSwitch,
                                        aiAutoNamingEnabled = state.aiAutoNamingEnabled,
                                        onToggleAutoSave = onToggleAutoSave,
                                        onSelectInterval = onSetAutoSaveIntervalSec,
                                        onSetSaveOnTabSwitch = onSetAutoSaveOnTabSwitch,
                                        onSetAiAutoNaming = onSetAiAutoNamingEnabled
                                    )
                                    Text(
                                        text = "MOTION & INTERACTION",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.9.sp,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                    )
                                    OpenPreferenceSwitchRow(
                                        icon = Icons.Default.Animation,
                                        accent = colors.primary,
                                        title = "Spring Micro-Animations",
                                        subtitle = "Smooth 0.95→1.0 tactile press bounce (no vibration)",
                                        checked = state.springAnimationsEnabled,
                                        switchTag = "settings_spring_anim_switch",
                                        onToggle = { onSetSpringAnimations(!state.springAnimationsEnabled) }
                                    )
                                    OpenPreferenceSwitchRow(
                                        icon = Icons.Default.BlurOn,
                                        accent = OfficeTokens.AccentCyan,
                                        title = "Crystal Glass Popups",
                                        subtitle = "Frosted translucent rounded menus with hairline rim",
                                        checked = state.glassPopupsEnabled,
                                        switchTag = "settings_glass_popups_switch",
                                        onToggle = { onSetGlassPopups(!state.glassPopupsEnabled) }
                                    )
                                    OpenPreferenceSwitchRow(
                                        icon = Icons.Default.TouchApp,
                                        accent = OfficeTokens.SheetGreen,
                                        title = "Tap-Again Quick Menu",
                                        subtitle = "Tap selected cell/header again to open quick bubble",
                                        checked = state.tapAgainContextMenuEnabled,
                                        switchTag = "settings_tap_again_ctx_switch",
                                        onToggle = { onSetTapAgainContext(!state.tapAgainContextMenuEnabled) }
                                    )
                                    Text(
                                        text = "SUITE UTILITIES",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.9.sp,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        StudioBentoTile(
                                            icon = Icons.Default.AutoAwesomeMosaic,
                                            accent = OfficeTokens.SlideOrange,
                                            title = "Template Studio",
                                            subtitle = "Letters, resumes & sheets",
                                            badge = "${OfficeTemplates.CATALOG.size}",
                                            testTag = "tools_templates_card",
                                            modifier = Modifier.weight(1f),
                                            onClick = { showTemplatesSheet = true }
                                        )
                                        StudioBentoTile(
                                            icon = Icons.Default.Functions,
                                            accent = OfficeTokens.SheetGreen,
                                            title = "Formula Catalog",
                                            subtitle = "Syntax & live examples",
                                            badge = "${FormulaCatalog.FUNCTIONS.size}",
                                            testTag = "tools_fx_card",
                                            modifier = Modifier.weight(1f),
                                            onClick = { showFormulaRefDialog = true }
                                        )
                                    }
                                    if (onOpenLocalShare != null) {
                                        OpenDirectoryCardRow(
                                            icon = Icons.Default.WifiTethering,
                                            accent = OfficeTokens.SheetGreen,
                                            title = "Local Wi-Fi Share",
                                            subtitle = "Transfer documents offline over LAN with QR code",
                                            trailingBadge = "LAN",
                                            testTag = "tools_wifi_share_card",
                                            onClick = onOpenLocalShare
                                        )
                                    }
                                    val latestCrash = crashLogs.firstOrNull()
                                    OpenDirectoryCardRow(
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
                                        onClick = { showCrashLoggerDialog = true }
                                    )
                                }
                            }
                        }

                        SettingsHubTab.THEMES -> {
                            // 1) Main Theme Surface Card with live surface pill + side-by-side Dark Mode & Glossy sliders
                            item(key = "theme_surface_main") {
                                ThemeSurfaceMainCard(
                                    isDarkTheme = state.isDarkTheme,
                                    glossyPolymorphic = state.glossyPolymorphic,
                                    surfaceModeBadge = state.surfaceModeBadge,
                                    accent = colors.primary,
                                    paletteStops = state.themePalette.swatchStops,
                                    hPad = hPad,
                                    onSetDarkTheme = onSetDarkTheme,
                                    onSetGlossy = onSetGlossyPolymorphic
                                )
                            }

                            // 2) Curated Solid & Gradient Theme Palettes directly underneath Theme Surface
                            item(key = "palette_rail") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad)
                                        .crystalSurface(shape = RoundedCornerShape(18.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = "THEMES",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.9.sp,
                                                color = colors.onSurfaceVariant
                                            )
                                            Text(
                                                text = state.themePalette.label,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.onSurface
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (crystal.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.045f))
                                                .padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            listOf(false to "Solid", true to "Gradient").forEach { (isGrad, label) ->
                                                val active = paletteCategoryGradient == isGrad
                                                Text(
                                                    text = label,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (active) colors.primary else colors.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .background(if (active) colors.primary.copy(alpha = 0.16f) else Color.Transparent)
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
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        palettes.forEach { pal ->
                                            PaletteSwatchCard(
                                                palette = pal,
                                                selected = state.themePalette == pal,
                                                isDark = state.isDarkTheme,
                                                onClick = { onSelectThemePalette(pal) }
                                            )
                                        }
                                    }
                                }
                            }

                            // 3) Default Document Paper Card
                            item(key = "paper_strip") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad)
                                        .crystalSurface(shape = RoundedCornerShape(18.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "DEFAULT DOCUMENT PAPER",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.9.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                        }

                        SettingsHubTab.AI -> {
                            // Pure AI Engine Profile Settings ONLY (Zero-RAM / Local Models / Private API)
                            item(key = "ai_profile_only_card") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad)
                                        .crystalSurface(shape = RoundedCornerShape(18.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "AI ENGINE PROFILE",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.9.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                    AiEngineInteractivePanel(onConfigChanged = { aiConfig = it })
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Thumb Zone Switcher (Settings | Themes | AI) with thin hairline chrome
            val switcherBg = if (crystal.isDark) Color.White.copy(alpha = 0.055f) else Color(0xFF0F172A).copy(alpha = 0.045f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 6.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(switcherBg)
                    .border(0.55.dp, crystal.hairlineBorder, RoundedCornerShape(15.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                SettingsHubTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            if (crystal.isDark) colors.primary.copy(alpha = 0.24f) else Color.White
                        } else Color.Transparent,
                        animationSpec = spring(stiffness = 500f),
                        label = "tools_tab_bg"
                    )
                    val tintColor by animateColorAsState(
                        targetValue = if (selected) colors.primary else colors.onSurfaceVariant,
                        animationSpec = spring(stiffness = 500f),
                        label = "tools_tab_tint"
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
                            .clickable { activeTab = tab }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag("settings_tab_${tab.name.lowercase()}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(tab.icon, contentDescription = tab.label, tint = tintColor, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) colors.onBackground else colors.onSurfaceVariant,
                            maxLines = 1
                        )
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

// 3-Mode Suite Experience Profile card (Essentials, Advanced, Custom) with quick Customize trigger
@Composable
private fun SuiteProfileSelectorCard(
    currentMode: RibbonLayoutMode,
    dockLabel: String,
    hPad: Dp,
    onSelectMode: (RibbonLayoutMode) -> Unit,
    onOpenCustomize: (() -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = hPad)
            .crystalSurface(shape = RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SUITE PROFILE & RIBBON",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = "${currentMode.label} — ${currentMode.subtitle}",
                    fontSize = 12.sp,
                    color = colors.onSurface
                )
            }
            if (onOpenCustomize != null) {
                Text(
                    text = "Customize ($dockLabel)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.14f))
                        .clickable(onClick = onOpenCustomize)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("settings_ribbon_customize_pill")
                )
            }
        }

        val trackBg = if (crystal.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.055f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(trackBg)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RibbonLayoutMode.entries.forEach { mode ->
                val selected = currentMode == mode
                val tint = if (selected) Color.White else colors.onSurfaceVariant
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (selected) colors.primary else Color.Transparent)
                        .clickable {
                            onSelectMode(mode)
                            if (mode == RibbonLayoutMode.CUSTOM) onOpenCustomize?.invoke()
                        }
                        .padding(vertical = 8.dp)
                        .testTag("settings_profile_${mode.name.lowercase()}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mode.label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// Interactive Tab Limit stepper (2..12), Tab Sleep Mode selector, and live Open/Sleeping tab memory strip
@Composable
private fun TabLimitAndSleepCard(
    maxOpenTabs: Int,
    sleepMode: TabSleepMode,
    openTabs: List<shree.office.model.OpenTab>,
    activeTabId: String?,
    hPad: Dp,
    onSetMaxOpenTabs: (Int) -> Unit,
    onSelectSleepMode: (TabSleepMode) -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onCloseOpenTab: (String) -> Unit,
    onCloseAllTabs: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val amberAccent = OfficeTokens.adaptiveAccent(OfficeTokens.FolderAmber, crystal.isDark)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = hPad)
            .crystalSurface(shape = RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Max Open Tabs Stepper Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MAX OPEN TABS",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = "Auto-saves & trims oldest inactive tab beyond $maxOpenTabs",
                    fontSize = 11.5.sp,
                    color = colors.onSurface
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { onSetMaxOpenTabs((maxOpenTabs - 1).coerceAtLeast(2)) },
                    enabled = maxOpenTabs > 2,
                    modifier = Modifier.testTag("settings_max_tabs_dec")
                ) {
                    Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Decrease max tabs", tint = colors.primary)
                }
                Text(
                    text = "$maxOpenTabs",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFamily,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                IconButton(
                    onClick = { onSetMaxOpenTabs((maxOpenTabs + 1).coerceAtMost(12)) },
                    enabled = maxOpenTabs < 12,
                    modifier = Modifier.testTag("settings_max_tabs_inc")
                ) {
                    Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase max tabs", tint = colors.primary)
                }
            }
        }

        HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.5f))

        // Background Sleep Mode Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TAB SLEEP MODE",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = sleepMode.subtitle,
                    fontSize = 10.5.sp,
                    color = amberAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val trackBg = if (crystal.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.055f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(trackBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TabSleepMode.entries.forEach { mode ->
                    val selected = sleepMode == mode
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) amberAccent else Color.Transparent)
                            .clickable { onSelectSleepMode(mode) }
                            .padding(vertical = 8.dp)
                            .testTag("settings_sleep_${mode.name.lowercase()}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) OfficeTokens.contrastInkOn(amberAccent) else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Open & Sleeping Tabs Strip
        HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.5f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (openTabs.isEmpty()) "OPEN WINDOWS (IDLE)" else "OPEN WINDOWS (${openTabs.size}/$maxOpenTabs)",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.9.sp,
                color = colors.onSurfaceVariant
            )
            if (openTabs.isNotEmpty()) {
                val freeAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DangerRed, crystal.isDark)
                Text(
                    text = "Close All",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = freeAccent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(freeAccent.copy(alpha = 0.14f))
                        .clickable(onClick = onCloseAllTabs)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("tools_close_all_tabs")
                )
            }
        }
        if (openTabs.isEmpty()) {
            Text(
                text = "No documents held in memory right now.",
                fontSize = 12.sp,
                color = colors.onSurfaceVariant
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                openTabs.forEach { tab ->
                    val accent = suiteAccentColor(tab.type)
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .crystalAuraSurface(shape = CircleShape, accent = accent, selected = tab.tabId == activeTabId)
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
                            modifier = Modifier.widthIn(max = 110.dp)
                        )
                        if (tab.isSleeping) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Default.Bedtime, contentDescription = "Sleeping", tint = amberAccent, modifier = Modifier.size(13.dp))
                        }
                        IconButton(onClick = { onCloseOpenTab(tab.tabId) }) {
                            Icon(Icons.Default.Close, contentDescription = "Close ${tab.fileEntry.title}", tint = colors.onSurfaceVariant, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

// Main Theme Surface card displaying active surface mode badge + two side-by-side Dark Mode & Glossy slider controls
@Composable
private fun ThemeSurfaceMainCard(
    isDarkTheme: Boolean,
    glossyPolymorphic: Boolean,
    surfaceModeBadge: String,
    accent: Color,
    paletteStops: List<Color>,
    hPad: Dp,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetGlossy: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = hPad)
            .crystalSurface(shape = RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row: Theme Surface title + active surface mode pill right beside it
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "THEME SURFACE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = "Combine polarity and glass independently",
                    fontSize = 12.sp,
                    color = colors.onSurface
                )
            }
            Text(
                text = surfaceModeBadge,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (crystal.isDark) 0.20f else 0.12f))
                    .border(0.55.dp, accent.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .testTag("settings_surface_mode_badge")
            )
        }

        // Two side-by-side slider-style switch pills: Dark Mode (On/Off) and Glossy (On/Off)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SurfaceSliderPill(
                label = "Dark Mode",
                icon = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                enabled = isDarkTheme,
                accent = accent,
                gradientStops = null,
                testTag = "settings_surface_dark_slider",
                modifier = Modifier.weight(1f),
                onToggle = { onSetDarkTheme(!isDarkTheme) }
            )
            SurfaceSliderPill(
                label = "Glossy",
                icon = Icons.Default.AutoAwesome,
                enabled = glossyPolymorphic,
                accent = accent,
                gradientStops = paletteStops,
                testTag = "settings_surface_glossy_slider",
                modifier = Modifier.weight(1f),
                onToggle = { onSetGlossy(!glossyPolymorphic) }
            )
        }
    }
}

// Interactive horizontal slider-pill control for On/Off theme surface toggles
@Composable
private fun SurfaceSliderPill(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    accent: Color,
    gradientStops: List<Color>?,
    testTag: String,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val trackBias by animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = spring(stiffness = 480f),
        label = "slider_pill_bias"
    )
    val trackColor by animateColorAsState(
        targetValue = if (enabled) accent else if (crystal.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF94A3B8).copy(alpha = 0.35f),
        animationSpec = spring(stiffness = 480f),
        label = "slider_track_col"
    )

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .springPressScale()
            .crystalAuraSurface(shape = RoundedCornerShape(15.dp), accent = accent, selected = enabled)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = if (enabled) accent else colors.onSurfaceVariant, modifier = Modifier.size(15.dp))
                Text(
                    text = label,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1
                )
            }
            Text(
                text = if (enabled) "ON" else "OFF",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (enabled) accent else colors.onSurfaceVariant
            )
        }

        // Animated horizontal slider track with glowing thumb
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(CircleShape)
                .then(
                    if (enabled && !gradientStops.isNullOrEmpty()) {
                        Modifier.background(Brush.horizontalGradient(gradientStops))
                    } else {
                        Modifier.background(trackColor)
                    }
                )
                .padding(horizontal = 3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val thumbSize = 18.dp
                val travel = (maxWidth - thumbSize).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .offset(x = travel * trackBias)
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
    }
}

// Custom Auto-Save configuration card supporting interval cadence, tab-switch flush, and AI auto-naming
@Composable
private fun AutoSaveCustomSettingsCard(
    autoSaveEnabled: Boolean,
    intervalSec: Int,
    saveOnTabSwitch: Boolean,
    aiAutoNamingEnabled: Boolean,
    onToggleAutoSave: () -> Unit,
    onSelectInterval: (Int) -> Unit,
    onSetSaveOnTabSwitch: (Boolean) -> Unit,
    onSetAiAutoNaming: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val sheetAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SheetGreen, crystal.isDark)
    val intervals = listOf(1 to "Instant", 5 to "5s", 15 to "15s", 30 to "30s")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .crystalSurface(shape = RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Master Auto-Save toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(onClick = onToggleAutoSave),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(sheetAccent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.SaveAs, contentDescription = null, tint = sheetAccent, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Smart Auto-Save", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.onSurface)
                Text("Persist edits automatically in the background", fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Switch(
                checked = autoSaveEnabled,
                onCheckedChange = { onToggleAutoSave() },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = sheetAccent),
                modifier = Modifier.testTag("settings_autosave_switch")
            )
        }

        // Interval pill selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "SAVE INTERVAL",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = colors.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (crystal.isDark) Color.White.copy(alpha = 0.055f) else Color(0xFF0F172A).copy(alpha = 0.045f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                intervals.forEach { (sec, label) ->
                    val selected = intervalSec == sec
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected && autoSaveEnabled) sheetAccent else Color.Transparent)
                            .clickable(enabled = autoSaveEnabled) { onSelectInterval(sec) }
                            .padding(vertical = 6.dp)
                            .testTag("settings_autosave_interval_$sec"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                !autoSaveEnabled -> colors.onSurfaceVariant.copy(alpha = 0.45f)
                                selected -> OfficeTokens.contrastInkOn(sheetAccent)
                                else -> colors.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder.copy(alpha = 0.45f))

        // Flush on Tab Switch toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { onSetSaveOnTabSwitch(!saveOnTabSwitch) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Save on Tab Switch", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = colors.onSurface)
                Text("Flush dirty edits immediately when switching tabs", fontSize = 10.5.sp, color = colors.onSurfaceVariant)
            }
            Switch(
                checked = saveOnTabSwitch,
                onCheckedChange = onSetSaveOnTabSwitch,
                modifier = Modifier.testTag("settings_autosave_tab_switch")
            )
        }

        // AI Smart Auto-Naming toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { onSetAiAutoNaming(!aiAutoNamingEnabled) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = OfficeTokens.AccentViolet, modifier = Modifier.size(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Auto-Naming", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = colors.onSurface)
                Text("Auto-name untitled new files from content on save", fontSize = 10.5.sp, color = colors.onSurfaceVariant)
            }
            Switch(
                checked = aiAutoNamingEnabled,
                onCheckedChange = onSetAiAutoNaming,
                modifier = Modifier.testTag("settings_ai_autonaming_switch")
            )
        }
    }
}

// Squircle gradient palette swatch card replacing flat tiny dots
@Composable
private fun PaletteSwatchCard(
    palette: AppThemePalette,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "swatch_scale"
    )
    val accent = if (isDark) palette.accentDark else palette.accentLight
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(68.dp)
            .minimumInteractiveComponentSize()
            .springPressScale()
            .crystalAuraSurface(shape = RoundedCornerShape(16.dp), accent = accent, selected = selected)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp)
            .testTag("palette_${palette.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .scale(scale)
                .clip(RoundedCornerShape(13.dp))
                .background(Brush.linearGradient(palette.swatchStops))
                .border(
                    width = if (selected) 1.6.dp else 0.7.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(13.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = "Selected ${palette.label}", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            text = palette.label.substringBefore(" "),
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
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
                .height(58.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(pageBg)
                .border(
                    width = if (selected) 2.dp else 0.75.dp,
                    color = if (selected) accent else Color.Gray.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Aa", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = paperInk)
                Box(modifier = Modifier.fillMaxWidth(0.85f).height(2.5.dp).clip(CircleShape).background(paperInk.copy(alpha = 0.45f)))
                Box(modifier = Modifier.fillMaxWidth(0.6f).height(2.5.dp).clip(CircleShape).background(paperInk.copy(alpha = 0.28f)))
            }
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

// Tactile Bento Utility Tile used in the 2-column Suite Utilities grid
@Composable
private fun StudioBentoTile(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    badge: String,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = OfficeTokens.adaptiveAccent(accent, crystal.isDark)
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .springPressScale()
            .crystalAuraSurface(shape = RoundedCornerShape(18.dp), accent = resolvedAccent, selected = false)
            .clickable(onClick = onClick)
            .padding(13.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(resolvedAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = resolvedAccent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = badge,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = resolvedAccent,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(resolvedAccent.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun OpenDirectoryCardRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    testTag: String,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = OfficeTokens.adaptiveAccent(accent, crystal.isDark)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .springPressScale()
            .crystalSurface(shape = RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(resolvedAccent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = resolvedAccent, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.onSurface, maxLines = 1)
            Text(subtitle, fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailingBadge != null) {
            Text(
                text = trailingBadge,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = resolvedAccent,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(resolvedAccent.copy(alpha = 0.14f))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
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
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = OfficeTokens.adaptiveAccent(accent, crystal.isDark)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .springPressScale()
            .crystalSurface(shape = RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(resolvedAccent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = resolvedAccent, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.onSurface)
            Text(subtitle, fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = resolvedAccent,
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
                    .clip(RoundedCornerShape(24.dp))
                    .background(crystal.popoverBg)
                    .border(0.85.dp, crystal.specularRim, RoundedCornerShape(24.dp))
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
                    shape = RoundedCornerShape(14.dp),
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
