package shree.office.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

// Global user toggles controlling spring micro-animations, crystal translucent popups, overlay transparency (10..90%), contrast text, and Sheets tap-again quick menus
val LocalSpringMotionEnabled = compositionLocalOf { true }
val LocalGlassPopupsEnabled = compositionLocalOf { true }
val LocalTapAgainContextEnabled = compositionLocalOf { true }
val LocalOverlayTransparencyPct = compositionLocalOf { 22 }
val LocalHighContrastOverlayText = compositionLocalOf { true }

// Converts 10%..90% user transparency setting into surface alpha (0.90f down to 0.10f)
fun overlaySurfaceAlpha(transparencyPct: Int): Float =
    (1f - transparencyPct.coerceIn(10, 90) / 100f).coerceIn(0.10f, 0.90f)

// Crisp backdrop shadow keeping text legible when overlay transparency exposes underlying workspace content
fun overlayTextShadow(isDark: Boolean, transparencyPct: Int, highContrast: Boolean): Shadow? {
    if (!highContrast || transparencyPct < 20) return null
    val strength = ((transparencyPct - 15) / 75f).coerceIn(0.35f, 1f)
    return Shadow(
        color = if (isDark) Color.Black.copy(alpha = 0.72f + 0.25f * strength) else Color.White.copy(alpha = 0.80f + 0.18f * strength),
        offset = Offset(0f, 1.2f),
        blurRadius = 3.5f + 4.5f * strength
    )
}

// Boosts primary/secondary text ink toward crisp high-contrast ink as background transparency rises
fun overlayInkColor(
    baseColor: Color,
    isDark: Boolean,
    transparencyPct: Int,
    highContrast: Boolean,
    isSecondary: Boolean = false
): Color {
    if (!highContrast || transparencyPct < 25) return baseColor
    val t = ((transparencyPct - 20) / 60f).coerceIn(0f, 1f)
    val crispAnchor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF090D16)
    return if (isSecondary) lerp(baseColor, crispAnchor, 0.45f + 0.45f * t)
    else lerp(baseColor, crispAnchor, 0.55f + 0.45f * t)
}

// Keeps dense text capsules (chat bubbles/inputs) readable even at 90% outer window transparency
fun overlayInnerCapsuleAlpha(surfaceAlpha: Float, highContrast: Boolean): Float =
    if (highContrast) (surfaceAlpha + 0.34f).coerceIn(0.42f, 0.90f)
    else (surfaceAlpha + 0.14f).coerceIn(0.22f, 0.86f)

// Centralized spring physics and GPU-accelerated transitions for fluid 60/120Hz navigation and overlays
object MotionTokens {

