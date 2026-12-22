package shree.office.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import shree.office.ui.theme.LocalCrystalTheme

// Declarative option item inside a crisp desktop-grade contextual popover
data class BubbleOption(
    val label: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val glyph: String? = null,
    val colorDot: Color? = null,
    val selected: Boolean = false,
    val accent: Color? = null,
    val onClick: () -> Unit
)

enum class BubbleDirection { AUTO, ROLL_UP, ROLL_DOWN }

// Desktop MS Office-style popover layouts:
// - COMPACT_LIST: sleek single-column icon + label list (e.g., Number Formats, Sort, Case)
// - ICON_GRID: compact 3-column icon tile matrix (e.g., Cell Borders, Font Sizes, Quick Styles)
// - ICON_STRIP: compact single-row icon strip (e.g., Vertical Alignment, Text Orientation, Columns)
enum class BubbleLayoutMode { COMPACT_LIST, ICON_GRID, ICON_STRIP }

private class DynamicBubblePositionProvider(
    private val preferredDirection: BubbleDirection,
    private val marginPx: Int,
    private val onResolvedAbove: (Boolean) -> Unit
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val spaceAbove = anchorBounds.top - marginPx
        val spaceBelow = windowSize.height - anchorBounds.bottom - marginPx
        val placeAbove = when (preferredDirection) {
            BubbleDirection.ROLL_UP -> spaceAbove >= popupContentSize.height || spaceAbove >= spaceBelow
            BubbleDirection.ROLL_DOWN -> !(spaceBelow >= popupContentSize.height || spaceBelow >= spaceAbove)
            BubbleDirection.AUTO -> {
                val anchorInBottomHalf = anchorBounds.top > windowSize.height / 2
                if (anchorInBottomHalf) spaceAbove >= popupContentSize.height.coerceAtMost(spaceAbove + 40) || spaceAbove >= spaceBelow
                else spaceBelow < popupContentSize.height && spaceAbove > spaceBelow
            }
        }
        onResolvedAbove(placeAbove)

        val desiredX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
        val clampedX = desiredX.coerceIn(marginPx, (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx))

        val desiredY = if (placeAbove) {
            (anchorBounds.top - popupContentSize.height - marginPx / 2).coerceAtLeast(marginPx)
        } else {
            (anchorBounds.bottom + marginPx / 2).coerceAtMost((windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx))
        }
        return IntOffset(clampedX, desiredY)
    }
}

