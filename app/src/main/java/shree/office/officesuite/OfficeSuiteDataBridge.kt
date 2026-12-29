package shree.office.officesuite

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import shree.office.model.CellBorderStyle
import shree.office.model.CellMerge
import shree.office.model.CellStyle
import shree.office.model.CellValidation
import shree.office.model.ChartKind
import shree.office.model.ConditionalRule
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.InkPoint
import shree.office.model.InkStroke
import shree.office.model.NumberFormatType
import shree.office.model.ShapeKind
import shree.office.model.SheetCell
import shree.office.model.SheetChart
import shree.office.model.SheetPageSetup
import shree.office.model.SheetWorkbook
import shree.office.model.SlideDeck
import shree.office.model.SlideElement
import shree.office.model.SlideElementKind
import shree.office.model.SlidePage
import shree.office.model.SlideThemes
import shree.office.model.SlideTransition
import shree.office.model.VerticalAlign
import shree.office.model.Worksheet
import shree.office.model.WorksheetFormControl
import shree.office.model.WorksheetShape

// Lossless two-way bridge connecting Shree Office persisted models <-> dynamic OfficeSuite UI

// Converts a Compose Color to uppercase #RRGGBB hex string
fun colorToHex(c: Color?): String =
    if (c == null) "" else String.format("#%06X", 0xFFFFFF and c.toArgb())

// Safely parses a #RRGGBB / #AARRGGBB hex string into Compose Color in pure Kotlin (JVM-test & Android safe)
fun hexToColor(hex: String): Color? {
    val clean = hex.trim().removePrefix("#")
    val argb = when (clean.length) {
        6 -> clean.toLongOrNull(16)?.let { 0xFF000000L or it }
        8 -> clean.toLongOrNull(16)
        else -> null
    } ?: return null
    return Color(argb)
}

// Converts a Color into 0xAARRGGBB Long for WsSlideItem fields
private fun colorHexToLong(hex: String?): Long? {
    val col = hexToColor(hex.orEmpty()) ?: return null
    return col.toArgb().toLong() and 0xFFFFFFFFL
}

// Formats a 0xAARRGGBB Long into #RRGGBB hex
private fun longToRgbHex(argb: Long): String = String.format("#%06X", 0xFFFFFFL and argb)

private val DEFAULT_WS_CELL_STYLE = WsCellStyle()
private val DEFAULT_CELL_STYLE = CellStyle()

// Lightweight metadata shell for off-screen worksheet tabs so multi-sheet workbooks open instantaneously
fun Worksheet.toWsSheetShell(workbookNamedRanges: Map<String, String> = emptyMap()): WsSheetData = WsSheetData(
    id = id,
    name = name,
    showGridlines = showGridlines,
    showHeadings = true,
    isProtected = isProtected,
    frozenRows = frozenRows,
    frozenCols = frozenCols,
    namedRanges = workbookNamedRanges,
    pageSetup = pageSetup.toWsPageSetup(),
    tabColorHex = tabColorHex
)

