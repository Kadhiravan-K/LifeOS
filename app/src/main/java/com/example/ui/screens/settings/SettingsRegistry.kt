package com.example.ui.screens.settings

enum class SettingsSubpage {
    HUB,
    GENERAL,
    APPEARANCE,
    NOTIFICATIONS,
    ORGANIZATION,
    PROJECTS_LABELS,
    TRACKERS_SUBSCRIPTIONS,
    PRODUCTIVITY,
    GAMIFICATION,
    DATA_STORAGE,
    LEGAL_PRIVACY,
    USER_MANUAL,
    GLOSSARY,
    MCP_BRIDGE,
    REMINDER_HEALTH,
    SCHEDULED_REPORTS,
    PROFILE_LOCK,
    BOTTOM_NAV_CUSTOMIZATION,
    NAVIGATION_ANIMATIONS
}

data class SettingsSearchItem(
    val title: String,
    val subtitle: String,
    val category: String,
    val subpage: SettingsSubpage,
    val keywords: List<String> = emptyList(),
    val onDirectAction: (() -> Unit)? = null
)

fun getSettingsSearchRegistry(
    onNavigateToThemeGallery: () -> Unit = {},
    onNavigateToPlanning: () -> Unit = {},
    onNavigateToGamification: () -> Unit = {},
    onNavigateToMedication: () -> Unit = {}
): List<SettingsSearchItem> = listOf(
    SettingsSearchItem("User Profile & Name", "Change user name and profile emoji avatar", "General", SettingsSubpage.GENERAL, listOf("username", "profile", "emoji", "avatar", "name", "picture")),
    SettingsSearchItem("Clock Format", "12-hour (AM/PM) vs 24-hour system time format", "General", SettingsSubpage.GENERAL, listOf("12h", "24h", "clock", "time", "format")),
    SettingsSearchItem("First Day of Week", "Configure calendar start day: Monday, Saturday, or Sunday", "General", SettingsSubpage.GENERAL, listOf("week", "calendar", "monday", "saturday", "sunday", "first day")),
    SettingsSearchItem("Default Task Duration", "Set default duration presets (15m, 30m, 45m, 60m, 90m) and custom duration", "General", SettingsSubpage.GENERAL, listOf("duration", "minutes", "task length", "default", "presets")),
    SettingsSearchItem("Theme Gallery", "Explore and activate themes, animations and atmospheres", "Appearance & Themes", SettingsSubpage.APPEARANCE, listOf("themes", "palette", "dark mode", "light mode", "atmosphere", "cosmic", "arcane", "cyber", "adventure"), onDirectAction = onNavigateToThemeGallery),
    SettingsSearchItem("Dark / Light Mode", "Switch between System, Light, and Dark mode", "Appearance & Themes", SettingsSubpage.APPEARANCE, listOf("theme", "mode", "dark", "light", "display")),
    SettingsSearchItem("QR Tile Shapes & Density", "Configure Honeycomb shortcut shapes (Hexagon, Circle, Square) and sizes", "Appearance & Themes", SettingsSubpage.APPEARANCE, listOf("honeycomb", "shape", "hex", "circle", "square", "density", "tiles", "qr")),
    SettingsSearchItem("Completion Effects", "Toggle completion sound, vibration, and celebration animations", "Appearance & Themes", SettingsSubpage.APPEARANCE, listOf("completion", "sound", "vibration", "animation", "celebration", "audio")),
    SettingsSearchItem("Smart Alarms & Notifications", "P1 alarms, medication reminders, snooze intervals, and sound alerts", "Notifications & Alerts", SettingsSubpage.NOTIFICATIONS, listOf("alarm", "notification", "p1", "snooze", "quiet hours", "sound")),
    SettingsSearchItem("Medication Reminders", "Schedule dosage times, interval alerts, and override quiet hours", "Notifications & Alerts", SettingsSubpage.NOTIFICATIONS, listOf("medicine", "medication", "pills", "dose", "prescription"), onDirectAction = onNavigateToMedication),
    SettingsSearchItem("Quiet Hours Schedule", "Mute non-critical notifications during sleep hours", "Notifications & Alerts", SettingsSubpage.NOTIFICATIONS, listOf("quiet hours", "sleep", "do not disturb", "mute", "silence")),
    SettingsSearchItem("Reminder Health & Diagnostics", "Verify permissions, alarm quotas, battery restrictions, and inspect upcoming triggers", "Notifications & Alerts", SettingsSubpage.REMINDER_HEALTH, listOf("health", "diagnostics", "permission", "battery", "exact alarm", "test reminder", "upcoming", "troubleshooting")),
    SettingsSearchItem("Scheduled Productivity Reports", "Configure Daily, Weekly, Monthly, Quarterly & Yearly reports, retention, and view report history", "Notifications & Alerts", SettingsSubpage.SCHEDULED_REPORTS, listOf("reports", "productivity report", "scheduled", "weekly report", "monthly report", "quarterly", "yearly", "retention", "history")),
    SettingsSearchItem("Projects & Labels Manager", "Organize tasks by color-coded projects and custom tag labels", "Organization & Essentials", SettingsSubpage.PROJECTS_LABELS, listOf("projects", "labels", "tags", "categories", "folders")),
    SettingsSearchItem("Trackers & Subscriptions (My Essentials)", "Monitor monthly subscriptions, water intake, and recurring expenses", "Organization & Essentials", SettingsSubpage.TRACKERS_SUBSCRIPTIONS, listOf("essentials", "subscriptions", "expenses", "finance", "trackers", "spending")),
    SettingsSearchItem("Daily Schedule (Wake & Bed Time)", "Set wake up and bedtime hours for productivity planning", "Productivity & Schedule", SettingsSubpage.PRODUCTIVITY, listOf("schedule", "wake", "bed", "sleep", "routine", "hours")),
    SettingsSearchItem("Hydration Goal", "Configure daily target water intake in milliliters", "Productivity & Schedule", SettingsSubpage.PRODUCTIVITY, listOf("water", "hydration", "drink", "goal", "ml")),
    SettingsSearchItem("Daily Planning Wizard", "Guided time-blocking and priority alignment workflow", "Productivity & Schedule", SettingsSubpage.PRODUCTIVITY, listOf("planning", "wizard", "daily plan", "routine"), onDirectAction = onNavigateToPlanning),
    SettingsSearchItem("Gamification & XP Progress", "View levels, achievement badges, streaks, and reset XP profile", "Gamification & Progress", SettingsSubpage.GAMIFICATION, listOf("gamification", "xp", "level", "points", "badges", "streak", "rank"), onDirectAction = onNavigateToGamification),
    SettingsSearchItem("JSON Backup & Restore", "Export SHA-256 verified offline JSON backup or restore LifeOS database", "Data & Storage", SettingsSubpage.DATA_STORAGE, listOf("backup", "restore", "export", "import", "database", "json", "sha-256")),
    SettingsSearchItem("Trash Bin Recovery & Retention", "Restore deleted items and configure auto-delete retention period", "Data & Storage", SettingsSubpage.DATA_STORAGE, listOf("trash", "bin", "recovery", "retention", "delete", "purge")),
    SettingsSearchItem("Starter Productivity Templates", "Browse and import curated habit, task, and shortcut bundles", "Data & Storage", SettingsSubpage.DATA_STORAGE, listOf("templates", "bundles", "browse", "routines", "morning", "deep work", "bucket list", "packing", "wedding", "startup")),
    SettingsSearchItem("Reset Profile Data", "Selectively reset tasks, habits, projects, and modules with secure confirmation", "Data & Storage", SettingsSubpage.DATA_STORAGE, listOf("reset", "clear", "wipe", "delete", "erase", "data", "categories")),
    SettingsSearchItem("Terms & Conditions", "Review legal terms, offline pledge, and application licensing", "Legal & Privacy", SettingsSubpage.LEGAL_PRIVACY, listOf("terms", "conditions", "legal", "license", "eula")),
    SettingsSearchItem("Privacy Policy", "Offline-first privacy architecture, zero telemetry, local storage", "Legal & Privacy", SettingsSubpage.LEGAL_PRIVACY, listOf("privacy", "policy", "offline", "data", "security", "telemetry")),
    SettingsSearchItem("Glossary", "Offline glossary terms, purchased topics & learning planner categories", "Knowledge & Reference", SettingsSubpage.GLOSSARY, listOf("glossary", "library", "knowledge", "learning", "dsa", "formulas", "mathematics", "programming", "purchased", "mental models", "terms", "dictionary", "definitions", "packs")),
    SettingsSearchItem("AI Model Context Protocol Bridge", "100% offline local MCP bridge, token security & interactive JSON-RPC playground", "Developer & AI", SettingsSubpage.MCP_BRIDGE, listOf("mcp", "ai", "model context protocol", "token", "claude", "cursor", "llm", "bridge", "assistant")),
    SettingsSearchItem("User Manual & UI Components Library", "Explore 36 reusable frontend UI components and documentation", "User Manual", SettingsSubpage.USER_MANUAL, listOf("manual", "help", "guide", "components", "frontend", "ui library", "documentation")),
    SettingsSearchItem("Profile Lock & Security", "Configure PIN, password, pattern, biometric security, and Privacy Shield (FLAG_SECURE)", "Legal & Privacy", SettingsSubpage.PROFILE_LOCK, listOf("lock", "pin", "password", "pattern", "biometric", "fingerprint", "face", "security", "app lock", "privacy shield", "screenshot", "flag_secure")),
    SettingsSearchItem("Bottom Navigation Customization", "Customize shortcuts in positions 2 and 4 of five-position bottom bar", "Appearance & Themes", SettingsSubpage.BOTTOM_NAV_CUSTOMIZATION, listOf("bottom nav", "navigation", "slots", "shortcuts", "bar", "customize")),
    SettingsSearchItem("Navigation Animations", "Toggle themed floating Quick Add button animations for Arcane, Cyber, Adventure, Cosmic, and Glass", "Appearance & Themes", SettingsSubpage.NAVIGATION_ANIMATIONS, listOf("animation", "quick add", "arcane", "cyber", "adventure", "cosmic", "glass", "button", "effects"))
)
