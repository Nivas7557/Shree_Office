package shree.office.officesuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlockType
import shree.office.ui.screens.DocPaginatedPage
import kotlin.math.roundToInt

@Composable
fun WsPhysicalPaperPage(
    page: DocPaginatedPage,
    layout: WsPaperPageLayoutMetrics,
    uiState: DocsEditorUiState
) {
    val setup = uiState.doc.pageSetup
    val isPageBreakMode = uiState.viewMode == WsWriterViewMode.PAGE_BREAK
    val pageBreakBlue = Color(0xFF2563EB)
    val density = LocalDensity.current
    val baseHeightPt = setup.customPageHeightPt ?: if (setup.isLandscape) 595f else 842f
    var dragAccumPt by remember(page.pageNumber, baseHeightPt) { mutableFloatStateOf(baseHeightPt) }

    Column(
        modifier = Modifier.width(layout.pageWidthDp.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .width(layout.pageWidthDp.dp)
                .then(
                    when {
                        isPageBreakMode -> Modifier.border(1.4.dp, pageBreakBlue.copy(alpha = 0.85f), RoundedCornerShape(2.dp))
                        setup.showPageBorder -> Modifier.border(
                            setup.pageBorderWidthDp.coerceIn(0.5f, 4f).dp,
                            hexToColor(setup.pageBorderColorHex) ?: layout.paperInk.copy(alpha = 0.6f),
                            RoundedCornerShape(2.dp)
                        )
                        else -> Modifier.border(0.6.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(2.dp))
                    }
                ),
            color = layout.paperBg,
            shadowElevation = 4.dp,
            shape = RoundedCornerShape(2.dp)
        ) {
            // Maintain physical paper proportions with minPageHeightDp and bottom-anchored footer
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = layout.minPageHeightDp.dp)) {
                if (setup.watermarkText.isNotBlank()) {
                    WsPageWatermark(
                        text = setup.watermarkText,
                        scale = layout.scale,
                        paperInk = layout.paperInk,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = layout.minPageHeightDp.dp)
                        .padding(
                            start = layout.marginLeft.coerceAtLeast(8f).dp,
                            end = layout.marginRight.coerceAtLeast(8f).dp,
                            top = layout.marginTop.coerceAtLeast(10f).dp,
                            bottom = layout.marginBottom.coerceAtLeast(10f).dp
                        ),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    val isCoverFirstPage = setup.differentFirstPage && page.pageNumber == 1
                    val effectiveHeader = if (isCoverFirstPage) setup.firstPageHeaderText else setup.headerText
                    val effectiveFooter = if (isCoverFirstPage) setup.firstPageFooterText else setup.footerText
                    val effectiveShowPageNumbers = setup.showPageNumbers && !isCoverFirstPage

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (effectiveHeader.isNotBlank()) {
                            WsPageHeaderBar(effectiveHeader, layout.scale, layout.paperMuted)
                        }

                        WsPageRowsContent(page = page, layout = layout, uiState = uiState)
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(6.dp))
                        if (effectiveFooter.isNotBlank() || effectiveShowPageNumbers) {
                            WsPageFooterBar(
                                page = page,
                                scale = layout.scale,
                                footerText = effectiveFooter,
                                showPageNumbers = effectiveShowPageNumbers,
                                paperMuted = layout.paperMuted
                            )
                        }
                    }
                }

                WsPageInkOverlay(
                    pageNumber = page.pageNumber,
                    uiState = uiState,
                    modifier = Modifier.matchParentSize()
                )

                // Desktop-style blue dashed margin & page-height break lines overlay in Page Break view
                if (isPageBreakMode) {
                    // Cache dash PathEffect across frames instead of allocating FloatArray inside onDraw.
                    val pageBreakDash = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val mL = layout.marginLeft.coerceAtLeast(8f).dp.toPx()
                        val mR = layout.marginRight.coerceAtLeast(8f).dp.toPx()
                        val mT = layout.marginTop.coerceAtLeast(10f).dp.toPx()
                        val mB = layout.marginBottom.coerceAtLeast(10f).dp.toPx()
                        val innerW = (size.width - mL - mR).coerceAtLeast(12f)
                        val innerH = (size.height - mT - mB).coerceAtLeast(12f)
                        drawRect(
                            color = pageBreakBlue.copy(alpha = 0.72f),
                            topLeft = Offset(mL, mT),
                            size = Size(innerW, innerH),
                            style = Stroke(width = 1.4.dp.toPx(), pathEffect = pageBreakDash)
                        )
                        // Bottom horizontal blue break guide line
                        drawLine(
                            color = pageBreakBlue,
                            start = Offset(0f, size.height - 2f),
                            end = Offset(size.width, size.height - 2f),
                            strokeWidth = 2.4.dp.toPx(),
                            pathEffect = pageBreakDash
                        )
                    }
                    Text(
                        text = "Page ${page.pageNumber} • ${baseHeightPt.roundToInt()}pt",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(pageBreakBlue.copy(alpha = 0.88f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Interactive draggable bottom blue page-height break line handle
        if (isPageBreakMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(page.pageNumber, layout.scale) {
                        detectVerticalDragGestures(
                            onDragStart = { dragAccumPt = baseHeightPt },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val deltaDp = with(density) { dragAmount.toDp().value }
                                val deltaPt = deltaDp / layout.scale.coerceAtLeast(0.35f)
                                dragAccumPt = (dragAccumPt + deltaPt).coerceIn(420f, 1400f)
                                uiState.onAdjustPageHeightPt(dragAccumPt)
                            }
                        )
                    }
                    .padding(top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .background(pageBreakBlue.copy(alpha = 0.72f))
                )
                Text(
                    text = "≡ Drag Height Break (${baseHeightPt.roundToInt()} pt)",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pageBreakBlue,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clip(CircleShape)
                        .background(pageBreakBlue.copy(alpha = 0.12f))
                        .border(0.6.dp, pageBreakBlue.copy(alpha = 0.55f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .background(pageBreakBlue.copy(alpha = 0.72f))
                )
            }
        }
    }
}

@Composable
private fun WsPageWatermark(
    text: String,
    scale: Float,
    paperInk: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        fontSize = (36f * scale).coerceIn(18f, 48f).sp,
        fontWeight = FontWeight.Bold,
        color = paperInk,
        modifier = modifier.rotate(-32f).alpha(0.11f)
    )
}

