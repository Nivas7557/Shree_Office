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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.OfficeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Desktop MS Word processor with Clipboard, Styles, Superscript/Subscript, Hyperlinks, Symbols, Auto-TOC,
// Track Changes, Word Count, Ruler, Formatting Marks, Reading Mode, Zoom, Tables, Format Painter & Glossy Roll-Up Ribbons
@Composable
fun DocsEditorScreen(
    tab: OpenTab,
    openTabs: List<OpenTab>,
    onGoHome: () -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onCloseOpenTab: (String) -> Unit,
    onQuickCreateTab: (OfficeFileType) -> Unit,
    onUpdateDoc: (recordUndo: Boolean, transform: (DocDocument) -> DocDocument) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onExportClick: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val doc = tab.docDocument ?: DocDocument()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedBlockId by remember(tab.tabId) { mutableStateOf(doc.blocks.firstOrNull()?.id) }
    var ribbonTabIndex by remember { mutableIntStateOf(0) }
    var rollupMenuOpen by remember { mutableStateOf(false) }
    var copiedStyle by remember { mutableStateOf<TextFormatStyle?>(null) }
    var copiedBlock by remember { mutableStateOf<DocBlock?>(null) }

    // View modes (MS Word View ribbon)
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var showRuler by remember { mutableStateOf(false) }
    var showFormattingMarks by remember { mutableStateOf(false) }
    var readingMode by remember { mutableStateOf(false) }

    // Active dialog toggles
    var showTableDialog by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showFindDialog by remember { mutableStateOf(false) }
    var showPageSetupDialog by remember { mutableStateOf(false) }
    var showCommentsDialog by remember { mutableStateOf(false) }
    var showOutlineDialog by remember { mutableStateOf(false) }
    var showHyperlinkDialog by remember { mutableStateOf(false) }
    var showSymbolsDialog by remember { mutableStateOf(false) }
    var showWordCountDialog by remember { mutableStateOf(false) }
    var showTrackChangesDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for inserting images directly into the document
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val newBlock = DocBlock(type = DocBlockType.IMAGE, imageUri = uri.toString(), text = "Image caption")
            onUpdateDoc(true) { d ->
                val idx = d.blocks.indexOfFirst { it.id == selectedBlockId }.let { if (it < 0) d.blocks.size else it + 1 }
                val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Inserted image block") else d.revisions
                d.copy(blocks = d.blocks.toMutableList().apply { add(idx, newBlock) }, revisions = nextRevs)
            }
            selectedBlockId = newBlock.id
        }
    }

    // Fast zero-Regex live word, character, and reading-time statistics (zero GC churn while typing)
    val docStats = remember(doc.blocks) {
        var words = 0
        var chars = 0
        fun countText(s: String) {
            chars += s.length
            var inWord = false
            for (ch in s) {
                if (ch.isWhitespace()) {
                    inWord = false
                } else if (!inWord) {
                    words++
                    inWord = true
                }
            }
        }
        doc.blocks.forEach { b ->
            if (b.type == DocBlockType.TABLE) {
                b.tableRows.forEach { row -> row.forEach { cell -> countText(cell) } }
            } else {
                countText(b.text)
            }
        }
        val readMin = ((words + 199) / 200).coerceAtLeast(1)
        Triple(words, chars, readMin)
    }

    val activeBlock = doc.blocks.find { it.id == selectedBlockId } ?: doc.blocks.firstOrNull()

    // Helper: updates the currently selected block's properties and optionally logs a Track Changes entry
    fun mutateSelectedBlock(recordUndo: Boolean = true, revNote: String? = null, transform: (DocBlock) -> DocBlock) {
        val targetId = activeBlock?.id ?: return
        onUpdateDoc(recordUndo) { d ->
            val nextRevs = if (d.trackChangesEnabled && revNote != null) d.revisions + DocRevision(summary = revNote) else d.revisions
            d.copy(
                blocks = d.blocks.map { if (it.id == targetId) transform(it) else it },
                revisions = nextRevs
            )
        }
    }

    // Helper: inserts a new block right after the currently selected block
    fun insertBlockAfterSelected(newBlock: DocBlock, revNote: String? = null) {
        onUpdateDoc(true) { d ->
            val idx = d.blocks.indexOfFirst { it.id == activeBlock?.id }.let { if (it < 0) d.blocks.size else it + 1 }
            val nextRevs = if (d.trackChangesEnabled && revNote != null) d.revisions + DocRevision(summary = revNote) else d.revisions
            d.copy(blocks = d.blocks.toMutableList().apply { add(idx, newBlock) }, revisions = nextRevs)
        }
        selectedBlockId = newBlock.id
    }

    // Helper: generates an automatic Table of Contents block from all Title and Heading blocks
    fun insertAutoTableOfContents() {
        val headings = doc.blocks.filter {
            it.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3) &&
                it.text.isNotBlank()
        }
        val tocLines = if (headings.isEmpty()) {
            "Table of Contents\n(Add Heading 1 / Heading 2 blocks to auto-populate)"
        } else {
            "TABLE OF CONTENTS\n" + headings.mapIndexed { idx, h ->
                val indent = when (h.type) {
                    DocBlockType.HEADING_2 -> "   • "
                    DocBlockType.HEADING_3 -> "      ◦ "
                    else -> "${idx + 1}. "
                }
                "$indent${h.text}"
            }.joinToString("\n")
        }
        val tocBlock = DocBlock(
            type = DocBlockType.TOC,
            text = tocLines,
            style = TextFormatStyle(fontSizeSp = 13f, lineSpacing = 1.5f)
        )
        onUpdateDoc(true) { d ->
            val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Generated Table of Contents") else d.revisions
            d.copy(blocks = listOf(tocBlock) + d.blocks, revisions = nextRevs)
        }
        selectedBlockId = tocBlock.id
        scope.launch { listState.animateScrollToItem(0) }
    }

    // Paper canvas palette resolved from PageSetup.paperTheme
    val (paperBg, paperInk) = when (doc.pageSetup.paperTheme) {
        PaperTheme.CRISP -> OfficeTokens.PaperCrisp to Color(0xFF0F172A)
        PaperTheme.SEPIA -> OfficeTokens.PaperSepia to Color(0xFF2C1E14)
        PaperTheme.DARK -> OfficeTokens.PaperDark to Color(0xFFF1F5F9)
        PaperTheme.SLATE -> OfficeTokens.PaperSlate to Color(0xFFE2E8F0)
    }

    // Authentic MS Word Desktop Ribbon Titles
    val wordTabs = remember {
        listOf(
            "Home" to Icons.Default.FormatShapes,
            "Insert" to Icons.Default.AddBox,
            "Layout" to Icons.Default.DashboardCustomize,
            "Review" to Icons.Default.RateReview,
            "View" to Icons.Default.Visibility
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Editor Header with live stats, Undo/Redo, TTS Read Aloud, Save & Export
        EditorTopActionBar(
            title = tab.fileEntry.title,
            subtitle = "${docStats.first} words • ${doc.pageSetup.paperSize}" +
                (if (doc.trackChangesEnabled) " • Tracking" else "") +
                (if (readingMode) " • Read Mode" else " • ${(zoomScale * 100).toInt()}%"),
            accentColor = OfficeTokens.DocBlue,
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            onSave = onSave,
            onExport = onExportClick,
            extraActionIcon = if (readingMode) Icons.Default.Edit else Icons.AutoMirrored.Filled.VolumeUp,
            extraActionDesc = if (readingMode) "Exit Reading Mode" else "Read Document Aloud",
            onExtraAction = {
                if (readingMode) readingMode = false
                else {
                    val speechText = doc.blocks.joinToString(". ") { it.text }.ifBlank { "Document is empty" }
                    onSpeak(speechText)
                }
            }
        )

        // Optional MS Word Horizontal Ruler Bar
        if (showRuler) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = doc.pageSetup.margin.dpValue.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                for (inch in 0..6) {
                    Text(
                        text = "$inch\"",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Full-height document canvas with WPS bottom-left Window Switcher & MS Word glossy roll-up submenus
        OverlayThumbRibbonHost(
            modifier = Modifier.weight(1f),
            tabs = wordTabs,
            selectedTabIndex = ribbonTabIndex,
            isMenuOpen = rollupMenuOpen,
            accentColor = OfficeTokens.DocBlue,
            openTabs = openTabs,
            activeTabId = tab.tabId,
            onGoHome = onGoHome,
            onSelectOpenTab = onSelectOpenTab,
            onCloseOpenTab = onCloseOpenTab,
            onQuickCreateTab = onQuickCreateTab,
            onSelectTab = { idx -> ribbonTabIndex = idx; rollupMenuOpen = true },
            onDismissMenu = { rollupMenuOpen = false },
            mainCanvas = {
                // Document Paper Canvas (stays 100% stable — never shrinks when submenus hover over it)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(paperBg)
                        .border(
                            width = if (doc.pageSetup.showPageBorder) 2.dp else 1.dp,
                            color = if (doc.pageSetup.showPageBorder) OfficeTokens.DocBlue.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp)
                        )
                ) {
                    if (doc.pageSetup.watermarkText.isNotBlank()) {
                        Text(
                            text = doc.pageSetup.watermarkText.uppercase(Locale.US),
                            fontSize = 42.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = paperInk.copy(alpha = 0.06f),
                            modifier = Modifier.align(Alignment.Center).rotate(-28f)
                        )
                    }

                    // Precompute continuous numbering for NUMBERED list blocks
                    val numberedOrdinals = remember(doc.blocks) {
                        val map = mutableMapOf<String, Int>()
                        var counter = 0
                        doc.blocks.forEach { b ->
                            if (b.type == DocBlockType.NUMBERED) {
                                counter++
                                map[b.id] = counter
                            } else {
                                counter = 0
                            }
                        }
                        map
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(doc.pageSetup.margin.dpValue.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (doc.pageSetup.headerText.isNotBlank()) {
                            item(key = "doc_header") {
                                Text(
                                    text = doc.pageSetup.headerText,
                                    fontSize = 10.sp,
                                    color = paperInk.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                                )
                            }
                        }

                        itemsIndexed(doc.blocks, key = { _, b -> b.id }) { index, block ->
                            val isSelected = !readingMode && block.id == activeBlock?.id
                            val blockCommentsCount = doc.comments.count { it.blockId == block.id && !it.resolved }

                            DocBlockRenderer(
                                block = block,
                                numberedOrdinal = numberedOrdinals[block.id] ?: (index + 1),
                                isSelected = isSelected,
                                readingMode = readingMode,
                                zoomScale = zoomScale,
                                showFormattingMarks = showFormattingMarks,
                                paperInk = paperInk,
                                commentCount = blockCommentsCount,
                                onSelect = {
                                    if (readingMode) return@DocBlockRenderer
                                    if (copiedStyle != null) {
                                        val paintStyle = copiedStyle!!
                                        onUpdateDoc(true) { d ->
                                            d.copy(blocks = d.blocks.map { if (it.id == block.id) it.copy(style = paintStyle) else it })
                                        }
                                        copiedStyle = null
                                        Toast.makeText(context, "Format applied", Toast.LENGTH_SHORT).show()
                                    }
                                    selectedBlockId = block.id
                                },
                                onOpenLink = { url ->
                                    runCatching { uriHandler.openUri(url) }
                                        .onFailure { Toast.makeText(context, "Invalid link: $url", Toast.LENGTH_SHORT).show() }
                                },
                                onTextChange = { newText ->
                                    onUpdateDoc(false) { d ->
                                        d.copy(blocks = d.blocks.map { if (it.id == block.id) it.copy(text = newText) else it })
                                    }
                                },
                                onToggleCheck = {
                                    onUpdateDoc(true) { d ->
                                        d.copy(blocks = d.blocks.map { if (it.id == block.id) it.copy(checked = !it.checked) else it })
                                    }
                                },
                                onTableCellChange = { r, c, value ->
                                    onUpdateDoc(false) { d ->
                                        d.copy(blocks = d.blocks.map { b ->
                                            if (b.id == block.id) {
                                                val nextRows = b.tableRows.mapIndexed { ri, row ->
                                                    if (ri == r) row.mapIndexed { ci, cell -> if (ci == c) value else cell } else row
                                                }
                                                b.copy(tableRows = nextRows)
                                            } else b
                                        })
                                    }
                                },
                                onAddTableRow = {
                                    onUpdateDoc(true) { d ->
                                        d.copy(blocks = d.blocks.map { b ->
                                            if (b.id == block.id) {
                                                val cols = b.tableRows.firstOrNull()?.size ?: 3
                                                b.copy(tableRows = b.tableRows + listOf(List(cols) { "" }))
                                            } else b
                                        })
                                    }
                                },
                                onAddTableCol = {
                                    onUpdateDoc(true) { d ->
                                        d.copy(blocks = d.blocks.map { b ->
                                            if (b.id == block.id) {
                                                b.copy(tableRows = b.tableRows.map { it + "" })
                                            } else b
                                        })
                                    }
                                },
                                onMoveUp = {
                                    if (index > 0) {
                                        onUpdateDoc(true) { d ->
                                            val list = d.blocks.toMutableList()
                                            val moved = list.removeAt(index)
                                            list.add(index - 1, moved)
                                            d.copy(blocks = list)
                                        }
                                    }
                                },
                                onMoveDown = {
                                    if (index < doc.blocks.lastIndex) {
                                        onUpdateDoc(true) { d ->
                                            val list = d.blocks.toMutableList()
                                            val moved = list.removeAt(index)
                                            list.add(index + 1, moved)
                                            d.copy(blocks = list)
                                        }
                                    }
                                },
                                onDelete = {
                                    if (doc.blocks.size > 1) {
                                        onUpdateDoc(true) { d ->
                                            val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Deleted ${block.type.label} block") else d.revisions
                                            d.copy(blocks = d.blocks.filterNot { it.id == block.id }, revisions = nextRevs)
                                        }
                                    }
                                }
                            )
                        }

                        if (!readingMode) {
                            item(key = "add_para_footer") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { insertBlockAfterSelected(DocBlock(type = DocBlockType.PARAGRAPH, text = "")) }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Paragraph", tint = OfficeTokens.DocBlue, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tap to add paragraph...", color = paperInk.copy(alpha = 0.45f), fontSize = 13.sp)
                                }
                            }
                        }

                        if (doc.pageSetup.footerText.isNotBlank() || doc.pageSetup.showPageNumbers) {
                            item(key = "doc_footer") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(doc.pageSetup.footerText, fontSize = 10.sp, color = paperInk.copy(alpha = 0.45f))
                                    if (doc.pageSetup.showPageNumbers) {
                                        Text("Page 1 • ${doc.pageSetup.paperSize}", fontSize = 10.sp, color = paperInk.copy(alpha = 0.45f))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            rollupMenuContent = {
                val style = activeBlock?.style ?: TextFormatStyle()
                when (ribbonTabIndex) {
                    0 -> {
                        // HOME ROLL-UP SUBMENU: Clipboard, Font, Styles, Paragraph
                        SubmenuSectionLabel("Clipboard & Painter")
                        SubmenuGrid {
                            SubmenuTile("Cut", Icons.Default.ContentCut, OfficeTokens.DocBlue) {
                                activeBlock?.let { blk ->
                                    copiedBlock = blk
                                    clipboard.setText(AnnotatedString(blk.text))
                                    if (doc.blocks.size > 1) {
                                        onUpdateDoc(true) { d -> d.copy(blocks = d.blocks.filterNot { it.id == blk.id }) }
                                    } else {
                                        mutateSelectedBlock { it.copy(text = "") }
                                    }
                                    Toast.makeText(context, "Block cut", Toast.LENGTH_SHORT).show()
                                }
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Copy", Icons.Default.ContentCopy, OfficeTokens.DocBlue) {
                                activeBlock?.let { blk ->
                                    copiedBlock = blk
                                    clipboard.setText(AnnotatedString(blk.text))
                                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                }
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Paste", Icons.Default.ContentPaste, OfficeTokens.DocBlue) {
                                val pasted = copiedBlock?.copy(id = newUid("blk"))
                                    ?: clipboard.getText()?.text?.let { DocBlock(type = DocBlockType.PARAGRAPH, text = it) }
                                if (pasted != null) insertBlockAfterSelected(pasted, "Pasted block")
                                rollupMenuOpen = false
                            }
                            SubmenuTile(
                                label = if (copiedStyle != null) "Painter On" else "Painter",
                                icon = Icons.Default.FormatPaint,
                                accent = OfficeTokens.DocBlue,
                                active = copiedStyle != null
                            ) {
                                copiedStyle = if (copiedStyle == null) activeBlock?.style else null
                                Toast.makeText(context, if (copiedStyle != null) "Tap any block to paste format" else "Format Painter off", Toast.LENGTH_SHORT).show()
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Clear Fmt", Icons.Default.FormatClear, OfficeTokens.DocBlue) {
                                mutateSelectedBlock(revNote = "Cleared formatting") { it.copy(type = DocBlockType.PARAGRAPH, style = TextFormatStyle()) }
                            }
                        }

                        SubmenuSectionLabel("Font & Effects")
                        SubmenuGrid {
                            val fonts = listOf("Jakarta", "Merriweather", "JetBrains")
                            SubmenuTile(label = style.fontFamily, icon = Icons.Default.FontDownload, accent = OfficeTokens.DocBlue) {
                                val next = fonts[(fonts.indexOf(style.fontFamily) + 1) % fonts.size]
                                mutateSelectedBlock(revNote = "Font changed to $next") { it.copy(style = it.style.copy(fontFamily = next)) }
                            }
                            SubmenuTile("A+", accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(fontSizeSp = (it.style.fontSizeSp + 2f).coerceAtMost(40f))) }
                            }
                            SubmenuTile("A-", accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(fontSizeSp = (it.style.fontSizeSp - 2f).coerceAtLeast(10f))) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatBold, "Bold", style.bold, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(bold = !it.style.bold)) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatItalic, "Italic", style.italic, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(italic = !it.style.italic)) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatUnderlined, "Underline", style.underline, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(underline = !it.style.underline)) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatStrikethrough, "Strike", style.strikethrough, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(strikethrough = !it.style.strikethrough)) }
                            }
                            SubmenuTile("x²", accent = OfficeTokens.DocBlue, active = style.superscript) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(superscript = !it.style.superscript, subscript = false)) }
                            }
                            SubmenuTile("x₂", accent = OfficeTokens.DocBlue, active = style.subscript) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(subscript = !it.style.subscript, superscript = false)) }
                            }
                            SubmenuTile(
                                label = "Colors",
                                icon = Icons.Default.FormatColorText,
                                accent = OfficeTokens.DocBlue,
                                colorDot = OfficeTokens.parseHexColor(style.textColorHex, Color.Transparent)
                            ) { rollupMenuOpen = false; showColorDialog = true }
                        }

                        SubmenuSectionLabel("MS Word Styles Gallery")
                        SubmenuGrid {
                            SubmenuTile("Title", active = activeBlock?.type == DocBlockType.TITLE, accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock(revNote = "Applied Title style") { it.copy(type = DocBlockType.TITLE, style = it.style.copy(fontSizeSp = 24f, bold = true)) }
                            }
                            SubmenuTile("Subtitle", active = activeBlock?.type == DocBlockType.SUBTITLE, accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(type = DocBlockType.SUBTITLE, style = it.style.copy(fontSizeSp = 16f, italic = true)) }
                            }
                            SubmenuTile("H1", active = activeBlock?.type == DocBlockType.HEADING_1, accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock(revNote = "Applied Heading 1") { it.copy(type = DocBlockType.HEADING_1, style = it.style.copy(fontSizeSp = 20f, bold = true)) }
                            }
                            SubmenuTile("H2", active = activeBlock?.type == DocBlockType.HEADING_2, accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(type = DocBlockType.HEADING_2, style = it.style.copy(fontSizeSp = 17.5f, bold = true)) }
                            }
                            SubmenuTile("H3", active = activeBlock?.type == DocBlockType.HEADING_3, accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(type = DocBlockType.HEADING_3, style = it.style.copy(fontSizeSp = 15.5f, bold = true)) }
                            }
                            SubmenuTile("Normal", active = activeBlock?.type == DocBlockType.PARAGRAPH, accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(type = DocBlockType.PARAGRAPH, style = it.style.copy(fontSizeSp = 15f, bold = false, italic = false)) }
                            }
                        }

                        SubmenuSectionLabel("Paragraph, Lists & Borders")
                        SubmenuGrid {
                            RibbonToggleBtn(Icons.AutoMirrored.Filled.FormatAlignLeft, "Left", style.align == HorizontalAlign.LEFT, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(align = HorizontalAlign.LEFT)) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatAlignCenter, "Center", style.align == HorizontalAlign.CENTER, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(align = HorizontalAlign.CENTER)) }
                            }
                            RibbonToggleBtn(Icons.AutoMirrored.Filled.FormatAlignRight, "Right", style.align == HorizontalAlign.RIGHT, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(align = HorizontalAlign.RIGHT)) }
                            }
                            RibbonToggleBtn(Icons.Default.FormatAlignJustify, "Justify", style.align == HorizontalAlign.JUSTIFY, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(align = HorizontalAlign.JUSTIFY)) }
                            }
                            SubmenuTile("Bullet", Icons.AutoMirrored.Filled.FormatListBulleted, OfficeTokens.DocBlue, active = activeBlock?.type == DocBlockType.BULLET) {
                                mutateSelectedBlock { it.copy(type = if (it.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET) }
                            }
                            SubmenuTile("1. List", accent = OfficeTokens.DocBlue, active = activeBlock?.type == DocBlockType.NUMBERED) {
                                mutateSelectedBlock { it.copy(type = if (it.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED) }
                            }
                            SubmenuTile("Check", Icons.Default.CheckBox, OfficeTokens.DocBlue, active = activeBlock?.type == DocBlockType.CHECKLIST) {
                                mutateSelectedBlock { it.copy(type = if (it.type == DocBlockType.CHECKLIST) DocBlockType.PARAGRAPH else DocBlockType.CHECKLIST) }
                            }
                            RibbonToggleBtn(Icons.AutoMirrored.Filled.FormatIndentDecrease, "Outdent", false, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(indentLevel = (it.style.indentLevel - 1).coerceAtLeast(0))) }
                            }
                            RibbonToggleBtn(Icons.AutoMirrored.Filled.FormatIndentIncrease, "Indent", false, OfficeTokens.DocBlue) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(indentLevel = (it.style.indentLevel + 1).coerceAtMost(4))) }
                            }
                            SubmenuTile("Box Border", Icons.Default.BorderOuter, OfficeTokens.DocBlue, active = style.paragraphBorder) {
                                mutateSelectedBlock { it.copy(style = it.style.copy(paragraphBorder = !it.style.paragraphBorder)) }
                            }
                        }
                    }
                    1 -> {
                        // INSERT ROLL-UP SUBMENU
                        SubmenuSectionLabel("Pages, Tables & Media")
                        SubmenuGrid {
                            SubmenuTile("Paragraph", Icons.Default.Notes, OfficeTokens.DocBlue) {
                                insertBlockAfterSelected(DocBlock(type = DocBlockType.PARAGRAPH, text = ""), "Added paragraph")
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Table", Icons.Default.TableChart, OfficeTokens.DocBlue) { rollupMenuOpen = false; showTableDialog = true }
                            SubmenuTile("Image", Icons.Default.Image, OfficeTokens.DocBlue) {
                                rollupMenuOpen = false
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            SubmenuTile("Page Break", Icons.Default.InsertPageBreak, OfficeTokens.DocBlue) {
                                insertBlockAfterSelected(DocBlock(type = DocBlockType.PAGE_BREAK), "Inserted page break")
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Divider", Icons.Default.HorizontalRule, OfficeTokens.DocBlue) {
                                insertBlockAfterSelected(DocBlock(type = DocBlockType.DIVIDER))
                                rollupMenuOpen = false
                            }
                        }

                        SubmenuSectionLabel("Links, References & Symbols")
                        SubmenuGrid {
                            SubmenuTile("Hyperlink", Icons.Default.Link, OfficeTokens.DocBlue, active = !activeBlock?.hyperlinkUrl.isNullOrBlank()) {
                                rollupMenuOpen = false; showHyperlinkDialog = true
                            }
                            SubmenuTile("Symbol Ω", Icons.Default.Functions, OfficeTokens.DocBlue) {
                                rollupMenuOpen = false; showSymbolsDialog = true
                            }
                            SubmenuTile("Auto TOC", Icons.Default.Toc, OfficeTokens.DocBlue) {
                                insertAutoTableOfContents(); rollupMenuOpen = false
                            }
                            SubmenuTile("Footnote", Icons.Default.Notes, OfficeTokens.DocBlue) {
                                insertBlockAfterSelected(
                                    DocBlock(type = DocBlockType.FOOTNOTE, text = "¹ Reference note...", style = TextFormatStyle(fontSizeSp = 12f, italic = true)),
                                    "Added footnote"
                                )
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Quote", Icons.Default.FormatQuote, OfficeTokens.DocBlue) {
                                insertBlockAfterSelected(DocBlock(type = DocBlockType.QUOTE, text = "Enter quote...", style = TextFormatStyle(italic = true)))
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Callout", Icons.Default.Info, OfficeTokens.DocBlue) {
                                insertBlockAfterSelected(DocBlock(type = DocBlockType.CALLOUT, text = "Important note..."))
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Date & Time", Icons.Default.CalendarToday, OfficeTokens.DocBlue) {
                                val dStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                                mutateSelectedBlock { it.copy(text = if (it.text.isEmpty()) dStr else "${it.text} $dStr") }
                                rollupMenuOpen = false
                            }
                            SubmenuTile("Comment", Icons.Default.AddComment, OfficeTokens.DocBlue) { rollupMenuOpen = false; showCommentsDialog = true }
                        }
                    }
                    2 -> {
                        // LAYOUT ROLL-UP SUBMENU
                        SubmenuSectionLabel("Page Setup & Orientation")
                        SubmenuGrid {
                            SubmenuTile("Size: ${doc.pageSetup.paperSize}", Icons.Default.AspectRatio, OfficeTokens.DocBlue) {
                                val sizes = listOf("A4", "Letter", "Legal")
                                val next = sizes[(sizes.indexOf(doc.pageSetup.paperSize) + 1) % sizes.size]
                                onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(paperSize = next)) }
                            }
                            SubmenuTile(
                                label = if (doc.pageSetup.isLandscape) "Landscape" else "Portrait",
                                icon = Icons.Default.ScreenRotation,
                                accent = OfficeTokens.DocBlue,
                                active = doc.pageSetup.isLandscape
                            ) {
                                onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(isLandscape = !it.pageSetup.isLandscape)) }
                            }
                            SubmenuTile("Margin: ${doc.pageSetup.margin.label}", Icons.Default.Padding, OfficeTokens.DocBlue) {
                                val next = PageMarginPreset.entries[(doc.pageSetup.margin.ordinal + 1) % PageMarginPreset.entries.size]
                                onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(margin = next)) }
                            }
                            val spacings = listOf(1.15f, 1.4f, 1.75f, 2.0f)
                            SubmenuTile("Line ${style.lineSpacing}x", Icons.Default.FormatLineSpacing, OfficeTokens.DocBlue) {
                                val next = spacings[(spacings.indexOfFirst { s -> s >= style.lineSpacing }.coerceAtLeast(0) + 1) % spacings.size]
                                mutateSelectedBlock { it.copy(style = it.style.copy(lineSpacing = next)) }
                            }
                        }
                        SubmenuSectionLabel("Page Background & Borders")
                        SubmenuGrid {
                            SubmenuTile("Paper: ${doc.pageSetup.paperTheme.label}", Icons.Default.Palette, OfficeTokens.DocBlue) {
                                val next = PaperTheme.entries[(doc.pageSetup.paperTheme.ordinal + 1) % PaperTheme.entries.size]
                                onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(paperTheme = next)) }
                            }
                            SubmenuTile("Page Border", Icons.Default.BorderAll, OfficeTokens.DocBlue, active = doc.pageSetup.showPageBorder) {
                                onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showPageBorder = !it.pageSetup.showPageBorder)) }
                            }
                            SubmenuTile("Header / Watermark", Icons.Default.Tune, OfficeTokens.DocBlue) { rollupMenuOpen = false; showPageSetupDialog = true }
                        }
                    }
                    3 -> {
                        // REVIEW ROLL-UP SUBMENU
                        SubmenuSectionLabel("Proofing, Tracking & Comments")
                        SubmenuGrid {
                            SubmenuTile("Word Count", Icons.Default.Analytics, OfficeTokens.DocBlue) { rollupMenuOpen = false; showWordCountDialog = true }
                            SubmenuTile("Find & Replace", Icons.Default.FindReplace, OfficeTokens.DocBlue) { rollupMenuOpen = false; showFindDialog = true }
                            SubmenuTile(
                                label = if (doc.trackChangesEnabled) "Tracking On (${doc.revisions.size})" else "Track Changes",
                                icon = Icons.Default.History,
                                accent = OfficeTokens.DocBlue,
                                active = doc.trackChangesEnabled
                            ) { rollupMenuOpen = false; showTrackChangesDialog = true }
                            SubmenuTile("Comments (${doc.comments.size})", Icons.Default.Comment, OfficeTokens.DocBlue) { rollupMenuOpen = false; showCommentsDialog = true }
                            SubmenuTile("Read Aloud", Icons.AutoMirrored.Filled.VolumeUp, OfficeTokens.DocBlue) {
                                rollupMenuOpen = false
                                onSpeak(doc.blocks.joinToString(". ") { it.text }.ifBlank { "Document is empty" })
                            }
                        }
                        SubmenuSectionLabel("Change Case")
                        SubmenuGrid {
                            SubmenuTile("UPPER", accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock(revNote = "Changed to UPPERCASE") { it.copy(text = it.text.uppercase(Locale.getDefault())) }
                            }
                            SubmenuTile("lower", accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock(revNote = "Changed to lowercase") { it.copy(text = it.text.lowercase(Locale.getDefault())) }
                            }
                            SubmenuTile("Title Case", accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock(revNote = "Changed to Title Case") { blk ->
                                    blk.copy(text = blk.text.split(" ").joinToString(" ") { w ->
                                        w.replaceFirstChar { c -> if (c.isLowerCase()) c.titlecase(Locale.getDefault()) else c.toString() }
                                    })
                                }
                            }
                            SubmenuTile("Sentence case", accent = OfficeTokens.DocBlue) {
                                mutateSelectedBlock { blk ->
                                    val lower = blk.text.lowercase(Locale.getDefault())
                                    blk.copy(text = lower.replaceFirstChar { c -> c.titlecase(Locale.getDefault()) })
                                }
                            }
                        }
                    }
                    else -> {
                        // VIEW ROLL-UP SUBMENU
                        SubmenuSectionLabel("Views, Zoom & Guides")
                        SubmenuGrid {
                            SubmenuTile("Reading Mode", Icons.Default.MenuBook, OfficeTokens.DocBlue, active = readingMode) {
                                readingMode = !readingMode; rollupMenuOpen = false
                            }
                            SubmenuTile("Outline", Icons.Default.Toc, OfficeTokens.DocBlue) { rollupMenuOpen = false; showOutlineDialog = true }
                            SubmenuTile("Ruler", Icons.Default.Straighten, OfficeTokens.DocBlue, active = showRuler) { showRuler = !showRuler }
                            SubmenuTile("Marks ¶", Icons.Default.FormatTextdirectionLToR, OfficeTokens.DocBlue, active = showFormattingMarks) {
                                showFormattingMarks = !showFormattingMarks
                            }
                            SubmenuTile(
                                label = "Zoom ${(zoomScale * 100).toInt()}%",
                                icon = Icons.Default.ZoomIn,
                                accent = OfficeTokens.DocBlue
                            ) {
                                zoomScale = when {
                                    zoomScale < 0.95f -> 1.0f
                                    zoomScale < 1.10f -> 1.15f
                                    zoomScale < 1.25f -> 1.30f
                                    else -> 0.85f
                                }
                            }
                            SubmenuTile(
                                label = if (doc.pageSetup.showPageNumbers) "Page # On" else "Page # Off",
                                icon = Icons.Default.FormatListNumbered,
                                accent = OfficeTokens.DocBlue,
                                active = doc.pageSetup.showPageNumbers
                            ) {
                                onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showPageNumbers = !it.pageSetup.showPageNumbers)) }
                            }
                        }
                    }
                }
            }
        )
    }

    // Sub-dialogs
    if (showTableDialog) {
        DocInsertTableDialog(
            onDismiss = { showTableDialog = false },
            onInsert = { rows, cols ->
                val tableData = List(rows) { r ->
                    List(cols) { c -> if (r == 0) "Header ${c + 1}" else "" }
                }
                insertBlockAfterSelected(DocBlock(type = DocBlockType.TABLE, tableRows = tableData), "Inserted ${rows}x$cols table")
            }
        )
    }

    if (showColorDialog && activeBlock != null) {
        DocColorPickerDialog(
            currentTextHex = activeBlock.style.textColorHex,
            currentHighlightHex = activeBlock.style.highlightColorHex,
            onDismiss = { showColorDialog = false },
            onApply = { txtHex, hlHex ->
                mutateSelectedBlock(revNote = "Updated text colors") { it.copy(style = it.style.copy(textColorHex = txtHex, highlightColorHex = hlHex)) }
            }
        )
    }

    if (showFindDialog) {
        DocFindReplaceDialog(
            doc = doc,
            onDismiss = { showFindDialog = false },
            onReplaceAll = { find, replace, matchCase ->
                val regex = Regex(Regex.escape(find), if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
                onUpdateDoc(true) { d ->
                    val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Replaced \"$find\" with \"$replace\"") else d.revisions
                    d.copy(
                        blocks = d.blocks.map { blk ->
                            if (blk.type == DocBlockType.TABLE) {
                                blk.copy(tableRows = blk.tableRows.map { row -> row.map { cell -> regex.replace(cell, replace) } })
                            } else {
                                blk.copy(text = regex.replace(blk.text, replace))
                            }
                        },
                        revisions = nextRevs
                    )
                }
            }
        )
    }

    if (showPageSetupDialog) {
        DocPageSetupDialog(
            setup = doc.pageSetup,
            onDismiss = { showPageSetupDialog = false },
            onSave = { nextSetup -> onUpdateDoc(true) { it.copy(pageSetup = nextSetup) } }
        )
    }

    if (showHyperlinkDialog && activeBlock != null) {
        DocHyperlinkDialog(
            currentUrl = activeBlock.hyperlinkUrl.orEmpty(),
            onDismiss = { showHyperlinkDialog = false },
            onSave = { url -> mutateSelectedBlock(revNote = if (url != null) "Attached link" else "Removed link") { it.copy(hyperlinkUrl = url) } }
        )
    }

    if (showSymbolsDialog) {
        DocSymbolsDialog(
            onDismiss = { showSymbolsDialog = false },
            onInsertSymbol = { sym -> mutateSelectedBlock { it.copy(text = it.text + sym) } }
        )
    }

    if (showWordCountDialog) {
        DocWordCountDialog(doc = doc, onDismiss = { showWordCountDialog = false })
    }

    if (showTrackChangesDialog) {
        DocTrackChangesDialog(
            enabled = doc.trackChangesEnabled,
            revisions = doc.revisions,
            onToggleEnabled = { onUpdateDoc(false) { it.copy(trackChangesEnabled = !it.trackChangesEnabled) } },
            onAcceptAll = { onUpdateDoc(true) { it.copy(revisions = emptyList()) } },
            onDismiss = { showTrackChangesDialog = false }
        )
    }

    if (showCommentsDialog) {
        DocCommentsDialog(
            comments = doc.comments,
            activeBlockId = activeBlock?.id,
            onDismiss = { showCommentsDialog = false },
            onAddComment = { blkId, msg ->
                onUpdateDoc(true) { it.copy(comments = it.comments + DocComment(blockId = blkId, message = msg)) }
            },
            onToggleResolve = { cid ->
                onUpdateDoc(true) { d -> d.copy(comments = d.comments.map { if (it.id == cid) it.copy(resolved = !it.resolved) else it }) }
            },
            onDeleteComment = { cid ->
                onUpdateDoc(true) { d -> d.copy(comments = d.comments.filterNot { it.id == cid }) }
            }
        )
    }

    if (showOutlineDialog) {
        DocOutlineDialog(
            blocks = doc.blocks,
            onDismiss = { showOutlineDialog = false },
            onJumpToBlock = { id ->
                selectedBlockId = id
                val idx = doc.blocks.indexOfFirst { it.id == id }
                if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
            }
        )
    }
}

