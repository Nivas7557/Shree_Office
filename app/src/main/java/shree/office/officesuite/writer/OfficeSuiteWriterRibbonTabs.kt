package shree.office.officesuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.BorderAll
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import shree.office.model.DocBlockType
import shree.office.model.PaperTheme
import kotlin.math.abs

@Composable
internal fun WsWriterInsertRibbonRow(
    uiState: DocsEditorUiState,
    expansion: WsRibbonGroupExpansionState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
    val st = uiState.activeBlock.style
    val on = remember(uiState.wordRibbonConfig) { { id: String -> uiState.wordRibbonConfig.isWordToolOn(id) } }

    val showPages = on("w_ins_blank_page") || on("w_ins_page_break") || on("w_ins_cover_page") || on("w_ins_table")
    val showIllus = on("w_ins_pictures") || on("w_ins_shapes") || on("w_ins_icons")
    val showLinks = on("w_ins_hyperlink") || on("w_ins_bookmark") || on("w_ins_header") || on("w_ins_footer")
    val showText = on("w_ins_text_box") || on("w_ins_wordart") || on("w_ins_drop_cap") ||
        on("w_ins_signature") || on("w_ins_datetime") || on("w_ins_equation") || on("w_ins_symbol")

    val sections = buildList {
        if (showPages) add("PAGES")
        if (showIllus) add("ILLUS")
        if (showLinks) add("LINKS")
        if (showText) add("TEXT")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "PAGES" -> WsCollapsibleRibbonGroup("Pages & Tables", expansion.isExpanded("PAGES"), { expansion.toggle("PAGES") }, Icons.AutoMirrored.Outlined.NoteAdd, p.themeAccent, divAfter) {
                if (on("w_ins_blank_page") || on("w_ins_page_break") || on("w_ins_cover_page")) {
                    WsRibbonLargeBtn(
                        "Pages", icon = Icons.AutoMirrored.Outlined.NoteAdd, hasDropdown = true,
                        expanded = openMenu == "pages", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("pages") },
                        menuContent = { d ->
                            if (on("w_ins_cover_page")) WsMenuItem("Cover Page", { uiState.onInsertBlock(DocBlockType.TITLE, "DOCUMENT TITLE\nSubtitle • Author • Date"); d() })
                            if (on("w_ins_blank_page")) WsMenuItem("Blank Page", { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, ""); uiState.onInsertBlock(DocBlockType.PARAGRAPH, ""); d() })
                            if (on("w_ins_page_break")) WsMenuItem("Page Break", { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, ""); d() })
                        }
                    )
                }
                if (on("w_ins_table")) {
                    WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = { uiState.onOpenDialog("INSERT_TABLE") })
                }
            }
            "ILLUS" -> WsCollapsibleRibbonGroup("Media", expansion.isExpanded("ILLUS"), { expansion.toggle("ILLUS") }, Icons.Outlined.Image, p.themeAccent, divAfter) {
                if (on("w_ins_pictures")) WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = uiState.onPickPicture)
                if (on("w_ins_shapes")) {
                    WsRibbonLargeBtn(
                        "Shapes", icon = Icons.Outlined.Category, hasDropdown = true,
                        expanded = openMenu == "shapes", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("shapes") },
                        menuContent = { d ->
                            WsShapesGridPopover(
                                shapes = listOf("Notice Box", "Warning Callout", "Key Takeaway", "Approval Stamp", "Action Item"),
                                accent = p.themeAccent
                            ) { sh ->
                                uiState.onInsertShapeBadge(sh)
                                uiState.onCommandExecuted()
                                d()
                            }
                        }
                    )
                }
                if (on("w_ins_icons")) {
                    WsRibbonLargeBtn(
                        "Icons", icon = Icons.Outlined.GridOn, hasDropdown = true,
                        expanded = openMenu == "icons", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("icons") },
                        menuContent = { d ->
                            WsSymbolGridPopover(
                                title = "Document Icons",
                                items = listOf("✓" to "Verified", "★" to "Priority", "⚑" to "Milestone", "⚠" to "Caution", "✉" to "Contact", "☎" to "Phone", "📍" to "Place", "📅" to "Date"),
                                accent = p.themeAccent
                            ) { sym ->
                                uiState.onInsertField(sym)
                                uiState.onCommandExecuted()
                                d()
                            }
                        }
                    )
                }
            }
            "LINKS" -> WsCollapsibleRibbonGroup("Links & Hdr", expansion.isExpanded("LINKS"), { expansion.toggle("LINKS") }, Icons.Outlined.Link, p.themeAccent, divAfter) {
                if (on("w_ins_hyperlink")) WsRibbonLargeBtn("Link", icon = Icons.Outlined.Link, onClick = { uiState.onOpenDialog("HYPERLINK") })
                WsRibbonLargeBtn("Comment", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { uiState.onOpenDialog("ADD_COMMENT") })
                if (on("w_ins_header") || on("w_ins_footer")) WsRibbonLargeBtn("Header &\nFooter", icon = Icons.Outlined.TableRows, onClick = { uiState.onOpenDialog("HEADER_FOOTER") })
            }
            "TEXT" -> WsCollapsibleRibbonGroup("Text & Sym", expansion.isExpanded("TEXT"), { expansion.toggle("TEXT") }, Icons.Outlined.TextFields, p.themeAccent, divAfter) {
                WsRibbonLargeBtn(
                    "Text", icon = Icons.Outlined.TextFields, hasDropdown = true,
                    expanded = openMenu == "text", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("text") },
                    menuContent = { d ->
                        if (on("w_ins_text_box")) WsMenuItem("Text Box / Callout", { uiState.onInsertBlock(DocBlockType.TEXT_BOX, "Note: Add highlight text here."); d() })
                        if (on("w_ins_wordart")) WsMenuItem("Styled Banner...", { uiState.onOpenDialog("WORDART"); d() })
                        if (on("w_ins_drop_cap")) WsMenuItem("Drop Cap (Toggle)", { uiState.onUpdateBlockStyle { copy(dropCap = !dropCap) }; d() }, selected = st.dropCap)
                        if (on("w_ins_signature")) WsMenuItem("Signature Line", { uiState.onInsertBlock(DocBlockType.SIGNATURE, "Yours faithfully,\n\n______________________\nName & Designation"); d() })
                        HorizontalDivider(color = p.divider)
                        if (on("w_ins_datetime")) {
                            WsMenuItem("Insert Date", { uiState.onInsertField("DATE"); d() })
                            WsMenuItem("Insert Date (Long)", { uiState.onInsertField("DATE_LONG"); d() })
                            WsMenuItem("Insert Time", { uiState.onInsertField("TIME"); d() })
                        }
                        WsMenuItem("Insert Document Title", { uiState.onInsertField("TITLE"); d() })
                        WsMenuItem("Insert Word Count", { uiState.onInsertField("WORDS"); d() })
                    }
                )
                if (on("w_ins_equation")) WsRibbonLargeBtn("Equation", icon = Icons.Outlined.Functions, onClick = { uiState.onOpenDialog("EQUATION") })
                if (on("w_ins_symbol")) WsRibbonLargeBtn("Symbol", icon = Icons.AutoMirrored.Outlined.TextSnippet, onClick = { uiState.onOpenDialog("SYMBOL") })
            }
        }
    }
}

