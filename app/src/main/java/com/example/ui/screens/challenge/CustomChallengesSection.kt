package com.example.ui.screens.challenge

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entities.CustomChallengeEntity
import com.example.di.LifeOsContainer
import com.example.utils.DateUtils
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Parallel Custom Challenges section embedded inside [ChallengeScreen].
 * Lets users create and run multiple challenges simultaneously (75-Day, 21-Day, 30-Day, custom dates & rules).
 */
@Composable
fun CustomChallengesSection(
    profileId: Long,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(context) { LifeOsContainer.get(context).database.customChallengeDao() }
    val challenges by remember(dao, profileId) {
        dao.getChallengesForProfileFlow(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    var todayIso by remember { mutableStateOf(DateUtils.todayString()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            todayIso = DateUtils.todayString()
        }
    }
    var selectedId by remember(profileId) { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDeleteChallenge by remember { mutableStateOf<CustomChallengeEntity?>(null) }

    LaunchedEffect(challenges) {
        if (challenges.isNotEmpty() && challenges.none { it.id == selectedId }) {
            selectedId = challenges.first().id
        } else if (challenges.isEmpty()) {
            selectedId = null
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Custom Challenges", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Run 21-day, 30-day, 75-day, or custom date challenges together",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", fontSize = 12.sp)
                }
            }

            if (challenges.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    challenges.forEach { c ->
                        FilterChip(
                            selected = c.id == selectedId,
                            onClick = { selectedId = c.id },
                            label = { Text("${c.emoji} ${c.title} (${c.targetDays}d)", fontSize = 11.sp) }
                        )
                    }
                }

                val current = challenges.firstOrNull { it.id == selectedId }
                if (current != null) {
                    val start = runCatching { LocalDate.parse(current.startDateIso) }.getOrElse { LocalDate.now() }
                    val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
                    val rawDayNum = ChronoUnit.DAYS.between(start, today).toInt() + 1
                    val isActiveToday = rawDayNum in 1..current.targetDays.coerceAtLeast(1)
                    val dayNum = rawDayNum.coerceIn(0, current.targetDays.coerceAtLeast(1))
                    val rules = remember(current.rulesJson) { parseRules(current.rulesJson) }
                    val doneTodayIndices = remember(current.dailyLogsJson, todayIso) {
                        parseDoneIndices(current.dailyLogsJson, todayIso)
                    }
                    val progress = (dayNum.toFloat() / current.targetDays.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (rawDayNum < 1) "${current.emoji} ${current.title} • Not started"
                                    else "${current.emoji} ${current.title} • Day $dayNum / ${current.targetDays}",
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = { pendingDeleteChallenge = current },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete challenge", modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                "Start: ${current.startDateIso} • End: ${start.plusDays((current.targetDays - 1).coerceAtLeast(0).toLong())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                            if (!isActiveToday) {
                                Text(
                                    text = if (rawDayNum < 1) "Starts on ${current.startDateIso} (not active yet)" else "Challenge period ended on ${start.plusDays((current.targetDays - 1).coerceAtLeast(0).toLong())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            rules.forEachIndexed { idx, rule ->
                                val parsed = remember(rule) { com.example.domain.intelligence.CrossModuleAutoCredit.parseRuleWithMvd(rule) }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = idx in doneTodayIndices,
                                        enabled = isActiveToday,
                                        onCheckedChange = {
                                            scope.launch {
                                                val updated = toggleDoneIndex(current.dailyLogsJson, todayIso, idx)
                                                dao.updateChallenge(current.copy(dailyLogsJson = updated, updatedAt = System.currentTimeMillis()))
                                            }
                                        }
                                    )
                                    Column {
                                        Text(parsed.fullRule, style = MaterialTheme.typography.bodySmall)
                                        parsed.mvdFloor?.let { floor ->
                                            Text(
                                                "Minimum day: $floor",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingDeleteChallenge != null) {
        val target = pendingDeleteChallenge!!
        AlertDialog(
            onDismissRequest = { pendingDeleteChallenge = null },
            title = { Text("Delete Challenge?") },
            text = { Text("Delete '${target.title}' and all its saved daily check-ins?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        scope.launch { dao.deleteChallengeById(target.id) }
                        pendingDeleteChallenge = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteChallenge = null }) { Text("Cancel") }
            }
        )
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var emoji by remember { mutableStateOf("🔥") }
        var startDate by remember { mutableStateOf(todayIso) }
        var targetDays by remember { mutableStateOf("21") }
        var rulesText by remember { mutableStateOf("Workout 30 min\nRead 10 pages\nNo junk food") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Custom Challenge") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = emoji, onValueChange = { emoji = it }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.width(72.dp))
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Challenge Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7, 14, 21, 30, 60, 75, 90).forEach { d ->
                            FilterChip(selected = targetDays == d.toString(), onClick = { targetDays = d.toString() }, label = { Text("${d}d") })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetDays,
                            onValueChange = { targetDays = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = startDate,
                            onValueChange = { startDate = it },
                            label = { Text("Start (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                    OutlinedTextField(
                        value = rulesText,
                        onValueChange = { rulesText = it },
                        label = { Text("Daily Rules (one per line)") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        val rules = rulesText.lines().map { it.trim() }.filter { it.isNotBlank() }
                        val rulesArr = JSONArray().apply { rules.forEach { put(it) } }
                        scope.launch {
                            val newId = dao.insertChallenge(
                                CustomChallengeEntity(
                                    profileId = profileId,
                                    title = title.trim(),
                                    emoji = emoji.trim().ifBlank { "🔥" },
                                    startDateIso = startDate.trim().ifBlank { todayIso },
                                    targetDays = (targetDays.toIntOrNull() ?: 21).coerceAtLeast(1),
                                    rulesJson = rulesArr.toString()
                                )
                            )
                            selectedId = newId
                            showCreateDialog = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }
}

private fun parseRules(json: String): List<String> {
    return runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotBlank()) add(s)
            }
        }
    }.getOrDefault(emptyList())
}

private fun parseDoneIndices(dailyLogsJson: String, dateIso: String): Set<Int> {
    return runCatching {
        val root = JSONObject(dailyLogsJson)
        val arr = root.optJSONArray(dateIso) ?: return emptySet()
        buildSet {
            for (i in 0 until arr.length()) add(arr.getInt(i))
        }
    }.getOrDefault(emptySet())
}

private fun toggleDoneIndex(dailyLogsJson: String, dateIso: String, idx: Int): String {
    val root = runCatching { JSONObject(dailyLogsJson) }.getOrElse { JSONObject() }
    val set = parseDoneIndices(dailyLogsJson, dateIso).toMutableSet()
    if (idx in set) set.remove(idx) else set.add(idx)
    root.put(dateIso, JSONArray().apply { set.sorted().forEach { put(it) } })
    return root.toString()
}
