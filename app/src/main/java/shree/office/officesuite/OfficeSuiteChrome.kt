package shree.office.officesuite

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.ui.components.LocalBottomBarSizePreset
import shree.office.ui.components.LocalBottomPanelConfig
import shree.office.ui.components.springPressScale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Immutable
data class WsRoomSyncPillUiState(
    val isActiveSession: Boolean = false,
    val isRoomSyncing: Boolean = false,
    val isDirty: Boolean = false,
    val autoSaveEnabled: Boolean = true,
    val autoSaveIntervalSec: Int = 1,
    val lastSavedAtMs: Long? = null,
    val roomCachedAtMs: Long? = null,
    val roomChunkCount: Int = 0,
    val onSaveNow: (() -> Unit)? = null
)

val LocalWorkspaceSyncStatus = compositionLocalOf { WsRoomSyncPillUiState() }

internal object WsSyncTimestampFormatter {
    fun effectiveTimestampMs(lastSavedAtMs: Long?, roomCachedAtMs: Long?): Long? =
        maxOf(lastSavedAtMs ?: 0L, roomCachedAtMs ?: 0L).takeIf { it > 0L }

    fun formatCompactTime(timestampMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs == null || timestampMs <= 0L) return "Draft"
        val ageMs = nowMs - timestampMs
        if (ageMs in 0L until 45_000L) return "Just now"
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
        val calTs = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val sameDay = calNow.get(Calendar.YEAR) == calTs.get(Calendar.YEAR) &&
            calNow.get(Calendar.DAY_OF_YEAR) == calTs.get(Calendar.DAY_OF_YEAR)
        val pattern = if (sameDay) "h:mm a" else "MMM d"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestampMs))
    }

    fun formatDetailedTimestamp(timestampMs: Long?): String {
        if (timestampMs == null || timestampMs <= 0L) return "Not saved yet"
        return SimpleDateFormat("MMM d, h:mm:ss a", Locale.getDefault()).format(Date(timestampMs))
    }

    fun buildCompactLabel(state: WsRoomSyncPillUiState, nowMs: Long = System.currentTimeMillis()): String {
        val effectiveTs = effectiveTimestampMs(state.lastSavedAtMs, state.roomCachedAtMs)
        return when {
            state.isRoomSyncing -> "Room · Syncing"
            state.isDirty && state.autoSaveEnabled -> "Auto-saving…"
            state.isDirty -> "Edited · ${formatCompactTime(effectiveTs, nowMs)}"
            effectiveTs != null -> "Room · ${formatCompactTime(effectiveTs, nowMs)}"
            else -> "Room · Ready"
        }
    }
}

