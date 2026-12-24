package shree.office.ui.screens

import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.PageMarginPreset
import shree.office.model.PageSetup
import shree.office.model.PrintPaperSize
import kotlin.math.ceil

// Authentic Desktop MS Word physical page dimensions (scaled proportionally from PDF points to logical dp)
data class DocPageMetrics(
    val paperLabel: String,
    val paperMmLabel: String,
    val pageWidthDp: Float,
    val pageHeightDp: Float,
    val marginHorizontalDp: Float,
    val marginTopDp: Float,
    val marginBottomDp: Float,
    val headerZoneDp: Float,
    val footerZoneDp: Float
) {
    val usableWidthDp: Float get() = (pageWidthDp - marginHorizontalDp * 2f).coerceAtLeast(180f)
    val usableBodyHeightDp: Float get() = (pageHeightDp - marginTopDp - marginBottomDp - headerZoneDp - footerZoneDp).coerceAtLeast(160f)
}

// One visual row on a physical printed page (1 block in single-column, up to 3 blocks in multi-column layout)
typealias DocVisualRow = List<Pair<Int, DocBlock>>

// Represents a single physical printed page with 1-based page number and its contained visual rows
data class DocPaginatedPage(
    val pageNumber: Int,
    val totalPages: Int,
    val rows: List<DocVisualRow>,
    val endedByManualBreak: Boolean = false
)

// Computes true MS Word proportional page dimensions & margin geometry from PageSetup
fun computeDocPageMetrics(setup: PageSetup): DocPageMetrics {
    val spec = PrintPaperSize.entries.firstOrNull {
        it.name.equals(setup.paperSize, ignoreCase = true)
    } ?: PrintPaperSize.A4
    val rawPtW = setup.customPageWidthPt ?: (if (setup.isLandscape) spec.heightPt else spec.widthPt).toFloat()
    val rawPtH = setup.customPageHeightPt ?: (if (setup.isLandscape) spec.widthPt else spec.heightPt).toFloat()

    // Scale points to logical dp so A4 Portrait is 464dp x 657dp (crisp fixed-width desktop wrap)
    val ptToDp = 0.78f
    val pageW = (rawPtW * ptToDp).coerceIn(340f, 780f)
    val pageH = pageW * (rawPtH / rawPtW)

    // Authentic proportional Word margins (or exact imported DOCX margins!)
    val defaultMarginDp = when (setup.margin) {
        PageMarginPreset.NARROW -> 20f
        PageMarginPreset.NORMAL -> 30f
        PageMarginPreset.WIDE -> 52f
    }
    val mH = ((setup.customMarginLeftDp ?: defaultMarginDp) + (setup.customMarginRightDp ?: defaultMarginDp)) / 2f
    val topDp = (setup.customMarginTopDp ?: (defaultMarginDp * 0.85f)).coerceAtLeast(12f)
    val bottomDp = (setup.customMarginBottomDp ?: (defaultMarginDp * 0.85f)).coerceAtLeast(12f)
    // Reserve header/footer zones when either regular or first-page header/footer content exists
    val hasHeader = setup.headerText.isNotBlank() || (setup.differentFirstPage && setup.firstPageHeaderText.isNotBlank())
    val hasFooter = setup.footerText.isNotBlank() || setup.showPageNumbers || (setup.differentFirstPage && setup.firstPageFooterText.isNotBlank())
    val headerDp = if (hasHeader) 18f else 0f
    val footerDp = if (hasFooter) 18f else 8f

    val mmW = (rawPtW * 25.4f / 72f).toInt()
    val mmH = (rawPtH * 25.4f / 72f).toInt()
    return DocPageMetrics(
        paperLabel = spec.label,
        paperMmLabel = "${mmW}×${mmH}mm",
        pageWidthDp = pageW,
        pageHeightDp = pageH,
        marginHorizontalDp = mH.coerceIn(12f, 80f),
        marginTopDp = topDp,
        marginBottomDp = bottomDp,
        headerZoneDp = headerDp,
        footerZoneDp = footerDp
    )
}

