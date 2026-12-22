package shree.office.data.cache

import androidx.room.Entity
import androidx.room.PrimaryKey

// Cached parsed snapshot of an imported/edited document or spreadsheet for instant zero-reparse reopening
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

// Lightweight metadata projection avoiding loading large JSON blobs during dashboard/settings queries
data class CachedDocumentMeta(
    val filePath: String,
    val fileType: String,
    val payloadSizeBytes: Long,
    val itemCount: Int,
    val cachedAtMs: Long
)
