package shree.office.worksuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.outlined.BorderAll
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PivotTableChart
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

@Composable
fun WsSheetsRibbon(
    tab: WsSheetsRibbonTab,
    activeStyle: WsCellStyle,
    activeDrawTool: WsDrawTool,
    pageSetup: WsPageSetup,
    showGridlines: Boolean,
    showHeadings: Boolean,
    showFormulas: Boolean,
    hasFilter: Boolean,
    namedRanges: Map<String, String>,
    onPasteMode: (String) -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onUpdateStyle: (WsCellStyle.() -> WsCellStyle) -> Unit,
    onMergeAction: (String) -> Unit,
    onInsertFunction: (String) -> Unit,
    onCondRule: (WsCondRuleType?) -> Unit,
    onFormatTable: (headerBg: Color, headerFg: Color, stripeBg: Color) -> Unit,
    onInsertAction: (String) -> Unit,
    onInsertChart: (WsChartType) -> Unit,
    onInsertSymbol: (String) -> Unit,
    onSelectDrawTool: (WsDrawTool) -> Unit,
    onUpdatePageSetup: (WsPageSetup.() -> WsPageSetup) -> Unit,
    onOpenPageSetupDialog: () -> Unit,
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
    onCellFormatAction: (String) -> Unit,
    onFindAction: (String) -> Unit,
    sheetViewMode: WsSheetViewMode = WsSheetViewMode.NORMAL,
    onSetSheetViewMode: (WsSheetViewMode) -> Unit = {},
    onFreezeAction: (String) -> Unit = {},
    onZoomPreset: (Int) -> Unit = {},
    onReviewAction: (String) -> Unit = {},
    onOpenMasterCommands: () -> Unit = {}
) {
    WsRibbonCard {
        when (tab) {
            WsSheetsRibbonTab.HOME -> WsSheetsHomeContent(
                activeStyle = activeStyle,
                onPasteMode = onPasteMode,
                onCut = onCut,
                onCopy = onCopy,
                onUpdateStyle = onUpdateStyle,
                onMergeAction = onMergeAction,
                onInsertFunction = onInsertFunction,
                onCondRule = onCondRule,
                onFormatTable = onFormatTable,
                onSortColumn = onSortColumn,
                onToggleFilter = onToggleFilter,
                onInsertRowOrCol = onInsertRowOrCol,
                onCellFormatAction = onCellFormatAction,
                onFindAction = onFindAction
            )
            WsSheetsRibbonTab.INSERT -> WsSheetsInsertContent(
                onInsertAction = onInsertAction,
                onInsertChart = onInsertChart,
                onInsertSymbol = onInsertSymbol
            )
            WsSheetsRibbonTab.DRAW -> WsSheetsDrawContent(
                activeTool = activeDrawTool,
                onSelectTool = onSelectDrawTool
            )
            WsSheetsRibbonTab.PAGE_LAYOUT -> WsSheetsPageLayoutContent(
                pageSetup = pageSetup,
                showGridlines = showGridlines,
                showHeadings = showHeadings,
                onUpdatePageSetup = onUpdatePageSetup,
                onOpenPageSetupDialog = onOpenPageSetupDialog,
                onPageBreakOp = onPageBreakOp,
                onPrintAreaOp = onPrintAreaOp,
                onToggleGridlines = onToggleGridlines,
                onToggleHeadings = onToggleHeadings
            )
            WsSheetsRibbonTab.FORMULAS -> WsSheetsFormulasContent(
                showFormulas = showFormulas,
                namedRanges = namedRanges,
                onInsertFunction = onInsertFunction,
                onToggleShowFormulas = onToggleShowFormulas,
                onFormulaAction = onFormulaAction
            )
            WsSheetsRibbonTab.DATA -> WsSheetsDataContent(
                hasFilter = hasFilter,
                onSortColumn = onSortColumn,
                onToggleFilter = onToggleFilter,
                onDataAction = onDataAction
            )
            WsSheetsRibbonTab.REVIEW -> WsSheetsReviewContent(
                hasFilter = hasFilter,
                onFormulaAction = onFormulaAction,
                onInsertAction = onInsertAction,
                onReviewAction = onReviewAction,
                onOpenMasterCommands = onOpenMasterCommands
            )
            WsSheetsRibbonTab.VIEW -> WsSheetsViewContent(
                sheetViewMode = sheetViewMode,
                showGridlines = showGridlines,
                showHeadings = showHeadings,
                showFormulas = showFormulas,
                onSetSheetViewMode = onSetSheetViewMode,
                onToggleGridlines = onToggleGridlines,
                onToggleHeadings = onToggleHeadings,
                onToggleShowFormulas = onToggleShowFormulas,
                onFreezeAction = onFreezeAction,
                onZoomPreset = onZoomPreset,
                onOpenMasterCommands = onOpenMasterCommands
            )
            WsSheetsRibbonTab.FILE -> Unit
        }
    }
}

