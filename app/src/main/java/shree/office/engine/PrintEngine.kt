package shree.office.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import shree.office.model.CellStyle
import shree.office.model.HorizontalAlign
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.model.PrintDuplexMode
import shree.office.model.PrintPaperSize
import shree.office.model.PrintRangeMode
import shree.office.model.PrintScalingMode
import shree.office.model.PrintSettings
import shree.office.model.SheetWorkbook
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

// Computed dynamic page-break layout shared between live Page Break View and PDF/Print output.
// Always uses unzoomed logical dp dimensions converted to PDF points so breaks stay invariant across pinch zoom.
data class SheetPageBreakPlan(
    val colBreakAfter: Set<Int>,
    val rowBreakAfter: Set<Int>,
    val autoColBreakAfter: Set<Int> = emptySet(),
    val manualColBreakAfter: Set<Int> = emptySet(),
    val autoRowBreakAfter: Set<Int> = emptySet(),
    val manualRowBreakAfter: Set<Int> = emptySet(),
    val paperEdgeCols: Set<Int> = emptySet(),
    val paperEdgeRows: Set<Int> = emptySet(),
    val colChunks: List<IntRange>,
    val rowChunks: List<IntRange>,
    val printMinRow: Int,
    val printMaxRow: Int,
    val printMinCol: Int,
    val printMaxCol: Int,
    val colsPerPage: Int,
    val rowsPerPage: Int,
    val totalPages: Int,
    val paperShortLabel: String = "A4",
    val pageLabel: String,
    val usableWidthPt: Float = 531f,
    val usableHeightPt: Float = 734f
) {
    fun pageNumberFor(row: Int, col: Int): Int? {
        if (row < printMinRow || row > printMaxRow || col < printMinCol || col > printMaxCol) return null
        val rIdx = rowChunks.indexOfFirst { row in it }.takeIf { it >= 0 } ?: return null
        val cIdx = colChunks.indexOfFirst { col in it }.takeIf { it >= 0 } ?: return null
        return rIdx * colChunks.size + cIdx + 1
    }

    fun isPrintAreaEdgeTop(row: Int, col: Int): Boolean =
        row == printMinRow && col in printMinCol..printMaxCol
    fun isPrintAreaEdgeBottom(row: Int, col: Int): Boolean =
        row == printMaxRow && col in printMinCol..printMaxCol
    fun isPrintAreaEdgeLeft(row: Int, col: Int): Boolean =
        col == printMinCol && row in printMinRow..printMaxRow
    fun isPrintAreaEdgeRight(row: Int, col: Int): Boolean =
        col == printMaxCol && row in printMinRow..printMaxRow

    fun isManualColBreak(col: Int): Boolean = col in manualColBreakAfter
    fun isManualRowBreak(row: Int): Boolean = row in manualRowBreakAfter
}

// Real PDF imposition + rendering + Android PrintManager bridge honoring every PrintSettings control
// across Excel, Word, PowerPoint, and PDF files.
object PrintEngine {

    private fun resolvePaperSize(key: String): PrintPaperSize =
        PrintPaperSize.entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: PrintPaperSize.A4

    private fun resolveMarginPreset(key: String): shree.office.model.PrintMarginPreset =
        shree.office.model.PrintMarginPreset.entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
            ?: shree.office.model.PrintMarginPreset.NORMAL

    // Parses an optional "A1:D18" print area string into (minRow, maxRow, minCol, maxCol)
    fun parsePrintAreaBounds(printArea: String?): IntArray? {
        if (printArea.isNullOrBlank()) return null
        val parts = printArea.trim().split(":")
        val p1 = SpreadsheetUtils.parseCellKey(parts.getOrNull(0)?.trim().orEmpty()) ?: return null
        val p2 = if (parts.size >= 2) SpreadsheetUtils.parseCellKey(parts[1].trim()) ?: p1 else p1
        return intArrayOf(
            minOf(p1.first, p2.first),
            maxOf(p1.first, p2.first),
            minOf(p1.second, p2.second),
            maxOf(p1.second, p2.second)
        )
    }

