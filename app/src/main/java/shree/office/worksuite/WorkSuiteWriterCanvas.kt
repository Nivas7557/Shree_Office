package shree.office.worksuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.ui.components.twoFingerPinchZoom
import shree.office.ui.screens.computeDocPageMetrics
import shree.office.ui.screens.paginateDocBlocks

// Lightweight, single-parameter Document Editor screen backed by DocsEditorUiState
@Composable
fun DocsEditorScreen(
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier
) {
    var ribbonPinned by remember { mutableStateOf(true) }
    var transientRibbonOpen by remember { mutableStateOf(false) }

    val scopedUiState = remember(uiState, ribbonPinned) {
        uiState.copy(
            onCommandExecuted = {
                uiState.onCommandExecuted()
                if (!ribbonPinned) transientRibbonOpen = false
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        WsRibbonTabStrip(
            tabs = WsWriterRibbonTab.entries.map { it.label },
            selectedIndex = uiState.ribbonTab.ordinal,
            isPinned = ribbonPinned,
            isOverlayOpen = transientRibbonOpen,
            onTogglePin = {
                ribbonPinned = !ribbonPinned
                transientRibbonOpen = false
            },
            onFileClick = {
                transientRibbonOpen = false
                uiState.onOpenBackstage()
            },
            onSelectTab = { idx ->
                val chosen = WsWriterRibbonTab.entries[idx]
                if (!ribbonPinned) {
                    if (transientRibbonOpen && uiState.ribbonTab == chosen) {
                        transientRibbonOpen = false
                    } else {
                        uiState.onSelectRibbonTab(chosen)
                        transientRibbonOpen = true
                    }
                } else {
                    uiState.onSelectRibbonTab(chosen)
                }
                if (chosen != WsWriterRibbonTab.DRAW) uiState.onSelectDrawKind(WsWriterDrawKind.SELECT)
            }
        )
        if (ribbonPinned) {
            WsWriterWordRibbon(uiState = scopedUiState)
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxSize()) {
                WsWriterDesktopCanvas(
                    uiState = scopedUiState,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                WsWriterStatusBar(
                    currentPage = uiState.currentPage,
                    totalPages = uiState.totalPages,
                    wordCount = uiState.doc.countWords(),
                    viewMode = uiState.viewMode,
                    zoomPercent = uiState.zoomPercent,
                    onOpenEditor = { uiState.onOpenDialog("EDITOR") },
                    onSetViewMode = uiState.onSetViewMode,
                    onZoomChange = uiState.onSetZoom
                )
            }
            if (!ribbonPinned && transientRibbonOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.08f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { transientRibbonOpen = false }
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = transientRibbonOpen,
                    enter = fadeIn() + slideInVertically { -it / 4 },
                    exit = fadeOut() + slideOutVertically { -it / 4 },
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    WsWriterWordRibbon(uiState = scopedUiState)
                }
            }
        }
    }
}

// Slim Desktop Print Layout Paginated Canvas delegating page rendering & ink overlay to dedicated files
@Composable
fun WsWriterDesktopCanvas(
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val doc = uiState.doc
    val paperBg = doc.pageSetup.paperTheme.paperBgColor()
    val paperInk = doc.pageSetup.paperTheme.paperInkColor()
    val paperMuted = doc.pageSetup.paperTheme.paperMutedInk()
    val metrics = remember(doc.pageSetup) { computeDocPageMetrics(doc.pageSetup) }
    val pages = remember(doc.blocks, metrics, doc.pageSetup.columnCount) {
        paginateDocBlocks(doc.blocks, metrics, doc.pageSetup.columnCount)
    }

    LaunchedEffect(pages.size) {
        uiState.onPageChanged(1, pages.size)
    }

    if (uiState.viewMode == WsWriterViewMode.READ_MODE) {
        WsWriterReadModeCanvas(
            doc = doc,
            paperBg = paperBg,
            paperInk = paperInk,
            paperMuted = paperMuted,
            searchQuery = uiState.searchQuery,
            modifier = modifier
        )
        return
    }

    val deskColor = if (p.isDark) Color(0xFF141821) else Color(0xFFE5E9F0)
    val listState = rememberLazyListState()

    LaunchedEffect(listState.firstVisibleItemIndex, pages.size) {
        uiState.onPageChanged((listState.firstVisibleItemIndex + 1).coerceIn(1, pages.size), pages.size)
    }

    LaunchedEffect(uiState.jumpToPageRequest) {
        val target = uiState.jumpToPageRequest ?: return@LaunchedEffect
        val idx = (target - 1).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        listState.animateScrollToItem(idx)
        uiState.onJumpHandled()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(deskColor)
            .twoFingerPinchZoom(onZoomFactor = uiState.onPinchZoom)
    ) {
        val availableWidthDp = (maxWidth.value - if (uiState.showRuler) 38f else 20f).coerceAtLeast(220f)
        val fitScale = (availableWidthDp / metrics.pageWidthDp).coerceIn(0.45f, 1.35f)
        val effectiveScale = if (uiState.zoomPercent <= 0) fitScale else (uiState.zoomPercent / 100f).coerceIn(0.45f, 1.85f)
        val scaledPageW = if (uiState.viewMode == WsWriterViewMode.WEB_LAYOUT) availableWidthDp else metrics.pageWidthDp * effectiveScale
        val scaledPageH = metrics.pageHeightDp * effectiveScale
        val hScroll = rememberScrollState()
        val pageLayout = WsPaperPageLayoutMetrics(
            pageWidthDp = scaledPageW,
            minPageHeightDp = if (uiState.viewMode == WsWriterViewMode.WEB_LAYOUT) 420f else scaledPageH,
            scale = if (uiState.viewMode == WsWriterViewMode.WEB_LAYOUT) 1f else effectiveScale,
            marginH = metrics.marginHorizontalDp * effectiveScale,
            marginTop = metrics.marginTopDp * effectiveScale,
            marginBottom = metrics.marginBottomDp * effectiveScale,
            paperBg = paperBg,
            paperInk = paperInk,
            paperMuted = paperMuted
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Surface read-only or parse-recovery status clearly so users know why editing/saving is guarded
            if (doc.hasLoadError || doc.isReadOnly) {
                val bannerText = if (doc.hasLoadError) {
                    "Recovery Read-Only Mode • Original file could not be fully parsed; saving is disabled to prevent data loss."
                } else {
                    "Read-Only Mode • Editing restricted (toggle in Review -> Restrict Editing)"
                }
                val bannerBg = if (doc.hasLoadError) Color(0xFFFEF2F2) else p.writerPillBg
                val bannerFg = if (doc.hasLoadError) Color(0xFFB91C1C) else p.writerBlue
                Text(
                    text = bannerText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = bannerFg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bannerBg)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
                HorizontalDivider(thickness = 0.6.dp, color = bannerFg.copy(alpha = 0.25f))
            }

            if (uiState.showRuler && uiState.viewMode == WsWriterViewMode.PRINT_LAYOUT) {
                WsHorizontalRuler(
                    pageWidthDp = scaledPageW,
                    marginLeftDp = pageLayout.marginH,
                    marginRightDp = pageLayout.marginH,
                    activeLeftIndentDp = (doc.blocks.getOrNull(uiState.safeActiveBlockIndex)?.style?.leftIndentDp ?: 0f) * effectiveScale,
                    activeFirstLineDp = (doc.blocks.getOrNull(uiState.safeActiveBlockIndex)?.style?.firstLineIndentDp ?: 0) * effectiveScale,
                    leftSpacerDp = 18f,
                    hScrollOffset = hScroll.value
                )
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (uiState.showRuler && uiState.viewMode == WsWriterViewMode.PRINT_LAYOUT) {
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
                                layout = pageLayout,
                                uiState = uiState
                            )
                        }
                    }
                }
            }
        }
    }
}
