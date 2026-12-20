package com.gympro.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.presentation.theme.GymGradients

private val ButtonShape = RoundedCornerShape(16.dp)

/** Purple gradient call-to-action (reference design "Start Workout"). Minimum height 54 dp. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true
) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(ButtonShape)
            .background(GymGradients.Primary, alpha = if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Original vector artwork (no bitmap, no licence): a dumbbell on a soft purple glow. Decorative only,
 * so it carries no content description. Drawn at any size, symmetric, so it is safe in RTL.
 */
@Composable
fun DumbbellArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(GymColors.Purple.copy(alpha = 0.55f), GymColors.Purple.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(cx, cy), radius = minOf(w, h) * 0.62f
            ),
            radius = minOf(w, h) * 0.62f, center = Offset(cx, cy)
        )
        val bar = Brush.horizontalGradient(listOf(Color(0xFFB9C0D6), Color.White, Color(0xFFB9C0D6)))
        val barH = h * 0.07f
        drawRoundRect(bar, topLeft = Offset(w * 0.18f, cy - barH / 2f), size = Size(w * 0.64f, barH), cornerRadius = CornerRadius(barH / 2f))
        fun plate(x: Float, pw: Float, ph: Float, color: Brush) {
            drawRoundRect(color, topLeft = Offset(x, cy - ph / 2f), size = Size(pw, ph), cornerRadius = CornerRadius(pw * 0.3f))
        }
        val big = Brush.verticalGradient(listOf(GymColors.PurpleLight, GymColors.PurpleDeep))
        val small = Brush.verticalGradient(listOf(GymColors.Orange, Color(0xFFD96A22)))
        plate(w * 0.22f, w * 0.10f, h * 0.62f, big)
        plate(w * 0.32f, w * 0.07f, h * 0.46f, small)
        plate(w * 0.61f, w * 0.07f, h * 0.46f, small)
        plate(w * 0.68f, w * 0.10f, h * 0.62f, big)
    }
}

/** Home / hub tile: tinted icon badge above a one-to-two line label; accent border glow. */
@Composable
fun FeatureTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GymSurfaceCard(
        modifier = modifier,
        onClick = onClick,
        borderColor = accent.copy(alpha = 0.35f),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp, horizontal = 10.dp)
    ) {
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconBadge(icon, accent, badgeSize = 48.dp)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 2, textAlign = TextAlign.Center)
        }
    }
}

/** Selected-state helper for the bottom bar border colour. */
val PremiumBorder = BorderStroke(1.dp, GymColors.Border)

/** Trophy drawn as original vector art for the "Workout Complete" screen. Decorative. */
@Composable
fun TrophyArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val gold = Brush.verticalGradient(listOf(Color(0xFFFFE08A), Color(0xFFF2A81D), Color(0xFFB8740B)))
        drawCircle(
            brush = Brush.radialGradient(listOf(GymColors.Orange.copy(alpha = 0.40f), Color.Transparent), center = Offset(w / 2f, h * 0.45f), radius = w * 0.6f),
            radius = w * 0.6f, center = Offset(w / 2f, h * 0.45f)
        )
        // handles
        val handle = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.26f, h * 0.18f); cubicTo(w * 0.02f, h * 0.18f, w * 0.04f, h * 0.52f, w * 0.30f, h * 0.55f)
        }
        val handleR = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.74f, h * 0.18f); cubicTo(w * 0.98f, h * 0.18f, w * 0.96f, h * 0.52f, w * 0.70f, h * 0.55f)
        }
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.045f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawPath(handle, Color(0xFFF2A81D), style = stroke)
        drawPath(handleR, Color(0xFFF2A81D), style = stroke)
        // cup
        val cup = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.24f, h * 0.10f); lineTo(w * 0.76f, h * 0.10f)
            cubicTo(w * 0.76f, h * 0.55f, w * 0.64f, h * 0.66f, w * 0.5f, h * 0.68f)
            cubicTo(w * 0.36f, h * 0.66f, w * 0.24f, h * 0.55f, w * 0.24f, h * 0.10f)
            close()
        }
        drawPath(cup, gold)
        // stem + base
        drawRect(gold, topLeft = Offset(w * 0.45f, h * 0.67f), size = Size(w * 0.10f, h * 0.14f))
        drawRoundRect(gold, topLeft = Offset(w * 0.30f, h * 0.80f), size = Size(w * 0.40f, h * 0.09f), cornerRadius = CornerRadius(w * 0.03f))
        drawRoundRect(Color(0xFF7A4A08), topLeft = Offset(w * 0.24f, h * 0.88f), size = Size(w * 0.52f, h * 0.08f), cornerRadius = CornerRadius(w * 0.03f))
        // star
        val cx = w * 0.5f; val cy = h * 0.34f; val r1 = w * 0.13f; val r2 = r1 * 0.45f
        val star = androidx.compose.ui.graphics.Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) r1 else r2
            val a = Math.toRadians((-90 + i * 36).toDouble())
            val x = cx + (r * Math.cos(a)).toFloat(); val y = cy + (r * Math.sin(a)).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        drawPath(star, Color(0xFFFFF3C4))
    }
}

