package com.example.ui.screens.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.V402Repository
import com.example.domain.model.HabitItem
import com.example.ui.components.CalendarHeatmapView
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HabitCard
import com.example.ui.components.HabitEditModal
import com.example.ui.components.HabitEditV402Config
import com.example.ui.viewmodel.HabitsUiState
import com.example.ui.viewmodel.LifeViewModel
import com.example.utils.DateUtils

@Composable
fun HabitsScreen(
    viewModel: LifeViewModel,
    uiState: HabitsUiState,
    modifier: Modifier = Modifier
) {
    var showHabitModal by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitItem?>(null) }
    var selectedDetailHabitId by remember { mutableStateOf<Long?>(null) }
    val heatmapShowDates by viewModel.heatmapShowDatesHabits.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activeProfileId by viewModel.activeProfileIdFlow.collectAsStateWithLifecycle()
    val container = remember(context) { com.example.di.LifeOsContainer.get(context) }
    val database = container.database
    val v402Repository = container.v402Repository
    val scope = rememberCoroutineScope()
    val dashboardState by viewModel.dashboardUiState.collectAsStateWithLifecycle()
    val sleepLogs by remember(v402Repository, activeProfileId) {
        v402Repository.getSleepLogsFlow(activeProfileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val habitEntities by remember(database, activeProfileId) {
        database.habitDao().getHabitsForProfile(activeProfileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val habitEntityMap = remember(habitEntities) { habitEntities.associateBy { it.id } }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingHabit = null
                    showHabitModal = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_create_habit")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Habit")
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("habits_screen")
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "Habit Master",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${uiState.completedTodayCount} of ${uiState.totalCount} completed today (${(uiState.completionPercentage * 100).toInt()}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Calendar Heatmap Card
            CalendarHeatmapView(
                days = uiState.heatmapDays,
                showDates = heatmapShowDates,
                onToggleShowDates = { viewModel.setHeatmapShowDatesHabits(it) }
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Embedded Daily Hydration & Sleep Tracker cards (also kept in their original screens)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Daily Hydration Card
                val waterCur = dashboardState.waterCurrentMl
                val waterGoal = dashboardState.waterGoalMl.coerceAtLeast(1)
                val waterPct = (waterCur.toFloat() / waterGoal.toFloat()).coerceIn(0f, 1f)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("💧 Hydration", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "$waterCur / $waterGoal ml",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { waterPct },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalButton(
                                onClick = { viewModel.addWater(250) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("+250", fontSize = 10.sp) }
                            FilledTonalButton(
                                onClick = { viewModel.addWater(500) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("+500", fontSize = 10.sp) }
                            OutlinedButton(
                                onClick = { viewModel.resetWater() },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("0", fontSize = 10.sp) }
                        }
                    }
                }

                // Sleep Tracker Summary Card
                val latestSleep = sleepLogs.firstOrNull()
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("😴 Sleep", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        if (latestSleep != null) {
                            val hrs = latestSleep.durationMinutes / 60
                            val mins = latestSleep.durationMinutes % 60
                            Text(
                                "${hrs}h ${mins}m",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "${latestSleep.bedTimeIso} → ${latestSleep.wakeTimeIso}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Last: ${latestSleep.dateIso}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                "No sleep logs yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Log in Trackers → Sleep",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Habits List
            if (uiState.habits.isEmpty()) {
                EmptyStateCard(
                    emoji = "🧘",
                    title = "No habits tracked yet",
                    description = "Install the 9 default discipline habits (Surya Namaskaram, reading, hydration, 5:30 AM wake up) or create your own!",
                    actionButtonText = "Install Default Habits",
                    onActionClick = { viewModel.installDefaultRoutines() }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.habits, key = { it.id }) { habit ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HabitCard(
                                habit = habit,
                                onToggle = {
                                    viewModel.toggleHabit(habit.id, uiState.selectedDateIso)
                                },
                                onEdit = {
                                    editingHabit = habit
                                    showHabitModal = true
                                },
                                onDelete = {
                                    viewModel.deleteHabit(habit.id)
                                },
                                onClick = {
                                    selectedDetailHabitId = habit.id
                                }
                            )
                            val entity = habitEntityMap[habit.id]
                            if (entity != null) {
                                HabitV402EnhancedCardFooter(
                                    habit = entity,
                                    todayIso = uiState.selectedDateIso,
                                    v402Repository = v402Repository,
                                    database = database
                                )
                            }
                        }
                    }
                    item {
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                }
            }
        }
    }

    if (showHabitModal) {
        val editingEntity = editingHabit?.let { habitEntityMap[it.id] }
        var pendingV402Config by remember { mutableStateOf<HabitEditV402Config?>(null) }
        HabitEditModal(
            initialHabit = editingHabit,
            initialV402Config = editingEntity?.let {
                HabitEditV402Config(
                    habitType = it.habitType,
                    unit = it.unit,
                    targetValue = it.targetValue,
                    targetOperator = it.targetOperator,
                    frequencyType = it.frequencyType,
                    frequencyCount = it.frequencyCount,
                    frequencyDays = it.frequencyDays
                )
            },
            onDismiss = {
                showHabitModal = false
                editingHabit = null
            },
            onSaveV402Config = { cfg -> pendingV402Config = cfg },
            onSave = { title, emoji, description, reminderTime ->
                val cfg = pendingV402Config
                val editId = editingHabit?.id ?: 0L
                viewModel.saveHabit(
                    id = editId,
                    title = title,
                    emoji = emoji,
                    description = description,
                    reminderTime = reminderTime
                )
                if (cfg != null) {
                    scope.launch {
                        // Brief settle so newly inserted habit row exists before applying v4.0.2 rules
                        val targetEntity = if (editId != 0L) {
                            database.habitDao().getHabitById(editId)
                        } else {
                            database.habitDao().getHabitsForProfile(activeProfileId)
                                .firstOrNull { list -> list.any { it.title == title.trim() } }
                                ?.lastOrNull { it.title == title.trim() }
                        }
                        if (targetEntity != null) {
                            database.habitDao().updateHabit(
                                targetEntity.copy(
                                    habitType = cfg.habitType,
                                    unit = cfg.unit,
                                    targetValue = cfg.targetValue,
                                    targetOperator = cfg.targetOperator,
                                    frequencyType = cfg.frequencyType,
                                    frequencyCount = cfg.frequencyCount,
                                    frequencyDays = cfg.frequencyDays
                                )
                            )
                        }
                    }
                }
                showHabitModal = false
                editingHabit = null
            }
        )
    }

    val selectedDetailHabit = uiState.habits.find { it.id == selectedDetailHabitId }
    if (selectedDetailHabit != null) {
        val detailReferenceDate = HabitDetailSheetPolicy.resolveReferenceDate(uiState.selectedDateIso)
        val detailToggleDate = HabitDetailSheetPolicy.resolveToggleDate(uiState.selectedDateIso)
        HabitDetailSheet(
            habit = selectedDetailHabit,
            referenceDateIso = detailReferenceDate,
            onDismiss = { selectedDetailHabitId = null },
            onToggle = {
                viewModel.toggleHabit(selectedDetailHabit.id, detailToggleDate)
            },
            onEdit = {
                editingHabit = selectedDetailHabit
                selectedDetailHabitId = null
                showHabitModal = true
            },
            onDelete = {
                viewModel.deleteHabit(selectedDetailHabit.id)
                selectedDetailHabitId = null
            }
        )
    }
}
