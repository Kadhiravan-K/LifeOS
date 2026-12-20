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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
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
import kotlinx.coroutines.launch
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: LifeViewModel,
    userName: String,
    themeMode: String,
    waterGoalMl: Int,
    notificationsEnabled: Boolean,
    hasInstalledDefaults: Boolean,
    wakeUpTime: String,
    bedTime: String,
    quietHoursStart: String,
    quietHoursEnd: String,
    clockFormat: String,
    firstDayOfWeek: String,
    defaultDuration: Int,
    onNavigateToThemeGallery: () -> Unit = {},
    onNavigateToPlanning: () -> Unit = {},
    onNavigateToGamification: () -> Unit = {},
    onNavigateToMedication: () -> Unit = {},
    resetTrigger: Int = 0,
    requestedSubpage: SettingsSubpage? = null,
    subpageRequestTrigger: Int = 0,
    onSubpageChanged: (SettingsSubpage) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentSubpage by remember {
        mutableStateOf(
            if (subpageRequestTrigger > 0 && requestedSubpage != null) requestedSubpage else SettingsSubpage.HUB
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    val isLifetimePremiumActive by viewModel.isLifetimePremiumActive.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfileFlow.collectAsStateWithLifecycle()
    val isResettingData by viewModel.isResettingData.collectAsStateWithLifecycle()

    // Resets to HUB on tab re-selection
    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            currentSubpage = SettingsSubpage.HUB
        }
    }

    // Direct navigation from Footer / External deep links
    LaunchedEffect(subpageRequestTrigger) {
        if (subpageRequestTrigger > 0 && requestedSubpage != null) {
            currentSubpage = requestedSubpage
        }
    }

    LaunchedEffect(currentSubpage) {
        onSubpageChanged(currentSubpage)
    }

    // Intercept Back button when inside any subpage
    if (currentSubpage != SettingsSubpage.HUB) {
        BackHandler { currentSubpage = SettingsSubpage.HUB }
    }

    // Direct routing to full screens
    when (currentSubpage) {
        SettingsSubpage.PROFILE_LOCK -> {
            ProfileLockSettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.BOTTOM_NAV_CUSTOMIZATION -> {
            BottomNavCustomizationScreen(
                viewModel = viewModel,
                onNavigateBack = { currentSubpage = SettingsSubpage.APPEARANCE }
            )
            return
        }
        SettingsSubpage.NAVIGATION_ANIMATIONS -> {
            NavigationAnimationsScreen(
                viewModel = viewModel,
                onNavigateBack = { currentSubpage = SettingsSubpage.APPEARANCE }
            )
            return
        }
        SettingsSubpage.PROJECTS_LABELS -> {
            ProjectsLabelsManagerScreen(
                viewModel = viewModel,
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.TRACKERS_SUBSCRIPTIONS -> {
            TrackersSubscriptionsScreen(
                viewModel = viewModel,
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.USER_MANUAL -> {
            com.example.ui.screens.manual.UserManualScreen(
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB },
                onNavigateToSubpage = { subpage -> currentSubpage = subpage }
            )
            return
        }
        SettingsSubpage.GLOSSARY -> {
            com.example.ui.screens.glossary.GlossaryScreen(
                viewModel = viewModel,
                onBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.MCP_BRIDGE -> {
            com.example.ui.screens.mcp.McpBridgeScreen(
                viewModel = viewModel,
                onBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.REMINDER_HEALTH -> {
            ReminderHealthScreen(
                onBack = { currentSubpage = SettingsSubpage.NOTIFICATIONS },
                viewModel = viewModel
            )
            return
        }
        SettingsSubpage.SCHEDULED_REPORTS -> {
            com.example.ui.screens.analytics.ProductivityReportsScreen(
                viewModel = viewModel,
                onBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.SHOPPING -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val db = remember(ctx) { com.example.data.local.AppDatabase.getInstance(ctx.applicationContext) }
            val prefs = remember(ctx) { com.example.data.preferences.UserPreferences(ctx.applicationContext) }
            val v402Repo = remember(db, prefs) { com.example.data.repository.V402Repository(db, prefs) }
            val activeProfId by viewModel.activeProfileIdFlow.collectAsStateWithLifecycle()
            com.example.ui.screens.shopping.ShoppingScreen(
                profileId = activeProfId,
                repository = v402Repo,
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.EISENHOWER -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val db = remember(ctx) { com.example.data.local.AppDatabase.getInstance(ctx.applicationContext) }
            val prefs = remember(ctx) { com.example.data.preferences.UserPreferences(ctx.applicationContext) }
            val v402Repo = remember(db, prefs) { com.example.data.repository.V402Repository(db, prefs) }
            com.example.ui.screens.productivity.EisenhowerMatrixScreen(
                viewModel = viewModel,
                v402Repository = v402Repo,
                database = db,
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.FOCUS_TIMER -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val db = remember(ctx) { com.example.data.local.AppDatabase.getInstance(ctx.applicationContext) }
            val prefs = remember(ctx) { com.example.data.preferences.UserPreferences(ctx.applicationContext) }
            val v402Repo = remember(db, prefs) { com.example.data.repository.V402Repository(db, prefs) }
            val activeProfId by viewModel.activeProfileIdFlow.collectAsStateWithLifecycle()
            com.example.ui.screens.productivity.FocusTimerScreen(
                profileId = activeProfId,
                repository = v402Repo,
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.CALCULATOR -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val db = remember(ctx) { com.example.data.local.AppDatabase.getInstance(ctx.applicationContext) }
            val prefs = remember(ctx) { com.example.data.preferences.UserPreferences(ctx.applicationContext) }
            val v402Repo = remember(db, prefs) { com.example.data.repository.V402Repository(db, prefs) }
            val activeProfId by viewModel.activeProfileIdFlow.collectAsStateWithLifecycle()
            com.example.ui.screens.calculator.CalculatorScreen(
                profileId = activeProfId,
                repository = v402Repo,
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.RECHARGE_SLEEP -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val db = remember(ctx) { com.example.data.local.AppDatabase.getInstance(ctx.applicationContext) }
            val prefs = remember(ctx) { com.example.data.preferences.UserPreferences(ctx.applicationContext) }
            val v402Repo = remember(db, prefs) { com.example.data.repository.V402Repository(db, prefs) }
            val activeProfId by viewModel.activeProfileIdFlow.collectAsStateWithLifecycle()
            com.example.ui.screens.trackers.RechargeAndSleepScreen(
                profileId = activeProfId,
                repository = v402Repo,
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB }
            )
            return
        }
        SettingsSubpage.OBSESSION -> {
            com.example.ui.screens.obsession.ObsessionScreen(
                viewModel = viewModel,
                onNavigateBack = { currentSubpage = SettingsSubpage.HUB },
                onOpenFocusTimer = { currentSubpage = SettingsSubpage.FOCUS_TIMER }
            )
            return
        }
        else -> {}
    }

    // Shared dialog states
    var showEditNameDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf(userName) }
    var showInstallConfirmDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showTrashBinSheet by remember { mutableStateOf(false) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var showHoneycombColorPicker by remember { mutableStateOf(false) }
    var showTemplateBrowserDialog by remember { mutableStateOf(false) }
    var showResetGamificationDialog by remember { mutableStateOf(false) }
    var showClearTemplatesDialog by remember { mutableStateOf(false) }
    var showProfileEmojiDialog by remember { mutableStateOf(false) }
    var showSurveyDialog by remember { mutableStateOf(false) }
    var showCreateProfileDialog by remember { mutableStateOf(false) }
    var showEditProfilePreferencesDialog by remember { mutableStateOf(false) }
    var profileToDelete by remember { mutableStateOf<ProfileEntity?>(null) }
    val resolvedIs24Hour = com.example.ui.components.resolveIs24HourFormat(
        androidx.compose.ui.platform.LocalContext.current,
        clockFormat
    )
    var viewingLegalDoc by remember { mutableStateOf<String?>(null) }

    var tempWakeUp by remember { mutableStateOf(wakeUpTime) }
    var tempBedTime by remember { mutableStateOf(bedTime) }
    var tempQuietStart by remember { mutableStateOf(quietHoursStart) }
    var tempQuietEnd by remember { mutableStateOf(quietHoursEnd) }

    // Reactive State flows
    val appearance by viewModel.honeycombAppearance.collectAsStateWithLifecycle()
    val completionSound by viewModel.completionSoundEnabled.collectAsStateWithLifecycle()
    val completionVibration by viewModel.completionVibrationEnabled.collectAsStateWithLifecycle()
    val completionAnimation by viewModel.completionAnimationEnabled.collectAsStateWithLifecycle()
    val gamificationProfile by viewModel.gamificationProfile.collectAsStateWithLifecycle()
    val gamificationSound by viewModel.gamificationSoundEnabled.collectAsStateWithLifecycle()
    val gamificationVibration by viewModel.gamificationVibrationEnabled.collectAsStateWithLifecycle()
    val installedTemplates by viewModel.installedTemplateIds.collectAsStateWithLifecycle()
    val defaultReminderBehavior by viewModel.defaultReminderBehavior.collectAsStateWithLifecycle()
    val activeThemeDef by viewModel.activeThemeDefinition.collectAsStateWithLifecycle()
    val completionSoundType by viewModel.completionSoundTypeFlow.collectAsStateWithLifecycle()
    val customSoundUri by viewModel.customSoundUriFlow.collectAsStateWithLifecycle()
    val customSoundFileName by viewModel.customSoundFileNameFlow.collectAsStateWithLifecycle()
    val trashRetentionDays by viewModel.trashRetentionDaysFlow.collectAsStateWithLifecycle()
    val userProfileEmoji by viewModel.userProfileEmojiFlow.collectAsStateWithLifecycle()
    val animationSpeed by viewModel.animationSpeedFlow.collectAsStateWithLifecycle()
    val customColorsEnabled by viewModel.customColorsEnabledFlow.collectAsStateWithLifecycle()
    val independentThemeCustomization by viewModel.independentThemeCustomizationFlow.collectAsStateWithLifecycle()

    // Smart Alerts & Notifications flows
    val notifMedicine by viewModel.notifMedicineEnabled.collectAsStateWithLifecycle()
    val notifTasks by viewModel.notifTasksEnabled.collectAsStateWithLifecycle()
    val notifHabits by viewModel.notifHabitsEnabled.collectAsStateWithLifecycle()
    val notifHydration by viewModel.notifHydrationEnabled.collectAsStateWithLifecycle()
    val notifCalendar by viewModel.notifCalendarEnabled.collectAsStateWithLifecycle()
    val notifQr by viewModel.notifQrEnabled.collectAsStateWithLifecycle()
    val notifChallenges by viewModel.notifChallengesEnabled.collectAsStateWithLifecycle()
    val notifGamification by viewModel.notifGamificationEnabled.collectAsStateWithLifecycle()
    val notifDailySummary by viewModel.notifDailySummaryEnabled.collectAsStateWithLifecycle()

    val defaultAlertStyle by viewModel.defaultAlertStyle.collectAsStateWithLifecycle()
    val notificationSoundChoice by viewModel.notificationSoundChoice.collectAsStateWithLifecycle()
    val notificationVibration by viewModel.notificationVibrationEnabled.collectAsStateWithLifecycle()
    val defaultSnoozeMinutes by viewModel.defaultSnoozeMinutes.collectAsStateWithLifecycle()
    val followUpEnabled by viewModel.followUpEnabled.collectAsStateWithLifecycle()
    val maxFollowUpCount by viewModel.maxFollowUpCount.collectAsStateWithLifecycle()
    val medicineOverrideQuietHours by viewModel.medicineOverrideQuietHours.collectAsStateWithLifecycle()
    val notificationPrivacyEnabled by viewModel.notificationPrivacyEnabled.collectAsStateWithLifecycle()
    val p1AlarmEnabled by viewModel.p1AlarmEnabled.collectAsStateWithLifecycle()
    val p1SnoozeMinutes by viewModel.p1SnoozeMinutes.collectAsStateWithLifecycle()
    val p1MaxSnoozeCount by viewModel.p1MaxSnoozeCount.collectAsStateWithLifecycle()
    val exactAlarmStatus by viewModel.exactAlarmStatus.collectAsStateWithLifecycle()

    val acceptedTermsVersion by viewModel.acceptedTermsVersion.collectAsStateWithLifecycle()
    val acceptedPrivacyVersion by viewModel.acceptedPrivacyVersion.collectAsStateWithLifecycle()
    val termsAcceptedTimestamp by viewModel.termsAcceptedTimestamp.collectAsStateWithLifecycle()

    val allProfiles by viewModel.allProfilesFlow.collectAsStateWithLifecycle()
    val activeProfileId by viewModel.activeProfileIdFlow.collectAsStateWithLifecycle()
    val currentSurvey by viewModel.currentProfileSurveyFlow.collectAsStateWithLifecycle()
    val showOnStartup by viewModel.showProfileSelectorOnLaunchFlow.collectAsStateWithLifecycle()

    // Subpage renderer
    when (currentSubpage) {
        SettingsSubpage.HUB -> {
            SettingsHubView(
                userName = userName,
                themeMode = themeMode,
                activeThemeName = activeThemeDef.name,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onNavigateToSubpage = {
                    searchQuery = ""
                    currentSubpage = it
                },
                onNavigateToGamificationHub = onNavigateToGamification,
                onNavigateToThemeGallery = onNavigateToThemeGallery,
                onNavigateToPlanning = onNavigateToPlanning,
                onNavigateToMedication = onNavigateToMedication,
                isLifetimePremiumActive = isLifetimePremiumActive,
                onSetLifetimePremium = { viewModel.setLifetimePremium(it) },
                modifier = modifier
            )
        }

        SettingsSubpage.GENERAL -> {
            SettingsSubpageScaffold(
                title = "General Settings",
                onBack = { currentSubpage = SettingsSubpage.HUB }
            ) {
                // Profile & Name (SET-06)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                        .clickable { showProfileEmojiDialog = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = userProfileEmoji, fontSize = 24.sp)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(text = "User Name & Avatar", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(text = userName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row {
                                IconButton(onClick = { showProfileEmojiDialog = true }) {
                                    Icon(Icons.Default.Mood, contentDescription = "Change Profile Emoji", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = {
                                    newName = userName
                                    showEditNameDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Name", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Workspace Profile & Isolation (Requirement #9, #19)
                val activeProfile = allProfiles.firstOrNull { it.id == activeProfileId }
                    ?: allProfiles.firstOrNull()
                    ?: com.example.data.local.entities.ProfileEntity.createDefaultPersonal()

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("settings_workspace_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(androidx.compose.ui.graphics.Color(activeProfile.colorHex).copy(alpha = 0.2f))
                                        .border(1.5.dp, androidx.compose.ui.graphics.Color(activeProfile.colorHex), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = activeProfile.emoji, fontSize = 22.sp)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "${activeProfile.name} Workspace",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = when {
                                            activeProfile.isDefault -> "Default Personal Workspace"
                                            activeProfile.type == com.example.data.local.entities.ProfileEntity.TYPE_WORK -> "Work Workspace"
                                            else -> "Custom Workspace"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Workspace Switcher & Profiles",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        HoneycombProfileSelector(
                            profiles = allProfiles,
                            activeProfileId = activeProfileId,
                            onProfileSelected = { newId -> viewModel.switchProfile(newId) },
                            onAddProfileClick = { showCreateProfileDialog = true },
                            onDeleteProfileClick = { prof -> profileToDelete = prof }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Profile Preferences & Survey",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        val sleepSummary = currentSurvey?.sleepingTime?.let {
                            com.example.ui.components.formatTimeDisplay(it, resolvedIs24Hour).ifBlank { it }
                        } ?: "Not set (Optional)"
                        val hydrationSummary = currentSurvey?.dailyWaterGoalMl?.let { "$it mL" } ?: "Not set (Optional)"

                        Text(
                            text = buildString {
                                append("• Usual sleep time: $sleepSummary\n")
                                append("• Daily hydration target: $hydrationSummary")
                                if (currentSurvey?.isCompleted == true && currentSurvey?.isSkipped == false) {
                                    append("\n• Gender: ${currentSurvey?.gender ?: "Unspecified"}\n")
                                    append("• Discovery: ${currentSurvey?.discoverySource ?: "Unspecified"}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("settings_profile_prefs_summary")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedButton(
                            onClick = { showEditProfilePreferencesDialog = true },
                            modifier = Modifier.fillMaxWidth().testTag("settings_edit_profile_preferences_btn")
                        ) {
                            Text("Edit Sleep & Hydration Preferences")
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showSurveyDialog = true },
                                modifier = Modifier.weight(1f).testTag("settings_edit_survey_btn")
                            ) {
                                Text(if (currentSurvey?.isCompleted == true) "Edit Survey" else "Take Survey")
                            }

                            Button(
                                onClick = { viewModel.openAppEntryProfileSelector() },
                                modifier = Modifier.weight(1f).testTag("settings_switch_workspace_btn")
                            ) {
                                Text("Switch Workspace")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setShowProfileSelectorOnLaunch(!showOnStartup) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = showOnStartup,
                                onCheckedChange = { viewModel.setShowProfileSelectorOnLaunch(it) }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Show workspace selector at startup",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Time & Preferences
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Clock Format", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("12h" to "12-hour (AM/PM)", "24h" to "24-hour").forEach { (valKey, label) ->
                                FilterChip(
                                    selected = clockFormat == valKey,
                                    onClick = { viewModel.updateClockFormat(valKey) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        Text("First Day of Week", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("MONDAY" to "Monday", "SATURDAY" to "Saturday", "SUNDAY" to "Sunday").forEach { (valKey, label) ->
                                FilterChip(
                                    selected = firstDayOfWeek == valKey,
                                    onClick = { viewModel.updateFirstDayOfWeek(valKey) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        Text("Default Task Duration", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 45, 60, 90).forEach { mins ->
                                FilterChip(
                                    selected = defaultDuration == mins,
                                    onClick = { viewModel.updateDefaultTaskDuration(mins) },
                                    label = { Text("$mins min") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    val newDur = (defaultDuration - 5).coerceAtLeast(5)
                                    viewModel.updateDefaultTaskDuration(newDur)
                                },
                                enabled = defaultDuration > 5
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease Duration")
                            }

                            var customDurationText by remember(defaultDuration) { mutableStateOf(defaultDuration.toString()) }
                            OutlinedTextField(
                                value = customDurationText,
                                onValueChange = { input ->
                                    val digits = input.filter { it.isDigit() }.take(3)
                                    customDurationText = digits
                                    val d = digits.toIntOrNull()
                                    if (d != null && d in 1..480) {
                                        viewModel.updateDefaultTaskDuration(d)
                                    }
                                },
                                label = { Text("Duration (1-480 min)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )

                            FilledTonalIconButton(
                                onClick = {
                                    val newDur = (defaultDuration + 5).coerceAtMost(480)
                                    viewModel.updateDefaultTaskDuration(newDur)
                                },
                                enabled = defaultDuration < 480
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase Duration")
                            }
                        }
                    }
                }
            }
        }

        SettingsSubpage.APPEARANCE -> {
            SettingsSubpageScaffold(
                title = "Appearance & Themes",
                onBack = { currentSubpage = SettingsSubpage.HUB }
            ) {
                // Theme Mode Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Dark / Light Mode", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").forEach { (mode, label) ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { viewModel.updateThemeMode(mode) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Active Theme & Gallery Button
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Active Theme", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    text = activeThemeDef.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Button(onClick = onNavigateToThemeGallery) {
                                Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Theme Gallery")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Bottom Navigation Customization
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("card_bottom_nav_customization")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentSubpage = SettingsSubpage.BOTTOM_NAV_CUSTOMIZATION }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bottom Navigation", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Customize shortcuts in positions 2 and 4", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Navigation Animations Control
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("card_nav_animations")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentSubpage = SettingsSubpage.NAVIGATION_ANIMATIONS }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Navigation Animations", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Toggle Quick-Add button animations per theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // QR Shortcut Tile Shapes (Global)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Quick Reminders (QR) Shape", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = "Choose the shape applied across all Quick Reminder tiles",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                com.example.domain.model.DashboardShape.HEXAGON to "⬡ Hexagon",
                                com.example.domain.model.DashboardShape.CIRCLE to "● Circle",
                                com.example.domain.model.DashboardShape.SQUARE to "■ Square"
                            ).forEach { (shape, label) ->
                                FilterChip(
                                    selected = appearance.shape == shape,
                                    onClick = { viewModel.setGlobalQrShape(shape) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Honeycomb Visual Styling
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Dashboard Layout & Density", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        val isCompact = appearance.hexagonSizeDp <= 64
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("DEFAULT" to "Normal", "COMPACT" to "Compact").forEach { (dens, label) ->
                                FilterChip(
                                    selected = if (dens == "COMPACT") isCompact else !isCompact,
                                    onClick = { viewModel.setHoneycombSize(if (dens == "COMPACT") 60 else 74) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Completion Confetti Animation", fontSize = 14.sp)
                            Switch(
                                checked = completionAnimation,
                                onCheckedChange = { viewModel.setCompletionAnimationEnabled(it) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Animation Speed Customization (#23)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Loading Animation Speed", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    text = "Adjust speed multiplier for spinners, transitions & atmosphere",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            // Live Preview Indicator
                            ThemedLoadingIndicator(size = 32.dp)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                AnimationSpeed.OFF to "Off (0×)",
                                AnimationSpeed.SLOW to "0.5× Slow",
                                AnimationSpeed.NORMAL to "1.0× Normal",
                                AnimationSpeed.FAST to "1.5× Fast",
                                AnimationSpeed.VERY_FAST to "2.0× Swift"
                            ).forEach { (speedTier, label) ->
                                FilterChip(
                                    selected = animationSpeed == speedTier,
                                    onClick = { viewModel.setAnimationSpeed(speedTier) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Independent Light / Dark Theme Customization (#4)
                var activePaletteModeIsLight by remember { mutableStateOf(themeMode == "LIGHT") }
                val currentPalette = independentThemeCustomization.getActivePalette(activePaletteModeIsLight)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Custom Theme Palettes", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    text = "Override primary, card, and background colors independently",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = customColorsEnabled,
                                onCheckedChange = { viewModel.setCustomColorsEnabled(it) }
                            )
                        }

                        if (customColorsEnabled) {
                            Spacer(modifier = Modifier.height(12.dp))

                            // Mode Selector Tabs (Light / Dark)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !activePaletteModeIsLight,
                                    onClick = { activePaletteModeIsLight = false },
                                    label = { Text("🌙 Dark Mode") },
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = activePaletteModeIsLight,
                                    onClick = { activePaletteModeIsLight = true },
                                    label = { Text("☀️ Light Mode") },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Live Mini Palette Preview
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = currentPalette.getSurfaceColor(MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (activePaletteModeIsLight) "Light Palette Live Preview" else "Dark Palette Live Preview",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = currentPalette.getPrimaryColor(MaterialTheme.colorScheme.primary)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = currentPalette.getAccentColor(MaterialTheme.colorScheme.tertiary)
                                        ) {
                                            Text(
                                                text = "Accent",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.Black,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = currentPalette.getCardColor(MaterialTheme.colorScheme.surfaceVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Card Surface Token Preview",
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Slot Customizers (Primary, Accent, Card, Surface, Background)
                            val presetColors = listOf(
                                0xFF3B82F6L to "Blue",
                                0xFF8B5CF6L to "Purple",
                                0xFFEC4899L to "Pink",
                                0xFF10B981L to "Emerald",
                                0xFFF59E0BL to "Amber",
                                0xFFEF4444L to "Red",
                                0xFF06B6D4L to "Cyan",
                                0xFF1E293BL to "Slate",
                                0xFF0F172AL to "Dark Slate",
                                0xFFFFFFFFL to "White"
                            )

                            listOf(
                                Triple("primary", "Primary Brand", currentPalette.primaryHex),
                                Triple("accent", "Accent Highlight", currentPalette.accentHex),
                                Triple("card", "Card Surface", currentPalette.cardHex),
                                Triple("surface", "App Surface", currentPalette.surfaceHex),
                                Triple("background", "Atmosphere Background", currentPalette.backgroundHex)
                            ).forEach { (slot, slotTitle, currentHex) ->
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(slotTitle, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        if (currentHex != null) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .background(Color(currentHex), CircleShape)
                                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Reset",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.clickable {
                                                        viewModel.updateCustomColor(activePaletteModeIsLight, slot, null)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        presetColors.forEach { (colorLong, colorLabel) ->
                                            val isSelected = currentHex == colorLong
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .background(Color(colorLong), CircleShape)
                                                    .border(
                                                        width = if (isSelected) 2.dp else 1.dp,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        viewModel.updateCustomColor(activePaletteModeIsLight, slot, colorLong)
                                                    }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { viewModel.resetCustomColors(activePaletteModeIsLight) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Reset ${if (activePaletteModeIsLight) "Light" else "Dark"} Palette to Defaults", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        SettingsSubpage.NOTIFICATIONS -> {
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshExactAlarmStatus(context)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val soundLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri ->
                if (uri != null) {
                    viewModel.importCustomSound(uri)
                }
            }

            SettingsSubpageScaffold(
                title = "Notifications & Smart Alerts",
                onBack = { currentSubpage = SettingsSubpage.HUB }
            ) {
                // Task Completion Sounds Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Task Completion Sound", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Audio effect played on completing tasks & habits", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = completionSound,
                                onCheckedChange = { viewModel.setCompletionSoundEnabled(it) }
                            )
                        }

                        if (completionSound) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Built-in Sound Profiles", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(8.dp))

                            val availableSounds = listOf(
                                FeedbackSoundType.BELL to "🔔 Tibetan Bell",
                                FeedbackSoundType.POP to "🫧 Crisp Pop",
                                FeedbackSoundType.RETRO to "👾 8-Bit Retro",
                                FeedbackSoundType.SUCCESS to "🏆 Victory Marimba",
                                FeedbackSoundType.HARP to "🪕 Celestial Harp",
                                FeedbackSoundType.TASK to "🎵 Default Chime",
                                FeedbackSoundType.HABIT to "🧘 Habit Bell",
                                FeedbackSoundType.WATER to "💧 Water Drop",
                                FeedbackSoundType.MILESTONE to "🌟 Milestone",
                                FeedbackSoundType.ALL_DONE to "🎉 All Done"
                            )

                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                availableSounds.forEach { (sndType, label) ->
                                    val isSelected = completionSoundType == sndType
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            viewModel.setCompletionSoundType(sndType)
                                            viewModel.playPreviewSound(sndType)
                                        },
                                        label = { Text(label, fontSize = 12.sp) },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { viewModel.playPreviewSound(sndType) },
                                                modifier = Modifier.size(20.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = "Preview $label",
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(12.dp))

                            Text("Custom Completion Sound", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(6.dp))

                            if (customSoundUri != null) {
                                val isCustomActive = completionSoundType == FeedbackSoundType.CUSTOM
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isCustomActive)
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                        else
                                            MaterialTheme.colorScheme.surface
                                    ),
                                    border = if (isCustomActive)
                                        androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    else
                                        androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isCustomActive)
                                                            MaterialTheme.colorScheme.primary
                                                        else
                                                            MaterialTheme.colorScheme.surfaceVariant
                                                    )
                                            ) {
                                                Icon(
                                                    Icons.Default.MusicNote,
                                                    contentDescription = null,
                                                    tint = if (isCustomActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = customSoundFileName ?: "Custom Sound",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (isCustomActive) "Currently Active Completion Sound" else "Imported Audio File",
                                                    fontSize = 11.sp,
                                                    color = if (isCustomActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.playPreviewSound(FeedbackSoundType.CUSTOM) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.PlayArrow,
                                                    contentDescription = "Preview custom sound",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (!isCustomActive) {
                                                Button(
                                                    onClick = { viewModel.setCompletionSoundType(FeedbackSoundType.CUSTOM) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Use as Sound", fontSize = 11.sp)
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = { soundLauncher.launch("audio/*") },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Change", fontSize = 11.sp)
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.removeCustomSound() },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { soundLauncher.launch("audio/*") },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Import Custom Audio File (.mp3, .wav, .ogg)")
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Select any audio file from your device storage to use as your completion chime.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                // Master Permission Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow LifeOS Notifications", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("All reminders are 100% scheduled on-device via AlarmManager", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = notificationsEnabled,
                                onCheckedChange = { isEnabled ->
                                    viewModel.toggleNotifications(isEnabled)
                                    if (isEnabled && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        context.startActivity(intent)
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Precise Reminders Card (REM-05)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Precise reminders", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                val statusDescription = when (exactAlarmStatus) {
                                    ExactAlarmStatus.GRANTED -> "Exact alarms are active. Reminders trigger precisely at scheduled times, even in low-power standby."
                                    ExactAlarmStatus.NOT_GRANTED -> "Exact alarms are restricted. Android may delay notifications by 10–15 minutes or during Doze mode to conserve battery. Tap to grant exact alarm scheduling in system settings."
                                    ExactAlarmStatus.NOT_NEEDED -> "Your Android version automatically guarantees exact timing for alarms without extra permissions."
                                }
                                Text(
                                    text = statusDescription,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            val badgeColor = when (exactAlarmStatus) {
                                ExactAlarmStatus.GRANTED -> androidx.compose.ui.graphics.Color(0xFF4CAF50)
                                ExactAlarmStatus.NOT_GRANTED -> androidx.compose.ui.graphics.Color(0xFFFF9800)
                                ExactAlarmStatus.NOT_NEEDED -> MaterialTheme.colorScheme.outline
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeColor.copy(alpha = 0.15f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = exactAlarmStatus.displayText,
                                    color = badgeColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (exactAlarmStatus == ExactAlarmStatus.NOT_GRANTED) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { ReminderScheduler.openExactAlarmSettings(context) },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Enable in Settings")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Reminder Health & Diagnostics Navigation Card (F-04 / IMP-02)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { currentSubpage = SettingsSubpage.REMINDER_HEALTH }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("🩺 Reminder Health & Diagnostics", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Inspect permissions, channels, battery optimization, and preview upcoming scheduled reminders.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Reminder Health",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Scheduled Productivity Reports Card (Issue 18)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { currentSubpage = SettingsSubpage.SCHEDULED_REPORTS }
                        .testTag("settings_scheduled_reports_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("📈 Scheduled Productivity Reports", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Configure Daily, Weekly, Monthly, Quarterly & Yearly reports, retention, and view report history.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Scheduled Productivity Reports",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // P1 Smart Alarms Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Priority 1 (P1) Smart Alarms", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Loud persistent alarm sound & full-screen notification for urgent tasks", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = p1AlarmEnabled,
                                onCheckedChange = { viewModel.setP1AlarmEnabled(it) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Notification Channels Breakdown
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Active Alert Categories", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(10.dp))

                        NotificationToggleRow("Medication & Health", notifMedicine) { viewModel.setNotifCategoryEnabled("MEDICINE", it) }
                        NotificationToggleRow("Task Reminders", notifTasks) { viewModel.setNotifCategoryEnabled("TASKS", it) }
                        NotificationToggleRow("Habit Reminders", notifHabits) { viewModel.setNotifCategoryEnabled("HABITS", it) }
                        NotificationToggleRow("Hydration Alerts", notifHydration) { viewModel.setNotifCategoryEnabled("HYDRATION", it) }
                        NotificationToggleRow("Calendar Schedule", notifCalendar) { viewModel.setNotifCategoryEnabled("CALENDAR", it) }
                        NotificationToggleRow("Quick Reminders (QR)", notifQr) { viewModel.setNotifCategoryEnabled("QR", it) }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Quiet Hours Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Quiet Hours Schedule", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Mute non-urgent notifications during sleep ($quietHoursStart - $quietHoursEnd)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = {
                            tempQuietStart = quietHoursStart
                            tempQuietEnd = quietHoursEnd
                            showScheduleDialog = true
                        }) {
                            Text("Adjust Quiet Hours")
                        }
                    }
                }
            }
        }

        SettingsSubpage.ORGANIZATION -> {
            SettingsSubpageScaffold(
                title = "Organization & Essentials",
                onBack = { currentSubpage = SettingsSubpage.HUB }
            ) {
                // Projects & Labels entry card
                SettingsNavigationCard(
                    icon = Icons.Outlined.Folder,
                    title = "Projects & Labels Manager",
                    subtitle = "Manage personal and work projects, custom color tags, and task associations.",
                    onClick = { currentSubpage = SettingsSubpage.PROJECTS_LABELS }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Trackers & Subscriptions entry card
                SettingsNavigationCard(
                    icon = Icons.Default.Speed,
                    title = "Trackers & Subscriptions (My Essentials)",
                    subtitle = "Smart odometers, vehicle oil, water filters, recurring subscriptions, and free/pro exports.",
                    onClick = { currentSubpage = SettingsSubpage.TRACKERS_SUBSCRIPTIONS }
                )
            }
        }

        SettingsSubpage.PRODUCTIVITY -> {
            SettingsSubpageScaffold(
                title = "Productivity & Schedule",
                onBack = { currentSubpage = SettingsSubpage.HUB }
            ) {
                // Daily Schedule Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Daily Sleep & Wake Schedule", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Wake: $wakeUpTime  •  Bedtime: $bedTime", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(onClick = {
                            tempWakeUp = wakeUpTime
                            tempBedTime = bedTime
                            showScheduleDialog = true
                        }) {
                            Text("Edit Daily Schedule")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Hydration Goal
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        var hydrationUnit by remember { mutableStateOf("ml") } // "ml", "L", "oz"
                        var customGoalText by remember(waterGoalMl, hydrationUnit) {
                            mutableStateOf(
                                when (hydrationUnit) {
                                    "L" -> String.format(java.util.Locale.US, "%.2f", waterGoalMl / 1000f)
                                    "oz" -> String.format(java.util.Locale.US, "%.1f", waterGoalMl / 29.5735f)
                                    else -> waterGoalMl.toString()
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Daily Hydration Goal", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            val displayGoal = when (hydrationUnit) {
                                "L" -> String.format(java.util.Locale.US, "%.2f L (%d ml)", waterGoalMl / 1000f, waterGoalMl)
                                "oz" -> String.format(java.util.Locale.US, "%.1f oz (%d ml)", waterGoalMl / 29.5735f, waterGoalMl)
                                else -> "$waterGoalMl ml"
                            }
                            Text(displayGoal, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Unit Selector Chips
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("ml" to "ml", "L" to "Liters", "oz" to "fl oz").forEach { (unitKey, unitLabel) ->
                                FilterChip(
                                    selected = hydrationUnit == unitKey,
                                    onClick = { hydrationUnit = unitKey },
                                    label = { Text(unitLabel) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Slider(
                            value = waterGoalMl.toFloat().coerceIn(1000f, 5000f),
                            onValueChange = { viewModel.updateWaterGoal(it.toInt()) },
                            valueRange = 1000f..5000f,
                            steps = 15
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = customGoalText,
                            onValueChange = { input ->
                                customGoalText = input
                                when (hydrationUnit) {
                                    "L" -> {
                                        val l = input.toDoubleOrNull()
                                        if (l != null && l in 0.5..10.0) {
                                            viewModel.updateWaterGoal((l * 1000).toInt())
                                        }
                                    }
                                    "oz" -> {
                                        val oz = input.toDoubleOrNull()
                                        if (oz != null && oz in 16.0..350.0) {
                                            viewModel.updateWaterGoal((oz * 29.5735f).toInt())
                                        }
                                    }
                                    else -> {
                                        val ml = input.filter { it.isDigit() }.toIntOrNull()
                                        if (ml != null && ml in 500..10000) {
                                            viewModel.updateWaterGoal(ml)
                                        }
                                    }
                                }
                            },
                            label = { Text("Custom Goal ($hydrationUnit, allows decimal)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Daily Planning Shortcut
                Button(
                    onClick = onNavigateToPlanning,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Daily Planning Wizard")
                }

                Spacer(modifier = Modifier.height(14.dp))

                // v4.0.2 Module Visibility Toggles (persisted in UserPreferences)
                val v402Ctx = androidx.compose.ui.platform.LocalContext.current
                val v402Prefs = remember(v402Ctx) { com.example.data.preferences.UserPreferences(v402Ctx.applicationContext) }
                val visScope = androidx.compose.runtime.rememberCoroutineScope()
                val showShopping by v402Prefs.showModuleShoppingFlow.collectAsStateWithLifecycle(initialValue = true)
                val showEisenhower by v402Prefs.showModuleEisenhowerFlow.collectAsStateWithLifecycle(initialValue = true)
                val showFocus by v402Prefs.showModuleFocusTimerFlow.collectAsStateWithLifecycle(initialValue = true)
                val showCalc by v402Prefs.showModuleCalculatorFlow.collectAsStateWithLifecycle(initialValue = true)
                val showRecharge by v402Prefs.showModuleRechargesFlow.collectAsStateWithLifecycle(initialValue = true)
                val showSleep by v402Prefs.showModuleSleepFlow.collectAsStateWithLifecycle(initialValue = true)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Module Visibility (Settings Hub)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            "Show or hide v4.0.2 planner and utility shortcuts on the Settings Hub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        NotificationToggleRow("Shopping List & Purchase Planner", showShopping) { v ->
                            visScope.launch { v402Prefs.setModuleVisibility("shopping", v) }
                        }
                        NotificationToggleRow("Eisenhower Matrix", showEisenhower) { v ->
                            visScope.launch { v402Prefs.setModuleVisibility("eisenhower", v) }
                        }
                        NotificationToggleRow("Focus Timer", showFocus) { v ->
                            visScope.launch { v402Prefs.setModuleVisibility("focus_timer", v) }
                        }
                        NotificationToggleRow("Multi-Mode Calculator", showCalc) { v ->
                            visScope.launch { v402Prefs.setModuleVisibility("calculator", v) }
                        }
                        NotificationToggleRow("Mobile Recharge Tracker", showRecharge) { v ->
                            visScope.launch { v402Prefs.setModuleVisibility("recharges", v) }
                        }
                        NotificationToggleRow("Sleep Log Tracker", showSleep) { v ->
                            visScope.launch { v402Prefs.setModuleVisibility("sleep", v) }
                        }
                    }
                }
            }
        }

        SettingsSubpage.GAMIFICATION -> {
            SettingsSubpageScaffold(
                title = "Gamification & Progress",
                onBack = { currentSubpage = SettingsSubpage.HUB }
            ) {
                // Profile Overview Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Level ${gamificationProfile.currentLevel}", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                                Text("${gamificationProfile.currentXp} Total XP Points", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(onClick = onNavigateToGamification) {
                                Text("Gamification Hub")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Toggles
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Gamification Audio Cues", fontSize = 14.sp)
                            Switch(checked = gamificationSound, onCheckedChange = { viewModel.setGamificationSound(it) })
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Gamification Haptics", fontSize = 14.sp)
                            Switch(checked = gamificationVibration, onCheckedChange = { viewModel.setGamificationVibration(it) })
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Reset Gamification Progress
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Gamification Progress", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Reset XP, hunter rank, and level progression for the active profile while keeping tasks and habits intact.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showResetGamificationDialog = true },
                            enabled = !isResettingData,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("btn_reset_gamification_progress")
                        ) {
                            Text("Reset Gamification Progress")
                        }
                    }
                }
            }
        }

        SettingsSubpage.DATA_STORAGE -> {
            SettingsSubpageScaffold(
                title = "Data & Storage",
                onBack = { currentSubpage = SettingsSubpage.HUB }
            ) {
                // Backup & Restore
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("JSON Backup & Restore (SHA-256 Verified)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Export a SHA-256 verified offline JSON backup (stored unencrypted) or restore an existing backup.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { showBackupRestoreDialog = true }) {
                            Text("Open Backup & Restore")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Trash Bin
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Trash Bin Recovery", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Restore accidentally deleted tasks or permanently purge old items.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        com.example.ui.components.RetentionDurationSelector(
                            retentionDays = trashRetentionDays,
                            onRetentionDaysChange = { days ->
                                if (days != null) viewModel.setTrashRetentionDays(days)
                            },
                            title = "Auto-delete retention period",
                            allowIndefinite = false,
                            maxDays = 365,
                            tagPrefix = "trash_retention"
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(onClick = { showTrashBinSheet = true }) {
                            Text("View Trash Bin")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Default Starter Templates
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Starter Productivity Templates", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Browse curated task templates and morning/evening routines.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            Button(onClick = { showTemplateBrowserDialog = true }) {
                                Text("Browse Catalog")
                            }
                            if (!hasInstalledDefaults) {
                                OutlinedButton(onClick = { showInstallConfirmDialog = true }) {
                                    Text("Install Defaults")
                                }
                            }
                            if (installedTemplates.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showClearTemplatesDialog = true },
                                    modifier = Modifier.testTag("btn_clear_installed_templates")
                                ) {
                                    Text("Clear Installed History")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Reset Profile Data (Issue 05)
                ResetProfileDataSection(
                    activeProfile = activeProfile,
                    isResetting = isResettingData,
                    onExecuteReset = { categories, onFinished ->
                        viewModel.performDataReset(categories) { result ->
                            onFinished(result)
                            if (result.isCompleteSuccess) {
                                Toast.makeText(
                                    context,
                                    "Successfully reset ${result.successfulCategories.size} categories for ${activeProfile?.name ?: "Personal Profile"}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else if (result.isPartialSuccess) {
                                Toast.makeText(
                                    context,
                                    "Reset ${result.successfulCategories.size} categories. Failed: ${result.failedCategories.keys.joinToString { it.title }}",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Data reset failed: ${result.failedCategories.values.firstOrNull() ?: "Unknown error"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    onNavigateToProfileSettings = {
                        currentSubpage = SettingsSubpage.GENERAL
                    }
                )
            }
        }

        SettingsSubpage.LEGAL_PRIVACY -> {
            SettingsSubpageScaffold(
                title = "Legal & Privacy",
                onBack = { currentSubpage = SettingsSubpage.HUB }
            ) {
                // Profile Lock & Security Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("card_profile_lock_settings")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentSubpage = SettingsSubpage.PROFILE_LOCK }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Profile Lock & Security", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Configure application lock and PIN/password/pattern/biometric protection", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Privacy Pledge Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("100% Offline & Private", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "LifeOS contains ZERO trackers, ZERO analytics, and ZERO internet permissions. Your data never leaves your device.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Documents Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Legal Agreements", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingLegalDoc = "TERMS" }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Terms & Conditions", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("Version: $acceptedTermsVersion", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingLegalDoc = "PRIVACY" }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Privacy Policy", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("Version: $acceptedPrivacyVersion", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        else -> {}
    }

    // --- Global Dialogs ---

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit User Name") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) {
                        viewModel.updateUserName(newName.trim())
                    }
                    showEditNameDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showScheduleDialog) {
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Configure Times") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tempWakeUp,
                        onValueChange = { tempWakeUp = it },
                        label = { Text("Wake-up Time (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tempBedTime,
                        onValueChange = { tempBedTime = it },
                        label = { Text("Bedtime (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tempQuietStart,
                        onValueChange = { tempQuietStart = it },
                        label = { Text("Quiet Hours Start") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tempQuietEnd,
                        onValueChange = { tempQuietEnd = it },
                        label = { Text("Quiet Hours End") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateWakeUpTime(tempWakeUp.trim())
                    viewModel.updateBedTime(tempBedTime.trim())
                    viewModel.updateQuietHours(tempQuietStart.trim(), tempQuietEnd.trim())
                    showScheduleDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showProfileEmojiDialog) {
        EmojiInputDialog(
            currentEmoji = userProfileEmoji,
            onEmojiSelected = { emoji ->
                viewModel.updateUserProfileEmoji(emoji)
                showProfileEmojiDialog = false
            },
            onDismiss = { showProfileEmojiDialog = false }
        )
    }

    if (showCreateProfileDialog) {
        CreateProfileDialog(
            onDismiss = { showCreateProfileDialog = false },
            is24Hour = resolvedIs24Hour,
            onConfirm = { name, emoji, colorHex, type, sleepingTime, dailyWaterGoalMl ->
                viewModel.createProfile(
                    name = name,
                    emoji = emoji,
                    colorHex = colorHex,
                    type = type,
                    sleepingTime = sleepingTime,
                    dailyWaterGoalMl = dailyWaterGoalMl
                )
                showCreateProfileDialog = false
            }
        )
    }

    if (showEditProfilePreferencesDialog) {
        val activeProfileForPrefs = allProfiles.firstOrNull { it.id == activeProfileId }
            ?: allProfiles.firstOrNull()
            ?: ProfileEntity.createDefaultPersonal()
        EditProfilePreferencesDialog(
            profileName = activeProfileForPrefs.name,
            profileEmoji = activeProfileForPrefs.emoji,
            initialSleepingTime = currentSurvey?.sleepingTime,
            initialWaterGoalMl = currentSurvey?.dailyWaterGoalMl,
            is24Hour = resolvedIs24Hour,
            onDismiss = { showEditProfilePreferencesDialog = false },
            onConfirm = { sleepingTime, dailyWaterGoalMl ->
                viewModel.updateProfileSleepAndHydration(
                    profileId = activeProfileId,
                    sleepingTime = sleepingTime,
                    dailyWaterGoalMl = dailyWaterGoalMl
                )
                showEditProfilePreferencesDialog = false
            }
        )
    }

    profileToDelete?.let { prof ->
        DeleteProfileConfirmationDialog(
            profile = prof,
            onDismiss = { profileToDelete = null },
            onConfirm = {
                viewModel.deleteProfile(prof.id)
                profileToDelete = null
            }
        )
    }

    if (showSurveyDialog) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showSurveyDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            com.example.ui.screens.onboarding.OnboardingSurveyScreen(
                profileId = activeProfileId,
                initialSurvey = currentSurvey,
                isEditMode = true,
                onComplete = { survey ->
                    viewModel.saveProfileSurvey(survey)
                    showSurveyDialog = false
                },
                onSkipAll = {
                    showSurveyDialog = false
                }
            )
        }
    }

    if (showBackupRestoreDialog) {
        BackupRestoreDialog(viewModel = viewModel, onDismiss = { showBackupRestoreDialog = false })
    }

    if (showTrashBinSheet) {
        TrashBinBottomSheet(viewModel = viewModel, onDismiss = { showTrashBinSheet = false })
    }

    if (showTemplateBrowserDialog) {
        TemplateBrowserDialog(
            installedTemplateIds = installedTemplates,
            onInstallTemplate = { template, habitIndices, taskIndices, onComplete ->
                viewModel.installTemplate(template, habitIndices, taskIndices, onComplete)
            },
            onDismiss = { showTemplateBrowserDialog = false }
        )
    }

    if (showInstallConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showInstallConfirmDialog = false },
            title = { Text("Install Default Productivity Templates?") },
            text = { Text("This will add preconfigured habits and starter projects.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.installDefaultRoutines()
                    showInstallConfirmDialog = false
                }) {
                    Text("Install")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInstallConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showResetGamificationDialog) {
        ResetDataConfirmationDialog(
            profileName = activeProfile?.name,
            profileEmoji = activeProfile?.emoji,
            selectedCategories = listOf(ResetCategory.GAMIFICATION),
            isLoading = isResettingData,
            onConfirmReset = {
                viewModel.performDataReset(setOf(ResetCategory.GAMIFICATION)) { result ->
                    showResetGamificationDialog = false
                    if (result.isCompleteSuccess) {
                        Toast.makeText(context, "Gamification progress reset", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(
                            context,
                            "Gamification reset failed: ${result.failedCategories.values.firstOrNull() ?: "Unknown error"}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            },
            onDismiss = { showResetGamificationDialog = false },
            onNavigateToProfileSettings = {
                showResetGamificationDialog = false
                currentSubpage = SettingsSubpage.GENERAL
            }
        )
    }

    if (showClearTemplatesDialog) {
        SecureConfirmationDialog(
            title = "Clear Installed Template History?",
            message = "This resets the record of installed starter templates so templates can be reinstalled if needed.",
            consequenceText = "Existing tasks, habits, and projects created from templates will remain intact.",
            confirmLabel = "Clear History",
            isDestructive = false,
            onConfirm = {
                viewModel.clearInstalledTemplates()
                showClearTemplatesDialog = false
                Toast.makeText(context, "Installed template history cleared", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearTemplatesDialog = false }
        )
    }

    viewingLegalDoc?.let { docType ->
        LegalDocumentViewerDialog(
            title = if (docType == "TERMS") LegalDocuments.TERMS_OF_SERVICE_TITLE else LegalDocuments.PRIVACY_POLICY_TITLE,
            content = if (docType == "TERMS") LegalDocuments.TERMS_OF_SERVICE_CONTENT else LegalDocuments.PRIVACY_POLICY_CONTENT,
            onDismiss = { viewingLegalDoc = null }
        )
    }
}
