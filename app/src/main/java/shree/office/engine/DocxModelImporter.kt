package shree.office.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import org.xmlpull.v1.XmlPullParser
import shree.office.engine.DocxThemeAndStyles.BorderEdge
import shree.office.engine.DocxThemeAndStyles.ParaProps
import shree.office.engine.DocxThemeAndStyles.RunProps
import shree.office.engine.DocxThemeAndStyles.attr
import shree.office.engine.DocxThemeAndStyles.cleanWordText
import shree.office.engine.DocxThemeAndStyles.isDecorativeTextureText
import shree.office.engine.DocxThemeAndStyles.localName
import shree.office.engine.DocxThemeAndStyles.mapAlignment
import shree.office.engine.DocxThemeAndStyles.mapWordHighlight
import shree.office.engine.DocxThemeAndStyles.mapWordSymbolGlyph
import shree.office.engine.DocxThemeAndStyles.newParser
import shree.office.engine.DocxThemeAndStyles.newStreamParser
import shree.office.engine.DocxThemeAndStyles.normalizeHex6
import shree.office.engine.DocxThemeAndStyles.parseBorderEdge
import shree.office.engine.DocxThemeAndStyles.parseOoxmlBool
import shree.office.engine.DocxThemeAndStyles.parseStyles
import shree.office.engine.DocxThemeAndStyles.parseTheme
import shree.office.engine.DocxThemeAndStyles.twipsToDp
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.DocTableCell
import shree.office.model.HorizontalAlign
import shree.office.model.InlineSpan
import shree.office.model.PageSetup
import shree.office.model.PaperTheme
import shree.office.model.TextFormatStyle
import shree.office.model.VerticalAlign
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

// Clean, zero-patch ECMA-376 OOXML .docx importer producing high-fidelity DocDocument models.
// Supports theme1.xml colors/tints/fonts, styles.xml inheritance (paragraph + character + table),
// numbering.xml multi-level markers, mc:AlternateContent Choice/Fallback filtering,
// rich merged tables (gridCol widths, gridSpan, vMerge rowSpan, borders, fills, inline runs),
// embedded word/media/ image extraction, hyperlinks, txbxContent shapes, and titlePg headers/footers.
// Progressive chunk emitted during large .docx streaming so UI renders page 1 immediately
data class DocxLoadChunk(
    val document: DocDocument,
    val isComplete: Boolean,
    val loadedBlocks: Int
)

internal object DocxModelImporter {

    private const val MAX_MEDIA_BYTES = 5 * 1024 * 1024

    private data class RawRun(val text: String, val rPr: RunProps)

    private data class ParsedPara(
        val block: DocBlock?,
        val styleId: String?,
        val contextualSpacing: Boolean,
        val trailingPageBreak: Boolean = false
    )

    private data class RelTarget(val target: String, val external: Boolean)

    private data class SectInfo(
        var pageWidthPt: Float? = null,
        var pageHeightPt: Float? = null,
        var isLandscape: Boolean = false,
        var marginTopDp: Float? = null,
        var marginBottomDp: Float? = null,
        var marginLeftDp: Float? = null,
        var marginRightDp: Float? = null,
        var columnCount: Int = 1,
        var showLineNumbers: Boolean = false,
        var hasPageBorder: Boolean = false,
        var pageBorderColorHex: String = "",
        var pageBorderWidthDp: Float = 0.8f,
        var differentFirstPage: Boolean = false,
        var headerDefaultRid: String? = null,
        var headerFirstRid: String? = null,
        var footerDefaultRid: String? = null,
        var footerFirstRid: String? = null
    )

    // Streams .docx directly from ZipFile on disk: zero full-archive ByteArray buffering for document.xml or media images
    fun importDocx(file: File, mediaCacheDir: File? = null): DocDocument {
        return try {
            ZipFile(file).use { zip ->
                val entries = mutableMapOf<String, ByteArray>()
                val extractedMediaUris = mutableMapOf<String, String>()
                val docMediaDir = mediaCacheDir?.let { base ->
                    val key = "${file.name}:${file.length()}:${file.lastModified()}"
                    val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
                    val hashPrefix = digest.take(6).joinToString("") { "%02x".format(it) }
                    File(base, hashPrefix).apply { mkdirs() }
                }

                var documentEntry: java.util.zip.ZipEntry? = null
                val enumEntries = zip.entries()
                while (enumEntries.hasMoreElements()) {
                    val ze = enumEntries.nextElement()
                    if (ze.isDirectory) continue
                    val lower = ze.name.replace('\\', '/').lowercase(Locale.US)
                    when {
                        lower == "word/document.xml" -> documentEntry = ze
                        lower == "word/_rels/document.xml.rels" ||
                            lower == "word/styles.xml" ||
                            lower == "word/numbering.xml" ||
                            lower == "word/theme/theme1.xml" ||
                            lower == "word/settings.xml" ||
                            lower.startsWith("word/header") ||
                            lower.startsWith("word/footer") -> {
                            zip.getInputStream(ze).use { ins -> entries[lower] = ins.readBytes() }
                        }
                        lower.startsWith("word/media/") && docMediaDir != null -> {
                            val ext = lower.substringAfterLast('.', "png")
                            if (ext in SUPPORTED_MEDIA_EXTS && (ze.size <= 0L || ze.size <= MAX_MEDIA_BYTES)) {
                                val safeName = lower.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                val outFile = File(docMediaDir, safeName)
                                runCatching {
                                    if (!outFile.exists() || (ze.size > 0L && outFile.length() != ze.size)) {
                                        zip.getInputStream(ze).use { ins ->
                                            FileOutputStream(outFile).use { out ->
                                                val buf = ByteArray(8192)
                                                var written = 0L
                                                while (true) {
                                                    val n = ins.read(buf)
                                                    if (n <= 0) break
                                                    written += n
                                                    if (written > MAX_MEDIA_BYTES) break
                                                    out.write(buf, 0, n)
                                                }
                                            }
                                        }
                                    }
                                    if (outFile.exists() && outFile.length() in 1L..MAX_MEDIA_BYTES) {
                                        val absPath = outFile.absolutePath.replace('\\', '/')
                                        extractedMediaUris[lower] = if (absPath.startsWith("/")) "file://$absPath" else "file:///$absPath"
                                    }
                                }
                            }
                        }
                    }
                }

                val targetDoc = documentEntry ?: return DocDocument()
                zip.getInputStream(targetDoc).use { raw ->
                    BufferedInputStream(raw, 16 * 1024).use { buffered ->
                        parseDocxFromParser(
                            p = newStreamParser(buffered),
                            entries = entries,
                            extractedMediaUris = extractedMediaUris
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Fallback for rare archives with missing/non-standard ZIP central directory headers
            file.inputStream().use { importDocx(it, mediaCacheDir) }
        }
    }

    // Streams .docx progressively: emits the first ~60 blocks immediately and chunks the rest on Dispatchers.IO
    fun importDocxProgressive(
        file: File,
        mediaCacheDir: File? = null,
        initialBatchSize: Int = 60,
        chunkSize: Int = 80
    ): Flow<DocxLoadChunk> = channelFlow {
        val zip = try {
            ZipFile(file)
        } catch (_: Exception) {
            val full = file.inputStream().use { importDocx(it, mediaCacheDir) }
            send(DocxLoadChunk(full, isComplete = true, loadedBlocks = full.blocks.size))
            return@channelFlow
        }
        zip.use { archive ->
            val entries = mutableMapOf<String, ByteArray>()
            val extractedMediaUris = mutableMapOf<String, String>()
            val docMediaDir = mediaCacheDir?.let { base ->
                val key = "${file.name}:${file.length()}:${file.lastModified()}"
                val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
                val hashPrefix = digest.take(6).joinToString("") { "%02x".format(it) }
                File(base, hashPrefix).apply { mkdirs() }
            }
            var documentEntry: java.util.zip.ZipEntry? = null
            val enumEntries = archive.entries()
            while (enumEntries.hasMoreElements()) {
                val ze = enumEntries.nextElement()
                if (ze.isDirectory) continue
                val lower = ze.name.replace('\\', '/').lowercase(Locale.US)
                when {
                    lower == "word/document.xml" -> documentEntry = ze
                    lower == "word/_rels/document.xml.rels" ||
                        lower == "word/styles.xml" ||
                        lower == "word/numbering.xml" ||
                        lower == "word/theme/theme1.xml" ||
                        lower == "word/settings.xml" ||
                        lower.startsWith("word/header") ||
                        lower.startsWith("word/footer") -> {
                        archive.getInputStream(ze).use { ins -> entries[lower] = ins.readBytes() }
                    }
                    lower.startsWith("word/media/") && docMediaDir != null -> {
                        val ext = lower.substringAfterLast('.', "png")
                        if (ext in SUPPORTED_MEDIA_EXTS && (ze.size <= 0L || ze.size <= MAX_MEDIA_BYTES)) {
                            val safeName = lower.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_")
                            val outFile = File(docMediaDir, safeName)
                            runCatching {
                                if (!outFile.exists() || (ze.size > 0L && outFile.length() != ze.size)) {
                                    archive.getInputStream(ze).use { ins ->
                                        FileOutputStream(outFile).use { out -> ins.copyTo(out) }
                                    }
                                }
                                if (outFile.exists() && outFile.length() in 1L..MAX_MEDIA_BYTES) {
                                    val absPath = outFile.absolutePath.replace('\\', '/')
                                    extractedMediaUris[lower] = if (absPath.startsWith("/")) "file://$absPath" else "file:///$absPath"
                                }
                            }
                        }
                    }
                }
            }
            val targetDoc = documentEntry
            if (targetDoc == null) {
                send(DocxLoadChunk(DocDocument(), isComplete = true, loadedBlocks = 0))
                return@channelFlow
            }
            var emittedAny = false
            val finalDoc = archive.getInputStream(targetDoc).use { raw ->
                BufferedInputStream(raw, 16 * 1024).use { buffered ->
                    parseDocxFromParser(
                        p = newStreamParser(buffered),
                        entries = entries,
                        extractedMediaUris = extractedMediaUris,
                        initialBatchSize = initialBatchSize.coerceAtLeast(10),
                        chunkSize = chunkSize.coerceAtLeast(20),
                        onProgressiveSnapshot = { snapshot ->
                            emittedAny = true
                            trySend(
                                DocxLoadChunk(
                                    document = DocDocument(blocks = snapshot),
                                    isComplete = false,
                                    loadedBlocks = snapshot.size
                                )
                            )
                        }
                    )
                }
            }
            if (!emittedAny || finalDoc.blocks.isNotEmpty()) {
                send(DocxLoadChunk(finalDoc, isComplete = true, loadedBlocks = finalDoc.blocks.size))
            }
        }
    }.flowOn(Dispatchers.IO)

    private val SUPPORTED_MEDIA_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

    fun importDocx(input: InputStream, mediaCacheDir: File? = null): DocDocument {
        val entries = mutableMapOf<String, ByteArray>()
        val mediaEntries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val lower = entry.name.replace('\\', '/').lowercase(Locale.US)
                    when {
                        lower == "word/document.xml" ||
                            lower == "word/_rels/document.xml.rels" ||
                            lower == "word/styles.xml" ||
                            lower == "word/numbering.xml" ||
                            lower == "word/theme/theme1.xml" ||
                            lower == "word/settings.xml" ||
                            lower.startsWith("word/header") ||
                            lower.startsWith("word/footer") -> entries[lower] = zis.readBytes()
                        lower.startsWith("word/media/") -> {
                            val bytes = zis.readBytes()
                            if (bytes.isNotEmpty() && bytes.size <= MAX_MEDIA_BYTES) {
                                mediaEntries[lower] = bytes
                            }
                        }
                    }
                }
                entry = zis.nextEntry
            }
        }

        val docBytes = entries["word/document.xml"] ?: return DocDocument()
        // Deterministic cache dir keyed by document.xml SHA-256 prefix so re-opening reuses extracted images
        val extractedMediaUris = extractMediaFiles(mediaEntries, docBytes, mediaCacheDir)
        return parseDocxFromParser(
            p = newParser(docBytes),
            entries = entries,
            extractedMediaUris = extractedMediaUris
        )
    }

    private fun parseDocxFromParser(
        p: XmlPullParser,
        entries: Map<String, ByteArray>,
        extractedMediaUris: Map<String, String>,
        initialBatchSize: Int = Int.MAX_VALUE,
        chunkSize: Int = Int.MAX_VALUE,
        onProgressiveSnapshot: ((List<DocBlock>) -> Unit)? = null
    ): DocDocument {
        val rels = parseRels(entries["word/_rels/document.xml.rels"])
        val theme = parseTheme(entries["word/theme/theme1.xml"])
        val stylesheet = parseStyles(entries["word/styles.xml"], theme)
        val numbering = DocxThemeAndStyles.NumberingResolver(entries["word/numbering.xml"])

        val sect = SectInfo()
        val blocks = mutableListOf<DocBlock>()
        var prevParaStyleId: String? = null
        var nextEmitAt = initialBatchSize

        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                when (localName(p.name)) {
                    "Fallback" -> skipSubtree(p)
                    "sectPr" -> parseSectPr(p, theme, sect)
                    "p" -> {
                        val contentWpt = ((sect.pageWidthPt ?: 595.3f) - (sect.marginLeftDp ?: 30f) / 0.78f - (sect.marginRightDp ?: 30f) / 0.78f).coerceAtLeast(180f)
                        val parsedList = readTopLevelParagraph(
                            p = p,
                            theme = theme,
                            stylesheet = stylesheet,
                            numbering = numbering,
                            rels = rels,
                            extractedMediaUris = extractedMediaUris,
                            contentWidthPt = contentWpt,
                            prevStyleId = prevParaStyleId,
                            sect = sect
                        )
                        parsedList.forEach { parsed ->
                            parsed.block?.let { blocks.add(it) }
                            prevParaStyleId = parsed.styleId
                            if (parsed.trailingPageBreak) {
                                blocks.add(DocBlock(type = DocBlockType.PAGE_BREAK))
                            }
                        }
                    }
                    "tbl" -> {
                        val tableBlock = readRichTable(p, theme, stylesheet, numbering, rels)
                        if (tableBlock != null) blocks.add(tableBlock)
                        prevParaStyleId = null
                    }
                }
                if (onProgressiveSnapshot != null && blocks.size >= nextEmitAt) {
                    onProgressiveSnapshot(blocks.toList())
                    nextEmitAt = blocks.size + chunkSize
                }
            }
            ev = p.next()
        }

