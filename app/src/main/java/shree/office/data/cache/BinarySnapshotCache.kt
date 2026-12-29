package shree.office.data.cache

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import shree.office.model.DocDocument
import shree.office.model.SheetWorkbook
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.security.MessageDigest

/**
 * Zero-dependency memory-mapped (mmap) binary snapshot cache for parsed OOXML documents and workbooks.
 *
 * Binary layout (big-endian):
 *   [0..3]   Magic bytes: "SOBS" (Shree Office Binary Snapshot)
 *   [4..7]   Format version (Int)
 *   [8..15]  Source file length in bytes (Long)
 *   [16..23] Source file lastModified timestamp in ms (Long)
 *   [24..27] UTF-8 JSON payload length in bytes (Int)
 *   [28..]   UTF-8 JSON payload
 *
 * Repeat opens map the snapshot read-only via FileChannel.map(READ_ONLY, 0, size) and verify
 * magic, version, source length, and lastModified before decoding — avoiding ZIP & XML reparsing.
 */
class BinarySnapshotCache(
    cacheRootDir: File,
    private val json: Json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = false
    }
) {
    private val snapshotDir = File(cacheRootDir, "snapshots")

    fun getFreshDoc(sourceFile: File): DocDocument? {
        if (!sourceFile.exists() || !sourceFile.isFile) return null
        val payload = readFreshPayload(sourceFile, KIND_DOC) ?: return null
        return runCatching {
            json.decodeFromString<DocDocument>(payload)
        }.getOrNull()
    }

    fun putDoc(sourceFile: File, doc: DocDocument): Boolean {
        if (!sourceFile.exists() || doc.hasLoadError) return false
        return runCatching {
            val bytes = json.encodeToString(doc).toByteArray(Charsets.UTF_8)
            writeSnapshotAtomic(sourceFile, KIND_DOC, bytes)
        }.getOrDefault(false)
    }

    fun getFreshSheet(sourceFile: File): SheetWorkbook? {
        if (!sourceFile.exists() || !sourceFile.isFile) return null
        val payload = readFreshPayload(sourceFile, KIND_SHEET) ?: return null
        return runCatching {
            json.decodeFromString<SheetWorkbook>(payload).takeIf { it.sheets.isNotEmpty() }
        }.getOrNull()
    }

    fun putSheet(sourceFile: File, workbook: SheetWorkbook): Boolean {
        if (!sourceFile.exists() || workbook.sheets.isEmpty()) return false
        val totalCells = workbook.sheets.sumOf { it.cells.size }
        if (totalCells > MAX_CACHED_SHEET_CELLS) return false
        return runCatching {
            val bytes = json.encodeToString(workbook).toByteArray(Charsets.UTF_8)
            writeSnapshotAtomic(sourceFile, KIND_SHEET, bytes)
        }.getOrDefault(false)
    }

    fun invalidate(sourceFile: File) {
        runCatching { snapshotFileFor(sourceFile, KIND_DOC).delete() }
        runCatching { snapshotFileFor(sourceFile, KIND_SHEET).delete() }
    }

    fun clearAll(): Int {
        val files = snapshotDir.listFiles() ?: return 0
        var deleted = 0
        for (f in files) {
            if (f.isFile && runCatching { f.delete() }.getOrDefault(false)) deleted++
        }
        return deleted
    }

    internal fun snapshotFileFor(sourceFile: File, kind: String): File {
        val normalized = runCatching { sourceFile.canonicalPath }.getOrElse { sourceFile.absolutePath }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$kind::$normalized".toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(28)
        return File(snapshotDir, "${kind}_${hex}.bin")
    }

    private fun readFreshPayload(sourceFile: File, kind: String): String? {
        val snap = snapshotFileFor(sourceFile, kind)
        if (!snap.exists() || !snap.isFile) return null
        val snapSize = snap.length()
        if (snapSize < HEADER_BYTES || snapSize > MAX_SNAPSHOT_BYTES) return null

        val expectedLen = sourceFile.length()
        val expectedMod = sourceFile.lastModified()

        return runCatching {
            RandomAccessFile(snap, "r").use { raf ->
                val channel = raf.channel
                val mapped = channel.map(FileChannel.MapMode.READ_ONLY, 0L, snapSize)
                if (mapped.remaining() < HEADER_BYTES) return null
                for (b in MAGIC) {
                    if (mapped.get() != b) return null
                }
                val version = mapped.int
                val recordedLen = mapped.long
                val recordedMod = mapped.long
                val payloadLen = mapped.int

                if (version != FORMAT_VERSION) return null
                if (recordedLen != expectedLen || recordedMod != expectedMod) return null
                if (payloadLen <= 0 || payloadLen > mapped.remaining()) return null

                val payloadBytes = ByteArray(payloadLen)
                mapped.get(payloadBytes)
                String(payloadBytes, Charsets.UTF_8)
            }
        }.getOrNull()
    }

    private fun writeSnapshotAtomic(sourceFile: File, kind: String, payloadBytes: ByteArray): Boolean {
        if (payloadBytes.isEmpty() || payloadBytes.size + HEADER_BYTES > MAX_SNAPSHOT_BYTES) return false
        if (!snapshotDir.exists()) snapshotDir.mkdirs()

        val target = snapshotFileFor(sourceFile, kind)
        val tmp = File(snapshotDir, "${target.name}.${System.nanoTime()}.tmp")
        val header = ByteBuffer.allocate(HEADER_BYTES).apply {
            put(MAGIC)
            putInt(FORMAT_VERSION)
            putLong(sourceFile.length())
            putLong(sourceFile.lastModified())
            putInt(payloadBytes.size)
        }.array()

        return try {
            FileOutputStream(tmp).use { out ->
                out.write(header)
                out.write(payloadBytes)
                out.flush()
                runCatching { out.fd.sync() }
            }
            if (target.exists() && !tmp.renameTo(target)) {
                target.delete()
                tmp.renameTo(target)
            } else if (!target.exists()) {
                tmp.renameTo(target)
            } else {
                true
            }
        } catch (_: Exception) {
            runCatching { tmp.delete() }
            false
        }
    }

    companion object {
        private val MAGIC = byteArrayOf('S'.code.toByte(), 'O'.code.toByte(), 'B'.code.toByte(), 'S'.code.toByte())
        private const val FORMAT_VERSION = 2
        private const val HEADER_BYTES = 4 + 4 + 8 + 8 + 4 // 28 bytes
        private const val MAX_SNAPSHOT_BYTES = 16L * 1024L * 1024L // 16 MB safety ceiling to prevent 3x heap spikes
        private const val MAX_CACHED_SHEET_CELLS = 60_000
        internal const val KIND_DOC = "doc"
        internal const val KIND_SHEET = "sheet"
    }
}
