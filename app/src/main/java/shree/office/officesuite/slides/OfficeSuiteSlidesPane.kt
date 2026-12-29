package shree.office.officesuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import shree.office.ui.components.WsAiFloatingFab
import shree.office.ui.components.twoFingerPinchZoom
import shree.office.ui.screens.PdfViewerArea
import java.io.File
import kotlin.math.roundToInt
import shree.office.model.RibbonDockPosition
import shree.office.model.SlideDeck

// Stable state-holder bridge isolating PDF and Slides pane rendering from OfficeSuiteApp.kt.
@Stable
internal class WsSlidesHostBridge(
    initialPalette: WsPalette,
    initialDeck: SlideDeck,
    initialRibbonDockPosition: RibbonDockPosition,
    val onUpdateSlidesAction: (SlideDeck) -> Unit,
    val onToggleRibbonDock: () -> Unit,
    val onOpenBackstageRecent: () -> Unit,
    val onPickPicture: () -> Unit,
    val onStartSlideshow: () -> Unit,
    val onOpenAiCopilot: () -> Unit,
    val onToast: (String) -> Unit,
    val onStartSlideshowFromCurrent: () -> Unit = onStartSlideshow
) {
    // Host-synchronized display properties
    var palette by mutableStateOf(initialPalette)
    var ribbonDockPosition by mutableStateOf(initialRibbonDockPosition)
    var showAiFloatingBubble by mutableStateOf(true)

    // Ribbon & viewport state
    var slidesTab by mutableStateOf(WsSlidesRibbonTab.HOME)
    var activeDrawTool by mutableStateOf(WsDrawTool.SELECT)
    var slideZoomPercent by mutableIntStateOf(100)
    var slidesViewMode by mutableStateOf(WsSlidesViewMode.NORMAL)
    var ribbonPinned by mutableStateOf(true)
    var transientRibbonOpen by mutableStateOf(false)

    // Live slide deck state synced without echoing self-initiated mutations
    var slideDeck by mutableStateOf(initialDeck)
    var lastPushedDeck: SlideDeck? = null
    val slideItems: SnapshotStateList<WsSlideItem> = mutableStateListOf<WsSlideItem>().apply {
        addAll(initialDeck.toWsSlides())
    }
    var activeSlideIndex by mutableIntStateOf(
        initialDeck.activeSlideIndex.coerceIn(0, (slideItems.size - 1).coerceAtLeast(0))
    )
    val slideStrokes: SnapshotStateList<WsInkStroke> = mutableStateListOf<WsInkStroke>().apply {
        addAll(initialDeck.extractWsInkStrokes())
    }
    val slideTransition: WsSlideTransition
        get() = slideItems.getOrElse(activeSlideIndex) { WsSlideItem() }.transition

    // Syncs external SlideDeck updates (e.g. Undo/Redo/AI insert) while ignoring self-pushed instances
    fun syncFromExternalDeck(nextDeck: SlideDeck) {
        slideDeck = nextDeck
        if (nextDeck === lastPushedDeck) return
        val mapped = nextDeck.toWsSlides()
        val mappedStrokes = nextDeck.extractWsInkStrokes()
        if (mapped != slideItems.toList()) {
            slideItems.clear()
            slideItems.addAll(mapped)
            activeSlideIndex = nextDeck.activeSlideIndex.coerceIn(0, (slideItems.size - 1).coerceAtLeast(0))
        }
        if (mappedStrokes != slideStrokes.toList()) {
            slideStrokes.clear()
            slideStrokes.addAll(mappedStrokes)
        }
    }

    // Commits current slides and ink strokes back to persistent tab storage
    fun syncSlidesToDeck() {
        val next = slideDeck
            .withUpdatedWsSlides(slideItems.toList(), activeSlideIndex)
            .withUpdatedWsInkStrokes(slideStrokes.toList())
        lastPushedDeck = next
        slideDeck = next
        onUpdateSlidesAction(next)
    }

    // Setter helpers for child Slides pane composables
    val onSetSlidesTab: (WsSlidesRibbonTab) -> Unit = { slidesTab = it }
    val onSetActiveDrawTool: (WsDrawTool) -> Unit = { activeDrawTool = it }
    val onSetActiveSlideIndex: (Int) -> Unit = { activeSlideIndex = it }
    val onSetSlideZoomPercent: (Int) -> Unit = { slideZoomPercent = it }
    val onSetSlidesViewMode: (WsSlidesViewMode) -> Unit = { slidesViewMode = it }
    val onSetRibbonPinned: (Boolean) -> Unit = { ribbonPinned = it }
    val onSetTransientRibbonOpen: (Boolean) -> Unit = { transientRibbonOpen = it }
    val onSyncSlidesToDeck: () -> Unit = ::syncSlidesToDeck
}

