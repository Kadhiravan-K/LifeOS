package com.example.ui.screens.gamification

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.repository.V402Repository
import com.example.utils.DateUtils
import kotlinx.coroutines.launch

/**
 * v4.0.2 Streak Freeze inventory, idempotent redemption/consumption, personal best,
 * late-night Streak Saver settings, and transaction history card embedded in [GamificationScreen].
 */
@Composable
fun StreakFreezeRetentionCard(
    profileId: Long,
    currentCoins: Int,
    database: AppDatabase,
    v402Repository: V402Repository,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val todayIso = remember { DateUtils.todayString() }
    val gamEntity by database.gamificationDao().getProfileFlow(profileId).collectAsStateWithLifecycle(initialValue = null)
    val transactions by v402Repository.getStreakFreezeTransactionsFlow(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    var feedback by remember { mutableStateOf<String?>(null) }

    val freezeCount = gamEntity?.streakFreezeCount ?: 0
    val bestStreak = gamEntity?.bestStreak ?: 0
    val saverEnabled = gamEntity?.streakSaverEnabled ?: false
    val saverTime = gamEntity?.streakSaverTime ?: "21:30"
    val freezeCostCoins = 50

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth().testTag("streak_freeze_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("❄️ Streak Freeze & Retention", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        "Inventory: $freezeCount • Personal Best: $bestStreak days",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = currentCoins >= freezeCostCoins,
                    onClick = {
                        scope.launch {
                            val ok = v402Repository.grantStreakFreezeIdempotent(
                                profileId = profileId,
                                eventKey = "SF_BUY_${profileId}_${System.currentTimeMillis() / 60000L}",
                                coinCost = freezeCostCoins,
                                reason = "Redeemed for $freezeCostCoins coins",
                                dateIso = todayIso
                            )
                            feedback = if (ok) "Streak Freeze added!" else "Insufficient coins or already redeemed this minute."
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Buy Freeze (${freezeCostCoins}c)", fontSize = 11.sp)
                }
                OutlinedButton(
                    enabled = freezeCount > 0,
                    onClick = {
                        scope.launch {
                            val ok = v402Repository.consumeStreakFreezeIdempotent(
                                profileId = profileId,
                                eventKey = "SF_USE_${profileId}_$todayIso",
                                reason = "Manual streak protection",
                                dateIso = todayIso
                            )
                            feedback = if (ok) "Streak protected for $todayIso." else "Already used today or none available."
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Use Today", fontSize = 11.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Late-Night Streak Saver", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Optional reminder at $saverTime", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = saverEnabled,
                    onCheckedChange = { checked ->
                        scope.launch {
                            v402Repository.updateStreakSaverSettings(profileId, checked, saverTime)
                        }
                    }
                )
            }

            feedback?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }

            if (transactions.isNotEmpty()) {
                HorizontalDivider()
                Text("Freeze History (${transactions.size})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                transactions.take(5).forEach { tx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${tx.dateIso} • ${tx.reason}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text(
                            if (tx.delta > 0) "+${tx.delta}" else "${tx.delta}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (tx.delta > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
