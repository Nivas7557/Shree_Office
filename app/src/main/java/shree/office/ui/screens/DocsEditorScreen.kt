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
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Desktop MS Word processor with Dynamic 4-to-8 Col Glossy Roll-Up Ribbons, Multi-Column Pages,
// Line Numbers, Drop Cap, Equations, Cover Pages, Signature Lines, Bookmarks, Proofing Scanner,
// Full Table Controls, Track Changes, Auto-TOC, Hyperlinks, Symbols, Ruler, Zoom & Reading Mode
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
    onSaveCopy: () -> Unit,
    onExportFormat: (String) -> Unit,
    onSavePdfToDevice: () -> Unit,
    onRenameTab: (String) -> Unit,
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
    var ribbonTabIndex by remember { mutableIntStateOf(1) } // 0 = File, 1 = Home
    var rollupMenuOpen by remember { mutableStateOf(false) }
    var copiedStyle by remember { mutableStateOf<TextFormatStyle?>(null) }
    var copiedBlock by remember { mutableStateOf<DocBlock?>(null) }

    // View modes (MS Word 2021 View ribbon)
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var showRuler by remember { mutableStateOf(false) }
    var showFormattingMarks by remember { mutableStateOf(false) }
    var readingMode by remember { mutableStateOf(false) }
    var focusMode by remember { mutableStateOf(false) }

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
    var showEquationDialog by remember { mutableStateOf(false) }
    var showCoverPageDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showProofingDialog by remember { mutableStateOf(false) }
    var showStyleSetDialog by remember { mutableStateOf(false) }
    var showQuickPartsDialog by remember { mutableStateOf(false) }
    var showCitationDialog by remember { mutableStateOf(false) }
    var showReadabilityDialog by remember { mutableStateOf(false) }
    var showDocPropertiesDialog by remember { mutableStateOf(false) }
    var showRenameDocDialog by remember { mutableStateOf(false) }
    var renameDocDraft by remember { mutableStateOf("") }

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

    // Fast zero-Regex live word, character, and reading-time statistics
    val docStats = remember(doc.blocks) {
        var words = 0
        var chars = 0
        fun countText(s: String) {
            chars += s.length
            var inWord = false
            for (ch in s) {
                if (ch.isWhitespace()) inWord = false
                else if (!inWord) { words++; inWord = true }
            }
        }
        doc.blocks.forEach { b ->
            if (b.type == DocBlockType.TABLE) b.tableRows.forEach { row -> row.forEach { countText(it) } }
            else countText(b.text)
        }
        Triple(words, chars, ((words + 199) / 200).coerceAtLeast(1))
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
        val tocBlock = DocBlock(type = DocBlockType.TOC, text = tocLines, style = TextFormatStyle(fontSizeSp = 13f, lineSpacing = 1.5f))
        onUpdateDoc(true) { d ->
            val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Generated Table of Contents") else d.revisions
            d.copy(blocks = listOf(tocBlock) + d.blocks, revisions = nextRevs)
        }
        selectedBlockId = tocBlock.id
        scope.launch { listState.animateScrollToItem(0) }
    }

    // Runs automated proofing corrections across all text blocks (double spaces, repeated words, common typos, capitalization)
    fun autoFixProofingIssues() {
        val typoMap = mapOf(
            "teh" to "the", "recieve" to "receive", "seperate" to "separate", "occured" to "occurred",
            "definately" to "definitely", "untill" to "until", "wich" to "which", "thier" to "their",
            "adress" to "address", "acheive" to "achieve", "goverment" to "government", "calender" to "calendar"
        )
        val repeatedRegex = Regex("\\b(\\w+)\\s+\\1\\b", RegexOption.IGNORE_CASE)
        onUpdateDoc(true) { d ->
            val cleaned = d.blocks.map { blk ->
                if (blk.type == DocBlockType.TABLE || blk.text.isBlank()) blk
                else {
                    var t = blk.text.replace(Regex(" {2,}"), " ")
                    t = repeatedRegex.replace(t, "$1")
                    typoMap.forEach { (bad, good) ->
                        t = Regex("\\b$bad\\b", RegexOption.IGNORE_CASE).replace(t, good)
                    }
                    if (blk.type == DocBlockType.PARAGRAPH && t.isNotEmpty() && t.first().isLowerCase()) {
                        t = t.replaceFirstChar { it.titlecase(Locale.getDefault()) }
                    }
                    blk.copy(text = t)
                }
            }
            val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Applied Proofing Auto-Fix") else d.revisions
            d.copy(blocks = cleaned, revisions = nextRevs)
        }
        Toast.makeText(context, "Proofing fixes applied", Toast.LENGTH_SHORT).show()
    }

    // Applies Word 2021 Smart Typography (curly quotes, em-dashes, clean extra spacing) across the document
    fun applySmartTypography() {
        onUpdateDoc(true) { d ->
            val updated = d.blocks.map { blk ->
                if (blk.type == DocBlockType.TABLE || blk.type == DocBlockType.CODE_BLOCK || blk.text.isBlank()) blk
                else {
                    var t = blk.text.replace("--", "—").replace("...", "…").replace(Regex(" {2,}"), " ")
                    var openQuote = true
                    val sb = StringBuilder()
                    for (ch in t) {
                        if (ch == '"') {
                            sb.append(if (openQuote) '“' else '”')
                            openQuote = !openQuote
                        } else sb.append(ch)
                    }
                    blk.copy(text = sb.toString())
                }
            }
            val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Applied Smart Typography") else d.revisions
            d.copy(blocks = updated, revisions = nextRevs)
        }
        Toast.makeText(context, "Smart Typography applied", Toast.LENGTH_SHORT).show()
    }

    // Paper canvas palette resolved from PageSetup.paperTheme
    val (paperBg, paperInk) = when (doc.pageSetup.paperTheme) {
        PaperTheme.CRISP -> OfficeTokens.PaperCrisp to Color(0xFF0F172A)
        PaperTheme.SEPIA -> OfficeTokens.PaperSepia to Color(0xFF2C1E14)
        PaperTheme.DARK -> OfficeTokens.PaperDark to Color(0xFFF1F5F9)
        PaperTheme.SLATE -> OfficeTokens.PaperSlate to Color(0xFFE2E8F0)
    }

    // Authentic MS Word 2021 Desktop Ribbon Titles (starting with File Backstage)
    val wordTabs = remember {
        listOf(
            "File" to Icons.Default.FolderOpen,
            "Home" to Icons.Default.FormatShapes,
            "Insert" to Icons.Default.AddBox,
            "Layout" to Icons.Default.DashboardCustomize,
            "Review" to Icons.Default.RateReview,
            "View" to Icons.Default.Visibility
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Collapsible Editor Header (hidden in Word 2021 Focus Mode for distraction-free writing)
        androidx.compose.animation.AnimatedVisibility(
            visible = !focusMode,
            enter = MotionTokens.dockEnter(),
            exit = MotionTokens.dockExit()
        ) {
            EditorTopActionBar(
                title = tab.fileEntry.title,
                subtitle = "${docStats.first} words • ${doc.pageSetup.paperSize}" +
                    (if (doc.pageSetup.columnCount > 1) " • ${doc.pageSetup.columnCount} Col" else "") +
                    (if (doc.trackChangesEnabled) " • Track" else "") +
                    (if (readingMode) " • Read" else " • ${(zoomScale * 100).toInt()}%"),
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
        }
        if (focusMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${docStats.first} words • Focus Mode", fontSize = 11.sp, color = OfficeTokens.DocBlue, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { focusMode = false }) { Text("Exit Focus") }
            }
        }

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
                    Text("$inch\"", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Full-height document canvas with WPS Window Switcher & Dynamic 4-to-8 Col MS Word Roll-Up Ribbons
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
            canUndo = tab.undoStack.isNotEmpty(),
            canRedo = tab.redoStack.isNotEmpty(),
            onUndo = onUndo,
            onRedo = onRedo,
            mainCanvas = {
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
                            if (b.type == DocBlockType.NUMBERED) { counter++; map[b.id] = counter }
                            else counter = 0
                        }
                        map
                    }

                    // Group blocks into visual rows when Multi-Column layout (2 or 3 columns) is active
                    val colCount = doc.pageSetup.columnCount.coerceIn(1, 3)
                    val visualRows = remember(doc.blocks, colCount) {
                        if (colCount == 1) doc.blocks.mapIndexed { i, b -> listOf(i to b) }
                        else {
                            val out = mutableListOf<List<Pair<Int, DocBlock>>>()
                            val buf = mutableListOf<Pair<Int, DocBlock>>()
                            doc.blocks.forEachIndexed { idx, blk ->
                                val fullWidth = blk.type in listOf(
                                    DocBlockType.TITLE, DocBlockType.SUBTITLE, DocBlockType.TABLE,
                                    DocBlockType.PAGE_BREAK, DocBlockType.DIVIDER, DocBlockType.TOC, DocBlockType.IMAGE
                                )
                                if (fullWidth) {
                                    if (buf.isNotEmpty()) { out.add(buf.toList()); buf.clear() }
                                    out.add(listOf(idx to blk))
                                } else {
                                    buf.add(idx to blk)
                                    if (buf.size == colCount) { out.add(buf.toList()); buf.clear() }
                                }
                            }
                            if (buf.isNotEmpty()) out.add(buf.toList())
                            out
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(doc.pageSetup.margin.dpValue.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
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

                        itemsIndexed(visualRows, key = { _, row -> row.first().second.id }) { _, rowPairs ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                rowPairs.forEach { (index, block) ->
                                    val isSelected = !readingMode && block.id == activeBlock?.id
                                    val blockCommentsCount = doc.comments.count { it.blockId == block.id && !it.resolved }

                                    Box(modifier = Modifier.weight(1f)) {
                                        DocBlockRenderer(
                                            block = block,
                                            lineNumber = if (doc.pageSetup.showLineNumbers) index + 1 else null,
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
                                            onRemoveTableRow = {
                                                onUpdateDoc(true) { d ->
                                                    d.copy(blocks = d.blocks.map { b ->
                                                        if (b.id == block.id && b.tableRows.size > 1) b.copy(tableRows = b.tableRows.dropLast(1)) else b
                                                    })
                                                }
                                            },
                                            onAddTableCol = {
                                                onUpdateDoc(true) { d ->
                                                    d.copy(blocks = d.blocks.map { b ->
                                                        if (b.id == block.id) b.copy(tableRows = b.tableRows.map { it + "" }) else b
                                                    })
                                                }
                                            },
                                            onRemoveTableCol = {
                                                onUpdateDoc(true) { d ->
                                                    d.copy(blocks = d.blocks.map { b ->
                                                        if (b.id == block.id && (b.tableRows.firstOrNull()?.size ?: 0) > 1) {
                                                            b.copy(tableRows = b.tableRows.map { it.dropLast(1) })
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
                                                        val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Deleted ${block.type.label}") else d.revisions
                                                        d.copy(blocks = d.blocks.filterNot { it.id == block.id }, revisions = nextRevs)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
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
                        // FILE BACKSTAGE: Save, Save Copy, Export/Save PDF, DOCX, Rename, Info & Close
                        FileBackstageRibbonContent(
                            tab = tab,
                            accentColor = OfficeTokens.DocBlue,
                            liveStatsSummary = "${docStats.first} words • ${doc.blocks.size} blocks • ${doc.pageSetup.paperSize}",
                            onSave = { onSave(); rollupMenuOpen = false },
                            onSaveCopy = { onSaveCopy(); rollupMenuOpen = false },
                            onExportPdfShare = { rollupMenuOpen = false; onExportFormat("PDF") },
                            onSavePdfToDevice = { rollupMenuOpen = false; onSavePdfToDevice() },
                            onExportNative = { rollupMenuOpen = false; onExportFormat("DOCX") },
                            onOpenExportDialog = { rollupMenuOpen = false; onExportClick() },
                            onRenameClick = { renameDocDraft = tab.fileEntry.title; rollupMenuOpen = false; showRenameDocDialog = true },
                            onPropertiesClick = { rollupMenuOpen = false; showDocPropertiesDialog = true },
                            onNewSameType = { rollupMenuOpen = false; onQuickCreateTab(OfficeFileType.DOC) },
                            onCloseTab = { rollupMenuOpen = false; onCloseOpenTab(tab.tabId) }
                        )
                    }
                    1 -> {
                        // HOME: Dynamic up-to-8-column MS Word 2021 Ribbon (Clipboard, Font, Paragraph, Styles)
                        SubmenuSectionLabel("Clipboard & Font")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.DocBlue,
                            items = listOf(
                                RibbonAction("Cut", Icons.Default.ContentCut) {
                                    activeBlock?.let { blk ->
                                        copiedBlock = blk; clipboard.setText(AnnotatedString(blk.text))
                                        if (doc.blocks.size > 1) onUpdateDoc(true) { d -> d.copy(blocks = d.blocks.filterNot { it.id == blk.id }) }
                                        else mutateSelectedBlock { it.copy(text = "") }
                                        Toast.makeText(context, "Block cut", Toast.LENGTH_SHORT).show()
                                    }
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Copy", Icons.Default.ContentCopy) {
                                    activeBlock?.let { blk ->
                                        copiedBlock = blk; clipboard.setText(AnnotatedString(blk.text))
                                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                    }
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Paste", Icons.Default.ContentPaste) {
                                    val pasted = copiedBlock?.copy(id = newUid("blk"))
                                        ?: clipboard.getText()?.text?.let { DocBlock(type = DocBlockType.PARAGRAPH, text = it) }
                                    if (pasted != null) insertBlockAfterSelected(pasted, "Pasted block")
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Painter", Icons.Default.FormatPaint, active = copiedStyle != null) {
                                    copiedStyle = if (copiedStyle == null) activeBlock?.style else null
                                    Toast.makeText(context, if (copiedStyle != null) "Tap any block to paint" else "Painter off", Toast.LENGTH_SHORT).show()
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Dup", Icons.Default.LibraryAdd) {
                                    activeBlock?.let { insertBlockAfterSelected(it.copy(id = newUid("blk")), "Duplicated block") }
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Copy All", Icons.Default.SelectAll) {
                                    val full = doc.blocks.joinToString("\n\n") { it.text }
                                    clipboard.setText(AnnotatedString(full))
                                    Toast.makeText(context, "Full document copied", Toast.LENGTH_SHORT).show()
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Clear", Icons.Default.FormatClear) {
                                    mutateSelectedBlock(revNote = "Cleared formatting") { it.copy(type = DocBlockType.PARAGRAPH, style = TextFormatStyle()) }
                                },
                                RibbonAction(style.fontFamily.take(7), Icons.Default.FontDownload) {
                                    val fonts = listOf("Jakarta", "Merriweather", "JetBrains")
                                    val next = fonts[(fonts.indexOf(style.fontFamily) + 1) % fonts.size]
                                    mutateSelectedBlock(revNote = "Font $next") { it.copy(style = it.style.copy(fontFamily = next)) }
                                },
                                RibbonAction("Bold", Icons.Default.FormatBold, active = style.bold) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(bold = !it.style.bold)) }
                                },
                                RibbonAction("Italic", Icons.Default.FormatItalic, active = style.italic) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(italic = !it.style.italic)) }
                                },
                                RibbonAction("Under", Icons.Default.FormatUnderlined, active = style.underline) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(underline = !it.style.underline)) }
                                },
                                RibbonAction("Strike", Icons.Default.FormatStrikethrough, active = style.strikethrough) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(strikethrough = !it.style.strikethrough)) }
                                },
                                RibbonAction("Size +", glyph = "A+") {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(fontSizeSp = (it.style.fontSizeSp + 2f).coerceAtMost(42f))) }
                                },
                                RibbonAction("Size -", glyph = "A-") {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(fontSizeSp = (it.style.fontSizeSp - 2f).coerceAtLeast(10f))) }
                                },
                                RibbonAction("Super", glyph = "x²", active = style.superscript) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(superscript = !it.style.superscript, subscript = false)) }
                                },
                                RibbonAction("Sub", glyph = "x₂", active = style.subscript) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(subscript = !it.style.subscript, superscript = false)) }
                                },
                                RibbonAction("CAPS", glyph = "AA", active = style.allCaps) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(allCaps = !it.style.allCaps)) }
                                },
                                RibbonAction(
                                    label = "Colors",
                                    icon = Icons.Default.FormatColorText,
                                    colorDot = OfficeTokens.parseHexColor(style.textColorHex, Color.Transparent)
                                ) { rollupMenuOpen = false; showColorDialog = true }
                            )
                        )

                        SubmenuSectionLabel("Paragraph, Lists & Sort")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.DocBlue,
                            items = listOf(
                                RibbonAction("Left", Icons.AutoMirrored.Filled.FormatAlignLeft, active = style.align == HorizontalAlign.LEFT) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(align = HorizontalAlign.LEFT)) }
                                },
                                RibbonAction("Center", Icons.Default.FormatAlignCenter, active = style.align == HorizontalAlign.CENTER) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(align = HorizontalAlign.CENTER)) }
                                },
                                RibbonAction("Right", Icons.AutoMirrored.Filled.FormatAlignRight, active = style.align == HorizontalAlign.RIGHT) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(align = HorizontalAlign.RIGHT)) }
                                },
                                RibbonAction("Justify", Icons.Default.FormatAlignJustify, active = style.align == HorizontalAlign.JUSTIFY) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(align = HorizontalAlign.JUSTIFY)) }
                                },
                                RibbonAction("Bullet", Icons.AutoMirrored.Filled.FormatListBulleted, active = activeBlock?.type == DocBlockType.BULLET) {
                                    mutateSelectedBlock { it.copy(type = if (it.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET) }
                                },
                                RibbonAction("1. List", Icons.Default.FormatListNumbered, active = activeBlock?.type == DocBlockType.NUMBERED) {
                                    mutateSelectedBlock { it.copy(type = if (it.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED) }
                                },
                                RibbonAction("Check", Icons.Default.CheckBox, active = activeBlock?.type == DocBlockType.CHECKLIST) {
                                    mutateSelectedBlock { it.copy(type = if (it.type == DocBlockType.CHECKLIST) DocBlockType.PARAGRAPH else DocBlockType.CHECKLIST) }
                                },
                                RibbonAction("Outdent", Icons.AutoMirrored.Filled.FormatIndentDecrease) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(indentLevel = (it.style.indentLevel - 1).coerceAtLeast(0))) }
                                },
                                RibbonAction("Indent", Icons.AutoMirrored.Filled.FormatIndentIncrease) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(indentLevel = (it.style.indentLevel + 1).coerceAtMost(4))) }
                                },
                                RibbonAction("Line ${style.lineSpacing}x", Icons.Default.FormatLineSpacing) {
                                    val spacings = listOf(1.15f, 1.4f, 1.75f, 2.0f)
                                    val next = spacings[(spacings.indexOfFirst { s -> s >= style.lineSpacing }.coerceAtLeast(0) + 1) % spacings.size]
                                    mutateSelectedBlock { it.copy(style = it.style.copy(lineSpacing = next)) }
                                },
                                RibbonAction("Spc ${style.spaceAfterDp}", Icons.Default.Expand) {
                                    val next = when (style.spaceAfterDp) { 0 -> 6; 6 -> 14; 14 -> 22; else -> 0 }
                                    mutateSelectedBlock { it.copy(style = it.style.copy(spaceAfterDp = next)) }
                                },
                                RibbonAction("Border", Icons.Default.BorderOuter, active = style.paragraphBorder) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(paragraphBorder = !it.style.paragraphBorder)) }
                                },
                                RibbonAction("Shade", Icons.Default.FormatColorFill, active = style.paragraphShadingHex.isNotBlank()) {
                                    val shades = listOf("", "#DBEAFE", "#DCFCE7", "#FEF9C3", "#F1F5F9")
                                    val next = shades[(shades.indexOf(style.paragraphShadingHex) + 1) % shades.size]
                                    mutateSelectedBlock { it.copy(style = it.style.copy(paragraphShadingHex = next)) }
                                },
                                RibbonAction("1st Ind", Icons.Default.FormatIndentIncrease, active = style.firstLineIndentDp > 0) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(firstLineIndentDp = if (it.style.firstLineIndentDp > 0) 0 else 20)) }
                                },
                                RibbonAction("Track", glyph = "AV", active = style.letterSpacingSp > 0f) {
                                    val next = when {
                                        style.letterSpacingSp < 0.4f -> 0.8f
                                        style.letterSpacingSp < 1.2f -> 1.8f
                                        else -> 0f
                                    }
                                    mutateSelectedBlock { it.copy(style = it.style.copy(letterSpacingSp = next)) }
                                },
                                RibbonAction("Sort A-Z", Icons.Default.SortByAlpha) {
                                    onUpdateDoc(true) { d ->
                                        val sorted = d.blocks.sortedBy { it.text.lowercase(Locale.getDefault()) }
                                        d.copy(blocks = sorted)
                                    }
                                    Toast.makeText(context, "Blocks sorted A→Z", Toast.LENGTH_SHORT).show()
                                }
                            )
                        )

                        SubmenuSectionLabel("Styles Gallery")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.DocBlue,
                            items = listOf(
                                RibbonAction("Normal", glyph = "Aa", active = activeBlock?.type == DocBlockType.PARAGRAPH) {
                                    mutateSelectedBlock { it.copy(type = DocBlockType.PARAGRAPH, style = it.style.copy(fontSizeSp = 15f, bold = false, italic = false)) }
                                },
                                RibbonAction("Title", glyph = "Tt", active = activeBlock?.type == DocBlockType.TITLE) {
                                    mutateSelectedBlock(revNote = "Title style") { it.copy(type = DocBlockType.TITLE, style = it.style.copy(fontSizeSp = 24f, bold = true)) }
                                },
                                RibbonAction("Sub", glyph = "St", active = activeBlock?.type == DocBlockType.SUBTITLE) {
                                    mutateSelectedBlock { it.copy(type = DocBlockType.SUBTITLE, style = it.style.copy(fontSizeSp = 16f, italic = true)) }
                                },
                                RibbonAction("H1", glyph = "H1", active = activeBlock?.type == DocBlockType.HEADING_1) {
                                    mutateSelectedBlock(revNote = "Heading 1") { it.copy(type = DocBlockType.HEADING_1, style = it.style.copy(fontSizeSp = 20f, bold = true)) }
                                },
                                RibbonAction("H2", glyph = "H2", active = activeBlock?.type == DocBlockType.HEADING_2) {
                                    mutateSelectedBlock { it.copy(type = DocBlockType.HEADING_2, style = it.style.copy(fontSizeSp = 17.5f, bold = true)) }
                                },
                                RibbonAction("H3", glyph = "H3", active = activeBlock?.type == DocBlockType.HEADING_3) {
                                    mutateSelectedBlock { it.copy(type = DocBlockType.HEADING_3, style = it.style.copy(fontSizeSp = 15.5f, bold = true)) }
                                },
                                RibbonAction("Quote", Icons.Default.FormatQuote, active = activeBlock?.type == DocBlockType.QUOTE) {
                                    mutateSelectedBlock { it.copy(type = DocBlockType.QUOTE, style = it.style.copy(italic = true)) }
                                },
                                RibbonAction("Code", Icons.Default.Code, active = activeBlock?.type == DocBlockType.CODE_BLOCK) {
                                    mutateSelectedBlock { it.copy(type = DocBlockType.CODE_BLOCK, style = it.style.copy(fontFamily = "JetBrains", fontSizeSp = 13f)) }
                                }
                            )
                        )
                    }
                    2 -> {
                        // INSERT: Dynamic 4-to-8 column grid with ALL MS Word 2021 Desktop Insert tools
                        SubmenuSectionLabel("Pages, Tables, Quick Parts, Media & References")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.DocBlue,
                            items = listOf(
                                RibbonAction("Cover", Icons.Default.AutoStories) { rollupMenuOpen = false; showCoverPageDialog = true },
                                RibbonAction("Break", Icons.Default.InsertPageBreak) {
                                    insertBlockAfterSelected(DocBlock(type = DocBlockType.PAGE_BREAK), "Inserted page break"); rollupMenuOpen = false
                                },
                                RibbonAction("Para", Icons.Default.Notes) {
                                    insertBlockAfterSelected(DocBlock(type = DocBlockType.PARAGRAPH, text = ""), "Added paragraph"); rollupMenuOpen = false
                                },
                                RibbonAction("Text Box", Icons.Default.CheckBoxOutlineBlank) {
                                    insertBlockAfterSelected(
                                        DocBlock(
                                            type = DocBlockType.TEXT_BOX,
                                            text = "Highlighted text box...",
                                            style = TextFormatStyle(paragraphBorder = true, paragraphShadingHex = "#DBEAFE")
                                        ),
                                        "Inserted Text Box"
                                    )
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Quick Prt", Icons.Default.AutoAwesome) { rollupMenuOpen = false; showQuickPartsDialog = true },
                                RibbonAction("Table", Icons.Default.TableChart) { rollupMenuOpen = false; showTableDialog = true },
                                RibbonAction("Image", Icons.Default.Image) {
                                    rollupMenuOpen = false
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                RibbonAction("Equation", Icons.Default.Calculate) { rollupMenuOpen = false; showEquationDialog = true },
                                RibbonAction("Symbol", glyph = "Ω") { rollupMenuOpen = false; showSymbolsDialog = true },
                                RibbonAction("Divider", Icons.Default.HorizontalRule) {
                                    insertBlockAfterSelected(DocBlock(type = DocBlockType.DIVIDER)); rollupMenuOpen = false
                                },
                                RibbonAction("Link", Icons.Default.Link, active = !activeBlock?.hyperlinkUrl.isNullOrBlank()) {
                                    rollupMenuOpen = false; showHyperlinkDialog = true
                                },
                                RibbonAction("Bookmark", Icons.Default.Bookmark, active = !activeBlock?.bookmarkName.isNullOrBlank()) {
                                    rollupMenuOpen = false; showBookmarksDialog = true
                                },
                                RibbonAction("Auto TOC", Icons.Default.Toc) { insertAutoTableOfContents(); rollupMenuOpen = false },
                                RibbonAction("Citation", Icons.Default.MenuBook) { rollupMenuOpen = false; showCitationDialog = true },
                                RibbonAction("Footnote", Icons.Default.Subject) {
                                    insertBlockAfterSelected(
                                        DocBlock(type = DocBlockType.FOOTNOTE, text = "¹ Reference note...", style = TextFormatStyle(fontSizeSp = 12f, italic = true)),
                                        "Added footnote"
                                    ); rollupMenuOpen = false
                                },
                                RibbonAction("Drop Cap", glyph = "D", active = style.dropCap) {
                                    mutateSelectedBlock { it.copy(style = it.style.copy(dropCap = !it.style.dropCap)) }
                                },
                                RibbonAction("Sign Line", Icons.Default.Draw) { rollupMenuOpen = false; showSignatureDialog = true },
                                RibbonAction("Callout", Icons.Default.Info) {
                                    insertBlockAfterSelected(DocBlock(type = DocBlockType.CALLOUT, text = "Key callout note...")); rollupMenuOpen = false
                                },
                                RibbonAction("Date/Time", Icons.Default.CalendarToday) {
                                    val dStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                                    mutateSelectedBlock { it.copy(text = if (it.text.isEmpty()) dStr else "${it.text} $dStr") }
                                    rollupMenuOpen = false
                                },
                                RibbonAction("Comment", Icons.Default.AddComment) { rollupMenuOpen = false; showCommentsDialog = true },
                                RibbonAction("Hdr/Foot", Icons.Default.ViewAgenda) { rollupMenuOpen = false; showPageSetupDialog = true }
                            )
                        )
                    }
                    3 -> {
                        // LAYOUT & DESIGN: Style Sets, Page Setup, Multi-Columns, Line Numbers, Borders & Table Design
                        SubmenuSectionLabel("Design Style Sets, Page Setup & Columns")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.DocBlue,
                            items = listOf(
                                RibbonAction("Style Set", Icons.Default.AutoFixHigh) { rollupMenuOpen = false; showStyleSetDialog = true },
                                RibbonAction(doc.pageSetup.paperSize, Icons.Default.AspectRatio) {
                                    val sizes = listOf("A4", "Letter", "Legal", "A5")
                                    val next = sizes[(sizes.indexOf(doc.pageSetup.paperSize) + 1) % sizes.size]
                                    onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(paperSize = next)) }
                                },
                                RibbonAction(if (doc.pageSetup.isLandscape) "Land" else "Port", Icons.Default.ScreenRotation, active = doc.pageSetup.isLandscape) {
                                    onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(isLandscape = !it.pageSetup.isLandscape)) }
                                },
                                RibbonAction(doc.pageSetup.margin.label, Icons.Default.Padding) {
                                    val next = PageMarginPreset.entries[(doc.pageSetup.margin.ordinal + 1) % PageMarginPreset.entries.size]
                                    onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(margin = next)) }
                                },
                                RibbonAction("${doc.pageSetup.columnCount} Col", Icons.Default.ViewColumn, active = doc.pageSetup.columnCount > 1) {
                                    val nextCols = (doc.pageSetup.columnCount % 3) + 1
                                    onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(columnCount = nextCols)) }
                                },
                                RibbonAction("Line #", Icons.Default.FormatListNumbered, active = doc.pageSetup.showLineNumbers) {
                                    onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showLineNumbers = !it.pageSetup.showLineNumbers)) }
                                },
                                RibbonAction(doc.pageSetup.paperTheme.label.take(6), Icons.Default.Palette) {
                                    val next = PaperTheme.entries[(doc.pageSetup.paperTheme.ordinal + 1) % PaperTheme.entries.size]
                                    onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(paperTheme = next)) }
                                },
                                RibbonAction("Border", Icons.Default.BorderAll, active = doc.pageSetup.showPageBorder) {
                                    onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showPageBorder = !it.pageSetup.showPageBorder)) }
                                },
                                RibbonAction("Watermark", Icons.Default.Tune) { rollupMenuOpen = false; showPageSetupDialog = true }
                            )
                        )
                        if (activeBlock?.type == DocBlockType.TABLE) {
                            SubmenuSectionLabel("Selected Table Design & Layout")
                            SubmenuActionGrid(
                                defaultAccent = OfficeTokens.SheetGreen,
                                items = listOf(
                                    RibbonAction("+ Row", Icons.Default.TableRows) {
                                        mutateSelectedBlock { b ->
                                            val cols = b.tableRows.firstOrNull()?.size ?: 3
                                            b.copy(tableRows = b.tableRows + listOf(List(cols) { "" }))
                                        }
                                    },
                                    RibbonAction("- Row", Icons.Default.DeleteSweep, accent = OfficeTokens.DangerRed) {
                                        mutateSelectedBlock { b -> if (b.tableRows.size > 1) b.copy(tableRows = b.tableRows.dropLast(1)) else b }
                                    },
                                    RibbonAction("+ Col", Icons.Default.ViewColumn) {
                                        mutateSelectedBlock { b -> b.copy(tableRows = b.tableRows.map { it + "" }) }
                                    },
                                    RibbonAction("- Col", Icons.Default.DeleteOutline, accent = OfficeTokens.DangerRed) {
                                        mutateSelectedBlock { b ->
                                            if ((b.tableRows.firstOrNull()?.size ?: 0) > 1) b.copy(tableRows = b.tableRows.map { it.dropLast(1) }) else b
                                        }
                                    },
                                    RibbonAction("Header", Icons.Default.ViewHeadline, active = activeBlock.tableHeaderStyled) {
                                        mutateSelectedBlock { it.copy(tableHeaderStyled = !it.tableHeaderStyled) }
                                    },
                                    RibbonAction("Banded", Icons.Default.ViewStream, active = activeBlock.tableBandedRows) {
                                        mutateSelectedBlock { it.copy(tableBandedRows = !it.tableBandedRows) }
                                    },
                                    RibbonAction("Sort Tbl", Icons.Default.SortByAlpha) {
                                        mutateSelectedBlock { b ->
                                            if (b.tableRows.size <= 2) b
                                            else b.copy(tableRows = listOf(b.tableRows.first()) + b.tableRows.drop(1).sortedBy { it.firstOrNull()?.lowercase().orEmpty() })
                                        }
                                    }
                                )
                            )
                        }
                    }
                    4 -> {
                        // REVIEW: Proofing, Readability, Smart Typography, Word Count, Find/Replace, Track Changes, Comments, TTS, Case Tools
                        SubmenuSectionLabel("Proofing, Readability, Tracking & Case")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.DocBlue,
                            items = listOf(
                                RibbonAction("Spelling", Icons.Default.Spellcheck) { rollupMenuOpen = false; showProofingDialog = true },
                                RibbonAction("Readabl.", Icons.Default.Insights) { rollupMenuOpen = false; showReadabilityDialog = true },
                                RibbonAction("Smart “”", glyph = "“”") { applySmartTypography(); rollupMenuOpen = false },
                                RibbonAction("Count", Icons.Default.Analytics) { rollupMenuOpen = false; showWordCountDialog = true },
                                RibbonAction("Find/Rep", Icons.Default.FindReplace) { rollupMenuOpen = false; showFindDialog = true },
                                RibbonAction("Track (${doc.revisions.size})", Icons.Default.History, active = doc.trackChangesEnabled) {
                                    rollupMenuOpen = false; showTrackChangesDialog = true
                                },
                                RibbonAction("Notes (${doc.comments.size})", Icons.Default.Comment) { rollupMenuOpen = false; showCommentsDialog = true },
                                RibbonAction("Read", Icons.AutoMirrored.Filled.VolumeUp) {
                                    rollupMenuOpen = false
                                    onSpeak(doc.blocks.joinToString(". ") { it.text }.ifBlank { "Document is empty" })
                                },
                                RibbonAction("UPPER", glyph = "AA") {
                                    mutateSelectedBlock(revNote = "UPPERCASE") { it.copy(text = it.text.uppercase(Locale.getDefault())) }
                                },
                                RibbonAction("lower", glyph = "aa") {
                                    mutateSelectedBlock(revNote = "lowercase") { it.copy(text = it.text.lowercase(Locale.getDefault())) }
                                },
                                RibbonAction("Title", glyph = "Aa") {
                                    mutateSelectedBlock(revNote = "Title Case") { blk ->
                                        blk.copy(text = blk.text.split(" ").joinToString(" ") { w ->
                                            w.replaceFirstChar { c -> if (c.isLowerCase()) c.titlecase(Locale.getDefault()) else c.toString() }
                                        })
                                    }
                                },
                                RibbonAction("Sentence", glyph = "Ab") {
                                    mutateSelectedBlock { blk ->
                                        val lower = blk.text.lowercase(Locale.getDefault())
                                        blk.copy(text = lower.replaceFirstChar { c -> c.titlecase(Locale.getDefault()) })
                                    }
                                },
                                RibbonAction("tOGGLE", glyph = "aA") {
                                    mutateSelectedBlock { blk ->
                                        blk.copy(text = blk.text.map { c -> if (c.isUpperCase()) c.lowercaseChar() else c.uppercaseChar() }.joinToString(""))
                                    }
                                }
                            )
                        )
                    }
                    else -> {
                        // VIEW: Focus Mode, Reading Mode, Outline, Bookmarks, Ruler, Line #, Marks, Zoom controls
                        SubmenuSectionLabel("Views, Focus Mode, Navigation & Zoom")
                        SubmenuActionGrid(
                            defaultAccent = OfficeTokens.DocBlue,
                            items = listOf(
                                RibbonAction("Focus", Icons.Default.CenterFocusStrong, active = focusMode) { focusMode = !focusMode; rollupMenuOpen = false },
                                RibbonAction("Read", Icons.Default.MenuBook, active = readingMode) { readingMode = !readingMode; rollupMenuOpen = false },
                                RibbonAction("Outline", Icons.Default.Toc) { rollupMenuOpen = false; showOutlineDialog = true },
                                RibbonAction("Marks", Icons.Default.Bookmark) { rollupMenuOpen = false; showBookmarksDialog = true },
                                RibbonAction("Ruler", Icons.Default.Straighten, active = showRuler) { showRuler = !showRuler },
                                RibbonAction("Line #", Icons.Default.FormatListNumbered, active = doc.pageSetup.showLineNumbers) {
                                    onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showLineNumbers = !it.pageSetup.showLineNumbers)) }
                                },
                                RibbonAction("Marks ¶", glyph = "¶", active = showFormattingMarks) { showFormattingMarks = !showFormattingMarks },
                                RibbonAction("Zoom +", Icons.Default.ZoomIn) { zoomScale = (zoomScale + 0.15f).coerceAtMost(1.6f) },
                                RibbonAction("Zoom -", Icons.Default.ZoomOut) { zoomScale = (zoomScale - 0.15f).coerceAtLeast(0.7f) },
                                RibbonAction("100%", glyph = "1:1", active = zoomScale in 0.98f..1.02f) { zoomScale = 1f },
                                RibbonAction("Page #", Icons.Default.Numbers, active = doc.pageSetup.showPageNumbers) {
                                    onUpdateDoc(true) { it.copy(pageSetup = it.pageSetup.copy(showPageNumbers = !it.pageSetup.showPageNumbers)) }
                                }
                            )
                        )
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
                val tableData = List(rows) { r -> List(cols) { c -> if (r == 0) "Header ${c + 1}" else "" } }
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
                mutateSelectedBlock(revNote = "Updated colors") { it.copy(style = it.style.copy(textColorHex = txtHex, highlightColorHex = hlHex)) }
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
                            if (blk.type == DocBlockType.TABLE) blk.copy(tableRows = blk.tableRows.map { row -> row.map { cell -> regex.replace(cell, replace) } })
                            else blk.copy(text = regex.replace(blk.text, replace))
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

    if (showEquationDialog) {
        DocEquationBuilderDialog(
            onDismiss = { showEquationDialog = false },
            onInsertEquation = { eq ->
                insertBlockAfterSelected(
                    DocBlock(type = DocBlockType.EQUATION, text = eq, style = TextFormatStyle(fontFamily = "JetBrains", fontSizeSp = 15f, align = HorizontalAlign.CENTER)),
                    "Inserted equation"
                )
            }
        )
    }

    if (showCoverPageDialog) {
        DocCoverPageDialog(
            onDismiss = { showCoverPageDialog = false },
            onInsertCover = { coverBlocks ->
                onUpdateDoc(true) { d ->
                    val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Inserted Cover Page") else d.revisions
                    d.copy(blocks = coverBlocks + d.blocks, revisions = nextRevs)
                }
                selectedBlockId = coverBlocks.first().id
                scope.launch { listState.animateScrollToItem(0) }
            }
        )
    }

    if (showSignatureDialog) {
        DocSignatureLineDialog(
            onDismiss = { showSignatureDialog = false },
            onInsertSignature = { sigText ->
                insertBlockAfterSelected(DocBlock(type = DocBlockType.SIGNATURE, text = sigText, style = TextFormatStyle(fontSizeSp = 13f)), "Inserted signature line")
            }
        )
    }

    if (showBookmarksDialog) {
        DocBookmarksDialog(
            blocks = doc.blocks,
            activeBlock = activeBlock,
            onDismiss = { showBookmarksDialog = false },
            onSetBookmark = { bid, name ->
                onUpdateDoc(true) { d -> d.copy(blocks = d.blocks.map { if (it.id == bid) it.copy(bookmarkName = name) else it }) }
            },
            onJumpToBlock = { bid ->
                selectedBlockId = bid
                val idx = doc.blocks.indexOfFirst { it.id == bid }
                if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
            }
        )
    }

    if (showProofingDialog) {
        DocProofingDialog(
            doc = doc,
            onDismiss = { showProofingDialog = false },
            onAutoFixAll = { autoFixProofingIssues() }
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
            onAddComment = { blkId, msg -> onUpdateDoc(true) { it.copy(comments = it.comments + DocComment(blockId = blkId, message = msg)) } },
            onToggleResolve = { cid -> onUpdateDoc(true) { d -> d.copy(comments = d.comments.map { if (it.id == cid) it.copy(resolved = !it.resolved) else it }) } },
            onDeleteComment = { cid -> onUpdateDoc(true) { d -> d.copy(comments = d.comments.filterNot { it.id == cid }) } }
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

    if (showStyleSetDialog) {
        DocStyleSetDialog(
            onDismiss = { showStyleSetDialog = false },
            onApplyStyleSet = { preset ->
                onUpdateDoc(true) { d ->
                    val styledBlocks = d.blocks.map { blk ->
                        val isHeading = blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)
                        blk.copy(
                            style = blk.style.copy(
                                fontFamily = if (isHeading) preset.headingFont else preset.bodyFont,
                                textColorHex = if (isHeading) preset.accentHex else "",
                                lineSpacing = preset.lineSpacing
                            )
                        )
                    }
                    d.copy(
                        blocks = styledBlocks,
                        pageSetup = d.pageSetup.copy(paperTheme = preset.paperTheme),
                        revisions = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Applied Style Set: ${preset.name}") else d.revisions
                    )
                }
                Toast.makeText(context, "Applied ${preset.name}", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showQuickPartsDialog) {
        DocQuickPartsDialog(
            docTitle = tab.fileEntry.title,
            onDismiss = { showQuickPartsDialog = false },
            onInsertBlocks = { newBlocks, rev ->
                onUpdateDoc(true) { d ->
                    val idx = d.blocks.indexOfFirst { it.id == activeBlock?.id }.let { if (it < 0) d.blocks.size else it + 1 }
                    val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = rev) else d.revisions
                    d.copy(blocks = d.blocks.toMutableList().apply { addAll(idx, newBlocks) }, revisions = nextRevs)
                }
                newBlocks.firstOrNull()?.let { selectedBlockId = it.id }
            }
        )
    }

    if (showCitationDialog) {
        DocCitationDialog(
            onDismiss = { showCitationDialog = false },
            onInsertCitation = { formatted ->
                insertBlockAfterSelected(
                    DocBlock(type = DocBlockType.CITATION, text = formatted, style = TextFormatStyle(fontSizeSp = 12.5f, italic = true, indentLevel = 1)),
                    "Inserted citation"
                )
            }
        )
    }

    if (showReadabilityDialog) {
        DocReadabilityDialog(doc = doc, onDismiss = { showReadabilityDialog = false })
    }

    if (showDocPropertiesDialog) {
        DocumentPropertiesDialog(
            tab = tab,
            liveStatsSummary = "${docStats.first} words • ${docStats.second} chars • ~${docStats.third} min read • ${doc.blocks.size} blocks",
            onDismiss = { showDocPropertiesDialog = false }
        )
    }

    if (showRenameDocDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDocDialog = false },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = renameDocDraft,
                    onValueChange = { renameDocDraft = it },
                    singleLine = true,
                    label = { Text("Document name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameDocDraft.isNotBlank()) onRenameTab(renameDocDraft)
                    showRenameDocDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRenameDocDialog = false }) { Text("Cancel") } }
        )
    }
}

