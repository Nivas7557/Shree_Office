package shree.office.data.cache

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import shree.office.model.DocDocument
import shree.office.model.SheetWorkbook
import java.io.File

// Repository abstracting the local Room parse cache with strict file size/mtime freshness validation
class DocumentCacheRepository(
    private val dao: DocumentCacheDao,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
) {
    val cachedEntriesMeta: Flow<List<CachedDocumentMeta>> = dao.observeAllMeta()
    val totalCacheBytes: Flow<Long?> = dao.observeTotalCacheBytes()

    companion object {
        private const val TYPE_DOC = "DOC"
        private const val TYPE_SHEET = "SHEET"
        // Keep cached rows safely below Android's 2 MB SQLite CursorWindow ceiling to prevent crashes and memory spikes.
        private const val MAX_SINGLE_PAYLOAD_BYTES = 1536 * 1024L
        private const val MAX_CACHED_FILES = 40
    }

    // Computes UTF-8 encoded length directly from the String without allocating a temporary ByteArray copy.
    private fun utf8ByteLength(text: String): Long {
        var count = 0L
        var i = 0
        while (i < text.length) {
            val ch = text[i].code
            count += when {
                ch <= 0x7F -> 1L
                ch <= 0x7FF -> 2L
                ch in 0xD800..0xDBFF -> {
                    i++
                    4L
                }
                else -> 3L
            }
            i++
        }
        return count
    }

    suspend fun getFreshDoc(file: File): DocDocument? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val entry = dao.getByPath(file.absolutePath) ?: return@withContext null
        if (entry.fileType != TYPE_DOC ||
            entry.sourceSizeBytes != file.length() ||
            entry.sourceLastModified != file.lastModified()
        ) {
            return@withContext null
        }
        runCatching { json.decodeFromString<DocDocument>(entry.payloadJson) }.getOrNull()
    }

    suspend fun putDoc(file: File, doc: DocDocument) = withContext(Dispatchers.IO) {
        if (!file.exists() || doc.hasLoadError) return@withContext
        runCatching {
            val encoded = json.encodeToString(doc)
            val byteSize = utf8ByteLength(encoded)
            if (byteSize > MAX_SINGLE_PAYLOAD_BYTES) return@runCatching
            dao.upsert(
                CachedDocumentEntity(
                    filePath = file.absolutePath,
                    fileType = TYPE_DOC,
                    sourceSizeBytes = file.length(),
                    sourceLastModified = file.lastModified(),
                    payloadJson = encoded,
                    payloadSizeBytes = byteSize,
                    itemCount = doc.blocks.size
                )
            )
            dao.pruneOldEntries(MAX_CACHED_FILES)
        }
    }

    suspend fun getFreshSheet(file: File): SheetWorkbook? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val entry = dao.getByPath(file.absolutePath) ?: return@withContext null
        if (entry.fileType != TYPE_SHEET ||
            entry.sourceSizeBytes != file.length() ||
            entry.sourceLastModified != file.lastModified()
        ) {
            return@withContext null
        }
        runCatching { json.decodeFromString<SheetWorkbook>(entry.payloadJson) }.getOrNull()
    }

    suspend fun putSheet(file: File, workbook: SheetWorkbook) = withContext(Dispatchers.IO) {
        if (!file.exists() || workbook.sheets.isEmpty()) return@withContext
        val cellCount = workbook.sheets.sumOf { it.cells.size }
        if (cellCount > 25_000) return@withContext
        runCatching {
            val encoded = json.encodeToString(workbook)
            val byteSize = utf8ByteLength(encoded)
            if (byteSize > MAX_SINGLE_PAYLOAD_BYTES) return@runCatching
            dao.upsert(
                CachedDocumentEntity(
                    filePath = file.absolutePath,
                    fileType = TYPE_SHEET,
                    sourceSizeBytes = file.length(),
                    sourceLastModified = file.lastModified(),
                    payloadJson = encoded,
                    payloadSizeBytes = byteSize,
                    itemCount = cellCount
                )
            )
            dao.pruneOldEntries(MAX_CACHED_FILES)
        }
    }

    suspend fun invalidate(filePath: String) = withContext(Dispatchers.IO) {
        runCatching { dao.deleteByPath(filePath) }
    }

    suspend fun getTotalCacheMb(): Float = withContext(Dispatchers.IO) {
        val bytes = dao.getTotalCacheBytes() ?: 0L
        bytes / (1024f * 1024f)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        runCatching { dao.clearAll() }
    }
}