@Composable
internal fun WsWriterDrawRibbonRow(
    uiState: DocsEditorUiState,
    expansion: WsRibbonGroupExpansionState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
    val drawKind = uiState.drawKind
    WsCollapsibleRibbonGroup("Select", expansion.isExpanded("TOOLS"), { expansion.toggle("TOOLS") }, Icons.Outlined.NearMe, p.themeAccent, true) {
        WsRibbonLargeBtn("Select", icon = Icons.Outlined.NearMe, active = drawKind == WsWriterDrawKind.SELECT, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.SELECT) })
        WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, active = drawKind == WsWriterDrawKind.ERASER, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.ERASER) })
    }
    WsCollapsibleRibbonGroup("Pens", expansion.isExpanded("PENS"), { expansion.toggle("PENS") }, Icons.Outlined.Palette, p.themeAccent, true) {
        WsRibbonLargeBtn("Pen", customIcon = { WsPenNibIcon(hexToColor(uiState.drawColorHex) ?: Color(0xFF185ABD)) }, active = drawKind == WsWriterDrawKind.PEN, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.PEN) })
        WsRibbonLargeBtn("Pencil", customIcon = { WsPenNibIcon(Color(0xFF475569)) }, active = drawKind == WsWriterDrawKind.PENCIL, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.PENCIL) })
        WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, active = drawKind == WsWriterDrawKind.HIGHLIGHTER, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.HIGHLIGHTER) })
    }
    WsCollapsibleRibbonGroup("Ink Style", expansion.isExpanded("INK"), { expansion.toggle("INK") }, Icons.Outlined.Straighten, p.themeAccent, false) {
        WsRibbonLargeBtn(
            "Ink Color", icon = Icons.Outlined.Palette, hasDropdown = true,
            expanded = openMenu == "inkcolor", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("inkcolor") },
            menuContent = { d ->
                WsColorPalettePopover(
                    title = "Ink Pen Color",
                    swatches = WsWriterInkColors.filter { it.hex.isNotEmpty() }.map { it.hex to it.color },
                    selectedHex = uiState.drawColorHex,
                    accent = p.themeAccent,
                    allowAutoClear = false
                ) { hex ->
                    uiState.onSelectDrawColor(hex)
                    uiState.onCommandExecuted()
                    d()
                }
            }
        )
        WsRibbonLargeBtn(
            "Thickness", icon = Icons.Outlined.Straighten, hasDropdown = true,
            expanded = openMenu == "inkw", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("inkw") },
            menuContent = { d ->
                listOf(0.8f to "0.5 pt (Fine)", 1.6f to "1 pt", 2.6f to "2 pt (Medium)", 3.8f to "3 pt", 5.5f to "5 pt (Bold)").forEach { (w, lbl) ->
                    WsMenuItem(lbl, { uiState.onSelectDrawWidth(w); d() }, selected = abs(uiState.drawWidthPt - w) < 0.2f)
                }
            }
        )
        WsRibbonLargeBtn("Clear\nInk", icon = Icons.Outlined.DeleteOutline, onClick = uiState.onClearInk)
    }
}