    // Smooth critically-damped spring for floating roll-up menus and bottom dock sheets
    val RibbonSlideSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.84f,
        stiffness = 460f
    )

    val RibbonScaleSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.84f,
        stiffness = 480f
    )

    val RibbonFadeSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 500f
    )

    // Snappy spring for floating pills, FAB rotation, and active tab indicators
    val FloatingPillSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.78f,
        stiffness = 520f
    )

    // Tactile micro-interaction spring scaling pressed buttons smoothly from 0.95 -> 1.0 (zero haptics)
    val PressScaleSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 560f
    )

    // Smooth vertical expand/collapse spring for keyboard-aware bottom dock tucking
    val DockSizeSpring: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.90f,
        stiffness = 440f
    )

    // Shared-axis spring physics for top-level tab and sub-screen transitions
    val ScreenSlideSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.88f,
        stiffness = 400f
    )

    val ScreenScaleSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.88f,
        stiffness = 410f
    )

    // Hardware-accelerated GPU enter transition for roll-up ribbons & creation overlays
    fun rollupEnter(pivotY: Float = 1f, pivotX: Float = 0.5f): EnterTransition =
        slideInVertically(animationSpec = RibbonSlideSpring) { it / 4 } +
            scaleIn(
                animationSpec = RibbonScaleSpring,
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(pivotX, pivotY)
            ) +
            fadeIn(animationSpec = RibbonFadeSpring)

    // Fast clean GPU exit transition for roll-up ribbons & floating creation overlays
    fun rollupExit(pivotY: Float = 1f, pivotX: Float = 0.5f): ExitTransition =
        slideOutVertically(animationSpec = tween(150)) { it / 5 } +
            scaleOut(
                animationSpec = tween(150),
                targetScale = 0.94f,
                transformOrigin = TransformOrigin(pivotX, pivotY)
            ) +
            fadeOut(animationSpec = tween(115))

    // Hardware-accelerated spring enter/exit for floating pills and dock controls
    fun floatingPillEnter(): EnterTransition =
        scaleIn(animationSpec = FloatingPillSpring, initialScale = 0.88f) +
            fadeIn(animationSpec = RibbonFadeSpring)

    fun floatingPillExit(): ExitTransition =
        scaleOut(animationSpec = tween(120), targetScale = 0.90f) +
            fadeOut(animationSpec = tween(100))

    // Shared-axis horizontal glide with subtle depth scaling for Home <-> Tools and sub-tab switches
    fun horizontalTabEnter(forward: Boolean): EnterTransition =
        slideInHorizontally(animationSpec = ScreenSlideSpring) { if (forward) it / 6 else -it / 6 } +
            scaleIn(animationSpec = ScreenScaleSpring, initialScale = 0.975f) +
            fadeIn(animationSpec = tween(210))

    fun horizontalTabExit(forward: Boolean): ExitTransition =
        slideOutHorizontally(animationSpec = tween(175)) { if (forward) -it / 8 else it / 8 } +
            scaleOut(animationSpec = tween(175), targetScale = 0.975f) +
            fadeOut(animationSpec = tween(140))

    // Spring-driven depth elevation transition when opening or closing a document editor
    fun documentWindowEnter(): EnterTransition =
        slideInVertically(animationSpec = ScreenSlideSpring) { it / 16 } +
            scaleIn(animationSpec = ScreenScaleSpring, initialScale = 0.94f) +
            fadeIn(animationSpec = tween(220))

    fun documentWindowExit(): ExitTransition =
        slideOutVertically(animationSpec = tween(165)) { it / 18 } +
            scaleOut(animationSpec = tween(165), targetScale = 0.96f) +
            fadeOut(animationSpec = tween(135))

    // Smooth IME-aware bottom dock visibility
    fun dockEnter(): EnterTransition =
        expandVertically(animationSpec = DockSizeSpring) + fadeIn(animationSpec = RibbonFadeSpring)

    fun dockExit(): ExitTransition =
        shrinkVertically(animationSpec = tween(140)) + fadeOut(animationSpec = tween(110))
}

// Passively observes touch down/up to apply a smooth 0.95 -> 1.0 spring press scale without consuming child click/drag gestures or triggering haptics
fun Modifier.springPressScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.95f
): Modifier = composed {
    val active = enabled && LocalSpringMotionEnabled.current
    if (!active) return@composed this
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = MotionTokens.PressScaleSpring,
        label = "spring_press_scale"
    )
    this
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                isPressed = true
                waitForUpOrCancellation(pass = PointerEventPass.Initial)
                isPressed = false
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

// Promotes a composable subtree onto a dedicated GPU hardware texture layer to eliminate animation flicker
fun Modifier.gpuAcceleratedLayer(offscreen: Boolean = false): Modifier = this.graphicsLayer {
    compositingStrategy = if (offscreen) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    clip = false
}

// Lightweight 120Hz hardware layer hint for scrolling document pages, spreadsheet rows & slide canvases
fun Modifier.gpu120HzScrollLayer(): Modifier = this.graphicsLayer {
    compositingStrategy = CompositingStrategy.ModulateAlpha
    clip = false
}

// Deferred RenderNode layer for 120 FPS pinch-zoom: reads scale/translation strictly in draw phase
// so zooming never triggers layout passes or recompositions of the page contents
fun Modifier.renderNodeZoomLayer(
    scaleProvider: () -> Float,
    translationXProvider: () -> Float = { 0f },
    translationYProvider: () -> Float = { 0f },
    origin: TransformOrigin = TransformOrigin(0f, 0f),
    offscreenForCrispAlpha: Boolean = false
): Modifier = this.graphicsLayer {
    val s = scaleProvider()
    scaleX = s
    scaleY = s
    translationX = translationXProvider()
    translationY = translationYProvider()
    transformOrigin = origin
    compositingStrategy = if (offscreenForCrispAlpha) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    clip = false
}

// Dedicated RenderNode scroll hint for high-frequency LazyColumn / virtualized grid viewports
// using ModulateAlpha to reuse hardware display lists without allocating extra offscreen FBOs
fun Modifier.renderNodeScrollLayer(): Modifier = this.graphicsLayer {
    compositingStrategy = CompositingStrategy.ModulateAlpha
    clip = false
}

// Promotes a static or dragged card/element onto its own GPU RenderNode display list
fun Modifier.hardwareRenderNode(
    elevationPx: Float = 0f,
    clipBounds: Boolean = false
): Modifier = this.graphicsLayer {
    shadowElevation = elevationPx
    compositingStrategy = CompositingStrategy.Auto
    clip = clipBounds
}
