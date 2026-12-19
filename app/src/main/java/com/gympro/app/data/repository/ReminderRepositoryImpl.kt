package com.gympro.app.data.repository

import com.gympro.app.data.local.dao.ReminderDao
import com.gympro.app.data.local.entity.ReminderEntity
import com.gympro.app.data.reminder.ReminderScheduler
import com.gympro.app.domain.logic.ReminderLogic
import com.gympro.app.domain.model.*
import com.gympro.app.domain.repository.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ReminderRepositoryImpl @Inject constructor(
    private val dao: ReminderDao,
    private val scheduler: ReminderScheduler
) : ReminderRepository {

    override fun observeAll(): Flow<List<Reminder>> = dao.observeAll().map { list -> list.map { it.toDomain() } }
    override suspend fun get(id: Long): Reminder? = dao.getById(id)?.toDomain()

    override suspend fun save(draft: ReminderDraft): ReminderValidation {
        val check = ReminderLogic.validate(draft)
        if (check != ReminderValidation.OK) return check
        val entity = ReminderEntity(
            id = draft.id, title = draft.title.trim(), type = draft.kind.name, hour = draft.hour, minute = draft.minute,
            daysMask = draft.daysMask and Days.ALL, isEnabled = draft.isEnabled,
            intervalHours = if (draft.kind == ReminderKind.WATER) draft.intervalHours else 0, endHour = draft.endHour
        )
        val id = if (draft.id == 0L) dao.insert(entity) else { dao.update(entity); draft.id }
        scheduler.schedule(entity.copy(id = id))
        return ReminderValidation.OK
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        val current = dao.getById(id) ?: return
        val updated = current.copy(isEnabled = enabled)
        dao.update(updated)
        scheduler.schedule(updated)
    }

    override suspend fun delete(id: Long) {
        scheduler.cancel(id)
        dao.deleteById(id)
    }
}
