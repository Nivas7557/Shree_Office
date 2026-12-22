package shree.office.officesuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlock
import shree.office.model.HorizontalAlign
import java.util.Locale

// Returns true when a TEXT_BOX block carries real OOXML vector shape geometry, styling, or WordArt metadata
fun isRichShapeOrWordArt(block: DocBlock): Boolean {
    return block.isWordArt ||
        block.shapePreset.isNotBlank() ||
        block.shapeFillHex.isNotBlank() ||
        block.shapeGradientEndHex.isNotBlank() ||
        block.shapeStrokeHex.isNotBlank() ||
        block.shapeHasShadow ||
        block.shapeRotationDeg != 0f ||
        block.shapeHeightDp > 0f
}

// GPU-accelerated editable vector shape & WordArt renderer on the paper canvas
@Composable
fun WsDocShapeOrWordArtBlock(
    block: DocBlock,
    blockIndex: Int,
    layout: WsPaperPageLayoutMetrics,
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val st = block.style
    val scale = layout.scale
    val isSelected = blockIndex == uiState.safeActiveBlockIndex
    val isReadOnly = uiState.doc.isReadOnly
    val fontFam = wsComposeFontFamily(st.fontFamily)

    val containerAlign = when (block.floatingAlign.lowercase(Locale.US)) {
        "right" -> Alignment.CenterEnd
        "left" -> Alignment.CenterStart
        "center" -> Alignment.Center
        else -> when (st.align) {
            HorizontalAlign.RIGHT -> Alignment.CenterEnd
            HorizontalAlign.CENTER -> Alignment.Center
            else -> Alignment.CenterStart
        }
    }

    val spBefore = (st.spaceBeforeDp * scale).dp
    val spAfter = (st.spaceAfterDp * scale).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = spBefore, bottom = spAfter)
            .clickable { uiState.onSelectBlock(blockIndex) },
        contentAlignment = containerAlign
    ) {
        if (block.isWordArt) {
            WsWordArtEditableNode(
                block = block,
                blockIndex = blockIndex,
                layout = layout,
                uiState = uiState,
                isSelected = isSelected,
                isReadOnly = isReadOnly,
                accentColor = p.writerBlue
            )
        } else {
            WsVectorShapeEditableNode(
                block = block,
                blockIndex = blockIndex,
                fontFam = fontFam,
                layout = layout,
                uiState = uiState,
                isSelected = isSelected,
                isReadOnly = isReadOnly,
                accentColor = p.writerBlue
            )
        }
    }
}

@Composable
private fun WsWordArtEditableNode(
    block: DocBlock,
    blockIndex: Int,
    layout: WsPaperPageLayoutMetrics,
    uiState: DocsEditorUiState,
    isSelected: Boolean,
    isReadOnly: Boolean,
    accentColor: Color
) {
    val st = block.style
    val scale = layout.scale
    val fontFam = wsComposeFontFamily(st.fontFamily)
    val startColor = hexToColor(block.shapeFillHex)
        ?.takeUnless { it.luminance() > 0.88f }
        ?: Color(0xFF1D4ED8)
    val endColor = hexToColor(block.shapeGradientEndHex)
        ?.takeUnless { it.luminance() > 0.88f }
        ?: Color(0xFF6366F1)
    val strokeColor = hexToColor(block.shapeStrokeHex)
    val wordArtBrush = remember(startColor, endColor) {
        Brush.linearGradient(colors = listOf(startColor, endColor))
    }
    val textSp = (st.fontSizeSp.coerceAtLeast(20f) * 0.90f * scale).coerceAtLeast(15f)
    val textAlign = when (block.floatingAlign.lowercase(Locale.US)) {
        "left" -> TextAlign.Start
        "right" -> TextAlign.End
        else -> TextAlign.Center
    }
    val wordArtStyle = TextStyle(
        fontFamily = fontFam,
        fontSize = textSp.sp,
        lineHeight = (textSp * 1.18f).sp,
        fontWeight = FontWeight.ExtraBold,
        fontStyle = if (st.italic) FontStyle.Italic else FontStyle.Normal,
        letterSpacing = (0.6f * scale).sp,
        textAlign = textAlign,
        brush = wordArtBrush,
        shadow = if (block.shapeHasShadow) {
            Shadow(
                color = (strokeColor ?: Color(0xFF0F172A)).copy(alpha = 0.24f),
                offset = Offset(1.5f * scale, 2.5f * scale),
                blurRadius = 4f * scale
            )
        } else null
    )

    Box(
        modifier = Modifier
            .graphicsLayer { rotationZ = block.shapeRotationDeg }
            .then(
                if (isSelected && !isReadOnly) {
                    Modifier
                        .background(accentColor.copy(alpha = 0.04f), RoundedCornerShape(6.dp))
                        .border(1.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                } else Modifier
            )
            .padding(horizontal = (12f * scale).dp, vertical = (6f * scale).dp),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected && !isReadOnly) {
            InlineShapeTextField(
                block = block,
                blockIndex = blockIndex,
                uiState = uiState,
                textStyle = wordArtStyle,
                cursorColor = accentColor
            )
        } else {
            Text(
                text = block.text,
                style = wordArtStyle
            )
        }
    }
}

