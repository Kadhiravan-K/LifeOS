package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.notifications.NotificationHelper
import com.example.security.ProfileSecurityManager
import com.example.ui.navigation.MainScreen
import com.example.ui.screens.security.ProfileUnlockScreen
import com.example.ui.theme.LifeOSTheme
import com.example.ui.viewmodel.LifeViewModel
import com.example.ui.viewmodel.LifeViewModelFactory
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private lateinit var viewModel: LifeViewModel
    private var currentIntentState by mutableStateOf<Intent?>(null)

    companion object {
        private const val REQUEST_CODE_NOTIFICATION_PERMISSION = 1001
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        currentIntentState = intent
    }

    override fun onStart() {
        super.onStart()
        if (::viewModel.isInitialized) {
            viewModel.onAppForegrounded()
        }
    }

    override fun onStop() {
        super.onStop()
        if (::viewModel.isInitialized) {
            viewModel.onAppBackgrounded()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentIntentState = intent
        enableEdgeToEdge()

        // Initialize local persistence & repository
        val database = AppDatabase.getInstance(applicationContext)
        val preferences = UserPreferences(applicationContext)
        val entitlementRepo = com.example.ui.theme.engine.LocalPremiumEntitlementRepository(applicationContext)
        val repository = LifeRepository(database, preferences, entitlementRepo)

        val viewModelFactory = LifeViewModelFactory(application, repository, preferences)
        viewModel = ViewModelProvider(this, viewModelFactory)[LifeViewModel::class.java]

        setContent {
            val activeThemeDef by viewModel.activeThemeDefinition.collectAsStateWithLifecycle()
            val themeMode by viewModel.themeModeFlow.collectAsStateWithLifecycle()
            val privacyShieldEnabled by viewModel.privacyShieldEnabledFlow.collectAsStateWithLifecycle()

            LaunchedEffect(privacyShieldEnabled) {
                if (privacyShieldEnabled) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> systemDark
            }

            val isLegalConsentComplete by viewModel.isLegalConsentComplete.collectAsStateWithLifecycle()
            val hasCompletedOnboarding by viewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()
            val animationSpeed by viewModel.animationSpeedFlow.collectAsStateWithLifecycle()
            val themeCustomization by viewModel.independentThemeCustomizationFlow.collectAsStateWithLifecycle()
            val currentThemeBgConfig by viewModel.currentThemeBackgroundConfig.collectAsStateWithLifecycle()

            // Initialize notifications, maintenance worker, and permission prompt ONLY after consent is granted
            LaunchedEffect(isLegalConsentComplete) {
                if (isLegalConsentComplete == true) {
                    try {
                        NotificationHelper.createNotificationChannels(this@MainActivity)
                        NotificationHelper.scheduleDailyReminder(this@MainActivity, 8, 0)
                    } catch (t: Throwable) {
                        android.util.Log.e("MainActivity", "Failed to initialize notification channels or daily reminders", t)
                    }
                    try {
                        com.example.notifications.MaintenanceWorker.schedulePeriodic(this@MainActivity)
                    } catch (t: Throwable) {
                        android.util.Log.e("MainActivity", "Failed to schedule background maintenance worker", t)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            try {
                                androidx.core.app.ActivityCompat.requestPermissions(
                                    this@MainActivity,
                                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                                    REQUEST_CODE_NOTIFICATION_PERMISSION
                                )
                            } catch (t: Throwable) {
                                android.util.Log.e("MainActivity", "Failed to request notification permission", t)
                            }
                        }
                    }
                }
            }

            com.example.ui.theme.engine.LifeOSThemeProvider(
                theme = activeThemeDef,
                isLightMode = !isDark,
                animationSpeed = animationSpeed,
                customization = themeCustomization
            ) {
                com.example.ui.theme.engine.ThemedAtmosphereBackground(backgroundConfig = currentThemeBgConfig) {
                    if (isLegalConsentComplete == null || hasCompletedOnboarding == null) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                            )
                        }
                    } else if (isLegalConsentComplete == false) {
                        com.example.ui.screens.legal.LegalConsentScreen(
                            onAcceptConsent = { termsVer, privacyVer ->
                                viewModel.recordLegalConsent(termsVer, privacyVer)
                            }
                        )
                    } else {
                        val isAppEntryDismissed by viewModel.isAppEntrySelectorDismissed.collectAsStateWithLifecycle()
                        val showOnStartup by viewModel.showProfileSelectorOnLaunchFlow.collectAsStateWithLifecycle()
                        val allProfiles by viewModel.allProfilesFlow.collectAsStateWithLifecycle()
                        val activeProfileId by viewModel.activeProfileIdFlow.collectAsStateWithLifecycle()
                        val onboardingError by viewModel.onboardingErrorMessage.collectAsStateWithLifecycle()

                        // Release 4 Collection 1: Per-Profile Application Lock
                        val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
                        val pendingProfileSwitchId by viewModel.pendingProfileSwitchId.collectAsStateWithLifecycle()
                        val targetProfileId = pendingProfileSwitchId ?: activeProfileId
                        val targetProfile = allProfiles.find { it.id == targetProfileId }
                            ?: com.example.data.local.entities.ProfileEntity.createDefaultPersonal()
                        val unlockSecurity by viewModel.unlockTargetSecurityFlow.collectAsStateWithLifecycle()
                        val coroutineScope = rememberCoroutineScope()

                        if (isAppLocked) {
                            ProfileUnlockScreen(
                                profileName = targetProfile.name,
                                profileEmoji = targetProfile.emoji,
                                authMethod = unlockSecurity?.authMethod ?: "PIN",
                                biometricEnabled = unlockSecurity?.biometricEnabled == true,
                                lockoutUntilEpochMs = unlockSecurity?.lockoutUntilEpochMs ?: 0L,
                                onUnlockAttempt = { credential ->
                                    viewModel.unlockProfile(credential)
                                },
                                onBiometricClick = {
                                    ProfileSecurityManager.showBiometricPrompt(
                                        activity = this@MainActivity,
                                        title = "Unlock ${targetProfile.name}",
                                        subtitle = "Authenticate to enter workspace",
                                        negativeButtonText = "Use Credential",
                                        onSuccess = {
                                            coroutineScope.launch {
                                                viewModel.unlockWithBiometric()
                                            }
                                        },
                                        onError = { /* handled gracefully */ },
                                        onCancel = { /* handled gracefully */ }
                                    )
                                },
                                onCancelSwitch = if (pendingProfileSwitchId != null) {
                                    { viewModel.cancelPendingProfileSwitch() }
                                } else null,
                                onResetLock = {
                                    coroutineScope.launch {
                                        viewModel.resetProfileLock(targetProfileId)
                                    }
                                }
                            )
                        } else if (hasCompletedOnboarding == false) {
                            com.example.ui.screens.onboarding.OnboardingSurveyScreen(
                                profileId = activeProfileId,
                                isEditMode = false,
                                errorMessage = onboardingError,
                                onErrorDismiss = { viewModel.clearOnboardingError() },
                                onComplete = { survey ->
                                    viewModel.saveProfileSurvey(survey)
                                },
                                onSkipAll = {
                                    viewModel.skipProfileSurvey(activeProfileId)
                                }
                            )
                        } else if (showOnStartup && !isAppEntryDismissed) {
                            com.example.ui.screens.profile.AppEntryProfileSelectorScreen(
                                profiles = allProfiles,
                                activeProfileId = activeProfileId,
                                showOnStartupPreference = showOnStartup,
                                onProfileSelected = { id ->
                                    viewModel.switchProfile(id)
                                },
                                onEnterWorkspace = { id ->
                                    viewModel.switchProfile(id)
                                    viewModel.dismissAppEntryProfileSelector()
                                },
                                onCreateProfile = { name, emoji, colorHex, type, sleepingTime, dailyWaterGoalMl ->
                                    viewModel.createProfile(
                                        name = name,
                                        emoji = emoji,
                                        colorHex = colorHex,
                                        type = type,
                                        sleepingTime = sleepingTime,
                                        dailyWaterGoalMl = dailyWaterGoalMl
                                    )
                                },
                                onToggleShowOnStartup = { show ->
                                    viewModel.setShowProfileSelectorOnLaunch(show)
                                }
                            )
                        } else {
                            val activeIntent = currentIntentState ?: intent
                            val shouldQuickAdd = activeIntent?.getBooleanExtra("extra_quick_add", false) == true
                            val targetProfId = activeIntent?.getLongExtra("extra_profile_id", -1L) ?: -1L
                            if (targetProfId > 0 && targetProfId != activeProfileId) {
                                LaunchedEffect(targetProfId) {
                                    viewModel.switchProfile(targetProfId)
                                }
                            }

                            val initialReportId = activeIntent?.getLongExtra(
                                com.example.notifications.NotificationHelper.EXTRA_REPORT_ID,
                                -1L
                            )?.takeIf { it > 0L }

                            val initialDest = if (activeIntent?.getStringExtra("extra_destination") == "analytics" || initialReportId != null) {
                                com.example.ui.navigation.NavigationItem.ANALYTICS
                            } else {
                                com.example.ui.navigation.NavigationItem.HOME
                            }
                            MainScreen(
                                viewModel = viewModel,
                                initialDestination = initialDest,
                                initialOpenQuickAdd = shouldQuickAdd,
                                initialReportId = initialReportId
                            )
                        }
                    }
                }
            }
        }
    }
}
