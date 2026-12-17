package com.example.domain.model

import java.util.Locale
import kotlin.math.abs

/**
 * Semantic categories used for deterministic, word-meaning-based label color assignment.
 * Each named category owns a dedicated, non-overlapping color ID from [TodoistColorPalette].
 */
enum class SemanticLabelCategory(
    val displayName: String,
    val colorId: String
) {
    URGENT_PRIORITY("Urgent & Priority", "red"),
    FINANCE("Finance & Money", "olive_green"),
    HEALTH_FITNESS("Health & Fitness", "green"),
    WORK_PROFESSIONAL("Work & Professional", "blue"),
    LEARNING_EDUCATION("Learning & Education", "teal"),
    PLANNING_ADMIN("Planning & Administration", "orange"),
    CREATIVE("Creative & Media", "violet"),
    PERSONAL("Personal & Home", "berry_red"),
    OTHER("Other / Uncategorized", "grey")
}

/**
 * Deterministic, offline, word-boundary-aware engine that maps label names to valid
 * [TodoistColorPalette] color IDs based on semantic meaning, with zero random generation.
 *
 * Precedence order when multiple keywords appear in one label:
 * Urgent & Priority > Finance > Health & Fitness > Work & Professional >
 * Learning & Education > Planning & Administration > Creative > Personal > Fallback hash.
 */
object SemanticLabelColorEngine {

    private const val EMPTY_LABEL_COLOR_ID = "grey"

    /**
     * Fallback palette strictly disjoint from the 8 named category colors so unmatched labels
     * never impersonate semantic categories like Urgent ("red") or Finance ("olive_green").
     */
    val FALLBACK_COLOR_IDS: List<String> = listOf(
        "sky_blue",
        "grape",
        "magenta",
        "salmon",
        "mint_green",
        "charcoal",
        "taupe",
        "light_blue",
        "lavender",
        "lime_green",
        "yellow"
    )

    private data class CategoryRule(
        val category: SemanticLabelCategory,
        val phrases: Set<String> = emptySet(),
        val tokens: Set<String>
    )

    private val categoryRules: List<CategoryRule> = listOf(
        CategoryRule(
            category = SemanticLabelCategory.URGENT_PRIORITY,
            phrases = setOf("high priority", "top priority", "action required", "due today", "due soon"),
            tokens = setOf(
                "urgent", "priority", "asap", "critical", "emergency", "blocker",
                "deadline", "deadlines", "overdue", "important", "alert", "alerts",
                "crisis", "rush", "immediate", "immediately", "p1", "p2"
            )
        ),
        CategoryRule(
            category = SemanticLabelCategory.FINANCE,
            phrases = setOf("credit card", "bank account", "mobile recharge", "utility bill", "tax return"),
            tokens = setOf(
                "finance", "financial", "money", "budget", "budgeting", "tax", "taxes",
                "bill", "bills", "invoice", "invoices", "payment", "payments", "pay",
                "bank", "banking", "expense", "expenses", "income", "salary", "invest",
                "investing", "investment", "saving", "savings", "debt", "loan", "loans",
                "credit", "subscription", "subscriptions", "recharge", "purchase",
                "shopping", "buy", "refund", "receipt", "receipts", "accounting", "wealth"
            )
        ),
        CategoryRule(
            category = SemanticLabelCategory.HEALTH_FITNESS,
            phrases = setOf("mental health", "check up", "checkup", "morning walk", "deep sleep", "drink water"),
            tokens = setOf(
                "health", "healthy", "fitness", "fit", "workout", "workouts", "gym",
                "exercise", "exercises", "run", "running", "jog", "walk", "walking",
                "yoga", "stretch", "stretching", "cardio", "strength", "sleep", "rest",
                "water", "hydrate", "hydration", "nutrition", "diet", "meal", "meals",
                "medical", "doctor", "dentist", "clinic", "medication", "meds", "pill",
                "pills", "vitamin", "vitamins", "therapy", "wellness", "mindfulness",
                "meditation", "meditate", "breathe", "breathwork", "sunlight", "steps",
                "recovery"
            )
        ),
        CategoryRule(
            category = SemanticLabelCategory.WORK_PROFESSIONAL,
            phrases = setOf("deep work", "code review", "stand up", "standup", "product launch", "smoke test"),
            tokens = setOf(
                "work", "office", "job", "career", "business", "startup", "company",
                "meeting", "meetings", "client", "clients", "project", "projects",
                "deploy", "deployment", "release", "code", "coding", "dev", "developer",
                "qa", "testing", "test", "bug", "bugs", "feature", "sprint", "report",
                "reports", "presentation", "email", "emails", "call", "calls",
                "networking", "legal", "mvp", "marketing", "sales", "vendor", "vendors",
                "interview", "resume", "focus", "execution", "professional"
            )
        ),
        CategoryRule(
            category = SemanticLabelCategory.LEARNING_EDUCATION,
            phrases = setOf("study session", "online course", "book notes"),
            tokens = setOf(
                "learn", "learning", "study", "studying", "studies", "education", "edu",
                "school", "college", "university", "course", "courses", "class",
                "classes", "exam", "exams", "homework", "assignment", "assignments",
                "read", "reading", "book", "books", "research", "practice", "skill",
                "skills", "language", "tutorial", "tutorials", "lecture", "lectures",
                "notes", "flashcards", "degree", "revision", "quiz", "knowledge",
                "documentation", "docs"
            )
        ),
        CategoryRule(
            category = SemanticLabelCategory.PLANNING_ADMIN,
            phrases = setOf("weekly review", "monthly review", "daily review", "life admin", "to do"),
            tokens = setOf(
                "plan", "planning", "admin", "administration", "schedule", "scheduling",
                "calendar", "organize", "organizing", "organization", "review",
                "weekly", "monthly", "daily", "quarterly", "annual", "routine",
                "routines", "checklist", "agenda", "errand", "errands", "chore",
                "chores", "maintenance", "clean", "cleaning", "laundry", "grocery",
                "groceries", "packing", "itinerary", "logistics", "booking", "visa",
                "passport", "paperwork", "filing", "backup", "prep", "preparation",
                "setup", "renew", "renewal", "reminder", "reminders", "habit", "habits"
            )
        ),
        CategoryRule(
            category = SemanticLabelCategory.CREATIVE,
            phrases = setOf(
                "ui design", "graphic design", "content creation",
                "guitar practice", "piano practice", "music practice", "art practice", "drawing practice"
            ),
            tokens = setOf(
                "creative", "creativity", "art", "arts", "artist", "design", "designer",
                "draw", "drawing", "paint", "painting", "sketch", "sketching", "music",
                "song", "songs", "guitar", "piano", "write", "writing", "journal",
                "journaling", "blog", "story", "stories", "poetry", "photo",
                "photography", "video", "film", "edit", "editing", "craft", "crafts",
                "idea", "ideas", "brainstorm", "studio", "ui", "ux", "illustration"
            )
        ),
        CategoryRule(
            category = SemanticLabelCategory.PERSONAL,
            phrases = setOf("self care", "date night", "bucket list", "couples goals"),
            tokens = setOf(
                "personal", "family", "home", "friend", "friends", "social",
                "relationship", "relationships", "partner", "couple", "couples",
                "date", "wedding", "marriage", "birthday", "anniversary", "gift",
                "gifts", "hobby", "hobbies", "travel", "trip", "trips", "vacation",
                "adventure", "bucket", "gratitude", "selfcare", "kids", "parent",
                "parents", "pet", "pets", "reflection", "spirituality", "leisure"
            )
        )
    )

