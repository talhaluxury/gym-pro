package com.gympro.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.SettingsRow
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.presentation.theme.GymGradients

private const val NO_VALUE = "\u2014"

@Composable
fun ProfileScreen(
    onEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenReminders: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    vm: ProfileViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (state.isLoading) {
        LoadingState()
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        GymTopBar(stringResource(R.string.nav_profile))

        if (state.name == null) {
            GymSurfaceCard {
                EmptyState(
                    title = stringResource(R.string.profile_empty_title),
                    body = stringResource(R.string.profile_empty_body),
                    icon = Icons.Filled.Person,
                    actionLabel = stringResource(R.string.profile_empty_action),
                    onAction = onEditProfile
                )
            }
        } else {
            ProfileHeader(state)
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(stringResource(R.string.profile_personal))
            GymSurfaceCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                SettingsRow(Icons.Filled.Edit, stringResource(R.string.profile_edit_info), onClick = onEditProfile)
                SettingsRow(
                    Icons.Filled.EmojiEvents, stringResource(R.string.profile_goals),
                    value = state.prefs.goal?.let { stringResource(goalLabel(it)) } ?: stringResource(R.string.not_set),
                    onClick = onEditProfile
                )
                SettingsRow(
                    Icons.Filled.Timeline, stringResource(R.string.profile_experience),
                    value = state.experience?.let { stringResource(experienceLabel(it)) } ?: stringResource(R.string.not_set),
                    onClick = onEditProfile
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(stringResource(R.string.profile_more))
            GymSurfaceCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                SettingsRow(Icons.Filled.Language, stringResource(R.string.settings_language), onClick = onOpenSettings)
                SettingsRow(Icons.Filled.Notifications, stringResource(R.string.settings_reminders), onClick = onOpenReminders)
                SettingsRow(Icons.Filled.Backup, stringResource(R.string.settings_backup), onClick = onOpenBackup)
                SettingsRow(Icons.Filled.Settings, stringResource(R.string.title_settings), onClick = onOpenSettings)
                SettingsRow(Icons.Filled.Info, stringResource(R.string.settings_about), onClick = onOpenAbout)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ProfileHeader(state: ProfileUiState) {
    val name = state.name.orEmpty()
    GymSurfaceCard(borderColor = GymColors.Purple.copy(alpha = 0.5f)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(84.dp).clip(CircleShape).background(GymGradients.Primary), contentAlignment = Alignment.Center) {
                Text(name.firstOrNull()?.uppercase() ?: "", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            }
            Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat(R.string.profile_stat_age, state.age?.toString() ?: NO_VALUE)
                Stat(R.string.profile_stat_height, state.heightCm?.let { stringResource(R.string.unit_value_cm, it.formatCompact()) } ?: NO_VALUE)
                Stat(R.string.profile_stat_weight, state.weightKg?.let { stringResource(R.string.unit_value_kg, it.formatCompact()) } ?: NO_VALUE)
            }
        }
    }
}

@Composable
private fun Stat(label: Int, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
    }
}
