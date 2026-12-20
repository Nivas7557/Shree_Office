package shree.office.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.HorizontalAlign
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.rememberAdaptiveAccent

private enum class ImeDockSegment(val label: String, val desc: String) {
    FORMAT("Aa", "Text Formatting"),
    PARAGRAPH("≡", "Lists & Alignment"),
    QUICK("✨", "AI & Quick Insert")
}

// Lightweight floating crystal micro-pill docked above the soft keyboard.
// Replaces heavy full-width scrolling lists with a 3-mode contextual capsule (Aa | ≡ | ✨).
@Composable
fun DocRichTextToolbar(
    activeBlock: DocBlock?,
    accentColor: Color = OfficeTokens.DocBlue,
    isRibbonOpen: Boolean = false,
    onOpenRibbonTabs: () -> Unit = {},
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onDecreaseFontSize: () -> Unit = {},
    onIncreaseFontSize: () -> Unit = {},
    onToggleBulletList: () -> Unit,
    onToggleNumberedList: () -> Unit,
    onToggleChecklist: () -> Unit,
    onToggleStrikethrough: () -> Unit,
    onCycleAlign: () -> Unit,
    onOutdent: () -> Unit,
    onIndent: () -> Unit,
    onAddNextBlock: () -> Unit,
    onOpenColors: () -> Unit,
    onClearFormat: () -> Unit,
    onOpenAiCopilot: () -> Unit = {},
    onInsertTable: () -> Unit = {},
    onInsertDivider: () -> Unit = {},
    onDismissKeyboard: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (activeBlock == null) return
    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    val accent = rememberAdaptiveAccent(accentColor)
    val style = activeBlock.style
    var activeSegment by remember { mutableStateOf(ImeDockSegment.FORMAT) }

    val isBullet = activeBlock.type == DocBlockType.BULLET
    val isNumbered = activeBlock.type == DocBlockType.NUMBERED
    val isChecklist = activeBlock.type == DocBlockType.CHECKLIST

    val alignIcon = when (style.align) {
        HorizontalAlign.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
        HorizontalAlign.CENTER -> Icons.Default.FormatAlignCenter
        HorizontalAlign.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
        HorizontalAlign.JUSTIFY -> Icons.Default.FormatAlignJustify
    }

    val dividerColor = crystal.hairlineBorder
    val barBg = crystal.popoverBg

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.6.dp)
                .background(dividerColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            // Far-Left: Ribbon Tabs Drawer Toggle
            RichFormatToggleButton(
                icon = Icons.Default.DashboardCustomize,
                contentDescription = if (isRibbonOpen) "Close Ribbon Tabs" else "Open Ribbon Tabs",
                active = isRibbonOpen,
                accent = accent,
                testTag = "docs_ime_ribbon_btn",
                onClick = onOpenRibbonTabs
            )

            ToolbarHairlineDivider(dividerColor)

            // Compact inline mode switchers (Aa | ≡ | ✨) — NO nested capsule inside capsule!
            ImeDockSegment.entries.forEach { seg ->
                val selected = activeSegment == seg
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable(onClickLabel = seg.desc) { activeSegment = seg }
                        .padding(horizontal = 7.dp, vertical = 6.dp)
                        .testTag("docs_ime_seg_${seg.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = seg.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) accent else colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            ToolbarHairlineDivider(dividerColor)

            // Focused contextual actions (5-6 clean controls per mode instead of a 16-item list)
            AnimatedContent(
                targetState = activeSegment,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "ime_dock_segment",
                modifier = Modifier.weight(1f)
            ) { segment ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    when (segment) {
                        ImeDockSegment.FORMAT -> {
                            RichFormatToggleButton(
                                icon = Icons.Default.FormatBold,
                                contentDescription = "Bold",
                                active = style.bold,
                                accent = accent,
                                testTag = "docs_rtf_bold_btn",
                                onClick = onToggleBold
                            )
                            RichFormatToggleButton(
                                icon = Icons.Default.FormatItalic,
                                contentDescription = "Italic",
                                active = style.italic,
                                accent = accent,
                                testTag = "docs_rtf_italic_btn",
                                onClick = onToggleItalic
                            )
                            RichFormatToggleButton(
                                icon = Icons.Default.FormatUnderlined,
                                contentDescription = "Underline",
                                active = style.underline,
                                accent = accent,
                                testTag = "docs_rtf_underline_btn",
                                onClick = onToggleUnderline
                            )
                            RichFormatToggleButton(
                                icon = Icons.Default.FormatStrikethrough,
                                contentDescription = "Strikethrough",
                                active = style.strikethrough,
                                accent = accent,
                                testTag = "docs_rtf_strike_btn",
                                onClick = onToggleStrikethrough
                            )
                            RichFormatTextButton(
                                label = "A-",
                                contentDescription = "Decrease Font Size",
                                enabled = style.fontSizeSp > 8f,
                                accent = accent,
                                testTag = "docs_rtf_font_dec_btn",
                                onClick = onDecreaseFontSize
                            )
                            Text(
                                text = "${style.fontSizeSp.toInt()}",
                                color = colors.onSurface.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 1.dp)
                            )
                            RichFormatTextButton(
                                label = "A+",
                                contentDescription = "Increase Font Size",
                                enabled = style.fontSizeSp < 48f,
                                accent = accent,
                                testTag = "docs_rtf_font_inc_btn",
                                onClick = onIncreaseFontSize
                            )
                            RichFormatToggleButton(
                                icon = Icons.Default.FormatColorText,
                                contentDescription = "Text Color & Highlight",
                                active = style.textColorHex.isNotBlank() || style.highlightColorHex.isNotBlank(),
                                accent = accent,
                                colorDot = OfficeTokens.parseHexColor(style.textColorHex, Color.Transparent),
                                testTag = "docs_rtf_color_btn",
                                onClick = onOpenColors
                            )
                        }

                        ImeDockSegment.PARAGRAPH -> {
                            RichFormatToggleButton(
                                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "Bullet List",
                                active = isBullet,
                                accent = accent,
                                testTag = "docs_rtf_bullet_btn",
                                onClick = onToggleBulletList
                            )
                            RichFormatToggleButton(
                                icon = Icons.Default.FormatListNumbered,
                                contentDescription = "Numbered List",
                                active = isNumbered,
                                accent = accent,
                                testTag = "docs_rtf_numbered_btn",
                                onClick = onToggleNumberedList
                            )
                            RichFormatToggleButton(
                                icon = Icons.Default.CheckBox,
                                contentDescription = "Checklist",
                                active = isChecklist,
                                accent = accent,
                                testTag = "docs_rtf_checklist_btn",
                                onClick = onToggleChecklist
                            )
                            RichFormatToggleButton(
                                icon = alignIcon,
                                contentDescription = "Alignment: ${style.align.name}",
                                active = style.align != HorizontalAlign.LEFT,
                                accent = accent,
                                testTag = "docs_rtf_align_btn",
                                onClick = onCycleAlign
                            )
                            RichFormatToggleButton(
                                icon = Icons.AutoMirrored.Filled.FormatIndentDecrease,
                                contentDescription = "Decrease Indent",
                                active = false,
                                enabled = style.indentLevel > 0,
                                accent = accent,
                                testTag = "docs_rtf_outdent_btn",
                                onClick = onOutdent
                            )
                            RichFormatToggleButton(
                                icon = Icons.AutoMirrored.Filled.FormatIndentIncrease,
                                contentDescription = "Increase Indent",
                                active = style.indentLevel > 0,
                                enabled = style.indentLevel < 4,
                                accent = accent,
                                testTag = "docs_rtf_indent_btn",
                                onClick = onIndent
                            )
                            RichFormatToggleButton(
                                icon = Icons.Default.FormatClear,
                                contentDescription = "Clear Formatting",
                                active = false,
                                accent = OfficeTokens.DangerRed,
                                testTag = "docs_rtf_clear_btn",
                                onClick = onClearFormat
                            )
                        }

                        ImeDockSegment.QUICK -> {
                            RichFormatPillAction(
                                icon = Icons.Default.AutoAwesome,
                                label = "AI",
                                accent = accent,
                                testTag = "docs_rtf_ai_btn",
                                onClick = onOpenAiCopilot
                            )
                            RichFormatPillAction(
                                icon = Icons.Default.Add,
                                label = if (isBullet) "Bullet" else if (isNumbered) "Item" else "Para",
                                accent = accent,
                                testTag = "docs_rtf_add_block_btn",
                                onClick = onAddNextBlock
                            )
                            RichFormatPillAction(
                                icon = Icons.Default.TableChart,
                                label = "Table",
                                accent = accent,
                                testTag = "docs_rtf_table_btn",
                                onClick = onInsertTable
                            )
                            RichFormatPillAction(
                                icon = Icons.Default.HorizontalRule,
                                label = "Line",
                                accent = accent,
                                testTag = "docs_rtf_divider_btn",
                                onClick = onInsertDivider
                            )
                        }
                    }
                }
            }

            ToolbarHairlineDivider(dividerColor)

            // Far-Right: Quick Keyboard Dismiss button
            RichFormatToggleButton(
                icon = Icons.Default.KeyboardHide,
                contentDescription = "Hide Keyboard",
                active = false,
                accent = colors.onSurfaceVariant,
                testTag = "docs_ime_hide_btn",
                onClick = onDismissKeyboard
            )
        }
    }
}

@Composable
private fun ToolbarHairlineDivider(color: Color) {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .height(20.dp)
            .background(color)
    )
}

@Composable
private fun RichFormatToggleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    accent: Color,
    testTag: String,
    enabled: Boolean = true,
    colorDot: Color = Color.Transparent,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val pillBg = if (active) accent.copy(alpha = 0.18f) else Color.Transparent
    val iconTint = when {
        !enabled -> colors.onSurfaceVariant.copy(alpha = 0.30f)
        active -> accent
        else -> colors.onSurface.copy(alpha = 0.88f)
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = 34.dp, height = 30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(pillBg)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        if (colorDot != Color.Transparent) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .width(14.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colorDot)
            )
        }
    }
}

@Composable
private fun RichFormatPillAction(
    icon: ImageVector,
    label: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1)
    }
}

@Composable
private fun RichFormatTextButton(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ink = if (enabled) colors.onSurface.copy(alpha = 0.90f) else colors.onSurfaceVariant.copy(alpha = 0.30f)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = 32.dp, height = 32.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClickLabel = contentDescription, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) accent else ink,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}
