package shree.office.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import shree.office.engine.SpreadsheetUtils
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.OfficeTokens

// Builds the exact WorkSuite / MS Office 365 two-tier ribbon deck for Excel / Sheets
fun buildExcelDeckGroups(
    tabName: String,
    config: SuiteRibbonConfig,
    st: ExcelRibbonStateSnapshot,
    cb: ExcelRibbonCallbacks
): List<RibbonDeckGroup> {
    fun has(id: String): Boolean = config.isToolIdActive(id, RibbonRegistry.EXCEL_TREE)
    val style = st.activeCell.style
    val sheet = st.sheet

    return when (tabName) {
        "Home" -> listOfNotNull(
            RibbonDeckGroup(
                name = "Clipboard",
                slots = buildList {
                    if (has("x_home_paste")) add(
                        RibbonDeckSlot.Hero(
                            RibbonAction(
                                label = "Paste",
                                icon = Icons.Default.ContentPaste,
                                bubbleTitle = "Paste Special",
                                bubbleOptions = listOf(
                                    BubbleOption("Paste All", icon = Icons.Default.ContentPaste) { cb.onPaste() },
                                    BubbleOption("Values Only", glyph = "123") { cb.onPasteMode("VALUES") },
                                    BubbleOption("Formulas Only", glyph = "fx") { cb.onPasteMode("FORMULAS") },
                                    BubbleOption("Format Only", icon = Icons.Default.FormatPaint) { cb.onPasteMode("FORMAT") },
                                    BubbleOption("Transpose", icon = Icons.Default.SwapHoriz) { cb.onPasteMode("TRANSPOSE") },
                                    BubbleOption("More Options...", icon = Icons.Default.MoreHoriz) { cb.onOpenPasteSpecial() }
                                )
                            )
                        )
                    )
                    val mini = buildList {
                        if (has("x_home_cut")) add(RibbonCellControl.MiniAction(RibbonAction("Cut", Icons.Default.ContentCut) { cb.onCut() }))
                        if (has("x_home_copy")) add(RibbonCellControl.MiniAction(RibbonAction("Copy", Icons.Default.ContentCopy) { cb.onCopy() }))
                        if (has("x_home_painter")) add(RibbonCellControl.MiniAction(RibbonAction("Painter", Icons.Default.FormatPaint, active = st.painterActive) { cb.onTogglePainter() }))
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
                                    widthDp = 82.dp,
                                    bubbleTitle = "Font Family",
                                    bubbleOptions = OfficeTokens.PopularFonts.map { f ->
                                        BubbleOption(f, selected = style.fontFamily.ifBlank { "Calibri" } == f) {
                                            cb.onMutateStyle { it.copy(fontFamily = f) }
                                        }
                                    }
                                )
                            )
                            add(
                                RibbonCellControl.TextCombo(
                                    label = "${style.fontSizeSp.toInt()}",
                                    widthDp = 44.dp,
                                    bubbleTitle = "Font Size",
                                    bubbleOptions = listOf(9f, 10f, 11f, 12f, 14f, 16f, 18f, 20f, 24f).map { sz ->
                                        BubbleOption("${sz.toInt()}pt", selected = style.fontSizeSp.toInt() == sz.toInt()) {
                                            cb.onMutateStyle { it.copy(fontSizeSp = sz) }
                                        }
                                    }
                                )
                            )
                            add(RibbonCellControl.IconBtn(RibbonAction("Grow", glyph = "A⁺") { cb.onMutateStyle { it.copy(fontSizeSp = (it.fontSizeSp + 1f).coerceAtMost(36f)) } }))
                            add(RibbonCellControl.IconBtn(RibbonAction("Shrink", glyph = "A⁻") { cb.onMutateStyle { it.copy(fontSizeSp = (it.fontSizeSp - 1f).coerceAtLeast(8f)) } }))
                        },
                        bottomRow = buildList {
                            if (has("x_home_bold")) add(RibbonCellControl.IconBtn(RibbonAction("Bold", Icons.Default.FormatBold, active = style.bold) { cb.onMutateStyle { it.copy(bold = !it.bold) } }))
                            if (has("x_home_italic")) add(RibbonCellControl.IconBtn(RibbonAction("Italic", Icons.Default.FormatItalic, active = style.italic) { cb.onMutateStyle { it.copy(italic = !it.italic) } }))
                            if (has("x_home_underline")) add(RibbonCellControl.IconBtn(RibbonAction("Under", Icons.Default.FormatUnderlined, active = style.underline) { cb.onMutateStyle { it.copy(underline = !it.underline) } }))
                            if (has("x_home_borders")) {
                                add(RibbonCellControl.MiniDivider)
                                add(
                                    RibbonCellControl.IconBtn(
                                        RibbonAction(
                                            label = "Borders",
                                            icon = Icons.Default.BorderAll,
                                            active = style.borderStyle != CellBorderStyle.DEFAULT,
                                            bubbleTitle = "Cell Borders",
                                            bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                            bubbleOptions = CellBorderStyle.entries.map { b ->
                                                BubbleOption(b.label, selected = style.borderStyle == b) { cb.onMutateStyle { it.copy(borderStyle = b) } }
                                            }
                                        )
                                    )
                                )
                            }
                            if (has("x_home_fill_color")) add(RibbonCellControl.IconBtn(RibbonAction("Fill", Icons.Default.FormatColorFill) { cb.onOpenColors() }))
                            if (has("x_home_font_color")) add(RibbonCellControl.IconBtn(RibbonAction("Font Color", Icons.Default.FormatColorText) { cb.onOpenColors() }))
                        }
                    )
                )
            ),

            RibbonDeckGroup(
                name = "Alignment",
                slots = listOf(
                    RibbonDeckSlot.DualRow(
                        topRow = buildList {
                            if (has("x_home_valign")) {
                                VerticalAlign.entries.forEach { va ->
                                    val ic = when (va) {
                                        VerticalAlign.TOP -> Icons.Default.VerticalAlignTop
                                        VerticalAlign.MIDDLE -> Icons.Default.VerticalAlignCenter
                                        VerticalAlign.BOTTOM -> Icons.Default.VerticalAlignBottom
                                    }
                                    add(RibbonCellControl.IconBtn(RibbonAction(va.label, ic, active = style.vAlign == va) { cb.onMutateStyle { it.copy(vAlign = va) } }))
                                }
                            }
                            if (has("x_home_orientation")) {
                                add(RibbonCellControl.MiniDivider)
                                add(
                                    RibbonCellControl.IconBtn(
                                        RibbonAction(
                                            label = "Angle",
                                            icon = Icons.Default.TextRotationAngleup,
                                            active = style.textRotationDeg != 0f,
                                            bubbleTitle = "Text Angle",
                                            bubbleOptions = listOf(0f, -45f, -90f).map { deg ->
                                                BubbleOption("${deg.toInt()}°", selected = style.textRotationDeg.toInt() == deg.toInt()) {
                                                    cb.onMutateStyle { it.copy(textRotationDeg = deg) }
                                                }
                                            }
                                        )
                                    )
                                )
                            }
                            add(RibbonCellControl.IconBtn(RibbonAction("Fmt Bar", Icons.Default.Tune, active = st.quickFormatOpen) { cb.onToggleQuickFormatStrip() }))
                        },
                        bottomRow = buildList {
                            if (has("x_home_halign")) {
                                add(RibbonCellControl.IconBtn(RibbonAction("Left", Icons.AutoMirrored.Filled.FormatAlignLeft, active = style.align == HorizontalAlign.LEFT) { cb.onMutateStyle { it.copy(align = HorizontalAlign.LEFT) } }))
                                add(RibbonCellControl.IconBtn(RibbonAction("Center", Icons.Default.FormatAlignCenter, active = style.align == HorizontalAlign.CENTER) { cb.onMutateStyle { it.copy(align = HorizontalAlign.CENTER) } }))
                                add(RibbonCellControl.IconBtn(RibbonAction("Right", Icons.AutoMirrored.Filled.FormatAlignRight, active = style.align == HorizontalAlign.RIGHT) { cb.onMutateStyle { it.copy(align = HorizontalAlign.RIGHT) } }))
                            }
                            if (has("x_home_wrap")) {
                                add(RibbonCellControl.MiniDivider)
                                add(RibbonCellControl.IconBtn(RibbonAction("Wrap", Icons.AutoMirrored.Filled.WrapText, active = style.wrapText) { cb.onMutateStyle { it.copy(wrapText = !it.wrapText) } }))
                            }
                            if (has("x_home_merge")) add(
                                RibbonCellControl.IconBtn(
                                    RibbonAction(
                                        label = "Merge",
                                        icon = Icons.AutoMirrored.Filled.MergeType,
                                        active = st.isMerged,
                                        bubbleTitle = "Merge Cells",
                                        bubbleOptions = listOf(
                                            BubbleOption("Merge & Center", icon = Icons.AutoMirrored.Filled.MergeType) { cb.onMergeMode("CENTER") },
                                            BubbleOption("Merge Across", icon = Icons.Default.ViewWeek) { cb.onMergeMode("ACROSS") },
                                            BubbleOption("Merge Vertically", icon = Icons.Default.ViewStream) { cb.onMergeMode("VERTICAL") },
                                            BubbleOption("Unmerge Cells", icon = Icons.AutoMirrored.Filled.CallSplit, accent = OfficeTokens.DangerRed) { cb.onMergeMode("UNMERGE") }
                                        )
                                    )
                                )
                            )
                        }
                    )
                )
            ),

            RibbonDeckGroup(
                name = "Number",
                slots = listOf(
                    RibbonDeckSlot.DualRow(
                        topRow = listOf(
                            RibbonCellControl.TextCombo(
                                label = style.numberFormat.label,
                                widthDp = 112.dp,
                                bubbleTitle = "Number Format",
                                bubbleOptions = NumberFormatType.entries.map { fmt ->
                                    BubbleOption(fmt.label, selected = style.numberFormat == fmt) {
                                        cb.onMutateStyle { it.copy(numberFormat = fmt, align = if (fmt != NumberFormatType.GENERAL) HorizontalAlign.RIGHT else it.align) }
                                    }
                                }
                            )
                        ),
                        bottomRow = buildList {
                            if (has("x_home_accounting")) add(RibbonCellControl.IconBtn(RibbonAction("₹", glyph = "₹", active = style.numberFormat == NumberFormatType.CURRENCY_INR) { cb.onMutateStyle { it.copy(numberFormat = NumberFormatType.CURRENCY_INR, align = HorizontalAlign.RIGHT) } }))
                            if (has("x_home_pct")) add(RibbonCellControl.IconBtn(RibbonAction("%", glyph = "%", active = style.numberFormat == NumberFormatType.PERCENT) { cb.onMutateStyle { it.copy(numberFormat = NumberFormatType.PERCENT, align = HorizontalAlign.RIGHT) } }))
                            if (has("x_home_comma")) add(RibbonCellControl.IconBtn(RibbonAction(",", glyph = "0,0", active = style.numberFormat == NumberFormatType.NUMBER) { cb.onMutateStyle { it.copy(numberFormat = NumberFormatType.NUMBER, align = HorizontalAlign.RIGHT) } }, widthDp = 32.dp))
                            if (has("x_home_inc_dec")) {
                                add(RibbonCellControl.MiniDivider)
                                add(RibbonCellControl.IconBtn(RibbonAction("Dec+", glyph = ".0+") { cb.onMutateStyle { it.copy(decimals = (it.decimals + 1).coerceAtMost(6)) } }, widthDp = 32.dp))
                                add(RibbonCellControl.IconBtn(RibbonAction("Dec-", glyph = ".0-") { cb.onMutateStyle { it.copy(decimals = (it.decimals - 1).coerceAtLeast(0)) } }, widthDp = 32.dp))
                            }
                        }
                    )
                )
            ),

            RibbonDeckGroup(
                name = "Styles",
                slots = buildList {
                    if (has("x_home_cond_fmt")) add(RibbonDeckSlot.Hero(RibbonAction("Cond.\nFormat", Icons.Default.FormatPaint) { cb.onOpenCondFmt() }, minWidthDp = 52.dp))
                    if (has("x_home_fmt_table")) add(RibbonDeckSlot.Hero(RibbonAction("Table\nFormat", Icons.Default.TableChart) { cb.onApplyQuickStyle("HEADER") }, minWidthDp = 52.dp))
                    if (has("x_home_cell_styles")) add(
                        RibbonDeckSlot.Hero(
                            RibbonAction(
                                label = "Cell\nStyles",
                                icon = Icons.Default.Style,
                                bubbleTitle = "Cell Styles",
                                bubbleOptions = listOf(
                                    Triple("Header", "HEADER", Color(0xFF1E3A8A)),
                                    Triple("Total", "TOTAL", Color(0xFF064E3B)),
                                    Triple("Good", "GOOD", Color(0xFF16A34A)),
                                    Triple("Bad", "BAD", Color(0xFFDC2626)),
                                    Triple("Input", "INPUT", Color(0xFFD97706)),
                                    Triple("Reset", "RESET", Color.Transparent)
                                ).map { (lbl, code, dot) -> BubbleOption(lbl, colorDot = dot) { cb.onApplyQuickStyle(code) } }
                            ),
                            minWidthDp = 50.dp
                        )
                    )
                }
            ).takeIf { it.slots.isNotEmpty() },

            RibbonDeckGroup(
                name = "Cells",
                slots = buildList {
                    if (has("x_home_insert_cell")) add(
                        RibbonDeckSlot.Hero(
                            RibbonAction(
                                label = "Insert",
                                icon = Icons.Default.AddBox,
                                bubbleTitle = "Insert",
                                bubbleOptions = listOf(
                                    BubbleOption("Insert Row Above", icon = Icons.Default.TableRows) { cb.onInsertRow() },
                                    BubbleOption("Insert Column Left", icon = Icons.Default.ViewColumn) { cb.onInsertCol() }
                                )
                            )
                        )
                    )
                    if (has("x_home_delete_cell")) add(
                        RibbonDeckSlot.Hero(
                            RibbonAction(
                                label = "Delete",
                                icon = Icons.Default.DeleteSweep,
                                accent = OfficeTokens.DangerRed,
                                bubbleTitle = "Delete",
                                bubbleOptions = listOf(
                                    BubbleOption("Delete Row", icon = Icons.Default.TableRows, accent = OfficeTokens.DangerRed) { cb.onDeleteRow() },
                                    BubbleOption("Delete Column", icon = Icons.Default.ViewColumn, accent = OfficeTokens.DangerRed) { cb.onDeleteCol() }
                                )
                            )
                        )
                    )
                    if (has("x_home_format_cell")) {
                        add(
                            RibbonDeckSlot.TripleList(
                                listOf(
                                    RibbonCellControl.MiniAction(
                                        RibbonAction(
                                            label = "W: ${st.colWidthScale.toInt()}",
                                            icon = Icons.Default.WidthNormal,
                                            bubbleTitle = "Col Width",
                                            bubbleOptions = listOf(74f, 94f, 122f, 156f).map { w -> BubbleOption("${w.toInt()}dp", selected = st.colWidthScale.toInt() == w.toInt()) { cb.onSetColWidth(w) } } +
                                                BubbleOption("AutoFit Col", icon = Icons.Default.FitScreen) { cb.onAutoFitCol() }
                                        )
                                    ),
                                    RibbonCellControl.MiniAction(
                                        RibbonAction(
                                            label = "H: ${st.rowHeightScale.toInt()}",
                                            icon = Icons.Default.Height,
                                            bubbleTitle = "Row Height",
                                            bubbleOptions = listOf(28f, 34f, 46f, 58f).map { h -> BubbleOption("${h.toInt()}dp", selected = st.rowHeightScale.toInt() == h.toInt()) { cb.onSetRowHeight(h) } } +
                                                BubbleOption("AutoFit Row", icon = Icons.Default.FitScreen) { cb.onAutoFitRow() }
                                        )
                                    ),
                                    RibbonCellControl.MiniAction(
                                        RibbonAction(
                                            label = "Hide",
                                            icon = Icons.Default.VisibilityOff,
                                            bubbleTitle = "Hide / Unhide",
                                            bubbleOptions = listOf(
                                                BubbleOption("Hide Row", icon = Icons.Default.TableRows) { if (st.selectedRow > 0) cb.onMutateSheet(true) { it.copy(hiddenRows = it.hiddenRows + st.selectedRow) } },
                                                BubbleOption("Hide Col", icon = Icons.Default.ViewColumn) { cb.onHideCol() },
                                                BubbleOption("Unhide All", icon = Icons.Default.Visibility) { cb.onMutateSheet(true) { it.copy(hiddenRows = emptySet(), hiddenCols = emptySet()) } }
                                            )
                                        )
                                    )
                                )
                            )
                        )
                    }
                }
            ).takeIf { it.slots.isNotEmpty() },

            RibbonDeckGroup(
                name = "Editing",
                slots = buildList {
                    if (has("x_home_autosum")) add(RibbonDeckSlot.Hero(RibbonAction("AutoSum", glyph = "Σ") { cb.onAutoSum() }))
                    add(
                        RibbonDeckSlot.TripleList(
                            buildList {
                                if (has("x_home_flash_fill")) add(
                                    RibbonCellControl.MiniAction(
                                        RibbonAction(
                                            label = "Fill",
                                            icon = Icons.Default.AutoAwesome,
                                            bubbleTitle = "Fill & Flash Fill",
                                            bubbleOptions = listOf(
                                                BubbleOption("Fill Down", icon = Icons.Default.ArrowDownward) { cb.onFillSeries() },
                                                BubbleOption("Fill Right", icon = Icons.AutoMirrored.Filled.ArrowForward) { cb.onFillRight() },
                                                BubbleOption("Flash Fill...", icon = Icons.Default.AutoAwesome) { cb.onOpenFlashFill() }
                                            )
                                        )
                                    )
                                )
                                if (has("x_home_clear_all")) add(
                                    RibbonCellControl.MiniAction(
                                        RibbonAction(
                                            label = "Clear",
                                            icon = Icons.AutoMirrored.Filled.Backspace,
                                            accent = OfficeTokens.DangerRed,
                                            bubbleTitle = "Clear Cells",
                                            bubbleOptions = listOf(
                                                BubbleOption("Clear All", icon = Icons.Default.DeleteSweep, accent = OfficeTokens.DangerRed) { cb.onClearMode("ALL") },
                                                BubbleOption("Contents", icon = Icons.AutoMirrored.Filled.Backspace) { cb.onClearMode("CONTENTS") },
                                                BubbleOption("Formats", icon = Icons.Default.FormatClear) { cb.onClearMode("FORMATS") },
                                                BubbleOption("Notes", icon = Icons.AutoMirrored.Filled.StickyNote2) { cb.onClearMode("NOTES") }
                                            )
                                        )
                                    )
                                )
                                if (has("x_home_sort_filter")) add(RibbonCellControl.MiniAction(RibbonAction("Sort A→Z", Icons.Default.SortByAlpha) { cb.onSort(true) }))
                            }
                        )
                    )
                    if (has("x_home_find_select")) add(RibbonDeckSlot.Hero(RibbonAction("Find &\nSelect", Icons.Default.FindReplace, active = st.showInlineFind) { cb.onOpenFind() }))
                    add(RibbonDeckSlot.Hero(RibbonAction("AI\nCopilot", Icons.Default.AutoAwesome, accent = OfficeTokens.AccentCyan) { cb.onOpenAiCopilot() }))
                }
            )
        )

        "Insert" -> listOf(
            RibbonDeckGroup(
                "Tables",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Pivot\nTable", Icons.Default.PivotTableChart) { cb.onOpenPivot() }),
                    RibbonDeckSlot.Hero(RibbonAction("Table", Icons.Default.TableChart) { cb.onApplyQuickStyle("HEADER") })
                )
            ),
            RibbonDeckGroup(
                "Illustrations",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Spark\nline", Icons.Default.Timeline) { cb.onOpenSparkline() }),
                    RibbonDeckSlot.Hero(RibbonAction("Symbol", Icons.Default.EmojiSymbols) { cb.onInsertFormulaText("★") }),
                    RibbonDeckSlot.Hero(RibbonAction("Check\nbox", Icons.Default.CheckBox) { cb.onInsertCheckbox() })
                )
            ),
            RibbonDeckGroup(
                "Charts",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Bar\nChart", Icons.Default.BarChart) { cb.onOpenChart(ChartKind.BAR) }),
                    RibbonDeckSlot.Hero(RibbonAction("Line\nChart", Icons.AutoMirrored.Filled.ShowChart) { cb.onOpenChart(ChartKind.LINE) }),
                    RibbonDeckSlot.Hero(RibbonAction("Pie\nChart", Icons.Default.PieChart) { cb.onOpenChart(ChartKind.PIE) }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Scatter", Icons.Default.ScatterPlot) { cb.onOpenChart(ChartKind.LINE) }),
                            RibbonCellControl.MiniAction(RibbonAction("Maps", Icons.Default.Map) { cb.onOpenChart(ChartKind.PIE) }),
                            RibbonCellControl.MiniAction(RibbonAction("Sparkline", Icons.Default.Timeline) { cb.onOpenSparkline() })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                "Filters & Text",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Slicer", Icons.Default.ViewCarousel, active = st.selectedCol in sheet.slicerCols) { cb.onToggleSlicer() }),
                    RibbonDeckSlot.Hero(RibbonAction("Note", Icons.AutoMirrored.Filled.StickyNote2) { cb.onOpenNote() }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Link", Icons.Default.Link) { cb.onInsertFormulaText("https://") }),
                            RibbonCellControl.MiniAction(RibbonAction("Hdr/Ftr", Icons.Default.ViewAgenda) { cb.onOpenHeaderFooter() }),
                            RibbonCellControl.MiniAction(RibbonAction("Equation", Icons.Default.Calculate) { cb.onOpenFxPicker() })
                        )
                    )
                )
            )
        )

        "Formulas" -> listOf(
            RibbonDeckGroup(
                "Function Library",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Insert\nFunction", glyph = "fx") { cb.onOpenFxPicker() }, minWidthDp = 54.dp),
                    RibbonDeckSlot.Hero(RibbonAction("AutoSum", glyph = "Σ") { cb.onAutoSum() }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Math", Icons.Default.Calculate) { cb.onInsertFormulaText("=SUM(A1:A10)") }),
                            RibbonCellControl.MiniAction(RibbonAction("Financial", Icons.Default.AccountBalance) { cb.onInsertFormulaText("=PMT(0.08/12,12,10000)") }),
                            RibbonCellControl.MiniAction(RibbonAction("Logical", Icons.AutoMirrored.Filled.Rule) { cb.onInsertFormulaText("=IF(A1>0,\"Yes\",\"No\")") })
                        )
                    ),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Text", Icons.Default.TextFields) { cb.onInsertFormulaText("=UPPER(A1)") }),
                            RibbonCellControl.MiniAction(RibbonAction("Date", Icons.Default.CalendarToday) { cb.onInsertFormulaText("=TODAY()") }),
                            RibbonCellControl.MiniAction(RibbonAction("XLOOKUP", Icons.Default.Search) { cb.onInsertFormulaText("=XLOOKUP(A1,B1:B10,C1:C10)") })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                "Defined Names",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Name\nManager", Icons.Default.Bookmark) { cb.onOpenNameManager() }, minWidthDp = 54.dp),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Define Name", Icons.Default.BookmarkAdd) { cb.onOpenNameManager() }),
                            RibbonCellControl.MiniAction(RibbonAction("Stats", Icons.Default.Analytics) { cb.onInsertFormulaText("=AVERAGE(A1:A10)") })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                "Formula Auditing",
                listOf(
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Precedents", Icons.Default.AccountTree, accent = OfficeTokens.AccentCyan, active = st.tracePrecedents) { cb.onTogglePrecedents() }),
                            RibbonCellControl.MiniAction(RibbonAction("Dependents", Icons.AutoMirrored.Filled.CallMade, accent = OfficeTokens.SlideOrange, active = st.traceDependents) { cb.onToggleDependents() }),
                            RibbonCellControl.MiniAction(RibbonAction("Show fx", Icons.Default.Code, active = st.showFormulasMode) { cb.onToggleShowFormulas() })
                        )
                    ),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Error Check", Icons.Default.BugReport) { cb.onOpenErrorChecker() }),
                            RibbonCellControl.MiniAction(RibbonAction(if (st.manualCalc) "Manual Calc" else "Auto Calc", Icons.Default.Autorenew, active = st.manualCalc) { cb.onToggleCalcMode() }),
                            RibbonCellControl.MiniAction(RibbonAction("AI Explain", Icons.Default.AutoAwesome, accent = OfficeTokens.AccentCyan) { cb.onOpenAiCopilot() })
                        )
                    )
                )
            )
        )

        "Data" -> listOf(
            RibbonDeckGroup(
                "Calculation",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction(if (st.manualCalc) "Manual\nCalc" else "Auto\nCalc", Icons.Default.Autorenew, active = st.manualCalc) { cb.onToggleCalcMode() }),
                    RibbonDeckSlot.Hero(RibbonAction("Refresh", Icons.Default.Refresh) { cb.onRefreshCalc() })
                )
            ),
            RibbonDeckGroup(
                "Sort & Filter",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Sort\nA→Z", Icons.Default.ArrowUpward) { cb.onSort(true) }),
                    RibbonDeckSlot.Hero(RibbonAction("Filter", Icons.Default.FilterAlt, active = sheet.filterCol != null) { cb.onOpenFilter() }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Sort Z→A", Icons.Default.ArrowDownward) { cb.onSort(false) }),
                            RibbonCellControl.MiniAction(RibbonAction("Adv Filter", Icons.Default.FilterList, active = sheet.advancedFilters.isNotEmpty()) { cb.onOpenAdvancedFilter() }),
                            RibbonCellControl.MiniAction(RibbonAction("No Dups", Icons.Default.CleaningServices) { cb.onDedup() })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                "Data Tools",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Text to\nColumns", Icons.AutoMirrored.Filled.CallSplit) { cb.onTextToCols() }, minWidthDp = 54.dp),
                    RibbonDeckSlot.Hero(RibbonAction("Flash\nFill", Icons.Default.AutoAwesome) { cb.onOpenFlashFill() }),
                    RibbonDeckSlot.Hero(RibbonAction("Data\nValid.", Icons.AutoMirrored.Filled.Rule, active = st.activeCell.validation != null) { cb.onOpenValidation() }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Trim Spaces", Icons.Default.SpaceBar) { cb.onTrimWhitespace() }),
                            RibbonCellControl.MiniAction(RibbonAction("Col Stats", Icons.Default.BarChart) { cb.onOpenColumnStats() }),
                            RibbonCellControl.MiniAction(RibbonAction("Goal Seek", Icons.Default.TrackChanges) { cb.onOpenGoalSeek() })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                "Outline",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Forecast", Icons.AutoMirrored.Filled.TrendingUp) { cb.onOpenChart(ChartKind.LINE) }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Group", Icons.Default.UnfoldLess, active = sheet.groupedRows.isNotEmpty()) { cb.onGroupRows() }),
                            RibbonCellControl.MiniAction(RibbonAction("Ungroup", Icons.Default.UnfoldMore) { cb.onUngroupRows() }),
                            RibbonCellControl.MiniAction(RibbonAction(if (sheet.collapsedGroups) "Expand" else "Collapse", Icons.Default.Compress) { cb.onToggleCollapseGroups() })
                        )
                    )
                )
            )
        )

        "Review" -> listOf(
            RibbonDeckGroup(
                "Proofing & AI",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Error\nCheck", Icons.Default.BugReport) { cb.onOpenErrorChecker() }),
                    RibbonDeckSlot.Hero(RibbonAction("AI\nCopilot", Icons.Default.AutoAwesome, accent = OfficeTokens.AccentCyan) { cb.onOpenAiCopilot() }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Thesaurus", Icons.AutoMirrored.Filled.MenuBook) { cb.onOpenAiCopilot() }),
                            RibbonCellControl.MiniAction(RibbonAction("Translate", Icons.Default.Translate) { cb.onOpenAiCopilot() }),
                            RibbonCellControl.MiniAction(RibbonAction("Stats", Icons.Default.Info) { cb.onOpenStats() })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                "Protect",
                listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Note", Icons.AutoMirrored.Filled.StickyNote2, active = st.activeCell.note.isNotBlank()) { cb.onOpenNote() }),
                    RibbonDeckSlot.Hero(RibbonAction(if (sheet.isProtected) "Unlock\nSheet" else "Protect\nSheet", Icons.Default.Lock, accent = OfficeTokens.FolderAmber, active = sheet.isProtected) { cb.onMutateSheet(true) { it.copy(isProtected = !it.isProtected) } }),
                    RibbonDeckSlot.Hero(RibbonAction(if (st.workbookProtected) "Unlock\nBook" else "Protect\nBook", Icons.Default.AdminPanelSettings, active = st.workbookProtected) { cb.onToggleProtectWorkbook() })
                )
            )
        )

        else -> buildExcelRibbonGroups(tabName, config, st, cb).toAutoDeckGroups()
    }
}

