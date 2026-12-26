package com.example.domain.intelligence

import com.example.data.local.entities.GiveGetTransactionEntity
import com.example.data.local.entities.MobileRechargeEntity
import com.example.data.local.entities.ShoppingListEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class DailyMode(val label: String, val emoji: String, val hint: String) {
    STEADY("Steady", "🌿", "Balanced pace across habits, tasks & recovery."),
    RECOVERY("Recovery", "🛌", "Lighter load today — protect core habits & rest."),
    NIGHT_SHIFT("Night Shift", "🌙", "Shift-aligned window — prioritize sleep & essentials."),
    DEEP_SPRINT("Deep Sprint", "⚡", "Well-rested day — ideal for high-priority deep work.")
}

data class DailyModeAssessment(
    val mode: DailyMode,
    val reason: String
)

data class UpcomingPulseItem(
    val id: String,
    val category: String,
    val emoji: String,
    val title: String,
    val subtitle: String,
    val dateIso: String,
    val daysUntil: Int,
    val isUrgent: Boolean
)

/**
 * Pure deterministic engine for:
 * - Energy- & shift-aware Daily Mode assessment
 * - Unified "Upcoming Outflows & Returns" Pulse projection (currency-safe)
 */
object DailyModeAndOutflowsEngine {

    fun computeDailyMode(
        lastSleepMinutes: Int?,
        isNightShiftToday: Boolean,
        interruptedSessionsToday: Int = 0,
        overdueTasksCount: Int = 0
    ): DailyModeAssessment {
        if (isNightShiftToday) {
            return DailyModeAssessment(
                mode = DailyMode.NIGHT_SHIFT,
                reason = "Night shift assigned today — protect daytime recovery."
            )
        }
        if (lastSleepMinutes != null && lastSleepMinutes < 360) {
            return DailyModeAssessment(
                mode = DailyMode.RECOVERY,
                reason = "Last logged sleep was under 6h (${lastSleepMinutes / 60}h ${lastSleepMinutes % 60}m)."
            )
        }
        if (interruptedSessionsToday >= 3 || overdueTasksCount >= 10) {
            return DailyModeAssessment(
                mode = DailyMode.RECOVERY,
                reason = "High friction today ($overdueTasksCount overdue, $interruptedSessionsToday interrupted)."
            )
        }
        if (lastSleepMinutes != null && lastSleepMinutes >= 450 && overdueTasksCount <= 2) {
            return DailyModeAssessment(
                mode = DailyMode.DEEP_SPRINT,
                reason = "Well rested (${lastSleepMinutes / 60}h ${lastSleepMinutes % 60}m) with low backlog."
            )
        }
        if (lastSleepMinutes == null && interruptedSessionsToday == 0 && overdueTasksCount == 0) {
            return DailyModeAssessment(
                mode = DailyMode.STEADY,
                reason = "No sleep or shift data logged yet — steady pace today."
            )
        }
        return DailyModeAssessment(
            mode = DailyMode.STEADY,
            reason = "Normal day — steady progress on today's commitments."
        )
    }

    fun buildUpcomingPulse(
        recharges: List<MobileRechargeEntity>,
        giveGetTransactions: List<GiveGetTransactionEntity>,
        shoppingLists: List<ShoppingListEntity>,
        todayIso: String,
        horizonDays: Int = 7
    ): List<UpcomingPulseItem> {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val items = mutableListOf<UpcomingPulseItem>()

        recharges.forEach { r ->
            val exp = runCatching { LocalDate.parse(r.expiryDateIso) }.getOrNull() ?: return@forEach
            val days = ChronoUnit.DAYS.between(today, exp).toInt()
            if (days <= horizonDays) {
                items.add(
                    UpcomingPulseItem(
                        id = "recharge_${r.id}",
                        category = "Recharge",
                        emoji = "📱",
                        title = "${r.operatorName} (${r.simLabel})",
                        subtitle = "${r.currency}${formatAmt(r.amount)} • ${if (days < 0) "Expired ${-days}d ago" else if (days == 0) "Expires today" else "In ${days}d"}",
                        dateIso = r.expiryDateIso,
                        daysUntil = days,
                        isUrgent = days <= r.reminderDaysBefore.coerceAtLeast(0)
                    )
                )
            }
        }

        giveGetTransactions.forEach { tx ->
            if (!tx.isGift && tx.status != "RETURNED" && !tx.expectedReturnDateIso.isNullOrBlank()) {
                val due = runCatching { LocalDate.parse(tx.expectedReturnDateIso) }.getOrNull() ?: return@forEach
                val days = ChronoUnit.DAYS.between(today, due).toInt()
                if (days <= horizonDays) {
                    val verb = if (tx.isLent) "Due from" else "Return to"
                    val detail = if (tx.isMoney) formatAmt(tx.remainingAmount) else tx.itemDescription.ifBlank { "Item" }
                    items.add(
                        UpcomingPulseItem(
                            id = "giveget_${tx.id}",
                            category = "Give & Get",
                            emoji = if (tx.isLent) "📤" else "📥",
                            title = "$verb ${tx.personName}",
                            subtitle = "$detail • ${if (days < 0) "Overdue ${-days}d" else if (days == 0) "Due today" else "In ${days}d"}",
                            dateIso = tx.expectedReturnDateIso,
                            daysUntil = days,
                            isUrgent = days <= 0
                        )
                    )
                }
            }
        }

        shoppingLists.forEach { list ->
            val budget = list.budgetLimit
            if (!list.isArchived && budget != null && budget > 0.0) {
                items.add(
                    UpcomingPulseItem(
                        id = "shop_${list.id}",
                        category = "Shopping",
                        emoji = "🛒",
                        title = list.name,
                        subtitle = "Budget: ${list.currency}${formatAmt(budget)}",
                        dateIso = todayIso,
                        daysUntil = horizonDays,
                        isUrgent = false
                    )
                )
            }
        }

        return items.sortedWith(compareBy<UpcomingPulseItem> { !it.isUrgent }.thenBy { it.daysUntil })
    }

    private fun formatAmt(value: Double): String {
        val safe = value.takeIf { it.isFinite() } ?: 0.0
        return if (safe == safe.toLong().toDouble()) safe.toLong().toString()
        else String.format(Locale.US, "%.2f", safe)
    }
}