@Composable
private fun WsSheetsHomeContent(
    activeStyle: WsCellStyle,
    onPasteMode: (String) -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onUpdateStyle: (WsCellStyle.() -> WsCellStyle) -> Unit,
    onMergeAction: (String) -> Unit,
    onInsertFunction: (String) -> Unit,
    onCondRule: (WsCondRuleType?) -> Unit,
    onFormatTable: (Color, Color, Color) -> Unit,
    onSortColumn: (Boolean) -> Unit,
    onToggleFilter: () -> Unit,
    onInsertRowOrCol: (String) -> Unit,
    onCellFormatAction: (String) -> Unit,
    onFindAction: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var showPasteMenu by remember { mutableStateOf(false) }
    var showFontMenu by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showBorderMenu by remember { mutableStateOf(false) }
    var showFillMenu by remember { mutableStateOf(false) }
    var showTextColorMenu by remember { mutableStateOf(false) }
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
    var showSortMenu by remember { mutableStateOf(false) }
    var showFindMenu by remember { mutableStateOf(false) }

    // 1. Clipboard Group
    WsRibbonLargeBtn(
        label = "Paste",
        customIcon = { WsPasteIcon(size = 26.dp) },
        hasDropdown = true,
        expanded = showPasteMenu,
        onDismiss = { showPasteMenu = false },
        onClick = { showPasteMenu = true },
        menuContent = { dismiss ->
            WsMenuItem("Paste All", { onPasteMode("ALL"); dismiss() })
            WsMenuItem("Paste Values Only", { onPasteMode("VALUES"); dismiss() })
            WsMenuItem("Paste Formulas Only", { onPasteMode("FORMULAS"); dismiss() })
            WsMenuItem("Paste Formatting Only", { onPasteMode("FORMAT"); dismiss() })
        }
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsRibbonTinyIconBtn(icon = Icons.Outlined.ContentCut, onClick = onCut)
        WsRibbonTinyIconBtn(icon = Icons.Outlined.ContentCopy, onClick = onCopy)
    }

    WsRibbonDivider()

    // 2. Font Group
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box {
                WsRibbonSelectBox(text = activeStyle.fontFamily, widthDp = 86, onClick = { showFontMenu = true })
                DropdownMenu(expanded = showFontMenu, onDismissRequest = { showFontMenu = false }, containerColor = p.elevatedBg) {
                    WsFontFamilies.forEach { fam ->
                        WsMenuItem(fam, { onUpdateStyle { copy(fontFamily = fam) }; showFontMenu = false }, selected = activeStyle.fontFamily == fam)
                    }
                }
            }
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            WsRibbonTinyIconBtn(glyph = "B", glyphBold = true, active = activeStyle.bold, onClick = { onUpdateStyle { copy(bold = !bold) } })
            WsRibbonTinyIconBtn(glyph = "I", glyphItalic = true, active = activeStyle.italic, onClick = { onUpdateStyle { copy(italic = !italic) } })
            WsRibbonTinyIconBtn(glyph = "U", glyphUnderline = true, active = activeStyle.underline, onClick = { onUpdateStyle { copy(underline = !underline) } })
            Box {
                WsRibbonTinyIconBtn(icon = Icons.Outlined.BorderAll, hasDropdown = true, active = activeStyle.borderMode != WsBorderMode.NONE || activeStyle.borderAll, onClick = { showBorderMenu = true })
                DropdownMenu(expanded = showBorderMenu, onDismissRequest = { showBorderMenu = false }, containerColor = p.elevatedBg) {
                    WsMenuItem("All Borders", { onUpdateStyle { copy(borderAll = true, borderMode = WsBorderMode.ALL) }; showBorderMenu = false })
                    WsMenuItem("Outside Borders", { onUpdateStyle { copy(borderAll = true, borderMode = WsBorderMode.OUTSIDE) }; showBorderMenu = false })
                    WsMenuItem("Thick Box Border", { onUpdateStyle { copy(borderAll = true, borderMode = WsBorderMode.THICK_BOX) }; showBorderMenu = false })
                    WsMenuItem("Bottom Border", { onUpdateStyle { copy(borderAll = false, borderMode = WsBorderMode.BOTTOM) }; showBorderMenu = false })
                    WsMenuItem("No Border", { onUpdateStyle { copy(borderAll = false, borderMode = WsBorderMode.NONE) }; showBorderMenu = false })
                }
            }
            Box {
                WsRibbonTinyIconBtn(
                    icon = Icons.Outlined.FormatColorFill,
                    underlineBarColor = activeStyle.fillColor ?: Color(0xFFFDE047),
                    hasDropdown = true,
                    onClick = { showFillMenu = true }
                )
                DropdownMenu(expanded = showFillMenu, onDismissRequest = { showFillMenu = false }, containerColor = p.elevatedBg) {
                    WsColorSwatchGrid(
                        title = "Fill Color",
                        onPick = { c -> onUpdateStyle { copy(fillColor = c) }; showFillMenu = false }
                    )
                }
            }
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
                        title = "Font Color",
                        onPick = { c -> onUpdateStyle { copy(textColor = c) }; showTextColorMenu = false }
                    )
                }
            }
        }
    }

    WsRibbonDivider()

    // 3. Alignment Group
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            WsRibbonTinyIconBtn(icon = Icons.Outlined.VerticalAlignTop, active = activeStyle.vAlign == WsVAlign.TOP, onClick = { onUpdateStyle { copy(vAlign = WsVAlign.TOP) } })
            WsRibbonTinyIconBtn(icon = Icons.Outlined.VerticalAlignCenter, active = activeStyle.vAlign == WsVAlign.MIDDLE, onClick = { onUpdateStyle { copy(vAlign = WsVAlign.MIDDLE) } })
            WsRibbonTinyIconBtn(icon = Icons.Outlined.VerticalAlignBottom, active = activeStyle.vAlign == WsVAlign.BOTTOM, onClick = { onUpdateStyle { copy(vAlign = WsVAlign.BOTTOM) } })
            WsRibbonMiniRowBtn(label = "Wrap Text", icon = Icons.AutoMirrored.Outlined.WrapText, active = activeStyle.wrapText, onClick = { onUpdateStyle { copy(wrapText = !wrapText) } })
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, active = activeStyle.hAlign == WsHAlign.LEFT, onClick = { onUpdateStyle { copy(hAlign = WsHAlign.LEFT) } })
            WsRibbonTinyIconBtn(icon = Icons.Outlined.FormatAlignCenter, active = activeStyle.hAlign == WsHAlign.CENTER, onClick = { onUpdateStyle { copy(hAlign = WsHAlign.CENTER) } })
            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatAlignRight, active = activeStyle.hAlign == WsHAlign.RIGHT, onClick = { onUpdateStyle { copy(hAlign = WsHAlign.RIGHT) } })
            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatIndentDecrease, onClick = { onUpdateStyle { copy(indent = (indent - 1).coerceAtLeast(0)) } })
            WsRibbonTinyIconBtn(icon = Icons.AutoMirrored.Outlined.FormatIndentIncrease, onClick = { onUpdateStyle { copy(indent = (indent + 1).coerceAtMost(8)) } })
            Box {
                WsRibbonMiniRowBtn(label = "Merge & Center", icon = Icons.AutoMirrored.Outlined.MergeType, hasDropdown = true, onClick = { showMergeMenu = true })
                DropdownMenu(expanded = showMergeMenu, onDismissRequest = { showMergeMenu = false }, containerColor = p.elevatedBg) {
                    WsMenuItem("Merge & Center (2 cols)", { onMergeAction("MERGE_CENTER"); showMergeMenu = false })
                    WsMenuItem("Merge Across (Row)", { onMergeAction("MERGE_ACROSS"); showMergeMenu = false })
                    WsMenuItem("Merge 2×2 Block", { onMergeAction("MERGE_BLOCK"); showMergeMenu = false })
                    WsMenuItem("Unmerge Cells", { onMergeAction("UNMERGE"); showMergeMenu = false })
                }
            }
        }
    }

    WsRibbonDivider()

    // 4. Number Group
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box {
            WsRibbonSelectBox(text = activeStyle.numberFormat, widthDp = 96, onClick = { showFormatMenu = true })
            DropdownMenu(expanded = showFormatMenu, onDismissRequest = { showFormatMenu = false }, containerColor = p.elevatedBg) {
                listOf("General", "Number", "Currency", "Accounting", "Percent", "Date", "Scientific", "Comma", "Integer", "Text").forEach { fmt ->
                    WsMenuItem(fmt, { onUpdateStyle { copy(numberFormat = fmt) }; showFormatMenu = false }, selected = activeStyle.numberFormat == fmt)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box {
                WsRibbonTinyIconBtn(glyph = activeStyle.currencySymbol, hasDropdown = true, onClick = { showCurrencyMenu = true })
                DropdownMenu(expanded = showCurrencyMenu, onDismissRequest = { showCurrencyMenu = false }, containerColor = p.elevatedBg) {
                    WsMenuItem("$ English (US)", { onUpdateStyle { copy(numberFormat = "Currency", currencySymbol = "$") }; showCurrencyMenu = false })
                    WsMenuItem("₹ INR (India)", { onUpdateStyle { copy(numberFormat = "Currency", currencySymbol = "₹") }; showCurrencyMenu = false })
                    WsMenuItem("€ Euro", { onUpdateStyle { copy(numberFormat = "Currency", currencySymbol = "€") }; showCurrencyMenu = false })
                    WsMenuItem("£ Pound", { onUpdateStyle { copy(numberFormat = "Currency", currencySymbol = "£") }; showCurrencyMenu = false })
                }
            }
            WsRibbonTinyIconBtn(glyph = "%", onClick = { onUpdateStyle { copy(numberFormat = "Percent") } })
            WsRibbonTinyIconBtn(glyph = ",", onClick = { onUpdateStyle { copy(numberFormat = "Comma") } })
            WsRibbonTinyIconBtn(glyph = ".0→", onClick = { onUpdateStyle { copy(decimals = (decimals + 1).coerceAtMost(6)) } })
            WsRibbonTinyIconBtn(glyph = "→.0", onClick = { onUpdateStyle { copy(decimals = (decimals - 1).coerceAtLeast(0)) } })
        }
    }

    WsRibbonDivider()

    // 5. Styles Group
    WsRibbonLargeBtn(
        label = "Conditional\nFormatting",
        icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
        hasDropdown = true,
        expanded = showCondMenu,
        onDismiss = { showCondMenu = false },
        onClick = { showCondMenu = true },
        menuContent = { dismiss ->
            WsMenuItem("Highlight > 100", { onCondRule(WsCondRuleType.HIGHLIGHT_GT); dismiss() })
            WsMenuItem("Highlight Negative (< 0)", { onCondRule(WsCondRuleType.HIGHLIGHT_LT); dismiss() })
            WsMenuItem("Top 3 Values", { onCondRule(WsCondRuleType.TOP_3); dismiss() })
            WsMenuItem("Data Bars", { onCondRule(WsCondRuleType.DATA_BARS); dismiss() })
            WsMenuItem("Color Scale (Heatmap)", { onCondRule(WsCondRuleType.COLOR_SCALE); dismiss() })
            HorizontalDivider(color = p.divider)
            WsMenuItem("Clear All Rules", { onCondRule(null); dismiss() })
        }
    )
    WsRibbonLargeBtn(
        label = "Format\nas Table",
        icon = Icons.Outlined.TableChart,
        hasDropdown = true,
        expanded = showTableMenu,
        onDismiss = { showTableMenu = false },
        onClick = { showTableMenu = true },
        menuContent = { dismiss ->
            WsMenuItem("Emerald Table", { onFormatTable(Color(0xFF107C41), Color.White, Color(0xFFE6F4EA)); dismiss() })
            WsMenuItem("Royal Blue Table", { onFormatTable(Color(0xFF1D4ED8), Color.White, Color(0xFFE8F0FE)); dismiss() })
            WsMenuItem("Warm Coral Table", { onFormatTable(Color(0xFFD24726), Color.White, Color(0xFFFCE8E6)); dismiss() })
        }
    )
    WsRibbonLargeBtn(
        label = "Cell\nStyles",
        icon = Icons.Outlined.Palette,
        hasDropdown = true,
        expanded = showStylesMenu,
        onDismiss = { showStylesMenu = false },
        onClick = { showStylesMenu = true },
        menuContent = { dismiss ->
            WsMenuItem("Normal", { onUpdateStyle { WsCellStyle() }; dismiss() })
            WsMenuItem("Good (Green)", { onUpdateStyle { copy(fillColor = Color(0xFFC6EFCE), textColor = Color(0xFF006100)) }; dismiss() })
            WsMenuItem("Bad (Red)", { onUpdateStyle { copy(fillColor = Color(0xFFFFC7CE), textColor = Color(0xFF9C0006)) }; dismiss() })
            WsMenuItem("Neutral (Amber)", { onUpdateStyle { copy(fillColor = Color(0xFFFFEB9C), textColor = Color(0xFF9C5700)) }; dismiss() })
            WsMenuItem("Heading 1", { onUpdateStyle { copy(bold = true, fontSize = 15, textColor = Color(0xFF1F4E79)) }; dismiss() })
            WsMenuItem("Total", { onUpdateStyle { copy(bold = true, borderAll = true, borderMode = WsBorderMode.THICK_BOX, fillColor = Color(0xFFF3F4F6)) }; dismiss() })
        }
    )

    WsRibbonDivider()

    // 6. Cells Group
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Box {
            WsRibbonMiniRowBtn("Insert", icon = Icons.Outlined.AddBox, hasDropdown = true, onClick = { showInsertCellMenu = true })
            DropdownMenu(expanded = showInsertCellMenu, onDismissRequest = { showInsertCellMenu = false }, containerColor = p.elevatedBg) {
                WsMenuItem("Insert Sheet Rows", { onInsertRowOrCol("ROW_INSERT"); showInsertCellMenu = false })
                WsMenuItem("Insert Sheet Columns", { onInsertRowOrCol("COL_INSERT"); showInsertCellMenu = false })
                WsMenuItem("Insert Sheet", { onInsertRowOrCol("SHEET_INSERT"); showInsertCellMenu = false })
            }
        }
        Box {
            WsRibbonMiniRowBtn("Delete", icon = Icons.Outlined.DeleteOutline, hasDropdown = true, onClick = { showDeleteCellMenu = true })
            DropdownMenu(expanded = showDeleteCellMenu, onDismissRequest = { showDeleteCellMenu = false }, containerColor = p.elevatedBg) {
                WsMenuItem("Delete Sheet Rows", { onInsertRowOrCol("ROW_DELETE"); showDeleteCellMenu = false })
                WsMenuItem("Delete Sheet Columns", { onInsertRowOrCol("COL_DELETE"); showDeleteCellMenu = false })
                WsMenuItem("Clear Cell Content", { onInsertRowOrCol("CLEAR_CELL"); showDeleteCellMenu = false })
                WsMenuItem("Clear Formatting", { onInsertRowOrCol("CLEAR_FORMAT"); showDeleteCellMenu = false })
            }
        }
        Box {
            WsRibbonMiniRowBtn("Format", icon = Icons.Outlined.Tune, hasDropdown = true, onClick = { showFormatCellMenu = true })
            DropdownMenu(expanded = showFormatCellMenu, onDismissRequest = { showFormatCellMenu = false }, containerColor = p.elevatedBg) {
                WsMenuItem("Row Height...", { onCellFormatAction("ROW_HEIGHT"); showFormatCellMenu = false })
                WsMenuItem("Column Width...", { onCellFormatAction("COL_WIDTH"); showFormatCellMenu = false })
                WsMenuItem("AutoFit Selection", { onCellFormatAction("AUTOFIT"); showFormatCellMenu = false })
            }
        }
    }

    WsRibbonDivider()

    // 7. Editing Group
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Box {
            WsRibbonMiniRowBtn("AutoSum", leadingText = "Σ", hasDropdown = true, onClick = { showAutoSumMenu = true })
            DropdownMenu(expanded = showAutoSumMenu, onDismissRequest = { showAutoSumMenu = false }, containerColor = p.elevatedBg) {
                listOf("SUM", "AVERAGE", "COUNT", "MAX", "MIN").forEach { fn ->
                    WsMenuItem(fn, { onInsertFunction("AUTO_$fn"); showAutoSumMenu = false })
                }
            }
        }
        WsRibbonMiniRowBtn("Clear", icon = Icons.Outlined.DeleteOutline, onClick = { onInsertRowOrCol("CLEAR_CELL") })
    }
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

