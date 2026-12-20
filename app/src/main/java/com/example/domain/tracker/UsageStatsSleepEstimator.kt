package com.example.domain.tracker

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Result of a local, offline UsageStatsManager inactivity scan.
 * ALWAYS treated as an UNCONFIRMED ESTIMATE requiring explicit user review & confirmation
 * before being persisted as a SleepLogEntity with source = "USAGE_ESTIMATE_CONFIRMED".
 */
data class SleepInactivityEstimate(
    val dateIso: String,
    val estimatedBedTimeIso: String,
    val estimatedWakeTimeIso: String,
    val inactiveDurationMinutes: Int,
    val disclaimer: String = "Estimated from phone inactivity only — NOT confirmed sleep. Review and edit before saving."
)

object UsageStatsSleepEstimator {

    fun hasUsageAccessPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun openUsageAccessSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Scans the previous evening through morning window locally using [UsageStatsManager]
     * to find the longest continuous screen-off / inactivity gap (minimum 3 hours).
     * Returns null if permission is missing, revoked, or no qualifying gap exists.
     */
    fun estimateLastNightWindow(
        context: Context,
        wakeDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): SleepInactivityEstimate? {
        if (!hasUsageAccessPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null

        val windowStartMs = wakeDate.minusDays(1).atTime(LocalTime.of(20, 0))
            .atZone(zoneId).toInstant().toEpochMilli()
        val windowEndMs = minOf(
            wakeDate.atTime(LocalTime.of(12, 0)).atZone(zoneId).toInstant().toEpochMilli(),
            System.currentTimeMillis()
        )
        if (windowEndMs <= windowStartMs) return null

        val activityTimestamps = mutableListOf<Long>()
        return try {
            val events = usm.queryEvents(windowStartMs, windowEndMs)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isInteraction = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.SCREEN_INTERACTIVE ||
                    event.eventType == UsageEvents.Event.KEYGUARD_HIDDEN
                if (isInteraction) {
                    activityTimestamps.add(event.timeStamp)
                }
            }
            estimateFromTimestamps(
                timestamps = activityTimestamps,
                wakeDateIso = wakeDate.toString(),
                zoneId = zoneId
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Pure testable helper: identifies the longest gap >= 180 minutes between consecutive events.
     */
    internal fun estimateFromTimestamps(
        timestamps: List<Long>,
        wakeDateIso: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
        minGapMinutes: Int = 180
    ): SleepInactivityEstimate? {
        val sorted = timestamps.distinct().sorted()
        if (sorted.size < 2) return null

        var bestStart = 0L
        var bestEnd = 0L
        var bestGapMs = 0L

        for (i in 0 until sorted.lastIndex) {
            val gap = sorted[i + 1] - sorted[i]
            if (gap > bestGapMs) {
                bestGapMs = gap
                bestStart = sorted[i]
                bestEnd = sorted[i + 1]
            }
        }
        val gapMinutes = (bestGapMs / 60_000L).toInt()
        if (gapMinutes < minGapMinutes) return null

        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        val bedTime = Instant.ofEpochMilli(bestStart).atZone(zoneId).toLocalTime().format(fmt)
        val wakeTime = Instant.ofEpochMilli(bestEnd).atZone(zoneId).toLocalTime().format(fmt)
        return SleepInactivityEstimate(
            dateIso = wakeDateIso,
            estimatedBedTimeIso = bedTime,
            estimatedWakeTimeIso = wakeTime,
            inactiveDurationMinutes = gapMinutes
        )
    }
}
