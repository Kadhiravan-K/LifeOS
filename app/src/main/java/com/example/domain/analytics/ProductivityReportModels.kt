package com.example.domain.analytics

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

enum class ReportFrequency(val displayName: String, val icon: String) {
    DAILY("Daily", "☀️"),
    WEEKLY("Weekly", "📅"),
    MONTHLY("Monthly", "🗓️"),
    QUARTERLY("Quarterly", "🎯"),
    YEARLY("Yearly", "🌟");

    companion object {
        fun fromString(value: String?): ReportFrequency {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: DAILY
        }

        fun defaultDeliveryTime(frequency: ReportFrequency): String {
            return when (frequency) {
                DAILY, WEEKLY -> "20:00"
                MONTHLY, QUARTERLY, YEARLY -> "09:00"
            }
        }
    }
}

data class ReportScheduleConfig(
    val id: Long = 0,
    val profileId: Long = 1L,
    val frequency: ReportFrequency,
    val isEnabled: Boolean = false,
    val deliveryTime: String = ReportFrequency.defaultDeliveryTime(frequency),
    val weeklyDayOfWeek: Int = DayOfWeek.SUNDAY.value, // 1 (Mon) .. 7 (Sun)
    val monthlyDayOfMonth: Int = 1, // 1 .. 31
    val quarterStartMonth: Int = Month.JANUARY.value, // 1..12 (default 1 => Jan/Apr/Jul/Oct)
    val yearStartMonth: Int = Month.JANUARY.value, // 1..12 (default 1 => Jan..Dec)
    val retentionDays: Int? = 90, // null => Indefinite (never auto-expires)
    val lastGeneratedPeriodKey: String? = null,
    val lastNotifiedPeriodKey: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun defaultsForProfile(profileId: Long): List<ReportScheduleConfig> {
            return ReportFrequency.entries.map { freq ->
                ReportScheduleConfig(
                    profileId = profileId,
                    frequency = freq,
                    isEnabled = false,
                    deliveryTime = ReportFrequency.defaultDeliveryTime(freq),
                    weeklyDayOfWeek = DayOfWeek.SUNDAY.value,
                    monthlyDayOfMonth = 1,
                    quarterStartMonth = Month.JANUARY.value,
                    yearStartMonth = Month.JANUARY.value,
                    retentionDays = if (freq == ReportFrequency.YEARLY) null else 90
                )
            }
        }
    }
}

data class ReportPeriodWindow(
    val frequency: ReportFrequency,
    val periodKey: String,
    val periodLabel: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val previousStartDate: LocalDate,
    val previousEndDate: LocalDate
) {
    val startIso: String get() = startDate.toString()
    val endIso: String get() = endDate.toString()
}

data class ProjectProgressSummary(
    val projectId: Long,
    val projectName: String,
    val projectEmoji: String,
    val completedTasks: Int,
    val totalTasks: Int,
    val completionPercent: Int
)

data class GeneratedProductivityReport(
    val id: Long = 0,
    val profileId: Long = 1L,
    val frequency: ReportFrequency,
    val periodKey: String,
    val periodLabel: String,
    val startDateIso: String,
    val endDateIso: String,
    val title: String,
    val summaryText: String,
    val overallScorePercent: Int,
    val tasksCompleted: Int,
    val tasksTotal: Int,
    val tasksRemaining: Int,
    val incompleteTaskTitles: List<String> = emptyList(),
    val habitCompletions: Int,
    val habitPossible: Int,
    val habitConsistencyPercent: Int,
    val milestonesAchieved: Int = 0,
    val milestonesTotal: Int = 0,
    val plansCompleted: Int = 0,
    val plansTotal: Int = 0,
    val longestHabitStreak: Int = 0,
    val waterCurrentMl: Int = 0,
    val waterGoalMl: Int = 0,
    val trendDeltaPercent: Int? = null,
    val projectSummaries: List<ProjectProgressSummary> = emptyList(),
    val highlights: List<String> = emptyList(),
    val hasData: Boolean = false,
    val isRead: Boolean = false,
    val generatedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null
)

fun DayOfWeek.shortLabel(): String = getDisplayName(TextStyle.SHORT, Locale.US)

fun Month.shortLabel(): String = getDisplayName(TextStyle.SHORT, Locale.US)
