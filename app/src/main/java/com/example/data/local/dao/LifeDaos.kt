package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.ChallengeEntity
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.HoneycombShortcutEntity
import com.example.data.local.entities.TaskEntity
import com.example.data.local.entities.WaterLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun getTasksForProfile(profileId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE id = :id AND profileId = :profileId LIMIT 1")
    suspend fun getTaskByIdForProfile(id: Long, profileId: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    suspend fun getAllTasksList(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE profileId = :profileId ORDER BY createdAt DESC")
    suspend fun getTasksForProfileList(profileId: Long): List<TaskEntity>

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM tasks WHERE id = :id AND profileId = :profileId")
    suspend fun deleteTaskByIdForProfile(id: Long, profileId: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Query("DELETE FROM tasks WHERE profileId = :profileId")
    suspend fun deleteAllTasksForProfile(profileId: Long)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY orderIndex ASC, createdAt ASC")
    fun getAllHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE profileId = :profileId ORDER BY orderIndex ASC, createdAt ASC")
    fun getHabitsForProfile(profileId: Long): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY orderIndex ASC, createdAt ASC")
    suspend fun getAllHabitsList(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE profileId = :profileId ORDER BY orderIndex ASC, createdAt ASC")
    suspend fun getHabitsForProfileList(profileId: Long): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE id = :id LIMIT 1")
    suspend fun getHabitById(id: Long): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(habits: List<HabitEntity>)

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabitById(id: Long)

    @Query("DELETE FROM habits WHERE id = :id AND profileId = :profileId")
    suspend fun deleteHabitByIdForProfile(id: Long, profileId: Long)

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()

    @Query("DELETE FROM habits WHERE profileId = :profileId")
    suspend fun deleteAllHabitsForProfile(profileId: Long)
}

@Dao
interface ChallengeDao {
    @Query("SELECT * FROM challenges WHERE id = 1 LIMIT 1")
    fun getActiveChallengeFlow(): Flow<ChallengeEntity?>

    @Query("SELECT * FROM challenges WHERE id = 1 LIMIT 1")
    suspend fun getActiveChallenge(): ChallengeEntity?

    @Query("SELECT * FROM challenges WHERE id = :profileId LIMIT 1")
    fun getChallengeForProfileFlow(profileId: Long): Flow<ChallengeEntity?>

    @Query("SELECT * FROM challenges WHERE id = :profileId LIMIT 1")
    suspend fun getChallengeForProfile(profileId: Long): ChallengeEntity?

    @Query("SELECT * FROM challenges")
    suspend fun getAllChallenges(): List<ChallengeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateChallenge(challenge: ChallengeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChallenges(challenges: List<ChallengeEntity>)

    @Query("DELETE FROM challenges WHERE id = :profileId")
    suspend fun deleteChallengeForProfile(profileId: Long)

    @Query("DELETE FROM challenges")
    suspend fun deleteChallenge()
}

@Dao
interface WaterLogDao {
    @Query("SELECT * FROM water_logs WHERE profileId = 1 AND dateIso = :dateIso LIMIT 1")
    fun getWaterLogFlow(dateIso: String): Flow<WaterLogEntity?>

    @Query("SELECT * FROM water_logs WHERE profileId = :profileId AND dateIso = :dateIso LIMIT 1")
    fun getWaterLogForProfileFlow(profileId: Long, dateIso: String): Flow<WaterLogEntity?>

    @Query("SELECT * FROM water_logs WHERE profileId = 1 AND dateIso = :dateIso LIMIT 1")
    suspend fun getWaterLog(dateIso: String): WaterLogEntity?

    @Query("SELECT * FROM water_logs WHERE profileId = :profileId AND dateIso = :dateIso LIMIT 1")
    suspend fun getWaterLogForProfile(profileId: Long, dateIso: String): WaterLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateWaterLog(waterLog: WaterLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaterLogs(logs: List<WaterLogEntity>)

    @Query("SELECT * FROM water_logs ORDER BY dateIso DESC LIMIT 30")
    fun getRecentWaterLogs(): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs WHERE profileId = :profileId ORDER BY dateIso DESC LIMIT 30")
    fun getRecentWaterLogsForProfile(profileId: Long): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs ORDER BY dateIso DESC")
    suspend fun getAllWaterLogsList(): List<WaterLogEntity>

    @Query("SELECT * FROM water_logs WHERE profileId = :profileId ORDER BY dateIso DESC")
    suspend fun getWaterLogsForProfileList(profileId: Long): List<WaterLogEntity>

    @Query("DELETE FROM water_logs WHERE profileId = :profileId")
    suspend fun deleteAllWaterLogsForProfile(profileId: Long)

    @Query("DELETE FROM water_logs")
    suspend fun deleteAllWaterLogs()
}

@Dao
interface HoneycombShortcutDao {
    @Query("SELECT * FROM honeycomb_shortcuts ORDER BY orderIndex ASC, id ASC")
    fun getAllShortcuts(): Flow<List<HoneycombShortcutEntity>>

    @Query("SELECT * FROM honeycomb_shortcuts WHERE profileId = :profileId ORDER BY orderIndex ASC, id ASC")
    fun getShortcutsForProfile(profileId: Long): Flow<List<HoneycombShortcutEntity>>

    @Query("SELECT * FROM honeycomb_shortcuts ORDER BY orderIndex ASC, id ASC")
    suspend fun getAllShortcutsList(): List<HoneycombShortcutEntity>

    @Query("SELECT * FROM honeycomb_shortcuts WHERE profileId = :profileId ORDER BY orderIndex ASC, id ASC")
    suspend fun getShortcutsForProfileList(profileId: Long): List<HoneycombShortcutEntity>

    @Query("SELECT * FROM honeycomb_shortcuts WHERE id = :id LIMIT 1")
    suspend fun getShortcutById(id: Long): HoneycombShortcutEntity?

    @Query("SELECT * FROM honeycomb_shortcuts WHERE id = :id AND profileId = :profileId LIMIT 1")
    suspend fun getShortcutByIdForProfile(id: Long, profileId: Long): HoneycombShortcutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: HoneycombShortcutEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcuts(shortcuts: List<HoneycombShortcutEntity>)

    @Update
    suspend fun updateShortcut(shortcut: HoneycombShortcutEntity)

    @Query("UPDATE honeycomb_shortcuts SET coordQ = :q, coordR = :r, orderIndex = :orderIndex WHERE id = :id")
    suspend fun updateCoords(id: Long, q: Int, r: Int, orderIndex: Int)

    @Query("UPDATE honeycomb_shortcuts SET customTileName = :customTileName WHERE id = :id")
    suspend fun updateCustomTileName(id: Long, customTileName: String?)

    @Query("UPDATE honeycomb_shortcuts SET shape = :shape WHERE id = :id")
    suspend fun updateShape(id: Long, shape: String)

    @Query("UPDATE honeycomb_shortcuts SET shape = :shape")
    suspend fun updateAllShapes(shape: String)

    @Query("UPDATE honeycomb_shortcuts SET customColorHex = :customColorHex, colorSource = :colorSource WHERE id = :id")
    suspend fun updateColorSource(id: Long, customColorHex: Long?, colorSource: String)

    @Query("DELETE FROM honeycomb_shortcuts WHERE id = :id")
    suspend fun deleteShortcutById(id: Long)

    @Query("DELETE FROM honeycomb_shortcuts WHERE id = :id AND profileId = :profileId")
    suspend fun deleteShortcutByIdForProfile(id: Long, profileId: Long)

    @Query("DELETE FROM honeycomb_shortcuts WHERE type = :type AND targetId = :targetId")
    suspend fun deleteShortcutByTarget(type: String, targetId: String)

    @Query("DELETE FROM honeycomb_shortcuts WHERE profileId = :profileId")
    suspend fun deleteAllShortcutsForProfile(profileId: Long)

    @Query("DELETE FROM honeycomb_shortcuts")
    suspend fun clearAllShortcuts()
}
