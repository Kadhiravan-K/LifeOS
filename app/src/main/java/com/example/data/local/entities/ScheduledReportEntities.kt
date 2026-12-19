package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scheduled_report_configs",
    indices = [
        Index("profileId"),
        Index(value = ["profileId", "frequency"], unique = true)
    ]
)
data class ScheduledReportConfigEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val frequency: String, // DAILY, WEEKLY, MONTHLY, QUARTERLY, YEARLY
    val isEnabled: Boolean = false,
    val deliveryTime: String = "20:00",
    val weeklyDayOfWeek: Int = 7, // 1=Mon .. 7=Sun
    val monthlyDayOfMonth: Int = 1, // 1..31
    val quarterStartMonth: Int = 1, // 1..12
    val yearStartMonth: Int = 1, // 1..12
    val retentionDays: Int? = 90, // null => Indefinite retention
    val lastGeneratedPeriodKey: String? = null,
    val lastNotifiedPeriodKey: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "generated_productivity_reports",
    indices = [
        Index("profileId"),
        Index("expiresAt"),
        Index(value = ["profileId", "frequency", "periodKey"], unique = true)
    ]
)
data class GeneratedProductivityReportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: Long = 1L,
    val frequency: String,
    val periodKey: String,
    val periodLabel: String,
    val startDateIso: String,
    val endDateIso: String,
    val title: String,
    val summaryText: String,
    val payloadJson: String,
    val overallScorePercent: Int = 0,
    val hasData: Boolean = false,
    val isRead: Boolean = false,
    val generatedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null
)
