package shree.office.worksuite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.HorizontalSplit
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Fully live Page Layout, Formulas, and Data ribbon tabs (ZERO dummy toast controls!)
@Composable
fun WsSheetsPageLayoutContent(
    pageSetup: WsPageSetup,
    showGridlines: Boolean,
    showHeadings: Boolean,
    onUpdatePageSetup: (WsPageSetup.() -> WsPageSetup) -> Unit,
    onOpenPageSetupDialog: () -> Unit,
    onPageBreakOp: (String) -> Unit,
    onPrintAreaOp: (Boolean) -> Unit,
    onToggleGridlines: () -> Unit,
    onToggleHeadings: () -> Unit
) {
    var showThemesMenu by remember { mutableStateOf(false) }
    var showMarginsMenu by remember { mutableStateOf(false) }
    var showOrientMenu by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showPrintAreaMenu by remember { mutableStateOf(false) }
    var showBreaksMenu by remember { mutableStateOf(false) }

    val activeTheme = WsOfficeColorThemes.find { it.name == pageSetup.themeName } ?: WsOfficeColorThemes.first()

    WsRibbonLargeBtn(
        label = "Themes",
        customIcon = { WsThemeGridIcon(activeTheme.colors, size = 24.dp) },
        hasDropdown = true,
        expanded = showThemesMenu,
        onDismiss = { showThemesMenu = false },
        onClick = { showThemesMenu = true },
        menuContent = { dismiss ->
            WsOfficeColorThemes.forEach { preset ->
                WsMenuItem(
                    text = preset.name,
                    selected = pageSetup.themeName == preset.name,
                    leading = { WsThemeGridIcon(preset.colors, size = 20.dp) },
                    onClick = {
                        onUpdatePageSetup { copy(themeName = preset.name) }
                        dismiss()
                    }
                )
            }
        }
    )

    WsRibbonDivider()

    WsRibbonLargeBtn(
        label = "Margins",
        icon = Icons.Outlined.Margin,
        hasDropdown = true,
        expanded = showMarginsMenu,
        onDismiss = { showMarginsMenu = false },
        onClick = { showMarginsMenu = true },
        menuContent = { dismiss ->
            WsMenuItem("Normal", { onUpdatePageSetup { copy(marginPreset = "Normal", leftIn = 0.7f, rightIn = 0.7f, topIn = 0.75f, bottomIn = 0.75f) }; dismiss() }, selected = pageSetup.marginPreset == "Normal")
            WsMenuItem("Wide", { onUpdatePageSetup { copy(marginPreset = "Wide", leftIn = 1.0f, rightIn = 1.0f, topIn = 1.0f, bottomIn = 1.0f) }; dismiss() }, selected = pageSetup.marginPreset == "Wide")
            WsMenuItem("Narrow", { onUpdatePageSetup { copy(marginPreset = "Narrow", leftIn = 0.25f, rightIn = 0.25f, topIn = 0.75f, bottomIn = 0.75f) }; dismiss() }, selected = pageSetup.marginPreset == "Narrow")
            WsMenuItem("Custom Margins...", { dismiss(); onOpenPageSetupDialog() })
        }
    )

    WsRibbonLargeBtn(
        label = "Orientation",
        icon = Icons.Outlined.ScreenRotation,
        hasDropdown = true,
        expanded = showOrientMenu,
        onDismiss = { showOrientMenu = false },
        onClick = { showOrientMenu = true },
        menuContent = { dismiss ->
            WsMenuItem("Portrait", { onUpdatePageSetup { copy(orientation = "Portrait") }; dismiss() }, selected = pageSetup.orientation == "Portrait")
            WsMenuItem("Landscape", { onUpdatePageSetup { copy(orientation = "Landscape") }; dismiss() }, selected = pageSetup.orientation == "Landscape")
        }
    )

    WsRibbonLargeBtn(
        label = "Size",
        icon = Icons.AutoMirrored.Outlined.InsertDriveFile,
        hasDropdown = true,
        expanded = showSizeMenu,
        onDismiss = { showSizeMenu = false },
        onClick = { showSizeMenu = true },
        menuContent = { dismiss ->
            WsPaperSizes.forEach { sz ->
                WsMenuItem(sz, { onUpdatePageSetup { copy(paperSize = sz) }; dismiss() }, selected = pageSetup.paperSize == sz)
            }
        }
    )

    WsRibbonLargeBtn(
        label = "Print\nArea",
        icon = Icons.Outlined.Print,
        hasDropdown = true,
        expanded = showPrintAreaMenu,
        onDismiss = { showPrintAreaMenu = false },
        onClick = { showPrintAreaMenu = true },
        menuContent = { dismiss ->
            WsMenuItem("Set Print Area", { onPrintAreaOp(true); dismiss() })
            WsMenuItem("Clear Print Area", { onPrintAreaOp(false); dismiss() })
        }
    )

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

    WsRibbonLargeBtn("Print\nTitles", icon = Icons.Outlined.GridOn, onClick = onOpenPageSetupDialog)

    WsRibbonDivider()

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Gridlines", icon = if (showGridlines) Icons.Outlined.CheckBox else Icons.Outlined.GridOn, active = showGridlines, onClick = onToggleGridlines)
        WsRibbonMiniRowBtn("Headings", icon = if (showHeadings) Icons.Outlined.CheckBox else Icons.Outlined.ViewHeadline, active = showHeadings, onClick = onToggleHeadings)
    }
}

