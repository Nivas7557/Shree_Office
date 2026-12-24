package shree.office.officesuite

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.ViewQuilt
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderAll
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatLineSpacing
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PivotTableChart
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.ui.graphics.Color
import shree.office.model.DocBlockType
import shree.office.model.HorizontalAlign
import shree.office.model.PaperTheme
import shree.office.model.TextFormatStyle
import kotlin.math.abs

// Complete 3-to-4-level Nested Master Command Catalogs for Document & Spreadsheet Editors (zero third-party brands)
fun buildWriterMasterCommands(
    uiState: DocsEditorUiState,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onPrintPreview: () -> Unit,
    onOpenSaveAs: () -> Unit,
    onCommitCellToast: (String) -> Unit
): List<WsCommandNode> {
    val doc = uiState.doc
    val blk = uiState.activeBlock
    // Reflect inline span formatting at the current cursor/selection inside command palette active states
    val st = resolveEffectiveStyleForSelection(blk, uiState.activeSelection.min, uiState.activeSelection.max)
    return listOf(
        // FILE
        WsCommandNode("w_print", "File", "Output", "Print Preview & Page Setup...", "Live PDF preview, margins, scaling, N-up", Icons.Outlined.Print, onExecute = onPrintPreview),
        WsCommandNode("w_save", "File", "Storage", "Save Document", icon = Icons.Outlined.Save, onExecute = onSave),
        WsCommandNode("w_saveas", "File", "Storage", "Save As / Rename...", icon = Icons.Outlined.Description, onExecute = onOpenSaveAs),
        WsCommandNode("w_share", "File", "Share", "Export PDF & Share", icon = Icons.Outlined.PictureAsPdf, onExecute = onShare),

        // HOME -> CLIPBOARD, FONT, PARAGRAPH, STYLES, EDITING, VOICE
        WsCommandNode("w_paste", "Home", "Clipboard", "Paste Options", icon = Icons.Outlined.ContentPaste, subOptions = listOf(
            WsSubCommandOption("Paste") { uiState.onClipboard("PASTE") },
            WsSubCommandOption("Plain Text") { uiState.onClipboard("PASTE_PLAIN") },
            WsSubCommandOption("Duplicate") { uiState.onDuplicateActiveBlock() }
        )),
        WsCommandNode("w_cutcopy", "Home", "Clipboard", "Cut / Copy / Format Painter", icon = Icons.Outlined.ContentCopy, subOptions = listOf(
            WsSubCommandOption("Cut") { uiState.onClipboard("CUT") },
            WsSubCommandOption("Copy") { uiState.onClipboard("COPY") },
            WsSubCommandOption("Format Painter", uiState.hasFormatPainter) { uiState.onClipboard("FORMAT_PAINTER") }
        )),
        WsCommandNode("w_fontface", "Home", "Font", "Font Family & Clear Format", icon = Icons.Outlined.TextFields, subOptions = listOf(
            WsSubCommandOption("Sans", st.fontFamily.equals("Calibri", true)) { uiState.onUpdateBlockStyle { copy(fontFamily = "Calibri") } },
            WsSubCommandOption("Georgia", st.fontFamily.equals("Georgia", true)) { uiState.onUpdateBlockStyle { copy(fontFamily = "Georgia") } },
            WsSubCommandOption("Classic Serif", st.fontFamily.equals("Times New Roman", true)) { uiState.onUpdateBlockStyle { copy(fontFamily = "Times New Roman") } },
            WsSubCommandOption("Mono", st.fontFamily.equals("Courier New", true)) { uiState.onUpdateBlockStyle { copy(fontFamily = "Courier New") } },
            WsSubCommandOption("Clear Format") { uiState.onClearFormatting() }
        )),
        WsCommandNode("w_fontsize", "Home", "Font", "Font Size (pt)", icon = Icons.Outlined.FormatSize, subOptions = listOf(
            WsSubCommandOption("10pt", st.fontSizeSp.toInt() == 10) { uiState.onUpdateBlockStyle { copy(fontSizeSp = 10f) } },
            WsSubCommandOption("11pt", st.fontSizeSp.toInt() == 11) { uiState.onUpdateBlockStyle { copy(fontSizeSp = 11f) } },
            WsSubCommandOption("12pt", st.fontSizeSp.toInt() == 12) { uiState.onUpdateBlockStyle { copy(fontSizeSp = 12f) } },
            WsSubCommandOption("14pt", st.fontSizeSp.toInt() == 14) { uiState.onUpdateBlockStyle { copy(fontSizeSp = 14f) } },
            WsSubCommandOption("18pt", st.fontSizeSp.toInt() == 18) { uiState.onUpdateBlockStyle { copy(fontSizeSp = 18f) } },
            WsSubCommandOption("24pt", st.fontSizeSp.toInt() == 24) { uiState.onUpdateBlockStyle { copy(fontSizeSp = 24f) } }
        )),
        WsCommandNode("w_fontstyle", "Home", "Font", "Emphasis & Script", icon = Icons.Outlined.FormatBold, subOptions = listOf(
            WsSubCommandOption("Bold", st.bold) { uiState.onUpdateBlockStyle { copy(bold = !bold) } },
            WsSubCommandOption("Italic", st.italic) { uiState.onUpdateBlockStyle { copy(italic = !italic) } },
            WsSubCommandOption("Underline", st.underline) { uiState.onUpdateBlockStyle { copy(underline = !underline) } },
            WsSubCommandOption("Strike", st.strikethrough) { uiState.onUpdateBlockStyle { copy(strikethrough = !strikethrough) } },
            WsSubCommandOption("Sub", st.subscript) { uiState.onUpdateBlockStyle { copy(subscript = !subscript, superscript = false) } },
            WsSubCommandOption("Super", st.superscript) { uiState.onUpdateBlockStyle { copy(superscript = !superscript, subscript = false) } }
        )),
        WsCommandNode("w_case", "Home", "Font", "Change Case", icon = Icons.Outlined.AutoFixHigh, subOptions = WsChangeCaseMode.entries.map { cm ->
            WsSubCommandOption(cm.label) { uiState.onChangeCase(cm) }
        }),
        WsCommandNode("w_lists", "Home", "Paragraph", "Lists & Indentation", icon = Icons.AutoMirrored.Outlined.FormatListBulleted, subOptions = listOf(
            WsSubCommandOption("Bullets", blk.type == DocBlockType.BULLET) { uiState.onApplyBlockType(if (blk.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET) },
            WsSubCommandOption("Numbered", blk.type == DocBlockType.NUMBERED) { uiState.onApplyBlockType(if (blk.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED) },
            WsSubCommandOption("Checklist", blk.type == DocBlockType.CHECKLIST) { uiState.onApplyBlockType(if (blk.type == DocBlockType.CHECKLIST) DocBlockType.PARAGRAPH else DocBlockType.CHECKLIST) },
            WsSubCommandOption("Indent +") { uiState.onUpdateBlockStyle { copy(indentLevel = (indentLevel + 1).coerceAtMost(6)) } },
            WsSubCommandOption("Outdent −") { uiState.onUpdateBlockStyle { copy(indentLevel = (indentLevel - 1).coerceAtLeast(0)) } }
        )),
        WsCommandNode("w_align", "Home", "Paragraph", "Alignment", icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, subOptions = listOf(
            WsSubCommandOption("Left", st.align == HorizontalAlign.LEFT) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.LEFT) } },
            WsSubCommandOption("Center", st.align == HorizontalAlign.CENTER) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.CENTER) } },
            WsSubCommandOption("Right", st.align == HorizontalAlign.RIGHT) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.RIGHT) } },
            WsSubCommandOption("Justify", st.align == HorizontalAlign.JUSTIFY) { uiState.onUpdateBlockStyle { copy(align = HorizontalAlign.JUSTIFY) } }
        )),
        WsCommandNode("w_spacing", "Home", "Paragraph", "Line Spacing & Options", icon = Icons.Outlined.FormatLineSpacing, subOptions = listOf(
            WsSubCommandOption("1.0×", abs(st.lineSpacing - 1.0f) < 0.05f) { uiState.onUpdateBlockStyle { copy(lineSpacing = 1.0f) } },
            WsSubCommandOption("1.15×", abs(st.lineSpacing - 1.15f) < 0.05f) { uiState.onUpdateBlockStyle { copy(lineSpacing = 1.15f) } },
            WsSubCommandOption("1.5×", abs(st.lineSpacing - 1.5f) < 0.05f) { uiState.onUpdateBlockStyle { copy(lineSpacing = 1.5f) } },
            WsSubCommandOption("2.0×", abs(st.lineSpacing - 2.0f) < 0.05f) { uiState.onUpdateBlockStyle { copy(lineSpacing = 2.0f) } },
            WsSubCommandOption("Dialog...") { uiState.onOpenDialog("PARAGRAPH_OPTIONS") }
        )),
        WsCommandNode("w_marks", "Home", "Paragraph", "Formatting Marks (¶) & Sort", icon = Icons.Outlined.Visibility, isActive = uiState.showFormattingMarks, subOptions = listOf(
            WsSubCommandOption("Toggle ¶", uiState.showFormattingMarks) { uiState.onToggleFormattingMarks() },
            WsSubCommandOption("Sort A→Z") { uiState.onSortParagraphs(true) },
            WsSubCommandOption("Sort Z→A") { uiState.onSortParagraphs(false) }
        )),
        WsCommandNode("w_paratools", "Home", "Paragraph", "Cleanup & Paragraph Tools", icon = Icons.Outlined.Tune, subOptions = listOf(
            WsSubCommandOption("Split Lines") { uiState.onParagraphTool(WsParagraphToolAction.SPLIT_LINES) },
            WsSubCommandOption("Join Lines") { uiState.onParagraphTool(WsParagraphToolAction.JOIN_LINES) },
            WsSubCommandOption("Del Blanks") { uiState.onParagraphTool(WsParagraphToolAction.DELETE_BLANKS_DOC) },
            WsSubCommandOption("Trim Spaces") { uiState.onParagraphTool(WsParagraphToolAction.REMOVE_EXTRA_SPACES_DOC) }
        )),
        WsCommandNode("w_styles", "Home", "Styles", "Paragraph Styles Gallery", icon = Icons.Outlined.FormatItalic, subOptions = listOf(
            WsSubCommandOption("Normal", blk.type == DocBlockType.PARAGRAPH) { uiState.onApplyBlockType(DocBlockType.PARAGRAPH) },
            WsSubCommandOption("Title", blk.type == DocBlockType.TITLE) { uiState.onApplyBlockType(DocBlockType.TITLE) },
            WsSubCommandOption("H1", blk.type == DocBlockType.HEADING_1) { uiState.onApplyBlockType(DocBlockType.HEADING_1) },
            WsSubCommandOption("H2", blk.type == DocBlockType.HEADING_2) { uiState.onApplyBlockType(DocBlockType.HEADING_2) },
            WsSubCommandOption("Quote", blk.type == DocBlockType.QUOTE) { uiState.onApplyBlockType(DocBlockType.QUOTE) },
            WsSubCommandOption("Code", blk.type == DocBlockType.CODE_BLOCK) { uiState.onApplyBlockType(DocBlockType.CODE_BLOCK) }
        )),
        WsCommandNode("w_find", "Home", "Editing", "Find, Replace & Navigate", icon = Icons.Outlined.Search, subOptions = listOf(
            WsSubCommandOption("Find...") { uiState.onOpenDialog("FIND") },
            WsSubCommandOption("Replace...") { uiState.onOpenDialog("REPLACE") },
            WsSubCommandOption("Go To...") { uiState.onOpenDialog("GOTO") },
            WsSubCommandOption("Outline") { uiState.onOpenDialog("NAV_PANE") }
        )),
        WsCommandNode("w_voice", "Home", "Voice", "Voice Dictation", icon = Icons.Outlined.Mic, onExecute = uiState.onStartVoiceDictation),

        // INSERT
        WsCommandNode("w_pages", "Insert", "Pages", "Cover Page, Blank Page & Break", icon = Icons.Outlined.InsertPageBreak, subOptions = listOf(
            WsSubCommandOption("Cover") { uiState.onInsertBlock(DocBlockType.TITLE, "DOCUMENT TITLE\nSubtitle • Author • Date") },
            WsSubCommandOption("Blank") { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, ""); uiState.onInsertBlock(DocBlockType.PARAGRAPH, "") },
            WsSubCommandOption("Break") { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, "") }
        )),
        WsCommandNode("w_table", "Insert", "Tables", "Insert Table Grid...", icon = Icons.Outlined.TableChart) { uiState.onOpenDialog("INSERT_TABLE") },
        WsCommandNode("w_pic", "Insert", "Illustrations", "Pictures & Callout Shapes", icon = Icons.Outlined.Image, subOptions = listOf(
            WsSubCommandOption("Photo Picker") { uiState.onPickPicture() },
            WsSubCommandOption("Notice Box") { uiState.onInsertShapeBadge("Notice Box") },
            WsSubCommandOption("Approval") { uiState.onInsertShapeBadge("Approval Stamp") }
        )),
        WsCommandNode("w_link", "Insert", "Links", "Hyperlink...", icon = Icons.Outlined.Link) { uiState.onOpenDialog("HYPERLINK") },
        WsCommandNode("w_hdr", "Insert", "Header & Footer", "Header, Footer & Page Numbers...", icon = Icons.Outlined.Description) { uiState.onOpenDialog("HEADER_FOOTER") },
        WsCommandNode("w_text", "Insert", "Text", "Text Box, Banner & Fields", icon = Icons.AutoMirrored.Outlined.TextSnippet, subOptions = listOf(
            WsSubCommandOption("Text Box") { uiState.onInsertBlock(DocBlockType.TEXT_BOX, "Note: Add highlight text here.") },
            WsSubCommandOption("Banner...") { uiState.onOpenDialog("WORDART") },
            WsSubCommandOption("Date") { uiState.onInsertField("DATE") },
            WsSubCommandOption("Signature") { uiState.onInsertBlock(DocBlockType.SIGNATURE, "Yours faithfully,\n\n______________________") }
        )),
        WsCommandNode("w_eqsym", "Insert", "Symbols", "Equations & Symbols", icon = Icons.Outlined.Functions, subOptions = listOf(
            WsSubCommandOption("Equation...") { uiState.onOpenDialog("EQUATION") },
            WsSubCommandOption("Symbol...") { uiState.onOpenDialog("SYMBOL") }
        )),

        // DRAW
        WsCommandNode("w_drawtools", "Draw", "Drawing Tools", "Ink Tool Mode", icon = Icons.Outlined.Brush, subOptions = listOf(
            WsSubCommandOption("Select", uiState.drawKind == WsWriterDrawKind.SELECT) { uiState.onSelectDrawKind(WsWriterDrawKind.SELECT) },
            WsSubCommandOption("Pen", uiState.drawKind == WsWriterDrawKind.PEN) { uiState.onSelectDrawKind(WsWriterDrawKind.PEN) },
            WsSubCommandOption("Pencil", uiState.drawKind == WsWriterDrawKind.PENCIL) { uiState.onSelectDrawKind(WsWriterDrawKind.PENCIL) },
            WsSubCommandOption("Highlight", uiState.drawKind == WsWriterDrawKind.HIGHLIGHTER) { uiState.onSelectDrawKind(WsWriterDrawKind.HIGHLIGHTER) },
            WsSubCommandOption("Eraser", uiState.drawKind == WsWriterDrawKind.ERASER) { uiState.onSelectDrawKind(WsWriterDrawKind.ERASER) },
            WsSubCommandOption("Clear Ink") { uiState.onClearInk(); onCommitCellToast("Ink cleared") }
        )),

        // DESIGN
        WsCommandNode("w_themes", "Design", "Document Formatting", "Document Themes", icon = Icons.Outlined.Palette, subOptions = WsWriterThemes.map { t ->
            WsSubCommandOption(t.name) { uiState.onApplyTheme(t) }
        }),
        WsCommandNode("w_stylesets", "Design", "Document Formatting", "Typography Style Sets", icon = Icons.Outlined.FormatSize, subOptions = WsWriterStyleSets.take(4).map { ss ->
            WsSubCommandOption(ss.name) { uiState.onApplyStyleSet(ss) }
        }),
        WsCommandNode("w_pgbg", "Design", "Page Background", "Watermark, Color & Borders", icon = Icons.Outlined.BorderAll, subOptions = listOf(
            WsSubCommandOption("Watermark...") { uiState.onOpenDialog("WATERMARK") },
            WsSubCommandOption("Crisp Paper", doc.pageSetup.paperTheme == PaperTheme.CRISP) { uiState.onSetPaperTheme(PaperTheme.CRISP) },
            WsSubCommandOption("Sepia", doc.pageSetup.paperTheme == PaperTheme.SEPIA) { uiState.onSetPaperTheme(PaperTheme.SEPIA) },
            WsSubCommandOption("Page Border", doc.pageSetup.showPageBorder) { uiState.onTogglePageBorder() }
        )),

        // LAYOUT
        WsCommandNode("w_margins", "Layout", "Page Setup", "Margins", icon = Icons.Outlined.Margin, subOptions = listOf(
            WsSubCommandOption("Normal") { uiState.onApplyMarginPreset("Normal") },
            WsSubCommandOption("Narrow") { uiState.onApplyMarginPreset("Narrow") },
            WsSubCommandOption("Wide") { uiState.onApplyMarginPreset("Wide") },
            WsSubCommandOption("Custom...") { uiState.onOpenDialog("PAGE_SETUP") }
        )),
        WsCommandNode("w_orient_size", "Layout", "Page Setup", "Orientation, Paper Size & Columns", icon = Icons.Outlined.ViewColumn, subOptions = listOf(
            WsSubCommandOption("Portrait", !doc.pageSetup.isLandscape) { uiState.onSetOrientation(false) },
            WsSubCommandOption("Landscape", doc.pageSetup.isLandscape) { uiState.onSetOrientation(true) },
            WsSubCommandOption("A4", doc.pageSetup.paperSize == "A4") { uiState.onSetPaperSize("A4") },
            WsSubCommandOption("Letter", doc.pageSetup.paperSize == "Letter") { uiState.onSetPaperSize("Letter") },
            WsSubCommandOption("1 Col", doc.pageSetup.columnCount == 1) { uiState.onSetColumns(1) },
            WsSubCommandOption("2 Col", doc.pageSetup.columnCount == 2) { uiState.onSetColumns(2) },
            WsSubCommandOption("Line #", doc.pageSetup.showLineNumbers) { uiState.onToggleLineNumbers() }
        )),
        WsCommandNode("w_arrange", "Layout", "Arrange", "Move & Organize Paragraph", icon = Icons.AutoMirrored.Outlined.Rule, subOptions = listOf(
            WsSubCommandOption("Move ↑") { uiState.onMoveActiveBlock(-1) },
            WsSubCommandOption("Move ↓") { uiState.onMoveActiveBlock(1) },
            WsSubCommandOption("Duplicate") { uiState.onDuplicateActiveBlock() },
            WsSubCommandOption("Delete") { uiState.onDeleteActiveBlock() }
        )),

        // REFERENCES
        WsCommandNode("w_toc", "References", "Table of Contents", "Generate Table of Contents", icon = Icons.AutoMirrored.Outlined.MenuBook, onExecute = uiState.onInsertToc),
        WsCommandNode("w_cite", "References", "Footnotes & Citations", "Footnote, Citation & Divider", icon = Icons.Outlined.HistoryEdu, subOptions = listOf(
            WsSubCommandOption("Footnote") { uiState.onInsertBlock(DocBlockType.FOOTNOTE, "Footnote: Add reference.") },
            WsSubCommandOption("Citation...") { uiState.onOpenDialog("CITATION") },
            WsSubCommandOption("Divider") { uiState.onInsertBlock(DocBlockType.DIVIDER, "") }
        )),

        // REVIEW
        WsCommandNode("w_proof", "Review", "Proofing & Speech", "Editor Report & Read Aloud", icon = Icons.Outlined.Spellcheck, subOptions = listOf(
            WsSubCommandOption("Editor...") { uiState.onOpenDialog("EDITOR") },
            WsSubCommandOption("Read Aloud") { uiState.onReadAloud() }
        )),
        WsCommandNode("w_cmt", "Review", "Comments", "Comments (${doc.comments.size})", icon = Icons.AutoMirrored.Outlined.Comment, subOptions = listOf(
            WsSubCommandOption("New Comment...") { uiState.onOpenDialog("ADD_COMMENT") },
            WsSubCommandOption("View All") { uiState.onOpenDialog("VIEW_COMMENTS") }
        )),
        WsCommandNode("w_track", "Review", "Tracking & Protect", "Track Changes & Editing Lock", icon = Icons.Outlined.TrackChanges, isActive = doc.trackChangesEnabled || doc.isReadOnly, subOptions = listOf(
            WsSubCommandOption("Track Changes", doc.trackChangesEnabled) { uiState.onToggleTrackChanges() },
            WsSubCommandOption("Revisions (${doc.revisions.size})") { uiState.onOpenDialog("REVISIONS") },
            WsSubCommandOption("Read-Only", doc.isReadOnly) { uiState.onToggleReadOnly() }
        )),

        // VIEW
        WsCommandNode("w_views", "View", "Views", "Document View Mode", icon = Icons.Outlined.Web, subOptions = listOf(
            WsSubCommandOption("Print Layout", uiState.viewMode == WsWriterViewMode.PRINT_LAYOUT) { uiState.onSetViewMode(WsWriterViewMode.PRINT_LAYOUT) },
            WsSubCommandOption("Read Mode", uiState.viewMode == WsWriterViewMode.READ_MODE) { uiState.onSetViewMode(WsWriterViewMode.READ_MODE) },
            WsSubCommandOption("Web Layout", uiState.viewMode == WsWriterViewMode.WEB_LAYOUT) { uiState.onSetViewMode(WsWriterViewMode.WEB_LAYOUT) }
        )),
        WsCommandNode("w_zoom_show", "View", "Show & Zoom", "Ruler & Zoom Scale", icon = Icons.Outlined.ZoomIn, subOptions = listOf(
            WsSubCommandOption("Ruler", uiState.showRuler) { uiState.onToggleRuler() },
            WsSubCommandOption("Fit Width", uiState.zoomPercent == 0) { uiState.onSetZoom(0) },
            WsSubCommandOption("100%", uiState.zoomPercent == 100) { uiState.onSetZoom(100) },
            WsSubCommandOption("125%", uiState.zoomPercent == 125) { uiState.onSetZoom(125) }
        ))
    )
}

