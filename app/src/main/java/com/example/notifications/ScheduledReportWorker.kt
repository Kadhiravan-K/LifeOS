package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.LifeRepository
import com.example.domain.analytics.ProductivityReportEngine
import com.example.domain.analytics.ReportFrequency
import com.example.domain.analytics.ReportScheduleConfig
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ScheduledReportScheduler {

    private const val TAG = "ScheduledReportSched"

    fun uniqueWorkName(profileId: Long, frequency: ReportFrequency): String {
        return "lifeos_scheduled_report_${profileId}_${frequency.name}"
    }

    internal fun getWorkManagerOrNull(context: Context): WorkManager? {
        return try {
            try {
                WorkManager.getInstance(context)
            } catch (_: IllegalStateException) {
                val config = androidx.work.Configuration.Builder().build()
                WorkManager.initialize(context.applicationContext, config)
                WorkManager.getInstance(context)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "WorkManager unavailable in current context", t)
            null
        }
    }

    fun scheduleReportForConfig(
        context: Context,
        config: ReportScheduleConfig,
        nowZoned: ZonedDateTime = ZonedDateTime.now()
    ) {
        val wm = getWorkManagerOrNull(context) ?: return
        val workName = uniqueWorkName(config.profileId, config.frequency)
        if (!config.isEnabled) {
            wm.cancelUniqueWork(workName)
            return
        }
        val nextTrigger = ProductivityReportEngine.computeNextTriggerZoned(config, nowZoned)
        val delayMs = (nextTrigger.toInstant().toEpochMilli() - nowZoned.toInstant().toEpochMilli())
            .coerceAtLeast(1_000L)

        val input = Data.Builder()
            .putLong(ScheduledReportWorker.KEY_PROFILE_ID, config.profileId)
            .putString(ScheduledReportWorker.KEY_FREQUENCY, config.frequency.name)
            .build()

        val request = OneTimeWorkRequestBuilder<ScheduledReportWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag("lifeos_report_profile_${config.profileId}")
            .build()

        wm.enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelAllForProfile(context: Context, profileId: Long) {
        val wm = getWorkManagerOrNull(context) ?: return
        ReportFrequency.entries.forEach { freq ->
            wm.cancelUniqueWork(uniqueWorkName(profileId, freq))
        }
    }

    suspend fun rescheduleAllEnabledReports(context: Context) {
        try {
            val db = AppDatabase.getInstance(context)
            val prefs = UserPreferences(context)
            val repo = LifeRepository(db, prefs, LocalPremiumEntitlementRepository(context))
            val nowZoned = ZonedDateTime.now()
            repo.getAllEnabledReportConfigs().forEach { config ->
                scheduleReportForConfig(context, config, nowZoned)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed rescheduling enabled productivity reports", t)
        }
    }
}

class ScheduledReportWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_PROFILE_ID = "profile_id"
        const val KEY_FREQUENCY = "frequency"
    }

    override suspend fun doWork(): Result {
        val profileId = inputData.getLong(KEY_PROFILE_ID, -1L)
        val freqName = inputData.getString(KEY_FREQUENCY)
        if (profileId <= 0L || freqName.isNullOrBlank()) {
            return Result.success()
        }
        val frequency = ReportFrequency.fromString(freqName)

        return try {
            val db = AppDatabase.getInstance(applicationContext)
            val prefs = UserPreferences(applicationContext)
            val repo = LifeRepository(db, prefs, LocalPremiumEntitlementRepository(applicationContext))

            val config = repo.getReportConfigForProfileAndFrequency(profileId, frequency)
            if (!config.isEnabled) {
                ScheduledReportScheduler.scheduleReportForConfig(applicationContext, config)
                return Result.success()
            }

            val zoneId = ZoneId.systemDefault()
            val nowZoned = ZonedDateTime.now(zoneId)
            val outcome = repo.generateAndPersistReport(
                profileId = profileId,
                frequency = frequency,
                anchorDate = nowZoned.toLocalDate(),
                nowMs = nowZoned.toInstant().toEpochMilli(),
                zoneId = zoneId,
                completedPeriodOnly = frequency != ReportFrequency.DAILY &&
                    nowZoned.dayOfMonth == 1
            )

            val globalNotifEnabled = runCatching { prefs.notificationsEnabled.first() }.getOrDefault(true)
            if (globalNotifEnabled && outcome.shouldNotify && outcome.report.id > 0L) {
                val posted = NotificationHelper.showProductivityReportNotification(
                    context = applicationContext,
                    reportId = outcome.report.id,
                    profileId = profileId,
                    frequencyOrdinal = frequency.ordinal,
                    title = outcome.report.title,
                    summary = outcome.report.summaryText
                )
                if (posted) {
                    repo.markReportPeriodNotified(profileId, frequency, outcome.report.periodKey)
                }
            }

            // Enqueue next occurrence strictly in current timezone / DST rules
            val refreshedConfig = repo.getReportConfigForProfileAndFrequency(profileId, frequency)
            ScheduledReportScheduler.scheduleReportForConfig(applicationContext, refreshedConfig, nowZoned)
            Result.success()
        } catch (e: Exception) {
            Log.e("ScheduledReportWorker", "Scheduled report generation failed", e)
            Result.retry()
        }
    }
}
