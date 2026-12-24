package shree.office.officesuite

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
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatLineSpacing
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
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
import shree.office.model.RibbonRegistry
import shree.office.model.SuiteRibbonConfig
import shree.office.model.WorkspaceRibbonMode
import kotlin.math.abs

// Resolves visible Word ribbon tabs dynamically based on Essential / Advanced (Pro) / Custom config
fun wsWriterVisibleTabs(config: SuiteRibbonConfig): List<WsWriterRibbonTab> {
    val activeNames = config.activeTabsFor(RibbonRegistry.WORD_TREE).map { it.name }.toSet()
    val ordered = listOf(
        WsWriterRibbonTab.HOME to "Home",
        WsWriterRibbonTab.INSERT to "Insert",
        WsWriterRibbonTab.DRAW to "Draw",
        WsWriterRibbonTab.DESIGN to "Design",
        WsWriterRibbonTab.LAYOUT to "Layout",
        WsWriterRibbonTab.REFERENCES to "References",
        WsWriterRibbonTab.REVIEW to "Review",
        WsWriterRibbonTab.VIEW to "View"
    ).filter { (_, name) -> name in activeNames }.map { it.first }
    return ordered.ifEmpty { listOf(WsWriterRibbonTab.HOME) }
}

// Helper evaluating whether a specific Word ribbon tool ID is active under current profile
internal fun SuiteRibbonConfig.isWordToolOn(toolId: String): Boolean {
    if (mode == WorkspaceRibbonMode.PRO) return true
    val tool = RibbonRegistry.WORD_TREE
        .flatMap { it.groups }
        .flatMap { it.tools }
        .firstOrNull { it.id == toolId } ?: return false
    return isToolActive(tool)
}

private fun writerTabGroupKeys(tab: WsWriterRibbonTab): List<String> = when (tab) {
    WsWriterRibbonTab.HOME -> listOf("CLIP", "FONT", "PARA", "STYLE", "EDIT")
    WsWriterRibbonTab.INSERT -> listOf("PAGES", "ILLUS", "LINKS", "TEXT")
    WsWriterRibbonTab.DRAW -> listOf("TOOLS", "PENS", "INK")
    WsWriterRibbonTab.DESIGN -> listOf("DOCFMT", "PGBG")
    WsWriterRibbonTab.LAYOUT -> listOf("SETUP", "PARA_LAY", "ARRANGE")
    WsWriterRibbonTab.REFERENCES -> listOf("TOC", "CITES")
    WsWriterRibbonTab.REVIEW -> listOf("PROOF", "CMT", "TRACK")
    WsWriterRibbonTab.VIEW -> listOf("VIEWS", "SHOW", "ZOOM")
    WsWriterRibbonTab.FILE -> emptyList()
}

private fun writerTabDefaultExpanded(tab: WsWriterRibbonTab): Set<String> = when (tab) {
    WsWriterRibbonTab.HOME -> setOf("CLIP", "FONT", "PARA")
    WsWriterRibbonTab.INSERT -> setOf("PAGES", "ILLUS")
    WsWriterRibbonTab.DRAW -> setOf("TOOLS", "PENS")
    WsWriterRibbonTab.DESIGN -> setOf("DOCFMT", "PGBG")
    WsWriterRibbonTab.LAYOUT -> setOf("SETUP", "PARA_LAY")
    WsWriterRibbonTab.REFERENCES -> setOf("TOC", "CITES")
    WsWriterRibbonTab.REVIEW -> setOf("PROOF", "TRACK")
    WsWriterRibbonTab.VIEW -> setOf("VIEWS", "SHOW")
    WsWriterRibbonTab.FILE -> emptySet()
}

