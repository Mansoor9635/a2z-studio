package com.a2z.studio.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey val id: String,
    val createdAtMs: Long,
    val finishedAtMs: Long,
    val title: String,
    val toolId: String,
    val category: String,
    val preset: String,
    val outputFormat: String,
    val configJson: String,
    val inputUrisJson: String,
    val inputNamesJson: String,
    val totalInputBytes: Long,
    val totalOutputBytes: Long,
    val status: String,
    val progress: Float,
    val etaSeconds: Int,
    val engineLabel: String,
    val statusMessage: String,
    val errorKind: String,
    val errorNextStep: String,
    val outputsJson: String,
    val failuresJson: String,
    val isHardwareAccelerated: Boolean
)

@Entity(tableName = "saved_presets")
data class SavedPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val toolId: String,
    val preset: String,
    val outputFormat: String,
    val advancedJson: String,
    val createdAtMs: Long
)

@Dao
interface JobDao {
    @Query("SELECT * FROM jobs ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<JobEntity?>

    @Query("SELECT * FROM jobs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): JobEntity?

    @Query("SELECT * FROM jobs WHERE status = 'RUNNING'")
    suspend fun getOrphanedRunning(): List<JobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: JobEntity)

    @Query("DELETE FROM jobs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM jobs WHERE status IN ('COMPLETED','CANCELLED','FAILED','PARTIAL_FAILURE','OUTPUT_LARGER')")
    suspend fun clearFinished()
}

@Dao
interface PresetDao {
    @Query("SELECT * FROM saved_presets ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<SavedPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedPresetEntity)

    @Query("DELETE FROM saved_presets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [JobEntity::class, SavedPresetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class A2ZDatabase : RoomDatabase() {
    abstract fun jobDao(): JobDao
    abstract fun presetDao(): PresetDao

    companion object {
        @Volatile
        private var instance: A2ZDatabase? = null

        fun get(context: Context): A2ZDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                A2ZDatabase::class.java,
                "a2z_studio.db"
            ).build().also { instance = it }
        }
    }
}
