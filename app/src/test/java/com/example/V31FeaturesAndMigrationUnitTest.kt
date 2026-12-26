package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.entities.CustomChallengeEntity
import com.example.data.local.entities.RecordBreakerEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.data.local.entities.TaskEntity
import com.example.domain.tracker.ActiveScreenBlock
import com.example.domain.tracker.UsageStatsSleepEstimator
import com.example.ui.screens.tasks.parseStepPresets
import com.example.ui.screens.trackers.computeAwakeOverlap
import com.example.ui.screens.trackers.computeInactiveGaps
import com.example.ui.screens.trackers.computeSleepTrends
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V31FeaturesAndMigrationUnitTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun backupConstantsReflectRoomV31And64Entities() {
        assertEquals(31, DataExportImportManager.DATABASE_VERSION)
        assertEquals(64, DataExportImportManager.ALL_ENTITY_KEYS.size)
        assertTrue(DataExportImportManager.ALL_ENTITY_KEYS.contains("custom_challenges"))
        assertTrue(DataExportImportManager.ALL_ENTITY_KEYS.contains("record_breakers"))
    }

    @Test
    fun customStepPresetsParsingAndDefaults() {
        assertEquals(listOf(100.0, 250.0, 500.0), parseStepPresets("100, 250, 500"))
        assertEquals(listOf(1.0, 2.5, 5.0), parseStepPresets("1; 2.5 5, -3, abc, 2.5"))
        assertTrue(parseStepPresets("   ").isEmpty())
    }

    @Test
    fun customChallengeCrudAndProfileIsolation() = runBlocking {
        val id1 = db.customChallengeDao().insertChallenge(
            CustomChallengeEntity(profileId = 1L, title = "21-Day Reading", startDateIso = "2026-12-01", targetDays = 21)
        )
        db.customChallengeDao().insertChallenge(
            CustomChallengeEntity(profileId = 2L, title = "30-Day Fitness", startDateIso = "2026-12-01", targetDays = 30)
        )

        val p1 = db.customChallengeDao().getChallengesForProfileFlow(1L).first()
        val p2 = db.customChallengeDao().getChallengesForProfileFlow(2L).first()
        assertEquals(1, p1.size)
        assertEquals(1, p2.size)
        assertEquals("21-Day Reading", p1.first().title)

        db.customChallengeDao().deleteChallengeById(id1)
        assertTrue(db.customChallengeDao().getChallengesForProfileFlow(1L).first().isEmpty())
        assertEquals(1, db.customChallengeDao().getChallengesForProfileFlow(2L).first().size)
    }

    @Test
    fun recordBreakerCrudAndProfileIsolation() = runBlocking {
        val id = db.recordBreakerDao().insertRecord(
            RecordBreakerEntity(profileId = 1L, name = "Plank", emoji = "💪", bestDurationMs = 120_000L)
        )
        db.recordBreakerDao().insertRecord(
            RecordBreakerEntity(profileId = 2L, name = "Sprint", emoji = "🏃", bestDurationMs = 15_400L)
        )

        assertEquals(1, db.recordBreakerDao().getRecordsForProfileFlow(1L).first().size)
        assertEquals(120_000L, db.recordBreakerDao().getRecordById(id)?.bestDurationMs)
        assertEquals(1, db.recordBreakerDao().getRecordsForProfileFlow(2L).first().size)

        db.recordBreakerDao().deleteRecordById(id)
        assertTrue(db.recordBreakerDao().getRecordsForProfileFlow(1L).first().isEmpty())
    }

    @Test
    fun taskCustomStepPresetsRoundTripsThroughRoom() = runBlocking {
        val id = db.taskDao().insertTask(
            TaskEntity(
                profileId = 1L,
                title = "Drink Water",
                category = "Health",
                dueDateIso = "2026-12-25",
                taskType = "MEASURABLE",
                unit = "ml",
                targetValue = 3000.0,
                customStepPresets = "100, 250, 500"
            )
        )
        val loaded = db.taskDao().getTaskById(id)
        assertEquals("100, 250, 500", loaded?.customStepPresets)
    }

    @Test
    fun sleepEstimatorOffsetConversionsRoundTrip() {
        val bedOffset = UsageStatsSleepEstimator.timeIsoToOffsetMinutes("23:30")
        assertEquals(210, bedOffset)
        assertEquals("23:30", UsageStatsSleepEstimator.offsetMinutesToTimeIso(bedOffset))

        val wakeOffset = UsageStatsSleepEstimator.timeIsoToOffsetMinutes("07:15")
        assertEquals(675, wakeOffset)
        assertEquals("07:15", UsageStatsSleepEstimator.offsetMinutesToTimeIso(wakeOffset))
    }

    @Test
    fun sleepAwakeOverlapCalculatesNetMinutesAndChecks() {
        val blocks = listOf(
            ActiveScreenBlock(startOffsetMinutes = 100, endOffsetMinutes = 120), // outside [200, 600]
            ActiveScreenBlock(startOffsetMinutes = 250, endOffsetMinutes = 262), // 12m inside
            ActiveScreenBlock(startOffsetMinutes = 590, endOffsetMinutes = 620)  // 10m clipped overlap
        )
        val overlap = computeAwakeOverlap(blocks, bedOffsetMinutes = 200, wakeOffsetMinutes = 600)
        assertEquals(22, overlap.awakeMinutes)
        assertEquals(2, overlap.checkCount)
    }

    @Test
    fun sleepTrendsComputesWindowSummary() {
        val today = LocalDate.now()
        val logs = listOf(
            SleepLogEntity(profileId = 1L, dateIso = today.toString(), bedTimeIso = "23:00", wakeTimeIso = "07:00", durationMinutes = 480),
            SleepLogEntity(profileId = 1L, dateIso = today.minusDays(1).toString(), bedTimeIso = "00:00", wakeTimeIso = "07:00", durationMinutes = 420),
            SleepLogEntity(profileId = 1L, dateIso = today.minusDays(12).toString(), bedTimeIso = "22:00", wakeTimeIso = "06:00", durationMinutes = 480)
        )
        val week = computeSleepTrends(logs, windowDays = 7, targetMinutes = 480)!!
        assertEquals(2, week.nightsCount)
        assertEquals(450, week.avgDurationMin)
        assertEquals(-30, week.deltaVsTargetMin)

        val month = computeSleepTrends(logs, windowDays = 30, targetMinutes = 480)!!
        assertEquals(3, month.nightsCount)
    }

    @Test
    fun sleepGapPickerMergesBriefMidnightChecks() {
        val blocks = listOf(
            ActiveScreenBlock(startOffsetMinutes = 0, endOffsetMinutes = 180),   // evening active until 23:00
            ActiveScreenBlock(startOffsetMinutes = 360, endOffsetMinutes = 365), // 5m midnight check at 02:00
            ActiveScreenBlock(startOffsetMinutes = 660, endOffsetMinutes = 960)  // awake at 07:00
        )
        val raw = computeInactiveGaps(blocks, mergeUnderMinutes = 0)
        assertEquals(2, raw.size)
        assertEquals(295, raw.first().durationMinutes) // 365 -> 660

        val merged = computeInactiveGaps(blocks, mergeUnderMinutes = 10)
        assertEquals(1, merged.size)
        assertEquals(180, merged.first().startOffsetMinutes)
        assertEquals(660, merged.first().endOffsetMinutes)
        assertEquals(1, merged.first().bridgedChecks)
    }
}