// Converts persisted Worksheet (plus workbook-level namedRanges) into live OfficeSuite UI WsSheetData
fun Worksheet.toWsSheetData(workbookNamedRanges: Map<String, String> = emptyMap()): WsSheetData {
    val estimatedSize = cells.size.coerceAtLeast(16)
    val rawCells = HashMap<String, String>(estimatedSize)
    val wsStyles = HashMap<String, WsCellStyle>(estimatedSize / 2 + 8)
    val notes = HashMap<String, String>(8)
    val wsValidations = HashMap<String, WsDataValidation>(4)
    val colorCache = HashMap<String, Color?>(32)
    val checks = if (checkboxes.isEmpty()) mutableSetOf() else checkboxes.mapTo(HashSet(checkboxes.size)) { it.uppercase() }

    cells.forEach { (key, cell) ->
        val uk = key.uppercase()
        if (cell.rawValue.isNotEmpty()) rawCells[uk] = cell.rawValue
        if (cell.note.isNotBlank()) notes[uk] = cell.note
        // Restore per-cell Data Validation rules (LIST or NUMBER_RANGE)
        cell.validation?.let { v ->
            when (v.type.uppercase()) {
                "LIST" -> wsValidations[uk] = WsDataValidation(type = "LIST", options = v.allowedValues)
                "NUMBER_RANGE", "NUMBER" -> wsValidations[uk] = WsDataValidation(type = "NUMBER", minVal = v.minVal, maxVal = v.maxVal)
            }
        }
        val st = cell.style
        // Fast path: skip allocating WsCellStyle when the cell has default styling
        if (st == DEFAULT_CELL_STYLE) return@forEach
        val borderMode = when (st.borderStyle) {
            CellBorderStyle.ALL -> WsBorderMode.ALL
            CellBorderStyle.THICK_BOX -> WsBorderMode.THICK_BOX
            CellBorderStyle.BOTTOM_DOUBLE -> WsBorderMode.BOTTOM
            else -> when {
                st.borderTop.isNotBlank() && st.borderBottom.isNotBlank() && st.borderLeft.isNotBlank() && st.borderRight.isNotBlank() -> WsBorderMode.ALL
                st.borderTop.isNotBlank() && st.borderBottom.startsWith("double") -> WsBorderMode.TOP_DOUBLE_BOTTOM
                st.borderTop.isNotBlank() && st.borderBottom.isNotBlank() -> WsBorderMode.TOP_BOTTOM
                st.borderBottom.startsWith("double") -> WsBorderMode.DOUBLE_BOTTOM
                st.borderBottom.isNotBlank() -> WsBorderMode.BOTTOM
                st.borderTop.isNotBlank() -> WsBorderMode.TOP
                st.borderLeft.isNotBlank() -> WsBorderMode.LEFT
                st.borderRight.isNotBlank() -> WsBorderMode.RIGHT
                else -> WsBorderMode.NONE
            }
        }
        val currSym = if (st.numberFormat == NumberFormatType.CURRENCY_INR) "₹" else "$"
        val txtColor = if (st.textColorHex.isEmpty()) null else colorCache.getOrPut(st.textColorHex) { hexToColor(st.textColorHex) }
        val bgColor = if (st.bgColorHex.isEmpty()) null else colorCache.getOrPut(st.bgColorHex) { hexToColor(st.bgColorHex) }
        val converted = WsCellStyle(
            fontFamily = st.fontFamily.ifBlank { "Calibri" },
            fontSize = st.fontSizeSp.toInt().coerceIn(8, 72),
            bold = st.bold,
            italic = st.italic,
            underline = st.underline,
            strikethrough = st.strikethrough,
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
            textRotationDeg = st.textRotationDeg,
            wrapText = st.wrapText,
            textColor = txtColor,
            fillColor = bgColor,
            borderAll = borderMode != WsBorderMode.NONE,
            borderMode = borderMode,
            numberFormat = when (st.numberFormat) {
                NumberFormatType.CURRENCY_USD, NumberFormatType.CURRENCY_INR -> "Currency"
                NumberFormatType.PERCENT -> "Percent"
                NumberFormatType.NUMBER -> "Number"
                NumberFormatType.DATE -> "Date"
                NumberFormatType.SCIENTIFIC -> "Scientific"
                else -> "General"
            },
            currencySymbol = currSym,
            decimals = st.decimals,
            indent = st.indent,
            borderTop = st.borderTop,
            borderRight = st.borderRight,
            borderBottom = st.borderBottom,
            borderLeft = st.borderLeft,
            customFormatCode = st.customFormatCode,
            shrinkToFit = st.shrinkToFit
        )
        if (converted != DEFAULT_WS_CELL_STYLE) {
            wsStyles[uk] = converted
        }
    }

    // Restore conditional formatting rules faithfully
    val wsRules = conditionalRules.mapNotNull { r ->
        val type = when (r.operator.uppercase()) {
            ">" -> WsCondRuleType.HIGHLIGHT_GT
            "<" -> WsCondRuleType.HIGHLIGHT_LT
            "TOP_N", "TOP_3" -> WsCondRuleType.TOP_3
            "DATA_BAR", "DATA_BARS" -> WsCondRuleType.DATA_BARS
            "HEATMAP", "COLOR_SCALE" -> WsCondRuleType.COLOR_SCALE
            else -> return@mapNotNull null
        }
        WsCondRule(type = type, colIndex = r.colIndex, threshold = r.threshold.toDoubleOrNull() ?: 100.0)
    }

    // Restore embedded charts using current cell data for labels and numeric values (bounded against malformed ranges)
    val wsCharts = charts.map { ch ->
        val safeStart = ch.startRow.coerceIn(0, 5_000)
        val safeEnd = ch.endRow.coerceIn(safeStart, 5_000)
        val labels = mutableListOf<String>()
        val values = mutableListOf<Double>()
        for (r in safeStart..safeEnd) {
            val v = cells[wsCellKey(r, ch.valueCol)]?.rawValue?.toDoubleOrNull()
            if (v != null) {
                val lbl = cells[wsCellKey(r, ch.labelCol)]?.rawValue.orEmpty().ifBlank { "Row ${r + 1}" }
                labels.add(lbl)
                values.add(v)
            }
        }
        WsEmbeddedChart(
            id = ch.id,
            type = when (ch.kind) {
                ChartKind.BAR -> WsChartType.BAR
                ChartKind.LINE -> WsChartType.LINE
                ChartKind.PIE -> WsChartType.PIE
            },
            title = ch.title,
            labels = labels,
            values = values,
            sourceCol = ch.valueCol
        )
    }

    // Restore numeric sparklines stored as encoded float points
    val wsSparks = sparklines.mapNotNull { (k, encoded) ->
        val pts = encoded.removePrefix("PTS:").split(",").mapNotNull { it.trim().toFloatOrNull() }
        if (pts.size >= 2) k.uppercase() to pts else null
    }.toMap()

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
        isProtected = isProtected,
        hasFilter = filterCol != null || filterQuery.isNotBlank(),
        filterHeaderRow = filterHeaderRow.coerceAtLeast(0),
        filterColumn = filterCol,
        filterQuery = filterQuery.ifBlank { null },
        filterSelectedValues = if (filterQuery.startsWith("IN:")) filterQuery.removePrefix("IN:").split("|||").filter { it.isNotEmpty() }.toSet() else null,
        advancedFilters = advancedFilters,
        slicerColumn = slicerCols.firstOrNull(),
        comments = notes,
        links = links.mapKeys { it.key.uppercase() },
        checkboxes = checks,
        sparklines = wsSparks,
        condRules = wsRules,
        namedRanges = workbookNamedRanges,
        validations = wsValidations,
        hiddenRows = hiddenRows,
        hiddenCols = hiddenCols,
        groupedRows = groupedRows,
        groupCollapsed = collapsedGroups,
        groupedCols = groupedCols,
        colGroupCollapsed = colGroupCollapsed,
        charts = wsCharts,
        shapes = shapes.map { WsFloatingShape(id = it.id, kind = it.kind, label = it.label, colorHex = it.colorHex) },
        textBoxes = textBoxes,
        formControls = formControls.map { WsFormControl(id = it.id, kind = it.kind, targetCell = it.targetCell, label = it.label, minVal = it.minVal, maxVal = it.maxVal) },
        pictureUris = pictureUris,
        strokes = inkStrokes.map { it.toWsInkStroke() },
        headerText = pageSetup.headerText,
        footerText = pageSetup.footerText,
        frozenRows = frozenRows,
        frozenCols = frozenCols,
        pageSetup = pageSetup.toWsPageSetup(),
        tabColorHex = tabColorHex
    )
}

