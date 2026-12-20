package shree.office.engine

import android.util.Base64
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import shree.office.model.CellStyle
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.SheetWorkbook
import shree.office.model.VerticalAlign
import shree.office.model.Worksheet
import java.io.File
import java.io.StringReader
import java.util.zip.ZipFile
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

// Pure-Kotlin zero-dependency HTML/CSS desktop document & spreadsheet renderer.
// Renders untouched .docx directly from OOXML ZIP (including tables, images, margins, tabs, runs)
// and renders multi-sheet Excel workbooks & native Docs inside Android WebView with zero .so bloat.
object DesktopHtmlRenderer {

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

    private fun attr(p: XmlPullParser, local: String): String? {
        for (i in 0 until p.attributeCount) {
            val n = p.getAttributeName(i)
            if (n == local || n.endsWith(":$local")) return p.getAttributeValue(i)
        }
        return null
    }

    private fun newParser(xml: String): XmlPullParser {
        val f = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        return f.newPullParser().apply { setInput(StringReader(xml)) }
    }

    private fun localName(tag: String?): String = tag?.substringAfter(':') ?: ""

    private fun zipText(zip: ZipFile, path: String): String? {
        val entry = zip.getEntry(path) ?: return null
        return zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun parseBoolVal(raw: String?): Boolean {
        if (raw == null) return true
        return raw != "0" && !raw.equals("false", true) && !raw.equals("none", true) && !raw.equals("off", true)
    }

    private fun safeHex(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val c = raw.removePrefix("#").trim()
        if (c.equals("auto", true) || c.equals("transparent", true)) return null
        return if (c.length == 6 && c.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) "#$c" else null
    }

    private fun highlightToHex(name: String?): String? = when (name?.lowercase()) {
        "yellow" -> "#FEF08A"
        "green" -> "#BBF7D0"
        "cyan" -> "#A5F3FC"
        "magenta" -> "#F5D0FE"
        "blue" -> "#BFDBFE"
        "red" -> "#FECACA"
        "darkblue" -> "#1E3A8A"
        "darkcyan" -> "#155E75"
        "darkgreen" -> "#166534"
        "darkmagenta" -> "#86198F"
        "darkred" -> "#991B1B"
        "darkyellow" -> "#A16207"
        "darkgray" -> "#64748B"
        "lightgray" -> "#E2E8F0"
        "black" -> "#0F172A"
        else -> null
    }

    private fun mimeForImage(path: String): String = when (path.substringAfterLast('.').lowercase()) {
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "bmp" -> "image/bmp"
        else -> "image/jpeg"
    }

    // Renders an untouched .docx archive directly into desktop-grade paginated HTML/CSS
    fun renderDocxFile(
        file: File,
        darkPaper: Boolean,
        singlePage: Boolean
    ): DesktopHtmlPage {
        ZipFile(file).use { zip ->
            val rels = HashMap<String, String>()
            zipText(zip, "word/_rels/document.xml.rels")?.let { xml ->
                val p = newParser(xml)
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    if (p.eventType == XmlPullParser.START_TAG && localName(p.name) == "Relationship") {
                        val id = attr(p, "Id")
                        val target = attr(p, "Target")
                        if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                            rels[id] = target.removePrefix("/")
                        }
                    }
                    p.next()
                }
            }

            // Parse base styles from word/styles.xml for accurate fonts/sizes/spacing
            data class RunStyle(
                var fontFamily: String? = null,
                var fontSizePt: Float? = null,
                var bold: Boolean? = null,
                var italic: Boolean? = null,
                var underline: Boolean? = null,
                var strike: Boolean? = null,
                var color: String? = null,
                var highlight: String? = null,
                var bg: String? = null,
                var vertAlign: String? = null
            ) {
                fun toCss(dark: Boolean): String = buildString {
                    fontFamily?.let { append("font-family:'${esc(it)}',system-ui,sans-serif;") }
                    fontSizePt?.let { append("font-size:${"%.1f".format(it)}pt;") }
                    if (bold == true) append("font-weight:700;") else if (bold == false) append("font-weight:400;")
                    if (italic == true) append("font-style:italic;") else if (italic == false) append("font-style:normal;")
                    val deco = mutableListOf<String>()
                    if (underline == true) deco.add("underline")
                    if (strike == true) deco.add("line-through")
                    if (deco.isNotEmpty()) append("text-decoration:${deco.joinToString(" ")};")
                    color?.let { c ->
                        val adapted = if (dark && (c.equals("#000000", true) || c.equals("#111111", true))) "#F1F5F9" else c
                        append("color:$adapted;")
                    }
                    val fill = highlight ?: bg
                    fill?.let { append("background-color:$it;") }
                    when (vertAlign) {
                        "superscript" -> append("vertical-align:super;font-size:0.75em;")
                        "subscript" -> append("vertical-align:sub;font-size:0.75em;")
                    }
                }
            }

            val styleFonts = HashMap<String, String>()
            val styleSizes = HashMap<String, Float>()
            val styleBold = HashMap<String, Boolean>()
            zipText(zip, "word/styles.xml")?.let { xml ->
                val p = newParser(xml)
                var curStyleId: String? = null
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    when (p.eventType) {
                        XmlPullParser.START_TAG -> when (localName(p.name)) {
                            "style" -> curStyleId = attr(p, "styleId")
                            "rFonts" -> if (curStyleId != null) {
                                attr(p, "ascii")?.let { styleFonts[curStyleId!!] = it }
                            }
                            "sz" -> if (curStyleId != null) {
                                attr(p, "val")?.toFloatOrNull()?.let { styleSizes[curStyleId!!] = it / 2f }
                            }
                            "b" -> if (curStyleId != null) {
                                styleBold[curStyleId!!] = parseBoolVal(attr(p, "val"))
                            }
                        }
                        XmlPullParser.END_TAG -> if (localName(p.name) == "style") curStyleId = null
                    }
                    p.next()
                }
            }

