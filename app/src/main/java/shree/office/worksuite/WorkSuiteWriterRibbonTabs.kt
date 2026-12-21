package shree.office.worksuite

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
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
    val st = uiState.activeBlock.style
    WsRibbonLargeBtn(
        "Pages", icon = Icons.AutoMirrored.Outlined.NoteAdd, hasDropdown = true,
        expanded = openMenu == "pages", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("pages") },
        menuContent = { d ->
            WsMenuItem("Cover Page", { uiState.onInsertBlock(DocBlockType.TITLE, "DOCUMENT TITLE\nSubtitle • Author • Date"); d() })
            WsMenuItem("Blank Page", { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, ""); uiState.onInsertBlock(DocBlockType.PARAGRAPH, ""); d() })
            WsMenuItem("Page Break", { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, ""); d() })
        }
    )
    WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = { uiState.onOpenDialog("INSERT_TABLE") })
    WsRibbonDivider()
    WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = uiState.onPickPicture)
    WsRibbonLargeBtn(
        "Shapes", icon = Icons.Outlined.Category, hasDropdown = true,
        expanded = openMenu == "shapes", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("shapes") },
        menuContent = { d ->
            WsShapesGridPopover(
                shapes = listOf("Notice Box", "Warning Callout", "Key Takeaway", "Approval Stamp", "Action Item"),
                accent = p.writerBlue
            ) { sh ->
                uiState.onInsertShapeBadge(sh)
                uiState.onCommandExecuted()
                d()
            }
        }
    )
    WsRibbonLargeBtn(
        "Icons", icon = Icons.Outlined.GridOn, hasDropdown = true,
        expanded = openMenu == "icons", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("icons") },
        menuContent = { d ->
            WsSymbolGridPopover(
                title = "Document Icons",
                items = listOf("✓" to "Verified", "★" to "Priority", "⚑" to "Milestone", "⚠" to "Caution", "✉" to "Contact", "☎" to "Phone", "📍" to "Place", "📅" to "Date"),
                accent = p.writerBlue
            ) { sym ->
                uiState.onInsertField(sym)
                uiState.onCommandExecuted()
                d()
            }
        }
    )
    WsRibbonDivider()
    WsRibbonLargeBtn("Link", icon = Icons.Outlined.Link, onClick = { uiState.onOpenDialog("HYPERLINK") })
    WsRibbonLargeBtn("Comment", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { uiState.onOpenDialog("ADD_COMMENT") })
    WsRibbonLargeBtn("Header &\nFooter", icon = Icons.Outlined.TableRows, onClick = { uiState.onOpenDialog("HEADER_FOOTER") })
    WsRibbonDivider()
    WsRibbonLargeBtn(
        "Text", icon = Icons.Outlined.TextFields, hasDropdown = true,
        expanded = openMenu == "text", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("text") },
        menuContent = { d ->
            WsMenuItem("Text Box / Callout", { uiState.onInsertBlock(DocBlockType.TEXT_BOX, "Note: Add highlight text here."); d() })
            WsMenuItem("Styled Banner...", { uiState.onOpenDialog("WORDART"); d() })
            WsMenuItem("Drop Cap (Toggle)", { uiState.onUpdateBlockStyle { copy(dropCap = !dropCap) }; d() }, selected = st.dropCap)
            WsMenuItem("Signature Line", { uiState.onInsertBlock(DocBlockType.SIGNATURE, "Yours faithfully,\n\n______________________\nName & Designation"); d() })
            HorizontalDivider(color = p.divider)
            WsMenuItem("Insert Date", { uiState.onInsertField("DATE"); d() })
            WsMenuItem("Insert Date (Long)", { uiState.onInsertField("DATE_LONG"); d() })
            WsMenuItem("Insert Time", { uiState.onInsertField("TIME"); d() })
            WsMenuItem("Insert Document Title", { uiState.onInsertField("TITLE"); d() })
            WsMenuItem("Insert Word Count", { uiState.onInsertField("WORDS"); d() })
        }
    )
    WsRibbonLargeBtn("Equation", icon = Icons.Outlined.Functions, onClick = { uiState.onOpenDialog("EQUATION") })
    WsRibbonLargeBtn("Symbol", icon = Icons.AutoMirrored.Outlined.TextSnippet, onClick = { uiState.onOpenDialog("SYMBOL") })
}

