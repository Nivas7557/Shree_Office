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
        private const val MAX_SINGLE_PAYLOAD_BYTES = 4 * 1024 * 1024L // Guard against SQLite CursorWindow limits
        private const val MAX_CACHED_FILES = 60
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
            val byteSize = encoded.toByteArray(Charsets.UTF_8).size.toLong()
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
        if (!file.exists()) return@withContext
        runCatching {
            val encoded = json.encodeToString(workbook)
            val byteSize = encoded.toByteArray(Charsets.UTF_8).size.toLong()
            if (byteSize > MAX_SINGLE_PAYLOAD_BYTES) return@runCatching
            val cellCount = workbook.sheets.sumOf { it.cells.size }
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
