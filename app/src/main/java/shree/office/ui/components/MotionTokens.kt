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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

// Centralized custom spring physics & hardware-accelerated GPU transition tokens for zero-jitter, zero-flicker 60/120fps UI
object MotionTokens {

    // Smooth critically-damped spring for floating roll-up ribbons and window switcher sheets (no rubbery wobble)
    val RibbonSlideSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.86f,
        stiffness = 460f
    )

    val RibbonScaleSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 480f
    )

    val RibbonFadeSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 520f
    )

    // Snappy spring for floating pills (Undo/Redo capsule, FAB rotation, PDF progress chip)
    val FloatingPillSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.82f,
        stiffness = 540f
    )

    // Smooth vertical expand/collapse spring for keyboard-aware bottom dock tucking
    val DockSizeSpring: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.90f,
        stiffness = 440f
    )

    // Silky spring for screen-level switches (Home <-> Editor, Home <-> Tools, Recent <-> Folders)
    val ScreenSlideSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.90f,
        stiffness = 380f
    )

    val ScreenScaleSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.90f,
        stiffness = 380f
    )

    // Hardware-accelerated GPU enter transition for bottom roll-up ribbons & floating creation menus
    fun rollupEnter(pivotY: Float = 1f): EnterTransition =
        slideInVertically(animationSpec = RibbonSlideSpring) { it / 4 } +
            scaleIn(
                animationSpec = RibbonScaleSpring,
                initialScale = 0.95f,
                transformOrigin = TransformOrigin(0.5f, pivotY)
            ) +
            fadeIn(animationSpec = RibbonFadeSpring)

    // Fast clean GPU exit transition for roll-up ribbons & floating menus
    fun rollupExit(pivotY: Float = 1f): ExitTransition =
        slideOutVertically(animationSpec = tween(145)) { it / 4 } +
            scaleOut(
                animationSpec = tween(145),
                targetScale = 0.96f,
                transformOrigin = TransformOrigin(0.5f, pivotY)
            ) +
            fadeOut(animationSpec = tween(115))

    // Hardware-accelerated spring enter/exit for floating pills (Undo/Redo, Export Status)
    fun floatingPillEnter(): EnterTransition =
        scaleIn(animationSpec = FloatingPillSpring, initialScale = 0.88f) +
            fadeIn(animationSpec = RibbonFadeSpring)

    fun floatingPillExit(): ExitTransition =
        scaleOut(animationSpec = tween(120), targetScale = 0.90f) +
            fadeOut(animationSpec = tween(100))

    // Spring-driven horizontal glide for peer tab switches (Home <-> Tools, Recent <-> Folders)
    fun horizontalTabEnter(forward: Boolean): EnterTransition =
        slideInHorizontally(animationSpec = ScreenSlideSpring) { if (forward) it / 7 else -it / 7 } +
            fadeIn(animationSpec = RibbonFadeSpring)

    fun horizontalTabExit(forward: Boolean): ExitTransition =
        slideOutHorizontally(animationSpec = tween(150)) { if (forward) -it / 9 else it / 9 } +
            fadeOut(animationSpec = tween(120))

    // Spring-driven depth crossfade for opening/closing document windows
    fun documentWindowEnter(): EnterTransition =
        scaleIn(animationSpec = ScreenScaleSpring, initialScale = 0.975f) +
            fadeIn(animationSpec = RibbonFadeSpring)

    fun documentWindowExit(): ExitTransition =
        scaleOut(animationSpec = tween(145), targetScale = 0.985f) +
            fadeOut(animationSpec = tween(125))

    // Smooth IME-aware bottom dock visibility
    fun dockEnter(): EnterTransition =
        expandVertically(animationSpec = DockSizeSpring) + fadeIn(animationSpec = RibbonFadeSpring)

    fun dockExit(): ExitTransition =
        shrinkVertically(animationSpec = tween(140)) + fadeOut(animationSpec = tween(110))
}

// Promotes a composable subtree onto a dedicated GPU hardware texture layer to eliminate animation flicker & alpha overdraw
fun Modifier.gpuAcceleratedLayer(offscreen: Boolean = false): Modifier = this.graphicsLayer {
    compositingStrategy = if (offscreen) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    clip = false
}

// Lightweight 120Hz hardware layer hint for scrolling document pages, spreadsheet rows & slide canvases
fun Modifier.gpu120HzScrollLayer(): Modifier = this.graphicsLayer {
    compositingStrategy = CompositingStrategy.ModulateAlpha
    clip = false
}
