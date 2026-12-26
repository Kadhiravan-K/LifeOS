package com.example.data.backup

import android.content.Context
import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.data.local.AppDatabase
import com.example.data.local.entities.AchievementEntity
import com.example.data.local.entities.BillingOccurrenceEntity
import com.example.data.local.entities.ChallengeEntity
import com.example.data.local.entities.GamificationProfileEntity
import com.example.data.local.entities.GiveGetTransactionEntity
import com.example.data.local.entities.GlossaryItemEntity
import com.example.data.local.entities.GlossaryLearningAssociationEntity
import com.example.data.local.entities.GlossaryPackEntity
import com.example.data.local.entities.GlossaryUserDataEntity
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.HoneycombShortcutEntity
import com.example.data.local.entities.InventoryAdjustmentEntity
import com.example.data.local.entities.LabelEntity
import com.example.data.local.entities.LearningCategoryEntity
import com.example.data.local.entities.LifeDreamEntity
import com.example.data.local.entities.LifeMilestoneEntity
import com.example.data.local.entities.GeneratedProductivityReportEntity
import com.example.data.local.entities.ScheduledReportConfigEntity
import com.example.data.local.entities.McpAuditLogEntity
import com.example.data.local.entities.McpServerEntity
import com.example.data.local.entities.MedicationDoseEntity
import com.example.data.local.entities.MedicationEntity
import com.example.data.local.entities.PlanEntity
import com.example.data.local.entities.PlanMilestoneEntity
import com.example.data.local.entities.PlanTaskCrossRef
import com.example.data.local.entities.PriceHistoryEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.ProfileSecurityEntity
import com.example.data.local.entities.ProfileSurveyEntity
import com.example.data.local.entities.ProjectCustomPropertyEntity
import com.example.data.local.entities.ProjectCustomStatusEntity
import com.example.data.local.entities.ProjectEntity
import com.example.data.local.entities.ProjectWorkspaceItemEntity
import com.example.data.local.entities.ProjectWorkspaceViewEntity
import com.example.data.local.entities.RewardItemEntity
import com.example.data.local.entities.RewardRedemptionEntity
import com.example.data.local.entities.ShiftAssignmentEntity
import com.example.data.local.entities.ShiftEntity
import com.example.data.local.entities.ShiftRotationEntity
import com.example.data.local.entities.SavedTaskFilterEntity
import com.example.data.local.entities.ShoppingItemEntity
import com.example.data.local.entities.ShoppingListEntity
import com.example.data.local.entities.FocusSessionEntity
import com.example.data.local.entities.StreakFreezeTransactionEntity
import com.example.data.local.entities.MobileRechargeEntity
import com.example.data.local.entities.SleepLogEntity
import com.example.data.local.entities.CalculatorHistoryEntity
import com.example.data.local.entities.SubscriptionEntity
import com.example.data.local.entities.SubscriptionPaymentEntity
import com.example.data.local.entities.TaskEntity
import com.example.data.local.entities.TaskLabelCrossRef
import com.example.data.local.entities.TaskReminderEntity
import com.example.data.local.entities.TrackerEntity
import com.example.data.local.entities.TrackerPurchaseEntity
import com.example.data.local.entities.TrashItemEntity
import com.example.data.local.entities.UsageCycleEntity
import com.example.data.local.entities.UsageEntryEntity
import com.example.data.local.entities.WaterLogEntity
import com.example.data.local.entities.XpEventEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * LifeOS Backup & Restore System (Format v2).
 *
 * Provides complete, verifiable, transactional export and REPLACE_ALL restore
 * covering all 62 Room database entities (schema v28).
 */
object DataExportImportManager {

    const val BACKUP_FORMAT_VERSION = 2
    val APP_VERSION: String get() = BuildConfig.VERSION_NAME
    const val DATABASE_VERSION = 31
    const val MAX_BACKUP_SIZE_BYTES = 50_000_000

    /**
     * Historical list of the original 40 v19 entity dataset keys (kept for test compatibility).
     */
    val ALL_40_ENTITY_KEYS: List<String> = listOf(
        "achievements",
        "challenges",
        "gamification_profile",
        "glossary_items",
        "glossary_packs",
        "glossary_user_data",
        "habits",
        "honeycomb_shortcuts",
        "labels",
        "mcp_audit_logs",
        "mcp_servers",
        "medication_doses",
        "medications",
        "plan_milestones",
        "plan_task_cross_refs",
        "plans",
        "profile_surveys",
        "profiles",
        "project_custom_properties",
        "project_custom_statuses",
        "project_workspace_items",
        "project_workspace_views",
        "projects",
        "reward_redemptions",
        "rewards",
        "subscription_bills",
        "subscription_payments",
        "subscription_price_history",
        "subscriptions",
        "task_label_cross_ref",
        "task_reminders",
        "tasks",
        "tracker_cycles",
        "tracker_inventory_adjustments",
        "tracker_purchases",
        "tracker_usage_entries",
        "trackers",
        "trash_items",
        "water_logs",
        "xp_events"
    )

    /**
     * Canonical list of all 62 Room v29 entity dataset keys for deterministic checksumming.
     */
    val ALL_ENTITY_KEYS: List<String> = (ALL_40_ENTITY_KEYS + listOf(
        "generated_productivity_reports",
        "give_get_transactions",
        "glossary_learning_associations",
        "learning_categories",
        "life_dreams",
        "life_milestones",
        "profile_security",
        "scheduled_report_configs",
        "shift_assignments",
        "shift_rotations",
        "shifts",
        // v4.0.2 (Room v27) entities
        "calculator_history",
        // Obsession Mode (Room v28) entities
        "obsession_profiles",
        "obsession_commitments",
        "obsession_milestones",
        // Room v31 entities
        "custom_challenges",
        "record_breakers",
        "focus_sessions",
        "mobile_recharges",
        "saved_task_filters",
        "shopping_items",
        "shopping_lists",
        "sleep_logs",
        "streak_freeze_transactions"
    )).sorted()

    data class BackupSummary(
        val formatVersion: Int,
        val appVersion: String,
        val databaseVersion: Int,
        val exportedAt: Long,
        val totalRecords: Int,
        val entityCounts: Map<String, Int>,
        val checksumSha256: String?,
        val isChecksumValid: Boolean?,
        val isLegacy: Boolean
    )

    sealed class ValidationResult {
        data class Valid(val summary: BackupSummary) : ValidationResult()
        data class Invalid(val error: String) : ValidationResult()
    }

    sealed class RestoreResult {
        data class Success(val restoredRecords: Int, val summary: BackupSummary) : RestoreResult()
        data class Error(val message: String, val cause: Throwable? = null) : RestoreResult()
    }

    // =========================================================================
    // EXPORT
    // =========================================================================

