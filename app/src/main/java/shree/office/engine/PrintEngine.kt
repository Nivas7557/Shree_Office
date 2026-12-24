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
import android.content.Intent
import android.content.pm.PackageManager
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import shree.office.model.CellBorderStyle
import shree.office.model.CellMerge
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
import shree.office.model.VerticalAlign
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

data class PrinterTargetOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val isSavePdf: Boolean = false
)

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
                PrintRangeMode.MULTIPLE_SHEETS -> settings.selectedSheetIndices.filter { it in workbook.sheets.indices }.sorted().ifEmpty {
                    listOf(workbook.activeSheetIndex.coerceIn(0, workbook.sheets.lastIndex.coerceAtLeast(0)))
                }
                else -> listOf(workbook.activeSheetIndex.coerceIn(0, workbook.sheets.lastIndex.coerceAtLeast(0)))
            }

            val scaleFactor = when (settings.scalingMode) {
                PrintScalingMode.CUSTOM -> (settings.customScalePct / 100f).coerceIn(0.45f, 2.0f)
                else -> 1f
            }

            var pageNum = 1
            targetSheetIndices.forEach { sIdx ->
                val rawSheet = workbook.sheets.getOrNull(sIdx) ?: return@forEach
                // Sync active PrintSettings page geometry into computeSheetPageBreakPlan so breaks & PDF stay 1:1
                val sheetForPrint = rawSheet.copy(
                    pageSetup = rawSheet.pageSetup.copy(
                        paperSize = settings.paperSize.name,
                        isLandscape = settings.isLandscape,
                        marginPreset = settings.marginPreset.name,
                        marginTopPt = mTop,
                        marginBottomPt = mBottom,
                        marginLeftPt = mLeft,
                        marginRightPt = mRight,
                        repeatHeaderRow = settings.repeatHeaders,
                        fitToOnePage = settings.scalingMode == PrintScalingMode.FIT_SHEET
                    )
                )
                val evaluated = FormulaEngine.evaluateWorksheet(workbook, sIdx)
                val areaBounds = parsePrintAreaBounds(sheetForPrint.pageSetup.printArea)

                val minRow = (areaBounds?.get(0) ?: 0).coerceIn(0, 199)
                val minCol = (areaBounds?.get(2) ?: 0).coerceIn(0, 25)
                var maxRow = areaBounds?.get(1) ?: 4
                var maxCol = areaBounds?.get(3) ?: 4
                if (areaBounds == null) {
                    sheetForPrint.cells.keys.forEach { k ->
                        SpreadsheetUtils.parseCellKey(k)?.let { (r, c) ->
                            if (r > maxRow) maxRow = r
                            if (c > maxCol) maxCol = c
                        }
                    }
                    sheetForPrint.merges.forEach { m ->
                        if (m.startRow + m.rowSpan - 1 > maxRow) maxRow = m.startRow + m.rowSpan - 1
                        if (m.startCol + m.colSpan - 1 > maxCol) maxCol = m.startCol + m.colSpan - 1
                    }
                }
                val safeMaxCol = maxCol.coerceIn(minCol, 25)
                val safeMaxRow = maxRow.coerceIn(minRow, 199)

                val headerReserve = if (settings.showHeaderFooter) 20f else 4f
                val footerReserve = if (settings.showHeaderFooter) 18f else 4f
                val bodyH = (usableH - headerReserve - footerReserve).coerceAtLeast(80f)

                // Compute proportional natural widths in PDF points per column (respecting colWidthsDp + content)
                val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = (9.5f * scaleFactor).coerceIn(6f, 13f)
                    typeface = Typeface.DEFAULT_BOLD
                }
                val naturalColPt = mutableMapOf<Int, Float>()
                for (c in 0..safeMaxCol) {
                    val dpW = sheetForPrint.colWidthsDp[c] ?: 82f
                    var bestPt = dpW * 0.78f * scaleFactor
                    if (sheetForPrint.colWidthsDp[c] == null) {
                        var widestText = 32f
                        for (r in minRow..safeMaxRow) {
                            val k = SpreadsheetUtils.toCellKey(r, c)
                            val cCell = sheetForPrint.cells[k]
                            if (cCell?.style?.wrapText == true) continue
                            val txt = evaluated[k]?.let { SpreadsheetUtils.formatValue(it, cCell?.style ?: CellStyle()) }.orEmpty()
                            if (txt.isNotEmpty()) {
                                val w = measurePaint.measureText(txt.take(36)) + 12f
                                if (w > widestText) widestText = w
                            }
                        }
                        bestPt = maxOf(bestPt * 0.78f, widestText.coerceIn(36f, 165f))
                    }
                    naturalColPt[c] = bestPt.coerceAtLeast(28f)
                }

                val colChunks: List<IntRange> = when (settings.scalingMode) {
                    PrintScalingMode.FIT_SHEET, PrintScalingMode.FIT_COLUMNS -> listOf(minCol..safeMaxCol)
                    else -> {
                        val rowNumGutter = if (settings.showRowColHeadings) 24f else 0f
                        val colBudget = (usableW - rowNumGutter).coerceAtLeast(80f)
                        val chunks = mutableListOf<IntRange>()
                        var startC = minCol
                        var accW = 0f
                        var lastC = minCol
                        for (c in minCol..safeMaxCol) {
                            if (c in sheetForPrint.hiddenCols) continue
                            val cw = naturalColPt[c] ?: 62f
                            val hitsManual = c > startC && lastC in sheetForPrint.pageSetup.manualColBreaks
                            val hitsWidth = c > startC && accW + cw > colBudget
                            if (hitsManual || hitsWidth) {
                                chunks.add(startC..lastC)
                                startC = c
                                accW = cw
                            } else {
                                accW += cw
                            }
                            lastC = c
                        }
                        if (startC <= safeMaxCol) chunks.add(startC..safeMaxCol)
                        chunks.ifEmpty { listOf(minCol..safeMaxCol) }
                    }
                }

                val baseRowPt = (21f * scaleFactor).coerceIn(12f, 34f)
                val bodyRowChunks: List<IntRange> = when (settings.scalingMode) {
                    PrintScalingMode.FIT_SHEET, PrintScalingMode.FIT_ROWS -> listOf(minRow..safeMaxRow)
                    else -> {
                        val chunks = mutableListOf<IntRange>()
                        var startR = minRow
                        var accH = 0f
                        var lastR = minRow
                        val colHeadingStrip = if (settings.showRowColHeadings) 16f else 0f
                        for (r in minRow..safeMaxRow) {
                            if (r in sheetForPrint.hiddenRows) continue
                            val rh = ((sheetForPrint.rowHeightsDp[r]?.times(0.78f * scaleFactor)) ?: baseRowPt).coerceIn(12f, 84f)
                            val budget = (bodyH - colHeadingStrip).coerceAtLeast(60f)
                            val hitsManual = r > startR && lastR in sheetForPrint.pageSetup.manualRowBreaks
                            val hitsHeight = r > startR && accH + rh > budget
                            if (hitsManual || hitsHeight) {
                                chunks.add(startR..lastR)
                                startR = r
                                accH = rh
                            } else {
                                accH += rh
                            }
                            lastR = r
                        }
                        if (startR <= safeMaxRow) chunks.add(startR..safeMaxRow)
                        chunks.ifEmpty { listOf(minRow..safeMaxRow) }
                    }
                }

                bodyRowChunks.forEachIndexed { rChunkIdx, rRange ->
                    colChunks.forEach { cRange ->
                        val colsToDraw = buildList {
                            if (sheetForPrint.pageSetup.repeatHeaderCol && cRange.first > 0 && 0 !in cRange && 0 !in sheetForPrint.hiddenCols) add(0)
                            for (c in cRange) if (c !in sheetForPrint.hiddenCols) add(c)
                        }
                        val rowsToDraw = buildList {
                            if (settings.repeatHeaders && rChunkIdx > 0 && 0 !in rRange && 0 !in sheetForPrint.hiddenRows) add(0)
                            for (r in rRange) if (r !in sheetForPrint.hiddenRows) add(r)
                        }
                        if (colsToDraw.isEmpty() || rowsToDraw.isEmpty()) return@forEach

                        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                        val canvas = page.canvas

                        val rowNumGutter = if (settings.showRowColHeadings) 24f else 0f
                        val gridBudgetW = (usableW - rowNumGutter).coerceAtLeast(80f)
                        val rawWidths = colsToDraw.map { naturalColPt[it] ?: 62f }
                        val sumRawW = rawWidths.sum().coerceAtLeast(1f)
                        val widthScale = when {
                            settings.scalingMode == PrintScalingMode.FIT_SHEET ||
                                settings.scalingMode == PrintScalingMode.FIT_COLUMNS ||
                                sumRawW > gridBudgetW -> gridBudgetW / sumRawW
                            else -> 1f
                        }
                        val finalColWidths = rawWidths.map { it * widthScale }
                        val colLefts = FloatArray(colsToDraw.size)
                        var cx = mLeft + rowNumGutter
                        finalColWidths.forEachIndexed { i, w ->
                            colLefts[i] = cx
                            cx += w
                        }
                        val totalTableW = (cx - mLeft).coerceAtLeast(20f)

                        val headingRowH = if (settings.showRowColHeadings) 16f else 0f
                        val baseFontSize = when {
                            settings.scalingMode == PrintScalingMode.FIT_SHEET || settings.scalingMode == PrintScalingMode.FIT_COLUMNS ->
                                (9.2f * widthScale.coerceIn(0.65f, 1.08f)).coerceIn(6.2f, 10.5f)
                            settings.shrinkToFit -> (8.4f * scaleFactor).coerceIn(6f, 10.5f)
                            else -> (9.3f * scaleFactor).coerceIn(6.8f, 12f)
                        }
                        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(15, 23, 42)
                            textSize = baseFontSize
                        }

                        // Compute wrapped lines and exact dynamic row heights for each row
                        val rowHeights = FloatArray(rowsToDraw.size)
                        val wrappedCache = HashMap<Long, List<String>>()
                        rowsToDraw.forEachIndexed { ri, r ->
                            var rh = ((sheetForPrint.rowHeightsDp[r]?.times(0.78f * scaleFactor)) ?: baseRowPt).coerceIn(14f, 92f)
                            colsToDraw.forEachIndexed { ci, c ->
                                val key = SpreadsheetUtils.toCellKey(r, c)
                                val cell = sheetForPrint.cells[key]
                                val st = cell?.style ?: CellStyle()
                                val evalVal = evaluated[key]
                                val display = evalVal?.let { SpreadsheetUtils.formatValue(it, st) }.orEmpty()
                                if (display.isNotEmpty() && (st.wrapText || display.contains('\n'))) {
                                    cellPaint.typeface = if (st.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                    val cellW = finalColWidths[ci]
                                    val lines = wrapPdfCellText(display, (cellW - 6f).coerceAtLeast(16f), cellPaint)
                                    wrappedCache[r.toLong() shl 16 or c.toLong()] = lines
                                    val needed = lines.size * (baseFontSize * 1.24f) + 6f
                                    if (needed > rh) rh = needed.coerceAtMost(120f)
                                }
                            }
                            rowHeights[ri] = rh
                        }

                        val sumRowH = rowHeights.sum().coerceAtLeast(1f)
                        val availRowsH = (bodyH - headingRowH).coerceAtLeast(40f)
                        if ((settings.scalingMode == PrintScalingMode.FIT_SHEET || settings.scalingMode == PrintScalingMode.FIT_ROWS) && sumRowH > availRowsH) {
                            val hScale = availRowsH / sumRowH
                            for (i in rowHeights.indices) rowHeights[i] = (rowHeights[i] * hScale).coerceAtLeast(10f)
                        }

                        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (settings.isColor) Color.rgb(15, 23, 42) else Color.BLACK
                            textSize = 11f
                            typeface = Typeface.DEFAULT_BOLD
                        }
                        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (settings.isColor) Color.rgb(71, 85, 105) else Color.DKGRAY
                            textSize = 8.2f
                        }
                        val gridPaint = Paint().apply {
                            color = if (settings.isColor) Color.rgb(203, 213, 225) else Color.LTGRAY
                            style = Paint.Style.STROKE
                            strokeWidth = 0.55f
                        }
                        val hdrFill = Paint().apply {
                            color = if (settings.isColor) Color.rgb(220, 252, 231) else Color.rgb(235, 235, 235)
                            style = Paint.Style.FILL
                        }

                        if (settings.showHeaderFooter) {
                            val hdr = settings.headerText.ifBlank { sheetForPrint.pageSetup.headerText }.ifBlank { sheetForPrint.name }
                            canvas.drawText(hdr, mLeft, mTop + 10f, titlePaint)
                            val rightLbl = "Sheet ${sIdx + 1}/${workbook.sheets.size}"
                            canvas.drawText(rightLbl, pageW - mRight - subPaint.measureText(rightLbl), mTop + 10f, subPaint)
                        }

                        var y = mTop + headerReserve
                        if (settings.showRowColHeadings) {
                            if (rowNumGutter > 0f) {
                                canvas.drawRect(mLeft, y, mLeft + rowNumGutter, y + headingRowH, hdrFill)
                                canvas.drawRect(mLeft, y, mLeft + rowNumGutter, y + headingRowH, gridPaint)
                            }
                            colsToDraw.forEachIndexed { ci, c ->
                                val left = colLefts[ci]
                                val cw = finalColWidths[ci]
                                canvas.drawRect(left, y, left + cw, y + headingRowH, hdrFill)
                                canvas.drawRect(left, y, left + cw, y + headingRowH, gridPaint)
                                cellPaint.typeface = Typeface.DEFAULT_BOLD
                                cellPaint.color = if (settings.isColor) Color.rgb(6, 95, 70) else Color.BLACK
                                val lbl = SpreadsheetUtils.colIndexToName(c)
                                val tx = left + (cw - cellPaint.measureText(lbl)) / 2f
                                canvas.drawText(lbl, tx, y + headingRowH * 0.72f, cellPaint)
                            }
                            y += headingRowH
                        }

                        val tableTopY = y
                        // Build row Y offsets for merge span calculation
                        val rowTops = FloatArray(rowsToDraw.size)
                        var ry = y
                        rowHeights.forEachIndexed { ri, rh ->
                            rowTops[ri] = ry
                            ry += rh
                        }

                        val colIdxMap = colsToDraw.withIndex().associate { (i, c) -> c to i }
                        val rowIdxMap = rowsToDraw.withIndex().associate { (i, r) -> r to i }

                        rowsToDraw.forEachIndexed { ri, r ->
                            val rowTop = rowTops[ri]
                            val rh = rowHeights[ri]
                            if (settings.showRowColHeadings && rowNumGutter > 0f) {
                                canvas.drawRect(mLeft, rowTop, mLeft + rowNumGutter, rowTop + rh, hdrFill)
                                canvas.drawRect(mLeft, rowTop, mLeft + rowNumGutter, rowTop + rh, gridPaint)
                                cellPaint.typeface = Typeface.DEFAULT_BOLD
                                cellPaint.color = if (settings.isColor) Color.rgb(6, 95, 70) else Color.BLACK
                                val rLbl = "${r + 1}"
                                val rx = mLeft + (rowNumGutter - cellPaint.measureText(rLbl)) / 2f
                                canvas.drawText(rLbl, rx, rowTop + rh * 0.65f, cellPaint)
                            }

                            colsToDraw.forEachIndexed { ci, c ->
                                val merge: CellMerge? = sheetForPrint.merges.firstOrNull {
                                    r in it.startRow until (it.startRow + it.rowSpan) &&
                                        c in it.startCol until (it.startCol + it.colSpan)
                                }
                                val isMergeOrigin = merge != null && merge.startRow == r && merge.startCol == c
                                if (merge != null && !isMergeOrigin) return@forEachIndexed

                                val left = colLefts[ci]
                                var cellW = finalColWidths[ci]
                                var cellH = rh
                                if (isMergeOrigin) {
                                    val m = merge!!
                                    cellW = (m.startCol until (m.startCol + m.colSpan))
                                        .mapNotNull { mc -> colIdxMap[mc]?.let { finalColWidths[it] } }
                                        .sum().coerceAtLeast(cellW)
                                    cellH = (m.startRow until (m.startRow + m.rowSpan))
                                        .mapNotNull { mr -> rowIdxMap[mr]?.let { rowHeights[it] } }
                                        .sum().coerceAtLeast(cellH)
                                }

                                val key = SpreadsheetUtils.toCellKey(r, c)
                                val cell = sheetForPrint.cells[key]
                                val st = cell?.style ?: CellStyle()
                                val evalVal = evaluated[key]

                                // Conditional formatting highlight fallback
                                var condBg: Int? = null
                                val numVal = (evalVal as? EvalValue.Num)?.value ?: evalVal?.toString()?.toDoubleOrNull()
                                val strVal = evalVal?.let { SpreadsheetUtils.formatValue(it, st) }.orEmpty()
                                if (st.bgColorHex.isBlank()) {
                                    sheetForPrint.conditionalRules.forEach { rule ->
                                        if (rule.colIndex != -1 && rule.colIndex != c) return@forEach
                                        val thrNum = rule.threshold.toDoubleOrNull()
                                        val matches = when (rule.operator) {
                                            ">" -> numVal != null && thrNum != null && numVal > thrNum
                                            "<" -> numVal != null && thrNum != null && numVal < thrNum
                                            ">=" -> numVal != null && thrNum != null && numVal >= thrNum
                                            "<=" -> numVal != null && thrNum != null && numVal <= thrNum
                                            "=" -> strVal.equals(rule.threshold, ignoreCase = true) || (numVal != null && thrNum != null && numVal == thrNum)
                                            "CONTAINS" -> rule.threshold.isNotBlank() && strVal.contains(rule.threshold, ignoreCase = true)
                                            else -> false
                                        }
                                        if (matches) condBg = parsePrintColor(rule.fillHex, Color.rgb(198, 239, 206))
                                    }
                                }

                                val explicitBg = if (st.bgColorHex.isNotBlank()) parsePrintColor(st.bgColorHex, Color.WHITE) else condBg
                                if (explicitBg != null) {
                                    val finalBg = if (settings.isColor) explicitBg else toGrayscaleColor(explicitBg)
                                    canvas.drawRect(left, rowTop, left + cellW, rowTop + cellH, Paint().apply { color = finalBg })
                                }

                                if (settings.showGridlines) {
                                    canvas.drawRect(left, rowTop, left + cellW, rowTop + cellH, gridPaint)
                                }

                                when (st.borderStyle) {
                                    CellBorderStyle.ALL -> {
                                        val bp = Paint().apply { color = Color.rgb(51, 65, 85); style = Paint.Style.STROKE; strokeWidth = 0.85f }
                                        canvas.drawRect(left, rowTop, left + cellW, rowTop + cellH, bp)
                                    }
                                    CellBorderStyle.THICK_BOX -> {
                                        val bp = Paint().apply { color = Color.rgb(15, 23, 42); style = Paint.Style.STROKE; strokeWidth = 1.65f }
                                        canvas.drawRect(left, rowTop, left + cellW, rowTop + cellH, bp)
                                    }
                                    CellBorderStyle.BOTTOM_DOUBLE -> {
                                        val bp = Paint().apply { color = Color.rgb(15, 23, 42); style = Paint.Style.STROKE; strokeWidth = 0.95f }
                                        canvas.drawLine(left, rowTop + cellH - 2.2f, left + cellW, rowTop + cellH - 2.2f, bp)
                                        canvas.drawLine(left, rowTop + cellH - 0.5f, left + cellW, rowTop + cellH - 0.5f, bp)
                                    }
                                    else -> Unit
                                }

                                val display = evalVal?.let { SpreadsheetUtils.formatValue(it, st) }.orEmpty()
                                if (display.isNotEmpty()) {
                                    // Respect explicit cell bold styling instead of forcing row 0 bold during print
                                    cellPaint.typeface = when {
                                        st.bold && st.italic -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
                                        st.bold -> Typeface.DEFAULT_BOLD
                                        st.italic -> Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                                        else -> Typeface.DEFAULT
                                    }
                                    cellPaint.isUnderlineText = st.underline
                                    val rawTextColor = parsePrintColor(st.textColorHex, Color.rgb(15, 23, 42))
                                    cellPaint.color = if (settings.isColor) rawTextColor else toGrayscaleColor(rawTextColor)

                                    val lines = wrappedCache[r.toLong() shl 16 or c.toLong()] ?: listOf(clipPdfText(display, (cellW - 6f).coerceAtLeast(10f), cellPaint))
                                    val lineStep = baseFontSize * 1.2f
                                    val textBlockH = lines.size * lineStep
                                    val startY = when (st.vAlign) {
                                        VerticalAlign.TOP -> rowTop + baseFontSize + 2.5f
                                        VerticalAlign.BOTTOM -> (rowTop + cellH - 3f - (lines.size - 1) * lineStep)
                                        VerticalAlign.MIDDLE -> rowTop + (cellH - textBlockH) / 2f + baseFontSize * 0.9f
                                    }
                                    val isNum = evalVal is EvalValue.Num
                                    canvas.save()
                                    canvas.clipRect(left + 1.5f, rowTop + 1f, left + cellW - 1.5f, rowTop + cellH - 1f)
                                    lines.forEachIndexed { li, line ->
                                        val tw = cellPaint.measureText(line)
                                        val drawX = when {
                                            st.align == HorizontalAlign.CENTER -> left + (cellW - tw) / 2f
                                            st.align == HorizontalAlign.RIGHT || (isNum && st.align != HorizontalAlign.LEFT) ->
                                                (left + cellW - 3.5f - tw).coerceAtLeast(left + 2f)
                                            else -> left + 3.5f + (st.indent * 5f)
                                        }
                                        canvas.drawText(line, drawX, startY + li * lineStep, cellPaint)
                                    }
                                    canvas.restore()
                                    cellPaint.isUnderlineText = false
                                }
                            }
                        }

                        if (settings.pageBreakPreview) {
                            val breakPaint = Paint().apply {
                                color = Color.rgb(37, 99, 235)
                                style = Paint.Style.STROKE
                                strokeWidth = 1.4f
                                pathEffect = DashPathEffect(floatArrayOf(8f, 5f), 0f)
                            }
                            canvas.drawRect(mLeft, tableTopY, mLeft + totalTableW, ry, breakPaint)
                        }

                        if (settings.showHeaderFooter) {
                            val ft = settings.footerText.ifBlank { sheetForPrint.pageSetup.footerText }.ifBlank { "Shree Office" }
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

    private fun clipPdfText(text: String, maxWidthPx: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxWidthPx) return text
        var end = paint.breakText(text, true, (maxWidthPx - paint.measureText("…")).coerceAtLeast(4f), null)
        end = end.coerceIn(0, text.length)
        return if (end <= 1) text.take(1) else text.substring(0, end) + "…"
    }

    private fun wrapPdfCellText(text: String, maxWidthPx: Float, paint: Paint): List<String> {
        val result = mutableListOf<String>()
        text.split('\n').forEach { para ->
            if (para.isEmpty()) {
                result.add("")
                return@forEach
            }
            var idx = 0
            while (idx < para.length) {
                val count = paint.breakText(para, idx, para.length, true, maxWidthPx, null).coerceAtLeast(1)
                var sliceEnd = idx + count
                if (sliceEnd < para.length) {
                    val lastSpace = para.lastIndexOf(' ', sliceEnd - 1)
                    if (lastSpace > idx) sliceEnd = lastSpace + 1
                }
                result.add(para.substring(idx, sliceEnd).trimEnd())
                idx = sliceEnd
            }
        }
        return result.ifEmpty { listOf("") }
    }

    // Discovers Android built-in / installed system print services plus "Print to PDF"
    fun discoverPrintTargets(context: Context): List<PrinterTargetOption> {
        val out = mutableListOf<PrinterTargetOption>()
        out += PrinterTargetOption(
            id = "pdf_save",
            label = "Print to PDF",
            subtitle = "Save PDF file to device storage",
            isSavePdf = true
        )
        out += PrinterTargetOption(
            id = "system_spooler",
            label = "Default Print Service",
            subtitle = "Android system spooler & Wi-Fi/USB printers",
            isSavePdf = false
        )
        runCatching {
            val pm = context.packageManager
            val intent = Intent("android.printservice.PrintService")
            @Suppress("DEPRECATION")
            val services = pm.queryIntentServices(intent, PackageManager.GET_META_DATA)
            val seen = mutableSetOf<String>()
            services.forEach { ri ->
                val svcLabel = ri.loadLabel(pm)?.toString()?.trim().orEmpty()
                val pkg = ri.serviceInfo?.packageName ?: return@forEach
                if (svcLabel.isNotBlank() && !svcLabel.equals("Default Print Service", ignoreCase = true) && seen.add(pkg)) {
                    out += PrinterTargetOption(
                        id = "svc_$pkg",
                        label = svcLabel,
                        subtitle = pkg,
                        isSavePdf = false
                    )
                }
            }
        }
        return out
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

    // Launches the real Android System Print dialog using an isolated spool copy so dialog dismissal never deletes active print data
    fun printWithSystemManager(
        context: Context,
        jobName: String,
        pdfFile: File,
        settings: PrintSettings
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val spoolFile = File(context.cacheDir, "ws_print_spool_${System.currentTimeMillis()}.pdf")
        try {
            pdfFile.copyTo(spoolFile, overwrite = true)
        } catch (_: Exception) {
            return
        }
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
                val pages = countPdfPages(spoolFile).coerceAtLeast(1)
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
                if (!spoolFile.exists()) {
                    callback.onWriteFailed("Print spool file is no longer available")
                    return
                }
                try {
                    FileInputStream(spoolFile).use { input ->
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

            // Deletes the temporary print spool copy once the system print flow completes or cancels
            override fun onFinish() {
                runCatching { spoolFile.delete() }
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
