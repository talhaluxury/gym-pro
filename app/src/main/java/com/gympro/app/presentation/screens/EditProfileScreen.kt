package com.gympro.app.presentation.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gympro.app.R
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.theme.GymColors

@Composable
fun EditProfileScreen(onBack: () -> Unit, vm: EditProfileViewModel = hiltViewModel()) {
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    val requestBack: () -> Unit = {
        if (vm.isDirty) {
            showDiscard = true
        } else {
            onBack()
        }
    }
    BackHandler(onBack = requestBack)

    if (showDiscard) {
        ConfirmationDialog(
            title = stringResource(R.string.discard_title),
            message = stringResource(R.string.discard_body),
            confirmText = stringResource(R.string.discard_confirm),
            dismissText = stringResource(R.string.discard_keep),
            onConfirm = { showDiscard = false; onBack() },
            onDismiss = { showDiscard = false }
        )
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        GymTopBar(stringResource(R.string.edit_profile_title), onBack = requestBack)
        if (!vm.isLoaded) {
            LoadingState()
            return@Column
        }
        val form = vm.form
        val errors = form.validate()
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionHeader(stringResource(R.string.edit_section_personal))
            BasicsFields(form, errors, vm.showErrors, vm::update)
            SectionHeader(stringResource(R.string.edit_section_body))
            BodyFields(form, errors, vm.showErrors, vm::update)
            SectionHeader(stringResource(R.string.edit_section_goal))
            GoalPicker(form, errors, vm.showErrors, vm::update)
            SectionHeader(stringResource(R.string.edit_section_training))
            TrainingPicker(form, errors, vm.showErrors, vm::update)
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (vm.saveFailed) {
                Text(stringResource(R.string.save_failed), style = MaterialTheme.typography.bodyMedium, color = GymColors.Error)
            }
            PrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = { vm.save(onBack) },
                enabled = vm.isDirty,
                loading = vm.isSaving
            )
        }
    }
}