    // Formats 0-based rectangular bounds into a canonical Excel "A1:D18" print area string
    fun formatPrintAreaBounds(minRow: Int, maxRow: Int, minCol: Int, maxCol: Int): String {
        val r0 = minOf(minRow, maxRow).coerceAtLeast(0)
        val r1 = maxOf(minRow, maxRow).coerceAtLeast(r0)
        val c0 = minOf(minCol, maxCol).coerceAtLeast(0)
        val c1 = maxOf(minCol, maxCol).coerceAtLeast(c0)
        return "${SpreadsheetUtils.toCellKey(r0, c0)}:${SpreadsheetUtils.toCellKey(r1, c1)}"
    }

    // Computes exact dynamic horizontal and vertical page breaks from real paper size, orientation,
    // margins, fit-to-1-page scaling, manual breaks, and print area. Independent of viewport zoom!
    fun computeSheetPageBreakPlan(
        sheet: shree.office.model.Worksheet,
        baseColWidthDp: Float = 94f,
        baseRowHeightDp: Float = 34f,
        effectiveRowCount: Int = sheet.rowCount,
        scaleFactor: Float = 1f
    ): SheetPageBreakPlan {
        val setup = sheet.pageSetup
        val paper = resolvePaperSize(setup.paperSize)
        val isCustomMargin = setup.marginPreset.equals("CUSTOM", ignoreCase = true)
        val margin = resolveMarginPreset(setup.marginPreset)
        val pageW = (if (setup.isLandscape) paper.heightPt else paper.widthPt).toFloat()
        val pageH = (if (setup.isLandscape) paper.widthPt else paper.heightPt).toFloat()

        val mTop = if (isCustomMargin) setup.marginTopPt.coerceIn(8f, 180f) else margin.topPt
        val mBottom = if (isCustomMargin) setup.marginBottomPt.coerceIn(8f, 180f) else margin.bottomPt
        val mLeft = if (isCustomMargin) setup.marginLeftPt.coerceIn(8f, 180f) else margin.leftPt
        val mRight = if (isCustomMargin) setup.marginRightPt.coerceIn(8f, 180f) else margin.rightPt

        val usableW = (pageW - mLeft - mRight).coerceAtLeast(100f)
        val usableH = (pageH - mTop - mBottom - 36f).coerceAtLeast(100f)

        val explicitBounds = parsePrintAreaBounds(setup.printArea)
        val populatedMaxRow = sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: 11
        val populatedMaxCol = sheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.second }.maxOrNull() ?: 5

        val minRow = (explicitBounds?.get(0) ?: 0).coerceIn(0, (effectiveRowCount - 1).coerceAtLeast(0))
        val maxRow = (explicitBounds?.get(1) ?: maxOf(populatedMaxRow, 5)).coerceIn(minRow, (effectiveRowCount - 1).coerceAtLeast(minRow))
        val minCol = (explicitBounds?.get(2) ?: 0).coerceIn(0, (sheet.colCount - 1).coerceAtLeast(0))
        val maxCol = (explicitBounds?.get(3) ?: maxOf(populatedMaxCol, 3)).coerceIn(minCol, (sheet.colCount - 1).coerceAtLeast(minCol))

        // Logical unzoomed cell dimensions converted to PDF points (96dp ~ 72pt => factor 0.75 pt/dp)
        val dpToPt = 0.75f * scaleFactor.coerceIn(0.45f, 2.0f)
        val safeColPt = (baseColWidthDp * dpToPt).coerceAtLeast(36f)
        val safeRowPt = (baseRowHeightDp * dpToPt).coerceAtLeast(14f)

        // Full-sheet paper width & height rulers so users can ALWAYS see exact paper width even on narrow sheets
        val paperEdgeCols = mutableSetOf<Int>()
        if (!setup.fitToOnePage) {
            var accSheetW = 0f
            var lastVisC = -1
            for (c in 0 until sheet.colCount) {
                if (c in sheet.hiddenCols) continue
                val colW = ((sheet.colWidthsDp[c] ?: baseColWidthDp) * dpToPt).coerceAtLeast(30f)
                if (lastVisC >= 0 && accSheetW + colW > usableW) {
                    paperEdgeCols.add(lastVisC)
                    accSheetW = colW
                } else {
                    accSheetW += colW
                }
                lastVisC = c
            }
        }
        val paperEdgeRows = mutableSetOf<Int>()
        if (!setup.fitToOnePage) {
            var accSheetH = 0f
            var lastVisR = -1
            val headerRowPt = if (setup.repeatHeaderRow) safeRowPt else 0f
            var isFirstPaperPg = true
            for (r in 0 until effectiveRowCount) {
                if (r in sheet.hiddenRows) continue
                val rowH = ((sheet.rowHeightsDp[r] ?: baseRowHeightDp) * dpToPt).coerceAtLeast(12f)
                val budget = if (isFirstPaperPg || !setup.repeatHeaderRow) usableH else (usableH - headerRowPt).coerceAtLeast(60f)
                if (lastVisR >= 0 && accSheetH + rowH > budget) {
                    paperEdgeRows.add(lastVisR)
                    accSheetH = rowH
                    isFirstPaperPg = false
                } else {
                    accSheetH += rowH
                }
                lastVisR = r
            }
        }

