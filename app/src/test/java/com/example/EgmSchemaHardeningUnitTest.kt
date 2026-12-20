package com.example

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MIGRATION_28_29
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Verifies Room v28 → v29 schema hardening (MIGRATION_28_29):
 * - Safely deduplicates pre-existing duplicate rows (keeping latest id)
 * - Enforces DB-level UNIQUE constraints on streak_freeze_transactions(eventKey)
 *   and sleep_logs(profileId, dateIso)
 */
@RunWith(RobolectricTestRunner::class)
class EgmSchemaHardeningUnitTest {

    @Test
    fun migration28To29_deduplicatesRowsAndEnforcesUniqueConstraints() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val dbName = "migration_28_29_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(28) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `streak_freeze_transactions` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `profileId` INTEGER NOT NULL,
                                `eventKey` TEXT NOT NULL,
                                `delta` INTEGER NOT NULL,
                                `reason` TEXT NOT NULL,
                                `dateIso` TEXT NOT NULL,
                                `timestamp` INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `sleep_logs` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `profileId` INTEGER NOT NULL,
                                `dateIso` TEXT NOT NULL,
                                `bedTimeIso` TEXT NOT NULL,
                                `wakeTimeIso` TEXT NOT NULL,
                                `durationMinutes` INTEGER NOT NULL,
                                `qualityRating` INTEGER NOT NULL,
                                `notes` TEXT NOT NULL,
                                `tagsJson` TEXT NOT NULL,
                                `source` TEXT NOT NULL,
                                `isEstimateConfirmed` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                        """.trimIndent())
                        // Seed duplicate eventKey and duplicate (profileId, dateIso)
                        db.execSQL("INSERT INTO streak_freeze_transactions VALUES (1, 1, 'DUP_KEY', 1, 'Old', '2026-12-20', 100)")
                        db.execSQL("INSERT INTO streak_freeze_transactions VALUES (2, 1, 'DUP_KEY', 1, 'Latest', '2026-12-20', 200)")
                        db.execSQL("INSERT INTO sleep_logs VALUES (1, 1, '2026-12-20', '23:00', '06:00', 420, 3, 'Old', '[]', 'MANUAL', 1, 100, 100)")
                        db.execSQL("INSERT INTO sleep_logs VALUES (2, 1, '2026-12-20', '23:30', '07:00', 450, 4, 'Latest', '[]', 'MANUAL', 1, 200, 200)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                }).build()
        )

        val sqlite = helper.writableDatabase
        MIGRATION_28_29.migrate(sqlite)

        // Verify latest rows kept, duplicates removed
        sqlite.query("SELECT id, reason FROM streak_freeze_transactions").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(2L, c.getLong(0))
            assertEquals("Latest", c.getString(1))
        }
        sqlite.query("SELECT id, notes FROM sleep_logs").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(2L, c.getLong(0))
            assertEquals("Latest", c.getString(1))
        }

        // Verify DB rejects subsequent duplicates at the SQLite level
        try {
            sqlite.execSQL("INSERT INTO streak_freeze_transactions VALUES (3, 1, 'DUP_KEY', 1, 'Dup', '2026-12-21', 300)")
            fail("Expected SQLiteConstraintException for duplicate streak_freeze_transactions.eventKey")
        } catch (_: SQLiteConstraintException) {
            // Expected
        }
        try {
            sqlite.execSQL("INSERT INTO sleep_logs VALUES (3, 1, '2026-12-20', '00:00', '07:00', 420, 3, 'Dup', '[]', 'MANUAL', 1, 300, 300)")
            fail("Expected SQLiteConstraintException for duplicate sleep_logs(profileId, dateIso)")
        } catch (_: SQLiteConstraintException) {
            // Expected
        }

        sqlite.close()
        helper.close()
        context.deleteDatabase(dbName)
    }
}
