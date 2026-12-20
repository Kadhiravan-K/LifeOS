package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.CalculatorHistoryEntity
import com.example.data.local.entities.FocusSessionEntity
import com.example.data.local.entities.MobileRechargeEntity
import com.example.data.local.entities.SavedTaskFilterEntity
import com.example.data.local.entities.ShoppingItemEntity
import com.example.data.local.entities.ShoppingListEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.data.local.entities.StreakFreezeTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedTaskFilterDao {
    @Query("SELECT * FROM saved_task_filters WHERE profileId = :profileId ORDER BY isPinned DESC, createdAt DESC")
    fun getFiltersForProfile(profileId: Long): Flow<List<SavedTaskFilterEntity>>

    @Query("SELECT * FROM saved_task_filters WHERE profileId = :profileId")
    suspend fun getFiltersForProfileList(profileId: Long): List<SavedTaskFilterEntity>

    @Query("SELECT * FROM saved_task_filters")
    suspend fun getAllFiltersList(): List<SavedTaskFilterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFilter(filter: SavedTaskFilterEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFilters(filters: List<SavedTaskFilterEntity>)

    @Update
    suspend fun updateFilter(filter: SavedTaskFilterEntity)

    @Query("DELETE FROM saved_task_filters WHERE id = :id")
    suspend fun deleteFilterById(id: Long)

    @Query("DELETE FROM saved_task_filters WHERE profileId = :profileId")
    suspend fun deleteFiltersForProfile(profileId: Long)

    @Query("DELETE FROM saved_task_filters")
    suspend fun clearAllFilters()
}

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_lists WHERE profileId = :profileId AND isArchived = 0 ORDER BY orderIndex ASC, createdAt DESC")
    fun getActiveListsForProfile(profileId: Long): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists WHERE profileId = :profileId ORDER BY orderIndex ASC, createdAt DESC")
    fun getAllListsForProfile(profileId: Long): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists WHERE profileId = :profileId")
    suspend fun getListsForProfileList(profileId: Long): List<ShoppingListEntity>

    @Query("SELECT * FROM shopping_lists")
    suspend fun getAllListsList(): List<ShoppingListEntity>

    @Query("SELECT * FROM shopping_lists WHERE id = :id LIMIT 1")
    suspend fun getListById(id: Long): ShoppingListEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: ShoppingListEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLists(lists: List<ShoppingListEntity>)

    @Update
    suspend fun updateList(list: ShoppingListEntity)

    @Query("DELETE FROM shopping_lists WHERE id = :listId")
    suspend fun deleteListById(listId: Long)

    @Query("DELETE FROM shopping_lists WHERE profileId = :profileId")
    suspend fun deleteListsForProfile(profileId: Long)

    @Query("DELETE FROM shopping_lists")
    suspend fun clearAllLists()

    // Items
    @Query("SELECT * FROM shopping_items WHERE profileId = :profileId AND listId = :listId ORDER BY isPurchased ASC, orderIndex ASC, createdAt DESC")
    fun getItemsForList(profileId: Long, listId: Long): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE profileId = :profileId ORDER BY isPurchased ASC, orderIndex ASC, createdAt DESC")
    fun getAllItemsForProfile(profileId: Long): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE profileId = :profileId")
    suspend fun getItemsForProfileList(profileId: Long): List<ShoppingItemEntity>

    @Query("SELECT * FROM shopping_items")
    suspend fun getAllItemsList(): List<ShoppingItemEntity>

    @Query("SELECT * FROM shopping_items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: Long): ShoppingItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ShoppingItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ShoppingItemEntity>)

    @Update
    suspend fun updateItem(item: ShoppingItemEntity)

    @Query("DELETE FROM shopping_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM shopping_items WHERE listId = :listId")
    suspend fun deleteItemsForList(listId: Long)

    @Query("DELETE FROM shopping_items WHERE profileId = :profileId")
    suspend fun deleteItemsForProfile(profileId: Long)

    @Query("DELETE FROM shopping_items")
    suspend fun clearAllItems()
}

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions WHERE profileId = :profileId ORDER BY startedAtEpochMs DESC")
    fun getSessionsForProfile(profileId: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE profileId = :profileId AND dateIso = :dateIso ORDER BY startedAtEpochMs DESC")
    suspend fun getSessionsForDate(profileId: Long, dateIso: String): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE profileId = :profileId")
    suspend fun getSessionsForProfileList(profileId: Long): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions")
    suspend fun getAllSessionsList(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<FocusSessionEntity>)

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query("DELETE FROM focus_sessions WHERE profileId = :profileId")
    suspend fun deleteSessionsForProfile(profileId: Long)

    @Query("UPDATE focus_sessions SET obsessionId = NULL WHERE obsessionId = :obsessionId")
    suspend fun clearObsessionReference(obsessionId: Long)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAllSessions()
}

@Dao
interface StreakFreezeDao {
    @Query("SELECT * FROM streak_freeze_transactions WHERE profileId = :profileId ORDER BY timestamp DESC")
    fun getTransactionsForProfile(profileId: Long): Flow<List<StreakFreezeTransactionEntity>>

    @Query("SELECT * FROM streak_freeze_transactions WHERE eventKey = :eventKey LIMIT 1")
    suspend fun getByEventKey(eventKey: String): StreakFreezeTransactionEntity?

    @Query("SELECT * FROM streak_freeze_transactions")
    suspend fun getAllTransactionsList(): List<StreakFreezeTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransaction(tx: StreakFreezeTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(list: List<StreakFreezeTransactionEntity>)

    @Query("DELETE FROM streak_freeze_transactions WHERE profileId = :profileId")
    suspend fun deleteTransactionsForProfile(profileId: Long)

    @Query("DELETE FROM streak_freeze_transactions")
    suspend fun clearAllTransactions()
}

@Dao
interface MobileRechargeDao {
    @Query("SELECT * FROM mobile_recharges WHERE profileId = :profileId ORDER BY expiryDateIso ASC")
    fun getRechargesForProfile(profileId: Long): Flow<List<MobileRechargeEntity>>

    @Query("SELECT * FROM mobile_recharges WHERE profileId = :profileId")
    suspend fun getRechargesForProfileList(profileId: Long): List<MobileRechargeEntity>

    @Query("SELECT * FROM mobile_recharges")
    suspend fun getAllRechargesList(): List<MobileRechargeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecharge(recharge: MobileRechargeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecharges(list: List<MobileRechargeEntity>)

    @Update
    suspend fun updateRecharge(recharge: MobileRechargeEntity)

    @Query("DELETE FROM mobile_recharges WHERE id = :id")
    suspend fun deleteRechargeById(id: Long)

    @Query("DELETE FROM mobile_recharges WHERE profileId = :profileId")
    suspend fun deleteRechargesForProfile(profileId: Long)

    @Query("DELETE FROM mobile_recharges")
    suspend fun clearAllRecharges()
}

@Dao
interface SleepLogDao {
    @Query("SELECT * FROM sleep_logs WHERE profileId = :profileId ORDER BY dateIso DESC, createdAt DESC")
    fun getSleepLogsForProfile(profileId: Long): Flow<List<SleepLogEntity>>

    @Query("SELECT * FROM sleep_logs WHERE profileId = :profileId")
    suspend fun getSleepLogsForProfileList(profileId: Long): List<SleepLogEntity>

    @Query("SELECT * FROM sleep_logs")
    suspend fun getAllSleepLogsList(): List<SleepLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepLog(log: SleepLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepLogs(list: List<SleepLogEntity>)

    @Update
    suspend fun updateSleepLog(log: SleepLogEntity)

    @Query("DELETE FROM sleep_logs WHERE id = :id")
    suspend fun deleteSleepLogById(id: Long)

    @Query("DELETE FROM sleep_logs WHERE profileId = :profileId")
    suspend fun deleteSleepLogsForProfile(profileId: Long)

    @Query("DELETE FROM sleep_logs")
    suspend fun clearAllSleepLogs()
}

@Dao
interface CalculatorHistoryDao {
    @Query("SELECT * FROM calculator_history WHERE profileId = :profileId ORDER BY timestamp DESC LIMIT 100")
    fun getHistoryForProfile(profileId: Long): Flow<List<CalculatorHistoryEntity>>

    @Query("SELECT * FROM calculator_history")
    suspend fun getAllHistoryList(): List<CalculatorHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: CalculatorHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryList(list: List<CalculatorHistoryEntity>)

    @Query("DELETE FROM calculator_history WHERE id = :id")
    suspend fun deleteHistoryById(id: Long)

    @Query("DELETE FROM calculator_history WHERE profileId = :profileId")
    suspend fun deleteHistoryForProfile(profileId: Long)

    @Query("DELETE FROM calculator_history")
    suspend fun clearAllHistory()
}
