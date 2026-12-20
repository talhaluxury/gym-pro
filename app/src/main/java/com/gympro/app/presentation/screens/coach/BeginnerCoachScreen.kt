package com.gympro.app.presentation.screens.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.BeginnerGuide
import com.gympro.app.domain.logic.CoachLanguage
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.IconBadge
import com.gympro.app.presentation.screens.workout.BulletSection
import com.gympro.app.presentation.theme.GymColors

/** Plain-language gym basics in English or Urdu. Works fully offline; the language switch only affects the guide text. */
@Composable
fun BeginnerCoachScreen(onBack: () -> Unit, vm: CoachExtrasViewModel = hiltViewModel()) {
    val language by vm.language.collectAsStateWithLifecycle()
    val beginner by vm.beginnerMode.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.coach_beginner_title), onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                com.gympro.app.presentation.components.CoachRobotArt(Modifier.size(104.dp))
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(GymColors.Card)
                        .border(1.dp, GymColors.Purple.copy(alpha = 0.45f), RoundedCornerShape(18.dp)).padding(14.dp)
                ) {
                    Text(stringResource(R.string.coach_beginner_intro), style = MaterialTheme.typography.bodyMedium)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill(stringResource(R.string.coach_lang_english), language == CoachLanguage.ENGLISH, { vm.setLanguage(CoachLanguage.ENGLISH) }, Modifier.weight(1f))
                ChoicePill(stringResource(R.string.coach_lang_urdu), language == CoachLanguage.URDU, { vm.setLanguage(CoachLanguage.URDU) }, Modifier.weight(1f))
            }

            GymSurfaceCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBadge(Icons.Filled.School, GymColors.PurpleLight, badgeSize = 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.coach_beginner_mode), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.coach_beginner_mode_body), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                    }
                    Switch(checked = beginner, onCheckedChange = vm::setBeginnerMode)
                }
            }

            GymSurfaceCard {
                Text(stringResource(R.string.coach_glossary), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                BeginnerGuide.glossary.forEach { entry ->
                    Column(Modifier.padding(vertical = 5.dp)) {
                        Text(entry.term.get(language), style = MaterialTheme.typography.titleSmall, color = GymColors.Orange)
                        Text(entry.meaning.get(language), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                    }
                }
            }

            BeginnerGuide.topics.forEach { topic ->
                GymSurfaceCard {
                    Text(topic.title.get(language), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        topic.points.forEach { com.gympro.app.presentation.components.CheckTipRow(it.get(language)) }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
