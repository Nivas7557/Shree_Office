package shree.office.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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

// Declarative option row inside a dynamic contextual bubble / roll-up / roll-down popover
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

// Smart dynamic PopupPositionProvider:
// Automatically opens ABOVE the tapped control (roll-up bubble) when anchored near the bottom half of the screen,
// and BELOW the tapped control (roll-down bubble) when anchored near the top half, clamping horizontally to stay on-screen.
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

// Glossy translucent contextual speech-bubble popup anchored directly at the clicked control!
// Automatically rolls UP or rolls DOWN depending on screen space, with custom spring animation & pointer tail.
@Composable
fun ContextualBubbleMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    options: List<BubbleOption>,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    direction: BubbleDirection = BubbleDirection.AUTO
) {
    if (!expanded || options.isEmpty()) return

    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val density = LocalDensity.current
    val marginPx = with(density) { 10.dp.roundToPx() }
    var placedAbove by remember { mutableStateOf(direction != BubbleDirection.ROLL_DOWN) }

    val transitionState = remember {
        MutableTransitionState(false).apply { targetState = true }
    }

    val provider = remember(direction, marginPx) {
        DynamicBubblePositionProvider(direction, marginPx) { isAbove -> placedAbove = isAbove }
    }

    val bubbleBgBrush = remember(colors.surface, accentColor, isDark) {
        Brush.verticalGradient(
            listOf(
                colors.surface.copy(alpha = if (isDark) 0.92f else 0.96f),
                colors.surfaceVariant.copy(alpha = if (isDark) 0.94f else 0.97f)
            )
        )
    }
    val bubbleRimBrush = remember(accentColor, isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.30f else 0.85f),
                accentColor.copy(alpha = if (isDark) 0.52f else 0.42f)
            )
        )
    }

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = scaleIn(
                animationSpec = MotionTokens.FloatingPillSpring,
                initialScale = 0.86f,
                transformOrigin = TransformOrigin(0.5f, if (placedAbove) 1f else 0f)
            ) + slideInVertically(
                animationSpec = MotionTokens.RibbonSlideSpring,
                initialOffsetY = { if (placedAbove) it / 5 else -it / 5 }
            ) + fadeIn(animationSpec = MotionTokens.RibbonFadeSpring),
            exit = scaleOut(animationSpec = tween(110), targetScale = 0.92f) +
                slideOutVertically(animationSpec = tween(110)) { if (placedAbove) it / 6 else -it / 6 } +
                fadeOut(animationSpec = tween(100)),
            modifier = Modifier.gpuAcceleratedLayer()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Top speech-bubble pointer tail when rolled DOWN below a top control
                if (!placedAbove) {
                    BubblePointerTail(pointUp = true, fill = colors.surface.copy(alpha = 0.95f), stroke = accentColor.copy(alpha = 0.5f))
                }

                Column(
                    modifier = Modifier
                        .widthIn(min = 176.dp, max = 256.dp)
                        .heightIn(max = 290.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(bubbleBgBrush)
                        .border(1.1.dp, bubbleRimBrush, RoundedCornerShape(18.dp))
                        .padding(vertical = 6.dp)
                ) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            text = title.uppercase(),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = colors.outline.copy(alpha = 0.25f))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        options.forEachIndexed { idx, opt ->
                            val rowAccent = opt.accent ?: accentColor
                            if (idx > 0) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = colors.outline.copy(alpha = 0.16f),
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .background(if (opt.selected) rowAccent.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable {
                                        opt.onClick()
                                        onDismissRequest()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                when {
                                    opt.colorDot != null -> {
                                        Box(
                                            modifier = Modifier
                                                .size(15.dp)
                                                .clip(CircleShape)
                                                .background(if (opt.colorDot == Color.Transparent) colors.surfaceVariant else opt.colorDot)
                                                .border(1.dp, colors.outline.copy(alpha = 0.6f), CircleShape)
                                        )
                                    }
                                    opt.icon != null -> {
                                        Icon(
                                            imageVector = opt.icon,
                                            contentDescription = null,
                                            tint = if (opt.selected) rowAccent else colors.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    !opt.glyph.isNullOrBlank() -> {
                                        Text(
                                            text = opt.glyph,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (opt.selected) rowAccent else colors.onSurface,
                                            modifier = Modifier.widthIn(min = 18.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = opt.label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (opt.selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (opt.selected) rowAccent else colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!opt.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = opt.subtitle,
                                            fontSize = 10.sp,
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

                // Bottom speech-bubble pointer tail when rolled UP above a bottom ribbon/control
                if (placedAbove) {
                    BubblePointerTail(pointUp = false, fill = colors.surfaceVariant.copy(alpha = 0.95f), stroke = accentColor.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun BubblePointerTail(pointUp: Boolean, fill: Color, stroke: Color) {
    Canvas(modifier = Modifier.width(16.dp).height(7.dp)) {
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
