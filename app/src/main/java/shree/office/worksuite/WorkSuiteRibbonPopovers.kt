package shree.office.worksuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlockType
import shree.office.model.PaperTheme
import kotlin.math.abs

@Composable
internal fun WsPopoverHeader(
    title: String,
    backLabel: String? = null,
    onBack: (() -> Unit)? = null
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (onBack != null) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, backLabel ?: "Back", tint = p.textPrimary, modifier = Modifier.size(14.dp))
                Text(backLabel ?: "Back", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
            }
        }
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = p.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun WsPopoverTile(
    label: String,
    selected: Boolean = false,
    accent: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: () -> Unit,
    graphic: @Composable () -> Unit
) {
    val p = LocalWsPalette.current
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else p.inputBg)
            .border(if (selected) 1.2.dp else 0.7.dp, if (selected) accent else p.divider, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.height(26.dp), contentAlignment = Alignment.Center) {
            graphic()
        }
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else p.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                fontSize = 9.sp,
                color = p.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun WsPastePopover(
    includePlainAndDuplicate: Boolean = false,
    accent: Color,
    onPick: (String) -> Unit
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(214.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Paste Options")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            WsPopoverTile("Paste All", accent = accent, modifier = Modifier.weight(1f), onClick = { onPick("ALL") }) {
                Icon(Icons.Outlined.ContentPaste, null, tint = accent, modifier = Modifier.size(20.dp))
            }
            WsPopoverTile(
                if (includePlainAndDuplicate) "Plain Text" else "Values Only",
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = { onPick(if (includePlainAndDuplicate) "PASTE_PLAIN" else "VALUES") }
            ) {
                Text(if (includePlainAndDuplicate) "Txt" else "123", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = accent)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            WsPopoverTile(
                if (includePlainAndDuplicate) "Duplicate" else "Formulas",
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = { onPick(if (includePlainAndDuplicate) "DUPLICATE" else "FORMULAS") }
            ) {
                if (includePlainAndDuplicate) {
                    Text("⧉", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                } else {
                    Text("fx", fontSize = 14.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = p.sheetsGreen)
                }
            }
            if (!includePlainAndDuplicate) {
                WsPopoverTile("Formatting", accent = accent, modifier = Modifier.weight(1f), onClick = { onPick("FORMAT") }) {
                    Icon(Icons.Outlined.Brush, null, tint = p.textPrimary, modifier = Modifier.size(19.dp))
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun WsBorderPopover(
    currentMode: WsBorderMode,
    accent: Color,
    onPick: (WsBorderMode) -> Unit
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(228.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Cell Borders")
        val items = listOf(
            WsBorderMode.ALL to "All",
            WsBorderMode.OUTSIDE to "Outside",
            WsBorderMode.THICK_BOX to "Thick Box",
            WsBorderMode.BOTTOM to "Bottom",
            WsBorderMode.NONE to "None"
        )
        items.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (mode, lbl) ->
                    val sel = currentMode == mode
                    WsPopoverTile(lbl, selected = sel, accent = accent, modifier = Modifier.weight(1f), onClick = { onPick(mode) }) {
                        Canvas(Modifier.size(22.dp)) {
                            val strokeColor = if (sel) accent else p.textPrimary
                            val faint = p.divider
                            drawRect(faint, style = Stroke(1f))
                            drawLine(faint, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 0.8f)
                            drawLine(faint, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 0.8f)
                            when (mode) {
                                WsBorderMode.ALL -> {
                                    drawRect(strokeColor, style = Stroke(2.2f))
                                    drawLine(strokeColor, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.8f)
                                    drawLine(strokeColor, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.8f)
                                }
                                WsBorderMode.OUTSIDE -> drawRect(strokeColor, style = Stroke(2.4f))
                                WsBorderMode.THICK_BOX -> drawRect(strokeColor, style = Stroke(4.2f))
                                WsBorderMode.BOTTOM -> drawLine(strokeColor, Offset(0f, size.height), Offset(size.width, size.height), 3.2f)
                                WsBorderMode.NONE -> {
                                    drawLine(Color(0xFFDC2626), Offset(4f, 4f), Offset(size.width - 4f, size.height - 4f), 2f)
                                }
                            }
                        }
                    }
                }
                if (row.size < 3) repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun WsMergePopover(accent: Color, onPick: (String) -> Unit) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(226.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Merge Cells")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            WsPopoverTile("Merge & Center", accent = accent, modifier = Modifier.weight(1f), onClick = { onPick("MERGE_CENTER") }) {
                Row(
                    Modifier.size(34.dp, 18.dp).border(1.2.dp, accent, RoundedCornerShape(3.dp)).background(accent.copy(alpha = 0.14f)),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("→ ←", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = accent)
                }
            }
            WsPopoverTile("Merge Across", accent = accent, modifier = Modifier.weight(1f), onClick = { onPick("MERGE_ACROSS") }) {
                Row(
                    Modifier.size(34.dp, 18.dp).border(1.dp, p.textPrimary, RoundedCornerShape(3.dp)),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("━━", fontSize = 10.sp, color = p.textPrimary)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            WsPopoverTile("Merge 2×2", accent = accent, modifier = Modifier.weight(1f), onClick = { onPick("MERGE_BLOCK") }) {
                Box(Modifier.size(28.dp, 22.dp).border(1.2.dp, p.textPrimary, RoundedCornerShape(3.dp)).background(accent.copy(alpha = 0.1f)))
            }
            WsPopoverTile("Unmerge", accent = accent, modifier = Modifier.weight(1f), onClick = { onPick("UNMERGE") }) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.size(13.dp, 18.dp).border(1.dp, p.textSecondary, RoundedCornerShape(2.dp)))
                    Box(Modifier.size(13.dp, 18.dp).border(1.dp, p.textSecondary, RoundedCornerShape(2.dp)))
                }
            }
        }
    }
}

@Composable
fun WsCondFormatPopover(
    accent: Color,
    onRule: (WsCondRuleType?) -> Unit
) {
    var subPage by remember { mutableStateOf("ROOT") }
    Column(modifier = Modifier.width(236.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (subPage == "HIGHLIGHT") {
            WsPopoverHeader("Highlight Cell Rules", backLabel = "Back") { subPage = "ROOT" }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WsPopoverTile("Greater > 100", accent = accent, modifier = Modifier.weight(1f), onClick = { onRule(WsCondRuleType.HIGHLIGHT_GT) }) {
                    Text(">100", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A))
                }
                WsPopoverTile("Negative < 0", accent = accent, modifier = Modifier.weight(1f), onClick = { onRule(WsCondRuleType.HIGHLIGHT_LT) }) {
                    Text("< 0", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                }
            }
            WsPopoverTile("Top 3 Values", accent = accent, modifier = Modifier.fillMaxWidth(), onClick = { onRule(WsCondRuleType.TOP_3) }) {
                Text("★ TOP 3", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD97706))
            }
        } else {
            WsPopoverHeader("Conditional Formatting")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WsPopoverTile("Highlight Rules ▸", accent = accent, modifier = Modifier.weight(1f), onClick = { subPage = "HIGHLIGHT" }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("> / <", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = accent, modifier = Modifier.size(14.dp))
                    }
                }
                WsPopoverTile("Data Bars", accent = accent, modifier = Modifier.weight(1f), onClick = { onRule(WsCondRuleType.DATA_BARS) }) {
                    Column(Modifier.width(34.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.fillMaxWidth(0.9f).height(5.dp).background(accent, RoundedCornerShape(2.dp)))
                        Box(Modifier.fillMaxWidth(0.55f).height(5.dp).background(accent.copy(alpha = 0.7f), RoundedCornerShape(2.dp)))
                        Box(Modifier.fillMaxWidth(0.75f).height(5.dp).background(accent.copy(alpha = 0.85f), RoundedCornerShape(2.dp)))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WsPopoverTile("Color Scale", accent = accent, modifier = Modifier.weight(1f), onClick = { onRule(WsCondRuleType.COLOR_SCALE) }) {
                    Box(
                        Modifier
                            .size(38.dp, 14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFF22C55E))))
                    )
                }
                WsPopoverTile("Clear Rules", accent = accent, modifier = Modifier.weight(1f), onClick = { onRule(null) }) {
                    Icon(Icons.Outlined.DeleteSweep, null, tint = Color(0xFFDC2626), modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

@Composable
fun WsTableStylePopover(
    accent: Color,
    onPick: (headerBg: Color, headerFg: Color, stripeBg: Color) -> Unit
) {
    Column(modifier = Modifier.width(236.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Format as Table")
        val presets = listOf(
            Triple("Emerald", Color(0xFF107C41), Color(0xFFE6F4EA)),
            Triple("Royal Blue", Color(0xFF1D4ED8), Color(0xFFE8F0FE)),
            Triple("Warm Coral", Color(0xFFD24726), Color(0xFFFCE8E6))
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            presets.forEach { (name, hBg, stripe) ->
                WsPopoverTile(name, accent = accent, modifier = Modifier.weight(1f), onClick = { onPick(hBg, Color.White, stripe) }) {
                    Column(Modifier.size(36.dp, 22.dp).clip(RoundedCornerShape(3.dp)).border(0.7.dp, hBg, RoundedCornerShape(3.dp))) {
                        Box(Modifier.fillMaxWidth().height(7.dp).background(hBg))
                        Box(Modifier.fillMaxWidth().height(7.dp).background(stripe))
                        Box(Modifier.fillMaxWidth().height(8.dp).background(Color.White))
                    }
                }
            }
        }
    }
}

@Composable
fun WsCellStylePopover(
    accent: Color,
    onApply: (WsCellStyle.() -> WsCellStyle) -> Unit
) {
    Column(modifier = Modifier.width(238.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Cell Styles")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            WsPopoverTile("Normal", accent = accent, modifier = Modifier.weight(1f), onClick = { onApply { WsCellStyle() } }) {
                Box(Modifier.size(34.dp, 18.dp).background(Color.White, RoundedCornerShape(3.dp)).border(0.8.dp, Color(0xFFCBD5E1), RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) {
                    Text("Aa", fontSize = 10.sp, color = Color(0xFF1E293B))
                }
            }
            WsPopoverTile("Good", accent = accent, modifier = Modifier.weight(1f), onClick = { onApply { copy(fillColor = Color(0xFFC6EFCE), textColor = Color(0xFF006100)) } }) {
                Box(Modifier.size(34.dp, 18.dp).background(Color(0xFFC6EFCE), RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) {
                    Text("Aa", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF006100))
                }
            }
            WsPopoverTile("Bad", accent = accent, modifier = Modifier.weight(1f), onClick = { onApply { copy(fillColor = Color(0xFFFFC7CE), textColor = Color(0xFF9C0006)) } }) {
                Box(Modifier.size(34.dp, 18.dp).background(Color(0xFFFFC7CE), RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) {
                    Text("Aa", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9C0006))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            WsPopoverTile("Neutral", accent = accent, modifier = Modifier.weight(1f), onClick = { onApply { copy(fillColor = Color(0xFFFFEB9C), textColor = Color(0xFF9C5700)) } }) {
                Box(Modifier.size(34.dp, 18.dp).background(Color(0xFFFFEB9C), RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) {
                    Text("Aa", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9C5700))
                }
            }
            WsPopoverTile("Heading 1", accent = accent, modifier = Modifier.weight(1f), onClick = { onApply { copy(bold = true, fontSize = 15, textColor = Color(0xFF1F4E79)) } }) {
                Column(Modifier.width(34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("H1", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1F4E79))
                    Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF1F4E79)))
                }
            }
            WsPopoverTile("Total", accent = accent, modifier = Modifier.weight(1f), onClick = { onApply { copy(bold = true, borderAll = true, borderMode = WsBorderMode.THICK_BOX, fillColor = Color(0xFFF3F4F6)) } }) {
                Column(Modifier.width(34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E293B)))
                    Text("Σ 99", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                    Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF1E293B)))
                }
            }
        }
    }
}