    suspend fun exportAllData(database: AppDatabase): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        val timestamp = System.currentTimeMillis()
        val readableDate = Instant.ofEpochMilli(timestamp)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US))

        val entityCounts = mutableMapOf<String, Int>()

        // 1. Profiles
        val profiles = database.profileDao().getAllProfiles()
        entityCounts["profiles"] = profiles.size
        val profsArr = JSONArray()
        profiles.forEach { p ->
            profsArr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("emoji", p.emoji)
                put("colorHex", p.colorHex)
                put("type", p.type)
                put("orderIndex", p.orderIndex)
                put("isDefault", p.isDefault)
                put("createdAt", p.createdAt)
                put("updatedAt", p.updatedAt)
            })
        }
        root.put("profiles", profsArr)

        // 2. Profile Surveys
        val surveys = database.profileSurveyDao().getAllSurveys()
        entityCounts["profile_surveys"] = surveys.size
        val surveysArr = JSONArray()
        surveys.forEach { s ->
            surveysArr.put(JSONObject().apply {
                put("profileId", s.profileId)
                put("displayName", s.displayName ?: JSONObject.NULL)
                put("gender", s.gender ?: JSONObject.NULL)
                put("sleepingTime", s.sleepingTime ?: JSONObject.NULL)
                put("dailyWaterGoalMl", s.dailyWaterGoalMl ?: JSONObject.NULL)
                put("discoverySource", s.discoverySource ?: JSONObject.NULL)
                put("discoverySocialPlatform", s.discoverySocialPlatform ?: JSONObject.NULL)
                put("discoveryOtherDetail", s.discoveryOtherDetail ?: JSONObject.NULL)
                put("isCompleted", s.isCompleted)
                put("isSkipped", s.isSkipped)
                put("completedAt", s.completedAt)
                put("updatedAt", s.updatedAt)
            })
        }
        root.put("profile_surveys", surveysArr)

        // 3. Tasks
        val tasks = database.taskDao().getAllTasksList()
        entityCounts["tasks"] = tasks.size
        val tasksArr = JSONArray()
        tasks.forEach { t ->
            tasksArr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("emoji", t.emoji)
                put("description", t.description)
                put("category", t.category)
                put("priority", t.priority)
                put("dueDateIso", t.dueDateIso)
                put("dueTime", t.dueTime ?: JSONObject.NULL)
                put("isAllDay", t.isAllDay)
                put("schedulingMode", t.schedulingMode)
                put("durationAmount", t.durationAmount)
                put("durationUnit", t.durationUnit)
                put("durationMinutes", t.durationMinutes)
                put("deadlineIso", t.deadlineIso ?: JSONObject.NULL)
                put("deadlineTime", t.deadlineTime ?: JSONObject.NULL)
                put("recurrenceType", t.recurrenceType)
                put("recurrenceInterval", t.recurrenceInterval)
                put("recurrenceUnit", t.recurrenceUnit)
                put("recurrenceEndCondition", t.recurrenceEndCondition)
                put("recurrenceEndDateIso", t.recurrenceEndDateIso ?: JSONObject.NULL)
                put("recurrenceCount", t.recurrenceCount)
                put("recurrenceWindowStartDay", t.recurrenceWindowStartDay ?: JSONObject.NULL)
                put("recurrenceWindowEndDay", t.recurrenceWindowEndDay ?: JSONObject.NULL)
                put("isOneTimeCompleted", t.isOneTimeCompleted)
                put("completedDatesJson", t.completedDatesJson)
                put("skippedDatesJson", t.skippedDatesJson)
                put("rescheduledDatesJson", t.rescheduledDatesJson)
                put("subtasksJson", t.subtasksJson)
                put("notes", t.notes)
                put("isReminderEnabled", t.isReminderEnabled)
                put("reminderMinutesBefore", t.reminderMinutesBefore)
                put("isArchived", t.isArchived)
                put("isPaused", t.isPaused)
                put("isQuickReminder", t.isQuickReminder)
                put("projectId", t.projectId ?: JSONObject.NULL)
                put("profileId", t.profileId)
                put("createdAt", t.createdAt)
                // v4.0.2 (Room v27)
                put("parentTaskId", t.parentTaskId ?: JSONObject.NULL)
                put("eisenhowerQuadrant", t.eisenhowerQuadrant ?: JSONObject.NULL)
                put("manualOrderIndex", t.manualOrderIndex)
                // v4.0.3 (Room v30) Measurable Tasks
                put("taskType", t.taskType)
                put("unit", t.unit)
                put("targetValue", t.targetValue)
                put("targetOperator", t.targetOperator)
                put("dailyValuesJson", t.dailyValuesJson)
                put("customStepPresets", t.customStepPresets)
            })
        }
        root.put("tasks", tasksArr)

        // 4. Habits
        val habits = database.habitDao().getAllHabitsList()
        entityCounts["habits"] = habits.size
        val habitsArr = JSONArray()
        habits.forEach { h ->
            habitsArr.put(JSONObject().apply {
                put("id", h.id)
                put("title", h.title)
                put("emoji", h.emoji)
                put("description", h.description)
                put("reminderTime", h.reminderTime ?: JSONObject.NULL)
                put("colorHex", h.colorHex)
                put("completedDatesJson", h.completedDatesJson)
                put("orderIndex", h.orderIndex)
                put("profileId", h.profileId)
                put("createdAt", h.createdAt)
                // v4.0.2 (Room v27)
                put("habitType", h.habitType)
                put("unit", h.unit)
                put("targetValue", h.targetValue)
                put("targetOperator", h.targetOperator)
                put("frequencyType", h.frequencyType)
                put("frequencyCount", h.frequencyCount)
                put("frequencyDays", h.frequencyDays)
                put("dailyValuesJson", h.dailyValuesJson)
                put("skippedDatesJson", h.skippedDatesJson)
                put("isPaused", h.isPaused)
            })
        }
        root.put("habits", habitsArr)

        // 5. Challenges
        val challenges = database.challengeDao().getAllChallenges()
        entityCounts["challenges"] = challenges.size
        val challengesArr = JSONArray()
        challenges.forEach { ch ->
            challengesArr.put(JSONObject().apply {
                put("id", ch.id)
                put("startDateIso", ch.startDateIso)
                put("targetDays", ch.targetDays)
                put("status", ch.status)
                put("rulesJson", ch.rulesJson)
                put("dailyLogsJson", ch.dailyLogsJson)
                put("createdAt", ch.createdAt)
            })
        }
        root.put("challenges", challengesArr)

        // 6. Water Logs
        val waterLogs = database.waterLogDao().getAllWaterLogsList()
        entityCounts["water_logs"] = waterLogs.size
        val waterArr = JSONArray()
        waterLogs.forEach { w ->
            waterArr.put(JSONObject().apply {
                put("profileId", w.profileId)
                put("dateIso", w.dateIso)
                put("amountMl", w.amountMl)
                put("goalMl", w.goalMl)
                put("updatedAt", w.updatedAt)
            })
        }
        root.put("water_logs", waterArr)

        // 7. Honeycomb Shortcuts
        val shortcuts = database.honeycombShortcutDao().getAllShortcutsList()
        entityCounts["honeycomb_shortcuts"] = shortcuts.size
        val scArr = JSONArray()
        shortcuts.forEach { sc ->
            scArr.put(JSONObject().apply {
                put("id", sc.id)
                put("type", sc.type)
                put("targetId", sc.targetId)
                put("title", sc.title)
                put("customTileName", sc.customTileName ?: JSONObject.NULL)
                put("emoji", sc.emoji)
                put("customColorHex", sc.customColorHex ?: JSONObject.NULL)
                put("colorSource", sc.colorSource)
                put("shape", sc.shape)
                put("orderIndex", sc.orderIndex)
                put("coordQ", sc.coordQ)
                put("coordR", sc.coordR)
                put("isPinned", sc.isPinned)
                put("profileId", sc.profileId)
                put("createdAt", sc.createdAt)
            })
        }
        root.put("honeycomb_shortcuts", scArr)

        // 8. Projects
        val projects = database.projectDao().getAllProjectsList()
        entityCounts["projects"] = projects.size
        val projArr = JSONArray()
        projects.forEach { p ->
            projArr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("description", p.description)
                put("colorId", p.colorId)
                put("emoji", p.emoji)
                put("isFavorite", p.isFavorite)
                put("isArchived", p.isArchived)
                put("orderIndex", p.orderIndex)
                put("profileId", p.profileId)
                put("soundEffect", p.soundEffect ?: JSONObject.NULL)
                put("createdAt", p.createdAt)
            })
        }
        root.put("projects", projArr)

        // 9. Labels
        val labels = database.labelDao().getAllLabelsList()
        entityCounts["labels"] = labels.size
        val labelsArr = JSONArray()
        labels.forEach { l ->
            labelsArr.put(JSONObject().apply {
                put("id", l.id)
                put("name", l.name)
                put("colorId", l.colorId)
                put("isFavorite", l.isFavorite)
                put("isArchived", l.isArchived)
                put("orderIndex", l.orderIndex)
                put("profileId", l.profileId)
                put("createdAt", l.createdAt)
            })
        }
        root.put("labels", labelsArr)

        // 10. Task Label Cross Refs
        val taskLabelRefs = database.labelDao().getAllTaskLabelCrossRefsList()
        entityCounts["task_label_cross_ref"] = taskLabelRefs.size
        val xRefArr = JSONArray()
        taskLabelRefs.forEach { x ->
            xRefArr.put(JSONObject().apply {
                put("taskId", x.taskId)
                put("labelId", x.labelId)
            })
        }
        root.put("task_label_cross_ref", xRefArr)

        // 11. Task Reminders
        val taskReminders = database.taskReminderDao().getAllRemindersList()
        entityCounts["task_reminders"] = taskReminders.size
        val remArr = JSONArray()
        taskReminders.forEach { r ->
            remArr.put(JSONObject().apply {
                put("id", r.id)
                put("taskId", r.taskId)
                put("minutesBefore", r.minutesBefore)
                put("customTime", r.customTime ?: JSONObject.NULL)
                put("type", r.type)
                put("referenceType", r.referenceType)
                put("isEnabled", r.isEnabled)
                put("createdAt", r.createdAt)
            })
        }
        root.put("task_reminders", remArr)

        // 12. Trash Items
        val trashItems = database.trashDao().getAllTrashItemsList()
        entityCounts["trash_items"] = trashItems.size
        val trashArr = JSONArray()
        trashItems.forEach { ti ->
            trashArr.put(JSONObject().apply {
                put("id", ti.id)
                put("profileId", ti.profileId)
                put("itemType", ti.itemType)
                put("originalId", ti.originalId)
                put("title", ti.title)
                put("subtitle", ti.subtitle)
                put("originalPayloadJson", ti.originalPayloadJson)
                put("deletedAt", ti.deletedAt)
                put("expiresAt", ti.expiresAt)
            })
        }
        root.put("trash_items", trashArr)

        // 13. Plans
        val plans = database.planDao().getAllPlansList()
        entityCounts["plans"] = plans.size
        val plansArr = JSONArray()
        plans.forEach { p ->
            plansArr.put(JSONObject().apply {
                put("id", p.id)
                put("profileId", p.profileId)
                put("title", p.title)
                put("description", p.description)
                put("level", p.level)
                put("startDateIso", p.startDateIso)
                put("targetDateIso", p.targetDateIso)
                put("status", p.status)
                put("manualProgress", p.manualProgress)
                put("isAutoProgress", p.isAutoProgress)
                put("parentPlanId", p.parentPlanId ?: JSONObject.NULL)
                put("projectId", p.projectId ?: JSONObject.NULL)
                put("priority", p.priority)
                put("createdAt", p.createdAt)
                put("updatedAt", p.updatedAt)
            })
        }
        root.put("plans", plansArr)

        // 14. Plan Milestones
        val milestones = database.planDao().getAllMilestonesList()
        entityCounts["plan_milestones"] = milestones.size
        val milestonesArr = JSONArray()
        milestones.forEach { m ->
            milestonesArr.put(JSONObject().apply {
                put("id", m.id)
                put("planId", m.planId)
                put("title", m.title)
                put("isCompleted", m.isCompleted)
                put("orderIndex", m.orderIndex)
            })
        }
        root.put("plan_milestones", milestonesArr)

        // 15. Plan Task Links
        val planTaskRefs = database.planDao().getAllPlanTaskCrossRefs()
        entityCounts["plan_task_cross_refs"] = planTaskRefs.size
        val planRefsArr = JSONArray()
        planTaskRefs.forEach { r ->
            planRefsArr.put(JSONObject().apply {
                put("planId", r.planId)
                put("taskId", r.taskId)
            })
        }
        root.put("plan_task_cross_refs", planRefsArr)

        // 16. Gamification Profiles (multi-profile + v27 retention fields)
        val gamProfiles = database.gamificationDao().getAllProfilesList()
        entityCounts["gamification_profile"] = gamProfiles.size
        val gamArr = JSONArray()
        gamProfiles.forEach { gp ->
            gamArr.put(JSONObject().apply {
                put("id", gp.id)
                put("currentXp", gp.currentXp)
                put("currentCoins", gp.currentCoins)
                put("currentLevel", gp.currentLevel)
                put("hunterRank", gp.hunterRank)
                put("streakFreezeCount", gp.streakFreezeCount)
                put("bestStreak", gp.bestStreak)
                put("lastStreakDateIso", gp.lastStreakDateIso ?: JSONObject.NULL)
                put("streakSaverEnabled", gp.streakSaverEnabled)
                put("streakSaverTime", gp.streakSaverTime)
                put("updatedAt", gp.updatedAt)
            })
        }
        if (gamProfiles.isNotEmpty()) {
            root.put("gamification_profile", gamArr)
        }

        // 17. XP Events
        val xpEvents = database.gamificationDao().getAllXpEventsList()
        entityCounts["xp_events"] = xpEvents.size
        val xpArr = JSONArray()
        xpEvents.forEach { xe ->
            xpArr.put(JSONObject().apply {
                put("eventKey", xe.eventKey)
                put("xpAwarded", xe.xpAwarded)
                put("coinsAwarded", xe.coinsAwarded)
                put("description", xe.description)
                put("timestamp", xe.timestamp)
            })
        }
        root.put("xp_events", xpArr)

        // 18. Achievements
        val achievements = database.gamificationDao().getAllAchievementsList()
        entityCounts["achievements"] = achievements.size
        val achArr = JSONArray()
        achievements.forEach { a ->
            achArr.put(JSONObject().apply {
                put("code", a.code)
                put("title", a.title)
                put("description", a.description)
                put("tier", a.tier)
                put("xpReward", a.xpReward)
                put("coinsReward", a.coinsReward)
                put("isUnlocked", a.isUnlocked)
                put("unlockedAt", a.unlockedAt ?: JSONObject.NULL)
            })
        }
        root.put("achievements", achArr)

        // 19. Rewards
        val rewards = database.gamificationDao().getAllRewardsList()
        entityCounts["rewards"] = rewards.size
        val rewArr = JSONArray()
        rewards.forEach { rw ->
            rewArr.put(JSONObject().apply {
                put("id", rw.id)
                put("title", rw.title)
                put("description", rw.description)
                put("coinCost", rw.coinCost)
                put("iconEmoji", rw.iconEmoji)
                put("isArchived", rw.isArchived)
                put("redemptionCount", rw.redemptionCount)
                put("createdAt", rw.createdAt)
            })
        }
        root.put("rewards", rewArr)

        // 20. Reward Redemptions
        val redemptions = database.gamificationDao().getAllRewardRedemptionsList()
        entityCounts["reward_redemptions"] = redemptions.size
        val redArr = JSONArray()
        redemptions.forEach { rr ->
            redArr.put(JSONObject().apply {
                put("id", rr.id)
                put("rewardId", rr.rewardId)
                put("rewardTitle", rr.rewardTitle)
                put("coinsSpent", rr.coinsSpent)
                put("timestamp", rr.timestamp)
            })
        }
        root.put("reward_redemptions", redArr)

        // 21. Medications
        val medications = database.medicationDao().getAllMedicationsList()
        entityCounts["medications"] = medications.size
        val medsArr = JSONArray()
        medications.forEach { m ->
            medsArr.put(JSONObject().apply {
                put("id", m.id)
                put("profileId", m.profileId)
                put("taskId", m.taskId)
                put("name", m.name)
                put("form", m.form)
                put("dosageAmount", m.dosageAmount)
                put("dosageUnit", m.dosageUnit)
                put("strength", m.strength)
                put("instructions", m.instructions)
                put("scheduleType", m.scheduleType)
                put("mealPeriodsJson", m.mealPeriodsJson)
                put("fixedTimesJson", m.fixedTimesJson)
                put("intervalHours", m.intervalHours)
                put("intervalModel", m.intervalModel)
                put("intervalAnchorTime", m.intervalAnchorTime)
                put("allowOvernight", m.allowOvernight)
                put("selectedDaysOfWeek", m.selectedDaysOfWeek)
                put("startDateIso", m.startDateIso)
                put("endDateIso", m.endDateIso ?: JSONObject.NULL)
                put("courseDurationDays", m.courseDurationDays ?: JSONObject.NULL)
                put("isAsNeeded", m.isAsNeeded)
                put("isPaused", m.isPaused)
                put("reminderSound", m.reminderSound)
                put("alertStyle", m.alertStyle)
                put("snoozeMinutes", m.snoozeMinutes)
                put("followUpEnabled", m.followUpEnabled)
                put("followUpIntervalMinutes", m.followUpIntervalMinutes)
                put("maxFollowUps", m.maxFollowUps)
                put("privacySafeNotification", m.privacySafeNotification)
                put("createdAt", m.createdAt)
            })
        }
        root.put("medications", medsArr)

        // 22. Medication Doses
        val doses = database.medicationDao().getAllDosesList()
        entityCounts["medication_doses"] = doses.size
        val dosesArr = JSONArray()
        doses.forEach { d ->
            dosesArr.put(JSONObject().apply {
                put("id", d.id)
                put("medicationId", d.medicationId)
                put("taskId", d.taskId)
                put("medicationName", d.medicationName)
                put("medicationForm", d.medicationForm)
                put("dosage", d.dosage)
                put("instructions", d.instructions)
                put("scheduledDateIso", d.scheduledDateIso)
                put("scheduledTime", d.scheduledTime)
                put("status", d.status)
                put("actionTimestamp", d.actionTimestamp ?: JSONObject.NULL)
                put("snoozeCount", d.snoozeCount)
                put("followUpCount", d.followUpCount)
                put("notes", d.notes)
            })
        }
        root.put("medication_doses", dosesArr)

        // 23. Trackers
        val trackers = database.trackerDao().getAllTrackersList()
        entityCounts["trackers"] = trackers.size
        val trackersArr = JSONArray()
        trackers.forEach { tr ->
            trackersArr.put(JSONObject().apply {
                put("id", tr.id)
                put("title", tr.title)
                put("emoji", tr.emoji)
                put("description", tr.description)
                put("projectId", tr.projectId ?: JSONObject.NULL)
                put("labelIdsJson", tr.labelIdsJson)
                put("customColorHex", tr.customColorHex ?: JSONObject.NULL)
                put("trackDuration", tr.trackDuration)
                put("trackDistance", tr.trackDistance)
                put("trackQuantity", tr.trackQuantity)
                put("distanceUnit", tr.distanceUnit)
                put("quantityUnit", tr.quantityUnit)
                put("customQuantityUnitName", tr.customQuantityUnitName)
                put("inventoryPolicy", tr.inventoryPolicy)
                put("currentStock", tr.currentStock)
                put("emptyStock", tr.emptyStock)
                put("isReminderEnabled", tr.isReminderEnabled)
                put("reminderDaysInterval", tr.reminderDaysInterval)
                put("isArchived", tr.isArchived)
                put("profileId", tr.profileId)
                put("createdAt", tr.createdAt)
                put("updatedAt", tr.updatedAt)
            })
        }
        root.put("trackers", trackersArr)

        // 24. Tracker Cycles
        val cycles = database.trackerDao().getAllCyclesList()
        entityCounts["tracker_cycles"] = cycles.size
        val cyclesArr = JSONArray()
        cycles.forEach { c ->
            cyclesArr.put(JSONObject().apply {
                put("id", c.id)
                put("trackerId", c.trackerId)
                put("cycleName", c.cycleName)
                put("purchaseId", c.purchaseId ?: JSONObject.NULL)
                put("purchaseCost", c.purchaseCost)
                put("startDateIso", c.startDateIso)
                put("finishDateIso", c.finishDateIso ?: JSONObject.NULL)
                put("status", c.status)
                put("isPaused", c.isPaused)
                put("startOdometer", c.startOdometer)
                put("currentOdometer", c.currentOdometer)
                put("finishOdometer", c.finishOdometer ?: JSONObject.NULL)
                put("initialQuantity", c.initialQuantity)
                put("remainingQuantity", c.remainingQuantity)
                put("notes", c.notes)
                put("createdAt", c.createdAt)
                put("updatedAt", c.updatedAt)
            })
        }
        root.put("tracker_cycles", cyclesArr)

        // 25. Tracker Usage Entries
        val entries = database.trackerDao().getAllEntriesList()
        entityCounts["tracker_usage_entries"] = entries.size
        val entriesArr = JSONArray()
        entries.forEach { e ->
            entriesArr.put(JSONObject().apply {
                put("id", e.id)
                put("cycleId", e.cycleId)
                put("dateIso", e.dateIso)
                put("odometerReading", e.odometerReading)
                put("quantityDeducted", e.quantityDeducted)
                put("manualRemainingQuantity", e.manualRemainingQuantity ?: JSONObject.NULL)
                put("notes", e.notes)
                put("timestamp", e.timestamp)
            })
        }
        root.put("tracker_usage_entries", entriesArr)

        // 26. Tracker Purchases
        val purchases = database.trackerDao().getAllPurchasesList()
        entityCounts["tracker_purchases"] = purchases.size
        val purchasesArr = JSONArray()
        purchases.forEach { p ->
            purchasesArr.put(JSONObject().apply {
                put("id", p.id)
                put("trackerId", p.trackerId)
                put("purchaseDateIso", p.purchaseDateIso)
                put("quantity", p.quantity)
                put("unitPrice", p.unitPrice)
                put("totalCost", p.totalCost)
                put("notes", p.notes)
                put("createdAt", p.createdAt)
            })
        }
        root.put("tracker_purchases", purchasesArr)

        // 27. Tracker Inventory Adjustments
        val adjustments = database.trackerDao().getAllAdjustmentsList()
        entityCounts["tracker_inventory_adjustments"] = adjustments.size
        val adjustmentsArr = JSONArray()
        adjustments.forEach { ia ->
            adjustmentsArr.put(JSONObject().apply {
                put("id", ia.id)
                put("trackerId", ia.trackerId)
                put("dateIso", ia.dateIso)
                put("deltaQuantity", ia.deltaQuantity)
                put("isRefillExchange", ia.isRefillExchange)
                put("reason", ia.reason)
                put("timestamp", ia.timestamp)
            })
        }
        root.put("tracker_inventory_adjustments", adjustmentsArr)

        // 28. Subscriptions
        val subs = database.subscriptionDao().getAllSubscriptionsList()
        entityCounts["subscriptions"] = subs.size
        val subsArr = JSONArray()
        subs.forEach { s ->
            subsArr.put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("emoji", s.emoji)
                put("description", s.description)
                put("projectId", s.projectId ?: JSONObject.NULL)
                put("labelIdsJson", s.labelIdsJson)
                put("customColorHex", s.customColorHex ?: JSONObject.NULL)
                put("amount", s.amount)
                put("currency", s.currency)
                put("frequency", s.frequency)
                put("customIntervalCount", s.customIntervalCount)
                put("customIntervalUnit", s.customIntervalUnit)
                put("anchorDateIso", s.anchorDateIso)
                put("anchorDayOfMonth", s.anchorDayOfMonth)
                put("nextRenewalDateIso", s.nextRenewalDateIso)
                put("missingDatePolicy", s.missingDatePolicy)
                put("autoRenew", s.autoRenew)
                put("paymentMethod", s.paymentMethod)
                put("isTrial", s.isTrial)
                put("trialStartDateIso", s.trialStartDateIso ?: JSONObject.NULL)
                put("trialEndDateIso", s.trialEndDateIso ?: JSONObject.NULL)
                put("status", s.status)
                put("cancellationDateIso", s.cancellationDateIso ?: JSONObject.NULL)
                put("cancellationReason", s.cancellationReason)
                put("reminderDaysBefore", s.reminderDaysBefore)
                put("overdueReminderEnabled", s.overdueReminderEnabled)
                put("notes", s.notes)
                put("profileId", s.profileId)
                put("createdAt", s.createdAt)
                put("updatedAt", s.updatedAt)
            })
        }
        root.put("subscriptions", subsArr)

        // 29. Subscription Bills
        val bills = database.subscriptionDao().getAllBillsList()
        entityCounts["subscription_bills"] = bills.size
        val billsArr = JSONArray()
        bills.forEach { b ->
            billsArr.put(JSONObject().apply {
                put("id", b.id)
                put("subscriptionId", b.subscriptionId)
                put("dueDateIso", b.dueDateIso)
                put("expectedAmount", b.expectedAmount)
                put("currency", b.currency)
                put("status", b.status)
                put("notes", b.notes)
                put("createdAt", b.createdAt)
            })
        }
        root.put("subscription_bills", billsArr)

        // 30. Subscription Payments
        val payments = database.subscriptionDao().getAllPaymentsList()
        entityCounts["subscription_payments"] = payments.size
        val paymentsArr = JSONArray()
        payments.forEach { pay ->
            paymentsArr.put(JSONObject().apply {
                put("id", pay.id)
                put("billId", pay.billId)
                put("subscriptionId", pay.subscriptionId)
                put("amountPaid", pay.amountPaid)
                put("paymentDateIso", pay.paymentDateIso)
                put("paymentMethod", pay.paymentMethod)
                put("transactionRef", pay.transactionRef)
                put("notes", pay.notes)
                put("timestamp", pay.timestamp)
            })
        }
        root.put("subscription_payments", paymentsArr)

        // 31. Subscription Price History
        val priceHistories = database.subscriptionDao().getAllPriceHistoryList()
        entityCounts["subscription_price_history"] = priceHistories.size
        val phArr = JSONArray()
        priceHistories.forEach { ph ->
            phArr.put(JSONObject().apply {
                put("id", ph.id)
                put("subscriptionId", ph.subscriptionId)
                put("oldAmount", ph.oldAmount)
                put("newAmount", ph.newAmount)
                put("effectiveDateIso", ph.effectiveDateIso)
                put("reason", ph.reason)
                put("createdAt", ph.createdAt)
            })
        }
        root.put("subscription_price_history", phArr)

        // 32. Project Workspace Items
        val workspaceItems = database.projectWorkspaceDao().getAllItems()
        entityCounts["project_workspace_items"] = workspaceItems.size
        val wsItemsArr = JSONArray()
        workspaceItems.forEach { item ->
            wsItemsArr.put(JSONObject().apply {
                put("id", item.id)
                put("profileId", item.profileId)
                put("projectId", item.projectId)
                put("title", item.title)
                put("status", item.status)
                put("progress", item.progress)
                put("category", item.category)
                put("version", item.version)
                put("dueDateIso", item.dueDateIso ?: JSONObject.NULL)
                put("notes", item.notes)
                put("priority", item.priority)
                put("customPropertiesJson", item.customPropertiesJson)
                put("orderIndex", item.orderIndex)
                put("createdAt", item.createdAt)
                put("updatedAt", item.updatedAt)
            })
        }
        root.put("project_workspace_items", wsItemsArr)

        // 33. Project Workspace Views
        val workspaceViews = database.projectWorkspaceDao().getAllViews()
        entityCounts["project_workspace_views"] = workspaceViews.size
        val wsViewsArr = JSONArray()
        workspaceViews.forEach { v ->
            wsViewsArr.put(JSONObject().apply {
                put("id", v.id)
                put("profileId", v.profileId)
                put("projectId", v.projectId)
                put("name", v.name)
                put("viewType", v.viewType)
                put("filterStatus", v.filterStatus ?: JSONObject.NULL)
                put("filterCategory", v.filterCategory ?: JSONObject.NULL)
                put("filterVersion", v.filterVersion ?: JSONObject.NULL)
                put("sortBy", v.sortBy)
                put("sortAscending", v.sortAscending)
                put("groupBy", v.groupBy)
                put("visiblePropertiesJson", v.visiblePropertiesJson)
                put("isDefault", v.isDefault)
                put("createdAt", v.createdAt)
                put("updatedAt", v.updatedAt)
            })
        }
        root.put("project_workspace_views", wsViewsArr)

        // 34. Project Custom Statuses
        val customStatuses = database.projectWorkspaceDao().getAllCustomStatuses()
        entityCounts["project_custom_statuses"] = customStatuses.size
        val customStatusesArr = JSONArray()
        customStatuses.forEach { cs ->
            customStatusesArr.put(JSONObject().apply {
                put("id", cs.id)
                put("profileId", cs.profileId)
                put("projectId", cs.projectId)
                put("name", cs.name)
                put("colorHex", cs.colorHex)
                put("orderIndex", cs.orderIndex)
            })
        }
        root.put("project_custom_statuses", customStatusesArr)

        // 35. Project Custom Properties
        val customProperties = database.projectWorkspaceDao().getAllCustomProperties()
        entityCounts["project_custom_properties"] = customProperties.size
        val customPropsArr = JSONArray()
        customProperties.forEach { cp ->
            customPropsArr.put(JSONObject().apply {
                put("id", cp.id)
                put("profileId", cp.profileId)
                put("projectId", cp.projectId)
                put("name", cp.name)
                put("propertyType", cp.propertyType)
                put("optionsJson", cp.optionsJson)
                put("isVisible", cp.isVisible)
                put("orderIndex", cp.orderIndex)
            })
        }
        root.put("project_custom_properties", customPropsArr)

        // 36. Glossary Packs
        val glossaryPacks = database.glossaryDao().getAllPacksList()
        entityCounts["glossary_packs"] = glossaryPacks.size
        val glossaryPacksArr = JSONArray()
        glossaryPacks.forEach { gp ->
            glossaryPacksArr.put(JSONObject().apply {
                put("id", gp.id)
                put("title", gp.title)
                put("description", gp.description)
                put("category", gp.category)
                put("version", gp.version)
                put("author", gp.author)
                put("itemCount", gp.itemCount)
                put("sha256", gp.sha256)
                put("isInstalled", gp.isInstalled)
                put("installedAt", gp.installedAt)
                put("sizeBytes", gp.sizeBytes)
            })
        }
        root.put("glossary_packs", glossaryPacksArr)

        // 37. Glossary Items
        val glossaryItems = database.glossaryDao().getAllItemsList()
        entityCounts["glossary_items"] = glossaryItems.size
        val glossaryItemsArr = JSONArray()
        glossaryItems.forEach { gi ->
            glossaryItemsArr.put(JSONObject().apply {
                put("id", gi.id)
                put("packId", gi.packId)
                put("term", gi.term)
                put("phonetic", gi.phonetic ?: JSONObject.NULL)
                put("category", gi.category)
                put("definition", gi.definition)
                put("detailedExplanation", gi.detailedExplanation)
                put("examplesJson", gi.examplesJson)
                put("relatedTermsJson", gi.relatedTermsJson)
                put("tagsJson", gi.tagsJson)
                put("isBookmarked", gi.isBookmarked)
                put("createdAt", gi.createdAt)
            })
        }
        root.put("glossary_items", glossaryItemsArr)

        // 38. Glossary User Data
        val glossaryUserData = database.glossaryDao().getAllUserDataList()
        entityCounts["glossary_user_data"] = glossaryUserData.size
        val glossaryUserDataArr = JSONArray()
        glossaryUserData.forEach { ud ->
            glossaryUserDataArr.put(JSONObject().apply {
                put("id", ud.id)
                put("profileId", ud.profileId)
                put("termId", ud.termId)
                put("isBookmarked", ud.isBookmarked)
                put("personalNote", ud.personalNote)
                put("lastViewedAt", ud.lastViewedAt)
                put("updatedAt", ud.updatedAt)
                put("isPurchased", ud.isPurchased)
                put("purchasedAt", ud.purchasedAt)
                put("learningStatus", ud.learningStatus)
                put("studyGoal", ud.studyGoal)
                put("practiceCount", ud.practiceCount)
                put("lastPracticedAt", ud.lastPracticedAt)
            })
        }
        root.put("glossary_user_data", glossaryUserDataArr)

        // 38b. Learning Categories & Glossary Learning Associations (Issue 11)
        val learningCategories = database.glossaryDao().getAllLearningCategoriesList()
        entityCounts["learning_categories"] = learningCategories.size
        val learningCategoriesArr = JSONArray()
        learningCategories.forEach { cat ->
            learningCategoriesArr.put(JSONObject().apply {
                put("id", cat.id)
                put("profileId", cat.profileId)
                put("name", cat.name)
                put("normalizedKey", cat.normalizedKey)
                put("isBuiltIn", cat.isBuiltIn)
                put("createdAt", cat.createdAt)
            })
        }
        root.put("learning_categories", learningCategoriesArr)

        val learningAssociations = database.glossaryDao().getAllAssociationsList()
        entityCounts["glossary_learning_associations"] = learningAssociations.size
        val learningAssociationsArr = JSONArray()
        learningAssociations.forEach { assoc ->
            learningAssociationsArr.put(JSONObject().apply {
                put("id", assoc.id)
                put("profileId", assoc.profileId)
                put("termId", assoc.termId)
                put("categoryId", assoc.categoryId)
                put("plannedNotes", assoc.plannedNotes)
                put("createdAt", assoc.createdAt)
            })
        }
        root.put("glossary_learning_associations", learningAssociationsArr)

        // 38c. Life Roadmap: Life Milestones & Dreams (Issue 17)
        val lifeMilestones = database.lifeRoadmapDao().getAllMilestonesList()
        entityCounts["life_milestones"] = lifeMilestones.size
        val lifeMilestonesArr = JSONArray()
        lifeMilestones.forEach { m ->
            lifeMilestonesArr.put(JSONObject().apply {
                put("id", m.id)
                put("profileId", m.profileId)
                put("title", m.title)
                put("description", m.description)
                put("category", m.category)
                put("targetDateIso", m.targetDateIso ?: JSONObject.NULL)
                put("timeHorizon", m.timeHorizon)
                put("status", m.status)
                put("progressPercent", m.progressPercent)
                put("notes", m.notes)
                put("linkedProjectId", m.linkedProjectId ?: JSONObject.NULL)
                put("linkedPlanId", m.linkedPlanId ?: JSONObject.NULL)
                put("sourceDreamId", m.sourceDreamId ?: JSONObject.NULL)
                put("createdAt", m.createdAt)
                put("updatedAt", m.updatedAt)
            })
        }
        root.put("life_milestones", lifeMilestonesArr)

        val lifeDreams = database.lifeRoadmapDao().getAllDreamsList()
        entityCounts["life_dreams"] = lifeDreams.size
        val lifeDreamsArr = JSONArray()
        lifeDreams.forEach { d ->
            lifeDreamsArr.put(JSONObject().apply {
                put("id", d.id)
                put("profileId", d.profileId)
                put("title", d.title)
                put("description", d.description)
                put("category", d.category)
                put("desiredHorizon", d.desiredHorizon)
                put("targetDateIso", d.targetDateIso ?: JSONObject.NULL)
                put("notes", d.notes)
                put("inspiration", d.inspiration)
                put("convertedMilestoneId", d.convertedMilestoneId ?: JSONObject.NULL)
                put("convertedPlanId", d.convertedPlanId ?: JSONObject.NULL)
                put("createdAt", d.createdAt)
                put("updatedAt", d.updatedAt)
            })
        }
        root.put("life_dreams", lifeDreamsArr)

        // 38d. Scheduled Productivity Reports & Configs (Issue 18)
        val reportConfigs = database.scheduledReportDao().getAllConfigsList()
        entityCounts["scheduled_report_configs"] = reportConfigs.size
        val reportConfigsArr = JSONArray()
        reportConfigs.forEach { cfg ->
            reportConfigsArr.put(JSONObject().apply {
                put("id", cfg.id)
                put("profileId", cfg.profileId)
                put("frequency", cfg.frequency)
                put("isEnabled", cfg.isEnabled)
                put("deliveryTime", cfg.deliveryTime)
                put("weeklyDayOfWeek", cfg.weeklyDayOfWeek)
                put("monthlyDayOfMonth", cfg.monthlyDayOfMonth)
                put("quarterStartMonth", cfg.quarterStartMonth)
                put("yearStartMonth", cfg.yearStartMonth)
                put("retentionDays", cfg.retentionDays ?: JSONObject.NULL)
                put("lastGeneratedPeriodKey", cfg.lastGeneratedPeriodKey ?: JSONObject.NULL)
                put("lastNotifiedPeriodKey", cfg.lastNotifiedPeriodKey ?: JSONObject.NULL)
                put("updatedAt", cfg.updatedAt)
            })
        }
        root.put("scheduled_report_configs", reportConfigsArr)

        val generatedReports = database.scheduledReportDao().getAllReportsList()
        entityCounts["generated_productivity_reports"] = generatedReports.size
        val generatedReportsArr = JSONArray()
        generatedReports.forEach { r ->
            generatedReportsArr.put(JSONObject().apply {
                put("id", r.id)
                put("profileId", r.profileId)
                put("frequency", r.frequency)
                put("periodKey", r.periodKey)
                put("periodLabel", r.periodLabel)
                put("startDateIso", r.startDateIso)
                put("endDateIso", r.endDateIso)
                put("title", r.title)
                put("summaryText", r.summaryText)
                put("payloadJson", r.payloadJson)
                put("overallScorePercent", r.overallScorePercent)
                put("hasData", r.hasData)
                put("isRead", r.isRead)
                put("generatedAt", r.generatedAt)
                put("expiresAt", r.expiresAt ?: JSONObject.NULL)
            })
        }
        root.put("generated_productivity_reports", generatedReportsArr)

        // 39-45. Extended entities (MCP, Profile Security, Shifts, Give & Get) extracted for JVM method size safety
        exportExtendedEntities(database, root, entityCounts)

        // 46-53. LifeOS v4.0.2 (Room v27) Tables — extracted to avoid JVM 64KB invokeSuspend limit
        exportV402Entities(database, root, entityCounts)

        // Compute deterministic SHA-256 over all present entity datasets (sorted 59-key canonical set)
        val checksumSha256 = computePayloadChecksum(root)
        val totalRecords = entityCounts.values.sum()

        // Metadata block
        val countsJson = JSONObject()
        entityCounts.forEach { (k, v) -> countsJson.put(k, v) }

        val metadata = JSONObject().apply {
            put("formatVersion", BACKUP_FORMAT_VERSION)
            put("appVersion", APP_VERSION)
            put("databaseVersion", DATABASE_VERSION)
            put("exportedAt", timestamp)
            put("totalRecords", totalRecords)
            put("checksumSha256", checksumSha256)
            put("entityCounts", countsJson)
        }

        // Top-level compatibility and metadata
        root.put("version", BACKUP_FORMAT_VERSION)
        root.put("formatVersion", BACKUP_FORMAT_VERSION)
        root.put("appVersion", APP_VERSION)
        root.put("databaseVersion", DATABASE_VERSION)
        root.put("exportedAt", timestamp)
        root.put("exportDateReadable", readableDate)
        root.put("metadata", metadata)

        return@withContext root.toString(2)
    }

    suspend fun exportToStream(database: AppDatabase, outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val json = exportAllData(database)
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(json)
            writer.flush()
        }
    }

    // =========================================================================
    // VALIDATION & INTEGRITY
    // =========================================================================

    fun computePayloadChecksum(root: JSONObject): String {
        val md = MessageDigest.getInstance("SHA-256")
        for (key in ALL_ENTITY_KEYS) {
            if (root.has(key)) {
                md.update(key.toByteArray(Charsets.UTF_8))
                md.update(root.get(key).toString().toByteArray(Charsets.UTF_8))
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun validateBackup(jsonStr: String): ValidationResult {
        if (jsonStr.isBlank()) {
            return ValidationResult.Invalid("Backup payload is empty.")
        }
        if (jsonStr.length > MAX_BACKUP_SIZE_BYTES) {
            return ValidationResult.Invalid("Backup payload exceeds maximum allowed size (${MAX_BACKUP_SIZE_BYTES / 1_000_000} MB).")
        }

        val root: JSONObject = try {
            JSONObject(jsonStr)
        } catch (e: Exception) {
            return ValidationResult.Invalid("Malformed JSON backup: ${e.message}")
        }

        val formatVersion = root.optInt("formatVersion", root.optInt("version", 1))
        if (formatVersion > BACKUP_FORMAT_VERSION) {
            return ValidationResult.Invalid("Unsupported backup version: $formatVersion (maximum supported version is $BACKUP_FORMAT_VERSION). Please update LifeOS.")
        }

        val metaObj = root.optJSONObject("metadata")
        val expectedChecksum = metaObj?.optString("checksumSha256")
        val isLegacy = (formatVersion < 2)

        var isChecksumValid: Boolean? = null
        if (!isLegacy) {
            if (expectedChecksum.isNullOrBlank()) {
                return ValidationResult.Invalid("Integrity validation failed: Backup v$formatVersion is missing metadata.checksumSha256.")
            }
            val actualChecksum = computePayloadChecksum(root)
            if (actualChecksum != expectedChecksum) {
                return ValidationResult.Invalid("Integrity validation failed: Checksum mismatch. The backup file may be corrupt or modified.")
            }
            isChecksumValid = true
        }

        val entityCounts = mutableMapOf<String, Int>()
        for (key in ALL_ENTITY_KEYS) {
            if (root.has(key)) {
                val optArr = root.optJSONArray(key)
                if (optArr != null) {
                    entityCounts[key] = optArr.length()
                } else if (root.optJSONObject(key) != null) {
                    entityCounts[key] = 1
                }
            }
        }
        val totalRecords = entityCounts.values.sum()

        val summary = BackupSummary(
            formatVersion = formatVersion,
            appVersion = metaObj?.optString("appVersion", root.optString("appVersion", "Unknown")) ?: "Unknown",
            databaseVersion = metaObj?.optInt("databaseVersion", root.optInt("databaseVersion", 18)) ?: 18,
            exportedAt = metaObj?.optLong("exportedAt", root.optLong("exportedAt", System.currentTimeMillis())) ?: System.currentTimeMillis(),
            totalRecords = totalRecords,
            entityCounts = entityCounts,
            checksumSha256 = expectedChecksum,
            isChecksumValid = isChecksumValid,
            isLegacy = isLegacy
        )

        return ValidationResult.Valid(summary)
    }

    // =========================================================================
    // RESTORE (REPLACE_ALL with Safety & Recovery)
    // =========================================================================

    suspend fun createPreRestoreRecovery(database: AppDatabase, context: Context): File = withContext(Dispatchers.IO) {
        val recoveryDir = File(context.filesDir, "recovery_backups")
        if (!recoveryDir.exists()) recoveryDir.mkdirs()
        val recoveryFile = File(recoveryDir, "pre_restore_recovery.json")

        val currentBackup = exportAllData(database)
        recoveryFile.writeText(currentBackup, Charsets.UTF_8)
        recoveryFile
    }

    /**
     * Performs safe, transactional REPLACE_ALL database restore.
     *
     * Invariants guaranteed:
     * 1. Pre-validation and checksum verification before any database mutation.
     * 2. Recovery backup written to app-private storage before database replacement.
     * 3. Database operations execute inside a single Room transaction (atomicity boundary).
     * 4. Reverse-dependency deletion order prevents foreign-key constraint violations.
     * 5. Forward-dependency insertion order restores parent entities before children.
     * 6. Complete rollback if any SQL operation fails.
     */
    suspend fun restoreData(
        database: AppDatabase,
        jsonStr: String,
        context: Context? = null
    ): RestoreResult = withContext(Dispatchers.IO) {
        val validation = validateBackup(jsonStr)
        if (validation is ValidationResult.Invalid) {
            return@withContext RestoreResult.Error(validation.error)
        }
        val summary = (validation as ValidationResult.Valid).summary

        // Create safety net recovery backup if context is provided
        if (context != null) {
            try {
                createPreRestoreRecovery(database, context)
            } catch (e: Exception) {
                // If writing safety recovery backup fails, abort restore to protect user
                return@withContext RestoreResult.Error("Failed to create pre-restore recovery backup: ${e.message}", e)
            }
        }

        try {
            database.withTransaction {
                val root = JSONObject(jsonStr)

                // -----------------------------------------------------------------
                // PHASE 1: DELETE ALL (Reverse-Dependency Order)
                // -----------------------------------------------------------------
                database.calculatorHistoryDao().clearAllHistory()
                database.obsessionDao().clearAllMilestones()
                database.obsessionDao().clearAllCommitments()
                database.obsessionDao().clearAllProfiles()
                database.customChallengeDao().clearAll()
                database.recordBreakerDao().clearAll()
                database.sleepLogDao().clearAllSleepLogs()
                database.mobileRechargeDao().clearAllRecharges()
                database.streakFreezeDao().clearAllTransactions()
                database.focusDao().clearAllSessions()
                database.shoppingDao().clearAllItems()
                database.shoppingDao().clearAllLists()
                database.savedTaskFilterDao().clearAllFilters()
                database.mcpDao().clearAllAuditLogs()
                database.mcpDao().clearAllServers()
                database.glossaryDao().clearAllAssociations()
                database.glossaryDao().clearAllLearningCategories()
                database.glossaryDao().clearAllUserData()
                database.glossaryDao().clearAllItems()
                database.glossaryDao().clearAllPacks()
                database.projectWorkspaceDao().clearAllCustomProperties()
                database.projectWorkspaceDao().clearAllCustomStatuses()
                database.projectWorkspaceDao().clearAllViews()
                database.projectWorkspaceDao().clearAllItems()
                database.subscriptionDao().clearAllPriceHistory()
                database.subscriptionDao().clearAllPayments()
                database.subscriptionDao().clearAllBills()
                database.subscriptionDao().clearAllSubscriptions()
                database.trackerDao().clearAllAdjustments()
                database.trackerDao().clearAllEntries()
                database.trackerDao().clearAllPurchases()
                database.trackerDao().clearAllCycles()
                database.trackerDao().clearAllTrackers()
                database.medicationDao().deleteAllDoses()
                database.medicationDao().deleteAllMedications()
                database.gamificationDao().clearAllRedemptions()
                database.gamificationDao().clearAllRewards()
                database.gamificationDao().clearAllAchievements()
                database.gamificationDao().clearAllXpEvents()
                database.gamificationDao().clearGamificationProfile()
                database.planDao().clearAllPlanTaskCrossRefs()
                database.planDao().deleteAllMilestones()
                database.planDao().deleteAllPlans()
                database.lifeRoadmapDao().deleteAllMilestones()
                database.lifeRoadmapDao().deleteAllDreams()
                database.scheduledReportDao().deleteAllConfigs()
                database.scheduledReportDao().deleteAllReports()
                database.trashDao().clearTrash()
                database.taskReminderDao().deleteAllReminders()
                database.labelDao().clearAllTaskLabelCrossRefs()
                database.taskDao().deleteAllTasks()
                database.labelDao().deleteAllLabels()
                database.projectDao().deleteAllProjects()
                database.honeycombShortcutDao().clearAllShortcuts()
                database.waterLogDao().deleteAllWaterLogs()
                database.challengeDao().deleteChallenge()
                database.habitDao().deleteAllHabits()
                database.shiftDao().clearAllAssignments()
                database.shiftDao().clearAllRotations()
                database.shiftDao().clearAllShifts()
                database.giveGetDao().clearAllTransactions()
                database.profileSecurityDao().clearAllSecurityConfigs()
                database.profileSurveyDao().deleteAllSurveys()
                database.profileDao().deleteAllProfiles()

                // -----------------------------------------------------------------
                // PHASE 2: INSERT ALL (Forward-Dependency Order)
                // -----------------------------------------------------------------

                // 1. Profiles
                val profsArr = root.optJSONArray("profiles")
                if (profsArr != null && profsArr.length() > 0) {
                    val list = mutableListOf<ProfileEntity>()
                    for (i in 0 until profsArr.length()) {
                        val obj = profsArr.getJSONObject(i)
                        list.add(ProfileEntity(
                            id = obj.optLong("id", 0L),
                            name = obj.getString("name"),
                            emoji = obj.optString("emoji", "📁"),
                            colorHex = obj.optLong("colorHex", 0xFF3B82F6),
                            type = obj.optString("type", ProfileEntity.TYPE_CUSTOM),
                            orderIndex = obj.optInt("orderIndex", 0),
                            isDefault = obj.optBoolean("isDefault", false),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.profileDao().insertProfiles(list)
                } else {
                    // Seed default profile if absent (e.g. legacy v1 backup without profile partitioning)
                    database.profileDao().insertProfile(ProfileEntity(
                        id = 1L,
                        name = "Personal",
                        emoji = "👤",
                        colorHex = 0xFF3B82F6,
                        type = ProfileEntity.TYPE_PERSONAL,
                        isDefault = true
                    ))
                }

                // 2. Profile Surveys
                val surveysArr = root.optJSONArray("profile_surveys")
                if (surveysArr != null) {
                    val list = mutableListOf<ProfileSurveyEntity>()
                    for (i in 0 until surveysArr.length()) {
                        val obj = surveysArr.getJSONObject(i)
                        list.add(ProfileSurveyEntity(
                            profileId = obj.optLong("profileId", 1L),
                            displayName = if (obj.isNull("displayName")) null else obj.optString("displayName"),
                            gender = if (obj.isNull("gender")) null else obj.optString("gender"),
                            sleepingTime = if (obj.isNull("sleepingTime")) null else obj.optString("sleepingTime"),
                            dailyWaterGoalMl = if (obj.isNull("dailyWaterGoalMl")) null else obj.optInt("dailyWaterGoalMl"),
                            discoverySource = if (obj.isNull("discoverySource")) null else obj.optString("discoverySource"),
                            discoverySocialPlatform = if (obj.isNull("discoverySocialPlatform")) null else obj.optString("discoverySocialPlatform"),
                            discoveryOtherDetail = if (obj.isNull("discoveryOtherDetail")) null else obj.optString("discoveryOtherDetail"),
                            isCompleted = obj.optBoolean("isCompleted", false),
                            isSkipped = obj.optBoolean("isSkipped", false),
                            completedAt = obj.optLong("completedAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.profileSurveyDao().insertSurveys(list)
                }

                // 2b. Profile Security Configurations
                val securityArr = root.optJSONArray("profile_security")
                if (securityArr != null) {
                    val list = mutableListOf<ProfileSecurityEntity>()
                    for (i in 0 until securityArr.length()) {
                        val obj = securityArr.getJSONObject(i)
                        list.add(ProfileSecurityEntity(
                            profileId = obj.optLong("profileId", 1L),
                            isLockEnabled = obj.optBoolean("isLockEnabled", false),
                            authMethod = obj.optString("authMethod", ProfileSecurityEntity.AUTH_METHOD_NONE),
                            credentialHash = obj.optString("credentialHash", ""),
                            salt = obj.optString("salt", ""),
                            biometricEnabled = obj.optBoolean("biometricEnabled", false),
                            autoLockTimeoutSeconds = obj.optInt("autoLockTimeoutSeconds", ProfileSecurityEntity.DEFAULT_AUTO_LOCK_SECONDS),
                            failedAttempts = obj.optInt("failedAttempts", 0),
                            lockoutUntilEpochMs = obj.optLong("lockoutUntilEpochMs", 0L),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.profileSecurityDao().insertSecurityConfigs(list)
                }

                // 2c. Shifts, Rotations, Assignments & Give/Get Transactions
                val shiftsArr = root.optJSONArray("shifts")
                if (shiftsArr != null) {
                    val list = mutableListOf<ShiftEntity>()
                    for (i in 0 until shiftsArr.length()) {
                        val obj = shiftsArr.getJSONObject(i)
                        list.add(ShiftEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            name = obj.getString("name"),
                            colorHex = obj.optString("colorHex", "#3B82F6"),
                            startTime = obj.getString("startTime"),
                            endTime = obj.getString("endTime"),
                            wakeUpTime = obj.getString("wakeUpTime"),
                            sleepTime = obj.getString("sleepTime"),
                            isOvernight = obj.optBoolean("isOvernight", false),
                            shiftHabitIdsJson = obj.optString("shiftHabitIdsJson", "[]"),
                            shiftTaskTitlesJson = obj.optString("shiftTaskTitlesJson", "[]"),
                            notes = obj.optString("notes", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.shiftDao().insertShifts(list)
                }

                val rotationsArr = root.optJSONArray("shift_rotations")
                if (rotationsArr != null) {
                    val list = mutableListOf<ShiftRotationEntity>()
                    for (i in 0 until rotationsArr.length()) {
                        val obj = rotationsArr.getJSONObject(i)
                        list.add(ShiftRotationEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            name = obj.getString("name"),
                            rotationType = obj.optString("rotationType", "WEEKLY"),
                            startDateIso = obj.getString("startDateIso"),
                            cycleLengthDays = obj.optInt("cycleLengthDays", 7),
                            patternJson = obj.optString("patternJson", "[]"),
                            isActive = obj.optBoolean("isActive", true),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.shiftDao().insertRotations(list)
                }

                val assignmentsArr = root.optJSONArray("shift_assignments")
                if (assignmentsArr != null) {
                    val list = mutableListOf<ShiftAssignmentEntity>()
                    for (i in 0 until assignmentsArr.length()) {
                        val obj = assignmentsArr.getJSONObject(i)
                        list.add(ShiftAssignmentEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            shiftId = if (obj.isNull("shiftId")) null else obj.optLong("shiftId"),
                            dateIso = obj.getString("dateIso"),
                            actualStartTime = if (obj.isNull("actualStartTime")) null else obj.optString("actualStartTime"),
                            actualEndTime = if (obj.isNull("actualEndTime")) null else obj.optString("actualEndTime"),
                            actualWakeUpTime = if (obj.isNull("actualWakeUpTime")) null else obj.optString("actualWakeUpTime"),
                            actualSleepTime = if (obj.isNull("actualSleepTime")) null else obj.optString("actualSleepTime"),
                            isException = obj.optBoolean("isException", false),
                            exceptionType = obj.optString("exceptionType", "NONE"),
                            exceptionNotes = obj.optString("exceptionNotes", ""),
                            overtimeHours = obj.optDouble("overtimeHours", 0.0),
                            isCompleted = obj.optBoolean("isCompleted", false),
                            notes = obj.optString("notes", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.shiftDao().insertAssignments(list)
                }

                val giveGetArr = root.optJSONArray("give_get_transactions")
                if (giveGetArr != null) {
                    val list = mutableListOf<GiveGetTransactionEntity>()
                    for (i in 0 until giveGetArr.length()) {
                        val obj = giveGetArr.getJSONObject(i)
                        list.add(GiveGetTransactionEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            type = obj.getString("type"),
                            personName = obj.getString("personName"),
                            personContactId = if (obj.isNull("personContactId")) null else obj.optString("personContactId"),
                            personPhoneNumber = if (obj.isNull("personPhoneNumber")) null else obj.optString("personPhoneNumber"),
                            amount = obj.optDouble("amount", 0.0),
                            returnedAmount = obj.optDouble("returnedAmount", 0.0),
                            itemDescription = obj.optString("itemDescription", ""),
                            dateIso = obj.getString("dateIso"),
                            expectedReturnDateIso = if (obj.isNull("expectedReturnDateIso")) null else obj.optString("expectedReturnDateIso"),
                            actualReturnDateIso = if (obj.isNull("actualReturnDateIso")) null else obj.optString("actualReturnDateIso"),
                            status = obj.optString("status", "PENDING"),
                            notes = obj.optString("notes", ""),
                            hasReminder = obj.optBoolean("hasReminder", false),
                            reminderDaysBefore = obj.optInt("reminderDaysBefore", 1),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.giveGetDao().insertTransactions(list)
                }

                // 3. Habits
                val habitsArr = root.optJSONArray("habits")
                if (habitsArr != null) {
                    val list = mutableListOf<HabitEntity>()
                    for (i in 0 until habitsArr.length()) {
                        val obj = habitsArr.getJSONObject(i)
                        list.add(HabitEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.getString("title"),
                            emoji = obj.optString("emoji", "✨"),
                            description = obj.optString("description", ""),
                            reminderTime = if (obj.isNull("reminderTime")) null else obj.optString("reminderTime"),
                            colorHex = obj.optLong("colorHex", 0xFF3B82F6),
                            completedDatesJson = obj.optString("completedDatesJson", "[]"),
                            orderIndex = obj.optInt("orderIndex", 0),
                            profileId = obj.optLong("profileId", 1L),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            // v4.0.2 (Room v27)
                            habitType = obj.optString("habitType", "BINARY"),
                            unit = obj.optString("unit", ""),
                            targetValue = obj.optDouble("targetValue", 1.0),
                            targetOperator = obj.optString("targetOperator", "AT_LEAST"),
                            frequencyType = obj.optString("frequencyType", "DAILY"),
                            frequencyCount = obj.optInt("frequencyCount", 1),
                            frequencyDays = obj.optString("frequencyDays", ""),
                            dailyValuesJson = obj.optString("dailyValuesJson", "{}"),
                            skippedDatesJson = obj.optString("skippedDatesJson", "[]"),
                            isPaused = obj.optBoolean("isPaused", false)
                        ))
                    }
                    database.habitDao().insertAll(list)
                }

                // 4. Challenges
                val challengesArr = root.optJSONArray("challenges")
                if (challengesArr != null) {
                    val list = mutableListOf<ChallengeEntity>()
                    for (i in 0 until challengesArr.length()) {
                        val obj = challengesArr.getJSONObject(i)
                        list.add(ChallengeEntity(
                            id = obj.optLong("id", 1L),
                            startDateIso = obj.optString("startDateIso", "2024-01-01"),
                            targetDays = obj.optInt("targetDays", 75),
                            status = obj.optString("status", "ACTIVE"),
                            rulesJson = obj.optString("rulesJson", "[]"),
                            dailyLogsJson = obj.optString("dailyLogsJson", "{}"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.challengeDao().insertChallenges(list)
                }

                // 5. Water Logs
                val waterArr = root.optJSONArray("water_logs")
                if (waterArr != null) {
                    val list = mutableListOf<WaterLogEntity>()
                    for (i in 0 until waterArr.length()) {
                        val obj = waterArr.getJSONObject(i)
                        list.add(WaterLogEntity(
                            dateIso = obj.getString("dateIso"),
                            amountMl = obj.optInt("amountMl", 0),
                            goalMl = obj.optInt("goalMl", 2000),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                            profileId = obj.optLong("profileId", 1L)
                        ))
                    }
                    database.waterLogDao().insertWaterLogs(list)
                }

                // 6. Honeycomb Shortcuts
                val scArr = root.optJSONArray("honeycomb_shortcuts")
                if (scArr != null) {
                    val list = mutableListOf<HoneycombShortcutEntity>()
                    for (i in 0 until scArr.length()) {
                        val obj = scArr.getJSONObject(i)
                        list.add(HoneycombShortcutEntity(
                            id = obj.optLong("id", 0L),
                            type = obj.getString("type"),
                            targetId = obj.getString("targetId"),
                            title = obj.getString("title"),
                            customTileName = if (obj.isNull("customTileName")) null else obj.optString("customTileName"),
                            emoji = obj.optString("emoji", "✅"),
                            customColorHex = if (obj.isNull("customColorHex")) null else obj.optLong("customColorHex"),
                            colorSource = obj.optString("colorSource", "PROJECT"),
                            shape = obj.optString("shape", "HEXAGON"),
                            orderIndex = obj.optInt("orderIndex", 0),
                            coordQ = obj.optInt("coordQ", 0),
                            coordR = obj.optInt("coordR", 0),
                            isPinned = obj.optBoolean("isPinned", false),
                            profileId = obj.optLong("profileId", 1L),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.honeycombShortcutDao().insertShortcuts(list)
                }

                // 7. Projects
                val projArr = root.optJSONArray("projects")
                if (projArr != null) {
                    val list = mutableListOf<ProjectEntity>()
                    for (i in 0 until projArr.length()) {
                        val obj = projArr.getJSONObject(i)
                        list.add(ProjectEntity(
                            id = obj.optLong("id", 0L),
                            name = obj.getString("name"),
                            description = obj.optString("description", ""),
                            colorId = obj.optString("colorId", "charcoal"),
                            emoji = obj.optString("emoji", "📁"),
                            isFavorite = obj.optBoolean("isFavorite", false),
                            isArchived = obj.optBoolean("isArchived", false),
                            orderIndex = obj.optInt("orderIndex", 0),
                            profileId = obj.optLong("profileId", 1L),
                            soundEffect = if (obj.isNull("soundEffect")) null else obj.optString("soundEffect").takeIf { it.isNotBlank() },
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.projectDao().insertProjects(list)
                }

                // 8. Labels
                val labelsArr = root.optJSONArray("labels")
                if (labelsArr != null) {
                    val list = mutableListOf<LabelEntity>()
                    for (i in 0 until labelsArr.length()) {
                        val obj = labelsArr.getJSONObject(i)
                        list.add(LabelEntity(
                            id = obj.optLong("id", 0L),
                            name = obj.getString("name"),
                            colorId = obj.optString("colorId", "charcoal"),
                            isFavorite = obj.optBoolean("isFavorite", false),
                            isArchived = obj.optBoolean("isArchived", false),
                            orderIndex = obj.optInt("orderIndex", 0),
                            profileId = obj.optLong("profileId", 1L),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.labelDao().insertLabels(list)
                }

                // 9. Tasks
                val tasksArr = root.optJSONArray("tasks")
                if (tasksArr != null) {
                    val list = mutableListOf<TaskEntity>()
                    for (i in 0 until tasksArr.length()) {
                        val obj = tasksArr.getJSONObject(i)
                        list.add(TaskEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.getString("title"),
                            emoji = obj.optString("emoji", ""),
                            description = obj.optString("description", ""),
                            category = obj.optString("category", "Habits & Daily Routine"),
                            priority = obj.optString("priority", "P3"),
                            dueDateIso = obj.optString("dueDateIso", ""),
                            dueTime = if (obj.isNull("dueTime")) null else obj.optString("dueTime"),
                            isAllDay = obj.optBoolean("isAllDay", true),
                            schedulingMode = obj.optString("schedulingMode", "DURATION"),
                            durationAmount = obj.optInt("durationAmount", 30),
                            durationUnit = obj.optString("durationUnit", "MINUTES"),
                            durationMinutes = obj.optInt("durationMinutes", 30),
                            deadlineIso = if (obj.isNull("deadlineIso")) null else obj.optString("deadlineIso"),
                            deadlineTime = if (obj.isNull("deadlineTime")) null else obj.optString("deadlineTime"),
                            recurrenceType = obj.optString("recurrenceType", "NONE"),
                            recurrenceInterval = obj.optInt("recurrenceInterval", 1),
                            recurrenceUnit = obj.optString("recurrenceUnit", "DAYS"),
                            recurrenceEndCondition = obj.optString("recurrenceEndCondition", "NEVER"),
                            recurrenceEndDateIso = if (obj.isNull("recurrenceEndDateIso")) null else obj.optString("recurrenceEndDateIso"),
                            recurrenceCount = obj.optInt("recurrenceCount", 1),
                            recurrenceWindowStartDay = if (obj.isNull("recurrenceWindowStartDay")) null else obj.optInt("recurrenceWindowStartDay"),
                            recurrenceWindowEndDay = if (obj.isNull("recurrenceWindowEndDay")) null else obj.optInt("recurrenceWindowEndDay"),
                            isOneTimeCompleted = obj.optBoolean("isOneTimeCompleted", false),
                            completedDatesJson = obj.optString("completedDatesJson", "[]"),
                            skippedDatesJson = obj.optString("skippedDatesJson", "[]"),
                            rescheduledDatesJson = obj.optString("rescheduledDatesJson", "{}"),
                            subtasksJson = obj.optString("subtasksJson", "[]"),
                            notes = obj.optString("notes", ""),
                            isReminderEnabled = obj.optBoolean("isReminderEnabled", false),
                            reminderMinutesBefore = obj.optInt("reminderMinutesBefore", 0),
                            isArchived = obj.optBoolean("isArchived", false),
                            isPaused = obj.optBoolean("isPaused", false),
                            isQuickReminder = obj.optBoolean("isQuickReminder", false),
                            projectId = if (obj.isNull("projectId")) null else obj.optLong("projectId"),
                            profileId = obj.optLong("profileId", 1L),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            // v4.0.2 (Room v27)
                            parentTaskId = if (obj.isNull("parentTaskId")) null else obj.optLong("parentTaskId"),
                            eisenhowerQuadrant = if (obj.isNull("eisenhowerQuadrant")) null else obj.optString("eisenhowerQuadrant"),
                            manualOrderIndex = obj.optInt("manualOrderIndex", 0),
                            // v4.0.3 (Room v30) Measurable Tasks
                            taskType = obj.optString("taskType", "CHECKBOX"),
                            unit = obj.optString("unit", ""),
                            targetValue = obj.optDouble("targetValue", 1.0),
                            targetOperator = obj.optString("targetOperator", "AT_LEAST"),
                            dailyValuesJson = obj.optString("dailyValuesJson", "{}"),
                            customStepPresets = obj.optString("customStepPresets", "")
                        ))
                    }
                    database.taskDao().insertTasks(list)
                }

                // 10. Task Label Cross Refs
                val xRefArr = root.optJSONArray("task_label_cross_ref")
                if (xRefArr != null) {
                    val list = mutableListOf<TaskLabelCrossRef>()
                    for (i in 0 until xRefArr.length()) {
                        val obj = xRefArr.getJSONObject(i)
                        list.add(TaskLabelCrossRef(
                            taskId = obj.getLong("taskId"),
                            labelId = obj.getLong("labelId")
                        ))
                    }
                    database.labelDao().insertOrReplaceTaskLabelCrossRefs(list)
                }

                // 11. Task Reminders
                val remArr = root.optJSONArray("task_reminders")
                if (remArr != null) {
                    val list = mutableListOf<TaskReminderEntity>()
                    for (i in 0 until remArr.length()) {
                        val obj = remArr.getJSONObject(i)
                        list.add(TaskReminderEntity(
                            id = obj.optLong("id", 0L),
                            taskId = obj.getLong("taskId"),
                            minutesBefore = obj.optInt("minutesBefore", 0),
                            customTime = if (obj.isNull("customTime")) null else obj.optString("customTime"),
                            type = obj.optString("type", "AT_DEADLINE"),
                            referenceType = obj.optString("referenceType", "DEADLINE"),
                            isEnabled = obj.optBoolean("isEnabled", true),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.taskReminderDao().insertReminders(list)
                }

                // 12. Trash Items
                val trashArr = root.optJSONArray("trash_items")
                if (trashArr != null) {
                    val list = mutableListOf<TrashItemEntity>()
                    for (i in 0 until trashArr.length()) {
                        val obj = trashArr.getJSONObject(i)
                        list.add(TrashItemEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            itemType = obj.optString("itemType", "TASK"),
                            originalId = obj.optLong("originalId", 0L),
                            title = obj.optString("title", ""),
                            subtitle = obj.optString("subtitle", ""),
                            originalPayloadJson = obj.optString("originalPayloadJson", "{}"),
                            deletedAt = obj.optLong("deletedAt", System.currentTimeMillis()),
                            expiresAt = obj.optLong("expiresAt", System.currentTimeMillis() + 30L * 24 * 3600 * 1000)
                        ))
                    }
                    database.trashDao().insertTrashItems(list)
                }

                // 13. Plans
                val plansArr = root.optJSONArray("plans")
                if (plansArr != null) {
                    val list = mutableListOf<PlanEntity>()
                    for (i in 0 until plansArr.length()) {
                        val obj = plansArr.getJSONObject(i)
                        list.add(PlanEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            title = obj.getString("title"),
                            description = obj.optString("description", ""),
                            level = obj.getString("level"),
                            startDateIso = obj.getString("startDateIso"),
                            targetDateIso = obj.getString("targetDateIso"),
                            status = obj.optString("status", "ACTIVE"),
                            manualProgress = obj.optInt("manualProgress", 0),
                            isAutoProgress = obj.optBoolean("isAutoProgress", true),
                            parentPlanId = if (obj.isNull("parentPlanId")) null else obj.optLong("parentPlanId"),
                            projectId = if (obj.isNull("projectId")) null else obj.optLong("projectId"),
                            priority = obj.optString("priority", "MEDIUM"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.planDao().insertPlans(list)
                }

                // 14. Plan Milestones
                val milestonesArr = root.optJSONArray("plan_milestones")
                if (milestonesArr != null) {
                    val list = mutableListOf<PlanMilestoneEntity>()
                    for (i in 0 until milestonesArr.length()) {
                        val obj = milestonesArr.getJSONObject(i)
                        list.add(PlanMilestoneEntity(
                            id = obj.optLong("id", 0L),
                            planId = obj.getLong("planId"),
                            title = obj.getString("title"),
                            isCompleted = obj.optBoolean("isCompleted", false),
                            orderIndex = obj.optInt("orderIndex", 0)
                        ))
                    }
                    database.planDao().insertMilestones(list)
                }

                // 15. Plan Task Cross Refs
                val planRefsArr = root.optJSONArray("plan_task_cross_refs")
                if (planRefsArr != null) {
                    val list = mutableListOf<PlanTaskCrossRef>()
                    for (i in 0 until planRefsArr.length()) {
                        val obj = planRefsArr.getJSONObject(i)
                        list.add(PlanTaskCrossRef(
                            planId = obj.getLong("planId"),
                            taskId = obj.getLong("taskId")
                        ))
                    }
                    database.planDao().insertPlanTaskCrossRefs(list)
                }

                // 16. Gamification Profiles (multi-profile array + legacy single-object fallback)
                val profArr = root.optJSONArray("gamification_profile")
                if (profArr != null) {
                    for (i in 0 until profArr.length()) {
                        val obj = profArr.getJSONObject(i)
                        database.gamificationDao().insertOrUpdateProfile(GamificationProfileEntity(
                            id = obj.optLong("id", 1L),
                            currentXp = obj.optLong("currentXp", 0L),
                            currentCoins = obj.optInt("currentCoins", 0),
                            currentLevel = obj.optInt("currentLevel", 1),
                            hunterRank = obj.optString("hunterRank", "E"),
                            streakFreezeCount = obj.optInt("streakFreezeCount", 0),
                            bestStreak = obj.optInt("bestStreak", 0),
                            lastStreakDateIso = if (obj.isNull("lastStreakDateIso")) null else obj.optString("lastStreakDateIso"),
                            streakSaverEnabled = obj.optBoolean("streakSaverEnabled", false),
                            streakSaverTime = obj.optString("streakSaverTime", "21:30"),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                } else {
                    val profObj = root.optJSONObject("gamification_profile")
                    if (profObj != null) {
                        database.gamificationDao().insertOrUpdateProfile(GamificationProfileEntity(
                            id = profObj.optLong("id", 1L),
                            currentXp = profObj.optLong("currentXp", 0L),
                            currentCoins = profObj.optInt("currentCoins", 0),
                            currentLevel = profObj.optInt("currentLevel", 1),
                            hunterRank = profObj.optString("hunterRank", "E"),
                            streakFreezeCount = profObj.optInt("streakFreezeCount", 0),
                            bestStreak = profObj.optInt("bestStreak", 0),
                            lastStreakDateIso = if (profObj.isNull("lastStreakDateIso")) null else profObj.optString("lastStreakDateIso"),
                            streakSaverEnabled = profObj.optBoolean("streakSaverEnabled", false),
                            streakSaverTime = profObj.optString("streakSaverTime", "21:30"),
                            updatedAt = profObj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                }

                // 17. XP Events
                val xpArr = root.optJSONArray("xp_events")
                if (xpArr != null) {
                    val list = mutableListOf<XpEventEntity>()
                    for (i in 0 until xpArr.length()) {
                        val obj = xpArr.getJSONObject(i)
                        list.add(XpEventEntity(
                            eventKey = obj.getString("eventKey"),
                            xpAwarded = obj.optInt("xpAwarded", 0),
                            coinsAwarded = obj.optInt("coinsAwarded", 0),
                            description = obj.optString("description", ""),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        ))
                    }
                    database.gamificationDao().insertXpEvents(list)
                }

                // 18. Achievements
                val achArr = root.optJSONArray("achievements")
                if (achArr != null) {
                    val list = mutableListOf<AchievementEntity>()
                    for (i in 0 until achArr.length()) {
                        val obj = achArr.getJSONObject(i)
                        list.add(AchievementEntity(
                            code = obj.getString("code"),
                            title = obj.optString("title", ""),
                            description = obj.optString("description", ""),
                            tier = obj.optString("tier", "BRONZE"),
                            xpReward = obj.optInt("xpReward", 0),
                            coinsReward = obj.optInt("coinsReward", 0),
                            isUnlocked = obj.optBoolean("isUnlocked", false),
                            unlockedAt = if (obj.isNull("unlockedAt")) null else obj.optLong("unlockedAt")
                        ))
                    }
                    database.gamificationDao().insertAchievements(list)
                }

                // 19. Rewards
                val rewArr = root.optJSONArray("rewards")
                if (rewArr != null) {
                    val list = mutableListOf<RewardItemEntity>()
                    for (i in 0 until rewArr.length()) {
                        val obj = rewArr.getJSONObject(i)
                        list.add(RewardItemEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.optString("title", ""),
                            description = obj.optString("description", ""),
                            coinCost = obj.optInt("coinCost", 10),
                            iconEmoji = obj.optString("iconEmoji", "🎁"),
                            isArchived = obj.optBoolean("isArchived", false),
                            redemptionCount = obj.optInt("redemptionCount", 0),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.gamificationDao().insertRewards(list)
                }

                // 20. Reward Redemptions
                val redArr = root.optJSONArray("reward_redemptions")
                if (redArr != null) {
                    val list = mutableListOf<RewardRedemptionEntity>()
                    for (i in 0 until redArr.length()) {
                        val obj = redArr.getJSONObject(i)
                        list.add(RewardRedemptionEntity(
                            id = obj.optLong("id", 0L),
                            rewardId = obj.optLong("rewardId", 0L),
                            rewardTitle = obj.optString("rewardTitle", ""),
                            coinsSpent = obj.optInt("coinsSpent", 0),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        ))
                    }
                    database.gamificationDao().insertRedemptions(list)
                }

                // 21. Medications
                val medsArr = root.optJSONArray("medications")
                if (medsArr != null) {
                    val list = mutableListOf<MedicationEntity>()
                    for (i in 0 until medsArr.length()) {
                        val obj = medsArr.getJSONObject(i)
                        list.add(MedicationEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            taskId = obj.optLong("taskId", 0L),
                            name = obj.getString("name"),
                            form = obj.optString("form", "TABLET"),
                            dosageAmount = obj.optString("dosageAmount", "1"),
                            dosageUnit = obj.optString("dosageUnit", "PILL"),
                            strength = obj.optString("strength", ""),
                            instructions = obj.optString("instructions", ""),
                            scheduleType = obj.optString("scheduleType", "DAILY"),
                            mealPeriodsJson = obj.optString("mealPeriodsJson", "[]"),
                            fixedTimesJson = obj.optString("fixedTimesJson", "[]"),
                            intervalHours = obj.optInt("intervalHours", 4),
                            intervalModel = obj.optString("intervalModel", "FIXED_SCHEDULE"),
                            intervalAnchorTime = obj.optString("intervalAnchorTime", "08:00"),
                            allowOvernight = obj.optBoolean("allowOvernight", false),
                            selectedDaysOfWeek = obj.optString("selectedDaysOfWeek", ""),
                            startDateIso = obj.optString("startDateIso", ""),
                            endDateIso = if (obj.isNull("endDateIso")) null else obj.optString("endDateIso"),
                            courseDurationDays = if (obj.isNull("courseDurationDays")) null else obj.optInt("courseDurationDays"),
                            isAsNeeded = obj.optBoolean("isAsNeeded", false),
                            isPaused = obj.optBoolean("isPaused", false),
                            reminderSound = obj.optString("reminderSound", "CHIME"),
                            alertStyle = obj.optString("alertStyle", "STANDARD"),
                            snoozeMinutes = obj.optInt("snoozeMinutes", 10),
                            followUpEnabled = obj.optBoolean("followUpEnabled", true),
                            followUpIntervalMinutes = obj.optInt("followUpIntervalMinutes", 15),
                            maxFollowUps = obj.optInt("maxFollowUps", 2),
                            privacySafeNotification = obj.optBoolean("privacySafeNotification", true),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.medicationDao().insertMedications(list)
                }

                // 22. Medication Doses
                val dosesArr = root.optJSONArray("medication_doses")
                if (dosesArr != null) {
                    val list = mutableListOf<MedicationDoseEntity>()
                    for (i in 0 until dosesArr.length()) {
                        val obj = dosesArr.getJSONObject(i)
                        list.add(MedicationDoseEntity(
                            id = obj.optLong("id", 0L),
                            medicationId = obj.getLong("medicationId"),
                            taskId = obj.optLong("taskId", 0L),
                            medicationName = obj.optString("medicationName", ""),
                            medicationForm = obj.optString("medicationForm", "TABLET"),
                            dosage = obj.optString("dosage", "1"),
                            instructions = obj.optString("instructions", ""),
                            scheduledDateIso = obj.optString("scheduledDateIso", ""),
                            scheduledTime = obj.optString("scheduledTime", "08:00"),
                            status = obj.optString("status", "SCHEDULED"),
                            actionTimestamp = if (obj.isNull("actionTimestamp")) null else obj.optLong("actionTimestamp"),
                            snoozeCount = obj.optInt("snoozeCount", 0),
                            followUpCount = obj.optInt("followUpCount", 0),
                            notes = obj.optString("notes", "")
                        ))
                    }
                    database.medicationDao().insertDoses(list)
                }

                // 23. Trackers
                val trackersArr = root.optJSONArray("trackers")
                if (trackersArr != null) {
                    val list = mutableListOf<TrackerEntity>()
                    for (i in 0 until trackersArr.length()) {
                        val obj = trackersArr.getJSONObject(i)
                        list.add(TrackerEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.getString("title"),
                            emoji = obj.optString("emoji", "📦"),
                            description = obj.optString("description", ""),
                            projectId = if (obj.isNull("projectId")) null else obj.optLong("projectId"),
                            labelIdsJson = obj.optString("labelIdsJson", "[]"),
                            customColorHex = if (obj.isNull("customColorHex")) null else obj.optLong("customColorHex"),
                            trackDuration = obj.optBoolean("trackDuration", true),
                            trackDistance = obj.optBoolean("trackDistance", false),
                            trackQuantity = obj.optBoolean("trackQuantity", false),
                            distanceUnit = obj.optString("distanceUnit", "KILOMETERS"),
                            quantityUnit = obj.optString("quantityUnit", "PIECES"),
                            customQuantityUnitName = obj.optString("customQuantityUnitName", ""),
                            inventoryPolicy = obj.optString("inventoryPolicy", "CONSUMABLE"),
                            currentStock = obj.optDouble("currentStock", 0.0),
                            emptyStock = obj.optDouble("emptyStock", 0.0),
                            isReminderEnabled = obj.optBoolean("isReminderEnabled", false),
                            reminderDaysInterval = obj.optInt("reminderDaysInterval", 30),
                            isArchived = obj.optBoolean("isArchived", false),
                            profileId = obj.optLong("profileId", 1L),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.trackerDao().insertTrackers(list)
                }

                // 24. Tracker Cycles
                val cyclesArr = root.optJSONArray("tracker_cycles")
                if (cyclesArr != null) {
                    val list = mutableListOf<UsageCycleEntity>()
                    for (i in 0 until cyclesArr.length()) {
                        val obj = cyclesArr.getJSONObject(i)
                        list.add(UsageCycleEntity(
                            id = obj.optLong("id", 0L),
                            trackerId = obj.getLong("trackerId"),
                            cycleName = obj.optString("cycleName", ""),
                            purchaseId = if (obj.isNull("purchaseId")) null else obj.optLong("purchaseId"),
                            purchaseCost = obj.optDouble("purchaseCost", 0.0),
                            startDateIso = obj.getString("startDateIso"),
                            finishDateIso = if (obj.isNull("finishDateIso")) null else obj.optString("finishDateIso"),
                            status = obj.optString("status", "ACTIVE"),
                            isPaused = obj.optBoolean("isPaused", false),
                            startOdometer = obj.optDouble("startOdometer", 0.0),
                            currentOdometer = obj.optDouble("currentOdometer", 0.0),
                            finishOdometer = if (obj.isNull("finishOdometer")) null else obj.optDouble("finishOdometer"),
                            initialQuantity = obj.optDouble("initialQuantity", 0.0),
                            remainingQuantity = obj.optDouble("remainingQuantity", 0.0),
                            notes = obj.optString("notes", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.trackerDao().insertCycles(list)
                }

                // 25. Tracker Usage Entries
                val entriesArr = root.optJSONArray("tracker_usage_entries")
                if (entriesArr != null) {
                    val list = mutableListOf<UsageEntryEntity>()
                    for (i in 0 until entriesArr.length()) {
                        val obj = entriesArr.getJSONObject(i)
                        list.add(UsageEntryEntity(
                            id = obj.optLong("id", 0L),
                            cycleId = obj.getLong("cycleId"),
                            dateIso = obj.getString("dateIso"),
                            odometerReading = obj.optDouble("odometerReading", 0.0),
                            quantityDeducted = obj.optDouble("quantityDeducted", 0.0),
                            manualRemainingQuantity = if (obj.isNull("manualRemainingQuantity")) null else obj.optDouble("manualRemainingQuantity"),
                            notes = obj.optString("notes", ""),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        ))
                    }
                    database.trackerDao().insertUsageEntries(list)
                }

                // 26. Tracker Purchases
                val purchasesArr = root.optJSONArray("tracker_purchases")
                if (purchasesArr != null) {
                    val list = mutableListOf<TrackerPurchaseEntity>()
                    for (i in 0 until purchasesArr.length()) {
                        val obj = purchasesArr.getJSONObject(i)
                        list.add(TrackerPurchaseEntity(
                            id = obj.optLong("id", 0L),
                            trackerId = obj.getLong("trackerId"),
                            purchaseDateIso = obj.getString("purchaseDateIso"),
                            quantity = obj.optDouble("quantity", 0.0),
                            unitPrice = obj.optDouble("unitPrice", 0.0),
                            totalCost = obj.optDouble("totalCost", 0.0),
                            notes = obj.optString("notes", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.trackerDao().insertPurchases(list)
                }

                // 27. Tracker Inventory Adjustments
                val adjustmentsArr = root.optJSONArray("tracker_inventory_adjustments")
                if (adjustmentsArr != null) {
                    val list = mutableListOf<InventoryAdjustmentEntity>()
                    for (i in 0 until adjustmentsArr.length()) {
                        val obj = adjustmentsArr.getJSONObject(i)
                        list.add(InventoryAdjustmentEntity(
                            id = obj.optLong("id", 0L),
                            trackerId = obj.getLong("trackerId"),
                            dateIso = obj.getString("dateIso"),
                            deltaQuantity = obj.optDouble("deltaQuantity", 0.0),
                            isRefillExchange = obj.optBoolean("isRefillExchange", false),
                            reason = obj.optString("reason", ""),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        ))
                    }
                    database.trackerDao().insertAdjustments(list)
                }

                // 28. Subscriptions
                val subsArr = root.optJSONArray("subscriptions")
                if (subsArr != null) {
                    val list = mutableListOf<SubscriptionEntity>()
                    for (i in 0 until subsArr.length()) {
                        val obj = subsArr.getJSONObject(i)
                        list.add(SubscriptionEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.getString("title"),
                            emoji = obj.optString("emoji", "💳"),
                            description = obj.optString("description", ""),
                            projectId = if (obj.isNull("projectId")) null else obj.optLong("projectId"),
                            labelIdsJson = obj.optString("labelIdsJson", "[]"),
                            customColorHex = if (obj.isNull("customColorHex")) null else obj.optLong("customColorHex"),
                            amount = obj.optDouble("amount", 0.0),
                            currency = obj.optString("currency", "₹"),
                            frequency = obj.optString("frequency", "MONTHLY"),
                            customIntervalCount = obj.optInt("customIntervalCount", 1),
                            customIntervalUnit = obj.optString("customIntervalUnit", "MONTHS"),
                            anchorDateIso = obj.getString("anchorDateIso"),
                            anchorDayOfMonth = obj.optInt("anchorDayOfMonth", 1),
                            nextRenewalDateIso = obj.optString("nextRenewalDateIso", ""),
                            missingDatePolicy = obj.optString("missingDatePolicy", "LAST_VALID_DAY"),
                            autoRenew = obj.optBoolean("autoRenew", true),
                            paymentMethod = obj.optString("paymentMethod", ""),
                            isTrial = obj.optBoolean("isTrial", false),
                            trialStartDateIso = if (obj.isNull("trialStartDateIso")) null else obj.optString("trialStartDateIso"),
                            trialEndDateIso = if (obj.isNull("trialEndDateIso")) null else obj.optString("trialEndDateIso"),
                            status = obj.optString("status", "ACTIVE"),
                            cancellationDateIso = if (obj.isNull("cancellationDateIso")) null else obj.optString("cancellationDateIso"),
                            cancellationReason = obj.optString("cancellationReason", ""),
                            reminderDaysBefore = obj.optInt("reminderDaysBefore", 3),
                            overdueReminderEnabled = obj.optBoolean("overdueReminderEnabled", true),
                            notes = obj.optString("notes", ""),
                            profileId = obj.optLong("profileId", 1L),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.subscriptionDao().insertSubscriptions(list)
                }

                // 29. Subscription Bills
                val billsArr = root.optJSONArray("subscription_bills")
                if (billsArr != null) {
                    val list = mutableListOf<BillingOccurrenceEntity>()
                    for (i in 0 until billsArr.length()) {
                        val obj = billsArr.getJSONObject(i)
                        list.add(BillingOccurrenceEntity(
                            id = obj.optLong("id", 0L),
                            subscriptionId = obj.getLong("subscriptionId"),
                            dueDateIso = obj.getString("dueDateIso"),
                            expectedAmount = obj.optDouble("expectedAmount", 0.0),
                            currency = obj.optString("currency", "₹"),
                            status = obj.optString("status", "UNPAID"),
                            notes = obj.optString("notes", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.subscriptionDao().insertBills(list)
                }

                // 30. Subscription Payments
                val paymentsArr = root.optJSONArray("subscription_payments")
                if (paymentsArr != null) {
                    val list = mutableListOf<SubscriptionPaymentEntity>()
                    for (i in 0 until paymentsArr.length()) {
                        val obj = paymentsArr.getJSONObject(i)
                        list.add(SubscriptionPaymentEntity(
                            id = obj.optLong("id", 0L),
                            billId = obj.getLong("billId"),
                            subscriptionId = obj.getLong("subscriptionId"),
                            amountPaid = obj.optDouble("amountPaid", 0.0),
                            paymentDateIso = obj.getString("paymentDateIso"),
                            paymentMethod = obj.optString("paymentMethod", ""),
                            transactionRef = obj.optString("transactionRef", ""),
                            notes = obj.optString("notes", ""),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        ))
                    }
                    database.subscriptionDao().insertPayments(list)
                }

                // 31. Subscription Price History
                val phArr = root.optJSONArray("subscription_price_history")
                if (phArr != null) {
                    val list = mutableListOf<PriceHistoryEntity>()
                    for (i in 0 until phArr.length()) {
                        val obj = phArr.getJSONObject(i)
                        list.add(PriceHistoryEntity(
                            id = obj.optLong("id", 0L),
                            subscriptionId = obj.getLong("subscriptionId"),
                            oldAmount = obj.optDouble("oldAmount", 0.0),
                            newAmount = obj.optDouble("newAmount", 0.0),
                            effectiveDateIso = obj.getString("effectiveDateIso"),
                            reason = obj.optString("reason", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.subscriptionDao().insertPriceHistories(list)
                }

                // 32. Project Workspace Items
                val wsItemsArr = root.optJSONArray("project_workspace_items")
                if (wsItemsArr != null) {
                    val list = mutableListOf<ProjectWorkspaceItemEntity>()
                    for (i in 0 until wsItemsArr.length()) {
                        val obj = wsItemsArr.getJSONObject(i)
                        list.add(ProjectWorkspaceItemEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            projectId = obj.getLong("projectId"),
                            title = obj.getString("title"),
                            status = obj.optString("status", "NOT_STARTED"),
                            progress = obj.optInt("progress", 0),
                            category = obj.optString("category", "Feature"),
                            version = obj.optString("version", "V1"),
                            dueDateIso = if (obj.has("dueDateIso") && !obj.isNull("dueDateIso")) obj.getString("dueDateIso") else null,
                            notes = obj.optString("notes", ""),
                            priority = obj.optString("priority", "P2"),
                            customPropertiesJson = obj.optString("customPropertiesJson", "{}"),
                            orderIndex = obj.optInt("orderIndex", 0),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.projectWorkspaceDao().insertItems(list)
                }

                // 33. Project Workspace Views
                val wsViewsArr = root.optJSONArray("project_workspace_views")
                if (wsViewsArr != null) {
                    val list = mutableListOf<ProjectWorkspaceViewEntity>()
                    for (i in 0 until wsViewsArr.length()) {
                        val obj = wsViewsArr.getJSONObject(i)
                        list.add(ProjectWorkspaceViewEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            projectId = obj.getLong("projectId"),
                            name = obj.getString("name"),
                            viewType = obj.optString("viewType", "TABLE"),
                            filterStatus = if (obj.has("filterStatus") && !obj.isNull("filterStatus")) obj.getString("filterStatus") else null,
                            filterCategory = if (obj.has("filterCategory") && !obj.isNull("filterCategory")) obj.getString("filterCategory") else null,
                            filterVersion = if (obj.has("filterVersion") && !obj.isNull("filterVersion")) obj.getString("filterVersion") else null,
                            sortBy = obj.optString("sortBy", "orderIndex"),
                            sortAscending = obj.optBoolean("sortAscending", true),
                            groupBy = obj.optString("groupBy", "status"),
                            visiblePropertiesJson = obj.optString("visiblePropertiesJson", "[\"status\",\"progress\",\"category\",\"version\",\"dueDate\"]"),
                            isDefault = obj.optBoolean("isDefault", false),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.projectWorkspaceDao().insertViews(list)
                }

                // 34. Project Custom Statuses
                val customStatusesArr = root.optJSONArray("project_custom_statuses")
                if (customStatusesArr != null) {
                    val list = mutableListOf<ProjectCustomStatusEntity>()
                    for (i in 0 until customStatusesArr.length()) {
                        val obj = customStatusesArr.getJSONObject(i)
                        list.add(ProjectCustomStatusEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            projectId = obj.getLong("projectId"),
                            name = obj.getString("name"),
                            colorHex = obj.optLong("colorHex", 4282168054L),
                            orderIndex = obj.optInt("orderIndex", 0)
                        ))
                    }
                    database.projectWorkspaceDao().insertCustomStatuses(list)
                }

                // 35. Project Custom Properties
                val customPropsArr = root.optJSONArray("project_custom_properties")
                if (customPropsArr != null) {
                    val list = mutableListOf<ProjectCustomPropertyEntity>()
                    for (i in 0 until customPropsArr.length()) {
                        val obj = customPropsArr.getJSONObject(i)
                        list.add(ProjectCustomPropertyEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            projectId = obj.getLong("projectId"),
                            name = obj.optString("name", "Field"),
                            propertyType = obj.optString("propertyType", "TEXT"),
                            optionsJson = obj.optString("optionsJson", "[]"),
                            isVisible = obj.optBoolean("isVisible", true),
                            orderIndex = obj.optInt("orderIndex", 0)
                        ))
                    }
                    database.projectWorkspaceDao().insertCustomProperties(list)
                }

                // 36. Glossary Packs
                val glossaryPacksArr = root.optJSONArray("glossary_packs")
                if (glossaryPacksArr != null) {
                    val list = mutableListOf<GlossaryPackEntity>()
                    for (i in 0 until glossaryPacksArr.length()) {
                        val obj = glossaryPacksArr.getJSONObject(i)
                        list.add(GlossaryPackEntity(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            description = obj.optString("description", ""),
                            category = obj.optString("category", "General"),
                            version = obj.optInt("version", 1),
                            author = obj.optString("author", "LifeOS Community"),
                            itemCount = obj.optInt("itemCount", 0),
                            sha256 = obj.optString("sha256", ""),
                            isInstalled = obj.optBoolean("isInstalled", true),
                            installedAt = obj.optLong("installedAt", System.currentTimeMillis()),
                            sizeBytes = obj.optLong("sizeBytes", 0L)
                        ))
                    }
                    database.glossaryDao().insertPacks(list)
                }

                // 37. Glossary Items
                val glossaryItemsArr = root.optJSONArray("glossary_items")
                if (glossaryItemsArr != null) {
                    val list = mutableListOf<GlossaryItemEntity>()
                    for (i in 0 until glossaryItemsArr.length()) {
                        val obj = glossaryItemsArr.getJSONObject(i)
                        list.add(GlossaryItemEntity(
                            id = obj.optLong("id", 0L),
                            packId = obj.getString("packId"),
                            term = obj.getString("term"),
                            phonetic = if (obj.has("phonetic") && !obj.isNull("phonetic")) obj.getString("phonetic") else null,
                            category = obj.getString("category"),
                            definition = obj.getString("definition"),
                            detailedExplanation = obj.optString("detailedExplanation", ""),
                            examplesJson = obj.optString("examplesJson", "[]"),
                            relatedTermsJson = obj.optString("relatedTermsJson", "[]"),
                            tagsJson = obj.optString("tagsJson", "[]"),
                            isBookmarked = obj.optBoolean("isBookmarked", false),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.glossaryDao().insertItems(list)
                }

                // 38. Glossary User Data
                val glossaryUserDataArr = root.optJSONArray("glossary_user_data")
                if (glossaryUserDataArr != null) {
                    val list = mutableListOf<GlossaryUserDataEntity>()
                    for (i in 0 until glossaryUserDataArr.length()) {
                        val obj = glossaryUserDataArr.getJSONObject(i)
                        list.add(GlossaryUserDataEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            termId = obj.getLong("termId"),
                            isBookmarked = obj.optBoolean("isBookmarked", false),
                            personalNote = obj.optString("personalNote", ""),
                            lastViewedAt = obj.optLong("lastViewedAt", 0L),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                            isPurchased = obj.optBoolean("isPurchased", false),
                            purchasedAt = obj.optLong("purchasedAt", 0L),
                            learningStatus = obj.optString("learningStatus", "NOT_STARTED"),
                            studyGoal = obj.optString("studyGoal", ""),
                            practiceCount = obj.optInt("practiceCount", 0),
                            lastPracticedAt = obj.optLong("lastPracticedAt", 0L)
                        ))
                    }
                    database.glossaryDao().insertUserDataList(list)
                }

                // 38b. Learning Categories & Glossary Learning Associations
                val learningCategoriesArr = root.optJSONArray("learning_categories")
                if (learningCategoriesArr != null) {
                    val list = mutableListOf<LearningCategoryEntity>()
                    for (i in 0 until learningCategoriesArr.length()) {
                        val obj = learningCategoriesArr.getJSONObject(i)
                        list.add(LearningCategoryEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            name = obj.getString("name"),
                            normalizedKey = obj.optString("normalizedKey", obj.getString("name").trim().lowercase()),
                            isBuiltIn = obj.optBoolean("isBuiltIn", false),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.glossaryDao().insertLearningCategories(list)
                }

                val learningAssociationsArr = root.optJSONArray("glossary_learning_associations")
                if (learningAssociationsArr != null) {
                    val list = mutableListOf<GlossaryLearningAssociationEntity>()
                    for (i in 0 until learningAssociationsArr.length()) {
                        val obj = learningAssociationsArr.getJSONObject(i)
                        list.add(GlossaryLearningAssociationEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            termId = obj.getLong("termId"),
                            categoryId = obj.getLong("categoryId"),
                            plannedNotes = obj.optString("plannedNotes", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.glossaryDao().insertAssociations(list)
                }

                // 38c. Life Roadmap: Life Milestones & Dreams
                val lifeMilestonesArr = root.optJSONArray("life_milestones")
                if (lifeMilestonesArr != null) {
                    val list = mutableListOf<LifeMilestoneEntity>()
                    for (i in 0 until lifeMilestonesArr.length()) {
                        val obj = lifeMilestonesArr.getJSONObject(i)
                        list.add(LifeMilestoneEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            title = obj.getString("title"),
                            description = obj.optString("description", ""),
                            category = obj.optString("category", "Personal"),
                            targetDateIso = if (obj.isNull("targetDateIso")) null else obj.optString("targetDateIso"),
                            timeHorizon = obj.optString("timeHorizon", "THIS_YEAR"),
                            status = obj.optString("status", "PLANNED"),
                            progressPercent = obj.optInt("progressPercent", 0),
                            notes = obj.optString("notes", ""),
                            linkedProjectId = if (obj.isNull("linkedProjectId")) null else obj.optLong("linkedProjectId"),
                            linkedPlanId = if (obj.isNull("linkedPlanId")) null else obj.optLong("linkedPlanId"),
                            sourceDreamId = if (obj.isNull("sourceDreamId")) null else obj.optLong("sourceDreamId"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.lifeRoadmapDao().insertMilestones(list)
                }

                val lifeDreamsArr = root.optJSONArray("life_dreams")
                if (lifeDreamsArr != null) {
                    val list = mutableListOf<LifeDreamEntity>()
                    for (i in 0 until lifeDreamsArr.length()) {
                        val obj = lifeDreamsArr.getJSONObject(i)
                        list.add(LifeDreamEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            title = obj.getString("title"),
                            description = obj.optString("description", ""),
                            category = obj.optString("category", "Personal"),
                            desiredHorizon = obj.optString("desiredHorizon", "ONE_TO_THREE_YEARS"),
                            targetDateIso = if (obj.isNull("targetDateIso")) null else obj.optString("targetDateIso"),
                            notes = obj.optString("notes", ""),
                            inspiration = obj.optString("inspiration", ""),
                            convertedMilestoneId = if (obj.isNull("convertedMilestoneId")) null else obj.optLong("convertedMilestoneId"),
                            convertedPlanId = if (obj.isNull("convertedPlanId")) null else obj.optLong("convertedPlanId"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.lifeRoadmapDao().insertDreams(list)
                }

                // 38d. Scheduled Productivity Reports & Configs
                val reportConfigsArr = root.optJSONArray("scheduled_report_configs")
                if (reportConfigsArr != null) {
                    val list = mutableListOf<ScheduledReportConfigEntity>()
                    for (i in 0 until reportConfigsArr.length()) {
                        val obj = reportConfigsArr.getJSONObject(i)
                        list.add(ScheduledReportConfigEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            frequency = obj.getString("frequency"),
                            isEnabled = obj.optBoolean("isEnabled", false),
                            deliveryTime = obj.optString("deliveryTime", "20:00"),
                            weeklyDayOfWeek = obj.optInt("weeklyDayOfWeek", 7),
                            monthlyDayOfMonth = obj.optInt("monthlyDayOfMonth", 1),
                            quarterStartMonth = obj.optInt("quarterStartMonth", 1),
                            yearStartMonth = obj.optInt("yearStartMonth", 1),
                            retentionDays = if (obj.isNull("retentionDays")) null else obj.optInt("retentionDays"),
                            lastGeneratedPeriodKey = if (obj.isNull("lastGeneratedPeriodKey")) null else obj.optString("lastGeneratedPeriodKey"),
                            lastNotifiedPeriodKey = if (obj.isNull("lastNotifiedPeriodKey")) null else obj.optString("lastNotifiedPeriodKey"),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        ))
                    }
                    database.scheduledReportDao().insertConfigs(list)
                }

                val generatedReportsArr = root.optJSONArray("generated_productivity_reports")
                if (generatedReportsArr != null) {
                    val list = mutableListOf<GeneratedProductivityReportEntity>()
                    for (i in 0 until generatedReportsArr.length()) {
                        val obj = generatedReportsArr.getJSONObject(i)
                        list.add(GeneratedProductivityReportEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            frequency = obj.getString("frequency"),
                            periodKey = obj.getString("periodKey"),
                            periodLabel = obj.optString("periodLabel", ""),
                            startDateIso = obj.optString("startDateIso", ""),
                            endDateIso = obj.optString("endDateIso", ""),
                            title = obj.optString("title", ""),
                            summaryText = obj.optString("summaryText", ""),
                            payloadJson = obj.optString("payloadJson", "{}"),
                            overallScorePercent = obj.optInt("overallScorePercent", 0),
                            hasData = obj.optBoolean("hasData", false),
                            isRead = obj.optBoolean("isRead", false),
                            generatedAt = obj.optLong("generatedAt", System.currentTimeMillis()),
                            expiresAt = if (obj.isNull("expiresAt")) null else obj.optLong("expiresAt")
                        ))
                    }
                    database.scheduledReportDao().insertReports(list)
                }

                // 39. MCP Servers
                val mcpServersArr = root.optJSONArray("mcp_servers")
                if (mcpServersArr != null) {
                    val list = mutableListOf<McpServerEntity>()
                    for (i in 0 until mcpServersArr.length()) {
                        val obj = mcpServersArr.getJSONObject(i)
                        list.add(McpServerEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            name = obj.getString("name"),
                            endpoint = obj.getString("endpoint"),
                            transport = obj.optString("transport", "HTTP_SSE"),
                            authToken = if (obj.has("authToken") && !obj.isNull("authToken")) obj.getString("authToken") else null,
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        ))
                    }
                    database.mcpDao().insertServers(list)
                }

                // 40. MCP Security Audit Logs
                val auditLogsArr = root.optJSONArray("mcp_audit_logs")
                if (auditLogsArr != null) {
                    val list = mutableListOf<McpAuditLogEntity>()
                    for (i in 0 until auditLogsArr.length()) {
                        val obj = auditLogsArr.getJSONObject(i)
                        list.add(McpAuditLogEntity(
                            id = obj.optLong("id", 0L),
                            profileId = obj.optLong("profileId", 1L),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            direction = obj.optString("direction", "OUTBOUND"),
                            eventType = obj.optString("eventType", "TOOL_CALL"),
                            toolOrResource = obj.optString("toolOrResource", ""),
                            details = obj.optString("details", ""),
                            status = obj.optString("status", "SUCCESS")
                        ))
                    }
                    database.mcpDao().insertAuditLogs(list)
                }

                // 46-53. LifeOS v4.0.2 (Room v27) Tables — extracted to avoid JVM 64KB invokeSuspend limit
                restoreV402Entities(database, root)
            }

            return@withContext RestoreResult.Success(summary.totalRecords, summary)
        } catch (e: Exception) {
            return@withContext RestoreResult.Error("Restore transaction failed: ${e.message}", e)
        }
    }

    /**
     * Legacy import function maintained for backward-compatibility with existing tests and callers.
     */
    suspend fun importData(database: AppDatabase, jsonStr: String): Boolean = withContext(Dispatchers.IO) {
        val result = restoreData(database, jsonStr, null)
        result is RestoreResult.Success
    }

    suspend fun importFromStream(
        database: AppDatabase,
        inputStream: InputStream,
        context: Context? = null
    ): RestoreResult = withContext(Dispatchers.IO) {
        val jsonStr = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        restoreData(database, jsonStr, context)
    }

    suspend fun validateFromStream(inputStream: InputStream): ValidationResult = withContext(Dispatchers.IO) {
        val jsonStr = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        validateBackup(jsonStr)
    }

    private suspend fun exportExtendedEntities(
        database: AppDatabase,
        root: JSONObject,
        entityCounts: MutableMap<String, Int>
    ) {
        val mcpServers = database.mcpDao().getAllServers()
        entityCounts["mcp_servers"] = mcpServers.size
        val mcpServersArr = JSONArray()
        mcpServers.forEach { s ->
            mcpServersArr.put(JSONObject().apply {
                put("id", s.id); put("profileId", s.profileId); put("name", s.name)
                put("endpoint", s.endpoint); put("transport", s.transport)
                put("authToken", s.authToken ?: JSONObject.NULL); put("createdAt", s.createdAt)
            })
        }
        root.put("mcp_servers", mcpServersArr)

        val auditLogs = database.mcpDao().getAllAuditLogs()
        entityCounts["mcp_audit_logs"] = auditLogs.size
        val auditLogsArr = JSONArray()
        auditLogs.forEach { al ->
            auditLogsArr.put(JSONObject().apply {
                put("id", al.id); put("profileId", al.profileId); put("timestamp", al.timestamp)
                put("direction", al.direction); put("eventType", al.eventType)
                put("toolOrResource", al.toolOrResource); put("details", al.details); put("status", al.status)
            })
        }
        root.put("mcp_audit_logs", auditLogsArr)

        val securityConfigs = database.profileSecurityDao().getAllSecurityConfigs()
        entityCounts["profile_security"] = securityConfigs.size
        val securityArr = JSONArray()
        securityConfigs.forEach { sec ->
            securityArr.put(JSONObject().apply {
                put("profileId", sec.profileId); put("isLockEnabled", sec.isLockEnabled)
                put("authMethod", sec.authMethod); put("credentialHash", sec.credentialHash)
                put("salt", sec.salt); put("biometricEnabled", sec.biometricEnabled)
                put("autoLockTimeoutSeconds", sec.autoLockTimeoutSeconds)
                put("failedAttempts", sec.failedAttempts)
                put("lockoutUntilEpochMs", sec.lockoutUntilEpochMs); put("updatedAt", sec.updatedAt)
            })
        }
        root.put("profile_security", securityArr)

        val shifts = database.shiftDao().getAllShiftsList()
        entityCounts["shifts"] = shifts.size
        val shiftsArr = JSONArray()
        shifts.forEach { sh ->
            shiftsArr.put(JSONObject().apply {
                put("id", sh.id); put("profileId", sh.profileId); put("name", sh.name)
                put("colorHex", sh.colorHex); put("startTime", sh.startTime); put("endTime", sh.endTime)
                put("wakeUpTime", sh.wakeUpTime); put("sleepTime", sh.sleepTime); put("isOvernight", sh.isOvernight)
                put("shiftHabitIdsJson", sh.shiftHabitIdsJson); put("shiftTaskTitlesJson", sh.shiftTaskTitlesJson)
                put("notes", sh.notes); put("createdAt", sh.createdAt); put("updatedAt", sh.updatedAt)
            })
        }
        root.put("shifts", shiftsArr)

        val shiftRotations = database.shiftDao().getAllRotationsList()
        entityCounts["shift_rotations"] = shiftRotations.size
        val rotationsArr = JSONArray()
        shiftRotations.forEach { rot ->
            rotationsArr.put(JSONObject().apply {
                put("id", rot.id); put("profileId", rot.profileId); put("name", rot.name)
                put("rotationType", rot.rotationType); put("startDateIso", rot.startDateIso)
                put("cycleLengthDays", rot.cycleLengthDays); put("patternJson", rot.patternJson)
                put("isActive", rot.isActive); put("createdAt", rot.createdAt); put("updatedAt", rot.updatedAt)
            })
        }
        root.put("shift_rotations", rotationsArr)

        val shiftAssignments = database.shiftDao().getAllAssignmentsList()
        entityCounts["shift_assignments"] = shiftAssignments.size
        val assignmentsArr = JSONArray()
        shiftAssignments.forEach { sa ->
            assignmentsArr.put(JSONObject().apply {
                put("id", sa.id); put("profileId", sa.profileId)
                put("shiftId", sa.shiftId ?: JSONObject.NULL); put("dateIso", sa.dateIso)
                put("actualStartTime", sa.actualStartTime ?: JSONObject.NULL)
                put("actualEndTime", sa.actualEndTime ?: JSONObject.NULL)
                put("actualWakeUpTime", sa.actualWakeUpTime ?: JSONObject.NULL)
                put("actualSleepTime", sa.actualSleepTime ?: JSONObject.NULL)
                put("isException", sa.isException); put("exceptionType", sa.exceptionType)
                put("exceptionNotes", sa.exceptionNotes); put("overtimeHours", sa.overtimeHours)
                put("isCompleted", sa.isCompleted); put("notes", sa.notes)
                put("createdAt", sa.createdAt); put("updatedAt", sa.updatedAt)
            })
        }
        root.put("shift_assignments", assignmentsArr)

        val giveGetTx = database.giveGetDao().getAllTransactionsList()
        entityCounts["give_get_transactions"] = giveGetTx.size
        val giveGetArr = JSONArray()
        giveGetTx.forEach { tx ->
            giveGetArr.put(JSONObject().apply {
                put("id", tx.id); put("profileId", tx.profileId); put("type", tx.type)
                put("personName", tx.personName)
                put("personContactId", tx.personContactId ?: JSONObject.NULL)
                put("personPhoneNumber", tx.personPhoneNumber ?: JSONObject.NULL)
                put("amount", tx.amount); put("returnedAmount", tx.returnedAmount)
                put("itemDescription", tx.itemDescription); put("dateIso", tx.dateIso)
                put("expectedReturnDateIso", tx.expectedReturnDateIso ?: JSONObject.NULL)
                put("actualReturnDateIso", tx.actualReturnDateIso ?: JSONObject.NULL)
                put("status", tx.status); put("notes", tx.notes)
                put("hasReminder", tx.hasReminder); put("reminderDaysBefore", tx.reminderDaysBefore)
                put("createdAt", tx.createdAt); put("updatedAt", tx.updatedAt)
            })
        }
        root.put("give_get_transactions", giveGetArr)
    }

    private suspend fun exportV402Entities(
        database: AppDatabase,
        root: JSONObject,
        entityCounts: MutableMap<String, Int>
    ) {
        val savedFilters = database.savedTaskFilterDao().getAllFiltersList()
        entityCounts["saved_task_filters"] = savedFilters.size
        root.put("saved_task_filters", JSONArray().apply {
            savedFilters.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id); put("profileId", f.profileId); put("name", f.name)
                    put("logicOperator", f.logicOperator); put("conditionsJson", f.conditionsJson)
                    put("sortMode", f.sortMode); put("groupMode", f.groupMode)
                    put("isPinned", f.isPinned); put("createdAt", f.createdAt)
                })
            }
        })

        val shoppingLists = database.shoppingDao().getAllListsList()
        entityCounts["shopping_lists"] = shoppingLists.size
        root.put("shopping_lists", JSONArray().apply {
            shoppingLists.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("profileId", l.profileId); put("name", l.name)
                    put("description", l.description); put("budgetLimit", l.budgetLimit ?: JSONObject.NULL)
                    put("currency", l.currency); put("isArchived", l.isArchived)
                    put("orderIndex", l.orderIndex); put("createdAt", l.createdAt); put("updatedAt", l.updatedAt)
                })
            }
        })

        val shoppingItems = database.shoppingDao().getAllItemsList()
        entityCounts["shopping_items"] = shoppingItems.size
        root.put("shopping_items", JSONArray().apply {
            shoppingItems.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id); put("profileId", item.profileId); put("listId", item.listId)
                    put("name", item.name); put("description", item.description)
                    put("category", item.category); put("customCategory", item.customCategory)
                    put("priority", item.priority); put("quantity", item.quantity)
                    put("purchasedQuantity", item.purchasedQuantity); put("unit", item.unit)
                    put("customUnit", item.customUnit); put("estimatedUnitPrice", item.estimatedUnitPrice)
                    put("actualUnitPrice", item.actualUnitPrice ?: JSONObject.NULL)
                    put("isPurchased", item.isPurchased); put("purchasedAt", item.purchasedAt ?: JSONObject.NULL)
                    put("store", item.store); put("notes", item.notes)
                    put("targetDateIso", item.targetDateIso ?: JSONObject.NULL)
                    put("orderIndex", item.orderIndex); put("createdAt", item.createdAt); put("updatedAt", item.updatedAt)
                })
            }
        })

        val focusSessions = database.focusDao().getAllSessionsList()
        entityCounts["focus_sessions"] = focusSessions.size
        root.put("focus_sessions", JSONArray().apply {
            focusSessions.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("profileId", s.profileId); put("mode", s.mode)
                    put("linkedTaskId", s.linkedTaskId ?: JSONObject.NULL)
                    put("linkedHabitId", s.linkedHabitId ?: JSONObject.NULL)
                    put("obsessionId", s.obsessionId ?: JSONObject.NULL)
                    put("label", s.label); put("plannedDurationSeconds", s.plannedDurationSeconds)
                    put("actualFocusedSeconds", s.actualFocusedSeconds); put("strictMode", s.strictMode)
                    put("status", s.status); put("startedAtEpochMs", s.startedAtEpochMs)
                    put("endedAtEpochMs", s.endedAtEpochMs); put("dateIso", s.dateIso)
                })
            }
        })

        val freezeTx = database.streakFreezeDao().getAllTransactionsList()
        entityCounts["streak_freeze_transactions"] = freezeTx.size
        root.put("streak_freeze_transactions", JSONArray().apply {
            freezeTx.forEach { tx ->
                put(JSONObject().apply {
                    put("id", tx.id); put("profileId", tx.profileId); put("eventKey", tx.eventKey)
                    put("delta", tx.delta); put("reason", tx.reason)
                    put("dateIso", tx.dateIso); put("timestamp", tx.timestamp)
                })
            }
        })

        val recharges = database.mobileRechargeDao().getAllRechargesList()
        entityCounts["mobile_recharges"] = recharges.size
        root.put("mobile_recharges", JSONArray().apply {
            recharges.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("profileId", r.profileId); put("operatorName", r.operatorName)
                    put("simLabel", r.simLabel); put("phoneNumber", r.phoneNumber ?: JSONObject.NULL)
                    put("amount", r.amount); put("currency", r.currency)
                    put("rechargeDateIso", r.rechargeDateIso); put("validityDays", r.validityDays)
                    put("expiryDateIso", r.expiryDateIso); put("dataQuota", r.dataQuota)
                    put("voiceDetails", r.voiceDetails); put("smsDetails", r.smsDetails)
                    put("reminderDaysBefore", r.reminderDaysBefore); put("isActive", r.isActive)
                    put("notes", r.notes); put("createdAt", r.createdAt); put("updatedAt", r.updatedAt)
                })
            }
        })

        val sleepLogs = database.sleepLogDao().getAllSleepLogsList()
        entityCounts["sleep_logs"] = sleepLogs.size
        root.put("sleep_logs", JSONArray().apply {
            sleepLogs.forEach { sl ->
                put(JSONObject().apply {
                    put("id", sl.id); put("profileId", sl.profileId); put("dateIso", sl.dateIso)
                    put("bedTimeIso", sl.bedTimeIso); put("wakeTimeIso", sl.wakeTimeIso)
                    put("durationMinutes", sl.durationMinutes); put("qualityRating", sl.qualityRating)
                    put("notes", sl.notes); put("tagsJson", sl.tagsJson); put("source", sl.source)
                    put("isEstimateConfirmed", sl.isEstimateConfirmed)
                    put("createdAt", sl.createdAt); put("updatedAt", sl.updatedAt)
                })
            }
        })

        val calcHist = database.calculatorHistoryDao().getAllHistoryList()
        entityCounts["calculator_history"] = calcHist.size
        root.put("calculator_history", JSONArray().apply {
            calcHist.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("profileId", c.profileId); put("mode", c.mode)
                    put("expression", c.expression); put("result", c.result); put("timestamp", c.timestamp)
                })
            }
        })

        // Obsession Mode (Room v28)
        val obsProfiles = database.obsessionDao().getAllProfilesList()
        entityCounts["obsession_profiles"] = obsProfiles.size
        root.put("obsession_profiles", JSONArray().apply {
            obsProfiles.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("profileId", p.profileId); put("title", p.title)
                    put("description", p.description); put("category", p.category)
                    put("motivation", p.motivation); put("emoji", p.emoji)
                    put("accentColorHex", p.accentColorHex)
                    put("startDateIso", p.startDateIso); put("targetDateIso", p.targetDateIso)
                    put("durationDays", p.durationDays); put("isPrimary", p.isPrimary)
                    put("status", p.status)
                    put("dailyFocusTargetMinutes", p.dailyFocusTargetMinutes)
                    put("weeklyFocusTargetMinutes", p.weeklyFocusTargetMinutes)
                    put("maxDailyFocusWarningMinutes", p.maxDailyFocusWarningMinutes)
                    put("sleepTargetMinutes", p.sleepTargetMinutes)
                    put("pausedAtEpochMs", p.pausedAtEpochMs ?: JSONObject.NULL)
                    put("totalPausedDays", p.totalPausedDays)
                    put("completedAtEpochMs", p.completedAtEpochMs ?: JSONObject.NULL)
                    put("createdAt", p.createdAt); put("updatedAt", p.updatedAt)
                })
            }
        })

        val obsCommitments = database.obsessionDao().getAllCommitmentsList()
        entityCounts["obsession_commitments"] = obsCommitments.size
        root.put("obsession_commitments", JSONArray().apply {
            obsCommitments.forEach { cm ->
                put(JSONObject().apply {
                    put("id", cm.id); put("profileId", cm.profileId)
                    put("obsessionId", cm.obsessionId); put("entityType", cm.entityType)
                    put("linkedEntityId", cm.linkedEntityId)
                    put("isNonNegotiable", cm.isNonNegotiable)
                    put("scheduleType", cm.scheduleType); put("scheduleDaysCsv", cm.scheduleDaysCsv)
                    put("orderIndex", cm.orderIndex); put("createdAt", cm.createdAt)
                })
            }
        })

        val obsMilestones = database.obsessionDao().getAllMilestonesList()
        entityCounts["obsession_milestones"] = obsMilestones.size
        root.put("obsession_milestones", JSONArray().apply {
            obsMilestones.forEach { ms ->
                put(JSONObject().apply {
                    put("id", ms.id); put("profileId", ms.profileId)
                    put("obsessionId", ms.obsessionId); put("title", ms.title)
                    put("notes", ms.notes)
                    put("targetDateIso", ms.targetDateIso ?: JSONObject.NULL)
                    put("isCompleted", ms.isCompleted)
                    put("completedAtEpochMs", ms.completedAtEpochMs ?: JSONObject.NULL)
                    put("orderIndex", ms.orderIndex)
                    put("createdAt", ms.createdAt); put("updatedAt", ms.updatedAt)
                })
            }
        })

        // Room v31: custom_challenges & record_breakers
        val customChallenges = database.customChallengeDao().getAllChallengesList()
        entityCounts["custom_challenges"] = customChallenges.size
        root.put("custom_challenges", JSONArray().apply {
            customChallenges.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("profileId", c.profileId); put("title", c.title)
                    put("emoji", c.emoji); put("startDateIso", c.startDateIso)
                    put("targetDays", c.targetDays); put("status", c.status)
                    put("rulesJson", c.rulesJson); put("dailyLogsJson", c.dailyLogsJson)
                    put("createdAt", c.createdAt); put("updatedAt", c.updatedAt)
                })
            }
        })

        val recordBreakers = database.recordBreakerDao().getAllRecordsList()
        entityCounts["record_breakers"] = recordBreakers.size
        root.put("record_breakers", JSONArray().apply {
            recordBreakers.forEach { rb ->
                put(JSONObject().apply {
                    put("id", rb.id); put("profileId", rb.profileId); put("name", rb.name)
                    put("emoji", rb.emoji); put("bestDurationMs", rb.bestDurationMs)
                    put("lastDurationMs", rb.lastDurationMs); put("totalAttempts", rb.totalAttempts)
                    put("historyJson", rb.historyJson)
                    put("linkedEntityType", rb.linkedEntityType ?: JSONObject.NULL)
                    put("linkedEntityId", rb.linkedEntityId ?: JSONObject.NULL)
                    put("createdAt", rb.createdAt); put("updatedAt", rb.updatedAt)
                })
            }
        })
    }

    private suspend fun restoreV402Entities(database: AppDatabase, root: JSONObject) {
        root.optJSONArray("saved_task_filters")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(SavedTaskFilterEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        name = o.getString("name"), logicOperator = o.optString("logicOperator", "AND"),
                        conditionsJson = o.optString("conditionsJson", "[]"),
                        sortMode = o.optString("sortMode", "DUE_DATE"),
                        groupMode = o.optString("groupMode", "NONE"),
                        isPinned = o.optBoolean("isPinned", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    ))
                }
            }
            database.savedTaskFilterDao().insertFilters(list)
        }

        root.optJSONArray("shopping_lists")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(ShoppingListEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        name = o.getString("name"), description = o.optString("description", ""),
                        budgetLimit = if (o.isNull("budgetLimit")) null else o.optDouble("budgetLimit"),
                        currency = o.optString("currency", "₹"),
                        isArchived = o.optBoolean("isArchived", false),
                        orderIndex = o.optInt("orderIndex", 0),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    ))
                }
            }
            database.shoppingDao().insertLists(list)
        }

        root.optJSONArray("shopping_items")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(ShoppingItemEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        listId = o.getLong("listId"), name = o.getString("name"),
                        description = o.optString("description", ""),
                        category = o.optString("category", "GROCERIES"),
                        customCategory = o.optString("customCategory", ""),
                        priority = o.optString("priority", "MEDIUM"),
                        quantity = o.optDouble("quantity", 1.0),
                        purchasedQuantity = o.optDouble("purchasedQuantity", 0.0),
                        unit = o.optString("unit", "PIECES"),
                        customUnit = o.optString("customUnit", ""),
                        estimatedUnitPrice = o.optDouble("estimatedUnitPrice", 0.0),
                        actualUnitPrice = if (o.isNull("actualUnitPrice")) null else o.optDouble("actualUnitPrice"),
                        isPurchased = o.optBoolean("isPurchased", false),
                        purchasedAt = if (o.isNull("purchasedAt")) null else o.optLong("purchasedAt"),
                        store = o.optString("store", ""), notes = o.optString("notes", ""),
                        targetDateIso = if (o.isNull("targetDateIso")) null else o.optString("targetDateIso"),
                        orderIndex = o.optInt("orderIndex", 0),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    ))
                }
            }
            database.shoppingDao().insertItems(list)
        }

        root.optJSONArray("focus_sessions")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(FocusSessionEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        mode = o.optString("mode", "POMODORO"),
                        linkedTaskId = if (o.isNull("linkedTaskId")) null else o.optLong("linkedTaskId"),
                        linkedHabitId = if (o.isNull("linkedHabitId")) null else o.optLong("linkedHabitId"),
                        obsessionId = if (o.isNull("obsessionId")) null else o.optLong("obsessionId"),
                        label = o.optString("label", ""),
                        plannedDurationSeconds = o.optInt("plannedDurationSeconds", 1500),
                        actualFocusedSeconds = o.optInt("actualFocusedSeconds", 0),
                        strictMode = o.optBoolean("strictMode", false),
                        status = o.optString("status", "COMPLETED"),
                        startedAtEpochMs = o.optLong("startedAtEpochMs", System.currentTimeMillis()),
                        endedAtEpochMs = o.optLong("endedAtEpochMs", System.currentTimeMillis()),
                        dateIso = o.optString("dateIso", "")
                    ))
                }
            }
            database.focusDao().insertSessions(list)
        }

        root.optJSONArray("streak_freeze_transactions")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(StreakFreezeTransactionEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        eventKey = o.getString("eventKey"), delta = o.optInt("delta", 0),
                        reason = o.optString("reason", ""), dateIso = o.optString("dateIso", ""),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis())
                    ))
                }
            }
            database.streakFreezeDao().insertTransactions(list)
        }

        root.optJSONArray("mobile_recharges")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(MobileRechargeEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        operatorName = o.getString("operatorName"),
                        simLabel = o.optString("simLabel", "SIM 1"),
                        phoneNumber = if (o.isNull("phoneNumber")) null else o.optString("phoneNumber"),
                        amount = o.optDouble("amount", 0.0), currency = o.optString("currency", "₹"),
                        rechargeDateIso = o.optString("rechargeDateIso", ""),
                        validityDays = o.optInt("validityDays", 28),
                        expiryDateIso = o.optString("expiryDateIso", ""),
                        dataQuota = o.optString("dataQuota", ""),
                        voiceDetails = o.optString("voiceDetails", "Unlimited"),
                        smsDetails = o.optString("smsDetails", "100/day"),
                        reminderDaysBefore = o.optInt("reminderDaysBefore", 3),
                        isActive = o.optBoolean("isActive", true),
                        notes = o.optString("notes", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    ))
                }
            }
            database.mobileRechargeDao().insertRecharges(list)
        }

        root.optJSONArray("sleep_logs")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(SleepLogEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        dateIso = o.optString("dateIso", ""), bedTimeIso = o.optString("bedTimeIso", ""),
                        wakeTimeIso = o.optString("wakeTimeIso", ""),
                        durationMinutes = o.optInt("durationMinutes", 0),
                        qualityRating = o.optInt("qualityRating", 3),
                        notes = o.optString("notes", ""), tagsJson = o.optString("tagsJson", "[]"),
                        source = o.optString("source", "MANUAL"),
                        isEstimateConfirmed = o.optBoolean("isEstimateConfirmed", true),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    ))
                }
            }
            database.sleepLogDao().insertSleepLogs(list)
        }

        root.optJSONArray("calculator_history")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(CalculatorHistoryEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        mode = o.optString("mode", "STANDARD"),
                        expression = o.optString("expression", ""),
                        result = o.optString("result", ""),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis())
                    ))
                }
            }
            database.calculatorHistoryDao().insertHistoryList(list)
        }

        // Obsession Mode (Room v28)
        root.optJSONArray("obsession_profiles")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(com.example.data.local.entities.ObsessionProfileEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        title = o.getString("title"), description = o.optString("description", ""),
                        category = o.optString("category", "CUSTOM"),
                        motivation = o.optString("motivation", ""),
                        emoji = o.optString("emoji", "🎯"),
                        accentColorHex = o.optLong("accentColorHex", 0xFF6366F1),
                        startDateIso = o.optString("startDateIso", ""),
                        targetDateIso = o.optString("targetDateIso", ""),
                        durationDays = o.optInt("durationDays", 30),
                        isPrimary = o.optBoolean("isPrimary", false),
                        status = o.optString("status", "ACTIVE"),
                        dailyFocusTargetMinutes = o.optInt("dailyFocusTargetMinutes", 60),
                        weeklyFocusTargetMinutes = o.optInt("weeklyFocusTargetMinutes", 360),
                        maxDailyFocusWarningMinutes = o.optInt("maxDailyFocusWarningMinutes", 240),
                        sleepTargetMinutes = o.optInt("sleepTargetMinutes", 420),
                        pausedAtEpochMs = if (o.isNull("pausedAtEpochMs")) null else o.optLong("pausedAtEpochMs"),
                        totalPausedDays = o.optInt("totalPausedDays", 0),
                        completedAtEpochMs = if (o.isNull("completedAtEpochMs")) null else o.optLong("completedAtEpochMs"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    ))
                }
            }
            database.obsessionDao().insertProfiles(list)
        }

        root.optJSONArray("obsession_commitments")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(com.example.data.local.entities.ObsessionCommitmentEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        obsessionId = o.getLong("obsessionId"),
                        entityType = o.optString("entityType", "TASK"),
                        linkedEntityId = o.getLong("linkedEntityId"),
                        isNonNegotiable = o.optBoolean("isNonNegotiable", true),
                        scheduleType = o.optString("scheduleType", "DAILY"),
                        scheduleDaysCsv = o.optString("scheduleDaysCsv", ""),
                        orderIndex = o.optInt("orderIndex", 0),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    ))
                }
            }
            database.obsessionDao().insertCommitments(list)
        }

        root.optJSONArray("obsession_milestones")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(com.example.data.local.entities.ObsessionMilestoneEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        obsessionId = o.getLong("obsessionId"),
                        title = o.getString("title"), notes = o.optString("notes", ""),
                        targetDateIso = if (o.isNull("targetDateIso")) null else o.optString("targetDateIso"),
                        isCompleted = o.optBoolean("isCompleted", false),
                        completedAtEpochMs = if (o.isNull("completedAtEpochMs")) null else o.optLong("completedAtEpochMs"),
                        orderIndex = o.optInt("orderIndex", 0),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    ))
                }
            }
            database.obsessionDao().insertMilestones(list)
        }

        // Room v31: custom_challenges & record_breakers
        root.optJSONArray("custom_challenges")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(com.example.data.local.entities.CustomChallengeEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        title = o.getString("title"), emoji = o.optString("emoji", "🔥"),
                        startDateIso = o.optString("startDateIso", ""),
                        targetDays = o.optInt("targetDays", 21),
                        status = o.optString("status", "ACTIVE"),
                        rulesJson = o.optString("rulesJson", "[]"),
                        dailyLogsJson = o.optString("dailyLogsJson", "{}"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    ))
                }
            }
            database.customChallengeDao().insertChallenges(list)
        }

        root.optJSONArray("record_breakers")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(com.example.data.local.entities.RecordBreakerEntity(
                        id = o.optLong("id", 0L), profileId = o.optLong("profileId", 1L),
                        name = o.getString("name"), emoji = o.optString("emoji", "⏱️"),
                        bestDurationMs = o.optLong("bestDurationMs", 0L),
                        lastDurationMs = o.optLong("lastDurationMs", 0L),
                        totalAttempts = o.optInt("totalAttempts", 0),
                        historyJson = o.optString("historyJson", "[]"),
                        linkedEntityType = if (o.isNull("linkedEntityType")) null else o.optString("linkedEntityType"),
                        linkedEntityId = if (o.isNull("linkedEntityId")) null else o.optLong("linkedEntityId"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    ))
                }
            }
            database.recordBreakerDao().insertRecords(list)
        }
    }
}
