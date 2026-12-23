package shree.office.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import shree.office.ui.components.overlayInkColor
import shree.office.ui.components.overlayInnerCapsuleAlpha
import shree.office.ui.components.overlaySurfaceAlpha
import shree.office.ui.components.overlayTextShadow
import shree.office.ui.components.springPressScale
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.suiteIcon
import shree.office.ui.theme.AppThemePalette
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalBackground
import shree.office.viewmodel.OfficeUiState
import shree.office.viewmodel.RibbonLayoutMode
import java.util.Locale
import kotlin.math.roundToInt

private enum class SettingsHubTab(val label: String, val icon: ImageVector) {
    SETTINGS("Settings", Icons.Default.Tune),
    THEMES("Visuals", Icons.Default.Palette),
    AI("AI", Icons.Default.AutoAwesome)
}

// Authentic unboxed hairline-divided Studio Inspector combining Suite Settings, Themes & Overlay Visuals (10%–90% transparency + contrast text + floating bubble motion), and AI Engine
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
    onSetOverlayTransparencyPct: (Int) -> Unit = {},
    onSetHighContrastOverlayText: (Boolean) -> Unit = {},
    onSetTapAgainContext: (Boolean) -> Unit = {},
    onSetExcelDoubleTapEdit: (Boolean) -> Unit = {},
    onSetExcelDoubleTapWindowMs: (Int) -> Unit = {},
    onSetExcelDelayedTapMs: (Int) -> Unit = {},
    onSetShowAiFloatingBubble: (Boolean) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    var activeTabName by rememberSaveable { mutableStateOf(SettingsHubTab.SETTINGS.name) }
    val activeTab = SettingsHubTab.entries.firstOrNull { it.name == activeTabName } ?: SettingsHubTab.SETTINGS
    val tabStateHolder = rememberSaveableStateHolder()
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
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 66.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val hPad = (maxWidth * 0.05f).coerceIn(16.dp, 28.dp)

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = 780.dp)
        ) {
            // Unboxed editorial top header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(activeTab.icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (activeTab) {
                            SettingsHubTab.SETTINGS -> "Tools & Workspace"
                            SettingsHubTab.THEMES -> "Themes & Overlays"
                            SettingsHubTab.AI -> "AI Copilot Studio"
                        },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        color = colors.onBackground
                    )
                    Text(
                        text = when (activeTab) {
                            SettingsHubTab.SETTINGS -> "${state.ribbonLayoutMode.label} • ${state.openTabs.size}/${state.maxOpenTabs} tabs • $storageText"
                            SettingsHubTab.THEMES -> "${state.surfaceModeBadge} • ${state.themePalette.label} • ${state.overlayTransparencyPct}% transparent"
                            SettingsHubTab.AI -> "${aiConfig.executionMode.label} • ${aiConfig.activeTier.label}"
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
                        SettingsHubTab.THEMES -> "${state.overlayTransparencyPct}% Glass"
                        SettingsHubTab.AI -> aiConfig.activeTier.label
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary
                )
            }

            if (crashLogs.isNotEmpty()) {
                val latest = crashLogs.first()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                        .minimumInteractiveComponentSize()
                        .clickable { showCrashLoggerDialog = true }
                        .padding(vertical = 8.dp)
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
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("Inspect →", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DangerRed)
                }
            }

            HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder)

            // Main open scrollable inspector canvas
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
                tabStateHolder.SaveableStateProvider(currentTab.name) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (currentTab) {
                            SettingsHubTab.SETTINGS -> {
                                // 1) Unboxed Quick Utilities Action Strip
                                item(key = "settings_quick_utilities") {
                                    val latestCrash = crashLogs.firstOrNull()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        InspectorSectionHeader("QUICK UTILITIES", "${OfficeTemplates.CATALOG.size} desktop templates & tools")
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OpenUtilityActionItem(
                                                icon = Icons.Default.AutoAwesomeMosaic,
                                                label = "Templates",
                                                badge = "${OfficeTemplates.CATALOG.size} ready",
                                                accent = OfficeTokens.SlideOrange,
                                                testTag = "tools_templates_card",
                                                modifier = Modifier.weight(1f),
                                                onClick = { showTemplatesSheet = true }
                                            )
                                            OpenUtilityActionItem(
                                                icon = Icons.Default.Functions,
                                                label = "Formulas",
                                                badge = "${FormulaCatalog.FUNCTIONS.size} fx",
                                                accent = OfficeTokens.SheetGreen,
                                                testTag = "tools_fx_card",
                                                modifier = Modifier.weight(1f),
                                                onClick = { showFormulaRefDialog = true }
                                            )
                                            if (onOpenLocalShare != null) {
                                                OpenUtilityActionItem(
                                                    icon = Icons.Default.WifiTethering,
                                                    label = "Wi-Fi",
                                                    badge = "LAN",
                                                    accent = OfficeTokens.DocBlue,
                                                    testTag = "tools_wifi_share_card",
                                                    modifier = Modifier.weight(1f),
                                                    onClick = onOpenLocalShare
                                                )
                                            }
                                            OpenUtilityActionItem(
                                                icon = Icons.Default.BugReport,
                                                label = "Logs",
                                                badge = if (latestCrash == null) "Healthy" else "${crashLogs.size} logs",
                                                accent = if (latestCrash == null) OfficeTokens.SheetGreen else OfficeTokens.DangerRed,
                                                testTag = "tools_crash_logger_row",
                                                modifier = Modifier.weight(1f),
                                                onClick = { showCrashLoggerDialog = true }
                                            )
                                        }
                                    }
                                }

                                item(key = "div_1") { HairlineSectionRule(hPad) }

                                // 2) Workspace Profile & Ribbon Density (unboxed pill rail)
                                item(key = "settings_compact_profile") {
                                    val stripBg = if (crystal.isDark) Color.White.copy(alpha = 0.05f) else Color(0xFF0F172A).copy(alpha = 0.045f)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        InspectorSectionHeader(
                                            eyebrow = "WORKSPACE RIBBON • ${state.ribbonDockPosition.label.uppercase()}",
                                            action = if (onOpenRibbonSettings != null) {
                                                {
                                                    Text(
                                                        text = "Customize (${state.ribbonDockPosition.label}) →",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.primary,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clip(CircleShape)
                                                            .clickable(onClick = onOpenRibbonSettings)
                                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                                            .testTag("settings_ribbon_customize_pill")
                                                    )
                                                }
                                            } else null
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(stripBg)
                                                .padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            RibbonLayoutMode.entries.forEach { mode ->
                                                val sel = state.ribbonLayoutMode == mode
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(
                                                            if (sel) {
                                                                if (crystal.isDark) colors.primary.copy(alpha = 0.24f) else Color.White
                                                            } else Color.Transparent
                                                        )
                                                        .clickable {
                                                            onSelectRibbonLayoutMode(mode)
                                                            if (mode == RibbonLayoutMode.CUSTOM) onOpenRibbonSettings?.invoke()
                                                        }
                                                        .padding(vertical = 8.dp)
                                                        .testTag("settings_profile_${mode.name.lowercase()}"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = mode.label,
                                                        fontSize = 12.sp,
                                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (sel) colors.primary else colors.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = state.ribbonLayoutMode.subtitle,
                                            fontSize = 11.sp,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }

                                item(key = "div_2") { HairlineSectionRule(hPad) }

                                // 3) Open Tabs, Memory Sleep & Active Windows (unboxed)
                                item(key = "settings_tabs_sleep") {
                                    val amberAccent = OfficeTokens.adaptiveAccent(OfficeTokens.FolderAmber, crystal.isDark)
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
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Open Tabs & Sleep", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                                                Text(
                                                    text = "${state.openTabs.size}/${state.maxOpenTabs} active • ${state.tabSleepMode.subtitle}",
                                                    fontSize = 11.sp,
                                                    color = colors.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                IconButton(
                                                    onClick = { onSetMaxOpenTabs((state.maxOpenTabs - 1).coerceAtLeast(2)) },
                                                    enabled = state.maxOpenTabs > 2,
                                                    modifier = Modifier.testTag("settings_max_tabs_dec")
                                                ) {
                                                    Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Decrease max tabs", tint = colors.primary)
                                                }
                                                Text(
                                                    text = "${state.maxOpenTabs}",
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    color = colors.primary
                                                )
                                                IconButton(
                                                    onClick = { onSetMaxOpenTabs((state.maxOpenTabs + 1).coerceAtMost(12)) },
                                                    enabled = state.maxOpenTabs < 12,
                                                    modifier = Modifier.testTag("settings_max_tabs_inc")
                                                ) {
                                                    Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase max tabs", tint = colors.primary)
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            TabSleepMode.entries.forEach { sm ->
                                                val sel = state.tabSleepMode == sm
                                                Text(
                                                    text = sm.label,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (sel) colors.primary else colors.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .background(if (sel) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
                                                        .border(0.6.dp, if (sel) colors.primary else crystal.hairlineBorder, CircleShape)
                                                        .clickable { onSelectTabSleepMode(sm) }
                                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                                        .testTag("settings_sleep_${sm.name.lowercase()}")
                                                )
                                            }
                                            if (state.openTabs.isNotEmpty()) {
                                                Text(
                                                    text = "Close All (${state.openTabs.size})",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = OfficeTokens.DangerRed,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .background(OfficeTokens.DangerRed.copy(alpha = 0.12f))
                                                        .clickable(onClick = onCloseAllTabs)
                                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                                        .testTag("tools_close_all_tabs")
                                                )
                                            }
                                        }

                                        if (state.openTabs.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                state.openTabs.forEach { tab ->
                                                    val accent = suiteAccentColor(tab.type)
                                                    Row(
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (tab.tabId == state.activeTabId) accent.copy(alpha = 0.16f)
                                                                else if (crystal.isDark) Color.White.copy(alpha = 0.05f) else Color(0xFF0F172A).copy(alpha = 0.04f)
                                                            )
                                                            .clickable { onSelectOpenTab(tab.tabId) }
                                                            .padding(start = 10.dp, end = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(suiteIcon(tab.type), contentDescription = tab.type.displayName, tint = accent, modifier = Modifier.size(14.dp))
                                                        Spacer(Modifier.width(5.dp))
                                                        Text(
                                                            text = tab.fileEntry.title,
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = colors.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.widthIn(max = 110.dp)
                                                        )
                                                        if (tab.isSleeping) {
                                                            Spacer(Modifier.width(4.dp))
                                                            Icon(Icons.Default.Bedtime, contentDescription = "Sleeping", tint = amberAccent, modifier = Modifier.size(12.dp))
                                                        }
                                                        IconButton(onClick = { onCloseOpenTab(tab.tabId) }) {
                                                            Icon(Icons.Default.Close, contentDescription = "Close ${tab.fileEntry.title}", tint = colors.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item(key = "div_3") { HairlineSectionRule(hPad) }

                                // 4) Auto-Save & Workspace Behavior Rows (open hairline rows)
                                item(key = "settings_autosave_behavior") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad)
                                    ) {
                                        InspectorSectionHeader("SAVING & INTERACTION", null)
                                        Spacer(Modifier.height(4.dp))
                                        OpenToggleRow(
                                            title = "Smart Auto-Save",
                                            subtitle = "Background cadence: ${state.autoSaveIntervalSec}s${if (state.autoSaveOnTabSwitch) " • flush on switch" else ""}",
                                            checked = state.autoSaveEnabled,
                                            testTag = "settings_autosave_switch",
                                            onToggle = onToggleAutoSave
                                        )
                                        if (state.autoSaveEnabled) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                listOf(1 to "Instant", 5 to "5s", 15 to "15s", 30 to "30s").forEach { (sec, label) ->
                                                    val sel = state.autoSaveIntervalSec == sec
                                                    Text(
                                                        text = label,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (sel) colors.primary else colors.onSurfaceVariant,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clip(CircleShape)
                                                            .background(if (sel) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
                                                            .border(0.6.dp, if (sel) colors.primary else crystal.hairlineBorder, CircleShape)
                                                            .clickable { onSetAutoSaveIntervalSec(sec) }
                                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                                            .testTag("settings_autosave_interval_$sec")
                                                    )
                                                }
                                                Spacer(Modifier.weight(1f))
                                                Text(
                                                    text = if (state.autoSaveOnTabSwitch) "Switch ✓" else "Switch",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (state.autoSaveOnTabSwitch) colors.primary else colors.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .clickable { onSetAutoSaveOnTabSwitch(!state.autoSaveOnTabSwitch) }
                                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                                        .testTag("settings_autosave_tab_switch")
                                                )
                                            }
                                        }
                                        HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder.copy(alpha = 0.6f))
                                        OpenToggleRow(
                                            title = "AI Smart File Naming",
                                            subtitle = "Auto-suggest titles from doc content when saving",
                                            checked = state.aiAutoNamingEnabled,
                                            testTag = "settings_ai_autonaming_switch",
                                            onToggle = { onSetAiAutoNamingEnabled(!state.aiAutoNamingEnabled) }
                                        )
                                        HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder.copy(alpha = 0.6f))
                                        OpenToggleRow(
                                            title = "AI Floating Shortcut Bubble",
                                            subtitle = "Show quick AI shortcut bubble on Sheets, Writer & Slides",
                                            checked = state.showAiFloatingBubble,
                                            testTag = "settings_ai_bubble_switch",
                                            onToggle = { onSetShowAiFloatingBubble(!state.showAiFloatingBubble) }
                                        )
                                    }
                                }

                                item(key = "div_excel_interaction") { HairlineSectionRule(hPad) }

                                // 5) Dedicated Excel / Sheets Cell Gesture Controls (Double-Tap & Delayed-Tap)
                                item(key = "settings_excel_interaction") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad)
                                    ) {
                                        InspectorSectionHeader("EXCEL / SHEETS INTERACTION", null)
                                        Spacer(Modifier.height(4.dp))
                                        OpenToggleRow(
                                            title = "Double-Tap to Edit Cells",
                                            subtitle = if (state.excelDoubleTapToEditEnabled) {
                                                "Double-tap any cell within ${state.excelDoubleTapWindowMs}ms to start inline editing"
                                            } else {
                                                "Disabled • Use Formula Bar or Long-Press -> Edit"
                                            },
                                            checked = state.excelDoubleTapToEditEnabled,
                                            testTag = "settings_excel_double_tap_switch",
                                            onToggle = { onSetExcelDoubleTapEdit(!state.excelDoubleTapToEditEnabled) }
                                        )
                                        if (state.excelDoubleTapToEditEnabled) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Speed",
                                                    fontSize = 11.sp,
                                                    color = colors.onSurfaceVariant
                                                )
                                                listOf(320 to "Fast", 480 to "Normal", 680 to "Relaxed").forEach { (ms, label) ->
                                                    val sel = kotlin.math.abs(state.excelDoubleTapWindowMs - ms) <= 60
                                                    Text(
                                                        text = label,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (sel) colors.primary else colors.onSurfaceVariant,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clip(CircleShape)
                                                            .background(if (sel) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
                                                            .border(0.6.dp, if (sel) colors.primary else crystal.hairlineBorder, CircleShape)
                                                            .clickable { onSetExcelDoubleTapWindowMs(ms) }
                                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                                            .testTag("settings_excel_double_tap_ms_$ms")
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder.copy(alpha = 0.6f))
                                        OpenToggleRow(
                                            title = "Delayed Tap Quick Menu",
                                            subtitle = if (state.tapAgainContextMenuEnabled) {
                                                "Re-tapping an active cell opens quick actions (${state.excelDelayedTapMs}ms delay)"
                                            } else {
                                                "Disabled • Use Long-Press for cell quick actions"
                                            },
                                            checked = state.tapAgainContextMenuEnabled,
                                            testTag = "settings_tap_again_ctx_switch",
                                            onToggle = { onSetTapAgainContext(!state.tapAgainContextMenuEnabled) }
                                        )
                                        if (state.tapAgainContextMenuEnabled) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Delay",
                                                    fontSize = 11.sp,
                                                    color = colors.onSurfaceVariant
                                                )
                                                val delayChoices = if (state.excelDoubleTapToEditEnabled) {
                                                    listOf(320 to "320ms", 420 to "420ms", 650 to "650ms")
                                                } else {
                                                    listOf(0 to "Instant", 320 to "320ms", 500 to "500ms")
                                                }
                                                delayChoices.forEach { (ms, label) ->
                                                    val sel = kotlin.math.abs(state.excelDelayedTapMs - ms) <= 60
                                                    Text(
                                                        text = label,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (sel) colors.primary else colors.onSurfaceVariant,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clip(CircleShape)
                                                            .background(if (sel) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
                                                            .border(0.6.dp, if (sel) colors.primary else crystal.hairlineBorder, CircleShape)
                                                            .clickable { onSetExcelDelayedTapMs(ms) }
                                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                                            .testTag("settings_excel_delayed_tap_ms_$ms")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            SettingsHubTab.THEMES -> {
                                // 1) Live Interactive Floating Overlay Preview showing workspace underneath
                                item(key = "visuals_live_preview") {
                                    OverlayVisualLivePreview(
                                        transparencyPct = state.overlayTransparencyPct,
                                        highContrastText = state.highContrastOverlayText,
                                        floatingMotionEnabled = state.springAnimationsEnabled,
                                        glassEnabled = state.glassPopupsEnabled,
                                        accent = colors.primary,
                                        paletteStops = state.themePalette.swatchStops,
                                        surfaceModeBadge = state.surfaceModeBadge,
                                        hPad = hPad
                                    )
                                }

                                // 2) Transparency Slider (10%–90%) + Presets + Contrast Text + Floating Motion (all unboxed!)
                                item(key = "visuals_overlay_controls") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                InspectorSectionHeader("OVERLAY TRANSPARENCY", null)
                                                Text(
                                                    text = "See your sheet or document clearly behind floating popups",
                                                    fontSize = 11.5.sp,
                                                    color = colors.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = "${state.overlayTransparencyPct}%",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = JetBrainsMonoFamily,
                                                color = colors.primary
                                            )
                                        }

                                        Slider(
                                            value = state.overlayTransparencyPct.toFloat(),
                                            onValueChange = { onSetOverlayTransparencyPct(it.roundToInt().coerceIn(10, 90)) },
                                            valueRange = 10f..90f,
                                            steps = 15,
                                            colors = SliderDefaults.colors(
                                                thumbColor = colors.primary,
                                                activeTrackColor = colors.primary,
                                                inactiveTrackColor = crystal.hairlineBorder
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("settings_overlay_transparency_slider")
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            listOf(15 to "Subtle 15%", 40 to "Balanced 40%", 65 to "Clear 65%", 90 to "Sheer 90%").forEach { (pct, label) ->
                                                val picked = kotlin.math.abs(state.overlayTransparencyPct - pct) <= 3
                                                Text(
                                                    text = label,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (picked) colors.primary else colors.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .background(if (picked) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
                                                        .border(0.6.dp, if (picked) colors.primary else crystal.hairlineBorder, CircleShape)
                                                        .clickable { onSetOverlayTransparencyPct(pct) }
                                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder.copy(alpha = 0.6f))

                                        OpenToggleRow(
                                            title = "High-Contrast Overlay Text",
                                            subtitle = "Adaptive ink & backdrop halo keep text crisp up to 90% transparency",
                                            checked = state.highContrastOverlayText,
                                            testTag = "settings_overlay_contrast_switch",
                                            onToggle = { onSetHighContrastOverlayText(!state.highContrastOverlayText) }
                                        )
                                        HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder.copy(alpha = 0.6f))
                                        OpenToggleRow(
                                            title = "Floating Bubble & Spring Motion",
                                            subtitle = "Gentle hover float & spring bounce on AI bubble and popups",
                                            checked = state.springAnimationsEnabled,
                                            testTag = "settings_spring_anim_switch",
                                            onToggle = { onSetSpringAnimations(!state.springAnimationsEnabled) }
                                        )
                                        HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder.copy(alpha = 0.6f))
                                        OpenToggleRow(
                                            title = "Crystal Glass Popups",
                                            subtitle = "Frosted translucent edges across AI Copilot & floating menus",
                                            checked = state.glassPopupsEnabled,
                                            testTag = "settings_glass_popups_switch",
                                            onToggle = { onSetGlassPopups(!state.glassPopupsEnabled) }
                                        )
                                    }
                                }

                                item(key = "visual_div_1") { HairlineSectionRule(hPad) }

                                // 3) Polarity & Surface (unboxed side-by-side toggles)
                                item(key = "theme_surface_main") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        InspectorSectionHeader(
                                            eyebrow = "THEME POLARITY & FINISH",
                                            action = {
                                                Text(
                                                    text = state.surfaceModeBadge,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.primary,
                                                    modifier = Modifier.testTag("settings_surface_mode_badge")
                                                )
                                            }
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OpenSurfaceModePill(
                                                label = "Dark Mode",
                                                icon = if (state.isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                                enabled = state.isDarkTheme,
                                                accent = colors.primary,
                                                testTag = "settings_surface_dark_slider",
                                                modifier = Modifier.weight(1f),
                                                onToggle = { onSetDarkTheme(!state.isDarkTheme) }
                                            )
                                            OpenSurfaceModePill(
                                                label = "Glossy Finish",
                                                icon = Icons.Default.AutoAwesome,
                                                enabled = state.glossyPolymorphic,
                                                accent = colors.primary,
                                                testTag = "settings_surface_glossy_slider",
                                                modifier = Modifier.weight(1f),
                                                onToggle = { onSetGlossyPolymorphic(!state.glossyPolymorphic) }
                                            )
                                        }
                                    }
                                }

                                item(key = "visual_div_2") { HairlineSectionRule(hPad) }

                                // 4) Unboxed Color Palettes Strip
                                item(key = "palette_rail") {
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
                                            Column(modifier = Modifier.weight(1f)) {
                                                InspectorSectionHeader("COLOR PALETTES", null)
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

                                item(key = "visual_div_3") { HairlineSectionRule(hPad) }

                                // 5) Unboxed Default Document Paper Selector
                                item(key = "paper_strip") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        InspectorSectionHeader("DEFAULT WRITER PAPER", null)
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
                                item(key = "ai_profile_only_card") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad)
                                    ) {
                                        AiEngineInteractivePanel(onConfigChanged = { aiConfig = it })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Thumb Zone Switcher (Settings | Visuals | AI) — clean hairline chrome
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
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1f,
                        animationSpec = MotionTokens.FloatingPillSpring,
                        label = "tools_tab_icon_scale"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .springPressScale(pressedScale = 0.96f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pillColor)
                            .then(
                                if (selected && !crystal.isDark) {
                                    Modifier.border(0.6.dp, crystal.hairlineBorder, RoundedCornerShape(12.dp))
                                } else Modifier
                            )
                            .clickable { activeTabName = tab.name }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag("settings_tab_${tab.name.lowercase()}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = tab.label,
                            tint = tintColor,
                            modifier = Modifier.size(16.dp).graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                        )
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

@Composable
private fun HairlineSectionRule(hPad: Dp) {
    val crystal = LocalCrystalTheme.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = hPad),
        thickness = 0.55.dp,
        color = crystal.hairlineBorder.copy(alpha = 0.72f)
    )
}

@Composable
private fun InspectorSectionHeader(
    eyebrow: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = eyebrow,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.9.sp,
            color = colors.onSurfaceVariant
        )
        if (action != null) {
            action()
        } else if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

// Live preview demonstrating background workspace visibility + transparency (10..90%) + contrast text visuals + floating bubble motion
@Composable
private fun OverlayVisualLivePreview(
    transparencyPct: Int,
    highContrastText: Boolean,
    floatingMotionEnabled: Boolean,
    glassEnabled: Boolean,
    accent: Color,
    paletteStops: List<Color>,
    surfaceModeBadge: String,
    hPad: Dp
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val surfaceAlpha = overlaySurfaceAlpha(transparencyPct)
    val capsuleAlpha = overlayInnerCapsuleAlpha(surfaceAlpha, highContrastText)
    val textShadow = overlayTextShadow(crystal.isDark, transparencyPct, highContrastText)
    val crispInk = overlayInkColor(colors.onSurface, crystal.isDark, transparencyPct, highContrastText, isSecondary = false)
    val crispSubInk = overlayInkColor(colors.onSurfaceVariant, crystal.isDark, transparencyPct, highContrastText, isSecondary = true)

    val hoverBob = if (floatingMotionEnabled) {
        val t = rememberInfiniteTransition(label = "preview_bubble_bob")
        val offset by t.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(animation = tween(1700), repeatMode = RepeatMode.Reverse),
            label = "preview_bob_offset"
        )
        offset
    } else 0f

    val effectiveAlpha = if (glassEnabled) surfaceAlpha else (surfaceAlpha + 0.14f).coerceAtMost(0.98f)
    val overlayBg = if (crystal.isDark) {
        lerp(Color(0xFF0A1220), accent, 0.08f).copy(alpha = effectiveAlpha)
    } else {
        lerp(Color(0xFFF9FBFF), accent, 0.05f).copy(alpha = effectiveAlpha)
    }
    val innerChipBg = if (crystal.isDark) {
        Color(0xFF0F172A).copy(alpha = capsuleAlpha)
    } else {
        Color.White.copy(alpha = capsuleAlpha)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = hPad)
            .height(126.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (crystal.isDark) Color(0xFF0D1424) else Color(0xFFF8FAFC))
            .border(0.6.dp, crystal.hairlineBorder, RoundedCornerShape(16.dp))
    ) {
        // Mock underlying spreadsheet / document grid so user immediately sees the transparency effect
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("A1  Q4 Revenue", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = OfficeTokens.SheetGreen)
                Text("₹ 24,50,000", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, color = colors.onSurface.copy(alpha = 0.72f))
                Text("+18.4%", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, color = OfficeTokens.DocBlue)
            }
            HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder.copy(alpha = 0.45f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("B2  OpEx Budget", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, color = colors.onSurface.copy(alpha = 0.68f))
                Text("₹ 8,90,000", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, color = colors.onSurface.copy(alpha = 0.68f))
                Text("=SUM(B2:B8)", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, color = colors.primary)
            }
            HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder.copy(alpha = 0.45f))
            Text(
                text = "Workspace Live View • Adjust slider below to see background clarity",
                fontSize = 10.sp,
                color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Floating transparent crystal popup preview layered directly over the sample workspace
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .fillMaxWidth(0.84f)
                .graphicsLayer { translationY = hoverBob.dp.toPx() }
                .clip(RoundedCornerShape(15.dp))
                .background(overlayBg)
                .border(0.85.dp, if (glassEnabled) crystal.glassRimColor else crystal.hairlineBorder, RoundedCornerShape(15.dp))
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(paletteStops.ifEmpty { listOf(accent, accent) })),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "AI Floating Overlay • $surfaceModeBadge",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = crispInk,
                    style = LocalTextStyle.current.copy(shadow = textShadow),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${transparencyPct}% transparent • ${if (highContrastText) "High-contrast crisp ink" else "Standard ink"}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = crispSubInk,
                    style = LocalTextStyle.current.copy(shadow = textShadow),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Run",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                style = LocalTextStyle.current.copy(shadow = textShadow),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(innerChipBg)
                    .border(0.55.dp, accent.copy(alpha = 0.35f), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
    }
}

// Open unboxed utility item without enclosing rectangular cards
@Composable
private fun OpenUtilityActionItem(
    icon: ImageVector,
    label: String,
    badge: String,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = OfficeTokens.adaptiveAccent(accent, crystal.isDark)
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .springPressScale()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(resolvedAccent.copy(alpha = if (crystal.isDark) 0.16f else 0.11f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = resolvedAccent, modifier = Modifier.size(18.dp))
        }
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1)
        Text(badge, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = resolvedAccent, maxLines = 1)
    }
}

