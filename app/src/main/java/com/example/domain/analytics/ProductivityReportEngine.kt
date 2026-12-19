package com.example.domain.analytics

import com.example.domain.model.HabitItem
import com.example.domain.model.LifeMilestone
import com.example.domain.model.LifeMilestoneStatus
import com.example.domain.model.PlanItem
import com.example.domain.model.PlanStatus
import com.example.domain.model.ProjectItem
import com.example.domain.model.RecurrenceType
import com.example.domain.model.TaskItem
import com.example.domain.recurrence.RecurrenceEngine
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/**
 * Pure, deterministic Scheduled Productivity Report Engine (Issue 18).
 *
 * Computes exact date boundaries across Daily, Weekly, Monthly, Quarterly, and Yearly periods
 * (supporting leap years, custom month/quarter/year boundaries, timezones, and DST transitions),
 * and aggregates reports exclusively from actual persisted user records without synthetic mocks.
 */
object ProductivityReportEngine {

    private data class PeriodMetrics(
        val tasksCompleted: Int,
        val tasksTotal: Int,
        val tasksRemaining: Int,
        val incompleteTaskTitles: List<String>,
        val habitCompletions: Int,
        val habitPossible: Int,
        val habitConsistencyPercent: Int,
        val waterCurrentMl: Int,
        val waterGoalMl: Int,
        val plansCompleted: Int,
        val plansTotal: Int,
        val milestonesAchieved: Int,
        val milestonesTotal: Int,
        val longestStreak: Int,
        val projectSummaries: List<ProjectProgressSummary>,
        val radarScorePercent: Int,
        val hasAnyData: Boolean
    )

    fun parseDeliveryTime(time: String?): LocalTime {
        val parts = (time ?: "").trim().split(":")
        if (parts.size != 2) return LocalTime.of(20, 0)
        val h = parts[0].toIntOrNull()?.coerceIn(0, 23) ?: 20
        val m = parts[1].toIntOrNull()?.coerceIn(0, 59) ?: 0
        return LocalTime.of(h, m)
    }