// Standalone composable for Excel's hybrid WorkSuite two-tier ribbon bar + optional formula bar slot
@Composable
fun ExcelWorkSuiteDeckBar(
    tabs: List<Pair<String, ImageVector>>,
    selectedTabIndex: Int,
    activeTabName: String,
    ribbonExpanded: Boolean,
    dockPosition: RibbonDockPosition,
    isBackstageOpen: Boolean,
    isImeOpen: Boolean,
    openTabCount: Int,
    windowSwitcherOpen: Boolean,
    onToggleWindowSwitcher: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onToggleExpanded: () -> Unit,
    onToggleDockPosition: () -> Unit,
    config: SuiteRibbonConfig,
    state: ExcelRibbonStateSnapshot,
    callbacks: ExcelRibbonCallbacks,
    formulaBarContent: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (dockPosition == RibbonDockPosition.BOTTOM) {
            AnimatedVisibility(visible = ribbonExpanded && !isImeOpen && activeTabName != "File") {
                OfficeDesktopRibbonCard(
                    groups = buildExcelDeckGroups(activeTabName, config, state, callbacks),
                    defaultAccent = OfficeTokens.SheetGreen,
                    dockPosition = dockPosition
                )
            }
            AnimatedVisibility(visible = !isImeOpen) {
                WorkSuiteRibbonTabStrip(
                    tabs = tabs,
                    selectedTabIndex = selectedTabIndex,
                    ribbonExpanded = ribbonExpanded,
                    dockPosition = dockPosition,
                    accentColor = OfficeTokens.SheetGreen,
                    isBackstageOpen = isBackstageOpen,
                    onSelectTab = onSelectTab,
                    onToggleExpanded = onToggleExpanded,
                    onToggleDockPosition = onToggleDockPosition,
                    leadingContent = {
                        WorkSuiteTabsSwitcherChip(
                            openTabCount = openTabCount,
                            accentColor = OfficeTokens.SheetGreen,
                            isOpen = windowSwitcherOpen,
                            onClick = onToggleWindowSwitcher
                        )
                    }
                )
            }
        } else {
            WorkSuiteRibbonTabStrip(
                tabs = tabs,
                selectedTabIndex = selectedTabIndex,
                ribbonExpanded = ribbonExpanded,
                dockPosition = dockPosition,
                accentColor = OfficeTokens.SheetGreen,
                isBackstageOpen = isBackstageOpen,
                onSelectTab = onSelectTab,
                onToggleExpanded = onToggleExpanded,
                onToggleDockPosition = onToggleDockPosition,
                leadingContent = {
                    WorkSuiteTabsSwitcherChip(
                        openTabCount = openTabCount,
                        accentColor = OfficeTokens.SheetGreen,
                        isOpen = windowSwitcherOpen,
                        onClick = onToggleWindowSwitcher
                    )
                }
            )
            AnimatedVisibility(visible = ribbonExpanded && !isImeOpen && activeTabName != "File") {
                OfficeDesktopRibbonCard(
                    groups = buildExcelDeckGroups(activeTabName, config, state, callbacks),
                    defaultAccent = OfficeTokens.SheetGreen,
                    dockPosition = dockPosition
                )
            }
            // Keep formula bar unconditionally mounted in TOP mode so IME open never disposes the focused input
            formulaBarContent()
        }
    }
}

