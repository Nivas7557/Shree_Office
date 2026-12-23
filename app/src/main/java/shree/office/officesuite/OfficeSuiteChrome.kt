package shree.office.officesuite

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.ui.components.LocalBottomBarSizePreset
import shree.office.ui.components.LocalBottomPanelConfig
import shree.office.ui.components.springPressScale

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
    var showNewMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().background(p.chromeBrush)) {
        HorizontalDivider(thickness = 0.55.dp, color = p.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height((40f * barScale).dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Home button -> returns smoothly to Shree Office HomeScreen
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size((32f * barScale.coerceAtMost(1.22f)).dp)
                    .springPressScale(pressedScale = 0.90f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onHomeClick
                    )
                    .testTag("ws_home_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = "Home",
                    tint = p.iconTint,
                    modifier = Modifier.size(19.dp)
                )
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
                    WsSuiteBadgeIcon(suite = suite, size = 15.dp)
                    Text(
                        text = tab.fileEntry.title,
                        fontSize = 12.sp,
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
                    Box(
                        modifier = Modifier
                            .size(20.dp)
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
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                }
            }
        }

        Spacer(Modifier.width(4.dp))

        // Quick `+` New Document Tab button
        Box {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size((30f * barScale.coerceAtMost(1.22f)).dp)
                    .springPressScale(pressedScale = 0.90f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(p.ribbonBg.copy(alpha = if (p.isGlossy) 0.50f else 0.7f))
                    .border(0.7.dp, p.divider, RoundedCornerShape(9.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showNewMenu = true }
                    .testTag("ws_new_tab_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New tab", tint = p.iconTint, modifier = Modifier.size(17.dp))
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
    var showShareMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().background(p.chromeBrush)) {
        HorizontalDivider(thickness = 0.5.dp, color = p.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height((33f * barScale).dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (panelConfig.showQatAutoSave) {
                Text(
                    text = "AutoSave",
                    fontSize = 11.5.sp,
                    color = p.textSecondary,
                    fontWeight = FontWeight.Normal
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .width(30.dp)
                        .height(17.dp)
                        .clip(CircleShape)
                        .background(if (autoSave) p.themeAccent else p.gridHeaderBg)
                        .border(0.9.dp, if (autoSave) p.themeAccent else p.strongDivider, CircleShape)
                        .clickable(onClick = onToggleAutoSave)
                        .padding(2.dp)
                        .testTag("ws_autosave_toggle"),
                    contentAlignment = if (autoSave) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (autoSave) Color.White else p.textMuted)
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            if (panelConfig.showQatUndoRedo) {
                WsQatIconBtn(Icons.AutoMirrored.Filled.Undo, "Undo", enabled = canUndo, onClick = onUndo)
                WsQatIconBtn(Icons.AutoMirrored.Filled.Redo, "Redo", enabled = canRedo, onClick = onRedo)
            }
            if (panelConfig.showQatSave) {
                WsQatIconBtn(Icons.Outlined.Save, "Save", onClick = onSave)
            }
            if (panelConfig.showQatShare) {
                Box {
                    WsQatIconBtn(
                        icon = Icons.Outlined.IosShare,
                        desc = "Share & Export",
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
                WsQatIconBtn(Icons.Outlined.Print, "Print", onClick = onPrint)
            }
            if (panelConfig.showQatComments) {
                WsQatIconBtn(Icons.Outlined.ChatBubbleOutline, "Comments", onClick = onComments)
            }

            Spacer(Modifier.weight(1f))

            if (panelConfig.showQatThemeToggle) {
                WsQatIconBtn(
                    icon = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    desc = "Toggle Theme",
                    onClick = onToggleDark
                )
                Spacer(Modifier.width(4.dp))
            }
            if (panelConfig.showQatSearch) {
                WsQatIconBtn(Icons.Outlined.Search, "Search commands", onClick = onSearch)
            }
        }
    }
}

@Composable
private fun WsQatIconBtn(
    icon: ImageVector,
    desc: String,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = if (enabled) p.iconTint else p.iconMuted.copy(alpha = 0.45f),
            modifier = Modifier.size(16.dp)
        )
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
        // Quick Top/Bottom Thumb-Zone Dock toggle button
        if (onToggleDock != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isBottomDocked) p.activeTabBg else Color.Transparent)
                    .clickable(onClick = onToggleDock)
                    .testTag("ws_ribbon_dock_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isBottomDocked) Icons.Outlined.VerticalAlignTop else Icons.Outlined.VerticalAlignBottom,
                    contentDescription = if (isBottomDocked) "Dock ribbon to top" else "Dock ribbon to bottom",
                    tint = if (isBottomDocked) p.textPrimary else p.textMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        if (onTogglePin != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isPinned) p.activeTabBg else Color.Transparent)
                    .clickable(onClick = onTogglePin)
                    .testTag("ws_ribbon_pin_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = if (isPinned) "Unpin ribbon (auto-hide)" else "Pin ribbon open",
                    tint = if (isPinned) p.textPrimary else p.textMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
