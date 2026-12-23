package shree.office.officesuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlockType
import shree.office.model.HorizontalAlign
import shree.office.ui.components.springPressScale
import kotlin.math.abs

// Always-available docked rich text formatting toolbar for mobile & tablet productivity,
// supporting both paragraph formatting and inline text selection spans plus 1-tap Export options.
@Composable
fun WsRichTextFormattingBar(
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val activeBlock = uiState.activeBlock
    val isReadOnly = uiState.doc.isReadOnly || uiState.doc.hasLoadError
    val sel = uiState.activeSelection
    val hasSelection = !sel.collapsed && sel.length > 0 && uiState.activeBlockIndex < uiState.doc.blocks.size
    val effStyle = remember(activeBlock, sel) {
        resolveEffectiveStyleForSelection(activeBlock, sel.start, sel.end)
    }

    var openPopup by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(p.chromeBrush)
    ) {
        HorizontalDivider(thickness = 0.65.dp, color = p.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (!isReadOnly) {
                    // Scope Pill: shows whether edits target Selected Text vs Paragraph
                    AnimatedVisibility(visible = hasSelection, enter = fadeIn(), exit = fadeOut()) {
                        Row(
                            modifier = Modifier
                                .padding(end = 3.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(p.writerBlue.copy(alpha = 0.14f))
                                .border(0.65.dp, p.writerBlue.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                                .testTag("writer_toolbar_selection_badge"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sel ${abs(sel.end - sel.start)}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = p.writerBlue,
                                maxLines = 1
                            )
                        }
                    }

                    // Undo & Redo quick actions
                    WsFormatIconBtn(
                        icon = Icons.AutoMirrored.Filled.Undo,
                        contentDesc = "Undo",
                        enabled = uiState.canUndo,
                        tag = "writer_toolbar_undo"
                    ) { uiState.onUndo() }
                    WsFormatIconBtn(
                        icon = Icons.AutoMirrored.Filled.Redo,
                        contentDesc = "Redo",
                        enabled = uiState.canRedo,
                        tag = "writer_toolbar_redo"
                    ) { uiState.onRedo() }

                    WsToolbarPipe()

                    // Block / Heading Style Picker Pill
                    Box {
                        val styleLabel = when (activeBlock.type) {
                            DocBlockType.TITLE -> "Title"
                            DocBlockType.SUBTITLE -> "Sub"
                            DocBlockType.HEADING_1 -> "H1"
                            DocBlockType.HEADING_2 -> "H2"
                            DocBlockType.HEADING_3 -> "H3"
                            DocBlockType.QUOTE -> "Quote"
                            DocBlockType.CALLOUT -> "Callout"
                            DocBlockType.CODE_BLOCK -> "Code"
                            DocBlockType.BULLET -> "Bullet"
                            DocBlockType.NUMBERED -> "List"
                            DocBlockType.CHECKLIST -> "Check"
                            else -> "Normal"
                        }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .springPressScale()
                                .clip(RoundedCornerShape(8.dp))
                                .background(p.inputBg)
                                .border(0.65.dp, p.divider, RoundedCornerShape(8.dp))
                                .clickable { openPopup = "block_style" }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("writer_toolbar_style_btn"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = styleLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.writerBlue,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Paragraph Style",
                                tint = p.textMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = openPopup == "block_style",
                            onDismissRequest = { openPopup = null },
                            containerColor = p.elevatedBg
                        ) {
                            listOf(
                                DocBlockType.PARAGRAPH to "Normal Body",
                                DocBlockType.TITLE to "Document Title",
                                DocBlockType.SUBTITLE to "Subtitle",
                                DocBlockType.HEADING_1 to "Heading 1",
                                DocBlockType.HEADING_2 to "Heading 2",
                                DocBlockType.HEADING_3 to "Heading 3",
                                DocBlockType.QUOTE to "Block Quote",
                                DocBlockType.CALLOUT to "Callout Box",
                                DocBlockType.CODE_BLOCK to "Code Block"
                            ).forEach { (bt, label) ->
                                WsMenuItem(
                                    text = label,
                                    onClick = {
                                        uiState.onApplyBlockType(bt)
                                        openPopup = null
                                    },
                                    selected = activeBlock.type == bt
                                )
                            }
                        }
                    }

                    WsToolbarPipe()

                    // Inline Character Formatting: B / I / U / S
                    WsFormatIconBtn(
                        icon = Icons.Outlined.FormatBold,
                        contentDesc = "Bold",
                        active = effStyle.bold,
                        tag = "writer_toolbar_bold"
                    ) { uiState.onUpdateBlockStyle { copy(bold = !bold) } }

                    WsFormatIconBtn(
                        icon = Icons.Outlined.FormatItalic,
                        contentDesc = "Italic",
                        active = effStyle.italic,
                        tag = "writer_toolbar_italic"
                    ) { uiState.onUpdateBlockStyle { copy(italic = !italic) } }

                    WsFormatIconBtn(
                        icon = Icons.Outlined.FormatUnderlined,
                        contentDesc = "Underline",
                        active = effStyle.underline,
                        tag = "writer_toolbar_underline"
                    ) { uiState.onUpdateBlockStyle { copy(underline = !underline) } }

                    WsFormatIconBtn(
                        icon = Icons.Outlined.FormatStrikethrough,
                        contentDesc = "Strikethrough",
                        active = effStyle.strikethrough,
                        tag = "writer_toolbar_strike"
                    ) { uiState.onUpdateBlockStyle { copy(strikethrough = !strikethrough) } }

                    // Font Size Stepper Pill
                    Box {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .springPressScale()
                                .clip(RoundedCornerShape(8.dp))
                                .background(p.inputBg)
                                .border(0.65.dp, p.divider, RoundedCornerShape(8.dp))
                                .clickable { openPopup = "font_size" }
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                                .testTag("writer_toolbar_font_size"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${effStyle.fontSizeSp.toInt()}pt",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.textPrimary,
                                maxLines = 1
                            )
                        }
                        DropdownMenu(
                            expanded = openPopup == "font_size",
                            onDismissRequest = { openPopup = null },
                            containerColor = p.elevatedBg
                        ) {
                            listOf(9f, 10f, 11f, 12f, 14f, 16f, 18f, 22f, 26f, 32f).forEach { sz ->
                                WsMenuItem(
                                    text = "${sz.toInt()} pt",
                                    onClick = {
                                        uiState.onUpdateBlockStyle { copy(fontSizeSp = sz) }
                                        openPopup = null
                                    },
                                    selected = effStyle.fontSizeSp.toInt() == sz.toInt()
                                )
                            }
                        }
                    }

                    // Ink Color Swatch Popover
                    Box {
                        val inkDot = hexToColor(effStyle.textColorHex) ?: p.textPrimary
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .springPressScale()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { openPopup = "text_color" }
                                .padding(horizontal = 6.dp, vertical = 5.dp)
                                .testTag("writer_toolbar_text_color"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("A", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                                Box(
                                    modifier = Modifier
                                        .width(14.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(inkDot)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = openPopup == "text_color",
                            onDismissRequest = { openPopup = null },
                            containerColor = p.elevatedBg
                        ) {
                            WsColorPalettePopover(
                                title = if (hasSelection) "Selection Text Color" else "Paragraph Ink Color",
                                swatches = WsWriterInkColors.filter { it.hex.isNotEmpty() }.map { it.hex to it.color },
                                selectedHex = effStyle.textColorHex,
                                accent = p.writerBlue,
                                allowAutoClear = true
                            ) { hex ->
                                uiState.onUpdateBlockStyle { copy(textColorHex = hex) }
                                openPopup = null
                            }
                        }
                    }

                    // Highlight Color Swatch Popover
                    Box {
                        val hlColor = hexToColor(effStyle.highlightColorHex) ?: Color(0xFFFEF08A)
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .springPressScale()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (effStyle.highlightColorHex.isNotEmpty()) p.writerPillBg else Color.Transparent)
                                .clickable { openPopup = "highlight_color" }
                                .padding(horizontal = 6.dp, vertical = 5.dp)
                                .testTag("writer_toolbar_highlight"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("ab", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Box(
                                    modifier = Modifier
                                        .width(15.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(hlColor)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = openPopup == "highlight_color",
                            onDismissRequest = { openPopup = null },
                            containerColor = p.elevatedBg
                        ) {
                            WsColorPalettePopover(
                                title = if (hasSelection) "Highlight Selection" else "Highlight Paragraph",
                                swatches = WsWriterHighlightColors.filter { it.hex.isNotEmpty() }.map { it.hex to it.color },
                                selectedHex = effStyle.highlightColorHex,
                                accent = p.writerBlue,
                                allowAutoClear = true
                            ) { hex ->
                                uiState.onUpdateBlockStyle { copy(highlightColorHex = hex) }
                                openPopup = null
                            }
                        }
                    }

                    WsFormatIconBtn(
                        icon = Icons.Outlined.FormatClear,
                        contentDesc = "Clear Formatting",
                        tag = "writer_toolbar_clear_fmt"
                    ) { uiState.onClearFormatting() }

                    WsToolbarPipe()

                    // Lists: Bullet / Numbered / Checklist
                    WsFormatIconBtn(
                        icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        contentDesc = "Bulleted List",
                        active = activeBlock.type == DocBlockType.BULLET,
                        tag = "writer_toolbar_bullet"
                    ) {
                        uiState.onApplyBlockType(
                            if (activeBlock.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET
                        )
                    }
                    WsFormatIconBtn(
                        icon = Icons.Outlined.FormatListNumbered,
                        contentDesc = "Numbered List",
                        active = activeBlock.type == DocBlockType.NUMBERED,
                        tag = "writer_toolbar_numbered"
                    ) {
                        uiState.onApplyBlockType(
                            if (activeBlock.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED
                        )
                    }
                    WsFormatIconBtn(
                        icon = Icons.Outlined.CheckBox,
                        contentDesc = "Checklist",
                        active = activeBlock.type == DocBlockType.CHECKLIST,
                        tag = "writer_toolbar_checklist"
                    ) {
                        uiState.onApplyBlockType(
                            if (activeBlock.type == DocBlockType.CHECKLIST) DocBlockType.PARAGRAPH else DocBlockType.CHECKLIST
                        )
                    }

                    // Alignment Popover
                    Box {
                        val alignIcon = when (activeBlock.style.align) {
                            HorizontalAlign.CENTER -> Icons.Outlined.FormatAlignCenter
                            HorizontalAlign.RIGHT -> Icons.AutoMirrored.Outlined.FormatAlignRight
                            HorizontalAlign.JUSTIFY -> Icons.Outlined.FormatAlignJustify
                            HorizontalAlign.LEFT -> Icons.AutoMirrored.Outlined.FormatAlignLeft
                        }
                        WsFormatIconBtn(
                            icon = alignIcon,
                            contentDesc = "Text Alignment",
                            active = activeBlock.style.align != HorizontalAlign.LEFT,
                            tag = "writer_toolbar_align"
                        ) { openPopup = "align" }
                        DropdownMenu(
                            expanded = openPopup == "align",
                            onDismissRequest = { openPopup = null },
                            containerColor = p.elevatedBg
                        ) {
                            WsMenuItem("Align Left", { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.LEFT) }; openPopup = null }, selected = activeBlock.style.align == HorizontalAlign.LEFT)
                            WsMenuItem("Align Center", { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.CENTER) }; openPopup = null }, selected = activeBlock.style.align == HorizontalAlign.CENTER)
                            WsMenuItem("Align Right", { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.RIGHT) }; openPopup = null }, selected = activeBlock.style.align == HorizontalAlign.RIGHT)
                            WsMenuItem("Justify", { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.JUSTIFY) }; openPopup = null }, selected = activeBlock.style.align == HorizontalAlign.JUSTIFY)
                        }
                    }

                    // Indent Decrease / Increase
                    WsFormatIconBtn(
                        icon = Icons.AutoMirrored.Outlined.FormatIndentDecrease,
                        contentDesc = "Decrease Indent",
                        enabled = activeBlock.style.indentLevel > 0,
                        tag = "writer_toolbar_outdent"
                    ) { uiState.onUpdateBlockStyle { copy(indentLevel = (indentLevel - 1).coerceAtLeast(0)) } }
                    WsFormatIconBtn(
                        icon = Icons.AutoMirrored.Outlined.FormatIndentIncrease,
                        contentDesc = "Increase Indent",
                        tag = "writer_toolbar_indent"
                    ) { uiState.onUpdateBlockStyle { copy(indentLevel = (indentLevel + 1).coerceAtMost(6)) } }

                    WsToolbarPipe()

                    // Quick Insert: Link / Table / Page Break / New Paragraph
                    WsFormatIconBtn(
                        icon = Icons.Outlined.Link,
                        contentDesc = "Insert Link",
                        active = !activeBlock.hyperlinkUrl.isNullOrBlank(),
                        tag = "writer_toolbar_link"
                    ) { uiState.onOpenDialog("HYPERLINK") }
                    WsFormatIconBtn(
                        icon = Icons.Outlined.TableChart,
                        contentDesc = "Insert Table",
                        tag = "writer_toolbar_table"
                    ) { uiState.onOpenDialog("INSERT_TABLE") }
                    WsFormatIconBtn(
                        icon = Icons.Outlined.InsertPageBreak,
                        contentDesc = "Insert Page Break",
                        tag = "writer_toolbar_page_break"
                    ) { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, "") }
                    WsFormatIconBtn(
                        icon = Icons.Outlined.Add,
                        contentDesc = "Add Paragraph Below",
                        tag = "writer_toolbar_add_para"
                    ) { uiState.onAddParagraphAfter(uiState.safeActiveBlockIndex) }
                } else {
                    Text(
                        text = if (uiState.doc.hasLoadError) "Recovery Read-Only" else "Read-Only Document",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = p.textSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            // Always-reachable Export Options pill pinned on the right
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .springPressScale()
                    .clip(RoundedCornerShape(9.dp))
                    .background(p.writerBlue)
                    .clickable(onClick = uiState.onOpenExportDialog)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("writer_toolbar_export_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.IosShare,
                    contentDescription = "Export Document",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Export",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun WsFormatIconBtn(
    icon: ImageVector,
    contentDesc: String,
    active: Boolean = false,
    enabled: Boolean = true,
    tag: String,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    val bg by animateColorAsState(
        targetValue = if (active) p.writerBlue.copy(alpha = 0.16f) else Color.Transparent,
        label = "fmt_btn_bg"
    )
    val tint = when {
        !enabled -> p.iconMuted.copy(alpha = 0.35f)
        active -> p.writerBlue
        else -> p.textPrimary
    }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .springPressScale()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                .border(
                    width = if (active) 0.75.dp else 0.dp,
                    color = if (active) p.writerBlue.copy(alpha = 0.45f) else Color.Transparent,
                    shape = RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun WsToolbarPipe() {
    val p = LocalWsPalette.current
    Box(
        modifier = Modifier
            .padding(horizontal = 3.dp)
            .width(1.dp)
            .height(20.dp)
            .background(p.divider)
    )
}
