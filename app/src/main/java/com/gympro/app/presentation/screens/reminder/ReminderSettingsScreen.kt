package com.gympro.app.presentation.screens.reminder

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.data.reminder.NotificationHelper
import com.gympro.app.domain.logic.ReminderLogic
import com.gympro.app.domain.model.*
import com.gympro.app.domain.usecase.*
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.screens.workout.currentLocale
import com.gympro.app.presentation.screens.workout.weekdayName
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReminderSettingsViewModel @Inject constructor(
    observeReminders: ObserveRemindersUseCase,
    private val saveReminder: SaveReminderUseCase,
    private val setEnabled: SetReminderEnabledUseCase,
    private val deleteReminder: DeleteReminderUseCase
) : ViewModel() {
    val reminders: StateFlow<List<Reminder>?> = observeReminders().map<List<Reminder>, List<Reminder>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(draft: ReminderDraft, onResult: (ReminderValidation) -> Unit) { viewModelScope.launch { onResult(saveReminder(draft)) } }
    fun toggle(id: Long, enabled: Boolean) { viewModelScope.launch { setEnabled(id, enabled) } }
    fun delete(id: Long) { viewModelScope.launch { deleteReminder(id) } }
}

fun kindLabelRes(kind: ReminderKind): Int = when (kind) {
    ReminderKind.WORKOUT -> R.string.reminder_kind_workout
    ReminderKind.WATER -> R.string.reminder_kind_water
    ReminderKind.MEAL_BREAKFAST -> R.string.reminder_kind_breakfast
    ReminderKind.MEAL_LUNCH -> R.string.reminder_kind_lunch
    ReminderKind.MEAL_DINNER -> R.string.reminder_kind_dinner
    ReminderKind.PROGRESS_WEIGHT -> R.string.reminder_kind_weight
    ReminderKind.PROGRESS_MEASUREMENTS -> R.string.reminder_kind_measurements
    ReminderKind.PROGRESS_PHOTO -> R.string.reminder_kind_photo
    ReminderKind.REST_DAY -> R.string.reminder_kind_rest
    ReminderKind.SLEEP -> R.string.reminder_kind_sleep
    ReminderKind.GENERAL -> R.string.reminder_kind_general
}

private fun kindIcon(kind: ReminderKind): ImageVector = when (kind) {
    ReminderKind.WORKOUT -> Icons.Filled.FitnessCenter
    ReminderKind.WATER -> Icons.Filled.WaterDrop
    ReminderKind.MEAL_BREAKFAST, ReminderKind.MEAL_LUNCH, ReminderKind.MEAL_DINNER -> Icons.Filled.Restaurant
    ReminderKind.PROGRESS_WEIGHT -> Icons.Filled.MonitorWeight
    ReminderKind.PROGRESS_MEASUREMENTS -> Icons.Filled.Straighten
    ReminderKind.PROGRESS_PHOTO -> Icons.Filled.PhotoCamera
    ReminderKind.REST_DAY -> Icons.Filled.SelfImprovement
    ReminderKind.SLEEP -> Icons.Filled.Bedtime
    ReminderKind.GENERAL -> Icons.Filled.Notifications
}

private fun defaultDraft(kind: ReminderKind): ReminderDraft = when (kind) {
    ReminderKind.WORKOUT -> ReminderDraft(kind = kind, hour = 18, minute = 0)
    ReminderKind.WATER -> ReminderDraft(kind = kind, hour = 9, minute = 0, intervalHours = 2, endHour = 21)
    ReminderKind.MEAL_BREAKFAST -> ReminderDraft(kind = kind, hour = 8, minute = 0)
    ReminderKind.MEAL_LUNCH -> ReminderDraft(kind = kind, hour = 13, minute = 0)
    ReminderKind.MEAL_DINNER -> ReminderDraft(kind = kind, hour = 19, minute = 30)
    ReminderKind.PROGRESS_WEIGHT -> ReminderDraft(kind = kind, hour = 7, minute = 30, daysMask = 1) // Mondays
    ReminderKind.PROGRESS_MEASUREMENTS, ReminderKind.PROGRESS_PHOTO -> ReminderDraft(kind = kind, hour = 9, minute = 0, daysMask = 64) // Sundays
    ReminderKind.REST_DAY -> ReminderDraft(kind = kind, hour = 20, minute = 0)
    ReminderKind.SLEEP -> ReminderDraft(kind = kind, hour = 22, minute = 30)
    ReminderKind.GENERAL -> ReminderDraft(kind = kind, hour = 12, minute = 0)
}

