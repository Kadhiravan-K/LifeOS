package com.example.ui.screens.productivity

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.entities.FocusSessionEntity
import com.example.data.repository.V402Repository
import com.example.domain.productivity.FocusMode
import com.example.domain.productivity.FocusTimerSnapshot
import com.example.utils.DateUtils
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val PREFS_NAME = "lifeos_focus_timer_state"

private fun saveTimerState(
    context: Context,
    profileId: Long,
    snapshot: FocusTimerSnapshot,
    label: String,
    obsessionId: Long?
) {
    val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    p.edit()
        .putString("mode_$profileId", snapshot.mode.name)
        .putBoolean("running_$profileId", snapshot.isRunning)
        .putBoolean("strict_$profileId", snapshot.strictMode)
        .putLong("start_$profileId", snapshot.startedAtEpochMs)
        .putLong("target_$profileId", snapshot.targetEndEpochMs)
        .putInt("paused_$profileId", snapshot.pausedElapsedSeconds)
        .putString("label_$profileId", label)
        .putLong("obsession_$profileId", obsessionId ?: -1L)
        .apply()
}

private fun loadTimerState(
    context: Context,
    profileId: Long,
    initialObsessionId: Long?
): Triple<FocusTimerSnapshot, String, Long?> {
    val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val modeName = p.getString("mode_$profileId", FocusMode.POMODORO.name) ?: FocusMode.POMODORO.name
    val mode = runCatching { FocusMode.valueOf(modeName) }.getOrDefault(FocusMode.POMODORO)
    val snapshot = FocusTimerSnapshot(
        mode = mode,
        isRunning = p.getBoolean("running_$profileId", false),
        strictMode = p.getBoolean("strict_$profileId", false),
        startedAtEpochMs = p.getLong("start_$profileId", 0L),
        targetEndEpochMs = p.getLong("target_$profileId", 0L),
        pausedElapsedSeconds = p.getInt("paused_$profileId", 0)
    )
    val label = p.getString("label_$profileId", "") ?: ""
    val savedObs = p.getLong("obsession_$profileId", -1L).takeIf { it > 0L }
    return Triple(snapshot, label, initialObsessionId ?: savedObs)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerScreen(
    profileId: Long,
    repository: V402Repository,
    onNavigateBack: () -> Unit,
    initialObsessionId: Long? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { com.example.di.LifeOsContainer.get(context).database }
    val sessions by repository.getFocusSessionsFlow(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    val obsessions by remember(db, profileId) {
        db.obsessionDao().getProfilesForProfileFlow(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val restored = remember(profileId) { loadTimerState(context, profileId, initialObsessionId) }
    var snapshot by remember(profileId) { mutableStateOf(restored.first) }
    var label by remember(profileId) { mutableStateOf(restored.second) }
    var selectedObsessionId by remember(profileId) { mutableStateOf(restored.third) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var todayIso by remember { mutableStateOf(DateUtils.todayString()) }

    fun updateState(
        nextSnapshot: FocusTimerSnapshot = snapshot,
        nextLabel: String = label,
        nextObsessionId: Long? = selectedObsessionId
    ) {
        snapshot = nextSnapshot
        label = nextLabel
        selectedObsessionId = nextObsessionId
        saveTimerState(context, profileId, nextSnapshot, nextLabel, nextObsessionId)
    }

    // Also handle the case where a countdown finished while the app was backgrounded/killed.
    LaunchedEffect(snapshot.isRunning) {
        while (snapshot.isRunning) {
            nowMs = System.currentTimeMillis()
            todayIso = DateUtils.todayString()
            if (snapshot.mode != FocusMode.STOPWATCH && snapshot.computeRemainingSeconds(nowMs) == 0) {
                val finished = snapshot
                val finishLabel = label
                val finishObs = selectedObsessionId
                val finishDate = DateUtils.todayString()
                updateState(
                    nextSnapshot = FocusTimerSnapshot(mode = finished.mode, strictMode = finished.strictMode)
                )
                scope.launch {
                    withContext(NonCancellable) {
                        repository.recordFocusSession(
                            FocusSessionEntity(
                                profileId = profileId,
                                mode = finished.mode.name,
                                obsessionId = finishObs,
                                label = finishLabel.ifBlank { finished.mode.label },
                                plannedDurationSeconds = finished.mode.defaultSeconds,
                                actualFocusedSeconds = finished.mode.defaultSeconds,
                                strictMode = finished.strictMode,
                                status = "COMPLETED",
                                startedAtEpochMs = finished.startedAtEpochMs,
                                endedAtEpochMs = nowMs,
                                dateIso = finishDate
                            )
                        )
                    }
                }
                break
            }
            delay(500L)
        }
    }

    val displayedSeconds = if (snapshot.mode == FocusMode.STOPWATCH) {
        snapshot.computeElapsedSeconds(nowMs)
    } else {
        snapshot.computeRemainingSeconds(nowMs)
    }
    val todayFocusedSeconds = remember(sessions, todayIso) {
        sessions.filter { it.dateIso == todayIso && it.mode != FocusMode.SHORT_BREAK.name && it.mode != FocusMode.LONG_BREAK.name }
            .sumOf { it.actualFocusedSeconds }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Focus Timer") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize().testTag("focus_timer_screen")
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
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusMode.entries.forEach { mode ->
                        FilterChip(
                            selected = snapshot.mode == mode,
                            enabled = !snapshot.isRunning,
                            onClick = { updateState(nextSnapshot = FocusTimerSnapshot(mode = mode, strictMode = snapshot.strictMode)) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            if (obsessions.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selectedObsessionId == null,
                            enabled = !snapshot.isRunning,
                            onClick = { updateState(nextObsessionId = null) },
                            label = { Text("No Obsession", fontSize = 11.sp) }
                        )
                        obsessions.filter { it.status != "ARCHIVED" }.forEach { obs ->
                            FilterChip(
                                selected = selectedObsessionId == obs.id,
                                enabled = !snapshot.isRunning,
                                onClick = { updateState(nextObsessionId = obs.id) },
                                label = { Text("${obs.emoji} ${obs.title}", fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = formatClock(displayedSeconds),
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = label,
                            onValueChange = { updateState(nextLabel = it) },
                            label = { Text("Session label (task/habit)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Strict Mode", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = snapshot.strictMode,
                                enabled = !snapshot.isRunning,
                                onCheckedChange = { updateState(nextSnapshot = snapshot.copy(strictMode = it)) }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (!snapshot.isRunning) {
                                Button(
                                    onClick = {
                                        val now = System.currentTimeMillis()
                                        nowMs = now
                                        val start = now - (snapshot.pausedElapsedSeconds * 1000L)
                                        val target = if (snapshot.mode == FocusMode.STOPWATCH) 0L
                                        else start + (snapshot.mode.defaultSeconds * 1000L)
                                        updateState(
                                            nextSnapshot = snapshot.copy(
                                                isRunning = true,
                                                startedAtEpochMs = start,
                                                targetEndEpochMs = target
                                            )
                                        )
                                    }
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Start")
                                }
                            } else if (!snapshot.strictMode) {
                                OutlinedButton(
                                    onClick = {
                                        val now = System.currentTimeMillis()
                                        val elapsed = snapshot.computeElapsedSeconds(now)
                                        updateState(nextSnapshot = snapshot.copy(isRunning = false, pausedElapsedSeconds = elapsed))
                                    }
                                ) {
                                    Icon(Icons.Filled.Pause, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pause")
                                }
                            }
                            if (snapshot.isRunning || snapshot.pausedElapsedSeconds > 0) {
                                FilledTonalButton(
                                    onClick = {
                                        val now = System.currentTimeMillis()
                                        val elapsed = snapshot.computeElapsedSeconds(now)
                                        val mode = snapshot.mode
                                        val start = if (snapshot.startedAtEpochMs > 0) snapshot.startedAtEpochMs else now
                                        val strict = snapshot.strictMode
                                        val saveLabel = label
                                        val saveObs = selectedObsessionId
                                        val saveDate = DateUtils.todayString()
                                        updateState(nextSnapshot = FocusTimerSnapshot(mode = mode, strictMode = strict))
                                        if (elapsed >= 1) {
                                            scope.launch {
                                                withContext(NonCancellable) {
                                                    repository.recordFocusSession(
                                                        FocusSessionEntity(
                                                            profileId = profileId,
                                                            mode = mode.name,
                                                            obsessionId = saveObs,
                                                            label = saveLabel.ifBlank { mode.label },
                                                            plannedDurationSeconds = mode.defaultSeconds,
                                                            actualFocusedSeconds = elapsed,
                                                            strictMode = strict,
                                                            status = if (mode == FocusMode.STOPWATCH) "COMPLETED" else "INTERRUPTED",
                                                            startedAtEpochMs = start,
                                                            endedAtEpochMs = now,
                                                            dateIso = saveDate
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Finish")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Focused Today", fontWeight = FontWeight.SemiBold)
                        Text(formatClock(todayFocusedSeconds), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                Text("Session History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (sessions.isEmpty()) {
                item {
                    Text(
                        "No focus sessions recorded yet. Start a Pomodoro or Stopwatch session above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(sessions, key = { it.id }) { s ->
                    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.label.ifBlank { s.mode }, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${s.dateIso} • ${s.status}" + if (s.obsessionId != null) " • Obsession #${s.obsessionId}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(formatClock(s.actualFocusedSeconds), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun formatClock(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
