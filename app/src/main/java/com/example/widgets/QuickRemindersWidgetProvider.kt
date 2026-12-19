package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.net.toUri
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.HoneycombShortcutEntity
import com.example.data.local.entities.ProjectEntity
import com.example.data.local.entities.TaskEntity
import com.example.data.local.entities.WaterLogEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.JsonMappers
import com.example.data.repository.LifeRepository
import com.example.domain.model.ChallengeDailyLog
import com.example.domain.model.HabitItem
import com.example.domain.model.RecurrenceType
import com.example.domain.model.TodoistColorPalette
import com.example.notifications.runAsync
import com.example.ui.theme.engine.LocalPremiumEntitlementRepository
import com.example.utils.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Reminders home-screen widget provider — v2 interlocking honeycomb layout.
 *
 * Architecture: Static RemoteViews grid (3+2+3+2 honeycomb = 10 tiles) rendered directly,
 * interlocking adjacent rows by 12dp with pointy-top rounded hexagons, mathematically
 * matching the in-app QR HoneycombTaskGrid canvas.
 *
 * Data is loaded on the IO dispatcher and bound to individual tile views by ID.
 * Clicks on tiles directly toggle the underlying Room database entities and immediately
 * refresh both the launcher widget and in-app states.
 */
class QuickRemindersWidgetProvider : AppWidgetProvider() {

