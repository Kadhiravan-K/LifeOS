package com.example.domain.templates

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.model.ColorOrderingMode
import com.example.domain.model.LabelItem
import com.example.domain.model.SemanticLabelCategory
import com.example.domain.model.SemanticLabelColorEngine
import com.example.domain.model.TaskPriority
import com.example.domain.model.TodoistColorPalette
import com.example.ui.feedback.ProjectSoundCatalog
import com.example.ui.screens.labels.EditLabelBottomSheet
import com.example.ui.screens.templates.TemplateBrowserDialog
import com.example.ui.screens.templates.TemplatePreviewDialog
import com.example.ui.theme.engine.LifeOSThemeProvider
import com.example.ui.theme.engine.ThemeId
import com.example.ui.theme.engine.ThemeRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Issue 10 Verification Suite:
 * - Distinct valid template project colors & template card/bundle accents (eliminating invalid color fallbacks to "blue")
 * - Distinct project sound effects & explicit "NONE" silent option without unexpected auto-playback
 * - Deterministic word-boundary SemanticLabelColorEngine categories, normalization & unknown fallback
 * - Manual color override preservation, existing project/label compatibility, restart persistence & profile isolation
 * - Six-theme Light & Dark readability & contrast in Browse Templates & Preview dialogs
 */
