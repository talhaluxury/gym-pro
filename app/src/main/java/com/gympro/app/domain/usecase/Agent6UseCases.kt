package com.gympro.app.domain.usecase

import com.gympro.app.domain.logic.RecoveryAdvice
import com.gympro.app.domain.logic.RecoveryLogic
import com.gympro.app.domain.logic.SleepLogic
import com.gympro.app.domain.logic.SleepSummary
import com.gympro.app.domain.logic.TrainingLoad
import com.gympro.app.domain.model.*
import com.gympro.app.domain.repository.CalendarRepository
import com.gympro.app.domain.repository.MediaRepository
import com.gympro.app.domain.repository.RecoveryRepository
import com.gympro.app.domain.repository.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

// ---------------------------------------------------------------- videos

class ObserveVideoLibraryUseCase @Inject constructor(private val repo: MediaRepository) { operator fun invoke() = repo.observeLibrary() }
class ObserveVideoUseCase @Inject constructor(private val repo: MediaRepository) { operator fun invoke(id: Long) = repo.observeVideo(id) }
class ObserveExerciseVideosUseCase @Inject constructor(private val repo: MediaRepository) { operator fun invoke(exerciseId: Long) = repo.observeForExercise(exerciseId) }
class ObserveExerciseIdsWithVideoUseCase @Inject constructor(private val repo: MediaRepository) { operator fun invoke() = repo.observeExerciseIdsWithVideo() }
class ToggleFavoriteVideoUseCase @Inject constructor(private val repo: MediaRepository) { suspend operator fun invoke(id: Long, favorite: Boolean) = repo.setFavorite(id, favorite) }
class RecordVideoWatchUseCase @Inject constructor(private val repo: MediaRepository) { suspend operator fun invoke(id: Long, positionMs: Long) = repo.recordWatch(id, positionMs) }
class GetResumePositionUseCase @Inject constructor(private val repo: MediaRepository) { suspend operator fun invoke(id: Long) = repo.resumePosition(id) }
class SaveUserVideoUseCase @Inject constructor(private val repo: MediaRepository) {
    suspend operator fun invoke(exerciseId: Long, url: String, title: String?, thumbnail: String?) = repo.saveUserVideo(exerciseId, url, title, thumbnail)
}
class RemoveUserVideoUseCase @Inject constructor(private val repo: MediaRepository) { suspend operator fun invoke(id: Long) = repo.removeUserVideo(id) }

class VideoDownloadUseCase @Inject constructor(private val repo: MediaRepository) {
    suspend fun probeQualities(id: Long) = repo.probeQualities(id)
    suspend fun start(id: Long, qualityHeight: Int?) = repo.startDownload(id, qualityHeight)
    suspend fun pause(id: Long) = repo.pauseDownload(id)
    suspend fun resume(id: Long) = repo.resumeDownload(id)
    suspend fun remove(id: Long) = repo.removeDownload(id)
    suspend fun storage() = repo.storageInfo()
}

// ---------------------------------------------------------------- reminders

class ObserveRemindersUseCase @Inject constructor(private val repo: ReminderRepository) { operator fun invoke() = repo.observeAll() }
class SaveReminderUseCase @Inject constructor(private val repo: ReminderRepository) { suspend operator fun invoke(d: ReminderDraft) = repo.save(d) }
class SetReminderEnabledUseCase @Inject constructor(private val repo: ReminderRepository) { suspend operator fun invoke(id: Long, enabled: Boolean) = repo.setEnabled(id, enabled) }
class DeleteReminderUseCase @Inject constructor(private val repo: ReminderRepository) { suspend operator fun invoke(id: Long) = repo.delete(id) }

// ---------------------------------------------------------------- calendar

