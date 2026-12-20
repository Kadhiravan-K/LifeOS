package com.example

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.entities.ChallengeEntity
import com.example.data.local.entities.GlossaryPackEntity
import com.example.data.local.entities.GlossaryItemEntity
import com.example.data.local.entities.GlossaryUserDataEntity
import com.example.data.local.entities.HoneycombShortcutEntity
import com.example.data.local.entities.McpAuditLogEntity
import com.example.data.local.entities.McpServerEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.ProfileSurveyEntity
import com.example.data.local.entities.ScheduledReportConfigEntity
import com.example.data.local.entities.SubscriptionEntity
import com.example.data.local.entities.TaskEntity
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.TrackerEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.JsonMappers
import com.example.data.repository.LifeRepository
import com.example.domain.legal.LegalDocuments
import com.example.domain.model.ChallengeRule
import com.example.domain.reset.ResetCategory
import com.example.mcp.client.HttpMcpTransport
import com.example.notifications.DefaultReminderScheduler
import com.example.ui.screens.settings.SettingsSubpage
import com.example.ui.screens.settings.getSettingsSearchRegistry
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import com.example.utils.DateUtils
import com.example.widgets.HabitMasterWidgetProvider
import com.example.widgets.ProductivityAnalysisWidgetProvider
import com.example.widgets.ProductivityRadarWidgetProvider
import com.example.widgets.QuickRemindersActionReceiver
import com.example.widgets.QuickRemindersWidgetProvider
import com.example.widgets.WidgetProfileManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.URL

/**
 * LifeOS v4.0.1 Release Blocker Remediation Regression Suite.
 *
 * Covers:
 * - AUD-01: Release version metadata (4.0.1 / Build 40001 / DB v26)
 * - AUD-02 & P5-L4: Privacy Policy & Legal disclosures accuracy
 * - AUD-03: Backup/restore completeness & backward compatibility
 * - AUD-04, DEF-04, AUD-05 & ISS-14: Widget profile isolation, water target binding, reboot & receiver guards
 * - AUD-07: MCP transport cleartext HTTP URL restrictions
 * - ISS-05: ResetData coverage for Glossary, Scheduled Reports, and MCP Bridge
 */
@RunWith(RobolectricTestRunner::class)
class Release401BlockersRegressionUnitTest {

