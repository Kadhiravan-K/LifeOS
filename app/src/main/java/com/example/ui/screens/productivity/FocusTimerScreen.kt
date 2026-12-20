package com.example.ui.screens.productivity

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entities.FocusSessionEntity
import com.example.data.repository.V402Repository
import com.example.domain.productivity.FocusMode
import com.example.domain.productivity.FocusTimerSnapshot
import com.example.utils.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerScreen(
    profileId: Long,
    repository: V402Repository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val sessions by repository.getFocusSessionsFlow(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    val todayIso = remember { DateUtils.todayString() }

    var snapshot by remember { mutableStateOf(FocusTimerSnapshot()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var label by remember { mutableStateOf("") }

    LaunchedEffect(snapshot.isRunning) {
        while (snapshot.isRunning) {
            delay(500L)
            nowMs = System.currentTimeMillis()
            if (snapshot.mode != FocusMode.STOPWATCH && snapshot.computeRemainingSeconds(nowMs) == 0) {
                val finished = snapshot
                snapshot = FocusTimerSnapshot(mode = finished.mode, strictMode = finished.strictMode)
                scope.launch {
                    repository.recordFocusSession(
                        FocusSessionEntity(
                            profileId = profileId,
                            mode = finished.mode.name,
                            label = label.ifBlank { finished.mode.label },
                            plannedDurationSeconds = finished.mode.defaultSeconds,
                            actualFocusedSeconds = finished.mode.defaultSeconds,
                            strictMode = finished.strictMode,
                            status = "COMPLETED",
                            startedAtEpochMs = finished.startedAtEpochMs,
                            endedAtEpochMs = nowMs,
                            dateIso = todayIso
                        )
                    )
                }
            }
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
                            onClick = { snapshot = FocusTimerSnapshot(mode = mode, strictMode = snapshot.strictMode) },
                            label = { Text(mode.label) }
                        )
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
                            onValueChange = { label = it },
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
                                onCheckedChange = { snapshot = snapshot.copy(strictMode = it) }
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
                                        snapshot = snapshot.copy(
                                            isRunning = true,
                                            startedAtEpochMs = start,
                                            targetEndEpochMs = target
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
                                        snapshot = snapshot.copy(isRunning = false, pausedElapsedSeconds = elapsed)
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
                                        snapshot = FocusTimerSnapshot(mode = mode, strictMode = strict)
                                        if (elapsed >= 1) {
                                            scope.launch {
                                                repository.recordFocusSession(
                                                    FocusSessionEntity(
                                                        profileId = profileId,
                                                        mode = mode.name,
                                                        label = label.ifBlank { mode.label },
                                                        plannedDurationSeconds = mode.defaultSeconds,
                                                        actualFocusedSeconds = elapsed,
                                                        strictMode = strict,
                                                        status = if (mode == FocusMode.STOPWATCH) "COMPLETED" else "INTERRUPTED",
                                                        startedAtEpochMs = start,
                                                        endedAtEpochMs = now,
                                                        dateIso = todayIso
                                                    )
                                                )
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
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Focused Today", fontWeight = FontWeight.SemiBold)
                        Text(formatClock(todayFocusedSeconds), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                Text("Session History (${sessions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }

            items(sessions, key = { it.id }) { s ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(s.label.ifBlank { s.mode }, fontWeight = FontWeight.SemiBold)
                            Text("${s.dateIso} • ${s.status}${if (s.strictMode) " • Strict" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(formatClock(s.actualFocusedSeconds), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun formatClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%02d:%02d", m, sec)
}
