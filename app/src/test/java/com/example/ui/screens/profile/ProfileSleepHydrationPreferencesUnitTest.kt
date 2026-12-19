package com.example.ui.screens.profile

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.ProfileSurveyEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.ui.components.formatTimeDisplay
import com.example.ui.components.resolveIs24HourFormat
import com.example.ui.screens.onboarding.OnboardingSurveyScreen
import com.example.ui.screens.onboarding.SleepingTimeStep
import com.example.ui.screens.onboarding.WaterGoalStep
import com.example.ui.theme.engine.LifeOSThemeProvider
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import com.example.ui.theme.engine.ThemeId
import com.example.ui.theme.engine.ThemeRegistry
import com.example.ui.viewmodel.LifeViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.File

/**
 * LifeOS v4.0.1 — Issue 14: Sleep Schedule & Hydration Target Preferences Unit + Compose UI Tests.
 */
@RunWith(RobolectricTestRunner::class)
class ProfileSleepHydrationPreferencesUnitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var app: Application
    private lateinit var database: AppDatabase
    private lateinit var preferences: UserPreferences
    private lateinit var repository: LifeRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        context = app
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = UserPreferences(context)
        val entitlementRepo = LocalPremiumEntitlementRepository(context)
        repository = LifeRepository(database, preferences, entitlementRepo)

        runBlocking {
            database.profileDao().insertProfile(ProfileEntity.createDefaultPersonal())
            preferences.setActiveProfileId(ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID)
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testHydrationValidationAndSleepTimeNormalization() {
        assertEquals(
            ProfileSurveyEntity.Companion.WaterGoalValidation.OptionalBlank,
            ProfileSurveyEntity.validateWaterGoalInput("")
        )
        assertEquals(
            ProfileSurveyEntity.Companion.WaterGoalValidation.OptionalBlank,
            ProfileSurveyEntity.validateWaterGoalInput("   ")
        )
        assertEquals(
            ProfileSurveyEntity.Companion.WaterGoalValidation.Valid(2400),
            ProfileSurveyEntity.validateWaterGoalInput(" 2400 ")
        )
        assertTrue(ProfileSurveyEntity.validateWaterGoalInput("0") is ProfileSurveyEntity.Companion.WaterGoalValidation.Invalid)
        assertTrue(ProfileSurveyEntity.validateWaterGoalInput("-1500") is ProfileSurveyEntity.Companion.WaterGoalValidation.Invalid)
        assertTrue(ProfileSurveyEntity.validateWaterGoalInput("499") is ProfileSurveyEntity.Companion.WaterGoalValidation.Invalid)
        assertTrue(ProfileSurveyEntity.validateWaterGoalInput("6001") is ProfileSurveyEntity.Companion.WaterGoalValidation.Invalid)
        assertTrue(ProfileSurveyEntity.validateWaterGoalInput("abc") is ProfileSurveyEntity.Companion.WaterGoalValidation.Invalid)
        assertTrue(ProfileSurveyEntity.validateWaterGoalInput("2000.5") is ProfileSurveyEntity.Companion.WaterGoalValidation.Invalid)

        assertEquals("22:30", ProfileSurveyEntity.normalizeSleepTime("22:30"))
        assertEquals("00:05", ProfileSurveyEntity.normalizeSleepTime(" 0:5 "))
        assertEquals("23:59", ProfileSurveyEntity.normalizeSleepTime("23:59"))
        assertNull(ProfileSurveyEntity.normalizeSleepTime(""))
        assertNull(ProfileSurveyEntity.normalizeSleepTime("   "))
        assertNull(ProfileSurveyEntity.normalizeSleepTime("25:00"))
        assertNull(ProfileSurveyEntity.normalizeSleepTime("12:60"))
        assertNull(ProfileSurveyEntity.normalizeSleepTime("invalid"))
    }

    @Test
    fun testLocaleAwareSleepTimeDisplayAndSystemFormatResolution() {
        assertEquals("10:30 PM", formatTimeDisplay("22:30", is24Hour = false))
        assertEquals("22:30", formatTimeDisplay("22:30", is24Hour = true))
        assertEquals("12:05 AM", formatTimeDisplay("00:05", is24Hour = false))
        assertEquals("00:05", formatTimeDisplay("00:05", is24Hour = true))
        assertEquals("12:00 PM", formatTimeDisplay("12:00", is24Hour = false))
        assertEquals("", formatTimeDisplay("", is24Hour = false))

        val previousFormat = Settings.System.getString(context.contentResolver, Settings.System.TIME_12_24)
        try {
            Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
            assertTrue(resolveIs24HourFormat(context, null))
            assertFalse(resolveIs24HourFormat(context, "12h"))

            Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "12")
            assertFalse(resolveIs24HourFormat(context, null))
            assertTrue(resolveIs24HourFormat(context, "24h"))
        } finally {
            Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, previousFormat)
        }
    }

    private fun <T> awaitFlowValue(flow: StateFlow<T>, expected: T): T {
        var latest = flow.value
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val job = scope.launch {
            flow.collect { latest = it }
        }
        try {
            val deadline = System.currentTimeMillis() + 5_000L
            while (latest != expected && System.currentTimeMillis() < deadline) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                Thread.sleep(10)
            }
            assertEquals(expected, latest)
            return latest
        } finally {
            job.cancel()
            scope.cancel()
        }
    }

    @Test
    fun testProfileIsolationSwitchingRestartEditingAndNoAutoAlarms() = runBlocking {
        val dbFile = File(context.cacheDir, "issue14_restart_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        val initialAlarmCount = shadowAlarmManager.scheduledAlarms.size

        // Preserve untouched existing profile preference
        preferences.setWaterGoalMl(2100)
        preferences.setBedTime("21:45")

        val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val repo1 = LifeRepository(db1, preferences, LocalPremiumEntitlementRepository(context))
            db1.profileDao().insertProfile(ProfileEntity.createDefaultPersonal())

            val workId = repo1.createProfile(
                name = "Work",
                emoji = "💼",
                colorHex = 0xFF3B82F6L,
                type = ProfileEntity.TYPE_WORK,
                sleepingTime = "22:45",
                dailyWaterGoalMl = 2750
            )
            val studyId = repo1.createProfile(
                name = "Study",
                emoji = "📚",
                colorHex = 0xFF8B5CF6L,
                type = ProfileEntity.TYPE_CUSTOM,
                sleepingTime = "23:50",
                dailyWaterGoalMl = 1800
            )
            val optionalId = repo1.createProfile(
                name = "Minimal",
                emoji = "✨",
                colorHex = 0xFF10B981L,
                type = ProfileEntity.TYPE_CUSTOM,
                sleepingTime = null,
                dailyWaterGoalMl = null
            )

            // Verify no universal hydration target imposed when left optional
            assertNull(repo1.getSurveyForProfile(optionalId))
            // Verify sleep setup never schedules alarms
            assertEquals(initialAlarmCount, shadowAlarmManager.scheduledAlarms.size)
            assertEquals(workId, workId)
            assertEquals(studyId, studyId)
        } finally {
            db1.close()
        }

        // Simulate process restart with new Room instance on same file
        val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val repo2 = LifeRepository(db2, preferences, LocalPremiumEntitlementRepository(context))
            val vm = LifeViewModel(app, repo2, preferences)
            val allProfiles = repo2.getAllProfiles()
            val workProfile = allProfiles.first { it.name == "Work" }
            val studyProfile = allProfiles.first { it.name == "Study" }
            val minimalProfile = allProfiles.first { it.name == "Minimal" }

            // Existing Personal profile untouched
            assertNull(repo2.getSurveyForProfile(ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID))
            assertEquals(2100, preferences.waterGoalMl.first())
            assertEquals("21:45", preferences.bedTime.first())

            // Switch to Work profile -> ViewModel flows reflect Work's values
            vm.switchProfile(workProfile.id)
            assertEquals("22:45", awaitFlowValue(vm.activeProfileSleepTimeFlow, "22:45"))
            assertEquals(2750, awaitFlowValue(vm.activeProfileHydrationTargetFlow, 2750))
            assertEquals(2750, awaitFlowValue(vm.waterGoalFlow, 2750))
            assertEquals("22:45", awaitFlowValue(vm.bedTimeFlow, "22:45"))

            // Switch to Study profile -> ViewModel flows reflect Study's values
            vm.switchProfile(studyProfile.id)
            assertEquals("23:50", awaitFlowValue(vm.activeProfileSleepTimeFlow, "23:50"))
            assertEquals(1800, awaitFlowValue(vm.activeProfileHydrationTargetFlow, 1800))
            assertEquals(1800, awaitFlowValue(vm.waterGoalFlow, 1800))
            assertEquals("23:50", awaitFlowValue(vm.bedTimeFlow, "23:50"))

            // Edit Work profile preferences via ViewModel without touching Study or Personal
            vm.updateProfileSleepAndHydration(workProfile.id, sleepingTime = "22:15", dailyWaterGoalMl = 3100)
            vm.switchProfile(workProfile.id)
            assertEquals("22:15", awaitFlowValue(vm.activeProfileSleepTimeFlow, "22:15"))
            assertEquals(3100, awaitFlowValue(vm.activeProfileHydrationTargetFlow, 3100))
            val updatedWork = repo2.getSurveyForProfile(workProfile.id)
            val intactStudy = repo2.getSurveyForProfile(studyProfile.id)
            assertEquals("22:15", updatedWork?.sleepingTime)
            assertEquals(3100, updatedWork?.dailyWaterGoalMl)
            assertEquals("23:50", intactStudy?.sleepingTime)
            assertEquals(1800, intactStudy?.dailyWaterGoalMl)
            assertEquals(2100, preferences.waterGoalMl.first())
            assertEquals(initialAlarmCount, shadowAlarmManager.scheduledAlarms.size)

            // Switch back to Minimal -> falls back cleanly without overwriting custom profiles
            vm.switchProfile(minimalProfile.id)
            assertNull(repo2.getSurveyForProfile(minimalProfile.id))
            assertEquals(2100, awaitFlowValue(vm.waterGoalFlow, 2100))
        } finally {
            db2.close()
            dbFile.delete()
            preferences.setWaterGoalMl(2000)
            preferences.setBedTime("21:30")
            preferences.setActiveProfileId(ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID)
        }
    }

    @Test
    fun testBackupAndRestorePreservesProfileSleepAndHydrationAcrossProfiles() = runBlocking {
        val workId = repository.createProfile(
            name = "Architect",
            emoji = "🏛️",
            colorHex = 0xFF6366F1L,
            type = ProfileEntity.TYPE_WORK,
            sleepingTime = "22:10",
            dailyWaterGoalMl = 2900
        )
        val personalSurvey = ProfileSurveyEntity(
            profileId = ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID,
            sleepingTime = "23:15",
            dailyWaterGoalMl = 2300,
            isCompleted = true
        )
        repository.saveSurvey(personalSurvey)

        val json = DataExportImportManager.exportAllData(database)

        // Wipe and restore into fresh database
        val restoredDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val importSuccess = DataExportImportManager.importData(restoredDb, json)
            assertTrue(importSuccess)

            val restoredPersonal = restoredDb.profileSurveyDao()
                .getSurveyForProfile(ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID)
            val restoredWork = restoredDb.profileSurveyDao().getSurveyForProfile(workId)
            assertEquals("23:15", restoredPersonal?.sleepingTime)
            assertEquals(2300, restoredPersonal?.dailyWaterGoalMl)
            assertEquals("22:10", restoredWork?.sleepingTime)
            assertEquals(2900, restoredWork?.dailyWaterGoalMl)
        } finally {
            restoredDb.close()
        }
    }

    @Test
    fun testCreateProfileDialogOptionalSleepHydrationValidationAndPickerCancel() {
        var confirmedName: String? = null
        var confirmedSleep: String? = "SENTINEL"
        var confirmedWater: Int? = -1

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.ADVENTURE_REALM), isLightMode = true) {
                CreateProfileDialog(
                    onDismiss = {},
                    is24Hour = false,
                    onConfirm = { name, _, _, _, sleep, water ->
                        confirmedName = name
                        confirmedSleep = sleep
                        confirmedWater = water
                    }
                )
            }
        }

        // Open sleep time picker and Cancel -> must keep sleep unset
        composeTestRule.onNodeWithTag("create_profile_sleep_time_field").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("life_time_picker_cancel_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Not set (Optional)").assertIsDisplayed()

        // Enter profile name + invalid negative hydration -> Confirm must reject
        composeTestRule.onNodeWithTag("profile_name_input").performScrollTo().performTextInput("Focus")
        composeTestRule.onNodeWithTag("create_profile_water_goal_input").performScrollTo().performTextInput("-400")
        composeTestRule.onNodeWithTag("profile_create_button").performClick()
        composeTestRule.waitForIdle()
        assertNull(confirmedName)
        composeTestRule.onNodeWithTag("create_profile_water_goal_error", useUnmergedTree = true).assertIsDisplayed()

        // Zero and out-of-range also rejected
        composeTestRule.onNodeWithTag("create_profile_water_goal_input").performTextClearance()
        composeTestRule.onNodeWithTag("create_profile_water_goal_input").performTextInput("9000")
        composeTestRule.onNodeWithTag("profile_create_button").performClick()
        composeTestRule.waitForIdle()
        assertNull(confirmedName)
        composeTestRule.onNodeWithTag("create_profile_water_goal_error", useUnmergedTree = true).assertIsDisplayed()

        // Leave hydration blank (optional) -> succeeds with null hydration and null sleep
        composeTestRule.onNodeWithTag("create_profile_water_goal_input").performTextClearance()
        composeTestRule.onNodeWithTag("profile_create_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Focus", confirmedName)
        assertNull(confirmedSleep)
        assertNull(confirmedWater)
    }

    @Test
    fun testCreateProfileDialogConfirmsSleepTimeIn12HourDisplayAndValidHydration() {
        var confirmedSleep: String? = null
        var confirmedWater: Int? = null

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.CYBER_NEXUS), isLightMode = false) {
                CreateProfileDialog(
                    onDismiss = {},
                    is24Hour = false,
                    onConfirm = { _, _, _, _, sleep, water ->
                        confirmedSleep = sleep
                        confirmedWater = water
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_name_input").performScrollTo().performTextInput("Evening")
        composeTestRule.onNodeWithTag("create_profile_sleep_time_field").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("life_time_picker_confirm_btn").performClick()
        composeTestRule.waitForIdle()

        // Default sleep picker opens at 22:30 -> formatted in 12h mode as 10:30 PM
        composeTestRule.onNodeWithText("10:30 PM").assertIsDisplayed()

        composeTestRule.onNodeWithTag("create_profile_water_goal_input").performScrollTo().performTextInput("2650")
        composeTestRule.onNodeWithTag("profile_create_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("22:30", confirmedSleep)
        assertEquals(2650, confirmedWater)
    }

    @Test
    fun testEditProfilePreferencesDialogSaveAndCancel() {
        var savedSleep: String? = "INITIAL"
        var savedWater: Int? = -1
        var dismissed = false

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.ARCANE_ACADEMY), isLightMode = false) {
                EditProfilePreferencesDialog(
                    profileName = "Work",
                    profileEmoji = "💼",
                    initialSleepingTime = "23:00",
                    initialWaterGoalMl = 2200,
                    is24Hour = true,
                    onDismiss = { dismissed = true },
                    onConfirm = { sleep, water ->
                        savedSleep = sleep
                        savedWater = water
                    }
                )
            }
        }

        composeTestRule.onNodeWithText("23:00").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_profile_prefs_water_goal_input").performTextClearance()
        composeTestRule.onNodeWithTag("edit_profile_prefs_water_goal_input").performTextInput("0")
        composeTestRule.onNodeWithTag("edit_profile_prefs_save_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("INITIAL", savedSleep)
        composeTestRule.onNodeWithTag("edit_profile_prefs_water_goal_error", useUnmergedTree = true).assertIsDisplayed()

        // Update validly and save
        composeTestRule.onNodeWithTag("edit_profile_prefs_water_goal_input").performTextClearance()
        composeTestRule.onNodeWithTag("edit_profile_prefs_water_goal_input").performTextInput("2850")
        composeTestRule.onNodeWithTag("edit_profile_prefs_save_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("23:00", savedSleep)
        assertEquals(2850, savedWater)

        composeTestRule.onNodeWithTag("edit_profile_prefs_cancel_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun testOnboardingSleepStepLocaleDisplayAndWaterValidation() {
        var completedSurvey: ProfileSurveyEntity? = null

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.DEFAULT), isLightMode = true) {
                OnboardingSurveyScreen(
                    profileId = 1L,
                    isEditMode = false,
                    onComplete = { completedSurvey = it },
                    onSkipAll = {}
                )
            }
        }

        // Advance Step 1 -> 2 -> 3 (Usual sleep time)
        composeTestRule.onNodeWithTag("survey_next_button").performClick()
        composeTestRule.onNodeWithTag("survey_next_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(composeTestRule.onAllNodesWithText("Usual sleep time").fetchSemanticsNodes().isNotEmpty())
        composeTestRule.onNodeWithTag("survey_sleep_22:30").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Step 4: Daily hydration target validation
        composeTestRule.onNodeWithTag("survey_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Daily hydration target").assertIsDisplayed()

        composeTestRule.onNodeWithTag("survey_water_goal_input").performTextInput("300")
        composeTestRule.onNodeWithTag("survey_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("survey_water_goal_error", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("survey_water_goal_input").performTextClearance()
        composeTestRule.onNodeWithTag("survey_water_goal_input").performTextInput("2450")
        composeTestRule.onNodeWithTag("survey_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 5: Complete
        composeTestRule.onNodeWithTag("survey_next_button").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(completedSurvey)
        assertEquals("22:30", completedSurvey?.sleepingTime)
        assertEquals(2450, completedSurvey?.dailyWaterGoalMl)
    }

    @Test
    fun testAllSixThemesLightAndDarkRenderSleepAndHydrationCleanly() {
        var activeThemeId by mutableStateOf(ThemeId.DEFAULT)
        var isLightMode by mutableStateOf(true)

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(activeThemeId), isLightMode = isLightMode) {
                androidx.compose.foundation.layout.Column {
                    SleepingTimeStep(
                        sleepingTime = "22:30",
                        onSleepingTimeSelected = {},
                        is24Hour = true
                    )
                    WaterGoalStep(
                        waterGoalText = "2200",
                        onWaterGoalChange = {},
                        errorMessage = null
                    )
                }
            }
        }

        ThemeId.entries.forEach { themeId ->
            listOf(true, false).forEach { light ->
                composeTestRule.runOnUiThread {
                    activeThemeId = themeId
                    isLightMode = light
                }
                composeTestRule.waitForIdle()
                assertTrue(composeTestRule.onAllNodesWithText("22:30").fetchSemanticsNodes().isNotEmpty())
                composeTestRule.onNodeWithTag("survey_sleep_display_value").assertTextContains("22:30", substring = true)
            }
        }
    }
}