// Pure helpers extracted from SheetsEditorScreen to keep composable method bytecode compact
fun applySheetPasteMode(
    ws: Worksheet,
    mode: String,
    src: SheetCell,
    copiedEvaluatedValue: String,
    selectedKeys: List<String>,
    minSelRow: Int,
    minSelCol: Int
): Worksheet {
    val next = ws.cells.toMutableMap()
    if (mode == "TRANSPOSE") {
        val vals = selectedKeys.map { k -> ws.cells[k] ?: src }
        vals.forEachIndexed { i, cVal ->
            val destK = SpreadsheetUtils.toCellKey(minSelRow, (minSelCol + i).coerceAtMost(ws.colCount - 1))
            next[destK] = cVal
        }
    } else {
        selectedKeys.forEach { k ->
            val cur = next[k] ?: SheetCell()
            next[k] = when (mode) {
                "VALUES" -> cur.copy(rawValue = copiedEvaluatedValue)
                "FORMULAS" -> cur.copy(rawValue = src.rawValue)
                "FORMAT" -> cur.copy(style = src.style)
                "VALUES_FORMAT" -> cur.copy(rawValue = copiedEvaluatedValue, style = src.style)
                "NO_BORDERS" -> src.copy(style = src.style.copy(borderStyle = CellBorderStyle.DEFAULT))
                else -> src
            }
        }
    }
    return ws.copy(cells = next)
}

