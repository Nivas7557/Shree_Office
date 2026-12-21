package shree.office.worksuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.InkPoint
import shree.office.model.InkStroke
import shree.office.ui.components.twoFingerPinchZoom
import shree.office.ui.screens.DocPaginatedPage
import shree.office.ui.screens.computeDocPageMetrics
import shree.office.ui.screens.paginateDocBlocks

// Desktop Print Layout Paginated Canvas (with rulers, margins, columns,
// rich per-block editing, tables, watermarks, headers/footers, ink overlay) + Mobile Read Mode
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
        Box(modifier = Modifier.fillMaxWidth()) {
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

                Spacer(Modifier.height((minPageHeightDp * 0.22f).coerceIn(28f, 160f).dp))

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

            WsPageInkOverlay(
                pageNumber = page.pageNumber,
                inkStrokes = doc.inkStrokes,
                drawKind = drawKind,
                drawColorHex = drawColorHex,
                drawWidthPt = drawWidthPt,
                onAddInkStroke = onAddInkStroke,
                onEraseInkNear = onEraseInkNear,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
private fun WsPageInkOverlay(
    pageNumber: Int,
    inkStrokes: List<InkStroke>,
    drawKind: WsWriterDrawKind,
    drawColorHex: String,
    drawWidthPt: Float,
    onAddInkStroke: (InkStroke) -> Unit,
    onEraseInkNear: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val livePoints = remember { mutableStateListOf<Offset>() }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val drawActive = drawKind != WsWriterDrawKind.SELECT

    Canvas(
        modifier = modifier
            .onSizeChanged { canvasSize = it }
            .then(
                if (drawActive) {
                    Modifier.pointerInput(drawKind, drawColorHex, drawWidthPt) {
                        detectDragGestures(
                            onDragStart = { start ->
                                if (drawKind == WsWriterDrawKind.ERASER) {
                                    onEraseInkNear(start.x / canvasSize.width.coerceAtLeast(1), start.y / canvasSize.height.coerceAtLeast(1))
                                } else {
                                    livePoints.clear(); livePoints.add(start)
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (drawKind == WsWriterDrawKind.ERASER) {
                                    onEraseInkNear(change.position.x / canvasSize.width.coerceAtLeast(1), change.position.y / canvasSize.height.coerceAtLeast(1))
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
        if (pageNumber == 1) {
            inkStrokes.forEach { st ->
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
