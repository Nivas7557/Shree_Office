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

// Real PDF imposition + rendering + Android PrintManager bridge honoring every PrintSettings control
// across Excel, Word, PowerPoint, and PDF files.
object PrintEngine {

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

            var maxRow = 5
            var maxCol = 5
            sheet.cells.keys.forEach { k ->
                SpreadsheetUtils.parseCellKey(k)?.let { (r, c) ->
                    if (r > maxRow) maxRow = r
                    if (c > maxCol) maxCol = c
                }
            }
            val totalCols = (maxCol + 1).coerceIn(1, 20)
            val totalRows = (maxRow + 1).coerceIn(1, 200)

            val headerReserve = if (settings.showHeaderFooter) 22f else 4f
            val footerReserve = if (settings.showHeaderFooter) 18f else 4f
            val bodyH = (usableH - headerReserve - footerReserve).coerceAtLeast(80f)

            val colChunks: List<IntRange> = when (settings.scalingMode) {
                PrintScalingMode.FIT_SHEET, PrintScalingMode.FIT_COLUMNS -> listOf(0 until totalCols)
                else -> {
                    val colsPerPage = ((usableW / (76f * scaleFactor)).toInt()).coerceIn(2, totalCols)
                    (0 until totalCols step colsPerPage).map { start -> start until (start + colsPerPage).coerceAtMost(totalCols) }
                }
            }

            val baseRowH = (20f * scaleFactor).coerceIn(11f, 32f)
            val bodyRowChunks: List<IntRange> = when (settings.scalingMode) {
                PrintScalingMode.FIT_SHEET, PrintScalingMode.FIT_ROWS -> listOf(0 until totalRows)
                else -> {
                    val maxRowsFit = ((bodyH - baseRowH) / baseRowH).toInt().coerceAtLeast(3)
                    (0 until totalRows step maxRowsFit).map { start -> start until (start + maxRowsFit).coerceAtMost(totalRows) }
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
                        val hdr = settings.headerText.ifBlank { sheet.name }
                        canvas.drawText(hdr, mLeft, mTop + 11f, titlePaint)
                        val rightLbl = "Sheet ${sIdx + 1}/${workbook.sheets.size}"
                        canvas.drawText(rightLbl, pageW - mRight - subPaint.measureText(rightLbl), mTop + 11f, subPaint)
                    }

                    val colCount = (cRange.last - cRange.first + 1).coerceAtLeast(1)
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
                    for (ci in 0 until colCount) {
                        val c = cRange.first + ci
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
                        for (ci in 0 until colCount) {
                            val c = cRange.first + ci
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
                        val ft = settings.footerText.ifBlank { "Shree Office" }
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
