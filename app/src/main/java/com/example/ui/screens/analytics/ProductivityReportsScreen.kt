package com.example.ui.screens.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.analytics.GeneratedProductivityReport
import com.example.domain.analytics.ReportFrequency
import com.example.domain.analytics.ReportScheduleConfig
import com.example.domain.analytics.shortLabel
import com.example.notifications.NotificationHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LifeTimePickerField
import com.example.ui.components.RetentionDurationSelector
import com.example.ui.components.formatRetentionSummary
import com.example.ui.components.formatTimeDisplay
import com.example.ui.components.resolveIs24HourFormat
import com.example.ui.viewmodel.LifeViewModel
import java.time.DayOfWeek
import java.time.Month

@Composable
fun ProductivityReportsScreen(
    viewModel: LifeViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialReportId: Long? = null,
    initialTab: Int = 0
) {
    val configs by viewModel.reportConfigsFlow.collectAsStateWithLifecycle()
    val reports by viewModel.generatedReportsFlow.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfileFlow.collectAsStateWithLifecycle()
    val clockFormat by viewModel.clockFormatFlow.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val is24Hour = remember(context, clockFormat) { resolveIs24HourFormat(context, clockFormat) }
    val notificationsPermitted = remember(context) { NotificationHelper.hasNotificationPermission(context) }

    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var filterFrequency by remember { mutableStateOf<ReportFrequency?>(null) }
    var openedReport by remember { mutableStateOf<GeneratedProductivityReport?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialReportId, reports) {
        if (initialReportId != null && openedReport == null) {
            val match = reports.firstOrNull { it.id == initialReportId }
            if (match != null) {
                openedReport = match
                viewModel.setActiveViewingReportId(match.id)
                selectedTab = 0
            }
        }
    }

    ProductivityReportsContent(
        profileName = activeProfile?.name ?: "Personal",
        configs = configs,
        reports = reports,
        is24Hour = is24Hour,
        notificationsPermitted = notificationsPermitted,
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        filterFrequency = filterFrequency,
        onFilterFrequency = { filterFrequency = it },
        feedbackMessage = feedbackMessage,
        onDismissFeedback = { feedbackMessage = null },
        onBack = onBack,
        onOpenReport = { report ->
            openedReport = report
            viewModel.setActiveViewingReportId(report.id)
        },
        onDeleteReport = { report ->
            viewModel.deleteGeneratedReport(report.id) { deleted ->
                feedbackMessage = if (deleted) {
                    "Deleted report \"${report.periodLabel}\""
                } else {
                    "Could not delete report."
                }
            }
        },
        onSaveConfig = { updated ->
            viewModel.saveReportConfig(updated)
            feedbackMessage = "${updated.frequency.displayName} schedule updated"
        },
        onGenerateNow = { freq ->
            viewModel.generateReportNow(freq) { generated ->
                if (generated != null) {
                    feedbackMessage = "Generated ${freq.displayName} report for ${generated.periodLabel}"
                    openedReport = generated
                    viewModel.setActiveViewingReportId(generated.id)
                }
            }
        },
        onCleanupExpired = {
            viewModel.cleanupExpiredReportsForActiveProfile { count ->
                feedbackMessage = if (count > 0) {
                    "Removed $count expired report${if (count == 1) "" else "s"}."
                } else {
                    "No expired reports to remove."
                }
            }
        },
        modifier = modifier
    )

    openedReport?.let { currentReport ->
        ReportDetailDialog(
            report = currentReport,
            onDismiss = {
                openedReport = null
                viewModel.setActiveViewingReportId(null)
            },
            onDelete = {
                openedReport = null
                viewModel.deleteGeneratedReport(currentReport.id) { deleted ->
                    if (deleted) {
                        feedbackMessage = "Deleted report \"${currentReport.periodLabel}\""
                    }
                }
            }
        )
    }
}

