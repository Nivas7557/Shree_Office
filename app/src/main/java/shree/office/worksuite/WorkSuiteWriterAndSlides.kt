package shree.office.worksuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Exact Writer ribbon & canvas matching frame 00:04 (Clipboard ▾ | Font ▾ | Paragraph ▾ | Paragraph Tools ▾ | Styles ▾)
@Composable
fun WsWriterRibbon(
    tab: WsWriterRibbonTab,
    onAction: (String) -> Unit
) {
    var openMenu by remember { mutableStateOf<String?>(null) }
    WsRibbonCard {
        when (tab) {
            WsWriterRibbonTab.HOME -> {
                WsRibbonLargeBtn(
                    "Clipboard", icon = Icons.Outlined.ContentPaste, hasDropdown = true,
                    expanded = openMenu == "clip", onDismiss = { openMenu = null }, onClick = { openMenu = "clip" },
                    menuContent = { d ->
                        WsMenuItem("Paste", { onAction("Pasted"); d() })
                        WsMenuItem("Cut", { onAction("Cut"); d() })
                        WsMenuItem("Copy", { onAction("Copied"); d() })
                        WsMenuItem("Format Painter", { onAction("Format Painter active"); d() })
                    }
                )
                WsRibbonDivider()
                WsRibbonLargeBtn(
                    "Font", icon = Icons.Outlined.Title, hasDropdown = true,
                    expanded = openMenu == "font", onDismiss = { openMenu = null }, onClick = { openMenu = "font" },
                    menuContent = { d ->
                        WsMenuItem("Bold / Italic / Underline", { onAction("Text style toggled"); d() })
                        WsMenuItem("Calibri 11pt", { onAction("Font set to Calibri 11pt"); d() })
                        WsMenuItem("Text Color...", { onAction("Color palette opened"); d() })
                        WsMenuItem("Highlight...", { onAction("Highlight toggled"); d() })
                    }
                )
                WsRibbonDivider()
                WsRibbonLargeBtn(
                    "Paragraph", icon = Icons.AutoMirrored.Outlined.FormatAlignLeft, hasDropdown = true,
                    expanded = openMenu == "para", onDismiss = { openMenu = null }, onClick = { openMenu = "para" },
                    menuContent = { d ->
                        WsMenuItem("Align Left", { onAction("Aligned Left"); d() })
                        WsMenuItem("Center", { onAction("Centered"); d() })
                        WsMenuItem("Align Right", { onAction("Aligned Right"); d() })
                        WsMenuItem("Justify", { onAction("Justified"); d() })
                    }
                )
                WsRibbonLargeBtn(
                    "Paragraph\nTools", icon = Icons.Outlined.MoreHoriz, hasDropdown = true,
                    expanded = openMenu == "ptools", onDismiss = { openMenu = null }, onClick = { openMenu = "ptools" },
                    menuContent = { d ->
                        WsMenuItem("Bullets", { onAction("Bullets added"); d() })
                        WsMenuItem("Numbering", { onAction("Numbered list added"); d() })
                        WsMenuItem("Line Spacing 1.5", { onAction("Line spacing updated"); d() })
                        WsMenuItem("Borders & Shading", { onAction("Borders applied"); d() })
                    }
                )
                WsRibbonDivider()
                WsRibbonLargeBtn(
                    "Styles", icon = Icons.Outlined.TextFields, hasDropdown = true,
                    expanded = openMenu == "styles", onDismiss = { openMenu = null }, onClick = { openMenu = "styles" },
                    menuContent = { d ->
                        listOf("Normal", "Heading 1", "Heading 2", "Title", "Subtitle", "Quote").forEach { st ->
                            WsMenuItem(st, { onAction("Style: $st"); d() })
                        }
                    }
                )
            }
            WsWriterRibbonTab.INSERT -> {
                WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = { onAction("Table inserted") })
                WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = { onAction("Picture picker ready") })
                WsRibbonLargeBtn("Text Box", icon = Icons.Outlined.TextFields, onClick = { onAction("Text box inserted") })
                WsRibbonLargeBtn("Page Break", icon = Icons.Outlined.AddBox, onClick = { onAction("Page break inserted") })
            }
            WsWriterRibbonTab.DRAW -> {
                WsRibbonLargeBtn("Pen Blue", customIcon = { WsPenNibIcon(Color(0xFF2563EB)) }, onClick = { onAction("Blue pen") })
                WsRibbonLargeBtn("Pen Black", customIcon = { WsPenNibIcon(Color(0xFF1F2937)) }, onClick = { onAction("Black pen") })
                WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, onClick = { onAction("Highlighter") })
                WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, onClick = { onAction("Eraser") })
            }
            WsWriterRibbonTab.DESIGN -> {
                WsRibbonLargeBtn("Themes", icon = Icons.Outlined.Palette, onClick = { onAction("Theme updated") })
                WsRibbonLargeBtn("Watermark", icon = Icons.Outlined.GridOn, onClick = { onAction("Watermark menu") })
            }
            WsWriterRibbonTab.LAYOUT -> {
                WsRibbonLargeBtn("Margins", icon = Icons.Outlined.GridOn, onClick = { onAction("Margins: Normal") })
                WsRibbonLargeBtn("Orientation", icon = Icons.Outlined.GridOn, onClick = { onAction("Portrait / Landscape") })
                WsRibbonLargeBtn("Size", icon = Icons.Outlined.GridOn, onClick = { onAction("Paper: A4 / Letter") })
            }
            WsWriterRibbonTab.FILE -> Unit
        }
    }
}

