package com.example.ui.screens.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.V402Repository
import com.example.domain.model.HabitItem
import com.example.ui.components.CalendarHeatmapView
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HabitCard
import com.example.ui.components.HabitEditModal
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
    val database = remember(context) { AppDatabase.getInstance(context.applicationContext) }
    val userPrefs = remember(context) { UserPreferences(context.applicationContext) }
    val v402Repository = remember(database, userPrefs) { V402Repository(database, userPrefs) }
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
        HabitEditModal(
            initialHabit = editingHabit,
            onDismiss = {
                showHabitModal = false
                editingHabit = null
            },
            onSave = { title, emoji, description, reminderTime ->
                viewModel.saveHabit(
                    id = editingHabit?.id ?: 0L,
                    title = title,
                    emoji = emoji,
                    description = description,
                    reminderTime = reminderTime
                )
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
