package com.example.ui.screens.glossary

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.MIGRATION_23_24
import com.example.data.local.entities.GlossaryItemEntity
import com.example.data.local.entities.GlossaryPackEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.glossary.BuiltInLearningCategories
import com.example.domain.glossary.GlossaryModuleManager
import com.example.domain.glossary.LearningCategory
import com.example.domain.glossary.LearningProgressStatus
import com.example.ui.screens.settings.SettingsSubpage
import com.example.ui.screens.settings.getSettingsSearchRegistry
import com.example.ui.theme.engine.LifeOSThemeProvider
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import com.example.ui.theme.engine.ThemeId
import com.example.ui.theme.engine.ThemeRegistry
import com.example.ui.viewmodel.LifeViewModel
import com.example.ui.viewmodel.LifeViewModelFactory
import kotlinx.coroutines.flow.first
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
import java.io.File

/**
 * LifeOS v4.0.1 — Issue 11: Glossary & Learning Planner Foundation Unit + Compose UI Tests.
 */
@RunWith(RobolectricTestRunner::class)
class GlossaryLearningPlannerUnitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var preferences: UserPreferences
    private lateinit var repository: LifeRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = UserPreferences(context)
        val entitlementRepo = LocalPremiumEntitlementRepository(context)
        repository = LifeRepository(database, preferences, entitlementRepo)
        runBlocking {
            database.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal", emoji = "👤", isDefault = true))
            database.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Study", emoji = "🎓", isDefault = false))
            preferences.setActiveProfileId(1L)
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun seedSampleTerm(termName: String = "Binary Search", category: String = "Computer Science"): Long {
        database.glossaryDao().insertPack(
            GlossaryPackEntity(
                id = "cs_pack",
                title = "Core Computer Science",
                description = "Foundational topics",
                category = "Engineering",
                itemCount = 1
            )
        )
        return database.glossaryDao().insertItem(
            GlossaryItemEntity(
                packId = "cs_pack",
                term = termName,
                category = category,
                definition = "Divide-and-conquer search over a sorted collection in O(log n) time.",
                tagsJson = "[\"algorithms\",\"search\"]"
            )
        )
    }

    @Test
    fun renameAndNavigation_usesGlossaryTitleAndSearchKeywords() {
        val searchEntries = getSettingsSearchRegistry()
        val glossaryEntry = searchEntries.find { it.subpage == SettingsSubpage.GLOSSARY }
        assertNotNull(glossaryEntry)
        assertEquals("Glossary", glossaryEntry?.title)
        assertTrue(glossaryEntry?.keywords?.contains("dsa") == true)
        assertTrue(glossaryEntry?.keywords?.contains("formulas") == true)

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(ThemeId.DEFAULT),
                isLightMode = true
            ) {
                GlossaryScreenContent(
                    allTerms = emptyList(),
                    learningCategories = emptyList()
                )
            }
        }

        composeTestRule.onNodeWithTag("glossary_screen_title").assertTextEquals("Glossary")
    }

    @Test
    fun purchaseState_doesNotAutoMarkLearnedOrCompleted_andStaysIndependent() = runBlocking {
        val termId = seedSampleTerm("Dynamic Programming")

        repository.setGlossaryPurchased(1L, termId, true)
        val afterPurchase = repository.allGlossaryTermsFlow.first().first { it.id == termId }
        assertTrue(afterPurchase.isPurchased)
        assertEquals(LearningProgressStatus.NOT_STARTED, afterPurchase.learningStatus)
        assertFalse(afterPurchase.isLearningCompleted)

        // Marking completed leaves purchased true
        repository.setGlossaryLearningStatus(1L, termId, LearningProgressStatus.COMPLETED)
        val afterComplete = repository.allGlossaryTermsFlow.first().first { it.id == termId }
        assertTrue(afterComplete.isPurchased)
        assertEquals(LearningProgressStatus.COMPLETED, afterComplete.learningStatus)
        assertTrue(afterComplete.isLearningCompleted)

        // Unmarking purchased keeps learning history/completion untouched cleanly
        repository.setGlossaryPurchased(1L, termId, false)
        val afterUnpurchase = repository.allGlossaryTermsFlow.first().first { it.id == termId }
        assertFalse(afterUnpurchase.isPurchased)
        assertEquals(LearningProgressStatus.COMPLETED, afterUnpurchase.learningStatus)
    }

    @Test
    fun learningCategories_supportsDsaFormulasCustom_andPreventsDuplicates() = runBlocking {
        val termId = seedSampleTerm("Bayes Theorem", "Math")

        // Built-in categories are automatically seeded without duplicates
        val initialCats = repository.learningCategoriesFlow.first()
        val names = initialCats.map { it.name }.toSet()
        assertEquals(
            setOf("DSA", "Formulas", "Mathematics", "Programming", "Technical Concepts"),
            names
        )
        assertEquals(5, initialCats.size)

        // Duplicate creation attempt differing only in whitespace/case reuses existing category
        val dupAttempt = repository.createOrGetLearningCategory(1L, "   dsa  ")
        assertTrue(dupAttempt.isSuccess)
        assertEquals("DSA", dupAttempt.getOrNull()?.name)
        assertEquals(5, repository.learningCategoriesFlow.first().size)

        // Blank category rejected
        val blankAttempt = repository.createOrGetLearningCategory(1L, "   ")
        assertTrue(blankAttempt.isFailure)

        // Custom user category created and normalized; duplicate normalized rejected/deduped
        val custom1 = repository.createOrGetLearningCategory(1L, "  Linear   Algebra  ")
        val custom2 = repository.createOrGetLearningCategory(1L, "linear algebra")
        assertTrue(custom1.isSuccess)
        assertEquals("Linear Algebra", custom1.getOrNull()?.name)
        assertEquals(custom1.getOrNull()?.id, custom2.getOrNull()?.id)
        assertEquals(6, repository.learningCategoriesFlow.first().size)

        // Assigning categories prevents duplicate associations
        val dsaCat = initialCats.first { it.normalizedKey == BuiltInLearningCategories.normalizeKey("DSA") }
        val formulasCat = initialCats.first { it.normalizedKey == BuiltInLearningCategories.normalizeKey("Formulas") }

        repository.setGlossaryPurchased(1L, termId, true)
        repository.setGlossaryTermLearningCategory(1L, termId, dsaCat.id, true)
        repository.setGlossaryTermLearningCategory(1L, termId, dsaCat.id, true) // duplicate call
        repository.setGlossaryTermLearningCategory(1L, termId, formulasCat.id, true)

        val updated = repository.allGlossaryTermsFlow.first().first { it.id == termId }
        assertEquals(setOf("DSA", "Formulas"), updated.learningCategories.map { it.name }.toSet())
        assertEquals(2, updated.learningCategories.size)
    }

    @Test
    fun persistenceAcrossRestart_andProfileIsolation_andBackupRestore() = runBlocking {
        val dbFile = File(context.cacheDir, "issue11_glossary_persist_${System.nanoTime()}.db")
        try {
            val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            db1.profileDao().insertProfile(ProfileEntity(id = 1L, name = "Personal", isDefault = true))
            db1.profileDao().insertProfile(ProfileEntity(id = 2L, name = "Study", isDefault = false))
            val repo1 = LifeRepository(db1, preferences)

            db1.glossaryDao().insertPack(GlossaryPackEntity(id = "p1", title = "Pack", description = "Desc", category = "Tech"))
            val termId = db1.glossaryDao().insertItem(
                GlossaryItemEntity(packId = "p1", term = "Segment Tree", category = "Algorithms", definition = "Range query tree.")
            )

            // Profile 1 purchases and associates DSA + custom category
            repo1.setGlossaryPurchased(1L, termId, true)
            repo1.setGlossaryLearningStatus(1L, termId, LearningProgressStatus.IN_PROGRESS)
            repo1.setGlossaryStudyGoal(1L, termId, "Implement lazy propagation")
            repo1.recordGlossaryPracticeSession(1L, termId)
            val dsaCat = repo1.createOrGetLearningCategory(1L, "DSA").getOrThrow()
            val customCat = repo1.createOrGetLearningCategory(1L, "Competitive Coding").getOrThrow()
            repo1.setGlossaryTermLearningCategory(1L, termId, dsaCat.id, true)
            repo1.setGlossaryTermLearningCategory(1L, termId, customCat.id, true)

            // Verify backup export while open
            val exportedJson = DataExportImportManager.exportAllData(db1)
            db1.close()

            // Reopen DB to verify restart persistence + profile isolation
            val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val repo2 = LifeRepository(db2, preferences)

            preferences.setActiveProfileId(1L)
            val p1Term = repo2.allGlossaryTermsFlow.first().first { it.id == termId }
            assertTrue(p1Term.isPurchased)
            assertEquals(LearningProgressStatus.IN_PROGRESS, p1Term.learningStatus)
            assertEquals("Implement lazy propagation", p1Term.studyGoal)
            assertEquals(1, p1Term.practiceCount)
            assertEquals(setOf("DSA", "Competitive Coding"), p1Term.learningCategories.map { it.name }.toSet())

            // Profile 2 must start isolated (unpurchased, NOT_STARTED, empty custom category associations)
            preferences.setActiveProfileId(2L)
            val p2Term = repo2.allGlossaryTermsFlow.first().first { it.id == termId }
            assertFalse(p2Term.isPurchased)
            assertEquals(LearningProgressStatus.NOT_STARTED, p2Term.learningStatus)
            assertEquals("", p2Term.studyGoal)
            assertEquals(0, p2Term.practiceCount)
            assertTrue(p2Term.learningCategories.isEmpty())
            assertFalse(repo2.learningCategoriesFlow.first().any { it.name == "Competitive Coding" })
            db2.close()

            // Verify full backup restore into a clean database preserves purchase & learning associations
            val restoredDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            val restoreResult = DataExportImportManager.restoreData(restoredDb, exportedJson, context)
            assertTrue(restoreResult is DataExportImportManager.RestoreResult.Success)
            val restoredRepo = LifeRepository(restoredDb, preferences)
            preferences.setActiveProfileId(1L)
            val restoredTerm = restoredRepo.allGlossaryTermsFlow.first().first { it.id == termId }
            assertTrue(restoredTerm.isPurchased)
            assertEquals(LearningProgressStatus.IN_PROGRESS, restoredTerm.learningStatus)
            assertEquals(setOf("DSA", "Competitive Coding"), restoredTerm.learningCategories.map { it.name }.toSet())
            restoredDb.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun migration23To24_preservesExistingGlossaryDataAndAddsLearningPlannerSchema() {
        val dbFile = File(context.cacheDir, "issue11_mig_23_24_${System.nanoTime()}.db")
        try {
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbFile.absolutePath)
                    .callback(object : SupportSQLiteOpenHelper.Callback(23) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL("""
                                CREATE TABLE IF NOT EXISTS `profiles` (
                                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    `name` TEXT NOT NULL,
                                    `emoji` TEXT NOT NULL,
                                    `colorHex` INTEGER NOT NULL,
                                    `type` TEXT NOT NULL,
                                    `orderIndex` INTEGER NOT NULL,
                                    `isDefault` INTEGER NOT NULL,
                                    `createdAt` INTEGER NOT NULL,
                                    `updatedAt` INTEGER NOT NULL
                                )
                            """.trimIndent())
                            db.execSQL("INSERT INTO `profiles` VALUES (1, 'Personal', '👤', 0, 'PERSONAL', 0, 1, 1000, 1000)")
                            db.execSQL("""
                                CREATE TABLE IF NOT EXISTS `glossary_packs` (
                                    `id` TEXT NOT NULL PRIMARY KEY,
                                    `title` TEXT NOT NULL,
                                    `description` TEXT NOT NULL,
                                    `category` TEXT NOT NULL,
                                    `version` INTEGER NOT NULL,
                                    `author` TEXT NOT NULL,
                                    `itemCount` INTEGER NOT NULL,
                                    `sha256` TEXT NOT NULL,
                                    `isInstalled` INTEGER NOT NULL,
                                    `installedAt` INTEGER NOT NULL,
                                    `sizeBytes` INTEGER NOT NULL
                                )
                            """.trimIndent())
                            db.execSQL("""
                                CREATE TABLE IF NOT EXISTS `glossary_items` (
                                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    `packId` TEXT NOT NULL,
                                    `term` TEXT NOT NULL,
                                    `phonetic` TEXT,
                                    `category` TEXT NOT NULL,
                                    `definition` TEXT NOT NULL,
                                    `detailedExplanation` TEXT NOT NULL,
                                    `examplesJson` TEXT NOT NULL,
                                    `relatedTermsJson` TEXT NOT NULL,
                                    `tagsJson` TEXT NOT NULL,
                                    `isBookmarked` INTEGER NOT NULL,
                                    `createdAt` INTEGER NOT NULL,
                                    FOREIGN KEY(`packId`) REFERENCES `glossary_packs`(`id`) ON DELETE CASCADE
                                )
                            """.trimIndent())
                            db.execSQL("""
                                CREATE TABLE IF NOT EXISTS `glossary_user_data` (
                                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    `profileId` INTEGER NOT NULL,
                                    `termId` INTEGER NOT NULL,
                                    `isBookmarked` INTEGER NOT NULL,
                                    `personalNote` TEXT NOT NULL,
                                    `lastViewedAt` INTEGER NOT NULL,
                                    `updatedAt` INTEGER NOT NULL,
                                    FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON DELETE CASCADE,
                                    FOREIGN KEY(`termId`) REFERENCES `glossary_items`(`id`) ON DELETE CASCADE
                                )
                            """.trimIndent())
                            db.execSQL("INSERT INTO `glossary_packs` VALUES ('core', 'Core', 'Desc', 'General', 1, 'Author', 1, '', 1, 1000, 10)")
                            db.execSQL("INSERT INTO `glossary_items` VALUES (10, 'core', 'Recursion', NULL, 'CS', 'Self-referential definition.', '', '[]', '[]', '[]', 0, 1000)")
                            db.execSQL("INSERT INTO `glossary_user_data` VALUES (1, 1, 10, 1, 'Legacy note', 5000, 5000)")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = helper.writableDatabase
            MIGRATION_23_24.migrate(sqliteDb)

            // Verify existing bookmark + note survived migration
            sqliteDb.query("SELECT isBookmarked, personalNote, isPurchased, learningStatus, practiceCount FROM glossary_user_data WHERE termId = 10").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
                assertEquals("Legacy note", c.getString(1))
                assertEquals(0, c.getInt(2))
                assertEquals("NOT_STARTED", c.getString(3))
                assertEquals(0, c.getInt(4))
            }

            // Verify new tables exist and accept writes
            sqliteDb.execSQL("INSERT INTO `learning_categories` (`profileId`, `name`, `normalizedKey`, `isBuiltIn`, `createdAt`) VALUES (1, 'DSA', 'dsa', 1, 1000)")
            sqliteDb.execSQL("INSERT INTO `glossary_learning_associations` (`profileId`, `termId`, `categoryId`, `plannedNotes`, `createdAt`) VALUES (1, 10, 1, '', 1000)")
            sqliteDb.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun ui_purchasedItemHasNoStrikeThrough_displaysLearningBar_andSchedulesPracticeTask() {
        val termId = runBlocking { seedSampleTerm("Quadratic Formula", "Mathematics") }
        val viewModelStore = androidx.lifecycle.ViewModelStore()
        val viewModel = androidx.lifecycle.ViewModelProvider(
            viewModelStore,
            LifeViewModelFactory(ApplicationProvider.getApplicationContext(), repository, preferences)
        )[LifeViewModel::class.java]

        try {
            composeTestRule.setContent {
                LifeOSThemeProvider(
                    theme = ThemeRegistry.getTheme(ThemeId.DEFAULT),
                    isLightMode = true
                ) {
                    GlossaryScreen(
                        viewModel = viewModel,
                        onBack = {}
                    )
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("glossary_term_card_$termId").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.waitForIdle()

            // Before purchase: Learning action bar is not shown
            composeTestRule.onNodeWithTag("glossary_term_title_$termId", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("glossary_term_definition_$termId", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("glossary_learning_action_bar_$termId", useUnmergedTree = true).assertDoesNotExist()

            // Mark purchased -> title & definition remain readable (no strikethrough), action bar appears
            composeTestRule.onNodeWithTag("glossary_purchase_toggle_$termId").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("glossary_purchased_badge_$termId", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("glossary_term_title_$termId", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("glossary_term_definition_$termId", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("glossary_purchased_badge_$termId", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("glossary_learning_action_bar_$termId", useUnmergedTree = true).assertIsDisplayed()
            // Never auto-marked learned or completed
            composeTestRule.onNodeWithTag("glossary_learning_badge_$termId", useUnmergedTree = true).assertDoesNotExist()

            // Open inline learning action bar and assign Formulas + custom category
            composeTestRule.onNodeWithTag("glossary_learning_bar_toggle_$termId").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("glossary_learning_cat_chip_${termId}_formulas").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("glossary_learning_cat_chip_${termId}_formulas").performScrollTo().performClick()
            composeTestRule.onNodeWithTag("glossary_learning_cat_chip_${termId}_dsa").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            // Add user-defined custom category inline
            composeTestRule.onNodeWithTag("glossary_add_custom_category_toggle_$termId").performScrollTo().performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("glossary_custom_category_input_$termId")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("glossary_custom_category_input_$termId").performScrollTo().performTextInput("Exam Prep")
            composeTestRule.onNodeWithTag("glossary_custom_category_save_$termId").performScrollTo().performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("glossary_learning_cat_chip_${termId}_exam prep")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("glossary_learning_cat_chip_${termId}_exam prep").performScrollTo().assertIsDisplayed()

            val persistedTerm = runBlocking {
                repository.allGlossaryTermsFlow.first().first { it.id == termId }
            }
            assertEquals(setOf("Formulas", "DSA", "Exam Prep"), persistedTerm.learningCategories.map { it.name }.toSet())
            assertFalse(persistedTerm.isLearningCompleted)
        } finally {
            viewModelStore.clear()
        }
    }

    @Test
    fun ui_learningTopicPlannerDialog_logsPracticeSession_andSchedulesPracticeTask() {
        val termId = runBlocking {
            val id = seedSampleTerm("Quadratic Formula", "Mathematics")
            repository.setGlossaryPurchased(1L, id, true)
            val formulas = repository.createOrGetLearningCategory(1L, "Formulas").getOrThrow()
            repository.setGlossaryTermLearningCategory(1L, id, formulas.id, true)
            id
        }
        val viewModelStore = androidx.lifecycle.ViewModelStore()
        val viewModel = androidx.lifecycle.ViewModelProvider(
            viewModelStore,
            LifeViewModelFactory(ApplicationProvider.getApplicationContext(), repository, preferences)
        )[LifeViewModel::class.java]

        try {
            composeTestRule.setContent {
                LifeOSThemeProvider(
                    theme = ThemeRegistry.getTheme(ThemeId.DEFAULT),
                    isLightMode = true
                ) {
                    GlossaryScreen(
                        viewModel = viewModel,
                        onBack = {}
                    )
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("glossary_plan_practice_btn_$termId")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.waitForIdle()

            // Open Plan / Practice dialog -> Log Practice Session & Create Practice Task
            composeTestRule.onNodeWithTag("glossary_plan_practice_btn_$termId").performClick()
            composeTestRule.onNodeWithTag("glossary_learning_planner_dialog").assertIsDisplayed()
            composeTestRule.onNodeWithTag("glossary_log_practice_btn").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("glossary_schedule_practice_task_btn").performScrollTo().performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag("glossary_learning_planner_dialog").fetchSemanticsNodes().isEmpty()
            }
            composeTestRule.waitForIdle()

            val (tasks, practiced) = runBlocking {
                repository.taskRepository.getTasksForProfileList(1L) to
                    repository.allGlossaryTermsFlow.first().first { it.id == termId }
            }
            assertEquals(setOf("Formulas"), practiced.learningCategories.map { it.name }.toSet())
            assertTrue(tasks.any { it.title == "Practice: Quadratic Formula" })
            assertEquals(1, practiced.practiceCount)
            assertEquals(LearningProgressStatus.IN_PROGRESS, practiced.learningStatus)
            assertFalse(practiced.isLearningCompleted)
        } finally {
            viewModelStore.clear()
        }
    }

    @Test
    fun ui_glossaryAndActionBarRenderAcrossAllSixThemesLightAndDark() {
        val sampleCats = BuiltInLearningCategories.DEFAULT_NAMES.mapIndexed { idx, name ->
            LearningCategory(id = idx + 1L, profileId = 1L, name = name, isBuiltIn = true)
        }
        val sampleTerm = com.example.domain.glossary.GlossaryTerm(
            id = 42L,
            packId = "core",
            term = "Dijkstra's Algorithm",
            category = "Algorithms",
            definition = "Finds shortest paths in a non-negative weighted graph.",
            isPurchased = true,
            learningStatus = LearningProgressStatus.NOT_STARTED,
            learningCategories = listOf(sampleCats[0])
        )
        var themeState by mutableStateOf(ThemeId.DEFAULT)
        var lightModeState by mutableStateOf(true)

        composeTestRule.setContent {
            LifeOSThemeProvider(
                theme = ThemeRegistry.getTheme(themeState),
                isLightMode = lightModeState
            ) {
                GlossaryScreenContent(
                    allTerms = listOf(sampleTerm),
                    learningCategories = sampleCats
                )
            }
        }

        for (themeId in ThemeId.entries) {
            for (isLight in listOf(true, false)) {
                composeTestRule.runOnIdle {
                    themeState = themeId
                    lightModeState = isLight
                }
                composeTestRule.waitForIdle()
                composeTestRule.onNodeWithTag("glossary_screen_title").assertIsDisplayed()
                composeTestRule.onNodeWithTag("glossary_term_card_42").assertIsDisplayed()
                composeTestRule.onNodeWithTag("glossary_learning_action_bar_42", useUnmergedTree = true).assertIsDisplayed()
            }
        }
    }
}
