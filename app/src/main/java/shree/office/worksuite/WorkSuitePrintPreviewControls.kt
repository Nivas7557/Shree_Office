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
import androidx.compose.material.icons.outlined.TableRows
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
    return if (landscape) "$hMm×$wMm" else "$wMm×$hMm"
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PrintSectionBox("Copies & Collation") {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onUpdateSettings(settings.copy(copies = (settings.copies - 1).coerceAtLeast(1))) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Outlined.Remove, "Fewer copies", tint = p.textPrimary, modifier = Modifier.size(16.dp))
                }
                Text(
                    "${settings.copies}×",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    textAlign = TextAlign.Center
                )
                IconButton(
                    onClick = { onUpdateSettings(settings.copy(copies = (settings.copies + 1).coerceAtMost(99))) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Outlined.Add, "More copies", tint = p.textPrimary, modifier = Modifier.size(16.dp))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(1, 2, 5, 10).forEach { q ->
                    PrintIconChip("${q}×", null, settings.copies == q, accent) {
                        onUpdateSettings(settings.copy(copies = q))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrintIconChip(
                    "Collated",
                    Icons.Outlined.ContentCopy,
                    settings.printOrder == PrintOrder.COLLATED,
                    accent,
                    Modifier.weight(1f)
                ) { onUpdateSettings(settings.copy(printOrder = PrintOrder.COLLATED)) }
                PrintIconChip(
                    "Uncollated",
                    Icons.Outlined.FilterNone,
                    settings.printOrder == PrintOrder.UNCOLLATED,
                    accent,
                    Modifier.weight(1f)
                ) { onUpdateSettings(settings.copy(printOrder = PrintOrder.UNCOLLATED)) }
            }
        }

        PrintSectionBox("Print Scope") {
            if (isSheet) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PrintIconChip("Sheet", Icons.Outlined.TableChart, settings.rangeMode == PrintRangeMode.SELECTED_SHEET, accent) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.SELECTED_SHEET))
                    }
                    PrintIconChip("Multi", Icons.Outlined.Layers, settings.rangeMode == PrintRangeMode.MULTIPLE_SHEETS, accent) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.MULTIPLE_SHEETS))
                    }
                    PrintIconChip("All", Icons.Outlined.Description, settings.rangeMode == PrintRangeMode.ENTIRE_WORKBOOK, accent) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.ENTIRE_WORKBOOK))
                    }
                }
                if (settings.rangeMode == PrintRangeMode.MULTIPLE_SHEETS && sheetNames.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PrintIconChip("All", Icons.Outlined.Layers, settings.rangeMode != PrintRangeMode.CUSTOM_RANGE, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.ALL_PAGES))
                    }
                    PrintIconChip("Range", Icons.Outlined.Tune, settings.rangeMode == PrintRangeMode.CUSTOM_RANGE, accent, Modifier.weight(1f)) {
                        onUpdateSettings(settings.copy(rangeMode = PrintRangeMode.CUSTOM_RANGE))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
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

        PrintSectionBox("Color, Duplex & N-Up") {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PrintIconChip("Color", Icons.Outlined.ColorLens, settings.isColor, accent, Modifier.weight(1f)) {
                    onUpdateSettings(settings.copy(isColor = true))
                }
                PrintIconChip("Gray", Icons.Outlined.Palette, !settings.isColor, accent, Modifier.weight(1f)) {
                    onUpdateSettings(settings.copy(isColor = false))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PrintDuplexMode.entries.forEach { d ->
                    val lbl = when (d) {
                        PrintDuplexMode.ONE_SIDED -> "One-Sided"
                        PrintDuplexMode.DUPLEX_LONG -> "Long Edge"
                        PrintDuplexMode.DUPLEX_SHORT -> "Short Edge"
                    }
                    PrintIconChip(lbl, Icons.Outlined.FlipToFront, settings.duplexMode == d, accent) {
                        onUpdateSettings(settings.copy(duplexMode = d))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(1, 2, 4, 6, 9).forEach { n ->
                    PrintIconChip("${n}-Up", Icons.AutoMirrored.Outlined.ViewQuilt, settings.pagesPerSheet == n, accent) {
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PrintSectionBox("Orientation") {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(false to "Portrait", true to "Landscape").forEach { (land, label) ->
                    val sel = settings.isLandscape == land
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (sel) accent.copy(alpha = 0.16f) else p.inputBg)
                            .border(if (sel) 1.2.dp else 0.7.dp, if (sel) accent else p.divider, RoundedCornerShape(9.dp))
                            .clickable { onUpdateSettings(settings.copy(isLandscape = land)) }
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = if (land) 22.dp else 15.dp, height = if (land) 15.dp else 22.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White)
                                .border(1.2.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(2.dp))
                        )
                        Text(
                            label,
                            fontSize = 10.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) accent else p.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        PrintSectionBox("Paper Size") {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                PrintPaperSize.entries.forEach { sz ->
                    val sel = settings.paperSize == sz
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) accent.copy(alpha = 0.15f) else p.inputBg)
                            .border(if (sel) 1.1.dp else 0.6.dp, if (sel) accent else p.divider, RoundedCornerShape(8.dp))
                            .clickable { onUpdateSettings(settings.copy(paperSize = sz)) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Description, null, tint = if (sel) accent else p.textSecondary, modifier = Modifier.size(14.dp))
                            Column {
                                Text(sz.label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) accent else p.textPrimary, maxLines = 1)
                                Text("${paperDimensionsLabel(sz, settings.isLandscape)} mm", fontSize = 9.sp, color = p.textSecondary, maxLines = 1)
                            }
                        }
                        if (sel) Icon(Icons.Outlined.Check, null, tint = accent, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        if (isSheet) {
            PrintSectionBox("Sheet Print Options") {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PrintIconChip("Gridlines", Icons.Outlined.GridOn, settings.showGridlines, accent, Modifier.weight(1f)) {
                            onUpdateSettings(settings.copy(showGridlines = !settings.showGridlines))
                        }
                        PrintIconChip("Row/Col", Icons.Outlined.TableRows, settings.showRowColHeadings, accent, Modifier.weight(1f)) {
                            onUpdateSettings(settings.copy(showRowColHeadings = !settings.showRowColHeadings))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PrintIconChip("Repeat Hdr", Icons.Outlined.ViewHeadline, settings.repeatHeaders, accent, Modifier.weight(1f)) {
                            onUpdateSettings(settings.copy(repeatHeaders = !settings.repeatHeaders))
                        }
                        PrintIconChip("Shrink Fit", Icons.Outlined.Compress, settings.shrinkToFit, accent, Modifier.weight(1f)) {
                            onUpdateSettings(settings.copy(shrinkToFit = !settings.shrinkToFit))
                        }
                    }
                    PrintIconChip("Page Breaks", Icons.AutoMirrored.Outlined.ViewQuilt, settings.pageBreakPreview, accent, Modifier.fillMaxWidth()) {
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PrintSectionBox("Margins & Diagram") {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PrintMarginPreset.entries.forEach { m ->
                    val sel = settings.marginPreset == m
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (sel) accent.copy(alpha = 0.16f) else p.inputBg)
                            .border(if (sel) 1.dp else 0.7.dp, if (sel) accent else p.divider, RoundedCornerShape(7.dp))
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
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val inset = when (m) {
                            PrintMarginPreset.NARROW -> 2.dp
                            PrintMarginPreset.NORMAL -> 3.5.dp
                            PrintMarginPreset.WIDE -> 5.5.dp
                            PrintMarginPreset.CUSTOM -> 3.dp
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 16.dp, height = 20.dp)
                                .background(Color.White, RoundedCornerShape(2.dp))
                                .border(0.8.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(2.dp))
                                .padding(inset)
                        ) {
                            Box(Modifier.fillMaxSize().background(accent.copy(alpha = 0.35f)))
                        }
                        Text(m.label.take(4), fontSize = 9.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) accent else p.textPrimary, maxLines = 1)
                    }
                }
            }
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
            MarginSliderRow("Bot", settings.marginBottomPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginBottomPt = it)) }
            MarginSliderRow("Left", settings.marginLeftPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginLeftPt = it)) }
            MarginSliderRow("Right", settings.marginRightPt, accent) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginRightPt = it)) }
        }

        PrintSectionBox("Page Scaling") {
            val icons = mapOf(
                PrintScalingMode.NO_SCALING to Icons.Outlined.AspectRatio,
                PrintScalingMode.FIT_SHEET to Icons.Outlined.ZoomOutMap,
                PrintScalingMode.FIT_COLUMNS to Icons.Outlined.ViewColumn,
                PrintScalingMode.FIT_ROWS to Icons.Outlined.ViewHeadline,
                PrintScalingMode.CUSTOM to Icons.Outlined.Tune
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PrintScalingMode.entries.forEach { sm ->
                    val lbl = when (sm) {
                        PrintScalingMode.NO_SCALING -> "No Scaling (100%)"
                        PrintScalingMode.FIT_SHEET -> "Fit Sheet on 1 Page"
                        PrintScalingMode.FIT_COLUMNS -> "Fit All Columns"
                        PrintScalingMode.FIT_ROWS -> "Fit All Rows"
                        PrintScalingMode.CUSTOM -> "Custom (${settings.customScalePct}%)"
                    }
                    PrintIconChip(lbl, icons[sm], settings.scalingMode == sm, accent, Modifier.fillMaxWidth()) {
                        onUpdateSettings(settings.copy(scalingMode = sm))
                    }
                }
            }
            if (settings.scalingMode == PrintScalingMode.CUSTOM) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${settings.customScalePct}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.width(36.dp))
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
            Text("Enable", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
            Switch(checked = settings.showHeaderFooter, onCheckedChange = { onUpdateSettings(settings.copy(showHeaderFooter = it)) })
        }
        if (settings.showHeaderFooter) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
            .clip(RoundedCornerShape(14.dp))
            .background(p.elevatedBg)
            .border(0.55.dp, p.divider, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = p.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else p.inputBg)
            .border(if (selected) 0.85.dp else 0.55.dp, if (selected) accent else p.divider, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) accent else p.textSecondary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            label,
            fontSize = 11.5.sp,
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
