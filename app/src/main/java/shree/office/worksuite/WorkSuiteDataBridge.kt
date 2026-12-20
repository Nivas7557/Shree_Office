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
    cells.forEach { (key, cell) ->
        if (cell.rawValue.isNotEmpty()) rawCells[key.uppercase()] = cell.rawValue
        val st = cell.style
        wsStyles[key.uppercase()] = WsCellStyle(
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
            borderAll = st.borderStyle == CellBorderStyle.ALL || st.borderStyle == CellBorderStyle.THICK_BOX,
            numberFormat = when (st.numberFormat) {
                NumberFormatType.CURRENCY_USD -> "Currency"
                NumberFormatType.CURRENCY_INR -> "Currency"
                NumberFormatType.PERCENT -> "Percent"
                NumberFormatType.NUMBER -> "Number"
                else -> "General"
            },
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
        hasFilter = filterCol != null
    )
}

fun WsSheetData.toWorksheet(existing: Worksheet): Worksheet {
    val allKeys = (cells.keys + styles.keys).toSet()
    val mappedCells = mutableMapOf<String, SheetCell>()
    allKeys.forEach { key ->
        val raw = cells[key].orEmpty()
        val st = styles[key] ?: WsCellStyle()
        val prev = existing.cells[key]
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
            borderStyle = if (st.borderAll) CellBorderStyle.ALL else CellBorderStyle.DEFAULT,
            numberFormat = when (st.numberFormat) {
                "Currency", "Accounting" -> NumberFormatType.CURRENCY_USD
                "Percent" -> NumberFormatType.PERCENT
                "Number", "Comma" -> NumberFormatType.NUMBER
                else -> NumberFormatType.GENERAL
            },
            decimals = st.decimals
        )
        if (raw.isNotEmpty() || cellStyle != CellStyle() || prev?.note?.isNotEmpty() == true) {
            mappedCells[key] = SheetCell(
                rawValue = raw,
                style = cellStyle,
                validation = prev?.validation,
                note = prev?.note.orEmpty()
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
        merges = merged.map { CellMerge(it.startRow, it.startCol, (it.endRow - it.startRow + 1).coerceAtLeast(1), (it.endCol - it.startCol + 1).coerceAtLeast(1)) },
        filterCol = if (hasFilter) 0 else null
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
        val titleEl = page.elements.firstOrNull { it.kind == SlideElementKind.TEXT }
        val subEl = page.elements.filter { it.kind == SlideElementKind.TEXT }.getOrNull(1)
        WsSlideItem(
            title = titleEl?.text ?: "Untitled Slide",
            subtitle = subEl?.text ?: ""
        )
    }
}

fun SlideDeck.withUpdatedWsSlides(items: List<WsSlideItem>, activeIdx: Int): SlideDeck {
    val updated = items.mapIndexed { idx, item ->
        val prev = slides.getOrNull(idx) ?: SlidePage()
        val els = prev.elements.toMutableList()
        val textIndices = els.indices.filter { els[it].kind == SlideElementKind.TEXT }
        if (textIndices.isNotEmpty()) {
            els[textIndices[0]] = els[textIndices[0]].copy(text = item.title)
        } else {
            els.add(SlideElement(kind = SlideElementKind.TEXT, text = item.title, y = 0.2f, fontSizeSp = 24f, bold = true))
        }
        if (textIndices.size > 1) {
            els[textIndices[1]] = els[textIndices[1]].copy(text = item.subtitle)
        } else if (item.subtitle.isNotBlank()) {
            els.add(SlideElement(kind = SlideElementKind.TEXT, text = item.subtitle, y = 0.48f, fontSizeSp = 15f))
        }
        prev.copy(elements = els)
    }
    return copy(slides = updated, activeSlideIndex = activeIdx.coerceIn(0, (updated.size - 1).coerceAtLeast(0)))
}
