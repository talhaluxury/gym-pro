package com.gympro.app.presentation.screens.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.NutritionInput
import com.gympro.app.domain.model.Food
import com.gympro.app.domain.model.MealKeys
import com.gympro.app.domain.model.Nutrients
import com.gympro.app.domain.model.ServingUnit
import com.gympro.app.domain.usecase.AddMealEntryUseCase
import com.gympro.app.domain.usecase.DeleteMealEntryUseCase
import com.gympro.app.domain.usecase.GetFoodUseCase
import com.gympro.app.domain.usecase.GetMealEntryUseCase
import com.gympro.app.domain.usecase.UpdateMealEntryUseCase
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.CustomTextField
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.presentation.screens.MealType
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Food details + "add to meal" / "edit entry" in one screen: pick the meal, the serving unit and a quantity and the
 * nutrition updates live. With [entryId] > 0 it edits that logged entry instead of adding a new one.
 */
@HiltViewModel
class FoodDetailViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val getFood: GetFoodUseCase,
    private val getEntry: GetMealEntryUseCase,
    private val addEntry: AddMealEntryUseCase,
    private val updateEntry: UpdateMealEntryUseCase,
    private val deleteEntry: DeleteMealEntryUseCase
) : ViewModel() {
    private val foodId: Long = handle.get<Long>(Routes.ARG_FOOD_ID) ?: 0L
    val entryId: Long = handle.get<Long>(Routes.ARG_ENTRY_ID) ?: 0L
    private val epochDayArg: Long = handle.get<Long>(Routes.ARG_DATE) ?: Routes.NO_DATE
    val isEditing: Boolean get() = entryId > 0L

    var food by mutableStateOf<Food?>(null)
        private set
    var notFound by mutableStateOf(false)
        private set
    var meal by mutableStateOf(MealKeys.BREAKFAST)
        private set
    var unit by mutableStateOf(ServingUnit.G)
        private set
    var quantityText by mutableStateOf("")
        private set
    var showError by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val loaded = runCatching { getFood(foodId) }.getOrNull()
            if (loaded == null) {
                notFound = true
                return@launch
            }
            food = loaded
            val requestedMeal = handle.get<String>(Routes.ARG_MEAL)
            meal = if (MealKeys.isValid(requestedMeal)) requestedMeal!! else defaultMealForNow()
            if (entryId > 0L) {
                val entry = runCatching { getEntry(entryId) }.getOrNull()
                if (entry != null) {
                    meal = entry.mealType
                    unit = if (entry.unit in loaded.unitOptions()) entry.unit else loaded.servingUnit
                    quantityText = formatQuantity(entry.quantity)
                    return@launch
                }
            }
            unit = loaded.servingUnit
            quantityText = formatQuantity(loaded.servingSize)
        }
    }

    private fun defaultMealForNow(): String {
        val hour = java.time.LocalTime.now().hour
        return when {
            hour < 11 -> MealKeys.BREAKFAST
            hour < 16 -> MealKeys.LUNCH
            hour < 21 -> MealKeys.DINNER
            else -> MealKeys.SNACK
        }
    }

    val quantity: Float? get() = NutritionInput.parseNonNegative(quantityText)?.takeIf { it > 0f && it <= MAX_QUANTITY }

    /** Nutrition for the current quantity + unit, or null while the quantity is empty / invalid. */
    val nutrients: Nutrients? get() = quantity?.let { q -> food?.nutrientsFor(q, unit) }

    @JvmName("updateQuantityText") fun setQuantityText(text: String) { quantityText = text.take(10); showError = false }
    fun selectMeal(key: String) { meal = key }
    fun selectUnit(u: ServingUnit) {
        val f = food ?: return
        val q = quantity
        if (q != null && u != unit) {
            // Keep the same real amount when switching units (1 cup of rice -> 160 g), rounded for readability.
            val base = f.baseAmountFor(q, unit)
            val converted = if (u == f.baseUnit) base else if (f.unitBaseAmount > 0f) base / f.unitBaseAmount else q
            quantityText = formatQuantity(Math.round(converted * 100f) / 100f)
        }
        unit = u
        showError = false
    }

    fun save(onDone: () -> Unit) {
        val q = quantity
        val f = food
        if (q == null || f == null) {
            showError = true
            return
        }
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            val ok = runCatching {
                if (isEditing) updateEntry(entryId, meal, q, unit)
                else addEntry(f.id, meal, q, unit, if (epochDayArg == Routes.NO_DATE) NutritionDates.today() else epochDayArg)
            }.getOrDefault(false)
            isSaving = false
            if (ok) onDone() else showError = true
        }
    }

    fun delete(onDone: () -> Unit) {
        if (!isEditing) return
        viewModelScope.launch {
            runCatching { deleteEntry(entryId) }
            onDone()
        }
    }

    private companion object {
        const val MAX_QUANTITY = 100_000f
    }
}

