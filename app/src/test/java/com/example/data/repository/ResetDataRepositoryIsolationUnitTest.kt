package com.example.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.AchievementEntity
import com.example.data.local.entities.BillingOccurrenceEntity
import com.example.data.local.entities.GamificationProfileEntity
import com.example.data.local.entities.GiveGetTransactionEntity
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.HoneycombShortcutEntity
import com.example.data.local.entities.InventoryAdjustmentEntity
import com.example.data.local.entities.LabelEntity
import com.example.data.local.entities.MedicationDoseEntity
import com.example.data.local.entities.MedicationEntity
import com.example.data.local.entities.PlanEntity
import com.example.data.local.entities.PlanMilestoneEntity
import com.example.data.local.entities.PlanTaskCrossRef
import com.example.data.local.entities.PriceHistoryEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.ProfileSecurityEntity
import com.example.data.local.entities.ProfileSurveyEntity
import com.example.data.local.entities.ProjectEntity
import com.example.data.local.entities.ProjectWorkspaceItemEntity
import com.example.data.local.entities.ShiftEntity
import com.example.data.local.entities.SubscriptionEntity
import com.example.data.local.entities.SubscriptionPaymentEntity
import com.example.data.local.entities.TrackerEntity
import com.example.data.local.entities.TrackerPurchaseEntity
import com.example.data.local.entities.TrashItemEntity
import com.example.data.local.entities.UsageCycleEntity
import com.example.data.local.entities.UsageEntryEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.model.LabelItem
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskReminderItem
import com.example.domain.reset.ResetCategory
import com.example.notifications.ReminderScheduler
import com.example.notifications.RescheduleResult
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import com.example.ui.viewmodel.LifeViewModel
import com.example.ui.viewmodel.LifeViewModelFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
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
import java.util.concurrent.atomic.AtomicInteger

/**
 * LifeOS v4.0.1 — Issue 05: Reset Data Isolation & Persistence Unit Tests.
 * Verifies that:
 * 1. Resets are strictly isolated to the specified profile.
 * 2. Unselected categories for the target profile remain intact.
 * 3. Other profiles' data is never touched or affected.
 * 4. Profile entity and security lock credentials are never deleted by reset operations.
 */
