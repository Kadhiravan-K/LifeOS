package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * LifeOS Obsession Mode — Primary objective / challenge profile.
 * Strictly profile-isolated and offline-first. Links to canonical Task/Habit/Focus records
 * rather than duplicating them.
 */
@Entity(
    tableName = "obsession_profiles",
    indices = [
        Index("profileId"),
        Index("status"),
        Index(value = ["profileId", "isPrimary"])
    ]
)
data class ObsessionProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val title: String,
    val description: String = "",
    val category: String = "CAREER", // CAREER, CODING, STUDY, FITNESS, BUSINESS, READING, CREATIVITY, SKILL, CUSTOM
    val motivation: String = "",
    val emoji: String = "🎯",
    val accentColorHex: Long = 0xFF6366F1,
    val startDateIso: String,
    val targetDateIso: String,
    val durationDays: Int = 30, // 7, 21, 30, 60, 90, or custom
    val isPrimary: Boolean = false,
    val status: String = "ACTIVE", // ACTIVE, PAUSED, COMPLETED, ARCHIVED
    val dailyFocusTargetMinutes: Int = 60,
    val weeklyFocusTargetMinutes: Int = 360,
    val maxDailyFocusWarningMinutes: Int = 240, // Recovery & Balance Guard threshold (4h default)
    val sleepTargetMinutes: Int = 420, // 7h default reference for recovery observation
    val pausedAtEpochMs: Long? = null,
    val totalPausedDays: Int = 0,
    val completedAtEpochMs: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Links an [ObsessionProfileEntity] to an existing canonical Task or Habit record.
 * NEVER duplicates the underlying TaskEntity or HabitEntity.
 */
@Entity(
    tableName = "obsession_commitments",
    foreignKeys = [
        ForeignKey(
            entity = ObsessionProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["obsessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("profileId"),
        Index("obsessionId"),
        Index("linkedEntityId"),
        Index(value = ["profileId", "obsessionId", "entityType", "linkedEntityId"], unique = true)
    ]
)
data class ObsessionCommitmentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val obsessionId: Long,
    val entityType: String, // "TASK" or "HABIT"
    val linkedEntityId: Long,
    val isNonNegotiable: Boolean = true,
    val scheduleType: String = "DAILY", // DAILY, SELECTED_DAYS, CUSTOM
    val scheduleDaysCsv: String = "", // e.g. "MONDAY,WEDNESDAY,FRIDAY"
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Concrete milestone belonging to an [ObsessionProfileEntity] with an optional deadline.
 */
@Entity(
    tableName = "obsession_milestones",
    foreignKeys = [
        ForeignKey(
            entity = ObsessionProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["obsessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("profileId"),
        Index("obsessionId"),
        Index("targetDateIso")
    ]
)
data class ObsessionMilestoneEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val obsessionId: Long,
    val title: String,
    val notes: String = "",
    val targetDateIso: String? = null,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