@Composable
private fun WsSheetsInsertContent(
    onInsertAction: (String) -> Unit,
    onInsertChart: (WsChartType) -> Unit,
    onInsertSymbol: (String) -> Unit
) {
    var showPicMenu by remember { mutableStateOf(false) }
    var showShapeMenu by remember { mutableStateOf(false) }
    var showIconMenu by remember { mutableStateOf(false) }
    var showSymbolMenu by remember { mutableStateOf(false) }

    WsRibbonLargeBtn("PivotTable", icon = Icons.Outlined.PivotTableChart, onClick = { onInsertAction("PIVOT") })
    WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = { onInsertAction("TABLE") })
    WsRibbonDivider()
    WsRibbonLargeBtn(
        "Pictures", icon = Icons.Outlined.Image, hasDropdown = true,
        expanded = showPicMenu, onDismiss = { showPicMenu = false }, onClick = { showPicMenu = true },
        menuContent = { d ->
            WsMenuItem("Pick from Gallery...", { onInsertAction("PICTURE_PICK"); d() })
            WsMenuItem("Insert Image Badge", { onInsertAction("PICTURE_BADGE"); d() })
        }
    )
    WsRibbonLargeBtn(
        "Shapes", icon = Icons.Outlined.Category, hasDropdown = true,
        expanded = showShapeMenu, onDismiss = { showShapeMenu = false }, onClick = { showShapeMenu = true },
        menuContent = { d ->
            listOf("Rectangle", "Rounded Box", "Circle", "Arrow", "Callout").forEach { s ->
                WsMenuItem(s, { onInsertAction("SHAPE:$s"); d() })
            }
        }
    )
    WsRibbonLargeBtn(
        "Icons", icon = Icons.Outlined.GridOn, hasDropdown = true,
        expanded = showIconMenu, onDismiss = { showIconMenu = false }, onClick = { showIconMenu = true },
        menuContent = { d ->
            listOf("✓ Check" to "✓", "★ Star" to "★", "⚑ Flag" to "⚑", "↗ Trend Up" to "↗", "⚠ Warning" to "⚠").forEach { (lbl, sym) ->
                WsMenuItem(lbl, { onInsertSymbol(sym); d() })
            }
        }
    )
    WsRibbonDivider()
    WsRibbonLargeBtn("Recommended\nCharts", icon = Icons.AutoMirrored.Outlined.ShowChart, onClick = { onInsertChart(WsChartType.COLUMN) })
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
    WsRibbonDivider()
    WsRibbonLargeBtn("Slicer", icon = Icons.Outlined.FilterAlt, onClick = { onInsertAction("SLICER") })
    WsRibbonLargeBtn("Sparklines", icon = Icons.AutoMirrored.Outlined.ShowChart, onClick = { onInsertAction("SPARKLINE") })
    WsRibbonDivider()
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        WsRibbonMiniRowBtn("Button", icon = Icons.Outlined.AddBox, onClick = { onInsertAction("CTRL_BUTTON") })
        WsRibbonMiniRowBtn("Slider", icon = Icons.Outlined.Tune, onClick = { onInsertAction("CTRL_SLIDER") })
        WsRibbonMiniRowBtn("Spin Button", icon = Icons.Outlined.ViewHeadline, onClick = { onInsertAction("CTRL_SPIN") })
    }
    WsRibbonDivider()
    WsRibbonLargeBtn("Checkbox", icon = Icons.Outlined.CheckBox, onClick = { onInsertAction("CHECKBOX") })
    WsRibbonLargeBtn("Link", icon = Icons.Outlined.Link, onClick = { onInsertAction("LINK") })
    WsRibbonLargeBtn("Comment", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { onInsertAction("COMMENT") })
    WsRibbonLargeBtn("Text\nBox", icon = Icons.Outlined.TextFields, onClick = { onInsertAction("TEXTBOX") })
    WsRibbonLargeBtn("Header &\nFooter", icon = Icons.Outlined.TableRows, onClick = { onInsertAction("HEADER_FOOTER") })
    WsRibbonDivider()
    WsRibbonLargeBtn("Equation", icon = Icons.Outlined.Functions, onClick = { onInsertAction("EQUATION") })
    WsRibbonLargeBtn(
        "Symbol", icon = Icons.AutoMirrored.Outlined.TextSnippet, hasDropdown = true,
        expanded = showSymbolMenu, onDismiss = { showSymbolMenu = false }, onClick = { showSymbolMenu = true },
        menuContent = { d ->
            listOf("₹", "€", "£", "±", "×", "÷", "π", "Ω", "∑", "√").forEach { sym ->
                WsMenuItem(sym, { onInsertSymbol(sym); d() })
            }
        }
    )
}

