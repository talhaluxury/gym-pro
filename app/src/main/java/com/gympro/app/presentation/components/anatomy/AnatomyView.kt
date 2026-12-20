package com.gympro.app.presentation.components.anatomy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gympro.app.domain.logic.AnatomyArt
import com.gympro.app.domain.logic.BodyMuscle
import com.gympro.app.domain.logic.BodySide
import com.gympro.app.presentation.theme.GymColors

private val BodyFill = Color(0xFF1B2543)
private val BodyEdge = Color(0xFF3A4566)
private val MuscleIdle = Color(0xFF2A3558)
private val Seam = Color(0xFF0B1020)

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

/** One muscle region parsed once. [regions] (for tap hit-testing) are created on first tap, not at start-up. */
private class ParsedShape(val shape: AnatomyArt.Shape) {
    val paths: List<Path> = buildList {
        add(parse(shape.d))
        if (shape.mirrored) add(parse(AnatomyArt.mirror(shape.d)))
    }
    val regions: List<android.graphics.Region> by lazy {
        val clip = android.graphics.Region(0, 0, AnatomyArt.WIDTH.toInt(), AnatomyArt.HEIGHT.toInt())
        paths.map { p -> android.graphics.Region().also { it.setPath(p.asAndroidPath(), clip) } }
    }
    fun hit(x: Int, y: Int) = regions.any { it.contains(x, y) }
}

private class ParsedArt {
    val silhouette = listOf(parse(AnatomyArt.SILHOUETTE_HALF), parse(AnatomyArt.mirror(AnatomyArt.SILHOUETTE_HALF)))
    val head = listOf(parse(AnatomyArt.HEAD_HALF), parse(AnatomyArt.mirror(AnatomyArt.HEAD_HALF)))
    val shapes = AnatomyArt.shapes.map { ParsedShape(it) }
    val frontLines = AnatomyArt.FRONT_DETAIL_LINES.map { parse(it) }
}

private val art: ParsedArt by lazy { ParsedArt() }

/**
 * Front or back body diagram drawn from the app's own vector art ([AnatomyArt]); works fully offline and is not mirrored in RTL
 * (anatomy keeps its orientation). Primary muscles are orange, secondary purple. When [onMuscleTap] is set the muscles are tappable.
 * [description] is read by TalkBack.
 */
@Composable
fun AnatomyView(
    side: BodySide,
    primary: Set<BodyMuscle>,
    secondary: Set<BodyMuscle>,
    description: String,
    modifier: Modifier = Modifier,
    onMuscleTap: ((BodyMuscle) -> Unit)? = null,
    primaryColor: Color = GymColors.MusclePrimary,
    secondaryColor: Color = GymColors.MuscleSecondary
) {
    val parsed = art
    val tapModifier = if (onMuscleTap == null) Modifier else Modifier.pointerInput(side) {
        detectTapGestures { offset ->
            val s = size.width / AnatomyArt.WIDTH
            val x = (offset.x / s).toInt()
            val y = (offset.y / s).toInt()
            // Walk front-to-back so the shape drawn last (on top) wins where regions overlap.
            parsed.shapes.asReversed().firstOrNull { it.shape.visibleOn(side) && it.hit(x, y) }?.let { onMuscleTap(it.shape.muscle) }
        }
    }
    Canvas(
        modifier
            .aspectRatio(AnatomyArt.WIDTH / AnatomyArt.HEIGHT)
            .semantics { contentDescription = description }
            .then(tapModifier)
    ) {
        val s = size.width / AnatomyArt.WIDTH
        scale(s, pivot = Offset.Zero) {
            val edge = Stroke(width = 1.1f)
            (parsed.silhouette + parsed.head).forEach { p ->
                drawPath(p, BodyFill, style = Fill)
                drawPath(p, BodyEdge, style = edge)
            }
            val seam = Stroke(width = 0.7f)
            parsed.shapes.filter { it.shape.visibleOn(side) }.forEach { ps ->
                val color = when (ps.shape.muscle) {
                    in primary -> primaryColor
                    in secondary -> secondaryColor
                    else -> MuscleIdle
                }
                ps.paths.forEach { p ->
                    drawPath(p, color, style = Fill)
                    drawPath(p, Seam, style = seam)
                }
            }
            if (side == BodySide.FRONT) parsed.frontLines.forEach { drawPath(it, Seam, style = Stroke(width = 0.8f, cap = StrokeCap.Round)) }
        }
    }
}