    companion object {
        val ALLOWED_ACTIONS: Set<String> = setOf(
            AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            AppWidgetManager.ACTION_APPWIDGET_DELETED,
            AppWidgetManager.ACTION_APPWIDGET_ENABLED,
            AppWidgetManager.ACTION_APPWIDGET_DISABLED,
            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED,
            AppWidgetManager.ACTION_APPWIDGET_RESTORED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )

        const val ACTION_WIDGET_TOGGLE_TASK = "com.example.lifeos.ACTION_WIDGET_TOGGLE_TASK"

        // Row container IDs (4 interlocking rows: 3 + 2 + 3 + 2)
        val rowIds = intArrayOf(
            R.id.qr_row1,
            R.id.qr_row2,
            R.id.qr_row3,
            R.id.qr_row4
        )

        // Tile container IDs (10 tiles: 3+2+3+2 honeycomb)
        val tileContainerIds = intArrayOf(
            R.id.qr_t0, R.id.qr_t1, R.id.qr_t2,
            R.id.qr_t3, R.id.qr_t4,
            R.id.qr_t5, R.id.qr_t6, R.id.qr_t7,
            R.id.qr_t8, R.id.qr_t9
        )

        // Shape ImageView IDs
        val tileShapeIds = intArrayOf(
            R.id.qr_t0_shape, R.id.qr_t1_shape, R.id.qr_t2_shape,
            R.id.qr_t3_shape, R.id.qr_t4_shape,
            R.id.qr_t5_shape, R.id.qr_t6_shape, R.id.qr_t7_shape,
            R.id.qr_t8_shape, R.id.qr_t9_shape
        )

        // Emoji TextView IDs
        val tileEmojiIds = intArrayOf(
            R.id.qr_t0_emoji, R.id.qr_t1_emoji, R.id.qr_t2_emoji,
            R.id.qr_t3_emoji, R.id.qr_t4_emoji,
            R.id.qr_t5_emoji, R.id.qr_t6_emoji, R.id.qr_t7_emoji,
            R.id.qr_t8_emoji, R.id.qr_t9_emoji
        )

        // Title TextView IDs
        val tileTitleIds = intArrayOf(
            R.id.qr_t0_title, R.id.qr_t1_title, R.id.qr_t2_title,
            R.id.qr_t3_title, R.id.qr_t4_title,
            R.id.qr_t5_title, R.id.qr_t6_title, R.id.qr_t7_title,
            R.id.qr_t8_title, R.id.qr_t9_title
        )

        // Check ImageView IDs
        val tileCheckIds = intArrayOf(
            R.id.qr_t0_check, R.id.qr_t1_check, R.id.qr_t2_check,
            R.id.qr_t3_check, R.id.qr_t4_check,
            R.id.qr_t5_check, R.id.qr_t6_check, R.id.qr_t7_check,
            R.id.qr_t8_check, R.id.qr_t9_check
        )

        /**
         * Notifies all active widget instances to reload by broadcasting ACTION_APPWIDGET_UPDATE.
         * This triggers a full onUpdate() cycle.
         */
        fun notifyDataChanged(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, QuickRemindersWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            if (appWidgetIds != null && appWidgetIds.isNotEmpty()) {
                val intent = Intent(context, QuickRemindersWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        runAsync(timeoutMs = 9_000L) {
            for (appWidgetId in appWidgetIds) {
                try {
                    val views = buildWidgetViews(context, appWidgetId)
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                } catch (e: Exception) {
                    android.util.Log.e("QuickRemindersWidget", "Error updating widget id $appWidgetId", e)
                }
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        runAsync(timeoutMs = 9_000L) {
            try {
                val views = buildWidgetViews(context, appWidgetId)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (e: Exception) {
                android.util.Log.e("QuickRemindersWidget", "Error updating widget id $appWidgetId", e)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (id in appWidgetIds) {
            WidgetProfileManager.removeWidget(context, id)
        }
    }

    /**
     * Builds the full static RemoteViews for the interlocking honeycomb layout.
     * Loads all data from Room synchronously on the IO thread.
     */
    private suspend fun buildWidgetViews(context: Context, appWidgetId: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_quick_reminders_v2)

        // Load data from Room on IO thread
        val db = AppDatabase.getInstance(context)
        val prefs = UserPreferences(context)
        val honeycombZoomScale = prefs.honeycombZoomScale.first()
        val entitlementRepo = LocalPremiumEntitlementRepository(context)
        val repository = LifeRepository(db, prefs, entitlementRepo)
        val todayIso = DateUtils.todayString()
        val activeProfileId = WidgetProfileManager.getWidgetProfileId(context, appWidgetId, repository.getActiveProfileId())

        // Header click → open quick add task directly for this widget's configured profile (#4)
        val quickAddIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("extra_quick_add", true)
            putExtra("extra_profile_id", activeProfileId)
        }
        val quickAddPi = PendingIntent.getActivity(
            context,
            appWidgetId * 100 + 1,
            quickAddIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        rv.setOnClickPendingIntent(R.id.widget_header, quickAddPi)
        rv.setOnClickPendingIntent(R.id.widget_empty_view, quickAddPi)

        val shortcuts = db.honeycombShortcutDao().getShortcutsForProfileList(activeProfileId)

        if (shortcuts.isEmpty()) {
            rv.setViewVisibility(R.id.widget_empty_view, View.VISIBLE)
            rv.setViewVisibility(R.id.qr_row1, View.GONE)
            rv.setViewVisibility(R.id.qr_row2, View.GONE)
            rv.setViewVisibility(R.id.qr_row3, View.GONE)
            rv.setViewVisibility(R.id.qr_row4, View.GONE)
            return rv
        }

        // Load supporting data for completion state
        val tasks = db.taskDao().getTasksForProfileList(activeProfileId)
        val habits = db.habitDao().getHabitsForProfileList(activeProfileId)
        val projects = db.projectDao().getAllProjectsForProfileList(activeProfileId)
        val waterLog = db.waterLogDao().getWaterLogForProfile(activeProfileId, todayIso)
        val fallbackWaterGoal = try { prefs.waterGoalMl.first() } catch (_: Exception) { 2000 }
        val profileSurveyGoal = try {
            db.profileSurveyDao().getSurveyForProfile(activeProfileId)?.dailyWaterGoalMl?.takeIf { it > 0 }
        } catch (_: Exception) {
            null
        }
        val waterGoal = (profileSurveyGoal ?: fallbackWaterGoal).coerceAtLeast(1)
        val activeChallenge = db.challengeDao().getChallengeForProfile(activeProfileId)
        val challengeLogs = activeChallenge?.let { JsonMappers.parseChallengeDailyLogs(it.dailyLogsJson) }
        val todayChallengeLog = challengeLogs?.get(todayIso)

        // Build tile data list (up to 10 tiles for 3+2+3+2 layout)
        val tileDataList = buildTileData(
            shortcuts, tasks, habits, waterLog, waterGoal,
            todayChallengeLog, projects, todayIso
        )
        val tileCount = tileDataList.size
        val visibleRows = when {
            tileCount >= 9 -> 4
            tileCount >= 6 -> 3
            tileCount >= 4 -> 2
            else -> 1
        }
        val widgetOptions = AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)
        val availableWidthDp = widgetOptions
            .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) - 12
        val availableHeightDp = widgetOptions
            .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) - 32
        val gridHeightDp = 56 + (visibleRows - 1) * 44
        val maxScaleForWidget = if (availableWidthDp > 0 && availableHeightDp > 0) {
            minOf(availableWidthDp / 156f, availableHeightDp / gridHeightDp.toFloat())
                .coerceIn(0.5f, 1.35f)
        } else {
            honeycombZoomScale
        }
        val effectiveZoomScale = minOf(honeycombZoomScale, maxScaleForWidget)
        rv.setFloat(R.id.honeycomb_grid_container, "setScaleX", effectiveZoomScale)
        rv.setFloat(R.id.honeycomb_grid_container, "setScaleY", effectiveZoomScale)

        rv.setViewVisibility(R.id.widget_empty_view, if (tileCount == 0) View.VISIBLE else View.GONE)

        // Staggered Row Visibility: dynamically collapse empty rows to keep the honeycomb tightly centered
        rv.setViewVisibility(R.id.qr_row1, if (tileCount >= 1) View.VISIBLE else View.GONE)
        rv.setViewVisibility(R.id.qr_row2, if (tileCount >= 4) View.VISIBLE else View.GONE)
        rv.setViewVisibility(R.id.qr_row3, if (tileCount >= 6) View.VISIBLE else View.GONE)
        rv.setViewVisibility(R.id.qr_row4, if (tileCount >= 9) View.VISIBLE else View.GONE)

        // Bind each tile slot
        val tileSizeW = 144
        val tileSizeH = 168

        for (i in tileContainerIds.indices) {
            if (i < tileCount) {
                val tile = tileDataList[i]
                rv.setViewVisibility(tileContainerIds[i], View.VISIBLE)
                rv.setTextViewText(tileEmojiIds[i], tile.emoji)
                rv.setTextViewText(tileTitleIds[i], tile.title)

                // Render crisp rounded hexagon matching in-app HoneycombTaskGrid
                val bitmap = QuickRemindersWidgetHelper.getCachedTileBitmap(
                    tileSizeW, tileSizeH, tile.shape, tile.colorArgb, tile.isCompleted
                )
                rv.setImageViewBitmap(tileShapeIds[i], bitmap)
                rv.setViewVisibility(
                    tileCheckIds[i],
                    if (tile.isCompleted) View.VISIBLE else View.GONE
                )

                // Individual PendingIntent per tile routed via unexported QuickRemindersActionReceiver (SEC-01)
                val togglePi = QuickRemindersActionReceiver.createPendingIntent(
                    context = context,
                    appWidgetId = appWidgetId,
                    slotIndex = i,
                    shortcutId = tile.shortcutId,
                    type = tile.type,
                    taskId = tile.taskId,
                    targetId = tile.targetId
                )
                rv.setOnClickPendingIntent(tileContainerIds[i], togglePi)
            } else {
                // Invisible preserves honeycomb layout spacing for neighbor tiles
                rv.setViewVisibility(tileContainerIds[i], View.INVISIBLE)
            }
        }

        return rv
    }

    /**
     * Data class representing a single rendered tile.
     */
    data class TileData(
        val shortcutId: Long,
        val type: String,
        val targetId: String,
        val taskId: Long?,
        val title: String,
        val emoji: String,
        val shape: String,
        val colorArgb: Int,
        val isCompleted: Boolean
    )

    /**
     * Builds the ordered list of TileData from the shortcuts + supporting data.
     * Ordered by coordR (row) then coordQ (column), falling back to orderIndex.
     * Max 10 tiles for the 3+2+3+2 layout.
     */
    private fun buildTileData(
        shortcuts: List<HoneycombShortcutEntity>,
        tasks: List<TaskEntity>,
        habits: List<HabitEntity>,
        waterLog: WaterLogEntity?,
        waterGoal: Int,
        todayChallengeLog: ChallengeDailyLog?,
        projects: List<ProjectEntity>,
        todayIso: String
    ): List<TileData> {
        // Sort: primary by coordR (row), secondary by coordQ (col), fallback by orderIndex
        val sorted = shortcuts.sortedWith(compareBy({ it.coordR }, { it.coordQ }, { it.orderIndex }))

        val result = mutableListOf<TileData>()
        for (sc in sorted) {
            if (result.size >= 10) break

            val displayTitle = if (!sc.customTileName.isNullOrBlank()) sc.customTileName else sc.title
            var taskId: Long? = null
            var isCompleted = false
            var projectColorHex: Long? = null
            var typeDefaultColor: Long = 0xFF3B82F6L

            when (sc.type) {
                "TASK" -> {
                    typeDefaultColor = 0xFF3B82F6L
                    val numericId = sc.targetId.toLongOrNull()
                    val matchedTask = if (numericId != null && numericId > 0L) {
                        tasks.find { it.id == numericId }
                    } else {
                        val candidateTitle = sc.targetId.ifBlank { sc.title }
                        if (candidateTitle.isNotBlank()) {
                            val matches = tasks.filter { it.title.equals(candidateTitle, ignoreCase = true) }
                            if (matches.size == 1) matches.first() else null
                        } else null
                    }
                    if (matchedTask != null) {
                        taskId = matchedTask.id
                        isCompleted = matchedTask.isOneTimeCompleted ||
                                      matchedTask.completedDatesJson.contains(todayIso)
                        val proj = matchedTask.projectId?.let { pId -> projects.find { it.id == pId } }
                        if (proj != null) {
                            projectColorHex = TodoistColorPalette.getColorLong(proj.colorId)
                        }
                    }
                }
                "HABIT" -> {
                    typeDefaultColor = 0xFF10B981L
                    val numericId = sc.targetId.toLongOrNull()
                    val matchedHabit = if (numericId != null && numericId > 0L) {
                        habits.find { it.id == numericId }
                    } else {
                        val candidateTitle = sc.targetId.ifBlank { sc.title }
                        if (candidateTitle.isNotBlank()) {
                            val matches = habits.filter { it.title.equals(candidateTitle, ignoreCase = true) }
                            if (matches.size == 1) matches.first() else null
                        } else null
                    }
                    isCompleted = matchedHabit?.completedDatesJson?.contains(todayIso) == true
                }
                "WATER" -> {
                    typeDefaultColor = 0xFF3B82F6L
                    val currentAmount = waterLog?.amountMl ?: 0
                    isCompleted = currentAmount >= waterGoal
                }
                "CHALLENGE_RULE" -> {
                    typeDefaultColor = 0xFFF59E0BL
                    val ruleCompleted = todayChallengeLog?.completedRuleIds?.contains(sc.targetId) == true ||
                                  todayChallengeLog?.completedRuleIds?.contains(sc.title) == true
                    if (ruleCompleted) {
                        isCompleted = true
                    } else {
                        val numericId = sc.targetId.toLongOrNull()
                        val matchedTask = if (numericId != null && numericId > 0L) {
                            tasks.find { it.id == numericId }
                        } else {
                            val candidateTitle = sc.targetId.ifBlank { sc.title }
                            if (candidateTitle.isNotBlank()) {
                                val matches = tasks.filter { it.title.equals(candidateTitle, ignoreCase = true) }
                                if (matches.size == 1) matches.first() else null
                            } else null
                        }
                        if (matchedTask != null) {
                            taskId = matchedTask.id
                            isCompleted = matchedTask.isOneTimeCompleted ||
                                          matchedTask.completedDatesJson.contains(todayIso)
                        }
                    }
                }
                else -> {
                    typeDefaultColor = 0xFF8B5CF6L
                    isCompleted = false
                }
            }

            val effectiveColor = when (sc.colorSource) {
                "CUSTOM" -> sc.customColorHex ?: typeDefaultColor
                "PROJECT" -> projectColorHex ?: sc.customColorHex ?: typeDefaultColor
                else -> typeDefaultColor
            }

            result.add(
                TileData(
                    shortcutId = sc.id,
                    type = sc.type,
                    targetId = sc.targetId,
                    taskId = taskId,
                    title = displayTitle,
                    emoji = sc.emoji,
                    shape = sc.shape,
                    colorArgb = effectiveColor.toInt(),
                    isCompleted = isCompleted
                )
            )
        }

        return result
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == null || action !in ALLOWED_ACTIONS) {
            android.util.Log.w("QuickRemindersWidget", "Rejected unapproved broadcast action: $action")
            return
        }
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            notifyDataChanged(context.applicationContext)
            return
        }
        super.onReceive(context, intent)
    }
}
