package shree.office.worksuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Signature rounded-square app glyph badges matching Writer (blue), Slides (orange), Sheets (green)
@Composable
fun WsSuiteBadgeIcon(suite: WsSuiteApp, size: Dp = 18.dp) {
    val bg = when (suite) {
        WsSuiteApp.WRITER -> Color(0xFF2563EB)
        WsSuiteApp.SLIDES -> Color(0xFFD24726)
        WsSuiteApp.SHEETS -> Color(0xFF107C41)
    }
    Canvas(modifier = Modifier.size(size)) {
        drawRoundRect(
            color = bg,
            cornerRadius = CornerRadius(this.size.width * 0.22f, this.size.width * 0.22f)
        )
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        when (suite) {
            WsSuiteApp.WRITER -> {
                // Clean document lines
                for (i in 0..2) {
                    val y = h * (0.31f + i * 0.19f)
                    val endX = if (i == 2) w * 0.58f else w * 0.72f
                    drawLine(Color.White, Offset(w * 0.28f, y), Offset(endX, y), stroke, StrokeCap.Round)
                }
            }
            WsSuiteApp.SLIDES -> {
                // Play/presentation rectangle
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(w * 0.24f, h * 0.26f),
                    size = Size(w * 0.52f, h * 0.42f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                    style = Stroke(width = stroke)
                )
                drawLine(Color.White, Offset(w * 0.5f, h * 0.68f), Offset(w * 0.5f, h * 0.80f), stroke, StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.36f, h * 0.80f), Offset(w * 0.64f, h * 0.80f), stroke, StrokeCap.Round)
            }
            WsSuiteApp.SHEETS -> {
                // Clean 2x3 spreadsheet grid
                val left = w * 0.23f
                val top = h * 0.23f
                val gw = w * 0.54f
                val gh = h * 0.54f
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(left, top),
                    size = Size(gw, gh),
                    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                    style = Stroke(width = stroke * 0.9f)
                )
                drawLine(Color.White, Offset(left + gw * 0.42f, top), Offset(left + gw * 0.42f, top + gh), stroke * 0.8f)
                drawLine(Color.White, Offset(left, top + gh * 0.36f), Offset(left + gw, top + gh * 0.36f), stroke * 0.8f)
                drawLine(Color.White, Offset(left, top + gh * 0.68f), Offset(left + gw, top + gh * 0.68f), stroke * 0.8f)
            }
        }
    }
}

// Multi-color Paste clipboard icon matching the exact Excel/WorkSuite ribbon graphic
@Composable
fun WsPasteIcon(size: Dp = 28.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Clipboard amber backing
        drawRoundRect(
            color = Color(0xFFD99B26),
            topLeft = Offset(w * 0.14f, h * 0.16f),
            size = Size(w * 0.60f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        // Top clip
        drawRoundRect(
            color = Color(0xFF9CA3AF),
            topLeft = Offset(w * 0.30f, h * 0.08f),
            size = Size(w * 0.28f, h * 0.15f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )
        // White paper overlay
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.38f, h * 0.36f),
            size = Size(w * 0.48f, h * 0.54f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        drawRoundRect(
            color = Color(0xFF9CA3AF),
            topLeft = Offset(w * 0.38f, h * 0.36f),
            size = Size(w * 0.48f, h * 0.54f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = Stroke(width = w * 0.045f)
        )
        // Green spreadsheet mini lines inside paper
        drawLine(Color(0xFF107C41), Offset(w * 0.47f, h * 0.51f), Offset(w * 0.77f, h * 0.51f), w * 0.05f, StrokeCap.Round)
        drawLine(Color(0xFF9CA3AF), Offset(w * 0.47f, h * 0.64f), Offset(w * 0.77f, h * 0.64f), w * 0.04f, StrokeCap.Round)
        drawLine(Color(0xFF9CA3AF), Offset(w * 0.47f, h * 0.76f), Offset(w * 0.70f, h * 0.76f), w * 0.04f, StrokeCap.Round)
    }
}

// 4-color Theme Swatch Grid icon matching Page Layout -> Themes
@Composable
fun WsThemeGridIcon(colors: List<Color>, size: Dp = 24.dp) {
    Column(modifier = Modifier.size(size)) {
        Row(Modifier.weight(1f)) {
            Box(Modifier.weight(1f).fillMaxSize().padding(1.dp).clip(RoundedCornerShape(2.dp)).background(colors.getOrElse(0) { Color(0xFF2B579A) }))
            Box(Modifier.weight(1f).fillMaxSize().padding(1.dp).clip(RoundedCornerShape(2.dp)).background(colors.getOrElse(1) { Color(0xFF107C41) }))
        }
        Row(Modifier.weight(1f)) {
            Box(Modifier.weight(1f).fillMaxSize().padding(1.dp).clip(RoundedCornerShape(2.dp)).background(colors.getOrElse(2) { Color(0xFFD24726) }))
            Box(Modifier.weight(1f).fillMaxSize().padding(1.dp).clip(RoundedCornerShape(2.dp)).background(colors.getOrElse(3) { Color(0xFF7030A0) }))
        }
    }
}

// Crisp diagonal pen nib icon matching Draw tab (Blue / Black / Red / Highlighter)
@Composable
fun WsPenNibIcon(color: Color, isHighlighter: Boolean = false, size: Dp = 26.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.80f)
            lineTo(w * 0.32f, h * 0.56f)
            lineTo(w * 0.72f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.28f)
            lineTo(w * 0.44f, h * 0.68f)
            close()
        }
        drawPath(path, color = if (isHighlighter) color.copy(alpha = 0.85f) else color)
        // Metallic nib tip
        val tip = Path().apply {
            moveTo(w * 0.16f, h * 0.84f)
            lineTo(w * 0.31f, h * 0.58f)
            lineTo(w * 0.42f, h * 0.69f)
            close()
        }
        drawPath(tip, color = if (isHighlighter) Color(0xFFFDE047) else Color(0xFF374151))
        if (isHighlighter) {
            drawLine(
                color = Color(0xFFFACC15),
                start = Offset(w * 0.14f, h * 0.86f),
                end = Offset(w * 0.56f, h * 0.86f),
                strokeWidth = h * 0.08f,
                cap = StrokeCap.Round
            )
        }
    }
}

