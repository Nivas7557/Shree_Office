package shree.office.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.SpeakerNotes
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import shree.office.engine.CompiledPattern
import shree.office.engine.SearchEngine
import shree.office.model.*
import shree.office.ui.components.gpu120HzScrollLayer
import shree.office.ui.theme.OfficeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Interactive Slide Canvas supporting 16:9 or 4:3 aspect ratios, solid & gradient backgrounds,
// draggable positioned Text/WordArt/Shapes/Images/Tables/Bar-Line-Pie Charts, Rotation, Flip H/V,
// Shadow, Lock guard, Opacity, Alignment Grid Guides, Footer/Date/Slide #, Action Links & Animations
@Composable
fun SlideSurfaceCanvas(
    slide: SlidePage,
    theme: SlideThemePreset,
    selectedElementId: String?,
    interactive: Boolean,
    aspectRatio: Float = 16f / 9f,
    scaleFontFactor: Float = 1f,
    slideNumberDisplay: Int? = null,
    footerText: String = "",
    showDateFooter: Boolean = false,
    showGridGuides: Boolean = false,
    playEntranceAnimations: Boolean = false,
    findCompiled: CompiledPattern = CompiledPattern.Empty,
    activeFindElementId: String? = null,
    modifier: Modifier = Modifier,
    onSelectElement: (String?) -> Unit = {},
    onMoveElement: (elementId: String, newX: Float, newY: Float) -> Unit = { _, _, _ -> },
    onActionLinkJump: ((Int) -> Unit)? = null
) {
    val bgStart = OfficeTokens.parseHexColor(slide.backgroundHex ?: theme.bgHex, OfficeTokens.DarkSurface)
    val bgEndHex = slide.backgroundEndHex
    val bgBrush = remember(slide.backgroundHex, bgEndHex, theme.bgHex) {
        if (!bgEndHex.isNullOrBlank()) {
            Brush.verticalGradient(listOf(bgStart, OfficeTokens.parseHexColor(bgEndHex, bgStart)))
        } else {
            null
        }
    }
    val density = LocalDensity.current
    val todayLabel = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date()) }

    // Entrance progress (0 -> 1) driven only during Slideshow playback
    val entranceProgress = remember(slide.id, playEntranceAnimations) { Animatable(if (playEntranceAnimations) 0f else 1f) }
    LaunchedEffect(slide.id, playEntranceAnimations) {
        if (playEntranceAnimations) {
            entranceProgress.snapTo(0f)
            entranceProgress.animateTo(1f, tween(450))
        } else {
            entranceProgress.snapTo(1f)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .gpu120HzScrollLayer()
            .clip(RoundedCornerShape(12.dp))
            .let { mod ->
                if (bgBrush != null) mod.background(bgBrush) else mod.background(bgStart)
            }
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
            .let { mod ->
                if (interactive) mod.clickable { onSelectElement(null) } else mod
            }
    ) {
        val canvasWpx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val canvasHpx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Optional MS PowerPoint Design -> Grid & Center Alignment Guides
        if (showGridGuides && interactive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                val guideColor = OfficeTokens.SlideOrange.copy(alpha = 0.35f)
                drawLine(guideColor, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), strokeWidth = 1.5f, pathEffect = dash)
                drawLine(guideColor, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.5f, pathEffect = dash)
                val gridColor = Color.White.copy(alpha = 0.08f)
                for (i in 1..7) {
                    val x = size.width * i / 8f
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                }
                for (j in 1..3) {
                    val y = size.height * j / 4f
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }
            }
        }

        slide.elements.forEach { el ->
            val isSelected = interactive && el.id == selectedElementId
            var dragOffsetX by remember(el.id, el.x) { mutableFloatStateOf(0f) }
            var dragOffsetY by remember(el.id, el.y) { mutableFloatStateOf(0f) }

            val leftPx = (el.x * canvasWpx + dragOffsetX).coerceIn(0f, (canvasWpx * (1f - el.width)).coerceAtLeast(0f))
            val topPx = (el.y * canvasHpx + dragOffsetY).coerceIn(0f, (canvasHpx * (1f - el.height)).coerceAtLeast(0f))
            val elWidthDp = maxWidth * el.width.coerceIn(0.06f, 1f)
            val elHeightDp = maxHeight * el.height.coerceIn(0.05f, 1f)

            val animT = entranceProgress.value
            val animAlpha = if (playEntranceAnimations && el.animation != ElementAnimation.NONE) animT else 1f
            val animScale = if (playEntranceAnimations && el.animation == ElementAnimation.ZOOM_IN) (0.75f + 0.25f * animT) else 1f
            val animTranslateY = if (playEntranceAnimations && el.animation == ElementAnimation.FLY_UP) ((1f - animT) * 48f) else 0f

            Box(
                modifier = Modifier
                    .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                    .size(width = elWidthDp, height = elHeightDp)
                    .graphicsLayer {
                        rotationZ = el.rotationDeg
                        scaleX = animScale * (if (el.flipH) -1f else 1f)
                        scaleY = animScale * (if (el.flipV) -1f else 1f)
                        translationY = animTranslateY
                        shadowElevation = if (el.shadowEnabled) 10f else 0f
                        compositingStrategy = CompositingStrategy.Auto
                    }
                    .alpha((el.opacity * animAlpha).coerceIn(0f, 1f))
                    .let { m ->
                        val isActiveFindEl = activeFindElementId != null && el.id == activeFindElementId
                        val hasFindHit = findCompiled is CompiledPattern.Valid && SearchEngine.findRanges(el.text, findCompiled).isNotEmpty()
                        when {
                            isSelected -> {
                                val borderColor = if (el.locked) Color(0xFFFACC15) else OfficeTokens.SlideOrange
                                m.border(2.dp, borderColor, RoundedCornerShape(6.dp))
                            }
                            isActiveFindEl -> m.border(2.dp, OfficeTokens.FolderAmber, RoundedCornerShape(6.dp))
                            hasFindHit -> m.border(1.5.dp, OfficeTokens.FolderAmber.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                            else -> m
                        }
                    }
                    .let { m ->
                        when {
                            interactive -> {
                                val clickMod = m.clickable { onSelectElement(el.id) }
                                if (el.locked) clickMod
                                else clickMod.pointerInput(el.id, canvasWpx, canvasHpx) {
                                    detectDragGestures(
                                        onDragStart = { onSelectElement(el.id) },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetX += dragAmount.x
                                            dragOffsetY += dragAmount.y
                                        },
                                        onDragEnd = {
                                            val finalX = ((el.x * canvasWpx + dragOffsetX) / canvasWpx).coerceIn(0f, 1f - el.width)
                                            val finalY = ((el.y * canvasHpx + dragOffsetY) / canvasHpx).coerceIn(0f, 1f - el.height)
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                            onMoveElement(el.id, finalX, finalY)
                                        }
                                    )
                                }
                            }
                            onActionLinkJump != null && el.actionSlideIndex != null -> {
                                m.clickable { onActionLinkJump(el.actionSlideIndex) }
                            }
                            else -> m
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                SlideElementContent(el = el, theme = theme, scaleFontFactor = scaleFontFactor, findCompiled = findCompiled)

                // Subtle lock / hyperlink indicator badges when selected in editor mode
                if (isSelected && (el.locked || el.actionSlideIndex != null)) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (el.locked) {
                            Icon(Icons.Default.Lock, contentDescription = "Locked", tint = Color(0xFFFACC15), modifier = Modifier.size(10.dp))
                        }
                        if (el.actionSlideIndex != null) {
                            Icon(Icons.Default.Link, contentDescription = "Action Link", tint = OfficeTokens.AccentCyan, modifier = Modifier.size(10.dp))
                        }
                    }
                }
            }
        }

        // Optional Deck Footer & Date label (bottom-left)
        val combinedFooter = remember(footerText, showDateFooter, todayLabel) {
            listOfNotNull(
                footerText.takeIf { it.isNotBlank() },
                todayLabel.takeIf { showDateFooter }
            ).joinToString(" • ")
        }
        if (combinedFooter.isNotBlank() && scaleFontFactor >= 0.45f) {
            Text(
                text = combinedFooter,
                fontSize = (9f * scaleFontFactor).coerceAtLeast(6f).sp,
                color = OfficeTokens.parseHexColor(theme.bodyHex, Color.White).copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        // Slide Number Footer badge (bottom-right)
        if (slide.showSlideNumber && slideNumberDisplay != null) {
            Text(
                text = "$slideNumberDisplay",
                fontSize = (10f * scaleFontFactor).coerceAtLeast(6f).sp,
                fontWeight = FontWeight.Bold,
                color = OfficeTokens.parseHexColor(theme.bodyHex, Color.White).copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

// Draws the visual interior of a single SlideElement (Shape vector, Text/WordArt, Image, Table, or Bar/Line/Pie Chart)
@Composable
private fun SlideElementContent(
    el: SlideElement,
    theme: SlideThemePreset,
    scaleFontFactor: Float,
    findCompiled: CompiledPattern = CompiledPattern.Empty
) {
    val fill = OfficeTokens.parseHexColor(el.fillColorHex, Color.Transparent)
    val borderCol = OfficeTokens.parseHexColor(el.borderColorHex, Color.Transparent)
    val textCol = OfficeTokens.parseHexColor(el.textColorHex, OfficeTokens.parseHexColor(theme.bodyHex, Color.White))
    val scaledSp = (el.fontSizeSp * scaleFontFactor).coerceAtLeast(5f).sp

    when (el.kind) {
        SlideElementKind.IMAGE -> {
            if (!el.imageUri.isNullOrBlank()) {
                AsyncImage(
                    model = el.imageUri,
                    contentDescription = el.text.ifBlank { "Slide image" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                )
            }
        }
        SlideElementKind.TABLE -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (fill == Color.Transparent) Color.Black.copy(alpha = 0.25f) else fill, RoundedCornerShape(6.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
            ) {
                el.tableRows.forEachIndexed { rIdx, row ->
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        row.forEach { cell ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .border(0.5.dp, Color.White.copy(alpha = 0.2f))
                                    .background(if (rIdx == 0) OfficeTokens.SlideOrange.copy(alpha = 0.28f) else Color.Transparent)
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cell,
                                    color = textCol,
                                    fontSize = (10f * scaleFontFactor).coerceAtLeast(4f).sp,
                                    fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
        SlideElementKind.CHART -> {
            val values = el.chartValues.ifEmpty { listOf(20.0, 45.0, 35.0, 75.0) }
            val labels = el.chartLabels.ifEmpty { listOf("Q1", "Q2", "Q3", "Q4") }
            val palette = listOf(OfficeTokens.AccentCyan, OfficeTokens.SheetGreen, OfficeTokens.SlideOrange, OfficeTokens.AccentViolet, Color(0xFFFACC15))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (fill == Color.Transparent) Color.Black.copy(alpha = 0.25f) else fill)
                    .padding(8.dp)
            ) {
                if (el.text.isNotBlank()) {
                    Text(el.text, color = textCol, fontSize = (11f * scaleFontFactor).coerceAtLeast(5f).sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Canvas(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp)) {
                    when (el.chartKind) {
                        ChartKind.BAR -> {
                            val maxV = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                            val slot = size.width / values.size
                            val bw = slot * 0.56f
                            values.forEachIndexed { idx, v ->
                                val h = (v / maxV).toFloat().coerceAtLeast(0.02f) * size.height * 0.88f
                                drawRoundRect(
                                    color = palette[idx % palette.size],
                                    topLeft = Offset(idx * slot + (slot - bw) / 2f, size.height - h),
                                    size = Size(bw, h),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                        }
                        ChartKind.LINE -> {
                            val maxV = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                            val minV = (values.minOrNull() ?: 0.0).coerceAtMost(0.0)
                            val span = (maxV - minV).coerceAtLeast(1.0)
                            val stepX = if (values.size > 1) size.width / (values.size - 1) else size.width / 2f
                            val pts = values.mapIndexed { idx, v ->
                                val x = if (values.size > 1) idx * stepX else size.width / 2f
                                val y = size.height - (((v - minV) / span).toFloat() * size.height * 0.84f) - size.height * 0.08f
                                Offset(x, y)
                            }
                            if (pts.size > 1) {
                                val linePath = Path().apply {
                                    pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                                }
                                drawPath(linePath, color = OfficeTokens.AccentCyan, style = Stroke(width = 4f, cap = StrokeCap.Round))
                            }
                            pts.forEachIndexed { idx, p ->
                                drawCircle(color = palette[idx % palette.size], radius = 6f, center = p)
                            }
                        }
                        ChartKind.PIE -> {
                            val sum = values.sumOf { it.coerceAtLeast(0.0) }.coerceAtLeast(1.0)
                            val diameter = minOf(size.width, size.height) * 0.9f
                            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                            var startAngle = -90f
                            values.forEachIndexed { idx, v ->
                                val sweep = ((v.coerceAtLeast(0.0) / sum) * 360.0).toFloat()
                                drawArc(
                                    color = palette[idx % palette.size],
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                    topLeft = topLeft,
                                    size = Size(diameter, diameter)
                                )
                                startAngle += sweep
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    labels.take(values.size).forEachIndexed { idx, lbl ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (el.chartKind == ChartKind.PIE) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(palette[idx % palette.size]))
                            }
                            Text(lbl, color = textCol.copy(alpha = 0.85f), fontSize = (8.5f * scaleFontFactor).coerceAtLeast(4f).sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        SlideElementKind.SHAPE, SlideElementKind.TEXT -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (el.kind == SlideElementKind.SHAPE) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val effectiveFill = if (fill == Color.Transparent) OfficeTokens.SlideOrange.copy(alpha = 0.28f) else fill
                        when (el.shapeKind) {
                            ShapeKind.RECTANGLE -> {
                                drawRect(color = effectiveFill)
                                if (borderCol != Color.Transparent) drawRect(color = borderCol, style = Stroke(3f))
                            }
                            ShapeKind.ROUNDED_RECT, ShapeKind.CALLOUT -> {
                                drawRoundRect(color = effectiveFill, cornerRadius = CornerRadius(20f, 20f))
                                if (borderCol != Color.Transparent) drawRoundRect(color = borderCol, cornerRadius = CornerRadius(20f, 20f), style = Stroke(3f))
                            }
                            ShapeKind.OVAL -> {
                                drawOval(color = effectiveFill)
                                if (borderCol != Color.Transparent) drawOval(color = borderCol, style = Stroke(3f))
                            }
                            ShapeKind.TRIANGLE -> {
                                val p = Path().apply {
                                    moveTo(size.width / 2f, 0f)
                                    lineTo(size.width, size.height)
                                    lineTo(0f, size.height)
                                    close()
                                }
                                drawPath(p, color = effectiveFill)
                            }
                            ShapeKind.DIAMOND -> {
                                val p = Path().apply {
                                    moveTo(size.width / 2f, 0f)
                                    lineTo(size.width, size.height / 2f)
                                    lineTo(size.width / 2f, size.height)
                                    lineTo(0f, size.height / 2f)
                                    close()
                                }
                                drawPath(p, color = effectiveFill)
                            }
                            ShapeKind.ARROW -> {
                                val p = Path().apply {
                                    moveTo(0f, size.height * 0.30f)
                                    lineTo(size.width * 0.65f, size.height * 0.30f)
                                    lineTo(size.width * 0.65f, 0f)
                                    lineTo(size.width, size.height * 0.50f)
                                    lineTo(size.width * 0.65f, size.height)
                                    lineTo(size.width * 0.65f, size.height * 0.70f)
                                    lineTo(0f, size.height * 0.70f)
                                    close()
                                }
                                drawPath(p, color = effectiveFill)
                            }
                            ShapeKind.STAR -> {
                                val p = Path()
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val outerR = minOf(cx, cy)
                                val innerR = outerR * 0.45f
                                for (i in 0 until 10) {
                                    val r = if (i % 2 == 0) outerR else innerR
                                    val angle = Math.toRadians((i * 36 - 90).toDouble())
                                    val px = cx + (r * cos(angle)).toFloat()
                                    val py = cy + (r * sin(angle)).toFloat()
                                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                                }
                                p.close()
                                drawPath(p, color = effectiveFill)
                            }
                        }
                    }
                } else if (fill != Color.Transparent) {
                    Box(modifier = Modifier.fillMaxSize().background(fill, RoundedCornerShape(8.dp)))
                }

                if (el.text.isNotBlank()) {
                    val combinedDeco = when {
                        el.underline && el.strikethrough -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                        el.underline -> TextDecoration.Underline
                        el.strikethrough -> TextDecoration.LineThrough
                        else -> TextDecoration.None
                    }
                    val wordArtStyle = if (el.isWordArt) {
                        val accent = OfficeTokens.parseHexColor(theme.accentHex, OfficeTokens.SlideOrange)
                        TextStyle(
                            brush = Brush.horizontalGradient(listOf(textCol, accent, OfficeTokens.AccentCyan)),
                            shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), offset = Offset(3f, 4f), blurRadius = 6f),
                            letterSpacing = 1.2.sp
                        )
                    } else if (el.shadowEnabled) {
                        TextStyle(shadow = Shadow(color = Color.Black.copy(alpha = 0.5f), offset = Offset(2f, 3f), blurRadius = 4f))
                    } else {
                        TextStyle.Default
                    }

                    val renderedText = remember(el.text, findCompiled, textCol) {
                        if (findCompiled is CompiledPattern.Valid) {
                            SearchEngine.buildHighlightedString(
                                text = el.text,
                                compiled = findCompiled,
                                highlightBg = OfficeTokens.FolderAmber.copy(alpha = 0.52f),
                                highlightInk = Color(0xFF0F172A)
                            )
                        } else null
                    }

                    if (renderedText != null && !el.isWordArt) {
                        Text(
                            text = renderedText,
                            color = textCol,
                            style = wordArtStyle,
                            fontFamily = OfficeTokens.resolveFontFamily(el.fontFamily),
                            fontSize = scaledSp,
                            lineHeight = (el.fontSizeSp * scaleFontFactor * 1.25f).coerceAtLeast(6f).sp,
                            fontWeight = if (el.bold) FontWeight.ExtraBold else FontWeight.Normal,
                            fontStyle = if (el.italic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = combinedDeco,
                            textAlign = when (el.align) {
                                HorizontalAlign.CENTER -> TextAlign.Center
                                HorizontalAlign.RIGHT -> TextAlign.End
                                else -> TextAlign.Start
                            },
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    } else {
                        Text(
                            text = el.text,
                            color = if (el.isWordArt) Color.Unspecified else textCol,
                            style = wordArtStyle,
                            fontFamily = OfficeTokens.resolveFontFamily(el.fontFamily),
                            fontSize = scaledSp,
                            lineHeight = (el.fontSizeSp * scaleFontFactor * 1.25f).coerceAtLeast(6f).sp,
                            fontWeight = if (el.bold || el.isWordArt) FontWeight.ExtraBold else FontWeight.Normal,
                            fontStyle = if (el.italic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = combinedDeco,
                            textAlign = when (el.align) {
                                HorizontalAlign.CENTER -> TextAlign.Center
                                HorizontalAlign.RIGHT -> TextAlign.End
                                else -> TextAlign.Start
                            },
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

// Full-screen Desktop PowerPoint Presenter Mode with Slide Transitions, Element Animations,
// Hidden Slide Skipping, Clickable Action Links, Blackout/Whiteout Screen, Live Timer,
// Auto-Play, Laser Pointer, Freehand Pen Annotation & Speaker Notes
@Composable
fun SlideshowPresenterOverlay(
    deck: SlideDeck,
    startSlideIndex: Int,
    initialAutoPlay: Boolean = false,
    onExit: () -> Unit
) {
    // Respect hidden slides during presentation unless every single slide is hidden
    val visibleSlideIndices = remember(deck.slides) {
        deck.slides.indices.filter { !deck.slides[it].isHidden }.ifEmpty { deck.slides.indices.toList() }
    }
    val initialVisiblePos = remember(startSlideIndex, visibleSlideIndices) {
        visibleSlideIndices.indexOf(startSlideIndex).takeIf { it >= 0 }
            ?: visibleSlideIndices.indexOfFirst { it >= startSlideIndex }.takeIf { it >= 0 }
            ?: 0
    }

    var visiblePos by remember { mutableIntStateOf(initialVisiblePos) }
    val currentSlideDeckIdx = visibleSlideIndices.getOrElse(visiblePos) { 0 }

    var showNotes by remember { mutableStateOf(false) }
    var autoPlay by remember { mutableStateOf(initialAutoPlay) }
    var penMode by remember { mutableStateOf(false) }
    var screenBlankMode by remember { mutableIntStateOf(0) } // 0 = Normal, 1 = Blackout, 2 = Whiteout
    var laserPoint by remember { mutableStateOf<Offset?>(null) }
    val inkStrokes = remember(currentSlideDeckIdx) { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    val theme = SlideThemes.byId(deck.themeId)

    // Live Presenter Timer (mm:ss)
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSec++
        }
    }

    // Optional Auto-Play advance every 5 seconds
    LaunchedEffect(autoPlay, visiblePos) {
        if (autoPlay && visiblePos < visibleSlideIndices.lastIndex) {
            delay(5000L)
            visiblePos++
        } else if (autoPlay && visiblePos >= visibleSlideIndices.lastIndex) {
            autoPlay = false
        }
    }

    BackHandler { onExit() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(penMode, currentSlideDeckIdx, screenBlankMode) {
                if (screenBlankMode == 0) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            if (penMode) activeStroke = listOf(pos)
                            else laserPoint = pos
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            if (penMode) activeStroke = activeStroke + change.position
                            else laserPoint = change.position
                        },
                        onDragEnd = {
                            if (penMode && activeStroke.size > 1) {
                                inkStrokes.add(activeStroke)
                            }
                            activeStroke = emptyList()
                            laserPoint = null
                        },
                        onDragCancel = {
                            activeStroke = emptyList()
                            laserPoint = null
                        }
                    )
                }
            }
    ) {
        // Animated Slide Transition Renderer
        val currentSlide = deck.slides.getOrElse(currentSlideDeckIdx) { SlidePage() }
        val dur = currentSlide.transitionDurationMs.coerceIn(150, 1200)
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = currentSlideDeckIdx,
                transitionSpec = {
                    when (currentSlide.transition) {
                        SlideTransition.SLIDE -> (slideInHorizontally(tween(dur)) { it } + fadeIn())
                            .togetherWith(slideOutHorizontally(tween(dur)) { -it } + fadeOut())
                        SlideTransition.ZOOM -> (scaleIn(tween(dur), initialScale = 0.85f) + fadeIn())
                            .togetherWith(scaleOut(tween(dur), targetScale = 1.1f) + fadeOut())
                        SlideTransition.FLIP -> (slideInVertically(tween(dur)) { it / 2 } + fadeIn())
                            .togetherWith(slideOutVertically(tween(dur)) { -it / 2 } + fadeOut())
                        SlideTransition.NONE -> EnterTransition.None togetherWith ExitTransition.None
                        SlideTransition.FADE -> fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                    }
                },
                label = "slideshow_transition"
            ) { idx ->
                val slidePage = deck.slides.getOrElse(idx) { SlidePage() }
                SlideSurfaceCanvas(
                    slide = slidePage,
                    theme = theme,
                    selectedElementId = null,
                    interactive = false,
                    aspectRatio = deck.aspectRatio.ratio,
                    scaleFontFactor = 1.05f,
                    slideNumberDisplay = idx + 1,
                    footerText = deck.footerText,
                    showDateFooter = deck.showDateFooter,
                    playEntranceAnimations = true,
                    modifier = Modifier.fillMaxWidth(),
                    onActionLinkJump = { targetDeckIdx ->
                        val nextPos = visibleSlideIndices.indexOf(targetDeckIdx)
                        if (nextPos >= 0) visiblePos = nextPos
                    }
                )
            }
        }

        // Freehand Presenter Pen Annotations & Laser Pointer Overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val allStrokes = if (activeStroke.size > 1) inkStrokes + listOf(activeStroke) else inkStrokes
            allStrokes.forEach { pts ->
                val path = Path().apply {
                    pts.forEachIndexed { idx, offset ->
                        if (idx == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                    }
                }
                drawPath(path, color = Color(0xFFFACC15), style = Stroke(width = 7f, cap = StrokeCap.Round))
            }
            laserPoint?.let { p ->
                drawCircle(color = Color.Red.copy(alpha = 0.25f), radius = 34f, center = p)
                drawCircle(color = Color.Red, radius = 12f, center = p)
            }
        }

        // Optional Desktop PowerPoint Blackout (B) / Whiteout (W) Pause Screen
        if (screenBlankMode != 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (screenBlankMode == 1) Color.Black else Color.White)
                    .clickable { screenBlankMode = 0 },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (screenBlankMode == 1) "Screen Blacked Out • Tap to Resume" else "Whiteboard Screen • Tap to Resume",
                    color = if (screenBlankMode == 1) Color.White.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.4f),
                    fontSize = 12.sp
                )
            }
        }

        // Top Presenter Controls with Live Timer, Pen/Laser, Black/White Screen, AutoPlay, Notes & Exit
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = Color.Black.copy(alpha = 0.72f), shape = CircleShape) {
                val mins = elapsedSec / 60
                val secs = elapsedSec % 60
                Text(
                    text = "${visiblePos + 1}/${visibleSlideIndices.size} • %02d:%02d • %s".format(mins, secs, if (penMode) "Pen" else "Laser"),
                    color = Color.White,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Row {
                IconButton(onClick = { penMode = !penMode }) {
                    Icon(
                        if (penMode) Icons.Default.Draw else Icons.Default.RadioButtonChecked,
                        contentDescription = "Toggle Pen or Laser Pointer",
                        tint = if (penMode) Color(0xFFFACC15) else Color.White
                    )
                }
                if (inkStrokes.isNotEmpty()) {
                    IconButton(onClick = { inkStrokes.clear() }) {
                        Icon(Icons.Default.CleaningServices, contentDescription = "Clear Pen Ink", tint = Color.White)
                    }
                }
                IconButton(onClick = { screenBlankMode = (screenBlankMode + 1) % 3 }) {
                    Icon(
                        Icons.Default.DesktopAccessDisabled,
                        contentDescription = "Cycle Blackout or Whiteout Screen",
                        tint = if (screenBlankMode != 0) OfficeTokens.AccentCyan else Color.White
                    )
                }
                IconButton(onClick = { autoPlay = !autoPlay }) {
                    Icon(
                        if (autoPlay) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                        contentDescription = "Toggle Auto-Play",
                        tint = if (autoPlay) OfficeTokens.SheetGreen else Color.White
                    )
                }
                IconButton(onClick = { showNotes = !showNotes }) {
                    Icon(Icons.AutoMirrored.Filled.SpeakerNotes, contentDescription = "Toggle Speaker Notes", tint = if (showNotes) OfficeTokens.SlideOrange else Color.White)
                }
                IconButton(onClick = onExit) {
                    Icon(Icons.Default.Close, contentDescription = "Exit Slideshow", tint = Color.White)
                }
            }
        }

        // Optional Speaker Notes Drawer + Previous / Next Thumb Controls
        Column(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showNotes) {
                Surface(color = Color(0xDD111827), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = currentSlide.speakerNotes.ifBlank { "No speaker notes for this slide." },
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    enabled = visiblePos > 0,
                    onClick = { if (visiblePos > 0) visiblePos-- }
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Slide")
                    Spacer(Modifier.width(6.dp))
                    Text("Prev")
                }
                FilledTonalButton(
                    enabled = visiblePos < visibleSlideIndices.lastIndex,
                    onClick = { if (visiblePos < visibleSlideIndices.lastIndex) visiblePos++ }
                ) {
                    Text("Next")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Slide")
                }
            }
        }
    }
}