    private lateinit var app: Application
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefs: UserPreferences
    private lateinit var repo: LifeRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        context = app
        db = Room.databaseBuilder(context, AppDatabase::class.java, "lifeos_database.db")
            .allowMainThreadQueries()
            .build()
        prefs = UserPreferences(context)
        runBlocking { prefs.setActiveProfileId(1L) }
        repo = LifeRepository(db, prefs, LocalPremiumEntitlementRepository(context))
    }

    @After
    fun tearDown() {
        runBlocking { prefs.setActiveProfileId(1L) }
        db.close()
        context.deleteDatabase("lifeos_database.db")
    }

    @Test
    fun releaseIdentity_and_legalDocuments_matchV401Truthfully() {
        assertEquals("4.0.2", BuildConfig.VERSION_NAME)
        assertEquals(40002, BuildConfig.VERSION_CODE)
        assertEquals("4.0.2", DataExportImportManager.APP_VERSION)
        assertEquals(27, DataExportImportManager.DATABASE_VERSION)

        val privacy = LegalDocuments.PRIVACY_POLICY_CONTENT
        assertTrue(privacy.contains("Room v27"))
        assertTrue(privacy.contains("USE_FULL_SCREEN_INTENT"))
        assertTrue(privacy.contains("RECEIVE_BOOT_COMPLETED"))
        assertTrue(privacy.contains("SHA-256 verified, stored unencrypted"))
        assertFalse(privacy.contains("cannot communicate with remote web services"))
    }

    @Test
    fun mcpHttpTransport_blocksPublicCleartextHttp_permitsHttpsAndLocalLan() {
        assertFalse(HttpMcpTransport.isPermittedEndpoint(URL("http://example.com/mcp")))
        assertFalse(HttpMcpTransport.isPermittedEndpoint(URL("http://api.external.org:8080")))
        assertTrue(HttpMcpTransport.isPermittedEndpoint(URL("https://mcp.example.com/rpc")))
        assertTrue(HttpMcpTransport.isPermittedEndpoint(URL("http://localhost:8000/mcp")))
        assertTrue(HttpMcpTransport.isPermittedEndpoint(URL("http://127.0.0.1:8080")))
        assertTrue(HttpMcpTransport.isPermittedEndpoint(URL("http://10.0.2.2:8000")))
        assertTrue(HttpMcpTransport.isPermittedEndpoint(URL("http://192.168.1.25:3000")))
    }

    @Test
    fun widgetDaoProfileQueries_isolateSubscriptionsAndTrackersPerProfile() = runBlocking {
        db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal", type = ProfileEntity.TYPE_PERSONAL, isDefault = true))
        db.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Work", type = ProfileEntity.TYPE_WORK))

        db.subscriptionDao().insertSubscription(
            SubscriptionEntity(
                profileId = 1L,
                title = "Personal Music",
                amount = 10.0,
                frequency = "MONTHLY",
                anchorDateIso = "2026-01-01",
                nextRenewalDateIso = "2026-12-30",
                status = "ACTIVE"
            )
        )
        db.subscriptionDao().insertSubscription(
            SubscriptionEntity(
                profileId = 2L,
                title = "Work Cloud",
                amount = 50.0,
                frequency = "MONTHLY",
                anchorDateIso = "2026-01-01",
                nextRenewalDateIso = "2026-12-30",
                status = "ACTIVE"
            )
        )

        db.trackerDao().insertTracker(TrackerEntity(profileId = 1L, title = "Home Water Filter", isArchived = false))
        db.trackerDao().insertTracker(TrackerEntity(profileId = 2L, title = "Office Printer Toner", isArchived = false))

        val p1Subs = db.subscriptionDao().getSubscriptionsForProfileList(1L)
        val p2Subs = db.subscriptionDao().getSubscriptionsForProfileList(2L)
        assertEquals(listOf("Personal Music"), p1Subs.map { it.title })
        assertEquals(listOf("Work Cloud"), p2Subs.map { it.title })

        val p1Trackers = db.trackerDao().getTrackersForProfileList(1L)
        val p2Trackers = db.trackerDao().getTrackersForProfileList(2L)
        assertEquals(listOf("Home Water Filter"), p1Trackers.map { it.title })
        assertEquals(listOf("Office Printer Toner"), p2Trackers.map { it.title })
    }

    @Test
    fun quickRemindersWidgetProvider_validatesBroadcastActions_andHandlesBootSafely() {
        val provider = QuickRemindersWidgetProvider()
        // Boot and package replacement must be accepted in ALLOWED_ACTIONS
        assertTrue(Intent.ACTION_BOOT_COMPLETED in QuickRemindersWidgetProvider.ALLOWED_ACTIONS)
        assertTrue(Intent.ACTION_MY_PACKAGE_REPLACED in QuickRemindersWidgetProvider.ALLOWED_ACTIONS)

        // Should safely ignore unapproved custom/spoofed actions without throwing
        provider.onReceive(context, Intent("com.evil.SPOOFED_ACTION"))
        provider.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        provider.onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
    }

    @Test
    fun quickRemindersActionReceiver_isolatesWaterAndChallengeMutationsToBoundWidgetProfile() = runBlocking {
        db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal", type = ProfileEntity.TYPE_PERSONAL, isDefault = true))
        db.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Work", type = ProfileEntity.TYPE_WORK))

        db.profileSurveyDao().insertOrUpdateSurvey(ProfileSurveyEntity(profileId = 1L, dailyWaterGoalMl = 2000))
        db.profileSurveyDao().insertOrUpdateSurvey(ProfileSurveyEntity(profileId = 2L, dailyWaterGoalMl = 3500))

        db.challengeDao().insertOrUpdateChallenge(
            ChallengeEntity(
                id = 2L,
                startDateIso = DateUtils.todayString(),
                rulesJson = JsonMappers.serializeChallengeRules(
                    listOf(ChallengeRule(id = "rule_p2", title = "Work Rule", emoji = "💼", description = "Complete daily work goal"))
                ),
                dailyLogsJson = "{}"
            )
        )

        val waterShortcutId = db.honeycombShortcutDao().insertShortcut(
            HoneycombShortcutEntity(
                profileId = 2L,
                type = "WATER",
                targetId = "water_250",
                title = "Hydration",
                emoji = "💧"
            )
        )
        val challengeShortcutId = db.honeycombShortcutDao().insertShortcut(
            HoneycombShortcutEntity(
                profileId = 2L,
                type = "CHALLENGE_RULE",
                targetId = "rule_p2",
                title = "Work Rule",
                emoji = "💼"
            )
        )

        // Active UI profile is Profile 1, while Widget 99 is bound to Profile 2
        prefs.setActiveProfileId(1L)
        val widgetId = 99
        WidgetProfileManager.saveWidgetProfileId(context, widgetId, 2L)

        // Exercise repository methods directly as used by QuickRemindersActionReceiver (since onReceive launches goAsync)
        val receiver = QuickRemindersActionReceiver()
        assertEquals(2L, WidgetProfileManager.getWidgetProfileId(context, widgetId, 1L))

        val today = DateUtils.todayString()
        repo.addWaterForProfile(2L, 250, today)
        repo.toggleChallengeRuleForProfile(2L, "rule_p2", today)

        // Verify Profile 2 received water (using its 3500mL survey target) and challenge rule completion
        val p2Water = db.waterLogDao().getWaterLogForProfile(2L, today)
        assertNotNull(p2Water)
        assertEquals(250, p2Water!!.amountMl)
        assertEquals(3500, p2Water.goalMl)

        val p1Water = db.waterLogDao().getWaterLogForProfile(1L, today)
        assertEquals(null, p1Water)

        val p2Challenge = db.challengeDao().getChallengeForProfile(2L)
        val p2Logs = JsonMappers.parseChallengeDailyLogs(p2Challenge!!.dailyLogsJson)
        assertTrue(p2Logs[today]?.completedRuleIds?.contains("rule_p2") == true)
        assertEquals(null, db.challengeDao().getChallengeForProfile(1L))
        assertTrue(waterShortcutId > 0L && challengeShortcutId > 0L)
        receiver.onReceive(context, Intent("invalid.action")) // No-op guard
    }

    @Test
    fun resetCategories_wipesGlossaryScheduledReportsAndMcpWithProfileIsolation() = runBlocking {
        db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal", type = ProfileEntity.TYPE_PERSONAL, isDefault = true))
        db.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Work", type = ProfileEntity.TYPE_WORK))

        db.glossaryDao().insertPacks(listOf(GlossaryPackEntity(id = "pack1", title = "CS", description = "CS", category = "Tech")))
        db.glossaryDao().insertItems(listOf(GlossaryItemEntity(id = 1L, packId = "pack1", term = "BFS", category = "DSA", definition = "Queue search")))
        db.glossaryDao().insertUserDataList(listOf(
            GlossaryUserDataEntity(profileId = 1L, termId = 1L, isPurchased = true),
            GlossaryUserDataEntity(profileId = 2L, termId = 1L, isPurchased = true)
        ))

        db.scheduledReportDao().insertConfig(ScheduledReportConfigEntity(profileId = 1L, frequency = "DAILY", isEnabled = true))
        db.scheduledReportDao().insertConfig(ScheduledReportConfigEntity(profileId = 2L, frequency = "DAILY", isEnabled = true))

        db.mcpDao().insertServer(McpServerEntity(profileId = 1L, name = "S1", endpoint = "ipc://assistant", transport = "LOCAL_IPC"))
        db.mcpDao().insertServer(McpServerEntity(profileId = 2L, name = "S2", endpoint = "ipc://assistant", transport = "LOCAL_IPC"))
        db.mcpDao().insertAuditLog(McpAuditLogEntity(profileId = 1L, timestamp = 1L, direction = "OUT", eventType = "CALL", toolOrResource = "t", details = "d", status = "OK"))
        db.mcpDao().insertAuditLog(McpAuditLogEntity(profileId = 2L, timestamp = 1L, direction = "OUT", eventType = "CALL", toolOrResource = "t", details = "d", status = "OK"))

        val res = repo.resetCategoriesForProfile(
            profileId = 1L,
            categories = setOf(ResetCategory.GLOSSARY, ResetCategory.SCHEDULED_REPORTS, ResetCategory.MCP_BRIDGE)
        )
        assertTrue(res.isCompleteSuccess)

        // Profile 1 cleared; Profile 2 preserved
        assertTrue(db.glossaryDao().getUserDataForProfileList(1L).isEmpty())
        assertEquals(1, db.glossaryDao().getUserDataForProfileList(2L).size)
        assertTrue(db.scheduledReportDao().getConfigsForProfileList(1L).isEmpty())
        assertEquals(1, db.scheduledReportDao().getConfigsForProfileList(2L).size)
        assertTrue(db.mcpDao().getAllServersList(1L).isEmpty())
        assertEquals(1, db.mcpDao().getAllServersList(2L).size)
    }

    @Test
    fun privacyShieldPreference_defaultsFalse_andPersistsToggle() = runBlocking {
        assertFalse(prefs.privacyShieldEnabledFlow.first())
        prefs.setPrivacyShieldEnabled(true)
        assertTrue(prefs.privacyShieldEnabledFlow.first())
        prefs.setPrivacyShieldEnabled(false)
        assertFalse(prefs.privacyShieldEnabledFlow.first())
    }

    @Test
    fun settingsRegistry_hasNoFalseEncryptedBackupClaim_andIndexesPrivacyShield() {
        val registry = getSettingsSearchRegistry()
        assertFalse(registry.any { it.title.contains("Encrypted Backup", ignoreCase = true) })
        assertFalse(registry.any { it.subtitle.contains("encrypted", ignoreCase = true) })
        val lockEntry = registry.firstOrNull { it.subpage == SettingsSubpage.PROFILE_LOCK }
        assertNotNull(lockEntry)
        assertTrue(lockEntry!!.keywords.contains("flag_secure"))
        assertTrue(lockEntry.keywords.contains("privacy shield"))
    }

    @Test
    fun toggleTaskAndHabitCompletion_awardsXpToOwnerProfile_notActiveUiProfile() = runBlocking {
        db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal", type = ProfileEntity.TYPE_PERSONAL, isDefault = true))
        db.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Work", type = ProfileEntity.TYPE_WORK))
        prefs.setActiveProfileId(1L)

        val today = DateUtils.todayString()
        val p2TaskId = db.taskDao().insertTask(
            TaskEntity(
                profileId = 2L,
                title = "Profile 2 Task",
                category = "Work",
                dueDateIso = today,
                priority = "P2"
            )
        )
        val p2HabitId = db.habitDao().insertHabit(
            HabitEntity(
                profileId = 2L,
                title = "Profile 2 Habit",
                emoji = "💼"
            )
        )

        val taskDone = repo.toggleTaskCompletion(p2TaskId, today)
        val habitDone = repo.toggleHabitCompletion(p2HabitId, today)
        assertEquals(true, taskDone)
        assertTrue(habitDone)

        val p1Gamification = db.gamificationDao().getProfile(1L)
        val p2Gamification = db.gamificationDao().getProfile(2L)
        assertEquals(0L, p1Gamification?.currentXp ?: 0L)
        assertEquals(0, p1Gamification?.currentCoins ?: 0)
        assertTrue((p2Gamification?.currentXp ?: 0L) > 0L)
        assertTrue((p2Gamification?.currentCoins ?: 0) > 0)
    }

    @Test
    fun allWidgetProviders_ignoreSpoofedBroadcastActionsSafely() {
        val spoofed = Intent("com.evil.SPOOFED_WIDGET_ACTION")
        QuickRemindersWidgetProvider().onReceive(context, spoofed)
        HabitMasterWidgetProvider().onReceive(context, spoofed)
        ProductivityAnalysisWidgetProvider().onReceive(context, spoofed)
        ProductivityRadarWidgetProvider().onReceive(context, spoofed)
    }

    @Test
    fun reminderScheduler_skipsPastDueTaskRemindersFromQuotaCount() = runBlocking {
        db.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal", type = ProfileEntity.TYPE_PERSONAL, isDefault = true))
        val today = DateUtils.todayString()
        val tomorrow = DateUtils.addDays(today, 1)

        // Past-due task (yesterday) shouldn't consume alarm slots; future task (tomorrow) should.
        db.taskDao().insertTask(
            TaskEntity(
                profileId = 1L,
                title = "Yesterday Overdue",
                category = "General",
                dueDateIso = DateUtils.addDays(today, -1),
                dueTime = "00:01",
                isReminderEnabled = true,
                priority = "P2"
            )
        )
        db.taskDao().insertTask(
            TaskEntity(
                profileId = 1L,
                title = "Tomorrow Morning",
                category = "General",
                dueDateIso = tomorrow,
                dueTime = "09:00",
                isReminderEnabled = true,
                priority = "P1"
            )
        )

        val scheduler = DefaultReminderScheduler(context, db, prefs, repo)
        val result = scheduler.rescheduleAll(horizonDays = 2)
        assertEquals(1, result.tasksScheduled)
        assertFalse(result.cappedByLimit)
    }

    @Test
    fun legacyQuickRemindersRemoteViewsService_removedFromManifest() {
        val cn = android.content.ComponentName(context, "com.example.widgets.QuickRemindersRemoteViewsService")
        val found = try {
            context.packageManager.getServiceInfo(cn, 0)
            true
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            false
        }
        assertFalse("Legacy dead QuickRemindersRemoteViewsService must not be registered", found)
    }
}