// Pink eraser block icon matching Draw tab
@Composable
fun WsEraserIcon(size: Dp = 24.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val body = Path().apply {
            moveTo(w * 0.18f, h * 0.64f)
            lineTo(w * 0.58f, h * 0.24f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.44f, h * 0.82f)
            lineTo(w * 0.24f, h * 0.82f)
            close()
        }
        drawPath(body, color = Color(0xFFF472B6))
        drawPath(body, color = Color(0xFFBE185D), style = Stroke(width = w * 0.04f, join = StrokeJoin.Round))
        drawLine(Color(0xFF374151), Offset(w * 0.16f, h * 0.84f), Offset(w * 0.78f, h * 0.84f), w * 0.06f, StrokeCap.Round)
    }
}

// Page Setup Order diagram (Down then over vs Over then down — frame 00:43)
@Composable
fun WsPageOrderDiagram(downThenOver: Boolean, size: Dp = 44.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // 4 tiny page boxes
        val bw = w * 0.36f
        val bh = h * 0.36f
        val positions = listOf(
            Offset(w * 0.08f, h * 0.08f),
            Offset(w * 0.56f, h * 0.08f),
            Offset(w * 0.08f, h * 0.56f),
            Offset(w * 0.56f, h * 0.56f)
        )
        positions.forEach { pos ->
            drawRect(color = Color.White, topLeft = pos, size = Size(bw, bh))
            drawRect(color = Color(0xFF9CA3AF), topLeft = pos, size = Size(bw, bh), style = Stroke(width = 1.2.dp.toPx()))
        }
        val arrowColor = Color(0xFF107C41)
        val path = Path()
        if (downThenOver) {
            path.moveTo(w * 0.26f, h * 0.18f)
            path.lineTo(w * 0.26f, h * 0.80f)
            path.lineTo(w * 0.74f, h * 0.20f)
            path.lineTo(w * 0.74f, h * 0.80f)
        } else {
            path.moveTo(w * 0.18f, h * 0.26f)
            path.lineTo(w * 0.80f, h * 0.26f)
            path.lineTo(w * 0.20f, h * 0.74f)
            path.lineTo(w * 0.80f, h * 0.74f)
        }
        drawPath(path, color = arrowColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// Mini chart icon for the 3x2 Insert -> Charts cluster
@Composable
fun WsMiniChartIcon(kind: Int, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val green = Color(0xFF107C41)
        val blue = Color(0xFF2563EB)
        val orange = Color(0xFFD24726)
        when (kind) {
            0 -> { // Column
                drawRect(blue, Offset(w * 0.14f, h * 0.52f), Size(w * 0.18f, h * 0.36f))
                drawRect(green, Offset(w * 0.41f, h * 0.22f), Size(w * 0.18f, h * 0.66f))
                drawRect(orange, Offset(w * 0.68f, h * 0.40f), Size(w * 0.18f, h * 0.48f))
            }
            1 -> { // Bar
                drawRect(blue, Offset(w * 0.12f, h * 0.16f), Size(w * 0.45f, h * 0.18f))
                drawRect(green, Offset(w * 0.12f, h * 0.42f), Size(w * 0.74f, h * 0.18f))
                drawRect(orange, Offset(w * 0.12f, h * 0.68f), Size(w * 0.58f, h * 0.18f))
            }
            2 -> { // Line
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.76f)
                    lineTo(w * 0.38f, h * 0.44f)
                    lineTo(w * 0.62f, h * 0.58f)
                    lineTo(w * 0.88f, h * 0.22f)
                }
                drawPath(p, blue, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
            }
            3 -> { // Pie
                drawArc(blue, -90f, 150f, true, Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.72f))
                drawArc(green, 60f, 120f, true, Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.72f))
                drawArc(orange, 180f, 90f, true, Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.72f))
            }
            4 -> { // Scatter
                drawCircle(blue, w * 0.08f, Offset(w * 0.25f, h * 0.68f))
                drawCircle(green, w * 0.08f, Offset(w * 0.46f, h * 0.42f))
                drawCircle(orange, w * 0.08f, Offset(w * 0.66f, h * 0.54f))
                drawCircle(blue, w * 0.08f, Offset(w * 0.80f, h * 0.26f))
            }
            else -> { // Area
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.84f)
                    lineTo(w * 0.12f, h * 0.56f)
                    lineTo(w * 0.42f, h * 0.34f)
                    lineTo(w * 0.68f, h * 0.48f)
                    lineTo(w * 0.88f, h * 0.20f)
                    lineTo(w * 0.88f, h * 0.84f)
                    close()
                }
                drawPath(p, green.copy(alpha = 0.35f))
                drawPath(p, green, style = Stroke(width = 1.2.dp.toPx()))
            }
        }
    }
}

