package shree.office.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AlignHorizontalLeft
import androidx.compose.material.icons.automirrored.filled.AlignHorizontalRight
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.SpeakerNotes
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.data.OfficeTemplates
import shree.office.engine.CompiledPattern
import shree.office.engine.SearchEngine
import shree.office.engine.SearchOptions
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.OfficeTokens

private data class SlideFindMatch(val slideIdx: Int, val elementId: String?)

// Clean, lightweight MS PowerPoint presentation editor with File Backstage, spring slide transitions,
// 16:9 & 4:3 stage, Text/WordArt/Charts/Tables/SmartArt/Shapes, Themes, Notes, Sorter & Presenter Mode
@Composable
fun SlidesEditorScreen(
    tab: OpenTab,
    openTabs: List<OpenTab>,
    onGoHome: () -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onCloseOpenTab: (String) -> Unit,
    onQuickCreateTab: (OfficeFileType) -> Unit,
    onUpdateDeck: (recordUndo: Boolean, transform: (SlideDeck) -> SlideDeck) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onSaveCopy: () -> Unit,
    onExportFormat: (String) -> Unit,
    onSavePdfToDevice: () -> Unit,
    onRenameTab: (String) -> Unit,
    onExportClick: () -> Unit,
    onOpenLocalShare: (() -> Unit)? = null,
    onPrintClick: (() -> Unit)? = null,
    ribbonDockPosition: RibbonDockPosition = RibbonDockPosition.TOP,
    onToggleRibbonDockPosition: () -> Unit = {},
    onCreateFromTemplate: ((shree.office.data.OfficeTemplateItem) -> Unit)? = null
) {
    val context = LocalContext.current
    val deck = tab.slideDeck ?: OfficeTemplates.createSlideDeck("ppt_blank")
    val activeIdx = deck.activeSlideIndex.coerceIn(0, (deck.slides.size - 1).coerceAtLeast(0))
    val currentSlide = deck.slides.getOrElse(activeIdx) { SlidePage() }
    val theme = SlideThemes.byId(deck.themeId)

    var selectedElementId by remember(tab.tabId, activeIdx) { mutableStateOf<String?>(null) }
    var copiedElement by remember { mutableStateOf<SlideElement?>(null) }
    var paintedStyleSource by remember { mutableStateOf<SlideElement?>(null) }
    var ribbonTabIndex by remember { mutableIntStateOf(1) } // 0 = File, 1 = Home
    var rollupMenuOpen by remember { mutableStateOf(false) }
    var ribbonExpanded by remember { mutableStateOf(true) }
    var showBackstage by remember { mutableStateOf(false) }
    var showGridGuides by remember { mutableStateOf(false) }
    var showLayoutMenu by remember { mutableStateOf(false) }

    // Dialog & Slideshow states
    var isPresenting by remember { mutableStateOf(false) }
    var presentStartIdx by remember { mutableIntStateOf(0) }
    var presentAutoPlay by remember { mutableStateOf(false) }
    var showEditTextDialog by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showSlideBgDialog by remember { mutableStateOf(false) }
    var showNotesDialog by remember { mutableStateOf(false) }
    var showLayoutPicker by remember { mutableStateOf(false) }
    var showSlideSorter by remember { mutableStateOf(false) }
    var showEditChartDialog by remember { mutableStateOf(false) }
    var showEditTableDialog by remember { mutableStateOf(false) }
    var showHeaderFooterDialog by remember { mutableStateOf(false) }
    var showFindReplaceDialog by remember { mutableStateOf(false) }
    var showActionLinkDialog by remember { mutableStateOf(false) }
    var showDocPropertiesDialog by remember { mutableStateOf(false) }
    var showRenameDeckDialog by remember { mutableStateOf(false) }
    var renameDeckDraft by remember { mutableStateOf("") }
    var showSlidesAiDialog by remember { mutableStateOf(false) }
    var showAiSettingsDialog by remember { mutableStateOf(false) }

    // Live Regex Find & Replace across all slides in presentation
    var showInlineFind by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var findUseRegex by remember { mutableStateOf(false) }
    var findMatchCase by remember { mutableStateOf(false) }
    var currentFindIdx by remember { mutableIntStateOf(0) }

    val selectedElement = currentSlide.elements.find { it.id == selectedElementId }

    // Zero-permission Photo Picker for inserting images onto the active slide
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val imgEl = SlideElement(
                kind = SlideElementKind.IMAGE,
                x = 0.22f, y = 0.22f, width = 0.56f, height = 0.54f,
                imageUri = uri.toString()
            )
            onUpdateDeck(true) { d ->
                d.copy(slides = d.slides.mapIndexed { i, s -> if (i == activeIdx) s.copy(elements = s.elements + imgEl) else s })
            }
            selectedElementId = imgEl.id
        }
    }

    // Helper: updates the active slide cleanly
    fun mutateActiveSlide(recordUndo: Boolean = true, transform: (SlidePage) -> SlidePage) {
        onUpdateDeck(recordUndo) { d ->
            d.copy(slides = d.slides.mapIndexed { idx, s -> if (idx == activeIdx) transform(s) else s })
        }
    }

    // Helper: updates the currently selected element on the active slide
    fun mutateSelectedElement(recordUndo: Boolean = true, transform: (SlideElement) -> SlideElement) {
        val eid = selectedElementId ?: return
        mutateActiveSlide(recordUndo) { s ->
            s.copy(elements = s.elements.map { if (it.id == eid) transform(it) else it })
        }
    }

    // Adds a new element onto the current slide and selects it
    fun addElement(el: SlideElement) {
        mutateActiveSlide(true) { it.copy(elements = it.elements + el) }
        selectedElementId = el.id
    }

    // Inserts MS PowerPoint-style SmartArt multi-object diagrams onto the active slide
    fun insertSmartArt(preset: String) {
        val created = when (preset) {
            "PROCESS" -> listOf(
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.05f, y = 0.36f, width = 0.24f, height = 0.28f, text = "1. Discover", bold = true, fontSizeSp = 13f, fillColorHex = theme.accentHex, textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER, animation = ElementAnimation.FLY_UP),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ARROW, x = 0.30f, y = 0.44f, width = 0.07f, height = 0.12f, fillColorHex = theme.bodyHex),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.38f, y = 0.36f, width = 0.24f, height = 0.28f, text = "2. Build", bold = true, fontSizeSp = 13f, fillColorHex = theme.accentHex, textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER, animation = ElementAnimation.FLY_UP),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ARROW, x = 0.63f, y = 0.44f, width = 0.07f, height = 0.12f, fillColorHex = theme.bodyHex),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.71f, y = 0.36f, width = 0.24f, height = 0.28f, text = "3. Launch", bold = true, fontSizeSp = 13f, fillColorHex = theme.accentHex, textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER, animation = ElementAnimation.FLY_UP)
            )
            "ORG" -> listOf(
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.34f, y = 0.14f, width = 0.32f, height = 0.22f, text = "Director", bold = true, fontSizeSp = 13f, fillColorHex = theme.accentHex, textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER, animation = ElementAnimation.ZOOM_IN),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.56f, width = 0.26f, height = 0.24f, text = "Product", bold = true, fontSizeSp = 12f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.titleHex, align = HorizontalAlign.CENTER, animation = ElementAnimation.FLY_UP),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.37f, y = 0.56f, width = 0.26f, height = 0.24f, text = "Engineering", bold = true, fontSizeSp = 12f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.titleHex, align = HorizontalAlign.CENTER, animation = ElementAnimation.FLY_UP),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.68f, y = 0.56f, width = 0.26f, height = 0.24f, text = "Growth", bold = true, fontSizeSp = 12f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.titleHex, align = HorizontalAlign.CENTER, animation = ElementAnimation.FLY_UP)
            )
            "COMPARE" -> listOf(
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.05f, y = 0.20f, width = 0.42f, height = 0.64f, text = "Option A\n• Lower Cost\n• Faster Rollout", bold = true, fontSizeSp = 13f, fillColorHex = theme.surfaceHex, borderColorHex = "#10B981", textColorHex = theme.titleHex, align = HorizontalAlign.LEFT, animation = ElementAnimation.FLY_UP),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.53f, y = 0.20f, width = 0.42f, height = 0.64f, text = "Option B\n• High Scale\n• Full Automation", bold = true, fontSizeSp = 13f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.titleHex, align = HorizontalAlign.LEFT, animation = ElementAnimation.FLY_UP)
            )
            else -> listOf(
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.28f, width = 0.27f, height = 0.48f, text = "KPI 1\n+42%", bold = true, fontSizeSp = 15f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.titleHex, align = HorizontalAlign.CENTER, animation = ElementAnimation.ZOOM_IN),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.365f, y = 0.28f, width = 0.27f, height = 0.48f, text = "KPI 2\n₹1.8Cr", bold = true, fontSizeSp = 15f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.titleHex, align = HorizontalAlign.CENTER, animation = ElementAnimation.ZOOM_IN),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.67f, y = 0.28f, width = 0.27f, height = 0.48f, text = "KPI 3\n99.4%", bold = true, fontSizeSp = 15f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.titleHex, align = HorizontalAlign.CENTER, animation = ElementAnimation.ZOOM_IN)
            )
        }
        mutateActiveSlide(true) { it.copy(elements = it.elements + created) }
        selectedElementId = created.first().id
    }

    // Moves the active slide left (-1) or right (+1) in the presentation order
    fun reorderActiveSlide(delta: Int) {
        val target = activeIdx + delta
        if (target !in deck.slides.indices) return
        onUpdateDeck(true) { d ->
            val list = d.slides.toMutableList()
            val moved = list.removeAt(activeIdx)
            list.add(target, moved)
            d.copy(slides = list, activeSlideIndex = target)
        }
    }

    // Inserts a Bar, Line, or Pie chart element onto the slide
    fun insertChart(kind: ChartKind) {
        addElement(
            SlideElement(
                kind = SlideElementKind.CHART,
                chartKind = kind,
                x = 0.12f, y = 0.24f, width = 0.76f, height = 0.56f,
                text = "${kind.label} Overview",
                chartLabels = listOf("Q1", "Q2", "Q3", "Q4"),
                chartValues = listOf(22.0, 48.0, 64.0, 92.0),
                fillColorHex = theme.surfaceHex,
                textColorHex = theme.titleHex
            )
        )
    }

    // Full-screen Slideshow Presenter mode takes over when active
    if (isPresenting) {
        SlideshowPresenterOverlay(
            deck = deck,
            startSlideIndex = presentStartIdx,
            initialAutoPlay = presentAutoPlay,
            onExit = { isPresenting = false; presentAutoPlay = false }
        )
        return
    }

    // Clean, lightweight MS PowerPoint Ribbon with File Backstage (normal focused controls)
    val pptTabs = remember {
        listOf(
            "File" to Icons.Default.FolderOpen,
            "Home" to Icons.Default.FormatShapes,
            "Insert" to Icons.Default.AddBox,
            "Design" to Icons.Default.Palette,
            "Show" to Icons.Default.Slideshow
        )
    }

    val colors = MaterialTheme.colorScheme
    val hiddenSuffix = if (currentSlide.isHidden) " • Hidden" else ""

    val findOptions = remember(findQuery, findUseRegex, findMatchCase) {
        SearchOptions(query = findQuery, useRegex = findUseRegex, matchCase = findMatchCase)
    }
    val compiledFind = remember(findOptions, showInlineFind) {
        if (!showInlineFind) CompiledPattern.Empty else SearchEngine.compile(findOptions)
    }
    val slideFindMatches = remember(deck.slides, compiledFind) {
        if (compiledFind !is CompiledPattern.Valid) emptyList()
        else buildList {
            deck.slides.forEachIndexed { sIdx, s ->
                s.elements.forEach { el ->
                    if (SearchEngine.findRanges(el.text, compiledFind).isNotEmpty()) {
                        add(SlideFindMatch(sIdx, el.id))
                    }
                }
                if (s.speakerNotes.isNotBlank() && SearchEngine.findRanges(s.speakerNotes, compiledFind).isNotEmpty()) {
                    add(SlideFindMatch(sIdx, null))
                }
            }
        }
    }
    val safeFindIdx = if (slideFindMatches.isEmpty()) 0 else currentFindIdx.coerceIn(0, slideFindMatches.lastIndex)
    val activeSlideMatch = slideFindMatches.getOrNull(safeFindIdx)

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .desktopShortcuts(
                onSave = onSave,
                onUndo = onUndo,
                onRedo = onRedo,
                onFind = { showInlineFind = true },
                onEscape = { if (showInlineFind) showInlineFind = false else rollupMenuOpen = false },
                onArrow = { _, dCol, _ ->
                    if (dCol != 0) {
                        val nextIdx = (activeIdx + dCol).coerceIn(0, deck.slides.lastIndex)
                        if (nextIdx != activeIdx) {
                            onUpdateDeck(false) { it.copy(activeSlideIndex = nextIdx) }
                            selectedElementId = null
                        }
                    }
                }
            )
    ) {
        // Editor Header with Monitor Workspace Menu & Slideshow Play button
        EditorTopActionBar(
            title = tab.fileEntry.title,
            subtitle = "Slide ${activeIdx + 1}/${deck.slides.size} • ${deck.aspectRatio.label} • ${theme.name}$hiddenSuffix",
            accentColor = OfficeTokens.SlideOrange,
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            onSave = onSave,
            onExport = onExportClick,
            secondaryActionIcon = Icons.Default.DesktopWindows,
            secondaryActionDesc = "Slide Workspace & Display",
            secondaryActionTestTag = "slides_layout_menu_btn",
            secondaryActionActive = showLayoutMenu || showSlideSorter || showGridGuides,
            onSecondaryAction = { showLayoutMenu = !showLayoutMenu },
            secondaryActionMenu = {
                ContextualBubbleMenu(
                    expanded = showLayoutMenu,
                    onDismissRequest = { showLayoutMenu = false },
                    title = "Slide Workspace",
                    direction = BubbleDirection.ROLL_DOWN,
                    layoutMode = BubbleLayoutMode.COMPACT_LIST,
                    accentColor = OfficeTokens.SlideOrange,
                    options = listOf(
                        BubbleOption(
                            label = "Single Slide Stage",
                            subtitle = "Normal slide editing canvas",
                            icon = Icons.Default.DesktopWindows,
                            selected = !showSlideSorter
                        ) {
                            showSlideSorter = false
                        },
                        BubbleOption(
                            label = "Slide Sorter Grid",
                            subtitle = "Overview & reorder slides",
                            icon = Icons.Default.GridView,
                            selected = showSlideSorter
                        ) {
                            showSlideSorter = true
                        },
                        BubbleOption(
                            label = "Alignment Grid & Guides",
                            icon = Icons.Default.GridOn,
                            selected = showGridGuides
                        ) {
                            showGridGuides = !showGridGuides
                        },
                        BubbleOption(
                            label = "Widescreen 16:9",
                            icon = Icons.Default.AspectRatio,
                            selected = deck.aspectRatio == SlideAspectRatio.WIDE_16_9
                        ) {
                            onUpdateDeck(true) { it.copy(aspectRatio = SlideAspectRatio.WIDE_16_9) }
                        },
                        BubbleOption(
                            label = "Standard 4:3",
                            icon = Icons.Default.CropLandscape,
                            selected = deck.aspectRatio == SlideAspectRatio.STD_4_3
                        ) {
                            onUpdateDeck(true) { it.copy(aspectRatio = SlideAspectRatio.STD_4_3) }
                        },
                        BubbleOption(
                            label = "Fullscreen Presenter",
                            subtitle = "Present deck from current slide",
                            icon = Icons.Default.PlayArrow,
                            selected = isPresenting
                        ) {
                            presentStartIdx = activeIdx
                            presentAutoPlay = false
                            isPresenting = true
                        }
                    )
                )
            },
            extraActionIcon = Icons.Default.PlayArrow,
            extraActionDesc = "Play Slideshow",
            onExtraAction = { presentStartIdx = activeIdx; presentAutoPlay = false; isPresenting = true }
        )

        // Live Non-Blocking Regex Find & Replace Bar across all slides in deck
        InlineFindReplaceBar(
            visible = showInlineFind,
            accentColor = OfficeTokens.SlideOrange,
            findQuery = findQuery,
            replaceQuery = replaceQuery,
            useRegex = findUseRegex,
            matchCase = findMatchCase,
            matchCount = slideFindMatches.size,
            currentMatchIndex = safeFindIdx,
            regexError = (compiledFind as? CompiledPattern.Invalid)?.message,
            onFindChange = { findQuery = it; currentFindIdx = 0 },
            onReplaceChange = { replaceQuery = it },
            onToggleRegex = { findUseRegex = !findUseRegex; currentFindIdx = 0 },
            onToggleCase = { findMatchCase = !findMatchCase; currentFindIdx = 0 },
            onPrevMatch = {
                if (slideFindMatches.isNotEmpty()) {
                    val prev = if (safeFindIdx <= 0) slideFindMatches.lastIndex else safeFindIdx - 1
                    currentFindIdx = prev
                    val m = slideFindMatches[prev]
                    onUpdateDeck(false) { it.copy(activeSlideIndex = m.slideIdx) }
                    selectedElementId = m.elementId
                }
            },
            onNextMatch = {
                if (slideFindMatches.isNotEmpty()) {
                    val next = (safeFindIdx + 1) % slideFindMatches.size
                    currentFindIdx = next
                    val m = slideFindMatches[next]
                    onUpdateDeck(false) { it.copy(activeSlideIndex = m.slideIdx) }
                    selectedElementId = m.elementId
                }
            },
            onReplaceCurrent = {
                val m = activeSlideMatch ?: return@InlineFindReplaceBar
                onUpdateDeck(true) { d ->
                    d.copy(slides = d.slides.mapIndexed { idx, s ->
                        if (idx != m.slideIdx) s
                        else if (m.elementId != null) {
                            s.copy(elements = s.elements.map { el ->
                                if (el.id != m.elementId) el
                                else el.copy(text = SearchEngine.replaceAll(el.text, replaceQuery, findOptions).first)
                            })
                        } else {
                            s.copy(speakerNotes = SearchEngine.replaceAll(s.speakerNotes, replaceQuery, findOptions).first)
                        }
                    })
                }
            },
            onReplaceAll = {
                if (slideFindMatches.isEmpty()) return@InlineFindReplaceBar
                var totalReplaced = 0
                onUpdateDeck(true) { d ->
                    d.copy(slides = d.slides.map { s ->
                        val nextEls = s.elements.map { el ->
                            val (rep, cnt) = SearchEngine.replaceAll(el.text, replaceQuery, findOptions)
                            totalReplaced += cnt
                            if (cnt > 0) el.copy(text = rep) else el
                        }
                        val (repNotes, nCnt) = SearchEngine.replaceAll(s.speakerNotes, replaceQuery, findOptions)
                        totalReplaced += nCnt
                        s.copy(elements = nextEls, speakerNotes = repNotes)
                    })
                }
                Toast.makeText(context, "Replaced $totalReplaced matches", Toast.LENGTH_SHORT).show()
            },
            onClose = { showInlineFind = false }
        )

        val activeSlideTabName = pptTabs.getOrNull(ribbonTabIndex)?.first ?: "Home"
        val slidesRibbonCallbacks = SlidesRibbonCallbacks(
            onMutateElement = { fn -> mutateSelectedElement(transform = fn) },
            onMutateSlide = { fn -> mutateActiveSlide(true, fn) },
            onUpdateDeck = { fn -> onUpdateDeck(true, fn) },
            onAddElement = { addElement(it) },
            onOpenLayoutPicker = { showLayoutPicker = true },
            onDuplicateSlide = {
                onUpdateDeck(true) { d ->
                    val clone = currentSlide.copy(id = newUid("sld"), elements = currentSlide.elements.map { it.copy(id = newUid("el")) })
                    val next = d.slides.toMutableList().apply { add(activeIdx + 1, clone) }
                    d.copy(slides = next, activeSlideIndex = activeIdx + 1)
                }
            },
            onDeleteSlide = {
                if (deck.slides.size > 1) {
                    onUpdateDeck(true) { d ->
                        val next = d.slides.filterIndexed { i, _ -> i != activeIdx }
                        d.copy(slides = next, activeSlideIndex = (activeIdx - 1).coerceAtLeast(0))
                    }
                }
            },
            onReorderSlide = { delta -> reorderActiveSlide(delta) },
            onCopy = {
                copiedElement = selectedElement
                Toast.makeText(context, "Object copied", Toast.LENGTH_SHORT).show()
            },
            onPaste = {
                copiedElement?.let { src ->
                    addElement(src.copy(id = newUid("el"), locked = false, x = (src.x + 0.04f).coerceAtMost(0.85f), y = (src.y + 0.04f).coerceAtMost(0.85f)))
                }
            },
            onTogglePainter = {
                paintedStyleSource = if (paintedStyleSource == null) selectedElement else null
                if (paintedStyleSource != null) Toast.makeText(context, "Tap another object to paint style", Toast.LENGTH_SHORT).show()
            },
            onOpenColors = { showColorDialog = true },
            onPickImage = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onInsertChart = { insertChart(it) },
            onInsertSmartArt = { insertSmartArt(it) },
            onOpenHeaderFooter = { showHeaderFooterDialog = true },
            onOpenSlideBg = { showSlideBgDialog = true },
            onToggleGuides = { showGridGuides = !showGridGuides },
            onOpenActionLink = { showActionLinkDialog = true },
            onPresentFromStart = { presentStartIdx = 0; presentAutoPlay = false; isPresenting = true },
            onPresentCurrent = { presentStartIdx = activeIdx; presentAutoPlay = false; isPresenting = true },
            onPresentAuto = { presentStartIdx = activeIdx; presentAutoPlay = true; isPresenting = true },
            onOpenSorter = { showSlideSorter = true },
            onOpenNotes = { showNotesDialog = true },
            onOpenFind = { showInlineFind = true },
            onApplyTransitionAll = {
                val chosen = currentSlide.transition
                onUpdateDeck(true) { d -> d.copy(slides = d.slides.map { it.copy(transition = chosen) }) }
            },
            onOpenAiCopilot = { showSlidesAiDialog = true }
        )
        val handleSlideTabClick: (Int) -> Unit = { idx ->
            val name = pptTabs.getOrNull(idx)?.first ?: "Home"
            if (name == "File") {
                showBackstage = true
                rollupMenuOpen = false
            } else if (idx == ribbonTabIndex && ribbonExpanded && !showBackstage) {
                ribbonExpanded = false
            } else {
                ribbonTabIndex = idx
                ribbonExpanded = true
                showBackstage = false
            }
        }
        val renderSlidesDeck: @Composable (Boolean, () -> Unit) -> Unit = { winOpen, onToggleWin ->
            Column(modifier = Modifier.fillMaxWidth()) {
                if (ribbonDockPosition == RibbonDockPosition.BOTTOM) {
                    androidx.compose.animation.AnimatedVisibility(visible = ribbonExpanded && activeSlideTabName != "File") {
                        OfficeDesktopRibbonCard(
                            groups = buildSlidesDeckGroups(
                                tabName = activeSlideTabName,
                                deck = deck,
                                currentSlide = currentSlide,
                                selectedElement = selectedElement,
                                theme = theme,
                                copiedAvailable = copiedElement != null,
                                painterActive = paintedStyleSource != null,
                                showGridGuides = showGridGuides,
                                showInlineFind = showInlineFind,
                                cb = slidesRibbonCallbacks
                            ),
                            defaultAccent = OfficeTokens.SlideOrange,
                            dockPosition = ribbonDockPosition
                        )
                    }
                    WorkSuiteRibbonTabStrip(
                        tabs = pptTabs,
                        selectedTabIndex = ribbonTabIndex,
                        ribbonExpanded = ribbonExpanded,
                        dockPosition = ribbonDockPosition,
                        accentColor = OfficeTokens.SlideOrange,
                        isBackstageOpen = showBackstage,
                        onSelectTab = handleSlideTabClick,
                        onToggleExpanded = { ribbonExpanded = !ribbonExpanded },
                        onToggleDockPosition = onToggleRibbonDockPosition,
                        leadingContent = {
                            WorkSuiteTabsSwitcherChip(
                                openTabCount = openTabs.size,
                                accentColor = OfficeTokens.SlideOrange,
                                isOpen = winOpen,
                                onClick = onToggleWin
                            )
                        }
                    )
                } else {
                    WorkSuiteRibbonTabStrip(
                        tabs = pptTabs,
                        selectedTabIndex = ribbonTabIndex,
                        ribbonExpanded = ribbonExpanded,
                        dockPosition = ribbonDockPosition,
                        accentColor = OfficeTokens.SlideOrange,
                        isBackstageOpen = showBackstage,
                        onSelectTab = handleSlideTabClick,
                        onToggleExpanded = { ribbonExpanded = !ribbonExpanded },
                        onToggleDockPosition = onToggleRibbonDockPosition,
                        leadingContent = {
                            WorkSuiteTabsSwitcherChip(
                                openTabCount = openTabs.size,
                                accentColor = OfficeTokens.SlideOrange,
                                isOpen = winOpen,
                                onClick = onToggleWin
                            )
                        }
                    )
                    androidx.compose.animation.AnimatedVisibility(visible = ribbonExpanded && activeSlideTabName != "File") {
                        OfficeDesktopRibbonCard(
                            groups = buildSlidesDeckGroups(
                                tabName = activeSlideTabName,
                                deck = deck,
                                currentSlide = currentSlide,
                                selectedElement = selectedElement,
                                theme = theme,
                                copiedAvailable = copiedElement != null,
                                painterActive = paintedStyleSource != null,
                                showGridGuides = showGridGuides,
                                showInlineFind = showInlineFind,
                                cb = slidesRibbonCallbacks
                            ),
                            defaultAccent = OfficeTokens.SlideOrange,
                            dockPosition = ribbonDockPosition
                        )
                    }
                }
            }
        }

        // Full-height Slide Stage + Filmstrip with Hybrid WorkSuite Ribbon & WPS Window Switcher
        OverlayThumbRibbonHost(
            modifier = Modifier.weight(1f),
            tabs = pptTabs,
            selectedTabIndex = ribbonTabIndex,
            isMenuOpen = rollupMenuOpen,
            accentColor = OfficeTokens.SlideOrange,
            openTabs = openTabs,
            activeTabId = tab.tabId,
            onGoHome = onGoHome,
            onSelectOpenTab = onSelectOpenTab,
            onCloseOpenTab = onCloseOpenTab,
            onQuickCreateTab = onQuickCreateTab,
            onSelectTab = { idx ->
                val name = pptTabs.getOrNull(idx)?.first ?: "Home"
                if (name == "File") {
                    rollupMenuOpen = false
                    showBackstage = true
                } else {
                    ribbonTabIndex = idx
                    rollupMenuOpen = true
                }
            },
            onDismissMenu = { rollupMenuOpen = false },
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            topChrome = if (ribbonDockPosition == RibbonDockPosition.TOP) renderSlidesDeck else null,
            bottomRibbonOverride = if (ribbonDockPosition == RibbonDockPosition.BOTTOM) renderSlidesDeck else null,
            mainCanvas = {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Interactive Slide Stage
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Hardware-accelerated spring transition between slides for butter-smooth presentation editing
                        AnimatedContent(
                            targetState = activeIdx to currentSlide,
                            contentKey = { it.first },
                            transitionSpec = {
                                val forward = targetState.first >= initialState.first
                                MotionTokens.horizontalTabEnter(forward) togetherWith MotionTokens.horizontalTabExit(forward)
                            },
                            label = "slide_stage_switch",
                            modifier = Modifier.fillMaxWidth().gpuAcceleratedLayer()
                        ) { (slideIdx, slideSnapshot) ->
                            SlideSurfaceCanvas(
                                slide = slideSnapshot,
                                theme = theme,
                                selectedElementId = if (slideIdx == activeIdx) selectedElementId else null,
                                interactive = true,
                                aspectRatio = deck.aspectRatio.ratio,
                                slideNumberDisplay = slideIdx + 1,
                                footerText = deck.footerText,
                                showDateFooter = deck.showDateFooter,
                                showGridGuides = showGridGuides,
                                findCompiled = compiledFind,
                                activeFindElementId = if (activeSlideMatch?.slideIdx == slideIdx) activeSlideMatch.elementId else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(if (slideSnapshot.isHidden) 0.65f else 1f)
                                    .testTag("slides_canvas"),
                                onSelectElement = { clickedId ->
                                    val painter = paintedStyleSource
                                    if (painter != null && clickedId != null && clickedId != painter.id) {
                                        mutateActiveSlide(true) { s ->
                                            s.copy(elements = s.elements.map { el ->
                                                if (el.id == clickedId) el.copy(
                                                    fontFamily = painter.fontFamily,
                                                    fontSizeSp = painter.fontSizeSp,
                                                    bold = painter.bold,
                                                    italic = painter.italic,
                                                    underline = painter.underline,
                                                    strikethrough = painter.strikethrough,
                                                    textColorHex = painter.textColorHex,
                                                    fillColorHex = painter.fillColorHex,
                                                    borderColorHex = painter.borderColorHex,
                                                    shadowEnabled = painter.shadowEnabled,
                                                    opacity = painter.opacity
                                                ) else el
                                            })
                                        }
                                        paintedStyleSource = null
                                        Toast.makeText(context, "Style applied", Toast.LENGTH_SHORT).show()
                                    }
                                    selectedElementId = clickedId
                                },
                                onMoveElement = { eid, nx, ny ->
                                    mutateActiveSlide(true) { s ->
                                        s.copy(elements = s.elements.map { if (it.id == eid) it.copy(x = nx, y = ny) else it })
                                    }
                                }
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        if (selectedElement != null) {
                            // Compact dynamic quick-action bar for selected slide object
                            val primaryAction = when (selectedElement.kind) {
                                SlideElementKind.CHART -> RibbonAction("Data", Icons.Default.BarChart) { showEditChartDialog = true }
                                SlideElementKind.TABLE -> RibbonAction("Table", Icons.Default.TableChart) { showEditTableDialog = true }
                                else -> RibbonAction("Edit", Icons.Default.Edit) { showEditTextDialog = true }
                            }
                            SubmenuActionGrid(
                                defaultAccent = OfficeTokens.SlideOrange,
                                items = listOf(
                                    primaryAction,
                                    RibbonAction("W+", glyph = "W+") { mutateSelectedElement { it.copy(width = (it.width + 0.08f).coerceAtMost(0.96f)) } },
                                    RibbonAction("W-", glyph = "W-") { mutateSelectedElement { it.copy(width = (it.width - 0.08f).coerceAtLeast(0.08f)) } },
                                    RibbonAction("H+", glyph = "H+") { mutateSelectedElement { it.copy(height = (it.height + 0.08f).coerceAtMost(0.92f)) } },
                                    RibbonAction("H-", glyph = "H-") { mutateSelectedElement { it.copy(height = (it.height - 0.08f).coerceAtLeast(0.08f)) } },
                                    RibbonAction(if (selectedElement.locked) "Unlock" else "Lock", if (selectedElement.locked) Icons.Default.LockOpen else Icons.Default.Lock, active = selectedElement.locked) {
                                        mutateSelectedElement { it.copy(locked = !it.locked) }
                                    },
                                    RibbonAction("Dup", Icons.Default.ContentCopy) {
                                        val clone = selectedElement.copy(
                                            id = newUid("el"),
                                            locked = false,
                                            x = (selectedElement.x + 0.05f).coerceAtMost(1f - selectedElement.width),
                                            y = (selectedElement.y + 0.05f).coerceAtMost(1f - selectedElement.height)
                                        )
                                        addElement(clone)
                                    },
                                    RibbonAction("Delete", Icons.Default.DeleteOutline, accent = OfficeTokens.DangerRed) {
                                        mutateActiveSlide(true) { s -> s.copy(elements = s.elements.filterNot { it.id == selectedElement.id }) }
                                        selectedElementId = null
                                    }
                                )
                            )
                        } else {
                            val hintText = if (paintedStyleSource != null) {
                                "Format Painter active • Tap an object to apply style"
                            } else {
                                "Tap any object to edit or drag • ${currentSlide.elements.size} object(s)"
                            }
                            Text(
                                text = hintText,
                                fontSize = 11.sp,
                                color = if (paintedStyleSource != null) OfficeTokens.SlideOrange else colors.onSurfaceVariant
                            )
                        }
                    }

                    // Slide Filmstrip Thumbnail Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceVariant.copy(alpha = 0.6f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            deck.slides.forEachIndexed { idx, s ->
                                val isCurrent = idx == activeIdx
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .alpha(if (s.isHidden) 0.45f else 1f)
                                        .border(
                                            width = if (isCurrent) 2.dp else 1.dp,
                                            color = if (isCurrent) OfficeTokens.SlideOrange else colors.outline.copy(alpha = 0.4f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            onUpdateDeck(false) { it.copy(activeSlideIndex = idx) }
                                            selectedElementId = null
                                        }
                                        .padding(2.dp)
                                ) {
                                    SlideSurfaceCanvas(
                                        slide = s,
                                        theme = theme,
                                        selectedElementId = null,
                                        interactive = false,
                                        aspectRatio = deck.aspectRatio.ratio,
                                        scaleFontFactor = 0.22f,
                                        modifier = Modifier.width(74.dp)
                                    )
                                    Text(
                                        text = if (s.isHidden) "${idx + 1} (H)" else "${idx + 1}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) OfficeTokens.SlideOrange else colors.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        FilledTonalIconButton(
                            onClick = { showSlidesAiDialog = true },
                            modifier = Modifier.testTag("slides_ai_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Slides AI Copilot", tint = OfficeTokens.SlideOrange)
                        }
                        FilledTonalIconButton(
                            onClick = { showLayoutPicker = true },
                            modifier = Modifier.testTag("slides_add_slide_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add New Slide", tint = OfficeTokens.SlideOrange)
                        }
                    }
                }
            },
            rollupMenuContent = {
                when (ribbonTabIndex) {
                    0 -> {
                        // FILE BACKSTAGE: Save, Save Copy, Convert/Save PDF, PPTX, Rename, Info & Close
                        FileBackstageRibbonContent(
                            tab = tab,
                            accentColor = OfficeTokens.SlideOrange,
                            liveStatsSummary = "${deck.slides.size} slide(s) • ${deck.aspectRatio.label} • ${theme.name}",
                            onSave = { onSave(); rollupMenuOpen = false },
                            onSaveCopy = { onSaveCopy(); rollupMenuOpen = false },
                            onExportPdfShare = { rollupMenuOpen = false; onExportFormat("PDF") },
                            onSavePdfToDevice = { rollupMenuOpen = false; onSavePdfToDevice() },
                            onExportNative = { rollupMenuOpen = false; onExportFormat("PPTX") },
                            onOpenExportDialog = { rollupMenuOpen = false; onExportClick() },
                            onRenameClick = { renameDeckDraft = tab.fileEntry.title; rollupMenuOpen = false; showRenameDeckDialog = true },
                            onPropertiesClick = { rollupMenuOpen = false; showDocPropertiesDialog = true },
                            onNewSameType = { rollupMenuOpen = false; onQuickCreateTab(OfficeFileType.SLIDE) },
                            onLocalShare = onOpenLocalShare?.let { cb -> { rollupMenuOpen = false; cb() } },
                            onPrintClick = onPrintClick?.let { cb -> { rollupMenuOpen = false; cb() } },
                            onCloseTab = { rollupMenuOpen = false; onCloseOpenTab(tab.tabId) }
                        )
                    }
                    1 -> {
                        // HOME ROLL-UP SUBMENU: Font, Paragraph, Clipboard, Format Painter & Object Transform
                        val fonts = listOf("Jakarta", "Merriweather", "JetBrains")
                        val hasSel = selectedElement != null
                        SubmenuSectionLabel("Font, Style & Clipboard")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SlideOrange,
                            items = listOf(
                                RibbonAction(
                                    label = selectedElement?.fontFamily?.take(7) ?: "Font",
                                    icon = Icons.Default.FontDownload,
                                    enabled = hasSel,
                                    bubbleTitle = "Slide Font",
                                    bubbleOptions = fonts.map { f ->
                                        BubbleOption(f, selected = selectedElement?.fontFamily == f) {
                                            mutateSelectedElement { it.copy(fontFamily = f) }
                                        }
                                    }
                                ),
                                RibbonAction("Bold", Icons.Default.FormatBold, active = selectedElement?.bold == true, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(bold = !it.bold) }
                                },
                                RibbonAction("Italic", Icons.Default.FormatItalic, active = selectedElement?.italic == true, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(italic = !it.italic) }
                                },
                                RibbonAction("Under", Icons.Default.FormatUnderlined, active = selectedElement?.underline == true, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(underline = !it.underline) }
                                },
                                RibbonAction("Strike", Icons.Default.FormatStrikethrough, active = selectedElement?.strikethrough == true, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(strikethrough = !it.strikethrough) }
                                },
                                RibbonAction("Size+", glyph = "A+", enabled = hasSel) {
                                    mutateSelectedElement { it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(54f)) }
                                },
                                RibbonAction("Size-", glyph = "A-", enabled = hasSel) {
                                    mutateSelectedElement { it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(8f)) }
                                },
                                RibbonAction("Bullets", Icons.AutoMirrored.Filled.FormatListBulleted, enabled = hasSel) {
                                    mutateSelectedElement { el ->
                                        val lines = el.text.lines()
                                        val allBulleted = lines.all { it.trimStart().startsWith("• ") || it.isBlank() }
                                        val updated = if (allBulleted) {
                                            lines.joinToString("\n") { it.removePrefix("• ") }
                                        } else {
                                            lines.joinToString("\n") { if (it.isBlank() || it.startsWith("• ")) it else "• $it" }
                                        }
                                        el.copy(text = updated)
                                    }
                                },
                                RibbonAction("Left", Icons.AutoMirrored.Filled.FormatAlignLeft, active = selectedElement?.align == HorizontalAlign.LEFT, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(align = HorizontalAlign.LEFT) }
                                },
                                RibbonAction("Center", Icons.Default.FormatAlignCenter, active = selectedElement?.align == HorizontalAlign.CENTER, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(align = HorizontalAlign.CENTER) }
                                },
                                RibbonAction("Right", Icons.AutoMirrored.Filled.FormatAlignRight, active = selectedElement?.align == HorizontalAlign.RIGHT, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(align = HorizontalAlign.RIGHT) }
                                },
                                RibbonAction("Colors", Icons.Default.FormatColorFill, enabled = hasSel) {
                                    rollupMenuOpen = false; showColorDialog = true
                                },
                                RibbonAction("Painter", Icons.Default.FormatPaint, active = paintedStyleSource != null, enabled = hasSel) {
                                    paintedStyleSource = if (paintedStyleSource == null) selectedElement else null
                                    if (paintedStyleSource != null) Toast.makeText(context, "Tap another object to paint style", Toast.LENGTH_SHORT).show()
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Copy", Icons.Default.ContentCopy, enabled = hasSel) {
                                    copiedElement = selectedElement
                                    Toast.makeText(context, "Object copied", Toast.LENGTH_SHORT).show()
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Paste", Icons.Default.ContentPaste, enabled = copiedElement != null) {
                                    copiedElement?.let { src ->
                                        addElement(src.copy(id = newUid("el"), locked = false, x = (src.x + 0.04f).coerceAtMost(0.85f), y = (src.y + 0.04f).coerceAtMost(0.85f)))
                                    }
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Shadow", Icons.Default.Layers, active = selectedElement?.shadowEnabled == true, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(shadowEnabled = !it.shadowEnabled) }
                                }
                            )
                        )

                        SubmenuSectionLabel("Transform, Align & Layer Order")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SlideOrange,
                            items = listOf(
                                RibbonAction("Rot -15°", Icons.AutoMirrored.Filled.RotateLeft, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(rotationDeg = (it.rotationDeg - 15f + 360f) % 360f) }
                                },
                                RibbonAction("Rot +15°", Icons.AutoMirrored.Filled.RotateRight, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(rotationDeg = (it.rotationDeg + 15f) % 360f) }
                                },
                                RibbonAction("0° Flat", glyph = "0°", enabled = hasSel) {
                                    mutateSelectedElement { it.copy(rotationDeg = 0f, flipH = false, flipV = false) }
                                },
                                RibbonAction("Flip H", Icons.Default.Flip, active = selectedElement?.flipH == true, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(flipH = !it.flipH) }
                                },
                                RibbonAction("Flip V", Icons.Default.SwapVert, active = selectedElement?.flipV == true, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(flipV = !it.flipV) }
                                },
                                RibbonAction(
                                    label = "${((selectedElement?.opacity ?: 1f) * 100).toInt()}%",
                                    icon = Icons.Default.Opacity,
                                    enabled = hasSel,
                                    bubbleTitle = "Object Opacity",
                                    bubbleOptions = listOf(1.0f to "100% Solid", 0.75f to "75% Translucent", 0.50f to "50% Half", 0.25f to "25% Ghost").map { (op, lbl) ->
                                        BubbleOption(lbl, selected = kotlin.math.abs((selectedElement?.opacity ?: 1f) - op) < 0.08f) {
                                            mutateSelectedElement { it.copy(opacity = op) }
                                        }
                                    }
                                ),
                                RibbonAction("Lock", if (selectedElement?.locked == true) Icons.Default.Lock else Icons.Default.LockOpen, active = selectedElement?.locked == true, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(locked = !it.locked) }
                                },
                                RibbonAction("Front", Icons.Default.FlipToFront, enabled = hasSel) {
                                    selectedElement?.let { el ->
                                        mutateActiveSlide(true) { s -> s.copy(elements = s.elements.filterNot { it.id == el.id } + el) }
                                    }
                                },
                                RibbonAction("Back", Icons.Default.FlipToBack, enabled = hasSel) {
                                    selectedElement?.let { el ->
                                        mutateActiveSlide(true) { s -> s.copy(elements = listOf(el) + s.elements.filterNot { it.id == el.id }) }
                                    }
                                },
                                RibbonAction("Align L", Icons.AutoMirrored.Filled.AlignHorizontalLeft, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(x = 0.04f) }
                                },
                                RibbonAction("Center H", Icons.Default.AlignHorizontalCenter, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(x = (1f - it.width) / 2f) }
                                },
                                RibbonAction("Align R", Icons.AutoMirrored.Filled.AlignHorizontalRight, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(x = (0.96f - it.width).coerceAtLeast(0f)) }
                                },
                                RibbonAction("Align T", Icons.Default.AlignVerticalTop, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(y = 0.05f) }
                                },
                                RibbonAction("Center V", Icons.Default.AlignVerticalCenter, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(y = (1f - it.height) / 2f) }
                                },
                                RibbonAction("Align B", Icons.Default.AlignVerticalBottom, enabled = hasSel) {
                                    mutateSelectedElement { it.copy(y = (0.94f - it.height).coerceAtLeast(0f)) }
                                },
                                RibbonAction("Link", Icons.Default.Link, active = selectedElement?.actionSlideIndex != null, enabled = hasSel) {
                                    rollupMenuOpen = false; showActionLinkDialog = true
                                }
                            )
                        )

                        SubmenuSectionLabel("Slides")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SlideOrange,
                            items = buildList {
                                add(RibbonAction("AI Copilot", Icons.Default.AutoAwesome) { rollupMenuOpen = false; showSlidesAiDialog = true })
                                add(RibbonAction("New Slide", Icons.Default.AddToPhotos) { rollupMenuOpen = false; showLayoutPicker = true })
                                add(RibbonAction("Dup Slide", Icons.Default.ContentCopy) {
                                    onUpdateDeck(true) { d ->
                                        val clone = currentSlide.copy(id = newUid("sld"), elements = currentSlide.elements.map { it.copy(id = newUid("el")) })
                                        val next = d.slides.toMutableList().apply { add(activeIdx + 1, clone) }
                                        d.copy(slides = next, activeSlideIndex = activeIdx + 1)
                                    }
                                    rollupMenuOpen = false
                                })
                                add(RibbonAction("Move ←", glyph = "←") { reorderActiveSlide(-1) })
                                add(RibbonAction("Move →", glyph = "→") { reorderActiveSlide(1) })
                                add(RibbonAction(if (currentSlide.isHidden) "Unhide" else "Hide", if (currentSlide.isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff, active = currentSlide.isHidden) {
                                    mutateActiveSlide(true) { it.copy(isHidden = !it.isHidden) }
                                })
                                if (deck.slides.size > 1) {
                                    add(RibbonAction("Del Slide", Icons.Default.DeleteOutline, accent = OfficeTokens.DangerRed) {
                                        onUpdateDeck(true) { d ->
                                            val next = d.slides.filterIndexed { i, _ -> i != activeIdx }
                                            d.copy(slides = next, activeSlideIndex = (activeIdx - 1).coerceAtLeast(0))
                                        }
                                        rollupMenuOpen = false
                                    })
                                }
                            }
                        )
                    }
                    2 -> {
                        // INSERT ROLL-UP SUBMENU: Text, WordArt, Media, Tables, Charts, SmartArt & Shapes
                        SubmenuSectionLabel("Text, Media, Charts & SmartArt")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SlideOrange,
                            items = listOf(
                                RibbonAction("Text Box", Icons.Default.TextFields) {
                                    addElement(SlideElement(kind = SlideElementKind.TEXT, x = 0.14f, y = 0.36f, width = 0.72f, height = 0.20f, text = "New Text Box", fontSizeSp = 18f, textColorHex = theme.titleHex))
                                    rollupMenuOpen = false
                                },
                                RibbonAction("WordArt", Icons.Default.Title) {
                                    addElement(SlideElement(kind = SlideElementKind.TEXT, isWordArt = true, bold = true, shadowEnabled = true, align = HorizontalAlign.CENTER, x = 0.10f, y = 0.28f, width = 0.80f, height = 0.24f, text = "SHREE IMPACT", fontSizeSp = 28f, textColorHex = theme.titleHex))
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Image", Icons.Default.Image) {
                                    rollupMenuOpen = false
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                RibbonAction("Table", Icons.Default.TableChart) {
                                    addElement(
                                        SlideElement(
                                            kind = SlideElementKind.TABLE,
                                            x = 0.10f, y = 0.28f, width = 0.80f, height = 0.45f,
                                            textColorHex = theme.bodyHex,
                                            tableRows = listOf(listOf("Metric", "Q3", "Q4"), listOf("Users", "42K", "68K"), listOf("Growth", "+24%", "+62%"))
                                        )
                                    )
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Bar Chart", Icons.Default.BarChart) { insertChart(ChartKind.BAR); rollupMenuOpen = false },
                                RibbonAction("Line Cht", Icons.AutoMirrored.Filled.ShowChart) { insertChart(ChartKind.LINE); rollupMenuOpen = false },
                                RibbonAction("Pie Chart", Icons.Default.PieChart) { insertChart(ChartKind.PIE); rollupMenuOpen = false },
                                RibbonAction("Flow Art", Icons.Default.AccountTree) { insertSmartArt("PROCESS"); rollupMenuOpen = false },
                                RibbonAction("KPI Art", Icons.Default.ViewCarousel) { insertSmartArt("KPI"); rollupMenuOpen = false },
                                RibbonAction("Org Art", Icons.Default.Hub) { insertSmartArt("ORG"); rollupMenuOpen = false },
                                RibbonAction("Compare", Icons.AutoMirrored.Filled.CompareArrows) { insertSmartArt("COMPARE"); rollupMenuOpen = false },
                                RibbonAction("Footer", Icons.Default.Subtitles) { rollupMenuOpen = false; showHeaderFooterDialog = true }
                            )
                        )
                        SubmenuSectionLabel("Vector Shapes")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SlideOrange,
                            items = ShapeKind.entries.map { sk ->
                                val glyph = when (sk) {
                                    ShapeKind.RECTANGLE -> "▭"
                                    ShapeKind.ROUNDED_RECT -> "▢"
                                    ShapeKind.OVAL -> "◯"
                                    ShapeKind.TRIANGLE -> "△"
                                    ShapeKind.ARROW -> "➜"
                                    ShapeKind.STAR -> "★"
                                    ShapeKind.DIAMOND -> "◆"
                                    ShapeKind.CALLOUT -> "💬"
                                }
                                RibbonAction(sk.label, glyph = glyph) {
                                    addElement(
                                        SlideElement(
                                            kind = SlideElementKind.SHAPE,
                                            shapeKind = sk,
                                            x = 0.34f, y = 0.30f, width = 0.30f, height = 0.32f,
                                            text = if (sk in listOf(ShapeKind.ROUNDED_RECT, ShapeKind.CALLOUT)) "Label" else "",
                                            fontSizeSp = 13f,
                                            bold = true,
                                            fillColorHex = theme.accentHex,
                                            textColorHex = "#FFFFFF",
                                            align = HorizontalAlign.CENTER
                                        )
                                    )
                                    rollupMenuOpen = false
                                }
                            }
                        )
                    }
                    3 -> {
                        // DESIGN ROLL-UP SUBMENU: Themes, Gradient/Solid Bg, Aspect Ratio (16:9 / 4:3), Guides & Footer
                        SubmenuSectionLabel("Deck Design Themes")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SlideOrange,
                            items = SlideThemes.ALL.map { preset ->
                                RibbonAction(
                                    label = preset.name.substringBefore(" "),
                                    colorDot = OfficeTokens.parseHexColor(preset.accentHex, OfficeTokens.SlideOrange),
                                    active = deck.themeId == preset.id
                                ) {
                                    onUpdateDeck(true) { it.copy(themeId = preset.id) }
                                }
                            }
                        )
                        SubmenuSectionLabel("Slide Size, Background & Layout")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SlideOrange,
                            items = listOf(
                                RibbonAction("Bg/Grad", Icons.Default.Gradient) { rollupMenuOpen = false; showSlideBgDialog = true },
                                RibbonAction(
                                    label = deck.aspectRatio.label,
                                    icon = Icons.Default.Crop169,
                                    bubbleTitle = "Slide Size",
                                    bubbleLayout = BubbleLayoutMode.ICON_STRIP,
                                    bubbleOptions = SlideAspectRatio.entries.map { ar ->
                                        BubbleOption(
                                            ar.label,
                                            icon = if (ar == SlideAspectRatio.WIDE_16_9) Icons.Default.Crop169 else Icons.Default.CropDin,
                                            selected = deck.aspectRatio == ar
                                        ) {
                                            onUpdateDeck(true) { it.copy(aspectRatio = ar) }
                                        }
                                    }
                                ),
                                RibbonAction("Guides", Icons.Default.GridOn, active = showGridGuides) { showGridGuides = !showGridGuides },
                                RibbonAction("Slide #", Icons.Default.Numbers, active = currentSlide.showSlideNumber) {
                                    mutateActiveSlide(true) { it.copy(showSlideNumber = !it.showSlideNumber) }
                                },
                                RibbonAction("Footer", Icons.Default.Subtitles, active = deck.footerText.isNotBlank() || deck.showDateFooter) {
                                    rollupMenuOpen = false; showHeaderFooterDialog = true
                                }
                            )
                        )
                    }
                    else -> {
                        // SHOW & TRANSITIONS ROLL-UP SUBMENU: Clean Slideshow, Sorter, Notes, Live Find & Slide Transition Bubble
                        SubmenuSectionLabel("Slideshow, Review & Transitions")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.SlideOrange,
                            items = listOf(
                                RibbonAction("From Start", Icons.Default.PlayCircle) {
                                    rollupMenuOpen = false; presentStartIdx = 0; presentAutoPlay = false; isPresenting = true
                                },
                                RibbonAction("Current", Icons.Default.PlayArrow) {
                                    rollupMenuOpen = false; presentStartIdx = activeIdx; presentAutoPlay = false; isPresenting = true
                                },
                                RibbonAction("Auto 5s", Icons.Default.SlowMotionVideo) {
                                    rollupMenuOpen = false; presentStartIdx = activeIdx; presentAutoPlay = true; isPresenting = true
                                },
                                RibbonAction("Sorter", Icons.Default.GridView) { rollupMenuOpen = false; showSlideSorter = true },
                                RibbonAction("Notes", Icons.AutoMirrored.Filled.SpeakerNotes, active = currentSlide.speakerNotes.isNotBlank()) {
                                    rollupMenuOpen = false; showNotesDialog = true
                                },
                                RibbonAction("Find/Rep", Icons.Default.FindReplace, active = showInlineFind) {
                                    rollupMenuOpen = false; showInlineFind = true
                                },
                                RibbonAction(
                                    label = currentSlide.transition.label,
                                    icon = Icons.Default.AutoAwesomeMotion,
                                    bubbleTitle = "Transition",
                                    bubbleLayout = BubbleLayoutMode.ICON_GRID,
                                    bubbleOptions = SlideTransition.entries.map { tr ->
                                        BubbleOption(tr.label, icon = Icons.Default.AutoAwesomeMotion, selected = currentSlide.transition == tr) {
                                            mutateActiveSlide(true) { it.copy(transition = tr) }
                                        }
                                    }
                                ),
                                RibbonAction("Apply All", Icons.Default.DoneAll) {
                                    val chosen = currentSlide.transition
                                    onUpdateDeck(true) { d -> d.copy(slides = d.slides.map { it.copy(transition = chosen) }) }
                                    rollupMenuOpen = false
                                },
                                RibbonAction(if (currentSlide.isHidden) "Unhide" else "Hide", if (currentSlide.isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff, active = currentSlide.isHidden) {
                                    mutateActiveSlide(true) { it.copy(isHidden = !it.isHidden) }
                                }
                            )
                        )
                    }
                }
            }
        )
    }

    // Exact WorkSuite full-screen File Backstage overlay
    OfficeBackstageOverlay(
        visible = showBackstage,
        tab = tab,
        liveStatsSummary = "${deck.slides.size} slide(s) • ${deck.aspectRatio.label} • ${theme.name}",
        nativeExtLabel = "PPTX",
        onBack = { showBackstage = false },
        onGoHome = { showBackstage = false; onGoHome() },
        onSave = { onSave(); showBackstage = false },
        onSaveCopy = { onSaveCopy(); showBackstage = false },
        onExportPdfShare = { showBackstage = false; onExportFormat("PDF") },
        onSavePdfToDevice = { showBackstage = false; onSavePdfToDevice() },
        onExportNative = { showBackstage = false; onExportFormat("PPTX") },
        onOpenExportDialog = { showBackstage = false; onExportClick() },
        onRenameClick = { renameDeckDraft = tab.fileEntry.title; showBackstage = false; showRenameDeckDialog = true },
        onPropertiesClick = { showBackstage = false; showDocPropertiesDialog = true },
        onNewSameType = { showBackstage = false; onQuickCreateTab(OfficeFileType.SLIDE) },
        onCreateFromTemplate = onCreateFromTemplate?.let { cb -> { tpl -> showBackstage = false; cb(tpl) } },
        onLocalShare = onOpenLocalShare?.let { cb -> { showBackstage = false; cb() } },
        onPrintClick = onPrintClick?.let { cb -> { showBackstage = false; cb() } },
        onCloseTab = { showBackstage = false; onCloseOpenTab(tab.tabId) }
    )
    }

    // Presentation Properties & Rename Dialogs (opened from File Backstage)
    if (showDocPropertiesDialog) {
        DocumentPropertiesDialog(
            tab = tab,
            liveStatsSummary = "${deck.slides.size} slide(s) • ${deck.slides.sumOf { it.elements.size }} object(s) • ${deck.aspectRatio.label}",
            onDismiss = { showDocPropertiesDialog = false }
        )
    }
    if (showRenameDeckDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDeckDialog = false },
            title = { Text("Rename Presentation") },
            text = {
                OutlinedTextField(
                    value = renameDeckDraft,
                    onValueChange = { renameDeckDraft = it },
                    singleLine = true,
                    label = { Text("Presentation name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameDeckDraft.isNotBlank()) onRenameTab(renameDeckDraft)
                    showRenameDeckDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRenameDeckDialog = false }) { Text("Cancel") } }
        )
    }

    // Edit Selected Element Text Dialog
    if (showEditTextDialog && selectedElement != null) {
        var textDraft by remember(selectedElement.id) { mutableStateOf(selectedElement.text) }
        AlertDialog(
            onDismissRequest = { showEditTextDialog = false },
            title = { Text("Edit Element Text") },
            text = {
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { textDraft = it },
                    label = { Text("Content") },
                    minLines = 3,
                    maxLines = 6
                )
            },
            confirmButton = {
                Button(onClick = {
                    mutateSelectedElement(true) { it.copy(text = textDraft) }
                    showEditTextDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditTextDialog = false }) { Text("Cancel") } }
        )
    }

    // Edit Chart Data & Type (Bar / Line / Pie) Dialog
    if (showEditChartDialog && selectedElement != null && selectedElement.kind == SlideElementKind.CHART) {
        var titleDraft by remember(selectedElement.id) { mutableStateOf(selectedElement.text) }
        var kindDraft by remember(selectedElement.id) { mutableStateOf(selectedElement.chartKind) }
        var labelsDraft by remember(selectedElement.id) { mutableStateOf(selectedElement.chartLabels.joinToString(", ")) }
        var valuesDraft by remember(selectedElement.id) { mutableStateOf(selectedElement.chartValues.joinToString(", ")) }
        AlertDialog(
            onDismissRequest = { showEditChartDialog = false },
            title = { Text("Edit Slide Chart") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubmenuGrid {
                        ChartKind.entries.forEach { ck ->
                            SubmenuTile(ck.label, accent = OfficeTokens.SlideOrange, active = kindDraft == ck) { kindDraft = ck }
                        }
                    }
                    OutlinedTextField(value = titleDraft, onValueChange = { titleDraft = it }, label = { Text("Chart title") }, singleLine = true)
                    OutlinedTextField(value = labelsDraft, onValueChange = { labelsDraft = it }, label = { Text("Labels (comma separated)") }, singleLine = true)
                    OutlinedTextField(value = valuesDraft, onValueChange = { valuesDraft = it }, label = { Text("Values (comma separated numbers)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val lbs = labelsDraft.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Q1", "Q2", "Q3", "Q4") }
                    val vals = valuesDraft.split(",").mapNotNull { it.trim().toDoubleOrNull() }.ifEmpty { listOf(25.0, 50.0, 75.0, 90.0) }
                    mutateSelectedElement(true) { it.copy(text = titleDraft, chartKind = kindDraft, chartLabels = lbs, chartValues = vals) }
                    showEditChartDialog = false
                }) { Text("Update Chart") }
            },
            dismissButton = { TextButton(onClick = { showEditChartDialog = false }) { Text("Cancel") } }
        )
    }

    // Edit Table Cells & Structure Dialog
    if (showEditTableDialog && selectedElement != null && selectedElement.kind == SlideElementKind.TABLE) {
        SlideTableEditorDialog(
            initialRows = selectedElement.tableRows,
            onDismiss = { showEditTableDialog = false },
            onSave = { updatedGrid ->
                mutateSelectedElement(true) { it.copy(tableRows = updatedGrid) }
            }
        )
    }

    // Selected Element Colors Dialog
    if (showColorDialog && selectedElement != null) {
        var txtHex by remember(selectedElement.id) { mutableStateOf(selectedElement.textColorHex) }
        var fillHex by remember(selectedElement.id) { mutableStateOf(selectedElement.fillColorHex) }
        AlertDialog(
            onDismissRequest = { showColorDialog = false },
            title = { Text("Element Colors") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Text Color", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    ColorSwatchRow(selectedHex = txtHex, onSelectHex = { txtHex = it })
                    Text("Fill Color", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    ColorSwatchRow(selectedHex = fillHex, onSelectHex = { fillHex = it })
                }
            },
            confirmButton = {
                Button(onClick = {
                    mutateSelectedElement(true) { it.copy(textColorHex = txtHex, fillColorHex = fillHex) }
                    showColorDialog = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showColorDialog = false }) { Text("Cancel") } }
        )
    }

    // Solid / 2-Stop Gradient Slide Background Dialog
    if (showSlideBgDialog) {
        SlideBackgroundDialog(
            currentStartHex = currentSlide.backgroundHex,
            currentEndHex = currentSlide.backgroundEndHex,
            onDismiss = { showSlideBgDialog = false },
            onApplyThisSlide = { sHex, eHex ->
                mutateActiveSlide(true) { it.copy(backgroundHex = sHex, backgroundEndHex = eHex) }
            },
            onApplyAllSlides = { sHex, eHex ->
                onUpdateDeck(true) { d -> d.copy(slides = d.slides.map { it.copy(backgroundHex = sHex, backgroundEndHex = eHex) }) }
            }
        )
    }

    // Header / Footer & Slide Numbers Dialog
    if (showHeaderFooterDialog) {
        SlideHeaderFooterDialog(
            footerText = deck.footerText,
            showDate = deck.showDateFooter,
            showSlideNumbers = currentSlide.showSlideNumber,
            onDismiss = { showHeaderFooterDialog = false },
            onSave = { footer, showDate, showNums ->
                onUpdateDeck(true) { d ->
                    d.copy(
                        footerText = footer,
                        showDateFooter = showDate,
                        slides = d.slides.map { it.copy(showSlideNumber = showNums) }
                    )
                }
            }
        )
    }

    // Deck-Wide Find & Replace Dialog
    if (showFindReplaceDialog) {
        SlideFindReplaceDialog(
            deck = deck,
            onDismiss = { showFindReplaceDialog = false },
            onReplaceAll = { find, rep ->
                val regex = Regex(Regex.escape(find), RegexOption.IGNORE_CASE)
                onUpdateDeck(true) { d ->
                    d.copy(slides = d.slides.map { slide ->
                        slide.copy(elements = slide.elements.map { el ->
                            if (el.text.contains(find, ignoreCase = true)) el.copy(text = regex.replace(el.text, rep)) else el
                        })
                    })
                }
                Toast.makeText(context, "Replaced across presentation", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Object Action Hyperlink Dialog
    if (showActionLinkDialog && selectedElement != null) {
        SlideActionLinkDialog(
            slideCount = deck.slides.size,
            currentTargetIndex = selectedElement.actionSlideIndex,
            onDismiss = { showActionLinkDialog = false },
            onSelectTarget = { targetIdx ->
                mutateSelectedElement(true) { it.copy(actionSlideIndex = targetIdx) }
            }
        )
    }

    // Slide Sorter Overview Grid Dialog
    if (showSlideSorter) {
        AlertDialog(
            onDismissRequest = { showSlideSorter = false },
            title = { Text("Slide Sorter (${deck.slides.size} Slides)") },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.heightIn(max = 360.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(deck.slides, key = { _, s -> s.id }) { idx, s ->
                        val isCur = idx == activeIdx
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .alpha(if (s.isHidden) 0.5f else 1f)
                                .border(if (isCur) 2.dp else 1.dp, if (isCur) OfficeTokens.SlideOrange else colors.outline.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .clickable {
                                    onUpdateDeck(false) { it.copy(activeSlideIndex = idx) }
                                    selectedElementId = null
                                    showSlideSorter = false
                                }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SlideSurfaceCanvas(
                                slide = s,
                                theme = theme,
                                selectedElementId = null,
                                interactive = false,
                                aspectRatio = deck.aspectRatio.ratio,
                                scaleFontFactor = 0.28f,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Slide ${idx + 1} • ${if (s.isHidden) "Hidden" else s.transition.label}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCur) OfficeTokens.SlideOrange else colors.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSlideSorter = false }) { Text("Done") } }
        )
    }

    // Speaker Notes Editor Dialog
    if (showNotesDialog) {
        var notesDraft by remember(currentSlide.id) { mutableStateOf(currentSlide.speakerNotes) }
        AlertDialog(
            onDismissRequest = { showNotesDialog = false },
            title = { Text("Speaker Notes • Slide ${activeIdx + 1}") },
            text = {
                OutlinedTextField(
                    value = notesDraft,
                    onValueChange = { notesDraft = it },
                    placeholder = { Text("Write talking points for this slide...") },
                    minLines = 4
                )
            },
            confirmButton = {
                Button(onClick = {
                    mutateActiveSlide(true) { it.copy(speakerNotes = notesDraft) }
                    showNotesDialog = false
                }) { Text("Save Notes") }
            },
            dismissButton = { TextButton(onClick = { showNotesDialog = false }) { Text("Cancel") } }
        )
    }

    // New Slide Layout Picker Dialog
    if (showLayoutPicker) {
        AlertDialog(
            onDismissRequest = { showLayoutPicker = false },
            title = { Text("Add New Slide Layout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SlideLayout.entries.forEach { layout ->
                        ElevatedCard(
                            onClick = {
                                val created = OfficeTemplates.createSlideFromLayout(layout, theme)
                                onUpdateDeck(true) { d ->
                                    val next = d.slides.toMutableList().apply { add(activeIdx + 1, created) }
                                    d.copy(slides = next, activeSlideIndex = activeIdx + 1)
                                }
                                selectedElementId = null
                                showLayoutPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(layout.label, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLayoutPicker = false }) { Text("Cancel") } }
        )
    }

    if (showSlidesAiDialog) {
        SlidesAiCopilotDialog(
            deck = deck,
            activeSlideIndex = activeIdx,
            onInsertSlide = { createdSlide ->
                onUpdateDeck(true) { d ->
                    val next = d.slides.toMutableList().apply { add(activeIdx + 1, createdSlide) }
                    d.copy(slides = next, activeSlideIndex = activeIdx + 1)
                }
                selectedElementId = null
            },
            onSaveSpeakerNotes = { notes ->
                mutateActiveSlide(true) { it.copy(speakerNotes = notes) }
                Toast.makeText(context, "Speaker notes updated", Toast.LENGTH_SHORT).show()
            },
            onAddTextToSlide = { txt ->
                addElement(
                    SlideElement(
                        kind = SlideElementKind.TEXT,
                        x = 0.08f,
                        y = 0.28f,
                        width = 0.84f,
                        height = 0.48f,
                        text = txt,
                        fontSizeSp = 14f,
                        textColorHex = theme.bodyHex
                    )
                )
            },
            onOpenSettings = { showAiSettingsDialog = true },
            onDismiss = { showSlidesAiDialog = false }
        )
    }

    if (showAiSettingsDialog) {
        AiEngineSettingsDialog(onDismiss = { showAiSettingsDialog = false })
    }
}
