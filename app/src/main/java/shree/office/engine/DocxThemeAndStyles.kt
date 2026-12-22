package shree.office.engine

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import shree.office.model.HorizontalAlign
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale
import kotlin.math.roundToInt

// Shared OOXML ECMA-376 theme, style-inheritance, numbering, font, and color resolution
// for DocxModelImporter. Pure Kotlin (no Android framework dependencies) so it runs in JVM unit tests.
internal object DocxThemeAndStyles {

    internal var parserProvider: (ByteArray) -> XmlPullParser = { bytes ->
        XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }.newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
    }

    internal var streamParserProvider: (InputStream) -> XmlPullParser = { input ->
        XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }.newPullParser().apply {
            setInput(input, "UTF-8")
        }
    }

    fun newParser(bytes: ByteArray): XmlPullParser = parserProvider(bytes)

    fun newStreamParser(input: InputStream): XmlPullParser = streamParserProvider(input)

    fun localName(raw: String?): String = raw?.substringAfter(':') ?: ""

    fun attr(p: XmlPullParser, name: String): String? {
        for (i in 0 until p.attributeCount) {
            val an = p.getAttributeName(i)
            if (an == name || an.substringAfter(':') == name) {
                return p.getAttributeValue(i)
            }
        }
        return null
    }

    fun parseOoxmlBool(raw: String?): Boolean {
        if (raw == null) return true
        val v = raw.trim().lowercase(Locale.US)
        return v != "0" && v != "false" && v != "off" && v != "none"
    }

    // Converts OOXML twips (1/20 pt) into logical dp used by DocsPageLayoutEngine (ptToDp = 0.78)
    fun twipsToDp(twips: Float): Float = (twips / 20f) * 0.78f

    fun normalizeHex6(raw: String?): String? {
        val clean = raw?.trim()?.removePrefix("#").orEmpty()
        if (clean.equals("auto", true) || clean.equals("transparent", true) || clean.isEmpty()) return null
        return when (clean.length) {
            6 -> if (clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) "#${clean.uppercase(Locale.US)}" else null
            8 -> if (clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) "#${clean.substring(2).uppercase(Locale.US)}" else null
            3 -> if (clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                val c = clean.uppercase(Locale.US)
                "#${c[0]}${c[0]}${c[1]}${c[1]}${c[2]}${c[2]}"
            } else null
            else -> null
        }
    }

    // Exact OOXML themeTint / themeShade blending against #RRGGBB theme base color
    fun applyTintShade(baseHex: String, tintHex: String?, shadeHex: String?): String {
        val clean = normalizeHex6(baseHex)?.removePrefix("#") ?: return baseHex
        var r = clean.substring(0, 2).toIntOrNull(16) ?: return baseHex
        var g = clean.substring(2, 4).toIntOrNull(16) ?: return baseHex
        var b = clean.substring(4, 6).toIntOrNull(16) ?: return baseHex

        val tint = tintHex?.trim()?.toIntOrNull(16)?.takeIf { it in 0..255 }
        val shade = shadeHex?.trim()?.toIntOrNull(16)?.takeIf { it in 0..255 }
        if (tint != null && tint < 255) {
            val f = tint / 255.0
            r = (r * f + 255.0 * (1.0 - f)).roundToInt().coerceIn(0, 255)
            g = (g * f + 255.0 * (1.0 - f)).roundToInt().coerceIn(0, 255)
            b = (b * f + 255.0 * (1.0 - f)).roundToInt().coerceIn(0, 255)
        } else if (shade != null && shade < 255) {
            val f = shade / 255.0
            r = (r * f).roundToInt().coerceIn(0, 255)
            g = (g * f).roundToInt().coerceIn(0, 255)
            b = (b * f).roundToInt().coerceIn(0, 255)
        }
        return String.format(Locale.US, "#%02X%02X%02X", r, g, b)
    }

    // Maps any desktop Word font name directly to one of our bundled metric-matched font keys
    fun mapWordFontFamily(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val n = raw.trim().lowercase(Locale.US)
        return when {
            "calibri" in n || "carlito" in n || "aptos" in n || "segoe" in n -> "Calibri"
            "cambria" in n || "caladea" in n || "georgia" in n || "garamond" in n || "palatino" in n || "book antiqua" in n -> "Cambria"
            "times" in n || "tinos" in n -> "Times New Roman"
            "merriweather" in n -> "Merriweather"
            "consolas" in n || "courier" in n || "lucida console" in n || "jetbrains" in n || "mono" in n -> "JetBrains Mono"
            "open sans" in n -> "Open Sans"
            "roboto" in n -> "Roboto"
            "lato" in n -> "Lato"
            "jakarta" in n -> "Jakarta"
            "arial" in n || "arimo" in n || "helvetica" in n || "tahoma" in n || "verdana" in n || "trebuchet" in n -> "Arial"
            else -> "Calibri"
        }
    }

    fun mapWordHighlight(raw: String?): String? = when (raw?.trim()?.lowercase(Locale.US)) {
        "yellow" -> "#FEF08A"
        "green", "brightgreen" -> "#BBF7D0"
        "cyan", "turquoise" -> "#A5F3FC"
        "magenta", "pink" -> "#FBCFE8"
        "blue" -> "#BFDBFE"
        "red" -> "#FECACA"
        "darkblue" -> "#93C5FD"
        "darkcyan" -> "#67E8F9"
        "darkgreen" -> "#86EFAC"
        "darkmagenta" -> "#F0ABFC"
        "darkred" -> "#FCA5A5"
        "darkyellow" -> "#FDE047"
        "lightgray" -> "#E2E8F0"
        "darkgray" -> "#CBD5E1"
        "black" -> "#0F172A"
        else -> null
    }

    fun mapAlignment(raw: String?): HorizontalAlign = when (raw?.trim()?.lowercase(Locale.US)) {
        "center" -> HorizontalAlign.CENTER
        "right", "end" -> HorizontalAlign.RIGHT
        "both", "justify", "distribute" -> HorizontalAlign.JUSTIFY
        else -> HorizontalAlign.LEFT
    }

    // Normalizes UTF-8/Latin-1 NBSP mojibake (Â), removes control chars, and maps Wingdings/Symbol PUA glyphs
    fun cleanWordText(raw: String): String {
        if (raw.isEmpty()) return raw
        val fixed = raw
            .replace("\u00C2\u00A0", "\u00A0")
            .replace("\u00C2 ", " ")
            .replace("\u00C2\t", "\t")
        return buildString(fixed.length) {
            for (i in fixed.indices) {
                val ch = fixed[i]
                when {
                    ch == '\u0007' || ch == '\u000B' || ch == '\u000C' || ch == '\u0000' -> Unit
                    ch == '\u00C2' -> {
                        val next = fixed.getOrNull(i + 1)
                        if (next != null && !next.isLetterOrDigit()) Unit else append(ch)
                    }
                    ch in '\uF000'..'\uF0FF' -> append(mapWordPuaChar(ch.code))
                    else -> append(ch)
                }
            }
        }
    }

    fun mapWordSymbolGlyph(charHex: String?): String {
        val code = charHex?.trim()?.toIntOrNull(16) ?: return "•"
        return when {
            code in 0xF000..0xF0FF -> mapWordPuaChar(code).toString()
            code >= 0x20 -> code.toChar().toString()
            else -> "•"
        }
    }

    fun mapWordPuaChar(code: Int): Char = when (code and 0xFF) {
        0xB7, 0x9F, 0xA8, 0x6C -> '•'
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
        0x77 -> '◆'
        0xA1 -> '○'
        else -> '•'
    }

    // Detects repeated keyboard-mash texture patterns (e.g. cover-page background textures)
    // WITHOUT inventing fake watermarks.
    fun isDecorativeTextureText(text: String): Boolean {
        val clean = text.filter { it.isLetter() }.lowercase(Locale.US)
        if (clean.length < 25) return false
        val keyboardRows = listOf("qwerty", "asdfgh", "zxcvbn", "yuiop", "ghjkl", "cvbnm")
        val rowHits = keyboardRows.count { clean.contains(it) }
        val qwertyCount = clean.windowed(6, 1).count { it == "qwerty" }
        return rowHits >= 2 || qwertyCount >= 2 || (clean.length >= 40 && clean.contains("qwertyuiop"))
    }

    data class BorderEdge(val colorHex: String = "#94A3B8", val widthDp: Float = 0.6f, val isNone: Boolean = false) {
        fun encode(): String = if (isNone) "none" else "$colorHex|${String.format(Locale.US, "%.2f", widthDp)}"
    }

    data class RunProps(
        val bold: Boolean? = null,
        val italic: Boolean? = null,
        val underline: Boolean? = null,
        val strikethrough: Boolean? = null,
        val allCaps: Boolean? = null,
        val vanish: Boolean? = null,
        val fontSizePt: Float? = null,
        val fontFamily: String? = null,
        val colorHex: String? = null,
        val highlightHex: String? = null,
        val superscript: Boolean? = null,
        val subscript: Boolean? = null
    ) {
        fun merge(over: RunProps): RunProps = RunProps(
            bold = over.bold ?: bold,
            italic = over.italic ?: italic,
            underline = over.underline ?: underline,
            strikethrough = over.strikethrough ?: strikethrough,
            allCaps = over.allCaps ?: allCaps,
            vanish = over.vanish ?: vanish,
            fontSizePt = over.fontSizePt ?: fontSizePt,
            fontFamily = over.fontFamily ?: fontFamily,
            colorHex = over.colorHex ?: colorHex,
            highlightHex = over.highlightHex ?: highlightHex,
            superscript = over.superscript ?: superscript,
            subscript = over.subscript ?: subscript
        )
    }

    data class ParaProps(
        val styleId: String? = null,
        val align: HorizontalAlign? = null,
        val spaceBeforePt: Float? = null,
        val spaceAfterPt: Float? = null,
        val lineMult: Float? = null,
        val lineHeightPt: Float? = null,
        val contextualSpacing: Boolean? = null,
        val leftIndTwips: Float? = null,
        val rightIndTwips: Float? = null,
        val firstLineTwips: Float? = null,
        val hangingTwips: Float? = null,
        val numId: String? = null,
        val numLevel: Int? = null,
        val shadingHex: String? = null,
        val pageBreakBefore: Boolean? = null,
        val borderTop: BorderEdge? = null,
        val borderBottom: BorderEdge? = null,
        val borderLeft: BorderEdge? = null,
        val borderRight: BorderEdge? = null
    ) {
        fun merge(over: ParaProps): ParaProps = ParaProps(
            styleId = over.styleId ?: styleId,
            align = over.align ?: align,
            spaceBeforePt = over.spaceBeforePt ?: spaceBeforePt,
            spaceAfterPt = over.spaceAfterPt ?: spaceAfterPt,
            lineMult = over.lineMult ?: lineMult,
            lineHeightPt = over.lineHeightPt ?: lineHeightPt,
            contextualSpacing = over.contextualSpacing ?: contextualSpacing,
            leftIndTwips = over.leftIndTwips ?: leftIndTwips,
            rightIndTwips = over.rightIndTwips ?: rightIndTwips,
            firstLineTwips = over.firstLineTwips ?: firstLineTwips,
            hangingTwips = over.hangingTwips ?: hangingTwips,
            numId = over.numId ?: numId,
            numLevel = over.numLevel ?: numLevel,
            shadingHex = over.shadingHex ?: shadingHex,
            pageBreakBefore = over.pageBreakBefore ?: pageBreakBefore,
            borderTop = over.borderTop ?: borderTop,
            borderBottom = over.borderBottom ?: borderBottom,
            borderLeft = over.borderLeft ?: borderLeft,
            borderRight = over.borderRight ?: borderRight
        )
    }

    data class WordStyleDef(
        val id: String,
        val type: String = "paragraph",
        val basedOn: String? = null,
        val name: String = "",
        val rPr: RunProps = RunProps(),
        val pPr: ParaProps = ParaProps(),
        val tblBorders: Map<String, BorderEdge> = emptyMap(),
        val firstRowBold: Boolean? = null,
        val firstRowFillHex: String? = null,
        val firstRowTextColorHex: String? = null
    )

    data class ThemeData(
        val majorFont: String = "Cambria",
        val minorFont: String = "Calibri",
        val colors: Map<String, String> = DEFAULT_THEME_COLORS
    ) {
        fun resolveColor(p: XmlPullParser): String? {
            val tc = attr(p, "themeColor")
            val tint = attr(p, "themeTint")
            val shade = attr(p, "themeShade")
            if (tc != null && (tint != null || shade != null)) {
                val base = colors[tc] ?: colors[tc.lowercase(Locale.US)]
                if (base != null) return applyTintShade(base, tint, shade)
            }
            val explicit = normalizeHex6(attr(p, "val"))
            if (explicit != null) return explicit
            if (tc == null) return null
            val base = colors[tc] ?: colors[tc.lowercase(Locale.US)] ?: return null
            return applyTintShade(base, tint, shade)
        }

        fun resolveFill(p: XmlPullParser): String? {
            val fill = normalizeHex6(attr(p, "fill"))
            if (fill != null) return fill
            val tc = attr(p, "themeFill") ?: return null
            val base = colors[tc] ?: colors[tc.lowercase(Locale.US)] ?: return null
            return applyTintShade(base, attr(p, "themeFillTint"), attr(p, "themeFillShade"))
        }

        fun resolveFont(p: XmlPullParser): String? {
            val explicit = attr(p, "ascii") ?: attr(p, "hAnsi") ?: attr(p, "cs")
            if (!explicit.isNullOrBlank()) return mapWordFontFamily(explicit)
            val theme = attr(p, "asciiTheme") ?: attr(p, "hAnsiTheme") ?: attr(p, "cstheme") ?: return null
            return if (theme.startsWith("major", true)) majorFont else minorFont
        }
    }

    val DEFAULT_THEME_COLORS = mapOf(
        "dk1" to "#000000", "text1" to "#000000",
        "lt1" to "#FFFFFF", "background1" to "#FFFFFF",
        "dk2" to "#1F497D", "text2" to "#1F497D",
        "lt2" to "#EEECE1", "background2" to "#EEECE1",
        "accent1" to "#4F81BD", "accent2" to "#C0504D",
        "accent3" to "#9BBB59", "accent4" to "#8064A2",
        "accent5" to "#4BACC6", "accent6" to "#F79646",
        "hlink" to "#0563C1", "folHlink" to "#954F72"
    )

    fun parseBorderEdge(p: XmlPullParser, theme: ThemeData): BorderEdge? {
        val styleVal = attr(p, "val")?.trim()?.lowercase(Locale.US) ?: return null
        if (styleVal == "none" || styleVal == "nil" || styleVal.isEmpty()) {
            return BorderEdge(isNone = true)
        }
        val szEighths = attr(p, "sz")?.toFloatOrNull() ?: 4f
        val widthDp = ((szEighths / 8f) * 0.78f).coerceIn(0.4f, 3.0f)
        val col = normalizeHex6(attr(p, "color"))
            ?: attr(p, "themeColor")?.let { tc ->
                theme.colors[tc]?.let { applyTintShade(it, attr(p, "themeTint"), attr(p, "themeShade")) }
            }
            ?: "#334155"
        return BorderEdge(colorHex = col, widthDp = widthDp, isNone = false)
    }

    fun parseTheme(bytes: ByteArray?): ThemeData {
        if (bytes == null) return ThemeData()
        var majorFont = "Cambria"
        var minorFont = "Calibri"
        val colors = DEFAULT_THEME_COLORS.toMutableMap()
        runCatching {
            val p = newParser(bytes)
            var inMajor = false
            var inMinor = false
            var slot: String? = null
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                val tag = localName(p.name)
                when (ev) {
                    XmlPullParser.START_TAG -> when (tag) {
                        "majorFont" -> inMajor = true
                        "minorFont" -> inMinor = true
                        "latin" -> attr(p, "typeface")?.takeIf { it.isNotBlank() }?.let { tf ->
                            val mapped = mapWordFontFamily(tf) ?: return@let
                            if (inMajor) majorFont = mapped else if (inMinor) minorFont = mapped
                        }
                        "dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6", "hlink", "folHlink" -> slot = tag
                        "srgbClr" -> slot?.let { s ->
                            normalizeHex6(attr(p, "val"))?.let { hex ->
                                colors[s] = hex
                                aliasThemeSlot(colors, s, hex)
                            }
                        }
                        "sysClr" -> slot?.let { s ->
                            normalizeHex6(attr(p, "lastClr"))?.let { hex ->
                                colors[s] = hex
                                aliasThemeSlot(colors, s, hex)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> when (tag) {
                        "majorFont" -> inMajor = false
                        "minorFont" -> inMinor = false
                        "dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6", "hlink", "folHlink" -> slot = null
                    }
                }
                ev = p.next()
            }
        }
        return ThemeData(majorFont = majorFont, minorFont = minorFont, colors = colors)
    }

    private fun aliasThemeSlot(colors: MutableMap<String, String>, slot: String, hex: String) {
        when (slot) {
            "dk1" -> colors["text1"] = hex
            "lt1" -> colors["background1"] = hex
            "dk2" -> colors["text2"] = hex
            "lt2" -> colors["background2"] = hex
        }
    }

    data class StylesheetData(
        val defaultRPr: RunProps,
        val defaultPPr: ParaProps,
        val defaultNormalStyleId: String?,
        val styles: Map<String, WordStyleDef>
    ) {
        fun resolveParagraphStyle(styleId: String?): Pair<RunProps, ParaProps> {
            val targetId = styleId ?: defaultNormalStyleId
            if (targetId.isNullOrBlank()) return defaultRPr to defaultPPr
            val chain = mutableListOf<WordStyleDef>()
            val seen = mutableSetOf<String>()
            var cur: String? = targetId
            while (!cur.isNullOrBlank() && seen.add(cur)) {
                val def = styles[cur] ?: break
                chain.add(def)
                cur = def.basedOn
            }
            var r = defaultRPr
            var pr = defaultPPr
            for (i in chain.indices.reversed()) {
                r = r.merge(chain[i].rPr)
                pr = pr.merge(chain[i].pPr)
            }
            return r to pr
        }

        fun resolveCharStyle(styleId: String?): RunProps {
            if (styleId.isNullOrBlank()) return RunProps()
            val chain = mutableListOf<WordStyleDef>()
            val seen = mutableSetOf<String>()
            var cur: String? = styleId
            while (!cur.isNullOrBlank() && seen.add(cur)) {
                val def = styles[cur] ?: break
                chain.add(def)
                cur = def.basedOn
            }
            var r = RunProps()
            for (i in chain.indices.reversed()) {
                r = r.merge(chain[i].rPr)
            }
            return r
        }

        fun resolveTableStyle(styleId: String?): WordStyleDef? {
            if (styleId.isNullOrBlank()) return null
            val chain = mutableListOf<WordStyleDef>()
            val seen = mutableSetOf<String>()
            var cur: String? = styleId
            while (!cur.isNullOrBlank() && seen.add(cur)) {
                val def = styles[cur] ?: break
                chain.add(def)
                cur = def.basedOn
            }
            if (chain.isEmpty()) return null
            val mergedBorders = mutableMapOf<String, BorderEdge>()
            var firstBold: Boolean? = null
            var firstFill: String? = null
            var firstColor: String? = null
            for (i in chain.indices.reversed()) {
                val d = chain[i]
                mergedBorders.putAll(d.tblBorders)
                if (d.firstRowBold != null) firstBold = d.firstRowBold
                if (d.firstRowFillHex != null) firstFill = d.firstRowFillHex
                if (d.firstRowTextColorHex != null) firstColor = d.firstRowTextColorHex
            }
            return WordStyleDef(
                id = styleId,
                type = "table",
                tblBorders = mergedBorders,
                firstRowBold = firstBold,
                firstRowFillHex = firstFill,
                firstRowTextColorHex = firstColor
            )
        }
    }

    fun parseStyles(bytes: ByteArray?, theme: ThemeData): StylesheetData {
        var defaultRPr = RunProps(fontSizePt = 11f, fontFamily = theme.minorFont)
        var defaultPPr = ParaProps(spaceAfterPt = 0f, lineMult = 1.12f)
        var defaultNormalId: String? = null
        val styles = mutableMapOf<String, WordStyleDef>()
        if (bytes == null) return StylesheetData(defaultRPr, defaultPPr, null, styles)

        runCatching {
            val p = newParser(bytes)
            var inDocDefaults = false
            var inStyle = false
            var inRPr = false
            var inPPr = false
            var inPBdr = false
            var inTblBorders = false
            var inTblStylePr: String? = null
            var curId = ""
            var curType = "paragraph"
            var curBasedOn: String? = null
            var curName = ""
            var curRPr = RunProps()
            var curPPr = ParaProps()
            var curTblBorders = mutableMapOf<String, BorderEdge>()
            var curFirstRowBold: Boolean? = null
            var curFirstRowFill: String? = null
            var curFirstRowColor: String? = null

            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                val tag = localName(p.name)
                when (ev) {
                    XmlPullParser.START_TAG -> when (tag) {
                        "docDefaults" -> inDocDefaults = true
                        "style" -> {
                            inStyle = true
                            curId = attr(p, "styleId").orEmpty()
                            curType = attr(p, "type")?.lowercase(Locale.US) ?: "paragraph"
                            if (parseOoxmlBool(attr(p, "default")) && curType == "paragraph" && curId.isNotEmpty()) {
                                defaultNormalId = curId
                            }
                            curBasedOn = null; curName = ""
                            curRPr = RunProps(); curPPr = ParaProps()
                            curTblBorders = mutableMapOf()
                            curFirstRowBold = null; curFirstRowFill = null; curFirstRowColor = null
                        }
                        "name" -> if (inStyle && inTblStylePr == null) curName = attr(p, "val").orEmpty()
                        "basedOn" -> if (inStyle && inTblStylePr == null) curBasedOn = attr(p, "val")
                        "tblStylePr" -> inTblStylePr = attr(p, "type")?.lowercase(Locale.US)
                        "tblBorders" -> if (inStyle && curType == "table" && inTblStylePr == null) inTblBorders = true
                        "pBdr" -> if (inPPr && inTblStylePr == null) inPBdr = true
                        "rPr" -> inRPr = true
                        "pPr" -> inPPr = true
                        "top", "bottom", "left", "right", "insideH", "insideV" -> {
                            if (inTblBorders) {
                                parseBorderEdge(p, theme)?.let { curTblBorders[tag] = it }
                            } else if (inPBdr) {
                                parseBorderEdge(p, theme)?.let { edge ->
                                    curPPr = when (tag) {
                                        "top" -> curPPr.copy(borderTop = edge)
                                        "bottom" -> curPPr.copy(borderBottom = edge)
                                        "left" -> curPPr.copy(borderLeft = edge)
                                        "right" -> curPPr.copy(borderRight = edge)
                                        else -> curPPr
                                    }
                                }
                            }
                        }
                        "b" -> if (inRPr) {
                            val bVal = parseOoxmlBool(attr(p, "val"))
                            if (inTblStylePr == "firstrow") curFirstRowBold = bVal
                            else if (inTblStylePr == null) curRPr = curRPr.copy(bold = bVal)
                        }
                        "i" -> if (inRPr && inTblStylePr == null) curRPr = curRPr.copy(italic = parseOoxmlBool(attr(p, "val")))
                        "u" -> if (inRPr && inTblStylePr == null) {
                            val v = attr(p, "val")
                            curRPr = curRPr.copy(underline = v == null || !v.equals("none", true))
                        }
                        "strike", "dstrike" -> if (inRPr && inTblStylePr == null) curRPr = curRPr.copy(strikethrough = parseOoxmlBool(attr(p, "val")))
                        "caps" -> if (inRPr && inTblStylePr == null) curRPr = curRPr.copy(allCaps = parseOoxmlBool(attr(p, "val")))
                        "vanish" -> if (inRPr && inTblStylePr == null) curRPr = curRPr.copy(vanish = parseOoxmlBool(attr(p, "val")))
                        "sz", "szCs" -> if (inRPr && inTblStylePr == null) {
                            val pt = attr(p, "val")?.toFloatOrNull()?.div(2f)
                            if (pt != null && pt in 4f..144f) {
                                if (tag == "sz" || curRPr.fontSizePt == null) curRPr = curRPr.copy(fontSizePt = pt)
                            }
                        }
                        "rFonts" -> if (inRPr && inTblStylePr == null) theme.resolveFont(p)?.let { curRPr = curRPr.copy(fontFamily = it) }
                        "color" -> if (inRPr) {
                            val col = theme.resolveColor(p)
                            if (col != null) {
                                if (inTblStylePr == "firstrow") curFirstRowColor = col
                                else if (inTblStylePr == null) curRPr = curRPr.copy(colorHex = col)
                            }
                        }
                        "shd" -> {
                            val fill = theme.resolveFill(p)
                            if (fill != null) {
                                when {
                                    inTblStylePr == "firstrow" -> curFirstRowFill = fill
                                    inRPr && inTblStylePr == null -> curRPr = curRPr.copy(highlightHex = fill)
                                    inPPr && inTblStylePr == null -> curPPr = curPPr.copy(shadingHex = fill)
                                }
                            }
                        }
                        "jc" -> if (inPPr && inTblStylePr == null) curPPr = curPPr.copy(align = mapAlignment(attr(p, "val")))
                        "contextualSpacing" -> if (inPPr && inTblStylePr == null) curPPr = curPPr.copy(contextualSpacing = parseOoxmlBool(attr(p, "val")))
                        "spacing" -> if (inPPr && inTblStylePr == null) {
                            val bPt = attr(p, "before")?.toFloatOrNull()?.div(20f)
                            val aPt = attr(p, "after")?.toFloatOrNull()?.div(20f)
                            val lv = attr(p, "line")?.toFloatOrNull()
                            val lr = attr(p, "lineRule")?.lowercase(Locale.US)
                            val lm = if (lv != null && (lr == null || lr == "auto")) (lv / 240f).coerceIn(0.85f, 2.8f) else null
                            val lh = if (lv != null && (lr == "exact" || lr == "atleast")) lv / 20f else null
                            curPPr = curPPr.copy(
                                spaceBeforePt = bPt ?: curPPr.spaceBeforePt,
                                spaceAfterPt = aPt ?: curPPr.spaceAfterPt,
                                lineMult = lm ?: curPPr.lineMult,
                                lineHeightPt = lh ?: curPPr.lineHeightPt
                            )
                        }
                        "ind" -> if (inPPr && inTblStylePr == null) {
                            curPPr = curPPr.copy(
                                leftIndTwips = (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull() ?: curPPr.leftIndTwips,
                                rightIndTwips = (attr(p, "right") ?: attr(p, "end"))?.toFloatOrNull() ?: curPPr.rightIndTwips,
                                firstLineTwips = attr(p, "firstLine")?.toFloatOrNull() ?: curPPr.firstLineTwips,
                                hangingTwips = attr(p, "hanging")?.toFloatOrNull() ?: curPPr.hangingTwips
                            )
                        }
                        "numId" -> if (inPPr && inTblStylePr == null) curPPr = curPPr.copy(numId = attr(p, "val"))
                        "ilvl" -> if (inPPr && inTblStylePr == null) attr(p, "val")?.toIntOrNull()?.let { curPPr = curPPr.copy(numLevel = it) }
                    }
                    XmlPullParser.END_TAG -> when (tag) {
                        "pBdr" -> inPBdr = false
                        "tblBorders" -> inTblBorders = false
                        "tblStylePr" -> inTblStylePr = null
                        "rPr" -> {
                            if (inDocDefaults && !inStyle) defaultRPr = defaultRPr.merge(curRPr)
                            inRPr = false
                        }
                        "pPr" -> {
                            if (inDocDefaults && !inStyle) defaultPPr = defaultPPr.merge(curPPr)
                            inPPr = false
                        }
                        "docDefaults" -> { inDocDefaults = false; curRPr = RunProps(); curPPr = ParaProps() }
                        "style" -> {
                            if (inStyle && curId.isNotEmpty()) {
                                styles[curId] = WordStyleDef(
                                    id = curId,
                                    type = curType,
                                    basedOn = curBasedOn,
                                    name = curName,
                                    rPr = curRPr,
                                    pPr = curPPr,
                                    tblBorders = curTblBorders,
                                    firstRowBold = curFirstRowBold,
                                    firstRowFillHex = curFirstRowFill,
                                    firstRowTextColorHex = curFirstRowColor
                                )
                            }
                            inStyle = false
                        }
                    }
                }
                ev = p.next()
            }
        }
        return StylesheetData(defaultRPr, defaultPPr, defaultNormalId, styles)
    }

    data class NumLevelSpec(
        val fmt: String = "bullet",
        val lvlText: String = "•",
        val start: Int = 1,
        val leftTwips: Float? = null,
        val hangingTwips: Float? = null
    )

    class NumberingResolver(bytes: ByteArray?) {
        private val abstractLevels = mutableMapOf<String, MutableMap<Int, NumLevelSpec>>()
        private val numToAbstract = mutableMapOf<String, String>()
        private val counters = mutableMapOf<String, MutableMap<Int, Int>>()

        init {
            if (bytes != null) {
                runCatching {
                    val p = newParser(bytes)
                    var curAbsId: String? = null
                    var curNumId: String? = null
                    var curIlvl = 0
                    var curFmt = "bullet"
                    var curTxt = "•"
                    var curStart = 1
                    var curLeft: Float? = null
                    var curHang: Float? = null
                    var inPPr = false
                    var ev = p.eventType
                    while (ev != XmlPullParser.END_DOCUMENT) {
                        val tag = localName(p.name)
                        when (ev) {
                            XmlPullParser.START_TAG -> when (tag) {
                                "abstractNum" -> curAbsId = attr(p, "abstractNumId")
                                "lvl" -> {
                                    curIlvl = attr(p, "ilvl")?.toIntOrNull() ?: 0
                                    curFmt = "bullet"; curTxt = "•"; curStart = 1; curLeft = null; curHang = null
                                }
                                "pPr" -> inPPr = true
                                "ind" -> if (inPPr) {
                                    (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull()?.let { curLeft = it }
                                    attr(p, "hanging")?.toFloatOrNull()?.let { curHang = it }
                                }
                                "numFmt" -> curFmt = attr(p, "val")?.lowercase(Locale.US) ?: "bullet"
                                "lvlText" -> curTxt = attr(p, "val") ?: "•"
                                "start" -> curStart = attr(p, "val")?.toIntOrNull() ?: 1
                                "num" -> curNumId = attr(p, "numId")
                                "abstractNumId" -> if (curNumId != null) attr(p, "val")?.let { numToAbstract[curNumId] = it }
                            }
                            XmlPullParser.END_TAG -> when (tag) {
                                "pPr" -> inPPr = false
                                "lvl" -> curAbsId?.let { abs ->
                                    abstractLevels.getOrPut(abs) { mutableMapOf() }[curIlvl] =
                                        NumLevelSpec(curFmt, curTxt, curStart, curLeft, curHang)
                                }
                                "abstractNum" -> curAbsId = null
                                "num" -> curNumId = null
                            }
                        }
                        ev = p.next()
                    }
                }
            }
        }

        fun resolve(numId: String, ilvl: Int): Triple<Boolean, String, NumLevelSpec> {
            val absId = numToAbstract[numId]
            val spec = absId?.let { abstractLevels[it]?.get(ilvl) } ?: NumLevelSpec()
            val isBullet = spec.fmt == "bullet"
            val marker = when (spec.fmt) {
                "none" -> ""
                "bullet" -> {
                    val cleaned = cleanWordText(spec.lvlText).trim()
                    cleaned.ifEmpty { "•" }.take(2)
                }
                else -> {
                    val map = counters.getOrPut(numId) { mutableMapOf() }
                    val next = (map[ilvl]?.plus(1)) ?: spec.start
                    map[ilvl] = next
                    // Reset deeper child counters when parent level increments
                    map.keys.filter { it > ilvl }.toList().forEach { map.remove(it) }
                    val ord = formatOrdinal(next, spec.fmt)
                    spec.lvlText.replace("%${ilvl + 1}", ord).ifBlank { "$ord." }
                }
            }
            return Triple(isBullet, marker, spec)
        }

        private fun formatOrdinal(n: Int, fmt: String): String = when (fmt) {
            "lowerletter" -> toAlpha(n).lowercase(Locale.US)
            "upperletter" -> toAlpha(n)
            "lowerroman" -> toRoman(n).lowercase(Locale.US)
            "upperroman" -> toRoman(n)
            else -> n.toString()
        }

        private fun toAlpha(n: Int): String {
            var x = n.coerceAtLeast(1)
            val sb = StringBuilder()
            while (x > 0) {
                x--
                sb.append(('A' + (x % 26)))
                x /= 26
            }
            return sb.reverse().toString()
        }

        private fun toRoman(n: Int): String {
            val vals = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
            val syms = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
            var x = n.coerceIn(1, 3999)
            val sb = StringBuilder()
            for (i in vals.indices) {
                while (x >= vals[i]) { sb.append(syms[i]); x -= vals[i] }
            }
            return sb.toString()
        }
    }
}
