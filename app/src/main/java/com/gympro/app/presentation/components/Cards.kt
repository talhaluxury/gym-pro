package com.gympro.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gympro.app.presentation.theme.GymColors

private val CardShape = RoundedCornerShape(22.dp)

/** Base rounded card with a hairline border. Pass [onClick] to make the whole card tappable. */
@Composable
fun GymSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    borderColor: Color = GymColors.Border,
    content: @Composable ColumnScope.() -> Unit
) {
    val tap = if (onClick != null) Modifier.clip(CardShape).clickable(role = Role.Button, onClick = onClick) else Modifier
    Card(
        modifier = modifier.then(tap),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = GymColors.Card),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
}

/** Metric tile for the dashboard. [value] is shown as-is (use "—" when there is no data). */
@Composable
fun DashboardCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    unit: String? = null,
    subtitle: String? = null,
    accent: Color = GymColors.Purple,
    onClick: (() -> Unit)? = null
) {
    GymSurfaceCard(modifier, onClick) {
        IconBadge(icon, accent)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (unit != null) {
                Spacer(Modifier.width(4.dp))
                Text(unit, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 2)
        }
    }
}

/** Title + value row with a progress bar underneath (macros, water). */
@Composable
fun ProgressCard(
    title: String,
    valueText: String,
    progress: Float,
    modifier: Modifier = Modifier,
    accent: Color = GymColors.Purple,
    supportingText: String? = null
) {
    GymSurfaceCard(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(valueText, style = MaterialTheme.typography.titleSmall, color = GymColors.TextSecondary)
        }
        Spacer(Modifier.height(10.dp))
        GymProgressBar(progress = progress, color = accent)
        if (supportingText != null) {
            Spacer(Modifier.height(8.dp))
            Text(supportingText, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }
    }
}

/** Muscle group / category tile with a tinted gradient and an icon. */
@Composable
fun WorkoutCategoryCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = GymColors.Purple
) {
    GymSurfaceCard(modifier = modifier, onClick = onClick, borderColor = accent.copy(alpha = 0.35f), contentPadding = PaddingValues(0.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.42f), Color.Transparent)))
                .heightIn(min = 116.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            IconBadge(icon, accent)
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One meal section (Breakfast, Lunch, ...). [summary] is the logged total, or the empty-state text. */
@Composable
fun FoodMealCard(
    title: String,
    summary: String,
    icon: ImageVector,
    addContentDescription: String,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = GymColors.Orange
) {
    GymSurfaceCard(modifier, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(icon, accent)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
            IconButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = addContentDescription, tint = GymColors.Orange)
            }
        }
    }
}
