package shree.office.worksuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Row 1: Exact Top Suite Switcher Bar (Home icon + Writer | Slides | Sheets pills)
@Composable
fun WsTopSuiteBar(
    activeSuite: WsSuiteApp,
    onHomeClick: () -> Unit,
    onSelectSuite: (WsSuiteApp) -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.surfaceBg)
            .statusBarsPadding()
            .height(44.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onHomeClick)
                .testTag("ws_home_btn"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Home,
                contentDescription = "Home",
                tint = p.iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WsSuiteApp.entries.forEach { suite ->
                val selected = activeSuite == suite
                val pillBg = when {
                    !selected -> Color.Transparent
                    suite == WsSuiteApp.WRITER -> p.writerPillBg
                    suite == WsSuiteApp.SLIDES -> p.slidesPillBg
                    else -> p.sheetsPillBg
                }
                val textColor = when {
                    !selected -> p.textSecondary
                    suite == WsSuiteApp.WRITER -> p.writerBlue
                    suite == WsSuiteApp.SLIDES -> p.slidesOrange
                    else -> p.sheetsGreen
                }
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg)
                        .clickable { onSelectSuite(suite) }
                        .padding(horizontal = 10.dp)
                        .testTag("ws_suite_${suite.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WsSuiteBadgeIcon(suite = suite, size = 16.dp)
                    Text(
                        text = suite.label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
    HorizontalDivider(thickness = 0.7.dp, color = p.divider)
}

// Row 2: Exact Quick Access Toolbar (AutoSave toggle, Undo, Redo, Save, Print, Comments, Theme Moon, Share, Search)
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
    onShare: () -> Unit,
    onSearch: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.chromeBg)
            .height(36.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "AutoSave",
            fontSize = 11.5.sp,
            color = p.textSecondary,
            fontWeight = FontWeight.Normal
        )
        Spacer(Modifier.width(6.dp))
        // Compact pill switch matching video frame 00:00
        Box(
            modifier = Modifier
                .width(30.dp)
                .height(17.dp)
                .clip(CircleShape)
                .background(if (autoSave) p.sheetsGreen else p.gridHeaderBg)
                .border(1.dp, if (autoSave) p.sheetsGreen else p.strongDivider, CircleShape)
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
        Spacer(Modifier.width(10.dp))
        // Undo
        WsQatIconBtn(Icons.AutoMirrored.Filled.Undo, "Undo", enabled = canUndo, onClick = onUndo)
        WsQatIconBtn(Icons.AutoMirrored.Filled.Redo, "Redo", enabled = canRedo, onClick = onRedo)
        WsQatIconBtn(Icons.Outlined.Save, "Save", onClick = onSave)
        WsQatIconBtn(Icons.Outlined.Print, "Print", onClick = onPrint)
        WsQatIconBtn(Icons.Outlined.ChatBubbleOutline, "Comments", onClick = onComments)

        Spacer(Modifier.weight(1f))

        // Theme toggle moon/sun
        WsQatIconBtn(
            icon = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
            desc = "Toggle Theme",
            onClick = onToggleDark
        )
        Spacer(Modifier.width(2.dp))
        // Share ▾
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onShare)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(Icons.Outlined.IosShare, contentDescription = "Share", tint = p.iconTint, modifier = Modifier.size(15.dp))
            Text("Share", fontSize = 11.5.sp, color = p.textPrimary, fontWeight = FontWeight.Medium)
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.width(2.dp))
        WsQatIconBtn(Icons.Outlined.Search, "Search commands", onClick = onSearch)
    }
}

@Composable
private fun WsQatIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = if (enabled) p.iconTint else p.iconMuted.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp)
        )
    }
}

// Row 3: File + Ribbon Tabs Strip (horizontally scrollable, exact active pill highlight)
@Composable
fun WsRibbonTabStrip(
    tabs: List<String>,
    selectedIndex: Int,
    onFileClick: () -> Unit,
    onSelectTab: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.chromeBg)
            .height(34.dp)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { idx, label ->
            val isFile = idx == 0
            val active = idx == selectedIndex && !isFile
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (active) p.activeTabBg else Color.Transparent)
                    .clickable {
                        if (isFile) onFileClick() else onSelectTab(idx)
                    }
                    .padding(horizontal = 11.dp)
                    .testTag("ws_tab_${label.lowercase().replace(" ", "_")}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 12.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) p.textPrimary else p.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}
