package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.ChallengeDao
import com.example.data.local.dao.HabitDao
import com.example.data.local.dao.HoneycombShortcutDao
import com.example.data.local.dao.LabelDao
import com.example.data.local.dao.ProfileDao
import com.example.data.local.dao.ProjectDao
import com.example.data.local.dao.TaskDao
import com.example.data.local.dao.TaskReminderDao
import com.example.data.local.dao.WaterLogDao
import com.example.data.local.entities.ChallengeEntity
import com.example.data.local.entities.HabitEntity
import com.example.data.local.entities.HoneycombShortcutEntity
import com.example.data.local.entities.LabelEntity
import com.example.data.local.entities.ProfileEntity
import com.example.data.local.entities.ProjectEntity
import com.example.data.local.entities.TaskEntity
import com.example.data.local.entities.TaskLabelCrossRef
import com.example.data.local.entities.TaskReminderEntity
import com.example.data.local.entities.WaterLogEntity

@Database(
    entities = [
        ProfileEntity::class,
        com.example.data.local.entities.ProfileSecurityEntity::class,
        com.example.data.local.entities.ProfileSurveyEntity::class,
        TaskEntity::class,
        HabitEntity::class,
        ChallengeEntity::class,
        WaterLogEntity::class,
        HoneycombShortcutEntity::class,
        ProjectEntity::class,
        LabelEntity::class,
        TaskLabelCrossRef::class,
        TaskReminderEntity::class,
        com.example.data.local.entities.TrashItemEntity::class,
        com.example.data.local.entities.PlanEntity::class,
        com.example.data.local.entities.PlanMilestoneEntity::class,
        com.example.data.local.entities.PlanTaskCrossRef::class,
        com.example.data.local.entities.LifeMilestoneEntity::class,
        com.example.data.local.entities.LifeDreamEntity::class,
        com.example.data.local.entities.ScheduledReportConfigEntity::class,
        com.example.data.local.entities.GeneratedProductivityReportEntity::class,
        com.example.data.local.entities.GamificationProfileEntity::class,
        com.example.data.local.entities.XpEventEntity::class,
        com.example.data.local.entities.AchievementEntity::class,
        com.example.data.local.entities.RewardItemEntity::class,
        com.example.data.local.entities.RewardRedemptionEntity::class,
        com.example.data.local.entities.MedicationEntity::class,
        com.example.data.local.entities.MedicationDoseEntity::class,
        com.example.data.local.entities.TrackerEntity::class,
        com.example.data.local.entities.UsageCycleEntity::class,
        com.example.data.local.entities.UsageEntryEntity::class,
        com.example.data.local.entities.TrackerPurchaseEntity::class,
        com.example.data.local.entities.InventoryAdjustmentEntity::class,
        com.example.data.local.entities.SubscriptionEntity::class,
        com.example.data.local.entities.BillingOccurrenceEntity::class,
        com.example.data.local.entities.SubscriptionPaymentEntity::class,
        com.example.data.local.entities.PriceHistoryEntity::class,
        com.example.data.local.entities.ProjectWorkspaceItemEntity::class,
        com.example.data.local.entities.ProjectWorkspaceViewEntity::class,
        com.example.data.local.entities.ProjectCustomStatusEntity::class,
        com.example.data.local.entities.ProjectCustomPropertyEntity::class,
        com.example.data.local.entities.GlossaryPackEntity::class,
        com.example.data.local.entities.GlossaryItemEntity::class,
        com.example.data.local.entities.GlossaryUserDataEntity::class,
        com.example.data.local.entities.LearningCategoryEntity::class,
        com.example.data.local.entities.GlossaryLearningAssociationEntity::class,
        com.example.data.local.entities.McpServerEntity::class,
        com.example.data.local.entities.McpAuditLogEntity::class,
        com.example.data.local.entities.ShiftEntity::class,
        com.example.data.local.entities.ShiftRotationEntity::class,
        com.example.data.local.entities.ShiftAssignmentEntity::class,
        com.example.data.local.entities.GiveGetTransactionEntity::class,
        com.example.data.local.entities.SavedTaskFilterEntity::class,
        com.example.data.local.entities.ShoppingListEntity::class,
        com.example.data.local.entities.ShoppingItemEntity::class,
        com.example.data.local.entities.FocusSessionEntity::class,
        com.example.data.local.entities.StreakFreezeTransactionEntity::class,
        com.example.data.local.entities.MobileRechargeEntity::class,
        com.example.data.local.entities.SleepLogEntity::class,
        com.example.data.local.entities.CalculatorHistoryEntity::class,
        com.example.data.local.entities.ObsessionProfileEntity::class,
        com.example.data.local.entities.ObsessionCommitmentEntity::class,
        com.example.data.local.entities.ObsessionMilestoneEntity::class,
        com.example.data.local.entities.CustomChallengeEntity::class,
        com.example.data.local.entities.RecordBreakerEntity::class
    ],
    version = 31,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun profileSecurityDao(): com.example.data.local.dao.ProfileSecurityDao
    abstract fun profileSurveyDao(): com.example.data.local.dao.ProfileSurveyDao
    abstract fun taskDao(): TaskDao
    abstract fun habitDao(): HabitDao
    abstract fun challengeDao(): ChallengeDao
    abstract fun waterLogDao(): WaterLogDao
    abstract fun honeycombShortcutDao(): HoneycombShortcutDao
    abstract fun projectDao(): ProjectDao
    abstract fun labelDao(): LabelDao
    abstract fun taskReminderDao(): TaskReminderDao
    abstract fun trashDao(): com.example.data.local.dao.TrashDao
    abstract fun planDao(): com.example.data.local.dao.PlanDao
    abstract fun lifeRoadmapDao(): com.example.data.local.dao.LifeRoadmapDao
    abstract fun scheduledReportDao(): com.example.data.local.dao.ScheduledReportDao
    abstract fun gamificationDao(): com.example.data.local.dao.GamificationDao
    abstract fun medicationDao(): com.example.data.local.dao.MedicationDao
    abstract fun trackerDao(): com.example.data.local.dao.TrackerDao
    abstract fun subscriptionDao(): com.example.data.local.dao.SubscriptionDao
    abstract fun projectWorkspaceDao(): com.example.data.local.dao.ProjectWorkspaceDao
    abstract fun glossaryDao(): com.example.data.local.dao.GlossaryDao
    abstract fun mcpDao(): com.example.data.local.dao.McpDao
    abstract fun shiftDao(): com.example.data.local.dao.ShiftDao
    abstract fun giveGetDao(): com.example.data.local.dao.GiveGetDao
    abstract fun savedTaskFilterDao(): com.example.data.local.dao.SavedTaskFilterDao
    abstract fun shoppingDao(): com.example.data.local.dao.ShoppingDao
    abstract fun focusDao(): com.example.data.local.dao.FocusDao
    abstract fun streakFreezeDao(): com.example.data.local.dao.StreakFreezeDao
    abstract fun mobileRechargeDao(): com.example.data.local.dao.MobileRechargeDao
    abstract fun sleepLogDao(): com.example.data.local.dao.SleepLogDao
    abstract fun calculatorHistoryDao(): com.example.data.local.dao.CalculatorHistoryDao
    abstract fun obsessionDao(): com.example.data.local.dao.ObsessionDao
    abstract fun customChallengeDao(): com.example.data.local.dao.CustomChallengeDao
    abstract fun recordBreakerDao(): com.example.data.local.dao.RecordBreakerDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "lifeos_database.db"
                )
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            db.execSQL("""
                                INSERT OR IGNORE INTO `profiles` (`id`, `name`, `emoji`, `colorHex`, `type`, `orderIndex`, `isDefault`, `createdAt`, `updatedAt`)
                                VALUES (1, 'Personal', '👤', 4282168054, 'PERSONAL', 0, 1, 1730000000000, 1730000000000)
                            """.trimIndent())
                        }
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            db.setForeignKeyConstraintsEnabled(true)
                            db.execSQL("""
                                INSERT OR IGNORE INTO `profiles` (`id`, `name`, `emoji`, `colorHex`, `type`, `orderIndex`, `isDefault`, `createdAt`, `updatedAt`)
                                VALUES (1, 'Personal', '👤', 4282168054, 'PERSONAL', 0, 1, 1730000000000, 1730000000000)
                            """.trimIndent())
                        }
                    })
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                        MIGRATION_17_18,
                        MIGRATION_18_19,
                        MIGRATION_19_20,
                        MIGRATION_20_21,
                        MIGRATION_21_22,
                        MIGRATION_22_23,
                        MIGRATION_23_24,
                        MIGRATION_24_25,
                        MIGRATION_25_26,
                        MIGRATION_26_27,
                        MIGRATION_27_28,
                        MIGRATION_28_29,
                        MIGRATION_29_30,
                        MIGRATION_30_31
                    )
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
