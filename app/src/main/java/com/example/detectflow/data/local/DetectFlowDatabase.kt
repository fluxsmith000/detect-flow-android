package com.example.detectflow.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "scripts")
data class ScriptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val enabled: Boolean,
    val iconKey: String,
    val colorKey: String,
    val actionsJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val batteryMode: String = "BALANCED",
    val safeModeJson: String = "{}",
    val profileId: String? = null
)

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetPackageName: String,
    val targetAppName: String,
    val defaultScriptId: String?,
    val orientation: String,
    val batteryMode: String,
    val safeModeJson: String,
    val panelPrefsJson: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "script_versions")
data class ScriptVersionEntity(
    @PrimaryKey val id: String,
    val scriptId: String,
    val versionNumber: Int,
    val savedAt: Long,
    val summary: String,
    val actionCount: Int,
    val scriptJson: String
)

@Entity(tableName = "execution_history")
data class ExecutionHistoryEntity(
    @PrimaryKey val id: String,
    val scriptId: String,
    val scriptName: String,
    val startTime: Long,
    val endTime: Long,
    val durationMs: Long,
    val result: String,
    val completedActions: Int,
    val totalActions: Int,
    val failureReason: String?
)

@Dao
interface ScriptDao {
    @Query("SELECT * FROM scripts ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ScriptEntity>>

    @Query("SELECT * FROM scripts ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<ScriptEntity>

    @Query("SELECT * FROM scripts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ScriptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScriptEntity)

    @Query("DELETE FROM scripts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM scripts")
    suspend fun deleteAll()
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<ProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ScriptVersionDao {
    @Query("SELECT * FROM script_versions WHERE scriptId = :scriptId ORDER BY versionNumber DESC")
    fun observeForScript(scriptId: String): Flow<List<ScriptVersionEntity>>

    @Query("SELECT * FROM script_versions ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<ScriptVersionEntity>>

    @Query("SELECT * FROM script_versions WHERE scriptId = :scriptId ORDER BY versionNumber DESC")
    suspend fun getForScriptOnce(scriptId: String): List<ScriptVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ScriptVersionEntity)

    @Query("DELETE FROM script_versions WHERE scriptId = :scriptId")
    suspend fun deleteForScript(scriptId: String)

    @Query("DELETE FROM script_versions WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ExecutionHistoryDao {
    @Query("SELECT * FROM execution_history ORDER BY startTime DESC")
    fun observeAll(): Flow<List<ExecutionHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ExecutionHistoryEntity)

    @Query("DELETE FROM execution_history")
    suspend fun clearAll()
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE scripts ADD COLUMN batteryMode TEXT NOT NULL DEFAULT 'BALANCED'")
        db.execSQL("ALTER TABLE scripts ADD COLUMN safeModeJson TEXT NOT NULL DEFAULT '{}'")
        db.execSQL("ALTER TABLE scripts ADD COLUMN profileId TEXT")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS profiles (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                targetPackageName TEXT NOT NULL,
                targetAppName TEXT NOT NULL,
                defaultScriptId TEXT,
                orientation TEXT NOT NULL,
                batteryMode TEXT NOT NULL,
                safeModeJson TEXT NOT NULL,
                panelPrefsJson TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS script_versions (
                id TEXT NOT NULL PRIMARY KEY,
                scriptId TEXT NOT NULL,
                versionNumber INTEGER NOT NULL,
                savedAt INTEGER NOT NULL,
                summary TEXT NOT NULL,
                actionCount INTEGER NOT NULL,
                scriptJson TEXT NOT NULL
            )
            """.trimIndent()
        )
    }
}

@Database(
    entities = [
        ScriptEntity::class,
        ProfileEntity::class,
        ScriptVersionEntity::class,
        ExecutionHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DetectFlowDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao
    abstract fun profileDao(): ProfileDao
    abstract fun versionDao(): ScriptVersionDao
    abstract fun historyDao(): ExecutionHistoryDao
}
