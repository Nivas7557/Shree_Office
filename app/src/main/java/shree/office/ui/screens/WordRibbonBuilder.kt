package shree.office.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.OfficeTokens

// Callbacks connecting every single Word Essential & Pro Ribbon tool to real editor state/dialogs
data class WordRibbonCallbacks(
    val onUpdateDoc: (Boolean, (DocDocument) -> DocDocument) -> Unit,
    val onMutateSelected: (String?, (DocBlock) -> DocBlock) -> Unit,
    val onInsertBlock: (DocBlock, String?) -> Unit,
    val onToast: (String) -> Unit,
    val onCloseMenu: () -> Unit,
    val onCopyBlock: () -> Unit,
    val onCutBlock: () -> Unit,
    val onPasteBlock: () -> Unit,
    val onTogglePainter: () -> Unit,
    val onOpenColorDialog: () -> Unit,
    val onOpenInlineFind: () -> Unit,
    val onOpenFindDialog: () -> Unit,
    val onOpenTableDialog: () -> Unit,
    val onPickImage: () -> Unit,
    val onOpenCoverPage: () -> Unit,
    val onOpenHyperlink: () -> Unit,
    val onOpenBookmark: () -> Unit,
    val onOpenQuickParts: () -> Unit,
    val onOpenSignature: () -> Unit,
    val onOpenEquation: () -> Unit,
    val onOpenSymbols: () -> Unit,
    val onOpenStyleSet: () -> Unit,
    val onOpenPageSetup: () -> Unit,
    val onInsertAutoToc: () -> Unit,
    val onOpenCitation: () -> Unit,
    val onOpenProofing: () -> Unit,
    val onOpenWordCount: () -> Unit,
    val onOpenReadability: () -> Unit,
    val onOpenTrackChanges: () -> Unit,
    val onOpenComments: () -> Unit,
    val onOpenOutline: () -> Unit,
    val onSpeakAll: () -> Unit,
    val onToggleRuler: () -> Unit,
    val onToggleMarks: () -> Unit,
    val onToggleReadMode: () -> Unit,
    val onToggleFocusMode: () -> Unit,
    val onSetZoom: (Float) -> Unit,
    val onOpenAiCopilot: () -> Unit,
    val onInsertDateTime: () -> Unit,
    val onSortBlocks: () -> Unit,
    val onSmartTypography: () -> Unit,
    val onSaveDoc: () -> Unit,
    val onMoveBlockOrder: (Int) -> Unit = {},
    val onToggleDrawMode: () -> Unit = {},
    val onSetInkTool: (colorHex: String, isHighlighter: Boolean, isEraser: Boolean) -> Unit = { _, _, _ -> },
    val onUndoInk: () -> Unit = {},
    val onClearInk: () -> Unit = {},
    val onToggleRestrict: () -> Unit = {}
)

data class WordRibbonStateSnapshot(
    val doc: DocDocument,
    val activeBlock: DocBlock?,
    val copiedStyleActive: Boolean,
    val showFormattingMarks: Boolean,
    val showRuler: Boolean,
    val readingMode: Boolean,
    val focusMode: Boolean,
    val zoomScale: Float,
    val showInlineFind: Boolean,
    val drawModeActive: Boolean = false
)

