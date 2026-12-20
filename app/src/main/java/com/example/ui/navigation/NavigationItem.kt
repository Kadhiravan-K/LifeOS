package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class NavigationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        route = "home",
        label = "Home",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    TASKS(
        route = "tasks",
        label = "Tasks",
        selectedIcon = Icons.Filled.CheckCircle,
        unselectedIcon = Icons.Outlined.CheckCircle
    ),
    CALENDAR(
        route = "calendar",
        label = "Calendar",
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth
    ),
    HABITS(
        route = "habits",
        label = "Habits",
        selectedIcon = Icons.Filled.SelfImprovement,
        unselectedIcon = Icons.Outlined.SelfImprovement
    ),
    CHALLENGE(
        route = "challenge",
        label = "75-Day",
        selectedIcon = Icons.Filled.LocalFireDepartment,
        unselectedIcon = Icons.Outlined.LocalFireDepartment
    ),
    SETTINGS(
        route = "settings",
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    ),
    PLANNING(
        route = "planning",
        label = "Planning",
        selectedIcon = Icons.Filled.CheckCircle,
        unselectedIcon = Icons.Outlined.CheckCircle
    ),
    GAMIFICATION(
        route = "gamification",
        label = "Hunter Ranks",
        selectedIcon = Icons.Filled.LocalFireDepartment,
        unselectedIcon = Icons.Outlined.LocalFireDepartment
    ),
    ANALYTICS(
        route = "analytics",
        label = "Analytics",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    MEDICATION(
        route = "medication",
        label = "Medicine",
        selectedIcon = Icons.Filled.CheckCircle,
        unselectedIcon = Icons.Outlined.CheckCircle
    ),
    THEMES(
        route = "themes",
        label = "Themes",
        selectedIcon = Icons.Filled.Palette,
        unselectedIcon = Icons.Outlined.Palette
    ),
    SHIFTS(
        route = "shifts",
        label = "Shifts",
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth
    ),
    GIVE_GET(
        route = "give_get",
        label = "Give & Get",
        selectedIcon = Icons.Filled.CheckCircle,
        unselectedIcon = Icons.Outlined.CheckCircle
    ),
    SHOPPING(
        route = "shopping",
        label = "Shopping",
        selectedIcon = Icons.Filled.CheckCircle,
        unselectedIcon = Icons.Outlined.CheckCircle
    ),
    EISENHOWER(
        route = "eisenhower",
        label = "Matrix",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    FOCUS_TIMER(
        route = "focus_timer",
        label = "Focus",
        selectedIcon = Icons.Filled.LocalFireDepartment,
        unselectedIcon = Icons.Outlined.LocalFireDepartment
    ),
    CALCULATOR(
        route = "calculator",
        label = "Calculator",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    RECHARGE_SLEEP(
        route = "recharge_sleep",
        label = "Recharge & Sleep",
        selectedIcon = Icons.Filled.SelfImprovement,
        unselectedIcon = Icons.Outlined.SelfImprovement
    ),
    OBSESSION(
        route = "obsession",
        label = "Obsession",
        selectedIcon = Icons.Filled.LocalFireDepartment,
        unselectedIcon = Icons.Outlined.LocalFireDepartment
    );

    companion object {
        val bottomNavItems: List<NavigationItem> = listOf(HOME, TASKS, CALENDAR, SETTINGS)

        // Centrally maintained list of valid customizable destinations for slots 2 & 4
        val customizableDestinations: List<NavigationItem> = listOf(
            TASKS,
            CALENDAR,
            HABITS,
            PLANNING,
            CHALLENGE,
            GAMIFICATION,
            ANALYTICS,
            MEDICATION,
            SHIFTS,
            GIVE_GET,
            SHOPPING,
            EISENHOWER,
            FOCUS_TIMER,
            CALCULATOR,
            RECHARGE_SLEEP,
            OBSESSION
        )

        fun fromSlotKey(key: String?, defaultItem: NavigationItem): NavigationItem {
            if (key.isNullOrBlank()) return defaultItem
            val found = entries.find { it.name.equals(key, ignoreCase = true) || it.route.equals(key, ignoreCase = true) }
            return if (found != null && found in customizableDestinations) found else defaultItem
        }
    }
}
