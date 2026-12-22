package shree.office.officesuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun WsHorizontalRuler(
    pageWidthDp: Float,
    marginLeftDp: Float,
    marginRightDp: Float,
    activeLeftIndentDp: Float,
    activeFirstLineDp: Float,
    leftSpacerDp: Float,
    hScrollOffset: Int,
    onAdjustIndentDp: ((Float) -> Unit)? = null,
    onAdjustMarginDp: ((Float) -> Unit)? = null
) {
    val p = LocalWsPalette.current
    val density = LocalDensity.current
    val bg = if (p.isDark) Color(0xFF1E2430) else Color(0xFFF1F5F9)
    val marginShade = if (p.isDark) Color(0xFF334155) else Color(0xFFDCE3EC)
    val tickCol = if (p.isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val accent = p.writerBlue
    val isInteractive = onAdjustIndentDp != null || onAdjustMarginDp != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .background(bg)
            .border(0.5.dp, p.divider)
    ) {
        if (leftSpacerDp > 0f) {
            Box(Modifier.width(leftSpacerDp.dp).fillMaxHeight().background(bg))
        }
        // Clip ruler track and translate in sync with the horizontally scrolled page canvas
        Box(
            modifier = Modifier.weight(1f).fillMaxHeight().clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .width(pageWidthDp.dp)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = -hScrollOffset.toFloat() }
                    .then(
                        if (isInteractive) Modifier.pointerInput(pageWidthDp, marginLeftDp, activeLeftIndentDp) {
                            var dragTargetIndent = true
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val mlPx = (marginLeftDp / pageWidthDp.coerceAtLeast(1f)) * w
                                    val indentPx = mlPx + (activeLeftIndentDp / pageWidthDp.coerceAtLeast(1f)) * w
                                    dragTargetIndent = onAdjustMarginDp == null ||
                                        abs(startOffset.x - indentPx) <= abs(startOffset.x - mlPx) + 8f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val dpDelta = with(density) { dragAmount.toDp().value }
                                    if (dragTargetIndent) {
                                        onAdjustIndentDp?.invoke(dpDelta)
                                    } else {
                                        onAdjustMarginDp?.invoke(dpDelta)
                                    }
                                }
                            )
                        } else Modifier
                    )
                    .testTag("ws_writer_horizontal_ruler")
            ) {
                val w = size.width
                val h = size.height
                val ml = (marginLeftDp / pageWidthDp.coerceAtLeast(1f)) * w
                val mr = (marginRightDp / pageWidthDp.coerceAtLeast(1f)) * w
                drawRect(marginShade, Offset.Zero, Size(ml, h))
                drawRect(marginShade, Offset(w - mr, 0f), Size(mr, h))
                drawRect(
                    Color.White.copy(alpha = if (p.isDark) 0.14f else 0.92f),
                    Offset(ml, 2f),
                    Size((w - ml - mr).coerceAtLeast(1f), h - 4f)
                )

                val tickCount = 32
                for (i in 0..tickCount) {
                    val x = (w * i) / tickCount
                    val tickH = when {
                        i % 4 == 0 -> h * 0.55f
                        i % 2 == 0 -> h * 0.35f
                        else -> h * 0.22f
                    }
                    drawLine(tickCol, Offset(x, h - tickH), Offset(x, h), strokeWidth = 1f)
                }

                // Subtle margin divider line for easy drag grabbing
                drawLine(accent.copy(alpha = 0.45f), Offset(ml, 2f), Offset(ml, h - 2f), strokeWidth = 1.2f)

                val leftMarkerX = (ml + (activeLeftIndentDp / pageWidthDp.coerceAtLeast(1f)) * w).coerceIn(0f, w)
                val firstMarkerX = (leftMarkerX + (activeFirstLineDp / pageWidthDp.coerceAtLeast(1f)) * w).coerceIn(0f, w)
                val triTop = Path().apply {
                    moveTo(firstMarkerX - 4.5f, 1f)
                    lineTo(firstMarkerX + 4.5f, 1f)
                    lineTo(firstMarkerX, 8f)
                    close()
                }
                drawPath(triTop, accent)
                drawRect(accent, Offset(leftMarkerX - 3.5f, h - 7f), Size(7f, 6f))
            }
        }
    }
}

