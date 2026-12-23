package shree.office.officesuite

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderAll
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoveDown
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PivotTableChart
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignCenter
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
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
import shree.office.model.RibbonRegistry
import shree.office.model.SuiteRibbonConfig
import shree.office.model.WorkspaceRibbonMode

// Resolves visible spreadsheet ribbon tabs dynamically based on Essential / Advanced (Pro) / Custom config
fun wsSheetsVisibleTabs(config: SuiteRibbonConfig): List<WsSheetsRibbonTab> {
    val activeNames = config.activeTabsFor(RibbonRegistry.EXCEL_TREE).map { it.name }.toSet()
    val ordered = listOf(
        WsSheetsRibbonTab.HOME to "Home",
        WsSheetsRibbonTab.INSERT to "Insert",
        WsSheetsRibbonTab.DRAW to "Draw",
        WsSheetsRibbonTab.PAGE_LAYOUT to "Page Layout",
        WsSheetsRibbonTab.FORMULAS to "Formulas",
        WsSheetsRibbonTab.DATA to "Data",
        WsSheetsRibbonTab.REVIEW to "Review",
        WsSheetsRibbonTab.VIEW to "View"
    ).filter { (_, name) -> name in activeNames }.map { it.first }
    return ordered.ifEmpty { listOf(WsSheetsRibbonTab.HOME) }
}

// Helper evaluating whether a specific spreadsheet ribbon tool ID is active under current profile
internal fun SuiteRibbonConfig.isSheetToolOn(toolId: String): Boolean {
    if (mode == WorkspaceRibbonMode.PRO) return true
    val tool = RibbonRegistry.EXCEL_TREE
        .flatMap { it.groups }
        .flatMap { it.tools }
        .firstOrNull { it.id == toolId } ?: return false
    return isToolActive(tool)
}

// Resolves default group keys per Sheets tab for per-tab collapsible state
private fun sheetTabGroupKeys(tab: WsSheetsRibbonTab): List<String> = when (tab) {
    WsSheetsRibbonTab.HOME -> listOf("CLIP", "FONT", "ALIGN", "NUM", "STYLE", "CELL", "EDIT")
    WsSheetsRibbonTab.INSERT -> listOf("TBL", "ILL", "CHT", "SPK", "CTL", "TXT")
    WsSheetsRibbonTab.DRAW -> listOf("DRAW", "CONV")
    WsSheetsRibbonTab.PAGE_LAYOUT -> listOf("SETUP", "SCALE", "OPTS")
    WsSheetsRibbonTab.FORMULAS -> listOf("LIB", "NAME", "AUDIT")
    WsSheetsRibbonTab.DATA -> listOf("IMP", "SORT", "TOOL", "FCST", "OUT")
    WsSheetsRibbonTab.REVIEW -> listOf("PROOF", "CMT", "PROT")
    WsSheetsRibbonTab.VIEW -> listOf("VIEW", "SHOW", "FRZ", "ZOOM")
    WsSheetsRibbonTab.FILE -> emptyList()
}

// Primary mobile groups start expanded while secondary groups stay collapsed for fast thumb access
private fun sheetTabDefaultExpanded(tab: WsSheetsRibbonTab): Set<String> = when (tab) {
    WsSheetsRibbonTab.HOME -> setOf("CLIP", "FONT", "ALIGN")
    WsSheetsRibbonTab.INSERT -> setOf("TBL", "ILL", "CHT")
    WsSheetsRibbonTab.DRAW -> setOf("DRAW", "CONV")
    WsSheetsRibbonTab.PAGE_LAYOUT -> setOf("SETUP", "SCALE")
    WsSheetsRibbonTab.FORMULAS -> setOf("LIB", "AUDIT")
    WsSheetsRibbonTab.DATA -> setOf("SORT", "TOOL")
    WsSheetsRibbonTab.REVIEW -> setOf("PROOF", "CMT", "PROT")
    WsSheetsRibbonTab.VIEW -> setOf("VIEW", "SHOW")
    WsSheetsRibbonTab.FILE -> emptySet()
}

