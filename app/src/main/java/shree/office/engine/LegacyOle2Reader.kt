package shree.office.engine

import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.SlideDeck
import shree.office.model.SlideElement
import shree.office.model.SlideElementKind
import shree.office.model.SlidePage
import shree.office.model.Worksheet
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

// Pure-Kotlin bounds-checked Microsoft Compound Binary File (CFBF / OLE2) parser
// supporting legacy .doc (WordDocument), .xls (BIFF8 Workbook/Book), and .ppt (PowerPoint Document).
object LegacyOle2Reader {
    private const val MAX_FILE_BYTES = 16 * 1024 * 1024
    private const val MAX_SECTORS = 65_536
    private const val MAX_STREAM_BYTES = 12 * 1024 * 1024
    private const val MAX_CELLS_PER_SHEET = 25_000
    private const val MAX_TEXT_BLOCKS = 2_000
    private const val MAX_SLIDES = 200

    private const val FREE_SECT = -1
    private const val END_OF_CHAIN = -2
    private const val HEADER_SIZE = 512
    private const val DIR_ENTRY_SIZE = 128

    // Detects Microsoft OLE2 magic header: D0 CF 11 E0 A1 B1 1A E1
    fun isOle2(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        return bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte() &&
            bytes[4] == 0xA1.toByte() &&
            bytes[5] == 0xB1.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0xE1.toByte()
    }

    // Internal representation of one CFBF directory entry
    private data class DirEntry(
        val name: String,
        val objectType: Int,
        val startSector: Int,
        val streamSize: Long
    )

    // Minimal CFBF archive reader supporting standard FAT, DIFAT, mini-FAT, and mini-stream
    private class CompoundFile(private val data: ByteArray) {
        private val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        private val sectorSize: Int
        private val miniSectorSize: Int
        private val miniStreamCutoff: Int
        private val fat: IntArray
        private val miniFat: IntArray
        private val entries: List<DirEntry>
        private val miniStreamBytes: ByteArray

