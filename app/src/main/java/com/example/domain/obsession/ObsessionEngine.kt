package com.example.domain.obsession

import com.example.data.local.entities.FocusSessionEntity
import com.example.data.local.entities.ObsessionCommitmentEntity
import com.example.data.local.entities.ObsessionMilestoneEntity
import com.example.data.local.entities.ObsessionProfileEntity
import com.example.data.local.entities.SleepLogEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ObsessionCategory(val label: String, val defaultEmoji: String) {
    CAREER("Career Growth", "🚀"),
    CODING("Coding / Engineering", "💻"),
    STUDY("Study / Exams", "📚"),
    FITNESS("Fitness & Health", "💪"),
    BUSINESS("Business / Venture", "📈"),
    READING("Reading & Learning", "📖"),
    CREATIVITY("Creativity & Art", "🎨"),
    SKILL("Skill Mastery", "🛠️"),
    CUSTOM("Custom Objective", "🎯");

    companion object {
        fun fromString(raw: String?): ObsessionCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOM
    }
}

enum class ObsessionStatus(val label: String) {
    ACTIVE("Active"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    ARCHIVED("Archived");

    companion object {
        fun fromString(raw: String?): ObsessionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class InsightSeverity { INFO, POSITIVE, CAUTION }

data class ObsessionInsight(
    val id: String,
    val title: String,
    val detail: String,
    val severity: InsightSeverity,
    val dataExplanation: String
)

data class ObsessionChallengeClock(
    val currentDay: Int,
    val totalDays: Int,
    val remainingDays: Int,
    val isCompletedWindow: Boolean,
    val elapsedFraction: Float
)

data class ObsessionProgressBreakdown(
    val milestonesCompleted: Int,
    val milestonesTotal: Int,
    val todayCommitmentsDone: Int,
    val todayCommitmentsScheduled: Int,
    val focusMinutesToday: Int,
    val focusMinutesThisWeek: Int,
    val focusMinutesLastWeek: Int,
    val totalFocusMinutes: Int,
    val overallProgressFraction: Float,
    val calculationSummary: String
)

data class RecoveryBalanceAssessment(
    val focusMinutesToday: Int,
    val excessiveFocusWarning: Boolean,
    val averageSleepMinutesLast7Days: Int?,
    val confirmedSleepLogsCount: Int,
    val estimatedSleepLogsCount: Int,
    val recommendsRestDay: Boolean,
    val observations: List<String>
)

/**
 * Pure, deterministic calculations for LifeOS Obsession Mode.
 * No AI hype, no network calls, no mock metrics: every number traces directly to persisted records.
 */
object ObsessionEngine {

    val STANDARD_DURATIONS = listOf(7, 21, 30, 60, 90)

    fun calculateTargetDateIso(startDateIso: String, durationDays: Int): String {
        val start = runCatching { LocalDate.parse(startDateIso) }.getOrElse { LocalDate.now() }
        val safeDays = durationDays.coerceAtLeast(1)
        return start.plusDays((safeDays - 1).toLong()).toString()
    }

    fun computeChallengeClock(
        profile: ObsessionProfileEntity,
        todayIso: String
    ): ObsessionChallengeClock {
        val start = runCatching { LocalDate.parse(profile.startDateIso) }.getOrElse { LocalDate.now() }
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val totalDays = profile.durationDays.coerceAtLeast(1)
        val rawDay = ChronoUnit.DAYS.between(start, today).toInt() + 1 - profile.totalPausedDays
        val currentDay = rawDay.coerceIn(0, totalDays)
        val remaining = (totalDays - currentDay).coerceAtLeast(0)
        val fraction = (currentDay.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
        return ObsessionChallengeClock(
            currentDay = currentDay,
            totalDays = totalDays,
            remainingDays = remaining,
            isCompletedWindow = rawDay > totalDays || profile.status == ObsessionStatus.COMPLETED.name,
            elapsedFraction = fraction
        )
    }

    fun isCommitmentScheduledOn(
        commitment: ObsessionCommitmentEntity,
        dateIso: String
    ): Boolean {
        return when (commitment.scheduleType.uppercase()) {
            "DAILY" -> true
            "SELECTED_DAYS" -> {
                val date = runCatching { LocalDate.parse(dateIso) }.getOrElse { return true }
                val allowed = commitment.scheduleDaysCsv.split(",")
                    .map { it.trim().uppercase() }
                    .filter { it.isNotBlank() }
                    .toSet()
                if (allowed.isEmpty()) true else date.dayOfWeek.name in allowed
            }
            else -> true
        }
    }

    /**
     * Sums only COMPLETED focus sessions linked to [obsessionId] (never cancelled/interrupted/duplicate).
     */
    fun computeFocusTotals(
        sessions: List<FocusSessionEntity>,
        obsessionId: Long,
        todayIso: String
    ): Triple<Int, Int, Int> { // (todayMin, thisWeekMin, lastWeekMin)
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val thisWeekStart = today.minusDays(6)
        val lastWeekStart = today.minusDays(13)
        val lastWeekEnd = today.minusDays(7)

        val valid = sessions
            .filter {
                it.obsessionId == obsessionId &&
                    it.status.equals("COMPLETED", ignoreCase = true) &&
                    it.mode != "SHORT_BREAK" &&
                    it.mode != "LONG_BREAK" &&
                    it.actualFocusedSeconds > 0
            }
            .distinctBy { "${it.startedAtEpochMs}_${it.endedAtEpochMs}_${it.mode}" }

        var todaySec = 0
        var thisWeekSec = 0
        var lastWeekSec = 0

        valid.forEach { s ->
            val d = runCatching { LocalDate.parse(s.dateIso) }.getOrNull() ?: return@forEach
            if (d == today) todaySec += s.actualFocusedSeconds
            if (!d.isBefore(thisWeekStart) && !d.isAfter(today)) thisWeekSec += s.actualFocusedSeconds
            if (!d.isBefore(lastWeekStart) && !d.isAfter(lastWeekEnd)) lastWeekSec += s.actualFocusedSeconds
        }
        return Triple(todaySec / 60, thisWeekSec / 60, lastWeekSec / 60)
    }

    fun computeTotalFocusMinutes(sessions: List<FocusSessionEntity>, obsessionId: Long): Int {
        return sessions
            .filter {
                it.obsessionId == obsessionId &&
                    it.status.equals("COMPLETED", ignoreCase = true) &&
                    it.mode != "SHORT_BREAK" &&
                    it.mode != "LONG_BREAK" &&
                    it.actualFocusedSeconds > 0
            }
            .distinctBy { "${it.startedAtEpochMs}_${it.endedAtEpochMs}_${it.mode}" }
            .sumOf { it.actualFocusedSeconds } / 60
    }

    /**
     * Transparent, real-data progress calculation.
     * Weighted equally across whichever components the user has actually defined:
     * - Milestones completed ratio (when milestones exist)
     * - Today's scheduled commitments completed ratio (when commitments exist)
     * - Weekly focus target attainment (when weeklyFocusTargetMinutes > 0)
     */
    fun computeProgressBreakdown(
        profile: ObsessionProfileEntity,
        milestones: List<ObsessionMilestoneEntity>,
        todayCommitmentsScheduled: Int,
        todayCommitmentsDone: Int,
        sessions: List<FocusSessionEntity>,
        todayIso: String
    ): ObsessionProgressBreakdown {
        val (todayMin, weekMin, lastWeekMin) = computeFocusTotals(sessions, profile.id, todayIso)
        val totalMin = computeTotalFocusMinutes(sessions, profile.id)
        val msTotal = milestones.size
        val msDone = milestones.count { it.isCompleted }

        val parts = mutableListOf<Pair<String, Float>>()
        if (msTotal > 0) {
            parts.add("Milestones ($msDone/$msTotal)" to (msDone.toFloat() / msTotal.toFloat()))
        }
        if (todayCommitmentsScheduled > 0) {
            parts.add("Today's commitments ($todayCommitmentsDone/$todayCommitmentsScheduled)" to
                (todayCommitmentsDone.toFloat() / todayCommitmentsScheduled.toFloat()).coerceIn(0f, 1f))
        }
        if (profile.weeklyFocusTargetMinutes > 0) {
            parts.add("Weekly focus (${weekMin}m/${profile.weeklyFocusTargetMinutes}m)" to
                (weekMin.toFloat() / profile.weeklyFocusTargetMinutes.toFloat()).coerceIn(0f, 1f))
        }

        val overall = if (parts.isEmpty()) 0f else (parts.sumOf { it.second.toDouble() } / parts.size).toFloat().coerceIn(0f, 1f)
        val summary = if (parts.isEmpty()) {
            "Add milestones, link commitments, or set a focus target to measure progress."
        } else {
            "Average of: ${parts.joinToString(" • ") { it.first }}"
        }

        return ObsessionProgressBreakdown(
            milestonesCompleted = msDone,
            milestonesTotal = msTotal,
            todayCommitmentsDone = todayCommitmentsDone,
            todayCommitmentsScheduled = todayCommitmentsScheduled,
            focusMinutesToday = todayMin,
            focusMinutesThisWeek = weekMin,
            focusMinutesLastWeek = lastWeekMin,
            totalFocusMinutes = totalMin,
            overallProgressFraction = overall,
            calculationSummary = summary
        )
    }

    /**
     * Generates transparent, deterministic insights strictly from persisted data.
     */
    fun generateInsights(
        profile: ObsessionProfileEntity,
        progress: ObsessionProgressBreakdown,
        milestones: List<ObsessionMilestoneEntity>,
        recovery: RecoveryBalanceAssessment,
        todayIso: String
    ): List<ObsessionInsight> {
        val insights = mutableListOf<ObsessionInsight>()
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }

        // 1. Focus trend week-over-week
        if (progress.focusMinutesLastWeek > 0) {
            val diff = progress.focusMinutesThisWeek - progress.focusMinutesLastWeek
            val pct = ((diff.toDouble() / progress.focusMinutesLastWeek.toDouble()) * 100.0).toInt()
            if (pct <= -20) {
                insights.add(
                    ObsessionInsight(
                        id = "focus_drop_${profile.id}",
                        title = "Focus time down ${-pct}% vs last 7 days",
                        detail = "${progress.focusMinutesThisWeek}m this week compared to ${progress.focusMinutesLastWeek}m last week.",
                        severity = InsightSeverity.CAUTION,
                        dataExplanation = "Computed from completed linked focus sessions over trailing 7-day windows."
                    )
                )
            } else if (pct >= 15) {
                insights.add(
                    ObsessionInsight(
                        id = "focus_up_${profile.id}",
                        title = "Focus momentum up $pct% vs last 7 days",
                        detail = "${progress.focusMinutesThisWeek}m this week compared to ${progress.focusMinutesLastWeek}m last week.",
                        severity = InsightSeverity.POSITIVE,
                        dataExplanation = "Computed from completed linked focus sessions over trailing 7-day windows."
                    )
                )
            }
        }

        // 2. Approaching or overdue milestones
        milestones.filter { !it.isCompleted && !it.targetDateIso.isNullOrBlank() }.forEach { m ->
            val target = runCatching { LocalDate.parse(m.targetDateIso) }.getOrNull() ?: return@forEach
            val daysUntil = ChronoUnit.DAYS.between(today, target)
            if (daysUntil < 0) {
                insights.add(
                    ObsessionInsight(
                        id = "ms_overdue_${m.id}",
                        title = "Milestone overdue: ${m.title}",
                        detail = "Deadline was ${m.targetDateIso} (${-daysUntil} day(s) ago). Consider rescheduling or breaking it down.",
                        severity = InsightSeverity.CAUTION,
                        dataExplanation = "Derived from incomplete milestone targetDateIso."
                    )
                )
            } else if (daysUntil in 0..3) {
                insights.add(
                    ObsessionInsight(
                        id = "ms_soon_${m.id}",
                        title = "Milestone due soon: ${m.title}",
                        detail = if (daysUntil == 0L) "Due today." else "Due in $daysUntil day(s) (${m.targetDateIso}).",
                        severity = InsightSeverity.INFO,
                        dataExplanation = "Derived from incomplete milestone targetDateIso."
                    )
                )
            }
        }

        // 3. Recovery & excessive focus observations
        if (recovery.excessiveFocusWarning) {
            insights.add(
                ObsessionInsight(
                    id = "excess_focus_${profile.id}",
                    title = "High focus load today (${recovery.focusMinutesToday}m)",
                    detail = "You exceeded your ${profile.maxDailyFocusWarningMinutes}m daily balance threshold. Schedule a break or wrap up early.",
                    severity = InsightSeverity.CAUTION,
                    dataExplanation = "Compared completed linked focus minutes today against maxDailyFocusWarningMinutes."
                )
            )
        }
        val avgSleep = recovery.averageSleepMinutesLast7Days
        if (avgSleep != null && avgSleep < profile.sleepTargetMinutes) {
            val avgHrs = String.format("%.1f", avgSleep / 60.0)
            val targetHrs = String.format("%.1f", profile.sleepTargetMinutes / 60.0)
            insights.add(
                ObsessionInsight(
                    id = "low_sleep_${profile.id}",
                    title = "Recovery sleep below target (${avgHrs}h avg)",
                    detail = "Average over recent logs is below your ${targetHrs}h reference (${recovery.confirmedSleepLogsCount} manual, ${recovery.estimatedSleepLogsCount} confirmed estimate(s)).",
                    severity = InsightSeverity.CAUTION,
                    dataExplanation = "Calculated from SleepLogEntity records in the last 7 days. Not a medical assessment."
                )
            )
        }

        if (insights.isEmpty()) {
            insights.add(
                ObsessionInsight(
                    id = "steady_${profile.id}",
                    title = "Steady progress — no alerts",
                    detail = "Keep logging linked commitments, focus sessions, and sleep to unlock richer trend observations.",
                    severity = InsightSeverity.POSITIVE,
                    dataExplanation = "Deterministic check across linked milestones, focus sessions, and sleep logs."
                )
            )
        }
        return insights
    }

    /**
     * Recovery & Balance Guard evaluation. Never diagnoses medical conditions or alters schedules automatically.
     */
    fun assessRecoveryBalance(
        profile: ObsessionProfileEntity,
        focusMinutesToday: Int,
        sleepLogs: List<SleepLogEntity>,
        todayIso: String
    ): RecoveryBalanceAssessment {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val cutoff = today.minusDays(6)
        val recentSleep = sleepLogs.filter { log ->
            val d = runCatching { LocalDate.parse(log.dateIso) }.getOrNull() ?: return@filter false
            !d.isBefore(cutoff) && !d.isAfter(today) && log.isEstimateConfirmed
        }
        val confirmedManual = recentSleep.count { it.source == "MANUAL" || it.source == "HEALTH_CONNECT" }
        val confirmedEst = recentSleep.count { it.source == "USAGE_ESTIMATE_CONFIRMED" }
        val avgSleep = if (recentSleep.isEmpty()) null else recentSleep.sumOf { it.durationMinutes } / recentSleep.size
        val excessive = focusMinutesToday >= profile.maxDailyFocusWarningMinutes && profile.maxDailyFocusWarningMinutes > 0
        val lowSleep = avgSleep != null && avgSleep < (profile.sleepTargetMinutes - 60)
        val recommendsRest = excessive || lowSleep

        val obs = mutableListOf<String>()
        if (excessive) obs.add("Daily focus (${focusMinutesToday}m) reached your balance threshold (${profile.maxDailyFocusWarningMinutes}m).")
        if (avgSleep != null) {
            obs.add("Recent 7-day sleep average: ${avgSleep / 60}h ${avgSleep % 60}m across ${recentSleep.size} confirmed log(s).")
        } else {
            obs.add("No confirmed sleep logs in the last 7 days.")
        }
        if (today.dayOfWeek == DayOfWeek.SUNDAY) {
            obs.add("Sunday check-in: consider a lighter review and recovery day.")
        }
        if (recommendsRest) {
            obs.add("Recommendation: take a break or consider a flexible rest day to sustain consistency.")
        }

        return RecoveryBalanceAssessment(
            focusMinutesToday = focusMinutesToday,
            excessiveFocusWarning = excessive,
            averageSleepMinutesLast7Days = avgSleep,
            confirmedSleepLogsCount = confirmedManual,
            estimatedSleepLogsCount = confirmedEst,
            recommendsRestDay = recommendsRest,
            observations = obs
        )
    }
}
