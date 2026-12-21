package shree.office.worksuite

import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlockType
import shree.office.ui.screens.DocPaginatedPage

@Composable
fun WsPhysicalPaperPage(
    page: DocPaginatedPage,
    layout: WsPaperPageLayoutMetrics,
    uiState: DocsEditorUiState
) {
    val setup = uiState.doc.pageSetup

    Surface(
        modifier = Modifier
            .width(layout.pageWidthDp.dp)
            .then(
                if (setup.showPageBorder) {
                    Modifier.border(1.2.dp, layout.paperInk.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
                } else {
                    Modifier.border(0.6.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(2.dp))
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
                    .padding(horizontal = layout.marginH.coerceAtLeast(10f).dp)
                    .padding(
                        top = layout.marginTop.coerceAtLeast(10f).dp,
                        bottom = layout.marginBottom.coerceAtLeast(10f).dp
                    ),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (setup.headerText.isNotBlank()) {
                        WsPageHeaderBar(setup.headerText, layout.scale, layout.paperMuted)
                    }

                    WsPageRowsContent(page = page, layout = layout, uiState = uiState)
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(16.dp))
                    if (setup.footerText.isNotBlank() || setup.showPageNumbers) {
                        WsPageFooterBar(
                            page = page,
                            scale = layout.scale,
                            footerText = setup.footerText,
                            showPageNumbers = setup.showPageNumbers,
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

@Composable
private fun WsPageRowsContent(
    page: DocPaginatedPage,
    layout: WsPaperPageLayoutMetrics,
    uiState: DocsEditorUiState
) {
    val showLineNumbers = uiState.doc.pageSetup.showLineNumbers
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = (layout.minPageHeightDp * 0.04f).coerceAtLeast(12f).dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        var lineCounter = (page.pageNumber - 1) * 32 + 1
        page.rows.forEach { visualRow ->
            if (visualRow.size == 1) {
                val (blkIdx, blk) = visualRow[0]
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    if (showLineNumbers && blk.text.isNotBlank() && blk.type != DocBlockType.DIVIDER) {
                        Text(
                            text = "${lineCounter++}",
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
                    horizontalArrangement = Arrangement.spacedBy((10f * layout.scale).dp)
                ) {
                    visualRow.forEach { (blkIdx, blk) ->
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
