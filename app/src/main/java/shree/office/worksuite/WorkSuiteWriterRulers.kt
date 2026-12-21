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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import kotlin.math.roundToInt

@Composable
fun WsHorizontalRuler(
    pageWidthDp: Float,
    marginLeftDp: Float,
    marginRightDp: Float,
    activeLeftIndentDp: Float,
    activeFirstLineDp: Float,
    leftSpacerDp: Float,
    hScrollOffset: Int
) {
    val p = LocalWsPalette.current
    val bg = if (p.isDark) Color(0xFF1E2430) else Color(0xFFF1F5F9)
    val marginShade = if (p.isDark) Color(0xFF334155) else Color(0xFFDCE3EC)
    val tickCol = if (p.isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val accent = p.writerBlue

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .background(bg)
            .border(0.5.dp, p.divider)
    ) {
        if (leftSpacerDp > 0f) {
            Box(Modifier.width(leftSpacerDp.dp).fillMaxHeight().background(bg))
        }
        // Clip ruler track and translate in sync with the horizontally scrolled page canvas
        Box(
            modifier = Modifier.weight(1f).fillMaxHeight().clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .width(pageWidthDp.dp)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = -hScrollOffset.toFloat() }
            ) {
                val w = size.width
                val h = size.height
                val ml = (marginLeftDp / pageWidthDp.coerceAtLeast(1f)) * w
                val mr = (marginRightDp / pageWidthDp.coerceAtLeast(1f)) * w
                drawRect(marginShade, Offset.Zero, Size(ml, h))
                drawRect(marginShade, Offset(w - mr, 0f), Size(mr, h))
                drawRect(
                    Color.White.copy(alpha = if (p.isDark) 0.14f else 0.92f),
                    Offset(ml, 2f),
                    Size((w - ml - mr).coerceAtLeast(1f), h - 4f)
                )

                val tickCount = 32
                for (i in 0..tickCount) {
                    val x = (w * i) / tickCount
                    val tickH = when {
                        i % 4 == 0 -> h * 0.55f
                        i % 2 == 0 -> h * 0.35f
                        else -> h * 0.22f
                    }
                    drawLine(tickCol, Offset(x, h - tickH), Offset(x, h), strokeWidth = 1f)
                }

                val leftMarkerX = (ml + (activeLeftIndentDp / pageWidthDp.coerceAtLeast(1f)) * w).coerceIn(0f, w)
                val firstMarkerX = (leftMarkerX + (activeFirstLineDp / pageWidthDp.coerceAtLeast(1f)) * w).coerceIn(0f, w)
                val triTop = Path().apply {
                    moveTo(firstMarkerX - 4f, 1f)
                    lineTo(firstMarkerX + 4f, 1f)
                    lineTo(firstMarkerX, 7f)
                    close()
                }
                drawPath(triTop, accent)
                drawRect(accent, Offset(leftMarkerX - 3f, h - 6f), Size(6f, 5f))
            }
        }
    }
}

