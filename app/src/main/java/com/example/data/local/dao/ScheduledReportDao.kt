package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entities.GeneratedProductivityReportEntity
import com.example.data.local.entities.ScheduledReportConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduledReportDao {

    // Configs
    @Query("SELECT * FROM scheduled_report_configs WHERE profileId = :profileId ORDER BY id ASC")
    fun getConfigsForProfileFlow(profileId: Long): Flow<List<ScheduledReportConfigEntity>>

    @Query("SELECT * FROM scheduled_report_configs WHERE profileId = :profileId")
    suspend fun getConfigsForProfileList(profileId: Long): List<ScheduledReportConfigEntity>

    @Query("SELECT * FROM scheduled_report_configs WHERE isEnabled = 1")
    suspend fun getAllEnabledConfigsList(): List<ScheduledReportConfigEntity>

    @Query("SELECT * FROM scheduled_report_configs")
    suspend fun getAllConfigsList(): List<ScheduledReportConfigEntity>

    @Query("SELECT * FROM scheduled_report_configs WHERE profileId = :profileId AND frequency = :frequency LIMIT 1")
    suspend fun getConfigForProfileAndFrequency(profileId: Long, frequency: String): ScheduledReportConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConfig(config: ScheduledReportConfigEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConfigs(configs: List<ScheduledReportConfigEntity>)

    @Update
    suspend fun updateConfig(config: ScheduledReportConfigEntity)

    @Transaction
    suspend fun upsertConfig(config: ScheduledReportConfigEntity): Long {
        val existing = getConfigForProfileAndFrequency(config.profileId, config.frequency)
        return if (existing != null) {
            updateConfig(
                config.copy(
                    id = existing.id,
                    lastGeneratedPeriodKey = config.lastGeneratedPeriodKey ?: existing.lastGeneratedPeriodKey,
                    lastNotifiedPeriodKey = config.lastNotifiedPeriodKey ?: existing.lastNotifiedPeriodKey
                )
            )
            existing.id
        } else {
            insertConfig(config)
        }
    }

    @Query("DELETE FROM scheduled_report_configs WHERE profileId = :profileId")
    suspend fun deleteAllConfigsForProfile(profileId: Long)

    @Query("DELETE FROM scheduled_report_configs")
    suspend fun deleteAllConfigs()

    // Generated Reports History
    @Query("SELECT * FROM generated_productivity_reports WHERE profileId = :profileId ORDER BY generatedAt DESC, id DESC")
    fun getReportsForProfileFlow(profileId: Long): Flow<List<GeneratedProductivityReportEntity>>

    @Query("SELECT * FROM generated_productivity_reports WHERE profileId = :profileId ORDER BY generatedAt DESC, id DESC")
    suspend fun getReportsForProfileList(profileId: Long): List<GeneratedProductivityReportEntity>

    @Query("SELECT * FROM generated_productivity_reports ORDER BY generatedAt DESC")
    suspend fun getAllReportsList(): List<GeneratedProductivityReportEntity>

    @Query("SELECT * FROM generated_productivity_reports WHERE id = :reportId LIMIT 1")
    suspend fun getReportById(reportId: Long): GeneratedProductivityReportEntity?

    @Query("SELECT * FROM generated_productivity_reports WHERE profileId = :profileId AND frequency = :frequency AND periodKey = :periodKey LIMIT 1")
    suspend fun getReportByPeriod(profileId: Long, frequency: String, periodKey: String): GeneratedProductivityReportEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReportIfAbsent(report: GeneratedProductivityReportEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReports(reports: List<GeneratedProductivityReportEntity>)

    @Update
    suspend fun updateReport(report: GeneratedProductivityReportEntity)

    @Query("UPDATE generated_productivity_reports SET isRead = 1 WHERE id = :reportId")
    suspend fun markReportAsRead(reportId: Long)

    @Query("DELETE FROM generated_productivity_reports WHERE id = :reportId AND profileId = :profileId")
    suspend fun deleteReportForProfile(reportId: Long, profileId: Long): Int

    @Query("UPDATE generated_productivity_reports SET expiresAt = :expiresAt WHERE profileId = :profileId AND frequency = :frequency")
    suspend fun updateExpiryForFrequency(profileId: Long, frequency: String, expiresAt: Long?)

    @Query("""
        DELETE FROM generated_productivity_reports 
        WHERE profileId = :profileId 
          AND expiresAt IS NOT NULL 
          AND expiresAt <= :nowMs 
          AND (:excludeReportId IS NULL OR id != :excludeReportId)
    """)
    suspend fun deleteExpiredReportsForProfile(
        profileId: Long,
        nowMs: Long,
        excludeReportId: Long? = null
    ): Int

    @Query("DELETE FROM generated_productivity_reports WHERE profileId = :profileId")
    suspend fun deleteAllReportsForProfile(profileId: Long)

    @Query("DELETE FROM generated_productivity_reports")
    suspend fun deleteAllReports()
}
