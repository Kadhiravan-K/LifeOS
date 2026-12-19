package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * ProfileSurveyEntity stores optional, skippable onboarding and profile survey responses.
 * Requirement #19: All answers are strictly local, profile-scoped, and private.
 */
@Entity(
    tableName = "profile_surveys",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("profileId")
    ]
)
data class ProfileSurveyEntity(
    @PrimaryKey
    val profileId: Long,
    val displayName: String? = null,
    val gender: String? = null,
    val sleepingTime: String? = null,
    val dailyWaterGoalMl: Int? = null,
    val discoverySource: String? = null,
    val discoverySocialPlatform: String? = null,
    val discoveryOtherDetail: String? = null,
    val isCompleted: Boolean = false,
    val isSkipped: Boolean = false,
    val completedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val MAX_NAME_LENGTH = 50
        const val MAX_DETAIL_LENGTH = 100
        const val MIN_WATER_GOAL_ML = 500
        const val MAX_WATER_GOAL_ML = 6000
        const val DEFAULT_SLEEP_PICKER_TIME = "22:30"

        sealed interface WaterGoalValidation {
            data object OptionalBlank : WaterGoalValidation
            data class Valid(val ml: Int) : WaterGoalValidation
            data class Invalid(val errorMessage: String) : WaterGoalValidation
        }

        /**
         * Validates optional daily hydration target input in mL.
         * Blank input is allowed (optional, no universal target imposed).
         * Non-blank input must parse as a positive integer within [MIN_WATER_GOAL_ML..MAX_WATER_GOAL_ML].
         */
        fun validateWaterGoalInput(rawInput: String): WaterGoalValidation {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return WaterGoalValidation.OptionalBlank
            val parsed = trimmed.toIntOrNull()
                ?: return WaterGoalValidation.Invalid(
                    "Enter a whole number between $MIN_WATER_GOAL_ML and $MAX_WATER_GOAL_ML mL"
                )
            if (parsed <= 0 || parsed !in MIN_WATER_GOAL_ML..MAX_WATER_GOAL_ML) {
                return WaterGoalValidation.Invalid(
                    "Enter a positive target between $MIN_WATER_GOAL_ML and $MAX_WATER_GOAL_ML mL"
                )
            }
            return WaterGoalValidation.Valid(parsed)
        }

        /**
         * Normalizes optional sleep time to locale-independent 24-hour "HH:mm" format.
         * Returns null when blank or invalid.
         */
        fun normalizeSleepTime(rawTime: String?): String? {
            if (rawTime.isNullOrBlank()) return null
            val parts = rawTime.trim().split(":")
            if (parts.size != 2) return null
            val hour = parts[0].toIntOrNull() ?: return null
            val minute = parts[1].toIntOrNull() ?: return null
            if (hour !in 0..23 || minute !in 0..59) return null
            return String.format(java.util.Locale.ROOT, "%02d:%02d", hour, minute)
        }

        val GENDER_OPTIONS = listOf(
            "Prefer not to say",
            "Female",
            "Male",
            "Non-binary",
            "Self-describe"
        )

        val DISCOVERY_SOURCES = listOf(
            "Social Media",
            "GitHub",
            "Google Search",
            "Friends / Word of mouth",
            "Other"
        )

        val SOCIAL_PLATFORMS = listOf(
            "Facebook",
            "Instagram",
            "Reddit",
            "Slack",
            "YouTube",
            "Other"
        )
    }
}