@Composable
internal fun WsWriterDesignRibbonRow(
    uiState: DocsEditorUiState,
    expansion: WsRibbonGroupExpansionState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
    WsCollapsibleRibbonGroup("Formatting", expansion.isExpanded("DOCFMT"), { expansion.toggle("DOCFMT") }, Icons.Outlined.Palette, p.themeAccent, true) {
        WsRibbonLargeBtn(
            "Themes", icon = Icons.Outlined.Palette, hasDropdown = true,
            expanded = openMenu == "themes", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("themes") },
            menuContent = { d ->
                WsWriterThemes.forEach { preset ->
                    WsMenuItem(preset.name, { uiState.onApplyTheme(preset); d() }, leading = { WsThemeGridIcon(preset.swatches, 18.dp) })
                }
            }
        )
        WsRibbonLargeBtn(
            "Style\nSets", icon = Icons.Outlined.FormatSize, hasDropdown = true,
            expanded = openMenu == "stylesets", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("stylesets") },
            menuContent = { d ->
                WsWriterStyleSets.forEach { ss ->
                    WsMenuItem(ss.name, { uiState.onApplyStyleSet(ss); d() })
                }
            }
        )
    }
    WsCollapsibleRibbonGroup("Background", expansion.isExpanded("PGBG"), { expansion.toggle("PGBG") }, Icons.Outlined.FormatColorFill, p.themeAccent, false) {
        WsRibbonLargeBtn("Watermark", icon = Icons.Outlined.GridOn, onClick = { uiState.onOpenDialog("WATERMARK") })
        WsRibbonLargeBtn(
            "Page\nColor", icon = Icons.Outlined.FormatColorFill, hasDropdown = true,
            expanded = openMenu == "pgcolor", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("pgcolor") },
            menuContent = { d ->
                WsPaperThemePopover(currentTheme = uiState.doc.pageSetup.paperTheme, accent = p.themeAccent) { pt ->
                    uiState.onSetPaperTheme(pt)
                    uiState.onCommandExecuted()
                    d()
                }
            }
        )
        WsRibbonLargeBtn("Page\nBorders", icon = Icons.Outlined.BorderAll, active = uiState.doc.pageSetup.showPageBorder, onClick = { uiState.onTogglePageBorder(); uiState.onCommandExecuted() })
    }
}

