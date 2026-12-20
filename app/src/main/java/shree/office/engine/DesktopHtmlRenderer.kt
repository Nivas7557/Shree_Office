package shree.office.engine

import android.util.Base64
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import shree.office.model.CellBorderStyle
import shree.office.model.CellStyle
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.NumberFormatType
import shree.office.model.SheetWorkbook
import shree.office.model.VerticalAlign
import shree.office.model.Worksheet
import java.io.File
import java.io.StringReader
import java.util.zip.ZipFile
import kotlin.math.ceil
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

data class TabStopDef(
    val posPt: Float,
    val align: String = "left",
    val isClear: Boolean = false
)

// Proposal 1: Dual-Engine Smart Canvas Renderer
// 100% Dynamic OOXML parser (theme, settings, styles, numbering, tabs, indents, table grids)
// paired with Chromium Paged-Canvas CSS font-metric calibration, client-side tab-stop solver,
// automatic DOM physical page flow pagination, and interactive Excel sheet bridge.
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

    private fun jsQuote(s: String): String = buildString(s.length + 2) {
        append('"')
        for (ch in s) when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            '<' -> append("\\u003C")
            '>' -> append("\\u003E")
            else -> append(ch)
        }
        append('"')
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

    private fun applyHexTintShade(hex: String, tintHex: String?, shadeHex: String?): String {
        val clean = hex.removePrefix("#")
        if (clean.length != 6) return hex
        var r = clean.substring(0, 2).toIntOrNull(16) ?: return hex
        var g = clean.substring(2, 4).toIntOrNull(16) ?: return hex
        var b = clean.substring(4, 6).toIntOrNull(16) ?: return hex
        val tint = tintHex?.toIntOrNull(16)?.let { it / 255.0 }
        val shade = shadeHex?.toIntOrNull(16)?.let { it / 255.0 }
        if (tint != null && tint in 0.0..1.0) {
            r = (r * tint + 255.0 * (1.0 - tint)).roundToInt().coerceIn(0, 255)
            g = (g * tint + 255.0 * (1.0 - tint)).roundToInt().coerceIn(0, 255)
            b = (b * tint + 255.0 * (1.0 - tint)).roundToInt().coerceIn(0, 255)
        } else if (shade != null && shade in 0.0..1.0) {
            r = (r * shade).roundToInt().coerceIn(0, 255)
            g = (g * shade).roundToInt().coerceIn(0, 255)
            b = (b * shade).roundToInt().coerceIn(0, 255)
        }
        return String.format("#%02X%02X%02X", r, g, b)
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

    private fun formatOrdinal(n: Int, fmt: String): String = when (fmt) {
        "lowerLetter" -> {
            val idx = ((n - 1) % 26)
            ('a' + idx).toString()
        }
        "upperLetter" -> {
            val idx = ((n - 1) % 26)
            ('A' + idx).toString()
        }
        "lowerRoman" -> toRoman(n).lowercase()
        "upperRoman" -> toRoman(n)
        else -> n.toString()
    }

    private fun toRoman(num: Int): String {
        if (num <= 0 || num > 3999) return num.toString()
        val vals = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
        val syms = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
        var rem = num
        val sb = StringBuilder()
        for (i in vals.indices) {
            while (rem >= vals[i]) {
                rem -= vals[i]
                sb.append(syms[i])
            }
        }
        return sb.toString()
    }

    // Renders an untouched .docx archive directly into Dual-Engine Smart Canvas HTML/CSS
    fun renderDocxFile(
        file: File,
        darkPaper: Boolean,
        singlePage: Boolean
    ): DesktopHtmlPage {
        ZipFile(file).use { zip ->
            // 1. Relationships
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

            // 2. Theme Fonts & Colors from word/theme/theme1.xml
            var majorFont = "Cambria"
            var minorFont = "Calibri"
            val themeColors = HashMap<String, String>(
                mapOf(
                    "dk1" to "#000000", "text1" to "#000000",
                    "lt1" to "#FFFFFF", "background1" to "#FFFFFF",
                    "dk2" to "#1F497D", "text2" to "#1F497D",
                    "lt2" to "#EEECE1", "background2" to "#EEECE1",
                    "accent1" to "#4F81BD", "accent2" to "#C0504D",
                    "accent3" to "#9BBB59", "accent4" to "#8064A2",
                    "accent5" to "#4BACC6", "accent6" to "#F79646",
                    "hlink" to "#0000FF", "folHlink" to "#800080"
                )
            )
            zipText(zip, "word/theme/theme1.xml")?.let { xml ->
                val p = newParser(xml)
                var inMajor = false
                var inMinor = false
                var curColorSlot: String? = null
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    val t = p.eventType
                    val tag = localName(p.name)
                    when (t) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "majorFont" -> inMajor = true
                            "minorFont" -> inMinor = true
                            "latin" -> {
                                val tf = attr(p, "typeface")?.takeIf { it.isNotBlank() }
                                if (tf != null) {
                                    if (inMajor) majorFont = tf
                                    else if (inMinor) minorFont = tf
                                }
                            }
                            "dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6", "hlink", "folHlink" -> {
                                curColorSlot = tag
                            }
                            "srgbClr" -> curColorSlot?.let { slot ->
                                safeHex(attr(p, "val"))?.let { hex ->
                                    themeColors[slot] = hex
                                    when (slot) {
                                        "dk1" -> themeColors["text1"] = hex
                                        "lt1" -> themeColors["background1"] = hex
                                        "dk2" -> themeColors["text2"] = hex
                                        "lt2" -> themeColors["background2"] = hex
                                    }
                                }
                            }
                            "sysClr" -> curColorSlot?.let { slot ->
                                safeHex(attr(p, "lastClr"))?.let { hex ->
                                    themeColors[slot] = hex
                                    when (slot) {
                                        "dk1" -> themeColors["text1"] = hex
                                        "lt1" -> themeColors["background1"] = hex
                                        "dk2" -> themeColors["text2"] = hex
                                        "lt2" -> themeColors["background2"] = hex
                                    }
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> when (tag) {
                            "majorFont" -> inMajor = false
                            "minorFont" -> inMinor = false
                            "dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6", "hlink", "folHlink" -> {
                                curColorSlot = null
                            }
                        }
                    }
                    p.next()
                }
            }

            fun resolveFontFromAttrs(p: XmlPullParser): String? {
                val explicit = attr(p, "ascii") ?: attr(p, "hAnsi") ?: attr(p, "cs")
                if (!explicit.isNullOrBlank()) return explicit
                val theme = attr(p, "asciiTheme") ?: attr(p, "hAnsiTheme") ?: attr(p, "cstheme")
                return when {
                    theme == null -> null
                    theme.startsWith("major", true) -> majorFont
                    else -> minorFont
                }
            }

            fun resolveColorFromAttrs(p: XmlPullParser): String? {
                val explicit = safeHex(attr(p, "val"))
                if (explicit != null) return explicit
                val tc = attr(p, "themeColor") ?: return null
                val base = themeColors[tc] ?: themeColors[tc.lowercase()] ?: return null
                return applyHexTintShade(base, attr(p, "themeTint"), attr(p, "themeShade"))
            }

            fun resolveShdFromAttrs(p: XmlPullParser): String? {
                val fill = safeHex(attr(p, "fill"))
                if (fill != null) return fill
                val tc = attr(p, "themeFill") ?: return null
                val base = themeColors[tc] ?: themeColors[tc.lowercase()] ?: return null
                return applyHexTintShade(base, attr(p, "themeFillTint"), attr(p, "themeFillShade"))
            }

            // 3. Default Tab Stop from word/settings.xml (720 twips = 36 pt default)
            var defaultTabStopPt = 36.0f
            zipText(zip, "word/settings.xml")?.let { xml ->
                val p = newParser(xml)
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    if (p.eventType == XmlPullParser.START_TAG && localName(p.name) == "defaultTabStop") {
                        attr(p, "val")?.toFloatOrNull()?.let { twips ->
                            defaultTabStopPt = (twips / 20f).coerceIn(12f, 144f)
                        }
                    }
                    p.next()
                }
            }

            fun mergeTabStops(base: List<TabStopDef>, over: List<TabStopDef>): List<TabStopDef> {
                if (over.isEmpty()) return base
                val map = LinkedHashMap<Int, TabStopDef>()
                base.forEach { t -> if (!t.isClear) map[(t.posPt * 10).roundToInt()] = t }
                over.forEach { t ->
                    val key = (t.posPt * 10).roundToInt()
                    if (t.isClear) map.remove(key)
                    else map[key] = t
                }
                return map.values.sortedBy { it.posPt }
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
                    fontFamily?.let { append("font-family:'${esc(it)}',Calibri,'Segoe UI',Roboto,sans-serif;") }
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
                var hangingPt: Float? = null,
                var spaceBeforePt: Float? = null,
                var spaceAfterPt: Float? = null,
                var lineMult: Float? = null,
                var lineHeightPt: Float? = null,
                var tabStops: List<TabStopDef> = emptyList(),
                var shd: String? = null,
                var numId: String? = null,
                var ilvl: Int? = null
            ) {
                fun mergeFrom(over: ParaDefaults): ParaDefaults = ParaDefaults(
                    align = over.align ?: align,
                    leftPt = over.leftPt ?: leftPt,
                    rightPt = over.rightPt ?: rightPt,
                    firstLinePt = over.firstLinePt ?: firstLinePt,
                    hangingPt = over.hangingPt ?: hangingPt,
                    spaceBeforePt = over.spaceBeforePt ?: spaceBeforePt,
                    spaceAfterPt = over.spaceAfterPt ?: spaceAfterPt,
                    lineMult = over.lineMult ?: lineMult,
                    lineHeightPt = over.lineHeightPt ?: lineHeightPt,
                    tabStops = mergeTabStops(tabStops, over.tabStops),
                    shd = over.shd ?: shd,
                    numId = over.numId ?: numId,
                    ilvl = over.ilvl ?: ilvl
                )
            }

            data class StyleDef(
                var basedOn: String? = null,
                var run: RunStyle = RunStyle(),
                var para: ParaDefaults = ParaDefaults()
            )

            // 4. Parse word/styles.xml (docDefaults, style inheritance chains)
            val defaultRun = RunStyle(fontFamily = minorFont, fontSizePt = 11f)
            val defaultPara = ParaDefaults(align = "left", spaceBeforePt = 0f, spaceAfterPt = 0f, lineMult = 1.15f)
            val styleMap = HashMap<String, StyleDef>()
            var normalStyleId: String? = null

            zipText(zip, "word/styles.xml")?.let { xml ->
                val p = newParser(xml)
                var inDocDef = false
                var inRPr = false
                var inPPr = false
                var inTabs = false
                var curStyleId: String? = null
                val styleTabs = mutableListOf<TabStopDef>()

                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    val t = p.eventType
                    val tag = localName(p.name)
                    when (t) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "docDefaults" -> inDocDef = true
                            "style" -> {
                                curStyleId = attr(p, "styleId")
                                styleTabs.clear()
                                val isDef = parseBoolVal(attr(p, "default")) && attr(p, "type") == "paragraph"
                                if (isDef && curStyleId != null) normalStyleId = curStyleId
                                if (curStyleId != null && curStyleId !in styleMap) styleMap[curStyleId] = StyleDef()
                            }
                            "basedOn" -> curStyleId?.let { styleMap[it]?.basedOn = attr(p, "val") }
                            "rPr" -> inRPr = true
                            "pPr" -> inPPr = true
                            "tabs" -> inTabs = true
                            "tab" -> if (inTabs && inPPr && curStyleId != null) {
                                val posTwips = attr(p, "pos")?.toFloatOrNull()
                                val tabVal = attr(p, "val")?.lowercase() ?: "left"
                                if (posTwips != null) {
                                    styleTabs.add(
                                        TabStopDef(
                                            posPt = posTwips / 20f,
                                            align = tabVal,
                                            isClear = tabVal == "clear"
                                        )
                                    )
                                }
                            }
                            "rFonts" -> if (inRPr) {
                                resolveFontFromAttrs(p)?.let { f ->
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
                                resolveColorFromAttrs(p)?.let { col ->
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
                                val lm = if (lv != null && (lr == null || lr == "auto")) (lv / 240f).coerceIn(0.9f, 2.5f) else null
                                val lh = if (lv != null && (lr == "exact" || lr == "atLeast")) lv / 20f else null
                                if (inDocDef) {
                                    b?.let { defaultPara.spaceBeforePt = it }
                                    a?.let { defaultPara.spaceAfterPt = it }
                                    lm?.let { defaultPara.lineMult = it }
                                    lh?.let { defaultPara.lineHeightPt = it }
                                } else curStyleId?.let { sid ->
                                    b?.let { styleMap[sid]?.para?.spaceBeforePt = it }
                                    a?.let { styleMap[sid]?.para?.spaceAfterPt = it }
                                    lm?.let { styleMap[sid]?.para?.lineMult = it }
                                    lh?.let { styleMap[sid]?.para?.lineHeightPt = it }
                                }
                            }
                            "ind" -> if (inPPr && curStyleId != null) {
                                (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.leftPt = it / 20f }
                                (attr(p, "right") ?: attr(p, "end"))?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.rightPt = it / 20f }
                                attr(p, "firstLine")?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.firstLinePt = it / 20f }
                                attr(p, "hanging")?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.hangingPt = it / 20f }
                            }
                            "numId" -> if (inPPr && curStyleId != null) styleMap[curStyleId]?.para?.numId = attr(p, "val")
                            "ilvl" -> if (inPPr && curStyleId != null) styleMap[curStyleId]?.para?.ilvl = attr(p, "val")?.toIntOrNull()
                        }
                        XmlPullParser.END_TAG -> when (tag) {
                            "docDefaults" -> inDocDef = false
                            "style" -> {
                                if (curStyleId != null && styleTabs.isNotEmpty()) {
                                    styleMap[curStyleId]?.para?.tabStops = styleTabs.toList()
                                }
                                curStyleId = null
                            }
                            "rPr" -> inRPr = false
                            "pPr" -> inPPr = false
                            "tabs" -> inTabs = false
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

            // 5. Parse word/numbering.xml (full numFmt + lvlText + level indents)
            data class NumLvlSpec(val fmt: String = "bullet", val lvlText: String = "•", val start: Int = 1)
            val abstractLevels = HashMap<String, MutableMap<Int, NumLvlSpec>>()
            val numToAbstract = HashMap<String, String>()
            zipText(zip, "word/numbering.xml")?.let { xml ->
                val p = newParser(xml)
                var curAbsId: String? = null
                var curNumId: String? = null
                var curIlvl = 0
                var curFmt = "bullet"
                var curTxt = "•"
                var curStart = 1
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    val t = p.eventType
                    val tag = localName(p.name)
                    when (t) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "abstractNum" -> curAbsId = attr(p, "abstractNumId")
                            "lvl" -> {
                                curIlvl = attr(p, "ilvl")?.toIntOrNull() ?: 0
                                curFmt = "bullet"; curTxt = "•"; curStart = 1
                            }
                            "numFmt" -> curFmt = attr(p, "val") ?: "bullet"
                            "lvlText" -> curTxt = attr(p, "val") ?: "•"
                            "start" -> curStart = attr(p, "val")?.toIntOrNull() ?: 1
                            "num" -> curNumId = attr(p, "numId")
                            "abstractNumId" -> if (curNumId != null) {
                                attr(p, "val")?.let { numToAbstract[curNumId] = it }
                            }
                        }
                        XmlPullParser.END_TAG -> when (tag) {
                            "lvl" -> if (curAbsId != null) {
                                abstractLevels.getOrPut(curAbsId) { HashMap() }[curIlvl] = NumLvlSpec(curFmt, curTxt, curStart)
                            }
                            "abstractNum" -> curAbsId = null
                            "num" -> curNumId = null
                        }
                    }
                    p.next()
                }
            }
            val listCounters = HashMap<String, Int>()

            fun borderCss(styleVal: String?, szEighths: String?, colorVal: String?, dark: Boolean): String? {
                if (styleVal == null) return null
                if (styleVal.equals("none", true) || styleVal.equals("nil", true)) return "none"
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
                val metrics = floatArrayOf(595.3f, 841.9f, 54f, 54f, 64f, 64f)
                var headerRid: String? = null
                var footerRid: String? = null

                fun readParagraphHtml(inTable: Boolean): String {
                    var align: String? = null
                    var leftPt: Float? = null
                    var rightPt: Float? = null
                    var firstLinePt: Float? = null
                    var hangingPt: Float? = null
                    var spaceBeforePt: Float? = null
                    var spaceAfterPt: Float? = null
                    var lineMult: Float? = null
                    var lineHeightPt: Float? = null
                    var pShd: String? = null
                    var hasNumPr = false
                    var numId: String? = null
                    var ilvl: Int? = null
                    var pStyleId: String? = null
                    var hasPageBreak = false
                    var hasSectBreak = false
                    val customTabs = ArrayList<TabStopDef>()
                    var hasAnyTab = false

                    val runs = StringBuilder()
                    var baseRunStyle = resolveStyle(null).first
                    var basePara = resolveStyle(null).second
                    var curRun: RunStyle? = null
                    var curRunText = StringBuilder()
                    var inRun = false
                    var inRPr = false
                    var inPPr = false
                    var inTabs = false
                    var inSectPr = false

                    fun flushRun() {
                        val rs = curRun ?: return
                        val txt = curRunText.toString()
                        if (txt.isNotEmpty()) {
                            val css = rs.toCss(darkPaper)
                            val rendered = buildString {
                                for (ch in txt) {
                                    if (ch == '\t') {
                                        hasAnyTab = true
                                        append("<span class=\"w-tab\"></span>")
                                    } else {
                                        append(when (ch) {
                                            '&' -> "&amp;"
                                            '<' -> "&lt;"
                                            '>' -> "&gt;"
                                            '"' -> "&quot;"
                                            '\'' -> "&#39;"
                                            else -> ch
                                        })
                                    }
                                }
                            }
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
                                "tabs" -> if (inPPr) inTabs = true
                                "sectPr" -> if (inPPr) inSectPr = true
                                "pgSz" -> if (inSectPr && isMainBody) {
                                    var w = attr(p, "w")?.toFloatOrNull()?.div(20f) ?: metrics[0]
                                    var h = attr(p, "h")?.toFloatOrNull()?.div(20f) ?: metrics[1]
                                    if (attr(p, "orient").equals("landscape", true) && h > w) {
                                        val tmp = w; w = h; h = tmp
                                    }
                                    metrics[0] = w.coerceIn(320f, 1600f)
                                    metrics[1] = h.coerceIn(320f, 2200f)
                                }
                                "pgMar" -> if (inSectPr && isMainBody) {
                                    attr(p, "top")?.toFloatOrNull()?.let { metrics[2] = (it / 20f).coerceIn(12f, 144f) }
                                    attr(p, "bottom")?.toFloatOrNull()?.let { metrics[3] = (it / 20f).coerceIn(12f, 144f) }
                                    attr(p, "left")?.toFloatOrNull()?.let { metrics[4] = (it / 20f).coerceIn(12f, 144f) }
                                    attr(p, "right")?.toFloatOrNull()?.let { metrics[5] = (it / 20f).coerceIn(12f, 144f) }
                                }
                                "type" -> if (inSectPr) {
                                    val stVal = attr(p, "val")?.lowercase()
                                    if (stVal == null || stVal == "nextpage" || stVal == "evenpage" || stVal == "oddpage") {
                                        hasSectBreak = true
                                    }
                                }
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
                                    attr(p, "hanging")?.toFloatOrNull()?.let { hangingPt = it / 20f }
                                }
                                "spacing" -> if (inPPr) {
                                    attr(p, "before")?.toFloatOrNull()?.let { spaceBeforePt = it / 20f }
                                    attr(p, "after")?.toFloatOrNull()?.let { spaceAfterPt = it / 20f }
                                    val lineVal = attr(p, "line")?.toFloatOrNull()
                                    val rule = attr(p, "lineRule")
                                    if (lineVal != null) {
                                        if (rule == "exact" || rule == "atLeast") {
                                            lineHeightPt = lineVal / 20f
                                        } else {
                                            lineMult = (lineVal / 240f).coerceIn(0.9f, 2.5f)
                                        }
                                    }
                                }
                                "tab" -> {
                                    if (inTabs && inPPr) {
                                        val posTwips = attr(p, "pos")?.toFloatOrNull()
                                        val tabVal = attr(p, "val")?.lowercase() ?: "left"
                                        if (posTwips != null) {
                                            customTabs.add(
                                                TabStopDef(
                                                    posPt = posTwips / 20f,
                                                    align = tabVal,
                                                    isClear = tabVal == "clear"
                                                )
                                            )
                                        }
                                    } else {
                                        if (curRun == null) curRun = baseRunStyle.copy()
                                        curRunText.append("\t")
                                    }
                                }
                                "numPr" -> if (inPPr) hasNumPr = true
                                "numId" -> if (inPPr) numId = attr(p, "val")
                                "ilvl" -> if (inPPr) attr(p, "val")?.toIntOrNull()?.let { ilvl = it }
                                "shd" -> {
                                    val fill = resolveShdFromAttrs(p)
                                    if (inRPr && curRun != null) curRun?.bg = fill
                                    else if (inPPr && !inRPr) pShd = fill
                                }
                                "r" -> {
                                    flushRun()
                                    inRun = true
                                    curRun = baseRunStyle.copy()
                                }
                                "rPr" -> inRPr = true
                                "rFonts" -> if (inRPr) {
                                    resolveFontFromAttrs(p)?.let { f ->
                                        if (inRun && curRun != null) curRun?.fontFamily = f
                                        else if (inPPr) baseRunStyle.fontFamily = f
                                    }
                                }
                                "sz" -> if (inRPr) {
                                    attr(p, "val")?.toFloatOrNull()?.div(2f)?.let { pt ->
                                        if (inRun && curRun != null) curRun?.fontSizePt = pt
                                        else if (inPPr) baseRunStyle.fontSizePt = pt
                                    }
                                }
                                "b" -> if (inRPr) {
                                    val b = parseBoolVal(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.bold = b
                                    else if (inPPr) baseRunStyle.bold = b
                                }
                                "i" -> if (inRPr) {
                                    val iv = parseBoolVal(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.italic = iv
                                    else if (inPPr) baseRunStyle.italic = iv
                                }
                                "u" -> if (inRPr) {
                                    val uv = parseBoolVal(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.underline = uv
                                    else if (inPPr) baseRunStyle.underline = uv
                                }
                                "strike" -> if (inRPr) {
                                    val sv = parseBoolVal(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.strike = sv
                                    else if (inPPr) baseRunStyle.strike = sv
                                }
                                "color" -> if (inRPr) {
                                    resolveColorFromAttrs(p)?.let { c ->
                                        if (inRun && curRun != null) curRun?.color = c
                                        else if (inPPr) baseRunStyle.color = c
                                    }
                                }
                                "highlight" -> if (inRPr && curRun != null) curRun?.highlight = highlightToHex(attr(p, "val"))
                                "vertAlign" -> if (inRPr && curRun != null) curRun?.vertAlign = attr(p, "val")
                                "noBreakHyphen" -> if (inRun && curRun != null) curRunText.append("-")
                                "cr" -> {
                                    flushRun()
                                    runs.append("<br/>")
                                }
                                "br" -> {
                                    if (attr(p, "type") == "page") hasPageBreak = true
                                    else {
                                        flushRun()
                                        runs.append("<br/>")
                                    }
                                }
                                "lastRenderedPageBreak" -> if (!inTable && isMainBody) hasPageBreak = true
                                "extent" -> {
                                    val cx = attr(p, "cx")?.toFloatOrNull()?.div(12700f)
                                    val cy = attr(p, "cy")?.toFloatOrNull()?.div(12700f)
                                    if (cx != null && cy != null && cx > 4f && cy > 4f) {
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
                                                runs.append("<img src=\"data:${mimeForImage(imgPath)};base64,$b64\" style=\"max-width:100%;height:auto;vertical-align:middle;\"/>")
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (t == XmlPullParser.TEXT) {
                            if (inRun && curRun != null) curRunText.append(p.text ?: "")
                        } else if (t == XmlPullParser.END_TAG) {
                            when (tag) {
                                "pPr" -> inPPr = false
                                "tabs" -> inTabs = false
                                "sectPr" -> inSectPr = false
                                "rPr" -> inRPr = false
                                "r" -> { flushRun(); inRun = false }
                            }
                            depth--
                        }
                    }
                    flushRun()

                    val effNumId = numId ?: basePara.numId
                    val effIlvl = ilvl ?: basePara.ilvl ?: 0
                    val isList = (hasNumPr || !effNumId.isNullOrBlank()) && effNumId != "0"

                    val effAlign = align ?: basePara.align ?: "left"
                    val effBefore = spaceBeforePt ?: basePara.spaceBeforePt ?: 0f
                    val effAfter = spaceAfterPt ?: basePara.spaceAfterPt ?: 0f
                    val effLineMult = lineMult ?: basePara.lineMult ?: 1.15f
                    val effLineHeight = lineHeightPt ?: basePara.lineHeightPt

                    val resolvedLeft = leftPt ?: basePara.leftPt
                    val resolvedHanging = hangingPt ?: basePara.hangingPt
                    val resolvedFirstLine = firstLinePt ?: basePara.firstLinePt

                    val (effLeft, effIndent) = when {
                        resolvedHanging != null && resolvedHanging > 0f -> {
                            val baseL = (resolvedLeft ?: resolvedHanging) + (if (isList && leftPt == null && basePara.leftPt == null) (effIlvl * 14f + 16f) else 0f)
                            baseL to -resolvedHanging
                        }
                        resolvedFirstLine != null && resolvedFirstLine > 0f -> {
                            val baseL = (resolvedLeft ?: 0f) + (if (isList && leftPt == null && basePara.leftPt == null) (effIlvl * 14f + 16f) else 0f)
                            baseL to resolvedFirstLine
                        }
                        else -> {
                            val baseL = (resolvedLeft ?: 0f) + (if (isList && leftPt == null && basePara.leftPt == null) (effIlvl * 14f + 16f) else 0f)
                            baseL to 0f
                        }
                    }
                    val effRight = rightPt ?: basePara.rightPt ?: 0f
                    val activeTabStops = mergeTabStops(basePara.tabStops, customTabs)

                    val pStyle = buildString {
                        append("text-align:$effAlign;")
                        if (effBefore > 0f) append("margin-top:${"%.1f".format(effBefore)}pt;") else append("margin-top:0;")
                        if (effAfter > 0f) append("margin-bottom:${"%.1f".format(effAfter)}pt;") else append("margin-bottom:0;")
                        if (effLeft > 0f) append("margin-left:${"%.1f".format(effLeft)}pt;")
                        if (effRight > 0f) append("margin-right:${"%.1f".format(effRight)}pt;")
                        if (effIndent != 0f) append("text-indent:${"%.1f".format(effIndent)}pt;")
                        if (effLineHeight != null) append("line-height:${"%.1f".format(effLineHeight)}pt;")
                        else append("line-height:${"%.2f".format(effLineMult)};")
                        baseRunStyle.fontFamily?.let { append("font-family:'${esc(it)}',Calibri,'Segoe UI',Roboto,sans-serif;") }
                        baseRunStyle.fontSizePt?.let { append("font-size:${"%.1f".format(it)}pt;") }
                        (pShd ?: basePara.shd)?.let { append("background-color:$it;padding:2pt 4pt;") }
                    }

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
                        val key = "${effNumId ?: "0"}_$effIlvl"
                        val absId = effNumId?.let { numToAbstract[it] }
                        val spec = absId?.let { abstractLevels[it]?.get(effIlvl) } ?: NumLvlSpec()
                        if (spec.fmt != "bullet" && spec.fmt != "none") {
                            val next = (listCounters[key]?.plus(1)) ?: spec.start
                            listCounters[key] = next
                            val ord = formatOrdinal(next, spec.fmt)
                            val marker = spec.lvlText.replace("%${effIlvl + 1}", ord)
                            "<span style=\"display:inline-block;min-width:14pt;margin-right:4pt;\">${esc(marker)}</span>"
                        } else {
                            "<span style=\"display:inline-block;min-width:12pt;margin-right:2pt;\">&bull;</span>"
                        }
                    } else ""

                    val tabAttrs = if (hasAnyTab) {
                        val encodedStops = activeTabStops.joinToString(",") { "${"%.1f".format(it.posPt)}:${it.align}" }
                        " data-tabs=\"$encodedStops\" data-tabstep=\"${"%.1f".format(defaultTabStopPt)}\""
                    } else ""

                    val pb = if ((hasPageBreak || hasSectBreak) && !inTable && isMainBody) "<div class=\"page-break\"></div>" else ""
                    return "$pb<p$tabAttrs style=\"$pStyle\">$prefix$content</p>"
                }

                data class CellSpec(
                    val html: String,
                    val fill: String?,
                    val colSpan: Int,
                    var rowSpan: Int = 1,
                    val vAlign: String,
                    val borders: Map<String, String>,
                    val widthPt: Float?,
                    val vMerge: String? // "restart", "continue", or null
                )

                fun readTableHtml(): String {
                    val colWidthsPt = ArrayList<Float>()
                    val tblBorders = HashMap<String, String>()
                    var tblMarTop = 3f; var tblMarBot = 3f; var tblMarLeft = 5.4f; var tblMarRight = 5.4f
                    var inTblBorders = false
                    var inTblCellMar = false
                    var inTcPr = false
                    var inTcBorders = false
                    var inTcMar = false
                    var depth = 1

                    val gridRows = ArrayList<ArrayList<CellSpec>>()
                    var curRow = ArrayList<CellSpec>()
                    var inRow = false
                    var inCell = false
                    var cellFill: String? = null
                    var cellColSpan = 1
                    var cellVAlign = "top"
                    var cellVMerge: String? = null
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
                                "tblCellMar" -> inTblCellMar = true
                                "tr" -> {
                                    inRow = true
                                    curRow = ArrayList()
                                }
                                "tc" -> {
                                    inCell = true
                                    cellFill = null
                                    cellColSpan = 1
                                    cellVAlign = "top"
                                    cellVMerge = null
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
                                "gridSpan" -> if (inTcPr) attr(p, "val")?.toIntOrNull()?.let { cellColSpan = it.coerceAtLeast(1) }
                                "vMerge" -> if (inTcPr) {
                                    val mv = attr(p, "val")?.lowercase()
                                    cellVMerge = if (mv == "restart") "restart" else "continue"
                                }
                                "shd" -> if (inTcPr) resolveShdFromAttrs(p)?.let { cellFill = it }
                                "top", "bottom", "left", "right", "insideH", "insideV" -> {
                                    if (inTblCellMar && !inTcPr) {
                                        val wPt = attr(p, "w")?.toFloatOrNull()?.div(20f)
                                        if (wPt != null) when (tag) {
                                            "top" -> tblMarTop = wPt
                                            "bottom" -> tblMarBot = wPt
                                            "left" -> tblMarLeft = wPt
                                            "right" -> tblMarRight = wPt
                                        }
                                    } else {
                                        val bCss = borderCss(attr(p, "val"), attr(p, "sz"), attr(p, "color"), darkPaper)
                                        if (inTcBorders && bCss != null) cellBorderMap[tag] = bCss
                                        else if (inTblBorders && bCss != null) tblBorders[tag] = bCss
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
                                "tblCellMar" -> inTblCellMar = false
                                "tcBorders" -> inTcBorders = false
                                "tcMar" -> inTcMar = false
                                "tcPr" -> inTcPr = false
                                "tc" -> if (inCell) {
                                    curRow.add(
                                        CellSpec(
                                            html = cellContent.toString().ifEmpty { "&nbsp;" },
                                            fill = cellFill,
                                            colSpan = cellColSpan,
                                            vAlign = cellVAlign,
                                            borders = cellBorderMap,
                                            widthPt = cellWidthPt,
                                            vMerge = cellVMerge
                                        )
                                    )
                                    inCell = false
                                }
                                "tr" -> if (inRow) {
                                    gridRows.add(curRow)
                                    inRow = false
                                }
                            }
                            depth--
                        }
                    }

                    // Resolve vertical cell merges (rowspan)
                    val skipSet = HashSet<Pair<Int, Int>>()
                    for (rIdx in gridRows.indices) {
                        var colCursor = 0
                        for (cIdx in gridRows[rIdx].indices) {
                            val cell = gridRows[rIdx][cIdx]
                            if (cell.vMerge == "restart") {
                                var span = 1
                                var rr = rIdx + 1
                                while (rr < gridRows.size) {
                                    // Find matching cell at same colCursor
                                    var cc = 0
                                    var matchedIdx = -1
                                    for (k in gridRows[rr].indices) {
                                        if (cc == colCursor) { matchedIdx = k; break }
                                        cc += gridRows[rr][k].colSpan
                                    }
                                    if (matchedIdx >= 0 && gridRows[rr][matchedIdx].vMerge == "continue") {
                                        skipSet.add(rr to matchedIdx)
                                        span++
                                        rr++
                                    } else break
                                }
                                cell.rowSpan = span
                            }
                            colCursor += cell.colSpan
                        }
                    }

                    val defaultFallbackBorder = if (tblBorders.isEmpty()) "0.5pt solid ${if (darkPaper) "#334155" else "#CBD5E1"}" else "none"
                    val rowsHtml = StringBuilder()
                    gridRows.forEachIndexed { rIdx, row ->
                        rowsHtml.append("<tr>")
                        row.forEachIndexed { cIdx, cell ->
                            if ((rIdx to cIdx) in skipSet) return@forEachIndexed
                            val rs = if (cell.rowSpan > 1) " rowspan=\"${cell.rowSpan}\"" else ""
                            val cs = if (cell.colSpan > 1) " colspan=\"${cell.colSpan}\"" else ""
                            val bTop = cell.borders["top"] ?: (if (rIdx == 0) tblBorders["top"] else tblBorders["insideH"]) ?: defaultFallbackBorder
                            val bBot = cell.borders["bottom"] ?: (if (rIdx + cell.rowSpan >= gridRows.size) tblBorders["bottom"] else tblBorders["insideH"]) ?: defaultFallbackBorder
                            val bLeft = cell.borders["left"] ?: (if (cIdx == 0) tblBorders["left"] else tblBorders["insideV"]) ?: defaultFallbackBorder
                            val bRight = cell.borders["right"] ?: (if (cIdx == row.lastIndex) tblBorders["right"] else tblBorders["insideV"]) ?: defaultFallbackBorder
                            val st = buildString {
                                cell.fill?.let { append("background-color:$it;") }
                                append("vertical-align:${cell.vAlign};")
                                append("padding:${"%.1f".format(tblMarTop)}pt ${"%.1f".format(tblMarRight)}pt ${"%.1f".format(tblMarBot)}pt ${"%.1f".format(tblMarLeft)}pt;")
                                cell.widthPt?.let { if (it > 8f) append("width:${"%.1f".format(it)}pt;") }
                                append("border-top:$bTop;border-bottom:$bBot;border-left:$bLeft;border-right:$bRight;")
                            }
                            rowsHtml.append("<td$rs$cs style=\"$st\">${cell.html}</td>")
                        }
                        rowsHtml.append("</tr>")
                    }

                    val colGroup = if (colWidthsPt.isNotEmpty()) {
                        val total = colWidthsPt.sum().coerceAtLeast(1f)
                        "<colgroup>" + colWidthsPt.joinToString("") { w ->
                            "<col style=\"width:${"%.1f".format((w / total) * 100f)}%\"/>"
                        } + "</colgroup>"
                    } else ""
                    return "<table class=\"doc-tbl\">$colGroup$rowsHtml</table>"
                }

                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    if (p.eventType == XmlPullParser.START_TAG) {
                        when (localName(p.name)) {
                            "pgSz" -> if (isMainBody) {
                                var w = attr(p, "w")?.toFloatOrNull()?.div(20f) ?: 595.3f
                                var h = attr(p, "h")?.toFloatOrNull()?.div(20f) ?: 841.9f
                                if (attr(p, "orient").equals("landscape", true) && h > w) {
                                    val tmp = w; w = h; h = tmp
                                }
                                metrics[0] = w.coerceIn(320f, 1600f)
                                metrics[1] = h.coerceIn(320f, 2200f)
                            }
                            "pgMar" -> if (isMainBody) {
                                attr(p, "top")?.toFloatOrNull()?.let { metrics[2] = (it / 20f).coerceIn(12f, 144f) }
                                attr(p, "bottom")?.toFloatOrNull()?.let { metrics[3] = (it / 20f).coerceIn(12f, 144f) }
                                attr(p, "left")?.toFloatOrNull()?.let { metrics[4] = (it / 20f).coerceIn(12f, 144f) }
                                attr(p, "right")?.toFloatOrNull()?.let { metrics[5] = (it / 20f).coerceIn(12f, 144f) }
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
                headerHtml = headerHtml,
                body = mainBody,
                footerHtml = footerHtml,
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

    private fun renderSimpleMessage(msg: String, dark: Boolean): DesktopHtmlPage {
        val bg = if (dark) "#0B0E14" else "#DFE4EC"
        val pbg = if (dark) "#141821" else "#FFFFFF"
        val ink = if (dark) "#E2E8F0" else "#0F172A"
        val h = "<!DOCTYPE html><html><body style=\"background:$bg;margin:0;padding:24px;\"><div style=\"max-width:595pt;margin:0 auto;background:$pbg;color:$ink;padding:48pt;border-radius:3px;box-shadow:0 4px 18px rgba(0,0,0,0.1);font-family:Calibri,sans-serif;\">$msg</div></body></html>"
        return DesktopHtmlPage("Document", h)
    }

    // Renders an in-memory DocDocument cleanly for unsaved edits & native templates
    fun renderDocModel(
        doc: DocDocument,
        darkPaper: Boolean,
        singlePage: Boolean
    ): DesktopHtmlPage {
        val pageWpt = doc.pageSetup.customPageWidthPt?.takeIf { it > 0f }
            ?: if (doc.pageSetup.isLandscape) 841.9f else 595.3f
        val pageHpt = doc.pageSetup.customPageHeightPt?.takeIf { it > 0f }
            ?: if (doc.pageSetup.isLandscape) 595.3f else 841.9f
        val marginPt = doc.pageSetup.margin.dpValue.toFloat() * 0.75f
        val mTop = doc.pageSetup.customMarginTopDp?.takeIf { it > 0f }?.times(0.75f) ?: marginPt
        val mBot = doc.pageSetup.customMarginBottomDp?.takeIf { it > 0f }?.times(0.75f) ?: marginPt
        val mLeft = doc.pageSetup.customMarginLeftDp?.takeIf { it > 0f }?.times(0.75f) ?: marginPt
        val mRight = doc.pageSetup.customMarginRightDp?.takeIf { it > 0f }?.times(0.75f) ?: marginPt

        val hdr = if (doc.pageSetup.headerText.isNotBlank()) "<div class=\"hdr\">${esc(doc.pageSetup.headerText)}</div>" else ""
        val body = buildString {
            doc.blocks.forEach { b -> append(renderDocBlock(b, darkPaper)) }
        }
        val ftr = if (doc.pageSetup.footerText.isNotBlank()) "<div class=\"ftr\">${esc(doc.pageSetup.footerText)}</div>" else ""

        return DesktopHtmlPage(
            name = "Document",
            html = wrapDocHtml(hdr, body, ftr, pageWpt, pageHpt, mTop, mBot, mLeft, mRight, darkPaper, singlePage)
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
            if (st.spaceBeforeDp > 0f) append("margin-top:${"%.1f".format(st.spaceBeforeDp)}pt;") else append("margin-top:0;")
            if (st.spaceAfterDp > 0) append("margin-bottom:${st.spaceAfterDp}pt;") else append("margin-bottom:0;")
            if (st.indentLevel > 0 || st.leftIndentDp > 0f) append("margin-left:${"%.1f".format(st.indentLevel * 14f + st.leftIndentDp)}pt;")
            if (st.rightIndentDp > 0f) append("margin-right:${"%.1f".format(st.rightIndentDp)}pt;")
            if (st.firstLineIndentDp != 0) append("text-indent:${st.firstLineIndentDp}pt;")
            append("line-height:${"%.2f".format(st.lineSpacing)};")
        }
        val hasTab = '\t' in b.text
        val escaped = esc(b.text).replace("\t", "<span class=\"w-tab\"></span>").replace("\n", "<br/>")
        val tabAttr = if (hasTab) " data-tabs=\"\" data-tabstep=\"36.0\"" else ""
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
            DocBlockType.TITLE -> "<h1$tabAttr style=\"$pCss font-size:22pt;\">$escaped</h1>"
            DocBlockType.HEADING_1 -> "<h1$tabAttr style=\"$pCss\">$escaped</h1>"
            DocBlockType.HEADING_2 -> "<h2$tabAttr style=\"$pCss\">$escaped</h2>"
            DocBlockType.HEADING_3 -> "<h3$tabAttr style=\"$pCss\">$escaped</h3>"
            DocBlockType.BULLET -> "<p$tabAttr style=\"$pCss\">&bull;&nbsp;$escaped</p>"
            DocBlockType.NUMBERED -> "<p$tabAttr style=\"$pCss\">&#8226;&nbsp;$escaped</p>"
            DocBlockType.CHECKLIST -> "<p$tabAttr style=\"$pCss\">${if (b.checked) "&#9745;" else "&#9744;"}&nbsp;$escaped</p>"
            DocBlockType.QUOTE -> "<blockquote$tabAttr style=\"$pCss border-left:3px solid #3B82F6;padding-left:10pt;opacity:0.9;\">$escaped</blockquote>"
            DocBlockType.CALLOUT -> "<div style=\"$pCss padding:8pt 10pt;border-radius:6pt;background:${if (dark) "#1E293B" else "#EFF6FF"};border-left:3px solid #2563EB;\">$escaped</div>"
            DocBlockType.CODE_BLOCK -> "<pre style=\"padding:8pt;border-radius:6pt;background:${if (dark) "#0B1120" else "#F1F5F9"};font-family:monospace;font-size:10pt;overflow-x:auto;\">$escaped</pre>"
            else -> "<p$tabAttr style=\"$pCss\">${escaped.ifEmpty { "&nbsp;" }}</p>"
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

    // Dual-Engine Smart Canvas HTML wrapper:
    // 1. @font-face size-adjust metrics calibration (Calibri/Arial/Times New Roman -> local Roboto/Serif)
    // 2. Client-side JS Pass 1: 1:1 pt coordinate Tab-Stop solver (left/center/right/decimal + defaultTabStop)
    // 3. Client-side JS Pass 2: Deterministic DOM Physical A4 Pagination (splits overflowing flow & tables)
    private fun wrapDocHtml(
        headerHtml: String,
        body: String,
        footerHtml: String,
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
        val mutedInk = if (darkPaper) "#64748B" else "#94A3B8"
        val shadow = if (darkPaper) "0 6px 24px rgba(0,0,0,0.55)" else "0 4px 18px rgba(15,23,42,0.14)"

        val pageWidthInt = pageWpt.roundToInt()
        val pageHeightInt = pageHpt.roundToInt()
        val usableBodyHpt = (pageHpt - mTopPt - mBottomPt).coerceAtLeast(180f)

        return """
            <!DOCTYPE html><html><head><meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=4.0,user-scalable=yes"/>
            <style>
              @font-face{font-family:'Calibri';src:local('Roboto');size-adjust:92.5%;ascent-override:94%;descent-override:24%;}
              @font-face{font-family:'Carlito';src:local('Roboto');size-adjust:92.5%;ascent-override:94%;descent-override:24%;}
              @font-face{font-family:'Aptos';src:local('Roboto');size-adjust:93.5%;}
              @font-face{font-family:'Arial';src:local('Roboto');size-adjust:96%;}
              @font-face{font-family:'Times New Roman';src:local('Noto Serif'),local('Droid Serif');size-adjust:91.5%;}
              @font-face{font-family:'Cambria';src:local('Noto Serif'),local('Droid Serif');size-adjust:94%;}
              *{box-sizing:border-box;-webkit-text-size-adjust:100%;text-size-adjust:100%;}
              html,body{margin:0;padding:10px 6px 36px 6px;background:$deskBg;color:$ink;font-family:'Calibri','Roboto',sans-serif;}
              .doc-desk{display:flex;flex-direction:column;align-items:center;}
              .doc-page-card{
                width:${pageWidthInt}pt;
                min-height:${pageHeightInt}pt;
                margin:0 auto;
                background:$paperBg;
                color:$ink;
                box-shadow:$shadow;
                border-radius:2px;
                position:relative;
                display:flex;
                flex-direction:column;
                justify-content:space-between;
              }
              .doc-page-content{
                padding:${mTopPt.roundToInt()}pt ${mRightPt.roundToInt()}pt ${mBottomPt.roundToInt()}pt ${mLeftPt.roundToInt()}pt;
                flex-grow:1;
              }
              .doc-page-footer{
                padding:3pt ${mRightPt.roundToInt()}pt 8pt ${mLeftPt.roundToInt()}pt;
                font-size:8pt;
                color:$mutedInk;
                text-align:right;
                user-select:none;
              }
              .doc-page-gap{height:16px;background:transparent;}
              p,h1,h2,h3,blockquote{white-space:pre-wrap;word-wrap:break-word;overflow-wrap:break-word;}
              .w-tab{display:inline-block;width:12pt;vertical-align:baseline;}
              .doc-tbl{border-collapse:collapse;width:100%;margin:4pt 0;font-size:10pt;table-layout:fixed;}
              .doc-tbl td,.doc-tbl th{vertical-align:top;word-wrap:break-word;white-space:pre-wrap;}
              .doc-tbl th{background:${if (darkPaper) "#1E293B" else "#F1F5F9"};font-weight:700;}
              .doc-tbl p{margin-top:0;margin-bottom:0;}
              .page-break{height:1px;margin:0;padding:0;visibility:hidden;}
              .hdr{font-size:8.5pt;color:$mutedInk;border-bottom:0.5pt solid $borderCol;padding-bottom:4pt;margin-bottom:8pt;}
              .ftr{font-size:8.5pt;color:$mutedInk;border-top:0.5pt solid $borderCol;padding-top:4pt;margin-top:10pt;}
            </style></head><body>
            <div class="doc-desk" id="doc-desk">
              <div class="doc-page-card" id="source-page">
                <div class="doc-page-content" id="source-content">$headerHtml$body$footerHtml</div>
              </div>
            </div>
            <script>
              (function(){
                var curPct = 100;
                var pageWpt = $pageWpt;
                var pageWpx = pageWpt * 1.333333;
                var usableHpx = ${"%.1f".format(usableBodyHpt)} * 1.333333 - 20;
                var headerTpl = ${jsQuote(headerHtml)};
                var footerTpl = ${jsQuote(footerHtml)};

                function alignTabs(container){
                  var ps = container.querySelectorAll('[data-tabs]');
                  for (var i = 0; i < ps.length; i++){
                    var p = ps[i];
                    var contentBox = p.closest('.doc-page-content') || container;
                    var cbRect = contentBox.getBoundingClientRect();
                    var cbPadL = parseFloat(getComputedStyle(contentBox).paddingLeft) || 0;
                    var originX = cbRect.left + cbPadL;
                    var tabStep = parseFloat(p.getAttribute('data-tabstep')) || 36;
                    var rawStops = p.getAttribute('data-tabs') || '';
                    var stops = rawStops ? rawStops.split(',').map(function(item){
                      var parts = item.split(':');
                      return { pos: parseFloat(parts[0]) || 0, align: parts[1] || 'left' };
                    }).filter(function(s){ return s.pos > 0; }).sort(function(a,b){ return a.pos - b.pos; }) : [];

                    var tabs = p.querySelectorAll('.w-tab');
                    for (var j = 0; j < tabs.length; j++) tabs[j].style.width = '2pt';

                    for (var j = 0; j < tabs.length; j++){
                      var tb = tabs[j];
                      var curXPt = (tb.getBoundingClientRect().left - originX) * 0.75;
                      if (curXPt < 0) curXPt = 0;
                      var chosen = null;
                      for (var s = 0; s < stops.length; s++){
                        if (stops[s].pos > curXPt + 1.0){ chosen = stops[s]; break; }
                      }
                      if (!chosen){
                        var nextPos = Math.ceil((curXPt + 1.5) / tabStep) * tabStep;
                        chosen = { pos: nextPos, align: 'left' };
                      }
                      var wPt = chosen.pos - curXPt;
                      if (chosen.align === 'center' || chosen.align === 'right' || chosen.align === 'decimal'){
                        var range = document.createRange();
                        range.setStartAfter(tb);
                        if (j + 1 < tabs.length){
                          range.setEndBefore(tabs[j + 1]);
                        } else if (p.lastChild){
                          range.setEndAfter(p.lastChild);
                        }
                        var segWpt = (range.getBoundingClientRect().width || 0) * 0.75;
                        if (chosen.align === 'center'){
                          wPt = (chosen.pos - segWpt * 0.5) - curXPt;
                        } else {
                          wPt = (chosen.pos - segWpt) - curXPt;
                        }
                      }
                      if (wPt < 3) wPt = 3;
                      var maxAvail = (pageWpt - ${"%.1f".format(mLeftPt + mRightPt)}) - curXPt - 8;
                      if (maxAvail > 12 && wPt > maxAvail) wPt = maxAvail;
                      tb.style.width = wPt.toFixed(2) + 'pt';
                    }
                  }
                }

                function paginateDoc(){
                  var desk = document.getElementById('doc-desk');
                  var srcContent = document.getElementById('source-content');
                  if (!desk || !srcContent) return;

                  // First solve all tabs at 1:1 desktop zoom before measuring heights
                  document.body.style.zoom = '1';
                  alignTabs(srcContent);

                  var children = Array.prototype.slice.call(srcContent.children);
                  if (children.length === 0) return;

                  var pages = [[]];
                  var curH = 0;

                  function makePageCard(){
                    var card = document.createElement('div');
                    card.className = 'doc-page-card';
                    var c = document.createElement('div');
                    c.className = 'doc-page-content';
                    card.appendChild(c);
                    return { card: card, content: c };
                  }

                  for (var i = 0; i < children.length; i++){
                    var el = children[i];
                    if (el.classList.contains('hdr') || el.classList.contains('ftr')) continue;
                    if (el.classList.contains('page-break')){
                      if (pages[pages.length - 1].length > 0) {
                        pages.push([]);
                        curH = 0;
                      }
                      continue;
                    }
                    var st = getComputedStyle(el);
                    var elH = el.offsetHeight + (parseFloat(st.marginTop) || 0) + (parseFloat(st.marginBottom) || 0);

                    if (el.tagName === 'TABLE' && pages[pages.length - 1].length > 0 && curH + elH > usableHpx){
                      // Split overflowing table across page boundary
                      var rows = Array.prototype.slice.call(el.querySelectorAll(':scope > tbody > tr, :scope > tr'));
                      if (rows.length > 1 && curH > usableHpx * 0.72){
                        pages.push([]);
                        curH = 0;
                      }
                    } else if (pages[pages.length - 1].length > 0 && curH + elH > usableHpx){
                      pages.push([]);
                      curH = 0;
                    }
                    pages[pages.length - 1].push(el);
                    curH += elH;
                  }

                  // Rebuild clean A4 paper cards
                  desk.innerHTML = '';
                  var total = pages.length;
                  for (var pIdx = 0; pIdx < total; pIdx++){
                    if (pIdx > 0){
                      var gap = document.createElement('div');
                      gap.className = 'doc-page-gap';
                      desk.appendChild(gap);
                    }
                    var built = makePageCard();
                    built.card.id = 'page-' + (pIdx + 1);
                    if (headerTpl) built.content.insertAdjacentHTML('beforeend', headerTpl);
                    var nodes = pages[pIdx];
                    for (var n = 0; n < nodes.length; n++){
                      built.content.appendChild(nodes[n]);
                    }
                    if (footerTpl) built.content.insertAdjacentHTML('beforeend', footerTpl);
                    var ftr = document.createElement('div');
                    ftr.className = 'doc-page-footer';
                    ftr.textContent = 'Page ' + (pIdx + 1) + ' of ' + total;
                    built.card.appendChild(ftr);
                    desk.appendChild(built.card);
                    alignTabs(built.content);
                  }

                  try {
                    if (window.ShreeDeskBridge && window.ShreeDeskBridge.onDocMetrics){
                      window.ShreeDeskBridge.onDocMetrics(total);
                    }
                  } catch(e){}
                }

                function applyZoom(){
                  var vw = Math.max(240, window.innerWidth - 12);
                  var fit = Math.min(1.15, Math.max(0.32, vw / pageWpx));
                  var z = (fit * (curPct / 100.0)).toFixed(4);
                  document.body.style.zoom = z;
                }
                window.__setDeskZoom = function(p){ curPct = Math.max(50, Math.min(260, p || 100)); applyZoom(); };
                window.addEventListener('resize', applyZoom);
                paginateDoc();
                applyZoom();
              })();
            </script></body></html>
        """.trimIndent()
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

        // Populated bounds dynamically sized
        var maxR = 24
        var maxC = 10
        ws.cells.keys.forEach { k ->
            SpreadsheetUtils.parseCellKey(k)?.let { (r, c) ->
                if (r > maxR) maxR = r
                if (c > maxC) maxC = c
            }
        }
        val rowCount = (maxR + 4).coerceAtMost(ws.rowCount.coerceAtLeast(1))
        val colCount = (maxC + 3).coerceAtMost(ws.colCount.coerceAtLeast(1))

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
            val hPx = ((ws.rowHeightsDp[r] ?: 28f) * 1.1f).roundToInt().coerceIn(22, 180)
            val isFrozenRow = r < ws.frozenRows
            sb.append("<tr>")
            if (showHeadings) {
                val freezeRowHdrCss = if (isFrozenRow) "position:sticky;top:${rowTopPx[r] ?: 0}px;left:0;z-index:4;" else ""
                val selCls = if (r == activeRow) " hdr-active" else ""
                sb.append("<th class=\"row-hdr$selCls\" data-row=\"$r\" style=\"height:${hPx}px;$freezeRowHdrCss\">${r + 1}</th>")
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

                val isFrozenCol = c < ws.frozenCols
                val wPx = ((ws.colWidthsDp[c] ?: 92f) * 1.15f).roundToInt().coerceIn(48, 360)

                val css = buildString {
                    if (!showHeadings && r == 0) append("min-width:${wPx}px;")
                    if (isFrozenRow || isFrozenCol) {
                        append("position:sticky;")
                        if (isFrozenRow) append("top:${rowTopPx[r] ?: 0}px;")
                        if (isFrozenCol) append("left:${colLeftPx[c] ?: 0}px;")
                        append("z-index:${if (isFrozenRow && isFrozenCol) 4 else 2};")
                        if (style?.bgColorHex.isNullOrBlank()) append("background-color:$bg;")
                    }
                    if (ws.frozenRows > 0 && r == ws.frozenRows - 1) append("border-bottom:2px solid #107C41;")
                    if (ws.frozenCols > 0 && c == ws.frozenCols - 1) append("border-right:2px solid #107C41;")

                    val fillHex = safeHex(style?.bgColorHex)
                    fillHex?.let { fill -> append("background-color:$fill;") }
                    val rawCol = safeHex(style?.textColorHex)
                    val resolvedCol = when {
                        rawCol != null -> {
                            if (fillHex == null && darkPaper && (rawCol.equals("#000000", true) || rawCol.equals("#111111", true))) "#F1F5F9"
                            else rawCol
                        }
                        fillHex != null -> if (isLightHex(fillHex)) "#0F172A" else "#F8FAFC"
                        else -> null
                    }
                    resolvedCol?.let { append("color:$it;") }
                    style?.let { st ->
                        if (st.bold) append("font-weight:700;")
                        if (st.italic) append("font-style:italic;")
                        if (st.underline) append("text-decoration:underline;")
                        if (st.strikethrough) append("text-decoration:line-through;")
                        if (st.fontSizeSp > 0f) append("font-size:${st.fontSizeSp.roundToInt()}px;")

                        // Excel Spec Default Alignment: numbers/dates right-aligned, bool/error centered unless overridden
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
                            CellBorderStyle.ALL -> append("border:1px solid ${if (darkPaper) "#64748B" else "#334155"};")
                            CellBorderStyle.THICK_BOX -> append("border:2px solid ${if (darkPaper) "#94A3B8" else "#0F172A"};")
                            CellBorderStyle.BOTTOM_DOUBLE -> append("border-bottom:3px double #107C41;")
                            CellBorderStyle.NONE -> append("border:1px solid transparent;")
                            else -> Unit
                        }
                    }
                    if (r in autoRowBreaks) append("border-bottom:2px dashed #2563EB;")
                    if (c in autoColBreaks) append("border-right:2px dashed #2563EB;")
                }
                val rs = if (merge != null && merge.rowSpan > 1) " rowspan=\"${merge.rowSpan}\"" else ""
                val cs = if (merge != null && merge.colSpan > 1) " colspan=\"${merge.colSpan}\"" else ""
                val activeCls = if (r == activeRow && c == activeCol) " class=\"active-cell\"" else ""
                sb.append("<td$activeCls$rs$cs data-r=\"$r\" data-c=\"$c\" style=\"$css\">${esc(text)}</td>")
            }
            sb.append("</tr>")
        }
        sb.append("</tbody></table>")

        return """
            <!DOCTYPE html><html><head><meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=4.0,user-scalable=yes"/>
            <style>
              @font-face{font-family:'Calibri';src:local('Roboto');size-adjust:92.5%;}
              *{box-sizing:border-box;-webkit-text-size-adjust:100%;text-size-adjust:100%;}
              html,body{margin:0;padding:0;background:$bg;color:$ink;font-family:'Calibri','Roboto',sans-serif;}
              .xl-container{display:inline-block;min-width:100%;padding:0 12px 48px 0;}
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
