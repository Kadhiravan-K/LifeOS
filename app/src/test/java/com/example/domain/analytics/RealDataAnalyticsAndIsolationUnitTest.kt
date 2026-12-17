package com.example.domain.analytics

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.MIGRATION_21_22
import com.example.data.local.entities.WaterLogEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.data.repository.TaskRepository
import com.example.domain.gamification.GamificationEngine
import com.example.domain.intelligence.IntelligentPlanningEngine
import com.example.domain.intelligence.OverloadRiskLevel
import com.example.domain.model.HabitItem
import com.example.domain.model.HoneycombLayoutTemplate
import com.example.domain.model.PlanItem
import com.example.domain.model.PlanLevel
import com.example.domain.model.PlanMilestone
import com.example.domain.model.PlanStatus
import com.example.domain.model.RecurrenceType
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.utils.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Issue 08 Verification Suite:
 * - Newly created profiles start empty (zero tasks, habits, projects, labels, shortcuts, water logs, coins).
 * - Strict profile isolation across streaks, water logs, gamification, honeycomb templates, and analytics.
 * - Pure real-data calculations across ProductivityRadarEngine and IntelligentPlanningEngine.
 * - Zero-denominator safety, archived/deleted exclusions, recurring completions, date boundaries,
 *   MIGRATION_21_22 water_logs partitioning, and backup/restore recalculation parity.
 */