@Composable
internal fun WsWriterDrawRibbonRow(
    uiState: DocsEditorUiState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val drawKind = uiState.drawKind
    WsRibbonLargeBtn("Select", icon = Icons.Outlined.NearMe, active = drawKind == WsWriterDrawKind.SELECT, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.SELECT) })
    WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, active = drawKind == WsWriterDrawKind.ERASER, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.ERASER) })
    WsRibbonDivider()
    WsRibbonLargeBtn("Pen", customIcon = { WsPenNibIcon(hexToColor(uiState.drawColorHex) ?: Color(0xFF185ABD)) }, active = drawKind == WsWriterDrawKind.PEN, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.PEN) })
    WsRibbonLargeBtn("Pencil", customIcon = { WsPenNibIcon(Color(0xFF475569)) }, active = drawKind == WsWriterDrawKind.PENCIL, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.PENCIL) })
    WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, active = drawKind == WsWriterDrawKind.HIGHLIGHTER, onClick = { uiState.onSelectDrawKind(WsWriterDrawKind.HIGHLIGHTER) })
    WsRibbonDivider()
    WsRibbonLargeBtn(
        "Ink Color", icon = Icons.Outlined.Palette, hasDropdown = true,
        expanded = openMenu == "inkcolor", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("inkcolor") },
        menuContent = { d ->
            WsColorPalettePopover(
                title = "Ink Pen Color",
                swatches = WsWriterInkColors.filter { it.hex.isNotEmpty() }.map { it.hex to it.color },
                selectedHex = uiState.drawColorHex,
                accent = LocalWsPalette.current.writerBlue,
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

@Composable
internal fun WsWriterDesignRibbonRow(
    uiState: DocsEditorUiState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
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
    WsRibbonDivider()
    WsRibbonLargeBtn("Watermark", icon = Icons.Outlined.GridOn, onClick = { uiState.onOpenDialog("WATERMARK") })
    WsRibbonLargeBtn(
        "Page\nColor", icon = Icons.Outlined.FormatColorFill, hasDropdown = true,
        expanded = openMenu == "pgcolor", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("pgcolor") },
        menuContent = { d ->
            WsPaperThemePopover(currentTheme = uiState.doc.pageSetup.paperTheme, accent = p.writerBlue) { pt ->
                uiState.onSetPaperTheme(pt)
                uiState.onCommandExecuted()
                d()
            }
        }
    )
    WsRibbonLargeBtn("Page\nBorders", icon = Icons.Outlined.BorderAll, active = uiState.doc.pageSetup.showPageBorder, onClick = { uiState.onTogglePageBorder(); uiState.onCommandExecuted() })
}

@Composable
internal fun WsWriterLayoutRibbonRow(
    uiState: DocsEditorUiState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val p = LocalWsPalette.current
    val setup = uiState.doc.pageSetup
    // Derive active margin preset label dynamically from custom or preset setup values
    val currentMarginPreset = when {
        setup.customMarginLeftDp == 18f -> "Narrow"
        setup.customMarginLeftDp == 28f -> "Moderate"
        setup.customMarginLeftDp == 56f -> "Wide"
        setup.customMarginLeftDp != null -> "Custom"
        else -> setup.margin.label
    }
    WsRibbonLargeBtn(
        "Margins", icon = Icons.Outlined.Margin, hasDropdown = true,
        expanded = openMenu == "margins", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("margins") },
        menuContent = { d ->
            WsMarginsPopover(
                currentPreset = currentMarginPreset,
                accent = p.writerBlue,
                onPickPreset = { m -> uiState.onApplyMarginPreset(m); uiState.onCommandExecuted(); d() },
                onCustomClick = { uiState.onOpenDialog("PAGE_SETUP"); uiState.onCommandExecuted(); d() }
            )
        }
    )
    WsRibbonLargeBtn(
        "Orientation", icon = Icons.Outlined.Description, hasDropdown = true,
        expanded = openMenu == "orient", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("orient") },
        menuContent = { d ->
            WsOrientationPopover(isLandscape = setup.isLandscape, accent = p.writerBlue) { land ->
                uiState.onSetOrientation(land)
                uiState.onCommandExecuted()
                d()
            }
        }
    )
    WsRibbonLargeBtn(
        "Size", icon = Icons.Outlined.InsertPageBreak, hasDropdown = true,
        expanded = openMenu == "size", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("size") },
        menuContent = { d ->
            WsPaperSizePopover(currentSize = setup.paperSize, accent = p.writerBlue) { sz ->
                uiState.onSetPaperSize(sz)
                uiState.onCommandExecuted()
                d()
            }
        }
    )
    WsRibbonLargeBtn(
        "Columns", icon = Icons.Outlined.ViewColumn, hasDropdown = true,
        expanded = openMenu == "cols", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("cols") },
        menuContent = { d ->
            WsColumnsDiagramPopover(currentCols = setup.columnCount, accent = p.writerBlue) { cols ->
                uiState.onSetColumns(cols)
                uiState.onCommandExecuted()
                d()
            }
        }
    )
    WsRibbonLargeBtn("Breaks", icon = Icons.Outlined.InsertPageBreak, onClick = { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, ""); uiState.onCommandExecuted() })
    WsRibbonLargeBtn("Line\nNumbers", icon = Icons.AutoMirrored.Outlined.Rule, active = setup.showLineNumbers, onClick = { uiState.onToggleLineNumbers(); uiState.onCommandExecuted() })
    WsRibbonDivider()
    WsRibbonLargeBtn("Indent &\nSpacing", icon = Icons.Outlined.Tune, onClick = { uiState.onOpenDialog("PARAGRAPH_OPTIONS") })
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