@Composable
internal fun WsPdfWorkspacePane(
    filePath: String,
    title: String,
    onOpenPrintPreview: () -> Unit,
    onShareFile: () -> Unit,
    onSavePdfCopy: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val pdfFile = remember(filePath) { File(filePath) }
    PdfViewerArea(
        file = pdfFile,
        title = title,
        modifier = modifier,
        showStudioToolbar = true,
        onPrintClick = onOpenPrintPreview,
        onSavePdfCopy = onSavePdfCopy,
        onSharePdf = onShareFile
    )
}

@Composable
internal fun WsSlidesWorkspacePane(
    bridge: WsSlidesHostBridge,
    modifier: Modifier = Modifier
) {
    val baseDensity = LocalDensity.current
    val slidesRibbonScale = (bridge.slideZoomPercent / 100f).coerceIn(0.76f, 1.28f)
    val scaledSlidesDensity = remember(baseDensity, slidesRibbonScale) {
        Density(baseDensity.density * slidesRibbonScale, baseDensity.fontScale)
    }
    val isSlidesBottomDocked = bridge.ribbonDockPosition == RibbonDockPosition.BOTTOM

    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .twoFingerPinchZoom { factor ->
                    bridge.onSetSlideZoomPercent((bridge.slideZoomPercent * factor).roundToInt().coerceIn(50, 200))
                }
        ) {
            if (!isSlidesBottomDocked) {
                WsSlidesRibbonChrome(
                    bridge = bridge,
                    scaledDensity = scaledSlidesDensity,
                    isBottomDocked = false
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                WsSlidesCanvas(
                    slides = bridge.slideItems,
                    activeIndex = bridge.activeSlideIndex,
                    transition = bridge.slideTransition,
                    drawTool = bridge.activeDrawTool,
                    strokes = bridge.slideStrokes,
                    zoomPercent = bridge.slideZoomPercent,
                    viewMode = bridge.slidesViewMode,
                    onAddStroke = {
                        bridge.slideStrokes.add(it)
                        bridge.onSyncSlidesToDeck()
                    },
                    onEraseNear = { pos ->
                        bridge.slideStrokes.removeAll { st ->
                            st.pageIndex == bridge.activeSlideIndex && st.points.any { (it - pos).getDistance() < 28f }
                        }
                        bridge.onSyncSlidesToDeck()
                    },
                    onSelectSlide = bridge.onSetActiveSlideIndex,
                    onMoveSlide = { fromIdx, toIdx ->
                        if (fromIdx in bridge.slideItems.indices && toIdx in bridge.slideItems.indices && fromIdx != toIdx) {
                            val moved = bridge.slideItems.removeAt(fromIdx)
                            bridge.slideItems.add(toIdx, moved)
                            val remapped = remapWsStrokesOnMove(bridge.slideStrokes, fromIdx, toIdx)
                            bridge.slideStrokes.clear()
                            bridge.slideStrokes.addAll(remapped)
                            bridge.onSetActiveSlideIndex(toIdx)
                            bridge.onSyncSlidesToDeck()
                        }
                    },
                    onUpdateTitle = {
                        val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesCanvas
                        bridge.slideItems[bridge.activeSlideIndex] = cur.copy(title = it)
                        bridge.onSyncSlidesToDeck()
                    },
                    onUpdateSubtitle = {
                        val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesCanvas
                        bridge.slideItems[bridge.activeSlideIndex] = cur.copy(subtitle = it)
                        bridge.onSyncSlidesToDeck()
                    },
                    aspectRatio = bridge.slideDeck.aspectRatio,
                    footerText = bridge.slideDeck.footerText,
                    onUpdateSpeakerNotes = { notes ->
                        val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesCanvas
                        bridge.slideItems[bridge.activeSlideIndex] = cur.copy(speakerNotes = notes)
                        bridge.onSyncSlidesToDeck()
                    },
                    onRemoveShape = { shapeIdx ->
                        val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesCanvas
                        if (shapeIdx in cur.shapes.indices) {
                            val nextShapes = cur.shapes.toMutableList().apply { removeAt(shapeIdx) }
                            bridge.slideItems[bridge.activeSlideIndex] = cur.copy(shapes = nextShapes)
                            bridge.onSyncSlidesToDeck()
                        }
                    },
                    onRemoveExtraNote = { noteIdx ->
                        val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesCanvas
                        if (noteIdx in cur.extraNotes.indices) {
                            val nextNotes = cur.extraNotes.toMutableList().apply { removeAt(noteIdx) }
                            bridge.slideItems[bridge.activeSlideIndex] = cur.copy(extraNotes = nextNotes)
                            bridge.onSyncSlidesToDeck()
                        }
                    },
                    onClearTable = {
                        val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesCanvas
                        bridge.slideItems[bridge.activeSlideIndex] = cur.copy(tableSummary = null)
                        bridge.onSyncSlidesToDeck()
                    },
                    modifier = Modifier.fillMaxSize()
                )
                if (bridge.showAiFloatingBubble) {
                    WsAiFloatingFab(
                        accent = bridge.palette.themeAccent,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 14.dp),
                        onClick = bridge.onOpenAiCopilot
                    )
                }
                if (!bridge.ribbonPinned && bridge.transientRibbonOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.08f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { bridge.onSetTransientRibbonOpen(false) }
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = bridge.transientRibbonOpen,
                        enter = fadeIn() + slideInVertically { if (isSlidesBottomDocked) it / 4 else -it / 4 },
                        exit = fadeOut() + slideOutVertically { if (isSlidesBottomDocked) it / 4 else -it / 4 },
                        modifier = Modifier.align(if (isSlidesBottomDocked) Alignment.BottomCenter else Alignment.TopCenter)
                    ) {
                        CompositionLocalProvider(LocalDensity provides scaledSlidesDensity) {
                            WsSlidesRibbonSection(bridge = bridge)
                        }
                    }
                }
            }

            if (isSlidesBottomDocked) {
                WsSlidesRibbonChrome(
                    bridge = bridge,
                    scaledDensity = scaledSlidesDensity,
                    isBottomDocked = true
                )
            }
        }

        WsStatusBar(
            statusText = "Slide ${bridge.activeSlideIndex + 1} of ${bridge.slideItems.size} • ${bridge.slideTransition.label}",
            viewMode = WsSheetViewMode.NORMAL,
            zoomPercent = bridge.slideZoomPercent,
            onSetViewMode = {},
            onZoomChange = bridge.onSetSlideZoomPercent,
            slidesViewMode = bridge.slidesViewMode,
            onSetSlidesViewMode = bridge.onSetSlidesViewMode
        )
    }
}