// Converts persisted InkStroke into live UI WsInkStroke
private fun InkStroke.toWsInkStroke(): WsInkStroke = WsInkStroke(
    color = hexToColor(colorHex) ?: if (isHighlighter) Color(0x66FACC15) else Color(0xFF2563EB),
    widthPx = widthDp,
    isHighlighter = isHighlighter,
    points = points.map { Offset(it.x, it.y) },
    pageIndex = (pageNumber - 1).coerceAtLeast(0)
)

// Converts live UI WsInkStroke into persisted InkStroke preserving alpha for highlighters
private fun WsInkStroke.toInkStroke(): InkStroke {
    val argb = color.toArgb()
    val hex = if (color.alpha < 0.99f) String.format("#%08X", argb) else String.format("#%06X", 0xFFFFFF and argb)
    return InkStroke(
        colorHex = hex,
        widthDp = widthPx,
        isHighlighter = isHighlighter,
        pageNumber = (pageIndex + 1).coerceAtLeast(1),
        points = points.map { InkPoint(it.x, it.y) }
    )
}

// Converts SheetPageSetup into OfficeSuite Page Setup DTO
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
    printTitleRows = printTitleRows,
    printTitleCols = printTitleCols,
    headerText = headerText,
    footerText = footerText,
    fitToOnePage = fitToOnePage,
    printGridlines = printGridlines,
    printHeadings = printHeadings,
    fitScalePct = fitScalePct,
    fitWidthPages = fitWidthPages,
    fitHeightPages = fitHeightPages
)