    /**
     * Resolves exact calendar/custom boundaries for [frequency] around [anchorDate].
     * When [completedPeriodOnly] is true (e.g., triggered automatically at day-1 morning boundary),
     * returns the just-completed previous period if [anchorDate] starts a new period boundary.
     */
    fun resolvePeriodWindow(
        config: ReportScheduleConfig,
        anchorDate: LocalDate,
        completedPeriodOnly: Boolean = false
    ): ReportPeriodWindow {
        return when (config.frequency) {
            ReportFrequency.DAILY -> {
                val targetDay = if (completedPeriodOnly) anchorDate.minusDays(1) else anchorDate
                val prevDay = targetDay.minusDays(1)
                ReportPeriodWindow(
                    frequency = ReportFrequency.DAILY,
                    periodKey = "DAILY:$targetDay",
                    periodLabel = targetDay.toString(),
                    startDate = targetDay,
                    endDate = targetDay,
                    previousStartDate = prevDay,
                    previousEndDate = prevDay
                )
            }

            ReportFrequency.WEEKLY -> {
                val targetDow = DayOfWeek.of(config.weeklyDayOfWeek.coerceIn(1, 7))
                val weekEnd = if (completedPeriodOnly && anchorDate.dayOfWeek != targetDow) {
                    anchorDate.with(TemporalAdjusters.previous(targetDow))
                } else if (anchorDate.dayOfWeek == targetDow) {
                    anchorDate
                } else {
                    anchorDate.with(TemporalAdjusters.nextOrSame(targetDow)).let {
                        if (it.isAfter(anchorDate)) anchorDate else it
                    }
                }
                val start = weekEnd.minusDays(6)
                val prevEnd = start.minusDays(1)
                val prevStart = prevEnd.minusDays(6)
                ReportPeriodWindow(
                    frequency = ReportFrequency.WEEKLY,
                    periodKey = "WEEKLY:${start}_$weekEnd",
                    periodLabel = "$start – $weekEnd",
                    startDate = start,
                    endDate = weekEnd,
                    previousStartDate = prevStart,
                    previousEndDate = prevEnd
                )
            }

            ReportFrequency.MONTHLY -> {
                val baseYm = YearMonth.from(anchorDate)
                val targetYm = if (completedPeriodOnly && anchorDate.dayOfMonth == 1) {
                    baseYm.minusMonths(1)
                } else {
                    baseYm
                }
                val prevYm = targetYm.minusMonths(1)
                val start = targetYm.atDay(1)
                val end = targetYm.atEndOfMonth()
                ReportPeriodWindow(
                    frequency = ReportFrequency.MONTHLY,
                    periodKey = "MONTHLY:$targetYm",
                    periodLabel = "${targetYm.month.shortLabel()} ${targetYm.year}",
                    startDate = start,
                    endDate = end,
                    previousStartDate = prevYm.atDay(1),
                    previousEndDate = prevYm.atEndOfMonth()
                )
            }

            ReportFrequency.QUARTERLY -> {
                val startMonthBase = ((config.quarterStartMonth - 1).mod(3)) + 1 // 1, 2, or 3 aligns 3-month blocks
                val anchorYm = YearMonth.from(anchorDate)
                val effectiveYm = if (completedPeriodOnly && anchorDate.dayOfMonth == 1 && ((anchorDate.monthValue - startMonthBase).mod(3) == 0)) {
                    anchorYm.minusMonths(1)
                } else {
                    anchorYm
                }
                val offsetInQuarter = (effectiveYm.monthValue - startMonthBase).mod(3)
                val qStartYm = effectiveYm.minusMonths(offsetInQuarter.toLong())
                val qEndYm = qStartYm.plusMonths(2)
                val prevStartYm = qStartYm.minusMonths(3)
                val prevEndYm = qStartYm.minusMonths(1)
                val quarterNumber = ((qStartYm.monthValue - startMonthBase).mod(12) / 3) + 1
                ReportPeriodWindow(
                    frequency = ReportFrequency.QUARTERLY,
                    periodKey = "QUARTERLY:${qStartYm}_$qEndYm",
                    periodLabel = "Q$quarterNumber (${qStartYm.month.shortLabel()}–${qEndYm.month.shortLabel()} ${qEndYm.year})",
                    startDate = qStartYm.atDay(1),
                    endDate = qEndYm.atEndOfMonth(),
                    previousStartDate = prevStartYm.atDay(1),
                    previousEndDate = prevEndYm.atEndOfMonth()
                )
            }

            ReportFrequency.YEARLY -> {
                val startMonth = config.yearStartMonth.coerceIn(1, 12)
                val anchorYm = YearMonth.from(anchorDate)
                val effectiveYm = if (completedPeriodOnly && anchorDate.dayOfMonth == 1 && anchorDate.monthValue == startMonth) {
                    anchorYm.minusMonths(1)
                } else {
                    anchorYm
                }
                val offsetMonths = (effectiveYm.monthValue - startMonth).mod(12)
                val yStartYm = effectiveYm.minusMonths(offsetMonths.toLong())
                val yEndYm = yStartYm.plusMonths(11)
                val prevStartYm = yStartYm.minusMonths(12)
                val prevEndYm = yStartYm.minusMonths(1)
                val label = if (startMonth == 1) {
                    "Year ${yStartYm.year}"
                } else {
                    "${yStartYm.month.shortLabel()} ${yStartYm.year} – ${yEndYm.month.shortLabel()} ${yEndYm.year}"
                }
                ReportPeriodWindow(
                    frequency = ReportFrequency.YEARLY,
                    periodKey = "YEARLY:${yStartYm}_$yEndYm",
                    periodLabel = label,
                    startDate = yStartYm.atDay(1),
                    endDate = yEndYm.atEndOfMonth(),
                    previousStartDate = prevStartYm.atDay(1),
                    previousEndDate = prevEndYm.atEndOfMonth()
                )
            }
        }
    }

