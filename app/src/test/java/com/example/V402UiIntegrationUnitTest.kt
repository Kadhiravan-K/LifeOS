package com.example

import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.ShoppingItemEntity
import com.example.data.local.entities.ShoppingListEntity
import com.example.domain.habit.HabitTargetOperator
import com.example.domain.habit.HabitType
import com.example.domain.habit.HabitV402Engine
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.domain.shopping.ShoppingCalculator
import com.example.domain.task.FilterCondition
import com.example.domain.task.FilterField
import com.example.domain.task.FilterLogicOperator
import com.example.domain.task.FilterOperator
import com.example.domain.task.SmartTaskList
import com.example.domain.task.TaskFilterEngine
import com.example.domain.task.TaskGroupMode
import com.example.domain.task.TaskSortMode
import com.example.ui.screens.settings.SettingsSubpage
import com.example.ui.screens.settings.getSettingsSearchRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Verifies LifeOS v4.0.2 UI integration points across Settings Hub registry,
 * Tasks smart-list/filter/sort/group engine, Habits measurable/skip-aware logic,
 * and Shopping partial-purchase & budget calculations.
 */
@RunWith(RobolectricTestRunner::class)
class V402UiIntegrationUnitTest {

    @Test
    fun settingsSearchRegistry_exposesAllFiveV402Modules() {
        val items = getSettingsSearchRegistry(
            onNavigateToThemeGallery = {},
            onNavigateToMedication = {},
            onNavigateToPlanning = {},
            onNavigateToGamification = {}
        )
        val targets = items.map { it.subpage }.toSet()
        assertTrue(SettingsSubpage.SHOPPING in targets)
        assertTrue(SettingsSubpage.EISENHOWER in targets)
        assertTrue(SettingsSubpage.FOCUS_TIMER in targets)
        assertTrue(SettingsSubpage.CALCULATOR in targets)
        assertTrue(SettingsSubpage.RECHARGE_SLEEP in targets)
    }

    @Test
    fun taskFilterEngine_smartListsAndSavedConditionRoundTripWork() {
        val today = "2026-12-20"
        val tasks = listOf(
            TaskItem(id = 1L, title = "Today urgent", priority = TaskPriority.P1, dueDateIso = today, projectName = "Work"),
            TaskItem(id = 2L, title = "Tomorrow normal", priority = TaskPriority.P3, dueDateIso = "2026-12-21", projectName = "Home"),
            TaskItem(id = 3L, title = "Overdue critical", priority = TaskPriority.P1, dueDateIso = "2026-12-18", projectName = "Work"),
            TaskItem(id = 4L, title = "No date idea", priority = TaskPriority.P4, dueDateIso = "", projectName = null),
            TaskItem(id = 5L, title = "Completed task", priority = TaskPriority.P2, dueDateIso = today, isOneTimeCompleted = true)
        )

        assertEquals(listOf(1L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.TODAY, today).map { it.id })
        assertEquals(listOf(2L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.TOMORROW, today).map { it.id })
        assertEquals(listOf(3L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.OVERDUE, today).map { it.id })
        assertEquals(listOf(4L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.NO_DATE, today).map { it.id })
        assertEquals(listOf(5L), TaskFilterEngine.filterBySmartList(tasks, SmartTaskList.COMPLETED, today).map { it.id })

        val conds = listOf(
            FilterCondition(FilterField.PRIORITY, FilterOperator.EQUALS, "P1"),
            FilterCondition(FilterField.PROJECT, FilterOperator.EQUALS, "Work")
        )
        val json = TaskFilterEngine.serializeConditions(conds)
        val parsed = TaskFilterEngine.parseConditions(json)
        val matched = TaskFilterEngine.applyConditions(tasks, FilterLogicOperator.AND, parsed, today)
        assertEquals(listOf(1L, 3L), matched.map { it.id })

        val sortedByTitle = TaskFilterEngine.sortTasks(matched, TaskSortMode.TITLE)
        assertEquals(listOf(3L, 1L), sortedByTitle.map { it.id })

        val grouped = TaskFilterEngine.groupTasks(tasks, TaskGroupMode.PROJECT)
        assertTrue(grouped.containsKey("Work"))
        assertTrue(grouped.containsKey("Home"))
        assertTrue(grouped.containsKey("No Project"))
    }

    @Test
    fun habitV402Engine_measurableProgressAndSkipPreserveStreak() {
        val created = java.time.LocalDate.of(2026, 12, 18)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val entity = HabitEntity(
            id = 10L,
            profileId = 1L,
            title = "Read pages",
            habitType = HabitType.MEASURABLE.name,
            targetOperator = HabitTargetOperator.AT_LEAST.name,
            targetValue = 20.0,
            unit = "pages",
            completedDatesJson = "[\"2026-12-18\",\"2026-12-20\"]",
            skippedDatesJson = "[\"2026-12-19\"]",
            createdAt = created
        )
        val progress = HabitV402Engine.dailyProgressFraction(
            HabitType.MEASURABLE,
            HabitTargetOperator.AT_LEAST,
            20.0,
            10.0
        )
        assertEquals(0.5f, progress, 0.001f)

        val (current, best) = HabitV402Engine.calculateEnhancedStreak(entity, "2026-12-20")
        assertTrue("Expected skipped day to preserve streak >= 2, got $current", current >= 2)
        assertTrue(best >= current)
    }

    @Test
    fun shoppingCalculator_partialPurchaseAndOverBudgetSummary() {
        val list = ShoppingListEntity(id = 1L, profileId = 1L, name = "Groceries", budgetLimit = 100.0)
        val items = listOf(
            ShoppingItemEntity(
                id = 1L, profileId = 1L, listId = 1L, name = "Rice",
                quantity = 5.0, purchasedQuantity = 2.0,
                estimatedUnitPrice = 20.0, actualUnitPrice = 25.0,
                priority = "HIGH"
            ),
            ShoppingItemEntity(
                id = 2L, profileId = 1L, listId = 1L, name = "Milk",
                quantity = 2.0, purchasedQuantity = 2.0, isPurchased = true,
                estimatedUnitPrice = 30.0, actualUnitPrice = 30.0,
                priority = "MEDIUM"
            )
        )
        val summary = ShoppingCalculator.calculateSummary(items, list.budgetLimit)
        assertEquals(2, summary.totalItems)
        assertEquals(1, summary.purchasedItems)
        assertEquals(1, summary.pendingItems)
        assertEquals(160.0, summary.estimatedTotal, 0.01) // 5*20 + 2*30
        assertEquals(110.0, summary.actualTotalSpent, 0.01) // 2*25 + 2*30
        assertEquals(-10.0, summary.budgetRemaining ?: 0.0, 0.01)
        assertTrue(summary.isOverBudget)
        assertFalse(summary.highPriorityPendingCount == 0)
        assertEquals(1, summary.highPriorityPendingCount)
    }
}