// Converts OfficeSuite Page Setup DTO back into SheetPageSetup
fun WsPageSetup.toSheetPageSetup(existing: SheetPageSetup = SheetPageSetup()): SheetPageSetup = existing.copy(
    isLandscape = orientation.equals("Landscape", ignoreCase = true),
    paperSize = paperSize.uppercase(),
    marginPreset = marginPreset.uppercase(),
    marginTopPt = (topIn * 72f).coerceIn(10f, 144f),
    marginBottomPt = (bottomIn * 72f).coerceIn(10f, 144f),
    marginLeftPt = (leftIn * 72f).coerceIn(10f, 144f),
    marginRightPt = (rightIn * 72f).coerceIn(10f, 144f),
    printArea = printArea,
    repeatHeaderRow = repeatHeaderRow || printTitleRows.isNotBlank(),
    repeatHeaderCol = repeatHeaderCol || printTitleCols.isNotBlank(),
    printTitleRows = printTitleRows.trim(),
    printTitleCols = printTitleCols.trim(),
    headerText = headerText,
    footerText = footerText,
    fitToOnePage = fitToOnePage,
    printGridlines = printGridlines,
    printHeadings = printHeadings,
    fitScalePct = fitScalePct.coerceIn(10, 400),
    fitWidthPages = fitWidthPages.coerceIn(0, 10),
    fitHeightPages = fitHeightPages.coerceIn(0, 10),
    manualRowBreaks = pageBreaks,
    manualColBreaks = colPageBreaks
)