class ObserveRestDaysUseCase @Inject constructor(private val repo: CalendarRepository) {
    operator fun invoke(from: Long, to: Long) = repo.observeRestDays(from, to)
}
class MarkRestDayUseCase @Inject constructor(private val repo: CalendarRepository) { suspend operator fun invoke(day: Long, note: String? = null) = repo.markRestDay(day, note) }
class ClearRestDayUseCase @Inject constructor(private val repo: CalendarRepository) { suspend operator fun invoke(day: Long) = repo.clearRestDay(day) }
class ScheduleWorkoutWithReminderUseCase @Inject constructor(private val repo: CalendarRepository) {
    suspend operator fun invoke(planId: Long, dayIndex: Int, epochDay: Long, reminderMinutes: Int?, note: String?) =
        repo.scheduleWorkout(planId, dayIndex, epochDay, reminderMinutes, note)
}
class UpdateScheduledWorkoutUseCase @Inject constructor(private val repo: CalendarRepository) {
    suspend operator fun invoke(id: Long, planId: Long, dayIndex: Int, epochDay: Long, reminderMinutes: Int?, note: String?) =
        repo.updateScheduled(id, planId, dayIndex, epochDay, reminderMinutes, note)
}
class DeleteScheduledWorkoutUseCase @Inject constructor(private val repo: CalendarRepository) { suspend operator fun invoke(id: Long) = repo.deleteScheduled(id) }

// ---------------------------------------------------------------- sleep + recovery

class ObserveSleepUseCase @Inject constructor(private val repo: RecoveryRepository) {
    operator fun invoke(): Flow<SleepSummaryWithEntries> = repo.observeSleep().let { flow ->
        combine(flow, flowOf(Unit)) { entries, _ ->
            val zone = ZoneId.systemDefault()
            SleepSummaryWithEntries(entries, SleepLogic.summarize(entries, LocalDate.now(zone), 7, zone))
        }
    }
}

data class SleepSummaryWithEntries(val entries: List<SleepEntry>, val summary: SleepSummary)

class SaveSleepUseCase @Inject constructor(private val repo: RecoveryRepository) {
    /** [wakeDate] + clock times -> real timestamps (a bedtime later than the wake time means the evening before). */
    suspend operator fun invoke(id: Long, wakeDate: LocalDate, bedMinutes: Int, wakeMinutes: Int, quality: Int?, note: String?): SleepSaveResult {
        val (start, end) = SleepLogic.resolve(wakeDate, bedMinutes, wakeMinutes, ZoneId.systemDefault())
        return repo.saveSleep(SleepDraft(id, start, end, quality, note), System.currentTimeMillis())
    }
}
class DeleteSleepUseCase @Inject constructor(private val repo: RecoveryRepository) { suspend operator fun invoke(id: Long) = repo.deleteSleep(id) }
class SaveRecoveryUseCase @Inject constructor(private val repo: RecoveryRepository) { suspend operator fun invoke(d: RecoveryDraft) = repo.saveRecovery(d) }
class DeleteRecoveryUseCase @Inject constructor(private val repo: RecoveryRepository) { suspend operator fun invoke(id: Long) = repo.deleteRecovery(id) }

data class RecoveryDashboard(
    val today: RecoveryEntry?,
    val recent: List<RecoveryEntry>,
    val load: TrainingLoad,
    val sleep: SleepSummary,
    val advice: List<RecoveryAdvice>,
    val upcomingRestDays: List<Long>,
    val todayIsRestDay: Boolean
)

/** Everything on the recovery screen, derived from the user's own records (nothing is measured or diagnosed). */
class ObserveRecoveryDashboardUseCase @Inject constructor(
    private val recovery: RecoveryRepository,
    private val calendar: CalendarRepository
) {
    operator fun invoke(): Flow<RecoveryDashboard> {
        val today = LocalDate.now()
        return combine(
            recovery.observeRecovery(14), recovery.observeSleep(), recovery.observeWorkoutDays(),
            calendar.observeUpcomingRestDays(today.toEpochDay(), 7)
        ) { checkIns, sleepEntries, workoutDays, restDays ->
            val zone = ZoneId.systemDefault()
            val sleep = SleepLogic.summarize(sleepEntries, today, 7, zone)
            val load = RecoveryLogic.trainingLoad(workoutDays, today)
            val latest = checkIns.firstOrNull()
            RecoveryDashboard(
                today = checkIns.firstOrNull { it.epochDay == today.toEpochDay() },
                recent = checkIns,
                load = load,
                sleep = sleep,
                advice = RecoveryLogic.advice(load, latest?.soreness, latest?.energy, sleep.averageMinutes),
                upcomingRestDays = restDays,
                todayIsRestDay = today.toEpochDay() in restDays
            )
        }
    }
}
