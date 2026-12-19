package shree.office.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput

// Handles Samsung DeX / Bluetooth / Desktop hardware keyboard shortcuts uniformly across Docs, Sheets, and Slides.
fun Modifier.desktopShortcuts(
    onSave: (() -> Unit)? = null,
    onUndo: (() -> Unit)? = null,
    onRedo: (() -> Unit)? = null,
    onFind: (() -> Unit)? = null,
    onBold: (() -> Unit)? = null,
    onItalic: (() -> Unit)? = null,
    onUnderline: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    onCut: (() -> Unit)? = null,
    onPaste: (() -> Unit)? = null,
    onEditFormula: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onEscape: (() -> Unit)? = null,
    onArrow: ((dRow: Int, dCol: Int, extendSelection: Boolean) -> Unit)? = null,
    onEnter: (() -> Unit)? = null,
    onTab: ((shift: Boolean) -> Unit)? = null
): Modifier = this.onPreviewKeyEvent { ev ->
    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    val ctrl = ev.isCtrlPressed || ev.isMetaPressed
    val shift = ev.isShiftPressed

    if (ctrl) {
        when (ev.key) {
            Key.S -> { onSave?.invoke(); return@onPreviewKeyEvent onSave != null }
            Key.Z -> {
                if (shift) { onRedo?.invoke(); return@onPreviewKeyEvent onRedo != null }
                else { onUndo?.invoke(); return@onPreviewKeyEvent onUndo != null }
            }
            Key.Y -> { onRedo?.invoke(); return@onPreviewKeyEvent onRedo != null }
            Key.F -> { onFind?.invoke(); return@onPreviewKeyEvent onFind != null }
            Key.B -> { onBold?.invoke(); return@onPreviewKeyEvent onBold != null }
            Key.I -> { onItalic?.invoke(); return@onPreviewKeyEvent onItalic != null }
            Key.U -> { onUnderline?.invoke(); return@onPreviewKeyEvent onUnderline != null }
            Key.C -> { onCopy?.invoke(); return@onPreviewKeyEvent onCopy != null }
            Key.X -> { onCut?.invoke(); return@onPreviewKeyEvent onCut != null }
            Key.V -> { onPaste?.invoke(); return@onPreviewKeyEvent onPaste != null }
        }
    }

    when (ev.key) {
        Key.F2 -> { onEditFormula?.invoke(); onEditFormula != null }
        Key.Delete -> { onDelete?.invoke(); onDelete != null }
        Key.Escape -> { onEscape?.invoke(); onEscape != null }
        Key.DirectionUp -> { onArrow?.invoke(-1, 0, shift); onArrow != null }
        Key.DirectionDown -> { onArrow?.invoke(1, 0, shift); onArrow != null }
        Key.DirectionLeft -> { onArrow?.invoke(0, -1, shift); onArrow != null }
        Key.DirectionRight -> { onArrow?.invoke(0, 1, shift); onArrow != null }
        Key.Enter, Key.NumPadEnter -> { onEnter?.invoke(); onEnter != null }
        Key.Tab -> { onTab?.invoke(shift); onTab != null }
        else -> false
    }
}

// Detects mouse/trackpad secondary button (Right-Click) on Samsung DeX & Chromebooks without interfering with touch taps.
fun Modifier.onRightClick(enabled: Boolean = true, action: () -> Unit): Modifier =
    if (!enabled) this else this.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                    event.changes.forEach { it.consume() }
                    action()
                }
            }
        }
    }
