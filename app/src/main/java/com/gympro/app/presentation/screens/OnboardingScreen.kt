package com.gympro.app.presentation.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gympro.app.R
import com.gympro.app.presentation.components.GymProgressBar
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.theme.GymColors

@Composable
fun OnboardingScreen(vm: OnboardingViewModel = hiltViewModel(), onDone: () -> Unit) {
    val form = vm.form
    val step = vm.step
    val errors = form.validate()
    val isLast = step == OnboardingViewModel.LAST_STEP
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1

    BackHandler(enabled = step > 0) { vm.previous() }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(
            stringResource(R.string.onboarding_step_of, step + 1, OnboardingViewModel.STEP_COUNT),
            style = MaterialTheme.typography.labelLarge,
            color = GymColors.TextSecondary
        )
        Spacer(Modifier.height(8.dp))
        GymProgressBar(progress = (step + 1f) / OnboardingViewModel.STEP_COUNT, color = GymColors.Purple)
        Spacer(Modifier.height(20.dp))

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val forward = targetState > initialState
                val sign = if (forward) direction else -direction
                (slideInHorizontally { full -> sign * full / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { full -> -sign * full / 3 } + fadeOut())
            },
            label = "onboardingStep"
        ) { current ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (current) {
                    0 -> {
                        StepHeader(R.string.onb_basics_title, R.string.onb_basics_sub)
                        BasicsFields(form, errors, vm.showErrors, vm::update)
                    }
                    1 -> {
                        StepHeader(R.string.onb_body_title, R.string.onb_body_sub)
                        BodyFields(form, errors, vm.showErrors, vm::update)
                    }
                    2 -> {
                        StepHeader(R.string.onb_goal_title, R.string.onb_goal_sub)
                        GoalPicker(form, errors, vm.showErrors, vm::update)
                    }
                    else -> {
                        StepHeader(R.string.onb_training_title, R.string.onb_training_sub)
                        TrainingPicker(form, errors, vm.showErrors, vm::update)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        if (vm.saveFailed) {
            Text(
                stringResource(R.string.save_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = GymColors.Error,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (step > 0) {
                SecondaryButton(stringResource(R.string.navigate_back), onClick = vm::previous, modifier = Modifier.weight(1f))
            }
            PrimaryButton(
                text = stringResource(if (isLast) R.string.action_finish else R.string.action_next),
                onClick = { if (isLast) vm.submit(onDone) else vm.next() },
                loading = vm.isSaving,
                modifier = Modifier.weight(if (step > 0) 1.4f else 1f)
            )
        }
    }
}

@Composable
private fun StepHeader(titleRes: Int, subtitleRes: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(titleRes), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(subtitleRes), style = MaterialTheme.typography.bodyLarge, color = GymColors.TextSecondary)
    }
}
