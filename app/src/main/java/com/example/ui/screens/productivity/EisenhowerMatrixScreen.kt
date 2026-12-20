package com.example.ui.screens.productivity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.entities.TaskEntity
import com.example.data.repository.V402Repository
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.domain.productivity.EisenhowerMatrixEngine
import com.example.domain.productivity.EisenhowerQuadrant
import com.example.domain.productivity.EisenhowerRules
import com.example.ui.viewmodel.LifeViewModel
import com.example.utils.DateUtils
import kotlinx.coroutines.launch

/**
 * Canonical-task Eisenhower Matrix screen.
 * Operates strictly on existing LifeOS tasks — never duplicates records.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EisenhowerMatrixScreen(
    viewModel: LifeViewModel,
    v402Repository: V402Repository,
    database: AppDatabase,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val todayIso = remember { DateUtils.todayString() }
    val activeProfileId by viewModel.activeProfileIdFlow.collectAsStateWithLifecycle()
    val tasksUiState by viewModel.tasksUiState.collectAsStateWithLifecycle()
    val taskEntities by database.taskDao().getTasksForProfile(activeProfileId).collectAsStateWithLifecycle(initialValue = emptyList())
    val entityById = remember(taskEntities) { taskEntities.associateBy { it.id } }

    var showCompleted by remember { mutableStateOf(false) }
    var rules by remember { mutableStateOf(EisenhowerRules()) }
    var quickAddQuadrant by remember { mutableStateOf<EisenhowerQuadrant?>(null) }
    var movingTask by remember { mutableStateOf<TaskItem?>(null) }

    val grouped = remember(tasksUiState.allTasks, entityById, showCompleted, rules, todayIso) {
        tasksUiState.allTasks
            .filter { !it.isArchived && (showCompleted || !it.isCompletedForDate) }
            .groupBy { task ->
                val override = EisenhowerQuadrant.fromString(entityById[task.id]?.eisenhowerQuadrant)
                EisenhowerMatrixEngine.classify(task, override, rules, todayIso)
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Eisenhower Matrix") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showCompleted = !showCompleted }) {
                        Icon(
                            if (showCompleted) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = if (showCompleted) "Hide completed" else "Show completed"
                        )
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize().testTag("eisenhower_matrix_screen")
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = rules.urgentWithinDays == 1,
                        onClick = { rules = rules.copy(urgentWithinDays = 1) },
                        label = { Text("Urgent ≤ 1d") }
                    )
                    FilterChip(
                        selected = rules.urgentWithinDays == 3,
                        onClick = { rules = rules.copy(urgentWithinDays = 3) },
                        label = { Text("Urgent ≤ 3d") }
                    )
                    FilterChip(
                        selected = rules.treatP1AndP2AsImportant,
                        onClick = { rules = rules.copy(treatP1AndP2AsImportant = !rules.treatP1AndP2AsImportant) },
                        label = { Text(if (rules.treatP1AndP2AsImportant) "P1+P2 Important" else "P1 Only") }
                    )
                }
            }

            items(EisenhowerQuadrant.entries) { quadrant ->
                val qTasks = grouped[quadrant].orEmpty()
                QuadrantCard(
                    quadrant = quadrant,
                    tasks = qTasks,
                    onAddTask = { quickAddQuadrant = quadrant },
                    onToggleTask = { task -> viewModel.toggleTaskCompletion(task.id, todayIso) },
                    onMoveTask = { task -> movingTask = task }
                )
            }
        }
    }

    quickAddQuadrant?.let { targetQuadrant ->
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { quickAddQuadrant = null },
            title = { Text("Add to ${targetQuadrant.title}") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task title") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        val targetPriority = EisenhowerMatrixEngine.targetPriorityForQuadrant(targetQuadrant)
                        scope.launch {
                            database.taskDao().insertTask(
                                TaskEntity(
                                    profileId = activeProfileId,
                                    title = title.trim(),
                                    category = "General",
                                    priority = targetPriority.name,
                                    dueDateIso = if (targetQuadrant == EisenhowerQuadrant.DO_FIRST || targetQuadrant == EisenhowerQuadrant.DELEGATE) todayIso else "",
                                    eisenhowerQuadrant = targetQuadrant.name
                                )
                            )
                            quickAddQuadrant = null
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { quickAddQuadrant = null }) { Text("Cancel") } }
        )
    }

    movingTask?.let { task ->
        AlertDialog(
            onDismissRequest = { movingTask = null },
            title = { Text("Move \"${task.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EisenhowerQuadrant.entries.forEach { q ->
                        OutlinedButton(
                            onClick = {
                                val targetPriority = EisenhowerMatrixEngine.targetPriorityForQuadrant(q)
                                scope.launch {
                                    v402Repository.updateTaskEisenhowerQuadrant(task.id, q.name, targetPriority.name)
                                    movingTask = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${q.title} — ${q.subtitle}")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { movingTask = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun QuadrantCard(
    quadrant: EisenhowerQuadrant,
    tasks: List<TaskItem>,
    onAddTask: () -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onMoveTask: (TaskItem) -> Unit
) {
    val accent = when (quadrant) {
        EisenhowerQuadrant.DO_FIRST -> MaterialTheme.colorScheme.error
        EisenhowerQuadrant.SCHEDULE -> MaterialTheme.colorScheme.primary
        EisenhowerQuadrant.DELEGATE -> MaterialTheme.colorScheme.tertiary
        EisenhowerQuadrant.ELIMINATE -> MaterialTheme.colorScheme.outline
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("${quadrant.title} (${tasks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
                    Text(quadrant.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onAddTask) {
                    Icon(Icons.Filled.Add, contentDescription = "Add task to ${quadrant.title}", tint = accent)
                }
            }
            if (tasks.isEmpty()) {
                Text("No canonical tasks in this quadrant.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                tasks.forEach { task ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = task.isCompletedForDate, onCheckedChange = { onToggleTask(task) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                task.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (task.isCompletedForDate) TextDecoration.LineThrough else null
                            )
                            Text(
                                "${task.priority.code}${if (task.dueDateIso.isNotBlank()) " • ${task.dueDateIso}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onMoveTask(task) }) { Text("Move") }
                    }
                }
            }
        }
    }
}
