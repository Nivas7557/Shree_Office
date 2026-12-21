package shree.office.worksuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.HorizontalAlign

@Composable
fun WsEditableDocBlock(
    block: DocBlock,
    blockIndex: Int,
    isSelected: Boolean,
    isReadOnly: Boolean,
    paperInk: Color,
    paperMuted: Color,
    scale: Float,
    showFormattingMarks: Boolean,
    searchQuery: String,
    onSelect: () -> Unit,
    onTextChange: (String) -> Unit,
    onTableCellChange: (row: Int, col: Int, value: String) -> Unit,
    onToggleChecklist: () -> Unit,
    onAddParagraphAfter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val st = block.style
    val fontFam = wsComposeFontFamily(st.fontFamily)

    val baseSp = when (block.type) {
        DocBlockType.TITLE -> st.fontSizeSp.coerceAtLeast(20f)
        DocBlockType.SUBTITLE -> st.fontSizeSp.coerceAtLeast(13.5f)
        DocBlockType.HEADING_1 -> st.fontSizeSp.coerceAtLeast(16.5f)
        DocBlockType.HEADING_2 -> st.fontSizeSp.coerceAtLeast(14f)
        DocBlockType.HEADING_3 -> st.fontSizeSp.coerceAtLeast(12.5f)
        DocBlockType.FOOTNOTE -> st.fontSizeSp.coerceAtMost(9.5f)
        else -> st.fontSizeSp
    }
    val scaledSp = (baseSp * scale).coerceAtLeast(7.5f)
    val lineHeightSp = (scaledSp * st.lineSpacing.coerceIn(1.0f, 2.5f))
    val inkColor = hexToColor(st.textColorHex) ?: when (block.type) {
        DocBlockType.SUBTITLE, DocBlockType.FOOTNOTE -> paperMuted
        DocBlockType.HEADING_1 -> if (paperInk.red < 0.5f) Color(0xFF1F4E79) else paperInk
        DocBlockType.HEADING_2 -> if (paperInk.red < 0.5f) Color(0xFF2E75B6) else paperInk
        else -> paperInk
    }
    val hlColor = hexToColor(st.highlightColorHex) ?: Color.Transparent
    val shadingColor = hexToColor(st.paragraphShadingHex) ?: when (block.type) {
        DocBlockType.CALLOUT, DocBlockType.TEXT_BOX -> Color(0xFFEEF2FF)
        DocBlockType.CODE_BLOCK -> Color(0xFFF1F5F9)
        DocBlockType.TOC -> Color(0xFFF8FAFC)
        DocBlockType.EQUATION -> Color(0xFFF5F3FF)
        else -> Color.Transparent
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
    val indentStart = ((st.leftIndentDp + st.indentLevel * 16f) * scale).dp
    val indentEnd = (st.rightIndentDp * scale).dp
    val spBefore = (st.spaceBeforeDp * scale).dp
    val spAfter = (st.spaceAfterDp * scale).dp

    when (block.type) {
        DocBlockType.DIVIDER -> {
            Box(modifier = modifier.fillMaxWidth().padding(vertical = (6f * scale).dp).clickable(onClick = onSelect)) {
                HorizontalDivider(
                    color = if (isSelected) p.writerBlue else paperMuted.copy(alpha = 0.45f),
                    thickness = if (isSelected) 1.5.dp else 0.9.dp
                )
            }
        }
        DocBlockType.IMAGE -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(top = spBefore, bottom = spAfter)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFF1F5F9))
                    .border(if (isSelected) 1.2.dp else 0.7.dp, if (isSelected) p.writerBlue else paperMuted.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    .clickable(onClick = onSelect)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Image, null, tint = p.writerBlue, modifier = Modifier.size(20.dp))
                Text(block.text.ifBlank { "Embedded Image (${block.imageUri?.takeLast(20) ?: "photo"})" }, fontSize = (10f * scale).coerceAtLeast(8.5f).sp, color = paperInk)
            }
        }
        DocBlockType.TABLE -> {
            WsDocTableBlock(
                block = block,
                isSelected = isSelected,
                isReadOnly = isReadOnly,
                fontFam = fontFam,
                paperInk = paperInk,
                paperMuted = paperMuted,
                scale = scale,
                spBefore = spBefore,
                spAfter = spAfter,
                onSelect = onSelect,
                onTableCellChange = onTableCellChange,
                modifier = modifier
            )
        }
        else -> {
            WsDocParagraphBlock(
                block = block,
                blockIndex = blockIndex,
                isSelected = isSelected,
                isReadOnly = isReadOnly,
                fontFam = fontFam,
                scaledSp = scaledSp,
                lineHeightSp = lineHeightSp,
                inkColor = inkColor,
                paperMuted = paperMuted,
                hlColor = hlColor,
                shadingColor = shadingColor,
                textAlign = textAlign,
                deco = deco,
                indentStart = indentStart,
                indentEnd = indentEnd,
                spBefore = spBefore,
                spAfter = spAfter,
                scale = scale,
                showFormattingMarks = showFormattingMarks,
                searchQuery = searchQuery,
                onSelect = onSelect,
                onTextChange = onTextChange,
                onToggleChecklist = onToggleChecklist,
                onAddParagraphAfter = onAddParagraphAfter,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun WsDocTableBlock(
    block: DocBlock,
    isSelected: Boolean,
    isReadOnly: Boolean,
    fontFam: FontFamily,
    paperInk: Color,
    paperMuted: Color,
    scale: Float,
    spBefore: Dp,
    spAfter: Dp,
    onSelect: () -> Unit,
    onTableCellChange: (Int, Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = spBefore, bottom = spAfter)
            .border(if (isSelected) 1.2.dp else 0.7.dp, if (isSelected) p.writerBlue else paperMuted.copy(alpha = 0.55f))
            .clickable(onClick = onSelect)
    ) {
        block.tableRows.forEachIndexed { rIdx, row ->
            val isHdr = rIdx == 0 && block.tableHeaderStyled
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        when {
                            isHdr -> Color(0xFF1F4E79).copy(alpha = 0.12f)
                            block.tableBandedRows && rIdx % 2 == 0 -> Color(0xFFF8FAFC)
                            else -> Color.Transparent
                        }
                    )
            ) {
                row.forEachIndexed { cIdx, cellVal ->
                    BasicTextField(
                        value = cellVal,
                        readOnly = isReadOnly,
                        onValueChange = { onTableCellChange(rIdx, cIdx, it) },
                        textStyle = TextStyle(
                            fontFamily = fontFam,
                            fontSize = (9.5f * scale).coerceAtLeast(7.5f).sp,
                            fontWeight = if (isHdr) FontWeight.Bold else FontWeight.Normal,
                            color = paperInk
                        ),
                        cursorBrush = SolidColor(p.writerBlue),
                        modifier = Modifier
                            .weight(1f)
                            .border(0.45.dp, paperMuted.copy(alpha = 0.45f))
                            .padding(horizontal = (4f * scale).coerceAtLeast(3f).dp, vertical = (4f * scale).coerceAtLeast(3f).dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WsDocParagraphBlock(
    block: DocBlock,
    blockIndex: Int,
    isSelected: Boolean,
    isReadOnly: Boolean,
    fontFam: FontFamily,
    scaledSp: Float,
    lineHeightSp: Float,
    inkColor: Color,
    paperMuted: Color,
    hlColor: Color,
    shadingColor: Color,
    textAlign: TextAlign,
    deco: TextDecoration,
    indentStart: Dp,
    indentEnd: Dp,
    spBefore: Dp,
    spAfter: Dp,
    scale: Float,
    showFormattingMarks: Boolean,
    searchQuery: String,
    onSelect: () -> Unit,
    onTextChange: (String) -> Unit,
    onToggleChecklist: () -> Unit,
    onAddParagraphAfter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val st = block.style
    val isBoxed = shadingColor != Color.Transparent || st.paragraphBorder ||
        block.type in listOf(DocBlockType.QUOTE, DocBlockType.CALLOUT, DocBlockType.TEXT_BOX, DocBlockType.SIGNATURE)
    val isBold = st.bold || block.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)
    val isItalic = st.italic || block.type in listOf(DocBlockType.QUOTE, DocBlockType.SUBTITLE, DocBlockType.CITATION)
    val effectiveFam = if (block.type == DocBlockType.CODE_BLOCK) FontFamily.Monospace else fontFam

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = indentStart, end = indentEnd, top = spBefore, bottom = spAfter)
            .then(
                if (isSelected && !isReadOnly) {
                    Modifier.border(0.8.dp, p.writerBlue.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
                } else Modifier
            )
            .then(if (st.paragraphBorder) Modifier.border(0.8.dp, paperMuted, RoundedCornerShape(3.dp)) else Modifier)
            .background(shadingColor, RoundedCornerShape(3.dp))
            .then(if (isBoxed) Modifier.padding(horizontal = (7f * scale).dp, vertical = (5f * scale).dp) else Modifier)
            .clickable(onClick = onSelect)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            when (block.type) {
                DocBlockType.QUOTE -> {
                    Box(Modifier.width(3.dp).height((22f * scale).dp).background(p.writerBlue.copy(alpha = 0.65f)))
                    Spacer(Modifier.width((6f * scale).dp))
                }
                DocBlockType.BULLET -> {
                    Text("•", fontSize = scaledSp.sp, fontWeight = FontWeight.Bold, color = inkColor, modifier = Modifier.padding(end = (5f * scale).dp))
                }
                DocBlockType.NUMBERED -> {
                    Text("${blockIndex + 1}.", fontSize = scaledSp.sp, fontWeight = FontWeight.SemiBold, color = inkColor, modifier = Modifier.padding(end = (5f * scale).dp))
                }
                DocBlockType.CHECKLIST -> {
                    Icon(
                        if (block.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        contentDescription = "Checklist item",
                        tint = if (block.checked) p.writerBlue else paperMuted,
                        modifier = Modifier.size((13f * scale).coerceAtLeast(11f).dp).clickable(onClick = onToggleChecklist).padding(end = 3.dp)
                    )
                }
                else -> if (st.firstLineIndentDp > 0) {
                    Spacer(Modifier.width((st.firstLineIndentDp * scale).dp))
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                if (isSelected && !isReadOnly) {
                    BasicTextField(
                        value = block.text,
                        onValueChange = onTextChange,
                        textStyle = TextStyle(
                            fontFamily = effectiveFam,
                            fontSize = scaledSp.sp,
                            lineHeight = lineHeightSp.sp,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = deco,
                            textAlign = textAlign,
                            color = inkColor,
                            background = hlColor,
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
                    val annotated = remember(block, inkColor, fontFam, showFormattingMarks, searchQuery) {
                        buildStyledBlockAnnotatedString(block, inkColor, fontFam, showFormattingMarks, searchQuery)
                    }
                    Text(
                        text = annotated,
                        fontFamily = effectiveFam,
                        fontSize = scaledSp.sp,
                        lineHeight = lineHeightSp.sp,
                        fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = deco,
                        textAlign = textAlign,
                        modifier = Modifier.fillMaxWidth().background(hlColor)
                    )
                }
                if (!block.hyperlinkUrl.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 2.dp)) {
                        Icon(Icons.Outlined.Link, null, tint = p.writerBlue, modifier = Modifier.size(11.dp))
                        Text(block.hyperlinkUrl, fontSize = (8.5f * scale).coerceAtLeast(7.5f).sp, color = p.writerBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (isSelected && !isReadOnly) {
                Box(
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(p.writerPillBg)
                        .clickable(onClick = onAddParagraphAfter),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Add, "Add paragraph below", tint = p.writerBlue, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}