@Composable
private fun WsSlidesRibbonChrome(
    bridge: WsSlidesHostBridge,
    scaledDensity: Density,
    isBottomDocked: Boolean
) {
    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        if (isBottomDocked && bridge.ribbonPinned) {
            WsSlidesRibbonSection(bridge = bridge)
        }
        WsRibbonTabStrip(
            tabs = WsSlidesRibbonTab.entries.map { it.label },
            selectedIndex = bridge.slidesTab.ordinal,
            isPinned = bridge.ribbonPinned,
            isOverlayOpen = bridge.transientRibbonOpen,
            onTogglePin = {
                bridge.onSetRibbonPinned(!bridge.ribbonPinned)
                bridge.onSetTransientRibbonOpen(false)
            },
            onToggleDock = bridge.onToggleRibbonDock,
            isBottomDocked = isBottomDocked,
            onFileClick = {
                bridge.onSetTransientRibbonOpen(false)
                bridge.onOpenBackstageRecent()
            },
            onSelectTab = { idx ->
                val chosen = WsSlidesRibbonTab.entries[idx]
                if (!bridge.ribbonPinned) {
                    if (bridge.transientRibbonOpen && bridge.slidesTab == chosen) {
                        bridge.onSetTransientRibbonOpen(false)
                    } else {
                        bridge.onSetSlidesTab(chosen)
                        bridge.onSetTransientRibbonOpen(true)
                    }
                } else {
                    bridge.onSetSlidesTab(chosen)
                }
                if (chosen != WsSlidesRibbonTab.DRAW) bridge.onSetActiveDrawTool(WsDrawTool.SELECT)
            }
        )
        if (!isBottomDocked && bridge.ribbonPinned) {
            WsSlidesRibbonSection(bridge = bridge)
        }
    }
}