    /**
     * Computes the exact next scheduled delivery epoch millis in [zoneId], handling DST transitions,
     * leap years (e.g. Feb 29), and short-month day clamping cleanly.
     */
    fun computeNextTriggerZoned(
        config: ReportScheduleConfig,
        nowZoned: ZonedDateTime
    ): ZonedDateTime {
        val deliveryTime = parseDeliveryTime(config.deliveryTime)
        val today = nowZoned.toLocalDate()

        fun zonedAt(date: LocalDate): ZonedDateTime {
            return ZonedDateTime.of(date, deliveryTime, nowZoned.zone)
        }

        return when (config.frequency) {
            ReportFrequency.DAILY -> {
                val candidate = zonedAt(today)
                if (candidate.isAfter(nowZoned)) candidate else zonedAt(today.plusDays(1))
            }

            ReportFrequency.WEEKLY -> {
                val targetDow = DayOfWeek.of(config.weeklyDayOfWeek.coerceIn(1, 7))
                val nextDate = today.with(TemporalAdjusters.nextOrSame(targetDow))
                val candidate = zonedAt(nextDate)
                if (candidate.isAfter(nowZoned)) candidate else zonedAt(nextDate.plusWeeks(1))
            }

            ReportFrequency.MONTHLY -> {
                val desiredDay = config.monthlyDayOfMonth.coerceIn(1, 31)
                var ym = YearMonth.from(today)
                val thisMonthDate = ym.atDay(desiredDay.coerceAtMost(ym.lengthOfMonth()))
                val candidate = zonedAt(thisMonthDate)
                if (candidate.isAfter(nowZoned)) {
                    candidate
                } else {
                    ym = ym.plusMonths(1)
                    zonedAt(ym.atDay(desiredDay.coerceAtMost(ym.lengthOfMonth())))
                }
            }

            ReportFrequency.QUARTERLY -> {
                val desiredDay = config.monthlyDayOfMonth.coerceIn(1, 31)
                val startMonthBase = ((config.quarterStartMonth - 1).mod(3)) + 1
                var cursorYm = YearMonth.from(today)
                repeat(12) {
                    if ((cursorYm.monthValue - startMonthBase).mod(3) == 0) {
                        val date = cursorYm.atDay(desiredDay.coerceAtMost(cursorYm.lengthOfMonth()))
                        val candidate = zonedAt(date)
                        if (candidate.isAfter(nowZoned)) return candidate
                    }
                    cursorYm = cursorYm.plusMonths(1)
                }
                zonedAt(cursorYm.atDay(1))
            }

            ReportFrequency.YEARLY -> {
                val targetMonth = config.yearStartMonth.coerceIn(1, 12)
                val desiredDay = config.monthlyDayOfMonth.coerceIn(1, 31)
                var year = today.year
                repeat(3) {
                    val ym = YearMonth.of(year, targetMonth)
                    val date = ym.atDay(desiredDay.coerceAtMost(ym.lengthOfMonth()))
                    val candidate = zonedAt(date)
                    if (candidate.isAfter(nowZoned)) return candidate
                    year++
                }
                zonedAt(LocalDate.of(year, targetMonth, 1))
            }
        }
    }

