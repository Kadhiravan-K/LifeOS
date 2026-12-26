package com.example.ui.screens.obsession

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entities.RecordBreakerEntity
import com.example.di.LifeOsContainer
import com.example.utils.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Obsession Mode — Record Breaker sports stopwatch (e.g. Plank, Sprint, Breath Hold).
 * - Create custom records with name, emoji, and optional link to Task / Habit / Challenge.
 * - Precision millisecond stopwatch with Start, Pause, Lap, Stop & Save PR, and Reset.
 * - Optional on-device Android SpeechRecognizer voice control ("start", "pause", "stop", "lap", "reset").
 */
@Composable
fun RecordBreakerSection(
    profileId: Long,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(context) { LifeOsContainer.get(context).database.recordBreakerDao() }
    val records by remember(dao, profileId) {
        dao.getRecordsForProfileFlow(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedId by remember(profileId) { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(records) {
        if (records.isNotEmpty() && records.none { it.id == selectedId }) {
            selectedId = records.first().id
        } else if (records.isEmpty()) {
            selectedId = null
        }
    }

    // Stopwatch state (monotonic elapsedRealtime + rememberSaveable to survive rotation & clock jumps)
    var isRunning by rememberSaveable { mutableStateOf(false) }
    var startElapsedMs by rememberSaveable { mutableLongStateOf(0L) }
    var accumulatedMs by rememberSaveable { mutableLongStateOf(0L) }
    var elapsedMs by rememberSaveable { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf<List<Long>>(emptyList()) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var pendingDeleteRecord by remember { mutableStateOf<RecordBreakerEntity?>(null) }

    LaunchedEffect(isRunning) {
        while (isRunning) {
            elapsedMs = accumulatedMs + (SystemClock.elapsedRealtime() - startElapsedMs).coerceAtLeast(0L)
            delay(50L)
        }
    }

    fun cmdStart() {
        if (!isRunning) {
            startElapsedMs = SystemClock.elapsedRealtime()
            isRunning = true
            statusFeedback = "Running…"
        }
    }

    fun cmdPause() {
        if (isRunning) {
            accumulatedMs += (SystemClock.elapsedRealtime() - startElapsedMs).coerceAtLeast(0L)
            elapsedMs = accumulatedMs
            isRunning = false
            statusFeedback = "Paused at ${formatSportsClock(elapsedMs)}"
        }
    }

    fun cmdLap() {
        if (isRunning || elapsedMs > 0L) {
            laps = laps + elapsedMs
            statusFeedback = "Lap ${laps.size}: ${formatSportsClock(elapsedMs)}"
        }
    }

    fun cmdReset() {
        isRunning = false
        accumulatedMs = 0L
        elapsedMs = 0L
        laps = emptyList()
        statusFeedback = "Reset"
    }

    fun cmdStopAndSave(current: RecordBreakerEntity) {
        val finalMs = if (isRunning) accumulatedMs + (SystemClock.elapsedRealtime() - startElapsedMs).coerceAtLeast(0L) else elapsedMs
        isRunning = false
        accumulatedMs = 0L
        elapsedMs = 0L
        val savedLaps = laps
        laps = emptyList()
        if (finalMs <= 0L) return
        val isNewBest = finalMs > current.bestDurationMs
        val newHistory = appendHistory(current.historyJson, DateUtils.todayString(), finalMs, savedLaps)
        statusFeedback = if (isNewBest) "🏆 New Personal Record: ${formatSportsClock(finalMs)}!" else "Saved attempt: ${formatSportsClock(finalMs)}"
        scope.launch {
            dao.updateRecord(
                current.copy(
                    bestDurationMs = maxOf(current.bestDurationMs, finalMs),
                    lastDurationMs = finalMs,
                    totalAttempts = current.totalAttempts + 1,
                    historyJson = newHistory,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    // Voice control state (prefer on-device SpeechRecognizer API 31+ with EXTRA_PREFER_OFFLINE)
    var voiceActive by remember { mutableStateOf(false) }
    var voiceRetryCount by remember { mutableIntStateOf(0) }
    var voiceRetryJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val activeRecord = records.firstOrNull { it.id == selectedId }
    val latestActiveRecord by rememberUpdatedState(activeRecord)
    val latestVoiceActive by rememberUpdatedState(voiceActive)
    val lifecycleOwner = LocalLifecycleOwner.current

    val recognizer = remember(context) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context) ->
                runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
            SpeechRecognizer.isRecognitionAvailable(context) ->
                runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            else -> null
        }
    }
    DisposableEffect(recognizer, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && latestVoiceActive) {
                voiceRetryJob?.cancel()
                voiceActive = false
                runCatching { recognizer?.stopListening() }
                runCatching { recognizer?.cancel() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            voiceRetryJob?.cancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
        }
    }

    fun startListening() {
        val rec = recognizer ?: run {
            statusFeedback = "Voice recognition unavailable on this device."
            voiceActive = false
            return
        }
        voiceRetryJob?.cancel()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { voiceRetryCount = 0 }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                val fatalMsg = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed."
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                    SpeechRecognizer.ERROR_CLIENT -> "Voice service stopped."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice service busy — try again."
                    else -> null
                }
                if (fatalMsg != null || !latestVoiceActive || voiceRetryCount >= 3) {
                    val wasActive = latestVoiceActive
                    voiceRetryJob?.cancel()
                    voiceActive = false
                    if (wasActive || fatalMsg != null) {
                        statusFeedback = fatalMsg ?: "Voice paused — tap mic to resume."
                    }
                    return
                }
                voiceRetryCount += 1
                voiceRetryJob?.cancel()
                voiceRetryJob = scope.launch {
                    delay(400L * voiceRetryCount)
                    if (latestVoiceActive) runCatching { rec.startListening(intent) }
                }
            }
            override fun onResults(results: Bundle?) {
                voiceRetryCount = 0
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.lowercase(Locale.US) ?: ""
                var stopped = false
                when {
                    "start" in spoken || "go" in spoken -> cmdStart()
                    "pause" in spoken || "hold" in spoken -> cmdPause()
                    "lap" in spoken || "mark" in spoken -> cmdLap()
                    "reset" in spoken -> cmdReset()
                    "stop" in spoken || "finish" in spoken -> {
                        stopped = true
                        voiceRetryJob?.cancel()
                        voiceActive = false
                        latestActiveRecord?.let { cmdStopAndSave(it) }
                    }
                }
                if (!stopped && latestVoiceActive) runCatching { rec.startListening(intent) }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        runCatching { rec.startListening(intent) }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            voiceActive = true
            startListening()
        } else {
            statusFeedback = "Microphone permission denied — use manual buttons."
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("🏆 Record Breaker Watch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Manual & voice-controlled sports stopwatch", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", fontSize = 12.sp)
                }
            }

            if (records.isEmpty()) {
                Text(
                    "Create a Record Breaker (e.g. Plank, Sprint, Breath Hold) and link it to any Task, Habit, or Challenge.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    records.forEach { rb ->
                        FilterChip(
                            selected = rb.id == selectedId,
                            onClick = {
                                if (!isRunning) {
                                    selectedId = rb.id
                                    cmdReset()
                                    statusFeedback = null
                                }
                            },
                            label = { Text("${rb.emoji} ${rb.name}", fontSize = 11.sp) }
                        )
                    }
                }

                activeRecord?.let { rb ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Best: ${formatSportsClock(rb.bestDurationMs)} • ${rb.totalAttempts} attempts" +
                                        (rb.linkedEntityType?.let { " • ${it.lowercase().replaceFirstChar(Char::uppercase)}" } ?: ""),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = { pendingDeleteRecord = rb },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete record", modifier = Modifier.size(16.dp))
                                }
                            }

                            Text(
                                formatSportsClock(elapsedMs),
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            statusFeedback?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!isRunning) {
                                    Button(onClick = { cmdStart() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                        Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("Start", fontSize = 12.sp)
                                    }
                                } else {
                                    OutlinedButton(onClick = { cmdPause() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                        Icon(Icons.Default.Pause, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("Pause", fontSize = 12.sp)
                                    }
                                }
                                FilledTonalButton(
                                    enabled = isRunning || elapsedMs > 0L,
                                    onClick = { cmdLap() },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Flag, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Lap", fontSize = 12.sp)
                                }
                                FilledTonalButton(
                                    enabled = isRunning || elapsedMs > 0L,
                                    onClick = { cmdStopAndSave(rb) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Stop, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Save PR", fontSize = 12.sp)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { cmdReset() }) {
                                    Icon(Icons.Default.Refresh, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset", fontSize = 12.sp)
                                }
                                FilterChip(
                                    selected = voiceActive,
                                    onClick = {
                                        if (voiceActive) {
                                            voiceRetryJob?.cancel()
                                            voiceActive = false
                                            runCatching { recognizer?.stopListening() }
                                            statusFeedback = "Voice off"
                                        } else {
                                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                voiceActive = true
                                                startListening()
                                                statusFeedback = "Listening: say start, pause, lap, stop, reset"
                                            } else {
                                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    },
                                    leadingIcon = { Icon(if (voiceActive) Icons.Default.Mic else Icons.Default.MicOff, null, Modifier.size(16.dp)) },
                                    label = { Text(if (voiceActive) "Voice On" else "Voice Off", fontSize = 11.sp) }
                                )
                            }

                            if (laps.isNotEmpty()) {
                                Text(
                                    "Laps: " + laps.mapIndexed { i, ms -> "#${i + 1} ${formatSportsClock(ms)}" }.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingDeleteRecord != null) {
        val target = pendingDeleteRecord!!
        AlertDialog(
            onDismissRequest = { pendingDeleteRecord = null },
            title = { Text("Delete Record Breaker?") },
            text = { Text("Delete '${target.name}' and all its saved attempts and PR history?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        if (selectedId == target.id) {
                            voiceRetryJob?.cancel()
                            voiceActive = false
                            runCatching { recognizer?.cancel() }
                            cmdReset()
                        }
                        scope.launch { dao.deleteRecordById(target.id) }
                        pendingDeleteRecord = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRecord = null }) { Text("Cancel") }
            }
        )
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var emoji by remember { mutableStateOf("🏋️") }
        var linkType by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Record Breaker") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = emoji, onValueChange = { emoji = it }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.width(72.dp))
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (e.g. Plank)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Optional link type", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(null to "None", "TASK" to "Task", "HABIT" to "Habit", "CHALLENGE" to "Challenge").forEach { (k, lbl) ->
                            FilterChip(selected = linkType == k, onClick = { linkType = k }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        scope.launch {
                            val id = dao.insertRecord(
                                RecordBreakerEntity(
                                    profileId = profileId,
                                    name = name.trim(),
                                    emoji = emoji.trim().ifBlank { "⏱️" },
                                    linkedEntityType = linkType
                                )
                            )
                            selectedId = id
                            showCreateDialog = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }
}

private fun formatSportsClock(durationMs: Long): String {
    val safe = durationMs.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val centis = (safe % 1000L) / 10L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d.%02d", h, m, s, centis)
    else String.format(Locale.US, "%02d:%02d.%02d", m, s, centis)
}

private fun appendHistory(existingJson: String, dateIso: String, durationMs: Long, laps: List<Long>): String {
    val arr = runCatching { JSONArray(existingJson) }.getOrElse { JSONArray() }
    arr.put(JSONObject().apply {
        put("dateIso", dateIso)
        put("durationMs", durationMs)
        put("laps", JSONArray().apply { laps.forEach { put(it) } })
    })
    return arr.toString()
}
