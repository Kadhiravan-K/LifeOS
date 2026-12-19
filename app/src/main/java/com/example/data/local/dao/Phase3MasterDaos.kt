package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entities.AchievementEntity
import com.example.data.local.entities.GamificationProfileEntity
import com.example.data.local.entities.LifeDreamEntity
import com.example.data.local.entities.LifeMilestoneEntity
import com.example.data.local.entities.PlanEntity
import com.example.data.local.entities.PlanMilestoneEntity
import com.example.data.local.entities.PlanTaskCrossRef
import com.example.data.local.entities.RewardItemEntity
import com.example.data.local.entities.RewardRedemptionEntity
import com.example.data.local.entities.TrashItemEntity
import com.example.data.local.entities.XpEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TrashDao {
    @Query("SELECT * FROM trash_items ORDER BY deletedAt DESC")
    fun getAllTrashItems(): Flow<List<TrashItemEntity>>

    @Query("SELECT * FROM trash_items WHERE profileId = :profileId ORDER BY deletedAt DESC")
    fun getTrashItemsForProfile(profileId: Long): Flow<List<TrashItemEntity>>

    @Query("SELECT * FROM trash_items ORDER BY deletedAt DESC")
    suspend fun getAllTrashItemsList(): List<TrashItemEntity>

    @Query("SELECT * FROM trash_items WHERE id = :id LIMIT 1")
    suspend fun getTrashItemById(id: Long): TrashItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrashItem(item: TrashItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrashItems(items: List<TrashItemEntity>)

    @Query("DELETE FROM trash_items WHERE id = :id")
    suspend fun deleteTrashItemById(id: Long)

    @Query("DELETE FROM trash_items WHERE profileId = :profileId")
    suspend fun deleteAllTrashForProfile(profileId: Long)

    @Query("DELETE FROM trash_items")
    suspend fun clearTrash()

    @Query("DELETE FROM trash_items WHERE expiresAt > 0 AND expiresAt < :currentTimestamp")
    suspend fun cleanupExpiredTrash(currentTimestamp: Long): Int
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans ORDER BY createdAt DESC")
    fun getAllPlans(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun getPlansForProfile(profileId: Long): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans ORDER BY createdAt DESC")
    suspend fun getAllPlansList(): List<PlanEntity>

    @Query("SELECT * FROM plans WHERE profileId = :profileId ORDER BY createdAt DESC")
    suspend fun getPlansForProfileList(profileId: Long): List<PlanEntity>

    @Query("SELECT * FROM plans WHERE level = :level ORDER BY createdAt DESC")
    fun getPlansByLevel(level: String): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans WHERE profileId = :profileId AND level = :level ORDER BY createdAt DESC")
    fun getPlansByLevelForProfile(profileId: Long, level: String): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans WHERE id = :id LIMIT 1")
    suspend fun getPlanById(id: Long): PlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: PlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(plans: List<PlanEntity>)

    @Update
    suspend fun updatePlan(plan: PlanEntity)

    @Query("DELETE FROM plans WHERE id = :id")
    suspend fun deletePlanById(id: Long)

    @Query("DELETE FROM plans WHERE profileId = :profileId")
    suspend fun deleteAllPlansForProfile(profileId: Long)

    @Query("DELETE FROM plan_milestones WHERE planId IN (SELECT id FROM plans WHERE profileId = :profileId)")
    suspend fun deleteAllMilestonesForProfile(profileId: Long)

    @Query("DELETE FROM plan_task_cross_refs WHERE planId IN (SELECT id FROM plans WHERE profileId = :profileId)")
    suspend fun deleteAllPlanTaskCrossRefsForProfile(profileId: Long)

    @Query("DELETE FROM plan_task_cross_refs WHERE taskId IN (SELECT id FROM tasks WHERE profileId = :profileId)")
    suspend fun deleteAllPlanTaskCrossRefsForProfileTasks(profileId: Long)

    @Query("DELETE FROM plans")
    suspend fun deleteAllPlans()

    // Milestones
    @Query("SELECT * FROM plan_milestones WHERE planId = :planId ORDER BY orderIndex ASC")
    fun getMilestonesForPlan(planId: Long): Flow<List<PlanMilestoneEntity>>

    @Query("SELECT * FROM plan_milestones ORDER BY orderIndex ASC")
    suspend fun getAllMilestonesList(): List<PlanMilestoneEntity>

    @Query("SELECT * FROM plan_milestones WHERE planId = :planId ORDER BY orderIndex ASC")
    suspend fun getMilestonesForPlanList(planId: Long): List<PlanMilestoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestones(milestones: List<PlanMilestoneEntity>)

    @Query("UPDATE plan_milestones SET isCompleted = :isCompleted WHERE id = :id")
    suspend fun updateMilestoneCompletion(id: Long, isCompleted: Boolean)

    @Query("DELETE FROM plan_milestones WHERE planId = :planId")
    suspend fun deleteMilestonesForPlan(planId: Long)

    @Query("DELETE FROM plan_milestones")
    suspend fun deleteAllMilestones()

    // Linked Tasks
    @Query("SELECT * FROM plan_task_cross_refs")
    suspend fun getAllPlanTaskCrossRefs(): List<PlanTaskCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlanTaskCrossRefs(refs: List<PlanTaskCrossRef>)

    @Query("DELETE FROM plan_task_cross_refs WHERE planId = :planId")
    suspend fun clearTasksForPlan(planId: Long)

    @Query("DELETE FROM plan_task_cross_refs")
    suspend fun clearAllPlanTaskCrossRefs()

    @Query("SELECT taskId FROM plan_task_cross_refs WHERE planId = :planId")
    suspend fun getTaskIdsForPlan(planId: Long): List<Long>
}

@Dao
interface GamificationDao {
    @Query("SELECT * FROM gamification_profile WHERE id = 1 LIMIT 1")
    fun getProfileFlow(): Flow<GamificationProfileEntity?>

    @Query("SELECT * FROM gamification_profile WHERE id = :profileId LIMIT 1")
    fun getProfileFlow(profileId: Long): Flow<GamificationProfileEntity?>

    @Query("SELECT * FROM gamification_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfile(): GamificationProfileEntity?

    @Query("SELECT * FROM gamification_profile WHERE id = :profileId LIMIT 1")
    suspend fun getProfile(profileId: Long): GamificationProfileEntity?

    @Query("SELECT * FROM gamification_profile")
    suspend fun getAllProfilesList(): List<GamificationProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateProfile(profile: GamificationProfileEntity)

    @Query("DELETE FROM gamification_profile WHERE id = :profileId")
    suspend fun deleteProfileForId(profileId: Long)

    @Query("DELETE FROM gamification_profile")
    suspend fun clearGamificationProfile()

    // XP Events (Anti-abuse idempotency)
    @Query("SELECT * FROM xp_events WHERE eventKey = :eventKey LIMIT 1")
    suspend fun getXpEvent(eventKey: String): XpEventEntity?

    @Query("SELECT * FROM xp_events")
    suspend fun getAllXpEventsList(): List<XpEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertXpEvents(events: List<XpEventEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertXpEvent(event: XpEventEntity): Long

    @Query("DELETE FROM xp_events WHERE eventKey = :eventKey")
    suspend fun deleteXpEvent(eventKey: String): Int

    @Query("DELETE FROM xp_events")
    suspend fun clearAllXpEvents()

    @Query("SELECT COUNT(*) FROM xp_events WHERE eventKey LIKE 'TASK_COMPLETE:%:' || :dateIso")
    suspend fun getDailyRewardedTaskCount(dateIso: String): Int

    @Query("SELECT * FROM xp_events ORDER BY timestamp DESC LIMIT 50")
    fun getRecentXpEvents(): Flow<List<XpEventEntity>>

    // Achievements
    @Query("SELECT * FROM achievements")
    fun getAllAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAllAchievementsList(): List<AchievementEntity>

    @Query("SELECT * FROM achievements WHERE code = :code LIMIT 1")
    suspend fun getAchievement(code: String): AchievementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAchievements(list: List<AchievementEntity>)

    @Update
    suspend fun updateAchievement(achievement: AchievementEntity)

    @Query("DELETE FROM achievements")
    suspend fun clearAllAchievements()

    // Rewards
    @Query("SELECT * FROM rewards WHERE isArchived = 0 ORDER BY createdAt DESC")
    fun getActiveRewards(): Flow<List<RewardItemEntity>>

    @Query("SELECT * FROM rewards")
    suspend fun getAllRewardsList(): List<RewardItemEntity>

    @Query("SELECT * FROM rewards WHERE id = :id LIMIT 1")
    suspend fun getRewardById(id: Long): RewardItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReward(reward: RewardItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRewards(rewards: List<RewardItemEntity>)

    @Update
    suspend fun updateReward(reward: RewardItemEntity)

    @Query("DELETE FROM rewards WHERE id = :id")
    suspend fun deleteRewardById(id: Long)

    @Query("DELETE FROM rewards")
    suspend fun clearAllRewards()

    // Redemptions
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRedemption(redemption: RewardRedemptionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRedemptions(redemptions: List<RewardRedemptionEntity>)

    @Query("SELECT * FROM reward_redemptions")
    suspend fun getAllRewardRedemptionsList(): List<RewardRedemptionEntity>

    @Query("DELETE FROM reward_redemptions")
    suspend fun clearAllRedemptions()

    @Query("SELECT * FROM reward_redemptions ORDER BY timestamp DESC LIMIT 50")
    fun getRecentRedemptions(): Flow<List<RewardRedemptionEntity>>
}

@Dao
interface LifeRoadmapDao {
    // Life Milestones
    @Query("SELECT * FROM life_milestones WHERE profileId = :profileId ORDER BY updatedAt DESC, createdAt DESC")
    fun getMilestonesForProfile(profileId: Long): Flow<List<LifeMilestoneEntity>>

    @Query("SELECT * FROM life_milestones WHERE profileId = :profileId ORDER BY updatedAt DESC, createdAt DESC")
    suspend fun getMilestonesForProfileList(profileId: Long): List<LifeMilestoneEntity>

    @Query("SELECT * FROM life_milestones ORDER BY updatedAt DESC, createdAt DESC")
    suspend fun getAllMilestonesList(): List<LifeMilestoneEntity>

    @Query("SELECT * FROM life_milestones WHERE id = :id LIMIT 1")
    suspend fun getMilestoneById(id: Long): LifeMilestoneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestone(milestone: LifeMilestoneEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestones(milestones: List<LifeMilestoneEntity>)

    @Update
    suspend fun updateMilestone(milestone: LifeMilestoneEntity)

    @Query("DELETE FROM life_milestones WHERE id = :id")
    suspend fun deleteMilestoneById(id: Long)

    @Query("DELETE FROM life_milestones WHERE profileId = :profileId")
    suspend fun deleteAllMilestonesForProfile(profileId: Long)

    @Query("DELETE FROM life_milestones")
    suspend fun deleteAllMilestones()

    // Life Dreams
    @Query("SELECT * FROM life_dreams WHERE profileId = :profileId ORDER BY updatedAt DESC, createdAt DESC")
    fun getDreamsForProfile(profileId: Long): Flow<List<LifeDreamEntity>>

    @Query("SELECT * FROM life_dreams WHERE profileId = :profileId ORDER BY updatedAt DESC, createdAt DESC")
    suspend fun getDreamsForProfileList(profileId: Long): List<LifeDreamEntity>

    @Query("SELECT * FROM life_dreams ORDER BY updatedAt DESC, createdAt DESC")
    suspend fun getAllDreamsList(): List<LifeDreamEntity>

    @Query("SELECT * FROM life_dreams WHERE id = :id LIMIT 1")
    suspend fun getDreamById(id: Long): LifeDreamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDream(dream: LifeDreamEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDreams(dreams: List<LifeDreamEntity>)

    @Update
    suspend fun updateDream(dream: LifeDreamEntity)

    @Query("DELETE FROM life_dreams WHERE id = :id")
    suspend fun deleteDreamById(id: Long)

    @Query("DELETE FROM life_dreams WHERE profileId = :profileId")
    suspend fun deleteAllDreamsForProfile(profileId: Long)

    @Query("DELETE FROM life_dreams")
    suspend fun deleteAllDreams()
}