@Composable
fun WsVerticalRuler() {
    val p = LocalWsPalette.current
    val bg = if (p.isDark) Color(0xFF1E2430) else Color(0xFFF1F5F9)
    val tickCol = if (p.isDark) Color(0xFF64748B) else Color(0xFF94A3B8)
    Canvas(
        modifier = Modifier
            .width(18.dp)
            .fillMaxHeight()
            .background(bg)
    ) {
        val step = 18f
        var y = 12f
        var idx = 0
        while (y < size.height) {
            val len = if (idx % 4 == 0) size.width * 0.65f else if (idx % 2 == 0) size.width * 0.4f else size.width * 0.25f
            drawLine(tickCol, Offset(size.width - len, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
            idx++
        }
    }
}

// Clean Mobile Read-Only Reading Mode (separated from desktop Print Layout Editing)
@Composable
fun WsWriterReadModeCanvas(
    doc: DocDocument,
    paperBg: Color,
    paperInk: Color,
    paperMuted: Color,
    searchQuery: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(paperBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "READ MODE  •  Tap Print Layout below to edit in desktop page view",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = paperMuted
        )
        HorizontalDivider(color = paperMuted.copy(alpha = 0.2f))
        doc.blocks.forEach { blk ->
            if (blk.type == DocBlockType.DIVIDER) {
                HorizontalDivider(color = paperMuted.copy(alpha = 0.35f))
            } else if (blk.type == DocBlockType.PAGE_BREAK) {
                Text("— Page Break —", fontSize = 10.sp, color = paperMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            } else if (blk.type == DocBlockType.TABLE) {
                Column(Modifier.fillMaxWidth().border(0.7.dp, paperMuted.copy(alpha = 0.4f))) {
                    blk.tableRows.forEachIndexed { r, row ->
                        Row(Modifier.fillMaxWidth().background(if (r == 0) paperMuted.copy(alpha = 0.1f) else Color.Transparent)) {
                            row.forEach { cell ->
                                Text(cell, fontSize = 13.sp, fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal, color = paperInk, modifier = Modifier.weight(1f).border(0.4.dp, paperMuted.copy(alpha = 0.3f)).padding(6.dp))
                            }
                        }
                    }
                }
            } else if (blk.text.isNotBlank()) {
                val annotated = remember(blk, paperInk, searchQuery) {
                    buildStyledBlockAnnotatedString(blk, paperInk, wsComposeFontFamily(blk.style.fontFamily), false, searchQuery)
                }
                Text(
                    text = annotated,
                    fontSize = when (blk.type) {
                        DocBlockType.TITLE -> 24.sp
                        DocBlockType.HEADING_1 -> 20.sp
                        DocBlockType.HEADING_2 -> 17.sp
                        DocBlockType.HEADING_3 -> 15.5.sp
                        else -> 15.sp
                    },
                    lineHeight = 23.sp,
                    fontWeight = if (blk.style.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2)) FontWeight.Bold else FontWeight.Normal,
                    color = paperInk,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// Desktop Document Bottom Status Bar (Page X of Y | N words | Read/Print toggles | Zoom Slider)
@Composable
fun WsWriterStatusBar(
    currentPage: Int,
    totalPages: Int,
    wordCount: Int,
    viewMode: WsWriterViewMode,
    zoomPercent: Int,
    onOpenEditor: () -> Unit,
    onSetViewMode: (WsWriterViewMode) -> Unit,
    onZoomChange: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    val dispZoom = if (zoomPercent <= 0) "Fit" else "$zoomPercent%"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(p.statusBarBg)
            .border(0.5.dp, p.divider)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Page $currentPage of $totalPages",
            fontSize = 10.5.sp,
            color = p.textSecondary,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Text(
            text = "$wordCount words",
            fontSize = 10.5.sp,
            color = p.textSecondary,
            maxLines = 1,
            modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onOpenEditor).padding(horizontal = 3.dp, vertical = 2.dp)
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (viewMode == WsWriterViewMode.READ_MODE) p.writerPillBg else Color.Transparent)
                .clickable { onSetViewMode(WsWriterViewMode.READ_MODE) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Outlined.MenuBook, "Read Mode", tint = if (viewMode == WsWriterViewMode.READ_MODE) p.writerBlue else p.textMuted, modifier = Modifier.size(15.dp))
        }
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (viewMode == WsWriterViewMode.PRINT_LAYOUT) p.writerPillBg else Color.Transparent)
                .clickable { onSetViewMode(WsWriterViewMode.PRINT_LAYOUT) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Description, "Print Layout", tint = if (viewMode == WsWriterViewMode.PRINT_LAYOUT) p.writerBlue else p.textMuted, modifier = Modifier.size(15.dp))
        }
        Slider(
            value = (if (zoomPercent <= 0) 65 else zoomPercent).toFloat(),
            onValueChange = { onZoomChange(it.roundToInt()) },
            valueRange = 40f..160f,
            colors = SliderDefaults.colors(thumbColor = p.writerBlue, activeTrackColor = p.writerBlue),
            modifier = Modifier.width(68.dp)
        )
        Text(
            text = dispZoom,
            fontSize = 10.sp,
            color = p.textSecondary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { onZoomChange(if (zoomPercent == 0) 100 else 0) }.padding(horizontal = 2.dp)
        )
    }
}