// Mini Backstage template card preview thumbnails matching frames 00:02 & 00:06
@Composable
fun WsTemplateThumbnail(suite: WsSuiteApp, index: Int, modifier: Modifier = Modifier) {
    val accent = when (suite) {
        WsSuiteApp.SHEETS -> Color(0xFF107C41)
        WsSuiteApp.WRITER -> Color(0xFF2563EB)
        WsSuiteApp.SLIDES -> Color(0xFFD24726)
    }
    Box(
        modifier = modifier
            .background(Color.White)
            .border(0.7.dp, Color(0xFFD1D5DB))
            .padding(10.dp)
    ) {
        when (suite) {
            WsSuiteApp.SHEETS -> {
                if (index == 0) {
                    // Blank grid lines
                    Canvas(Modifier.fillMaxSize()) {
                        val rows = 10
                        val cols = 5
                        val lineColor = Color(0xFFE5E7EB)
                        for (r in 0..rows) {
                            val y = size.height * r / rows
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1f)
                        }
                        for (c in 0..cols) {
                            val x = size.width * c / cols
                            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1f)
                        }
                    }
                } else {
                    // Green horizontal bar dashboard preview matching frame 00:06!
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.Start) {
                        val bars = when (index) {
                            1 -> listOf(0.55f, 0.85f, 0.42f, 0.72f, 0.62f, 0.36f)
                            2 -> listOf(0.38f, 0.56f, 0.74f, 0.90f, 0.66f, 0.82f)
                            else -> listOf(0.82f, 0.68f, 0.76f, 0.52f, 0.92f, 0.64f)
                        }
                        Spacer(Modifier.height(6.dp))
                        bars.forEach { frac ->
                            Box(
                                Modifier
                                    .padding(vertical = 3.dp)
                                    .height(7.dp)
                                    .fillMaxWidthFraction(frac)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(accent.copy(alpha = 0.82f))
                            )
                        }
                    }
                }
            }
            WsSuiteApp.WRITER -> {
                if (index == 0) {
                    // Blank crisp paper
                } else {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.height(8.dp).fillMaxWidthFraction(if (index == 1) 0.78f else 0.45f).background(if (index == 1) accent else Color(0xFF374151)))
                        Spacer(Modifier.height(6.dp))
                        repeat(if (index == 1) 8 else 6) { i ->
                            val wFrac = if (i % 3 == 2) 0.65f else 0.95f
                            Box(Modifier.padding(vertical = 2.dp).height(3.dp).fillMaxWidthFraction(wFrac).background(Color(0xFF9CA3AF)))
                        }
                    }
                }
            }
            WsSuiteApp.SLIDES -> {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.weight(1f))
                    if (index > 0) {
                        Box(Modifier.height(10.dp).fillMaxWidthFraction(0.7f).background(accent))
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.height(4.dp).fillMaxWidthFraction(0.45f).background(Color(0xFF9CA3AF)))
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun Modifier.fillMaxWidthFraction(fraction: Float): Modifier =
    this.fillMaxWidth(fraction)