// Renders an individual rich document block (Text, Heading, List, Checklist, Table, Equation, Code, Signature, Quote, Callout, TOC, Footnote, Image, Divider, Page Break)
@Composable
private fun DocBlockRenderer(
    block: DocBlock,
    lineNumber: Int?,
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
    onRemoveTableRow: () -> Unit,
    onAddTableCol: () -> Unit,
    onRemoveTableCol: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val indentDp = (block.style.indentLevel * 16).dp
    val selectionBorder = when {
        isSelected -> OfficeTokens.DocBlue.copy(alpha = 0.55f)
        block.style.paragraphBorder -> paperInk.copy(alpha = 0.35f)
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = block.style.spaceAfterDp.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Optional MS Word Layout -> Line Number Gutter
        if (lineNumber != null) {
            Text(
                text = "$lineNumber",
                fontSize = 9.sp,
                fontFamily = JetBrainsMonoFamily,
                color = paperInk.copy(alpha = 0.35f),
                modifier = Modifier.width(22.dp).padding(top = 6.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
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
                        text = block.type.label +
                            (if (!block.bookmarkName.isNullOrBlank()) " • #${block.bookmarkName}" else "") +
                            (if (commentCount > 0) " • $commentCount note" else ""),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfficeTokens.DocBlue
                    )
                    Row {
                        if (block.type == DocBlockType.TABLE) {
                            Text("+R", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.SheetGreen, modifier = Modifier.clickable(onClick = onAddTableRow).padding(horizontal = 4.dp))
                            Text("-R", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DangerRed, modifier = Modifier.clickable(onClick = onRemoveTableRow).padding(horizontal = 4.dp))
                            Text("+C", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.SheetGreen, modifier = Modifier.clickable(onClick = onAddTableCol).padding(horizontal = 4.dp))
                            Text("-C", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DangerRed, modifier = Modifier.clickable(onClick = onRemoveTableCol).padding(horizontal = 4.dp))
                        }
                        Text("↑", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = paperInk.copy(alpha = 0.65f), modifier = Modifier.clickable(onClick = onMoveUp).padding(horizontal = 5.dp))
                        Text("↓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = paperInk.copy(alpha = 0.65f), modifier = Modifier.clickable(onClick = onMoveDown).padding(horizontal = 5.dp))
                        Text("×", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DangerRed, modifier = Modifier.clickable(onClick = onDelete).padding(horizontal = 5.dp))
                    }
                }
            }

            when (block.type) {
                DocBlockType.DIVIDER -> {
                    HorizontalDivider(color = paperInk.copy(alpha = 0.25f), thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))
                }
                DocBlockType.PAGE_BREAK -> {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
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
                            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(10.dp))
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
                            val rowBg = when {
                                rIdx == 0 && block.tableHeaderStyled -> OfficeTokens.DocBlue.copy(alpha = 0.16f)
                                block.tableBandedRows && rIdx % 2 == 1 -> paperInk.copy(alpha = 0.04f)
                                else -> Color.Transparent
                            }
                            Row {
                                row.forEachIndexed { cIdx, cellVal ->
                                    Box(
                                        modifier = Modifier
                                            .width((102f * zoomScale).dp)
                                            .background(rowBg)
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
                                                fontWeight = if (rIdx == 0 && block.tableHeaderStyled) FontWeight.Bold else FontWeight.Normal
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
                    val containerBg = when {
                        block.style.paragraphShadingHex.isNotBlank() -> OfficeTokens.parseHexColor(block.style.paragraphShadingHex, Color.Transparent).copy(alpha = 0.28f)
                        block.type == DocBlockType.CALLOUT -> OfficeTokens.DocBlue.copy(alpha = 0.10f)
                        block.type == DocBlockType.TEXT_BOX -> OfficeTokens.DocBlue.copy(alpha = 0.09f)
                        block.type == DocBlockType.CITATION -> paperInk.copy(alpha = 0.05f)
                        block.type == DocBlockType.TOC -> OfficeTokens.DocBlue.copy(alpha = 0.08f)
                        block.type == DocBlockType.EQUATION -> OfficeTokens.AccentCyan.copy(alpha = 0.10f)
                        block.type == DocBlockType.CODE_BLOCK -> paperInk.copy(alpha = 0.08f)
                        block.type == DocBlockType.SIGNATURE -> paperInk.copy(alpha = 0.03f)
                        block.type == DocBlockType.QUOTE || block.type == DocBlockType.FOOTNOTE -> paperInk.copy(alpha = 0.04f)
                        else -> Color.Transparent
                    }
                    val isBoxedType = block.style.paragraphShadingHex.isNotBlank() || block.type in listOf(
                        DocBlockType.CALLOUT, DocBlockType.TEXT_BOX, DocBlockType.CITATION, DocBlockType.QUOTE, DocBlockType.TOC,
                        DocBlockType.FOOTNOTE, DocBlockType.EQUATION, DocBlockType.CODE_BLOCK, DocBlockType.SIGNATURE
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(containerBg)
                            .padding(
                                start = (if (isBoxedType) 10 else 2) .dp + block.style.firstLineIndentDp.dp,
                                end = if (isBoxedType) 10.dp else 2.dp,
                                top = if (isBoxedType) 8.dp else 2.dp,
                                bottom = if (isBoxedType) 8.dp else 2.dp
                            ),
                        verticalAlignment = Alignment.Top
                    ) {
                        when {
                            block.style.dropCap && block.text.isNotEmpty() -> {
                                Text(
                                    text = block.text.first().uppercase(),
                                    color = OfficeTokens.DocBlue,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = (36f * zoomScale).sp,
                                    lineHeight = (36f * zoomScale).sp,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                            block.type == DocBlockType.BULLET -> Text("•  ", color = OfficeTokens.DocBlue, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
                            block.type == DocBlockType.NUMBERED -> Text("$numberedOrdinal. ", color = OfficeTokens.DocBlue, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
                            block.type == DocBlockType.CHECKLIST -> {
                                Icon(
                                    imageVector = if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                    contentDescription = "Toggle checklist item",
                                    tint = if (block.checked) OfficeTokens.SheetGreen else paperInk.copy(alpha = 0.55f),
                                    modifier = Modifier.minimumInteractiveComponentSize().size(20.dp).clickable(onClick = onToggleCheck)
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            block.type == DocBlockType.QUOTE -> {
                                Box(modifier = Modifier.width(3.dp).height(22.dp).background(OfficeTokens.DocBlue))
                                Spacer(Modifier.width(8.dp))
                            }
                            block.type == DocBlockType.EQUATION -> {
                                Text("∑ ", color = OfficeTokens.AccentCyan, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            // Local text buffer eliminates cursor jump & typing jitter across fast keystrokes
                            var localText by remember(block.id) { mutableStateOf(block.text) }
                            LaunchedEffect(block.text) {
                                if (localText != block.text) localText = block.text
                            }
                            val displayText = if (block.style.allCaps) localText.uppercase(Locale.getDefault()) else localText
                            BasicTextField(
                                value = displayText,
                                onValueChange = { next ->
                                    localText = next
                                    onTextChange(next)
                                },
                                readOnly = readingMode,
                                cursorBrush = SolidColor(OfficeTokens.DocBlue),
                                textStyle = TextStyle(
                                    color = resolvedColor,
                                    background = highlightBg,
                                    fontFamily = if (block.type in listOf(DocBlockType.CODE_BLOCK, DocBlockType.EQUATION)) JetBrainsMonoFamily
                                    else OfficeTokens.resolveFontFamily(block.style.fontFamily),
                                    fontSize = fontSize.sp,
                                    letterSpacing = block.style.letterSpacingSp.sp,
                                    lineHeight = (fontSize * block.style.lineSpacing).sp,
                                    fontWeight = if (block.style.bold || block.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2)) FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (block.style.italic || block.type in listOf(DocBlockType.SUBTITLE, DocBlockType.FOOTNOTE, DocBlockType.CITATION)) FontStyle.Italic else FontStyle.Normal,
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
                                        if (localText.isEmpty() && !readingMode) {
                                            Text("Type ${block.type.label.lowercase()}...", color = paperInk.copy(alpha = 0.35f), fontSize = fontSize.sp)
                                        }
                                        inner()
                                        if (showFormattingMarks) {
                                            Text("¶", color = OfficeTokens.DocBlue.copy(alpha = 0.45f), fontSize = 11.sp, modifier = Modifier.align(Alignment.TopEnd))
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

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
                                    Text(block.hyperlinkUrl, color = OfficeTokens.DocBlue, fontSize = 11.sp, textDecoration = TextDecoration.Underline, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
