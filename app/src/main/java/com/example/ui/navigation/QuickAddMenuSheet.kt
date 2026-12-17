package com.example.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.settings.SettingsSubpage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddMenuSheet(
    onDismiss: () -> Unit,
    onAddTask: () -> Unit,
    onAddHabit: () -> Unit,
    onAddReminder: () -> Unit,
    onAddProject: () -> Unit,
    onAddMedication: () -> Unit,
    onAddGiveGet: (() -> Unit)? = null,
    onNavigateToShifts: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onOpenOrganization: (() -> Unit)? = null,
    onOpenProjectManager: (() -> Unit)? = null,
    currentDestination: NavigationItem = NavigationItem.HOME,
    currentSettingsSubpage: SettingsSubpage = SettingsSubpage.HUB,
    modifier: Modifier = Modifier
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier.testTag("quick_add_menu_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Quick Create",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Text(
                text = "Add a new item to your daily workspace",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            QuickAddMenuItem(
                title = "New Task",
                subtitle = "Schedule a priority todo with subtasks and duration",
                icon = Icons.Filled.CheckCircle,
                badgeColor = Color(0xFF3B82F6),
                onClick = {
                    onDismiss()
                    onAddTask()
                },
                testTag = "quick_add_action_task"
            )

            QuickAddMenuItem(
                title = "New Habit",
                subtitle = "Track daily streak rituals and opportunities",
                icon = Icons.Filled.SelfImprovement,
                badgeColor = Color(0xFF10B981),
                onClick = {
                    onDismiss()
                    onAddHabit()
                },
                testTag = "quick_add_action_habit"
            )

            QuickAddMenuItem(
                title = "Quick Reminder",
                subtitle = "Set an exact time or recurring alert",
                icon = Icons.Filled.NotificationsActive,
                badgeColor = Color(0xFFF59E0B),
                onClick = {
                    onDismiss()
                    onAddReminder()
                },
                testTag = "quick_add_action_reminder"
            )

            QuickAddMenuItem(
                title = "Give & Get",
                subtitle = "Track money lent, borrowed items, or gifts",
                icon = Icons.Filled.CheckCircle,
                badgeColor = Color(0xFF06B6D4),
                onClick = {
                    onDismiss()
                    onAddGiveGet?.invoke()
                },
                testTag = "quick_add_action_give_get"
            )

            QuickAddMenuItem(
                title = "Shift Planner",
                subtitle = "Manage rotating schedules and shift exceptions",
                icon = Icons.Filled.NotificationsActive,
                badgeColor = Color(0xFF8B5CF6),
                onClick = {
                    onDismiss()
                    onNavigateToShifts?.invoke()
                },
                testTag = "quick_add_action_shifts"
            )

            QuickAddMenuItem(
                title = "New Medication",
                subtitle = "Log prescription schedule and dosage alerts",
                icon = Icons.Filled.Medication,
                badgeColor = Color(0xFFEF4444),
                onClick = {
                    onDismiss()
                    onAddMedication()
                },
                testTag = "quick_add_action_medication"
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            ProjectFooterNavigationBar(
                currentDestination = currentDestination,
                currentSettingsSubpage = currentSettingsSubpage,
                onOpenSettings = {
                    onDismiss()
                    onOpenSettings?.invoke()
                },
                onOpenOrganization = {
                    onDismiss()
                    onOpenOrganization?.invoke()
                },
                onOpenProjectManager = {
                    onDismiss()
                    onOpenProjectManager?.invoke()
                },
                onAddProject = {
                    onDismiss()
                    onAddProject()
                }
            )
        }
    }
}

/**
 * Redesigned Project Navigation footer bar replacing the standalone New Project item.
 * Exposes Settings, Organization, Project Manager, and the '+' New Project action
 * with clear selected/unselected visual semantics and 6-theme compatibility.
 */
@Composable
fun ProjectFooterNavigationBar(
    currentDestination: NavigationItem,
    currentSettingsSubpage: SettingsSubpage,
    onOpenSettings: () -> Unit,
    onOpenOrganization: () -> Unit,
    onOpenProjectManager: () -> Unit,
    onAddProject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isInSettings = currentDestination == NavigationItem.SETTINGS
    val isSettingsSelected = isInSettings && currentSettingsSubpage == SettingsSubpage.HUB
    val isOrganizationSelected = isInSettings && currentSettingsSubpage == SettingsSubpage.ORGANIZATION
    val isProjectManagerSelected = isInSettings && currentSettingsSubpage == SettingsSubpage.PROJECTS_LABELS

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("project_footer_navigation_bar")
    ) {
        Text(
            text = "Projects & Organization",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProjectFooterNavItem(
                    label = "Settings",
                    contentDesc = "Settings",
                    selectedIcon = Icons.Filled.Settings,
                    unselectedIcon = Icons.Outlined.Settings,
                    isSelected = isSettingsSelected,
                    onClick = onOpenSettings,
                    testTag = "footer_project_nav_settings",
                    modifier = Modifier.weight(1f)
                )

                ProjectFooterNavItem(
                    label = "Organization",
                    contentDesc = "Organization",
                    selectedIcon = Icons.Filled.AccountTree,
                    unselectedIcon = Icons.Outlined.AccountTree,
                    isSelected = isOrganizationSelected,
                    onClick = onOpenOrganization,
                    testTag = "footer_project_nav_organization",
                    modifier = Modifier.weight(1f)
                )

                ProjectFooterNavItem(
                    label = "Project Manager",
                    contentDesc = "Project Manager",
                    selectedIcon = Icons.Filled.FolderSpecial,
                    unselectedIcon = Icons.Outlined.Folder,
                    isSelected = isProjectManagerSelected,
                    onClick = onOpenProjectManager,
                    testTag = "footer_project_nav_manager",
                    modifier = Modifier.weight(1.1f)
                )

                Surface(
                    onClick = onAddProject,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .weight(0.9f)
                        .defaultMinSize(minHeight = 56.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = "New Project"
                        }
                        .testTag("footer_project_nav_add")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "New",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectFooterNavItem(
    label: String,
    contentDesc: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderStroke = if (isSelected) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
    } else {
        null
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        border = borderStroke,
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .semantics {
                selected = isSelected
                role = Role.Tab
                contentDescription = contentDesc
            }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isSelected) selectedIcon else unselectedIcon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun QuickAddMenuItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
