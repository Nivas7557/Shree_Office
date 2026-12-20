package shree.office.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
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

// Hardware-friendly VisualTransformation that composes inline rich text spans, Word tab stops AND live Regex highlights inside BasicTextField
private class SearchHighlightVisualTransformation(
    private val compiled: CompiledPattern,
    private val activeRange: IntRange?,
    private val highlightBg: Color,
    private val activeBg: Color,
    private val highlightInk: Color,
    private val inlineSpans: List<InlineSpan> = emptyList()
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val hasTabs = '\t' in raw
        val hasInline = inlineSpans.isNotEmpty()
        val hasSearch = compiled is CompiledPattern.Valid
        if (!hasInline && !hasSearch && !hasTabs) return TransformedText(text, OffsetMapping.Identity)

        val base = if (hasInline) buildInlineAnnotatedString(raw, inlineSpans) else text
        val withSearch = if (!hasSearch) base else {
            val searchStyled = SearchEngine.buildHighlightedString(
                text = raw,
                compiled = compiled,
                highlightBg = highlightBg,
                highlightInk = highlightInk,
                activeRange = activeRange,
                activeBg = activeBg
            )
            AnnotatedString.Builder(base).apply {
                searchStyled.spanStyles.forEach { rangeStyle ->
                    addStyle(rangeStyle.item, rangeStyle.start, rangeStyle.end)
                }
            }.toAnnotatedString()
        }
        if (!hasTabs) return TransformedText(withSearch, OffsetMapping.Identity)

        // Expand '\t' to 6 spaces visually for crisp MS Word indentation without mutating stored DOCX text
        val tabExpansion = "      "
        val tabDelta = tabExpansion.length - 1
        val outBuilder = AnnotatedString.Builder()
        var origCursor = 0
        val outOffsets = IntArray(raw.length + 1)
        var outCursor = 0
        for (i in raw.indices) {
            outOffsets[i] = outCursor
            val ch = raw[i]
            if (ch == '\t') {
                outBuilder.append(tabExpansion)
                outCursor += tabExpansion.length
            } else {
                outBuilder.append(ch)
                outCursor += 1
            }
            origCursor++
        }
        outOffsets[raw.length] = outCursor
        withSearch.spanStyles.forEach { rs ->
            val ns = outOffsets[rs.start.coerceIn(0, raw.length)]
            val ne = outOffsets[rs.end.coerceIn(0, raw.length)]
            if (ns < ne) outBuilder.addStyle(rs.item, ns, ne)
        }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                outOffsets[offset.coerceIn(0, raw.length)]
            override fun transformedToOriginal(offset: Int): Int {
                val target = offset.coerceIn(0, outCursor)
                var lo = 0
                var hi = raw.length
                while (lo < hi) {
                    val mid = (lo + hi + 1) / 2
                    if (outOffsets[mid] <= target) lo = mid else hi = mid - 1
                }
                return lo
            }
        }
        return TransformedText(outBuilder.toAnnotatedString(), mapping)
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
    onOpenRibbonSettings: (() -> Unit)? = null,
    ribbonDockPosition: RibbonDockPosition = RibbonDockPosition.TOP,
    onToggleRibbonDockPosition: () -> Unit = {}
) {
    val doc = tab.docDocument ?: DocDocument()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val docVScroll = rememberScrollState()
    val docHScroll = rememberScrollState()
    val density = LocalDensity.current

    fun scrollToBlockIndex(blockIdx: Int, totalCount: Int) {
        if (totalCount <= 1 || blockIdx <= 0) {
            scope.launch { docVScroll.animateScrollTo(0) }
        } else {
            val fraction = (blockIdx.toFloat() / (totalCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
            scope.launch { docVScroll.animateScrollTo((docVScroll.maxValue * fraction).roundToInt()) }
        }
    }

    var selectedBlockId by remember(tab.tabId) { mutableStateOf(doc.blocks.firstOrNull()?.id) }
    var ribbonTabIndex by remember { mutableIntStateOf(1) } // 0 = File, 1 = Home
    var rollupMenuOpen by remember { mutableStateOf(false) }
    var ribbonExpanded by remember { mutableStateOf(true) }
    var showBackstage by remember { mutableStateOf(false) }
    var copiedStyle by remember { mutableStateOf<TextFormatStyle?>(null) }
    var copiedBlock by remember { mutableStateOf<DocBlock?>(null) }

    // View modes (MS Word 2021 View ribbon)
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var isPageBreakView by remember { mutableStateOf(false) }
    var showRuler by remember { mutableStateOf(false) }
    var showFormattingMarks by remember { mutableStateOf(false) }
    var readingMode by remember { mutableStateOf(false) }
    var focusMode by remember { mutableStateOf(false) }
    var desktopViewMode by remember(tab.tabId) { mutableStateOf(true) }
    var desktopTotalPages by remember(tab.tabId) { mutableIntStateOf(1) }
    var desktopDarkPaper by remember(tab.tabId) {
        mutableStateOf(doc.pageSetup.paperTheme == PaperTheme.DARK || doc.pageSetup.paperTheme == PaperTheme.SLATE)
    }
    var showLayoutMenu by remember { mutableStateOf(false) }
    var showExactDesktopMonitor by remember { mutableStateOf(false) }
    LaunchedEffect(doc.pageSetup.paperTheme) {
        desktopDarkPaper = doc.pageSetup.paperTheme == PaperTheme.DARK || doc.pageSetup.paperTheme == PaperTheme.SLATE
    }

    // Inline character-range selection & freehand ink drawing state
    var activeSelectionBlockId by remember(tab.tabId) { mutableStateOf<String?>(null) }
    var activeSelection by remember(tab.tabId) { mutableStateOf(TextRange.Zero) }
    var drawModeActive by remember(tab.tabId) { mutableStateOf(false) }
    var inkIsEraser by remember { mutableStateOf(false) }
    var inkIsHighlighter by remember { mutableStateOf(false) }
    var inkColorHex by remember { mutableStateOf("#185ABD") }
    var inkWidthDp by remember { mutableFloatStateOf(3.2f) }
    val effectiveReadOnly = readingMode || doc.isReadOnly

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

    // Helper: applies formatting strictly to the selected word/range when text is highlighted, otherwise to the whole block
    fun applyInlineOrBlockFormat(
        bold: Boolean? = null,
        italic: Boolean? = null,
        underline: Boolean? = null,
        strikethrough: Boolean? = null,
        textColorHex: String? = null,
        highlightColorHex: String? = null,
        revNote: String? = null
    ) {
        val blk = activeBlock ?: return
        val hasRange = !activeSelection.collapsed && activeSelectionBlockId == blk.id
        if (hasRange && blk.type != DocBlockType.TABLE && blk.type != DocBlockType.IMAGE) {
            mutateSelectedBlock(recordUndo = true, revNote = revNote ?: "Inline format") { b ->
                val nextSpans = toggleInlineSpanAttr(
                    existing = b.inlineSpans,
                    selStart = activeSelection.start,
                    selEnd = activeSelection.end,
                    textLength = b.text.length,
                    bold = bold,
                    italic = italic,
                    underline = underline,
                    strikethrough = strikethrough,
                    textColorHex = textColorHex,
                    highlightColorHex = highlightColorHex
                )
                b.copy(inlineSpans = nextSpans)
            }
        } else {
            mutateSelectedBlock(recordUndo = true, revNote = revNote) { b ->
                b.copy(
                    style = b.style.copy(
                        bold = if (bold != null) !b.style.bold else b.style.bold,
                        italic = if (italic != null) !b.style.italic else b.style.italic,
                        underline = if (underline != null) !b.style.underline else b.style.underline,
                        strikethrough = if (strikethrough != null) !b.style.strikethrough else b.style.strikethrough,
                        textColorHex = textColorHex ?: b.style.textColorHex,
                        highlightColorHex = highlightColorHex ?: b.style.highlightColorHex
                    )
                )
            }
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
        scrollToBlockIndex(0, doc.blocks.size + 1)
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
                "References" -> Icons.AutoMirrored.Filled.MenuBook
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

    Box(modifier = Modifier.fillMaxSize()) {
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
                    (if (desktopViewMode && !drawModeActive) " • ${desktopTotalPages}p" else "") +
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
                secondaryActionIcon = Icons.Default.DesktopWindows,
                secondaryActionDesc = "Workspace Layout & Monitor",
                secondaryActionTestTag = "docs_exact_view_btn",
                secondaryActionActive = showLayoutMenu || (desktopViewMode && !drawModeActive),
                onSecondaryAction = { showLayoutMenu = !showLayoutMenu },
                secondaryActionMenu = {
                    ContextualBubbleMenu(
                        expanded = showLayoutMenu,
                        onDismissRequest = { showLayoutMenu = false },
                        title = "Workspace Layout",
                        direction = BubbleDirection.ROLL_DOWN,
                        layoutMode = BubbleLayoutMode.COMPACT_LIST,
                        accentColor = OfficeTokens.DocBlue,
                        options = listOf(
                            BubbleOption(
                                label = "Desktop Print Layout",
                                subtitle = "Exact paginated A4/Letter canvas",
                                icon = Icons.Default.DesktopWindows,
                                selected = desktopViewMode && !readingMode && !focusMode && !drawModeActive
                            ) {
                                desktopViewMode = true
                                readingMode = false
                                focusMode = false
                                drawModeActive = false
                            },
                            BubbleOption(
                                label = "Paragraph Edit Mode",
                                subtitle = "Interactive block typing & cursor",
                                icon = Icons.Default.EditNote,
                                selected = !desktopViewMode && !readingMode && !focusMode
                            ) {
                                desktopViewMode = false
                                readingMode = false
                                focusMode = false
                            },
                            BubbleOption(
                                label = "Page Break View",
                                subtitle = if (isPageBreakView) "Single flow active" else "Paginated sheets",
                                icon = Icons.Default.InsertPageBreak,
                                selected = isPageBreakView
                            ) {
                                isPageBreakView = !isPageBreakView
                            },
                            BubbleOption(
                                label = "Document Ruler",
                                icon = Icons.Default.Straighten,
                                selected = showRuler
                            ) {
                                showRuler = !showRuler
                            },
                            BubbleOption(
                                label = "Read Mode",
                                icon = Icons.AutoMirrored.Filled.MenuBook,
                                selected = readingMode
                            ) {
                                readingMode = !readingMode
                                if (readingMode) drawModeActive = false
                            },
                            BubbleOption(
                                label = "Focus Mode",
                                icon = Icons.Default.CenterFocusStrong,
                                selected = focusMode
                            ) {
                                focusMode = !focusMode
                            },
                            BubbleOption(
                                label = if (desktopDarkPaper) "Light Paper" else "Dark Paper",
                                icon = if (desktopDarkPaper) Icons.Default.LightMode else Icons.Default.DarkMode,
                                selected = desktopDarkPaper
                            ) {
                                desktopDarkPaper = !desktopDarkPaper
                            },
                            BubbleOption(
                                label = "Fullscreen Monitor",
                                subtitle = "Dedicated distraction-free desktop preview",
                                icon = Icons.Default.Fullscreen,
                                selected = showExactDesktopMonitor
                            ) {
                                showExactDesktopMonitor = true
                            }
                        )
                    )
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
                    scrollToBlockIndex(m.blockIndex, doc.blocks.size)
                }
            },
            onNextMatch = {
                if (docFindMatches.isNotEmpty()) {
                    val next = (safeFindIdx + 1) % docFindMatches.size
                    currentFindIdx = next
                    val m = docFindMatches[next]
                    selectedBlockId = m.blockId
                    scrollToBlockIndex(m.blockIndex, doc.blocks.size)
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

        // Compute authentic physical page layout (A4/Letter/Legal/A5, margins, manual breaks, overflow)
        val pageMetrics = remember(
            doc.pageSetup.paperSize, doc.pageSetup.isLandscape, doc.pageSetup.margin,
            doc.pageSetup.headerText, doc.pageSetup.footerText, doc.pageSetup.showPageNumbers
        ) {
            computeDocPageMetrics(doc.pageSetup)
        }
        val paginatedPages = remember(doc.blocks, pageMetrics, doc.pageSetup.columnCount) {
            paginateDocBlocks(doc.blocks, pageMetrics, doc.pageSetup.columnCount)
        }
        val totalPages = paginatedPages.size.coerceAtLeast(1)
        val deskGapDp = 18f
        val currentVisiblePage by remember(totalPages, docVScroll, pageMetrics, zoomScale) {
            derivedStateOf {
                if (totalPages <= 1 || docVScroll.maxValue <= 0) 1
                else {
                    val frac = docVScroll.value.toFloat() / docVScroll.maxValue.toFloat()
                    (1 + (frac * (totalPages - 1)).roundToInt()).coerceIn(1, totalPages)
                }
            }
        }

        // Compact outside-paper contextual bar (replaces ugly rounded blue cards inside the Word page!)
        var topBlockTypeBubbleOpen by remember { mutableStateOf(false) }
        val activeBlockIdx = remember(doc.blocks, activeBlock?.id) {
            doc.blocks.indexOfFirst { it.id == activeBlock?.id }
        }
        if (!desktopViewMode && !effectiveReadOnly && !focusMode && !drawModeActive && activeBlock != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().testTag("doc_context_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box {
                            Text(
                                text = "${activeBlock.type.label} ▾",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OfficeTokens.DocBlue,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = activeBlock.type != DocBlockType.TABLE && activeBlock.type != DocBlockType.IMAGE) {
                                        topBlockTypeBubbleOpen = true
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                            ContextualBubbleMenu(
                                expanded = topBlockTypeBubbleOpen,
                                onDismissRequest = { topBlockTypeBubbleOpen = false },
                                title = "Paragraph Style",
                                accentColor = OfficeTokens.DocBlue,
                                direction = BubbleDirection.ROLL_DOWN,
                                options = listOf(
                                    DocBlockType.PARAGRAPH, DocBlockType.TITLE, DocBlockType.SUBTITLE,
                                    DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3,
                                    DocBlockType.BULLET, DocBlockType.NUMBERED, DocBlockType.CHECKLIST,
                                    DocBlockType.QUOTE, DocBlockType.CALLOUT, DocBlockType.CODE_BLOCK
                                ).map { t ->
                                    BubbleOption(t.label, selected = activeBlock.type == t) {
                                        mutateSelectedBlock(revNote = "Style ${t.label}") { b ->
                                            val nextSize = when (t) {
                                                DocBlockType.TITLE -> 26f
                                                DocBlockType.HEADING_1 -> 16f
                                                DocBlockType.HEADING_2 -> 13f
                                                DocBlockType.HEADING_3 -> 12f
                                                DocBlockType.CODE_BLOCK -> 10.5f
                                                else -> 11f
                                            }
                                            b.copy(
                                                type = t,
                                                style = b.style.copy(
                                                    fontSizeSp = nextSize,
                                                    bold = t in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3),
                                                    italic = t in listOf(DocBlockType.SUBTITLE, DocBlockType.QUOTE),
                                                    fontFamily = if (t == DocBlockType.CODE_BLOCK) "JetBrains" else b.style.fontFamily
                                                )
                                            )
                                        }
                                    }
                                }
                            )
                        }
                        if (activeBlock.type == DocBlockType.TABLE) {
                            Text("+Row", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = OfficeTokens.SheetGreen, modifier = Modifier.minimumInteractiveComponentSize().clickable {
                                mutateSelectedBlock(true, "Add table row") { b ->
                                    val cols = b.tableRows.firstOrNull()?.size ?: 3
                                    b.copy(tableRows = b.tableRows + listOf(List(cols) { "" }))
                                }
                            }.padding(horizontal = 6.dp, vertical = 6.dp))
                            Text("-Row", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = OfficeTokens.DangerRed, modifier = Modifier.minimumInteractiveComponentSize().clickable {
                                mutateSelectedBlock(true, "Remove table row") { b ->
                                    if (b.tableRows.size > 1) b.copy(tableRows = b.tableRows.dropLast(1)) else b
                                }
                            }.padding(horizontal = 6.dp, vertical = 6.dp))
                            Text("+Col", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = OfficeTokens.SheetGreen, modifier = Modifier.minimumInteractiveComponentSize().clickable {
                                mutateSelectedBlock(true, "Add table col") { b ->
                                    b.copy(tableRows = b.tableRows.map { it + "" })
                                }
                            }.padding(horizontal = 6.dp, vertical = 6.dp))
                            Text("-Col", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = OfficeTokens.DangerRed, modifier = Modifier.minimumInteractiveComponentSize().clickable {
                                mutateSelectedBlock(true, "Remove table col") { b ->
                                    if ((b.tableRows.firstOrNull()?.size ?: 0) > 1) b.copy(tableRows = b.tableRows.map { it.dropLast(1) }) else b
                                }
                            }.padding(horizontal = 6.dp, vertical = 6.dp))
                        }
                        val blkComments = doc.comments.count { it.blockId == activeBlock.id && !it.resolved }
                        if (blkComments > 0) {
                            Text("$blkComments note", fontSize = 10.5.sp, color = OfficeTokens.FolderAmber, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            enabled = activeBlockIdx > 0,
                            onClick = {
                                if (activeBlockIdx > 0) {
                                    onUpdateDoc(true) { d ->
                                        val list = d.blocks.toMutableList()
                                        val moved = list.removeAt(activeBlockIdx)
                                        list.add(activeBlockIdx - 1, moved)
                                        d.copy(blocks = list)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("doc_ctx_move_up")
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move block up", modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            enabled = activeBlockIdx in 0 until doc.blocks.lastIndex,
                            onClick = {
                                if (activeBlockIdx in 0 until doc.blocks.lastIndex) {
                                    onUpdateDoc(true) { d ->
                                        val list = d.blocks.toMutableList()
                                        val moved = list.removeAt(activeBlockIdx)
                                        list.add(activeBlockIdx + 1, moved)
                                        d.copy(blocks = list)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("doc_ctx_move_down")
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move block down", modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            enabled = doc.blocks.size > 1,
                            onClick = {
                                if (doc.blocks.size > 1) {
                                    onUpdateDoc(true) { d ->
                                        val nextRevs = if (d.trackChangesEnabled) d.revisions + DocRevision(summary = "Deleted ${activeBlock.type.label}") else d.revisions
                                        d.copy(blocks = d.blocks.filterNot { it.id == activeBlock.id }, revisions = nextRevs)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("doc_ctx_delete")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete block", tint = OfficeTokens.DangerRed.copy(alpha = if (doc.blocks.size > 1) 0.85f else 0.3f), modifier = Modifier.size(17.dp))
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f), thickness = 0.6.dp)
            }
        }

        // Shared Word Ribbon State & Callbacks powering both WorkSuite Two-Tier Deck & IME Roll-Up
        val wordRibbonState = WordRibbonStateSnapshot(
            doc = doc,
            activeBlock = activeBlock,
            copiedStyleActive = copiedStyle != null,
            showFormattingMarks = showFormattingMarks,
            showRuler = showRuler,
            readingMode = readingMode,
            focusMode = focusMode,
            zoomScale = zoomScale,
            showInlineFind = showInlineFind,
            drawModeActive = drawModeActive
        )
        val wordRibbonCallbacks = WordRibbonCallbacks(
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
            onSaveDoc = onSave,
            onMoveBlockOrder = { delta ->
                val idx = doc.blocks.indexOfFirst { it.id == activeBlock?.id }
                val target = idx + delta
                if (idx >= 0 && target in doc.blocks.indices) {
                    onUpdateDoc(true) { d ->
                        val list = d.blocks.toMutableList()
                        val moved = list.removeAt(idx)
                        list.add(target, moved)
                        d.copy(blocks = list)
                    }
                    Toast.makeText(context, if (delta < 0) "Moved block forward" else "Moved block backward", Toast.LENGTH_SHORT).show()
                }
            },
            onToggleDrawMode = {
                if (effectiveReadOnly) {
                    Toast.makeText(context, "Unlock document before drawing", Toast.LENGTH_SHORT).show()
                } else {
                    desktopViewMode = false
                    drawModeActive = !drawModeActive
                    inkIsEraser = false
                }
            },
            onSetInkTool = { hex, isHl, isEraser ->
                if (effectiveReadOnly) {
                    Toast.makeText(context, "Unlock document before drawing", Toast.LENGTH_SHORT).show()
                } else {
                    desktopViewMode = false
                    drawModeActive = true
                    inkColorHex = hex
                    inkIsHighlighter = isHl
                    inkIsEraser = isEraser
                    inkWidthDp = if (isHl) 14f else 3.2f
                }
            },
            onUndoInk = {
                onUpdateDoc(true) { d -> if (d.inkStrokes.isNotEmpty()) d.copy(inkStrokes = d.inkStrokes.dropLast(1)) else d }
            },
            onClearInk = {
                onUpdateDoc(true) { d -> d.copy(inkStrokes = emptyList()) }
            },
            onToggleRestrict = {
                val next = !doc.isReadOnly
                onUpdateDoc(false) { it.copy(isReadOnly = next) }
                if (next) drawModeActive = false
                Toast.makeText(context, if (next) "Document locked (Read-Only)" else "Editing unlocked", Toast.LENGTH_SHORT).show()
            }
        )
        val wordImeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val handleWordRibbonTabClick: (Int) -> Unit = { idx ->
            val tappedName = wordTabs.getOrNull(idx)?.first ?: "Home"
            if (tappedName == "File") {
                showBackstage = true
                rollupMenuOpen = false
            } else if (idx == safeWordTabIdx && ribbonExpanded && !showBackstage) {
                ribbonExpanded = false
            } else {
                ribbonTabIndex = idx
                ribbonExpanded = true
                showBackstage = false
            }
        }
        val renderWordDeck: @Composable (Boolean, () -> Unit) -> Unit = { winOpen, onToggleWin ->
            Column(modifier = Modifier.fillMaxWidth()) {
                if (ribbonDockPosition == RibbonDockPosition.BOTTOM) {
                    androidx.compose.animation.AnimatedVisibility(visible = !focusMode && ribbonExpanded && !wordImeOpen && activeWordTabName != "File") {
                        OfficeDesktopRibbonCard(
                            groups = buildWordDeckGroups(activeWordTabName, wordRibbonConfig, wordRibbonState, wordRibbonCallbacks),
                            defaultAccent = OfficeTokens.DocBlue,
                            dockPosition = ribbonDockPosition
                        )
                    }
                    WorkSuiteRibbonTabStrip(
                        tabs = wordTabs,
                        selectedTabIndex = safeWordTabIdx,
                        ribbonExpanded = ribbonExpanded,
                        dockPosition = ribbonDockPosition,
                        accentColor = OfficeTokens.DocBlue,
                        isBackstageOpen = showBackstage,
                        onSelectTab = handleWordRibbonTabClick,
                        onToggleExpanded = { ribbonExpanded = !ribbonExpanded },
                        onToggleDockPosition = onToggleRibbonDockPosition,
                        leadingContent = {
                            WorkSuiteTabsSwitcherChip(
                                openTabCount = openTabs.size,
                                accentColor = OfficeTokens.DocBlue,
                                isOpen = winOpen,
                                onClick = onToggleWin
                            )
                        }
                    )
                } else {
                    WorkSuiteRibbonTabStrip(
                        tabs = wordTabs,
                        selectedTabIndex = safeWordTabIdx,
                        ribbonExpanded = ribbonExpanded,
                        dockPosition = ribbonDockPosition,
                        accentColor = OfficeTokens.DocBlue,
                        isBackstageOpen = showBackstage,
                        onSelectTab = handleWordRibbonTabClick,
                        onToggleExpanded = { ribbonExpanded = !ribbonExpanded },
                        onToggleDockPosition = onToggleRibbonDockPosition,
                        leadingContent = {
                            WorkSuiteTabsSwitcherChip(
                                openTabCount = openTabs.size,
                                accentColor = OfficeTokens.DocBlue,
                                isOpen = winOpen,
                                onClick = onToggleWin
                            )
                        }
                    )
                    androidx.compose.animation.AnimatedVisibility(visible = !focusMode && ribbonExpanded && !wordImeOpen && activeWordTabName != "File") {
                        OfficeDesktopRibbonCard(
                            groups = buildWordDeckGroups(activeWordTabName, wordRibbonConfig, wordRibbonState, wordRibbonCallbacks),
                            defaultAccent = OfficeTokens.DocBlue,
                            dockPosition = ribbonDockPosition
                        )
                    }
                }
            }
        }

        // Full-height document canvas with Hybrid WorkSuite Two-Tier Ribbon & WPS Window Switcher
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
            onSelectTab = { idx ->
                val name = wordTabs.getOrNull(idx)?.first ?: "Home"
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
            topChrome = if (ribbonDockPosition == RibbonDockPosition.TOP && !focusMode) renderWordDeck else null,
            bottomRibbonOverride = if (ribbonDockPosition == RibbonDockPosition.BOTTOM && !focusMode && !wordImeOpen) renderWordDeck else null,
            hideFloatingStatusBar = false,
            statusBarText = null,
            statusTrailingActions = {
                val docViewAccent = shree.office.ui.theme.rememberAdaptiveAccent(OfficeTokens.DocBlue)
                if (desktopViewMode && !drawModeActive) {
                    IconButton(
                        onClick = { desktopDarkPaper = !desktopDarkPaper },
                        modifier = Modifier.testTag("docs_view_paper_theme_btn")
                    ) {
                        Icon(
                            if (desktopDarkPaper) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = if (desktopDarkPaper) "Light Paper" else "Dark Paper",
                            tint = docViewAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { isPageBreakView = !isPageBreakView },
                    modifier = Modifier.testTag("docs_view_page_break_btn")
                ) {
                    Icon(
                        Icons.Default.InsertPageBreak,
                        contentDescription = "Toggle Page Break View",
                        tint = if (isPageBreakView) docViewAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { showRuler = !showRuler },
                    modifier = Modifier.testTag("docs_view_ruler_btn")
                ) {
                    Icon(
                        Icons.Default.Straighten,
                        contentDescription = "Toggle Ruler",
                        tint = if (showRuler) docViewAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { readingMode = !readingMode },
                    modifier = Modifier.testTag("docs_view_read_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = "Toggle Read Mode",
                        tint = if (readingMode) docViewAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                TextButton(
                    onClick = {
                        zoomScale = when {
                            zoomScale < 0.95f -> 1f
                            zoomScale < 1.15f -> 1.2f
                            zoomScale < 1.35f -> 1.4f
                            else -> 0.85f
                        }
                    },
                    modifier = Modifier.testTag("docs_view_zoom_btn")
                ) {
                    Text(
                        "${(zoomScale * 100).toInt()}%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = docViewAccent
                    )
                }
            },
            hideBottomDockWhenImeVisible = true,
            bottomAccessoryBar = if (!desktopViewMode && !focusMode && !drawModeActive && !effectiveReadOnly && activeBlock != null) {
                {
                    DocRichTextToolbar(
                        activeBlock = activeBlock,
                        accentColor = OfficeTokens.DocBlue,
                        isRibbonOpen = rollupMenuOpen,
                        onOpenRibbonTabs = { rollupMenuOpen = !rollupMenuOpen },
                        onToggleBold = { applyInlineOrBlockFormat(bold = true) },
                        onToggleItalic = { applyInlineOrBlockFormat(italic = true) },
                        onToggleUnderline = { applyInlineOrBlockFormat(underline = true) },
                        onDecreaseFontSize = {
                            mutateSelectedBlock(recordUndo = true) { b ->
                                val nextSz = (b.style.fontSizeSp - 1f).coerceIn(8f, 48f)
                                b.copy(style = b.style.copy(fontSizeSp = nextSz))
                            }
                        },
                        onIncreaseFontSize = {
                            mutateSelectedBlock(recordUndo = true) { b ->
                                val nextSz = (b.style.fontSizeSp + 1f).coerceIn(8f, 48f)
                                b.copy(style = b.style.copy(fontSizeSp = nextSz))
                            }
                        },
                        onToggleBulletList = {
                            mutateSelectedBlock(recordUndo = true) { b ->
                                b.copy(type = if (b.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET)
                            }
                        },
                        onToggleNumberedList = {
                            mutateSelectedBlock(recordUndo = true) { b ->
                                b.copy(type = if (b.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED)
                            }
                        },
                        onToggleChecklist = {
                            mutateSelectedBlock(recordUndo = true) { b ->
                                b.copy(type = if (b.type == DocBlockType.CHECKLIST) DocBlockType.PARAGRAPH else DocBlockType.CHECKLIST)
                            }
                        },
                        onToggleStrikethrough = { applyInlineOrBlockFormat(strikethrough = true) },
                        onCycleAlign = {
                            mutateSelectedBlock(recordUndo = true) { b ->
                                val next = when (b.style.align) {
                                    HorizontalAlign.LEFT -> HorizontalAlign.CENTER
                                    HorizontalAlign.CENTER -> HorizontalAlign.RIGHT
                                    HorizontalAlign.RIGHT -> HorizontalAlign.JUSTIFY
                                    HorizontalAlign.JUSTIFY -> HorizontalAlign.LEFT
                                }
                                b.copy(style = b.style.copy(align = next))
                            }
                        },
                        onOutdent = {
                            mutateSelectedBlock(recordUndo = true) { b ->
                                b.copy(style = b.style.copy(indentLevel = (b.style.indentLevel - 1).coerceAtLeast(0)))
                            }
                        },
                        onIndent = {
                            mutateSelectedBlock(recordUndo = true) { b ->
                                b.copy(style = b.style.copy(indentLevel = (b.style.indentLevel + 1).coerceAtMost(4)))
                            }
                        },
                        onAddNextBlock = {
                            val nextType = when (activeBlock.type) {
                                DocBlockType.BULLET -> DocBlockType.BULLET
                                DocBlockType.NUMBERED -> DocBlockType.NUMBERED
                                DocBlockType.CHECKLIST -> DocBlockType.CHECKLIST
                                else -> DocBlockType.PARAGRAPH
                            }
                            insertBlockAfterSelected(DocBlock(type = nextType, text = ""))
                        },
                        onOpenColors = { showColorDialog = true },
                        onClearFormat = {
                            mutateSelectedBlock(recordUndo = true, revNote = "Cleared formatting") { b ->
                                b.copy(type = DocBlockType.PARAGRAPH, style = TextFormatStyle(), inlineSpans = emptyList())
                            }
                        },
                        onOpenAiCopilot = { showDocsAiDialog = true },
                        onInsertTable = { showTableDialog = true },
                        onInsertDivider = {
                            insertBlockAfterSelected(DocBlock(type = DocBlockType.DIVIDER), "Inserted divider")
                        },
                        onDismissKeyboard = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    )
                }
            } else null,
            mainCanvas = {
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

                // True Desktop MS Word fixed-width discrete A4/Letter/Legal/A5 sheets (zoom NEVER changes word wrap!)
                val logicalPageWidthDp = pageMetrics.pageWidthDp
                val logicalPageHeightDp = pageMetrics.pageHeightDp
                val deskBg = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
                    Color(0xFF14181F)
                } else {
                    Color(0xFFE6E9EF)
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .twoFingerPinchZoom { factor ->
                            zoomScale = (zoomScale * factor).coerceIn(0.55f, 2.5f)
                        }
                        .background(deskBg)
                ) {
                    val viewportWPx = with(density) { (maxWidth - 8.dp).toPx().coerceAtLeast(100f) }
                    val logicalWPx = with(density) { logicalPageWidthDp.dp.roundToPx().coerceAtLeast(200) }
                    val pageHPx = with(density) { logicalPageHeightDp.dp.roundToPx().coerceAtLeast(260) }
                    val fitScale = (viewportWPx / logicalWPx.toFloat()).coerceIn(0.45f, 1.45f)
                    val effectiveScale = (fitScale * zoomScale).coerceIn(0.35f, 3.2f)
                    val scaledW = logicalWPx * effectiveScale
                    val padStartDp = if (scaledW < viewportWPx) {
                        ((viewportWPx - scaledW) / 2f / density.density + 4f).dp
                    } else {
                        4.dp
                    }
                    val pageMarkAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DocBlue, paperInk.luminance() > 0.5f)

                    if (desktopViewMode && !drawModeActive) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (showRuler) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (desktopDarkPaper) Color(0xFF141923) else Color(0xFFF1F5F9))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    DesktopWordRuler(
                                        pageWidthDp = logicalPageWidthDp.coerceAtMost(380f),
                                        marginHorizontalDp = pageMetrics.marginHorizontalDp,
                                        paperInk = if (desktopDarkPaper) Color(0xFFE2E8F0) else Color(0xFF0F172A)
                                    )
                                }
                            }
                            EmbeddedDesktopWebCanvas(
                                sourceFilePath = tab.fileEntry.path,
                                isDirty = tab.isDirty,
                                isSpreadsheet = false,
                                accentColor = OfficeTokens.DocBlue,
                                darkPaper = desktopDarkPaper,
                                singlePageMode = isPageBreakView,
                                zoomPercent = (zoomScale * 100).roundToInt(),
                                docDocument = doc,
                                onDocPageCountChanged = { desktopTotalPages = it },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(docVScroll)
                            .horizontalScroll(docHScroll)
                            .padding(start = padStartDp, end = 4.dp, top = 8.dp, bottom = 36.dp)
                    ) {
                        // Uniform GPU-scaled page stack: every physical sheet keeps EXACT fixed width & height
                        Box(
                            modifier = Modifier.layout { measurable, _ ->
                                val placeable = measurable.measure(
                                    Constraints(
                                        minWidth = logicalWPx,
                                        maxWidth = logicalWPx,
                                        minHeight = pageHPx,
                                        maxHeight = Constraints.Infinity
                                    )
                                )
                                val outW = (placeable.width * effectiveScale).roundToInt().coerceAtLeast(1)
                                val outH = (placeable.height * effectiveScale).roundToInt().coerceAtLeast(1)
                                layout(outW, outH) {
                                    placeable.placeRelativeWithLayer(0, 0) {
                                        scaleX = effectiveScale
                                        scaleY = effectiveScale
                                        transformOrigin = TransformOrigin(0f, 0f)
                                    }
                                }
                            }
                        ) {
                            Column(
                                modifier = Modifier.width(logicalPageWidthDp.dp),
                                verticalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                if (showRuler) {
                                    DesktopWordRuler(
                                        pageWidthDp = logicalPageWidthDp,
                                        marginHorizontalDp = pageMetrics.marginHorizontalDp,
                                        paperInk = paperInk,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                }
                                paginatedPages.forEachIndexed { pIdx, page ->
                                    if (pIdx > 0) {
                                        val prevManual = paginatedPages[pIdx - 1].endedByManualBreak
                                        // Crisp Word desk gap separating discrete physical sheets
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(if (isPageBreakView) 28.dp else deskGapDp.dp)
                                                .drawBehind {
                                                    if (isPageBreakView) {
                                                        drawLine(
                                                            color = pageMarkAccent.copy(alpha = 0.75f),
                                                            start = Offset(0f, size.height / 2f),
                                                            end = Offset(size.width, size.height / 2f),
                                                            strokeWidth = 1.6.dp.toPx(),
                                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
                                                        )
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isPageBreakView) {
                                                Surface(
                                                    color = deskBg,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = "  Page ${page.pageNumber} of ${page.totalPages} • ${pageMetrics.paperLabel} (${pageMetrics.paperMmLabel})${if (prevManual) " • Manual Break" else ""}  ",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = pageMarkAccent
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Authentic discrete white A4/Letter/Legal/A5 physical paper sheet
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = logicalPageHeightDp.dp)
                                            .shadow(elevation = 8.dp, shape = RoundedCornerShape(2.dp))
                                            .background(paperBg, RoundedCornerShape(2.dp))
                                            .border(
                                                width = if (doc.pageSetup.showPageBorder) 1.5.dp else 0.75.dp,
                                                color = if (doc.pageSetup.showPageBorder) {
                                                    OfficeTokens.DocBlue.copy(alpha = 0.75f)
                                                } else {
                                                    Color.Black.copy(alpha = 0.14f)
                                                },
                                                shape = RoundedCornerShape(2.dp)
                                            )
                                    ) {
                                        if (doc.pageSetup.watermarkText.isNotBlank()) {
                                            Text(
                                                text = doc.pageSetup.watermarkText.uppercase(Locale.US),
                                                fontSize = 44.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = paperInk.copy(alpha = 0.055f),
                                                modifier = Modifier.align(Alignment.Center).rotate(-28f)
                                            )
                                        }

                                        // Subtle margin corner guide ticks in Page Break View (like MS Word crop marks!)
                                        if (isPageBreakView) {
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .padding(
                                                        start = pageMetrics.marginHorizontalDp.dp,
                                                        end = pageMetrics.marginHorizontalDp.dp,
                                                        top = pageMetrics.marginTopDp.dp,
                                                        bottom = pageMetrics.marginBottomDp.dp
                                                    )
                                                    .border(
                                                        0.6.dp,
                                                        pageMarkAccent.copy(alpha = 0.35f)
                                                    )
                                            )
                                        }

                                        // Real Top Header Zone
                                        if (doc.pageSetup.headerText.isNotBlank()) {
                                            Column(
                                                modifier = Modifier
                                                    .align(Alignment.TopCenter)
                                                    .fillMaxWidth()
                                                    .padding(
                                                        start = pageMetrics.marginHorizontalDp.dp,
                                                        end = pageMetrics.marginHorizontalDp.dp,
                                                        top = (pageMetrics.marginTopDp * 0.45f).coerceAtLeast(8f).dp
                                                    )
                                            ) {
                                                Text(
                                                    text = doc.pageSetup.headerText,
                                                    fontSize = 9.5.sp,
                                                    color = paperInk.copy(alpha = 0.48f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                HorizontalDivider(
                                                    color = paperInk.copy(alpha = 0.12f),
                                                    thickness = 0.5.dp,
                                                    modifier = Modifier.padding(top = 3.dp)
                                                )
                                            }
                                        }

                                        // Real Page Body Zone (exact Word margins!)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    start = pageMetrics.marginHorizontalDp.dp,
                                                    end = pageMetrics.marginHorizontalDp.dp,
                                                    top = (pageMetrics.marginTopDp + pageMetrics.headerZoneDp).dp,
                                                    bottom = (pageMetrics.marginBottomDp + pageMetrics.footerZoneDp).dp
                                                ),
                                            verticalArrangement = Arrangement.spacedBy(0.dp)
                                        ) {
                                            page.rows.forEach { rowPairs ->
                                                key(rowPairs.first().second.id) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                        verticalAlignment = Alignment.Top
                                                    ) {
                                                        rowPairs.forEach { (index, block) ->
                                                            val isSelected = !effectiveReadOnly && !drawModeActive && block.id == activeBlock?.id
                                                            val blockCommentsCount = doc.comments.count { it.blockId == block.id && !it.resolved }
                                                            val blockActiveRange = if (activeFindMatch?.blockId == block.id && activeFindMatch.tableRow < 0) activeFindMatch.range else null

                                                            Box(modifier = Modifier.weight(1f)) {
                                                                DocBlockRenderer(
                                                                    block = block,
                                                                    isOnlyEmptyBlock = doc.blocks.size == 1 && block.text.isEmpty(),
                                                                    lineNumber = if (doc.pageSetup.showLineNumbers) index + 1 else null,
                                                                    numberedOrdinal = numberedOrdinals[block.id] ?: (index + 1),
                                                                    isSelected = isSelected,
                                                                    readingMode = effectiveReadOnly || drawModeActive,
                                                                    zoomScale = zoomScale,
                                                                    showFormattingMarks = showFormattingMarks,
                                                                    paperInk = paperInk,
                                                                    commentCount = blockCommentsCount,
                                                                    findCompiled = compiledFind,
                                                                    activeFindRange = blockActiveRange,
                                                                    onSelectionChange = { range ->
                                                                        activeSelectionBlockId = block.id
                                                                        activeSelection = range
                                                                    },
                                                                    onSelect = {
                                                                        if (effectiveReadOnly) return@DocBlockRenderer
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
                                                                    onChangeBlockType = { _ -> },
                                                                    onOpenLink = { url ->
                                                                        runCatching { uriHandler.openUri(url) }
                                                                            .onFailure { Toast.makeText(context, "Invalid link: $url", Toast.LENGTH_SHORT).show() }
                                                                    },
                                                                    onTextChange = { newText ->
                                                                        onUpdateDoc(false) { d ->
                                                                            d.copy(blocks = d.blocks.map { b ->
                                                                                if (b.id == block.id) {
                                                                                    b.copy(
                                                                                        text = newText,
                                                                                        inlineSpans = shiftSpansOnTextEdit(b.inlineSpans, b.text, newText)
                                                                                    )
                                                                                } else b
                                                                            })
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
                                                                    onAddTableRow = {},
                                                                    onRemoveTableRow = {},
                                                                    onAddTableCol = {},
                                                                    onRemoveTableCol = {},
                                                                    onMoveUp = {},
                                                                    onMoveDown = {},
                                                                    onDelete = {}
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Quiet "Add paragraph" line ONLY on the last sheet when editing
                                            if (pIdx == paginatedPages.lastIndex && !effectiveReadOnly && !drawModeActive) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 8.dp)
                                                        .heightIn(min = 36.dp)
                                                        .clickable {
                                                            insertBlockAfterSelected(DocBlock(type = DocBlockType.PARAGRAPH, text = ""))
                                                        },
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    if (showFormattingMarks) {
                                                        Text("¶", fontSize = 11.sp, color = pageMarkAccent.copy(alpha = 0.4f))
                                                    }
                                                }
                                            }
                                        }

                                        // Real Bottom Footer Zone pinned accurately to the physical bottom margin
                                        if (doc.pageSetup.footerText.isNotBlank() || doc.pageSetup.showPageNumbers) {
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .padding(
                                                        start = pageMetrics.marginHorizontalDp.dp,
                                                        end = pageMetrics.marginHorizontalDp.dp,
                                                        bottom = (pageMetrics.marginBottomDp * 0.42f).coerceAtLeast(8f).dp
                                                    ),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = doc.pageSetup.footerText,
                                                    fontSize = 9.5.sp,
                                                    color = paperInk.copy(alpha = 0.48f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (doc.pageSetup.showPageNumbers) {
                                                    Text(
                                                        text = "Page ${page.pageNumber} of ${page.totalPages}",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = paperInk.copy(alpha = 0.52f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Normalized 0..1 freehand ink overlay spanning the scaled paper stack
                            if (drawModeActive || doc.inkStrokes.isNotEmpty()) {
                                DocInkCanvasOverlay(
                                    strokes = doc.inkStrokes,
                                    isDrawingActive = drawModeActive && !effectiveReadOnly,
                                    isEraser = inkIsEraser,
                                    activeColorHex = inkColorHex,
                                    activeWidthDp = inkWidthDp,
                                    isHighlighter = inkIsHighlighter,
                                    onAddStroke = { stroke ->
                                        onUpdateDoc(true) { d -> d.copy(inkStrokes = d.inkStrokes + stroke) }
                                    },
                                    onEraseAt = { nx, ny ->
                                        onUpdateDoc(false) { d ->
                                            val kept = d.inkStrokes.filterNot { st ->
                                                st.points.any { p ->
                                                    val dx = p.x - nx
                                                    val dy = p.y - ny
                                                    dx * dx + dy * dy <= 0.0018f
                                                }
                                            }
                                            if (kept.size == d.inkStrokes.size) d else d.copy(inkStrokes = kept)
                                        }
                                    },
                                    modifier = Modifier.matchParentSize()
                                )
                            }
                        } // end scaled page stack Box
                    } // end 2D scrollable viewport Box
                    } // end desktopViewMode / interactive page stack branch

                    // Read-Only Restriction banner (lets user unlock editing cleanly with 1 tap)
                    if (doc.isReadOnly && !readingMode) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .testTag("doc_readonly_banner"),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                            border = BorderStroke(0.8.dp, OfficeTokens.FolderAmber.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = OfficeTokens.FolderAmber, modifier = Modifier.size(16.dp))
                                Text("Read-Only Protection", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                TextButton(
                                    onClick = { onUpdateDoc(false) { it.copy(isReadOnly = false) } },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("Unlock", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DocBlue)
                                }
                            }
                        }
                    }

                    // Compact frosted-glass Draw Ink Palette bar when Freehand Draw mode is active
                    if (drawModeActive && !effectiveReadOnly) {
                        val inkPalette = listOf(
                            Triple("#185ABD", OfficeTokens.DocBlue, "Blue Pen"),
                            Triple("#DC2626", OfficeTokens.DangerRed, "Red Pen"),
                            Triple("#107C41", OfficeTokens.SheetGreen, "Green Pen"),
                            Triple("#0F172A", Color(0xFF0F172A), "Black Pen"),
                            Triple("#FACC15", Color(0xFFFACC15), "Yellow Highlighter")
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .testTag("doc_ink_toolbar"),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                inkPalette.forEach { (hex, clr, label) ->
                                    val isHl = hex == "#FACC15"
                                    val selected = !inkIsEraser && inkColorHex == hex && inkIsHighlighter == isHl
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(48.dp)
                                            .clickable {
                                                inkIsEraser = false
                                                inkIsHighlighter = isHl
                                                inkColorHex = hex
                                                inkWidthDp = if (isHl) 14f else 3.2f
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(if (selected) 24.dp else 18.dp)
                                                .clip(CircleShape)
                                                .background(if (isHl) clr.copy(alpha = 0.65f) else clr)
                                                .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.7f), CircleShape)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { inkIsEraser = !inkIsEraser },
                                    modifier = Modifier.testTag("ink_eraser_btn")
                                ) {
                                    Icon(Icons.Default.AutoFixOff, contentDescription = "Eraser", tint = if (inkIsEraser) OfficeTokens.DangerRed else MaterialTheme.colorScheme.onSurface)
                                }
                                IconButton(
                                    onClick = {
                                        onUpdateDoc(true) { d -> if (d.inkStrokes.isNotEmpty()) d.copy(inkStrokes = d.inkStrokes.dropLast(1)) else d }
                                    },
                                    modifier = Modifier.testTag("ink_undo_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.FormatIndentDecrease, contentDescription = "Undo Ink Stroke", tint = MaterialTheme.colorScheme.onSurface)
                                }
                                IconButton(
                                    onClick = { onUpdateDoc(true) { d -> d.copy(inkStrokes = emptyList()) } },
                                    modifier = Modifier.testTag("ink_clear_btn")
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear All Ink", tint = OfficeTokens.DangerRed)
                                }
                                TextButton(
                                    onClick = { drawModeActive = false },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ink_done_btn")
                                ) {
                                    Text("Done", fontWeight = FontWeight.Bold, color = OfficeTokens.DocBlue)
                                }
                            }
                        }
                    }
                } // end BoxWithConstraints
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
                        st = wordRibbonState,
                        cb = wordRibbonCallbacks
                    )
                    GroupedRibbonStrip(groups = groups, defaultAccent = OfficeTokens.DocBlue)
                }
            }
        )
    }

    // Exact WorkSuite full-screen File Backstage overlay
    OfficeBackstageOverlay(
        visible = showBackstage,
        tab = tab,
        liveStatsSummary = "${docStats.first} words • ${doc.blocks.size} blocks • ${doc.pageSetup.paperSize}",
        nativeExtLabel = "DOCX",
        onBack = { showBackstage = false },
        onGoHome = { showBackstage = false; onGoHome() },
        onSave = { onSave(); showBackstage = false },
        onSaveCopy = { onSaveCopy(); showBackstage = false },
        onExportPdfShare = { showBackstage = false; onExportFormat("PDF") },
        onSavePdfToDevice = { showBackstage = false; onSavePdfToDevice() },
        onExportNative = { showBackstage = false; onExportFormat("DOCX") },
        onOpenExportDialog = { showBackstage = false; onExportClick() },
        onRenameClick = { renameDocDraft = tab.fileEntry.title; showBackstage = false; showRenameDocDialog = true },
        onPropertiesClick = { showBackstage = false; showDocPropertiesDialog = true },
        onNewSameType = { showBackstage = false; onQuickCreateTab(OfficeFileType.DOC) },
        onLocalShare = onOpenLocalShare?.let { cb -> { showBackstage = false; cb() } },
        onPrintClick = onPrintClick?.let { cb -> { showBackstage = false; cb() } },
        onCloseTab = { showBackstage = false; onCloseOpenTab(tab.tabId) }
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
                applyInlineOrBlockFormat(
                    textColorHex = txtHex.ifBlank { "" },
                    highlightColorHex = hlHex.ifBlank { "" },
                    revNote = "Updated colors"
                )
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
                scrollToBlockIndex(0, coverBlocks.size + doc.blocks.size)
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
                if (idx >= 0) scrollToBlockIndex(idx, doc.blocks.size)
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
                if (idx >= 0) scrollToBlockIndex(idx, doc.blocks.size)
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
            onReplaceBlock = if (activeBlock != null && !effectiveReadOnly) {
                { generated ->
                    mutateSelectedBlock(recordUndo = true, revNote = "AI Copilot replace") { b ->
                        b.copy(text = generated, inlineSpans = emptyList())
                    }
                }
            } else null,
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

    if (showExactDesktopMonitor) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showExactDesktopMonitor = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            ExactDesktopViewer(
                title = tab.fileEntry.title,
                sourceFilePath = tab.fileEntry.path,
                isDirty = tab.isDirty,
                isSpreadsheet = false,
                accentColor = OfficeTokens.DocBlue,
                docDocument = doc,
                initialDarkPaper = desktopDarkPaper,
                initialSinglePage = isPageBreakView,
                onDismiss = { showExactDesktopMonitor = false }
            )
        }
    }
}

// Renders an individual rich document block (Text, Heading, List, Checklist, Table, Equation, Code, Signature, Quote, Callout, TOC, Footnote, Image, Divider, Page Break)
@Composable
private fun DocBlockRenderer(
    block: DocBlock,
    isOnlyEmptyBlock: Boolean = false,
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
    onSelectionChange: (TextRange) -> Unit = {},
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
    val indentDp = (block.style.indentLevel * 16).dp + block.style.leftIndentDp.dp
    val rightIndentDp = block.style.rightIndentDp.dp
    val highlightTransform = remember(findCompiled, activeFindRange, paperInk, block.inlineSpans, block.text) {
        if (findCompiled is CompiledPattern.Valid || block.inlineSpans.isNotEmpty() || '\t' in block.text) {
            SearchHighlightVisualTransformation(
                compiled = findCompiled,
                activeRange = activeFindRange,
                highlightBg = OfficeTokens.FolderAmber.copy(alpha = 0.44f),
                activeBg = OfficeTokens.SlideOrange.copy(alpha = 0.72f),
                highlightInk = paperInk,
                inlineSpans = block.inlineSpans
            )
        } else {
            VisualTransformation.None
        }
    }
    val headingTopPad = when (block.type) {
        DocBlockType.HEADING_1 -> 6.dp
        DocBlockType.HEADING_2 -> 4.dp
        DocBlockType.HEADING_3 -> 3.dp
        else -> 0.dp
    } + block.style.spaceBeforeDp.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = headingTopPad, bottom = block.style.spaceAfterDp.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Optional MS Word Layout -> Line Number Gutter
        if (lineNumber != null) {
            Text(
                text = "$lineNumber",
                fontSize = 9.sp,
                fontFamily = JetBrainsMonoFamily,
                color = paperInk.copy(alpha = 0.35f),
                modifier = Modifier.width(22.dp).padding(top = 4.dp)
            )
        }

        // Pure MS Word flow: NO chunky rounded blue cards or inline toolbars pushing lines apart!
        val isDarkPaper = paperInk.luminance() > 0.5f
        val docPaperAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DocBlue, isDarkPaper)
        val sheetPaperAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SheetGreen, isDarkPaper)

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = indentDp, end = rightIndentDp)
                .then(
                    if (block.style.paragraphBorder) {
                        Modifier.border(0.75.dp, paperInk.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
                    } else Modifier
                )
                .clickable(enabled = !readingMode, onClick = onSelect)
        ) {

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
                        textStyle = TextStyle(color = paperInk.copy(alpha = 0.7f), fontSize = 12.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(docPaperAccent),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
                DocBlockType.TABLE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .border(0.85.dp, paperInk.copy(alpha = 0.30f))
                    ) {
                        block.tableRows.forEachIndexed { rIdx, row ->
                            val rowBg = when {
                                rIdx == 0 && block.tableHeaderStyled -> docPaperAccent.copy(alpha = 0.14f)
                                block.tableBandedRows && rIdx % 2 == 1 -> paperInk.copy(alpha = 0.035f)
                                else -> Color.Transparent
                            }
                            // IntrinsicSize.Min + fillMaxHeight ensures EVERY column in a Word table row shares exact equal height!
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                row.forEachIndexed { cIdx, cellVal ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(rowBg)
                                            .border(0.5.dp, paperInk.copy(alpha = 0.24f))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        BasicTextField(
                                            value = cellVal,
                                            onValueChange = { onTableCellChange(rIdx, cIdx, it) },
                                            readOnly = readingMode,
                                            visualTransformation = highlightTransform,
                                            textStyle = TextStyle(
                                                color = paperInk,
                                                fontSize = 11.5.sp,
                                                lineHeight = 15.5.sp,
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
                        DocBlockType.TITLE -> block.style.fontSizeSp.coerceAtLeast(18f)
                        DocBlockType.HEADING_1 -> block.style.fontSizeSp.coerceAtLeast(14f)
                        DocBlockType.HEADING_2 -> block.style.fontSizeSp.coerceAtLeast(12.5f)
                        DocBlockType.HEADING_3 -> block.style.fontSizeSp.coerceAtLeast(11.5f)
                        DocBlockType.FOOTNOTE -> block.style.fontSizeSp.coerceAtMost(10.5f)
                        else -> block.style.fontSizeSp
                    }
                    val fontSize = if (block.style.superscript || block.style.subscript) baseSize * 0.78f else baseSize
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
                            .clip(RoundedCornerShape(if (isBoxedType) 6.dp else 0.dp))
                            .background(containerBg)
                            .padding(
                                start = (if (isBoxedType) 9 else 1).dp + block.style.firstLineIndentDp.dp,
                                end = if (isBoxedType) 9.dp else 1.dp,
                                top = if (isBoxedType) 6.dp else 0.dp,
                                bottom = if (isBoxedType) 6.dp else 0.dp
                            ),
                        verticalAlignment = Alignment.Top
                    ) {
                        when {
                            block.style.dropCap && block.text.isNotEmpty() -> {
                                Text(
                                    text = block.text.first().uppercase(),
                                    color = docPaperAccent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 36.sp,
                                    lineHeight = 36.sp,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                            block.type == DocBlockType.BULLET -> Text("${multiLevelBulletGlyph(block.style.indentLevel)}  ", color = docPaperAccent, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
                            block.type == DocBlockType.NUMBERED -> Text("${multiLevelNumberLabel(numberedOrdinal, block.style.indentLevel)} ", color = docPaperAccent, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
                            block.type == DocBlockType.CHECKLIST -> {
                                // Align checkbox flush with first line of text without inflating vertical row spacing
                                Icon(
                                    imageVector = if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                    contentDescription = "Toggle checklist item",
                                    tint = if (block.checked) sheetPaperAccent else paperInk.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .padding(top = 2.dp, end = 8.dp)
                                        .size(18.dp)
                                        .clickable(onClick = onToggleCheck)
                                )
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
                            // Local TextFieldValue buffer eliminates cursor jump & reports live selection for word-level rich formatting
                            var localTfv by remember(block.id) {
                                mutableStateOf(TextFieldValue(block.text, TextRange(block.text.length)))
                            }
                            LaunchedEffect(block.text) {
                                if (localTfv.text != block.text) {
                                    localTfv = localTfv.copy(
                                        text = block.text,
                                        selection = TextRange(
                                            localTfv.selection.start.coerceIn(0, block.text.length),
                                            localTfv.selection.end.coerceIn(0, block.text.length)
                                        )
                                    )
                                }
                            }
                            val displayTfv = if (block.style.allCaps) {
                                localTfv.copy(text = localTfv.text.uppercase(Locale.getDefault()))
                            } else localTfv
                            BasicTextField(
                                value = displayTfv,
                                onValueChange = { next ->
                                    val textChanged = next.text != localTfv.text
                                    localTfv = next
                                    onSelectionChange(next.selection)
                                    if (textChanged) onTextChange(next.text)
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
                                        if (localTfv.text.isEmpty() && !readingMode && isOnlyEmptyBlock) {
                                            Text("Start typing...", color = paperInk.copy(alpha = 0.35f), fontSize = fontSize.sp)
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

// Authentic MS Word Desktop horizontal ruler rendered directly above the physical A4 paper
@Composable
private fun DesktopWordRuler(
    pageWidthDp: Float,
    marginHorizontalDp: Float,
    paperInk: Color,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val rulerHeight = 20.dp
    // Compute cm scale for A4 (21.0 cm width)
    val cmWidthDp = pageWidthDp / 21f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(rulerHeight)
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(2.dp))
            .background(Color(0xFFE6E8EB), RoundedCornerShape(2.dp))
            .border(0.6.dp, Color(0xFFC4C8CC), RoundedCornerShape(2.dp))
            .drawBehind {
                val leftPx = marginHorizontalDp * density.density
                val rightPx = (pageWidthDp - marginHorizontalDp) * density.density
                val h = size.height

                // White background for the editable margin body (exact MS Word styling!)
                drawRect(
                    color = Color.White,
                    topLeft = Offset(leftPx, 0f),
                    size = Size((rightPx - leftPx).coerceAtLeast(0f), h)
                )

                // Margin guide boundary lines
                drawLine(
                    color = Color(0xFF888E94),
                    start = Offset(leftPx, 0f),
                    end = Offset(leftPx, h),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = Color(0xFF888E94),
                    start = Offset(rightPx, 0f),
                    end = Offset(rightPx, h),
                    strokeWidth = 1.dp.toPx()
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val leftPx = marginHorizontalDp * density.density
            val rightPx = (pageWidthDp - marginHorizontalDp) * density.density
            val stepPx = cmWidthDp * density.density
            val numSteps = (pageWidthDp / cmWidthDp).toInt()

            // Subtle tick marks along the bottom border
            for (step in 0..numSteps) {
                val x = step * stepPx
                val tickH = if (step % 2 == 0) h * 0.40f else h * 0.22f
                drawLine(
                    color = Color(0xFF6E747A),
                    start = Offset(x, h - tickH),
                    end = Offset(x, h),
                    strokeWidth = 0.75.dp.toPx()
                )
            }

            // First line indent triangle (downward pointing blue triangle at left margin)
            val pathDown = Path().apply {
                moveTo(leftPx - 4.dp.toPx(), 0f)
                lineTo(leftPx + 4.dp.toPx(), 0f)
                lineTo(leftPx, 5.5.dp.toPx())
                close()
            }
            drawPath(pathDown, color = Color(0xFF005FB8))

            // Left indent marker (upward pointing blue triangle at left margin)
            val pathUp = Path().apply {
                moveTo(leftPx, h - 5.5.dp.toPx())
                lineTo(leftPx - 4.dp.toPx(), h)
                lineTo(leftPx + 4.dp.toPx(), h)
                close()
            }
            drawPath(pathUp, color = Color(0xFF005FB8))

            // Right indent marker (upward pointing blue triangle at right margin)
            val pathRightUp = Path().apply {
                moveTo(rightPx, h - 5.5.dp.toPx())
                lineTo(rightPx - 4.dp.toPx(), h)
                lineTo(rightPx + 4.dp.toPx(), h)
                close()
            }
            drawPath(pathRightUp, color = Color(0xFF005FB8))
        }

        // Numerals displayed relative to the body text area (0 at left margin, 1, 2, 3... cm)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val totalSteps = (pageWidthDp / cmWidthDp).toInt()
            for (i in 0..totalSteps) {
                val distFromLeftMarginCm = (i * cmWidthDp - marginHorizontalDp) / cmWidthDp
                val roundedCm = kotlin.math.round(distFromLeftMarginCm).toInt()
                if (distFromLeftMarginCm > 0.4f && roundedCm % 2 == 0 && (i * cmWidthDp) < (pageWidthDp - marginHorizontalDp - 10f)) {
                    Box(
                        modifier = Modifier.offset(x = (i * cmWidthDp - 5f).dp)
                    ) {
                        Text(
                            text = "$roundedCm",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF3B4045)
                        )
                    }
                }
            }
        }
    }
}
