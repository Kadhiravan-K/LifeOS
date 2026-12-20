package com.example.ui.screens.tasks

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entities.SavedTaskFilterEntity
import com.example.data.repository.V402Repository
import com.example.domain.task.FilterCondition
import com.example.domain.task.FilterField
import com.example.domain.task.FilterLogicOperator
import com.example.domain.task.FilterOperator
import com.example.domain.task.SmartTaskList
import com.example.domain.task.TaskFilterEngine
import com.example.domain.task.TaskGroupMode
import com.example.domain.task.TaskSortMode
import kotlinx.coroutines.launch

/**
 * Interactive v4.0.2 Smart Lists, Saved/Pinned Filters, AND/OR Filter Builder,
 * Sort & Group toolbar integrated directly into [TasksScreen].
 */
@Composable
fun TaskV402FilterToolbar(
    profileId: Long,
    v402Repository: V402Repository,
    savedFilters: List<SavedTaskFilterEntity>,
    selectedSmartList: SmartTaskList,
    onSelectSmartList: (SmartTaskList) -> Unit,
    activeSavedFilterId: Long?,
    onApplySavedFilter: (SavedTaskFilterEntity?) -> Unit,
    sortMode: TaskSortMode,
    onSelectSortMode: (TaskSortMode) -> Unit,
    groupMode: TaskGroupMode,
    onSelectGroupMode: (TaskGroupMode) -> Unit,
    onOpenEisenhower: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var showFilterBuilder by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth().testTag("task_v402_toolbar")) {
        // Smart Lists row
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmartTaskList.entries.forEach { smart ->
                FilterChip(
                    selected = activeSavedFilterId == null && selectedSmartList == smart,
                    onClick = {
                        onApplySavedFilter(null)
                        onSelectSmartList(smart)
                    },
                    label = { Text(smart.label, fontSize = 11.sp) }
                )
            }
            AssistChip(
                onClick = { showFilterBuilder = true },
                label = { Text("+ Custom Filter", fontSize = 11.sp) }
            )
            AssistChip(
                onClick = onOpenEisenhower,
                label = { Text("Matrix", fontSize = 11.sp) }
            )
        }

        // Saved & Pinned Filters + Group/Sort chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            savedFilters.forEach { f ->
                FilterChip(
                    selected = activeSavedFilterId == f.id,
                    onClick = {
                        if (activeSavedFilterId == f.id) onApplySavedFilter(null)
                        else onApplySavedFilter(f)
                    },
                    label = { Text("${if (f.isPinned) "📌 " else ""}${f.name}", fontSize = 11.sp) }
                )
            }
            TaskSortMode.entries.forEach { s ->
                FilterChip(
                    selected = sortMode == s,
                    onClick = { onSelectSortMode(s) },
                    label = { Text("Sort: ${s.label}", fontSize = 10.sp) }
                )
            }
            TaskGroupMode.entries.forEach { g ->
                FilterChip(
                    selected = groupMode == g,
                    onClick = { onSelectGroupMode(g) },
                    label = { Text("Group: ${g.label}", fontSize = 10.sp) }
                )
            }
        }
    }

    if (showFilterBuilder) {
        SavedFilterBuilderDialog(
            profileId = profileId,
            onDismiss = { showFilterBuilder = false },
            onSave = { entity ->
                scope.launch {
                    val id = v402Repository.saveTaskFilter(entity)
                    onApplySavedFilter(entity.copy(id = id))
                    showFilterBuilder = false
                }
            }
        )
    }
}

@Composable
private fun SavedFilterBuilderDialog(
    profileId: Long,
    onDismiss: () -> Unit,
    onSave: (SavedTaskFilterEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var logic by remember { mutableStateOf(FilterLogicOperator.AND) }
    var field by remember { mutableStateOf(FilterField.PRIORITY) }
    var op by remember { mutableStateOf(FilterOperator.EQUALS) }
    var value by remember { mutableStateOf("P1") }
    var isPinned by remember { mutableStateOf(true) }
    var conditions by remember { mutableStateOf<List<FilterCondition>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AND / OR Filter Builder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Filter Name") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterLogicOperator.entries.forEach { l ->
                        FilterChip(selected = logic == l, onClick = { logic = l }, label = { Text(l.name) })
                    }
                    FilterChip(selected = isPinned, onClick = { isPinned = !isPinned }, label = { Text("Pinned") })
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterField.entries.forEach { f ->
                        FilterChip(selected = field == f, onClick = { field = f }, label = { Text(f.label, fontSize = 11.sp) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterOperator.entries.forEach { candidate ->
                        FilterChip(selected = op == candidate, onClick = { op = candidate }, label = { Text(candidate.label, fontSize = 11.sp) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it },
                        label = { Text("Value") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = value.isNotBlank(),
                        onClick = {
                            conditions = conditions + FilterCondition(field, op, value.trim())
                            value = ""
                        }
                    ) { Text("+") }
                }
                if (conditions.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                            conditions.forEachIndexed { idx, c ->
                                Text(
                                    "${if (idx > 0) "${logic.name} " else ""}${c.field.label} ${c.operator.label} '${c.value}'",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && (conditions.isNotEmpty() || value.isNotBlank()),
                onClick = {
                    val finalConditions = if (conditions.isEmpty() && value.isNotBlank()) {
                        listOf(FilterCondition(field, op, value.trim()))
                    } else conditions
                    onSave(
                        SavedTaskFilterEntity(
                            profileId = profileId,
                            name = name.trim(),
                            logicOperator = logic.name,
                            conditionsJson = TaskFilterEngine.serializeConditions(finalConditions),
                            isPinned = isPinned
                        )
                    )
                }
            ) { Text("Save Filter") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
