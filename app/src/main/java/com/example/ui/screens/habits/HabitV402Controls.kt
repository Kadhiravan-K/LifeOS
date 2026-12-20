package com.example.ui.screens.habits

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppDatabase
import com.example.data.local.entities.HabitEntity
import com.example.data.repository.V402Repository
import com.example.domain.habit.HabitFrequencyType
import com.example.domain.habit.HabitTargetOperator
import com.example.domain.habit.HabitType
import com.example.domain.habit.HabitV402Engine
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Interactive v4.0.2 controls rendered directly inside [HabitsScreen] for each canonical [HabitEntity].
 * Supports Yes/No, Avoidance, Measurable habits with custom units & operators, quick increments,
 * manual entry, frequency schedules, skip/pause toggles, and enhanced skip-aware streaks.
 */
@Composable
fun HabitV402EnhancedCardFooter(
    habit: HabitEntity,
    todayIso: String,
    v402Repository: V402Repository,
    database: AppDatabase,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val habitType = HabitType.fromString(habit.habitType)
    val operator = HabitTargetOperator.fromString(habit.targetOperator)
    val freq = HabitFrequencyType.fromString(habit.frequencyType)
    val dailyValues = remember(habit.dailyValuesJson) { HabitV402Engine.parseDailyValues(habit.dailyValuesJson) }
    val skippedDates = remember(habit.skippedDatesJson) { HabitV402Engine.parseSkippedDates(habit.skippedDatesJson) }
    val todayVal = dailyValues[todayIso] ?: 0.0
    val isSkippedToday = skippedDates.contains(todayIso)
    val (currentStreak, bestStreak) = remember(habit, todayIso) {
        HabitV402Engine.calculateEnhancedStreak(habit, todayIso)
    }
    val progress = HabitV402Engine.dailyProgressFraction(habitType, operator, habit.targetValue, todayVal)

    var showManualDialog by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = modifier.fillMaxWidth().padding(top = 4.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = { showRulesDialog = true },
                    label = { Text(habitType.label, fontSize = 11.sp) }
                )
                AssistChip(
                    onClick = { showRulesDialog = true },
                    label = { Text(freq.label, fontSize = 11.sp) }
                )
                if (habit.isPaused) {
                    AssistChip(onClick = { scope.launch { v402Repository.setHabitPaused(habit.id, false) } }, label = { Text("Paused", fontSize = 11.sp) })
                }
                if (isSkippedToday) {
                    AssistChip(onClick = { scope.launch { v402Repository.toggleHabitSkipDate(habit.id, todayIso) } }, label = { Text("Skipped Today", fontSize = 11.sp) })
                }
                Text(
                    text = "🔥 $currentStreak (Best $bestStreak)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (habitType == HabitType.MEASURABLE) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${formatHabitNum(todayVal)} ${operator.symbol} ${formatHabitNum(habit.targetValue)} ${habit.unit}".trim(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1.0, 5.0, 10.0).forEach { inc ->
                        FilledTonalButton(
                            onClick = { scope.launch { v402Repository.recordHabitValue(habit.id, todayIso, todayVal + inc) } },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("+${inc.toInt()}", fontSize = 11.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = { showManualDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("Set", fontSize = 11.sp)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { scope.launch { v402Repository.toggleHabitSkipDate(habit.id, todayIso) } },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(if (isSkippedToday) "Unskip" else "Skip Today", fontSize = 11.sp)
                }
                TextButton(
                    onClick = { scope.launch { v402Repository.setHabitPaused(habit.id, !habit.isPaused) } },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(if (habit.isPaused) "Resume" else "Pause", fontSize = 11.sp)
                }
                TextButton(
                    onClick = { showRulesDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp).testTag("habit_rules_btn_${habit.id}")
                ) {
                    Text("Rules", fontSize = 11.sp)
                }
            }
        }
    }

    if (showManualDialog) {
        var input by remember { mutableStateOf(formatHabitNum(todayVal)) }
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Log ${habit.title}") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Value (${habit.unit.ifBlank { "units" }})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val v = input.toDoubleOrNull() ?: 0.0
                    scope.launch {
                        v402Repository.recordHabitValue(habit.id, todayIso, v)
                        showManualDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showManualDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRulesDialog) {
        HabitV402RulesDialog(
            habit = habit,
            onDismiss = { showRulesDialog = false },
            onSave = { updated ->
                scope.launch {
                    database.habitDao().updateHabit(updated)
                    showRulesDialog = false
                }
            }
        )
    }
}

@Composable
fun HabitV402RulesDialog(
    habit: HabitEntity,
    onDismiss: () -> Unit,
    onSave: (HabitEntity) -> Unit
) {
    var type by remember { mutableStateOf(HabitType.fromString(habit.habitType)) }
    var op by remember { mutableStateOf(HabitTargetOperator.fromString(habit.targetOperator)) }
    var unit by remember { mutableStateOf(habit.unit) }
    var targetText by remember { mutableStateOf(formatHabitNum(habit.targetValue)) }
    var freq by remember { mutableStateOf(HabitFrequencyType.fromString(habit.frequencyType)) }
    var freqCountText by remember { mutableStateOf(habit.frequencyCount.toString()) }
    var freqDays by remember { mutableStateOf(habit.frequencyDays) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Habit Rules: ${habit.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Type", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HabitType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                if (type == HabitType.MEASURABLE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HabitTargetOperator.entries.forEach { o ->
                            FilterChip(selected = op == o, onClick = { op = o }, label = { Text("${o.symbol} ${o.label}") })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetText,
                            onValueChange = { targetText = it },
                            label = { Text("Target") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            label = { Text("Unit") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text("Frequency", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HabitFrequencyType.entries.forEach { f ->
                        FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(f.label) })
                    }
                }
                if (freq == HabitFrequencyType.X_PER_WEEK || freq == HabitFrequencyType.EVERY_X_DAYS) {
                    OutlinedTextField(
                        value = freqCountText,
                        onValueChange = { freqCountText = it },
                        label = { Text(if (freq == HabitFrequencyType.X_PER_WEEK) "Times per week" else "Every X days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
                if (freq == HabitFrequencyType.SELECTED_DAYS) {
                    OutlinedTextField(
                        value = freqDays,
                        onValueChange = { freqDays = it },
                        label = { Text("Weekdays (e.g. MONDAY,WEDNESDAY,FRIDAY)") },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    habit.copy(
                        habitType = type.name,
                        targetOperator = op.name,
                        targetValue = targetText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1.0,
                        unit = unit.trim(),
                        frequencyType = freq.name,
                        frequencyCount = freqCountText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                        frequencyDays = freqDays.trim().uppercase()
                    )
                )
            }) { Text("Save Rules") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun formatHabitNum(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString()
    else String.format(Locale.US, "%.1f", v)
