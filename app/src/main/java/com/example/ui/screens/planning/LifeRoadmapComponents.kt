package com.example.ui.screens.planning

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.LifeDream
import com.example.domain.model.LifeMilestone
import com.example.domain.model.LifeMilestoneStatus
import com.example.domain.model.PlanItem
import com.example.domain.model.PlanLevel
import com.example.domain.model.ProjectItem
import com.example.domain.model.RoadmapCategories
import com.example.domain.model.RoadmapTimeHorizon
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LifeDatePickerField
import com.example.utils.DateUtils
import kotlin.math.roundToInt

/**
 * Life Roadmap board presenting two distinct sections inside Multi-Horizon Planning:
 * 1. Life Milestones (actionable, trackable targets linked with projects and plans)
 * 2. Dreams (aspirational visions kept independent until explicitly converted)
 */
@Composable
fun LifeRoadmapBoard(
    milestones: List<LifeMilestone>,
    dreams: List<LifeDream>,
    projects: List<ProjectItem>,
    plans: List<PlanItem>,
    onAddMilestone: () -> Unit,
    onEditMilestone: (LifeMilestone) -> Unit,
    onCycleMilestoneStatus: (LifeMilestone) -> Unit,
    onDeleteMilestone: (Long) -> Unit,
    onAddDream: () -> Unit,
    onEditDream: (LifeDream) -> Unit,
    onDeleteDream: (Long) -> Unit,
    onConvertDream: (LifeDream) -> Unit,
    modifier: Modifier = Modifier
) {
    val achievedCount = milestones.count { it.status == LifeMilestoneStatus.ACHIEVED }
    val convertedDreamsCount = dreams.count { it.isConverted }
    val projectsById = remember(projects) { projects.associateBy { it.id } }
    val plansById = remember(plans) { plans.associateBy { it.id } }
    val milestonesById = remember(milestones) { milestones.associateBy { it.id } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("life_roadmap_board"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Overview Header Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("roadmap_summary_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🗺️ Life Roadmap",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${milestones.size} milestones ($achievedCount achieved) • ${dreams.size} dreams ($convertedDreamsCount planned)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAddMilestone,
                            modifier = Modifier.weight(1f).testTag("roadmap_add_milestone_btn")
                        ) {
                            Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Milestone", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onAddDream,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f).testTag("roadmap_add_dream_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Dream", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Section 1: Life Milestones
        item {
            SectionHeader(
                title = "🏁 Life Milestones (${milestones.size})",
                badge = "$achievedCount achieved",
                modifier = Modifier.testTag("roadmap_milestones_section")
            )
        }

        if (milestones.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "🏁",
                    title = "No Life Milestones Yet",
                    description = "Capture major personal, career, health, or creative milestones and link them with projects or plans."
                )
            }
        } else {
            items(milestones, key = { "milestone_${it.id}" }) { milestone ->
                LifeMilestoneCard(
                    milestone = milestone,
                    linkedProjectName = milestone.linkedProjectId?.let { projectsById[it]?.name },
                    linkedPlanTitle = milestone.linkedPlanId?.let { plansById[it]?.title },
                    onCycleStatus = { onCycleMilestoneStatus(milestone) },
                    onEdit = { onEditMilestone(milestone) },
                    onDelete = { onDeleteMilestone(milestone.id) }
                )
            }
        }

        // Section 2: Dreams
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "✨ Dreams (${dreams.size})",
                badge = "Vision & Inspiration",
                modifier = Modifier.testTag("roadmap_dreams_section")
            )
        }

        if (dreams.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "✨",
                    title = "No Dreams Captured Yet",
                    description = "Dream freely without pressure. Dreams stay independent until you choose to turn one into a milestone or plan."
                )
            }
        } else {
            items(dreams, key = { "dream_${it.id}" }) { dream ->
                val linkedMilestoneTitle = dream.convertedMilestoneId?.let { milestonesById[it]?.title }
                val linkedPlanTitle = dream.convertedPlanId?.let { plansById[it]?.title }
                LifeDreamCard(
                    dream = dream,
                    linkedMilestoneTitle = linkedMilestoneTitle,
                    linkedPlanTitle = linkedPlanTitle,
                    onEdit = { onEditDream(dream) },
                    onDelete = { onDeleteDream(dream.id) },
                    onConvert = { onConvertDream(dream) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LifeMilestoneCard(
    milestone: LifeMilestone,
    linkedProjectName: String? = null,
    linkedPlanTitle: String? = null,
    onCycleStatus: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAchieved = milestone.status == LifeMilestoneStatus.ACHIEVED
    val accentColor = MaterialTheme.colorScheme.primary
    val containerColor = if (isAchieved) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = if (isAchieved) 0.7f else 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("life_milestone_card_${milestone.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { onCycleStatus() }
                        .semantics { contentDescription = "Cycle milestone status: ${milestone.status.displayName}" }
                        .testTag("milestone_status_toggle_${milestone.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAchieved) Icons.Default.CheckCircle else Icons.Default.Flag,
                        contentDescription = milestone.status.displayName,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = milestone.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (milestone.description.isNotBlank()) {
                        Text(
                            text = milestone.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(30.dp).testTag("milestone_edit_btn_${milestone.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Milestone", tint = accentColor, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(30.dp).testTag("milestone_delete_btn_${milestone.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Milestone", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Metadata badges (Status, Category, Horizon, Target Date)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.clickable { onCycleStatus() }
                ) {
                    Text(
                        text = milestone.status.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = milestone.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = milestone.timeHorizon.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (!milestone.targetDateIso.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Target: ${DateUtils.formatDisplayDate(milestone.targetDateIso)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Progress bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                LinearProgressIndicator(
                    progress = { (milestone.progressPercent.coerceIn(0, 100) / 100f) },
                    color = accentColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${milestone.progressPercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }

            // Linked Project / Plan badges
            if (!linkedProjectName.isNullOrBlank() || !linkedPlanTitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!linkedProjectName.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = accentColor, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(linkedProjectName, style = MaterialTheme.typography.labelSmall, color = accentColor)
                            }
                        }
                    }
                    if (!linkedPlanTitle.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(Icons.Default.Timeline, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(linkedPlanTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }

            if (milestone.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = milestone.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LifeDreamCard(
    dream: LifeDream,
    linkedMilestoneTitle: String? = null,
    linkedPlanTitle: String? = null,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onConvert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.tertiary
    val cardContainer = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.28f)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainer),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("life_dream_card_${dream.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Dream",
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dream.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (dream.description.isNotBlank()) {
                        Text(
                            text = dream.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(30.dp).testTag("dream_edit_btn_${dream.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Dream", tint = accentColor, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(30.dp).testTag("dream_delete_btn_${dream.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Dream", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = dream.category,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = accentColor, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = dream.desiredHorizon.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (!dream.targetDateIso.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = DateUtils.formatDisplayDate(dream.targetDateIso),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (dream.inspiration.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "\"${dream.inspiration}\"",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (dream.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = dream.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (dream.isConverted) {
                    val linkedSummary = listOfNotNull(
                        linkedMilestoneTitle?.let { "Milestone: $it" } ?: dream.convertedMilestoneId?.let { "Milestone linked" },
                        linkedPlanTitle?.let { "Plan: $it" } ?: dream.convertedPlanId?.let { "Plan linked" }
                    ).joinToString(" • ")
                    Text(
                        text = linkedSummary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).testTag("dream_converted_badge_${dream.id}")
                    )
                } else {
                    Text(
                        text = "Independent dream",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = onConvert,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("dream_convert_btn_${dream.id}")
                ) {
                    Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (dream.isConverted) "Plan Further" else "Plan Dream", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun HorizonRoadmapMilestonesSection(
    sectionTitle: String,
    milestones: List<LifeMilestone>,
    onCycleStatus: (LifeMilestone) -> Unit,
    onOpenRoadmap: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (milestones.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            title = "$sectionTitle (${milestones.size})",
            badge = "Life Roadmap"
        )
        milestones.forEach { milestone ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("horizon_roadmap_milestone_${milestone.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { onCycleStatus(milestone) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (milestone.status == LifeMilestoneStatus.ACHIEVED) Icons.Default.CheckCircle else Icons.Default.Flag,
                            contentDescription = milestone.status.displayName,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = milestone.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildString {
                            append(milestone.status.displayName)
                            append(" • ")
                            append("${milestone.progressPercent}%")
                            if (!milestone.targetDateIso.isNullOrBlank()) {
                                append(" • ${DateUtils.formatDisplayDate(milestone.targetDateIso)}")
                            }
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onOpenRoadmap) {
                        Text("Roadmap", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateEditLifeMilestoneDialog(
    initialMilestone: LifeMilestone? = null,
    projects: List<ProjectItem> = emptyList(),
    plans: List<PlanItem> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (LifeMilestone) -> Unit
) {
    var title by remember { mutableStateOf(initialMilestone?.title ?: "") }
    var description by remember { mutableStateOf(initialMilestone?.description ?: "") }
    var category by remember { mutableStateOf(initialMilestone?.category ?: "Personal") }
    var timeHorizon by remember { mutableStateOf(initialMilestone?.timeHorizon ?: RoadmapTimeHorizon.THIS_YEAR) }
    var targetDateIso by remember { mutableStateOf(initialMilestone?.targetDateIso ?: "") }
    var status by remember { mutableStateOf(initialMilestone?.status ?: LifeMilestoneStatus.PLANNED) }
    var progressPercent by remember { mutableIntStateOf(initialMilestone?.progressPercent ?: 0) }
    var notes by remember { mutableStateOf(initialMilestone?.notes ?: "") }
    var linkedProjectId by remember { mutableStateOf(initialMilestone?.linkedProjectId) }
    var linkedPlanId by remember { mutableStateOf(initialMilestone?.linkedPlanId) }
    var isTitleError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialMilestone != null) "Edit Life Milestone" else "New Life Milestone",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) isTitleError = false
                    },
                    label = { Text("Milestone Title *") },
                    isError = isTitleError,
                    supportingText = if (isTitleError) { { Text("Milestone title cannot be blank") } } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("milestone_dialog_title")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("milestone_dialog_description")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text("Category", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoadmapCategories.presets.forEach { cat ->
                        FilterChip(
                            selected = category.equals(cat, ignoreCase = true),
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Custom Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("milestone_dialog_category")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text("Status", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LifeMilestoneStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = {
                                status = st
                                if (st == LifeMilestoneStatus.ACHIEVED) progressPercent = 100
                            },
                            label = { Text(st.displayName, fontSize = 11.sp) },
                            modifier = Modifier.testTag("milestone_status_chip_${st.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("Time Horizon", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoadmapTimeHorizon.entries.forEach { horizon ->
                        FilterChip(
                            selected = timeHorizon == horizon,
                            onClick = { timeHorizon = horizon },
                            label = { Text(horizon.displayName, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LifeDatePickerField(
                    selectedDateIso = targetDateIso,
                    onDateSelected = { targetDateIso = it },
                    onClear = if (targetDateIso.isNotBlank()) { { targetDateIso = "" } } else null,
                    label = "Target Date (Optional)",
                    isNullable = true,
                    modifier = Modifier.fillMaxWidth().testTag("milestone_dialog_target_date")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text("Progress: $progressPercent%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = progressPercent.toFloat(),
                    onValueChange = { progressPercent = it.roundToInt().coerceIn(0, 100) },
                    valueRange = 0f..100f
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("milestone_dialog_notes")
                )

                if (projects.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Link Project (Optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = linkedProjectId == null,
                            onClick = { linkedProjectId = null },
                            label = { Text("None", fontSize = 11.sp) }
                        )
                        projects.forEach { proj ->
                            FilterChip(
                                selected = linkedProjectId == proj.id,
                                onClick = { linkedProjectId = proj.id },
                                label = { Text("${proj.emoji} ${proj.name}", fontSize = 11.sp) },
                                modifier = Modifier.testTag("milestone_link_project_${proj.id}")
                            )
                        }
                    }
                }

                if (plans.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Link Plan (Optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = linkedPlanId == null,
                            onClick = { linkedPlanId = null },
                            label = { Text("None", fontSize = 11.sp) }
                        )
                        plans.forEach { p ->
                            FilterChip(
                                selected = linkedPlanId == p.id,
                                onClick = { linkedPlanId = p.id },
                                label = { Text("${p.level.icon} ${p.title}", fontSize = 11.sp) },
                                modifier = Modifier.testTag("milestone_link_plan_${p.id}")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        isTitleError = true
                        return@Button
                    }
                    onSave(
                        (initialMilestone ?: LifeMilestone(title = title.trim())).copy(
                            title = title.trim(),
                            description = description.trim(),
                            category = category.trim().ifBlank { "Personal" },
                            timeHorizon = timeHorizon,
                            targetDateIso = targetDateIso.trim().ifBlank { null },
                            status = status,
                            progressPercent = progressPercent.coerceIn(0, 100),
                            notes = notes.trim(),
                            linkedProjectId = linkedProjectId,
                            linkedPlanId = linkedPlanId
                        )
                    )
                },
                modifier = Modifier.testTag("milestone_dialog_save_btn")
            ) {
                Text(if (initialMilestone != null) "Save Changes" else "Create Milestone")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CreateEditLifeDreamDialog(
    initialDream: LifeDream? = null,
    onDismiss: () -> Unit,
    onSave: (LifeDream) -> Unit
) {
    var title by remember { mutableStateOf(initialDream?.title ?: "") }
    var description by remember { mutableStateOf(initialDream?.description ?: "") }
    var category by remember { mutableStateOf(initialDream?.category ?: "Personal") }
    var desiredHorizon by remember { mutableStateOf(initialDream?.desiredHorizon ?: RoadmapTimeHorizon.ONE_TO_THREE_YEARS) }
    var targetDateIso by remember { mutableStateOf(initialDream?.targetDateIso ?: "") }
    var inspiration by remember { mutableStateOf(initialDream?.inspiration ?: "") }
    var notes by remember { mutableStateOf(initialDream?.notes ?: "") }
    var isTitleError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialDream != null) "Edit Dream" else "New Dream",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) isTitleError = false
                    },
                    label = { Text("Dream Title *") },
                    isError = isTitleError,
                    supportingText = if (isTitleError) { { Text("Dream title cannot be blank") } } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dream_dialog_title")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Vision / Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("dream_dialog_description")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text("Category", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoadmapCategories.presets.forEach { cat ->
                        FilterChip(
                            selected = category.equals(cat, ignoreCase = true),
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Custom Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dream_dialog_category")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text("Desired Time Horizon", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoadmapTimeHorizon.entries.forEach { horizon ->
                        FilterChip(
                            selected = desiredHorizon == horizon,
                            onClick = { desiredHorizon = horizon },
                            label = { Text(horizon.displayName, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LifeDatePickerField(
                    selectedDateIso = targetDateIso,
                    onDateSelected = { targetDateIso = it },
                    onClear = if (targetDateIso.isNotBlank()) { { targetDateIso = "" } } else null,
                    label = "Optional Target Date",
                    isNullable = true,
                    modifier = Modifier.fillMaxWidth().testTag("dream_dialog_target_date")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = inspiration,
                    onValueChange = { inspiration = it },
                    label = { Text("Inspiration / Why") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("dream_dialog_inspiration")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("dream_dialog_notes")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        isTitleError = true
                        return@Button
                    }
                    onSave(
                        (initialDream ?: LifeDream(title = title.trim())).copy(
                            title = title.trim(),
                            description = description.trim(),
                            category = category.trim().ifBlank { "Personal" },
                            desiredHorizon = desiredHorizon,
                            targetDateIso = targetDateIso.trim().ifBlank { null },
                            inspiration = inspiration.trim(),
                            notes = notes.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ),
                modifier = Modifier.testTag("dream_dialog_save_btn")
            ) {
                Text(if (initialDream != null) "Save Changes" else "Save Dream")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ConvertDreamDialog(
    dream: LifeDream,
    projects: List<ProjectItem>,
    plans: List<PlanItem>,
    onDismiss: () -> Unit,
    onConvertToMilestone: (targetDateIso: String?, linkedProjectId: Long?, linkedPlanId: Long?) -> Unit,
    onConvertToPlan: (level: PlanLevel, targetDateIso: String?) -> Unit
) {
    var convertAsMilestone by remember { mutableStateOf(true) }
    var targetPlanLevel by remember { mutableStateOf(dream.desiredHorizon.toSuggestedPlanLevel()) }
    var targetDateIso by remember { mutableStateOf(dream.targetDateIso ?: "") }
    var linkedProjectId by remember { mutableStateOf<Long?>(null) }
    var linkedPlanId by remember { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Plan Dream", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Choose how to turn \"${dream.title}\" into action. No tasks or deadlines are generated automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = convertAsMilestone,
                        onClick = { convertAsMilestone = true },
                        label = { Text("Life Milestone") },
                        modifier = Modifier.testTag("convert_mode_milestone")
                    )
                    FilterChip(
                        selected = !convertAsMilestone,
                        onClick = { convertAsMilestone = false },
                        label = { Text("Horizon Plan") },
                        modifier = Modifier.testTag("convert_mode_plan")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LifeDatePickerField(
                    selectedDateIso = targetDateIso,
                    onDateSelected = { targetDateIso = it },
                    onClear = if (targetDateIso.isNotBlank()) { { targetDateIso = "" } } else null,
                    label = "Target Date (Optional)",
                    isNullable = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!convertAsMilestone) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Plan Horizon", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(PlanLevel.MONTHLY, PlanLevel.QUARTERLY, PlanLevel.YEARLY).forEach { lvl ->
                            FilterChip(
                                selected = targetPlanLevel == lvl,
                                onClick = { targetPlanLevel = lvl },
                                label = { Text("${lvl.icon} ${lvl.displayName}", fontSize = 11.sp) }
                            )
                        }
                    }
                } else {
                    if (projects.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Link Project (Optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = linkedProjectId == null,
                                onClick = { linkedProjectId = null },
                                label = { Text("None", fontSize = 11.sp) }
                            )
                            projects.forEach { proj ->
                                FilterChip(
                                    selected = linkedProjectId == proj.id,
                                    onClick = { linkedProjectId = proj.id },
                                    label = { Text("${proj.emoji} ${proj.name}", fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                    if (plans.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Link Existing Plan (Optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = linkedPlanId == null,
                                onClick = { linkedPlanId = null },
                                label = { Text("None", fontSize = 11.sp) }
                            )
                            plans.forEach { p ->
                                FilterChip(
                                    selected = linkedPlanId == p.id,
                                    onClick = { linkedPlanId = p.id },
                                    label = { Text("${p.level.icon} ${p.title}", fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalizedDate = targetDateIso.trim().ifBlank { null }
                    if (convertAsMilestone) {
                        onConvertToMilestone(normalizedDate, linkedProjectId, linkedPlanId)
                    } else {
                        onConvertToPlan(targetPlanLevel, normalizedDate)
                    }
                },
                modifier = Modifier.testTag("dream_convert_confirm_btn")
            ) {
                Text(if (convertAsMilestone) "Create Milestone" else "Create Plan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