// Complete Desktop Document Ribbon consuming single DocsEditorUiState object
@Composable
fun WsWriterWordRibbon(uiState: DocsEditorUiState) {
    var openMenu by remember(uiState.ribbonTab) { mutableStateOf<String?>(null) }
    val groupKeys = remember(uiState.ribbonTab) { writerTabGroupKeys(uiState.ribbonTab) }
    val expansion = rememberWsRibbonGroupExpansion(
        tabKey = uiState.ribbonTab,
        groupKeys = groupKeys,
        defaultExpanded = writerTabDefaultExpanded(uiState.ribbonTab)
    )

    WsRibbonCard(
        allExpanded = expansion.allExpanded,
        onToggleAll = if (groupKeys.size > 1) ({ expansion.toggleAll() }) else null
    ) {
        when (uiState.ribbonTab) {
            WsWriterRibbonTab.HOME -> WsWriterHomeRibbonRow(uiState, expansion, openMenu) { openMenu = it }
            WsWriterRibbonTab.INSERT -> WsWriterInsertRibbonRow(uiState, expansion, openMenu) { openMenu = it }
            WsWriterRibbonTab.DRAW -> WsWriterDrawRibbonRow(uiState, expansion, openMenu) { openMenu = it }
            WsWriterRibbonTab.DESIGN -> WsWriterDesignRibbonRow(uiState, expansion, openMenu) { openMenu = it }
            WsWriterRibbonTab.LAYOUT -> WsWriterLayoutRibbonRow(uiState, expansion, openMenu) { openMenu = it }
            WsWriterRibbonTab.REFERENCES -> WsWriterReferencesRibbonRow(uiState, expansion)
            WsWriterRibbonTab.REVIEW -> WsWriterReviewRibbonRow(uiState, expansion)
            WsWriterRibbonTab.VIEW -> WsWriterViewRibbonRow(uiState, expansion, openMenu) { openMenu = it }
            WsWriterRibbonTab.FILE -> Unit
        }
    }
}

