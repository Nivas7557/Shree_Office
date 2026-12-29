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
import shree.office.officesuite.WsBottomBarSizePreset
import shree.office.officesuite.WsBottomPanelConfig

// Global user toggles controlling spring micro-animations, crystal translucent popups, overlay transparency (10..90%), contrast text, and Sheets tap-again quick menus
val LocalSpringMotionEnabled = compositionLocalOf { true }
val LocalGlassPopupsEnabled = compositionLocalOf { true }
val LocalTapAgainContextEnabled = compositionLocalOf { true }
val LocalExcelDoubleTapEnabled = compositionLocalOf { true }
val LocalExcelDoubleTapWindowMs = compositionLocalOf { 480 }
val LocalExcelDelayedTapMs = compositionLocalOf { 420 }
val LocalExcelScrollSliderTimeoutMs = compositionLocalOf { 5000 }
val LocalOverlayTransparencyPct = compositionLocalOf { 22 }
val LocalSelectionTintOpacityPct = compositionLocalOf { 7 }
val LocalHighContrastOverlayText = compositionLocalOf { true }
val LocalBottomBarSizePreset = compositionLocalOf { WsBottomBarSizePreset.NORMAL }
val LocalBottomPanelConfig = compositionLocalOf { WsBottomPanelConfig() }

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

    // Material 3 emphasized easing curves for silky, fluid 60/120Hz glides without harsh stops
    val FluidDecelEasing = androidx.compose.animation.core.CubicBezierEasing(0.20f, 0.90f, 0.25f, 1.0f)
    val FluidExitEasing = androidx.compose.animation.core.CubicBezierEasing(0.40f, 0.0f, 0.85f, 0.25f)

    // Smooth critically-damped spring for floating roll-up menus and bottom dock sheets
    val RibbonSlideSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.90f,
        stiffness = 430f
    )

    val RibbonScaleSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.90f,
        stiffness = 440f
    )

    val RibbonFadeSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 460f
    )

    // Snappy critically-damped spring for floating pills, FAB rotation, and active tab indicators
    val FloatingPillSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.88f,
        stiffness = 480f
    )

    // Tactile micro-interaction spring scaling pressed buttons smoothly from 0.95 -> 1.0
    val PressScaleSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 520f
    )

    // Smooth vertical expand/collapse spring for keyboard-aware bottom dock tucking
    val DockSizeSpring: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.95f,
        stiffness = 420f
    )

    // Shared-axis critically-damped springs for top-level tab and sub-screen transitions
    val ScreenSlideSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.94f,
        stiffness = 380f
    )

    val ScreenScaleSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.94f,
        stiffness = 390f
    )

    // Hardware-accelerated GPU enter transition for roll-up ribbons & creation overlays
    fun rollupEnter(pivotY: Float = 1f, pivotX: Float = 0.5f): EnterTransition =
        slideInVertically(animationSpec = RibbonSlideSpring) { it / 5 } +
            scaleIn(
                animationSpec = RibbonScaleSpring,
                initialScale = 0.94f,
                transformOrigin = TransformOrigin(pivotX, pivotY)
            ) +
            fadeIn(animationSpec = tween(190, easing = FluidDecelEasing))

    // Clean GPU exit transition for roll-up ribbons & floating creation overlays
    fun rollupExit(pivotY: Float = 1f, pivotX: Float = 0.5f): ExitTransition =
        slideOutVertically(animationSpec = tween(155, easing = FluidExitEasing)) { it / 6 } +
            scaleOut(
                animationSpec = tween(155, easing = FluidExitEasing),
                targetScale = 0.95f,
                transformOrigin = TransformOrigin(pivotX, pivotY)
            ) +
            fadeOut(animationSpec = tween(125, easing = FluidExitEasing))

    // Hardware-accelerated spring enter/exit for floating pills and dock controls
    fun floatingPillEnter(): EnterTransition =
        scaleIn(animationSpec = FloatingPillSpring, initialScale = 0.91f) +
            fadeIn(animationSpec = tween(180, easing = FluidDecelEasing))

    fun floatingPillExit(): ExitTransition =
        scaleOut(animationSpec = tween(130, easing = FluidExitEasing), targetScale = 0.92f) +
            fadeOut(animationSpec = tween(105, easing = FluidExitEasing))

    // Shared-axis horizontal glide with subtle depth scaling for Home <-> Tools and tab switches
    fun horizontalTabEnter(forward: Boolean): EnterTransition =
        slideInHorizontally(animationSpec = ScreenSlideSpring) { if (forward) it / 10 else -it / 10 } +
            scaleIn(animationSpec = ScreenScaleSpring, initialScale = 0.985f) +
            fadeIn(animationSpec = tween(220, easing = FluidDecelEasing))

    fun horizontalTabExit(forward: Boolean): ExitTransition =
        slideOutHorizontally(animationSpec = tween(175, easing = FluidExitEasing)) { if (forward) -it / 14 else it / 14 } +
            scaleOut(animationSpec = tween(175, easing = FluidExitEasing), targetScale = 0.985f) +
            fadeOut(animationSpec = tween(145, easing = FluidExitEasing))

    // Subtle GPU-composited depth glide when opening or closing the document editor workspace
    fun documentWindowEnter(): EnterTransition =
        slideInVertically(animationSpec = ScreenSlideSpring) { it / 28 } +
            scaleIn(animationSpec = ScreenScaleSpring, initialScale = 0.97f) +
            fadeIn(animationSpec = tween(230, easing = FluidDecelEasing))

    fun documentWindowExit(): ExitTransition =
        slideOutVertically(animationSpec = tween(175, easing = FluidExitEasing)) { it / 32 } +
            scaleOut(animationSpec = tween(175, easing = FluidExitEasing), targetScale = 0.975f) +
            fadeOut(animationSpec = tween(145, easing = FluidExitEasing))

    // Smooth dock glide using pure GPU transform for floating overlays (zero layout thrash)
    fun floatingDockEnter(): EnterTransition =
        slideInVertically(animationSpec = RibbonSlideSpring) { it / 2 } +
            fadeIn(animationSpec = tween(210, easing = FluidDecelEasing))

    fun floatingDockExit(): ExitTransition =
        slideOutVertically(animationSpec = tween(160, easing = FluidExitEasing)) { it / 2 } +
            fadeOut(animationSpec = tween(125, easing = FluidExitEasing))

    // Smooth inline vertical reveal for anchored filter strips (no bouncy overshoot)
    fun dockEnter(): EnterTransition =
        expandVertically(animationSpec = DockSizeSpring) +
            fadeIn(animationSpec = tween(200, easing = FluidDecelEasing))

    fun dockExit(): ExitTransition =
        shrinkVertically(animationSpec = tween(160, easing = FluidExitEasing)) +
            fadeOut(animationSpec = tween(120, easing = FluidExitEasing))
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
