package com.example

import com.example.data.local.entities.FocusSessionEntity
import com.example.data.local.entities.GiveGetTransactionEntity
import com.example.data.local.entities.MobileRechargeEntity
import com.example.data.local.entities.ShoppingListEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.domain.intelligence.BlueprintBundle
import com.example.domain.intelligence.CrossModuleAutoCredit
import com.example.domain.intelligence.DailyMode
import com.example.domain.intelligence.DailyModeAndOutflowsEngine
import com.example.domain.intelligence.PersonalScienceEngine
import com.example.domain.intelligence.QuickCaptureGrammar
import com.example.domain.intelligence.QuickCaptureIntent
import com.example.domain.intelligence.UserBlueprintCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class OfflineIntelligenceUnitTest {

    @Test
    fun quickCaptureGrammarParsesAllIntents() {
        val water = QuickCaptureGrammar.parse("water 250ml")
        assertTrue(water is QuickCaptureIntent.Hydration)
        assertEquals(250, (water as QuickCaptureIntent.Hydration).amountMl)

        val sleep = QuickCaptureGrammar.parse("slept 23:30-07:00")
        assertTrue(sleep is QuickCaptureIntent.Sleep)
        assertEquals("23:30", (sleep as QuickCaptureIntent.Sleep).bedTimeIso)
        assertEquals("07:00", sleep.wakeTimeIso)

        val focus = QuickCaptureGrammar.parse("focus 25m study")
        assertTrue(focus is QuickCaptureIntent.Focus)
        assertEquals(25, (focus as QuickCaptureIntent.Focus).minutes)
        assertEquals("study", focus.label)

        val lent = QuickCaptureGrammar.parse("lent 500 to Ravi")
        assertTrue(lent is QuickCaptureIntent.GiveGet)
        assertEquals("Ravi", (lent as QuickCaptureIntent.GiveGet).personName)
        assertEquals(500.0, lent.amount, 0.01)

        val shop = QuickCaptureGrammar.parse("buy milk 2L 120")
        assertTrue(shop is QuickCaptureIntent.Shopping)
        assertEquals("milk", (shop as QuickCaptureIntent.Shopping).name)
        assertEquals(2.0, shop.quantity, 0.01)
        assertEquals("L", shop.unit)
        assertEquals(120.0, shop.estimatedPrice!!, 0.01)

        val fallback = QuickCaptureGrammar.parse("Call dentist tomorrow")
        assertTrue(fallback is QuickCaptureIntent.Task)
    }

    @Test
    fun dailyModeEngineHandlesShiftSleepAndBacklog() {
        assertEquals(
            DailyMode.NIGHT_SHIFT,
            DailyModeAndOutflowsEngine.computeDailyMode(480, isNightShiftToday = true).mode
        )
        assertEquals(
            DailyMode.RECOVERY,
            DailyModeAndOutflowsEngine.computeDailyMode(300, isNightShiftToday = false).mode
        )
        assertEquals(
            DailyMode.DEEP_SPRINT,
            DailyModeAndOutflowsEngine.computeDailyMode(480, isNightShiftToday = false, overdueTasksCount = 1).mode
        )
        assertEquals(
            DailyMode.STEADY,
            DailyModeAndOutflowsEngine.computeDailyMode(null, isNightShiftToday = false, overdueTasksCount = 3).mode
        )
    }

    @Test
    fun upcomingPulseProjectsRechargesGiveGetAndShopping() {
        val today = LocalDate.of(2026, 12, 26)
        val items = DailyModeAndOutflowsEngine.buildUpcomingPulse(
            recharges = listOf(
                MobileRechargeEntity(id = 1L, operatorName = "Jio", simLabel = "SIM 1", amount = 299.0, validityDays = 28, rechargeDateIso = "2026-12-01", expiryDateIso = "2026-12-27")
            ),
            giveGetTransactions = listOf(
                GiveGetTransactionEntity(id = 2L, profileId = 1L, type = "GIVE_LENT_MONEY", personName = "Ravi", amount = 500.0, dateIso = "2026-12-10", expectedReturnDateIso = "2026-12-25")
            ),
            shoppingLists = listOf(
                ShoppingListEntity(id = 3L, name = "Weekly Groceries", budgetLimit = 1500.0)
            ),
            todayIso = today.toString()
        )
        assertEquals(3, items.size)
        assertTrue(items.any { it.category == "Recharge" && it.isUrgent })
        assertTrue(items.any { it.category == "Give & Get" && it.isUrgent })
        assertTrue(items.any { it.category == "Shopping" })
    }

    @Test
    fun personalScienceEnforcesMinimumSampleSize() {
        val zone = ZoneId.of("UTC")
        val fewSessions = (1..5).map {
            FocusSessionEntity(id = it.toLong(), dateIso = "2026-12-2$it", mode = "POMODORO", plannedDurationSeconds = 1500, actualFocusedSeconds = 1500, status = "COMPLETED", startedAtEpochMs = 1_700_000_000_000L, endedAtEpochMs = 1_700_001_500_000L)
        }
        assertTrue(PersonalScienceEngine.computeInsights(fewSessions, emptyList(), emptyList(), zone).isEmpty())

        val enoughSessions = (1..7).map {
            FocusSessionEntity(id = it.toLong(), dateIso = "2026-12-20", mode = "POMODORO", plannedDurationSeconds = 1500, actualFocusedSeconds = 1500, status = "COMPLETED", startedAtEpochMs = 1_700_000_000_000L, endedAtEpochMs = 1_700_001_500_000L)
        }
        val insights = PersonalScienceEngine.computeInsights(enoughSessions, emptyList(), emptyList(), zone)
        assertTrue(insights.any { it.id == "peak_focus_hour" && it.sampleCount == 7 })
    }

    @Test
    fun mvdRuleParserAndIdempotencyKeysWork() {
        val parsed = CrossModuleAutoCredit.parseRuleWithMvd("Workout 45m | MVD: 10m walk")
        assertEquals("Workout 45m", parsed.fullRule)
        assertEquals("10m walk", parsed.mvdFloor)
        assertTrue(CrossModuleAutoCredit.isHydrationRule("Drink 3L water"))
        assertEquals("focus_credit:42", CrossModuleAutoCredit.focusSessionCreditKey(42L))
    }

    @Test
    fun userBlueprintChecksumAndMergePreviewWork() {
        val bundle = BlueprintBundle(
            name = "Exam Sprint",
            habitTitles = listOf("Read 20 pages", "Walk 30m"),
            taskTitles = listOf("Mock Test"),
            shoppingListNames = listOf("Study Snacks"),
            challengeTitles = listOf("21-Day Focus")
        )
        val json = UserBlueprintCodec.exportBlueprintJson(bundle)
        val verified = UserBlueprintCodec.parseAndVerify(json)
        assertNotNull(verified)
        assertNull(UserBlueprintCodec.parseAndVerify(json.replace("Exam Sprint", "Tampered")))

        val preview = UserBlueprintCodec.computeMergePreview(
            incoming = verified!!,
            existingHabits = setOf("read 20 pages"),
            existingTasks = emptySet(),
            existingLists = emptySet(),
            existingChallenges = emptySet()
        )
        assertEquals(4, preview.newItemsCount)
        assertEquals(1, preview.duplicateItemsCount)
    }
}
