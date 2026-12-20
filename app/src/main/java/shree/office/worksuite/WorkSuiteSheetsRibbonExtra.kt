package shree.office.worksuite

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Page Layout, Formulas, and Data ribbon tabs matching video frames 00:28–00:58
@Composable
fun WsSheetsPageLayoutContent(
    pageSetup: WsPageSetup,
    showGridlines: Boolean,
    showHeadings: Boolean,
    onUpdatePageSetup: (WsPageSetup.() -> WsPageSetup) -> Unit,
    onOpenPageSetupDialog: () -> Unit,
    onToggleGridlines: () -> Unit,
    onToggleHeadings: () -> Unit,
    onActionMessage: (String) -> Unit
) {
    var showThemesMenu by remember { mutableStateOf(false) }
    var showMarginsMenu by remember { mutableStateOf(false) }
    var showOrientMenu by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showPrintAreaMenu by remember { mutableStateOf(false) }
    var showBreaksMenu by remember { mutableStateOf(false) }

    val activeTheme = WsOfficeColorThemes.find { it.name == pageSetup.themeName } ?: WsOfficeColorThemes.first()

    // Themes ▾ (exact 7 themes with 4-color mini swatches — frame 00:33)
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
                        onActionMessage("Theme: ${preset.name}")
                        dismiss()
                    }
                )
            }
        }
    )

    WsRibbonDivider()

    // Margins ▾ (exact frame 00:31)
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

    // Orientation ▾ (exact frame 00:30)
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

    // Size ▾ (exact full paper size list — frame 00:35)
    WsRibbonLargeBtn(
        label = "Size",
        icon = Icons.AutoMirrored.Outlined.InsertDriveFile,
        hasDropdown = true,
        expanded = showSizeMenu,
        onDismiss = { showSizeMenu = false },
        onClick = { showSizeMenu = true },
        menuContent = { dismiss ->
            WsPaperSizes.forEach { sz ->
                WsMenuItem(sz, { onUpdatePageSetup { copy(paperSize = sz) }; onActionMessage("Paper: $sz"); dismiss() }, selected = pageSetup.paperSize == sz)
            }
        }
    )

    // Print Area ▾ (exact frame 00:37)
    WsRibbonLargeBtn(
        label = "Print\nArea",
        icon = Icons.Outlined.Print,
        hasDropdown = true,
        expanded = showPrintAreaMenu,
        onDismiss = { showPrintAreaMenu = false },
        onClick = { showPrintAreaMenu = true },
        menuContent = { dismiss ->
            WsMenuItem("Set Print Area", { onUpdatePageSetup { copy(printArea = "Active Selection") }; onActionMessage("Print area set"); dismiss() })
            WsMenuItem("Clear Print Area", { onUpdatePageSetup { copy(printArea = null) }; onActionMessage("Print area cleared"); dismiss() })
        }
    )

    // Breaks ▾ (exact frame 00:38)
    WsRibbonLargeBtn(
        label = "Breaks",
        icon = Icons.Outlined.InsertPageBreak,
        hasDropdown = true,
        expanded = showBreaksMenu,
        onDismiss = { showBreaksMenu = false },
        onClick = { showBreaksMenu = true },
        menuContent = { dismiss ->
            WsMenuItem("Insert Page Break", { onActionMessage("Page break inserted"); dismiss() })
            WsMenuItem("Remove Page Break", { onActionMessage("Page break removed"); dismiss() })
            WsMenuItem("Reset All Page Breaks", { onUpdatePageSetup { copy(pageBreaks = emptySet()) }; onActionMessage("All breaks reset"); dismiss() })
        }
    )

    // Print Titles (opens exact Page Setup dialog — frame 00:43)
    WsRibbonLargeBtn(
        label = "Print\nTitles",
        icon = Icons.Outlined.GridOn,
        onClick = onOpenPageSetupDialog
    )

    WsRibbonDivider()

    // Sheet Options: Gridlines & Headings
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Gridlines", icon = if (showGridlines) Icons.Outlined.CheckBox else Icons.Outlined.GridOn, active = showGridlines, onClick = onToggleGridlines)
        WsRibbonMiniRowBtn("Headings", icon = if (showHeadings) Icons.Outlined.CheckBox else Icons.Outlined.ViewHeadline, active = showHeadings, onClick = onToggleHeadings)
    }
}

