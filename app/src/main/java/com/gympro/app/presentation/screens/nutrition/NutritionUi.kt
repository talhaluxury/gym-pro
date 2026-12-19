package com.gympro.app.presentation.screens.nutrition

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gympro.app.R
import com.gympro.app.domain.model.ActivityLevel
import com.gympro.app.domain.model.FoodCategory
import com.gympro.app.domain.model.NutritionGoal
import com.gympro.app.domain.model.Nutrients
import com.gympro.app.domain.model.ServingUnit
import com.gympro.app.presentation.theme.GymColors
import java.util.Locale

@Composable
fun isUrdu(): Boolean = LocalConfiguration.current.locales[0].language == "ur"

@StringRes
fun ServingUnit.labelRes(): Int = when (this) {
    ServingUnit.G -> R.string.su_g
    ServingUnit.ML -> R.string.su_ml
    ServingUnit.PIECE -> R.string.su_piece
    ServingUnit.SLICE -> R.string.su_slice
    ServingUnit.CUP -> R.string.su_cup
    ServingUnit.BOWL -> R.string.su_bowl
    ServingUnit.PLATE -> R.string.su_plate
    ServingUnit.GLASS -> R.string.su_glass
    ServingUnit.TBSP -> R.string.su_tbsp
    ServingUnit.TSP -> R.string.su_tsp
    ServingUnit.HANDFUL -> R.string.su_handful
    ServingUnit.SCOOP -> R.string.su_scoop
}

@StringRes
fun FoodCategory.labelRes(): Int = when (this) {
    FoodCategory.GRAINS -> R.string.cat_grains
    FoodCategory.PROTEIN -> R.string.cat_protein
    FoodCategory.DAIRY -> R.string.cat_dairy
    FoodCategory.FRUITS -> R.string.cat_fruits
    FoodCategory.VEGETABLES -> R.string.cat_vegetables
    FoodCategory.LEGUMES -> R.string.cat_legumes
    FoodCategory.NUTS -> R.string.cat_nuts
    FoodCategory.DISHES -> R.string.cat_dishes
    FoodCategory.SNACKS -> R.string.cat_snacks
    FoodCategory.BEVERAGES -> R.string.cat_beverages
    FoodCategory.FATS -> R.string.cat_fats
    FoodCategory.CUSTOM -> R.string.cat_custom
    FoodCategory.OTHER -> R.string.cat_other
}

@StringRes
fun NutritionGoal.labelRes(): Int = when (this) {
    NutritionGoal.MUSCLE_GAIN -> R.string.goal_muscle_gain
    NutritionGoal.FAT_LOSS -> R.string.goal_fat_loss
    NutritionGoal.MAINTENANCE -> R.string.goal_maintenance
    NutritionGoal.GENERAL_FITNESS -> R.string.goal_general_fitness
}

@StringRes
fun ActivityLevel.labelRes(): Int = when (this) {
    ActivityLevel.SEDENTARY -> R.string.activity_sedentary
    ActivityLevel.LIGHT -> R.string.activity_light
    ActivityLevel.MODERATE -> R.string.activity_moderate
    ActivityLevel.VERY_ACTIVE -> R.string.activity_very_active
}

@StringRes
fun ActivityLevel.descriptionRes(): Int = when (this) {
    ActivityLevel.SEDENTARY -> R.string.activity_sedentary_desc
    ActivityLevel.LIGHT -> R.string.activity_light_desc
    ActivityLevel.MODERATE -> R.string.activity_moderate_desc
    ActivityLevel.VERY_ACTIVE -> R.string.activity_very_active_desc
}

fun formatKcal(v: Float): String = Math.round(v).toString()

/** Grams: whole numbers from 10 up, one decimal below ("4.5"). Always a dot, never locale-dependent. */
fun formatGrams(v: Float): String =
    if (v >= 10f) Math.round(v).toString() else String.format(Locale.ROOT, "%.1f", v).removeSuffix(".0")

/** Quantities as typed: "1", "1.5", "0.25". */
fun formatQuantity(q: Float): String =
    if (q == Math.round(q).toFloat()) Math.round(q).toString() else String.format(Locale.ROOT, "%.2f", q).trimEnd('0').trimEnd('.')

fun formatLitres(ml: Int): String = String.format(Locale.ROOT, "%.2f", ml / 1000.0).trimEnd('0').trimEnd('.')

/** "≈" badge shown on every built-in food: values are rounded estimates, not laboratory data. */
@Composable
fun ApproxBadge(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.food_approximate),
        style = MaterialTheme.typography.labelMedium,
        color = GymColors.Orange,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(GymColors.Orange.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/** kcal / protein / carbs / fat / fibre in a compact row of labelled values. Fibre shows a dash when there is no data. */
@Composable
fun NutrientRow(n: Nutrients, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        NutrientCell(formatKcal(n.kcal), stringResource(R.string.unit_kcal))
        NutrientCell(formatGrams(n.protein), stringResource(R.string.macro_protein_short))
        NutrientCell(formatGrams(n.carbs), stringResource(R.string.macro_carbs_short))
        NutrientCell(formatGrams(n.fat), stringResource(R.string.macro_fat_short))
        NutrientCell(n.fiber?.let { formatGrams(it) } ?: "\u2014", stringResource(R.string.macro_fiber_short))
    }
}

@Composable
private fun NutrientCell(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(label, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, textAlign = TextAlign.Center)
    }
}
