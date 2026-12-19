package com.gympro.app.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.presentation.components.GymProLogo
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.SelectionCard
import com.gympro.app.presentation.components.SettingsRow
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.utils.LanguageManager

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    vm: SettingsViewModel = hiltViewModel()
) {
    val language by vm.language.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.title_settings), onBack = onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(stringResource(R.string.settings_language))
                // Language names are shown in their own script, so they are not translated.
                SelectionCard(
                    title = stringResource(R.string.language_english),
                    selected = language == LanguageManager.ENGLISH,
                    onClick = { vm.setLanguage(LanguageManager.ENGLISH) }
                )
                SelectionCard(
                    title = stringResource(R.string.language_urdu),
                    selected = language == LanguageManager.URDU,
                    onClick = { vm.setLanguage(LanguageManager.URDU) }
                )
            }
            GymSurfaceCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                SettingsRow(Icons.Filled.DarkMode, stringResource(R.string.settings_dark_theme), value = stringResource(R.string.settings_dark_theme_value))
                SettingsRow(Icons.Filled.Notifications, stringResource(R.string.settings_reminders), onClick = onOpenReminders)
                SettingsRow(Icons.Filled.Backup, stringResource(R.string.settings_backup), onClick = onOpenBackup)
                SettingsRow(Icons.Filled.Info, stringResource(R.string.settings_about), onClick = onOpenAbout)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.settings_about), onBack = onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(24.dp))
            GymProLogo(logoSize = 96.dp)
            Text(stringResource(R.string.app_name).uppercase(), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.about_version, version), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.titleMedium, color = GymColors.Orange, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(stringResource(R.string.about_description), style = MaterialTheme.typography.bodyLarge, color = GymColors.TextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
