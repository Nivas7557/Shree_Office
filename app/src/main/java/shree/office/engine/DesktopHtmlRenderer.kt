package shree.office.engine

import shree.office.model.CellBorderStyle
import shree.office.model.CellStyle
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.NumberFormatType
import shree.office.model.SheetWorkbook
import shree.office.model.VerticalAlign
import shree.office.model.Worksheet
import java.io.File
import kotlin.math.roundToInt

enum class DesktopGridlinesMode(val label: String) {
    SOFT("Soft"),
    HARD("Hard"),
    NONE("None");

    fun next(): DesktopGridlinesMode = when (this) {
        SOFT -> HARD
        HARD -> NONE
        NONE -> SOFT
    }
}

data class DesktopHtmlPage(
    val name: String,
    val html: String
)

// Desktop Canvas HTML Facade:
// - Word documents delegate cleanly to the dedicated from-scratch WordDesktopEngine.
// - Excel workbooks render with sticky frozen panes, headings, page breaks & interactive selection bridge.
object DesktopHtmlRenderer {

    fun renderDocxFile(
        file: File,
        darkPaper: Boolean,
        singlePage: Boolean
    ): DesktopHtmlPage = WordDesktopEngine.renderDocx(file, darkPaper, singlePage)

    fun renderDocModel(
        doc: DocDocument,
        darkPaper: Boolean,
        singlePage: Boolean
    ): DesktopHtmlPage = WordDesktopEngine.renderModel(doc, darkPaper, singlePage)