// Row: Home button + Live Opened Document Tabs strip + Quick `+` New Tab menu (thumb-zone bottom dock!)
@Composable
fun WsOpenTabsBar(
    openTabs: List<OpenTab>,
    activeTabId: String?,
    onHomeClick: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateNew: (OfficeFileType) -> Unit
) {
    val p = LocalWsPalette.current
    val barScale = LocalBottomBarSizePreset.current.scale
    val panelConfig = LocalBottomPanelConfig.current
    val iconScale = panelConfig.effectiveIconScale(barScale)
    val showLabels = panelConfig.showBottomBarLabels
    val rowHeight = (if (showLabels) 46f else 40f) * barScale
    var showNewMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().background(p.chromeBrush)) {
        HorizontalDivider(thickness = 0.55.dp, color = p.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(rowHeight.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Home button -> returns smoothly to Shree Office HomeScreen
            Column(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .widthIn(min = (34f * barScale.coerceAtMost(1.28f)).dp)
                    .springPressScale(pressedScale = 0.90f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onHomeClick
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("ws_home_btn"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = "Home",
                    tint = p.iconTint,
                    modifier = Modifier.size((18f * iconScale).coerceIn(14f, 26f).dp)
                )
                if (showLabels) {
                    Text(
                        text = "Home",
                        fontSize = (7.8f * barScale.coerceIn(0.88f, 1.15f)).sp,
                        fontWeight = FontWeight.Medium,
                        color = p.textSecondary,
                        maxLines = 1
                    )
                }
            }
        Spacer(Modifier.width(6.dp))

        // Live horizontally scrollable Opened Document Tabs
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            openTabs.forEach { tab ->
                androidx.compose.runtime.key(tab.tabId) {
                val active = tab.tabId == activeTabId
                val suite = when (tab.type) {
                    OfficeFileType.DOC -> WsSuiteApp.WRITER
                    OfficeFileType.SLIDE -> WsSuiteApp.SLIDES
                    OfficeFileType.PDF -> WsSuiteApp.PDF
                    OfficeFileType.SHEET -> WsSuiteApp.SHEETS
                }
                val pdfRedInk = if (p.isDark) Color(0xFFF87171) else Color(0xFFDC2626)
                val pdfRedPill = if (p.isDark) Color(0xFFDC2626).copy(alpha = 0.20f) else Color(0xFFFEE2E2)
                val targetPill = when {
                    !active -> p.ribbonBg.copy(alpha = if (p.isGlossy) 0.42f else 0.55f)
                    suite == WsSuiteApp.WRITER -> if (p.isDark) p.writerPillBg else p.writerPillBg.copy(alpha = 0.9f)
                    suite == WsSuiteApp.SLIDES -> if (p.isDark) p.slidesPillBg else p.slidesPillBg.copy(alpha = 0.9f)
                    suite == WsSuiteApp.PDF -> pdfRedPill
                    else -> if (p.isDark) p.sheetsPillBg else p.sheetsPillBg.copy(alpha = 0.9f)
                }
                val targetInk = when {
                    !active -> p.textSecondary
                    suite == WsSuiteApp.WRITER -> p.writerBlue
                    suite == WsSuiteApp.SLIDES -> p.slidesOrange
                    suite == WsSuiteApp.PDF -> pdfRedInk
                    else -> p.sheetsGreen
                }
                val activePill by animateColorAsState(
                    targetValue = targetPill,
                    animationSpec = spring(stiffness = 480f),
                    label = "ws_tab_bg_${tab.tabId}"
                )
                val activeInk by animateColorAsState(
                    targetValue = targetInk,
                    animationSpec = spring(stiffness = 480f),
                    label = "ws_tab_ink_${tab.tabId}"
                )
                val tabBorder by animateColorAsState(
                    targetValue = if (active) targetInk.copy(alpha = 0.34f) else p.divider.copy(alpha = 0.65f),
                    animationSpec = spring(stiffness = 480f),
                    label = "ws_tab_border_${tab.tabId}"
                )

                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height((32f * barScale.coerceAtMost(1.25f)).dp)
                        .widthIn(min = 84.dp, max = 172.dp)
                        .springPressScale(pressedScale = 0.95f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(activePill)
                        .border(0.75.dp, tabBorder, RoundedCornerShape(10.dp))
                        // Use indication = null so springPressScale + color anim fire at 0ms without ripple delay.
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectTab(tab.tabId) }
                        .padding(start = 8.dp, end = 4.dp)
                        .testTag("ws_open_tab_${tab.tabId}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WsSuiteBadgeIcon(suite = suite, size = (14.5f * iconScale).coerceIn(12f, 22f).dp)
                    Text(
                        text = tab.fileEntry.title,
                        fontSize = (11.5f * barScale.coerceIn(0.88f, 1.18f)).sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = activeInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (tab.isDirty && suite != WsSuiteApp.PDF) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(activeInk)
                        )
                    }
                    // Reserve a 48dp accessible hit area around the compact close icon.
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .springPressScale(pressedScale = 0.85f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onCloseTab(tab.tabId) }
                            .testTag("ws_close_tab_${tab.tabId}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close ${tab.fileEntry.title}",
                            tint = p.textMuted,
                            modifier = Modifier.size((13f * iconScale).coerceIn(11f, 19f).dp)
                        )
                    }
                }
                }
            }
        }

        Spacer(Modifier.width(4.dp))

        // Quick `+` New Document Tab button
        Box {
            Column(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .widthIn(min = (32f * barScale.coerceAtMost(1.28f)).dp)
                    .springPressScale(pressedScale = 0.90f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(p.ribbonBg.copy(alpha = if (p.isGlossy) 0.50f else 0.7f))
                    .border(0.7.dp, p.divider, RoundedCornerShape(9.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showNewMenu = true }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("ws_new_tab_btn"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New tab", tint = p.iconTint, modifier = Modifier.size((16.5f * iconScale).coerceIn(13f, 24f).dp))
                if (showLabels) {
                    Text(
                        text = "New",
                        fontSize = (7.8f * barScale.coerceIn(0.88f, 1.15f)).sp,
                        fontWeight = FontWeight.Medium,
                        color = p.textSecondary,
                        maxLines = 1
                    )
                }
            }
            DropdownMenu(
                expanded = showNewMenu,
                onDismissRequest = { showNewMenu = false },
                containerColor = p.elevatedBg
            ) {
                WsMenuItem("Word Document", { showNewMenu = false; onCreateNew(OfficeFileType.DOC) }, leading = { WsSuiteBadgeIcon(WsSuiteApp.WRITER, 16.dp) })
                WsMenuItem("Excel Workbook", { showNewMenu = false; onCreateNew(OfficeFileType.SHEET) }, leading = { WsSuiteBadgeIcon(WsSuiteApp.SHEETS, 16.dp) })
                WsMenuItem("PowerPoint Presentation", { showNewMenu = false; onCreateNew(OfficeFileType.SLIDE) }, leading = { WsSuiteBadgeIcon(WsSuiteApp.SLIDES, 16.dp) })
            }
            }
        }
    }
}

// Quick Access Toolbar positioned right above the bottom tabs bar (AutoSave, Undo, Redo, Save, Print, Comments, Theme, Search)
@Composable
fun WsQuickAccessBar(
    autoSave: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isDark: Boolean,
    onToggleAutoSave: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onPrint: () -> Unit,
    onComments: () -> Unit,
    onToggleDark: () -> Unit,
    onShare: () -> Unit = {},
    onShareFile: () -> Unit = {},
    onOpenExportOptions: (() -> Unit)? = null,
    onSearch: () -> Unit
) {
    val p = LocalWsPalette.current
    val barScale = LocalBottomBarSizePreset.current.scale
    val panelConfig = LocalBottomPanelConfig.current
    val iconScale = panelConfig.effectiveIconScale(barScale)
    val showLabels = panelConfig.showBottomBarLabels
    val qatHeight = (if (showLabels) 42f else 33f) * barScale
    var showShareMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().background(p.chromeBrush)) {
        HorizontalDivider(thickness = 0.5.dp, color = p.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(qatHeight.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (panelConfig.showQatAutoSave) {
                Text(
                    text = "Auto",
                    fontSize = (10.5f * barScale.coerceIn(0.88f, 1.15f)).sp,
                    color = p.textSecondary,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.width(4.dp))
                // Wrap visual 30x17dp switch inside a 48dp accessible clickable container.
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onToggleAutoSave)
                        .testTag("ws_autosave_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .height(17.dp)
                            .clip(CircleShape)
                            .background(if (autoSave) p.themeAccent else p.gridHeaderBg)
                            .border(0.9.dp, if (autoSave) p.themeAccent else p.strongDivider, CircleShape)
                            .padding(2.dp),
                        contentAlignment = if (autoSave) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (autoSave) Color.White else p.textMuted)
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            if (panelConfig.showQatUndoRedo) {
                WsQatIconBtn(Icons.AutoMirrored.Filled.Undo, "Undo", iconScale = iconScale, showLabel = showLabels, shortLabel = "Undo", enabled = canUndo, onClick = onUndo)
                WsQatIconBtn(Icons.AutoMirrored.Filled.Redo, "Redo", iconScale = iconScale, showLabel = showLabels, shortLabel = "Redo", enabled = canRedo, onClick = onRedo)
            }
            if (panelConfig.showQatSave) {
                WsQatIconBtn(Icons.Outlined.Save, "Save", iconScale = iconScale, showLabel = showLabels, shortLabel = "Save", onClick = onSave)
            }
            if (panelConfig.showQatShare) {
                Box {
                    WsQatIconBtn(
                        icon = Icons.Outlined.IosShare,
                        desc = "Share & Export",
                        iconScale = iconScale,
                        showLabel = showLabels,
                        shortLabel = "Share",
                        onClick = { showShareMenu = true },
                        testTag = "ws_qat_share_btn"
                    )
                    DropdownMenu(
                        expanded = showShareMenu,
                        onDismissRequest = { showShareMenu = false },
                        containerColor = p.elevatedBg
                    ) {
                        WsMenuItem(
                            text = "Share Original File",
                            onClick = { showShareMenu = false; onShareFile() },
                            leading = { Icon(Icons.Outlined.Description, contentDescription = null, tint = p.themeAccent, modifier = Modifier.size(15.dp)) }
                        )
                        WsMenuItem(
                            text = "Share / Export as PDF",
                            onClick = { showShareMenu = false; onShare() },
                            leading = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(15.dp)) }
                        )
                        if (onOpenExportOptions != null) {
                            WsMenuItem(
                                text = "More Export Formats...",
                                onClick = { showShareMenu = false; onOpenExportOptions() },
                                leading = { Icon(Icons.Outlined.IosShare, contentDescription = null, tint = p.themeAccent, modifier = Modifier.size(15.dp)) }
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = p.divider)
                        WsMenuItem(
                            text = "Print Preview & Save",
                            onClick = { showShareMenu = false; onPrint() },
                            leading = { Icon(Icons.Outlined.Print, contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(15.dp)) }
                        )
                    }
                }
            }
            if (panelConfig.showQatPrint) {
                WsQatIconBtn(Icons.Outlined.Print, "Print", iconScale = iconScale, showLabel = showLabels, shortLabel = "Print", onClick = onPrint)
            }
            if (panelConfig.showQatComments) {
                WsQatIconBtn(Icons.Outlined.ChatBubbleOutline, "Comments", iconScale = iconScale, showLabel = showLabels, shortLabel = "Notes", onClick = onComments)
            }
            if (panelConfig.showQatThemeToggle) {
                WsQatIconBtn(
                    icon = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    desc = "Toggle Theme",
                    iconScale = iconScale,
                    showLabel = showLabels,
                    shortLabel = if (isDark) "Light" else "Dark",
                    onClick = onToggleDark
                )
            }
            if (panelConfig.showQatSearch) {
                WsQatIconBtn(Icons.Outlined.Search, "Search commands", iconScale = iconScale, showLabel = showLabels, shortLabel = "Find", onClick = onSearch)
            }
        }
    }
}