@Composable
internal fun WsWriterLayoutRibbonRow(
    uiState: DocsEditorUiState,
    expansion: WsRibbonGroupExpansionState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
    val setup = uiState.doc.pageSetup
    val on = remember(uiState.wordRibbonConfig) { { id: String -> uiState.wordRibbonConfig.isWordToolOn(id) } }
    // Derive active margin preset label dynamically from custom or preset setup values
    val currentMarginPreset = when {
        setup.customMarginLeftDp == 18f -> "Narrow"
        setup.customMarginLeftDp == 28f -> "Moderate"
        setup.customMarginLeftDp == 56f -> "Wide"
        setup.customMarginLeftDp != null -> "Custom"
        else -> setup.margin.label
    }
    val showSetup = on("w_lay_margins") || on("w_lay_orientation") || on("w_lay_size") || on("w_lay_columns") || on("w_lay_breaks") || on("w_lay_line_numbers")
    val showPara = on("w_lay_indent") || on("w_lay_spacing")
    val showArrange = on("w_lay_position") || on("w_lay_align")

    val sections = buildList {
        if (showSetup) add("SETUP")
        if (showPara) add("PARA_LAY")
        if (showArrange) add("ARRANGE")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "SETUP" -> WsCollapsibleRibbonGroup("Page Setup", expansion.isExpanded("SETUP"), { expansion.toggle("SETUP") }, Icons.Outlined.Margin, p.themeAccent, divAfter) {
                if (on("w_lay_margins")) {
                    WsRibbonLargeBtn(
                        "Margins", icon = Icons.Outlined.Margin, hasDropdown = true,
                        expanded = openMenu == "margins", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("margins") },
                        menuContent = { d ->
                            WsMarginsPopover(
                                currentPreset = currentMarginPreset,
                                accent = p.themeAccent,
                                onPickPreset = { m -> uiState.onApplyMarginPreset(m); uiState.onCommandExecuted(); d() },
                                onCustomClick = { uiState.onOpenDialog("PAGE_SETUP"); uiState.onCommandExecuted(); d() }
                            )
                        }
                    )
                }
                if (on("w_lay_orientation")) {
                    WsRibbonLargeBtn(
                        "Orientation", icon = Icons.Outlined.Description, hasDropdown = true,
                        expanded = openMenu == "orient", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("orient") },
                        menuContent = { d ->
                            WsOrientationPopover(isLandscape = setup.isLandscape, accent = p.themeAccent) { land ->
                                uiState.onSetOrientation(land)
                                uiState.onCommandExecuted()
                                d()
                            }
                        }
                    )
                }
                if (on("w_lay_size")) {
                    WsRibbonLargeBtn(
                        "Size", icon = Icons.Outlined.InsertPageBreak, hasDropdown = true,
                        expanded = openMenu == "size", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("size") },
                        menuContent = { d ->
                            WsPaperSizePopover(currentSize = setup.paperSize, accent = p.themeAccent) { sz ->
                                uiState.onSetPaperSize(sz)
                                uiState.onCommandExecuted()
                                d()
                            }
                        }
                    )
                }
                if (on("w_lay_columns")) {
                    WsRibbonLargeBtn(
                        "Columns", icon = Icons.Outlined.ViewColumn, hasDropdown = true,
                        expanded = openMenu == "cols", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("cols") },
                        menuContent = { d ->
                            WsColumnsDiagramPopover(currentCols = setup.columnCount, accent = p.themeAccent) { cols ->
                                uiState.onSetColumns(cols)
                                uiState.onCommandExecuted()
                                d()
                            }
                        }
                    )
                }
                if (on("w_lay_breaks")) WsRibbonLargeBtn("Breaks", icon = Icons.Outlined.InsertPageBreak, onClick = { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, ""); uiState.onCommandExecuted() })
                if (on("w_lay_line_numbers")) WsRibbonLargeBtn("Line\nNumbers", icon = Icons.AutoMirrored.Outlined.Rule, active = setup.showLineNumbers, onClick = { uiState.onToggleLineNumbers(); uiState.onCommandExecuted() })
                // Direct desktop-style Page Setup, Header/Footer, Border, and Watermark controls on the Layout tab
                WsRibbonLargeBtn("Page\nBorder", icon = Icons.Outlined.BorderAll, active = setup.showPageBorder, onClick = { uiState.onTogglePageBorder(); uiState.onCommandExecuted() })
                WsRibbonLargeBtn("Watermark", icon = Icons.Outlined.Palette, active = setup.watermarkText.isNotBlank(), onClick = { uiState.onOpenDialog("WATERMARK"); uiState.onCommandExecuted() })
                WsRibbonLargeBtn("Header &\nFooter", icon = Icons.Outlined.Description, active = setup.headerText.isNotBlank() || setup.footerText.isNotBlank() || setup.differentFirstPage, onClick = { uiState.onOpenDialog("HEADER_FOOTER"); uiState.onCommandExecuted() })
                WsRibbonLargeBtn("Page\nSetup", icon = Icons.Outlined.Tune, onClick = { uiState.onOpenDialog("PAGE_SETUP"); uiState.onCommandExecuted() })
            }
            "PARA_LAY" -> WsCollapsibleRibbonGroup("Spacing", expansion.isExpanded("PARA_LAY"), { expansion.toggle("PARA_LAY") }, Icons.Outlined.Tune, p.themeAccent, divAfter) {
                WsRibbonLargeBtn("Indent &\nSpacing", icon = Icons.Outlined.Tune, onClick = { uiState.onOpenDialog("PARAGRAPH_OPTIONS") })
            }
            "ARRANGE" -> WsCollapsibleRibbonGroup("Arrange", expansion.isExpanded("ARRANGE"), { expansion.toggle("ARRANGE") }, Icons.Outlined.GridOn, p.themeAccent, divAfter) {
                WsRibbonLargeBtn(
                    "Arrange", icon = Icons.Outlined.GridOn, hasDropdown = true,
                    expanded = openMenu == "arrange", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("arrange") },
                    menuContent = { d ->
                        WsMenuItem("Move Paragraph Up", { uiState.onMoveActiveBlock(-1); d() })
                        WsMenuItem("Move Paragraph Down", { uiState.onMoveActiveBlock(1); d() })
                        WsMenuItem("Duplicate Paragraph", { uiState.onDuplicateActiveBlock(); d() })
                        HorizontalDivider(color = p.divider)
                        WsMenuItem("Delete Paragraph", { uiState.onDeleteActiveBlock(); d() })
                    }
                )
            }
        }
    }
}