@Composable
fun FoodDetailScreen(onBack: () -> Unit, onDone: () -> Unit = onBack, vm: FoodDetailViewModel = hiltViewModel()) {
    val urdu = isUrdu()
    val food = vm.food
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        GymTopBar(
            if (vm.isEditing) stringResource(R.string.entry_edit_title) else stringResource(R.string.food_details_title),
            onBack = onBack
        )
        when {
            vm.notFound -> Text(
                stringResource(R.string.food_not_found), style = MaterialTheme.typography.bodyLarge,
                color = GymColors.TextSecondary, modifier = Modifier.padding(24.dp)
            )
            food == null -> LoadingState()
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FoodHeader(food, urdu)
                QuantitySection(vm, food)
                NutritionForSelection(vm, food)
                PerHundred(food)
                Spacer(Modifier.height(4.dp))
                PrimaryButton(
                    if (vm.isEditing) stringResource(R.string.action_save) else stringResource(R.string.entry_add),
                    onClick = { vm.save(onDone) }, loading = vm.isSaving, leadingIcon = Icons.Filled.Check
                )
                if (vm.isEditing) {
                    SecondaryButton(stringResource(R.string.action_delete), onClick = { confirmDelete = true }, leadingIcon = Icons.Filled.Delete)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.meal_delete_title),
            message = stringResource(R.string.meal_delete_message, food?.displayName(urdu) ?: ""),
            confirmText = stringResource(R.string.action_delete),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = { confirmDelete = false; vm.delete(onDone) },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun FoodHeader(food: Food, urdu: Boolean) {
    GymSurfaceCard {
        Text(food.displayName(urdu), style = MaterialTheme.typography.headlineSmall)
        val other = if (urdu) food.name else food.nameUr
        if (!other.isNullOrBlank()) Text(other, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        Spacer(Modifier.height(8.dp))
        if (food.isApproximate) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ApproxBadge()
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.food_approx_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        } else {
            Text(stringResource(R.string.food_user_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }
    }
}

@Composable
private fun QuantitySection(vm: FoodDetailViewModel, food: Food) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(stringResource(R.string.entry_meal))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MealType.values().forEach { m ->
                ChoicePill(stringResource(m.labelRes), vm.meal == m.key, { vm.selectMeal(m.key) }, Modifier.weight(1f))
            }
        }
        SectionHeader(stringResource(R.string.entry_serving))
        val options = food.unitOptions()
        if (options.size > 1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { u ->
                    ChoicePill(stringResource(u.labelRes()), vm.unit == u, { vm.selectUnit(u) }, Modifier.weight(1f))
                }
            }
            if (food.servingUnit != food.baseUnit) {
                Text(
                    stringResource(
                        R.string.entry_unit_equals, stringResource(food.servingUnit.labelRes()),
                        formatQuantity(food.unitBaseAmount), stringResource(food.baseUnit.labelRes())
                    ),
                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                )
            }
        }
        CustomTextField(
            value = vm.quantityText, onValueChange = vm::setQuantityText,
            label = stringResource(R.string.entry_quantity), suffix = stringResource(vm.unit.labelRes()),
            keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done,
            errorText = if (vm.showError && vm.quantity == null) stringResource(R.string.error_quantity) else null
        )
    }
}

@Composable
private fun NutritionForSelection(vm: FoodDetailViewModel, food: Food) {
    val n = vm.nutrients
    GymSurfaceCard {
        Text(stringResource(R.string.entry_nutrition_for_amount), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        if (n != null) {
            NutrientRow(n)
            if (n.fiber == null) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.macro_fiber_no_data), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
        } else {
            Text(stringResource(R.string.entry_enter_quantity), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        }
    }
}

@Composable
private fun PerHundred(food: Food) {
    GymSurfaceCard {
        Text(
            stringResource(R.string.food_per_100, stringResource(food.baseUnit.labelRes())),
            style = MaterialTheme.typography.titleSmall, color = GymColors.TextSecondary
        )
        Spacer(Modifier.height(8.dp))
        NutrientRow(food.per100)
    }
}