        init {
            require(data.size in HEADER_SIZE..MAX_FILE_BYTES) { "Unsupported OLE2 file size" }
            val sectorShift = u16(30)
            val miniShift = u16(32)
            require(sectorShift in 9..12) { "Unsupported OLE2 sector shift: $sectorShift" }
            require(miniShift in 4..sectorShift) { "Unsupported OLE2 mini-sector shift: $miniShift" }
            sectorSize = 1 shl sectorShift
            miniSectorSize = 1 shl miniShift
            val fatSectorCount = i32(44).coerceIn(0, MAX_SECTORS)
            val firstDirSector = i32(48)
            miniStreamCutoff = i32(56).takeIf { it > 0 } ?: 4096
            val firstMiniFatSector = i32(60)
            val miniFatSectorCount = i32(64).coerceIn(0, MAX_SECTORS)
            val firstDifatSector = i32(68)
            val difatSectorCount = i32(72).coerceIn(0, MAX_SECTORS)

            // Collect FAT sector numbers from header DIFAT (109 entries) + chained DIFAT sectors
            val fatSectorIds = ArrayList<Int>(fatSectorCount.coerceAtLeast(16))
            for (i in 0 until 109) {
                val sid = i32(76 + i * 4)
                if (sid >= 0) fatSectorIds.add(sid)
            }
            var difatSid = firstDifatSector
            var difatSteps = 0
            val intsPerSector = sectorSize / 4
            while (difatSid >= 0 && difatSteps < difatSectorCount && fatSectorIds.size < fatSectorCount) {
                val off = sectorOffset(difatSid) ?: break
                for (i in 0 until intsPerSector - 1) {
                    val sid = safeI32(off + i * 4)
                    if (sid >= 0 && fatSectorIds.size < fatSectorCount) fatSectorIds.add(sid)
                }
                difatSid = safeI32(off + (intsPerSector - 1) * 4)
                difatSteps++
            }

            // Build flat FAT table capped at MAX_SECTORS entries
            val fatList = ArrayList<Int>(fatSectorIds.size * intsPerSector)
            for (sid in fatSectorIds) {
                val off = sectorOffset(sid) ?: continue
                for (i in 0 until intsPerSector) {
                    if (fatList.size >= MAX_SECTORS) break
                    fatList.add(safeI32(off + i * 4))
                }
            }
            fat = fatList.toIntArray()

            // Parse directory stream entries
            val dirBytes = readFatChain(firstDirSector, MAX_STREAM_BYTES.toLong())
            val parsedEntries = ArrayList<DirEntry>()
            val entryCount = dirBytes.size / DIR_ENTRY_SIZE
            val dirBuf = ByteBuffer.wrap(dirBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until entryCount) {
                val base = i * DIR_ENTRY_SIZE
                val nameLenBytes = (dirBuf.getShort(base + 64).toInt() and 0xFFFF).coerceIn(0, 64)
                val objType = dirBuf.get(base + 66).toInt() and 0xFF
                if (objType == 0 || nameLenBytes < 2) continue
                val cleanLen = (nameLenBytes - 2).coerceAtLeast(0)
                val name = String(dirBytes, base, cleanLen, Charsets.UTF_16LE)
                val startSec = dirBuf.getInt(base + 116)
                val sizeLow = dirBuf.getInt(base + 120).toLong() and 0xFFFFFFFFL
                val sizeHigh = if (sectorShift == 12) (dirBuf.getInt(base + 124).toLong() and 0xFFFFFFFFL) else 0L
                val fullSize = ((sizeHigh shl 32) or sizeLow).coerceIn(0L, MAX_STREAM_BYTES.toLong())
                parsedEntries.add(DirEntry(name, objType, startSec, fullSize))
            }
            entries = parsedEntries

            // Build mini-FAT and root mini-stream if present
            val miniFatList = ArrayList<Int>()
            if (firstMiniFatSector >= 0 && miniFatSectorCount > 0) {
                val mfBytes = readFatChain(firstMiniFatSector, (miniFatSectorCount.toLong() * sectorSize).coerceAtMost(MAX_STREAM_BYTES.toLong()))
                val mfBuf = ByteBuffer.wrap(mfBytes).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until mfBytes.size / 4) {
                    if (miniFatList.size >= MAX_SECTORS) break
                    miniFatList.add(mfBuf.getInt(i * 4))
                }
            }
            miniFat = miniFatList.toIntArray()
            val rootEntry = entries.firstOrNull { it.objectType == 5 }
            miniStreamBytes = if (rootEntry != null && rootEntry.startSector >= 0 && rootEntry.streamSize > 0) {
                readFatChain(rootEntry.startSector, rootEntry.streamSize)
            } else {
                ByteArray(0)
            }
        }

        // Reads a named stream (case-insensitive) from either standard FAT or mini-stream
        fun readStream(name: String): ByteArray? {
            val entry = entries.firstOrNull { it.objectType == 2 && it.name.equals(name, ignoreCase = true) } ?: return null
            if (entry.streamSize <= 0 || entry.startSector < 0) return ByteArray(0)
            return if (entry.streamSize < miniStreamCutoff && miniStreamBytes.isNotEmpty() && miniFat.isNotEmpty()) {
                readMiniChain(entry.startSector, entry.streamSize)
            } else {
                readFatChain(entry.startSector, entry.streamSize)
            }
        }

        private fun readFatChain(startSector: Int, expectedSize: Long): ByteArray {
            if (startSector < 0) return ByteArray(0)
            val limit = expectedSize.coerceIn(0L, MAX_STREAM_BYTES.toLong()).toInt()
            val out = ByteArrayOutputStream(limit.coerceAtMost(64 * 1024))
            val visited = HashSet<Int>()
            var sid = startSector
            while (sid >= 0 && sid != END_OF_CHAIN && sid != FREE_SECT && out.size() < limit && visited.add(sid)) {
                val off = sectorOffset(sid) ?: break
                val copyLen = minOf(sectorSize, limit - out.size(), data.size - off)
                if (copyLen <= 0) break
                out.write(data, off, copyLen)
                sid = if (sid in fat.indices) fat[sid] else END_OF_CHAIN
            }
            return out.toByteArray()
        }

