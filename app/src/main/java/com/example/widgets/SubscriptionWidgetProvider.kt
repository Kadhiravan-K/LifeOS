package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.entities.SubscriptionEntity
import com.example.data.preferences.UserPreferences
import com.example.notifications.runAsync
import kotlinx.coroutines.flow.first

class SubscriptionWidgetProvider : AppWidgetProvider() {

    companion object {
        private val ALLOWED_ACTIONS = setOf(
            AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            AppWidgetManager.ACTION_APPWIDGET_DELETED,
            AppWidgetManager.ACTION_APPWIDGET_ENABLED,
            AppWidgetManager.ACTION_APPWIDGET_DISABLED,
            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED,
            AppWidgetManager.ACTION_APPWIDGET_RESTORED
        )

        fun notifyDataChanged(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, SubscriptionWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            if (appWidgetIds != null && appWidgetIds.isNotEmpty()) {
                val intent = Intent(context, SubscriptionWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in ALLOWED_ACTIONS) return
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        runAsync(timeoutMs = 9_000L) {
            val database = AppDatabase.getInstance(context.applicationContext)
            val preferences = UserPreferences(context.applicationContext)
            val defaultProfileId = try { preferences.activeProfileId.first() } catch (_: Exception) { 1L }

            for (widgetId in appWidgetIds) {
                val profileId = WidgetProfileManager.getWidgetProfileId(context, widgetId, defaultProfileId)
                val list = database.subscriptionDao()
                    .getSubscriptionsForProfileList(profileId)
                    .filter { it.status == "ACTIVE" || it.status == "TRIAL" }

                val summaryText = if (list.isEmpty()) {
                    "No upcoming subscriptions.\nTap to organize recurring bills."
                } else {
                    list.take(4).joinToString("\n\n") { s ->
                        val dueStr = if (s.nextRenewalDateIso.isNotBlank()) "Due: ${s.nextRenewalDateIso}" else "Active"
                        val freqStr = s.frequency.lowercase()
                        "${s.emoji} ${s.title} (${s.currency} ${s.amount})\n   $dueStr • $freqStr"
                    }
                }

                val views = RemoteViews(context.packageName, R.layout.widget_essentials_subscription)
                views.setTextViewText(R.id.widget_sub_content, summaryText)

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("extra_profile_id", profileId)
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    700_000 + widgetId,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_sub_root, pendingIntent)

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
