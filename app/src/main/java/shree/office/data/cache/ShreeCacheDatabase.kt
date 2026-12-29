package shree.office.data.cache

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// Device-local Room database caching parsed DocDocument and chunked SheetWorkbook trees for instant reopening
@Database(
    entities = [CachedDocumentEntity::class, CachedSheetCellChunkEntity::class],
    version = 2,
    exportSchema = false
)
abstract class ShreeCacheDatabase : RoomDatabase() {
    abstract fun documentCacheDao(): DocumentCacheDao

    companion object {
        private const val DB_NAME = "shree_office_cache.db"

        @Volatile
        private var instance: ShreeCacheDatabase? = null

        fun getInstance(context: Context): ShreeCacheDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShreeCacheDatabase::class.java,
                    DB_NAME
                )
                    // Safe because this DB is strictly a derived cache — source OOXML files on disk remain canonical
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
