package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.entities.CustomChallengeEntity
import com.example.data.local.entities.RecordBreakerEntity
import com.example.data.local.entities.TaskEntity
import com.example.domain.tracker.UsageStatsSleepEstimator
import com.example.ui.screens.tasks.parseStepPresets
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
}
