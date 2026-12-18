package shree.office.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.config.AppConfig
import shree.office.config.EditorSettings
import shree.office.ui.theme.GlossyTheme
import java.text.SimpleDateFormat
import java.util.*

enum class RibbonTab(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.FormatShapes),
    INSERT("Insert", Icons.Default.AddBox),
    LAYOUT("Layout", Icons.Default.DashboardCustomize),
    REVIEW("Review", Icons.Default.FindInPage)
}

@Composable
fun ThumbZoneRibbon(
    settings: EditorSettings,
    onSettingsChange: (EditorSettings) -> Unit,
    isBold: Boolean,
    onToggleBold: () -> Unit,
    isItalic: Boolean,
    onToggleItalic: () -> Unit,
    isUnderline: Boolean,
    onToggleUnderline: () -> Unit,
    isStrike: Boolean,
    onToggleStrike: () -> Unit,
    textAlign: TextAlign,
    onAlignChange: (TextAlign) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    formatPainterActive: Boolean,
    onToggleFormatPainter: () -> Unit,
    onInsertSnippet: (String) -> Unit,
    onCaseTransform: (Int) -> Unit,
    onOpenTableDialog: () -> Unit,
    onOpenFindDialog: () -> Unit,
    onReadAloud: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var selectedTab by remember { mutableStateOf(RibbonTab.HOME) }
    var isExpanded by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = GlossyTheme.RibbonRadius, topEnd = GlossyTheme.RibbonRadius))
            .background(GlossyTheme.GlassCard)
            .border(1.dp, GlossyTheme.SpecularBorder, RoundedCornerShape(topStart = GlossyTheme.RibbonRadius, topEnd = GlossyTheme.RibbonRadius))
            .padding(top = 8.dp, bottom = 10.dp)
    ) {
        // Quick Thumb Action Bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ThumbPillButton(Icons.AutoMirrored.Filled.Undo, enabled = canUndo, onClick = onUndo)
                ThumbPillButton(Icons.AutoMirrored.Filled.Redo, enabled = canRedo, onClick = onRedo)
                ThumbPillButton(Icons.Default.FormatPaint, active = formatPainterActive, onClick = onToggleFormatPainter)
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(0.08f))
                    .clickable { isExpanded = !isExpanded }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (isExpanded) "Hide Ribbon" else "Show Ribbon",
                        color = GlossyTheme.ElectricCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        null,
                        tint = GlossyTheme.ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Expandable MS Office Controls Drawer
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                when (selectedTab) {
                    RibbonTab.HOME -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val currentFont = AppConfig.FONT_FAMILIES[settings.fontFamilyIndex].first
                            RibbonChip(text = currentFont) {
                                val nextIdx = (settings.fontFamilyIndex + 1) % AppConfig.FONT_FAMILIES.size
                                onSettingsChange(settings.copy(fontFamilyIndex = nextIdx))
                            }
                            RibbonChip(text = "${settings.fontSizeSp.toInt()}pt") {
                                val curIdx = AppConfig.FONT_SIZES.indexOf(settings.fontSizeSp).coerceAtLeast(0)
                                val nextSize = AppConfig.FONT_SIZES[(curIdx + 1) % AppConfig.FONT_SIZES.size]
                                onSettingsChange(settings.copy(fontSizeSp = nextSize))
                            }
                            RibbonIconToggle(Icons.Default.FormatBold, isBold, onToggleBold)
                            RibbonIconToggle(Icons.Default.FormatItalic, isItalic, onToggleItalic)
                            RibbonIconToggle(Icons.Default.FormatUnderlined, isUnderline, onToggleUnderline)
                            RibbonIconToggle(Icons.Default.FormatStrikethrough, isStrike, onToggleStrike)
                            RibbonChip(text = "H1") {
                                onSettingsChange(settings.copy(fontSizeSp = 24f))
                                if (!isBold) onToggleBold()
                            }
                            RibbonChip(text = "H2") {
                                onSettingsChange(settings.copy(fontSizeSp = 20f))
                                if (!isBold) onToggleBold()
                            }
                            RibbonChip(text = "Reset") {
                                onSettingsChange(EditorSettings(isDarkPaper = settings.isDarkPaper))
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RibbonIconToggle(Icons.AutoMirrored.Filled.FormatAlignLeft, textAlign == TextAlign.Start) { onAlignChange(TextAlign.Start) }
                            RibbonIconToggle(Icons.Default.FormatAlignCenter, textAlign == TextAlign.Center) { onAlignChange(TextAlign.Center) }
                            RibbonIconToggle(Icons.AutoMirrored.Filled.FormatAlignRight, textAlign == TextAlign.End) { onAlignChange(TextAlign.End) }
                            RibbonIconToggle(Icons.AutoMirrored.Filled.FormatListBulleted, false) { onInsertSnippet("\n• ") }
                            RibbonChip(text = "1. List") { onInsertSnippet("\n1. ") }
                            RibbonChip(text = "☑ Task") { onInsertSnippet("\n☐ ") }

                            val activeTextColor = AppConfig.TEXT_COLORS[settings.textColorIndex]
                            RibbonChip(text = activeTextColor.first, accentDot = activeTextColor.second) {
                                val nextColor = (settings.textColorIndex + 1) % AppConfig.TEXT_COLORS.size
                                onSettingsChange(settings.copy(textColorIndex = nextColor))
                            }

                            val activeHighlight = AppConfig.HIGHLIGHT_COLORS[settings.highlightColorIndex]
                            RibbonChip(text = "Highlight", accentDot = activeHighlight.second) {
                                val nextHl = (settings.highlightColorIndex + 1) % AppConfig.HIGHLIGHT_COLORS.size
                                onSettingsChange(settings.copy(highlightColorIndex = nextHl))
                            }
                        }
                    }

                    RibbonTab.INSERT -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RibbonChip(text = "Table", icon = Icons.Default.TableChart) {
                                onOpenTableDialog()
                            }
                            RibbonChip(text = "Date", icon = Icons.Default.CalendarToday) {
                                val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
                                onInsertSnippet(dateStr)
                            }
                            RibbonChip(text = "Time", icon = Icons.Default.Schedule) {
                                val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                                onInsertSnippet(timeStr)
                            }
                            RibbonChip(text = "Divider", icon = Icons.Default.HorizontalRule) {
                                onInsertSnippet(AppConfig.DIVIDER_SNIPPET)
                            }
                            RibbonChip(text = "Page Break", icon = Icons.Default.InsertPageBreak) {
                                onInsertSnippet(AppConfig.PAGE_BREAK_SNIPPET)
                            }
                            RibbonChip(text = "Quote", icon = Icons.Default.FormatQuote) {
                                onInsertSnippet(AppConfig.QUOTE_SNIPPET)
                            }
                            RibbonChip(text = "Link", icon = Icons.Default.Link) {
                                onInsertSnippet(AppConfig.LINK_SNIPPET)
                            }
                            RibbonChip(text = "Comment", icon = Icons.Default.AddComment) {
                                onInsertSnippet(AppConfig.COMMENT_SNIPPET)
                            }
                        }
                    }

                    RibbonTab.LAYOUT -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val activeMargin = AppConfig.MARGIN_PRESETS[settings.marginIndex].first
                            RibbonChip(text = "Margin: $activeMargin", icon = Icons.Default.Padding) {
                                val nextIdx = (settings.marginIndex + 1) % AppConfig.MARGIN_PRESETS.size
                                onSettingsChange(settings.copy(marginIndex = nextIdx))
                            }
                            val activeSpacing = AppConfig.LINE_SPACING_PRESETS[settings.lineSpacingIndex].first
                            RibbonChip(text = "Spacing: $activeSpacing", icon = Icons.Default.FormatLineSpacing) {
                                val nextIdx = (settings.lineSpacingIndex + 1) % AppConfig.LINE_SPACING_PRESETS.size
                                onSettingsChange(settings.copy(lineSpacingIndex = nextIdx))
                            }
                            RibbonChip(
                                text = if (settings.isDarkPaper) "Paper: Dark" else "Paper: Light",
                                icon = if (settings.isDarkPaper) Icons.Default.DarkMode else Icons.Default.LightMode
                            ) {
                                onSettingsChange(settings.copy(isDarkPaper = !settings.isDarkPaper))
                            }
                        }
                    }

                    RibbonTab.REVIEW -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RibbonChip(text = "Find & Replace", icon = Icons.Default.FindReplace) {
                                onOpenFindDialog()
                            }
                            RibbonChip(text = "Read Aloud", icon = Icons.AutoMirrored.Filled.VolumeUp) {
                                onReadAloud()
                            }
                            RibbonChip(text = "UPPER") {
                                onCaseTransform(1)
                            }
                            RibbonChip(text = "lower") {
                                onCaseTransform(2)
                            }
                            RibbonChip(text = "Title Case") {
                                onCaseTransform(3)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Bottom Thumb Tab Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RibbonTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isSelected) GlossyTheme.ElectricCyan.copy(alpha = 0.18f) else Color.Transparent)
                        .border(1.dp, if (isSelected) GlossyTheme.ElectricCyan else Color.Transparent, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (selectedTab == tab) isExpanded = !isExpanded
                            else {
                                selectedTab = tab
                                isExpanded = true
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        tab.icon,
                        null,
                        tint = if (isSelected) GlossyTheme.ElectricCyan else Color.White.copy(0.65f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        tab.title,
                        color = if (isSelected) GlossyTheme.ElectricCyan else Color.White.copy(0.75f),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