@Composable
internal fun WsWriterReferencesRibbonRow(
    uiState: DocsEditorUiState,
    expansion: WsRibbonGroupExpansionState
) {
    val p = LocalWsPalette.current
    WsCollapsibleRibbonGroup("Contents", expansion.isExpanded("TOC"), { expansion.toggle("TOC") }, Icons.AutoMirrored.Outlined.MenuBook, p.themeAccent, true) {
        WsRibbonLargeBtn("Table of\nContents", icon = Icons.AutoMirrored.Outlined.MenuBook, onClick = uiState.onInsertToc)
    }
    WsCollapsibleRibbonGroup("Citations", expansion.isExpanded("CITES"), { expansion.toggle("CITES") }, Icons.Outlined.HistoryEdu, p.themeAccent, false) {
        WsRibbonLargeBtn("Footnote", icon = Icons.Outlined.HistoryEdu, onClick = { uiState.onInsertBlock(DocBlockType.FOOTNOTE, "Footnote: Add source reference here.") })
        WsRibbonLargeBtn("Citation", icon = Icons.Outlined.Description, onClick = { uiState.onOpenDialog("CITATION") })
        WsRibbonLargeBtn("Divider", icon = Icons.Outlined.TableRows, onClick = { uiState.onInsertBlock(DocBlockType.DIVIDER, "") })
    }
}

