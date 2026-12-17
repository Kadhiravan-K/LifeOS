package com.example.ui.screens.projects

import android.content.Context
import android.media.AudioManager
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.DataExportImportManager
import com.example.data.local.AppDatabase
import com.example.data.local.MIGRATION_22_23
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.model.ColorOrderingMode
import com.example.domain.model.ProjectItem
import com.example.ui.feedback.FeedbackSoundType
import com.example.ui.feedback.ProjectSoundCatalog
import com.example.ui.feedback.ProjectSoundPlaybackResult
import com.example.ui.feedback.TaskCompletionFeedbackManager
import com.example.ui.navigation.NavigationItem
import com.example.ui.navigation.NavigationStateManager
import com.example.ui.navigation.ProjectFooterNavigationBar
import com.example.ui.navigation.QuickAddMenuSheet
import com.example.ui.screens.settings.SettingsSubpage
import com.example.ui.theme.engine.LifeOSThemeProvider
import com.example.ui.theme.engine.ThemeId
import com.example.ui.theme.engine.ThemeRegistry
import com.example.ui.viewmodel.LifeViewModel
import com.example.ui.viewmodel.LifeViewModelFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File

/**
 * Issue 09 Verification Suite:
 * - Project sound selection UI, preview playback before selection, No Sound option, edit restoration,
 *   zero playback on recomposition, mute/volume/missing-asset/debounce safety, restart persistence,
 *   MIGRATION_22_23, and backup/restore round-trip.
 * - Redesigned Footer Project Navigation bar (Settings, Organization, Project Manager, + New Project),
 *   selected/unselected states across 6 themes, and removal of standalone legacy quick_add_action_project.
 */