        // Trim trailing empty blank blocks at EOF (preserving intentional blank spacer paragraphs inside body)
        val cleaned = blocks.dropLastWhile {
            it.type == DocBlockType.PARAGRAPH && it.text.isEmpty() && !it.borderTop && !it.borderBottom
        }.ifEmpty { listOf(DocBlock()) }

        // Resolve headers, footers, and genuine VML <v:textpath> watermarks via document.xml.rels
        fun readRelText(rid: String?): String {
            if (rid.isNullOrBlank()) return ""
            val target = rels[rid]?.target ?: return ""
            val path = normalizeWordPartPath(target)
            return entries[path]?.let(::extractCleanHeaderFooterText).orEmpty()
        }

        val defaultHeaderBytes = sect.headerDefaultRid?.let { rels[it]?.target }?.let { entries[normalizeWordPartPath(it)] }
        val firstHeaderBytes = sect.headerFirstRid?.let { rels[it]?.target }?.let { entries[normalizeWordPartPath(it)] }
        val headerText = if (sect.headerDefaultRid != null) readRelText(sect.headerDefaultRid)
        else entries.entries.firstOrNull { it.key.startsWith("word/header") }?.value?.let(::extractCleanHeaderFooterText).orEmpty()
        val footerText = if (sect.footerDefaultRid != null) readRelText(sect.footerDefaultRid)
        else if (!sect.differentFirstPage) entries.entries.firstOrNull { it.key.startsWith("word/footer") }?.value?.let(::extractCleanHeaderFooterText).orEmpty()
        else ""
        val firstHeaderText = readRelText(sect.headerFirstRid)
        val firstFooterText = readRelText(sect.footerFirstRid)

        // Extract ONLY genuine Word <v:textpath string="..."/> watermarks from headers — never invent "DRAFT"!
        val genuineWatermark = extractHeaderWatermark(defaultHeaderBytes)
            .ifBlank { extractHeaderWatermark(firstHeaderBytes) }
            .ifBlank {
                entries.entries.filter { it.key.startsWith("word/header") }
                    .firstNotNullOfOrNull { extractHeaderWatermark(it.value).takeIf(String::isNotBlank) }
                    .orEmpty()
            }