@Composable
private fun WsSlidesRibbonSection(bridge: WsSlidesHostBridge) {
    WsSlidesRibbon(
        tab = bridge.slidesTab,
        drawTool = bridge.activeDrawTool,
        transition = bridge.slideTransition,
        canDeleteSlide = bridge.slideItems.size > 1,
        onAddSlide = {
            bridge.slideItems.add(
                WsSlideItem(
                    title = "Slide ${bridge.slideItems.size + 1}",
                    subtitle = "Add content",
                    id = shree.office.model.newUid("sld")
                )
            )
            bridge.onSetActiveSlideIndex(bridge.slideItems.lastIndex)
            bridge.onSyncSlidesToDeck()
        },
        onDuplicateSlide = {
            val activeIdx = bridge.activeSlideIndex
            val cur = bridge.slideItems.getOrNull(activeIdx) ?: return@WsSlidesRibbon
            bridge.slideItems.add(
                activeIdx + 1,
                cur.copy(title = "${cur.title} (Copy)", id = shree.office.model.newUid("sld"))
            )
            val remapped = remapWsStrokesOnDuplicate(bridge.slideStrokes, activeIdx)
            bridge.slideStrokes.clear()
            bridge.slideStrokes.addAll(remapped)
            bridge.onSetActiveSlideIndex(activeIdx + 1)
            bridge.onSyncSlidesToDeck()
        },
        onDeleteSlide = {
            if (bridge.slideItems.size > 1) {
                val activeIdx = bridge.activeSlideIndex
                if (activeIdx !in bridge.slideItems.indices) return@WsSlidesRibbon
                bridge.slideItems.removeAt(activeIdx)
                val remapped = remapWsStrokesOnDelete(bridge.slideStrokes, activeIdx)
                bridge.slideStrokes.clear()
                bridge.slideStrokes.addAll(remapped)
                bridge.onSetActiveSlideIndex(activeIdx.coerceAtMost(bridge.slideItems.lastIndex))
                bridge.onSyncSlidesToDeck()
            }
        },
        onAddTextBox = {
            val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesRibbon
            bridge.slideItems[bridge.activeSlideIndex] = cur.copy(extraNotes = cur.extraNotes + "Key point ${cur.extraNotes.size + 1}")
            bridge.onSyncSlidesToDeck()
        },
        onAddShape = { sh ->
            val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesRibbon
            bridge.slideItems[bridge.activeSlideIndex] = cur.copy(shapes = cur.shapes + sh)
            bridge.onSyncSlidesToDeck()
        },
        onAddTable = {
            val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesRibbon
            bridge.slideItems[bridge.activeSlideIndex] = cur.copy(tableSummary = "Item | Q1 | Q2\nSales | 40 | 65")
            bridge.onSyncSlidesToDeck()
        },
        onPickPicture = bridge.onPickPicture,
        onSelectDrawTool = bridge.onSetActiveDrawTool,
        onApplyTheme = { bg, fg, ac ->
            for (i in bridge.slideItems.indices) {
                bridge.slideItems[i] = bridge.slideItems[i].copy(bgHex = bg, textHex = fg, accentHex = ac)
            }
            bridge.onSyncSlidesToDeck()
        },
        onSetTransition = { tr ->
            val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesRibbon
            bridge.slideItems[bridge.activeSlideIndex] = cur.copy(transition = tr)
            bridge.onSyncSlidesToDeck()
            bridge.onToast("Transition: ${tr.label}")
        },
        onStartSlideshow = bridge.onStartSlideshow,
        onStartSlideshowFromCurrent = bridge.onStartSlideshowFromCurrent,
        aspectRatio = bridge.slideDeck.aspectRatio,
        isCurrentHidden = bridge.slideItems.getOrNull(bridge.activeSlideIndex)?.isHidden == true,
        showSlideNumber = bridge.slideItems.getOrNull(bridge.activeSlideIndex)?.showSlideNumber ?: true,
        onSetAspectRatio = { ratio ->
            val next = bridge.slideDeck.copy(aspectRatio = ratio)
            bridge.slideDeck = next
            bridge.onSyncSlidesToDeck()
            bridge.onToast("Slide size: ${ratio.label}")
        },
        onToggleHideSlide = {
            val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesRibbon
            bridge.slideItems[bridge.activeSlideIndex] = cur.copy(isHidden = !cur.isHidden)
            bridge.onSyncSlidesToDeck()
            bridge.onToast(if (!cur.isHidden) "Slide hidden" else "Slide visible")
        },
        onToggleSlideNumber = {
            val cur = bridge.slideItems.getOrNull(bridge.activeSlideIndex) ?: return@WsSlidesRibbon
            bridge.slideItems[bridge.activeSlideIndex] = cur.copy(showSlideNumber = !cur.showSlideNumber)
            bridge.onSyncSlidesToDeck()
        },
        onCommandExecuted = { if (!bridge.ribbonPinned) bridge.onSetTransientRibbonOpen(false) }
    )
}