    fun generateReport(
        config: ReportScheduleConfig,
        anchorDate: LocalDate,
        tasks: List<TaskItem>,
        habits: List<HabitItem>,
        projects: List<ProjectItem>,
        plans: List<PlanItem>,
        lifeMilestones: List<LifeMilestone>,
        waterLogsByDate: Map<String, Pair<Int, Int>> = emptyMap(),
        defaultWaterGoalMl: Int = 2000,
        generatedAtMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        completedPeriodOnly: Boolean = false
    ): GeneratedProductivityReport {
        val window = resolvePeriodWindow(config, anchorDate, completedPeriodOnly)
        val evaluationEnd = if (window.endDate.isAfter(anchorDate)) anchorDate else window.endDate

        val currentMetrics = aggregateRange(
            frequency = config.frequency,
            startDate = window.startDate,
            endDate = evaluationEnd,
            windowEndDate = window.endDate,
            tasks = tasks,
            habits = habits,
            projects = projects,
            plans = plans,
            lifeMilestones = lifeMilestones,
            waterLogsByDate = waterLogsByDate,
            defaultWaterGoalMl = defaultWaterGoalMl,
            zoneId = zoneId
        )

        val prevMetrics = aggregateRange(
            frequency = config.frequency,
            startDate = window.previousStartDate,
            endDate = window.previousEndDate,
            windowEndDate = window.previousEndDate,
            tasks = tasks,
            habits = habits,
            projects = projects,
            plans = plans,
            lifeMilestones = lifeMilestones,
            waterLogsByDate = waterLogsByDate,
            defaultWaterGoalMl = defaultWaterGoalMl,
            zoneId = zoneId
        )

        val trendDelta: Int? = if (currentMetrics.hasAnyData && prevMetrics.hasAnyData) {
            currentMetrics.radarScorePercent - prevMetrics.radarScorePercent
        } else {
            null
        }

        val title = "${config.frequency.icon} ${config.frequency.displayName} Report • ${window.periodLabel}"
        val summaryText = buildSummary(config.frequency, currentMetrics, trendDelta)
        val highlights = buildHighlights(config.frequency, currentMetrics, trendDelta)
        val expiresAt = config.retentionDays?.let { days ->
            if (days > 0) generatedAtMs + days.toLong() * 86_400_000L else null
        }

        return GeneratedProductivityReport(
            profileId = config.profileId,
            frequency = config.frequency,
            periodKey = window.periodKey,
            periodLabel = window.periodLabel,
            startDateIso = window.startIso,
            endDateIso = window.endIso,
            title = title,
            summaryText = summaryText,
            overallScorePercent = currentMetrics.radarScorePercent,
            tasksCompleted = currentMetrics.tasksCompleted,
            tasksTotal = currentMetrics.tasksTotal,
            tasksRemaining = currentMetrics.tasksRemaining,
            incompleteTaskTitles = currentMetrics.incompleteTaskTitles,
            habitCompletions = currentMetrics.habitCompletions,
            habitPossible = currentMetrics.habitPossible,
            habitConsistencyPercent = currentMetrics.habitConsistencyPercent,
            milestonesAchieved = currentMetrics.milestonesAchieved,
            milestonesTotal = currentMetrics.milestonesTotal,
            plansCompleted = currentMetrics.plansCompleted,
            plansTotal = currentMetrics.plansTotal,
            longestHabitStreak = currentMetrics.longestStreak,
            waterCurrentMl = currentMetrics.waterCurrentMl,
            waterGoalMl = currentMetrics.waterGoalMl,
            trendDeltaPercent = trendDelta,
            projectSummaries = currentMetrics.projectSummaries,
            highlights = highlights,
            hasData = currentMetrics.hasAnyData,
            isRead = false,
            generatedAt = generatedAtMs,
            expiresAt = expiresAt
        )
    }