@RunWith(RobolectricTestRunner::class)
class ProjectSoundAndFooterNavigationUnitTest {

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
        shadowOf(Looper.getMainLooper()).idle()
        val dsDir = File(context.filesDir, "datastore")
        if (dsDir.exists()) dsDir.deleteRecursively()
    }

    @Test
    fun `project sound persists and restores on restart and backup`() = runBlocking {
        val dbName = "ps_restart.db"
        context.deleteDatabase(dbName)

        val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val repo1 = LifeRepository(db1, preferences)
        repo1.ensureDefaultPersonalProfileExists()

        val pBellId = repo1.insertProject(
            ProjectItem(name = "Study Physics", colorId = "blue", emoji = "⚛️", soundEffect = FeedbackSoundType.BELL.name)
        )
        val pNoneId = repo1.insertProject(
            ProjectItem(name = "Silent Chore", colorId = "green", emoji = "🧹", soundEffect = ProjectSoundCatalog.NO_SOUND_KEY)
        )
        val pDefaultId = repo1.insertProject(
            ProjectItem(name = "Default Project", colorId = "orange", emoji = "📁", soundEffect = null)
        )

        val backupJson = DataExportImportManager.exportAllData(db1)
        db1.close()

        // Reopen DB (simulating process restart)
        val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            val repo2 = LifeRepository(db2, preferences)
            val restoredBell = repo2.getProjectById(pBellId)!!
            val restoredNone = repo2.getProjectById(pNoneId)!!
            val restoredDefault = repo2.getProjectById(pDefaultId)!!

            assertEquals(FeedbackSoundType.BELL.name, restoredBell.soundEffect)
            assertEquals(ProjectSoundCatalog.NO_SOUND_KEY, restoredNone.soundEffect)
            assertNull(restoredDefault.soundEffect)

            // Edit only pBellId to HARP; verify pNoneId remains NONE
            repo2.updateProject(restoredBell.copy(soundEffect = FeedbackSoundType.HARP.name))
            assertEquals(FeedbackSoundType.HARP.name, repo2.getProjectById(pBellId)?.soundEffect)
            assertEquals(ProjectSoundCatalog.NO_SOUND_KEY, repo2.getProjectById(pNoneId)?.soundEffect)
        } finally {
            db2.close()
            context.deleteDatabase(dbName)
        }

        // Verify backup/restore preserves soundEffect
        val restoredBackupDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val res = DataExportImportManager.restoreData(restoredBackupDb, backupJson, context)
            assertTrue(res is DataExportImportManager.RestoreResult.Success)
            assertEquals(FeedbackSoundType.BELL.name, restoredBackupDb.projectDao().getProjectById(pBellId)?.soundEffect)
            assertEquals(ProjectSoundCatalog.NO_SOUND_KEY, restoredBackupDb.projectDao().getProjectById(pNoneId)?.soundEffect)
            assertNull(restoredBackupDb.projectDao().getProjectById(pDefaultId)?.soundEffect)
        } finally {
            restoredBackupDb.close()
        }
    }

    @Test
    fun `migration 22 to 23 preserves projects and adds nullable soundEffect column`() {
        val dbName = "test_migration_22_23.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(22) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `projects` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `profileId` INTEGER NOT NULL,
                                `name` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `colorId` TEXT NOT NULL,
                                `emoji` TEXT NOT NULL,
                                `isFavorite` INTEGER NOT NULL,
                                `isArchived` INTEGER NOT NULL,
                                `orderIndex` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("INSERT INTO `projects` (`id`, `profileId`, `name`, `description`, `colorId`, `emoji`, `isFavorite`, `isArchived`, `orderIndex`, `createdAt`, `updatedAt`) VALUES (7, 1, 'Legacy Project', '', 'blue', '📁', 0, 0, 0, 100, 100)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )

        val sqlDb = helper.writableDatabase
        MIGRATION_22_23.migrate(sqlDb)

        val cursor = sqlDb.query("SELECT id, name, soundEffect FROM projects WHERE id = 7")
        assertTrue(cursor.moveToFirst())
        assertEquals("Legacy Project", cursor.getString(1))
        assertTrue(cursor.isNull(2))
        cursor.close()
        sqlDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `project sound playback respects device mute missing assets no sound and debounce`() {
        val manager = TaskCompletionFeedbackManager.getInstance(context)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        // Ensure normal mode + non-zero stream volume first
        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 5, 0)
        audioManager.setStreamVolume(AudioManager.STREAM_SYSTEM, 5, 0)
        audioManager.setStreamVolume(AudioManager.STREAM_RING, 5, 0)
        manager.simulatedMissingAssets = emptySet()

        // 1. Silent options never play
        assertEquals(ProjectSoundPlaybackResult.SILENT_CONFIGURED, manager.playProjectSound(null, debounceMs = 0L))
        assertEquals(ProjectSoundPlaybackResult.SILENT_CONFIGURED, manager.playProjectSound(ProjectSoundCatalog.NO_SOUND_KEY, debounceMs = 0L))

        // 2. Unrecognized / missing asset returns ASSET_MISSING gracefully
        assertEquals(ProjectSoundPlaybackResult.ASSET_MISSING, manager.playProjectSound("UNKNOWN_SOUND_KEY", debounceMs = 0L))
        manager.simulatedMissingAssets = setOf(FeedbackSoundType.BELL)
        assertEquals(ProjectSoundPlaybackResult.ASSET_MISSING, manager.playProjectSound(FeedbackSoundType.BELL.name, debounceMs = 0L))
        manager.simulatedMissingAssets = emptySet()

        // 3. Muted device / 0 volume blocks playback
        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
        assertEquals(ProjectSoundPlaybackResult.MUTED_BY_DEVICE, manager.playProjectSound(FeedbackSoundType.HARP.name, debounceMs = 0L))

        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        audioManager.setStreamVolume(AudioManager.STREAM_SYSTEM, 0, 0)
        audioManager.setStreamVolume(AudioManager.STREAM_RING, 0, 0)
        assertEquals(ProjectSoundPlaybackResult.MUTED_BY_DEVICE, manager.playProjectSound(FeedbackSoundType.HARP.name, debounceMs = 0L))

        // 4. Normal playback & debounce prevention
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 8, 0)
        assertEquals(ProjectSoundPlaybackResult.PLAYED, manager.playProjectSound(FeedbackSoundType.HARP.name, debounceMs = 0L))
        assertEquals(ProjectSoundPlaybackResult.DEBOUNCED, manager.playProjectSound(FeedbackSoundType.HARP.name, debounceMs = 5_000L))
    }

    @Test
    fun `resolveProjectCompletionFeedback honors per project sound and silent override`() {
        val store = androidx.lifecycle.ViewModelStore()
        val factory = LifeViewModelFactory(ApplicationProvider.getApplicationContext(), repository, preferences)
        val viewModel = androidx.lifecycle.ViewModelProvider(store, factory)[LifeViewModel::class.java]
        try {
            val bellProject = ProjectItem(id = 1, name = "Music", soundEffect = FeedbackSoundType.BELL.name)
            val silentProject = ProjectItem(id = 2, name = "Focus", soundEffect = ProjectSoundCatalog.NO_SOUND_KEY)
            val unconfiguredProject = ProjectItem(id = 3, name = "Default", soundEffect = null)

            val (bellPlay, bellType) = viewModel.resolveProjectCompletionFeedback(true, FeedbackSoundType.TASK, bellProject, allDone = true)
            assertTrue(bellPlay)
            assertEquals(FeedbackSoundType.BELL, bellType)

            val (silentPlay, _) = viewModel.resolveProjectCompletionFeedback(true, FeedbackSoundType.TASK, silentProject, allDone = true)
            assertEquals(false, silentPlay)

            val (defaultPlay, defaultType) = viewModel.resolveProjectCompletionFeedback(true, FeedbackSoundType.POP, unconfiguredProject, allDone = false)
            assertTrue(defaultPlay)
            assertEquals(FeedbackSoundType.POP, defaultType)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `edit project bottom sheet previews without auto play on recomposition and saves sound`() {
        val previewed = mutableListOf<String?>()
        var savedName = ""
        var savedSound: String? = "UNSET"
        val tick = mutableStateOf(0)

        composeTestRule.setContent {
            val _recompose = tick.value // trigger recomposition
            EditProjectBottomSheet(
                project = ProjectItem(id = 10, name = "Writing", soundEffect = FeedbackSoundType.BELL.name),
                colorOrderingMode = ColorOrderingMode.AUTO,
                colorUsageCounts = emptyMap(),
                colorCustomOrder = emptyList(),
                onSave = { n, _, _, _, _, s ->
                    savedName = n
                    savedSound = s
                },
                onPreviewSound = { key -> previewed.add(key) },
                onColorUsed = {},
                onModeChanged = {},
                onSaveCustomOrder = {},
                onResetCustomOrder = {},
                onDismiss = {}
            )
        }

        // Force multiple recompositions — no automatic playback allowed
        tick.value = 1
        tick.value = 2
        composeTestRule.waitForIdle()
        assertEquals(0, previewed.size)

        // Preview HARP before selecting
        composeTestRule.onNodeWithTag("project_sound_preview_HARP").performScrollTo().performClick()
        assertEquals(listOf("HARP"), previewed)

        // Select No Sound -> no preview sound fired
        composeTestRule.onNodeWithTag("project_sound_option_NONE").performScrollTo().performClick()
        assertEquals(1, previewed.size)

        // Now select RETRO & save
        composeTestRule.onNodeWithTag("project_sound_option_RETRO").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_project_btn").performClick()
        assertEquals("Writing", savedName)
        assertEquals("RETRO", savedSound)
    }

    @Test
    fun `footer project navigation replaces standalone new project button across all states`() {
        val navManager = NavigationStateManager(NavigationItem.HOME)
        var openedSettings = 0
        var openedOrg = 0
        var openedManager = 0
        var openedAddProject = 0

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.COSMIC_EXPLORER)) {
                QuickAddMenuSheet(
                    onDismiss = {},
                    onAddTask = {},
                    onAddHabit = {},
                    onAddReminder = {},
                    onAddProject = { openedAddProject++ },
                    onAddMedication = {},
                    onOpenSettings = {
                        openedSettings++
                        navManager.navigateToSettingsSubpage(SettingsSubpage.HUB)
                    },
                    onOpenOrganization = {
                        openedOrg++
                        navManager.navigateToSettingsSubpage(SettingsSubpage.ORGANIZATION)
                    },
                    onOpenProjectManager = {
                        openedManager++
                        navManager.navigateToSettingsSubpage(SettingsSubpage.PROJECTS_LABELS)
                    },
                    currentDestination = navManager.currentDestination,
                    currentSettingsSubpage = navManager.currentSettingsSubpage
                )
            }
        }

        // Legacy standalone New Project row must not exist
        composeTestRule.onAllNodesWithTag("quick_add_action_project").assertCountEquals(0)

        // All 4 new footer navigation items must be visible & >= 48dp accessible touch height
        composeTestRule.onNodeWithTag("project_footer_navigation_bar").performScrollTo().assertIsDisplayed()
        listOf(
            "footer_project_nav_settings",
            "footer_project_nav_organization",
            "footer_project_nav_manager",
            "footer_project_nav_add"
        ).forEach { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }

        // Initial unselected states when on HOME
        composeTestRule.onNodeWithTag("footer_project_nav_settings").assertIsNotSelected()
        composeTestRule.onNodeWithTag("footer_project_nav_organization").assertIsNotSelected()
        composeTestRule.onNodeWithTag("footer_project_nav_manager").assertIsNotSelected()

        // Tap Organization -> selects Organization & sets SettingsSubpage.ORGANIZATION
        composeTestRule.onNodeWithTag("footer_project_nav_organization").performClick()
        assertEquals(1, openedOrg)
        assertEquals(NavigationItem.SETTINGS, navManager.currentDestination)
        assertEquals(SettingsSubpage.ORGANIZATION, navManager.requestedSettingsSubpage)
        composeTestRule.onNodeWithTag("footer_project_nav_organization").assertIsSelected()
        composeTestRule.onNodeWithTag("footer_project_nav_settings").assertIsNotSelected()

        // Tap Project Manager -> selects Project Manager & sets SettingsSubpage.PROJECTS_LABELS
        composeTestRule.onNodeWithTag("footer_project_nav_manager").performClick()
        assertEquals(1, openedManager)
        assertEquals(SettingsSubpage.PROJECTS_LABELS, navManager.requestedSettingsSubpage)
        composeTestRule.onNodeWithTag("footer_project_nav_manager").assertIsSelected()

        // Tap Settings -> resets to HUB
        composeTestRule.onNodeWithTag("footer_project_nav_settings").performClick()
        assertEquals(1, openedSettings)
        assertEquals(SettingsSubpage.HUB, navManager.requestedSettingsSubpage)
        composeTestRule.onNodeWithTag("footer_project_nav_settings").assertIsSelected()

        // Tap + (New Project) -> opens New Project flow
        composeTestRule.onNodeWithTag("footer_project_nav_add").performClick()
        assertEquals(1, openedAddProject)
    }

    @Test
    fun `footer project navigation renders cleanly across all six themes`() {
        val currentTheme = mutableStateOf(ThemeId.ARCANE_ACADEMY)
        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(currentTheme.value)) {
                ProjectFooterNavigationBar(
                    currentDestination = NavigationItem.SETTINGS,
                    currentSettingsSubpage = SettingsSubpage.PROJECTS_LABELS,
                    onOpenSettings = {},
                    onOpenOrganization = {},
                    onOpenProjectManager = {},
                    onAddProject = {}
                )
            }
        }

        ThemeId.entries.forEach { themeId ->
            currentTheme.value = themeId
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
            composeTestRule.onNodeWithText("Organization").assertIsDisplayed()
            composeTestRule.onNodeWithContentDescription("Project Manager").assertIsDisplayed()
            composeTestRule.onNodeWithContentDescription("New Project").assertIsDisplayed()
            composeTestRule.onNodeWithTag("footer_project_nav_manager").assertIsSelected()
        }
    }
}
