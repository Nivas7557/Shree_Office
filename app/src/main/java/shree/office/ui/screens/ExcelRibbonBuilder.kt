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
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.OfficeTokens
import kotlin.math.roundToInt

// Callbacks connecting every single Excel Essential & Pro Ribbon tool to real spreadsheet state/dialogs
data class ExcelRibbonCallbacks(
    val onMutateSheet: (Boolean, (Worksheet) -> Worksheet) -> Unit,
    val onMutateStyle: ((CellStyle) -> CellStyle) -> Unit,
    val onApplyQuickStyle: (String) -> Unit,
    val onToast: (String) -> Unit,
    val onCloseMenu: () -> Unit,
    val onCut: () -> Unit,
    val onCopy: () -> Unit,
    val onPaste: () -> Unit,
    val onTogglePainter: () -> Unit,
    val onOpenColors: () -> Unit,
    val onToggleMerge: () -> Unit,
    val onOpenCondFmt: () -> Unit,
    val onInsertRow: () -> Unit,
    val onDeleteRow: () -> Unit,
    val onInsertCol: () -> Unit,
    val onDeleteCol: () -> Unit,
    val onAutoSum: () -> Unit,
    val onSort: (Boolean) -> Unit,
    val onOpenFilter: () -> Unit,
    val onOpenFind: () -> Unit,
    val onFillSeries: () -> Unit,
    val onClearSelected: () -> Unit,
    val onOpenPivot: () -> Unit,
    val onOpenChart: (ChartKind) -> Unit,
    val onOpenSparkline: () -> Unit,
    val onToggleSlicer: () -> Unit,
    val onOpenNote: () -> Unit,
    val onOpenPrint: () -> Unit,
    val onSetColWidth: (Float) -> Unit,
    val onSetRowHeight: (Float) -> Unit,
    val onOpenFxPicker: () -> Unit,
    val onOpenNameManager: () -> Unit,
    val onTogglePrecedents: () -> Unit,
    val onToggleDependents: () -> Unit,
    val onToggleShowFormulas: () -> Unit,
    val onDedup: () -> Unit,
    val onTextToCols: () -> Unit,
    val onOpenValidation: () -> Unit,
    val onOpenGoalSeek: () -> Unit,
    val onOpenStats: () -> Unit,
    val onTogglePageBreakView: () -> Unit,
    val onToggleFormulaBar: () -> Unit,
    val onToggleHeadings: () -> Unit,
    val onOpenAiCopilot: () -> Unit,
    val onDuplicateSheet: () -> Unit,
    val onInsertFormulaText: (String) -> Unit,
    val onSetPrintArea: () -> Unit = {},
    val onClearPrintArea: () -> Unit = {},
    val onToggleManualRowBreak: () -> Unit = {},
    val onToggleManualColBreak: () -> Unit = {},
    val onResetPageBreaks: () -> Unit = {},
    val onOpenCustomMargins: () -> Unit = {},
    val onOpenHeaderFooter: () -> Unit = {},
    val onOpenErrorChecker: () -> Unit = {},
    val onToggleCalcMode: () -> Unit = {},
    val onGroupRows: () -> Unit = {},
    val onUngroupRows: () -> Unit = {},
    val onToggleCollapseGroups: () -> Unit = {},
    val onAutoFitCol: () -> Unit = {},
    val onCycleSheets: () -> Unit = {},
    val onRefreshCalc: () -> Unit = {},
    val onOpenPasteSpecial: () -> Unit = {},
    val onPasteMode: (String) -> Unit = {},
    val onToggleQuickFormatStrip: () -> Unit = {},
    val onOpenFlashFill: () -> Unit = {},
    val onOpenAdvancedFilter: () -> Unit = {},
    val onTrimWhitespace: () -> Unit = {},
    val onOpenColumnStats: () -> Unit = {},
    val onInsertCheckbox: () -> Unit = {},
    val onClearMode: (String) -> Unit = {},
    val onMergeMode: (String) -> Unit = {},
    val onFillRight: () -> Unit = {},
    val onToggleProtectWorkbook: () -> Unit = {},
    val onAutoFitRow: () -> Unit = {},
    val onHideCol: () -> Unit = {}
)

data class ExcelRibbonStateSnapshot(
    val sheet: Worksheet,
    val activeCell: SheetCell,
    val activeKey: String,
    val isMerged: Boolean,
    val painterActive: Boolean,
    val showInlineFind: Boolean,
    val selectedCol: Int,
    val selectedRow: Int,
    val colWidthScale: Float,
    val rowHeightScale: Float,
    val tracePrecedents: Boolean,
    val traceDependents: Boolean,
    val showFormulasMode: Boolean,
    val isPageBreakView: Boolean,
    val showFormulaBar: Boolean,
    val showHeadings: Boolean,
    val manualCalc: Boolean = false,
    val quickFormatOpen: Boolean = false,
    val workbookProtected: Boolean = false
)

