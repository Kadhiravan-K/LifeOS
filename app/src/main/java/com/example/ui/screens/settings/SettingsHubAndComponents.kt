package com.example.ui.screens.settings

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.utils.MorseCodeSecretMatcher
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.ui.components.EmojiInputDialog
import com.example.ui.components.HoneycombProfileSelector
import com.example.ui.screens.profile.CreateProfileDialog
import com.example.ui.screens.profile.DeleteProfileConfirmationDialog
import com.example.ui.screens.profile.EditProfilePreferencesDialog
import com.example.data.local.entities.ProfileEntity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import com.example.ui.theme.engine.AnimationSpeed
import com.example.ui.theme.engine.ThemedLoadingIndicator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.legal.LegalDocuments
import com.example.domain.model.HoneycombColorPresets
import com.example.domain.reset.ResetCategory
import com.example.domain.reset.ResetExecutionResult
import com.example.domain.templates.TemplateCatalog
import com.example.notifications.ExactAlarmStatus
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderScheduler
import com.example.ui.components.BackupRestoreDialog
import com.example.ui.components.ColorPickerDialog
import com.example.ui.components.ResetDataConfirmationDialog
import com.example.ui.components.SecureConfirmationDialog
import com.example.ui.components.TrashBinBottomSheet
import com.example.ui.feedback.FeedbackSoundType
import com.example.ui.screens.essentials.TrackersSubscriptionsScreen
import com.example.ui.screens.legal.LegalDocumentViewerDialog
import com.example.ui.screens.organization.ProjectsLabelsManagerScreen
import com.example.ui.screens.templates.TemplateBrowserDialog
import com.example.ui.viewmodel.LifeViewModel
import java.util.Locale