// Estimates a single block's rendered height in dp matching OfficeSuiteWriterBlockEditor typography, spacing, and wrapping
fun estimateDocBlockHeightDp(block: DocBlock, columnWidthDp: Float): Float {
    val spaceBefore = block.style.spaceBeforeDp.coerceAtLeast(0f)
    val spaceAfter = block.style.spaceAfterDp.toFloat().coerceAtLeast(0f)
    val canvasFontScale = 0.82f
    return when (block.type) {
        DocBlockType.PAGE_BREAK -> 0f
        DocBlockType.DIVIDER -> 13f + spaceBefore + spaceAfter
        DocBlockType.IMAGE -> {
            val widthRatio = if (block.imageWidthRatio in 0.05f..1f) block.imageWidthRatio else 1f
            val aspect = if (block.imageAspectRatio in 0.1f..10f) block.imageAspectRatio else 1.5f
            val imgW = (columnWidthDp * widthRatio).coerceAtLeast(32f)
            val imgH = (imgW / aspect).coerceIn(28f, 420f)
            val extra = if (block.imageUri.isNullOrBlank()) 28f else 0f
            imgH + extra + spaceBefore + spaceAfter
        }
        DocBlockType.TABLE -> {
            if (block.tableCells.isNotEmpty()) {
                estimateRichTableHeightDp(block, columnWidthDp, canvasFontScale) + spaceBefore + spaceAfter
            } else {
                val cols = (block.tableRows.firstOrNull()?.size ?: 1).coerceAtLeast(1)
                val cellInnerW = ((columnWidthDp - 10f) / cols - 10f).coerceAtLeast(40f)
                val charsPerCellLine = (cellInnerW / 5.4f).coerceAtLeast(5f)
                val rowsHeight = block.tableRows.sumOf { row ->
                    val maxLines = row.maxOfOrNull { cell ->
                        estimateWrappedLines(cell, charsPerCellLine)
                    } ?: 1
                    (maxLines * 12.5f + 7f).toDouble()
                }.toFloat()
                rowsHeight + 4f + spaceBefore + spaceAfter
            }
        }
        else -> {
            val baseSize = if (block.isExplicitStyle) {
                block.style.fontSizeSp
            } else when (block.type) {
                DocBlockType.TITLE -> block.style.fontSizeSp.coerceAtLeast(20f)
                DocBlockType.HEADING_1 -> block.style.fontSizeSp.coerceAtLeast(16.5f)
                DocBlockType.HEADING_2 -> block.style.fontSizeSp.coerceAtLeast(14f)
                DocBlockType.HEADING_3 -> block.style.fontSizeSp.coerceAtLeast(12.5f)
                DocBlockType.FOOTNOTE -> block.style.fontSizeSp.coerceAtMost(9.5f)
                else -> block.style.fontSizeSp
            }
            val rawFont = if (block.style.superscript || block.style.subscript) baseSize * 0.78f else baseSize
            val effectiveFontSp = (rawFont * canvasFontScale).coerceAtLeast(7.5f)
            val lineHeightDp = effectiveFontSp * block.style.lineSpacing.coerceIn(1.0f, 2.5f)
            val hasRealBorder = block.style.paragraphBorder || block.borderTop || block.borderBottom || block.borderLeft || block.borderRight
            val isBoxed = block.style.paragraphShadingHex.isNotBlank() || hasRealBorder ||
                (!block.isExplicitStyle && block.type in listOf(
                    DocBlockType.CALLOUT, DocBlockType.TEXT_BOX, DocBlockType.CITATION,
                    DocBlockType.QUOTE, DocBlockType.TOC, DocBlockType.FOOTNOTE,
                    DocBlockType.EQUATION, DocBlockType.CODE_BLOCK, DocBlockType.SIGNATURE
                ))
            val markerW = if (block.listMarker.isNotBlank()) (block.listMarker.length * effectiveFontSp * 0.55f + 6f).coerceAtLeast(14f) else 16f
            val prefixW = when (block.type) {
                DocBlockType.BULLET, DocBlockType.NUMBERED -> markerW
                DocBlockType.CHECKLIST -> 16f
                DocBlockType.QUOTE -> 10f
                DocBlockType.EQUATION -> 16f
                else -> 0f
            }
            // Account for full paragraph indents plus resting hanging indent when negative
            val hangRestW = if (block.style.firstLineIndentDp < 0) -block.style.firstLineIndentDp.toFloat() else 0f
            val indentW = block.style.indentLevel * 16f + block.style.leftIndentDp + block.style.rightIndentDp + hangRestW
            val boxPadH = if (isBoxed) 14f else 0f
            val boxPadV = if (isBoxed) 10f else 0f
            if (block.text.isBlank()) {
                return (effectiveFontSp * 0.58f).coerceIn(4f, 11f) + spaceBefore + spaceAfter
            }
            val innerTextW = (columnWidthDp - prefixW - indentW - boxPadH).coerceAtLeast(80f)
            val avgCharW = effectiveFontSp * 0.435f + block.style.letterSpacingSp.coerceAtLeast(0f)
            val charsPerLine = (innerTextW / avgCharW).coerceAtLeast(8f)
            val firstLinePad = if (block.style.firstLineIndentDp > 0) " ".repeat((block.style.firstLineIndentDp / avgCharW).toInt().coerceIn(0, 12)) else ""
            val visualText = firstLinePad + block.text.replace("\t", "    ")
            val lines = estimateWrappedLines(visualText, charsPerLine)
            val linkExtra = if (!block.hyperlinkUrl.isNullOrBlank()) 16f else 0f
            val headingTopPad = if (block.isExplicitStyle) 0f else when (block.type) {
                DocBlockType.HEADING_1 -> 4f
                DocBlockType.HEADING_2 -> 3f
                DocBlockType.HEADING_3 -> 2f
                else -> 0f
            }
            val computedHeight = lines * lineHeightDp + boxPadV + linkExtra + headingTopPad + spaceBefore + spaceAfter
            val shapeFloor = when {
                block.isWordArt -> (block.style.fontSizeSp.coerceAtLeast(20f) * 1.45f) + spaceBefore + spaceAfter
                block.shapeHeightDp > 0f -> block.shapeHeightDp + spaceBefore + spaceAfter
                else -> 0f
            }
            computedHeight.coerceAtLeast(shapeFloor)
        }
    }
}

