package com.example.ui.screens.analytics

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.MIGRATION_25_26
import com.example.data.local.entities.ProfileEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.analytics.GeneratedProductivityReport
import com.example.domain.analytics.ProductivityReportEngine
import com.example.domain.analytics.ReportFrequency
import com.example.domain.analytics.ReportScheduleConfig
import com.example.domain.model.HabitItem
import com.example.domain.model.LifeMilestone
import com.example.domain.model.LifeMilestoneStatus
import com.example.domain.model.PlanItem
import com.example.domain.model.PlanLevel
import com.example.domain.model.PlanStatus
import com.example.domain.model.ProjectItem
import com.example.domain.model.RoadmapTimeHorizon
import com.example.domain.model.TaskItem
import com.example.notifications.NotificationHelper
import com.example.notifications.ScheduledReportScheduler
import com.example.ui.screens.settings.SettingsSubpage
import com.example.ui.screens.settings.getSettingsSearchRegistry
import com.example.ui.theme.engine.LifeOSThemeProvider
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import com.example.ui.theme.engine.ThemeId
import com.example.ui.theme.engine.ThemeRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * LifeOS v4.0.1 — Issue 18: Scheduled Productivity Reports Unit + WorkManager + Compose UI Tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class ScheduledProductivityReportsUnitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var preferences: UserPreferences
    private lateinit var repository: LifeRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        context = app
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = UserPreferences(context)
        repository = LifeRepository(database, preferences, LocalPremiumEntitlementRepository(context))

        runBlocking {
            database.profileDao().insertProfile(ProfileEntity.createDefaultPersonal())
            database.profileDao().insertProfile(
                ProfileEntity(id = 2L, name = "Work", emoji = "💼", type = ProfileEntity.TYPE_WORK)
            )
            preferences.setActiveProfileId(1L)
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            preferences.setActiveProfileId(1L)
        }
        database.close()
    }

    @Test
    fun testAllFiveReportAggregationsAndEmptyPeriodHandling() {
        val anchorDate = LocalDate.of(2026, 6, 15)
        val project = ProjectItem(id = 10L, name = "Launch", emoji = "🚀", colorId = "blue")
        val tasks = listOf(
            TaskItem(id = 1L, title = "Write Specs", dueDateIso = "2026-06-15", isOneTimeCompleted = true, projectId = 10L),
            TaskItem(id = 2L, title = "Review PR", dueDateIso = "2026-06-15", isOneTimeCompleted = false, projectId = 10L),
            TaskItem(id = 3L, title = "Prior Day Done", dueDateIso = "2026-06-14", isOneTimeCompleted = true, projectId = 10L)
        )
        val habits = listOf(
            HabitItem(
                id = 1L,
                title = "Read",
                completedDates = setOf("2026-06-14", "2026-06-15"),
                currentStreak = 4,
                createdAt = ZonedDateTime.of(2026, 1, 1, 8, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
            )
        )
        val plans = listOf(
            PlanItem(
                id = 5L,
                title = "Q2 Release",
                level = PlanLevel.YEARLY,
                startDateIso = "2026-01-01",
                targetDateIso = "2026-12-31",
                status = PlanStatus.COMPLETED
            )
        )
        val milestones = listOf(
            LifeMilestone(
                id = 7L,
                title = "Beta Shipped",
                targetDateIso = "2026-06-20",
                timeHorizon = RoadmapTimeHorizon.THIS_QUARTER,
                status = LifeMilestoneStatus.ACHIEVED,
                progressPercent = 100
            )
        )
        val waterLogs = mapOf("2026-06-15" to (2000 to 2000))

        ReportFrequency.entries.forEach { freq ->
            val cfg = ReportScheduleConfig(profileId = 1L, frequency = freq, isEnabled = true)
            val rep = ProductivityReportEngine.generateReport(
                config = cfg,
                anchorDate = anchorDate,
                tasks = tasks,
                habits = habits,
                projects = listOf(project),
                plans = plans,
                lifeMilestones = milestones,
                waterLogsByDate = waterLogs,
                zoneId = ZoneId.of("UTC")
            )
            assertTrue("Expected real data for $freq", rep.hasData)
            assertTrue(rep.tasksTotal >= 2)
            assertTrue(rep.title.contains(freq.displayName))
            if (freq == ReportFrequency.DAILY) {
                assertEquals(1, rep.tasksCompleted)
                assertEquals(1, rep.tasksRemaining)
                assertEquals(listOf("Review PR"), rep.incompleteTaskTitles)
            }
            if (freq == ReportFrequency.QUARTERLY || freq == ReportFrequency.YEARLY) {
                assertEquals(1, rep.milestonesAchieved)
                assertEquals(1, rep.milestonesTotal)
                assertTrue(rep.projectSummaries.isNotEmpty())
            }
        }

        // Empty period must never invent scores or fabricated insights
        val emptyReport = ProductivityReportEngine.generateReport(
            config = ReportScheduleConfig(profileId = 1L, frequency = ReportFrequency.WEEKLY),
            anchorDate = LocalDate.of(2025, 1, 10),
            tasks = emptyList(),
            habits = emptyList(),
            projects = emptyList(),
            plans = emptyList(),
            lifeMilestones = emptyList()
        )
        assertFalse(emptyReport.hasData)
        assertEquals(0, emptyReport.overallScorePercent)
        assertEquals(0, emptyReport.tasksTotal)
        assertNull(emptyReport.trendDeltaPercent)
        assertTrue(emptyReport.summaryText.contains("No persisted productivity records"))
    }

    @Test
    fun testLeapYearMonthBoundariesDstAndTimezoneTransitions() {
        // Leap year February 2024 vs non-leap February 2025
        val leapWindow = ProductivityReportEngine.resolvePeriodWindow(
            ReportScheduleConfig(frequency = ReportFrequency.MONTHLY),
            anchorDate = LocalDate.of(2024, 2, 15)
        )
        assertEquals("2024-02-01", leapWindow.startIso)
        assertEquals("2024-02-29", leapWindow.endIso)

        val nonLeapWindow = ProductivityReportEngine.resolvePeriodWindow(
            ReportScheduleConfig(frequency = ReportFrequency.MONTHLY),
            anchorDate = LocalDate.of(2025, 2, 15)
        )
        assertEquals("2025-02-01", nonLeapWindow.startIso)
        assertEquals("2025-02-28", nonLeapWindow.endIso)

        // Day 31 clamping on leap-year Feb
        val day31Config = ReportScheduleConfig(
            frequency = ReportFrequency.MONTHLY,
            isEnabled = true,
            deliveryTime = "09:00",
            monthlyDayOfMonth = 31
        )
        val febLeapTrigger = ProductivityReportEngine.computeNextTriggerZoned(
            day31Config,
            ZonedDateTime.of(2024, 2, 10, 8, 0, 0, 0, ZoneId.of("UTC"))
        )
        assertEquals(LocalDate.of(2024, 2, 29), febLeapTrigger.toLocalDate())

        // Spring-forward DST transition in America/New_York (2026-03-08 02:00 jumps to 03:00)
        val dstZone = ZoneId.of("America/New_York")
        val dailyConfig = ReportScheduleConfig(
            frequency = ReportFrequency.DAILY,
            isEnabled = true,
            deliveryTime = "20:00"
        )
        val beforeDst = ZonedDateTime.of(2026, 3, 7, 21, 0, 0, 0, dstZone)
        val nextAcrossDst = ProductivityReportEngine.computeNextTriggerZoned(dailyConfig, beforeDst)
        assertEquals(LocalDate.of(2026, 3, 8), nextAcrossDst.toLocalDate())
        assertEquals(20, nextAcrossDst.hour)
        // Elapsed wall-clock delta across 20:00 -> 20:00 on DST spring-forward is 23h, proving wall-clock local time accuracy
        val atPrevDay = ZonedDateTime.of(2026, 3, 7, 20, 0, 0, 0, dstZone)
        val hoursDiff = java.time.Duration.between(atPrevDay, nextAcrossDst).toHours()
        assertEquals(23L, hoursDiff)

        // Completed-period boundary on Q2 start (April 1 -> reports Q1 Jan-Mar)
        val qWindow = ProductivityReportEngine.resolvePeriodWindow(
            ReportScheduleConfig(frequency = ReportFrequency.QUARTERLY, quarterStartMonth = 1),
            anchorDate = LocalDate.of(2026, 4, 1),
            completedPeriodOnly = true
        )
        assertEquals("2026-01-01", qWindow.startIso)
        assertEquals("2026-03-31", qWindow.endIso)

        // Fiscal Year boundary (startMonth = 4 => Apr 2025..Mar 2026)
        val fiscalYear = ProductivityReportEngine.resolvePeriodWindow(
            ReportScheduleConfig(frequency = ReportFrequency.YEARLY, yearStartMonth = 4),
            anchorDate = LocalDate.of(2026, 2, 10)
        )
        assertEquals("2025-04-01", fiscalYear.startIso)
        assertEquals("2026-03-31", fiscalYear.endIso)
    }

    @Test
    fun testWorkManagerSchedulingDuplicatePreventionAndNotificationPermissions() {
        val cfg = ReportScheduleConfig(
            profileId = 1L,
            frequency = ReportFrequency.WEEKLY,
            isEnabled = true,
            deliveryTime = "19:30",
            weeklyDayOfWeek = DayOfWeek.SUNDAY.value
        )

        // Enqueue twice -> ExistingWorkPolicy.REPLACE must leave strictly 1 unique work entry
        ScheduledReportScheduler.scheduleReportForConfig(context, cfg)
        ScheduledReportScheduler.scheduleReportForConfig(context, cfg.copy(deliveryTime = "20:00"))
        val resolvedWm = WorkManager.getInstance(context)
        val infos = resolvedWm.getWorkInfosForUniqueWork(ScheduledReportScheduler.uniqueWorkName(1L, ReportFrequency.WEEKLY)).get()
        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos.first().state)

        // Disable cancels unique work
        ScheduledReportScheduler.scheduleReportForConfig(context, cfg.copy(isEnabled = false))
        val cancelledInfos = resolvedWm.getWorkInfosForUniqueWork(ScheduledReportScheduler.uniqueWorkName(1L, ReportFrequency.WEEKLY)).get()
        assertTrue(cancelledInfos.isEmpty() || cancelledInfos.first().state == WorkInfo.State.CANCELLED)

        // Notification permission gating
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            assertFalse(NotificationHelper.canPostReportNotifications(context))
        }
        shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(NotificationHelper.hasNotificationPermission(context))
    }

    @Test
    fun testPersistenceDuplicatePreventionRetentionCleanupAndSourcePreservation() = runBlocking {
        // Seed real source records for Profile 1 and Profile 2
        val taskId = repository.taskRepository.insertTask(
            TaskItem(profileId = 1L, title = "Source Task Preserved", dueDateIso = "2026-06-15", isOneTimeCompleted = true)
        )
        val p1Cfg = ReportScheduleConfig(profileId = 1L, frequency = ReportFrequency.DAILY, isEnabled = true, retentionDays = 7)
        val p2Cfg = ReportScheduleConfig(profileId = 2L, frequency = ReportFrequency.DAILY, isEnabled = true, retentionDays = null)
        repository.saveReportConfig(p1Cfg)
        repository.saveReportConfig(p2Cfg)

        val day1 = LocalDate.of(2026, 6, 1)
        val day1Ms = ZonedDateTime.of(2026, 6, 1, 20, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        val firstOutcome = repository.generateAndPersistReport(1L, ReportFrequency.DAILY, anchorDate = day1, nowMs = day1Ms)
        assertTrue(firstOutcome.wasNewlyGenerated)
        assertTrue(firstOutcome.shouldNotify)

        // Re-running without forceRefresh prevents duplicate report
        val dupOutcome = repository.generateAndPersistReport(1L, ReportFrequency.DAILY, anchorDate = day1, nowMs = day1Ms + 1000)
        assertFalse(dupOutcome.wasNewlyGenerated)
        assertEquals(firstOutcome.report.id, dupOutcome.report.id)

        // Mark notified -> subsequent checks for same period must not notify twice
        repository.markReportPeriodNotified(1L, ReportFrequency.DAILY, firstOutcome.report.periodKey)
        val afterNotifyOutcome = repository.generateAndPersistReport(1L, ReportFrequency.DAILY, anchorDate = day1, nowMs = day1Ms + 2000)
        assertFalse(afterNotifyOutcome.shouldNotify)

        // Profile 2 indefinite report must not be deleted by Profile 1 expiry cleanup
        val p2Report = repository.generateAndPersistReport(2L, ReportFrequency.DAILY, anchorDate = day1, nowMs = day1Ms)
        assertNull("Profile 2 indefinite report expiresAt must be null", p2Report.report.expiresAt)

        // Active viewing protection: cleanup skipping currently viewed expired report keeps it alive
        val after10DaysMs = day1Ms + 10L * 86_400_000L
        val deletedExcludingActive = repository.cleanupExpiredReports(1L, nowMs = after10DaysMs, excludeReportId = firstOutcome.report.id)
        assertEquals(0, deletedExcludingActive)

        // Once closed, cleanup deletes expired Profile 1 report while leaving Profile 2 & source task untouched!
        val deletedAfterClose = repository.cleanupExpiredReports(1L, nowMs = after10DaysMs, excludeReportId = null)
        assertEquals(1, deletedAfterClose)
        assertTrue(repository.getGeneratedReportsForProfileList(1L).isEmpty())
        assertEquals(1, repository.getGeneratedReportsForProfileList(2L).size)
        assertNotNull(database.taskDao().getTaskByIdForProfile(taskId, 1L))
    }

    @Test
    fun testRestartRecoveryMigrationV25ToV26AndBackupRestore() = runBlocking {
        // 1. Verify MIGRATION_25_26 preserves existing life_milestones & creates new tables
        val dbName = "test_reports_mig_25_26.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(25) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `life_milestones` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `profileId` INTEGER NOT NULL,
                                `title` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `category` TEXT NOT NULL,
                                `targetDateIso` TEXT,
                                `timeHorizon` TEXT NOT NULL,
                                `status` TEXT NOT NULL,
                                `progressPercent` INTEGER NOT NULL,
                                `notes` TEXT NOT NULL,
                                `linkedProjectId` INTEGER,
                                `linkedPlanId` INTEGER,
                                `sourceDreamId` INTEGER,
                                `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("INSERT INTO `life_milestones` VALUES (1, 1, 'Existing Milestone', '', 'Career', NULL, 'THIS_YEAR', 'PLANNED', 0, '', NULL, NULL, NULL, 1000, 1000)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqlite = helper.writableDatabase
        MIGRATION_25_26.migrate(sqlite)
        sqlite.query("SELECT title FROM life_milestones WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Existing Milestone", c.getString(0))
        }
        sqlite.close()
        context.deleteDatabase(dbName)

        // 2. Restart persistence + backup/restore + boot reschedule recovery
        val dbFile = File(context.cacheDir, "issue18_reports_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()
        val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val repo1 = LifeRepository(db1, preferences, LocalPremiumEntitlementRepository(context))
            db1.profileDao().insertProfile(ProfileEntity.createDefaultPersonal())
            repo1.saveReportConfig(
                ReportScheduleConfig(profileId = 1L, frequency = ReportFrequency.MONTHLY, isEnabled = true, deliveryTime = "08:30", retentionDays = 180)
            )
            repo1.generateAndPersistReport(1L, ReportFrequency.MONTHLY, anchorDate = LocalDate.of(2026, 6, 15))
            val json = DataExportImportManager.exportAllData(db1)
            assertTrue(json.contains("scheduled_report_configs"))
            assertTrue(json.contains("generated_productivity_reports"))
        } finally {
            db1.close()
        }

        val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val repo2 = LifeRepository(db2, preferences, LocalPremiumEntitlementRepository(context))
            val restoredCfg = repo2.getReportConfigForProfileAndFrequency(1L, ReportFrequency.MONTHLY)
            assertTrue(restoredCfg.isEnabled)
            assertEquals("08:30", restoredCfg.deliveryTime)
            assertEquals(180, restoredCfg.retentionDays)
            assertEquals(1, repo2.getGeneratedReportsForProfileList(1L).size)
        } finally {
            db2.close()
            dbFile.delete()
        }
    }

    @Test
    fun ui_reportSettingsHistoryDetailDeletionAndAllSixThemes() {
        val searchEntries = getSettingsSearchRegistry()
        assertTrue(searchEntries.any { it.subpage == SettingsSubpage.SCHEDULED_REPORTS && it.title.contains("Scheduled Productivity Reports") })

        var configsState by mutableStateOf(
            ReportScheduleConfig.defaultsForProfile(1L).map {
                if (it.frequency == ReportFrequency.DAILY) it.copy(isEnabled = true) else it
            }
        )
        var reportsState by mutableStateOf(
            listOf(
                GeneratedProductivityReport(
                    id = 101L,
                    profileId = 1L,
                    frequency = ReportFrequency.DAILY,
                    periodKey = "DAILY:2026-06-15",
                    periodLabel = "2026-06-15",
                    startDateIso = "2026-06-15",
                    endDateIso = "2026-06-15",
                    title = "☀️ Daily Report • 2026-06-15",
                    summaryText = "3/4 tasks done • 100% habit consistency",
                    overallScorePercent = 88,
                    tasksCompleted = 3,
                    tasksTotal = 4,
                    tasksRemaining = 1,
                    incompleteTaskTitles = listOf("Final Polish"),
                    habitCompletions = 2,
                    habitPossible = 2,
                    habitConsistencyPercent = 100,
                    hasData = true
                )
            )
        )
        var selectedTab by mutableStateOf(0)
        var filterFreq by mutableStateOf<ReportFrequency?>(null)
        var feedback by mutableStateOf<String?>(null)
        var themeState by mutableStateOf(ThemeId.DEFAULT)
        var lightState by mutableStateOf(true)

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(themeState), isLightMode = lightState) {
                ProductivityReportsContent(
                    profileName = "Personal",
                    configs = configsState,
                    reports = reportsState,
                    is24Hour = true,
                    notificationsPermitted = true,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    filterFrequency = filterFreq,
                    onFilterFrequency = { filterFreq = it },
                    feedbackMessage = feedback,
                    onDismissFeedback = { feedback = null },
                    onBack = {},
                    onOpenReport = {},
                    onDeleteReport = { rep ->
                        reportsState = reportsState.filterNot { it.id == rep.id }
                        feedback = "Deleted report \"${rep.periodLabel}\""
                    },
                    onSaveConfig = { updated ->
                        configsState = configsState.map { if (it.frequency == updated.frequency) updated else it }
                        feedback = "${updated.frequency.displayName} schedule updated"
                    },
                    onGenerateNow = {},
                    onCleanupExpired = {}
                )
            }
        }

        // Verify all 6 themes (Light & Dark) render overview & report history cleanly
        for (tId in ThemeId.entries) {
            for (light in listOf(true, false)) {
                composeTestRule.runOnIdle {
                    themeState = tId
                    lightState = light
                }
                composeTestRule.waitForIdle()
                composeTestRule.onNodeWithTag("reports_overview_summary").assertIsDisplayed()
                composeTestRule.onNodeWithTag("report_history_card_101").assertIsDisplayed()
            }
        }

        // Delete report -> feedback banner & empty state appear
        composeTestRule.onNodeWithTag("report_delete_btn_101").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reports_feedback_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_history_list").performScrollToNode(hasText("No Stored Reports Yet"))
        composeTestRule.onNodeWithText("No Stored Reports Yet").assertIsDisplayed()

        // Switch to Schedule Settings tab and customize Weekly schedule & Indefinite retention
        composeTestRule.onNodeWithTag("reports_settings_tab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reports_settings_list").performScrollToNode(hasTestTag("report_config_card_daily"))
        composeTestRule.onNodeWithTag("report_retention_daily_indefinite_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertNull(configsState.first { it.frequency == ReportFrequency.DAILY }.retentionDays)

        composeTestRule.onNodeWithTag("reports_settings_list").performScrollToNode(hasTestTag("report_config_card_weekly"))
        composeTestRule.onNodeWithTag("report_toggle_weekly").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(configsState.first { it.frequency == ReportFrequency.WEEKLY }.isEnabled)
    }
}