@Composable
internal fun SettingsHubView(
    userName: String,
    themeMode: String,
    activeThemeName: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onNavigateToSubpage: (SettingsSubpage) -> Unit,
    onNavigateToGamificationHub: () -> Unit,
    onNavigateToThemeGallery: () -> Unit = {},
    onNavigateToPlanning: () -> Unit = {},
    onNavigateToMedication: () -> Unit = {},
    isLifetimePremiumActive: Boolean = false,
    onSetLifetimePremium: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var morseSequence by remember { mutableStateOf("") }
    var lastMorseTime by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    var showChangelogDialog by remember { mutableStateOf(false) }
    val searchRegistry = remember {
        getSettingsSearchRegistry(
            onNavigateToThemeGallery = onNavigateToThemeGallery,
            onNavigateToPlanning = onNavigateToPlanning,
            onNavigateToGamification = onNavigateToGamificationHub,
            onNavigateToMedication = onNavigateToMedication
        )
    }

    val searchResults = remember(searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else {
            val q = searchQuery.trim().lowercase()
            searchRegistry.filter { item ->
                item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.keywords.any { it.lowercase().contains(q) }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("settings_hub")
    ) {
        // App Title & Tagline
        Column {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Personalize and manage your offline productivity system",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // SET-01: Settings Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search all settings (e.g. theme, alarm, trash, templates)...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Settings") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear Search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_search_bar")
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (searchQuery.isNotBlank()) {
            Text(
                text = "Search Results (${searchResults.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (searchResults.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("🔍", fontSize = 32.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No settings found for \"$searchQuery\"",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try searching for keywords like theme, clock, alarm, trash, projects, templates, or backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    searchResults.forEach { result ->
                        SettingsSearchResultCard(
                            item = result,
                            onClick = {
                                if (result.onDirectAction != null) {
                                    result.onDirectAction.invoke()
                                } else {
                                    onNavigateToSubpage(result.subpage)
                                }
                            }
                        )
                    }
                }
            }
        } else {
            Text(
                text = "Important Settings",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = if (maxWidth >= 600.dp) 3 else 2
                ) {
                    SettingsImportantCard(
                        icon = Icons.Default.Settings,
                        title = "General",
                        subtitle = "Profile, time & calendar",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToSubpage(SettingsSubpage.GENERAL) }
                    )
                    SettingsImportantCard(
                        icon = Icons.Default.Palette,
                        title = "Appearance",
                        subtitle = "$activeThemeName • $themeMode",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToSubpage(SettingsSubpage.APPEARANCE) }
                    )
                    SettingsImportantCard(
                        icon = Icons.Default.Notifications,
                        title = "Notifications",
                        subtitle = "Alarms & smart alerts",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToSubpage(SettingsSubpage.NOTIFICATIONS) }
                    )
                    SettingsImportantCard(
                        icon = Icons.Outlined.Folder,
                        title = "Organization",
                        subtitle = "Projects & essentials",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToSubpage(SettingsSubpage.ORGANIZATION) }
                    )
                    SettingsImportantCard(
                        icon = Icons.Default.Speed,
                        title = "Productivity",
                        subtitle = "Schedule & planning",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToSubpage(SettingsSubpage.PRODUCTIVITY) }
                    )
                    SettingsImportantCard(
                        icon = Icons.Default.Lock,
                        title = "Profile Security",
                        subtitle = "PIN & biometrics",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToSubpage(SettingsSubpage.PROFILE_LOCK) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Other Settings",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsNavigationCard(
                    icon = Icons.Default.EmojiEvents,
                    title = "Gamification & Progress",
                    subtitle = "Levels, XP points, sound & haptic rewards, gamification hub",
                    onClick = { onNavigateToSubpage(SettingsSubpage.GAMIFICATION) }
                )
                SettingsNavigationCard(
                    icon = Icons.Default.Storage,
                    title = "Data & Storage",
                    subtitle = "JSON backup & restore (SHA-256 verified), trash bin recovery, template browser",
                    onClick = { onNavigateToSubpage(SettingsSubpage.DATA_STORAGE) }
                )
                SettingsNavigationCard(
                    icon = Icons.Default.Security,
                    title = "Legal & Privacy",
                    subtitle = "Terms & Conditions, Privacy Policy, 100% offline-first pledge",
                    onClick = { onNavigateToSubpage(SettingsSubpage.LEGAL_PRIVACY) }
                )
                SettingsNavigationCard(
                    icon = Icons.Default.LibraryBooks,
                    title = "Glossary",
                    subtitle = "Offline terms, purchased items & learning planner categories",
                    onClick = { onNavigateToSubpage(SettingsSubpage.GLOSSARY) }
                )
                SettingsNavigationCard(
                    icon = Icons.Default.AutoAwesome,
                    title = "AI Model Context Protocol (MCP)",
                    subtitle = "Offline local MCP bridge, token security & interactive test console",
                    onClick = { onNavigateToSubpage(SettingsSubpage.MCP_BRIDGE) }
                )
                SettingsNavigationCard(
                    icon = Icons.Default.MenuBook,
                    title = "User Manual & UI Components",
                    subtitle = "Feature documentation and reusable UI component library",
                    onClick = { onNavigateToSubpage(SettingsSubpage.USER_MANUAL) }
                )
            }

            // v4.0.2 Productivity Tools & Planners (respects UserPreferences module visibility)
            val hubCtx = androidx.compose.ui.platform.LocalContext.current
            val hubPrefs = remember(hubCtx) { com.example.data.preferences.UserPreferences(hubCtx.applicationContext) }
            val showShoppingHub by hubPrefs.showModuleShoppingFlow.collectAsStateWithLifecycle(initialValue = true)
            val showEisenhowerHub by hubPrefs.showModuleEisenhowerFlow.collectAsStateWithLifecycle(initialValue = true)
            val showFocusHub by hubPrefs.showModuleFocusTimerFlow.collectAsStateWithLifecycle(initialValue = true)
            val showCalcHub by hubPrefs.showModuleCalculatorFlow.collectAsStateWithLifecycle(initialValue = true)
            val showRechargeHub by hubPrefs.showModuleRechargesFlow.collectAsStateWithLifecycle(initialValue = true)
            val showSleepHub by hubPrefs.showModuleSleepFlow.collectAsStateWithLifecycle(initialValue = true)

            run {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Planners & Productivity Tools",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (showShoppingHub) {
                        SettingsNavigationCard(
                            icon = Icons.Default.ShoppingCart,
                            title = "Shopping List & Purchase Planner",
                            subtitle = "Multi-list checklists, partial purchases, pricing & budgets",
                            onClick = { onNavigateToSubpage(SettingsSubpage.SHOPPING) }
                        )
                    }
                    if (showEisenhowerHub) {
                        SettingsNavigationCard(
                            icon = Icons.Default.GridView,
                            title = "Eisenhower Matrix",
                            subtitle = "Prioritize canonical tasks across four quadrants",
                            onClick = { onNavigateToSubpage(SettingsSubpage.EISENHOWER) }
                        )
                    }
                    if (showFocusHub) {
                        SettingsNavigationCard(
                            icon = Icons.Default.Timer,
                            title = "Focus Timer",
                            subtitle = "Pomodoro (25/5/15m), Stopwatch & session history",
                            onClick = { onNavigateToSubpage(SettingsSubpage.FOCUS_TIMER) }
                        )
                    }
                    if (showCalcHub) {
                        SettingsNavigationCard(
                            icon = Icons.Default.Calculate,
                            title = "Multi-Mode Calculator",
                            subtitle = "Standard, scientific, age, dates & overnight durations",
                            onClick = { onNavigateToSubpage(SettingsSubpage.CALCULATOR) }
                        )
                    }
                    if (showRechargeHub || showSleepHub) {
                        SettingsNavigationCard(
                            icon = Icons.Default.Schedule,
                            title = "Mobile Recharge & Sleep Trackers",
                            subtitle = "Validity countdowns, manual logs & optional screen-time sleep detection",
                            onClick = { onNavigateToSubpage(SettingsSubpage.RECHARGE_SLEEP) }
                        )
                    }
                    SettingsNavigationCard(
                        icon = Icons.Default.AutoAwesome,
                        title = "Obsession Mode",
                        subtitle = "Focused objectives, non-negotiables, milestones & recovery guard",
                        onClick = { onNavigateToSubpage(SettingsSubpage.OBSESSION) }
                    )
                    SettingsNavigationCard(
                        icon = Icons.Default.Description,
                        title = "Give & Get Ledger",
                        subtitle = "Track lent/borrowed items & money with contacts and balances",
                        onClick = { onNavigateToSubpage(SettingsSubpage.GIVE_GET) }
                    )
                    SettingsNavigationCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "Shift Planner",
                        subtitle = "Day/night shifts, weekly rotations, overrides & coverage",
                        onClick = { onNavigateToSubpage(SettingsSubpage.SHIFTS) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // About LifeOS Card with Hidden Morse Code Lifetime Secret
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { baseModifier ->
                        if (com.example.BuildConfig.DEBUG) {
                            baseModifier.pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        val now = System.currentTimeMillis()
                                        if (now - lastMorseTime > 3500L) {
                                            morseSequence = ""
                                        }
                                        lastMorseTime = now
                                        morseSequence += "."
                                        if (MorseCodeSecretMatcher.isSecretMatch(morseSequence)) {
                                            onSetLifetimePremium(true)
                                            morseSequence = ""
                                            Toast.makeText(context, "🌟 Debug Lifetime Premium Activated!", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onLongPress = {
                                        val now = System.currentTimeMillis()
                                        if (now - lastMorseTime > 3500L) {
                                            morseSequence = ""
                                        }
                                        lastMorseTime = now
                                        morseSequence += "-"
                                        if (MorseCodeSecretMatcher.isSecretMatch(morseSequence)) {
                                            onSetLifetimePremium(true)
                                            morseSequence = ""
                                            Toast.makeText(context, "🌟 Debug Lifetime Premium Activated!", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                )
                            }
                        } else {
                            baseModifier
                        }
                    }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("About LifeOS", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Version ${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE}) • Offline-First Release",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Zero cloud dependencies. Zero telemetry. Privacy-first offline architecture.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showChangelogDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whats_new_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("What's New & App Updates", fontSize = 12.sp)
                    }
                }
            }

            if (showChangelogDialog) {
                com.example.ui.components.AppChangelogDialog(
                    onDismiss = { showChangelogDialog = false },
                    onOpenPremiumStore = onNavigateToGamificationHub
                )
            }

            if (com.example.BuildConfig.DEBUG && isLifetimePremiumActive) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("👑 Lifetime Premium Active", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        TextButton(
                            onClick = {
                                onSetLifetimePremium(false)
                                Toast.makeText(context, "Lifetime plan removed", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text("Revoke Plan", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
internal fun SettingsSearchResultCard(
    item: SettingsSearchItem,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("settings_search_result_${item.title}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = item.category.uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SettingsGridNavigationCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("nav_grid_card_")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SettingsNavigationCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("nav_card_${title.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SettingsImportantCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clickable(onClick = onClick)
            .testTag("nav_card_${title.lowercase().replace(" ", "_")}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSubpageScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("subpage_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            content()
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
internal fun NotificationToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun ResetProfileDataSection(
    activeProfile: ProfileEntity?,
    isResetting: Boolean,
    onExecuteReset: (Set<ResetCategory>, (ResetExecutionResult) -> Unit) -> Unit,
    onNavigateToProfileSettings: (() -> Unit)? = null
) {
    var selectedCategories by remember { mutableStateOf<Set<ResetCategory>>(emptySet()) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_reset_profile_data")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header row with Icon, Title, and Profile Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reset Profile Data",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeProfile?.emoji?.takeIf { it.isNotBlank() } ?: "👤",
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = activeProfile?.name?.takeIf { it.isNotBlank() } ?: "Personal",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Selectively reset productivity modules strictly for the active profile. Your profile identity, survey responses, and lock security are strictly preserved.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Select All / Deselect All Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedCategories.isEmpty()) {
                        "No categories selected"
                    } else {
                        "Selected: ${selectedCategories.size} of ${ResetCategory.values().size}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selectedCategories.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { selectedCategories = ResetCategory.values().toSet() },
                        enabled = selectedCategories.size < ResetCategory.values().size && !isResetting,
                        modifier = Modifier.testTag("btn_reset_select_all")
                    ) {
                        Text("Select All", fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = { selectedCategories = emptySet() },
                        enabled = selectedCategories.isNotEmpty() && !isResetting,
                        modifier = Modifier.testTag("btn_reset_deselect_all")
                    ) {
                        Text("Deselect All", fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Checkbox List for each ResetCategory
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ResetCategory.values().forEach { category ->
                    val isChecked = category in selectedCategories
                    Surface(
                        color = if (isChecked) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isChecked) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isResetting) {
                                selectedCategories = if (isChecked) {
                                    selectedCategories - category
                                } else {
                                    selectedCategories + category
                                }
                            }
                            .semantics {
                                contentDescription = "${category.title}: ${if (isChecked) "Selected" else "Not selected"}"
                            }
                            .testTag("reset_category_item_${category.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selectedCategories = if (checked) {
                                        selectedCategories + category
                                    } else {
                                        selectedCategories - category
                                    }
                                },
                                enabled = !isResetting,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(category.iconEmoji, fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = category.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = category.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Destructive Action Button
            Button(
                onClick = { showConfirmDialog = true },
                enabled = selectedCategories.isNotEmpty() && !isResetting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_open_reset_confirm")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedCategories.isEmpty()) {
                        "Select Categories to Reset"
                    } else {
                        "Reset Selected Data (${selectedCategories.size})"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showConfirmDialog) {
        ResetDataConfirmationDialog(
            profileName = activeProfile?.name,
            profileEmoji = activeProfile?.emoji,
            selectedCategories = selectedCategories.toList(),
            isLoading = isResetting,
            onConfirmReset = {
                val targets = selectedCategories
                onExecuteReset(targets) { result ->
                    selectedCategories = when {
                        result.isCompleteSuccess -> emptySet()
                        result.isPartialSuccess -> result.failedCategories.keys
                        else -> selectedCategories
                    }
                    showConfirmDialog = false
                }
            },
            onDismiss = {
                if (!isResetting) {
                    showConfirmDialog = false
                }
            },
            onNavigateToProfileSettings = onNavigateToProfileSettings?.let { navigate ->
                {
                    if (!isResetting) {
                        showConfirmDialog = false
                        navigate()
                    }
                }
            }
        )
    }
}
