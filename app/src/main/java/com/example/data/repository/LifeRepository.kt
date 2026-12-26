package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.entities.ChallengeEntity
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.HoneycombShortcutEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.ProfileSurveyEntity
import com.example.data.local.entities.TaskEntity
import com.example.data.local.entities.WaterLogEntity
import com.example.data.preferences.UserPreferences
import com.example.data.local.entities.MedicationDoseEntity
import com.example.data.local.entities.MedicationEntity
import com.example.domain.medication.AlertStyle
import com.example.domain.medication.DoseStatus
import com.example.domain.medication.FoodRelationship
import com.example.domain.medication.IntervalModel
import com.example.domain.medication.MealPeriod
import com.example.domain.medication.MealPeriodConfig
import com.example.domain.medication.MedicationDoseItem
import com.example.domain.medication.MedicationForm
import com.example.domain.medication.MedicationItem
import com.example.domain.medication.MedicationScheduleConfig
import com.example.domain.medication.MedicationScheduleEngine
import com.example.domain.medication.MedicineScheduleType
import com.example.domain.tracker.TrackerItem
import com.example.domain.tracker.UsageCycleItem
import com.example.domain.tracker.UsageEntryItem
import com.example.domain.tracker.TrackerPurchaseItem
import com.example.domain.tracker.InventoryAdjustmentItem
import com.example.domain.subscription.SubscriptionItem
import com.example.domain.subscription.BillingOccurrenceItem
import com.example.domain.subscription.SubscriptionPaymentItem
import com.example.domain.subscription.PriceHistoryItem
import com.example.domain.subscription.SubscriptionStatus
import com.example.domain.subscription.BillStatus
import com.example.domain.reset.ResetCategory
import com.example.domain.reset.ResetExecutionResult
import com.example.domain.subscription.SubscriptionScheduleEngine
import com.example.data.local.entities.SubscriptionEntity
import com.example.data.local.entities.BillingOccurrenceEntity
import com.example.data.local.entities.SubscriptionPaymentEntity
import com.example.data.local.entities.PriceHistoryEntity
import com.example.domain.model.ChallengeDailyLog
import com.example.domain.model.ChallengePreset
import com.example.domain.model.ChallengeRule
import com.example.domain.projectworkspace.ProjectWorkspaceItem
import com.example.domain.projectworkspace.ProjectWorkspaceView
import com.example.domain.projectworkspace.ProjectCustomStatus
import com.example.domain.projectworkspace.ProjectCustomProperty
import com.example.data.local.entities.ProjectWorkspaceItemEntity
import com.example.data.local.entities.ProjectWorkspaceViewEntity
import com.example.data.local.entities.ProjectCustomStatusEntity
import com.example.data.local.entities.ProjectCustomPropertyEntity
import com.example.domain.model.ChallengeState
import com.example.domain.model.SemanticLabelColorEngine
import com.example.domain.templates.TemplateProjectStyleResolver
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.domain.model.ChallengeStatus
import com.example.domain.model.DefaultChallengeRules
import com.example.domain.model.DefaultHabits
import com.example.domain.model.DefaultHoneycombShortcuts
import com.example.domain.model.HabitItem
import com.example.domain.model.HoneycombShortcut
import com.example.domain.model.RecurrenceType
import com.example.domain.model.ShortcutType
import com.example.domain.model.Subtask
import com.example.domain.model.TaskItem
import com.example.domain.model.TaskPriority
import com.example.domain.model.SchedulingMode
import com.example.domain.model.DurationUnit
import com.example.domain.recurrence.RecurrenceEngine
import com.example.utils.DateUtils
import com.example.data.local.entities.LabelEntity
import com.example.data.local.entities.ProjectEntity
import com.example.data.local.entities.TaskLabelCrossRef
import com.example.data.local.entities.TaskReminderEntity
import com.example.domain.model.LabelItem
import com.example.domain.model.ProjectItem
import com.example.domain.model.TaskReminderItem
import com.example.domain.model.PlanItem
import com.example.domain.model.PlanLevel
import com.example.domain.model.PlanMilestone
import com.example.domain.model.PlanStatus
import com.example.domain.analytics.GeneratedProductivityReport
import com.example.domain.analytics.ProductivityReportEngine
import com.example.domain.analytics.ReportFrequency
import com.example.domain.analytics.ReportScheduleConfig
import com.example.domain.model.LifeDream
import com.example.domain.model.LifeMilestone
import com.example.domain.model.LifeMilestoneStatus
import com.example.domain.model.RoadmapTimeHorizon
import com.example.domain.model.TrashItem
import com.example.data.local.entities.GeneratedProductivityReportEntity
import com.example.data.local.entities.LifeDreamEntity
import com.example.data.local.entities.LifeMilestoneEntity
import com.example.data.local.entities.ScheduledReportConfigEntity
import com.example.domain.model.GamificationProfile
import com.example.domain.model.HunterRank
import com.example.domain.model.AchievementItem
import com.example.domain.model.RewardItem
import com.example.domain.model.DefaultAchievements
import com.example.domain.model.DefaultRewards
import com.example.domain.model.TodoistColorPalette
import com.example.domain.model.HoneycombLayoutTemplate
import com.example.data.local.entities.PlanEntity
import com.example.data.local.entities.PlanMilestoneEntity
import com.example.data.local.entities.PlanTaskCrossRef
import com.example.data.local.entities.TrashItemEntity
import com.example.data.local.entities.GamificationProfileEntity
import com.example.data.local.entities.XpEventEntity
import com.example.data.local.entities.AchievementEntity
import com.example.data.local.entities.RewardItemEntity
import com.example.data.local.entities.RewardRedemptionEntity
import org.json.JSONObject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import androidx.room.withTransaction
import com.example.domain.gamification.GamificationEngine
import com.example.domain.gamification.StreakResult
import com.example.domain.templates.LifeTemplate
import com.example.domain.templates.TemplateImportSummary
import com.example.ui.theme.engine.PremiumEntitlementRepository