        val autoColBreaks = mutableSetOf<Int>()
        val manualColBreaks = mutableSetOf<Int>()
        val colChunks: List<IntRange> = if (setup.fitToOnePage) {
            listOf(minCol..maxCol)
        } else {
            val chunks = mutableListOf<IntRange>()
            var chunkStart = minCol
            var accW = 0f
            var lastVisCol = minCol
            for (c in minCol..maxCol) {
                if (c in sheet.hiddenCols) continue
                val colW = ((sheet.colWidthsDp[c] ?: baseColWidthDp) * dpToPt).coerceAtLeast(30f)
                val hitsManual = c > chunkStart && lastVisCol in setup.manualColBreaks
                val hitsAuto = c > chunkStart && accW + colW > usableW
                if (hitsManual || hitsAuto) {
                    chunks.add(chunkStart..lastVisCol)
                    if (hitsManual) manualColBreaks.add(lastVisCol) else autoColBreaks.add(lastVisCol)
                    chunkStart = c
                    accW = colW
                } else {
                    accW += colW
                }
                lastVisCol = c
            }
            if (chunkStart <= maxCol) chunks.add(chunkStart..maxCol)
            chunks.ifEmpty { listOf(minCol..maxCol) }
        }

        val autoRowBreaks = mutableSetOf<Int>()
        val manualRowBreaks = mutableSetOf<Int>()
        val headerRowPt = if (setup.repeatHeaderRow) safeRowPt else 0f
        val rowChunks: List<IntRange> = if (setup.fitToOnePage) {
            listOf(minRow..maxRow)
        } else {
            val chunks = mutableListOf<IntRange>()
            var chunkStart = minRow
            var accH = 0f
            var lastVisRow = minRow
            for (r in minRow..maxRow) {
                if (r in sheet.hiddenRows) continue
                val rowH = ((sheet.rowHeightsDp[r] ?: baseRowHeightDp) * dpToPt).coerceAtLeast(12f)
                val pageBudget = if (chunks.isEmpty() || !setup.repeatHeaderRow) usableH else (usableH - headerRowPt).coerceAtLeast(60f)
                val hitsManual = r > chunkStart && lastVisRow in setup.manualRowBreaks
                val hitsAuto = r > chunkStart && accH + rowH > pageBudget
                if (hitsManual || hitsAuto) {
                    chunks.add(chunkStart..lastVisRow)
                    if (hitsManual) manualRowBreaks.add(lastVisRow) else autoRowBreaks.add(lastVisRow)
                    chunkStart = r
                    accH = rowH
                } else {
                    accH += rowH
                }
                lastVisRow = r
            }
            if (chunkStart <= maxRow) chunks.add(chunkStart..maxRow)
            chunks.ifEmpty { listOf(minRow..maxRow) }
        }

        val colBreakAfter = if (colChunks.size <= 1) emptySet() else colChunks.dropLast(1).map { it.last }.toSet()
        val rowBreakAfter = if (rowChunks.size <= 1) emptySet() else rowChunks.dropLast(1).map { it.last }.toSet()
        val orientShort = if (setup.isLandscape) "Land" else "Port"
        val marginShort = if (isCustomMargin) "Cust" else margin.label.take(4)
        val totalPages = (rowChunks.size * colChunks.size).coerceAtLeast(1)
        val fitTag = if (setup.fitToOnePage) " • Fit 1 Pg" else ""
        val lbl = "${paper.label} $orientShort • $marginShort • ${totalPages}pg$fitTag"

