package shree.office.officesuite

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.text.TextRange
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.DocRevision
import shree.office.model.HorizontalAlign
import shree.office.model.PaperTheme
import shree.office.model.RibbonDockPosition
import shree.office.model.SuiteRibbonConfig
import shree.office.model.TextFormatStyle
import shree.office.model.newUid
import kotlin.math.roundToInt

// Stable tab-scoped Writer state holder that isolates document editing, selection,
// page scroll tracking, and all 45+ callbacks from parent WorkspaceHost recompositions.
@Stable
internal class WsWriterHostBridge(
    initialDoc: DocDocument,
    initialTitle: String,
    initialCanUndo: Boolean,
    initialCanRedo: Boolean,
    initialWordRibbonConfig: SuiteRibbonConfig,
    initialRibbonDockPosition: RibbonDockPosition,
    private val clipboardManager: ClipboardManager,
    val onUpdateDocAction: (doc: DocDocument, coalesceKey: String?) -> Unit,
    val onToggleRibbonDock: () -> Unit,
    val onOpenBackstageRecent: () -> Unit,
    val onOpenExportDialog: () -> Unit,
    val onOpenAiStudio: () -> Unit,
    val onOpenMasterCommands: () -> Unit,
    val onPickPicture: () -> Unit,
    val onStartVoiceDictationAction: () -> Unit,
    val onReadAloudAction: (String) -> Unit,
    val onUndoAction: () -> Unit,
    val onRedoAction: () -> Unit,
    val onToast: (String) -> Unit
) {
    // Host-synchronized document metadata and capability flags
    var doc by mutableStateOf(initialDoc)
    var lastPushedDoc: DocDocument? = null
    var documentTitle by mutableStateOf(initialTitle)
    var canUndo by mutableStateOf(initialCanUndo)
    var canRedo by mutableStateOf(initialCanRedo)
    var wordRibbonConfig by mutableStateOf(initialWordRibbonConfig)
    var ribbonDockPosition by mutableStateOf(initialRibbonDockPosition)
    var showAiFloatingBubble by mutableStateOf(true)

    // Scoped Writer UI, viewport, drawing, and dialog states
    var activeBlockIndex by mutableIntStateOf(0)
    var writerSelection by mutableStateOf(TextRange.Zero)
    var writerTab by mutableStateOf(WsWriterRibbonTab.HOME)
    var writerViewMode by mutableStateOf(WsWriterViewMode.PRINT_LAYOUT)
    var writerShowRuler by mutableStateOf(true)
    var writerShowMarks by mutableStateOf(false)
    var writerZoomPercent by mutableIntStateOf(100)
    var writerCurrentPage by mutableIntStateOf(1)
    var writerTotalPages by mutableIntStateOf(1)
    var writerJumpPage by mutableStateOf<Int?>(null)
    var writerDrawKind by mutableStateOf(WsWriterDrawKind.SELECT)
    var writerDrawColorHex by mutableStateOf("#185ABD")
    var writerDrawWidthPt by mutableFloatStateOf(2.6f)
    var writerSearchQuery by mutableStateOf("")
    var writerFormatPainter by mutableStateOf<TextFormatStyle?>(null)
    var writerClipboardBlock by mutableStateOf<DocBlock?>(null)
    var writerDialog by mutableStateOf<String?>(null)

    val safeBlockIndex: Int
        get() = activeBlockIndex.coerceIn(0, (doc.blocks.size - 1).coerceAtLeast(0))

    val activeBlock: DocBlock
        get() = doc.blocks.getOrElse(safeBlockIndex) { DocBlock() }

    // Synchronizes external document mutations (Undo/Redo, Voice, AI) while skipping self-pushed instances
    fun syncFromExternalDoc(nextDoc: DocDocument) {
        if (nextDoc !== lastPushedDoc && nextDoc != doc) {
            doc = nextDoc
        }
    }

    // Applies an immutable document edit when editable, appends optional revision entry, and forwards to ViewModel
    fun mutateDoc(
        summary: String? = null,
        coalesceKey: String? = null,
        allowWhenReadOnly: Boolean = false,
        transform: (DocDocument) -> DocDocument
    ): Boolean {
        if (doc.hasLoadError) {
            onToast("Recovery mode is read-only")
            return false
        }
        if (doc.isReadOnly && !allowWhenReadOnly) {
            onToast("Document is read-only")
            return false
        }
        val next = transform(doc)
        val withRev = if (next.trackChangesEnabled && summary != null) {
            next.copy(revisions = (next.revisions + DocRevision(summary = summary)).takeLast(40))
        } else next
        if (withRev == doc) return false
        lastPushedDoc = withRev
        doc = withRev
        onUpdateDocAction(withRev, coalesceKey)
        return true
    }

    // Pre-allocated Writer action callbacks reused across every frame and keystroke
    private val cbJumpHandled: () -> Unit = { writerJumpPage = null }
    private val cbSelectRibbonTab: (WsWriterRibbonTab) -> Unit = { writerTab = it }
    private val cbSelectBlock: (Int) -> Unit = { idx ->
        if (idx != activeBlockIndex) writerSelection = TextRange.Zero
        activeBlockIndex = idx
        val fp = writerFormatPainter
        if (fp != null) {
            val applied = mutateDoc("Applied Format Painter") { d ->
                val list = d.blocks.toMutableList()
                if (idx in list.indices) list[idx] = list[idx].copy(style = fp)
                d.copy(blocks = list)
            }
            writerFormatPainter = null
            if (applied) onToast("Style applied")
        }
    }
    private val cbSelectionChanged: (Int, TextRange) -> Unit = { idx, rng ->
        if (idx == safeBlockIndex) writerSelection = rng
    }
    private val cbUndo: () -> Unit = {
        onUndoAction()
        writerSelection = TextRange.Zero
    }
    private val cbRedo: () -> Unit = {
        onRedoAction()
        writerSelection = TextRange.Zero
    }
    private val cbUpdateBlockText: (Int, String) -> Unit = { idx, txt ->
        if (txt.contains('\n')) {
            val parts = txt.split('\n')
            val firstLen = parts.first().length
            val lastPart = parts.last()
            val lastStartInTxt = txt.length - lastPart.length
            val insertedCount = parts.size - 1
            if (mutateDoc(summary = if (insertedCount == 1) "New paragraph" else "Pasted ${parts.size} paragraphs") { d ->
                val list = d.blocks.toMutableList()
                if (idx in list.indices) {
                    val cur = list[idx]
                    // Preserve inline formatting spans on the first and last segments when splitting across newlines
                    val firstHalfSpans = cur.inlineSpans.mapNotNull { sp ->
                        val s = sp.start.coerceIn(0, firstLen)
                        val e = sp.end.coerceIn(0, firstLen)
                        if (e > s) sp.copy(start = s, end = e) else null
                    }
                    val lastHalfSpans = cur.inlineSpans.mapNotNull { sp ->
                        val s = (sp.start - lastStartInTxt).coerceIn(0, lastPart.length)
                        val e = (sp.end - lastStartInTxt).coerceIn(0, lastPart.length)
                        if (e > s) sp.copy(start = s, end = e) else null
                    }
                    list[idx] = cur.copy(text = parts.first(), inlineSpans = firstHalfSpans)
                    val nextType = when (cur.type) {
                        DocBlockType.BULLET, DocBlockType.NUMBERED, DocBlockType.CHECKLIST -> cur.type
                        else -> DocBlockType.PARAGRAPH
                    }
                    val extraBlocks = ArrayList<DocBlock>(insertedCount)
                    for (pIdx in 1 until parts.size) {
                        val isLast = pIdx == parts.lastIndex
                        extraBlocks.add(
                            DocBlock(
                                type = nextType,
                                text = parts[pIdx],
                                style = cur.style,
                                inlineSpans = if (isLast) lastHalfSpans else emptyList()
                            )
                        )
                    }
                    list.addAll(idx + 1, extraBlocks)
                }
                d.copy(blocks = list)
            }) {
                writerSelection = TextRange.Zero
                activeBlockIndex = (idx + insertedCount).coerceAtMost((doc.blocks.size - 1).coerceAtLeast(0))
            }
        } else {
            val maxLen = txt.length
            writerSelection = TextRange(
                writerSelection.start.coerceIn(0, maxLen),
                writerSelection.end.coerceIn(0, maxLen)
            )
            val existing = doc.blocks.getOrNull(idx)
            if (existing != null && existing.text != txt) {
                // Coalesce rapid plain-text typing on the same block to avoid pushing per-character undo snapshots
                mutateDoc(coalesceKey = "doc_text_${existing.id}") { d ->
                    val cur = d.blocks.getOrNull(idx) ?: return@mutateDoc d
                    if (cur.text == txt) return@mutateDoc d
                    val list = d.blocks.toMutableList()
                    val adjustedSpans = adjustInlineSpansOnTextEdit(cur.inlineSpans, cur.text, txt)
                    list[idx] = cur.copy(text = txt, inlineSpans = adjustedSpans)
                    d.copy(blocks = list)
                }
            }
        }
    }
    private val cbUpdateTableCell: (Int, Int, Int, String) -> Unit = { blkIdx, r, c, v ->
        mutateDoc { d ->
            val list = d.blocks.toMutableList()
            val blk = list.getOrNull(blkIdx) ?: return@mutateDoc d
            val rows = blk.tableRows.mapIndexed { ri, row ->
                if (ri == r) row.mapIndexed { ci, cell -> if (ci == c) v else cell } else row
            }
            val cells = blk.tableCells.mapIndexed { ri, row ->
                if (ri == r) row.mapIndexed { ci, cell -> if (ci == c) cell.copy(text = v) else cell } else row
            }
            list[blkIdx] = blk.copy(tableRows = rows, tableCells = cells)
            d.copy(blocks = list)
        }
    }
    // English: Contextual table operations for Word tables (insert/delete rows/columns, table styles, delete table)
    private val cbMutateTable: (Int, String, Int, Int) -> Unit = { blkIdx, action, targetRow, targetCol ->
        mutateDoc { d ->
            val list = d.blocks.toMutableList()
            val blk = list.getOrNull(blkIdx) ?: return@mutateDoc d
            val isRich = blk.tableCells.isNotEmpty()
            val numRows = if (isRich) blk.tableCells.size else blk.tableRows.size
            val numCols = if (isRich) (blk.tableCells.firstOrNull()?.size ?: 0) else (blk.tableRows.firstOrNull()?.size ?: 0)
            if (numRows == 0 || numCols == 0) return@mutateDoc d

            when (action) {
                "INSERT_ROW_ABOVE", "INSERT_ROW_BELOW" -> {
                    val insertIdx = if (action == "INSERT_ROW_ABOVE") targetRow.coerceIn(0, numRows) else (targetRow + 1).coerceIn(0, numRows)
                    val newPlainRow = List(numCols) { "" }
                    val newRichRow = List(numCols) { shree.office.model.DocTableCell(text = "") }
                    val nextPlain = blk.tableRows.toMutableList().apply { add(insertIdx.coerceIn(0, size), newPlainRow) }
                    val nextRich = if (isRich) blk.tableCells.toMutableList().apply { add(insertIdx.coerceIn(0, size), newRichRow) } else emptyList()
                    list[blkIdx] = blk.copy(tableRows = nextPlain, tableCells = nextRich)
                }
                "INSERT_COL_LEFT", "INSERT_COL_RIGHT" -> {
                    val insertIdx = if (action == "INSERT_COL_LEFT") targetCol.coerceIn(0, numCols) else (targetCol + 1).coerceIn(0, numCols)
                    val nextPlain = blk.tableRows.map { r ->
                        r.toMutableList().apply { add(insertIdx.coerceIn(0, size), "") }
                    }
                    val nextRich = if (isRich) {
                        blk.tableCells.map { r ->
                            r.toMutableList().apply { add(insertIdx.coerceIn(0, size), shree.office.model.DocTableCell(text = "")) }
                        }
                    } else emptyList()
                    val nextColWidths = if (blk.tableColWidthsPct.isNotEmpty()) {
                        val equalW = 100f / (numCols + 1)
                        List(numCols + 1) { equalW }
                    } else emptyList()
                    list[blkIdx] = blk.copy(tableRows = nextPlain, tableCells = nextRich, tableColWidthsPct = nextColWidths)
                }
                "DELETE_ROW" -> {
                    if (numRows <= 1) {
                        list.removeAt(blkIdx)
                        if (list.isEmpty()) list.add(DocBlock())
                    } else {
                        val rDel = targetRow.coerceIn(0, numRows - 1)
                        val nextPlain = blk.tableRows.filterIndexed { i, _ -> i != rDel }
                        val nextRich = if (isRich) blk.tableCells.filterIndexed { i, _ -> i != rDel } else emptyList()
                        list[blkIdx] = blk.copy(tableRows = nextPlain, tableCells = nextRich)
                    }
                }
                "DELETE_COL" -> {
                    if (numCols <= 1) {
                        list.removeAt(blkIdx)
                        if (list.isEmpty()) list.add(DocBlock())
                    } else {
                        val cDel = targetCol.coerceIn(0, numCols - 1)
                        val nextPlain = blk.tableRows.map { r -> r.filterIndexed { i, _ -> i != cDel } }
                        val nextRich = if (isRich) blk.tableCells.map { r -> r.filterIndexed { i, _ -> i != cDel } } else emptyList()
                        val nextColWidths = if (blk.tableColWidthsPct.isNotEmpty()) {
                            val equalW = 100f / (numCols - 1)
                            List(numCols - 1) { equalW }
                        } else emptyList()
                        list[blkIdx] = blk.copy(tableRows = nextPlain, tableCells = nextRich, tableColWidthsPct = nextColWidths)
                    }
                }
                "DELETE_TABLE" -> {
                    list.removeAt(blkIdx)
                    if (list.isEmpty()) list.add(DocBlock())
                }
                "TOGGLE_HEADER" -> {
                    list[blkIdx] = blk.copy(tableHeaderStyled = !blk.tableHeaderStyled)
                }
                "TOGGLE_BANDED" -> {
                    list[blkIdx] = blk.copy(tableBandedRows = !blk.tableBandedRows)
                }
            }
            d.copy(blocks = list)
        }
        activeBlockIndex = activeBlockIndex.coerceIn(0, (doc.blocks.size - 1).coerceAtLeast(0))
    }
    private val cbToggleChecklist: (Int) -> Unit = { idx ->
        mutateDoc { d ->
            val list = d.blocks.toMutableList()
            if (idx in list.indices) list[idx] = list[idx].copy(checked = !list[idx].checked)
            d.copy(blocks = list)
        }
    }
    private val cbAddParagraphAfter: (Int) -> Unit = { idx ->
        if (mutateDoc("Added paragraph") { d ->
            val list = d.blocks.toMutableList()
            list.add((idx + 1).coerceIn(0, list.size), DocBlock())
            d.copy(blocks = list)
        }) {
            activeBlockIndex = idx + 1
        }
    }
    private val cbAddInkStroke: (shree.office.model.InkStroke) -> Unit = { stroke ->
        mutateDoc { it.copy(inkStrokes = it.inkStrokes + stroke) }
    }
    private val cbEraseInkNear: (Float, Float, Int) -> Unit = { nx, ny, pageNum ->
        mutateDoc { d ->
            d.copy(inkStrokes = d.inkStrokes.filterNot { st ->
                st.pageNumber == pageNum &&
                    st.points.any { kotlin.math.hypot((it.x - nx).toDouble(), (it.y - ny).toDouble()) < 0.045 }
            })
        }
    }
    private val cbPinchZoom: (Float) -> Unit = { factor ->
        val base = if (writerZoomPercent <= 0) 100f else writerZoomPercent.toFloat()
        writerZoomPercent = (base * factor).roundToInt().coerceIn(50, 180)
    }
    private val cbPageChanged: (Int, Int) -> Unit = { cur, tot ->
        if (writerCurrentPage != cur) writerCurrentPage = cur
        if (writerTotalPages != tot) writerTotalPages = tot
    }
    private val cbUpdateBlockStyle: (TextFormatStyle.() -> TextFormatStyle) -> Unit = { transform ->
        val idx = safeBlockIndex
        val curBlk = activeBlock
        val sel = writerSelection
        val applyInline = !sel.collapsed && sel.min < curBlk.text.length
        mutateDoc(if (applyInline) "Formatted selection" else "Formatted paragraph") { d ->
            val list = d.blocks.toMutableList()
            if (list.isEmpty()) list.add(DocBlock())
            val cur = list[idx]
            list[idx] = if (applyInline) {
                applyStyleDeltaToRange(cur, sel.min, sel.max, transform)
            } else {
                cur.copy(style = cur.style.transform())
            }
            d.copy(blocks = list)
        }
    }
    private val cbApplyBlockType: (DocBlockType) -> Unit = { bt ->
        val idx = safeBlockIndex
        mutateDoc("Applied ${bt.label}") { d ->
            val list = d.blocks.toMutableList()
            if (list.isEmpty()) list.add(DocBlock())
            val cur = list[idx]
            val nextStyle = when (bt) {
                DocBlockType.TITLE -> cur.style.copy(fontSizeSp = 22f, bold = true, align = HorizontalAlign.CENTER)
                DocBlockType.SUBTITLE -> cur.style.copy(fontSizeSp = 14f, italic = true, bold = false)
                DocBlockType.HEADING_1 -> cur.style.copy(fontSizeSp = 17f, bold = true, spaceBeforeDp = 8f)
                DocBlockType.HEADING_2 -> cur.style.copy(fontSizeSp = 14.5f, bold = true, spaceBeforeDp = 6f)
                DocBlockType.HEADING_3 -> cur.style.copy(fontSizeSp = 13f, bold = true, spaceBeforeDp = 4f)
                DocBlockType.PARAGRAPH -> cur.style.copy(fontSizeSp = 11f, bold = false, italic = false)
                else -> cur.style
            }
            list[idx] = cur.copy(type = bt, style = nextStyle)
            d.copy(blocks = list)
        }
    }
    private val cbClearFormatting: () -> Unit = {
        val idx = safeBlockIndex
        val sel = writerSelection
        val clearInline = !sel.collapsed && sel.min < activeBlock.text.length
        mutateDoc("Cleared formatting") { d ->
            val list = d.blocks.toMutableList()
            if (list.isNotEmpty()) {
                val cur = list[idx]
                list[idx] = if (clearInline) {
                    clearInlineSpansInRange(cur, sel.min, sel.max)
                } else {
                    cur.copy(style = TextFormatStyle(), inlineSpans = emptyList())
                }
            }
            d.copy(blocks = list)
        }
        onToast(if (clearInline) "Selection formatting cleared" else "Formatting cleared")
    }
    private val cbChangeCase: (WsChangeCaseMode) -> Unit = { mode ->
        val idx = safeBlockIndex
        val sel = writerSelection
        val hasSelection = !sel.collapsed && sel.min < activeBlock.text.length
        // Apply case change only to the highlighted substring when text is selected, otherwise whole block
        mutateDoc("Changed case") { d ->
            val list = d.blocks.toMutableList()
            if (list.isNotEmpty()) {
                val cur = list[idx]
                val nextText = if (hasSelection) {
                    val s = sel.min.coerceIn(0, cur.text.length)
                    val e = sel.max.coerceIn(s, cur.text.length)
                    val transformed = applyChangeCase(cur.text.substring(s, e), mode)
                    cur.text.substring(0, s) + transformed + cur.text.substring(e)
                } else {
                    applyChangeCase(cur.text, mode)
                }
                val adjustedSpans = adjustInlineSpansOnTextEdit(cur.inlineSpans, cur.text, nextText)
                list[idx] = cur.copy(text = nextText, inlineSpans = adjustedSpans)
            }
            d.copy(blocks = list)
        }
    }
    private val cbClipboard: (String) -> Unit = { op ->
        val idx = safeBlockIndex
        val curBlk = activeBlock
        val sel = writerSelection
        val hasSelection = !sel.collapsed && sel.min < curBlk.text.length
        when (op) {
            "COPY" -> {
                if (hasSelection) {
                    val s = sel.min.coerceIn(0, curBlk.text.length)
                    val e = sel.max.coerceIn(s, curBlk.text.length)
                    val snippet = curBlk.text.substring(s, e)
                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(snippet))
                    writerClipboardBlock = null
                    onToast("Selection copied")
                } else {
                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(curBlk.text))
                    writerClipboardBlock = curBlk
                    onToast("Paragraph copied")
                }
            }
            "CUT" -> {
                if (hasSelection) {
                    val s = sel.min.coerceIn(0, curBlk.text.length)
                    val e = sel.max.coerceIn(s, curBlk.text.length)
                    val snippet = curBlk.text.substring(s, e)
                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(snippet))
                    writerClipboardBlock = null
                    if (mutateDoc("Cut selection") { d ->
                        val list = d.blocks.toMutableList()
                        if (idx in list.indices) {
                            val updatedText = list[idx].text.removeRange(s, e)
                            val updatedSpans = adjustInlineSpansOnTextEdit(list[idx].inlineSpans, list[idx].text, updatedText)
                            list[idx] = list[idx].copy(text = updatedText, inlineSpans = updatedSpans)
                        }
                        d.copy(blocks = list)
                    }) {
                        writerSelection = TextRange(s)
                        onToast("Selection cut")
                    }
                } else {
                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(curBlk.text))
                    writerClipboardBlock = curBlk
                    if (mutateDoc("Cut paragraph") { d ->
                        val list = d.blocks.toMutableList()
                        if (list.size > 1) list.removeAt(idx) else list[0] = DocBlock()
                        d.copy(blocks = list)
                    }) {
                        activeBlockIndex = (idx - 1).coerceAtLeast(0)
                        writerSelection = TextRange.Zero
                        onToast("Paragraph cut")
                    }
                }
            }
            "PASTE", "PASTE_PLAIN" -> {
                val clipText = clipboardManager.getText()?.text.orEmpty()
                val storedBlock = writerClipboardBlock?.takeIf { clipText.isEmpty() || clipText == it.text }
                if (hasSelection || (storedBlock == null && clipText.isNotEmpty())) {
                    // Paste inline at the active cursor or replace the selected substring
                    val insertStr = if (op == "PASTE_PLAIN") clipText else (storedBlock?.text ?: clipText)
                    val s = sel.min.coerceIn(0, curBlk.text.length)
                    val e = sel.max.coerceIn(s, curBlk.text.length)
                    if (mutateDoc("Pasted text") { d ->
                        val list = d.blocks.toMutableList()
                        if (idx in list.indices) {
                            val nextText = list[idx].text.substring(0, s) + insertStr + list[idx].text.substring(e)
                            val updatedSpans = adjustInlineSpansOnTextEdit(list[idx].inlineSpans, list[idx].text, nextText)
                            list[idx] = list[idx].copy(text = nextText, inlineSpans = updatedSpans)
                        }
                        d.copy(blocks = list)
                    }) {
                        writerSelection = TextRange(s + insertStr.length)
                        onToast(if (op == "PASTE_PLAIN") "Pasted plain text" else "Pasted")
                    }
                } else {
                    val src = storedBlock ?: DocBlock(text = clipText)
                    val insertBlk = if (op == "PASTE_PLAIN") DocBlock(text = src.text) else src.copy(id = newUid("blk"))
                    if (mutateDoc("Pasted paragraph") { d ->
                        val list = d.blocks.toMutableList()
                        list.add((idx + 1).coerceIn(0, list.size), insertBlk)
                        d.copy(blocks = list)
                    }) {
                        activeBlockIndex = idx + 1
                        writerSelection = TextRange.Zero
                        onToast(if (op == "PASTE_PLAIN") "Pasted plain text" else "Pasted")
                    }
                }
            }
            "FORMAT_PAINTER" -> {
                val fp = writerFormatPainter
                if (fp == null) {
                    if (!doc.isReadOnly && !doc.hasLoadError) {
                        writerFormatPainter = curBlk.style
                        onToast("Style copied — tap any paragraph to apply")
                    } else {
                        onToast(if (doc.hasLoadError) "Recovery mode is read-only" else "Document is read-only")
                    }
                } else {
                    val applied = mutateDoc("Applied Format Painter") { d ->
                        val list = d.blocks.toMutableList()
                        if (list.isNotEmpty()) list[idx] = list[idx].copy(style = fp)
                        d.copy(blocks = list)
                    }
                    writerFormatPainter = null
                    if (applied) onToast("Style applied")
                }
            }
        }
    }
    private val cbParagraphTool: (WsParagraphToolAction) -> Unit = { action ->
        var msg = ""
        if (mutateDoc(action.name) { d ->
            val (nextDoc, resultMsg) = d.applyParagraphTool(action, safeBlockIndex)
            msg = resultMsg
            nextDoc
        } && msg.isNotBlank()) {
            onToast(msg)
        }
    }
    private val cbSortParagraphs: (Boolean) -> Unit = { asc ->
        if (mutateDoc(if (asc) "Sorted A–Z" else "Sorted Z–A") { d ->
            val structuralTypes = setOf(
                DocBlockType.TABLE,
                DocBlockType.IMAGE,
                DocBlockType.PAGE_BREAK,
                DocBlockType.DIVIDER,
                DocBlockType.TOC
            )
            val result = d.blocks.toMutableList()
            var runStart = 0
            while (runStart < result.size) {
                while (runStart < result.size && result[runStart].type in structuralTypes) runStart++
                var runEnd = runStart
                while (runEnd < result.size && result[runEnd].type !in structuralTypes) runEnd++
                if (runEnd - runStart > 1) {
                    val segment = result.subList(runStart, runEnd)
                    val sortedSeg = if (asc) {
                        segment.sortedBy { it.text.lowercase() }
                    } else {
                        segment.sortedByDescending { it.text.lowercase() }
                    }
                    for (i in sortedSeg.indices) {
                        result[runStart + i] = sortedSeg[i]
                    }
                }
                runStart = runEnd
            }
            d.copy(blocks = result)
        }) {
            onToast(if (asc) "Sorted A → Z" else "Sorted Z → A")
        }
    }
    private val cbToggleRuler: () -> Unit = { writerShowRuler = !writerShowRuler }
    private val cbToggleFormattingMarks: () -> Unit = { writerShowMarks = !writerShowMarks }
    private val cbSetViewMode: (WsWriterViewMode) -> Unit = { writerViewMode = it; onToast(it.label) }
    private val cbSetZoom: (Int) -> Unit = { writerZoomPercent = it }
    private val cbOpenDialog: (String) -> Unit = { writerDialog = it }
    private val cbInsertBlock: (DocBlockType, String) -> Unit = { bt, txt ->
        val idx = safeBlockIndex
        if (mutateDoc("Inserted ${bt.label}") { d ->
            val list = d.blocks.toMutableList()
            list.add((idx + 1).coerceIn(0, list.size), DocBlock(type = bt, text = txt))
            d.copy(blocks = list)
        }) {
            activeBlockIndex = idx + 1
        }
    }
    private val cbInsertField: (String) -> Unit = { fKey ->
        val idx = safeBlockIndex
        val sel = writerSelection
        val value = doc.applyQuickField(fKey, documentTitle)
        // Insert quick field at active cursor/selection instead of always appending at the end
        if (mutateDoc("Inserted field") { d ->
            val list = d.blocks.toMutableList()
            if (list.isEmpty()) {
                list.add(DocBlock(text = value))
            } else {
                val cur = list[idx]
                val s = sel.min.coerceIn(0, cur.text.length)
                val e = sel.max.coerceIn(s, cur.text.length)
                val nextText = if (cur.text.isBlank()) value
                else cur.text.substring(0, s) + value + cur.text.substring(e)
                val updatedSpans = adjustInlineSpansOnTextEdit(cur.inlineSpans, cur.text, nextText)
                list[idx] = cur.copy(text = nextText, inlineSpans = updatedSpans)
            }
            d.copy(blocks = list)
        }) {
            writerSelection = TextRange((sel.min + value.length).coerceAtLeast(0))
        }
    }
    private val cbInsertShapeBadge: (String) -> Unit = { sh ->
        val idx = safeBlockIndex
        if (mutateDoc("Inserted $sh") { d ->
            val list = d.blocks.toMutableList()
            list.add((idx + 1).coerceIn(0, list.size), DocBlock(type = DocBlockType.CALLOUT, text = "■ $sh\nAdd details here."))
            d.copy(blocks = list)
        }) {
            activeBlockIndex = idx + 1
        }
    }
    private val cbSelectDrawKind: (WsWriterDrawKind) -> Unit = { writerDrawKind = it }
    private val cbSelectDrawColor: (String) -> Unit = { writerDrawColorHex = it }
    private val cbSelectDrawWidth: (Float) -> Unit = { writerDrawWidthPt = it }
    private val cbClearInk: () -> Unit = {
        if (mutateDoc("Cleared ink") { it.copy(inkStrokes = emptyList()) }) {
            onToast("Ink cleared")
        }
    }
    private val cbApplyTheme: (WsWriterThemePreset) -> Unit = { preset ->
        mutateDoc("Theme ${preset.name}") { it.applyWriterTheme(preset) }
        onToast("Theme: ${preset.name}")
    }
    private val cbApplyStyleSet: (WsWriterStyleSet) -> Unit = { ss ->
        mutateDoc("Style Set ${ss.name}") { it.applyWriterStyleSet(ss) }
        onToast("Style Set: ${ss.name}")
    }
    private val cbApplyMarginPreset: (String) -> Unit = { m ->
        mutateDoc("Margins $m") { it.applyMarginPreset(m) }
        onToast("Margins: $m")
    }
    private val cbSetOrientation: (Boolean) -> Unit = { land ->
        mutateDoc("Orientation") { it.copy(pageSetup = it.pageSetup.copy(isLandscape = land)) }
    }
    private val cbSetPaperSize: (String) -> Unit = { sz ->
        mutateDoc("Paper $sz") { it.copy(pageSetup = it.pageSetup.copy(paperSize = sz)) }
    }
    private val cbSetColumns: (Int) -> Unit = { cols ->
        mutateDoc("Columns $cols") { it.copy(pageSetup = it.pageSetup.copy(columnCount = cols)) }
    }
    private val cbToggleLineNumbers: () -> Unit = {
        mutateDoc("Line numbers") { it.copy(pageSetup = it.pageSetup.copy(showLineNumbers = !it.pageSetup.showLineNumbers)) }
    }
    private val cbTogglePageBorder: () -> Unit = {
        mutateDoc("Page border") { it.copy(pageSetup = it.pageSetup.copy(showPageBorder = !it.pageSetup.showPageBorder)) }
    }
    private val cbSetPaperTheme: (PaperTheme) -> Unit = { pt ->
        mutateDoc("Page color") { it.copy(pageSetup = it.pageSetup.copy(paperTheme = pt)) }
    }
    private val cbMoveActiveBlock: (Int) -> Unit = { delta ->
        val idx = safeBlockIndex
        val target = (idx + delta).coerceIn(0, (doc.blocks.size - 1).coerceAtLeast(0))
        if (target != idx) {
            if (mutateDoc("Reordered paragraph") { d ->
                val list = d.blocks.toMutableList()
                val item = list.removeAt(idx)
                list.add(target, item)
                d.copy(blocks = list)
            }) {
                activeBlockIndex = target
            }
        }
    }
    private val cbDuplicateActiveBlock: () -> Unit = {
        val idx = safeBlockIndex
        if (mutateDoc("Duplicated paragraph") { d ->
            val list = d.blocks.toMutableList()
            if (list.isNotEmpty()) list.add(idx + 1, list[idx].copy(id = newUid("blk")))
            d.copy(blocks = list)
        }) {
            activeBlockIndex = (idx + 1).coerceAtMost((doc.blocks.size - 1).coerceAtLeast(0))
        }
    }
    private val cbDeleteActiveBlock: () -> Unit = {
        val idx = safeBlockIndex
        if (mutateDoc("Deleted paragraph") { d ->
            val list = d.blocks.toMutableList()
            if (list.size > 1) list.removeAt(idx) else list[0] = DocBlock()
            d.copy(blocks = list)
        }) {
            activeBlockIndex = (idx - 1).coerceAtLeast(0)
        }
    }
    private val cbToggleTrackChanges: () -> Unit = {
        val nextOn = !doc.trackChangesEnabled
        if (mutateDoc { it.copy(trackChangesEnabled = nextOn) }) {
            onToast(if (nextOn) "Track Changes ON" else "Track Changes OFF")
        }
    }
    private val cbToggleReadOnly: () -> Unit = {
        val nextRo = !doc.isReadOnly
        if (mutateDoc(allowWhenReadOnly = true) { it.copy(isReadOnly = nextRo) }) {
            onToast(if (nextRo) "Document locked (Read-Only)" else "Editing unlocked")
        }
    }
    private val cbReadAloud: () -> Unit = {
        val txt = doc.blocks.joinToString(". ") { it.text }.take(3800)
        if (txt.isBlank()) onToast("Document is empty")
        else onReadAloudAction(txt)
    }
    private val cbInsertToc: () -> Unit = {
        if (mutateDoc("Inserted Table of Contents") { d ->
            val toc = d.buildTocBlock()
            val list = d.blocks.toMutableList()
            list.add(0, toc)
            d.copy(blocks = list)
        }) {
            activeBlockIndex = 0
            onToast("Table of Contents inserted")
        }
    }
    private val cbAdjustPageHeightPt: (Float) -> Unit = { pt ->
        mutateDoc { d ->
            d.copy(pageSetup = d.pageSetup.copy(customPageHeightPt = if (pt <= 0f) null else pt))
        }
    }
    private val cbAdjustIndentDp: (Float) -> Unit = { deltaDp ->
        val idx = safeBlockIndex
        mutateDoc("Adjusted indent") { d ->
            val list = d.blocks.toMutableList()
            if (list.isNotEmpty()) {
                val cur = list[idx]
                val nextIndent = (cur.style.leftIndentDp + deltaDp).coerceIn(0f, 120f)
                list[idx] = cur.copy(style = cur.style.copy(leftIndentDp = nextIndent))
            }
            d.copy(blocks = list)
        }
    }
    private val cbAdjustMarginDp: (Float) -> Unit = { deltaDp ->
        mutateDoc("Adjusted margin") { d ->
            val curM = d.pageSetup.customMarginLeftDp ?: d.pageSetup.margin.dpValue.toFloat()
            val nextM = (curM + deltaDp).coerceIn(10f, 64f)
            d.copy(pageSetup = d.pageSetup.copy(customMarginLeftDp = nextM, customMarginRightDp = nextM))
        }
    }
    private val cbSetLeftMarginDp: (Float) -> Unit = { ml ->
        mutateDoc(coalesceKey = "ruler_margin_left") { d ->
            d.copy(pageSetup = d.pageSetup.copy(customMarginLeftDp = ml.coerceIn(8f, 96f)))
        }
    }
    private val cbSetRightMarginDp: (Float) -> Unit = { mr ->
        mutateDoc(coalesceKey = "ruler_margin_right") { d ->
            d.copy(pageSetup = d.pageSetup.copy(customMarginRightDp = mr.coerceIn(8f, 96f)))
        }
    }
    private val cbSetTopMarginDp: (Float) -> Unit = { mt ->
        mutateDoc(coalesceKey = "ruler_margin_top") { d ->
            d.copy(pageSetup = d.pageSetup.copy(customMarginTopDp = mt.coerceIn(10f, 110f)))
        }
    }
    private val cbSetBottomMarginDp: (Float) -> Unit = { mb ->
        mutateDoc(coalesceKey = "ruler_margin_bottom") { d ->
            d.copy(pageSetup = d.pageSetup.copy(customMarginBottomDp = mb.coerceIn(10f, 110f)))
        }
    }
    private val cbSetParagraphIndents: (Float, Float, Int) -> Unit = { leftDp, rightDp, firstLineDp ->
        val idx = safeBlockIndex
        mutateDoc(coalesceKey = "ruler_para_indent_$idx") { d ->
            val list = d.blocks.toMutableList()
            if (list.isNotEmpty()) {
                val cur = list[idx]
                list[idx] = cur.copy(
                    style = cur.style.copy(
                        leftIndentDp = leftDp.coerceIn(0f, 140f),
                        rightIndentDp = rightDp.coerceIn(0f, 120f),
                        firstLineIndentDp = firstLineDp.coerceIn(-48, 64)
                    )
                )
            }
            d.copy(blocks = list)
        }
    }
    private val cbToggleTabStopDp: (Float) -> Unit = { posDp ->
        val idx = safeBlockIndex
        val snapped = (posDp / 6f).roundToInt() * 6f
        mutateDoc("Tab stop") { d ->
            val list = d.blocks.toMutableList()
            if (list.isNotEmpty()) {
                val cur = list[idx]
                val existing = cur.style.tabStopsDp
                val near = existing.firstOrNull { kotlin.math.abs(it - snapped) <= 9f }
                val nextStops = if (near != null) {
                    existing.filterNot { kotlin.math.abs(it - snapped) <= 9f }
                } else {
                    (existing + snapped.coerceIn(12f, 360f)).distinct().sorted()
                }
                list[idx] = cur.copy(style = cur.style.copy(tabStopsDp = nextStops))
            }
            d.copy(blocks = list)
        }
    }

    // Derived canvas UiState omits scroll-driven currentPage/totalPages so page scrolling never invalidates pages or blocks
    val canvasUiState: DocsEditorUiState by derivedStateOf {
        DocsEditorUiState(
            doc = doc,
            documentTitle = documentTitle,
            activeBlockIndex = safeBlockIndex,
            activeSelection = writerSelection,
            canUndo = canUndo,
            canRedo = canRedo,
            ribbonTab = writerTab,
            wordRibbonConfig = wordRibbonConfig,
            ribbonDockPosition = ribbonDockPosition,
            showAiFloatingBubble = showAiFloatingBubble,
            viewMode = writerViewMode,
            showRuler = writerShowRuler,
            showFormattingMarks = writerShowMarks,
            drawKind = writerDrawKind,
            drawColorHex = writerDrawColorHex,
            drawWidthPt = writerDrawWidthPt,
            searchQuery = writerSearchQuery,
            zoomPercent = writerZoomPercent,
            currentPage = 1,
            totalPages = 1,
            jumpToPageRequest = writerJumpPage,
            hasFormatPainter = writerFormatPainter != null,
            onOpenBackstage = onOpenBackstageRecent,
            onSelectRibbonTab = cbSelectRibbonTab,
            onToggleRibbonDock = onToggleRibbonDock,
            onJumpHandled = cbJumpHandled,
            onSelectBlock = cbSelectBlock,
            onSelectionChanged = cbSelectionChanged,
            onUndo = cbUndo,
            onRedo = cbRedo,
            onOpenExportDialog = onOpenExportDialog,
            onUpdateBlockText = cbUpdateBlockText,
            onUpdateTableCell = cbUpdateTableCell,
            onMutateTable = cbMutateTable,
            onToggleChecklist = cbToggleChecklist,
            onAddParagraphAfter = cbAddParagraphAfter,
            onAddInkStroke = cbAddInkStroke,
            onEraseInkNear = cbEraseInkNear,
            onPinchZoom = cbPinchZoom,
            onPageChanged = cbPageChanged,
            onUpdateBlockStyle = cbUpdateBlockStyle,
            onApplyBlockType = cbApplyBlockType,
            onClearFormatting = cbClearFormatting,
            onChangeCase = cbChangeCase,
            onClipboard = cbClipboard,
            onParagraphTool = cbParagraphTool,
            onSortParagraphs = cbSortParagraphs,
            onToggleRuler = cbToggleRuler,
            onToggleFormattingMarks = cbToggleFormattingMarks,
            onSetViewMode = cbSetViewMode,
            onSetZoom = cbSetZoom,
            onOpenDialog = cbOpenDialog,
            onPickPicture = onPickPicture,
            onInsertBlock = cbInsertBlock,
            onInsertField = cbInsertField,
            onInsertShapeBadge = cbInsertShapeBadge,
            onSelectDrawKind = cbSelectDrawKind,
            onSelectDrawColor = cbSelectDrawColor,
            onSelectDrawWidth = cbSelectDrawWidth,
            onClearInk = cbClearInk,
            onApplyTheme = cbApplyTheme,
            onApplyStyleSet = cbApplyStyleSet,
            onApplyMarginPreset = cbApplyMarginPreset,
            onSetOrientation = cbSetOrientation,
            onSetPaperSize = cbSetPaperSize,
            onSetColumns = cbSetColumns,
            onToggleLineNumbers = cbToggleLineNumbers,
            onTogglePageBorder = cbTogglePageBorder,
            onSetPaperTheme = cbSetPaperTheme,
            onMoveActiveBlock = cbMoveActiveBlock,
            onDuplicateActiveBlock = cbDuplicateActiveBlock,
            onDeleteActiveBlock = cbDeleteActiveBlock,
            onToggleTrackChanges = cbToggleTrackChanges,
            onToggleReadOnly = cbToggleReadOnly,
            onStartVoiceDictation = onStartVoiceDictationAction,
            onReadAloud = cbReadAloud,
            onInsertToc = cbInsertToc,
            onOpenAiStudio = onOpenAiStudio,
            onAdjustPageHeightPt = cbAdjustPageHeightPt,
            onAdjustIndentDp = cbAdjustIndentDp,
            onAdjustMarginDp = cbAdjustMarginDp,
            onSetLeftMarginDp = cbSetLeftMarginDp,
            onSetRightMarginDp = cbSetRightMarginDp,
            onSetTopMarginDp = cbSetTopMarginDp,
            onSetBottomMarginDp = cbSetBottomMarginDp,
            onSetParagraphIndents = cbSetParagraphIndents,
            onToggleTabStopDp = cbToggleTabStopDp,
            onOpenMasterCommands = onOpenMasterCommands
        )
    }
}

// Isolated Writer workspace pane reading WsWriterHostBridge so Writer edits never recompose the host shell
@Composable
internal fun WsWriterWorkspacePane(
    bridge: WsWriterHostBridge,
    modifier: Modifier = Modifier
) {
    val pageProvider = remember(bridge) { { bridge.writerCurrentPage to bridge.writerTotalPages } }
    DocsEditorScreen(
        uiState = bridge.canvasUiState,
        livePageProvider = pageProvider,
        modifier = modifier
    )
}
