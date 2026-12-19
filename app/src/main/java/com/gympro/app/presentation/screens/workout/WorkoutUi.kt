package com.gympro.app.presentation.screens.workout

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gympro.app.R
import com.gympro.app.domain.model.ExperienceLevel
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.FitnessGoal
import com.gympro.app.domain.model.TrackingType
import com.gympro.app.presentation.screens.MuscleGroup
import com.gympro.app.presentation.screens.experienceLabel
import com.gympro.app.presentation.screens.goalLabel
import com.gympro.app.presentation.theme.GymColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

// ------------------------------------------------------------------ locale-aware text

@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales.get(0)

@Composable
fun Exercise.displayName(): String {
    val urdu = currentLocale().language == "ur"
    return nameUr?.takeIf { urdu && it.isNotBlank() } ?: name
}

/** The name in the other language, shown as a subtitle when it exists. */
@Composable
fun Exercise.alternateName(): String? {
    val urdu = currentLocale().language == "ur"
    return if (urdu) name else nameUr?.takeIf { it.isNotBlank() }
}

@Composable
fun muscleLabel(key: String): String = MuscleGroup.fromKey(key)?.let { stringResource(it.labelRes) } ?: key

@Composable
fun difficultyLabel(difficulty: String): String =
    stringResource(experienceLabel(ExperienceLevel.from(difficulty) ?: ExperienceLevel.BEGINNER))

@Composable
fun goalText(goal: String?): String? = FitnessGoal.from(goal)?.let { stringResource(goalLabel(it)) }

@Composable
fun weekdayName(dayIndex: Int, short: Boolean = false): String =
    DayOfWeek.of((dayIndex.coerceIn(0, 6)) + 1).getDisplayName(if (short) TextStyle.SHORT else TextStyle.FULL, currentLocale())

@Composable
fun formatDateTime(epochMillis: Long): String {
    val locale = currentLocale()
    return remember2(epochMillis, locale) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
            .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
    }
}

@Composable
fun formatDate(date: LocalDate): String {
    val locale = currentLocale()
    return remember2(date, locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date) }
}

@Composable
fun formatDate(epochMillis: Long): String = formatDate(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate())

@Composable
private fun <T> remember2(k1: Any?, k2: Any?, calc: () -> T): T = androidx.compose.runtime.remember(k1, k2) { calc() }

// ------------------------------------------------------------------ numbers

/** 62.0 -> "62", 62.5 -> "62.5", null -> "". */
fun formatWeight(kg: Float?): String {
    if (kg == null) return ""
    val rounded = (kg * 100f).roundToInt() / 100f
    return if (rounded % 1f == 0f) rounded.toInt().toString() else rounded.toString()
}

fun formatClock(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%02d:%02d", m, sec)
}

fun String.toWeightOrNull(): Float? = trim().replace(',', '.').toFloatOrNull()?.takeIf { it >= 0f && it < 2000f }
fun String.toCountOrNull(): Int? = trim().toIntOrNull()?.takeIf { it >= 0 }

// ------------------------------------------------------------------ duration-based exercises
// Timed targets are stored in seconds. Long cardio ("15-30 min") is entered in minutes, short holds in seconds.

fun Exercise.durationInMinutes(): Boolean = trackingType == TrackingType.DURATION && recommendedReps.contains("min")
fun Exercise.durationToInput(seconds: Int): Int = if (durationInMinutes()) seconds / 60 else seconds
fun Exercise.inputToDuration(value: Int): Int = if (durationInMinutes()) value * 60 else value

@Composable
fun durationLabel(seconds: Int): String =
    if (seconds >= 60 && seconds % 60 == 0) stringResource(R.string.unit_min, seconds / 60) else stringResource(R.string.unit_sec, seconds)

/** "3 × 8" for rep based exercises, "20 min" / "3 × 45 sec" for timed ones. */
@Composable
fun targetSummary(exercise: Exercise, sets: Int, reps: Int): String =
    if (exercise.trackingType == TrackingType.DURATION) {
        if (sets <= 1) durationLabel(reps) else stringResource(R.string.fmt_sets_time, sets, durationLabel(reps))
    } else stringResource(R.string.fmt_sets_reps, sets, reps)

@Composable
fun repsFieldLabel(exercise: Exercise): String = when {
    exercise.durationInMinutes() -> stringResource(R.string.field_minutes)
    exercise.trackingType == TrackingType.DURATION -> stringResource(R.string.field_seconds)
    else -> stringResource(R.string.field_reps)
}

// ------------------------------------------------------------------ small shared composables

@Composable
fun InfoChip(text: String, modifier: Modifier = Modifier, color: Color = GymColors.PurpleLight) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, accent: Color = GymColors.Orange) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(GymColors.Background.copy(alpha = 0.45f))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = accent, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 1)
    }
}

@Composable
fun BulletSection(title: String, items: List<String>, numbered: Boolean = false, accent: Color = GymColors.Orange) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        items.forEachIndexed { index, item ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Text(
                    if (numbered) "${index + 1}." else "•",
                    style = MaterialTheme.typography.bodyMedium, color = accent, modifier = Modifier.widthIn(min = 20.dp)
                )
                Text(item, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Material3 date picker in a dialog; reports the chosen day as an epoch day (device-local date). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPickerDialog(initialEpochDay: Long, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialEpochDay * MILLIS_PER_DAY)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = DatePickerDefaults.colors(containerColor = GymColors.Card),
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onConfirm(Math.floorDiv(it, MILLIS_PER_DAY)) } }) {
                Text(stringResource(R.string.action_ok), color = GymColors.Orange)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    ) { DatePicker(state = state) }
}

private const val MILLIS_PER_DAY = 86_400_000L

// ------------------------------------------------------------------ rest timer alert

/** Vibrates and beeps. Both are best effort: they silently do nothing if the device/user does not allow them. */
object RestAlert {
    fun fire(context: Context) {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1))
            }
        } catch (_: RuntimeException) {
        }
        try {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
            Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 700)
        } catch (_: RuntimeException) {
        }
    }
}
