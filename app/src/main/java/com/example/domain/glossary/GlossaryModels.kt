package com.example.domain.glossary

/**
 * Extensible learning progress state for a glossary topic, strictly independent of purchase state.
 */
enum class LearningProgressStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed");

    companion object {
        fun fromString(raw: String?): LearningProgressStatus {
            return entries.find { it.name.equals(raw, ignoreCase = true) } ?: NOT_STARTED
        }
    }
}

/**
 * Selectable category for organizing purchased glossary items in the Learning Planner foundation.
 */
data class LearningCategory(
    val id: Long = 0,
    val profileId: Long = 1,
    val name: String,
    val normalizedKey: String = BuiltInLearningCategories.normalizeKey(name),
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Association between a glossary term and a learning category for a specific profile.
 */
data class GlossaryLearningAssociation(
    val id: Long = 0,
    val profileId: Long = 1,
    val termId: Long,
    val categoryId: Long,
    val categoryName: String,
    val plannedNotes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Built-in Learning Planner categories supported by default and normalization utilities
 * preventing duplicate category entries across whitespace and casing differences.
 */
object BuiltInLearningCategories {
    val DEFAULT_NAMES: List<String> = listOf(
        "DSA",
        "Formulas",
        "Mathematics",
        "Programming",
        "Technical Concepts"
    )

    fun normalizeDisplayName(raw: String): String {
        return raw.trim().replace(Regex("\\s+"), " ")
    }

    fun normalizeKey(raw: String): String {
        return normalizeDisplayName(raw).lowercase()
    }
}

/**
 * Domain model representing a verified offline glossary term.
 */
data class GlossaryTerm(
    val id: Long = 0,
    val packId: String,
    val term: String,
    val phonetic: String? = null,
    val category: String,
    val definition: String,
    val detailedExplanation: String = "",
    val examples: List<String> = emptyList(),
    val relatedTerms: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val isBookmarked: Boolean = false,
    val personalNote: String = "",
    val lastViewedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    // Issue 11: Independent purchase & learning-planner states
    val isPurchased: Boolean = false,
    val purchasedAt: Long = 0L,
    val learningStatus: LearningProgressStatus = LearningProgressStatus.NOT_STARTED,
    val studyGoal: String = "",
    val practiceCount: Int = 0,
    val lastPracticedAt: Long = 0L,
    val learningCategories: List<LearningCategory> = emptyList()
) {
    val isLearningCompleted: Boolean
        get() = learningStatus == LearningProgressStatus.COMPLETED
}

/**
 * Domain model representing a knowledge pack module.
 */
data class GlossaryPack(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val version: Int = 1,
    val author: String = "LifeOS Community",
    val itemCount: Int = 0,
    val sha256: String = "",
    val isInstalled: Boolean = true,
    val installedAt: Long = System.currentTimeMillis(),
    val sizeBytes: Long = 0L
)

/**
 * Data-transfer structure for importing/exporting verified JSON content packs.
 */
data class GlossaryPackJson(
    val id: String,
    val title: String,
    val description: String = "",
    val category: String,
    val version: Int = 1,
    val author: String = "LifeOS Community",
    val terms: List<GlossaryTermJson> = emptyList()
)

data class GlossaryTermJson(
    val term: String,
    val phonetic: String? = null,
    val category: String,
    val definition: String,
    val detailedExplanation: String = "",
    val examples: List<String> = emptyList(),
    val relatedTerms: List<String> = emptyList(),
    val tags: List<String> = emptyList()
)
