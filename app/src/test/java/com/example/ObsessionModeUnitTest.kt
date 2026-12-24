package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.MIGRATION_27_28
import com.example.data.local.entities.FocusSessionEntity
import com.example.data.local.entities.GamificationProfileEntity
import com.example.data.local.entities.ObsessionMilestoneEntity
import com.example.data.local.entities.ObsessionProfileEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.data.repository.ObsessionRepository
import com.example.domain.obsession.ObsessionEngine
import com.example.domain.obsession.ObsessionStatus
import com.example.domain.tracker.UsageStatsSleepEstimator
import com.example.ui.navigation.NavigationItem
import com.example.ui.screens.settings.SettingsSubpage
import com.example.ui.screens.settings.getSettingsSearchRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class ObsessionModeUnitTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: ObsessionRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ObsessionRepository(db)
        runBlocking {
            db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Primary"))
            db.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Work"))
            db.gamificationDao().insertOrUpdateProfile(
                GamificationProfileEntity(id = 1L, currentXp = 0, currentCoins = 0, currentLevel = 1, hunterRank = "E")
            )
        }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun primarySwitchAndProfileIsolation_workCorrectly() = runBlocking {
        val p1a = repo.saveProfile(
            ObsessionProfileEntity(
                profileId = 1L, title = "Master Android",
                startDateIso = "2026-12-01", targetDateIso = "2026-12-30", durationDays = 30, isPrimary = true
            )
        )
        val p1b = repo.saveProfile(
            ObsessionProfileEntity(
                profileId = 1L, title = "Run 5K",
                startDateIso = "2026-12-01", targetDateIso = "2026-12-21", durationDays = 21, isPrimary = true
            )
        )
        val p2 = repo.saveProfile(
            ObsessionProfileEntity(
                profileId = 2L, title = "Ship Startup",
                startDateIso = "2026-12-01", targetDateIso = "2027-02-28", durationDays = 90, isPrimary = true
            )
        )

        val profile1List = repo.getProfilesFlow(1L).first()
        val profile2List = repo.getProfilesFlow(2L).first()
        assertEquals(2, profile1List.size)
        assertEquals(1, profile2List.size)
        assertEquals(p1b, profile1List.first { it.isPrimary }.id)
        assertEquals(1, profile1List.count { it.isPrimary })
        assertEquals(p2, profile2List.first().id)

        repo.setPrimary(1L, p1a)
        assertEquals(p1a, repo.getProfilesFlow(1L).first().first { it.isPrimary }.id)
    }

    @Test
    fun pauseResumeArchiveAndDuplicateCommitmentPrevention() = runBlocking {
        val id = repo.saveProfile(
            ObsessionProfileEntity(
                profileId = 1L, title = "DSA Prep",
                startDateIso = "2026-12-01", targetDateIso = "2026-12-30", durationDays = 30
            )
        )
        repo.pauseObsession(id)
        assertEquals(ObsessionStatus.PAUSED.name, db.obsessionDao().getProfileById(id)?.status)
        repo.resumeObsession(id)
        assertEquals(ObsessionStatus.ACTIVE.name, db.obsessionDao().getProfileById(id)?.status)

        val c1 = repo.linkCommitment(1L, id, "HABIT", 42L)
        val c2 = repo.linkCommitment(1L, id, "HABIT", 42L) // Duplicate ignored by unique index
        assertTrue(c1 > 0L)
        assertEquals(-1L, c2)
        assertEquals(1, repo.getCommitmentsFlow(1L, id).first().size)

        repo.archiveObsession(id)
        val archived = db.obsessionDao().getProfileById(id)
        assertEquals(ObsessionStatus.ARCHIVED.name, archived?.status)
        assertFalse(archived?.isPrimary == true)
    }

    @Test
    fun milestoneAndCompletionXpAwards_areStrictlyIdempotent() = runBlocking {
        val obsId = repo.saveProfile(
            ObsessionProfileEntity(
                profileId = 1L, title = "System Design",
                startDateIso = "2026-12-01", targetDateIso = "2026-12-30", durationDays = 30
            )
        )
        val msId = repo.saveMilestone(
            ObsessionMilestoneEntity(profileId = 1L, obsessionId = obsId, title = "Finish DDIA")
        )
        val ms = db.obsessionDao().getAllMilestonesList().first { it.id == msId }

        assertTrue(repo.toggleMilestoneCompleted(ms, rewardXp = 25))
        val afterFirst = db.gamificationDao().getProfile(1L)!!
        assertEquals(25, afterFirst.currentXp)
        assertEquals(10, afterFirst.currentCoins)

        // Uncheck & re-check should NOT award XP a second time
        val completedMs = db.obsessionDao().getAllMilestonesList().first { it.id == msId }
        repo.toggleMilestoneCompleted(completedMs, rewardXp = 25)
        val uncheckedMs = db.obsessionDao().getAllMilestonesList().first { it.id == msId }
        assertFalse(repo.toggleMilestoneCompleted(uncheckedMs, rewardXp = 25))
        assertEquals(25, db.gamificationDao().getProfile(1L)!!.currentXp)

        assertTrue(repo.completeObsession(obsId, rewardXp = 100))
        assertFalse(repo.completeObsession(obsId, rewardXp = 100))
        assertEquals(125, db.gamificationDao().getProfile(1L)!!.currentXp)
    }

    @Test
    fun obsessionEngine_focusDedupeInsightsAndRecoveryGuard() {
        val profile = ObsessionProfileEntity(
            id = 7L, profileId = 1L, title = "Android",
            startDateIso = "2026-12-10", targetDateIso = "2027-01-08", durationDays = 30,
            dailyFocusTargetMinutes = 60, weeklyFocusTargetMinutes = 300,
            maxDailyFocusWarningMinutes = 180, sleepTargetMinutes = 420
        )
        val sessions = listOf(
            // Valid today session (200m -> triggers excessive focus warning)
            FocusSessionEntity(id = 1L, obsessionId = 7L, mode = "POMODORO", actualFocusedSeconds = 12000, status = "COMPLETED", startedAtEpochMs = 1000L, endedAtEpochMs = 13000L, dateIso = "2026-12-20"),
            // Duplicate of session 1 — must be ignored!
            FocusSessionEntity(id = 2L, obsessionId = 7L, mode = "POMODORO", actualFocusedSeconds = 12000, status = "COMPLETED", startedAtEpochMs = 1000L, endedAtEpochMs = 13000L, dateIso = "2026-12-20"),
            // Cancelled — must be ignored!
            FocusSessionEntity(id = 3L, obsessionId = 7L, mode = "POMODORO", actualFocusedSeconds = 3600, status = "CANCELLED", startedAtEpochMs = 2000L, endedAtEpochMs = 5600L, dateIso = "2026-12-20"),
            // Last week session (300m)
            FocusSessionEntity(id = 4L, obsessionId = 7L, mode = "POMODORO", actualFocusedSeconds = 18000, status = "COMPLETED", startedAtEpochMs = 3000L, endedAtEpochMs = 21000L, dateIso = "2026-12-10")
        )
        val sleepLogs = listOf(
            SleepLogEntity(id = 1L, dateIso = "2026-12-19", bedTimeIso = "01:00", wakeTimeIso = "06:30", durationMinutes = 330, source = "MANUAL", isEstimateConfirmed = true),
            SleepLogEntity(id = 2L, dateIso = "2026-12-20", bedTimeIso = "01:30", wakeTimeIso = "06:30", durationMinutes = 300, source = "USAGE_ESTIMATE_CONFIRMED", isEstimateConfirmed = true)
        )
        val milestones = listOf(
            ObsessionMilestoneEntity(id = 1L, obsessionId = 7L, title = "Publish v1", targetDateIso = "2026-12-22", isCompleted = false)
        )

        val clock = ObsessionEngine.computeChallengeClock(profile, "2026-12-20")
        assertEquals(11, clock.currentDay)
        assertEquals(19, clock.remainingDays)

        val progress = ObsessionEngine.computeProgressBreakdown(profile, milestones, 2, 1, sessions, "2026-12-20")
        assertEquals(200, progress.focusMinutesToday) // Deduped!
        assertEquals(200, progress.focusMinutesThisWeek)
        assertEquals(300, progress.focusMinutesLastWeek)

        val recovery = ObsessionEngine.assessRecoveryBalance(profile, progress.focusMinutesToday, sleepLogs, "2026-12-20")
        assertTrue(recovery.excessiveFocusWarning)
        assertTrue(recovery.recommendsRestDay)
        assertEquals(1, recovery.confirmedSleepLogsCount)
        assertEquals(1, recovery.estimatedSleepLogsCount)
        assertEquals(315, recovery.averageSleepMinutesLast7Days)

        val insights = ObsessionEngine.generateInsights(profile, progress, milestones, recovery, "2026-12-20")
        assertTrue(insights.any { it.id.startsWith("focus_drop_") })
        assertTrue(insights.any { it.id.startsWith("ms_soon_") })
        assertTrue(insights.any { it.id.startsWith("excess_focus_") })
        assertTrue(insights.any { it.id.startsWith("low_sleep_") })
    }

    @Test
    fun usageStatsSleepEstimator_findsLongestInactivityGap() {
        val zone = ZoneId.of("UTC")
        val t1 = LocalDate.of(2026, 12, 19).atTime(LocalTime.of(22, 30)).atZone(zone).toInstant().toEpochMilli()
        val t2 = LocalDate.of(2026, 12, 19).atTime(LocalTime.of(23, 0)).atZone(zone).toInstant().toEpochMilli()
        val t3 = LocalDate.of(2026, 12, 20).atTime(LocalTime.of(6, 30)).atZone(zone).toInstant().toEpochMilli()

        val estimate = UsageStatsSleepEstimator.estimateFromTimestamps(listOf(t1, t2, t3), "2026-12-20", zone)
        assertNotNull(estimate)
        assertEquals("23:00", estimate!!.estimatedBedTimeIso)
        assertEquals("06:30", estimate.estimatedWakeTimeIso)
        assertEquals(450, estimate.inactiveDurationMinutes)

        // Too-short gap returns null
        assertNull(UsageStatsSleepEstimator.estimateFromTimestamps(listOf(t1, t2), "2026-12-20", zone))
    }

    @Test
    fun migration27To28_preservesFocusSessionsAndCreatesObsessionTables() {
        val dbName = "migration_27_28_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(27) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `focus_sessions` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `profileId` INTEGER NOT NULL,
                                `mode` TEXT NOT NULL,
                                `linkedTaskId` INTEGER,
                                `linkedHabitId` INTEGER,
                                `label` TEXT NOT NULL,
                                `plannedDurationSeconds` INTEGER NOT NULL,
                                `actualFocusedSeconds` INTEGER NOT NULL,
                                `strictMode` INTEGER NOT NULL,
                                `status` TEXT NOT NULL,
                                `startedAtEpochMs` INTEGER NOT NULL,
                                `endedAtEpochMs` INTEGER NOT NULL,
                                `dateIso` TEXT NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("INSERT INTO focus_sessions VALUES (1, 1, 'POMODORO', NULL, NULL, 'Study', 1500, 1500, 0, 'COMPLETED', 100, 1600, '2026-12-20')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                }).build()
        )
        val sqlite = helper.writableDatabase
        MIGRATION_27_28.migrate(sqlite)
        sqlite.query("SELECT label, obsessionId FROM focus_sessions WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Study", c.getString(0))
            assertTrue(c.isNull(1))
        }
        sqlite.query("SELECT name FROM sqlite_master WHERE type='table' AND name='obsession_profiles'").use { c ->
            assertTrue(c.moveToFirst())
        }
        sqlite.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun backupRestoreV28_roundTripsAllObsessionDataAndFocusLink() = runBlocking {
        val obsId = repo.saveProfile(
            ObsessionProfileEntity(
                profileId = 1L, title = "Backup Test Obsession",
                startDateIso = "2026-12-01", targetDateIso = "2026-12-30", durationDays = 30
            )
        )
        repo.linkCommitment(1L, obsId, "TASK", 99L)
        repo.saveMilestone(ObsessionMilestoneEntity(profileId = 1L, obsessionId = obsId, title = "M1"))
        db.focusDao().insertSession(
            FocusSessionEntity(
                profileId = 1L, obsessionId = obsId, mode = "POMODORO",
                actualFocusedSeconds = 1500, status = "COMPLETED",
                startedAtEpochMs = 5000L, endedAtEpochMs = 6500L, dateIso = "2026-12-20"
            )
        )

        assertEquals(30, DataExportImportManager.DATABASE_VERSION)
        assertEquals(62, DataExportImportManager.ALL_ENTITY_KEYS.size)

        val json = DataExportImportManager.exportAllData(db)
        val validation = DataExportImportManager.validateBackup(json)
        assertTrue(validation is DataExportImportManager.ValidationResult.Valid)

        // Wipe and restore
        db.obsessionDao().clearAllMilestones()
        db.obsessionDao().clearAllCommitments()
        db.obsessionDao().clearAllProfiles()
        db.focusDao().clearAllSessions()

        val restoreResult = DataExportImportManager.restoreData(db, json, null)
        assertTrue(restoreResult is DataExportImportManager.RestoreResult.Success)

        assertEquals(1, db.obsessionDao().getAllProfilesList().size)
        assertEquals(1, db.obsessionDao().getAllCommitmentsList().size)
        assertEquals(1, db.obsessionDao().getAllMilestonesList().size)
        assertEquals(obsId, db.focusDao().getAllSessionsList().first().obsessionId)
    }

    @Test
    fun navigationAndSettingsRegistry_includeObsessionMode() {
        assertTrue(NavigationItem.OBSESSION in NavigationItem.customizableDestinations)
        val items = getSettingsSearchRegistry()
        assertTrue(items.any { it.subpage == SettingsSubpage.OBSESSION })
    }
}
