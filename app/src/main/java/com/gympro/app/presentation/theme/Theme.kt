package com.gympro.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object GymColors {
    val Background = Color(0xFF090D1B)
    val Card = Color(0xFF151D32)
    val Purple = Color(0xFF7547F5)
    val PurpleLight = Color(0xFF9B7BFF)
    val PurpleDeep = Color(0xFF4A2BC0)
    val Orange = Color(0xFFFF8B42)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFAAB3C5)
    val Success = Color(0xFF35D49A)
    val Error = Color(0xFFFF5B69)
    /** Reference design: primary muscles red, secondary muscles orange. */
    val MusclePrimary = Color(0xFFFF4D5E)
    val MuscleSecondary = Color(0xFFFF8B42)
    /** Hairline used for card borders. */
    val Border = Color(0x1AFFFFFF)
}

object GymGradients {
    val Primary = Brush.linearGradient(listOf(GymColors.PurpleDeep, GymColors.Purple, GymColors.PurpleLight))
    val Hero = Brush.linearGradient(listOf(Color(0xFF34208A), GymColors.Purple))
}

private val GymColorScheme = darkColorScheme(
    primary = GymColors.Purple,
    onPrimary = GymColors.TextPrimary,
    secondary = GymColors.Orange,
    onSecondary = GymColors.Background,
    background = GymColors.Background,
    onBackground = GymColors.TextPrimary,
    surface = GymColors.Background,
    onSurface = GymColors.TextPrimary,
    surfaceVariant = GymColors.Card,
    onSurfaceVariant = GymColors.TextSecondary,
    surfaceContainer = GymColors.Card,
    error = GymColors.Error,
    onError = GymColors.TextPrimary,
    outline = Color(0xFF3A4566),
    outlineVariant = GymColors.Border
)

private val GymTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 22.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 20.sp)
)

private val GymShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

/** App-wide backdrop: dark base with two soft purple / orange glows. Applied once at the nav root. */
fun Modifier.gymBackground(): Modifier = drawBehind {
    drawRect(GymColors.Background)
    val topCenter = Offset(size.width * 0.15f, 0f)
    val topRadius = size.width * 0.95f
    drawCircle(
        brush = Brush.radialGradient(listOf(GymColors.Purple.copy(alpha = 0.22f), Color.Transparent), center = topCenter, radius = topRadius),
        radius = topRadius,
        center = topCenter
    )
    val bottomCenter = Offset(size.width * 0.95f, size.height)
    val bottomRadius = size.width * 0.8f
    drawCircle(
        brush = Brush.radialGradient(listOf(GymColors.Orange.copy(alpha = 0.10f), Color.Transparent), center = bottomCenter, radius = bottomRadius),
        radius = bottomRadius,
        center = bottomCenter
    )
}

@Composable
fun GymProTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = GymColorScheme, typography = GymTypography, shapes = GymShapes, content = content)
}
