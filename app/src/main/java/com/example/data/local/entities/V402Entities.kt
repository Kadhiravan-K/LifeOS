package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// =========================================================================
// 1. Saved / Pinned Custom Task Filters (AND/OR multi-condition builder)
// =========================================================================
@Entity(
    tableName = "saved_task_filters",
    indices = [Index("profileId")]
)
data class SavedTaskFilterEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val name: String,
    val logicOperator: String = "AND", // "AND" or "OR"
    val conditionsJson: String = "[]", // JSON array of FilterCondition
    val sortMode: String = "DUE_DATE", // "DUE_DATE", "PRIORITY", "TITLE", "MANUAL"
    val groupMode: String = "NONE", // "NONE", "PROJECT", "TAG", "DATE"
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

// =========================================================================
// 2. Shopping List & Purchase Planner
// =========================================================================
@Entity(
    tableName = "shopping_lists",
    indices = [Index("profileId")]
)
data class ShoppingListEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val name: String,
    val description: String = "",
    val budgetLimit: Double? = null,
    val currency: String = "₹",
    val isArchived: Boolean = false,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "shopping_items",
    indices = [
        Index("profileId"),
        Index("listId"),
        Index("isPurchased"),
        Index("priority")
    ]
)
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val listId: Long,
    val name: String,
    val description: String = "",
    val category: String = "GROCERIES", // GROCERIES, HOUSEHOLD, ELECTRONICS, CLOTHING, PERSONAL_CARE, MEDICINE, CUSTOM
    val customCategory: String = "",
    val priority: String = "MEDIUM", // URGENT, HIGH, MEDIUM, LOW
    val quantity: Double = 1.0,
    val purchasedQuantity: Double = 0.0,
    val unit: String = "PIECES", // PIECES, KG, GRAMS, LITRES, ML, PACKS, BOXES, CUSTOM
    val customUnit: String = "",
    val estimatedUnitPrice: Double = 0.0,
    val actualUnitPrice: Double? = null,
    val isPurchased: Boolean = false,
    val purchasedAt: Long? = null,
    val store: String = "",
    val notes: String = "",
    val targetDateIso: String? = null,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// =========================================================================
// 3. Focus Timer Sessions (Pomodoro & Stopwatch)
// =========================================================================
@Entity(
    tableName = "focus_sessions",
    indices = [
        Index("profileId"),
        Index("linkedTaskId"),
        Index("linkedHabitId"),
        Index("obsessionId"),
        Index("startedAtEpochMs")
    ]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val mode: String = "POMODORO", // POMODORO, SHORT_BREAK, LONG_BREAK, STOPWATCH
    val linkedTaskId: Long? = null,
    val linkedHabitId: Long? = null,
    val obsessionId: Long? = null, // Optional link to ObsessionProfileEntity
    val label: String = "",
    val plannedDurationSeconds: Int = 1500, // 25m default
    val actualFocusedSeconds: Int = 0,
    val strictMode: Boolean = false,
    val status: String = "COMPLETED", // COMPLETED, CANCELLED, INTERRUPTED
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val dateIso: String
)

// =========================================================================
// 4. Gamification Streak Freeze Transaction History
// =========================================================================
@Entity(
    tableName = "streak_freeze_transactions",
    indices = [
        Index("profileId"),
        Index("timestamp"),
        Index(value = ["eventKey"], unique = true)
    ]
)
data class StreakFreezeTransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val eventKey: String, // Unique idempotency key
    val delta: Int, // +1 earned/purchased, -1 consumed
    val reason: String,
    val dateIso: String,
    val timestamp: Long = System.currentTimeMillis()
)

// =========================================================================
// 5. Mobile Recharge Tracker
// =========================================================================
@Entity(
    tableName = "mobile_recharges",
    indices = [Index("profileId"), Index("expiryDateIso")]
)
data class MobileRechargeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val operatorName: String,
    val simLabel: String = "SIM 1",
    val phoneNumber: String? = null,
    val amount: Double = 0.0,
    val currency: String = "₹",
    val rechargeDateIso: String,
    val validityDays: Int = 28, // 28, 56, 84, 365, or custom
    val expiryDateIso: String,
    val dataQuota: String = "",
    val voiceDetails: String = "Unlimited",
    val smsDetails: String = "100/day",
    val reminderDaysBefore: Int = 3,
    val isActive: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// =========================================================================
// 6. Sleep Tracker (Manual + Optional Consent-Gated Estimation Source)
// =========================================================================
@Entity(
    tableName = "sleep_logs",
    indices = [
        Index("profileId"),
        Index("dateIso"),
        Index(value = ["profileId", "dateIso"], unique = true)
    ]
)
data class SleepLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val dateIso: String, // Wake-up date
    val bedTimeIso: String, // "HH:mm"
    val wakeTimeIso: String, // "HH:mm"
    val durationMinutes: Int,
    val qualityRating: Int = 3, // 1..5
    val notes: String = "",
    val tagsJson: String = "[]",
    val source: String = "MANUAL", // "MANUAL", "USAGE_ESTIMATE_CONFIRMED", "HEALTH_CONNECT"
    val isEstimateConfirmed: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// =========================================================================
// 7. Offline Multi-Mode Calculator History
// =========================================================================
@Entity(
    tableName = "calculator_history",
    indices = [Index("profileId"), Index("timestamp")]
)
data class CalculatorHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val mode: String = "STANDARD", // STANDARD, SCIENTIFIC, AGE, DATE_DIFF, DATE_ADD, DURATION
    val expression: String,
    val result: String,
    val timestamp: Long = System.currentTimeMillis()
)
