package shree.office.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class RecordCategory(val label: String) {
    DOCUMENT("Document"),
    BUDGET("Budget"),
    REPORT("Report"),
    MEMO("Memo"),
    CONTRACT("Contract");

    companion object {
        fun fromName(raw: String): RecordCategory =
            entries.find { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: DOCUMENT
    }
}

enum class RecordStatus(val label: String) {
    ACTIVE("Active"),
    PENDING("Pending"),
    COMPLETED("Completed"),
    ARCHIVED("Archived");

    fun next(): RecordStatus = when (this) {
        ACTIVE -> PENDING
        PENDING -> COMPLETED
        COMPLETED -> ARCHIVED
        ARCHIVED -> ACTIVE
    }

    companion object {
        fun fromName(raw: String): RecordStatus =
            entries.find { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: ACTIVE
    }
}

enum class TaskPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromName(raw: String): TaskPriority =
            entries.find { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: MEDIUM
    }
}

@Serializable
@Entity(tableName = "office_records")
data class OfficeRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: String = RecordCategory.DOCUMENT.name,
    val status: String = RecordStatus.ACTIVE.name,
    val amount: Double = 0.0,
    val notes: String = "",
    val filePath: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "office_tasks")
data class OfficeTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val isCompleted: Boolean = false,
    val dueDateMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