private fun Context.openNotificationSettings() {
    startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

@Composable
fun ReminderSettingsScreen(onBack: () -> Unit, vm: ReminderSettingsViewModel = hiltViewModel()) {
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var notificationsOn by remember { mutableStateOf(NotificationHelper.canNotify(context)) }
    var editor by remember { mutableStateOf<ReminderDraft?>(null) }
    var picking by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Reminder?>(null) }

    // Re-check whenever the screen comes back (the user may have changed the system setting).
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) notificationsOn = NotificationHelper.canNotify(context) }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsOn = NotificationHelper.canNotify(context)
        val activity = context as? Activity
        // Denied with "don't ask again": the only way left is the system settings page.
        if (!granted && Build.VERSION.SDK_INT >= 33 && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
        ) context.openNotificationSettings()
    }
    fun enableNotifications() {
        val needsRuntime = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsRuntime) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else context.openNotificationSettings()
    }

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.settings_reminders), onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            if (!notificationsOn) item {
                GymSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.NotificationsOff, null, tint = GymColors.Orange)
                        Text(stringResource(R.string.reminder_notifications_off), style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(stringResource(R.string.reminder_enable_notifications), ::enableNotifications)
                }
            }
            item { Text(stringResource(R.string.reminder_timing_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary) }
            when {
                reminders == null -> item { LoadingState(Modifier.fillMaxWidth().height(160.dp)) }
                reminders!!.isEmpty() -> item { EmptyState(stringResource(R.string.reminder_empty_title), stringResource(R.string.reminder_empty_body), Icons.Filled.Notifications) }
                else -> items(reminders!!, key = { it.id }) { r ->
                    ReminderCard(r, onToggle = { vm.toggle(r.id, it) }, onEdit = {
                        editor = ReminderDraft(r.id, r.kind, r.title, r.hour, r.minute, r.daysMask, r.isEnabled, r.intervalHours, r.endHour)
                    }, onDelete = { toDelete = r })
                }
            }
            item { Spacer(Modifier.height(4.dp)) }
        }
        PrimaryButton(stringResource(R.string.reminder_add), { picking = true }, Modifier.padding(20.dp).fillMaxWidth(), leadingIcon = Icons.Filled.Add)
    }

    if (picking) AlertDialog(
        onDismissRequest = { picking = false },
        containerColor = GymColors.Card,
        title = { Text(stringResource(R.string.reminder_choose_kind)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ReminderKind.values().forEach { k ->
                    TextButton(onClick = { picking = false; editor = defaultDraft(k) }) {
                        Icon(kindIcon(k), null, tint = GymColors.PurpleLight)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(kindLabelRes(k)), Modifier.weight(1f), color = GymColors.TextPrimary)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    )

    editor?.let { draft -> ReminderEditor(draft, onDismiss = { editor = null }, onSave = { d, fail -> vm.save(d) { if (it == ReminderValidation.OK) editor = null else fail(it) } }) }

    toDelete?.let { r ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = GymColors.Card,
            title = { Text(stringResource(R.string.reminder_delete_title)) },
            text = { Text(stringResource(R.string.reminder_delete_message)) },
            confirmButton = { TextButton(onClick = { vm.delete(r.id); toDelete = null }) { Text(stringResource(R.string.action_delete), color = GymColors.Error) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
}

@Composable
private fun ReminderCard(r: Reminder, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val locale = currentLocale()
    GymSurfaceCard(onClick = onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(kindIcon(r.kind), null, tint = if (r.isEnabled) GymColors.Orange else GymColors.TextSecondary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(r.title.ifBlank { stringResource(kindLabelRes(r.kind)) }, style = MaterialTheme.typography.titleSmall)
                val time = formatMinutesOfDay(r.hour * 60 + r.minute, locale)
                Text(
                    if (r.intervalHours > 0) stringResource(R.string.reminder_every_hours, r.intervalHours, time, formatMinutesOfDay(r.endHour * 60, locale))
                    else time,
                    style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
                )
                Text(daysSummary(r.daysMask), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
            Switch(r.isEnabled, onToggle, colors = SwitchDefaults.colors(checkedTrackColor = GymColors.Purple))
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete), tint = GymColors.TextSecondary) }
        }
    }
}

@Composable
private fun daysSummary(mask: Int): String {
    if (mask and Days.ALL == Days.ALL) return stringResource(R.string.reminder_every_day)
    // map is inline, so the @Composable weekdayName() call is allowed here (joinToString's transform is not inline).
    val names = (1..7).filter { Days.contains(mask, it) }.map { weekdayName(it - 1, short = true) }
    return names.joinToString(" · ")
}

@Composable
private fun ReminderEditor(initial: ReminderDraft, onDismiss: () -> Unit, onSave: (ReminderDraft, (ReminderValidation) -> Unit) -> Unit) {
    var draft by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<ReminderValidation?>(null) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    val locale = currentLocale()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Card,
        title = { Text(stringResource(kindLabelRes(draft.kind))) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CustomTextField(draft.title, { draft = draft.copy(title = it.take(60)) }, stringResource(R.string.reminder_custom_title))
                SecondaryButton(
                    stringResource(R.string.reminder_time_at, formatMinutesOfDay(draft.hour * 60 + draft.minute, locale)), { pickStart = true },
                    Modifier.fillMaxWidth(), leadingIcon = Icons.Filled.Schedule
                )
                Text(stringResource(R.string.reminder_days), style = MaterialTheme.typography.labelLarge, color = GymColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1..7).toList()) { d ->
                        ChoicePill(weekdayName(d - 1, short = true), Days.contains(draft.daysMask, d), { draft = draft.copy(daysMask = Days.toggle(draft.daysMask, d)); error = null })
                    }
                }
                if (draft.kind == ReminderKind.WATER) {
                    Text(stringResource(R.string.reminder_repeat), style = MaterialTheme.typography.labelLarge, color = GymColors.TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { ChoicePill(stringResource(R.string.reminder_once), draft.intervalHours == 0, { draft = draft.copy(intervalHours = 0) }) }
                        items(ReminderLogic.WATER_INTERVALS) { h ->
                            ChoicePill(stringResource(R.string.reminder_every_n_hours, h), draft.intervalHours == h, { draft = draft.copy(intervalHours = h) })
                        }
                    }
                    if (draft.intervalHours > 0) SecondaryButton(
                        stringResource(R.string.reminder_until, formatMinutesOfDay(draft.endHour * 60, locale)), { pickEnd = true },
                        Modifier.fillMaxWidth(), leadingIcon = Icons.Filled.Schedule
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.reminder_enabled), Modifier.weight(1f))
                    Switch(draft.isEnabled, { draft = draft.copy(isEnabled = it) }, colors = SwitchDefaults.colors(checkedTrackColor = GymColors.Purple))
                }
                error?.let {
                    Text(
                        stringResource(when (it) { ReminderValidation.NO_DAYS -> R.string.reminder_err_days; ReminderValidation.BAD_INTERVAL -> R.string.reminder_err_interval; else -> R.string.reminder_err_time }),
                        color = GymColors.Error, style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(draft) { error = it } }) { Text(stringResource(R.string.action_save), color = GymColors.Orange) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    )
    if (pickStart) GymTimePickerDialog(draft.hour * 60 + draft.minute, { m -> draft = draft.copy(hour = m / 60, minute = m % 60); pickStart = false }, { pickStart = false })
    if (pickEnd) GymTimePickerDialog(draft.endHour * 60, { m -> draft = draft.copy(endHour = m / 60); pickEnd = false }, { pickEnd = false })
}
