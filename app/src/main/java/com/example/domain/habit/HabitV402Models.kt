package com.example.domain.habit

import com.example.data.local.entities.HabitEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class HabitType(val label: String) {
    BINARY("Yes / No"),
    NEGATIVE("Avoidance"),
    MEASURABLE("Measurable");

    companion object {
        fun fromString(raw: String?): HabitType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BINARY
    }
}

enum class HabitTargetOperator(val symbol: String, val label: String) {
    AT_LEAST("≥", "At least"),
    AT_MOST("≤", "At most"),
    EXACT("=", "Exact");

    companion object {
        fun fromString(raw: String?): HabitTargetOperator =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AT_LEAST
    }
}

enum class HabitFrequencyType(val label: String) {
    DAILY("Daily"),
    X_PER_WEEK("X times / week"),
    SELECTED_DAYS("Selected weekdays"),
    EVERY_X_DAYS("Every X days");

    companion object {
        fun fromString(raw: String?): HabitFrequencyType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DAILY
    }
}

object HabitV402Engine {

    fun parseDailyValues(json: String): Map<String, Double> {
        if (json.isBlank() || json == "{}") return emptyMap()
        return try {
            val obj = JSONObject(json)
            buildMap {
                obj.keys().forEach { key ->
                    val v = obj.optDouble(key, Double.NaN)
                    if (!v.isNaN()) put(key, v)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun serializeDailyValues(values: Map<String, Double>): String {
        val obj = JSONObject()
        values.toSortedMap().forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    fun parseSkippedDates(json: String): Set<String> {
        if (json.isBlank() || json == "[]") return emptySet()
        return try {
            val arr = JSONArray(json)
            buildSet {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i)
                    if (s.isNotBlank()) add(s)
                }
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun serializeSkippedDates(dates: Set<String>): String {
        val arr = JSONArray()
        dates.sorted().forEach { arr.put(it) }
        return arr.toString()
    }

    fun isTargetMet(
        type: HabitType,
        operator: HabitTargetOperator,
        targetValue: Double,
        recordedValue: Double
    ): Boolean {
        return when (type) {
            HabitType.BINARY -> recordedValue >= 1.0
            HabitType.NEGATIVE -> recordedValue <= 0.0 // 0 means avoided successfully
            HabitType.MEASURABLE -> when (operator) {
                HabitTargetOperator.AT_LEAST -> recordedValue >= targetValue
                HabitTargetOperator.AT_MOST -> recordedValue <= targetValue
                HabitTargetOperator.EXACT -> kotlin.math.abs(recordedValue - targetValue) < 1e-6
            }
        }
    }

    fun dailyProgressFraction(
        type: HabitType,
        operator: HabitTargetOperator,
        targetValue: Double,
        recordedValue: Double
    ): Float {
        return when (type) {
            HabitType.BINARY -> if (recordedValue >= 1.0) 1f else 0f
            HabitType.NEGATIVE -> if (recordedValue <= 0.0) 1f else 0f
            HabitType.MEASURABLE -> {
                if (targetValue <= 0.0) return if (recordedValue >= 0.0) 1f else 0f
                when (operator) {
                    HabitTargetOperator.AT_LEAST -> (recordedValue / targetValue).toFloat().coerceIn(0f, 1f)
                    HabitTargetOperator.AT_MOST -> if (recordedValue <= targetValue) 1f else 0f
                    HabitTargetOperator.EXACT -> if (kotlin.math.abs(recordedValue - targetValue) < 1e-6) 1f
                    else (recordedValue / targetValue).toFloat().coerceIn(0f, 0.99f)
                }
            }
        }
    }

    fun isScheduledOnDate(
        frequencyType: HabitFrequencyType,
        frequencyCount: Int,
        frequencyDaysCsv: String,
        createdDate: LocalDate,
        date: LocalDate
    ): Boolean {
        if (date.isBefore(createdDate)) return false
        return when (frequencyType) {
            HabitFrequencyType.DAILY, HabitFrequencyType.X_PER_WEEK -> true
            HabitFrequencyType.SELECTED_DAYS -> {
                val allowed = frequencyDaysCsv.split(",")
                    .map { it.trim().uppercase() }
                    .filter { it.isNotBlank() }
                    .toSet()
                if (allowed.isEmpty()) true else date.dayOfWeek.name in allowed
            }
            HabitFrequencyType.EVERY_X_DAYS -> {
                val step = frequencyCount.coerceAtLeast(1).toLong()
                ChronoUnit.DAYS.between(createdDate, date) % step == 0L
            }
        }
    }

    /**
     * Computes consecutive streak respecting skipped dates, pause flag, unscheduled days,
     * and X_PER_WEEK flexible frequency.
     */
    fun calculateEnhancedStreak(
        habit: HabitEntity,
        todayIso: String
    ): Pair<Int, Int> { // (currentStreak, bestStreak)
        val completed = parseStringSet(habit.completedDatesJson)
        val skipped = parseSkippedDates(habit.skippedDatesJson)
        val values = parseDailyValues(habit.dailyValuesJson)
        val type = HabitType.fromString(habit.habitType)
        val op = HabitTargetOperator.fromString(habit.targetOperator)
        val freq = HabitFrequencyType.fromString(habit.frequencyType)
        val today = try { LocalDate.parse(todayIso) } catch (_: Exception) { LocalDate.now() }
        val createdDate = java.time.Instant.ofEpochMilli(habit.createdAt)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()

        if (completed.isEmpty() && values.isEmpty()) return 0 to 0

        val startDate = listOfNotNull(
            createdDate,
            completed.minOrNull()?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            values.keys.minOrNull()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ).minOrNull() ?: today

        fun isDoneOn(iso: String): Boolean {
            if (iso in completed) return true
            val v = values[iso] ?: return false
            return isTargetMet(type, op, habit.targetValue, v)
        }

        // Handle X_PER_WEEK by counting qualifying ISO weeks
        if (freq == HabitFrequencyType.X_PER_WEEK) {
            val needed = habit.frequencyCount.coerceAtLeast(1)
            val weekCounts = mutableMapOf<LocalDate, Int>()
            var d = startDate
            while (!d.isAfter(today)) {
                val weekStart = d.with(DayOfWeek.MONDAY)
                if (isDoneOn(d.toString())) {
                    weekCounts[weekStart] = (weekCounts[weekStart] ?: 0) + 1
                }
                d = d.plusDays(1)
            }
            var best = 0
            var run = 0
            var w = startDate.with(DayOfWeek.MONDAY)
            val currentWeek = today.with(DayOfWeek.MONDAY)
            while (!w.isAfter(currentWeek)) {
                val count = weekCounts[w] ?: 0
                if (count >= needed) {
                    run++
                    if (run > best) best = run
                } else if (w != currentWeek) {
                    run = 0
                }
                w = w.plusWeeks(1)
            }
            return run to best
        }

        var current = 0
        var best = 0
        var d = startDate
        while (!d.isAfter(today)) {
            val iso = d.toString()
            val scheduled = isScheduledOnDate(freq, habit.frequencyCount, habit.frequencyDays, createdDate, d)
            when {
                iso in skipped || !scheduled -> {
                    // Preserves streak without incrementing or breaking
                }
                isDoneOn(iso) -> {
                    current++
                    if (current > best) best = current
                }
                d == today || habit.isPaused -> {
                    // Today still in progress or habit paused — don't break streak
                }
                else -> {
                    current = 0
                }
            }
            d = d.plusDays(1)
        }
        return current to best
    }

    private fun parseStringSet(json: String): Set<String> {
        if (json.isBlank() || json == "[]") return emptySet()
        return try {
            val arr = JSONArray(json)
            buildSet {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i)
                    if (s.isNotBlank()) add(s)
                }
            }
        } catch (_: Exception) {
            emptySet()
        }
    }
}