// Converts live WsSheetData back into persisted Worksheet without discarding rules, charts, validation, protection, or cleared headers
fun WsSheetData.toWorksheet(existing: Worksheet): Worksheet {
    val allKeys = (cells.keys + styles.keys + comments.keys + validations.keys).toSet()
    val mappedCells = mutableMapOf<String, SheetCell>()
    allKeys.forEach { key ->
        val raw = cells[key].orEmpty()
        val st = styles[key] ?: WsCellStyle()
        val note = comments[key].orEmpty()
        val valRule = validations[key]?.let { dv ->
            when (dv.type.uppercase()) {
                "LIST" -> CellValidation(type = "LIST", allowedValues = dv.options)
                "NUMBER" -> CellValidation(type = "NUMBER_RANGE", minVal = dv.minVal, maxVal = dv.maxVal)
                else -> null
            }
        }
        val borderStyle = when (st.borderMode) {
            WsBorderMode.THICK_BOX -> CellBorderStyle.THICK_BOX
            WsBorderMode.DOUBLE_BOTTOM -> CellBorderStyle.BOTTOM_DOUBLE
            WsBorderMode.ALL, WsBorderMode.OUTSIDE -> CellBorderStyle.ALL
            WsBorderMode.TOP, WsBorderMode.LEFT, WsBorderMode.RIGHT, WsBorderMode.BOTTOM,
            WsBorderMode.TOP_BOTTOM, WsBorderMode.TOP_DOUBLE_BOTTOM -> CellBorderStyle.DEFAULT
            WsBorderMode.NONE -> if (st.borderAll) CellBorderStyle.ALL else CellBorderStyle.DEFAULT
        }
        val bTop = st.borderTop.ifBlank {
            when (st.borderMode) {
                WsBorderMode.TOP, WsBorderMode.TOP_BOTTOM, WsBorderMode.TOP_DOUBLE_BOTTOM -> "thin"
                else -> ""
            }
        }
        val bBottom = st.borderBottom.ifBlank {
            when (st.borderMode) {
                WsBorderMode.BOTTOM, WsBorderMode.TOP_BOTTOM -> "thin"
                WsBorderMode.DOUBLE_BOTTOM, WsBorderMode.TOP_DOUBLE_BOTTOM -> "double"
                else -> ""
            }
        }
        val bLeft = st.borderLeft.ifBlank {
            if (st.borderMode == WsBorderMode.LEFT) "thin" else ""
        }
        val bRight = st.borderRight.ifBlank {
            if (st.borderMode == WsBorderMode.RIGHT) "thin" else ""
        }
        val numFmt = when (st.numberFormat) {
            "Currency", "Accounting" -> if (st.currencySymbol == "₹") NumberFormatType.CURRENCY_INR else NumberFormatType.CURRENCY_USD
            "Percent" -> NumberFormatType.PERCENT
            "Number", "Comma" -> NumberFormatType.NUMBER
            "Date", "Short Date", "Long Date" -> NumberFormatType.DATE
            "Scientific" -> NumberFormatType.SCIENTIFIC
            else -> NumberFormatType.GENERAL
        }
        val cellStyle = CellStyle(
            bold = st.bold,
            italic = st.italic,
            underline = st.underline,
            strikethrough = st.strikethrough,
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
            textRotationDeg = st.textRotationDeg,
            wrapText = st.wrapText,
            shrinkToFit = st.shrinkToFit,
            indent = st.indent,
            borderStyle = borderStyle,
            borderTop = bTop,
            borderRight = bRight,
            borderBottom = bBottom,
            borderLeft = bLeft,
            numberFormat = numFmt,
            customFormatCode = st.customFormatCode,
            decimals = st.decimals
        )
        if (raw.isNotEmpty() || cellStyle != CellStyle() || note.isNotEmpty() || valRule != null) {
            mappedCells[key] = SheetCell(
                rawValue = raw,
                style = cellStyle,
                validation = valRule,
                note = note
            )
        }
    }

    // Persist conditional rules cleanly back onto Worksheet
    val mappedRules = condRules.map { r ->
        val op = when (r.type) {
            WsCondRuleType.HIGHLIGHT_GT -> ">"
            WsCondRuleType.HIGHLIGHT_LT -> "<"
            WsCondRuleType.TOP_3 -> "TOP_N"
            WsCondRuleType.DATA_BARS -> "DATA_BAR"
            WsCondRuleType.COLOR_SCALE -> "HEATMAP"
        }
        ConditionalRule(colIndex = r.colIndex, operator = op, threshold = r.threshold.toString())
    }

    // Persist embedded charts back onto Worksheet using detected numeric rows
    val existingChartMap = existing.charts.associateBy { it.id }
    val mappedCharts = charts.map { ch ->
        val prevChart = existingChartMap[ch.id]
        val numericRows = cells.keys.mapNotNull { wsParseCellKey(it) }
            .filter { (_, c) -> c == ch.sourceCol }
            .mapNotNull { (r, c) -> cells[wsCellKey(r, c)]?.toDoubleOrNull()?.let { r } }
            .sorted()
        val inferredStart = prevChart?.startRow ?: numericRows.firstOrNull() ?: 1
        val inferredEnd = numericRows.lastOrNull()?.coerceAtLeast(inferredStart)
            ?: (inferredStart + ch.values.size - 1).coerceAtLeast(inferredStart)
        SheetChart(
            id = ch.id,
            title = ch.title,
            kind = when (ch.type) {
                WsChartType.LINE -> ChartKind.LINE
                WsChartType.PIE -> ChartKind.PIE
                else -> ChartKind.BAR
            },
            labelCol = prevChart?.labelCol ?: (ch.sourceCol - 1).coerceAtLeast(0),
            valueCol = ch.sourceCol,
            startRow = inferredStart,
            endRow = inferredEnd
        )
    }

    // Preserve numeric sparkline point lists
    val mappedSparks = sparklines.mapValues { (_, pts) ->
        "PTS:" + pts.joinToString(",") { it.toString() }
    }

    val (gridRows, gridCols) = effectiveGridBounds()
    return existing.copy(
        id = id,
        name = name,
        rowCount = gridRows,
        colCount = gridCols,
        cells = mappedCells,
        colWidthsDp = colWidthsDp,
        rowHeightsDp = rowHeightsDp,
        showGridlines = showGridlines,
        isProtected = isProtected,
        hiddenRows = hiddenRows,
        hiddenCols = hiddenCols,
        groupedRows = groupedRows,
        collapsedGroups = groupCollapsed,
        groupedCols = groupedCols,
        colGroupCollapsed = colGroupCollapsed,
        sparklines = mappedSparks,
        conditionalRules = mappedRules,
        charts = mappedCharts,
        slicerCols = listOfNotNull(slicerColumn),
        merges = merged.map {
            CellMerge(
                it.startRow,
                it.startCol,
                (it.endRow - it.startRow + 1).coerceAtLeast(1),
                (it.endCol - it.startCol + 1).coerceAtLeast(1)
            )
        },
        filterHeaderRow = filterHeaderRow.coerceAtLeast(0),
        filterCol = if (hasFilter) (filterColumn ?: 0) else null,
        filterQuery = if (filterSelectedValues != null) ("IN:" + filterSelectedValues.joinToString("|||")) else filterQuery.orEmpty(),
        advancedFilters = advancedFilters,
        frozenRows = frozenRows,
        frozenCols = frozenCols,
        pageSetup = pageSetup.toSheetPageSetup(existing.pageSetup).copy(
            headerText = headerText,
            footerText = footerText
        ),
        tabColorHex = tabColorHex,
        checkboxes = checkboxes,
        links = links,
        shapes = shapes.map { WorksheetShape(id = it.id, kind = it.kind, label = it.label, colorHex = it.colorHex) },
        textBoxes = textBoxes,
        formControls = formControls.map { WorksheetFormControl(id = it.id, kind = it.kind, targetCell = it.targetCell, label = it.label, minVal = it.minVal, maxVal = it.maxVal) },
        pictureUris = pictureUris,
        inkStrokes = strokes.map { it.toInkStroke() }
    )
}