@Composable
fun WsOrientationPopover(
    isLandscape: Boolean,
    accent: Color,
    onPick: (landscape: Boolean) -> Unit
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(210.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Page Orientation")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(false to "Portrait", true to "Landscape").forEach { (land, lbl) ->
                val sel = isLandscape == land
                WsPopoverTile(
                    label = lbl,
                    subtitle = if (land) "297 × 210" else "210 × 297",
                    selected = sel,
                    accent = accent,
                    modifier = Modifier.weight(1f),
                    onClick = { onPick(land) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = if (land) 28.dp else 18.dp, height = if (land) 18.dp else 26.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White)
                            .border(1.4.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun WsMarginsPopover(
    currentPreset: String,
    accent: Color,
    onPickPreset: (String) -> Unit,
    onCustomClick: (() -> Unit)? = null
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(232.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Page Margins")
        val presets = listOf(
            "Normal" to 4.dp,
            "Narrow" to 2.dp,
            "Wide" to 7.dp,
            "Moderate" to 5.dp
        )
        presets.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (name, inset) ->
                    val sel = currentPreset.equals(name, ignoreCase = true)
                    WsPopoverTile(name, selected = sel, accent = accent, modifier = Modifier.weight(1f), onClick = { onPickPreset(name) }) {
                        Box(
                            modifier = Modifier
                                .size(19.dp, 24.dp)
                                .background(Color.White, RoundedCornerShape(2.dp))
                                .border(1.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(2.dp))
                                .padding(inset)
                        ) {
                            Box(Modifier.fillMaxSize().background(accent.copy(alpha = 0.4f)))
                        }
                    }
                }
            }
        }
        if (onCustomClick != null) {
            HorizontalDivider(color = p.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(onClick = onCustomClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Tune, null, tint = accent, modifier = Modifier.size(16.dp))
                Text("Custom Margins...", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
            }
        }
    }
}

@Composable
fun WsPaperSizePopover(
    currentSize: String,
    accent: Color,
    onPick: (String) -> Unit
) {
    val p = LocalWsPalette.current
    val specs = listOf(
        Triple("A4", "210×297 mm", 18.dp to 25.dp),
        Triple("Letter", "8.5×11 in", 20.dp to 24.dp),
        Triple("Legal", "8.5×14 in", 17.dp to 26.dp),
        Triple("A5", "148×210 mm", 15.dp to 20.dp),
        Triple("A3", "297×420 mm", 22.dp to 26.dp)
    )
    Column(modifier = Modifier.width(236.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Paper Size")
        specs.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (sz, dim, boxSz) ->
                    val sel = currentSize.equals(sz, ignoreCase = true)
                    WsPopoverTile(sz, subtitle = dim, selected = sel, accent = accent, modifier = Modifier.weight(1f), onClick = { onPick(sz) }) {
                        Box(
                            Modifier
                                .size(boxSz.first, boxSz.second)
                                .background(Color.White, RoundedCornerShape(2.dp))
                                .border(1.2.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(2.dp))
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun WsAutoSumPopover(
    accent: Color,
    onPickFn: (String) -> Unit,
    onMoreFunctions: (() -> Unit)? = null
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(226.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Quick Functions")
        val fns = listOf("SUM" to "Σ", "AVERAGE" to "x̄", "COUNT" to "#", "MAX" to "↑", "MIN" to "↓")
        fns.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (fn, glyph) ->
                    WsPopoverTile(fn, accent = accent, modifier = Modifier.weight(1f), onClick = { onPickFn(fn) }) {
                        Text(glyph, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = accent)
                    }
                }
                if (row.size < 3) repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (onMoreFunctions != null) {
            HorizontalDivider(color = p.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(onClick = onMoreFunctions)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Functions, null, tint = accent, modifier = Modifier.size(16.dp))
                Text("More Functions...", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
            }
        }
    }
}

@Composable
fun WsShapesGridPopover(
    shapes: List<String>,
    accent: Color,
    onPick: (String) -> Unit
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(232.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Insert Shape")
        shapes.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { sh ->
                    WsPopoverTile(sh, accent = accent, modifier = Modifier.weight(1f), onClick = { onPick(sh) }) {
                        Canvas(Modifier.size(26.dp, 20.dp)) {
                            val stroke = Stroke(width = 2f)
                            val col = accent
                            when {
                                sh.contains("Circle", true) -> drawCircle(col.copy(alpha = 0.22f), style = Stroke(2.2f))
                                sh.contains("Rounded", true) -> drawRoundRect(col.copy(alpha = 0.2f), cornerRadius = CornerRadius(6f, 6f))
                                sh.contains("Arrow", true) -> {
                                    val path = Path().apply {
                                        moveTo(2f, size.height / 2f)
                                        lineTo(size.width - 6f, size.height / 2f)
                                        lineTo(size.width - 12f, 4f)
                                        moveTo(size.width - 6f, size.height / 2f)
                                        lineTo(size.width - 12f, size.height - 4f)
                                    }
                                    drawPath(path, col, style = stroke)
                                }
                                sh.contains("Callout", true) || sh.contains("Notice", true) -> {
                                    drawRoundRect(col, cornerRadius = CornerRadius(4f, 4f), style = stroke)
                                }
                                else -> drawRect(col.copy(alpha = 0.22f), style = stroke)
                            }
                            if (!sh.contains("Arrow", true)) drawRect(Color.Transparent, size = Size(1f, 1f))
                        }
                    }
                }
                if (row.size < 3) repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text("Tap to place on canvas", fontSize = 9.5.sp, color = p.textMuted, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
fun WsSymbolGridPopover(
    title: String,
    items: List<Pair<String, String>>,
    accent: Color,
    onPick: (String) -> Unit
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(226.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader(title)
        items.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (glyph, label) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(7.dp))
                            .background(p.inputBg)
                            .border(0.7.dp, p.divider, RoundedCornerShape(7.dp))
                            .clickable { onPick(glyph) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(glyph, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = accent)
                        if (label.isNotBlank()) {
                            Text(label, fontSize = 8.5.sp, color = p.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (row.size < 4) repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun WsColorPalettePopover(
    title: String,
    swatches: List<Pair<String, Color>>,
    selectedHex: String,
    accent: Color,
    allowAutoClear: Boolean = true,
    onPickHex: (String) -> Unit
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(224.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader(title)
        swatches.chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (hex, color) ->
                    val sel = selectedHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (hex.isEmpty()) p.inputBg else color)
                            .border(if (sel) 1.8.dp else 0.7.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(7.dp))
                            .clickable { onPickHex(hex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (sel) Icon(Icons.Outlined.Check, null, tint = if (hex.isEmpty()) accent else Color.White, modifier = Modifier.size(14.dp))
                    }
                }
                if (row.size < 5) repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (allowAutoClear) {
            HorizontalDivider(color = p.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onPickHex("") }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Automatic / Clear", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
            }
        }
    }
}

@Composable
fun WsWriterParaSpacingPopover(
    currentSpacing: Float,
    hasBorder: Boolean,
    hasShading: Boolean,
    hasPageBorder: Boolean,
    accent: Color,
    onSetSpacing: (Float) -> Unit,
    onAddSpaceAfter: () -> Unit,
    onRemoveSpaceAfter: () -> Unit,
    onToggleBorder: () -> Unit,
    onToggleShading: () -> Unit,
    onTogglePageBorder: () -> Unit,
    onSort: (Boolean) -> Unit,
    onOpenParaDialog: () -> Unit
) {
    val p = LocalWsPalette.current
    var subPage by remember { mutableStateOf("ROOT") }

    Column(modifier = Modifier.width(238.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (subPage == "BORDERS") {
            WsPopoverHeader("Borders, Shading & Sort", backLabel = "Spacing") { subPage = "ROOT" }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WsPopoverTile("Para Border", selected = hasBorder, accent = accent, modifier = Modifier.weight(1f), onClick = onToggleBorder) {
                    Box(Modifier.size(22.dp).border(1.8.dp, if (hasBorder) accent else p.textPrimary, RoundedCornerShape(2.dp)))
                }
                WsPopoverTile("Shading", selected = hasShading, accent = accent, modifier = Modifier.weight(1f), onClick = onToggleShading) {
                    Box(Modifier.size(22.dp).background(Color(0xFFE0E7FF), RoundedCornerShape(3.dp)).border(0.8.dp, accent, RoundedCornerShape(3.dp)))
                }
                WsPopoverTile("Page Frame", selected = hasPageBorder, accent = accent, modifier = Modifier.weight(1f), onClick = onTogglePageBorder) {
                    Box(Modifier.size(18.dp, 24.dp).border(1.5.dp, if (hasPageBorder) accent else p.textPrimary, RoundedCornerShape(2.dp)))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WsPopoverTile("Sort A → Z", accent = accent, modifier = Modifier.weight(1f), onClick = { onSort(true) }) {
                    Text("A↓Z", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
                }
                WsPopoverTile("Sort Z → A", accent = accent, modifier = Modifier.weight(1f), onClick = { onSort(false) }) {
                    Text("Z↓A", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                }
            }
        } else {
            WsPopoverHeader("Line & Paragraph Spacing")
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(1.0f to "1.0", 1.15f to "1.15", 1.5f to "1.5", 2.0f to "2.0").forEach { (spVal, lbl) ->
                    val sel = abs(currentSpacing - spVal) < 0.05f
                    WsPopoverTile(lbl, selected = sel, accent = accent, modifier = Modifier.weight(1f), onClick = { onSetSpacing(spVal) }) {
                        Column(verticalArrangement = Arrangement.spacedBy((spVal * 2.2f).dp)) {
                            repeat(3) { Box(Modifier.width(18.dp).height(2.dp).background(if (sel) accent else p.textSecondary)) }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WsPopoverTile("+ Space After", accent = accent, modifier = Modifier.weight(1f), onClick = onAddSpaceAfter) {
                    Text("+6dp", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
                }
                WsPopoverTile("No Space", accent = accent, modifier = Modifier.weight(1f), onClick = onRemoveSpaceAfter) {
                    Text("0dp", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                }
            }
            HorizontalDivider(color = p.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(7.dp))
                    .clickable { subPage = "BORDERS" }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Borders, Shading & Sort", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(onClick = onOpenParaDialog)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Tune, null, tint = accent, modifier = Modifier.size(16.dp))
                Text("Indents & Spacing...", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
            }
        }
    }
}

@Composable
fun WsWriterStylesGalleryPopover(
    activeType: DocBlockType,
    accent: Color,
    onPick: (DocBlockType) -> Unit
) {
    val entries = listOf(
        Triple(DocBlockType.PARAGRAPH, "Normal", FontWeight.Normal),
        Triple(DocBlockType.TITLE, "Title", FontWeight.ExtraBold),
        Triple(DocBlockType.SUBTITLE, "Subtitle", FontWeight.Medium),
        Triple(DocBlockType.HEADING_1, "Heading 1", FontWeight.Bold),
        Triple(DocBlockType.HEADING_2, "Heading 2", FontWeight.SemiBold),
        Triple(DocBlockType.HEADING_3, "Heading 3", FontWeight.SemiBold),
        Triple(DocBlockType.QUOTE, "Quote", FontWeight.Medium),
        Triple(DocBlockType.CALLOUT, "Callout", FontWeight.Medium),
        Triple(DocBlockType.CODE_BLOCK, "Code", FontWeight.Normal),
        Triple(DocBlockType.SIGNATURE, "Signature", FontWeight.Medium)
    )
    Column(modifier = Modifier.width(244.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        WsPopoverHeader("Document Styles")
        entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (bt, lbl, weight) ->
                    val sel = activeType == bt
                    WsPopoverTile(lbl, selected = sel, accent = accent, modifier = Modifier.weight(1f), onClick = { onPick(bt) }) {
                        Text(
                            text = if (bt == DocBlockType.CODE_BLOCK) "</>" else "AaBb",
                            fontSize = when (bt) {
                                DocBlockType.TITLE -> 15.sp
                                DocBlockType.HEADING_1 -> 14.sp
                                DocBlockType.HEADING_2 -> 12.5.sp
                                else -> 11.5.sp
                            },
                            fontWeight = weight,
                            fontStyle = if (bt == DocBlockType.QUOTE || bt == DocBlockType.SUBTITLE) FontStyle.Italic else FontStyle.Normal,
                            fontFamily = if (bt == DocBlockType.CODE_BLOCK) FontFamily.Monospace else FontFamily.Default,
                            color = if (sel) accent else LocalWsPalette.current.textPrimary
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun WsColumnsDiagramPopover(
    currentCols: Int,
    accent: Color,
    onPick: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(226.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Text Columns")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(1 to "One", 2 to "Two", 3 to "Three").forEach { (cols, lbl) ->
                val sel = currentCols == cols
                WsPopoverTile(lbl, selected = sel, accent = accent, modifier = Modifier.weight(1f), onClick = { onPick(cols) }) {
                    Row(
                        Modifier
                            .size(28.dp, 22.dp)
                            .background(Color.White, RoundedCornerShape(2.dp))
                            .border(1.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(2.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        repeat(cols) {
                            Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                repeat(4) { Box(Modifier.fillMaxWidth().height(2.dp).background(if (sel) accent else p.textSecondary)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WsPaperThemePopover(
    currentTheme: PaperTheme,
    accent: Color,
    onPick: (PaperTheme) -> Unit
) {
    val p = LocalWsPalette.current
    Column(modifier = Modifier.width(232.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Page Color")
        PaperTheme.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { pt ->
                    val sel = currentTheme == pt
                    WsPopoverTile(pt.label.substringBefore(" "), selected = sel, accent = accent, modifier = Modifier.weight(1f), onClick = { onPick(pt) }) {
                        Box(
                            Modifier
                                .size(24.dp, 22.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(pt.paperBgColor())
                                .border(1.2.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (sel) Icon(Icons.Outlined.Check, null, tint = accent, modifier = Modifier.size(13.dp))
                        }
                    }
                }
                if (row.size < 3) repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun WsZoomPresetsPopover(
    presets: List<Pair<Int, String>>,
    accent: Color,
    onPick: (Int) -> Unit
) {
    Column(modifier = Modifier.width(214.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WsPopoverHeader("Zoom Level")
        presets.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (z, lbl) ->
                    WsPopoverTile(lbl, accent = accent, modifier = Modifier.weight(1f), onClick = { onPick(z) }) {
                        Text(if (z == 0) "↔" else "${z}%", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = accent)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
