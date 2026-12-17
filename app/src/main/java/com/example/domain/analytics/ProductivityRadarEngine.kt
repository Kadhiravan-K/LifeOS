package com.example.domain.analytics

import com.example.domain.model.HabitItem
import com.example.domain.model.PlanItem
import com.example.domain.model.PlanStatus
import com.example.domain.model.RecurrenceType
import com.example.domain.model.TaskItem
import com.example.domain.recurrence.RecurrenceEngine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * Pure, deterministic calculation engine for the LifeOS 5-Axis Productivity Radar Chart.
 * Computes scores across:
 * 1. Focus (Tasks)
 * 2. Consistency (Habits)
 * 3. Wellness (Hydration & Health)
 * 4. Vision (Planning & Milestones)
 * 5. Discipline (Streaks & Discipline)
 *
 * Supports multi-period evaluation: Daily, Weekly, Monthly, and Yearly.
 * Strictly eliminates all synthetic demo values, neutral 50-80% mocks, and fabricated data.
 */
object ProductivityRadarEngine {

    fun calculate(
        tasks: List<TaskItem>,
        habits: List<HabitItem>,
        waterCurrentMl: Int,
        waterGoalMl: Int,
        plans: List<PlanItem> = emptyList(),
        currentStreak: Int = 0,
        period: ProductivityPeriod = ProductivityPeriod.DAILY,
        todayIso: String = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
    ): ProductivityRadarData {
        val today = try {
            LocalDate.parse(todayIso, DateTimeFormatter.ISO_DATE)
        } catch (_: Exception) {
            LocalDate.now()
        }

        // Determine date range for period
        val periodStartDate = when (period) {
            ProductivityPeriod.DAILY -> today
            ProductivityPeriod.WEEKLY -> today.minusDays(6)
            ProductivityPeriod.MONTHLY -> today.minusDays(29)
            ProductivityPeriod.YEARLY -> today.minusDays(364)
        }
        val periodStartDateIso = periodStartDate.format(DateTimeFormatter.ISO_DATE)

        // 1. Focus (Tasks) — exclude archived tasks; evaluate real scheduled & recurring occurrences in period
        val activeTasks = tasks.filter { !it.isArchived }
        var totalTasks = 0
        var completedTasks = 0
        when (period) {
            ProductivityPeriod.DAILY -> {
                val scheduledToday = activeTasks.filter { RecurrenceEngine.isTaskScheduledOnDate(it, todayIso) }
                totalTasks = scheduledToday.size
                completedTasks = scheduledToday.count {
                    RecurrenceEngine.isCompletedOnDate(it, todayIso) ||
                        it.isCompletedForDate ||
                        (it.recurrenceType == RecurrenceType.NONE && it.isOneTimeCompleted)
                }
            }
            ProductivityPeriod.WEEKLY, ProductivityPeriod.MONTHLY, ProductivityPeriod.YEARLY -> {
                val periodDates = buildList {
                    var cursor = periodStartDate
                    while (!cursor.isAfter(today)) {
                        add(cursor.format(DateTimeFormatter.ISO_DATE))
                        cursor = cursor.plusDays(1)
                    }
                }
                val oneTimeInRange = activeTasks.filter { task ->
                    task.recurrenceType == RecurrenceType.NONE &&
                        task.dueDateIso.isNotBlank() &&
                        task.dueDateIso in periodStartDateIso..todayIso
                }
                totalTasks += oneTimeInRange.size
                completedTasks += oneTimeInRange.count {
                    it.isOneTimeCompleted ||
                        it.isCompletedForDate ||
                        it.completedDates.any { d -> d in periodStartDateIso..todayIso }
                }
                val recurringTasks = activeTasks.filter { it.recurrenceType != RecurrenceType.NONE }
                recurringTasks.forEach { task ->
                    periodDates.forEach { dateIso ->
                        if (RecurrenceEngine.isTaskScheduledOnDate(task, dateIso)) {
                            totalTasks++
                            if (RecurrenceEngine.isCompletedOnDate(task, dateIso)) {
                                completedTasks++
                            }
                        }
                    }
                }
            }
        }
        val taskHasData = totalTasks > 0
        val taskScore = when {
            totalTasks == 0 -> 0
            else -> ((completedTasks.toFloat() / totalTasks.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        }
        val taskSummary = when {
            totalTasks == 0 -> "0 tasks scheduled for ${period.displayName.lowercase()}"
            else -> "$completedTasks of $totalTasks tasks completed"
        }
        val taskScoreModel = RadarDimensionScore(
            dimension = RadarDimension.TASKS,
            scorePercent = taskScore,
            rawValue = "$completedTasks done",
            targetValue = "$totalTasks total",
            statusSummary = taskSummary,
            hasData = taskHasData
        )

        // 2. Consistency (Habits)
        val totalHabits = habits.size
        val habitScore: Int
        val habitRaw: String
        val habitTarget: String
        val habitSummary: String
        val habitHasData = totalHabits > 0

        when (period) {
            ProductivityPeriod.DAILY -> {
                val completedToday = habits.count { it.isCompletedToday || todayIso in it.completedDates }
                habitScore = when {
                    totalHabits == 0 -> 0
                    else -> ((completedToday.toFloat() / totalHabits.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                }
                habitRaw = "$completedToday checked"
                habitTarget = "$totalHabits active"
                habitSummary = if (totalHabits == 0) "No active habits" else "$completedToday of $totalHabits habits built"
            }
            ProductivityPeriod.WEEKLY -> {
                if (totalHabits == 0) {
                    habitScore = 0
                    habitRaw = "0 checked"
                    habitTarget = "0 habits"
                    habitSummary = "No active habits configured"
                } else {
                    val past7Dates = (0..6).map { today.minusDays(it.toLong()).format(DateTimeFormatter.ISO_DATE) }.toSet()
                    val totalPossibleLogs = totalHabits * 7
                    val actualCompletedLogs = habits.sumOf { h -> h.completedDates.count { it in past7Dates } }
                    habitScore = if (totalPossibleLogs > 0) {
                        ((actualCompletedLogs.toFloat() / totalPossibleLogs.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                    } else 0
                    habitRaw = "$actualCompletedLogs logs"
                    habitTarget = "$totalPossibleLogs possible"
                    habitSummary = "$actualCompletedLogs completions across 7 days"
                }
            }
            ProductivityPeriod.MONTHLY -> {
                if (totalHabits == 0) {
                    habitScore = 0
                    habitRaw = "0 checked"
                    habitTarget = "0 habits"
                    habitSummary = "No active habits configured"
                } else {
                    val past30Dates = (0..29).map { today.minusDays(it.toLong()).format(DateTimeFormatter.ISO_DATE) }.toSet()
                    val totalPossibleLogs = totalHabits * 30
                    val actualCompletedLogs = habits.sumOf { h -> h.completedDates.count { it in past30Dates } }
                    habitScore = if (totalPossibleLogs > 0) {
                        ((actualCompletedLogs.toFloat() / totalPossibleLogs.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                    } else 0
                    habitRaw = "$actualCompletedLogs logs"
                    habitTarget = "$totalPossibleLogs possible"
                    habitSummary = "$actualCompletedLogs completions across 30 days"
                }
            }
            ProductivityPeriod.YEARLY -> {
                if (totalHabits == 0) {
                    habitScore = 0
                    habitRaw = "0 checked"
                    habitTarget = "0 habits"
                    habitSummary = "No active habits configured"
                } else {
                    var totalPossibleLogs = 0
                    var actualCompletedLogs = 0
                    habits.forEach { habit ->
                        val createdDate = try {
                            if (habit.createdAt > 0L) {
                                Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
                            } else today
                        } catch (_: Exception) {
                            today
                        }
                        val earliestLogDate = habit.completedDates.mapNotNull {
                            try { LocalDate.parse(it, DateTimeFormatter.ISO_DATE) } catch (_: Exception) { null }
                        }.minOrNull()
                        val effectiveOrigin = listOfNotNull(createdDate, earliestLogDate).minOrNull() ?: today
                        val windowStart = maxOf(periodStartDate, minOf(effectiveOrigin, today))
                        val activeDays = (ChronoUnit.DAYS.between(windowStart, today).toInt() + 1).coerceIn(1, 365)
                        totalPossibleLogs += activeDays
                        actualCompletedLogs += habit.completedDates.count { dateStr ->
                            dateStr in periodStartDateIso..todayIso
                        }
                    }
                    habitScore = if (totalPossibleLogs > 0) {
                        ((actualCompletedLogs.toFloat() / totalPossibleLogs.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                    } else 0
                    habitRaw = "$actualCompletedLogs logs"
                    habitTarget = "$totalPossibleLogs active days"
                    habitSummary = "$actualCompletedLogs completions across active year"
                }
            }
        }

        val habitScoreModel = RadarDimensionScore(
            dimension = RadarDimension.HABITS,
            scorePercent = habitScore,
            rawValue = habitRaw,
            targetValue = habitTarget,
            statusSummary = habitSummary,
            hasData = habitHasData
        )

        // 3. Wellness (Hydration & Physical Vitality)
        val safeWaterGoal = if (waterGoalMl > 0) waterGoalMl else 2000
        val wellnessHasData = waterCurrentMl > 0
        val waterScore = if (waterCurrentMl > 0) {
            ((waterCurrentMl.toFloat() / safeWaterGoal.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else 0

        val wellnessScoreModel = RadarDimensionScore(
            dimension = RadarDimension.WELLNESS,
            scorePercent = waterScore,
            rawValue = "${waterCurrentMl}ml",
            targetValue = "${safeWaterGoal}ml",
            statusSummary = if (wellnessHasData) "${waterCurrentMl}ml / ${safeWaterGoal}ml water logged" else "No hydration logged",
            hasData = wellnessHasData
        )

        // 4. Vision (Planning & Milestones)
        val totalMilestones = plans.sumOf { it.milestones.size }
        val completedMilestones = plans.sumOf { it.milestones.count { m -> m.isCompleted } }
        val planningHasData = plans.isNotEmpty()
        val planningScore = when {
            plans.isEmpty() -> 0
            totalMilestones == 0 -> {
                val avgPlanProgress = plans.map { p ->
                    if (p.status == PlanStatus.COMPLETED) 1f else p.progressFraction.coerceIn(0f, 1f)
                }.average()
                (avgPlanProgress * 100.0).roundToInt().coerceIn(0, 100)
            }
            else -> ((completedMilestones.toFloat() / totalMilestones.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        }
        val planningScoreModel = RadarDimensionScore(
            dimension = RadarDimension.PLANNING,
            scorePercent = planningScore,
            rawValue = if (totalMilestones > 0) "$completedMilestones milestones" else "${plans.size} plans",
            targetValue = if (totalMilestones > 0) "$totalMilestones total" else "${plans.size} total",
            statusSummary = when {
                plans.isEmpty() -> "No active strategic plans"
                totalMilestones == 0 -> "${plans.size} active strategic plans"
                else -> "$completedMilestones of $totalMilestones milestones reached"
            },
            hasData = planningHasData
        )

        // 5. Discipline (Streak momentum)
        val streakTarget = when (period) {
            ProductivityPeriod.DAILY, ProductivityPeriod.WEEKLY -> 7
            ProductivityPeriod.MONTHLY -> 30
            ProductivityPeriod.YEARLY -> 100
        }
        val disciplineHasData = currentStreak > 0
        val streakRatio = (currentStreak.toFloat() / streakTarget.toFloat()).coerceIn(0f, 1f)
        val disciplineScore = when {
            currentStreak <= 0 -> 0
            currentStreak >= streakTarget -> 100
            else -> (streakRatio * 100f).roundToInt().coerceIn(0, 100)
        }
        val disciplineScoreModel = RadarDimensionScore(
            dimension = RadarDimension.DISCIPLINE,
            scorePercent = disciplineScore,
            rawValue = "$currentStreak days",
            targetValue = "$streakTarget days",
            statusSummary = if (currentStreak > 0) "$currentStreak day streak ongoing" else "No active streak",
            hasData = disciplineHasData
        )

        val dimensionScores = listOf(
            taskScoreModel,
            habitScoreModel,
            wellnessScoreModel,
            planningScoreModel,
            disciplineScoreModel
        )

        // Real evaluation: check if user has ANY actual records in this period
        val hasAnyData = taskHasData || habitHasData || wellnessHasData || planningHasData || disciplineHasData

        val overallPercent = if (!hasAnyData) {
            0
        } else {
            val activeScores = dimensionScores.map { it.scorePercent }
            (activeScores.average()).roundToInt().coerceIn(0, 100)
        }

        val (tierName, tierEmoji) = when {
            !hasAnyData -> "No Activity Recorded" to "📊"
            overallPercent >= 90 -> "Mastery & Peak Flow" to "⚡"
            overallPercent >= 75 -> "Optimal Productivity" to "🚀"
            overallPercent >= 60 -> "Consistent Flow" to "🌱"
            overallPercent >= 40 -> "Building Momentum" to "🔨"
            overallPercent > 0 -> "Getting Started" to "🌱"
            else -> "No Activity Recorded" to "📊"
        }

        // Actionable guidance tip
        val guidanceTip = if (!hasAnyData) {
            "No productivity records found for ${period.displayName.lowercase()}. Complete focus tasks, track habits, or log hydration to build your productivity radar."
        } else {
            val lowestDim = dimensionScores.minByOrNull { it.scorePercent }
            when (lowestDim?.dimension) {
                RadarDimension.WELLNESS -> "Hydration is trailing your focus score. A quick glass of water boosts both wellness and cognitive performance!"
                RadarDimension.TASKS -> "Daily focus tasks need attention today. Tackle your top priority task first!"
                RadarDimension.HABITS -> "Habit consistency has room to grow. Complete a quick routine now!"
                RadarDimension.PLANNING -> "Add milestones to your strategic plans to boost your vision horizon!"
                RadarDimension.DISCIPLINE -> "Build your daily streak consistency to elevate your discipline rating!"
                else -> if (overallPercent >= 85) "Phenomenal balance across all 5 dimensions. Keep maintaining your peak flow!" else "Steady progress across all pillars."
            }
        }

        return ProductivityRadarData(
            overallScorePercent = overallPercent,
            ratingTier = tierName,
            ratingTierEmoji = tierEmoji,
            dimensions = dimensionScores,
            calculatedAtIso = todayIso,
            period = period,
            hasSufficientData = hasAnyData,
            guidanceTip = guidanceTip
        )
    }
}
