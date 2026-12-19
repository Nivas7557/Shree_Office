package shree.office.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.data.OfficeTemplates
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.OfficeTokens

// Desktop MS PowerPoint presentation designer featuring 16:9 drag canvas, Copy/Paste/Duplicate Objects,
// Rotation & Opacity, Object Alignment & Z-Order, SmartArt Diagrams, Editable Table & Chart Data,
// 8 Themes + Custom Slide Backgrounds, Grid Guides, Transitions + Speed + Element Animations,
// Slide Sorter Overview, Speaker Notes & Full-Screen Presenter Mode with Laser/Pen/Timer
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
    onExportClick: () -> Unit
) {
    val context = LocalContext.current
    val deck = tab.slideDeck ?: OfficeTemplates.createSlideDeck("ppt_blank")
    val activeIdx = deck.activeSlideIndex.coerceIn(0, (deck.slides.size - 1).coerceAtLeast(0))
    val currentSlide = deck.slides.getOrElse(activeIdx) { SlidePage() }
    val theme = SlideThemes.byId(deck.themeId)

    var selectedElementId by remember(tab.tabId, activeIdx) { mutableStateOf<String?>(null) }
    var copiedElement by remember { mutableStateOf<SlideElement?>(null) }
    var ribbonTabIndex by remember { mutableIntStateOf(0) }
    var rollupMenuOpen by remember { mutableStateOf(false) }
    var showGridGuides by remember { mutableStateOf(false) }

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

    // Authentic MS PowerPoint Desktop Ribbon Titles
    val pptTabs = remember {
        listOf(
            "Home" to Icons.Default.FormatShapes,
            "Insert" to Icons.Default.AddBox,
            "Design" to Icons.Default.Palette,
            "Transit." to Icons.Default.AutoAwesomeMotion,
            "Show" to Icons.Default.Slideshow
        )
    }

    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        // Editor Header with Slideshow Play button
        EditorTopActionBar(
            title = tab.fileEntry.title,
            subtitle = "Slide ${activeIdx + 1}/${deck.slides.size} • ${theme.name} • ${currentSlide.transition.label}",
            accentColor = OfficeTokens.SlideOrange,
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            onSave = onSave,
            onExport = onExportClick,
            extraActionIcon = Icons.Default.PlayArrow,
            extraActionDesc = "Play Slideshow",
            onExtraAction = { presentStartIdx = activeIdx; presentAutoPlay = false; isPresenting = true }
        )

        // Full-height 16:9 Slide Stage + Filmstrip with WPS Window Switcher & MS PowerPoint Glossy Roll-Up Ribbons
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
            onSelectTab = { idx -> ribbonTabIndex = idx; rollupMenuOpen = true },
            onDismissMenu = { rollupMenuOpen = false },
            mainCanvas = {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Interactive 16:9 Slide Stage
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SlideSurfaceCanvas(
                            slide = currentSlide,
                            theme = theme,
                            selectedElementId = selectedElementId,
                            interactive = true,
                            slideNumberDisplay = activeIdx + 1,
                            showGridGuides = showGridGuides,
                            modifier = Modifier.fillMaxWidth().testTag("slides_canvas"),
                            onSelectElement = { selectedElementId = it },
                            onMoveElement = { eid, nx, ny ->
                                mutateActiveSlide(true) { s ->
                                    s.copy(elements = s.elements.map { if (it.id == eid) it.copy(x = nx, y = ny) else it })
                                }
                            }
                        )

                        Spacer(Modifier.height(10.dp))

                        if (selectedElement != null) {
                            SubmenuGrid {
                                if (selectedElement.kind == SlideElementKind.CHART) {
                                    SubmenuTile("Edit Data", Icons.Default.BarChart, OfficeTokens.SlideOrange) { showEditChartDialog = true }
                                } else {
                                    SubmenuTile("Edit Text", Icons.Default.Edit, OfficeTokens.SlideOrange) { showEditTextDialog = true }
                                }
                                SubmenuTile("W+", accent = OfficeTokens.SlideOrange) {
                                    mutateSelectedElement { it.copy(width = (it.width + 0.08f).coerceAtMost(0.96f)) }
                                }
                                SubmenuTile("W-", accent = OfficeTokens.SlideOrange) {
                                    mutateSelectedElement { it.copy(width = (it.width - 0.08f).coerceAtLeast(0.10f)) }
                                }
                                SubmenuTile("H+", accent = OfficeTokens.SlideOrange) {
                                    mutateSelectedElement { it.copy(height = (it.height + 0.08f).coerceAtMost(0.92f)) }
                                }
                                SubmenuTile("H-", accent = OfficeTokens.SlideOrange) {
                                    mutateSelectedElement { it.copy(height = (it.height - 0.08f).coerceAtLeast(0.08f)) }
                                }
                                SubmenuTile("Dup", Icons.Default.ContentCopy, OfficeTokens.SlideOrange) {
                                    val clone = selectedElement.copy(
                                        id = newUid("el"),
                                        x = (selectedElement.x + 0.05f).coerceAtMost(1f - selectedElement.width),
                                        y = (selectedElement.y + 0.05f).coerceAtMost(1f - selectedElement.height)
                                    )
                                    addElement(clone)
                                }
                                SubmenuTile("Delete", Icons.Default.DeleteOutline, OfficeTokens.DangerRed) {
                                    mutateActiveSlide(true) { s -> s.copy(elements = s.elements.filterNot { it.id == selectedElement.id }) }
                                    selectedElementId = null
                                }
                            }
                        } else {
                            Text(
                                text = "Tap any object to edit or drag to position • ${currentSlide.elements.size} object(s)",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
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
                                        scaleFontFactor = 0.22f,
                                        modifier = Modifier.width(76.dp)
                                    )
                                    Text(
                                        text = "${idx + 1}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) OfficeTokens.SlideOrange else colors.onSurfaceVariant
                                    )
                                }
                            }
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
                        // HOME ROLL-UP SUBMENU: Clipboard, Font, Transform, Arrange & Slides
                        SubmenuSectionLabel("Font, Clipboard & Transform")
                        SubmenuGrid {
                            val fonts = listOf("Jakarta", "Merriweather", "JetBrains")
                            SubmenuTile(selectedElement?.fontFamily ?: "Jakarta", Icons.Default.FontDownload, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { el ->
                                    val next = fonts[(fonts.indexOf(el.fontFamily) + 1) % fonts.size]
                                    el.copy(fontFamily = next)
                                }
                            }
                            RibbonToggleBtn(Icons.Default.FormatBold, "Bold", selectedElement?.bold == true, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(bold = !it.bold) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatItalic, "Italic", selectedElement?.italic == true, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(italic = !it.italic) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatUnderlined, "Underline", selectedElement?.underline == true, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(underline = !it.underline) }
                            }
                            SubmenuTile("A+", accent = OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(48f)) }
                            }
                            SubmenuTile("A-", accent = OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(8f)) }
                            }
                            RibbonToggleBtn(Icons.AutoMirrored.Filled.FormatAlignLeft, "Left", selectedElement?.align == HorizontalAlign.LEFT, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(align = HorizontalAlign.LEFT) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatAlignCenter, "Center", selectedElement?.align == HorizontalAlign.CENTER, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(align = HorizontalAlign.CENTER) }
                            }
                            RibbonToggleBtn(Icons.AutoMirrored.Filled.FormatAlignRight, "Right", selectedElement?.align == HorizontalAlign.RIGHT, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(align = HorizontalAlign.RIGHT) }
                            }
                            SubmenuTile("Colors", Icons.Default.FormatColorFill, OfficeTokens.SlideOrange) {
                                if (selectedElement != null) { rollupMenuOpen = false; showColorDialog = true }
                            }
                            SubmenuTile("Copy Obj", Icons.Default.ContentCopy, OfficeTokens.SlideOrange) {
                                if (selectedElement != null) {
                                    copiedElement = selectedElement
                                    Toast.makeText(context, "Object copied", Toast.LENGTH_SHORT).show()
                                }
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Paste Obj", Icons.Default.ContentPaste, OfficeTokens.SlideOrange) {
                                copiedElement?.let { src ->
                                    addElement(src.copy(id = newUid("el"), x = (src.x + 0.04f).coerceAtMost(0.85f), y = (src.y + 0.04f).coerceAtMost(0.85f)))
                                }
                                rollupMenuOpen = false
                            }
                        }

                        SubmenuSectionLabel("Arrange, Rotate & Align Object")
                        SubmenuGrid {
                            SubmenuTile("Rot +15°", Icons.Default.RotateRight, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(rotationDeg = (it.rotationDeg + 15f) % 360f) }
                            }
                            SubmenuTile("0° Reset", accent = OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(rotationDeg = 0f) }
                            }
                            SubmenuTile("Opacity ${((selectedElement?.opacity ?: 1f) * 100).toInt()}%", Icons.Default.Opacity, OfficeTokens.SlideOrange) {
                                mutateSelectedElement {
                                    val nextOp = when {
                                        it.opacity > 0.9f -> 0.75f
                                        it.opacity > 0.6f -> 0.45f
                                        else -> 1f
                                    }
                                    it.copy(opacity = nextOp)
                                }
                            }
                            SubmenuTile("Center H", Icons.Default.AlignHorizontalCenter, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(x = (1f - it.width) / 2f) }
                            }
                            SubmenuTile("Center V", Icons.Default.AlignVerticalCenter, OfficeTokens.SlideOrange) {
                                mutateSelectedElement { it.copy(y = (1f - it.height) / 2f) }
                            }
                            SubmenuTile("Bring Front", Icons.Default.FlipToFront, OfficeTokens.SlideOrange) {
                                if (selectedElement != null) {
                                    mutateActiveSlide(true) { s -> s.copy(elements = s.elements.filterNot { it.id == selectedElement.id } + selectedElement) }
                                }
                            }
                            SubmenuTile("Send Back", Icons.Default.FlipToBack, OfficeTokens.SlideOrange) {
                                if (selectedElement != null) {
                                    mutateActiveSlide(true) { s -> s.copy(elements = listOf(selectedElement) + s.elements.filterNot { it.id == selectedElement.id }) }
                                }
                            }
                        }

                        SubmenuSectionLabel("Slide Actions & Order")
                        SubmenuGrid {
                            SubmenuTile("+ New Slide", Icons.Default.AddToPhotos, OfficeTokens.SlideOrange) { rollupMenuOpen = false; showLayoutPicker = true }
                            SubmenuTile("Dup Slide", Icons.Default.ContentCopy, OfficeTokens.SlideOrange) {
                                onUpdateDeck(true) { d ->
                                    val clone = currentSlide.copy(id = newUid("sld"), elements = currentSlide.elements.map { it.copy(id = newUid("el")) })
                                    val next = d.slides.toMutableList().apply { add(activeIdx + 1, clone) }
                                    d.copy(slides = next, activeSlideIndex = activeIdx + 1)
                                }
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Move ←", accent = OfficeTokens.SlideOrange) { reorderActiveSlide(-1) }
                            SubmenuTile("Move →", accent = OfficeTokens.SlideOrange) { reorderActiveSlide(1) }
                            if (deck.slides.size > 1) {
                                SubmenuTile("Delete Slide", Icons.Default.DeleteOutline, OfficeTokens.DangerRed) {
                                    onUpdateDeck(true) { d ->
                                        val next = d.slides.filterIndexed { i, _ -> i != activeIdx }
                                        d.copy(slides = next, activeSlideIndex = (activeIdx - 1).coerceAtLeast(0))
                                    }
                                    rollupMenuOpen = false
                                }
                            }
                        }
                    }
                    1 -> {
                        // INSERT ROLL-UP SUBMENU: Objects, SmartArt, Shapes
                        SubmenuSectionLabel("Objects, SmartArt & Media")
                        SubmenuGrid {
                            SubmenuTile("Text Box", Icons.Default.TextFields, OfficeTokens.SlideOrange) {
                                addElement(SlideElement(kind = SlideElementKind.TEXT, x = 0.14f, y = 0.36f, width = 0.72f, height = 0.20f, text = "New Text Box", fontSizeSp = 18f, textColorHex = theme.titleHex))
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Image", Icons.Default.Image, OfficeTokens.SlideOrange) {
                                rollupMenuOpen = false
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            SubmenuTile("Table", Icons.Default.TableChart, OfficeTokens.SlideOrange) {
                                addElement(
                                    SlideElement(
                                        kind = SlideElementKind.TABLE,
                                        x = 0.10f, y = 0.28f, width = 0.80f, height = 0.45f,
                                        textColorHex = theme.bodyHex,
                                        tableRows = listOf(listOf("Metric", "Q3", "Q4"), listOf("Users", "42K", "68K"), listOf("Growth", "+24%", "+62%"))
                                    )
                                )
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Bar Chart", Icons.Default.BarChart, OfficeTokens.SlideOrange) {
                                addElement(
                                    SlideElement(
                                        kind = SlideElementKind.CHART,
                                        x = 0.12f, y = 0.25f, width = 0.76f, height = 0.56f,
                                        text = "Quarterly Trend",
                                        chartLabels = listOf("Q1", "Q2", "Q3", "Q4"),
                                        chartValues = listOf(22.0, 48.0, 64.0, 92.0),
                                        fillColorHex = theme.surfaceHex,
                                        textColorHex = theme.titleHex
                                    )
                                )
                                rollupMenuOpen = false
                            }
                            SubmenuTile("SmartArt: Flow", Icons.Default.AccountTree, OfficeTokens.SlideOrange) {
                                insertSmartArt("PROCESS"); rollupMenuOpen = false
                            }
                            SubmenuTile("SmartArt: KPIs", Icons.Default.ViewCarousel, OfficeTokens.SlideOrange) {
                                insertSmartArt("KPI"); rollupMenuOpen = false
                            }
                        }
                        SubmenuSectionLabel("Vector Shapes")
                        SubmenuGrid {
                            ShapeKind.entries.forEach { sk ->
                                SubmenuTile(sk.label, accent = OfficeTokens.SlideOrange) {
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
                        }
                    }
                    2 -> {
                        // DESIGN ROLL-UP SUBMENU: Themes, Custom Slide Background, Grid Guides, Slide Numbers
                        SubmenuSectionLabel("Deck Design Themes")
                        SubmenuGrid {
                            SlideThemes.ALL.forEach { preset ->
                                SubmenuTile(
                                    label = preset.name,
                                    accent = OfficeTokens.SlideOrange,
                                    active = deck.themeId == preset.id,
                                    colorDot = OfficeTokens.parseHexColor(preset.accentHex, OfficeTokens.SlideOrange)
                                ) {
                                    onUpdateDeck(true) { it.copy(themeId = preset.id) }
                                }
                            }
                        }
                        SubmenuSectionLabel("Slide Background & Guides")
                        SubmenuGrid {
                            SubmenuTile("Custom Bg", Icons.Default.FormatColorFill, OfficeTokens.SlideOrange) {
                                rollupMenuOpen = false; showSlideBgDialog = true
                            }
                            SubmenuTile("Grid Guides", Icons.Default.GridOn, OfficeTokens.SlideOrange, active = showGridGuides) {
                                showGridGuides = !showGridGuides
                            }
                            SubmenuTile("Slide #", Icons.Default.Numbers, OfficeTokens.SlideOrange, active = currentSlide.showSlideNumber) {
                                mutateActiveSlide(true) { it.copy(showSlideNumber = !it.showSlideNumber) }
                            }
                        }
                    }
                    3 -> {
                        // TRANSITIONS & ANIMATIONS ROLL-UP SUBMENU
                        SubmenuSectionLabel("Slide Transitions & Speed")
                        SubmenuGrid {
                            SlideTransition.entries.forEach { tr ->
                                SubmenuTile(
                                    label = tr.label,
                                    accent = OfficeTokens.SlideOrange,
                                    active = currentSlide.transition == tr
                                ) {
                                    mutateActiveSlide(true) { it.copy(transition = tr) }
                                }
                            }
                            val speedLabel = when {
                                currentSlide.transitionDurationMs <= 260 -> "Speed: Fast"
                                currentSlide.transitionDurationMs >= 700 -> "Speed: Slow"
                                else -> "Speed: Normal"
                            }
                            SubmenuTile(speedLabel, Icons.Default.Speed, OfficeTokens.SlideOrange) {
                                val nextMs = when {
                                    currentSlide.transitionDurationMs <= 260 -> 450
                                    currentSlide.transitionDurationMs >= 700 -> 220
                                    else -> 750
                                }
                                mutateActiveSlide(true) { it.copy(transitionDurationMs = nextMs) }
                            }
                            SubmenuTile("Apply to All", Icons.Default.DoneAll, OfficeTokens.SlideOrange) {
                                val chosen = currentSlide.transition
                                val dur = currentSlide.transitionDurationMs
                                onUpdateDeck(true) { d -> d.copy(slides = d.slides.map { it.copy(transition = chosen, transitionDurationMs = dur) }) }
                                rollupMenuOpen = false
                            }
                        }

                        SubmenuSectionLabel("Object Entrance Animation")
                        SubmenuGrid {
                            ElementAnimation.entries.forEach { anim ->
                                SubmenuTile(
                                    label = anim.label,
                                    accent = OfficeTokens.SlideOrange,
                                    active = selectedElement?.animation == anim
                                ) {
                                    if (selectedElement != null) {
                                        mutateSelectedElement { it.copy(animation = anim) }
                                    } else {
                                        Toast.makeText(context, "Select a slide object first", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        // SLIDE SHOW ROLL-UP SUBMENU: Presenter Modes, Auto-Play, Slide Sorter, Speaker Notes
                        SubmenuSectionLabel("Slideshow, Sorter & Notes")
                        SubmenuGrid {
                            SubmenuTile("From Beginning", Icons.Default.PlayCircle, OfficeTokens.SlideOrange) {
                                rollupMenuOpen = false; presentStartIdx = 0; presentAutoPlay = false; isPresenting = true
                            }
                            SubmenuTile("From Current", Icons.Default.PlayArrow, OfficeTokens.SlideOrange) {
                                rollupMenuOpen = false; presentStartIdx = activeIdx; presentAutoPlay = false; isPresenting = true
                            }
                            SubmenuTile("Auto-Play (5s)", Icons.Default.SlowMotionVideo, OfficeTokens.SlideOrange) {
                                rollupMenuOpen = false; presentStartIdx = activeIdx; presentAutoPlay = true; isPresenting = true
                            }
                            SubmenuTile("Slide Sorter", Icons.Default.GridView, OfficeTokens.SlideOrange) {
                                rollupMenuOpen = false; showSlideSorter = true
                            }
                            SubmenuTile("Speaker Notes", Icons.Default.SpeakerNotes, OfficeTokens.SlideOrange) {
                                rollupMenuOpen = false; showNotesDialog = true
                            }
                        }
                    }
                }
            }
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

    // Edit Bar Chart Data Dialog
    if (showEditChartDialog && selectedElement != null && selectedElement.kind == SlideElementKind.CHART) {
        var titleDraft by remember(selectedElement.id) { mutableStateOf(selectedElement.text) }
        var labelsDraft by remember(selectedElement.id) { mutableStateOf(selectedElement.chartLabels.joinToString(", ")) }
        var valuesDraft by remember(selectedElement.id) { mutableStateOf(selectedElement.chartValues.joinToString(", ")) }
        AlertDialog(
            onDismissRequest = { showEditChartDialog = false },
            title = { Text("Edit Slide Chart Data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = titleDraft, onValueChange = { titleDraft = it }, label = { Text("Chart title") }, singleLine = true)
                    OutlinedTextField(value = labelsDraft, onValueChange = { labelsDraft = it }, label = { Text("Labels (comma separated)") }, singleLine = true)
                    OutlinedTextField(value = valuesDraft, onValueChange = { valuesDraft = it }, label = { Text("Values (comma separated numbers)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val lbs = labelsDraft.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Q1", "Q2", "Q3", "Q4") }
                    val vals = valuesDraft.split(",").mapNotNull { it.trim().toDoubleOrNull() }.ifEmpty { listOf(25.0, 50.0, 75.0, 90.0) }
                    mutateSelectedElement(true) { it.copy(text = titleDraft, chartLabels = lbs, chartValues = vals) }
                    showEditChartDialog = false
                }) { Text("Update Chart") }
            },
            dismissButton = { TextButton(onClick = { showEditChartDialog = false }) { Text("Cancel") } }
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

    // Custom Slide Background Dialog
    if (showSlideBgDialog) {
        var bgHex by remember(currentSlide.id) { mutableStateOf(currentSlide.backgroundHex.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showSlideBgDialog = false },
            title = { Text("Slide Background") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pick a custom background color (or reset to theme default):", fontSize = 12.sp)
                    ColorSwatchRow(selectedHex = bgHex, onSelectHex = { bgHex = it })
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        val chosen = bgHex.ifBlank { null }
                        onUpdateDeck(true) { d -> d.copy(slides = d.slides.map { it.copy(backgroundHex = chosen) }) }
                        showSlideBgDialog = false
                    }) { Text("All Slides") }
                    Button(onClick = {
                        mutateActiveSlide(true) { it.copy(backgroundHex = bgHex.ifBlank { null }) }
                        showSlideBgDialog = false
                    }) { Text("This Slide") }
                }
            },
            dismissButton = { TextButton(onClick = { showSlideBgDialog = false }) { Text("Cancel") } }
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
                                scaleFontFactor = 0.28f,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Slide ${idx + 1} • ${s.transition.label}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isCur) OfficeTokens.SlideOrange else colors.onSurfaceVariant)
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
}
