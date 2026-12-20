package shree.office.data.local

import kotlinx.coroutines.flow.Flow

// Repository abstracting Room DAO access from ViewModels and Compose screens
class OfficeDashboardRepository(private val officeDao: OfficeDao) {

    val allRecords: Flow<List<OfficeRecordEntity>> = officeDao.observeAllRecords()
    val recordCount: Flow<Int> = officeDao.observeRecordCount()
    val totalRecordAmount: Flow<Double> = officeDao.observeTotalRecordAmount()

    val allTasks: Flow<List<OfficeTaskEntity>> = officeDao.observeAllTasks()
    val pendingTaskCount: Flow<Int> = officeDao.observePendingTaskCount()
    val completedTaskCount: Flow<Int> = officeDao.observeCompletedTaskCount()

    suspend fun addRecord(
        title: String,
        category: RecordCategory,
        status: RecordStatus,
        amount: Double,
        notes: String,
        filePath: String? = null
    ) {
        officeDao.insertRecord(
            OfficeRecordEntity(
                title = title.trim(),
                category = category.name,
                status = status.name,
                amount = amount.coerceAtLeast(0.0),
                notes = notes.trim(),
                filePath = filePath,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun cycleRecordStatus(record: OfficeRecordEntity) {
        val next = RecordStatus.fromName(record.status).next()
        officeDao.updateRecordStatus(record.id, next.name, System.currentTimeMillis())
    }

    suspend fun deleteRecordById(id: Long) {
        officeDao.deleteRecordById(id)
    }

    suspend fun addTask(
        title: String,
        description: String,
        priority: TaskPriority,
        dueDateMillis: Long? = null
    ) {
        officeDao.insertTask(
            OfficeTaskEntity(
                title = title.trim(),
                description = description.trim(),
                priority = priority.name,
                isCompleted = false,
                dueDateMillis = dueDateMillis,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setTaskCompleted(id: Long, completed: Boolean) {
        officeDao.setTaskCompleted(id, completed)
    }

    suspend fun deleteTaskById(id: Long) {
        officeDao.deleteTaskById(id)
    }

    // Seeds lightweight starter records/tasks matching the workspace sample files on first launch only
    suspend fun seedStarterDataIfEmpty() {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L
        if (officeDao.countRecords() == 0) {
            officeDao.insertRecords(
                listOf(
                    OfficeRecordEntity(
                        title = "Q4 Department Budget",
                        category = RecordCategory.BUDGET.name,
                        status = RecordStatus.ACTIVE.name,
                        amount = 185000.0,
                        notes = "Synced with Monthly Budget workbook.",
                        updatedAt = now - dayMs
                    ),
                    OfficeRecordEntity(
                        title = "Annual Increment Proposal",
                        category = RecordCategory.DOCUMENT.name,
                        status = RecordStatus.PENDING.name,
                        amount = 42500.0,
                        notes = "Pending officer verification & sign-off.",
                        updatedAt = now - 2 * dayMs
                    ),
                    OfficeRecordEntity(
                        title = "Vendor Maintenance Contract",
                        category = RecordCategory.CONTRACT.name,
                        status = RecordStatus.COMPLETED.name,
                        amount = 64000.0,
                        notes = "Renewal finalized for FY 2026-27.",
                        updatedAt = now - 4 * dayMs
                    )
                )
            )
        }
        if (officeDao.countTasks() == 0) {
            officeDao.insertTasks(
                listOf(
                    OfficeTaskEntity(
                        title = "Review increment letter formatting",
                        description = "Verify alignment, signatures, and GO references before printing.",
                        priority = TaskPriority.HIGH.name,
                        isCompleted = false,
                        dueDateMillis = now + dayMs,
                        createdAt = now - 3600_000L
                    ),
                    OfficeTaskEntity(
                        title = "Reconcile monthly expense sheet",
                        description = "Double-check SUM totals and update variance column.",
                        priority = TaskPriority.MEDIUM.name,
                        isCompleted = false,
                        dueDateMillis = now + 3 * dayMs,
                        createdAt = now - 7200_000L
                    ),
                    OfficeTaskEntity(
                        title = "Export pitch deck to PDF",
                        description = "Prepare shareable copy for review meeting.",
                        priority = TaskPriority.LOW.name,
                        isCompleted = true,
                        dueDateMillis = now - dayMs,
                        createdAt = now - 2 * dayMs
                    )
                )
            )
        }
    }
}