@Composable
fun WsSheetsRibbon(
    tab: WsSheetsRibbonTab,
    ribbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(mode = WorkspaceRibbonMode.PRO),
    activeStyle: WsCellStyle,
    activeDrawTool: WsDrawTool,
    pageSetup: WsPageSetup,
    showGridlines: Boolean,
    showHeadings: Boolean,
    showFormulas: Boolean,
    hasFilter: Boolean,
    isProtected: Boolean = false,
    formatPainterActive: Boolean = false,
    namedRanges: Map<String, String>,
    onPasteMode: (String) -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onToggleFormatPainter: () -> Unit = {},
    onUpdateStyle: (WsCellStyle.() -> WsCellStyle) -> Unit,
    onMergeAction: (String) -> Unit,
    onInsertFunction: (String) -> Unit,
    onCondRule: (WsCondRuleType?) -> Unit,
    onFormatTable: (headerBg: Color, headerFg: Color, stripeBg: Color) -> Unit,
    onInsertAction: (String) -> Unit,
    onInsertChart: (WsChartType) -> Unit,
    onInsertSymbol: (String) -> Unit,
    onSelectDrawTool: (WsDrawTool) -> Unit,
    onUpdatePageSetup: ((WsPageSetup) -> WsPageSetup) -> Unit,
    onOpenPageSetupDialog: () -> Unit,
    onOpenPrintPreview: () -> Unit = {},
    onPageBreakOp: (String) -> Unit,
    onPrintAreaOp: (Boolean) -> Unit,
    onToggleGridlines: () -> Unit,
    onToggleHeadings: () -> Unit,
    onToggleShowFormulas: () -> Unit,
    onFormulaAction: (String) -> Unit,
    onSortColumn: (Boolean) -> Unit,
    onToggleFilter: () -> Unit,
    onDataAction: (String) -> Unit,
    onInsertRowOrCol: (String) -> Unit,
    onFillAction: (String) -> Unit = {},
    onCellFormatAction: (String) -> Unit,
    onFindAction: (String) -> Unit,
    sheetViewMode: WsSheetViewMode = WsSheetViewMode.NORMAL,
    onSetSheetViewMode: (WsSheetViewMode) -> Unit = {},
    onFreezeAction: (String) -> Unit = {},
    onZoomPreset: (Int) -> Unit = {},
    onReviewAction: (String) -> Unit = {},
    onCommandExecuted: () -> Unit = {}
) {
    val groupKeys = remember(tab) { sheetTabGroupKeys(tab) }
    val expansion = rememberWsRibbonGroupExpansion(
        tabKey = tab,
        groupKeys = groupKeys,
        defaultExpanded = sheetTabDefaultExpanded(tab)
    )
    WsRibbonCard(
        allExpanded = expansion.allExpanded,
        onToggleAll = if (groupKeys.size > 1) ({ expansion.toggleAll() }) else null
    ) {
        when (tab) {
            WsSheetsRibbonTab.HOME -> WsSheetsHomeContent(
                config = ribbonConfig,
                expansion = expansion,
                activeStyle = activeStyle,
                formatPainterActive = formatPainterActive,
                onPasteMode = { onPasteMode(it); onCommandExecuted() },
                onCut = { onCut(); onCommandExecuted() },
                onCopy = { onCopy(); onCommandExecuted() },
                onToggleFormatPainter = { onToggleFormatPainter(); onCommandExecuted() },
                onUpdateStyle = { onUpdateStyle(it); onCommandExecuted() },
                onMergeAction = { onMergeAction(it); onCommandExecuted() },
                onInsertFunction = { onInsertFunction(it); onCommandExecuted() },
                onCondRule = { onCondRule(it); onCommandExecuted() },
                onFormatTable = { hb, hf, sb -> onFormatTable(hb, hf, sb); onCommandExecuted() },
                onSortColumn = { onSortColumn(it); onCommandExecuted() },
                onToggleFilter = { onToggleFilter(); onCommandExecuted() },
                onInsertRowOrCol = { onInsertRowOrCol(it); onCommandExecuted() },
                onFillAction = { onFillAction(it); onCommandExecuted() },
                onCellFormatAction = { onCellFormatAction(it); onCommandExecuted() },
                onFindAction = { onFindAction(it); onCommandExecuted() },
                onReviewAction = { onReviewAction(it); onCommandExecuted() },
                isProtected = isProtected
            )
            WsSheetsRibbonTab.INSERT -> WsSheetsInsertContent(
                config = ribbonConfig,
                expansion = expansion,
                onInsertAction = { onInsertAction(it); onCommandExecuted() },
                onInsertChart = { onInsertChart(it); onCommandExecuted() },
                onInsertSymbol = { onInsertSymbol(it); onCommandExecuted() }
            )
            WsSheetsRibbonTab.DRAW -> WsSheetsDrawContent(
                config = ribbonConfig,
                expansion = expansion,
                activeTool = activeDrawTool,
                onSelectTool = { onSelectDrawTool(it); onCommandExecuted() }
            )
            WsSheetsRibbonTab.PAGE_LAYOUT -> WsSheetsPageLayoutContent(
                config = ribbonConfig,
                expansion = expansion,
                pageSetup = pageSetup,
                showGridlines = showGridlines,
                showHeadings = showHeadings,
                onUpdatePageSetup = { onUpdatePageSetup(it); onCommandExecuted() },
                onOpenPageSetupDialog = { onOpenPageSetupDialog(); onCommandExecuted() },
                onOpenPrintPreview = { onOpenPrintPreview(); onCommandExecuted() },
                onPageBreakOp = { onPageBreakOp(it); onCommandExecuted() },
                onPrintAreaOp = { onPrintAreaOp(it); onCommandExecuted() },
                onToggleGridlines = { onToggleGridlines(); onCommandExecuted() },
                onToggleHeadings = { onToggleHeadings(); onCommandExecuted() }
            )
            WsSheetsRibbonTab.FORMULAS -> WsSheetsFormulasContent(
                config = ribbonConfig,
                expansion = expansion,
                showFormulas = showFormulas,
                namedRanges = namedRanges,
                onInsertFunction = { onInsertFunction(it); onCommandExecuted() },
                onToggleShowFormulas = { onToggleShowFormulas(); onCommandExecuted() },
                onFormulaAction = { onFormulaAction(it); onCommandExecuted() }
            )
            WsSheetsRibbonTab.DATA -> WsSheetsDataContent(
                config = ribbonConfig,
                expansion = expansion,
                hasFilter = hasFilter,
                onSortColumn = { onSortColumn(it); onCommandExecuted() },
                onToggleFilter = { onToggleFilter(); onCommandExecuted() },
                onDataAction = { onDataAction(it); onCommandExecuted() }
            )
            WsSheetsRibbonTab.REVIEW -> WsSheetsReviewContent(
                config = ribbonConfig,
                expansion = expansion,
                hasFilter = hasFilter,
                isProtected = isProtected,
                onFormulaAction = { onFormulaAction(it); onCommandExecuted() },
                onInsertAction = { onInsertAction(it); onCommandExecuted() },
                onReviewAction = { onReviewAction(it); onCommandExecuted() }
            )
            WsSheetsRibbonTab.VIEW -> WsSheetsViewContent(
                config = ribbonConfig,
                expansion = expansion,
                sheetViewMode = sheetViewMode,
                showGridlines = showGridlines,
                showHeadings = showHeadings,
                showFormulas = showFormulas,
                onSetSheetViewMode = { onSetSheetViewMode(it); onCommandExecuted() },
                onToggleGridlines = { onToggleGridlines(); onCommandExecuted() },
                onToggleHeadings = { onToggleHeadings(); onCommandExecuted() },
                onToggleShowFormulas = { onToggleShowFormulas(); onCommandExecuted() },
                onFreezeAction = { onFreezeAction(it); onCommandExecuted() },
                onZoomPreset = { onZoomPreset(it); onCommandExecuted() }
            )
            WsSheetsRibbonTab.FILE -> Unit
        }
    }
}

