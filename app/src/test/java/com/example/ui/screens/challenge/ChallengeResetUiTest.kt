package com.example.ui.screens.challenge

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.ProfileEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.model.ChallengeDailyLog
import com.example.domain.model.ChallengeState
import com.example.domain.model.DefaultChallengeRules
import com.example.ui.components.ResetChallengeConfirmationDialog
import com.example.ui.theme.engine.LifeOSThemeProvider
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import com.example.ui.theme.engine.ThemeId
import com.example.ui.theme.engine.ThemeRegistry
import com.example.ui.viewmodel.LifeViewModel
import com.example.ui.viewmodel.LifeViewModelFactory
import com.example.utils.DateUtils
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * LifeOS v4.0.1 — Issue 07: Compose UI Tests for 75-Day Challenge Reset Button & Confirmation.
 */
@RunWith(RobolectricTestRunner::class)
class ChallengeResetUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var preferences: UserPreferences
    private lateinit var repository: LifeRepository
    private lateinit var viewModelStore: androidx.lifecycle.ViewModelStore
    private lateinit var viewModel: LifeViewModel

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = UserPreferences(context)
        val entitlementRepo = LocalPremiumEntitlementRepository(context)
        repository = LifeRepository(database, preferences, entitlementRepo)
        runBlocking {
            database.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Alex", emoji = "🔥", isDefault = true))
            preferences.setActiveProfileId(1L)
        }
        viewModelStore = androidx.lifecycle.ViewModelStore()
        viewModel = androidx.lifecycle.ViewModelProvider(
            viewModelStore,
            LifeViewModelFactory(
                application = ApplicationProvider.getApplicationContext(),
                repository = repository,
                preferences = preferences
            )
        )[LifeViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
    }

    private fun sampleChallenge(): ChallengeState {
        val today = DateUtils.todayString()
        val yesterday = DateUtils.addDays(today, -1)
        val ruleIds = DefaultChallengeRules.list.map { it.id }.toSet()
        return ChallengeState(
            id = 1L,
            startDateIso = yesterday,
            targetDays = 75,
            rules = DefaultChallengeRules.list,
            logs = mapOf(
                yesterday to ChallengeDailyLog(yesterday, ruleIds),
                today to ChallengeDailyLog(today, setOf(ruleIds.first()))
            ),
            currentDayNumber = 2,
            completedDaysCount = 1,
            missedDaysCount = 0,
            progressPercentage = 1f / 75f,
            currentStreak = 1
        )
    }

    @Test
    fun resetButton_isVisibleWithAccessibleTargetAndClearLabel_andOpensConfirmation() {
        val challenge = sampleChallenge()
        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.DEFAULT),
                isLightMode = true
            ) {
                ChallengeScreen(
                    viewModel = viewModel,
                    challenge = challenge
                )
            }
        }

        val resetBtn = composeTestRule.onNodeWithTag("restart_challenge_button")
        resetBtn.performScrollTo()
        resetBtn.assertIsDisplayed()
        resetBtn.assertHeightIsAtLeast(48.dp)
        resetBtn.assertTextContains("Reset Challenge")
        composeTestRule.onNode(
            hasContentDescription("Reset Challenge", substring = true)
        ).assertExists()

        // Tap Reset Challenge -> confirmation dialog appears
        resetBtn.performClick()
        composeTestRule.onNodeWithTag("secure_confirmation_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("challenge_reset_consequences_card").assertIsDisplayed()
    }

    @Test
    fun resetConfirmationDialog_cancelLeavesProgressUnchanged_confirmRequiresUsername() {
        val challenge = sampleChallenge()
        var dismissed = false
        var confirmedDate: String? = null

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.CYBER_NEXUS),
                isLightMode = false
            ) {
                ResetChallengeConfirmationDialog(
                    challengeState = challenge,
                    activeProfileName = "Alex",
                    isLoading = false,
                    onDismiss = { dismissed = true },
                    onConfirmReset = { confirmedDate = it }
                )
            }
        }

        // Discloses cleared data, completed days, streak, dates, and kept data
        composeTestRule.onNodeWithTag("challenge_reset_consequences_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Cleared data:", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Completed days lost:", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Streak & progress:", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Start & end dates:", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Kept intact:", substring = true).performScrollTo().assertIsDisplayed()

        // Confirm disabled until username typed
        composeTestRule.onNodeWithTag("secure_dialog_confirm_btn").assertIsNotEnabled()

        // Wrong username keeps confirm disabled
        composeTestRule.onNodeWithTag("secure_confirmation_input").performScrollTo().performTextInput("WrongName")
        composeTestRule.onNodeWithTag("secure_dialog_confirm_btn").assertIsNotEnabled()

        // Cancel leaves progress unchanged
        composeTestRule.onNodeWithTag("secure_dialog_cancel_btn").performClick()
        assertTrue(dismissed)
        assertEquals(null, confirmedDate)
    }

    @Test
    fun resetConfirmationDialog_confirmWithValidUsernameInvokesResetCallback() {
        val challenge = sampleChallenge()
        var confirmedDate: String? = null

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.GLASS),
                isLightMode = false
            ) {
                ResetChallengeConfirmationDialog(
                    challengeState = challenge,
                    activeProfileName = "Alex",
                    isLoading = false,
                    onDismiss = {},
                    onConfirmReset = { confirmedDate = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("secure_confirmation_input").performScrollTo().performTextInput("alex")
        composeTestRule.onNodeWithTag("secure_dialog_confirm_btn").assertIsEnabled()
        composeTestRule.onNodeWithTag("secure_dialog_confirm_btn").performClick()

        assertEquals(DateUtils.todayString(), confirmedDate)
    }

    @Test
    fun resetButton_rendersAcrossAllSixThemesLightAndDark() {
        val challenge = sampleChallenge()
        val themeState = androidx.compose.runtime.mutableStateOf(ThemeId.DEFAULT)
        val lightModeState = androidx.compose.runtime.mutableStateOf(true)

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(themeState.value),
                isLightMode = lightModeState.value
            ) {
                ChallengeScreen(
                    viewModel = viewModel,
                    challenge = challenge
                )
            }
        }

        for (themeId in ThemeId.entries) {
            for (isLight in listOf(true, false)) {
                composeTestRule.runOnIdle {
                    themeState.value = themeId
                    lightModeState.value = isLight
                }
                composeTestRule.waitForIdle()
                val resetBtn = composeTestRule.onNodeWithTag("restart_challenge_button")
                resetBtn.performScrollTo()
                resetBtn.assertIsDisplayed()
                resetBtn.assertIsEnabled()
            }
        }
    }
}
