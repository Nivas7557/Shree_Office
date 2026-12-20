package shree.office.ui.screens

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
import androidx.compose.ui.unit.dp
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.OfficeTokens

// Builds the authentic WorkSuite / MS PowerPoint two-tier desktop ribbon deck
data class SlidesRibbonCallbacks(
    val onMutateElement: ((SlideElement) -> SlideElement) -> Unit,
    val onMutateSlide: ((SlidePage) -> SlidePage) -> Unit,
    val onUpdateDeck: ((SlideDeck) -> SlideDeck) -> Unit,
    val onAddElement: (SlideElement) -> Unit,
    val onOpenLayoutPicker: () -> Unit,
    val onDuplicateSlide: () -> Unit,
    val onDeleteSlide: () -> Unit,
    val onReorderSlide: (Int) -> Unit,
    val onCopy: () -> Unit,
    val onPaste: () -> Unit,
    val onTogglePainter: () -> Unit,
    val onOpenColors: () -> Unit,
    val onPickImage: () -> Unit,
    val onInsertChart: (ChartKind) -> Unit,
    val onInsertSmartArt: (String) -> Unit,
    val onOpenHeaderFooter: () -> Unit,
    val onOpenSlideBg: () -> Unit,
    val onToggleGuides: () -> Unit,
    val onOpenActionLink: () -> Unit,
    val onPresentFromStart: () -> Unit,
    val onPresentCurrent: () -> Unit,
    val onPresentAuto: () -> Unit,
    val onOpenSorter: () -> Unit,
    val onOpenNotes: () -> Unit,
    val onOpenFind: () -> Unit,
    val onApplyTransitionAll: () -> Unit,
    val onOpenAiCopilot: () -> Unit
)

