package shree.office.data.cache

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import shree.office.engine.OoxmlEngine
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet
import shree.office.officesuite.WsRoomSyncPillUiState
import shree.office.officesuite.WsSyncTimestampFormatter
import java.util.zip.ZipFile

class RoomChunkedSheetCacheTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var dao: InMemoryDocumentCacheDao
    private lateinit var repo: DocumentCacheRepository

    @Before
    fun setUp() {
        dao = InMemoryDocumentCacheDao()
        repo = DocumentCacheRepository(dao)
    }

    private fun buildLargeMultiSheetWorkbook(activeSheetIndex: Int = 0): SheetWorkbook {
        val sheet0Cells = LinkedHashMap<String, SheetCell>(850)
        for (r in 1..850) {
            sheet0Cells["A$r"] = SheetCell(rawValue = "S0-Row-$r")
        }
        val sheet1Cells = LinkedHashMap<String, SheetCell>(500)
        for (r in 1..500) {
            sheet1Cells["B$r"] = SheetCell(rawValue = "S1-Val-${r * 2}")
        }
        val sheet2Cells = LinkedHashMap<String, SheetCell>(150)
        for (r in 1..150) {
            sheet2Cells["C$r"] = SheetCell(rawValue = "S2-Note-$r")
        }
        return SheetWorkbook(
            sheets = listOf(
                Worksheet(id = "sh0", name = "Overview", rowCount = 900, colCount = 10, cells = sheet0Cells),
                Worksheet(id = "sh1", name = "Ledger", rowCount = 600, colCount = 10, cells = sheet1Cells),
                Worksheet(id = "sh2", name = "Summary", rowCount = 200, colCount = 10, cells = sheet2Cells)
            ),
            activeSheetIndex = activeSheetIndex
        )
    }

    @Test
    fun `putSheetChunked writes light meta plus row-indexed chunks and loads initial top cells fast`() = runBlocking {
        val file = tempFolder.newFile("budget.xlsx").apply {
            writeBytes("xlsx-placeholder-bytes".toByteArray())
            setLastModified(1_700_000_000_000L)
        }
        val workbook = buildLargeMultiSheetWorkbook(activeSheetIndex = 0)

        val saved = repo.putSheetChunked(file, workbook, chunkCellLimit = 350)
        assertTrue(saved)

        val metaEntity = dao.getByPath(file.absolutePath)
        assertNotNull(metaEntity)
        assertEquals("SHEET_META", metaEntity!!.fileType)
        assertEquals(850 + 500 + 150, metaEntity.itemCount)

        // Sheet 0 -> 3 chunks (350, 350, 150); Sheet 1 -> 2 chunks (350, 150); Sheet 2 -> 1 chunk
        assertEquals(3, dao.getSheetChunkCount(file.absolutePath, 0, file.length(), file.lastModified()))
        assertEquals(6, dao.getTotalSheetChunkCount(file.absolutePath, file.length(), file.lastModified()))

        // Lazy initial load must fetch ONLY top 350 cells of active sheet 0 with zero sibling cells
        val initial = repo.loadSheetInitialChunk(file)
        assertNotNull(initial)
        assertTrue(initial!!.isInitialChunk)
        assertFalse(initial.isComplete)
        assertEquals(350, initial.loadedCells)
        assertEquals(350, initial.workbook.sheets[0].cells.size)
        assertEquals("S0-Row-1", initial.workbook.sheets[0].cells["A1"]?.rawValue)
        assertEquals("S0-Row-350", initial.workbook.sheets[0].cells["A350"]?.rawValue)
        assertNull(initial.workbook.sheets[0].cells["A351"])
        assertTrue(initial.workbook.sheets[1].cells.isEmpty())
        assertTrue(initial.workbook.sheets[2].cells.isEmpty())

        // Background chunk stream hydrates active sheet first, then sibling sheets to 100% parity
        val streamed = repo.streamRemainingSheetChunks(file, initial).toList()
        assertTrue(streamed.isNotEmpty())
        val finalChunk = streamed.last()
        assertTrue(finalChunk.isComplete)
        assertEquals(850, finalChunk.workbook.sheets[0].cells.size)
        assertEquals(500, finalChunk.workbook.sheets[1].cells.size)
        assertEquals(150, finalChunk.workbook.sheets[2].cells.size)
        assertEquals("S0-Row-850", finalChunk.workbook.sheets[0].cells["A850"]?.rawValue)
        assertEquals("S1-Val-1000", finalChunk.workbook.sheets[1].cells["B500"]?.rawValue)
        assertEquals("S2-Note-150", finalChunk.workbook.sheets[2].cells["C150"]?.rawValue)

        // Full reconstruction fallback also matches 100%
        val full = repo.getFreshSheet(file)
        assertNotNull(full)
        assertEquals(850, full!!.sheets[0].cells.size)
        assertEquals(500, full.sheets[1].cells.size)
        assertEquals(150, full.sheets[2].cells.size)
    }

    @Test
    fun `active sheet non-zero loads its own initial chunk first and streams siblings afterwards`() = runBlocking {
        val file = tempFolder.newFile("active_sheet_1.xlsx").apply {
            writeBytes("xlsx-active-1".toByteArray())
            setLastModified(1_700_000_050_000L)
        }
        val workbook = buildLargeMultiSheetWorkbook(activeSheetIndex = 1)
        assertTrue(repo.putSheetChunked(file, workbook, chunkCellLimit = 350))

        val initial = repo.loadSheetInitialChunk(file)
        assertNotNull(initial)
        assertEquals(1, initial!!.workbook.activeSheetIndex)
        assertEquals(350, initial.workbook.sheets[1].cells.size)
        assertTrue(initial.workbook.sheets[0].cells.isEmpty())
        assertTrue(initial.workbook.sheets[2].cells.isEmpty())

        val streamed = repo.streamRemainingSheetChunks(file, initial).toList()
        // First streamed emission completes remaining 150 cells of active sheet 1 before touching siblings
        val afterFirstBatch = streamed.first()
        assertEquals(500, afterFirstBatch.workbook.sheets[1].cells.size)

        val finalChunk = streamed.last()
        assertTrue(finalChunk.isComplete)
        assertEquals(850, finalChunk.workbook.sheets[0].cells.size)
        assertEquals(500, finalChunk.workbook.sheets[1].cells.size)
        assertEquals(150, finalChunk.workbook.sheets[2].cells.size)
    }

    @Test
    fun `loadSheetCellWindow returns only chunks overlapping requested row window`() = runBlocking {
        val file = tempFolder.newFile("window.xlsx").apply {
            writeBytes("xlsx-window-bytes".toByteArray())
            setLastModified(1_700_000_123_000L)
        }
        val workbook = buildLargeMultiSheetWorkbook()
        assertTrue(repo.putSheetChunked(file, workbook, chunkCellLimit = 350))

        // Chunk 2 of sheet 0 covers 0-based rows 700..849 (A701..A850)
        val tailWindow = repo.loadSheetCellWindow(file, sheetIndex = 0, startRow = 700, endRow = 750)
        assertEquals(150, tailWindow.size)
        assertEquals("S0-Row-701", tailWindow["A701"]?.rawValue)
        assertEquals("S0-Row-750", tailWindow["A750"]?.rawValue)
        assertNull(tailWindow["A1"])
    }

    @Test
    fun `giant cells sub-split below CursorWindow threshold and reconstruct losslessly`() = runBlocking {
        val file = tempFolder.newFile("giant_cells.xlsx").apply {
            writeBytes("giant-cells-bytes".toByteArray())
            setLastModified(1_700_000_200_000L)
        }
        val largeNote = "X".repeat(8_000)
        val cells = LinkedHashMap<String, SheetCell>(100)
        for (r in 1..100) {
            cells["A$r"] = SheetCell(rawValue = "Val-$r", note = largeNote)
        }
        val wb = SheetWorkbook(
            sheets = listOf(Worksheet(id = "giant", name = "Giant", rowCount = 120, colCount = 5, cells = cells))
        )
        assertTrue(repo.putSheetChunked(file, wb, chunkCellLimit = 350))

        val chunkCount = dao.getSheetChunkCount(file.absolutePath, 0, file.length(), file.lastModified())
        assertTrue(chunkCount >= 2)
        val allChunks = dao.getAllSheetChunksForFile(file.absolutePath, file.length(), file.lastModified())
        assertTrue(allChunks.all { it.payloadSizeBytes <= 460 * 1024L })

        val rebuilt = repo.getFreshSheet(file)
        assertNotNull(rebuilt)
        assertEquals(100, rebuilt!!.sheets[0].cells.size)
        assertEquals("Val-100", rebuilt.sheets[0].cells["A100"]?.rawValue)
    }

    @Test
    fun `file change invalidates stale chunks and deleteByPath or clearAll removes both tables`() = runBlocking {
        val file = tempFolder.newFile("stale.xlsx").apply {
            writeBytes("v1-bytes".toByteArray())
            setLastModified(1_700_000_000_000L)
        }
        val workbook = buildLargeMultiSheetWorkbook()
        assertTrue(repo.putSheetChunked(file, workbook, chunkCellLimit = 350))
        assertTrue((dao.getTotalCacheBytes() ?: 0L) > 0L)

        // Timestamp bump invalidates Room initial chunk lookup
        file.setLastModified(1_700_000_999_000L)
        assertNull(repo.loadSheetInitialChunk(file))

        // Re-store and delete by path removes both document_cache and sheet_cell_chunks
        assertTrue(repo.putSheetChunked(file, workbook, chunkCellLimit = 350))
        assertNotNull(repo.loadSheetInitialChunk(file))
        repo.invalidate(file.absolutePath)
        assertNull(dao.getByPath(file.absolutePath))
        assertEquals(0, dao.getTotalSheetChunkCount(file.absolutePath, file.length(), file.lastModified()))
        assertEquals(0L, dao.getTotalCacheBytes() ?: 0L)

        // Re-store and clearAll wipes everything
        assertTrue(repo.putSheetChunked(file, workbook, chunkCellLimit = 350))
        repo.clearAll()
        assertEquals(0, dao.getEntryCount())
        assertEquals(0L, dao.getTotalCacheBytes() ?: 0L)
    }

    @Test
    fun `OoxmlEngine exportXlsx emits multi-sheet OOXML package ready for progressive chunked load`() {
        val xlsxFile = tempFolder.newFile("multi_export.xlsx")
        val wb = buildLargeMultiSheetWorkbook()
        OoxmlEngine.exportXlsx(wb, xlsxFile)
        assertTrue(xlsxFile.length() > 0L)
        ZipFile(xlsxFile).use { zip ->
            assertNotNull(zip.getEntry("xl/workbook.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet1.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet2.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet3.xml"))
        }
    }

    @Test
    fun `observeFileSyncState emits cached timestamp and chunk count reactively`() = runBlocking {
        val file = tempFolder.newFile("sync_state.xlsx").apply {
            writeBytes("xlsx-sync-state".toByteArray())
            setLastModified(1_700_000_000_000L)
        }
        val initial = repo.observeFileSyncState(file.absolutePath).first()
        assertFalse(initial.isWriting)
        assertNull(initial.cachedAtMs)
        assertEquals(0, initial.chunkCount)

        assertTrue(repo.putSheetChunked(file, buildLargeMultiSheetWorkbook(), chunkCellLimit = 350))
        val synced = repo.observeFileSyncState(file.absolutePath).first()
        assertFalse(synced.isWriting)
        assertNotNull(synced.cachedAtMs)
        assertEquals(6, synced.chunkCount)

        repo.invalidate(file.absolutePath)
        val cleared = repo.observeFileSyncState(file.absolutePath).first()
        assertNull(cleared.cachedAtMs)
        assertEquals(0, cleared.chunkCount)
    }

    @Test
    fun `WsSyncTimestampFormatter formats syncing, auto-saving, just now, and timestamp labels accurately`() {
        val now = 1_735_490_000_000L
        assertEquals(
            "Room · Syncing",
            WsSyncTimestampFormatter.buildCompactLabel(
                WsRoomSyncPillUiState(isActiveSession = true, isRoomSyncing = true, lastSavedAtMs = now),
                now
            )
        )
        assertEquals(
            "Auto-saving…",
            WsSyncTimestampFormatter.buildCompactLabel(
                WsRoomSyncPillUiState(isActiveSession = true, isDirty = true, autoSaveEnabled = true),
                now
            )
        )
        assertEquals(
            "Room · Just now",
            WsSyncTimestampFormatter.buildCompactLabel(
                WsRoomSyncPillUiState(isActiveSession = true, lastSavedAtMs = now - 10_000L),
                now
            )
        )
        val fiveMinsAgo = now - 5 * 60_000L
        val cleanOlderLabel = WsSyncTimestampFormatter.buildCompactLabel(
            WsRoomSyncPillUiState(isActiveSession = true, roomCachedAtMs = fiveMinsAgo),
            now
        )
        assertTrue(cleanOlderLabel.startsWith("Room · "))
        assertFalse(cleanOlderLabel.contains("Just now"))
    }

    // Faithful in-memory JVM implementation of DocumentCacheDao mirroring Room SQL queries
    private class InMemoryDocumentCacheDao : DocumentCacheDao {
        private val docs = LinkedHashMap<String, CachedDocumentEntity>()
        private val chunks = LinkedHashMap<Triple<String, Int, Int>, CachedSheetCellChunkEntity>()
        private val tickFlow = MutableStateFlow(0)

        private fun bump() {
            tickFlow.value += 1
        }

        override suspend fun getByPath(path: String): CachedDocumentEntity? = docs[path]

        override fun observeAllMeta(): Flow<List<CachedDocumentMeta>> = tickFlow.map {
            docs.values
                .sortedByDescending { it.cachedAtMs }
                .map { CachedDocumentMeta(it.filePath, it.fileType, it.payloadSizeBytes, it.itemCount, it.cachedAtMs) }
        }

        override fun observeTotalCacheBytes(): Flow<Long?> = tickFlow.map {
            docs.values.sumOf { it.payloadSizeBytes } + chunks.values.sumOf { it.payloadSizeBytes }
        }

        override suspend fun getTotalCacheBytes(): Long? =
            docs.values.sumOf { it.payloadSizeBytes } + chunks.values.sumOf { it.payloadSizeBytes }

        override suspend fun getEntryCount(): Int = docs.size

        override suspend fun upsert(entity: CachedDocumentEntity) {
            docs[entity.filePath] = entity
            bump()
        }

        override suspend fun deleteDocumentByPath(path: String) {
            docs.remove(path)
            bump()
        }

        override suspend fun clearDocumentCache() {
            docs.clear()
            bump()
        }

        override suspend fun pruneOldEntries(keepCount: Int) {
            val keepPaths = docs.values
                .sortedByDescending { it.cachedAtMs }
                .take(keepCount)
                .map { it.filePath }
                .toSet()
            docs.keys.retainAll(keepPaths)
            bump()
        }

        override suspend fun getSheetChunk(
            path: String,
            sheetIndex: Int,
            chunkIndex: Int,
            sourceSizeBytes: Long,
            sourceLastModified: Long
        ): CachedSheetCellChunkEntity? = chunks[Triple(path, sheetIndex, chunkIndex)]?.takeIf {
            it.sourceSizeBytes == sourceSizeBytes && it.sourceLastModified == sourceLastModified
        }

        override suspend fun getSheetChunksFrom(
            path: String,
            sheetIndex: Int,
            fromChunkIndex: Int,
            limit: Int,
            sourceSizeBytes: Long,
            sourceLastModified: Long
        ): List<CachedSheetCellChunkEntity> = chunks.values
            .filter {
                it.filePath == path &&
                    it.sheetIndex == sheetIndex &&
                    it.chunkIndex >= fromChunkIndex &&
                    it.sourceSizeBytes == sourceSizeBytes &&
                    it.sourceLastModified == sourceLastModified
            }
            .sortedBy { it.chunkIndex }
            .take(limit)

        override suspend fun getSheetChunksInRowRange(
            path: String,
            sheetIndex: Int,
            startRow: Int,
            endRow: Int,
            sourceSizeBytes: Long,
            sourceLastModified: Long
        ): List<CachedSheetCellChunkEntity> = chunks.values
            .filter {
                it.filePath == path &&
                    it.sheetIndex == sheetIndex &&
                    it.endRow >= startRow &&
                    it.startRow <= endRow &&
                    it.sourceSizeBytes == sourceSizeBytes &&
                    it.sourceLastModified == sourceLastModified
            }
            .sortedBy { it.chunkIndex }

        override suspend fun getAllSheetChunksForFile(
            path: String,
            sourceSizeBytes: Long,
            sourceLastModified: Long
        ): List<CachedSheetCellChunkEntity> = chunks.values
            .filter {
                it.filePath == path &&
                    it.sourceSizeBytes == sourceSizeBytes &&
                    it.sourceLastModified == sourceLastModified
            }
            .sortedWith(compareBy<CachedSheetCellChunkEntity> { it.sheetIndex }.thenBy { it.chunkIndex })

        override suspend fun getSheetChunkCount(
            path: String,
            sheetIndex: Int,
            sourceSizeBytes: Long,
            sourceLastModified: Long
        ): Int = chunks.values.count {
            it.filePath == path &&
                it.sheetIndex == sheetIndex &&
                it.sourceSizeBytes == sourceSizeBytes &&
                it.sourceLastModified == sourceLastModified
        }

        override suspend fun getTotalSheetChunkCount(
            path: String,
            sourceSizeBytes: Long,
            sourceLastModified: Long
        ): Int = chunks.values.count {
            it.filePath == path &&
                it.sourceSizeBytes == sourceSizeBytes &&
                it.sourceLastModified == sourceLastModified
        }

        override fun observeChunksForSheet(path: String, sheetIndex: Int): Flow<List<CachedSheetCellChunkEntity>> =
            tickFlow.map {
                chunks.values
                    .filter { it.filePath == path && it.sheetIndex == sheetIndex }
                    .sortedBy { it.chunkIndex }
            }

        override fun observeCachedTimestamp(path: String): Flow<Long?> =
            tickFlow.map { docs[path]?.cachedAtMs }

        override fun observeChunkCountForFile(path: String): Flow<Int> =
            tickFlow.map { chunks.values.count { it.filePath == path } }

        override suspend fun upsertChunks(chunks: List<CachedSheetCellChunkEntity>) {
            for (c in chunks) {
                this.chunks[Triple(c.filePath, c.sheetIndex, c.chunkIndex)] = c
            }
            bump()
        }

        override suspend fun deleteChunksByPath(path: String) {
            chunks.keys.removeAll { it.first == path }
            bump()
        }

        override suspend fun clearSheetCellChunks() {
            chunks.clear()
            bump()
        }

        override suspend fun pruneOrphanedChunks() {
            chunks.keys.removeAll { it.first !in docs.keys }
            bump()
        }
    }
}
