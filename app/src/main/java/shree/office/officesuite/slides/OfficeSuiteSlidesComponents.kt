package shree.office.officesuite

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import shree.office.model.SlideAspectRatio
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import shree.office.ui.components.CrystalFloatingPopup
import shree.office.ui.components.springPressScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlin.math.roundToInt


private fun slidesTabGroupKeys(tab: WsSlidesRibbonTab): List<String> = when (tab) {
    WsSlidesRibbonTab.HOME -> listOf("SLIDES", "INSERT")
    WsSlidesRibbonTab.INSERT -> listOf("CONTENT", "MEDIA")
    WsSlidesRibbonTab.DRAW -> listOf("INK")
    WsSlidesRibbonTab.DESIGN -> listOf("THEMES", "PAGE_SETUP")
    WsSlidesRibbonTab.TRANSITIONS -> listOf("EFFECTS")
    WsSlidesRibbonTab.SLIDE_SHOW -> listOf("PLAY")
    WsSlidesRibbonTab.FILE -> emptyList()
}

// Fully live Slides Ribbon & 16:9 Presentation Canvas + Fullscreen Interactive Slideshow!
@Composable
fun WsSlidesRibbon(
    tab: WsSlidesRibbonTab,
    drawTool: WsDrawTool,
    transition: WsSlideTransition,
    canDeleteSlide: Boolean,
    onAddSlide: () -> Unit,
    onDuplicateSlide: () -> Unit,
    onDeleteSlide: () -> Unit,
    onAddTextBox: () -> Unit,
    onAddShape: (String) -> Unit,
    onAddTable: () -> Unit,
    onPickPicture: () -> Unit,
    onSelectDrawTool: (WsDrawTool) -> Unit,
    onApplyTheme: (bgHex: Long, textHex: Long?, accentHex: Long) -> Unit,
    onSetTransition: (WsSlideTransition) -> Unit,
    onStartSlideshow: () -> Unit,
    aspectRatio: SlideAspectRatio = SlideAspectRatio.WIDE_16_9,
    isCurrentHidden: Boolean = false,
    showSlideNumber: Boolean = true,
    onSetAspectRatio: (SlideAspectRatio) -> Unit = {},
    onToggleHideSlide: () -> Unit = {},
    onToggleSlideNumber: () -> Unit = {},
    onCommandExecuted: () -> Unit = {},
    onStartSlideshowFromCurrent: () -> Unit = onStartSlideshow
) {
    var openMenu by remember { mutableStateOf<String?>(null) }
    val p = LocalWsPalette.current
    val groupKeys = remember(tab) { slidesTabGroupKeys(tab) }
    val expansion = rememberWsRibbonGroupExpansion(
        tabKey = tab,
        groupKeys = groupKeys,
        defaultExpanded = groupKeys.toSet()
    )
    WsRibbonCard(
        allExpanded = expansion.allExpanded,
        onToggleAll = if (groupKeys.size > 1) ({ expansion.toggleAll() }) else null
    ) {
        when (tab) {
            WsSlidesRibbonTab.HOME -> {
                WsCollapsibleRibbonGroup("Slides", expansion.isExpanded("SLIDES"), { expansion.toggle("SLIDES") }, Icons.Outlined.Slideshow, p.themeAccent, true) {
                    WsRibbonLargeBtn("New Slide", icon = Icons.Outlined.AddBox, onClick = { onAddSlide(); onCommandExecuted() })
                    WsRibbonLargeBtn("Duplicate", icon = Icons.Outlined.AddBox, onClick = { onDuplicateSlide(); onCommandExecuted() })
                    if (canDeleteSlide) {
                        WsRibbonLargeBtn("Delete", icon = Icons.Outlined.DeleteOutline, onClick = { onDeleteSlide(); onCommandExecuted() })
                    }
                }
                WsCollapsibleRibbonGroup("Insert", expansion.isExpanded("INSERT"), { expansion.toggle("INSERT") }, Icons.Outlined.TextFields, p.themeAccent, false) {
                    WsRibbonLargeBtn("Text Box", icon = Icons.Outlined.TextFields, onClick = { onAddTextBox(); onCommandExecuted() })
                    WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = { onPickPicture(); onCommandExecuted() })
                    WsRibbonLargeBtn(
                        "Shapes", icon = Icons.Outlined.GridOn, hasDropdown = true,
                        expanded = openMenu == "shape", onDismiss = { openMenu = null }, onClick = { openMenu = "shape" },
                        menuContent = { d ->
                            WsShapesGridPopover(
                                shapes = listOf("Badge", "Banner", "Arrow", "Callout"),
                                accent = p.themeAccent
                            ) { sh ->
                                onAddShape(sh)
                                onCommandExecuted()
                                d()
                            }
                        }
                    )
                }
            }
            WsSlidesRibbonTab.INSERT -> {
                WsCollapsibleRibbonGroup("Content", expansion.isExpanded("CONTENT"), { expansion.toggle("CONTENT") }, Icons.Outlined.TableChart, p.themeAccent, true) {
                    WsRibbonLargeBtn("New Slide", icon = Icons.Outlined.AddBox, onClick = { onAddSlide(); onCommandExecuted() })
                    WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = { onAddTable(); onCommandExecuted() })
                }
                WsCollapsibleRibbonGroup("Media", expansion.isExpanded("MEDIA"), { expansion.toggle("MEDIA") }, Icons.Outlined.Image, p.themeAccent, false) {
                    WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = { onPickPicture(); onCommandExecuted() })
                    WsRibbonLargeBtn("Text Box", icon = Icons.Outlined.TextFields, onClick = { onAddTextBox(); onCommandExecuted() })
                }
            }
            WsSlidesRibbonTab.DRAW -> WsCollapsibleRibbonGroup("Ink Tools", expansion.isExpanded("INK"), { expansion.toggle("INK") }, Icons.Outlined.Palette, p.themeAccent, false) {
                WsRibbonLargeBtn("Select", icon = Icons.Outlined.TextFields, active = drawTool == WsDrawTool.SELECT, onClick = { onSelectDrawTool(WsDrawTool.SELECT); onCommandExecuted() })
                WsRibbonLargeBtn("Pen Red", customIcon = { WsPenNibIcon(Color(0xFFD24726)) }, active = drawTool == WsDrawTool.PEN_RED, onClick = { onSelectDrawTool(WsDrawTool.PEN_RED); onCommandExecuted() })
                WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, active = drawTool == WsDrawTool.HIGHLIGHTER, onClick = { onSelectDrawTool(WsDrawTool.HIGHLIGHTER); onCommandExecuted() })
                WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, active = drawTool == WsDrawTool.ERASER, onClick = { onSelectDrawTool(WsDrawTool.ERASER); onCommandExecuted() })
            }
            WsSlidesRibbonTab.DESIGN -> {
                WsCollapsibleRibbonGroup("Themes", expansion.isExpanded("THEMES"), { expansion.toggle("THEMES") }, Icons.Outlined.Palette, p.themeAccent, true) {
                    WsRibbonLargeBtn("Clean\nLight", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFFFFFFFF, 0xFF1F2937, 0xFFD24726); onCommandExecuted() })
                    WsRibbonLargeBtn("Midnight\nDark", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFF0F172A, 0xFFF8FAFC, 0xFF38BDF8); onCommandExecuted() })
                    WsRibbonLargeBtn("Royal\nIndigo", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFF1E1B4B, 0xFFF8FAFC, 0xFFA78BFA); onCommandExecuted() })
                    WsRibbonLargeBtn("Forest\nGreen", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFF064E3B, 0xFFF0FDF4, 0xFF34D399); onCommandExecuted() })
                    WsRibbonLargeBtn("Warm\nSunset", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFFFFF7ED, 0xFF7C2D12, 0xFFEA580C); onCommandExecuted() })
                }
                // Desktop Slide Size & Page Setup controls (16:9 / 4:3, Slide #, Hide Slide)
                WsCollapsibleRibbonGroup("Slide Size", expansion.isExpanded("PAGE_SETUP"), { expansion.toggle("PAGE_SETUP") }, Icons.Outlined.AspectRatio, p.themeAccent, false) {
                    WsRibbonLargeBtn("16:9\nWide", icon = Icons.Outlined.AspectRatio, active = aspectRatio == SlideAspectRatio.WIDE_16_9, onClick = { onSetAspectRatio(SlideAspectRatio.WIDE_16_9); onCommandExecuted() })
                    WsRibbonLargeBtn("4:3\nStandard", icon = Icons.Outlined.AspectRatio, active = aspectRatio == SlideAspectRatio.STD_4_3, onClick = { onSetAspectRatio(SlideAspectRatio.STD_4_3); onCommandExecuted() })
                    WsRibbonLargeBtn("Slide\nNumber", icon = Icons.Outlined.Numbers, active = showSlideNumber, onClick = { onToggleSlideNumber(); onCommandExecuted() })
                    WsRibbonLargeBtn("Hide\nSlide", icon = Icons.Outlined.VisibilityOff, active = isCurrentHidden, onClick = { onToggleHideSlide(); onCommandExecuted() })
                }
            }
            WsSlidesRibbonTab.TRANSITIONS -> WsCollapsibleRibbonGroup("Transitions", expansion.isExpanded("EFFECTS"), { expansion.toggle("EFFECTS") }, Icons.Outlined.Slideshow, p.themeAccent, false) {
                WsSlideTransition.entries.forEach { tr ->
                    WsRibbonLargeBtn(tr.label, icon = Icons.Outlined.Slideshow, active = transition == tr, onClick = { onSetTransition(tr); onCommandExecuted() })
                }
            }
            WsSlidesRibbonTab.SLIDE_SHOW -> WsCollapsibleRibbonGroup("Play", expansion.isExpanded("PLAY"), { expansion.toggle("PLAY") }, Icons.Outlined.PlayArrow, p.themeAccent, false) {
                WsRibbonLargeBtn("From\nBeginning", icon = Icons.Outlined.PlayArrow, onClick = { onStartSlideshow(); onCommandExecuted() })
                WsRibbonLargeBtn("From\nCurrent", icon = Icons.Outlined.Slideshow, onClick = { onStartSlideshowFromCurrent(); onCommandExecuted() })
            }
            WsSlidesRibbonTab.FILE -> Unit
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WsSlidesCanvas(
    slides: List<WsSlideItem>,
    activeIndex: Int,
    transition: WsSlideTransition,
    drawTool: WsDrawTool,
    strokes: List<WsInkStroke>,
    zoomPercent: Int = 100,
    viewMode: WsSlidesViewMode = WsSlidesViewMode.NORMAL,
    onAddStroke: (WsInkStroke) -> Unit,
    onEraseNear: (Offset) -> Unit,
    onSelectSlide: (Int) -> Unit,
    onMoveSlide: ((fromIdx: Int, toIdx: Int) -> Unit)? = null,
    onUpdateTitle: (String) -> Unit,
    onUpdateSubtitle: (String) -> Unit,
    aspectRatio: SlideAspectRatio = SlideAspectRatio.WIDE_16_9,
    footerText: String = "",
    onUpdateSpeakerNotes: (String) -> Unit = {},
    onRemoveShape: ((Int) -> Unit)? = null,
    onRemoveExtraNote: ((Int) -> Unit)? = null,
    onClearTable: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val livePoints = remember { mutableStateListOf<Offset>() }
    // Cache scratch Path and guide dash effects outside Canvas draw scopes.
    val slideScratchPath = remember { Path() }
    val slideGuideDash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }
    val slideBreakDash = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }
    val slideScale = (zoomPercent / 100f).coerceIn(0.6f, 1.8f)
    val isPageBreakMode = viewMode == WsSlidesViewMode.PAGE_BREAK
    val pageBreakBlue = Color(0xFF2563EB)

    Column(
        modifier = modifier.fillMaxSize().background(p.chromeBrush).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isPageBreakMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(pageBreakBlue.copy(alpha = if (p.isDark) 0.28f else 0.10f))
                    .border(0.6.dp, pageBreakBlue.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.InsertPageBreak, contentDescription = null, tint = pageBreakBlue, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (aspectRatio == SlideAspectRatio.STD_4_3) {
                            "Page Break View • Slide ${activeIndex + 1} (${(720 * slideScale).roundToInt()}×${(540 * slideScale).roundToInt()}pt)"
                        } else {
                            "Page Break View • Slide ${activeIndex + 1} (${(960 * slideScale).roundToInt()}×${(540 * slideScale).roundToInt()}pt)"
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (p.isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                    )
                }
                Text("${aspectRatio.label} Fit", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = pageBreakBlue)
            }
        }
        AnimatedContent(
            targetState = activeIndex,
            transitionSpec = {
                when (transition) {
                    WsSlideTransition.FADE -> fadeIn() togetherWith fadeOut()
                    WsSlideTransition.SLIDE -> slideInHorizontally { it / 2 } togetherWith slideOutHorizontally { -it / 2 }
                    WsSlideTransition.NONE -> fadeIn() togetherWith fadeOut()
                }
            },
            label = "ws_slide_canvas_transition"
        ) { idx ->
            val current = slides.getOrElse(idx) { WsSlideItem() }
            val slideBg = Color(current.bgHex)
            val slideText = current.textHex?.let { Color(it) } ?: if (slideBg.red + slideBg.green + slideBg.blue < 1.2f) Color.White else p.textPrimary
            val accentCol = Color(current.accentHex)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio.ratio)
                    .then(
                        if (current.isHidden) Modifier.alpha(0.62f) else Modifier
                    )
                    .then(
                        if (isPageBreakMode) Modifier.border(1.4.dp, pageBreakBlue.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                        else Modifier
                    ),
                color = slideBg,
                shadowElevation = 3.dp,
                shape = RoundedCornerShape(6.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Subtle smart alignment center crosshairs
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val guideColor = slideText.copy(alpha = 0.08f)
                        drawLine(
                            color = guideColor,
                            start = Offset(size.width / 2f, 8f),
                            end = Offset(size.width / 2f, size.height - 8f),
                            strokeWidth = 1f,
                            pathEffect = slideGuideDash
                        )
                        drawLine(
                            color = guideColor,
                            start = Offset(8f, size.height / 2f),
                            end = Offset(size.width - 8f, size.height / 2f),
                            strokeWidth = 1f,
                            pathEffect = slideGuideDash
                        )
                    }
                    // Subtle accent bar at top
                    Box(Modifier.fillMaxWidth().height(5.dp).background(accentCol).align(Alignment.TopCenter))

                    Row(
                        modifier = Modifier.fillMaxSize().padding((18f * slideScale.coerceAtMost(1.2f)).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            BasicTextField(
                                value = current.title,
                                onValueChange = onUpdateTitle,
                                textStyle = TextStyle(fontSize = (22f * slideScale).coerceIn(14f, 34f).sp, fontWeight = FontWeight.Bold, color = slideText, textAlign = TextAlign.Center),
                                cursorBrush = SolidColor(accentCol),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            BasicTextField(
                                value = current.subtitle,
                                onValueChange = onUpdateSubtitle,
                                textStyle = TextStyle(fontSize = (13.5f * slideScale).coerceIn(10f, 22f).sp, color = slideText.copy(alpha = 0.78f), textAlign = TextAlign.Center),
                                cursorBrush = SolidColor(accentCol),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (current.extraNotes.isNotEmpty() || current.shapes.isNotEmpty() || current.tableSummary != null) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    current.shapes.forEachIndexed { shapeIdx, sh ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(accentCol)
                                                .then(
                                                    if (onRemoveShape != null) Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable { onRemoveShape(shapeIdx) }
                                                    else Modifier
                                                )
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(sh, fontSize = 10.sp, color = Color.White)
                                            if (onRemoveShape != null) {
                                                Icon(
                                                    Icons.Outlined.Close,
                                                    contentDescription = "Remove shape $sh",
                                                    tint = Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(11.dp)
                                                )
                                            }
                                        }
                                    }
                                    current.extraNotes.forEachIndexed { noteIdx, note ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .border(0.8.dp, accentCol.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                                .then(
                                                    if (onRemoveExtraNote != null) Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable { onRemoveExtraNote(noteIdx) }
                                                    else Modifier
                                                )
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(note, fontSize = 10.sp, color = slideText)
                                            if (onRemoveExtraNote != null) {
                                                Icon(
                                                    Icons.Outlined.Close,
                                                    contentDescription = "Remove text box $note",
                                                    tint = slideText.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(11.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                current.tableSummary?.let { tbl ->
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .border(0.6.dp, slideText.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                            .then(
                                                if (onClearTable != null) Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { onClearTable() }
                                                else Modifier
                                            )
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(tbl, fontSize = 10.sp, color = slideText.copy(alpha = 0.85f), fontFamily = FontFamily.Monospace)
                                        if (onClearTable != null) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Remove table",
                                                tint = slideText.copy(alpha = 0.7f),
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Render embedded slide picture when present
                        if (!current.pictureUri.isNullOrBlank()) {
                            AsyncImage(
                                model = current.pictureUri,
                                contentDescription = "Slide picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(0.65f)
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, accentCol.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            )
                        }
                    }

                    val drawEnabled = drawTool != WsDrawTool.SELECT
                    Canvas(
                        modifier = Modifier.fillMaxSize().then(
                            if (drawEnabled) Modifier.pointerInput(drawTool, idx) {
                                detectDragGestures(
                                    onDragStart = { s -> if (drawTool == WsDrawTool.ERASER) onEraseNear(s) else { livePoints.clear(); livePoints.add(s) } },
                                    onDrag = { ch, _ -> ch.consume(); if (drawTool == WsDrawTool.ERASER) onEraseNear(ch.position) else livePoints.add(ch.position) },
                                    onDragEnd = {
                                        if (drawTool != WsDrawTool.ERASER && livePoints.size > 1) {
                                            val c = if (drawTool == WsDrawTool.HIGHLIGHTER) Color(0x66FACC15) else Color(0xFFD24726)
                                            // Tag ink stroke with slide index so drawings stay isolated per slide
                                            onAddStroke(WsInkStroke(c, if (drawTool == WsDrawTool.HIGHLIGHTER) 24f else 5f, drawTool == WsDrawTool.HIGHLIGHTER, livePoints.toList(), pageIndex = idx))
                                        }
                                        livePoints.clear()
                                    }
                                )
                            } else Modifier
                        )
                    ) {
                        fun draw(pts: List<Offset>, col: Color, w: Float) {
                            if (pts.size < 2) return
                            slideScratchPath.rewind()
                            slideScratchPath.moveTo(pts[0].x, pts[0].y)
                            for (i in 1 until pts.size) {
                                slideScratchPath.lineTo(pts[i].x, pts[i].y)
                            }
                            drawPath(slideScratchPath, col, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                        for (sIdx in strokes.indices) {
                            val st = strokes[sIdx]
                            if (st.pageIndex == idx) draw(st.points, st.color, st.widthPx)
                        }
                        if (livePoints.size > 1) {
                            val liveColor = if (drawTool == WsDrawTool.HIGHLIGHTER) Color(0x66FACC15) else Color(0xFFD24726)
                            val liveWidth = if (drawTool == WsDrawTool.HIGHLIGHTER) 24f else 5f
                            draw(livePoints, liveColor, liveWidth)
                        }
                    }
                    // Desktop-style blue dashed safe-print margin & page-break boundary lines
                    if (isPageBreakMode) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val insetX = size.width * 0.055f
                            val insetY = size.height * 0.07f
                            drawRect(
                                color = pageBreakBlue.copy(alpha = 0.78f),
                                topLeft = Offset(insetX, insetY),
                                size = Size((size.width - insetX * 2f).coerceAtLeast(12f), (size.height - insetY * 2f).coerceAtLeast(12f)),
                                style = Stroke(width = 1.6.dp.toPx(), pathEffect = slideBreakDash)
                            )
                            drawLine(
                                color = pageBreakBlue,
                                start = Offset(0f, size.height - 2f),
                                end = Offset(size.width, size.height - 2f),
                                strokeWidth = 2.4.dp.toPx(),
                                pathEffect = slideBreakDash
                            )
                        }
                        Text(
                            text = "Slide ${idx + 1} Break",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(pageBreakBlue.copy(alpha = 0.88f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (current.isHidden) {
                        Text(
                            text = "HIDDEN SLIDE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF64748B).copy(alpha = 0.9f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    // Render desktop-style slide footer and slide number at bottom of slide canvas
                    if (footerText.isNotBlank() || current.showSlideNumber) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = footerText,
                                fontSize = (8.5f * slideScale).coerceIn(7f, 12f).sp,
                                color = slideText.copy(alpha = 0.62f),
                                maxLines = 1
                            )
                            if (current.showSlideNumber) {
                                Text(
                                    text = "${idx + 1}",
                                    fontSize = (8.5f * slideScale).coerceIn(7f, 12f).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = slideText.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Speaker notes strip synchronized with PPTX notesSlide XML export/import
        val activeSlideItem = slides.getOrElse(activeIndex) { WsSlideItem() }
        var notesExpanded by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(p.elevatedBg.copy(alpha = 0.92f))
                .border(0.6.dp, p.divider, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { notesExpanded = !notesExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (activeSlideItem.speakerNotes.isBlank()) "Speaker Notes (tap to add)" else "Speaker Notes • ${activeSlideItem.speakerNotes.length} chars",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textSecondary
                )
                Text(
                    text = if (notesExpanded) "Hide" else "Edit",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.themeAccent
                )
            }
            if (notesExpanded) {
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = activeSlideItem.speakerNotes,
                    onValueChange = onUpdateSpeakerNotes,
                    placeholder = { Text("Add presenter notes exported to PPTX notesSlides...", fontSize = 11.sp) },
                    minLines = 2,
                    maxLines = 4,
                    textStyle = TextStyle(fontSize = 11.5.sp, color = p.textPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        var thumbContextIdx by remember { mutableStateOf<Int?>(null) }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            slides.forEachIndexed { idx, s ->
                val bg = Color(s.bgHex)
                val fg = s.textHex?.let { Color(it) } ?: if (bg.red + bg.green + bg.blue < 1.2f) Color.White else p.textSecondary
                Box {
                    Box(
                        modifier = Modifier
                            .width(92.dp)
                            .aspectRatio(aspectRatio.ratio)
                            .springPressScale()
                            .then(if (s.isHidden) Modifier.alpha(0.55f) else Modifier)
                            .clip(RoundedCornerShape(6.dp))
                            .background(bg)
                            .border(if (idx == activeIndex) 2.dp else 0.8.dp, if (idx == activeIndex) p.themeAccent else p.strongDivider, RoundedCornerShape(6.dp))
                            .combinedClickable(
                                onClick = { onSelectSlide(idx) },
                                onLongClick = { if (onMoveSlide != null && slides.size > 1) thumbContextIdx = idx }
                            )
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (s.isHidden) "${idx + 1}. [H] ${s.title.take(7)}" else "${idx + 1}. ${s.title.take(10)}",
                            fontSize = 9.sp,
                            color = fg,
                            maxLines = 1
                        )
                    }
                    CrystalFloatingPopup(expanded = thumbContextIdx == idx, onDismissRequest = { thumbContextIdx = null }) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (idx > 0 && onMoveSlide != null) {
                                Text(
                                    "◀ Move",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = p.textPrimary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(p.inputBg)
                                        .clickable { onMoveSlide(idx, idx - 1); thumbContextIdx = null }
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            if (idx < slides.lastIndex && onMoveSlide != null) {
                                Text(
                                    "Move ▶",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = p.textPrimary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(p.inputBg)
                                        .clickable { onMoveSlide(idx, idx + 1); thumbContextIdx = null }
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                "Select",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = p.themeAccent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(p.themeAccent.copy(alpha = 0.14f))
                                    .clickable { onSelectSlide(idx); thumbContextIdx = null }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// Fullscreen Interactive Slideshow Player with Live Laser/Pen Annotation Overlay!
@Composable
fun WsSlideshowPlayer(
    slides: List<WsSlideItem>,
    transition: WsSlideTransition,
    startIndex: Int = 0,
    aspectRatio: SlideAspectRatio = SlideAspectRatio.WIDE_16_9,
    footerText: String = "",
    onExit: () -> Unit
) {
    val visibleSlides = remember(slides) {
        slides.filterNot { it.isHidden }.ifEmpty { slides }
    }
    val mappedStart = remember(slides, visibleSlides, startIndex) {
        if (visibleSlides.isEmpty()) 0
        else {
            val target = slides.getOrNull(startIndex)
            val found = if (target != null) visibleSlides.indexOfFirst { it === target || (target.id.isNotEmpty() && it.id == target.id) } else -1
            if (found >= 0) found else startIndex.coerceIn(0, visibleSlides.lastIndex)
        }
    }
    var idx by remember(mappedStart) { mutableIntStateOf(mappedStart) }
    var penActive by remember { mutableStateOf(false) }
    val slideInk = remember { mutableStateListOf<List<Offset>>() }
    val currentStroke = remember { mutableStateListOf<Offset>() }
    // Reuse scratch Path across slideshow laser annotation frames.
    val laserScratchPath = remember { Path() }

    val crystal = shree.office.ui.theme.LocalCrystalTheme.current
    Dialog(onDismissRequest = onExit, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(crystal.scrimColor(0.96f)), contentAlignment = Alignment.Center) {
            if (visibleSlides.isEmpty()) {
                Text("No slides to present", color = Color.White, fontSize = 16.sp)
            } else {
                val activeTransition = visibleSlides.getOrNull(idx)?.transition ?: transition
                AnimatedContent(
                    targetState = idx,
                    transitionSpec = {
                        when (activeTransition) {
                            WsSlideTransition.SLIDE -> slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
                            else -> fadeIn() togetherWith fadeOut()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio.ratio)
                        .clickable(enabled = !penActive) {
                            if (idx < visibleSlides.lastIndex) {
                                idx++
                                slideInk.clear()
                            } else onExit()
                        },
                    label = "ws_slideshow_play"
                ) { curIdx ->
                    val s = visibleSlides.getOrElse(curIdx) { WsSlideItem() }
                    val bg = Color(s.bgHex)
                    val fg = s.textHex?.let { Color(it) } ?: if (bg.red + bg.green + bg.blue < 1.2f) Color.White else Color(0xFF1F2937)
                    val accentCol = Color(s.accentHex)
                    Box(modifier = Modifier.fillMaxSize().background(bg)) {
                        Box(Modifier.fillMaxWidth().height(6.dp).background(accentCol).align(Alignment.TopCenter))
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(s.title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = fg, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(12.dp))
                            Text(s.subtitle, fontSize = 16.sp, color = fg.copy(alpha = 0.82f), textAlign = TextAlign.Center)
                            if (!s.pictureUri.isNullOrBlank()) {
                                Spacer(Modifier.height(14.dp))
                                AsyncImage(
                                    model = s.pictureUri,
                                    contentDescription = "Slide image",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            if (s.shapes.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    s.shapes.forEach { sh ->
                                        Text(
                                            text = sh,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(accentCol)
                                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            if (s.extraNotes.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                s.extraNotes.forEach { n ->
                                    Text("• $n", fontSize = 14.sp, color = fg.copy(alpha = 0.88f), textAlign = TextAlign.Center)
                                }
                            }
                            s.tableSummary?.let { tbl ->
                                Spacer(Modifier.height(12.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(0.8.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(tbl, fontSize = 12.sp, color = fg.copy(alpha = 0.9f), fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                        if (footerText.isNotBlank() || s.showSlideNumber) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(footerText, fontSize = 11.sp, color = fg.copy(alpha = 0.65f), maxLines = 1)
                                if (s.showSlideNumber) {
                                    Text("${curIdx + 1}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg.copy(alpha = 0.75f))
                                }
                            }
                        }
                    }
                }
            }

            // Live Presenter Laser/Pen Overlay
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (penActive) Modifier.pointerInput(idx) {
                            detectDragGestures(
                                onDragStart = { start -> currentStroke.clear(); currentStroke.add(start) },
                                onDrag = { ch, _ -> ch.consume(); currentStroke.add(ch.position) },
                                onDragEnd = {
                                    if (currentStroke.size > 1) slideInk.add(currentStroke.toList())
                                    currentStroke.clear()
                                }
                            )
                        } else Modifier
                    )
            ) {
                fun drawLaser(pts: List<Offset>) {
                    if (pts.size < 2) return
                    laserScratchPath.rewind()
                    laserScratchPath.moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) {
                        laserScratchPath.lineTo(pts[i].x, pts[i].y)
                    }
                    drawPath(laserScratchPath, Color(0xFFEF4444).copy(alpha = 0.85f), style = Stroke(6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                for (i in slideInk.indices) drawLaser(slideInk[i])
                if (currentStroke.size > 1) drawLaser(currentStroke)
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(crystal.glassPopoverBg.copy(alpha = 0.86f))
                    .border(0.75.dp, crystal.glassRimColor, RoundedCornerShape(28.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable { if (idx > 0) { idx--; slideInk.clear() } }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous", tint = Color.White)
                }
                val displayTotal = visibleSlides.size.coerceAtLeast(1)
                Text("${(idx + 1).coerceAtMost(displayTotal)} / $displayTotal", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Box(Modifier.size(48.dp).clip(CircleShape).clickable { if (idx < visibleSlides.lastIndex) { idx++; slideInk.clear() } else onExit() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next", tint = Color.White)
                }
                Text(
                    text = if (penActive) "Pen ON" else "Pen",
                    color = if (penActive) Color(0xFFFCA5A5) else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (penActive) Color(0xFFDC2626).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f))
                        .clickable { penActive = !penActive }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                if (slideInk.isNotEmpty()) {
                    Text(
                        text = "Clear",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { slideInk.clear() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onExit), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Close, contentDescription = "Exit", tint = Color.White)
                }
            }
        }
    }
}