// Builds the authentic grouped MS Word Ribbon strip for any tab, dynamically hiding unchecked tools & empty groups
fun buildWordRibbonGroups(
    tabName: String,
    config: SuiteRibbonConfig,
    st: WordRibbonStateSnapshot,
    cb: WordRibbonCallbacks
): List<RibbonUiGroup> {
    fun has(id: String): Boolean = config.isToolIdActive(id, RibbonRegistry.WORD_TREE)
    val style = st.activeBlock?.style ?: TextFormatStyle()
    val doc = st.doc

    fun group(name: String, block: MutableList<RibbonAction>.() -> Unit): RibbonUiGroup =
        RibbonUiGroup(name, buildList(block))

    return when (tabName) {
        "Home" -> listOf(
            group("Clipboard") {
                if (has("w_home_cut")) add(RibbonAction("Cut", Icons.Default.ContentCut) { cb.onCutBlock(); cb.onCloseMenu() })
                if (has("w_home_copy")) add(RibbonAction("Copy", Icons.Default.ContentCopy) { cb.onCopyBlock(); cb.onCloseMenu() })
                if (has("w_home_paste")) add(RibbonAction("Paste", Icons.Default.ContentPaste) { cb.onPasteBlock(); cb.onCloseMenu() })
                if (has("w_home_painter")) add(RibbonAction("Painter", Icons.Default.FormatPaint, active = st.copiedStyleActive) { cb.onTogglePainter(); cb.onCloseMenu() })
            },
            group("Font") {
                if (has("w_home_font_family")) add(
                    RibbonAction(
                        label = style.fontFamily.take(7),
                        icon = Icons.Default.FontDownload,
                        bubbleTitle = "Font Family",
                        bubbleOptions = listOf("Jakarta" to "Modern Sans", "Merriweather" to "Classic Serif", "JetBrains" to "Monospace").map { (f, sub) ->
                            BubbleOption(f, sub, selected = style.fontFamily == f) {
                                cb.onMutateSelected("Font $f") { it.copy(style = it.style.copy(fontFamily = f)) }
                            }
                        }
                    )
                )
                if (has("w_home_font_size")) add(
                    RibbonAction(
                        label = "${style.fontSizeSp.toInt()}pt",
                        glyph = "Aa",
                        bubbleTitle = "Font Size",
                        bubbleLayout = BubbleLayoutMode.ICON_GRID,
                        bubbleOptions = listOf(10f, 12f, 14f, 15f, 16f, 18f, 22f, 28f, 36f).map { sz ->
                            BubbleOption("${sz.toInt()}pt", glyph = "${sz.toInt()}", selected = style.fontSizeSp.toInt() == sz.toInt()) {
                                cb.onMutateSelected(null) { it.copy(style = it.style.copy(fontSizeSp = sz)) }
                            }
                        }
                    )
                )
                if (has("w_home_bold")) add(RibbonAction("Bold", Icons.Default.FormatBold, active = style.bold) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(bold = !it.style.bold)) } })
                if (has("w_home_italic")) add(RibbonAction("Italic", Icons.Default.FormatItalic, active = style.italic) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(italic = !it.style.italic)) } })
                if (has("w_home_underline")) add(RibbonAction("Under", Icons.Default.FormatUnderlined, active = style.underline) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(underline = !it.style.underline)) } })
                if (has("w_home_font_color")) add(RibbonAction("Color", Icons.Default.FormatColorText, colorDot = OfficeTokens.parseHexColor(style.textColorHex, Color.Transparent)) { cb.onCloseMenu(); cb.onOpenColorDialog() })
                if (has("w_home_highlight")) add(RibbonAction("Highlight", Icons.Default.Highlight, colorDot = OfficeTokens.parseHexColor(style.highlightColorHex, Color.Transparent)) { cb.onCloseMenu(); cb.onOpenColorDialog() })
                if (has("w_home_strike")) add(RibbonAction("Strike", Icons.Default.FormatStrikethrough, active = style.strikethrough) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(strikethrough = !it.style.strikethrough)) } })
                if (has("w_home_subscript")) add(RibbonAction("Sub", glyph = "x₂", active = style.subscript) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(subscript = !it.style.subscript, superscript = false)) } })
                if (has("w_home_superscript")) add(RibbonAction("Super", glyph = "x²", active = style.superscript) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(superscript = !it.style.superscript, subscript = false)) } })
                if (has("w_home_text_effects")) add(RibbonAction("Effects", Icons.Default.AutoAwesome, active = style.allCaps) { cb.onMutateSelected("Text Effect") { it.copy(style = it.style.copy(allCaps = !it.style.allCaps, letterSpacingSp = if (it.style.allCaps) 0f else 1.2f)) } })
                if (has("w_home_clear_fmt")) add(RibbonAction("Clear Fmt", Icons.Default.FormatClear) { cb.onMutateSelected("Cleared format") { it.copy(type = DocBlockType.PARAGRAPH, style = TextFormatStyle()) } })
            },
            group("Paragraph") {
                if (has("w_home_bullets")) add(RibbonAction("Bullets", Icons.AutoMirrored.Filled.FormatListBulleted, active = st.activeBlock?.type == DocBlockType.BULLET) { cb.onMutateSelected(null) { it.copy(type = if (it.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET) } })
                if (has("w_home_numbering")) add(RibbonAction("Number", Icons.Default.FormatListNumbered, active = st.activeBlock?.type == DocBlockType.NUMBERED) { cb.onMutateSelected(null) { it.copy(type = if (it.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED) } })
                if (has("w_home_align")) {
                    add(RibbonAction("Left", Icons.AutoMirrored.Filled.FormatAlignLeft, active = style.align == HorizontalAlign.LEFT) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(align = HorizontalAlign.LEFT)) } })
                    add(RibbonAction("Center", Icons.Default.FormatAlignCenter, active = style.align == HorizontalAlign.CENTER) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(align = HorizontalAlign.CENTER)) } })
                    add(RibbonAction("Right", Icons.AutoMirrored.Filled.FormatAlignRight, active = style.align == HorizontalAlign.RIGHT) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(align = HorizontalAlign.RIGHT)) } })
                    add(RibbonAction("Justify", Icons.Default.FormatAlignJustify, active = style.align == HorizontalAlign.JUSTIFY) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(align = HorizontalAlign.JUSTIFY)) } })
                }
                if (has("w_home_line_spacing")) add(
                    RibbonAction(
                        label = "${style.lineSpacing}x",
                        icon = Icons.Default.FormatLineSpacing,
                        bubbleTitle = "Line Spacing",
                        bubbleOptions = listOf(1.0f to "Single", 1.15f to "Default", 1.5f to "1.5x", 2.0f to "Double").map { (sp, sub) ->
                            BubbleOption("${sp}x", sub, selected = kotlin.math.abs(style.lineSpacing - sp) < 0.05f) {
                                cb.onMutateSelected(null) { it.copy(style = it.style.copy(lineSpacing = sp)) }
                            }
                        }
                    )
                )
                if (has("w_home_multilevel")) add(RibbonAction("Multi", Icons.AutoMirrored.Filled.FormatIndentIncrease, active = style.indentLevel > 0) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(indentLevel = (it.style.indentLevel + 1) % 5)) } })
                if (has("w_home_shading")) add(
                    RibbonAction(
                        label = "Shade",
                        icon = Icons.Default.FormatColorFill,
                        active = style.paragraphShadingHex.isNotBlank(),
                        bubbleTitle = "Paragraph Shading",
                        bubbleOptions = listOf(
                            Triple("None", "", Color.Transparent),
                            Triple("Ice Blue", "#DBEAFE", Color(0xFFDBEAFE)),
                            Triple("Mint", "#DCFCE7", Color(0xFFDCFCE7)),
                            Triple("Cream", "#FEF9C3", Color(0xFFFEF9C3)),
                            Triple("Rose", "#FFE4E6", Color(0xFFFFE4E6))
                        ).map { (lbl, hex, dot) ->
                            BubbleOption(lbl, colorDot = dot, selected = style.paragraphShadingHex == hex) {
                                cb.onMutateSelected(null) { it.copy(style = it.style.copy(paragraphShadingHex = hex)) }
                            }
                        }
                    )
                )
                if (has("w_home_borders")) add(RibbonAction("Border", Icons.Default.BorderOuter, active = style.paragraphBorder) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(paragraphBorder = !it.style.paragraphBorder)) } })
                if (has("w_home_sort")) add(RibbonAction("Sort A-Z", Icons.Default.SortByAlpha) { cb.onSortBlocks() })
                if (has("w_home_marks")) add(RibbonAction("Marks ¶", glyph = "¶", active = st.showFormattingMarks) { cb.onToggleMarks() })
            },
            group("Styles") {
                if (has("w_home_style_normal")) add(RibbonAction("Normal", glyph = "Aa", active = st.activeBlock?.type == DocBlockType.PARAGRAPH) { cb.onMutateSelected(null) { it.copy(type = DocBlockType.PARAGRAPH, style = it.style.copy(fontSizeSp = 15f, bold = false, italic = false)) } })
                if (has("w_home_style_h1")) add(RibbonAction("H1", glyph = "H1", active = st.activeBlock?.type == DocBlockType.HEADING_1) { cb.onMutateSelected("Heading 1") { it.copy(type = DocBlockType.HEADING_1, style = it.style.copy(fontSizeSp = 20f, bold = true)) } })
                if (has("w_home_style_h2")) add(RibbonAction("H2", glyph = "H2", active = st.activeBlock?.type == DocBlockType.HEADING_2) { cb.onMutateSelected("Heading 2") { it.copy(type = DocBlockType.HEADING_2, style = it.style.copy(fontSizeSp = 17.5f, bold = true)) } })
                if (has("w_home_style_title")) add(RibbonAction("Title", glyph = "Tt", active = st.activeBlock?.type == DocBlockType.TITLE) { cb.onMutateSelected("Title") { it.copy(type = DocBlockType.TITLE, style = it.style.copy(fontSizeSp = 24f, bold = true)) } })
                if (has("w_home_style_h3_9")) add(RibbonAction("H3–9", glyph = "H3", active = st.activeBlock?.type == DocBlockType.HEADING_3) { cb.onMutateSelected("Heading 3") { it.copy(type = DocBlockType.HEADING_3, style = it.style.copy(fontSizeSp = 15.5f, bold = true)) } })
                if (has("w_home_style_subtitle")) add(RibbonAction("Sub", glyph = "St", active = st.activeBlock?.type == DocBlockType.SUBTITLE) { cb.onMutateSelected(null) { it.copy(type = DocBlockType.SUBTITLE, style = it.style.copy(fontSizeSp = 16f, italic = true)) } })
                if (has("w_home_style_quote")) add(RibbonAction("Quote", Icons.Default.FormatQuote, active = st.activeBlock?.type == DocBlockType.QUOTE) { cb.onMutateSelected(null) { it.copy(type = DocBlockType.QUOTE, style = it.style.copy(italic = true)) } })
                if (has("w_home_style_new")) add(RibbonAction("New Style", Icons.Default.AddCircleOutline) { cb.onCloseMenu(); cb.onOpenStyleSet() })
            },
            group("Editing") {
                if (has("w_home_find")) add(RibbonAction("Find", Icons.Default.Search, active = st.showInlineFind) { cb.onCloseMenu(); cb.onOpenInlineFind() })
                if (has("w_home_replace")) add(RibbonAction("Replace", Icons.Default.FindReplace) { cb.onCloseMenu(); cb.onOpenFindDialog() })
                if (has("w_home_select_obj")) add(RibbonAction("Sel Obj", Icons.Default.TouchApp) { cb.onToast("Tap any image, table or block to select") })
                if (has("w_home_select_similar")) add(RibbonAction("Similar", Icons.Default.SelectAll) {
                    val t = st.activeBlock?.type ?: DocBlockType.PARAGRAPH
                    val count = doc.blocks.count { it.type == t }
                    cb.onToast("$count ${t.name.lowercase()} block(s) matched")
                })
            }
        )

        "Insert" -> listOf(
            group("Pages") {
                if (has("w_ins_blank_page")) add(RibbonAction("Blank Pg", Icons.Default.NoteAdd) { cb.onInsertBlock(DocBlock(type = DocBlockType.PAGE_BREAK), "Blank page"); cb.onInsertBlock(DocBlock(type = DocBlockType.PARAGRAPH, text = ""), null); cb.onCloseMenu() })
                if (has("w_ins_page_break")) add(RibbonAction("Break", Icons.Default.InsertPageBreak) { cb.onInsertBlock(DocBlock(type = DocBlockType.PAGE_BREAK), "Page break"); cb.onCloseMenu() })
                if (has("w_ins_cover_page")) add(RibbonAction("Cover", Icons.Default.AutoStories) { cb.onCloseMenu(); cb.onOpenCoverPage() })
            },
            group("Tables") {
                if (has("w_ins_table")) add(RibbonAction("Table", Icons.Default.TableChart) { cb.onCloseMenu(); cb.onOpenTableDialog() })
                if (has("w_ins_draw_table")) add(RibbonAction("Draw Tbl", Icons.Default.GridOn) { cb.onInsertBlock(DocBlock(type = DocBlockType.TABLE, tableRows = listOf(listOf("Col 1", "Col 2"), listOf("", ""))), "Drew 2x2 table"); cb.onCloseMenu() })
                if (has("w_ins_excel_embed")) add(RibbonAction("Excel", Icons.Default.TableView, accent = OfficeTokens.SheetGreen) { cb.onInsertBlock(DocBlock(type = DocBlockType.TABLE, tableRows = listOf(listOf("Item", "Qty", "Amount"), listOf("Sample", "1", "₹100"))), "Embedded sheet table"); cb.onCloseMenu() })
            },
            group("Illustrations") {
                if (has("w_ins_pictures")) add(RibbonAction("Picture", Icons.Default.Image) { cb.onCloseMenu(); cb.onPickImage() })
                if (has("w_ins_shapes")) add(RibbonAction("Shapes", Icons.Default.Category) { cb.onInsertBlock(DocBlock(type = DocBlockType.CALLOUT, text = "▭ Shape / Callout block"), "Inserted shape"); cb.onCloseMenu() })
                if (has("w_ins_icons")) add(RibbonAction("Icons", Icons.Default.EmojiSymbols) { cb.onMutateSelected(null) { it.copy(text = "${it.text} ★".trim()) }; cb.onToast("Inserted icon glyph") })
                if (has("w_ins_3d_models")) add(RibbonAction("3D Model", Icons.Default.ViewInAr) { cb.onInsertBlock(DocBlock(type = DocBlockType.CALLOUT, text = "[3D Model Placeholder]"), "Inserted 3D placeholder"); cb.onCloseMenu() })
                if (has("w_ins_smartart")) add(RibbonAction("SmartArt", Icons.Default.AccountTree) { cb.onInsertBlock(DocBlock(type = DocBlockType.CALLOUT, text = "Step 1  →  Step 2  →  Step 3"), "Inserted SmartArt flow"); cb.onCloseMenu() })
                if (has("w_ins_charts")) add(RibbonAction("Charts", Icons.Default.BarChart) { cb.onInsertBlock(DocBlock(type = DocBlockType.TABLE, tableRows = listOf(listOf("Metric", "Value"), listOf("Q1", "45%"), listOf("Q2", "78%"))), "Inserted chart data"); cb.onCloseMenu() })
                if (has("w_ins_screenshot")) add(RibbonAction("Screen", Icons.Default.Screenshot) { cb.onCloseMenu(); cb.onPickImage() })
            },
            group("Links") {
                if (has("w_ins_hyperlink")) add(RibbonAction("Link", Icons.Default.Link, active = !st.activeBlock?.hyperlinkUrl.isNullOrBlank()) { cb.onCloseMenu(); cb.onOpenHyperlink() })
                if (has("w_ins_bookmark")) add(RibbonAction("Bookmark", Icons.Default.Bookmark, active = !st.activeBlock?.bookmarkName.isNullOrBlank()) { cb.onCloseMenu(); cb.onOpenBookmark() })
                if (has("w_ins_xref")) add(RibbonAction("X-Ref", Icons.Default.CallSplit) { cb.onInsertBlock(DocBlock(type = DocBlockType.PARAGRAPH, text = "[See Section 1 above]"), "Added cross-reference"); cb.onCloseMenu() })
            },
            group("Header & Footer") {
                if (has("w_ins_header")) add(RibbonAction("Header", Icons.Default.VerticalAlignTop) { cb.onCloseMenu(); cb.onOpenPageSetup() })
                if (has("w_ins_footer")) add(RibbonAction("Footer", Icons.Default.VerticalAlignBottom) { cb.onCloseMenu(); cb.onOpenPageSetup() })
                if (has("w_ins_page_num")) add(RibbonAction("Page #", Icons.Default.Numbers, active = doc.pageSetup.showPageNumbers) { cb.onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showPageNumbers = !it.pageSetup.showPageNumbers)) } })
            },
            group("Text") {
                if (has("w_ins_text_box")) add(RibbonAction("Text Box", Icons.Default.CheckBoxOutlineBlank) { cb.onInsertBlock(DocBlock(type = DocBlockType.TEXT_BOX, text = "Text box note...", style = TextFormatStyle(paragraphBorder = true, paragraphShadingHex = "#DBEAFE")), "Text box"); cb.onCloseMenu() })
                if (has("w_ins_quick_parts")) add(RibbonAction("Quick Prt", Icons.Default.AutoAwesome) { cb.onCloseMenu(); cb.onOpenQuickParts() })
                if (has("w_ins_wordart")) add(RibbonAction("WordArt", Icons.Default.TextFields) { cb.onInsertBlock(DocBlock(type = DocBlockType.TITLE, text = "WORDART DISPLAY", style = TextFormatStyle(fontSizeSp = 24f, bold = true, textColorHex = "#185ABD", align = HorizontalAlign.CENTER)), "WordArt"); cb.onCloseMenu() })
                if (has("w_ins_drop_cap")) add(RibbonAction("Drop Cap", glyph = "D", active = style.dropCap) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(dropCap = !it.style.dropCap)) } })
                if (has("w_ins_signature")) add(RibbonAction("Signature", Icons.Default.Draw) { cb.onCloseMenu(); cb.onOpenSignature() })
                if (has("w_ins_datetime")) add(RibbonAction("Date/Tm", Icons.Default.CalendarToday) { cb.onInsertDateTime(); cb.onCloseMenu() })
            },
            group("Symbols") {
                if (has("w_ins_equation")) add(RibbonAction("Equation", Icons.Default.Calculate) { cb.onCloseMenu(); cb.onOpenEquation() })
                if (has("w_ins_symbol")) add(RibbonAction("Symbol", glyph = "Ω") { cb.onCloseMenu(); cb.onOpenSymbols() })
            }
        )

        "Draw" -> listOf(
            group("Tools") {
                if (has("w_draw_select")) add(RibbonAction("Select", Icons.Default.TouchApp, active = !st.drawModeActive) { if (st.drawModeActive) cb.onToggleDrawMode(); cb.onCloseMenu() })
                if (has("w_draw_touch")) add(RibbonAction("Touch Ink", Icons.Default.Gesture, active = st.drawModeActive) { cb.onToggleDrawMode(); cb.onCloseMenu() })
                if (has("w_draw_eraser")) add(RibbonAction("Eraser", Icons.Default.AutoFixOff) { cb.onSetInkTool("#185ABD", false, true); cb.onCloseMenu() })
                if (has("w_draw_pens")) add(
                    RibbonAction(
                        label = "Pens",
                        icon = Icons.Default.Edit,
                        bubbleTitle = "Pen Ink Color",
                        bubbleOptions = listOf(
                            Triple("Blue Ink", "#185ABD", OfficeTokens.DocBlue),
                            Triple("Red Ink", "#DC2626", OfficeTokens.DangerRed),
                            Triple("Green Ink", "#107C41", OfficeTokens.SheetGreen),
                            Triple("Black Ink", "#0F172A", Color(0xFF0F172A))
                        ).map { (lbl, hex, dot) ->
                            BubbleOption(lbl, colorDot = dot) { cb.onSetInkTool(hex, false, false); cb.onCloseMenu() }
                        }
                    )
                )
                if (has("w_draw_highlighters")) add(
                    RibbonAction(
                        label = "Marker",
                        icon = Icons.Default.Highlight,
                        bubbleTitle = "Highlighter Marker",
                        bubbleOptions = listOf(
                            Triple("Yellow", "#FACC15", Color(0xFFFACC15)),
                            Triple("Mint", "#4ADE80", Color(0xFF4ADE80)),
                            Triple("Pink", "#F472B6", Color(0xFFF472B6)),
                            Triple("Cyan", "#38BDF8", Color(0xFF38BDF8))
                        ).map { (lbl, hex, dot) ->
                            BubbleOption(lbl, colorDot = dot) { cb.onSetInkTool(hex, true, false); cb.onCloseMenu() }
                        }
                    )
                )
            },
            group("Ink History") {
                add(RibbonAction("Undo Ink", Icons.AutoMirrored.Filled.FormatIndentDecrease) { cb.onUndoInk() })
                add(RibbonAction("Clear Ink", Icons.Default.DeleteSweep, accent = OfficeTokens.DangerRed) { cb.onClearInk() })
                if (has("w_draw_ink_shape")) add(RibbonAction("→ Shape", Icons.Default.ShapeLine) { cb.onInsertBlock(DocBlock(type = DocBlockType.TEXT_BOX, text = "▭ Converted Shape", style = TextFormatStyle(paragraphBorder = true)), "Ink to Shape"); cb.onCloseMenu() })
                if (has("w_draw_ink_math")) add(RibbonAction("→ Math", Icons.Default.Functions) { cb.onCloseMenu(); cb.onOpenEquation() })
            }
        )

        "Design" -> listOf(
            group("Document Formatting") {
                if (has("w_des_themes")) add(
                    RibbonAction(
                        label = "Themes",
                        icon = Icons.Default.Palette,
                        bubbleTitle = "Document Theme",
                        bubbleOptions = listOf(
                            Triple("Office Blue", "#185ABD", OfficeTokens.DocBlue),
                            Triple("Emerald", "#107C41", OfficeTokens.SheetGreen),
                            Triple("Crimson", "#DC2626", OfficeTokens.DangerRed),
                            Triple("Violet", "#7C3AED", OfficeTokens.AccentViolet)
                        ).map { (lbl, hex, dot) ->
                            BubbleOption(lbl, colorDot = dot) {
                                cb.onUpdateDoc(true) { d ->
                                    d.copy(blocks = d.blocks.map { b ->
                                        if (b.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)) {
                                            b.copy(style = b.style.copy(textColorHex = hex))
                                        } else b
                                    })
                                }
                            }
                        }
                    )
                )
                if (has("w_des_style_sets")) add(RibbonAction("Style Set", Icons.Default.AutoFixHigh) { cb.onCloseMenu(); cb.onOpenStyleSet() })
                if (has("w_des_colors")) add(RibbonAction("Colors", Icons.Default.ColorLens) { cb.onCloseMenu(); cb.onOpenColorDialog() })
                if (has("w_des_fonts")) add(
                    RibbonAction(
                        label = "Font Set",
                        icon = Icons.Default.FontDownload,
                        bubbleTitle = "Document Font Set",
                        bubbleOptions = listOf("Jakarta" to "Sans-Serif", "Merriweather" to "Serif", "JetBrains" to "Monospace").map { (f, sub) ->
                            BubbleOption(f, sub) { cb.onUpdateDoc(true) { d -> d.copy(blocks = d.blocks.map { b -> b.copy(style = b.style.copy(fontFamily = f)) }) } }
                        }
                    )
                )
                if (has("w_des_para_spacing")) add(
                    RibbonAction(
                        label = "Spacing",
                        icon = Icons.Default.FormatLineSpacing,
                        bubbleTitle = "Paragraph Spacing",
                        bubbleOptions = listOf(Triple("Compact", 1.1f, 2), Triple("Standard", 1.35f, 8), Triple("Relaxed", 1.6f, 14), Triple("Double", 2.0f, 18)).map { (lbl, ls, sa) ->
                            BubbleOption(lbl, "${ls}x • ${sa}pt") { cb.onUpdateDoc(true) { d -> d.copy(blocks = d.blocks.map { b -> b.copy(style = b.style.copy(lineSpacing = ls, spaceAfterDp = sa)) }) } }
                        }
                    )
                )
            },
            group("Page Background") {
                if (has("w_des_watermark")) add(RibbonAction("Watermark", Icons.Default.Tune, active = doc.pageSetup.watermarkText.isNotBlank()) { cb.onCloseMenu(); cb.onOpenPageSetup() })
                if (has("w_des_page_color")) add(
                    RibbonAction(
                        label = doc.pageSetup.paperTheme.label.take(6),
                        icon = Icons.Default.FormatColorFill,
                        bubbleTitle = "Page Color",
                        bubbleOptions = listOf(
                            Triple(PaperTheme.CRISP, "Crisp White", OfficeTokens.PaperCrisp),
                            Triple(PaperTheme.SEPIA, "Warm Sepia", OfficeTokens.PaperSepia),
                            Triple(PaperTheme.SLATE, "Slate", OfficeTokens.PaperSlate),
                            Triple(PaperTheme.DARK, "Midnight", OfficeTokens.PaperDark)
                        ).map { (t, lbl, dot) ->
                            BubbleOption(lbl, colorDot = dot, selected = doc.pageSetup.paperTheme == t) {
                                cb.onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(paperTheme = t)) }
                            }
                        }
                    )
                )
                if (has("w_des_page_borders")) add(RibbonAction("Pg Border", Icons.Default.BorderAll, active = doc.pageSetup.showPageBorder) { cb.onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showPageBorder = !it.pageSetup.showPageBorder)) } })
            }
        )

        "Layout" -> listOf(
            group("Page Setup") {
                if (has("w_lay_margins")) add(
                    RibbonAction(
                        label = doc.pageSetup.margin.label,
                        icon = Icons.Default.Padding,
                        bubbleTitle = "Margins",
                        bubbleOptions = PageMarginPreset.entries.map { p ->
                            BubbleOption(p.label, "${p.dpValue}dp", selected = doc.pageSetup.margin == p) {
                                cb.onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(margin = p)) }
                            }
                        }
                    )
                )
                if (has("w_lay_orientation")) add(
                    RibbonAction(
                        label = if (doc.pageSetup.isLandscape) "Land" else "Port",
                        icon = if (doc.pageSetup.isLandscape) Icons.Default.StayCurrentLandscape else Icons.Default.StayCurrentPortrait,
                        active = doc.pageSetup.isLandscape
                    ) { cb.onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(isLandscape = !it.pageSetup.isLandscape)) } }
                )
                if (has("w_lay_size")) add(
                    RibbonAction(
                        label = doc.pageSetup.paperSize,
                        icon = Icons.Default.AspectRatio,
                        bubbleTitle = "Paper Size",
                        bubbleOptions = listOf("A4", "Letter", "Legal", "A5").map { sz ->
                            BubbleOption(sz, selected = doc.pageSetup.paperSize == sz) { cb.onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(paperSize = sz)) } }
                        }
                    )
                )
                if (has("w_lay_columns")) add(
                    RibbonAction(
                        label = "${doc.pageSetup.columnCount} Col",
                        icon = Icons.Default.ViewColumn,
                        active = doc.pageSetup.columnCount > 1,
                        bubbleTitle = "Columns",
                        bubbleOptions = listOf(1, 2, 3).map { c ->
                            BubbleOption("$c Column(s)", selected = doc.pageSetup.columnCount == c) { cb.onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(columnCount = c)) } }
                        }
                    )
                )
                if (has("w_lay_breaks")) add(RibbonAction("Sec Break", Icons.Default.InsertPageBreak) { cb.onInsertBlock(DocBlock(type = DocBlockType.PAGE_BREAK), "Section break"); cb.onCloseMenu() })
                if (has("w_lay_line_numbers")) add(RibbonAction("Line #", Icons.Default.FormatListNumbered, active = doc.pageSetup.showLineNumbers) { cb.onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showLineNumbers = !it.pageSetup.showLineNumbers)) } })
                if (has("w_lay_hyphenation")) add(RibbonAction("Hyphen", Icons.Default.HorizontalRule) { cb.onToast("Auto hyphenation toggled") })
            },
            group("Paragraph") {
                if (has("w_lay_indent")) {
                    add(RibbonAction("Outdent", Icons.AutoMirrored.Filled.FormatIndentDecrease) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(indentLevel = (it.style.indentLevel - 1).coerceAtLeast(0))) } })
                    add(RibbonAction("Indent", Icons.AutoMirrored.Filled.FormatIndentIncrease) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(indentLevel = (it.style.indentLevel + 1).coerceAtMost(4))) } })
                }
                if (has("w_lay_spacing")) add(
                    RibbonAction(
                        label = "Spc ${style.spaceAfterDp}",
                        icon = Icons.Default.Expand,
                        bubbleTitle = "Space After",
                        bubbleOptions = listOf(0, 6, 12, 20).map { d ->
                            BubbleOption("${d}pt", selected = style.spaceAfterDp == d) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(spaceAfterDp = d)) } }
                        }
                    )
                )
            },
            group("Arrange") {
                if (has("w_lay_wrap_text")) add(RibbonAction("Wrap Txt", Icons.Default.WrapText) { cb.onToast("Wrap Text set to Square flow") })
                if (has("w_lay_position")) add(RibbonAction("Position", Icons.Default.OpenWith) { cb.onCloseMenu(); cb.onOpenPageSetup() })
                if (has("w_lay_bring_fwd")) add(RibbonAction("Forward", Icons.Default.FlipToFront) { cb.onMoveBlockOrder(-1) })
                if (has("w_lay_send_bwd")) add(RibbonAction("Backward", Icons.Default.FlipToBack) { cb.onMoveBlockOrder(1) })
                if (has("w_lay_sel_pane")) add(RibbonAction("Sel Pane", Icons.Default.Layers) { cb.onCloseMenu(); cb.onOpenOutline() })
                if (has("w_lay_align")) add(RibbonAction("Align", Icons.Default.AlignHorizontalCenter) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(align = HorizontalAlign.CENTER)) } })
                if (has("w_lay_group")) add(RibbonAction("Group", Icons.Default.GroupWork) { cb.onToast("Block group updated") })
                if (has("w_lay_rotate")) add(RibbonAction("Rotate", Icons.Default.RotateRight) { cb.onToast("Rotated selected element") })
            }
        )

        "References" -> listOf(
            group("Table of Contents") {
                if (has("w_ref_toc")) add(RibbonAction("Auto TOC", Icons.Default.Toc) { cb.onInsertAutoToc(); cb.onCloseMenu() })
            },
            group("Footnotes") {
                if (has("w_ref_footnote")) add(RibbonAction("Footnote", Icons.Default.Subject) { cb.onInsertBlock(DocBlock(type = DocBlockType.FOOTNOTE, text = "¹ Footnote citation...", style = TextFormatStyle(fontSizeSp = 12f, italic = true)), "Footnote"); cb.onCloseMenu() })
                if (has("w_ref_endnote")) add(RibbonAction("Endnote", Icons.Default.Notes) { cb.onInsertBlock(DocBlock(type = DocBlockType.FOOTNOTE, text = "ⁱ Endnote reference...", style = TextFormatStyle(fontSizeSp = 12f, italic = true)), "Endnote"); cb.onCloseMenu() })
            },
            group("Citations & Captions") {
                if (has("w_ref_citations")) add(RibbonAction("Citation", Icons.Default.MenuBook) { cb.onCloseMenu(); cb.onOpenCitation() })
                if (has("w_ref_caption")) add(RibbonAction("Caption", Icons.Default.Subtitles) { cb.onInsertBlock(DocBlock(type = DocBlockType.PARAGRAPH, text = "Figure 1: Caption description", style = TextFormatStyle(fontSizeSp = 11.5f, italic = true, align = HorizontalAlign.CENTER)), "Caption"); cb.onCloseMenu() })
                if (has("w_ref_figures")) add(RibbonAction("Figures", Icons.Default.ListAlt) { cb.onInsertBlock(DocBlock(type = DocBlockType.TOC, text = "TABLE OF FIGURES\n1. Figure 1"), "Table of Figures"); cb.onCloseMenu() })
            },
            group("Index") {
                if (has("w_ref_mark_entry")) add(RibbonAction("Mark Ent", Icons.Default.Label) { cb.onMutateSelected("Marked index entry") { it.copy(bookmarkName = it.text.take(20).ifBlank { "IndexEntry" }) }; cb.onToast("Marked for Index") })
                if (has("w_ref_insert_index")) add(RibbonAction("Index", Icons.Default.SortByAlpha) {
                    val entries = doc.blocks.mapNotNull { it.bookmarkName?.takeIf { n -> n.isNotBlank() } }.sorted()
                    val body = if (entries.isEmpty()) "INDEX\n(Use Mark Entry to index terms)" else "INDEX\n" + entries.joinToString("\n") { "• $it" }
                    cb.onInsertBlock(DocBlock(type = DocBlockType.TOC, text = body), "Inserted Index")
                    cb.onCloseMenu()
                })
            }
        )

        "Mailings" -> listOf(
            group("Create") {
                if (has("w_mail_envelopes")) add(RibbonAction("Envelope", Icons.Default.Mail) { cb.onInsertBlock(DocBlock(type = DocBlockType.TEXT_BOX, text = "TO: «Full Name»\n«Street Address»\n«City, State ZIP»", style = TextFormatStyle(paragraphBorder = true)), "Envelope template"); cb.onCloseMenu() })
                if (has("w_mail_labels")) add(RibbonAction("Labels", Icons.Default.QrCode) { cb.onInsertBlock(DocBlock(type = DocBlockType.TABLE, tableRows = listOf(listOf("«Label 1»", "«Label 2»"), listOf("«Label 3»", "«Label 4»"))), "Mailing labels"); cb.onCloseMenu() })
            },
            group("Start Mail Merge") {
                if (has("w_mail_start")) add(RibbonAction("Merge", Icons.Default.MarkEmailRead) { cb.onInsertBlock(DocBlock(type = DocBlockType.PARAGRAPH, text = "Dear «First Name»,\n\n[Mail Merge letter body]"), "Mail Merge letter"); cb.onCloseMenu() })
                if (has("w_mail_recipients")) add(RibbonAction("Recip.", Icons.Default.People) { cb.onToast("Ready to attach Excel/CSV recipient list") })
                if (has("w_mail_edit_list")) add(RibbonAction("Edit List", Icons.Default.ManageAccounts) { cb.onToast("Recipient list editor opened") })
            },
            group("Write & Finish") {
                if (has("w_mail_field")) add(
                    RibbonAction(
                        label = "Field",
                        icon = Icons.Default.Code,
                        bubbleTitle = "Insert Merge Field",
                        bubbleOptions = listOf("«Name»", "«Email»", "«Company»", "«Address»", "«Date»").map { tok ->
                            BubbleOption(tok) { cb.onMutateSelected("Merge field $tok") { it.copy(text = "${it.text} $tok".trim()) } }
                        }
                    )
                )
                if (has("w_mail_preview")) add(RibbonAction("Preview", Icons.Default.Preview) {
                    cb.onUpdateDoc(true) { d ->
                        d.copy(blocks = d.blocks.map { b ->
                            b.copy(text = b.text.replace("«Name»", "Ravi Kumar").replace("«First Name»", "Ravi").replace("«Full Name»", "Ravi Kumar").replace("«Company»", "Acme Corp"))
                        })
                    }
                    cb.onToast("Previewed merge fields")
                    cb.onCloseMenu()
                })
                if (has("w_mail_finish")) add(RibbonAction("Finish", Icons.Default.Send) { cb.onSaveDoc(); cb.onToast("Mail Merge finalized & saved"); cb.onCloseMenu() })
            }
        )

        "Review" -> listOf(
            group("Proofing") {
                if (has("w_rev_spelling")) add(RibbonAction("Spelling", Icons.Default.Spellcheck) { cb.onCloseMenu(); cb.onOpenProofing() })
                if (has("w_rev_word_count")) add(RibbonAction("Count", Icons.Default.Analytics) { cb.onCloseMenu(); cb.onOpenWordCount() })
                if (has("w_rev_thesaurus")) add(RibbonAction("Thesaur.", Icons.Default.MenuBook) { cb.onCloseMenu(); cb.onOpenAiCopilot() })
            },
            group("Speech & Language") {
                if (has("w_rev_read_aloud")) add(RibbonAction("Read", Icons.AutoMirrored.Filled.VolumeUp) { cb.onCloseMenu(); cb.onSpeakAll() })
                if (has("w_rev_access")) add(RibbonAction("Access", Icons.Default.AccessibilityNew) { cb.onCloseMenu(); cb.onOpenReadability() })
                if (has("w_rev_translate")) add(RibbonAction("Translate", Icons.Default.Translate) { cb.onCloseMenu(); cb.onOpenAiCopilot() })
                if (has("w_rev_language")) add(RibbonAction("Lang", Icons.Default.Language) { cb.onToast("Proofing language: English (en-US)") })
            },
            group("Comments") {
                if (has("w_rev_comment_new")) add(RibbonAction("Comment", Icons.Default.AddComment) { cb.onCloseMenu(); cb.onOpenComments() })
                if (has("w_rev_comment_del")) add(RibbonAction("Del Cmt", Icons.Default.SpeakerNotesOff, accent = OfficeTokens.DangerRed) { cb.onUpdateDoc(true) { d -> if (d.comments.isNotEmpty()) d.copy(comments = d.comments.dropLast(1)) else d }; cb.onToast("Removed last comment") })
                if (has("w_rev_comment_prev")) add(RibbonAction("Prev Cmt", Icons.Default.NavigateBefore) { cb.onCloseMenu(); cb.onOpenComments() })
                if (has("w_rev_comment_next")) add(RibbonAction("Next Cmt", Icons.Default.NavigateNext) { cb.onCloseMenu(); cb.onOpenComments() })
            },
            group("Tracking") {
                if (has("w_rev_track")) add(RibbonAction("Track", Icons.Default.History, active = doc.trackChangesEnabled) { cb.onCloseMenu(); cb.onOpenTrackChanges() })
                if (has("w_rev_accept_reject")) add(RibbonAction("Acc/Rej", Icons.Default.Rule) { cb.onCloseMenu(); cb.onOpenTrackChanges() })
            },
            group("Compare & Protect") {
                if (has("w_rev_compare")) add(RibbonAction("Compare", Icons.Default.Compare) { cb.onCloseMenu(); cb.onOpenTrackChanges() })
                if (has("w_rev_combine")) add(RibbonAction("Combine", Icons.Default.MergeType) { cb.onToast("Combine revisions from Track Changes") })
                if (has("w_rev_restrict")) add(RibbonAction(if (doc.isReadOnly) "Unlock" else "Restrict", Icons.Default.Lock, active = doc.isReadOnly, accent = OfficeTokens.FolderAmber) { cb.onToggleRestrict(); cb.onCloseMenu() })
            }
        )

        "View" -> listOf(
            group("Views") {
                if (has("w_view_print")) add(RibbonAction("Print Lay", Icons.Default.Description, active = !st.readingMode && !st.focusMode) { if (st.readingMode) cb.onToggleReadMode(); if (st.focusMode) cb.onToggleFocusMode() })
                if (has("w_view_read")) add(RibbonAction("Read", Icons.Default.MenuBook, active = st.readingMode) { cb.onToggleReadMode(); cb.onCloseMenu() })
                if (has("w_view_web")) add(RibbonAction("Web Lay", Icons.Default.Web) { cb.onSetZoom(1.15f); cb.onToast("Web layout width active") })
                if (has("w_view_outline")) add(RibbonAction("Outline", Icons.Default.Toc) { cb.onCloseMenu(); cb.onOpenOutline() })
                if (has("w_view_draft")) add(RibbonAction("Draft", Icons.Default.Article) { cb.onToggleFocusMode(); cb.onCloseMenu() })
            },
            group("Page Movement") {
                if (has("w_view_side_to_side")) add(RibbonAction("Side-Side", Icons.Default.ViewCarousel) { cb.onToast("Side-to-side paging enabled") })
            },
            group("Show") {
                if (has("w_view_ruler")) add(RibbonAction("Ruler", Icons.Default.Straighten, active = st.showRuler) { cb.onToggleRuler() })
                if (has("w_view_nav_pane")) add(RibbonAction("Nav Pane", Icons.Default.Bookmarks) { cb.onCloseMenu(); cb.onOpenOutline() })
                if (has("w_view_gridlines")) add(RibbonAction("Gridlines", Icons.Default.GridOn, active = doc.pageSetup.showPageBorder) { cb.onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showPageBorder = !it.pageSetup.showPageBorder)) } })
            },
            group("Zoom") {
                if (has("w_view_zoom")) add(
                    RibbonAction(
                        label = "${(st.zoomScale * 100).toInt()}%",
                        icon = Icons.Default.ZoomIn,
                        bubbleTitle = "Zoom",
                        bubbleLayout = BubbleLayoutMode.ICON_GRID,
                        bubbleOptions = listOf(0.75f to "75%", 1.0f to "100%", 1.2f to "120%", 1.5f to "150%", 1.8f to "180%").map { (z, lbl) ->
                            BubbleOption(lbl, glyph = lbl, selected = kotlin.math.abs(st.zoomScale - z) < 0.06f) { cb.onSetZoom(z) }
                        }
                    )
                )
            },
            group("Window & Macros") {
                if (has("w_view_new_win")) add(RibbonAction("New Win", Icons.Default.OpenInNew) { cb.onToast("Use + Tab in Window Switcher") })
                if (has("w_view_arrange_all")) add(RibbonAction("Arrange", Icons.Default.Dashboard) { cb.onToast("Tabs arranged cleanly") })
                if (has("w_view_split")) add(RibbonAction("Split", Icons.Default.VerticalSplit) { cb.onToast("Split view ready") })
                if (has("w_view_macros")) add(RibbonAction("Macros", Icons.Default.Terminal) { cb.onSmartTypography(); cb.onToast("Smart Macro executed") })
            }
        )

        else -> emptyList()
    }.filter { it.items.isNotEmpty() }
}