fun buildSheetsMasterCommands(
    currentSheet: WsSheetData,
    selectedRow: Int,
    selectedCol: Int,
    selectedKey: String,
    evaluatedValues: Map<String, String>,
    pageSetup: WsPageSetup,
    viewMode: WsSheetViewMode,
    showFormulas: Boolean,
    zoomPercent: Int,
    onPrintPreview: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onImportCsv: () -> Unit,
    onOpenFindReplace: (Boolean) -> Unit,
    onMutateSheet: ((WsSheetData) -> WsSheetData) -> Unit,
    onAddPivotSheet: () -> Unit,
    onAddStatsSheet: () -> Unit,
    onAddForecastSheet: () -> Unit,
    onOpenDialog: (String) -> Unit,
    onInsertFormula: (String) -> Unit,
    onUpdatePageSetup: ((WsPageSetup) -> WsPageSetup) -> Unit,
    onSetViewMode: (WsSheetViewMode) -> Unit,
    onToggleShowFormulas: () -> Unit,
    onSetZoom: (Int) -> Unit,
    onToast: (String) -> Unit
): List<WsCommandNode> {
    val st = currentSheet.styles[selectedKey] ?: WsCellStyle()
    return listOf(
        // FILE
        WsCommandNode("s_print", "File", "Output", "Print Preview & Page Setup...", "Live PDF preview, scaling, margins, N-up", Icons.Outlined.Print, onExecute = onPrintPreview),
        WsCommandNode("s_save", "File", "Storage", "Save Workbook", icon = Icons.Outlined.Save, onExecute = onSave),
        WsCommandNode("s_share", "File", "Share", "Share / Export PDF", icon = Icons.Outlined.Share, onExecute = onShare),

        // HOME -> CLIPBOARD, FONT, ALIGNMENT, NUMBER, STYLES, CELLS, EDITING
        WsCommandNode("s_fontstyle", "Home", "Font", "Cell Font Style", icon = Icons.Outlined.FormatBold, subOptions = listOf(
            WsSubCommandOption("Bold", st.bold) { onMutateSheet { s -> s.copy(styles = s.styles + (selectedKey to st.copy(bold = !st.bold))) } },
            WsSubCommandOption("Italic", st.italic) { onMutateSheet { s -> s.copy(styles = s.styles + (selectedKey to st.copy(italic = !st.italic))) } },
            WsSubCommandOption("Underline", st.underline) { onMutateSheet { s -> s.copy(styles = s.styles + (selectedKey to st.copy(underline = !st.underline))) } },
            WsSubCommandOption("Wrap Text", st.wrapText) { onMutateSheet { s -> s.copy(styles = s.styles + (selectedKey to st.copy(wrapText = !st.wrapText))) } }
        )),
        WsCommandNode("s_align", "Home", "Alignment", "Horizontal Align & Merge", icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, subOptions = listOf(
            WsSubCommandOption("Left", st.hAlign == WsHAlign.LEFT) { onMutateSheet { s -> s.copy(styles = s.styles + (selectedKey to st.copy(hAlign = WsHAlign.LEFT))) } },
            WsSubCommandOption("Center", st.hAlign == WsHAlign.CENTER) { onMutateSheet { s -> s.copy(styles = s.styles + (selectedKey to st.copy(hAlign = WsHAlign.CENTER))) } },
            WsSubCommandOption("Right", st.hAlign == WsHAlign.RIGHT) { onMutateSheet { s -> s.copy(styles = s.styles + (selectedKey to st.copy(hAlign = WsHAlign.RIGHT))) } }
        )),
        WsCommandNode("s_numfmt", "Home", "Number", "Number Format", icon = Icons.Outlined.Calculate, subOptions = listOf("General", "Number", "Currency", "Percent", "Date").map { fmt ->
            WsSubCommandOption(fmt, st.numberFormat == fmt) { onMutateSheet { s -> s.copy(styles = s.styles + (selectedKey to st.copy(numberFormat = fmt))) } }
        }),
        WsCommandNode("s_condfmt", "Home", "Styles", "Conditional Formatting", icon = Icons.Outlined.FormatColorFill, subOptions = listOf(
            WsSubCommandOption("Data Bars") { onMutateSheet { s -> s.copy(condRules = s.condRules + WsCondRule(WsCondRuleType.DATA_BARS)) } },
            WsSubCommandOption("Color Scale") { onMutateSheet { s -> s.copy(condRules = s.condRules + WsCondRule(WsCondRuleType.COLOR_SCALE)) } },
            WsSubCommandOption("> 100") { onMutateSheet { s -> s.copy(condRules = s.condRules + WsCondRule(WsCondRuleType.HIGHLIGHT_GT, threshold = 100.0)) } },
            WsSubCommandOption("Clear") { onMutateSheet { it.copy(condRules = emptyList()) } }
        )),
        WsCommandNode("s_cells", "Home", "Cells", "Rows, Columns & AutoFit", icon = Icons.Outlined.GridOn, subOptions = listOf(
            WsSubCommandOption("+ Row") { onMutateSheet { it.insertRowAt(selectedRow) } },
            WsSubCommandOption("− Row") { onMutateSheet { it.deleteRowAt(selectedRow) } },
            WsSubCommandOption("+ Col") { onMutateSheet { it.insertColAt(selectedCol) } },
            WsSubCommandOption("− Col") { onMutateSheet { it.deleteColAt(selectedCol) } },
            WsSubCommandOption("AutoFit") { onMutateSheet { it.autoFitCol(selectedCol).autoFitRow(selectedRow) } }
        )),
        WsCommandNode("s_editing", "Home", "Editing", "AutoSum, Sort, Filter & Find", icon = Icons.Outlined.SortByAlpha, subOptions = listOf(
            WsSubCommandOption("AutoSum") { onInsertFormula("AUTO_SUM") },
            WsSubCommandOption("Sort A→Z") { onMutateSheet { it.sortByColumn(selectedCol, true) }; onToast("Sorted A → Z") },
            WsSubCommandOption("Sort Z→A") { onMutateSheet { it.sortByColumn(selectedCol, false) }; onToast("Sorted Z → A") },
            WsSubCommandOption("Filter", currentSheet.hasFilter) { onMutateSheet { it.copy(hasFilter = !it.hasFilter) } },
            WsSubCommandOption("Find...") { onOpenFindReplace(false) },
            WsSubCommandOption("Replace...") { onOpenFindReplace(true) }
        )),

        // INSERT
        WsCommandNode("s_pivot", "Insert", "Tables", "Pivot Summary & Formatted Table", icon = Icons.Outlined.PivotTableChart, subOptions = listOf(
            WsSubCommandOption("Pivot Sheet") { onAddPivotSheet() },
            WsSubCommandOption("Format Table") { onMutateSheet { it.applyFormattedTable(Color(0xFF107C41), Color.White, Color(0xFFE6F4EA)) } }
        )),
        WsCommandNode("s_charts", "Insert", "Charts", "Insert Chart from Column", icon = Icons.AutoMirrored.Outlined.TrendingUp, subOptions = WsChartType.entries.map { ct ->
            WsSubCommandOption(ct.label) { onMutateSheet { it.copy(charts = it.charts + currentSheet.buildChartFromColumn(ct, selectedCol, evaluatedValues)) } }
        }),
        WsCommandNode("s_links_notes", "Insert", "Links & Notes", "Hyperlink, Note & Text Box", icon = Icons.Outlined.Link, subOptions = listOf(
            WsSubCommandOption("Hyperlink...") { onOpenDialog("LINK") },
            WsSubCommandOption("Cell Note...") { onOpenDialog("COMMENT") },
            WsSubCommandOption("Text Box...") { onOpenDialog("TEXTBOX") }
        )),

        // PAGE LAYOUT
        WsCommandNode("s_pgsetup", "Page Layout", "Page Setup", "Margins, Orientation & Print Breaks", icon = Icons.Outlined.Margin, subOptions = listOf(
            WsSubCommandOption("Portrait", pageSetup.orientation == "Portrait") { onUpdatePageSetup { ps -> ps.copy(orientation = "Portrait") } },
            WsSubCommandOption("Landscape", pageSetup.orientation == "Landscape") { onUpdatePageSetup { ps -> ps.copy(orientation = "Landscape") } },
            WsSubCommandOption("Dialog...") { onOpenDialog("PAGE_SETUP") }
        )),

        // FORMULAS
        WsCommandNode("s_fx", "Formulas", "Library", "Function Picker & Quick Formulas", icon = Icons.Outlined.Functions, subOptions = listOf(
            WsSubCommandOption("Picker...") { onOpenDialog("FUNCTIONS") },
            WsSubCommandOption("SUM") { onInsertFormula("AUTO_SUM") },
            WsSubCommandOption("AVERAGE") { onInsertFormula("AUTO_AVERAGE") },
            WsSubCommandOption("COUNT") { onInsertFormula("AUTO_COUNT") },
            WsSubCommandOption("IF") { onInsertFormula("IF") }
        )),
        WsCommandNode("s_auditing", "Formulas", "Auditing & Names", "Name Manager, Evaluate & Errors", icon = Icons.Outlined.BugReport, subOptions = listOf(
            WsSubCommandOption("Names...") { onOpenDialog("NAMES") },
            WsSubCommandOption("Evaluate...") { onOpenDialog("EVALUATE") },
            WsSubCommandOption("Errors...") { onOpenDialog("ERRORS") },
            WsSubCommandOption("Show Formulas", showFormulas) { onToggleShowFormulas() }
        )),

        // DATA
        WsCommandNode("s_data_tools", "Data", "Data Tools & Get Data", "CSV Import, Clean & Split", icon = Icons.Outlined.Category, subOptions = listOf(
            WsSubCommandOption("Import CSV") { onImportCsv() },
            WsSubCommandOption("Text→Cols...") { onOpenDialog("TEXT_TO_COLS") },
            WsSubCommandOption("Duplicates") { val (n, c) = currentSheet.removeDuplicateRows(); onMutateSheet { n }; onToast("Removed $c duplicate(s)") },
            WsSubCommandOption("Validation...") { onOpenDialog("VALIDATION") }
        )),
        WsCommandNode("s_whatif", "Data", "Forecast & Analysis", "Goal Seek, Stats & Forecast", icon = Icons.Outlined.Analytics, subOptions = listOf(
            WsSubCommandOption("Goal Seek...") { onOpenDialog("GOAL_SEEK") },
            WsSubCommandOption("Forecast") { onAddForecastSheet() },
            WsSubCommandOption("Statistics") { onAddStatsSheet() }
        )),

        // REVIEW
        WsCommandNode("s_review", "Review", "Proofing & Protection", "Protect Sheet & Audit Errors", icon = Icons.Outlined.Lock, subOptions = listOf(
            WsSubCommandOption("Errors...") { onOpenDialog("ERRORS") },
            WsSubCommandOption("Protect", currentSheet.isProtected) {
                val nextProtected = !currentSheet.isProtected
                onMutateSheet { it.copy(isProtected = nextProtected) }
                onToast(if (nextProtected) "Sheet protected (read-only)" else "Sheet unprotected")
            },
            WsSubCommandOption("Show Formulas", showFormulas) { onToggleShowFormulas() }
        )),

        // VIEW
        WsCommandNode("s_views", "View", "Workbook Views", "Normal, Page Layout & Page Break", icon = Icons.AutoMirrored.Outlined.ViewQuilt, subOptions = listOf(
            WsSubCommandOption("Normal", viewMode == WsSheetViewMode.NORMAL) { onSetViewMode(WsSheetViewMode.NORMAL) },
            WsSubCommandOption("Page Layout", viewMode == WsSheetViewMode.PAGE_LAYOUT) { onSetViewMode(WsSheetViewMode.PAGE_LAYOUT) },
            WsSubCommandOption("Page Break", viewMode == WsSheetViewMode.PAGE_BREAK) { onSetViewMode(WsSheetViewMode.PAGE_BREAK) }
        )),
        WsCommandNode("s_show_win", "View", "Show, Freeze & Zoom", "Gridlines, Headings, Panes & Zoom", icon = Icons.Outlined.ZoomIn, subOptions = listOf(
            WsSubCommandOption("Gridlines", currentSheet.showGridlines) { onMutateSheet { it.copy(showGridlines = !it.showGridlines) } },
            WsSubCommandOption("Headings", currentSheet.showHeadings) { onMutateSheet { it.copy(showHeadings = !it.showHeadings) } },
            WsSubCommandOption("Freeze Row 1", currentSheet.frozenRows == 1) { onMutateSheet { it.copy(frozenRows = 1, frozenCols = 0) } },
            WsSubCommandOption("Unfreeze") { onMutateSheet { it.copy(frozenRows = 0, frozenCols = 0) } },
            WsSubCommandOption("100%", zoomPercent == 100) { onSetZoom(100) },
            WsSubCommandOption("125%", zoomPercent == 125) { onSetZoom(125) }
        ))
    )
}
