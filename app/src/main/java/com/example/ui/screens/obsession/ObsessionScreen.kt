package com.example.ui.screens.obsession

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.entities.ObsessionCommitmentEntity
import com.example.data.local.entities.ObsessionMilestoneEntity
import com.example.data.local.entities.ObsessionProfileEntity
import com.example.data.repository.ObsessionRepository
import com.example.domain.obsession.InsightSeverity
import com.example.domain.obsession.ObsessionCategory
import com.example.domain.obsession.ObsessionEngine
import com.example.domain.obsession.ObsessionStatus
import com.example.ui.viewmodel.LifeViewModel
import com.example.utils.DateUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObsessionScreen(
    viewModel: LifeViewModel,
    onNavigateBack: () -> Unit,
    onOpenFocusTimer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var todayIso by remember { mutableStateOf(DateUtils.todayString()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            todayIso = DateUtils.todayString()
        }
    }
    val activeProfileId by viewModel.activeProfileIdFlow.collectAsStateWithLifecycle()
    val container = remember(context) { com.example.di.LifeOsContainer.get(context) }
    val db = container.database
    val repo = container.obsessionRepository

    val profiles by remember(repo, activeProfileId) {
        repo.getProfilesFlow(activeProfileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val tasksState by viewModel.tasksUiState.collectAsStateWithLifecycle()
    val habitsState by viewModel.habitsUiState.collectAsStateWithLifecycle()

    val focusSessions by remember(db, activeProfileId) {
        db.focusDao().getSessionsForProfile(activeProfileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val sleepLogs by remember(db, activeProfileId) {
        db.sleepLogDao().getSleepLogsForProfile(activeProfileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedId by remember(activeProfileId) { mutableStateOf<Long?>(null) }
    LaunchedEffect(profiles) {
        if (profiles.isNotEmpty() && profiles.none { it.id == selectedId }) {
            selectedId = (profiles.firstOrNull { it.isPrimary } ?: profiles.first()).id
        } else if (profiles.isEmpty()) {
            selectedId = null
        }
    }

    val selected = profiles.firstOrNull { it.id == selectedId }
    val commitments by remember(repo, activeProfileId, selected?.id) {
        if (selected != null) repo.getCommitmentsFlow(activeProfileId, selected.id)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val milestones by remember(repo, activeProfileId, selected?.id) {
        if (selected != null) repo.getMilestonesFlow(activeProfileId, selected.id)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    var showProfileDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ObsessionProfileEntity?>(null) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showMilestoneDialog by remember { mutableStateOf(false) }
    var editingMilestone by remember { mutableStateOf<ObsessionMilestoneEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<ObsessionProfileEntity?>(null) }

    val taskMap = remember(tasksState.allTasks) { tasksState.allTasks.associateBy { it.id } }
    val habitMap = remember(habitsState.habits) { habitsState.habits.associateBy { it.id } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Obsession Mode", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenFocusTimer) {
                        Icon(Icons.Default.Timer, contentDescription = "Open Focus Timer")
                    }
                    IconButton(onClick = {
                        editingProfile = null
                        showProfileDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "New Obsession")
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize().testTag("obsession_screen")
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            if (profiles.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("🎯", fontSize = 36.sp)
                            Text("Define Your Obsession", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "Focus on one meaningful objective — career, coding, exams, fitness, business, or a new skill — by linking your existing LifeOS tasks, habits, focus sessions, and sleep recovery.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = {
                                editingProfile = null
                                showProfileDialog = true
                            }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Create First Obsession")
                            }
                        }
                    }

                    // Always-accessible Record Breaker sports stopwatch
                    RecordBreakerSection(profileId = activeProfileId)
                }
            } else {
                // Profile selector strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    profiles.forEach { p ->
                        FilterChip(
                            selected = p.id == selectedId,
                            onClick = { selectedId = p.id },
                            label = {
                                Text(
                                    "${if (p.isPrimary) "⭐ " else ""}${p.emoji} ${p.title}",
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                val current = selected ?: return@Column
                val scheduledToday = remember(commitments, todayIso) {
                    commitments.filter { ObsessionEngine.isCommitmentScheduledOn(it, todayIso) }
                }
                val doneToday = remember(scheduledToday, taskMap, habitMap) {
                    scheduledToday.count { cm ->
                        when (cm.entityType.uppercase()) {
                            "TASK" -> taskMap[cm.linkedEntityId]?.isOneTimeCompleted == true
                            "HABIT" -> habitMap[cm.linkedEntityId]?.isCompletedToday == true
                            else -> false
                        }
                    }
                }
                val clock = remember(current, todayIso) { ObsessionEngine.computeChallengeClock(current, todayIso) }
                val progress = remember(current, milestones, scheduledToday.size, doneToday, focusSessions, todayIso) {
                    ObsessionEngine.computeProgressBreakdown(
                        profile = current,
                        milestones = milestones,
                        todayCommitmentsScheduled = scheduledToday.size,
                        todayCommitmentsDone = doneToday,
                        sessions = focusSessions,
                        todayIso = todayIso
                    )
                }
                val recovery = remember(current, progress.focusMinutesToday, sleepLogs, todayIso) {
                    ObsessionEngine.assessRecoveryBalance(current, progress.focusMinutesToday, sleepLogs, todayIso)
                }
                val insights = remember(current, progress, milestones, recovery, todayIso) {
                    ObsessionEngine.generateInsights(current, progress, milestones, recovery, todayIso)
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // 1. Primary Hero Card
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${current.emoji} ${current.title}",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "${ObsessionCategory.fromString(current.category).label} • ${ObsessionStatus.fromString(current.status).label}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (current.motivation.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "“${current.motivation}”",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingProfile = current
                                            showProfileDialog = true
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit Obsession")
                                        }
                                        IconButton(onClick = { pendingDelete = current }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Obsession", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Day ${clock.currentDay} of ${clock.totalDays} (${clock.remainingDays}d left)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${(progress.overallProgressFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress.overallProgressFraction },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    progress.calculationSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!current.isPrimary && current.status != ObsessionStatus.ARCHIVED.name) {
                                        AssistChip(
                                            onClick = { scope.launch { repo.setPrimary(activeProfileId, current.id) } },
                                            label = { Text("Set Primary") }
                                        )
                                    }
                                    if (current.status == ObsessionStatus.ACTIVE.name) {
                                        AssistChip(
                                            onClick = { scope.launch { repo.pauseObsession(current.id) } },
                                            leadingIcon = { Icon(Icons.Default.Pause, null, Modifier.size(16.dp)) },
                                            label = { Text("Pause") }
                                        )
                                    } else if (current.status == ObsessionStatus.PAUSED.name) {
                                        AssistChip(
                                            onClick = { scope.launch { repo.resumeObsession(current.id) } },
                                            leadingIcon = { Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp)) },
                                            label = { Text("Resume") }
                                        )
                                    }
                                    if (current.status != ObsessionStatus.COMPLETED.name) {
                                        AssistChip(
                                            onClick = { scope.launch { repo.completeObsession(current.id) } },
                                            label = { Text("Complete") }
                                        )
                                    }
                                    if (current.status != ObsessionStatus.ARCHIVED.name) {
                                        AssistChip(
                                            onClick = { scope.launch { repo.archiveObsession(current.id) } },
                                            label = { Text("Archive") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Focus & Deep Work Summary
                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Focus Invested", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Today: ${progress.focusMinutesToday}m / ${current.dailyFocusTargetMinutes}m • Week: ${progress.focusMinutesThisWeek}m • Total: ${progress.totalFocusMinutes}m",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(onClick = onOpenFocusTimer) {
                                    Icon(Icons.Default.Timer, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Focus", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // 3. Today's Non-Negotiables (Canonical Task & Habit Links)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Today's Non-Negotiables (${doneToday}/${scheduledToday.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { showLinkDialog = true }) {
                                Icon(Icons.Default.Link, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Link")
                            }
                        }
                    }

                    if (commitments.isEmpty()) {
                        item {
                            Text(
                                "Link 3–5 existing Tasks or Habits as daily non-negotiables. Changes sync directly with your canonical Tasks & Habits screens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(commitments, key = { "cm_${it.id}" }) { cm ->
                            val isTask = cm.entityType.equals("TASK", ignoreCase = true)
                            val title = if (isTask) taskMap[cm.linkedEntityId]?.title ?: "Removed task (#${cm.linkedEntityId})"
                            else habitMap[cm.linkedEntityId]?.title ?: "Removed habit (#${cm.linkedEntityId})"
                            val checked = if (isTask) taskMap[cm.linkedEntityId]?.isOneTimeCompleted == true
                            else habitMap[cm.linkedEntityId]?.isCompletedToday == true
                            val exists = if (isTask) taskMap.containsKey(cm.linkedEntityId) else habitMap.containsKey(cm.linkedEntityId)

                            Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        enabled = exists,
                                        onCheckedChange = {
                                            if (isTask) viewModel.toggleTask(cm.linkedEntityId, todayIso)
                                            else viewModel.toggleHabit(cm.linkedEntityId, todayIso)
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            title,
                                            fontWeight = FontWeight.Medium,
                                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        Text(
                                            "${if (isTask) "Task" else "Habit"} • ${cm.scheduleType}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { scope.launch { repo.unlinkCommitment(cm.id) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Unlink", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    // 4. Milestones
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Milestones (${progress.milestonesCompleted}/${progress.milestonesTotal})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = {
                                editingMilestone = null
                                showMilestoneDialog = true
                            }) {
                                Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }

                    items(milestones, key = { "ms_${it.id}" }) { ms ->
                        Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = ms.isCompleted,
                                    onCheckedChange = { scope.launch { repo.toggleMilestoneCompleted(ms) } }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        ms.title,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (ms.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    if (!ms.targetDateIso.isNullOrBlank()) {
                                        Text("Due: ${ms.targetDateIso}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = {
                                    editingMilestone = ms
                                    showMilestoneDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit milestone", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { scope.launch { repo.deleteMilestone(ms.id) } }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete milestone", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    // 5. Recovery & Balance Guard
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (recovery.recommendsRestDay)
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Recovery & Balance Guard",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                recovery.observations.forEach { line ->
                                    Text("• $line", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    "Not a health diagnosis. Confirmed manual logs and user-approved estimates are labeled separately.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 5b. Record Breaker Sports Stopwatch (Voice + Manual)
                    item {
                        RecordBreakerSection(profileId = activeProfileId)
                    }

                    // 6. Deterministic Insights
                    item {
                        Text(
                            "Insights (Persisted Data Only)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(insights, key = { it.id }) { ins ->
                        val tint = when (ins.severity) {
                            InsightSeverity.CAUTION -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                            InsightSeverity.POSITIVE -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            InsightSeverity.INFO -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        }
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = tint),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(ins.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(ins.detail, style = MaterialTheme.typography.bodySmall)
                                Text(ins.dataExplanation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        ObsessionProfileDialog(
            profileId = activeProfileId,
            existing = editingProfile,
            todayIso = todayIso,
            onDismiss = { showProfileDialog = false },
            onSave = { p ->
                scope.launch {
                    val savedId = repo.saveProfile(p)
                    selectedId = savedId
                    showProfileDialog = false
                }
            }
        )
    }

    if (showLinkDialog && selected != null) {
        LinkCommitmentDialog(
            tasks = tasksState.allTasks.filter { !it.isArchived },
            habits = habitsState.habits,
            onDismiss = { showLinkDialog = false },
            onLink = { type, entityId ->
                scope.launch {
                    repo.linkCommitment(activeProfileId, selected.id, type, entityId)
                    showLinkDialog = false
                }
            }
        )
    }

    if (showMilestoneDialog && selected != null) {
        val currentMs = editingMilestone
        AddMilestoneDialog(
            existing = currentMs,
            onDismiss = {
                showMilestoneDialog = false
                editingMilestone = null
            },
            onAdd = { title, dueIso, notes ->
                scope.launch {
                    repo.saveMilestone(
                        (currentMs ?: ObsessionMilestoneEntity(
                            profileId = activeProfileId,
                            obsessionId = selected.id,
                            title = title
                        )).copy(
                            title = title,
                            targetDateIso = dueIso.ifBlank { null },
                            notes = notes
                        )
                    )
                    showMilestoneDialog = false
                    editingMilestone = null
                }
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Obsession?") },
            text = { Text("Deletes “${target.title}”, its links, and milestones. Your canonical Tasks, Habits, and Focus history are NOT deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repo.deleteObsession(target.id)
                        pendingDelete = null
                    }
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ObsessionProfileDialog(
    profileId: Long,
    existing: ObsessionProfileEntity?,
    todayIso: String,
    onDismiss: () -> Unit,
    onSave: (ObsessionProfileEntity) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var motivation by remember { mutableStateOf(existing?.motivation ?: "") }
    var category by remember { mutableStateOf(ObsessionCategory.fromString(existing?.category)) }
    var durationDays by remember { mutableStateOf((existing?.durationDays ?: 30).toString()) }
    var dailyFocus by remember { mutableStateOf((existing?.dailyFocusTargetMinutes ?: 60).toString()) }
    var weeklyFocus by remember { mutableStateOf((existing?.weeklyFocusTargetMinutes ?: 360).toString()) }
    var isPrimary by remember { mutableStateOf(existing?.isPrimary ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Obsession" else "Edit Obsession") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Objective Title") }, singleLine = true)
                OutlinedTextField(value = motivation, onValueChange = { motivation = it }, label = { Text("Why this matters to you") })
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ObsessionCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text("${cat.defaultEmoji} ${cat.label}", fontSize = 11.sp) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ObsessionEngine.STANDARD_DURATIONS.forEach { d ->
                        FilterChip(selected = durationDays == d.toString(), onClick = { durationDays = d.toString() }, label = { Text("${d}d") })
                    }
                }
                OutlinedTextField(
                    value = durationDays,
                    onValueChange = { durationDays = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Duration (days)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dailyFocus,
                        onValueChange = { dailyFocus = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Daily focus (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weeklyFocus,
                        onValueChange = { weeklyFocus = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Weekly (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isPrimary, onCheckedChange = { isPrimary = it })
                    Text("Set as primary Obsession on Home dashboard", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val start = existing?.startDateIso ?: todayIso
                    val dur = (durationDays.toIntOrNull() ?: 30).coerceAtLeast(1)
                    onSave(
                        (existing ?: ObsessionProfileEntity(
                            profileId = profileId,
                            title = title.trim(),
                            startDateIso = start,
                            targetDateIso = ObsessionEngine.calculateTargetDateIso(start, dur)
                        )).copy(
                            title = title.trim(),
                            motivation = motivation.trim(),
                            category = category.name,
                            emoji = category.defaultEmoji,
                            durationDays = dur,
                            targetDateIso = ObsessionEngine.calculateTargetDateIso(start, dur),
                            dailyFocusTargetMinutes = (dailyFocus.toIntOrNull() ?: 60).coerceAtLeast(0),
                            weeklyFocusTargetMinutes = (weeklyFocus.toIntOrNull() ?: 360).coerceAtLeast(0),
                            isPrimary = isPrimary
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun LinkCommitmentDialog(
    tasks: List<com.example.domain.model.TaskItem>,
    habits: List<com.example.domain.model.HabitItem>,
    onDismiss: () -> Unit,
    onLink: (entityType: String, entityId: Long) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link Existing Task or Habit") },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp)) {
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Habits (${habits.size})") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Tasks (${tasks.size})") })
                }
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (tab == 0) {
                        if (habits.isEmpty()) Text("No habits yet. Create one in Habits first.", style = MaterialTheme.typography.bodySmall)
                        habits.forEach { h ->
                            TextButton(onClick = { onLink("HABIT", h.id) }, modifier = Modifier.fillMaxWidth()) {
                                Text("${h.emoji} ${h.title}", modifier = Modifier.fillMaxWidth())
                            }
                        }
                    } else {
                        if (tasks.isEmpty()) Text("No active tasks yet. Create one in Tasks first.", style = MaterialTheme.typography.bodySmall)
                        tasks.forEach { t ->
                            TextButton(onClick = { onLink("TASK", t.id) }, modifier = Modifier.fillMaxWidth()) {
                                Text(t.title, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun AddMilestoneDialog(
    existing: ObsessionMilestoneEntity? = null,
    onDismiss: () -> Unit,
    onAdd: (title: String, targetDateIso: String, notes: String) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var dueDate by remember { mutableStateOf(existing?.targetDateIso ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Milestone" else "Edit Milestone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Milestone Title") }, singleLine = true)
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Deadline (YYYY-MM-DD, optional)") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") })
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = { onAdd(title.trim(), dueDate.trim(), notes.trim()) }) {
                Text(if (existing == null) "Add" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
