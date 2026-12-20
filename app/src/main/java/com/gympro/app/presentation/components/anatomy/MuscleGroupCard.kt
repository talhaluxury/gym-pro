package com.gympro.app.presentation.components.anatomy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gympro.app.domain.logic.MuscleAnatomy
import com.gympro.app.domain.logic.MuscleInvolvement
import com.gympro.app.presentation.components.GymSurfaceCard

/**
 * Muscle-group tile: the app's own vector body diagram with the group's muscles highlighted in [accent]
 * (front or back, whichever shows them), and the group name underneath. Falls back to [fallback] when a group has no muscles.
 */
@Composable
fun MuscleGroupCard(
    label: String,
    groupKey: String,
    accent: Color,
    fallback: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val muscles = remember(groupKey) { MuscleAnatomy.groupDefault(groupKey) }
    val side = remember(groupKey) { MuscleInvolvement(muscles, emptySet()).preferredSide() }
    GymSurfaceCard(modifier, onClick, borderColor = accent.copy(alpha = 0.35f), contentPadding = PaddingValues(8.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (muscles.isEmpty()) {
                    Icon(fallback, contentDescription = null, tint = accent, modifier = Modifier.size(40.dp))
                } else {
                    AnatomyView(side = side, primary = muscles, secondary = emptySet(), description = label, modifier = Modifier.height(84.dp), primaryColor = accent)
                }
            }
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