fun applySheetClearMode(ws: Worksheet, mode: String, selectedKeys: List<String>): Worksheet {
    val next = ws.cells.toMutableMap()
    selectedKeys.forEach { k ->
        val cur = next[k] ?: return@forEach
        when (mode) {
            "ALL" -> next.remove(k)
            "CONTENTS" -> next[k] = cur.copy(rawValue = "")
            "FORMATS" -> next[k] = cur.copy(style = CellStyle())
            "NOTES" -> next[k] = cur.copy(note = "")
        }
    }
    return ws.copy(cells = next)
}

fun applySheetMergeMode(
    ws: Worksheet,
    mode: String,
    minSelRow: Int,
    maxSelRow: Int,
    minSelCol: Int,
    maxSelCol: Int
): Worksheet {
    val cleared = ws.merges.filterNot { m ->
        m.startRow in minSelRow..maxSelRow && m.startCol in minSelCol..maxSelCol
    }
    return when (mode) {
        "UNMERGE" -> ws.copy(merges = cleared)
        "ACROSS" -> {
            val spanC = (maxSelCol - minSelCol + 1).coerceAtLeast(2)
            val added = (minSelRow..maxSelRow).map { r -> CellMerge(r, minSelCol, 1, spanC) }
            ws.copy(merges = cleared + added)
        }
        "VERTICAL" -> {
            val spanR = (maxSelRow - minSelRow + 1).coerceAtLeast(2)
            val added = (minSelCol..maxSelCol).map { c -> CellMerge(minSelRow, c, spanR, 1) }
            ws.copy(merges = cleared + added)
        }
        else -> {
            val spanR = (maxSelRow - minSelRow + 1).coerceAtLeast(1)
            val spanC = (maxSelCol - minSelCol + 1).coerceAtLeast(2)
            ws.copy(merges = cleared + CellMerge(minSelRow, minSelCol, spanR, spanC))
        }
    }
}