    /**
     * Normalizes raw label text by trimming whitespace, converting to lowercase,
     * stripping leading label symbols (`#`, `@`), and replacing punctuation separators with spaces.
     */
    fun normalize(rawLabel: String): String {
        val stripped = rawLabel
            .trim()
            .trimStart('#', '@')
            .lowercase(Locale.ROOT)
        if (stripped.isBlank()) return ""
        val sb = StringBuilder(stripped.length)
        var lastWasSpace = true
        for (ch in stripped) {
            if (ch in 'a'..'z' || ch in '0'..'9') {
                sb.append(ch)
                lastWasSpace = false
            } else if (!lastWasSpace) {
                sb.append(' ')
                lastWasSpace = true
            }
        }
        return sb.toString().trim()
    }

    /**
     * Splits a normalized label into whole-word tokens. Using whole tokens prevents
     * false-positive substring matches (e.g., "start" will never match "art").
     */
    fun tokenize(rawLabel: String): List<String> {
        val normalized = normalize(rawLabel)
        if (normalized.isEmpty()) return emptyList()
        return normalized.split(' ').filter { it.isNotEmpty() }
    }

    /**
     * Resolves the semantic category of [rawLabel] deterministically.
     */
    fun resolveCategory(rawLabel: String): SemanticLabelCategory {
        val normalized = normalize(rawLabel)
        if (normalized.isEmpty()) return SemanticLabelCategory.OTHER
        val wordTokens = normalized.split(' ').filter { it.isNotEmpty() }.toSet()

        // 1. Whole-phrase match bounded by word boundaries (space/start/end on normalized text)
        val padded = " $normalized "
        for (rule in categoryRules) {
            if (rule.phrases.any { phrase -> padded.contains(" $phrase ") }) {
                return rule.category
            }
        }

        // 2. Whole-token match by precedence order
        for (rule in categoryRules) {
            if (rule.tokens.any { token -> token in wordTokens }) {
                return rule.category
            }
        }

        return SemanticLabelCategory.OTHER
    }

    /**
     * Resolves a valid, deterministic [TodoistColorPalette] color ID for [rawLabel].
     * Unmatched non-empty labels receive a stable hash-indexed color from [FALLBACK_COLOR_IDS].
     */
    fun resolveColorId(rawLabel: String): String {
        val normalized = normalize(rawLabel)
        if (normalized.isEmpty()) return EMPTY_LABEL_COLOR_ID

        val category = resolveCategory(rawLabel)
        if (category != SemanticLabelCategory.OTHER) {
            return category.colorId
        }

        val index = abs(normalized.hashCode()) % FALLBACK_COLOR_IDS.size
        return FALLBACK_COLOR_IDS[index]
    }

    /**
     * Computes a readable foreground ARGB color (`#111827` or `#FFFFFF`) for any hex background
     * color using ITU-R BT.709 relative luminance so badges stay legible across Light & Dark themes.
     */
    fun contrastForegroundHex(backgroundHex: Long): Long {
        val r = ((backgroundHex shr 16) and 0xFF) / 255.0
        val g = ((backgroundHex shr 8) and 0xFF) / 255.0
        val b = (backgroundHex and 0xFF) / 255.0
        val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return if (luminance > 0.56) 0xFF111827 else 0xFFFFFFFF
    }
}