@Composable
private fun WsVectorShapeEditableNode(
    block: DocBlock,
    blockIndex: Int,
    fontFam: androidx.compose.ui.text.font.FontFamily,
    layout: WsPaperPageLayoutMetrics,
    uiState: DocsEditorUiState,
    isSelected: Boolean,
    isReadOnly: Boolean,
    accentColor: Color
) {
    val st = block.style
    val scale = layout.scale
    val preset = block.shapePreset.ifBlank { "roundRect" }.lowercase(Locale.US)
    val fillStart = hexToColor(block.shapeFillHex)
        ?: hexToColor(st.paragraphShadingHex)
        ?: if (block.shapeGradientEndHex.isNotBlank()) Color(0xFFEFF6FF) else Color(0xFFEEF2FF)
    val fillEnd = hexToColor(block.shapeGradientEndHex)
    val strokeColor = hexToColor(block.shapeStrokeHex)
        ?: if (fillStart.luminance() > 0.85f) Color(0xFFCBD5E1) else Color.Transparent
    val strokeWidthDp = when {
        block.shapeStrokeWidthDp > 0f -> (block.shapeStrokeWidthDp * scale).coerceIn(0.6f, 4.5f)
        strokeColor != Color.Transparent -> (0.9f * scale)
        else -> 0f
    }

    val explicitInk = hexToColor(st.textColorHex)
    val inkColor = explicitInk ?: if (fillStart.luminance() < 0.45f) Color.White else layout.paperInk
    val widthRatio = when {
        block.shapeWidthRatio in 0.18f..1f -> block.shapeWidthRatio
        preset.contains("diamond") || preset.contains("ellipse") || preset == "oval" -> 0.65f
        else -> 0.94f
    }
    val minHeightDp = if (block.shapeHeightDp > 0f) {
        (block.shapeHeightDp * scale).coerceIn(32f, 260f).dp
    } else {
        (36f * scale).dp
    }

    // Extra inner padding so editable text always sits cleanly inside non-rectangular geometry
    val padH = when {
        preset.contains("arrow") -> (22f * scale).dp
        preset.contains("diamond") -> (28f * scale).dp
        preset.contains("triangle") -> (24f * scale).dp
        preset.contains("ribbon") || preset.contains("banner") -> (22f * scale).dp
        else -> (14f * scale).dp
    }
    val padTop = when {
        preset.contains("triangle") -> (20f * scale).dp
        preset.contains("diamond") -> (16f * scale).dp
        else -> (10f * scale).dp
    }
    val padBottom = when {
        preset.contains("callout") -> (18f * scale).dp
        preset.contains("diamond") -> (16f * scale).dp
        else -> (10f * scale).dp
    }

    val textSp = (st.fontSizeSp * 0.82f * scale).coerceAtLeast(8.5f)
    val textAlign = when (st.align) {
        HorizontalAlign.RIGHT -> TextAlign.End
        HorizontalAlign.JUSTIFY -> TextAlign.Justify
        HorizontalAlign.LEFT -> if (preset.contains("diamond") || preset.contains("ellipse") || preset.contains("triangle")) TextAlign.Center else TextAlign.Start
        HorizontalAlign.CENTER -> TextAlign.Center
    }
    val textStyle = TextStyle(
        fontFamily = fontFam,
        fontSize = textSp.sp,
        lineHeight = (textSp * st.lineSpacing.coerceIn(1.05f, 2.2f)).sp,
        fontWeight = if (st.bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (st.italic) FontStyle.Italic else FontStyle.Normal,
        textAlign = textAlign,
        color = inkColor
    )

    Box(
        modifier = Modifier
            .fillMaxWidth(widthRatio)
            .heightIn(min = minHeightDp)
            .graphicsLayer { rotationZ = block.shapeRotationDeg }
            .drawBehind {
                val shapePath = buildVectorShapePath(preset, size)
                if (block.shapeHasShadow) {
                    translate(left = 2f * scale, top = 3.5f * scale) {
                        drawPath(path = shapePath, color = Color(0x2A0F172A))
                    }
                }
                if (fillEnd != null) {
                    drawPath(
                        path = shapePath,
                        brush = Brush.linearGradient(
                            colors = listOf(fillStart, fillEnd),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                    )
                } else {
                    drawPath(path = shapePath, color = fillStart)
                }
                if (strokeWidthDp > 0f && strokeColor != Color.Transparent) {
                    drawPath(
                        path = shapePath,
                        color = strokeColor,
                        style = Stroke(width = strokeWidthDp.dp.toPx())
                    )
                }
                if (isSelected && !isReadOnly) {
                    drawSelectionHandles(accentColor, scale)
                }
            }
            .padding(start = padH, end = padH, top = padTop, bottom = padBottom),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected && !isReadOnly) {
            InlineShapeTextField(
                block = block,
                blockIndex = blockIndex,
                uiState = uiState,
                textStyle = textStyle,
                cursorColor = if (inkColor == Color.White) Color.White else accentColor
            )
        } else {
            Text(
                text = block.text,
                style = textStyle,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun InlineShapeTextField(
    block: DocBlock,
    blockIndex: Int,
    uiState: DocsEditorUiState,
    textStyle: TextStyle,
    cursorColor: Color
) {
    val syncedSelection = remember(block.id, block.text, uiState.activeSelection) {
        val len = block.text.length
        TextRange(
            uiState.activeSelection.start.coerceIn(0, len),
            uiState.activeSelection.end.coerceIn(0, len)
        )
    }
    var tfValue by remember(block.id) {
        mutableStateOf(
            sanitizeTextFieldValue(
                TextFieldValue(text = block.text, selection = syncedSelection),
                block.text
            )
        )
    }
    var lastDispatchedText by remember(block.id) { mutableStateOf(block.text) }
    LaunchedEffect(block.text) {
        if (block.text != lastDispatchedText && block.text != tfValue.text) {
            tfValue = sanitizeTextFieldValue(tfValue, block.text)
            lastDispatchedText = block.text
        }
    }
    val safeTfValue = remember(tfValue) { sanitizeTextFieldValue(tfValue, tfValue.text) }
    BasicTextField(
        value = safeTfValue,
        onValueChange = { rawNext ->
            val nextVal = sanitizeTextFieldValue(rawNext, rawNext.text)
            val prevSel = safeTfValue.selection
            tfValue = nextVal
            lastDispatchedText = nextVal.text
            if (nextVal.selection != prevSel || nextVal.selection != uiState.activeSelection) {
                uiState.onSelectionChanged(blockIndex, nextVal.selection)
            }
            if (nextVal.text != block.text) {
                uiState.onUpdateBlockText(blockIndex, nextVal.text)
            }
        },
        textStyle = textStyle,
        cursorBrush = SolidColor(cursorColor),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun buildVectorShapePath(preset: String, size: Size): Path {
    val w = size.width
    val h = size.height
    return Path().apply {
        when {
            preset == "rect" || preset == "rectangle" -> {
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
            }
            preset == "ellipse" || preset == "oval" -> {
                addOval(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
            }
            preset.contains("diamond") -> {
                moveTo(w / 2f, 0f)
                lineTo(w, h / 2f)
                lineTo(w / 2f, h)
                lineTo(0f, h / 2f)
                close()
            }
            preset.contains("triangle") -> {
                moveTo(w / 2f, 0f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            preset.contains("rightarrow") || preset == "arrow" -> {
                val headW = (w * 0.20f).coerceAtMost(h * 0.9f)
                val barTop = h * 0.22f
                val barBot = h * 0.78f
                moveTo(0f, barTop)
                lineTo(w - headW, barTop)
                lineTo(w - headW, 0f)
                lineTo(w, h / 2f)
                lineTo(w - headW, h)
                lineTo(w - headW, barBot)
                lineTo(0f, barBot)
                close()
            }
            preset.contains("leftarrow") -> {
                val headW = (w * 0.20f).coerceAtMost(h * 0.9f)
                val barTop = h * 0.22f
                val barBot = h * 0.78f
                moveTo(0f, h / 2f)
                lineTo(headW, 0f)
                lineTo(headW, barTop)
                lineTo(w, barTop)
                lineTo(w, barBot)
                lineTo(headW, barBot)
                lineTo(headW, h)
                close()
            }
            preset.contains("callout") -> {
                val bodyH = (h - (h * 0.18f).coerceIn(8f, 18f))
                val r = (bodyH * 0.22f).coerceIn(6f, 16f)
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = 0f, top = 0f, right = w, bottom = bodyH,
                        cornerRadius = CornerRadius(r, r)
                    )
                )
                moveTo(w * 0.22f, bodyH - 1f)
                lineTo(w * 0.16f, h)
                lineTo(w * 0.34f, bodyH - 1f)
                close()
            }
            preset.contains("ribbon") || preset.contains("banner") -> {
                val notch = (w * 0.06f).coerceIn(8f, 22f)
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w - notch, h / 2f)
                lineTo(w, h)
                lineTo(0f, h)
                lineTo(notch, h / 2f)
                close()
            }
            else -> {
                // Default rounded rectangle matching MS Word's roundRect preset
                val r = (minOf(w, h) * 0.18f).coerceIn(6f, 22f)
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = 0f, top = 0f, right = w, bottom = h,
                        cornerRadius = CornerRadius(r, r)
                    )
                )
            }
        }
    }
}

private fun DrawScope.drawSelectionHandles(accentColor: Color, scale: Float) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f * scale, 4f * scale), 0f)
    drawRect(
        color = accentColor.copy(alpha = 0.72f),
        style = Stroke(width = 1.dp.toPx(), pathEffect = dash)
    )
    val dotR = (3.2f * scale).dp.toPx()
    listOf(
        Offset(0f, 0f),
        Offset(size.width, 0f),
        Offset(0f, size.height),
        Offset(size.width, size.height)
    ).forEach { corner ->
        drawCircle(color = Color.White, radius = dotR, center = corner)
        drawCircle(
            color = accentColor,
            radius = dotR,
            center = corner,
            style = Stroke(width = 1.1.dp.toPx())
        )
    }
}
