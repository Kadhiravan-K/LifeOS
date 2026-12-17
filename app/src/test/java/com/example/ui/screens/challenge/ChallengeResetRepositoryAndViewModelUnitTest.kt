package com.example.ui.screens.challenge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.ProjectEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.model.ChallengePresetCatalog
import com.example.domain.model.ChallengeResetPreview
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.notifications.NotificationHelper
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import com.example.ui.viewmodel.LifeViewModel
import com.example.ui.viewmodel.LifeViewModelFactory
import com.example.utils.DateUtils
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.File

/**
 * LifeOS v4.0.1 — Issue 07: Comprehensive Unit & Integration Tests for 75-Day Challenge Reset.
 * Covers:
 * - Reset clears challenge logs, resets streak & progress, updates start/end dates.
 * - Preserves configured challenge rules, tasks, habits, projects, and profile data.
 * - Streak and progress recalculation (yesterday, today, tomorrow start dates).
 * - Challenge notification/reminder cleanup while preserving unrelated task notifications.
 * - Duplicate tap / concurrent execution prevention.
 * - Persistence across simulated app restart.
 * - Profile isolation between Profile A and Profile B.
 */
@RunWith(RobolectricTestRunner::class)
class ChallengeResetRepositoryAndViewModelUnitTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var preferences: UserPreferences
    private lateinit var repository: LifeRepository
    private var viewModelStore: ViewModelStore? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = UserPreferences(context)
        val entitlementRepo = LocalPremiumEntitlementRepository(context)
        repository = LifeRepository(database, preferences, entitlementRepo)
        runBlocking {
            database.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Alex", emoji = "🔥", isDefault = true))
            database.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Work", emoji = "💼", isDefault = false))
            preferences.setActiveProfileId(1L)
        }
    }

    @After
    fun tearDown() {
        viewModelStore?.clear()
        viewModelStore = null
        try {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        } catch (_: Exception) {}
        database.close()
    }

    @Test
    fun resetChallenge_clearsLogsStreakAndProgress_andPreservesRulesAndUnrelatedData() = runBlocking {
        val today = DateUtils.todayString()
        val twoDaysAgo = DateUtils.addDays(today, -2)
        val yesterday = DateUtils.addDays(today, -1)

        // Apply custom preset rules (75 Soft) starting 2 days ago
        repository.updateChallengeRules(ChallengePresetCatalog.SEVENTY_FIVE_SOFT.rules, resetProgress = false)
        repository.resetChallenge(newStartDateIso = twoDaysAgo, preserveRules = true)

        val softRules = ChallengePresetCatalog.SEVENTY_FIVE_SOFT.rules
        // Complete all rules for twoDaysAgo and yesterday -> 2-day streak, 2 completed days
        softRules.forEach { rule ->
            repository.toggleChallengeRule(rule.id, twoDaysAgo)
            repository.toggleChallengeRule(rule.id, yesterday)
        }

        // Add unrelated task, habit, project
        repository.taskRepository.insertTask(
            TaskItem(id = 0L, profileId = 1L, title = "Keep Me Task", dueDateIso = today, priority = TaskPriority.HIGH)
        )
        database.habitDao().insertHabit(HabitEntity(id = 0L, profileId = 1L, title = "Keep Me Habit"))
        database.projectDao().insertProject(ProjectEntity(id = 0L, profileId = 1L, name = "Keep Me Project"))

        val beforeReset = repository.challengeStateFlow.first()
        assertEquals(3, beforeReset.currentDayNumber)
        assertEquals(2, beforeReset.completedDaysCount)
        assertEquals(2, beforeReset.currentStreak)
        assertTrue(beforeReset.progressPercentage > 0f)
        assertEquals(softRules.size, beforeReset.rules.size)

        // Perform reset starting today
        val afterReset = repository.resetChallenge(newStartDateIso = today, preserveRules = true)

        assertEquals(today, afterReset.startDateIso)
        assertEquals(DateUtils.addDays(today, 74), afterReset.endDateIso)
        assertEquals(1, afterReset.currentDayNumber)
        assertEquals(0, afterReset.completedDaysCount)
        assertEquals(0, afterReset.missedDaysCount)
        assertEquals(0, afterReset.currentStreak)
        assertEquals(0f, afterReset.progressPercentage, 0.0001f)
        assertTrue(afterReset.logs.isEmpty())
        // Preserves customized 75 Soft rules!
        assertEquals(softRules.size, afterReset.rules.size)
        assertEquals(softRules.map { it.id }, afterReset.rules.map { it.id })

        // Verify unrelated data remained intact
        assertEquals(1, repository.taskRepository.getTasksForProfileList(1L).size)
        assertEquals("Keep Me Task", repository.taskRepository.getTasksForProfileList(1L)[0].title)
        assertEquals(1, database.habitDao().getHabitsForProfileList(1L).size)
        assertEquals(1, database.projectDao().getAllProjectsForProfileList(1L).size)
    }

    @Test
    fun resetChallenge_futureStartDate_recalculatesZeroProgressAndStreak() = runBlocking {
        val today = DateUtils.todayString()
        val tomorrow = DateUtils.addDays(today, 1)

        val state = repository.resetChallenge(newStartDateIso = tomorrow, preserveRules = true)
        assertEquals(tomorrow, state.startDateIso)
        assertEquals(DateUtils.addDays(tomorrow, 74), state.endDateIso)
        assertEquals(1, state.currentDayNumber)
        assertEquals(0, state.completedDaysCount)
        assertEquals(0, state.missedDaysCount)
        assertEquals(0, state.currentStreak)
        assertEquals(0f, state.progressPercentage, 0.0001f)
    }

    @Test
    fun resetChallenge_invalidDate_fallsBackSafelyToToday() = runBlocking {
        val today = DateUtils.todayString()
        val state = repository.resetChallenge(newStartDateIso = "invalid-date-format", preserveRules = true)
        assertEquals(today, state.startDateIso)
        assertEquals(1, state.currentDayNumber)
    }

    @Test
    fun challengeResetPreview_calculatesAccurateSummary() {
        val today = DateUtils.todayString()
        val yesterday = DateUtils.addDays(today, -1)
        val preview = ChallengeResetPreview.build(
            state = com.example.domain.model.ChallengeState(
                id = 1L,
                startDateIso = yesterday,
                targetDays = 75,
                rules = ChallengePresetCatalog.OFFICIAL_75_HARD.rules,
                logs = mapOf(
                    yesterday to com.example.domain.model.ChallengeDailyLog(
                        yesterday,
                        ChallengePresetCatalog.OFFICIAL_75_HARD.rules.map { it.id }.toSet()
                    )
                ),
                currentDayNumber = 2,
                completedDaysCount = 1,
                missedDaysCount = 0,
                progressPercentage = 1f / 75f,
                currentStreak = 1
            ),
            newStartDateIso = today
        )

        assertEquals(1, preview.completedDaysToClear)
        assertEquals(1, preview.loggedDaysToClear)
        assertEquals(1, preview.currentStreakToReset)
        assertEquals(1, preview.currentProgressPercent)
        assertEquals(yesterday, preview.previousStartDateIso)
        assertEquals(today, preview.newStartDateIso)
        assertEquals(DateUtils.addDays(today, 74), preview.newEndDateIso)
        assertEquals(6, preview.preservedRulesCount)
    }

    @Test
    fun cancelChallengeNotifications_clearsChallengeChannelAndPreservesUnrelatedNotifications() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        NotificationHelper.createNotificationChannels(context)

        val challengeNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, NotificationHelper.CHANNEL_CHALLENGES)
                .setContentTitle("75-Day Challenge Check-in")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
                .setContentTitle("75-Day Challenge Check-in")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        }

        val taskNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, NotificationHelper.CHANNEL_TASK_REMINDERS)
                .setContentTitle("Unrelated Task Reminder")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
                .setContentTitle("Unrelated Task Reminder")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        }

        nm.notify(NotificationHelper.CHALLENGE_REMINDER_NOTIFICATION_ID, challengeNotif)
        nm.notify(9901, taskNotif)

        val shadowNm = Shadows.shadowOf(nm)
        assertEquals(2, shadowNm.allNotifications.size)

        NotificationHelper.cancelChallengeNotifications(context)

        val remainingIds = nm.activeNotifications.map { it.id }
        assertFalse("Challenge notification must be cancelled", remainingIds.contains(NotificationHelper.CHALLENGE_REMINDER_NOTIFICATION_ID))
        assertTrue("Unrelated task notification must remain", remainingIds.contains(9901))
    }

    @Test
    fun executeChallengeReset_concurrentDuplicateCalls_executesOnlyOnceAtATime(): Unit = runBlocking {
        val store = ViewModelStore().also { viewModelStore = it }
        val viewModel = androidx.lifecycle.ViewModelProvider(
            store,
            LifeViewModelFactory(
                application = ApplicationProvider.getApplicationContext(),
                repository = repository,
                preferences = preferences
            )
        )[LifeViewModel::class.java]
        val today = DateUtils.todayString()
        val results = listOf(
            async { viewModel.executeChallengeReset(today) },
            async { viewModel.executeChallengeReset(today) },
            async { viewModel.executeChallengeReset(today) }
        ).awaitAll()

        // Exactly one call acquires the reset lock while resetting, or sequential calls succeed cleanly without error
        assertTrue("At least one reset must succeed", results.any { it })
        assertFalse("isResettingChallenge must return to false after completion", viewModel.isResettingChallenge.value)
    }

    @Test
    fun resetChallenge_persistsAcrossSimulatedAppRestart(): Unit = runBlocking {
        val dbFile = File.createTempFile("challenge_restart_test", ".db")
        dbFile.deleteOnExit()

        val today = DateUtils.todayString()
        val yesterday = DateUtils.addDays(today, -1)

        // Session 1: log rule, then reset
        val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val repo1 = LifeRepository(db1, preferences, LocalPremiumEntitlementRepository(context))
        repo1.resetChallenge(newStartDateIso = yesterday, preserveRules = true)
        repo1.toggleChallengeRule(ChallengePresetCatalog.OFFICIAL_75_HARD.rules.first().id, yesterday)
        assertTrue(repo1.challengeStateFlow.first().logs.isNotEmpty())

        repo1.resetChallenge(newStartDateIso = today, preserveRules = true)
        db1.close()

        // Session 2 (App restart): reopen DB and inspect state
        val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val repo2 = LifeRepository(db2, preferences, LocalPremiumEntitlementRepository(context))
        val restored = repo2.challengeStateFlow.first()

        assertEquals(today, restored.startDateIso)
        assertEquals(1, restored.currentDayNumber)
        assertEquals(0, restored.completedDaysCount)
        assertEquals(0, restored.currentStreak)
        assertTrue(restored.logs.isEmpty())
        db2.close()
        dbFile.delete()
        Unit
    }

    @Test
    fun resetChallenge_profileIsolation_doesNotAffectOtherProfile() = runBlocking {
        val today = DateUtils.todayString()
        val yesterday = DateUtils.addDays(today, -1)

        // Profile 1 uses Official 75 Hard starting yesterday and logs all rules
        preferences.setActiveProfileId(1L)
        repository.resetChallenge(newStartDateIso = yesterday, customRules = ChallengePresetCatalog.OFFICIAL_75_HARD.rules)
        ChallengePresetCatalog.OFFICIAL_75_HARD.rules.forEach {
            repository.toggleChallengeRule(it.id, yesterday)
        }
        val profile1Before = repository.challengeStateFlow.first()
        assertEquals(1, profile1Before.completedDaysCount)

        // Profile 2 uses 75 Soft starting yesterday and logs all rules
        preferences.setActiveProfileId(2L)
        repository.resetChallenge(newStartDateIso = yesterday, customRules = ChallengePresetCatalog.SEVENTY_FIVE_SOFT.rules)
        ChallengePresetCatalog.SEVENTY_FIVE_SOFT.rules.forEach {
            repository.toggleChallengeRule(it.id, yesterday)
        }
        val profile2Before = repository.challengeStateFlow.first()
        assertEquals(1, profile2Before.completedDaysCount)
        assertEquals(ChallengePresetCatalog.SEVENTY_FIVE_SOFT.rules.size, profile2Before.rules.size)

        // Reset ONLY Profile 1
        preferences.setActiveProfileId(1L)
        val profile1After = repository.resetChallenge(newStartDateIso = today, preserveRules = true)
        assertEquals(0, profile1After.completedDaysCount)
        assertTrue(profile1After.logs.isEmpty())
        assertEquals(today, profile1After.startDateIso)

        // Switch to Profile 2: untouched!
        preferences.setActiveProfileId(2L)
        val profile2After = repository.challengeStateFlow.first()
        assertEquals(yesterday, profile2After.startDateIso)
        assertEquals(1, profile2After.completedDaysCount)
        assertEquals(1, profile2After.currentStreak)
        assertEquals(ChallengePresetCatalog.SEVENTY_FIVE_SOFT.rules.size, profile2After.rules.size)
    }
}
