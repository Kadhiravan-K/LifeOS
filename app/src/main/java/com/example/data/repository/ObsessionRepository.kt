package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.entities.ObsessionCommitmentEntity
import com.example.data.local.entities.ObsessionMilestoneEntity
import com.example.data.local.entities.ObsessionProfileEntity
import com.example.data.local.entities.XpEventEntity
import com.example.domain.obsession.ObsessionEngine
import com.example.domain.obsession.ObsessionStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Profile-isolated repository for LifeOS Obsession Mode.
 * Uses Room transactions for primary-objective switches, pause/resume day accounting,
 * and idempotent milestone/challenge XP awards.
 */
class ObsessionRepository(
    private val database: AppDatabase
) {
    private val dao = database.obsessionDao()

    fun getProfilesFlow(profileId: Long): Flow<List<ObsessionProfileEntity>> =
        dao.getProfilesForProfileFlow(profileId)

    fun getPrimaryProfileFlow(profileId: Long): Flow<ObsessionProfileEntity?> =
        dao.getPrimaryObsessionFlow(profileId)

    fun getCommitmentsFlow(profileId: Long, obsessionId: Long): Flow<List<ObsessionCommitmentEntity>> =
        dao.getCommitmentsForObsessionFlow(profileId, obsessionId)

    fun getAllCommitmentsFlow(profileId: Long): Flow<List<ObsessionCommitmentEntity>> =
        dao.getAllCommitmentsForProfileFlow(profileId)

    fun getMilestonesFlow(profileId: Long, obsessionId: Long): Flow<List<ObsessionMilestoneEntity>> =
        dao.getMilestonesForObsessionFlow(profileId, obsessionId)

    fun getAllMilestonesFlow(profileId: Long): Flow<List<ObsessionMilestoneEntity>> =
        dao.getAllMilestonesForProfileFlow(profileId)

    suspend fun saveProfile(profile: ObsessionProfileEntity): Long = database.withTransaction {
        val now = System.currentTimeMillis()
        val effectiveDuration = (profile.durationDays + profile.totalPausedDays).coerceAtLeast(1)
        val normalizedTarget = ObsessionEngine.calculateTargetDateIso(profile.startDateIso, effectiveDuration)
        val existingList = dao.getProfilesForProfileList(profile.profileId)
        val shouldBePrimary = profile.isPrimary || existingList.isEmpty()

        if (shouldBePrimary) {
            dao.clearPrimaryForProfile(profile.profileId)
        }
        val toSave = profile.copy(
            targetDateIso = normalizedTarget,
            isPrimary = shouldBePrimary,
            updatedAt = now
        )
        if (toSave.id == 0L) {
            dao.insertProfile(toSave)
        } else {
            dao.updateProfile(toSave)
            toSave.id
        }
    }

    suspend fun setPrimary(profileId: Long, obsessionId: Long) = database.withTransaction {
        dao.clearPrimaryForProfile(profileId)
        dao.markPrimary(profileId, obsessionId, System.currentTimeMillis())
    }

    suspend fun pauseObsession(obsessionId: Long) = database.withTransaction {
        val existing = dao.getProfileById(obsessionId) ?: return@withTransaction
        if (existing.status == ObsessionStatus.PAUSED.name) return@withTransaction
        val now = System.currentTimeMillis()
        dao.updateProfile(
            existing.copy(
                status = ObsessionStatus.PAUSED.name,
                pausedAtEpochMs = now,
                updatedAt = now
            )
        )
    }

    suspend fun resumeObsession(obsessionId: Long) = database.withTransaction {
        val existing = dao.getProfileById(obsessionId) ?: return@withTransaction
        if (existing.status != ObsessionStatus.PAUSED.name) return@withTransaction
        val now = System.currentTimeMillis()
        val pausedDays = existing.pausedAtEpochMs?.let { pausedAt ->
            val pDate = Instant.ofEpochMilli(pausedAt).atZone(ZoneId.systemDefault()).toLocalDate()
            val today = LocalDate.now()
            ChronoUnit.DAYS.between(pDate, today).toInt().coerceAtLeast(0)
        } ?: 0
        dao.updateProfile(
            existing.copy(
                status = ObsessionStatus.ACTIVE.name,
                pausedAtEpochMs = null,
                totalPausedDays = existing.totalPausedDays + pausedDays,
                updatedAt = now
            )
        )
    }

    suspend fun completeObsession(obsessionId: Long, rewardXp: Int = 100): Boolean = database.withTransaction {
        val existing = dao.getProfileById(obsessionId) ?: return@withTransaction false
        val now = System.currentTimeMillis()
        dao.updateProfile(
            existing.copy(
                status = ObsessionStatus.COMPLETED.name,
                completedAtEpochMs = now,
                pausedAtEpochMs = null,
                updatedAt = now
            )
        )
        awardXpIdempotent(
            profileId = existing.profileId,
            eventKey = "OBSESSION_COMPLETE:${existing.profileId}:$obsessionId",
            xpDelta = rewardXp,
            coinsDelta = 25,
            sourceType = "OBSESSION_COMPLETE"
        )
    }

    suspend fun archiveObsession(obsessionId: Long) = database.withTransaction {
        val existing = dao.getProfileById(obsessionId) ?: return@withTransaction
        dao.updateProfile(
            existing.copy(
                status = ObsessionStatus.ARCHIVED.name,
                isPrimary = false,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteObsession(obsessionId: Long) = database.withTransaction {
        database.focusDao().clearObsessionReference(obsessionId)
        dao.deleteProfileById(obsessionId)
    }

    // --- Commitments (canonical Task / Habit links) ---
    suspend fun linkCommitment(
        profileId: Long,
        obsessionId: Long,
        entityType: String, // "TASK" or "HABIT"
        linkedEntityId: Long,
        isNonNegotiable: Boolean = true,
        scheduleType: String = "DAILY",
        scheduleDaysCsv: String = ""
    ): Long {
        return dao.insertCommitment(
            ObsessionCommitmentEntity(
                profileId = profileId,
                obsessionId = obsessionId,
                entityType = entityType.uppercase(),
                linkedEntityId = linkedEntityId,
                isNonNegotiable = isNonNegotiable,
                scheduleType = scheduleType.uppercase(),
                scheduleDaysCsv = scheduleDaysCsv
            )
        )
    }

    suspend fun unlinkCommitment(commitmentId: Long) = dao.deleteCommitmentById(commitmentId)

    // --- Milestones ---
    suspend fun saveMilestone(milestone: ObsessionMilestoneEntity): Long {
        val now = System.currentTimeMillis()
        return if (milestone.id == 0L) {
            dao.insertMilestone(milestone.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updateMilestone(milestone.copy(updatedAt = now))
            milestone.id
        }
    }

    suspend fun toggleMilestoneCompleted(milestone: ObsessionMilestoneEntity, rewardXp: Int = 25): Boolean =
        database.withTransaction {
            val nowCompleted = !milestone.isCompleted
            val now = System.currentTimeMillis()
            dao.updateMilestone(
                milestone.copy(
                    isCompleted = nowCompleted,
                    completedAtEpochMs = if (nowCompleted) now else null,
                    updatedAt = now
                )
            )
            if (nowCompleted) {
                awardXpIdempotent(
                    profileId = milestone.profileId,
                    eventKey = "OBSESSION_MILESTONE:${milestone.profileId}:${milestone.id}",
                    xpDelta = rewardXp,
                    coinsDelta = 10,
                    sourceType = "OBSESSION_MILESTONE"
                )
            } else {
                false
            }
        }

    suspend fun deleteMilestone(milestoneId: Long) = dao.deleteMilestoneById(milestoneId)

    /**
     * Strictly idempotent XP/coin award using existing [XpEventEntity] table.
     * Prevents duplicate rewards on repeated callbacks or retries.
     */
    private suspend fun awardXpIdempotent(
        profileId: Long,
        eventKey: String,
        xpDelta: Int,
        coinsDelta: Int,
        sourceType: String
    ): Boolean {
        if (xpDelta <= 0 && coinsDelta <= 0) return false
        val gamDao = database.gamificationDao()
        if (gamDao.getXpEvent(eventKey) != null) return false
        val inserted = gamDao.insertXpEvent(
            XpEventEntity(
                eventKey = eventKey,
                xpAwarded = xpDelta.coerceAtLeast(0),
                coinsAwarded = coinsDelta.coerceAtLeast(0),
                description = sourceType
            )
        )
        if (inserted == -1L) return false
        val profile = gamDao.getProfile(profileId) ?: return true
        gamDao.insertOrUpdateProfile(
            profile.copy(
                currentXp = (profile.currentXp + xpDelta).coerceAtLeast(0),
                currentCoins = (profile.currentCoins + coinsDelta).coerceAtLeast(0),
                updatedAt = System.currentTimeMillis()
            )
        )
        return true
    }
}