@Composable
private fun WsSheetsDrawContent(
    activeTool: WsDrawTool,
    onSelectTool: (WsDrawTool) -> Unit
) {
    WsRibbonLargeBtn("Select\nObjects", icon = Icons.Outlined.NearMe, active = activeTool == WsDrawTool.SELECT, onClick = { onSelectTool(WsDrawTool.SELECT) })
    WsRibbonDivider()
    WsRibbonLargeBtn("Pen\nBlue", customIcon = { WsPenNibIcon(Color(0xFF2563EB)) }, active = activeTool == WsDrawTool.PEN_BLUE, onClick = { onSelectTool(WsDrawTool.PEN_BLUE) })
    WsRibbonLargeBtn("Pen\nBlack", customIcon = { WsPenNibIcon(Color(0xFF1F2937)) }, active = activeTool == WsDrawTool.PEN_BLACK, onClick = { onSelectTool(WsDrawTool.PEN_BLACK) })
    WsRibbonLargeBtn("Pen\nRed", customIcon = { WsPenNibIcon(Color(0xFFDC2626)) }, active = activeTool == WsDrawTool.PEN_RED, onClick = { onSelectTool(WsDrawTool.PEN_RED) })
    WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, active = activeTool == WsDrawTool.HIGHLIGHTER, onClick = { onSelectTool(WsDrawTool.HIGHLIGHTER) })
    WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, active = activeTool == WsDrawTool.ERASER, onClick = { onSelectTool(WsDrawTool.ERASER) })
    WsRibbonDivider()
    WsRibbonLargeBtn("Ink to\nShape", icon = Icons.Outlined.Gesture, active = activeTool == WsDrawTool.INK_TO_SHAPE, onClick = { onSelectTool(WsDrawTool.INK_TO_SHAPE) })
}

@Composable
private fun WsColorSwatchGrid(title: String, onPick: (Color?) -> Unit) {
    val p = LocalWsPalette.current
    val rows = listOf(
        listOf(Color(0xFF111827), Color(0xFF4B5563), Color(0xFFDC2626), Color(0xFFEA580C), Color(0xFFCA8A04), Color(0xFF16A34A)),
        listOf(Color(0xFF0284C7), Color(0xFF2563EB), Color(0xFF7C3AED), Color(0xFFDB2777), Color(0xFFFEF08A), Color(0xFFBBF7D0)),
        listOf(Color(0xFFBAE6FD), Color(0xFFE0E7FF), Color(0xFFFCE7F3), Color(0xFFF3F4F6), Color(0xFFE5E7EB), Color(0xFFFFFFFF))
    )
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { col ->
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(col)
                            .border(0.7.dp, p.strongDivider, RoundedCornerShape(4.dp))
                            .clickable { onPick(col) }
                    )
                }
            }
        }
        HorizontalDivider(color = p.divider)
        Text(
            text = "Clear / Automatic",
            fontSize = 12.sp,
            color = p.textPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable { onPick(null) }
                .padding(vertical = 4.dp, horizontal = 2.dp)
        )
    }
}
