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

