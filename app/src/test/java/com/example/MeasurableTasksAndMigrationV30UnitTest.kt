package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.MIGRATION_29_30
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.TaskEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.V402Repository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Verifies Measurable Tasks (Room v29 → v30):
 * - MIGRATION_29_30 non-destructively adds taskType, unit, targetValue, targetOperator, dailyValuesJson
 * - V402Repository.recordTaskValue updates numeric progress & auto-completes when target is met
 * - Backup/Restore v30 preserves all 5 measurable-task columns
 */
@RunWith(RobolectricTestRunner::class)
class MeasurableTasksAndMigrationV30UnitTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: V402Repository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = V402Repository(db, UserPreferences(context))
        runBlocking {
            db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal"))
        }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun recordTaskValue_autoCompletesWhenTargetMet_andBackupRoundTrips() = runBlocking {
        val id = db.taskDao().insertTask(
            TaskEntity(
                profileId = 1L,
                title = "Drink Water",
                category = "Health",
                dueDateIso = "2026-12-24",
                taskType = "MEASURABLE",
                unit = "ml",
                targetValue = 2000.0,
                targetOperator = "AT_LEAST"
            )
        )

        repo.recordTaskValue(id, "2026-12-24", 1250.0)
        val partial = db.taskDao().getTaskById(id)!!
        assertFalse(partial.isOneTimeCompleted)
        assertTrue(partial.dailyValuesJson.contains("1250"))

        repo.recordTaskValue(id, "2026-12-24", 2000.0)
        val done = db.taskDao().getTaskById(id)!!
        assertTrue(done.isOneTimeCompleted)
        assertTrue(done.completedDatesJson.contains("2026-12-24"))

        // Verify Backup & Restore v30 round-trip preserves all 5 measurable fields
        val json = DataExportImportManager.exportAllData(db)
        assertTrue(DataExportImportManager.restoreData(db, json, null) is DataExportImportManager.RestoreResult.Success)
        val restored = db.taskDao().getTaskById(id)!!
        assertEquals("MEASURABLE", restored.taskType)
        assertEquals("ml", restored.unit)
        assertEquals(2000.0, restored.targetValue, 0.001)
        assertEquals("AT_LEAST", restored.targetOperator)
        assertTrue(restored.dailyValuesJson.contains("2000"))
    }

    @Test
    fun migration29To30_preservesExistingTasksWithCheckboxDefault() {
        val dbName = "migration_29_30_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(29) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `tasks` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `title` TEXT NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("INSERT INTO tasks VALUES (1, 'Legacy checkbox task')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                }).build()
        )
        val sqlite = helper.writableDatabase
        MIGRATION_29_30.migrate(sqlite)
        sqlite.query("SELECT title, taskType, unit, targetValue, targetOperator, dailyValuesJson FROM tasks WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Legacy checkbox task", c.getString(0))
            assertEquals("CHECKBOX", c.getString(1))
            assertEquals("", c.getString(2))
            assertEquals(1.0, c.getDouble(3), 0.001)
            assertEquals("AT_LEAST", c.getString(4))
            assertEquals("{}", c.getString(5))
        }
        sqlite.close()
        helper.close()
        context.deleteDatabase(dbName)
    }
}
