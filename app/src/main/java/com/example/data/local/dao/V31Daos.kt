package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.CustomChallengeEntity
import com.example.data.local.entities.RecordBreakerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomChallengeDao {
    @Query("SELECT * FROM custom_challenges WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun getChallengesForProfileFlow(profileId: Long): Flow<List<CustomChallengeEntity>>

    @Query("SELECT * FROM custom_challenges ORDER BY id ASC")
    suspend fun getAllChallengesList(): List<CustomChallengeEntity>

    @Query("SELECT * FROM custom_challenges WHERE id = :id LIMIT 1")
    suspend fun getChallengeById(id: Long): CustomChallengeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChallenge(challenge: CustomChallengeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChallenges(list: List<CustomChallengeEntity>)

    @Update
    suspend fun updateChallenge(challenge: CustomChallengeEntity)

    @Query("DELETE FROM custom_challenges WHERE id = :id")
    suspend fun deleteChallengeById(id: Long)

    @Query("DELETE FROM custom_challenges WHERE profileId = :profileId")
    suspend fun deleteAllForProfile(profileId: Long)

    @Query("DELETE FROM custom_challenges")
    suspend fun clearAll()
}

@Dao
interface RecordBreakerDao {
    @Query("SELECT * FROM record_breakers WHERE profileId = :profileId ORDER BY updatedAt DESC")
    fun getRecordsForProfileFlow(profileId: Long): Flow<List<RecordBreakerEntity>>

    @Query("SELECT * FROM record_breakers ORDER BY id ASC")
    suspend fun getAllRecordsList(): List<RecordBreakerEntity>

    @Query("SELECT * FROM record_breakers WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: Long): RecordBreakerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: RecordBreakerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(list: List<RecordBreakerEntity>)

    @Update
    suspend fun updateRecord(record: RecordBreakerEntity)

    @Query("DELETE FROM record_breakers WHERE id = :id")
    suspend fun deleteRecordById(id: Long)

    @Query("DELETE FROM record_breakers WHERE profileId = :profileId")
    suspend fun deleteAllForProfile(profileId: Long)

    @Query("DELETE FROM record_breakers")
    suspend fun clearAll()
}
