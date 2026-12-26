package com.example.ui.screens.tasks

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.V402Repository
import com.example.domain.habit.HabitTargetOperator
import com.example.domain.habit.HabitType
import com.example.domain.habit.HabitV402Engine
import com.example.domain.model.TaskItem
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Interactive value-entry & progress footer rendered directly under MEASURABLE tasks in [TasksScreen].
 * Supports custom units (ml, qty, pages, km, mins, etc.), smart quick-increment steps,
 * and manual numeric entry. Reuses [HabitV402Engine] math with zero duplication.
 */
@Composable
fun MeasurableTaskCardFooter(
    task: TaskItem,
    dateIso: String,
    v402Repository: V402Repository,
    modifier: Modifier = Modifier
) {
    if (!task.taskType.equals("MEASURABLE", ignoreCase = true)) return

    val scope = rememberCoroutineScope()
    val operator = HabitTargetOperator.fromString(task.targetOperator)
    val dailyValues = remember(task.dailyValuesJson) { HabitV402Engine.parseDailyValues(task.dailyValuesJson) }
    val currentVal = dailyValues[dateIso] ?: 0.0
    val progress = HabitV402Engine.dailyProgressFraction(HabitType.MEASURABLE, operator, task.targetValue, currentVal)
    val isMet = HabitV402Engine.isTargetMet(HabitType.MEASURABLE, operator, task.targetValue, currentVal)
    val unitLabel = task.unit.trim()

    val stepPresets = remember(task.customStepPresets, task.targetValue, unitLabel) {
        val parsed = parseStepPresets(task.customStepPresets)
        if (parsed.isNotEmpty()) parsed
        else listOf(
            when {
                unitLabel.equals("ml", ignoreCase = true) || task.targetValue >= 500.0 -> 250.0
                task.targetValue >= 100.0 -> 10.0
                task.targetValue >= 20.0 -> 5.0
                else -> 1.0
            }
        )
    }

    var showValueDialog by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isMet) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = modifier.fillMaxWidth().padding(top = 4.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${fmtNum(currentVal)} ${operator.symbol} ${fmtNum(task.targetValue)} $unitLabel".trim(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isMet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(
                    onClick = { showValueDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text("Set", fontSize = 11.sp)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                stepPresets.forEach { step ->
                    if (currentVal > 0.0) {
                        FilledTonalButton(
                            onClick = { scope.launch { v402Repository.recordTaskValue(task.id, dateIso, (currentVal - step).coerceAtLeast(0.0)) } },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("-${fmtNum(step)}", fontSize = 11.sp)
                        }
                    }
                    FilledTonalButton(
                        onClick = { scope.launch { v402Repository.recordTaskValue(task.id, dateIso, currentVal + step) } },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("+${fmtNum(step)}", fontSize = 11.sp)
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )
        }
    }

    if (showValueDialog) {
        var input by remember { mutableStateOf(if (currentVal == 0.0) "" else fmtNum(currentVal)) }
        AlertDialog(
            onDismissRequest = { showValueDialog = false },
            title = { Text("Enter Value${if (unitLabel.isNotBlank()) " ($unitLabel)" else ""}") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Value${if (unitLabel.isNotBlank()) " in $unitLabel" else ""}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            },
            confirmButton = {
                val parsed = input.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
                Button(
                    enabled = parsed != null,
                    onClick = {
                        val safe = parsed ?: return@Button
                        scope.launch {
                            v402Repository.recordTaskValue(task.id, dateIso, safe)
                            showValueDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showValueDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun fmtNum(v: Double): String {
    return if (v % 1.0 == 0.0) v.toLong().toString()
    else String.format(Locale.US, "%.1f", v)
}

/**
 * Shared reusable Task Type (Checkbox vs Measurable Value & Unit + custom +/- step presets)
 * editor used by both [TaskQuickAddSheet] and [TaskAdvancedEditorSheet].
 */
@Composable
fun MeasurableTaskEditorSection(
    taskType: String,
    onTaskTypeChange: (String) -> Unit,
    targetValueText: String,
    onTargetValueChange: (String) -> Unit,
    unitText: String,
    onUnitChange: (String) -> Unit,
    targetOperator: String,
    onTargetOperatorChange: (String) -> Unit,
    customStepPresetsText: String,
    onCustomStepPresetsChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Task Type",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = taskType == "CHECKBOX",
                onClick = { onTaskTypeChange("CHECKBOX") },
                label = { Text("☑ Checkbox") }
            )
            FilterChip(
                selected = taskType == "MEASURABLE",
                onClick = { onTaskTypeChange("MEASURABLE") },
                label = { Text("📏 Value & Unit") }
            )
        }
        if (taskType == "MEASURABLE") {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = targetValueText,
                            onValueChange = onTargetValueChange,
                            label = { Text("Target") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unitText,
                            onValueChange = onUnitChange,
                            label = { Text("Unit (ml, qty…)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ml", "L", "qty", "pages", "mins", "hrs", "km", "glasses", "reps").forEach { preset ->
                            FilterChip(
                                selected = unitText.equals(preset, ignoreCase = true),
                                onClick = { onUnitChange(preset) },
                                label = { Text(preset, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "AT_LEAST" to "≥ At least",
                            "AT_MOST" to "≤ At most",
                            "EXACT" to "= Exact"
                        ).forEach { (opKey, opLabel) ->
                            FilterChip(
                                selected = targetOperator == opKey,
                                onClick = { onTargetOperatorChange(opKey) },
                                label = { Text(opLabel, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customStepPresetsText,
                        onValueChange = onCustomStepPresetsChange,
                        label = { Text("Custom +/- buttons (e.g. 100, 250, 500)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

internal fun parseStepPresets(raw: String): List<Double> {
    if (raw.isBlank()) return emptyList()
    return raw.split(',', ';', ' ')
        .mapNotNull { it.trim().toDoubleOrNull() }
        .filter { it > 0.0 && it.isFinite() }
        .distinct()
        .take(5)
}
