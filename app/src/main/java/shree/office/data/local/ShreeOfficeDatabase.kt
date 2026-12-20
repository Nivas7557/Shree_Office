package shree.office.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [OfficeRecordEntity::class, OfficeTaskEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ShreeOfficeDatabase : RoomDatabase() {
    abstract fun officeDao(): OfficeDao

    companion object {
        @Volatile
        private var INSTANCE: ShreeOfficeDatabase? = null

        fun getInstance(context: Context): ShreeOfficeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShreeOfficeDatabase::class.java,
                    "shree_office_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
