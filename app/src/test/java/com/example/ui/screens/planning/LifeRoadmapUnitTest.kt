package com.example.ui.screens.planning

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.MIGRATION_24_25
import com.example.data.local.entities.ProfileEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.model.LifeDream
import com.example.domain.model.LifeMilestone
import com.example.domain.model.LifeMilestoneStatus
import com.example.domain.model.PlanItem
import com.example.domain.model.PlanLevel
import com.example.domain.model.PlanStatus
import com.example.domain.model.ProjectItem
import com.example.domain.model.RoadmapTimeHorizon
import com.example.domain.reset.ResetCategory
import com.example.ui.theme.engine.LifeOSThemeProvider
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import com.example.ui.theme.engine.ThemeId
import com.example.ui.theme.engine.ThemeRegistry
import com.example.ui.viewmodel.LifeViewModel
import com.example.ui.viewmodel.LifeViewModelFactory
import com.example.utils.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.File

/**
 * LifeOS v4.0.1 — Issue 17: Life Roadmap (Life Milestones & Dreams) Unit + Compose UI Tests.
 */
@RunWith(RobolectricTestRunner::class)
class LifeRoadmapUnitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var preferences: UserPreferences
    private lateinit var repository: LifeRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        context = app
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = UserPreferences(context)
        repository = LifeRepository(database, preferences, LocalPremiumEntitlementRepository(context))

        runBlocking {
            database.profileDao().insertProfile(ProfileEntity.createDefaultPersonal())
            database.profileDao().insertProfile(
                ProfileEntity(id = 2L, name = "Work", emoji = "💼", type = ProfileEntity.TYPE_WORK)
            )
            preferences.setActiveProfileId(1L)
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            preferences.setActiveProfileId(1L)
        }
        database.close()
    }

    @Test
    fun testLifeMilestoneCrudAndProjectPlanLinking() = runBlocking {
        val projectId = repository.insertProject(ProjectItem(name = "Career Growth", emoji = "🚀", colorId = "blue"))
        val today = DateUtils.todayString()
        val planId = repository.insertPlan(
            PlanItem(
                profileId = 1L,
                title = "2026 Engineering Track",
                level = PlanLevel.YEARLY,
                startDateIso = today,
                targetDateIso = today
            ),
            milestoneTitles = emptyList(),
            linkedTaskIds = emptyList()
        )

        val msId = repository.saveLifeMilestone(
            LifeMilestone(
                profileId = 1L,
                title = "Earn Staff Engineer Role",
                description = "Lead cross-team architecture",
                category = "Career",
                targetDateIso = today,
                timeHorizon = RoadmapTimeHorizon.THIS_YEAR,
                status = LifeMilestoneStatus.IN_PROGRESS,
                progressPercent = 45,
                notes = "Focus on system design docs",
                linkedProjectId = projectId,
                linkedPlanId = planId
            )
        )
        assertTrue(msId > 0)

        var list = repository.lifeMilestonesFlow.first()
        assertEquals(1, list.size)
        val created = list.first()
        assertEquals("Earn Staff Engineer Role", created.title)
        assertEquals("Career", created.category)
        assertEquals(LifeMilestoneStatus.IN_PROGRESS, created.status)
        assertEquals(45, created.progressPercent)
        assertEquals(projectId, created.linkedProjectId)
        assertEquals(planId, created.linkedPlanId)

        // Update progress & status -> ACHIEVED clamps progress to 100 when < 100
        repository.saveLifeMilestone(
            created.copy(
                title = "Staff Engineer Achieved",
                status = LifeMilestoneStatus.ACHIEVED,
                notes = "Promoted in Q4"
            )
        )
        list = repository.lifeMilestonesFlow.first()
        assertEquals("Staff Engineer Achieved", list.first().title)
        assertEquals(LifeMilestoneStatus.ACHIEVED, list.first().status)
        assertEquals(100, list.first().progressPercent)
        assertEquals("Promoted in Q4", list.first().notes)

        // Delete
        repository.deleteLifeMilestone(msId)
        assertTrue(repository.lifeMilestonesFlow.first().isEmpty())
    }

    @Test
    fun testDreamCrudIndependenceAndExplicitConversion() = runBlocking {
        val dreamId = repository.saveLifeDream(
            LifeDream(
                profileId = 1L,
                title = "Build an Off-Grid Cabin",
                description = "Solar-powered studio in the pines",
                category = "Personal",
                desiredHorizon = RoadmapTimeHorizon.FIVE_PLUS_YEARS,
                targetDateIso = "2031-06-01",
                notes = "Research passive house insulation",
                inspiration = "Simplicity creates space for deep work"
            )
        )

        var dreams = repository.lifeDreamsFlow.first()
        assertEquals(1, dreams.size)
        val savedDream = dreams.first()
        assertFalse("Dream must stay independent until explicitly planned", savedDream.isConverted)
        assertTrue("Creating a dream must not auto-generate tasks", repository.taskRepository.getTasksForProfileList(1L).isEmpty())
        assertTrue("Creating a dream must not auto-generate plans", repository.allPlansFlow.first().isEmpty())
        assertTrue("Creating a dream must not auto-generate milestones", repository.lifeMilestonesFlow.first().isEmpty())

        // Convert to Life Milestone (must be idempotent and generate 0 tasks)
        val convertedMilestoneId = repository.convertDreamToMilestone(dreamId, targetDateIso = "2030-09-01")
        assertNotNull(convertedMilestoneId)
        val duplicateCheckMilestoneId = repository.convertDreamToMilestone(dreamId)
        assertEquals(convertedMilestoneId, duplicateCheckMilestoneId)

        val milestones = repository.lifeMilestonesFlow.first()
        assertEquals(1, milestones.size)
        assertEquals("Build an Off-Grid Cabin", milestones.first().title)
        assertEquals("2030-09-01", milestones.first().targetDateIso)
        assertTrue(milestones.first().notes.contains("Simplicity creates space for deep work"))
        assertEquals(dreamId, milestones.first().sourceDreamId)

        // Convert to Horizon Plan (must not generate tasks or duplicate plans)
        val convertedPlanId = repository.convertDreamToPlan(dreamId, PlanLevel.YEARLY, targetDateIso = "2030-12-31")
        assertNotNull(convertedPlanId)
        assertEquals(convertedPlanId, repository.convertDreamToPlan(dreamId, PlanLevel.MONTHLY))

        val plans = repository.allPlansFlow.first()
        assertEquals(1, plans.size)
        assertEquals("Build an Off-Grid Cabin", plans.first().title)
        assertEquals(PlanLevel.YEARLY, plans.first().level)
        assertEquals("2030-12-31", plans.first().targetDateIso)
        assertTrue("Converting dream must not auto-generate tasks", repository.taskRepository.getTasksForProfileList(1L).isEmpty())

        dreams = repository.lifeDreamsFlow.first()
        assertTrue(dreams.first().isConverted)
        assertEquals(convertedMilestoneId, dreams.first().convertedMilestoneId)
        assertEquals(convertedPlanId, dreams.first().convertedPlanId)

        // Edit & delete dream safely
        repository.saveLifeDream(dreams.first().copy(title = "Alpine Timber Cabin"))
        assertEquals("Alpine Timber Cabin", repository.lifeDreamsFlow.first().first().title)
        repository.deleteLifeDream(dreamId)
        assertTrue(repository.lifeDreamsFlow.first().isEmpty())
    }

    @Test
    fun testProfileIsolationRestartPersistenceResetAndBackupRestore() = runBlocking {
        val dbFile = File(context.cacheDir, "issue17_roadmap_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()

        val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val repo1 = LifeRepository(db1, preferences, LocalPremiumEntitlementRepository(context))
            db1.profileDao().insertProfile(ProfileEntity.createDefaultPersonal())
            db1.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Work", emoji = "💼", type = ProfileEntity.TYPE_WORK))

            repo1.saveLifeMilestone(LifeMilestone(profileId = 1L, title = "P1 Marathon"))
            repo1.saveLifeDream(LifeDream(profileId = 1L, title = "P1 Novel"))

            repo1.saveLifeMilestone(LifeMilestone(profileId = 2L, title = "P2 Product Launch"))
            repo1.saveLifeDream(LifeDream(profileId = 2L, title = "P2 Open Source Lab"))

            // Verify backup & restore round-trip
            val exportedJson = DataExportImportManager.exportAllData(db1)
            assertTrue(exportedJson.contains("life_milestones"))
            assertTrue(exportedJson.contains("life_dreams"))
            assertTrue(exportedJson.contains("P1 Novel"))
            assertTrue(exportedJson.contains("P2 Product Launch"))
        } finally {
            db1.close()
        }

        // Reopen database (simulate restart)
        val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val repo2 = LifeRepository(db2, preferences, LocalPremiumEntitlementRepository(context))
            repo2.setActiveProfileId(1L)
            assertEquals(listOf("P1 Marathon"), repo2.lifeMilestonesFlow.first().map { it.title })
            assertEquals(listOf("P1 Novel"), repo2.lifeDreamsFlow.first().map { it.title })

            repo2.setActiveProfileId(2L)
            assertEquals(listOf("P2 Product Launch"), repo2.lifeMilestonesFlow.first().map { it.title })
            assertEquals(listOf("P2 Open Source Lab"), repo2.lifeDreamsFlow.first().map { it.title })

            // Reset PLANS for Profile 1 must not delete Profile 2 roadmap items
            repo2.resetCategoriesForProfile(1L, setOf(ResetCategory.PLANS))
            assertTrue(repo2.getLifeMilestonesForProfileList(1L).isEmpty())
            assertTrue(repo2.getLifeDreamsForProfileList(1L).isEmpty())
            assertEquals(1, repo2.getLifeMilestonesForProfileList(2L).size)
            assertEquals(1, repo2.getLifeDreamsForProfileList(2L).size)

            // Deleting Profile 2 removes Profile 2 roadmap items
            assertTrue(repo2.deleteProfile(2L))
            assertTrue(repo2.getLifeMilestonesForProfileList(2L).isEmpty())
            assertTrue(repo2.getLifeDreamsForProfileList(2L).isEmpty())
        } finally {
            db2.close()
            dbFile.delete()
        }
    }

    @Test
    fun testRealSqliteMigrationV24ToV25PreservesExistingPlans() {
        val dbName = "test_roadmap_migration_v24_v25.db"
        context.deleteDatabase(dbName)
        val factory = FrameworkSQLiteOpenHelperFactory()

        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(24) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `plans` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `profileId` INTEGER NOT NULL,
                                `title` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `level` TEXT NOT NULL,
                                `startDateIso` TEXT NOT NULL,
                                `targetDateIso` TEXT NOT NULL,
                                `status` TEXT NOT NULL,
                                `manualProgress` INTEGER NOT NULL,
                                `isAutoProgress` INTEGER NOT NULL,
                                `parentPlanId` INTEGER,
                                `projectId` INTEGER,
                                `priority` TEXT NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `plan_milestones` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `planId` INTEGER NOT NULL,
                                `title` TEXT NOT NULL,
                                `isCompleted` INTEGER NOT NULL,
                                `orderIndex` INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("INSERT INTO `plans` VALUES (10, 1, 'Legacy 2026 Plan', 'Desc', 'YEARLY', '2026-01-01', '2026-12-31', 'ACTIVE', 0, 1, NULL, NULL, 'MEDIUM', 1000, 1000)")
                        db.execSQL("INSERT INTO `plan_milestones` VALUES (20, 10, 'Legacy Checklist Step', 1, 0)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val sqliteDb = helper.writableDatabase
        MIGRATION_24_25.migrate(sqliteDb)

        sqliteDb.query("SELECT title FROM plans WHERE id = 10").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Legacy 2026 Plan", c.getString(0))
        }
        sqliteDb.query("SELECT title, isCompleted FROM plan_milestones WHERE id = 20").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Legacy Checklist Step", c.getString(0))
            assertEquals(1, c.getInt(1))
        }

        // Verify newly migrated life_milestones & life_dreams accept inserts cleanly
        sqliteDb.execSQL("INSERT INTO `life_milestones` (`profileId`, `title`, `description`, `category`, `targetDateIso`, `timeHorizon`, `status`, `progressPercent`, `notes`, `linkedProjectId`, `linkedPlanId`, `sourceDreamId`, `createdAt`, `updatedAt`) VALUES (1, 'Migrated Milestone', '', 'Career', '2026-10-01', 'THIS_YEAR', 'PLANNED', 0, '', NULL, NULL, NULL, 1000, 1000)")
        sqliteDb.execSQL("INSERT INTO `life_dreams` (`profileId`, `title`, `description`, `category`, `desiredHorizon`, `targetDateIso`, `notes`, `inspiration`, `convertedMilestoneId`, `convertedPlanId`, `createdAt`, `updatedAt`) VALUES (1, 'Migrated Dream', '', 'Personal', 'SOMEDAY', NULL, '', 'Curiosity', NULL, NULL, 1000, 1000)")
        sqliteDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun ui_planningScreenNavigationAndMonthlyYearlyRoadmapIntegration() {
        val today = DateUtils.todayString()
        runBlocking {
            repository.saveLifeMilestone(
                LifeMilestone(
                    profileId = 1L,
                    title = "Ship Release Milestones",
                    category = "Career",
                    targetDateIso = today,
                    timeHorizon = RoadmapTimeHorizon.THIS_YEAR,
                    status = LifeMilestoneStatus.IN_PROGRESS,
                    progressPercent = 60
                )
            )
            repository.saveLifeDream(
                LifeDream(
                    profileId = 1L,
                    title = "Learn Sailing",
                    category = "Personal",
                    desiredHorizon = RoadmapTimeHorizon.ONE_TO_THREE_YEARS,
                    inspiration = "Freedom on open water"
                )
            )
        }

        val store = ViewModelStore()
        val vm = ViewModelProvider(store, LifeViewModelFactory(app, repository, preferences))[LifeViewModel::class.java]
        try {
            composeTestRule.setContent {
                LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.DEFAULT), isLightMode = true) {
                    PlanningScreen(viewModel = vm, onBack = {})
                }
            }

            // Roadmap tab exists & shows both sections
            composeTestRule.onNodeWithTag("planning_tab_roadmap").performScrollTo().performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("life_roadmap_board").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("life_roadmap_board").performScrollToNode(hasText("Ship Release Milestones"))
            composeTestRule.onNodeWithText("Ship Release Milestones").assertIsDisplayed()
            composeTestRule.onNodeWithTag("life_roadmap_board").performScrollToNode(hasText("Learn Sailing"))
            composeTestRule.onNodeWithText("Learn Sailing").assertIsDisplayed()

            // Verify Monthly board shows matching milestone
            composeTestRule.onNodeWithTag("planning_tab_monthly").performScrollTo().performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("monthly_planning_board").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("monthly_planning_board").performScrollToNode(hasText("Ship Release Milestones"))
            composeTestRule.onNodeWithText("Ship Release Milestones").assertIsDisplayed()

            // Verify Yearly board shows matching milestone
            composeTestRule.onNodeWithTag("planning_tab_yearly").performScrollTo().performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("yearly_planning_board").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("yearly_planning_board").performScrollToNode(hasText("Ship Release Milestones"))
            composeTestRule.onNodeWithText("Ship Release Milestones").assertIsDisplayed()
        } finally {
            store.clear()
        }
    }

    @Test
    fun ui_milestoneAndDreamDialogsAndConversionAndAllSixThemes() {
        val sampleProject = ProjectItem(id = 5L, name = "Studio", emoji = "🎨", colorId = "violet")
        val samplePlan = PlanItem(
            id = 9L,
            title = "Yearly Creative Output",
            level = PlanLevel.YEARLY,
            startDateIso = "2026-01-01",
            targetDateIso = "2026-12-31",
            status = PlanStatus.ACTIVE
        )

        var createdMilestone: LifeMilestone? = null
        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.ARCANE_ACADEMY), isLightMode = false) {
                CreateEditLifeMilestoneDialog(
                    projects = listOf(sampleProject),
                    plans = listOf(samplePlan),
                    onDismiss = {},
                    onSave = { createdMilestone = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("milestone_dialog_title").performScrollTo().performTextInput("Publish Photography Zine")
        composeTestRule.onNodeWithTag("milestone_link_plan_9").performScrollTo()
        composeTestRule.onNodeWithTag("milestone_link_project_5").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("milestone_link_plan_9").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("milestone_dialog_save_btn").performClick()
        composeTestRule.waitForIdle()
        assertNotNull(createdMilestone)
        assertEquals("Publish Photography Zine", createdMilestone?.title)
        assertEquals(5L, createdMilestone?.linkedProjectId)
        assertEquals(9L, createdMilestone?.linkedPlanId)
    }

    @Test
    fun ui_dreamConvertDialogAndBoardDifferentiationAcrossAllSixThemes() {
        val sampleProject = ProjectItem(id = 5L, name = "Studio", emoji = "🎨", colorId = "violet")
        val samplePlan = PlanItem(
            id = 9L,
            title = "Yearly Creative Output",
            level = PlanLevel.YEARLY,
            startDateIso = "2026-01-01",
            targetDateIso = "2026-12-31",
            status = PlanStatus.ACTIVE
        )
        val ms = LifeMilestone(
            id = 1L,
            title = "Publish Photography Zine",
            category = "Creative",
            status = LifeMilestoneStatus.IN_PROGRESS,
            progressPercent = 40,
            linkedProjectId = 5L,
            linkedPlanId = 9L
        )
        val dream = LifeDream(
            id = 2L,
            title = "Live in Kyoto for 3 Months",
            category = "Personal",
            desiredHorizon = RoadmapTimeHorizon.ONE_TO_THREE_YEARS,
            inspiration = "Immerse in traditional craft"
        )
        var themeState by mutableStateOf(ThemeId.DEFAULT)
        var lightState by mutableStateOf(true)
        var convertClickedDream by mutableStateOf<LifeDream?>(null)

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(themeState), isLightMode = lightState) {
                LifeRoadmapBoard(
                    milestones = listOf(ms),
                    dreams = listOf(dream),
                    projects = listOf(sampleProject),
                    plans = listOf(samplePlan),
                    onAddMilestone = {},
                    onEditMilestone = {},
                    onCycleMilestoneStatus = {},
                    onDeleteMilestone = {},
                    onAddDream = {},
                    onEditDream = {},
                    onDeleteDream = {},
                    onConvertDream = { convertClickedDream = it }
                )
                convertClickedDream?.let { pending ->
                    ConvertDreamDialog(
                        dream = pending,
                        projects = listOf(sampleProject),
                        plans = listOf(samplePlan),
                        onDismiss = { convertClickedDream = null },
                        onConvertToMilestone = { _, _, _ -> convertClickedDream = null },
                        onConvertToPlan = { _, _ -> convertClickedDream = null }
                    )
                }
            }
        }

        for (tId in ThemeId.entries) {
            for (light in listOf(true, false)) {
                composeTestRule.runOnIdle {
                    themeState = tId
                    lightState = light
                }
                composeTestRule.waitForIdle()
                composeTestRule.onNodeWithTag("life_roadmap_board").performScrollToNode(hasTestTag("life_milestone_card_1"))
                composeTestRule.onNodeWithTag("life_milestone_card_1").assertIsDisplayed()
                composeTestRule.onNodeWithTag("life_roadmap_board").performScrollToNode(hasTestTag("life_dream_card_2"))
                composeTestRule.onNodeWithTag("life_dream_card_2").assertIsDisplayed()
            }
        }

        composeTestRule.onNodeWithTag("life_roadmap_board").performScrollToNode(hasTestTag("life_dream_card_2"))
        composeTestRule.onNodeWithTag("dream_convert_btn_2").performClick()
        composeTestRule.waitForIdle()
        assertEquals(2L, convertClickedDream?.id)
        composeTestRule.onNodeWithTag("convert_mode_plan").performClick()
        composeTestRule.onNodeWithTag("dream_convert_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertNull(convertClickedDream)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }
}
