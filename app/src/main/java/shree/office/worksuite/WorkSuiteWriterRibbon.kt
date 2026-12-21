package shree.office.worksuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderAll
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatLineSpacing
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlockType
import shree.office.model.HorizontalAlign
import kotlin.math.abs

// Complete Desktop Document Ribbon consuming single DocsEditorUiState object
@Composable
fun WsWriterWordRibbon(uiState: DocsEditorUiState) {
    var openMenu by remember(uiState.ribbonTab) { mutableStateOf<String?>(null) }

    WsRibbonCard {
        when (uiState.ribbonTab) {
            WsWriterRibbonTab.HOME -> WsWriterHomeRibbonRow(uiState, openMenu) { openMenu = it }
            WsWriterRibbonTab.INSERT -> WsWriterInsertRibbonRow(uiState, openMenu) { openMenu = it }
            WsWriterRibbonTab.DRAW -> WsWriterDrawRibbonRow(uiState, openMenu) { openMenu = it }
            WsWriterRibbonTab.DESIGN -> WsWriterDesignRibbonRow(uiState, openMenu) { openMenu = it }
            WsWriterRibbonTab.LAYOUT -> WsWriterLayoutRibbonRow(uiState, openMenu) { openMenu = it }
            WsWriterRibbonTab.REFERENCES -> WsWriterReferencesRibbonRow(uiState)
            WsWriterRibbonTab.REVIEW -> WsWriterReviewRibbonRow(uiState)
            WsWriterRibbonTab.VIEW -> WsWriterViewRibbonRow(uiState, openMenu) { openMenu = it }
            WsWriterRibbonTab.FILE -> Unit
        }
    }
}

