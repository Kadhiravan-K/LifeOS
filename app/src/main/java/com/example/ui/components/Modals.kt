package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardOptions
import com.example.domain.model.ChallengeResetPreview
import com.example.domain.model.ChallengeState
import com.example.domain.model.DefaultTaskCategories
import com.example.domain.model.HabitItem
import com.example.domain.model.RecurrenceType
import com.example.domain.model.Subtask
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.domain.reset.ResetSecurityPolicy
import com.example.domain.schedule.ScheduleConflictEngine
import com.example.utils.DateUtils

val QuickEmojis = listOf(
    "✅", "⚡", "🎯", "🌅", "👤", "💼", "🏠", "💰",
    "📚", "🏥", "🛒", "👨‍👩‍👧", "📅", "🔥", "🚀", "💡",
    "🧘", "🏃", "💧", "📖", "😴", "🧺", "🧹", "🚿",
    "💆‍♂️", "🪥", "🍎", "🥗", "🏋️", "✍️", "🎯", "🛡️"
)

val WeekDaysList = listOf(
    "MONDAY" to "Mon",
    "TUESDAY" to "Tue",
    "WEDNESDAY" to "Wed",
    "THURSDAY" to "Thu",
    "FRIDAY" to "Fri",
    "SATURDAY" to "Sat",
    "SUNDAY" to "Sun"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditModal(
    initialTask: TaskItem? = null,
    existingTasksOnDate: List<TaskItem> = emptyList(),
    defaultDateIso: String = DateUtils.todayString(),
    onDismiss: () -> Unit,
    onSaveOccurrenceOnly: ((
        title: String,
        emoji: String,
        description: String,
        category: String,
        priority: TaskPriority,
        dueTime: String?,
        durationMinutes: Int,
        subtasks: List<Subtask>,
        notes: String,
        isReminderEnabled: Boolean,
        reminderMinutesBefore: Int
    ) -> Unit)? = null,
    onSave: (
        title: String,
        emoji: String,
        description: String,
        category: String,
        priority: TaskPriority,
        dueDateIso: String,
        dueTime: String?,
        durationMinutes: Int,
        recurrenceType: RecurrenceType,
        recurrenceInterval: Int,
        recurrenceDaysOfWeek: List<String>,
        recurrenceEndDateIso: String?,
        subtasks: List<Subtask>,
        notes: String,
        isReminderEnabled: Boolean,
        reminderMinutesBefore: Int
    ) -> Unit
) {
    var editScope by remember { mutableStateOf("ALL") }
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var emoji by remember { mutableStateOf(initialTask?.emoji ?: "✅") }
    var description by remember { mutableStateOf(initialTask?.description ?: "") }
    var category by remember { mutableStateOf(initialTask?.category ?: "Habits & Daily Routine") }
    var priority by remember { mutableStateOf(initialTask?.priority ?: TaskPriority.MEDIUM) }
    var dueDateIso by remember { mutableStateOf(initialTask?.dueDateIso ?: defaultDateIso) }
    var dueTime by remember { mutableStateOf(initialTask?.dueTime ?: "") }
    var durationMinutes by remember { mutableStateOf(initialTask?.durationMinutes ?: 30) }
    var recurrenceType by remember { mutableStateOf(initialTask?.recurrenceType ?: RecurrenceType.NONE) }
    var recurrenceInterval by remember { mutableStateOf(initialTask?.recurrenceInterval?.toString() ?: "1") }
    var recurrenceEndDateIso by remember { mutableStateOf(initialTask?.recurrenceEndDateIso ?: "") }

    var isReminderEnabled by remember { mutableStateOf(initialTask?.isReminderEnabled ?: false) }
    var reminderMinutesBefore by remember { mutableStateOf(initialTask?.reminderMinutesBefore ?: 0) }
    var notes by remember { mutableStateOf(initialTask?.notes ?: "") }

    val selectedDays = remember {
        mutableStateListOf<String>().apply {
            addAll(initialTask?.recurrenceDaysOfWeek ?: emptyList())
        }
    }

    val subtasks = remember {
        mutableStateListOf<Subtask>().apply {
            addAll(initialTask?.subtasks ?: emptyList())
        }
    }
    var newSubtaskText by remember { mutableStateOf("") }
    var isTitleError by remember { mutableStateOf(false) }

    // Live conflict detection preview
    val conflicts by remember(title, dueTime, durationMinutes, dueDateIso, category) {
        derivedStateOf {
            if (dueTime.isNotBlank()) {
                val candidate = TaskItem(
                    id = initialTask?.id ?: 0L,
                    title = title,
                    category = category,
                    dueDateIso = dueDateIso,
                    dueTime = dueTime,
                    durationMinutes = durationMinutes
                )
                ScheduleConflictEngine.detectConflicts(
                    task = candidate,
                    existingTasksOnDate = existingTasksOnDate,
                    targetDateIso = dueDateIso
                )
            } else {
                emptyList()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialTask == null) "New Task" else "Edit Task",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Live Conflict Warning Banner if conflicts detected
                if (conflicts.isNotEmpty()) {
                    val conflict = conflicts.first()
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = "Conflict",
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = conflict.message,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF92400E)
                                )
                            }
                            if (conflict.suggestedTime != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { dueTime = conflict.suggestedTime },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("Apply Suggestion: ${conflict.suggestedTime}", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Edit Recurring Task Scope (if editing an existing recurring task)
                if (initialTask != null && initialTask.recurrenceType != RecurrenceType.NONE && onSaveOccurrenceOnly != null) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Apply Changes To",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = editScope == "ALL",
                                    onClick = { editScope = "ALL" },
                                    label = { Text("All Occurrences", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = editScope == "THIS",
                                    onClick = { editScope = "THIS" },
                                    label = { Text("This Occurrence ($defaultDateIso)", fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }

                // Emoji quick bar
                Text("Select Emoji", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickEmojis.take(16).forEach { em ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (emoji == em) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { emoji = em }
                        ) {
                            Text(text = em, fontSize = 16.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Title Input
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) isTitleError = false
                    },
                    label = { Text("Task Title *") },
                    isError = isTitleError,
                    supportingText = if (isTitleError) { { Text("Title cannot be empty") } } else null,
                    leadingIcon = { Text(emoji, fontSize = 20.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_input_title")
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Description Input
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Priority Selection
                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.displayName, fontSize = 12.sp) },
                            modifier = Modifier.testTag("priority_chip_${p.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Category Selection
                Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DefaultTaskCategories.list.forEach { cat ->
                        FilterChip(
                            selected = category == cat.name,
                            onClick = { category = cat.name },
                            label = { Text("${cat.emoji} ${cat.name}", fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Due Date & Time
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        LifeDatePickerField(
                            selectedDateIso = dueDateIso,
                            onDateSelected = { dueDateIso = it },
                            label = "Due Date",
                            isNullable = true,
                            onClear = { dueDateIso = "" }
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        LifeTimePickerField(
                            time = dueTime.ifBlank { null },
                            onTimeSelected = { dueTime = it },
                            onClear = { dueTime = "" },
                            label = "Due Time",
                            placeholder = "Set time"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Duration Selector
                Text("Duration", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(15 to "15m", 30 to "30m", 45 to "45m", 60 to "1h", 90 to "1.5h", 120 to "2h").forEach { (mins, label) ->
                        FilterChip(
                            selected = durationMinutes == mins,
                            onClick = { durationMinutes = mins },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Recurrence Selection
                Text("Recurrence", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RecurrenceType.entries.forEach { rec ->
                        FilterChip(
                            selected = recurrenceType == rec,
                            onClick = { recurrenceType = rec },
                            label = { Text(rec.displayName, fontSize = 11.sp) }
                        )
                    }
                }

                // If Selected Weekdays, select weekdays
                if (recurrenceType == RecurrenceType.SELECTED_WEEKDAYS || recurrenceType == RecurrenceType.WEEKLY) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Select Weekdays", style = MaterialTheme.typography.labelSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WeekDaysList.forEach { (dayKey, dayShort) ->
                            val isSelected = selectedDays.contains(dayKey)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) selectedDays.remove(dayKey) else selectedDays.add(dayKey)
                                },
                                label = { Text(dayShort, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                // If interval needed (EVERY_N_DAYS, EVERY_N_WEEKS, EVERY_N_MONTHS)
                if (recurrenceType == RecurrenceType.EVERY_N_DAYS || recurrenceType == RecurrenceType.EVERY_N_WEEKS || recurrenceType == RecurrenceType.EVERY_N_MONTHS) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = recurrenceInterval,
                        onValueChange = { recurrenceInterval = it.filter { char -> char.isDigit() } },
                        label = { Text("Repeat interval N") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Optional Recurrence End Date
                if (recurrenceType != RecurrenceType.NONE) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LifeDatePickerField(
                        selectedDateIso = recurrenceEndDateIso,
                        onDateSelected = { recurrenceEndDateIso = it },
                        label = "Recurrence End Date",
                        isNullable = true,
                        onClear = { recurrenceEndDateIso = "" },
                        placeholder = "No end date",
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Reminder Settings
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enable Reminder Notification", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = isReminderEnabled,
                        onCheckedChange = { isReminderEnabled = it }
                    )
                }

                if (isReminderEnabled) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(0 to "At time", 10 to "10m before", 15 to "15m before", 30 to "30m before").forEach { (offset, label) ->
                            FilterChip(
                                selected = reminderMinutesBefore == offset,
                                onClick = { reminderMinutesBefore = offset },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Subtasks Manager
                Text("Subtasks", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newSubtaskText,
                        onValueChange = { newSubtaskText = it },
                        label = { Text("Add subtask") },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (newSubtaskText.isNotBlank()) {
                                subtasks.add(
                                    Subtask(
                                        id = System.currentTimeMillis().toString(),
                                        title = newSubtaskText.trim(),
                                        isCompleted = false
                                    )
                                )
                                newSubtaskText = ""
                            }
                        }
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Subtask")
                    }
                }

                subtasks.forEachIndexed { index, sub ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Text("• ${sub.title}", fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = { subtasks.removeAt(index) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Notes Field
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Personal Notes & Checkpoints") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        isTitleError = true
                        return@Button
                    }
                    if (editScope == "THIS" && onSaveOccurrenceOnly != null) {
                        onSaveOccurrenceOnly(
                            title.trim(),
                            emoji,
                            description.trim(),
                            category,
                            priority,
                            if (dueTime.isBlank()) null else dueTime.trim(),
                            durationMinutes,
                            subtasks.toList(),
                            notes.trim(),
                            isReminderEnabled,
                            reminderMinutesBefore
                        )
                    } else {
                        val intervalInt = recurrenceInterval.toIntOrNull() ?: 1
                        onSave(
                            title.trim(),
                            emoji,
                            description.trim(),
                            category,
                            priority,
                            dueDateIso,
                            if (dueTime.isBlank()) null else dueTime.trim(),
                            durationMinutes,
                            recurrenceType,
                            intervalInt,
                            selectedDays.toList(),
                            if (recurrenceEndDateIso.isBlank()) null else recurrenceEndDateIso.trim(),
                            subtasks.toList(),
                            notes.trim(),
                            isReminderEnabled,
                            reminderMinutesBefore
                        )
                    }
                },
                modifier = Modifier.testTag("task_save_button")
            ) {
                Text(if (editScope == "THIS") "Save This Date" else "Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

data class HabitEditV402Config(
    val habitType: String = "BINARY",
    val unit: String = "",
    val targetValue: Double = 1.0,
    val targetOperator: String = "AT_LEAST",
    val frequencyType: String = "DAILY",
    val frequencyCount: Int = 1,
    val frequencyDays: String = ""
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitEditModal(
    initialHabit: HabitItem? = null,
    initialV402Config: HabitEditV402Config? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, emoji: String, description: String, reminderTime: String?) -> Unit,
    onSaveV402Config: ((HabitEditV402Config) -> Unit)? = null
) {
    var title by remember { mutableStateOf(initialHabit?.title ?: "") }
    var emoji by remember { mutableStateOf(initialHabit?.emoji ?: "✨") }
    var customEmojiText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf(initialHabit?.description ?: "") }
    var reminderTime by remember { mutableStateOf(initialHabit?.reminderTime ?: "") }
    var isTitleError by remember { mutableStateOf(false) }

    // v4.0.2 habit type, measurement & schedule configuration
    var habitType by remember { mutableStateOf(initialV402Config?.habitType ?: "BINARY") }
    var unit by remember { mutableStateOf(initialV402Config?.unit ?: "") }
    var targetValueText by remember {
        val v = initialV402Config?.targetValue ?: 1.0
        mutableStateOf(if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString())
    }
    var targetOperator by remember { mutableStateOf(initialV402Config?.targetOperator ?: "AT_LEAST") }
    var frequencyType by remember { mutableStateOf(initialV402Config?.frequencyType ?: "DAILY") }
    var frequencyCountText by remember { mutableStateOf((initialV402Config?.frequencyCount ?: 1).toString()) }
    var selectedDays by remember {
        val initial = (initialV402Config?.frequencyDays ?: "")
            .split(',')
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .toSet()
        mutableStateOf(if (initial.isNotEmpty()) initial else setOf("MONDAY", "WEDNESDAY", "FRIDAY"))
    }

    val weekdayChips = listOf(
        "MONDAY" to "M",
        "TUESDAY" to "T",
        "WEDNESDAY" to "W",
        "THURSDAY" to "T",
        "FRIDAY" to "F",
        "SATURDAY" to "S",
        "SUNDAY" to "S"
    )
    val unitPresets = listOf("ml", "L", "mins", "hrs", "pages", "steps", "km", "glasses", "reps")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                        Column {
                            Text(
                                text = if (initialHabit == null) "New Habit" else "Edit Habit",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Build consistency with type, target & schedule",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Identity & Emoji Section
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Identity & Icon", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                QuickEmojis.forEach { em ->
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (emoji == em) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surface
                                            )
                                            .clickable { emoji = em }
                                    ) {
                                        Text(text = em, fontSize = 18.sp)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                OutlinedTextField(
                                    value = customEmojiText,
                                    onValueChange = { value ->
                                        val trimmed = value.take(4)
                                        customEmojiText = trimmed
                                        if (trimmed.isNotBlank()) emoji = trimmed.trim()
                                    },
                                    label = { Text("Emoji") },
                                    placeholder = { Text(emoji) },
                                    singleLine = true,
                                    modifier = Modifier.width(84.dp)
                                )
                                OutlinedTextField(
                                    value = title,
                                    onValueChange = {
                                        title = it
                                        if (it.isNotBlank()) isTitleError = false
                                    },
                                    label = { Text("Habit Title *") },
                                    placeholder = { Text("e.g. Morning Walk") },
                                    isError = isTitleError,
                                    supportingText = if (isTitleError) { { Text("Title cannot be empty") } } else null,
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Why this habit matters (Optional)") },
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Habit Type & Target Section
                    if (onSaveV402Config != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Habit Type & Target", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        "BINARY" to "✓ Yes / No",
                                        "NEGATIVE" to "🚫 Avoidance",
                                        "MEASURABLE" to "📏 Measurable"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = habitType == key,
                                            onClick = { habitType = key },
                                            label = { Text(label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                if (habitType == "NEGATIVE") {
                                    Text(
                                        "Track days you avoid this habit (e.g. no sugar, no late scrolling).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (habitType == "MEASURABLE") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = targetValueText,
                                            onValueChange = { targetValueText = it },
                                            label = { Text("Target") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = unit,
                                            onValueChange = { unit = it },
                                            label = { Text("Unit") },
                                            placeholder = { Text("ml, mins…") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        unitPresets.forEach { preset ->
                                            FilterChip(
                                                selected = unit.equals(preset, ignoreCase = true),
                                                onClick = { unit = preset },
                                                label = { Text(preset, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("AT_LEAST" to "≥ At least", "AT_MOST" to "≤ At most", "EXACT" to "= Exact").forEach { (opKey, opLabel) ->
                                            FilterChip(
                                                selected = targetOperator == opKey,
                                                onClick = { targetOperator = opKey },
                                                label = { Text(opLabel, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Schedule Section
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Frequency & Schedule", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        "DAILY" to "Daily",
                                        "X_PER_WEEK" to "X / week",
                                        "SELECTED_DAYS" to "Weekdays",
                                        "EVERY_X_DAYS" to "Every X days"
                                    ).forEach { (fKey, fLabel) ->
                                        FilterChip(
                                            selected = frequencyType == fKey,
                                            onClick = { frequencyType = fKey },
                                            label = { Text(fLabel, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                if (frequencyType == "X_PER_WEEK" || frequencyType == "EVERY_X_DAYS") {
                                    OutlinedTextField(
                                        value = frequencyCountText,
                                        onValueChange = { v -> frequencyCountText = v.filter { it.isDigit() }.take(3) },
                                        label = { Text(if (frequencyType == "X_PER_WEEK") "Times per week (1–7)" else "Repeat every X days") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (frequencyType == "SELECTED_DAYS") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        weekdayChips.forEach { (dayKey, shortLabel) ->
                                            val isSelected = selectedDays.contains(dayKey)
                                            Surface(
                                                onClick = {
                                                    selectedDays = if (isSelected && selectedDays.size > 1) {
                                                        selectedDays - dayKey
                                                    } else {
                                                        selectedDays + dayKey
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isSelected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.outlineVariant
                                                ),
                                                modifier = Modifier.weight(1f).height(38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = shortLabel,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Reminder Section
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Daily Reminder", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            LifeTimePickerField(
                                time = reminderTime.ifBlank { null },
                                onTimeSelected = { reminderTime = it },
                                onClear = { reminderTime = "" },
                                label = "Reminder Time (Optional)",
                                placeholder = "No reminder set",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                // Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (title.isBlank()) {
                                isTitleError = true
                                return@Button
                            }
                            val safeTarget = targetValueText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
                            val safeFreqCount = when (frequencyType) {
                                "X_PER_WEEK" -> (frequencyCountText.toIntOrNull() ?: 1).coerceIn(1, 7)
                                else -> (frequencyCountText.toIntOrNull() ?: 1).coerceAtLeast(1)
                            }
                            onSaveV402Config?.invoke(
                                HabitEditV402Config(
                                    habitType = habitType,
                                    unit = if (habitType == "MEASURABLE") unit.trim() else "",
                                    targetValue = if (habitType == "MEASURABLE") safeTarget else 1.0,
                                    targetOperator = if (habitType == "MEASURABLE") targetOperator else "AT_LEAST",
                                    frequencyType = frequencyType,
                                    frequencyCount = safeFreqCount,
                                    frequencyDays = if (frequencyType == "SELECTED_DAYS") selectedDays.joinToString(",") else ""
                                )
                            )
                            onSave(
                                title.trim(),
                                emoji,
                                description.trim(),
                                if (reminderTime.isBlank()) null else reminderTime.trim()
                            )
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (initialHabit == null) "Create Habit" else "Save Changes")
                    }
                }
            }
        }
    }
}

/**
 * Secure confirmation modal for resetting the 75-Day Challenge.
 * Built on [SecureConfirmationDialog] and [LifeDatePickerField] so destructive styling,
 * haptic warning, and username confirmation are handled by the shared safety component.
 */
@Composable
fun ResetChallengeConfirmationDialog(
    challengeState: ChallengeState,
    activeProfileName: String? = null,
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmReset: (newStartDateIso: String) -> Unit
) {
    val today = remember { DateUtils.todayString() }
    var startDateIso by remember { mutableStateOf(today) }
    val preview = remember(challengeState, startDateIso) {
        ChallengeResetPreview.build(challengeState, startDateIso)
    }
    val requiredPhrase = remember(activeProfileName) {
        ResetSecurityPolicy.getRequiredConfirmationPhrase(activeProfileName)
    }

    SecureConfirmationDialog(
        title = "Reset 75-Day Challenge?",
        message = "This will erase your current challenge progress and restart your ${challengeState.targetDays}-day cycle from Day 1.",
        consequenceText = "Irreversible: ${preview.completedDaysToClear} completed day(s), ${preview.loggedDaysToClear} daily log(s), and your ${preview.currentStreakToReset}-day streak will be permanently lost.",
        requiredConfirmationPhrase = requiredPhrase,
        confirmLabel = if (isLoading) "Resetting..." else "Reset Challenge",
        cancelLabel = "Cancel",
        isDestructive = true,
        isLoading = isLoading,
        icon = Icons.Default.RestartAlt,
        extraContent = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Detailed Impact Breakdown
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("challenge_reset_consequences_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "What Changes on Reset",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        ResetDetailLine(
                            label = "Cleared data:",
                            value = "All daily rule check-offs (${preview.loggedDaysToClear} logged day(s)) and active challenge notifications."
                        )
                        ResetDetailLine(
                            label = "Completed days lost:",
                            value = "${preview.completedDaysToClear} completed day(s) will be permanently erased."
                        )
                        ResetDetailLine(
                            label = "Streak & progress:",
                            value = "Your ${preview.currentStreakToReset}-day streak and ${preview.currentProgressPercent}% progress restart to 0 from Day 1."
                        )
                        ResetDetailLine(
                            label = "Start & end dates:",
                            value = "Changes from ${DateUtils.formatDisplayDate(preview.previousStartDateIso)} to ${DateUtils.formatDisplayDate(preview.newStartDateIso)} (Ends ${DateUtils.formatDisplayDate(preview.newEndDateIso)})."
                        )
                        ResetDetailLine(
                            label = "Kept intact:",
                            value = "Your ${preview.preservedRulesCount} challenge rule(s), tasks, habits, projects, earned XP, and other profiles remain safe."
                        )
                    }
                }

                // New Start Date Selector
                LifeDatePickerField(
                    selectedDateIso = startDateIso,
                    onDateSelected = { startDateIso = it },
                    label = "New Day 1 Start Date",
                    enabled = !isLoading,
                    modifier = Modifier.testTag("challenge_reset_start_date_picker")
                )

                val yesterday = remember(today) { DateUtils.addDays(today, -1) }
                val tomorrow = remember(today) { DateUtils.addDays(today, 1) }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    listOf("Today" to today, "Yesterday" to yesterday, "Tomorrow" to tomorrow).forEach { (lbl, dVal) ->
                        FilterChip(
                            selected = startDateIso == dVal,
                            enabled = !isLoading,
                            onClick = { startDateIso = dVal },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        onConfirm = { onConfirmReset(preview.newStartDateIso) },
        onDismiss = onDismiss
    )
}

@Composable
private fun ResetDetailLine(
    label: String,
    value: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun RestartChallengeDialog(
    challengeState: ChallengeState? = null,
    activeProfileName: String? = null,
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmRestart: (newStartDateIso: String) -> Unit
) {
    val fallbackState = challengeState ?: ChallengeState(
        startDateIso = DateUtils.todayString(),
        rules = com.example.domain.model.DefaultChallengeRules.list
    )
    ResetChallengeConfirmationDialog(
        challengeState = fallbackState,
        activeProfileName = activeProfileName,
        isLoading = isLoading,
        onDismiss = onDismiss,
        onConfirmReset = onConfirmRestart
    )
}

@Composable
fun BulkActionConfirmDialog(
    actionName: String,
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$actionName $count Tasks?") },
        text = {
            Text("Are you sure you want to $actionName $count selected tasks? This operation cannot be easily undone.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (actionName.contains("Delete", ignoreCase = true))
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.buttonColors()
            ) {
                Text(actionName)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