// High-contrast, crisp, opaque desktop-style contextual popover anchored right at the clicked control.
// Automatically rolls UP or DOWN depending on viewport space with smooth spring physics and ZERO background text bleed-through.
@Composable
fun ContextualBubbleMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    options: List<BubbleOption>,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    direction: BubbleDirection = BubbleDirection.AUTO,
    layoutMode: BubbleLayoutMode = BubbleLayoutMode.COMPACT_LIST
) {
    if (!expanded || options.isEmpty()) return

    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val density = LocalDensity.current
    val marginPx = with(density) { 8.dp.roundToPx() }
    var placedAbove by remember { mutableStateOf(direction != BubbleDirection.ROLL_DOWN) }

    val transitionState = remember {
        MutableTransitionState(false).apply { targetState = true }
    }

    val provider = remember(direction, marginPx) {
        DynamicBubblePositionProvider(direction, marginPx) { isAbove ->
            if (placedAbove != isAbove) placedAbove = isAbove
        }
    }

    val crystal = LocalCrystalTheme.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    val springEnabled = LocalSpringMotionEnabled.current
    val transparencyPct = LocalOverlayTransparencyPct.current
    val highContrastText = LocalHighContrastOverlayText.current
    val overlayAlpha = overlaySurfaceAlpha(transparencyPct)
    val resolvedAccent = shree.office.ui.theme.rememberAdaptiveAccent(accentColor)
    val cardBg = if (glassEnabled) {
        crystal.glassPopoverBg.copy(alpha = overlayAlpha)
    } else {
        crystal.popoverBg.copy(alpha = (overlayAlpha + 0.08f).coerceAtMost(0.98f))
    }
    val tileBg = if (isDark) Color.White.copy(alpha = if (highContrastText) 0.14f else 0.09f) else Color(0xFF0F172A).copy(alpha = if (highContrastText) 0.09f else 0.055f)
    val rimColor = if (glassEnabled) crystal.glassRimColor else crystal.hairlineBorder.copy(alpha = if (isDark) 0.85f else 0.75f)
    val shape = RoundedCornerShape(18.dp)

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = if (springEnabled) {
                scaleIn(
                    animationSpec = MotionTokens.PressScaleSpring,
                    initialScale = 0.95f,
                    transformOrigin = TransformOrigin(0.5f, if (placedAbove) 1f else 0f)
                ) + slideInVertically(
                    animationSpec = MotionTokens.RibbonSlideSpring,
                    initialOffsetY = { if (placedAbove) it / 8 else -it / 8 }
                ) + fadeIn(animationSpec = MotionTokens.RibbonFadeSpring)
            } else {
                fadeIn(animationSpec = tween(90))
            },
            exit = scaleOut(animationSpec = tween(100), targetScale = 0.95f) +
                slideOutVertically(animationSpec = tween(100)) { if (placedAbove) it / 8 else -it / 8 } +
                fadeOut(animationSpec = tween(90)),
            modifier = Modifier.gpuAcceleratedLayer()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (!placedAbove) {
                    BubblePointerTail(pointUp = true, fill = cardBg, stroke = rimColor)
                }

                Column(
                    modifier = Modifier
                        .shadow(elevation = 14.dp, shape = shape, clip = false)
                        .clip(shape)
                        .background(cardBg)
                        .then(
                            if (glassEnabled) {
                                Modifier
                                    .background(crystal.cardGradient)
                                    .border(1.dp, crystal.specularRim, shape)
                            } else {
                                Modifier.border(1.1.dp, rimColor, shape)
                            }
                        )
                        .padding(
                            horizontal = if (layoutMode == BubbleLayoutMode.COMPACT_LIST) 0.dp else 6.dp,
                            vertical = if (layoutMode == BubbleLayoutMode.COMPACT_LIST) 4.dp else 6.dp
                        )
                        .then(
                            when (layoutMode) {
                                BubbleLayoutMode.ICON_STRIP -> Modifier.widthIn(min = 140.dp, max = 264.dp)
                                BubbleLayoutMode.ICON_GRID -> Modifier.width(214.dp)
                                BubbleLayoutMode.COMPACT_LIST -> Modifier.widthIn(min = 156.dp, max = 228.dp).heightIn(max = 268.dp)
                            }
                        )
                ) {
                    if (glassEnabled) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .height(1.dp)
                                .background(crystal.glossTopHighlight)
                        )
                    }
                    if (!title.isNullOrBlank()) {
                        val headerShadow = overlayTextShadow(isDark, transparencyPct, highContrastText)
                        Text(
                            text = title.uppercase(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.65.sp,
                            color = resolvedAccent,
                            style = LocalTextStyle.current.copy(shadow = headerShadow),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(
                                horizontal = if (layoutMode == BubbleLayoutMode.COMPACT_LIST) 12.dp else 4.dp,
                                vertical = 3.dp
                            )
                        )
                        if (layoutMode == BubbleLayoutMode.COMPACT_LIST) {
                            HorizontalDivider(thickness = 0.6.dp, color = colors.outline.copy(alpha = 0.25f))
                        } else {
                            Spacer(Modifier.height(4.dp))
                        }
                    }

                    when (layoutMode) {
                        BubbleLayoutMode.ICON_STRIP -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                options.forEach { opt ->
                                    CompactIconBubbleTile(
                                        opt = opt,
                                        defaultAccent = accentColor,
                                        baseTileBg = tileBg,
                                        modifier = Modifier.widthIn(min = 52.dp).weight(1f, fill = false),
                                        onDismiss = onDismissRequest
                                    )
                                }
                            }
                        }

                        BubbleLayoutMode.ICON_GRID -> {
                            val cols = if (options.size <= 4) 2 else 3
                            Column(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 250.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                options.chunked(cols).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        rowItems.forEach { opt ->
                                            CompactIconBubbleTile(
                                                opt = opt,
                                                defaultAccent = accentColor,
                                                baseTileBg = tileBg,
                                                modifier = Modifier.weight(1f),
                                                onDismiss = onDismissRequest
                                            )
                                        }
                                        repeat(cols - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        BubbleLayoutMode.COMPACT_LIST -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                            ) {
                                options.forEachIndexed { idx, opt ->
                                    val rowAccent = shree.office.ui.theme.rememberAdaptiveAccent(opt.accent ?: accentColor)
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = colors.outline.copy(alpha = 0.14f),
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .springPressScale()
                                            .background(if (opt.selected) rowAccent.copy(alpha = 0.18f) else Color.Transparent)
                                            .clickable {
                                                opt.onClick()
                                                onDismissRequest()
                                            }
                                            .padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        BubbleLeadingVisual(opt, rowAccent, sizeDp = 16)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = opt.label,
                                                fontSize = 12.sp,
                                                fontWeight = if (opt.selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (opt.selected) rowAccent else colors.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!opt.subtitle.isNullOrBlank()) {
                                                Text(
                                                    text = opt.subtitle,
                                                    fontSize = 9.5.sp,
                                                    color = colors.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (opt.selected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = rowAccent,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (placedAbove) {
                    BubblePointerTail(pointUp = false, fill = cardBg, stroke = rimColor)
                }
            }
        }
    }
}

@Composable
private fun CompactIconBubbleTile(
    opt: BubbleOption,
    defaultAccent: Color,
    baseTileBg: Color,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val itemAccent = opt.accent ?: defaultAccent
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .springPressScale()
            .clip(RoundedCornerShape(12.dp))
            .background(if (opt.selected) itemAccent.copy(alpha = 0.22f) else baseTileBg)
            .border(
                width = if (opt.selected) 1.3.dp else 0.7.dp,
                color = if (opt.selected) itemAccent else colors.outline.copy(alpha = 0.28f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable {
                opt.onClick()
                onDismiss()
            }
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BubbleLeadingVisual(opt, itemAccent, sizeDp = 19)
        Spacer(Modifier.height(3.dp))
        Text(
            text = opt.label,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            fontWeight = if (opt.selected) FontWeight.Bold else FontWeight.Medium,
            color = if (opt.selected) itemAccent else colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BubbleLeadingVisual(opt: BubbleOption, rowAccent: Color, sizeDp: Int) {
    val colors = MaterialTheme.colorScheme
    when {
        opt.colorDot != null -> {
            Box(
                modifier = Modifier
                    .size(sizeDp.dp)
                    .clip(CircleShape)
                    .background(if (opt.colorDot == Color.Transparent) colors.surfaceVariant else opt.colorDot)
                    .border(1.dp, colors.outline.copy(alpha = 0.65f), CircleShape)
            )
        }
        opt.icon != null -> {
            Icon(
                imageVector = opt.icon,
                contentDescription = opt.label,
                tint = if (opt.selected) rowAccent else colors.onSurface,
                modifier = Modifier.size(sizeDp.dp)
            )
        }
        !opt.glyph.isNullOrBlank() -> {
            Text(
                text = opt.glyph,
                fontSize = if (sizeDp >= 18) 13.sp else 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (opt.selected) rowAccent else colors.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BubblePointerTail(pointUp: Boolean, fill: Color, stroke: Color) {
    Canvas(modifier = Modifier.width(14.dp).height(6.dp)) {
        val path = Path().apply {
            if (pointUp) {
                moveTo(0f, size.height)
                lineTo(size.width / 2f, 0f)
                lineTo(size.width, size.height)
            } else {
                moveTo(0f, 0f)
                lineTo(size.width / 2f, size.height)
                lineTo(size.width, 0f)
            }
            close()
        }
        drawPath(path, color = fill)
        drawLine(
            color = stroke,
            start = androidx.compose.ui.geometry.Offset(0f, if (pointUp) size.height else 0f),
            end = androidx.compose.ui.geometry.Offset(size.width / 2f, if (pointUp) 0f else size.height),
            strokeWidth = 1.6f
        )
        drawLine(
            color = stroke,
            start = androidx.compose.ui.geometry.Offset(size.width, if (pointUp) size.height else 0f),
            end = androidx.compose.ui.geometry.Offset(size.width / 2f, if (pointUp) 0f else size.height),
            strokeWidth = 1.6f
        )
    }
}

// Reusable translucent Crystal Glass rounded popup shell replacing opaque DropdownMenus across workspaces
@Composable
fun CrystalFloatingPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    direction: BubbleDirection = BubbleDirection.AUTO,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return

    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val density = LocalDensity.current
    val marginPx = with(density) { 8.dp.roundToPx() }
    var placedAbove by remember { mutableStateOf(direction != BubbleDirection.ROLL_DOWN) }

    val transitionState = remember {
        MutableTransitionState(false).apply { targetState = true }
    }

    val provider = remember(direction, marginPx) {
        DynamicBubblePositionProvider(direction, marginPx) { isAbove ->
            if (placedAbove != isAbove) placedAbove = isAbove
        }
    }

    val crystal = LocalCrystalTheme.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    val springEnabled = LocalSpringMotionEnabled.current
    val transparencyPct = LocalOverlayTransparencyPct.current
    val overlayAlpha = overlaySurfaceAlpha(transparencyPct)
    val cardBg = if (glassEnabled) {
        crystal.glassPopoverBg.copy(alpha = overlayAlpha)
    } else {
        crystal.popoverBg.copy(alpha = (overlayAlpha + 0.08f).coerceAtMost(0.98f))
    }
    val rimColor = if (glassEnabled) crystal.glassRimColor else crystal.hairlineBorder.copy(alpha = if (isDark) 0.85f else 0.75f)

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = if (springEnabled) {
                scaleIn(
                    animationSpec = MotionTokens.PressScaleSpring,
                    initialScale = 0.95f,
                    transformOrigin = TransformOrigin(0.5f, if (placedAbove) 1f else 0f)
                ) + slideInVertically(
                    animationSpec = MotionTokens.RibbonSlideSpring,
                    initialOffsetY = { if (placedAbove) it / 8 else -it / 8 }
                ) + fadeIn(animationSpec = MotionTokens.RibbonFadeSpring)
            } else {
                fadeIn(animationSpec = tween(90))
            },
            exit = scaleOut(animationSpec = tween(100), targetScale = 0.95f) +
                slideOutVertically(animationSpec = tween(100)) { if (placedAbove) it / 8 else -it / 8 } +
                fadeOut(animationSpec = tween(90)),
            modifier = Modifier.gpuAcceleratedLayer()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 132.dp, max = 256.dp)
                    .heightIn(max = 360.dp)
                    .shadow(elevation = 14.dp, shape = shape, clip = false)
                    .clip(shape)
                    .background(cardBg)
                    .then(
                        if (glassEnabled) {
                            Modifier
                                .background(crystal.cardGradient)
                                .border(1.dp, crystal.specularRim, shape)
                        } else {
                            Modifier.border(1.dp, rimColor, shape)
                        }
                    )
                    .padding(vertical = 4.dp)
            ) {
                if (glassEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(1.dp)
                            .background(crystal.glossTopHighlight)
                    )
                }
                content()
            }
        }
    }
}