@Composable
private fun WsSheetsHomeContent(
    config: SuiteRibbonConfig,
    expansion: WsRibbonGroupExpansionState,
    activeStyle: WsCellStyle,
    formatPainterActive: Boolean,
    isProtected: Boolean,
    onPasteMode: (String) -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onToggleFormatPainter: () -> Unit,
    onUpdateStyle: (WsCellStyle.() -> WsCellStyle) -> Unit,
    onMergeAction: (String) -> Unit,
    onInsertFunction: (String) -> Unit,
    onCondRule: (WsCondRuleType?) -> Unit,
    onFormatTable: (Color, Color, Color) -> Unit,
    onSortColumn: (Boolean) -> Unit,
    onToggleFilter: () -> Unit,
    onInsertRowOrCol: (String) -> Unit,
    onFillAction: (String) -> Unit,
    onCellFormatAction: (String) -> Unit,
    onFindAction: (String) -> Unit,
    onReviewAction: (String) -> Unit
) {
    val p = LocalWsPalette.current
    val on = remember(config) { { id: String -> config.isSheetToolOn(id) } }

    var showPasteMenu by remember { mutableStateOf(false) }
    var showFontMenu by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showBorderMenu by remember { mutableStateOf(false) }
    var showFillMenu by remember { mutableStateOf(false) }
    var showTextColorMenu by remember { mutableStateOf(false) }
    var showAngleMenu by remember { mutableStateOf(false) }
    var showMergeMenu by remember { mutableStateOf(false) }
    var showFormatMenu by remember { mutableStateOf(false) }
    var showCurrencyMenu by remember { mutableStateOf(false) }
    var showCondMenu by remember { mutableStateOf(false) }
    var showTableMenu by remember { mutableStateOf(false) }
    var showStylesMenu by remember { mutableStateOf(false) }
    var showInsertCellMenu by remember { mutableStateOf(false) }
    var showDeleteCellMenu by remember { mutableStateOf(false) }
    var showFormatCellMenu by remember { mutableStateOf(false) }
    var showAutoSumMenu by remember { mutableStateOf(false) }
    var showFillDataMenu by remember { mutableStateOf(false) }
    var showClearMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showFindMenu by remember { mutableStateOf(false) }

    // Evaluate visible sections dynamically so dividers collapse automatically when a group is empty
    val showClipboard = on("x_home_paste") || on("x_home_cut") || on("x_home_copy") || on("x_home_painter")
    val showFont = on("x_home_font_family") || on("x_home_size") || on("x_home_bold") || on("x_home_italic") ||
        on("x_home_underline") || on("x_home_strike") || on("x_home_borders") || on("x_home_fill_color") || on("x_home_font_color")
    val showAlign = on("x_home_valign") || on("x_home_halign") || on("x_home_indent") ||
        on("x_home_orientation") || on("x_home_wrap") || on("x_home_merge")
    val showNumber = on("x_home_num_fmt") || on("x_home_currency") || on("x_home_pct") ||
        on("x_home_comma") || on("x_home_inc_dec")
    val showStyles = on("x_home_cond_fmt") || on("x_home_fmt_table") || on("x_home_cell_styles")
    val showCells = on("x_home_insert_cell") || on("x_home_delete_cell") || on("x_home_format_cell")
    val showEditing = on("x_home_autosum") || on("x_home_fill") || on("x_home_clear_all") ||
        on("x_home_sort_filter") || on("x_home_find_select")

    val sections = buildList {
        if (showClipboard) add("CLIP")
        if (showFont) add("FONT")
        if (showAlign) add("ALIGN")
        if (showNumber) add("NUM")
        if (showStyles) add("STYLE")
        if (showCells) add("CELL")
        if (showEditing) add("EDIT")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            // 1. Clipboard (Paste, Cut, Copy, Format Painter)
            "CLIP" -> WsCollapsibleRibbonGroup(
                title = "Clipboard",
                expanded = expansion.isExpanded("CLIP"),
                onToggle = { expansion.toggle("CLIP") },
                icon = Icons.Outlined.ContentPaste,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                if (on("x_home_paste")) {
                    WsRibbonLargeBtn(
                        label = "Paste",
                        customIcon = { WsPasteIcon(size = 25.dp) },
                        hasDropdown = true,
                        expanded = showPasteMenu,
                        onDismiss = { showPasteMenu = false },
                        onClick = { showPasteMenu = true },
                        menuContent = { dismiss ->
                            WsPastePopover(accent = p.themeAccent) { mode ->
                                onPasteMode(mode)
                                dismiss()
                            }
                        }
                    )
                }
                if (on("x_home_cut") || on("x_home_copy") || on("x_home_painter")) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        if (on("x_home_cut")) {
                            WsRibbonMiniRowBtn("Cut", icon = Icons.Outlined.ContentCut, onClick = onCut)
                        }
                        if (on("x_home_copy")) {
                            WsRibbonMiniRowBtn("Copy", icon = Icons.Outlined.ContentCopy, onClick = onCopy)
                        }
                        if (on("x_home_painter")) {
                            WsRibbonMiniRowBtn(
                                label = "Painter",
                                icon = Icons.Outlined.FormatPaint,
                                active = formatPainterActive,
                                onClick = onToggleFormatPainter
                            )
                        }
                    }
                }
            }

            // 2. Font (Family, Size, A▲/A▼, B/I/U/S, Borders, Fill Color, Font Color)
            "FONT" -> WsCollapsibleRibbonGroup(
                title = "Font",
                expanded = expansion.isExpanded("FONT"),
                onToggle = { expansion.toggle("FONT") },
                icon = Icons.Outlined.TextFields,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (on("x_home_font_family") || on("x_home_size")) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (on("x_home_font_family")) {
                                Box {
                                    WsRibbonSelectBox(text = activeStyle.fontFamily, widthDp = 86, onClick = { showFontMenu = true })
                                    DropdownMenu(expanded = showFontMenu, onDismissRequest = { showFontMenu = false }, containerColor = p.elevatedBg) {
                                        WsFontFamilies.forEach { fam ->
                                            WsMenuItem(fam, { onUpdateStyle { copy(fontFamily = fam) }; showFontMenu = false }, selected = activeStyle.fontFamily == fam)
                                        }
                                    }
                                }
                            }
                            if (on("x_home_size")) {
                                Box {
                                    WsRibbonSelectBox(text = activeStyle.fontSize.toString(), widthDp = 44, onClick = { showSizeMenu = true })
                                    DropdownMenu(expanded = showSizeMenu, onDismissRequest = { showSizeMenu = false }, containerColor = p.elevatedBg) {
                                        WsFontSizes.forEach { sz ->
                                            WsMenuItem("$sz", { onUpdateStyle { copy(fontSize = sz) }; showSizeMenu = false }, selected = activeStyle.fontSize == sz)
                                        }
                                    }
                                }
                                WsRibbonTinyIconBtn(glyph = "A▲", onClick = { onUpdateStyle { copy(fontSize = (fontSize + 1).coerceAtMost(72)) } })
                                WsRibbonTinyIconBtn(glyph = "A▼", onClick = { onUpdateStyle { copy(fontSize = (fontSize - 1).coerceAtLeast(8)) } })
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (on("x_home_bold")) {
                            WsRibbonTinyIconBtn(glyph = "B", glyphBold = true, active = activeStyle.bold, onClick = { onUpdateStyle { copy(bold = !bold) } })
                        }
                        if (on("x_home_italic")) {
                            WsRibbonTinyIconBtn(glyph = "I", glyphItalic = true, active = activeStyle.italic, onClick = { onUpdateStyle { copy(italic = !italic) } })
                        }
                        if (on("x_home_underline")) {
                            WsRibbonTinyIconBtn(glyph = "U", glyphUnderline = true, active = activeStyle.underline, onClick = { onUpdateStyle { copy(underline = !underline) } })
                        }
                        if (on("x_home_strike")) {
                            WsRibbonTinyIconBtn(glyph = "S", glyphStrikethrough = true, active = activeStyle.strikethrough, onClick = { onUpdateStyle { copy(strikethrough = !strikethrough) } })
                        }
                        if (on("x_home_borders")) {
                            Box {
                                WsRibbonTinyIconBtn(icon = Icons.Outlined.BorderAll, hasDropdown = true, active = activeStyle.borderMode != WsBorderMode.NONE || activeStyle.borderAll, onClick = { showBorderMenu = true })
                                DropdownMenu(expanded = showBorderMenu, onDismissRequest = { showBorderMenu = false }, containerColor = p.elevatedBg) {
                                    WsBorderPopover(currentMode = activeStyle.borderMode, accent = p.themeAccent) { mode ->
                                        onUpdateStyle { copy(borderAll = mode != WsBorderMode.NONE && mode != WsBorderMode.BOTTOM, borderMode = mode) }
                                        showBorderMenu = false
                                    }
                                }
                            }
                        }
                        if (on("x_home_fill_color")) {
                            Box {
                                WsRibbonTinyIconBtn(
                                    icon = Icons.Outlined.FormatColorFill,
                                    underlineBarColor = activeStyle.fillColor ?: Color(0xFFFDE047),
                                    hasDropdown = true,
                                    onClick = { showFillMenu = true }
                                )
                                DropdownMenu(expanded = showFillMenu, onDismissRequest = { showFillMenu = false }, containerColor = p.elevatedBg) {
                                    WsColorSwatchGrid(
                                        title = "Theme Colors",
                                        clearLabel = "No Fill",
                                        selectedColor = activeStyle.fillColor,
                                        onPick = { c -> onUpdateStyle { copy(fillColor = c) }; showFillMenu = false }
                                    )
                                }
                            }
                        }
                        if (on("x_home_font_color")) {
                            Box {
                                WsRibbonTinyIconBtn(
                                    glyph = "A",
                                    glyphBold = true,
                                    underlineBarColor = activeStyle.textColor ?: Color(0xFFDC2626),
                                    hasDropdown = true,
                                    onClick = { showTextColorMenu = true }
                                )
                                DropdownMenu(expanded = showTextColorMenu, onDismissRequest = { showTextColorMenu = false }, containerColor = p.elevatedBg) {
                                    WsColorSwatchGrid(
                                        title = "Theme Colors",
                                        clearLabel = "Automatic",
                                        selectedColor = activeStyle.textColor,
                                        onPick = { c -> onUpdateStyle { copy(textColor = c) }; showTextColorMenu = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Alignment (Vertical, Horizontal, Indent, Text Orientation, Wrap Text, Merge & Center)
            "ALIGN" -> WsCollapsibleRibbonGroup(
                title = "Alignment",
                expanded = expansion.isExpanded("ALIGN"),
                onToggle = { expansion.toggle("ALIGN") },
                icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (on("x_home_valign")) {
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.VerticalAlignTop, active = activeStyle.vAlign == WsVAlign.TOP, onClick = { onUpdateStyle { copy(vAlign = WsVAlign.TOP) } })
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.VerticalAlignCenter, active = activeStyle.vAlign == WsVAlign.MIDDLE, onClick = { onUpdateStyle { copy(vAlign = WsVAlign.MIDDLE) } })
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.VerticalAlignBottom, active = activeStyle.vAlign == WsVAlign.BOTTOM, onClick = { onUpdateStyle { copy(vAlign = WsVAlign.BOTTOM) } })
                        }
                        if (on("x_home_orientation")) {
                            Box {
                                WsRibbonTinyIconBtn(
                                    icon = Icons.Outlined.ScreenRotation,
                                    hasDropdown = true,
                                    active = activeStyle.textRotationDeg != 0f,
                                    onClick = { showAngleMenu = true }
                                )
                                DropdownMenu(expanded = showAngleMenu, onDismissRequest = { showAngleMenu = false }, containerColor = p.elevatedBg) {
                                    listOf(
                                        0f to "Horizontal (0°)",
                                        -45f to "Angle Counterclockwise (-45°)",
                                        45f to "Angle Clockwise (+45°)",
                                        -90f to "Rotate Text Up (-90°)",
                                        90f to "Rotate Text Down (+90°)"
                                    ).forEach { (deg, label) ->
                                        WsMenuItem(label, { onUpdateStyle { copy(textRotationDeg = deg) }; showAngleMenu = false }, selected = activeStyle.textRotationDeg == deg)
                                    }
                                }
                            }
                        }
                        if (on("x_home_wrap")) {
                            WsRibbonMiniRowBtn(label = "Wrap Text", icon = Icons.AutoMirrored.Outlined.WrapText, active = activeStyle.wrapText, onClick = { onUpdateStyle { copy(wrapText = !wrapText) } })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (on("x_home_halign")) {
                            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, active = activeStyle.hAlign == WsHAlign.LEFT, onClick = { onUpdateStyle { copy(hAlign = WsHAlign.LEFT) } })
                            WsRibbonTinyIconBtn(icon = Icons.Outlined.FormatAlignCenter, active = activeStyle.hAlign == WsHAlign.CENTER, onClick = { onUpdateStyle { copy(hAlign = WsHAlign.CENTER) } })
                            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatAlignRight, active = activeStyle.hAlign == WsHAlign.RIGHT, onClick = { onUpdateStyle { copy(hAlign = WsHAlign.RIGHT) } })
                        }
                        if (on("x_home_indent")) {
                            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatIndentDecrease, onClick = { onUpdateStyle { copy(indent = (indent - 1).coerceAtLeast(0)) } })
                            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatIndentIncrease, onClick = { onUpdateStyle { copy(indent = (indent + 1).coerceAtMost(8)) } })
                        }
                        if (on("x_home_merge")) {
                            Box {
                                WsRibbonMiniRowBtn(label = "Merge & Center", icon = Icons.AutoMirrored.Outlined.MergeType, hasDropdown = true, onClick = { showMergeMenu = true })
                                DropdownMenu(expanded = showMergeMenu, onDismissRequest = { showMergeMenu = false }, containerColor = p.elevatedBg) {
                                    WsMergePopover(accent = p.themeAccent) { act ->
                                        onMergeAction(act)
                                        showMergeMenu = false
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Number (Format dropdown, Currency symbol, %, Comma, Inc/Dec decimals)
            "NUM" -> WsCollapsibleRibbonGroup(
                title = "Number",
                expanded = expansion.isExpanded("NUM"),
                onToggle = { expansion.toggle("NUM") },
                icon = Icons.Outlined.Calculate,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (on("x_home_num_fmt")) {
                        Box {
                            WsRibbonSelectBox(text = activeStyle.numberFormat, widthDp = 104, onClick = { showFormatMenu = true })
                            DropdownMenu(expanded = showFormatMenu, onDismissRequest = { showFormatMenu = false }, containerColor = p.elevatedBg) {
                                listOf("General", "Number", "Currency", "Accounting", "Percent", "Date", "Scientific", "Comma", "Integer", "Text").forEach { fmt ->
                                    WsMenuItem(fmt, { onUpdateStyle { copy(numberFormat = fmt) }; showFormatMenu = false }, selected = activeStyle.numberFormat == fmt)
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (on("x_home_currency")) {
                            Box {
                                WsRibbonTinyIconBtn(glyph = activeStyle.currencySymbol, hasDropdown = true, onClick = { showCurrencyMenu = true })
                                DropdownMenu(expanded = showCurrencyMenu, onDismissRequest = { showCurrencyMenu = false }, containerColor = p.elevatedBg) {
                                    WsMenuItem("$ English (US)", { onUpdateStyle { copy(numberFormat = "Currency", currencySymbol = "$") }; showCurrencyMenu = false })
                                    WsMenuItem("₹ INR (India)", { onUpdateStyle { copy(numberFormat = "Currency", currencySymbol = "₹") }; showCurrencyMenu = false })
                                    WsMenuItem("€ Euro", { onUpdateStyle { copy(numberFormat = "Currency", currencySymbol = "€") }; showCurrencyMenu = false })
                                    WsMenuItem("£ Pound", { onUpdateStyle { copy(numberFormat = "Currency", currencySymbol = "£") }; showCurrencyMenu = false })
                                }
                            }
                        }
                        if (on("x_home_pct")) {
                            WsRibbonTinyIconBtn(glyph = "%", active = activeStyle.numberFormat == "Percent", onClick = { onUpdateStyle { copy(numberFormat = "Percent") } })
                        }
                        if (on("x_home_comma")) {
                            WsRibbonTinyIconBtn(glyph = ",", active = activeStyle.numberFormat == "Comma", onClick = { onUpdateStyle { copy(numberFormat = "Comma") } })
                        }
                        if (on("x_home_inc_dec")) {
                            WsRibbonTinyIconBtn(glyph = ".0→", onClick = { onUpdateStyle { copy(decimals = (decimals + 1).coerceAtMost(6)) } })
                            WsRibbonTinyIconBtn(glyph = "→.0", onClick = { onUpdateStyle { copy(decimals = (decimals - 1).coerceAtLeast(0)) } })
                        }
                    }
                }
            }

            // 5. Styles (Conditional Formatting, Format as Table, Cell Styles)
            "STYLE" -> WsCollapsibleRibbonGroup(
                title = "Styles",
                expanded = expansion.isExpanded("STYLE"),
                onToggle = { expansion.toggle("STYLE") },
                icon = Icons.Outlined.Palette,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                if (on("x_home_cond_fmt")) {
                    WsRibbonLargeBtn(
                        label = "Conditional\nFormatting",
                        icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        hasDropdown = true,
                        expanded = showCondMenu,
                        onDismiss = { showCondMenu = false },
                        onClick = { showCondMenu = true },
                        menuContent = { dismiss ->
                            WsCondFormatPopover(accent = p.themeAccent) { rule ->
                                onCondRule(rule)
                                dismiss()
                            }
                        }
                    )
                }
                if (on("x_home_fmt_table")) {
                    WsRibbonLargeBtn(
                        label = "Format\nas Table",
                        icon = Icons.Outlined.TableChart,
                        hasDropdown = true,
                        expanded = showTableMenu,
                        onDismiss = { showTableMenu = false },
                        onClick = { showTableMenu = true },
                        menuContent = { dismiss ->
                            WsTableStylePopover(accent = p.themeAccent) { hBg, hFg, sBg ->
                                onFormatTable(hBg, hFg, sBg)
                                dismiss()
                            }
                        }
                    )
                }
                if (on("x_home_cell_styles")) {
                    WsRibbonLargeBtn(
                        label = "Cell\nStyles",
                        icon = Icons.Outlined.Palette,
                        hasDropdown = true,
                        expanded = showStylesMenu,
                        onDismiss = { showStylesMenu = false },
                        onClick = { showStylesMenu = true },
                        menuContent = { dismiss ->
                            WsCellStylePopover(accent = p.themeAccent) { transform ->
                                onUpdateStyle(transform)
                                dismiss()
                            }
                        }
                    )
                }
            }

            // 6. Cells (Insert, Delete, Format)
            "CELL" -> WsCollapsibleRibbonGroup(
                title = "Cells",
                expanded = expansion.isExpanded("CELL"),
                onToggle = { expansion.toggle("CELL") },
                icon = Icons.Outlined.GridOn,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    if (on("x_home_insert_cell")) {
                        Box {
                            WsRibbonMiniRowBtn("Insert", icon = Icons.Outlined.AddBox, hasDropdown = true, onClick = { showInsertCellMenu = true })
                            DropdownMenu(expanded = showInsertCellMenu, onDismissRequest = { showInsertCellMenu = false }, containerColor = p.elevatedBg) {
                                WsMenuItem("Insert Sheet Rows", { onInsertRowOrCol("ROW_INSERT"); showInsertCellMenu = false })
                                WsMenuItem("Insert Sheet Columns", { onInsertRowOrCol("COL_INSERT"); showInsertCellMenu = false })
                                WsMenuItem("Insert Sheet", { onInsertRowOrCol("SHEET_INSERT"); showInsertCellMenu = false })
                            }
                        }
                    }
                    if (on("x_home_delete_cell")) {
                        Box {
                            WsRibbonMiniRowBtn("Delete", icon = Icons.Outlined.DeleteOutline, hasDropdown = true, onClick = { showDeleteCellMenu = true })
                            DropdownMenu(expanded = showDeleteCellMenu, onDismissRequest = { showDeleteCellMenu = false }, containerColor = p.elevatedBg) {
                                WsMenuItem("Delete Sheet Rows", { onInsertRowOrCol("ROW_DELETE"); showDeleteCellMenu = false })
                                WsMenuItem("Delete Sheet Columns", { onInsertRowOrCol("COL_DELETE"); showDeleteCellMenu = false })
                                WsMenuItem("Clear Cell Content", { onInsertRowOrCol("CLEAR_CELL"); showDeleteCellMenu = false })
                                WsMenuItem("Clear Formatting", { onInsertRowOrCol("CLEAR_FORMAT"); showDeleteCellMenu = false })
                            }
                        }
                    }
                    if (on("x_home_format_cell")) {
                        Box {
                            WsRibbonMiniRowBtn("Format", icon = Icons.Outlined.Tune, hasDropdown = true, onClick = { showFormatCellMenu = true })
                            DropdownMenu(expanded = showFormatCellMenu, onDismissRequest = { showFormatCellMenu = false }, containerColor = p.elevatedBg) {
                                WsMenuItem("Row Height...", { onCellFormatAction("ROW_HEIGHT"); showFormatCellMenu = false })
                                WsMenuItem("Column Width...", { onCellFormatAction("COL_WIDTH"); showFormatCellMenu = false })
                                WsMenuItem("AutoFit Selection", { onCellFormatAction("AUTOFIT"); showFormatCellMenu = false })
                                HorizontalDivider(color = p.divider)
                                WsMenuItem(
                                    text = if (isProtected) "Unprotect Sheet" else "Protect Sheet",
                                    onClick = { onReviewAction("PROTECT_SHEET"); showFormatCellMenu = false }
                                )
                            }
                        }
                    }
                }
            }

            // 7. Editing (AutoSum, Fill, Clear, Sort & Filter, Find & Select)
            "EDIT" -> WsCollapsibleRibbonGroup(
                title = "Editing",
                expanded = expansion.isExpanded("EDIT"),
                onToggle = { expansion.toggle("EDIT") },
                icon = Icons.Outlined.AutoFixHigh,
                accent = p.themeAccent,
                showDividerAfter = divAfter
            ) {
                if (on("x_home_autosum") || on("x_home_fill") || on("x_home_clear_all")) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        if (on("x_home_autosum")) {
                            Box {
                                WsRibbonMiniRowBtn("AutoSum", leadingText = "Σ", hasDropdown = true, onClick = { showAutoSumMenu = true })
                                DropdownMenu(expanded = showAutoSumMenu, onDismissRequest = { showAutoSumMenu = false }, containerColor = p.elevatedBg) {
                                    WsAutoSumPopover(accent = p.themeAccent, onPickFn = { fn ->
                                        onInsertFunction("AUTO_$fn")
                                        showAutoSumMenu = false
                                    })
                                }
                            }
                        }
                        if (on("x_home_fill")) {
                            Box {
                                WsRibbonMiniRowBtn("Fill", icon = Icons.Outlined.MoveDown, hasDropdown = true, onClick = { showFillDataMenu = true })
                                DropdownMenu(expanded = showFillDataMenu, onDismissRequest = { showFillDataMenu = false }, containerColor = p.elevatedBg) {
                                    WsMenuItem("Down", { onFillAction("FILL_DOWN"); showFillDataMenu = false }, subtitle = "Copy value from cell above")
                                    WsMenuItem("Right", { onFillAction("FILL_RIGHT"); showFillDataMenu = false }, subtitle = "Copy value from cell left")
                                    WsMenuItem("Flash Fill", { onFillAction("FLASH_FILL"); showFillDataMenu = false }, subtitle = "Auto-detect column pattern")
                                }
                            }
                        }
                        if (on("x_home_clear_all")) {
                            Box {
                                WsRibbonMiniRowBtn("Clear", icon = Icons.Outlined.CleaningServices, hasDropdown = true, onClick = { showClearMenu = true })
                                DropdownMenu(expanded = showClearMenu, onDismissRequest = { showClearMenu = false }, containerColor = p.elevatedBg) {
                                    WsMenuItem("Clear All", { onInsertRowOrCol("CLEAR_ALL"); showClearMenu = false })
                                    WsMenuItem("Clear Formats", { onInsertRowOrCol("CLEAR_FORMAT"); showClearMenu = false })
                                    WsMenuItem("Clear Contents", { onInsertRowOrCol("CLEAR_CELL"); showClearMenu = false })
                                }
                            }
                        }
                    }
                }
                if (on("x_home_sort_filter")) {
                    WsRibbonLargeBtn(
                        label = "Sort &\nFilter",
                        icon = Icons.Outlined.SortByAlpha,
                        hasDropdown = true,
                        expanded = showSortMenu,
                        onDismiss = { showSortMenu = false },
                        onClick = { showSortMenu = true },
                        menuContent = { dismiss ->
                            WsMenuItem("Sort A to Z", { onSortColumn(true); dismiss() })
                            WsMenuItem("Sort Z to A", { onSortColumn(false); dismiss() })
                            WsMenuItem("Toggle Filter", { onToggleFilter(); dismiss() })
                        }
                    )
                }
                if (on("x_home_find_select")) {
                    WsRibbonLargeBtn(
                        label = "Find &\nSelect",
                        icon = Icons.Outlined.Search,
                        hasDropdown = true,
                        expanded = showFindMenu,
                        onDismiss = { showFindMenu = false },
                        onClick = { showFindMenu = true },
                        menuContent = { dismiss ->
                            WsMenuItem("Find...", { onFindAction("FIND"); dismiss() })
                            WsMenuItem("Replace...", { onFindAction("REPLACE"); dismiss() })
                            WsMenuItem("Go To Cell...", { onFindAction("GOTO"); dismiss() })
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WsSheetsInsertContent(
    config: SuiteRibbonConfig,
    expansion: WsRibbonGroupExpansionState,
    onInsertAction: (String) -> Unit,
    onInsertChart: (WsChartType) -> Unit,
    onInsertSymbol: (String) -> Unit
) {
    val p = LocalWsPalette.current
    val on = remember(config) { { id: String -> config.isSheetToolOn(id) } }
    var showShapeMenu by remember { mutableStateOf(false) }
    var showIconMenu by remember { mutableStateOf(false) }
    var showSymbolMenu by remember { mutableStateOf(false) }

    val showTables = on("x_ins_pivot") || on("x_ins_table")
    val showIllus = on("x_ins_pictures") || on("x_ins_shapes") || on("x_ins_icons")
    val showCharts = on("x_ins_charts")
    val showSparks = on("x_ins_sparkline") || on("x_ins_slicer")
    val showControls = on("x_ins_hyperlink") || on("x_ins_checkbox") || on("x_ins_comment") || on("x_ins_controls")
    val showText = on("x_ins_textbox") || on("x_ins_hdr_ftr") || on("x_ins_equation") || on("x_ins_symbol")

    val sections = buildList {
        if (showTables) add("TBL")
        if (showIllus) add("ILL")
        if (showCharts) add("CHT")
        if (showSparks) add("SPK")
        if (showControls) add("CTL")
        if (showText) add("TXT")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "TBL" -> WsCollapsibleRibbonGroup("Tables", expansion.isExpanded("TBL"), { expansion.toggle("TBL") }, Icons.Outlined.TableChart, p.themeAccent, divAfter) {
                if (on("x_ins_pivot")) WsRibbonLargeBtn("PivotTable", icon = Icons.Outlined.PivotTableChart, onClick = { onInsertAction("PIVOT") })
                if (on("x_ins_table")) WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = { onInsertAction("TABLE") })
            }
            "ILL" -> WsCollapsibleRibbonGroup("Media", expansion.isExpanded("ILL"), { expansion.toggle("ILL") }, Icons.Outlined.Image, p.themeAccent, divAfter) {
                if (on("x_ins_pictures")) WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = { onInsertAction("PICTURE_PICK") })
                if (on("x_ins_shapes")) {
                    WsRibbonLargeBtn(
                        "Shapes", icon = Icons.Outlined.Category, hasDropdown = true,
                        expanded = showShapeMenu, onDismiss = { showShapeMenu = false }, onClick = { showShapeMenu = true },
                        menuContent = { d ->
                            WsShapesGridPopover(
                                shapes = listOf("Rectangle", "Rounded Box", "Circle", "Arrow", "Callout"),
                                accent = p.themeAccent
                            ) { s -> onInsertAction("SHAPE:$s"); d() }
                        }
                    )
                }
                if (on("x_ins_icons")) {
                    WsRibbonLargeBtn(
                        "Icons", icon = Icons.Outlined.GridOn, hasDropdown = true,
                        expanded = showIconMenu, onDismiss = { showIconMenu = false }, onClick = { showIconMenu = true },
                        menuContent = { d ->
                            WsSymbolGridPopover(
                                title = "Status Icons",
                                items = listOf("✓" to "Check", "★" to "Star", "⚑" to "Flag", "↗" to "Trend", "⚠" to "Alert", "●" to "Dot", "▲" to "Up", "▼" to "Down"),
                                accent = p.themeAccent
                            ) { sym -> onInsertSymbol(sym); d() }
                        }
                    )
                }
            }
            "CHT" -> WsCollapsibleRibbonGroup("Charts", expansion.isExpanded("CHT"), { expansion.toggle("CHT") }, Icons.AutoMirrored.Outlined.ShowChart, p.themeAccent, divAfter) {
                WsRibbonLargeBtn("Column\nChart", icon = Icons.AutoMirrored.Outlined.ShowChart, onClick = { onInsertChart(WsChartType.COLUMN) })
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to WsChartType.COLUMN, 1 to WsChartType.BAR, 2 to WsChartType.LINE).forEach { (kind, cType) ->
                            Box(Modifier.clip(RoundedCornerShape(4.dp)).clickable { onInsertChart(cType) }.padding(3.dp)) {
                                WsMiniChartIcon(kind, size = 18.dp)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3 to WsChartType.PIE, 4 to WsChartType.SCATTER, 5 to WsChartType.AREA).forEach { (kind, cType) ->
                            Box(Modifier.clip(RoundedCornerShape(4.dp)).clickable { onInsertChart(cType) }.padding(3.dp)) {
                                WsMiniChartIcon(kind, size = 18.dp)
                            }
                        }
                    }
                }
            }
            "SPK" -> WsCollapsibleRibbonGroup("Filters", expansion.isExpanded("SPK"), { expansion.toggle("SPK") }, Icons.Outlined.FilterAlt, p.themeAccent, divAfter) {
                if (on("x_ins_sparkline")) WsRibbonLargeBtn("Sparklines", icon = Icons.AutoMirrored.Outlined.ShowChart, onClick = { onInsertAction("SPARKLINE") })
                if (on("x_ins_slicer")) WsRibbonLargeBtn("Slicer", icon = Icons.Outlined.FilterAlt, onClick = { onInsertAction("SLICER") })
            }
            "CTL" -> WsCollapsibleRibbonGroup("Controls", expansion.isExpanded("CTL"), { expansion.toggle("CTL") }, Icons.Outlined.Link, p.themeAccent, divAfter) {
                if (on("x_ins_controls")) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        WsRibbonMiniRowBtn("Button", icon = Icons.Outlined.AddBox, onClick = { onInsertAction("CTRL_BUTTON") })
                        WsRibbonMiniRowBtn("Slider", icon = Icons.Outlined.Tune, onClick = { onInsertAction("CTRL_SLIDER") })
                        WsRibbonMiniRowBtn("Spin", icon = Icons.Outlined.ViewHeadline, onClick = { onInsertAction("CTRL_SPIN") })
                    }
                }
                if (on("x_ins_checkbox")) WsRibbonLargeBtn("Checkbox", icon = Icons.Outlined.CheckBox, onClick = { onInsertAction("CHECKBOX") })
                if (on("x_ins_hyperlink")) WsRibbonLargeBtn("Link", icon = Icons.Outlined.Link, onClick = { onInsertAction("LINK") })
                if (on("x_ins_comment")) WsRibbonLargeBtn("Note", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { onInsertAction("COMMENT") })
            }
            "TXT" -> WsCollapsibleRibbonGroup("Text", expansion.isExpanded("TXT"), { expansion.toggle("TXT") }, Icons.Outlined.TextFields, p.themeAccent, divAfter) {
                if (on("x_ins_textbox")) WsRibbonLargeBtn("Text\nBox", icon = Icons.Outlined.TextFields, onClick = { onInsertAction("TEXTBOX") })
                if (on("x_ins_hdr_ftr")) WsRibbonLargeBtn("Header &\nFooter", icon = Icons.Outlined.TableRows, onClick = { onInsertAction("HEADER_FOOTER") })
                if (on("x_ins_equation")) WsRibbonLargeBtn("Equation", icon = Icons.Outlined.Functions, onClick = { onInsertAction("EQUATION") })
                if (on("x_ins_symbol")) {
                    WsRibbonLargeBtn(
                        "Symbol", icon = Icons.AutoMirrored.Outlined.TextSnippet, hasDropdown = true,
                        expanded = showSymbolMenu, onDismiss = { showSymbolMenu = false }, onClick = { showSymbolMenu = true },
                        menuContent = { d ->
                            WsSymbolGridPopover(
                                title = "Math & Currency Symbols",
                                items = listOf("₹" to "INR", "€" to "EUR", "£" to "GBP", "±" to "PlusMin", "×" to "Mul", "÷" to "Div", "π" to "Pi", "Ω" to "Ohm", "∑" to "Sum", "√" to "Root", "°" to "Deg", "≈" to "Approx"),
                                accent = p.themeAccent
                            ) { sym -> onInsertSymbol(sym); d() }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WsSheetsDrawContent(
    config: SuiteRibbonConfig,
    expansion: WsRibbonGroupExpansionState,
    activeTool: WsDrawTool,
    onSelectTool: (WsDrawTool) -> Unit
) {
    val p = LocalWsPalette.current
    val on = remember(config) { { id: String -> config.isSheetToolOn(id) } }
    val showPens = on("x_draw_pens")
    val showConvert = on("x_draw_ink_shape")

    if (showPens) {
        WsCollapsibleRibbonGroup("Drawing", expansion.isExpanded("DRAW"), { expansion.toggle("DRAW") }, Icons.Outlined.Brush, p.themeAccent, showConvert) {
            WsRibbonLargeBtn("Select\nObjects", icon = Icons.Outlined.NearMe, active = activeTool == WsDrawTool.SELECT, onClick = { onSelectTool(WsDrawTool.SELECT) })
            WsRibbonLargeBtn("Pen\nBlue", customIcon = { WsPenNibIcon(Color(0xFF2563EB)) }, active = activeTool == WsDrawTool.PEN_BLUE, onClick = { onSelectTool(WsDrawTool.PEN_BLUE) })
            WsRibbonLargeBtn("Pen\nBlack", customIcon = { WsPenNibIcon(Color(0xFF1F2937)) }, active = activeTool == WsDrawTool.PEN_BLACK, onClick = { onSelectTool(WsDrawTool.PEN_BLACK) })
            WsRibbonLargeBtn("Pen\nRed", customIcon = { WsPenNibIcon(Color(0xFFDC2626)) }, active = activeTool == WsDrawTool.PEN_RED, onClick = { onSelectTool(WsDrawTool.PEN_RED) })
            WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, active = activeTool == WsDrawTool.HIGHLIGHTER, onClick = { onSelectTool(WsDrawTool.HIGHLIGHTER) })
            WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, active = activeTool == WsDrawTool.ERASER, onClick = { onSelectTool(WsDrawTool.ERASER) })
        }
    }
    if (showConvert) {
        WsCollapsibleRibbonGroup("Convert", expansion.isExpanded("CONV"), { expansion.toggle("CONV") }, Icons.Outlined.Gesture, p.themeAccent, false) {
            WsRibbonLargeBtn("Ink to\nShape", icon = Icons.Outlined.Gesture, active = activeTool == WsDrawTool.INK_TO_SHAPE, onClick = { onSelectTool(WsDrawTool.INK_TO_SHAPE) })
        }
    }
}

// Excel-style Theme Colors (10x6 tint/shade matrix), Standard Colors row, and clear option
@Composable
private fun WsColorSwatchGrid(
    title: String,
    clearLabel: String,
    selectedColor: Color?,
    onPick: (Color?) -> Unit
) {
    val p = LocalWsPalette.current
    val themeBases = listOf(
        Color(0xFFFFFFFF), Color(0xFF000000), Color(0xFFEEECE1), Color(0xFF1F497D), Color(0xFF4F81BD),
        Color(0xFFC0504D), Color(0xFF9BBB59), Color(0xFF8064A2), Color(0xFF4BACC6), Color(0xFFF79646)
    )
    // Generates 5 tint/shade rows beneath the theme base row matching desktop Excel
    fun tintShade(base: Color, row: Int): Color {
        val factor = when (row) {
            0 -> 0.80f
            1 -> 0.60f
            2 -> 0.40f
            3 -> -0.25f
            else -> -0.50f
        }
        return if (base == Color(0xFFFFFFFF)) {
            val v = (1f - (row + 1) * 0.14f).coerceIn(0.18f, 0.95f)
            Color(v, v, v)
        } else if (base == Color(0xFF000000)) {
            val v = (0.50f - row * 0.09f).coerceIn(0.08f, 0.55f)
            Color(v, v, v)
        } else if (factor >= 0f) {
            Color(
                red = (base.red + (1f - base.red) * factor).coerceIn(0f, 1f),
                green = (base.green + (1f - base.green) * factor).coerceIn(0f, 1f),
                blue = (base.blue + (1f - base.blue) * factor).coerceIn(0f, 1f)
            )
        } else {
            val m = (1f + factor).coerceIn(0f, 1f)
            Color(
                red = (base.red * m).coerceIn(0f, 1f),
                green = (base.green * m).coerceIn(0f, 1f),
                blue = (base.blue * m).coerceIn(0f, 1f)
            )
        }
    }
    val standardColors = listOf(
        Color(0xFFC00000), Color(0xFFFF0000), Color(0xFFFFC000), Color(0xFFFFFF00), Color(0xFF92D050),
        Color(0xFF00B050), Color(0xFF00B0F0), Color(0xFF0070C0), Color(0xFF002060), Color(0xFF7030A0)
    )

    Column(modifier = Modifier.width(212.dp).padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
        // Base theme row
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            themeBases.forEach { col ->
                val isSel = selectedColor == col
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(col, RoundedCornerShape(2.dp))
                        .border(if (isSel) 1.5.dp else 0.55.dp, if (isSel) p.themeAccent else p.strongDivider, RoundedCornerShape(2.dp))
                        .clickable { onPick(col) }
                )
            }
        }
        // 5 tint/shade rows grouped tightly without vertical gaps between shades
        Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
            (0..4).forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    themeBases.forEach { base ->
                        val col = tintShade(base, r)
                        val isSel = selectedColor == col
                        Box(
                            modifier = Modifier
                                .size(16.dp, 13.dp)
                                .background(col, RoundedCornerShape(1.5.dp))
                                .border(if (isSel) 1.4.dp else 0.35.dp, if (isSel) p.themeAccent else p.divider, RoundedCornerShape(1.5.dp))
                                .clickable { onPick(col) }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(1.dp))
        Text("Standard Colors", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            standardColors.forEach { col ->
                val isSel = selectedColor == col
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(col, RoundedCornerShape(2.dp))
                        .border(if (isSel) 1.5.dp else 0.55.dp, if (isSel) p.themeAccent else p.strongDivider, RoundedCornerShape(2.dp))
                        .clickable { onPick(col) }
                )
            }
        }
        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .clickable { onPick(null) }
                .padding(vertical = 4.dp, horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(15.dp)
                    .background(if (clearLabel == "No Fill") Color.White else Color(0xFF111827), RoundedCornerShape(2.dp))
                    .border(0.7.dp, p.strongDivider, RoundedCornerShape(2.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (clearLabel == "No Fill") {
                    Text("/", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                }
            }
            Text(clearLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
        }
    }
}
