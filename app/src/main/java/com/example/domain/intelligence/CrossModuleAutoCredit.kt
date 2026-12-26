package com.example.domain.intelligence

/**
 * Pure helper for:
 * - Idea #1: Deterministic idempotency keys for Cross-Module Auto-Credit
 * - Idea #7: Minimum Viable Day (MVD) floor syntax inside challenge rules
 *
 * Example rule with MVD floor:
 * "Workout 45 min | MVD: 10 min walk"
 * -> fullRule = "Workout 45 min", mvdFloor = "10 min walk"
 */
data class ParsedChallengeRule(
    val fullRule: String,
    val mvdFloor: String?
)

object CrossModuleAutoCredit {

    fun focusSessionCreditKey(sessionId: Long): String = "focus_credit:$sessionId"

    fun recordBreakerCreditKey(recordId: Long, attemptNumber: Int): String = "record_credit:$recordId:$attemptNumber"

    fun hydrationChallengeCreditKey(dateIso: String, challengeId: Long, ruleIndex: Int): String =
        "hydration_credit:$dateIso:$challengeId:$ruleIndex"

    fun parseRuleWithMvd(rawRule: String): ParsedChallengeRule {
        val idx = rawRule.indexOf("| MVD:", ignoreCase = true)
        if (idx < 0) return ParsedChallengeRule(fullRule = rawRule.trim(), mvdFloor = null)
        val full = rawRule.substring(0, idx).trim()
        val mvd = rawRule.substring(idx + 6).trim().ifBlank { null }
        return ParsedChallengeRule(fullRule = full, mvdFloor = mvd)
    }

    fun isHydrationRule(ruleText: String): Boolean {
        val lower = ruleText.lowercase()
        return lower.contains("water") || lower.contains("hydrat") || lower.contains("gallon") || lower.contains(" ml")
    }
}
