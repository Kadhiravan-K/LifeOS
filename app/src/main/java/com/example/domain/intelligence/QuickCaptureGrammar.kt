package com.example.domain.intelligence

import java.util.Locale

sealed class QuickCaptureIntent(val destinationLabel: String, val emoji: String) {
    data class Hydration(val amountMl: Int) : QuickCaptureIntent("Hydration • ${amountMl} ml", "💧")
    data class Sleep(val bedTimeIso: String, val wakeTimeIso: String) : QuickCaptureIntent("Sleep • $bedTimeIso → $wakeTimeIso", "😴")
    data class Focus(val minutes: Int, val label: String) : QuickCaptureIntent("Focus • ${minutes}m $label".trim(), "⏱️")
    data class Shopping(val name: String, val quantity: Double, val unit: String, val estimatedPrice: Double?) :
        QuickCaptureIntent("Shopping • $name", "🛒")
    data class GiveGet(val type: String, val personName: String, val amount: Double) :
        QuickCaptureIntent("Give & Get • $personName (${amount.toInt()})", "🤝")
    data class Task(val title: String) : QuickCaptureIntent("Task", "☑️")
}

/**
 * Deterministic, zero-AI inline Quick-Capture parser.
 * Turns shorthand like:
 * - "water 250ml" / "drink 500 ml" -> Hydration
 * - "slept 23:30-07:00" -> Sleep
 * - "focus 25m study" -> Focus Timer
 * - "buy milk 2L 120" -> Shopping List
 * - "lent 500 to Ravi" / "borrowed 200 from Sam" -> Give & Get
 */
object QuickCaptureGrammar {

    private val hydrationRegex = Regex("""^(?:water|drink|hydrate)\s+(\d{1,5})\s*(ml|l)?$""", RegexOption.IGNORE_CASE)
    private val sleepRegex = Regex("""^(?:slept|sleep)\s+(\d{1,2}:\d{2})\s*[-–to]+\s*(\d{1,2}:\d{2})$""", RegexOption.IGNORE_CASE)
    private val focusRegex = Regex("""^(?:focus|pomodoro|pomo)\s+(\d{1,3})\s*(?:m|min|mins)?(?:\s+(.+))?$""", RegexOption.IGNORE_CASE)
    private val lentRegex = Regex("""^(?:lent|gave)\s+(\d+(?:\.\d+)?)\s+(?:to\s+)?(.+)$""", RegexOption.IGNORE_CASE)
    private val borrowedRegex = Regex("""^(?:borrowed|got)\s+(\d+(?:\.\d+)?)\s+(?:from\s+)?(.+)$""", RegexOption.IGNORE_CASE)
    private val buyRegex = Regex("""^(?:buy|shop)\s+([a-zA-Z][a-zA-Z\s]*?)(?:\s+(\d+(?:\.\d+)?)\s*(kg|g|l|ml|pcs|packs|boxes)?)?(?:\s+(\d+(?:\.\d+)?))?$""", RegexOption.IGNORE_CASE)

    fun parse(rawInput: String): QuickCaptureIntent {
        val text = rawInput.trim()
        if (text.isBlank()) return QuickCaptureIntent.Task("")

        hydrationRegex.matchEntire(text)?.let { m ->
            val rawAmt = m.groupValues[1].toIntOrNull() ?: return@let
            val unit = m.groupValues[2].lowercase(Locale.US)
            val ml = if (unit == "l") rawAmt * 1000 else rawAmt
            if (ml in 10..10_000) return QuickCaptureIntent.Hydration(ml)
        }

        sleepRegex.matchEntire(text)?.let { m ->
            val bed = padTime(m.groupValues[1])
            val wake = padTime(m.groupValues[2])
            return QuickCaptureIntent.Sleep(bed, wake)
        }

        focusRegex.matchEntire(text)?.let { m ->
            val mins = m.groupValues[1].toIntOrNull() ?: return@let
            if (mins in 1..240) {
                return QuickCaptureIntent.Focus(mins, m.groupValues[2].trim())
            }
        }

        lentRegex.matchEntire(text)?.let { m ->
            val amt = m.groupValues[1].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: return@let
            val person = m.groupValues[2].trim()
            if (person.isNotBlank()) return QuickCaptureIntent.GiveGet("GIVE_LENT_MONEY", person, amt)
        }

        borrowedRegex.matchEntire(text)?.let { m ->
            val amt = m.groupValues[1].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: return@let
            val person = m.groupValues[2].trim()
            if (person.isNotBlank()) return QuickCaptureIntent.GiveGet("GET_BORROWED_MONEY", person, amt)
        }

        buyRegex.matchEntire(text)?.let { m ->
            val name = m.groupValues[1].trim()
            val qty = m.groupValues[2].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            val unit = m.groupValues[3].ifBlank { "pcs" }
            val price = m.groupValues[4].toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
            if (name.isNotBlank()) return QuickCaptureIntent.Shopping(name, qty, unit, price)
        }

        return QuickCaptureIntent.Task(text)
    }

    private fun padTime(t: String): String {
        val parts = t.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return String.format(Locale.US, "%02d:%02d", h.coerceIn(0, 23), m.coerceIn(0, 59))
    }
}
