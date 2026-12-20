package com.example.domain.productivity

import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import java.time.LocalDate

enum class EisenhowerQuadrant(
    val title: String,
    val subtitle: String
) {
    DO_FIRST("Do First", "Urgent & Important"),
    SCHEDULE("Schedule", "Important, Not Urgent"),
    DELEGATE("Delegate / Quick", "Urgent, Less Important"),
    ELIMINATE("Eliminate / Later", "Low Urgency & Impact");

    companion object {
        fun fromString(raw: String?): EisenhowerQuadrant? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

data class EisenhowerRules(
    val urgentWithinDays: Int = 1,
    val treatP1AsUrgent: Boolean = true,
    val treatP1AndP2AsImportant: Boolean = true
)

object EisenhowerMatrixEngine {

    /**
     * Classifies a canonical [TaskItem] into a quadrant using explicit override if set,
     * otherwise applying configurable urgency/importance rules (never duplicating tasks).
     */
    fun classify(
        task: TaskItem,
        explicitOverride: EisenhowerQuadrant? = null,
        rules: EisenhowerRules = EisenhowerRules(),
        todayIso: String
    ): EisenhowerQuadrant {
        if (explicitOverride != null) return explicitOverride
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val dueDate = runCatching { if (task.dueDateIso.isNotBlank()) LocalDate.parse(task.dueDateIso) else null }.getOrNull()
        val isUrgent = (rules.treatP1AsUrgent && task.priority == TaskPriority.P1) ||
            (dueDate != null && !dueDate.isAfter(today.plusDays(rules.urgentWithinDays.toLong())))
        val isImportant = if (rules.treatP1AndP2AsImportant) {
            task.priority == TaskPriority.P1 || task.priority == TaskPriority.P2
        } else {
            task.priority == TaskPriority.P1
        }
        return when {
            isUrgent && isImportant -> EisenhowerQuadrant.DO_FIRST
            !isUrgent && isImportant -> EisenhowerQuadrant.SCHEDULE
            isUrgent && !isImportant -> EisenhowerQuadrant.DELEGATE
            else -> EisenhowerQuadrant.ELIMINATE
        }
    }

    /**
     * Returns priority + dueDate adjustments when dragging a task into a target quadrant.
     */
    fun targetPriorityForQuadrant(quadrant: EisenhowerQuadrant): TaskPriority = when (quadrant) {
        EisenhowerQuadrant.DO_FIRST -> TaskPriority.P1
        EisenhowerQuadrant.SCHEDULE -> TaskPriority.P2
        EisenhowerQuadrant.DELEGATE -> TaskPriority.P3
        EisenhowerQuadrant.ELIMINATE -> TaskPriority.P4
    }
}

enum class FocusMode(val label: String, val defaultSeconds: Int) {
    POMODORO("Pomodoro (25m)", 25 * 60),
    SHORT_BREAK("Short Break (5m)", 5 * 60),
    LONG_BREAK("Long Break (15m)", 15 * 60),
    STOPWATCH("Stopwatch", 0)
}

/**
 * Snapshot state persisted in preferences/SavedStateHandle so Focus Timer
 * remains accurate across app backgrounding and process recreation.
 */
data class FocusTimerSnapshot(
    val mode: FocusMode = FocusMode.POMODORO,
    val isRunning: Boolean = false,
    val strictMode: Boolean = false,
    val startedAtEpochMs: Long = 0L,
    val targetEndEpochMs: Long = 0L,
    val pausedElapsedSeconds: Int = 0,
    val linkedTaskId: Long? = null,
    val linkedHabitId: Long? = null,
    val label: String = ""
) {
    fun computeRemainingSeconds(nowEpochMs: Long = System.currentTimeMillis()): Int {
        if (mode == FocusMode.STOPWATCH) return 0
        return if (isRunning) {
            ((targetEndEpochMs - nowEpochMs) / 1000L).toInt().coerceAtLeast(0)
        } else {
            (mode.defaultSeconds - pausedElapsedSeconds).coerceAtLeast(0)
        }
    }

    fun computeElapsedSeconds(nowEpochMs: Long = System.currentTimeMillis()): Int {
        return if (isRunning) {
            val raw = ((nowEpochMs - startedAtEpochMs) / 1000L).toInt().coerceAtLeast(0)
            if (mode == FocusMode.STOPWATCH) raw else raw.coerceAtMost(mode.defaultSeconds)
        } else {
            pausedElapsedSeconds.coerceAtLeast(0)
        }
    }
}
