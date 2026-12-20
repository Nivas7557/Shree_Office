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
                fun mergeFrom(over: RunStyle): RunStyle = RunStyle(
                    fontFamily = over.fontFamily ?: fontFamily,
                    fontSizePt = over.fontSizePt ?: fontSizePt,
                    bold = over.bold ?: bold,
                    italic = over.italic ?: italic,
                    underline = over.underline ?: underline,
                    strike = over.strike ?: strike,
                    color = over.color ?: color,
                    highlight = over.highlight ?: highlight,
                    bg = over.bg ?: bg,
                    vertAlign = over.vertAlign ?: vertAlign
                )

                fun toCss(dark: Boolean): String = buildString {
                    fontFamily?.let { append("font-family:'${esc(it)}',Calibri,Arial,sans-serif;") }
                    fontSizePt?.let { append("font-size:${"%.1f".format(it)}pt;") }
                    if (bold == true) append("font-weight:700;") else if (bold == false) append("font-weight:400;")
                    if (italic == true) append("font-style:italic;") else if (italic == false) append("font-style:normal;")
                    val deco = mutableListOf<String>()
                    if (underline == true) deco.add("underline")
                    if (strike == true) deco.add("line-through")
                    if (deco.isNotEmpty()) append("text-decoration:${deco.joinToString(" ")};")
                    color?.let { c ->
                        val adapted = if (dark && (c.equals("#000000", true) || c.equals("#111111", true) || c.equals("#222222", true))) "#F1F5F9" else c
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

            data class ParaDefaults(
                var align: String? = null,
                var leftPt: Float? = null,
                var rightPt: Float? = null,
                var firstLinePt: Float? = null,
                var spaceBeforePt: Float? = null,
                var spaceAfterPt: Float? = null,
                var lineMult: Float? = null,
                var shd: String? = null
            ) {
                fun mergeFrom(over: ParaDefaults): ParaDefaults = ParaDefaults(
                    align = over.align ?: align,
                    leftPt = over.leftPt ?: leftPt,
                    rightPt = over.rightPt ?: rightPt,
                    firstLinePt = over.firstLinePt ?: firstLinePt,
                    spaceBeforePt = over.spaceBeforePt ?: spaceBeforePt,
                    spaceAfterPt = over.spaceAfterPt ?: spaceAfterPt,
                    lineMult = over.lineMult ?: lineMult,
                    shd = over.shd ?: shd
                )
            }

            data class StyleDef(
                var basedOn: String? = null,
                var run: RunStyle = RunStyle(),
                var para: ParaDefaults = ParaDefaults()
            )

            // Parse docDefaults and style inheritance graph from word/styles.xml
            val defaultRun = RunStyle(fontFamily = "Calibri", fontSizePt = 11f)
            val defaultPara = ParaDefaults(align = "left", spaceBeforePt = 0f, spaceAfterPt = 4f, lineMult = 1.15f)
            val styleMap = HashMap<String, StyleDef>()
            var normalStyleId: String? = null

            zipText(zip, "word/styles.xml")?.let { xml ->
                val p = newParser(xml)
                var inDocDef = false
                var inRPr = false
                var inPPr = false
                var curStyleId: String? = null
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    val t = p.eventType
                    val tag = localName(p.name)
                    when (t) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "docDefaults" -> inDocDef = true
                            "style" -> {
                                curStyleId = attr(p, "styleId")
                                val isDef = parseBoolVal(attr(p, "default")) && attr(p, "type") == "paragraph"
                                if (isDef && curStyleId != null) normalStyleId = curStyleId
                                if (curStyleId != null && curStyleId !in styleMap) styleMap[curStyleId] = StyleDef()
                            }
                            "basedOn" -> curStyleId?.let { styleMap[it]?.basedOn = attr(p, "val") }
                            "rPr" -> inRPr = true
                            "pPr" -> inPPr = true
                            "rFonts" -> if (inRPr) {
                                val f = attr(p, "ascii") ?: attr(p, "hAnsi") ?: attr(p, "cs")
                                if (f != null) {
                                    if (inDocDef) defaultRun.fontFamily = f
                                    else curStyleId?.let { styleMap[it]?.run?.fontFamily = f }
                                }
                            }
                            "sz", "szCs" -> if (inRPr) {
                                val pt = attr(p, "val")?.toFloatOrNull()?.div(2f)
                                if (pt != null && pt in 4f..144f) {
                                    if (tag == "sz") {
                                        if (inDocDef) defaultRun.fontSizePt = pt
                                        else curStyleId?.let { styleMap[it]?.run?.fontSizePt = pt }
                                    } else {
                                        if (inDocDef && defaultRun.fontSizePt == null) defaultRun.fontSizePt = pt
                                        else curStyleId?.let { if (styleMap[it]?.run?.fontSizePt == null) styleMap[it]?.run?.fontSizePt = pt }
                                    }
                                }
                            }
                            "b" -> if (inRPr && curStyleId != null) styleMap[curStyleId]?.run?.bold = parseBoolVal(attr(p, "val"))
                            "i" -> if (inRPr && curStyleId != null) styleMap[curStyleId]?.run?.italic = parseBoolVal(attr(p, "val"))
                            "u" -> if (inRPr && curStyleId != null) styleMap[curStyleId]?.run?.underline = parseBoolVal(attr(p, "val"))
                            "strike" -> if (inRPr && curStyleId != null) styleMap[curStyleId]?.run?.strike = parseBoolVal(attr(p, "val"))
                            "color" -> if (inRPr) {
                                val col = safeHex(attr(p, "val"))
                                if (col != null) {
                                    if (inDocDef) defaultRun.color = col
                                    else curStyleId?.let { styleMap[it]?.run?.color = col }
                                }
                            }
                            "jc" -> if (inPPr && curStyleId != null) {
                                styleMap[curStyleId]?.para?.align = when (attr(p, "val")?.lowercase()) {
                                    "center" -> "center"
                                    "right", "end" -> "right"
                                    "both", "distribute" -> "justify"
                                    else -> "left"
                                }
                            }
                            "spacing" -> if (inPPr) {
                                val b = attr(p, "before")?.toFloatOrNull()?.div(20f)
                                val a = attr(p, "after")?.toFloatOrNull()?.div(20f)
                                val lv = attr(p, "line")?.toFloatOrNull()
                                val lr = attr(p, "lineRule")
                                val lm = if (lv != null && (lr == null || lr == "auto")) (lv / 240f).coerceIn(1.0f, 2.5f) else null
                                if (inDocDef) {
                                    b?.let { defaultPara.spaceBeforePt = it }
                                    a?.let { defaultPara.spaceAfterPt = it }
                                    lm?.let { defaultPara.lineMult = it }
                                } else curStyleId?.let { sid ->
                                    b?.let { styleMap[sid]?.para?.spaceBeforePt = it }
                                    a?.let { styleMap[sid]?.para?.spaceAfterPt = it }
                                    lm?.let { styleMap[sid]?.para?.lineMult = it }
                                }
                            }
                            "ind" -> if (inPPr && curStyleId != null) {
                                (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.leftPt = it / 20f }
                                (attr(p, "right") ?: attr(p, "end"))?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.rightPt = it / 20f }
                                attr(p, "firstLine")?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.firstLinePt = it / 20f }
                                attr(p, "hanging")?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.firstLinePt = -it / 20f }
                            }
                        }
                        XmlPullParser.END_TAG -> when (tag) {
                            "docDefaults" -> inDocDef = false
                            "style" -> curStyleId = null
                            "rPr" -> inRPr = false
                            "pPr" -> inPPr = false
                        }
                    }
                    p.next()
                }
            }

            fun resolveStyle(id: String?): Pair<RunStyle, ParaDefaults> {
                val chain = ArrayList<StyleDef>()
                var cur = id ?: normalStyleId
                val seen = HashSet<String>()
                while (cur != null && seen.add(cur)) {
                    val def = styleMap[cur] ?: break
                    chain.add(def)
                    cur = def.basedOn
                }
                var r = defaultRun
                var pr = defaultPara
                for (i in chain.indices.reversed()) {
                    r = r.mergeFrom(chain[i].run)
                    pr = pr.mergeFrom(chain[i].para)
                }
                return r to pr
            }

            // Parse numbering.xml so bullet vs numbered lists render accurately
            val abstractIsOrdered = HashMap<String, Boolean>()
            val numToAbstract = HashMap<String, String>()
            zipText(zip, "word/numbering.xml")?.let { xml ->
                val p = newParser(xml)
                var curAbsId: String? = null
                var curNumId: String? = null
                var curIlvl: String? = null
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    val t = p.eventType
                    val tag = localName(p.name)
                    when (t) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "abstractNum" -> curAbsId = attr(p, "abstractNumId")
                            "lvl" -> curIlvl = attr(p, "ilvl")
                            "numFmt" -> if (curAbsId != null && (curIlvl == null || curIlvl == "0")) {
                                val fmt = attr(p, "val")?.lowercase() ?: "bullet"
                                abstractIsOrdered[curAbsId] = fmt != "bullet" && fmt != "none"
                            }
                            "num" -> curNumId = attr(p, "numId")
                            "abstractNumId" -> if (curNumId != null) {
                                attr(p, "val")?.let { numToAbstract[curNumId] = it }
                            }
                        }
                        XmlPullParser.END_TAG -> when (tag) {
                            "abstractNum" -> curAbsId = null
                            "lvl" -> curIlvl = null
                            "num" -> curNumId = null
                        }
                    }
                    p.next()
                }
            }
            val listCounters = HashMap<String, Int>()

            fun borderCss(styleVal: String?, szEighths: String?, colorVal: String?, dark: Boolean): String? {
                if (styleVal == null || styleVal == "none" || styleVal == "nil") return "none"
                val wPt = (szEighths?.toFloatOrNull()?.div(8f) ?: 0.5f).coerceIn(0.4f, 4f)
                val col = safeHex(colorVal)?.let { c ->
                    if (dark && (c.equals("#000000", true) || c.equals("#111111", true))) "#475569" else c
                } ?: if (dark) "#475569" else "#94A3B8"
                val cssType = when {
                    styleVal.contains("dash", true) -> "dashed"
                    styleVal.contains("dot", true) -> "dotted"
                    styleVal.contains("double", true) -> "double"
                    else -> "solid"
                }
                return "${"%.2f".format(wPt)}pt $cssType $col"
            }

            fun renderXmlStream(xml: String, isMainBody: Boolean): Triple<String, FloatArray, Pair<String?, String?>> {
                val out = StringBuilder()
                val p = newParser(xml)
                // [pageWpt, pageHpt, mTopPt, mBottomPt, mLeftPt, mRightPt]
                val metrics = floatArrayOf(595f, 842f, 54f, 54f, 64f, 64f)
                var headerRid: String? = null
                var footerRid: String? = null

                fun readParagraphHtml(inTable: Boolean): String {
                    var align: String? = null
                    var leftPt: Float? = null
                    var rightPt: Float? = null
                    var firstLinePt: Float? = null
                    var spaceBeforePt: Float? = null
                    var spaceAfterPt: Float? = null
                    var lineMult: Float? = null
                    var pShd: String? = null
                    var isList = false
                    var numId: String? = null
                    var ilvl = 0
                    var pStyleId: String? = null
                    var hasPageBreak = false
                    var tabStopsPt: MutableList<Float>? = null
                    val runs = StringBuilder()
                    var baseRunStyle = resolveStyle(null).first
                    var basePara = resolveStyle(null).second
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
                                    val resolved = resolveStyle(pStyleId)
                                    baseRunStyle = resolved.first
                                    basePara = resolved.second
                                }
                                "jc" -> if (inPPr) align = when (attr(p, "val")?.lowercase()) {
                                    "center" -> "center"
                                    "right", "end" -> "right"
                                    "both", "distribute" -> "justify"
                                    else -> "left"
                                }
                                "ind" -> if (inPPr) {
                                    (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull()?.let { leftPt = it / 20f }
                                    (attr(p, "right") ?: attr(p, "end"))?.toFloatOrNull()?.let { rightPt = it / 20f }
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
                                "tab" -> {
                                    if (inPPr) {
                                        attr(p, "pos")?.toFloatOrNull()?.let { pos ->
                                            if (tabStopsPt == null) tabStopsPt = mutableListOf()
                                            tabStopsPt!!.add(pos / 20f)
                                        }
                                    } else {
                                        curRunText.append("\t")
                                    }
                                }
                                "numPr" -> if (inPPr) isList = true
                                "numId" -> if (inPPr) numId = attr(p, "val")
                                "ilvl" -> if (inPPr) attr(p, "val")?.toIntOrNull()?.let { ilvl = it }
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
                                    (attr(p, "ascii") ?: attr(p, "hAnsi") ?: attr(p, "cs"))?.let { curRun?.fontFamily = it }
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
                                "br" -> {
                                    if (attr(p, "type") == "page") hasPageBreak = true
                                    else {
                                        flushRun()
                                        runs.append("<br/>")
                                    }
                                }
                                "lastRenderedPageBreak" -> if (!inTable && isMainBody) hasPageBreak = true
                                "extent" -> {
                                    // Store latest EMU image dimensions on the enclosing drawing run
                                    val cx = attr(p, "cx")?.toFloatOrNull()?.div(12700f)
                                    val cy = attr(p, "cy")?.toFloatOrNull()?.div(12700f)
                                    if (cx != null && cy != null && cx > 4f && cy > 4f) {
                                        curRun?.bg = curRun?.bg // no-op, track via local string below
                                        runs.append("<!--IMG:${"%.1f".format(cx)}x${"%.1f".format(cy)}-->")
                                    }
                                }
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
                                                runs.append("<img src=\"data:${mimeForImage(imgPath)};base64,$b64\" style=\"max-width:100%;height:auto;vertical-align:middle;border-radius:1px;\"/>")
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

                    val effAlign = align ?: basePara.align ?: "left"
                    val effBefore = spaceBeforePt ?: basePara.spaceBeforePt ?: 0f
                    val effAfter = spaceAfterPt ?: basePara.spaceAfterPt ?: if (inTable) 1.5f else 4f
                    val effLeft = (leftPt ?: basePara.leftPt ?: 0f) + (if (isList && leftPt == null) (ilvl * 14f + 16f) else 0f)
                    val effRight = rightPt ?: basePara.rightPt ?: 0f
                    val effFirst = firstLinePt ?: basePara.firstLinePt ?: 0f
                    val effLine = lineMult ?: basePara.lineMult ?: 1.15f

                    val pStyle = buildString {
                        append("text-align:$effAlign;")
                        append("margin-top:${"%.1f".format(effBefore)}pt;")
                        append("margin-bottom:${"%.1f".format(effAfter)}pt;")
                        if (effLeft != 0f) append("margin-left:${"%.1f".format(effLeft)}pt;")
                        if (effRight != 0f) append("margin-right:${"%.1f".format(effRight)}pt;")
                        if (effFirst != 0f) append("text-indent:${"%.1f".format(effFirst)}pt;")
                        append("line-height:${"%.2f".format(effLine)};")
                        baseRunStyle.fontFamily?.let { append("font-family:'${esc(it)}',Calibri,Arial,sans-serif;") }
                        baseRunStyle.fontSizePt?.let { append("font-size:${"%.1f".format(it)}pt;") }
                        (pShd ?: basePara.shd)?.let { append("background-color:$it;padding:2pt 4pt;") }
                    }
                    // Resolve image extent hints cleanly if present
                    var content = runs.toString()
                    val imgHintRegex = Regex("""<!--IMG:([\d.]+)x([\d.]+)-->(<img [^>]*?)style="([^"]*)"""")
                    content = imgHintRegex.replace(content) { m ->
                        val wPt = m.groupValues[1].toFloatOrNull()?.coerceAtMost(metrics[0] - metrics[4] - metrics[5]) ?: 0f
                        val hPt = m.groupValues[2].toFloatOrNull() ?: 0f
                        val sizeCss = if (wPt > 4f && hPt > 4f) "width:${"%.1f".format(wPt)}pt;max-width:100%;height:auto;" else m.groupValues[4]
                        "${m.groupValues[3]}style=\"$sizeCss\""
                    }
                    content = content.replace(Regex("""<!--IMG:[^>]*-->"""), "").ifEmpty { "&nbsp;" }

                    val prefix = if (isList) {
                        val key = "${numId ?: "0"}_$ilvl"
                        val absId = numId?.let { numToAbstract[it] }
                        val ordered = absId?.let { abstractIsOrdered[it] } == true
                        if (ordered) {
                            val next = (listCounters[key] ?: 0) + 1
                            listCounters[key] = next
                            "<span style=\"display:inline-block;min-width:14pt;margin-right:4pt;\">$next.</span>"
                        } else {
                            "<span style=\"display:inline-block;min-width:12pt;margin-right:2pt;\">&bull;</span>"
                        }
                    } else ""
                    val pb = if (hasPageBreak && !inTable && isMainBody) "<div class=\"page-break\"></div>" else ""
                    return "$pb<p style=\"$pStyle\">$prefix$content</p>"
                }

                fun readTableHtml(): String {
                    val colWidthsPt = ArrayList<Float>()
                    var tableBorderCss: String? = null
                    var inTblBorders = false
                    var inTcPr = false
                    var inTcBorders = false
                    var inTcMar = false
                    var depth = 1
                    val rowsHtml = StringBuilder()
                    var curRow = StringBuilder()
                    var inRow = false
                    var inCell = false
                    var cellFill: String? = null
                    var cellColSpan = 1
                    var cellVAlign = "top"
                    var cellBorderMap = HashMap<String, String>()
                    var cellWidthPt: Float? = null
                    val cellContent = StringBuilder()

                    while (p.next() != XmlPullParser.END_DOCUMENT && depth > 0) {
                        val t = p.eventType
                        val tag = localName(p.name)
                        if (t == XmlPullParser.START_TAG) {
                            depth++
                            when (tag) {
                                "gridCol" -> attr(p, "w")?.toFloatOrNull()?.let { colWidthsPt.add(it / 20f) }
                                "tblBorders" -> inTblBorders = true
                                "tr" -> {
                                    inRow = true
                                    curRow = StringBuilder("<tr>")
                                }
                                "tc" -> {
                                    inCell = true
                                    cellFill = null
                                    cellColSpan = 1
                                    cellVAlign = "top"
                                    cellBorderMap = HashMap()
                                    cellWidthPt = null
                                    cellContent.clear()
                                }
                                "tcPr" -> if (inCell) inTcPr = true
                                "tcBorders" -> if (inTcPr) inTcBorders = true
                                "tcMar" -> if (inTcPr) inTcMar = true
                                "tcW" -> if (inTcPr && attr(p, "type") != "pct") {
                                    attr(p, "w")?.toFloatOrNull()?.let { cellWidthPt = it / 20f }
                                }
                                "vAlign" -> if (inTcPr) cellVAlign = when (attr(p, "val")?.lowercase()) {
                                    "center" -> "middle"
                                    "bottom" -> "bottom"
                                    else -> "top"
                                }
                                "gridSpan" -> if (inCell) attr(p, "val")?.toIntOrNull()?.let { cellColSpan = it.coerceAtLeast(1) }
                                "shd" -> if (inCell) safeHex(attr(p, "fill"))?.let { cellFill = it }
                                "top", "bottom", "left", "right", "insideH", "insideV" -> {
                                    val bCss = borderCss(attr(p, "val"), attr(p, "sz"), attr(p, "color"), darkPaper)
                                    if (inTcBorders && bCss != null) {
                                        cellBorderMap[tag] = bCss
                                    } else if (inTblBorders && tag == "top" && bCss != null && tableBorderCss == null) {
                                        tableBorderCss = bCss
                                    }
                                }
                                "p" -> if (inCell) {
                                    cellContent.append(readParagraphHtml(inTable = true))
                                    depth--
                                }
                            }
                        } else if (t == XmlPullParser.END_TAG) {
                            when (tag) {
                                "tblBorders" -> inTblBorders = false
                                "tcBorders" -> inTcBorders = false
                                "tcMar" -> inTcMar = false
                                "tcPr" -> inTcPr = false
                                "tc" -> if (inCell) {
                                    val cs = if (cellColSpan > 1) " colspan=\"$cellColSpan\"" else ""
                                    val st = buildString {
                                        cellFill?.let { append("background-color:$it;") }
                                        append("vertical-align:$cellVAlign;")
                                        cellWidthPt?.let { if (it > 8f) append("width:${"%.1f".format(it)}pt;") }
                                        cellBorderMap["top"]?.let { append("border-top:$it;") }
                                        cellBorderMap["bottom"]?.let { append("border-bottom:$it;") }
                                        cellBorderMap["left"]?.let { append("border-left:$it;") }
                                        cellBorderMap["right"]?.let { append("border-right:$it;") }
                                    }
                                    curRow.append("<td$cs style=\"$st\">${cellContent.toString().ifEmpty { "&nbsp;" }}</td>")
                                    inCell = false
                                }
                                "tr" -> if (inRow) {
                                    curRow.append("</tr>")
                                    rowsHtml.append(curRow)
                                    inRow = false
                                }
                            }
                            depth--
                        }
                    }

                    val colGroup = if (colWidthsPt.isNotEmpty()) {
                        val total = colWidthsPt.sum().coerceAtLeast(1f)
                        "<colgroup>" + colWidthsPt.joinToString("") { w ->
                            "<col style=\"width:${"%.1f".format((w / total) * 100f)}%\"/>"
                        } + "</colgroup>"
                    } else ""
                    val tblBorderAttr = if (tableBorderCss != null && tableBorderCss != "none") " style=\"border:$tableBorderCss;\"" else ""
                    return "<table class=\"doc-tbl\"$tblBorderAttr>$colGroup$rowsHtml</table>"
                }

                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    if (p.eventType == XmlPullParser.START_TAG) {
                        when (localName(p.name)) {
                            "pgSz" -> if (isMainBody) {
                                var w = attr(p, "w")?.toFloatOrNull()?.div(20f) ?: 595f
                                var h = attr(p, "h")?.toFloatOrNull()?.div(20f) ?: 842f
                                if (attr(p, "orient").equals("landscape", true) && h > w) {
                                    val tmp = w; w = h; h = tmp
                                }
                                metrics[0] = w.coerceIn(320f, 1200f)
                                metrics[1] = h.coerceIn(320f, 1600f)
                            }
                            "pgMar" -> if (isMainBody) {
                                attr(p, "top")?.toFloatOrNull()?.let { metrics[2] = (it / 20f).coerceIn(18f, 120f) }
                                attr(p, "bottom")?.toFloatOrNull()?.let { metrics[3] = (it / 20f).coerceIn(18f, 120f) }
                                attr(p, "left")?.toFloatOrNull()?.let { metrics[4] = (it / 20f).coerceIn(18f, 120f) }
                                attr(p, "right")?.toFloatOrNull()?.let { metrics[5] = (it / 20f).coerceIn(18f, 120f) }
                            }
                            "headerReference" -> if (isMainBody && headerRid == null) {
                                headerRid = attr(p, "id")
                            }
                            "footerReference" -> if (isMainBody && footerRid == null) {
                                footerRid = attr(p, "id")
                            }
                            "p" -> out.append(readParagraphHtml(inTable = false))
                            "tbl" -> out.append(readTableHtml())
                        }
                    }
                    p.next()
                }
                return Triple(out.toString(), metrics, headerRid to footerRid)
            }

            val docXml = zipText(zip, "word/document.xml") ?: return renderSimpleMessage("Empty Word document", darkPaper)
            val (mainBody, metrics, hfRids) = renderXmlStream(docXml, isMainBody = true)
            val headerHtml = hfRids.first?.let { rels[it] }?.let { tgt ->
                val hp = if (tgt.startsWith("word/")) tgt else "word/$tgt"
                zipText(zip, hp)?.let { xml ->
                    val h = renderXmlStream(xml, isMainBody = false).first
                    if (h.isNotBlank()) "<div class=\"hdr\">$h</div>" else ""
                }
            }.orEmpty()
            val footerHtml = hfRids.second?.let { rels[it] }?.let { tgt ->
                val fp = if (tgt.startsWith("word/")) tgt else "word/$tgt"
                zipText(zip, fp)?.let { xml ->
                    val f = renderXmlStream(xml, isMainBody = false).first
                    if (f.isNotBlank()) "<div class=\"ftr\">$f</div>" else ""
                }
            }.orEmpty()

            val html = wrapDocHtml(
                body = "$headerHtml$mainBody$footerHtml",
                pageWpt = metrics[0],
                pageHpt = metrics[1],
                mTopPt = metrics[2],
                mBottomPt = metrics[3],
                mLeftPt = metrics[4],
                mRightPt = metrics[5],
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

    private fun isLightHex(hex: String): Boolean {
        val clean = hex.removePrefix("#")
        if (clean.length != 6) return false
        val r = clean.substring(0, 2).toIntOrNull(16) ?: return false
        val g = clean.substring(2, 4).toIntOrNull(16) ?: return false
        val b = clean.substring(4, 6).toIntOrNull(16) ?: return false
        val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        return lum > 0.56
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
        val pageWidthInt = pageWpt.roundToInt()
        return """
            <!DOCTYPE html><html><head><meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=4.0,user-scalable=yes"/>
            <style>
              *{box-sizing:border-box;-webkit-text-size-adjust:100%;text-size-adjust:100%;}
              html,body{margin:0;padding:8px 4px 28px 4px;background:$deskBg;color:$ink;font-family:Calibri,'Carlito','Segoe UI',Roboto,sans-serif;}
              .page{width:${pageWidthInt}pt;min-height:${if (singlePage) pageHpt.roundToInt() else 600}pt;margin:0 auto;background:$paperBg;color:$ink;padding:${mTopPt.roundToInt()}pt ${mRightPt.roundToInt()}pt ${mBottomPt.roundToInt()}pt ${mLeftPt.roundToInt()}pt;box-shadow:$shadow;border-radius:3px;transform-origin:top center;}
              p,h1,h2,h3,blockquote{word-wrap:break-word;overflow-wrap:break-word;}
              .tab{display:inline-block;width:28pt;}
              .doc-tbl{border-collapse:collapse;width:100%;margin:6pt 0;font-size:10pt;table-layout:fixed;}
              .doc-tbl td,.doc-tbl th{border:0.75pt solid $borderCol;padding:3.5pt 5.5pt;vertical-align:top;word-wrap:break-word;}
              .doc-tbl th{background:${if (darkPaper) "#1E293B" else "#F1F5F9"};font-weight:700;}
              .page-break{$pbStyle}
              .hdr{font-size:8.5pt;color:${if (darkPaper) "#94A3B8" else "#64748B"};border-bottom:0.5pt solid $borderCol;padding-bottom:4pt;margin-bottom:10pt;}
              .ftr{font-size:8.5pt;color:${if (darkPaper) "#94A3B8" else "#64748B"};border-top:0.5pt solid $borderCol;padding-top:4pt;margin-top:14pt;}
            </style></head><body><div class="page">$body</div>
            <script>
              (function(){
                var curPct = 100;
                var pageWpx = ${pageWidthInt} * 1.333333;
                function applyZoom(){
                  var vw = Math.max(240, window.innerWidth - 12);
                  var fit = Math.min(1.15, Math.max(0.32, vw / pageWpx));
                  var z = (fit * (curPct / 100.0)).toFixed(4);
                  document.body.style.zoom = z;
                }
                window.__setDeskZoom = function(p){ curPct = Math.max(50, Math.min(260, p || 100)); applyZoom(); };
                window.addEventListener('resize', applyZoom);
                applyZoom();
              })();
            </script></body></html>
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
                        val fillHex = safeHex(st.bgColorHex)
                        fillHex?.let { fill -> append("background-color:$fill;") }
                        val rawCol = safeHex(st.textColorHex)
                        val resolvedCol = when {
                            rawCol != null -> {
                                if (fillHex == null && darkPaper && (rawCol.equals("#000000", true) || rawCol.equals("#111111", true))) "#F1F5F9"
                                else rawCol
                            }
                            fillHex != null -> if (isLightHex(fillHex)) "#0F172A" else "#F8FAFC"
                            else -> null
                        }
                        resolvedCol?.let { append("color:$it;") }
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
                        when (st.borderStyle) {
                            shree.office.model.CellBorderStyle.ALL -> append("border:1px solid ${if (darkPaper) "#64748B" else "#334155"};")
                            shree.office.model.CellBorderStyle.THICK_BOX -> append("border:2px solid ${if (darkPaper) "#94A3B8" else "#0F172A"};")
                            shree.office.model.CellBorderStyle.BOTTOM_DOUBLE -> append("border-bottom:3px double #107C41;")
                            shree.office.model.CellBorderStyle.NONE -> append("border:1px solid transparent;")
                            else -> Unit
                        }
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
              *{box-sizing:border-box;-webkit-text-size-adjust:100%;text-size-adjust:100%;}
              html,body{margin:0;padding:0;background:$bg;color:$ink;font-family:Calibri,'Carlito','Segoe UI',Roboto,sans-serif;}
              .xl{border-collapse:collapse;font-size:12.5px;}
              .xl td{border:$gridBorder;padding:4px 7px;white-space:nowrap;}
              .col-hdr,.row-hdr,.corner{background:$hdrBg;color:$hdrInk;font-weight:700;font-size:11px;border:1px solid ${if (darkPaper) "#334155" else "#CBD5E1"};text-align:center;}
              .col-hdr{position:sticky;top:0;z-index:2;height:24px;}
              .row-hdr{position:sticky;left:0;z-index:1;min-width:36px;}
              .corner{position:sticky;top:0;left:0;z-index:3;min-width:36px;}
            </style></head><body>$sb
            <script>
              window.__setDeskZoom = function(p){
                var z = (Math.max(50, Math.min(260, p || 100)) / 100.0).toFixed(4);
                document.body.style.zoom = z;
              };
            </script></body></html>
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
