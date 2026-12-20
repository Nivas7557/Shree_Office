package shree.office.worksuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.InkPoint
import shree.office.model.InkStroke
import shree.office.ui.components.twoFingerPinchZoom
import shree.office.ui.screens.DocPaginatedPage
import shree.office.ui.screens.computeDocPageMetrics
import shree.office.ui.screens.paginateDocBlocks
import kotlin.math.roundToInt

// TRUE Desktop MS Word 2021 Paginated Print Layout Canvas (with rulers, margins, columns,
// rich per-block editing, tables, watermarks, headers/footers, ink overlay) + Mobile Read Mode!
@Composable
fun WsWriterDesktopCanvas(
    doc: DocDocument,
    activeBlockIndex: Int,
    viewMode: WsWriterViewMode,
    showRuler: Boolean,
    showFormattingMarks: Boolean,
    drawKind: WsWriterDrawKind,
    drawColorHex: String,
    drawWidthPt: Float,
    searchQuery: String,
    zoomPercent: Int, // 0 = auto-fit page width
    jumpToPageRequest: Int?,
    onJumpHandled: () -> Unit,
    onSelectBlock: (Int) -> Unit,
    onUpdateBlockText: (Int, String) -> Unit,
    onUpdateTableCell: (blockIdx: Int, row: Int, col: Int, value: String) -> Unit,
    onToggleChecklist: (Int) -> Unit,
    onAddParagraphAfter: (Int) -> Unit,
    onAddInkStroke: (InkStroke) -> Unit,
    onEraseInkNear: (Float, Float) -> Unit,
    onPinchZoom: (Float) -> Unit,
    onPageChanged: (currentPage: Int, totalPages: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val paperBg = doc.pageSetup.paperTheme.paperBgColor()
    val paperInk = doc.pageSetup.paperTheme.paperInkColor()
    val paperMuted = doc.pageSetup.paperTheme.paperMutedInk()
    val metrics = remember(doc.pageSetup) { computeDocPageMetrics(doc.pageSetup) }
    val pages = remember(doc.blocks, metrics, doc.pageSetup.columnCount) {
        paginateDocBlocks(doc.blocks, metrics, doc.pageSetup.columnCount)
    }

    LaunchedEffect(pages.size) {
        onPageChanged(1, pages.size)
    }

    // Mobile Reading Mode ONLY (clean reflowed read-only view)
    if (viewMode == WsWriterViewMode.READ_MODE) {
        WsWriterReadModeCanvas(
            doc = doc,
            paperBg = paperBg,
            paperInk = paperInk,
            paperMuted = paperMuted,
            searchQuery = searchQuery,
            modifier = modifier
        )
        return
    }

    val deskColor = if (p.isDark) Color(0xFF141821) else Color(0xFFE5E9F0)
    val listState = rememberLazyListState()

    LaunchedEffect(listState.firstVisibleItemIndex, pages.size) {
        onPageChanged((listState.firstVisibleItemIndex + 1).coerceIn(1, pages.size), pages.size)
    }

    LaunchedEffect(jumpToPageRequest) {
        val target = jumpToPageRequest ?: return@LaunchedEffect
        val idx = (target - 1).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        listState.animateScrollToItem(idx)
        onJumpHandled()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(deskColor)
            .twoFingerPinchZoom(onZoomFactor = onPinchZoom)
    ) {
        val availableWidthDp = (maxWidth.value - if (showRuler) 38f else 20f).coerceAtLeast(220f)
        val fitScale = (availableWidthDp / metrics.pageWidthDp).coerceIn(0.45f, 1.35f)
        val effectiveScale = if (zoomPercent <= 0) fitScale else (zoomPercent / 100f).coerceIn(0.45f, 1.85f)
        val scaledPageW = if (viewMode == WsWriterViewMode.WEB_LAYOUT) availableWidthDp else metrics.pageWidthDp * effectiveScale
        val scaledPageH = metrics.pageHeightDp * effectiveScale
        val hScroll = rememberScrollState()

        Column(modifier = Modifier.fillMaxSize()) {
            // Horizontal Desktop Ruler (matches MS Word / reference video)
            if (showRuler && viewMode == WsWriterViewMode.PRINT_LAYOUT) {
                WsHorizontalRuler(
                    pageWidthDp = scaledPageW,
                    marginLeftDp = metrics.marginHorizontalDp * effectiveScale,
                    marginRightDp = metrics.marginHorizontalDp * effectiveScale,
                    activeLeftIndentDp = (doc.blocks.getOrNull(activeBlockIndex)?.style?.leftIndentDp ?: 0f) * effectiveScale,
                    activeFirstLineDp = (doc.blocks.getOrNull(activeBlockIndex)?.style?.firstLineIndentDp ?: 0) * effectiveScale,
                    leftSpacerDp = if (showRuler) 18f else 0f,
                    hScrollOffset = hScroll.value
                )
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Vertical Ruler strip along desk left edge
                if (showRuler && viewMode == WsWriterViewMode.PRINT_LAYOUT) {
                    WsVerticalRuler()
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .horizontalScroll(hScroll, enabled = scaledPageW > availableWidthDp + 4f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.width((scaledPageW + 20f).dp),
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        items(pages, key = { it.pageNumber }) { page ->
                            WsPhysicalPaperPage(
                                page = page,
                                doc = doc,
                                pageWidthDp = scaledPageW,
                                minPageHeightDp = if (viewMode == WsWriterViewMode.WEB_LAYOUT) 420f else scaledPageH,
                                scale = if (viewMode == WsWriterViewMode.WEB_LAYOUT) 1f else effectiveScale,
                                marginH = metrics.marginHorizontalDp * effectiveScale,
                                marginTop = metrics.marginTopDp * effectiveScale,
                                marginBottom = metrics.marginBottomDp * effectiveScale,
                                paperBg = paperBg,
                                paperInk = paperInk,
                                paperMuted = paperMuted,
                                activeBlockIndex = activeBlockIndex,
                                showFormattingMarks = showFormattingMarks,
                                drawKind = drawKind,
                                drawColorHex = drawColorHex,
                                drawWidthPt = drawWidthPt,
                                searchQuery = searchQuery,
                                onSelectBlock = onSelectBlock,
                                onUpdateBlockText = onUpdateBlockText,
                                onUpdateTableCell = onUpdateTableCell,
                                onToggleChecklist = onToggleChecklist,
                                onAddParagraphAfter = onAddParagraphAfter,
                                onAddInkStroke = onAddInkStroke,
                                onEraseInkNear = onEraseInkNear
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WsHorizontalRuler(
    pageWidthDp: Float,
    marginLeftDp: Float,
    marginRightDp: Float,
    activeLeftIndentDp: Float,
    activeFirstLineDp: Float,
    leftSpacerDp: Float,
    hScrollOffset: Int
) {
    val p = LocalWsPalette.current
    val bg = if (p.isDark) Color(0xFF1E2430) else Color(0xFFF1F5F9)
    val marginShade = if (p.isDark) Color(0xFF334155) else Color(0xFFDCE3EC)
    val tickCol = if (p.isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val accent = p.writerBlue

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .background(bg)
            .border(0.5.dp, p.divider)
    ) {
        if (leftSpacerDp > 0f) {
            Box(Modifier.width(leftSpacerDp.dp).fillMaxHeight().background(bg))
        }
        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.width(pageWidthDp.dp).fillMaxHeight()) {
                val w = size.width
                val h = size.height
                val ml = (marginLeftDp / pageWidthDp.coerceAtLeast(1f)) * w
                val mr = (marginRightDp / pageWidthDp.coerceAtLeast(1f)) * w
                drawRect(marginShade, Offset.Zero, androidx.compose.ui.geometry.Size(ml, h))
                drawRect(marginShade, Offset(w - mr, 0f), androidx.compose.ui.geometry.Size(mr, h))
                drawRect(Color.White.copy(alpha = if (p.isDark) 0.14f else 0.92f), Offset(ml, 2f), androidx.compose.ui.geometry.Size((w - ml - mr).coerceAtLeast(1f), h - 4f))

                // Subtle inch/quarter ticks across full page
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

                // Active first-line & left indent markers
                val leftMarkerX = (ml + (activeLeftIndentDp / pageWidthDp.coerceAtLeast(1f)) * w).coerceIn(0f, w)
                val firstMarkerX = (leftMarkerX + (activeFirstLineDp / pageWidthDp.coerceAtLeast(1f)) * w).coerceIn(0f, w)
                val triTop = Path().apply {
                    moveTo(firstMarkerX - 4f, 1f)
                    lineTo(firstMarkerX + 4f, 1f)
                    lineTo(firstMarkerX, 7f)
                    close()
                }
                drawPath(triTop, accent)
                drawRect(accent, Offset(leftMarkerX - 3f, h - 6f), androidx.compose.ui.geometry.Size(6f, 5f))
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION") hScrollOffset
}

@Composable
private fun WsVerticalRuler() {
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

@Composable
private fun WsPhysicalPaperPage(
    page: DocPaginatedPage,
    doc: DocDocument,
    pageWidthDp: Float,
    minPageHeightDp: Float,
    scale: Float,
    marginH: Float,
    marginTop: Float,
    marginBottom: Float,
    paperBg: Color,
    paperInk: Color,
    paperMuted: Color,
    activeBlockIndex: Int,
    showFormattingMarks: Boolean,
    drawKind: WsWriterDrawKind,
    drawColorHex: String,
    drawWidthPt: Float,
    searchQuery: String,
    onSelectBlock: (Int) -> Unit,
    onUpdateBlockText: (Int, String) -> Unit,
    onUpdateTableCell: (Int, Int, Int, String) -> Unit,
    onToggleChecklist: (Int) -> Unit,
    onAddParagraphAfter: (Int) -> Unit,
    onAddInkStroke: (InkStroke) -> Unit,
    onEraseInkNear: (Float, Float) -> Unit
) {
    val p = LocalWsPalette.current
    val livePoints = remember { mutableStateListOf<Offset>() }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val setup = doc.pageSetup

    Surface(
        modifier = Modifier
            .width(pageWidthDp.dp)
            .then(
                if (setup.showPageBorder) {
                    Modifier.border(1.2.dp, paperInk.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
                } else {
                    Modifier.border(0.6.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(2.dp))
                }
            ),
        color = paperBg,
        shadowElevation = 4.dp,
        shape = RoundedCornerShape(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 0.dp)
        ) {
            // Watermark diagonal behind content
            if (setup.watermarkText.isNotBlank()) {
                Text(
                    text = setup.watermarkText.uppercase(),
                    fontSize = (36f * scale).coerceIn(18f, 48f).sp,
                    fontWeight = FontWeight.Bold,
                    color = paperInk,
                    modifier = Modifier.align(Alignment.Center).rotate(-32f).alpha(0.11f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = marginH.coerceAtLeast(10f).dp)
                    .padding(top = marginTop.coerceAtLeast(10f).dp, bottom = marginBottom.coerceAtLeast(10f).dp)
            ) {
                // Header zone
                if (setup.headerText.isNotBlank()) {
                    Text(
                        text = setup.headerText,
                        fontSize = (8.5f * scale).coerceAtLeast(7f).sp,
                        color = paperMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(bottom = (4f * scale).dp)
                    )
                    HorizontalDivider(color = paperMuted.copy(alpha = 0.25f), thickness = 0.5.dp)
                    Spacer(Modifier.height((6f * scale).dp))
                }

                // Body content rows (supports 1, 2, or 3 newspaper columns!)
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = (minPageHeightDp * 0.04f).coerceAtLeast(12f).dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        var lineCounter = (page.pageNumber - 1) * 32 + 1
                        page.rows.forEach { visualRow ->
                            if (visualRow.size == 1) {
                                val (blkIdx, blk) = visualRow[0]
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                    if (setup.showLineNumbers && blk.text.isNotBlank() && blk.type != DocBlockType.DIVIDER) {
                                        Text(
                                            text = "${lineCounter++}",
                                            fontSize = (7.5f * scale).coerceAtLeast(6.5f).sp,
                                            color = paperMuted.copy(alpha = 0.7f),
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.width((18f * scale).coerceAtLeast(14f).dp).padding(top = 2.dp)
                                        )
                                    }
                                    WsEditableDocBlock(
                                        block = blk,
                                        blockIndex = blkIdx,
                                        isSelected = blkIdx == activeBlockIndex,
                                        isReadOnly = doc.isReadOnly,
                                        paperInk = paperInk,
                                        paperMuted = paperMuted,
                                        scale = scale,
                                        showFormattingMarks = showFormattingMarks,
                                        searchQuery = searchQuery,
                                        onSelect = { onSelectBlock(blkIdx) },
                                        onTextChange = { onUpdateBlockText(blkIdx, it) },
                                        onTableCellChange = { r, c, v -> onUpdateTableCell(blkIdx, r, c, v) },
                                        onToggleChecklist = { onToggleChecklist(blkIdx) },
                                        onAddParagraphAfter = { onAddParagraphAfter(blkIdx) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy((10f * scale).dp)) {
                                    visualRow.forEach { (blkIdx, blk) ->
                                        WsEditableDocBlock(
                                            block = blk,
                                            blockIndex = blkIdx,
                                            isSelected = blkIdx == activeBlockIndex,
                                            isReadOnly = doc.isReadOnly,
                                            paperInk = paperInk,
                                            paperMuted = paperMuted,
                                            scale = scale,
                                            showFormattingMarks = showFormattingMarks,
                                            searchQuery = searchQuery,
                                            onSelect = { onSelectBlock(blkIdx) },
                                            onTextChange = { onUpdateBlockText(blkIdx, it) },
                                            onTableCellChange = { r, c, v -> onUpdateTableCell(blkIdx, r, c, v) },
                                            onToggleChecklist = { onToggleChecklist(blkIdx) },
                                            onAddParagraphAfter = { onAddParagraphAfter(blkIdx) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height((minPageHeightDp * 0.22f).coerceIn(28f, 160f).dp))

                // Footer & Page Number zone
                if (setup.footerText.isNotBlank() || setup.showPageNumbers) {
                    HorizontalDivider(color = paperMuted.copy(alpha = 0.22f), thickness = 0.5.dp)
                    Spacer(Modifier.height((4f * scale).dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = setup.footerText,
                            fontSize = (8.5f * scale).coerceAtLeast(7f).sp,
                            color = paperMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (setup.showPageNumbers) {
                            Text(
                                text = "Page ${page.pageNumber} of ${page.totalPages}",
                                fontSize = (8.5f * scale).coerceAtLeast(7f).sp,
                                color = paperMuted
                            )
                        }
                    }
                }
            }

            // Freehand Ink Drawing Layer (only intercepts gestures when Draw tool != SELECT)
            val drawActive = drawKind != WsWriterDrawKind.SELECT
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .onSizeChanged { canvasSize = it }
                    .then(
                        if (drawActive) {
                            Modifier.pointerInput(drawKind, drawColorHex, drawWidthPt) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        if (drawKind == WsWriterDrawKind.ERASER) {
                                            val nx = start.x / canvasSize.width.coerceAtLeast(1)
                                            val ny = start.y / canvasSize.height.coerceAtLeast(1)
                                            onEraseInkNear(nx, ny)
                                        } else {
                                            livePoints.clear(); livePoints.add(start)
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (drawKind == WsWriterDrawKind.ERASER) {
                                            val nx = change.position.x / canvasSize.width.coerceAtLeast(1)
                                            val ny = change.position.y / canvasSize.height.coerceAtLeast(1)
                                            onEraseInkNear(nx, ny)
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
                                                else -> drawColorHex
                                            }
                                            onAddInkStroke(
                                                InkStroke(
                                                    colorHex = hex,
                                                    widthDp = if (isHl) drawWidthPt * 4.5f else drawWidthPt,
                                                    isHighlighter = isHl,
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
                if (page.pageNumber == 1) {
                    doc.inkStrokes.forEach { st ->
                        if (st.points.size < 2) return@forEach
                        val col = (hexToColor(st.colorHex) ?: p.writerBlue).let {
                            if (st.isHighlighter) it.copy(alpha = 0.38f) else it
                        }
                        val path = Path().apply {
                            moveTo(st.points.first().x * size.width, st.points.first().y * size.height)
                            st.points.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                        }
                        drawPath(path, col, style = Stroke(st.widthDp * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                if (livePoints.size > 1) {
                    val col = if (drawKind == WsWriterDrawKind.HIGHLIGHTER) Color(0x66FACC15) else (hexToColor(drawColorHex) ?: p.writerBlue)
                    val path = Path().apply {
                        moveTo(livePoints.first().x, livePoints.first().y)
                        livePoints.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    val sw = if (drawKind == WsWriterDrawKind.HIGHLIGHTER) drawWidthPt * 4.5f else drawWidthPt
                    drawPath(path, col, style = Stroke(sw * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

@Composable
private fun WsEditableDocBlock(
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
    val decoList = mutableListOf<TextDecoration>().apply {
        if (st.underline) add(TextDecoration.Underline)
        if (st.strikethrough) add(TextDecoration.LineThrough)
    }
    val indentStart = ((st.leftIndentDp + st.indentLevel * 16f) * scale).dp
    val indentEnd = (st.rightIndentDp * scale).dp
    val spBefore = (st.spaceBeforeDp * scale).dp
    val spAfter = (st.spaceAfterDp * scale).dp

    when (block.type) {
        DocBlockType.DIVIDER -> {
            Box(modifier = modifier.fillMaxWidth().padding(vertical = (6f * scale).dp).clickable(onClick = onSelect)) {
                HorizontalDivider(color = if (isSelected) p.writerBlue else paperMuted.copy(alpha = 0.45f), thickness = if (isSelected) 1.5.dp else 0.9.dp)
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
        else -> {
            val isBoxed = shadingColor != Color.Transparent || st.paragraphBorder || block.type in listOf(DocBlockType.QUOTE, DocBlockType.CALLOUT, DocBlockType.TEXT_BOX, DocBlockType.SIGNATURE)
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
                    if (block.type == DocBlockType.QUOTE) {
                        Box(Modifier.width(3.dp).height((22f * scale).dp).background(p.writerBlue.copy(alpha = 0.65f)))
                        Spacer(Modifier.width((6f * scale).dp))
                    } else if (block.type == DocBlockType.BULLET) {
                        Text("•", fontSize = scaledSp.sp, fontWeight = FontWeight.Bold, color = inkColor, modifier = Modifier.padding(end = (5f * scale).dp))
                    } else if (block.type == DocBlockType.NUMBERED) {
                        Text("${blockIndex + 1}.", fontSize = scaledSp.sp, fontWeight = FontWeight.SemiBold, color = inkColor, modifier = Modifier.padding(end = (5f * scale).dp))
                    } else if (block.type == DocBlockType.CHECKLIST) {
                        Icon(
                            if (block.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            contentDescription = "Checklist item",
                            tint = if (block.checked) p.writerBlue else paperMuted,
                            modifier = Modifier.size((13f * scale).coerceAtLeast(11f).dp).clickable(onClick = onToggleChecklist).padding(end = 3.dp)
                        )
                    } else if (st.firstLineIndentDp > 0) {
                        Spacer(Modifier.width((st.firstLineIndentDp * scale).dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (isSelected && !isReadOnly) {
                            BasicTextField(
                                value = block.text,
                                onValueChange = onTextChange,
                                textStyle = TextStyle(
                                    fontFamily = if (block.type == DocBlockType.CODE_BLOCK) FontFamily.Monospace else fontFam,
                                    fontSize = scaledSp.sp,
                                    lineHeight = lineHeightSp.sp,
                                    fontWeight = if (st.bold || block.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)) FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (st.italic || block.type in listOf(DocBlockType.QUOTE, DocBlockType.SUBTITLE, DocBlockType.CITATION)) FontStyle.Italic else FontStyle.Normal,
                                    textDecoration = if (decoList.isNotEmpty()) TextDecoration.combine(decoList) else TextDecoration.None,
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
                                fontFamily = if (block.type == DocBlockType.CODE_BLOCK) FontFamily.Monospace else fontFam,
                                fontSize = scaledSp.sp,
                                lineHeight = lineHeightSp.sp,
                                fontWeight = if (st.bold || block.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (st.italic || block.type in listOf(DocBlockType.QUOTE, DocBlockType.SUBTITLE, DocBlockType.CITATION)) FontStyle.Italic else FontStyle.Normal,
                                textDecoration = if (decoList.isNotEmpty()) TextDecoration.combine(decoList) else TextDecoration.None,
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
    }
}

// Clean Mobile Read-Only Reading Mode (explicitly separated from desktop Print Layout Editing!)
@Composable
private fun WsWriterReadModeCanvas(
    doc: DocDocument,
    paperBg: Color,
    paperInk: Color,
    paperMuted: Color,
    searchQuery: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(paperBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "READ MODE  •  Tap Print Layout below to edit in desktop page view",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = paperMuted
        )
        HorizontalDivider(color = paperMuted.copy(alpha = 0.2f))
        doc.blocks.forEach { blk ->
            if (blk.type == DocBlockType.DIVIDER) {
                HorizontalDivider(color = paperMuted.copy(alpha = 0.35f))
            } else if (blk.type == DocBlockType.PAGE_BREAK) {
                Text("— Page Break —", fontSize = 10.sp, color = paperMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            } else if (blk.type == DocBlockType.TABLE) {
                Column(Modifier.fillMaxWidth().border(0.7.dp, paperMuted.copy(alpha = 0.4f))) {
                    blk.tableRows.forEachIndexed { r, row ->
                        Row(Modifier.fillMaxWidth().background(if (r == 0) paperMuted.copy(alpha = 0.1f) else Color.Transparent)) {
                            row.forEach { cell ->
                                Text(cell, fontSize = 13.sp, fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal, color = paperInk, modifier = Modifier.weight(1f).border(0.4.dp, paperMuted.copy(alpha = 0.3f)).padding(6.dp))
                            }
                        }
                    }
                }
            } else if (blk.text.isNotBlank()) {
                val annotated = remember(blk, paperInk, searchQuery) {
                    buildStyledBlockAnnotatedString(blk, paperInk, wsComposeFontFamily(blk.style.fontFamily), false, searchQuery)
                }
                Text(
                    text = annotated,
                    fontSize = when (blk.type) {
                        DocBlockType.TITLE -> 24.sp
                        DocBlockType.HEADING_1 -> 20.sp
                        DocBlockType.HEADING_2 -> 17.sp
                        DocBlockType.HEADING_3 -> 15.5.sp
                        else -> 15.sp
                    },
                    lineHeight = 23.sp,
                    fontWeight = if (blk.style.bold || blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2)) FontWeight.Bold else FontWeight.Normal,
                    color = paperInk,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// Authentic MS Word 2021 Bottom Status Bar (Page X of Y | N words | English | Read/Print toggles | Zoom Slider)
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
    val dispZoom = if (zoomPercent <= 0) "Fit" else "$zoomPercent%"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(p.statusBarBg)
            .border(0.5.dp, p.divider)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Page $currentPage of $totalPages",
            fontSize = 10.5.sp,
            color = p.textSecondary,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Text(
            text = "$wordCount words",
            fontSize = 10.5.sp,
            color = p.textSecondary,
            maxLines = 1,
            modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onOpenEditor).padding(horizontal = 3.dp, vertical = 2.dp)
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (viewMode == WsWriterViewMode.READ_MODE) p.writerPillBg else Color.Transparent)
                .clickable { onSetViewMode(WsWriterViewMode.READ_MODE) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Outlined.MenuBook, "Read Mode", tint = if (viewMode == WsWriterViewMode.READ_MODE) p.writerBlue else p.textMuted, modifier = Modifier.size(15.dp))
        }
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (viewMode == WsWriterViewMode.PRINT_LAYOUT) p.writerPillBg else Color.Transparent)
                .clickable { onSetViewMode(WsWriterViewMode.PRINT_LAYOUT) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Description, "Print Layout", tint = if (viewMode == WsWriterViewMode.PRINT_LAYOUT) p.writerBlue else p.textMuted, modifier = Modifier.size(15.dp))
        }
        Slider(
            value = (if (zoomPercent <= 0) 65 else zoomPercent).toFloat(),
            onValueChange = { onZoomChange(it.roundToInt()) },
            valueRange = 40f..160f,
            colors = SliderDefaults.colors(thumbColor = p.writerBlue, activeTrackColor = p.writerBlue),
            modifier = Modifier.width(68.dp)
        )
        Text(
            text = dispZoom,
            fontSize = 10.sp,
            color = p.textSecondary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { onZoomChange(if (zoomPercent == 0) 100 else 0) }.padding(horizontal = 2.dp)
        )
    }
}