// Updates persisted SheetWorkbook and its workbook-level namedRanges from live OfficeSuite tabs
fun SheetWorkbook.updateFromWsSheets(wsSheets: List<WsSheetData>, activeIdx: Int): SheetWorkbook {
    val byId = sheets.associateBy { it.id }
    val updated = wsSheets.mapIndexed { idx, ws ->
        val existing = sheets.getOrNull(idx)?.takeIf { it.id == ws.id }
            ?: byId[ws.id]
            ?: Worksheet(id = ws.id, name = ws.name)
        ws.toWorksheet(existing)
    }
    val safeActive = activeIdx.coerceIn(0, (wsSheets.size - 1).coerceAtLeast(0))
    val activeNamed = wsSheets.getOrNull(safeActive)?.namedRanges ?: namedRanges
    return copy(
        sheets = updated,
        activeSheetIndex = safeActive,
        namedRanges = activeNamed
    )
}

// Updates only the hydrated/target worksheet(s), preserving unhydrated sibling Worksheet instances identically (O(1 sheet) edits)
fun SheetWorkbook.updateSheetsWithHydration(
    wsSheets: List<WsSheetData>,
    activeIdx: Int,
    hydratedIds: Set<String>
): SheetWorkbook {
    val byId = sheets.associateBy { it.id }
    val updated = wsSheets.mapIndexed { idx, ws ->
        val existing = sheets.getOrNull(idx)?.takeIf { it.id == ws.id } ?: byId[ws.id]
        if (idx == activeIdx || ws.id in hydratedIds || existing == null) {
            ws.toWorksheet(existing ?: Worksheet(id = ws.id, name = ws.name))
        } else {
            // Preserve untouched unhydrated sheet data verbatim while reflecting tab-level shell edits (name/color/protection)
            if (existing.name == ws.name && existing.tabColorHex == ws.tabColorHex && existing.isProtected == ws.isProtected) {
                existing
            } else {
                existing.copy(name = ws.name, tabColorHex = ws.tabColorHex, isProtected = ws.isProtected)
            }
        }
    }
    val safeActive = activeIdx.coerceIn(0, (wsSheets.size - 1).coerceAtLeast(0))
    val activeNamed = wsSheets.getOrNull(safeActive)?.namedRanges ?: namedRanges
    return copy(
        sheets = updated,
        activeSheetIndex = safeActive,
        namedRanges = activeNamed
    )
}

