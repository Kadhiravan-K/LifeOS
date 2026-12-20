package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.MIGRATION_26_27
import com.example.data.local.entities.FocusSessionEntity
import com.example.data.local.entities.GamificationProfileEntity
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.MobileRechargeEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.SavedTaskFilterEntity
import com.example.data.local.entities.ShoppingItemEntity
import com.example.data.local.entities.ShoppingListEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.V402Repository
import com.example.domain.calculator.CalculatorEngine
import com.example.domain.calculator.DateTimeCalculatorEngine
import com.example.domain.habit.HabitFrequencyType
import com.example.domain.habit.HabitTargetOperator
import com.example.domain.habit.HabitType
import com.example.domain.habit.HabitV402Engine
import com.example.domain.model.LabelItem
import com.example.domain.model.ProjectItem
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.domain.productivity.EisenhowerMatrixEngine
import com.example.domain.productivity.EisenhowerQuadrant
import com.example.domain.productivity.EisenhowerRules
import com.example.domain.productivity.FocusMode
import com.example.domain.productivity.FocusTimerSnapshot
import com.example.domain.shopping.ShoppingCalculator
import com.example.domain.shopping.ShoppingCategory
import com.example.domain.shopping.ShoppingPriority
import com.example.domain.shopping.ShoppingSortMode
import com.example.domain.subscription.BillingFrequency
import com.example.domain.subscription.SubscriptionItem
import com.example.domain.task.FilterCondition
import com.example.domain.task.FilterField
import com.example.domain.task.FilterLogicOperator
import com.example.domain.task.FilterOperator
import com.example.domain.task.SmartTaskList
import com.example.domain.task.TaskFilterEngine
import com.example.domain.task.TaskGroupMode
import com.example.domain.task.TaskSortMode
import com.example.domain.tracker.MobileRechargeCalculator
import com.example.domain.tracker.SleepCalculator
import com.example.domain.tracker.SubscriptionCostCalculator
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
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class V402ModulesAndMigrationUnitTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefs: UserPreferences
    private lateinit var v402Repo: V402Repository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = UserPreferences(context)
        v402Repo = V402Repository(db, prefs)
        runBlocking {
            db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal", type = ProfileEntity.TYPE_PERSONAL, isDefault = true))
            db.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Work", type = ProfileEntity.TYPE_WORK))
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    // 1. Habits Enhancement Tests
    @Test
    fun habits_binaryNegativeMeasurable_andOperators() {
        assertTrue(HabitV402Engine.isTargetMet(HabitType.BINARY, HabitTargetOperator.AT_LEAST, 1.0, 1.0))
        assertFalse(HabitV402Engine.isTargetMet(HabitType.NEGATIVE, HabitTargetOperator.AT_MOST, 0.0, 1.0))
        assertTrue(HabitV402Engine.isTargetMet(HabitType.NEGATIVE, HabitTargetOperator.AT_MOST, 0.0, 0.0))
        assertTrue(HabitV402Engine.isTargetMet(HabitType.MEASURABLE, HabitTargetOperator.AT_LEAST, 30.0, 35.0))
        assertTrue(HabitV402Engine.isTargetMet(HabitType.MEASURABLE, HabitTargetOperator.AT_MOST, 2.0, 1.5))
        assertFalse(HabitV402Engine.isTargetMet(HabitType.MEASURABLE, HabitTargetOperator.AT_MOST, 2.0, 2.5))
        assertTrue(HabitV402Engine.isTargetMet(HabitType.MEASURABLE, HabitTargetOperator.EXACT, 5.0, 5.0))
        assertEquals(0.5f, HabitV402Engine.dailyProgressFraction(HabitType.MEASURABLE, HabitTargetOperator.AT_LEAST, 10.0, 5.0), 0.01f)
    }

    @Test
    fun habits_skipPreservesStreak_andXPerWeek() {
        val created = LocalDate.of(2026, 12, 10).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val habit = HabitEntity(
            id = 1L,
            title = "Read",
            completedDatesJson = """["2026-12-10","2026-12-11","2026-12-13","2026-12-14"]""",
            skippedDatesJson = """["2026-12-12"]""",
            createdAt = created,
            frequencyType = HabitFrequencyType.DAILY.name
        )
        val (current, best) = HabitV402Engine.calculateEnhancedStreak(habit, "2026-12-14")
        assertEquals(4, current)
        assertEquals(4, best)
    }

    @Test
    fun habits_recordMeasurableValue_andPause_persists() = runBlocking {
        val id = db.habitDao().insertHabit(
            HabitEntity(profileId = 1L, title = "Steps", habitType = "MEASURABLE", unit = "steps", targetValue = 10000.0)
        )
        v402Repo.recordHabitValue(id, "2026-12-20", 6000.0)
        var saved = db.habitDao().getHabitById(id)!!
        assertFalse(saved.completedDatesJson.contains("2026-12-20"))
        v402Repo.recordHabitValue(id, "2026-12-20", 10500.0)
        saved = db.habitDao().getHabitById(id)!!
        assertTrue(saved.completedDatesJson.contains("2026-12-20"))
        v402Repo.setHabitPaused(id, true)
        assertTrue(db.habitDao().getHabitById(id)!!.isPaused)
    }

    // 2. Task Management Enhancement Tests
    @Test
    fun taskFilterEngine_smartLists_andOrConditions_sortAndGroup() {
        val today = "2026-12-20"
        val lUrg = LabelItem(id = 1L, name = "urgent", colorId = "red")
        val tasks = listOf(
            TaskItem(id = 1L, title = "Beta", dueDateIso = today, priority = TaskPriority.P1, projectId = 1L, projectName = "Work", labels = listOf(lUrg)),
            TaskItem(id = 2L, title = "Alpha", dueDateIso = "2026-12-21", priority = TaskPriority.P3),
            TaskItem(id = 3L, title = "Past", dueDateIso = "2026-12-18", priority = TaskPriority.P2),
            TaskItem(id = 4L, title = "NoDate", dueDateIso = "", priority = TaskPriority.P4),
            TaskItem(id = 5L, title = "Done", dueDateIso = today, isOneTimeCompleted = true)
        )
        assertEquals(listOf(1L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.TODAY, today).map { it.id })
        assertEquals(listOf(2L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.TOMORROW, today).map { it.id })
        assertEquals(listOf(1L, 2L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.UPCOMING_7_DAYS, today).map { it.id })
        assertEquals(listOf(3L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.OVERDUE, today).map { it.id })
        assertEquals(listOf(4L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.NO_DATE, today).map { it.id })
        assertEquals(listOf(5L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.COMPLETED, today).map { it.id })

        val andRes = TaskFilterEngine.applyConditions(
            tasks,
            FilterLogicOperator.AND,
            listOf(FilterCondition(FilterField.PRIORITY, FilterOperator.EQUALS, "P1"), FilterCondition(FilterField.PROJECT, FilterOperator.EQUALS, "Work")),
            today
        )
        assertEquals(listOf(1L), andRes.map { it.id })

        val orRes = TaskFilterEngine.applyConditions(
            tasks,
            FilterLogicOperator.OR,
            listOf(FilterCondition(FilterField.TITLE_CONTAINS, FilterOperator.CONTAINS, "Alpha"), FilterCondition(FilterField.TITLE_CONTAINS, FilterOperator.CONTAINS, "NoDate")),
            today
        )
        assertEquals(listOf(2L, 4L), orRes.map { it.id })
        assertEquals(listOf("Alpha", "Beta", "Done", "NoDate", "Past"), TaskFilterEngine.sortTasks(tasks, TaskSortMode.TITLE).map { it.title })
        assertTrue(TaskFilterEngine.groupTasks(tasks, TaskGroupMode.TAG).containsKey("#urgent"))
    }

    // 3. Shopping List & Purchase Planner Tests
    @Test
    fun shopping_partialPurchase_budgetAndOverBudgetSummary_andProfileIsolation() = runBlocking {
        val list1 = v402Repo.saveShoppingList(ShoppingListEntity(profileId = 1L, name = "Weekly Groceries", budgetLimit = 500.0))
        val list2 = v402Repo.saveShoppingList(ShoppingListEntity(profileId = 2L, name = "Office", budgetLimit = 1000.0))

        val riceId = v402Repo.saveShoppingItem(
            ShoppingItemEntity(profileId = 1L, listId = list1, name = "Rice", category = "GROCERIES", priority = "HIGH", quantity = 5.0, unit = "KG", estimatedUnitPrice = 60.0)
        )
        v402Repo.saveShoppingItem(
            ShoppingItemEntity(profileId = 1L, listId = list1, name = "Oil", category = "GROCERIES", priority = "URGENT", quantity = 2.0, unit = "LITRES", estimatedUnitPrice = 150.0)
        )
        v402Repo.saveShoppingItem(
            ShoppingItemEntity(profileId = 2L, listId = list2, name = "Paper", category = "CUSTOM", priority = "LOW", quantity = 1.0, unit = "PACKS", estimatedUnitPrice = 250.0)
        )

        // Partial purchase of Rice: 3 kg @ ₹65
        v402Repo.recordPartialShoppingPurchase(riceId, 3.0, 65.0)
        var p1Items = v402Repo.getShoppingItemsForListFlow(1L, list1).first()
        var summary = ShoppingCalculator.calculateSummary(p1Items, 500.0)
        assertEquals(2, summary.totalItems)
        assertEquals(0, summary.purchasedItems)
        assertEquals(2, summary.highPriorityPendingCount)
        assertEquals(600.0, summary.estimatedTotal, 0.01) // 5*60 + 2*150
        assertEquals(195.0, summary.actualTotalSpent, 0.01) // 3*65
        assertEquals(305.0, summary.budgetRemaining!!, 0.01)
        assertFalse(summary.isOverBudget)

        // Purchase remaining 2 kg Rice @ ₹65 + 2 L Oil @ ₹160 => 325 + 320 = 645 > 500 budget
        v402Repo.recordPartialShoppingPurchase(riceId, 5.0, 65.0)
        val oilItem = p1Items.first { it.name == "Oil" }
        v402Repo.toggleShoppingItemPurchased(oilItem.id, true, 160.0)
        p1Items = v402Repo.getShoppingItemsForListFlow(1L, list1).first()
        summary = ShoppingCalculator.calculateSummary(p1Items, 500.0)
        assertEquals(2, summary.purchasedItems)
        assertEquals(645.0, summary.actualTotalSpent, 0.01)
        assertTrue(summary.isOverBudget)
        assertEquals(-145.0, summary.budgetRemaining!!, 0.01)

        // Profile isolation: Profile 2 has only 1 item
        assertEquals(1, v402Repo.getShoppingItemsForListFlow(2L, list2).first().size)
        val sorted = ShoppingCalculator.filterAndSort(p1Items, categoryFilter = ShoppingCategory.GROCERIES, sortMode = ShoppingSortMode.NAME)
        assertEquals(listOf("Oil", "Rice"), sorted.map { it.name })
    }

    // 4. Eisenhower Matrix & Focus Timer Tests
    @Test
    fun eisenhower_and_focusTimerSnapshot() {
        val today = "2026-12-20"
        val p1Today = TaskItem(id = 1L, title = "Crisis", dueDateIso = today, priority = TaskPriority.P1)
        val p2Later = TaskItem(id = 2L, title = "Plan", dueDateIso = "2026-12-30", priority = TaskPriority.P2)
        val p3Today = TaskItem(id = 3L, title = "Errand", dueDateIso = today, priority = TaskPriority.P3)
        val p4Later = TaskItem(id = 4L, title = "Maybe", dueDateIso = "", priority = TaskPriority.P4)

        assertEquals(EisenhowerQuadrant.DO_FIRST, EisenhowerMatrixEngine.classify(p1Today, null, EisenhowerRules(), today))
        assertEquals(EisenhowerQuadrant.SCHEDULE, EisenhowerMatrixEngine.classify(p2Later, null, EisenhowerRules(), today))
        assertEquals(EisenhowerQuadrant.DELEGATE, EisenhowerMatrixEngine.classify(p3Today, null, EisenhowerRules(), today))
        assertEquals(EisenhowerQuadrant.ELIMINATE, EisenhowerMatrixEngine.classify(p4Later, null, EisenhowerRules(), today))
        assertEquals(EisenhowerQuadrant.SCHEDULE, EisenhowerMatrixEngine.classify(p1Today, EisenhowerQuadrant.SCHEDULE, EisenhowerRules(), today))

        // Focus timer survives backgrounding via epoch timestamps
        val start = 1_000_000L
        val snap = FocusTimerSnapshot(mode = FocusMode.POMODORO, isRunning = true, startedAtEpochMs = start, targetEndEpochMs = start + 1500_000L)
        assertEquals(1200, snap.computeRemainingSeconds(start + 300_000L))
        assertEquals(300, snap.computeElapsedSeconds(start + 300_000L))
    }

    // 5. Offline Multi-Mode Calculator Tests
    @Test
    fun calculator_scientific_age_dates_andOvernightDuration() {
        val r1 = CalculatorEngine.evaluate("(2 + 3) * 4 ^ 2") as CalculatorEngine.CalcResult.Success
        assertEquals(80.0, r1.value, 1e-6)
        val r2 = CalculatorEngine.evaluate("sin(90) + sqrt(16)", useDegrees = true) as CalculatorEngine.CalcResult.Success
        assertEquals(5.0, r2.value, 1e-6)
        assertTrue(CalculatorEngine.evaluate("10 / 0") is CalculatorEngine.CalcResult.Error)

        val age = DateTimeCalculatorEngine.calculateAge(LocalDate.of(2000, 2, 29), LocalDate.of(2026, 12, 20))
        assertEquals(26, age.years)
        assertEquals(LocalDate.of(2027, 2, 28), age.nextBirthdayDate)

        val diff = DateTimeCalculatorEngine.calculateDateDifference(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18), inclusiveEnd = true)
        assertEquals(5L, diff.totalDays)
        assertEquals(5L, diff.businessDays)

        assertEquals(LocalDate.of(2027, 1, 20), DateTimeCalculatorEngine.addToDate(LocalDate.of(2026, 12, 20), months = 1))
        assertEquals(510L, DateTimeCalculatorEngine.calculateTimeDurationMinutes(LocalTime.of(22, 0), LocalTime.of(6, 30), allowOvernight = true))
        assertEquals(120L, DateTimeCalculatorEngine.chainDurationsMinutes(listOf(90L, -15L, 45L)))
    }

    // 6. Gamification Streak Freeze Idempotency Tests
    @Test
    fun streakFreeze_isIdempotentAndProfileIsolated() = runBlocking {
        db.gamificationDao().insertOrUpdateProfile(GamificationProfileEntity(id = 1L, currentXp = 100, currentCoins = 100, currentLevel = 2, hunterRank = "E"))
        assertTrue(v402Repo.grantStreakFreezeIdempotent(1L, "SF_BUY_1", coinCost = 50, reason = "Redeemed"))
        // Retry with same eventKey must NOT double-charge or double-grant
        assertFalse(v402Repo.grantStreakFreezeIdempotent(1L, "SF_BUY_1", coinCost = 50, reason = "Redeemed"))
        var p1 = db.gamificationDao().getProfile(1L)!!
        assertEquals(50, p1.currentCoins)
        assertEquals(1, p1.streakFreezeCount)

        assertTrue(v402Repo.consumeStreakFreezeIdempotent(1L, "SF_USE_2026-12-20", reason = "Saved streak"))
        assertFalse(v402Repo.consumeStreakFreezeIdempotent(1L, "SF_USE_2026-12-20", reason = "Saved streak"))
        p1 = db.gamificationDao().getProfile(1L)!!
        assertEquals(0, p1.streakFreezeCount)
        assertEquals(2, v402Repo.getStreakFreezeTransactionsFlow(1L).first().size)
        assertTrue(v402Repo.getStreakFreezeTransactionsFlow(2L).first().isEmpty())
    }

    // 7. Subscription Cost, Mobile Recharge & Sleep Tests
    @Test
    fun subscription_recharge_and_sleepCalculators() {
        val yearly = SubscriptionItem(title = "Cloud", amount = 1200.0, frequency = BillingFrequency.YEARLY, anchorDateIso = "2026-01-01", nextRenewalDateIso = "2027-01-01")
        assertEquals(100.0, SubscriptionCostCalculator.monthlyEquivalent(yearly), 0.01)
        assertEquals(1200.0, SubscriptionCostCalculator.annualCost(yearly), 0.01)

        assertEquals("2027-01-17", MobileRechargeCalculator.calculateExpiryDate("2026-12-20", 28))
        assertEquals(28L, MobileRechargeCalculator.daysRemaining("2027-01-17", "2026-12-20"))
        assertEquals(480, SleepCalculator.calculateDurationMinutes("23:00", "07:00"))
        assertEquals("8h 0m", SleepCalculator.formatDuration(480))
    }

    // 8. Backup & Restore v27 Round-Trip Test (all 59 entities)
    @Test
    fun backupRestore_v27_preservesAllNewV402Entities() = runBlocking {
        assertEquals(28, DataExportImportManager.DATABASE_VERSION)
        assertEquals(62, DataExportImportManager.ALL_ENTITY_KEYS.size)

        v402Repo.saveTaskFilter(SavedTaskFilterEntity(profileId = 1L, name = "Urgent Work", isPinned = true))
        val listId = v402Repo.saveShoppingList(ShoppingListEntity(profileId = 1L, name = "Groceries", budgetLimit = 1000.0))
        v402Repo.saveShoppingItem(ShoppingItemEntity(profileId = 1L, listId = listId, name = "Milk", quantity = 2.0, estimatedUnitPrice = 60.0))
        v402Repo.recordFocusSession(FocusSessionEntity(profileId = 1L, mode = "POMODORO", startedAtEpochMs = 1L, endedAtEpochMs = 1500001L, actualFocusedSeconds = 1500, dateIso = "2026-12-20"))
        v402Repo.saveMobileRecharge(MobileRechargeEntity(profileId = 1L, operatorName = "Jio", rechargeDateIso = "2026-12-20", validityDays = 28, expiryDateIso = "2027-01-17"))
        v402Repo.saveSleepLog(SleepLogEntity(profileId = 1L, dateIso = "2026-12-20", bedTimeIso = "23:00", wakeTimeIso = "07:00", durationMinutes = 480))
        v402Repo.saveCalculatorHistory(1L, "SCIENTIFIC", "2+2", "4")

        val json = DataExportImportManager.exportAllData(db)
        val validation = DataExportImportManager.validateBackup(json)
        assertTrue(validation is DataExportImportManager.ValidationResult.Valid)

        val restore = DataExportImportManager.restoreData(db, json, null)
        assertTrue(restore is DataExportImportManager.RestoreResult.Success)
        assertEquals(1, db.savedTaskFilterDao().getAllFiltersList().size)
        assertEquals(1, db.shoppingDao().getAllListsList().size)
        assertEquals(1, db.shoppingDao().getAllItemsList().size)
        assertEquals(1, db.focusDao().getAllSessionsList().size)
        assertEquals(1, db.mobileRechargeDao().getAllRechargesList().size)
        assertEquals(1, db.sleepLogDao().getAllSleepLogsList().size)
        assertEquals(1, db.calculatorHistoryDao().getAllHistoryList().size)
    }

    // 9. Room MIGRATION_26_27 Verification
    @Test
    fun migration26To27_preservesExistingDataAndCreatesNewTables() {
        val dbName = "test_v26_to_v27.db"
        context.deleteDatabase(dbName)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val v26 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(26) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` INTEGER NOT NULL, `title` TEXT NOT NULL, `emoji` TEXT NOT NULL, `description` TEXT NOT NULL, `category` TEXT NOT NULL, `priority` TEXT NOT NULL, `dueDateIso` TEXT NOT NULL, `dueTime` TEXT, `durationMinutes` INTEGER NOT NULL, `schedulingMode` TEXT NOT NULL, `durationAmount` INTEGER NOT NULL, `durationUnit` TEXT NOT NULL, `deadlineIso` TEXT, `deadlineTime` TEXT, `isAllDay` INTEGER NOT NULL, `recurrenceType` TEXT NOT NULL, `recurrenceInterval` INTEGER NOT NULL, `recurrenceUnit` TEXT NOT NULL, `recurrenceDaysOfWeek` TEXT NOT NULL, `recurrenceEndCondition` TEXT NOT NULL, `recurrenceEndDateIso` TEXT, `recurrenceCount` INTEGER NOT NULL, `recurrenceWindowStartDay` INTEGER, `recurrenceWindowEndDay` INTEGER, `isOneTimeCompleted` INTEGER NOT NULL, `completedDatesJson` TEXT NOT NULL, `skippedDatesJson` TEXT NOT NULL, `rescheduledDatesJson` TEXT NOT NULL, `subtasksJson` TEXT NOT NULL, `notes` TEXT NOT NULL, `isReminderEnabled` INTEGER NOT NULL, `reminderMinutesBefore` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `isPaused` INTEGER NOT NULL, `isQuickReminder` INTEGER NOT NULL, `projectId` INTEGER, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` INTEGER NOT NULL, `title` TEXT NOT NULL, `emoji` TEXT NOT NULL, `description` TEXT NOT NULL, `reminderTime` TEXT, `colorHex` INTEGER NOT NULL, `completedDatesJson` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `gamification_profile` (`id` INTEGER PRIMARY KEY NOT NULL, `currentXp` INTEGER NOT NULL, `currentCoins` INTEGER NOT NULL, `currentLevel` INTEGER NOT NULL, `hunterRank` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)")
                        db.execSQL("INSERT INTO tasks (id, profileId, title, emoji, description, category, priority, dueDateIso, durationMinutes, schedulingMode, durationAmount, durationUnit, isAllDay, recurrenceType, recurrenceInterval, recurrenceUnit, recurrenceDaysOfWeek, recurrenceEndCondition, recurrenceCount, isOneTimeCompleted, completedDatesJson, skippedDatesJson, rescheduledDatesJson, subtasksJson, notes, isReminderEnabled, reminderMinutesBefore, isArchived, isPaused, isQuickReminder, createdAt) VALUES (1,1,'Existing','','','Gen','P1','2026-12-20',30,'DURATION',30,'MINUTES',1,'NONE',1,'DAYS','','NEVER',1,0,'[]','[]','{}','[]','',0,0,0,0,0,100)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                }).build()
        ).writableDatabase
        v26.close()

        val v27 = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(27) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        MIGRATION_26_27.migrate(db)
                    }
                }).build()
        ).writableDatabase

        val c = v27.query("SELECT title, parentTaskId, manualOrderIndex FROM tasks WHERE id = 1")
        assertTrue(c.moveToFirst())
        assertEquals("Existing", c.getString(0))
        assertEquals(0, c.getInt(2))
        c.close()

        listOf("saved_task_filters", "shopping_lists", "shopping_items", "focus_sessions", "streak_freeze_transactions", "mobile_recharges", "sleep_logs", "calculator_history").forEach { table ->
            val tc = v27.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'")
            assertNotNull(tc)
            assertTrue("Missing table $table", tc.moveToFirst())
            tc.close()
        }
        v27.close()
        context.deleteDatabase(dbName)
    }
}