// Renders an individual rich document block (Text, Heading, List, Checklist, Table, Quote, Callout, TOC, Footnote, Image, Divider, Page Break)
@Composable
private fun DocBlockRenderer(
    block: DocBlock,
    numberedOrdinal: Int,
    isSelected: Boolean,
    readingMode: Boolean,
    zoomScale: Float,
    showFormattingMarks: Boolean,
    paperInk: Color,
    commentCount: Int,
    onSelect: () -> Unit,
    onOpenLink: (String) -> Unit,
    onTextChange: (String) -> Unit,
    onToggleCheck: () -> Unit,
    onTableCellChange: (row: Int, col: Int, value: String) -> Unit,
    onAddTableRow: () -> Unit,
    onAddTableCol: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val indentDp = (block.style.indentLevel * 18).dp
    val selectionBorder = when {
        isSelected -> OfficeTokens.DocBlue.copy(alpha = 0.55f)
        block.style.paragraphBorder -> paperInk.copy(alpha = 0.35f)
        else -> Color.Transparent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, selectionBorder, RoundedCornerShape(8.dp))
            .clickable(enabled = !readingMode, onClick = onSelect)
            .padding(4.dp)
    ) {
        // Mini block action bar when selected in edit mode
        if (isSelected) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = block.type.label + if (commentCount > 0) " • $commentCount note" else "",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = OfficeTokens.DocBlue
                )
                Row {
                    if (block.type == DocBlockType.TABLE) {
                        Text(
                            "+Row",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = OfficeTokens.SheetGreen,
                            modifier = Modifier.clickable(onClick = onAddTableRow).padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Text(
                            "+Col",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = OfficeTokens.SheetGreen,
                            modifier = Modifier.clickable(onClick = onAddTableCol).padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        "↑",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = paperInk.copy(alpha = 0.65f),
                        modifier = Modifier.clickable(onClick = onMoveUp).padding(horizontal = 5.dp)
                    )
                    Text(
                        "↓",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = paperInk.copy(alpha = 0.65f),
                        modifier = Modifier.clickable(onClick = onMoveDown).padding(horizontal = 5.dp)
                    )
                    Text(
                        "×",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfficeTokens.DangerRed,
                        modifier = Modifier.clickable(onClick = onDelete).padding(horizontal = 6.dp)
                    )
                }
            }
        }

        when (block.type) {
            DocBlockType.DIVIDER -> {
                HorizontalDivider(
                    color = paperInk.copy(alpha = 0.25f),
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            DocBlockType.PAGE_BREAK -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = OfficeTokens.DocBlue.copy(alpha = 0.4f))
                    Text(" PAGE BREAK ", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DocBlue)
                    HorizontalDivider(modifier = Modifier.weight(1f), color = OfficeTokens.DocBlue.copy(alpha = 0.4f))
                }
            }
            DocBlockType.IMAGE -> {
                if (!block.imageUri.isNullOrBlank()) {
                    AsyncImage(
                        model = block.imageUri,
                        contentDescription = block.text,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                BasicTextField(
                    value = block.text,
                    onValueChange = onTextChange,
                    readOnly = readingMode,
                    textStyle = TextStyle(color = paperInk.copy(alpha = 0.7f), fontSize = (12f * zoomScale).sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(OfficeTokens.DocBlue),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
            }
            DocBlockType.TABLE -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .border(1.dp, paperInk.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                ) {
                    block.tableRows.forEachIndexed { rIdx, row ->
                        Row {
                            row.forEachIndexed { cIdx, cellVal ->
                                val isHeader = rIdx == 0 && block.tableHeaderStyled
                                Box(
                                    modifier = Modifier
                                        .width((104f * zoomScale).dp)
                                        .background(if (isHeader) OfficeTokens.DocBlue.copy(alpha = 0.14f) else Color.Transparent)
                                        .border(0.5.dp, paperInk.copy(alpha = 0.2f))
                                        .padding(6.dp)
                                ) {
                                    BasicTextField(
                                        value = cellVal,
                                        onValueChange = { onTableCellChange(rIdx, cIdx, it) },
                                        readOnly = readingMode,
                                        textStyle = TextStyle(
                                            color = paperInk,
                                            fontSize = (12f * zoomScale).sp,
                                            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        cursorBrush = SolidColor(OfficeTokens.DocBlue),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val resolvedColor = OfficeTokens.parseHexColor(block.style.textColorHex, paperInk)
                val highlightBg = OfficeTokens.parseHexColor(block.style.highlightColorHex, Color.Transparent)
                val baseSize = when (block.type) {
                    DocBlockType.TITLE -> block.style.fontSizeSp.coerceAtLeast(22f)
                    DocBlockType.HEADING_1 -> block.style.fontSizeSp.coerceAtLeast(19f)
                    DocBlockType.HEADING_2 -> block.style.fontSizeSp.coerceAtLeast(16.5f)
                    DocBlockType.HEADING_3 -> block.style.fontSizeSp.coerceAtLeast(15f)
                    DocBlockType.FOOTNOTE -> block.style.fontSizeSp.coerceAtMost(12.5f)
                    else -> block.style.fontSizeSp
                }
                val fontSize = (if (block.style.superscript || block.style.subscript) baseSize * 0.78f else baseSize) * zoomScale
                val decorations = buildList {
                    if (block.style.underline) add(TextDecoration.Underline)
                    if (block.style.strikethrough || (block.type == DocBlockType.CHECKLIST && block.checked)) add(TextDecoration.LineThrough)
                }
                val containerBg = when (block.type) {
                    DocBlockType.CALLOUT -> OfficeTokens.DocBlue.copy(alpha = 0.10f)
                    DocBlockType.TOC -> OfficeTokens.DocBlue.copy(alpha = 0.08f)
                    DocBlockType.QUOTE, DocBlockType.FOOTNOTE -> paperInk.copy(alpha = 0.04f)
                    else -> Color.Transparent
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(containerBg)
                        .padding(
                            horizontal = if (block.type in listOf(DocBlockType.CALLOUT, DocBlockType.QUOTE, DocBlockType.TOC, DocBlockType.FOOTNOTE)) 10.dp else 2.dp,
                            vertical = if (block.type in listOf(DocBlockType.CALLOUT, DocBlockType.QUOTE, DocBlockType.TOC, DocBlockType.FOOTNOTE)) 8.dp else 2.dp
                        ),
                    verticalAlignment = Alignment.Top
                ) {
                    when (block.type) {
                        DocBlockType.BULLET -> Text("•  ", color = OfficeTokens.DocBlue, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
                        DocBlockType.NUMBERED -> Text("$numberedOrdinal. ", color = OfficeTokens.DocBlue, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
                        DocBlockType.CHECKLIST -> {
                            Icon(
                                imageVector = if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = "Toggle checklist item",
                                tint = if (block.checked) OfficeTokens.SheetGreen else paperInk.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(20.dp)
                                    .clickable(onClick = onToggleCheck)
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        DocBlockType.QUOTE -> {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .background(OfficeTokens.DocBlue)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        else -> Unit
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        BasicTextField(
                            value = block.text,
                            onValueChange = onTextChange,
                            readOnly = readingMode,
                            cursorBrush = SolidColor(OfficeTokens.DocBlue),
                            textStyle = TextStyle(
                                color = resolvedColor,
                                background = highlightBg,
                                fontFamily = OfficeTokens.resolveFontFamily(block.style.fontFamily),
                                fontSize = fontSize.sp,
                                lineHeight = (fontSize * block.style.lineSpacing).sp,
                                fontWeight = if (block.style.bold || block.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2)) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (block.style.italic || block.type == DocBlockType.SUBTITLE || block.type == DocBlockType.FOOTNOTE) FontStyle.Italic else FontStyle.Normal,
                                textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
                                baselineShift = when {
                                    block.style.superscript -> BaselineShift.Superscript
                                    block.style.subscript -> BaselineShift.Subscript
                                    else -> BaselineShift.None
                                },
                                textAlign = when (block.style.align) {
                                    HorizontalAlign.CENTER -> TextAlign.Center
                                    HorizontalAlign.RIGHT -> TextAlign.End
                                    HorizontalAlign.JUSTIFY -> TextAlign.Justify
                                    HorizontalAlign.LEFT -> TextAlign.Start
                                }
                            ),
                            decorationBox = { inner ->
                                Box {
                                    if (block.text.isEmpty() && !readingMode) {
                                        Text(
                                            text = "Type ${block.type.label.lowercase()}...",
                                            color = paperInk.copy(alpha = 0.35f),
                                            fontSize = fontSize.sp
                                        )
                                    }
                                    inner()
                                    if (showFormattingMarks) {
                                        Text(
                                            text = "¶",
                                            color = OfficeTokens.DocBlue.copy(alpha = 0.45f),
                                            fontSize = 11.sp,
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Clickable hyperlink pill if a URL is attached to this block
                        if (!block.hyperlinkUrl.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(OfficeTokens.DocBlue.copy(alpha = 0.12f))
                                    .clickable { onOpenLink(block.hyperlinkUrl) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Link, contentDescription = "Open Link", tint = OfficeTokens.DocBlue, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = block.hyperlinkUrl,
                                    color = OfficeTokens.DocBlue,
                                    fontSize = 11.sp,
                                    textDecoration = TextDecoration.Underline,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
