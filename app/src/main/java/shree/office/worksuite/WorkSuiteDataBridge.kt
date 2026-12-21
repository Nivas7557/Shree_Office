package shree.office.worksuite

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import shree.office.model.CellBorderStyle
import shree.office.model.CellMerge
import shree.office.model.CellStyle
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.NumberFormatType
import shree.office.model.SheetCell
import shree.office.model.SheetPageSetup
import shree.office.model.SheetWorkbook
import shree.office.model.SlideDeck
import shree.office.model.SlideElement
import shree.office.model.SlideElementKind
import shree.office.model.SlidePage
import shree.office.model.VerticalAlign
import shree.office.model.Worksheet

// Lossless two-way bridge connecting Shree Office persisted models <-> dynamic WorkSuite UI

fun colorToHex(c: Color?): String =
    if (c == null) "" else String.format("#%06X", 0xFFFFFF and c.toArgb())

fun hexToColor(hex: String): Color? {
    if (hex.isBlank()) return null
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        null
    }
}

fun Worksheet.toWsSheetData(): WsSheetData {
    val rawCells = mutableMapOf<String, String>()
    val wsStyles = mutableMapOf<String, WsCellStyle>()
    val notes = mutableMapOf<String, String>()
    val checks = mutableSetOf<String>()

    cells.forEach { (key, cell) ->
        val uk = key.uppercase()
        if (cell.rawValue.isNotEmpty()) rawCells[uk] = cell.rawValue
        if (cell.note.isNotBlank()) notes[uk] = cell.note
        val st = cell.style
        val borderMode = when (st.borderStyle) {
            CellBorderStyle.ALL -> WsBorderMode.ALL
            CellBorderStyle.THICK_BOX -> WsBorderMode.THICK_BOX
            CellBorderStyle.BOTTOM_DOUBLE -> WsBorderMode.BOTTOM
            else -> WsBorderMode.NONE
        }
        val currSym = if (st.numberFormat == NumberFormatType.CURRENCY_INR) "₹" else "$"
        wsStyles[uk] = WsCellStyle(
            fontFamily = st.fontFamily.ifBlank { "Calibri" },
            fontSize = st.fontSizeSp.toInt().coerceIn(8, 72),
            bold = st.bold,
            italic = st.italic,
            underline = st.underline,
            hAlign = when (st.align) {
                HorizontalAlign.CENTER -> WsHAlign.CENTER
                HorizontalAlign.RIGHT -> WsHAlign.RIGHT
                else -> WsHAlign.LEFT
            },
            vAlign = when (st.vAlign) {
                VerticalAlign.TOP -> WsVAlign.TOP
                VerticalAlign.BOTTOM -> WsVAlign.BOTTOM
                VerticalAlign.MIDDLE -> WsVAlign.MIDDLE
            },
            wrapText = st.wrapText,
            textColor = hexToColor(st.textColorHex),
            fillColor = hexToColor(st.bgColorHex),
            borderAll = borderMode != WsBorderMode.NONE,
            borderMode = borderMode,
            numberFormat = when (st.numberFormat) {
                NumberFormatType.CURRENCY_USD, NumberFormatType.CURRENCY_INR -> "Currency"
                NumberFormatType.PERCENT -> "Percent"
                NumberFormatType.NUMBER -> "Number"
                else -> "General"
            },
            currencySymbol = currSym,
            decimals = st.decimals,
            indent = st.indent
        )
    }

    return WsSheetData(
        id = id,
        name = name,
        cells = rawCells,
        styles = wsStyles,
        merged = merges.map { WsMergedRegion(it.startRow, it.startCol, it.startRow + it.rowSpan - 1, it.startCol + it.colSpan - 1) },
        colWidthsDp = colWidthsDp,
        rowHeightsDp = rowHeightsDp,
        showGridlines = showGridlines,
        showHeadings = true,
        hasFilter = filterCol != null,
        filterColumn = filterCol,
        comments = notes,
        checkboxes = checks,
        namedRanges = emptyMap(),
        headerText = pageSetup.headerText,
        footerText = pageSetup.footerText,
        frozenRows = frozenRows,
        frozenCols = frozenCols,
        pageSetup = pageSetup.toWsPageSetup()
    )
}

