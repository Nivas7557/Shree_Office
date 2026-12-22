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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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

// Fully live Writer Ribbon (every option updates real document content/style!)
@Composable
fun WsWriterRibbon(
    tab: WsWriterRibbonTab,
    style: WsWriterStyle,
    drawTool: WsDrawTool,
    onUpdateStyle: (WsWriterStyle.() -> WsWriterStyle) -> Unit,
    onClipboard: (String) -> Unit,
    onInsertSnippet: (String) -> Unit,
    onPickPicture: () -> Unit,
    onSelectDrawTool: (WsDrawTool) -> Unit,
    onOpenWatermark: () -> Unit
) {
    var openMenu by remember { mutableStateOf<String?>(null) }
    WsRibbonCard {
        when (tab) {
            WsWriterRibbonTab.HOME -> {
                WsRibbonLargeBtn(
                    "Clipboard", icon = Icons.Outlined.ContentPaste, hasDropdown = true,
                    expanded = openMenu == "clip", onDismiss = { openMenu = null }, onClick = { openMenu = "clip" },
                    menuContent = { d ->
                        WsMenuItem("Paste", { onClipboard("PASTE"); d() })
                        WsMenuItem("Copy All", { onClipboard("COPY"); d() })
                        WsMenuItem("Cut All", { onClipboard("CUT"); d() })
                        WsMenuItem("Clear Formatting", { onUpdateStyle { WsWriterStyle() }; d() })
                    }
                )
                WsRibbonDivider()
                WsRibbonLargeBtn(
                    "Font", icon = Icons.Outlined.Title, hasDropdown = true,
                    expanded = openMenu == "font", onDismiss = { openMenu = null }, onClick = { openMenu = "font" },
                    menuContent = { d ->
                        WsMenuItem("Bold", { onUpdateStyle { copy(bold = !bold) }; d() }, selected = style.bold)
                        WsMenuItem("Italic", { onUpdateStyle { copy(italic = !italic) }; d() }, selected = style.italic)
                        WsMenuItem("Underline", { onUpdateStyle { copy(underline = !underline) }; d() }, selected = style.underline)
                        WsMenuItem("Size +2pt", { onUpdateStyle { copy(fontSize = (fontSize + 2).coerceAtMost(36)) }; d() })
                        WsMenuItem("Size -2pt", { onUpdateStyle { copy(fontSize = (fontSize - 2).coerceAtLeast(10)) }; d() })
                        WsMenuItem("Serif (Georgia)", { onUpdateStyle { copy(fontFamily = "Georgia") }; d() }, selected = style.fontFamily == "Georgia")
                        WsMenuItem("Sans (Calibri)", { onUpdateStyle { copy(fontFamily = "Calibri") }; d() }, selected = style.fontFamily == "Calibri")
                        WsMenuItem("Mono (Courier)", { onUpdateStyle { copy(fontFamily = "Courier New") }; d() }, selected = style.fontFamily == "Courier New")
                        WsMenuItem("Blue Ink", { onUpdateStyle { copy(textColor = Color(0xFF1D4ED8)) }; d() })
                        WsMenuItem("Dark Red Ink", { onUpdateStyle { copy(textColor = Color(0xFFB91C1C)) }; d() })
                        WsMenuItem("Auto Text Color", { onUpdateStyle { copy(textColor = null) }; d() })
                        WsMenuItem("Yellow Highlight", { onUpdateStyle { copy(highlightColor = if (highlightColor != null) null else Color(0xFFFEF08A)) }; d() }, selected = style.highlightColor != null)
                    }
                )
                WsRibbonDivider()
                WsRibbonLargeBtn(
                    "Paragraph", icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, hasDropdown = true,
                    expanded = openMenu == "para", onDismiss = { openMenu = null }, onClick = { openMenu = "para" },
                    menuContent = { d ->
                        WsMenuItem("Align Left", { onUpdateStyle { copy(hAlign = WsHAlign.LEFT) }; d() }, selected = style.hAlign == WsHAlign.LEFT)
                        WsMenuItem("Center", { onUpdateStyle { copy(hAlign = WsHAlign.CENTER) }; d() }, selected = style.hAlign == WsHAlign.CENTER)
                        WsMenuItem("Align Right", { onUpdateStyle { copy(hAlign = WsHAlign.RIGHT) }; d() }, selected = style.hAlign == WsHAlign.RIGHT)
                    }
                )
                WsRibbonLargeBtn(
                    "Paragraph\nTools", icon = Icons.Outlined.MoreHoriz, hasDropdown = true,
                    expanded = openMenu == "ptools", onDismiss = { openMenu = null }, onClick = { openMenu = "ptools" },
                    menuContent = { d ->
                        WsMenuItem("Add Bullet List", { onInsertSnippet("\n• Item 1\n• Item 2\n• Item 3"); d() })
                        WsMenuItem("Add Numbered List", { onInsertSnippet("\n1. First point\n2. Second point\n3. Third point"); d() })
                        WsMenuItem("Spacing 1.0x", { onUpdateStyle { copy(lineSpacing = 1.15f) }; d() })
                        WsMenuItem("Spacing 1.5x", { onUpdateStyle { copy(lineSpacing = 1.5f) }; d() })
                        WsMenuItem("Spacing 2.0x", { onUpdateStyle { copy(lineSpacing = 2.0f) }; d() })
                        WsMenuItem("Toggle Page Border", { onUpdateStyle { copy(showBorder = !showBorder) }; d() }, selected = style.showBorder)
                    }
                )
                WsRibbonDivider()
                WsRibbonLargeBtn(
                    "Styles", icon = Icons.Outlined.TextFields, hasDropdown = true,
                    expanded = openMenu == "styles", onDismiss = { openMenu = null }, onClick = { openMenu = "styles" },
                    menuContent = { d ->
                        WsMenuItem("Normal", { onUpdateStyle { copy(fontSize = 14, bold = false, italic = false, textColor = null) }; d() })
                        WsMenuItem("Heading 1", { onUpdateStyle { copy(fontSize = 22, bold = true, textColor = Color(0xFF1F4E79)) }; d() })
                        WsMenuItem("Heading 2", { onUpdateStyle { copy(fontSize = 18, bold = true, textColor = Color(0xFF2B579A)) }; d() })
                        WsMenuItem("Title", { onUpdateStyle { copy(fontSize = 26, bold = true, hAlign = WsHAlign.CENTER) }; d() })
                        WsMenuItem("Subtitle", { onUpdateStyle { copy(fontSize = 16, italic = true, textColor = Color(0xFF6B7280)) }; d() })
                        WsMenuItem("Quote", { onUpdateStyle { copy(fontSize = 15, italic = true, textColor = Color(0xFF4B5563), hAlign = WsHAlign.CENTER) }; d() })
                    }
                )
            }
            WsWriterRibbonTab.INSERT -> {
                WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = {
                    onInsertSnippet("\n| Column 1 | Column 2 | Column 3 |\n| -------- | -------- | -------- |\n| Row 1    | Value A  | Value B  |\n| Row 2    | Value C  | Value D  |\n")
                })
                WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = onPickPicture)
                WsRibbonLargeBtn("Text Box", icon = Icons.Outlined.TextFields, onClick = {
                    onInsertSnippet("\n┌──────────────────────┐\n│  Callout Note        │\n└──────────────────────┘\n")
                })
                WsRibbonLargeBtn("Page Break", icon = Icons.Outlined.AddBox, onClick = {
                    onInsertSnippet("\n────────── PAGE BREAK ──────────\n")
                })
            }
            WsWriterRibbonTab.DRAW -> {
                WsRibbonLargeBtn("Select", icon = Icons.Outlined.Title, active = drawTool == WsDrawTool.SELECT, onClick = { onSelectDrawTool(WsDrawTool.SELECT) })
                WsRibbonLargeBtn("Pen Blue", customIcon = { WsPenNibIcon(Color(0xFF2563EB)) }, active = drawTool == WsDrawTool.PEN_BLUE, onClick = { onSelectDrawTool(WsDrawTool.PEN_BLUE) })
                WsRibbonLargeBtn("Pen Black", customIcon = { WsPenNibIcon(Color(0xFF1F2937)) }, active = drawTool == WsDrawTool.PEN_BLACK, onClick = { onSelectDrawTool(WsDrawTool.PEN_BLACK) })
                WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, active = drawTool == WsDrawTool.HIGHLIGHTER, onClick = { onSelectDrawTool(WsDrawTool.HIGHLIGHTER) })
                WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, active = drawTool == WsDrawTool.ERASER, onClick = { onSelectDrawTool(WsDrawTool.ERASER) })
            }
            WsWriterRibbonTab.DESIGN -> {
                WsRibbonLargeBtn(
                    "Themes", icon = Icons.Outlined.Palette, hasDropdown = true,
                    expanded = openMenu == "theme", onDismiss = { openMenu = null }, onClick = { openMenu = "theme" },
                    menuContent = { d ->
                        WsOfficeColorThemes.forEach { preset ->
                            WsMenuItem(preset.name, {
                                onUpdateStyle { copy(themeName = preset.name, textColor = preset.colors.first()) }
                                d()
                            }, leading = { WsThemeGridIcon(preset.colors, 18.dp) }, selected = style.themeName == preset.name)
                        }
                    }
                )
                WsRibbonLargeBtn("Watermark", icon = Icons.Outlined.GridOn, onClick = onOpenWatermark)
            }
            WsWriterRibbonTab.LAYOUT -> {
                WsRibbonLargeBtn(
                    "Margins", icon = Icons.Outlined.GridOn, hasDropdown = true,
                    expanded = openMenu == "margins", onDismiss = { openMenu = null }, onClick = { openMenu = "margins" },
                    menuContent = { d ->
                        WsMenuItem("Narrow (14dp)", { onUpdateStyle { copy(marginsDp = 14) }; d() }, selected = style.marginsDp == 14)
                        WsMenuItem("Normal (28dp)", { onUpdateStyle { copy(marginsDp = 28) }; d() }, selected = style.marginsDp == 28)
                        WsMenuItem("Wide (46dp)", { onUpdateStyle { copy(marginsDp = 46) }; d() }, selected = style.marginsDp == 46)
                    }
                )
                WsRibbonLargeBtn(
                    "Orientation", icon = Icons.Outlined.GridOn, hasDropdown = true,
                    expanded = openMenu == "orient", onDismiss = { openMenu = null }, onClick = { openMenu = "orient" },
                    menuContent = { d ->
                        WsMenuItem("Portrait", { onUpdateStyle { copy(orientation = "Portrait") }; d() }, selected = style.orientation == "Portrait")
                        WsMenuItem("Landscape", { onUpdateStyle { copy(orientation = "Landscape") }; d() }, selected = style.orientation == "Landscape")
                    }
                )
                WsRibbonLargeBtn(
                    "Size", icon = Icons.Outlined.GridOn, hasDropdown = true,
                    expanded = openMenu == "size", onDismiss = { openMenu = null }, onClick = { openMenu = "size" },
                    menuContent = { d ->
                        listOf("A4", "Letter", "Legal", "A5").forEach { sz ->
                            WsMenuItem(sz, { onUpdateStyle { copy(paperSize = sz) }; d() }, selected = style.paperSize == sz)
                        }
                    }
                )
            }
            WsWriterRibbonTab.FILE,
            WsWriterRibbonTab.REFERENCES,
            WsWriterRibbonTab.REVIEW,
            WsWriterRibbonTab.VIEW -> Unit
        }
    }
}

