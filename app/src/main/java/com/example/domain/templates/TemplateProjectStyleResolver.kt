package com.example.domain.templates

import com.example.domain.model.SemanticLabelColorEngine
import com.example.domain.model.TodoistColor
import com.example.domain.model.TodoistColorPalette
import com.example.ui.feedback.ProjectSoundCatalog
import com.example.ui.feedback.ProjectSoundOption
import kotlin.math.abs

/**
 * Deterministic resolver for template accent colors, project palette colors, emojis,
 * and built-in offline project sound effects.
 *
 * Ensures every template project receives a valid [TodoistColorPalette] color ID and
 * appropriate sound configuration (including [ProjectSoundCatalog.NO_SOUND_KEY]) instead of
 * defaulting identically to "blue" / null.
 */
object TemplateProjectStyleResolver {

    private val validColorIds: Set<String> = TodoistColorPalette.allColors.map { it.id }.toSet()

    private val legacyAliasMap: Map<String, String> = mapOf(
        "amber" to "yellow",
        "purple" to "grape",
        "indigo" to "violet",
        "cyan" to "teal",
        "pink" to "magenta",
        "emerald" to "green",
        "slate" to "charcoal"
    )

    private val distinctProjectColorPool: List<String> = listOf(
        "yellow",
        "orange",
        "blue",
        "grape",
        "green",
        "teal",
        "violet",
        "berry_red",
        "olive_green",
        "sky_blue",
        "magenta",
        "salmon",
        "mint_green",
        "red",
        "lavender",
        "lime_green"
    )

    private val distinctAudibleSoundKeys: List<String> = ProjectSoundCatalog.options
        .filter { it.key != ProjectSoundCatalog.NO_SOUND_KEY }
        .map { it.key }

    private val silentProjectTokens: Set<String> = setOf(
        "sleep", "quiet", "silent", "rest", "nap", "meditation", "mindfulness", "zen"
    )

    private val categoryAccentColors: Map<TemplateCategory, String> = mapOf(
        TemplateCategory.DAILY_ROUTINE to "yellow",
        TemplateCategory.MORNING_ROUTINE to "orange",
        TemplateCategory.EVENING_ROUTINE to "lavender",
        TemplateCategory.PRODUCTIVITY to "blue",
        TemplateCategory.STUDY_LEARNING to "teal",
        TemplateCategory.FITNESS to "lime_green",
        TemplateCategory.HEALTH_HYDRATION to "green",
        TemplateCategory.HABIT_BUILDING to "mint_green",
        TemplateCategory.WEEKLY_PLANNING to "sky_blue",
        TemplateCategory.PERSONAL_DEV to "grape",
        TemplateCategory.CHALLENGE_75 to "red",
        TemplateCategory.BUCKET_LIST to "magenta",
        TemplateCategory.COUPLES_GOALS to "berry_red",
        TemplateCategory.TRAVEL_CHECKLIST to "violet",
        TemplateCategory.EVENT_PLANNING to "salmon",
        TemplateCategory.STARTUP_LAUNCH to "olive_green"
    )

    /**
     * Explicit accent overrides for templates that share a [TemplateCategory] so neighboring
     * cards inside the Browse Templates dialog remain visually distinct.
     */
    private val templateIdAccentOverrides: Map<String, String> = mapOf(
        "template_master_daily_flow" to "yellow",
        "template_high_perf_morning" to "orange",
        "template_deep_sleep_winddown" to "lavender",
        "template_deep_work_focus" to "blue",
        "template_student_exam_prep" to "teal",
        "template_fitness_movement" to "lime_green",
        "template_health_hydration" to "green",
        "template_habit_stack_builder" to "mint_green",
        "template_weekly_planner_reset" to "sky_blue",
        "template_mindful_clarity" to "grape",
        "template_75_day_challenge" to "red",
        "template_bucket_list" to "magenta",
        "template_couples_goals" to "berry_red",
        "template_trip_packing" to "violet",
        "template_marriage_planning" to "salmon",
        "template_startup_setup" to "olive_green",
        "template_quick_hydration_tracker" to "light_blue",
        "template_dev_test" to "charcoal"
    )

    /**
     * Validates a color ID against [TodoistColorPalette], mapping known legacy aliases cleanly
     * and deriving a deterministic non-monotone fallback from [fallbackSeed] if invalid.
     */
    fun normalizeValidColorId(colorId: String?, fallbackSeed: String = "project"): String {
        val cleaned = colorId?.trim()?.lowercase().orEmpty()
        if (cleaned in validColorIds) return cleaned
        legacyAliasMap[cleaned]?.let { return it }

        val seed = SemanticLabelColorEngine.normalize(fallbackSeed).ifEmpty { "project" }
        val index = abs(seed.hashCode()) % distinctProjectColorPool.size
        return distinctProjectColorPool[index]
    }

