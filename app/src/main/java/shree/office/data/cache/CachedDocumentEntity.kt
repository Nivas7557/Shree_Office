package shree.office.data.cache

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Cached parsed snapshot metadata/payload of a document or lightweight spreadsheet header
@Entity(tableName = "document_cache")
data class CachedDocumentEntity(
    @PrimaryKey val filePath: String,
    val fileType: String,
    val sourceSizeBytes: Long,
    val sourceLastModified: Long,
    val payloadJson: String,
    val payloadSizeBytes: Long,
    val itemCount: Int,
    val cachedAtMs: Long = System.currentTimeMillis()
)

// Chunked worksheet cell slice stored separately from header metadata so Room stays far below
// SQLite CursorWindow limits and opens the first visible rows immediately via lazy cell loading.
@Entity(
    tableName = "sheet_cell_chunks",
    primaryKeys = ["filePath", "sheetIndex", "chunkIndex"],
    indices = [
        Index(value = ["filePath", "sheetIndex", "chunkIndex"]),
        Index(value = ["filePath", "sheetIndex", "startRow", "endRow"])
    ]
)
data class CachedSheetCellChunkEntity(
    val filePath: String,
    val sourceSizeBytes: Long,
    val sourceLastModified: Long,
    val sheetIndex: Int,
    val sheetId: String,
    val chunkIndex: Int,
    val startRow: Int,
    val endRow: Int,
    val cellsJson: String,
    val payloadSizeBytes: Long,
    val cellCount: Int,
    val cachedAtMs: Long = System.currentTimeMillis()
)

// Lightweight metadata projection avoiding loading large JSON blobs during dashboard/settings queries
data class CachedDocumentMeta(
    val filePath: String,
    val fileType: String,
    val payloadSizeBytes: Long,
    val itemCount: Int,
    val cachedAtMs: Long
)