@Composable
internal fun WsWriterReviewRibbonRow(
    uiState: DocsEditorUiState,
    expansion: WsRibbonGroupExpansionState
) {
    val p = LocalWsPalette.current
    val doc = uiState.doc
    val on = remember(uiState.wordRibbonConfig) { { id: String -> uiState.wordRibbonConfig.isWordToolOn(id) } }

    val showProof = on("w_rev_spelling") || on("w_rev_word_count") || on("w_rev_read_aloud")
    val showCmt = on("w_rev_comment_new")
    val showTrack = on("w_rev_track") || on("w_rev_restrict")

    val sections = buildList {
        if (showProof) add("PROOF")
        if (showCmt) add("CMT")
        if (showTrack) add("TRACK")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "PROOF" -> WsCollapsibleRibbonGroup("Proofing", expansion.isExpanded("PROOF"), { expansion.toggle("PROOF") }, Icons.Outlined.Spellcheck, p.themeAccent, divAfter) {
                if (on("w_rev_spelling")) WsRibbonLargeBtn("Editor", icon = Icons.Outlined.Spellcheck, onClick = { uiState.onOpenDialog("EDITOR") })
                if (on("w_rev_word_count")) WsRibbonLargeBtn("Word\nCount", icon = Icons.Outlined.FormatSize, onClick = { uiState.onOpenDialog("EDITOR") })
                if (on("w_rev_read_aloud")) WsRibbonLargeBtn("Read\nAloud", icon = Icons.Outlined.RecordVoiceOver, onClick = uiState.onReadAloud)
            }
            "CMT" -> WsCollapsibleRibbonGroup("Comments", expansion.isExpanded("CMT"), { expansion.toggle("CMT") }, Icons.AutoMirrored.Outlined.Comment, p.themeAccent, divAfter) {
                WsRibbonLargeBtn("New\nComment", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { uiState.onOpenDialog("ADD_COMMENT") })
                WsRibbonLargeBtn("Comments\n(${doc.comments.size})", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { uiState.onOpenDialog("VIEW_COMMENTS") })
            }
            "TRACK" -> WsCollapsibleRibbonGroup("Tracking", expansion.isExpanded("TRACK"), { expansion.toggle("TRACK") }, Icons.Outlined.TrackChanges, p.themeAccent, divAfter) {
                if (on("w_rev_track")) {
                    WsRibbonLargeBtn("Track\nChanges", icon = Icons.Outlined.TrackChanges, active = doc.trackChangesEnabled, onClick = uiState.onToggleTrackChanges)
                    WsRibbonLargeBtn("Revisions\n(${doc.revisions.size})", icon = Icons.Outlined.HistoryEdu, onClick = { uiState.onOpenDialog("REVISIONS") })
                }
                if (on("w_rev_restrict")) WsRibbonLargeBtn("Restrict\nEditing", icon = Icons.Outlined.Lock, active = doc.isReadOnly, onClick = uiState.onToggleReadOnly)
            }
        }
    }
}