fun buildSlidesDeckGroups(
    tabName: String,
    deck: SlideDeck,
    currentSlide: SlidePage,
    selectedElement: SlideElement?,
    theme: SlideThemePreset,
    copiedAvailable: Boolean,
    painterActive: Boolean,
    showGridGuides: Boolean,
    showInlineFind: Boolean,
    cb: SlidesRibbonCallbacks
): List<RibbonDeckGroup> {
    val hasSel = selectedElement != null
    val fonts = OfficeTokens.PopularFonts

    return when (tabName) {
        "Home" -> listOf(
            RibbonDeckGroup(
                name = "Clipboard",
                slots = listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Paste", Icons.Default.ContentPaste, enabled = copiedAvailable) { cb.onPaste() }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Copy", Icons.Default.ContentCopy, enabled = hasSel) { cb.onCopy() }),
                            RibbonCellControl.MiniAction(RibbonAction("Painter", Icons.Default.FormatPaint, active = painterActive, enabled = hasSel) { cb.onTogglePainter() }),
                            RibbonCellControl.MiniAction(RibbonAction("Link", Icons.Default.Link, active = selectedElement?.actionSlideIndex != null, enabled = hasSel) { cb.onOpenActionLink() })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                name = "Slides",
                slots = listOf(
                    RibbonDeckSlot.Hero(RibbonAction("New Slide", Icons.Default.AddToPhotos) { cb.onOpenLayoutPicker() }),
                    RibbonDeckSlot.TripleList(
                        buildList {
                            add(RibbonCellControl.MiniAction(RibbonAction("Duplicate", Icons.Default.ContentCopy) { cb.onDuplicateSlide() }))
                            add(RibbonCellControl.MiniAction(RibbonAction(if (currentSlide.isHidden) "Unhide" else "Hide", if (currentSlide.isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff, active = currentSlide.isHidden) {
                                cb.onMutateSlide { it.copy(isHidden = !it.isHidden) }
                            }))
                            if (deck.slides.size > 1) {
                                add(RibbonCellControl.MiniAction(RibbonAction("Delete", Icons.Default.DeleteOutline, accent = OfficeTokens.DangerRed) { cb.onDeleteSlide() }))
                            }
                        }
                    ),
                    RibbonDeckSlot.DualRow(
                        topRow = listOf(RibbonCellControl.IconBtn(RibbonAction("Move ←", glyph = "←") { cb.onReorderSlide(-1) })),
                        bottomRow = listOf(RibbonCellControl.IconBtn(RibbonAction("Move →", glyph = "→") { cb.onReorderSlide(1) }))
                    )
                )
            ),
            RibbonDeckGroup(
                name = "Font",
                slots = listOf(
                    RibbonDeckSlot.DualRow(
                        topRow = listOf(
                            RibbonCellControl.TextCombo(
                                label = selectedElement?.fontFamily?.take(10) ?: "Font",
                                widthDp = 82.dp,
                                enabled = hasSel,
                                bubbleTitle = "Slide Font",
                                bubbleOptions = fonts.map { f ->
                                    BubbleOption(f, selected = selectedElement?.fontFamily == f) {
                                        cb.onMutateElement { it.copy(fontFamily = f) }
                                    }
                                }
                            ),
                            RibbonCellControl.IconBtn(RibbonAction("A+", glyph = "A+", enabled = hasSel) {
                                cb.onMutateElement { it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(54f)) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("A-", glyph = "A-", enabled = hasSel) {
                                cb.onMutateElement { it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(8f)) }
                            })
                        ),
                        bottomRow = listOf(
                            RibbonCellControl.IconBtn(RibbonAction("Bold", Icons.Default.FormatBold, active = selectedElement?.bold == true, enabled = hasSel) {
                                cb.onMutateElement { it.copy(bold = !it.bold) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Italic", Icons.Default.FormatItalic, active = selectedElement?.italic == true, enabled = hasSel) {
                                cb.onMutateElement { it.copy(italic = !it.italic) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Under", Icons.Default.FormatUnderlined, active = selectedElement?.underline == true, enabled = hasSel) {
                                cb.onMutateElement { it.copy(underline = !it.underline) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Strike", Icons.Default.FormatStrikethrough, active = selectedElement?.strikethrough == true, enabled = hasSel) {
                                cb.onMutateElement { it.copy(strikethrough = !it.strikethrough) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Color", Icons.Default.FormatColorFill, enabled = hasSel) { cb.onOpenColors() }),
                            RibbonCellControl.IconBtn(RibbonAction("Shadow", Icons.Default.Layers, active = selectedElement?.shadowEnabled == true, enabled = hasSel) {
                                cb.onMutateElement { it.copy(shadowEnabled = !it.shadowEnabled) }
                            })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                name = "Paragraph",
                slots = listOf(
                    RibbonDeckSlot.DualRow(
                        topRow = listOf(
                            RibbonCellControl.IconBtn(RibbonAction("Bullets", Icons.AutoMirrored.Filled.FormatListBulleted, enabled = hasSel) {
                                cb.onMutateElement { el ->
                                    val lines = el.text.lines()
                                    val allBulleted = lines.all { it.trimStart().startsWith("• ") || it.isBlank() }
                                    val updated = if (allBulleted) lines.joinToString("\n") { it.removePrefix("• ") }
                                    else lines.joinToString("\n") { if (it.isBlank() || it.startsWith("• ")) it else "• $it" }
                                    el.copy(text = updated)
                                }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Lock", if (selectedElement?.locked == true) Icons.Default.Lock else Icons.Default.LockOpen, active = selectedElement?.locked == true, enabled = hasSel) {
                                cb.onMutateElement { it.copy(locked = !it.locked) }
                            })
                        ),
                        bottomRow = listOf(
                            RibbonCellControl.IconBtn(RibbonAction("Left", Icons.AutoMirrored.Filled.FormatAlignLeft, active = selectedElement?.align == HorizontalAlign.LEFT, enabled = hasSel) {
                                cb.onMutateElement { it.copy(align = HorizontalAlign.LEFT) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Center", Icons.Default.FormatAlignCenter, active = selectedElement?.align == HorizontalAlign.CENTER, enabled = hasSel) {
                                cb.onMutateElement { it.copy(align = HorizontalAlign.CENTER) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Right", Icons.AutoMirrored.Filled.FormatAlignRight, active = selectedElement?.align == HorizontalAlign.RIGHT, enabled = hasSel) {
                                cb.onMutateElement { it.copy(align = HorizontalAlign.RIGHT) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Front", Icons.Default.FlipToFront, enabled = hasSel) {
                                selectedElement?.let { el -> cb.onMutateSlide { s -> s.copy(elements = s.elements.filterNot { it.id == el.id } + el) } }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Back", Icons.Default.FlipToBack, enabled = hasSel) {
                                selectedElement?.let { el -> cb.onMutateSlide { s -> s.copy(elements = listOf(el) + s.elements.filterNot { it.id == el.id }) } }
                            })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                name = "Arrange",
                slots = listOf(
                    RibbonDeckSlot.DualRow(
                        topRow = listOf(
                            RibbonCellControl.IconBtn(RibbonAction("Rot-15", Icons.AutoMirrored.Filled.RotateLeft, enabled = hasSel) {
                                cb.onMutateElement { it.copy(rotationDeg = (it.rotationDeg - 15f + 360f) % 360f) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Rot+15", Icons.AutoMirrored.Filled.RotateRight, enabled = hasSel) {
                                cb.onMutateElement { it.copy(rotationDeg = (it.rotationDeg + 15f) % 360f) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Flip H", Icons.Default.Flip, active = selectedElement?.flipH == true, enabled = hasSel) {
                                cb.onMutateElement { it.copy(flipH = !it.flipH) }
                            }),
                            RibbonCellControl.IconBtn(RibbonAction("Flip V", Icons.Default.SwapVert, active = selectedElement?.flipV == true, enabled = hasSel) {
                                cb.onMutateElement { it.copy(flipV = !it.flipV) }
                            })
                        ),
                        bottomRow = listOf(
                            RibbonCellControl.IconBtn(RibbonAction("Align L", Icons.AutoMirrored.Filled.AlignHorizontalLeft, enabled = hasSel) { cb.onMutateElement { it.copy(x = 0.04f) } }),
                            RibbonCellControl.IconBtn(RibbonAction("Center H", Icons.Default.AlignHorizontalCenter, enabled = hasSel) { cb.onMutateElement { it.copy(x = (1f - it.width) / 2f) } }),
                            RibbonCellControl.IconBtn(RibbonAction("Align R", Icons.AutoMirrored.Filled.AlignHorizontalRight, enabled = hasSel) { cb.onMutateElement { it.copy(x = (0.96f - it.width).coerceAtLeast(0f)) } }),
                            RibbonCellControl.IconBtn(RibbonAction("Center V", Icons.Default.AlignVerticalCenter, enabled = hasSel) { cb.onMutateElement { it.copy(y = (1f - it.height) / 2f) } })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                name = "Assistant",
                slots = listOf(
                    RibbonDeckSlot.Hero(RibbonAction("AI Slides", Icons.Default.AutoAwesome) { cb.onOpenAiCopilot() })
                )
            )
        )

        "Insert" -> listOf(
            RibbonDeckGroup(
                name = "Text & Media",
                slots = listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Text Box", Icons.Default.TextFields) {
                        cb.onAddElement(SlideElement(kind = SlideElementKind.TEXT, x = 0.14f, y = 0.36f, width = 0.72f, height = 0.20f, text = "New Text Box", fontSizeSp = 18f, textColorHex = theme.titleHex))
                    }),
                    RibbonDeckSlot.Hero(RibbonAction("Image", Icons.Default.Image) { cb.onPickImage() }),
                    RibbonDeckSlot.Hero(RibbonAction("Table", Icons.Default.TableChart) {
                        cb.onAddElement(SlideElement(kind = SlideElementKind.TABLE, x = 0.10f, y = 0.28f, width = 0.80f, height = 0.45f, textColorHex = theme.bodyHex, tableRows = listOf(listOf("Metric", "Q3", "Q4"), listOf("Users", "42K", "68K"), listOf("Growth", "+24%", "+62%"))))
                    }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("WordArt", Icons.Default.Title) {
                                cb.onAddElement(SlideElement(kind = SlideElementKind.TEXT, isWordArt = true, bold = true, shadowEnabled = true, align = HorizontalAlign.CENTER, x = 0.10f, y = 0.28f, width = 0.80f, height = 0.24f, text = "SHREE IMPACT", fontSizeSp = 28f, textColorHex = theme.titleHex))
                            }),
                            RibbonCellControl.MiniAction(RibbonAction("Footer", Icons.Default.Subtitles) { cb.onOpenHeaderFooter() })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                name = "Charts",
                slots = listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Bar", Icons.Default.BarChart) { cb.onInsertChart(ChartKind.BAR) }),
                    RibbonDeckSlot.Hero(RibbonAction("Line", Icons.AutoMirrored.Filled.ShowChart) { cb.onInsertChart(ChartKind.LINE) }),
                    RibbonDeckSlot.Hero(RibbonAction("Pie", Icons.Default.PieChart) { cb.onInsertChart(ChartKind.PIE) })
                )
            ),
            RibbonDeckGroup(
                name = "SmartArt",
                slots = listOf(
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Flow Art", Icons.Default.AccountTree) { cb.onInsertSmartArt("PROCESS") }),
                            RibbonCellControl.MiniAction(RibbonAction("KPI Art", Icons.Default.ViewCarousel) { cb.onInsertSmartArt("KPI") }),
                            RibbonCellControl.MiniAction(RibbonAction("Org Art", Icons.Default.Hub) { cb.onInsertSmartArt("ORG") })
                        )
                    ),
                    RibbonDeckSlot.Hero(RibbonAction("Compare", Icons.AutoMirrored.Filled.CompareArrows) { cb.onInsertSmartArt("COMPARE") })
                )
            ),
            RibbonDeckGroup(
                name = "Shapes",
                slots = ShapeKind.entries.chunked(2).map { pair ->
                    RibbonDeckSlot.DualRow(
                        topRow = listOf(shapeControl(pair[0], theme, cb)),
                        bottomRow = if (pair.size > 1) listOf(shapeControl(pair[1], theme, cb)) else emptyList()
                    )
                }
            )
        )

        "Design" -> listOf(
            RibbonDeckGroup(
                name = "Themes",
                slots = SlideThemes.ALL.chunked(2).map { pair ->
                    RibbonDeckSlot.DualRow(
                        topRow = listOf(
                            RibbonCellControl.MiniAction(
                                RibbonAction(
                                    label = pair[0].name.substringBefore(" "),
                                    colorDot = OfficeTokens.parseHexColor(pair[0].accentHex, OfficeTokens.SlideOrange),
                                    active = deck.themeId == pair[0].id
                                ) { cb.onUpdateDeck { it.copy(themeId = pair[0].id) } }
                            )
                        ),
                        bottomRow = if (pair.size > 1) listOf(
                            RibbonCellControl.MiniAction(
                                RibbonAction(
                                    label = pair[1].name.substringBefore(" "),
                                    colorDot = OfficeTokens.parseHexColor(pair[1].accentHex, OfficeTokens.SlideOrange),
                                    active = deck.themeId == pair[1].id
                                ) { cb.onUpdateDeck { it.copy(themeId = pair[1].id) } }
                            )
                        ) else emptyList()
                    )
                }
            ),
            RibbonDeckGroup(
                name = "Customize",
                slots = listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Background", Icons.Default.Gradient) { cb.onOpenSlideBg() }),
                    RibbonDeckSlot.Hero(
                        RibbonAction(
                            label = deck.aspectRatio.label,
                            icon = Icons.Default.Crop169,
                            bubbleTitle = "Slide Size",
                            bubbleOptions = SlideAspectRatio.entries.map { ar ->
                                BubbleOption(ar.label, icon = if (ar == SlideAspectRatio.WIDE_16_9) Icons.Default.Crop169 else Icons.Default.CropDin, selected = deck.aspectRatio == ar) {
                                    cb.onUpdateDeck { it.copy(aspectRatio = ar) }
                                }
                            }
                        )
                    ),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Guides", Icons.Default.GridOn, active = showGridGuides) { cb.onToggleGuides() }),
                            RibbonCellControl.MiniAction(RibbonAction("Slide #", Icons.Default.Numbers, active = currentSlide.showSlideNumber) { cb.onMutateSlide { it.copy(showSlideNumber = !it.showSlideNumber) } }),
                            RibbonCellControl.MiniAction(RibbonAction("Footer", Icons.Default.Subtitles, active = deck.footerText.isNotBlank() || deck.showDateFooter) { cb.onOpenHeaderFooter() })
                        )
                    )
                )
            )
        )

        else -> listOf(
            RibbonDeckGroup(
                name = "Slideshow",
                slots = listOf(
                    RibbonDeckSlot.Hero(RibbonAction("From Start", Icons.Default.PlayCircle) { cb.onPresentFromStart() }),
                    RibbonDeckSlot.Hero(RibbonAction("Current", Icons.Default.PlayArrow) { cb.onPresentCurrent() }),
                    RibbonDeckSlot.Hero(RibbonAction("Auto 5s", Icons.Default.SlowMotionVideo) { cb.onPresentAuto() })
                )
            ),
            RibbonDeckGroup(
                name = "Review & View",
                slots = listOf(
                    RibbonDeckSlot.Hero(RibbonAction("Sorter", Icons.Default.GridView) { cb.onOpenSorter() }),
                    RibbonDeckSlot.TripleList(
                        listOf(
                            RibbonCellControl.MiniAction(RibbonAction("Notes", Icons.AutoMirrored.Filled.SpeakerNotes, active = currentSlide.speakerNotes.isNotBlank()) { cb.onOpenNotes() }),
                            RibbonCellControl.MiniAction(RibbonAction("Find/Rep", Icons.Default.FindReplace, active = showInlineFind) { cb.onOpenFind() }),
                            RibbonCellControl.MiniAction(RibbonAction(if (currentSlide.isHidden) "Unhide" else "Hide", if (currentSlide.isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff, active = currentSlide.isHidden) {
                                cb.onMutateSlide { it.copy(isHidden = !it.isHidden) }
                            })
                        )
                    )
                )
            ),
            RibbonDeckGroup(
                name = "Transitions",
                slots = listOf(
                    RibbonDeckSlot.Hero(
                        RibbonAction(
                            label = currentSlide.transition.label,
                            icon = Icons.Default.AutoAwesomeMotion,
                            bubbleTitle = "Transition",
                            bubbleOptions = SlideTransition.entries.map { tr ->
                                BubbleOption(tr.label, icon = Icons.Default.AutoAwesomeMotion, selected = currentSlide.transition == tr) {
                                    cb.onMutateSlide { it.copy(transition = tr) }
                                }
                            }
                        )
                    ),
                    RibbonDeckSlot.Hero(RibbonAction("Apply All", Icons.Default.DoneAll) { cb.onApplyTransitionAll() })
                )
            )
        )
    }
}

private fun shapeControl(sk: ShapeKind, theme: SlideThemePreset, cb: SlidesRibbonCallbacks): RibbonCellControl {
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
    return RibbonCellControl.MiniAction(
        RibbonAction(sk.label, glyph = glyph) {
            cb.onAddElement(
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
        }
    )
}
