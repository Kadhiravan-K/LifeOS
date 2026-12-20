package com.example.ui.screens.obsession

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.example.data.local.AppDatabase
import com.example.data.repository.ObsessionRepository
import com.example.domain.obsession.ObsessionEngine
import com.example.utils.DateUtils

/**
 * Compact Obsession Mode widget embedded on the LifeOS Home [DashboardScreen].
 * Displays only real persisted metrics from the active primary Obsession.
 */
@Composable
fun ObsessionDashboardWidget(
    profileId: Long,
    onOpenObsession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val container = remember(context) { com.example.di.LifeOsContainer.get(context) }
    val db = container.database
    val repo = container.obsessionRepository
    val todayIso = remember { DateUtils.todayString() }

    val profiles by remember(repo, profileId) {
        repo.getProfilesFlow(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val primary = remember(profiles) {
        profiles.firstOrNull { it.isPrimary && it.status != "ARCHIVED" }
            ?: profiles.firstOrNull { it.status == "ACTIVE" }
    }

    val milestones by remember(repo, profileId, primary?.id) {
        if (primary != null) repo.getMilestonesFlow(profileId, primary.id)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val sessions by remember(db, profileId) {
        db.focusDao().getSessionsForProfile(profileId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenObsession)
            .testTag("dashboard_obsession_widget")
    ) {
        if (primary == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text("🎯", fontSize = 22.sp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            "Obsession Mode",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Set a focused objective with daily non-negotiables & recovery guard",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Open Obsession Mode",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            val clock = remember(primary, todayIso) {
                ObsessionEngine.computeChallengeClock(primary, todayIso)
            }
            val breakdown = remember(primary, milestones, sessions, todayIso) {
                ObsessionEngine.computeProgressBreakdown(
                    profile = primary,
                    milestones = milestones,
                    todayCommitmentsScheduled = 0,
                    todayCommitmentsDone = 0,
                    sessions = sessions,
                    todayIso = todayIso
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(primary.emoji.ifBlank { "🎯" }, fontSize = 20.sp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                primary.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Day ${clock.currentDay}/${clock.totalDays} • ${clock.remainingDays}d left • ${breakdown.focusMinutesToday}m today",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        "${(breakdown.overallProgressFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { breakdown.overallProgressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}