@Composable
internal fun WsWriterReferencesRibbonRow(uiState: DocsEditorUiState) {
    WsRibbonLargeBtn("Table of\nContents", icon = Icons.AutoMirrored.Outlined.MenuBook, onClick = uiState.onInsertToc)
    WsRibbonDivider()
    WsRibbonLargeBtn("Footnote", icon = Icons.Outlined.HistoryEdu, onClick = { uiState.onInsertBlock(DocBlockType.FOOTNOTE, "Footnote: Add source reference here.") })
    WsRibbonLargeBtn("Citation", icon = Icons.Outlined.Description, onClick = { uiState.onOpenDialog("CITATION") })
    WsRibbonLargeBtn("Divider", icon = Icons.Outlined.TableRows, onClick = { uiState.onInsertBlock(DocBlockType.DIVIDER, "") })
}

@Composable
internal fun WsWriterReviewRibbonRow(uiState: DocsEditorUiState) {
    val doc = uiState.doc
    WsRibbonLargeBtn("Editor", icon = Icons.Outlined.Spellcheck, onClick = { uiState.onOpenDialog("EDITOR") })
    WsRibbonLargeBtn("Word\nCount", icon = Icons.Outlined.FormatSize, onClick = { uiState.onOpenDialog("EDITOR") })
    WsRibbonLargeBtn("Read\nAloud", icon = Icons.Outlined.RecordVoiceOver, onClick = uiState.onReadAloud)
    WsRibbonDivider()
    WsRibbonLargeBtn("New\nComment", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { uiState.onOpenDialog("ADD_COMMENT") })
    WsRibbonLargeBtn("Comments\n(${doc.comments.size})", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { uiState.onOpenDialog("VIEW_COMMENTS") })
    WsRibbonDivider()
    WsRibbonLargeBtn("Track\nChanges", icon = Icons.Outlined.TrackChanges, active = doc.trackChangesEnabled, onClick = uiState.onToggleTrackChanges)
    WsRibbonLargeBtn("Revisions\n(${doc.revisions.size})", icon = Icons.Outlined.HistoryEdu, onClick = { uiState.onOpenDialog("REVISIONS") })
    WsRibbonLargeBtn("Restrict\nEditing", icon = Icons.Outlined.Lock, active = doc.isReadOnly, onClick = uiState.onToggleReadOnly)
}

@Composable
internal fun WsWriterViewRibbonRow(
    uiState: DocsEditorUiState,
    openMenu: String?,
    onSetOpenMenu: (String?) -> Unit
) {
    val viewMode = uiState.viewMode
    WsRibbonLargeBtn("Print\nLayout", icon = Icons.Outlined.Description, active = viewMode == WsWriterViewMode.PRINT_LAYOUT, onClick = { uiState.onSetViewMode(WsWriterViewMode.PRINT_LAYOUT) })
    WsRibbonLargeBtn("Page\nBreak", icon = Icons.Outlined.InsertPageBreak, active = viewMode == WsWriterViewMode.PAGE_BREAK, onClick = { uiState.onSetViewMode(WsWriterViewMode.PAGE_BREAK) })
    WsRibbonLargeBtn("Read\nMode", icon = Icons.AutoMirrored.Outlined.MenuBook, active = viewMode == WsWriterViewMode.READ_MODE, onClick = { uiState.onSetViewMode(WsWriterViewMode.READ_MODE) })
    WsRibbonLargeBtn("Web\nLayout", icon = Icons.Outlined.Web, active = viewMode == WsWriterViewMode.WEB_LAYOUT, onClick = { uiState.onSetViewMode(WsWriterViewMode.WEB_LAYOUT) })
    WsRibbonDivider()
    WsRibbonLargeBtn("Ruler", icon = Icons.Outlined.Straighten, active = uiState.showRuler, onClick = uiState.onToggleRuler)
    WsRibbonLargeBtn("Marks ¶", icon = Icons.Outlined.Visibility, active = uiState.showFormattingMarks, onClick = uiState.onToggleFormattingMarks)
    WsRibbonLargeBtn("Nav\nPane", icon = Icons.Outlined.Search, onClick = { uiState.onOpenDialog("NAV_PANE") })
    WsRibbonDivider()
    WsRibbonLargeBtn(
        "Zoom", icon = Icons.Outlined.ZoomIn, hasDropdown = true,
        expanded = openMenu == "zoom", onDismiss = { onSetOpenMenu(null) }, onClick = { onSetOpenMenu("zoom") },
        menuContent = { d ->
            WsZoomPresetsPopover(
                presets = listOf(100 to "100% (Fit)", 75 to "75%", 125 to "125%", 150 to "150%"),
                accent = LocalWsPalette.current.writerBlue
            ) { z ->
                uiState.onSetZoom(z)
                uiState.onCommandExecuted()
                d()
            }
        }
    )
    WsRibbonLargeBtn("All\nCommands", icon = Icons.AutoMirrored.Outlined.MenuBook, onClick = { uiState.onOpenMasterCommands(); uiState.onCommandExecuted() })
}