/** Friendly coach robot, original vector art, for the Beginner Coach screen. Decorative. */
@Composable
fun CoachRobotArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(listOf(GymColors.Purple.copy(alpha = 0.5f), Color.Transparent), center = Offset(w / 2f, h / 2f), radius = w * 0.6f),
            radius = w * 0.6f, center = Offset(w / 2f, h / 2f)
        )
        val white = Brush.verticalGradient(listOf(Color.White, Color(0xFFC9D2EC)))
        // body
        drawRoundRect(white, topLeft = Offset(w * 0.28f, h * 0.60f), size = Size(w * 0.44f, h * 0.32f), cornerRadius = CornerRadius(w * 0.12f))
        drawRoundRect(GymColors.Purple, topLeft = Offset(w * 0.42f, h * 0.70f), size = Size(w * 0.16f, h * 0.10f), cornerRadius = CornerRadius(w * 0.03f))
        // arms
        drawRoundRect(white, topLeft = Offset(w * 0.14f, h * 0.64f), size = Size(w * 0.12f, h * 0.22f), cornerRadius = CornerRadius(w * 0.06f))
        drawRoundRect(white, topLeft = Offset(w * 0.74f, h * 0.64f), size = Size(w * 0.12f, h * 0.22f), cornerRadius = CornerRadius(w * 0.06f))
        // head
        drawRoundRect(white, topLeft = Offset(w * 0.20f, h * 0.10f), size = Size(w * 0.60f, h * 0.46f), cornerRadius = CornerRadius(w * 0.2f))
        drawRoundRect(Color(0xFF14204A), topLeft = Offset(w * 0.27f, h * 0.19f), size = Size(w * 0.46f, h * 0.28f), cornerRadius = CornerRadius(w * 0.12f))
        // eyes
        val eye = Color(0xFF4FC3F7)
        drawCircle(eye, radius = w * 0.045f, center = Offset(w * 0.41f, h * 0.33f))
        drawCircle(eye, radius = w * 0.045f, center = Offset(w * 0.59f, h * 0.33f))
        // antenna
        drawRect(Color(0xFFC9D2EC), topLeft = Offset(w * 0.49f, h * 0.03f), size = Size(w * 0.02f, h * 0.08f))
        drawCircle(GymColors.Orange, radius = w * 0.03f, center = Offset(w * 0.5f, h * 0.03f))
        // ears
        drawCircle(GymColors.Purple, radius = w * 0.05f, center = Offset(w * 0.19f, h * 0.33f))
        drawCircle(GymColors.Purple, radius = w * 0.05f, center = Offset(w * 0.81f, h * 0.33f))
    }
}

/** Round check bullet + text, used by the beginner coach tips list. */
@Composable
fun CheckTipRow(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(22.dp).clip(androidx.compose.foundation.shape.CircleShape).background(GymColors.Success), contentAlignment = Alignment.Center) {
            Icon(androidx.compose.material.icons.Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