        return SheetPageBreakPlan(
            colBreakAfter = colBreakAfter,
            rowBreakAfter = rowBreakAfter,
            autoColBreakAfter = autoColBreaks,
            manualColBreakAfter = manualColBreaks,
            autoRowBreakAfter = autoRowBreaks,
            manualRowBreakAfter = manualRowBreaks,
            paperEdgeCols = paperEdgeCols,
            paperEdgeRows = paperEdgeRows,
            colChunks = colChunks,
            rowChunks = rowChunks,
            printMinRow = minRow,
            printMaxRow = maxRow,
            printMinCol = minCol,
            printMaxCol = maxCol,
            colsPerPage = ((usableW / safeColPt).toInt()).coerceAtLeast(1),
            rowsPerPage = ((usableH / safeRowPt).toInt()).coerceAtLeast(1),
            totalPages = totalPages,
            paperShortLabel = "${paper.label}${if (setup.isLandscape) "L" else "P"}",
            pageLabel = lbl,
            usableWidthPt = usableW,
            usableHeightPt = usableH
        )
    }

    private fun pageDimensions(settings: PrintSettings): Pair<Int, Int> {
        val baseW = settings.paperSize.widthPt
        val baseH = settings.paperSize.heightPt
        return if (settings.isLandscape) baseH to baseW else baseW to baseH
    }

    private fun grayscalePaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    }

    // Builds a ready-to-preview & ready-to-print PDF reflecting ALL selected PrintSettings.
    // Returns total generated page count.
    fun renderConfiguredPdf(
        context: Context,
        tab: OpenTab,
        settings: PrintSettings,
        outFile: File
    ): Int {
        val rawTmp = File(context.cacheDir, "print_raw_${tab.tabId.hashCode()}.pdf")
        try {
            when (tab.type) {
                OfficeFileType.SHEET -> {
                    val wb = tab.sheetWorkbook ?: SheetWorkbook()
                    renderSpreadsheetRawPdf(wb, settings, rawTmp)
                }
                OfficeFileType.DOC -> {
                    val doc = tab.docDocument ?: return 0
                    OoxmlEngine.exportDocPdf(doc, rawTmp)
                }
                OfficeFileType.SLIDE -> {
                    val deck = tab.slideDeck ?: return 0
                    OoxmlEngine.exportSlidesPdf(deck, rawTmp)
                }
                OfficeFileType.PDF -> {
                    val src = File(tab.fileEntry.path)
                    if (!src.exists() || src.length() == 0L) return 0
                    src.copyTo(rawTmp, overwrite = true)
                }
            }

            // Always apply final imposition pass when N-up, grayscale, custom range, or non-sheet orientation/size overrides apply
            val needsImposition = tab.type != OfficeFileType.SHEET ||
                settings.pagesPerSheet > 1 ||
                !settings.isColor ||
                settings.pageRangeFrom > 1 ||
                settings.pageRangeTo > 0

            if (!needsImposition) {
                rawTmp.copyTo(outFile, overwrite = true)
                return countPdfPages(outFile)
            }
            return imposePdf(rawTmp, outFile, settings)
        } finally {
            rawTmp.delete()
        }
    }

    private fun countPdfPages(file: File): Int {
        if (!file.exists() || file.length() == 0L) return 0
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { it.pageCount }
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun renderSpreadsheetRawPdf(
        workbook: SheetWorkbook,
        settings: PrintSettings,
        outFile: File
    ) {
        val pdf = PdfDocument()
        try {
            val (pageW, pageH) = pageDimensions(settings)
        val mTop = settings.marginTopPt.coerceIn(10f, 96f)
        val mBottom = settings.marginBottomPt.coerceIn(10f, 96f)
        val mLeft = settings.marginLeftPt.coerceIn(10f, 96f)
        val mRight = settings.marginRightPt.coerceIn(10f, 96f)
        val usableW = (pageW - mLeft - mRight).coerceAtLeast(120f)
        val usableH = (pageH - mTop - mBottom).coerceAtLeast(120f)

        val targetSheetIndices: List<Int> = when (settings.rangeMode) {
            PrintRangeMode.ENTIRE_WORKBOOK -> workbook.sheets.indices.toList()
            PrintRangeMode.MULTIPLE_SHEETS -> settings.selectedSheetIndices.filter { it in workbook.sheets.indices }.sorted().ifEmpty { listOf(workbook.activeSheetIndex.coerceIn(0, workbook.sheets.lastIndex.coerceAtLeast(0))) }
            else -> listOf(workbook.activeSheetIndex.coerceIn(0, workbook.sheets.lastIndex.coerceAtLeast(0)))
        }

        val scaleFactor = when (settings.scalingMode) {
            PrintScalingMode.CUSTOM -> (settings.customScalePct / 100f).coerceIn(0.45f, 2.0f)
            PrintScalingMode.NO_SCALING -> 1f
            else -> 1f
        }

        var pageNum = 1
        targetSheetIndices.forEach { sIdx ->
            val sheet = workbook.sheets.getOrNull(sIdx) ?: return@forEach
            val evaluated = FormulaEngine.evaluateWorksheet(workbook, sIdx)
            val areaBounds = parsePrintAreaBounds(sheet.pageSetup.printArea)

            val minRow = (areaBounds?.get(0) ?: 0).coerceIn(0, 199)
            val minCol = (areaBounds?.get(2) ?: 0).coerceIn(0, 19)
            var maxRow = areaBounds?.get(1) ?: 5
            var maxCol = areaBounds?.get(3) ?: 5
            if (areaBounds == null) {
                sheet.cells.keys.forEach { k ->
                    SpreadsheetUtils.parseCellKey(k)?.let { (r, c) ->
                        if (r > maxRow) maxRow = r
                        if (c > maxCol) maxCol = c
                    }
                }
            }
            val safeMaxCol = maxCol.coerceIn(minCol, 19)
            val safeMaxRow = maxRow.coerceIn(minRow, 199)
            val totalCols = (safeMaxCol - minCol + 1).coerceAtLeast(1)
            val totalRows = (safeMaxRow - minRow + 1).coerceAtLeast(1)

            val headerReserve = if (settings.showHeaderFooter) 22f else 4f
            val footerReserve = if (settings.showHeaderFooter) 18f else 4f
            val bodyH = (usableH - headerReserve - footerReserve).coerceAtLeast(80f)

            val pdfPlan = computeSheetPageBreakPlan(
                sheet = sheet,
                baseColWidthDp = 94f,
                baseRowHeightDp = 34f,
                effectiveRowCount = safeMaxRow + 1,
                scaleFactor = scaleFactor
            )

            val colChunks: List<IntRange> = when (settings.scalingMode) {
                PrintScalingMode.FIT_SHEET, PrintScalingMode.FIT_COLUMNS -> listOf(minCol..safeMaxCol)
                PrintScalingMode.NO_SCALING -> pdfPlan.colChunks
                else -> {
                    val colsPerPage = ((usableW / (70.5f * scaleFactor)).toInt()).coerceIn(2, totalCols)
                    (minCol..safeMaxCol step colsPerPage).map { start -> start..(start + colsPerPage - 1).coerceAtMost(safeMaxCol) }
                }
            }

            val baseRowH = (25.5f * scaleFactor).coerceIn(11f, 34f)
            val bodyRowChunks: List<IntRange> = when (settings.scalingMode) {
                PrintScalingMode.FIT_SHEET, PrintScalingMode.FIT_ROWS -> listOf(minRow..safeMaxRow)
                PrintScalingMode.NO_SCALING -> pdfPlan.rowChunks
                else -> {
                    val maxRowsFit = ((bodyH - baseRowH) / baseRowH).toInt().coerceAtLeast(3)
                    (minRow..safeMaxRow step maxRowsFit).map { start -> start..(start + maxRowsFit - 1).coerceAtMost(safeMaxRow) }
                }
            }

            bodyRowChunks.forEachIndexed { rChunkIdx, rRange ->
                colChunks.forEach { cRange ->
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                    val canvas = page.canvas

                    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (settings.isColor) Color.rgb(15, 23, 42) else Color.BLACK
                        textSize = 11.5f
                        typeface = Typeface.DEFAULT_BOLD
                    }
                    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (settings.isColor) Color.rgb(71, 85, 105) else Color.DKGRAY
                        textSize = 8.5f
                    }
                    val gridPaint = Paint().apply {
                        color = if (settings.isColor) Color.rgb(203, 213, 225) else Color.GRAY
                        style = Paint.Style.STROKE
                        strokeWidth = 0.65f
                    }
                    val hdrFill = Paint().apply {
                        color = if (settings.isColor) Color.rgb(220, 252, 231) else Color.rgb(232, 232, 232)
                        style = Paint.Style.FILL
                    }

                    if (settings.showHeaderFooter) {
                        val hdr = settings.headerText.ifBlank { sheet.pageSetup.headerText }.ifBlank { sheet.name }
                        canvas.drawText(hdr, mLeft, mTop + 11f, titlePaint)
                        val rightLbl = "Sheet ${sIdx + 1}/${workbook.sheets.size}"
                        canvas.drawText(rightLbl, pageW - mRight - subPaint.measureText(rightLbl), mTop + 11f, subPaint)
                    }

                    val colsToDraw = buildList {
                        if (sheet.pageSetup.repeatHeaderCol && cRange.first > 0 && 0 !in cRange) add(0)
                        for (c in cRange) add(c)
                    }
                    val colCount = colsToDraw.size.coerceAtLeast(1)
                    val colW = usableW / colCount
                    val rowsToDraw = buildList {
                        if (settings.repeatHeaders && rChunkIdx > 0 && 0 !in rRange) add(0)
                        for (r in rRange) add(r)
                    }
                    val effectiveRowH = if (settings.scalingMode == PrintScalingMode.FIT_SHEET || settings.scalingMode == PrintScalingMode.FIT_ROWS) {
                        (bodyH / (rowsToDraw.size + 1).coerceAtLeast(1)).coerceIn(8f, 28f)
                    } else {
                        baseRowH
                    }

                    val fontSize = when {
                        settings.shrinkToFit -> (effectiveRowH * 0.44f).coerceIn(5.5f, 10.5f)
                        else -> (effectiveRowH * 0.48f).coerceIn(6.5f, 11.5f)
                    }
                    val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(15, 23, 42)
                        textSize = fontSize
                    }

                    var y = mTop + headerReserve
                    // Column letter header strip
                    colsToDraw.forEachIndexed { ci, c ->
                        val left = mLeft + ci * colW
                        canvas.drawRect(left, y, left + colW, y + effectiveRowH, hdrFill)
                        if (settings.showGridlines) canvas.drawRect(left, y, left + colW, y + effectiveRowH, gridPaint)
                        cellPaint.typeface = Typeface.DEFAULT_BOLD
                        cellPaint.color = if (settings.isColor) Color.rgb(6, 95, 70) else Color.BLACK
                        val lbl = SpreadsheetUtils.colIndexToName(c)
                        val tx = left + (colW - cellPaint.measureText(lbl)) / 2f
                        canvas.drawText(lbl, tx, y + effectiveRowH * 0.68f, cellPaint)
                    }
                    y += effectiveRowH

                    rowsToDraw.forEach { r ->
                        colsToDraw.forEachIndexed { ci, c ->
                            val left = mLeft + ci * colW
                            val key = SpreadsheetUtils.toCellKey(r, c)
                            val cell = sheet.cells[key]
                            if (cell?.style?.bgColorHex?.isNotBlank() == true) {
                                val bgColor = parsePrintColor(cell.style.bgColorHex, Color.WHITE)
                                val finalBg = if (settings.isColor) bgColor else toGrayscaleColor(bgColor)
                                val bgPaint = Paint().apply { color = finalBg }
                                canvas.drawRect(left, y, left + colW, y + effectiveRowH, bgPaint)
                            }
                            if (settings.showGridlines) {
                                canvas.drawRect(left, y, left + colW, y + effectiveRowH, gridPaint)
                            }
                            val evalVal = evaluated[key]
                            val display = evalVal?.let { SpreadsheetUtils.formatValue(it, cell?.style ?: CellStyle()) }.orEmpty()
                            cellPaint.typeface = if (cell?.style?.bold == true || r == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                            val rawTextColor = parsePrintColor(cell?.style?.textColorHex, Color.rgb(15, 23, 42))
                            cellPaint.color = if (settings.isColor) rawTextColor else toGrayscaleColor(rawTextColor)

                            val maxChars = ((colW - 6f) / (fontSize * 0.56f)).toInt().coerceAtLeast(2)
                            val clipped = if (display.length > maxChars) display.take(maxChars - 1) + "…" else display
                            val textW = cellPaint.measureText(clipped)
                            val isNum = evalVal is EvalValue.Num
                            val drawX = when {
                                cell?.style?.align == HorizontalAlign.CENTER -> left + (colW - textW) / 2f
                                cell?.style?.align == HorizontalAlign.RIGHT || (isNum && cell?.style?.align != HorizontalAlign.LEFT) ->
                                    (left + colW - 3f - textW).coerceAtLeast(left + 2f)
                                else -> left + 3f
                            }
                            canvas.drawText(clipped, drawX, y + effectiveRowH * 0.68f, cellPaint)
                        }
                        y += effectiveRowH
                    }

                    // Dashed blue frame around printable region in Page Break Preview
                    if (settings.pageBreakPreview) {
                        val breakPaint = Paint().apply {
                            color = Color.rgb(37, 99, 235)
                            style = Paint.Style.STROKE
                            strokeWidth = 1.4f
                            pathEffect = DashPathEffect(floatArrayOf(8f, 5f), 0f)
                        }
                        canvas.drawRect(mLeft, mTop + headerReserve, mLeft + usableW, y, breakPaint)
                    }

                    if (settings.showHeaderFooter) {
                        val ft = settings.footerText.ifBlank { sheet.pageSetup.footerText }.ifBlank { "Shree Office" }
                        canvas.drawText(ft, mLeft, pageH - mBottom + 10f, subPaint)
                        val pLbl = "Page $pageNum"
                        canvas.drawText(pLbl, pageW - mRight - subPaint.measureText(pLbl), pageH - mBottom + 10f, subPaint)
                    }

                    pdf.finishPage(page)
                    pageNum++
                }
            }
        }

            FileOutputStream(outFile).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
    }

    // Re-renders any source PDF applying chosen paper size, orientation, margins, page range, grayscale, and N-up layout
    private fun imposePdf(srcFile: File, outFile: File, settings: PrintSettings): Int {
        if (!srcFile.exists() || srcFile.length() == 0L) return 0
        val outPdf = PdfDocument()
        var outPageCount = 0
        try {
            ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    val srcTotal = renderer.pageCount
                    if (srcTotal == 0) return 0
                val fromIdx = (settings.pageRangeFrom.coerceAtLeast(1) - 1).coerceIn(0, srcTotal - 1)
                val toIdx = if (settings.pageRangeTo <= 0) srcTotal - 1 else (settings.pageRangeTo - 1).coerceIn(fromIdx, srcTotal - 1)
                val indices = (fromIdx..toIdx).toList()

                val (pageW, pageH) = pageDimensions(settings)
                val mTop = settings.marginTopPt.coerceIn(8f, 96f)
                val mBottom = settings.marginBottomPt.coerceIn(8f, 96f)
                val mLeft = settings.marginLeftPt.coerceIn(8f, 96f)
                val mRight = settings.marginRightPt.coerceIn(8f, 96f)
                val nUp = settings.pagesPerSheet.coerceIn(1, 9)
                val (cols, rows) = when (nUp) {
                    2 -> if (settings.isLandscape) 2 to 1 else 1 to 2
                    4 -> 2 to 2
                    6 -> if (settings.isLandscape) 3 to 2 else 2 to 3
                    9 -> 3 to 3
                    else -> 1 to 1
                }
                val gap = if (nUp > 1) 8f else 0f
                val cellW = ((pageW - mLeft - mRight) - gap * (cols - 1)) / cols
                val cellH = ((pageH - mTop - mBottom) - gap * (rows - 1)) / rows
                val bmpPaint = if (settings.isColor) Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) else grayscalePaint()
                val slotBorder = Paint().apply { color = Color.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 0.6f }

                val chunks = indices.chunked(cols * rows)
                chunks.forEachIndexed { sheetIdx, chunk ->
                    val page = outPdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, sheetIdx + 1).create())
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    chunk.forEachIndexed { pos, srcIdx ->
                        val col = pos % cols
                        val row = pos / cols
                        val left = mLeft + col * (cellW + gap)
                        val top = mTop + row * (cellH + gap)

                        val srcPage = renderer.openPage(srcIdx)
                        val renderW: Int
                        val renderH: Int
                        val bmp: Bitmap
                        try {
                            renderW = (srcPage.width * 1.5f).roundToInt().coerceIn(480, 1400)
                            renderH = (srcPage.height * 1.5f).roundToInt().coerceIn(480, 1400)
                            bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            try {
                                bmp.eraseColor(Color.WHITE)
                                srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            } catch (t: Throwable) {
                                bmp.recycle()
                                throw t
                            }
                        } finally {
                            srcPage.close()
                        }

                        try {
                            val fitScale = min(cellW / bmp.width.toFloat(), cellH / bmp.height.toFloat())
                            val drawW = bmp.width * fitScale
                            val drawH = bmp.height * fitScale
                            val dx = left + (cellW - drawW) / 2f
                            val dy = top + (cellH - drawH) / 2f
                            val dst = RectF(dx, dy, dx + drawW, dy + drawH)
                            canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dst, bmpPaint)
                            if (nUp > 1 || settings.pageBreakPreview) {
                                canvas.drawRect(dst, slotBorder)
                            }
                        } finally {
                            bmp.recycle()
                        }
                    }

                    if (settings.showHeaderFooter && (settings.headerText.isNotBlank() || settings.footerText.isNotBlank())) {
                        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 8f }
                        if (settings.headerText.isNotBlank()) canvas.drawText(settings.headerText, mLeft, mTop - 4f, sub)
                        val footer = settings.footerText.ifBlank { "Page ${sheetIdx + 1}/${chunks.size}" }
                        canvas.drawText(footer, mLeft, pageH - 10f, sub)
                    }

                    outPdf.finishPage(page)
                    outPageCount++
                }
            }
        }

            FileOutputStream(outFile).use { outPdf.writeTo(it) }
            return outPageCount
        } finally {
            outPdf.close()
        }
    }

    // Launches the real Android System Print dialog (printer selection, Wi-Fi/USB printers, or Save as PDF)
    fun printWithSystemManager(
        context: Context,
        jobName: String,
        pdfFile: File,
        settings: PrintSettings
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val baseMedia = when (settings.paperSize) {
            PrintPaperSize.LETTER -> PrintAttributes.MediaSize.NA_LETTER
            PrintPaperSize.LEGAL -> PrintAttributes.MediaSize.NA_LEGAL
            PrintPaperSize.A5 -> PrintAttributes.MediaSize.ISO_A5
            PrintPaperSize.A3 -> PrintAttributes.MediaSize.ISO_A3
            PrintPaperSize.A4 -> PrintAttributes.MediaSize.ISO_A4
        }
        val media = if (settings.isLandscape) baseMedia.asLandscape() else baseMedia.asPortrait()
        val duplex = when (settings.duplexMode) {
            PrintDuplexMode.DUPLEX_LONG -> PrintAttributes.DUPLEX_MODE_LONG_EDGE
            PrintDuplexMode.DUPLEX_SHORT -> PrintAttributes.DUPLEX_MODE_SHORT_EDGE
            PrintDuplexMode.ONE_SIDED -> PrintAttributes.DUPLEX_MODE_NONE
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(media)
            .setColorMode(if (settings.isColor) PrintAttributes.COLOR_MODE_COLOR else PrintAttributes.COLOR_MODE_MONOCHROME)
            .setDuplexMode(duplex)
            .build()

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val pages = countPdfPages(pdfFile).coerceAtLeast(1)
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pages)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                if (!pdfFile.exists()) {
                    callback.onWriteFailed("Print preview file is no longer available")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            val buf = ByteArray(16 * 1024)
                            var len: Int
                            while (input.read(buf).also { len = it } != -1) {
                                if (cancellationSignal?.isCanceled == true) {
                                    callback.onWriteCancelled()
                                    return
                                }
                                output.write(buf, 0, len)
                            }
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, attrs)
    }

    private fun parsePrintColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try { Color.parseColor(hex) } catch (_: Exception) { fallback }
    }

    private fun toGrayscaleColor(color: Int): Int {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        val lum = (0.299 * r + 0.587 * g + 0.114 * b).roundToInt().coerceIn(0, 255)
        return Color.rgb(lum, lum, lum)
    }
}
