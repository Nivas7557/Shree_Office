package shree.office.officesuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlockType
import shree.office.ui.components.WsAiFloatingFab
import shree.office.ui.components.renderNodeScrollLayer
import shree.office.ui.components.renderNodeZoomLayer
import shree.office.ui.components.twoFingerPinchZoom
import shree.office.ui.screens.computeDocPageMetrics
import shree.office.ui.screens.paginateDocBlocks
import kotlin.math.roundToInt

// Lightweight, single-parameter Document Editor screen backed by DocsEditorUiState with isolated page-scroll updates
@Composable
fun DocsEditorScreen(
    uiState: DocsEditorUiState,
    modifier: Modifier = Modifier,
    livePageProvider: (() -> Pair<Int, Int>)? = null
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

    val p = LocalWsPalette.current
    val baseDensity = LocalDensity.current
    val normalizedZoom = if (uiState.zoomPercent <= 0) 100 else uiState.zoomPercent
    val ribbonScale = (normalizedZoom / 100f).coerceIn(0.76f, 1.28f)
    val scaledRibbonDensity = remember(baseDensity, ribbonScale) {
        Density(baseDensity.density * ribbonScale, baseDensity.fontScale)
    }
    val visibleTabs = remember(uiState.wordRibbonConfig) {
        listOf(WsWriterRibbonTab.FILE) + wsWriterVisibleTabs(uiState.wordRibbonConfig)
    }
    val isBottomDocked = uiState.ribbonDockPosition == shree.office.model.RibbonDockPosition.BOTTOM
    androidx.compose.runtime.LaunchedEffect(visibleTabs) {
        if (uiState.ribbonTab !in visibleTabs) {
            uiState.onSelectRibbonTab(visibleTabs.getOrElse(1) { WsWriterRibbonTab.HOME })
        }
    }

    val ribbonChrome: @Composable () -> Unit = {
        CompositionLocalProvider(LocalDensity provides scaledRibbonDensity) {
            if (isBottomDocked && ribbonPinned) {
                WsWriterWordRibbon(uiState = scopedUiState)
            }
            WsRibbonTabStrip(
                tabs = visibleTabs.map { it.label },
                selectedIndex = visibleTabs.indexOf(uiState.ribbonTab).coerceAtLeast(0),
                isPinned = ribbonPinned,
                isOverlayOpen = transientRibbonOpen,
                onTogglePin = {
                    ribbonPinned = !ribbonPinned
                    transientRibbonOpen = false
                },
                onToggleDock = uiState.onToggleRibbonDock,
                isBottomDocked = isBottomDocked,
                onFileClick = {
                    transientRibbonOpen = false
                    uiState.onOpenBackstage()
                },
                onSelectTab = { idx ->
                    val chosen = visibleTabs.getOrElse(idx) { WsWriterRibbonTab.HOME }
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
            if (!isBottomDocked && ribbonPinned) {
                WsWriterWordRibbon(uiState = scopedUiState)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Unified pinch-zoom region: scales ribbon & workspace together while excluding tabs, QAT, and status bar
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .twoFingerPinchZoom(onZoomFactor = uiState.onPinchZoom)
        ) {
            if (!isBottomDocked) {
                ribbonChrome()
            }

            // Dismissible Format Painter Active banner above document canvas
            AnimatedVisibility(
                visible = uiState.hasFormatPainter,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.writerBlue.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("writer_format_painter_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FormatPaint,
                            contentDescription = null,
                            tint = p.writerBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Format Painter active • Tap any paragraph to paste style",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.writerBlue,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(p.writerBlue.copy(alpha = 0.18f))
                            .border(0.6.dp, p.writerBlue.copy(alpha = 0.5f), CircleShape)
                            .clickable { uiState.onClipboard("FORMAT_PAINTER") }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("writer_format_painter_cancel_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.writerBlue
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                WsWriterDesktopCanvas(
                    uiState = scopedUiState,
                    modifier = Modifier.fillMaxSize()
                )
                if (uiState.showAiFloatingBubble) {
                    WsAiFloatingFab(
                        accent = p.themeAccent,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 14.dp),
                        onClick = uiState.onOpenAiStudio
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
                        enter = fadeIn() + slideInVertically { if (isBottomDocked) it / 4 else -it / 4 },
                        exit = fadeOut() + slideOutVertically { if (isBottomDocked) it / 4 else -it / 4 },
                        modifier = Modifier.align(if (isBottomDocked) Alignment.BottomCenter else Alignment.TopCenter)
                    ) {
                        CompositionLocalProvider(LocalDensity provides scaledRibbonDensity) {
                            WsWriterWordRibbon(uiState = scopedUiState)
                        }
                    }
                }
            }

            if (isBottomDocked) {
                ribbonChrome()
            }
        }

        // Quick Rich Text Formatting Toolbar (hidden only in distraction-free Read Mode)
        if (uiState.viewMode != WsWriterViewMode.READ_MODE) {
            WsRichTextFormattingBar(uiState = scopedUiState)
        }

        // Cache word count per block list change instead of rescanning every paragraph on selection/zoom/page updates
        val cachedWordCount = remember(uiState.doc.blocks) { uiState.doc.countWords() }
        // Isolate live page-number reads into the status bar so scrolling never recomposes DocsEditorScreen or pages
        WsWriterLiveStatusBar(
            uiState = uiState,
            wordCount = cachedWordCount,
            livePageProvider = livePageProvider
        )
    }
}

// Scoped status bar wrapper reading live page numbers without forcing parent screen recompositions
@Composable
private fun WsWriterLiveStatusBar(
    uiState: DocsEditorUiState,
    wordCount: Int,
    livePageProvider: (() -> Pair<Int, Int>)?
) {
    val (curPg, totPg) = livePageProvider?.invoke() ?: (uiState.currentPage to uiState.totalPages)
    WsWriterStatusBar(
        currentPage = curPg,
        totalPages = totPg,
        wordCount = wordCount,
        viewMode = uiState.viewMode,
        zoomPercent = uiState.zoomPercent,
        onOpenEditor = { uiState.onOpenDialog("EDITOR") },
        onSetViewMode = uiState.onSetViewMode,
        onZoomChange = uiState.onSetZoom
    )
}

// Slim Desktop Print Layout & Page Break Paginated Canvas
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
            modifier = modifier,
            onSwitchToPrintLayout = { uiState.onSetViewMode(WsWriterViewMode.PRINT_LAYOUT) }
        )
        return
    }

    val deskColor = if (p.isDark) Color(0xFF111622) else Color(0xFFE4E9F2)
    val listState = rememberLazyListState()
    val visiblePageNum by remember(pages.size) {
        derivedStateOf { (listState.firstVisibleItemIndex + 1).coerceIn(1, pages.size.coerceAtLeast(1)) }
    }

    LaunchedEffect(visiblePageNum, pages.size) {
        uiState.onPageChanged(visiblePageNum, pages.size)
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
    ) {
        val density = LocalDensity.current
        val showRulersNow = uiState.showRuler && (uiState.viewMode == WsWriterViewMode.PRINT_LAYOUT || uiState.viewMode == WsWriterViewMode.PAGE_BREAK)
        val availableWidthDp = (maxWidth.value - if (showRulersNow) 42f else 20f).coerceAtLeast(220f)
        val fitScale = (availableWidthDp / metrics.pageWidthDp).coerceIn(0.45f, 1.35f)
        val zoomMultiplier = if (uiState.zoomPercent <= 0) 1f else (uiState.zoomPercent / 100f).coerceIn(0.45f, 1.85f)
        val effectiveScale = (fitScale * zoomMultiplier).coerceIn(0.42f, 2.15f)
        val isWebLayout = uiState.viewMode == WsWriterViewMode.WEB_LAYOUT
        // Fixed canonical desktop page layout prevents line re-wrapping at any zoom level
        val canonicalPageW = if (isWebLayout) availableWidthDp else metrics.pageWidthDp
        val canonicalPageH = metrics.pageHeightDp
        val scaledPageW = if (isWebLayout) availableWidthDp else canonicalPageW * effectiveScale
        val hScroll = rememberScrollState()
        val visualZoom = if (isWebLayout) 1f else effectiveScale
        val effectiveMarginLeft = doc.pageSetup.customMarginLeftDp ?: metrics.marginHorizontalDp
        val effectiveMarginRight = doc.pageSetup.customMarginRightDp ?: metrics.marginHorizontalDp
        val pageLayout = WsPaperPageLayoutMetrics(
            pageWidthDp = canonicalPageW,
            minPageHeightDp = if (isWebLayout) 420f else canonicalPageH,
            scale = 1f,
            marginH = metrics.marginHorizontalDp,
            marginTop = metrics.marginTopDp,
            marginBottom = metrics.marginBottomDp,
            paperBg = paperBg,
            paperInk = paperInk,
            paperMuted = paperMuted,
            marginLeft = effectiveMarginLeft,
            marginRight = effectiveMarginRight
        )
        val activeBlkStyle = doc.blocks.getOrNull(uiState.safeActiveBlockIndex)?.style
        val vScrollOffsetDp by remember(listState, density) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex == 0) {
                    12f - with(density) { listState.firstVisibleItemScrollOffset.toDp().value }
                } else {
                    -9999f
                }
            }
        }
        var activeRulerGuide by remember { mutableStateOf<WsRulerGuideState?>(null) }
        val guideDash = remember { PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f) }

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

            if (uiState.viewMode == WsWriterViewMode.PAGE_BREAK) {
                val curH = doc.pageSetup.customPageHeightPt ?: metrics.pageHeightDp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1E3A8A).copy(alpha = if (p.isDark) 0.35f else 0.10f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.InsertPageBreak, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(14.dp))
                        Text(
                            text = "Page Break View • ${metrics.paperLabel} • ${curH.roundToInt()}pt (${pages.size} pg)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (p.isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "+ Break",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2563EB),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF2563EB).copy(alpha = 0.14f))
                                .border(0.55.dp, Color(0xFF2563EB).copy(alpha = 0.45f), CircleShape)
                                .clickable { uiState.onInsertBlock(DocBlockType.PAGE_BREAK, "") }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                        if (doc.pageSetup.customPageHeightPt != null) {
                            Text(
                                text = "Auto Height",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2563EB),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFF2563EB).copy(alpha = 0.14f))
                                    .border(0.55.dp, Color(0xFF2563EB).copy(alpha = 0.45f), CircleShape)
                                    .clickable { uiState.onAdjustPageHeightPt(0f) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.6.dp, color = Color(0xFF2563EB).copy(alpha = 0.3f))
            }

            if (showRulersNow) {
                WsHorizontalRuler(
                    canonicalPageWidthDp = canonicalPageW,
                    effectiveScale = visualZoom,
                    marginLeftDp = effectiveMarginLeft,
                    marginRightDp = effectiveMarginRight,
                    activeLeftIndentDp = activeBlkStyle?.leftIndentDp ?: 0f,
                    activeRightIndentDp = activeBlkStyle?.rightIndentDp ?: 0f,
                    activeFirstLineDp = activeBlkStyle?.firstLineIndentDp ?: 0,
                    tabStopsDp = activeBlkStyle?.tabStopsDp.orEmpty(),
                    leftSpacerDp = 22f,
                    hScrollOffset = hScroll.value,
                    onSetLeftMarginDp = uiState.onSetLeftMarginDp,
                    onSetRightMarginDp = uiState.onSetRightMarginDp,
                    onSetIndents = uiState.onSetParagraphIndents,
                    onToggleTabStopDp = uiState.onToggleTabStopDp,
                    onGuideChange = { activeRulerGuide = it }
                )
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (showRulersNow) {
                    WsVerticalRuler(
                        canonicalPageHeightDp = canonicalPageH,
                        effectiveScale = visualZoom,
                        marginTopDp = metrics.marginTopDp,
                        marginBottomDp = metrics.marginBottomDp,
                        vScrollOffsetDp = vScrollOffsetDp,
                        onSetTopMarginDp = uiState.onSetTopMarginDp,
                        onSetBottomMarginDp = uiState.onSetBottomMarginDp,
                        onGuideChange = { activeRulerGuide = it }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(hScroll, enabled = scaledPageW > availableWidthDp + 4f),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .width((scaledPageW + 20f).dp)
                                .renderNodeScrollLayer(),
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            items(pages, key = { it.pageNumber }) { page ->
                                // Scale page visually on a dedicated RenderNode while reporting exact scaled bounds to scroll containers
                                Box(
                                    modifier = Modifier
                                        .layout { measurable, constraints ->
                                            val placeable = measurable.measure(constraints.copy(maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
                                            val scaledW = (placeable.width * visualZoom).roundToInt().coerceAtLeast(1)
                                            val scaledH = (placeable.height * visualZoom).roundToInt().coerceAtLeast(1)
                                            layout(scaledW, scaledH) {
                                                placeable.placeRelative(0, 0)
                                            }
                                        }
                                        .renderNodeZoomLayer(
                                            scaleProvider = { visualZoom },
                                            origin = TransformOrigin(0f, 0f)
                                        )
                                ) {
                                    WsPhysicalPaperPage(
                                        page = page,
                                        layout = pageLayout,
                                        uiState = uiState
                                    )
                                }
                            }
                        }
                    }

                    // Desktop dashed alignment hairline guide & live inch measurement HUD during ruler drags
                    val currentGuide = activeRulerGuide
                    if (showRulersNow && currentGuide != null) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lineColor = p.writerBlue.copy(alpha = 0.85f)
                            if (currentGuide.isVerticalAxis) {
                                val yPx = currentGuide.axisOffsetDp.dp.toPx().coerceIn(0f, size.height)
                                drawLine(
                                    color = lineColor,
                                    start = Offset(0f, yPx),
                                    end = Offset(size.width, yPx),
                                    strokeWidth = 1.4.dp.toPx(),
                                    pathEffect = guideDash
                                )
                            } else {
                                val trackWidthDp = with(density) { size.width.toDp().value }
                                val pageLeftDp = if (scaledPageW + 20f <= trackWidthDp) {
                                    (trackWidthDp - scaledPageW) / 2f
                                } else {
                                    10f - with(density) { hScroll.value.toDp().value }
                                }
                                val xPx = (pageLeftDp + currentGuide.axisOffsetDp).dp.toPx().coerceIn(0f, size.width)
                                drawLine(
                                    color = lineColor,
                                    start = Offset(xPx, 0f),
                                    end = Offset(xPx, size.height),
                                    strokeWidth = 1.4.dp.toPx(),
                                    pathEffect = guideDash
                                )
                            }
                        }
                        Text(
                            text = currentGuide.measurementLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .clip(CircleShape)
                                .background(Color(0xD90F172A))
                                .border(0.8.dp, p.writerBlue.copy(alpha = 0.65f), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    // Floating translucent Page X / Y badge isolated into its own scope so scroll updates stay zero-cost
                    if (pages.size > 1 || uiState.viewMode == WsWriterViewMode.PRINT_LAYOUT) {
                        WsWriterCanvasPageBadge(
                            pageNumProvider = { visiblePageNum },
                            totalPages = pages.size,
                            onClick = { uiState.onOpenDialog("PAGE_SETUP") },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

// Isolated floating page counter pill so firstVisibleItemIndex changes never recompose the LazyColumn
@Composable
private fun WsWriterCanvasPageBadge(
    pageNumProvider: () -> Int,
    totalPages: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        text = "Page ${pageNumProvider()} / $totalPages",
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xB80F172A))
            .border(0.6.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    )
}
