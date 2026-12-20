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

    val dividerColor = colors.outline.copy(alpha = if (crystal.isDark) 0.25f else 0.16f)
    val barBg = crystal.popoverBg.copy(alpha = if (crystal.isDark) 0.90f else 0.95f)
    val rimColor = crystal.specularRim

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .clip(CircleShape)
                .background(barBg)
                .border(0.85.dp, rimColor, CircleShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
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

            // Compact 3-mode segment switcher capsule (Aa | ≡ | ✨)
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceVariant.copy(alpha = if (crystal.isDark) 0.48f else 0.65f))
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                ImeDockSegment.entries.forEach { seg ->
                    val selected = activeSegment == seg
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = 30.dp, height = 28.dp)
                            .clip(CircleShape)
                            .background(if (selected) accent else Color.Transparent)
                            .clickable(onClickLabel = seg.desc) { activeSegment = seg }
                            .testTag("docs_ime_seg_${seg.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = seg.label,
                            fontSize = if (seg == ImeDockSegment.QUICK) 11.5.sp else 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) Color.White else colors.onSurface.copy(alpha = 0.80f),
                            maxLines = 1
                        )
                    }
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
    val pillBg = if (active) accent.copy(alpha = 0.20f) else Color.Transparent
    val pillBorder = if (active) accent.copy(alpha = 0.55f) else Color.Transparent
    val iconTint = when {
        !enabled -> colors.onSurfaceVariant.copy(alpha = 0.30f)
        active -> accent
        else -> colors.onSurface.copy(alpha = 0.88f)
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = 36.dp, height = 32.dp)
            .clip(CircleShape)
            .background(pillBg)
            .border(0.9.dp, pillBorder, CircleShape)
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
            .heightIn(min = 32.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.12f))
            .border(0.75.dp, accent.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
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
