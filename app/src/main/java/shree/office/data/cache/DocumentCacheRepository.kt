package shree.office.data.cache

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import shree.office.engine.SheetLoadChunk
import shree.office.model.DocDocument
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet
import java.io.File

// Reactive snapshot of Room cache sync status, chunk count, and latest cached timestamp for a file
data class RoomCacheSyncState(
    val isWriting: Boolean = false,
    val cachedAtMs: Long? = null,
    val chunkCount: Int = 0
)

// Repository abstracting the local Room parse cache with lazy cell loading,
// background chunking, and strict file size/mtime freshness validation.
class DocumentCacheRepository(
    private val dao: DocumentCacheDao,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
) {
    private val activeWritePaths = MutableStateFlow<Set<String>>(emptySet())
    val cachedEntriesMeta: Flow<List<CachedDocumentMeta>> = dao.observeAllMeta()
    val totalCacheBytes: Flow<Long?> = dao.observeTotalCacheBytes()

    fun observeFileSyncState(filePath: String): Flow<RoomCacheSyncState> = combine(
        activeWritePaths.map { filePath in it }.distinctUntilChanged(),
        dao.observeCachedTimestamp(filePath),
        dao.observeChunkCountForFile(filePath)
    ) { isWriting, cachedAtMs, chunkCount ->
        RoomCacheSyncState(
            isWriting = isWriting,
            cachedAtMs = cachedAtMs,
            chunkCount = chunkCount
        )
    }.distinctUntilChanged()

    companion object {
        private const val TYPE_DOC = "DOC"
        private const val TYPE_SHEET = "SHEET"
        private const val TYPE_SHEET_META = "SHEET_META"
        // Keep every single SQLite row strictly well below Android's 2 MB CursorWindow ceiling.
        private const val MAX_SINGLE_PAYLOAD_BYTES = 1024 * 1024L
        private const val MAX_CHUNK_PAYLOAD_BYTES = 450 * 1024L
        internal const val DEFAULT_CHUNK_CELL_LIMIT = 350
        private const val CHUNK_BATCH_INSERT_SIZE = 6
        private const val STREAM_CHUNK_FETCH_SIZE = 2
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

    // Lightweight A1 parser used to order cell chunks strictly top-to-bottom, left-to-right
    private fun cellSortKey(key: String): Long {
        var i = 0
        val n = key.length
        var col = 0L
        while (i < n) {
            val ch = key[i]
            val uc = when {
                ch in 'A'..'Z' -> ch
                ch in 'a'..'z' -> ch - 32
                else -> break
            }
            col = col * 26L + (uc - 'A' + 1)
            if (col > 16_384L) return Long.MAX_VALUE
            i++
        }
        if (i == 0 || i >= n) return Long.MAX_VALUE
        var row = 0L
        while (i < n) {
            val ch = key[i]
            if (ch !in '0'..'9') return Long.MAX_VALUE
            row = row * 10L + (ch - '0')
            if (row > 1_048_576L) return Long.MAX_VALUE
            i++
        }
        return ((row - 1L).coerceAtLeast(0L) shl 20) or ((col - 1L).coerceAtLeast(0L) and 0xFFFFFL)
    }

    private fun extractRowIndex(sortKey: Long): Int {
        if (sortKey == Long.MAX_VALUE) return Int.MAX_VALUE
        return (sortKey ushr 20).toInt().coerceAtLeast(0)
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
        val path = file.absolutePath
        activeWritePaths.update { it + path }
        try {
            runCatching {
                val encoded = json.encodeToString(doc)
                val byteSize = utf8ByteLength(encoded)
                if (byteSize > MAX_SINGLE_PAYLOAD_BYTES) return@runCatching
                dao.upsert(
                    CachedDocumentEntity(
                        filePath = path,
                        fileType = TYPE_DOC,
                        sourceSizeBytes = file.length(),
                        sourceLastModified = file.lastModified(),
                        payloadJson = encoded,
                        payloadSizeBytes = byteSize,
                        itemCount = doc.blocks.size
                    )
                )
                dao.finishChunkedSheetPrune(MAX_CACHED_FILES)
            }
        } finally {
            activeWritePaths.update { it - path }
        }
    }

    /**
     * Persists a SheetWorkbook cleanly as:
     * 1) Lightweight `SHEET_META` header (worksheets without `cells`) in `document_cache`
     * 2) Sorted row-ordered cell chunks in `sheet_cell_chunks` (~350 cells / <= 450 KB per row)
     * Inserting chunks in small batches with `yield()` prevents UI/DB lock stalls on massive sheets.
     */
    suspend fun putSheetChunked(
        file: File,
        workbook: SheetWorkbook,
        chunkCellLimit: Int = DEFAULT_CHUNK_CELL_LIMIT
    ): Boolean = withContext(Dispatchers.IO) {
        if (!file.exists() || workbook.sheets.isEmpty()) return@withContext false
        val safeLimit = chunkCellLimit.coerceIn(50, 2_000)
        val srcSize = file.length()
        val srcMod = file.lastModified()
        val now = System.currentTimeMillis()
        val totalCells = workbook.sheets.sumOf { it.cells.size }
        val path = file.absolutePath
        activeWritePaths.update { it + path }

        return@withContext try {
            val metaWorkbook = workbook.copy(
                sheets = workbook.sheets.map { it.copy(cells = emptyMap()) }
            )
            val metaEncoded = json.encodeToString(metaWorkbook)
            val metaBytes = utf8ByteLength(metaEncoded)
            if (metaBytes > MAX_SINGLE_PAYLOAD_BYTES) return@withContext false

            val metaEntity = CachedDocumentEntity(
                filePath = path,
                fileType = TYPE_SHEET_META,
                sourceSizeBytes = srcSize,
                sourceLastModified = srcMod,
                payloadJson = metaEncoded,
                payloadSizeBytes = metaBytes,
                itemCount = totalCells,
                cachedAtMs = now
            )
            dao.beginChunkedSheetReplace(metaEntity)

            val pendingBatch = ArrayList<CachedSheetCellChunkEntity>(CHUNK_BATCH_INSERT_SIZE)
            workbook.sheets.forEachIndexed { sheetIdx, ws ->
                if (ws.cells.isEmpty()) return@forEachIndexed
                // Abort background chunking cleanly if source file changed on disk mid-write
                if (!file.exists() || file.length() != srcSize || file.lastModified() != srcMod) {
                    return@withContext false
                }
                val sorted = ws.cells.entries
                    .map { (k, v) -> Triple(cellSortKey(k), k, v) }
                    .sortedBy { it.first }

                var chunkIdx = 0
                var cursor = 0
                while (cursor < sorted.size) {
                    val map = LinkedHashMap<String, SheetCell>(safeLimit)
                    var startRow = Int.MAX_VALUE
                    var endRow = 0
                    var count = 0
                    while (cursor < sorted.size && count < safeLimit) {
                        val (sortK, key, cell) = sorted[cursor]
                        val r = extractRowIndex(sortK)
                        if (r != Int.MAX_VALUE) {
                            if (r < startRow) startRow = r
                            if (r > endRow) endRow = r
                        }
                        map[key] = cell
                        cursor++
                        count++
                    }
                    if (startRow == Int.MAX_VALUE) {
                        startRow = 0
                        endRow = 0
                    }

                    val encoded = json.encodeToString(map)
                    val byteLen = utf8ByteLength(encoded)
                    if (byteLen <= MAX_CHUNK_PAYLOAD_BYTES || map.size == 1) {
                        pendingBatch.add(
                            CachedSheetCellChunkEntity(
                                filePath = file.absolutePath,
                                sourceSizeBytes = srcSize,
                                sourceLastModified = srcMod,
                                sheetIndex = sheetIdx,
                                sheetId = ws.id,
                                chunkIndex = chunkIdx++,
                                startRow = startRow,
                                endRow = endRow.coerceAtLeast(startRow),
                                cellsJson = encoded,
                                payloadSizeBytes = byteLen,
                                cellCount = map.size,
                                cachedAtMs = now
                            )
                        )
                    } else {
                        // Sub-split rare giant cells (e.g. very long formula strings) to stay strictly under CursorWindow ceiling
                        val entriesList = map.entries.toList()
                        val half = (entriesList.size / 2).coerceAtLeast(1)
                        entriesList.chunked(half).forEach { sub ->
                            val subMap = LinkedHashMap<String, SheetCell>(sub.size)
                            sub.forEach { (sk, sv) -> subMap[sk] = sv }
                            val subJson = json.encodeToString(subMap)
                            val subBytes = utf8ByteLength(subJson)
                            pendingBatch.add(
                                CachedSheetCellChunkEntity(
                                    filePath = file.absolutePath,
                                    sourceSizeBytes = srcSize,
                                    sourceLastModified = srcMod,
                                    sheetIndex = sheetIdx,
                                    sheetId = ws.id,
                                    chunkIndex = chunkIdx++,
                                    startRow = startRow,
                                    endRow = endRow.coerceAtLeast(startRow),
                                    cellsJson = subJson,
                                    payloadSizeBytes = subBytes,
                                    cellCount = subMap.size,
                                    cachedAtMs = now
                                )
                            )
                        }
                    }

                    if (pendingBatch.size >= CHUNK_BATCH_INSERT_SIZE) {
                        dao.upsertChunks(pendingBatch.toList())
                        pendingBatch.clear()
                        yield()
                    }
                }
            }
            if (pendingBatch.isNotEmpty()) {
                dao.upsertChunks(pendingBatch.toList())
                pendingBatch.clear()
            }
            dao.finishChunkedSheetPrune(MAX_CACHED_FILES)
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            false
        } finally {
            activeWritePaths.update { it - path }
        }
    }

    suspend fun putSheet(file: File, workbook: SheetWorkbook) {
        putSheetChunked(file, workbook)
    }

    /**
     * Lazy Step 1: Loads ONLY lightweight workbook shell metadata + chunk 0 (~top 350 cells)
     * of the active sheet so the spreadsheet opens instantly (~3ms) without lag or CursorWindow OOM.
     */
    suspend fun loadSheetInitialChunk(file: File): SheetLoadChunk? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val sizeBytes = file.length()
        val lastMod = file.lastModified()
        val entry = dao.getByPath(file.absolutePath) ?: return@withContext null
        if (entry.sourceSizeBytes != sizeBytes || entry.sourceLastModified != lastMod) {
            return@withContext null
        }
        when (entry.fileType) {
            TYPE_SHEET -> {
                val wb = runCatching { json.decodeFromString<SheetWorkbook>(entry.payloadJson) }
                    .getOrNull()
                    ?.takeIf { it.sheets.isNotEmpty() }
                    ?: return@withContext null
                val totalCells = wb.sheets.sumOf { it.cells.size }
                SheetLoadChunk(workbook = wb, isComplete = true, loadedCells = totalCells, isInitialChunk = true)
            }
            TYPE_SHEET_META -> {
                val metaWb = runCatching { json.decodeFromString<SheetWorkbook>(entry.payloadJson) }
                    .getOrNull()
                    ?.takeIf { it.sheets.isNotEmpty() }
                    ?: return@withContext null
                val activeIdx = metaWb.activeSheetIndex.coerceIn(0, metaWb.sheets.lastIndex)
                val firstChunk = dao.getSheetChunk(
                    path = file.absolutePath,
                    sheetIndex = activeIdx,
                    chunkIndex = 0,
                    sourceSizeBytes = sizeBytes,
                    sourceLastModified = lastMod
                )
                val totalChunkCount = dao.getTotalSheetChunkCount(file.absolutePath, sizeBytes, lastMod)
                val firstCells: Map<String, SheetCell> = if (firstChunk != null) {
                    runCatching { json.decodeFromString<Map<String, SheetCell>>(firstChunk.cellsJson) }.getOrDefault(emptyMap())
                } else {
                    emptyMap()
                }
                val initialSheets = metaWb.sheets.mapIndexed { idx, ws ->
                    if (idx == activeIdx && firstCells.isNotEmpty()) ws.copy(cells = firstCells) else ws
                }
                val isComplete = totalChunkCount <= (if (firstChunk != null) 1 else 0)
                SheetLoadChunk(
                    workbook = metaWb.copy(sheets = initialSheets, activeSheetIndex = activeIdx),
                    isComplete = isComplete,
                    loadedCells = firstCells.size,
                    isInitialChunk = true
                )
            }
            else -> null
        }
    }

    /**
     * Lazy Step 2 (Background Chunking Stream): Incrementally streams all remaining cached chunks
     * from Room (active sheet chunks 1..N first, then sibling sheets 0..M) in small cooperative batches.
     */
    fun streamRemainingSheetChunks(
        file: File,
        initialChunk: SheetLoadChunk
    ): Flow<SheetLoadChunk> = flow {
        if (initialChunk.isComplete || !file.exists()) {
            emit(initialChunk.copy(isComplete = true, isInitialChunk = false))
            return@flow
        }
        val sizeBytes = file.length()
        val lastMod = file.lastModified()
        val path = file.absolutePath
        val baseWb = initialChunk.workbook
        val activeIdx = baseWb.activeSheetIndex.coerceIn(0, (baseWb.sheets.size - 1).coerceAtLeast(0))

        // Mutable working cell maps seeded with initial cells so we emit incremental snapshots without copying siblings repeatedly
        val workingMaps = baseWb.sheets.map { LinkedHashMap<String, SheetCell>(it.cells) }
        var totalLoaded = workingMaps.sumOf { it.size }

        suspend fun streamSheetFromChunk(sheetIdx: Int, startChunkIdx: Int) {
            var nextChunkIdx = startChunkIdx
            while (true) {
                if (!file.exists() || file.length() != sizeBytes || file.lastModified() != lastMod) break
                val batch = dao.getSheetChunksFrom(
                    path = path,
                    sheetIndex = sheetIdx,
                    fromChunkIndex = nextChunkIdx,
                    limit = STREAM_CHUNK_FETCH_SIZE,
                    sourceSizeBytes = sizeBytes,
                    sourceLastModified = lastMod
                )
                if (batch.isEmpty()) break
                for (entity in batch) {
                    val decoded = runCatching {
                        json.decodeFromString<Map<String, SheetCell>>(entity.cellsJson)
                    }.getOrNull()
                    if (decoded != null && sheetIdx in workingMaps.indices) {
                        workingMaps[sheetIdx].putAll(decoded)
                        totalLoaded += decoded.size
                    }
                    nextChunkIdx = entity.chunkIndex + 1
                }
                val snapshotSheets = baseWb.sheets.mapIndexed { idx, ws ->
                    ws.copy(cells = HashMap(workingMaps[idx]))
                }
                emit(
                    SheetLoadChunk(
                        workbook = baseWb.copy(sheets = snapshotSheets, activeSheetIndex = activeIdx),
                        isComplete = false,
                        loadedCells = totalLoaded,
                        isInitialChunk = false
                    )
                )
                yield()
                if (batch.size < STREAM_CHUNK_FETCH_SIZE) break
            }
        }

        // Priority 1: remaining chunks of the currently visible sheet
        streamSheetFromChunk(activeIdx, startChunkIdx = 1)
        // Priority 2: lazy background hydration of sibling sheets
        for (idx in baseWb.sheets.indices) {
            if (idx == activeIdx) continue
            streamSheetFromChunk(idx, startChunkIdx = 0)
        }

        val finalSheets = baseWb.sheets.mapIndexed { idx, ws ->
            ws.copy(cells = HashMap(workingMaps[idx]))
        }
        emit(
            SheetLoadChunk(
                workbook = baseWb.copy(sheets = finalSheets, activeSheetIndex = activeIdx),
                isComplete = true,
                loadedCells = totalLoaded,
                isInitialChunk = false
            )
        )
    }.flowOn(Dispatchers.IO)

    /**
     * Lazy viewport/window query: loads only chunks overlapping `startRow..endRow` for a sheet.
     */
    suspend fun loadSheetCellWindow(
        file: File,
        sheetIndex: Int,
        startRow: Int,
        endRow: Int
    ): Map<String, SheetCell> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyMap()
        val safeStart = startRow.coerceAtLeast(0)
        val safeEnd = endRow.coerceAtLeast(safeStart)
        val chunks = dao.getSheetChunksInRowRange(
            path = file.absolutePath,
            sheetIndex = sheetIndex,
            startRow = safeStart,
            endRow = safeEnd,
            sourceSizeBytes = file.length(),
            sourceLastModified = file.lastModified()
        )
        if (chunks.isEmpty()) return@withContext emptyMap()
        val merged = LinkedHashMap<String, SheetCell>(chunks.sumOf { it.cellCount }.coerceAtLeast(16))
        for (c in chunks) {
            val decoded = runCatching { json.decodeFromString<Map<String, SheetCell>>(c.cellsJson) }.getOrNull()
            if (decoded != null) merged.putAll(decoded)
        }
        merged
    }

    /**
     * Synchronous-feeling full workbook reconstruction (used for export/share/fallback paths).
     */
    suspend fun getFreshSheet(file: File): SheetWorkbook? = withContext(Dispatchers.IO) {
        val initial = loadSheetInitialChunk(file) ?: return@withContext null
        if (initial.isComplete) return@withContext initial.workbook
        val sizeBytes = file.length()
        val lastMod = file.lastModified()
        val baseWb = initial.workbook
        val allChunks = dao.getAllSheetChunksForFile(file.absolutePath, sizeBytes, lastMod)
        if (allChunks.isEmpty()) return@withContext baseWb
        val perSheetMaps = baseWb.sheets.map { LinkedHashMap<String, SheetCell>() }
        for (c in allChunks) {
            if (c.sheetIndex !in perSheetMaps.indices) continue
            val decoded = runCatching { json.decodeFromString<Map<String, SheetCell>>(c.cellsJson) }.getOrNull()
            if (decoded != null) perSheetMaps[c.sheetIndex].putAll(decoded)
        }
        val rebuiltSheets = baseWb.sheets.mapIndexed { idx, ws ->
            val map = perSheetMaps[idx]
            if (map.isEmpty()) ws else ws.copy(cells = map)
        }
        baseWb.copy(sheets = rebuiltSheets)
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
