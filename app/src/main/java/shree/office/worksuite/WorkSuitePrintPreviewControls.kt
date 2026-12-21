package shree.office.worksuite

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

// Interactive Print Studio tab featuring dropdowns, inline switches, and stepper controls
@Composable
fun PrintTabContent(
    settings: PrintSettings,
    isSheet: Boolean,
    sheetNames: List<String>,
    fromPageTxt: String,
    toPageTxt: String,
    accent: Color,
    onUpdateSettings: (PrintSettings) -> Unit,
    onFromPageChange: (String) -> Unit,
    onToPageChange: (String) -> Unit
) {
    val p = LocalWsPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrintSectionBox("Copies & Order") {
            // Sleek inline Copies stepper
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Copies", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.inputBg)
                        .border(0.6.dp, p.divider, RoundedCornerShape(10.dp))
                ) {
                    IconButton(
                        onClick = { onUpdateSettings(settings.copy(copies = (settings.copies - 1).coerceAtLeast(1))) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Outlined.Remove, "Fewer copies", tint = p.textPrimary, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        "${settings.copies}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(24.dp)
                    )
                    IconButton(
                        onClick = { onUpdateSettings(settings.copy(copies = (settings.copies + 1).coerceAtMost(99))) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Outlined.Add, "More copies", tint = p.textPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
            PrintSwitchRow(
                label = "Collated",
                subtitle = if (settings.printOrder == PrintOrder.COLLATED) "1,2,3 • 1,2,3" else "1,1 • 2,2 • 3,3",
                checked = settings.printOrder == PrintOrder.COLLATED,
                accent = accent
            ) { on ->
                onUpdateSettings(settings.copy(printOrder = if (on) PrintOrder.COLLATED else PrintOrder.UNCOLLATED))
            }
        }

        PrintSectionBox("Print Scope") {
            val scopeOptions = if (isSheet) {
                listOf(
                    PrintRangeMode.SELECTED_SHEET to "Active Sheet",
                    PrintRangeMode.MULTIPLE_SHEETS to "Selected Sheets",
                    PrintRangeMode.ENTIRE_WORKBOOK to "Entire Workbook"
                )
            } else {
                listOf(
                    PrintRangeMode.ALL_PAGES to "All Pages",
                    PrintRangeMode.CUSTOM_RANGE to "Custom Range"
                )
            }
            val currentScopeLabel = scopeOptions.firstOrNull { it.first == settings.rangeMode }?.second
                ?: scopeOptions.first().second
            PrintDropdownRow(
                label = "Range",
                valueLabel = currentScopeLabel,
                options = scopeOptions,
                selected = settings.rangeMode,
                accent = accent
            ) { mode ->
                onUpdateSettings(settings.copy(rangeMode = mode))
            }

            if (isSheet && settings.rangeMode == PrintRangeMode.MULTIPLE_SHEETS && sheetNames.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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

            if (!isSheet || settings.rangeMode == PrintRangeMode.CUSTOM_RANGE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fromPageTxt,
                        onValueChange = { onFromPageChange(it.filter(Char::isDigit)) },
                        label = { Text("From", fontSize = 10.sp, maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = toPageTxt,
                        onValueChange = { onToPageChange(it.filter(Char::isDigit)) },
                        label = { Text("To", fontSize = 10.sp, maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        PrintSectionBox("Output Options") {
            PrintDropdownRow(
                label = "Color",
                valueLabel = if (settings.isColor) "Color" else "Grayscale",
                options = listOf(true to "Color", false to "Grayscale"),
                selected = settings.isColor,
                accent = accent
            ) { onUpdateSettings(settings.copy(isColor = it)) }

            val duplexOptions = listOf(
                PrintDuplexMode.ONE_SIDED to "One-Sided",
                PrintDuplexMode.DUPLEX_LONG to "Two-Sided (Long)",
                PrintDuplexMode.DUPLEX_SHORT to "Two-Sided (Short)"
            )
            PrintDropdownRow(
                label = "Sides",
                valueLabel = duplexOptions.first { it.first == settings.duplexMode }.second,
                options = duplexOptions,
                selected = settings.duplexMode,
                accent = accent
            ) { onUpdateSettings(settings.copy(duplexMode = it)) }

            val nUpOptions = listOf(1, 2, 4, 6, 9).map { it to "$it per sheet" }
            PrintDropdownRow(
                label = "Pages/Sheet",
                valueLabel = "${settings.pagesPerSheet} per sheet",
                options = nUpOptions,
                selected = settings.pagesPerSheet,
                accent = accent
            ) { onUpdateSettings(settings.copy(pagesPerSheet = it)) }
        }
    }
}

@Composable
fun PageSetupTabContent(
    settings: PrintSettings,
    isSheet: Boolean,
    accent: Color,
    onUpdateSettings: (PrintSettings) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrintSectionBox("Page Layout") {
            PrintDropdownRow(
                label = "Orientation",
                valueLabel = if (settings.isLandscape) "Landscape" else "Portrait",
                options = listOf(false to "Portrait", true to "Landscape"),
                selected = settings.isLandscape,
                accent = accent
            ) { onUpdateSettings(settings.copy(isLandscape = it)) }

            val sizeOptions = PrintPaperSize.entries.map {
                it to "${it.label} (${paperDimensionsLabel(it, settings.isLandscape)} mm)"
            }
            PrintDropdownRow(
                label = "Paper Size",
                valueLabel = "${settings.paperSize.label} (${paperDimensionsLabel(settings.paperSize, settings.isLandscape)})",
                options = sizeOptions,
                selected = settings.paperSize,
                accent = accent
            ) { onUpdateSettings(settings.copy(paperSize = it)) }
        }

        if (isSheet) {
            PrintSectionBox("Sheet Print Options") {
                PrintSwitchRow("Gridlines", null, settings.showGridlines, accent) {
                    onUpdateSettings(settings.copy(showGridlines = it))
                }
                HorizontalDivider(color = LocalWsPalette.current.divider, thickness = 0.5.dp)
                PrintSwitchRow("Row & Column Headings", null, settings.showRowColHeadings, accent) {
                    onUpdateSettings(settings.copy(showRowColHeadings = it))
                }
                HorizontalDivider(color = LocalWsPalette.current.divider, thickness = 0.5.dp)
                PrintSwitchRow("Repeat Header Row", null, settings.repeatHeaders, accent) {
                    onUpdateSettings(settings.copy(repeatHeaders = it))
                }
                HorizontalDivider(color = LocalWsPalette.current.divider, thickness = 0.5.dp)
                PrintSwitchRow("Shrink to Fit", null, settings.shrinkToFit, accent) {
                    onUpdateSettings(settings.copy(shrinkToFit = it))
                }
                HorizontalDivider(color = LocalWsPalette.current.divider, thickness = 0.5.dp)
                PrintSwitchRow("Show Page Breaks", null, settings.pageBreakPreview, accent) {
                    onUpdateSettings(settings.copy(pageBreakPreview = it))
                }
            }
        }
    }
}

@Composable
fun MarginsScaleTabContent(
    settings: PrintSettings,
    accent: Color,
    onUpdateSettings: (PrintSettings) -> Unit
) {
    val p = LocalWsPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrintSectionBox("Margins") {
            PrintDropdownRow(
                label = "Preset",
                valueLabel = settings.marginPreset.label,
                options = PrintMarginPreset.entries.map { it to it.label },
                selected = settings.marginPreset,
                accent = accent
            ) { m ->
                onUpdateSettings(
                    if (m == PrintMarginPreset.CUSTOM) settings.copy(marginPreset = m)
                    else settings.copy(
                        marginPreset = m,
                        marginTopPt = m.topPt,
                        marginBottomPt = m.bottomPt,
                        marginLeftPt = m.leftPt,
                        marginRightPt = m.rightPt
                    )
                )
            }
            // Live miniature page margin diagram reacting smoothly to sliders
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (p.isDark) Color(0xFF0E121B) else Color(0xFFE7ECF3)),
                contentAlignment = Alignment.Center
            ) {
                val boxW = if (settings.isLandscape) 86.dp else 54.dp
                val boxH = if (settings.isLandscape) 48.dp else 54.dp
                Box(
                    modifier = Modifier
                        .size(boxW, boxH)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White)
                        .border(1.dp, p.strongDivider, RoundedCornerShape(3.dp))
                        .padding(
                            start = (settings.marginLeftPt / 6f).coerceIn(3f, 14f).dp,
                            end = (settings.marginRightPt / 6f).coerceIn(3f, 14f).dp,
                            top = (settings.marginTopPt / 6f).coerceIn(3f, 14f).dp,
                            bottom = (settings.marginBottomPt / 6f).coerceIn(3f, 14f).dp
                        )
                ) {
                    Box(Modifier.fillMaxSize().background(accent.copy(alpha = 0.14f)).border(0.8.dp, accent.copy(alpha = 0.7f)))
                }
            }
            MarginSliderRow("Top", settings.marginTopPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginTopPt = it)) }
            MarginSliderRow("Bottom", settings.marginBottomPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginBottomPt = it)) }
            MarginSliderRow("Left", settings.marginLeftPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginLeftPt = it)) }
            MarginSliderRow("Right", settings.marginRightPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginRightPt = it)) }
        }

        PrintSectionBox("Scaling") {
            val scaleOptions = listOf(
                PrintScalingMode.NO_SCALING to "No Scaling (100%)",
                PrintScalingMode.FIT_SHEET to "Fit Sheet on 1 Page",
                PrintScalingMode.FIT_COLUMNS to "Fit All Columns",
                PrintScalingMode.FIT_ROWS to "Fit All Rows",
                PrintScalingMode.CUSTOM to "Custom (${settings.customScalePct}%)"
            )
            PrintDropdownRow(
                label = "Mode",
                valueLabel = scaleOptions.first { it.first == settings.scalingMode }.second,
                options = scaleOptions,
                selected = settings.scalingMode,
                accent = accent
            ) { onUpdateSettings(settings.copy(scalingMode = it)) }

            if (settings.scalingMode == PrintScalingMode.CUSTOM) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${settings.customScalePct}%", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.width(38.dp))
                    Slider(
                        value = settings.customScalePct.toFloat(),
                        onValueChange = { onUpdateSettings(settings.copy(customScalePct = it.roundToInt())) },
                        valueRange = 45f..200f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun HeadersLayoutTabContent(
    settings: PrintSettings,
    accent: Color,
    onUpdateSettings: (PrintSettings) -> Unit
) {
    PrintSectionBox("Header & Footer") {
        PrintSwitchRow("Show Header & Footer", null, settings.showHeaderFooter, accent) {
            onUpdateSettings(settings.copy(showHeaderFooter = it))
        }
        if (settings.showHeaderFooter) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Confidential", "Draft Copy", "Official").forEach { stamp ->
                    PrintIconChip("+ $stamp", null, false, accent) {
                        val next = if (settings.headerText.isBlank()) stamp else "${settings.headerText} • $stamp"
                        onUpdateSettings(settings.copy(headerText = next))
                    }
                }
            }
            OutlinedTextField(
                value = settings.headerText,
                onValueChange = { onUpdateSettings(settings.copy(headerText = it)) },
                label = { Text("Header", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = settings.footerText,
                onValueChange = { onUpdateSettings(settings.copy(footerText = it)) },
                label = { Text("Footer", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PrintSectionBox(title: String, content: @Composable () -> Unit) {
    val p = LocalWsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.elevatedBg)
            .border(0.55.dp, p.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title.uppercase(),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = p.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        content()
    }
}

// Sleek compact dropdown selector replacing clipped horizontal chip rows
@Composable
private fun <T> PrintDropdownRow(
    label: String,
    valueLabel: String,
    options: List<Pair<T, String>>,
    selected: T,
    accent: Color,
    onSelect: (T) -> Unit
) {
    val p = LocalWsPalette.current
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = p.textSecondary)
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.inputBg)
                    .border(0.65.dp, if (expanded) accent else p.divider, RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = valueLabel,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Choose $label",
                    tint = if (expanded) accent else p.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = p.elevatedBg
            ) {
                options.forEach { (value, text) ->
                    val isSel = value == selected
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = text,
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSel) accent else p.textPrimary
                            )
                        },
                        trailingIcon = if (isSel) {
                            { Icon(Icons.Outlined.Check, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp)) }
                        } else null,
                        onClick = {
                            onSelect(value)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PrintSwitchRow(
    label: String,
    subtitle: String?,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, fontSize = 9.5.sp, color = p.textMuted, maxLines = 1)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent
            )
        )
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
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) accent else p.textSecondary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            label,
            fontSize = 11.sp,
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
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 10.sp, color = p.textSecondary)
            Text("${"%.2f".format(inches)}″", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
        }
        Slider(
            value = valuePt.coerceIn(10f, 96f),
            onValueChange = { onChange(it.roundToInt().toFloat()) },
            valueRange = 10f..96f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.fillMaxWidth().height(26.dp)
        )
    }
}
