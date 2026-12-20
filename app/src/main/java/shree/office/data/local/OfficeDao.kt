package shree.office.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OfficeDao {
    @Query("SELECT * FROM office_records ORDER BY updatedAt DESC")
    fun observeAllRecords(): Flow<List<OfficeRecordEntity>>

    @Query("SELECT COUNT(*) FROM office_records")
    fun observeRecordCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM office_records")
    fun observeTotalRecordAmount(): Flow<Double>

    @Query("SELECT COUNT(*) FROM office_records")
    suspend fun countRecords(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: OfficeRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<OfficeRecordEntity>)

    @Update
    suspend fun updateRecord(record: OfficeRecordEntity)

    @Query("UPDATE office_records SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateRecordStatus(id: Long, status: String, updatedAt: Long)

    @Query("DELETE FROM office_records WHERE id = :id")
    suspend fun deleteRecordById(id: Long)

    @Query("SELECT * FROM office_tasks ORDER BY isCompleted ASC, CASE priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END ASC, createdAt DESC")
    fun observeAllTasks(): Flow<List<OfficeTaskEntity>>

    @Query("SELECT COUNT(*) FROM office_tasks WHERE isCompleted = 0")
    fun observePendingTaskCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM office_tasks WHERE isCompleted = 1")
    fun observeCompletedTaskCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM office_tasks")
    suspend fun countTasks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: OfficeTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<OfficeTaskEntity>)

    @Update
    suspend fun updateTask(task: OfficeTaskEntity)

    @Query("UPDATE office_tasks SET isCompleted = :completed WHERE id = :id")
    suspend fun setTaskCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM office_tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)
}
