package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.ObsessionCommitmentEntity
import com.example.data.local.entities.ObsessionMilestoneEntity
import com.example.data.local.entities.ObsessionProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ObsessionDao {
    // --- Profiles ---
    @Query("SELECT * FROM obsession_profiles WHERE profileId = :profileId ORDER BY isPrimary DESC, createdAt DESC")
    fun getProfilesForProfileFlow(profileId: Long): Flow<List<ObsessionProfileEntity>>

    @Query("SELECT * FROM obsession_profiles WHERE profileId = :profileId ORDER BY isPrimary DESC, createdAt DESC")
    suspend fun getProfilesForProfileList(profileId: Long): List<ObsessionProfileEntity>

    @Query("SELECT * FROM obsession_profiles ORDER BY id ASC")
    suspend fun getAllProfilesList(): List<ObsessionProfileEntity>

    @Query("SELECT * FROM obsession_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): ObsessionProfileEntity?

    @Query("SELECT * FROM obsession_profiles WHERE profileId = :profileId AND isPrimary = 1 LIMIT 1")
    fun getPrimaryObsessionFlow(profileId: Long): Flow<ObsessionProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ObsessionProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfiles(profiles: List<ObsessionProfileEntity>)

    @Update
    suspend fun updateProfile(profile: ObsessionProfileEntity)

    @Query("UPDATE obsession_profiles SET isPrimary = 0 WHERE profileId = :profileId")
    suspend fun clearPrimaryForProfile(profileId: Long)

    @Query("UPDATE obsession_profiles SET isPrimary = 1, updatedAt = :now WHERE id = :obsessionId AND profileId = :profileId")
    suspend fun markPrimary(profileId: Long, obsessionId: Long, now: Long)

    @Query("DELETE FROM obsession_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: Long)

    @Query("DELETE FROM obsession_profiles WHERE profileId = :profileId")
    suspend fun deleteAllProfilesForProfile(profileId: Long)

    @Query("DELETE FROM obsession_profiles")
    suspend fun clearAllProfiles()

    // --- Commitments (canonical Task / Habit links) ---
    @Query("SELECT * FROM obsession_commitments WHERE profileId = :profileId AND obsessionId = :obsessionId ORDER BY orderIndex ASC, id ASC")
    fun getCommitmentsForObsessionFlow(profileId: Long, obsessionId: Long): Flow<List<ObsessionCommitmentEntity>>

    @Query("SELECT * FROM obsession_commitments WHERE profileId = :profileId ORDER BY obsessionId ASC, orderIndex ASC")
    fun getAllCommitmentsForProfileFlow(profileId: Long): Flow<List<ObsessionCommitmentEntity>>

    @Query("SELECT * FROM obsession_commitments ORDER BY id ASC")
    suspend fun getAllCommitmentsList(): List<ObsessionCommitmentEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCommitment(commitment: ObsessionCommitmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommitments(commitments: List<ObsessionCommitmentEntity>)

    @Update
    suspend fun updateCommitment(commitment: ObsessionCommitmentEntity)

    @Query("DELETE FROM obsession_commitments WHERE id = :id")
    suspend fun deleteCommitmentById(id: Long)

    @Query("DELETE FROM obsession_commitments WHERE profileId = :profileId")
    suspend fun deleteAllCommitmentsForProfile(profileId: Long)

    @Query("DELETE FROM obsession_commitments")
    suspend fun clearAllCommitments()

    // --- Milestones ---
    @Query("SELECT * FROM obsession_milestones WHERE profileId = :profileId AND obsessionId = :obsessionId ORDER BY isCompleted ASC, orderIndex ASC, targetDateIso ASC")
    fun getMilestonesForObsessionFlow(profileId: Long, obsessionId: Long): Flow<List<ObsessionMilestoneEntity>>

    @Query("SELECT * FROM obsession_milestones WHERE profileId = :profileId ORDER BY targetDateIso ASC, orderIndex ASC")
    fun getAllMilestonesForProfileFlow(profileId: Long): Flow<List<ObsessionMilestoneEntity>>

    @Query("SELECT * FROM obsession_milestones ORDER BY id ASC")
    suspend fun getAllMilestonesList(): List<ObsessionMilestoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestone(milestone: ObsessionMilestoneEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestones(milestones: List<ObsessionMilestoneEntity>)

    @Update
    suspend fun updateMilestone(milestone: ObsessionMilestoneEntity)

    @Query("DELETE FROM obsession_milestones WHERE id = :id")
    suspend fun deleteMilestoneById(id: Long)

    @Query("DELETE FROM obsession_milestones WHERE profileId = :profileId")
    suspend fun deleteAllMilestonesForProfile(profileId: Long)

    @Query("DELETE FROM obsession_milestones")
    suspend fun clearAllMilestones()
}