    private fun esc(s: String): String = buildString(s.length) {
        for (ch in s) when (ch) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#39;")
            else -> append(ch)
        }
    }

    private fun safeHex(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val c = raw.removePrefix("#").trim()
        if (c.equals("auto", true) || c.equals("transparent", true)) return null
        return if (c.length == 6 && c.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) "#$c" else null
    }

    private fun isLightHex(hex: String): Boolean {
        val clean = hex.removePrefix("#")
        if (clean.length != 6) return false
        val r = clean.substring(0, 2).toIntOrNull(16) ?: return false
        val g = clean.substring(2, 4).toIntOrNull(16) ?: return false
        val b = clean.substring(4, 6).toIntOrNull(16) ?: return false
        val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        return lum > 0.56
    }

    // ========================================================================
    // EXCEL DESKTOP WORKBOOK CANVAS RENDERER
    // ========================================================================

    fun renderWorkbookPages(
        workbook: SheetWorkbook,
        darkPaper: Boolean,
        gridlines: DesktopGridlinesMode,
        showHeadings: Boolean = true,
        pageBreakView: Boolean = false,
        activeRow: Int = 0,
        activeCol: Int = 0
    ): List<DesktopHtmlPage> {
        return workbook.sheets.mapIndexed { idx, ws ->
            val evaluated = FormulaEngine.evaluateWorksheetFull(workbook, idx).values
            DesktopHtmlPage(
                name = ws.name.ifBlank { "Sheet ${idx + 1}" },
                html = renderWorksheetHtml(ws, evaluated, darkPaper, gridlines, showHeadings, pageBreakView, activeRow, activeCol)
            )
        }
    }

    private fun excelBorderCss(spec: String, darkPaper: Boolean, hasFill: Boolean): String? {
        if (spec.isBlank()) return null
        val parts = spec.trim().split(Regex("\\s+"))
        val styleName = parts.firstOrNull().orEmpty().lowercase()
        if (styleName.isEmpty() || styleName == "none") return null
        val rawColor = safeHex(parts.getOrNull(1))
        val col = when {
            rawColor == null -> if (darkPaper) "#64748B" else "#334155"
            !hasFill && darkPaper && (rawColor.equals("#000000", true) || rawColor.equals("#111111", true)) -> "#94A3B8"
            else -> rawColor
        }
        return when (styleName) {
            "hair" -> "0.5px solid $col"
            "thin" -> "1px solid $col"
            "medium" -> "2px solid $col"
            "thick" -> "3px solid $col"
            "double" -> "3px double $col"
            "dashed" -> "1px dashed $col"
            "mediumdashed" -> "2px dashed $col"
            "dotted" -> "1px dotted $col"
            "dashdot", "dashdotdot" -> "1px dashed $col"
            "mediumdashdot", "mediumdashdotdot", "slantdashdot" -> "2px dashed $col"
            else -> "1px solid $col"
        }
    }

    private fun renderWorksheetHtml(
        ws: Worksheet,
        evaluated: Map<String, EvalValue>,
        darkPaper: Boolean,
        gridlines: DesktopGridlinesMode,
        showHeadings: Boolean,
        pageBreakView: Boolean,
        activeRow: Int,
        activeCol: Int
    ): String {
        val bg = if (darkPaper) "#0F172A" else "#FFFFFF"
        val ink = if (darkPaper) "#E2E8F0" else "#0F172A"
        val hdrBg = if (darkPaper) "#1E293B" else "#F1F5F9"
        val hdrInk = if (darkPaper) "#CBD5E1" else "#334155"
        val gridBorder = when (gridlines) {
            DesktopGridlinesMode.NONE -> "1px solid transparent"
            DesktopGridlinesMode.SOFT -> "1px solid ${if (darkPaper) "#2A3446" else "#DCE3EC"}"
            DesktopGridlinesMode.HARD -> "1px solid ${if (darkPaper) "#475569" else "#64748B"}"
        }

        // Populated bounds dynamically sized so blank/small sheets fill the full phone & tablet viewport
        var maxR = 45
        var maxC = 14
        ws.cells.keys.forEach { k ->
            SpreadsheetUtils.parseCellKey(k)?.let { (r, c) ->
                if (r > maxR) maxR = r
                if (c > maxC) maxC = c
            }
        }
        val rowCount = (maxR + 5).coerceAtMost(ws.rowCount.coerceAtLeast(1))
        val colCount = (maxC + 4).coerceAtMost(ws.colCount.coerceAtLeast(1))

        val mergeByStart = ws.merges.associateBy { it.startRow to it.startCol }
        val covered = HashSet<Pair<Int, Int>>()
        ws.merges.forEach { m ->
            for (r in m.startRow until (m.startRow + m.rowSpan)) {
                for (c in m.startCol until (m.startCol + m.colSpan)) {
                    if (r != m.startRow || c != m.startCol) covered.add(r to c)
                }
            }
        }

        // Precompute sticky left/top offsets for frozen panes
        val hdrRowH = if (showHeadings) 24 else 0
        val hdrColW = if (showHeadings) 40 else 0
        val colLeftPx = HashMap<Int, Int>()
        var accX = hdrColW
        for (c in 0 until colCount) {
            if (c in ws.hiddenCols) continue
            colLeftPx[c] = accX
            accX += ((ws.colWidthsDp[c] ?: 92f) * 1.15f).roundToInt().coerceIn(48, 360)
        }
        val rowTopPx = HashMap<Int, Int>()
        var accY = hdrRowH
        for (r in 0 until rowCount) {
            if (r in ws.hiddenRows) continue
            rowTopPx[r] = accY
            accY += ((ws.rowHeightsDp[r] ?: 28f) * 1.1f).roundToInt().coerceIn(22, 180)
        }

        // Auto page break boundaries when pageBreakView is on
        val autoRowBreaks = if (pageBreakView) {
            val set = HashSet<Int>(ws.pageSetup.manualRowBreaks)
            var hSum = 0f
            val limit = if (ws.pageSetup.isLandscape) 480f else 720f
            for (r in 0 until rowCount) {
                hSum += (ws.rowHeightsDp[r] ?: 28f)
                if (hSum > limit) {
                    set.add((r - 1).coerceAtLeast(0))
                    hSum = ws.rowHeightsDp[r] ?: 28f
                }
            }
            set
        } else ws.pageSetup.manualRowBreaks

        val autoColBreaks = if (pageBreakView) {
            val set = HashSet<Int>(ws.pageSetup.manualColBreaks)
            var wSum = 0f
            val limit = if (ws.pageSetup.isLandscape) 720f else 480f
            for (c in 0 until colCount) {
                wSum += (ws.colWidthsDp[c] ?: 92f)
                if (wSum > limit) {
                    set.add((c - 1).coerceAtLeast(0))
                    wSum = ws.colWidthsDp[c] ?: 92f
                }
            }
            set
        } else ws.pageSetup.manualColBreaks

        val sb = StringBuilder()
        sb.append("<table class=\"xl\">")
        if (showHeadings) {
            sb.append("<thead><tr><th class=\"corner\"></th>")
            for (c in 0 until colCount) {
                if (c in ws.hiddenCols) continue
                val wPx = ((ws.colWidthsDp[c] ?: 92f) * 1.15f).roundToInt().coerceIn(48, 360)
                val freezeColCss = if (c < ws.frozenCols) "left:${colLeftPx[c] ?: 0}px;z-index:5;" else ""
                val selCls = if (c == activeCol) " hdr-active" else ""
                sb.append("<th class=\"col-hdr$selCls\" data-col=\"$c\" style=\"width:${wPx}px;min-width:${wPx}px;$freezeColCss\">${SpreadsheetUtils.colIndexToName(c)}</th>")
            }
            sb.append("</tr></thead>")
        }
        sb.append("<tbody>")

        for (r in 0 until rowCount) {
            if (r in ws.hiddenRows) continue
            val hPx = ((ws.rowHeightsDp[r] ?: 28f) * 1.1f).roundToInt().coerceIn(22, 240)
            val rowHasWrap = (0 until colCount).any { c ->
                ws.cells[SpreadsheetUtils.toCellKey(r, c)]?.style?.wrapText == true
            }
            val isFrozenRow = r < ws.frozenRows
            sb.append("<tr style=\"height:${if (rowHasWrap) "auto" else "${hPx}px"};\">")
            if (showHeadings) {
                val freezeRowHdrCss = if (isFrozenRow) "position:sticky;top:${rowTopPx[r] ?: 0}px;left:0;z-index:4;" else ""
                val selCls = if (r == activeRow) " hdr-active" else ""
                val hdrH = if (rowHasWrap) "min-height:${hPx}px;" else "height:${hPx}px;"
                sb.append("<th class=\"row-hdr$selCls\" data-row=\"$r\" style=\"$hdrH$freezeRowHdrCss\">${r + 1}</th>")
            }
            for (c in 0 until colCount) {
                if (c in ws.hiddenCols) continue
                if ((r to c) in covered) continue
                val key = SpreadsheetUtils.toCellKey(r, c)
                val cell = ws.cells[key]
                val style = cell?.style
                val merge = mergeByStart[r to c]
                val ev = evaluated[key]
                val text = if (ev != null && cell != null) {
                    SpreadsheetUtils.formatValue(ev, style ?: CellStyle())
                } else cell?.rawValue.orEmpty()
                val condVisual = if (ev != null && ev !is EvalValue.Empty && ws.conditionalRules.isNotEmpty()) {
                    FormulaEngine.evaluateConditionalVisual(ws, r, c, ev, evaluated)
                } else null

                val isFrozenCol = c < ws.frozenCols
                val wPx = ((ws.colWidthsDp[c] ?: 92f) * 1.15f).roundToInt().coerceIn(48, 360)

                val fillHex = safeHex(condVisual?.fillHex ?: style?.bgColorHex)
                val css = buildString {
                    if (!showHeadings && r == 0) append("min-width:${wPx}px;")
                    if (isFrozenRow || isFrozenCol) {
                        append("position:sticky;")
                        if (isFrozenRow) append("top:${rowTopPx[r] ?: 0}px;")
                        if (isFrozenCol) append("left:${colLeftPx[c] ?: 0}px;")
                        append("z-index:${if (isFrozenRow && isFrozenCol) 4 else 2};")
                        if (fillHex == null) append("background-color:$bg;")
                    }

                    fillHex?.let { fill -> append("background-color:$fill;") }
                    val barRatio = condVisual?.dataBarRatio
                    if (barRatio != null && barRatio > 0f) {
                        val barHex = safeHex(condVisual.dataBarHex) ?: "#107C41"
                        val pct = (barRatio * 100f).roundToInt().coerceIn(1, 100)
                        append("background-image:linear-gradient(90deg, ${barHex}55 $pct%, transparent $pct%);")
                    }

                    val rawCol = safeHex(condVisual?.textHex ?: style?.textColorHex)
                    val resolvedCol = when {
                        rawCol != null -> {
                            if (fillHex == null && darkPaper && (rawCol.equals("#000000", true) || rawCol.equals("#111111", true))) "#F1F5F9"
                            else rawCol
                        }
                        fillHex != null -> if (isLightHex(fillHex)) "#0F172A" else "#F8FAFC"
                        else -> null
                    }
                    resolvedCol?.let { append("color:$it;") }

                    val st = style ?: CellStyle()
                    if (st.bold) append("font-weight:700;")
                    if (st.italic) append("font-style:italic;")
                    val decs = buildList {
                        if (st.underline) add("underline")
                        if (st.strikethrough) add("line-through")
                    }
                    if (decs.isNotEmpty()) append("text-decoration:${decs.joinToString(" ")};")
                    if (st.fontFamily.isNotBlank()) append("font-family:'${esc(st.fontFamily)}','Calibri','Roboto',sans-serif;")
                    if (st.fontSizeSp > 0f) {
                        val effPt = if (st.shrinkToFit && !st.wrapText && text.length > 12) (st.fontSizeSp * 0.85f).coerceAtLeast(7.5f) else st.fontSizeSp
                        val ptRounded = ((effPt * 10f).roundToInt() / 10f)
                        append("font-size:${ptRounded}pt;")
                    }

                    val isNumericFmt = st.numberFormat in listOf(
                        NumberFormatType.NUMBER, NumberFormatType.CURRENCY_INR,
                        NumberFormatType.CURRENCY_USD, NumberFormatType.PERCENT,
                        NumberFormatType.DATE, NumberFormatType.SCIENTIFIC
                    )
                    val autoAlign = when {
                        st.align != HorizontalAlign.LEFT -> st.align
                        ev is EvalValue.Bool || ev is EvalValue.Err -> HorizontalAlign.CENTER
                        ev is EvalValue.Num || isNumericFmt -> HorizontalAlign.RIGHT
                        else -> HorizontalAlign.LEFT
                    }
                    val ta = when (autoAlign) {
                        HorizontalAlign.CENTER -> "center"
                        HorizontalAlign.RIGHT -> "right"
                        HorizontalAlign.JUSTIFY -> "justify"
                        else -> "left"
                    }
                    append("text-align:$ta;")
                    val va = when (st.vAlign) {
                        VerticalAlign.TOP -> "top"
                        VerticalAlign.MIDDLE -> "middle"
                        VerticalAlign.BOTTOM -> "bottom"
                    }
                    append("vertical-align:$va;")
                    if (st.indent > 0) append("padding-left:${6 + st.indent * 10}px;")

                    if (st.wrapText) {
                        append("white-space:pre-wrap;word-break:break-word;overflow:visible;")
                    } else if (autoAlign == HorizontalAlign.LEFT && text.isNotEmpty() && merge == null && c + 1 < colCount) {
                        val nextKey = SpreadsheetUtils.toCellKey(r, c + 1)
                        val nextCell = ws.cells[nextKey]
                        val nextOccupied = (r to (c + 1)) in covered || !nextCell?.rawValue.isNullOrBlank() || !nextCell?.style?.bgColorHex.isNullOrBlank()
                        if (!nextOccupied) append("overflow:visible;text-overflow:clip;")
                    }

                    when (st.borderStyle) {
                        CellBorderStyle.ALL -> append("border:1px solid ${if (darkPaper) "#64748B" else "#334155"};")
                        CellBorderStyle.THICK_BOX -> append("border:2px solid ${if (darkPaper) "#94A3B8" else "#0F172A"};")
                        CellBorderStyle.BOTTOM_DOUBLE -> append("border-bottom:3px double #107C41;")
                        CellBorderStyle.NONE -> append("border:1px solid transparent;")
                        else -> Unit
                    }
                    excelBorderCss(st.borderTop, darkPaper, fillHex != null)?.let { append("border-top:$it;") }
                    excelBorderCss(st.borderRight, darkPaper, fillHex != null)?.let { append("border-right:$it;") }
                    excelBorderCss(st.borderBottom, darkPaper, fillHex != null)?.let { append("border-bottom:$it;") }
                    excelBorderCss(st.borderLeft, darkPaper, fillHex != null)?.let { append("border-left:$it;") }

                    if (ws.frozenRows > 0 && r == ws.frozenRows - 1) append("border-bottom:2px solid #107C41;")
                    if (ws.frozenCols > 0 && c == ws.frozenCols - 1) append("border-right:2px solid #107C41;")
                    if (r in autoRowBreaks) append("border-bottom:2px dashed #2563EB;")
                    if (c in autoColBreaks) append("border-right:2px dashed #2563EB;")
                }
                val rs = if (merge != null && merge.rowSpan > 1) " rowspan=\"${merge.rowSpan}\"" else ""
                val cs = if (merge != null && merge.colSpan > 1) " colspan=\"${merge.colSpan}\"" else ""
                val activeCls = if (r == activeRow && c == activeCol) " class=\"active-cell\"" else ""
                val innerHtml = if ((style?.textRotationDeg ?: 0f) != 0f) {
                    val rotDeg = -(style!!.textRotationDeg.roundToInt())
                    "<span style=\"display:inline-block;transform:rotate(${rotDeg}deg);transform-origin:center;\">${esc(text)}</span>"
                } else esc(text)
                sb.append("<td$activeCls$rs$cs data-r=\"$r\" data-c=\"$c\" style=\"$css\">$innerHtml</td>")
            }
            sb.append("</tr>")
        }
        sb.append("</tbody></table>")

        return """
            <!DOCTYPE html><html><head><meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=4.0,user-scalable=yes"/>
            <style>
              @font-face{font-family:'Calibri';src:url('https://shree.local/font/carlito.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Carlito';src:url('https://shree.local/font/carlito.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Cambria';src:url('https://shree.local/font/caladea.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Caladea';src:url('https://shree.local/font/caladea.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Arial';src:url('https://shree.local/font/arimo.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Arimo';src:url('https://shree.local/font/arimo.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Times New Roman';src:url('https://shree.local/font/tinos.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Tinos';src:url('https://shree.local/font/tinos.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Open Sans';src:url('https://shree.local/font/open_sans.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Roboto';src:url('https://shree.local/font/roboto.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Lato';src:url('https://shree.local/font/lato.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Jakarta';src:url('https://shree.local/font/plus_jakarta_sans.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Merriweather';src:url('https://shree.local/font/merriweather.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Consolas';src:url('https://shree.local/font/jetbrains_mono.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'JetBrains Mono';src:url('https://shree.local/font/jetbrains_mono.ttf') format('truetype');font-weight:400;font-style:normal;}
              *{box-sizing:border-box;-webkit-text-size-adjust:none;text-size-adjust:none;}
              html,body{margin:0;padding:0;min-height:100%;background:$bg;color:$ink;font-family:'Calibri','Roboto',sans-serif;}
              .xl-container{display:inline-block;min-width:100%;min-height:100vh;background:$bg;padding:0 12px 72px 0;}
              table.xl{border-collapse:collapse;font-size:11pt;background:$bg;color:$ink;table-layout:fixed;}
              table.xl th,table.xl td{border:$gridBorder;padding:2.5px 6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;cursor:pointer;}
              th.corner{background:$hdrBg;border:$gridBorder;width:40px;min-width:40px;height:24px;position:sticky;top:0;left:0;z-index:6;}
              th.col-hdr{background:$hdrBg;color:$hdrInk;border:$gridBorder;font-size:9.5pt;font-weight:600;text-align:center;height:24px;position:sticky;top:0;z-index:3;user-select:none;}
              th.row-hdr{background:$hdrBg;color:$hdrInk;border:$gridBorder;font-size:9pt;font-weight:600;text-align:center;width:40px;min-width:40px;position:sticky;left:0;z-index:2;user-select:none;}
              th.hdr-active{background:${if (darkPaper) "#14532D" else "#DCFCE7"};color:#107C41;font-weight:700;}
              td.active-cell{outline:2px solid #107C41;outline-offset:-2px;z-index:3;position:relative;}
            </style></head><body><div class="xl-container">$sb</div>
            <script>
              (function(){
                var curPct = 100;
                function applyZoom(){
                  var z = (curPct / 100.0).toFixed(4);
                  document.body.style.zoom = z;
                }
                window.__setDeskZoom = function(p){ curPct = Math.max(50, Math.min(260, p || 100)); applyZoom(); };
                window.__setActiveCell = function(r, c){
                  var prev = document.querySelectorAll('td.active-cell');
                  for (var i = 0; i < prev.length; i++) prev[i].classList.remove('active-cell');
                  var target = document.querySelector('td[data-r="' + r + '"][data-c="' + c + '"]');
                  if (target) target.classList.add('active-cell');
                  var hdrs = document.querySelectorAll('th.hdr-active');
                  for (var i = 0; i < hdrs.length; i++) hdrs[i].classList.remove('hdr-active');
                  var ch = document.querySelector('th.col-hdr[data-col="' + c + '"]');
                  if (ch) ch.classList.add('hdr-active');
                  var rh = document.querySelector('th.row-hdr[data-row="' + r + '"]');
                  if (rh) rh.classList.add('hdr-active');
                };
                document.addEventListener('click', function(ev){
                  var td = ev.target && ev.target.closest ? ev.target.closest('td[data-r]') : null;
                  if (td){
                    var r = parseInt(td.getAttribute('data-r'), 10);
                    var c = parseInt(td.getAttribute('data-c'), 10);
                    window.__setActiveCell(r, c);
                    try { if (window.ShreeDeskBridge && window.ShreeDeskBridge.onSelectCell) window.ShreeDeskBridge.onSelectCell(r, c); } catch(e){}
                    return;
                  }
                  var ch = ev.target && ev.target.closest ? ev.target.closest('th.col-hdr[data-col]') : null;
                  if (ch){
                    var col = parseInt(ch.getAttribute('data-col'), 10);
                    try { if (window.ShreeDeskBridge && window.ShreeDeskBridge.onSelectCol) window.ShreeDeskBridge.onSelectCol(col); } catch(e){}
                    return;
                  }
                  var rh = ev.target && ev.target.closest ? ev.target.closest('th.row-hdr[data-row]') : null;
                  if (rh){
                    var row = parseInt(rh.getAttribute('data-row'), 10);
                    try { if (window.ShreeDeskBridge && window.ShreeDeskBridge.onSelectRow) window.ShreeDeskBridge.onSelectRow(row); } catch(e){}
                  }
                });
                window.addEventListener('resize', applyZoom);
                applyZoom();
              })();
            </script></body></html>
        """.trimIndent()
    }
}