fun SheetPageSetup.toWsPageSetup(): WsPageSetup = WsPageSetup(
    marginPreset = when (marginPreset.uppercase()) {
        "NARROW" -> "Narrow"
        "WIDE" -> "Wide"
        "CUSTOM" -> "Custom"
        else -> "Normal"
    },
    leftIn = (marginLeftPt / 72f).coerceIn(0.2f, 2.0f),
    rightIn = (marginRightPt / 72f).coerceIn(0.2f, 2.0f),
    topIn = (marginTopPt / 72f).coerceIn(0.2f, 2.0f),
    bottomIn = (marginBottomPt / 72f).coerceIn(0.2f, 2.0f),
    orientation = if (isLandscape) "Landscape" else "Portrait",
    paperSize = paperSize.ifBlank { "A4" },
    printArea = printArea,
    pageBreaks = manualRowBreaks,
    colPageBreaks = manualColBreaks,
    repeatHeaderRow = repeatHeaderRow,
    repeatHeaderCol = repeatHeaderCol,
    fitToOnePage = fitToOnePage
)

fun WsPageSetup.toSheetPageSetup(existing: SheetPageSetup = SheetPageSetup()): SheetPageSetup = existing.copy(
    isLandscape = orientation.equals("Landscape", ignoreCase = true),
    paperSize = paperSize.uppercase(),
    marginPreset = marginPreset.uppercase(),
    marginTopPt = (topIn * 72f).coerceIn(10f, 144f),
    marginBottomPt = (bottomIn * 72f).coerceIn(10f, 144f),
    marginLeftPt = (leftIn * 72f).coerceIn(10f, 144f),
    marginRightPt = (rightIn * 72f).coerceIn(10f, 144f),
    printArea = printArea,
    repeatHeaderRow = repeatHeaderRow,
    repeatHeaderCol = repeatHeaderCol,
    fitToOnePage = fitToOnePage,
    manualRowBreaks = pageBreaks,
    manualColBreaks = colPageBreaks
)

fun WsSheetData.toWorksheet(existing: Worksheet): Worksheet {
    val allKeys = (cells.keys + styles.keys + comments.keys).toSet()
    val mappedCells = mutableMapOf<String, SheetCell>()
    allKeys.forEach { key ->
        val raw = cells[key].orEmpty()
        val st = styles[key] ?: WsCellStyle()
        val prev = existing.cells[key]
        val note = comments[key].orEmpty()
        val borderStyle = when (st.borderMode) {
            WsBorderMode.THICK_BOX -> CellBorderStyle.THICK_BOX
            WsBorderMode.BOTTOM -> CellBorderStyle.BOTTOM_DOUBLE
            WsBorderMode.ALL, WsBorderMode.OUTSIDE -> CellBorderStyle.ALL
            WsBorderMode.NONE -> if (st.borderAll) CellBorderStyle.ALL else CellBorderStyle.DEFAULT
        }
        val numFmt = when (st.numberFormat) {
            "Currency", "Accounting" -> if (st.currencySymbol == "₹") NumberFormatType.CURRENCY_INR else NumberFormatType.CURRENCY_USD
            "Percent" -> NumberFormatType.PERCENT
            "Number", "Comma" -> NumberFormatType.NUMBER
            else -> NumberFormatType.GENERAL
        }
        val cellStyle = CellStyle(
            bold = st.bold,
            italic = st.italic,
            underline = st.underline,
            fontSizeSp = st.fontSize.toFloat(),
            fontFamily = st.fontFamily,
            textColorHex = colorToHex(st.textColor),
            bgColorHex = colorToHex(st.fillColor),
            align = when (st.hAlign) {
                WsHAlign.CENTER -> HorizontalAlign.CENTER
                WsHAlign.RIGHT -> HorizontalAlign.RIGHT
                WsHAlign.LEFT -> HorizontalAlign.LEFT
            },
            vAlign = when (st.vAlign) {
                WsVAlign.TOP -> VerticalAlign.TOP
                WsVAlign.BOTTOM -> VerticalAlign.BOTTOM
                WsVAlign.MIDDLE -> VerticalAlign.MIDDLE
            },
            wrapText = st.wrapText,
            indent = st.indent,
            borderStyle = borderStyle,
            numberFormat = numFmt,
            decimals = st.decimals
        )
        if (raw.isNotEmpty() || cellStyle != CellStyle() || note.isNotEmpty()) {
            mappedCells[key] = SheetCell(
                rawValue = raw,
                style = cellStyle,
                validation = prev?.validation,
                note = note
            )
        }
    }
    return existing.copy(
        id = id,
        name = name,
        cells = mappedCells,
        colWidthsDp = colWidthsDp,
        rowHeightsDp = rowHeightsDp,
        showGridlines = showGridlines,
        merges = merged.map {
            CellMerge(
                it.startRow,
                it.startCol,
                (it.endRow - it.startRow + 1).coerceAtLeast(1),
                (it.endCol - it.startCol + 1).coerceAtLeast(1)
            )
        },
        filterCol = if (hasFilter) (filterColumn ?: 0) else null,
        frozenRows = frozenRows,
        frozenCols = frozenCols,
        pageSetup = pageSetup.toSheetPageSetup(existing.pageSetup).copy(
            headerText = headerText.ifBlank { existing.pageSetup.headerText },
            footerText = footerText.ifBlank { existing.pageSetup.footerText }
        )
    )
}

