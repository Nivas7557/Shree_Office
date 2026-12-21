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
import androidx.compose.material.icons.automirrored.outlined.ViewQuilt
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material.icons.outlined.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
    return if (landscape) "$hMm×$wMm mm" else "$wMm×$hMm mm"
}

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
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        PrintSectionBox("Copies & Collation") {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(1, 2, 5, 10).forEach { q ->
                        PrintIconChip("${q}×", null, settings.copies == q, accent) {
                            onUpdateSettings(settings.copy(copies = q))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onUpdateSettings(settings.copy(copies = (settings.copies - 1).coerceAtLeast(1))) }) {
                        Icon(Icons.Outlined.Remove, "Fewer", tint = p.textPrimary, modifier = Modifier.size(18.dp))
                    }
                    Text("${settings.copies}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                    IconButton(onClick = { onUpdateSettings(settings.copy(copies = (settings.copies + 1).coerceAtMost(99))) }) {
                        Icon(Icons.Outlined.Add, "More", tint = p.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PrintIconChip("Collated", Icons.Outlined.ContentCopy, settings.printOrder == PrintOrder.COLLATED, accent, Modifier.weight(1f)) {
                    onUpdateSettings(settings.copy(printOrder = PrintOrder.COLLATED))
                }
                PrintIconChip("Uncollated", Icons.Outlined.FilterNone, settings.printOrder == PrintOrder.UNCOLLATED, accent, Modifier.weight(1f)) {
                    onUpdateSettings(settings.copy(printOrder = PrintOrder.UNCOLLATED))
                }
            }
        }

        PrintSectionBox("Print Scope") {
            if (isSheet) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    PrintIconChip("Active", Icons.Outlined.TableChart, settings.rangeMode == PrintRangeMode.SELECTED_SHEET, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.SELECTED_SHEET))
                    }
                    PrintIconChip("Multi", Icons.Outlined.Layers, settings.rangeMode == PrintRangeMode.MULTIPLE_SHEETS, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.MULTIPLE_SHEETS))
                    }
                    PrintIconChip("Workbook", Icons.Outlined.Description, settings.rangeMode == PrintRangeMode.ENTIRE_WORKBOOK, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.ENTIRE_WORKBOOK))
                    }
                }
                if (settings.rangeMode == PrintRangeMode.MULTIPLE_SHEETS && sheetNames.isNotEmpty()) {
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
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrintIconChip("All Pages", Icons.Outlined.Layers, settings.rangeMode != PrintRangeMode.CUSTOM_RANGE, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.ALL_PAGES))
                    }
                    PrintIconChip("Range", Icons.Outlined.Tune, settings.rangeMode == PrintRangeMode.CUSTOM_RANGE, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.CUSTOM_RANGE))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = fromPageTxt,
                    onValueChange = { onFromPageChange(it.filter(Char::isDigit)) },
                    label = { Text("From", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = toPageTxt,
                    onValueChange = { onToPageChange(it.filter(Char::isDigit)) },
                    label = { Text("To (All)", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        PrintSectionBox("Color, Duplex & Pages / Sheet") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PrintIconChip("Color", Icons.Outlined.ColorLens, settings.isColor, accent, Modifier.weight(1f)) {
                    onUpdateSettings(settings.copy(isColor = true))
                }
                PrintIconChip("Grayscale", Icons.Outlined.Palette, !settings.isColor, accent, Modifier.weight(1f)) {
                    onUpdateSettings(settings.copy(isColor = false))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PrintDuplexMode.entries.forEach { d ->
                    val lbl = when (d) {
                        PrintDuplexMode.ONE_SIDED -> "1-Side"
                        PrintDuplexMode.DUPLEX_LONG -> "Long Edge"
                        PrintDuplexMode.DUPLEX_SHORT -> "Short Edge"
                    }
                    PrintIconChip(lbl, Icons.Outlined.FlipToFront, settings.duplexMode == d, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(duplexMode = d))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(1, 2, 4, 6, 9).forEach { n ->
                    PrintIconChip("${n}-Up", Icons.AutoMirrored.Outlined.ViewQuilt, settings.pagesPerSheet == n, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(pagesPerSheet = n))
                    }
                }
            }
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
    val p = LocalWsPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        PrintSectionBox("Orientation") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "Portrait", true to "Landscape").forEach { (land, label) ->
                    val sel = settings.isLandscape == land
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) accent.copy(alpha = 0.16f) else p.inputBg)
                            .border(if (sel) 1.2.dp else 0.7.dp, if (sel) accent else p.divider, RoundedCornerShape(10.dp))
                            .clickable { onUpdateSettings(settings.copy(isLandscape = land)) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = if (land) 24.dp else 16.dp, height = if (land) 16.dp else 24.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White)
                                .border(1.2.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(label, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) accent else p.textPrimary)
                    }
                }
            }
        }

        PrintSectionBox("Paper Size") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PrintPaperSize.entries.chunked(2).forEach { rowSizes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowSizes.forEach { sz ->
                            val sel = settings.paperSize == sz
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) accent.copy(alpha = 0.15f) else p.inputBg)
                                    .border(if (sel) 1.1.dp else 0.6.dp, if (sel) accent else p.divider, RoundedCornerShape(9.dp))
                                    .clickable { onUpdateSettings(settings.copy(paperSize = sz)) }
                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(Icons.Outlined.Description, null, tint = if (sel) accent else p.textSecondary, modifier = Modifier.size(15.dp))
                                    Column {
                                        Text(sz.label, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) accent else p.textPrimary)
                                        Text(paperDimensionsLabel(sz, settings.isLandscape), fontSize = 9.5.sp, color = p.textSecondary)
                                    }
                                }
                                if (sel) Icon(Icons.Outlined.Check, null, tint = accent, modifier = Modifier.size(14.dp))
                            }
                        }
                        if (rowSizes.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (isSheet) {
            PrintSectionBox("Sheet Print Options") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrintIconChip("Gridlines", Icons.Outlined.GridOn, settings.showGridlines, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(showGridlines = !settings.showGridlines))
                    }
                    PrintIconChip("Headers", Icons.Outlined.ViewHeadline, settings.repeatHeaders, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(repeatHeaders = !settings.repeatHeaders))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrintIconChip("Shrink Fit", Icons.Outlined.Compress, settings.shrinkToFit, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(shrinkToFit = !settings.shrinkToFit))
                    }
                    PrintIconChip("Page Breaks", Icons.AutoMirrored.Outlined.ViewQuilt, settings.pageBreakPreview, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(pageBreakPreview = !settings.pageBreakPreview))
                    }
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
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        PrintSectionBox("Margins Presets & Custom Diagram") {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PrintMarginPreset.entries.forEach { m ->
                    val sel = settings.marginPreset == m
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) accent.copy(alpha = 0.16f) else p.inputBg)
                            .border(if (sel) 1.dp else 0.7.dp, if (sel) accent else p.divider, RoundedCornerShape(8.dp))
                            .clickable {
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
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val inset = when (m) {
                            PrintMarginPreset.NARROW -> 2.dp
                            PrintMarginPreset.NORMAL -> 4.dp
                            PrintMarginPreset.WIDE -> 6.dp
                            PrintMarginPreset.CUSTOM -> 3.dp
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 18.dp, height = 22.dp)
                                .background(Color.White, RoundedCornerShape(2.dp))
                                .border(0.8.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(2.dp))
                                .padding(inset)
                        ) {
                            Box(Modifier.fillMaxSize().background(accent.copy(alpha = 0.35f)))
                        }
                        Text(m.label, fontSize = 10.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) accent else p.textPrimary)
                    }
                }
            }
            // Live miniature margin preview diagram
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (p.isDark) Color(0xFF0E121B) else Color(0xFFE7ECF3)),
                contentAlignment = Alignment.Center
            ) {
                val boxW = if (settings.isLandscape) 104.dp else 66.dp
                val boxH = if (settings.isLandscape) 58.dp else 62.dp
                Box(
                    modifier = Modifier
                        .size(boxW, boxH)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White)
                        .border(1.dp, p.strongDivider, RoundedCornerShape(3.dp))
                        .padding(
                            start = (settings.marginLeftPt / 6f).coerceIn(3f, 16f).dp,
                            end = (settings.marginRightPt / 6f).coerceIn(3f, 16f).dp,
                            top = (settings.marginTopPt / 6f).coerceIn(3f, 16f).dp,
                            bottom = (settings.marginBottomPt / 6f).coerceIn(3f, 16f).dp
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

        PrintSectionBox("Page Scaling") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val icons = mapOf(
                    PrintScalingMode.NO_SCALING to Icons.Outlined.AspectRatio,
                    PrintScalingMode.FIT_SHEET to Icons.Outlined.ZoomOutMap,
                    PrintScalingMode.FIT_COLUMNS to Icons.Outlined.ViewColumn,
                    PrintScalingMode.FIT_ROWS to Icons.Outlined.ViewHeadline,
                    PrintScalingMode.CUSTOM to Icons.Outlined.Tune
                )
                PrintScalingMode.entries.forEach { sm ->
                    val lbl = when (sm) {
                        PrintScalingMode.NO_SCALING -> "100%"
                        PrintScalingMode.FIT_SHEET -> "Fit Sheet"
                        PrintScalingMode.FIT_COLUMNS -> "Fit Cols"
                        PrintScalingMode.FIT_ROWS -> "Fit Rows"
                        PrintScalingMode.CUSTOM -> "${settings.customScalePct}%"
                    }
                    PrintIconChip(lbl, icons[sm], settings.scalingMode == sm, accent) {
                        onUpdateSettings(settings.copy(scalingMode = sm))
                    }
                }
            }
            if (settings.scalingMode == PrintScalingMode.CUSTOM) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${settings.customScalePct}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.width(42.dp))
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
    val p = LocalWsPalette.current
    PrintSectionBox("Header & Footer") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.ViewHeadline, null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
                Text("Show Header & Footer", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
            }
            Switch(checked = settings.showHeaderFooter, onCheckedChange = { onUpdateSettings(settings.copy(showHeaderFooter = it)) })
        }
        if (settings.showHeaderFooter) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Confidential", "Draft Copy", "Official Record").forEach { stamp ->
                    PrintIconChip("+ $stamp", null, false, accent) {
                        val next = if (settings.headerText.isBlank()) stamp else "${settings.headerText} • $stamp"
                        onUpdateSettings(settings.copy(headerText = next))
                    }
                }
            }
            OutlinedTextField(
                value = settings.headerText,
                onValueChange = { onUpdateSettings(settings.copy(headerText = it)) },
                label = { Text("Header") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = settings.footerText,
                onValueChange = { onUpdateSettings(settings.copy(footerText = it)) },
                label = { Text("Footer") },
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
            .background(p.ribbonBrush)
            .border(0.7.dp, p.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(title, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
        content()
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
            .background(if (selected) accent.copy(alpha = 0.17f) else p.inputBg)
            .border(if (selected) 1.dp else 0.7.dp, if (selected) accent else p.divider, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 6.dp),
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
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 10.5.sp, color = p.textSecondary, modifier = Modifier.width(42.dp))
        Slider(
            value = valuePt.coerceIn(10f, 96f),
            onValueChange = { onChange(it.roundToInt().toFloat()) },
            valueRange = 10f..96f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.weight(1f)
        )
        Text("${"%.2f".format(inches)}″", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
    }
}