// Unboxed hairline toggle row
@Composable
private fun OpenToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String? = null,
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = (if (testTag != null) Modifier.testTag(testTag) else Modifier).scale(0.88f)
        )
    }
}

// Clean unboxed surface finish toggle row (Dark Mode / Glossy Finish)
@Composable
private fun OpenSurfaceModePill(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .springPressScale()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (enabled) accent.copy(alpha = if (crystal.isDark) 0.16f else 0.10f)
                else if (crystal.isDark) Color.White.copy(alpha = 0.04f) else Color(0xFF0F172A).copy(alpha = 0.04f)
            )
            .border(0.6.dp, if (enabled) accent.copy(alpha = 0.48f) else crystal.hairlineBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, contentDescription = null, tint = if (enabled) accent else colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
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
}

// Clean unboxed palette swatch tile
@Composable
private fun PaletteSwatchCard(
    palette: AppThemePalette,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "swatch_scale"
    )
    val accent = if (isDark) palette.accentDark else palette.accentLight
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(56.dp)
            .minimumInteractiveComponentSize()
            .springPressScale()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("palette_${palette.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(Brush.linearGradient(palette.swatchStops))
                .border(
                    width = if (selected) 2.2.dp else 0.75.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                    shape = CircleShape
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
                .height(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(pageBg)
                .border(
                    width = if (selected) 2.dp else 0.75.dp,
                    color = if (selected) accent else Color.Gray.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(10.dp)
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
                    .border(0.85.dp, crystal.specularRim, RoundedCornerShape(22.dp))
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