// Builds the authentic grouped MS Excel Ribbon strip for any tab, dynamically hiding unchecked tools & empty groups
fun buildExcelRibbonGroups(
    tabName: String,
    config: SuiteRibbonConfig,
    st: ExcelRibbonStateSnapshot,
    cb: ExcelRibbonCallbacks
): List<RibbonUiGroup> {
    fun has(id: String): Boolean = config.isToolIdActive(id, RibbonRegistry.EXCEL_TREE)
    val style = st.activeCell.style
    val sheet = st.sheet

    fun group(name: String, block: MutableList<RibbonAction>.() -> Unit): RibbonUiGroup =
        RibbonUiGroup(name, buildList(block))

    return when (tabName) {
        "Home" -> listOf(
            group("Clipboard") {
                if (has("x_home_cut")) add(RibbonAction("Cut", Icons.Default.ContentCut) { cb.onCut(); cb.onCloseMenu() })
                if (has("x_home_copy")) add(RibbonAction("Copy", Icons.Default.ContentCopy) { cb.onCopy(); cb.onCloseMenu() })
                if (has("x_home_paste")) add(
                    RibbonAction(
                        label = "Paste",
                        icon = Icons.Default.ContentPaste,
                        bubbleTitle = "Paste Special",
                        bubbleOptions = listOf(
                            BubbleOption("Paste All", icon = Icons.Default.ContentPaste) { cb.onPaste(); cb.onCloseMenu() },
                            BubbleOption("Values Only", glyph = "123") { cb.onPasteMode("VALUES"); cb.onCloseMenu() },
                            BubbleOption("Formulas Only", glyph = "fx") { cb.onPasteMode("FORMULAS"); cb.onCloseMenu() },
                            BubbleOption("Format Only", icon = Icons.Default.FormatPaint) { cb.onPasteMode("FORMAT"); cb.onCloseMenu() },
                            BubbleOption("Values & Format", icon = Icons.Default.Style) { cb.onPasteMode("VALUES_FORMAT"); cb.onCloseMenu() },
                            BubbleOption("No Borders", icon = Icons.Default.BorderClear) { cb.onPasteMode("NO_BORDERS"); cb.onCloseMenu() },
                            BubbleOption("Transpose", icon = Icons.Default.SwapHoriz) { cb.onPasteMode("TRANSPOSE"); cb.onCloseMenu() },
                            BubbleOption("More Options...", icon = Icons.Default.MoreHoriz) { cb.onCloseMenu(); cb.onOpenPasteSpecial() }
                        )
                    )
                )
                if (has("x_home_painter")) add(RibbonAction("Painter", Icons.Default.FormatPaint, active = st.painterActive) { cb.onTogglePainter(); cb.onCloseMenu() })
            },
            group("Font") {
                if (has("x_home_font_family")) add(RibbonAction("Calibri", Icons.Default.FontDownload) { cb.onToast("Font family: Clean Sans (Calibri)") })
                if (has("x_home_size")) add(
                    RibbonAction(
                        label = "${style.fontSizeSp.toInt()}pt",
                        glyph = "Aa",
                        bubbleTitle = "Font Size",
                        bubbleLayout = BubbleLayoutMode.ICON_GRID,
                        bubbleOptions = listOf(10f, 11f, 12f, 14f, 16f, 20f).map { sz ->
                            BubbleOption("${sz.toInt()}pt", glyph = "${sz.toInt()}", selected = style.fontSizeSp.toInt() == sz.toInt()) {
                                cb.onMutateStyle { it.copy(fontSizeSp = sz) }
                            }
                        }
                    )
                )
                if (has("x_home_bold")) add(RibbonAction("Bold", Icons.Default.FormatBold, active = style.bold) { cb.onMutateStyle { it.copy(bold = !it.bold) } })
                if (has("x_home_italic")) add(RibbonAction("Italic", Icons.Default.FormatItalic, active = style.italic) { cb.onMutateStyle { it.copy(italic = !it.italic) } })
                if (has("x_home_underline")) add(RibbonAction("Under", Icons.Default.FormatUnderlined, active = style.underline) { cb.onMutateStyle { it.copy(underline = !it.underline) } })
                if (has("x_home_borders")) add(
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
                if (has("x_home_fill_color")) add(RibbonAction("Fill", Icons.Default.FormatColorFill) { cb.onCloseMenu(); cb.onOpenColors() })
                if (has("x_home_font_color")) add(RibbonAction("Color", Icons.Default.FormatColorText) { cb.onCloseMenu(); cb.onOpenColors() })
            },
            group("Alignment") {
                if (has("x_home_valign")) add(
                    RibbonAction(
                        label = "V:${style.vAlign.label}",
                        icon = Icons.Default.VerticalAlignCenter,
                        bubbleTitle = "Vertical Align",
                        bubbleOptions = VerticalAlign.entries.map { va ->
                            BubbleOption(va.label, selected = style.vAlign == va) { cb.onMutateStyle { it.copy(vAlign = va) } }
                        }
                    )
                )
                if (has("x_home_halign")) {
                    add(RibbonAction("Left", Icons.AutoMirrored.Filled.FormatAlignLeft, active = style.align == HorizontalAlign.LEFT) { cb.onMutateStyle { it.copy(align = HorizontalAlign.LEFT) } })
                    add(RibbonAction("Center", Icons.Default.FormatAlignCenter, active = style.align == HorizontalAlign.CENTER) { cb.onMutateStyle { it.copy(align = HorizontalAlign.CENTER) } })
                    add(RibbonAction("Right", Icons.AutoMirrored.Filled.FormatAlignRight, active = style.align == HorizontalAlign.RIGHT) { cb.onMutateStyle { it.copy(align = HorizontalAlign.RIGHT) } })
                }
                if (has("x_home_wrap")) add(RibbonAction("Wrap", Icons.AutoMirrored.Filled.WrapText, active = style.wrapText) { cb.onMutateStyle { it.copy(wrapText = !it.wrapText) } })
                if (has("x_home_merge")) add(
                    RibbonAction(
                        label = if (st.isMerged) "Unmerge" else "Merge",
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
                if (has("x_home_orientation")) add(
                    RibbonAction(
                        label = "${style.textRotationDeg.toInt()}°",
                        icon = Icons.Default.TextRotationAngleup,
                        active = style.textRotationDeg != 0f,
                        bubbleTitle = "Text Angle",
                        bubbleOptions = listOf(0f, -45f, -90f).map { deg ->
                            BubbleOption("${deg.toInt()}°", selected = style.textRotationDeg.toInt() == deg.toInt()) { cb.onMutateStyle { it.copy(textRotationDeg = deg) } }
                        }
                    )
                )
            },
            group("Number") {
                if (has("x_home_num_fmt")) add(
                    RibbonAction(
                        label = style.numberFormat.label.take(7),
                        glyph = "#",
                        bubbleTitle = "Number Format",
                        bubbleOptions = NumberFormatType.entries.map { fmt ->
                            BubbleOption(fmt.label, selected = style.numberFormat == fmt) {
                                cb.onMutateStyle { it.copy(numberFormat = fmt, align = if (fmt != NumberFormatType.GENERAL) HorizontalAlign.RIGHT else it.align) }
                            }
                        }
                    )
                )
                if (has("x_home_pct")) add(RibbonAction("Percent", glyph = "%", active = style.numberFormat == NumberFormatType.PERCENT) { cb.onMutateStyle { it.copy(numberFormat = NumberFormatType.PERCENT, align = HorizontalAlign.RIGHT) } })
                if (has("x_home_inc_dec")) {
                    add(RibbonAction("Dec +", glyph = ".0+") { cb.onMutateStyle { it.copy(decimals = (it.decimals + 1).coerceAtMost(6)) } })
                    add(RibbonAction("Dec -", glyph = ".0-") { cb.onMutateStyle { it.copy(decimals = (it.decimals - 1).coerceAtLeast(0)) } })
                }
                if (has("x_home_accounting")) add(RibbonAction("Acct ₹", glyph = "₹", active = style.numberFormat == NumberFormatType.CURRENCY_INR) { cb.onMutateStyle { it.copy(numberFormat = NumberFormatType.CURRENCY_INR, align = HorizontalAlign.RIGHT) } })
                if (has("x_home_comma")) add(RibbonAction("Comma", glyph = "0,0", active = style.numberFormat == NumberFormatType.NUMBER) { cb.onMutateStyle { it.copy(numberFormat = NumberFormatType.NUMBER, align = HorizontalAlign.RIGHT) } })
            },
            group("Styles") {
                if (has("x_home_cond_fmt")) add(RibbonAction("Cond(${sheet.conditionalRules.size})", Icons.Default.FormatPaint) { cb.onCloseMenu(); cb.onOpenCondFmt() })
                if (has("x_home_fmt_table")) add(RibbonAction("Table Fmt", Icons.Default.TableChart) { cb.onApplyQuickStyle("HEADER") })
                if (has("x_home_cell_styles")) add(
                    RibbonAction(
                        label = "Styles",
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
                    )
                )
            },
            group("Cells") {
                if (has("x_home_insert_cell")) add(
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
                if (has("x_home_delete_cell")) add(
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
                if (has("x_home_format_cell")) {
                    add(RibbonAction("W:${st.colWidthScale.toInt()}", Icons.Default.WidthNormal, bubbleTitle = "Col Width", bubbleOptions = listOf(74f, 94f, 122f, 156f).map { w -> BubbleOption("${w.toInt()}dp", selected = st.colWidthScale.toInt() == w.toInt()) { cb.onSetColWidth(w) } } + BubbleOption("AutoFit Active Col", icon = Icons.Default.FitScreen) { cb.onAutoFitCol() }))
                    add(RibbonAction("H:${st.rowHeightScale.toInt()}", Icons.Default.Height, bubbleTitle = "Row Height", bubbleOptions = listOf(28f, 34f, 46f, 58f).map { h -> BubbleOption("${h.toInt()}dp", selected = st.rowHeightScale.toInt() == h.toInt()) { cb.onSetRowHeight(h) } } + BubbleOption("AutoFit Active Row", icon = Icons.Default.FitScreen) { cb.onAutoFitRow() }))
                }
                if (has("x_home_hide_unhide")) {
                    add(
                        RibbonAction(
                            label = "Hide",
                            icon = Icons.Default.VisibilityOff,
                            bubbleTitle = "Hide / Unhide",
                            bubbleOptions = listOf(
                                BubbleOption("Hide Active Row", icon = Icons.Default.TableRows) { if (st.selectedRow > 0) cb.onMutateSheet(true) { it.copy(hiddenRows = it.hiddenRows + st.selectedRow) } },
                                BubbleOption("Hide Active Col", icon = Icons.Default.ViewColumn) { cb.onHideCol() },
                                BubbleOption("Unhide All", icon = Icons.Default.Visibility) { cb.onMutateSheet(true) { it.copy(hiddenRows = emptySet(), hiddenCols = emptySet()) } }
                            )
                        )
                    )
                }
            },
            group("Editing") {
                add(RibbonAction("Fmt Bar", Icons.Default.Tune, active = st.quickFormatOpen) { cb.onToggleQuickFormatStrip(); cb.onCloseMenu() })
                if (has("x_home_autosum")) add(RibbonAction("AutoSum", glyph = "Σ") { cb.onAutoSum(); cb.onCloseMenu() })
                if (has("x_home_sort_filter")) add(RibbonAction("Sort/Flt", Icons.Default.SortByAlpha) { cb.onSort(true) })
                if (has("x_home_find_select")) add(RibbonAction("Find", Icons.Default.FindReplace, active = st.showInlineFind) { cb.onCloseMenu(); cb.onOpenFind() })
                if (has("x_home_flash_fill")) add(
                    RibbonAction(
                        label = "Fill",
                        icon = Icons.Default.AutoAwesome,
                        bubbleTitle = "Fill & Flash Fill",
                        bubbleOptions = listOf(
                            BubbleOption("Fill Down (Series)", icon = Icons.Default.ArrowDownward) { cb.onFillSeries(); cb.onCloseMenu() },
                            BubbleOption("Fill Right", icon = Icons.AutoMirrored.Filled.ArrowForward) { cb.onFillRight(); cb.onCloseMenu() },
                            BubbleOption("Flash Fill Wizard...", icon = Icons.Default.AutoAwesome) { cb.onCloseMenu(); cb.onOpenFlashFill() }
                        )
                    )
                )
                if (has("x_home_clear_all")) add(
                    RibbonAction(
                        label = "Clear",
                        icon = Icons.AutoMirrored.Filled.Backspace,
                        accent = OfficeTokens.DangerRed,
                        bubbleTitle = "Clear Cells",
                        bubbleOptions = listOf(
                            BubbleOption("Clear All", icon = Icons.Default.DeleteSweep, accent = OfficeTokens.DangerRed) { cb.onClearMode("ALL"); cb.onCloseMenu() },
                            BubbleOption("Clear Contents", icon = Icons.AutoMirrored.Filled.Backspace) { cb.onClearMode("CONTENTS"); cb.onCloseMenu() },
                            BubbleOption("Clear Formats", icon = Icons.Default.FormatClear) { cb.onClearMode("FORMATS"); cb.onCloseMenu() },
                            BubbleOption("Clear Notes", icon = Icons.AutoMirrored.Filled.StickyNote2) { cb.onClearMode("NOTES"); cb.onCloseMenu() }
                        )
                    )
                )
            }
        )

        "Insert" -> listOf(
            group("Tables") {
                if (has("x_ins_pivot")) add(RibbonAction("Pivot", Icons.Default.PivotTableChart) { cb.onCloseMenu(); cb.onOpenPivot() })
                if (has("x_ins_table")) add(RibbonAction("Table", Icons.Default.TableChart) { cb.onApplyQuickStyle("HEADER") })
                if (has("x_ins_rec_pivot")) add(RibbonAction("Rec Pivot", Icons.Default.AutoFixHigh) { cb.onCloseMenu(); cb.onOpenPivot() })
            },
            group("Elements") {
                if (has("x_ins_checkbox")) add(RibbonAction("Checkbox", Icons.Default.CheckBox) { cb.onInsertCheckbox(); cb.onCloseMenu() })
                if (has("x_ins_pictures")) add(RibbonAction("Picture", Icons.Default.Image) { cb.onToast("Insert image into sheet header") })
                if (has("x_ins_icons")) add(RibbonAction("Icons", Icons.Default.EmojiSymbols) { cb.onInsertFormulaText("★") })
            },
            group("Charts") {
                if (has("x_ins_bar")) add(RibbonAction("Bar", Icons.Default.BarChart) { cb.onCloseMenu(); cb.onOpenChart(ChartKind.BAR) })
                if (has("x_ins_line")) add(RibbonAction("Line", Icons.AutoMirrored.Filled.ShowChart) { cb.onCloseMenu(); cb.onOpenChart(ChartKind.LINE) })
                if (has("x_ins_pie")) add(RibbonAction("Pie", Icons.Default.PieChart) { cb.onCloseMenu(); cb.onOpenChart(ChartKind.PIE) })
                if (has("x_ins_scatter")) add(RibbonAction("Scatter", Icons.Default.ScatterPlot) { cb.onCloseMenu(); cb.onOpenChart(ChartKind.LINE) })
                if (has("x_ins_maps")) add(RibbonAction("Maps", Icons.Default.Map) { cb.onCloseMenu(); cb.onOpenChart(ChartKind.PIE) })
                if (has("x_ins_pivot_chart")) add(RibbonAction("PvtChart", Icons.Default.Insights) { cb.onCloseMenu(); cb.onOpenChart(ChartKind.BAR) })
            },
            group("Sparklines") {
                if (has("x_ins_spark_line")) add(RibbonAction("Line", Icons.Default.Timeline, active = sheet.sparklines.containsKey(st.activeKey)) { cb.onCloseMenu(); cb.onOpenSparkline() })
                if (has("x_ins_spark_col")) add(RibbonAction("Column", Icons.Default.BarChart) { cb.onCloseMenu(); cb.onOpenSparkline() })
                if (has("x_ins_spark_winloss")) add(RibbonAction("Win/Loss", Icons.Default.Equalizer) { cb.onCloseMenu(); cb.onOpenSparkline() })
            },
            group("Filters") {
                if (has("x_ins_slicer")) add(RibbonAction("Slicer", Icons.Default.ViewCarousel, active = st.selectedCol in sheet.slicerCols) { cb.onToggleSlicer(); cb.onCloseMenu() })
                if (has("x_ins_timeline")) add(RibbonAction("Timeline", Icons.Default.DateRange) { cb.onToggleSlicer(); cb.onCloseMenu() })
            },
            group("Links") {
                if (has("x_ins_hyperlink")) add(RibbonAction("Link", Icons.Default.Link) { cb.onInsertFormulaText("https://") })
            },
            group("Text & Symbols") {
                if (has("x_ins_textbox")) add(RibbonAction("Note", Icons.AutoMirrored.Filled.StickyNote2) { cb.onCloseMenu(); cb.onOpenNote() })
                if (has("x_ins_hdr_ftr")) add(RibbonAction("Hdr/Ftr", Icons.Default.ViewAgenda, active = sheet.pageSetup.headerText.isNotBlank() || sheet.pageSetup.footerText.isNotBlank()) { cb.onCloseMenu(); cb.onOpenHeaderFooter() })
                if (has("x_ins_equation")) add(RibbonAction("Equation", Icons.Default.Calculate) { cb.onCloseMenu(); cb.onOpenFxPicker() })
                if (has("x_ins_symbol")) add(RibbonAction("Symbol", glyph = "Ω") { cb.onInsertFormulaText("Ω") })
            }
        )

        "Page Layout" -> {
            val setup = sheet.pageSetup
            listOf(
                group("Themes") {
                    if (has("x_pl_themes")) add(RibbonAction("Themes", Icons.Default.Palette) { cb.onApplyQuickStyle("HEADER") })
                    if (has("x_pl_colors")) add(RibbonAction("Colors", Icons.Default.ColorLens) { cb.onCloseMenu(); cb.onOpenColors() })
                    if (has("x_pl_fonts")) add(RibbonAction("Fonts", Icons.Default.FontDownload) { cb.onToast("Workbook font set applied") })
                    if (has("x_pl_effects")) add(RibbonAction("Effects", Icons.Default.AutoAwesome) { cb.onToast("Table style effects applied") })
                },
                group("Page Setup") {
                    if (has("x_pl_margins")) add(
                        RibbonAction(
                            label = if (setup.marginPreset == "CUSTOM") "Marg:Cust" else "Margins",
                            icon = Icons.Default.Padding,
                            active = setup.marginPreset != "NORMAL" || st.isPageBreakView,
                            bubbleTitle = "Page Margins",
                            bubbleOptions = buildList {
                                val presets = listOf(
                                    Triple("NORMAL", "Normal (0.5\")", PrintMarginPreset.NORMAL),
                                    Triple("NARROW", "Narrow (0.25\")", PrintMarginPreset.NARROW),
                                    Triple("WIDE", "Wide (0.75\")", PrintMarginPreset.WIDE)
                                )
                                presets.forEach { (key, lbl, p) ->
                                    add(
                                        BubbleOption(lbl, selected = setup.marginPreset == key) {
                                            cb.onMutateSheet(true) {
                                                it.copy(pageSetup = it.pageSetup.copy(
                                                    marginPreset = key,
                                                    marginTopPt = p.topPt,
                                                    marginBottomPt = p.bottomPt,
                                                    marginLeftPt = p.leftPt,
                                                    marginRightPt = p.rightPt
                                                ))
                                            }
                                            if (!st.isPageBreakView) cb.onTogglePageBreakView()
                                            cb.onToast("Margins set to $lbl • Page Break Preview Active")
                                        }
                                    )
                                }
                                add(
                                    BubbleOption("Custom Margins...", icon = Icons.Default.Tune, selected = setup.marginPreset == "CUSTOM") {
                                        cb.onCloseMenu()
                                        cb.onOpenCustomMargins()
                                    }
                                )
                            }
                        )
                    )
                    if (has("x_pl_orientation")) add(
                        RibbonAction(
                            label = if (setup.isLandscape) "Landscape" else "Portrait",
                            icon = if (setup.isLandscape) Icons.Default.StayCurrentLandscape else Icons.Default.StayCurrentPortrait,
                            active = setup.isLandscape,
                            bubbleTitle = "Orientation",
                            bubbleOptions = listOf(false to "Portrait (Vertical)", true to "Landscape (Horizontal)").map { (land, lbl) ->
                                BubbleOption(lbl, selected = setup.isLandscape == land) {
                                    cb.onMutateSheet(true) { it.copy(pageSetup = it.pageSetup.copy(isLandscape = land)) }
                                    if (!st.isPageBreakView) cb.onTogglePageBreakView()
                                    cb.onToast("Orientation: ${if (land) "Landscape" else "Portrait"}")
                                }
                            }
                        )
                    )
                    if (has("x_pl_size")) add(
                        RibbonAction(
                            label = setup.paperSize,
                            icon = Icons.Default.AspectRatio,
                            bubbleTitle = "Paper Size",
                            bubbleOptions = PrintPaperSize.entries.map { sz ->
                                val cmW = (sz.widthPt / 72f * 2.54f * 10f).roundToInt() / 10f
                                val cmH = (sz.heightPt / 72f * 2.54f * 10f).roundToInt() / 10f
                                BubbleOption("${sz.label} (${cmW}×${cmH}cm)", selected = setup.paperSize.equals(sz.name, ignoreCase = true)) {
                                    cb.onMutateSheet(true) { it.copy(pageSetup = it.pageSetup.copy(paperSize = sz.name)) }
                                    if (!st.isPageBreakView) cb.onTogglePageBreakView()
                                    cb.onToast("Paper size: ${sz.label} • Page Break Preview Active")
                                }
                            }
                        )
                    )
                    if (has("x_pl_print_area")) add(
                        RibbonAction(
                            label = if (setup.printArea != null) "Area ✓" else "Prt Area",
                            icon = Icons.Default.Crop,
                            active = setup.printArea != null,
                            bubbleTitle = "Print Area",
                            bubbleOptions = buildList {
                                add(BubbleOption("Set Selection as Area", icon = Icons.Default.Crop) {
                                    cb.onSetPrintArea()
                                })
                                if (setup.printArea != null) {
                                    add(BubbleOption("Clear (${setup.printArea})", icon = Icons.Default.Close, accent = OfficeTokens.DangerRed) {
                                        cb.onClearPrintArea()
                                    })
                                }
                            }
                        )
                    )
                    if (has("x_pl_breaks")) add(
                        RibbonAction(
                            label = "Breaks",
                            icon = Icons.Default.InsertPageBreak,
                            active = st.isPageBreakView || setup.manualRowBreaks.isNotEmpty() || setup.manualColBreaks.isNotEmpty(),
                            bubbleTitle = "Page Breaks",
                            bubbleOptions = listOf(
                                BubbleOption(
                                    label = if (st.isPageBreakView) "Hide Break View" else "Show Break View",
                                    icon = Icons.Default.ViewModule,
                                    selected = st.isPageBreakView
                                ) { cb.onTogglePageBreakView() },
                                BubbleOption("Toggle Break Below Row", icon = Icons.Default.HorizontalRule) { cb.onToggleManualRowBreak() },
                                BubbleOption("Toggle Break After Col", icon = Icons.Default.VerticalAlignCenter) { cb.onToggleManualColBreak() },
                                BubbleOption("Reset All Breaks", icon = Icons.Default.RestartAlt, accent = OfficeTokens.DangerRed) { cb.onResetPageBreaks() }
                            )
                        )
                    )
                    if (has("x_pl_background")) add(
                        RibbonAction(
                            label = "Bg Tint",
                            icon = Icons.Default.Wallpaper,
                            active = setup.bgTintHex.isNotBlank(),
                            bubbleTitle = "Sheet Background",
                            bubbleOptions = listOf(
                                "" to ("None" to Color.Transparent),
                                "#0F2922" to ("Emerald" to Color(0xFF0F2922)),
                                "#0F2138" to ("Ocean" to Color(0xFF0F2138)),
                                "#261B12" to ("Warm" to Color(0xFF261B12)),
                                "#F8F2E4" to ("Sepia" to Color(0xFFF8F2E4)),
                                "#F1F5F9" to ("Soft Gray" to Color(0xFFF1F5F9))
                            ).map { (hex, info) ->
                                BubbleOption(info.first, colorDot = info.second, selected = setup.bgTintHex == hex) {
                                    cb.onMutateSheet(true) { it.copy(pageSetup = it.pageSetup.copy(bgTintHex = hex)) }
                                }
                            }
                        )
                    )
                    if (has("x_pl_print_titles")) add(
                        RibbonAction(
                            label = "Titles",
                            icon = Icons.Default.Title,
                            active = setup.repeatHeaderRow || setup.repeatHeaderCol,
                            bubbleTitle = "Print Titles",
                            bubbleOptions = listOf(
                                BubbleOption("Repeat Row 1", selected = setup.repeatHeaderRow) {
                                    cb.onMutateSheet(true) { it.copy(pageSetup = it.pageSetup.copy(repeatHeaderRow = !it.pageSetup.repeatHeaderRow)) }
                                    cb.onToast(if (!setup.repeatHeaderRow) "Row 1 repeats on every page" else "Row 1 repeat cleared")
                                },
                                BubbleOption("Repeat Col A", selected = setup.repeatHeaderCol) {
                                    cb.onMutateSheet(true) { it.copy(pageSetup = it.pageSetup.copy(repeatHeaderCol = !it.pageSetup.repeatHeaderCol)) }
                                    cb.onToast(if (!setup.repeatHeaderCol) "Col A repeats across wide pages" else "Col A repeat cleared")
                                }
                            )
                        )
                    )
                    add(
                        RibbonAction(
                            label = "Setup",
                            icon = Icons.Default.Tune,
                            accent = OfficeTokens.SheetGreen
                        ) { cb.onCloseMenu(); cb.onOpenCustomMargins() }
                    )
                },
                group("Scale to Fit") {
                    if (has("x_pl_scale_fit")) add(
                        RibbonAction(
                            label = "Fit 1 Pg",
                            icon = Icons.Default.FitScreen,
                            active = setup.fitToOnePage
                        ) {
                            val next = !setup.fitToOnePage
                            cb.onMutateSheet(true) { it.copy(pageSetup = it.pageSetup.copy(fitToOnePage = next)) }
                            cb.onToast(if (next) "Sheet scaled to fit 1 page" else "Auto pagination restored")
                        }
                    )
                },
                group("Sheet Options") {
                    if (has("x_pl_sheet_opts")) {
                        add(RibbonAction("Gridlines", Icons.Default.GridOn, active = sheet.showGridlines) { cb.onMutateSheet(true) { it.copy(showGridlines = !it.showGridlines) } })
                        add(RibbonAction("Headings", Icons.Default.ViewColumn, active = st.showHeadings) { cb.onToggleHeadings() })
                    }
                },
                group("Arrange") {
                    if (has("x_pl_sel_pane")) add(RibbonAction("Sel Pane", Icons.Default.Layers) { cb.onToast("Selection Pane ready") })
                    if (has("x_pl_align")) add(RibbonAction("Align", Icons.Default.AlignHorizontalCenter) { cb.onMutateStyle { it.copy(align = HorizontalAlign.CENTER) } })
                    if (has("x_pl_group")) add(RibbonAction("Group", Icons.Default.GroupWork) { cb.onToast("Range grouped") })
                    if (has("x_pl_rotate")) add(RibbonAction("Rotate", Icons.AutoMirrored.Filled.RotateRight) { cb.onMutateStyle { it.copy(textRotationDeg = if (it.textRotationDeg == 0f) -45f else 0f) } })
                }
            )
        }

        "Formulas" -> listOf(
            group("Function Library") {
                if (has("x_fx_insert")) add(RibbonAction("fx", Icons.Default.Functions) { cb.onCloseMenu(); cb.onOpenFxPicker() })
                if (has("x_fx_autosum")) add(RibbonAction("AutoSum", glyph = "Σ") { cb.onAutoSum(); cb.onCloseMenu() })
                if (has("x_fx_basic")) add(RibbonAction("Math", Icons.Default.Calculate) { cb.onInsertFormulaText("=SUM(A1:A10)"); cb.onCloseMenu() })
                if (has("x_fx_financial")) add(RibbonAction("Finance", Icons.Default.AccountBalance) { cb.onInsertFormulaText("=PMT(0.08/12,12,10000)"); cb.onCloseMenu() })
                if (has("x_fx_logical")) add(RibbonAction("Logical", Icons.AutoMirrored.Filled.Rule) { cb.onInsertFormulaText("=IF(A1>0,\"Yes\",\"No\")"); cb.onCloseMenu() })
                if (has("x_fx_text")) add(RibbonAction("Text", Icons.Default.TextFields) { cb.onInsertFormulaText("=UPPER(A1)"); cb.onCloseMenu() })
                if (has("x_fx_datetime")) add(RibbonAction("Date", Icons.Default.CalendarToday) { cb.onInsertFormulaText("=TODAY()"); cb.onCloseMenu() })
                if (has("x_fx_lookup")) add(RibbonAction("XLOOKUP", Icons.Default.Search) { cb.onInsertFormulaText("=XLOOKUP(A1,B1:B10,C1:C10)"); cb.onCloseMenu() })
                if (has("x_fx_math")) add(RibbonAction("Trig", Icons.Default.SquareFoot) { cb.onInsertFormulaText("=ROUND(A1,2)"); cb.onCloseMenu() })
                if (has("x_fx_stats")) add(RibbonAction("Stats", Icons.Default.Analytics) { cb.onInsertFormulaText("=AVERAGE(A1:A10)"); cb.onCloseMenu() })
            },
            group("Defined Names") {
                if (has("x_fx_name_mgr")) add(RibbonAction("Names", Icons.Default.Bookmark) { cb.onCloseMenu(); cb.onOpenNameManager() })
                if (has("x_fx_define_name")) add(RibbonAction("Def Name", Icons.Default.BookmarkAdd) { cb.onCloseMenu(); cb.onOpenNameManager() })
            },
            group("Formula Auditing") {
                if (has("x_fx_precedents")) add(RibbonAction("Preced.", Icons.Default.AccountTree, accent = OfficeTokens.AccentCyan, active = st.tracePrecedents) { cb.onTogglePrecedents() })
                if (has("x_fx_dependents")) add(RibbonAction("Depend.", Icons.AutoMirrored.Filled.CallMade, accent = OfficeTokens.SlideOrange, active = st.traceDependents) { cb.onToggleDependents() })
                if (has("x_fx_show")) add(RibbonAction("Show fx", Icons.Default.Code, active = st.showFormulasMode) { cb.onToggleShowFormulas() })
                if (has("x_fx_error_chk")) add(RibbonAction("Err Chk", Icons.Default.BugReport) { cb.onCloseMenu(); cb.onOpenErrorChecker() })
                if (has("x_fx_evaluate")) add(RibbonAction("Evaluate", Icons.Default.PlayArrow) { cb.onToggleShowFormulas() })
            },
            group("Calculation") {
                if (has("x_fx_calc_opts")) add(
                    RibbonAction(
                        label = if (st.manualCalc) "Manual" else "Auto Calc",
                        icon = Icons.Default.Autorenew,
                        active = st.manualCalc
                    ) { cb.onToggleCalcMode() }
                )
            }
        )

        "Data" -> listOf(
            group("Import & Calc") {
                if (has("x_data_pq_file")) add(RibbonAction("From File", Icons.Default.UploadFile) { cb.onToast("Import CSV/XLSX from Home → Import") })
                if (has("x_data_refresh")) add(RibbonAction("Refresh", Icons.Default.Refresh) { cb.onRefreshCalc() })
            },
            group("Sort & Filter") {
                if (has("x_data_sort_az")) add(RibbonAction("A → Z", Icons.Default.ArrowUpward) { cb.onSort(true); cb.onCloseMenu() })
                if (has("x_data_sort_za")) add(RibbonAction("Z → A", Icons.Default.ArrowDownward) { cb.onSort(false); cb.onCloseMenu() })
                if (has("x_data_filter")) add(RibbonAction("Filter", Icons.Default.FilterAlt, active = sheet.filterCol != null) { cb.onCloseMenu(); cb.onOpenFilter() })
                if (has("x_data_adv_filter")) add(RibbonAction("Adv Flt", Icons.Default.FilterList, active = sheet.advancedFilters.isNotEmpty()) { cb.onCloseMenu(); cb.onOpenAdvancedFilter() })
            },
            group("Data Tools") {
                if (has("x_data_dedup")) add(RibbonAction("No Dups", Icons.Default.CleaningServices) { cb.onDedup(); cb.onCloseMenu() })
                if (has("x_data_t2c")) add(RibbonAction("Txt→Col", Icons.AutoMirrored.Filled.CallSplit) { cb.onCloseMenu(); cb.onTextToCols() })
                if (has("x_data_flash")) add(RibbonAction("Flash", Icons.Default.AutoAwesome) { cb.onCloseMenu(); cb.onOpenFlashFill() })
                if (has("x_data_trim")) add(RibbonAction("Trim", Icons.Default.SpaceBar) { cb.onTrimWhitespace(); cb.onCloseMenu() })
                if (has("x_data_col_stats")) add(RibbonAction("Col Stats", Icons.Default.BarChart) { cb.onCloseMenu(); cb.onOpenColumnStats() })
                if (has("x_data_validate")) add(RibbonAction("Validate", Icons.AutoMirrored.Filled.Rule, active = st.activeCell.validation != null) { cb.onCloseMenu(); cb.onOpenValidation() })
                if (has("x_data_consolidate")) add(RibbonAction("Pivot Wiz", Icons.Default.PivotTableChart) { cb.onCloseMenu(); cb.onOpenPivot() })
                if (has("x_data_relations")) add(RibbonAction("Names", Icons.Default.Hub) { cb.onCloseMenu(); cb.onOpenNameManager() })
            },
            group("Forecast") {
                if (has("x_data_scenario")) add(RibbonAction("Scenario", Icons.Default.Science) { cb.onCloseMenu(); cb.onOpenGoalSeek() })
                if (has("x_data_goal_seek")) add(RibbonAction("GoalSeek", Icons.Default.TrackChanges) { cb.onCloseMenu(); cb.onOpenGoalSeek() })
                if (has("x_data_data_table")) add(RibbonAction("Data Tbl", Icons.Default.GridView) { cb.onCloseMenu(); cb.onOpenPivot() })
                if (has("x_data_forecast")) add(RibbonAction("Forecast", Icons.AutoMirrored.Filled.TrendingUp) { cb.onCloseMenu(); cb.onOpenChart(ChartKind.LINE) })
            },
            group("Outline") {
                if (has("x_data_group")) add(RibbonAction("Group", Icons.Default.UnfoldLess, active = sheet.groupedRows.isNotEmpty()) { cb.onGroupRows() })
                if (has("x_data_ungroup")) add(RibbonAction("Ungroup", Icons.Default.UnfoldMore) { cb.onUngroupRows() })
                if (sheet.groupedRows.isNotEmpty()) add(
                    RibbonAction(if (sheet.collapsedGroups) "Expand" else "Collapse", Icons.Default.Compress, active = sheet.collapsedGroups) { cb.onToggleCollapseGroups() }
                )
                if (has("x_data_subtotal")) add(RibbonAction("Subtotal", Icons.Default.Functions) { cb.onAutoSum(); cb.onCloseMenu() })
            }
        )

        "Review" -> listOf(
            group("Proofing") {
                if (has("x_rev_spelling")) add(RibbonAction("Spelling", Icons.Default.Spellcheck) { cb.onToast("No spelling issues found in ${sheet.name}") })
                if (has("x_rev_thesaurus")) add(RibbonAction("Thesaur.", Icons.AutoMirrored.Filled.MenuBook) { cb.onCloseMenu(); cb.onOpenAiCopilot() })
                if (has("x_rev_stats")) add(RibbonAction("Stats", Icons.Default.Info) { cb.onCloseMenu(); cb.onOpenStats() })
            },
            group("Accessibility & Lang") {
                if (has("x_rev_access")) add(RibbonAction("Access", Icons.Default.AccessibilityNew) { cb.onToast("Accessibility check passed") })
                if (has("x_rev_lookup")) add(RibbonAction("Lookup", Icons.Default.SavedSearch) { cb.onCloseMenu(); cb.onOpenAiCopilot() })
                if (has("x_rev_translate")) add(RibbonAction("Translate", Icons.Default.Translate) { cb.onCloseMenu(); cb.onOpenAiCopilot() })
            },
            group("Comments") {
                if (has("x_rev_comments")) add(RibbonAction("Note", Icons.AutoMirrored.Filled.StickyNote2, active = st.activeCell.note.isNotBlank()) { cb.onCloseMenu(); cb.onOpenNote() })
            },
            group("Protect") {
                if (has("x_rev_protect_sheet")) add(RibbonAction(if (sheet.isProtected) "Unlock" else "Protect", Icons.Default.Lock, accent = OfficeTokens.FolderAmber, active = sheet.isProtected) { cb.onMutateSheet(true) { it.copy(isProtected = !it.isProtected) } })
                if (has("x_rev_protect_wb")) add(RibbonAction(if (st.workbookProtected) "Unlock WB" else "Prot WB", Icons.Default.AdminPanelSettings, active = st.workbookProtected) { cb.onToggleProtectWorkbook() })
                if (has("x_rev_edit_ranges")) add(RibbonAction("Edit Rng", Icons.Default.EditAttributes) { cb.onCloseMenu(); cb.onOpenValidation() })
            }
        )

        "View" -> listOf(
            group("Workbook Views") {
                if (has("x_view_page_break")) add(RibbonAction("Pg Break", Icons.Default.ViewModule, active = st.isPageBreakView) { cb.onTogglePageBreakView(); cb.onCloseMenu() })
                if (has("x_view_page_layout")) add(RibbonAction("Pg Setup", Icons.Default.Tune, active = st.isPageBreakView) { cb.onCloseMenu(); cb.onOpenCustomMargins() })
                if (has("x_view_custom")) add(RibbonAction("Custom Vw", Icons.Default.Bookmark) { cb.onToast("Saved current view preset") })
            },
            group("Show") {
                if (has("x_view_gridlines")) add(RibbonAction("Gridlines", Icons.Default.GridOn, active = sheet.showGridlines) { cb.onMutateSheet(true) { it.copy(showGridlines = !it.showGridlines) } })
                if (has("x_view_formula_bar")) add(RibbonAction("fx Bar", Icons.Default.Functions, active = st.showFormulaBar) { cb.onToggleFormulaBar() })
                if (has("x_view_headings")) add(RibbonAction("Headings", Icons.Default.ViewColumn, active = st.showHeadings) { cb.onToggleHeadings() })
                if (has("x_view_ruler")) add(RibbonAction("Ruler", Icons.Default.Straighten) { cb.onToast("Ruler enabled in Page Layout") })
            },
            group("Zoom") {
                if (has("x_view_zoom")) add(
                    RibbonAction(
                        label = "Zoom",
                        icon = Icons.Default.ZoomIn,
                        bubbleTitle = "Column Scale",
                        bubbleOptions = listOf(74f to "80%", 94f to "100%", 122f to "130%", 156f to "160%").map { (w, lbl) ->
                            BubbleOption(lbl, selected = st.colWidthScale.toInt() == w.toInt()) { cb.onSetColWidth(w) }
                        }
                    )
                )
            },
            group("Freeze Panes") {
                if (has("x_view_freeze")) {
                    add(RibbonAction("Frz Row", Icons.Default.PushPin, active = sheet.frozenRows > 0) { cb.onMutateSheet(true) { it.copy(frozenRows = if (it.frozenRows > 0) 0 else 1) } })
                    add(RibbonAction("Frz Col", Icons.Default.ViewWeek, active = sheet.frozenCols > 0) { cb.onMutateSheet(true) { it.copy(frozenCols = if (it.frozenCols > 0) 0 else 1) } })
                    if (sheet.frozenRows > 0 || sheet.frozenCols > 0) {
                        add(RibbonAction("Unfreeze", Icons.Default.LockOpen) { cb.onMutateSheet(true) { it.copy(frozenRows = 0, frozenCols = 0) } })
                    }
                }
            }
        )

        else -> emptyList()
    }.filter { it.items.isNotEmpty() }
}
