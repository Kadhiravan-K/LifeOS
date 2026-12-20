package com.example.ui.screens.trackers

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entities.MobileRechargeEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.data.repository.V402Repository
import com.example.domain.tracker.MobileRechargeCalculator
import com.example.domain.tracker.SleepCalculator
import com.example.domain.tracker.SleepDataSource
import com.example.utils.DateUtils
import kotlinx.coroutines.launch

private enum class TrackerSuiteTab(val label: String) {
    RECHARGE("Mobile Recharge"),
    SLEEP("Sleep Log")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RechargeAndSleepScreen(
    profileId: Long,
    repository: V402Repository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var todayIso by remember { mutableStateOf(DateUtils.todayString()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            todayIso = DateUtils.todayString()
        }
    }
    var tab by remember { mutableStateOf(TrackerSuiteTab.RECHARGE) }

    val recharges by repository.getMobileRechargesFlow(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    val sleepLogs by repository.getSleepLogsFlow(profileId).collectAsStateWithLifecycle(initialValue = emptyList())

    var showRechargeDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recharge & Sleep Trackers") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (tab == TrackerSuiteTab.RECHARGE) showRechargeDialog = true else showSleepDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(if (tab == TrackerSuiteTab.RECHARGE) "Add Recharge" else "Log Sleep") }
            )
        },
        modifier = modifier.fillMaxSize().testTag("recharge_sleep_screen")
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = tab.ordinal) {
                TrackerSuiteTab.entries.forEach { t ->
                    Tab(selected = tab == t, onClick = { tab = t }, text = { Text(t.label) })
                }
            }

            if (tab == TrackerSuiteTab.RECHARGE) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (recharges.isEmpty()) {
                        item {
                            Text("No mobile recharges saved yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                        }
                    }
                    items(recharges, key = { it.id }) { r ->
                        val daysLeft = MobileRechargeCalculator.daysRemaining(r.expiryDateIso, todayIso)
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${r.operatorName} • ${r.simLabel}", fontWeight = FontWeight.Bold)
                                    r.phoneNumber?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                    Text("${r.currency}${r.amount} • ${r.validityDays}d • Expires ${r.expiryDateIso}", style = MaterialTheme.typography.bodySmall)
                                    Text("Data: ${r.dataQuota.ifBlank { "—" }} • Voice: ${r.voiceDetails} • SMS: ${r.smsDetails}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (daysLeft < 0) "Expired ${-daysLeft}d ago" else "$daysLeft days remaining",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (daysLeft <= r.reminderDaysBefore) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                IconButton(onClick = { scope.launch { repository.deleteMobileRecharge(r.id) } }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete recharge")
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Manual offline sleep log. Optional Health Connect & UsageStatsManager estimation remain disabled until explicit user consent is granted.",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    if (sleepLogs.isNotEmpty()) {
                        val avg = sleepLogs.map { it.durationMinutes }.average().toInt()
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Average Duration (${sleepLogs.size} nights)", fontWeight = FontWeight.SemiBold)
                                    Text(SleepCalculator.formatDuration(avg), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    items(sleepLogs, key = { it.id }) { log ->
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${log.dateIso} • ${SleepCalculator.formatDuration(log.durationMinutes)}", fontWeight = FontWeight.Bold)
                                    Text("${log.bedTimeIso} → ${log.wakeTimeIso} • Quality: ${SleepCalculator.qualityLabel(log.qualityRating)} (${log.qualityRating}/5)", style = MaterialTheme.typography.bodySmall)
                                    val src = runCatching { SleepDataSource.valueOf(log.source) }.getOrDefault(SleepDataSource.MANUAL)
                                    Text(src.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    if (log.notes.isNotBlank()) Text(log.notes, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { scope.launch { repository.deleteSleepLog(log.id) } }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete sleep log")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRechargeDialog) {
        var operator by remember { mutableStateOf("") }
        var simLabel by remember { mutableStateOf("SIM 1") }
        var phone by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("299") }
        var validity by remember { mutableStateOf("28") }
        var dataQuota by remember { mutableStateOf("1.5 GB/day") }
        var rechargeDate by remember { mutableStateOf(todayIso) }
        AlertDialog(
            onDismissRequest = { showRechargeDialog = false },
            title = { Text("Add Mobile Recharge") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = operator, onValueChange = { operator = it }, label = { Text("Operator") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = simLabel, onValueChange = { simLabel = it }, label = { Text("SIM Label") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (optional)") }, singleLine = true)
                    OutlinedTextField(value = rechargeDate, onValueChange = { rechargeDate = it }, label = { Text("Recharge Date (YYYY-MM-DD)") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MobileRechargeCalculator.STANDARD_VALIDITY_OPTIONS.forEach { d ->
                            FilterChip(selected = validity == d.toString(), onClick = { validity = d.toString() }, label = { Text("${d}d") })
                        }
                    }
                    OutlinedTextField(value = validity, onValueChange = { validity = it }, label = { Text("Validity Days") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = dataQuota, onValueChange = { dataQuota = it }, label = { Text("Data Quota") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = operator.isNotBlank(),
                    onClick = {
                        scope.launch {
                            val v = validity.toIntOrNull()?.coerceAtLeast(1) ?: 28
                            repository.saveMobileRecharge(
                                MobileRechargeEntity(
                                    profileId = profileId,
                                    operatorName = operator.trim(),
                                    simLabel = simLabel.trim().ifBlank { "SIM 1" },
                                    phoneNumber = phone.trim().takeIf { it.isNotBlank() },
                                    amount = amount.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                    rechargeDateIso = rechargeDate.trim(),
                                    validityDays = v,
                                    expiryDateIso = MobileRechargeCalculator.calculateExpiryDate(rechargeDate.trim(), v),
                                    dataQuota = dataQuota.trim()
                                )
                            )
                            showRechargeDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRechargeDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSleepDialog) {
        var dateIso by remember { mutableStateOf(todayIso) }
        var bedTime by remember { mutableStateOf("23:00") }
        var wakeTime by remember { mutableStateOf("07:00") }
        var quality by remember { mutableIntStateOf(4) }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Log Sleep") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Wake Date (YYYY-MM-DD)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = bedTime, onValueChange = { bedTime = it }, label = { Text("Bed (HH:mm)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = wakeTime, onValueChange = { wakeTime = it }, label = { Text("Wake (HH:mm)") }, modifier = Modifier.weight(1f))
                    }
                    Text("Calculated: ${SleepCalculator.formatDuration(SleepCalculator.calculateDurationMinutes(bedTime, wakeTime))}", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1..5).forEach { r ->
                            FilterChip(selected = quality == r, onClick = { quality = r }, label = { Text("$r") })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            repository.saveSleepLog(
                                SleepLogEntity(
                                    profileId = profileId,
                                    dateIso = dateIso.trim(),
                                    bedTimeIso = bedTime.trim(),
                                    wakeTimeIso = wakeTime.trim(),
                                    durationMinutes = SleepCalculator.calculateDurationMinutes(bedTime.trim(), wakeTime.trim()),
                                    qualityRating = quality,
                                    notes = notes.trim(),
                                    source = SleepDataSource.MANUAL.name
                                )
                            )
                            showSleepDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Cancel") } }
        )
    }
}
