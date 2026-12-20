package com.example.domain.tracker

import com.example.domain.subscription.BillingFrequency
import com.example.domain.subscription.SubscriptionItem
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

object SubscriptionCostCalculator {
    fun monthlyEquivalent(item: SubscriptionItem): Double {
        return when (item.frequency) {
            BillingFrequency.DAILY -> item.amount * 30.4375
            BillingFrequency.WEEKLY -> item.amount * 52.0 / 12.0
            BillingFrequency.MONTHLY -> item.amount
            BillingFrequency.QUARTERLY -> item.amount / 3.0
            BillingFrequency.YEARLY -> item.amount / 12.0
            BillingFrequency.CUSTOM -> {
                val count = item.customIntervalCount.coerceAtLeast(1).toDouble()
                when (item.customIntervalUnit.name) {
                    "DAYS" -> item.amount * (30.4375 / count)
                    "WEEKS" -> item.amount * (52.0 / (12.0 * count))
                    "YEARS" -> item.amount / (12.0 * count)
                    else -> item.amount / count
                }
            }
        }
    }

    fun annualCost(item: SubscriptionItem): Double = monthlyEquivalent(item) * 12.0
}

object MobileRechargeCalculator {
    val STANDARD_VALIDITY_OPTIONS = listOf(28, 56, 84, 365)

    fun calculateExpiryDate(rechargeDateIso: String, validityDays: Int): String {
        val base = runCatching { LocalDate.parse(rechargeDateIso) }.getOrElse { LocalDate.now() }
        val days = validityDays.coerceAtLeast(1).toLong()
        return base.plusDays(days).toString()
    }

    fun daysRemaining(expiryDateIso: String, todayIso: String): Long {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val expiry = runCatching { LocalDate.parse(expiryDateIso) }.getOrElse { return 0L }
        return ChronoUnit.DAYS.between(today, expiry)
    }
}

enum class SleepDataSource(val label: String, val isEstimated: Boolean) {
    MANUAL("Manual Log", false),
    USAGE_ESTIMATE_CONFIRMED("Usage Estimate (Confirmed)", true),
    HEALTH_CONNECT("Health Connect", false)
}

object SleepCalculator {
    fun calculateDurationMinutes(bedTimeIso: String, wakeTimeIso: String): Int {
        val bed = runCatching { LocalTime.parse(bedTimeIso) }.getOrElse { return 0 }
        val wake = runCatching { LocalTime.parse(wakeTimeIso) }.getOrElse { return 0 }
        val diff = Duration.between(bed, wake).toMinutes()
        val adjusted = if (diff <= 0) diff + 24 * 60 else diff
        return adjusted.toInt().coerceIn(0, 24 * 60)
    }

    fun formatDuration(minutes: Int): String = "${minutes / 60}h ${minutes % 60}m"

    fun qualityLabel(rating: Int): String = when (rating.coerceIn(1, 5)) {
        1 -> "Very Poor"
        2 -> "Poor"
        3 -> "Fair"
        4 -> "Good"
        else -> "Excellent"
    }
}
