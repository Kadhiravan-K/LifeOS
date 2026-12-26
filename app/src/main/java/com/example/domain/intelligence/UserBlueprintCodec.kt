package com.example.domain.intelligence

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class BlueprintBundle(
    val name: String,
    val habitTitles: List<String>,
    val taskTitles: List<String>,
    val shoppingListNames: List<String>,
    val challengeTitles: List<String>
)

data class BlueprintMergePreview(
    val newItemsCount: Int,
    val duplicateItemsCount: Int
)

/**
 * Offline checksummed User Blueprint codec (SHA-256) with Smart Merge Preview.
 * Lets users snapshot their working routine (habits + tasks + shopping lists + challenges)
 * and share/re-import without clobbering existing items.
 */
object UserBlueprintCodec {

    fun exportBlueprintJson(bundle: BlueprintBundle): String {
        val payload = JSONObject().apply {
            put("name", bundle.name)
            put("habits", JSONArray(bundle.habitTitles))
            put("tasks", JSONArray(bundle.taskTitles))
            put("shoppingLists", JSONArray(bundle.shoppingListNames))
            put("challenges", JSONArray(bundle.challengeTitles))
        }
        val payloadStr = payload.toString()
        return JSONObject().apply {
            put("format", "lifeos_blueprint_v1")
            put("checksumSha256", sha256(payloadStr))
            put("payload", payload)
        }.toString()
    }

    fun parseAndVerify(rawJson: String): BlueprintBundle? = runCatching {
        val root = JSONObject(rawJson)
        if (root.optString("format") != "lifeos_blueprint_v1") return null
        val payload = root.getJSONObject("payload")
        val expectedHash = root.optString("checksumSha256")
        if (expectedHash.isBlank() || sha256(payload.toString()) != expectedHash) return null
        BlueprintBundle(
            name = payload.optString("name", "Untitled Blueprint"),
            habitTitles = payload.optJSONArray("habits").toStringList(),
            taskTitles = payload.optJSONArray("tasks").toStringList(),
            shoppingListNames = payload.optJSONArray("shoppingLists").toStringList(),
            challengeTitles = payload.optJSONArray("challenges").toStringList()
        )
    }.getOrNull()

    fun computeMergePreview(
        incoming: BlueprintBundle,
        existingHabits: Set<String>,
        existingTasks: Set<String>,
        existingLists: Set<String>,
        existingChallenges: Set<String>
    ): BlueprintMergePreview {
        var newCount = 0
        var dupCount = 0
        fun tally(items: List<String>, existing: Set<String>) {
            val lowerSet = existing.map { it.trim().lowercase() }.toSet()
            items.forEach {
                if (it.trim().lowercase() in lowerSet) dupCount++ else newCount++
            }
        }
        tally(incoming.habitTitles, existingHabits)
        tally(incoming.taskTitles, existingTasks)
        tally(incoming.shoppingListNames, existingLists)
        tally(incoming.challengeTitles, existingChallenges)
        return BlueprintMergePreview(newItemsCount = newCount, duplicateItemsCount = dupCount)
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