@Composable
private fun WsWriterHomeRibbonRow(
    uiState: DocsEditorUiState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
    val activeBlock = uiState.activeBlock
    val st = activeBlock.style
    var paraSubPage by remember(openMenu) { mutableStateOf("ROOT") }

    // 1. Clipboard Group (PC Ribbon inline icons + Visual Paste popover)
    WsRibbonLargeBtn(
        label = "Paste", customIcon = { WsPasteIcon(size = 24.dp) }, hasDropdown = true,
        expanded = openMenu == "clip", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("clip") },
        menuContent = { d ->
            WsPastePopover(includePlainAndDuplicate = true, accent = p.writerBlue) { mode ->
                when (mode) {
                    "DUPLICATE" -> uiState.onDuplicateActiveBlock()
                    "PASTE_PLAIN" -> uiState.onClipboard("PASTE_PLAIN")
                    else -> uiState.onClipboard("PASTE")
                }
                uiState.onCommandExecuted()
                d()
            }
        }
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WsRibbonTinyIconBtn(icon = Icons.Outlined.ContentCut, onClick = { uiState.onClipboard("CUT"); uiState.onCommandExecuted() })
        WsRibbonTinyIconBtn(icon = Icons.Outlined.ContentCopy, onClick = { uiState.onClipboard("COPY"); uiState.onCommandExecuted() })
    }
    WsRibbonTinyIconBtn(
        icon = Icons.Outlined.Brush,
        active = uiState.hasFormatPainter,
        onClick = { uiState.onClipboard("FORMAT_PAINTER"); uiState.onCommandExecuted() }
    )
    WsRibbonDivider()

    // 2. Inline Desktop Font Group (Family, Size, Grow/Shrink, B I U S Sub Sup Highlight Ink Case Clear)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box {
                val displayFam = when {
                    st.fontFamily.equals("Georgia", true) -> "Georgia"
                    st.fontFamily.equals("Times New Roman", true) -> "Classic Serif"
                    st.fontFamily.equals("Courier New", true) -> "Mono Code"
                    else -> "Modern Sans"
                }
                WsRibbonSelectBox(displayFam, 86) { onSetOpenMenu("font_fam") }
                DropdownMenu(
                    expanded = openMenu == "font_fam",
                    onDismissRequest = { onSetOpenMenu(null) },
                    containerColor = p.elevatedBg
                ) {
                    listOf(
                        "Modern Sans" to "Calibri",
                        "Editorial Serif" to "Georgia",
                        "Classic Serif" to "Times New Roman",
                        "Mono Code" to "Courier New"
                    ).forEach { (disp, fam) ->
                        WsMenuItem(disp, { uiState.onUpdateBlockStyle { copy(fontFamily = fam) }; onSetOpenMenu(null) }, selected = st.fontFamily.equals(fam, true))
                    }
                }
            }
            Box {
                WsRibbonSelectBox("${st.fontSizeSp.toInt()}", 44) { onSetOpenMenu("font_sz") }
                DropdownMenu(
                    expanded = openMenu == "font_sz",
                    onDismissRequest = { onSetOpenMenu(null) },
                    containerColor = p.elevatedBg
                ) {
                    listOf(9f, 10f, 11f, 12f, 14f, 16f, 18f, 22f, 26f, 32f).forEach { sz ->
                        WsMenuItem("${sz.toInt()} pt", { uiState.onUpdateBlockStyle { copy(fontSizeSp = sz) }; onSetOpenMenu(null) }, selected = st.fontSizeSp.toInt() == sz.toInt())
                    }
                }
            }
            WsRibbonTinyIconBtn(glyph = "A▲") { uiState.onUpdateBlockStyle { copy(fontSizeSp = (fontSizeSp + 2f).coerceAtMost(42f)) } }
            WsRibbonTinyIconBtn(glyph = "A▼") { uiState.onUpdateBlockStyle { copy(fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(8f)) } }
            Box {
                WsRibbonTinyIconBtn(glyph = "Aa", hasDropdown = true) { onSetOpenMenu("font_case") }
                DropdownMenu(
                    expanded = openMenu == "font_case",
                    onDismissRequest = { onSetOpenMenu(null) },
                    containerColor = p.elevatedBg
                ) {
                    WsChangeCaseMode.entries.forEach { cm ->
                        WsMenuItem(cm.label, { uiState.onChangeCase(cm); onSetOpenMenu(null) })
                    }
                }
            }
            WsRibbonTinyIconBtn(icon = Icons.Outlined.AutoFixHigh) { uiState.onClearFormatting() }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            WsRibbonTinyIconBtn(glyph = "B", glyphBold = true, active = st.bold) { uiState.onUpdateBlockStyle { copy(bold = !bold) } }
            WsRibbonTinyIconBtn(glyph = "I", glyphItalic = true, active = st.italic) { uiState.onUpdateBlockStyle { copy(italic = !italic) } }
            WsRibbonTinyIconBtn(glyph = "U", glyphUnderline = true, active = st.underline) { uiState.onUpdateBlockStyle { copy(underline = !underline) } }
            WsRibbonTinyIconBtn(glyph = "S", active = st.strikethrough) { uiState.onUpdateBlockStyle { copy(strikethrough = !strikethrough) } }
            WsRibbonTinyIconBtn(glyph = "x₂", active = st.subscript) { uiState.onUpdateBlockStyle { copy(subscript = !subscript, superscript = false) } }
            WsRibbonTinyIconBtn(glyph = "x²", active = st.superscript) { uiState.onUpdateBlockStyle { copy(superscript = !superscript, subscript = false) } }
            Box {
                val hlBar = hexToColor(st.highlightColorHex) ?: Color(0xFFFEF08A)
                WsRibbonTinyIconBtn(glyph = "ab", underlineBarColor = hlBar, hasDropdown = true, active = st.highlightColorHex.isNotEmpty()) { onSetOpenMenu("font_hl") }
                DropdownMenu(
                    expanded = openMenu == "font_hl",
                    onDismissRequest = { onSetOpenMenu(null) },
                    containerColor = p.elevatedBg
                ) {
                    WsColorPalettePopover(
                        title = "Text Highlight",
                        swatches = WsWriterHighlightColors.filter { it.hex.isNotEmpty() }.map { it.hex to it.color },
                        selectedHex = st.highlightColorHex,
                        accent = p.writerBlue,
                        allowAutoClear = true
                    ) { hex ->
                        uiState.onUpdateBlockStyle { copy(highlightColorHex = hex) }
                        uiState.onCommandExecuted()
                        onSetOpenMenu(null)
                    }
                }
            }
            Box {
                val inkBar = hexToColor(st.textColorHex) ?: p.writerBlue
                WsRibbonTinyIconBtn(glyph = "A", glyphBold = true, underlineBarColor = inkBar, hasDropdown = true) { onSetOpenMenu("font_clr") }
                DropdownMenu(
                    expanded = openMenu == "font_clr",
                    onDismissRequest = { onSetOpenMenu(null) },
                    containerColor = p.elevatedBg
                ) {
                    WsColorPalettePopover(
                        title = "Font Ink Color",
                        swatches = WsWriterInkColors.filter { it.hex.isNotEmpty() }.map { it.hex to it.color },
                        selectedHex = st.textColorHex,
                        accent = p.writerBlue,
                        allowAutoClear = true
                    ) { hex ->
                        uiState.onUpdateBlockStyle { copy(textColorHex = hex) }
                        uiState.onCommandExecuted()
                        onSetOpenMenu(null)
                    }
                }
            }
        }
    }
    WsRibbonDivider()

    // 3. Inline Desktop Paragraph Group + Nested Spacing/Border Visual Popover
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatListBulleted, active = activeBlock.type == DocBlockType.BULLET) {
                uiState.onApplyBlockType(if (activeBlock.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET)
                uiState.onCommandExecuted()
            }
            WsRibbonTinyIconBtn(icon = Icons.Outlined.FormatListNumbered, active = activeBlock.type == DocBlockType.NUMBERED) {
                uiState.onApplyBlockType(if (activeBlock.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED)
                uiState.onCommandExecuted()
            }
            WsRibbonTinyIconBtn(icon = Icons.Outlined.CheckBox, active = activeBlock.type == DocBlockType.CHECKLIST) {
                uiState.onApplyBlockType(if (activeBlock.type == DocBlockType.CHECKLIST) DocBlockType.PARAGRAPH else DocBlockType.CHECKLIST)
                uiState.onCommandExecuted()
            }
            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatIndentDecrease) { uiState.onUpdateBlockStyle { copy(indentLevel = (indentLevel - 1).coerceAtLeast(0)) }; uiState.onCommandExecuted() }
            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatIndentIncrease) { uiState.onUpdateBlockStyle { copy(indentLevel = (indentLevel + 1).coerceAtMost(6)) }; uiState.onCommandExecuted() }
            WsRibbonTinyIconBtn(glyph = "¶", active = uiState.showFormattingMarks) { uiState.onToggleFormattingMarks(); uiState.onCommandExecuted() }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, active = st.align == HorizontalAlign.LEFT) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.LEFT) }; uiState.onCommandExecuted() }
            WsRibbonTinyIconBtn(icon = Icons.Outlined.FormatAlignCenter, active = st.align == HorizontalAlign.CENTER) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.CENTER) }; uiState.onCommandExecuted() }
            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatAlignRight, active = st.align == HorizontalAlign.RIGHT) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.RIGHT) }; uiState.onCommandExecuted() }
            WsRibbonTinyIconBtn(icon = Icons.Outlined.FormatAlignJustify, active = st.align == HorizontalAlign.JUSTIFY) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.JUSTIFY) }; uiState.onCommandExecuted() }
            Box {
                WsRibbonTinyIconBtn(icon = Icons.Outlined.FormatLineSpacing, hasDropdown = true) { onSetOpenMenu("para_pop") }
                DropdownMenu(
                    expanded = openMenu == "para_pop",
                    onDismissRequest = { onSetOpenMenu(null) },
                    containerColor = p.elevatedBg
                ) {
                    val d = { onSetOpenMenu(null) }
                    WsWriterParaSpacingPopover(
                        currentSpacing = st.lineSpacing,
                        hasBorder = st.paragraphBorder,
                        hasShading = st.paragraphShadingHex.isNotBlank(),
                        hasPageBorder = uiState.doc.pageSetup.showPageBorder,
                        accent = p.writerBlue,
                        onSetSpacing = { v -> uiState.onUpdateBlockStyle { copy(lineSpacing = v) }; uiState.onCommandExecuted(); d() },
                        onAddSpaceAfter = { uiState.onUpdateBlockStyle { copy(spaceAfterDp = (spaceAfterDp + 6).coerceAtMost(36)) }; uiState.onCommandExecuted(); d() },
                        onRemoveSpaceAfter = { uiState.onUpdateBlockStyle { copy(spaceAfterDp = 0) }; uiState.onCommandExecuted(); d() },
                        onToggleBorder = { uiState.onUpdateBlockStyle { copy(paragraphBorder = !paragraphBorder) }; uiState.onCommandExecuted(); d() },
                        onToggleShading = { uiState.onUpdateBlockStyle { copy(paragraphShadingHex = if (paragraphShadingHex.isNotBlank()) "" else "#EEF2FF") }; uiState.onCommandExecuted(); d() },
                        onTogglePageBorder = { uiState.onTogglePageBorder(); uiState.onCommandExecuted(); d() },
                        onSort = { asc -> uiState.onSortParagraphs(asc); uiState.onCommandExecuted(); d() },
                        onOpenParaDialog = { uiState.onOpenDialog("PARAGRAPH_OPTIONS"); uiState.onCommandExecuted(); d() }
                    )
                }
            }
            WsRibbonTinyIconBtn(icon = Icons.Outlined.BorderAll, active = st.paragraphBorder) {
                uiState.onUpdateBlockStyle { copy(paragraphBorder = !paragraphBorder) }
                uiState.onCommandExecuted()
            }
        }
    }

    // Paragraph Tools (all 12 exact cleanup/split commands)
    WsRibbonLargeBtn(
        label = "Para\nTools", icon = Icons.Outlined.MoreHoriz, hasDropdown = true,
        expanded = openMenu == "ptools", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("ptools") },
        menuContent = { d ->
            WsParagraphToolAction.entries.forEachIndexed { idx, act ->
                if (idx == 9) HorizontalDivider(color = p.divider)
                WsMenuItem(act.label, { uiState.onParagraphTool(act); d() })
            }
        }
    )
    WsRibbonDivider()

    // 4. Visual Styles Gallery Pills
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(
            DocBlockType.PARAGRAPH to "Normal",
            DocBlockType.HEADING_1 to "H1",
            DocBlockType.HEADING_2 to "H2",
            DocBlockType.TITLE to "Title"
        ).forEach { (bt, shortLbl) ->
            val sel = activeBlock.type == bt
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (sel) p.writerPillBg else p.inputBg)
                    .border(if (sel) 1.dp else 0.7.dp, if (sel) p.writerBlue else p.divider, RoundedCornerShape(6.dp))
                    .clickable { uiState.onApplyBlockType(bt) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(shortLbl, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.writerBlue else p.textPrimary)
            }
        }
    }
    WsRibbonLargeBtn(
        label = "Styles", icon = Icons.Outlined.TextFields, hasDropdown = true,
        expanded = openMenu == "styles", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("styles") },
        menuContent = { d ->
            WsWriterStylesGalleryPopover(activeType = activeBlock.type, accent = p.writerBlue) { bt ->
                uiState.onApplyBlockType(bt)
                uiState.onCommandExecuted()
                d()
            }
        }
    )
    WsRibbonDivider()

    // 5. Editing, Voice, Proofing & Master Command Index
    WsRibbonLargeBtn(
        label = "Find", icon = Icons.Outlined.Search, hasDropdown = true,
        expanded = openMenu == "editing", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("editing") },
        menuContent = { d ->
            WsMenuItem("Find...", { uiState.onOpenDialog("FIND"); uiState.onCommandExecuted(); d() })
            WsMenuItem("Replace...", { uiState.onOpenDialog("REPLACE"); uiState.onCommandExecuted(); d() })
            WsMenuItem("Go To Page...", { uiState.onOpenDialog("GOTO"); uiState.onCommandExecuted(); d() })
            HorizontalDivider(color = p.divider)
            WsMenuItem("Navigation Outline", { uiState.onOpenDialog("NAV_PANE"); uiState.onCommandExecuted(); d() })
            WsMenuItem("Statistics & Editor...", { uiState.onOpenDialog("EDITOR"); uiState.onCommandExecuted(); d() })
            WsMenuItem("Browse All Commands...", { uiState.onOpenMasterCommands(); uiState.onCommandExecuted(); d() })
        }
    )
    WsRibbonLargeBtn("Dictate", icon = Icons.Outlined.Mic, onClick = { uiState.onStartVoiceDictation(); uiState.onCommandExecuted() })
    WsRibbonLargeBtn("Editor", icon = Icons.Outlined.Spellcheck, onClick = { uiState.onOpenDialog("EDITOR"); uiState.onCommandExecuted() })
    WsRibbonLargeBtn("All\nCmds", icon = Icons.AutoMirrored.Outlined.MenuBook, onClick = { uiState.onOpenMasterCommands(); uiState.onCommandExecuted() })
}