fun SheetWorkbook.updateFromWsSheets(wsSheets: List<WsSheetData>, activeIdx: Int): SheetWorkbook {
    val updated = wsSheets.mapIndexed { idx, ws ->
        val existing = sheets.getOrNull(idx) ?: Worksheet(id = ws.id, name = ws.name)
        ws.toWorksheet(existing)
    }
    return copy(sheets = updated, activeSheetIndex = activeIdx.coerceIn(0, (updated.size - 1).coerceAtLeast(0)))
}

fun DocDocument.toPlainEditorText(): String =
    blocks.joinToString("\n") { it.text }

fun DocDocument.withUpdatedPlainText(text: String): DocDocument {
    val lines = text.split("\n")
    val nextBlocks = lines.mapIndexed { idx, line ->
        val prev = blocks.getOrNull(idx)
        prev?.copy(text = line) ?: DocBlock(type = DocBlockType.PARAGRAPH, text = line)
    }
    return copy(blocks = if (nextBlocks.isEmpty()) listOf(DocBlock()) else nextBlocks)
}

fun SlideDeck.toWsSlides(): List<WsSlideItem> {
    if (slides.isEmpty()) return listOf(WsSlideItem())
    return slides.map { page ->
        val textEls = page.elements.filter { it.kind == SlideElementKind.TEXT }
        val titleEl = textEls.getOrNull(0)
        val subEl = textEls.getOrNull(1)
        val extras = textEls.drop(2).map { it.text }
        val bgCol = hexToColor(page.backgroundHex.orEmpty())
        val bgLong = bgCol?.toArgb()?.toLong()?.and(0xFFFFFFFFL) ?: 0xFFFFFFFFL
        WsSlideItem(
            title = titleEl?.text ?: "Untitled Slide",
            subtitle = subEl?.text ?: "",
            extraNotes = extras,
            bgHex = bgLong
        )
    }
}

fun SlideDeck.withUpdatedWsSlides(items: List<WsSlideItem>, activeIdx: Int): SlideDeck {
    val updated = items.mapIndexed { idx, item ->
        val prev = slides.getOrNull(idx) ?: SlidePage()
        val nonText = prev.elements.filterNot { it.kind == SlideElementKind.TEXT }
        val els = mutableListOf<SlideElement>()
        els.add(SlideElement(kind = SlideElementKind.TEXT, text = item.title, y = 0.2f, fontSizeSp = 24f, bold = true))
        if (item.subtitle.isNotBlank()) {
            els.add(SlideElement(kind = SlideElementKind.TEXT, text = item.subtitle, y = 0.48f, fontSizeSp = 15f))
        }
        item.extraNotes.forEachIndexed { eIdx, note ->
            els.add(SlideElement(kind = SlideElementKind.TEXT, text = note, y = (0.68f + eIdx * 0.1f).coerceAtMost(0.92f), fontSizeSp = 13f))
        }
        els.addAll(nonText)
        prev.copy(
            elements = els,
            backgroundHex = String.format("#%06X", 0xFFFFFFL and item.bgHex)
        )
    }
    return copy(slides = updated, activeSlideIndex = activeIdx.coerceIn(0, (updated.size - 1).coerceAtLeast(0)))
}