@Composable
fun WsVerticalRuler() {
    val p = LocalWsPalette.current
    val bg = if (p.isDark) Color(0xFF1E2430) else Color(0xFFF1F5F9)
    val tickCol = if (p.isDark) Color(0xFF64748B) else Color(0xFF94A3B8)
    Canvas(
        modifier = Modifier
            .width(18.dp)
            .fillMaxHeight()
            .background(bg)
    ) {
        val step = 18f
        var y = 12f
        var idx = 0
        while (y < size.height) {
            val len = if (idx % 4 == 0) size.width * 0.65f else if (idx % 2 == 0) size.width * 0.4f else size.width * 0.25f
            drawLine(tickCol, Offset(size.width - len, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
            idx++
        }
    }
}

// Editorial Mobile Read Mode Canvas with sticky reader controls, progress indicator, and rich block styling
@Composable
fun WsWriterReadModeCanvas(
    doc: DocDocument,
    paperBg: Color,
    paperInk: Color,
    paperMuted: Color,
    searchQuery: String,
    modifier: Modifier = Modifier,
    onSwitchToPrintLayout: (() -> Unit)? = null
) {
    val p = LocalWsPalette.current
    val scrollState = rememberScrollState()
    var readerFontScale by remember { mutableFloatStateOf(1.0f) }
    // 0 = Document Default, 1 = Warm Sepia, 2 = Night Slate
    var readerThemeIdx by remember { mutableIntStateOf(0) }

    val (effBg, effInk, effMuted) = when (readerThemeIdx) {
        1 -> Triple(Color(0xFFFBF5E8), Color(0xFF2D2218), Color(0xFF7B6753))
        2 -> Triple(Color(0xFF111827), Color(0xFFF1F5F9), Color(0xFF94A3B8))
        else -> Triple(paperBg, paperInk, paperMuted)
    }
    val chromeBg = when (readerThemeIdx) {
        1 -> Color(0xFFF3E9D4)
        2 -> Color(0xFF1E293B)
        else -> if (p.isDark) Color(0xFF1A2232) else Color(0xFFF1F5F9)
    }
    val chromeInk = when (readerThemeIdx) {
        1 -> Color(0xFF2D2218)
        2 -> Color(0xFFF1F5F9)
        else -> p.textPrimary
    }

    val totalWords = remember(doc.blocks) { doc.countWords() }
    val estMinutes = remember(totalWords) { ((totalWords + 179) / 180).coerceAtLeast(1) }
    val scrollFraction = if (scrollState.maxValue > 0) {
        (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
    } else 1f

    Column(modifier = modifier.fillMaxSize().background(effBg)) {
        // Sticky Mobile Reader Control Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(chromeBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, tint = p.writerBlue, modifier = Modifier.size(15.dp))
                Text(
                    text = "${totalWords}w • ~${estMinutes}m read",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = chromeInk,
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                // Paper Theme Pills
                listOf(
                    Triple(0, "Crisp", Color(0xFFFFFFFF)),
                    Triple(1, "Sepia", Color(0xFFFBF5E8)),
                    Triple(2, "Night", Color(0xFF111827))
                ).forEach { (idx, lbl, dotCol) ->
                    val sel = readerThemeIdx == idx
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(if (sel) p.writerBlue.copy(alpha = 0.16f) else Color.Transparent)
                            .border(0.7.dp, if (sel) p.writerBlue else effMuted.copy(alpha = 0.35f), CircleShape)
                            .clickable { readerThemeIdx = idx }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotCol)
                                .border(0.7.dp, effMuted.copy(alpha = 0.5f), CircleShape)
                        )
                        Text(
                            lbl,
                            fontSize = 10.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) p.writerBlue else chromeInk
                        )
                    }
                }
                // Reader Font Scale Stepper (A- / 100% / A+)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(effMuted.copy(alpha = 0.12f))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        "A−",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = chromeInk,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { readerFontScale = (readerFontScale - 0.1f).coerceIn(0.8f, 1.5f) }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                    Text(
                        "${(readerFontScale * 100).roundToInt()}%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.writerBlue
                    )
                    Text(
                        "A+",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = chromeInk,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { readerFontScale = (readerFontScale + 0.1f).coerceIn(0.8f, 1.5f) }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
                if (onSwitchToPrintLayout != null) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(p.writerBlue)
                            .clickable(onClick = onSwitchToPrintLayout)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Switch to Print View", tint = Color.White, modifier = Modifier.size(12.dp))
                        Text("Edit", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
            // Live reading progress strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(effMuted.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(scrollFraction.coerceAtLeast(0.03f))
                        .fillMaxHeight()
                        .background(p.writerBlue)
                )
            }
        }

        // Centered Editorial Document Stream
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                var pageSectionNum = 1
                doc.blocks.forEachIndexed { blkIdx, blk ->
                    val st = blk.style
                    when (blk.type) {
                        DocBlockType.DIVIDER -> {
                            HorizontalDivider(color = effMuted.copy(alpha = 0.30f), modifier = Modifier.padding(vertical = 8.dp))
                        }
                        DocBlockType.PAGE_BREAK -> {
                            pageSectionNum++
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f), color = effMuted.copy(alpha = 0.25f))
                                Text(
                                    "Page $pageSectionNum",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = effMuted,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(effMuted.copy(alpha = 0.12f))
                                        .padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f), color = effMuted.copy(alpha = 0.25f))
                            }
                        }
                        DocBlockType.IMAGE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(effMuted.copy(alpha = 0.08f))
                                    .border(0.7.dp, effMuted.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!blk.imageUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = blk.imageUri,
                                        contentDescription = blk.text.ifBlank { "Document image" },
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(210.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                if (blk.text.isNotBlank()) {
                                    Text(blk.text, fontSize = 11.5.sp, color = effMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        DocBlockType.TABLE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(0.8.dp, effMuted.copy(alpha = 0.32f), RoundedCornerShape(10.dp))
                            ) {
                                blk.tableRows.forEachIndexed { r, row ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(
                                                when {
                                                    r == 0 -> p.writerBlue.copy(alpha = 0.12f)
                                                    r % 2 == 1 -> effMuted.copy(alpha = 0.05f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                    ) {
                                        row.forEach { cell ->
                                            Text(
                                                text = cell,
                                                fontSize = (13.5f * readerFontScale).sp,
                                                fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal,
                                                color = effInk,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .border(0.4.dp, effMuted.copy(alpha = 0.22f))
                                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            if (blk.text.isBlank()) {
                                Spacer(Modifier.height((6f * readerFontScale).dp))
                                return@forEachIndexed
                            }
                            val baseSize = when (blk.type) {
                                DocBlockType.TITLE -> 23f
                                DocBlockType.HEADING_1 -> 19.5f
                                DocBlockType.HEADING_2 -> 17f
                                DocBlockType.HEADING_3 -> 15f
                                DocBlockType.FOOTNOTE -> 12.5f
                                else -> st.fontSizeSp.coerceIn(11f, 20f).let { if (it < 13f) 14.5f else it }
                            } * readerFontScale
                            val textAlign = when (st.align) {
                                HorizontalAlign.CENTER -> TextAlign.Center
                                HorizontalAlign.RIGHT -> TextAlign.End
                                HorizontalAlign.JUSTIFY -> TextAlign.Justify
                                HorizontalAlign.LEFT -> TextAlign.Start
                            }
                            val blockTextColor = hexToColor(st.textColorHex)?.let { col ->
                                // Ensure dark custom inks stay legible on Night Slate reader mode
                                if (readerThemeIdx == 2 && (col.red + col.green + col.blue) < 0.9f) effInk else col
                            } ?: effInk
                            val annotated = remember(blk, blockTextColor, searchQuery) {
                                buildStyledBlockAnnotatedString(blk, blockTextColor, wsComposeFontFamily(st.fontFamily), false, searchQuery)
                            }
                            val isCardBlock = blk.type in listOf(DocBlockType.QUOTE, DocBlockType.CALLOUT, DocBlockType.TEXT_BOX, DocBlockType.CODE_BLOCK)
                            val cardModifier = if (isCardBlock) {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(effMuted.copy(alpha = 0.09f))
                                    .border(0.6.dp, effMuted.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = (st.leftIndentDp * 0.75f).coerceIn(0f, 110f).dp,
                                        end = (st.rightIndentDp * 0.75f).coerceIn(0f, 90f).dp,
                                        top = (st.spaceBeforeDp * 0.6f).dp,
                                        bottom = (st.spaceAfterDp * 0.6f).dp
                                    )
                            }

                            Row(modifier = cardModifier, verticalAlignment = Alignment.Top) {
                                when (blk.type) {
                                    DocBlockType.QUOTE -> {
                                        Box(Modifier.width(3.dp).height(22.dp).background(p.writerBlue, RoundedCornerShape(2.dp)))
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    DocBlockType.BULLET -> {
                                        Text("•", fontSize = baseSize.sp, fontWeight = FontWeight.Bold, color = p.writerBlue, modifier = Modifier.padding(end = 8.dp))
                                    }
                                    DocBlockType.NUMBERED -> {
                                        val num = remember(doc.blocks, blkIdx) {
                                            var c = 1; var pv = blkIdx - 1
                                            while (pv >= 0 && doc.blocks.getOrNull(pv)?.type == DocBlockType.NUMBERED) { c++; pv-- }
                                            c
                                        }
                                        Text("$num.", fontSize = baseSize.sp, fontWeight = FontWeight.SemiBold, color = p.writerBlue, modifier = Modifier.padding(end = 8.dp))
                                    }
                                    DocBlockType.CHECKLIST -> {
                                        Icon(
                                            if (blk.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = if (blk.checked) p.writerBlue else effMuted,
                                            modifier = Modifier.padding(top = 3.dp, end = 8.dp).size(16.dp)
                                        )
                                    }
                                    else -> Unit
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = annotated,
                                        fontFamily = if (blk.type == DocBlockType.CODE_BLOCK) FontFamily.Monospace else wsComposeFontFamily(st.fontFamily),
                                        fontSize = baseSize.sp,
                                        lineHeight = (baseSize * st.lineSpacing.coerceIn(1.15f, 2.2f)).sp,
                                        fontWeight = if (st.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)) FontWeight.Bold else FontWeight.Normal,
                                        fontStyle = if (st.italic || blk.type == DocBlockType.QUOTE) FontStyle.Italic else FontStyle.Normal,
                                        textDecoration = if (st.underline) TextDecoration.Underline else TextDecoration.None,
                                        textAlign = textAlign,
                                        style = TextStyle(
                                            textIndent = when {
                                                st.firstLineIndentDp > 0 -> TextIndent(firstLine = (st.firstLineIndentDp * 0.75f).sp)
                                                st.firstLineIndentDp < 0 -> TextIndent(firstLine = 0.sp, restLine = (-st.firstLineIndentDp * 0.75f).sp)
                                                else -> TextIndent.None
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (!blk.hyperlinkUrl.isNullOrBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(top = 3.dp)
                                        ) {
                                            Icon(Icons.Outlined.Link, null, tint = p.writerBlue, modifier = Modifier.size(12.dp))
                                            Text(blk.hyperlinkUrl, fontSize = 11.sp, color = p.writerBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(36.dp))
            }
        }
    }
}

// Desktop Document Bottom Status Bar with centered Reset 100% zoom trigger and view mode toggles
@Composable
fun WsWriterStatusBar(
    currentPage: Int,
    totalPages: Int,
    wordCount: Int,
    viewMode: WsWriterViewMode,
    zoomPercent: Int,
    onOpenEditor: () -> Unit,
    onSetViewMode: (WsWriterViewMode) -> Unit,
    onZoomChange: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    val normalizedZoom = if (zoomPercent <= 0) 100 else zoomPercent
    val isOutOfResetRange = normalizedZoom != 100

    HorizontalDivider(thickness = 0.55.dp, color = p.divider)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.statusBarBg)
            .navigationBarsPadding()
            .height(38.dp)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left section: Page counter & clickable word count
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Pg $currentPage/$totalPages",
                    fontSize = 10.5.sp,
                    color = p.textSecondary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                val readMinutes = kotlin.math.ceil(wordCount / 200f).toInt().coerceAtLeast(1)
                Text(
                    text = "${wordCount}w • ~${readMinutes}m",
                    fontSize = 10.5.sp,
                    color = p.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenEditor)
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                        .testTag("writer_status_word_read_time")
                )
            }

            // Center section: Reset 100% pill shown only when zoom differs from 100%
            AnimatedVisibility(
                visible = isOutOfResetRange,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(p.writerBlue.copy(alpha = 0.14f))
                        .border(0.55.dp, p.writerBlue.copy(alpha = 0.45f), CircleShape)
                        .clickable { onZoomChange(100) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("status_reset_zoom_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset 100%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.writerBlue,
                        maxLines = 1
                    )
                }
            }

            // Right section: Read / Print / Page Break views + Zoom control
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (viewMode == WsWriterViewMode.READ_MODE) p.writerPillBg else Color.Transparent)
                        .clickable { onSetViewMode(WsWriterViewMode.READ_MODE) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, "Read Mode", tint = if (viewMode == WsWriterViewMode.READ_MODE) p.writerBlue else p.textMuted, modifier = Modifier.size(14.dp))
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (viewMode == WsWriterViewMode.PRINT_LAYOUT) p.writerPillBg else Color.Transparent)
                        .clickable { onSetViewMode(WsWriterViewMode.PRINT_LAYOUT) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Description, "Print Layout", tint = if (viewMode == WsWriterViewMode.PRINT_LAYOUT) p.writerBlue else p.textMuted, modifier = Modifier.size(14.dp))
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (viewMode == WsWriterViewMode.PAGE_BREAK) p.writerPillBg else Color.Transparent)
                        .clickable { onSetViewMode(WsWriterViewMode.PAGE_BREAK) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.InsertPageBreak, "Page Break View", tint = if (viewMode == WsWriterViewMode.PAGE_BREAK) p.writerBlue else p.textMuted, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.width(4.dp))
                // Compact read-only zoom % badge (pinch-to-zoom handles zooming; centered pill resets to 100%)
                Text(
                    text = "$normalizedZoom%",
                    fontSize = 10.sp,
                    color = if (isOutOfResetRange) p.writerBlue else p.textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { if (isOutOfResetRange) onZoomChange(100) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}
