package com.rexx.agent.core.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.CommandSource
import com.rexx.agent.core.model.HistoryItem
import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.model.RoutineStep
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val id: String,
    val transcript: String,
    val reply: String,
    val languageTag: String,
    val source: String,
    val timestampEpochMs: Long,
    val timestampLabel: String,
    val succeeded: Boolean,
    val aiReported: Boolean
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val triggerPhrase: String,
    val languageTag: String,
    val stepsJson: String,
    val isEnabled: Boolean,
    val updatedAtEpochMs: Long
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY timestampEpochMs DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HistoryEntity)

    @Query("UPDATE history SET aiReported = 1 WHERE id = :id")
    suspend fun markReported(id: String)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM history")
    suspend fun clearAll()
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines ORDER BY updatedAtEpochMs DESC")
    suspend fun getAllOnce(): List<RoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RoutineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<RoutineEntity>)

    @Query("UPDATE routines SET isEnabled = :enabled, updatedAtEpochMs = :updatedAt WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, updatedAt: Long)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM routines")
    suspend fun clearAll()
}

@Database(
    entities = [HistoryEntity::class, RoutineEntity::class],
    version = 1,
    exportSchema = false
)
abstract class RexxDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun routineDao(): RoutineDao
}

fun HistoryEntity.toModel(): HistoryItem = HistoryItem(
    id = id,
    transcript = transcript,
    reply = reply,
    language = AppLanguage.entries.firstOrNull { it.tag == languageTag } ?: AppLanguage.ENGLISH,
    source = CommandSource.entries.firstOrNull { it.name == source } ?: CommandSource.RULE_ENGINE,
    timestampLabel = timestampLabel,
    succeeded = succeeded,
    aiReported = aiReported,
    timestampEpochMs = timestampEpochMs
)

fun HistoryItem.toEntity(
    epochMs: Long = if (timestampEpochMs > 0L) timestampEpochMs else System.currentTimeMillis()
): HistoryEntity = HistoryEntity(
    id = id,
    transcript = transcript,
    reply = reply,
    languageTag = language.tag,
    source = source.name,
    timestampEpochMs = epochMs,
    timestampLabel = timestampLabel,
    succeeded = succeeded,
    aiReported = aiReported
)

fun RoutineEntity.toModel(json: Json): Routine {
    val steps = try {
        json.decodeFromString<List<RoutineStep>>(stepsJson)
    } catch (_: Exception) {
        emptyList()
    }
    return Routine(
        id = id,
        name = name,
        triggerPhrase = triggerPhrase,
        language = AppLanguage.entries.firstOrNull { it.tag == languageTag } ?: AppLanguage.ENGLISH,
        steps = steps,
        isEnabled = isEnabled
    )
}

fun Routine.toEntity(json: Json, updatedAt: Long = System.currentTimeMillis()): RoutineEntity = RoutineEntity(
    id = id,
    name = name,
    triggerPhrase = triggerPhrase,
    languageTag = language.tag,
    stepsJson = json.encodeToString(steps),
    isEnabled = isEnabled,
    updatedAtEpochMs = updatedAt
)
