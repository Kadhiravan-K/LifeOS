package com.example.domain.intelligence

import com.example.data.local.entities.FocusSessionEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.data.local.entities.TaskEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

data class PersonalScienceInsight(
    val id: String,
    val title: String,
    val detail: String,
    val sampleCount: Int
)

/**
 * Purely statistical "Glass-Box Personal Science" correlation engine.
 * Every insight is strictly gated by sample size >= [MIN_SAMPLE_SIZE] (default 7)
 * and uses transparent "observed alongside" wording — zero fake causality, zero AI.
 */
object PersonalScienceEngine {

    const val MIN_SAMPLE_SIZE = 7

    fun computeInsights(
        focusSessions: List<FocusSessionEntity>,
        sleepLogs: List<SleepLogEntity>,
        tasks: List<TaskEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<PersonalScienceInsight> {
        val insights = mutableListOf<PersonalScienceInsight>()

        // 1. Peak Focus Hour (n >= 7 completed sessions)
        val completed = focusSessions.filter { it.status.equals("COMPLETED", ignoreCase = true) && it.actualFocusedSeconds > 0 }
        if (completed.size >= MIN_SAMPLE_SIZE) {
            val byHour = completed.groupBy {
                Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zoneId).hour
            }
            val peak = byHour.maxByOrNull { (_, list) -> list.sumOf { it.actualFocusedSeconds } }
            if (peak != null) {
                val mins = peak.value.sumOf { it.actualFocusedSeconds } / 60
                insights.add(
                    PersonalScienceInsight(
                        id = "peak_focus_hour",
                        title = "Peak Focus Hour: ${String.format(Locale.US, "%02d:00", peak.key)}",
                        detail = "Observed alongside $mins focused min across ${peak.value.size} completed session(s) (n=${completed.size}).",
                        sampleCount = completed.size
                    )
                )
            }
        }

        // 2. Sleep Threshold Split (>= 7h vs < 6h vs same-day focus minutes, only on days with logged focus)
        if (sleepLogs.size >= MIN_SAMPLE_SIZE && completed.isNotEmpty()) {
            val focusByDate = completed.groupBy { it.dateIso }
                .mapValues { (_, list) -> list.sumOf { it.actualFocusedSeconds } / 60 }
            val restedDays = sleepLogs.filter { it.durationMinutes >= 420 && focusByDate.containsKey(it.dateIso) }
            val shortDays = sleepLogs.filter { it.durationMinutes < 360 && focusByDate.containsKey(it.dateIso) }
            if (restedDays.size >= 2 && shortDays.size >= 2) {
                val restedAvg = restedDays.mapNotNull { focusByDate[it.dateIso] }.average().roundToInt()
                val shortAvg = shortDays.mapNotNull { focusByDate[it.dateIso] }.average().roundToInt()
                insights.add(
                    PersonalScienceInsight(
                        id = "sleep_focus_split",
                        title = "Sleep vs. Focus Split",
                        detail = "Observed alongside ${restedAvg}m avg focus after ≥7h sleep (n=${restedDays.size}) vs ${shortAvg}m after <6h (n=${shortDays.size}).",
                        sampleCount = restedDays.size + shortDays.size
                    )
                )
            }
        }

        // 3. Chronic Friction Detector (recurring tasks with highest reschedule count)
        val recurring = tasks.filter { it.recurrenceType != "NONE" && !it.isArchived }
        if (recurring.size >= MIN_SAMPLE_SIZE) {
            val highestSkip = recurring
                .map { t -> t to countJsonEntries(t.rescheduledDatesJson) }
                .filter { it.second >= 3 }
                .maxByOrNull { it.second }
            if (highestSkip != null) {
                insights.add(
                    PersonalScienceInsight(
                        id = "chronic_friction_${highestSkip.first.id}",
                        title = "Frequent Reschedule: ${highestSkip.first.title}",
                        detail = "Rescheduled ${highestSkip.second} times (n=${recurring.size} recurring tasks). Consider reducing frequency or splitting subtasks.",
                        sampleCount = recurring.size
                    )
                )
            }
        }

        return insights
    }

    private fun countJsonEntries(rawJson: String): Int {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return 0
        return runCatching {
            when {
                trimmed.startsWith("[") -> JSONArray(trimmed).length()
                trimmed.startsWith("{") -> JSONObject(trimmed).length()
                else -> 0
            }
        }.getOrDefault(0)
    }
}
