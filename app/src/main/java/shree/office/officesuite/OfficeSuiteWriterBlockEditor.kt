package shree.office.officesuite

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import shree.office.ui.components.CrystalFloatingPopup
import shree.office.ui.components.springPressScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.HorizontalAlign

@Immutable
private data class WsParagraphComputedStyle(
    val fontFam: FontFamily,
    val scaledSp: Float,
    val lineHeightSp: Float,
    val inkColor: Color,
    val hlColor: Color,
    val shadingColor: Color,
    val textAlign: TextAlign,
    val deco: TextDecoration,
    val indentStart: Dp,
    val indentEnd: Dp,
    val spBefore: Dp,
    val spAfter: Dp
)

@Composable
fun WsEditableDocBlock(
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
    val fontFam = wsComposeFontFamily(st.fontFamily)

    val baseSp = if (block.isExplicitStyle) {
        st.fontSizeSp
    } else when (block.type) {
        DocBlockType.TITLE -> st.fontSizeSp.coerceAtLeast(20f)
        DocBlockType.SUBTITLE -> st.fontSizeSp.coerceAtLeast(13.5f)
        DocBlockType.HEADING_1 -> st.fontSizeSp.coerceAtLeast(16.5f)
        DocBlockType.HEADING_2 -> st.fontSizeSp.coerceAtLeast(14f)
        DocBlockType.HEADING_3 -> st.fontSizeSp.coerceAtLeast(12.5f)
        DocBlockType.FOOTNOTE -> st.fontSizeSp.coerceAtMost(9.5f)
        else -> st.fontSizeSp
    }
    // Scale document pt typography by 0.82f so 11pt Word paragraphs wrap & fit 1:1 on the 464dp A4 canvas
    val scaledSp = (baseSp * 0.82f * scale).coerceAtLeast(7.5f)
    val lineHeightSp = scaledSp * st.lineSpacing.coerceIn(1.0f, 2.5f)
    val inkColor = remember(st.textColorHex, layout.paperInk, block.type, block.isExplicitStyle) {
        hexToColor(st.textColorHex) ?: if (block.isExplicitStyle) {
            layout.paperInk
        } else when (block.type) {
            DocBlockType.SUBTITLE, DocBlockType.FOOTNOTE -> layout.paperMuted
            DocBlockType.HEADING_1 -> if (layout.paperInk.red < 0.5f) Color(0xFF1F4E79) else layout.paperInk
            DocBlockType.HEADING_2 -> if (layout.paperInk.red < 0.5f) Color(0xFF2E75B6) else layout.paperInk
            else -> layout.paperInk
        }
    }
    val hlColor = remember(st.highlightColorHex) { hexToColor(st.highlightColorHex) ?: Color.Transparent }
    val shadingColor = remember(st.paragraphShadingHex, block.type, block.isExplicitStyle) {
        hexToColor(st.paragraphShadingHex) ?: if (block.isExplicitStyle) {
            Color.Transparent
        } else when (block.type) {
            DocBlockType.CALLOUT, DocBlockType.TEXT_BOX -> Color(0xFFEEF2FF)
            DocBlockType.CODE_BLOCK -> Color(0xFFF1F5F9)
            DocBlockType.TOC -> Color(0xFFF8FAFC)
            DocBlockType.EQUATION -> Color(0xFFF5F3FF)
            else -> Color.Transparent
        }
    }
    val textAlign = when (st.align) {
        HorizontalAlign.CENTER -> TextAlign.Center
        HorizontalAlign.RIGHT -> TextAlign.End
        HorizontalAlign.JUSTIFY -> TextAlign.Justify
        HorizontalAlign.LEFT -> TextAlign.Start
    }
    val deco = remember(st.underline, st.strikethrough) {
        when {
            st.underline && st.strikethrough -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
            st.underline -> TextDecoration.Underline
            st.strikethrough -> TextDecoration.LineThrough
            else -> TextDecoration.None
        }
    }
    val spBefore = (st.spaceBeforeDp * scale).dp
    val spAfter = (st.spaceAfterDp * scale).dp

    when (block.type) {
        DocBlockType.DIVIDER -> {
            // Bypass ripple indication on dividers for instant 0ms block selection response.
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = (6f * scale).dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { uiState.onSelectBlock(blockIndex) }
            ) {
                HorizontalDivider(
                    color = if (isSelected) p.writerBlue else layout.paperMuted.copy(alpha = 0.45f),
                    thickness = if (isSelected) 1.5.dp else 0.9.dp
                )
            }
        }
        DocBlockType.IMAGE -> {
            val imgAlignment = when (block.floatingAlign.lowercase()) {
                "center" -> Alignment.Center
                "right" -> Alignment.CenterEnd
                "left" -> Alignment.CenterStart
                else -> when (st.align) {
                    HorizontalAlign.CENTER -> Alignment.Center
                    HorizontalAlign.RIGHT -> Alignment.CenterEnd
                    else -> Alignment.CenterStart
                }
            }
            if (!block.imageUri.isNullOrBlank()) {
                val widthRatio = if (block.imageWidthRatio in 0.05f..1f) block.imageWidthRatio else 1f
                val aspectModifier = if (block.imageAspectRatio in 0.1f..10f) {
                    Modifier.aspectRatio(block.imageAspectRatio)
                } else {
                    Modifier.height((160f * scale).coerceIn(96f, 280f).dp)
                }
                Box(
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(top = spBefore, bottom = spAfter)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { uiState.onSelectBlock(blockIndex) },
                    contentAlignment = imgAlignment
                ) {
                    AsyncImage(
                        model = block.imageUri,
                        contentDescription = block.text.ifBlank { "Embedded image" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(widthRatio)
                            .then(aspectModifier)
                            .heightIn(min = 24.dp, max = (layout.minPageHeightDp * 0.85f).dp)
                            .then(
                                if (block.shapeRotationDeg != 0f) {
                                    Modifier.graphicsLayer { rotationZ = block.shapeRotationDeg }
                                } else Modifier
                            )
                            .then(
                                if (block.shapeHasShadow) {
                                    Modifier.shadow(elevation = (4f * scale).dp, shape = RoundedCornerShape(2.dp))
                                } else Modifier
                            )
                            .then(
                                if (isSelected && !uiState.doc.isReadOnly) {
                                    Modifier.border(1.2.dp, p.writerBlue, RoundedCornerShape(3.dp))
                                } else Modifier
                            )
                    )
                }
            } else {
                // Clean placeholder only when image file URI is unavailable
                Row(
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(top = spBefore, bottom = spAfter)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFF1F5F9))
                        .border(
                            if (isSelected) 1.2.dp else 0.7.dp,
                            if (isSelected) p.writerBlue else layout.paperMuted.copy(alpha = 0.4f),
                            RoundedCornerShape(6.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { uiState.onSelectBlock(blockIndex) }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Image, null, tint = p.writerBlue, modifier = Modifier.size(16.dp))
                    Text(
                        block.text.ifBlank { "Embedded Image" },
                        fontSize = (10f * scale).coerceAtLeast(8.5f).sp,
                        color = layout.paperInk
                    )
                }
            }
        }
        DocBlockType.TABLE -> {
            WsDocTableBlock(
                block = block,
                blockIndex = blockIndex,
                fontFam = fontFam,
                layout = layout,
                spBefore = spBefore,
                spAfter = spAfter,
                uiState = uiState,
                modifier = modifier
            )
        }
        DocBlockType.TEXT_BOX -> {
            if (isRichShapeOrWordArt(block)) {
                WsDocShapeOrWordArtBlock(
                    block = block,
                    blockIndex = blockIndex,
                    layout = layout,
                    uiState = uiState,
                    modifier = modifier
                )
            } else {
                val computed = remember(
                    fontFam, scaledSp, lineHeightSp, inkColor, hlColor, shadingColor,
                    textAlign, deco, st.leftIndentDp, st.indentLevel, st.rightIndentDp, scale, spBefore, spAfter
                ) {
                    WsParagraphComputedStyle(
                        fontFam = fontFam,
                        scaledSp = scaledSp,
                        lineHeightSp = lineHeightSp,
                        inkColor = inkColor,
                        hlColor = hlColor,
                        shadingColor = shadingColor,
                        textAlign = textAlign,
                        deco = deco,
                        indentStart = ((st.leftIndentDp + st.indentLevel * 16f) * scale).dp,
                        indentEnd = (st.rightIndentDp * scale).dp,
                        spBefore = spBefore,
                        spAfter = spAfter
                    )
                }
                WsDocParagraphBlock(
                    block = block,
                    blockIndex = blockIndex,
                    computed = computed,
                    layout = layout,
                    uiState = uiState,
                    modifier = modifier
                )
            }
        }
        else -> {
            val computed = remember(
                fontFam, scaledSp, lineHeightSp, inkColor, hlColor, shadingColor,
                textAlign, deco, st.leftIndentDp, st.indentLevel, st.rightIndentDp, scale, spBefore, spAfter
            ) {
                WsParagraphComputedStyle(
                    fontFam = fontFam,
                    scaledSp = scaledSp,
                    lineHeightSp = lineHeightSp,
                    inkColor = inkColor,
                    hlColor = hlColor,
                    shadingColor = shadingColor,
                    textAlign = textAlign,
                    deco = deco,
                    indentStart = ((st.leftIndentDp + st.indentLevel * 16f) * scale).dp,
                    indentEnd = (st.rightIndentDp * scale).dp,
                    spBefore = spBefore,
                    spAfter = spAfter
                )
            }
            WsDocParagraphBlock(
                block = block,
                blockIndex = blockIndex,
                computed = computed,
                layout = layout,
                uiState = uiState,
                modifier = modifier
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WsDocParagraphBlock(
    block: DocBlock,
    blockIndex: Int,
    computed: WsParagraphComputedStyle,
    layout: WsPaperPageLayoutMetrics,
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val st = block.style
    val scale = layout.scale
    val isSelected = blockIndex == uiState.safeActiveBlockIndex
    val isReadOnly = uiState.doc.isReadOnly
    val hasEdgeBorders = block.borderTop || block.borderBottom || block.borderLeft || block.borderRight
    val edgeBorderColor = remember(block.borderColorHex, layout.paperMuted) {
        hexToColor(block.borderColorHex) ?: layout.paperMuted
    }
    val edgeBorderWidthDp = (block.borderWidthDp * scale).coerceAtLeast(0.5f).dp
    val isBoxed = computed.shadingColor != Color.Transparent || st.paragraphBorder || hasEdgeBorders ||
        (!block.isExplicitStyle && block.type in listOf(DocBlockType.QUOTE, DocBlockType.CALLOUT, DocBlockType.TEXT_BOX, DocBlockType.SIGNATURE))
    val isBold = if (block.isExplicitStyle) st.bold else {
        st.bold || block.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)
    }
    val isItalic = if (block.isExplicitStyle) st.italic else {
        st.italic || block.type in listOf(DocBlockType.QUOTE, DocBlockType.SUBTITLE, DocBlockType.CITATION)
    }
    val effectiveFam = if (block.type == DocBlockType.CODE_BLOCK) FontFamily.Monospace else computed.fontFam
    var showContextMenu by remember { mutableStateOf(false) }

    // Seamless word-processor paragraph block with subtle left-edge indicator when selected
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = computed.indentStart, end = computed.indentEnd, top = computed.spBefore, bottom = computed.spAfter)
            .then(
                if (isSelected && !isReadOnly) {
                    Modifier.background(p.writerBlue.copy(alpha = 0.03f), RoundedCornerShape(3.dp))
                } else Modifier
            )
            .then(
                when {
                    hasEdgeBorders -> Modifier.drawBehind {
                        val sw = edgeBorderWidthDp.toPx()
                        if (block.borderTop) drawLine(edgeBorderColor, Offset(0f, sw / 2f), Offset(size.width, sw / 2f), sw)
                        if (block.borderBottom) drawLine(edgeBorderColor, Offset(0f, size.height - sw / 2f), Offset(size.width, size.height - sw / 2f), sw)
                        if (block.borderLeft) drawLine(edgeBorderColor, Offset(sw / 2f, 0f), Offset(sw / 2f, size.height), sw)
                        if (block.borderRight) drawLine(edgeBorderColor, Offset(size.width - sw / 2f, 0f), Offset(size.width - sw / 2f, size.height), sw)
                    }
                    st.paragraphBorder -> Modifier.border(edgeBorderWidthDp, edgeBorderColor, RoundedCornerShape(2.dp))
                    else -> Modifier
                }
            )
            .background(computed.shadingColor, RoundedCornerShape(3.dp))
            .then(if (isBoxed) Modifier.padding(horizontal = (7f * scale).dp, vertical = (5f * scale).dp) else Modifier)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { uiState.onSelectBlock(blockIndex) },
                onLongClick = {
                    uiState.onSelectBlock(blockIndex)
                    showContextMenu = true
                }
            )
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            if (isSelected && !isReadOnly && block.type !in listOf(DocBlockType.QUOTE)) {
                Box(
                    Modifier
                        .width(2.dp)
                        .height((14f * scale).dp)
                        .padding(top = 2.dp)
                        .background(p.writerBlue.copy(alpha = 0.55f), RoundedCornerShape(1.dp))
                )
                Spacer(Modifier.width(3.dp))
            }
            when (block.type) {
                DocBlockType.QUOTE -> {
                    Box(Modifier.width(3.dp).height((22f * scale).dp).background(p.writerBlue.copy(alpha = 0.65f)))
                    Spacer(Modifier.width((6f * scale).dp))
                }
                DocBlockType.BULLET -> {
                    val bulletGlyph = block.listMarker.ifBlank { "•" }
                    Text(bulletGlyph, fontSize = computed.scaledSp.sp, fontWeight = FontWeight.Bold, color = computed.inkColor, modifier = Modifier.padding(end = (5f * scale).dp))
                }
                DocBlockType.NUMBERED -> {
                    val marker = block.listMarker.ifBlank {
                        val listNumber = remember(uiState.doc.blocks, blockIndex) {
                            var count = 1
                            var prev = blockIndex - 1
                            while (prev >= 0 && uiState.doc.blocks.getOrNull(prev)?.type == DocBlockType.NUMBERED) {
                                count++
                                prev--
                            }
                            count
                        }
                        "$listNumber."
                    }
                    Text(marker, fontSize = computed.scaledSp.sp, fontWeight = if (block.isExplicitStyle) FontWeight.Normal else FontWeight.SemiBold, color = computed.inkColor, modifier = Modifier.padding(end = (5f * scale).dp))
                }
                DocBlockType.CHECKLIST -> {
                    Icon(
                        if (block.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        contentDescription = "Checklist item",
                        tint = if (block.checked) p.writerBlue else layout.paperMuted,
                        modifier = Modifier
                            .size((13f * scale).coerceAtLeast(11f).dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { uiState.onToggleChecklist(blockIndex) }
                            .padding(end = 3.dp)
                    )
                }
                else -> Unit
            }

            // Apply true first-line indent OR hanging indent (firstLineIndentDp < 0 indents wrapped lines)
            val useFirstOrHangingIndent = block.type !in listOf(
                DocBlockType.QUOTE, DocBlockType.BULLET, DocBlockType.NUMBERED, DocBlockType.CHECKLIST
            ) && st.firstLineIndentDp != 0
            val paragraphTextIndent = when {
                !useFirstOrHangingIndent -> TextIndent.None
                st.firstLineIndentDp > 0 -> TextIndent(firstLine = (st.firstLineIndentDp * scale).sp)
                else -> TextIndent(firstLine = 0.sp, restLine = (-st.firstLineIndentDp * scale).sp)
            }

            Column(modifier = Modifier.weight(1f)) {
                if (isSelected && !isReadOnly) {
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
                    // Sync only external document edits (Undo/Redo, split, AI replace) off the composition pass
                    LaunchedEffect(block.text) {
                        if (block.text != lastDispatchedText && block.text != tfValue.text) {
                            tfValue = sanitizeTextFieldValue(tfValue, block.text)
                            lastDispatchedText = block.text
                        }
                    }
                    val safeTfValue = remember(tfValue) { sanitizeTextFieldValue(tfValue, tfValue.text) }
                    val needsRichTransform = block.inlineSpans.isNotEmpty() || uiState.searchQuery.isNotBlank()
                    val richVisualTransform = remember(
                        needsRichTransform,
                        block.inlineSpans,
                        computed.inkColor,
                        computed.fontFam,
                        uiState.searchQuery
                    ) {
                        if (!needsRichTransform) {
                            VisualTransformation.None
                        } else {
                            VisualTransformation { inputText ->
                                val styled = buildEditableBlockAnnotatedString(
                                    block = block,
                                    baseColor = computed.inkColor,
                                    defaultFont = computed.fontFam,
                                    searchQuery = uiState.searchQuery,
                                    overrideText = inputText.text
                                )
                                val outText = if (styled.length == inputText.length) styled else inputText
                                TransformedText(
                                    outText,
                                    safeIdentityOffsetMapping(inputText.length, outText.length)
                                )
                            }
                        }
                    }
                    BasicTextField(
                        value = safeTfValue,
                        onValueChange = { rawNext ->
                            val nextVal = sanitizeTextFieldValue(rawNext, rawNext.text)
                            if (nextVal.text.contains('\n')) {
                                val beforeNl = nextVal.text.substringBefore('\n')
                                lastDispatchedText = beforeNl
                                tfValue = TextFieldValue(
                                    text = beforeNl,
                                    selection = TextRange(beforeNl.length),
                                    composition = null
                                )
                                uiState.onUpdateBlockText(blockIndex, nextVal.text)
                            } else {
                                val prevSel = safeTfValue.selection
                                tfValue = nextVal
                                lastDispatchedText = nextVal.text
                                // Skip host selection callbacks for collapsed caret movement during typing so parent views do not recompose per keystroke
                                if (nextVal.selection != prevSel && (!nextVal.selection.collapsed || !prevSel.collapsed || !uiState.activeSelection.collapsed)) {
                                    uiState.onSelectionChanged(blockIndex, nextVal.selection)
                                }
                                if (nextVal.text != block.text) {
                                    uiState.onUpdateBlockText(blockIndex, nextVal.text)
                                }
                            }
                        },
                        visualTransformation = richVisualTransform,
                        textStyle = TextStyle(
                            fontFamily = effectiveFam,
                            fontSize = computed.scaledSp.sp,
                            lineHeight = computed.lineHeightSp.sp,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = computed.deco,
                            textAlign = computed.textAlign,
                            textIndent = paragraphTextIndent,
                            color = computed.inkColor,
                            background = computed.hlColor,
                            baselineShift = when {
                                st.superscript -> BaselineShift.Superscript
                                st.subscript -> BaselineShift.Subscript
                                else -> null
                            }
                        ),
                        cursorBrush = SolidColor(p.writerBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    val annotated = remember(block, computed.inkColor, computed.fontFam, uiState.showFormattingMarks, uiState.searchQuery) {
                        buildStyledBlockAnnotatedString(block, computed.inkColor, computed.fontFam, uiState.showFormattingMarks, uiState.searchQuery)
                    }
                    Text(
                        text = annotated,
                        style = TextStyle(
                            fontFamily = effectiveFam,
                            fontSize = computed.scaledSp.sp,
                            lineHeight = computed.lineHeightSp.sp,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = computed.deco,
                            textAlign = computed.textAlign,
                            textIndent = paragraphTextIndent
                        ),
                        modifier = Modifier.fillMaxWidth().background(computed.hlColor)
                    )
                }
                if (!block.hyperlinkUrl.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 2.dp)) {
                        Icon(Icons.Outlined.Link, null, tint = p.writerBlue, modifier = Modifier.size(11.dp))
                        Text(block.hyperlinkUrl, fontSize = (8.5f * scale).coerceAtLeast(7.5f).sp, color = p.writerBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Crystal glass rounded hybrid context bubble: top icon+label strip + bottom formatting icons
        CrystalFloatingPopup(
            expanded = showContextMenu && !isReadOnly,
            onDismissRequest = { showContextMenu = false }
        ) {
            Row(
                modifier = Modifier
                    .width(220.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    Triple(Icons.Outlined.ContentCut, "Cut") { uiState.onClipboard("CUT") },
                    Triple(Icons.Outlined.ContentCopy, "Copy") { uiState.onClipboard("COPY") },
                    Triple(Icons.Outlined.ContentPaste, "Paste") { uiState.onClipboard("PASTE") },
                    Triple(Icons.Outlined.LibraryAdd, "Dup") { uiState.onDuplicateActiveBlock() },
                    Triple(Icons.Outlined.DeleteOutline, "Del") { uiState.onDeleteActiveBlock() }
                ).forEach { (ico, lbl, act) ->
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .springPressScale()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { act(); showContextMenu = false }
                            .padding(horizontal = 5.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Icon(ico, contentDescription = lbl, tint = if (lbl == "Del") Color(0xFFDC2626) else p.textPrimary, modifier = Modifier.size(16.dp))
                        Text(lbl, fontSize = 8.5.sp, color = p.textSecondary, maxLines = 1)
                    }
                }
            }
            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
            Row(
                modifier = Modifier
                    .width(220.dp)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    Triple(Icons.Outlined.FormatBold, "Bold", st.bold) to { uiState.onUpdateBlockStyle { copy(bold = !bold) } },
                    Triple(Icons.Outlined.FormatItalic, "Italic", st.italic) to { uiState.onUpdateBlockStyle { copy(italic = !italic) } },
                    Triple(Icons.Outlined.FormatClear, "Clear Formatting", false) to { uiState.onClearFormatting() },
                    Triple(Icons.Outlined.Add, "New Paragraph Below", false) to { uiState.onAddParagraphAfter(blockIndex) }
                ).forEach { (meta, act) ->
                    val (ico, desc, active) = meta
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .springPressScale()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) p.writerBlue.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { act(); showContextMenu = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            ico,
                            contentDescription = desc,
                            tint = if (active || desc.startsWith("New")) p.writerBlue else p.textPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}
