package com.gympro.app.data.repository

import com.gympro.app.data.local.dao.RecoveryEntryDao
import com.gympro.app.data.local.dao.SleepEntryDao
import com.gympro.app.data.local.dao.WorkoutHistoryDao
import com.gympro.app.data.local.entity.RecoveryEntryEntity
import com.gympro.app.data.local.entity.SleepEntryEntity
import com.gympro.app.domain.logic.SleepLogic
import com.gympro.app.domain.model.*
import com.gympro.app.domain.repository.RecoveryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

class RecoveryRepositoryImpl @Inject constructor(
    private val sleepDao: SleepEntryDao,
    private val recoveryDao: RecoveryEntryDao,
    private val historyDao: WorkoutHistoryDao
) : RecoveryRepository {

    override fun observeSleep(): Flow<List<SleepEntry>> = sleepDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun saveSleep(draft: SleepDraft, nowMillis: Long): SleepSaveResult {
        if (!SleepLogic.isValidDuration(draft.sleepStart, draft.sleepEnd)) return SleepSaveResult.INVALID_DURATION
        if (draft.sleepEnd > nowMillis + 60_000L) return SleepSaveResult.IN_FUTURE
        if (sleepDao.overlapCount(draft.sleepStart, draft.sleepEnd, draft.id) > 0) return SleepSaveResult.OVERLAP
        val entity = SleepEntryEntity(
            id = draft.id, sleepStart = draft.sleepStart, sleepEnd = draft.sleepEnd,
            quality = draft.quality?.coerceIn(1, 5), note = draft.note?.trim()?.ifEmpty { null }
        )
        if (draft.id == 0L) sleepDao.insert(entity) else sleepDao.update(entity)
        return SleepSaveResult.SAVED
    }

    override suspend fun deleteSleep(id: Long) = sleepDao.deleteById(id)

    override fun observeRecovery(limit: Int): Flow<List<RecoveryEntry>> = recoveryDao.observeRecent(limit).map { l -> l.map { it.toDomain() } }

    /** One check-in per day: saving again on the same day edits it instead of adding a second row. */
    override suspend fun saveRecovery(draft: RecoveryDraft) {
        val existing = recoveryDao.getByDay(draft.epochDay)
        val entity = RecoveryEntryEntity(
            id = existing?.id ?: 0, epochDay = draft.epochDay, soreness = draft.soreness.coerceIn(1, 5),
            energy = draft.energy.coerceIn(1, 5), recovery = draft.recovery.coerceIn(1, 5),
            note = draft.note?.trim()?.ifEmpty { null }, updatedAt = System.currentTimeMillis()
        )
        if (existing == null) recoveryDao.insert(entity) else recoveryDao.update(entity)
    }

    override suspend fun deleteRecovery(id: Long) = recoveryDao.deleteById(id)

    override fun observeWorkoutDays(): Flow<Set<Long>> = historyDao.observeAll().map { list ->
        val zone = ZoneId.systemDefault()
        list.map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().toEpochDay() }.toSet()
    }
}
