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
 * Active phone screen-on interval mapped into the 16-hour overnight window (20:00 → 12:00).
 * [startOffsetMinutes] and [endOffsetMinutes] are minutes after 20:00 (range 0..960).
 */
data class ActiveScreenBlock(
    val startOffsetMinutes: Int,
    val endOffsetMinutes: Int
)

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
    val activeScreenMinutesInWindow: Int = 0,
    val activeBlocks: List<ActiveScreenBlock> = emptyList(),
    val disclaimer: String = "Estimated from phone inactivity only — NOT confirmed sleep. Drag handles to adjust, then review & save."
)

object UsageStatsSleepEstimator {

    const val WINDOW_TOTAL_MINUTES = 16 * 60 // 20:00 -> 12:00 = 960 minutes

    fun offsetMinutesToTimeIso(offsetMinutes: Int): String {
        val clamped = offsetMinutes.coerceIn(0, WINDOW_TOTAL_MINUTES)
        val totalMinsOfDay = (20 * 60 + clamped) % (24 * 60)
        val h = totalMinsOfDay / 60
        val m = totalMinsOfDay % 60
        return String.format(java.util.Locale.US, "%02d:%02d", h, m)
    }

    fun timeIsoToOffsetMinutes(timeIso: String): Int {
        val t = runCatching { LocalTime.parse(timeIso) }.getOrNull() ?: return 180
        val mins = t.hour * 60 + t.minute
        return if (mins >= 20 * 60) (mins - 20 * 60).coerceIn(0, WINDOW_TOTAL_MINUTES)
        else (mins + 4 * 60).coerceIn(0, WINDOW_TOTAL_MINUTES)
    }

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
     * Scans the previous evening (20:00) through morning (12:00) window locally using
     * [UsageStatsManager] to find both active screen blocks and the longest inactivity gap.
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
        val blocks = mutableListOf<ActiveScreenBlock>()
        var screenOnStart: Long? = null
        var activeMs = 0L

        return try {
            val events = usm.queryEvents(windowStartMs, windowEndMs)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                when (event.eventType) {
                    UsageEvents.Event.SCREEN_INTERACTIVE,
                    UsageEvents.Event.KEYGUARD_HIDDEN,
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        activityTimestamps.add(event.timeStamp)
                        if (event.eventType == UsageEvents.Event.SCREEN_INTERACTIVE && screenOnStart == null) {
                            screenOnStart = event.timeStamp
                        }
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        activityTimestamps.add(event.timeStamp)
                        val start = screenOnStart
                        if (start != null && event.timeStamp > start) {
                            activeMs += (event.timeStamp - start)
                            val sOff = ((start - windowStartMs) / 60_000L).toInt().coerceIn(0, WINDOW_TOTAL_MINUTES - 1)
                            val eOff = ((event.timeStamp - windowStartMs) / 60_000L).toInt().coerceIn(sOff + 1, WINDOW_TOTAL_MINUTES)
                            blocks.add(ActiveScreenBlock(sOff, eOff))
                        }
                        screenOnStart = null
                    }
                }
            }
            val finalStart = screenOnStart
            if (finalStart != null && windowEndMs > finalStart) {
                activeMs += (windowEndMs - finalStart)
                val sOff = ((finalStart - windowStartMs) / 60_000L).toInt().coerceIn(0, WINDOW_TOTAL_MINUTES - 1)
                val eOff = ((windowEndMs - windowStartMs) / 60_000L).toInt().coerceIn(sOff + 1, WINDOW_TOTAL_MINUTES)
                blocks.add(ActiveScreenBlock(sOff, eOff))
            }
            val activeMinutes = (activeMs / 60_000L).toInt().coerceAtLeast(0)
            estimateFromTimestamps(
                timestamps = activityTimestamps,
                wakeDateIso = wakeDate.toString(),
                zoneId = zoneId,
                activeScreenMinutesInWindow = activeMinutes,
                activeBlocks = blocks
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Pure testable helper: identifies the longest gap >= [minGapMinutes] between consecutive events.
     */
    internal fun estimateFromTimestamps(
        timestamps: List<Long>,
        wakeDateIso: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
        minGapMinutes: Int = 180,
        activeScreenMinutesInWindow: Int = 0,
        activeBlocks: List<ActiveScreenBlock> = emptyList()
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
            inactiveDurationMinutes = gapMinutes,
            activeScreenMinutesInWindow = activeScreenMinutesInWindow,
            activeBlocks = activeBlocks
        )
    }
}