@Composable
internal fun WsWriterViewRibbonRow(
    uiState: DocsEditorUiState,
    expansion: WsRibbonGroupExpansionState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
    val viewMode = uiState.viewMode
    val on = remember(uiState.wordRibbonConfig) { { id: String -> uiState.wordRibbonConfig.isWordToolOn(id) } }

    val showViews = on("w_view_print") || on("w_view_read") || on("w_view_outline") || on("w_view_draft")
    val showShow = on("w_view_ruler") || on("w_view_nav_pane")
    val showZoom = on("w_view_zoom")

    val sections = buildList {
        if (showViews) add("VIEWS")
        if (showShow) add("SHOW")
        if (showZoom) add("ZOOM")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "VIEWS" -> WsCollapsibleRibbonGroup("Views", expansion.isExpanded("VIEWS"), { expansion.toggle("VIEWS") }, Icons.Outlined.Description, p.themeAccent, divAfter) {
                if (on("w_view_print")) WsRibbonLargeBtn("Print\nLayout", icon = Icons.Outlined.Description, active = viewMode == WsWriterViewMode.PRINT_LAYOUT, onClick = { uiState.onSetViewMode(WsWriterViewMode.PRINT_LAYOUT) })
                if (on("w_view_outline")) WsRibbonLargeBtn("Page\nBreak", icon = Icons.Outlined.InsertPageBreak, active = viewMode == WsWriterViewMode.PAGE_BREAK, onClick = { uiState.onSetViewMode(WsWriterViewMode.PAGE_BREAK) })
                if (on("w_view_read")) WsRibbonLargeBtn("Read\nMode", icon = Icons.AutoMirrored.Outlined.MenuBook, active = viewMode == WsWriterViewMode.READ_MODE, onClick = { uiState.onSetViewMode(WsWriterViewMode.READ_MODE) })
                if (on("w_view_draft")) WsRibbonLargeBtn("Web\nLayout", icon = Icons.Outlined.Web, active = viewMode == WsWriterViewMode.WEB_LAYOUT, onClick = { uiState.onSetViewMode(WsWriterViewMode.WEB_LAYOUT) })
            }
            "SHOW" -> WsCollapsibleRibbonGroup("Show", expansion.isExpanded("SHOW"), { expansion.toggle("SHOW") }, Icons.Outlined.Visibility, p.themeAccent, divAfter) {
                if (on("w_view_ruler")) WsRibbonLargeBtn("Ruler", icon = Icons.Outlined.Straighten, active = uiState.showRuler, onClick = uiState.onToggleRuler)
                WsRibbonLargeBtn("Marks ¶", icon = Icons.Outlined.Visibility, active = uiState.showFormattingMarks, onClick = uiState.onToggleFormattingMarks)
                if (on("w_view_nav_pane")) WsRibbonLargeBtn("Nav\nPane", icon = Icons.Outlined.Search, onClick = { uiState.onOpenDialog("NAV_PANE") })
            }
            "ZOOM" -> WsCollapsibleRibbonGroup("Zoom", expansion.isExpanded("ZOOM"), { expansion.toggle("ZOOM") }, Icons.Outlined.ZoomIn, p.themeAccent, divAfter) {
                WsRibbonLargeBtn(
                    "Zoom", icon = Icons.Outlined.ZoomIn, hasDropdown = true,
                    expanded = openMenu == "zoom", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("zoom") },
                    menuContent = { d ->
                        WsZoomPresetsPopover(
                            presets = listOf(100 to "100% (Fit)", 75 to "75%", 125 to "125%", 150 to "150%"),
                            accent = p.themeAccent
                        ) { z ->
                            uiState.onSetZoom(z)
                            uiState.onCommandExecuted()
                            d()
                        }
                    }
                )
                WsRibbonLargeBtn("All\nCommands", icon = Icons.AutoMirrored.Outlined.MenuBook, onClick = { uiState.onOpenMasterCommands(); uiState.onCommandExecuted() })
            }
        }
    }
}