@Composable
private fun WsQatIconBtn(
    icon: ImageVector,
    desc: String,
    iconScale: Float = 1f,
    showLabel: Boolean = false,
    shortLabel: String = "",
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .widthIn(min = (30f * iconScale.coerceIn(0.85f, 1.3f)).dp)
            .clip(RoundedCornerShape(7.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = if (enabled) p.iconTint else p.iconMuted.copy(alpha = 0.45f),
            modifier = Modifier.size((16f * iconScale).coerceIn(13f, 24f).dp)
        )
        if (showLabel && shortLabel.isNotEmpty()) {
            Text(
                text = shortLabel,
                fontSize = 7.4.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) p.textSecondary else p.textMuted.copy(alpha = 0.45f),
                maxLines = 1
            )
        }
    }
}

// Row 3: File + Ribbon Tabs Strip (glossy theme-tinted active pill, double-tap to pin/collapse)
@Composable
fun WsRibbonTabStrip(
    tabs: List<String>,
    selectedIndex: Int,
    onFileClick: () -> Unit,
    onSelectTab: (Int) -> Unit,
    isPinned: Boolean = true,
    isOverlayOpen: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onToggleDock: (() -> Unit)? = null,
    isBottomDocked: Boolean = false,
    tabKeyTips: List<String> = emptyList()
) {
    val p = LocalWsPalette.current
    val tabScrollState = rememberScrollState()
    var lastTapIdx by remember { mutableIntStateOf(-1) }
    var lastTapUptimeMs by remember { mutableLongStateOf(0L) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.chromeBrush)
            .height(34.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(tabScrollState),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                val isFile = idx == 0
                val active = idx == selectedIndex && !isFile && (isPinned || isOverlayOpen)
                val tabInteraction = remember { MutableInteractionSource() }
                val keyTip = tabKeyTips.getOrNull(idx).orEmpty()
                Box(
                    modifier = Modifier
                        .height(27.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) p.activeTabBg else Color.Transparent)
                        .clickable(
                            interactionSource = tabInteraction,
                            indication = null
                        ) {
                            if (isFile) {
                                onFileClick()
                            } else {
                                // Fire tab switch immediately at 0ms while detecting quick double-taps to toggle pin
                                val now = SystemClock.uptimeMillis()
                                val isDoubleTap = lastTapIdx == idx && (now - lastTapUptimeMs) in 1L..280L
                                lastTapIdx = idx
                                lastTapUptimeMs = now
                                if (isDoubleTap && onTogglePin != null) {
                                    lastTapIdx = -1
                                    onTogglePin()
                                } else {
                                    onSelectTab(idx)
                                }
                            }
                        }
                        .padding(horizontal = 11.dp)
                        .testTag("ws_tab_${label.lowercase().replace(" ", "_")}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) p.textPrimary else p.textSecondary,
                            maxLines = 1
                        )
                        if (keyTip.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (p.isDark) Color(0xFF0F172A) else Color(0xFF1E293B))
                                    .border(0.75.dp, p.themeAccent, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 0.5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = keyTip,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    lineHeight = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
        // Subtle overflow chevron when additional ribbon tabs extend past the right edge
        if (tabScrollState.canScrollForward) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "More ribbon tabs",
                tint = p.textMuted.copy(alpha = 0.72f),
                modifier = Modifier.size(14.dp)
            )
        }
        val syncStatus = LocalWorkspaceSyncStatus.current
        if (syncStatus.isActiveSession) {
            WsRoomSyncStatusPill(status = syncStatus)
        }
        // Compact right-aligned ribbon move and pin controls (leaves full room for main tabs)
        if (onToggleDock != null || onTogglePin != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.inputBg.copy(alpha = 0.85f))
                    .border(0.6.dp, p.inputBorder.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 2.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                if (onToggleDock != null) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isBottomDocked) p.activeTabBg else Color.Transparent)
                            .clickable(onClick = onToggleDock)
                            .testTag("ws_ribbon_dock_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isBottomDocked) Icons.Outlined.VerticalAlignTop else Icons.Outlined.VerticalAlignBottom,
                            contentDescription = if (isBottomDocked) "Dock ribbon to top" else "Dock ribbon to bottom",
                            tint = if (isBottomDocked) p.textPrimary else p.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                if (onTogglePin != null) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isPinned) p.activeTabBg else Color.Transparent)
                            .clickable(onClick = onTogglePin)
                            .testTag("ws_ribbon_pin_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) "Unpin ribbon (auto-hide)" else "Pin ribbon open",
                            tint = if (isPinned) p.textPrimary else p.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

// Subtle status pill in the top action bar displaying live Room database sync state & auto-save timestamp
@Composable
fun WsRoomSyncStatusPill(
    status: WsRoomSyncPillUiState,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    var showDetails by remember { mutableStateOf(false) }
    var clockNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val effectiveTs = WsSyncTimestampFormatter.effectiveTimestampMs(status.lastSavedAtMs, status.roomCachedAtMs)
    // Refresh relative "Just now" -> timestamp automatically after 45s without keeping unnecessary timers alive
    LaunchedEffect(effectiveTs) {
        clockNowMs = System.currentTimeMillis()
        if (effectiveTs != null && (clockNowMs - effectiveTs) < 60_000L) {
            delay(35_000L)
            clockNowMs = System.currentTimeMillis()
        }
    }

    val isActiveSpinner = status.isRoomSyncing || (status.isDirty && status.autoSaveEnabled)
    val label = WsSyncTimestampFormatter.buildCompactLabel(status, clockNowMs)
    val syncedEmerald = if (p.isDark) Color(0xFF34D399) else Color(0xFF059669)
    val pendingAmber = if (p.isDark) Color(0xFFFBBF24) else Color(0xFFD97706)

    val dotColor by animateColorAsState(
        targetValue = when {
            status.isRoomSyncing -> p.themeAccent
            status.isDirty -> pendingAmber
            else -> syncedEmerald
        },
        animationSpec = tween(220),
        label = "ws_sync_dot_color"
    )
    val pillBg by animateColorAsState(
        targetValue = when {
            status.isRoomSyncing -> p.themeAccent.copy(alpha = if (p.isDark) 0.16f else 0.10f)
            status.isDirty -> pendingAmber.copy(alpha = if (p.isDark) 0.14f else 0.09f)
            else -> p.inputBg.copy(alpha = if (p.isDark) 0.72f else 0.80f)
        },
        animationSpec = tween(220),
        label = "ws_sync_pill_bg"
    )
    val pillBorder by animateColorAsState(
        targetValue = when {
            status.isRoomSyncing -> p.themeAccent.copy(alpha = 0.42f)
            status.isDirty -> pendingAmber.copy(alpha = 0.38f)
            else -> p.inputBorder.copy(alpha = 0.55f)
        },
        animationSpec = tween(220),
        label = "ws_sync_pill_border"
    )

    val spinRotation = if (isActiveSpinner) {
        val transition = rememberInfiniteTransition(label = "ws_room_sync_spin")
        val deg by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ws_room_sync_deg"
        )
        deg
    } else 0f

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = { showDetails = true })
                .semantics {
                    contentDescription = "Room sync and auto-save status: $label"
                }
                .testTag("ws_room_sync_status_pill"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .height(22.dp)
                    .widthIn(max = 126.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(pillBg)
                    .border(0.6.dp, pillBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isActiveSpinner) {
                    Icon(
                        imageVector = Icons.Outlined.Sync,
                        contentDescription = null,
                        tint = dotColor,
                        modifier = Modifier
                            .size(11.dp)
                            .graphicsLayer { rotationZ = spinRotation }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Text(
                    text = label,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (status.isRoomSyncing || status.isDirty) p.textPrimary else p.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        DropdownMenu(
            expanded = showDetails,
            onDismissRequest = { showDetails = false },
            containerColor = p.elevatedBg
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 220.dp, max = 276.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storage,
                        contentDescription = null,
                        tint = dotColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Room DB Sync & Auto-Save",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary
                    )
                }
                val roomSummary = when {
                    status.isRoomSyncing -> "Syncing chunks in local Room DB…"
                    status.roomChunkCount > 0 -> "Synced · ${status.roomChunkCount} cell chunk(s) cached"
                    status.roomCachedAtMs != null -> "Synced in local Room DB"
                    else -> "Active in local workspace"
                }
                Text(
                    text = roomSummary,
                    fontSize = 11.sp,
                    color = p.textSecondary
                )
                val autoSaveLabel = if (status.autoSaveEnabled) {
                    "Auto-Save On (${status.autoSaveIntervalSec}s)"
                } else {
                    "Auto-Save Off"
                }
                val savedAtText = WsSyncTimestampFormatter.formatDetailedTimestamp(effectiveTs)
                Text(
                    text = "$autoSaveLabel • Last saved: $savedAtText",
                    fontSize = 10.5.sp,
                    color = p.textMuted
                )
            }
            if (status.onSaveNow != null) {
                HorizontalDivider(thickness = 0.5.dp, color = p.divider)
                WsMenuItem(
                    text = if (status.isDirty) "Save & Sync Now" else "Sync Now",
                    onClick = {
                        showDetails = false
                        status.onSaveNow.invoke()
                    },
                    leading = {
                        Icon(
                            imageVector = Icons.Outlined.Save,
                            contentDescription = null,
                            tint = p.themeAccent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                )
            }
        }
    }
}
