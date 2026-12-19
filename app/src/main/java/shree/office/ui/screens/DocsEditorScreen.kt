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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import shree.office.engine.CompiledPattern
import shree.office.engine.SearchEngine
import shree.office.engine.SearchOptions
import shree.office.model.*
import shree.office.ui.components.*
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Represents a single live Regex match location inside a Word document (text block or table cell)
private data class DocFindMatch(
    val blockId: String,
    val blockIndex: Int,
    val tableRow: Int = -1,
    val tableCol: Int = -1,
    val range: IntRange,
    val ordinalInTarget: Int
)

// Hardware-friendly VisualTransformation that highlights all live Regex matches inside BasicTextField without breaking typing
private class SearchHighlightVisualTransformation(
    private val compiled: CompiledPattern,
    private val activeRange: IntRange?,
    private val highlightBg: Color,
    private val activeBg: Color,
    private val highlightInk: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (compiled !is CompiledPattern.Valid || text.text.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val highlighted = SearchEngine.buildHighlightedString(
            text = text.text,
            compiled = compiled,
            highlightBg = highlightBg,
            highlightInk = highlightInk,
            activeRange = activeRange,
            activeBg = activeBg
        )
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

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
    onSpeak: (String) -> Unit,
    onOpenLocalShare: (() -> Unit)? = null,
    onGenerateSlidesDeck: ((title: String, blocks: List<DocBlock>) -> Unit)? = null,
    onPrintClick: (() -> Unit)? = null,
    wordRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(),
    onOpenRibbonSettings: (() -> Unit)? = null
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
    var isPageBreakView by remember { mutableStateOf(false) }
    var showRuler by remember { mutableStateOf(false) }
    var showFormattingMarks by remember { mutableStateOf(false) }
    var readingMode by remember { mutableStateOf(false) }
    var focusMode by remember { mutableStateOf(false) }

    // Live Regex Find & Replace Bar state (non-blocking with instant on-canvas highlighting)
    var showInlineFind by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var findUseRegex by remember { mutableStateOf(false) }
    var findMatchCase by remember { mutableStateOf(false) }
    var currentFindIdx by remember { mutableIntStateOf(0) }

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
    var showDocsAiDialog by remember { mutableStateOf(false) }
    var showAiSettingsDialog by remember { mutableStateOf(false) }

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

    // Live Regex Find Engine calculation across all blocks & tables
    val findOptions = remember(findQuery, findUseRegex, findMatchCase) {
        SearchOptions(query = findQuery, useRegex = findUseRegex, matchCase = findMatchCase)
    }
    val compiledFind = remember(findOptions, showInlineFind) {
        if (!showInlineFind) CompiledPattern.Empty else SearchEngine.compile(findOptions)
    }
    val docFindMatches = remember(doc.blocks, compiledFind) {
        if (compiledFind !is CompiledPattern.Valid) emptyList()
        else buildList {
            doc.blocks.forEachIndexed { bIdx, blk ->
                if (blk.type == DocBlockType.TABLE) {
                    blk.tableRows.forEachIndexed { rIdx, row ->
                        row.forEachIndexed { cIdx, cell ->
                            SearchEngine.findRanges(cell, compiledFind).forEachIndexed { ord, rng ->
                                add(DocFindMatch(blk.id, bIdx, rIdx, cIdx, rng, ord))
                            }
                        }
                    }
                } else {
                    SearchEngine.findRanges(blk.text, compiledFind).forEachIndexed { ord, rng ->
                        add(DocFindMatch(blk.id, bIdx, -1, -1, rng, ord))
                    }
                }
            }
        }
    }
    val safeFindIdx = if (docFindMatches.isEmpty()) 0 else currentFindIdx.coerceIn(0, docFindMatches.lastIndex)
    val activeFindMatch = docFindMatches.getOrNull(safeFindIdx)

    // Paper canvas palette resolved from PageSetup.paperTheme
    val (paperBg, paperInk) = when (doc.pageSetup.paperTheme) {
        PaperTheme.CRISP -> OfficeTokens.PaperCrisp to Color(0xFF0F172A)
        PaperTheme.SEPIA -> OfficeTokens.PaperSepia to Color(0xFF2C1E14)
        PaperTheme.DARK -> OfficeTokens.PaperDark to Color(0xFFF1F5F9)
        PaperTheme.SLATE -> OfficeTokens.PaperSlate to Color(0xFFE2E8F0)
    }

    // Dynamic MS Word Ribbon Tabs computed live from Essential / Pro / Custom checkbox state
    val activeWordTabSpecs = remember(wordRibbonConfig) {
        wordRibbonConfig.activeTabsFor(RibbonRegistry.WORD_TREE)
    }
    val wordTabs = remember(activeWordTabSpecs) {
        activeWordTabSpecs.map { spec ->
            val icon = when (spec.name) {
                "File" -> Icons.Default.FolderOpen
                "Home" -> Icons.Default.FormatShapes
                "Insert" -> Icons.Default.AddBox
                "Draw" -> Icons.Default.Draw
                "Design" -> Icons.Default.ColorLens
                "Layout" -> Icons.Default.DashboardCustomize
                "References" -> Icons.Default.MenuBook
                "Mailings" -> Icons.Default.Mail
                "Review" -> Icons.Default.RateReview
                "View" -> Icons.Default.Visibility
                else -> Icons.Default.Apps
            }
            spec.name to icon
        }
    }
    val safeWordTabIdx = ribbonTabIndex.coerceIn(0, (wordTabs.size - 1).coerceAtLeast(0))
    val activeWordTabName = wordTabs.getOrNull(safeWordTabIdx)?.first ?: "Home"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .desktopShortcuts(
                onSave = onSave,
                onUndo = onUndo,
                onRedo = onRedo,
                onFind = { showInlineFind = true },
                onBold = { mutateSelectedBlock { it.copy(style = it.style.copy(bold = !it.style.bold)) } },
                onItalic = { mutateSelectedBlock { it.copy(style = it.style.copy(italic = !it.style.italic)) } },
                onUnderline = { mutateSelectedBlock { it.copy(style = it.style.copy(underline = !it.style.underline)) } },
                onEscape = { if (showInlineFind) showInlineFind = false else rollupMenuOpen = false }
            )
    ) {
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
                },
                ribbonModeBadge = wordRibbonConfig.mode.label,
                onOpenRibbonSettings = onOpenRibbonSettings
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
                val focusAccent = shree.office.ui.theme.rememberAdaptiveAccent(OfficeTokens.DocBlue)
                Text("${docStats.first} words • Focus Mode", fontSize = 11.sp, color = focusAccent, fontWeight = FontWeight.SemiBold)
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

        // Live Non-Blocking Regex Find & Replace Bar with Instant Canvas Highlighting
        InlineFindReplaceBar(
            visible = showInlineFind,
            accentColor = OfficeTokens.DocBlue,
            findQuery = findQuery,
            replaceQuery = replaceQuery,
            useRegex = findUseRegex,
            matchCase = findMatchCase,
            matchCount = docFindMatches.size,
            currentMatchIndex = safeFindIdx,
            regexError = (compiledFind as? CompiledPattern.Invalid)?.message,
            onFindChange = { findQuery = it; currentFindIdx = 0 },
            onReplaceChange = { replaceQuery = it },
            onToggleRegex = { findUseRegex = !findUseRegex; currentFindIdx = 0 },
            onToggleCase = { findMatchCase = !findMatchCase; currentFindIdx = 0 },
            onPrevMatch = {
                if (docFindMatches.isNotEmpty()) {
                    val prev = if (safeFindIdx <= 0) docFindMatches.lastIndex else safeFindIdx - 1
                    currentFindIdx = prev
                    val m = docFindMatches[prev]
                    selectedBlockId = m.blockId
                    scope.launch { listState.animateScrollToItem(m.blockIndex.coerceAtLeast(0)) }
                }
            },
            onNextMatch = {
                if (docFindMatches.isNotEmpty()) {
                    val next = (safeFindIdx + 1) % docFindMatches.size
                    currentFindIdx = next
                    val m = docFindMatches[next]
                    selectedBlockId = m.blockId
                    scope.launch { listState.animateScrollToItem(m.blockIndex.coerceAtLeast(0)) }
                }
            },
            onReplaceCurrent = {
                val m = activeFindMatch ?: return@InlineFindReplaceBar
                onUpdateDoc(true) { d ->
                    val nextBlocks = d.blocks.map { blk ->
                        if (blk.id != m.blockId) blk
                        else if (blk.type == DocBlockType.TABLE && m.tableRow >= 0 && m.tableCol >= 0) {
                            val nextRows = blk.tableRows.mapIndexed { r, row ->
                                if (r != m.tableRow) row
                                else row.mapIndexed { c, cell ->
                                    if (c != m.tableCol) cell
                                    else SearchEngine.replaceSingle(cell, m.ordinalInTarget, replaceQuery, findOptions)
                                }
                            }
                            blk.copy(tableRows = nextRows)
                        } else {
                            blk.copy(text = SearchEngine.replaceSingle(blk.text, m.ordinalInTarget, replaceQuery, findOptions))
                        }
                    }
                    d.copy(blocks = nextBlocks)
                }
            },
            onReplaceAll = {
                if (docFindMatches.isEmpty()) return@InlineFindReplaceBar
                var totalReplaced = 0
                onUpdateDoc(true) { d ->
                    val nextBlocks = d.blocks.map { blk ->
                        if (blk.type == DocBlockType.TABLE) {
                            blk.copy(tableRows = blk.tableRows.map { row ->
                                row.map { cell ->
                                    val (rep, cnt) = SearchEngine.replaceAll(cell, replaceQuery, findOptions)
                                    totalReplaced += cnt
                                    rep
                                }
                            })
                        } else {
                            val (rep, cnt) = SearchEngine.replaceAll(blk.text, replaceQuery, findOptions)
                            totalReplaced += cnt
                            blk.copy(text = rep)
                        }
                    }
                    val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Replaced \"$findQuery\" ($totalReplaced)") else d.revisions
                    d.copy(blocks = nextBlocks, revisions = nextRevs)
                }
                Toast.makeText(context, "Replaced $totalReplaced matches", Toast.LENGTH_SHORT).show()
            },
            onClose = { showInlineFind = false }
        )

        // Full-height document canvas with WPS Window Switcher & Dynamic 4-to-8 Col MS Word Roll-Up Ribbons
        OverlayThumbRibbonHost(
            modifier = Modifier.weight(1f),
            tabs = wordTabs,
            selectedTabIndex = safeWordTabIdx,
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
            statusBarText = "${if (isPageBreakView) "Page Break • " else ""}P1 • ${docStats.first} words • ${doc.blocks.size} blk",
            statusTrailingActions = {
                EditorResetZoomChip(
                    zoomScale = zoomScale,
                    accentColor = OfficeTokens.DocBlue,
                    onReset = { zoomScale = 1f }
                )
                EditorViewModeButton(
                    icon = Icons.Default.Description,
                    contentDescription = "Normal View",
                    active = !isPageBreakView,
                    accentColor = OfficeTokens.DocBlue,
                    testTag = "docs_normal_view_btn",
                    onClick = { isPageBreakView = false }
                )
                EditorViewModeButton(
                    icon = Icons.Default.AutoAwesomeMosaic,
                    contentDescription = "Page Break View",
                    active = isPageBreakView,
                    accentColor = OfficeTokens.DocBlue,
                    testTag = "docs_page_break_view_btn",
                    onClick = { isPageBreakView = true }
                )
            },
            hideBottomDockWhenImeVisible = true,
            mainCanvas = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .twoFingerPinchZoom { factor ->
                            zoomScale = (zoomScale * factor).coerceIn(0.6f, 2.2f)
                        }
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
                        modifier = Modifier.fillMaxSize().gpu120HzScrollLayer(),
                        contentPadding = PaddingValues(
                            start = doc.pageSetup.margin.dpValue.dp,
                            end = doc.pageSetup.margin.dpValue.dp,
                            top = doc.pageSetup.margin.dpValue.dp,
                            bottom = doc.pageSetup.margin.dpValue.dp + 68.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (doc.pageSetup.headerText.isNotBlank()) {
                            item(key = "doc_header", contentType = "doc_header") {
                                Text(
                                    text = doc.pageSetup.headerText,
                                    fontSize = 10.sp,
                                    color = paperInk.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                                )
                            }
                        }

                        itemsIndexed(
                            items = visualRows,
                            key = { _, row -> row.first().second.id },
                            contentType = { _, row -> row.first().second.type }
                        ) { rowIdx, rowPairs ->
                            if (isPageBreakView && rowIdx > 0 && rowIdx % 8 == 0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val pageMarkAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DocBlue, paperInk.luminance() > 0.5f)
                                    Box(Modifier.weight(1f).height(1.dp).background(pageMarkAccent.copy(alpha = 0.55f)))
                                    Text(
                                        text = "Page ${(rowIdx / 8) + 1}",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pageMarkAccent
                                    )
                                    Box(Modifier.weight(1f).height(1.dp).background(pageMarkAccent.copy(alpha = 0.55f)))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                rowPairs.forEach { (index, block) ->
                                    val isSelected = !readingMode && block.id == activeBlock?.id
                                    val blockCommentsCount = doc.comments.count { it.blockId == block.id && !it.resolved }
                                    val blockActiveRange = if (activeFindMatch?.blockId == block.id && activeFindMatch.tableRow < 0) activeFindMatch.range else null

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
                                            findCompiled = compiledFind,
                                            activeFindRange = blockActiveRange,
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
                                            onChangeBlockType = { newType ->
                                                onUpdateDoc(true) { d ->
                                                    d.copy(blocks = d.blocks.map { b ->
                                                        if (b.id != block.id) b
                                                        else {
                                                            val nextSize = when (newType) {
                                                                DocBlockType.TITLE -> 24f
                                                                DocBlockType.HEADING_1 -> 20f
                                                                DocBlockType.HEADING_2 -> 17.5f
                                                                DocBlockType.HEADING_3 -> 15.5f
                                                                DocBlockType.CODE_BLOCK -> 13f
                                                                else -> 15f
                                                            }
                                                            b.copy(
                                                                type = newType,
                                                                style = b.style.copy(
                                                                    fontSizeSp = nextSize,
                                                                    bold = newType in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3),
                                                                    italic = newType in listOf(DocBlockType.SUBTITLE, DocBlockType.QUOTE),
                                                                    fontFamily = if (newType == DocBlockType.CODE_BLOCK) "JetBrains" else b.style.fontFamily
                                                                )
                                                            )
                                                        }
                                                    })
                                                }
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
                                    Icon(Icons.Default.Add, contentDescription = "Add Paragraph", tint = OfficeTokens.adaptiveAccent(OfficeTokens.DocBlue, paperInk.luminance() > 0.5f), modifier = Modifier.size(18.dp))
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
                if (activeWordTabName == "File") {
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
                        onLocalShare = onOpenLocalShare?.let { cb -> { rollupMenuOpen = false; cb() } },
                        onPrintClick = onPrintClick?.let { cb -> { rollupMenuOpen = false; cb() } },
                        onCloseTab = { rollupMenuOpen = false; onCloseOpenTab(tab.tabId) }
                    )
                } else {
                    val groups = buildWordRibbonGroups(
                        tabName = activeWordTabName,
                        config = wordRibbonConfig,
                        st = WordRibbonStateSnapshot(
                            doc = doc,
                            activeBlock = activeBlock,
                            copiedStyleActive = copiedStyle != null,
                            showFormattingMarks = showFormattingMarks,
                            showRuler = showRuler,
                            readingMode = readingMode,
                            focusMode = focusMode,
                            zoomScale = zoomScale,
                            showInlineFind = showInlineFind
                        ),
                        cb = WordRibbonCallbacks(
                            onUpdateDoc = onUpdateDoc,
                            onMutateSelected = { note, fn -> mutateSelectedBlock(revNote = note, transform = fn) },
                            onInsertBlock = { blk, note -> insertBlockAfterSelected(blk, note) },
                            onToast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                            onCloseMenu = { rollupMenuOpen = false },
                            onCopyBlock = {
                                activeBlock?.let { blk ->
                                    copiedBlock = blk; clipboard.setText(AnnotatedString(blk.text))
                                    Toast.makeText(context, "Copied block", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onCutBlock = {
                                activeBlock?.let { blk ->
                                    copiedBlock = blk; clipboard.setText(AnnotatedString(blk.text))
                                    if (doc.blocks.size > 1) onUpdateDoc(true) { d -> d.copy(blocks = d.blocks.filterNot { it.id == blk.id }) }
                                    else mutateSelectedBlock { it.copy(text = "") }
                                    Toast.makeText(context, "Cut block", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onPasteBlock = {
                                val pasted = copiedBlock?.copy(id = newUid("blk"))
                                    ?: clipboard.getText()?.text?.let { DocBlock(type = DocBlockType.PARAGRAPH, text = it) }
                                if (pasted != null) insertBlockAfterSelected(pasted, "Pasted block")
                            },
                            onTogglePainter = {
                                copiedStyle = if (copiedStyle == null) activeBlock?.style else null
                                Toast.makeText(context, if (copiedStyle != null) "Tap any block to paint style" else "Format Painter off", Toast.LENGTH_SHORT).show()
                            },
                            onOpenColorDialog = { showColorDialog = true },
                            onOpenInlineFind = { showInlineFind = true },
                            onOpenFindDialog = { showFindDialog = true },
                            onOpenTableDialog = { showTableDialog = true },
                            onPickImage = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            onOpenCoverPage = { showCoverPageDialog = true },
                            onOpenHyperlink = { showHyperlinkDialog = true },
                            onOpenBookmark = { showBookmarksDialog = true },
                            onOpenQuickParts = { showQuickPartsDialog = true },
                            onOpenSignature = { showSignatureDialog = true },
                            onOpenEquation = { showEquationDialog = true },
                            onOpenSymbols = { showSymbolsDialog = true },
                            onOpenStyleSet = { showStyleSetDialog = true },
                            onOpenPageSetup = { showPageSetupDialog = true },
                            onInsertAutoToc = { insertAutoTableOfContents() },
                            onOpenCitation = { showCitationDialog = true },
                            onOpenProofing = { showProofingDialog = true },
                            onOpenWordCount = { showWordCountDialog = true },
                            onOpenReadability = { showReadabilityDialog = true },
                            onOpenTrackChanges = { showTrackChangesDialog = true },
                            onOpenComments = { showCommentsDialog = true },
                            onOpenOutline = { showOutlineDialog = true },
                            onSpeakAll = { onSpeak(doc.blocks.joinToString(". ") { it.text }.ifBlank { "Document is empty" }) },
                            onToggleRuler = { showRuler = !showRuler },
                            onToggleMarks = { showFormattingMarks = !showFormattingMarks },
                            onToggleReadMode = { readingMode = !readingMode },
                            onToggleFocusMode = { focusMode = !focusMode },
                            onSetZoom = { z -> zoomScale = z },
                            onOpenAiCopilot = { showDocsAiDialog = true },
                            onInsertDateTime = {
                                val dStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                                mutateSelectedBlock { it.copy(text = if (it.text.isEmpty()) dStr else "${it.text} $dStr") }
                            },
                            onSortBlocks = {
                                onUpdateDoc(true) { d -> d.copy(blocks = d.blocks.sortedBy { it.text.lowercase(Locale.getDefault()) }) }
                                Toast.makeText(context, "Blocks sorted A→Z", Toast.LENGTH_SHORT).show()
                            },
                            onSmartTypography = { applySmartTypography() },
                            onSaveDoc = onSave
                        )
                    )
                    GroupedRibbonStrip(groups = groups, defaultAccent = OfficeTokens.DocBlue)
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

    if (showDocsAiDialog) {
        val fullText = remember(doc.blocks) {
            doc.blocks.filter { it.text.isNotBlank() }.joinToString("\n\n") { it.text }
        }
        DocsAiCopilotDialog(
            documentText = fullText,
            onInsertText = { generated ->
                insertBlockAfterSelected(DocBlock(type = DocBlockType.PARAGRAPH, text = generated), "AI Copilot insert")
            },
            onGenerateSlidesDeck = onGenerateSlidesDeck?.let { cb ->
                { cb(tab.fileEntry.title, doc.blocks) }
            },
            onOpenSettings = { showAiSettingsDialog = true },
            onDismiss = { showDocsAiDialog = false }
        )
    }

    if (showAiSettingsDialog) {
        AiEngineSettingsDialog(onDismiss = { showAiSettingsDialog = false })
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
    findCompiled: CompiledPattern,
    activeFindRange: IntRange?,
    onSelect: () -> Unit,
    onChangeBlockType: (DocBlockType) -> Unit,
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
    val highlightTransform = remember(findCompiled, activeFindRange, paperInk) {
        if (findCompiled is CompiledPattern.Valid) {
            SearchHighlightVisualTransformation(
                compiled = findCompiled,
                activeRange = activeFindRange,
                highlightBg = OfficeTokens.FolderAmber.copy(alpha = 0.44f),
                activeBg = OfficeTokens.SlideOrange.copy(alpha = 0.72f),
                highlightInk = paperInk
            )
        } else {
            VisualTransformation.None
        }
    }
    var blockTypeBubbleOpen by remember(block.id) { mutableStateOf(false) }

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
            val isDarkPaper = paperInk.luminance() > 0.5f
            val docPaperAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DocBlue, isDarkPaper)
            val sheetPaperAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SheetGreen, isDarkPaper)
            val dangerPaperAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DangerRed, isDarkPaper)

            // Mini block action bar when selected in edit mode (tap block type to open dynamic style bubble!)
            if (isSelected) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box {
                        Text(
                            text = "${block.type.label} ▾" +
                                (if (!block.bookmarkName.isNullOrBlank()) " • #${block.bookmarkName}" else "") +
                                (if (commentCount > 0) " • $commentCount note" else ""),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = docPaperAccent,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(5.dp))
                                .clickable(enabled = block.type != DocBlockType.TABLE && block.type != DocBlockType.IMAGE) {
                                    blockTypeBubbleOpen = true
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        ContextualBubbleMenu(
                            expanded = blockTypeBubbleOpen,
                            onDismissRequest = { blockTypeBubbleOpen = false },
                            title = "Block Style",
                            accentColor = docPaperAccent,
                            direction = BubbleDirection.AUTO,
                            options = listOf(
                                DocBlockType.PARAGRAPH, DocBlockType.TITLE, DocBlockType.SUBTITLE,
                                DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3,
                                DocBlockType.BULLET, DocBlockType.NUMBERED, DocBlockType.CHECKLIST,
                                DocBlockType.QUOTE, DocBlockType.CALLOUT, DocBlockType.CODE_BLOCK
                            ).map { t ->
                                BubbleOption(t.label, selected = block.type == t) { onChangeBlockType(t) }
                            }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (block.type == DocBlockType.TABLE) {
                            Text("+R", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = sheetPaperAccent, modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onAddTableRow).padding(horizontal = 6.dp, vertical = 4.dp))
                            Text("-R", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = dangerPaperAccent, modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onRemoveTableRow).padding(horizontal = 6.dp, vertical = 4.dp))
                            Text("+C", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = sheetPaperAccent, modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onAddTableCol).padding(horizontal = 6.dp, vertical = 4.dp))
                            Text("-C", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = dangerPaperAccent, modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onRemoveTableCol).padding(horizontal = 6.dp, vertical = 4.dp))
                        }
                        Text("↑", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = paperInk.copy(alpha = 0.72f), modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onMoveUp).padding(horizontal = 7.dp, vertical = 4.dp))
                        Text("↓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = paperInk.copy(alpha = 0.72f), modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onMoveDown).padding(horizontal = 7.dp, vertical = 4.dp))
                        Text("×", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = dangerPaperAccent, modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onDelete).padding(horizontal = 7.dp, vertical = 4.dp))
                    }
                }
            }

            when (block.type) {
                DocBlockType.DIVIDER -> {
                    HorizontalDivider(color = paperInk.copy(alpha = 0.25f), thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))
                }
                DocBlockType.PAGE_BREAK -> {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = docPaperAccent.copy(alpha = 0.45f))
                        Text(" PAGE BREAK ", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = docPaperAccent)
                        HorizontalDivider(modifier = Modifier.weight(1f), color = docPaperAccent.copy(alpha = 0.45f))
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
                        cursorBrush = SolidColor(docPaperAccent),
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
                                rIdx == 0 && block.tableHeaderStyled -> docPaperAccent.copy(alpha = 0.16f)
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
                                            visualTransformation = highlightTransform,
                                            textStyle = TextStyle(
                                                color = paperInk,
                                                fontSize = (12f * zoomScale).sp,
                                                fontWeight = if (rIdx == 0 && block.tableHeaderStyled) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            cursorBrush = SolidColor(docPaperAccent),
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
                        block.type == DocBlockType.CALLOUT -> docPaperAccent.copy(alpha = 0.10f)
                        block.type == DocBlockType.TEXT_BOX -> docPaperAccent.copy(alpha = 0.09f)
                        block.type == DocBlockType.CITATION -> paperInk.copy(alpha = 0.05f)
                        block.type == DocBlockType.TOC -> docPaperAccent.copy(alpha = 0.08f)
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
                                    color = docPaperAccent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = (36f * zoomScale).sp,
                                    lineHeight = (36f * zoomScale).sp,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                            block.type == DocBlockType.BULLET -> Text("•  ", color = docPaperAccent, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
                            block.type == DocBlockType.NUMBERED -> Text("$numberedOrdinal. ", color = docPaperAccent, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
                            block.type == DocBlockType.CHECKLIST -> {
                                // Reserve 48dp interactive target around the 20dp checkbox icon
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(onClick = onToggleCheck),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                        contentDescription = "Toggle checklist item",
                                        tint = if (block.checked) sheetPaperAccent else paperInk.copy(alpha = 0.55f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                            }
                            block.type == DocBlockType.QUOTE -> {
                                Box(modifier = Modifier.width(3.dp).height(22.dp).background(docPaperAccent))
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
                                visualTransformation = highlightTransform,
                                cursorBrush = SolidColor(docPaperAccent),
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
                                            Text("¶", color = docPaperAccent.copy(alpha = 0.55f), fontSize = 11.sp, modifier = Modifier.align(Alignment.TopEnd))
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (!block.hyperlinkUrl.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(docPaperAccent.copy(alpha = 0.14f))
                                        .clickable { onOpenLink(block.hyperlinkUrl) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Link, contentDescription = "Open Link", tint = docPaperAccent, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(block.hyperlinkUrl, color = docPaperAccent, fontSize = 11.sp, textDecoration = TextDecoration.Underline, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
