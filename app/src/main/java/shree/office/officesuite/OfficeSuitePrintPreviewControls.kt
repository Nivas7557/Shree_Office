package shree.office.officesuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.engine.PrintEngine
import shree.office.engine.PrinterTargetOption
import shree.office.model.PrintDuplexMode
import shree.office.model.PrintMarginPreset
import shree.office.model.PrintOrder
import shree.office.model.PrintPaperSize
import shree.office.model.PrintRangeMode
import shree.office.model.PrintScalingMode
import shree.office.model.PrintSettings
import kotlin.math.roundToInt

fun paperDimensionsLabel(size: PrintPaperSize, landscape: Boolean): String {
    val wMm = (size.widthPt * 0.352778f).roundToInt()
    val hMm = (size.heightPt * 0.352778f).roundToInt()
    return if (landscape) "$hMm×$wMm" else "$wMm×$hMm"
}

// Compact single-pane Print Settings form modeled after desktop WPS Print Settings
@Composable
fun CompactPrintSettingsForm(
    settings: PrintSettings,
    isSheet: Boolean,
    sheetNames: List<String>,
    printerTargets: List<PrinterTargetOption>,
    selectedPrinter: PrinterTargetOption,
    fromPageTxt: String,
    toPageTxt: String,
    accent: Color,
    onSelectPrinter: (PrinterTargetOption) -> Unit,
    onOpenAdvancedPageSetup: (() -> Unit)? = null,
    onUpdateSettings: (PrintSettings) -> Unit,
    onFromPageChange: (String) -> Unit,
    onToPageChange: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var showManualMargins by remember { mutableStateOf(false) }
    var showHeaderFooterFields by remember { mutableStateOf(false) }
    var showMoreNUp by remember { mutableStateOf(false) }
    var showPrintTitlesMenu by remember { mutableStateOf(false) }
    var showPrintAreaMenu by remember { mutableStateOf(false) }
    var showPrinterMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // 1. Printer row
        PrintFormRow("Printer") {
            Box(modifier = Modifier.weight(1f)) {
                CompactDropdownPill(
                    text = selectedPrinter.label,
                    leadingIcon = if (selectedPrinter.isSavePdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Print,
                    leadingTint = if (selectedPrinter.isSavePdf) Color(0xFFDC2626) else accent,
                    onClick = { showPrinterMenu = true }
                )
                DropdownMenu(
                    expanded = showPrinterMenu,
                    onDismissRequest = { showPrinterMenu = false },
                    containerColor = p.elevatedBg
                ) {
                    printerTargets.forEach { target ->
                        WsMenuItem(
                            text = target.label,
                            onClick = { onSelectPrinter(target); showPrinterMenu = false },
                            leading = {
                                Icon(
                                    if (target.isSavePdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Print,
                                    null,
                                    tint = if (target.isSavePdf) Color(0xFFDC2626) else accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            selected = selectedPrinter.id == target.id,
                            subtitle = target.subtitle
                        )
                    }
                }
            }
            if (onOpenAdvancedPageSetup != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(p.inputBg)
                        .border(0.6.dp, p.divider, RoundedCornerShape(7.dp))
                        .clickable { onOpenAdvancedPageSetup() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Advanced setup", tint = p.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        // 2. Copies + Print Order row
        PrintFormRow("Copies") {
            CompactNumberSpinner(
                value = settings.copies,
                minVal = 1,
                maxVal = 99,
                accent = accent,
                modifier = Modifier.weight(1f)
            ) { onUpdateSettings(settings.copy(copies = it)) }
            Text("Order", fontSize = 10.5.sp, color = p.textSecondary, modifier = Modifier.padding(start = 6.dp))
            CompactInlineDropdown(
                label = if (settings.printOrder == PrintOrder.COLLATED) "Collated" else "Uncollated",
                options = listOf(PrintOrder.COLLATED to "Collated", PrintOrder.UNCOLLATED to "Uncollated"),
                selected = settings.printOrder,
                accent = accent,
                modifier = Modifier.width(102.dp)
            ) { onUpdateSettings(settings.copy(printOrder = it)) }
        }

        PrintFormDivider()

        // 3. Paper Info: Size + Portrait / Landscape
        PrintFormRow("Paper Info") {
            val sizeOptions = PrintPaperSize.entries.map {
                it to "${it.label} (${paperDimensionsLabel(it, settings.isLandscape)} mm)"
            }
            CompactInlineDropdown(
                label = settings.paperSize.label,
                options = sizeOptions,
                selected = settings.paperSize,
                accent = accent,
                modifier = Modifier.weight(1f)
            ) { onUpdateSettings(settings.copy(paperSize = it)) }
            CompactSegPill(
                label = "Portrait",
                icon = Icons.Outlined.StayCurrentPortrait,
                selected = !settings.isLandscape,
                accent = accent
            ) { onUpdateSettings(settings.copy(isLandscape = false)) }
            CompactSegPill(
                label = "Land.",
                icon = Icons.Outlined.StayCurrentLandscape,
                selected = settings.isLandscape,
                accent = accent
            ) { onUpdateSettings(settings.copy(isLandscape = true)) }
        }

        // 4. Print Mode (Duplex)
        PrintFormRow("Print Mode") {
            val duplexOptions = listOf(
                PrintDuplexMode.ONE_SIDED to "Print One Sided",
                PrintDuplexMode.DUPLEX_LONG to "Two-Sided (Long Edge)",
                PrintDuplexMode.DUPLEX_SHORT to "Two-Sided (Short Edge)"
            )
            CompactInlineDropdown(
                label = duplexOptions.first { it.first == settings.duplexMode }.second,
                options = duplexOptions,
                selected = settings.duplexMode,
                accent = accent,
                modifier = Modifier.fillMaxWidth()
            ) { onUpdateSettings(settings.copy(duplexMode = it)) }
        }

        PrintFormDivider()

        // 5. Print Range
        val scopeOptions = if (isSheet) {
            listOf(
                PrintRangeMode.SELECTED_SHEET to "Selected Worksheet",
                PrintRangeMode.MULTIPLE_SHEETS to "Selected Sheets",
                PrintRangeMode.ENTIRE_WORKBOOK to "Entire Workbook"
            )
        } else {
            listOf(
                PrintRangeMode.ALL_PAGES to "All Pages",
                PrintRangeMode.CUSTOM_RANGE to "Custom Page Range"
            )
        }
        PrintFormRow("Print Range") {
            CompactInlineDropdown(
                label = scopeOptions.firstOrNull { it.first == settings.rangeMode }?.second ?: scopeOptions.first().second,
                options = scopeOptions,
                selected = settings.rangeMode,
                accent = accent,
                modifier = Modifier.fillMaxWidth()
            ) { onUpdateSettings(settings.copy(rangeMode = it)) }
        }

        if (isSheet && settings.rangeMode == PrintRangeMode.MULTIPLE_SHEETS && sheetNames.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 78.dp, bottom = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                sheetNames.forEachIndexed { idx, sName ->
                    val picked = idx in settings.selectedSheetIndices
                    PrintIconChip(sName, if (picked) Icons.Outlined.CheckBox else null, picked, accent) {
                        val next = settings.selectedSheetIndices.toMutableSet()
                        if (picked && next.size > 1) next.remove(idx) else next.add(idx)
                        onUpdateSettings(settings.copy(selectedSheetIndices = next))
                    }
                }
            }
        }

        // 6. Page Range (From / to / To)
        PrintFormRow("Page Range") {
            CompactTextBox(
                value = fromPageTxt,
                placeholder = "Start",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f)
            ) { onFromPageChange(it.filter(Char::isDigit)) }
            Text("to", fontSize = 11.sp, color = p.textSecondary, modifier = Modifier.padding(horizontal = 6.dp))
            CompactTextBox(
                value = toPageTxt,
                placeholder = "End",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f)
            ) { onToPageChange(it.filter(Char::isDigit)) }
        }

        // 7. Print Color (Black And White | Colorful)
        PrintFormRow("Print Color") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (!settings.isColor) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .border(0.6.dp, if (!settings.isColor) accent else p.divider, RoundedCornerShape(7.dp))
                        .clickable { onUpdateSettings(settings.copy(isColor = false)) }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(Modifier.size(11.dp).clip(CircleShape).border(1.4.dp, if (!settings.isColor) accent else p.textMuted, CircleShape))
                    Text("B & W", fontSize = 11.sp, fontWeight = if (!settings.isColor) FontWeight.Bold else FontWeight.Medium, color = if (!settings.isColor) accent else p.textPrimary)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (settings.isColor) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .border(0.6.dp, if (settings.isColor) accent else p.divider, RoundedCornerShape(7.dp))
                        .clickable { onUpdateSettings(settings.copy(isColor = true)) }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Canvas(Modifier.size(12.dp)) {
                        drawCircle(Color(0xFFEF4444), size.width * 0.3f, Offset(size.width * 0.5f, size.height * 0.34f))
                        drawCircle(Color(0xFF10B981), size.width * 0.3f, Offset(size.width * 0.32f, size.height * 0.66f))
                        drawCircle(Color(0xFF3B82F6), size.width * 0.3f, Offset(size.width * 0.68f, size.height * 0.66f))
                    }
                    Text("Color", fontSize = 11.sp, fontWeight = if (settings.isColor) FontWeight.Bold else FontWeight.Medium, color = if (settings.isColor) accent else p.textPrimary)
                }
            }
        }

        // 8. Pages Per Sheet visual icon grid tiles (1, 2, 4, 6, More)
        PrintFormRow("Pages/Sheet", alignTop = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(1 to "1 Pg", 2 to "2 Pgs", 4 to "4 Pgs", 6 to "6 Pgs").forEach { (count, label) ->
                    val sel = settings.pagesPerSheet == count
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (sel) accent.copy(alpha = 0.14f) else p.inputBg)
                            .border(if (sel) 1.dp else 0.55.dp, if (sel) accent else p.divider, RoundedCornerShape(7.dp))
                            .clickable { onUpdateSettings(settings.copy(pagesPerSheet = count)) }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        MiniSheetGridIcon(count, if (sel) accent else p.textSecondary)
                        Text(label, fontSize = 9.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) accent else p.textPrimary, maxLines = 1)
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    val isMore = settings.pagesPerSheet > 6
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (isMore) accent.copy(alpha = 0.14f) else p.inputBg)
                            .border(if (isMore) 1.dp else 0.55.dp, if (isMore) accent else p.divider, RoundedCornerShape(7.dp))
                            .clickable { showMoreNUp = true }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Outlined.MoreHoriz, "More pages per sheet", tint = if (isMore) accent else p.textSecondary, modifier = Modifier.size(16.dp))
                        Text(if (isMore) "${settings.pagesPerSheet} Pgs" else "More", fontSize = 9.sp, fontWeight = if (isMore) FontWeight.Bold else FontWeight.Medium, color = if (isMore) accent else p.textPrimary, maxLines = 1)
                    }
                    DropdownMenu(expanded = showMoreNUp, onDismissRequest = { showMoreNUp = false }, containerColor = p.elevatedBg) {
                        listOf(9, 12, 16).forEach { n ->
                            WsMenuItem("$n Pages per sheet", { onUpdateSettings(settings.copy(pagesPerSheet = n)); showMoreNUp = false }, selected = settings.pagesPerSheet == n)
                        }
                    }
                }
            }
        }

        PrintFormDivider()

        // 9. Print Zoom (Scaling mode + % dropdown)
        PrintFormRow("Print Zoom") {
            val scaleOptions = listOf(
                PrintScalingMode.NO_SCALING to "No Scaling",
                PrintScalingMode.FIT_SHEET to "Fit to 1 Page",
                PrintScalingMode.FIT_COLUMNS to "Fit Columns",
                PrintScalingMode.FIT_ROWS to "Fit Rows",
                PrintScalingMode.CUSTOM to "Custom"
            )
            CompactInlineDropdown(
                label = scaleOptions.first { it.first == settings.scalingMode }.second,
                options = scaleOptions,
                selected = settings.scalingMode,
                accent = accent,
                modifier = Modifier.weight(1f)
            ) { onUpdateSettings(settings.copy(scalingMode = it)) }

            val pctOptions = listOf(50, 65, 75, 85, 90, 100, 110, 125, 150).map { it to "$it%" }
            CompactInlineDropdown(
                label = "${settings.customScalePct}%",
                options = pctOptions,
                selected = settings.customScalePct,
                accent = accent,
                modifier = Modifier.width(74.dp)
            ) { pct -> onUpdateSettings(settings.copy(scalingMode = PrintScalingMode.CUSTOM, customScalePct = pct)) }
        }

        // 10. Page Margins + expandable Manual Adjustment
        PrintFormRow("Margins") {
            CompactInlineDropdown(
                label = settings.marginPreset.label,
                options = PrintMarginPreset.entries.map { it to it.label },
                selected = settings.marginPreset,
                accent = accent,
                modifier = Modifier.weight(1f)
            ) { m ->
                onUpdateSettings(
                    if (m == PrintMarginPreset.CUSTOM) {
                        showManualMargins = true
                        settings.copy(marginPreset = m)
                    } else {
                        settings.copy(
                            marginPreset = m,
                            marginTopPt = m.topPt,
                            marginBottomPt = m.bottomPt,
                            marginLeftPt = m.leftPt,
                            marginRightPt = m.rightPt
                        )
                    }
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (showManualMargins) accent.copy(alpha = 0.14f) else p.inputBg)
                    .border(0.6.dp, if (showManualMargins) accent else p.divider, RoundedCornerShape(7.dp))
                    .clickable { showManualMargins = !showManualMargins }
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Outlined.Tune, null, tint = if (showManualMargins) accent else p.textSecondary, modifier = Modifier.size(13.dp))
                Text("Manual Adjust", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = if (showManualMargins) accent else p.textPrimary, maxLines = 1)
            }
        }

        AnimatedVisibility(visible = showManualMargins) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 78.dp, top = 2.dp, bottom = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.inputBg)
                    .border(0.55.dp, p.divider, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { MarginSliderRow("Top", settings.marginTopPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginTopPt = it)) } }
                    Box(Modifier.weight(1f)) { MarginSliderRow("Bottom", settings.marginBottomPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginBottomPt = it)) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { MarginSliderRow("Left", settings.marginLeftPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginLeftPt = it)) } }
                    Box(Modifier.weight(1f)) { MarginSliderRow("Right", settings.marginRightPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginRightPt = it)) } }
                }
            }
        }

        if (isSheet) {
            PrintFormDivider()

            // 11. View row (Normal View | Page Break Preview | Gridlines checkbox)
            PrintFormRow("View") {
                CompactSegPill("Normal", null, !settings.pageBreakPreview, accent) {
                    onUpdateSettings(settings.copy(pageBreakPreview = false))
                }
                CompactSegPill("Page Break", null, settings.pageBreakPreview, accent) {
                    onUpdateSettings(settings.copy(pageBreakPreview = true))
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onUpdateSettings(settings.copy(showGridlines = !settings.showGridlines)) }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        if (settings.showGridlines) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        contentDescription = "Gridlines",
                        tint = if (settings.showGridlines) accent else p.textMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Text("Grid", fontSize = 10.sp, color = p.textPrimary, maxLines = 1)
                }
            }

            // 12. Page row (Header Footer | Print Titles ▾ | Print Area ▾)
            PrintFormRow("Page") {
                CompactSegPill("Header Footer", null, showHeaderFooterFields, accent) {
                    showHeaderFooterFields = !showHeaderFooterFields
                }
                Box {
                    CompactDropdownPill("Titles", null, p.textSecondary) { showPrintTitlesMenu = true }
                    DropdownMenu(expanded = showPrintTitlesMenu, onDismissRequest = { showPrintTitlesMenu = false }, containerColor = p.elevatedBg) {
                        WsMenuItem("Repeat Header Row", {
                            onUpdateSettings(settings.copy(repeatHeaders = !settings.repeatHeaders))
                            showPrintTitlesMenu = false
                        }, selected = settings.repeatHeaders)
                        WsMenuItem("Show Row/Col Headings", {
                            onUpdateSettings(settings.copy(showRowColHeadings = !settings.showRowColHeadings))
                            showPrintTitlesMenu = false
                        }, selected = settings.showRowColHeadings)
                    }
                }
                Box {
                    CompactDropdownPill("Area", null, p.textSecondary) { showPrintAreaMenu = true }
                    DropdownMenu(expanded = showPrintAreaMenu, onDismissRequest = { showPrintAreaMenu = false }, containerColor = p.elevatedBg) {
                        WsMenuItem("Selected Worksheet", {
                            onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.SELECTED_SHEET))
                            showPrintAreaMenu = false
                        }, selected = settings.rangeMode == PrintRangeMode.SELECTED_SHEET)
                        WsMenuItem("Entire Workbook", {
                            onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.ENTIRE_WORKBOOK))
                            showPrintAreaMenu = false
                        }, selected = settings.rangeMode == PrintRangeMode.ENTIRE_WORKBOOK)
                        WsMenuItem("Shrink to Fit", {
                            onUpdateSettings(settings.copy(shrinkToFit = !settings.shrinkToFit))
                            showPrintAreaMenu = false
                        }, selected = settings.shrinkToFit)
                    }
                }
            }
        } else {
            PrintFormDivider()
            PrintFormRow("Page") {
                CompactSegPill("Header Footer", null, showHeaderFooterFields, accent) {
                    showHeaderFooterFields = !showHeaderFooterFields
                }
                CompactSegPill("Show H/F", null, settings.showHeaderFooter, accent) {
                    onUpdateSettings(settings.copy(showHeaderFooter = !settings.showHeaderFooter))
                }
            }
        }

        AnimatedVisibility(visible = showHeaderFooterFields) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 78.dp, top = 2.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CompactTextBox(settings.headerText, "Header text...", KeyboardType.Text, Modifier.fillMaxWidth()) {
                    onUpdateSettings(settings.copy(showHeaderFooter = true, headerText = it))
                }
                CompactTextBox(settings.footerText, "Footer text...", KeyboardType.Text, Modifier.fillMaxWidth()) {
                    onUpdateSettings(settings.copy(showHeaderFooter = true, footerText = it))
                }
            }
        }
    }
}