@Composable
fun WsSheetsFormulasContent(
    showFormulas: Boolean,
    namedRanges: Map<String, String>,
    onInsertFunction: (String) -> Unit,
    onToggleShowFormulas: () -> Unit,
    onFormulaAction: (String) -> Unit
) {
    var showAutoSumMenu by remember { mutableStateOf(false) }
    var activeCat by remember { mutableStateOf<String?>(null) }
    var showNamedMenu by remember { mutableStateOf(false) }

    WsRibbonLargeBtn("Insert\nFunction", icon = Icons.Outlined.Functions, onClick = { onFormulaAction("PICK_FUNCTION") })
    WsRibbonDivider()
    WsRibbonLargeBtn(
        label = "AutoSum",
        icon = Icons.Outlined.Calculate,
        hasDropdown = true,
        expanded = showAutoSumMenu,
        onDismiss = { showAutoSumMenu = false },
        onClick = { showAutoSumMenu = true },
        menuContent = { dismiss ->
            listOf("SUM", "AVERAGE", "COUNT", "MAX", "MIN").forEach { fn ->
                WsMenuItem(fn, { onInsertFunction("AUTO_$fn"); dismiss() })
            }
        }
    )
    val libraryCols = listOf(
        listOf(
            "Recently Used" to listOf("SUM", "AVERAGE", "COUNT", "MAX", "MIN"),
            "Financial" to listOf("PMT", "FV", "PV", "NPV", "IRR"),
            "Logical" to listOf("IF", "AND", "OR", "NOT", "IFERROR")
        ),
        listOf(
            "Text" to listOf("LEFT", "RIGHT", "MID", "LEN", "TRIM", "UPPER"),
            "Date & Time" to listOf("TODAY", "NOW", "DATE", "YEAR", "MONTH"),
            "Lookup & Reference" to listOf("VLOOKUP", "XLOOKUP", "INDEX", "MATCH")
        ),
        listOf(
            "Math & Trig" to listOf("ROUND", "ABS", "SQRT", "POWER", "SUMIF"),
            "More Functions" to listOf("MEDIAN", "STDEV", "RANK", "UNIQUE")
        )
    )
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        libraryCols.forEach { items ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items.forEach { (cat, funcs) ->
                    val icon = when (cat) {
                        "Recently Used", "Date & Time" -> Icons.Outlined.Schedule
                        "Financial" -> Icons.Outlined.Analytics
                        "Logical" -> Icons.Outlined.AccountTree
                        "Text" -> Icons.Outlined.TextFields
                        "Lookup & Reference" -> Icons.Outlined.Search
                        else -> Icons.Outlined.Functions
                    }
                    Box {
                        WsRibbonMiniRowBtn(label = cat, icon = icon, hasDropdown = true, onClick = { activeCat = cat })
                        if (activeCat == cat) {
                            DropdownMenu(
                                expanded = true,
                                onDismissRequest = { activeCat = null },
                                containerColor = LocalWsPalette.current.elevatedBg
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

    WsRibbonDivider()

    WsRibbonLargeBtn("Name\nManager", icon = Icons.AutoMirrored.Outlined.Label, onClick = { onFormulaAction("NAME_MANAGER") })
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Define Name", icon = Icons.AutoMirrored.Outlined.Label, onClick = { onFormulaAction("NAME_MANAGER") })
        Box {
            WsRibbonMiniRowBtn("Use in Formula", icon = Icons.Outlined.Functions, hasDropdown = true, onClick = { showNamedMenu = true })
            DropdownMenu(
                expanded = showNamedMenu,
                onDismissRequest = { showNamedMenu = false },
                containerColor = LocalWsPalette.current.elevatedBg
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
        WsRibbonMiniRowBtn("Create from Selection", icon = Icons.Outlined.GridOn, onClick = { onFormulaAction("CREATE_FROM_HEADERS") })
    }

    WsRibbonDivider()

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Trace Precedents", icon = Icons.AutoMirrored.Outlined.TrendingUp, onClick = { onFormulaAction("TRACE_PREC") })
        WsRibbonMiniRowBtn("Trace Dependents", icon = Icons.Outlined.AccountTree, onClick = { onFormulaAction("TRACE_DEP") })
        WsRibbonMiniRowBtn("Remove Arrows", icon = Icons.Outlined.DeleteOutline, onClick = { onFormulaAction("CLEAR_TRACE") })
    }
    Spacer(Modifier.width(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Show Formulas", leadingText = "fx", active = showFormulas, onClick = onToggleShowFormulas)
        WsRibbonMiniRowBtn("Error Checking", icon = Icons.Outlined.BugReport, hasDropdown = true, onClick = { onFormulaAction("CHECK_ERRORS") })
        WsRibbonMiniRowBtn("Evaluate Formula", icon = Icons.Outlined.Calculate, onClick = { onFormulaAction("EVALUATE") })
    }
}

@Composable
fun WsSheetsDataContent(
    hasFilter: Boolean,
    onSortColumn: (Boolean) -> Unit,
    onToggleFilter: () -> Unit,
    onDataAction: (String) -> Unit
) {
    var showWhatIf by remember { mutableStateOf(false) }

    WsRibbonLargeBtn("Get Data\n(Text/CSV)", icon = Icons.Outlined.TableView, onClick = { onDataAction("IMPORT_CSV") })
    WsRibbonDivider()
    WsRibbonLargeBtn("Sort", icon = Icons.Outlined.SortByAlpha, onClick = { onSortColumn(true) })
    WsRibbonLargeBtn("Filter", icon = Icons.Outlined.FilterAlt, active = hasFilter, onClick = onToggleFilter)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Clear", icon = Icons.Outlined.CleaningServices, onClick = { onDataAction("CLEAR_FILTERS") })
        WsRibbonMiniRowBtn("Reapply", icon = Icons.Outlined.Refresh, onClick = { onDataAction("REAPPLY_FILTER") })
        WsRibbonMiniRowBtn("Advanced", icon = Icons.Outlined.FilterAlt, onClick = { onDataAction("ADVANCED_FILTER") })
    }
    WsRibbonDivider()
    WsRibbonLargeBtn("Text to\nColumns", icon = Icons.Outlined.ViewColumn, onClick = { onDataAction("TEXT_TO_COLS") })
    WsRibbonLargeBtn("Flash\nFill", icon = Icons.Outlined.AutoFixHigh, onClick = { onDataAction("FLASH_FILL") })
    WsRibbonLargeBtn("Remove\nDuplicates", icon = Icons.Outlined.HorizontalSplit, onClick = { onDataAction("REMOVE_DUPES") })
    WsRibbonLargeBtn("Data\nValidation", icon = Icons.AutoMirrored.Outlined.FactCheck, onClick = { onDataAction("VALIDATION") })
    WsRibbonDivider()
    WsRibbonLargeBtn(
        label = "What-If\nAnalysis",
        icon = Icons.Outlined.Psychology,
        hasDropdown = true,
        expanded = showWhatIf,
        onDismiss = { showWhatIf = false },
        onClick = { showWhatIf = true },
        menuContent = { d ->
            WsMenuItem("Goal Seek...", { onDataAction("GOAL_SEEK"); d() })
            WsMenuItem("Solver...", { onDataAction("GOAL_SEEK"); d() })
        }
    )
    WsRibbonLargeBtn("Forecast\nSheet", icon = Icons.AutoMirrored.Outlined.TrendingUp, onClick = { onDataAction("FORECAST") })
    WsRibbonDivider()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Group", icon = Icons.Outlined.UnfoldLess, onClick = { onDataAction("GROUP") })
        WsRibbonMiniRowBtn("Ungroup", icon = Icons.Outlined.UnfoldMore, onClick = { onDataAction("UNGROUP") })
        WsRibbonMiniRowBtn("Subtotal", icon = Icons.Outlined.Description, onClick = { onDataAction("SUBTOTAL") })
    }
    Spacer(Modifier.width(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Show Detail", icon = Icons.Outlined.Visibility, onClick = { onDataAction("SHOW_DETAIL") })
        WsRibbonMiniRowBtn("Hide Detail", icon = Icons.Outlined.DeleteOutline, onClick = { onDataAction("HIDE_DETAIL") })
        WsRibbonMiniRowBtn("Settings", icon = Icons.Outlined.Settings, onClick = { onDataAction("OUTLINE_SETTINGS") })
    }
    WsRibbonDivider()
    WsRibbonLargeBtn("Data\nAnalysis", icon = Icons.Outlined.Analytics, onClick = { onDataAction("STATS") })
    WsRibbonLargeBtn("Solver", icon = Icons.Outlined.Functions, onClick = { onDataAction("GOAL_SEEK") })
}