@Composable
fun ProductivityReportsContent(
    profileName: String,
    configs: List<ReportScheduleConfig>,
    reports: List<GeneratedProductivityReport>,
    is24Hour: Boolean,
    notificationsPermitted: Boolean,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    filterFrequency: ReportFrequency?,
    onFilterFrequency: (ReportFrequency?) -> Unit,
    feedbackMessage: String?,
    onDismissFeedback: () -> Unit,
    onBack: () -> Unit,
    onOpenReport: (GeneratedProductivityReport) -> Unit,
    onDeleteReport: (GeneratedProductivityReport) -> Unit,
    onSaveConfig: (ReportScheduleConfig) -> Unit,
    onGenerateNow: (ReportFrequency) -> Unit,
    onCleanupExpired: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enabledConfigs = remember(configs) { configs.filter { it.isEnabled } }
    val filteredReports = remember(reports, filterFrequency) {
        if (filterFrequency == null) reports else reports.filter { it.frequency == filterFrequency }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("productivity_reports_screen")
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("reports_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📈 Scheduled Reports",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$profileName • ${enabledConfigs.size}/5 active schedules",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onCleanupExpired,
                    modifier = Modifier.testTag("reports_cleanup_expired_btn")
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = "Clean up expired reports")
                }
            }

            // Summary Overview Banner (Enabled frequencies, times, retention)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp).testTag("reports_overview_summary")) {
                    val enabledDesc = if (enabledConfigs.isEmpty()) {
                        "No report schedules enabled yet"
                    } else {
                        enabledConfigs.joinToString(", ") {
                            "${it.frequency.displayName} (${formatTimeDisplay(it.deliveryTime, is24Hour)})"
                        }
                    }
                    val retentionPolicies = configs.map { formatRetentionSummary(it.retentionDays) }.distinct()
                    val retentionDesc = if (retentionPolicies.size == 1) {
                        retentionPolicies.first()
                    } else {
                        "Per-frequency retention"
                    }
                    Text(
                        text = "Enabled: $enabledDesc",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Retention Policy: $retentionDesc • Stored History: ${reports.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!notificationsPermitted) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Notification permission is currently disabled; reports will generate locally into History.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("reports_feedback_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissFeedback) {
                            Text("OK", fontSize = 11.sp)
                        }
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    text = { Text("History (${reports.size})") },
                    modifier = Modifier.testTag("reports_history_tab")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    text = { Text("Schedule Settings") },
                    modifier = Modifier.testTag("reports_settings_tab")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("reports_history_list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Quick On-Demand Generate Row
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Generate Snapshot From Persisted Data",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReportFrequency.entries.forEach { freq ->
                                    OutlinedButton(
                                        onClick = { onGenerateNow(freq) },
                                        modifier = Modifier.testTag("report_generate_now_${freq.name.lowercase()}")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(freq.displayName, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Filter Chips
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = filterFrequency == null,
                                onClick = { onFilterFrequency(null) },
                                label = { Text("All (${reports.size})") }
                            )
                            ReportFrequency.entries.forEach { freq ->
                                val count = reports.count { it.frequency == freq }
                                FilterChip(
                                    selected = filterFrequency == freq,
                                    onClick = { onFilterFrequency(freq) },
                                    label = { Text("${freq.icon} ${freq.displayName} ($count)") },
                                    modifier = Modifier.testTag("report_filter_${freq.name.lowercase()}")
                                )
                            }
                        }
                    }

                    if (filteredReports.isEmpty()) {
                        item {
                            EmptyStateCard(
                                emoji = "📊",
                                title = "No Stored Reports Yet",
                                description = "Enable a schedule in Schedule Settings or tap any Generate button above to build a report from real data."
                            )
                        }
                    } else {
                        items(filteredReports, key = { "rep_${it.id}" }) { report ->
                            GeneratedReportCard(
                                report = report,
                                onOpen = { onOpenReport(report) },
                                onDelete = { onDeleteReport(report) }
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(32.dp)) }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("reports_settings_list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(configs, key = { "cfg_${it.profileId}_${it.frequency.name}" }) { config ->
                        ReportFrequencyConfigCard(
                            config = config,
                            is24Hour = is24Hour,
                            onConfigChanged = onSaveConfig
                        )
                    }
                    item { Spacer(modifier = Modifier.height(32.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportFrequencyConfigCard(
    config: ReportScheduleConfig,
    is24Hour: Boolean,
    onConfigChanged: (ReportScheduleConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val freq = config.frequency

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (config.isEnabled) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            }
        ),
        border = BorderStroke(
            1.dp,
            if (config.isEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth().testTag("report_config_card_${freq.name.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${freq.icon} ${freq.displayName} Report",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (config.isEnabled) {
                            "Delivers ${formatTimeDisplay(config.deliveryTime, is24Hour)} • Retention: ${formatRetentionSummary(config.retentionDays)}"
                        } else {
                            "Disabled"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.isEnabled,
                    onCheckedChange = { enabled ->
                        onConfigChanged(config.copy(isEnabled = enabled))
                    },
                    modifier = Modifier.testTag("report_toggle_${freq.name.lowercase()}")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LifeTimePickerField(
                time = config.deliveryTime,
                onTimeSelected = { time ->
                    onConfigChanged(config.copy(deliveryTime = time))
                },
                label = "Preferred Delivery Time",
                is24Hour = is24Hour,
                defaultDialogTime = ReportFrequency.defaultDeliveryTime(freq),
                dialogTitle = "${freq.displayName} Delivery Time",
                modifier = Modifier.fillMaxWidth().testTag("report_time_picker_${freq.name.lowercase()}")
            )

            if (freq == ReportFrequency.WEEKLY) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Weekly Delivery Day", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DayOfWeek.entries.forEach { dow ->
                        FilterChip(
                            selected = config.weeklyDayOfWeek == dow.value,
                            onClick = { onConfigChanged(config.copy(weeklyDayOfWeek = dow.value)) },
                            label = { Text(dow.shortLabel(), fontSize = 11.sp) },
                            modifier = Modifier.testTag("report_weekly_day_${dow.value}")
                        )
                    }
                }
            }

            if (freq == ReportFrequency.MONTHLY || freq == ReportFrequency.QUARTERLY || freq == ReportFrequency.YEARLY) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Delivery Day of Month (${config.monthlyDayOfMonth})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 5, 10, 15, 20, 28, 31).forEach { day ->
                        FilterChip(
                            selected = config.monthlyDayOfMonth == day,
                            onClick = { onConfigChanged(config.copy(monthlyDayOfMonth = day)) },
                            label = { Text(if (day == 31) "Last Day" else "Day $day", fontSize = 11.sp) },
                            modifier = Modifier.testTag("report_dom_${freq.name.lowercase()}_$day")
                        )
                    }
                }
            }

            if (freq == ReportFrequency.QUARTERLY) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Quarter Start Cycle", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1 to "Calendar (Jan)", 2 to "Feb Cycle", 3 to "Mar Cycle").forEach { (monthVal, lbl) ->
                        FilterChip(
                            selected = ((config.quarterStartMonth - 1).mod(3)) + 1 == monthVal,
                            onClick = { onConfigChanged(config.copy(quarterStartMonth = monthVal)) },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
            }

            if (freq == ReportFrequency.YEARLY) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Year Boundary Start Month", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 4, 7, 10).forEach { monthVal ->
                        FilterChip(
                            selected = config.yearStartMonth == monthVal,
                            onClick = { onConfigChanged(config.copy(yearStartMonth = monthVal)) },
                            label = { Text(Month.of(monthVal).shortLabel(), fontSize = 11.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            RetentionDurationSelector(
                retentionDays = config.retentionDays,
                onRetentionDaysChange = { days ->
                    onConfigChanged(config.copy(retentionDays = days))
                },
                title = "${freq.displayName} Report Retention",
                allowIndefinite = true,
                maxDays = 3650,
                tagPrefix = "report_retention_${freq.name.lowercase()}"
            )
        }
    }
}

@Composable
fun GeneratedReportCard(
    report: GeneratedProductivityReport,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (!report.isRead) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth().testTag("report_history_card_${report.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = report.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!report.isRead) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "NEW",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${report.startDateIso} – ${report.endDateIso}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("report_delete_btn_${report.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Report", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = report.summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (report.hasData) "Score: ${report.overallScorePercent}%" else "Empty period (0 records)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (report.expiresAt == null) "Kept indefinitely" else "Auto-expires per retention",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
fun ReportDetailDialog(
    report: GeneratedProductivityReport,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(report.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${report.startDateIso} to ${report.endDateIso}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!report.hasData) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = report.summaryText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Overall Score: ${report.overallScorePercent}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(
                        progress = { (report.overallScorePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                    )

                    Text("• Tasks: ${report.tasksCompleted} completed / ${report.tasksTotal} scheduled (${report.tasksRemaining} remaining)", style = MaterialTheme.typography.bodySmall)
                    Text("• Habits: ${report.habitConsistencyPercent}% consistency (${report.habitCompletions}/${report.habitPossible} logs)", style = MaterialTheme.typography.bodySmall)
                    if (report.milestonesTotal > 0 || report.plansTotal > 0) {
                        Text("• Milestones: ${report.milestonesAchieved}/${report.milestonesTotal} achieved • Plans: ${report.plansCompleted}/${report.plansTotal}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (report.waterCurrentMl > 0) {
                        Text("• Hydration: ${report.waterCurrentMl} / ${report.waterGoalMl} mL", style = MaterialTheme.typography.bodySmall)
                    }
                    if (report.trendDeltaPercent != null) {
                        val sign = if (report.trendDeltaPercent >= 0) "+" else ""
                        Text("• Period Trend: $sign${report.trendDeltaPercent}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }

                    if (report.highlights.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Highlights", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        report.highlights.forEach { item ->
                            Text("• $item", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (report.projectSummaries.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Project Progress", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        report.projectSummaries.forEach { proj ->
                            Text(
                                text = "${proj.projectEmoji} ${proj.projectName}: ${proj.completedTasks}/${proj.totalTasks} (${proj.completionPercent}%)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    if (report.incompleteTaskTitles.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Remaining Tasks", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        report.incompleteTaskTitles.forEach { t ->
                            Text("• $t", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.testTag("report_detail_close_btn")) {
                Text("Close")
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete, modifier = Modifier.testTag("report_detail_delete_btn")) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}
