package shree.office.officesuite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.ViewQuilt
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.HorizontalSplit
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import shree.office.model.SuiteRibbonConfig

// Streamlined, zero-dummy Page Layout (NO Themes), Formulas, Data, Review, and View ribbon tabs
// dynamically filtered by Essential / Pro (Advanced) / Custom mode with labeled desktop sections
@Composable
fun WsSheetsPageLayoutContent(
    config: SuiteRibbonConfig,
    expansion: WsRibbonGroupExpansionState,
    pageSetup: WsPageSetup,
    showGridlines: Boolean,
    showHeadings: Boolean,
    onUpdatePageSetup: ((WsPageSetup) -> WsPageSetup) -> Unit,
    onOpenPageSetupDialog: () -> Unit,
    onOpenPrintPreview: () -> Unit,
    onPageBreakOp: (String) -> Unit,
    onPrintAreaOp: (Boolean) -> Unit,
    onToggleGridlines: () -> Unit,
    onToggleHeadings: () -> Unit
) {
    val p = LocalWsPalette.current
    val on = remember(config) { { id: String -> config.isSheetToolOn(id) } }

    var showMarginsMenu by remember { mutableStateOf(false) }
    var showOrientMenu by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showPrintAreaMenu by remember { mutableStateOf(false) }
    var showBreaksMenu by remember { mutableStateOf(false) }
    var showWidthMenu by remember { mutableStateOf(false) }
    var showHeightMenu by remember { mutableStateOf(false) }
    var showScaleMenu by remember { mutableStateOf(false) }

    val showSetup = on("x_pl_preview") || on("x_pl_margins") || on("x_pl_orientation") ||
        on("x_pl_size") || on("x_pl_print_area") || on("x_pl_breaks") || on("x_pl_print_titles")
    val showScale = on("x_pl_scale_fit")
    val showOptions = on("x_pl_gridlines") || on("x_pl_headings")

    val sections = buildList {
        if (showSetup) add("SETUP")
        if (showScale) add("SCALE")
        if (showOptions) add("OPTS")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "SETUP" -> WsCollapsibleRibbonGroup("Page Setup", expansion.isExpanded("SETUP"), { expansion.toggle("SETUP") }, Icons.Outlined.Margin, p.themeAccent, divAfter) {
                if (on("x_pl_preview")) {
                    WsRibbonLargeBtn("Print\nPreview", icon = Icons.Outlined.Print, onClick = onOpenPrintPreview)
                }
                if (on("x_pl_margins")) {
                    WsRibbonLargeBtn(
                        label = "Margins",
                        icon = Icons.Outlined.Margin,
                        hasDropdown = true,
                        expanded = showMarginsMenu,
                        onDismiss = { showMarginsMenu = false },
                        onClick = { showMarginsMenu = true },
                        menuContent = { dismiss ->
                            WsMarginsPopover(
                                currentPreset = pageSetup.marginPreset,
                                accent = p.themeAccent,
                                onPickPreset = { preset ->
                                    when (preset) {
                                        "Normal" -> onUpdatePageSetup { ps -> ps.copy(marginPreset = "Normal", leftIn = 0.7f, rightIn = 0.7f, topIn = 0.75f, bottomIn = 0.75f) }
                                        "Wide" -> onUpdatePageSetup { ps -> ps.copy(marginPreset = "Wide", leftIn = 1.0f, rightIn = 1.0f, topIn = 1.0f, bottomIn = 1.0f) }
                                        "Narrow" -> onUpdatePageSetup { ps -> ps.copy(marginPreset = "Narrow", leftIn = 0.25f, rightIn = 0.25f, topIn = 0.75f, bottomIn = 0.75f) }
                                        else -> onUpdatePageSetup { ps -> ps.copy(marginPreset = "Moderate", leftIn = 0.5f, rightIn = 0.5f, topIn = 0.75f, bottomIn = 0.75f) }
                                    }
                                    dismiss()
                                },
                                onCustomClick = { dismiss(); onOpenPageSetupDialog() }
                            )
                        }
                    )
                }
                if (on("x_pl_orientation")) {
                    WsRibbonLargeBtn(
                        label = "Orientation",
                        icon = Icons.Outlined.ScreenRotation,
                        hasDropdown = true,
                        expanded = showOrientMenu,
                        onDismiss = { showOrientMenu = false },
                        onClick = { showOrientMenu = true },
                        menuContent = { dismiss ->
                            WsOrientationPopover(
                                isLandscape = pageSetup.orientation == "Landscape",
                                accent = p.themeAccent
                            ) { land ->
                                onUpdatePageSetup { ps -> ps.copy(orientation = if (land) "Landscape" else "Portrait") }
                                dismiss()
                            }
                        }
                    )
                }
                if (on("x_pl_size")) {
                    WsRibbonLargeBtn(
                        label = "Size",
                        icon = Icons.AutoMirrored.Outlined.InsertDriveFile,
                        hasDropdown = true,
                        expanded = showSizeMenu,
                        onDismiss = { showSizeMenu = false },
                        onClick = { showSizeMenu = true },
                        menuContent = { dismiss ->
                            WsPaperSizePopover(
                                currentSize = pageSetup.paperSize,
                                accent = p.themeAccent
                            ) { sz ->
                                onUpdatePageSetup { ps -> ps.copy(paperSize = sz) }
                                dismiss()
                            }
                        }
                    )
                }
                if (on("x_pl_print_area")) {
                    WsRibbonLargeBtn(
                        label = "Print\nArea",
                        icon = Icons.Outlined.GridOn,
                        hasDropdown = true,
                        expanded = showPrintAreaMenu,
                        onDismiss = { showPrintAreaMenu = false },
                        onClick = { showPrintAreaMenu = true },
                        menuContent = { dismiss ->
                            WsMenuItem("Set Print Area", { onPrintAreaOp(true); dismiss() })
                            WsMenuItem("Clear Print Area", { onPrintAreaOp(false); dismiss() })
                        }
                    )
                }
                if (on("x_pl_breaks")) {
                    WsRibbonLargeBtn(
                        label = "Breaks",
                        icon = Icons.Outlined.InsertPageBreak,
                        hasDropdown = true,
                        expanded = showBreaksMenu,
                        onDismiss = { showBreaksMenu = false },
                        onClick = { showBreaksMenu = true },
                        menuContent = { dismiss ->
                            WsMenuItem("Insert Page Break", { onPageBreakOp("INSERT"); dismiss() })
                            WsMenuItem("Remove Page Break", { onPageBreakOp("REMOVE"); dismiss() })
                            WsMenuItem("Reset All Page Breaks", { onPageBreakOp("RESET"); dismiss() })
                        }
                    )
                }
                if (on("x_pl_print_titles")) {
                    WsRibbonLargeBtn("Print\nTitles", icon = Icons.Outlined.ViewHeadline, onClick = onOpenPageSetupDialog)
                }
            }

            "SCALE" -> WsCollapsibleRibbonGroup("Scale", expansion.isExpanded("SCALE"), { expansion.toggle("SCALE") }, Icons.Outlined.ZoomIn, p.themeAccent, divAfter) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box {
                        val wLabel = if (pageSetup.fitWidthPages == 0) "W: Auto" else "W: ${pageSetup.fitWidthPages} pg"
                        WsRibbonSelectBox(text = wLabel, widthDp = 82, onClick = { showWidthMenu = true })
                        DropdownMenu(expanded = showWidthMenu, onDismissRequest = { showWidthMenu = false }, containerColor = p.elevatedBg) {
                            listOf(0 to "Automatic", 1 to "1 page", 2 to "2 pages", 3 to "3 pages").forEach { (v, lbl) ->
                                WsMenuItem(lbl, { onUpdatePageSetup { ps -> ps.copy(fitWidthPages = v, fitToOnePage = (v == 1 && ps.fitHeightPages == 1)) }; showWidthMenu = false }, selected = pageSetup.fitWidthPages == v)
                            }
                        }
                    }
                    Box {
                        val hLabel = if (pageSetup.fitHeightPages == 0) "H: Auto" else "H: ${pageSetup.fitHeightPages} pg"
                        WsRibbonSelectBox(text = hLabel, widthDp = 82, onClick = { showHeightMenu = true })
                        DropdownMenu(expanded = showHeightMenu, onDismissRequest = { showHeightMenu = false }, containerColor = p.elevatedBg) {
                            listOf(0 to "Automatic", 1 to "1 page", 2 to "2 pages", 3 to "3 pages").forEach { (v, lbl) ->
                                WsMenuItem(lbl, { onUpdatePageSetup { ps -> ps.copy(fitHeightPages = v, fitToOnePage = (ps.fitWidthPages == 1 && v == 1)) }; showHeightMenu = false }, selected = pageSetup.fitHeightPages == v)
                            }
                        }
                    }
                }
                Box {
                    WsRibbonSelectBox(text = "${pageSetup.fitScalePct}%", widthDp = 64, onClick = { showScaleMenu = true })
                    DropdownMenu(expanded = showScaleMenu, onDismissRequest = { showScaleMenu = false }, containerColor = p.elevatedBg) {
                        listOf(50, 75, 85, 100, 115, 125, 150).forEach { pct ->
                            WsMenuItem("$pct%", { onUpdatePageSetup { ps -> ps.copy(fitScalePct = pct) }; showScaleMenu = false }, selected = pageSetup.fitScalePct == pct)
                        }
                    }
                }
            }

            "OPTS" -> WsCollapsibleRibbonGroup("Options", expansion.isExpanded("OPTS"), { expansion.toggle("OPTS") }, Icons.Outlined.GridOn, p.themeAccent, divAfter) {
                if (on("x_pl_gridlines")) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.Start) {
                        WsRibbonMiniRowBtn(
                            label = "Grid View",
                            icon = if (showGridlines) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            active = showGridlines,
                            onClick = onToggleGridlines
                        )
                        WsRibbonMiniRowBtn(
                            label = "Grid Print",
                            icon = if (pageSetup.printGridlines) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            active = pageSetup.printGridlines,
                            onClick = { onUpdatePageSetup { ps -> ps.copy(printGridlines = !ps.printGridlines) } }
                        )
                    }
                }
                if (on("x_pl_headings")) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.Start) {
                        WsRibbonMiniRowBtn(
                            label = "Hdr View",
                            icon = if (showHeadings) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            active = showHeadings,
                            onClick = onToggleHeadings
                        )
                        WsRibbonMiniRowBtn(
                            label = "Hdr Print",
                            icon = if (pageSetup.printHeadings) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            active = pageSetup.printHeadings,
                            onClick = { onUpdatePageSetup { ps -> ps.copy(printHeadings = !ps.printHeadings) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WsSheetsFormulasContent(
    config: SuiteRibbonConfig,
    expansion: WsRibbonGroupExpansionState,
    showFormulas: Boolean,
    namedRanges: Map<String, String>,
    onInsertFunction: (String) -> Unit,
    onToggleShowFormulas: () -> Unit,
    onFormulaAction: (String) -> Unit
) {
    val p = LocalWsPalette.current
    val on = remember(config) { { id: String -> config.isSheetToolOn(id) } }
    var showAutoSumMenu by remember { mutableStateOf(false) }
    var activeCat by remember { mutableStateOf<String?>(null) }
    var showNamedMenu by remember { mutableStateOf(false) }

    val showLib = on("x_fx_insert") || on("x_fx_autosum") || on("x_fx_categories")
    val showNames = on("x_fx_name_mgr")
    val showAudit = on("x_fx_trace") || on("x_fx_show") || on("x_fx_error_chk") || on("x_fx_evaluate")

    val sections = buildList {
        if (showLib) add("LIB")
        if (showNames) add("NAME")
        if (showAudit) add("AUDIT")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "LIB" -> WsCollapsibleRibbonGroup("Library", expansion.isExpanded("LIB"), { expansion.toggle("LIB") }, Icons.Outlined.Functions, p.themeAccent, divAfter) {
                if (on("x_fx_insert")) {
                    WsRibbonLargeBtn("Insert\nFunction", icon = Icons.Outlined.Functions, onClick = { onFormulaAction("PICK_FUNCTION") })
                }
                if (on("x_fx_autosum")) {
                    WsRibbonLargeBtn(
                        label = "AutoSum",
                        icon = Icons.Outlined.Calculate,
                        hasDropdown = true,
                        expanded = showAutoSumMenu,
                        onDismiss = { showAutoSumMenu = false },
                        onClick = { showAutoSumMenu = true },
                        menuContent = { dismiss ->
                            WsAutoSumPopover(
                                accent = p.themeAccent,
                                onPickFn = { fn -> onInsertFunction("AUTO_$fn"); dismiss() },
                                onMoreFunctions = { dismiss(); onFormulaAction("PICK_FUNCTION") }
                            )
                        }
                    )
                }
                if (on("x_fx_categories")) {
                    val libraryCols = listOf(
                        listOf(
                            "Financial" to listOf("PMT", "FV", "PV", "NPV", "IRR"),
                            "Logical" to listOf("IF", "AND", "OR", "NOT", "IFERROR"),
                            "Text" to listOf("LEFT", "RIGHT", "MID", "LEN", "TRIM", "UPPER")
                        ),
                        listOf(
                            "Date & Time" to listOf("TODAY", "NOW", "DATE", "YEAR", "MONTH"),
                            "Lookup" to listOf("VLOOKUP", "XLOOKUP", "INDEX", "MATCH"),
                            "Math & Stats" to listOf("ROUND", "ABS", "SQRT", "SUMIF", "MEDIAN", "RANK")
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        libraryCols.forEach { items ->
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                items.forEach { (cat, funcs) ->
                                    val icon = when (cat) {
                                        "Date & Time" -> Icons.Outlined.Schedule
                                        "Financial" -> Icons.Outlined.Analytics
                                        "Logical" -> Icons.Outlined.AccountTree
                                        "Text" -> Icons.Outlined.TextFields
                                        "Lookup" -> Icons.Outlined.Search
                                        else -> Icons.Outlined.Functions
                                    }
                                    Box {
                                        WsRibbonMiniRowBtn(label = cat, icon = icon, hasDropdown = true, onClick = { activeCat = cat })
                                        if (activeCat == cat) {
                                            DropdownMenu(
                                                expanded = true,
                                                onDismissRequest = { activeCat = null },
                                                containerColor = p.elevatedBg
                                            ) {
                                                funcs.forEach { fn ->
                                                    WsMenuItem(fn, { onInsertFunction(fn); activeCat = null })
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "NAME" -> WsCollapsibleRibbonGroup("Names", expansion.isExpanded("NAME"), { expansion.toggle("NAME") }, Icons.AutoMirrored.Outlined.Label, p.themeAccent, divAfter) {
                WsRibbonLargeBtn("Name\nManager", icon = Icons.AutoMirrored.Outlined.Label, onClick = { onFormulaAction("NAME_MANAGER") })
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Box {
                        WsRibbonMiniRowBtn("Use in Formula", icon = Icons.Outlined.Functions, hasDropdown = true, onClick = { showNamedMenu = true })
                        DropdownMenu(
                            expanded = showNamedMenu,
                            onDismissRequest = { showNamedMenu = false },
                            containerColor = p.elevatedBg
                        ) {
                            if (namedRanges.isEmpty()) {
                                WsMenuItem("(Define a name first)", { showNamedMenu = false; onFormulaAction("NAME_MANAGER") })
                            } else {
                                namedRanges.forEach { (n, ref) ->
                                    WsMenuItem("$n ($ref)", { showNamedMenu = false; onFormulaAction("USE_NAME:$n") })
                                }
                            }
                        }
                    }
                    WsRibbonMiniRowBtn("From Headers", icon = Icons.Outlined.GridOn, onClick = { onFormulaAction("CREATE_FROM_HEADERS") })
                }
            }

            "AUDIT" -> WsCollapsibleRibbonGroup("Auditing", expansion.isExpanded("AUDIT"), { expansion.toggle("AUDIT") }, Icons.Outlined.BugReport, p.themeAccent, divAfter) {
                if (on("x_fx_trace")) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        WsRibbonMiniRowBtn("Precedents", icon = Icons.AutoMirrored.Outlined.TrendingUp, onClick = { onFormulaAction("TRACE_PREC") })
                        WsRibbonMiniRowBtn("Dependents", icon = Icons.Outlined.AccountTree, onClick = { onFormulaAction("TRACE_DEP") })
                        WsRibbonMiniRowBtn("Clear Arrows", icon = Icons.Outlined.DeleteOutline, onClick = { onFormulaAction("CLEAR_TRACE") })
                    }
                }
                if (on("x_fx_show") || on("x_fx_error_chk") || on("x_fx_evaluate")) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        if (on("x_fx_show")) WsRibbonMiniRowBtn("Show Formulas", leadingText = "fx", active = showFormulas, onClick = onToggleShowFormulas)
                        if (on("x_fx_error_chk")) WsRibbonMiniRowBtn("Error Check", icon = Icons.Outlined.BugReport, onClick = { onFormulaAction("CHECK_ERRORS") })
                        if (on("x_fx_evaluate")) WsRibbonMiniRowBtn("Evaluate", icon = Icons.Outlined.Calculate, onClick = { onFormulaAction("EVALUATE") })
                    }
                }
            }
        }
    }
}

@Composable
fun WsSheetsDataContent(
    config: SuiteRibbonConfig,
    expansion: WsRibbonGroupExpansionState,
    hasFilter: Boolean,
    onSortColumn: (Boolean) -> Unit,
    onToggleFilter: () -> Unit,
    onDataAction: (String) -> Unit
) {
    val p = LocalWsPalette.current
    val on = remember(config) { { id: String -> config.isSheetToolOn(id) } }
    var showSortMenu by remember { mutableStateOf(false) }

    val showImport = on("x_data_import_csv")
    val showSort = on("x_data_sort") || on("x_data_filter") || on("x_data_adv_filter")
    val showTools = on("x_data_t2c") || on("x_data_flash") || on("x_data_dedup") || on("x_data_validate")
    val showForecast = on("x_data_goal_seek") || on("x_data_forecast") || on("x_data_stats")
    val showOutline = on("x_data_outline")

    val sections = buildList {
        if (showImport) add("IMP")
        if (showSort) add("SORT")
        if (showTools) add("TOOL")
        if (showForecast) add("FCST")
        if (showOutline) add("OUT")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "IMP" -> WsCollapsibleRibbonGroup("Import", expansion.isExpanded("IMP"), { expansion.toggle("IMP") }, Icons.Outlined.TableView, p.themeAccent, divAfter) {
                WsRibbonLargeBtn("From\nCSV / XLSX", icon = Icons.Outlined.TableView, onClick = { onDataAction("IMPORT_CSV") })
            }
            "SORT" -> WsCollapsibleRibbonGroup("Filter", expansion.isExpanded("SORT"), { expansion.toggle("SORT") }, Icons.Outlined.FilterAlt, p.themeAccent, divAfter) {
                if (on("x_data_sort")) {
                    WsRibbonLargeBtn(
                        label = "Sort",
                        icon = Icons.Outlined.SortByAlpha,
                        hasDropdown = true,
                        expanded = showSortMenu,
                        onDismiss = { showSortMenu = false },
                        onClick = { showSortMenu = true },
                        menuContent = { d ->
                            WsMenuItem("Sort A to Z", { onSortColumn(true); d() })
                            WsMenuItem("Sort Z to A", { onSortColumn(false); d() })
                        }
                    )
                }
                if (on("x_data_filter")) {
                    WsRibbonLargeBtn("Filter", icon = Icons.Outlined.FilterAlt, active = hasFilter, onClick = onToggleFilter)
                }
                if (on("x_data_filter") || on("x_data_adv_filter")) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        if (on("x_data_filter")) {
                            WsRibbonMiniRowBtn("Clear", icon = Icons.Outlined.CleaningServices, onClick = { onDataAction("CLEAR_FILTERS") })
                            WsRibbonMiniRowBtn("Reapply", icon = Icons.Outlined.Refresh, onClick = { onDataAction("REAPPLY_FILTER") })
                        }
                        if (on("x_data_adv_filter")) {
                            WsRibbonMiniRowBtn("Advanced", icon = Icons.Outlined.FilterAlt, onClick = { onDataAction("ADVANCED_FILTER") })
                        }
                    }
                }
            }
            "TOOL" -> WsCollapsibleRibbonGroup("Tools", expansion.isExpanded("TOOL"), { expansion.toggle("TOOL") }, Icons.Outlined.AutoFixHigh, p.themeAccent, divAfter) {
                if (on("x_data_t2c")) WsRibbonLargeBtn("Text to\nColumns", icon = Icons.Outlined.ViewColumn, onClick = { onDataAction("TEXT_TO_COLS") })
                if (on("x_data_flash")) WsRibbonLargeBtn("Flash\nFill", icon = Icons.Outlined.AutoFixHigh, onClick = { onDataAction("FLASH_FILL") })
                if (on("x_data_dedup")) WsRibbonLargeBtn("Remove\nDuplicates", icon = Icons.Outlined.HorizontalSplit, onClick = { onDataAction("REMOVE_DUPES") })
                if (on("x_data_validate")) WsRibbonLargeBtn("Data\nValidation", icon = Icons.AutoMirrored.Outlined.FactCheck, onClick = { onDataAction("VALIDATION") })
            }
            "FCST" -> WsCollapsibleRibbonGroup("Forecast", expansion.isExpanded("FCST"), { expansion.toggle("FCST") }, Icons.Outlined.Analytics, p.themeAccent, divAfter) {
                if (on("x_data_goal_seek")) WsRibbonLargeBtn("Goal\nSeek", icon = Icons.Outlined.Psychology, onClick = { onDataAction("GOAL_SEEK") })
                if (on("x_data_forecast")) WsRibbonLargeBtn("Forecast\nSheet", icon = Icons.AutoMirrored.Outlined.TrendingUp, onClick = { onDataAction("FORECAST") })
                if (on("x_data_stats")) WsRibbonLargeBtn("Data\nAnalysis", icon = Icons.Outlined.Analytics, onClick = { onDataAction("STATS") })
            }
            "OUT" -> WsCollapsibleRibbonGroup("Outline", expansion.isExpanded("OUT"), { expansion.toggle("OUT") }, Icons.Outlined.UnfoldMore, p.themeAccent, divAfter) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    WsRibbonMiniRowBtn("Group", icon = Icons.Outlined.UnfoldLess, onClick = { onDataAction("GROUP") })
                    WsRibbonMiniRowBtn("Ungroup", icon = Icons.Outlined.UnfoldMore, onClick = { onDataAction("UNGROUP") })
                    WsRibbonMiniRowBtn("Subtotal", icon = Icons.Outlined.Description, onClick = { onDataAction("SUBTOTAL") })
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    WsRibbonMiniRowBtn("Show Detail", icon = Icons.Outlined.Visibility, onClick = { onDataAction("SHOW_DETAIL") })
                    WsRibbonMiniRowBtn("Hide Detail", icon = Icons.Outlined.DeleteOutline, onClick = { onDataAction("HIDE_DETAIL") })
                    WsRibbonMiniRowBtn("Settings", icon = Icons.Outlined.Settings, onClick = { onDataAction("OUTLINE_SETTINGS") })
                }
            }
        }
    }
}

@Composable
fun WsSheetsReviewContent(
    config: SuiteRibbonConfig,
    expansion: WsRibbonGroupExpansionState,
    hasFilter: Boolean,
    isProtected: Boolean = false,
    onFormulaAction: (String) -> Unit,
    onInsertAction: (String) -> Unit,
    onReviewAction: (String) -> Unit
) {
    val p = LocalWsPalette.current
    val on = remember(config) { { id: String -> config.isSheetToolOn(id) } }
    var showProtectMenu by remember { mutableStateOf(false) }

    val showProof = on("x_rev_error_chk")
    val showComments = on("x_rev_comments")
    val showProtect = on("x_rev_protect_sheet") || on("x_rev_share")

    val sections = buildList {
        if (showProof) add("PROOF")
        if (showComments) add("CMT")
        if (showProtect) add("PROT")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "PROOF" -> WsCollapsibleRibbonGroup("Proofing", expansion.isExpanded("PROOF"), { expansion.toggle("PROOF") }, Icons.Outlined.Spellcheck, p.themeAccent, divAfter) {
                WsRibbonLargeBtn("Error\nCheck", icon = Icons.Outlined.Spellcheck, onClick = { onFormulaAction("CHECK_ERRORS") })
            }
            "CMT" -> WsCollapsibleRibbonGroup("Comments", expansion.isExpanded("CMT"), { expansion.toggle("CMT") }, Icons.AutoMirrored.Outlined.Comment, p.themeAccent, divAfter) {
                WsRibbonLargeBtn("New\nNote", icon = Icons.AutoMirrored.Outlined.Comment, onClick = { onInsertAction("COMMENT") })
            }
            "PROT" -> WsCollapsibleRibbonGroup("Protect", expansion.isExpanded("PROT"), { expansion.toggle("PROT") }, Icons.Outlined.Lock, p.themeAccent, divAfter) {
                if (on("x_rev_protect_sheet")) {
                    WsRibbonLargeBtn(
                        label = if (isProtected) "Unprotect\nSheet" else "Protect\nSheet",
                        icon = Icons.Outlined.Lock,
                        active = isProtected,
                        hasDropdown = true,
                        expanded = showProtectMenu,
                        onDismiss = { showProtectMenu = false },
                        onClick = { showProtectMenu = true },
                        menuContent = { d ->
                            WsMenuItem(if (isProtected) "Unprotect Active Sheet" else "Protect Active Sheet", { onReviewAction("PROTECT_SHEET"); d() })
                            WsMenuItem("Allow Filter Edit (${if (hasFilter) "On" else "Off"})", { onReviewAction("TOGGLE_FILTER_LOCK"); d() })
                            WsMenuItem("Highlight Formulas", { onReviewAction("LOCK_FORMULAS"); d() })
                        }
                    )
                }
                if (on("x_rev_share")) {
                    WsRibbonLargeBtn("Share\nWorkbook", icon = Icons.Outlined.Share, onClick = { onReviewAction("SHARE") })
                }
            }
        }
    }
}

@Composable
fun WsSheetsViewContent(
    config: SuiteRibbonConfig,
    expansion: WsRibbonGroupExpansionState,
    sheetViewMode: WsSheetViewMode,
    showGridlines: Boolean,
    showHeadings: Boolean,
    showFormulas: Boolean,
    onSetSheetViewMode: (WsSheetViewMode) -> Unit,
    onToggleGridlines: () -> Unit,
    onToggleHeadings: () -> Unit,
    onToggleShowFormulas: () -> Unit,
    onFreezeAction: (String) -> Unit,
    onZoomPreset: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    val on = remember(config) { { id: String -> config.isSheetToolOn(id) } }
    var showFreezeMenu by remember { mutableStateOf(false) }
    var showZoomMenu by remember { mutableStateOf(false) }

    val showViews = on("x_view_normal") || on("x_view_page_layout") || on("x_view_page_break")
    val showShow = on("x_view_gridlines") || on("x_view_headings") || on("x_view_formulas")
    val showFreeze = on("x_view_freeze")
    val showZoom = on("x_view_zoom")

    val sections = buildList {
        if (showViews) add("VIEW")
        if (showShow) add("SHOW")
        if (showFreeze) add("FRZ")
        if (showZoom) add("ZOOM")
    }

    sections.forEachIndexed { idx, key ->
        val divAfter = idx < sections.lastIndex
        when (key) {
            "VIEW" -> WsCollapsibleRibbonGroup("Views", expansion.isExpanded("VIEW"), { expansion.toggle("VIEW") }, Icons.Outlined.GridOn, p.themeAccent, divAfter) {
                if (on("x_view_normal")) WsRibbonLargeBtn("Normal", icon = Icons.Outlined.GridOn, active = sheetViewMode == WsSheetViewMode.NORMAL, onClick = { onSetSheetViewMode(WsSheetViewMode.NORMAL) })
                if (on("x_view_page_layout")) WsRibbonLargeBtn("Page\nLayout", icon = Icons.Outlined.Description, active = sheetViewMode == WsSheetViewMode.PAGE_LAYOUT, onClick = { onSetSheetViewMode(WsSheetViewMode.PAGE_LAYOUT) })
                if (on("x_view_page_break")) WsRibbonLargeBtn("Page Break\nPreview", icon = Icons.AutoMirrored.Outlined.ViewQuilt, active = sheetViewMode == WsSheetViewMode.PAGE_BREAK, onClick = { onSetSheetViewMode(WsSheetViewMode.PAGE_BREAK) })
            }
            "SHOW" -> WsCollapsibleRibbonGroup("Show", expansion.isExpanded("SHOW"), { expansion.toggle("SHOW") }, Icons.Outlined.Visibility, p.themeAccent, divAfter) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    if (on("x_view_gridlines")) WsRibbonMiniRowBtn("Gridlines", icon = if (showGridlines) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, active = showGridlines, onClick = onToggleGridlines)
                    if (on("x_view_headings")) WsRibbonMiniRowBtn("Headings", icon = if (showHeadings) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, active = showHeadings, onClick = onToggleHeadings)
                    if (on("x_view_formulas")) WsRibbonMiniRowBtn("Formulas", leadingText = "fx", active = showFormulas, onClick = onToggleShowFormulas)
                }
            }
            "FRZ" -> WsCollapsibleRibbonGroup("Freeze", expansion.isExpanded("FRZ"), { expansion.toggle("FRZ") }, Icons.Outlined.RateReview, p.themeAccent, divAfter) {
                WsRibbonLargeBtn(
                    label = "Freeze\nPanes",
                    icon = Icons.Outlined.RateReview,
                    hasDropdown = true,
                    expanded = showFreezeMenu,
                    onDismiss = { showFreezeMenu = false },
                    onClick = { showFreezeMenu = true },
                    menuContent = { d ->
                        WsMenuItem("Freeze Top Row", { onFreezeAction("TOP_ROW"); d() })
                        WsMenuItem("Freeze First Column", { onFreezeAction("FIRST_COL"); d() })
                        WsMenuItem("Freeze at Active Cell", { onFreezeAction("AT_CELL"); d() })
                        WsMenuItem("Unfreeze Panes", { onFreezeAction("UNFREEZE"); d() })
                    }
                )
            }
            "ZOOM" -> WsCollapsibleRibbonGroup("Zoom", expansion.isExpanded("ZOOM"), { expansion.toggle("ZOOM") }, Icons.Outlined.ZoomIn, p.themeAccent, divAfter) {
                WsRibbonLargeBtn(
                    label = "Zoom",
                    icon = Icons.Outlined.ZoomIn,
                    hasDropdown = true,
                    expanded = showZoomMenu,
                    onDismiss = { showZoomMenu = false },
                    onClick = { showZoomMenu = true },
                    menuContent = { d ->
                        WsZoomPresetsPopover(
                            presets = listOf(75 to "75%", 100 to "100%", 125 to "125%", 150 to "150%"),
                            accent = p.themeAccent
                        ) { z -> onZoomPreset(z); d() }
                    }
                )
            }
        }
    }
}