@Composable
fun WsSheetsFormulasContent(
    showFormulas: Boolean,
    onInsertFunction: (String) -> Unit,
    onToggleShowFormulas: () -> Unit,
    onActionMessage: (String) -> Unit
) {
    var showAutoSumMenu by remember { mutableStateOf(false) }
    var activeCat by remember { mutableStateOf<String?>(null) }

    WsRibbonLargeBtn("Insert\nFunction", icon = Icons.Outlined.Functions, onClick = { onInsertFunction("SUM") })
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
                WsMenuItem(fn, { onInsertFunction(fn); dismiss() })
            }
        }
    )
    // 2-col stacked Function Library categories (exact frames 00:46–00:47)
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
                        "Recently Used" -> Icons.Outlined.Schedule
                        "Financial" -> Icons.Outlined.Analytics
                        "Logical" -> Icons.Outlined.AccountTree
                        "Text" -> Icons.Outlined.TextFields
                        "Date & Time" -> Icons.Outlined.Schedule
                        "Lookup & Reference" -> Icons.Outlined.Search
                        else -> Icons.Outlined.Functions
                    }
                    androidx.compose.foundation.layout.Box {
                        WsRibbonMiniRowBtn(
                            label = cat,
                            icon = icon,
                            hasDropdown = true,
                            onClick = { activeCat = cat }
                        )
                        if (activeCat == cat) {
                            androidx.compose.material3.DropdownMenu(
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

    // Defined Names group (frame 00:47)
    WsRibbonLargeBtn("Name\nManager", icon = Icons.AutoMirrored.Outlined.Label, onClick = { onActionMessage("Name Manager opened") })
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Define Name", icon = Icons.AutoMirrored.Outlined.Label, onClick = { onActionMessage("Define Name ready") })
        WsRibbonMiniRowBtn("Use in Formula", icon = Icons.Outlined.Functions, hasDropdown = true, onClick = { onActionMessage("No named ranges yet") })
        WsRibbonMiniRowBtn("Create from Selection", icon = Icons.Outlined.GridOn, onClick = { onActionMessage("Names created from headers") })
    }

    WsRibbonDivider()

    // Formula Auditing group (frame 00:48)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Trace Precedents", icon = Icons.AutoMirrored.Outlined.TrendingUp, onClick = { onActionMessage("Precedents traced") })
        WsRibbonMiniRowBtn("Trace Dependents", icon = Icons.Outlined.AccountTree, onClick = { onActionMessage("Dependents traced") })
        WsRibbonMiniRowBtn("Remove Arrows", icon = Icons.Outlined.DeleteOutline, onClick = { onActionMessage("Arrows cleared") })
    }
    Spacer(Modifier.width(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Show Formulas", leadingText = "fx", active = showFormulas, onClick = onToggleShowFormulas)
        WsRibbonMiniRowBtn("Error Checking", icon = Icons.Outlined.BugReport, hasDropdown = true, onClick = { onActionMessage("No formula errors found") })
        WsRibbonMiniRowBtn("Evaluate Formula", icon = Icons.Outlined.Calculate, onClick = { onActionMessage("Evaluation complete") })
    }
}

@Composable
fun WsSheetsDataContent(
    hasFilter: Boolean,
    onSortColumn: (Boolean) -> Unit,
    onToggleFilter: () -> Unit,
    onActionMessage: (String) -> Unit
) {
    WsRibbonLargeBtn("Get Data\n(Text/CSV)", icon = Icons.Outlined.TableView, onClick = { onActionMessage("CSV import ready") })
    WsRibbonDivider()
    WsRibbonLargeBtn("Sort", icon = Icons.Outlined.SortByAlpha, onClick = { onSortColumn(true) })
    WsRibbonLargeBtn("Filter", icon = Icons.Outlined.FilterAlt, active = hasFilter, onClick = onToggleFilter)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Clear", icon = Icons.Outlined.CleaningServices, onClick = { onActionMessage("Filters cleared") })
        WsRibbonMiniRowBtn("Reapply", icon = Icons.Outlined.Refresh, onClick = { onActionMessage("Filters reapplied") })
        WsRibbonMiniRowBtn("Advanced", icon = Icons.Outlined.FilterAlt, onClick = { onActionMessage("Advanced filter opened") })
    }
    WsRibbonDivider()
    WsRibbonLargeBtn("Text to\nColumns", icon = Icons.Outlined.ViewColumn, onClick = { onActionMessage("Text to Columns wizard") })
    WsRibbonLargeBtn("Flash\nFill", icon = Icons.Outlined.AutoFixHigh, onClick = { onActionMessage("Flash Fill applied") })
    WsRibbonLargeBtn("Remove\nDuplicates", icon = Icons.Outlined.HorizontalSplit, onClick = { onActionMessage("No duplicate rows found") })
    WsRibbonLargeBtn("Data\nValidation", icon = Icons.AutoMirrored.Outlined.FactCheck, hasDropdown = true, onClick = { onActionMessage("Data validation rules") })
    WsRibbonDivider()
    WsRibbonLargeBtn("What-If\nAnalysis", icon = Icons.Outlined.Psychology, hasDropdown = true, onClick = { onActionMessage("Goal Seek / Data Table") })
    WsRibbonLargeBtn("Forecast\nSheet", icon = Icons.AutoMirrored.Outlined.TrendingUp, onClick = { onActionMessage("Forecast sheet created") })
    WsRibbonDivider()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Group", icon = Icons.Outlined.UnfoldLess, onClick = { onActionMessage("Rows grouped") })
        WsRibbonMiniRowBtn("Ungroup", icon = Icons.Outlined.UnfoldMore, onClick = { onActionMessage("Rows ungrouped") })
        WsRibbonMiniRowBtn("Subtotal", icon = Icons.Outlined.Description, onClick = { onActionMessage("Subtotal inserted") })
    }
    Spacer(Modifier.width(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WsRibbonMiniRowBtn("Show Detail", icon = Icons.Outlined.Visibility, onClick = { onActionMessage("Details shown") })
        WsRibbonMiniRowBtn("Hide Detail", icon = Icons.Outlined.DeleteOutline, onClick = { onActionMessage("Details hidden") })
        WsRibbonMiniRowBtn("Settings", icon = Icons.Outlined.Settings, onClick = { onActionMessage("Outline settings") })
    }
    WsRibbonDivider()
    WsRibbonLargeBtn("Data\nAnalysis", icon = Icons.Outlined.Analytics, onClick = { onActionMessage("Data Analysis toolpak") })
    WsRibbonLargeBtn("Solver", icon = Icons.Outlined.Functions, onClick = { onActionMessage("Solver ready") })
}