// Remaps and clones freehand ink strokes when duplicating a slide at duplicatedIdx
internal fun remapWsStrokesOnDuplicate(strokes: List<WsInkStroke>, duplicatedIdx: Int): List<WsInkStroke> {
    val out = ArrayList<WsInkStroke>(strokes.size + 4)
    strokes.forEach { st ->
        when {
            st.pageIndex == duplicatedIdx -> {
                out.add(st)
                out.add(st.copy(pageIndex = duplicatedIdx + 1))
            }
            st.pageIndex > duplicatedIdx -> out.add(st.copy(pageIndex = st.pageIndex + 1))
            else -> out.add(st)
        }
    }
    return out
}

// Drops deleted slide strokes and shifts subsequent slide indices down by one
internal fun remapWsStrokesOnDelete(strokes: List<WsInkStroke>, deletedIdx: Int): List<WsInkStroke> =
    strokes.mapNotNull { st ->
        when {
            st.pageIndex == deletedIdx -> null
            st.pageIndex > deletedIdx -> st.copy(pageIndex = st.pageIndex - 1)
            else -> st
        }
    }

// Remaps slide ink stroke indices cleanly when moving a slide from fromIdx to toIdx
internal fun remapWsStrokesOnMove(strokes: List<WsInkStroke>, fromIdx: Int, toIdx: Int): List<WsInkStroke> {
    if (fromIdx == toIdx) return strokes
    return strokes.map { st ->
        val nextPage = when {
            st.pageIndex == fromIdx -> toIdx
            fromIdx < toIdx && st.pageIndex in (fromIdx + 1)..toIdx -> st.pageIndex - 1
            fromIdx > toIdx && st.pageIndex in toIdx until fromIdx -> st.pageIndex + 1
            else -> st.pageIndex
        }
        if (nextPage == st.pageIndex) st else st.copy(pageIndex = nextPage)
    }
}

