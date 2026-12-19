package com.example.ui.screens.calendar

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import androidx.compose.ui.draw.drawBehind
import com.example.domain.model.RecurrenceType
import com.example.domain.recurrence.RecurrenceEngine
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.example.ui.components.TaskGridCard
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.SchedulingMode
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.domain.schedule.ScheduleConflict
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RescheduleDialog
import com.example.ui.components.TaskAdvancedEditorSheet
import com.example.ui.components.TaskCard
import com.example.ui.components.TaskHistoryDialog
import com.example.ui.viewmodel.CalendarUiState
import com.example.ui.viewmodel.LifeViewModel
import com.example.utils.DateUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: LifeViewModel,
    uiState: CalendarUiState,
    modifier: Modifier = Modifier
) {
    var showTaskModal by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var taskToReschedule by remember { mutableStateOf<TaskItem?>(null) }
    var historyTask by remember { mutableStateOf<TaskItem?>(null) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var isMonthExpanded by remember { mutableStateOf(true) }

    val todayStr = DateUtils.todayString()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())

    val tasksUiState by viewModel.tasksUiState.collectAsStateWithLifecycle()
    val allTasksList by viewModel.allTasks.collectAsStateWithLifecycle()
    val projects = tasksUiState.projects
    val labels = tasksUiState.labels
    val visibleDates = remember(uiState.monthGridDates, uiState.weekDates, uiState.threeDayDates, uiState.selectedDateIso) {
        (uiState.monthGridDates + uiState.weekDates + uiState.threeDayDates + listOf(uiState.selectedDateIso))
            .filter { it.isNotBlank() }
            .toSet()
    }
    val datesWithTasks = if (uiState.datesWithTasks.isNotEmpty()) {
        uiState.datesWithTasks
    } else {
        remember(allTasksList, visibleDates) {
            // Issue #7: Filter out daily recurring background tasks from calendar dots
            val indicatorTasks = allTasksList.filter { task ->
                if (task.isArchived) return@filter false
                val isDailyRecurring = task.recurrenceType == RecurrenceType.DAILY ||
                        (task.recurrenceType == RecurrenceType.CUSTOM && task.recurrenceUnit.equals("DAYS", ignoreCase = true) && task.recurrenceInterval == 1)
                !isDailyRecurring
            }
            visibleDates.filter { dateIso ->
                indicatorTasks.any { task ->
                    RecurrenceEngine.isTaskScheduledOnDate(task, dateIso)
                }
            }.toSet()
        }
    }

    val datesWithRecurringTasks = remember(allTasksList, visibleDates) {
        val recurringTasks = allTasksList.filter { task ->
            if (task.isArchived || task.recurrenceType == RecurrenceType.NONE) return@filter false
            val isDaily = task.recurrenceType == RecurrenceType.DAILY ||
                    (task.recurrenceType == RecurrenceType.CUSTOM && task.recurrenceUnit.equals("DAYS", ignoreCase = true) && task.recurrenceInterval == 1)
            !isDaily
        }
        visibleDates.filter { dateIso ->
            recurringTasks.any { task ->
                RecurrenceEngine.isTaskScheduledOnDate(task, dateIso)
            }
        }.toSet()
    }

    val (rangeStartDate, rangeEndDate) = if (uiState.viewMode == "THREE_DAY" && uiState.threeDayDates.size >= 2) {
        Pair(uiState.threeDayDates.first(), uiState.threeDayDates.last())
    } else {
        Pair(null, null)
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTask = null
                    showTaskModal = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_calendar_add_task")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Task to Date")
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("calendar_screen")
        ) {
            // Header: Title & Fast Jump Navigation
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.clickable { showDatePickerDialog = true }) {
                    Text(
                        text = when (uiState.viewMode) {
                            "DAY" -> DateUtils.formatDisplayDate(uiState.selectedDateIso)
                            "THREE_DAY" -> "3-Day Plan (${uiState.threeDayDates.firstOrNull() ?: ""} – ${uiState.threeDayDates.lastOrNull() ?: ""})"
                            "AGENDA" -> "Agenda View"
                            else -> uiState.monthYearTitle
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (uiState.selectedDateIso == todayStr) "Today • Tap date to jump" else "Selected: ${uiState.selectedDateIso} • Tap to jump",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.selectCalendarDate(todayStr) }) {
                        Icon(imageVector = Icons.Default.Today, contentDescription = "Jump to Today")
                    }
                    IconButton(
                        onClick = {
                            when (uiState.viewMode) {
                                "DAY" -> viewModel.previousCalendarDay()
                                "THREE_DAY" -> viewModel.selectCalendarDate(DateUtils.addDays(uiState.selectedDateIso, -3))
                                "WEEK" -> viewModel.previousCalendarWeek()
                                else -> viewModel.previousCalendarMonth()
                            }
                        }
                    ) {
                        Icon(imageVector = Icons.Default.ChevronLeft, contentDescription = "Previous")
                    }
                    IconButton(
                        onClick = {
                            when (uiState.viewMode) {
                                "DAY" -> viewModel.nextCalendarDay()
                                "THREE_DAY" -> viewModel.selectCalendarDate(DateUtils.addDays(uiState.selectedDateIso, 3))
                                "WEEK" -> viewModel.nextCalendarWeek()
                                else -> viewModel.nextCalendarMonth()
                            }
                        }
                    ) {
                        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Next")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // View Mode Chips: Day, 3-Day, Week, Month, Agenda
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Pair("DAY", "Day (Hourly)"),
                    Pair("THREE_DAY", "3-Day"),
                    Pair("WEEK", "Weekly"),
                    Pair("MONTH", "Monthly"),
                    Pair("AGENDA", "Agenda")
                ).forEach { (mode, label) ->
                    FilterChip(
                        selected = uiState.viewMode == mode,
                        onClick = { viewModel.setCalendarViewMode(mode) },
                        label = { Text(label, fontSize = 12.sp) },
                        modifier = Modifier.testTag("calendar_tab_$mode")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Conflict Warning Banner (Compact & Expandable)
            if (uiState.conflictsOnSelectedDate.isNotEmpty()) {
                var isAlertsExpanded by remember { mutableStateOf(false) }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clickable { isAlertsExpanded = !isAlertsExpanded }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = "Conflict",
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Schedule Alert (${uiState.conflictsOnSelectedDate.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E)
                                )
                            }
                            Text(
                                text = if (isAlertsExpanded) "Collapse ▲" else "View ▼",
                                fontSize = 11.sp,
                                color = Color(0xFF92400E),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (isAlertsExpanded) {
                            Spacer(modifier = Modifier.height(6.dp))
                            uiState.conflictsOnSelectedDate.forEach { conflict ->
                                Text(
                                    text = "• ${conflict.message}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF78350F)
                                )
                                if (conflict.suggestedTime != null) {
                                    Text(
                                        text = "   💡 Suggested slot: ${conflict.suggestedTime}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1E3A8A)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // View Mode Content
            when (uiState.viewMode) {
                "DAY" -> {
                    DayTimeBlockingView(
                        selectedDateIso = uiState.selectedDateIso,
                        tasks = uiState.tasksOnSelectedDate,
                        onTaskClick = { task ->
                            editingTask = task
                            showTaskModal = true
                        },
                        onToggleTask = { viewModel.toggleTaskCompletion(it.id, uiState.selectedDateIso) },
                        onReschedule = { taskToReschedule = it },
                        onHistory = { historyTask = it },
                        onSlotClick = { slotTime ->
                            editingTask = com.example.domain.model.TaskItem(
                                title = "",
                                dueDateIso = uiState.selectedDateIso,
                                dueTime = slotTime,
                                isAllDay = false,
                                durationMinutes = 30
                            )
                            showTaskModal = true
                        }
                    )
                }
                "THREE_DAY" -> {
                    ThreeDayGridView(
                        dates = uiState.threeDayDates,
                        tasks = uiState.tasksOnSelectedDate,
                        onTaskClick = { task ->
                            editingTask = task
                            showTaskModal = true
                        },
                        onToggleTask = { viewModel.toggleTaskCompletion(it.id, uiState.selectedDateIso) }
                    )
                }
                "WEEK" -> {
                    WeekStripView(
                        weekDates = uiState.weekDates,
                        selectedDate = uiState.selectedDateIso,
                        today = todayStr,
                        datesWithTasks = datesWithTasks,
                        datesWithRecurringTasks = datesWithRecurringTasks,
                        rangeStartDate = rangeStartDate,
                        rangeEndDate = rangeEndDate,
                        onSelectDate = { viewModel.selectCalendarDate(it) }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TaskListSection(
                        tasks = uiState.tasksOnSelectedDate,
                        selectedDateIso = uiState.selectedDateIso,
                        onTaskClick = { task ->
                            editingTask = task
                            showTaskModal = true
                        },
                        onToggleTask = { viewModel.toggleTaskCompletion(it.id, uiState.selectedDateIso) },
                        onReschedule = { taskToReschedule = it },
                        onHistory = { historyTask = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                "AGENDA" -> {
                    AgendaView(
                        tasks = tasksUiState.allTasks,
                        today = todayStr,
                        onTaskClick = { task ->
                            editingTask = task
                            showTaskModal = true
                        },
                        onToggleTask = { task, date ->
                            viewModel.toggleTaskCompletion(task.id, date)
                        }
                    )
                }
                else -> {
                    // "MONTH"
                    if (isMonthExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(viewModel) {
                                    var totalDragX = 0f
                                    var navigated = false
                                    val threshold = 72.dp.toPx()

                                    detectHorizontalDragGestures(
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            if (!navigated) {
                                                totalDragX += dragAmount
                                                if (abs(totalDragX) >= threshold) {
                                                    navigated = true
                                                    if (totalDragX < 0f) viewModel.nextCalendarMonth()
                                                    else viewModel.previousCalendarMonth()
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            totalDragX = 0f
                                            navigated = false
                                        },
                                        onDragCancel = {
                                            totalDragX = 0f
                                            navigated = false
                                        }
                                    )
                                }
                        ) {
                            MonthGridView(
                                monthDates = uiState.monthGridDates,
                                selectedDate = uiState.selectedDateIso,
                                today = todayStr,
                                monthIndex = uiState.currentMonthZeroIndexed,
                                datesWithTasks = datesWithTasks,
                                datesWithRecurringTasks = datesWithRecurringTasks,
                                rangeStartDate = rangeStartDate,
                                rangeEndDate = rangeEndDate,
                                firstDayOfWeek = uiState.firstDayOfWeek,
                                onSelectDate = { viewModel.selectCalendarDate(it) }
                            )
                        }
                    } else {
                        WeekStripView(
                            weekDates = uiState.weekDates,
                            selectedDate = uiState.selectedDateIso,
                            today = todayStr,
                            datesWithTasks = datesWithTasks,
                            datesWithRecurringTasks = datesWithRecurringTasks,
                            rangeStartDate = rangeStartDate,
                            rangeEndDate = rangeEndDate,
                            onSelectDate = { viewModel.selectCalendarDate(it) }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isMonthExpanded = !isMonthExpanded }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isMonthExpanded) "Collapse to Week ▲" else "Expand Month ▼",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    TaskListSection(
                        tasks = uiState.tasksOnSelectedDate,
                        selectedDateIso = uiState.selectedDateIso,
                        onTaskClick = { task ->
                            editingTask = task
                            showTaskModal = true
                        },
                        onToggleTask = { viewModel.toggleTaskCompletion(it.id, uiState.selectedDateIso) },
                        onReschedule = { taskToReschedule = it },
                        onHistory = { historyTask = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // Date Picker Dialog
    if (showDatePickerDialog) {
        DatePickerDialog(
            onDismissRequest = { showDatePickerDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val pickedIso = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .format(DateTimeFormatter.ISO_LOCAL_DATE)
                            viewModel.selectCalendarDate(pickedIso)
                        }
                        showDatePickerDialog = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePickerDialog = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Task Advanced Editor Sheet
    if (showTaskModal) {
        TaskAdvancedEditorSheet(
            task = editingTask,
            projects = projects,
            labels = labels,
            onCreateProject = { proj, cb ->
                viewModel.insertProject(proj) { newId -> cb(newId) }
            },
            onCreateLabel = { lbl, cb ->
                viewModel.insertLabel(lbl) { newId -> cb(newId) }
            },
            onSaveTask = { task ->
                viewModel.saveTaskItem(task)
                showTaskModal = false
                editingTask = null
            },
            onDismiss = {
                showTaskModal = false
                editingTask = null
            }
        )
    }

    if (taskToReschedule != null) {
        RescheduleDialog(
            task = taskToReschedule!!,
            initialDateIso = uiState.selectedDateIso,
            onDismiss = { taskToReschedule = null },
            onConfirm = { newDateIso ->
                viewModel.rescheduleOccurrence(taskToReschedule!!.id, uiState.selectedDateIso, newDateIso)
                taskToReschedule = null
            }
        )
    }

    if (historyTask != null) {
        TaskHistoryDialog(
            task = historyTask!!,
            onDismiss = { historyTask = null }
        )
    }
}

/**
 * Google Calendar-inspired 24-Hour Vertical Daily Timeline View (00:00 to 23:00).
 * Features:
 * - Full 24-hour vertical timeline grid
 * - Proportional duration-height event placement
 * - Overlapping event layout
 * - Current-time indicator (red line with live time badge and marker)
 * - Pinned All-Day tasks bar
 * - Clickable hourly slots for quick task creation
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayTimeBlockingView(
    selectedDateIso: String,
    tasks: List<TaskItem>,
    onTaskClick: (TaskItem) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onReschedule: (TaskItem) -> Unit,
    onHistory: (TaskItem) -> Unit,
    onSlotClick: (String) -> Unit = {}
) {
    val scrollState = rememberScrollState()
    val allDayTasks = tasks.filter { it.isAllDay || it.dueTime == null }
    val timedTasks = tasks.filter { !it.isAllDay && it.dueTime != null }
    val todayIso = com.example.utils.DateUtils.todayString()
    val isToday = selectedDateIso == todayIso
    val hourHeight = 64.dp
    val density = androidx.compose.ui.platform.LocalDensity.current

    // Auto-scroll to current hour or first event
    LaunchedEffect(selectedDateIso) {
        val targetHour = if (isToday) {
            java.time.LocalTime.now().hour
        } else {
            timedTasks.firstOrNull()?.dueTime?.substringBefore(":")?.toIntOrNull() ?: 8
        }
        val scrollPx = with(density) { ((targetHour - 1).coerceAtLeast(0) * hourHeight.toPx()).toInt() }
        scrollState.animateScrollTo(scrollPx)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("day_hourly_calendar_view")
    ) {
        // Pinned All-Day Tasks Section (Google Calendar Style)
        if (allDayTasks.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("all_day_tasks_bar")
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "All-Day (${allDayTasks.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        allDayTasks.forEach { task ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = task.priority.composeColor.copy(alpha = 0.15f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, task.priority.composeColor.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .clickable { onTaskClick(task) }
                                    .testTag("all_day_task_chip_${task.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    IconButton(
                                        onClick = { onToggleTask(task) },
                                        modifier = Modifier.size(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (task.isCompletedForDate || task.isOneTimeCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = "Toggle",
                                            tint = if (task.isCompletedForDate || task.isOneTimeCompleted) MaterialTheme.colorScheme.primary else task.priority.composeColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${task.emoji.ifBlank { "📌" }} ${task.title}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 24-Hour Vertical Time Grid (00:00 to 23:00)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            // Background Hourly Lines & Time Labels
            Column(modifier = Modifier.fillMaxWidth()) {
                for (hour in 0..23) {
                    val hourLabel = String.format(Locale.getDefault(), "%02d:00", hour)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(hourHeight)
                            .clickable { onSlotClick(hourLabel) }
                            .testTag("time_slot_$hourLabel")
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Text(
                                text = hourLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .width(50.dp)
                                    .padding(top = 2.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(72.dp))
            }

            // Current Time Indicator (Red line & circle when looking at today)
            if (isToday) {
                val now = java.time.LocalTime.now()
                val currentMinute = now.hour * 60 + now.minute
                val indicatorTop = hourHeight * (currentMinute.toFloat() / 60f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = indicatorTop)
                        .testTag("current_time_indicator")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .width(50.dp)
                                .padding(end = 4.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFFDC2626)
                            ) {
                                Text(
                                    text = String.format(Locale.getDefault(), "%02d:%02d", now.hour, now.minute),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDC2626))
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp)
                                .background(Color(0xFFDC2626))
                        )
                    }
                }
            }

            // Timed Tasks Layout with Overlap Handling
            val processedTimedTasks = remember(timedTasks) {
                val parsed = timedTasks.mapNotNull { task ->
                    val timeParts = task.dueTime?.split(":")
                    if (timeParts != null && timeParts.size >= 2) {
                        val h = timeParts[0].toIntOrNull() ?: 0
                        val m = timeParts[1].toIntOrNull() ?: 0
                        val startMin = h * 60 + m
                        val durMin = task.durationMinutes.coerceIn(15, 360)
                        val endMin = startMin + durMin
                        Triple(task, startMin, endMin)
                    } else null
                }.sortedBy { it.second }

                // Calculate overlap clusters
                parsed.map { current ->
                    val overlaps = parsed.filter { other ->
                        current.second < other.third && other.second < current.third
                    }
                    val totalCols = overlaps.size.coerceAtLeast(1)
                    val colIndex = overlaps.indexOf(current).coerceAtLeast(0)
                    Pair(current, Pair(colIndex, totalCols))
                }
            }

            // Render Timed Event Cards
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 54.dp, end = 8.dp)
            ) {
                processedTimedTasks.forEach { (item, layout) ->
                    val (task, startMin, endMin) = item
                    val (colIndex, totalCols) = layout
                    val startOffset = hourHeight * (startMin.toFloat() / 60f)
                    val durationMinutes = (endMin - startMin).coerceAtLeast(20)
                    val eventHeight = (hourHeight * (durationMinutes.toFloat() / 60f)).coerceAtLeast(34.dp)

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = startOffset)
                    ) {
                        val columnWidth = maxWidth / totalCols
                        val leftOffset = columnWidth * colIndex

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = task.priority.composeColor.copy(alpha = 0.22f),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, task.priority.composeColor),
                            modifier = Modifier
                                .padding(start = leftOffset)
                                .width(columnWidth - 2.dp)
                                .height(eventHeight)
                                .clickable { onTaskClick(task) }
                                .testTag("hourly_event_${task.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(text = task.emoji.ifBlank { "📌" }, fontSize = 12.sp)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = task.title,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleTask(task) },
                                        modifier = Modifier.size(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (task.isCompletedForDate || task.isOneTimeCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = "Toggle",
                                            tint = if (task.isCompletedForDate || task.isOneTimeCompleted) MaterialTheme.colorScheme.primary else task.priority.composeColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                if (eventHeight.value >= 46f) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val endHour = endMin / 60
                                        val endMinute = endMin % 60
                                        val timeRangeStr = String.format(Locale.getDefault(), "%s - %02d:%02d", task.dueTime, endHour, endMinute)
                                        Text(
                                            text = timeRangeStr,
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Surface(
                                            color = task.priority.composeColor.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "${task.durationAmount} ${task.durationUnit.singularName}",
                                                fontSize = 8.sp,
                                                color = task.priority.composeColor,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 3-Day Grid View.
 */
@Composable
fun ThreeDayGridView(
    dates: List<String>,
    tasks: List<TaskItem>,
    onTaskClick: (TaskItem) -> Unit,
    onToggleTask: (TaskItem) -> Unit
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
    ) {
        dates.forEach { dateIso ->
            val tasksOnDay = tasks.filter { RecurrenceEngine.isTaskScheduledOnDate(it, dateIso) }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = DateUtils.formatDisplayDate(dateIso),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${tasksOnDay.size} tasks",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (tasksOnDay.isEmpty()) {
                        Text(
                            text = "No scheduled tasks for this date",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.outline
                        )
                    } else {
                        tasksOnDay.forEach { task ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onTaskClick(task) }
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(text = task.emoji.ifBlank { "✅" }, fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = task.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (task.dueTime != null) {
                                    Text(
                                        text = task.dueTime,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(72.dp))
    }
}

/**
 * Requirement #18: Enhanced Week Strip View with range dotted markers and distinct recurrence indicators.
 */
@Composable
fun WeekStripView(
    weekDates: List<String>,
    selectedDate: String,
    today: String,
    datesWithTasks: Set<String> = emptySet(),
    datesWithRecurringTasks: Set<String> = emptySet(),
    rangeStartDate: String? = null,
    rangeEndDate: String? = null,
    onSelectDate: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceAround,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp)
        ) {
            weekDates.forEach { dateIso ->
                val isSelected = dateIso == selectedDate
                val isToday = dateIso == today
                val isIntermediateInRange = rangeStartDate != null && rangeEndDate != null && dateIso > rangeStartDate && dateIso < rangeEndDate
                val hasRecurring = datesWithRecurringTasks.contains(dateIso)
                val hasTasks = datesWithTasks.contains(dateIso)
                val primaryColor = MaterialTheme.colorScheme.primary

                val dayNum = dateIso.takeLast(2)
                val dayLetter = try {
                    LocalDate.parse(dateIso, DateTimeFormatter.ISO_LOCAL_DATE)
                        .format(DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault()))
                } catch (_: Exception) {
                    "D"
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 42.dp, height = 54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                isIntermediateInRange -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                else -> Color.Transparent
                            }
                        )
                        .drawBehind {
                            if (isIntermediateInRange && !isSelected) {
                                val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                )
                                drawRoundRect(
                                    color = primaryColor,
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()),
                                    style = stroke
                                )
                            }
                        }
                        .clickable { onSelectDate(dateIso) }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = dayLetter,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dayNum,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                isToday -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                        if (hasRecurring) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(3.5.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(3.5.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.tertiary)
                                )
                            }
                        } else if (hasTasks) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Requirement #18: Enhanced Month Grid View with dotted circular borders for date ranges
 * and distinct recurrence markers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthGridView(
    monthDates: List<String>,
    selectedDate: String,
    today: String,
    monthIndex: Int,
    datesWithTasks: Set<String> = emptySet(),
    datesWithRecurringTasks: Set<String> = emptySet(),
    rangeStartDate: String? = null,
    rangeEndDate: String? = null,
    firstDayOfWeek: String = "MONDAY",
    onSelectDate: (String) -> Unit
) {
    val dayLabels = when (firstDayOfWeek.uppercase()) {
        "SATURDAY" -> listOf("S", "S", "M", "T", "W", "T", "F")
        "SUNDAY" -> listOf("S", "M", "T", "W", "T", "F", "S")
        else -> listOf("M", "T", "W", "T", "F", "S", "S")
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceAround,
                modifier = Modifier.fillMaxWidth()
            ) {
                dayLabels.forEach { day ->
                    Text(
                        text = day,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                maxItemsInEachRow = 7,
                horizontalArrangement = Arrangement.SpaceAround,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                monthDates.forEach { dateIso ->
                    val isSelected = dateIso == selectedDate
                    val isToday = dateIso == today
                    val isIntermediateInRange = rangeStartDate != null && rangeEndDate != null && dateIso > rangeStartDate && dateIso < rangeEndDate
                    val hasRecurring = datesWithRecurringTasks.contains(dateIso)
                    val hasTasks = datesWithTasks.contains(dateIso)
                    val primaryColor = MaterialTheme.colorScheme.primary

                    val dayNum = dateIso.takeLast(2)
                    val isCurrentMonth = DateUtils.getMonthZeroIndexed(dateIso) == monthIndex

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                    isIntermediateInRange -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                    else -> Color.Transparent
                                }
                            )
                            .drawBehind {
                                if (isIntermediateInRange && !isSelected) {
                                    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = 1.5.dp.toPx(),
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                    )
                                    drawCircle(
                                        color = primaryColor,
                                        style = stroke
                                    )
                                }
                            }
                            .clickable { onSelectDate(dateIso) }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = dayNum.toIntOrNull()?.toString() ?: dayNum,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected || isToday || isIntermediateInRange) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    isToday -> MaterialTheme.colorScheme.primary
                                    !isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (hasRecurring) {
                                Spacer(modifier = Modifier.height(1.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(3.5.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(3.5.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.tertiary)
                                    )
                                }
                            } else if (hasTasks) {
                                Spacer(modifier = Modifier.height(1.dp))
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Agenda View showing chronological upcoming tasks.
 */
@Composable
fun AgendaView(
    tasks: List<TaskItem>,
    today: String,
    onTaskClick: (TaskItem) -> Unit,
    onToggleTask: (TaskItem, String) -> Unit
) {
    val upcomingDays = remember(today) {
        (0..14).map { DateUtils.addDays(today, it) }
    }
    val agendaEntries = remember(tasks, upcomingDays) {
        val activeTasks = tasks.filter { !it.isArchived }
        val entries = mutableListOf<Pair<String, TaskItem>>()
        upcomingDays.forEach { dateIso ->
            activeTasks.forEach { task ->
                if (RecurrenceEngine.isTaskScheduledOnDate(task, dateIso)) {
                    val isDone = RecurrenceEngine.isCompletedOnDate(task, dateIso)
                    entries.add(Pair(dateIso, task.copy(isCompletedForDate = isDone)))
                }
            }
        }
        entries.sortedWith(compareBy({ it.first }, { it.second.dueTime ?: "99:99" }))
    }

    if (agendaEntries.isEmpty()) {
        EmptyStateCard(
            emoji = "📅",
            title = "No Upcoming Tasks",
            description = "Your schedule is currently clear!"
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val grouped = agendaEntries.groupBy { it.first }
            grouped.forEach { (dateIso, itemsOnDate) ->
                item {
                    val label = when (dateIso) {
                        today -> "Today (${DateUtils.formatDisplayDate(dateIso)})"
                        DateUtils.addDays(today, 1) -> "Tomorrow (${DateUtils.formatDisplayDate(dateIso)})"
                        else -> DateUtils.formatDisplayDate(dateIso)
                    }
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }
                items(itemsOnDate, key = { "agenda_${it.first}_${it.second.id}" }) { (_, task) ->
                    TaskCard(
                        task = task,
                        onToggleComplete = { onToggleTask(task, dateIso) },
                        onToggleSubtask = {},
                        onEdit = { onTaskClick(task) },
                        onDelete = {},
                        onReschedule = {},
                        onViewHistory = {}
                    )
                }
            }
            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}

/**
 * Tasks list for the selected day in Month and Week views.
 */
@Composable
fun TaskListSection(
    tasks: List<TaskItem>,
    selectedDateIso: String,
    onTaskClick: (TaskItem) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onReschedule: (TaskItem) -> Unit,
    onHistory: (TaskItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tasks.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth().padding(top = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateCard(
                emoji = "✨",
                title = "Nothing Scheduled",
                description = "Enjoy your open time or tap + to schedule a task"
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tasks, key = { it.id }) { task ->
                TaskCard(
                    task = task,
                    onToggleComplete = { onToggleTask(task) },
                    onToggleSubtask = {},
                    onEdit = { onTaskClick(task) },
                    onDelete = {},
                    onReschedule = { onReschedule(task) },
                    onViewHistory = { onHistory(task) }
                )
            }
            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}
