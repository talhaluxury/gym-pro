package com.gympro.app.data.repository

import com.gympro.app.data.local.dao.MediaLibraryRow
import com.gympro.app.data.local.entity.RecoveryEntryEntity
import com.gympro.app.data.local.entity.ReminderEntity
import com.gympro.app.data.local.entity.SleepEntryEntity
import com.gympro.app.domain.model.*

fun MediaLibraryRow.toDomain() = VideoItem(
    mediaId = mediaId, exerciseId = exerciseId, mediaKey = mediaKey, title = title, videoUrl = videoUrl, thumbnailUrl = thumbnailUrl,
    durationMs = durationMs, source = if (sourceType == "USER") VideoSource.USER else VideoSource.CATALOG,
    exerciseName = exerciseName, exerciseNameUr = exerciseNameUr, muscleGroup = muscleGroup, difficulty = difficulty, equipment = equipment,
    downloadState = DownloadState.from(dlState), bytesDownloaded = dlBytes ?: 0L, totalBytes = dlTotal ?: -1L,
    downloadPercent = dlPercent ?: 0f, qualityHeight = dlQuality, failure = DownloadFailure.from(dlFailure),
    isFavorite = isFavorite, lastWatchedAt = lastWatchedAt
)

fun ReminderEntity.toDomain() = Reminder(
    id = id, kind = ReminderKind.from(type), title = title, hour = hour, minute = minute, daysMask = daysMask,
    isEnabled = isEnabled, intervalHours = intervalHours, endHour = endHour
)

fun SleepEntryEntity.toDomain() = SleepEntry(id = id, sleepStart = sleepStart, sleepEnd = sleepEnd, quality = quality, note = note)

fun RecoveryEntryEntity.toDomain() = RecoveryEntry(id = id, epochDay = epochDay, soreness = soreness, energy = energy, recovery = recovery, note = note)
