package shree.office.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

// Room DAO for the device-local document cache and chunked lazy spreadsheet cell storage
@Dao
interface DocumentCacheDao {

    @Query("SELECT * FROM document_cache WHERE filePath = :path LIMIT 1")
    suspend fun getByPath(path: String): CachedDocumentEntity?

    @Query(
        "SELECT filePath, fileType, payloadSizeBytes, itemCount, cachedAtMs " +
            "FROM document_cache ORDER BY cachedAtMs DESC"
    )
    fun observeAllMeta(): Flow<List<CachedDocumentMeta>>

    @Query(
        "SELECT COALESCE((SELECT SUM(payloadSizeBytes) FROM document_cache), 0) + " +
            "COALESCE((SELECT SUM(payloadSizeBytes) FROM sheet_cell_chunks), 0)"
    )
    fun observeTotalCacheBytes(): Flow<Long?>

    @Query(
        "SELECT COALESCE((SELECT SUM(payloadSizeBytes) FROM document_cache), 0) + " +
            "COALESCE((SELECT SUM(payloadSizeBytes) FROM sheet_cell_chunks), 0)"
    )
    suspend fun getTotalCacheBytes(): Long?

    @Query("SELECT COUNT(*) FROM document_cache")
    suspend fun getEntryCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedDocumentEntity)

    @Query("DELETE FROM document_cache WHERE filePath = :path")
    suspend fun deleteDocumentByPath(path: String)

    @Query("DELETE FROM document_cache")
    suspend fun clearDocumentCache()

    // Evicts oldest entries when cache exceeds target count so disk usage stays bounded
    @Query(
        "DELETE FROM document_cache WHERE filePath NOT IN (" +
            "SELECT filePath FROM document_cache ORDER BY cachedAtMs DESC LIMIT :keepCount" +
            ")"
    )
    suspend fun pruneOldEntries(keepCount: Int)

    // ---------------- Chunked Worksheet Cell Queries (Lazy + Background Streaming) ----------------

    @Query(
        "SELECT * FROM sheet_cell_chunks " +
            "WHERE filePath = :path AND sheetIndex = :sheetIndex AND chunkIndex = :chunkIndex " +
            "AND sourceSizeBytes = :sourceSizeBytes AND sourceLastModified = :sourceLastModified " +
            "LIMIT 1"
    )
    suspend fun getSheetChunk(
        path: String,
        sheetIndex: Int,
        chunkIndex: Int,
        sourceSizeBytes: Long,
        sourceLastModified: Long
    ): CachedSheetCellChunkEntity?

    @Query(
        "SELECT * FROM sheet_cell_chunks " +
            "WHERE filePath = :path AND sheetIndex = :sheetIndex AND chunkIndex >= :fromChunkIndex " +
            "AND sourceSizeBytes = :sourceSizeBytes AND sourceLastModified = :sourceLastModified " +
            "ORDER BY chunkIndex ASC LIMIT :limit"
    )
    suspend fun getSheetChunksFrom(
        path: String,
        sheetIndex: Int,
        fromChunkIndex: Int,
        limit: Int,
        sourceSizeBytes: Long,
        sourceLastModified: Long
    ): List<CachedSheetCellChunkEntity>

    @Query(
        "SELECT * FROM sheet_cell_chunks " +
            "WHERE filePath = :path AND sheetIndex = :sheetIndex " +
            "AND endRow >= :startRow AND startRow <= :endRow " +
            "AND sourceSizeBytes = :sourceSizeBytes AND sourceLastModified = :sourceLastModified " +
            "ORDER BY chunkIndex ASC"
    )
    suspend fun getSheetChunksInRowRange(
        path: String,
        sheetIndex: Int,
        startRow: Int,
        endRow: Int,
        sourceSizeBytes: Long,
        sourceLastModified: Long
    ): List<CachedSheetCellChunkEntity>

    @Query(
        "SELECT * FROM sheet_cell_chunks " +
            "WHERE filePath = :path AND sourceSizeBytes = :sourceSizeBytes AND sourceLastModified = :sourceLastModified " +
            "ORDER BY sheetIndex ASC, chunkIndex ASC"
    )
    suspend fun getAllSheetChunksForFile(
        path: String,
        sourceSizeBytes: Long,
        sourceLastModified: Long
    ): List<CachedSheetCellChunkEntity>

    @Query(
        "SELECT COUNT(*) FROM sheet_cell_chunks " +
            "WHERE filePath = :path AND sheetIndex = :sheetIndex " +
            "AND sourceSizeBytes = :sourceSizeBytes AND sourceLastModified = :sourceLastModified"
    )
    suspend fun getSheetChunkCount(
        path: String,
        sheetIndex: Int,
        sourceSizeBytes: Long,
        sourceLastModified: Long
    ): Int

    @Query(
        "SELECT COUNT(*) FROM sheet_cell_chunks " +
            "WHERE filePath = :path AND sourceSizeBytes = :sourceSizeBytes AND sourceLastModified = :sourceLastModified"
    )
    suspend fun getTotalSheetChunkCount(
        path: String,
        sourceSizeBytes: Long,
        sourceLastModified: Long
    ): Int

    @Query(
        "SELECT * FROM sheet_cell_chunks " +
            "WHERE filePath = :path AND sheetIndex = :sheetIndex ORDER BY chunkIndex ASC"
    )
    fun observeChunksForSheet(path: String, sheetIndex: Int): Flow<List<CachedSheetCellChunkEntity>>

    @Query("SELECT cachedAtMs FROM document_cache WHERE filePath = :path LIMIT 1")
    fun observeCachedTimestamp(path: String): Flow<Long?>

    @Query("SELECT COUNT(*) FROM sheet_cell_chunks WHERE filePath = :path")
    fun observeChunkCountForFile(path: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunks(chunks: List<CachedSheetCellChunkEntity>)

    @Query("DELETE FROM sheet_cell_chunks WHERE filePath = :path")
    suspend fun deleteChunksByPath(path: String)

    @Query("DELETE FROM sheet_cell_chunks")
    suspend fun clearSheetCellChunks()

    @Query(
        "DELETE FROM sheet_cell_chunks WHERE filePath NOT IN (" +
            "SELECT filePath FROM document_cache" +
            ")"
    )
    suspend fun pruneOrphanedChunks()

    @Transaction
    suspend fun deleteByPath(path: String) {
        deleteDocumentByPath(path)
        deleteChunksByPath(path)
    }

    @Transaction
    suspend fun clearAll() {
        clearDocumentCache()
        clearSheetCellChunks()
    }

    @Transaction
    suspend fun beginChunkedSheetReplace(meta: CachedDocumentEntity) {
        deleteChunksByPath(meta.filePath)
        upsert(meta)
    }

    @Transaction
    suspend fun finishChunkedSheetPrune(keepCount: Int) {
        pruneOldEntries(keepCount)
        pruneOrphanedChunks()
    }
}