    private fun aggregateRange(
        frequency: ReportFrequency,
        startDate: LocalDate,
        endDate: LocalDate,
        windowEndDate: LocalDate = endDate,
        tasks: List<TaskItem>,
        habits: List<HabitItem>,
        projects: List<ProjectItem>,
        plans: List<PlanItem>,
        lifeMilestones: List<LifeMilestone>,
        waterLogsByDate: Map<String, Pair<Int, Int>>,
        defaultWaterGoalMl: Int,
        zoneId: ZoneId
    ): PeriodMetrics {
        if (endDate.isBefore(startDate)) {
            return PeriodMetrics(0, 0, 0, emptyList(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, emptyList(), 0, false)
        }

        val startIso = startDate.toString()
        val endIso = endDate.toString()
        val periodDates = buildList {
            var cursor = startDate
            while (!cursor.isAfter(endDate)) {
                add(cursor.toString())
                cursor = cursor.plusDays(1)
            }
        }
        val periodDateSet = periodDates.toSet()
        val daysCount = periodDates.size.coerceAtLeast(1)

        // Tasks (non-archived) — one-time in date range + recurring occurrences in date range
        val activeTasks = tasks.filter { !it.isArchived }
        var tasksTotal = 0
        var tasksCompleted = 0
        val incompleteTitles = mutableListOf<String>()
        val projectTaskCounts = mutableMapOf<Long, Pair<Int, Int>>() // projectId -> (completed, total)

        fun recordProjectTask(projectId: Long?, done: Boolean) {
            if (projectId == null) return
            val prev = projectTaskCounts[projectId] ?: (0 to 0)
            projectTaskCounts[projectId] = (prev.first + (if (done) 1 else 0)) to (prev.second + 1)
        }

        activeTasks.filter { it.recurrenceType == RecurrenceType.NONE }.forEach { task ->
            val effectiveDate = task.deadlineIso ?: task.dueDateIso
            if (effectiveDate.isNotBlank() && effectiveDate in startIso..endIso) {
                tasksTotal++
                val isDone = task.isOneTimeCompleted ||
                    task.isCompletedForDate ||
                    task.completedDates.any { it in startIso..endIso }
                if (isDone) {
                    tasksCompleted++
                } else {
                    incompleteTitles.add(task.title)
                }
                recordProjectTask(task.projectId, isDone)
            }
        }

        activeTasks.filter { it.recurrenceType != RecurrenceType.NONE }.forEach { task ->
            var scheduledAny = false
            var allDone = true
            periodDates.forEach { dIso ->
                if (RecurrenceEngine.isTaskScheduledOnDate(task, dIso)) {
                    scheduledAny = true
                    tasksTotal++
                    val done = RecurrenceEngine.isCompletedOnDate(task, dIso)
                    if (done) {
                        tasksCompleted++
                    } else {
                        allDone = false
                    }
                    recordProjectTask(task.projectId, done)
                }
            }
            if (scheduledAny && !allDone) {
                incompleteTitles.add(task.title)
            }
        }
        val tasksRemaining = (tasksTotal - tasksCompleted).coerceAtLeast(0)

        // Habits
        var habitCompletions = 0
        var habitPossible = 0
        habits.forEach { habit ->
            val createdDate = if (habit.createdAt > 0L) {
                Instant.ofEpochMilli(habit.createdAt).atZone(zoneId).toLocalDate()
            } else {
                startDate
            }
            val effectiveStart = if (createdDate.isAfter(startDate)) createdDate else startDate
            if (!effectiveStart.isAfter(endDate)) {
                val activeDays = (ChronoUnit.DAYS.between(effectiveStart, endDate).toInt() + 1).coerceIn(1, daysCount)
                habitPossible += activeDays
                habitCompletions += habit.completedDates.count { it in periodDateSet }
            }
        }
        val habitConsistencyPercent = if (habitPossible > 0) {
            ((habitCompletions.toFloat() / habitPossible.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            0
        }

        val windowEndIso = windowEndDate.toString()

        // Plans & Milestones intersecting full configured period window
        val periodPlans = plans.filter { plan ->
            plan.startDateIso <= windowEndIso && plan.targetDateIso >= startIso
        }
        val plansCompleted = periodPlans.count { it.status == PlanStatus.COMPLETED }
        val plansTotal = periodPlans.size

        val periodPlanMilestones = periodPlans.flatMap { it.milestones }
        val periodLifeMilestones = lifeMilestones.filter { ms ->
            val target = ms.targetDateIso
            target != null && target in startIso..windowEndIso
        }
        val milestonesTotal = periodPlanMilestones.size + periodLifeMilestones.size
        val milestonesAchieved = periodPlanMilestones.count { it.isCompleted } +
            periodLifeMilestones.count { it.status == LifeMilestoneStatus.ACHIEVED }

        // Water logs across period
        val periodWaterEntries = periodDates.mapNotNull { waterLogsByDate[it] }
        val waterCurrent = periodWaterEntries.sumOf { it.first }
        val waterGoal = if (periodWaterEntries.isNotEmpty()) {
            periodWaterEntries.sumOf { it.second.coerceAtLeast(1) }
        } else {
            defaultWaterGoalMl.coerceAtLeast(1) * daysCount
        }
        val hasWaterData = waterCurrent > 0

        // Project breakdown
        val projectSummaries = projects.mapNotNull { proj ->
            val counts = projectTaskCounts[proj.id] ?: return@mapNotNull null
            val pct = if (counts.second > 0) {
                ((counts.first.toFloat() / counts.second.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
            } else 0
            ProjectProgressSummary(
                projectId = proj.id,
                projectName = proj.name,
                projectEmoji = proj.emoji,
                completedTasks = counts.first,
                totalTasks = counts.second,
                completionPercent = pct
            )
        }.sortedByDescending { it.totalTasks }

        val longestStreak = habits.maxOfOrNull { it.currentStreak } ?: 0
        val hasAnyData = tasksTotal > 0 || habitCompletions > 0 || plansTotal > 0 ||
            milestonesTotal > 0 || hasWaterData || longestStreak > 0

        // Align score with ProductivityRadarEngine logic without inventing data
        val radarPeriod = when (frequency) {
            ReportFrequency.DAILY -> ProductivityPeriod.DAILY
            ReportFrequency.WEEKLY -> ProductivityPeriod.WEEKLY
            ReportFrequency.MONTHLY, ReportFrequency.QUARTERLY -> ProductivityPeriod.MONTHLY
            ReportFrequency.YEARLY -> ProductivityPeriod.YEARLY
        }
        val radarScore = if (!hasAnyData) {
            0
        } else {
            val radar = ProductivityRadarEngine.calculate(
                tasks = tasks,
                habits = habits,
                waterCurrentMl = waterCurrent,
                waterGoalMl = waterGoal,
                plans = periodPlans,
                currentStreak = longestStreak,
                period = radarPeriod,
                todayIso = endIso
            )
            // Also compute direct period completion average for faithful period summary
            val taskPct = if (tasksTotal > 0) ((tasksCompleted.toFloat() / tasksTotal) * 100f).roundToInt() else radar.overallScorePercent
            val components = buildList {
                if (tasksTotal > 0) add(taskPct)
                if (habitPossible > 0) add(habitConsistencyPercent)
                if (milestonesTotal > 0) add(((milestonesAchieved.toFloat() / milestonesTotal) * 100f).roundToInt())
                if (hasWaterData && waterGoal > 0) add(((waterCurrent.toFloat() / waterGoal) * 100f).roundToInt().coerceIn(0, 100))
            }
            if (components.isNotEmpty()) components.average().roundToInt().coerceIn(0, 100) else radar.overallScorePercent
        }

        return PeriodMetrics(
            tasksCompleted = tasksCompleted,
            tasksTotal = tasksTotal,
            tasksRemaining = tasksRemaining,
            incompleteTaskTitles = incompleteTitles.distinct().take(10),
            habitCompletions = habitCompletions,
            habitPossible = habitPossible,
            habitConsistencyPercent = habitConsistencyPercent,
            waterCurrentMl = waterCurrent,
            waterGoalMl = waterGoal,
            plansCompleted = plansCompleted,
            plansTotal = plansTotal,
            milestonesAchieved = milestonesAchieved,
            milestonesTotal = milestonesTotal,
            longestStreak = longestStreak,
            projectSummaries = projectSummaries,
            radarScorePercent = radarScore,
            hasAnyData = hasAnyData
        )
    }

    private fun buildSummary(
        frequency: ReportFrequency,
        m: PeriodMetrics,
        trendDelta: Int?
    ): String {
        if (!m.hasAnyData) {
            return "No persisted productivity records found for this ${frequency.displayName.lowercase()} period."
        }
        val parts = mutableListOf<String>()
        if (m.tasksTotal > 0) {
            parts += "${m.tasksCompleted}/${m.tasksTotal} tasks done (${m.tasksRemaining} remaining)"
        }
        if (m.habitPossible > 0) {
            parts += "${m.habitConsistencyPercent}% habit consistency"
        }
        if (m.projectSummaries.isNotEmpty() && (frequency == ReportFrequency.MONTHLY || frequency == ReportFrequency.YEARLY || frequency == ReportFrequency.QUARTERLY)) {
            parts += "${m.projectSummaries.size} active projects"
        }
        if (m.milestonesTotal > 0 && (frequency == ReportFrequency.QUARTERLY || frequency == ReportFrequency.YEARLY)) {
            parts += "${m.milestonesAchieved}/${m.milestonesTotal} milestones reached"
        }
        if (trendDelta != null) {
            val sign = if (trendDelta >= 0) "+" else ""
            parts += "Trend: $sign${trendDelta}%"
        }
        return parts.joinToString(" • ").ifBlank { "Overall score: ${m.radarScorePercent}%" }
    }

    private fun buildHighlights(
        frequency: ReportFrequency,
        m: PeriodMetrics,
        trendDelta: Int?
    ): List<String> {
        if (!m.hasAnyData) return emptyList()
        val list = mutableListOf<String>()
        when (frequency) {
            ReportFrequency.DAILY -> {
                list += "Tasks: ${m.tasksCompleted} completed, ${m.tasksRemaining} remaining of ${m.tasksTotal} scheduled."
                if (m.habitPossible > 0) {
                    list += "Habits: ${m.habitCompletions}/${m.habitPossible} completed (${m.habitConsistencyPercent}%)."
                }
                if (m.waterCurrentMl > 0) {
                    list += "Hydration: ${m.waterCurrentMl} / ${m.waterGoalMl} mL logged."
                }
            }
            ReportFrequency.WEEKLY -> {
                list += "Weekly tasks: ${m.tasksCompleted}/${m.tasksTotal} completed (${m.tasksRemaining} incomplete)."
                if (m.habitPossible > 0) {
                    list += "Habit consistency: ${m.habitConsistencyPercent}% (${m.habitCompletions}/${m.habitPossible} logs)."
                }
            }
            ReportFrequency.MONTHLY -> {
                list += "Monthly completion: ${m.tasksCompleted}/${m.tasksTotal} tasks across ${m.projectSummaries.size} projects."
                if (m.plansTotal > 0) {
                    list += "Monthly/active plans: ${m.plansCompleted}/${m.plansTotal} completed."
                }
            }
            ReportFrequency.QUARTERLY -> {
                list += "Quarter performance: ${m.tasksCompleted}/${m.tasksTotal} tasks • ${m.habitConsistencyPercent}% habits."
                if (m.milestonesTotal > 0) {
                    list += "Milestones: ${m.milestonesAchieved}/${m.milestonesTotal} achieved."
                }
            }
            ReportFrequency.YEARLY -> {
                list += "Annual accomplishments: ${m.tasksCompleted} tasks completed, ${m.milestonesAchieved}/${m.milestonesTotal} milestones reached."
                if (m.longestStreak > 0) {
                    list += "Best active habit streak: ${m.longestStreak} days."
                }
            }
        }
        if (trendDelta != null) {
            val sign = if (trendDelta >= 0) "+" else ""
            list += "Period-over-period trend: $sign${trendDelta}%."
        }
        return list
    }

    fun serializePayloadJson(report: GeneratedProductivityReport): String {
        return JSONObject().apply {
            put("overallScorePercent", report.overallScorePercent)
            put("tasksCompleted", report.tasksCompleted)
            put("tasksTotal", report.tasksTotal)
            put("tasksRemaining", report.tasksRemaining)
            put("incompleteTaskTitles", JSONArray(report.incompleteTaskTitles))
            put("habitCompletions", report.habitCompletions)
            put("habitPossible", report.habitPossible)
            put("habitConsistencyPercent", report.habitConsistencyPercent)
            put("milestonesAchieved", report.milestonesAchieved)
            put("milestonesTotal", report.milestonesTotal)
            put("plansCompleted", report.plansCompleted)
            put("plansTotal", report.plansTotal)
            put("longestHabitStreak", report.longestHabitStreak)
            put("waterCurrentMl", report.waterCurrentMl)
            put("waterGoalMl", report.waterGoalMl)
            put("trendDeltaPercent", report.trendDeltaPercent ?: JSONObject.NULL)
            put("hasData", report.hasData)
            put("highlights", JSONArray(report.highlights))
            val projArr = JSONArray()
            report.projectSummaries.forEach { p ->
                projArr.put(JSONObject().apply {
                    put("projectId", p.projectId)
                    put("projectName", p.projectName)
                    put("projectEmoji", p.projectEmoji)
                    put("completedTasks", p.completedTasks)
                    put("totalTasks", p.totalTasks)
                    put("completionPercent", p.completionPercent)
                })
            }
            put("projectSummaries", projArr)
        }.toString()
    }

    fun parseReportFromPayload(
        id: Long,
        profileId: Long,
        frequency: ReportFrequency,
        periodKey: String,
        periodLabel: String,
        startDateIso: String,
        endDateIso: String,
        title: String,
        summaryText: String,
        payloadJson: String,
        overallScorePercent: Int,
        hasData: Boolean,
        isRead: Boolean,
        generatedAt: Long,
        expiresAt: Long?
    ): GeneratedProductivityReport {
        val obj = runCatching { JSONObject(payloadJson) }.getOrNull() ?: JSONObject()
        val incompleteArr = obj.optJSONArray("incompleteTaskTitles")
        val incomplete = buildList {
            if (incompleteArr != null) {
                for (i in 0 until incompleteArr.length()) add(incompleteArr.optString(i))
            }
        }
        val highlightsArr = obj.optJSONArray("highlights")
        val highlights = buildList {
            if (highlightsArr != null) {
                for (i in 0 until highlightsArr.length()) add(highlightsArr.optString(i))
            }
        }
        val projArr = obj.optJSONArray("projectSummaries")
        val projects = buildList {
            if (projArr != null) {
                for (i in 0 until projArr.length()) {
                    val p = projArr.optJSONObject(i) ?: continue
                    add(
                        ProjectProgressSummary(
                            projectId = p.optLong("projectId", 0L),
                            projectName = p.optString("projectName", ""),
                            projectEmoji = p.optString("projectEmoji", "📁"),
                            completedTasks = p.optInt("completedTasks", 0),
                            totalTasks = p.optInt("totalTasks", 0),
                            completionPercent = p.optInt("completionPercent", 0)
                        )
                    )
                }
            }
        }
        val trendDelta = if (obj.has("trendDeltaPercent") && !obj.isNull("trendDeltaPercent")) {
            obj.optInt("trendDeltaPercent")
        } else {
            null
        }
        return GeneratedProductivityReport(
            id = id,
            profileId = profileId,
            frequency = frequency,
            periodKey = periodKey,
            periodLabel = periodLabel,
            startDateIso = startDateIso,
            endDateIso = endDateIso,
            title = title,
            summaryText = summaryText,
            overallScorePercent = obj.optInt("overallScorePercent", overallScorePercent),
            tasksCompleted = obj.optInt("tasksCompleted", 0),
            tasksTotal = obj.optInt("tasksTotal", 0),
            tasksRemaining = obj.optInt("tasksRemaining", 0),
            incompleteTaskTitles = incomplete,
            habitCompletions = obj.optInt("habitCompletions", 0),
            habitPossible = obj.optInt("habitPossible", 0),
            habitConsistencyPercent = obj.optInt("habitConsistencyPercent", 0),
            milestonesAchieved = obj.optInt("milestonesAchieved", 0),
            milestonesTotal = obj.optInt("milestonesTotal", 0),
            plansCompleted = obj.optInt("plansCompleted", 0),
            plansTotal = obj.optInt("plansTotal", 0),
            longestHabitStreak = obj.optInt("longestHabitStreak", 0),
            waterCurrentMl = obj.optInt("waterCurrentMl", 0),
            waterGoalMl = obj.optInt("waterGoalMl", 0),
            trendDeltaPercent = trendDelta,
            projectSummaries = projects,
            highlights = highlights,
            hasData = obj.optBoolean("hasData", hasData),
            isRead = isRead,
            generatedAt = generatedAt,
            expiresAt = expiresAt
        )
    }
}
