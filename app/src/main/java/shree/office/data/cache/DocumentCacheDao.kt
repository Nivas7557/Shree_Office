package shree.office.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// Room DAO for the device-local document/spreadsheet parse cache
@Dao
interface DocumentCacheDao {

    @Query("SELECT * FROM document_cache WHERE filePath = :path LIMIT 1")
    suspend fun getByPath(path: String): CachedDocumentEntity?

    @Query(
        "SELECT filePath, fileType, payloadSizeBytes, itemCount, cachedAtMs " +
            "FROM document_cache ORDER BY cachedAtMs DESC"
    )
    fun observeAllMeta(): Flow<List<CachedDocumentMeta>>

    @Query("SELECT SUM(payloadSizeBytes) FROM document_cache")
    fun observeTotalCacheBytes(): Flow<Long?>

    @Query("SELECT SUM(payloadSizeBytes) FROM document_cache")
    suspend fun getTotalCacheBytes(): Long?

    @Query("SELECT COUNT(*) FROM document_cache")
    suspend fun getEntryCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedDocumentEntity)

    @Query("DELETE FROM document_cache WHERE filePath = :path")
    suspend fun deleteByPath(path: String)

    @Query("DELETE FROM document_cache")
    suspend fun clearAll()

    // Evicts oldest entries when cache exceeds target count so disk usage stays bounded
    @Query(
        "DELETE FROM document_cache WHERE filePath NOT IN (" +
            "SELECT filePath FROM document_cache ORDER BY cachedAtMs DESC LIMIT :keepCount" +
            ")"
    )
    suspend fun pruneOldEntries(keepCount: Int)
}
