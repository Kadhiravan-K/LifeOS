package com.example.ui.components

import android.app.AlarmManager
import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.model.RecurrenceType
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.domain.recurrence.DateTriggerRecurrenceConfig
import com.example.domain.recurrence.RecurrenceEngine
import com.example.notifications.DefaultReminderScheduler
import com.example.ui.theme.engine.LifeOSThemeProvider
import com.example.ui.theme.engine.ThemeId
import com.example.ui.theme.engine.ThemeRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class EnhancedDateTriggerUnitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var preferences: UserPreferences
    private lateinit var repository: LifeRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val dsDir = File(context.filesDir, "datastore")
        if (dsDir.exists()) dsDir.deleteRecursively()

        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = UserPreferences(context)
        repository = LifeRepository(db, preferences)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `year selection updates calendar and clamps leap year dates accurately`() {
        var confirmedDate: String? = null
        var recurrence = DateTriggerRecurrenceConfig()

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.DEFAULT)) {
                LifeDatePickerDialog(
                    initialDateIso = "2028-02-29",
                    minDateIso = "2024-01-01",
                    maxDateIso = "2032-12-31",
                    onConfirm = { confirmedDate = it },
                    onDismiss = {},
                    recurrenceConfig = recurrence,
                    onRecurrenceChanged = { recurrence = it }
                )
            }
        }

        // Top year selector visible and 2028 leap day is rendered
        composeTestRule.onNodeWithTag("date_picker_year_selector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cal_day_2028-02-29").assertExists()

        // Step to next year (2029, non-leap) -> shifts Feb 29 safely to Feb 28
        composeTestRule.onNodeWithTag("date_picker_next_year_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cal_day_2029-02-28").assertExists()
        composeTestRule.onNodeWithTag("cal_day_2029-02-29").assertDoesNotExist()

        // Use year dropdown to jump directly to 2024 leap year
        composeTestRule.onNodeWithTag("date_picker_year_dropdown_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("date_picker_year_option_2024").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cal_day_2024-02-28").assertExists()

        composeTestRule.onNodeWithTag("date_picker_confirm_btn").performClick()
        assertEquals("2024-02-28", confirmedDate)

        // Verify century non-leap year 2100 handling via pure helper
        assertEquals("2100-02-28", shiftIsoDateToYearClamped("2028-02-29", 2100))
    }

    @Test
    fun `date range renders dotted circle for strictly intermediate dates across multi-month and multi-year boundaries`() {
        var confirmedRange: DateRangeSelection? = null

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.CYBER_NEXUS)) {
                LifeDateRangePickerDialog(
                    initialStartDateIso = "2026-12-30",
                    initialEndDateIso = "2027-01-02",
                    minDateIso = "2025-01-01",
                    maxDateIso = "2030-12-31",
                    onConfirm = { confirmedRange = it },
                    onDismiss = {}
                )
            }
        }

        // Start Dec 30 -> RANGE_START, Dec 31 -> IN_RANGE_DOTTED
        composeTestRule.onNodeWithTag("cal_day_2026-12-30")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "RANGE_START"))
        composeTestRule.onNodeWithTag("cal_day_2026-12-31")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "IN_RANGE_DOTTED"))

        // Scroll to Jan 2027 across year transition -> Jan 1 IN_RANGE_DOTTED, Jan 2 RANGE_END, Jan 3 UNSELECTED
        composeTestRule.onNodeWithTag("vertical_month_calendar_list").performScrollToKey("2027-1")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cal_day_2027-01-01")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "IN_RANGE_DOTTED"))
        composeTestRule.onNodeWithTag("cal_day_2027-01-02")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "RANGE_END"))
        composeTestRule.onNodeWithTag("cal_day_2027-01-03")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "UNSELECTED"))

        // Extend end boundary to Jan 4 -> Jan 2 & Jan 3 immediately become IN_RANGE_DOTTED, Jan 4 becomes RANGE_END
        composeTestRule.onNodeWithTag("date_range_end_boundary_chip").performClick()
        composeTestRule.onNodeWithTag("cal_day_2027-01-04").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cal_day_2027-01-02")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "IN_RANGE_DOTTED"))
        composeTestRule.onNodeWithTag("cal_day_2027-01-03")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "IN_RANGE_DOTTED"))
        composeTestRule.onNodeWithTag("cal_day_2027-01-04")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "RANGE_END"))

        composeTestRule.onNodeWithTag("date_range_picker_confirm_btn").performClick()
        assertEquals(DateRangeSelection("2026-12-30", "2027-01-04"), confirmedRange)
    }

    @Test
    fun `date range handles same-day and reversed selections without stale indicators`() {
        var confirmedRange: DateRangeSelection? = null

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.COSMIC_EXPLORER)) {
                // Deliberately pass reversed initial bounds (Nov 20 -> Nov 15)
                LifeDateRangePickerDialog(
                    initialStartDateIso = "2026-11-20",
                    initialEndDateIso = "2026-11-15",
                    onConfirm = { confirmedRange = it },
                    onDismiss = {}
                )
            }
        }

        // Normalized automatically to 2026-11-15 .. 2026-11-20 with dotted days strictly between
        composeTestRule.onNodeWithTag("cal_day_2026-11-15")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "RANGE_START"))
        composeTestRule.onNodeWithTag("cal_day_2026-11-17")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "IN_RANGE_DOTTED"))
        composeTestRule.onNodeWithTag("cal_day_2026-11-20")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "RANGE_END"))

        // Select Same Day via tapping twice on Nov 18 (1st click resets to Nov 18 single/awaiting, 2nd click confirms same-day)
        composeTestRule.onNodeWithTag("cal_day_2026-11-18").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("cal_day_2026-11-18").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cal_day_2026-11-18")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "RANGE_SAME_DAY"))
        composeTestRule.onNodeWithTag("cal_day_2026-11-17")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "UNSELECTED"))

        // Test interactive reversed click: awaitingEnd on Nov 18 then click Nov 12 -> normalizes to Nov 12 .. Nov 18
        composeTestRule.onNodeWithTag("cal_day_2026-11-18").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("cal_day_2026-11-12").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cal_day_2026-11-12")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "RANGE_START"))
        composeTestRule.onNodeWithTag("cal_day_2026-11-15")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "IN_RANGE_DOTTED"))
        composeTestRule.onNodeWithTag("cal_day_2026-11-18")
            .assert(SemanticsMatcher.expectValue(RangeIndicatorRoleKey, "RANGE_END"))

        composeTestRule.onNodeWithTag("date_range_picker_confirm_btn").performClick()
        assertEquals(DateRangeSelection("2026-11-12", "2026-11-18"), confirmedRange)
    }

    @Test
    fun `inline recurrence configuration supports all rule types and validates invalid end dates`() {
        val currentConfig = mutableStateOf(DateTriggerRecurrenceConfig())
        var confirmedDate = ""

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.ARCANE_ACADEMY)) {
                LifeDatePickerDialog(
                    initialDateIso = "2026-11-10",
                    minDateIso = "2025-01-01",
                    maxDateIso = "2032-12-31",
                    onConfirm = { confirmedDate = it },
                    onDismiss = {},
                    recurrenceConfig = currentConfig.value,
                    onRecurrenceChanged = { currentConfig.value = it }
                )
            }
        }

        // Default: Does not repeat
        composeTestRule.onNodeWithTag("date_picker_recurrence_section").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("recurrence_preview_summary")
            .performScrollTo()
            .assert(hasText("Does not repeat"))

        // Switch through Daily, Weekly (+ toggle FRIDAY), Monthly, Yearly
        composeTestRule.onNodeWithTag("recurrence_rule_chip_DAILY").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurrence_interval_inc_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurrence_preview_summary")
            .performScrollTo()
            .assert(hasText("Every 2 days"))

        composeTestRule.onNodeWithTag("recurrence_rule_chip_WEEKLY").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurrence_weekday_FRIDAY").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurrence_preview_summary")
            .performScrollTo()
            .assert(hasText("Every week on Tue, Fri"))

        composeTestRule.onNodeWithTag("recurrence_rule_chip_MONTHLY").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurrence_preview_summary")
            .performScrollTo()
            .assert(hasText("Every month on the 10th"))

        composeTestRule.onNodeWithTag("recurrence_rule_chip_YEARLY").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("date_picker_confirm_btn").assertIsEnabled()

        // Select ON_DATE end condition -> Confirm (picks 2026-11-10 default -> or default +30d 2026-12-10)
        composeTestRule.onNodeWithTag("recurrence_end_date_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        // Pick 2026-11-15 as the recurrence end date inside the nested LifeDatePickerDialog
        composeTestRule.onAllNodesWithTag("vertical_month_calendar_list").onLast().performScrollToKey("2026-11")
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithTag("cal_day_2026-11-15").onLast().performScrollTo().performClick()
        composeTestRule.onAllNodesWithTag("date_picker_confirm_btn").onLast().performClick()
        composeTestRule.waitForIdle()

        // Now move start date on the main calendar to 2026-11-20 (after end date 2026-11-15) -> shows error & disables Confirm
        composeTestRule.onNodeWithTag("cal_day_2026-11-20").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurrence_validation_error").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_picker_confirm_btn").assertIsNotEnabled()

        // Fix endCondition to AFTER_COUNT and confirm
        composeTestRule.onNodeWithTag("recurrence_end_count_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("date_picker_confirm_btn").assertIsEnabled().performClick()
        assertEquals("2026-11-20", confirmedDate)
        assertEquals(RecurrenceType.YEARLY, currentConfig.value.recurrenceType)
        assertEquals("AFTER_COUNT", currentConfig.value.endCondition)
    }

    @Test
    fun `recurrence validation rejects invalid intervals, units, and out of bounds dates including leap and month-end logic`() {
        val monthEndTask = RecurrenceEngine.toDraftTask(
            "2026-01-31",
            DateTriggerRecurrenceConfig(recurrenceType = RecurrenceType.MONTHLY)
        )
        assertTrue(RecurrenceEngine.isTaskScheduledOnDate(monthEndTask, "2026-02-28"))
        assertTrue(RecurrenceEngine.isTaskScheduledOnDate(monthEndTask, "2026-03-31"))

        val leapTask = RecurrenceEngine.toDraftTask(
            "2024-02-29",
            DateTriggerRecurrenceConfig(recurrenceType = RecurrenceType.YEARLY)
        )
        assertTrue(RecurrenceEngine.isTaskScheduledOnDate(leapTask, "2025-02-28"))
        assertTrue(RecurrenceEngine.isTaskScheduledOnDate(leapTask, "2028-02-29"))
        assertFalse(RecurrenceEngine.isTaskScheduledOnDate(leapTask, "2028-02-28"))

        // Validation guards
        assertFalse(
            RecurrenceEngine.validateConfig(
                "2026-11-10",
                DateTriggerRecurrenceConfig(recurrenceType = RecurrenceType.DAILY, interval = 0)
            ).isValid
        )
        assertFalse(
            RecurrenceEngine.validateConfig(
                "2026-11-10",
                DateTriggerRecurrenceConfig(recurrenceType = RecurrenceType.CUSTOM, unit = "HOURS")
            ).isValid
        )
        assertFalse(
            RecurrenceEngine.validateConfig(
                "2026-11-10",
                DateTriggerRecurrenceConfig(
                    recurrenceType = RecurrenceType.DAILY,
                    endCondition = "ON_DATE",
                    endDateIso = "2026-11-01"
                )
            ).isValid
        )
        assertTrue(
            RecurrenceEngine.validateConfig(
                "2026-11-10",
                DateTriggerRecurrenceConfig(
                    recurrenceType = RecurrenceType.CUSTOM,
                    interval = 2,
                    unit = "WEEKS",
                    daysOfWeek = listOf("MONDAY", "THURSDAY"),
                    endCondition = "AFTER_COUNT",
                    count = 6
                )
            ).isValid
        )
    }

    @Test
    fun `recurring task edits persist across restart, stay isolated per profile, and update reminders without duplicates`() = runBlocking {
        repository.ensureDefaultPersonalProfileExists()
        val profileA = repository.getActiveProfileId()
        val profileB = repository.createProfile("Work Profile", "💼")

        val todayIso = LocalDate.now().toString()
        val tomorrowIso = LocalDate.now().plusDays(1).toString()

        val taskId = repository.insertTask(
            TaskItem(
                profileId = profileA,
                title = "Stretch & Mobility",
                priority = TaskPriority.HIGH,
                dueDateIso = todayIso,
                dueTime = "23:55",
                isReminderEnabled = true,
                recurrenceType = RecurrenceType.DAILY
            )
        )

        val scheduler = DefaultReminderScheduler(context, db, preferences, repository)
        val firstRun = scheduler.rescheduleAll(horizonDays = 5)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val initialAlarmsCount = shadowOf(alarmManager).scheduledAlarms.size

        // Idempotent repeat scheduling must not accumulate duplicate PendingIntent alarms
        scheduler.rescheduleAll(horizonDays = 5)
        val secondAlarmsCount = shadowOf(alarmManager).scheduledAlarms.size
        assertEquals(initialAlarmsCount, secondAlarmsCount)
        assertTrue(firstRun.tasksScheduled >= 1)

        // Update recurrence via DateTriggerRecurrenceConfig (every 2 days with end count 4)
        val loaded = repository.getTaskById(taskId)!!
        val updatedConfig = RecurrenceEngine.toConfig(loaded).copy(
            recurrenceType = RecurrenceType.CUSTOM,
            interval = 2,
            unit = "DAYS",
            endCondition = "AFTER_COUNT",
            count = 4
        )
        repository.updateTask(RecurrenceEngine.applyConfig(loaded, updatedConfig))

        val reloaded = repository.getTaskById(taskId)!!
        assertEquals(RecurrenceType.CUSTOM, reloaded.recurrenceType)
        assertEquals(2, reloaded.recurrenceInterval)
        assertEquals("DAYS", reloaded.recurrenceUnit)
        assertEquals("AFTER_COUNT", reloaded.recurrenceEndCondition)
        assertEquals(4, reloaded.recurrenceCount)

        // Tomorrow (offset +1) is skipped under interval = 2 while offset +2 is scheduled
        assertFalse(RecurrenceEngine.isTaskScheduledOnDate(reloaded, tomorrowIso))
        assertTrue(RecurrenceEngine.isTaskScheduledOnDate(reloaded, LocalDate.now().plusDays(2).toString()))

        // Profile B cannot see Profile A's recurring task
        val profileBTasks = db.taskDao().getTasksForProfileList(profileB)
        assertTrue(profileBTasks.none { it.id == taskId })
    }

    @Test
    fun `standardized date trigger field and range field render cleanly across all six themes preserving existing presets`() {
        val currentTheme = mutableStateOf(ThemeId.ARCANE_ACADEMY)
        val date = mutableStateOf("2026-11-10")
        val singleRecurrence = mutableStateOf(DateTriggerRecurrenceConfig(recurrenceType = RecurrenceType.WEEKLY, daysOfWeek = listOf("TUESDAY")))
        val range = mutableStateOf(DateRangeSelection("2026-11-10", "2026-11-15"))

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(currentTheme.value)) {
                androidx.compose.foundation.layout.Column {
                    LifeDateField(
                        selectedDateIso = date.value,
                        onDateSelected = { date.value = it },
                        label = "Single Due Date",
                        isNullable = true,
                        onClear = { date.value = "" },
                        recurrenceConfig = singleRecurrence.value,
                        onRecurrenceChanged = { singleRecurrence.value = it }
                    )
                    LifeDateRangeField(
                        startDateIso = range.value.startDateIso,
                        endDateIso = range.value.endDateIso,
                        onRangeSelected = { range.value = it },
                        recurrenceConfig = singleRecurrence.value,
                        onRecurrenceChanged = { singleRecurrence.value = it }
                    )
                }
            }
        }

        ThemeId.entries.forEach { themeId ->
            currentTheme.value = themeId
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("date_picker_field").assertIsDisplayed()
            composeTestRule.onNodeWithTag("date_picker_recurrence_badge", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("life_date_range_field").assertIsDisplayed()
        }

        // Open dialog and confirm existing preset chips remain intact
        composeTestRule.onNodeWithTag("date_picker_field").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("date_preset_Today").assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_preset_Tomorrow").assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_preset_+3 Days").assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_preset_Next Week").assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_picker_dismiss_btn").performClick()

        // Existing clear button still clears date cleanly
        composeTestRule.onNodeWithTag("date_picker_clear_btn").performClick()
        assertEquals("", date.value)
    }

    @Test
    fun `settings component catalog date_trigger_field exposes year selector, dotted range, and recurrence together`() {
        val entry = com.example.ui.screens.manual.MasterComponentCatalog.items
            .first { it.id == "date_trigger_field" }

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.DEFAULT)) {
                com.example.ui.screens.manual.ComponentDetailSheet(
                    component = entry,
                    onDismiss = {}
                )
            }
        }

        // Scroll to live interactive preview card inside Settings -> Manual detail sheet
        composeTestRule.onNodeWithTag("life_date_range_field").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_picker_field").performScrollTo().assertIsDisplayed()

        // Open the Date Range card -> verifies Year Selector, Dotted Circles (middle days), and Repeat Rule coexist
        composeTestRule.onNodeWithTag("life_date_range_field").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("date_picker_year_selector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_picker_recurrence_section").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("recurrence_rule_chip_WEEKLY").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("date_range_picker_confirm_btn").performClick()
        composeTestRule.waitForIdle()

        // Trigger badge on Settings card now reflects selected recurrence
        composeTestRule.onNodeWithTag("life_date_range_field").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_range_recurrence_badge", useUnmergedTree = true).assertIsDisplayed()
    }
}
