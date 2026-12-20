package com.example.domain.task

import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.domain.recurrence.RecurrenceEngine
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

enum class SmartTaskList(val label: String) {
    ALL("All"),
    TODAY("Today"),
    TOMORROW("Tomorrow"),
    UPCOMING_7_DAYS("Upcoming 7 Days"),
    OVERDUE("Overdue"),
    NO_DATE("No Date"),
    COMPLETED("Completed")
}

enum class FilterLogicOperator { AND, OR }

enum class FilterField(val label: String) {
    PRIORITY("Priority"),
    PROJECT("Project"),
    TAG("Tag"),
    CATEGORY("Category"),
    STATUS("Status"),
    DUE_DATE("Due Date"),
    TITLE_CONTAINS("Title contains")
}

enum class FilterOperator(val label: String) {
    EQUALS("is"),
    NOT_EQUALS("is not"),
    CONTAINS("contains"),
    BEFORE("before"),
    AFTER("after")
}

data class FilterCondition(
    val field: FilterField,
    val operator: FilterOperator = FilterOperator.EQUALS,
    val value: String
)

enum class TaskSortMode(val label: String) {
    DUE_DATE("Due Date"),
    PRIORITY("Priority"),
    TITLE("Title"),
    MANUAL("Manual Order")
}

enum class TaskGroupMode(val label: String) {
    NONE("None"),
    PROJECT("Project"),
    TAG("Tag"),
    DATE("Date")
}

object TaskFilterEngine {

    fun serializeConditions(conditions: List<FilterCondition>): String {
        val arr = JSONArray()
        conditions.forEach { c ->
            arr.put(JSONObject().apply {
                put("field", c.field.name)
                put("operator", c.operator.name)
                put("value", c.value)
            })
        }
        return arr.toString()
    }

    fun parseConditions(json: String): List<FilterCondition> {
        if (json.isBlank() || json == "[]") return emptyList()
        return try {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val field = runCatching { FilterField.valueOf(obj.getString("field")) }.getOrNull() ?: continue
                    val op = runCatching { FilterOperator.valueOf(obj.optString("operator", "EQUALS")) }.getOrDefault(FilterOperator.EQUALS)
                    add(FilterCondition(field, op, obj.optString("value", "")))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun filterBySmartList(
        tasks: List<TaskItem>,
        smartList: SmartTaskList,
        todayIso: String
    ): List<TaskItem> {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val tomorrowIso = today.plusDays(1).toString()
        val weekEndIso = today.plusDays(7).toString()
        return tasks.filter { task ->
            if (task.isArchived) return@filter false
            val isCompleted = task.isOneTimeCompleted || RecurrenceEngine.isCompletedOnDate(task, todayIso)
            when (smartList) {
                SmartTaskList.ALL -> true
                SmartTaskList.TODAY -> !isCompleted && task.dueDateIso == todayIso
                SmartTaskList.TOMORROW -> !isCompleted && task.dueDateIso == tomorrowIso
                SmartTaskList.UPCOMING_7_DAYS -> !isCompleted && task.dueDateIso.isNotBlank() &&
                    task.dueDateIso >= todayIso && task.dueDateIso <= weekEndIso
                SmartTaskList.OVERDUE -> !isCompleted && task.dueDateIso.isNotBlank() && task.dueDateIso < todayIso
                SmartTaskList.NO_DATE -> !isCompleted && task.dueDateIso.isBlank()
                SmartTaskList.COMPLETED -> isCompleted
            }
        }
    }

    fun applyConditions(
        tasks: List<TaskItem>,
        logic: FilterLogicOperator,
        conditions: List<FilterCondition>,
        todayIso: String
    ): List<TaskItem> {
        if (conditions.isEmpty()) return tasks
        return tasks.filter { task ->
            if (logic == FilterLogicOperator.AND) {
                conditions.all { matchesCondition(task, it, todayIso) }
            } else {
                conditions.any { matchesCondition(task, it, todayIso) }
            }
        }
    }

    private fun matchesCondition(task: TaskItem, cond: FilterCondition, todayIso: String): Boolean {
        val v = cond.value.trim()
        val rawMatch = when (cond.field) {
            FilterField.PRIORITY -> task.priority.name.equals(v, ignoreCase = true) ||
                task.priority.code.equals(v, ignoreCase = true)
            FilterField.PROJECT -> task.projectName?.equals(v, ignoreCase = true) == true ||
                task.projectId?.toString() == v
            FilterField.TAG -> task.labels.any { it.name.equals(v, ignoreCase = true) }
            FilterField.CATEGORY -> task.category.equals(v, ignoreCase = true)
            FilterField.STATUS -> {
                val done = task.isOneTimeCompleted || RecurrenceEngine.isCompletedOnDate(task, todayIso)
                when (v.uppercase()) {
                    "COMPLETED", "DONE" -> done
                    "PENDING", "OPEN" -> !done
                    else -> false
                }
            }
            FilterField.DUE_DATE -> when (cond.operator) {
                FilterOperator.BEFORE -> task.dueDateIso.isNotBlank() && task.dueDateIso < v
                FilterOperator.AFTER -> task.dueDateIso.isNotBlank() && task.dueDateIso > v
                else -> task.dueDateIso == v
            }
            FilterField.TITLE_CONTAINS -> task.title.contains(v, ignoreCase = true)
        }
        return if (cond.operator == FilterOperator.NOT_EQUALS) !rawMatch else rawMatch
    }

    fun sortTasks(
        tasks: List<TaskItem>,
        mode: TaskSortMode,
        manualOrderMap: Map<Long, Int> = emptyMap()
    ): List<TaskItem> {
        return when (mode) {
            TaskSortMode.DUE_DATE -> tasks.sortedWith(
                compareBy<TaskItem> { it.dueDateIso.ifBlank { "9999-12-31" } }
                    .thenBy { priorityRank(it.priority) }
            )
            TaskSortMode.PRIORITY -> tasks.sortedWith(
                compareBy<TaskItem> { priorityRank(it.priority) }
                    .thenBy { it.dueDateIso.ifBlank { "9999-12-31" } }
            )
            TaskSortMode.TITLE -> tasks.sortedBy { it.title.lowercase() }
            TaskSortMode.MANUAL -> tasks.sortedWith(
                compareBy<TaskItem> { manualOrderMap[it.id] ?: 0 }.thenBy { it.id }
            )
        }
    }

    fun groupTasks(tasks: List<TaskItem>, mode: TaskGroupMode): Map<String, List<TaskItem>> {
        return when (mode) {
            TaskGroupMode.NONE -> mapOf("Tasks" to tasks)
            TaskGroupMode.PROJECT -> tasks.groupBy { it.projectName ?: "No Project" }.toSortedMap()
            TaskGroupMode.TAG -> {
                val map = linkedMapOf<String, MutableList<TaskItem>>()
                tasks.forEach { task ->
                    if (task.labels.isEmpty()) {
                        map.getOrPut("Untagged") { mutableListOf() }.add(task)
                    } else {
                        task.labels.forEach { label ->
                            map.getOrPut("#${label.name}") { mutableListOf() }.add(task)
                        }
                    }
                }
                map
            }
            TaskGroupMode.DATE -> tasks.groupBy { it.dueDateIso.ifBlank { "No Date" } }.toSortedMap()
        }
    }

    fun priorityRank(p: TaskPriority): Int = when (p) {
        TaskPriority.P1, TaskPriority.URGENT -> 0
        TaskPriority.P2, TaskPriority.HIGH -> 1
        TaskPriority.P3, TaskPriority.MEDIUM -> 2
        TaskPriority.P4, TaskPriority.LOW -> 3
    }
}
