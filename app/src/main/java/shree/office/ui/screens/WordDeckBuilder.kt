package shree.office.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.unit.dp
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.OfficeTokens

// Builds the exact WorkSuite / MS Office 365 two-tier ribbon deck for Word / Writer
fun buildWordDeckGroups(
    tabName: String,
    config: SuiteRibbonConfig,
    st: WordRibbonStateSnapshot,
    cb: WordRibbonCallbacks
): List<RibbonDeckGroup> {
    fun has(id: String): Boolean = config.isToolIdActive(id, RibbonRegistry.WORD_TREE)
    val style = st.activeBlock?.style ?: TextFormatStyle()
    val doc = st.doc

    return when (tabName) {
        "Home" -> listOfNotNull(
            RibbonDeckGroup(
                name = "Clipboard",
                slots = buildList {
                    if (has("w_home_paste")) add(RibbonDeckSlot.Hero(RibbonAction("Paste", Icons.Default.ContentPaste) { cb.onPasteBlock() }))
                    val mini = buildList {
                        if (has("w_home_cut")) add(RibbonCellControl.MiniAction(RibbonAction("Cut", Icons.Default.ContentCut) { cb.onCutBlock() }))
                        if (has("w_home_copy")) add(RibbonCellControl.MiniAction(RibbonAction("Copy", Icons.Default.ContentCopy) { cb.onCopyBlock() }))
                        if (has("w_home_painter")) add(RibbonCellControl.MiniAction(RibbonAction("Painter", Icons.Default.FormatPaint, active = st.copiedStyleActive) { cb.onTogglePainter() }))
                    }
                    if (mini.isNotEmpty()) add(RibbonDeckSlot.TripleList(mini))
                }
            ).takeIf { it.slots.isNotEmpty() },

            RibbonDeckGroup(
                name = "Font",
                slots = listOf(
                    RibbonDeckSlot.DualRow(
                        topRow = buildList {
                            add(
                                RibbonCellControl.TextCombo(
                                    label = style.fontFamily.ifBlank { "Calibri" },
                                    widthDp = 86.dp,
                                    bubbleTitle = "Font Family",
                                    bubbleOptions = listOf("Calibri", "Jakarta", "Merriweather", "JetBrains").map { f ->
                                        BubbleOption(f, selected = style.fontFamily == f) {
                                            cb.onMutateSelected("Font $f") { it.copy(style = it.style.copy(fontFamily = f)) }
                                        }
                                    }
                                )
                            )
                            add(
                                RibbonCellControl.TextCombo(
                                    label = "${style.fontSizeSp.toInt()}",
                                    widthDp = 44.dp,
                                    bubbleTitle = "Font Size",
                                    bubbleOptions = listOf(10f, 11f, 12f, 14f, 16f, 18f, 22f, 28f, 36f).map { sz ->
                                        BubbleOption("${sz.toInt()}pt", selected = style.fontSizeSp.toInt() == sz.toInt()) {
                                            cb.onMutateSelected(null) { it.copy(style = it.style.copy(fontSizeSp = sz)) }
                                        }
                                    }
                                )
                            )
                            add(RibbonCellControl.IconBtn(RibbonAction("Grow", glyph = "A⁺") { cb.onMutateSelected(null) { it.copy(style = it.style.copy(fontSizeSp = (it.style.fontSizeSp + 1f).coerceAtMost(48f))) } }))
                            add(RibbonCellControl.IconBtn(RibbonAction("Shrink", glyph = "A⁻") { cb.onMutateSelected(null) { it.copy(style = it.style.copy(fontSizeSp = (it.style.fontSizeSp - 1f).coerceAtLeast(8f))) } }))
                            if (has("w_home_clear_fmt")) add(RibbonCellControl.IconBtn(RibbonAction("Clear", Icons.Default.FormatClear) { cb.onMutateSelected("Cleared format") { it.copy(type = DocBlockType.PARAGRAPH, style = TextFormatStyle()) } }))
                        },
                        bottomRow = buildList {
                            if (has("w_home_bold")) add(RibbonCellControl.IconBtn(RibbonAction("Bold", Icons.Default.FormatBold, active = style.bold) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(bold = !it.style.bold)) } }))
                            if (has("w_home_italic")) add(RibbonCellControl.IconBtn(RibbonAction("Italic", Icons.Default.FormatItalic, active = style.italic) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(italic = !it.style.italic)) } }))
                            if (has("w_home_underline")) add(RibbonCellControl.IconBtn(RibbonAction("Under", Icons.Default.FormatUnderlined, active = style.underline) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(underline = !it.style.underline)) } }))
                            if (has("w_home_strike")) add(RibbonCellControl.IconBtn(RibbonAction("Strike", Icons.Default.FormatStrikethrough, active = style.strikethrough) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(strikethrough = !it.style.strikethrough)) } }))
                            if (has("w_home_subscript")) add(RibbonCellControl.IconBtn(RibbonAction("Sub", glyph = "x₂", active = style.subscript) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(subscript = !it.style.subscript, superscript = false)) } }))
                            if (has("w_home_superscript")) add(RibbonCellControl.IconBtn(RibbonAction("Sup", glyph = "x²", active = style.superscript) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(superscript = !it.style.superscript, subscript = false)) } }))
                            add(RibbonCellControl.MiniDivider)
                            if (has("w_home_highlight")) add(RibbonCellControl.IconBtn(RibbonAction("Highlight", Icons.Default.Highlight) { cb.onOpenColorDialog() }))
                            if (has("w_home_font_color")) add(RibbonCellControl.IconBtn(RibbonAction("Color", Icons.Default.FormatColorText) { cb.onOpenColorDialog() }))
                        }
                    )
                )
            ),

            RibbonDeckGroup(
                name = "Paragraph",
                slots = listOf(
                    RibbonDeckSlot.DualRow(
                        topRow = buildList {
                            if (has("w_home_bullets")) add(RibbonCellControl.IconBtn(RibbonAction("Bullets", Icons.AutoMirrored.Filled.FormatListBulleted, active = st.activeBlock?.type == DocBlockType.BULLET) { cb.onMutateSelected(null) { it.copy(type = if (it.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET) } }))
                            if (has("w_home_numbering")) add(RibbonCellControl.IconBtn(RibbonAction("Number", Icons.Default.FormatListNumbered, active = st.activeBlock?.type == DocBlockType.NUMBERED) { cb.onMutateSelected(null) { it.copy(type = if (it.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED) } }))
                            if (has("w_home_multilevel")) add(RibbonCellControl.IconBtn(RibbonAction("Indent", Icons.AutoMirrored.Filled.FormatIndentIncrease, active = style.indentLevel > 0) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(indentLevel = (it.style.indentLevel + 1) % 5)) } }))
                            add(RibbonCellControl.MiniDivider)
                            if (has("w_home_sort")) add(RibbonCellControl.IconBtn(RibbonAction("Sort", Icons.Default.SortByAlpha) { cb.onSortBlocks() }))
                            if (has("w_home_marks")) add(RibbonCellControl.IconBtn(RibbonAction("Marks", glyph = "¶", active = st.showFormattingMarks) { cb.onToggleMarks() }))
                        },
                        bottomRow = buildList {
                            if (has("w_home_align")) {
                                add(RibbonCellControl.IconBtn(RibbonAction("Left", Icons.AutoMirrored.Filled.FormatAlignLeft, active = style.align == HorizontalAlign.LEFT) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(align = HorizontalAlign.LEFT)) } }))
                                add(RibbonCellControl.IconBtn(RibbonAction("Center", Icons.Default.FormatAlignCenter, active = style.align == HorizontalAlign.CENTER) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(align = HorizontalAlign.CENTER)) } }))
                                add(RibbonCellControl.IconBtn(RibbonAction("Right", Icons.AutoMirrored.Filled.FormatAlignRight, active = style.align == HorizontalAlign.RIGHT) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(align = HorizontalAlign.RIGHT)) } }))
                                add(RibbonCellControl.IconBtn(RibbonAction("Justify", Icons.Default.FormatAlignJustify, active = style.align == HorizontalAlign.JUSTIFY) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(align = HorizontalAlign.JUSTIFY)) } }))
                            }
                            if (has("w_home_line_spacing")) {
                                add(RibbonCellControl.MiniDivider)
                                add(
                                    RibbonCellControl.IconBtn(
                                        RibbonAction(
                                            label = "Spacing",
                                            icon = Icons.Default.FormatLineSpacing,
                                            bubbleTitle = "Line Spacing",
                                            bubbleOptions = listOf(1.0f to "Single", 1.15f to "Default", 1.5f to "1.5x", 2.0f to "Double").map { (sp, sub) ->
                                                BubbleOption("${sp}x", sub, selected = kotlin.math.abs(style.lineSpacing - sp) < 0.05f) {
                                                    cb.onMutateSelected(null) { it.copy(style = it.style.copy(lineSpacing = sp)) }
                                                }
                                            }
                                        )
                                    )
                                )
                            }
                            if (has("w_home_borders")) add(RibbonCellControl.IconBtn(RibbonAction("Border", Icons.Default.BorderOuter, active = style.paragraphBorder) { cb.onMutateSelected(null) { it.copy(style = it.style.copy(paragraphBorder = !it.style.paragraphBorder)) } }))
                        }
                    )
                )
            ),

            RibbonDeckGroup(
                name = "Styles & AI",
                slots = buildList {
                    if (has("w_home_style_normal")) add(RibbonDeckSlot.Hero(RibbonAction("Normal", glyph = "Aa", active = st.activeBlock?.type == DocBlockType.PARAGRAPH) { cb.onMutateSelected(null) { it.copy(type = DocBlockType.PARAGRAPH, style = it.style.copy(fontFamily = "Calibri", fontSizeSp = 11f, lineSpacing = 1.15f, bold = false, italic = false)) } }))
                    if (has("w_home_style_h1")) add(RibbonDeckSlot.Hero(RibbonAction("H1", glyph = "H1", active = st.activeBlock?.type == DocBlockType.HEADING_1) { cb.onMutateSelected("Heading 1") { it.copy(type = DocBlockType.HEADING_1, style = it.style.copy(fontSizeSp = 16f, bold = true)) } }))
                    if (has("w_home_style_h2")) add(RibbonDeckSlot.Hero(RibbonAction("H2", glyph = "H2", active = st.activeBlock?.type == DocBlockType.HEADING_2) { cb.onMutateSelected("Heading 2") { it.copy(type = DocBlockType.HEADING_2, style = it.style.copy(fontSizeSp = 13f, bold = true)) } }))
                    if (has("w_home_style_title")) add(RibbonDeckSlot.Hero(RibbonAction("Title", glyph = "Tt", active = st.activeBlock?.type == DocBlockType.TITLE) { cb.onMutateSelected("Title") { it.copy(type = DocBlockType.TITLE, style = it.style.copy(fontSizeSp = 24f, bold = true)) } }))
                    add(RibbonDeckSlot.Hero(RibbonAction("AI\nCopilot", Icons.Default.AutoAwesome, accent = OfficeTokens.AccentCyan) { cb.onOpenAiCopilot() }))
                }
            )
        )

        "Insert" -> listOf(
            RibbonDeckGroup(
                "Pages",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Blank\nPage", Icons.AutoMirrored.Filled.NoteAdd) { cb.onInsertBlock(DocBlock(type = DocBlockType.PAGE_BREAK), "Blank page"); cb.onInsertBlock(DocBlock(type = DocBlockType.PARAGRAPH, text = ""), null) }),
                    RibbonDeckSlot.Hero(RibbonAction("Page\nBreak", Icons.Default.InsertPageBreak) { cb.onInsertBlock(DocBlock(type = DocBlockType.PAGE_BREAK), "Page break") }),
                    RibbonDeckSlot.Hero(RibbonAction("Cover", Icons.Default.AutoStories) { cb.onOpenCoverPage() })
                )
            ),
            RibbonDeckGroup(
                "Tables & Media",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Table", Icons.Default.TableChart) { cb.onOpenTableDialog() }),
                    RibbonDeckSlot.Hero(RibbonAction("Picture", Icons.Default.Image) { cb.onPickImage() }),
                    RibbonDeckSlot.Hero(RibbonAction("Link", Icons.Default.Link) { cb.onOpenHyperlink() })
                )
            ),
            RibbonDeckGroup(
                "Text & Elements",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Text\nBox", Icons.Default.CheckBoxOutlineBlank) { cb.onInsertBlock(DocBlock(type = DocBlockType.TEXT_BOX, text = "Text box note...", style = TextFormatStyle(paragraphBorder = true, paragraphShadingHex = "#DBEAFE")), "Text box") }),
                    RibbonDeckSlot.Hero(RibbonAction("Sign", Icons.Default.Draw) { cb.onOpenSignature() }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Equation", Icons.Default.Functions) { cb.onOpenEquation() }),
                            RibbonCellControl.MiniAction(RibbonAction("Symbols", Icons.Default.EmojiSymbols) { cb.onOpenSymbols() }),
                            RibbonCellControl.MiniAction(RibbonAction("Date/Time", Icons.Default.CalendarToday) { cb.onInsertDateTime() })
                        )
                    )
                )
            )
        )

        "Draw" -> listOf(
            RibbonDeckGroup(
                "Drawing Tools",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Select\nText", Icons.Default.TouchApp, active = !st.drawModeActive) { if (st.drawModeActive) cb.onToggleDrawMode() }),
                    RibbonDeckSlot.Hero(RibbonAction("Pen\nBlue", Icons.Default.Draw, accent = OfficeTokens.DocBlue, active = st.drawModeActive) { if (!st.drawModeActive) cb.onToggleDrawMode(); cb.onSetInkTool("#185ABD", false, false) }),
                    RibbonDeckSlot.Hero(RibbonAction("Pen\nBlack", Icons.Default.Edit) { if (!st.drawModeActive) cb.onToggleDrawMode(); cb.onSetInkTool("#111827", false, false) }),
                    RibbonDeckSlot.Hero(RibbonAction("Pen\nRed", Icons.Default.Create, accent = OfficeTokens.DangerRed) { if (!st.drawModeActive) cb.onToggleDrawMode(); cb.onSetInkTool("#DC2626", false, false) }),
                    RibbonDeckSlot.Hero(RibbonAction("High-\nlight", Icons.Default.Highlight, accent = OfficeTokens.FolderAmber) { if (!st.drawModeActive) cb.onToggleDrawMode(); cb.onSetInkTool("#FACC15", true, false) }),
                    RibbonDeckSlot.Hero(RibbonAction("Eraser", Icons.Default.CleaningServices) { if (!st.drawModeActive) cb.onToggleDrawMode(); cb.onSetInkTool("#000000", false, true) })
                )
            ),
            RibbonDeckGroup(
                "History",
                listOf(
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Undo Ink", Icons.Default.History) { cb.onUndoInk() }),
                            RibbonCellControl.MiniAction(RibbonAction("Clear Ink", Icons.Default.DeleteSweep, accent = OfficeTokens.DangerRed) { cb.onClearInk() })
                        )
                    )
                )
            )
        )

        "Review" -> listOf(
            RibbonDeckGroup(
                "Proofing & AI",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Spelling", Icons.Default.Spellcheck) { cb.onOpenProofing() }),
                    RibbonDeckSlot.Hero(RibbonAction("Read\nAloud", Icons.AutoMirrored.Filled.VolumeUp) { cb.onSpeakAll() }),
                    RibbonDeckSlot.Hero(RibbonAction("AI\nCopilot", Icons.Default.AutoAwesome, accent = OfficeTokens.AccentCyan) { cb.onOpenAiCopilot() }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Word Count", Icons.Default.Analytics) { cb.onOpenWordCount() }),
                            RibbonCellControl.MiniAction(RibbonAction("Thesaurus", Icons.AutoMirrored.Filled.MenuBook) { cb.onOpenAiCopilot() }),
                            RibbonCellControl.MiniAction(RibbonAction("Translate", Icons.Default.Translate) { cb.onOpenAiCopilot() })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                "Comments & Tracking",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Comment", Icons.Default.AddComment) { cb.onOpenComments() }),
                    RibbonDeckSlot.Hero(RibbonAction("Track\nChanges", Icons.Default.History, active = doc.trackChangesEnabled) { cb.onOpenTrackChanges() }),
                    RibbonDeckSlot.Hero(RibbonAction(if (doc.isReadOnly) "Unlock" else "Protect", Icons.Default.Lock, accent = OfficeTokens.FolderAmber, active = doc.isReadOnly) { cb.onToggleRestrict() })
                )
            )
        )

        else -> buildWordRibbonGroups(tabName, config, st, cb).toAutoDeckGroups()
    }
}