            val docXml = zipText(zip, "word/document.xml") ?: return renderSimpleMessage("Empty Word document", darkPaper)

            var pageWpt = 595f
            var pageHpt = 842f
            var mTopPt = 54f
            var mBottomPt = 54f
            var mLeftPt = 64f
            var mRightPt = 64f

            val bodyHtml = StringBuilder()
            val p = newParser(docXml)

            fun readParagraphHtml(inTable: Boolean): String {
                var align = "left"
                var leftPt = 0f
                var rightPt = 0f
                var firstLinePt = 0f
                var spaceBeforePt = 0f
                var spaceAfterPt = if (inTable) 2f else 5f
                var lineMult = 1.25f
                var pShd: String? = null
                var isList = false
                var pStyleId: String? = null
                var hasPageBreak = false
                val runs = StringBuilder()
                val baseRunStyle = RunStyle()
                var curRun: RunStyle? = null
                var curRunText = StringBuilder()
                var inRPr = false
                var inPPr = false

                fun flushRun() {
                    val rs = curRun ?: return
                    val txt = curRunText.toString()
                    if (txt.isNotEmpty()) {
                        val css = rs.toCss(darkPaper)
                        val rendered = esc(txt).replace("\t", "<span class=\"tab\"></span>")
                        if (css.isNotEmpty()) runs.append("<span style=\"$css\">$rendered</span>")
                        else runs.append(rendered)
                    }
                    curRunText = StringBuilder()
                    curRun = null
                }

                var depth = 1
                while (p.next() != XmlPullParser.END_DOCUMENT && depth > 0) {
                    val t = p.eventType
                    val tag = localName(p.name)
                    if (t == XmlPullParser.START_TAG) {
                        depth++
                        when (tag) {
                            "pPr" -> inPPr = true
                            "pStyle" -> if (inPPr) {
                                pStyleId = attr(p, "val")
                                pStyleId?.let { id ->
                                    styleFonts[id]?.let { if (baseRunStyle.fontFamily == null) baseRunStyle.fontFamily = it }
                                    styleSizes[id]?.let { if (baseRunStyle.fontSizePt == null) baseRunStyle.fontSizePt = it }
                                    styleBold[id]?.let { if (baseRunStyle.bold == null) baseRunStyle.bold = it }
                                }
                            }
                            "jc" -> if (inPPr) align = when (attr(p, "val")?.lowercase()) {
                                "center" -> "center"
                                "right", "end" -> "right"
                                "both", "distribute" -> "justify"
                                else -> "left"
                            }
                            "ind" -> if (inPPr) {
                                attr(p, "left")?.toFloatOrNull()?.let { leftPt = it / 20f }
                                attr(p, "start")?.toFloatOrNull()?.let { leftPt = it / 20f }
                                attr(p, "right")?.toFloatOrNull()?.let { rightPt = it / 20f }
                                attr(p, "end")?.toFloatOrNull()?.let { rightPt = it / 20f }
                                attr(p, "firstLine")?.toFloatOrNull()?.let { firstLinePt = it / 20f }
                                attr(p, "hanging")?.toFloatOrNull()?.let { firstLinePt = -it / 20f }
                            }
                            "spacing" -> if (inPPr) {
                                attr(p, "before")?.toFloatOrNull()?.let { spaceBeforePt = it / 20f }
                                attr(p, "after")?.toFloatOrNull()?.let { spaceAfterPt = it / 20f }
                                val lineVal = attr(p, "line")?.toFloatOrNull()
                                val rule = attr(p, "lineRule")
                                if (lineVal != null && (rule == null || rule == "auto")) {
                                    lineMult = (lineVal / 240f).coerceIn(1.0f, 2.5f)
                                }
                            }
                            "numPr" -> if (inPPr) isList = true
                            "shd" -> {
                                val fill = safeHex(attr(p, "fill"))
                                if (inRPr && curRun != null) curRun?.bg = fill
                                else if (inPPr && !inRPr) pShd = fill
                            }
                            "r" -> {
                                flushRun()
                                curRun = baseRunStyle.copy()
                            }
                            "rPr" -> inRPr = true
                            "rFonts" -> if (inRPr && curRun != null) {
                                (attr(p, "ascii") ?: attr(p, "hAnsi"))?.let { curRun?.fontFamily = it }
                            }
                            "sz" -> if (inRPr && curRun != null) {
                                attr(p, "val")?.toFloatOrNull()?.let { curRun?.fontSizePt = it / 2f }
                            }
                            "b" -> if (inRPr && curRun != null) curRun?.bold = parseBoolVal(attr(p, "val"))
                            "i" -> if (inRPr && curRun != null) curRun?.italic = parseBoolVal(attr(p, "val"))
                            "u" -> if (inRPr && curRun != null) curRun?.underline = parseBoolVal(attr(p, "val"))
                            "strike" -> if (inRPr && curRun != null) curRun?.strike = parseBoolVal(attr(p, "val"))
                            "color" -> if (inRPr && curRun != null) curRun?.color = safeHex(attr(p, "val"))
                            "highlight" -> if (inRPr && curRun != null) curRun?.highlight = highlightToHex(attr(p, "val"))
                            "vertAlign" -> if (inRPr && curRun != null) curRun?.vertAlign = attr(p, "val")
                            "tab" -> curRunText.append("\t")
                            "br" -> {
                                if (attr(p, "type") == "page") hasPageBreak = true
                                else {
                                    flushRun()
                                    runs.append("<br/>")
                                }
                            }
                            "lastRenderedPageBreak" -> hasPageBreak = true
                            "blip" -> {
                                val rid = attr(p, "embed") ?: attr(p, "link")
                                val target = rid?.let { rels[it] }
                                if (target != null) {
                                    val imgPath = if (target.startsWith("word/")) target else "word/$target"
                                    zip.getEntry(imgPath)?.let { entry ->
                                        val bytes = zip.getInputStream(entry).use { it.readBytes() }
                                        if (bytes.size <= 3_500_000) {
                                            flushRun()
                                            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                                            runs.append("<img src=\"data:${mimeForImage(imgPath)};base64,$b64\" style=\"max-width:100%;height:auto;border-radius:2px;\"/>")
                                        }
                                    }
                                }
                            }
                        }
                    } else if (t == XmlPullParser.TEXT) {
                        if (curRun != null) curRunText.append(p.text ?: "")
                    } else if (t == XmlPullParser.END_TAG) {
                        when (tag) {
                            "pPr" -> inPPr = false
                            "rPr" -> inRPr = false
                            "r" -> flushRun()
                        }
                        depth--
                    }
                }
                flushRun()

                val pStyle = buildString {
                    append("text-align:$align;")
                    append("margin-top:${"%.1f".format(spaceBeforePt)}pt;")
                    append("margin-bottom:${"%.1f".format(spaceAfterPt)}pt;")
                    if (leftPt != 0f) append("margin-left:${"%.1f".format(leftPt)}pt;")
                    if (rightPt != 0f) append("margin-right:${"%.1f".format(rightPt)}pt;")
                    if (firstLinePt != 0f) append("text-indent:${"%.1f".format(firstLinePt)}pt;")
                    append("line-height:${"%.2f".format(lineMult)};")
                    pShd?.let { append("background-color:$it;padding:2pt 4pt;") }
                }
                val content = runs.toString().ifEmpty { "&nbsp;" }
                val prefix = if (isList) "<span style=\"margin-right:6pt;\">&bull;</span>" else ""
                val pb = if (hasPageBreak && !inTable) "<div class=\"page-break\"></div>" else ""
                return "$pb<p style=\"$pStyle\">$prefix$content</p>"
            }

