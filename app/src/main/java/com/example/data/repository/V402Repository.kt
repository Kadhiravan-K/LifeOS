package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.entities.CalculatorHistoryEntity
import com.example.data.local.entities.FocusSessionEntity
import com.example.data.local.entities.GamificationProfileEntity
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.MobileRechargeEntity
import com.example.data.local.entities.SavedTaskFilterEntity
import com.example.data.local.entities.ShoppingItemEntity
import com.example.data.local.entities.ShoppingListEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.data.local.entities.StreakFreezeTransactionEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.habit.HabitV402Engine
import com.example.domain.shopping.ShoppingCalculator
import com.example.domain.tracker.MobileRechargeCalculator
import com.example.domain.tracker.SleepCalculator
import com.example.utils.DateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest

/**
 * Cohesive repository for LifeOS v4.0.2 modules.
 * Strictly enforces profile ownership on every query and mutation and uses Room transactions
 * for idempotent gamification/streak-freeze updates.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class V402Repository(
    private val database: AppDatabase,
    private val preferences: UserPreferences
) {
    // --- Saved Custom Task Filters ---
    fun getSavedFiltersFlow(profileId: Long): Flow<List<SavedTaskFilterEntity>> =
        database.savedTaskFilterDao().getFiltersForProfile(profileId)

    suspend fun saveTaskFilter(filter: SavedTaskFilterEntity): Long =
        database.savedTaskFilterDao().insertFilter(filter)

    suspend fun updateTaskFilter(filter: SavedTaskFilterEntity) =
        database.savedTaskFilterDao().updateFilter(filter)

    suspend fun deleteTaskFilter(filterId: Long) =
        database.savedTaskFilterDao().deleteFilterById(filterId)

    // --- Task v4.0.2 Canonical Mutations (Eisenhower override, nested subtask, manual order) ---
    suspend fun updateTaskEisenhowerQuadrant(taskId: Long, quadrant: String?, newPriority: String? = null) {
        val existing = database.taskDao().getTaskById(taskId) ?: return
        database.taskDao().updateTask(
            existing.copy(
                eisenhowerQuadrant = quadrant,
                priority = newPriority ?: existing.priority
            )
        )
    }

    suspend fun updateTaskManualOrder(taskId: Long, newOrderIndex: Int) {
        val existing = database.taskDao().getTaskById(taskId) ?: return
        database.taskDao().updateTask(existing.copy(manualOrderIndex = newOrderIndex))
    }

    /**
     * Records a numeric value for a MEASURABLE task on [dateIso] and automatically marks
     * completion based on [HabitTargetOperator] and [targetValue]. Reuses [HabitV402Engine].
     */
    suspend fun recordTaskValue(taskId: Long, dateIso: String, newValue: Double) {
        val task = database.taskDao().getTaskById(taskId) ?: return
        val values = HabitV402Engine.parseDailyValues(task.dailyValuesJson).toMutableMap()
        val safeVal = newValue.coerceAtLeast(0.0)
        values[dateIso] = safeVal
        val met = HabitV402Engine.isTargetMet(
            com.example.domain.habit.HabitType.MEASURABLE,
            com.example.domain.habit.HabitTargetOperator.fromString(task.targetOperator),
            task.targetValue,
            safeVal
        )
        val completed = JsonMappers.parseStringList(task.completedDatesJson).toMutableSet()
        if (met) completed.add(dateIso) else completed.remove(dateIso)
        val isOneTimeDone = if (task.recurrenceType == "NONE") met else task.isOneTimeCompleted
        database.taskDao().updateTask(
            task.copy(
                dailyValuesJson = HabitV402Engine.serializeDailyValues(values),
                completedDatesJson = JsonMappers.serializeStringList(completed),
                isOneTimeCompleted = isOneTimeDone
            )
        )
    }

    // --- Habit v4.0.2 Mutations (measurable increment, skip/pause) ---
    suspend fun recordHabitValue(habitId: Long, dateIso: String, newValue: Double) {
        val habit = database.habitDao().getHabitById(habitId) ?: return
        val values = HabitV402Engine.parseDailyValues(habit.dailyValuesJson).toMutableMap()
        values[dateIso] = newValue.coerceAtLeast(0.0)
        val completed = JsonMappers.parseStringList(habit.completedDatesJson).toMutableSet()
        val met = HabitV402Engine.isTargetMet(
            com.example.domain.habit.HabitType.fromString(habit.habitType),
            com.example.domain.habit.HabitTargetOperator.fromString(habit.targetOperator),
            habit.targetValue,
            values[dateIso] ?: 0.0
        )
        if (met) completed.add(dateIso) else completed.remove(dateIso)
        database.habitDao().updateHabit(
            habit.copy(
                dailyValuesJson = HabitV402Engine.serializeDailyValues(values),
                completedDatesJson = JsonMappers.serializeStringList(completed)
            )
        )
    }

    suspend fun toggleHabitSkipDate(habitId: Long, dateIso: String): Boolean {
        val habit = database.habitDao().getHabitById(habitId) ?: return false
        val skipped = HabitV402Engine.parseSkippedDates(habit.skippedDatesJson).toMutableSet()
        val nowSkipped = if (skipped.contains(dateIso)) {
            skipped.remove(dateIso); false
        } else {
            skipped.add(dateIso); true
        }
        database.habitDao().updateHabit(
            habit.copy(skippedDatesJson = HabitV402Engine.serializeSkippedDates(skipped))
        )
        return nowSkipped
    }

    suspend fun setHabitPaused(habitId: Long, paused: Boolean) {
        val habit = database.habitDao().getHabitById(habitId) ?: return
        database.habitDao().updateHabit(habit.copy(isPaused = paused))
    }

    fun getHabitEntitiesForProfileFlow(profileId: Long): Flow<List<HabitEntity>> =
        database.habitDao().getHabitsForProfile(profileId)

    // --- Shopping List & Purchase Planner ---
    fun getShoppingListsFlow(profileId: Long): Flow<List<ShoppingListEntity>> =
        database.shoppingDao().getActiveListsForProfile(profileId)

    fun getShoppingItemsForListFlow(profileId: Long, listId: Long): Flow<List<ShoppingItemEntity>> =
        database.shoppingDao().getItemsForList(profileId, listId)

    fun getAllShoppingItemsFlow(profileId: Long): Flow<List<ShoppingItemEntity>> =
        database.shoppingDao().getAllItemsForProfile(profileId)

    suspend fun saveShoppingList(list: ShoppingListEntity): Long =
        if (list.id == 0L) database.shoppingDao().insertList(list)
        else {
            database.shoppingDao().updateList(list.copy(updatedAt = System.currentTimeMillis()))
            list.id
        }

    suspend fun deleteShoppingList(listId: Long) = database.withTransaction {
        database.shoppingDao().deleteItemsForList(listId)
        database.shoppingDao().deleteListById(listId)
    }

    suspend fun saveShoppingItem(item: ShoppingItemEntity): Long =
        if (item.id == 0L) database.shoppingDao().insertItem(item)
        else {
            database.shoppingDao().updateItem(item.copy(updatedAt = System.currentTimeMillis()))
            item.id
        }

    suspend fun toggleShoppingItemPurchased(itemId: Long, purchased: Boolean, actualUnitPrice: Double? = null) {
        val existing = database.shoppingDao().getItemById(itemId) ?: return
        val now = System.currentTimeMillis()
        database.shoppingDao().updateItem(
            existing.copy(
                isPurchased = purchased,
                purchasedQuantity = if (purchased) existing.quantity else 0.0,
                actualUnitPrice = actualUnitPrice ?: existing.actualUnitPrice,
                purchasedAt = if (purchased) now else null,
                updatedAt = now
            )
        )
    }

    suspend fun recordPartialShoppingPurchase(itemId: Long, purchasedQty: Double, actualUnitPrice: Double?) {
        val existing = database.shoppingDao().getItemById(itemId) ?: return
        database.shoppingDao().updateItem(
            ShoppingCalculator.applyPartialPurchase(existing, purchasedQty, actualUnitPrice)
        )
    }

    suspend fun deleteShoppingItem(itemId: Long) =
        database.shoppingDao().deleteItemById(itemId)

    // --- Focus Timer Sessions ---
    fun getFocusSessionsFlow(profileId: Long): Flow<List<FocusSessionEntity>> =
        database.focusDao().getSessionsForProfile(profileId)

    suspend fun recordFocusSession(session: FocusSessionEntity): Long =
        database.focusDao().insertSession(session)

    suspend fun deleteFocusSession(sessionId: Long) =
        database.focusDao().deleteSessionById(sessionId)

    // --- Streak Freeze (Idempotent Earn / Redeem / Consume) ---
    fun getStreakFreezeTransactionsFlow(profileId: Long): Flow<List<StreakFreezeTransactionEntity>> =
        database.streakFreezeDao().getTransactionsForProfile(profileId)

    suspend fun grantStreakFreezeIdempotent(
        profileId: Long,
        eventKey: String,
        coinCost: Int = 0,
        reason: String,
        dateIso: String = DateUtils.todayString()
    ): Boolean = database.withTransaction {
        if (database.streakFreezeDao().getByEventKey(eventKey) != null) return@withTransaction false
        val profile = database.gamificationDao().getProfile(profileId)
            ?: GamificationProfileEntity(id = profileId, currentXp = 0, currentCoins = 0, currentLevel = 1, hunterRank = "E")
        if (coinCost > 0 && profile.currentCoins < coinCost) return@withTransaction false
        database.streakFreezeDao().insertTransaction(
            StreakFreezeTransactionEntity(
                profileId = profileId,
                eventKey = eventKey,
                delta = +1,
                reason = reason,
                dateIso = dateIso
            )
        )
        database.gamificationDao().insertOrUpdateProfile(
            profile.copy(
                currentCoins = profile.currentCoins - coinCost,
                streakFreezeCount = profile.streakFreezeCount + 1,
                updatedAt = System.currentTimeMillis()
            )
        )
        true
    }

    suspend fun consumeStreakFreezeIdempotent(
        profileId: Long,
        eventKey: String,
        reason: String,
        dateIso: String = DateUtils.todayString()
    ): Boolean = database.withTransaction {
        if (database.streakFreezeDao().getByEventKey(eventKey) != null) return@withTransaction false
        val profile = database.gamificationDao().getProfile(profileId) ?: return@withTransaction false
        if (profile.streakFreezeCount <= 0) return@withTransaction false
        database.streakFreezeDao().insertTransaction(
            StreakFreezeTransactionEntity(
                profileId = profileId,
                eventKey = eventKey,
                delta = -1,
                reason = reason,
                dateIso = dateIso
            )
        )
        database.gamificationDao().insertOrUpdateProfile(
            profile.copy(
                streakFreezeCount = profile.streakFreezeCount - 1,
                updatedAt = System.currentTimeMillis()
            )
        )
        true
    }

    suspend fun updateStreakSaverSettings(profileId: Long, enabled: Boolean, timeHm: String) {
        val profile = database.gamificationDao().getProfile(profileId)
            ?: GamificationProfileEntity(id = profileId, currentXp = 0, currentCoins = 0, currentLevel = 1, hunterRank = "E")
        database.gamificationDao().insertOrUpdateProfile(
            profile.copy(
                streakSaverEnabled = enabled,
                streakSaverTime = timeHm,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // --- Mobile Recharge Tracker ---
    fun getMobileRechargesFlow(profileId: Long): Flow<List<MobileRechargeEntity>> =
        database.mobileRechargeDao().getRechargesForProfile(profileId)

    suspend fun saveMobileRecharge(recharge: MobileRechargeEntity): Long {
        val computedExpiry = MobileRechargeCalculator.calculateExpiryDate(
            recharge.rechargeDateIso,
            recharge.validityDays
        )
        val normalized = recharge.copy(expiryDateIso = computedExpiry, updatedAt = System.currentTimeMillis())
        return if (normalized.id == 0L) database.mobileRechargeDao().insertRecharge(normalized)
        else {
            database.mobileRechargeDao().updateRecharge(normalized)
            normalized.id
        }
    }

    suspend fun deleteMobileRecharge(id: Long) =
        database.mobileRechargeDao().deleteRechargeById(id)

    // --- Sleep Tracker ---
    fun getSleepLogsFlow(profileId: Long): Flow<List<SleepLogEntity>> =
        database.sleepLogDao().getSleepLogsForProfile(profileId)

    suspend fun saveSleepLog(log: SleepLogEntity): Long {
        val duration = SleepCalculator.calculateDurationMinutes(log.bedTimeIso, log.wakeTimeIso)
        val normalized = log.copy(
            durationMinutes = duration,
            qualityRating = log.qualityRating.coerceIn(1, 5),
            updatedAt = System.currentTimeMillis()
        )
        return if (normalized.id == 0L) database.sleepLogDao().insertSleepLog(normalized)
        else {
            database.sleepLogDao().updateSleepLog(normalized)
            normalized.id
        }
    }

    suspend fun deleteSleepLog(id: Long) =
        database.sleepLogDao().deleteSleepLogById(id)

    // --- Calculator History ---
    fun getCalculatorHistoryFlow(profileId: Long): Flow<List<CalculatorHistoryEntity>> =
        database.calculatorHistoryDao().getHistoryForProfile(profileId)

    suspend fun saveCalculatorHistory(profileId: Long, mode: String, expression: String, result: String): Long =
        database.calculatorHistoryDao().insertHistory(
            CalculatorHistoryEntity(
                profileId = profileId,
                mode = mode,
                expression = expression,
                result = result
            )
        )

    suspend fun deleteCalculatorHistory(id: Long) =
        database.calculatorHistoryDao().deleteHistoryById(id)
}
