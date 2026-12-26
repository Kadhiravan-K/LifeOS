package com.example.ui.screens.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.LifeOsContainer
import com.example.domain.intelligence.DailyModeAndOutflowsEngine
import com.example.domain.intelligence.PersonalScienceEngine
import com.example.utils.DateUtils

/**
 * Compact Dashboard card unifying LifeOS's existing 64 Room tables offline:
 * - Energy- & shift-aware Daily Mode pill
 * - Upcoming Outflows & Returns Pulse (Recharges, Give & Get IOUs, Budgeted Shopping)
 * - Glass-Box Personal Science insight (strictly gated by n >= 7)
 */
@Composable
fun IntelligenceDashboardPulse(
    profileId: Long,
    overdueTasksCount: Int,
    isNightShiftToday: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val container = remember(context) { LifeOsContainer.get(context) }
    val db = container.database
    var todayIso by remember { mutableStateOf(DateUtils.todayString()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            todayIso = DateUtils.todayString()
        }
    }

    val sleepLogs by remember(db, profileId) {
        db.sleepLogDao().getSleepLogsForProfile(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val recharges by remember(db, profileId) {
        db.mobileRechargeDao().getRechargesForProfile(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val giveGet by remember(db, profileId) {
        db.giveGetDao().getAllTransactions(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val shoppingLists by remember(db, profileId) {
        db.shoppingDao().getActiveListsForProfile(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val focusSessions by remember(db, profileId) {
        db.focusDao().getSessionsForProfile(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val lastSleep = sleepLogs.maxByOrNull { it.dateIso }?.durationMinutes
    val dailyMode = remember(lastSleep, isNightShiftToday, overdueTasksCount) {
        DailyModeAndOutflowsEngine.computeDailyMode(
            lastSleepMinutes = lastSleep,
            isNightShiftToday = isNightShiftToday,
            overdueTasksCount = overdueTasksCount
        )
    }
    val pulseItems = remember(recharges, giveGet, shoppingLists, todayIso) {
        DailyModeAndOutflowsEngine.buildUpcomingPulse(
            recharges = recharges,
            giveGetTransactions = giveGet,
            shoppingLists = shoppingLists,
            todayIso = todayIso
        )
    }
    val scienceInsights = remember(focusSessions, sleepLogs) {
        PersonalScienceEngine.computeInsights(focusSessions, sleepLogs, emptyList())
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
                Text("Daily Pulse", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        "${dailyMode.mode.emoji} ${dailyMode.mode.label}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                dailyMode.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (pulseItems.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                pulseItems.take(3).forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${item.emoji} ${item.title}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            item.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            scienceInsights.firstOrNull()?.let { ins ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    "📊 ${ins.title}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    ins.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