            fun readTableHtml(): String {
                val tb = StringBuilder("<table class=\"doc-tbl\">")
                var depth = 1
                var inRow = false
                var inCell = false
                var cellFill: String? = null
                var cellColSpan = 1
                val cellContent = StringBuilder()

                while (p.next() != XmlPullParser.END_DOCUMENT && depth > 0) {
                    val t = p.eventType
                    val tag = localName(p.name)
                    if (t == XmlPullParser.START_TAG) {
                        depth++
                        when (tag) {
                            "tr" -> {
                                inRow = true
                                tb.append("<tr>")
                            }
                            "tc" -> {
                                inCell = true
                                cellFill = null
                                cellColSpan = 1
                                cellContent.clear()
                            }
                            "gridSpan" -> if (inCell) attr(p, "val")?.toIntOrNull()?.let { cellColSpan = it.coerceAtLeast(1) }
                            "shd" -> if (inCell) safeHex(attr(p, "fill"))?.let { cellFill = it }
                            "p" -> if (inCell) {
                                cellContent.append(readParagraphHtml(inTable = true))
                                depth--
                            }
                        }
                    } else if (t == XmlPullParser.END_TAG) {
                        when (tag) {
                            "tc" -> if (inCell) {
                                val cs = if (cellColSpan > 1) " colspan=\"$cellColSpan\"" else ""
                                val bg = cellFill?.let { " style=\"background-color:$it;\"" } ?: ""
                                tb.append("<td$cs$bg>${cellContent.toString().ifEmpty { "&nbsp;" }}</td>")
                                inCell = false
                            }
                            "tr" -> if (inRow) {
                                tb.append("</tr>")
                                inRow = false
                            }
                        }
                        depth--
                    }
                }
                tb.append("</table>")
                return tb.toString()
            }

