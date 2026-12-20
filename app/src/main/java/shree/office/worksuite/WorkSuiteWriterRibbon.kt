package shree.office.worksuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderAll
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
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
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material.icons.outlined.ZoomIn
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.PaperTheme
import shree.office.model.TextFormatStyle

// Complete Desktop Document Ribbon with nested drill-down sub-menus and master command index
@Composable
fun WsWriterWordRibbon(
    tab: WsWriterRibbonTab,
    doc: DocDocument,
    activeBlock: DocBlock,
    viewMode: WsWriterViewMode,
    showRuler: Boolean,
    showFormattingMarks: Boolean,
    drawKind: WsWriterDrawKind,
    drawColorHex: String,
    drawWidthPt: Float,
    hasFormatPainter: Boolean,
    onUpdateBlockStyle: (TextFormatStyle.() -> TextFormatStyle) -> Unit,
    onApplyBlockType: (DocBlockType) -> Unit,
    onClearFormatting: () -> Unit,
    onChangeCase: (WsChangeCaseMode) -> Unit,
    onClipboard: (String) -> Unit,
    onParagraphTool: (WsParagraphToolAction) -> Unit,
    onSortParagraphs: (Boolean) -> Unit,
    onToggleRuler: () -> Unit,
    onToggleFormattingMarks: () -> Unit,
    onSetViewMode: (WsWriterViewMode) -> Unit,
    onSetZoom: (Int) -> Unit,
    onOpenDialog: (String) -> Unit,
    onPickPicture: () -> Unit,
    onInsertBlock: (DocBlockType, String) -> Unit,
    onInsertField: (String) -> Unit,
    onInsertShapeBadge: (String) -> Unit,
    onSelectDrawKind: (WsWriterDrawKind) -> Unit,
    onSelectDrawColor: (String) -> Unit,
    onSelectDrawWidth: (Float) -> Unit,
    onClearInk: () -> Unit,
    onApplyTheme: (WsWriterThemePreset) -> Unit,
    onApplyStyleSet: (WsWriterStyleSet) -> Unit,
    onApplyMarginPreset: (String) -> Unit,
    onSetOrientation: (Boolean) -> Unit,
    onSetPaperSize: (String) -> Unit,
    onSetColumns: (Int) -> Unit,
    onToggleLineNumbers: () -> Unit,
    onTogglePageBorder: () -> Unit,
    onSetPaperTheme: (PaperTheme) -> Unit,
    onMoveActiveBlock: (Int) -> Unit,
    onDuplicateActiveBlock: () -> Unit,
    onDeleteActiveBlock: () -> Unit,
    onToggleTrackChanges: () -> Unit,
    onToggleReadOnly: () -> Unit,
    onStartVoiceDictation: () -> Unit,
    onReadAloud: () -> Unit,
    onInsertToc: () -> Unit,
    onOpenMasterCommands: () -> Unit = {}
) {
    val p = LocalWsPalette.current
    var openMenu by remember(tab) { mutableStateOf<String?>(null) }
    var paraSubPage by remember(openMenu) { mutableStateOf("ROOT") }
    val st = activeBlock.style

    WsRibbonCard {
        when (tab) {
            WsWriterRibbonTab.HOME -> {
                // 1. Clipboard
                WsRibbonLargeBtn(
                    label = "Clipboard", icon = Icons.Outlined.ContentPaste, hasDropdown = true,
                    active = hasFormatPainter, activeTint = p.writerPillBg,
                    expanded = openMenu == "clip", onDismiss = { openMenu = null }, onClick = { openMenu = "clip" },
                    menuContent = { d ->
                        WsMenuItem("Paste", { onClipboard("PASTE"); d() })
                        WsMenuItem("Paste Plain Text", { onClipboard("PASTE_PLAIN"); d() })
                        WsMenuItem("Cut Paragraph", { onClipboard("CUT"); d() })
                        WsMenuItem("Copy Paragraph", { onClipboard("COPY"); d() })
                        WsMenuItem(if (hasFormatPainter) "Apply Format Painter" else "Format Painter (Copy Style)", { onClipboard("FORMAT_PAINTER"); d() }, selected = hasFormatPainter)
                        HorizontalDivider(color = p.divider)
                        WsMenuItem("Duplicate Paragraph", { onDuplicateActiveBlock(); d() })
                    }
                )
                WsRibbonDivider()

                // 2. Font (Desktop Floating Mini-Panel)
                WsRibbonLargeBtn(
                    label = "Font", icon = Icons.Outlined.Title, hasDropdown = true,
                    expanded = openMenu == "font", onDismiss = { openMenu = null }, onClick = { openMenu = "font" },
                    menuContent = { d ->
                        Column(
                            modifier = Modifier.width(280.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Font Formatting", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                            // Family selector chips (brand-free open display labels)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("Sans" to "Calibri", "Serif" to "Georgia", "Classic" to "Times New Roman", "Mono" to "Courier New").forEach { (disp, fam) ->
                                    val sel = st.fontFamily.equals(fam, true)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (sel) p.writerPillBg else p.inputBg)
                                            .border(0.7.dp, if (sel) p.writerBlue else p.divider, RoundedCornerShape(6.dp))
                                            .clickable { onUpdateBlockStyle { copy(fontFamily = fam) } }
                                            .padding(vertical = 5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(disp, fontSize = 10.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.writerBlue else p.textPrimary, maxLines = 1)
                                    }
                                }
                            }
                            // Size controls
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Size:", fontSize = 11.sp, color = p.textSecondary)
                                listOf(9f, 10f, 11f, 12f, 14f, 16f, 18f, 22f).forEach { sz ->
                                    val sel = st.fontSizeSp.toInt() == sz.toInt()
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (sel) p.writerBlue else p.inputBg)
                                            .clickable { onUpdateBlockStyle { copy(fontSizeSp = sz) } }
                                            .padding(horizontal = 5.dp, vertical = 4.dp)
                                    ) {
                                        Text("${sz.toInt()}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (sel) Color.White else p.textPrimary)
                                    }
                                }
                            }
                            // B I U S Sub Sup AA Row
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                FontToggleChip("B", st.bold, bold = true) { onUpdateBlockStyle { copy(bold = !bold) } }
                                FontToggleChip("I", st.italic, italic = true) { onUpdateBlockStyle { copy(italic = !italic) } }
                                FontToggleChip("U", st.underline, underline = true) { onUpdateBlockStyle { copy(underline = !underline) } }
                                FontToggleChip("S", st.strikethrough, strike = true) { onUpdateBlockStyle { copy(strikethrough = !strikethrough) } }
                                FontToggleChip("x₂", st.subscript) { onUpdateBlockStyle { copy(subscript = !subscript, superscript = false) } }
                                FontToggleChip("x²", st.superscript) { onUpdateBlockStyle { copy(superscript = !superscript, subscript = false) } }
                                FontToggleChip("AA", st.allCaps) { onUpdateBlockStyle { copy(allCaps = !allCaps) } }
                            }
                            // Highlight Strip
                            Text("Highlight", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                WsWriterHighlightColors.forEach { hc ->
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (hc.hex.isEmpty()) p.surfaceBg else hc.color)
                                            .border(if (st.highlightColorHex == hc.hex) 1.6.dp else 0.7.dp, if (st.highlightColorHex == hc.hex) p.writerBlue else p.strongDivider, RoundedCornerShape(4.dp))
                                            .clickable { onUpdateBlockStyle { copy(highlightColorHex = hc.hex) } },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (hc.hex.isEmpty()) Text("×", fontSize = 11.sp, color = p.textMuted)
                                    }
                                }
                            }
                            // Font Color Strip
                            Text("Font Color", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                WsWriterInkColors.take(8).forEach { ic ->
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(ic.color)
                                            .border(if (st.textColorHex == ic.hex) 2.dp else 0.6.dp, if (st.textColorHex == ic.hex) p.writerBlue else p.strongDivider, CircleShape)
                                            .clickable { onUpdateBlockStyle { copy(textColorHex = ic.hex) } }
                                    )
                                }
                            }
                            HorizontalDivider(color = p.divider)
                            // Change Case & Clear
                            Text("Change Case", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                WsChangeCaseMode.entries.forEach { cm ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(p.inputBg)
                                            .border(0.6.dp, p.divider, RoundedCornerShape(5.dp))
                                            .clickable { onChangeCase(cm); d() }
                                            .padding(horizontal = 5.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            when (cm) {
                                                WsChangeCaseMode.SENTENCE -> "Aa."
                                                WsChangeCaseMode.LOWER -> "aa"
                                                WsChangeCaseMode.UPPER -> "AA"
                                                WsChangeCaseMode.CAPITALIZE -> "Aa Bb"
                                                WsChangeCaseMode.TOGGLE -> "aA"
                                            },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = p.textPrimary
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable { onClearFormatting(); d() }.padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.AutoFixHigh, null, tint = p.writerBlue, modifier = Modifier.size(15.dp))
                                Text("Clear All Formatting", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.writerBlue)
                            }
                        }
                    }
                )
                WsRibbonDivider()

                // 3. Paragraph
                WsRibbonLargeBtn(
                    label = "Paragraph", icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, hasDropdown = true,
                    expanded = openMenu == "para", onDismiss = { openMenu = null }, onClick = { openMenu = "para"; paraSubPage = "ROOT" },
                    menuContent = { d ->
                        when (paraSubPage) {
                            "SPACING" -> {
                                Column(Modifier.width(245.dp)) {
                                    WsNestedMenuHeader("Line & Paragraph Spacing") { paraSubPage = "ROOT" }
                                    listOf(1.0f to "1.0 (Single)", 1.15f to "1.15 (Default)", 1.5f to "1.5 (Medium)", 2.0f to "2.0 (Double)").forEach { (valSp, lbl) ->
                                        WsMenuItem(lbl, { onUpdateBlockStyle { copy(lineSpacing = valSp) }; d() }, selected = kotlin.math.abs(st.lineSpacing - valSp) < 0.05f)
                                    }
                                    HorizontalDivider(color = p.divider)
                                    WsMenuItem("Add Space After (+6 dp)", { onUpdateBlockStyle { copy(spaceAfterDp = (spaceAfterDp + 6).coerceAtMost(36)) }; d() })
                                    WsMenuItem("Remove Space After", { onUpdateBlockStyle { copy(spaceAfterDp = 0) }; d() })
                                    WsMenuItem("Indents & Spacing Options...", { onOpenDialog("PARAGRAPH_OPTIONS"); d() })
                                }
                            }
                            "BORDERS" -> {
                                Column(Modifier.width(245.dp)) {
                                    WsNestedMenuHeader("Borders, Shading & Sort") { paraSubPage = "ROOT" }
                                    WsMenuItem("Toggle Paragraph Border", { onUpdateBlockStyle { copy(paragraphBorder = !paragraphBorder) }; d() }, selected = st.paragraphBorder)
                                    WsMenuItem("Toggle Shading Tint", { onUpdateBlockStyle { copy(paragraphShadingHex = if (paragraphShadingHex.isNotBlank()) "" else "#EEF2FF") }; d() }, selected = st.paragraphShadingHex.isNotBlank())
                                    WsMenuItem("Toggle Page Border", { onTogglePageBorder(); d() }, selected = doc.pageSetup.showPageBorder)
                                    HorizontalDivider(color = p.divider)
                                    WsMenuItem("Sort Paragraphs A → Z", { onSortParagraphs(true); d() })
                                    WsMenuItem("Sort Paragraphs Z → A", { onSortParagraphs(false); d() })
                                }
                            }
                            else -> {
                                Column(
                                    modifier = Modifier.width(260.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text("Lists & Indents", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        MiniIconToggle(Icons.AutoMirrored.Outlined.FormatListBulleted, activeBlock.type == DocBlockType.BULLET) { onApplyBlockType(if (activeBlock.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET) }
                                        MiniIconToggle(Icons.Outlined.FormatListNumbered, activeBlock.type == DocBlockType.NUMBERED) { onApplyBlockType(if (activeBlock.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED) }
                                        MiniIconToggle(Icons.Outlined.CheckBox, activeBlock.type == DocBlockType.CHECKLIST) { onApplyBlockType(if (activeBlock.type == DocBlockType.CHECKLIST) DocBlockType.PARAGRAPH else DocBlockType.CHECKLIST) }
                                        MiniIconToggle(Icons.AutoMirrored.Outlined.FormatIndentDecrease, false) { onUpdateBlockStyle { copy(indentLevel = (indentLevel - 1).coerceAtLeast(0)) } }
                                        MiniIconToggle(Icons.AutoMirrored.Outlined.FormatIndentIncrease, false) { onUpdateBlockStyle { copy(indentLevel = (indentLevel + 1).coerceAtMost(6)) } }
                                    }
                                    Text("Alignment", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        MiniIconToggle(Icons.AutoMirrored.Outlined.FormatAlignLeft, st.align == HorizontalAlign.LEFT) { onUpdateBlockStyle { copy(align = HorizontalAlign.LEFT) } }
                                        MiniIconToggle(Icons.Outlined.FormatAlignCenter, st.align == HorizontalAlign.CENTER) { onUpdateBlockStyle { copy(align = HorizontalAlign.CENTER) } }
                                        MiniIconToggle(Icons.AutoMirrored.Outlined.FormatAlignRight, st.align == HorizontalAlign.RIGHT) { onUpdateBlockStyle { copy(align = HorizontalAlign.RIGHT) } }
                                        MiniIconToggle(Icons.Outlined.FormatAlignJustify, st.align == HorizontalAlign.JUSTIFY) { onUpdateBlockStyle { copy(align = HorizontalAlign.JUSTIFY) } }
                                    }
                                    HorizontalDivider(color = p.divider)
                                    WsMenuItem("Line & Paragraph Spacing  ▸", { paraSubPage = "SPACING" })
                                    WsMenuItem("Borders, Shading & Sort  ▸", { paraSubPage = "BORDERS" })
                                    WsMenuItem(if (showFormattingMarks) "Hide Formatting Marks (¶)" else "Show Formatting Marks (¶)", { onToggleFormattingMarks(); d() }, selected = showFormattingMarks)
                                    WsMenuItem("Indents & Spacing Options...", { onOpenDialog("PARAGRAPH_OPTIONS"); d() })
                                }
                            }
                        }
                    }
                )

                // 4. Paragraph Tools (All 12 exact video commands!)
                WsRibbonLargeBtn(
                    label = "Paragraph\nTools", icon = Icons.Outlined.MoreHoriz, hasDropdown = true,
                    expanded = openMenu == "ptools", onDismiss = { openMenu = null }, onClick = { openMenu = "ptools" },
                    menuContent = { d ->
                        WsParagraphToolAction.entries.forEachIndexed { idx, act ->
                            if (idx == 9) HorizontalDivider(color = p.divider)
                            WsMenuItem(act.label, { onParagraphTool(act); d() })
                        }
                    }
                )
                WsRibbonDivider()

                // 5. Styles Gallery
                WsRibbonLargeBtn(
                    label = "Styles", icon = Icons.Outlined.TextFields, hasDropdown = true,
                    expanded = openMenu == "styles", onDismiss = { openMenu = null }, onClick = { openMenu = "styles" },
                    menuContent = { d ->
                        listOf(
                            DocBlockType.PARAGRAPH to "Normal — Body text",
                            DocBlockType.TITLE to "Title — Document heading",
                            DocBlockType.SUBTITLE to "Subtitle — Secondary header",
                            DocBlockType.HEADING_1 to "Heading 1 — Section",
                            DocBlockType.HEADING_2 to "Heading 2 — Subsection",
                            DocBlockType.HEADING_3 to "Heading 3 — Minor",
                            DocBlockType.QUOTE to "Quote — Editorial block",
                            DocBlockType.CALLOUT to "Callout — Highlight box",
                            DocBlockType.CODE_BLOCK to "Code — Monospace block",
                            DocBlockType.FOOTNOTE to "Footnote — Small note",
                            DocBlockType.SIGNATURE to "Signature — Sign-off block"
                        ).forEach { (bt, lbl) ->
                            WsMenuItem(lbl, { onApplyBlockType(bt); d() }, selected = activeBlock.type == bt)
                        }
                    }
                )
                WsRibbonDivider()

                // 6. Editing (Find, Replace, Go To, Select) + All Commands Master Tree
                WsRibbonLargeBtn(
                    label = "Editing", icon = Icons.Outlined.Search, hasDropdown = true,
                    expanded = openMenu == "editing", onDismiss = { openMenu = null }, onClick = { openMenu = "editing" },
                    menuContent = { d ->
                        WsMenuItem("Find...", { onOpenDialog("FIND"); d() })
                        WsMenuItem("Replace...", { onOpenDialog("REPLACE"); d() })
                        WsMenuItem("Go To Page...", { onOpenDialog("GOTO"); d() })
                        HorizontalDivider(color = p.divider)
                        WsMenuItem("Navigation Pane (Outline)", { onOpenDialog("NAV_PANE"); d() })
                        WsMenuItem("Statistics & Editor...", { onOpenDialog("EDITOR"); d() })
                        WsMenuItem("Browse All Commands...", { onOpenMasterCommands(); d() })
                    }
                )
                WsRibbonLargeBtn("Voice", icon = Icons.Outlined.Mic, onClick = onStartVoiceDictation)
                WsRibbonLargeBtn("Editor", icon = Icons.Outlined.Spellcheck, onClick = { onOpenDialog("EDITOR") })
                WsRibbonLargeBtn("All\nCommands", icon = Icons.AutoMirrored.Outlined.MenuBook, onClick = onOpenMasterCommands)
            }

            WsWriterRibbonTab.INSERT -> {
                WsRibbonLargeBtn(
                    "Pages", icon = Icons.AutoMirrored.Outlined.NoteAdd, hasDropdown = true,
                    expanded = openMenu == "pages", onDismiss = { openMenu = null }, onClick = { openMenu = "pages" },
                    menuContent = { d ->
                        WsMenuItem("Cover Page", { onInsertBlock(DocBlockType.TITLE, "DOCUMENT TITLE\nSubtitle • Author • Date"); d() })
                        WsMenuItem("Blank Page", { onInsertBlock(DocBlockType.PAGE_BREAK, ""); onInsertBlock(DocBlockType.PARAGRAPH, ""); d() })
                        WsMenuItem("Page Break", { onInsertBlock(DocBlockType.PAGE_BREAK, ""); d() })
                    }
                )
                WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = { onOpenDialog("INSERT_TABLE") })
                WsRibbonDivider()
                WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = onPickPicture)
                WsRibbonLargeBtn(
                    "Shapes", icon = Icons.Outlined.Category, hasDropdown = true,
                    expanded = openMenu == "shapes", onDismiss = { openMenu = null }, onClick = { openMenu = "shapes" },
                    menuContent = { d ->
                        listOf("Notice Box", "Warning Callout", "Key Takeaway", "Approval Stamp", "Action Item").forEach { sh ->
                            WsMenuItem(sh, { onInsertShapeBadge(sh); d() })
                        }
                    }
                )
                WsRibbonLargeBtn(
                    "Icons", icon = Icons.Outlined.GridOn, hasDropdown = true,
                    expanded = openMenu == "icons", onDismiss = { openMenu = null }, onClick = { openMenu = "icons" },
                    menuContent = { d ->
                        listOf("✓ Verified", "★ Priority", "⚑ Milestone", "⚠ Caution", "✉ Contact", "☎ Phone", "📍 Location", "📅 Date").forEach { ic ->
                            WsMenuItem(ic, { onInsertField(ic); d() })
                        }
                    }
                )
                WsRibbonDivider()
                WsRibbonLargeBtn("Link", icon = Icons.Outlined.Link, onClick = { onOpenDialog("HYPERLINK") })
                WsRibbonLargeBtn("Comment", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { onOpenDialog("ADD_COMMENT") })
                WsRibbonLargeBtn("Header &\nFooter", icon = Icons.Outlined.TableRows, onClick = { onOpenDialog("HEADER_FOOTER") })
                WsRibbonDivider()
                WsRibbonLargeBtn(
                    "Text", icon = Icons.Outlined.TextFields, hasDropdown = true,
                    expanded = openMenu == "text", onDismiss = { openMenu = null }, onClick = { openMenu = "text" },
                    menuContent = { d ->
                        WsMenuItem("Text Box / Callout", { onInsertBlock(DocBlockType.TEXT_BOX, "Note: Add highlight text here."); d() })
                        WsMenuItem("Styled Banner...", { onOpenDialog("WORDART"); d() })
                        WsMenuItem("Drop Cap (Toggle)", { onUpdateBlockStyle { copy(dropCap = !dropCap) }; d() }, selected = st.dropCap)
                        WsMenuItem("Signature Line", { onInsertBlock(DocBlockType.SIGNATURE, "Yours faithfully,\n\n______________________\nName & Designation"); d() })
                        HorizontalDivider(color = p.divider)
                        WsMenuItem("Insert Date", { onInsertField("DATE"); d() })
                        WsMenuItem("Insert Date (Long)", { onInsertField("DATE_LONG"); d() })
                        WsMenuItem("Insert Time", { onInsertField("TIME"); d() })
                        WsMenuItem("Insert Document Title", { onInsertField("TITLE"); d() })
                        WsMenuItem("Insert Word Count", { onInsertField("WORDS"); d() })
                    }
                )
                WsRibbonLargeBtn("Equation", icon = Icons.Outlined.Functions, onClick = { onOpenDialog("EQUATION") })
                WsRibbonLargeBtn("Symbol", icon = Icons.AutoMirrored.Outlined.TextSnippet, onClick = { onOpenDialog("SYMBOL") })
            }

            WsWriterRibbonTab.DRAW -> {
                WsRibbonLargeBtn("Select", icon = Icons.Outlined.NearMe, active = drawKind == WsWriterDrawKind.SELECT, onClick = { onSelectDrawKind(WsWriterDrawKind.SELECT) })
                WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, active = drawKind == WsWriterDrawKind.ERASER, onClick = { onSelectDrawKind(WsWriterDrawKind.ERASER) })
                WsRibbonDivider()
                WsRibbonLargeBtn("Pen", customIcon = { WsPenNibIcon(hexToColor(drawColorHex) ?: Color(0xFF185ABD)) }, active = drawKind == WsWriterDrawKind.PEN, onClick = { onSelectDrawKind(WsWriterDrawKind.PEN) })
                WsRibbonLargeBtn("Pencil", customIcon = { WsPenNibIcon(Color(0xFF475569)) }, active = drawKind == WsWriterDrawKind.PENCIL, onClick = { onSelectDrawKind(WsWriterDrawKind.PENCIL) })
                WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, active = drawKind == WsWriterDrawKind.HIGHLIGHTER, onClick = { onSelectDrawKind(WsWriterDrawKind.HIGHLIGHTER) })
                WsRibbonDivider()
                WsRibbonLargeBtn(
                    "Ink Color", icon = Icons.Outlined.Palette, hasDropdown = true,
                    expanded = openMenu == "inkcolor", onDismiss = { openMenu = null }, onClick = { openMenu = "inkcolor" },
                    menuContent = { d ->
                        WsWriterInkColors.filter { it.hex.isNotEmpty() }.forEach { ic ->
                            WsMenuItem(
                                ic.name,
                                { onSelectDrawColor(ic.hex); d() },
                                leading = { Box(Modifier.size(14.dp).clip(CircleShape).background(ic.color)) },
                                selected = drawColorHex == ic.hex
                            )
                        }
                    }
                )
                WsRibbonLargeBtn(
                    "Thickness", icon = Icons.Outlined.Straighten, hasDropdown = true,
                    expanded = openMenu == "inkw", onDismiss = { openMenu = null }, onClick = { openMenu = "inkw" },
                    menuContent = { d ->
                        listOf(0.8f to "0.5 pt (Fine)", 1.6f to "1 pt", 2.6f to "2 pt (Medium)", 3.8f to "3 pt", 5.5f to "5 pt (Bold)").forEach { (w, lbl) ->
                            WsMenuItem(lbl, { onSelectDrawWidth(w); d() }, selected = kotlin.math.abs(drawWidthPt - w) < 0.2f)
                        }
                    }
                )
                WsRibbonLargeBtn("Clear\nInk", icon = Icons.Outlined.DeleteOutline, onClick = onClearInk)
            }

            WsWriterRibbonTab.DESIGN -> {
                WsRibbonLargeBtn(
                    "Themes", icon = Icons.Outlined.Palette, hasDropdown = true,
                    expanded = openMenu == "themes", onDismiss = { openMenu = null }, onClick = { openMenu = "themes" },
                    menuContent = { d ->
                        WsWriterThemes.forEach { preset ->
                            WsMenuItem(preset.name, { onApplyTheme(preset); d() }, leading = { WsThemeGridIcon(preset.swatches, 18.dp) })
                        }
                    }
                )
                WsRibbonLargeBtn(
                    "Style\nSets", icon = Icons.Outlined.FormatSize, hasDropdown = true,
                    expanded = openMenu == "stylesets", onDismiss = { openMenu = null }, onClick = { openMenu = "stylesets" },
                    menuContent = { d ->
                        WsWriterStyleSets.forEach { ss ->
                            WsMenuItem(ss.name, { onApplyStyleSet(ss); d() })
                        }
                    }
                )
                WsRibbonDivider()
                WsRibbonLargeBtn("Watermark", icon = Icons.Outlined.GridOn, onClick = { onOpenDialog("WATERMARK") })
                WsRibbonLargeBtn(
                    "Page\nColor", icon = Icons.Outlined.FormatColorFill, hasDropdown = true,
                    expanded = openMenu == "pgcolor", onDismiss = { openMenu = null }, onClick = { openMenu = "pgcolor" },
                    menuContent = { d ->
                        PaperTheme.entries.forEach { pt ->
                            WsMenuItem(
                                pt.label,
                                { onSetPaperTheme(pt); d() },
                                leading = { Box(Modifier.size(16.dp).clip(RoundedCornerShape(3.dp)).background(pt.paperBgColor()).border(0.7.dp, p.strongDivider, RoundedCornerShape(3.dp))) },
                                selected = doc.pageSetup.paperTheme == pt
                            )
                        }
                    }
                )
                WsRibbonLargeBtn("Page\nBorders", icon = Icons.Outlined.BorderAll, active = doc.pageSetup.showPageBorder, onClick = onTogglePageBorder)
            }

            WsWriterRibbonTab.LAYOUT -> {
                WsRibbonLargeBtn(
                    "Margins", icon = Icons.Outlined.Margin, hasDropdown = true,
                    expanded = openMenu == "margins", onDismiss = { openMenu = null }, onClick = { openMenu = "margins" },
                    menuContent = { d ->
                        listOf("Normal", "Narrow", "Moderate", "Wide", "Mirrored").forEach { m ->
                            WsMenuItem(m, { onApplyMarginPreset(m); d() })
                        }
                        HorizontalDivider(color = p.divider)
                        WsMenuItem("Custom Margins...", { onOpenDialog("PAGE_SETUP"); d() })
                    }
                )
                WsRibbonLargeBtn(
                    "Orientation", icon = Icons.Outlined.Description, hasDropdown = true,
                    expanded = openMenu == "orient", onDismiss = { openMenu = null }, onClick = { openMenu = "orient" },
                    menuContent = { d ->
                        WsMenuItem("Portrait", { onSetOrientation(false); d() }, selected = !doc.pageSetup.isLandscape)
                        WsMenuItem("Landscape", { onSetOrientation(true); d() }, selected = doc.pageSetup.isLandscape)
                    }
                )
                WsRibbonLargeBtn(
                    "Size", icon = Icons.Outlined.InsertPageBreak, hasDropdown = true,
                    expanded = openMenu == "size", onDismiss = { openMenu = null }, onClick = { openMenu = "size" },
                    menuContent = { d ->
                        WsWriterPaperSpecs.forEach { (sz, dim, _) ->
                            WsMenuItem("$sz  ($dim)", { onSetPaperSize(sz); d() }, selected = doc.pageSetup.paperSize.equals(sz, true))
                        }
                    }
                )
                WsRibbonLargeBtn(
                    "Columns", icon = Icons.Outlined.ViewColumn, hasDropdown = true,
                    expanded = openMenu == "cols", onDismiss = { openMenu = null }, onClick = { openMenu = "cols" },
                    menuContent = { d ->
                        WsMenuItem("One Column", { onSetColumns(1); d() }, selected = doc.pageSetup.columnCount == 1)
                        WsMenuItem("Two Columns", { onSetColumns(2); d() }, selected = doc.pageSetup.columnCount == 2)
                        WsMenuItem("Three Columns", { onSetColumns(3); d() }, selected = doc.pageSetup.columnCount == 3)
                    }
                )
                WsRibbonLargeBtn("Breaks", icon = Icons.Outlined.InsertPageBreak, onClick = { onInsertBlock(DocBlockType.PAGE_BREAK, "") })
                WsRibbonLargeBtn("Line\nNumbers", icon = Icons.AutoMirrored.Outlined.Rule, active = doc.pageSetup.showLineNumbers, onClick = onToggleLineNumbers)
                WsRibbonDivider()
                WsRibbonLargeBtn("Indent &\nSpacing", icon = Icons.Outlined.Tune, onClick = { onOpenDialog("PARAGRAPH_OPTIONS") })
                WsRibbonLargeBtn(
                    "Arrange", icon = Icons.Outlined.GridOn, hasDropdown = true,
                    expanded = openMenu == "arrange", onDismiss = { openMenu = null }, onClick = { openMenu = "arrange" },
                    menuContent = { d ->
                        WsMenuItem("Move Paragraph Up", { onMoveActiveBlock(-1); d() })
                        WsMenuItem("Move Paragraph Down", { onMoveActiveBlock(1); d() })
                        WsMenuItem("Duplicate Paragraph", { onDuplicateActiveBlock(); d() })
                        HorizontalDivider(color = p.divider)
                        WsMenuItem("Delete Paragraph", { onDeleteActiveBlock(); d() })
                    }
                )
            }

            WsWriterRibbonTab.REFERENCES -> {
                WsRibbonLargeBtn("Table of\nContents", icon = Icons.AutoMirrored.Outlined.MenuBook, onClick = onInsertToc)
                WsRibbonDivider()
                WsRibbonLargeBtn("Footnote", icon = Icons.Outlined.HistoryEdu, onClick = { onInsertBlock(DocBlockType.FOOTNOTE, "Footnote: Add source reference here.") })
                WsRibbonLargeBtn("Citation", icon = Icons.Outlined.Description, onClick = { onOpenDialog("CITATION") })
                WsRibbonLargeBtn("Divider", icon = Icons.Outlined.TableRows, onClick = { onInsertBlock(DocBlockType.DIVIDER, "") })
            }

            WsWriterRibbonTab.REVIEW -> {
                WsRibbonLargeBtn("Editor", icon = Icons.Outlined.Spellcheck, onClick = { onOpenDialog("EDITOR") })
                WsRibbonLargeBtn("Word\nCount", icon = Icons.Outlined.FormatSize, onClick = { onOpenDialog("EDITOR") })
                WsRibbonLargeBtn("Read\nAloud", icon = Icons.Outlined.RecordVoiceOver, onClick = onReadAloud)
                WsRibbonDivider()
                WsRibbonLargeBtn("New\nComment", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { onOpenDialog("ADD_COMMENT") })
                WsRibbonLargeBtn("Comments\n(${doc.comments.size})", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { onOpenDialog("VIEW_COMMENTS") })
                WsRibbonDivider()
                WsRibbonLargeBtn("Track\nChanges", icon = Icons.Outlined.TrackChanges, active = doc.trackChangesEnabled, onClick = onToggleTrackChanges)
                WsRibbonLargeBtn("Revisions\n(${doc.revisions.size})", icon = Icons.Outlined.HistoryEdu, onClick = { onOpenDialog("REVISIONS") })
                WsRibbonLargeBtn("Restrict\nEditing", icon = Icons.Outlined.Lock, active = doc.isReadOnly, onClick = onToggleReadOnly)
            }

            WsWriterRibbonTab.VIEW -> {
                WsRibbonLargeBtn("Print\nLayout", icon = Icons.Outlined.Description, active = viewMode == WsWriterViewMode.PRINT_LAYOUT, onClick = { onSetViewMode(WsWriterViewMode.PRINT_LAYOUT) })
                WsRibbonLargeBtn("Read\nMode", icon = Icons.AutoMirrored.Outlined.MenuBook, active = viewMode == WsWriterViewMode.READ_MODE, onClick = { onSetViewMode(WsWriterViewMode.READ_MODE) })
                WsRibbonLargeBtn("Web\nLayout", icon = Icons.Outlined.Web, active = viewMode == WsWriterViewMode.WEB_LAYOUT, onClick = { onSetViewMode(WsWriterViewMode.WEB_LAYOUT) })
                WsRibbonDivider()
                WsRibbonLargeBtn("Ruler", icon = Icons.Outlined.Straighten, active = showRuler, onClick = onToggleRuler)
                WsRibbonLargeBtn("Marks ¶", icon = Icons.Outlined.Visibility, active = showFormattingMarks, onClick = onToggleFormattingMarks)
                WsRibbonLargeBtn("Nav\nPane", icon = Icons.Outlined.Search, onClick = { onOpenDialog("NAV_PANE") })
                WsRibbonDivider()
                WsRibbonLargeBtn(
                    "Zoom", icon = Icons.Outlined.ZoomIn, hasDropdown = true,
                    expanded = openMenu == "zoom", onDismiss = { openMenu = null }, onClick = { openMenu = "zoom" },
                    menuContent = { d ->
                        listOf(0 to "Fit Page Width", 75 to "75%", 100 to "100%", 125 to "125%", 150 to "150%").forEach { (z, lbl) ->
                            WsMenuItem(lbl, { onSetZoom(z); d() })
                        }
                    }
                )
                WsRibbonLargeBtn("All\nCommands", icon = Icons.AutoMirrored.Outlined.MenuBook, onClick = onOpenMasterCommands)
            }

            WsWriterRibbonTab.FILE -> Unit
        }
    }
}

@Composable
private fun FontToggleChip(
    label: String,
    active: Boolean,
    bold: Boolean = false,
    italic: Boolean = false,
    underline: Boolean = false,
    strike: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    val dec = when {
        underline && strike -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
        underline -> TextDecoration.Underline
        strike -> TextDecoration.LineThrough
        else -> TextDecoration.None
    }
    Box(
        modifier = Modifier
            .size(width = 33.dp, height = 30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) p.writerPillBg else p.inputBg)
            .border(0.75.dp, if (active) p.writerBlue else p.divider, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (bold || active) FontWeight.Bold else FontWeight.Medium,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = dec,
            color = if (active) p.writerBlue else p.textPrimary
        )
    }
}

@Composable
private fun MiniIconToggle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) p.writerPillBg else p.inputBg)
            .border(0.75.dp, if (active) p.writerBlue else p.divider, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (active) p.writerBlue else p.iconTint, modifier = Modifier.size(17.dp))
    }
}
