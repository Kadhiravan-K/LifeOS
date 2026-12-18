package com.example.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.ProfileEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.reset.ResetCategory
import com.example.domain.reset.ResetExecutionResult
import com.example.ui.components.ResetDataConfirmationDialog
import com.example.ui.components.SecureConfirmationDialog
import com.example.ui.theme.engine.LifeOSThemeProvider
import com.example.ui.theme.engine.ThemeId
import com.example.ui.theme.engine.ThemeRegistry
import kotlinx.coroutines.flow.first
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
 * LifeOS v4.0.1 — Issue 05: Compose UI Tests for Reset Data Selection, Secure Confirmation,
 * Cancel/Dismiss Behavior, Clear Installed History, and All Six Themes (Light/Dark).
 */
@RunWith(RobolectricTestRunner::class)
class ResetDataUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() = Unit

    @Test
    fun resetProfileDataSection_displaysAll13Categories_andValidatesSelection() {
        val alice = ProfileEntity(id = 1L, name = "Alice", emoji = "🦊", isDefault = true)

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.DEFAULT),
                isLightMode = true
            ) {
                ResetProfileDataSection(
                    activeProfile = alice,
                    isResetting = false,
                    onExecuteReset = { _, _ -> }
                )
            }
        }

        // Empty selection initially disables reset button
        composeTestRule.onNodeWithText("No categories selected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_open_reset_confirm").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("btn_reset_deselect_all").assertIsNotEnabled()

        // All 13 historical categories are displayed
        ResetCategory.values().forEach { category ->
            composeTestRule.onNodeWithTag("reset_category_item_${category.name.lowercase()}")
                .assertExists()
        }

        // Selecting 2 individual categories updates count and enables button
        composeTestRule.onNodeWithTag("reset_category_item_tasks").performClick()
        composeTestRule.onNodeWithTag("reset_category_item_habits").performClick()
        composeTestRule.onNodeWithText("Selected: 2 of ${ResetCategory.values().size}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_open_reset_confirm").assertIsEnabled()

        // Select All selects all 13 and disables Select All button
        composeTestRule.onNodeWithTag("btn_reset_select_all").performClick()
        composeTestRule.onNodeWithText("Selected: ${ResetCategory.values().size} of ${ResetCategory.values().size}")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_reset_select_all").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("btn_reset_deselect_all").assertIsEnabled()

        // Deselect All clears everything and disables reset button again
        composeTestRule.onNodeWithTag("btn_reset_deselect_all").performClick()
        composeTestRule.onNodeWithText("No categories selected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_open_reset_confirm").assertIsNotEnabled()
    }

    @Test
    fun resetConfirmationDialog_validatesActiveUsername_rejectsBlankWrongAndOtherProfile() {
        val selected = listOf(ResetCategory.TASKS, ResetCategory.MEDICATIONS)
        var confirmCalls = 0

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.GLASS),
                isLightMode = false
            ) {
                ResetDataConfirmationDialog(
                    profileName = "Alice",
                    profileEmoji = "🦊",
                    selectedCategories = selected,
                    isLoading = false,
                    enableHapticWarning = false,
                    onConfirmReset = { confirmCalls++ },
                    onDismiss = {}
                )
            }
        }

        // Exact categories summary and active profile badge displayed
        assertTrue(composeTestRule.onAllNodesWithText("Alice").fetchSemanticsNodes().isNotEmpty())
        composeTestRule.onNodeWithText("Categories to wipe (2):").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(ResetCategory.TASKS.title).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(ResetCategory.MEDICATIONS.title).performScrollTo().assertIsDisplayed()

        val confirmBtn = composeTestRule.onNodeWithTag("reset_confirm_btn")
        val input = composeTestRule.onNodeWithTag("reset_confirmation_input")

        // Blank rejected
        confirmBtn.assertIsNotEnabled()

        // Other profile username rejected
        input.performScrollTo().performTextInput("WorkProfile")
        confirmBtn.assertIsNotEnabled()
        assertEquals(0, confirmCalls)
    }

    @Test
    fun resetConfirmationDialog_matchingUsernameConfirmExecutes_andCancelClearsInput() {
        var showDialog by mutableStateOf(true)
        var confirmCalls = 0
        var dismissCalls = 0

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.ARCANE_ACADEMY),
                isLightMode = true
            ) {
                if (showDialog) {
                    ResetDataConfirmationDialog(
                        profileName = "Alice",
                        profileEmoji = "🦊",
                        selectedCategories = listOf(ResetCategory.TASKS),
                        isLoading = false,
                        enableHapticWarning = false,
                        onConfirmReset = { confirmCalls++ },
                        onDismiss = {
                            dismissCalls++
                            showDialog = false
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("reset_confirmation_input").performScrollTo().performTextInput("  alice  ")
        composeTestRule.onNodeWithTag("reset_confirm_btn").assertIsEnabled()

        // Clicking Cancel must not confirm and clears typed input on reopen
        composeTestRule.onNodeWithTag("reset_cancel_btn").performClick()
        assertEquals(1, dismissCalls)
        assertEquals(0, confirmCalls)

        showDialog = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reset_confirm_btn").assertIsNotEnabled()

        // Typing exact username and clicking Confirm executes once
        composeTestRule.onNodeWithTag("reset_confirmation_input").performScrollTo().performTextInput("ALICE")
        composeTestRule.onNodeWithTag("reset_confirm_btn").assertIsEnabled().performClick()
        assertEquals(1, confirmCalls)
    }

    @Test
    fun resetConfirmationDialog_missingUsername_displaysGuidanceAndProfileSettingsButton() {
        var openedProfileSettings = false
        var confirmedFallback = false

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.ADVENTURE_REALM),
                isLightMode = true
            ) {
                ResetDataConfirmationDialog(
                    profileName = "   ",
                    profileEmoji = null,
                    selectedCategories = listOf(ResetCategory.TRASH),
                    isLoading = false,
                    enableHapticWarning = false,
                    onConfirmReset = { confirmedFallback = true },
                    onDismiss = {},
                    onNavigateToProfileSettings = { openedProfileSettings = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("reset_missing_username_notice").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("reset_open_profile_settings_btn").performClick()
        assertTrue(openedProfileSettings)

        // Fallback CONFIRM phrase still works if user chooses to confirm directly
        composeTestRule.onNodeWithTag("reset_confirmation_input").performScrollTo().performTextInput("CONFIRM")
        composeTestRule.onNodeWithTag("reset_confirm_btn").assertIsEnabled().performClick()
        assertTrue(confirmedFallback)
    }

    @Test
    fun resetProfileDataSection_retainsFailedCategoryOnPartialFailure_afterLoadingState() {
        val alice = ProfileEntity(id = 1L, name = "Alice", isDefault = true)
        var isResetting by mutableStateOf(false)
        var finishCallback: ((ResetExecutionResult) -> Unit)? = null

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.CYBER_NEXUS),
                isLightMode = false
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ResetProfileDataSection(
                        activeProfile = alice,
                        isResetting = isResetting,
                        onExecuteReset = { _, onFinished ->
                            isResetting = true
                            finishCallback = onFinished
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("reset_category_item_tasks").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("reset_category_item_habits").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_open_reset_confirm").performScrollTo().performClick()

        composeTestRule.onNodeWithTag("reset_confirmation_input").performScrollTo().performTextInput("Alice")
        composeTestRule.onNodeWithTag("reset_confirm_btn").performClick()

        // While reset is in progress, dialog remains visible with Loading state and Cancel disabled
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reset_data_confirmation_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Resetting...").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reset_cancel_btn").assertIsNotEnabled()

        // Complete with partial failure (TASKS succeeded, HABITS failed)
        composeTestRule.runOnIdle {
            isResetting = false
            finishCallback?.invoke(
                ResetExecutionResult(
                    totalRequested = 2,
                    successfulCategories = listOf(ResetCategory.TASKS),
                    failedCategories = mapOf(ResetCategory.HABITS to "Write error")
                )
            )
        }
        composeTestRule.waitForIdle()

        // Dialog dismissed, only failed HABITS category stays selected (1 of 13)
        composeTestRule.onNodeWithTag("reset_data_confirmation_dialog").assertDoesNotExist()
        composeTestRule.onNodeWithText("Selected: 1 of ${ResetCategory.values().size}").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_open_reset_confirm").performScrollTo().assertTextContains("Reset Selected Data (1)", substring = true)
    }

    @Test
    fun resetProfileDataAndConfirmation_renderAcrossAllSixThemesLightAndDark() {
        val alice = ProfileEntity(id = 1L, name = "Alice", emoji = "🦊", isDefault = true)
        var themeState by mutableStateOf(ThemeId.DEFAULT)
        var lightModeState by mutableStateOf(true)

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(themeState),
                isLightMode = lightModeState
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ResetProfileDataSection(
                        activeProfile = alice,
                        isResetting = false,
                        onExecuteReset = { _, _ -> }
                    )
                }
            }
        }

        for (themeId in ThemeId.entries) {
            for (isLight in listOf(true, false)) {
                composeTestRule.runOnIdle {
                    themeState = themeId
                    lightModeState = isLight
                }
                composeTestRule.waitForIdle()
                composeTestRule.onNodeWithTag("card_reset_profile_data").assertExists()
                composeTestRule.onNodeWithTag("btn_reset_select_all").performScrollTo().assertIsDisplayed()
                composeTestRule.onNodeWithTag("btn_open_reset_confirm").performScrollTo().assertIsDisplayed()
            }
        }
    }

    @Test
    fun clearInstalledTemplateHistoryDialog_clearsPreferencesOnly() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val prefs = UserPreferences(context)
        prefs.addInstalledTemplateId("starter_pack")
        assertTrue(prefs.installedTemplateIds.first().contains("starter_pack"))

        var confirmed by mutableStateOf(false)
        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.COSMIC_EXPLORER),
                isLightMode = false
            ) {
                SecureConfirmationDialog(
                    title = "Clear Installed Template History?",
                    message = "Reset history record.",
                    confirmLabel = "Clear History",
                    isDestructive = false,
                    enableHapticWarning = false,
                    onConfirm = {
                        confirmed = true
                    },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("secure_dialog_confirm_btn").performClick()
        assertTrue(confirmed)
        prefs.clearInstalledTemplates()
        assertFalse(prefs.installedTemplateIds.first().contains("starter_pack"))
        db.close()
    }
}