            while (p.eventType != XmlPullParser.END_DOCUMENT) {
                if (p.eventType == XmlPullParser.START_TAG) {
                    when (localName(p.name)) {
                        "pgSz" -> {
                            attr(p, "w")?.toFloatOrNull()?.let { pageWpt = (it / 20f).coerceIn(320f, 1200f) }
                            attr(p, "h")?.toFloatOrNull()?.let { pageHpt = (it / 20f).coerceIn(320f, 1600f) }
                        }
                        "pgMar" -> {
                            attr(p, "top")?.toFloatOrNull()?.let { mTopPt = (it / 20f).coerceIn(18f, 120f) }
                            attr(p, "bottom")?.toFloatOrNull()?.let { mBottomPt = (it / 20f).coerceIn(18f, 120f) }
                            attr(p, "left")?.toFloatOrNull()?.let { mLeftPt = (it / 20f).coerceIn(18f, 120f) }
                            attr(p, "right")?.toFloatOrNull()?.let { mRightPt = (it / 20f).coerceIn(18f, 120f) }
                        }
                        "p" -> bodyHtml.append(readParagraphHtml(inTable = false))
                        "tbl" -> bodyHtml.append(readTableHtml())
                    }
                }
                p.next()
            }

            val html = wrapDocHtml(
                body = bodyHtml.toString(),
                pageWpt = pageWpt,
                pageHpt = pageHpt,
                mTopPt = mTopPt,
                mBottomPt = mBottomPt,
                mLeftPt = mLeftPt,
                mRightPt = mRightPt,
                darkPaper = darkPaper,
                singlePage = singlePage
            )
            return DesktopHtmlPage(name = "Document", html = html)
        }
    }

    // Renders an in-memory DocDocument cleanly for native .omnidoc or unsaved Word edits
    fun renderDocModel(
        doc: DocDocument,
        darkPaper: Boolean,
        singlePage: Boolean
    ): DesktopHtmlPage {
        val pageWpt = doc.pageSetup.customPageWidthPt?.takeIf { it > 0f }
            ?: if (doc.pageSetup.isLandscape) 842f else 595f
        val pageHpt = doc.pageSetup.customPageHeightPt?.takeIf { it > 0f }
            ?: if (doc.pageSetup.isLandscape) 595f else 842f
        val marginPt = doc.pageSetup.margin.dpValue.toFloat() * 0.75f
        val mTop = doc.pageSetup.customMarginTopDp?.takeIf { it > 0f }?.times(0.75f) ?: marginPt
        val mBot = doc.pageSetup.customMarginBottomDp?.takeIf { it > 0f }?.times(0.75f) ?: marginPt
        val mLeft = doc.pageSetup.customMarginLeftDp?.takeIf { it > 0f }?.times(0.75f) ?: marginPt
        val mRight = doc.pageSetup.customMarginRightDp?.takeIf { it > 0f }?.times(0.75f) ?: marginPt

        val body = StringBuilder()
        if (doc.pageSetup.headerText.isNotBlank()) {
            body.append("<div class=\"hdr\">${esc(doc.pageSetup.headerText)}</div>")
        }
        doc.blocks.forEach { b -> body.append(renderDocBlock(b, darkPaper)) }
        if (doc.pageSetup.footerText.isNotBlank()) {
            body.append("<div class=\"ftr\">${esc(doc.pageSetup.footerText)}</div>")
        }

        return DesktopHtmlPage(
            name = "Document",
            html = wrapDocHtml(body.toString(), pageWpt, pageHpt, mTop, mBot, mLeft, mRight, darkPaper, singlePage)
        )
    }

    private fun renderDocBlock(b: DocBlock, dark: Boolean): String {
        val st = b.style
        val align = when (st.align) {
            HorizontalAlign.LEFT -> "left"
            HorizontalAlign.CENTER -> "center"
            HorizontalAlign.RIGHT -> "right"
            HorizontalAlign.JUSTIFY -> "justify"
        }
        val textColor = safeHex(st.textColorHex)?.let { c ->
            if (dark && (c.equals("#000000", true) || c.equals("#111111", true))) "#F1F5F9" else c
        }
        val pCss = buildString {
            append("text-align:$align;")
            append("font-size:${"%.1f".format(st.fontSizeSp)}pt;")
            if (st.bold) append("font-weight:700;")
            if (st.italic) append("font-style:italic;")
            val dec = mutableListOf<String>()
            if (st.underline) dec.add("underline")
            if (st.strikethrough) dec.add("line-through")
            if (dec.isNotEmpty()) append("text-decoration:${dec.joinToString(" ")};")
            textColor?.let { append("color:$it;") }
            safeHex(st.highlightColorHex)?.let { append("background-color:$it;") }
            append("margin-top:${"%.1f".format(st.spaceBeforeDp)}pt;margin-bottom:${st.spaceAfterDp}pt;")
            if (st.indentLevel > 0 || st.leftIndentDp > 0f) append("margin-left:${"%.1f".format(st.indentLevel * 12f + st.leftIndentDp)}pt;")
            if (st.rightIndentDp > 0f) append("margin-right:${"%.1f".format(st.rightIndentDp)}pt;")
            append("line-height:${"%.2f".format(st.lineSpacing)};")
        }
        val escaped = esc(b.text).replace("\t", "<span class=\"tab\"></span>").replace("\n", "<br/>")
        return when (b.type) {
            DocBlockType.DIVIDER -> "<hr style=\"border:none;border-top:1px solid ${if (dark) "#475569" else "#CBD5E1"};margin:10pt 0;\"/>"
            DocBlockType.PAGE_BREAK -> "<div class=\"page-break\"></div>"
            DocBlockType.TABLE -> {
                val tb = StringBuilder("<table class=\"doc-tbl\">")
                b.tableRows.forEachIndexed { rIdx, row ->
                    tb.append("<tr>")
                    row.forEach { cell ->
                        val tag = if (rIdx == 0) "th" else "td"
                        tb.append("<$tag>${esc(cell).ifEmpty { "&nbsp;" }}</$tag>")
                    }
                    tb.append("</tr>")
                }
                tb.append("</table>")
                tb.toString()
            }
            DocBlockType.TITLE -> "<h1 style=\"$pCss font-size:22pt;\">$escaped</h1>"
            DocBlockType.HEADING_1 -> "<h1 style=\"$pCss\">$escaped</h1>"
            DocBlockType.HEADING_2 -> "<h2 style=\"$pCss\">$escaped</h2>"
            DocBlockType.HEADING_3 -> "<h3 style=\"$pCss\">$escaped</h3>"
            DocBlockType.BULLET -> "<p style=\"$pCss\">&bull;&nbsp;$escaped</p>"
            DocBlockType.NUMBERED -> "<p style=\"$pCss\">&#8226;&nbsp;$escaped</p>"
            DocBlockType.CHECKLIST -> "<p style=\"$pCss\">${if (b.checked) "&#9745;" else "&#9744;"}&nbsp;$escaped</p>"
            DocBlockType.QUOTE -> "<blockquote style=\"$pCss border-left:3px solid #3B82F6;padding-left:10pt;opacity:0.9;\">$escaped</blockquote>"
            DocBlockType.CALLOUT -> "<div style=\"$pCss padding:8pt 10pt;border-radius:6pt;background:${if (dark) "#1E293B" else "#EFF6FF"};border-left:3px solid #2563EB;\">$escaped</div>"
            DocBlockType.CODE_BLOCK -> "<pre style=\"padding:8pt;border-radius:6pt;background:${if (dark) "#0B1120" else "#F1F5F9"};font-family:monospace;font-size:10pt;overflow-x:auto;\">$escaped</pre>"
            else -> "<p style=\"$pCss\">${escaped.ifEmpty { "&nbsp;" }}</p>"
        }
    }

    private fun wrapDocHtml(
        body: String,
        pageWpt: Float,
        pageHpt: Float,
        mTopPt: Float,
        mBottomPt: Float,
        mLeftPt: Float,
        mRightPt: Float,
        darkPaper: Boolean,
        singlePage: Boolean
    ): String {
        val deskBg = if (darkPaper) "#0B0E14" else "#DFE4EC"
        val paperBg = if (darkPaper) "#141821" else "#FFFFFF"
        val ink = if (darkPaper) "#E2E8F0" else "#111827"
        val borderCol = if (darkPaper) "#2A3242" else "#CBD5E1"
        val shadow = if (darkPaper) "0 8px 28px rgba(0,0,0,0.55)" else "0 4px 18px rgba(15,23,42,0.14)"
        val pbStyle = if (singlePage) {
            "height:12pt;background:$deskBg;margin:16pt -${"%.1f".format(mLeftPt)}pt 16pt -${"%.1f".format(mRightPt)}pt;box-shadow:inset 0 2px 4px rgba(0,0,0,0.12);"
        } else {
            "border-top:1.5px dashed #3B82F6;margin:14pt 0;position:relative;"
        }
        return """
            <!DOCTYPE html><html><head><meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=4.0,user-scalable=yes"/>
            <style>
              *{box-sizing:border-box;}
              html,body{margin:0;padding:12px;background:$deskBg;color:$ink;font-family:'Segoe UI',Roboto,system-ui,sans-serif;}
              .page{width:${pageWpt.roundToInt()}pt;min-height:${if (singlePage) pageHpt.roundToInt() else 600}pt;margin:0 auto;background:$paperBg;color:$ink;padding:${mTopPt.roundToInt()}pt ${mRightPt.roundToInt()}pt ${mBottomPt.roundToInt()}pt ${mLeftPt.roundToInt()}pt;box-shadow:$shadow;border-radius:3px;}
              p,h1,h2,h3,blockquote{word-wrap:break-word;overflow-wrap:break-word;}
              .tab{display:inline-block;width:28pt;}
              .doc-tbl{border-collapse:collapse;width:100%;margin:6pt 0;font-size:10pt;}
              .doc-tbl td,.doc-tbl th{border:0.75pt solid $borderCol;padding:4pt 6pt;vertical-align:top;}
              .doc-tbl th{background:${if (darkPaper) "#1E293B" else "#F1F5F9"};font-weight:700;}
              .page-break{$pbStyle}
              .hdr{font-size:8.5pt;color:${if (darkPaper) "#94A3B8" else "#64748B"};border-bottom:0.5pt solid $borderCol;padding-bottom:4pt;margin-bottom:10pt;}
              .ftr{font-size:8.5pt;color:${if (darkPaper) "#94A3B8" else "#64748B"};border-top:0.5pt solid $borderCol;padding-top:4pt;margin-top:14pt;}
            </style></head><body><div class="page">$body</div></body></html>
        """.trimIndent()
    }

    // Renders every sheet of a SheetWorkbook into authentic desktop Excel HTML tabs
    fun renderWorkbookPages(
        workbook: SheetWorkbook,
        darkPaper: Boolean,
        gridlines: DesktopGridlinesMode
    ): List<DesktopHtmlPage> {
        return workbook.sheets.mapIndexed { idx, ws ->
            val evaluated = FormulaEngine.evaluateWorksheetFull(workbook, idx).values
            DesktopHtmlPage(
                name = ws.name.ifBlank { "Sheet ${idx + 1}" },
                html = renderWorksheetHtml(ws, evaluated, darkPaper, gridlines)
            )
        }
    }

    private fun renderWorksheetHtml(
        ws: Worksheet,
        evaluated: Map<String, EvalValue>,
        darkPaper: Boolean,
        gridlines: DesktopGridlinesMode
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

        // Determine compact populated bounds (with minimal padding) for crisp desktop rendering
        var maxR = 14
        var maxC = 7
        ws.cells.keys.forEach { k ->
            SpreadsheetUtils.parseCellKey(k)?.let { (r, c) ->
                if (r > maxR) maxR = r
                if (c > maxC) maxC = c
            }
        }
        val rowCount = (maxR + 3).coerceAtMost(ws.rowCount.coerceAtLeast(1))
        val colCount = (maxC + 2).coerceAtMost(ws.colCount.coerceAtLeast(1))

        val mergeByStart = ws.merges.associateBy { it.startRow to it.startCol }
        val covered = HashSet<Pair<Int, Int>>()
        ws.merges.forEach { m ->
            for (r in m.startRow until (m.startRow + m.rowSpan)) {
                for (c in m.startCol until (m.startCol + m.colSpan)) {
                    if (r != m.startRow || c != m.startCol) covered.add(r to c)
                }
            }
        }

        val sb = StringBuilder()
        sb.append("<table class=\"xl\"><thead><tr><th class=\"corner\"></th>")
        for (c in 0 until colCount) {
            if (c in ws.hiddenCols) continue
            val wPx = ((ws.colWidthsDp[c] ?: 92f) * 1.15f).roundToInt().coerceIn(48, 360)
            sb.append("<th class=\"col-hdr\" style=\"min-width:${wPx}px;\">${SpreadsheetUtils.colIndexToName(c)}</th>")
        }
        sb.append("</tr></thead><tbody>")

        for (r in 0 until rowCount) {
            if (r in ws.hiddenRows) continue
            val hPx = ((ws.rowHeightsDp[r] ?: 28f) * 1.1f).roundToInt().coerceIn(22, 180)
            sb.append("<tr><th class=\"row-hdr\" style=\"height:${hPx}px;\">${r + 1}</th>")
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

                val css = buildString {
                    style?.let { st ->
                        safeHex(st.bgColorHex)?.let { fill -> append("background-color:$fill;") }
                        safeHex(st.textColorHex)?.let { col ->
                            val adapted = if (darkPaper && (col.equals("#000000", true) || col.equals("#111111", true)) && safeHex(st.bgColorHex) == null) "#F1F5F9" else col
                            append("color:$adapted;")
                        }
                        if (st.bold) append("font-weight:700;")
                        if (st.italic) append("font-style:italic;")
                        if (st.underline) append("text-decoration:underline;")
                        if (st.fontSizeSp > 0f) append("font-size:${st.fontSizeSp.roundToInt()}px;")
                        val ta = when (st.align) {
                            HorizontalAlign.CENTER -> "center"
                            HorizontalAlign.RIGHT -> "right"
                            else -> "left"
                        }
                        append("text-align:$ta;")
                        val va = when (st.vAlign) {
                            VerticalAlign.TOP -> "top"
                            VerticalAlign.MIDDLE -> "middle"
                            VerticalAlign.BOTTOM -> "bottom"
                        }
                        append("vertical-align:$va;")
                        if (st.wrapText) append("white-space:normal;word-break:break-word;")
                    }
                    if (r in ws.pageSetup.manualRowBreaks) append("border-bottom:2px solid #2563EB;")
                    if (c in ws.pageSetup.manualColBreaks) append("border-right:2px solid #2563EB;")
                }
                val rs = if (merge != null && merge.rowSpan > 1) " rowspan=\"${merge.rowSpan}\"" else ""
                val cs = if (merge != null && merge.colSpan > 1) " colspan=\"${merge.colSpan}\"" else ""
                sb.append("<td$rs$cs style=\"$css\">${esc(text)}</td>")
            }
            sb.append("</tr>")
        }
        sb.append("</tbody></table>")

        return """
            <!DOCTYPE html><html><head><meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=4.0,user-scalable=yes"/>
            <style>
              *{box-sizing:border-box;}
              html,body{margin:0;padding:0;background:$bg;color:$ink;font-family:'Segoe UI',Roboto,system-ui,sans-serif;}
              .xl{border-collapse:collapse;font-size:12.5px;}
              .xl td{border:$gridBorder;padding:4px 7px;white-space:nowrap;}
              .col-hdr,.row-hdr,.corner{background:$hdrBg;color:$hdrInk;font-weight:700;font-size:11px;border:1px solid ${if (darkPaper) "#334155" else "#CBD5E1"};text-align:center;}
              .col-hdr{position:sticky;top:0;z-index:2;height:24px;}
              .row-hdr{position:sticky;left:0;z-index:1;min-width:36px;}
              .corner{position:sticky;top:0;left:0;z-index:3;min-width:36px;}
            </style></head><body>$sb</body></html>
        """.trimIndent()
    }

    private fun renderSimpleMessage(msg: String, darkPaper: Boolean): DesktopHtmlPage {
        val bg = if (darkPaper) "#111827" else "#FFFFFF"
        val ink = if (darkPaper) "#E2E8F0" else "#111827"
        return DesktopHtmlPage(
            name = "Document",
            html = "<!DOCTYPE html><html><body style='background:$bg;color:$ink;font-family:sans-serif;padding:24px;'>${esc(msg)}</body></html>"
        )
    }
}
