package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.entities.GamificationProfileEntity
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.ObsessionProfileEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.TaskEntity
import com.example.data.repository.ObsessionRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Regression tests for the Elephant-Goldfish Model (EGM) review fixes:
 * - C1: Backup/Restore preserves all 18 v27 columns on tasks, habits, and multi-profile gamification_profile.
 * - H2: Validation rejects v2 backups missing metadata.checksumSha256.
 * - M1: ObsessionRepository.saveProfile preserves totalPausedDays when computing targetDateIso.
 */
@RunWith(RobolectricTestRunner::class)
class EgmReviewFixesUnitTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal"))
            db.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Work"))
        }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun backupRestore_preservesAll18V27ColumnsAndMultiProfileGamification() = runBlocking {
        // Seed task with all 3 v27 columns
        val parentId = db.taskDao().insertTask(
            TaskEntity(
                profileId = 1L, title = "Parent", category = "Work", dueDateIso = "2026-12-20",
                eisenhowerQuadrant = "DO_FIRST", manualOrderIndex = 3
            )
        )
        db.taskDao().insertTask(
            TaskEntity(
                profileId = 1L, title = "Child", category = "Work", dueDateIso = "2026-12-21",
                parentTaskId = parentId, eisenhowerQuadrant = "SCHEDULE", manualOrderIndex = 7
            )
        )

        // Seed habit with all 10 v27 columns
        db.habitDao().insertHabit(
            HabitEntity(
                profileId = 1L, title = "Read",
                habitType = "MEASURABLE", unit = "pages", targetValue = 30.0,
                targetOperator = "AT_LEAST", frequencyType = "SELECTED_DAYS",
                frequencyCount = 3, frequencyDays = "MONDAY,WEDNESDAY,FRIDAY",
                dailyValuesJson = "{\"2026-12-20\":15.0}",
                skippedDatesJson = "[\"2026-12-19\"]",
                isPaused = true
            )
        )

        // Seed TWO gamification profiles with all 5 v27 columns
        db.gamificationDao().insertOrUpdateProfile(
            GamificationProfileEntity(
                id = 1L, currentXp = 500, currentCoins = 120, currentLevel = 4, hunterRank = "C",
                streakFreezeCount = 3, bestStreak = 21, lastStreakDateIso = "2026-12-20",
                streakSaverEnabled = true, streakSaverTime = "22:00"
            )
        )
        db.gamificationDao().insertOrUpdateProfile(
            GamificationProfileEntity(
                id = 2L, currentXp = 950, currentCoins = 300, currentLevel = 7, hunterRank = "B",
                streakFreezeCount = 5, bestStreak = 45, lastStreakDateIso = "2026-12-19",
                streakSaverEnabled = false, streakSaverTime = "21:15"
            )
        )

        val json = DataExportImportManager.exportAllData(db)
        assertTrue(DataExportImportManager.validateBackup(json) is DataExportImportManager.ValidationResult.Valid)

        val restored = DataExportImportManager.restoreData(db, json, null)
        assertTrue(restored is DataExportImportManager.RestoreResult.Success)

        // Verify tasks v27 fields
        val childTask = db.taskDao().getAllTasksList().first { it.title == "Child" }
        assertEquals(parentId, childTask.parentTaskId)
        assertEquals("SCHEDULE", childTask.eisenhowerQuadrant)
        assertEquals(7, childTask.manualOrderIndex)

        // Verify habit v27 fields
        val habit = db.habitDao().getAllHabitsList().first { it.title == "Read" }
        assertEquals("MEASURABLE", habit.habitType)
        assertEquals("pages", habit.unit)
        assertEquals(30.0, habit.targetValue, 0.001)
        assertEquals("AT_LEAST", habit.targetOperator)
        assertEquals("SELECTED_DAYS", habit.frequencyType)
        assertEquals(3, habit.frequencyCount)
        assertEquals("MONDAY,WEDNESDAY,FRIDAY", habit.frequencyDays)
        assertEquals("{\"2026-12-20\":15.0}", habit.dailyValuesJson)
        assertEquals("[\"2026-12-19\"]", habit.skippedDatesJson)
        assertTrue(habit.isPaused)

        // Verify BOTH gamification profiles & all 5 v27 columns
        val gp1 = db.gamificationDao().getProfile(1L)!!
        assertEquals(500L, gp1.currentXp)
        assertEquals(3, gp1.streakFreezeCount)
        assertEquals(21, gp1.bestStreak)
        assertEquals("2026-12-20", gp1.lastStreakDateIso)
        assertTrue(gp1.streakSaverEnabled)
        assertEquals("22:00", gp1.streakSaverTime)

        val gp2 = db.gamificationDao().getProfile(2L)!!
        assertEquals(950L, gp2.currentXp)
        assertEquals(300, gp2.currentCoins)
        assertEquals("B", gp2.hunterRank)
        assertEquals(5, gp2.streakFreezeCount)
        assertEquals(45, gp2.bestStreak)
        assertEquals("2026-12-19", gp2.lastStreakDateIso)
        assertEquals("21:15", gp2.streakSaverTime)
    }

    @Test
    fun validateBackup_rejectsV2BackupMissingChecksum() = runBlocking {
        val json = DataExportImportManager.exportAllData(db)
        val root = JSONObject(json)
        root.getJSONObject("metadata").remove("checksumSha256")
        val tampered = root.toString()

        val result = DataExportImportManager.validateBackup(tampered)
        assertTrue("Expected Invalid when v2 backup lacks checksumSha256", result is DataExportImportManager.ValidationResult.Invalid)
    }

    @Test
    fun obsessionRepository_saveProfile_preservesTotalPausedDays() = runBlocking {
        val repo = ObsessionRepository(db)
        val savedId = repo.saveProfile(
            ObsessionProfileEntity(
                profileId = 1L,
                title = "Pause Test",
                startDateIso = "2026-12-01",
                targetDateIso = "2026-12-30",
                durationDays = 30,
                totalPausedDays = 5
            )
        )
        val reloaded = db.obsessionDao().getProfileById(savedId)!!
        // 30 days + 5 paused days => 2026-12-01 + 34 days = 2027-01-04
        assertEquals("2027-01-04", reloaded.targetDateIso)
    }
}