private fun estimateRichTableHeightDp(
    block: DocBlock,
    columnWidthDp: Float,
    canvasFontScale: Float
): Float {
    val rows = block.tableCells
    val colCount = maxOf(
        block.tableColWidthsPct.size,
        rows.maxOfOrNull { row -> row.sumOf { it.colSpan.coerceAtLeast(1) } } ?: 1
    ).coerceAtLeast(1)
    val tableW = columnWidthDp * (block.tableWidthPct / 100f).coerceIn(0.2f, 1f)
    val rawWeights = if (block.tableColWidthsPct.size == colCount) {
        block.tableColWidthsPct.map { it.coerceAtLeast(0.01f) }
    } else {
        List(colCount) { 1f }
    }
    val weightSum = rawWeights.sum().coerceAtLeast(0.01f)
    val colWidths = rawWeights.map { (it / weightSum) * tableW }
    val padH = block.tableCellPadH.coerceAtLeast(1.5f)
    val padV = block.tableCellPadV.coerceAtLeast(1.5f)

    val rowHeights = FloatArray(rows.size) { padV * 2f + 11f }

    // Pass 1: single-row cells determine baseline row heights
    rows.forEachIndexed { rIdx, row ->
        var gridCol = 0
        row.forEach { cell ->
            val span = cell.colSpan.coerceAtLeast(1)
            if (!cell.isMergedContinuation && cell.rowSpan <= 1) {
                val endCol = (gridCol + span).coerceAtMost(colCount)
                val spannedW = (gridCol until endCol).sumOf { colWidths[it].toDouble() }.toFloat()
                val innerW = (spannedW - padH * 2f).coerceAtLeast(16f)
                val cellSp = ((if (cell.fontSizeSp > 0f) cell.fontSizeSp else 10f) * canvasFontScale).coerceAtLeast(6.5f)
                val charsPerLine = (innerW / (cellSp * 0.45f)).coerceAtLeast(2f)
                val lines = estimateWrappedLines(cell.text, charsPerLine)
                val cellH = lines * (cellSp * 1.25f) + padV * 2f
                if (cellH > rowHeights[rIdx]) rowHeights[rIdx] = cellH
            }
            gridCol += span
        }
    }

    // Pass 2: vertically merged cells expand their last spanned row when taller than sum
    rows.forEachIndexed { rIdx, row ->
        var gridCol = 0
        row.forEach { cell ->
            val spanC = cell.colSpan.coerceAtLeast(1)
            if (!cell.isMergedContinuation && cell.rowSpan > 1) {
                val endCol = (gridCol + spanC).coerceAtMost(colCount)
                val spannedW = (gridCol until endCol).sumOf { colWidths[it].toDouble() }.toFloat()
                val innerW = (spannedW - padH * 2f).coerceAtLeast(16f)
                val cellSp = ((if (cell.fontSizeSp > 0f) cell.fontSizeSp else 10f) * canvasFontScale).coerceAtLeast(6.5f)
                val charsPerLine = (innerW / (cellSp * 0.45f)).coerceAtLeast(2f)
                val lines = estimateWrappedLines(cell.text, charsPerLine)
                val cellH = lines * (cellSp * 1.25f) + padV * 2f
                val endRow = (rIdx + cell.rowSpan).coerceAtMost(rows.size)
                val curSum = (rIdx until endRow).sumOf { rowHeights[it].toDouble() }.toFloat()
                if (cellH > curSum && endRow > rIdx) {
                    rowHeights[endRow - 1] += (cellH - curSum)
                }
            }
            gridCol += spanC
        }
    }

    return rowHeights.sum() + 4f
}