@Composable
private fun PrintFormRow(
    label: String,
    alignTop: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = if (alignTop) Alignment.Top else Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = p.textSecondary,
            maxLines = 1,
            modifier = Modifier
                .width(72.dp)
                .padding(top = if (alignTop) 6.dp else 0.dp)
        )
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            content = content
        )
    }
}

@Composable
private fun PrintFormDivider() {
    HorizontalDivider(
        color = LocalWsPalette.current.divider,
        thickness = 0.55.dp,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun CompactDropdownPill(
    text: String,
    leadingIcon: ImageVector?,
    leadingTint: Color,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(p.inputBg)
            .border(0.6.dp, p.divider, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, null, tint = leadingTint, modifier = Modifier.size(14.dp))
        }
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Outlined.KeyboardArrowDown, null, tint = p.textSecondary, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun <T> CompactInlineDropdown(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    accent: Color,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit
) {
    val p = LocalWsPalette.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(p.inputBg)
                .border(0.6.dp, if (expanded) accent else p.divider, RoundedCornerShape(7.dp))
                .clickable { expanded = true }
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.Outlined.KeyboardArrowDown, null, tint = if (expanded) accent else p.textSecondary, modifier = Modifier.size(14.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = p.elevatedBg) {
            options.forEach { (value, text) ->
                val isSel = value == selected
                DropdownMenuItem(
                    text = {
                        Text(text, fontSize = 11.5.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal, color = if (isSel) accent else p.textPrimary)
                    },
                    trailingIcon = if (isSel) {
                        { Icon(Icons.Outlined.Check, null, tint = accent, modifier = Modifier.size(14.dp)) }
                    } else null,
                    onClick = { onSelect(value); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun CompactNumberSpinner(
    value: Int,
    minVal: Int,
    maxVal: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(p.inputBg)
            .border(0.6.dp, p.divider, RoundedCornerShape(7.dp))
            .padding(start = 9.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                val clean = raw.filter(Char::isDigit).take(3)
                text = clean
                clean.toIntOrNull()?.let { onChange(it.coerceIn(minVal, maxVal)) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary),
            cursorBrush = SolidColor(accent),
            modifier = Modifier.weight(1f)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.KeyboardArrowUp,
                contentDescription = "Increase",
                tint = p.textSecondary,
                modifier = Modifier.size(15.dp).clickable { onChange((value + 1).coerceAtMost(maxVal)) }
            )
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Decrease",
                tint = p.textSecondary,
                modifier = Modifier.size(15.dp).clickable { onChange((value - 1).coerceAtLeast(minVal)) }
            )
        }
    }
}

@Composable
private fun CompactTextBox(
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    val p = LocalWsPalette.current
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(p.inputBg)
            .border(0.6.dp, p.divider, RoundedCornerShape(7.dp))
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(placeholder, fontSize = 10.5.sp, color = p.textMuted)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(fontSize = 11.sp, color = p.textPrimary),
            cursorBrush = SolidColor(p.themeAccent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CompactSegPill(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else p.inputBg)
            .border(if (selected) 0.9.dp else 0.6.dp, if (selected) accent else p.divider, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) accent else p.textSecondary, modifier = Modifier.size(13.dp))
        }
        Text(
            label,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else p.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniSheetGridIcon(count: Int, color: Color) {
    Canvas(Modifier.size(18.dp, 15.dp)) {
        val stroke = Stroke(width = 1.4f)
        drawRoundRect(color = color, cornerRadius = CornerRadius(2f, 2f), style = stroke)
        when (count) {
            2 -> drawLine(color, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.2f)
            4 -> {
                drawLine(color, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), strokeWidth = 1.2f)
                drawLine(color, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.2f)
            }
            6 -> {
                drawLine(color, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), strokeWidth = 1.1f)
                drawLine(color, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), strokeWidth = 1.1f)
                drawLine(color, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.1f)
            }
        }
    }
}

@Composable
fun PrintIconChip(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else p.inputBg)
            .border(if (selected) 0.85.dp else 0.55.dp, if (selected) accent else p.divider, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) accent else p.textSecondary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            label,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else p.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MarginSliderRow(label: String, valuePt: Float, accent: Color, onChange: (Float) -> Unit) {
    val p = LocalWsPalette.current
    val inches = valuePt / 72f
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 9.5.sp, color = p.textSecondary)
            Text("${"%.2f".format(inches)}″", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
        }
        Slider(
            value = valuePt.coerceIn(10f, 96f),
            onValueChange = { onChange(it.roundToInt().toFloat()) },
            valueRange = 10f..96f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.fillMaxWidth().height(24.dp)
        )
    }
}
