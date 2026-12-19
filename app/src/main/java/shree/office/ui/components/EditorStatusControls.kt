package shree.office.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

// Non-blocking two-finger pinch-to-zoom modifier: ignores single-finger taps/scrolls/drags completely
// and only consumes events when 2+ pointers are down simultaneously.
@Composable
fun Modifier.twoFingerPinchZoom(
    onZoomFactor: (Float) -> Unit
): Modifier {
    val latestCallback by rememberUpdatedState(onZoomFactor)
    return this.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            do {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val pressedCount = event.changes.count { it.pressed }
                if (pressedCount >= 2) {
                    val zoom = event.calculateZoom()
                    if (abs(zoom - 1f) > 0.008f) {
                        latestCallback(zoom)
                        event.changes.forEach { it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }
}

// Compact Normal / Page Break View toggle icon button docked in the bottom status bar beside Undo/Redo
@Composable
fun EditorViewModeButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) accentColor else colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

// Sleek Reset Zoom pill shown strictly when zoomScale != 100% (tapping restores 100% immediately)
@Composable
fun EditorResetZoomChip(
    zoomScale: Float,
    accentColor: Color,
    onReset: () -> Unit
) {
    if (abs(zoomScale - 1f) <= 0.02f) return
    val pct = (zoomScale * 100f).toInt()
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.16f))
            .border(0.8.dp, accentColor.copy(alpha = 0.45f), CircleShape)
            .clickable(onClick = onReset)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("editor_reset_zoom_btn"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "$pct%",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor
        )
        Icon(
            imageVector = Icons.Default.RestartAlt,
            contentDescription = "Reset zoom to 100%",
            tint = accentColor,
            modifier = Modifier.size(13.dp)
        )
    }
}