@Composable
private fun WsWriterHomeRibbonRow(
    uiState: DocsEditorUiState,
    expansion: WsRibbonGroupExpansionState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
    val activeBlock = uiState.activeBlock
    // Reflect inline formatting spans across the active selection in Home ribbon controls
    val st = resolveEffectiveStyleForSelection(activeBlock, uiState.activeSelection.min, uiState.activeSelection.max)
    val on = remember(uiState.wordRibbonConfig) { { id: String -> uiState.wordRibbonConfig.isWordToolOn(id) } }

    val showClip = on("w_home_paste") || on("w_home_cut") || on("w_home_copy") || on("w_home_painter")
    val showFont = on("w_home_font_family") || on("w_home_font_size") || on("w_home_bold") ||
        on("w_home_italic") || on("w_home_underline") || on("w_home_font_color") || on("w_home_highlight") ||
        on("w_home_strike") || on("w_home_subscript") || on("w_home_superscript") || on("w_home_clear_fmt")
    val showPara = on("w_home_bullets") || on("w_home_numbering") || on("w_home_align") ||
        on("w_home_line_spacing") || on("w_home_shading") || on("w_home_borders") || on("w_home_sort") || on("w_home_marks")
    val showStyle = on("w_home_style_normal") || on("w_home_style_h1") || on("w_home_style_h2") ||
        on("w_home_style_title") || on("w_home_style_h3_9")
    val showEdit = on("w_home_find") || on("w_home_replace") || on("w_home_select_obj")

    val sections = buildList {
        if (showClip) add("CLIP")
        if (showFont) add("FONT")
        if (showPara) add("PARA")
        if (showStyle) add("STYLE")
        if (showEdit) add("EDIT")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            // 1. Clipboard Group
            "CLIP" -> WsCollapsibleRibbonGroup(
                title = "Clipboard",
                expanded = expansion.isExpanded("CLIP"),
                onToggle = { expansion.toggle("CLIP") },
                icon = Icons.Outlined.ContentPaste,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                if (on("w_home_paste")) {
                    WsRibbonLargeBtn(
                        label = "Paste", customIcon = { WsPasteIcon(size = 24.dp) }, hasDropdown = true,
                        expanded = openMenu == "clip", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("clip") },
                        menuContent = { d ->
                            WsPastePopover(includePlainAndDuplicate = true, accent = p.themeAccent) { mode ->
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
                }
                if (on("w_home_cut") || on("w_home_copy")) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (on("w_home_cut")) {
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.ContentCut, onClick = { uiState.onClipboard("CUT"); uiState.onCommandExecuted() })
                        }
                        if (on("w_home_copy")) {
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.ContentCopy, onClick = { uiState.onClipboard("COPY"); uiState.onCommandExecuted() })
                        }
                    }
                }
                if (on("w_home_painter")) {
                    WsRibbonTinyIconBtn(
                        icon = Icons.Outlined.Brush,
                        active = uiState.hasFormatPainter,
                        onClick = { uiState.onClipboard("FORMAT_PAINTER"); uiState.onCommandExecuted() }
                    )
                }
            }

            // 2. Inline Desktop Font Group
            "FONT" -> WsCollapsibleRibbonGroup(
                title = "Font",
                expanded = expansion.isExpanded("FONT"),
                onToggle = { expansion.toggle("FONT") },
                icon = Icons.Outlined.TextFields,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (on("w_home_font_family")) {
                            Box {
                                val displayFam = when {
                                    st.fontFamily.equals("Georgia", true) -> "Georgia"
                                    st.fontFamily.equals("Times New Roman", true) -> "Classic Serif"
                                    st.fontFamily.equals("Courier New", true) -> "Mono Code"
                                    else -> "Modern Sans"
                                }
                                WsRibbonSelectBox(displayFam, 68) { onSetOpenMenu("font_fam") }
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
                        }
                        if (on("w_home_font_size")) {
                            Box {
                                WsRibbonSelectBox("${st.fontSizeSp.toInt()}", 36) { onSetOpenMenu("font_sz") }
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
                        }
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
                        if (on("w_home_clear_fmt")) {
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.AutoFixHigh) { uiState.onClearFormatting() }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (on("w_home_bold")) WsRibbonTinyIconBtn(glyph = "B", glyphBold = true, active = st.bold) { uiState.onUpdateBlockStyle { copy(bold = !bold) } }
                        if (on("w_home_italic")) WsRibbonTinyIconBtn(glyph = "I", glyphItalic = true, active = st.italic) { uiState.onUpdateBlockStyle { copy(italic = !italic) } }
                        if (on("w_home_underline")) WsRibbonTinyIconBtn(glyph = "U", glyphUnderline = true, active = st.underline) { uiState.onUpdateBlockStyle { copy(underline = !underline) } }
                        if (on("w_home_strike")) WsRibbonTinyIconBtn(glyph = "S", active = st.strikethrough) { uiState.onUpdateBlockStyle { copy(strikethrough = !strikethrough) } }
                        if (on("w_home_subscript")) WsRibbonTinyIconBtn(glyph = "x₂", active = st.subscript) { uiState.onUpdateBlockStyle { copy(subscript = !subscript, superscript = false) } }
                        if (on("w_home_superscript")) WsRibbonTinyIconBtn(glyph = "x²", active = st.superscript) { uiState.onUpdateBlockStyle { copy(superscript = !superscript, subscript = false) } }
                        if (on("w_home_highlight")) {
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
                                        accent = p.themeAccent,
                                        allowAutoClear = true
                                    ) { hex ->
                                        uiState.onUpdateBlockStyle { copy(highlightColorHex = hex) }
                                        uiState.onCommandExecuted()
                                        onSetOpenMenu(null)
                                    }
                                }
                            }
                        }
                        if (on("w_home_font_color")) {
                            Box {
                                val inkBar = hexToColor(st.textColorHex) ?: p.themeAccent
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
                                        accent = p.themeAccent,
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
                }
            }

            // 3. Inline Desktop Paragraph Group + Para Tools
            "PARA" -> WsCollapsibleRibbonGroup(
                title = "Paragraph",
                expanded = expansion.isExpanded("PARA"),
                onToggle = { expansion.toggle("PARA") },
                icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (on("w_home_bullets")) {
                            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatListBulleted, active = activeBlock.type == DocBlockType.BULLET) {
                                uiState.onApplyBlockType(if (activeBlock.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET)
                                uiState.onCommandExecuted()
                            }
                        }
                        if (on("w_home_numbering")) {
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.FormatListNumbered, active = activeBlock.type == DocBlockType.NUMBERED) {
                                uiState.onApplyBlockType(if (activeBlock.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED)
                                uiState.onCommandExecuted()
                            }
                        }
                        WsRibbonTinyIconBtn(icon = Icons.Outlined.CheckBox, active = activeBlock.type == DocBlockType.CHECKLIST) {
                            uiState.onApplyBlockType(if (activeBlock.type == DocBlockType.CHECKLIST) DocBlockType.PARAGRAPH else DocBlockType.CHECKLIST)
                            uiState.onCommandExecuted()
                        }
                        WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatIndentDecrease) { uiState.onUpdateBlockStyle { copy(indentLevel = (indentLevel - 1).coerceAtLeast(0)) }; uiState.onCommandExecuted() }
                        WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatIndentIncrease) { uiState.onUpdateBlockStyle { copy(indentLevel = (indentLevel + 1).coerceAtMost(6)) }; uiState.onCommandExecuted() }
                        if (on("w_home_marks")) {
                            WsRibbonTinyIconBtn(glyph = "¶", active = uiState.showFormattingMarks) { uiState.onToggleFormattingMarks(); uiState.onCommandExecuted() }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (on("w_home_align")) {
                            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, active = st.align == HorizontalAlign.LEFT) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.LEFT) }; uiState.onCommandExecuted() }
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.FormatAlignCenter, active = st.align == HorizontalAlign.CENTER) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.CENTER) }; uiState.onCommandExecuted() }
                            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatAlignRight, active = st.align == HorizontalAlign.RIGHT) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.RIGHT) }; uiState.onCommandExecuted() }
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.FormatAlignJustify, active = st.align == HorizontalAlign.JUSTIFY) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.JUSTIFY) }; uiState.onCommandExecuted() }
                        }
                        if (on("w_home_line_spacing") || on("w_home_shading") || on("w_home_sort")) {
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
                                        accent = p.themeAccent,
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
                        }
                        if (on("w_home_borders")) {
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.BorderAll, active = st.paragraphBorder) {
                                uiState.onUpdateBlockStyle { copy(paragraphBorder = !paragraphBorder) }
                                uiState.onCommandExecuted()
                            }
                        }
                    }
                }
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
            }

            // 4. Visual Styles Gallery Pills
            "STYLE" -> WsCollapsibleRibbonGroup(
                title = "Styles",
                expanded = expansion.isExpanded("STYLE"),
                onToggle = { expansion.toggle("STYLE") },
                icon = Icons.Outlined.Palette,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(
                        Triple("w_home_style_normal", DocBlockType.PARAGRAPH, "Normal"),
                        Triple("w_home_style_h1", DocBlockType.HEADING_1, "H1"),
                        Triple("w_home_style_h2", DocBlockType.HEADING_2, "H2"),
                        Triple("w_home_style_title", DocBlockType.TITLE, "Title")
                    ).filter { (id, _, _) -> on(id) }.forEach { (_, bt, shortLbl) ->
                        val sel = activeBlock.type == bt
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) p.activeTabBg else p.inputBg)
                                .border(if (sel) 1.dp else 0.7.dp, if (sel) p.themeAccent else p.divider, RoundedCornerShape(6.dp))
                                .clickable { uiState.onApplyBlockType(bt) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(shortLbl, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.themeAccent else p.textPrimary)
                        }
                    }
                }
                if (on("w_home_style_h3_9")) {
                    WsRibbonLargeBtn(
                        label = "Styles", icon = Icons.Outlined.TextFields, hasDropdown = true,
                        expanded = openMenu == "styles", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("styles") },
                        menuContent = { d ->
                            WsWriterStylesGalleryPopover(activeType = activeBlock.type, accent = p.themeAccent) { bt ->
                                uiState.onApplyBlockType(bt)
                                uiState.onCommandExecuted()
                                d()
                            }
                        }
                    )
                }
            }

            // 5. Editing, Voice, Proofing & Master Command Index
            "EDIT" -> WsCollapsibleRibbonGroup(
                title = "Editing",
                expanded = expansion.isExpanded("EDIT"),
                onToggle = { expansion.toggle("EDIT") },
                icon = Icons.Outlined.Search,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                if (on("w_home_find") || on("w_home_replace")) {
                    WsRibbonLargeBtn(
                        label = "Find", icon = Icons.Outlined.Search, hasDropdown = true,
                        expanded = openMenu == "editing", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("editing") },
                        menuContent = { d ->
                            if (on("w_home_find")) WsMenuItem("Find...", { uiState.onOpenDialog("FIND"); uiState.onCommandExecuted(); d() })
                            if (on("w_home_replace")) WsMenuItem("Replace...", { uiState.onOpenDialog("REPLACE"); uiState.onCommandExecuted(); d() })
                            WsMenuItem("Go To Page...", { uiState.onOpenDialog("GOTO"); uiState.onCommandExecuted(); d() })
                            HorizontalDivider(color = p.divider)
                            WsMenuItem("Navigation Outline", { uiState.onOpenDialog("NAV_PANE"); uiState.onCommandExecuted(); d() })
                            WsMenuItem("Statistics & Editor...", { uiState.onOpenDialog("EDITOR"); uiState.onCommandExecuted(); d() })
                            WsMenuItem("Browse All Commands...", { uiState.onOpenMasterCommands(); uiState.onCommandExecuted(); d() })
                        }
                    )
                }
                WsRibbonLargeBtn("Dictate", icon = Icons.Outlined.Mic, onClick = { uiState.onStartVoiceDictation(); uiState.onCommandExecuted() })
                WsRibbonLargeBtn("Editor", icon = Icons.Outlined.Spellcheck, onClick = { uiState.onOpenDialog("EDITOR"); uiState.onCommandExecuted() })
                WsRibbonLargeBtn("All\nCmds", icon = Icons.AutoMirrored.Outlined.MenuBook, onClick = { uiState.onOpenMasterCommands(); uiState.onCommandExecuted() })
            }
        }
    }
}