@Composable
fun WsWriterCanvas(
    doc: WsWriterDoc,
    style: WsWriterStyle,
    drawTool: WsDrawTool,
    strokes: List<WsInkStroke>,
    zoomPercent: Int,
    onAddStroke: (WsInkStroke) -> Unit,
    onEraseNear: (Offset) -> Unit,
    onBodyChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val scale = (zoomPercent / 100f).coerceIn(0.6f, 1.8f)
    val livePoints = remember { mutableStateListOf<Offset>() }
    // Reuse scratch Path across frames to avoid allocations during ink drawing.
    val writerScratchPath = remember { Path() }
    val paperHeight = if (style.orientation == "Landscape") 460.dp else 660.dp

    val composeFamily = when (style.fontFamily) {
        "Times New Roman", "Georgia" -> FontFamily.Serif
        "Courier New", "JetBrains Mono" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }
    val textAlign = when (style.hAlign) {
        WsHAlign.CENTER -> TextAlign.Center
        WsHAlign.RIGHT -> TextAlign.End
        WsHAlign.LEFT -> TextAlign.Start
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.chromeBrush)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(paperHeight)
                .then(if (style.showBorder) Modifier.border(1.5.dp, p.strongDivider, RoundedCornerShape(3.dp)) else Modifier),
            color = p.surfaceBg,
            shadowElevation = 2.5.dp,
            shape = RoundedCornerShape(3.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (style.watermark.isNotBlank()) {
                    Text(
                        text = style.watermark.uppercase(),
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.textMuted,
                        modifier = Modifier.align(Alignment.Center).rotate(-30f).alpha(0.14f)
                    )
                }

                BasicTextField(
                    value = doc.body,
                    onValueChange = onBodyChange,
                    textStyle = TextStyle(
                        fontFamily = composeFamily,
                        fontSize = (style.fontSize * scale).sp,
                        lineHeight = (style.fontSize * style.lineSpacing * scale).sp,
                        fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = if (style.underline) TextDecoration.Underline else TextDecoration.None,
                        textAlign = textAlign,
                        color = style.textColor ?: p.textPrimary,
                        background = style.highlightColor ?: Color.Transparent
                    ),
                    cursorBrush = SolidColor(p.writerBlue),
                    decorationBox = { inner ->
                        Box(modifier = Modifier.fillMaxSize().padding(style.marginsDp.dp)) {
                            if (doc.body.isEmpty()) {
                                Text("Start typing your document...", color = p.textMuted, fontSize = 14.sp)
                            }
                            inner()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                val drawEnabled = drawTool != WsDrawTool.SELECT
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (drawEnabled) {
                                Modifier.pointerInput(drawTool) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            if (drawTool == WsDrawTool.ERASER) onEraseNear(start)
                                            else { livePoints.clear(); livePoints.add(start) }
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            if (drawTool == WsDrawTool.ERASER) onEraseNear(change.position)
                                            else livePoints.add(change.position)
                                        },
                                        onDragEnd = {
                                            if (drawTool != WsDrawTool.ERASER && livePoints.size > 1) {
                                                val col = when (drawTool) {
                                                    WsDrawTool.PEN_BLUE -> Color(0xFF2563EB)
                                                    WsDrawTool.PEN_BLACK -> Color(0xFF1F2937)
                                                    WsDrawTool.HIGHLIGHTER -> Color(0xFFFACC15).copy(alpha = 0.42f)
                                                    else -> Color(0xFF2563EB)
                                                }
                                                onAddStroke(WsInkStroke(col, if (drawTool == WsDrawTool.HIGHLIGHTER) 24f else 5f, drawTool == WsDrawTool.HIGHLIGHTER, livePoints.toList()))
                                            }
                                            livePoints.clear()
                                        }
                                    )
                                }
                            } else Modifier
                        )
                ) {
                    fun draw(pts: List<Offset>, col: Color, w: Float) {
                        if (pts.size < 2) return
                        writerScratchPath.rewind()
                        writerScratchPath.moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) {
                            writerScratchPath.lineTo(pts[i].x, pts[i].y)
                        }
                        drawPath(writerScratchPath, col, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    for (sIdx in strokes.indices) {
                        val st = strokes[sIdx]
                        draw(st.points, st.color, st.widthPx)
                    }
                    if (livePoints.size > 1) {
                        draw(livePoints, if (drawTool == WsDrawTool.HIGHLIGHTER) Color(0x66FACC15) else Color(0xFF2563EB), if (drawTool == WsDrawTool.HIGHLIGHTER) 24f else 5f)
                    }
                }
            }
        }
    }
}

