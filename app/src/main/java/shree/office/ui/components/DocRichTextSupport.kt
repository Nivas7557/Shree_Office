package shree.office.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import shree.office.model.InlineSpan
import shree.office.model.InkPoint
import shree.office.model.InkStroke
import shree.office.ui.theme.OfficeTokens

import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.sp

// Builds an AnnotatedString applying character-range inline rich text spans on top of a block's base style
fun buildInlineAnnotatedString(text: String, spans: List<InlineSpan>): AnnotatedString {
    if (spans.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    val builder = AnnotatedString.Builder(text)
    spans.forEach { sp ->
        val s = sp.start.coerceIn(0, text.length)
        val e = sp.end.coerceIn(0, text.length)
        if (s >= e) return@forEach
        val decorations = buildList {
            if (sp.underline == true) add(TextDecoration.Underline)
            if (sp.strikethrough == true) add(TextDecoration.LineThrough)
        }
        val fg = sp.textColorHex?.takeIf { it.isNotBlank() }?.let { OfficeTokens.parseHexColor(it, Color.Unspecified) } ?: Color.Unspecified
        val bg = sp.highlightColorHex?.takeIf { it.isNotBlank() }?.let { OfficeTokens.parseHexColor(it, Color.Unspecified) } ?: Color.Unspecified
        val fontSize = sp.fontSizeSp?.takeIf { it in 6f..72f }?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified
        val fontFamily = sp.fontFamily?.takeIf { it.isNotBlank() }?.let { OfficeTokens.resolveFontFamily(it) }
        val shift = when {
            sp.superscript == true -> BaselineShift.Superscript
            sp.subscript == true -> BaselineShift.Subscript
            else -> null
        }
        builder.addStyle(
            SpanStyle(
                fontWeight = when (sp.bold) { true -> FontWeight.Bold; false -> FontWeight.Normal; null -> null },
                fontStyle = when (sp.italic) { true -> FontStyle.Italic; false -> FontStyle.Normal; null -> null },
                textDecoration = when {
                    decorations.isNotEmpty() -> TextDecoration.combine(decorations)
                    sp.underline == false && sp.strikethrough == false -> TextDecoration.None
                    else -> null
                },
                color = fg,
                background = bg,
                fontSize = fontSize,
                fontFamily = fontFamily,
                baselineShift = shift
            ),
            start = s,
            end = e
        )
    }
    return builder.toAnnotatedString()
}

// Applies or toggles a character-range formatting attribute cleanly over [selStart, selEnd)
fun toggleInlineSpanAttr(
    existing: List<InlineSpan>,
    selStart: Int,
    selEnd: Int,
    textLength: Int,
    bold: Boolean? = null,
    italic: Boolean? = null,
    underline: Boolean? = null,
    strikethrough: Boolean? = null,
    textColorHex: String? = null,
    highlightColorHex: String? = null
): List<InlineSpan> {
    val s = minOf(selStart, selEnd).coerceIn(0, textLength)
    val e = maxOf(selStart, selEnd).coerceIn(0, textLength)
    if (s >= e) return existing

    // Check if an attribute is already active across the full selection range
    fun isFullySet(pred: (InlineSpan) -> Boolean): Boolean =
        existing.any { it.start <= s && it.end >= e && pred(it) }

    val targetBold = if (bold != null) !isFullySet { it.bold == true } else null
    val targetItalic = if (italic != null) !isFullySet { it.italic == true } else null
    val targetUnder = if (underline != null) !isFullySet { it.underline == true } else null
    val targetStrike = if (strikethrough != null) !isFullySet { it.strikethrough == true } else null

    val newSpan = InlineSpan(
        start = s,
        end = e,
        bold = targetBold,
        italic = targetItalic,
        underline = targetUnder,
        strikethrough = targetStrike,
        textColorHex = textColorHex,
        highlightColorHex = highlightColorHex
    )
    // Trim/drop exact identical duplicate overrides while preserving non-overlapping styles
    val cleaned = existing.filterNot { sp ->
        sp.start == s && sp.end == e &&
            ((bold != null && sp.bold != null) ||
                (italic != null && sp.italic != null) ||
                (underline != null && sp.underline != null) ||
                (strikethrough != null && sp.strikethrough != null) ||
                (textColorHex != null && sp.textColorHex != null) ||
                (highlightColorHex != null && sp.highlightColorHex != null))
    }
    return (cleaned + newSpan).sortedBy { it.start }
}

// Shifts existing inline span indices when text is inserted or deleted in a block
fun shiftSpansOnTextEdit(spans: List<InlineSpan>, oldText: String, newText: String): List<InlineSpan> {
    if (spans.isEmpty() || oldText == newText) return spans
    var prefix = 0
    val minLen = minOf(oldText.length, newText.length)
    while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
    var suffix = 0
    while (suffix < minLen - prefix && oldText[oldText.lastIndex - suffix] == newText[newText.lastIndex - suffix]) suffix++
    val delta = newText.length - oldText.length
    val oldChangeEnd = oldText.length - suffix
    return spans.mapNotNull { sp ->
        val ns = when {
            sp.start <= prefix -> sp.start
            sp.start >= oldChangeEnd -> sp.start + delta
            else -> prefix
        }.coerceIn(0, newText.length)
        val ne = when {
            sp.end <= prefix -> sp.end
            sp.end >= oldChangeEnd -> sp.end + delta
            else -> (prefix + delta).coerceAtLeast(prefix)
        }.coerceIn(0, newText.length)
        if (ns < ne) sp.copy(start = ns, end = ne) else null
    }
}

// Returns authentic multi-level MS Word bullet glyphs (level 0: •, level 1: ◦, level 2+: ▪)
fun multiLevelBulletGlyph(indentLevel: Int): String = when (indentLevel % 3) {
    0 -> "•"
    1 -> "◦"
    else -> "▪"
}

// Returns authentic multi-level MS Word numbering labels (level 0: 1., level 1: a., level 2+: i.)
fun multiLevelNumberLabel(ordinal: Int, indentLevel: Int): String {
    val safe = ordinal.coerceAtLeast(1)
    return when (indentLevel % 3) {
        0 -> "$safe."
        1 -> {
            val ch = ('a' + ((safe - 1) % 26))
            "$ch."
        }
        else -> "${toLowerRoman(safe)}."
    }
}

private fun toLowerRoman(num: Int): String {
    val vals = intArrayOf(100, 90, 50, 40, 10, 9, 5, 4, 1)
    val syms = arrayOf("c", "xc", "l", "xl", "x", "ix", "v", "iv", "i")
    var n = num.coerceIn(1, 399)
    val sb = StringBuilder()
    for (i in vals.indices) {
        while (n >= vals[i]) {
            sb.append(syms[i])
            n -= vals[i]
        }
    }
    return sb.toString()
}

// Freehand Ink Drawing Canvas overlaid on the Word paper page (normalized 0..1 coordinates so zoom/scaling stays 100% crisp!)
@Composable
fun DocInkCanvasOverlay(
    strokes: List<InkStroke>,
    isDrawingActive: Boolean,
    isEraser: Boolean,
    activeColorHex: String,
    activeWidthDp: Float,
    isHighlighter: Boolean,
    onAddStroke: (InkStroke) -> Unit,
    onEraseAt: (normX: Float, normY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var livePoints by remember { mutableStateOf<List<InkPoint>>(emptyList()) }
    val latestIsEraser by rememberUpdatedState(isEraser)
    val latestColorHex by rememberUpdatedState(activeColorHex)
    val latestWidthDp by rememberUpdatedState(activeWidthDp)
    val latestIsHighlighter by rememberUpdatedState(isHighlighter)
    val latestOnAdd by rememberUpdatedState(onAddStroke)
    val latestOnErase by rememberUpdatedState(onEraseAt)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isDrawingActive) {
                    Modifier.pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                if (latestIsEraser) {
                                    latestOnErase(nx, ny)
                                } else {
                                    livePoints = listOf(InkPoint(nx, ny))
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                if (latestIsEraser) {
                                    latestOnErase(nx, ny)
                                } else {
                                    livePoints = livePoints + InkPoint(nx, ny)
                                }
                            },
                            onDragEnd = {
                                if (!latestIsEraser && livePoints.size >= 2) {
                                    latestOnAdd(
                                        InkStroke(
                                            colorHex = latestColorHex,
                                            widthDp = latestWidthDp,
                                            isHighlighter = latestIsHighlighter,
                                            points = livePoints
                                        )
                                    )
                                }
                                livePoints = emptyList()
                            },
                            onDragCancel = { livePoints = emptyList() }
                        )
                    }
                } else Modifier
            )
    ) {
        fun renderStroke(pts: List<InkPoint>, colorHex: String, widthDp: Float, highlighter: Boolean) {
            if (pts.size < 2) return
            val path = Path().apply {
                moveTo(pts[0].x * size.width, pts[0].y * size.height)
                for (i in 1 until pts.size) {
                    lineTo(pts[i].x * size.width, pts[i].y * size.height)
                }
            }
            val baseColor = OfficeTokens.parseHexColor(colorHex, OfficeTokens.DocBlue)
            drawPath(
                path = path,
                color = if (highlighter) baseColor.copy(alpha = 0.34f) else baseColor,
                style = Stroke(
                    width = widthDp * density,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        strokes.forEach { st ->
            renderStroke(st.points, st.colorHex, st.widthDp, st.isHighlighter)
        }
        if (livePoints.size >= 2) {
            renderStroke(livePoints, activeColorHex, activeWidthDp, isHighlighter)
        }
    }
}
