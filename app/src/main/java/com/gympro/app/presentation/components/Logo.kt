package com.gympro.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.presentation.theme.GymGradients

/** Logo placeholder drawn with Compose only: glowing gradient tile with a dumbbell. */
@Composable
fun GymProLogo(modifier: Modifier = Modifier, logoSize: Dp = 96.dp) {
    Box(
        modifier
            .size(logoSize)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(listOf(GymColors.Purple.copy(alpha = 0.55f), Color.Transparent)),
                    radius = this.size.minDimension * 0.95f
                )
            }
            .clip(RoundedCornerShape(logoSize * 0.28f))
            .background(GymGradients.Primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = Color.White, modifier = Modifier.size(logoSize * 0.5f))
    }
}
