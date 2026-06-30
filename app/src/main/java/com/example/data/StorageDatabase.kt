package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- Entities ---

@Entity(tableName = "recycle_bin")
data class RecycleBinItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val originalPath: String,
    val mimeType: String,
    val size: Long,
    val trashedAt: Long = System.currentTimeMillis(),
    val retentionDays: Int = 7
)

@Entity(tableName = "exclusions")
data class Exclusion(
    @PrimaryKey val path: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "scan_history")
data class ScanHistory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val totalScannedSize: Long,
    val totalScannedCount: Long,
    val cleanedSize: Long
)

// --- DAOs ---

@Dao
interface RecycleBinDao {
    @Query("SELECT * FROM recycle_bin ORDER BY trashedAt DESC")
    fun getAllItemsFlow(): Flow<List<RecycleBinItem>>

    @Query("SELECT * FROM recycle_bin ORDER BY trashedAt DESC")
    suspend fun getAllItems(): List<RecycleBinItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RecycleBinItem): Long

    @Delete
    suspend fun delete(item: RecycleBinItem)

    @Query("DELETE FROM recycle_bin WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM recycle_bin")
    suspend fun deleteAll()
}

@Dao
interface ExclusionDao {
    @Query("SELECT * FROM exclusions ORDER BY addedAt DESC")
    fun getAllFlow(): Flow<List<Exclusion>>

    @Query("SELECT * FROM exclusions")
    suspend fun getAll(): List<Exclusion>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exclusion: Exclusion)

    @Delete
    suspend fun delete(exclusion: Exclusion)

    @Query("DELETE FROM exclusions WHERE path = :path")
    suspend fun deleteByPath(path: String)
}

@Dao
interface ScanHistoryDao {
    @Query("SELECT * FROM scan_history ORDER BY timestamp DESC")
    fun getAllFlow(): Flow<List<ScanHistory>>

    @Query("SELECT * FROM scan_history ORDER BY timestamp DESC LIMIT 10")
    suspend fun getRecent(): List<ScanHistory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(history: ScanHistory): Long
}

// --- Database ---

@Database(
    entities = [RecycleBinItem::class, Exclusion::class, ScanHistory::class],
    version = 1,
    exportSchema = false
)
abstract class StorageDatabase : RoomDatabase() {
    abstract fun recycleBinDao(): RecycleBinDao
    abstract fun exclusionDao(): ExclusionDao
    abstract fun scanHistoryDao(): ScanHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: StorageDatabase? = null

        fun getDatabase(context: android.content.Context): StorageDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    StorageDatabase::class.java,
                    "storage_intelligence_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