    /**
     * Normalizes a project sound key against [ProjectSoundCatalog], preserving `"NONE"` when
     * explicitly chosen or appropriate for quiet/sleep projects.
     */
    fun normalizeSoundEffect(soundEffect: String?, projectName: String = ""): String {
        val cleaned = soundEffect?.trim().orEmpty()
        if (cleaned.equals(ProjectSoundCatalog.NO_SOUND_KEY, ignoreCase = true)) {
            return ProjectSoundCatalog.NO_SOUND_KEY
        }
        val matched = ProjectSoundCatalog.options.find { it.key.equals(cleaned, ignoreCase = true) }
        if (matched != null) return matched.key

        val tokens = SemanticLabelColorEngine.tokenize(projectName).toSet()
        if (tokens.any { it in silentProjectTokens }) {
            return ProjectSoundCatalog.NO_SOUND_KEY
        }
        if (tokens.any { it in setOf("work", "office", "code", "dev", "qa", "startup") }) return "TASK"
        if (tokens.any { it in setOf("health", "water", "hydrate", "fitness", "gym") }) return "WATER"
        if (tokens.any { it in setOf("learn", "study", "book", "exam", "research") }) return "MILESTONE"
        if (tokens.any { it in setOf("habit", "routine", "daily", "morning") }) return "HABIT"
        if (tokens.any { it in setOf("home", "chore", "clean", "errand") }) return "POP"
        if (tokens.any { it in setOf("travel", "trip", "flight", "adventure", "goal") }) return "SUCCESS"
        if (tokens.any { it in setOf("personal", "family", "journal", "mindful", "art") }) return "HARP"

        val seed = SemanticLabelColorEngine.normalize(projectName).ifEmpty { "project" }
        val index = abs(seed.hashCode()) % distinctAudibleSoundKeys.size
        return distinctAudibleSoundKeys[index]
    }

    /**
     * Resolves a complete [TemplateProjectDef] for a project referenced during template installation.
     */
    fun resolveProjectDef(
        projectName: String,
        declaredProjects: List<TemplateProjectDef> = emptyList()
    ): TemplateProjectDef {
        val trimmed = projectName.trim()
        val declared = declaredProjects.find { it.name.trim().equals(trimmed, ignoreCase = true) }
            ?: StandardProjects.ALL.find { it.name.trim().equals(trimmed, ignoreCase = true) }

        if (declared != null) {
            return declared.copy(
                colorId = normalizeValidColorId(declared.colorId, declared.name),
                soundEffect = normalizeSoundEffect(declared.soundEffect, declared.name)
            )
        }

        val resolvedColor = normalizeValidColorId(SemanticLabelColorEngine.resolveColorId(trimmed), trimmed)
        val resolvedSound = normalizeSoundEffect(null, trimmed)
        val resolvedEmoji = inferEmojiForProjectName(trimmed)
        return TemplateProjectDef(
            name = trimmed.ifEmpty { "General" },
            emoji = resolvedEmoji,
            colorId = resolvedColor,
            description = "",
            soundEffect = resolvedSound
        )
    }

    /**
     * Resolves a distinct, deterministic [TodoistColor] accent for a [LifeTemplate].
     */
    fun resolveTemplateAccentColor(template: LifeTemplate): TodoistColor {
        val explicit = template.accentColorId?.takeIf { it in validColorIds }
        val mapped = templateIdAccentOverrides[template.id]
        val categoryColor = categoryAccentColors[template.category]
        val chosenId = explicit
            ?: mapped
            ?: categoryColor
            ?: template.projects.firstOrNull()?.colorId
            ?: "blue"
        return TodoistColorPalette.getColorById(normalizeValidColorId(chosenId, template.id))
    }

    /**
     * Resolves a distinct, deterministic [TodoistColor] accent for a [TemplateBundle].
     */
    fun resolveBundleAccentColor(bundle: TemplateBundle): TodoistColor {
        val explicit = bundle.accentColorId?.takeIf { it in validColorIds }
        if (explicit != null) {
            return TodoistColorPalette.getColorById(explicit)
        }
        val primaryTemplate = bundle.templateIds.firstNotNullOfOrNull { TemplateCatalog.getTemplateById(it) }
        if (primaryTemplate != null) {
            return resolveTemplateAccentColor(primaryTemplate)
        }
        val fallbackId = normalizeValidColorId(null, bundle.id)
        return TodoistColorPalette.getColorById(fallbackId)
    }

    /**
     * Resolves a [ProjectSoundOption] for any [TemplateProjectDef] (honoring silent `"NONE"`).
     */
    fun resolveProjectSoundOption(project: TemplateProjectDef): ProjectSoundOption {
        val normalizedKey = normalizeSoundEffect(project.soundEffect, project.name)
        return ProjectSoundCatalog.resolveOption(normalizedKey)
    }

    private fun inferEmojiForProjectName(name: String): String {
        val tokens = SemanticLabelColorEngine.tokenize(name).toSet()
        return when {
            tokens.any { it in setOf("health", "fitness", "gym", "workout") } -> "🏃"
            tokens.any { it in setOf("work", "office", "startup", "dev", "qa") } -> "💼"
            tokens.any { it in setOf("learn", "study", "school", "book") } -> "📚"
            tokens.any { it in setOf("home", "clean", "chore") } -> "🏠"
            tokens.any { it in setOf("travel", "trip", "flight") } -> "✈️"
            tokens.any { it in setOf("sleep", "rest", "quiet") } -> "🌙"
            tokens.any { it in setOf("finance", "budget", "money", "tax") } -> "💰"
            tokens.any { it in setOf("art", "design", "creative", "music") } -> "🎨"
            else -> "📁"
        }
    }
}