        private fun readMiniChain(startMiniSector: Int, expectedSize: Long): ByteArray {
            val limit = expectedSize.coerceIn(0L, MAX_STREAM_BYTES.toLong()).toInt()
            val out = ByteArrayOutputStream(limit.coerceAtMost(32 * 1024))
            val visited = HashSet<Int>()
            var msid = startMiniSector
            while (msid >= 0 && msid != END_OF_CHAIN && out.size() < limit && visited.add(msid)) {
                val off = msid.toLong() * miniSectorSize.toLong()
                if (off < 0 || off >= miniStreamBytes.size) break
                val copyLen = minOf(miniSectorSize, limit - out.size(), miniStreamBytes.size - off.toInt())
                if (copyLen <= 0) break
                out.write(miniStreamBytes, off.toInt(), copyLen)
                msid = if (msid in miniFat.indices) miniFat[msid] else END_OF_CHAIN
            }
            return out.toByteArray()
        }

        private fun sectorOffset(sid: Int): Int? {
            if (sid < 0) return null
            val off = HEADER_SIZE.toLong() + sid.toLong() * sectorSize.toLong()
            return if (off in 0 until data.size.toLong()) off.toInt() else null
        }

        private fun u16(off: Int): Int = if (off + 2 <= data.size) buf.getShort(off).toInt() and 0xFFFF else 0
        private fun i32(off: Int): Int = if (off + 4 <= data.size) buf.getInt(off) else END_OF_CHAIN
        private fun safeI32(off: Int): Int = if (off >= 0 && off + 4 <= data.size) buf.getInt(off) else END_OF_CHAIN
    }

    // Parses legacy binary .doc stream into readable DocBlock paragraphs
    fun parseDoc(bytes: ByteArray, rawName: String): DocDocument {
        return try {
            val cf = CompoundFile(bytes)
            val wordStream = cf.readStream("WordDocument")
                ?: return fallbackDoc(rawName, "WordDocument stream not found (file may be encrypted).")
            val paragraphs = extractReadableDocRuns(wordStream)
            val blocks = if (paragraphs.isEmpty()) {
                listOf(DocBlock(type = DocBlockType.PARAGRAPH, text = "No readable text found in $rawName (may be password-protected)."))
            } else {
                paragraphs.take(MAX_TEXT_BLOCKS).mapIndexed { idx, line ->
                    val type = if (idx == 0 && line.length in 3..80) DocBlockType.HEADING_1 else DocBlockType.PARAGRAPH
                    DocBlock(type = type, text = line)
                }
            }
            DocDocument(blocks = blocks)
        } catch (t: Throwable) {
            fallbackDoc(rawName, "Unable to parse legacy .doc ($rawName): ${t.message ?: "unsupported variant"}.")
        }
    }

    // Extracts clean printable UTF-16LE and ASCII paragraph runs from the WordDocument binary stream
    private fun extractReadableDocRuns(stream: ByteArray): List<String> {
        val out = LinkedHashSet<String>()
        val scanLimit = minOf(stream.size, 2 * 1024 * 1024)
        // Prefer contiguous printable UTF-16LE runs (standard Word 97-2003 text storage)
        val utf16Buf = StringBuilder()
        var i = 0
        while (i + 1 < scanLimit) {
            val code = (stream[i].toInt() and 0xFF) or ((stream[i + 1].toInt() and 0xFF) shl 8)
            val ch = code.toChar()
            if (code in 0x20..0x7E || code in 0x09..0x0D || code in 0x0C00..0x0C7F) {
                utf16Buf.append(if (code == 0x0D) '\n' else ch)
            } else {
                flushDocRun(utf16Buf, out)
            }
            i += 2
        }
        flushDocRun(utf16Buf, out)
        // Fallback to Latin-1 printable runs if UTF-16LE yielded very little text
        if (out.size < 3) {
            val asciiBuf = StringBuilder()
            for (j in 0 until scanLimit) {
                val b = stream[j].toInt() and 0xFF
                if (b in 0x20..0x7E || b == 0x0D || b == 0x0A || b == 0x09) {
                    asciiBuf.append(if (b == 0x0D) '\n' else b.toChar())
                } else {
                    flushDocRun(asciiBuf, out)
                }
            }
            flushDocRun(asciiBuf, out)
        }
        return out.toList()
    }

    private fun flushDocRun(buf: StringBuilder, out: LinkedHashSet<String>) {
        if (buf.isEmpty()) return
        val raw = buf.toString()
        buf.clear()
        raw.split('\n').forEach { part ->
            val trimmed = part.trim()
            val letterCount = trimmed.count { it.isLetterOrDigit() }
            if (trimmed.length >= 6 && letterCount >= trimmed.length / 2) {
                out.add(trimmed)
            }
        }
    }

    // Parses legacy binary .xls (BIFF8) Workbook/Book stream into a multi-sheet SheetWorkbook
    fun parseXls(bytes: ByteArray, rawName: String): SheetWorkbook {
        return try {
            val cf = CompoundFile(bytes)
            val wbStream = cf.readStream("Workbook") ?: cf.readStream("Book")
                ?: return fallbackWorkbook(rawName, "BIFF Workbook stream not found (file may be encrypted).")
            parseBiff8Workbook(wbStream, rawName)
        } catch (t: Throwable) {
            fallbackWorkbook(rawName, "Unable to parse legacy .xls ($rawName): ${t.message ?: "unsupported variant"}.")
        }
    }

    // Walks BIFF8 records collecting BOUNDSHEET names, SST shared strings, and worksheet cell values
    private fun parseBiff8Workbook(stream: ByteArray, rawName: String): SheetWorkbook {
        val buf = ByteBuffer.wrap(stream).order(ByteOrder.LITTLE_ENDIAN)
        data class SheetMeta(val bofOffset: Int, val name: String)
        val sheetMetas = ArrayList<SheetMeta>()
        val sstChunks = ArrayList<ByteArray>()

        // Pass 1: Read global records (BOUNDSHEET 0x0085, SST 0x00FC + CONTINUE 0x003C)
        var pos = 0
        var lastRecType = -1
        while (pos + 4 <= stream.size) {
            val recType = buf.getShort(pos).toInt() and 0xFFFF
            val recLen = buf.getShort(pos + 2).toInt() and 0xFFFF
            val payloadStart = pos + 4
            if (payloadStart + recLen > stream.size) break
            when (recType) {
                0x0085 -> if (recLen >= 8) {
                    val bofOff = buf.getInt(payloadStart)
                    val nameLen = buf.get(payloadStart + 6).toInt() and 0xFF
                    val flags = buf.get(payloadStart + 7).toInt() and 0xFF
                    val isUtf16 = (flags and 0x01) != 0
                    val byteLen = if (isUtf16) nameLen * 2 else nameLen
                    if (payloadStart + 8 + byteLen <= payloadStart + recLen) {
                        val sName = if (isUtf16) {
                            String(stream, payloadStart + 8, byteLen, Charsets.UTF_16LE)
                        } else {
                            String(stream, payloadStart + 8, byteLen, Charsets.ISO_8859_1)
                        }.trim().ifEmpty { "Sheet${sheetMetas.size + 1}" }
                        sheetMetas.add(SheetMeta(bofOff, sName))
                    }
                }
                0x00FC -> {
                    sstChunks.add(stream.copyOfRange(payloadStart, payloadStart + recLen))
                    lastRecType = 0x00FC
                }
                0x003C -> {
                    if (lastRecType == 0x00FC) {
                        sstChunks.add(stream.copyOfRange(payloadStart, payloadStart + recLen))
                    }
                }
                0x000A -> {
                    if (sheetMetas.isNotEmpty() || sstChunks.isNotEmpty()) lastRecType = 0x000A
                }
                else -> lastRecType = recType
            }
            pos = payloadStart + recLen
        }

        val sharedStrings = if (sstChunks.isNotEmpty()) decodeSst(sstChunks) else emptyList()
        if (sheetMetas.isEmpty()) {
            return fallbackWorkbook(rawName, "No worksheets found in legacy .xls file.")
        }

        // Pass 2: Parse cell records for each worksheet substream starting at its BOF offset
        val worksheets = sheetMetas.map { meta ->
            val cells = LinkedHashMap<String, SheetCell>()
            var p = meta.bofOffset.coerceAtLeast(0)
            var started = false
            while (p + 4 <= stream.size && cells.size < MAX_CELLS_PER_SHEET) {
                val recType = buf.getShort(p).toInt() and 0xFFFF
                val recLen = buf.getShort(p + 2).toInt() and 0xFFFF
                val pay = p + 4
                if (pay + recLen > stream.size) break
                when (recType) {
                    0x0809 -> {
                        if (started) break
                        started = true
                    }
                    0x000A -> if (started) break
                    0x00FD -> if (recLen >= 10) { // LABELSST
                        val r = buf.getShort(pay).toInt() and 0xFFFF
                        val c = buf.getShort(pay + 2).toInt() and 0xFFFF
                        val sstIdx = buf.getInt(pay + 6)
                        val text = sharedStrings.getOrNull(sstIdx).orEmpty()
                        if (text.isNotEmpty()) cells[SpreadsheetUtils.toCellKey(r, c)] = SheetCell(rawValue = text)
                    }
                    0x0204 -> if (recLen >= 9) { // LABEL
                        val r = buf.getShort(pay).toInt() and 0xFFFF
                        val c = buf.getShort(pay + 2).toInt() and 0xFFFF
                        val strLen = buf.getShort(pay + 6).toInt() and 0xFFFF
                        val flags = buf.get(pay + 8).toInt() and 0xFF
                        val isUtf16 = (flags and 0x01) != 0
                        val bLen = if (isUtf16) strLen * 2 else strLen
                        if (pay + 9 + bLen <= pay + recLen) {
                            val text = if (isUtf16) String(stream, pay + 9, bLen, Charsets.UTF_16LE)
                            else String(stream, pay + 9, bLen, Charsets.ISO_8859_1)
                            cells[SpreadsheetUtils.toCellKey(r, c)] = SheetCell(rawValue = text)
                        }
                    }
                    0x0203 -> if (recLen >= 14) { // NUMBER (IEEE 754 double)
                        val r = buf.getShort(pay).toInt() and 0xFFFF
                        val c = buf.getShort(pay + 2).toInt() and 0xFFFF
                        val value = buf.getDouble(pay + 6)
                        cells[SpreadsheetUtils.toCellKey(r, c)] = SheetCell(rawValue = formatBiffNumber(value))
                    }
                    0x027E -> if (recLen >= 10) { // RK
                        val r = buf.getShort(pay).toInt() and 0xFFFF
                        val c = buf.getShort(pay + 2).toInt() and 0xFFFF
                        val rk = buf.getInt(pay + 6)
                        cells[SpreadsheetUtils.toCellKey(r, c)] = SheetCell(rawValue = formatBiffNumber(decodeRk(rk)))
                    }
                    0x00BD -> if (recLen >= 6) { // MULRK
                        val r = buf.getShort(pay).toInt() and 0xFFFF
                        val colFirst = buf.getShort(pay + 2).toInt() and 0xFFFF
                        val count = (recLen - 6) / 6
                        for (k in 0 until count) {
                            val off = pay + 4 + k * 6
                            if (off + 6 <= pay + recLen && cells.size < MAX_CELLS_PER_SHEET) {
                                val rk = buf.getInt(off + 2)
                                cells[SpreadsheetUtils.toCellKey(r, colFirst + k)] = SheetCell(rawValue = formatBiffNumber(decodeRk(rk)))
                            }
                        }
                    }
                    0x0205 -> if (recLen >= 8) { // BOOLERR
                        val r = buf.getShort(pay).toInt() and 0xFFFF
                        val c = buf.getShort(pay + 2).toInt() and 0xFFFF
                        val valByte = buf.get(pay + 6).toInt() and 0xFF
                        val isErr = (buf.get(pay + 7).toInt() and 0xFF) != 0
                        val text = if (!isErr) (if (valByte != 0) "TRUE" else "FALSE") else "#ERR!"
                        cells[SpreadsheetUtils.toCellKey(r, c)] = SheetCell(rawValue = text)
                    }
                }
                p = pay + recLen
            }
            Worksheet(name = meta.name, cells = cells)
        }
        return SheetWorkbook(sheets = worksheets)
    }

    // Decodes BIFF8 Shared String Table across SST + CONTINUE chunks
    private fun decodeSst(chunks: List<ByteArray>): List<String> {
        val result = ArrayList<String>()
        var chunkIdx = 0
        var off = 0
        fun hasByte(): Boolean {
            while (chunkIdx < chunks.size && off >= chunks[chunkIdx].size) {
                chunkIdx++
                off = 0
            }
            return chunkIdx < chunks.size
        }
        fun readU8(): Int = if (!hasByte()) 0 else chunks[chunkIdx][off++].toInt() and 0xFF
        fun readU16(): Int = readU8() or (readU8() shl 8)
        fun readI32(): Int = readU8() or (readU8() shl 8) or (readU8() shl 16) or (readU8() shl 24)
        fun skipBytes(n: Int) {
            var rem = n
            while (rem > 0 && hasByte()) {
                val avail = chunks[chunkIdx].size - off
                val take = minOf(rem, avail)
                off += take
                rem -= take
            }
        }
        if (chunks.first().size < 8) return emptyList()
        readI32() // total string refs
        val uniqueCount = readI32().coerceIn(0, 50_000)
        for (idx in 0 until uniqueCount) {
            if (!hasByte()) break
            val charCount = readU16()
            val flags = readU8()
            var isUtf16 = (flags and 0x01) != 0
            val hasRich = (flags and 0x08) != 0
            val hasExt = (flags and 0x04) != 0
            val richRuns = if (hasRich) readU16() else 0
            val extLen = if (hasExt) readI32() else 0
            val sb = StringBuilder(charCount.coerceAtMost(256))
            var remChars = charCount
            while (remChars > 0 && hasByte()) {
                // Handle encoding flip byte when a string spans a CONTINUE chunk boundary
                if (off == 0 && chunkIdx > 0 && sb.isNotEmpty()) {
                    val contFlag = readU8()
                    isUtf16 = (contFlag and 0x01) != 0
                }
                if (isUtf16) {
                    val lo = readU8()
                    val hi = readU8()
                    sb.append(((hi shl 8) or lo).toChar())
                } else {
                    sb.append(readU8().toChar())
                }
                remChars--
            }
            if (richRuns > 0) skipBytes(richRuns * 4)
            if (extLen > 0) skipBytes(extLen)
            result.add(sb.toString())
        }
        return result
    }

    // Decodes Excel BIFF8 32-bit packed RK numeric value
    private fun decodeRk(rk: Int): Double {
        val isDiv100 = (rk and 0x01) != 0
        val isInt = (rk and 0x02) != 0
        val raw = if (isInt) {
            (rk shr 2).toDouble()
        } else {
            val bits = (rk and 0xFFFFFFFC.toInt()).toLong() shl 32
            Double.fromBits(bits)
        }
        return if (isDiv100) raw / 100.0 else raw
    }

    private fun formatBiffNumber(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return ""
        return if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 10.0.pow(12)) v.toLong().toString() else v.toString()
    }

    // Parses legacy binary .ppt ("PowerPoint Document" stream) text atoms into SlideDeck pages
    fun parsePpt(bytes: ByteArray, rawName: String, baseTitle: String): SlideDeck {
        return try {
            val cf = CompoundFile(bytes)
            val pptStream = cf.readStream("PowerPoint Document")
                ?: return fallbackDeck(baseTitle, rawName, "PowerPoint Document stream not found (file may be encrypted).")
            parsePptRecords(pptStream, baseTitle, rawName)
        } catch (t: Throwable) {
            fallbackDeck(baseTitle, rawName, "Unable to parse legacy .ppt ($rawName): ${t.message ?: "unsupported variant"}.")
        }
    }

    // Recursively scans PowerPoint binary record headers for Slide containers (0x03EE) and text atoms
    private fun parsePptRecords(stream: ByteArray, baseTitle: String, rawName: String): SlideDeck {
        val buf = ByteBuffer.wrap(stream).order(ByteOrder.LITTLE_ENDIAN)
        val slidesTexts = ArrayList<List<String>>()

        fun collectTextAtoms(start: Int, end: Int, bucket: MutableList<String>) {
            var pos = start
            while (pos + 8 <= end) {
                val verInst = buf.getShort(pos).toInt() and 0xFFFF
                val recVer = verInst and 0x0F
                val recType = buf.getShort(pos + 2).toInt() and 0xFFFF
                val recLen = buf.getInt(pos + 4).toLong() and 0xFFFFFFFFL
                val childStart = pos + 8
                val childEndLong = childStart.toLong() + recLen
                if (childEndLong > end.toLong()) break
                val childEnd = childEndLong.toInt()
                when {
                    recType == 0x0FA0 && recLen in 2..65536 -> { // TextCharsAtom (UTF-16LE)
                        val txt = String(stream, childStart, recLen.toInt(), Charsets.UTF_16LE)
                            .replace('\u000B', '\n').replace('\r', '\n').trim()
                        if (txt.isNotEmpty()) bucket.add(txt)
                    }
                    recType == 0x0FA8 && recLen in 1..65536 -> { // TextBytesAtom (ISO-8859-1)
                        val txt = String(stream, childStart, recLen.toInt(), Charsets.ISO_8859_1)
                            .replace('\u000B', '\n').replace('\r', '\n').trim()
                        if (txt.isNotEmpty()) bucket.add(txt)
                    }
                    recVer == 0x0F -> collectTextAtoms(childStart, childEnd, bucket)
                }
                pos = childEnd
            }
        }

        fun scanForSlides(start: Int, end: Int) {
            var pos = start
            while (pos + 8 <= end && slidesTexts.size < MAX_SLIDES) {
                val verInst = buf.getShort(pos).toInt() and 0xFFFF
                val recVer = verInst and 0x0F
                val recType = buf.getShort(pos + 2).toInt() and 0xFFFF
                val recLen = buf.getInt(pos + 4).toLong() and 0xFFFFFFFFL
                val childStart = pos + 8
                val childEndLong = childStart.toLong() + recLen
                if (childEndLong > end.toLong()) break
                val childEnd = childEndLong.toInt()
                if (recType == 0x03EE) { // RT_Slide container
                    val bucket = ArrayList<String>()
                    collectTextAtoms(childStart, childEnd, bucket)
                    if (bucket.isNotEmpty()) slidesTexts.add(bucket)
                } else if (recVer == 0x0F) {
                    scanForSlides(childStart, childEnd)
                }
                pos = childEnd
            }
        }

        scanForSlides(0, stream.size)
        if (slidesTexts.isEmpty()) {
            return fallbackDeck(baseTitle, rawName, "No readable slide text found in legacy .ppt file.")
        }

        val pages = slidesTexts.map { texts ->
            val elements = texts.take(8).mapIndexed { idx, txt ->
                SlideElement(
                    kind = SlideElementKind.TEXT,
                    x = 0.08f,
                    y = (0.14f + idx * 0.14f).coerceAtMost(0.84f),
                    width = 0.84f,
                    height = if (idx == 0) 0.18f else 0.12f,
                    fontSizeSp = if (idx == 0) 24f else 14f,
                    bold = idx == 0,
                    text = txt
                )
            }
            SlidePage(elements = elements)
        }
        return SlideDeck(slides = pages)
    }

    private fun fallbackDoc(rawName: String, message: String) = DocDocument(
        blocks = listOf(
            DocBlock(type = DocBlockType.HEADING_1, text = rawName),
            DocBlock(type = DocBlockType.PARAGRAPH, text = message)
        )
    )

    private fun fallbackWorkbook(rawName: String, message: String) = SheetWorkbook(
        sheets = listOf(
            Worksheet(
                name = "Import Notice",
                cells = mapOf(
                    "A1" to SheetCell(rawValue = "Legacy binary .xls: $rawName"),
                    "A2" to SheetCell(rawValue = message)
                )
            )
        )
    )

    private fun fallbackDeck(baseTitle: String, rawName: String, message: String) = SlideDeck(
        slides = listOf(
            SlidePage(
                elements = listOf(
                    SlideElement(kind = SlideElementKind.TEXT, y = 0.20f, height = 0.18f, fontSizeSp = 26f, bold = true, text = baseTitle),
                    SlideElement(kind = SlideElementKind.TEXT, y = 0.44f, height = 0.28f, fontSizeSp = 15f, text = message)
                )
            )
        )
    )
}