// Updates a single worksheet slot without re-converting any sibling worksheets
fun SheetWorkbook.updateSingleSheetFromWs(
    ws: WsSheetData,
    sheetIdx: Int,
    activeIdx: Int = sheetIdx
): SheetWorkbook {
    if (sheets.isEmpty()) return updateFromWsSheets(listOf(ws), 0)
    val safeIdx = sheetIdx.coerceIn(0, sheets.lastIndex)
    val existing = sheets[safeIdx]
    val nextSheet = ws.toWorksheet(existing)
    val updatedList = ArrayList<Worksheet>(sheets.size).apply {
        addAll(sheets)
        set(safeIdx, nextSheet)
    }
    val safeActive = activeIdx.coerceIn(0, updatedList.lastIndex)
    return copy(
        sheets = updatedList,
        activeSheetIndex = safeActive,
        namedRanges = ws.namedRanges
    )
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

// Converts SlideDeck pages into OfficeSuite slide UI models while preserving colors, shapes, tables, images, and transitions
fun SlideDeck.toWsSlides(): List<WsSlideItem> {
    if (slides.isEmpty()) return listOf(WsSlideItem())
    val theme = SlideThemes.byId(themeId)
    val defaultAccentLong = colorHexToLong(theme.accentHex) ?: 0xFFD24726L
    return slides.map { page ->
        val textEls = page.elements.filter { it.kind == SlideElementKind.TEXT }
        val titleEl = textEls.getOrNull(0)
        val subEl = textEls.getOrNull(1)
        val extras = textEls.drop(2).map { it.text }
        val shapes = page.elements.filter { it.kind == SlideElementKind.SHAPE }.map { el ->
            el.text.ifBlank { el.shapeKind.label }
        }
        val picUri = page.elements.firstOrNull { it.kind == SlideElementKind.IMAGE }?.imageUri
        val tableEl = page.elements.firstOrNull { it.kind == SlideElementKind.TABLE }
        val tableTxt = tableEl?.tableRows?.takeIf { it.isNotEmpty() }
            ?.joinToString("\n") { row -> row.joinToString(" | ") }
        val accentEl = page.elements.firstOrNull { it.kind == SlideElementKind.SHAPE && it.fillColorHex.isNotBlank() }
        val bgLong = colorHexToLong(page.backgroundHex) ?: 0xFFFFFFFFL
        val textLong = colorHexToLong(titleEl?.textColorHex)
        val accentLong = colorHexToLong(accentEl?.fillColorHex) ?: defaultAccentLong
        val wsTrans = when (page.transition) {
            SlideTransition.NONE -> WsSlideTransition.NONE
            SlideTransition.SLIDE, SlideTransition.FLIP -> WsSlideTransition.SLIDE
            else -> WsSlideTransition.FADE
        }
        WsSlideItem(
            title = titleEl?.text ?: "Untitled Slide",
            subtitle = subEl?.text ?: "",
            extraNotes = extras,
            shapes = shapes,
            tableSummary = tableTxt,
            pictureUri = picUri,
            accentHex = accentLong,
            bgHex = bgLong,
            textHex = textLong,
            transition = wsTrans,
            speakerNotes = page.speakerNotes,
            isHidden = page.isHidden,
            showSlideNumber = page.showSlideNumber,
            id = page.id
        )
    }
}

// Updates persisted SlideDeck pages while preserving existing element geometry, fonts, colors, images, shapes, and transitions
fun SlideDeck.withUpdatedWsSlides(items: List<WsSlideItem>, activeIdx: Int): SlideDeck {
    val prevById = slides.associateBy { it.id }
    val updated = items.mapIndexed { idx, item ->
        val prev = (if (item.id.isNotBlank()) prevById[item.id] else null) ?: SlidePage(id = item.id.ifBlank { shree.office.model.newUid("sld") })
        val prevTexts = prev.elements.filter { it.kind == SlideElementKind.TEXT }
        val prevTitle = prevTexts.getOrNull(0)
        val prevSub = prevTexts.getOrNull(1)
        val prevExtras = prevTexts.drop(2)
        val textHexStr = item.textHex?.let(::longToRgbHex)
        val accentHexStr = longToRgbHex(item.accentHex)

        val els = mutableListOf<SlideElement>()
        // Preserve original title element layout & typography when updating text/color
        els.add(
            (prevTitle ?: SlideElement(kind = SlideElementKind.TEXT, y = 0.2f, fontSizeSp = 24f, bold = true))
                .copy(text = item.title, textColorHex = textHexStr ?: prevTitle?.textColorHex ?: "#111827")
        )
        if (item.subtitle.isNotBlank() || prevSub != null) {
            els.add(
                (prevSub ?: SlideElement(kind = SlideElementKind.TEXT, y = 0.48f, fontSizeSp = 15f))
                    .copy(text = item.subtitle, textColorHex = textHexStr ?: prevSub?.textColorHex ?: "#475569")
            )
        }
        item.extraNotes.forEachIndexed { eIdx, note ->
            val prevExtra = prevExtras.getOrNull(eIdx)
            els.add(
                (prevExtra ?: SlideElement(kind = SlideElementKind.TEXT, y = (0.68f + eIdx * 0.1f).coerceAtMost(0.92f), fontSizeSp = 13f))
                    .copy(text = note, textColorHex = textHexStr ?: prevExtra?.textColorHex ?: "#334155")
            )
        }

        // Synchronize shapes, picture, and table elements without duplicating, overwriting colors, or erasing charts
        val existingShapes = prev.elements.filter { it.kind == SlideElementKind.SHAPE }
        val prevAccentHex = existingShapes.firstOrNull { it.fillColorHex.isNotBlank() }?.fillColorHex
        val accentChanged = prevAccentHex != null && !prevAccentHex.equals(accentHexStr, ignoreCase = true)
        item.shapes.forEachIndexed { sIdx, label ->
            val matched = existingShapes.getOrNull(sIdx)
            val resolvedFill = when {
                matched == null -> accentHexStr
                accentChanged || matched.fillColorHex.isBlank() -> accentHexStr
                else -> matched.fillColorHex
            }
            els.add(
                (matched ?: SlideElement(
                    kind = SlideElementKind.SHAPE,
                    shapeKind = ShapeKind.ROUNDED_RECT,
                    x = (0.08f + sIdx * 0.22f).coerceAtMost(0.75f),
                    y = 0.68f,
                    width = 0.20f,
                    height = 0.16f
                )).copy(text = label, fillColorHex = resolvedFill)
            )
        }
        item.pictureUri?.let { uri ->
            val prevImg = prev.elements.firstOrNull { it.kind == SlideElementKind.IMAGE }
            els.add(
                (prevImg ?: SlideElement(kind = SlideElementKind.IMAGE, x = 0.62f, y = 0.22f, width = 0.30f, height = 0.45f))
                    .copy(imageUri = uri)
            )
        }
        item.tableSummary?.let { tblTxt ->
            val rows = tblTxt.lines().filter { it.isNotBlank() }.map { line ->
                line.split("|").map { it.trim() }
            }
            val prevTbl = prev.elements.firstOrNull { it.kind == SlideElementKind.TABLE }
            els.add(
                (prevTbl ?: SlideElement(kind = SlideElementKind.TABLE, x = 0.1f, y = 0.56f, width = 0.8f, height = 0.28f))
                    .copy(tableRows = rows)
            )
        }
        els.addAll(prev.elements.filter { it.kind == SlideElementKind.CHART })

        val modelTransition = when (item.transition) {
            WsSlideTransition.NONE -> SlideTransition.NONE
            WsSlideTransition.SLIDE -> SlideTransition.SLIDE
            WsSlideTransition.FADE -> SlideTransition.FADE
        }

        prev.copy(
            elements = els,
            backgroundHex = longToRgbHex(item.bgHex),
            transition = modelTransition,
            speakerNotes = item.speakerNotes,
            isHidden = item.isHidden,
            showSlideNumber = item.showSlideNumber
        )
    }
    return copy(slides = updated, activeSlideIndex = activeIdx.coerceIn(0, (updated.size - 1).coerceAtLeast(0)))
}

// Extracts persisted per-slide ink strokes with 0-based pageIndex for the Slides canvas
fun SlideDeck.extractWsInkStrokes(): List<WsInkStroke> =
    slides.flatMapIndexed { slideIdx, page ->
        page.inkStrokes.map { st -> st.toWsInkStroke().copy(pageIndex = slideIdx) }
    }

// Saves live UI ink strokes back onto each SlidePage so annotations persist across saves and reloads
fun SlideDeck.withUpdatedWsInkStrokes(strokes: List<WsInkStroke>): SlideDeck {
    val grouped = strokes.groupBy { it.pageIndex }
    val updatedSlides = slides.mapIndexed { idx, page ->
        val pageInk = grouped[idx].orEmpty().map { it.toInkStroke().copy(pageNumber = idx + 1) }
        page.copy(inkStrokes = pageInk)
    }
    return copy(slides = updatedSlides)
}


