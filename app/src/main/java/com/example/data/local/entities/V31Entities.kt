package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Supports running multiple parallel challenges per profile (e.g., 75-Day + 21-Day + custom dates)
 * without breaking the legacy [ChallengeEntity] (which uses id = profileId).
 */
@Entity(
    tableName = "custom_challenges",
    indices = [Index("profileId"), Index("status")]
)
data class CustomChallengeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val title: String,
    val emoji: String = "🔥",
    val startDateIso: String,
    val targetDays: Int = 21,
    val status: String = "ACTIVE", // ACTIVE, PAUSED, COMPLETED, ARCHIVED
    val rulesJson: String = "[]", // JSON array of rule strings
    val dailyLogsJson: String = "{}", // JSON map "YYYY-MM-DD" -> completed rule indices JSON array
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Obsession Mode — Record Breaker precision stopwatch (e.g. plank, running, breath hold).
 * Optionally links to a canonical Task, Habit, or Challenge.
 * Supports both manual controls and on-device voice commands ("start", "pause", "stop", "lap", "reset").
 */
@Entity(
    tableName = "record_breakers",
    indices = [Index("profileId"), Index("linkedEntityId")]
)
data class RecordBreakerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val name: String,
    val emoji: String = "⏱️",
    val bestDurationMs: Long = 0L,
    val lastDurationMs: Long = 0L,
    val totalAttempts: Int = 0,
    val historyJson: String = "[]", // JSON array of {"dateIso":"...","durationMs":...,"laps":[...]}
    val linkedEntityType: String? = null, // "TASK", "HABIT", "CHALLENGE", or null
    val linkedEntityId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