@Composable
fun WsWriterCanvas(
    doc: WsWriterDoc,
    onBodyChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.chromeBrush)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(640.dp),
            color = p.surfaceBg,
            shadowElevation = 2.dp,
            shape = RoundedCornerShape(2.dp)
        ) {
            BasicTextField(
                value = doc.body,
                onValueChange = onBodyChange,
                textStyle = TextStyle(fontSize = 14.sp, lineHeight = 22.sp, color = p.textPrimary),
                cursorBrush = SolidColor(p.writerBlue),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxSize().padding(28.dp)) {
                        if (doc.body.isEmpty()) {
                            Text("Start typing your document...", color = p.textMuted, fontSize = 14.sp)
                        }
                        inner()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

// Slides ribbon & crisp 16:9 presentation canvas
@Composable
fun WsSlidesRibbon(
    tab: WsSlidesRibbonTab,
    onAddSlide: () -> Unit,
    onAction: (String) -> Unit
) {
    WsRibbonCard {
        when (tab) {
            WsSlidesRibbonTab.HOME -> {
                WsRibbonLargeBtn("New Slide", icon = Icons.Outlined.AddBox, onClick = onAddSlide)
                WsRibbonDivider()
                WsRibbonLargeBtn("Text Box", icon = Icons.Outlined.TextFields, onClick = { onAction("Text box added") })
                WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = { onAction("Picture inserted") })
                WsRibbonLargeBtn("Shapes", icon = Icons.Outlined.GridOn, onClick = { onAction("Shape inserted") })
            }
            WsSlidesRibbonTab.INSERT -> {
                WsRibbonLargeBtn("New Slide", icon = Icons.Outlined.AddBox, onClick = onAddSlide)
                WsRibbonLargeBtn("Table", icon = Icons.Outlined.TableChart, onClick = { onAction("Table added") })
                WsRibbonLargeBtn("Pictures", icon = Icons.Outlined.Image, onClick = { onAction("Picture added") })
            }
            WsSlidesRibbonTab.DRAW -> {
                WsRibbonLargeBtn("Pen Red", customIcon = { WsPenNibIcon(Color(0xFFD24726)) }, onClick = { onAction("Red pen") })
                WsRibbonLargeBtn("Highlighter", customIcon = { WsPenNibIcon(Color(0xFFFACC15), isHighlighter = true) }, onClick = { onAction("Highlighter") })
                WsRibbonLargeBtn("Eraser", customIcon = { WsEraserIcon() }, onClick = { onAction("Eraser") })
            }
            WsSlidesRibbonTab.DESIGN -> {
                WsRibbonLargeBtn("Themes", icon = Icons.Outlined.Palette, onClick = { onAction("Slide theme updated") })
            }
            WsSlidesRibbonTab.TRANSITIONS -> {
                WsRibbonLargeBtn("Fade", icon = Icons.Outlined.Slideshow, onClick = { onAction("Fade transition set") })
                WsRibbonLargeBtn("Slide", icon = Icons.Outlined.Slideshow, onClick = { onAction("Slide transition set") })
            }
            WsSlidesRibbonTab.SLIDE_SHOW -> {
                WsRibbonLargeBtn("From\nBeginning", icon = Icons.Outlined.PlayArrow, onClick = { onAction("Slideshow started") })
            }
            WsSlidesRibbonTab.FILE -> Unit
        }
    }
}

@Composable
fun WsSlidesCanvas(
    slides: List<WsSlideItem>,
    activeIndex: Int,
    onSelectSlide: (Int) -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateSubtitle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val current = slides.getOrElse(activeIndex) { WsSlideItem() }
    Column(
        modifier = modifier.fillMaxSize().background(p.chromeBrush).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            color = p.surfaceBg,
            shadowElevation = 3.dp,
            shape = RoundedCornerShape(4.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BasicTextField(
                    value = current.title,
                    onValueChange = onUpdateTitle,
                    textStyle = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = p.textPrimary),
                    cursorBrush = SolidColor(p.slidesOrange)
                )
                Spacer(Modifier.height(10.dp))
                BasicTextField(
                    value = current.subtitle,
                    onValueChange = onUpdateSubtitle,
                    textStyle = TextStyle(fontSize = 14.sp, color = p.textSecondary),
                    cursorBrush = SolidColor(p.slidesOrange)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            slides.forEachIndexed { idx, s ->
                Box(
                    modifier = Modifier
                        .width(84.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(p.surfaceBg)
                        .border(if (idx == activeIndex) 2.dp else 0.8.dp, if (idx == activeIndex) p.slidesOrange else p.strongDivider, RoundedCornerShape(4.dp))
                        .clickable { onSelectSlide(idx) }
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${idx + 1}. ${s.title.take(10)}", fontSize = 9.sp, color = p.textSecondary, maxLines = 1)
                }
            }
        }
    }
}