private fun slidesTabGroupKeys(tab: WsSlidesRibbonTab): List<String> = when (tab) {
    WsSlidesRibbonTab.HOME -> listOf("SLIDES", "INSERT")
    WsSlidesRibbonTab.INSERT -> listOf("CONTENT", "MEDIA")
    WsSlidesRibbonTab.DRAW -> listOf("INK")
    WsSlidesRibbonTab.DESIGN -> listOf("THEMES")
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
    onCommandExecuted: () -> Unit = {}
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
                WsCollapsibleRibbonGroup("Slides", expansion.isExpanded("SLIDES"), { expansion.toggle("SLIDES") }, Icons.Outlined.Slideshow, p.slidesOrange, true) {
                    WsRibbonLargeBtn("New Slide", icon = Icons.Outlined.AddBox, onClick = { onAddSlide(); onCommandExecuted() })
                    WsRibbonLargeBtn("Duplicate", icon = Icons.Outlined.AddBox, onClick = { onDuplicateSlide(); onCommandExecuted() })
                    if (canDeleteSlide) {
                        WsRibbonLargeBtn("Delete", icon = Icons.Outlined.DeleteOutline, onClick = { onDeleteSlide(); onCommandExecuted() })
                    }
                }
                WsCollapsibleRibbonGroup("Insert", expansion.isExpanded("INSERT"), { expansion.toggle("INSERT") }, Icons.Outlined.TextFields, p.slidesOrange, false) {
                    WsRibbonLargeBtn("Text Box", icon = Icons.Outlined.TextFields, onClick = { onAddTextBox(); onCommandExecuted() })
                    WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = { onPickPicture(); onCommandExecuted() })
                    WsRibbonLargeBtn(
                        "Shapes", icon = Icons.Outlined.GridOn, hasDropdown = true,
                        expanded = openMenu == "shape", onDismiss = { openMenu = null }, onClick = { openMenu = "shape" },
                        menuContent = { d ->
                            WsShapesGridPopover(
                                shapes = listOf("Badge", "Banner", "Arrow", "Callout"),
                                accent = p.slidesOrange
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
                WsCollapsibleRibbonGroup("Content", expansion.isExpanded("CONTENT"), { expansion.toggle("CONTENT") }, Icons.Outlined.TableChart, p.slidesOrange, true) {
                    WsRibbonLargeBtn("New Slide", icon = Icons.Outlined.AddBox, onClick = { onAddSlide(); onCommandExecuted() })
                    WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = { onAddTable(); onCommandExecuted() })
                }
                WsCollapsibleRibbonGroup("Media", expansion.isExpanded("MEDIA"), { expansion.toggle("MEDIA") }, Icons.Outlined.Image, p.slidesOrange, false) {
                    WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = { onPickPicture(); onCommandExecuted() })
                    WsRibbonLargeBtn("Text Box", icon = Icons.Outlined.TextFields, onClick = { onAddTextBox(); onCommandExecuted() })
                }
            }
            WsSlidesRibbonTab.DRAW -> WsCollapsibleRibbonGroup("Ink Tools", expansion.isExpanded("INK"), { expansion.toggle("INK") }, Icons.Outlined.Palette, p.slidesOrange, false) {
                WsRibbonLargeBtn("Select", icon = Icons.Outlined.TextFields, active = drawTool == WsDrawTool.SELECT, onClick = { onSelectDrawTool(WsDrawTool.SELECT); onCommandExecuted() })
                WsRibbonLargeBtn("Pen Red", customIcon = { WsPenNibIcon(Color(0xFFD24726)) }, active = drawTool == WsDrawTool.PEN_RED, onClick = { onSelectDrawTool(WsDrawTool.PEN_RED); onCommandExecuted() })
                WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, active = drawTool == WsDrawTool.HIGHLIGHTER, onClick = { onSelectDrawTool(WsDrawTool.HIGHLIGHTER); onCommandExecuted() })
                WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, active = drawTool == WsDrawTool.ERASER, onClick = { onSelectDrawTool(WsDrawTool.ERASER); onCommandExecuted() })
            }
            WsSlidesRibbonTab.DESIGN -> WsCollapsibleRibbonGroup("Themes", expansion.isExpanded("THEMES"), { expansion.toggle("THEMES") }, Icons.Outlined.Palette, p.slidesOrange, false) {
                WsRibbonLargeBtn("Clean\nLight", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFFFFFFFF, 0xFF1F2937, 0xFFD24726); onCommandExecuted() })
                WsRibbonLargeBtn("Midnight\nDark", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFF0F172A, 0xFFF8FAFC, 0xFF38BDF8); onCommandExecuted() })
                WsRibbonLargeBtn("Royal\nIndigo", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFF1E1B4B, 0xFFF8FAFC, 0xFFA78BFA); onCommandExecuted() })
                WsRibbonLargeBtn("Forest\nGreen", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFF064E3B, 0xFFF0FDF4, 0xFF34D399); onCommandExecuted() })
                WsRibbonLargeBtn("Warm\nSunset", icon = Icons.Outlined.Palette, onClick = { onApplyTheme(0xFFFFF7ED, 0xFF7C2D12, 0xFFEA580C); onCommandExecuted() })
            }
            WsSlidesRibbonTab.TRANSITIONS -> WsCollapsibleRibbonGroup("Transitions", expansion.isExpanded("EFFECTS"), { expansion.toggle("EFFECTS") }, Icons.Outlined.Slideshow, p.slidesOrange, false) {
                WsSlideTransition.entries.forEach { tr ->
                    WsRibbonLargeBtn(tr.label, icon = Icons.Outlined.Slideshow, active = transition == tr, onClick = { onSetTransition(tr); onCommandExecuted() })
                }
            }
            WsSlidesRibbonTab.SLIDE_SHOW -> WsCollapsibleRibbonGroup("Play", expansion.isExpanded("PLAY"), { expansion.toggle("PLAY") }, Icons.Outlined.PlayArrow, p.slidesOrange, false) {
                WsRibbonLargeBtn("From\nBeginning", icon = Icons.Outlined.PlayArrow, onClick = { onStartSlideshow(); onCommandExecuted() })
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
                        text = "Page Break View • Slide ${activeIndex + 1} (${(960 * slideScale).roundToInt()}×${(540 * slideScale).roundToInt()}pt)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (p.isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                    )
                }
                Text("16:9 Fit", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = pageBreakBlue)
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
                    .aspectRatio(16f / 9f)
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
                                    current.shapes.forEach { sh ->
                                        Text(
                                            sh,
                                            fontSize = 10.sp,
                                            color = Color.White,
                                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(accentCol).padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    current.extraNotes.forEach { note ->
                                        Text(
                                            note,
                                            fontSize = 10.sp,
                                            color = slideText,
                                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).border(0.8.dp, accentCol.copy(alpha = 0.6f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                current.tableSummary?.let { tbl ->
                                    Spacer(Modifier.height(4.dp))
                                    Text(tbl, fontSize = 10.sp, color = slideText.copy(alpha = 0.85f), fontFamily = FontFamily.Monospace)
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
                        if (livePoints.size > 1) draw(livePoints, Color(0xFFD24726), 5f)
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
                }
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
                            .aspectRatio(16f / 9f)
                            .springPressScale()
                            .clip(RoundedCornerShape(6.dp))
                            .background(bg)
                            .border(if (idx == activeIndex) 2.dp else 0.8.dp, if (idx == activeIndex) p.slidesOrange else p.strongDivider, RoundedCornerShape(6.dp))
                            .combinedClickable(
                                onClick = { onSelectSlide(idx) },
                                onLongClick = { if (onMoveSlide != null && slides.size > 1) thumbContextIdx = idx }
                            )
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${idx + 1}. ${s.title.take(10)}", fontSize = 9.sp, color = fg, maxLines = 1)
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
                                color = p.slidesOrange,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(p.slidesOrange.copy(alpha = 0.14f))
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
    onExit: () -> Unit
) {
    var idx by remember { mutableIntStateOf(0) }
    var penActive by remember { mutableStateOf(false) }
    val slideInk = remember { mutableStateListOf<List<Offset>>() }
    val currentStroke = remember { mutableStateListOf<Offset>() }
    // Reuse scratch Path across slideshow laser annotation frames.
    val laserScratchPath = remember { Path() }

    Dialog(onDismissRequest = onExit, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            AnimatedContent(
                targetState = idx,
                transitionSpec = {
                    when (transition) {
                        WsSlideTransition.SLIDE -> slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
                        else -> fadeIn() togetherWith fadeOut()
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(enabled = !penActive) {
                        if (idx < slides.lastIndex) {
                            idx++
                            slideInk.clear()
                        } else onExit()
                    },
                label = "ws_slideshow_play"
            ) { curIdx ->
                val s = slides.getOrElse(curIdx) { WsSlideItem() }
                val bg = Color(s.bgHex)
                val fg = s.textHex?.let { Color(it) } ?: if (bg.red + bg.green + bg.blue < 1.2f) Color.White else Color(0xFF1F2937)
                Column(
                    modifier = Modifier.fillMaxSize().background(bg).padding(36.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(s.title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = fg, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Text(s.subtitle, fontSize = 18.sp, color = fg.copy(alpha = 0.8f), textAlign = TextAlign.Center)
                    if (!s.pictureUri.isNullOrBlank()) {
                        Spacer(Modifier.height(18.dp))
                        AsyncImage(
                            model = s.pictureUri,
                            contentDescription = "Slide image",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                    if (s.extraNotes.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        s.extraNotes.forEach { n ->
                            Text("• $n", fontSize = 15.sp, color = fg.copy(alpha = 0.88f))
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
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable { if (idx > 0) { idx--; slideInk.clear() } }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous", tint = Color.White)
                }
                Text("${idx + 1} / ${slides.size}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Box(Modifier.size(48.dp).clip(CircleShape).clickable { if (idx < slides.lastIndex) { idx++; slideInk.clear() } else onExit() }, contentAlignment = Alignment.Center) {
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
