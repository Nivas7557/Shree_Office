package shree.office.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.HorizontalAlign
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.rememberAdaptiveAccent

// Compact translucent frosted-glass Rich Text Formatting Toolbar docked above the IME / bottom dock.
// Keeps core Bold, Italic, Underline, and Bullet List controls pinned immediately in the thumb zone.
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
    modifier: Modifier = Modifier
) {
    if (activeBlock == null) return
    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    val accent = rememberAdaptiveAccent(accentColor)
    val style = activeBlock.style

    val isBullet = activeBlock.type == DocBlockType.BULLET
    val isNumbered = activeBlock.type == DocBlockType.NUMBERED
    val isChecklist = activeBlock.type == DocBlockType.CHECKLIST

    val alignIcon = when (style.align) {
        HorizontalAlign.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
        HorizontalAlign.CENTER -> Icons.Default.FormatAlignCenter
        HorizontalAlign.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
        HorizontalAlign.JUSTIFY -> Icons.Default.FormatAlignJustify
    }

    val dividerColor = colors.outline.copy(alpha = if (crystal.isDark) 0.28f else 0.20f)
    val barBg = crystal.dockBg.copy(alpha = if (crystal.isDark) 0.88f else 0.92f)
    val rimColor = Color.White.copy(alpha = if (crystal.isDark) 0.14f else 0.65f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(barBg)
            .border(0.8.dp, rimColor, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Far-Left Ribbon Tabs toggle (instant access to Home/Insert/Layout/etc. while keyboard stays open)
            RichFormatToggleButton(
                icon = Icons.Default.DashboardCustomize,
                contentDescription = if (isRibbonOpen) "Close Ribbon Tabs" else "Open Ribbon Tabs",
                active = isRibbonOpen,
                accent = accent,
                testTag = "docs_ime_ribbon_btn",
                onClick = onOpenRibbonTabs
            )

            ToolbarHairlineDivider(dividerColor)

            // Core Rich Text Controls (always pinned first with zero horizontal scrolling)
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

            // Quick Font Size Controls (A- / current size / A+) right beside B, I, U
            RichFormatTextButton(
                label = "A-",
                contentDescription = "Decrease Font Size",
                enabled = style.fontSizeSp > 8f,
                accent = accent,
                testTag = "docs_rtf_font_dec_btn",
                onClick = onDecreaseFontSize
            )
            androidx.compose.material3.Text(
                text = "${style.fontSizeSp.toInt()}",
                color = colors.onSurface.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium,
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
                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                contentDescription = "Bullet List",
                active = isBullet,
                accent = accent,
                testTag = "docs_rtf_bullet_btn",
                onClick = onToggleBulletList
            )

            ToolbarHairlineDivider(dividerColor)

            // Extended quick formatting controls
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
                icon = Icons.Default.FormatStrikethrough,
                contentDescription = "Strikethrough",
                active = style.strikethrough,
                accent = accent,
                testTag = "docs_rtf_strike_btn",
                onClick = onToggleStrikethrough
            )

            ToolbarHairlineDivider(dividerColor)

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

            ToolbarHairlineDivider(dividerColor)

            RichFormatToggleButton(
                icon = Icons.Default.FormatColorText,
                contentDescription = "Text Color & Highlight",
                active = style.textColorHex.isNotBlank() || style.highlightColorHex.isNotBlank(),
                accent = accent,
                colorDot = OfficeTokens.parseHexColor(style.textColorHex, Color.Transparent),
                testTag = "docs_rtf_color_btn",
                onClick = onOpenColors
            )
            RichFormatToggleButton(
                icon = Icons.Default.Add,
                contentDescription = if (isBullet) "Add Bullet Item" else if (isNumbered) "Add Numbered Item" else "Add Paragraph",
                active = false,
                accent = accent,
                testTag = "docs_rtf_add_block_btn",
                onClick = onAddNextBlock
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
    }
}

@Composable
private fun ToolbarHairlineDivider(color: Color) {
    Box(
        modifier = Modifier
            .padding(horizontal = 3.dp)
            .width(1.dp)
            .height(22.dp)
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
            .size(width = 38.dp, height = 34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(pillBg)
            .border(0.9.dp, pillBorder, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(19.dp)
        )
        if (colorDot != Color.Transparent) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .width(14.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colorDot)
            )
        }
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
            .size(width = 34.dp, height = 34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClickLabel = contentDescription, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Text(
            text = label,
            color = if (enabled) accent else ink,
            style = MaterialTheme.typography.labelLarge
        )
    }
}
