package shree.office.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import shree.office.data.local.OfficeDashboardRepository
import shree.office.data.local.OfficeRecordEntity
import shree.office.data.local.OfficeTaskEntity
import shree.office.data.local.RecordCategory
import shree.office.data.local.RecordStatus
import shree.office.data.local.ShreeOfficeDatabase
import shree.office.data.local.TaskPriority

enum class DashboardTaskFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    DONE("Done")
}

data class DashboardUiState(
    val records: List<OfficeRecordEntity> = emptyList(),
    val tasks: List<OfficeTaskEntity> = emptyList(),
    val recordCount: Int = 0,
    val totalAmount: Double = 0.0,
    val pendingTasks: Int = 0,
    val completedTasks: Int = 0,
    val taskFilter: DashboardTaskFilter = DashboardTaskFilter.ALL,
    val selectedCategory: RecordCategory? = null
) {
    val totalTasks: Int get() = pendingTasks + completedTasks
    val completionRatio: Float
        get() = if (totalTasks == 0) 0f else (completedTasks.toFloat() / totalTasks.toFloat()).coerceIn(0f, 1f)
}

// MVVM ViewModel managing Room-backed Office Records and Tasks for the Dashboard screen
class OfficeDashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OfficeDashboardRepository(
        ShreeOfficeDatabase.getInstance(application.applicationContext).officeDao()
    )

    private val taskFilterFlow = MutableStateFlow(DashboardTaskFilter.ALL)
    private val categoryFilterFlow = MutableStateFlow<RecordCategory?>(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.allRecords,
        repository.allTasks,
        repository.totalRecordAmount,
        taskFilterFlow,
        categoryFilterFlow
    ) { records, tasks, totalAmount, taskFilter, catFilter ->
        val pending = tasks.count { !it.isCompleted }
        val completed = tasks.count { it.isCompleted }
        DashboardUiState(
            records = records,
            tasks = tasks,
            recordCount = records.size,
            totalAmount = totalAmount,
            pendingTasks = pending,
            completedTasks = completed,
            taskFilter = taskFilter,
            selectedCategory = catFilter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.seedStarterDataIfEmpty()
        }
    }

    fun setTaskFilter(filter: DashboardTaskFilter) {
        taskFilterFlow.value = filter
    }

    fun setCategoryFilter(category: RecordCategory?) {
        categoryFilterFlow.value = category
    }

    fun addRecord(
        title: String,
        category: RecordCategory,
        status: RecordStatus,
        amount: Double,
        notes: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.addRecord(title, category, status, amount, notes)
        }
    }

    fun cycleRecordStatus(record: OfficeRecordEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.cycleRecordStatus(record)
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteRecordById(id)
        }
    }

    fun addTask(
        title: String,
        description: String,
        priority: TaskPriority,
        dueDaysFromNow: Int?
    ) {
        if (title.isBlank()) return
        val dueMillis = dueDaysFromNow?.let { days ->
            System.currentTimeMillis() + days.toLong() * 24L * 60L * 60L * 1000L
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.addTask(title, description, priority, dueMillis)
        }
    }

    fun toggleTaskCompleted(task: OfficeTaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setTaskCompleted(task.id, !task.isCompleted)
        }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteTaskById(id)
        }
    }
}
