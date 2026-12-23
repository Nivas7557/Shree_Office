package shree.office.engine

import android.util.Base64
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import java.io.File
import java.io.StringReader
import java.util.zip.ZipFile
import kotlin.math.roundToInt

/**
 * Clean, from-scratch Word Desktop Canvas Engine.
 *
 * Architecture:
 * 1. Zero-loss OOXML parser (`word/theme/theme1.xml`, `word/settings.xml`, `word/styles.xml`,
 *    `word/numbering.xml`, `word/header*.xml`, `word/footer*.xml`, `word/document.xml`, `word/media/`).
 * 2. Exact Windows desktop font-metric equivalents served locally (`Carlito` = Calibri,
 *    `Caladea` = Cambria, `Arimo` = Arial, `Tinos` = Times New Roman, `JetBrains Mono` = Consolas).
 * 3. Client-side 3-pass layout engine running at 1:1 desktop `pt` coordinates:
 *    Pass 1: Tab-stop solver (`left`, `center`, `right`, `decimal`, `clear`, `defaultTabStop`,
 *            and implicit hanging-indent stops).
 *    Pass 2: Physical A4/Letter multi-page pagination (splits blocks and overflowing table rows).
 *    Pass 3: GPU CSS `transform: scale(...)` viewport fit (eliminates WebView `zoom` font clamping).
 */
object WordDesktopEngine {

    private data class WordTabStop(
        val posPt: Float,
        val align: String = "left",
        val isClear: Boolean = false
    )

    private data class RunStyle(
        var fontFamily: String? = null,
        var fontSizePt: Float? = null,
        var bold: Boolean? = null,
        var italic: Boolean? = null,
        var underline: Boolean? = null,
        var strike: Boolean? = null,
        var caps: Boolean? = null,
        var smallCaps: Boolean? = null,
        var vanish: Boolean? = null,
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
            caps = over.caps ?: caps,
            smallCaps = over.smallCaps ?: smallCaps,
            vanish = over.vanish ?: vanish,
            color = over.color ?: color,
            highlight = over.highlight ?: highlight,
            bg = over.bg ?: bg,
            vertAlign = over.vertAlign ?: vertAlign
        )

