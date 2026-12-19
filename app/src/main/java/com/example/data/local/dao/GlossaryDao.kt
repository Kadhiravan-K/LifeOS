package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entities.GlossaryItemEntity
import com.example.data.local.entities.GlossaryLearningAssociationEntity
import com.example.data.local.entities.GlossaryPackEntity
import com.example.data.local.entities.GlossaryUserDataEntity
import com.example.data.local.entities.LearningCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GlossaryDao {

    // --- Packs ---

    @Query("SELECT * FROM glossary_packs ORDER BY installedAt DESC")
    fun getAllPacksFlow(): Flow<List<GlossaryPackEntity>>

    @Query("SELECT * FROM glossary_packs ORDER BY installedAt DESC")
    suspend fun getAllPacksList(): List<GlossaryPackEntity>

    @Query("SELECT * FROM glossary_packs WHERE id = :id LIMIT 1")
    suspend fun getPackById(id: String): GlossaryPackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPack(pack: GlossaryPackEntity): Long

    @Query("DELETE FROM glossary_packs WHERE id = :id")
    suspend fun deletePack(id: String)

    // --- Items ---

    @Query("SELECT * FROM glossary_items ORDER BY term ASC")
    fun getAllItemsFlow(): Flow<List<GlossaryItemEntity>>

    @Query("SELECT * FROM glossary_items ORDER BY term ASC")
    suspend fun getAllItemsList(): List<GlossaryItemEntity>

    @Query("SELECT * FROM glossary_items WHERE packId = :packId ORDER BY term ASC")
    fun getItemsForPackFlow(packId: String): Flow<List<GlossaryItemEntity>>

    @Query("SELECT * FROM glossary_items WHERE packId = :packId ORDER BY term ASC")
    suspend fun getItemsForPackList(packId: String): List<GlossaryItemEntity>

    @Query("SELECT * FROM glossary_items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: Long): GlossaryItemEntity?

    @Query("""
        SELECT * FROM glossary_items 
        WHERE term LIKE '%' || :query || '%' 
           OR definition LIKE '%' || :query || '%' 
           OR category LIKE '%' || :query || '%'
           OR tagsJson LIKE '%' || :query || '%'
        ORDER BY term ASC
    """)
    fun searchItemsFlow(query: String): Flow<List<GlossaryItemEntity>>

    @Query("SELECT * FROM glossary_items WHERE category = :category ORDER BY term ASC")
    fun getItemsByCategoryFlow(category: String): Flow<List<GlossaryItemEntity>>

    @Query("SELECT * FROM glossary_items WHERE isBookmarked = 1 ORDER BY term ASC")
    fun getBookmarkedItemsFlow(): Flow<List<GlossaryItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: GlossaryItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<GlossaryItemEntity>)

    @Update
    suspend fun updateItem(item: GlossaryItemEntity)

    @Query("UPDATE glossary_items SET isBookmarked = :isBookmarked WHERE id = :id")
    suspend fun toggleBookmark(id: Long, isBookmarked: Boolean)

    @Query("DELETE FROM glossary_items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("DELETE FROM glossary_items WHERE packId = :packId")
    suspend fun deleteItemsForPack(packId: String)

    @Transaction
    suspend fun installPackTransaction(pack: GlossaryPackEntity, items: List<GlossaryItemEntity>) {
        insertPack(pack)
        deleteItemsForPack(pack.id)
        insertItems(items)
    }

    // --- Profile-Isolated User Data (Bookmarks & Personal Notes) (#2, #8) ---

    @Query("SELECT * FROM glossary_user_data WHERE profileId = :profileId")
    fun getUserDataForProfileFlow(profileId: Long): Flow<List<GlossaryUserDataEntity>>

    @Query("SELECT * FROM glossary_user_data WHERE profileId = :profileId")
    suspend fun getUserDataForProfileList(profileId: Long): List<GlossaryUserDataEntity>

    @Query("SELECT * FROM glossary_user_data WHERE profileId = :profileId AND termId = :termId LIMIT 1")
    suspend fun getUserData(profileId: Long, termId: Long): GlossaryUserDataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateUserData(userData: GlossaryUserDataEntity): Long

    @Query("""
        INSERT INTO glossary_user_data (
            profileId, termId, isBookmarked, personalNote, lastViewedAt, updatedAt,
            isPurchased, purchasedAt, learningStatus, studyGoal, practiceCount, lastPracticedAt
        )
        VALUES (:profileId, :termId, :isBookmarked, '', 0, :now, 0, 0, 'NOT_STARTED', '', 0, 0)
        ON CONFLICT(profileId, termId) DO UPDATE SET
            isBookmarked = :isBookmarked,
            updatedAt = :now
    """)
    suspend fun setBookmark(profileId: Long, termId: Long, isBookmarked: Boolean, now: Long = System.currentTimeMillis())

    @Query("""
        INSERT INTO glossary_user_data (
            profileId, termId, isBookmarked, personalNote, lastViewedAt, updatedAt,
            isPurchased, purchasedAt, learningStatus, studyGoal, practiceCount, lastPracticedAt
        )
        VALUES (:profileId, :termId, 0, :note, 0, :now, 0, 0, 'NOT_STARTED', '', 0, 0)
        ON CONFLICT(profileId, termId) DO UPDATE SET
            personalNote = :note,
            updatedAt = :now
    """)
    suspend fun setPersonalNote(profileId: Long, termId: Long, note: String, now: Long = System.currentTimeMillis())

    @Query("""
        INSERT INTO glossary_user_data (
            profileId, termId, isBookmarked, personalNote, lastViewedAt, updatedAt,
            isPurchased, purchasedAt, learningStatus, studyGoal, practiceCount, lastPracticedAt
        )
        VALUES (:profileId, :termId, 0, '', :now, :now, 0, 0, 'NOT_STARTED', '', 0, 0)
        ON CONFLICT(profileId, termId) DO UPDATE SET
            lastViewedAt = :now,
            updatedAt = :now
    """)
    suspend fun recordTermView(profileId: Long, termId: Long, now: Long = System.currentTimeMillis())

    @Query("SELECT * FROM glossary_user_data")
    suspend fun getAllUserDataList(): List<GlossaryUserDataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserDataList(list: List<GlossaryUserDataEntity>)

    @Query("DELETE FROM glossary_user_data WHERE profileId = :profileId")
    suspend fun deleteUserDataForProfile(profileId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPacks(packs: List<GlossaryPackEntity>)

    @Query("DELETE FROM glossary_user_data")
    suspend fun clearAllUserData(): Int

    @Query("DELETE FROM glossary_items")
    suspend fun clearAllItems(): Int

    @Query("DELETE FROM glossary_packs")
    suspend fun clearAllPacks(): Int

    // --- Independent Purchase & Learning Planner State (Issue 11) ---

    @Query("""
        INSERT INTO glossary_user_data (
            profileId, termId, isBookmarked, personalNote, lastViewedAt, updatedAt,
            isPurchased, purchasedAt, learningStatus, studyGoal, practiceCount, lastPracticedAt
        )
        VALUES (:profileId, :termId, 0, '', 0, :now, :isPurchased, :purchasedAt, 'NOT_STARTED', '', 0, 0)
        ON CONFLICT(profileId, termId) DO UPDATE SET
            isPurchased = :isPurchased,
            purchasedAt = CASE WHEN :isPurchased = 1 THEN :purchasedAt ELSE purchasedAt END,
            updatedAt = :now
    """)
    suspend fun setPurchased(
        profileId: Long,
        termId: Long,
        isPurchased: Boolean,
        purchasedAt: Long = System.currentTimeMillis(),
        now: Long = System.currentTimeMillis()
    )

    @Query("""
        INSERT INTO glossary_user_data (
            profileId, termId, isBookmarked, personalNote, lastViewedAt, updatedAt,
            isPurchased, purchasedAt, learningStatus, studyGoal, practiceCount, lastPracticedAt
        )
        VALUES (:profileId, :termId, 0, '', 0, :now, 0, 0, :learningStatus, '', 0, 0)
        ON CONFLICT(profileId, termId) DO UPDATE SET
            learningStatus = :learningStatus,
            updatedAt = :now
    """)
    suspend fun setLearningStatus(
        profileId: Long,
        termId: Long,
        learningStatus: String,
        now: Long = System.currentTimeMillis()
    )

    @Query("""
        INSERT INTO glossary_user_data (
            profileId, termId, isBookmarked, personalNote, lastViewedAt, updatedAt,
            isPurchased, purchasedAt, learningStatus, studyGoal, practiceCount, lastPracticedAt
        )
        VALUES (:profileId, :termId, 0, '', 0, :now, 0, 0, 'NOT_STARTED', :studyGoal, 0, 0)
        ON CONFLICT(profileId, termId) DO UPDATE SET
            studyGoal = :studyGoal,
            updatedAt = :now
    """)
    suspend fun setStudyGoal(
        profileId: Long,
        termId: Long,
        studyGoal: String,
        now: Long = System.currentTimeMillis()
    )

    @Query("""
        INSERT INTO glossary_user_data (
            profileId, termId, isBookmarked, personalNote, lastViewedAt, updatedAt,
            isPurchased, purchasedAt, learningStatus, studyGoal, practiceCount, lastPracticedAt
        )
        VALUES (:profileId, :termId, 0, '', 0, :now, 0, 0, 'IN_PROGRESS', '', 1, :now)
        ON CONFLICT(profileId, termId) DO UPDATE SET
            practiceCount = practiceCount + 1,
            lastPracticedAt = :now,
            learningStatus = CASE WHEN learningStatus = 'NOT_STARTED' THEN 'IN_PROGRESS' ELSE learningStatus END,
            updatedAt = :now
    """)
    suspend fun recordPracticeSession(
        profileId: Long,
        termId: Long,
        now: Long = System.currentTimeMillis()
    )

    // --- Learning Categories ---

    @Query("SELECT * FROM learning_categories WHERE profileId = :profileId ORDER BY isBuiltIn DESC, name ASC")
    fun getLearningCategoriesForProfileFlow(profileId: Long): Flow<List<LearningCategoryEntity>>

    @Query("SELECT * FROM learning_categories WHERE profileId = :profileId ORDER BY isBuiltIn DESC, name ASC")
    suspend fun getLearningCategoriesForProfileList(profileId: Long): List<LearningCategoryEntity>

    @Query("SELECT * FROM learning_categories WHERE profileId = :profileId AND normalizedKey = :normalizedKey LIMIT 1")
    suspend fun getLearningCategoryByKey(profileId: Long, normalizedKey: String): LearningCategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLearningCategory(category: LearningCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLearningCategories(categories: List<LearningCategoryEntity>): List<Long>

    @Query("DELETE FROM learning_categories WHERE profileId = :profileId")
    suspend fun deleteLearningCategoriesForProfile(profileId: Long): Int

    @Query("SELECT * FROM learning_categories")
    suspend fun getAllLearningCategoriesList(): List<LearningCategoryEntity>

    @Query("DELETE FROM learning_categories")
    suspend fun clearAllLearningCategories(): Int

    // --- Glossary <-> Learning Category Associations ---

    @Query("SELECT * FROM glossary_learning_associations WHERE profileId = :profileId ORDER BY createdAt ASC")
    fun getAssociationsForProfileFlow(profileId: Long): Flow<List<GlossaryLearningAssociationEntity>>

    @Query("SELECT * FROM glossary_learning_associations WHERE profileId = :profileId ORDER BY createdAt ASC")
    suspend fun getAssociationsForProfileList(profileId: Long): List<GlossaryLearningAssociationEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssociation(association: GlossaryLearningAssociationEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssociations(associations: List<GlossaryLearningAssociationEntity>): List<Long>

    @Query("DELETE FROM glossary_learning_associations WHERE profileId = :profileId AND termId = :termId AND categoryId = :categoryId")
    suspend fun removeAssociation(profileId: Long, termId: Long, categoryId: Long): Int

    @Query("DELETE FROM glossary_learning_associations WHERE profileId = :profileId")
    suspend fun deleteAssociationsForProfile(profileId: Long): Int

    @Query("SELECT * FROM glossary_learning_associations")
    suspend fun getAllAssociationsList(): List<GlossaryLearningAssociationEntity>

    @Query("DELETE FROM glossary_learning_associations")
    suspend fun clearAllAssociations(): Int
}