@RunWith(RobolectricTestRunner::class)
class TemplateColorsSoundsSemanticLabelsUnitTest {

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
    }

    @Test
    fun `standard projects use valid distinct TodoistColorPalette colors and distinct sounds`() {
        val validPaletteIds = TodoistColorPalette.allColors.map { it.id }.toSet()
        val standardColors = StandardProjects.ALL.map { it.colorId }
        val standardSounds = StandardProjects.ALL.mapNotNull { it.soundEffect }

        // Every StandardProject colorId must exist verbatim in TodoistColorPalette (no invalid amber/purple/indigo)
        StandardProjects.ALL.forEach { proj ->
            assertTrue(
                "Project '${proj.name}' has invalid colorId '${proj.colorId}'",
                proj.colorId in validPaletteIds
            )
            assertNotNull("Project '${proj.name}' must define a soundEffect", proj.soundEffect)
            assertTrue(
                "Project '${proj.name}' sound '${proj.soundEffect}' must exist in ProjectSoundCatalog",
                ProjectSoundCatalog.options.any { it.key == proj.soundEffect }
            )
        }

        // All 7 StandardProjects have mutually distinct colors and mutually distinct sound effects
        assertEquals(StandardProjects.ALL.size, standardColors.toSet().size)
        assertEquals(StandardProjects.ALL.size, standardSounds.toSet().size)

        // Quiet evening sleep project demonstrates explicit silent NO_SOUND_KEY
        assertEquals(ProjectSoundCatalog.NO_SOUND_KEY, StandardProjects.SLEEP_REST.soundEffect)
        assertTrue(StandardProjects.SLEEP_REST.colorId in validPaletteIds)
    }

    @Test
    fun `template and bundle accent colors are distinct and deterministic across evaluations`() {
        val templateColors = TemplateCatalog.allTemplates.map {
            TemplateProjectStyleResolver.resolveTemplateAccentColor(it).id
        }
        val bundleColors = TemplateCatalog.allBundles.map {
            TemplateProjectStyleResolver.resolveBundleAccentColor(it).id
        }

        // Templates use rich palette variety (>= 10 distinct colors across catalog, never collapsing to 1 color)
        assertTrue(
            "Expected >= 10 distinct template accent colors, got ${templateColors.toSet().size}",
            templateColors.toSet().size >= 10
        )
        assertTrue(
            "Expected >= 8 distinct bundle accent colors, got ${bundleColors.toSet().size}",
            bundleColors.toSet().size >= 8
        )

        // Re-evaluating produces identical deterministic IDs
        val secondPass = TemplateCatalog.allTemplates.map {
            TemplateProjectStyleResolver.resolveTemplateAccentColor(it).id
        }
        assertEquals(templateColors, secondPass)

        // Legacy invalid color names map to coherent palette colors instead of "blue"
        assertEquals("yellow", TemplateProjectStyleResolver.normalizeValidColorId("amber", "habits"))
        assertEquals("grape", TemplateProjectStyleResolver.normalizeValidColorId("purple", "personal"))
        assertEquals("violet", TemplateProjectStyleResolver.normalizeValidColorId("indigo", "travel"))
    }

    @Test
    fun `semantic label engine covers all categories deterministically without category conflicts`() {
        val sampleByCategory = mapOf(
            SemanticLabelCategory.URGENT_PRIORITY to listOf("Urgent", "  #ASAP ", "high-priority", "P1"),
            SemanticLabelCategory.FINANCE to listOf("Finance", "tax return", "budget", "Mobile Recharge"),
            SemanticLabelCategory.HEALTH_FITNESS to listOf("Health", "Gym Workout", "medication", "Hydration"),
            SemanticLabelCategory.WORK_PROFESSIONAL to listOf("Work", "Deep Work", "Client Meeting", "QA Testing"),
            SemanticLabelCategory.LEARNING_EDUCATION to listOf("Study", "University Exam", "Reading", "Research"),
            SemanticLabelCategory.PLANNING_ADMIN to listOf("Weekly Review", "Errands", "Groceries", "Passport"),
            SemanticLabelCategory.CREATIVE to listOf("Creative", "UI Design", "Guitar Practice", "Writing"),
            SemanticLabelCategory.PERSONAL to listOf("Personal", "Family", "Date Night", "Travel")
        )

        // Every named category has its own distinct colorId
        val namedColors = SemanticLabelCategory.entries
            .filter { it != SemanticLabelCategory.OTHER }
            .map { it.colorId }
        assertEquals(namedColors.size, namedColors.toSet().size)

        // Every fallback colorId is disjoint from named category colors and valid in TodoistColorPalette
        val validIds = TodoistColorPalette.allColors.map { it.id }.toSet()
        SemanticLabelColorEngine.FALLBACK_COLOR_IDS.forEach { fallbackId ->
            assertTrue(fallbackId in validIds)
            assertFalse(fallbackId in namedColors)
        }

        // Verify expected category & stable color mapping for every label example
        sampleByCategory.forEach { (expectedCategory, inputs) ->
            inputs.forEach { label ->
                assertEquals(
                    "Unexpected category for '$label'",
                    expectedCategory,
                    SemanticLabelColorEngine.resolveCategory(label)
                )
                assertEquals(
                    "Unexpected colorId for '$label'",
                    expectedCategory.colorId,
                    SemanticLabelColorEngine.resolveColorId(label)
                )
            }
        }
    }

    @Test
    fun `semantic label normalization and word boundary rules reject ambiguous substrings`() {
        // Case, leading symbols, punctuation & whitespace normalization produce identical results
        val variants = listOf("urgent", "  URGENT  ", "#Urgent", "  #urgent!! ")
        val resolvedColors = variants.map { SemanticLabelColorEngine.resolveColorId(it) }.toSet()
        assertEquals(setOf(SemanticLabelCategory.URGENT_PRIORITY.colorId), resolvedColors)

        // Substring traps must NOT match unrelated semantic categories
        assertEquals(SemanticLabelCategory.OTHER, SemanticLabelColorEngine.resolveCategory("start")) // not "art"
        assertEquals(SemanticLabelCategory.OTHER, SemanticLabelColorEngine.resolveCategory("smart")) // not "art"
        assertEquals(SemanticLabelCategory.OTHER, SemanticLabelColorEngine.resolveCategory("heart")) // not "art"
        assertEquals(SemanticLabelCategory.OTHER, SemanticLabelColorEngine.resolveCategory("infinite")) // not finance
        assertEquals(SemanticLabelCategory.OTHER, SemanticLabelColorEngine.resolveCategory("billboard")) // not "bill"

        // Unknown labels use a deterministic valid fallback color across invocations
        val unknownA1 = SemanticLabelColorEngine.resolveColorId("Quantum Widgetry")
        val unknownA2 = SemanticLabelColorEngine.resolveColorId("  quantum   widgetry  ")
        assertEquals(unknownA1, unknownA2)
        assertTrue(unknownA1 in SemanticLabelColorEngine.FALLBACK_COLOR_IDS)

        // Blank input safely maps to a valid palette color
        val emptyColor = SemanticLabelColorEngine.resolveColorId("   ")
        assertTrue(TodoistColorPalette.allColors.any { it.id == emptyColor })
    }

    @Test
    fun `installTemplate persists project colors, sounds, semantic labels, and preserves existing data`() = runBlocking {
        repository.ensureDefaultPersonalProfileExists()

        // Create pre-existing customized project & customized label that overlap template names
        val customOfficeId = repository.insertProject(
            com.example.domain.model.ProjectItem(
                name = "Office",
                description = "Custom executive office setup",
                colorId = "magenta",
                emoji = "🏢",
                soundEffect = "BELL"
            )
        )
        val customWorkLabelId = repository.insertLabel(
            LabelItem(name = "Deep Work", colorId = "charcoal")
        )

        // Install custom template exercising:
        // - explicit existing project (should NOT overwrite magenta/BELL)
        // - SLEEP_REST project (should persist "lavender" + "NONE")
        // - auto-created project from taskDef.projectName ("Personal Finance") not in template.projects
        // - multiple semantic label categories + unknown label
        val customTemplate = LifeTemplate(
            id = "test_issue_10_template",
            title = "Issue 10 Verification Template",
            description = "Tests distinct project colors, silent project sound, and semantic labels",
            category = TemplateCategory.WEEKLY_PLANNING,
            emoji = "🧭",
            projects = listOf(StandardProjects.OFFICE, StandardProjects.SLEEP_REST),
            tasks = listOf(
                com.example.domain.templates.TemplateTaskDef(
                    title = "Audit quarterly budget",
                    category = "Finance",
                    priority = TaskPriority.HIGH,
                    projectName = "Personal Finance",
                    labels = listOf("Budget", "Urgent", "Deep Work", "CustomAlphaTag")
                )
            )
        )

        repository.installTemplate(customTemplate)

        val activeId = repository.getActiveProfileId()
        val projects = db.projectDao().getAllProjectsForProfileList(activeId)
        val labels = db.labelDao().getAllLabelsForProfileList(activeId)

        // Pre-existing user customizations are strictly preserved
        val existingOffice = projects.find { it.id == customOfficeId }!!
        assertEquals("magenta", existingOffice.colorId)
        assertEquals("BELL", existingOffice.soundEffect)

        val existingLabel = labels.find { it.id == customWorkLabelId }!!
        assertEquals("charcoal", existingLabel.colorId)

        // Silent project preserves "lavender" & "NONE"
        val sleepProj = projects.find { it.name == "Sleep & Rest" }!!
        assertEquals("lavender", sleepProj.colorId)
        assertEquals(ProjectSoundCatalog.NO_SOUND_KEY, sleepProj.soundEffect)

        // Auto-created project gets semantic non-"blue" color & non-null sound
        val financeProj = projects.find { it.name == "Personal Finance" }!!
        assertEquals("olive_green", financeProj.colorId)
        assertNotNull(financeProj.soundEffect)

        // New template labels receive distinct semantic / deterministic fallback colors
        assertEquals("olive_green", labels.find { it.name == "Budget" }!!.colorId)
        assertEquals("red", labels.find { it.name == "Urgent" }!!.colorId)
        assertEquals(
            SemanticLabelColorEngine.resolveColorId("CustomAlphaTag"),
            labels.find { it.name == "CustomAlphaTag" }!!.colorId
        )

        // getOrCreateLabel also applies semantic label colors
        val fitnessLabel = repository.getOrCreateLabel(activeId, "Morning Workout")
        assertEquals("green", fitnessLabel.colorId)
    }

    @Test
    fun `persisted project and label styles survive restart per profile`() {
        val dbName = "i10_p.db"
        context.deleteDatabase(dbName)
        try {
            runBlocking {
                val diskDb1 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                    .allowMainThreadQueries()
                    .build()
                val repo1 = LifeRepository(diskDb1, preferences)
                repo1.ensureDefaultPersonalProfileExists()
                val profileAId = repo1.getActiveProfileId()
                val profileBId = repo1.createProfile(name = "Second Profile", emoji = "🧪")

                repo1.setActiveProfileId(profileAId)
                repo1.installTemplate(TemplateCatalog.getTemplateById("template_deep_sleep_winddown")!!)
                diskDb1.close()

                // Simulate app restart
                val diskDb2 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                    .allowMainThreadQueries()
                    .build()

                val profileAProjects = diskDb2.projectDao().getAllProjectsForProfileList(profileAId)
                val profileBProjects = diskDb2.projectDao().getAllProjectsForProfileList(profileBId)
                val profileALabels = diskDb2.labelDao().getAllLabelsForProfileList(profileAId)
                val profileBLabels = diskDb2.labelDao().getAllLabelsForProfileList(profileBId)

                // Profile A persisted distinct colors & sounds across restart
                val sleepProjA = profileAProjects.find { it.name == "Sleep & Rest" }
                val habitsProjA = profileAProjects.find { it.name == "Daily Habits" }
                assertNotNull(sleepProjA)
                assertNotNull(habitsProjA)
                assertEquals("lavender", sleepProjA!!.colorId)
                assertEquals(ProjectSoundCatalog.NO_SOUND_KEY, sleepProjA.soundEffect)
                assertEquals("yellow", habitsProjA!!.colorId)
                assertEquals("HABIT", habitsProjA.soundEffect)
                assertEquals("green", profileALabels.find { it.name.equals("sleep", ignoreCase = true) }?.colorId)
                assertEquals("orange", profileALabels.find { it.name.equals("planning", ignoreCase = true) }?.colorId)

                // Profile B remains isolated
                assertTrue(profileBProjects.none { it.name == "Sleep & Rest" })
                assertTrue(profileBLabels.none { it.name.equals("sleep", ignoreCase = true) })

                diskDb2.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `edit label dialog applies semantic auto color until user manually overrides`() {
        val savedResults = mutableListOf<Triple<String, String, Boolean>>()

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(ThemeId.DEFAULT)) {
                EditLabelBottomSheet(
                    label = null,
                    colorOrderingMode = ColorOrderingMode.AUTO,
                    colorUsageCounts = emptyMap(),
                    colorCustomOrder = emptyList(),
                    onColorUsed = {},
                    onModeChanged = {},
                    onSaveCustomOrder = {},
                    onResetCustomOrder = {},
                    onSave = { name, colorId, fav -> savedResults += Triple(name, colorId, fav) },
                    onDismiss = {}
                )
            }
        }

        // Typing semantic words dynamically selects matching semantic colors
        composeTestRule.onNodeWithTag("label_name_input").performTextInput("Tax Budget")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("label_color_row").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Olive green").assertIsDisplayed()

        // Pick a manual override color ("Magenta")
        composeTestRule.onNodeWithTag("label_color_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("color_picker_list")
            .performScrollToNode(hasTestTag("color_row_magenta"))
        composeTestRule.onNodeWithTag("color_row_magenta").performClick()
        composeTestRule.waitForIdle()

        // Editing name further must NOT overwrite the user's manual Magenta override
        composeTestRule.onNodeWithTag("label_name_input").performScrollTo().performTextInput(" Urgent")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("label_color_row").performScrollTo()
        composeTestRule.onNodeWithText("Magenta").assertIsDisplayed()

        composeTestRule.onNodeWithTag("save_label_btn").performClick()
        assertEquals(1, savedResults.size)
        assertEquals("magenta", savedResults.first().second)
    }

    @Test
    fun `browse templates and preview dialog render across all six themes without auto playing sound`() {
        val currentTheme = mutableStateOf(ThemeId.ARCANE_ACADEMY)
        val previewedSounds = mutableListOf<String>()

        composeTestRule.setContent {
            LifeOSThemeProvider(theme = ThemeRegistry.getTheme(currentTheme.value)) {
                TemplateBrowserDialog(
                    installedTemplateIds = emptySet(),
                    onInstallTemplate = { _, _, _, _ -> },
                    onDismiss = {},
                    onPreviewSound = { key -> previewedSounds += key }
                )
            }
        }

        // Verify all 6 themes render distinct templates cleanly with zero unprompted sound playback
        ThemeId.entries.forEach { themeId ->
            currentTheme.value = themeId
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("template_card_template_master_daily_flow").assertIsDisplayed()
            assertTrue("Sound must not auto-play when switching theme $themeId", previewedSounds.isEmpty())
        }

        // Scroll LazyColumn to Deep Sleep & Wind-Down and open preview
        composeTestRule.onNodeWithTag("template_individual_list")
            .performScrollToNode(hasTestTag("template_card_template_deep_sleep_winddown"))
        composeTestRule.onNodeWithTag("template_card_template_deep_sleep_winddown").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("template_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("template_preview_list")
            .performScrollToNode(hasTestTag("template_project_row_Sleep & Rest"))
        composeTestRule.onNodeWithTag("template_project_row_Sleep & Rest").assertIsDisplayed()
        composeTestRule.onNodeWithTag("template_preview_list")
            .performScrollToNode(hasTestTag("template_project_row_Daily Habits"))
        composeTestRule.onNodeWithTag("template_project_row_Daily Habits").assertIsDisplayed()

        // Still zero audio played upon opening preview
        assertTrue(previewedSounds.isEmpty())

        // Tapping explicit Preview button on Daily Habits triggers only its configured sound ("HABIT")
        composeTestRule.onNodeWithTag("template_project_sound_preview_Daily Habits").performClick()
        assertEquals(listOf("HABIT"), previewedSounds)
    }

    @Test
    fun `semantic contrast helper yields accessible foregrounds for dark and bright palette colors`() {
        val brightYellow = TodoistColorPalette.getColorById("yellow")
        val darkBlue = TodoistColorPalette.getColorById("blue")
        val deepCharcoal = TodoistColorPalette.getColorById("charcoal")

        assertEquals(0xFF111827, SemanticLabelColorEngine.contrastForegroundHex(brightYellow.colorLong))
        assertEquals(0xFFFFFFFF, SemanticLabelColorEngine.contrastForegroundHex(darkBlue.colorLong))
        assertEquals(0xFFFFFFFF, SemanticLabelColorEngine.contrastForegroundHex(deepCharcoal.colorLong))
    }
}
