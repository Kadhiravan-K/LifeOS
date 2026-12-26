package com.example.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN durationMinutes INTEGER NOT NULL DEFAULT 30")
        db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceEndDateIso TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE tasks ADD COLUMN skippedDatesJson TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE tasks ADD COLUMN rescheduledDatesJson TEXT NOT NULL DEFAULT '{}'")
        db.execSQL("ALTER TABLE tasks ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE tasks ADD COLUMN isReminderEnabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE tasks ADD COLUMN reminderMinutesBefore INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE tasks ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE tasks ADD COLUMN isPaused INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `honeycomb_shortcuts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `type` TEXT NOT NULL,
                `targetId` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `emoji` TEXT NOT NULL DEFAULT '✅',
                `customColorHex` INTEGER DEFAULT NULL,
                `orderIndex` INTEGER NOT NULL DEFAULT 0,
                `isPinned` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Extend tasks table
        db.execSQL("ALTER TABLE tasks ADD COLUMN projectId INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE tasks ADD COLUMN deadlineIso TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE tasks ADD COLUMN isAllDay INTEGER NOT NULL DEFAULT 1")

        // 2. Projects table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `projects` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `description` TEXT NOT NULL DEFAULT '',
                `colorId` TEXT NOT NULL,
                `emoji` TEXT NOT NULL DEFAULT '📁',
                `isFavorite` INTEGER NOT NULL DEFAULT 0,
                `isArchived` INTEGER NOT NULL DEFAULT 0,
                `orderIndex` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // 3. Labels table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `labels` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `colorId` TEXT NOT NULL,
                `isFavorite` INTEGER NOT NULL DEFAULT 0,
                `isArchived` INTEGER NOT NULL DEFAULT 0,
                `orderIndex` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // 4. Task-Label cross-reference table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `task_label_cross_ref` (
                `taskId` INTEGER NOT NULL,
                `labelId` INTEGER NOT NULL,
                PRIMARY KEY(`taskId`, `labelId`)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_label_cross_ref_taskId` ON `task_label_cross_ref` (`taskId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_label_cross_ref_labelId` ON `task_label_cross_ref` (`labelId`)")

        // 5. Task Reminders table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `task_reminders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `taskId` INTEGER NOT NULL,
                `minutesBefore` INTEGER NOT NULL DEFAULT 0,
                `customTime` TEXT DEFAULT NULL,
                `type` TEXT NOT NULL DEFAULT 'OFFSET',
                `isEnabled` INTEGER NOT NULL DEFAULT 1,
                `createdAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_reminders_taskId` ON `task_reminders` (`taskId`)")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN schedulingMode TEXT NOT NULL DEFAULT 'DURATION'")
        db.execSQL("ALTER TABLE tasks ADD COLUMN durationAmount INTEGER NOT NULL DEFAULT 30")
        db.execSQL("ALTER TABLE tasks ADD COLUMN durationUnit TEXT NOT NULL DEFAULT 'MINUTES'")
        db.execSQL("ALTER TABLE tasks ADD COLUMN deadlineTime TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceEndCondition TEXT NOT NULL DEFAULT 'NEVER'")
        db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceCount INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE tasks ADD COLUMN recurrenceUnit TEXT NOT NULL DEFAULT 'DAYS'")
        db.execSQL("ALTER TABLE task_reminders ADD COLUMN referenceType TEXT NOT NULL DEFAULT 'START_TIME'")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        fun addColumnIfNotExists(table: String, column: String, definition: String) {
            val cursor = db.query("PRAGMA table_info($table)")
            var exists = false
            while (cursor.moveToNext()) {
                val colIndex = cursor.getColumnIndex("name")
                if (colIndex >= 0 && cursor.getString(colIndex).equals(column, ignoreCase = true)) {
                    exists = true
                    break
                }
            }
            cursor.close()
            if (!exists) {
                db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
            }
        }

        addColumnIfNotExists("honeycomb_shortcuts", "coordQ", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfNotExists("honeycomb_shortcuts", "coordR", "INTEGER NOT NULL DEFAULT 0")

        // 1. trash_items
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `trash_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `itemType` TEXT NOT NULL,
                `originalId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `subtitle` TEXT NOT NULL DEFAULT '',
                `originalPayloadJson` TEXT NOT NULL,
                `deletedAt` INTEGER NOT NULL DEFAULT 0,
                `expiresAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trash_items_itemType` ON `trash_items` (`itemType`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trash_items_expiresAt` ON `trash_items` (`expiresAt`)")

        // 2. plans
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `plans` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL DEFAULT '',
                `level` TEXT NOT NULL,
                `startDateIso` TEXT NOT NULL,
                `targetDateIso` TEXT NOT NULL,
                `status` TEXT NOT NULL DEFAULT 'ACTIVE',
                `manualProgress` INTEGER NOT NULL DEFAULT 0,
                `isAutoProgress` INTEGER NOT NULL DEFAULT 1,
                `parentPlanId` INTEGER DEFAULT NULL,
                `projectId` INTEGER DEFAULT NULL,
                `priority` TEXT NOT NULL DEFAULT 'MEDIUM',
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_level` ON `plans` (`level`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_status` ON `plans` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_parentPlanId` ON `plans` (`parentPlanId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_projectId` ON `plans` (`projectId`)")

        // 3. plan_milestones
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `plan_milestones` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `planId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `isCompleted` INTEGER NOT NULL DEFAULT 0,
                `orderIndex` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_milestones_planId` ON `plan_milestones` (`planId`)")

        // 4. plan_task_cross_refs
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `plan_task_cross_refs` (
                `planId` INTEGER NOT NULL,
                `taskId` INTEGER NOT NULL,
                PRIMARY KEY(`planId`, `taskId`)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_task_cross_refs_taskId` ON `plan_task_cross_refs` (`taskId`)")

        // 5. gamification_profile
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `gamification_profile` (
                `id` INTEGER PRIMARY KEY NOT NULL,
                `currentXp` INTEGER NOT NULL DEFAULT 0,
                `currentCoins` INTEGER NOT NULL DEFAULT 0,
                `currentLevel` INTEGER NOT NULL DEFAULT 1,
                `hunterRank` TEXT NOT NULL DEFAULT 'E',
                `updatedAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // 6. xp_events
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `xp_events` (
                `eventKey` TEXT PRIMARY KEY NOT NULL,
                `xpAwarded` INTEGER NOT NULL,
                `coinsAwarded` INTEGER NOT NULL,
                `description` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // 7. achievements
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `achievements` (
                `code` TEXT PRIMARY KEY NOT NULL,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `tier` TEXT NOT NULL,
                `xpReward` INTEGER NOT NULL,
                `coinsReward` INTEGER NOT NULL,
                `isUnlocked` INTEGER NOT NULL DEFAULT 0,
                `unlockedAt` INTEGER DEFAULT NULL
            )
        """.trimIndent())

        // 8. rewards
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `rewards` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL DEFAULT '',
                `coinCost` INTEGER NOT NULL DEFAULT 50,
                `iconEmoji` TEXT NOT NULL DEFAULT '🎁',
                `isArchived` INTEGER NOT NULL DEFAULT 0,
                `redemptionCount` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // 9. reward_redemptions
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `reward_redemptions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `rewardId` INTEGER NOT NULL,
                `rewardTitle` TEXT NOT NULL,
                `coinsSpent` INTEGER NOT NULL,
                `timestamp` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        fun addColumnIfNotExists(table: String, column: String, definition: String) {
            val cursor = db.query("PRAGMA table_info($table)")
            var exists = false
            while (cursor.moveToNext()) {
                val colIndex = cursor.getColumnIndex("name")
                if (colIndex >= 0 && cursor.getString(colIndex).equals(column, ignoreCase = true)) {
                    exists = true
                    break
                }
            }
            cursor.close()
            if (!exists) {
                db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
            }
        }

        addColumnIfNotExists("honeycomb_shortcuts", "customTileName", "TEXT DEFAULT NULL")
        addColumnIfNotExists("tasks", "isQuickReminder", "INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `medications` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `taskId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `form` TEXT NOT NULL,
                `dosageAmount` TEXT NOT NULL,
                `dosageUnit` TEXT NOT NULL,
                `strength` TEXT NOT NULL DEFAULT '',
                `instructions` TEXT NOT NULL DEFAULT '',
                `scheduleType` TEXT NOT NULL,
                `mealPeriodsJson` TEXT NOT NULL DEFAULT '[]',
                `fixedTimesJson` TEXT NOT NULL DEFAULT '[]',
                `intervalHours` INTEGER NOT NULL DEFAULT 4,
                `intervalModel` TEXT NOT NULL DEFAULT 'FIXED_SCHEDULE',
                `intervalAnchorTime` TEXT NOT NULL DEFAULT '08:00',
                `allowOvernight` INTEGER NOT NULL DEFAULT 0,
                `selectedDaysOfWeek` TEXT NOT NULL DEFAULT '',
                `startDateIso` TEXT NOT NULL,
                `endDateIso` TEXT DEFAULT NULL,
                `courseDurationDays` INTEGER DEFAULT NULL,
                `isAsNeeded` INTEGER NOT NULL DEFAULT 0,
                `isPaused` INTEGER NOT NULL DEFAULT 0,
                `reminderSound` TEXT NOT NULL DEFAULT 'CHIME',
                `alertStyle` TEXT NOT NULL DEFAULT 'STANDARD',
                `snoozeMinutes` INTEGER NOT NULL DEFAULT 10,
                `followUpEnabled` INTEGER NOT NULL DEFAULT 1,
                `followUpIntervalMinutes` INTEGER NOT NULL DEFAULT 15,
                `maxFollowUps` INTEGER NOT NULL DEFAULT 2,
                `privacySafeNotification` INTEGER NOT NULL DEFAULT 1,
                `createdAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medications_taskId` ON `medications` (`taskId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medications_isPaused` ON `medications` (`isPaused`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `medication_doses` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `medicationId` INTEGER NOT NULL,
                `taskId` INTEGER NOT NULL,
                `medicationName` TEXT NOT NULL,
                `medicationForm` TEXT NOT NULL,
                `dosage` TEXT NOT NULL,
                `instructions` TEXT NOT NULL DEFAULT '',
                `scheduledDateIso` TEXT NOT NULL,
                `scheduledTime` TEXT NOT NULL,
                `status` TEXT NOT NULL DEFAULT 'SCHEDULED',
                `actionTimestamp` INTEGER DEFAULT NULL,
                `snoozeCount` INTEGER NOT NULL DEFAULT 0,
                `followUpCount` INTEGER NOT NULL DEFAULT 0,
                `notes` TEXT NOT NULL DEFAULT ''
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_doses_medicationId` ON `medication_doses` (`medicationId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_doses_taskId` ON `medication_doses` (`taskId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_doses_scheduledDateIso` ON `medication_doses` (`scheduledDateIso`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_doses_status` ON `medication_doses` (`status`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_medication_doses_medicationId_scheduledDateIso_scheduledTime` ON `medication_doses` (`medicationId`, `scheduledDateIso`, `scheduledTime`)")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `honeycomb_shortcuts` ADD COLUMN `colorSource` TEXT NOT NULL DEFAULT 'PROJECT'")
        db.execSQL("ALTER TABLE `honeycomb_shortcuts` ADD COLUMN `shape` TEXT NOT NULL DEFAULT 'HEXAGON'")
        db.execSQL("UPDATE `honeycomb_shortcuts` SET `colorSource` = 'CUSTOM' WHERE `customColorHex` IS NOT NULL")
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // --- Smart Tracker Tables ---
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `trackers` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `emoji` TEXT NOT NULL DEFAULT '📦',
                `description` TEXT NOT NULL DEFAULT '',
                `projectId` INTEGER DEFAULT NULL,
                `labelIdsJson` TEXT NOT NULL DEFAULT '[]',
                `customColorHex` INTEGER DEFAULT NULL,
                `trackDuration` INTEGER NOT NULL DEFAULT 1,
                `trackDistance` INTEGER NOT NULL DEFAULT 0,
                `trackQuantity` INTEGER NOT NULL DEFAULT 0,
                `distanceUnit` TEXT NOT NULL DEFAULT 'KILOMETERS',
                `quantityUnit` TEXT NOT NULL DEFAULT 'PIECES',
                `customQuantityUnitName` TEXT NOT NULL DEFAULT '',
                `inventoryPolicy` TEXT NOT NULL DEFAULT 'CONSUMABLE',
                `currentStock` REAL NOT NULL DEFAULT 0.0,
                `emptyStock` REAL NOT NULL DEFAULT 0.0,
                `isReminderEnabled` INTEGER NOT NULL DEFAULT 0,
                `reminderDaysInterval` INTEGER NOT NULL DEFAULT 30,
                `isArchived` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trackers_projectId` ON `trackers` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trackers_isArchived` ON `trackers` (`isArchived`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `tracker_cycles` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `trackerId` INTEGER NOT NULL,
                `cycleName` TEXT NOT NULL DEFAULT '',
                `purchaseId` INTEGER DEFAULT NULL,
                `purchaseCost` REAL NOT NULL DEFAULT 0.0,
                `startDateIso` TEXT NOT NULL,
                `finishDateIso` TEXT DEFAULT NULL,
                `status` TEXT NOT NULL DEFAULT 'ACTIVE',
                `isPaused` INTEGER NOT NULL DEFAULT 0,
                `startOdometer` REAL NOT NULL DEFAULT 0.0,
                `currentOdometer` REAL NOT NULL DEFAULT 0.0,
                `finishOdometer` REAL DEFAULT NULL,
                `initialQuantity` REAL NOT NULL DEFAULT 0.0,
                `remainingQuantity` REAL NOT NULL DEFAULT 0.0,
                `notes` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracker_cycles_trackerId` ON `tracker_cycles` (`trackerId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracker_cycles_status` ON `tracker_cycles` (`status`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `tracker_usage_entries` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `cycleId` INTEGER NOT NULL,
                `dateIso` TEXT NOT NULL,
                `odometerReading` REAL DEFAULT NULL,
                `quantityDeducted` REAL DEFAULT NULL,
                `manualRemainingQuantity` REAL DEFAULT NULL,
                `notes` TEXT NOT NULL DEFAULT '',
                `timestamp` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracker_usage_entries_cycleId` ON `tracker_usage_entries` (`cycleId`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `tracker_purchases` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `trackerId` INTEGER NOT NULL,
                `purchaseDateIso` TEXT NOT NULL,
                `quantity` REAL NOT NULL DEFAULT 0.0,
                `unitPrice` REAL NOT NULL DEFAULT 0.0,
                `totalCost` REAL NOT NULL DEFAULT 0.0,
                `notes` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracker_purchases_trackerId` ON `tracker_purchases` (`trackerId`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `tracker_inventory_adjustments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `trackerId` INTEGER NOT NULL,
                `dateIso` TEXT NOT NULL,
                `deltaQuantity` REAL NOT NULL DEFAULT 0.0,
                `isRefillExchange` INTEGER NOT NULL DEFAULT 0,
                `reason` TEXT NOT NULL DEFAULT '',
                `timestamp` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracker_inventory_adjustments_trackerId` ON `tracker_inventory_adjustments` (`trackerId`)")

        // --- Subscription Tables ---
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `subscriptions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `emoji` TEXT NOT NULL DEFAULT '💳',
                `description` TEXT NOT NULL DEFAULT '',
                `projectId` INTEGER DEFAULT NULL,
                `labelIdsJson` TEXT NOT NULL DEFAULT '[]',
                `customColorHex` INTEGER DEFAULT NULL,
                `amount` REAL NOT NULL DEFAULT 0.0,
                `currency` TEXT NOT NULL DEFAULT '₹',
                `frequency` TEXT NOT NULL DEFAULT 'MONTHLY',
                `customIntervalCount` INTEGER NOT NULL DEFAULT 1,
                `customIntervalUnit` TEXT NOT NULL DEFAULT 'MONTHS',
                `anchorDateIso` TEXT NOT NULL,
                `anchorDayOfMonth` INTEGER NOT NULL DEFAULT 1,
                `nextRenewalDateIso` TEXT NOT NULL,
                `missingDatePolicy` TEXT NOT NULL DEFAULT 'LAST_VALID_DAY',
                `autoRenew` INTEGER NOT NULL DEFAULT 1,
                `paymentMethod` TEXT NOT NULL DEFAULT '',
                `isTrial` INTEGER NOT NULL DEFAULT 0,
                `trialStartDateIso` TEXT DEFAULT NULL,
                `trialEndDateIso` TEXT DEFAULT NULL,
                `status` TEXT NOT NULL DEFAULT 'ACTIVE',
                `cancellationDateIso` TEXT DEFAULT NULL,
                `cancellationReason` TEXT NOT NULL DEFAULT '',
                `reminderDaysBefore` INTEGER NOT NULL DEFAULT 3,
                `overdueReminderEnabled` INTEGER NOT NULL DEFAULT 1,
                `notes` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_projectId` ON `subscriptions` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_status` ON `subscriptions` (`status`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `subscription_bills` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `subscriptionId` INTEGER NOT NULL,
                `dueDateIso` TEXT NOT NULL,
                `expectedAmount` REAL NOT NULL DEFAULT 0.0,
                `currency` TEXT NOT NULL DEFAULT '₹',
                `status` TEXT NOT NULL DEFAULT 'UNPAID',
                `notes` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_bills_subscriptionId` ON `subscription_bills` (`subscriptionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_bills_dueDateIso` ON `subscription_bills` (`dueDateIso`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_bills_status` ON `subscription_bills` (`status`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `subscription_payments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `billId` INTEGER NOT NULL,
                `subscriptionId` INTEGER NOT NULL,
                `amountPaid` REAL NOT NULL DEFAULT 0.0,
                `paymentDateIso` TEXT NOT NULL,
                `paymentMethod` TEXT NOT NULL DEFAULT '',
                `transactionRef` TEXT NOT NULL DEFAULT '',
                `notes` TEXT NOT NULL DEFAULT '',
                `timestamp` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_payments_billId` ON `subscription_payments` (`billId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_payments_subscriptionId` ON `subscription_payments` (`subscriptionId`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `subscription_price_history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `subscriptionId` INTEGER NOT NULL,
                `oldAmount` REAL NOT NULL DEFAULT 0.0,
                `newAmount` REAL NOT NULL DEFAULT 0.0,
                `effectiveDateIso` TEXT NOT NULL,
                `reason` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_price_history_subscriptionId` ON `subscription_price_history` (`subscriptionId`)")
    }
}

val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Create profiles table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `profiles` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `emoji` TEXT NOT NULL DEFAULT '👤',
                `colorHex` INTEGER NOT NULL DEFAULT 4282168054,
                `type` TEXT NOT NULL DEFAULT 'PERSONAL',
                `orderIndex` INTEGER NOT NULL DEFAULT 0,
                `isDefault` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_profiles_type` ON `profiles` (`type`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_profiles_orderIndex` ON `profiles` (`orderIndex`)")

        // 2. Insert default Personal profile with id = 1
        db.execSQL("""
            INSERT OR IGNORE INTO `profiles` (`id`, `name`, `emoji`, `colorHex`, `type`, `orderIndex`, `isDefault`, `createdAt`, `updatedAt`)
            VALUES (1, 'Personal', '👤', 4282168054, 'PERSONAL', 0, 1, 1730000000000, 1730000000000)
        """.trimIndent())

        // 3. Add profileId column with default 1 and create indexes across all 10 profile-scoped root tables
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_profileId` ON `tasks` (`profileId`)")

        db.execSQL("ALTER TABLE `habits` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_habits_profileId` ON `habits` (`profileId`)")

        db.execSQL("ALTER TABLE `projects` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_projects_profileId` ON `projects` (`profileId`)")

        db.execSQL("ALTER TABLE `labels` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_labels_profileId` ON `labels` (`profileId`)")

        db.execSQL("ALTER TABLE `honeycomb_shortcuts` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_honeycomb_shortcuts_profileId` ON `honeycomb_shortcuts` (`profileId`)")

        db.execSQL("ALTER TABLE `plans` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_plans_profileId` ON `plans` (`profileId`)")

        db.execSQL("ALTER TABLE `trackers` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trackers_profileId` ON `trackers` (`profileId`)")

        db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_profileId` ON `subscriptions` (`profileId`)")

        db.execSQL("ALTER TABLE `medications` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medications_profileId` ON `medications` (`profileId`)")

        db.execSQL("ALTER TABLE `trash_items` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trash_items_profileId` ON `trash_items` (`profileId`)")
    }
}

val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `profile_surveys` (
                `profileId` INTEGER PRIMARY KEY NOT NULL,
                `displayName` TEXT DEFAULT NULL,
                `gender` TEXT DEFAULT NULL,
                `sleepingTime` TEXT DEFAULT NULL,
                `dailyWaterGoalMl` INTEGER DEFAULT NULL,
                `discoverySource` TEXT DEFAULT NULL,
                `discoverySocialPlatform` TEXT DEFAULT NULL,
                `discoveryOtherDetail` TEXT DEFAULT NULL,
                `isCompleted` INTEGER NOT NULL DEFAULT 0,
                `isSkipped` INTEGER NOT NULL DEFAULT 0,
                `completedAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_profile_surveys_profileId` ON `profile_surveys` (`profileId`)")
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `recurrenceWindowStartDay` INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `recurrenceWindowEndDay` INTEGER DEFAULT NULL")
    }
}

val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. project_workspace_items
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `project_workspace_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL DEFAULT 1,
                `projectId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `status` TEXT NOT NULL DEFAULT 'NOT_STARTED',
                `progress` INTEGER NOT NULL DEFAULT 0,
                `category` TEXT NOT NULL DEFAULT 'Feature',
                `version` TEXT NOT NULL DEFAULT 'V1',
                `dueDateIso` TEXT DEFAULT NULL,
                `notes` TEXT NOT NULL DEFAULT '',
                `priority` TEXT NOT NULL DEFAULT 'P2',
                `customPropertiesJson` TEXT NOT NULL DEFAULT '{}',
                `orderIndex` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_workspace_items_profileId` ON `project_workspace_items` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_workspace_items_projectId` ON `project_workspace_items` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_workspace_items_status` ON `project_workspace_items` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_workspace_items_category` ON `project_workspace_items` (`category`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_workspace_items_version` ON `project_workspace_items` (`version`)")

        // 2. project_workspace_views
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `project_workspace_views` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL DEFAULT 1,
                `projectId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `viewType` TEXT NOT NULL DEFAULT 'TABLE',
                `filterStatus` TEXT DEFAULT NULL,
                `filterCategory` TEXT DEFAULT NULL,
                `filterVersion` TEXT DEFAULT NULL,
                `sortBy` TEXT NOT NULL DEFAULT 'orderIndex',
                `sortAscending` INTEGER NOT NULL DEFAULT 1,
                `groupBy` TEXT NOT NULL DEFAULT 'status',
                `visiblePropertiesJson` TEXT NOT NULL DEFAULT '["status","progress","category","version","dueDate"]',
                `isDefault` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_workspace_views_profileId` ON `project_workspace_views` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_workspace_views_projectId` ON `project_workspace_views` (`projectId`)")

        // 3. project_custom_statuses
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `project_custom_statuses` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL DEFAULT 1,
                `projectId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `colorHex` INTEGER NOT NULL DEFAULT 4282168054,
                `orderIndex` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_custom_statuses_profileId` ON `project_custom_statuses` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_custom_statuses_projectId` ON `project_custom_statuses` (`projectId`)")
    }
}

val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. glossary_packs
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `glossary_packs` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `version` INTEGER NOT NULL DEFAULT 1,
                `author` TEXT NOT NULL DEFAULT 'LifeOS Community',
                `itemCount` INTEGER NOT NULL DEFAULT 0,
                `sha256` TEXT NOT NULL DEFAULT '',
                `isInstalled` INTEGER NOT NULL DEFAULT 1,
                `installedAt` INTEGER NOT NULL,
                `sizeBytes` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // 2. glossary_items
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `glossary_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `packId` TEXT NOT NULL,
                `term` TEXT NOT NULL,
                `phonetic` TEXT,
                `category` TEXT NOT NULL,
                `definition` TEXT NOT NULL,
                `detailedExplanation` TEXT NOT NULL DEFAULT '',
                `examplesJson` TEXT NOT NULL DEFAULT '[]',
                `relatedTermsJson` TEXT NOT NULL DEFAULT '[]',
                `tagsJson` TEXT NOT NULL DEFAULT '[]',
                `isBookmarked` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`packId`) REFERENCES `glossary_packs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_glossary_items_packId` ON `glossary_items` (`packId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_glossary_items_term` ON `glossary_items` (`term`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_glossary_items_category` ON `glossary_items` (`category`)")

        // Seed default core pack
        db.execSQL("""
            INSERT OR IGNORE INTO `glossary_packs` (`id`, `title`, `description`, `category`, `version`, `author`, `itemCount`, `sha256`, `isInstalled`, `installedAt`, `sizeBytes`)
            VALUES ('lifeos_core', 'LifeOS Productivity & Systems Thinking', 'Essential mental models, focus principles, and time management paradigms.', 'Productivity', 1, 'LifeOS Core Architecture', 8, '', 1, 1730000000000, 4096)
        """.trimIndent())

        // Seed core sample terms
        val terms = listOf(
            Triple("Deep Work", "Focus", "Professional activities performed in a state of distraction-free concentration that push your cognitive capabilities to their limit."),
            Triple("Time Blocking", "Planning", "A time management method that divides your day into dedicated blocks of time, each assigned to a specific task or group of tasks."),
            Triple("Pareto Principle (80/20 Rule)", "Systems", "The principle stating that for many outcomes, roughly 80% of consequences come from 20% of causes."),
            Triple("Parkinson's Law", "Productivity", "Work expands so as to fill the period of time available for its completion."),
            Triple("Eisenhower Matrix", "Prioritization", "A decision framework that categorizes tasks into four quadrants based on urgency and importance."),
            Triple("Habit Stacking", "Habits", "A strategy where you identify a current habit you already do each day and stack your new behavior onto it."),
            Triple("Two-Minute Rule", "Execution", "If an action takes less than two minutes to complete, execute it immediately rather than deferring it."),
            Triple("Flow State", "Neuroscience", "The optimal state of consciousness where you feel your best and perform your best, fully immersed in energized focus.")
        )
        for ((term, cat, def) in terms) {
            val safeTerm = term.replace("'", "''")
            val safeCat = cat.replace("'", "''")
            val safeDef = def.replace("'", "''")
            db.execSQL("""
                INSERT OR IGNORE INTO `glossary_items` (`packId`, `term`, `phonetic`, `category`, `definition`, `detailedExplanation`, `examplesJson`, `relatedTermsJson`, `tagsJson`, `isBookmarked`, `createdAt`)
                VALUES ('lifeos_core', '$safeTerm', NULL, '$safeCat', '$safeDef', '', '[]', '[]', '[]', 0, 1730000000000)
            """.trimIndent())
        }
    }
}

val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `project_custom_properties` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL DEFAULT 1,
                `projectId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `propertyType` TEXT NOT NULL DEFAULT 'TEXT',
                `optionsJson` TEXT NOT NULL DEFAULT '[]',
                `isVisible` INTEGER NOT NULL DEFAULT 1,
                `orderIndex` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_custom_properties_profileId` ON `project_custom_properties` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_custom_properties_projectId` ON `project_custom_properties` (`projectId`)")
    }
}

val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `glossary_user_data` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL DEFAULT 1,
                `termId` INTEGER NOT NULL,
                `isBookmarked` INTEGER NOT NULL DEFAULT 0,
                `personalNote` TEXT NOT NULL DEFAULT '',
                `lastViewedAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`termId`) REFERENCES `glossary_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_glossary_user_data_profileId` ON `glossary_user_data` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_glossary_user_data_termId` ON `glossary_user_data` (`termId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_glossary_user_data_profileId_termId` ON `glossary_user_data` (`profileId`, `termId`)")

        // Migrate any pre-existing bookmarks from glossary_items into glossary_user_data for profile 1
        db.execSQL("""
            INSERT OR IGNORE INTO `glossary_user_data` (`profileId`, `termId`, `isBookmarked`, `personalNote`, `lastViewedAt`, `updatedAt`)
            SELECT 1, `id`, 1, '', 0, 1730000000000
            FROM `glossary_items`
            WHERE `isBookmarked` = 1
        """.trimIndent())
    }
}

val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. mcp_servers
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `mcp_servers` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL DEFAULT 1,
                `name` TEXT NOT NULL,
                `endpoint` TEXT NOT NULL,
                `transport` TEXT NOT NULL DEFAULT 'HTTP_SSE',
                `authToken` TEXT DEFAULT NULL,
                `status` TEXT NOT NULL DEFAULT 'DISCONNECTED',
                `errorMessage` TEXT DEFAULT NULL,
                `lastConnectedAt` INTEGER DEFAULT NULL,
                `discoveredToolsCount` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_mcp_servers_profileId` ON `mcp_servers` (`profileId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_mcp_servers_profileId_name` ON `mcp_servers` (`profileId`, `name`)")

        // 2. mcp_audit_logs
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `mcp_audit_logs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL DEFAULT 1,
                `timestamp` INTEGER NOT NULL,
                `direction` TEXT NOT NULL,
                `eventType` TEXT NOT NULL,
                `toolOrResource` TEXT NOT NULL,
                `details` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_mcp_audit_logs_profileId` ON `mcp_audit_logs` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_mcp_audit_logs_timestamp` ON `mcp_audit_logs` (`timestamp`)")
    }
}

val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()

        // 1. Temporarily disable foreign keys during table recreation
        db.execSQL("PRAGMA foreign_keys = OFF")

        // -------------------------------------------------------------
        // 2. task_label_cross_ref: quarantine orphans & recreate with FK
        // -------------------------------------------------------------
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_orphans_backup_task_label_cross_ref` (
                `taskId` INTEGER NOT NULL,
                `labelId` INTEGER NOT NULL,
                `quarantineReason` TEXT NOT NULL,
                `quarantinedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_orphans_backup_task_label_cross_ref` (`taskId`, `labelId`, `quarantineReason`, `quarantinedAt`)
            SELECT `taskId`, `labelId`,
                CASE
                    WHEN `taskId` NOT IN (SELECT `id` FROM `tasks`) AND `labelId` NOT IN (SELECT `id` FROM `labels`) THEN 'PARENT_TASK_AND_LABEL_MISSING'
                    WHEN `taskId` NOT IN (SELECT `id` FROM `tasks`) THEN 'PARENT_TASK_MISSING'
                    ELSE 'PARENT_LABEL_MISSING'
                END AS `quarantineReason`,
                $now AS `quarantinedAt`
            FROM `task_label_cross_ref`
            WHERE `taskId` NOT IN (SELECT `id` FROM `tasks`) OR `labelId` NOT IN (SELECT `id` FROM `labels`)
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_new_task_label_cross_ref` (
                `taskId` INTEGER NOT NULL,
                `labelId` INTEGER NOT NULL,
                PRIMARY KEY(`taskId`, `labelId`),
                FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`labelId`) REFERENCES `labels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_new_task_label_cross_ref` (`taskId`, `labelId`)
            SELECT `taskId`, `labelId` FROM `task_label_cross_ref`
            WHERE `taskId` IN (SELECT `id` FROM `tasks`) AND `labelId` IN (SELECT `id` FROM `labels`)
        """.trimIndent())
        db.execSQL("DROP TABLE `task_label_cross_ref`")
        db.execSQL("ALTER TABLE `_new_task_label_cross_ref` RENAME TO `task_label_cross_ref`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_label_cross_ref_taskId` ON `task_label_cross_ref` (`taskId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_label_cross_ref_labelId` ON `task_label_cross_ref` (`labelId`)")

        // -------------------------------------------------------------
        // 3. task_reminders: quarantine orphans & recreate with FK
        // -------------------------------------------------------------
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_orphans_backup_task_reminders` (
                `id` INTEGER NOT NULL,
                `taskId` INTEGER NOT NULL,
                `minutesBefore` INTEGER NOT NULL,
                `customTime` TEXT,
                `type` TEXT NOT NULL,
                `referenceType` TEXT NOT NULL,
                `isEnabled` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `quarantineReason` TEXT NOT NULL,
                `quarantinedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_orphans_backup_task_reminders` (`id`, `taskId`, `minutesBefore`, `customTime`, `type`, `referenceType`, `isEnabled`, `createdAt`, `quarantineReason`, `quarantinedAt`)
            SELECT `id`, `taskId`, `minutesBefore`, `customTime`, `type`, `referenceType`, `isEnabled`, `createdAt`,
                'PARENT_TASK_MISSING' AS `quarantineReason`,
                $now AS `quarantinedAt`
            FROM `task_reminders`
            WHERE `taskId` NOT IN (SELECT `id` FROM `tasks`)
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_new_task_reminders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `taskId` INTEGER NOT NULL,
                `minutesBefore` INTEGER NOT NULL,
                `customTime` TEXT,
                `type` TEXT NOT NULL,
                `referenceType` TEXT NOT NULL,
                `isEnabled` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_new_task_reminders` (`id`, `taskId`, `minutesBefore`, `customTime`, `type`, `referenceType`, `isEnabled`, `createdAt`)
            SELECT `id`, `taskId`, `minutesBefore`, `customTime`, `type`, `referenceType`, `isEnabled`, `createdAt`
            FROM `task_reminders`
            WHERE `taskId` IN (SELECT `id` FROM `tasks`)
        """.trimIndent())
        db.execSQL("DROP TABLE `task_reminders`")
        db.execSQL("ALTER TABLE `_new_task_reminders` RENAME TO `task_reminders`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_reminders_taskId` ON `task_reminders` (`taskId`)")

        // -------------------------------------------------------------
        // 4. medication_doses: quarantine orphans & recreate with FK
        // -------------------------------------------------------------
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_orphans_backup_medication_doses` (
                `id` INTEGER NOT NULL,
                `medicationId` INTEGER NOT NULL,
                `taskId` INTEGER NOT NULL,
                `medicationName` TEXT NOT NULL,
                `medicationForm` TEXT NOT NULL,
                `dosage` TEXT NOT NULL,
                `instructions` TEXT NOT NULL,
                `scheduledDateIso` TEXT NOT NULL,
                `scheduledTime` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `actionTimestamp` INTEGER,
                `snoozeCount` INTEGER NOT NULL,
                `followUpCount` INTEGER NOT NULL,
                `notes` TEXT NOT NULL,
                `quarantineReason` TEXT NOT NULL,
                `quarantinedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_orphans_backup_medication_doses` (`id`, `medicationId`, `taskId`, `medicationName`, `medicationForm`, `dosage`, `instructions`, `scheduledDateIso`, `scheduledTime`, `status`, `actionTimestamp`, `snoozeCount`, `followUpCount`, `notes`, `quarantineReason`, `quarantinedAt`)
            SELECT `id`, `medicationId`, `taskId`, `medicationName`, `medicationForm`, `dosage`, `instructions`, `scheduledDateIso`, `scheduledTime`, `status`, `actionTimestamp`, `snoozeCount`, `followUpCount`, `notes`,
                'PARENT_MEDICATION_MISSING' AS `quarantineReason`,
                $now AS `quarantinedAt`
            FROM `medication_doses`
            WHERE `medicationId` NOT IN (SELECT `id` FROM `medications`)
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_new_medication_doses` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `medicationId` INTEGER NOT NULL,
                `taskId` INTEGER NOT NULL,
                `medicationName` TEXT NOT NULL,
                `medicationForm` TEXT NOT NULL,
                `dosage` TEXT NOT NULL,
                `instructions` TEXT NOT NULL,
                `scheduledDateIso` TEXT NOT NULL,
                `scheduledTime` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `actionTimestamp` INTEGER,
                `snoozeCount` INTEGER NOT NULL,
                `followUpCount` INTEGER NOT NULL,
                `notes` TEXT NOT NULL,
                FOREIGN KEY(`medicationId`) REFERENCES `medications`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_new_medication_doses` (`id`, `medicationId`, `taskId`, `medicationName`, `medicationForm`, `dosage`, `instructions`, `scheduledDateIso`, `scheduledTime`, `status`, `actionTimestamp`, `snoozeCount`, `followUpCount`, `notes`)
            SELECT `id`, `medicationId`, `taskId`, `medicationName`, `medicationForm`, `dosage`, `instructions`, `scheduledDateIso`, `scheduledTime`, `status`, `actionTimestamp`, `snoozeCount`, `followUpCount`, `notes`
            FROM `medication_doses`
            WHERE `medicationId` IN (SELECT `id` FROM `medications`)
        """.trimIndent())
        db.execSQL("DROP TABLE `medication_doses`")
        db.execSQL("ALTER TABLE `_new_medication_doses` RENAME TO `medication_doses`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_doses_medicationId` ON `medication_doses` (`medicationId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_doses_taskId` ON `medication_doses` (`taskId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_doses_scheduledDateIso` ON `medication_doses` (`scheduledDateIso`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_doses_status` ON `medication_doses` (`status`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_medication_doses_medicationId_scheduledDateIso_scheduledTime` ON `medication_doses` (`medicationId`, `scheduledDateIso`, `scheduledTime`)")

        // -------------------------------------------------------------
        // 5. tracker_usage_entries: quarantine orphans & recreate with FK
        // -------------------------------------------------------------
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_orphans_backup_tracker_usage_entries` (
                `id` INTEGER NOT NULL,
                `cycleId` INTEGER NOT NULL,
                `dateIso` TEXT NOT NULL,
                `odometerReading` REAL,
                `quantityDeducted` REAL,
                `manualRemainingQuantity` REAL,
                `notes` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL,
                `quarantineReason` TEXT NOT NULL,
                `quarantinedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_orphans_backup_tracker_usage_entries` (`id`, `cycleId`, `dateIso`, `odometerReading`, `quantityDeducted`, `manualRemainingQuantity`, `notes`, `timestamp`, `quarantineReason`, `quarantinedAt`)
            SELECT `id`, `cycleId`, `dateIso`, `odometerReading`, `quantityDeducted`, `manualRemainingQuantity`, `notes`, `timestamp`,
                'PARENT_CYCLE_MISSING' AS `quarantineReason`,
                $now AS `quarantinedAt`
            FROM `tracker_usage_entries`
            WHERE `cycleId` NOT IN (SELECT `id` FROM `tracker_cycles`)
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_new_tracker_usage_entries` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `cycleId` INTEGER NOT NULL,
                `dateIso` TEXT NOT NULL,
                `odometerReading` REAL,
                `quantityDeducted` REAL,
                `manualRemainingQuantity` REAL,
                `notes` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL,
                FOREIGN KEY(`cycleId`) REFERENCES `tracker_cycles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_new_tracker_usage_entries` (`id`, `cycleId`, `dateIso`, `odometerReading`, `quantityDeducted`, `manualRemainingQuantity`, `notes`, `timestamp`)
            SELECT `id`, `cycleId`, `dateIso`, `odometerReading`, `quantityDeducted`, `manualRemainingQuantity`, `notes`, `timestamp`
            FROM `tracker_usage_entries`
            WHERE `cycleId` IN (SELECT `id` FROM `tracker_cycles`)
        """.trimIndent())
        db.execSQL("DROP TABLE `tracker_usage_entries`")
        db.execSQL("ALTER TABLE `_new_tracker_usage_entries` RENAME TO `tracker_usage_entries`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracker_usage_entries_cycleId` ON `tracker_usage_entries` (`cycleId`)")

        // -------------------------------------------------------------
        // 6. subscription_bills: quarantine orphans & recreate with FK
        // -------------------------------------------------------------
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_orphans_backup_subscription_bills` (
                `id` INTEGER NOT NULL,
                `subscriptionId` INTEGER NOT NULL,
                `dueDateIso` TEXT NOT NULL,
                `expectedAmount` REAL NOT NULL,
                `currency` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `quarantineReason` TEXT NOT NULL,
                `quarantinedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_orphans_backup_subscription_bills` (`id`, `subscriptionId`, `dueDateIso`, `expectedAmount`, `currency`, `status`, `notes`, `createdAt`, `quarantineReason`, `quarantinedAt`)
            SELECT `id`, `subscriptionId`, `dueDateIso`, `expectedAmount`, `currency`, `status`, `notes`, `createdAt`,
                'PARENT_SUBSCRIPTION_MISSING' AS `quarantineReason`,
                $now AS `quarantinedAt`
            FROM `subscription_bills`
            WHERE `subscriptionId` NOT IN (SELECT `id` FROM `subscriptions`)
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_new_subscription_bills` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `subscriptionId` INTEGER NOT NULL,
                `dueDateIso` TEXT NOT NULL,
                `expectedAmount` REAL NOT NULL,
                `currency` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`subscriptionId`) REFERENCES `subscriptions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_new_subscription_bills` (`id`, `subscriptionId`, `dueDateIso`, `expectedAmount`, `currency`, `status`, `notes`, `createdAt`)
            SELECT `id`, `subscriptionId`, `dueDateIso`, `expectedAmount`, `currency`, `status`, `notes`, `createdAt`
            FROM `subscription_bills`
            WHERE `subscriptionId` IN (SELECT `id` FROM `subscriptions`)
        """.trimIndent())
        db.execSQL("DROP TABLE `subscription_bills`")
        db.execSQL("ALTER TABLE `_new_subscription_bills` RENAME TO `subscription_bills`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_bills_subscriptionId` ON `subscription_bills` (`subscriptionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_bills_dueDateIso` ON `subscription_bills` (`dueDateIso`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_bills_status` ON `subscription_bills` (`status`)")

        // -------------------------------------------------------------
        // 7. subscription_payments: quarantine orphans & recreate with FK
        // -------------------------------------------------------------
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_orphans_backup_subscription_payments` (
                `id` INTEGER NOT NULL,
                `billId` INTEGER NOT NULL,
                `subscriptionId` INTEGER NOT NULL,
                `amountPaid` REAL NOT NULL,
                `paymentDateIso` TEXT NOT NULL,
                `paymentMethod` TEXT NOT NULL,
                `transactionRef` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL,
                `quarantineReason` TEXT NOT NULL,
                `quarantinedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_orphans_backup_subscription_payments` (`id`, `billId`, `subscriptionId`, `amountPaid`, `paymentDateIso`, `paymentMethod`, `transactionRef`, `notes`, `timestamp`, `quarantineReason`, `quarantinedAt`)
            SELECT `id`, `billId`, `subscriptionId`, `amountPaid`, `paymentDateIso`, `paymentMethod`, `transactionRef`, `notes`, `timestamp`,
                CASE
                    WHEN `billId` NOT IN (SELECT `id` FROM `subscription_bills`) AND `subscriptionId` NOT IN (SELECT `id` FROM `subscriptions`) THEN 'PARENT_BILL_AND_SUB_MISSING'
                    WHEN `billId` NOT IN (SELECT `id` FROM `subscription_bills`) THEN 'PARENT_BILL_MISSING'
                    ELSE 'PARENT_SUB_MISSING'
                END AS `quarantineReason`,
                $now AS `quarantinedAt`
            FROM `subscription_payments`
            WHERE `billId` NOT IN (SELECT `id` FROM `subscription_bills`) OR `subscriptionId` NOT IN (SELECT `id` FROM `subscriptions`)
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `_new_subscription_payments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `billId` INTEGER NOT NULL,
                `subscriptionId` INTEGER NOT NULL,
                `amountPaid` REAL NOT NULL,
                `paymentDateIso` TEXT NOT NULL,
                `paymentMethod` TEXT NOT NULL,
                `transactionRef` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL,
                FOREIGN KEY(`billId`) REFERENCES `subscription_bills`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`subscriptionId`) REFERENCES `subscriptions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO `_new_subscription_payments` (`id`, `billId`, `subscriptionId`, `amountPaid`, `paymentDateIso`, `paymentMethod`, `transactionRef`, `notes`, `timestamp`)
            SELECT `id`, `billId`, `subscriptionId`, `amountPaid`, `paymentDateIso`, `paymentMethod`, `transactionRef`, `notes`, `timestamp`
            FROM `subscription_payments`
            WHERE `billId` IN (SELECT `id` FROM `subscription_bills`) AND `subscriptionId` IN (SELECT `id` FROM `subscriptions`)
        """.trimIndent())
        db.execSQL("DROP TABLE `subscription_payments`")
        db.execSQL("ALTER TABLE `_new_subscription_payments` RENAME TO `subscription_payments`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_payments_billId` ON `subscription_payments` (`billId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscription_payments_subscriptionId` ON `subscription_payments` (`subscriptionId`)")

        // -------------------------------------------------------------
        // 8. Re-enable foreign keys and verify integrity
        // -------------------------------------------------------------
        db.execSQL("PRAGMA foreign_keys = ON")
        val cursor = db.query("PRAGMA foreign_key_check")
        try {
            if (cursor.moveToFirst()) {
                val table = cursor.getString(0)
                val rowid = cursor.getLong(1)
                val targetTable = cursor.getString(2)
                val fkid = cursor.getInt(3)
                throw IllegalStateException("Foreign key check violation in table '$table' at rowid $rowid referencing '$targetTable' (fkid=$fkid)")
            }
        } finally {
            cursor.close()
        }
    }
}

val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `profile_security` (
                `profileId` INTEGER NOT NULL,
                `isLockEnabled` INTEGER NOT NULL DEFAULT 0,
                `authMethod` TEXT NOT NULL DEFAULT 'NONE',
                `credentialHash` TEXT NOT NULL DEFAULT '',
                `salt` TEXT NOT NULL DEFAULT '',
                `biometricEnabled` INTEGER NOT NULL DEFAULT 0,
                `autoLockTimeoutSeconds` INTEGER NOT NULL DEFAULT 300,
                `failedAttempts` INTEGER NOT NULL DEFAULT 0,
                `lockoutUntilEpochMs` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(`profileId`),
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_profile_security_profileId` ON `profile_security` (`profileId`)")
    }
}

val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. shifts table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `shifts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL DEFAULT '#3B82F6',
                `startTime` TEXT NOT NULL,
                `endTime` TEXT NOT NULL,
                `wakeUpTime` TEXT NOT NULL,
                `sleepTime` TEXT NOT NULL,
                `isOvernight` INTEGER NOT NULL DEFAULT 0,
                `shiftHabitIdsJson` TEXT NOT NULL DEFAULT '[]',
                `shiftTaskTitlesJson` TEXT NOT NULL DEFAULT '[]',
                `notes` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shifts_profileId` ON `shifts` (`profileId`)")

        // 2. shift_rotations table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `shift_rotations` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `rotationType` TEXT NOT NULL DEFAULT 'WEEKLY',
                `startDateIso` TEXT NOT NULL,
                `cycleLengthDays` INTEGER NOT NULL DEFAULT 7,
                `patternJson` TEXT NOT NULL DEFAULT '[]',
                `isActive` INTEGER NOT NULL DEFAULT 1,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shift_rotations_profileId` ON `shift_rotations` (`profileId`)")

        // 3. shift_assignments table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `shift_assignments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `shiftId` INTEGER,
                `dateIso` TEXT NOT NULL,
                `actualStartTime` TEXT,
                `actualEndTime` TEXT,
                `actualWakeUpTime` TEXT,
                `actualSleepTime` TEXT,
                `isException` INTEGER NOT NULL DEFAULT 0,
                `exceptionType` TEXT NOT NULL DEFAULT 'NONE',
                `exceptionNotes` TEXT NOT NULL DEFAULT '',
                `overtimeHours` REAL NOT NULL DEFAULT 0.0,
                `isCompleted` INTEGER NOT NULL DEFAULT 0,
                `notes` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON DELETE CASCADE,
                FOREIGN KEY(`shiftId`) REFERENCES `shifts`(`id`) ON DELETE SET NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shift_assignments_profileId` ON `shift_assignments` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shift_assignments_shiftId` ON `shift_assignments` (`shiftId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_shift_assignments_profileId_dateIso` ON `shift_assignments` (`profileId`, `dateIso`)")

        // 4. give_get_transactions table
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `give_get_transactions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `type` TEXT NOT NULL,
                `personName` TEXT NOT NULL,
                `personContactId` TEXT,
                `personPhoneNumber` TEXT,
                `amount` REAL NOT NULL DEFAULT 0.0,
                `returnedAmount` REAL NOT NULL DEFAULT 0.0,
                `itemDescription` TEXT NOT NULL DEFAULT '',
                `dateIso` TEXT NOT NULL,
                `expectedReturnDateIso` TEXT,
                `actualReturnDateIso` TEXT,
                `status` TEXT NOT NULL DEFAULT 'PENDING',
                `notes` TEXT NOT NULL DEFAULT '',
                `hasReminder` INTEGER NOT NULL DEFAULT 0,
                `reminderDaysBefore` INTEGER NOT NULL DEFAULT 1,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_give_get_transactions_profileId` ON `give_get_transactions` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_give_get_transactions_personName` ON `give_get_transactions` (`personName`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_give_get_transactions_status` ON `give_get_transactions` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_give_get_transactions_dateIso` ON `give_get_transactions` (`dateIso`)")
    }
}

/**
 * Migration 21 -> 22:
 * Partition `water_logs` by `profileId` with composite primary key (`profileId`, `dateIso`)
 * so each profile maintains isolated hydration logs without overwriting or inheriting another profile's data.
 */
val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `water_logs_new` (
                `dateIso` TEXT NOT NULL,
                `amountMl` INTEGER NOT NULL,
                `goalMl` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `profileId` INTEGER NOT NULL,
                PRIMARY KEY(`profileId`, `dateIso`)
            )
        """.trimIndent())
        db.execSQL("""
            INSERT OR REPLACE INTO `water_logs_new` (`dateIso`, `amountMl`, `goalMl`, `updatedAt`, `profileId`)
            SELECT `dateIso`, `amountMl`, `goalMl`, `updatedAt`, 1 FROM `water_logs`
        """.trimIndent())
        db.execSQL("DROP TABLE `water_logs`")
        db.execSQL("ALTER TABLE `water_logs_new` RENAME TO `water_logs`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_water_logs_profileId` ON `water_logs` (`profileId`)")
    }
}

/**
 * Migration 22 -> 23:
 * Add per-project `soundEffect` configuration column to `projects` table.
 */
val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `projects` ADD COLUMN `soundEffect` TEXT")
    }
}