@OptIn(ExperimentalCoroutinesApi::class)
class LifeRepository(
    private val database: AppDatabase,
    private val preferences: UserPreferences,
    private val entitlementRepo: PremiumEntitlementRepository? = null,
    val subscriptionRepository: SubscriptionRepository = SubscriptionRepository(database, preferences),
    val trackerRepository: TrackerRepository = TrackerRepository(database, preferences),
    val taskRepository: TaskRepository = TaskRepository(database, preferences)
) {
    private val profileDao = database.profileDao()
    private val habitDao = database.habitDao()
    private val challengeDao = database.challengeDao()
    private val waterLogDao = database.waterLogDao()
    private val honeycombShortcutDao = database.honeycombShortcutDao()
    private val projectDao = database.projectDao()
    private val labelDao = database.labelDao()
    private val trashDao = database.trashDao()
    private val planDao = database.planDao()
    private val lifeRoadmapDao = database.lifeRoadmapDao()
    private val scheduledReportDao = database.scheduledReportDao()
    private val gamificationDao = database.gamificationDao()
    private val medicationDao = database.medicationDao()
    private val profileSurveyDao = database.profileSurveyDao()
    private val profileSecurityDao = database.profileSecurityDao()
    private val projectWorkspaceDao = database.projectWorkspaceDao()
    private val glossaryDao = database.glossaryDao()
    val shiftDao = database.shiftDao()
    val giveGetDao = database.giveGetDao()

    @androidx.annotation.VisibleForTesting
    internal var testTransactionInterceptor: ((step: String) -> Unit)?
        get() = taskRepository.testTransactionInterceptor
        set(value) {
            taskRepository.testTransactionInterceptor = value
        }

    // --- Release 3 Phase 5 Profile Isolation & Management (#9) ---
    val activeProfileIdFlow: Flow<Long> = preferences.activeProfileId
    val allProfilesFlow: Flow<List<ProfileEntity>> = profileDao.getAllProfilesFlow()

    suspend fun getActiveProfileId(): Long = preferences.activeProfileId.first()

    suspend fun setActiveProfileId(profileId: Long) {
        preferences.setActiveProfileId(profileId)
    }

    suspend fun getAllProfiles(): List<ProfileEntity> = profileDao.getAllProfiles()

    suspend fun getProfileById(id: Long): ProfileEntity? = profileDao.getProfileById(id)

    suspend fun createProfile(
        name: String,
        emoji: String = "📁",
        colorHex: Long = 0xFF3B82F6,
        type: String = ProfileEntity.TYPE_CUSTOM,
        sleepingTime: String? = null,
        dailyWaterGoalMl: Int? = null
    ): Long {
        val currentCount = profileDao.getProfileCount()
        val profile = ProfileEntity(
            name = name,
            emoji = emoji,
            colorHex = colorHex,
            type = type,
            orderIndex = currentCount,
            isDefault = false
        )
        val newId = profileDao.insertProfile(profile)
        val normalizedSleep = ProfileSurveyEntity.normalizeSleepTime(sleepingTime)
        val validatedWater = dailyWaterGoalMl?.takeIf {
            it in ProfileSurveyEntity.MIN_WATER_GOAL_ML..ProfileSurveyEntity.MAX_WATER_GOAL_ML
        }
        if (normalizedSleep != null || validatedWater != null) {
            val now = System.currentTimeMillis()
            profileSurveyDao.insertOrUpdateSurvey(
                ProfileSurveyEntity(
                    profileId = newId,
                    sleepingTime = normalizedSleep,
                    dailyWaterGoalMl = validatedWater,
                    isCompleted = false,
                    isSkipped = false,
                    updatedAt = now
                )
            )
        }
        return newId
    }

    /**
     * Updates optional profile-scoped usual sleep time ("HH:mm") and daily hydration target (mL)
     * without altering onboarding completion flags, other profiles, or creating automatic alarms.
     */
    suspend fun updateProfileSleepAndHydration(
        profileId: Long,
        sleepingTime: String?,
        dailyWaterGoalMl: Int?,
        todayIso: String = DateUtils.todayString()
    ) {
        ensureProfileExists(profileId)
        val existing = profileSurveyDao.getSurveyForProfile(profileId)
        val normalizedSleep = ProfileSurveyEntity.normalizeSleepTime(sleepingTime)
        val validatedWater = dailyWaterGoalMl?.takeIf {
            it in ProfileSurveyEntity.MIN_WATER_GOAL_ML..ProfileSurveyEntity.MAX_WATER_GOAL_ML
        }
        val updatedSurvey = (existing ?: ProfileSurveyEntity(
            profileId = profileId,
            isCompleted = false,
            isSkipped = false
        )).copy(
            sleepingTime = normalizedSleep,
            dailyWaterGoalMl = validatedWater,
            updatedAt = System.currentTimeMillis()
        )
        profileSurveyDao.insertOrUpdateSurvey(updatedSurvey)

        if (validatedWater != null) {
            val existingLog = waterLogDao.getWaterLogForProfile(profileId, todayIso)
            if (existingLog != null) {
                waterLogDao.insertOrUpdateWaterLog(
                    existingLog.copy(goalMl = validatedWater, updatedAt = System.currentTimeMillis())
                )
            }
        }
    }

    suspend fun deleteProfile(id: Long): Boolean {
        if (id == ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID) return false
        val deleted = database.withTransaction {
            val count = profileDao.deleteCustomProfile(id)
            if (count > 0) {
                profileSecurityDao.deleteSecurityForProfile(id)
                profileSurveyDao.deleteSurveyForProfile(id)
                taskRepository.deleteAllTasksForProfile(id)
                habitDao.deleteAllHabitsForProfile(id)
                honeycombShortcutDao.deleteAllShortcutsForProfile(id)
                projectDao.deleteAllProjectsForProfile(id)
                labelDao.deleteAllLabelsForProfile(id)
                trashDao.deleteAllTrashForProfile(id)
                planDao.deleteAllMilestonesForProfile(id)
                planDao.deleteAllPlanTaskCrossRefsForProfile(id)
                planDao.deleteAllPlanTaskCrossRefsForProfileTasks(id)
                planDao.deleteAllPlansForProfile(id)
                lifeRoadmapDao.deleteAllMilestonesForProfile(id)
                lifeRoadmapDao.deleteAllDreamsForProfile(id)
                scheduledReportDao.deleteAllConfigsForProfile(id)
                scheduledReportDao.deleteAllReportsForProfile(id)
                trackerRepository.deleteAllTrackersForProfile(id)
                subscriptionRepository.deleteAllSubscriptionsForProfile(id)
                medicationDao.deleteAllMedicationsForProfile(id)
                projectWorkspaceDao.deleteAllItemsForProfile(id)
                projectWorkspaceDao.deleteAllViewsForProfile(id)
                projectWorkspaceDao.deleteAllCustomStatusesForProfile(id)
                projectWorkspaceDao.deleteAllCustomPropertiesForProfile(id)
                database.glossaryDao().deleteAssociationsForProfile(id)
                database.glossaryDao().deleteLearningCategoriesForProfile(id)
                database.glossaryDao().deleteUserDataForProfile(id)
                database.mcpDao().deleteServersForProfile(id)
                database.mcpDao().clearAuditLogs(id)
                shiftDao.deleteAllShiftsForProfile(id)
                shiftDao.deleteAllRotationsForProfile(id)
                shiftDao.deleteAllAssignmentsForProfile(id)
                giveGetDao.deleteAllTransactionsForProfile(id)
                challengeDao.deleteChallengeForProfile(id)
                database.savedTaskFilterDao().deleteFiltersForProfile(id)
                database.shoppingDao().deleteItemsForProfile(id)
                database.shoppingDao().deleteListsForProfile(id)
                database.focusDao().deleteSessionsForProfile(id)
                database.streakFreezeDao().deleteTransactionsForProfile(id)
                database.mobileRechargeDao().deleteRechargesForProfile(id)
                database.sleepLogDao().deleteSleepLogsForProfile(id)
                database.calculatorHistoryDao().deleteHistoryForProfile(id)
                database.obsessionDao().deleteAllCommitmentsForProfile(id)
                database.obsessionDao().deleteAllMilestonesForProfile(id)
                database.obsessionDao().deleteAllProfilesForProfile(id)
                database.customChallengeDao().deleteAllForProfile(id)
                database.recordBreakerDao().deleteAllForProfile(id)
                waterLogDao.deleteAllWaterLogsForProfile(id)
                gamificationDao.deleteProfileForId(id)
            }
            count
        }
        if (deleted > 0 && getActiveProfileId() == id) {
            setActiveProfileId(ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID)
        }
        return deleted > 0
    }

    @androidx.annotation.VisibleForTesting
    internal var testResetCategoryInterceptor: ((ResetCategory) -> Unit)? = null

    /**
     * Executes data reset for the given categories strictly scoped to [profileId].
     * Never deletes the profile identity, security, or records of other profiles.
     */
    suspend fun resetCategoriesForProfile(profileId: Long, categories: Set<ResetCategory>): ResetExecutionResult {
        val successful = mutableListOf<ResetCategory>()
        val failed = mutableMapOf<ResetCategory, String>()

        categories.forEach { category ->
            try {
                database.withTransaction {
                    testResetCategoryInterceptor?.invoke(category)
                    when (category) {
                        ResetCategory.TASKS -> {
                            planDao.deleteAllPlanTaskCrossRefsForProfileTasks(profileId)
                            taskRepository.deleteAllTasksForProfile(profileId)
                        }
                        ResetCategory.HABITS -> {
                            habitDao.deleteAllHabitsForProfile(profileId)
                        }
                        ResetCategory.PROJECTS -> {
                            projectDao.deleteAllProjectsForProfile(profileId)
                            projectWorkspaceDao.deleteAllItemsForProfile(profileId)
                            projectWorkspaceDao.deleteAllViewsForProfile(profileId)
                            projectWorkspaceDao.deleteAllCustomStatusesForProfile(profileId)
                            projectWorkspaceDao.deleteAllCustomPropertiesForProfile(profileId)
                        }
                        ResetCategory.LABELS -> {
                            labelDao.deleteAllLabelsForProfile(profileId)
                        }
                        ResetCategory.PLANS -> {
                            planDao.deleteAllMilestonesForProfile(profileId)
                            planDao.deleteAllPlanTaskCrossRefsForProfile(profileId)
                            planDao.deleteAllPlansForProfile(profileId)
                            lifeRoadmapDao.deleteAllMilestonesForProfile(profileId)
                            lifeRoadmapDao.deleteAllDreamsForProfile(profileId)
                        }
                        ResetCategory.SHIFTS -> {
                            shiftDao.deleteAllShiftsForProfile(profileId)
                            shiftDao.deleteAllRotationsForProfile(profileId)
                            shiftDao.deleteAllAssignmentsForProfile(profileId)
                        }
                        ResetCategory.GIVE_GET -> {
                            giveGetDao.deleteAllTransactionsForProfile(profileId)
                        }
                        ResetCategory.TRACKERS -> {
                            trackerRepository.deleteAllTrackersForProfile(profileId)
                        }
                        ResetCategory.SUBSCRIPTIONS -> {
                            subscriptionRepository.deleteAllSubscriptionsForProfile(profileId)
                        }
                        ResetCategory.MEDICATIONS -> {
                            medicationDao.deleteAllMedicationsForProfile(profileId)
                        }
                        ResetCategory.HONEYCOMB -> {
                            honeycombShortcutDao.deleteAllShortcutsForProfile(profileId)
                        }
                        ResetCategory.GAMIFICATION -> {
                            resetGamificationProgress(profileId)
                        }
                        ResetCategory.TRASH -> {
                            trashDao.deleteAllTrashForProfile(profileId)
                        }
                        ResetCategory.GLOSSARY -> {
                            database.glossaryDao().deleteAssociationsForProfile(profileId)
                            database.glossaryDao().deleteLearningCategoriesForProfile(profileId)
                            database.glossaryDao().deleteUserDataForProfile(profileId)
                        }
                        ResetCategory.SCHEDULED_REPORTS -> {
                            scheduledReportDao.deleteAllConfigsForProfile(profileId)
                            scheduledReportDao.deleteAllReportsForProfile(profileId)
                        }
                        ResetCategory.MCP_BRIDGE -> {
                            database.mcpDao().deleteServersForProfile(profileId)
                            database.mcpDao().clearAuditLogs(profileId)
                        }
                    }
                }
                successful.add(category)
            } catch (e: Exception) {
                failed[category] = e.message ?: "Reset operation failed"
            }
        }

        return ResetExecutionResult(
            totalRequested = categories.size,
            successfulCategories = successful,
            failedCategories = failed
        )
    }

    // --- Release 3 Phase 5 Batch 05C: Profile Survey (#19) ---
    fun getSurveyForProfileFlow(profileId: Long): Flow<com.example.data.local.entities.ProfileSurveyEntity?> {
        return profileSurveyDao.getSurveyForProfileFlow(profileId)
    }

    suspend fun getSurveyForProfile(profileId: Long): com.example.data.local.entities.ProfileSurveyEntity? {
        return profileSurveyDao.getSurveyForProfile(profileId)
    }

    suspend fun ensureProfileExists(profileId: Long): ProfileEntity {
        val existing = profileDao.getProfileById(profileId)
        if (existing != null) return existing

        val profile = if (profileId == ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID) {
            ProfileEntity.createDefaultPersonal()
        } else {
            ProfileEntity(
                id = profileId,
                name = "Profile $profileId",
                emoji = "👤",
                colorHex = 4282168054L,
                type = ProfileEntity.TYPE_CUSTOM,
                orderIndex = profileDao.getProfileCount(),
                isDefault = false
            )
        }
        profileDao.insertProfile(profile)
        return profileDao.getProfileById(profileId) ?: profile
    }

    suspend fun ensureDefaultPersonalProfileExists() {
        ensureProfileExists(ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID)
    }

    fun isProfileOnboardingCompletedFlow(profileId: Long): Flow<Boolean> {
        return combine(
            profileSurveyDao.getSurveyForProfileFlow(profileId),
            preferences.completedOnboardingProfileIds
        ) { survey, completedIds ->
            (survey != null && (survey.isCompleted || survey.isSkipped)) || completedIds.contains(profileId)
        }
    }

    val activeProfileOnboardingCompletedFlow: Flow<Boolean> = activeProfileIdFlow.flatMapLatest { profileId ->
        isProfileOnboardingCompletedFlow(profileId)
    }

    suspend fun saveSurvey(survey: com.example.data.local.entities.ProfileSurveyEntity): Long {
        ensureProfileExists(survey.profileId)
        val result = profileSurveyDao.insertOrUpdateSurvey(survey)
        preferences.recordProfileOnboardingCompleted(survey.profileId)
        return result
    }

    suspend fun skipSurvey(profileId: Long): Long {
        ensureProfileExists(profileId)
        val existing = profileSurveyDao.getSurveyForProfile(profileId)
        val skippedSurvey = existing?.copy(
            isSkipped = true,
            isCompleted = true,
            updatedAt = System.currentTimeMillis()
        ) ?: com.example.data.local.entities.ProfileSurveyEntity(
            profileId = profileId,
            isSkipped = true,
            isCompleted = true,
            completedAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        val result = profileSurveyDao.insertOrUpdateSurvey(skippedSurvey)
        preferences.recordProfileOnboardingCompleted(profileId)
        return result
    }

    suspend fun updateProfile(profile: ProfileEntity) {
        profileDao.updateProfile(profile)
    }

    // --- Release 4 Collection 1: Per-Profile Security ---
    fun getProfileSecurityFlow(profileId: Long): Flow<com.example.data.local.entities.ProfileSecurityEntity?> =
        profileSecurityDao.getSecurityForProfileFlow(profileId)

    suspend fun getProfileSecurity(profileId: Long): com.example.data.local.entities.ProfileSecurityEntity? =
        profileSecurityDao.getSecurityForProfile(profileId)

    suspend fun saveProfileSecurity(security: com.example.data.local.entities.ProfileSecurityEntity) {
        profileSecurityDao.insertOrUpdateSecurity(security)
    }

    suspend fun updateFailedAttempts(profileId: Long, attempts: Int, lockoutUntil: Long) {
        profileSecurityDao.updateFailedAttempts(profileId, attempts, lockoutUntil)
    }

    suspend fun resetLockout(profileId: Long) {
        profileSecurityDao.resetLockout(profileId)
    }

    suspend fun deleteProfileSecurity(profileId: Long) {
        profileSecurityDao.deleteSecurityForProfile(profileId)
    }

    suspend fun hasAnyExistingUserData(): Boolean {
        return taskRepository.hasTasks() ||
                habitDao.getAllHabitsList().isNotEmpty() ||
                projectDao.getAllProjectsList().isNotEmpty()
    }

    // --- Release 3 Phase 6: Advanced Project Workspace (#20) & Task Linking ---
    fun getWorkspaceItemsForProjectFlow(projectId: Long): Flow<List<ProjectWorkspaceItem>> {
        return activeProfileIdFlow.flatMapLatest { profileId ->
            combine(
                projectWorkspaceDao.getItemsForProjectFlow(projectId, profileId),
                taskRepository.getTasksForProfileFlow(profileId)
            ) { workspaceEntities, taskEntities ->
                val workspaceItems = workspaceEntities.map { ProjectWorkspaceItem.fromEntity(it) }.toMutableList()
                val existingLinkedTaskIds = workspaceItems.mapNotNull { it.customProperties["linkedTaskId"]?.toLongOrNull() }.toSet()
                val existingTitles = workspaceItems.map { it.title.trim().lowercase() }.toSet()

                val tasksForProject = taskEntities.filter { it.projectId == projectId && !it.isArchived }
                val synthesized = tasksForProject.filter { task ->
                    task.id !in existingLinkedTaskIds && task.title.trim().lowercase() !in existingTitles
                }.map { task ->
                    val statusStr = if (task.isOneTimeCompleted) "DONE" else "NOT_STARTED"
                    val priorityStr = when (task.priority.uppercase()) {
                        "HIGH", "P1" -> "P1"
                        "LOW", "P3" -> "P3"
                        else -> "P2"
                    }
                    ProjectWorkspaceItem(
                        id = -task.id,
                        profileId = profileId,
                        projectId = projectId,
                        title = task.title,
                        status = statusStr,
                        progress = if (task.isOneTimeCompleted) 100 else 0,
                        category = task.category.ifBlank { "Task" },
                        version = "V1",
                        dueDateIso = task.dueDateIso,
                        notes = task.description.ifBlank { task.notes },
                        priority = priorityStr,
                        customProperties = mapOf("linkedTaskId" to task.id.toString(), "source" to "task_table"),
                        orderIndex = workspaceItems.size
                    )
                }
                workspaceItems + synthesized
            }
        }
    }

    suspend fun getWorkspaceItemsForProject(projectId: Long): List<ProjectWorkspaceItem> {
        val profileId = getActiveProfileId()
        val items = projectWorkspaceDao.getItemsForProjectList(projectId, profileId).map { ProjectWorkspaceItem.fromEntity(it) }.toMutableList()
        val existingLinkedTaskIds = items.mapNotNull { it.customProperties["linkedTaskId"]?.toLongOrNull() }.toSet()
        val existingTitles = items.map { it.title.trim().lowercase() }.toSet()
        val tasks = taskRepository.getTasksForProfileList(profileId).filter { it.projectId == projectId && !it.isArchived }
        val synthesized = tasks.filter { task ->
            task.id !in existingLinkedTaskIds && task.title.trim().lowercase() !in existingTitles
        }.map { task ->
            ProjectWorkspaceItem(
                id = -task.id,
                profileId = profileId,
                projectId = projectId,
                title = task.title,
                status = if (task.isOneTimeCompleted) "DONE" else "NOT_STARTED",
                progress = if (task.isOneTimeCompleted) 100 else 0,
                category = task.category.ifBlank { "Task" },
                version = "V1",
                dueDateIso = task.dueDateIso,
                notes = task.description.ifBlank { task.notes },
                priority = if (task.priority.equals("HIGH", ignoreCase = true) || task.priority.equals("P1", ignoreCase = true)) "P1" else "P2",
                customProperties = mapOf("linkedTaskId" to task.id.toString(), "source" to "task_table"),
                orderIndex = items.size
            )
        }
        return items + synthesized
    }

    suspend fun insertWorkspaceItem(item: ProjectWorkspaceItem): Long {
        val profileId = getActiveProfileId()
        return projectWorkspaceDao.insertItem(item.copy(profileId = profileId).toEntity())
    }

    suspend fun updateWorkspaceItem(item: ProjectWorkspaceItem) {
        val profileId = getActiveProfileId()
        if (item.id < 0) {
            val taskId = -item.id
            val task = taskRepository.getTaskById(taskId)
            if (task != null) {
                val isDone = item.status == "DONE" || item.progress >= 100
                taskRepository.updateTask(task.copy(isOneTimeCompleted = isDone))
            }
        } else {
            projectWorkspaceDao.updateItem(item.copy(profileId = profileId, updatedAt = System.currentTimeMillis()).toEntity())
        }
    }

    suspend fun deleteWorkspaceItem(item: ProjectWorkspaceItem): Boolean {
        if (item.id < 0) {
            val taskId = -item.id
            taskRepository.deleteTask(taskId)
            return true
        }
        return projectWorkspaceDao.deleteItem(item.toEntity()) > 0
    }

    suspend fun deleteWorkspaceItemsByIds(ids: List<Long>): Int {
        return projectWorkspaceDao.deleteItemsByIds(ids)
    }

    suspend fun bulkUpdateWorkspaceItemStatus(ids: List<Long>, status: String) {
        val profileId = getActiveProfileId()
        ids.forEach { id ->
            val existing = projectWorkspaceDao.getItemById(id)
            if (existing != null && existing.profileId == profileId) {
                val progress = if (status == ProjectWorkspaceItemEntity.STATUS_DONE) 100 else if (status == ProjectWorkspaceItemEntity.STATUS_IN_PROGRESS && existing.progress == 0) 50 else existing.progress
                projectWorkspaceDao.updateItem(existing.copy(status = status, progress = progress, updatedAt = System.currentTimeMillis()))
            }
        }
    }

    suspend fun bulkUpdateWorkspaceItemVersion(ids: List<Long>, version: String) {
        val profileId = getActiveProfileId()
        ids.forEach { id ->
            val existing = projectWorkspaceDao.getItemById(id)
            if (existing != null && existing.profileId == profileId) {
                projectWorkspaceDao.updateItem(existing.copy(version = version, updatedAt = System.currentTimeMillis()))
            }
        }
    }

    suspend fun bulkUpdateWorkspaceItemCategory(ids: List<Long>, category: String) {
        val profileId = getActiveProfileId()
        ids.forEach { id ->
            val existing = projectWorkspaceDao.getItemById(id)
            if (existing != null && existing.profileId == profileId) {
                projectWorkspaceDao.updateItem(existing.copy(category = category, updatedAt = System.currentTimeMillis()))
            }
        }
    }

    fun getWorkspaceViewsForProjectFlow(projectId: Long): Flow<List<ProjectWorkspaceView>> {
        return activeProfileIdFlow.flatMapLatest { profileId ->
            projectWorkspaceDao.getViewsForProjectFlow(projectId, profileId).map { entities ->
                entities.map { ProjectWorkspaceView.fromEntity(it) }
            }
        }
    }

    suspend fun insertWorkspaceView(view: ProjectWorkspaceView): Long {
        val profileId = getActiveProfileId()
        return projectWorkspaceDao.insertView(view.copy(profileId = profileId).toEntity())
    }

    suspend fun updateWorkspaceView(view: ProjectWorkspaceView) {
        val profileId = getActiveProfileId()
        projectWorkspaceDao.updateView(view.copy(profileId = profileId, updatedAt = System.currentTimeMillis()).toEntity())
    }

    suspend fun deleteWorkspaceView(id: Long): Boolean {
        return projectWorkspaceDao.deleteViewById(id) > 0
    }

    suspend fun setDefaultWorkspaceView(projectId: Long, viewId: Long) {
        projectWorkspaceDao.clearDefaultViewsForProject(projectId)
        projectWorkspaceDao.setDefaultView(viewId)
    }

    suspend fun duplicateWorkspaceView(view: ProjectWorkspaceView): Long {
        val profileId = getActiveProfileId()
        val copy = view.copy(
            id = 0,
            profileId = profileId,
            name = "${view.name} (Copy)",
            isDefault = false,
            updatedAt = System.currentTimeMillis()
        )
        return projectWorkspaceDao.insertView(copy.toEntity())
    }

    fun getCustomStatusesForProjectFlow(projectId: Long): Flow<List<ProjectCustomStatus>> {
        return activeProfileIdFlow.flatMapLatest { profileId ->
            projectWorkspaceDao.getCustomStatusesForProjectFlow(projectId, profileId).map { entities ->
                entities.map { ProjectCustomStatus.fromEntity(it) }
            }
        }
    }

    suspend fun insertCustomStatus(status: ProjectCustomStatus): Long {
        val profileId = getActiveProfileId()
        return projectWorkspaceDao.insertCustomStatus(status.copy(profileId = profileId).toEntity())
    }

    suspend fun updateCustomStatus(status: ProjectCustomStatus) {
        val profileId = getActiveProfileId()
        projectWorkspaceDao.updateCustomStatus(status.copy(profileId = profileId).toEntity())
    }

    suspend fun deleteCustomStatus(id: Long): Boolean {
        return projectWorkspaceDao.deleteCustomStatusById(id) > 0
    }

    suspend fun deleteCustomStatusWithReassignment(
        projectId: Long,
        statusId: Long,
        deletedStatusName: String,
        replacementStatusName: String
    ): Boolean {
        projectWorkspaceDao.reassignItemStatus(projectId, deletedStatusName, replacementStatusName)
        return projectWorkspaceDao.deleteCustomStatusById(statusId) > 0
    }

    // --- Custom Properties (Release 3 Requirement #20) ---
    fun getCustomPropertiesForProjectFlow(projectId: Long): Flow<List<ProjectCustomProperty>> {
        return activeProfileIdFlow.flatMapLatest { profileId ->
            projectWorkspaceDao.getCustomPropertiesForProjectFlow(projectId, profileId).map { entities ->
                entities.map { ProjectCustomProperty.fromEntity(it) }
            }
        }
    }

    suspend fun getCustomPropertiesForProject(projectId: Long): List<ProjectCustomProperty> {
        val profileId = getActiveProfileId()
        return projectWorkspaceDao.getCustomPropertiesForProjectList(projectId, profileId).map {
            ProjectCustomProperty.fromEntity(it)
        }
    }

    suspend fun insertCustomProperty(property: ProjectCustomProperty): Long {
        val profileId = getActiveProfileId()
        return projectWorkspaceDao.insertCustomProperty(property.copy(profileId = profileId).toEntity())
    }

    suspend fun updateCustomProperty(property: ProjectCustomProperty) {
        val profileId = getActiveProfileId()
        projectWorkspaceDao.updateCustomProperty(property.copy(profileId = profileId).toEntity())
    }

    suspend fun deleteCustomProperty(id: Long): Boolean {
        return projectWorkspaceDao.deleteCustomPropertyById(id) > 0
    }

    suspend fun getAllWorkspaceItemsForExport(profileId: Long): List<ProjectWorkspaceItemEntity> {
        return projectWorkspaceDao.getAllItemsForProfile(profileId)
    }

    suspend fun getAllWorkspaceViewsForExport(profileId: Long): List<ProjectWorkspaceViewEntity> {
        return projectWorkspaceDao.getAllViewsForProfile(profileId)
    }

    suspend fun getAllCustomStatusesForExport(profileId: Long): List<ProjectCustomStatusEntity> {
        return projectWorkspaceDao.getAllCustomStatusesForProfile(profileId)
    }

    suspend fun getAllCustomPropertiesForExport(profileId: Long): List<ProjectCustomPropertyEntity> {
        return projectWorkspaceDao.getAllCustomPropertiesForProfile(profileId)
    }

    suspend fun restoreWorkspaceItems(items: List<ProjectWorkspaceItemEntity>) {
        projectWorkspaceDao.insertItems(items)
    }

    suspend fun restoreWorkspaceViews(views: List<ProjectWorkspaceViewEntity>) {
        views.forEach { projectWorkspaceDao.insertView(it) }
    }

    suspend fun restoreCustomStatuses(statuses: List<ProjectCustomStatusEntity>) {
        statuses.forEach { projectWorkspaceDao.insertCustomStatus(it) }
    }

    suspend fun restoreCustomProperties(properties: List<ProjectCustomPropertyEntity>) {
        properties.forEach { projectWorkspaceDao.insertCustomProperty(it) }
    }

    // --- Phase 3A Reactive Flows ---
    val allProjectsFlow: Flow<List<ProjectItem>> = activeProfileIdFlow.flatMapLatest { profileId ->
        combine(
            projectDao.getActiveProjectsForProfileFlow(profileId),
            taskRepository.getTasksForProfileFlow(profileId)
        ) { projects, tasks ->
            val counts = tasks.groupBy { it.projectId }
            projects.map { entity ->
                val projectTasks = counts[entity.id] ?: emptyList()
                val total = projectTasks.size
                val completed = projectTasks.count { it.isOneTimeCompleted }
                entity.toDomainModel(total, completed)
            }
        }
    }

    val archivedProjectsFlow: Flow<List<ProjectItem>> = activeProfileIdFlow.flatMapLatest { profileId ->
        projectDao.getArchivedProjectsForProfileFlow(profileId).map { list ->
            list.map { it.toDomainModel(0, 0) }
        }
    }

    val allLabelsFlow: Flow<List<LabelItem>> = activeProfileIdFlow.flatMapLatest { profileId ->
        combine(
            labelDao.getActiveLabelsForProfileFlow(profileId),
            labelDao.getAllCrossRefsFlow()
        ) { labels, crossRefs ->
            val counts = crossRefs.groupingBy { it.labelId }.eachCount()
            labels.map { it.toDomainModel(counts[it.id] ?: 0) }
        }
    }

    val archivedLabelsFlow: Flow<List<LabelItem>> = activeProfileIdFlow.flatMapLatest { profileId ->
        labelDao.getAllLabelsForProfileFlow(profileId).map { list ->
            list.filter { it.isArchived }.map { it.toDomainModel(0) }
        }
    }

    // ==========================================
    // --- TASK REPOSITORY METHODS ---
    // (Delegated to dedicated TaskRepository - P7-A4)
    // ==========================================

    val allTasksFlow: Flow<List<TaskItem>>
        get() = taskRepository.allTasksFlow

    fun getTasksForDateFlow(targetDateIso: String, includeArchived: Boolean = false): Flow<List<TaskItem>> {
        return taskRepository.getTasksForDateFlow(targetDateIso, includeArchived)
    }

    suspend fun insertTask(task: TaskItem): Long {
        return taskRepository.insertTask(task)
    }

    suspend fun updateTask(task: TaskItem) {
        taskRepository.updateTask(task)
    }

    suspend fun deleteTask(taskId: Long) {
        taskRepository.deleteTask(taskId)
    }

    suspend fun getTaskById(taskId: Long): TaskItem? {
        return taskRepository.getTaskById(taskId)
    }

    suspend fun saveTaskLabels(taskId: Long, labels: List<LabelItem>) {
        taskRepository.saveTaskLabels(taskId, labels)
    }

    suspend fun saveTaskReminders(taskId: Long, reminders: List<TaskReminderItem>) {
        taskRepository.saveTaskReminders(taskId, reminders)
    }

    suspend fun getOrCreateTaskForShortcut(
        title: String,
        emoji: String = "🔥",
        category: String = "Routines",
        recurrence: RecurrenceType = RecurrenceType.DAILY
    ): TaskItem {
        return taskRepository.getOrCreateTaskForShortcut(title, emoji, category, recurrence)
    }

    suspend fun getDuplicateDisciplineTasks(): List<TaskItem> {
        return taskRepository.getDuplicateDisciplineTasks()
    }

    suspend fun cleanupDuplicateDisciplineTasks(keepTaskId: Long? = null): Int {
        return taskRepository.cleanupDuplicateDisciplineTasks(keepTaskId)
    }

    // --- Phase 3A Project Operations ---
    suspend fun insertProject(project: ProjectItem): Long {
        val effectiveProfileId = if (project.profileId > 0) project.profileId else getActiveProfileId()
        return projectDao.insertProject(project.copy(profileId = effectiveProfileId).toEntity())
    }

    suspend fun updateProject(project: ProjectItem) {
        projectDao.updateProject(project.toEntity())
    }

    suspend fun getProjectById(projectId: Long): ProjectItem? {
        return projectDao.getProjectById(projectId)?.toDomainModel()
    }

    suspend fun setProjectArchived(projectId: Long, isArchived: Boolean) {
        projectDao.setProjectArchived(projectId, isArchived)
    }

    suspend fun setProjectFavorite(projectId: Long, isFavorite: Boolean) {
        projectDao.setProjectFavorite(projectId, isFavorite)
    }

    suspend fun deleteProject(projectId: Long) {
        // Safe deletion: move associated tasks to Inbox (projectId = null), unassign trackers & subscriptions
        projectDao.unassignTasksFromProject(projectId)
        trackerRepository.unassignTrackersFromProject(projectId)
        subscriptionRepository.unassignSubscriptionsFromProject(projectId)
        projectDao.deleteProjectById(projectId)
    }

    // --- Phase 3A Label Operations ---
    suspend fun insertLabel(label: LabelItem): Long {
        val effectiveProfileId = if (label.profileId > 0) label.profileId else getActiveProfileId()
        return labelDao.insertLabel(label.copy(profileId = effectiveProfileId).toEntity())
    }

    suspend fun getOrCreateLabel(profileId: Long, name: String): LabelItem {
        val effectiveProfileId = if (profileId > 0) profileId else getActiveProfileId()
        val trimmed = name.trim()
        val existing = labelDao.getAllLabelsForProfileList(effectiveProfileId).find { it.name.equals(trimmed, ignoreCase = true) }
        if (existing != null) {
            return existing.toDomainModel(0)
        }
        val resolvedColorId = SemanticLabelColorEngine.resolveColorId(trimmed)
        val newId = labelDao.insertLabel(
            LabelEntity(
                profileId = effectiveProfileId,
                name = trimmed,
                colorId = resolvedColorId,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        return LabelItem(id = newId, profileId = effectiveProfileId, name = trimmed, colorId = resolvedColorId)
    }

    suspend fun updateLabel(label: LabelItem) {
        labelDao.updateLabel(label.toEntity())
    }

    suspend fun setLabelFavorite(labelId: Long, isFavorite: Boolean) {
        labelDao.setLabelFavorite(labelId, isFavorite)
    }

    suspend fun deleteLabel(labelId: Long) {
        // Safe deletion: remove task associations, preserve tasks
        labelDao.clearTaskRefsForLabel(labelId)
        labelDao.deleteLabelById(labelId)
    }

    // --- Seed Default Projects and Labels if empty ---
    /**
     * Intentionally a no-op: newly created profiles and clean installs must start with zero
     * synthetic projects or labels. Users create their own workspace structure or install
     * explicit opt-in templates.
     */
    suspend fun seedDefaultProjectsAndLabels() {
        // Issue 08: Never auto-seed sample projects or labels.
    }

    /**
     * Toggles completion for a task on a specific date.
     * Completing today does NOT complete future occurrences of recurring tasks.
     */
    suspend fun toggleTaskCompletion(taskId: Long, dateIso: String): Boolean? {
        val entityBefore = taskRepository.getTaskById(taskId)
        val isCompleted = taskRepository.toggleTaskCompletion(taskId, dateIso) ?: return null

        // Gamification: Deterministic anti-farming XP reward or revocation with daily diminishing returns
        // Medication tasks are strictly excluded from gamification rewards
        val isMedicationTask = database.medicationDao().getMedicationByTaskId(taskId) != null
        if (!isMedicationTask && entityBefore != null) {
            val ownerProfileId = entityBefore.profileId
            val eventKey = GamificationEngine.createEventKey("TASK_COMPLETE", taskId.toString(), dateIso)
            if (isCompleted) {
                val dailyCount = gamificationDao.getDailyRewardedTaskCount(dateIso)
                val (xp, coins) = GamificationEngine.calculateTaskXpWithDiminishingReturns(
                    dailyCount,
                    entityBefore.priority
                )
                if (xp > 0 || coins > 0) {
                    awardXpAndCoins(eventKey, xp, coins, "Completed task: ${entityBefore.title}", targetProfileId = ownerProfileId)
                }
                val scheduledToday = taskRepository.getTaskItemsWithRemindersForProfile(ownerProfileId)
                    .filter { !it.isArchived && RecurrenceEngine.isTaskScheduledOnDate(it, dateIso) }
                if (scheduledToday.isNotEmpty() && scheduledToday.all {
                        RecurrenceEngine.isCompletedOnDate(it, dateIso) || (it.recurrenceType == RecurrenceType.NONE && it.isOneTimeCompleted)
                    }) {
                    checkAndUnlockAchievement("CLEAN_SLATE", targetProfileId = ownerProfileId)
                }
            } else {
                revokeXpAndCoins(eventKey, targetProfileId = ownerProfileId)
            }
            evaluateAchievements(targetProfileId = ownerProfileId)
        }

        return isCompleted
    }

    suspend fun toggleSubtask(taskId: Long, subtaskId: String) {
        taskRepository.toggleSubtask(taskId, subtaskId)
    }

    /**
     * Reschedules an occurrence of a task from originalDateIso to newDateIso.
     */
    suspend fun rescheduleOccurrence(taskId: Long, originalDateIso: String, newDateIso: String) {
        taskRepository.rescheduleOccurrence(taskId, originalDateIso, newDateIso)
    }

    /**
     * Skips an occurrence of a recurring task on a specific date.
     */
    suspend fun skipOccurrence(taskId: Long, dateIso: String) {
        taskRepository.skipOccurrence(taskId, dateIso)
    }

    /**
     * Duplicates a task.
     */
    suspend fun duplicateTask(taskId: Long): Long {
        return taskRepository.duplicateTask(taskId)
    }

    /**
     * Archives or unarchives a task.
     */
    suspend fun setTaskArchived(taskId: Long, isArchived: Boolean) {
        taskRepository.setTaskArchived(taskId, isArchived)
    }

    /**
     * Pauses or resumes a recurring task.
     */
    suspend fun setTaskPaused(taskId: Long, isPaused: Boolean) {
        taskRepository.setTaskPaused(taskId, isPaused)
    }

    /**
     * Bulk complete tasks for a date.
     */
    suspend fun bulkCompleteTasks(taskIds: List<Long>, dateIso: String) {
        taskIds.forEach { taskId ->
            toggleTaskCompletion(taskId, dateIso)
        }
    }

    /**
     * Bulk delete tasks.
     */
    suspend fun bulkDeleteTasks(taskIds: List<Long>) {
        taskRepository.bulkDeleteTasks(taskIds)
    }

    /**
     * Bulk archive tasks.
     */
    suspend fun bulkArchiveTasks(taskIds: List<Long>, isArchived: Boolean = true) {
        taskRepository.bulkArchiveTasks(taskIds, isArchived)
    }

    // --- Habits Flow ---
    val allHabitsFlow: Flow<List<HabitItem>> = activeProfileIdFlow.flatMapLatest { profileId ->
        habitDao.getHabitsForProfile(profileId).map { entities ->
            val todayStr = DateUtils.todayString()
            entities.map { it.toDomainModel(todayStr) }
        }
    }

    suspend fun insertHabit(habit: HabitItem): Long {
        val effectiveProfileId = if (habit.profileId > 0) habit.profileId else getActiveProfileId()
        return habitDao.insertHabit(habit.copy(profileId = effectiveProfileId).toEntity())
    }

    /**
     * Atomically creates or updates a habit together with its optional v4.0.2 rules
     * inside one repository call (eliminates the race condition and duplicate-title overwrite).
     */
    suspend fun saveHabitWithConfig(
        id: Long,
        title: String,
        emoji: String,
        description: String,
        reminderTime: String?,
        colorHex: Long,
        habitType: String? = null,
        unit: String? = null,
        targetValue: Double? = null,
        targetOperator: String? = null,
        frequencyType: String? = null,
        frequencyCount: Int? = null,
        frequencyDays: String? = null
    ): Long {
        val effectiveProfileId = getActiveProfileId()
        if (id == 0L) {
            val entity = HabitItem(
                id = 0L,
                profileId = effectiveProfileId,
                title = title,
                emoji = emoji,
                description = description,
                reminderTime = reminderTime,
                colorHex = colorHex
            ).toEntity().copy(
                habitType = habitType ?: "BINARY",
                unit = unit ?: "",
                targetValue = targetValue ?: 1.0,
                targetOperator = targetOperator ?: "AT_LEAST",
                frequencyType = frequencyType ?: "DAILY",
                frequencyCount = frequencyCount ?: 1,
                frequencyDays = frequencyDays ?: ""
            )
            return habitDao.insertHabit(entity)
        } else {
            database.withTransaction {
                val existing = habitDao.getHabitById(id)
                if (existing != null && existing.profileId == effectiveProfileId) {
                    habitDao.updateHabit(
                        existing.copy(
                            title = title,
                            emoji = emoji,
                            description = description,
                            reminderTime = reminderTime,
                            colorHex = colorHex,
                            habitType = habitType ?: existing.habitType,
                            unit = unit ?: existing.unit,
                            targetValue = targetValue ?: existing.targetValue,
                            targetOperator = targetOperator ?: existing.targetOperator,
                            frequencyType = frequencyType ?: existing.frequencyType,
                            frequencyCount = frequencyCount ?: existing.frequencyCount,
                            frequencyDays = frequencyDays ?: existing.frequencyDays
                        )
                    )
                }
            }
            return id
        }
    }

    suspend fun updateHabit(habit: HabitItem) {
        habitDao.updateHabit(habit.toEntity())
    }

    suspend fun deleteHabit(habitId: Long) {
        habitDao.deleteHabitById(habitId)
    }

    suspend fun getHabitById(habitId: Long): HabitItem? {
        val todayStr = DateUtils.todayString()
        return habitDao.getHabitById(habitId)?.toDomainModel(todayStr)
    }

    suspend fun toggleHabitCompletion(habitId: Long, dateIso: String): Boolean {
        val entity = habitDao.getHabitById(habitId) ?: return false
        val completedDates = JsonMappers.parseStringList(entity.completedDatesJson).toMutableSet()
        val isNewlyCompleted = if (completedDates.contains(dateIso)) {
            completedDates.remove(dateIso)
            false
        } else {
            completedDates.add(dateIso)
            true
        }
        val updated = entity.copy(completedDatesJson = JsonMappers.serializeStringList(completedDates))
        habitDao.updateHabit(updated)

        // Gamification: Anti-farming event key & habit check-in XP (strictly profile-scoped)
        val ownerProfileId = entity.profileId
        val eventKey = GamificationEngine.createEventKey("HABIT_COMPLETE", habitId.toString(), dateIso)
        val allHabitsKey = GamificationEngine.createEventKey("HABITS_ALL_COMPLETE", "p${ownerProfileId}", dateIso)
        if (isNewlyCompleted) {
            awardXpAndCoins(
                eventKey,
                GamificationEngine.XP_HABIT_CHECKIN,
                GamificationEngine.COINS_HABIT_CHECKIN,
                "Checked in habit: ${entity.title}",
                targetProfileId = ownerProfileId
            )
            val profileHabits = habitDao.getHabitsForProfileList(ownerProfileId)
            val allDoneToday = profileHabits.isNotEmpty() && profileHabits.all { h ->
                if (h.id == habitId) true else JsonMappers.parseStringList(h.completedDatesJson).contains(dateIso)
            }
            if (allDoneToday) {
                awardXpAndCoins(
                    allHabitsKey,
                    GamificationEngine.XP_ALL_HABITS_BONUS,
                    GamificationEngine.COINS_ALL_HABITS_BONUS,
                    "Completed all habits for today!",
                    targetProfileId = ownerProfileId
                )
            }
        } else {
            revokeXpAndCoins(eventKey, targetProfileId = ownerProfileId)
            revokeXpAndCoins(allHabitsKey, targetProfileId = ownerProfileId)
        }
        evaluateAchievements(targetProfileId = ownerProfileId)

        return isNewlyCompleted
    }

    // --- 75-Day Challenge Flow (Profile-Isolated) ---
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val challengeStateFlow: Flow<ChallengeState> = activeProfileIdFlow.flatMapLatest { profileId ->
        challengeDao.getChallengeForProfileFlow(profileId).map { entity ->
            if (entity == null) {
                createDefaultChallengeState(profileId)
            } else {
                entity.toDomainModel()
            }
        }
    }

    private val challengeMutex = Mutex()

    suspend fun toggleChallengeRule(ruleId: String, dateIso: String): Boolean =
        toggleChallengeRuleForProfile(getActiveProfileId(), ruleId, dateIso)

    suspend fun toggleChallengeRuleForProfile(
        profileId: Long,
        ruleId: String,
        dateIso: String
    ): Boolean = challengeMutex.withLock {
        var entity = challengeDao.getChallengeForProfile(profileId)
        if (entity == null) {
            val defaultState = createDefaultChallengeState(profileId)
            entity = defaultState.toEntity()
            challengeDao.insertOrUpdateChallenge(entity)
        }

        val logs = JsonMappers.parseChallengeDailyLogs(entity.dailyLogsJson).toMutableMap()
        val currentLog = logs[dateIso] ?: ChallengeDailyLog(dateIso = dateIso)
        val completedSet = currentLog.completedRuleIds.toMutableSet()

        val isNewlyCompleted = if (completedSet.contains(ruleId)) {
            completedSet.remove(ruleId)
            false
        } else {
            completedSet.add(ruleId)
            true
        }

        val updatedLog = currentLog.copy(completedRuleIds = completedSet)
        logs[dateIso] = updatedLog

        val updatedEntity = entity.copy(
            dailyLogsJson = JsonMappers.serializeChallengeDailyLogs(logs)
        )
        challengeDao.insertOrUpdateChallenge(updatedEntity)

        // Gamification: Anti-farming event key & challenge objective XP
        val ruleEventKey = GamificationEngine.createEventKey("CHALLENGE_RULE", ruleId, dateIso)
        if (isNewlyCompleted) {
            awardXpAndCoins(
                eventKey = ruleEventKey,
                xp = GamificationEngine.XP_CHALLENGE_OBJECTIVE,
                coins = GamificationEngine.COINS_CHALLENGE_OBJECTIVE,
                description = "Completed challenge objective: $ruleId",
                targetProfileId = profileId
            )
        } else {
            revokeXpAndCoins(ruleEventKey, targetProfileId = profileId)
        }
        evaluateAchievements(targetProfileId = profileId)

        isNewlyCompleted
    }

    /**
     * Atomically resets only the 75-Day Challenge progress for [profileId] (or active profile).
     * Clears daily completion logs, streak, and progress; sets the new Day 1 start date;
     * and preserves active challenge rules (when [preserveRules] is true), tasks, habits,
     * projects, and other profiles' challenge data.
     */
    suspend fun resetChallenge(
        newStartDateIso: String,
        preserveRules: Boolean = true,
        customRules: List<ChallengeRule>? = null,
        profileId: Long? = null
    ): ChallengeState = challengeMutex.withLock {
        val targetProfileId = profileId ?: getActiveProfileId()
        val validStartDate = if (DateUtils.isValidIsoDate(newStartDateIso)) {
            newStartDateIso.trim()
        } else {
            DateUtils.todayString()
        }

        lateinit var savedEntity: ChallengeEntity
        database.withTransaction {
            val existing = challengeDao.getChallengeForProfile(targetProfileId)
            val existingRules = existing?.let { JsonMappers.parseChallengeRules(it.rulesJson) }.orEmpty()
            val rulesToUse = when {
                customRules != null -> customRules
                preserveRules && existingRules.isNotEmpty() -> existingRules
                else -> DefaultChallengeRules.list
            }
            savedEntity = ChallengeEntity(
                id = targetProfileId,
                startDateIso = validStartDate,
                targetDays = existing?.targetDays ?: 75,
                status = ChallengeStatus.ACTIVE.name,
                rulesJson = JsonMappers.serializeChallengeRules(rulesToUse),
                dailyLogsJson = "{}",
                createdAt = System.currentTimeMillis()
            )
            challengeDao.insertOrUpdateChallenge(savedEntity)
        }
        savedEntity.toDomainModel()
    }

    suspend fun restartChallenge(newStartDateIso: String, customRules: List<ChallengeRule>? = null) {
        resetChallenge(
            newStartDateIso = newStartDateIso,
            preserveRules = customRules == null,
            customRules = customRules
        )
    }

    // --- Water Log Flow (Strictly Profile-Scoped) ---
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getWaterLogForDate(dateIso: String): Flow<WaterLogEntity> {
        return activeProfileIdFlow.flatMapLatest { profileId ->
            combine(
                waterLogDao.getWaterLogForProfileFlow(profileId, dateIso),
                profileSurveyDao.getSurveyForProfileFlow(profileId),
                preferences.waterGoalMl
            ) { log, survey, globalGoal ->
                val resolvedGoal = survey?.dailyWaterGoalMl ?: globalGoal
                log ?: WaterLogEntity(
                    dateIso = dateIso,
                    amountMl = 0,
                    goalMl = resolvedGoal,
                    profileId = profileId
                )
            }
        }
    }

    suspend fun addWater(amountDelta: Int, dateIso: String, goalMl: Int = 2000) {
        addWaterForProfile(getActiveProfileId(), amountDelta, dateIso, goalMl)
    }

    suspend fun addWaterForProfile(
        profileId: Long,
        amountDelta: Int,
        dateIso: String,
        goalMl: Int? = null
    ) {
        val current = waterLogDao.getWaterLogForProfile(profileId, dateIso)
        val currentAmount = current?.amountMl ?: 0
        val newAmount = (currentAmount + amountDelta).coerceAtLeast(0)
        val resolvedGoal = current?.goalMl
            ?: goalMl
            ?: profileSurveyDao.getSurveyForProfile(profileId)?.dailyWaterGoalMl?.takeIf { it > 0 }
            ?: preferences.waterGoalMl.first().coerceAtLeast(1)
        val updated = WaterLogEntity(
            dateIso = dateIso,
            amountMl = newAmount,
            goalMl = resolvedGoal,
            updatedAt = System.currentTimeMillis(),
            profileId = profileId
        )
        waterLogDao.insertOrUpdateWaterLog(updated)
    }

    suspend fun resetWater(dateIso: String) {
        val profileId = getActiveProfileId()
        val current = waterLogDao.getWaterLogForProfile(profileId, dateIso) ?: return
        waterLogDao.insertOrUpdateWaterLog(current.copy(amountMl = 0, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateWaterGoal(goalMl: Int, dateIso: String) {
        val profileId = getActiveProfileId()
        if (profileId == ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID) {
            preferences.setWaterGoalMl(goalMl)
        }
        val existingSurvey = profileSurveyDao.getSurveyForProfile(profileId)
        val validSurveyGoal = goalMl.takeIf {
            it in ProfileSurveyEntity.MIN_WATER_GOAL_ML..ProfileSurveyEntity.MAX_WATER_GOAL_ML
        }
        if (validSurveyGoal != null) {
            profileSurveyDao.insertOrUpdateSurvey(
                (existingSurvey ?: ProfileSurveyEntity(
                    profileId = profileId,
                    isCompleted = false,
                    isSkipped = false
                )).copy(
                    dailyWaterGoalMl = validSurveyGoal,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        val current = waterLogDao.getWaterLogForProfile(profileId, dateIso)
        if (current != null) {
            waterLogDao.insertOrUpdateWaterLog(current.copy(goalMl = goalMl, updatedAt = System.currentTimeMillis()))
        } else {
            waterLogDao.insertOrUpdateWaterLog(
                WaterLogEntity(
                    dateIso = dateIso,
                    amountMl = 0,
                    goalMl = goalMl,
                    updatedAt = System.currentTimeMillis(),
                    profileId = profileId
                )
            )
        }
    }

    // --- Default Routine Installation ---
    suspend fun installDefaultRoutinesAndHabits(force: Boolean = false) {
        val alreadyInstalled = preferences.hasInstalledDefaultRoutines.first()
        if (alreadyInstalled && !force) return

        val todayIso = DateUtils.todayString()

        // 1. Install Default Habits if none exist
        DefaultHabits.list.forEach { habit ->
            val habitEntity = HabitEntity(
                title = habit.title,
                emoji = habit.emoji,
                description = habit.description,
                reminderTime = habit.reminderTime,
                colorHex = habit.colorHex,
                completedDatesJson = "[]",
                orderIndex = habit.orderIndex,
                createdAt = System.currentTimeMillis()
            )
            habitDao.insertHabit(habitEntity)
        }

        // 2. Install Default Schedule Tasks
        val defaultTasks = listOf(
            TaskItem(
                title = "Sleep & Full Recovery (9:30 PM – 5:30 AM)",
                emoji = "😴",
                description = "Consistent circadian rhythm: wind down at 9:00 PM, lights off at 9:30 PM",
                category = "Habits & Daily Routine",
                priority = TaskPriority.HIGH,
                dueDateIso = todayIso,
                dueTime = "21:30",
                durationMinutes = 480, // 8 hours
                recurrenceType = RecurrenceType.DAILY,
                isReminderEnabled = true,
                reminderMinutesBefore = 30
            ),
            TaskItem(
                title = "Laundry Routine",
                emoji = "🧺",
                description = "Wash, dry, fold and organize clothes",
                category = "Home & Cleaning",
                priority = TaskPriority.MEDIUM,
                dueDateIso = todayIso,
                dueTime = "18:00",
                durationMinutes = 60,
                recurrenceType = RecurrenceType.SELECTED_WEEKDAYS,
                recurrenceDaysOfWeek = listOf("TUESDAY", "THURSDAY", "SUNDAY"),
                isReminderEnabled = true
            ),
            TaskItem(
                title = "Light Room Cleaning & Declutter",
                emoji = "🧹",
                description = "Dust surfaces, clear desk, empty trash",
                category = "Home & Cleaning",
                priority = TaskPriority.LOW,
                dueDateIso = todayIso,
                dueTime = "19:30",
                durationMinutes = 30,
                recurrenceType = RecurrenceType.SELECTED_WEEKDAYS,
                recurrenceDaysOfWeek = listOf("MONDAY", "WEDNESDAY", "FRIDAY", "SATURDAY")
            ),
            TaskItem(
                title = "Sunday Deep Cleaning",
                emoji = "🧽",
                description = "Mop floors, sanitize bathroom, deep vacuum and sheet change",
                category = "Home & Cleaning",
                priority = TaskPriority.HIGH,
                dueDateIso = todayIso,
                dueTime = "10:00",
                durationMinutes = 90,
                recurrenceType = RecurrenceType.SELECTED_WEEKDAYS,
                recurrenceDaysOfWeek = listOf("SUNDAY"),
                isReminderEnabled = true
            ),
            TaskItem(
                title = "Wednesday Head Bath",
                emoji = "🚿",
                description = "Mid-week scalp cleanse and hair wash",
                category = "Personal & Self-Care",
                priority = TaskPriority.MEDIUM,
                dueDateIso = todayIso,
                dueTime = "07:00",
                durationMinutes = 30,
                recurrenceType = RecurrenceType.SELECTED_WEEKDAYS,
                recurrenceDaysOfWeek = listOf("WEDNESDAY")
            ),
            TaskItem(
                title = "Saturday Herbal Oil Head Bath",
                emoji = "💆‍♂️",
                description = "Traditional warm oil scalp massage and deep conditioning",
                category = "Personal & Self-Care",
                priority = TaskPriority.MEDIUM,
                dueDateIso = todayIso,
                dueTime = "08:00",
                durationMinutes = 45,
                recurrenceType = RecurrenceType.SELECTED_WEEKDAYS,
                recurrenceDaysOfWeek = listOf("SATURDAY")
            ),
            TaskItem(
                title = "Replace Toothbrush",
                emoji = "🪥",
                description = "Dental hygiene: replace toothbrush head every 6 months",
                category = "Hospital & Family Health",
                priority = TaskPriority.MEDIUM,
                dueDateIso = todayIso,
                dueTime = "09:00",
                durationMinutes = 15,
                recurrenceType = RecurrenceType.EVERY_6_MONTHS,
                isReminderEnabled = true
            ),
            TaskItem(
                title = "Daily 2-Liter Hydration Goal",
                emoji = "💧",
                description = "Drink pure water consistently across morning, afternoon and evening",
                category = "Personal & Self-Care",
                priority = TaskPriority.HIGH,
                dueDateIso = todayIso,
                dueTime = "12:00",
                durationMinutes = 15,
                recurrenceType = RecurrenceType.DAILY
            ),
            TaskItem(
                title = "Daily Yoga & Flexibility",
                emoji = "🧘",
                description = "Surya Namaskaram, physical postures and dynamic stretching",
                category = "Habits & Daily Routine",
                priority = TaskPriority.HIGH,
                dueDateIso = todayIso,
                dueTime = "06:30",
                durationMinutes = 30,
                recurrenceType = RecurrenceType.DAILY,
                isReminderEnabled = true
            ),
            TaskItem(
                title = "Mindful Meditation & Stillness",
                emoji = "🧘",
                description = "Mindful breathing, mental clarity and inner focus",
                category = "Habits & Daily Routine",
                priority = TaskPriority.HIGH,
                dueDateIso = todayIso,
                dueTime = "07:00",
                durationMinutes = 20,
                recurrenceType = RecurrenceType.DAILY,
                isReminderEnabled = true
            ),
            TaskItem(
                title = "Weekly Review & Next Week Planning",
                emoji = "📊",
                description = "Audit habit streaks, review finance expenses, schedule priorities",
                category = "Planning & Reviews",
                priority = TaskPriority.HIGH,
                dueDateIso = todayIso,
                dueTime = "16:00",
                durationMinutes = 60,
                recurrenceType = RecurrenceType.SELECTED_WEEKDAYS,
                recurrenceDaysOfWeek = listOf("SUNDAY"),
                isReminderEnabled = true
            ),
            TaskItem(
                title = "Monthly Life & Financial Audit",
                emoji = "🎯",
                description = "Review budget, update investment targets, check annual goals",
                category = "Planning & Reviews",
                priority = TaskPriority.HIGH,
                dueDateIso = todayIso,
                dueTime = "10:00",
                durationMinutes = 60,
                recurrenceType = RecurrenceType.MONTHLY,
                isReminderEnabled = true
            )
        )

        defaultTasks.forEach { task ->
            taskRepository.insertTask(task)
        }

        // 3. Initialize 75-Day Challenge
        restartChallenge(newStartDateIso = todayIso)

        preferences.setHasInstalledDefaultRoutines(true)
    }

    // --- Entity Domain Mappings ---

    private fun ProjectEntity.toDomainModel(taskCount: Int = 0, completedCount: Int = 0): ProjectItem {
        return ProjectItem(
            id = id,
            profileId = profileId,
            name = name,
            description = description,
            colorId = colorId,
            emoji = emoji,
            isFavorite = isFavorite,
            isArchived = isArchived,
            orderIndex = orderIndex,
            soundEffect = soundEffect,
            taskCount = taskCount,
            completedCount = completedCount,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun ProjectItem.toEntity(): ProjectEntity {
        return ProjectEntity(
            id = id,
            profileId = profileId,
            name = name,
            description = description,
            colorId = colorId,
            emoji = emoji,
            isFavorite = isFavorite,
            isArchived = isArchived,
            orderIndex = orderIndex,
            soundEffect = soundEffect,
            createdAt = createdAt,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun LabelEntity.toDomainModel(taskCount: Int = 0): LabelItem {
        return LabelItem(
            id = id,
            profileId = profileId,
            name = name,
            colorId = colorId,
            isFavorite = isFavorite,
            isArchived = isArchived,
            orderIndex = orderIndex,
            taskCount = taskCount,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun LabelItem.toEntity(): LabelEntity {
        return LabelEntity(
            id = id,
            profileId = profileId,
            name = name,
            colorId = colorId,
            isFavorite = isFavorite,
            isArchived = isArchived,
            orderIndex = orderIndex,
            createdAt = createdAt,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun HabitEntity.toDomainModel(todayIso: String): HabitItem {
        val completedSet = JsonMappers.parseStringList(completedDatesJson).toSet()
        val isCompletedToday = completedSet.contains(todayIso)

        var currentStreak = 0
        var longestStreak = 0
        var tempStreak = 0

        val last7Days = DateUtils.getLastNDays(7)
        var weeklyCompletions = 0
        for (day in last7Days) {
            if (completedSet.contains(day)) {
                weeklyCompletions++
            }
        }
        val weeklyRate = weeklyCompletions.toFloat() / 7f

        var checkDate = todayIso
        if (!completedSet.contains(checkDate)) {
            checkDate = DateUtils.addDays(todayIso, -1)
        }

        while (completedSet.contains(checkDate)) {
            currentStreak++
            checkDate = DateUtils.addDays(checkDate, -1)
        }

        val historyDays = DateUtils.getLastNDays(60)
        for (day in historyDays) {
            if (completedSet.contains(day)) {
                tempStreak++
                if (tempStreak > longestStreak) longestStreak = tempStreak
            } else {
                tempStreak = 0
            }
        }
        if (currentStreak > longestStreak) longestStreak = currentStreak

        return HabitItem(
            id = id,
            profileId = profileId,
            title = title,
            emoji = emoji,
            description = description,
            reminderTime = reminderTime,
            colorHex = colorHex,
            completedDates = completedSet,
            isCompletedToday = isCompletedToday,
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            weeklyCompletionRate = weeklyRate,
            orderIndex = orderIndex,
            createdAt = createdAt
        )
    }

    private fun HabitItem.toEntity(): HabitEntity {
        return HabitEntity(
            id = id,
            profileId = profileId,
            title = title,
            emoji = emoji,
            description = description,
            reminderTime = reminderTime,
            colorHex = colorHex,
            completedDatesJson = JsonMappers.serializeStringList(completedDates),
            orderIndex = orderIndex,
            createdAt = createdAt
        )
    }

    private fun ChallengeEntity.toDomainModel(): ChallengeState {
        val rules = JsonMappers.parseChallengeRules(rulesJson).ifEmpty { DefaultChallengeRules.list }
        val logs = JsonMappers.parseChallengeDailyLogs(dailyLogsJson)

        val todayIso = DateUtils.todayString()
        val daysSinceStart = DateUtils.daysBetween(startDateIso, todayIso)
        val currentDay = (daysSinceStart + 1).coerceIn(1, targetDays)

        var completedDays = 0
        var missedDays = 0
        var currentStreak = 0

        if (daysSinceStart > 0) {
            val pastDaysToInspect = minOf(daysSinceStart, targetDays)
            for (i in 0 until pastDaysToInspect) {
                val date = DateUtils.addDays(startDateIso, i)
                val log = logs[date]
                val allRulesDone = log != null && rules.isNotEmpty() && rules.all { log.completedRuleIds.contains(it.id) }
                if (allRulesDone) {
                    completedDays++
                    currentStreak++
                } else {
                    missedDays++
                    currentStreak = 0
                }
            }
        }

        if (daysSinceStart in 0 until targetDays) {
            val todayLog = logs[todayIso]
            val todayAllDone = todayLog != null && rules.isNotEmpty() && rules.all { todayLog.completedRuleIds.contains(it.id) }
            if (todayAllDone) {
                completedDays++
                currentStreak++
            }
        }

        completedDays = completedDays.coerceIn(0, targetDays)
        val progress = (completedDays.toFloat() / targetDays.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

        return ChallengeState(
            id = id,
            startDateIso = startDateIso,
            targetDays = targetDays,
            status = when (status) {
                "COMPLETED" -> ChallengeStatus.COMPLETED
                "RESTARTED" -> ChallengeStatus.RESTARTED
                else -> ChallengeStatus.ACTIVE
            },
            rules = rules,
            logs = logs,
            currentDayNumber = currentDay,
            completedDaysCount = completedDays,
            missedDaysCount = missedDays,
            progressPercentage = progress,
            currentStreak = currentStreak,
            createdAt = createdAt
        )
    }

    private fun ChallengeState.toEntity(): ChallengeEntity {
        return ChallengeEntity(
            id = id,
            startDateIso = startDateIso,
            targetDays = targetDays,
            status = status.name,
            rulesJson = JsonMappers.serializeChallengeRules(rules),
            dailyLogsJson = JsonMappers.serializeChallengeDailyLogs(logs),
            createdAt = createdAt
        )
    }

    private fun createDefaultChallengeState(profileId: Long = ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID): ChallengeState {
        val todayIso = DateUtils.todayString()
        return ChallengeState(
            id = profileId,
            startDateIso = todayIso,
            targetDays = 75,
            status = ChallengeStatus.ACTIVE,
            rules = DefaultChallengeRules.list,
            logs = emptyMap(),
            currentDayNumber = 1,
            completedDaysCount = 0,
            missedDaysCount = 0,
            progressPercentage = 0f,
            currentStreak = 0
        )
    }

    // --- Challenge Customization & Presets (Profile-Isolated) ---
    suspend fun updateChallengeRules(newRules: List<ChallengeRule>, resetProgress: Boolean = false) {
        val profileId = getActiveProfileId()
        val current = challengeDao.getChallengeForProfile(profileId)?.toDomainModel() ?: createDefaultChallengeState(profileId)
        val updated = if (resetProgress) {
            current.copy(
                id = profileId,
                startDateIso = DateUtils.todayString(),
                rules = newRules,
                logs = emptyMap(),
                currentDayNumber = 1,
                completedDaysCount = 0,
                missedDaysCount = 0,
                progressPercentage = 0f,
                currentStreak = 0,
                createdAt = System.currentTimeMillis()
            )
        } else {
            current.copy(id = profileId, rules = newRules)
        }
        challengeDao.insertOrUpdateChallenge(updated.toEntity())
    }

    suspend fun applyChallengePreset(preset: ChallengePreset, resetProgress: Boolean = false) {
        updateChallengeRules(preset.rules, resetProgress)
        preferences.setWaterGoalMl(preset.waterTargetMl)
    }

    suspend fun addCustomChallengeRule(title: String, emoji: String, description: String) {
        val profileId = getActiveProfileId()
        val current = challengeDao.getChallengeForProfile(profileId)?.toDomainModel() ?: createDefaultChallengeState(profileId)
        val newRule = ChallengeRule(
            id = "custom_rule_${System.currentTimeMillis()}",
            title = title,
            emoji = emoji.ifBlank { "🎯" },
            description = description
        )
        val updatedRules = current.rules + newRule
        challengeDao.insertOrUpdateChallenge(current.copy(id = profileId, rules = updatedRules).toEntity())
    }

    suspend fun removeChallengeRule(ruleId: String) {
        val profileId = getActiveProfileId()
        val current = challengeDao.getChallengeForProfile(profileId)?.toDomainModel() ?: return
        val updatedRules = current.rules.filterNot { it.id == ruleId }
        challengeDao.insertOrUpdateChallenge(current.copy(id = profileId, rules = updatedRules).toEntity())
    }

    suspend fun editChallengeRule(ruleId: String, title: String, emoji: String, description: String) {
        val profileId = getActiveProfileId()
        val current = challengeDao.getChallengeForProfile(profileId)?.toDomainModel() ?: return
        val updatedRules = current.rules.map {
            if (it.id == ruleId) it.copy(title = title, emoji = emoji.ifBlank { it.emoji }, description = description) else it
        }
        challengeDao.insertOrUpdateChallenge(current.copy(id = profileId, rules = updatedRules).toEntity())
    }

    // --- Honeycomb Shortcuts Flow & CRUD ---
    val allHoneycombShortcutsFlow: Flow<List<HoneycombShortcut>> = activeProfileIdFlow.flatMapLatest { profileId ->
        honeycombShortcutDao.getShortcutsForProfile(profileId).map { list ->
            list.map { it.toDomainModel() }
        }
    }

    suspend fun getHoneycombShortcutsList(): List<HoneycombShortcut> {
        val activeProfileId = getActiveProfileId()
        return honeycombShortcutDao.getShortcutsForProfileList(activeProfileId).map { it.toDomainModel() }
    }

    suspend fun insertHoneycombShortcut(shortcut: HoneycombShortcut): Long {
        val effectiveProfileId = if (shortcut.profileId > 0) shortcut.profileId else getActiveProfileId()
        return honeycombShortcutDao.insertShortcut(shortcut.copy(profileId = effectiveProfileId).toEntity())
    }

    suspend fun updateHoneycombShortcut(shortcut: HoneycombShortcut) {
        honeycombShortcutDao.insertShortcut(shortcut.toEntity())
    }

    suspend fun deleteHoneycombShortcut(id: Long) {
        honeycombShortcutDao.deleteShortcutById(id)
    }

    suspend fun saveHoneycombShortcutsOrder(orderedList: List<HoneycombShortcut>) {
        val entities = orderedList.mapIndexed { index, item ->
            item.copy(orderIndex = index).toEntity()
        }
        honeycombShortcutDao.insertShortcuts(entities)
    }

    suspend fun seedDefaultHoneycombShortcuts() {
        val profileId = getActiveProfileId()
        val existing = honeycombShortcutDao.getShortcutsForProfileList(profileId)
        // Do not auto-install template shortcuts on fresh install or upgrade.
        // An empty Room database must remain empty across Home and widget.
        if (existing.isNotEmpty()) {
            // Check for any duplicate / overlapping coordinates and de-overlap them
            val occupied = mutableSetOf<Pair<Int, Int>>()
            var nextR = 0
            fun findNextFree(): Pair<Int, Int> {
                while (nextR < 100) {
                    val rowLen = if (nextR % 2 == 0) 3 else 2
                    for (q in 0 until rowLen) {
                        val candidate = Pair(q, nextR)
                        if (candidate !in occupied) {
                            return candidate
                        }
                    }
                    nextR++
                }
                return Pair(0, (occupied.maxOfOrNull { it.second } ?: 0) + 1)
            }

            existing.forEach { entity ->
                val coord = Pair(entity.coordQ, entity.coordR)
                if (coord !in occupied) {
                    occupied.add(coord)
                } else {
                    val freeCoord = findNextFree()
                    occupied.add(freeCoord)
                    honeycombShortcutDao.updateCoords(entity.id, freeCoord.first, freeCoord.second, entity.orderIndex)
                }
            }
        }
    }

    suspend fun resetHoneycombShortcutsToDefault() {
        val profileId = getActiveProfileId()
        honeycombShortcutDao.deleteAllShortcutsForProfile(profileId)
        val coords = HoneycombLayoutTemplate.generateCoordinates(HoneycombLayoutTemplate.STANDARD, DefaultHoneycombShortcuts.list.size)
        val entities = DefaultHoneycombShortcuts.list.mapIndexed { index, item ->
            val (q, r) = coords.getOrElse(index) { Pair(index % 3, index / 3) }
            item.copy(profileId = profileId, orderIndex = index, coordQ = q, coordR = r).toEntity()
        }
        honeycombShortcutDao.insertShortcuts(entities)
    }

    suspend fun applyHoneycombTemplate(template: HoneycombLayoutTemplate) {
        val profileId = getActiveProfileId()
        val shortcuts = honeycombShortcutDao.getShortcutsForProfileList(profileId)
        if (shortcuts.isEmpty()) {
            // Do not fabricate sample shortcuts on an empty profile; layout template applies to user shortcuts.
            return
        }
        val coords = HoneycombLayoutTemplate.generateCoordinates(template, shortcuts.size)
        shortcuts.forEachIndexed { index, entity ->
            val coord = coords.getOrElse(index) { Pair(index % 3, index / 3) }
            honeycombShortcutDao.updateCoords(entity.id, coord.first, coord.second, index)
        }
    }

    suspend fun updateShortcutCoords(id: Long, q: Int, r: Int, orderIndex: Int) {
        honeycombShortcutDao.updateCoords(id, q, r, orderIndex)
    }

    // --- TRASH BIN REPOSITORY ---
    val allTrashItemsFlow: Flow<List<TrashItem>> = activeProfileIdFlow.flatMapLatest { profileId ->
        trashDao.getTrashItemsForProfile(profileId).map { list ->
            list.map { it.toDomainModel() }
        }
    }

    private suspend fun getTrashRetentionMillis(): Long {
        val days = runCatching { preferences.trashRetentionDays.first() }.getOrDefault(30).toLong().coerceIn(1L, 365L)
        return days * 24L * 60L * 60L * 1000L
    }

    suspend fun softDeleteTask(task: TaskItem) {
        taskRepository.softDeleteTask(task, getTrashRetentionMillis())
    }

    suspend fun softDeleteHabit(habit: HabitItem) {
        val effectiveProfileId = if (habit.profileId > 0) habit.profileId else getActiveProfileId()
        val payload = JSONObject().apply {
            put("id", habit.id)
            put("title", habit.title)
            put("emoji", habit.emoji)
            put("description", habit.description)
            put("reminderTime", habit.reminderTime)
            put("colorHex", habit.colorHex)
            put("profileId", effectiveProfileId)
        }.toString()
        trashDao.insertTrashItem(
            TrashItemEntity(
                profileId = effectiveProfileId,
                itemType = "HABIT",
                originalId = habit.id,
                title = habit.title,
                subtitle = "Habit item",
                originalPayloadJson = payload,
                expiresAt = System.currentTimeMillis() + getTrashRetentionMillis()
            )
        )
        habitDao.deleteHabitById(habit.id)
    }

    suspend fun softDeleteProject(project: ProjectItem) {
        val effectiveProfileId = if (project.profileId > 0) project.profileId else getActiveProfileId()
        val payload = JSONObject().apply {
            put("id", project.id)
            put("name", project.name)
            put("description", project.description)
            put("colorId", project.colorId)
            put("emoji", project.emoji)
            put("profileId", effectiveProfileId)
        }.toString()
        trashDao.insertTrashItem(
            TrashItemEntity(
                profileId = effectiveProfileId,
                itemType = "PROJECT",
                originalId = project.id,
                title = project.name,
                subtitle = "Project folder",
                originalPayloadJson = payload,
                expiresAt = System.currentTimeMillis() + getTrashRetentionMillis()
            )
        )
        projectDao.deleteProjectById(project.id)
    }

    suspend fun softDeleteLabel(label: LabelItem) {
        val effectiveProfileId = if (label.profileId > 0) label.profileId else getActiveProfileId()
        val payload = JSONObject().apply {
            put("id", label.id)
            put("name", label.name)
            put("colorId", label.colorId)
            put("profileId", effectiveProfileId)
        }.toString()
        trashDao.insertTrashItem(
            TrashItemEntity(
                profileId = effectiveProfileId,
                itemType = "LABEL",
                originalId = label.id,
                title = "#${label.name}",
                subtitle = "Label tag",
                originalPayloadJson = payload,
                expiresAt = System.currentTimeMillis() + getTrashRetentionMillis()
            )
        )
        labelDao.deleteLabelById(label.id)
    }

    suspend fun restoreTrashItem(id: Long): Boolean {
        val item = trashDao.getTrashItemById(id) ?: return false
        try {
            val json = JSONObject(item.originalPayloadJson)
            val effectiveProfileId = item.profileId
            when (item.itemType) {
                "TASK" -> {
                    taskRepository.insertTaskEntity(
                        TaskEntity(
                            id = json.optLong("id", 0L),
                            profileId = effectiveProfileId,
                            title = json.getString("title"),
                            emoji = json.optString("emoji", ""),
                            description = json.optString("description", ""),
                            category = json.optString("category", "Habits & Daily Routine"),
                            priority = json.optString("priority", "P3"),
                            dueDateIso = json.optString("dueDateIso", DateUtils.todayString()),
                            dueTime = if (json.isNull("dueTime")) null else json.optString("dueTime"),
                            projectId = if (json.isNull("projectId")) null else json.optLong("projectId")
                        )
                    )
                }
                "HABIT" -> {
                    habitDao.insertHabit(
                        HabitEntity(
                            id = json.optLong("id", 0L),
                            profileId = effectiveProfileId,
                            title = json.getString("title"),
                            emoji = json.optString("emoji", "✨"),
                            description = json.optString("description", ""),
                            reminderTime = if (json.isNull("reminderTime")) null else json.optString("reminderTime"),
                            colorHex = json.optLong("colorHex", 0xFF3B82F6)
                        )
                    )
                }
                "PROJECT" -> {
                    projectDao.insertProject(
                        ProjectEntity(
                            id = json.optLong("id", 0L),
                            profileId = effectiveProfileId,
                            name = json.getString("name"),
                            description = json.optString("description", ""),
                            colorId = json.optString("colorId", "charcoal"),
                            emoji = json.optString("emoji", "📁")
                        )
                    )
                }
                "LABEL" -> {
                    labelDao.insertLabel(
                        LabelEntity(
                            id = json.optLong("id", 0L),
                            profileId = effectiveProfileId,
                            name = json.getString("name"),
                            colorId = json.optString("colorId", "charcoal")
                        )
                    )
                }
            }
            trashDao.deleteTrashItemById(id)
            return true
        } catch (e: Exception) {
            android.util.Log.e("LifeRepository", "Failed to restore trash item $id: ${e.message}")
            return false
        }
    }

    suspend fun deleteTrashItemPermanently(id: Long) {
        trashDao.deleteTrashItemById(id)
    }

    suspend fun clearTrash() {
        trashDao.clearTrash()
    }

    suspend fun cleanupExpiredTrash(): Int {
        return trashDao.cleanupExpiredTrash(System.currentTimeMillis())
    }

    // --- PLANNING REPOSITORY ---
    val allPlansFlow: Flow<List<PlanItem>> = activeProfileIdFlow.flatMapLatest { profileId ->
        planDao.getPlansForProfile(profileId).map { list ->
            list.map { planEntity ->
                val milestones = planDao.getMilestonesForPlanList(planEntity.id).map {
                    PlanMilestone(it.id, it.planId, it.title, it.isCompleted, it.orderIndex)
                }
                val linkedTaskIds = planDao.getTaskIdsForPlan(planEntity.id)
                planEntity.toDomainModel(milestones, linkedTaskIds)
            }
        }
    }

    fun getPlansByLevel(level: PlanLevel): Flow<List<PlanItem>> = activeProfileIdFlow.flatMapLatest { profileId ->
        planDao.getPlansByLevelForProfile(profileId, level.name).map { list ->
            list.map { planEntity ->
                val milestones = planDao.getMilestonesForPlanList(planEntity.id).map {
                    PlanMilestone(it.id, it.planId, it.title, it.isCompleted, it.orderIndex)
                }
                val linkedTaskIds = planDao.getTaskIdsForPlan(planEntity.id)
                planEntity.toDomainModel(milestones, linkedTaskIds)
            }
        }
    }

    suspend fun insertPlan(plan: PlanItem, milestoneTitles: List<String>, linkedTaskIds: List<Long>): Long {
        val effectiveProfileId = if (plan.profileId > 0) plan.profileId else getActiveProfileId()
        val planId = planDao.insertPlan(plan.copy(profileId = effectiveProfileId).toEntity())
        if (milestoneTitles.isNotEmpty()) {
            val milestones = milestoneTitles.mapIndexed { idx, title ->
                PlanMilestoneEntity(planId = planId, title = title, isCompleted = false, orderIndex = idx)
            }
            planDao.insertMilestones(milestones)
        }
        if (linkedTaskIds.isNotEmpty()) {
            val refs = linkedTaskIds.map { PlanTaskCrossRef(planId = planId, taskId = it) }
            planDao.insertPlanTaskCrossRefs(refs)
        }
        return planId
    }

    suspend fun updatePlan(
        plan: PlanItem,
        milestoneTitles: List<String>? = null,
        linkedTaskIds: List<Long>? = null
    ) {
        planDao.updatePlan(plan.toEntity())
        if (milestoneTitles != null) {
            planDao.deleteMilestonesForPlan(plan.id)
            val newMilestones = milestoneTitles.mapIndexed { idx, title ->
                PlanMilestoneEntity(planId = plan.id, title = title, isCompleted = false, orderIndex = idx)
            }
            planDao.insertMilestones(newMilestones)
        }
        if (linkedTaskIds != null) {
            planDao.clearTasksForPlan(plan.id)
            val refs = linkedTaskIds.map { PlanTaskCrossRef(planId = plan.id, taskId = it) }
            planDao.insertPlanTaskCrossRefs(refs)
        }
    }

    suspend fun toggleMilestoneCompletion(milestoneId: Long, isCompleted: Boolean) {
        planDao.updateMilestoneCompletion(milestoneId, isCompleted)
    }

    suspend fun deletePlan(id: Long) {
        planDao.deletePlanById(id)
    }

    fun getMilestonesForPlan(planId: Long): Flow<List<PlanMilestone>> = planDao.getMilestonesForPlan(planId).map { list ->
        list.map { PlanMilestone(it.id, it.planId, it.title, it.isCompleted, it.orderIndex) }
    }

    // --- LIFE ROADMAP REPOSITORY (Profile-Scoped Life Milestones & Dreams, Issue 17) ---
    @OptIn(ExperimentalCoroutinesApi::class)
    val lifeMilestonesFlow: Flow<List<LifeMilestone>> = activeProfileIdFlow.flatMapLatest { profileId ->
        lifeRoadmapDao.getMilestonesForProfile(profileId).map { list -> list.map { it.toDomainModel() } }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val lifeDreamsFlow: Flow<List<LifeDream>> = activeProfileIdFlow.flatMapLatest { profileId ->
        lifeRoadmapDao.getDreamsForProfile(profileId).map { list -> list.map { it.toDomainModel() } }
    }

    suspend fun getLifeMilestonesForProfileList(profileId: Long): List<LifeMilestone> {
        return lifeRoadmapDao.getMilestonesForProfileList(profileId).map { it.toDomainModel() }
    }

    suspend fun getLifeDreamsForProfileList(profileId: Long): List<LifeDream> {
        return lifeRoadmapDao.getDreamsForProfileList(profileId).map { it.toDomainModel() }
    }

    suspend fun saveLifeMilestone(milestone: LifeMilestone): Long {
        val cleanTitle = milestone.title.trim()
        require(cleanTitle.isNotEmpty()) { "Milestone title cannot be blank" }
        val effectiveProfileId = if (milestone.profileId > 0) milestone.profileId else getActiveProfileId()
        val now = System.currentTimeMillis()
        val clampedProgress = milestone.progressPercent.coerceIn(0, 100)
        val normalizedDate = milestone.targetDateIso?.trim()?.ifBlank { null }
        val entity = LifeMilestoneEntity(
            id = milestone.id,
            profileId = effectiveProfileId,
            title = cleanTitle,
            description = milestone.description.trim(),
            category = milestone.category.trim().ifBlank { "Personal" },
            targetDateIso = normalizedDate,
            timeHorizon = milestone.timeHorizon.name,
            status = milestone.status.name,
            progressPercent = if (milestone.status == LifeMilestoneStatus.ACHIEVED && clampedProgress < 100) 100 else clampedProgress,
            notes = milestone.notes.trim(),
            linkedProjectId = milestone.linkedProjectId,
            linkedPlanId = milestone.linkedPlanId,
            sourceDreamId = milestone.sourceDreamId,
            createdAt = if (milestone.id == 0L) now else milestone.createdAt,
            updatedAt = now
        )
        return if (milestone.id == 0L) {
            lifeRoadmapDao.insertMilestone(entity)
        } else {
            lifeRoadmapDao.updateMilestone(entity)
            milestone.id
        }
    }

    suspend fun deleteLifeMilestone(id: Long) {
        lifeRoadmapDao.deleteMilestoneById(id)
    }

    suspend fun saveLifeDream(dream: LifeDream): Long {
        val cleanTitle = dream.title.trim()
        require(cleanTitle.isNotEmpty()) { "Dream title cannot be blank" }
        val effectiveProfileId = if (dream.profileId > 0) dream.profileId else getActiveProfileId()
        val now = System.currentTimeMillis()
        val normalizedDate = dream.targetDateIso?.trim()?.ifBlank { null }
        val entity = LifeDreamEntity(
            id = dream.id,
            profileId = effectiveProfileId,
            title = cleanTitle,
            description = dream.description.trim(),
            category = dream.category.trim().ifBlank { "Personal" },
            desiredHorizon = dream.desiredHorizon.name,
            targetDateIso = normalizedDate,
            notes = dream.notes.trim(),
            inspiration = dream.inspiration.trim(),
            convertedMilestoneId = dream.convertedMilestoneId,
            convertedPlanId = dream.convertedPlanId,
            createdAt = if (dream.id == 0L) now else dream.createdAt,
            updatedAt = now
        )
        return if (dream.id == 0L) {
            lifeRoadmapDao.insertDream(entity)
        } else {
            lifeRoadmapDao.updateDream(entity)
            dream.id
        }
    }

    suspend fun deleteLifeDream(id: Long) {
        lifeRoadmapDao.deleteDreamById(id)
    }

    /**
     * Explicitly converts a Dream into an actionable Life Milestone without auto-generating tasks
     * or duplicating an existing converted milestone link.
     */
    suspend fun convertDreamToMilestone(
        dreamId: Long,
        targetDateIso: String? = null,
        linkedProjectId: Long? = null,
        linkedPlanId: Long? = null
    ): Long? {
        return database.withTransaction {
            val dream = lifeRoadmapDao.getDreamById(dreamId) ?: return@withTransaction null
            val existingMilestoneId = dream.convertedMilestoneId
            if (existingMilestoneId != null && lifeRoadmapDao.getMilestoneById(existingMilestoneId) != null) {
                return@withTransaction existingMilestoneId
            }
            val now = System.currentTimeMillis()
            val combinedNotes = buildString {
                if (dream.notes.isNotBlank()) append(dream.notes.trim())
                if (dream.inspiration.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append("Inspiration: ${dream.inspiration.trim()}")
                }
            }
            val milestoneId = lifeRoadmapDao.insertMilestone(
                LifeMilestoneEntity(
                    profileId = dream.profileId,
                    title = dream.title,
                    description = dream.description,
                    category = dream.category,
                    targetDateIso = targetDateIso?.trim()?.ifBlank { null } ?: dream.targetDateIso,
                    timeHorizon = dream.desiredHorizon,
                    status = LifeMilestoneStatus.PLANNED.name,
                    progressPercent = 0,
                    notes = combinedNotes,
                    linkedProjectId = linkedProjectId,
                    linkedPlanId = linkedPlanId,
                    sourceDreamId = dream.id,
                    createdAt = now,
                    updatedAt = now
                )
            )
            lifeRoadmapDao.updateDream(dream.copy(convertedMilestoneId = milestoneId, updatedAt = now))
            milestoneId
        }
    }

    /**
     * Explicitly converts a Dream into a Planning Horizon record without auto-generating tasks
     * or duplicating an existing converted plan link.
     */
    suspend fun convertDreamToPlan(
        dreamId: Long,
        level: PlanLevel,
        targetDateIso: String? = null
    ): Long? {
        return database.withTransaction {
            val dream = lifeRoadmapDao.getDreamById(dreamId) ?: return@withTransaction null
            val existingPlanId = dream.convertedPlanId
            if (existingPlanId != null && planDao.getPlanById(existingPlanId) != null) {
                return@withTransaction existingPlanId
            }
            val now = System.currentTimeMillis()
            val today = DateUtils.todayString()
            val resolvedTargetDate = targetDateIso?.trim()?.ifBlank { null }
                ?: dream.targetDateIso
                ?: when (level) {
                    PlanLevel.DAILY -> today
                    PlanLevel.WEEKLY -> DateUtils.addDays(today, 7)
                    PlanLevel.MONTHLY -> DateUtils.addMonths(today, 1)
                    PlanLevel.QUARTERLY -> DateUtils.addDays(today, 90)
                    PlanLevel.YEARLY -> DateUtils.addYears(today, 1)
                }
            val description = buildString {
                if (dream.description.isNotBlank()) append(dream.description.trim())
                if (dream.inspiration.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append("Inspiration: ${dream.inspiration.trim()}")
                }
            }
            val planId = planDao.insertPlan(
                PlanEntity(
                    profileId = dream.profileId,
                    title = dream.title,
                    description = description,
                    level = level.name,
                    startDateIso = today,
                    targetDateIso = resolvedTargetDate,
                    status = PlanStatus.ACTIVE.name,
                    createdAt = now,
                    updatedAt = now
                )
            )
            lifeRoadmapDao.updateDream(dream.copy(convertedPlanId = planId, updatedAt = now))
            planId
        }
    }

    private fun LifeMilestoneEntity.toDomainModel() = LifeMilestone(
        id = id,
        profileId = profileId,
        title = title,
        description = description,
        category = category,
        targetDateIso = targetDateIso,
        timeHorizon = RoadmapTimeHorizon.fromString(timeHorizon),
        status = LifeMilestoneStatus.fromString(status),
        progressPercent = progressPercent.coerceIn(0, 100),
        notes = notes,
        linkedProjectId = linkedProjectId,
        linkedPlanId = linkedPlanId,
        sourceDreamId = sourceDreamId,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun LifeDreamEntity.toDomainModel() = LifeDream(
        id = id,
        profileId = profileId,
        title = title,
        description = description,
        category = category,
        desiredHorizon = RoadmapTimeHorizon.fromString(desiredHorizon),
        targetDateIso = targetDateIso,
        notes = notes,
        inspiration = inspiration,
        convertedMilestoneId = convertedMilestoneId,
        convertedPlanId = convertedPlanId,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    // --- SCHEDULED PRODUCTIVITY REPORTS (Issue 18, Profile-Scoped) ---
    @OptIn(ExperimentalCoroutinesApi::class)
    val reportScheduleConfigsFlow: Flow<List<ReportScheduleConfig>> = activeProfileIdFlow.flatMapLatest { profileId ->
        scheduledReportDao.getConfigsForProfileFlow(profileId).map { rows ->
            mergeConfigsWithDefaults(profileId, rows)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val generatedReportsFlow: Flow<List<GeneratedProductivityReport>> = activeProfileIdFlow.flatMapLatest { profileId ->
        scheduledReportDao.getReportsForProfileFlow(profileId).map { rows ->
            rows.map { it.toDomainModel() }
        }
    }

    suspend fun getReportConfigsForProfileList(profileId: Long): List<ReportScheduleConfig> {
        return mergeConfigsWithDefaults(profileId, scheduledReportDao.getConfigsForProfileList(profileId))
    }

    suspend fun getAllEnabledReportConfigs(): List<ReportScheduleConfig> {
        return scheduledReportDao.getAllEnabledConfigsList().map { it.toDomainModel() }
    }

    suspend fun getReportConfigForProfileAndFrequency(
        profileId: Long,
        frequency: ReportFrequency
    ): ReportScheduleConfig {
        val row = scheduledReportDao.getConfigForProfileAndFrequency(profileId, frequency.name)
        return row?.toDomainModel()
            ?: ReportScheduleConfig.defaultsForProfile(profileId).first { it.frequency == frequency }
    }

    suspend fun saveReportConfig(config: ReportScheduleConfig): Long {
        val now = System.currentTimeMillis()
        val normalizedTime = ProfileSurveyEntity.normalizeSleepTime(config.deliveryTime)
            ?: ReportFrequency.defaultDeliveryTime(config.frequency)
        val clampedRetention = config.retentionDays?.coerceIn(1, 3650)
        val entity = ScheduledReportConfigEntity(
            id = config.id,
            profileId = config.profileId,
            frequency = config.frequency.name,
            isEnabled = config.isEnabled,
            deliveryTime = normalizedTime,
            weeklyDayOfWeek = config.weeklyDayOfWeek.coerceIn(1, 7),
            monthlyDayOfMonth = config.monthlyDayOfMonth.coerceIn(1, 31),
            quarterStartMonth = config.quarterStartMonth.coerceIn(1, 12),
            yearStartMonth = config.yearStartMonth.coerceIn(1, 12),
            retentionDays = clampedRetention,
            lastGeneratedPeriodKey = config.lastGeneratedPeriodKey,
            lastNotifiedPeriodKey = config.lastNotifiedPeriodKey,
            updatedAt = now
        )
        return scheduledReportDao.upsertConfig(entity)
    }

    suspend fun getGeneratedReportsForProfileList(profileId: Long): List<GeneratedProductivityReport> {
        return scheduledReportDao.getReportsForProfileList(profileId).map { it.toDomainModel() }
    }

    suspend fun markReportAsRead(reportId: Long) {
        scheduledReportDao.markReportAsRead(reportId)
    }

    suspend fun deleteGeneratedReport(reportId: Long, profileId: Long): Boolean {
        return scheduledReportDao.deleteReportForProfile(reportId, profileId) > 0
    }

    suspend fun cleanupExpiredReports(
        profileId: Long,
        nowMs: Long = System.currentTimeMillis(),
        excludeReportId: Long? = null
    ): Int {
        return scheduledReportDao.deleteExpiredReportsForProfile(profileId, nowMs, excludeReportId)
    }

    data class ReportGenerationOutcome(
        val report: GeneratedProductivityReport,
        val wasNewlyGenerated: Boolean,
        val shouldNotify: Boolean
    )

    /**
     * Generates a report for [profileId] and [frequency] strictly from persisted records.
     * Prevents duplicates via `(profileId, frequency, periodKey)` uniqueness and respects retention
     * cleanup without ever deleting source tasks, habits, projects, plans, or milestones.
     */
    suspend fun generateAndPersistReport(
        profileId: Long,
        frequency: ReportFrequency,
        anchorDate: java.time.LocalDate = java.time.LocalDate.now(),
        nowMs: Long = System.currentTimeMillis(),
        zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault(),
        completedPeriodOnly: Boolean = false,
        forceRefresh: Boolean = false,
        activeViewingReportId: Long? = null
    ): ReportGenerationOutcome {
        val config = getReportConfigForProfileAndFrequency(profileId, frequency)
        val todayIso = anchorDate.toString()

        val tasks = taskRepository.getTaskItemsWithRemindersForProfile(profileId)
        val habits = habitDao.getHabitsForProfileList(profileId).map { it.toDomainModel(todayIso) }
        val projects = projectDao.getAllProjectsForProfileFlow(profileId).first().map { it.toDomainModel() }
        val plans = planDao.getPlansForProfileList(profileId).map { entity ->
            val milestones = planDao.getMilestonesForPlanList(entity.id).map { m ->
                PlanMilestone(m.id, m.planId, m.title, m.isCompleted, m.orderIndex)
            }
            val linkedTaskIds = planDao.getTaskIdsForPlan(entity.id)
            entity.toDomainModel(milestones, linkedTaskIds)
        }
        val lifeMilestones = getLifeMilestonesForProfileList(profileId)
        val waterLogs = waterLogDao.getWaterLogsForProfileList(profileId)
            .associate { it.dateIso to (it.amountMl to it.goalMl) }
        val survey = profileSurveyDao.getSurveyForProfile(profileId)
        val defaultWaterGoal = survey?.dailyWaterGoalMl
            ?: if (profileId == ProfileEntity.DEFAULT_PERSONAL_PROFILE_ID) preferences.waterGoalMl.first() else 2000

        val computed = ProductivityReportEngine.generateReport(
            config = config,
            anchorDate = anchorDate,
            tasks = tasks,
            habits = habits,
            projects = projects,
            plans = plans,
            lifeMilestones = lifeMilestones,
            waterLogsByDate = waterLogs,
            defaultWaterGoalMl = defaultWaterGoal,
            generatedAtMs = nowMs,
            zoneId = zoneId,
            completedPeriodOnly = completedPeriodOnly
        )

        return database.withTransaction {
            val existing = scheduledReportDao.getReportByPeriod(profileId, frequency.name, computed.periodKey)
            if (existing != null && !forceRefresh) {
                val alreadyNotified = config.lastNotifiedPeriodKey == computed.periodKey
                scheduledReportDao.deleteExpiredReportsForProfile(
                    profileId = profileId,
                    nowMs = nowMs,
                    excludeReportId = activeViewingReportId ?: existing.id
                )
                return@withTransaction ReportGenerationOutcome(
                    report = existing.toDomainModel(),
                    wasNewlyGenerated = false,
                    shouldNotify = config.isEnabled && !alreadyNotified
                )
            }

            val entity = computed.toEntity(id = existing?.id ?: 0L, isRead = existing?.isRead ?: false)
            val savedId = if (existing != null) {
                scheduledReportDao.updateReport(entity)
                existing.id
            } else {
                val insertedId = scheduledReportDao.insertReportIfAbsent(entity)
                if (insertedId > 0L) insertedId
                else scheduledReportDao.getReportByPeriod(profileId, frequency.name, computed.periodKey)?.id ?: 0L
            }

            scheduledReportDao.upsertConfig(
                ScheduledReportConfigEntity(
                    id = config.id,
                    profileId = profileId,
                    frequency = frequency.name,
                    isEnabled = config.isEnabled,
                    deliveryTime = config.deliveryTime,
                    weeklyDayOfWeek = config.weeklyDayOfWeek,
                    monthlyDayOfMonth = config.monthlyDayOfMonth,
                    quarterStartMonth = config.quarterStartMonth,
                    yearStartMonth = config.yearStartMonth,
                    retentionDays = config.retentionDays,
                    lastGeneratedPeriodKey = computed.periodKey,
                    lastNotifiedPeriodKey = config.lastNotifiedPeriodKey,
                    updatedAt = nowMs
                )
            )

            // Safe expiry cleanup never deletes the newly persisted report or currently viewed report
            scheduledReportDao.deleteExpiredReportsForProfile(
                profileId = profileId,
                nowMs = nowMs,
                excludeReportId = activeViewingReportId ?: savedId
            )

            val savedReport = scheduledReportDao.getReportById(savedId)?.toDomainModel()
                ?: computed.copy(id = savedId)
            val alreadyNotified = config.lastNotifiedPeriodKey == computed.periodKey
            ReportGenerationOutcome(
                report = savedReport,
                wasNewlyGenerated = existing == null,
                shouldNotify = config.isEnabled && !alreadyNotified
            )
        }
    }

    suspend fun markReportPeriodNotified(profileId: Long, frequency: ReportFrequency, periodKey: String) {
        val current = getReportConfigForProfileAndFrequency(profileId, frequency)
        scheduledReportDao.upsertConfig(
            ScheduledReportConfigEntity(
                id = current.id,
                profileId = profileId,
                frequency = frequency.name,
                isEnabled = current.isEnabled,
                deliveryTime = current.deliveryTime,
                weeklyDayOfWeek = current.weeklyDayOfWeek,
                monthlyDayOfMonth = current.monthlyDayOfMonth,
                quarterStartMonth = current.quarterStartMonth,
                yearStartMonth = current.yearStartMonth,
                retentionDays = current.retentionDays,
                lastGeneratedPeriodKey = current.lastGeneratedPeriodKey ?: periodKey,
                lastNotifiedPeriodKey = periodKey,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private fun mergeConfigsWithDefaults(
        profileId: Long,
        persisted: List<ScheduledReportConfigEntity>
    ): List<ReportScheduleConfig> {
        val byFreq = persisted.associateBy { ReportFrequency.fromString(it.frequency) }
        return ReportFrequency.entries.map { freq ->
            byFreq[freq]?.toDomainModel()
                ?: ReportScheduleConfig.defaultsForProfile(profileId).first { it.frequency == freq }
        }
    }

    private fun ScheduledReportConfigEntity.toDomainModel() = ReportScheduleConfig(
        id = id,
        profileId = profileId,
        frequency = ReportFrequency.fromString(frequency),
        isEnabled = isEnabled,
        deliveryTime = deliveryTime,
        weeklyDayOfWeek = weeklyDayOfWeek,
        monthlyDayOfMonth = monthlyDayOfMonth,
        quarterStartMonth = quarterStartMonth,
        yearStartMonth = yearStartMonth,
        retentionDays = retentionDays,
        lastGeneratedPeriodKey = lastGeneratedPeriodKey,
        lastNotifiedPeriodKey = lastNotifiedPeriodKey,
        updatedAt = updatedAt
    )

    private fun GeneratedProductivityReportEntity.toDomainModel(): GeneratedProductivityReport {
        return ProductivityReportEngine.parseReportFromPayload(
            id = id,
            profileId = profileId,
            frequency = ReportFrequency.fromString(frequency),
            periodKey = periodKey,
            periodLabel = periodLabel,
            startDateIso = startDateIso,
            endDateIso = endDateIso,
            title = title,
            summaryText = summaryText,
            payloadJson = payloadJson,
            overallScorePercent = overallScorePercent,
            hasData = hasData,
            isRead = isRead,
            generatedAt = generatedAt,
            expiresAt = expiresAt
        )
    }

    private fun GeneratedProductivityReport.toEntity(id: Long = this.id, isRead: Boolean = this.isRead) =
        GeneratedProductivityReportEntity(
            id = id,
            profileId = profileId,
            frequency = frequency.name,
            periodKey = periodKey,
            periodLabel = periodLabel,
            startDateIso = startDateIso,
            endDateIso = endDateIso,
            title = title,
            summaryText = summaryText,
            payloadJson = ProductivityReportEngine.serializePayloadJson(this),
            overallScorePercent = overallScorePercent,
            hasData = hasData,
            isRead = isRead,
            generatedAt = generatedAt,
            expiresAt = expiresAt
        )

    // --- GAMIFICATION REPOSITORY (Profile-Scoped) ---
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val gamificationProfileFlow: Flow<GamificationProfile> = activeProfileIdFlow.flatMapLatest { profileId ->
        gamificationDao.getProfileFlow(profileId).map { entity ->
            if (entity != null) {
                GamificationProfile(
                    currentXp = entity.currentXp,
                    currentCoins = entity.currentCoins,
                    currentLevel = entity.currentLevel,
                    hunterRank = HunterRank.fromString(entity.hunterRank)
                )
            } else {
                GamificationProfile()
            }
        }
    }

    val allAchievementsFlow: Flow<List<AchievementItem>> = gamificationDao.getAllAchievements().map { list ->
        list.map { it.toDomainModel() }
    }

    val activeRewardsFlow: Flow<List<RewardItem>> = gamificationDao.getActiveRewards().map { list ->
        list.map { it.toDomainModel() }
    }

    suspend fun seedDefaultGamification() {
        val profileId = getActiveProfileId()
        val prof = gamificationDao.getProfile(profileId)
        if (prof == null) {
            gamificationDao.insertOrUpdateProfile(
                GamificationProfileEntity(
                    id = profileId,
                    currentXp = 0L,
                    currentCoins = 0,
                    currentLevel = 1,
                    hunterRank = "E"
                )
            )
        }
        val achievements = DefaultAchievements.list.map {
            AchievementEntity(
                code = it.code,
                title = it.title,
                description = it.description,
                tier = it.tier,
                xpReward = it.xpReward,
                coinsReward = it.coinsReward
            )
        }
        gamificationDao.insertAchievements(achievements)

        val existingRewards = gamificationDao.getActiveRewards().first()
        if (existingRewards.isEmpty()) {
            DefaultRewards.list.forEach { r ->
                gamificationDao.insertReward(
                    RewardItemEntity(
                        title = r.title,
                        description = r.description,
                        coinCost = r.coinCost,
                        iconEmoji = r.iconEmoji
                    )
                )
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val habitStreaksFlow: Flow<StreakResult> = activeProfileIdFlow.flatMapLatest { profileId ->
        habitDao.getHabitsForProfile(profileId).map { habits ->
            val allDates = habits.flatMap { JsonMappers.parseStringList(it.completedDatesJson) }.toSet()
            GamificationEngine.calculateStreaks(allDates, DateUtils.todayString())
        }
    }

    val taskStreaksFlow: Flow<StreakResult> get() = taskRepository.taskStreaksFlow

    suspend fun awardXpAndCoins(
        eventKey: String,
        xp: Int,
        coins: Int,
        description: String,
        targetProfileId: Long? = null
    ): Boolean {
        val existing = gamificationDao.getXpEvent(eventKey)
        if (existing != null) return false

        gamificationDao.insertXpEvent(
            XpEventEntity(
                eventKey = eventKey,
                xpAwarded = xp,
                coinsAwarded = coins,
                description = description
            )
        )

        val profileId = targetProfileId ?: getActiveProfileId()
        val profile = gamificationDao.getProfile(profileId) ?: GamificationProfileEntity(profileId, 0, 0, 1, "E")
        val newXp = profile.currentXp + xp
        val newCoins = profile.currentCoins + coins
        val level = GamificationEngine.calculateLevelFromXp(newXp)
        val rank = GamificationEngine.calculateHunterRank(level).rankCode

        gamificationDao.insertOrUpdateProfile(
            profile.copy(
                currentXp = newXp,
                currentCoins = newCoins,
                currentLevel = level,
                hunterRank = rank,
                updatedAt = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun revokeXpAndCoins(eventKey: String, targetProfileId: Long? = null): Boolean {
        val existing = gamificationDao.getXpEvent(eventKey) ?: return false
        gamificationDao.deleteXpEvent(eventKey)
        val profileId = targetProfileId ?: getActiveProfileId()
        val profile = gamificationDao.getProfile(profileId) ?: return false
        val newXp = (profile.currentXp - existing.xpAwarded).coerceAtLeast(0L)
        val newCoins = (profile.currentCoins - existing.coinsAwarded).coerceAtLeast(0)
        val level = GamificationEngine.calculateLevelFromXp(newXp)
        val rank = GamificationEngine.calculateHunterRank(level).rankCode

        gamificationDao.insertOrUpdateProfile(
            profile.copy(
                currentXp = newXp,
                currentCoins = newCoins,
                currentLevel = level,
                hunterRank = rank,
                updatedAt = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun evaluateAchievements(targetProfileId: Long? = null) {
        val profileId = targetProfileId ?: getActiveProfileId()

        // 1. Task completions (scoped to active profile)
        val profileTasks = taskRepository.getTasksForProfileList(profileId)
        val totalCompletedTasks = profileTasks.count { it.isOneTimeCompleted } + profileTasks.sumOf {
            JsonMappers.parseStringList(it.completedDatesJson).size
        }
        if (totalCompletedTasks >= 1) checkAndUnlockAchievement("FIRST_TASK", profileId)
        if (totalCompletedTasks >= 10) checkAndUnlockAchievement("TASK_10", profileId)
        if (totalCompletedTasks >= 50) checkAndUnlockAchievement("TASK_50", profileId)
        if (totalCompletedTasks >= 100) checkAndUnlockAchievement("TASK_100", profileId)

        // 2. Habit streaks (scoped to active profile)
        val profileHabits = habitDao.getHabitsForProfileList(profileId)
        val allHabitDates = profileHabits.flatMap {
            JsonMappers.parseStringList(it.completedDatesJson)
        }.toSet()
        val streakInfo = GamificationEngine.calculateStreaks(allHabitDates)
        val maxStreak = maxOf(streakInfo.currentStreak, streakInfo.longestStreak)
        if (maxStreak >= 3) checkAndUnlockAchievement("STREAK_3", profileId)
        if (maxStreak >= 7) checkAndUnlockAchievement("STREAK_7", profileId)
        if (maxStreak >= 30) checkAndUnlockAchievement("STREAK_30", profileId)

        // 3. Hydration (scoped to active profile)
        val profileWaterLogs = waterLogDao.getWaterLogsForProfileList(profileId)
        val goalMetCount = profileWaterLogs.count { it.amountMl >= it.goalMl && it.goalMl > 0 }
        if (goalMetCount >= 5) checkAndUnlockAchievement("HYDRATION_HERO", profileId)

        // 4. Challenge
        val challenge = challengeDao.getChallengeForProfile(profileId)
        if (challenge != null) {
            val logs = JsonMappers.parseChallengeDailyLogs(challenge.dailyLogsJson)
            val rules = JsonMappers.parseChallengeRules(challenge.rulesJson)
            val ruleIds = rules.map { it.id }.toSet()
            val successfulDays = logs.values.count { log ->
                ruleIds.isNotEmpty() && log.completedRuleIds.containsAll(ruleIds)
            }
            if (successfulDays >= 7) checkAndUnlockAchievement("CHALLENGE_DAY_7", profileId)
            if (successfulDays >= 30) checkAndUnlockAchievement("CHALLENGE_DAY_30", profileId)
            if (successfulDays >= 75) checkAndUnlockAchievement("CHALLENGE_COMPLETE", profileId)
        }

        // 5. Plans (scoped to active profile)
        val planCount = planDao.getPlansForProfileList(profileId).size
        if (planCount >= 1) checkAndUnlockAchievement("PLANNER_INITIATE", profileId)

        // 6. Templates
        val installedTemplates = preferences.installedTemplateIds.first()
        if (installedTemplates.isNotEmpty()) checkAndUnlockAchievement("TEMPLATE_MASTER", profileId)

        // 7. Level 10
        val profile = gamificationDao.getProfile(profileId)
        if (profile != null && profile.currentLevel >= 10) checkAndUnlockAchievement("LEVEL_10", profileId)
    }

    suspend fun resetGamificationProgress(profileId: Long? = null) {
        val targetProfileId = profileId ?: getActiveProfileId()
        gamificationDao.insertOrUpdateProfile(
            GamificationProfileEntity(
                id = targetProfileId,
                currentXp = 0L,
                currentCoins = 0,
                currentLevel = 1,
                hunterRank = "E",
                updatedAt = System.currentTimeMillis()
            )
        )
        // AchievementEntity is a global table; only reset achievements when a single profile exists
        // so resetting one profile never relocks achievements earned by another profile.
        if (profileDao.getProfileCount() <= 1) {
            val defaultAchievements = DefaultAchievements.list.map {
                AchievementEntity(
                    code = it.code,
                    title = it.title,
                    description = it.description,
                    tier = it.tier,
                    xpReward = it.xpReward,
                    coinsReward = it.coinsReward,
                    isUnlocked = false,
                    unlockedAt = null
                )
            }
            gamificationDao.insertAchievements(defaultAchievements)
        }
    }

    suspend fun getTaskItemsWithRemindersForProfile(profileId: Long): List<TaskItem> {
        return taskRepository.getTaskItemsWithRemindersForProfile(profileId)
    }

    suspend fun getMedicationDosesForProfile(profileId: Long): List<MedicationDoseEntity> {
        return medicationDao.getAllDosesForProfile(profileId)
    }

    suspend fun installTemplate(
        template: LifeTemplate,
        selectedTaskIndices: Set<Int> = template.tasks.indices.toSet(),
        selectedHabitIndices: Set<Int> = template.habits.indices.toSet()
    ): TemplateImportSummary {
        val todayIso = DateUtils.todayString()
        val activeProfileId = getActiveProfileId()
        var tasksAdded = 0
        var habitsAdded = 0
        var projectsAdded = 0
        var shortcutsAdded = 0
        var trackersAdded = 0
        var subscriptionsAdded = 0
        var challengeConfigured = false

        database.withTransaction {
            // 1. Projects
            val existingProjects = projectDao.getAllProjectsForProfileList(activeProfileId)
            val projectNameToId = mutableMapOf<String, Long>()
            existingProjects.forEach { p ->
                projectNameToId[p.name.trim().lowercase()] = p.id
            }

            // Ensure all projects declared in template.projects exist
            template.projects.forEach { projDef ->
                val resolvedProj = TemplateProjectStyleResolver.resolveProjectDef(projDef.name, template.projects)
                val key = resolvedProj.name.trim().lowercase()
                if (!projectNameToId.containsKey(key)) {
                    val newId = projectDao.insertProject(
                        ProjectEntity(
                            profileId = activeProfileId,
                            name = resolvedProj.name,
                            description = resolvedProj.description,
                            colorId = resolvedProj.colorId,
                            emoji = resolvedProj.emoji,
                            soundEffect = resolvedProj.soundEffect
                        )
                    )
                    projectNameToId[key] = newId
                    projectsAdded++
                }
            }

            // Ensure any project referenced by tasks also exists
            template.tasks.forEach { taskDef ->
                taskDef.projectName?.let { pName ->
                    val key = pName.trim().lowercase()
                    if (key.isNotBlank() && !projectNameToId.containsKey(key)) {
                        val resolvedProj = TemplateProjectStyleResolver.resolveProjectDef(pName, template.projects)
                        val newId = projectDao.insertProject(
                            ProjectEntity(
                                profileId = activeProfileId,
                                name = resolvedProj.name,
                                description = resolvedProj.description,
                                colorId = resolvedProj.colorId,
                                emoji = resolvedProj.emoji,
                                soundEffect = resolvedProj.soundEffect
                            )
                        )
                        projectNameToId[key] = newId
                        projectsAdded++
                    }
                }
            }

            // 2. Labels
            val existingLabels = labelDao.getAllLabelsForProfileList(activeProfileId)
            val labelNameToId = mutableMapOf<String, Long>()
            existingLabels.forEach { l ->
                labelNameToId[l.name.trim().lowercase()] = l.id
            }

            // Ensure all labels referenced in template tasks exist
            template.tasks.forEach { taskDef ->
                taskDef.labels.forEach { labelName ->
                    val key = labelName.trim().lowercase()
                    if (key.isNotBlank() && !labelNameToId.containsKey(key)) {
                        val resolvedColorId = SemanticLabelColorEngine.resolveColorId(labelName)
                        val newLabelId = labelDao.insertLabel(
                            LabelEntity(
                                profileId = activeProfileId,
                                name = labelName.trim(),
                                colorId = resolvedColorId,
                                isFavorite = false,
                                isArchived = false,
                                orderIndex = existingLabels.size + labelNameToId.size,
                                createdAt = System.currentTimeMillis(),
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        labelNameToId[key] = newLabelId
                    }
                }
            }

            // 3. Tasks
            val existingTasks = taskRepository.getTasksForProfileList(activeProfileId)
            template.tasks.forEachIndexed { index, taskDef ->
                if (index in selectedTaskIndices) {
                    val isDuplicate = existingTasks.any { it.title.equals(taskDef.title, ignoreCase = true) }
                    if (!isDuplicate) {
                        val targetProjectName = taskDef.projectName?.trim()
                            ?: if (template.projects.size == 1) template.projects.first().name.trim() else null
                        val taskProjectId = targetProjectName?.let { projectNameToId[it.lowercase()] }

                        val newTaskId = taskRepository.insertTaskEntity(
                            TaskEntity(
                                profileId = activeProfileId,
                                title = taskDef.title,
                                emoji = taskDef.emoji,
                                description = taskDef.description,
                                category = taskDef.category,
                                priority = taskDef.priority.name,
                                dueDateIso = todayIso,
                                dueTime = taskDef.dueTime,
                                durationMinutes = taskDef.durationMinutes,
                                schedulingMode = taskDef.schedulingMode,
                                recurrenceType = taskDef.recurrenceType.name,
                                recurrenceDaysOfWeek = taskDef.recurrenceDaysOfWeek.joinToString(","),
                                isReminderEnabled = taskDef.isReminderEnabled,
                                projectId = taskProjectId,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        tasksAdded++

                        if (taskDef.labels.isNotEmpty()) {
                            val crossRefs = taskDef.labels.mapNotNull { labelName ->
                                val key = labelName.trim().lowercase()
                                labelNameToId[key]?.let { lId ->
                                    TaskLabelCrossRef(taskId = newTaskId, labelId = lId)
                                }
                            }
                            if (crossRefs.isNotEmpty()) {
                                labelDao.insertTaskLabelCrossRefs(crossRefs)
                            }
                        }

                        if (taskProjectId != null) {
                            val workspaceEntity = ProjectWorkspaceItemEntity(
                                profileId = activeProfileId,
                                projectId = taskProjectId,
                                title = taskDef.title,
                                status = ProjectWorkspaceItemEntity.STATUS_NOT_STARTED,
                                progress = 0,
                                category = taskDef.category.ifBlank { "Task" },
                                version = "V1",
                                dueDateIso = todayIso,
                                notes = taskDef.description,
                                priority = when (taskDef.priority) {
                                    TaskPriority.P1 -> "P1"
                                    TaskPriority.P3 -> "P3"
                                    else -> "P2"
                                },
                                customPropertiesJson = "{\"linkedTaskId\":\"$newTaskId\",\"source\":\"template\"}",
                                orderIndex = index,
                                createdAt = System.currentTimeMillis(),
                                updatedAt = System.currentTimeMillis()
                            )
                            projectWorkspaceDao.insertItem(workspaceEntity)
                        }
                    }
                }
            }

            // 4. Habits
            val existingHabits = habitDao.getHabitsForProfileList(activeProfileId)
            template.habits.forEachIndexed { index, habitDef ->
                if (index in selectedHabitIndices) {
                    val isDuplicate = existingHabits.any { it.title.equals(habitDef.title, ignoreCase = true) }
                    if (!isDuplicate) {
                        habitDao.insertHabit(
                            HabitEntity(
                                profileId = activeProfileId,
                                title = habitDef.title,
                                emoji = habitDef.emoji,
                                description = habitDef.description,
                                reminderTime = habitDef.reminderTime,
                                colorHex = habitDef.colorHex,
                                completedDatesJson = "[]",
                                orderIndex = existingHabits.size + habitsAdded,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        habitsAdded++
                    }
                }
            }

            // 4. Challenge if specified
            template.challenge?.let { chalDef ->
                val rules = chalDef.rules.map { ruleDef ->
                    ChallengeRule(id = ruleDef.id, title = ruleDef.title, emoji = ruleDef.emoji, description = ruleDef.description)
                }
                restartChallenge(todayIso, rules)
                challengeConfigured = true
            }

            // 5. Honeycomb shortcuts
            val existingShortcuts = honeycombShortcutDao.getShortcutsForProfileList(activeProfileId)
            template.shortcuts.forEach { scDef ->
                val alreadyExists = existingShortcuts.any { it.title.equals(scDef.title, ignoreCase = true) }
                if (!alreadyExists && existingShortcuts.size + shortcutsAdded < 19) {
                    val nextOrder = existingShortcuts.size + shortcutsAdded
                    var resolvedTargetId = scDef.targetId
                    var projectColorLong: Long? = null
                    var isLinkedToProject = false

                    when (scDef.type) {
                        ShortcutType.TASK -> {
                            val allT = taskRepository.getTasksForProfileList(activeProfileId)
                            val matched = allT.find { it.id.toString() == scDef.targetId }
                                ?: allT.find { it.title.equals(scDef.targetId, ignoreCase = true) }
                                ?: allT.find { it.title.equals(scDef.title, ignoreCase = true) }
                                ?: allT.find { it.title.contains(scDef.targetId, ignoreCase = true) }
                                ?: allT.find { it.title.contains(scDef.title, ignoreCase = true) }
                                ?: allT.find {
                                    val words = it.title.split(Regex("[^A-Za-z0-9]")).filter { w -> w.isNotBlank() }
                                    words.any { w -> w.equals(scDef.targetId, ignoreCase = true) || w.equals(scDef.title, ignoreCase = true) }
                                }
                            if (matched != null) {
                                resolvedTargetId = matched.id.toString()
                                if (matched.projectId != null) {
                                    val project = projectDao.getProjectById(matched.projectId)
                                    if (project != null) {
                                        projectColorLong = TodoistColorPalette.getColorLong(project.colorId)
                                        isLinkedToProject = true
                                    }
                                }
                            }
                        }
                        ShortcutType.HABIT -> {
                            val allH = habitDao.getHabitsForProfileList(activeProfileId)
                            val matched = allH.find { it.id.toString() == scDef.targetId }
                                ?: allH.find { it.title.equals(scDef.targetId, ignoreCase = true) }
                                ?: allH.find { it.title.equals(scDef.title, ignoreCase = true) }
                                ?: allH.find { it.title.contains(scDef.targetId, ignoreCase = true) }
                                ?: allH.find { it.title.contains(scDef.title, ignoreCase = true) }
                            if (matched != null) {
                                resolvedTargetId = matched.id.toString()
                            }
                        }
                        ShortcutType.CHALLENGE_RULE -> {
                            val activeChallenge = challengeDao.getChallengeForProfile(activeProfileId)
                            val rules = activeChallenge?.let { JsonMappers.parseChallengeRules(it.rulesJson) } ?: emptyList()
                            val matchedRule = rules.find {
                                it.id == scDef.targetId ||
                                it.title.equals(scDef.targetId, ignoreCase = true) ||
                                it.title.equals(scDef.title, ignoreCase = true)
                            }
                            if (matchedRule != null) {
                                resolvedTargetId = matchedRule.id
                            }
                        }
                        ShortcutType.WATER -> {
                            resolvedTargetId = "water"
                        }
                        else -> {
                            resolvedTargetId = scDef.targetId
                        }
                    }

                    val hasValidCustomColor = scDef.customColorHex != null && (scDef.customColorHex and 0xFF000000L) != 0L
                    val resolvedColorSource = when {
                        scDef.colorSource != null -> scDef.colorSource
                        hasValidCustomColor -> "CUSTOM"
                        isLinkedToProject -> "PROJECT"
                        scDef.type == ShortcutType.WATER -> "CUSTOM"
                        scDef.type == ShortcutType.CHALLENGE_RULE -> "CUSTOM"
                        else -> "PROJECT"
                    }

                    val resolvedCustomColor = when {
                        hasValidCustomColor -> scDef.customColorHex
                        scDef.type == ShortcutType.WATER -> 0xFF3B82F6L
                        scDef.type == ShortcutType.CHALLENGE_RULE -> 0xFFF59E0BL
                        isLinkedToProject -> projectColorLong
                        else -> null
                    }

                    honeycombShortcutDao.insertShortcut(
                        HoneycombShortcutEntity(
                            profileId = activeProfileId,
                            type = scDef.type.name,
                            targetId = resolvedTargetId,
                            title = scDef.title,
                            emoji = scDef.emoji,
                            customColorHex = resolvedCustomColor,
                            colorSource = resolvedColorSource,
                            shape = scDef.shape,
                            orderIndex = nextOrder,
                            coordQ = scDef.coordQ,
                            coordR = scDef.coordR
                        )
                    )
                    shortcutsAdded++
                }
            }

            // 6. Trackers
            val existingTrackers = database.trackerDao().getAllTrackersList().filter { it.profileId == activeProfileId }
            template.trackers.forEach { trackerDef ->
                val alreadyExists = existingTrackers.any { it.title.equals(trackerDef.title, ignoreCase = true) }
                if (!alreadyExists) {
                    val trackerItem = trackerDef.toTrackerItem()
                    database.trackerDao().insertTracker(
                        com.example.data.local.entities.TrackerEntity.fromDomain(trackerItem.copy(profileId = activeProfileId))
                    )
                    trackersAdded++
                }
            }

            // 7. Subscriptions
            val existingSubscriptions = database.subscriptionDao().getAllSubscriptionsList().filter { it.profileId == activeProfileId }
            template.subscriptions.forEach { subDef ->
                val alreadyExists = existingSubscriptions.any { it.title.equals(subDef.title, ignoreCase = true) }
                if (!alreadyExists) {
                    val subItem = subDef.toSubscriptionItem()
                    database.subscriptionDao().insertSubscription(
                        com.example.data.local.entities.SubscriptionEntity.fromDomain(subItem.copy(profileId = activeProfileId))
                    )
                    subscriptionsAdded++
                }
            }
        }

        // Record installed template ID
        preferences.addInstalledTemplateId(template.id)
        preferences.setHasCompletedOnboarding(true)

        // Award Template XP
        awardXpAndCoins(
            eventKey = "TEMPLATE_INSTALL:${template.id}",
            xp = GamificationEngine.XP_TEMPLATE_INSTALLED,
            coins = GamificationEngine.COINS_TEMPLATE_INSTALLED,
            description = "Installed template: ${template.title}"
        )

        evaluateAchievements()

        return TemplateImportSummary(
            templateId = template.id,
            templateTitle = template.title,
            tasksImported = tasksAdded,
            habitsImported = habitsAdded,
            shortcutsImported = shortcutsAdded,
            projectsImported = projectsAdded,
            trackersImported = trackersAdded,
            subscriptionsImported = subscriptionsAdded,
            challengeConfigured = challengeConfigured,
            xpAwarded = GamificationEngine.XP_TEMPLATE_INSTALLED
        )
    }

    suspend fun redeemReward(rewardId: Long): Boolean {
        val reward = gamificationDao.getRewardById(rewardId) ?: return false
        val profile = gamificationDao.getProfile(getActiveProfileId()) ?: return false
        if (profile.currentCoins < reward.coinCost) return false

        gamificationDao.insertOrUpdateProfile(
            profile.copy(currentCoins = profile.currentCoins - reward.coinCost)
        )
        gamificationDao.updateReward(reward.copy(redemptionCount = reward.redemptionCount + 1))
        gamificationDao.insertRedemption(
            RewardRedemptionEntity(
                rewardId = reward.id,
                rewardTitle = reward.title,
                coinsSpent = reward.coinCost
            )
        )
        return true
    }

    // Temporary Premium Pass & Lifetime Morse Code Secret
    val temporaryPremiumExpiryFlow: Flow<Long> = preferences.temporaryPremiumExpiry
    val premiumRedemptionCountFlow: Flow<Int> = preferences.premiumRedemptionCount
    val isLifetimePremiumActiveFlow: Flow<Boolean> = preferences.isLifetimePremiumActive

    suspend fun setLifetimePremium(active: Boolean) {
        preferences.setLifetimePremium(active)
    }

    suspend fun redeemTemporaryPremium(): Result<String> {
        val profile = gamificationDao.getProfile(getActiveProfileId()) ?: return Result.failure(IllegalStateException("No gamification profile"))
        val cost = com.example.domain.gamification.TemporaryPremiumTierPolicy.DEFAULT_COIN_COST
        if (profile.currentCoins < cost) {
            return Result.failure(IllegalStateException("Not enough coins! Need $cost 🪙"))
        }
        val count = preferences.premiumRedemptionCount.first()
        val durationMillis = com.example.domain.gamification.TemporaryPremiumTierPolicy.calculateDurationMillis(count)
        val durationLabel = com.example.domain.gamification.TemporaryPremiumTierPolicy.getDurationLabel(count)

        gamificationDao.insertOrUpdateProfile(
            profile.copy(currentCoins = profile.currentCoins - cost)
        )
        preferences.recordTemporaryPremiumRedemption(durationMillis)
        gamificationDao.insertRedemption(
            RewardRedemptionEntity(
                rewardId = -999L,
                rewardTitle = "Temporary Premium Pass ($durationLabel)",
                coinsSpent = cost
            )
        )
        return Result.success(durationLabel)
    }

    // Phase 5 Heatmap Date Visibility Flows
    val heatmapShowDatesAnalyticsFlow: Flow<Boolean> = preferences.heatmapShowDatesAnalytics
    val heatmapShowDatesHabitsFlow: Flow<Boolean> = preferences.heatmapShowDatesHabits
    val heatmapShowDatesChallengeFlow: Flow<Boolean> = preferences.heatmapShowDatesChallenge

    suspend fun setHeatmapShowDatesAnalytics(show: Boolean) = preferences.setHeatmapShowDatesAnalytics(show)
    suspend fun setHeatmapShowDatesHabits(show: Boolean) = preferences.setHeatmapShowDatesHabits(show)
    suspend fun setHeatmapShowDatesChallenge(show: Boolean) = preferences.setHeatmapShowDatesChallenge(show)

    suspend fun insertReward(reward: RewardItem): Long {
        return gamificationDao.insertReward(
            RewardItemEntity(
                title = reward.title,
                description = reward.description,
                coinCost = reward.coinCost,
                iconEmoji = reward.iconEmoji
            )
        )
    }

    suspend fun checkAndUnlockAchievement(code: String, targetProfileId: Long? = null): Boolean {
        val achievement = gamificationDao.getAchievement(code) ?: return false
        if (achievement.isUnlocked) return false
        gamificationDao.updateAchievement(
            achievement.copy(
                isUnlocked = true,
                unlockedAt = System.currentTimeMillis()
            )
        )
        awardXpAndCoins(
            eventKey = "ACHIEVEMENT_$code",
            xp = achievement.xpReward,
            coins = achievement.coinsReward,
            description = "Unlocked achievement: ${achievement.title}",
            targetProfileId = targetProfileId
        )
        return true
    }

    private fun TrashItemEntity.toDomainModel() = TrashItem(
        id = id,
        profileId = profileId,
        itemType = itemType,
        originalId = originalId,
        title = title,
        subtitle = subtitle,
        originalPayloadJson = originalPayloadJson,
        deletedAt = deletedAt,
        expiresAt = expiresAt
    )

    private fun PlanEntity.toDomainModel(
        milestones: List<PlanMilestone> = emptyList(),
        linkedTaskIds: List<Long> = emptyList()
    ) = PlanItem(
        id = id,
        profileId = profileId,
        title = title,
        description = description,
        level = PlanLevel.fromString(level),
        startDateIso = startDateIso,
        targetDateIso = targetDateIso,
        status = PlanStatus.fromString(status),
        manualProgress = manualProgress,
        isAutoProgress = isAutoProgress,
        parentPlanId = parentPlanId,
        projectId = projectId,
        priority = priority,
        milestones = milestones,
        linkedTaskIds = linkedTaskIds,
        createdAt = createdAt
    )

    private fun PlanItem.toEntity() = PlanEntity(
        id = id,
        profileId = profileId,
        title = title,
        description = description,
        level = level.name,
        startDateIso = startDateIso,
        targetDateIso = targetDateIso,
        status = status.name,
        manualProgress = manualProgress,
        isAutoProgress = isAutoProgress,
        parentPlanId = parentPlanId,
        projectId = projectId,
        priority = priority,
        createdAt = createdAt,
        updatedAt = System.currentTimeMillis()
    )

    private fun AchievementEntity.toDomainModel() = AchievementItem(
        code = code,
        title = title,
        description = description,
        tier = tier,
        xpReward = xpReward,
        coinsReward = coinsReward,
        isUnlocked = isUnlocked,
        unlockedAt = unlockedAt
    )

    private fun RewardItemEntity.toDomainModel() = RewardItem(
        id = id,
        title = title,
        description = description,
        coinCost = coinCost,
        iconEmoji = iconEmoji,
        isArchived = isArchived,
        redemptionCount = redemptionCount,
        createdAt = createdAt
    )

    suspend fun updateShortcutCustomTileName(id: Long, customTileName: String?) {
        honeycombShortcutDao.updateCustomTileName(id, customTileName?.trim()?.ifBlank { null })
    }

    suspend fun updateShortcutShape(id: Long, shape: String) {
        honeycombShortcutDao.updateShape(id, shape)
    }

    suspend fun updateAllShortcutShapes(shape: String) {
        honeycombShortcutDao.updateAllShapes(shape)
    }

    suspend fun updateShortcutColorSource(id: Long, colorSource: String, customColorHex: Long?) {
        honeycombShortcutDao.updateColorSource(id, customColorHex, colorSource)
    }

    suspend fun ensureTaskQuickReminderShortcut(task: TaskItem): Boolean {
        val existing = honeycombShortcutDao.getAllShortcutsList()
        val match = existing.firstOrNull { it.type == "TASK" && it.targetId == task.id.toString() }
        val projectColor = task.projectId?.let { projectDao.getProjectById(it) }?.let { TodoistColorPalette.getColorLong(it.colorId) }

        if (task.isQuickReminder) {
            if (match != null) {
                val newColor = if (match.colorSource == "PROJECT") projectColor else match.customColorHex
                honeycombShortcutDao.updateShortcut(
                    match.copy(
                        title = task.title,
                        emoji = if (task.emoji.isNotBlank()) task.emoji else match.emoji,
                        customColorHex = newColor
                    )
                )
                return true
            }
            if (existing.size >= 19) {
                return false
            }
            val occupied = existing.map { Pair(it.coordQ, it.coordR) }.toSet()
            var targetQ = 0
            var targetR = 0
            var found = false
            for (r in 0 until 50) {
                val rowLen = if (r % 2 == 0) 3 else 2
                for (q in 0 until rowLen) {
                    if (!occupied.contains(Pair(q, r))) {
                        targetQ = q
                        targetR = r
                        found = true
                        break
                    }
                }
                if (found) break
            }
            honeycombShortcutDao.insertShortcut(
                HoneycombShortcutEntity(
                    type = "TASK",
                    targetId = task.id.toString(),
                    title = task.title,
                    emoji = if (task.emoji.isNotBlank()) task.emoji else "⚡",
                    customColorHex = projectColor,
                    colorSource = if (projectColor != null) "PROJECT" else "THEME_DEFAULT",
                    shape = "HEXAGON",
                    orderIndex = existing.size,
                    coordQ = targetQ,
                    coordR = targetR,
                    profileId = task.profileId
                )
            )
            return true
        } else {
            if (match != null) {
                honeycombShortcutDao.deleteShortcutById(match.id)
            }
            return true
        }
    }

    private fun HoneycombShortcutEntity.toDomainModel(): HoneycombShortcut {
        return HoneycombShortcut(
            id = id,
            profileId = profileId,
            type = ShortcutType.fromString(type),
            targetId = targetId,
            title = title,
            customTileName = customTileName,
            emoji = emoji,
            customColorHex = customColorHex,
            colorSource = colorSource,
            shape = shape,
            orderIndex = orderIndex,
            coordQ = coordQ,
            coordR = coordR,
            isPinned = isPinned
        )
    }

    private fun HoneycombShortcut.toEntity(): HoneycombShortcutEntity {
        return HoneycombShortcutEntity(
            id = id,
            profileId = profileId,
            type = type.name,
            targetId = targetId,
            title = title,
            customTileName = customTileName,
            emoji = emoji,
            customColorHex = customColorHex,
            colorSource = colorSource,
            shape = shape,
            orderIndex = orderIndex,
            coordQ = coordQ,
            coordR = coordR,
            isPinned = isPinned
        )
    }

    // ==========================================
    // MEDICATION OPERATIONS
    // ==========================================

    fun getAllMedicationsFlow(): Flow<List<MedicationItem>> {
        return activeProfileIdFlow.flatMapLatest { profileId ->
            database.medicationDao().getAllMedicationsForProfileFlow(profileId).map { list ->
                list.map { it.toDomain() }
            }
        }
    }

    fun getMedicationForTaskFlow(taskId: Long): Flow<MedicationItem?> {
        return database.medicationDao().getMedicationByTaskIdFlow(taskId).map { it?.toDomain() }
    }

    suspend fun getMedicationForTask(taskId: Long): MedicationItem? {
        return database.medicationDao().getMedicationByTaskId(taskId)?.toDomain()
    }

    fun getMedicationDosesForDateFlow(dateIso: String): Flow<List<MedicationDoseItem>> {
        return database.medicationDao().getDosesForDateFlow(dateIso).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun saveMedicationForTask(taskId: Long, medication: MedicationItem): Long {
        val effectiveProfileId = if (medication.profileId > 0) medication.profileId else getActiveProfileId()
        val entity = medication.copy(profileId = effectiveProfileId).toEntity(taskId)
        val medId = database.medicationDao().insertMedication(entity)
        val savedMed = entity.copy(id = medId).toDomain()

        // Generate doses for next 14 days or course length
        generateAndInsertDoses(savedMed)
        return medId
    }

    suspend fun generateAndInsertDoses(medication: MedicationItem, daysAhead: Int = 14) {
        if (medication.scheduleConfig.isAsNeeded || medication.isPaused) return

        val startDate = if (medication.scheduleConfig.startDateIso.isNotBlank()) {
            medication.scheduleConfig.startDateIso
        } else {
            DateUtils.todayString()
        }

        val limitDays = medication.scheduleConfig.courseDurationDays?.coerceAtMost(daysAhead) ?: daysAhead
        val doseEntities = mutableListOf<MedicationDoseEntity>()

        for (offset in 0 until limitDays) {
            val date = DateUtils.addDays(startDate, offset)
            val times = MedicationScheduleEngine.calculateDailyDoseTimes(medication.scheduleConfig, date)
            for (time in times) {
                doseEntities.add(
                    MedicationDoseEntity(
                        medicationId = medication.id,
                        taskId = medication.taskId,
                        medicationName = medication.name,
                        medicationForm = medication.form.name,
                        dosage = "${medication.dosageAmount} ${medication.dosageUnit}".trim(),
                        instructions = medication.instructions,
                        scheduledDateIso = date,
                        scheduledTime = time,
                        status = "SCHEDULED"
                    )
                )
            }
        }

        if (doseEntities.isNotEmpty()) {
            database.medicationDao().insertDoses(doseEntities)
        }
    }

    suspend fun recordDoseStatus(doseId: Long, status: DoseStatus, notes: String = "") {
        database.medicationDao().updateDoseStatus(
            id = doseId,
            status = status.name,
            timestamp = System.currentTimeMillis(),
            notes = notes
        )
        val dose = database.medicationDao().getDoseById(doseId) ?: return

        // If TAKEN and schedule is AFTER_CONFIRMED_DOSE, schedule next occurrence
        if (status == DoseStatus.TAKEN) {
            val med = database.medicationDao().getMedicationById(dose.medicationId)?.toDomain()
            if (med != null && med.scheduleConfig.scheduleType == MedicineScheduleType.INTERVAL &&
                med.scheduleConfig.intervalModel == IntervalModel.AFTER_CONFIRMED_DOSE) {
                val nextMins = DateUtils.timeToMinutes(DateUtils.currentTimeString()) + (med.scheduleConfig.intervalHours * 60)
                val nextDate = if (nextMins >= 24 * 60) DateUtils.addDays(dose.scheduledDateIso, 1) else dose.scheduledDateIso
                val nextTime = DateUtils.minutesToTime(nextMins % (24 * 60))

                database.medicationDao().insertDose(
                    MedicationDoseEntity(
                        medicationId = med.id,
                        taskId = med.taskId,
                        medicationName = med.name,
                        medicationForm = med.form.name,
                        dosage = "${med.dosageAmount} ${med.dosageUnit}".trim(),
                        instructions = med.instructions,
                        scheduledDateIso = nextDate,
                        scheduledTime = nextTime,
                        status = "SCHEDULED"
                    )
                )
            }
        }
    }

    suspend fun pauseMedication(medicationId: Long) {
        val med = database.medicationDao().getMedicationById(medicationId) ?: return
        database.medicationDao().updateMedication(med.copy(isPaused = true))
        database.medicationDao().deleteFutureScheduledDoses(medicationId, DateUtils.todayString())
    }

    suspend fun resumeMedication(medicationId: Long) {
        val med = database.medicationDao().getMedicationById(medicationId) ?: return
        val updated = med.copy(isPaused = false)
        database.medicationDao().updateMedication(updated)
        generateAndInsertDoses(updated.toDomain())
    }

    suspend fun logAsNeededDose(medicationId: Long, notes: String = "") {
        val med = database.medicationDao().getMedicationById(medicationId)?.toDomain() ?: return
        val today = DateUtils.todayString()
        val now = DateUtils.currentTimeString()
        val doseEntity = MedicationDoseEntity(
            medicationId = med.id,
            taskId = med.taskId,
            medicationName = med.name,
            medicationForm = med.form.name,
            dosage = "${med.dosageAmount} ${med.dosageUnit}".trim(),
            instructions = med.instructions,
            scheduledDateIso = today,
            scheduledTime = now,
            status = DoseStatus.TAKEN.name,
            actionTimestamp = System.currentTimeMillis(),
            notes = if (notes.isNotBlank()) notes else "As-needed (PRN) dose recorded"
        )
        database.medicationDao().insertDose(doseEntity)
    }

    suspend fun markTaskCompletedForDate(taskId: Long, dateIso: String) {
        taskRepository.markTaskCompletedForDate(taskId, dateIso)
    }

    // --- Mappers ---

    private fun MedicationEntity.toDomain(): MedicationItem {
        return MedicationItem(
            id = id,
            profileId = profileId,
            taskId = taskId,
            name = name,
            form = MedicationForm.fromString(form),
            dosageAmount = dosageAmount,
            dosageUnit = dosageUnit,
            strength = strength,
            instructions = instructions,
            scheduleConfig = MedicationScheduleConfig(
                scheduleType = try { MedicineScheduleType.valueOf(scheduleType) } catch (e: Exception) { MedicineScheduleType.FIXED_TIMES },
                mealPeriods = JsonMappers.parseMealPeriods(mealPeriodsJson),
                fixedTimes = JsonMappers.parseStringList(fixedTimesJson),
                intervalHours = intervalHours,
                intervalModel = try { IntervalModel.valueOf(intervalModel) } catch (e: Exception) { IntervalModel.FIXED_SCHEDULE },
                intervalAnchorTime = intervalAnchorTime,
                allowOvernight = allowOvernight,
                selectedDaysOfWeek = JsonMappers.parseStringList(selectedDaysOfWeek),
                startDateIso = startDateIso,
                endDateIso = endDateIso,
                courseDurationDays = courseDurationDays,
                isAsNeeded = isAsNeeded
            ),
            isPaused = isPaused,
            reminderSound = reminderSound,
            alertStyle = try { AlertStyle.valueOf(alertStyle) } catch (e: Exception) { AlertStyle.STANDARD },
            snoozeMinutes = snoozeMinutes,
            followUpEnabled = followUpEnabled,
            followUpIntervalMinutes = followUpIntervalMinutes,
            maxFollowUps = maxFollowUps,
            privacySafeNotification = privacySafeNotification,
            createdAt = createdAt
        )
    }

    private fun MedicationItem.toEntity(taskId: Long): MedicationEntity {
        return MedicationEntity(
            id = id,
            profileId = profileId,
            taskId = taskId,
            name = name,
            form = form.name,
            dosageAmount = dosageAmount,
            dosageUnit = dosageUnit,
            strength = strength,
            instructions = instructions,
            scheduleType = scheduleConfig.scheduleType.name,
            mealPeriodsJson = JsonMappers.serializeMealPeriods(scheduleConfig.mealPeriods),
            fixedTimesJson = JsonMappers.serializeStringList(scheduleConfig.fixedTimes),
            intervalHours = scheduleConfig.intervalHours,
            intervalModel = scheduleConfig.intervalModel.name,
            intervalAnchorTime = scheduleConfig.intervalAnchorTime,
            allowOvernight = scheduleConfig.allowOvernight,
            selectedDaysOfWeek = JsonMappers.serializeStringList(scheduleConfig.selectedDaysOfWeek),
            startDateIso = scheduleConfig.startDateIso,
            endDateIso = scheduleConfig.endDateIso,
            courseDurationDays = scheduleConfig.courseDurationDays,
            isAsNeeded = scheduleConfig.isAsNeeded,
            isPaused = isPaused,
            reminderSound = reminderSound,
            alertStyle = alertStyle.name,
            snoozeMinutes = snoozeMinutes,
            followUpEnabled = followUpEnabled,
            followUpIntervalMinutes = followUpIntervalMinutes,
            maxFollowUps = maxFollowUps,
            privacySafeNotification = privacySafeNotification,
            createdAt = createdAt
        )
    }

    private fun MedicationDoseEntity.toDomain(): MedicationDoseItem {
        return MedicationDoseItem(
            id = id,
            medicationId = medicationId,
            taskId = taskId,
            medicationName = medicationName,
            medicationForm = MedicationForm.fromString(medicationForm),
            dosage = dosage,
            instructions = instructions,
            scheduledDateIso = scheduledDateIso,
            scheduledTime = scheduledTime,
            status = try { DoseStatus.valueOf(status) } catch (e: Exception) { DoseStatus.SCHEDULED },
            actionTimestamp = actionTimestamp,
            snoozeCount = snoozeCount,
            followUpCount = followUpCount,
            notes = notes
        )
    }

    // ==========================================
    // --- SMART TRACKER REPOSITORY METHODS ---
    // (Delegated to dedicated TrackerRepository - P7-A3)
    // ==========================================

    val allTrackersFlow: Flow<List<TrackerItem>>
        get() = trackerRepository.allTrackersFlow

    val activeTrackersFlow: Flow<List<TrackerItem>>
        get() = trackerRepository.activeTrackersFlow

    suspend fun getTrackerById(id: Long): TrackerItem? {
        return trackerRepository.getTrackerById(id)
    }

    suspend fun insertTracker(tracker: TrackerItem): Long {
        return trackerRepository.insertTracker(tracker)
    }

    suspend fun updateTracker(tracker: TrackerItem) {
        trackerRepository.updateTracker(tracker)
    }

    suspend fun setTrackerArchived(id: Long, isArchived: Boolean) {
        trackerRepository.setTrackerArchived(id, isArchived)
    }

    suspend fun deleteTracker(id: Long) {
        trackerRepository.deleteTracker(id)
    }

    fun getCyclesForTrackerFlow(trackerId: Long): Flow<List<UsageCycleItem>> {
        return trackerRepository.getCyclesForTrackerFlow(trackerId)
    }

    suspend fun insertCycle(cycle: UsageCycleItem): Long {
        return trackerRepository.insertCycle(cycle)
    }

    suspend fun updateCycle(cycle: UsageCycleItem) {
        trackerRepository.updateCycle(cycle)
    }

    suspend fun deleteCycle(id: Long) {
        trackerRepository.deleteCycle(id)
    }

    fun getEntriesForCycleFlow(cycleId: Long): Flow<List<UsageEntryItem>> {
        return trackerRepository.getEntriesForCycleFlow(cycleId)
    }

    suspend fun insertUsageEntry(entry: UsageEntryItem): Long {
        return trackerRepository.insertUsageEntry(entry)
    }

    fun getPurchasesForTrackerFlow(trackerId: Long): Flow<List<TrackerPurchaseItem>> {
        return trackerRepository.getPurchasesForTrackerFlow(trackerId)
    }

    suspend fun insertPurchase(purchase: TrackerPurchaseItem): Long {
        return trackerRepository.insertPurchase(purchase)
    }

    fun getAdjustmentsForTrackerFlow(trackerId: Long): Flow<List<InventoryAdjustmentItem>> {
        return trackerRepository.getAdjustmentsForTrackerFlow(trackerId)
    }

    suspend fun insertAdjustment(adjustment: InventoryAdjustmentItem): Long {
        return trackerRepository.insertAdjustment(adjustment)
    }

    // ==========================================
    // --- SUBSCRIPTION REPOSITORY METHODS ---
    // (Delegated to dedicated SubscriptionRepository - P7-A1)
    // ==========================================

    val allSubscriptionsFlow: Flow<List<SubscriptionItem>>
        get() = subscriptionRepository.allSubscriptionsFlow

    val activeSubscriptionsFlow: Flow<List<SubscriptionItem>>
        get() = subscriptionRepository.activeSubscriptionsFlow

    suspend fun getSubscriptionById(id: Long): SubscriptionItem? =
        subscriptionRepository.getSubscriptionById(id)

    suspend fun insertSubscription(subscription: SubscriptionItem): Long =
        subscriptionRepository.insertSubscription(subscription)

    suspend fun updateSubscription(subscription: SubscriptionItem) =
        subscriptionRepository.updateSubscription(subscription)

    suspend fun setSubscriptionStatus(id: Long, status: SubscriptionStatus) =
        subscriptionRepository.setSubscriptionStatus(id, status)

    suspend fun deleteSubscription(id: Long) =
        subscriptionRepository.deleteSubscription(id)

    fun getBillsForSubscriptionFlow(subscriptionId: Long): Flow<List<BillingOccurrenceItem>> =
        subscriptionRepository.getBillsForSubscriptionFlow(subscriptionId)

    val allBillsFlow: Flow<List<BillingOccurrenceItem>>
        get() = subscriptionRepository.allBillsFlow

    suspend fun insertBill(bill: BillingOccurrenceItem): Long =
        subscriptionRepository.insertBill(bill)

    suspend fun updateBill(bill: BillingOccurrenceItem) =
        subscriptionRepository.updateBill(bill)

    suspend fun deleteBill(id: Long) =
        subscriptionRepository.deleteBill(id)

    fun getPaymentsForBillFlow(billId: Long): Flow<List<SubscriptionPaymentItem>> =
        subscriptionRepository.getPaymentsForBillFlow(billId)

    fun getPaymentsForSubscriptionFlow(subscriptionId: Long): Flow<List<SubscriptionPaymentItem>> =
        subscriptionRepository.getPaymentsForSubscriptionFlow(subscriptionId)

    suspend fun recordBillPayment(payment: SubscriptionPaymentItem, todayIso: String): Long =
        subscriptionRepository.recordBillPayment(payment, todayIso)

    fun getPriceHistoryFlow(subscriptionId: Long): Flow<List<PriceHistoryItem>> =
        subscriptionRepository.getPriceHistoryFlow(subscriptionId)

    suspend fun updateSubscriptionPrice(
        subscriptionId: Long,
        newPrice: Double,
        effectiveDateIso: String,
        reason: String
    ) = subscriptionRepository.updateSubscriptionPrice(subscriptionId, newPrice, effectiveDateIso, reason)

    // --- Release 3 Phase 8: Downloadable Feature Modules & Glossary (#2, #10) ---
    val allGlossaryPacksFlow: Flow<List<com.example.domain.glossary.GlossaryPack>> = glossaryDao.getAllPacksFlow().map { list ->
        list.map { com.example.domain.glossary.GlossaryModuleManager.run { it.toDomain() } }
    }

    val learningCategoriesFlow: Flow<List<com.example.domain.glossary.LearningCategory>> = activeProfileIdFlow.flatMapLatest { profileId ->
        ensureBuiltInLearningCategories(profileId)
        glossaryDao.getLearningCategoriesForProfileFlow(profileId).map { entities ->
            entities.map { com.example.domain.glossary.GlossaryModuleManager.run { it.toDomain() } }
        }
    }

    val allGlossaryTermsFlow: Flow<List<com.example.domain.glossary.GlossaryTerm>> = activeProfileIdFlow.flatMapLatest { profileId ->
        ensureBuiltInLearningCategories(profileId)
        combine(
            glossaryDao.getAllItemsFlow(),
            glossaryDao.getUserDataForProfileFlow(profileId),
            glossaryDao.getLearningCategoriesForProfileFlow(profileId),
            glossaryDao.getAssociationsForProfileFlow(profileId)
        ) { items, userDataList, categoryEntities, associations ->
            val userMap = userDataList.associateBy { it.termId }
            val categoryMap = categoryEntities.associate {
                it.id to com.example.domain.glossary.GlossaryModuleManager.run { it.toDomain() }
            }
            val categoriesByTerm = associations.groupBy { it.termId }.mapValues { (_, list) ->
                list.mapNotNull { categoryMap[it.categoryId] }
            }
            items.map { item ->
                val ud = userMap[item.id]
                com.example.domain.glossary.GlossaryModuleManager.run {
                    item.toDomain(
                        isBookmarkedProfile = ud?.isBookmarked ?: false,
                        personalNoteProfile = ud?.personalNote ?: "",
                        lastViewedAtProfile = ud?.lastViewedAt ?: 0L,
                        userDataProfile = ud,
                        learningCategories = categoriesByTerm[item.id] ?: emptyList()
                    )
                }
            }
        }
    }

    val allFeatureModulesFlow: Flow<List<com.example.domain.modules.FeatureModule>> = allGlossaryPacksFlow.map {
        com.example.domain.modules.FeatureModuleManager.resolveAllModules(glossaryDao)
    }

    fun getGlossaryTermsForPack(packId: String): Flow<List<com.example.domain.glossary.GlossaryTerm>> {
        return activeProfileIdFlow.flatMapLatest { profileId ->
            combine(glossaryDao.getItemsForPackFlow(packId), glossaryDao.getUserDataForProfileFlow(profileId)) { items, userDataList ->
                val userMap = userDataList.associateBy { it.termId }
                items.map { item ->
                    val ud = userMap[item.id]
                    com.example.domain.glossary.GlossaryModuleManager.run {
                        item.toDomain(
                            isBookmarkedProfile = ud?.isBookmarked ?: false,
                            personalNoteProfile = ud?.personalNote ?: "",
                            lastViewedAtProfile = ud?.lastViewedAt ?: 0L
                        )
                    }
                }
            }
        }
    }

    suspend fun setGlossaryBookmark(profileId: Long, termId: Long, isBookmarked: Boolean) {
        glossaryDao.setBookmark(profileId, termId, isBookmarked)
    }

    suspend fun setGlossaryPersonalNote(profileId: Long, termId: Long, note: String) {
        glossaryDao.setPersonalNote(profileId, termId, note)
    }

    suspend fun recordGlossaryTermView(profileId: Long, termId: Long) {
        glossaryDao.recordTermView(profileId, termId)
    }

    suspend fun ensureBuiltInLearningCategories(profileId: Long) {
        val builtins = com.example.domain.glossary.BuiltInLearningCategories.DEFAULT_NAMES.map { name ->
            com.example.data.local.entities.LearningCategoryEntity(
                profileId = profileId,
                name = name,
                normalizedKey = com.example.domain.glossary.BuiltInLearningCategories.normalizeKey(name),
                isBuiltIn = true
            )
        }
        glossaryDao.insertLearningCategories(builtins)
    }

    suspend fun setGlossaryPurchased(profileId: Long, termId: Long, isPurchased: Boolean) {
        glossaryDao.setPurchased(
            profileId = profileId,
            termId = termId,
            isPurchased = isPurchased,
            purchasedAt = if (isPurchased) System.currentTimeMillis() else 0L
        )
    }

    suspend fun setGlossaryLearningStatus(
        profileId: Long,
        termId: Long,
        status: com.example.domain.glossary.LearningProgressStatus
    ) {
        glossaryDao.setLearningStatus(profileId, termId, status.name)
    }

    suspend fun setGlossaryStudyGoal(profileId: Long, termId: Long, studyGoal: String) {
        glossaryDao.setStudyGoal(profileId, termId, studyGoal.trim())
    }

    suspend fun recordGlossaryPracticeSession(profileId: Long, termId: Long) {
        glossaryDao.recordPracticeSession(profileId, termId)
    }

    suspend fun createOrGetLearningCategory(
        profileId: Long,
        rawName: String
    ): Result<com.example.domain.glossary.LearningCategory> {
        val display = com.example.domain.glossary.BuiltInLearningCategories.normalizeDisplayName(rawName)
        if (display.isBlank()) {
            return Result.failure(IllegalArgumentException("Category name cannot be blank"))
        }
        ensureBuiltInLearningCategories(profileId)
        val key = com.example.domain.glossary.BuiltInLearningCategories.normalizeKey(display)
        val existing = glossaryDao.getLearningCategoryByKey(profileId, key)
        if (existing != null) {
            return Result.success(com.example.domain.glossary.GlossaryModuleManager.run { existing.toDomain() })
        }
        val insertedId = glossaryDao.insertLearningCategory(
            com.example.data.local.entities.LearningCategoryEntity(
                profileId = profileId,
                name = display,
                normalizedKey = key,
                isBuiltIn = false
            )
        )
        val resolved = if (insertedId > 0) {
            glossaryDao.getLearningCategoryByKey(profileId, key)
        } else {
            glossaryDao.getLearningCategoryByKey(profileId, key)
        }
        return if (resolved != null) {
            Result.success(com.example.domain.glossary.GlossaryModuleManager.run { resolved.toDomain() })
        } else {
            Result.failure(IllegalStateException("Unable to persist learning category"))
        }
    }

    suspend fun setGlossaryTermLearningCategory(
        profileId: Long,
        termId: Long,
        categoryId: Long,
        assigned: Boolean
    ) {
        if (assigned) {
            glossaryDao.insertAssociation(
                com.example.data.local.entities.GlossaryLearningAssociationEntity(
                    profileId = profileId,
                    termId = termId,
                    categoryId = categoryId
                )
            )
        } else {
            glossaryDao.removeAssociation(profileId, termId, categoryId)
        }
    }

    suspend fun installGlossaryPack(
        packJson: com.example.domain.glossary.GlossaryPackJson,
        expectedSha256: String? = null,
        rawJsonContent: String? = null
    ): Result<com.example.domain.glossary.GlossaryPack> {
        return com.example.domain.glossary.GlossaryModuleManager.installPack(
            dao = glossaryDao,
            packJson = packJson,
            expectedSha256 = expectedSha256,
            rawJsonContent = rawJsonContent
        )
    }

    suspend fun uninstallGlossaryPack(packId: String) {
        com.example.domain.glossary.GlossaryModuleManager.uninstallPack(glossaryDao, packId)
    }

    suspend fun installFeatureModule(
        manifest: com.example.domain.modules.ModuleManifest,
        packJson: com.example.domain.glossary.GlossaryPackJson,
        expectedSha256: String? = null,
        rawContent: String? = null
    ): Result<com.example.domain.modules.FeatureModule> {
        return com.example.domain.modules.FeatureModuleManager.installModule(
            dao = glossaryDao,
            manifest = manifest,
            packJson = packJson,
            expectedSha256 = expectedSha256,
            rawContent = rawContent
        )
    }

    suspend fun uninstallFeatureModule(moduleId: String): Result<Unit> {
        return com.example.domain.modules.FeatureModuleManager.uninstallModule(glossaryDao, moduleId)
    }

    // --- Release 3 Phase 9: Model Context Protocol (MCP) Bidirectional Engine (#3) ---
    private val mcpDaoInstance = database.mcpDao()
    val mcpClientEngine: com.example.mcp.client.McpClientEngine by lazy {
        com.example.mcp.client.McpClientEngine(mcpDaoInstance)
    }

    fun getAllMcpServersFlow(profileId: Long): Flow<List<com.example.data.local.entities.McpServerEntity>> {
        return mcpDaoInstance.getAllServersFlow(profileId)
    }

    suspend fun getAllMcpServersForExport(profileId: Long): List<com.example.data.local.entities.McpServerEntity> {
        return mcpDaoInstance.getAllServersList(profileId)
    }

    suspend fun insertMcpServer(server: com.example.data.local.entities.McpServerEntity): Long {
        return mcpDaoInstance.insertServer(server)
    }

    suspend fun deleteMcpServer(id: Long) {
        mcpDaoInstance.deleteServer(id)
    }

    fun getMcpAuditLogsFlow(profileId: Long): Flow<List<com.example.data.local.entities.McpAuditLogEntity>> {
        return mcpDaoInstance.getAuditLogsFlow(profileId)
    }

    suspend fun clearMcpAuditLogs(profileId: Long) {
        mcpDaoInstance.clearAuditLogs(profileId)
    }

    suspend fun insertMcpAuditLog(log: com.example.data.local.entities.McpAuditLogEntity): Long {
        return mcpDaoInstance.insertAuditLog(log)
    }

    // --- Shift-Based Life Cycle Planner ---
    fun getShiftsFlow(profileId: Long): Flow<List<com.example.data.local.entities.ShiftEntity>> =
        shiftDao.getShiftsForProfile(profileId)

    suspend fun getShiftsDirect(profileId: Long): List<com.example.data.local.entities.ShiftEntity> =
        shiftDao.getShiftsForProfileDirect(profileId)

    suspend fun saveShift(shift: com.example.data.local.entities.ShiftEntity): Long {
        return if (shift.id == 0L) shiftDao.insertShift(shift) else {
            shiftDao.updateShift(shift)
            shift.id
        }
    }

    suspend fun deleteShift(shift: com.example.data.local.entities.ShiftEntity) {
        shiftDao.deleteShift(shift)
    }

    suspend fun deleteShiftById(id: Long) {
        shiftDao.deleteShiftById(id)
    }

    fun getActiveRotationFlow(profileId: Long): Flow<com.example.data.local.entities.ShiftRotationEntity?> =
        shiftDao.getActiveRotation(profileId)

    fun getAllRotationsFlow(profileId: Long): Flow<List<com.example.data.local.entities.ShiftRotationEntity>> =
        shiftDao.getAllRotationsForProfile(profileId)

    suspend fun saveRotation(rotation: com.example.data.local.entities.ShiftRotationEntity, setAsActive: Boolean = true): Long {
        if (setAsActive) {
            shiftDao.deactivateAllRotationsForProfile(rotation.profileId)
        }
        val target = rotation.copy(isActive = setAsActive)
        return if (target.id == 0L) shiftDao.insertRotation(target) else {
            shiftDao.updateRotation(target)
            target.id
        }
    }

    suspend fun deleteRotation(rotation: com.example.data.local.entities.ShiftRotationEntity) {
        shiftDao.deleteRotation(rotation)
    }

    fun getShiftAssignmentForDateFlow(profileId: Long, dateIso: String): Flow<com.example.data.local.entities.ShiftAssignmentEntity?> =
        shiftDao.getAssignmentForDate(profileId, dateIso)

    fun getShiftAssignmentsInRangeFlow(profileId: Long, startDateIso: String, endDateIso: String): Flow<List<com.example.data.local.entities.ShiftAssignmentEntity>> =
        shiftDao.getAssignmentsInRange(profileId, startDateIso, endDateIso)

    suspend fun saveShiftAssignment(assignment: com.example.data.local.entities.ShiftAssignmentEntity): Long =
        shiftDao.insertOrUpdateAssignment(assignment)

    suspend fun deleteShiftAssignmentForDate(profileId: Long, dateIso: String) =
        shiftDao.deleteAssignmentForDate(profileId, dateIso)

    suspend fun resolveEffectiveShiftForDate(profileId: Long, dateIso: String): Pair<com.example.data.local.entities.ShiftEntity?, com.example.data.local.entities.ShiftAssignmentEntity?> {
        val directAssignment = shiftDao.getAssignmentForDateDirect(profileId, dateIso)
        if (directAssignment != null) {
            val shift = directAssignment.shiftId?.let { shiftDao.getShiftById(it) }
            return Pair(shift, directAssignment)
        }

        val activeRotation = shiftDao.getActiveRotationDirect(profileId)
        if (activeRotation != null) {
            try {
                val start = java.time.LocalDate.parse(activeRotation.startDateIso)
                val target = java.time.LocalDate.parse(dateIso)
                val daysDiff = java.time.temporal.ChronoUnit.DAYS.between(start, target).toInt()
                if (daysDiff >= 0 && activeRotation.cycleLengthDays > 0) {
                    val patternArray = org.json.JSONArray(activeRotation.patternJson)
                    if (patternArray.length() > 0) {
                        val cycleIndex = daysDiff % activeRotation.cycleLengthDays
                        if (cycleIndex < patternArray.length()) {
                            val shiftId = patternArray.optLong(cycleIndex, -1L)
                            if (shiftId > 0) {
                                val shift = shiftDao.getShiftById(shiftId)
                                return Pair(shift, null)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Fallback gracefully
            }
        }
        return Pair(null, null)
    }

    // --- Give & Get Transactions ---
    fun getAllGiveGetTransactionsFlow(profileId: Long): Flow<List<com.example.data.local.entities.GiveGetTransactionEntity>> =
        giveGetDao.getAllTransactions(profileId)

    fun getGiveGetTransactionsByStatusFlow(profileId: Long, status: String): Flow<List<com.example.data.local.entities.GiveGetTransactionEntity>> =
        giveGetDao.getTransactionsByStatus(profileId, status)

    fun getDistinctGiveGetPersonsFlow(profileId: Long): Flow<List<String>> =
        giveGetDao.getDistinctPersons(profileId)

    suspend fun saveGiveGetTransaction(transaction: com.example.data.local.entities.GiveGetTransactionEntity): Long =
        if (transaction.id == 0L) giveGetDao.insertTransaction(transaction) else {
            giveGetDao.updateTransaction(transaction)
            transaction.id
        }

    suspend fun deleteGiveGetTransaction(transaction: com.example.data.local.entities.GiveGetTransactionEntity) =
        giveGetDao.deleteTransaction(transaction)

    suspend fun recordGiveGetRepayment(id: Long, repaymentDelta: Double) {
        val tx = giveGetDao.getTransactionById(id) ?: return
        val newReturned = (tx.returnedAmount + repaymentDelta).coerceAtLeast(0.0)
        val newStatus = if (newReturned >= tx.amount) "RETURNED" else "PARTIALLY_RETURNED"
        val returnDate = if (newStatus == "RETURNED") java.time.LocalDate.now().toString() else tx.actualReturnDateIso
        giveGetDao.recordRepayment(id, newReturned, newStatus, returnDate)
    }

    suspend fun markGiveGetReturned(id: Long) {
        val tx = giveGetDao.getTransactionById(id) ?: return
        val newReturned = if (tx.isMoney) tx.amount else tx.returnedAmount
        giveGetDao.recordRepayment(id, newReturned, "RETURNED", java.time.LocalDate.now().toString())
    }
}