@RunWith(RobolectricTestRunner::class)
class ResetDataRepositoryIsolationUnitTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var preferences: UserPreferences
    private lateinit var repository: LifeRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = UserPreferences(context)
        repository = LifeRepository(database, preferences)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testSelectiveCategoryReset_strictProfileIsolation() = runBlocking {
        val profileAId = 1L
        val profileBId = 2L

        // Set up profiles
        database.profileDao().insertProfile(
            ProfileEntity(id = profileAId, name = "Profile A", emoji = "💼")
        )
        database.profileDao().insertProfile(
            ProfileEntity(id = profileBId, name = "Profile B", emoji = "🏠")
        )

        // Set up security lock for Profile A
        database.profileSecurityDao().insertOrUpdateSecurity(
            ProfileSecurityEntity(
                profileId = profileAId,
                isLockEnabled = true,
                authMethod = ProfileSecurityEntity.AUTH_METHOD_PIN,
                credentialHash = "sample_hash",
                salt = "sample_salt"
            )
        )

        // Insert Tasks for Profile A & B
        val taskRepo = repository.taskRepository
        taskRepo.insertTask(
            TaskItem(id = 0, profileId = profileAId, title = "Task A1", dueDateIso = "2026-11-10", priority = TaskPriority.HIGH)
        )
        taskRepo.insertTask(
            TaskItem(id = 0, profileId = profileAId, title = "Task A2", dueDateIso = "2026-11-10", priority = TaskPriority.MEDIUM)
        )
        taskRepo.insertTask(
            TaskItem(id = 0, profileId = profileBId, title = "Task B1", dueDateIso = "2026-11-10", priority = TaskPriority.LOW)
        )

        // Insert Habits for Profile A & B
        database.habitDao().insertHabit(
            HabitEntity(id = 0, profileId = profileAId, title = "Habit A")
        )
        database.habitDao().insertHabit(
            HabitEntity(id = 0, profileId = profileBId, title = "Habit B")
        )

        // Insert Shifts for Profile A
        database.shiftDao().insertShift(
            ShiftEntity(
                id = 0,
                profileId = profileAId,
                name = "Morning Shift",
                startTime = "08:00",
                endTime = "16:00",
                wakeUpTime = "06:30",
                sleepTime = "23:00",
                colorHex = "#FF0000"
            )
        )

        // Verify initial state
        assertEquals(2, taskRepo.getTasksForProfileFlow(profileAId).first().size)
        assertEquals(1, taskRepo.getTasksForProfileFlow(profileBId).first().size)
        assertEquals(1, database.habitDao().getHabitsForProfile(profileAId).first().size)
        assertEquals(1, database.habitDao().getHabitsForProfile(profileBId).first().size)
        assertEquals(1, database.shiftDao().getShiftsForProfileDirect(profileAId).size)

        // Action: Reset ONLY TASKS and SHIFTS for Profile A
        val result = repository.resetCategoriesForProfile(
            profileId = profileAId,
            categories = setOf(ResetCategory.TASKS, ResetCategory.SHIFTS)
        )

        // Verify ResetExecutionResult
        assertTrue(result.isCompleteSuccess)
        assertEquals(2, result.successfulCategories.size)
        assertTrue(result.successfulCategories.contains(ResetCategory.TASKS))
        assertTrue(result.successfulCategories.contains(ResetCategory.SHIFTS))

        // Profile A: Tasks and Shifts are deleted
        assertEquals(0, taskRepo.getTasksForProfileFlow(profileAId).first().size)
        assertEquals(0, database.shiftDao().getShiftsForProfileDirect(profileAId).size)

        // Profile A: Unselected category (HABITS) is strictly preserved
        val profileAHabits = database.habitDao().getHabitsForProfile(profileAId).first()
        assertEquals(1, profileAHabits.size)
        assertEquals("Habit A", profileAHabits[0].title)

        // Profile A: Profile identity & security entities are strictly preserved
        val profileAEntity = database.profileDao().getProfileById(profileAId)
        assertNotNull(profileAEntity)
        assertEquals("Profile A", profileAEntity?.name)
        val profileASecurity = database.profileSecurityDao().getSecurityForProfile(profileAId)
        assertNotNull(profileASecurity)
        assertTrue(profileASecurity?.isLockEnabled == true)

        // Profile B: Data is completely untouched
        val profileBTasks = taskRepo.getTasksForProfileFlow(profileBId).first()
        assertEquals(1, profileBTasks.size)
        assertEquals("Task B1", profileBTasks[0].title)

        val profileBHabits = database.habitDao().getHabitsForProfile(profileBId).first()
        assertEquals(1, profileBHabits.size)
        assertEquals("Habit B", profileBHabits[0].title)
    }

    @Test
    fun testResetAll13Categories_strictProfileIsolation_andChildTableCleanup() = runBlocking {
        val profileA = 1L
        val profileB = 2L

        database.profileDao().insertProfile(ProfileEntity(id = profileA, name = "Alpha", emoji = "🦊", isDefault = true))
        database.profileDao().insertProfile(ProfileEntity(id = profileB, name = "Beta", emoji = "🐺", isDefault = false))
        database.profileSecurityDao().insertOrUpdateSecurity(
            ProfileSecurityEntity(profileId = profileA, isLockEnabled = true, authMethod = ProfileSecurityEntity.AUTH_METHOD_PIN, credentialHash = "hA", salt = "sA")
        )
        database.profileSurveyDao().insertOrUpdateSurvey(
            ProfileSurveyEntity(profileId = profileA, displayName = "Alpha User", isCompleted = true)
        )

        // 1. Projects & Workspace Items
        val projAId = database.projectDao().insertProject(ProjectEntity(profileId = profileA, name = "Proj A"))
        val projBId = database.projectDao().insertProject(ProjectEntity(profileId = profileB, name = "Proj B"))
        database.projectWorkspaceDao().insertItem(ProjectWorkspaceItemEntity(profileId = profileA, projectId = projAId, title = "WS A"))
        database.projectWorkspaceDao().insertItem(ProjectWorkspaceItemEntity(profileId = profileB, projectId = projBId, title = "WS B"))

        // 2. Labels
        val labelAId = database.labelDao().insertLabel(LabelEntity(profileId = profileA, name = "WorkA"))
        val labelBId = database.labelDao().insertLabel(LabelEntity(profileId = profileB, name = "WorkB"))

        // 3. Tasks + Reminders + Labels
        val taskAId = repository.taskRepository.insertTask(
            TaskItem(
                profileId = profileA,
                title = "Task A",
                projectId = projAId,
                dueDateIso = "2026-12-20",
                labels = listOf(LabelItem(id = labelAId, name = "WorkA")),
                reminders = listOf(TaskReminderItem(minutesBefore = 15, type = "OFFSET"))
            )
        )
        val taskBId = repository.taskRepository.insertTask(
            TaskItem(
                profileId = profileB,
                title = "Task B",
                projectId = projBId,
                dueDateIso = "2026-12-20",
                labels = listOf(LabelItem(id = labelBId, name = "WorkB")),
                reminders = listOf(TaskReminderItem(minutesBefore = 15, type = "OFFSET"))
            )
        )

        // 4. Habits
        database.habitDao().insertHabit(HabitEntity(profileId = profileA, title = "Habit A"))
        database.habitDao().insertHabit(HabitEntity(profileId = profileB, title = "Habit B"))

        // 5. Plans + Milestones + Task CrossRefs (non-FK child tables)
        val planAId = database.planDao().insertPlan(
            PlanEntity(profileId = profileA, title = "Plan A", level = "MONTHLY", startDateIso = "2026-12-01", targetDateIso = "2026-12-31")
        )
        val planBId = database.planDao().insertPlan(
            PlanEntity(profileId = profileB, title = "Plan B", level = "MONTHLY", startDateIso = "2026-12-01", targetDateIso = "2026-12-31")
        )
        database.planDao().insertMilestones(listOf(PlanMilestoneEntity(planId = planAId, title = "M-A"), PlanMilestoneEntity(planId = planBId, title = "M-B")))
        database.planDao().insertPlanTaskCrossRefs(listOf(PlanTaskCrossRef(planId = planAId, taskId = taskAId), PlanTaskCrossRef(planId = planBId, taskId = taskBId)))

        // 6. Shifts
        database.shiftDao().insertShift(ShiftEntity(profileId = profileA, name = "Shift A", startTime = "09:00", endTime = "17:00", wakeUpTime = "07:00", sleepTime = "23:00", colorHex = "#111111"))
        database.shiftDao().insertShift(ShiftEntity(profileId = profileB, name = "Shift B", startTime = "10:00", endTime = "18:00", wakeUpTime = "08:00", sleepTime = "23:30", colorHex = "#222222"))

        // 7. Give & Get
        database.giveGetDao().insertTransaction(GiveGetTransactionEntity(profileId = profileA, type = "GIVE_LENT_MONEY", personName = "Alex", amount = 100.0, dateIso = "2026-12-10"))
        database.giveGetDao().insertTransaction(GiveGetTransactionEntity(profileId = profileB, type = "GIVE_LENT_MONEY", personName = "Sam", amount = 200.0, dateIso = "2026-12-10"))

        // 8. Trackers + Cycles + Entries + Purchases + Adjustments (non-FK child tables)
        val trackerAId = database.trackerDao().insertTracker(TrackerEntity(profileId = profileA, title = "Water Filter A"))
        val trackerBId = database.trackerDao().insertTracker(TrackerEntity(profileId = profileB, title = "Water Filter B"))
        val cycleAId = database.trackerDao().insertCycle(UsageCycleEntity(trackerId = trackerAId, startDateIso = "2026-12-01"))
        val cycleBId = database.trackerDao().insertCycle(UsageCycleEntity(trackerId = trackerBId, startDateIso = "2026-12-01"))
        database.trackerDao().insertUsageEntry(UsageEntryEntity(cycleId = cycleAId, dateIso = "2026-12-02", quantityDeducted = 2.0))
        database.trackerDao().insertUsageEntry(UsageEntryEntity(cycleId = cycleBId, dateIso = "2026-12-02", quantityDeducted = 3.0))
        database.trackerDao().insertPurchase(TrackerPurchaseEntity(trackerId = trackerAId, purchaseDateIso = "2026-12-01", quantity = 1.0, unitPrice = 50.0, totalCost = 50.0))
        database.trackerDao().insertPurchase(TrackerPurchaseEntity(trackerId = trackerBId, purchaseDateIso = "2026-12-01", quantity = 1.0, unitPrice = 60.0, totalCost = 60.0))
        database.trackerDao().insertAdjustment(InventoryAdjustmentEntity(trackerId = trackerAId, dateIso = "2026-12-03", deltaQuantity = -0.5))
        database.trackerDao().insertAdjustment(InventoryAdjustmentEntity(trackerId = trackerBId, dateIso = "2026-12-03", deltaQuantity = -0.25))

        // 9. Subscriptions + Bills + Payments + Price History
        val subAId = database.subscriptionDao().insertSubscription(
            SubscriptionEntity(profileId = profileA, title = "Sub A", amount = 9.99, anchorDateIso = "2026-12-01", nextRenewalDateIso = "2027-01-01")
        )
        val subBId = database.subscriptionDao().insertSubscription(
            SubscriptionEntity(profileId = profileB, title = "Sub B", amount = 19.99, anchorDateIso = "2026-12-01", nextRenewalDateIso = "2027-01-01")
        )
        val billAId = database.subscriptionDao().insertBill(BillingOccurrenceEntity(subscriptionId = subAId, dueDateIso = "2027-01-01", expectedAmount = 9.99))
        val billBId = database.subscriptionDao().insertBill(BillingOccurrenceEntity(subscriptionId = subBId, dueDateIso = "2027-01-01", expectedAmount = 19.99))
        database.subscriptionDao().insertPayment(SubscriptionPaymentEntity(billId = billAId, subscriptionId = subAId, amountPaid = 9.99, paymentDateIso = "2026-12-01"))
        database.subscriptionDao().insertPayment(SubscriptionPaymentEntity(billId = billBId, subscriptionId = subBId, amountPaid = 19.99, paymentDateIso = "2026-12-01"))
        database.subscriptionDao().insertPriceHistory(PriceHistoryEntity(subscriptionId = subAId, oldAmount = 8.99, newAmount = 9.99, effectiveDateIso = "2026-12-01"))
        database.subscriptionDao().insertPriceHistory(PriceHistoryEntity(subscriptionId = subBId, oldAmount = 18.99, newAmount = 19.99, effectiveDateIso = "2026-12-01"))

        // 10. Medications + Doses
        val medAId = database.medicationDao().insertMedication(
            MedicationEntity(profileId = profileA, taskId = taskAId, name = "Med A", form = "PILL", dosageAmount = "1", dosageUnit = "tab", scheduleType = "FIXED_TIME", startDateIso = "2026-12-01")
        )
        val medBId = database.medicationDao().insertMedication(
            MedicationEntity(profileId = profileB, taskId = taskBId, name = "Med B", form = "PILL", dosageAmount = "1", dosageUnit = "tab", scheduleType = "FIXED_TIME", startDateIso = "2026-12-01")
        )
        database.medicationDao().insertDose(MedicationDoseEntity(medicationId = medAId, taskId = taskAId, medicationName = "Med A", medicationForm = "PILL", dosage = "1 tab", scheduledDateIso = "2026-12-18", scheduledTime = "08:00"))
        database.medicationDao().insertDose(MedicationDoseEntity(medicationId = medBId, taskId = taskBId, medicationName = "Med B", medicationForm = "PILL", dosage = "1 tab", scheduledDateIso = "2026-12-18", scheduledTime = "09:00"))

        // 11. Honeycomb Shortcuts
        database.honeycombShortcutDao().insertShortcut(HoneycombShortcutEntity(profileId = profileA, type = "CUSTOM", targetId = "1", title = "Tile A"))
        database.honeycombShortcutDao().insertShortcut(HoneycombShortcutEntity(profileId = profileB, type = "CUSTOM", targetId = "2", title = "Tile B"))

        // 12. Gamification + Shared Achievement
        database.gamificationDao().insertOrUpdateProfile(GamificationProfileEntity(id = profileA, currentXp = 500, currentCoins = 50, currentLevel = 4, hunterRank = "C"))
        database.gamificationDao().insertOrUpdateProfile(GamificationProfileEntity(id = profileB, currentXp = 900, currentCoins = 90, currentLevel = 6, hunterRank = "B"))
        database.gamificationDao().insertAchievements(listOf(AchievementEntity(code = "FIRST_TASK", title = "First", description = "First task", tier = "BRONZE", xpReward = 25, coinsReward = 10, isUnlocked = true, unlockedAt = 1234L)))

        // 13. Trash
        database.trashDao().insertTrashItem(TrashItemEntity(profileId = profileA, itemType = "TASK", originalId = 100L, title = "Trash A", originalPayloadJson = "{}", expiresAt = 9999999999999L))
        database.trashDao().insertTrashItem(TrashItemEntity(profileId = profileB, itemType = "TASK", originalId = 200L, title = "Trash B", originalPayloadJson = "{}", expiresAt = 9999999999999L))

        // Execute reset of ALL categories strictly for Profile A
        val result = repository.resetCategoriesForProfile(profileA, ResetCategory.values().toSet())

        assertTrue(result.isCompleteSuccess)
        assertEquals(ResetCategory.values().size, result.successfulCategories.size)
        assertTrue(result.failedCategories.isEmpty())

        // Verify ALL Profile A entities & child tables are cleared
        assertTrue(repository.taskRepository.getTasksForProfileList(profileA).isEmpty())
        assertTrue(database.taskReminderDao().getRemindersForTaskList(taskAId).isEmpty())
        assertTrue(database.habitDao().getHabitsForProfile(profileA).first().isEmpty())
        assertTrue(database.projectDao().getAllProjectsForProfileList(profileA).isEmpty())
        assertTrue(database.projectWorkspaceDao().getAllItemsForProfile(profileA).isEmpty())
        assertTrue(database.labelDao().getAllLabelsForProfileList(profileA).isEmpty())
        assertTrue(database.planDao().getPlansForProfileList(profileA).isEmpty())
        assertTrue(database.planDao().getMilestonesForPlanList(planAId).isEmpty())
        assertEquals(1, database.planDao().getAllPlanTaskCrossRefs().size) // Only Profile B's cross ref remains
        assertTrue(database.shiftDao().getShiftsForProfileDirect(profileA).isEmpty())
        assertTrue(database.giveGetDao().getAllTransactionsDirect(profileA).isEmpty())
        assertTrue(database.trackerDao().getAllTrackersList().none { it.profileId == profileA })
        assertTrue(database.trackerDao().getCyclesForTrackerList(trackerAId).isEmpty())
        assertTrue(database.trackerDao().getEntriesForCycleList(cycleAId).isEmpty())
        assertTrue(database.trackerDao().getPurchasesForTrackerList(trackerAId).isEmpty())
        assertTrue(database.trackerDao().getAdjustmentsForTrackerList(trackerAId).isEmpty())
        assertTrue(database.subscriptionDao().getAllSubscriptionsForProfileFlow(profileA).first().isEmpty())
        assertTrue(database.subscriptionDao().getBillsForSubscriptionList(subAId).isEmpty())
        assertTrue(database.medicationDao().getAllMedicationsForProfileFlow(profileA).first().isEmpty())
        assertTrue(database.medicationDao().getAllDosesForProfile(profileA).isEmpty())
        assertTrue(database.honeycombShortcutDao().getShortcutsForProfileList(profileA).isEmpty())
        assertEquals(0L, database.gamificationDao().getProfile(profileA)?.currentXp)
        assertEquals(1, database.gamificationDao().getProfile(profileA)?.currentLevel)
        assertTrue(database.trashDao().getTrashItemsForProfile(profileA).first().isEmpty())

        // Verify shared achievements were NOT relocked in multi-profile mode
        assertTrue(database.gamificationDao().getAchievement("FIRST_TASK")?.isUnlocked == true)

        // Verify Profile A protected identity, security & survey remain intact
        assertEquals("Alpha", database.profileDao().getProfileById(profileA)?.name)
        assertTrue(database.profileSecurityDao().getSecurityForProfile(profileA)?.isLockEnabled == true)
        assertEquals("Alpha User", database.profileSurveyDao().getSurveyForProfile(profileA)?.displayName)

        // Verify ALL Profile B records & child rows remain completely untouched
        assertEquals(1, repository.taskRepository.getTasksForProfileList(profileB).size)
        assertEquals(1, database.taskReminderDao().getRemindersForTaskList(taskBId).size)
        assertEquals(1, database.habitDao().getHabitsForProfile(profileB).first().size)
        assertEquals(1, database.projectDao().getAllProjectsForProfileList(profileB).size)
        assertEquals(1, database.projectWorkspaceDao().getAllItemsForProfile(profileB).size)
        assertEquals(1, database.labelDao().getAllLabelsForProfileList(profileB).size)
        assertEquals(1, database.planDao().getPlansForProfileList(profileB).size)
        assertEquals(1, database.planDao().getMilestonesForPlanList(planBId).size)
        assertEquals(1, database.shiftDao().getShiftsForProfileDirect(profileB).size)
        assertEquals(1, database.giveGetDao().getAllTransactionsDirect(profileB).size)
        assertEquals(1, database.trackerDao().getAllTrackersList().count { it.profileId == profileB })
        assertEquals(1, database.trackerDao().getCyclesForTrackerList(trackerBId).size)
        assertEquals(1, database.trackerDao().getEntriesForCycleList(cycleBId).size)
        assertEquals(1, database.trackerDao().getPurchasesForTrackerList(trackerBId).size)
        assertEquals(1, database.trackerDao().getAdjustmentsForTrackerList(trackerBId).size)
        assertEquals(1, database.subscriptionDao().getAllSubscriptionsForProfileFlow(profileB).first().size)
        assertEquals(1, database.subscriptionDao().getBillsForSubscriptionList(subBId).size)
        assertEquals(1, database.medicationDao().getAllMedicationsForProfileFlow(profileB).first().size)
        assertEquals(1, database.medicationDao().getAllDosesForProfile(profileB).size)
        assertEquals(1, database.honeycombShortcutDao().getShortcutsForProfileList(profileB).size)
        assertEquals(900L, database.gamificationDao().getProfile(profileB)?.currentXp)
        assertEquals(6, database.gamificationDao().getProfile(profileB)?.currentLevel)
        assertEquals(1, database.trashDao().getTrashItemsForProfile(profileB).first().size)
    }

    @Test
    fun testResetGamification_singleProfile_resetsAchievementsToo() = runBlocking {
        database.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Solo", emoji = "👤", isDefault = true))
        database.gamificationDao().insertOrUpdateProfile(GamificationProfileEntity(id = 1L, currentXp = 250, currentCoins = 20, currentLevel = 3, hunterRank = "D"))
        database.gamificationDao().insertAchievements(listOf(AchievementEntity(code = "FIRST_TASK", title = "First", description = "First task", tier = "BRONZE", xpReward = 25, coinsReward = 10, isUnlocked = true, unlockedAt = 1234L)))

        val result = repository.resetCategoriesForProfile(1L, setOf(ResetCategory.GAMIFICATION))

        assertTrue(result.isCompleteSuccess)
        assertEquals(0L, database.gamificationDao().getProfile(1L)?.currentXp)
        assertFalse(database.gamificationDao().getAchievement("FIRST_TASK")?.isUnlocked == true)
    }

    @Test
    fun testPartialFailure_rollsBackFailedCategory_andPreservesSucceededOnes() = runBlocking {
        val profileId = 1L
        database.profileDao().insertProfile(ProfileEntity(id = profileId, name = "Alex", isDefault = true))
        repository.taskRepository.insertTask(TaskItem(profileId = profileId, title = "Task 1", dueDateIso = "2026-12-20"))
        database.habitDao().insertHabit(HabitEntity(profileId = profileId, title = "Habit 1"))

        repository.testResetCategoryInterceptor = { category ->
            if (category == ResetCategory.HABITS) {
                throw IllegalStateException("Simulated habit wipe failure")
            }
        }
        try {
            val result = repository.resetCategoriesForProfile(profileId, setOf(ResetCategory.TASKS, ResetCategory.HABITS))
            assertTrue(result.isPartialSuccess)
            assertEquals(listOf(ResetCategory.TASKS), result.successfulCategories)
            assertEquals(setOf(ResetCategory.HABITS), result.failedCategories.keys)
            assertEquals(0, repository.taskRepository.getTasksForProfileList(profileId).size)
            assertEquals(1, database.habitDao().getHabitsForProfile(profileId).first().size)
        } finally {
            repository.testResetCategoryInterceptor = null
        }
    }

    @Test
    fun testDataResetPersistence_acrossDatabaseReopen() = runBlocking {
        val dbFile = File(context.cacheDir, "issue05_reset_persist_${System.nanoTime()}.db")
        try {
            val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val repo1 = LifeRepository(db1, preferences)
            db1.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Alex", isDefault = true))
            repo1.taskRepository.insertTask(TaskItem(profileId = 1L, title = "Gone Task", dueDateIso = "2026-12-20"))
            db1.habitDao().insertHabit(HabitEntity(profileId = 1L, title = "Kept Habit"))

            val result = repo1.resetCategoriesForProfile(1L, setOf(ResetCategory.TASKS))
            assertTrue(result.isCompleteSuccess)
            db1.close()

            val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val repo2 = LifeRepository(db2, preferences)
            assertTrue(repo2.taskRepository.getTasksForProfileList(1L).isEmpty())
            assertEquals(1, db2.habitDao().getHabitsForProfile(1L).first().size)
            assertEquals("Alex", db2.profileDao().getProfileById(1L)?.name)
            db2.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun testViewModelExecuteDataReset_reschedulesReminders_andPreventsDuplicateExecution() = runBlocking {
        database.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Alex", isDefault = true))
        preferences.setActiveProfileId(1L)

        val rescheduleCalls = AtomicInteger(0)
        val fakeScheduler = object : ReminderScheduler {
            override suspend fun rescheduleAll(horizonDays: Int): RescheduleResult {
                rescheduleCalls.incrementAndGet()
                return RescheduleResult(horizonDays, 0, 0, 0, false)
            }
        }
        ReminderScheduler.setInstanceForTesting(fakeScheduler)

        val entitlementRepo = LocalPremiumEntitlementRepository(context)
        val viewModelRepo = LifeRepository(database, preferences, entitlementRepo)
        val store = androidx.lifecycle.ViewModelStore()
        val vm = androidx.lifecycle.ViewModelProvider(
            store,
            LifeViewModelFactory(ApplicationProvider.getApplicationContext(), viewModelRepo, preferences)
        )[LifeViewModel::class.java]

        try {
            val taskId = viewModelRepo.taskRepository.insertTask(
                TaskItem(
                    profileId = 1L,
                    title = "Alarmed Task",
                    dueDateIso = "2026-12-20",
                    reminders = listOf(TaskReminderItem(minutesBefore = 10, type = "OFFSET"))
                )
            )
            val medId = database.medicationDao().insertMedication(
                MedicationEntity(profileId = 1L, taskId = taskId, name = "Med", form = "PILL", dosageAmount = "1", dosageUnit = "tab", scheduleType = "FIXED_TIME", startDateIso = "2026-12-01")
            )
            database.medicationDao().insertDose(
                MedicationDoseEntity(medicationId = medId, taskId = taskId, medicationName = "Med", medicationForm = "PILL", dosage = "1 tab", scheduledDateIso = "2026-12-18", scheduledTime = "08:00")
            )

            // Pause inside first reset to verify duplicate concurrent invocation is blocked by CAS
            val gateEntered = CompletableDeferred<Unit>()
            val gateRelease = CompletableDeferred<Unit>()
            viewModelRepo.testResetCategoryInterceptor = { category ->
                if (category == ResetCategory.TASKS && !gateEntered.isCompleted) {
                    gateEntered.complete(Unit)
                    runBlocking { gateRelease.await() }
                }
            }

            val firstJob = async { vm.executeDataReset(setOf(ResetCategory.TASKS, ResetCategory.MEDICATIONS)) }
            gateEntered.await()
            val duplicateResult = vm.executeDataReset(setOf(ResetCategory.TASKS))
            assertTrue(duplicateResult.isCompleteFailure)
            assertEquals("Reset operation already in progress", duplicateResult.failedCategories[ResetCategory.TASKS])

            gateRelease.complete(Unit)
            val firstResult = firstJob.await()
            assertTrue(firstResult.isCompleteSuccess)
            assertEquals(1, rescheduleCalls.get())
            assertTrue(database.taskReminderDao().getRemindersForTaskList(taskId).isEmpty())
            assertTrue(database.medicationDao().getAllDosesForProfile(1L).isEmpty())
        } finally {
            viewModelRepo.testResetCategoryInterceptor = null
            ReminderScheduler.setInstanceForTesting(null)
            store.clear()
        }
    }
}