        fun toCss(dark: Boolean): String = buildString {
            fontFamily?.let { append("font-family:'${esc(it)}','Calibri',sans-serif;") }
            fontSizePt?.let { append("font-size:${fmt1(it)}pt;") }
            when (bold) {
                true -> append("font-weight:700;")
                false -> append("font-weight:400;")
                null -> Unit
            }
            when (italic) {
                true -> append("font-style:italic;")
                false -> append("font-style:normal;")
                null -> Unit
            }
            if (caps == true) append("text-transform:uppercase;")
            if (smallCaps == true) append("font-variant:small-caps;")
            val deco = ArrayList<String>(2)
            if (underline == true) deco.add("underline")
            if (strike == true) deco.add("line-through")
            if (deco.isNotEmpty()) append("text-decoration:${deco.joinToString(" ")};")
            color?.let { c ->
                if (c == "inherit") append("color:inherit;")
                else {
                    val adapted = if (dark && (c.equals("#000000", true) || c.equals("#111111", true) || c.equals("#222222", true))) "#F1F5F9" else c
                    append("color:$adapted;")
                }
            }
            (highlight ?: bg)?.let { append("background-color:$it;") }
            when (vertAlign) {
                "superscript" -> append("vertical-align:super;font-size:0.75em;")
                "subscript" -> append("vertical-align:sub;font-size:0.75em;")
            }
        }
    }

    private data class ParaDefaults(
        var align: String? = null,
        var leftPt: Float? = null,
        var rightPt: Float? = null,
        var firstLinePt: Float? = null,
        var hangingPt: Float? = null,
        var spaceBeforePt: Float? = null,
        var spaceAfterPt: Float? = null,
        var lineMult: Float? = null,
        var lineHeightPt: Float? = null,
        var contextualSpacing: Boolean? = null,
        var tabStops: List<WordTabStop> = emptyList(),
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
            contextualSpacing = over.contextualSpacing ?: contextualSpacing,
            tabStops = mergeTabs(tabStops, over.tabStops),
            shd = over.shd ?: shd,
            numId = over.numId ?: numId,
            ilvl = over.ilvl ?: ilvl
        )
    }

    private data class StyleDef(
        var basedOn: String? = null,
        var run: RunStyle = RunStyle(),
        var para: ParaDefaults = ParaDefaults()
    )

    private data class NumLvlSpec(
        val fmt: String = "bullet",
        val lvlText: String = "•",
        val start: Int = 1,
        val leftPt: Float? = null,
        val hangingPt: Float? = null
    )

    private data class CellSpec(
        val html: String,
        val fill: String?,
        val colSpan: Int,
        var rowSpan: Int = 1,
        val vAlign: String,
        val borders: Map<String, String>,
        val widthPt: Float?,
        val vMerge: String?
    )

    fun renderDocx(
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
                    if (p.eventType == XmlPullParser.START_TAG && local(p.name) == "Relationship") {
                        val id = attr(p, "Id")
                        val target = attr(p, "Target")
                        if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                            rels[id] = target.removePrefix("/")
                        }
                    }
                    p.next()
                }
            }

            // 2. Theme Fonts & Colors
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
                    val tag = local(p.name)
                    when (p.eventType) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "majorFont" -> inMajor = true
                            "minorFont" -> inMinor = true
                            "latin" -> attr(p, "typeface")?.takeIf { it.isNotBlank() }?.let { tf ->
                                if (inMajor) majorFont = tf else if (inMinor) minorFont = tf
                            }
                            "dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6", "hlink", "folHlink" -> curColorSlot = tag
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
                            "dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6", "hlink", "folHlink" -> curColorSlot = null
                        }
                    }
                    p.next()
                }
            }

            fun resolveFont(p: XmlPullParser): String? {
                val explicit = attr(p, "ascii") ?: attr(p, "hAnsi") ?: attr(p, "cs")
                if (!explicit.isNullOrBlank()) return explicit
                val theme = attr(p, "asciiTheme") ?: attr(p, "hAnsiTheme") ?: attr(p, "cstheme")
                return when {
                    theme == null -> null
                    theme.startsWith("major", true) -> majorFont
                    else -> minorFont
                }
            }

            fun resolveColor(p: XmlPullParser): String? {
                val explicit = safeHex(attr(p, "val"))
                if (explicit != null) return explicit
                val tc = attr(p, "themeColor") ?: return null
                val base = themeColors[tc] ?: themeColors[tc.lowercase()] ?: return null
                return applyTintShade(base, attr(p, "themeTint"), attr(p, "themeShade"))
            }

            fun resolveShd(p: XmlPullParser): String? {
                val fill = safeHex(attr(p, "fill"))
                if (fill != null) return fill
                val tc = attr(p, "themeFill") ?: return null
                val base = themeColors[tc] ?: themeColors[tc.lowercase()] ?: return null
                return applyTintShade(base, attr(p, "themeFillTint"), attr(p, "themeFillShade"))
            }

            // 3. Default Tab Stop from word/settings.xml (default 720 twips = 36pt)
            var defaultTabStopPt = 36.0f
            zipText(zip, "word/settings.xml")?.let { xml ->
                val p = newParser(xml)
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    if (p.eventType == XmlPullParser.START_TAG && local(p.name) == "defaultTabStop") {
                        attr(p, "val")?.toFloatOrNull()?.let { tw ->
                            defaultTabStopPt = (tw / 20f).coerceIn(12f, 144f)
                        }
                    }
                    p.next()
                }
            }

            // 4. Stylesheet (docDefaults + paragraph/character/table style inheritance)
            val defaultRun = RunStyle(fontFamily = minorFont, fontSizePt = 11f)
            val defaultPara = ParaDefaults(align = "left", spaceBeforePt = 0f, spaceAfterPt = 0f, lineMult = 1.15f)
            val styleMap = HashMap<String, StyleDef>()
            val tblStyleBorders = HashMap<String, MutableMap<String, String>>()
            val tblStyleFirstRowBold = HashSet<String>()
            val tblStyleFirstRowFill = HashMap<String, String>()
            var normalStyleId: String? = null

            fun borderCssQuick(styleVal: String?, szEighths: String?, colorVal: String?): String? {
                if (styleVal == null) return null
                if (styleVal.equals("none", true) || styleVal.equals("nil", true)) return "none"
                val wPt = (szEighths?.toFloatOrNull()?.div(8f) ?: 0.5f).coerceIn(0.4f, 4f)
                val col = safeHex(colorVal)?.let { c ->
                    if (darkPaper && (c.equals("#000000", true) || c.equals("#111111", true))) "#475569" else c
                } ?: if (darkPaper) "#475569" else "#94A3B8"
                val cssType = when {
                    styleVal.contains("dash", true) -> "dashed"
                    styleVal.contains("dot", true) -> "dotted"
                    styleVal.contains("double", true) -> "double"
                    else -> "solid"
                }
                return "${fmt2(wPt)}pt $cssType $col"
            }

            zipText(zip, "word/styles.xml")?.let { xml ->
                val p = newParser(xml)
                var inDocDef = false
                var inRPr = false
                var inPPr = false
                var inTabs = false
                var inTblBorders = false
                var inTblStylePr: String? = null
                var curStyleId: String? = null
                var curStyleType: String? = null
                val styleTabs = ArrayList<WordTabStop>()

                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    val tag = local(p.name)
                    when (p.eventType) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "docDefaults" -> inDocDef = true
                            "style" -> {
                                curStyleId = attr(p, "styleId")
                                curStyleType = attr(p, "type")?.lowercase()
                                styleTabs.clear()
                                val isDef = parseBool(attr(p, "default")) && curStyleType == "paragraph"
                                if (isDef && curStyleId != null) normalStyleId = curStyleId
                                if (curStyleId != null && curStyleId !in styleMap) styleMap[curStyleId] = StyleDef()
                            }
                            "tblStylePr" -> inTblStylePr = attr(p, "type")?.lowercase()
                            "tblBorders" -> if (curStyleType == "table" && inTblStylePr == null) inTblBorders = true
                            "top", "bottom", "left", "right", "insideH", "insideV" -> if (inTblBorders && curStyleId != null) {
                                borderCssQuick(attr(p, "val"), attr(p, "sz"), attr(p, "color"))?.let { css ->
                                    tblStyleBorders.getOrPut(curStyleId) { HashMap() }[tag] = css
                                }
                            }
                            "basedOn" -> if (inTblStylePr == null) curStyleId?.let { styleMap[it]?.basedOn = attr(p, "val") }
                            "rPr" -> inRPr = true
                            "pPr" -> inPPr = true
                            "tabs" -> inTabs = true
                            "contextualSpacing" -> if (inPPr && curStyleId != null && inTblStylePr == null) {
                                styleMap[curStyleId]?.para?.contextualSpacing = parseBool(attr(p, "val"))
                            }
                            "tab" -> if (inTabs && inPPr && curStyleId != null && inTblStylePr == null) {
                                val pos = attr(p, "pos")?.toFloatOrNull()?.div(20f)
                                val tabVal = attr(p, "val")?.lowercase() ?: "left"
                                if (pos != null) {
                                    styleTabs.add(WordTabStop(posPt = pos, align = tabVal, isClear = tabVal == "clear"))
                                }
                            }
                            "rFonts" -> if (inRPr && inTblStylePr == null) {
                                resolveFont(p)?.let { f ->
                                    if (inDocDef) defaultRun.fontFamily = f
                                    else curStyleId?.let { styleMap[it]?.run?.fontFamily = f }
                                }
                            }
                            "sz", "szCs" -> if (inRPr && inTblStylePr == null) {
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
                            "b" -> if (inRPr && curStyleId != null) {
                                val bv = parseBool(attr(p, "val"))
                                if (inTblStylePr == "firstRow" && bv) tblStyleFirstRowBold.add(curStyleId)
                                else if (inTblStylePr == null) styleMap[curStyleId]?.run?.bold = bv
                            }
                            "i" -> if (inRPr && curStyleId != null && inTblStylePr == null) styleMap[curStyleId]?.run?.italic = parseBool(attr(p, "val"))
                            "u" -> if (inRPr && curStyleId != null && inTblStylePr == null) {
                                val uv = attr(p, "val")
                                styleMap[curStyleId]?.run?.underline = uv == null || !uv.equals("none", true)
                            }
                            "strike", "dstrike" -> if (inRPr && curStyleId != null && inTblStylePr == null) styleMap[curStyleId]?.run?.strike = parseBool(attr(p, "val"))
                            "caps" -> if (inRPr && curStyleId != null && inTblStylePr == null) styleMap[curStyleId]?.run?.caps = parseBool(attr(p, "val"))
                            "smallCaps" -> if (inRPr && curStyleId != null && inTblStylePr == null) styleMap[curStyleId]?.run?.smallCaps = parseBool(attr(p, "val"))
                            "shd" -> if (curStyleType == "table" && inTblStylePr == "firstRow" && curStyleId != null) {
                                resolveShd(p)?.let { tblStyleFirstRowFill[curStyleId] = it }
                            }
                            "color" -> if (inRPr && inTblStylePr == null) {
                                resolveColor(p)?.let { col ->
                                    if (inDocDef) defaultRun.color = col
                                    else curStyleId?.let { styleMap[it]?.run?.color = col }
                                }
                            }
                            "jc" -> if (inPPr && curStyleId != null && inTblStylePr == null) {
                                styleMap[curStyleId]?.para?.align = mapJc(attr(p, "val"))
                            }
                            "spacing" -> if (inPPr && inTblStylePr == null) {
                                val b = attr(p, "before")?.toFloatOrNull()?.div(20f)
                                val a = attr(p, "after")?.toFloatOrNull()?.div(20f)
                                val lv = attr(p, "line")?.toFloatOrNull()
                                val lr = attr(p, "lineRule")
                                val lm = if (lv != null && (lr == null || lr.equals("auto", true))) (lv / 240f).coerceIn(0.85f, 2.8f) else null
                                val lh = if (lv != null && (lr.equals("exact", true) || lr.equals("atLeast", true))) lv / 20f else null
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
                            "ind" -> if (inPPr && curStyleId != null && inTblStylePr == null) {
                                (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.leftPt = it / 20f }
                                (attr(p, "right") ?: attr(p, "end"))?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.rightPt = it / 20f }
                                attr(p, "firstLine")?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.firstLinePt = it / 20f }
                                attr(p, "hanging")?.toFloatOrNull()?.let { styleMap[curStyleId]?.para?.hangingPt = it / 20f }
                            }
                            "numId" -> if (inPPr && curStyleId != null && inTblStylePr == null) styleMap[curStyleId]?.para?.numId = attr(p, "val")
                            "ilvl" -> if (inPPr && curStyleId != null && inTblStylePr == null) styleMap[curStyleId]?.para?.ilvl = attr(p, "val")?.toIntOrNull()
                        }
                        XmlPullParser.END_TAG -> when (tag) {
                            "docDefaults" -> inDocDef = false
                            "tblStylePr" -> inTblStylePr = null
                            "tblBorders" -> inTblBorders = false
                            "style" -> {
                                if (curStyleId != null && styleTabs.isNotEmpty()) {
                                    styleMap[curStyleId]?.para?.tabStops = styleTabs.toList()
                                }
                                curStyleId = null
                                curStyleType = null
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
                var r = defaultRun.copy()
                var pr = defaultPara.copy()
                for (i in chain.indices.reversed()) {
                    r = r.mergeFrom(chain[i].run)
                    pr = pr.mergeFrom(chain[i].para)
                }
                return r to pr
            }

            // 5. Numbering (formats + per-level indents)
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
                var curLeftPt: Float? = null
                var curHangPt: Float? = null
                var inPPr = false
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    val tag = local(p.name)
                    when (p.eventType) {
                        XmlPullParser.START_TAG -> when (tag) {
                            "abstractNum" -> curAbsId = attr(p, "abstractNumId")
                            "lvl" -> {
                                curIlvl = attr(p, "ilvl")?.toIntOrNull() ?: 0
                                curFmt = "bullet"; curTxt = "•"; curStart = 1
                                curLeftPt = null; curHangPt = null
                            }
                            "pPr" -> inPPr = true
                            "ind" -> if (inPPr) {
                                (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull()?.let { curLeftPt = it / 20f }
                                attr(p, "hanging")?.toFloatOrNull()?.let { curHangPt = it / 20f }
                            }
                            "numFmt" -> curFmt = attr(p, "val") ?: "bullet"
                            "lvlText" -> curTxt = attr(p, "val") ?: "•"
                            "start" -> curStart = attr(p, "val")?.toIntOrNull() ?: 1
                            "num" -> curNumId = attr(p, "numId")
                            "abstractNumId" -> if (curNumId != null) attr(p, "val")?.let { numToAbstract[curNumId] = it }
                        }
                        XmlPullParser.END_TAG -> when (tag) {
                            "pPr" -> inPPr = false
                            "lvl" -> if (curAbsId != null) {
                                abstractLevels.getOrPut(curAbsId) { HashMap() }[curIlvl] =
                                    NumLvlSpec(curFmt, curTxt, curStart, curLeftPt, curHangPt)
                            }
                            "abstractNum" -> curAbsId = null
                            "num" -> curNumId = null
                        }
                    }
                    p.next()
                }
            }
            val listCounters = HashMap<String, Int>()

            fun borderCss(styleVal: String?, szEighths: String?, colorVal: String?): String? {
                if (styleVal == null) return null
                if (styleVal.equals("none", true) || styleVal.equals("nil", true)) return "none"
                val wPt = (szEighths?.toFloatOrNull()?.div(8f) ?: 0.5f).coerceIn(0.4f, 4f)
                val col = safeHex(colorVal)?.let { c ->
                    if (darkPaper && (c.equals("#000000", true) || c.equals("#111111", true))) "#475569" else c
                } ?: if (darkPaper) "#475569" else "#94A3B8"
                val cssType = when {
                    styleVal.contains("dash", true) -> "dashed"
                    styleVal.contains("dot", true) -> "dotted"
                    styleVal.contains("double", true) -> "double"
                    else -> "solid"
                }
                return "${fmt2(wPt)}pt $cssType $col"
            }

            fun renderXmlStream(xml: String, isMainBody: Boolean): Triple<String, FloatArray, Pair<String?, String?>> {
                val out = StringBuilder()
                val p = newParser(xml)
                val metrics = floatArrayOf(595.3f, 841.9f, 54f, 54f, 64f, 64f)
                val pageBorders = HashMap<String, String>()
                var headerRid: String? = null
                var footerRid: String? = null
                var prevParaStyleId: String? = null

                fun readTextBoxHtml(@Suppress("UNUSED_PARAMETER") inTable: Boolean): String {
                    val inner = StringBuilder()
                    var depth = 1
                    while (depth > 0 && p.next() != XmlPullParser.END_DOCUMENT) {
                        val t = p.eventType
                        val tag = local(p.name)
                        if (t == XmlPullParser.START_TAG) {
                            depth++
                            if (tag == "p") {
                                // Recursively parse textbox paragraphs with outer context disabled
                                inner.append(
                                    run {
                                        var tAlign: String? = null
                                        var tRuns = StringBuilder()
                                        var tInRun = false
                                        var tInRPr = false
                                        var tInPPr = false
                                        var tInText = false
                                        var tCurRun: RunStyle? = null
                                        var tCurTxt = StringBuilder()
                                        var pDepth = 1
                                        while (pDepth > 0 && p.next() != XmlPullParser.END_DOCUMENT) {
                                            val pt = p.eventType
                                            val pTag = local(p.name)
                                            if (pt == XmlPullParser.START_TAG) {
                                                pDepth++
                                                when (pTag) {
                                                    "pPr" -> tInPPr = true
                                                    "rPr" -> tInRPr = true
                                                    "jc" -> if (tInPPr) tAlign = mapJc(attr(p, "val"))
                                                    "r" -> {
                                                        val rs = tCurRun
                                                        val tx = sanitizeWordText(tCurTxt.toString())
                                                        if (rs != null && rs.vanish != true && tx.isNotEmpty()) {
                                                            val css = rs.toCss(darkPaper)
                                                            val rendered = escWithTabsAndBreaks(tx)
                                                            if (css.isNotEmpty()) tRuns.append("<span style=\"$css\">$rendered</span>")
                                                            else tRuns.append(rendered)
                                                        }
                                                        tCurTxt = StringBuilder()
                                                        tCurRun = RunStyle()
                                                        tInRun = true
                                                    }
                                                    "t" -> if (tInRun) tInText = true
                                                    "sym" -> if (tInRun) tCurTxt.append(mapSymbolGlyph(attr(p, "char"), attr(p, "font")))
                                                    "b" -> if (tInRPr && tCurRun != null) tCurRun?.bold = parseBool(attr(p, "val"))
                                                    "i" -> if (tInRPr && tCurRun != null) tCurRun?.italic = parseBool(attr(p, "val"))
                                                    "u" -> if (tInRPr && tCurRun != null) tCurRun?.underline = attr(p, "val")?.equals("none", true) != true
                                                    "sz" -> if (tInRPr && tCurRun != null) attr(p, "val")?.toFloatOrNull()?.div(2f)?.let { tCurRun?.fontSizePt = it }
                                                    "color" -> if (tInRPr && tCurRun != null) resolveColor(p)?.let { tCurRun?.color = it }
                                                }
                                            } else if (pt == XmlPullParser.TEXT) {
                                                if (tInText && tInRun) tCurTxt.append(p.text ?: "")
                                            } else if (pt == XmlPullParser.END_TAG) {
                                                when (pTag) {
                                                    "t" -> tInText = false
                                                    "pPr" -> tInPPr = false
                                                    "rPr" -> tInRPr = false
                                                    "r" -> {
                                                        val rs = tCurRun
                                                        val tx = sanitizeWordText(tCurTxt.toString())
                                                        if (rs != null && rs.vanish != true && tx.isNotEmpty()) {
                                                            val css = rs.toCss(darkPaper)
                                                            val rendered = escWithTabsAndBreaks(tx)
                                                            if (css.isNotEmpty()) tRuns.append("<span style=\"$css\">$rendered</span>")
                                                            else tRuns.append(rendered)
                                                        }
                                                        tCurTxt = StringBuilder()
                                                        tCurRun = null
                                                        tInRun = false
                                                    }
                                                }
                                                pDepth--
                                            }
                                        }
                                        depth--
                                        val pCss = if (tAlign != null) "text-align:$tAlign;margin:2pt 0;" else "margin:2pt 0;"
                                        "<p style=\"$pCss\">${tRuns.toString().ifEmpty { "&nbsp;" }}</p>"
                                    }
                                )
                            }
                        } else if (t == XmlPullParser.END_TAG) {
                            depth--
                        }
                    }
                    return if (inner.isNotEmpty()) "<div class=\"doc-txbx\">$inner</div>" else ""
                }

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
                    var contextualSpacing: Boolean? = null
                    var pShd: String? = null
                    val pBorders = HashMap<String, String>()
                    var hasNumPr = false
                    var numId: String? = null
                    var ilvl: Int? = null
                    var pStyleId: String? = null
                    var hasPageBreak = false
                    var hasSectBreak = false
                    val customTabs = ArrayList<WordTabStop>()
                    var hasAnyTab = false
                    var inPgBorders = false

                    val runs = StringBuilder()
                    val initStyle = resolveStyle(null)
                    var baseRunStyle = initStyle.first
                    var basePara = initStyle.second
                    var curRun: RunStyle? = null
                    var curRunText = StringBuilder()
                    var inRun = false
                    var inRPr = false
                    var inPPr = false
                    var inPBdr = false
                    var inTabs = false
                    var inSectPr = false
                    var inText = false // CRITICAL: only capture text inside <w:t>, ignore XML indent whitespace!
                    var skipDepth = 0

                    // Clean stray mojibake/PUA symbols and emit HTML-escaped run content
                    fun flushRun() {
                        val rs = curRun ?: return
                        val txt = sanitizeWordText(curRunText.toString())
                        if (rs.vanish != true && txt.isNotEmpty()) {
                            val css = rs.toCss(darkPaper)
                            val rendered = buildString {
                                for (ch in txt) {
                                    if (ch == '\t') {
                                        hasAnyTab = true
                                        append("<span class=\"w-tab\"></span>")
                                    } else {
                                        appendEscChar(ch)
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
                    while (depth > 0 && p.next() != XmlPullParser.END_DOCUMENT) {
                        val t = p.eventType
                        val tag = local(p.name)
                        if (t == XmlPullParser.START_TAG) {
                            depth++
                            if (skipDepth > 0) {
                                skipDepth++
                                continue
                            }
                            when (tag) {
                                "instrText", "delText", "del", "moveFrom", "Fallback" -> {
                                    skipDepth = 1
                                }
                                "pPr" -> inPPr = true
                                "pBdr" -> if (inPPr) inPBdr = true
                                "tabs" -> if (inPPr) inTabs = true
                                "sectPr" -> if (inPPr) inSectPr = true
                                "pgBorders" -> if (inSectPr && isMainBody) inPgBorders = true
                                "pageBreakBefore" -> if (inPPr && parseBool(attr(p, "val")) && !inTable && isMainBody) {
                                    hasPageBreak = true
                                }
                                "contextualSpacing" -> if (inPPr) contextualSpacing = parseBool(attr(p, "val"))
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
                                "top", "bottom", "left", "right" -> {
                                    if (inPgBorders && isMainBody) {
                                        borderCss(attr(p, "val"), attr(p, "sz"), attr(p, "color"))?.let {
                                            pageBorders[tag] = it
                                        }
                                    } else if (inPBdr) {
                                        borderCss(attr(p, "val"), attr(p, "sz"), attr(p, "color"))?.let {
                                            pBorders[tag] = it
                                        }
                                    }
                                }
                                "pStyle" -> if (inPPr) {
                                    pStyleId = attr(p, "val")
                                    val resolved = resolveStyle(pStyleId)
                                    baseRunStyle = resolved.first
                                    basePara = resolved.second
                                }
                                "jc" -> if (inPPr) align = mapJc(attr(p, "val"))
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
                                        if (rule.equals("exact", true) || rule.equals("atLeast", true)) {
                                            lineHeightPt = lineVal / 20f
                                        } else {
                                            lineMult = (lineVal / 240f).coerceIn(0.85f, 2.8f)
                                        }
                                    }
                                }
                                "tab" -> {
                                    if (inTabs && inPPr) {
                                        val pos = attr(p, "pos")?.toFloatOrNull()?.div(20f)
                                        val tabVal = attr(p, "val")?.lowercase() ?: "left"
                                        if (pos != null) {
                                            customTabs.add(WordTabStop(posPt = pos, align = tabVal, isClear = tabVal == "clear"))
                                        }
                                    } else {
                                        if (curRun == null) curRun = baseRunStyle.copy()
                                        curRunText.append('\t')
                                    }
                                }
                                "numPr" -> if (inPPr) hasNumPr = true
                                "numId" -> if (inPPr) numId = attr(p, "val")
                                "ilvl" -> if (inPPr) attr(p, "val")?.toIntOrNull()?.let { ilvl = it }
                                "shd" -> {
                                    val fill = resolveShd(p)
                                    if (inRPr && curRun != null) curRun?.bg = fill
                                    else if (inPPr && !inRPr) pShd = fill
                                }
                                "r" -> {
                                    flushRun()
                                    inRun = true
                                    curRun = baseRunStyle.copy()
                                }
                                "rPr" -> inRPr = true
                                "rStyle" -> if (inRPr && inRun && curRun != null) {
                                    attr(p, "val")?.let { rsId ->
                                        val cRun = resolveStyle(rsId).first
                                        curRun = curRun?.mergeFrom(cRun)
                                    }
                                }
                                "t" -> if (inRun) inText = true
                                "rFonts" -> if (inRPr) {
                                    resolveFont(p)?.let { f ->
                                        if (inRun && curRun != null) curRun?.fontFamily = f
                                        else if (inPPr) baseRunStyle.fontFamily = f
                                    }
                                }
                                "sz", "szCs" -> if (inRPr) {
                                    attr(p, "val")?.toFloatOrNull()?.div(2f)?.let { pt ->
                                        if (pt in 4f..144f) {
                                            if (tag == "sz" || (inRun && curRun?.fontSizePt == null)) {
                                                if (inRun && curRun != null) curRun?.fontSizePt = pt
                                                else if (inPPr) baseRunStyle.fontSizePt = pt
                                            }
                                        }
                                    }
                                }
                                "b" -> if (inRPr) {
                                    val b = parseBool(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.bold = b
                                    else if (inPPr) baseRunStyle.bold = b
                                }
                                "i" -> if (inRPr) {
                                    val iv = parseBool(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.italic = iv
                                    else if (inPPr) baseRunStyle.italic = iv
                                }
                                "u" -> if (inRPr) {
                                    val uv = attr(p, "val")
                                    val on = uv == null || !uv.equals("none", true)
                                    if (inRun && curRun != null) curRun?.underline = on
                                    else if (inPPr) baseRunStyle.underline = on
                                }
                                "strike", "dstrike" -> if (inRPr) {
                                    val sv = parseBool(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.strike = sv
                                    else if (inPPr) baseRunStyle.strike = sv
                                }
                                "caps" -> if (inRPr) {
                                    val cv = parseBool(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.caps = cv
                                    else if (inPPr) baseRunStyle.caps = cv
                                }
                                "smallCaps" -> if (inRPr) {
                                    val cv = parseBool(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.smallCaps = cv
                                    else if (inPPr) baseRunStyle.smallCaps = cv
                                }
                                "vanish" -> if (inRPr) {
                                    val vv = parseBool(attr(p, "val"))
                                    if (inRun && curRun != null) curRun?.vanish = vv
                                }
                                "color" -> if (inRPr) {
                                    val rawCol = attr(p, "val")
                                    if (rawCol.equals("auto", true)) {
                                        if (inRun && curRun != null) curRun?.color = "inherit"
                                        else if (inPPr) baseRunStyle.color = "inherit"
                                    } else {
                                        resolveColor(p)?.let { c ->
                                            if (inRun && curRun != null) curRun?.color = c
                                            else if (inPPr) baseRunStyle.color = c
                                        }
                                    }
                                }
                                "highlight" -> if (inRPr && curRun != null) curRun?.highlight = highlightToHex(attr(p, "val"))
                                "vertAlign" -> if (inRPr && curRun != null) curRun?.vertAlign = attr(p, "val")
                                "sym" -> {
                                    if (inRun && curRun != null) {
                                        curRunText.append(mapSymbolGlyph(attr(p, "char"), attr(p, "font")))
                                    }
                                }
                                "noBreakHyphen" -> if (inRun && curRun != null) curRunText.append('-')
                                "softHyphen" -> if (inRun && curRun != null) curRunText.append('\u00AD')
                                "cr" -> {
                                    flushRun()
                                    runs.append("<br/>")
                                }
                                "br" -> {
                                    if (attr(p, "type").equals("page", true)) {
                                        if (!inTable && isMainBody) hasPageBreak = true
                                    } else {
                                        flushRun()
                                        runs.append("<br/>")
                                    }
                                }
                                "lastRenderedPageBreak" -> if (!inTable && isMainBody) hasPageBreak = true
                                "extent" -> {
                                    val cx = attr(p, "cx")?.toFloatOrNull()?.div(12700f)
                                    val cy = attr(p, "cy")?.toFloatOrNull()?.div(12700f)
                                    if (cx != null && cy != null && cx > 4f && cy > 4f) {
                                        runs.append("<!--IMG:${fmt1(cx)}x${fmt1(cy)}-->")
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
                                // Isolate nested textbox content so inner paragraphs/styles never corrupt outer paragraph state
                                "txbxContent" -> {
                                    flushRun()
                                    runs.append(readTextBoxHtml(inTable))
                                    depth--
                                }
                            }
                        } else if (t == XmlPullParser.TEXT) {
                            if (skipDepth == 0 && inText && inRun && curRun != null) {
                                curRunText.append(p.text ?: "")
                            }
                        } else if (t == XmlPullParser.END_TAG) {
                            if (skipDepth > 0) {
                                skipDepth--
                                depth--
                                continue
                            }
                            when (tag) {
                                "t" -> inText = false
                                "pPr" -> inPPr = false
                                "pBdr" -> inPBdr = false
                                "tabs" -> inTabs = false
                                "pgBorders" -> inPgBorders = false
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
                    val listSpec = if (isList) {
                        val absId = effNumId?.let { numToAbstract[it] }
                        absId?.let { abstractLevels[it]?.get(effIlvl) } ?: NumLvlSpec()
                    } else null

                    val effAlign = align ?: basePara.align ?: "left"
                    val effBefore = spaceBeforePt ?: basePara.spaceBeforePt ?: 0f
                    val rawAfter = spaceAfterPt ?: basePara.spaceAfterPt ?: 0f
                    val useCtx = contextualSpacing ?: basePara.contextualSpacing ?: false
                    val effAfter = if (useCtx && pStyleId != null && pStyleId == prevParaStyleId) 0f else rawAfter
                    if (!inTable) prevParaStyleId = pStyleId

                    val effLineMult = lineMult ?: basePara.lineMult ?: 1.15f
                    val effLineHeight = lineHeightPt ?: basePara.lineHeightPt

                    val resolvedLeft = leftPt ?: basePara.leftPt ?: listSpec?.leftPt
                    val resolvedHanging = hangingPt ?: basePara.hangingPt ?: listSpec?.hangingPt
                    val resolvedFirstLine = firstLinePt ?: basePara.firstLinePt

                    val (effLeft, effIndent) = when {
                        resolvedHanging != null && resolvedHanging > 0f -> {
                            val baseL = resolvedLeft ?: resolvedHanging
                            baseL to -resolvedHanging
                        }
                        resolvedFirstLine != null && resolvedFirstLine > 0f -> {
                            val baseL = (resolvedLeft ?: 0f) + (if (isList && resolvedLeft == null) (effIlvl * 18f + 18f) else 0f)
                            baseL to resolvedFirstLine
                        }
                        else -> {
                            val baseL = (resolvedLeft ?: 0f) + (if (isList && resolvedLeft == null) (effIlvl * 18f + 18f) else 0f)
                            baseL to 0f
                        }
                    }
                    val effRight = rightPt ?: basePara.rightPt ?: 0f

                    // Merge explicit paragraph tab stops + Word implicit hanging-indent tab stop
                    var activeTabStops = mergeTabs(basePara.tabStops, customTabs)
                    if (resolvedHanging != null && resolvedHanging > 0f && effLeft > 0f) {
                        activeTabStops = mergeTabs(listOf(WordTabStop(posPt = effLeft, align = "left")), activeTabStops)
                    }

                    val pStyle = buildString {
                        append("text-align:$effAlign;")
                        append("margin-top:${fmt1(effBefore)}pt;")
                        append("margin-bottom:${fmt1(effAfter)}pt;")
                        if (effLeft > 0f) append("margin-left:${fmt1(effLeft)}pt;")
                        if (effRight > 0f) append("margin-right:${fmt1(effRight)}pt;")
                        if (effIndent != 0f) append("text-indent:${fmt1(effIndent)}pt;")
                        if (effLineHeight != null) append("line-height:${fmt1(effLineHeight)}pt;")
                        else append("line-height:${fmt2(effLineMult)};")
                        baseRunStyle.fontFamily?.let { append("font-family:'${esc(it)}','Calibri',sans-serif;") }
                        baseRunStyle.fontSizePt?.let { append("font-size:${fmt1(it)}pt;") }
                        (pShd ?: basePara.shd)?.let { append("background-color:$it;padding:2pt 4pt;") }
                        pBorders["top"]?.let { append("border-top:$it;padding-top:2pt;") }
                        pBorders["bottom"]?.let { append("border-bottom:$it;padding-bottom:3pt;") }
                        pBorders["left"]?.let { append("border-left:$it;padding-left:4pt;") }
                        pBorders["right"]?.let { append("border-right:$it;padding-right:4pt;") }
                    }

                    var content = runs.toString()
                    val imgHintRegex = Regex("""<!--IMG:([\d.]+)x([\d.]+)-->(<img [^>]*?)style="([^"]*)"""")
                    content = imgHintRegex.replace(content) { m ->
                        val maxW = (metrics[0] - metrics[4] - metrics[5]).coerceAtLeast(100f)
                        val wPt = m.groupValues[1].toFloatOrNull()?.coerceAtMost(maxW) ?: 0f
                        val hPt = m.groupValues[2].toFloatOrNull() ?: 0f
                        val sizeCss = if (wPt > 4f && hPt > 4f) "width:${fmt1(wPt)}pt;max-width:100%;height:auto;" else m.groupValues[4]
                        "${m.groupValues[3]}style=\"$sizeCss\""
                    }
                    content = content.replace(Regex("""<!--IMG:[^>]*-->"""), "").ifEmpty { "&nbsp;" }

                    val prefix = if (isList && listSpec != null) {
                        val key = "${effNumId ?: "0"}_$effIlvl"
                        if (listSpec.fmt != "bullet" && listSpec.fmt != "none") {
                            val next = (listCounters[key]?.plus(1)) ?: listSpec.start
                            listCounters[key] = next
                            val ord = formatOrdinal(next, listSpec.fmt)
                            val marker = listSpec.lvlText.replace("%${effIlvl + 1}", ord)
                            hasAnyTab = true
                            "${esc(marker)}<span class=\"w-tab\"></span>"
                        } else {
                            hasAnyTab = true
                            "&bull;<span class=\"w-tab\"></span>"
                        }
                    } else ""

                    val tabAttrs = if (hasAnyTab) {
                        val encodedStops = activeTabStops.joinToString(",") { "${fmt1(it.posPt)}:${it.align}" }
                        " data-tabs=\"$encodedStops\" data-tabstep=\"${fmt1(defaultTabStopPt)}\""
                    } else ""

                    val pb = if ((hasPageBreak || hasSectBreak) && !inTable && isMainBody) "<div class=\"page-break\"></div>" else ""
                    return "$pb<p$tabAttrs style=\"$pStyle\">$prefix$content</p>"
                }

                fun readTableHtml(): String {
                    val colWidthsPt = ArrayList<Float>()
                    val tblBorders = HashMap<String, String>()
                    var tblStyleId: String? = null
                    var tblJc: String? = null
                    var tblWidthPct: Float? = null
                    var tblWidthPt: Float? = null
                    var tblMarTop = 2.5f; var tblMarBot = 2.5f; var tblMarLeft = 5.4f; var tblMarRight = 5.4f
                    var inTblPr = false
                    var inTblBorders = false
                    var inTblCellMar = false
                    var inTrPr = false
                    var inTcPr = false
                    var inTcBorders = false
                    var inTcMar = false
                    var depth = 1

                    val gridRows = ArrayList<ArrayList<CellSpec>>()
                    val headerRowFlags = ArrayList<Boolean>()
                    val rowHeightsPt = ArrayList<Float?>()
                    var curRow = ArrayList<CellSpec>()
                    var curRowIsHeader = false
                    var curRowHeightPt: Float? = null
                    var inRow = false
                    var inCell = false
                    var cellFill: String? = null
                    var cellColSpan = 1
                    var cellVAlign = "top"
                    var cellVMerge: String? = null
                    var cellBorderMap = HashMap<String, String>()
                    var cellWidthPt: Float? = null
                    val cellContent = StringBuilder()

                    while (depth > 0 && p.next() != XmlPullParser.END_DOCUMENT) {
                        val t = p.eventType
                        val tag = local(p.name)
                        if (t == XmlPullParser.START_TAG) {
                            depth++
                            when (tag) {
                                "tblPr" -> if (!inCell) inTblPr = true
                                "tblStyle" -> if (inTblPr && !inCell) tblStyleId = attr(p, "val")
                                "tblW" -> if (inTblPr && !inCell) {
                                    val wVal = attr(p, "w")?.toFloatOrNull()
                                    val wType = attr(p, "type")?.lowercase()
                                    if (wVal != null && wVal > 0f) {
                                        if (wType == "pct") tblWidthPct = (wVal / 50f).coerceIn(10f, 100f)
                                        else if (wType == "dxa" || wType == null) tblWidthPt = wVal / 20f
                                    }
                                }
                                "jc" -> if (inTblPr && !inCell) tblJc = mapJc(attr(p, "val"))
                                "gridCol" -> if (!inCell) attr(p, "w")?.toFloatOrNull()?.let { colWidthsPt.add(it / 20f) }
                                "tblBorders" -> if (!inCell) inTblBorders = true
                                "tblCellMar" -> if (!inCell) inTblCellMar = true
                                "trPr" -> if (inRow && !inCell) inTrPr = true
                                "tblHeader" -> if (inTrPr && parseBool(attr(p, "val"))) curRowIsHeader = true
                                "trHeight" -> if (inTrPr) attr(p, "val")?.toFloatOrNull()?.let { curRowHeightPt = it / 20f }
                                "tr" -> {
                                    inRow = true
                                    curRow = ArrayList()
                                    curRowIsHeader = false
                                    curRowHeightPt = null
                                }
                                "tc" -> {
                                    inCell = true
                                    cellFill = null; cellColSpan = 1; cellVAlign = "top"
                                    cellVMerge = null; cellBorderMap = HashMap(); cellWidthPt = null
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
                                    cellVMerge = if (attr(p, "val").equals("restart", true)) "restart" else "continue"
                                }
                                "shd" -> if (inTcPr) resolveShd(p)?.let { cellFill = it }
                                "top", "bottom", "left", "right", "insideH", "insideV" -> {
                                    if (inTblCellMar && !inTcPr && !inCell) {
                                        val wPt = attr(p, "w")?.toFloatOrNull()?.div(20f)
                                        if (wPt != null) when (tag) {
                                            "top" -> tblMarTop = wPt
                                            "bottom" -> tblMarBot = wPt
                                            "left" -> tblMarLeft = wPt
                                            "right" -> tblMarRight = wPt
                                        }
                                    } else if (!inTcMar) {
                                        val bCss = borderCss(attr(p, "val"), attr(p, "sz"), attr(p, "color"))
                                        if (inTcBorders && bCss != null) cellBorderMap[tag] = bCss
                                        else if (inTblBorders && bCss != null) tblBorders[tag] = bCss
                                    }
                                }
                                "p" -> if (inCell) {
                                    cellContent.append(readParagraphHtml(inTable = true))
                                    depth--
                                }
                                "tbl" -> if (inCell) {
                                    cellContent.append(readTableHtml())
                                    depth--
                                }
                            }
                        } else if (t == XmlPullParser.END_TAG) {
                            when (tag) {
                                "tblPr" -> if (!inCell) inTblPr = false
                                "tblBorders" -> if (!inCell) inTblBorders = false
                                "tblCellMar" -> if (!inCell) inTblCellMar = false
                                "trPr" -> if (!inCell) inTrPr = false
                                "tcMar" -> inTcMar = false
                                "tcBorders" -> inTcBorders = false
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
                                    headerRowFlags.add(curRowIsHeader)
                                    rowHeightsPt.add(curRowHeightPt)
                                    inRow = false
                                }
                            }
                            depth--
                        }
                    }

                    // Merge table-style borders beneath inline tblBorders
                    val styleBorders = tblStyleId?.let { tblStyleBorders[it] }
                    val effTblBorders = HashMap<String, String>()
                    styleBorders?.let { effTblBorders.putAll(it) }
                    effTblBorders.putAll(tblBorders)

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

                    val defaultFallbackBorder = if (effTblBorders.isEmpty() && tblStyleId?.contains("grid", true) == true) {
                        "0.5pt solid ${if (darkPaper) "#334155" else "#000000"}"
                    } else "none"
                    val isFirstRowBold = tblStyleId?.let { it in tblStyleFirstRowBold } == true
                    val firstRowFill = tblStyleId?.let { tblStyleFirstRowFill[it] }
                    val headHtml = StringBuilder()
                    val bodyHtml = StringBuilder()

                    gridRows.forEachIndexed { rIdx, row ->
                        val target = if (headerRowFlags.getOrNull(rIdx) == true && headHtml.isEmpty() || (rIdx > 0 && headerRowFlags.getOrNull(rIdx) == true && headerRowFlags.getOrNull(rIdx - 1) == true)) headHtml else bodyHtml
                        val rh = rowHeightsPt.getOrNull(rIdx)
                        val rowAttr = if (rh != null && rh > 8f) " style=\"height:${fmt1(rh)}pt;\"" else ""
                        target.append("<tr$rowAttr>")
                        row.forEachIndexed { cIdx, cell ->
                            if ((rIdx to cIdx) in skipSet) return@forEachIndexed
                            val rs = if (cell.rowSpan > 1) " rowspan=\"${cell.rowSpan}\"" else ""
                            val cs = if (cell.colSpan > 1) " colspan=\"${cell.colSpan}\"" else ""
                            val bTop = cell.borders["top"] ?: (if (rIdx == 0) effTblBorders["top"] else effTblBorders["insideH"]) ?: defaultFallbackBorder
                            val bBot = cell.borders["bottom"] ?: (if (rIdx + cell.rowSpan >= gridRows.size) effTblBorders["bottom"] else effTblBorders["insideH"]) ?: defaultFallbackBorder
                            val bLeft = cell.borders["left"] ?: (if (cIdx == 0) effTblBorders["left"] else effTblBorders["insideV"]) ?: defaultFallbackBorder
                            val bRight = cell.borders["right"] ?: (if (cIdx == row.lastIndex) effTblBorders["right"] else effTblBorders["insideV"]) ?: defaultFallbackBorder
                            val effFill = cell.fill ?: (if (rIdx == 0) firstRowFill else null)
                            val st = buildString {
                                effFill?.let { append("background-color:$it;") }
                                if (rIdx == 0 && isFirstRowBold) append("font-weight:700;")
                                append("vertical-align:${cell.vAlign};")
                                append("padding:${fmt1(tblMarTop)}pt ${fmt1(tblMarRight)}pt ${fmt1(tblMarBot)}pt ${fmt1(tblMarLeft)}pt;")
                                cell.widthPt?.let { if (it > 8f) append("width:${fmt1(it)}pt;") }
                                append("border-top:$bTop;border-bottom:$bBot;border-left:$bLeft;border-right:$bRight;")
                            }
                            target.append("<td$rs$cs style=\"$st\">${cell.html}</td>")
                        }
                        target.append("</tr>")
                    }

                    val colGroup = if (colWidthsPt.isNotEmpty()) {
                        val total = colWidthsPt.sum().coerceAtLeast(1f)
                        "<colgroup>" + colWidthsPt.joinToString("") { w ->
                            "<col style=\"width:${fmt1((w / total) * 100f)}%\"/>"
                        } + "</colgroup>"
                    } else ""
                    val thead = if (headHtml.isNotEmpty()) "<thead>$headHtml</thead>" else ""
                    val tblStyleCss = buildString {
                        when {
                            tblWidthPct != null -> append("width:${fmt1(tblWidthPct)}%;")
                            tblWidthPt != null -> append("width:${fmt1(tblWidthPt)}pt;max-width:100%;")
                        }
                        when (tblJc) {
                            "center" -> append("margin-left:auto;margin-right:auto;")
                            "right" -> append("margin-left:auto;margin-right:0;")
                        }
                    }
                    val stAttr = if (tblStyleCss.isNotEmpty()) " style=\"$tblStyleCss\"" else ""
                    return "<table class=\"doc-tbl\"$stAttr>$colGroup$thead<tbody>$bodyHtml</tbody></table>"
                }

                var skipBodyDepth = 0
                var inBodySectPr = false
                var inBodyPgBorders = false
                while (p.eventType != XmlPullParser.END_DOCUMENT) {
                    val evType = p.eventType
                    val tName = local(p.name)
                    if (evType == XmlPullParser.START_TAG) {
                        if (skipBodyDepth > 0) {
                            skipBodyDepth++
                        } else when (tName) {
                            "Fallback" -> skipBodyDepth = 1
                            "sectPr" -> if (isMainBody) inBodySectPr = true
                            "pgBorders" -> if (inBodySectPr && isMainBody) inBodyPgBorders = true
                            "top", "bottom", "left", "right" -> if (inBodyPgBorders && isMainBody) {
                                borderCss(attr(p, "val"), attr(p, "sz"), attr(p, "color"))?.let {
                                    pageBorders[tName] = it
                                }
                            }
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
                            "headerReference" -> if (isMainBody) {
                                val rType = attr(p, "type")?.lowercase()
                                if (headerRid == null || rType == "default") headerRid = attr(p, "id")
                            }
                            "footerReference" -> if (isMainBody) {
                                val rType = attr(p, "type")?.lowercase()
                                if (footerRid == null || rType == "default") footerRid = attr(p, "id")
                            }
                            "p" -> out.append(readParagraphHtml(inTable = false))
                            "tbl" -> out.append(readTableHtml())
                        }
                    } else if (evType == XmlPullParser.END_TAG) {
                        if (skipBodyDepth > 0) skipBodyDepth--
                        else when (tName) {
                            "pgBorders" -> inBodyPgBorders = false
                            "sectPr" -> inBodySectPr = false
                        }
                    }
                    p.next()
                }
                val pageBorderCss = buildString {
                    pageBorders["top"]?.let { append("border-top:$it;") }
                    pageBorders["bottom"]?.let { append("border-bottom:$it;") }
                    pageBorders["left"]?.let { append("border-left:$it;") }
                    pageBorders["right"]?.let { append("border-right:$it;") }
                }
                if (pageBorderCss.isNotEmpty()) {
                    out.insert(0, "<!--PGBDR:$pageBorderCss-->")
                }
                return Triple(out.toString(), metrics, headerRid to footerRid)
            }

            val docXml = zipText(zip, "word/document.xml") ?: return simpleMessage("Empty Word document", darkPaper)
            val (rawMainBody, metrics, hfRids) = renderXmlStream(docXml, isMainBody = true)
            val pgBdrMatch = Regex("""^<!--PGBDR:([^>]*)-->""").find(rawMainBody)
            val pageBorderCss = pgBdrMatch?.groupValues?.get(1).orEmpty()
            val mainBody = if (pgBdrMatch != null) rawMainBody.removePrefix(pgBdrMatch.value) else rawMainBody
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

            return DesktopHtmlPage(
                name = "Document",
                html = buildPagedHtml(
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
                    singlePage = singlePage,
                    pageBorderCss = pageBorderCss
                )
            )
        }
    }

    fun renderModel(
        doc: DocDocument,
        darkPaper: Boolean,
        singlePage: Boolean
    ): DesktopHtmlPage {
        val pageWpt = doc.pageSetup.customPageWidthPt?.takeIf { it > 0f }
            ?: if (doc.pageSetup.isLandscape) 841.9f else 595.3f
        val pageHpt = doc.pageSetup.customPageHeightPt?.takeIf { it > 0f }
            ?: if (doc.pageSetup.isLandscape) 595.3f else 841.9f
        val defaultMarginPt = doc.pageSetup.margin.dpValue.toFloat() * 1.28f
        val mTop = doc.pageSetup.customMarginTopDp?.takeIf { it > 0f }?.div(0.78f) ?: defaultMarginPt
        val mBot = doc.pageSetup.customMarginBottomDp?.takeIf { it > 0f }?.div(0.78f) ?: defaultMarginPt
        val mLeft = doc.pageSetup.customMarginLeftDp?.takeIf { it > 0f }?.div(0.78f) ?: defaultMarginPt
        val mRight = doc.pageSetup.customMarginRightDp?.takeIf { it > 0f }?.div(0.78f) ?: defaultMarginPt

        val hdr = if (doc.pageSetup.headerText.isNotBlank()) "<div class=\"hdr\">${esc(doc.pageSetup.headerText)}</div>" else ""
        val body = buildString {
            doc.blocks.forEach { b -> append(renderModelBlock(b, darkPaper)) }
        }
        val ftr = if (doc.pageSetup.footerText.isNotBlank()) "<div class=\"ftr\">${esc(doc.pageSetup.footerText)}</div>" else ""

        return DesktopHtmlPage(
            name = "Document",
            html = buildPagedHtml(hdr, body, ftr, pageWpt, pageHpt, mTop, mBot, mLeft, mRight, darkPaper, singlePage)
        )
    }

    private fun renderModelBlock(b: DocBlock, dark: Boolean): String {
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
        val leftPt = (st.indentLevel * 18f) + (st.leftIndentDp / 0.78f)
        val rightPt = st.rightIndentDp / 0.78f
        val firstLinePt = st.firstLineIndentDp.toFloat() / 0.78f
        val pCss = buildString {
            append("text-align:$align;")
            if (st.fontFamily.isNotBlank()) {
                val cssFam = when {
                    st.fontFamily.equals("Merriweather", true) -> "Times New Roman"
                    st.fontFamily.equals("JetBrains", true) -> "Consolas"
                    else -> "Calibri"
                }
                append("font-family:'$cssFam',sans-serif;")
            }
            append("font-size:${fmt1(st.fontSizeSp)}pt;")
            if (st.bold) append("font-weight:700;")
            if (st.italic) append("font-style:italic;")
            val dec = ArrayList<String>(2)
            if (st.underline) dec.add("underline")
            if (st.strikethrough) dec.add("line-through")
            if (dec.isNotEmpty()) append("text-decoration:${dec.joinToString(" ")};")
            textColor?.let { append("color:$it;") }
            safeHex(st.highlightColorHex)?.let { append("background-color:$it;") }
            append("margin-top:${fmt1(st.spaceBeforeDp / 0.78f)}pt;")
            append("margin-bottom:${fmt1(st.spaceAfterDp / 0.78f)}pt;")
            if (leftPt > 0f) append("margin-left:${fmt1(leftPt)}pt;")
            if (rightPt > 0f) append("margin-right:${fmt1(rightPt)}pt;")
            if (firstLinePt != 0f) append("text-indent:${fmt1(firstLinePt)}pt;")
            append("line-height:${fmt2(st.lineSpacing)};")
            if (st.paragraphBorder) append("border:0.75pt solid ${if (dark) "#475569" else "#94A3B8"};padding:4pt 6pt;")
        }

        val hasTab = '\t' in b.text
        val richHtml = renderBlockSpansHtml(b, dark)
        val tabStopsAttr = if (firstLinePt < 0f && leftPt > 0f) fmt1(leftPt) + ":left" else ""
        val tabAttr = if (hasTab) " data-tabs=\"$tabStopsAttr\" data-tabstep=\"36.0\"" else ""

        return when (b.type) {
            DocBlockType.DIVIDER -> "<hr style=\"border:none;border-top:1px solid ${if (dark) "#475569" else "#CBD5E1"};margin:8pt 0;\"/>"
            DocBlockType.PAGE_BREAK -> "<div class=\"page-break\"></div>"
            DocBlockType.TABLE -> {
                val tb = StringBuilder("<table class=\"doc-tbl\">")
                b.tableRows.forEachIndexed { rIdx, row ->
                    tb.append("<tr>")
                    row.forEach { cell ->
                        val tag = if (rIdx == 0 && b.tableHeaderStyled) "th" else "td"
                        tb.append("<$tag style=\"border:0.5pt solid ${if (dark) "#475569" else "#CBD5E1"};padding:3pt 5pt;\">${esc(cell).ifEmpty { "&nbsp;" }}</$tag>")
                    }
                    tb.append("</tr>")
                }
                tb.append("</table>")
                tb.toString()
            }
            DocBlockType.TITLE -> "<h1$tabAttr style=\"$pCss font-size:22pt;\">$richHtml</h1>"
            DocBlockType.HEADING_1 -> "<h1$tabAttr style=\"$pCss\">$richHtml</h1>"
            DocBlockType.HEADING_2 -> "<h2$tabAttr style=\"$pCss\">$richHtml</h2>"
            DocBlockType.HEADING_3 -> "<h3$tabAttr style=\"$pCss\">$richHtml</h3>"
            DocBlockType.BULLET -> "<p$tabAttr style=\"$pCss\">&bull;&nbsp;$richHtml</p>"
            DocBlockType.NUMBERED -> "<p$tabAttr style=\"$pCss\">&#8226;&nbsp;$richHtml</p>"
            DocBlockType.CHECKLIST -> "<p$tabAttr style=\"$pCss\">${if (b.checked) "&#9745;" else "&#9744;"}&nbsp;$richHtml</p>"
            DocBlockType.QUOTE -> "<blockquote$tabAttr style=\"$pCss border-left:3px solid #3B82F6;padding-left:10pt;opacity:0.9;\">$richHtml</blockquote>"
            DocBlockType.CALLOUT -> "<div style=\"$pCss padding:8pt 10pt;border-radius:6pt;background:${if (dark) "#1E293B" else "#EFF6FF"};border-left:3px solid #2563EB;\">$richHtml</div>"
            DocBlockType.CODE_BLOCK -> "<pre style=\"padding:8pt;border-radius:6pt;background:${if (dark) "#0B1120" else "#F1F5F9"};font-family:'Consolas',monospace;font-size:10pt;overflow-x:auto;\">$richHtml</pre>"
            DocBlockType.TEXT_BOX -> "<div$tabAttr class=\"doc-txbx\" style=\"$pCss\">${richHtml.ifEmpty { "&nbsp;" }}</div>"
            DocBlockType.IMAGE -> {
                val imgUri = b.imageUri?.takeIf { it.isNotBlank() }
                val imgTag = if (imgUri != null) {
                    "<img src=\"${esc(imgUri)}\" alt=\"${esc(b.text.ifBlank { "Embedded image" })}\" style=\"max-width:100%;height:auto;border-radius:4pt;display:block;margin:0 auto 4pt auto;\"/>"
                } else ""
                val captionHtml = if (b.text.isNotBlank()) "<div style=\"$pCss font-size:9.5pt;color:${if (dark) "#94A3B8" else "#64748B"};\">$richHtml</div>" else ""
                "<div style=\"margin:6pt 0;text-align:center;\">$imgTag$captionHtml</div>"
            }
            DocBlockType.SIGNATURE -> "<div$tabAttr style=\"$pCss border-top:1px solid ${if (dark) "#94A3B8" else "#475569"};padding-top:4pt;display:inline-block;min-width:180pt;\">${richHtml.ifEmpty { "Signature" }}</div>"
            else -> "<p$tabAttr style=\"$pCss\">${richHtml.ifEmpty { "&nbsp;" }}</p>"
        }
    }

    private fun renderBlockSpansHtml(b: DocBlock, dark: Boolean): String {
        val raw = b.text
        if (raw.isEmpty()) return "&nbsp;"
        if (b.inlineSpans.isEmpty()) return escWithTabsAndBreaks(raw)

        // Collect all split boundaries across spans
        val cuts = sortedSetOf(0, raw.length)
        b.inlineSpans.forEach { sp ->
            cuts.add(sp.start.coerceIn(0, raw.length))
            cuts.add(sp.end.coerceIn(0, raw.length))
        }
        val pts = cuts.toList()
        val out = StringBuilder()
        for (i in 0 until pts.lastIndex) {
            val s = pts[i]
            val e = pts[i + 1]
            if (s >= e) continue
            val seg = escWithTabsAndBreaks(raw.substring(s, e))
            val active = b.inlineSpans.filter { it.start <= s && it.end >= e }
            if (active.isEmpty()) {
                out.append(seg)
            } else {
                val css = buildString {
                    active.forEach { sp ->
                        when (sp.bold) { true -> append("font-weight:700;"); false -> append("font-weight:400;"); null -> Unit }
                        when (sp.italic) { true -> append("font-style:italic;"); false -> append("font-style:normal;"); null -> Unit }
                        if (sp.underline == true) append("text-decoration:underline;")
                        if (sp.strikethrough == true) append("text-decoration:line-through;")
                        safeHex(sp.textColorHex)?.let { c ->
                            val ad = if (dark && (c.equals("#000000", true) || c.equals("#111111", true))) "#F1F5F9" else c
                            append("color:$ad;")
                        }
                        safeHex(sp.highlightColorHex)?.let { append("background-color:$it;") }
                        sp.fontSizeSp?.let { append("font-size:${fmt1(it)}pt;") }
                        if (sp.superscript == true) append("vertical-align:super;font-size:0.75em;")
                        if (sp.subscript == true) append("vertical-align:sub;font-size:0.75em;")
                    }
                }
                if (css.isNotEmpty()) out.append("<span style=\"$css\">$seg</span>") else out.append(seg)
            }
        }
        return out.toString()
    }

    private fun escWithTabsAndBreaks(s: String): String {
        val clean = sanitizeWordText(s)
        return buildString(clean.length) {
            for (ch in clean) when (ch) {
                '\t' -> append("<span class=\"w-tab\"></span>")
                '\n' -> append("<br/>")
                else -> appendEscChar(ch)
            }
        }
    }

    private fun buildPagedHtml(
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
        singlePage: Boolean,
        pageBorderCss: String = ""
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
            <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no"/>
            <style>
              @font-face{font-family:'Calibri';src:url('https://shree.local/font/carlito.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Carlito';src:url('https://shree.local/font/carlito.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Aptos';src:url('https://shree.local/font/carlito.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Segoe UI';src:url('https://shree.local/font/carlito.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Cambria';src:url('https://shree.local/font/caladea.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Georgia';src:url('https://shree.local/font/caladea.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Arial';src:url('https://shree.local/font/arimo.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Helvetica';src:url('https://shree.local/font/arimo.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Times New Roman';src:url('https://shree.local/font/tinos.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Open Sans';src:url('https://shree.local/font/open_sans.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Roboto';src:url('https://shree.local/font/roboto.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Lato';src:url('https://shree.local/font/lato.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Jakarta';src:url('https://shree.local/font/plus_jakarta_sans.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Merriweather';src:url('https://shree.local/font/merriweather.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'Consolas';src:url('https://shree.local/font/jetbrains_mono.ttf') format('truetype');font-weight:400;font-style:normal;}
              @font-face{font-family:'JetBrains Mono';src:url('https://shree.local/font/jetbrains_mono.ttf') format('truetype');font-weight:400;font-style:normal;}

              *{box-sizing:border-box;-webkit-text-size-adjust:none;text-size-adjust:none;}
              html,body{
                margin:0;padding:0;
                background:$deskBg;color:$ink;
                font-family:'Calibri','Carlito',sans-serif;
                font-size:11pt;
                overflow-x:auto;
              }
              #desk-viewport{
                width:100%;
                padding:10px 6px 40px 6px;
                display:flex;
                justify-content:center;
              }
              #desk-scale-wrap{
                position:relative;
                overflow:visible;
              }
              #doc-desk{
                width:${pageWidthInt}pt;
                transform-origin:top left;
              }
              .doc-page-card{
                width:${pageWidthInt}pt;
                min-height:${pageHeightInt}pt;
                background:$paperBg;
                color:$ink;
                box-shadow:$shadow;
                border-radius:2px;
                position:relative;
                display:flex;
                flex-direction:column;
                justify-content:space-between;
                $pageBorderCss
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
              .doc-page-gap{height:18px;background:transparent;}
              .doc-txbx{border:0.8pt solid $borderCol;padding:6pt 9pt;margin:4pt 0;border-radius:2pt;background:${if (darkPaper) "#192030" else "#F8FAFC"};}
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
            <div id="desk-viewport">
              <div id="desk-scale-wrap">
                <div id="doc-desk">
                  <div class="doc-page-card" id="source-page">
                    <div class="doc-page-content" id="source-content">$headerHtml$body$footerHtml</div>
                  </div>
                </div>
              </div>
            </div>
            <script>
              (function(){
                var curPct = 100;
                var pageWpt = $pageWpt;
                var contentWpt = ${(pageWpt - mLeftPt - mRightPt).coerceAtLeast(120f)};
                var pageWpx = pageWpt * 1.3333333;
                var usableHpx = ${fmt1(usableBodyHpt)} * 1.3333333;
                var singlePageMode = $singlePage;
                var headerTpl = ${jsQuote(headerHtml)};
                var footerTpl = ${jsQuote(footerHtml)};

                function solveTabs(container){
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
                    for (var j = 0; j < tabs.length; j++) tabs[j].style.width = '0.5pt';

                    for (var j = 0; j < tabs.length; j++){
                      var tb = tabs[j];
                      var curXPt = (tb.getBoundingClientRect().left - originX) * 0.75;
                      if (curXPt < 0) curXPt = 0;
                      var chosen = null;
                      for (var s = 0; s < stops.length; s++){
                        if (stops[s].pos > curXPt + 0.8){ chosen = stops[s]; break; }
                      }
                      if (!chosen){
                        var nextPos = Math.ceil((curXPt + 1.0) / tabStep) * tabStep;
                        chosen = { pos: nextPos, align: 'left' };
                      }
                      var wPt = chosen.pos - curXPt;
                      if (chosen.align === 'center' || chosen.align === 'right' || chosen.align === 'decimal'){
                        // Measure segment only up to next tab OR next <br> on the same line
                        var range = document.createRange();
                        range.setStartAfter(tb);
                        var endNode = (j + 1 < tabs.length) ? tabs[j + 1] : null;
                        // Scan siblings after tb inside p for any <br> before endNode
                        var walk = tb;
                        var brStop = null;
                        while (walk && walk !== p && !brStop){
                          var sib = walk.nextSibling;
                          while (sib){
                            if (sib === endNode) break;
                            if (sib.nodeType === 1){
                              if (sib.tagName === 'BR'){ brStop = sib; break; }
                              if (sib.querySelector){
                                var innerBr = sib.querySelector('br');
                                if (innerBr){ brStop = innerBr; break; }
                                if (endNode && sib.contains && sib.contains(endNode)) break;
                              }
                            }
                            sib = sib.nextSibling;
                          }
                          if (sib === endNode) break;
                          walk = walk.parentNode;
                        }
                        if (brStop){ range.setEndBefore(brStop); }
                        else if (endNode){ range.setEndBefore(endNode); }
                        else if (p.lastChild){ range.setEndAfter(p.lastChild); }
                        var segWpt = (range.getBoundingClientRect().width || 0) * 0.75;
                        if (chosen.align === 'center') wPt = (chosen.pos - segWpt * 0.5) - curXPt;
                        else wPt = (chosen.pos - segWpt) - curXPt;
                      }
                      if (wPt < 2) wPt = 2;
                      var maxLine = contentWpt - curXPt - 2;
                      if (maxLine > 16 && wPt > maxLine) wPt = maxLine;
                      tb.style.width = wPt.toFixed(2) + 'pt';
                    }
                  }
                }

                function makePageCard(){
                  var card = document.createElement('div');
                  card.className = 'doc-page-card';
                  var c = document.createElement('div');
                  c.className = 'doc-page-content';
                  card.appendChild(c);
                  return { card: card, content: c };
                }

                function splitTableInto(tbl, pages, curHRef){
                  var thead = tbl.querySelector('thead');
                  var tbody = tbl.querySelector('tbody') || tbl;
                  var rows = Array.prototype.slice.call(tbody.children).filter(function(r){ return r.tagName === 'TR'; });
                  if (rows.length <= 1){
                    var st0 = getComputedStyle(tbl);
                    var h0 = tbl.offsetHeight + (parseFloat(st0.marginTop) || 0) + (parseFloat(st0.marginBottom) || 0);
                    if (pages[pages.length - 1].length > 0 && curHRef.v + h0 > usableHpx){
                      pages.push([]);
                      curHRef.v = 0;
                    }
                    pages[pages.length - 1].push(tbl);
                    curHRef.v += h0;
                    return;
                  }
                  var colgroup = tbl.querySelector('colgroup');
                  function cloneTableShell(){
                    var nt = document.createElement('table');
                    nt.className = tbl.className;
                    if (colgroup) nt.appendChild(colgroup.cloneNode(true));
                    if (thead) nt.appendChild(thead.cloneNode(true));
                    var nb = document.createElement('tbody');
                    nt.appendChild(nb);
                    return { t: nt, b: nb };
                  }
                  var headH = thead ? thead.offsetHeight : 0;
                  var cur = cloneTableShell();
                  if (pages[pages.length - 1].length > 0 && curHRef.v + headH + rows[0].offsetHeight + 8 > usableHpx){
                    pages.push([]);
                    curHRef.v = 0;
                  }
                  curHRef.v += headH + 8;
                  for (var r = 0; r < rows.length; r++){
                    var tr = rows[r];
                    var rh = tr.offsetHeight || 20;
                    if (cur.b.children.length > 0 && curHRef.v + rh > usableHpx){
                      pages[pages.length - 1].push(cur.t);
                      pages.push([]);
                      cur = cloneTableShell();
                      curHRef.v = headH + 8;
                    }
                    cur.b.appendChild(tr);
                    curHRef.v += rh;
                  }
                  if (cur.b.children.length > 0){
                    pages[pages.length - 1].push(cur.t);
                  }
                }

                function paginatePages(){
                  var desk = document.getElementById('doc-desk');
                  var srcContent = document.getElementById('source-content');
                  if (!desk || !srcContent) return;

                  // Measure & solve at true 1:1 scale
                  desk.style.transform = 'none';
                  solveTabs(srcContent);

                  if (singlePageMode){
                    try {
                      if (window.ShreeDeskBridge && window.ShreeDeskBridge.onDocMetrics) window.ShreeDeskBridge.onDocMetrics(1);
                    } catch(e){}
                    return;
                  }

                  var children = Array.prototype.slice.call(srcContent.children);
                  if (children.length === 0) return;

                  var chromeH = 0;
                  var hdrEl = srcContent.querySelector('.hdr');
                  var ftrEl = srcContent.querySelector('.ftr');
                  if (hdrEl) chromeH += hdrEl.offsetHeight + 12;
                  if (ftrEl) chromeH += ftrEl.offsetHeight + 12;
                  var effUsableHpx = Math.max(160, usableHpx - chromeH);

                  var pages = [[]];
                  var curHRef = { v: 0 };

                  for (var i = 0; i < children.length; i++){
                    var el = children[i];
                    if (el.classList.contains('hdr') || el.classList.contains('ftr')) continue;
                    if (el.classList.contains('page-break')){
                      if (pages[pages.length - 1].length > 0){
                        pages.push([]);
                        curHRef.v = 0;
                      }
                      continue;
                    }
                    if (el.tagName === 'TABLE'){
                      splitTableInto(el, pages, curHRef);
                      continue;
                    }
                    var st = getComputedStyle(el);
                    var elH = el.offsetHeight + (parseFloat(st.marginTop) || 0) + (parseFloat(st.marginBottom) || 0);
                    if (pages[pages.length - 1].length > 0 && curHRef.v + elH > effUsableHpx){
                      pages.push([]);
                      curHRef.v = 0;
                    }
                    pages[pages.length - 1].push(el);
                    curHRef.v += elH;
                  }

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
                    solveTabs(built.content);
                  }

                  try {
                    if (window.ShreeDeskBridge && window.ShreeDeskBridge.onDocMetrics){
                      window.ShreeDeskBridge.onDocMetrics(total);
                    }
                  } catch(e){}
                }

                function applyViewportScale(){
                  var desk = document.getElementById('doc-desk');
                  var wrap = document.getElementById('desk-scale-wrap');
                  var vp = document.getElementById('desk-viewport');
                  if (!desk || !wrap || !vp) return;
                  var availW = Math.max(240, window.innerWidth - 16);
                  var fit = Math.min(1.25, Math.max(0.28, availW / pageWpx));
                  var s = fit * (curPct / 100.0);
                  desk.style.transform = 'scale(' + s.toFixed(4) + ')';
                  var rawH = desk.scrollHeight || desk.offsetHeight || 1122;
                  wrap.style.width = Math.ceil(pageWpx * s) + 'px';
                  wrap.style.height = Math.ceil(rawH * s) + 'px';
                  vp.style.justifyContent = (pageWpx * s <= availW) ? 'center' : 'flex-start';
                }

                window.__setDeskZoom = function(p){
                  curPct = Math.max(50, Math.min(260, p || 100));
                  applyViewportScale();
                };

                function boot(){
                  paginatePages();
                  applyViewportScale();
                }

                if (document.fonts && document.fonts.ready){
                  document.fonts.ready.then(boot, boot);
                } else {
                  boot();
                }
                window.addEventListener('resize', applyViewportScale);
              })();
            </script></body></html>
        """.trimIndent()
    }

    private fun simpleMessage(msg: String, dark: Boolean): DesktopHtmlPage {
        val bg = if (dark) "#0B0E14" else "#DFE4EC"
        val pbg = if (dark) "#141821" else "#FFFFFF"
        val ink = if (dark) "#E2E8F0" else "#0F172A"
        val h = "<!DOCTYPE html><html><body style=\"background:$bg;margin:0;padding:24px;\"><div style=\"max-width:595pt;margin:0 auto;background:$pbg;color:$ink;padding:48pt;border-radius:3px;font-family:'Calibri',sans-serif;\">${esc(msg)}</div></body></html>"
        return DesktopHtmlPage("Document", h)
    }

    private fun newParser(xml: String): XmlPullParser {
        val f = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        return f.newPullParser().apply { setInput(StringReader(xml)) }
    }

    private fun zipText(zip: ZipFile, path: String): String? {
        val entry = zip.getEntry(path) ?: return null
        return zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun local(tag: String?): String = tag?.substringAfter(':') ?: ""

    private fun attr(p: XmlPullParser, localName: String): String? {
        for (i in 0 until p.attributeCount) {
            val n = p.getAttributeName(i)
            if (n == localName || n.endsWith(":$localName")) return p.getAttributeValue(i)
        }
        return null
    }

    private fun parseBool(raw: String?): Boolean {
        if (raw == null) return true
        return raw != "0" && !raw.equals("false", true) && !raw.equals("none", true) && !raw.equals("off", true)
    }

    private fun safeHex(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val c = raw.removePrefix("#").trim()
        if (c.equals("auto", true) || c.equals("transparent", true)) return null
        return if (c.length == 6 && c.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) "#$c" else null
    }

    private fun applyTintShade(hex: String, tintHex: String?, shadeHex: String?): String {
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
        return String.format(java.util.Locale.US, "#%02X%02X%02X", r, g, b)
    }

    private fun highlightToHex(name: String?): String? = when (name?.lowercase()) {
        "yellow" -> "#FEF08A"
        "green" -> "#BBF7D0"
        "cyan" -> "#A5F3FC"
        "magenta" -> "#F5D0FE"
        "blue" -> "#BFDBFE"
        "red" -> "#FECACA"
        "lightgray", "lightGray" -> "#E2E8F0"
        "darkgray", "darkGray" -> "#CBD5E1"
        "black" -> "#0F172A"
        else -> null
    }

    private fun mapJc(raw: String?): String = when (raw?.lowercase()) {
        "center" -> "center"
        "right", "end" -> "right"
        "both", "distribute" -> "justify"
        else -> "left"
    }

    private fun mergeTabs(base: List<WordTabStop>, over: List<WordTabStop>): List<WordTabStop> {
        if (over.isEmpty()) return base
        val map = LinkedHashMap<Int, WordTabStop>()
        base.forEach { t -> if (!t.isClear) map[(t.posPt * 10).roundToInt()] = t }
        over.forEach { t ->
            val key = (t.posPt * 10).roundToInt()
            if (t.isClear) map.remove(key) else map[key] = t
        }
        return map.values.sortedBy { it.posPt }
    }

    private fun mimeForImage(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> "image/png"
    }

    private fun formatOrdinal(n: Int, fmt: String): String = when (fmt) {
        "lowerLetter" -> ('a' + ((n - 1) % 26)).toString()
        "upperLetter" -> ('A' + ((n - 1) % 26)).toString()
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

    // Normalize UTF-8/Latin-1 NBSP mojibake (Â) and Wingdings/Symbol PUA codepoints
    internal fun sanitizeWordText(raw: String): String {
        if (raw.isEmpty()) return raw
        val noMojibake = raw
            .replace("\u00C2\u00A0", "\u00A0")
            .replace("\u00C2 ", " ")
            .replace("\u00C2\t", "\t")
        return buildString(noMojibake.length) {
            for (i in noMojibake.indices) {
                val ch = noMojibake[i]
                when {
                    ch == '\u00C2' -> {
                        val next = noMojibake.getOrNull(i + 1)
                        if (next != null && !next.isLetterOrDigit()) Unit else append(ch)
                    }
                    ch in '\uF000'..'\uF0FF' -> append(mapPuaChar(ch.code))
                    else -> append(ch)
                }
            }
        }
    }

    // Map OOXML <w:sym w:char="..."/> hex codepoints to crisp Unicode equivalents
    internal fun mapSymbolGlyph(charHex: String?, @Suppress("UNUSED_PARAMETER") fontName: String?): String {
        val code = charHex?.trim()?.toIntOrNull(16) ?: return "•"
        return if (code in 0xF000..0xF0FF) mapPuaChar(code).toString()
        else if (code >= 0x20) code.toChar().toString()
        else "•"
    }

    private fun mapPuaChar(code: Int): Char = when (code and 0xFF) {
        0xB7, 0x9F, 0xA8 -> '•'
        0xA7, 0x6E -> '▪'
        0x6F -> '□'
        0x76 -> '❖'
        0xD8, 0xE8 -> '➢'
        0xFC -> '✓'
        0xFE -> '☑'
        0xFB -> '✗'
        0x2D -> '-'
        0x20 -> ' '
        0xE0 -> '→'
        else -> '•'
    }

    private fun esc(s: String): String = buildString(s.length) {
        for (ch in s) appendEscChar(ch)
    }

    private fun StringBuilder.appendEscChar(ch: Char) {
        when (ch) {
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

    private fun fmt1(v: Float): String = String.format(java.util.Locale.US, "%.1f", v)
    private fun fmt2(v: Float): String = String.format(java.util.Locale.US, "%.2f", v)
}
