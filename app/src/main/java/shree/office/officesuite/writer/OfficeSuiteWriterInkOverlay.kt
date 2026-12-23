package shree.office.officesuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import shree.office.model.InkPoint
import shree.office.model.InkStroke

@Composable
fun WsPageInkOverlay(
    pageNumber: Int,
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val livePoints = remember { mutableStateListOf<Offset>() }
    // Reuse a single scratch Path across draw frames to avoid GC churn during ink strokes.
    val scratchPath = remember { Path() }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val drawKind = uiState.drawKind
    val drawActive = drawKind != WsWriterDrawKind.SELECT && !uiState.doc.isReadOnly && !uiState.doc.hasLoadError

    Canvas(
        modifier = modifier
            .onSizeChanged { canvasSize = it }
            .then(
                if (drawActive) {
                    Modifier.pointerInput(drawKind, uiState.drawColorHex, uiState.drawWidthPt) {
                        detectDragGestures(
                            onDragStart = { start ->
                                // Erase only ink strokes belonging to this page
                                if (drawKind == WsWriterDrawKind.ERASER) {
                                    uiState.onEraseInkNear(
                                        start.x / canvasSize.width.coerceAtLeast(1),
                                        start.y / canvasSize.height.coerceAtLeast(1),
                                        pageNumber
                                    )
                                } else {
                                    livePoints.clear()
                                    livePoints.add(start)
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (drawKind == WsWriterDrawKind.ERASER) {
                                    uiState.onEraseInkNear(
                                        change.position.x / canvasSize.width.coerceAtLeast(1),
                                        change.position.y / canvasSize.height.coerceAtLeast(1),
                                        pageNumber
                                    )
                                } else {
                                    livePoints.add(change.position)
                                }
                            },
                            onDragEnd = {
                                if (drawKind != WsWriterDrawKind.ERASER && livePoints.size > 1) {
                                    val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                    val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                    val isHl = drawKind == WsWriterDrawKind.HIGHLIGHTER
                                    val hex = when (drawKind) {
                                        WsWriterDrawKind.HIGHLIGHTER -> "#FACC15"
                                        WsWriterDrawKind.PENCIL -> "#475569"
                                        else -> uiState.drawColorHex
                                    }
                                    // Stamp current pageNumber so strokes stay on their intended page
                                    uiState.onAddInkStroke(
                                        InkStroke(
                                            colorHex = hex,
                                            widthDp = if (isHl) uiState.drawWidthPt * 4.5f else uiState.drawWidthPt,
                                            isHighlighter = isHl,
                                            pageNumber = pageNumber,
                                            points = livePoints.map { InkPoint(it.x / w, it.y / h) }
                                        )
                                    )
                                }
                                livePoints.clear()
                            }
                        )
                    }
                } else Modifier
            )
    ) {
        // Render only ink strokes belonging to the current page using zero-allocation loops.
        val inkStrokes = uiState.doc.inkStrokes
        for (sIdx in inkStrokes.indices) {
            val st = inkStrokes[sIdx]
            if (st.pageNumber != pageNumber || st.points.size < 2) continue
            val col = (hexToColor(st.colorHex) ?: p.writerBlue).let {
                if (st.isHighlighter) it.copy(alpha = 0.38f) else it
            }
            scratchPath.rewind()
            val pts = st.points
            scratchPath.moveTo(pts[0].x * size.width, pts[0].y * size.height)
            for (i in 1 until pts.size) {
                scratchPath.lineTo(pts[i].x * size.width, pts[i].y * size.height)
            }
            drawPath(scratchPath, col, style = Stroke(st.widthDp * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        if (livePoints.size > 1) {
            val col = if (drawKind == WsWriterDrawKind.HIGHLIGHTER) Color(0x66FACC15)
            else (hexToColor(uiState.drawColorHex) ?: p.writerBlue)
            scratchPath.rewind()
            scratchPath.moveTo(livePoints[0].x, livePoints[0].y)
            for (i in 1 until livePoints.size) {
                scratchPath.lineTo(livePoints[i].x, livePoints[i].y)
            }
            val sw = if (drawKind == WsWriterDrawKind.HIGHLIGHTER) uiState.drawWidthPt * 4.5f else uiState.drawWidthPt
            drawPath(scratchPath, col, style = Stroke(sw * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
