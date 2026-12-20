package com.gympro.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/** Bundled, offline-ready exercise photo assets. Returns null when no matching photo is bundled. */
fun exercisePhotoAsset(slug: String?): String? {
    val key = slug?.lowercase()?.trim()?.replace('_', '-') ?: return null
    val aliases = mapOf(
        "push-up" to "push-ups", "pushups" to "push-ups", "pull-up" to "pull-ups",
        "chin-ups" to "pull-ups", "lat-pulldown" to "lat-pulldown",
        "seated-row" to "seated-cable-row", "barbell-bent-over-row" to "barbell-row",
        "overhead-press" to "shoulder-press", "military-press" to "shoulder-press",
        "dumbbell-lateral-raise" to "lateral-raise", "barbell-squat" to "squat",
        "romanian-deadlift" to "deadlift", "conventional-deadlift" to "deadlift"
    )
    val name = aliases[key] ?: key
    val available = setOf("bench-press", "dumbbell-bench-press", "push-ups", "dumbbell-fly", "lat-pulldown", "seated-cable-row", "barbell-row", "pull-ups", "shoulder-press", "lateral-raise", "barbell-curl", "dumbbell-curl", "squat", "leg-press", "deadlift", "plank")
    return name.takeIf { it in available }
}

@androidx.compose.runtime.Composable
fun ExercisePhoto(slug: String?, modifier: Modifier = Modifier, cornerRadius: Int = 16) {
    val asset = exercisePhotoAsset(slug) ?: return
    AsyncImage(
        model = "file:///android_asset/exercises/$asset.jpg",
        contentDescription = "Exercise demonstration photo",
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(cornerRadius.dp))
    )
}