@RunWith(RobolectricTestRunner::class)
class RealDataAnalyticsAndIsolationUnitTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var preferences: UserPreferences
    private lateinit var taskRepository: TaskRepository
    private lateinit var repository: LifeRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val dsDir = File(context.filesDir, "datastore")
        if (dsDir.exists()) dsDir.deleteRecursively()

        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = UserPreferences(context)
        taskRepository = TaskRepository(db, preferences)
        repository = LifeRepository(db, preferences)
    }

    @After
    fun tearDown() {
        db.close()
        val dsDir = File(context.filesDir, "datastore")
        if (dsDir.exists()) dsDir.deleteRecursively()
    }

    @Test
    fun `newly created profile starts completely empty without sample or seeded data`() = runBlocking {
        repository.ensureDefaultPersonalProfileExists()
        repository.setActiveProfileId(1L)

        // Populate Profile 1 with user records
        val today = DateUtils.todayString()
        repository.insertTask(TaskItem(profileId = 1L, title = "P1 Task", dueDateIso = today, isOneTimeCompleted = true))
        repository.insertHabit(HabitItem(profileId = 1L, title = "P1 Habit"))
        repository.addWater(1200, today, 2000)

        // Create and switch to Profile 2
        val profile2Id = repository.createProfile("Focus Work", "💼", 0xFF3B82F6L)
        repository.setActiveProfileId(profile2Id)

        // Calling lifecycle startup helpers must never inject mock/sample data into Profile 2
        repository.seedDefaultProjectsAndLabels()
        repository.seedDefaultHoneycombShortcuts()
        repository.seedDefaultGamification()
        repository.applyHoneycombTemplate(HoneycombLayoutTemplate.STANDARD)

        assertEquals(0, db.taskDao().getTasksForProfileList(profile2Id).size)
        assertEquals(0, db.habitDao().getHabitsForProfileList(profile2Id).size)
        assertEquals(0, db.projectDao().getAllProjectsForProfileList(profile2Id).size)
        assertEquals(0, db.labelDao().getAllLabelsForProfileList(profile2Id).size)
        assertEquals(0, db.honeycombShortcutDao().getShortcutsForProfileList(profile2Id).size)
        assertEquals(0, db.planDao().getPlansForProfileList(profile2Id).size)
        assertEquals(0, db.waterLogDao().getWaterLogsForProfileList(profile2Id).size)

        val waterP2 = repository.getWaterLogForDate(today).first()
        assertEquals(0, waterP2.amountMl)

        val gamP2 = repository.gamificationProfileFlow.first()
        assertEquals(0L, gamP2.currentXp)
        assertEquals(0, gamP2.currentCoins)
        assertEquals(1, gamP2.currentLevel)

        val habitStreakP2 = repository.habitStreaksFlow.first()
        assertEquals(0, habitStreakP2.currentStreak)
        val taskStreakP2 = repository.taskStreaksFlow.first()
        assertEquals(0, taskStreakP2.currentStreak)

        val challengeP2 = repository.challengeStateFlow.first()
        assertTrue(challengeP2.logs.isEmpty())
        assertEquals(0, challengeP2.completedDaysCount)
    }

    @Test
    fun `zero record analytics distinguish unmeasured state across all periods and zero denominators`() {
        ProductivityPeriod.entries.forEach { period ->
            val radar = ProductivityRadarEngine.calculate(
                tasks = emptyList(),
                habits = emptyList(),
                waterCurrentMl = 0,
                waterGoalMl = 0,
                plans = emptyList(),
                currentStreak = 0,
                period = period,
                todayIso = "2026-11-10"
            )
            assertFalse("Period $period with empty data must not claim sufficient data", radar.hasSufficientData)
            assertEquals(0, radar.overallScorePercent)
            assertEquals("No Activity Recorded", radar.ratingTier)
            radar.dimensions.forEach { dim ->
                assertFalse("${dim.dimension} must report hasData == false when empty", dim.hasData)
                assertEquals(0, dim.scorePercent)
            }
        }

        val workload = IntelligentPlanningEngine.analyzeWorkload(
            tasks = emptyList(),
            habits = emptyList(),
            todayIso = "2026-11-10",
            lowestRadarDimension = null
        )
        assertEquals(0, workload.totalScheduled)
        assertEquals(0, workload.completedCount)
        assertEquals(0, workload.pendingCount)
        assertEquals(0, workload.overdueCount)
        assertEquals(0, workload.overloadScore)
        assertEquals(OverloadRiskLevel.LOW, workload.riskLevel)
        assertTrue(workload.suggestions.isEmpty())
    }

    @Test
    fun `future tasks archived tasks and incomplete tasks obey real data boundaries`() {
        val today = "2026-11-10"
        val tomorrow = "2026-11-11"

        // Only a future task + an archived task exist
        val futureAndArchived = ProductivityRadarEngine.calculate(
            tasks = listOf(
                TaskItem(id = 1, title = "Tomorrow Task", dueDateIso = tomorrow, isOneTimeCompleted = false),
                TaskItem(id = 2, title = "Archived Today", dueDateIso = today, isOneTimeCompleted = false, isArchived = true)
            ),
            habits = emptyList(),
            waterCurrentMl = 0,
            waterGoalMl = 2000,
            todayIso = today
        )
        assertFalse("Future/archived tasks must not fabricate daily score", futureAndArchived.hasSufficientData)
        assertFalse(futureAndArchived.dimensions.first { it.dimension == RadarDimension.TASKS }.hasData)

        // One real incomplete task today: hasData == true AND scorePercent == 0
        val singleIncomplete = ProductivityRadarEngine.calculate(
            tasks = listOf(
                TaskItem(id = 3, title = "Today Pending", dueDateIso = today, isOneTimeCompleted = false)
            ),
            habits = emptyList(),
            waterCurrentMl = 0,
            waterGoalMl = 2000,
            todayIso = today
        )
        assertTrue(singleIncomplete.hasSufficientData)
        val taskDim = singleIncomplete.dimensions.first { it.dimension == RadarDimension.TASKS }
        assertTrue("Configured today task must mark hasData == true even at 0%", taskDim.hasData)
        assertEquals(0, taskDim.scorePercent)

        // Workload engine excludes archived, counts P1/URGENT priority and recurring completions
        val workload = IntelligentPlanningEngine.analyzeWorkload(
            tasks = listOf(
                TaskItem(id = 10, title = "Archived Urgent", priority = TaskPriority.P1, isArchived = true, dueDateIso = today),
                TaskItem(
                    id = 11,
                    title = "Recurring Done Today",
                    dueDateIso = "2026-11-01",
                    recurrenceType = RecurrenceType.DAILY,
                    completedDates = setOf(today)
                ),
                TaskItem(id = 12, title = "Pending P1", priority = TaskPriority.URGENT, dueDateIso = "2026-11-09")
            ),
            habits = emptyList(),
            todayIso = today
        )
        assertEquals(2, workload.totalScheduled)
        assertEquals(1, workload.completedCount)
        assertEquals(1, workload.pendingCount)
        assertEquals(1, workload.highPriorityCount)
        assertEquals(1, workload.overdueCount)
    }

    @Test
    fun `recurring tasks plans without milestones and yearly habits compute accurately`() {
        val today = LocalDate.of(2026, 11, 10)
        val todayIso = today.format(DateTimeFormatter.ISO_DATE)
        val yesterdayIso = today.minusDays(1).format(DateTimeFormatter.ISO_DATE)

        val dailyTask = TaskItem(
            id = 1,
            title = "Daily Standup",
            dueDateIso = yesterdayIso,
            recurrenceType = RecurrenceType.DAILY,
            completedDates = setOf(todayIso),
            isOneTimeCompleted = false,
            isCompletedForDate = false
        )

        // Daily view sees today's scheduled occurrence completed (1/1 = 100%)
        val dailyRadar = ProductivityRadarEngine.calculate(
            tasks = listOf(dailyTask),
            habits = emptyList(),
            waterCurrentMl = 0,
            waterGoalMl = 2000,
            period = ProductivityPeriod.DAILY,
            todayIso = todayIso
        )
        assertEquals(100, dailyRadar.scoreFor(RadarDimension.TASKS))

        // Weekly view sees 2 scheduled occurrences (yesterday & today), 1 completed (50%)
        val weeklyRadar = ProductivityRadarEngine.calculate(
            tasks = listOf(dailyTask),
            habits = emptyList(),
            waterCurrentMl = 0,
            waterGoalMl = 2000,
            period = ProductivityPeriod.WEEKLY,
            todayIso = todayIso
        )
        assertEquals(50, weeklyRadar.scoreFor(RadarDimension.TASKS))

        // Plan without milestones uses plan status / progress fraction rather than hard 0
        val completedMilestoneFreePlan = PlanItem(
            id = 99,
            title = "Quarter Review",
            level = PlanLevel.QUARTERLY,
            startDateIso = yesterdayIso,
            targetDateIso = todayIso,
            status = PlanStatus.COMPLETED,
            milestones = emptyList()
        )
        // Habit created 9 days ago (10 active days total including today), completed on 5 days = 50%
        val created10DaysAgoMs = today.minusDays(9).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val yearlyHabit = HabitItem(
            id = 5,
            title = "Deep Reading",
            completedDates = (0..4).map { today.minusDays(it.toLong()).format(DateTimeFormatter.ISO_DATE) }.toSet(),
            createdAt = created10DaysAgoMs
        )

        val yearlyRadar = ProductivityRadarEngine.calculate(
            tasks = emptyList(),
            habits = listOf(yearlyHabit),
            waterCurrentMl = 0,
            waterGoalMl = 2000,
            plans = listOf(completedMilestoneFreePlan),
            currentStreak = 5,
            period = ProductivityPeriod.YEARLY,
            todayIso = todayIso
        )
        assertEquals(100, yearlyRadar.scoreFor(RadarDimension.PLANNING))
        assertEquals(50, yearlyRadar.scoreFor(RadarDimension.HABITS))
    }

    @Test
    fun `profile isolation protects streaks water gamification and shortcuts across profiles`() = runBlocking {
        repository.ensureDefaultPersonalProfileExists()
        val profile2Id = repository.createProfile("Study", "📚", 0xFF10B981L)
        val today = DateUtils.todayString()
        val yesterday = DateUtils.addDays(today, -1)

        // Profile 1 completes tasks, habits, water, shortcuts
        repository.setActiveProfileId(1L)
        repository.insertTask(
            TaskItem(
                profileId = 1L,
                title = "P1 Streak Task",
                dueDateIso = yesterday,
                completedDates = setOf(yesterday, today)
            )
        )
        val h1Id = repository.insertHabit(
            HabitItem(
                profileId = 1L,
                title = "P1 Morning Habit",
                completedDates = setOf(yesterday)
            )
        )
        repository.toggleHabitCompletion(h1Id, today)
        repository.addWater(1500, today, 2000)

        // Profile 1 verifies real non-zero streaks, water, XP/coins
        assertEquals(2, repository.habitStreaksFlow.first().currentStreak)
        assertEquals(2, repository.taskStreaksFlow.first().currentStreak)
        assertEquals(1500, repository.getWaterLogForDate(today).first().amountMl)
        assertTrue(repository.gamificationProfileFlow.first().currentXp > 0)

        // Switch to Profile 2: zero leakage from Profile 1
        repository.setActiveProfileId(profile2Id)
        assertEquals(0, repository.habitStreaksFlow.first().currentStreak)
        assertEquals(0, repository.taskStreaksFlow.first().currentStreak)
        assertEquals(0, repository.getWaterLogForDate(today).first().amountMl)
        assertEquals(0L, repository.gamificationProfileFlow.first().currentXp)
        assertEquals(0, repository.gamificationProfileFlow.first().currentCoins)

        // Adding water & toggling habit on Profile 2 does not modify Profile 1
        repository.addWater(500, today, 2500)
        assertEquals(500, repository.getWaterLogForDate(today).first().amountMl)

        // Reset honeycomb defaults on Profile 2 must not delete Profile 1's shortcuts
        repository.setActiveProfileId(1L)
        val p1ShortcutsBefore = db.honeycombShortcutDao().getShortcutsForProfileList(1L).size
        assertEquals(1500, repository.getWaterLogForDate(today).first().amountMl)

        repository.setActiveProfileId(profile2Id)
        repository.resetHoneycombShortcutsToDefault()
        assertTrue(db.honeycombShortcutDao().getShortcutsForProfileList(profile2Id).isNotEmpty())

        repository.setActiveProfileId(1L)
        assertEquals(p1ShortcutsBefore, db.honeycombShortcutDao().getShortcutsForProfileList(1L).size)

        // Deleting Profile 2 removes Profile 2's water logs & gamification row cleanly
        assertTrue(repository.deleteProfile(profile2Id))
        assertEquals(0, db.waterLogDao().getWaterLogsForProfileList(profile2Id).size)
        assertEquals(1500, db.waterLogDao().getWaterLogForProfile(1L, today)?.amountMl)
    }

    @Test
    fun `backup restore round trip preserves multi profile water logs and recalculates identical analytics`() = runBlocking {
        repository.ensureDefaultPersonalProfileExists()
        val profile2Id = repository.createProfile("Work", "💼", 0xFF6366F1L)
        val today = "2026-11-10"

        repository.setActiveProfileId(1L)
        repository.insertTask(TaskItem(profileId = 1L, title = "Done Task", dueDateIso = today, isOneTimeCompleted = true))
        repository.insertHabit(HabitItem(profileId = 1L, title = "Run", completedDates = setOf(today), isCompletedToday = true))
        repository.addWater(1000, today, 2000)

        repository.setActiveProfileId(profile2Id)
        repository.addWater(2000, today, 2500)

        val json = DataExportImportManager.exportAllData(db)

        // Pre-backup Radar snapshot for Profile 1
        val preBackupRadarP1 = ProductivityRadarEngine.calculate(
            tasks = listOf(TaskItem(profileId = 1L, title = "Done Task", dueDateIso = today, isOneTimeCompleted = true)),
            habits = listOf(HabitItem(profileId = 1L, title = "Run", completedDates = setOf(today), isCompletedToday = true)),
            waterCurrentMl = 1000,
            waterGoalMl = 2000,
            currentStreak = 1,
            todayIso = today
        )

        // Restore into a fresh database
        val restoredDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val restoreResult = DataExportImportManager.restoreData(restoredDb, json, context)
            assertTrue("Backup restore must succeed", restoreResult is DataExportImportManager.RestoreResult.Success)

            assertEquals(1000, restoredDb.waterLogDao().getWaterLogForProfile(1L, today)?.amountMl)
            assertEquals(2000, restoredDb.waterLogDao().getWaterLogForProfile(profile2Id, today)?.amountMl)

            val restoredTasksP1 = restoredDb.taskDao().getTasksForProfileList(1L).map {
                TaskItem(id = it.id, profileId = it.profileId, title = it.title, dueDateIso = it.dueDateIso, isOneTimeCompleted = it.isOneTimeCompleted)
            }
            val restoredHabitsP1 = restoredDb.habitDao().getHabitsForProfileList(1L).map {
                val dates = com.example.data.repository.JsonMappers.parseStringList(it.completedDatesJson).toSet()
                val streak = GamificationEngine.calculateStreaks(dates, today).currentStreak
                HabitItem(id = it.id, profileId = it.profileId, title = it.title, completedDates = dates, isCompletedToday = today in dates, currentStreak = streak)
            }
            val postRestoreRadarP1 = ProductivityRadarEngine.calculate(
                tasks = restoredTasksP1,
                habits = restoredHabitsP1,
                waterCurrentMl = restoredDb.waterLogDao().getWaterLogForProfile(1L, today)?.amountMl ?: 0,
                waterGoalMl = 2000,
                currentStreak = restoredHabitsP1.maxOfOrNull { it.currentStreak } ?: 0,
                todayIso = today
            )
            assertEquals(preBackupRadarP1.overallScorePercent, postRestoreRadarP1.overallScorePercent)
            assertEquals(preBackupRadarP1.scoreFor(RadarDimension.WELLNESS), postRestoreRadarP1.scoreFor(RadarDimension.WELLNESS))
            assertEquals(preBackupRadarP1.scoreFor(RadarDimension.TASKS), postRestoreRadarP1.scoreFor(RadarDimension.TASKS))
        } finally {
            restoredDb.close()
        }
    }

    @Test
    fun `migration 21 to 22 partitions existing water logs to default profile without data loss`() {
        val dbName = "test_migration_21_22.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(21) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `water_logs` (
                                `dateIso` TEXT NOT NULL,
                                `amountMl` INTEGER NOT NULL,
                                `goalMl` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`dateIso`)
                            )
                        """.trimIndent())
                        db.execSQL("INSERT INTO `water_logs` (`dateIso`, `amountMl`, `goalMl`, `updatedAt`) VALUES ('2026-11-10', 1750, 2500, 123456)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )

        val sqlDb = helper.writableDatabase
        MIGRATION_21_22.migrate(sqlDb)

        // Verify legacy water log survived with profileId = 1
        val c1 = sqlDb.query("SELECT profileId, dateIso, amountMl, goalMl FROM water_logs WHERE dateIso = '2026-11-10'")
        assertTrue(c1.moveToFirst())
        assertEquals(1L, c1.getLong(0))
        assertEquals("2026-11-10", c1.getString(1))
        assertEquals(1750, c1.getInt(2))
        assertEquals(2500, c1.getInt(3))
        c1.close()

        // Verify composite key permits same dateIso for profileId = 2 independently
        sqlDb.execSQL("INSERT INTO `water_logs` (`dateIso`, `amountMl`, `goalMl`, `updatedAt`, `profileId`) VALUES ('2026-11-10', 500, 2000, 234567, 2)")
        val c2 = sqlDb.query("SELECT COUNT(*) FROM water_logs WHERE dateIso = '2026-11-10'")
        assertTrue(c2.moveToFirst())
        assertEquals(2, c2.getInt(0))
        c2.close()

        sqlDb.close()
        context.deleteDatabase(dbName)
    }
}