        val paperSize = detectPaperSize(sect.pageWidthPt, sect.pageHeightPt)
        return DocDocument(
            blocks = cleaned,
            pageSetup = PageSetup(
                isLandscape = sect.isLandscape,
                paperSize = paperSize,
                paperTheme = PaperTheme.CRISP,
                columnCount = sect.columnCount.coerceIn(1, 3),
                showLineNumbers = sect.showLineNumbers,
                watermarkText = genuineWatermark,
                headerText = headerText,
                footerText = footerText,
                firstPageHeaderText = firstHeaderText,
                firstPageFooterText = firstFooterText,
                differentFirstPage = sect.differentFirstPage,
                showPageNumbers = false,
                showPageBorder = sect.hasPageBorder,
                pageBorderColorHex = sect.pageBorderColorHex,
                pageBorderWidthDp = sect.pageBorderWidthDp,
                customMarginTopDp = sect.marginTopDp,
                customMarginBottomDp = sect.marginBottomDp,
                customMarginLeftDp = sect.marginLeftDp,
                customMarginRightDp = sect.marginRightDp,
                customPageWidthPt = sect.pageWidthPt,
                customPageHeightPt = sect.pageHeightPt
            )
        )
    }

    private fun extractMediaFiles(
        mediaEntries: Map<String, ByteArray>,
        docBytes: ByteArray,
        cacheDir: File?
    ): Map<String, String> {
        if (mediaEntries.isEmpty() || cacheDir == null) return emptyMap()
        val result = mutableMapOf<String, String>()
        runCatching {
            val digest = MessageDigest.getInstance("SHA-256").digest(docBytes)
            val hashPrefix = digest.take(6).joinToString("") { "%02x".format(it) }
            val docMediaDir = File(cacheDir, hashPrefix).apply { mkdirs() }
            mediaEntries.forEach { (zipPath, bytes) ->
                val ext = zipPath.substringAfterLast('.', "png").lowercase(Locale.US)
                // Only extract formats Coil renders natively
                if (ext !in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")) return@forEach
                val safeName = zipPath.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val outFile = File(docMediaDir, safeName)
                if (!outFile.exists() || outFile.length() != bytes.size.toLong()) {
                    outFile.writeBytes(bytes)
                }
                val absPath = outFile.absolutePath.replace('\\', '/')
                result[zipPath] = if (absPath.startsWith("/")) "file://$absPath" else "file:///$absPath"
            }
        }
        return result
    }

    private fun normalizeWordPartPath(target: String): String {
        val clean = target.replace('\\', '/').trim().removePrefix("/")
        val lower = clean.lowercase(Locale.US)
        return when {
            lower.startsWith("word/") -> lower
            lower.startsWith("../") -> lower.removePrefix("../")
            else -> "word/$lower"
        }
    }

    private fun parseRels(bytes: ByteArray?): Map<String, RelTarget> {
        if (bytes == null) return emptyMap()
        val out = mutableMapOf<String, RelTarget>()
        runCatching {
            val p = newParser(bytes)
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && localName(p.name) == "Relationship") {
                    val id = attr(p, "Id")
                    val target = attr(p, "Target")
                    val external = attr(p, "TargetMode").equals("External", true)
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                        out[id] = RelTarget(target = target, external = external)
                    }
                }
                ev = p.next()
            }
        }
        return out
    }

    private fun parseSectPr(p: XmlPullParser, theme: DocxThemeAndStyles.ThemeData, sect: SectInfo) {
        var inPgBorders = false
        var depth = 1
        while (depth > 0) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            val tag = localName(p.name)
            when (ev) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (tag) {
                        "pgSz" -> {
                            var w = attr(p, "w")?.toFloatOrNull()?.div(20f)
                            var h = attr(p, "h")?.toFloatOrNull()?.div(20f)
                            val land = attr(p, "orient").equals("landscape", true)
                            if (land && w != null && h != null && h > w) { val t = w; w = h; h = t }
                            if (w != null && w > 100f) sect.pageWidthPt = w
                            if (h != null && h > 100f) sect.pageHeightPt = h
                            sect.isLandscape = land || (w != null && h != null && w > h)
                        }
                        "pgMar" -> {
                            attr(p, "top")?.toFloatOrNull()?.let { sect.marginTopDp = twipsToDp(it).coerceIn(10f, 84f) }
                            attr(p, "bottom")?.toFloatOrNull()?.let { sect.marginBottomDp = twipsToDp(it).coerceIn(10f, 84f) }
                            attr(p, "left")?.toFloatOrNull()?.let { sect.marginLeftDp = twipsToDp(it).coerceIn(10f, 84f) }
                            attr(p, "right")?.toFloatOrNull()?.let { sect.marginRightDp = twipsToDp(it).coerceIn(10f, 84f) }
                        }
                        "cols" -> attr(p, "num")?.toIntOrNull()?.let { sect.columnCount = it.coerceIn(1, 3) }
                        "lnNumType" -> sect.showLineNumbers = true
                        "titlePg" -> sect.differentFirstPage = parseOoxmlBool(attr(p, "val"))
                        "pgBorders" -> inPgBorders = true
                        "top", "bottom", "left", "right" -> if (inPgBorders) {
                            parseBorderEdge(p, theme)?.takeIf { !it.isNone }?.let { edge ->
                                sect.hasPageBorder = true
                                sect.pageBorderColorHex = edge.colorHex
                                sect.pageBorderWidthDp = edge.widthDp
                            }
                        }
                        "headerReference" -> {
                            val rType = attr(p, "type")?.lowercase(Locale.US) ?: "default"
                            val rid = attr(p, "id")
                            if (rType == "first") sect.headerFirstRid = rid
                            else if (rType == "default") sect.headerDefaultRid = rid
                        }
                        "footerReference" -> {
                            val rType = attr(p, "type")?.lowercase(Locale.US) ?: "default"
                            val rid = attr(p, "id")
                            if (rType == "first") sect.footerFirstRid = rid
                            else if (rType == "default") sect.footerDefaultRid = rid
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (tag == "pgBorders") inPgBorders = false
                    depth--
                }
            }
        }
    }

    private fun skipSubtree(p: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            val ev = p.next()
            when (ev) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return
            }
        }
    }

    // Reads a top-level <w:p> element returning the paragraph block plus any embedded images or text-box blocks in exact document order
    private fun readTopLevelParagraph(
        p: XmlPullParser,
        theme: DocxThemeAndStyles.ThemeData,
        stylesheet: DocxThemeAndStyles.StylesheetData,
        numbering: DocxThemeAndStyles.NumberingResolver,
        rels: Map<String, RelTarget>,
        extractedMediaUris: Map<String, String>,
        contentWidthPt: Float,
        prevStyleId: String?,
        sect: SectInfo
    ): List<ParsedPara> {
        var pPr = ParaProps()
        val runs = mutableListOf<RawRun>()
        val embeddedExtras = mutableListOf<DocBlock>()
        var hasLeadingPageBreak = false
        var hasTrailingPageBreak = false
        var firstHyperlinkUrl: String? = null

        var curRunProps = RunProps()
        var curRunText = StringBuilder()
        var inPPr = false
        var inPBdr = false
        var inNumPr = false
        var inRun = false
        var inRPr = false
        var inText = false
        var curExtentWpt = 0f
        var curExtentHpt = 0f
        var curShapePreset = ""
        var curShapeFillHex: String? = null
        var curShapeGradientEndHex: String? = null
        var curShapeHasStroke = false
        var curShapeStrokeHex: String? = null
        var curShapeStrokeWidthDp = 0f
        var curShapeExplicitNoFill = false
        var curShapeHasShadow = false
        var curShapeRotationDeg = 0f
        var curFloatingAlign = ""
        var inShapeProps = false
        var inShapeLn = false
        var inSolidFill = false
        var inGradFill = false
        var inDrawing = false
        var inPict = false
        var inAnchor = false
        var inPositionH = false
        var inPosAlign = false

        fun flushRun() {
            if (curRunText.isNotEmpty()) {
                val txt = cleanWordText(curRunText.toString())
                if (txt.isNotEmpty() && curRunProps.vanish != true) {
                    runs.add(RawRun(txt, curRunProps))
                }
                curRunText = StringBuilder()
            }
        }

        var depth = 1
        while (depth > 0) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            val tag = localName(p.name)
            when (ev) {
                XmlPullParser.START_TAG -> {
                    when (tag) {
                        "Fallback", "instrText", "delText", "del", "moveFrom", "proofErr", "rPrChange", "pPrChange" -> {
                            skipSubtree(p)
                            continue
                        }
                        "sectPr" -> {
                            val prevDefaultHdr = sect.headerDefaultRid
                            val prevDefaultFtr = sect.footerDefaultRid
                            parseSectPr(p, theme, sect)
                            if (sect.headerDefaultRid == null) sect.headerDefaultRid = prevDefaultHdr
                            if (sect.footerDefaultRid == null) sect.footerDefaultRid = prevDefaultFtr
                            hasTrailingPageBreak = true
                            continue
                        }
                        "txbxContent" -> {
                            flushRun()
                            val wRatio = if (curExtentWpt > 4f) (curExtentWpt / contentWidthPt).coerceIn(0.22f, 1.0f) else 0f
                            val hDp = if (curExtentHpt > 4f) (curExtentHpt * 0.78f).coerceIn(24f, 360f) else 0f
                            val txbxBlocks = readTextBoxBlocks(
                                p = p,
                                theme = theme,
                                stylesheet = stylesheet,
                                numbering = numbering,
                                shapePreset = curShapePreset,
                                shapeFillHex = if (curShapeExplicitNoFill) null else curShapeFillHex,
                                shapeGradientEndHex = if (curShapeExplicitNoFill) null else curShapeGradientEndHex,
                                shapeStrokeHex = if (curShapeHasStroke) curShapeStrokeHex else null,
                                shapeStrokeWidthDp = if (curShapeHasStroke) curShapeStrokeWidthDp else 0f,
                                shapeWidthRatio = wRatio,
                                shapeHeightDp = hDp,
                                shapeHasShadow = curShapeHasShadow,
                                shapeRotationDeg = curShapeRotationDeg,
                                floatingAlign = curFloatingAlign
                            )
                            embeddedExtras.addAll(txbxBlocks)
                            continue
                        }
                        else -> depth++
                    }

                    when (tag) {
                        "drawing" -> {
                            inDrawing = true
                            curExtentWpt = 0f; curExtentHpt = 0f
                            curShapePreset = ""
                            curShapeFillHex = null; curShapeGradientEndHex = null
                            curShapeHasStroke = false; curShapeStrokeHex = null; curShapeStrokeWidthDp = 0f
                            curShapeExplicitNoFill = false
                            curShapeHasShadow = false; curShapeRotationDeg = 0f
                            curFloatingAlign = ""
                            inAnchor = false; inPositionH = false; inPosAlign = false
                        }
                        "pict" -> {
                            inPict = true
                            curShapePreset = ""
                            curShapeFillHex = null; curShapeGradientEndHex = null
                            curShapeHasStroke = false; curShapeStrokeHex = null; curShapeStrokeWidthDp = 0f
                            curShapeExplicitNoFill = false
                            curShapeHasShadow = false; curShapeRotationDeg = 0f
                            curFloatingAlign = ""
                        }
                        "anchor" -> if (inDrawing) inAnchor = true
                        "positionH" -> if (inAnchor) inPositionH = true
                        "align" -> if (inPositionH) inPosAlign = true
                        "shape", "rect", "roundrect", "oval" -> if (inPict) {
                            curShapePreset = when (tag) {
                                "roundrect" -> "roundRect"
                                "oval" -> "ellipse"
                                else -> "rect"
                            }
                            val filled = attr(p, "filled")
                            val stroked = attr(p, "stroked")
                            if (filled.equals("f", true) || filled.equals("false", true)) curShapeExplicitNoFill = true
                            else normalizeHex6(attr(p, "fillcolor"))?.let { curShapeFillHex = it }
                            if (stroked.equals("f", true) || stroked.equals("false", true)) curShapeHasStroke = false
                            else normalizeHex6(attr(p, "strokecolor"))?.let {
                                curShapeHasStroke = true
                                curShapeStrokeHex = it
                            }
                        }
                        "textpath" -> if (inPict) {
                            val artText = attr(p, "string")?.trim().orEmpty()
                            if (artText.isNotEmpty() && !isDecorativeTextureText(artText)) {
                                flushRun()
                                embeddedExtras.add(
                                    DocBlock(
                                        type = DocBlockType.TEXT_BOX,
                                        text = artText,
                                        isWordArt = true,
                                        isExplicitStyle = true,
                                        shapeFillHex = if (curShapeExplicitNoFill) "" else curShapeFillHex.orEmpty(),
                                        shapeGradientEndHex = curShapeGradientEndHex.orEmpty(),
                                        shapeStrokeHex = if (curShapeHasStroke) curShapeStrokeHex.orEmpty() else "",
                                        shapeHasShadow = true,
                                        floatingAlign = curFloatingAlign.ifBlank { "center" },
                                        style = TextFormatStyle(
                                            fontSizeSp = 22f,
                                            bold = true,
                                            align = HorizontalAlign.CENTER,
                                            spaceBeforeDp = 4f,
                                            spaceAfterDp = 6
                                        )
                                    )
                                )
                            }
                        }
                        "prstGeom" -> if (inDrawing || inShapeProps) {
                            val prst = attr(p, "prst")?.trim().orEmpty()
                            if (prst.isNotEmpty()) curShapePreset = prst
                        }
                        "xfrm" -> if (inShapeProps) {
                            val rawRot = attr(p, "rot")?.toFloatOrNull()
                            if (rawRot != null) {
                                var deg = (rawRot / 60000f) % 360f
                                if (deg > 180f) deg -= 360f
                                if (deg < -180f) deg += 360f
                                curShapeRotationDeg = deg
                            }
                        }
                        "outerShdw" -> if (inShapeProps || inDrawing) curShapeHasShadow = true
                        "spPr" -> if (inDrawing) inShapeProps = true
                        "ln" -> if (inShapeProps) {
                            inShapeLn = true
                            curShapeHasStroke = true
                            val wEmu = attr(p, "w")?.toFloatOrNull()
                            if (wEmu != null && wEmu > 0f) {
                                curShapeStrokeWidthDp = ((wEmu / 12700f) * 0.78f).coerceIn(0.5f, 4.5f)
                            }
                        }
                        "noFill" -> {
                            if (inShapeLn) curShapeHasStroke = false
                            else if (inShapeProps) curShapeExplicitNoFill = true
                        }
                        "solidFill" -> if (inShapeProps) inSolidFill = true
                        "gradFill" -> if (inShapeProps) inGradFill = true
                        "srgbClr" -> if (inSolidFill || inGradFill) {
                            normalizeHex6(attr(p, "val"))?.let { hex ->
                                when {
                                    inShapeLn -> curShapeStrokeHex = hex
                                    inGradFill -> {
                                        if (curShapeFillHex == null) curShapeFillHex = hex
                                        else curShapeGradientEndHex = hex
                                    }
                                    else -> curShapeFillHex = hex
                                }
                            }
                        }
                        "schemeClr" -> if (inSolidFill || inGradFill) {
                            val sc = attr(p, "val")
                            theme.colors[sc]?.let { hex ->
                                when {
                                    inShapeLn -> curShapeStrokeHex = hex
                                    inGradFill -> {
                                        if (curShapeFillHex == null) curShapeFillHex = hex
                                        else curShapeGradientEndHex = hex
                                    }
                                    else -> curShapeFillHex = hex
                                }
                            }
                        }
                        "extent" -> if (inDrawing) {
                            val cx = attr(p, "cx")?.toFloatOrNull()?.div(12700f) ?: 0f
                            val cy = attr(p, "cy")?.toFloatOrNull()?.div(12700f) ?: 0f
                            if (cx > 4f && cy > 4f) { curExtentWpt = cx; curExtentHpt = cy }
                        }
                        "blip", "imagedata" -> {
                            val rid = attr(p, "embed") ?: attr(p, "id") ?: attr(p, "link")
                            val rel = rid?.let { rels[it] }
                            if (rel != null && !rel.external) {
                                val path = normalizeWordPartPath(rel.target)
                                val uri = extractedMediaUris[path]
                                if (uri != null) {
                                    flushRun()
                                    val wRatio = if (curExtentWpt > 4f) (curExtentWpt / contentWidthPt).coerceIn(0.15f, 1.0f) else 0f
                                    val aspect = if (curExtentWpt > 4f && curExtentHpt > 4f) (curExtentWpt / curExtentHpt).coerceIn(0.25f, 6.0f) else 0f
                                    val effAlign = when (curFloatingAlign.lowercase(Locale.US)) {
                                        "right" -> HorizontalAlign.RIGHT
                                        "center" -> HorizontalAlign.CENTER
                                        "left" -> HorizontalAlign.LEFT
                                        else -> pPr.align ?: HorizontalAlign.CENTER
                                    }
                                    embeddedExtras.add(
                                        DocBlock(
                                            type = DocBlockType.IMAGE,
                                            text = "",
                                            imageUri = uri,
                                            imageWidthRatio = wRatio,
                                            imageAspectRatio = aspect,
                                            floatingAlign = curFloatingAlign,
                                            shapeRotationDeg = curShapeRotationDeg,
                                            shapeHasShadow = curShapeHasShadow,
                                            isExplicitStyle = true,
                                            style = TextFormatStyle(align = effAlign, spaceAfterDp = 4)
                                        )
                                    )
                                }
                            }
                        }
                        "hyperlink" -> {
                            val rid = attr(p, "id")
                            val rel = rid?.let { rels[it] }
                            if (rel != null && rel.external && firstHyperlinkUrl == null) {
                                firstHyperlinkUrl = rel.target
                            }
                        }
                        "pPr" -> inPPr = true
                        "pBdr" -> if (inPPr) inPBdr = true
                        "numPr" -> if (inPPr) inNumPr = true
                        "pageBreakBefore" -> if (inPPr && parseOoxmlBool(attr(p, "val"))) hasLeadingPageBreak = true
                        "contextualSpacing" -> if (inPPr) pPr = pPr.copy(contextualSpacing = parseOoxmlBool(attr(p, "val")))
                        "top", "bottom", "left", "right" -> if (inPBdr) {
                            parseBorderEdge(p, theme)?.let { edge ->
                                pPr = when (tag) {
                                    "top" -> pPr.copy(borderTop = edge)
                                    "bottom" -> pPr.copy(borderBottom = edge)
                                    "left" -> pPr.copy(borderLeft = edge)
                                    "right" -> pPr.copy(borderRight = edge)
                                    else -> pPr
                                }
                            }
                        }
                        "ilvl" -> if (inNumPr) attr(p, "val")?.toIntOrNull()?.let { pPr = pPr.copy(numLevel = it) }
                        "numId" -> if (inNumPr) attr(p, "val")?.let { pPr = pPr.copy(numId = it) }
                        "pStyle" -> if (inPPr) pPr = pPr.copy(styleId = attr(p, "val"))
                        "jc" -> if (inPPr) pPr = pPr.copy(align = mapAlignment(attr(p, "val")))
                        "spacing" -> if (inPPr) {
                            val bPt = attr(p, "before")?.toFloatOrNull()?.div(20f)
                            val aPt = attr(p, "after")?.toFloatOrNull()?.div(20f)
                            val lv = attr(p, "line")?.toFloatOrNull()
                            val lr = attr(p, "lineRule")?.lowercase(Locale.US)
                            val lm = if (lv != null && (lr == null || lr == "auto")) (lv / 240f).coerceIn(0.85f, 2.8f) else null
                            val lh = if (lv != null && (lr == "exact" || lr == "atleast")) lv / 20f else null
                            pPr = pPr.copy(
                                spaceBeforePt = bPt ?: pPr.spaceBeforePt,
                                spaceAfterPt = aPt ?: pPr.spaceAfterPt,
                                lineMult = lm ?: pPr.lineMult,
                                lineHeightPt = lh ?: pPr.lineHeightPt
                            )
                        }
                        "ind" -> if (inPPr) {
                            pPr = pPr.copy(
                                leftIndTwips = (attr(p, "left") ?: attr(p, "start"))?.toFloatOrNull() ?: pPr.leftIndTwips,
                                rightIndTwips = (attr(p, "right") ?: attr(p, "end"))?.toFloatOrNull() ?: pPr.rightIndTwips,
                                firstLineTwips = attr(p, "firstLine")?.toFloatOrNull() ?: pPr.firstLineTwips,
                                hangingTwips = attr(p, "hanging")?.toFloatOrNull() ?: pPr.hangingTwips
                            )
                        }
                        "shd" -> {
                            val fill = theme.resolveFill(p)
                            if (fill != null) {
                                if (inRPr) curRunProps = curRunProps.copy(highlightHex = fill)
                                else if (inPPr) pPr = pPr.copy(shadingHex = fill)
                            }
                        }
                        "r" -> {
                            flushRun()
                            inRun = true
                            curRunProps = RunProps()
                        }
                        "rPr" -> if (inRun) inRPr = true
                        "rStyle" -> if (inRPr && inRun) {
                            val charStyle = stylesheet.resolveCharStyle(attr(p, "val"))
                            curRunProps = charStyle.merge(curRunProps)
                        }
                        "b" -> if (inRPr) curRunProps = curRunProps.copy(bold = parseOoxmlBool(attr(p, "val")))
                        "i" -> if (inRPr) curRunProps = curRunProps.copy(italic = parseOoxmlBool(attr(p, "val")))
                        "u" -> if (inRPr) {
                            val uv = attr(p, "val")
                            curRunProps = curRunProps.copy(underline = uv == null || !uv.equals("none", true))
                        }
                        "strike", "dstrike" -> if (inRPr) curRunProps = curRunProps.copy(strikethrough = parseOoxmlBool(attr(p, "val")))
                        "caps" -> if (inRPr) curRunProps = curRunProps.copy(allCaps = parseOoxmlBool(attr(p, "val")))
                        "vanish" -> if (inRPr) curRunProps = curRunProps.copy(vanish = parseOoxmlBool(attr(p, "val")))
                        "sz", "szCs" -> if (inRPr) {
                            val pt = attr(p, "val")?.toFloatOrNull()?.div(2f)
                            if (pt != null && pt in 4f..144f) {
                                if (tag == "sz" || curRunProps.fontSizePt == null) curRunProps = curRunProps.copy(fontSizePt = pt)
                            }
                        }
                        "rFonts" -> if (inRPr) theme.resolveFont(p)?.let { curRunProps = curRunProps.copy(fontFamily = it) }
                        "color" -> if (inRPr) theme.resolveColor(p)?.let { curRunProps = curRunProps.copy(colorHex = it) }
                        "highlight" -> if (inRPr) mapWordHighlight(attr(p, "val"))?.let { curRunProps = curRunProps.copy(highlightHex = it) }
                        "vertAlign" -> if (inRPr) when (attr(p, "val")?.lowercase(Locale.US)) {
                            "superscript" -> curRunProps = curRunProps.copy(superscript = true)
                            "subscript" -> curRunProps = curRunProps.copy(subscript = true)
                        }
                        "tab" -> if (inRun) curRunText.append('\t') else runs.add(RawRun("\t", RunProps()))
                        "cr" -> if (inRun) curRunText.append('\n')
                        "noBreakHyphen" -> if (inRun) curRunText.append('-')
                        "br" -> {
                            val brType = attr(p, "type")?.lowercase(Locale.US)
                            if (brType == "page") hasTrailingPageBreak = true
                            else if (inRun) curRunText.append('\n')
                        }
                        "sym" -> {
                            val glyph = mapWordSymbolGlyph(attr(p, "char"))
                            if (inRun) curRunText.append(glyph) else runs.add(RawRun(glyph, RunProps()))
                        }
                        "t" -> if (inRun) inText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = p.text ?: ""
                    if (inPosAlign && txt.isNotBlank()) {
                        val a = txt.trim().lowercase(Locale.US)
                        if (a in setOf("left", "center", "right")) curFloatingAlign = a
                    } else if (inText && inRun) {
                        curRunText.append(txt)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (tag) {
                        "t" -> inText = false
                        "align" -> inPosAlign = false
                        "positionH" -> inPositionH = false
                        "anchor" -> inAnchor = false
                        "gradFill" -> inGradFill = false
                        "solidFill" -> inSolidFill = false
                        "ln" -> inShapeLn = false
                        "spPr" -> inShapeProps = false
                        "drawing" -> inDrawing = false
                        "pict" -> inPict = false
                        "pBdr" -> inPBdr = false
                        "numPr" -> inNumPr = false
                        "pPr" -> inPPr = false
                        "rPr" -> inRPr = false
                        "r" -> { flushRun(); inRun = false }
                    }
                    depth--
                }
            }
        }
        flushRun()

        val results = mutableListOf<ParsedPara>()
        if (hasLeadingPageBreak) {
            results.add(ParsedPara(DocBlock(type = DocBlockType.PAGE_BREAK), null, false))
        }

        val fullText = buildString { runs.forEach { append(it.text) } }
        val isDecorative = fullText.isNotEmpty() && isDecorativeTextureText(fullText)

        if (!isDecorative) {
            val mainBlock = buildDocBlockFromRuns(
                runs = runs,
                rawPPr = pPr,
                stylesheet = stylesheet,
                numbering = numbering,
                prevStyleId = prevStyleId,
                hyperlinkUrl = firstHyperlinkUrl,
                forceSkipIfBlankAndHasExtras = embeddedExtras.isNotEmpty()
            )
            if (mainBlock != null) {
                results.add(ParsedPara(mainBlock, pPr.styleId, pPr.contextualSpacing ?: false, trailingPageBreak = false))
            }
        }

        embeddedExtras.forEach { extra ->
            results.add(ParsedPara(extra, null, false, trailingPageBreak = false))
        }

        if (hasTrailingPageBreak) {
            if (results.isEmpty()) {
                results.add(ParsedPara(DocBlock(type = DocBlockType.PAGE_BREAK), null, false))
            } else {
                val last = results.last()
                results[results.lastIndex] = last.copy(trailingPageBreak = true)
            }
        }
        return results
    }

    // Parses inner <w:txbxContent> paragraphs preserving full formatting and real parent shape geometry/gradient/shadow
    private fun readTextBoxBlocks(
        p: XmlPullParser,
        theme: DocxThemeAndStyles.ThemeData,
        stylesheet: DocxThemeAndStyles.StylesheetData,
        numbering: DocxThemeAndStyles.NumberingResolver,
        shapePreset: String = "",
        shapeFillHex: String? = null,
        shapeGradientEndHex: String? = null,
        shapeStrokeHex: String? = null,
        shapeStrokeWidthDp: Float = 0f,
        shapeWidthRatio: Float = 0f,
        shapeHeightDp: Float = 0f,
        shapeHasShadow: Boolean = false,
        shapeRotationDeg: Float = 0f,
        floatingAlign: String = ""
    ): List<DocBlock> {
        val innerBlocks = mutableListOf<DocBlock>()
        var depth = 1
        while (depth > 0) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            val tag = localName(p.name)
            when (ev) {
                XmlPullParser.START_TAG -> {
                    if (tag == "Fallback") { skipSubtree(p); continue }
                    if (tag == "p") {
                        val parsed = readTopLevelParagraph(
                            p = p,
                            theme = theme,
                            stylesheet = stylesheet,
                            numbering = numbering,
                            rels = emptyMap(),
                            extractedMediaUris = emptyMap(),
                            contentWidthPt = 420f,
                            prevStyleId = null,
                            sect = SectInfo()
                        )
                        parsed.forEach { it.block?.let { b -> if (b.text.isNotBlank()) innerBlocks.add(b) } }
                        continue
                    }
                    depth++
                }
                XmlPullParser.END_TAG -> depth--
            }
        }
        if (innerBlocks.isEmpty()) return emptyList()
        val combinedText = innerBlocks.joinToString("\n") { it.text }
        if (isDecorativeTextureText(combinedText)) return emptyList()

        val validFill = shapeFillHex?.takeUnless { it.equals("#FFFFFF", true) }.orEmpty()
        val validGradEnd = shapeGradientEndHex.orEmpty()
        val hasShapeVisual = shapePreset.isNotBlank() || validFill.isNotEmpty() || validGradEnd.isNotEmpty() ||
            shapeStrokeHex != null || shapeHasShadow || shapeRotationDeg != 0f

        // Collapse multi-line text inside a vector shape into ONE unified editable TEXT_BOX block
        // so rounded boxes, ovals, arrows, diamonds, and callouts stay intact as a single MS Word object
        if (hasShapeVisual && innerBlocks.size <= 8) {
            val first = innerBlocks.first()
            return listOf(
                first.copy(
                    type = DocBlockType.TEXT_BOX,
                    text = combinedText,
                    inlineSpans = if (innerBlocks.size == 1) first.inlineSpans else emptyList(),
                    shapePreset = shapePreset.ifBlank { "rect" },
                    shapeFillHex = validFill,
                    shapeGradientEndHex = validGradEnd,
                    shapeStrokeHex = shapeStrokeHex.orEmpty(),
                    shapeStrokeWidthDp = shapeStrokeWidthDp,
                    shapeWidthRatio = shapeWidthRatio,
                    shapeHeightDp = shapeHeightDp,
                    shapeHasShadow = shapeHasShadow,
                    shapeRotationDeg = shapeRotationDeg,
                    floatingAlign = floatingAlign,
                    borderColorHex = shapeStrokeHex.orEmpty(),
                    style = first.style.copy(
                        paragraphShadingHex = first.style.paragraphShadingHex.ifBlank { validFill }
                    ),
                    isExplicitStyle = true
                )
            )
        }

        // Plain multi-paragraph text flow fallback (preserves per-paragraph styling without boxing everything)
        return innerBlocks.mapIndexed { idx, blk ->
            blk.copy(
                style = blk.style.copy(
                    paragraphShadingHex = blk.style.paragraphShadingHex.ifBlank { validFill },
                    paragraphBorder = blk.style.paragraphBorder || (shapeStrokeHex != null && idx == 0 && innerBlocks.size == 1)
                ),
                borderColorHex = blk.borderColorHex.ifBlank { shapeStrokeHex.orEmpty() },
                borderTop = blk.borderTop || (shapeStrokeHex != null && idx == 0),
                borderBottom = blk.borderBottom || (shapeStrokeHex != null && idx == innerBlocks.lastIndex),
                borderLeft = blk.borderLeft || (shapeStrokeHex != null),
                borderRight = blk.borderRight || (shapeStrokeHex != null),
                isExplicitStyle = true
            )
        }
    }

    private fun buildDocBlockFromRuns(
        runs: List<RawRun>,
        rawPPr: ParaProps,
        stylesheet: DocxThemeAndStyles.StylesheetData,
        numbering: DocxThemeAndStyles.NumberingResolver,
        prevStyleId: String?,
        hyperlinkUrl: String? = null,
        forceSkipIfBlankAndHasExtras: Boolean = false
    ): DocBlock? {
        val fullText = buildString { runs.forEach { append(it.text) } }
        val (styleRPr, stylePPr) = stylesheet.resolveParagraphStyle(rawPPr.styleId)
        val effPPr = stylePPr.merge(rawPPr)
        val styleDef = rawPPr.styleId?.let { stylesheet.styles[it] }
        val sidLow = rawPPr.styleId?.lowercase(Locale.US).orEmpty()
        val sNameLow = styleDef?.name?.lowercase(Locale.US).orEmpty()

        val hasHorizontalRule = fullText.isBlank() &&
            effPPr.borderBottom != null && !effPPr.borderBottom.isNone &&
            (effPPr.borderTop == null || effPPr.borderTop.isNone) &&
            (effPPr.borderLeft == null || effPPr.borderLeft.isNone)
        if (hasHorizontalRule) {
            return DocBlock(
                type = DocBlockType.DIVIDER,
                borderColorHex = effPPr.borderBottom?.colorHex.orEmpty(),
                borderWidthDp = effPPr.borderBottom?.widthDp ?: 0.8f,
                isExplicitStyle = true
            )
        }
        if (fullText.isBlank() && forceSkipIfBlankAndHasExtras) return null

        // Resolve numbering marker from numbering.xml when present
        val effNumId = effPPr.numId?.takeIf { it != "0" && it.isNotBlank() }
        val effNumLvl = (effPPr.numLevel ?: 0).coerceIn(0, 4)
        var listMarker = ""
        var listIsBullet = false
        var numLeftTwips: Float? = null
        var numHangTwips: Float? = null
        if (effNumId != null && fullText.isNotBlank()) {
            val (isBul, marker, spec) = numbering.resolve(effNumId, effNumLvl)
            listIsBullet = isBul
            listMarker = marker
            numLeftTwips = spec.leftTwips
            numHangTwips = spec.hangingTwips
        }

        val blockType = when {
            listMarker.isNotEmpty() -> if (listIsBullet) DocBlockType.BULLET else DocBlockType.NUMBERED
            sidLow == "title" || sNameLow == "title" -> DocBlockType.TITLE
            sidLow == "subtitle" || sNameLow == "subtitle" -> DocBlockType.SUBTITLE
            sidLow == "heading1" || sidLow == "heading 1" || sNameLow == "heading 1" -> DocBlockType.HEADING_1
            sidLow == "heading2" || sidLow == "heading 2" || sNameLow == "heading 2" -> DocBlockType.HEADING_2
            sidLow == "heading3" || sidLow == "heading 3" || sNameLow == "heading 3" -> DocBlockType.HEADING_3
            sidLow == "quote" || sidLow == "intensequote" || sNameLow == "quote" -> DocBlockType.QUOTE
            else -> DocBlockType.PARAGRAPH
        }

        val resolvedRuns = runs.map { it.text to styleRPr.merge(it.rPr) }
        val visibleRuns = resolvedRuns.filter { it.first.isNotBlank() }

        val baseSizePt = visibleRuns.mapNotNull { it.second.fontSizePt }
            .groupBy { it }.maxByOrNull { it.value.size }?.key
            ?: styleRPr.fontSizePt ?: 11f
        val baseFontFam = visibleRuns.mapNotNull { it.second.fontFamily }
            .groupBy { it }.maxByOrNull { it.value.size }?.key
            ?: styleRPr.fontFamily ?: "Calibri"

        val allBold = visibleRuns.isNotEmpty() && visibleRuns.all { it.second.bold == true }
        val allItalic = visibleRuns.isNotEmpty() && visibleRuns.all { it.second.italic == true }
        val allUnder = visibleRuns.isNotEmpty() && visibleRuns.all { it.second.underline == true }
        val allStrike = visibleRuns.isNotEmpty() && visibleRuns.all { it.second.strikethrough == true }
        val allCaps = visibleRuns.isNotEmpty() && visibleRuns.all { it.second.allCaps == true }
        val uniqueColors = visibleRuns.map { it.second.colorHex }.distinct()
        val baseColorHex = if (uniqueColors.size == 1) uniqueColors.first().orEmpty() else styleRPr.colorHex.orEmpty()

        val inlineSpans = buildInlineSpans(resolvedRuns, baseSizePt, baseFontFam, allBold, allItalic, allUnder, allStrike, baseColorHex)

        // Exact contextual spacing collapse (matches MS Word behavior between identical-style paragraphs)
        val sameStyleAsPrev = prevStyleId != null && prevStyleId == rawPPr.styleId
        val useContextual = effPPr.contextualSpacing == true && sameStyleAsPrev
        val spaceBeforeDp = if (useContextual) 0f else twipsToDp((effPPr.spaceBeforePt ?: 0f) * 20f).coerceIn(0f, 40f)
        val spaceAfterDp = if (useContextual) 0 else twipsToDp((effPPr.spaceAfterPt ?: 0f) * 20f).roundToInt().coerceIn(0, 36)

        val lineSpacing = when {
            effPPr.lineHeightPt != null && baseSizePt > 1f -> (effPPr.lineHeightPt / baseSizePt).coerceIn(0.95f, 2.6f)
            effPPr.lineMult != null -> effPPr.lineMult.coerceIn(0.95f, 2.6f)
            else -> 1.12f
        }

        val leftTw = effPPr.leftIndTwips ?: numLeftTwips ?: 0f
        val hangTw = effPPr.hangingTwips ?: numHangTwips
        val leftIndDp = twipsToDp(leftTw).coerceIn(0f, 200f)
        val rightIndDp = twipsToDp(effPPr.rightIndTwips ?: 0f).coerceIn(0f, 160f)
        val firstLineDp = when {
            hangTw != null && hangTw > 0f -> -twipsToDp(hangTw).roundToInt().coerceIn(0, 80)
            effPPr.firstLineTwips != null && effPPr.firstLineTwips > 0f -> twipsToDp(effPPr.firstLineTwips).roundToInt().coerceIn(0, 80)
            else -> 0
        }

        val bTop = effPPr.borderTop?.takeIf { !it.isNone }
        val bBot = effPPr.borderBottom?.takeIf { !it.isNone }
        val bLeft = effPPr.borderLeft?.takeIf { !it.isNone }
        val bRight = effPPr.borderRight?.takeIf { !it.isNone }
        val anyBox = bTop != null && bBot != null && bLeft != null && bRight != null
        val borderColor = (bTop ?: bBot ?: bLeft ?: bRight)?.colorHex.orEmpty()
        val borderWidth = (bTop ?: bBot ?: bLeft ?: bRight)?.widthDp ?: 0.6f
        val validShd = effPPr.shadingHex?.takeUnless { it.equals("#FFFFFF", true) }.orEmpty()

        return DocBlock(
            type = blockType,
            text = fullText,
            style = TextFormatStyle(
                fontFamily = baseFontFam,
                fontSizeSp = baseSizePt.coerceIn(7f, 56f),
                bold = allBold,
                italic = allItalic,
                underline = allUnder,
                strikethrough = allStrike,
                allCaps = allCaps,
                textColorHex = baseColorHex,
                paragraphShadingHex = validShd,
                paragraphBorder = anyBox,
                align = effPPr.align ?: HorizontalAlign.LEFT,
                lineSpacing = lineSpacing,
                firstLineIndentDp = firstLineDp,
                leftIndentDp = leftIndDp,
                rightIndentDp = rightIndDp,
                spaceBeforeDp = spaceBeforeDp,
                spaceAfterDp = spaceAfterDp,
                indentLevel = if (listMarker.isNotEmpty() && leftIndDp == 0f) effNumLvl else 0
            ),
            inlineSpans = inlineSpans,
            listMarker = listMarker,
            borderColorHex = borderColor,
            borderWidthDp = borderWidth,
            borderTop = bTop != null,
            borderBottom = bBot != null,
            borderLeft = bLeft != null,
            borderRight = bRight != null,
            isExplicitStyle = true,
            hyperlinkUrl = hyperlinkUrl
        )
    }

    private fun buildInlineSpans(
        resolvedRuns: List<Pair<String, RunProps>>,
        baseSizePt: Float,
        baseFontFam: String,
        allBold: Boolean,
        allItalic: Boolean,
        allUnder: Boolean,
        allStrike: Boolean,
        baseColorHex: String
    ): List<InlineSpan> {
        val spans = mutableListOf<InlineSpan>()
        var cursor = 0
        for ((seg, r) in resolvedRuns) {
            val len = seg.length
            if (len <= 0) continue
            val rb = r.bold == true
            val ri = r.italic == true
            val ru = r.underline == true
            val rs = r.strikethrough == true
            val rc = r.colorHex.orEmpty()
            val rhl = r.highlightHex.orEmpty()
            val rsz = r.fontSizePt
            val rfam = r.fontFamily
            val rsup = r.superscript == true
            val rsub = r.subscript == true

            val db = if (rb != allBold) rb else null
            val di = if (ri != allItalic) ri else null
            val du = if (ru != allUnder) ru else null
            val ds = if (rs != allStrike) rs else null
            val dc = if (rc.isNotEmpty() && rc != baseColorHex) rc else null
            val dhl = if (rhl.isNotEmpty()) rhl else null
            val dsz = if (rsz != null && abs(rsz - baseSizePt) >= 0.5f) (rsz * 0.82f).coerceIn(6.5f, 48f) else null
            val dfam = if (rfam != null && rfam != baseFontFam) rfam else null
            val dsup = if (rsup) true else null
            val dsub = if (rsub) true else null

            if (db != null || di != null || du != null || ds != null || dc != null || dhl != null || dsz != null || dfam != null || dsup != null || dsub != null) {
                spans.add(
                    InlineSpan(
                        start = cursor,
                        end = cursor + len,
                        bold = db,
                        italic = di,
                        underline = du,
                        strikethrough = ds,
                        textColorHex = dc,
                        highlightColorHex = dhl,
                        fontSizeSp = dsz,
                        fontFamily = dfam,
                        superscript = dsup,
                        subscript = dsub
                    )
                )
            }
            cursor += len
        }
        return spans
    }

    // ========================================================================
    // RICH OOXML TABLE PARSER (gridCol widths, gridSpan, vMerge rowSpan, borders, fills, inline runs)
    // ========================================================================

    private data class MutableRawCell(
        val text: String,
        val colSpan: Int,
        var rowSpan: Int = 1,
        val vMerge: String? = null,
        var isContinuation: Boolean = false,
        val bgColorHex: String = "",
        val textColorHex: String = "",
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val fontSizeSp: Float = 0f,
        val fontFamily: String = "",
        val align: HorizontalAlign = HorizontalAlign.LEFT,
        val vAlign: VerticalAlign = VerticalAlign.TOP,
        val inlineSpans: List<InlineSpan> = emptyList(),
        val borders: Map<String, BorderEdge> = emptyMap()
    )

    private fun readRichTable(
        p: XmlPullParser,
        theme: DocxThemeAndStyles.ThemeData,
        stylesheet: DocxThemeAndStyles.StylesheetData,
        numbering: DocxThemeAndStyles.NumberingResolver,
        rels: Map<String, RelTarget>
    ): DocBlock? {
        val gridColsTwips = mutableListOf<Float>()
        val tblBorders = mutableMapOf<String, BorderEdge>()
        var tblStyleId: String? = null
        var tblAlign = HorizontalAlign.LEFT
        var tblWidthPct = 100f
        var padTopDp = 3f; var padBotDp = 3f; var padLeftDp = 5f; var padRightDp = 5f

        val rawRows = mutableListOf<MutableList<MutableRawCell>>()
        val headerFlags = mutableListOf<Boolean>()
        var curRow = mutableListOf<MutableRawCell>()
        var curRowIsHeader = false

        var inTblPr = false
        var inTblBorders = false
        var inTblCellMar = false
        var inTrPr = false
        var inTcPr = false
        var inTcBorders = false
        var inTcMar = false
        var inCell = false

        var cellColSpan = 1
        var cellVMerge: String? = null
        var cellFillHex = ""
        var cellVAlign = VerticalAlign.TOP
        var cellBorders = mutableMapOf<String, BorderEdge>()
        val cellParagraphs = mutableListOf<DocBlock>()

        var depth = 1
        while (depth > 0) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            val tag = localName(p.name)
            when (ev) {
                XmlPullParser.START_TAG -> {
                    if (tag == "Fallback") { skipSubtree(p); continue }
                    if (inCell && tag == "p") {
                        val inner = readTopLevelParagraph(p, theme, stylesheet, numbering, rels, emptyMap(), 360f, null, SectInfo())
                        inner.forEach { it.block?.let(cellParagraphs::add) }
                        continue
                    }
                    if (inCell && tag == "tbl") {
                        // Flatten nested table cleanly as text lines inside parent cell
                        val nested = readRichTable(p, theme, stylesheet, numbering, rels)
                        nested?.tableRows?.forEach { nr ->
                            cellParagraphs.add(DocBlock(text = nr.filter { it.isNotBlank() }.joinToString(" | ")))
                        }
                        continue
                    }
                    depth++
                    when (tag) {
                        "tblPr" -> if (!inCell) inTblPr = true
                        "tblStyle" -> if (inTblPr && !inCell) tblStyleId = attr(p, "val")
                        "tblW" -> if (inTblPr && !inCell) {
                            val wVal = attr(p, "w")?.toFloatOrNull()
                            val wType = attr(p, "type")?.lowercase(Locale.US)
                            if (wVal != null && wVal > 0f && wType == "pct") {
                                tblWidthPct = (wVal / 50f).coerceIn(25f, 100f)
                            }
                        }
                        "jc" -> if (inTblPr && !inCell) tblAlign = mapAlignment(attr(p, "val"))
                        "gridCol" -> if (!inCell) attr(p, "w")?.toFloatOrNull()?.let { if (it > 0f) gridColsTwips.add(it) }
                        "tblBorders" -> if (!inCell) inTblBorders = true
                        "tblCellMar" -> if (!inCell) inTblCellMar = true
                        "tr" -> { curRow = mutableListOf(); curRowIsHeader = false }
                        "trPr" -> if (!inCell) inTrPr = true
                        "tblHeader" -> if (inTrPr) curRowIsHeader = parseOoxmlBool(attr(p, "val"))
                        "tc" -> {
                            inCell = true
                            cellColSpan = 1; cellVMerge = null; cellFillHex = ""; cellVAlign = VerticalAlign.TOP
                            cellBorders = mutableMapOf(); cellParagraphs.clear()
                        }
                        "tcPr" -> if (inCell) inTcPr = true
                        "tcBorders" -> if (inTcPr) inTcBorders = true
                        "tcMar" -> if (inTcPr) inTcMar = true
                        "gridSpan" -> if (inTcPr) attr(p, "val")?.toIntOrNull()?.let { cellColSpan = it.coerceIn(1, 24) }
                        "vMerge" -> if (inTcPr) cellVMerge = if (attr(p, "val").equals("restart", true)) "restart" else "continue"
                        "vAlign" -> if (inTcPr) cellVAlign = when (attr(p, "val")?.lowercase(Locale.US)) {
                            "center" -> VerticalAlign.MIDDLE
                            "bottom" -> VerticalAlign.BOTTOM
                            else -> VerticalAlign.TOP
                        }
                        "shd" -> if (inTcPr) theme.resolveFill(p)?.takeUnless { it.equals("#FFFFFF", true) }?.let { cellFillHex = it }
                        "top", "bottom", "left", "right", "insideH", "insideV" -> {
                            if (inTblCellMar && !inCell) {
                                val dp = attr(p, "w")?.toFloatOrNull()?.let { twipsToDp(it).coerceIn(1f, 16f) }
                                if (dp != null) when (tag) {
                                    "top" -> padTopDp = dp
                                    "bottom" -> padBotDp = dp
                                    "left" -> padLeftDp = dp
                                    "right" -> padRightDp = dp
                                }
                            } else if (!inTcMar) {
                                val edge = parseBorderEdge(p, theme)
                                if (edge != null) {
                                    if (inTcBorders) cellBorders[tag] = edge
                                    else if (inTblBorders) tblBorders[tag] = edge
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (tag) {
                        "tblPr" -> if (!inCell) inTblPr = false
                        "tblBorders" -> if (!inCell) inTblBorders = false
                        "tblCellMar" -> if (!inCell) inTblCellMar = false
                        "trPr" -> if (!inCell) inTrPr = false
                        "tcMar" -> inTcMar = false
                        "tcBorders" -> inTcBorders = false
                        "tcPr" -> inTcPr = false
                        "tc" -> if (inCell) {
                            curRow.add(mergeCellParagraphs(cellParagraphs, cellColSpan, cellVMerge, cellFillHex, cellVAlign, cellBorders))
                            inCell = false
                        }
                        "tr" -> if (curRow.isNotEmpty()) {
                            rawRows.add(curRow)
                            headerFlags.add(curRowIsHeader)
                        }
                    }
                    depth--
                }
            }
        }
        if (rawRows.isEmpty()) return null

        // Merge table style borders below inline tblBorders
        val tblStyle = stylesheet.resolveTableStyle(tblStyleId)
        val effTblBorders = mutableMapOf<String, BorderEdge>()
        tblStyle?.tblBorders?.let { effTblBorders.putAll(it) }
        effTblBorders.putAll(tblBorders)

        // Resolve vertical cell merges (vMerge restart -> continue) into exact rowSpan values
        for (rIdx in rawRows.indices) {
            var colCursor = 0
            for (cell in rawRows[rIdx]) {
                if (cell.vMerge == "restart") {
                    var span = 1
                    var rr = rIdx + 1
                    while (rr < rawRows.size) {
                        var cc = 0
                        val target = rawRows[rr].firstOrNull { cand ->
                            val match = cc == colCursor
                            cc += cand.colSpan
                            match
                        }
                        if (target != null && target.vMerge == "continue") {
                            target.isContinuation = true
                            span++
                            rr++
                        } else break
                    }
                    cell.rowSpan = span
                } else if (cell.vMerge == "continue") {
                    cell.isContinuation = true
                }
                colCursor += cell.colSpan
            }
        }

        // Convert raw gridCol twips into normalized proportional percentages summing to 1.0f
        val maxGridCols = rawRows.maxOfOrNull { row -> row.sumOf { it.colSpan } } ?: 1
        val colWidthsPct = if (gridColsTwips.isNotEmpty()) {
            val total = gridColsTwips.sum().coerceAtLeast(1f)
            gridColsTwips.map { (it / total).coerceAtLeast(0.03f) }.let { list ->
                val sum = list.sum().coerceAtLeast(1f)
                list.map { it / sum }
            }
        } else {
            List(maxGridCols) { 1f / maxGridCols.toFloat() }
        }

        val fallbackColor = effTblBorders.values.firstOrNull { !it.isNone }?.colorHex
            ?: if (tblStyleId?.contains("grid", true) == true) "#475569" else ""
        val fallbackWidth = effTblBorders.values.firstOrNull { !it.isNone }?.widthDp ?: 0.5f
        val anyTblVisibleBorder = effTblBorders.values.any { !it.isNone } ||
            rawRows.any { row -> row.any { c -> c.borders.values.any { !it.isNone } } } ||
            (effTblBorders.isEmpty() && tblStyleId?.contains("grid", true) == true)
        val defaultEdge = if (anyTblVisibleBorder) {
            BorderEdge(colorHex = fallbackColor.ifBlank { "#94A3B8" }, widthDp = fallbackWidth, isNone = false)
        } else {
            BorderEdge(isNone = true)
        }

        val richCells = rawRows.mapIndexed { rIdx, row ->
            val isFirstRow = rIdx == 0
            row.mapIndexed { cIdx, c ->
                val bTop = (c.borders["top"] ?: if (rIdx == 0) effTblBorders["top"] else effTblBorders["insideH"]) ?: defaultEdge
                val bBot = (c.borders["bottom"] ?: if (rIdx + c.rowSpan >= rawRows.size) effTblBorders["bottom"] else effTblBorders["insideH"]) ?: defaultEdge
                val bLeft = (c.borders["left"] ?: if (cIdx == 0) effTblBorders["left"] else effTblBorders["insideV"]) ?: defaultEdge
                val bRight = (c.borders["right"] ?: if (cIdx == row.lastIndex) effTblBorders["right"] else effTblBorders["insideV"]) ?: defaultEdge
                val effBg = c.bgColorHex.ifBlank { if (isFirstRow) tblStyle?.firstRowFillHex.orEmpty() else "" }
                val effTextColor = c.textColorHex.ifBlank { if (isFirstRow && effBg.isNotBlank()) tblStyle?.firstRowTextColorHex.orEmpty() else "" }
                DocTableCell(
                    text = c.text,
                    colSpan = c.colSpan,
                    rowSpan = c.rowSpan,
                    isMergedContinuation = c.isContinuation,
                    bgColorHex = effBg,
                    textColorHex = effTextColor,
                    bold = c.bold || (isFirstRow && tblStyle?.firstRowBold == true),
                    italic = c.italic,
                    underline = c.underline,
                    fontSizeSp = c.fontSizeSp,
                    fontFamily = c.fontFamily,
                    align = c.align,
                    vAlign = c.vAlign,
                    inlineSpans = c.inlineSpans,
                    borderTop = bTop.encode(),
                    borderBottom = bBot.encode(),
                    borderLeft = bLeft.encode(),
                    borderRight = bRight.encode()
                )
            }
        }

        val plainRows = richCells.map { row -> row.map { if (it.isMergedContinuation) "" else it.text } }
        val hasRealHeader = headerFlags.firstOrNull() == true || (tblStyle?.firstRowFillHex != null || tblStyle?.firstRowBold == true)

        return DocBlock(
            type = DocBlockType.TABLE,
            tableRows = plainRows,
            tableCells = richCells,
            tableColWidthsPct = colWidthsPct,
            tableWidthPct = tblWidthPct,
            tableAlign = tblAlign,
            tableCellPadH = (padLeftDp + padRightDp) / 2f,
            tableCellPadV = (padTopDp + padBotDp) / 2f,
            tableBorderColorHex = fallbackColor.ifBlank { "#94A3B8" },
            tableBorderWidthDp = fallbackWidth,
            tableHasBorders = anyTblVisibleBorder,
            tableHeaderStyled = hasRealHeader,
            tableBandedRows = false,
            isExplicitStyle = true
        )
    }

    private fun mergeCellParagraphs(
        paras: List<DocBlock>,
        colSpan: Int,
        vMerge: String?,
        bgHex: String,
        vAlign: VerticalAlign,
        borders: Map<String, BorderEdge>
    ): MutableRawCell {
        val nonTrailing = paras.dropLastWhile { it.text.isEmpty() }
        if (nonTrailing.isEmpty()) {
            return MutableRawCell("", colSpan, vMerge = vMerge, bgColorHex = bgHex, vAlign = vAlign, borders = borders)
        }
        val sb = StringBuilder()
        val combinedSpans = mutableListOf<InlineSpan>()
        val firstStyle = nonTrailing.first().style
        val allBold = nonTrailing.all { it.style.bold }
        val allItalic = nonTrailing.all { it.style.italic }
        val allUnder = nonTrailing.all { it.style.underline }
        val uniqueColors = nonTrailing.map { it.style.textColorHex }.distinct()
        val baseColor = if (uniqueColors.size == 1) uniqueColors.first() else ""

        nonTrailing.forEachIndexed { idx, para ->
            if (idx > 0) sb.append('\n')
            val startOff = sb.length
            val linePrefix = if (para.listMarker.isNotBlank()) "${para.listMarker} " else ""
            sb.append(linePrefix)
            val textStart = sb.length
            sb.append(para.text)
            if (para.text.isNotEmpty()) {
                val paraBoldDiff = if (para.style.bold != allBold) para.style.bold else null
                val paraItalicDiff = if (para.style.italic != allItalic) para.style.italic else null
                val paraColorDiff = if (para.style.textColorHex.isNotEmpty() && para.style.textColorHex != baseColor) para.style.textColorHex else null
                if (paraBoldDiff != null || paraItalicDiff != null || paraColorDiff != null) {
                    combinedSpans.add(InlineSpan(textStart, textStart + para.text.length, bold = paraBoldDiff, italic = paraItalicDiff, textColorHex = paraColorDiff))
                }
                para.inlineSpans.forEach { sp ->
                    combinedSpans.add(sp.copy(start = sp.start + textStart, end = sp.end + textStart))
                }
            } else if (startOff > 0) {
                // Keep intentional blank line inside cell
            }
        }

        return MutableRawCell(
            text = sb.toString(),
            colSpan = colSpan,
            vMerge = vMerge,
            bgColorHex = bgHex,
            textColorHex = baseColor,
            bold = allBold,
            italic = allItalic,
            underline = allUnder,
            fontSizeSp = firstStyle.fontSizeSp.coerceIn(7f, 24f),
            fontFamily = firstStyle.fontFamily,
            align = firstStyle.align,
            vAlign = vAlign,
            inlineSpans = combinedSpans,
            borders = borders
        )
    }

    private fun extractCleanHeaderFooterText(xmlBytes: ByteArray): String {
        val sb = StringBuilder()
        runCatching {
            val p = newParser(xmlBytes)
            var inText = false
            var inInstr = false
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                val tag = localName(p.name)
                when (ev) {
                    XmlPullParser.START_TAG -> when (tag) {
                        "Fallback", "pict" -> { skipSubtree(p); continue }
                        "instrText" -> inInstr = true
                        "t" -> if (!inInstr) inText = true
                        "tab" -> if (!inInstr && sb.isNotEmpty()) sb.append("  ")
                    }
                    XmlPullParser.TEXT -> if (inText && !inInstr) sb.append(p.text ?: "")
                    XmlPullParser.END_TAG -> when (tag) {
                        "instrText" -> inInstr = false
                        "t" -> inText = false
                    }
                }
                ev = p.next()
            }
        }
        return cleanWordText(sb.toString()).trim()
    }

    private fun extractHeaderWatermark(xmlBytes: ByteArray?): String {
        if (xmlBytes == null) return ""
        var wm = ""
        runCatching {
            val p = newParser(xmlBytes)
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && localName(p.name) == "textpath") {
                    val str = attr(p, "string")?.trim().orEmpty()
                    if (str.isNotBlank() && str.length <= 40) {
                        wm = cleanWordText(str)
                        break
                    }
                }
                ev = p.next()
            }
        }
        return wm
    }

    private fun detectPaperSize(wPt: Float?, hPt: Float?): String {
        if (wPt == null || hPt == null) return "A4"
        val shortSide = minOf(wPt, hPt)
        val longSide = maxOf(wPt, hPt)
        return when {
            abs(shortSide - 420f) < 25f -> "A5"
            abs(longSide - 1008f) < 30f -> "Legal"
            abs(shortSide - 612f) < 16f && abs(longSide - 792f) < 20f -> "Letter"
            else -> "A4"
        }
    }
}