private fun estimateWrappedLines(text: String, charsPerLine: Float): Int {
    if (text.isEmpty()) return 1
    var total = 0
    text.split('\n').forEach { para ->
        total += if (para.isEmpty()) 1 else ceil(para.length / charsPerLine).toInt().coerceAtLeast(1)
    }
    return total.coerceAtLeast(1)
}

// Groups blocks into multi-column visual rows (1..3 columns), then breaks into real physical A4/Letter pages
// honoring BOTH manual PAGE_BREAK blocks AND usable page body height overflow!
fun paginateDocBlocks(
    blocks: List<DocBlock>,
    metrics: DocPageMetrics,
    columnCount: Int
): List<DocPaginatedPage> {
    if (blocks.isEmpty()) {
        return listOf(DocPaginatedPage(pageNumber = 1, totalPages = 1, rows = emptyList()))
    }
    val safeCols = columnCount.coerceIn(1, 3)
    val visualRows = buildList {
        if (safeCols == 1) {
            blocks.forEachIndexed { idx, blk -> add(listOf(idx to blk)) }
        } else {
            val buf = mutableListOf<Pair<Int, DocBlock>>()
            blocks.forEachIndexed { idx, blk ->
                val fullWidth = blk.type in listOf(
                    DocBlockType.TITLE, DocBlockType.SUBTITLE, DocBlockType.TABLE,
                    DocBlockType.PAGE_BREAK, DocBlockType.DIVIDER, DocBlockType.TOC, DocBlockType.IMAGE
                )
                if (fullWidth) {
                    if (buf.isNotEmpty()) { add(buf.toList()); buf.clear() }
                    add(listOf(idx to blk))
                } else {
                    buf.add(idx to blk)
                    if (buf.size == safeCols) { add(buf.toList()); buf.clear() }
                }
            }
            if (buf.isNotEmpty()) add(buf.toList())
        }
    }

    val pages = mutableListOf<Pair<List<DocVisualRow>, Boolean>>()
    val currentRows = mutableListOf<DocVisualRow>()
    var usedH = 0f
    val maxBodyH = metrics.usableBodyHeightDp
    val interRowGapDp = 1.5f

    visualRows.forEach { row ->
        val isManualBreak = row.size == 1 && row[0].second.type == DocBlockType.PAGE_BREAK
        if (isManualBreak) {
            pages.add(currentRows.toList() to true)
            currentRows.clear()
            usedH = 0f
            return@forEach
        }
        val colW = if (row.size > 1) {
            ((metrics.usableWidthDp - (row.size - 1) * 10f) / row.size).coerceAtLeast(80f)
        } else {
            metrics.usableWidthDp
        }
        val rowH = (row.maxOfOrNull { estimateDocBlockHeightDp(it.second, colW) } ?: 12f) +
            if (currentRows.isNotEmpty()) interRowGapDp else 0f
        if (currentRows.isNotEmpty() && usedH + rowH > maxBodyH) {
            pages.add(currentRows.toList() to false)
            currentRows.clear()
            usedH = 0f
        }
        currentRows.add(row)
        usedH += rowH
    }

    if (currentRows.isNotEmpty() || pages.isEmpty()) {
        pages.add(currentRows.toList() to false)
    }

    val total = pages.size
    return pages.mapIndexed { idx, (rows, manual) ->
        DocPaginatedPage(
            pageNumber = idx + 1,
            totalPages = total,
            rows = rows,
            endedByManualBreak = manual
        )
    }
}