/**
 * Migration 23 -> 24:
 * Add independent purchase & extensible learning-planner columns to `glossary_user_data`,
 * and create profile-isolated `learning_categories` and `glossary_learning_associations` tables (Issue 11).
 */
val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `glossary_user_data` ADD COLUMN `isPurchased` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `glossary_user_data` ADD COLUMN `purchasedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `glossary_user_data` ADD COLUMN `learningStatus` TEXT NOT NULL DEFAULT 'NOT_STARTED'")
        db.execSQL("ALTER TABLE `glossary_user_data` ADD COLUMN `studyGoal` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `glossary_user_data` ADD COLUMN `practiceCount` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `glossary_user_data` ADD COLUMN `lastPracticedAt` INTEGER NOT NULL DEFAULT 0")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `learning_categories` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `normalizedKey` TEXT NOT NULL,
                `isBuiltIn` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_categories_profileId` ON `learning_categories` (`profileId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_learning_categories_profileId_normalizedKey` ON `learning_categories` (`profileId`, `normalizedKey`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `glossary_learning_associations` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `termId` INTEGER NOT NULL,
                `categoryId` INTEGER NOT NULL,
                `plannedNotes` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON DELETE CASCADE,
                FOREIGN KEY(`termId`) REFERENCES `glossary_items`(`id`) ON DELETE CASCADE,
                FOREIGN KEY(`categoryId`) REFERENCES `learning_categories`(`id`) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_glossary_learning_associations_profileId` ON `glossary_learning_associations` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_glossary_learning_associations_termId` ON `glossary_learning_associations` (`termId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_glossary_learning_associations_categoryId` ON `glossary_learning_associations` (`categoryId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_glossary_learning_associations_profileId_termId_categoryId` ON `glossary_learning_associations` (`profileId`, `termId`, `categoryId`)")
    }
}

/**
 * Migration 24 -> 25:
 * Add profile-isolated `life_milestones` and `life_dreams` tables for Life Roadmap (Issue 17).
 */
val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `life_milestones` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `targetDateIso` TEXT,
                `timeHorizon` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `progressPercent` INTEGER NOT NULL,
                `notes` TEXT NOT NULL,
                `linkedProjectId` INTEGER,
                `linkedPlanId` INTEGER,
                `sourceDreamId` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_life_milestones_profileId` ON `life_milestones` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_life_milestones_linkedProjectId` ON `life_milestones` (`linkedProjectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_life_milestones_linkedPlanId` ON `life_milestones` (`linkedPlanId`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `life_dreams` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `desiredHorizon` TEXT NOT NULL,
                `targetDateIso` TEXT,
                `notes` TEXT NOT NULL,
                `inspiration` TEXT NOT NULL,
                `convertedMilestoneId` INTEGER,
                `convertedPlanId` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_life_dreams_profileId` ON `life_dreams` (`profileId`)")
    }
}

/**
 * Migration 25 -> 26:
 * Add profile-isolated `scheduled_report_configs` and `generated_productivity_reports`
 * tables for Scheduled Productivity Reports (Issue 18).
 */
val MIGRATION_25_26 = object : Migration(25, 26) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `scheduled_report_configs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `frequency` TEXT NOT NULL,
                `isEnabled` INTEGER NOT NULL,
                `deliveryTime` TEXT NOT NULL,
                `weeklyDayOfWeek` INTEGER NOT NULL,
                `monthlyDayOfMonth` INTEGER NOT NULL,
                `quarterStartMonth` INTEGER NOT NULL,
                `yearStartMonth` INTEGER NOT NULL,
                `retentionDays` INTEGER,
                `lastGeneratedPeriodKey` TEXT,
                `lastNotifiedPeriodKey` TEXT,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_scheduled_report_configs_profileId` ON `scheduled_report_configs` (`profileId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_scheduled_report_configs_profileId_frequency` ON `scheduled_report_configs` (`profileId`, `frequency`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `generated_productivity_reports` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `frequency` TEXT NOT NULL,
                `periodKey` TEXT NOT NULL,
                `periodLabel` TEXT NOT NULL,
                `startDateIso` TEXT NOT NULL,
                `endDateIso` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `summaryText` TEXT NOT NULL,
                `payloadJson` TEXT NOT NULL,
                `overallScorePercent` INTEGER NOT NULL,
                `hasData` INTEGER NOT NULL,
                `isRead` INTEGER NOT NULL,
                `generatedAt` INTEGER NOT NULL,
                `expiresAt` INTEGER
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_generated_productivity_reports_profileId` ON `generated_productivity_reports` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_generated_productivity_reports_expiresAt` ON `generated_productivity_reports` (`expiresAt`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_generated_productivity_reports_profileId_frequency_periodKey` ON `generated_productivity_reports` (`profileId`, `frequency`, `periodKey`)")
    }
}


/**
 * Migration 26 -> 27 (LifeOS v4.0.2):
 * Adds non-destructive columns to `tasks`, `habits`, and `gamification_profile`, and creates
 * 8 new profile-isolated tables:
 * - `saved_task_filters`
 * - `shopping_lists`, `shopping_items`
 * - `focus_sessions`
 * - `streak_freeze_transactions`
 * - `mobile_recharges`
 * - `sleep_logs`
 * - `calculator_history`
 */
val MIGRATION_26_27 = object : Migration(26, 27) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Task enhancements
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `parentTaskId` INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `eisenhowerQuadrant` TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `manualOrderIndex` INTEGER NOT NULL DEFAULT 0")

        // 2. Habit enhancements
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `habitType` TEXT NOT NULL DEFAULT 'BINARY'")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `unit` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `targetValue` REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `targetOperator` TEXT NOT NULL DEFAULT 'AT_LEAST'")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `frequencyType` TEXT NOT NULL DEFAULT 'DAILY'")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `frequencyCount` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `frequencyDays` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `dailyValuesJson` TEXT NOT NULL DEFAULT '{}'")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `skippedDatesJson` TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `isPaused` INTEGER NOT NULL DEFAULT 0")

        // 3. Gamification retention fields
        db.execSQL("ALTER TABLE `gamification_profile` ADD COLUMN `streakFreezeCount` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `gamification_profile` ADD COLUMN `bestStreak` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `gamification_profile` ADD COLUMN `lastStreakDateIso` TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE `gamification_profile` ADD COLUMN `streakSaverEnabled` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `gamification_profile` ADD COLUMN `streakSaverTime` TEXT NOT NULL DEFAULT '21:30'")

        // 4. Saved / pinned custom task filters
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `saved_task_filters` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `logicOperator` TEXT NOT NULL,
                `conditionsJson` TEXT NOT NULL,
                `sortMode` TEXT NOT NULL,
                `groupMode` TEXT NOT NULL,
                `isPinned` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_task_filters_profileId` ON `saved_task_filters` (`profileId`)")

        // 5. Shopping lists & items
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `shopping_lists` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `budgetLimit` REAL,
                `currency` TEXT NOT NULL,
                `isArchived` INTEGER NOT NULL,
                `orderIndex` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shopping_lists_profileId` ON `shopping_lists` (`profileId`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `shopping_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `listId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `customCategory` TEXT NOT NULL,
                `priority` TEXT NOT NULL,
                `quantity` REAL NOT NULL,
                `purchasedQuantity` REAL NOT NULL,
                `unit` TEXT NOT NULL,
                `customUnit` TEXT NOT NULL,
                `estimatedUnitPrice` REAL NOT NULL,
                `actualUnitPrice` REAL,
                `isPurchased` INTEGER NOT NULL,
                `purchasedAt` INTEGER,
                `store` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `targetDateIso` TEXT,
                `orderIndex` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shopping_items_profileId` ON `shopping_items` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shopping_items_listId` ON `shopping_items` (`listId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shopping_items_isPurchased` ON `shopping_items` (`isPurchased`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_shopping_items_priority` ON `shopping_items` (`priority`)")

        // 6. Focus timer sessions
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `focus_sessions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `mode` TEXT NOT NULL,
                `linkedTaskId` INTEGER,
                `linkedHabitId` INTEGER,
                `label` TEXT NOT NULL,
                `plannedDurationSeconds` INTEGER NOT NULL,
                `actualFocusedSeconds` INTEGER NOT NULL,
                `strictMode` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `startedAtEpochMs` INTEGER NOT NULL,
                `endedAtEpochMs` INTEGER NOT NULL,
                `dateIso` TEXT NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_profileId` ON `focus_sessions` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_linkedTaskId` ON `focus_sessions` (`linkedTaskId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_linkedHabitId` ON `focus_sessions` (`linkedHabitId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_startedAtEpochMs` ON `focus_sessions` (`startedAtEpochMs`)")

        // 7. Streak freeze transactions
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `streak_freeze_transactions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `eventKey` TEXT NOT NULL,
                `delta` INTEGER NOT NULL,
                `reason` TEXT NOT NULL,
                `dateIso` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_streak_freeze_transactions_profileId` ON `streak_freeze_transactions` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_streak_freeze_transactions_timestamp` ON `streak_freeze_transactions` (`timestamp`)")

        // 8. Mobile recharges
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `mobile_recharges` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `operatorName` TEXT NOT NULL,
                `simLabel` TEXT NOT NULL,
                `phoneNumber` TEXT,
                `amount` REAL NOT NULL,
                `currency` TEXT NOT NULL,
                `rechargeDateIso` TEXT NOT NULL,
                `validityDays` INTEGER NOT NULL,
                `expiryDateIso` TEXT NOT NULL,
                `dataQuota` TEXT NOT NULL,
                `voiceDetails` TEXT NOT NULL,
                `smsDetails` TEXT NOT NULL,
                `reminderDaysBefore` INTEGER NOT NULL,
                `isActive` INTEGER NOT NULL,
                `notes` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_mobile_recharges_profileId` ON `mobile_recharges` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_mobile_recharges_expiryDateIso` ON `mobile_recharges` (`expiryDateIso`)")

        // 9. Sleep logs
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `sleep_logs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `dateIso` TEXT NOT NULL,
                `bedTimeIso` TEXT NOT NULL,
                `wakeTimeIso` TEXT NOT NULL,
                `durationMinutes` INTEGER NOT NULL,
                `qualityRating` INTEGER NOT NULL,
                `notes` TEXT NOT NULL,
                `tagsJson` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `isEstimateConfirmed` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sleep_logs_profileId` ON `sleep_logs` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sleep_logs_dateIso` ON `sleep_logs` (`dateIso`)")

        // 10. Calculator history
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `calculator_history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `mode` TEXT NOT NULL,
                `expression` TEXT NOT NULL,
                `result` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_calculator_history_profileId` ON `calculator_history` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_calculator_history_timestamp` ON `calculator_history` (`timestamp`)")
    }
}

/**
 * Room v27 → v28: LifeOS Obsession Mode.
 * Non-destructively adds obsession_profiles, obsession_commitments (FK links to canonical
 * Task/Habit IDs), obsession_milestones, and nullable obsessionId on focus_sessions.
 */
val MIGRATION_27_28 = object : Migration(27, 28) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Optional Obsession association on existing focus_sessions
        db.execSQL("ALTER TABLE `focus_sessions` ADD COLUMN `obsessionId` INTEGER")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_obsessionId` ON `focus_sessions` (`obsessionId`)")

        // 2. Obsession profiles
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `obsession_profiles` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `motivation` TEXT NOT NULL,
                `emoji` TEXT NOT NULL,
                `accentColorHex` INTEGER NOT NULL,
                `startDateIso` TEXT NOT NULL,
                `targetDateIso` TEXT NOT NULL,
                `durationDays` INTEGER NOT NULL,
                `isPrimary` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `dailyFocusTargetMinutes` INTEGER NOT NULL,
                `weeklyFocusTargetMinutes` INTEGER NOT NULL,
                `maxDailyFocusWarningMinutes` INTEGER NOT NULL,
                `sleepTargetMinutes` INTEGER NOT NULL,
                `pausedAtEpochMs` INTEGER,
                `totalPausedDays` INTEGER NOT NULL,
                `completedAtEpochMs` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_obsession_profiles_profileId` ON `obsession_profiles` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_obsession_profiles_status` ON `obsession_profiles` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_obsession_profiles_profileId_isPrimary` ON `obsession_profiles` (`profileId`, `isPrimary`)")

        // 3. Obsession commitments (links canonical Task/Habit records; never duplicates them)
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `obsession_commitments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `obsessionId` INTEGER NOT NULL,
                `entityType` TEXT NOT NULL,
                `linkedEntityId` INTEGER NOT NULL,
                `isNonNegotiable` INTEGER NOT NULL,
                `scheduleType` TEXT NOT NULL,
                `scheduleDaysCsv` TEXT NOT NULL,
                `orderIndex` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`obsessionId`) REFERENCES `obsession_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_obsession_commitments_profileId` ON `obsession_commitments` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_obsession_commitments_obsessionId` ON `obsession_commitments` (`obsessionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_obsession_commitments_linkedEntityId` ON `obsession_commitments` (`linkedEntityId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_obsession_commitments_profileId_obsessionId_entityType_linkedEntityId` ON `obsession_commitments` (`profileId`, `obsessionId`, `entityType`, `linkedEntityId`)")

        // 4. Obsession milestones
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `obsession_milestones` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `obsessionId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `targetDateIso` TEXT,
                `isCompleted` INTEGER NOT NULL,
                `completedAtEpochMs` INTEGER,
                `orderIndex` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                FOREIGN KEY(`obsessionId`) REFERENCES `obsession_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_obsession_milestones_profileId` ON `obsession_milestones` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_obsession_milestones_obsessionId` ON `obsession_milestones` (`obsessionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_obsession_milestones_targetDateIso` ON `obsession_milestones` (`targetDateIso`)")
    }
}

/**
 * Room v28 → v29: EGM Schema Hardening.
 * Deduplicates any pre-existing duplicate rows safely (keeping latest id) and enforces
 * DB-level UNIQUE constraints on:
 * - streak_freeze_transactions(eventKey) for strict idempotency
 * - sleep_logs(profileId, dateIso) to prevent duplicate entries for the same wake date
 */
val MIGRATION_28_29 = object : Migration(28, 29) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Deduplicate streak_freeze_transactions by eventKey (keep highest id)
        db.execSQL("""
            DELETE FROM `streak_freeze_transactions`
            WHERE `id` NOT IN (
                SELECT MAX(`id`) FROM `streak_freeze_transactions` GROUP BY `eventKey`
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_streak_freeze_transactions_eventKey` ON `streak_freeze_transactions` (`eventKey`)")

        // 2. Deduplicate sleep_logs by (profileId, dateIso) (keep highest id)
        db.execSQL("""
            DELETE FROM `sleep_logs`
            WHERE `id` NOT IN (
                SELECT MAX(`id`) FROM `sleep_logs` GROUP BY `profileId`, `dateIso`
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sleep_logs_profileId_dateIso` ON `sleep_logs` (`profileId`, `dateIso`)")
    }
}

/**
 * Room v29 → v30: Measurable Tasks (numeric value entry + custom unit such as ml, qty, pages, etc.).
 * Non-destructively extends `tasks` with safe defaults so existing checkbox tasks are unchanged.
 */
val MIGRATION_29_30 = object : Migration(29, 30) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `taskType` TEXT NOT NULL DEFAULT 'CHECKBOX'")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `unit` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `targetValue` REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `targetOperator` TEXT NOT NULL DEFAULT 'AT_LEAST'")
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `dailyValuesJson` TEXT NOT NULL DEFAULT '{}'")
    }
}

/**
 * Room v30 → v31:
 * - Adds customStepPresets on `tasks` for user-defined +/- button steps on measurable tasks
 * - Adds `custom_challenges` for multiple parallel challenges (75-day, 21-day, custom dates)
 * - Adds `record_breakers` for Obsession Mode precision sports stopwatch (manual + voice)
 */
val MIGRATION_30_31 = object : Migration(30, 31) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tasks` ADD COLUMN `customStepPresets` TEXT NOT NULL DEFAULT ''")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `custom_challenges` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `emoji` TEXT NOT NULL,
                `startDateIso` TEXT NOT NULL,
                `targetDays` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `rulesJson` TEXT NOT NULL,
                `dailyLogsJson` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_challenges_profileId` ON `custom_challenges` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_challenges_status` ON `custom_challenges` (`status`)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `record_breakers` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `profileId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `emoji` TEXT NOT NULL,
                `bestDurationMs` INTEGER NOT NULL,
                `lastDurationMs` INTEGER NOT NULL,
                `totalAttempts` INTEGER NOT NULL,
                `historyJson` TEXT NOT NULL,
                `linkedEntityType` TEXT,
                `linkedEntityId` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_record_breakers_profileId` ON `record_breakers` (`profileId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_record_breakers_linkedEntityId` ON `record_breakers` (`linkedEntityId`)")
    }
}