@Composable
private fun WsPageHeaderBar(headerText: String, scale: Float, paperMuted: Color) {
    Text(
        text = headerText,
        fontSize = (8.5f * scale).coerceAtLeast(7f).sp,
        color = paperMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(bottom = (4f * scale).dp)
    )
    HorizontalDivider(color = paperMuted.copy(alpha = 0.25f), thickness = 0.5.dp)
    Spacer(Modifier.height((6f * scale).dp))
}

// Renders paginated rows in exact 1:1 vertical cadence with DocsPageLayoutEngine
@Composable
private fun WsPageRowsContent(
    page: DocPaginatedPage,
    layout: WsPaperPageLayoutMetrics,
    uiState: DocsEditorUiState
) {
    val showLineNumbers = uiState.doc.pageSetup.showLineNumbers
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(1.5.dp)
    ) {
        // Compute accurate starting line number from blocks preceding this page instead of assuming 32 lines/page
        val firstBlkOnPage = page.rows.firstOrNull()?.firstOrNull()?.first ?: 0
        var lineCounter = remember(uiState.doc.blocks, firstBlkOnPage) {
            var total = 1
            for (i in 0 until firstBlkOnPage.coerceAtMost(uiState.doc.blocks.size)) {
                val b = uiState.doc.blocks[i]
                if (b.text.isNotBlank() && b.type != DocBlockType.DIVIDER) {
                    total += b.text.count { it == '\n' } + 1
                }
            }
            total
        }
        page.rows.forEach { visualRow ->
            if (visualRow.size == 1) {
                val (blkIdx, blk) = visualRow[0]
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    if (showLineNumbers && blk.text.isNotBlank() && blk.type != DocBlockType.DIVIDER) {
                        val lineStart = lineCounter
                        lineCounter += blk.text.count { it == '\n' } + 1
                        Text(
                            text = "$lineStart",
                            fontSize = (7.5f * layout.scale).coerceAtLeast(6.5f).sp,
                            color = layout.paperMuted.copy(alpha = 0.7f),
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .width((18f * layout.scale).coerceAtLeast(14f).dp)
                                .padding(top = 2.dp)
                        )
                    }
                    WsEditableDocBlock(
                        block = blk,
                        blockIndex = blkIdx,
                        layout = layout,
                        uiState = uiState,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy((8f * layout.scale).dp),
                    verticalAlignment = Alignment.Top
                ) {
                    visualRow.forEachIndexed { colPos, (blkIdx, blk) ->
                        // Draw subtle vertical column rule ("Line between") between multi-column entries
                        if (colPos > 0) {
                            Box(
                                modifier = Modifier
                                    .width(0.7.dp)
                                    .heightIn(min = (24f * layout.scale).dp)
                                    .background(layout.paperMuted.copy(alpha = 0.25f))
                            )
                        }
                        WsEditableDocBlock(
                            block = blk,
                            blockIndex = blkIdx,
                            layout = layout,
                            uiState = uiState,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WsPageFooterBar(
    page: DocPaginatedPage,
    scale: Float,
    footerText: String,
    showPageNumbers: Boolean,
    paperMuted: Color
) {
    HorizontalDivider(color = paperMuted.copy(alpha = 0.22f), thickness = 0.5.dp)
    Spacer(Modifier.height((4f * scale).dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = footerText,
            fontSize = (8.5f * scale).coerceAtLeast(7f).sp,
            color = paperMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showPageNumbers) {
            Text(
                text = "Page ${page.pageNumber} of ${page.totalPages}",
                fontSize = (8.5f * scale).coerceAtLeast(7f).sp,
                color = paperMuted
            )
        }
    }
}
