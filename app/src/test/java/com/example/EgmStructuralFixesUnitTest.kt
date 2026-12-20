package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.billing.PlayBillingManager
import com.example.data.local.AppDatabase
import com.example.data.local.entities.FocusSessionEntity
import com.example.data.local.entities.ObsessionProfileEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.repository.ObsessionRepository
import com.example.di.LifeOsContainer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Regression tests for the second EGM remediation pass:
 * - H4: Dynamic ISO-8601 trial-period parsing in PlayBillingManager.
 * - C3: Clearing dangling focus_sessions.obsessionId on Obsession deletion.
 * - DI: LifeOsContainer returns consistent singleton repositories.
 */
@RunWith(RobolectricTestRunner::class)
class EgmStructuralFixesUnitTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal"))
        }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun parseTrialDaysFromIsoPeriod_handlesAllStandardUnitsAndInvalid() {
        assertEquals(3, PlayBillingManager.parseTrialDaysFromIsoPeriod("P3D"))
        assertEquals(7, PlayBillingManager.parseTrialDaysFromIsoPeriod("P7D"))
        assertEquals(14, PlayBillingManager.parseTrialDaysFromIsoPeriod("P14D"))
        assertEquals(7, PlayBillingManager.parseTrialDaysFromIsoPeriod("P1W"))
        assertEquals(30, PlayBillingManager.parseTrialDaysFromIsoPeriod("P1M"))
        assertEquals(365, PlayBillingManager.parseTrialDaysFromIsoPeriod("P1Y"))
        assertEquals(0, PlayBillingManager.parseTrialDaysFromIsoPeriod(null))
        assertEquals(0, PlayBillingManager.parseTrialDaysFromIsoPeriod(""))
        assertEquals(0, PlayBillingManager.parseTrialDaysFromIsoPeriod("INVALID"))
    }

    @Test
    fun deleteObsession_clearsDanglingFocusSessionReferences() = runBlocking {
        val repo = ObsessionRepository(db)
        val obsId = repo.saveProfile(
            ObsessionProfileEntity(
                profileId = 1L, title = "Temp Goal",
                startDateIso = "2026-12-01", targetDateIso = "2026-12-30", durationDays = 30
            )
        )
        val sessionId = db.focusDao().insertSession(
            FocusSessionEntity(
                profileId = 1L, obsessionId = obsId, mode = "POMODORO",
                actualFocusedSeconds = 1500, status = "COMPLETED",
                startedAtEpochMs = 1000L, endedAtEpochMs = 2500L, dateIso = "2026-12-20"
            )
        )
        assertEquals(obsId, db.focusDao().getAllSessionsList().first { it.id == sessionId }.obsessionId)

        repo.deleteObsession(obsId)

        assertNull(db.obsessionDao().getProfileById(obsId))
        assertNull(db.focusDao().getAllSessionsList().first { it.id == sessionId }.obsessionId)
    }

    @Test
    fun lifeOsContainer_returnsSingletonInstances() {
        val c1 = LifeOsContainer.get(context)
        val c2 = LifeOsContainer.get(context)
        assertSame(c1, c2)
        assertSame(c1.v402Repository, c2.v402Repository)
        assertSame(c1.obsessionRepository, c2.obsessionRepository)
    }
}
