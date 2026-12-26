package com.example.ui.screens.trackers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entities.MobileRechargeEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.data.repository.V402Repository
import com.example.domain.tracker.MobileRechargeCalculator
import com.example.domain.tracker.SleepCalculator
import com.example.domain.tracker.SleepDataSource
import com.example.domain.tracker.SleepInactivityEstimate
import com.example.domain.tracker.UsageStatsSleepEstimator
import com.example.utils.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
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

    // Usage Access permission state refreshed automatically whenever user returns from Settings
    var hasUsageAccess by remember { mutableStateOf(UsageStatsSleepEstimator.hasUsageAccessPermission(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsageAccess = UsageStatsSleepEstimator.hasUsageAccessPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var scanWakeDate by remember { mutableStateOf(LocalDate.now()) }
    var isScanning by remember { mutableStateOf(false) }
    var sleepEstimate by remember { mutableStateOf<SleepInactivityEstimate?>(null) }
    var scanMessage by remember { mutableStateOf<String?>(null) }

    var showRechargeDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var editingSleepLog by remember { mutableStateOf<SleepLogEntity?>(null) }
    var prefillEstimate by remember { mutableStateOf<SleepInactivityEstimate?>(null) }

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
                onClick = {
                    if (tab == TrackerSuiteTab.RECHARGE) {
                        showRechargeDialog = true
                    } else {
                        editingSleepLog = null
                        prefillEstimate = null
                        showSleepDialog = true
                    }
                },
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Auto-Detect Sleep from Phone Screen Time Card (Consent-Gated, 100% Local)
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth().testTag("sleep_screen_time_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "Auto-Detect from Phone Screen Time",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    AssistChip(
                                        onClick = { UsageStatsSleepEstimator.openUsageAccessSettings(context) },
                                        leadingIcon = { Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text(if (hasUsageAccess) "Active" else "Off", fontSize = 11.sp) }
                                    )
                                }

                                if (!hasUsageAccess) {
                                    Text(
                                        "Grant Usage Access so LifeOS can scan your phone's local screen-on/off timestamps overnight (20:00 → 12:00) and find the longest inactive gap as your estimated sleep time. 100% on-device — nothing leaves your phone.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { UsageStatsSleepEstimator.openUsageAccessSettings(context) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Grant Usage Access")
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    scanWakeDate = scanWakeDate.minusDays(1)
                                                    sleepEstimate = null
                                                    scanMessage = null
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous night")
                                            }
                                            Text(
                                                text = if (scanWakeDate == LocalDate.now()) "Last Night ($scanWakeDate)" else scanWakeDate.toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            IconButton(
                                                enabled = scanWakeDate.isBefore(LocalDate.now()),
                                                onClick = {
                                                    scanWakeDate = scanWakeDate.plusDays(1)
                                                    sleepEstimate = null
                                                    scanMessage = null
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next night")
                                            }
                                        }
                                        Button(
                                            enabled = !isScanning,
                                            onClick = {
                                                isScanning = true
                                                scanMessage = null
                                                val targetDate = scanWakeDate
                                                scope.launch {
                                                    val result = withContext(Dispatchers.IO) {
                                                        UsageStatsSleepEstimator.estimateLastNightWindow(context, targetDate)
                                                    }
                                                    isScanning = false
                                                    if (result != null) {
                                                        sleepEstimate = result
                                                    } else {
                                                        sleepEstimate = null
                                                        scanMessage = "No inactive gap of 3+ hours found for $targetDate (or Android had no screen events recorded in that window)."
                                                    }
                                                }
                                            }
                                        ) {
                                            Text(if (isScanning) "Scanning…" else "Scan Night")
                                        }
                                    }

                                    scanMessage?.let { msg ->
                                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }

                                    sleepEstimate?.let { est ->
                                        var adjBedOff by androidx.compose.runtime.saveable.rememberSaveable(est) {
                                            mutableIntStateOf(UsageStatsSleepEstimator.timeIsoToOffsetMinutes(est.estimatedBedTimeIso))
                                        }
                                        var adjWakeOff by androidx.compose.runtime.saveable.rememberSaveable(est) {
                                            mutableIntStateOf(UsageStatsSleepEstimator.timeIsoToOffsetMinutes(est.estimatedWakeTimeIso).coerceAtLeast(adjBedOff + 15))
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    "Estimated Sleep: ${UsageStatsSleepEstimator.offsetMinutesToTimeIso(adjBedOff)} → ${UsageStatsSleepEstimator.offsetMinutesToTimeIso(adjWakeOff)} (${SleepCalculator.formatDuration((adjWakeOff - adjBedOff).coerceAtLeast(0))})",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (est.activeScreenMinutesInWindow > 0) {
                                                    Text(
                                                        "Active screen time in night window: ${SleepCalculator.formatDuration(est.activeScreenMinutesInWindow)}",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                SleepRangeSelectorCard(
                                                    activeBlocks = est.activeBlocks,
                                                    bedOffsetMinutes = adjBedOff,
                                                    wakeOffsetMinutes = adjWakeOff,
                                                    recentSleepLogs = sleepLogs,
                                                    onRangeChange = { b, w ->
                                                        adjBedOff = b
                                                        adjWakeOff = w
                                                    }
                                                )
                                                Text(
                                                    est.disclaimer,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    TextButton(onClick = { sleepEstimate = null }) {
                                                        Text("Dismiss")
                                                    }
                                                    Spacer(Modifier.width(6.dp))
                                                    Button(onClick = {
                                                        editingSleepLog = null
                                                        prefillEstimate = est.copy(
                                                            estimatedBedTimeIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(adjBedOff),
                                                            estimatedWakeTimeIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(adjWakeOff),
                                                            inactiveDurationMinutes = (adjWakeOff - adjBedOff).coerceAtLeast(0)
                                                        )
                                                        showSleepDialog = true
                                                    }) {
                                                        Text("Review & Save")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (sleepLogs.isNotEmpty()) {
                        item {
                            SleepTrendsCard(sleepLogs = sleepLogs)
                        }
                    }

                    items(sleepLogs, key = { it.id }) { log ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    prefillEstimate = null
                                    editingSleepLog = log
                                    showSleepDialog = true
                                }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${log.dateIso} • ${SleepCalculator.formatDuration(log.durationMinutes)}", fontWeight = FontWeight.Bold)
                                    Text("${log.bedTimeIso} → ${log.wakeTimeIso} • Quality: ${SleepCalculator.qualityLabel(log.qualityRating)} (${log.qualityRating}/5)", style = MaterialTheme.typography.bodySmall)
                                    val src = runCatching { SleepDataSource.valueOf(log.source) }.getOrDefault(SleepDataSource.MANUAL)
                                    val badgeBg = when (src) {
                                        SleepDataSource.MANUAL -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.primaryContainer
                                    }
                                    val badgeFg = when (src) {
                                        SleepDataSource.MANUAL -> MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = badgeBg
                                    ) {
                                        Text(
                                            src.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeFg,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (log.notes.isNotBlank()) Text(log.notes, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = {
                                    prefillEstimate = null
                                    editingSleepLog = log
                                    showSleepDialog = true
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit sleep log")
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
                        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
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
        val est = prefillEstimate
        val existing = editingSleepLog
        var dateIso by remember(existing, est) { mutableStateOf(existing?.dateIso ?: est?.dateIso ?: todayIso) }
        var bedTime by remember(existing, est) { mutableStateOf(existing?.bedTimeIso ?: est?.estimatedBedTimeIso ?: "23:00") }
        var wakeTime by remember(existing, est) { mutableStateOf(existing?.wakeTimeIso ?: est?.estimatedWakeTimeIso ?: "07:00") }
        var quality by remember(existing) { mutableIntStateOf(existing?.qualityRating ?: 4) }
        var notes by remember(existing, est) {
            mutableStateOf(
                existing?.notes ?: if (est != null) "Confirmed from phone inactivity estimate" else ""
            )
        }
        val sourceName = when {
            est != null -> SleepDataSource.USAGE_ESTIMATE_CONFIRMED.name
            existing != null -> existing.source
            else -> SleepDataSource.MANUAL.name
        }

        var saveError by remember { mutableStateOf<String?>(null) }
        val isDateValid = runCatching { LocalDate.parse(dateIso.trim()) }.isSuccess
        val isBedValid = runCatching { java.time.LocalTime.parse(bedTime.trim()) }.isSuccess
        val isWakeValid = runCatching { java.time.LocalTime.parse(wakeTime.trim()) }.isSuccess
        val canSaveSleep = isDateValid && isBedValid && isWakeValid

        AlertDialog(
            onDismissRequest = {
                showSleepDialog = false
                prefillEstimate = null
                editingSleepLog = null
            },
            title = {
                Text(
                    when {
                        est != null -> "Confirm Estimated Sleep"
                        existing != null -> "Edit Sleep Log"
                        else -> "Log Sleep"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (est != null) {
                        Text(
                            est.disclaimer,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    OutlinedTextField(
                        value = dateIso,
                        onValueChange = { dateIso = it; saveError = null },
                        label = { Text("Wake Date (YYYY-MM-DD)") },
                        isError = dateIso.isNotBlank() && !isDateValid,
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bedTime,
                            onValueChange = { bedTime = it; saveError = null },
                            label = { Text("Bed (HH:mm)") },
                            isError = bedTime.isNotBlank() && !isBedValid,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = wakeTime,
                            onValueChange = { wakeTime = it; saveError = null },
                            label = { Text("Wake (HH:mm)") },
                            isError = wakeTime.isNotBlank() && !isWakeValid,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!canSaveSleep) {
                        Text(
                            "Enter valid YYYY-MM-DD date and HH:mm times (24-hour).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    saveError?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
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
                    enabled = canSaveSleep,
                    onClick = {
                        scope.launch {
                            try {
                                repository.saveSleepLog(
                                    (existing ?: SleepLogEntity(
                                        profileId = profileId,
                                        dateIso = dateIso.trim(),
                                        bedTimeIso = bedTime.trim(),
                                        wakeTimeIso = wakeTime.trim(),
                                        durationMinutes = SleepCalculator.calculateDurationMinutes(bedTime.trim(), wakeTime.trim())
                                    )).copy(
                                        dateIso = dateIso.trim(),
                                        bedTimeIso = bedTime.trim(),
                                        wakeTimeIso = wakeTime.trim(),
                                        durationMinutes = SleepCalculator.calculateDurationMinutes(bedTime.trim(), wakeTime.trim()),
                                        qualityRating = quality,
                                        notes = notes.trim(),
                                        source = sourceName,
                                        isEstimateConfirmed = true
                                    )
                                )
                                if (est != null) {
                                    sleepEstimate = null
                                    prefillEstimate = null
                                }
                                editingSleepLog = null
                                showSleepDialog = false
                            } catch (e: Exception) {
                                saveError = e.message ?: "Could not save sleep log (duplicate date?)."
                            }
                        }
                    }
                ) { Text(if (est != null) "Confirm & Save" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSleepDialog = false
                    prefillEstimate = null
                    editingSleepLog = null
                }) { Text("Cancel") }
            }
        )
    }
}
