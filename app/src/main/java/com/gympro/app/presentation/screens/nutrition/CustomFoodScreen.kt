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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.NutritionInput
import com.gympro.app.domain.model.CustomFoodDraft
import com.gympro.app.domain.model.ServingUnit
import com.gympro.app.domain.usecase.DeleteCustomFoodUseCase
import com.gympro.app.domain.usecase.GetFoodUseCase
import com.gympro.app.domain.usecase.SaveCustomFoodUseCase
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.CustomTextField
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Create or edit one of the user's own foods. Everything is stored locally, so custom foods work offline. */
@HiltViewModel
class CustomFoodViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val getFood: GetFoodUseCase,
    private val saveFood: SaveCustomFoodUseCase,
    private val deleteFood: DeleteCustomFoodUseCase
) : ViewModel() {
    private val foodId: Long = handle.get<Long>(Routes.ARG_FOOD_ID) ?: 0L
    val isEditing: Boolean get() = foodId > 0L

    var name by mutableStateOf("")
        private set
    var nameUr by mutableStateOf("")
        private set
    var servingQty by mutableStateOf("100")
        private set
    var unit by mutableStateOf(ServingUnit.G)
        private set
    var calories by mutableStateOf("")
        private set
    var protein by mutableStateOf("")
        private set
    var carbs by mutableStateOf("")
        private set
    var fat by mutableStateOf("")
        private set
    var fiber by mutableStateOf("")
        private set
    var showErrors by mutableStateOf(false)
        private set
    var saveFailed by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var isLoaded by mutableStateOf(foodId == 0L)
        private set

    init {
        if (foodId > 0L) {
            viewModelScope.launch {
                val f = runCatching { getFood(foodId) }.getOrNull()
                if (f != null && f.isCustom) {
                    // Show the values for one serving, exactly as the user typed them.
                    val perServing = f.defaultServing()
                    name = f.name
                    nameUr = f.nameUr.orEmpty()
                    unit = f.servingUnit
                    servingQty = formatQuantity(f.servingSize)
                    calories = formatQuantity(round2(perServing.kcal))
                    protein = formatQuantity(round2(perServing.protein))
                    carbs = formatQuantity(round2(perServing.carbs))
                    fat = formatQuantity(round2(perServing.fat))
                    fiber = perServing.fiber?.let { formatQuantity(round2(it)) }.orEmpty()
                }
                isLoaded = true
            }
        }
    }

    private fun round2(v: Float) = Math.round(v * 100f) / 100f

    @JvmName("updateName") fun setName(v: String) { name = v.take(60); saveFailed = false }
    @JvmName("updateNameUr") fun setNameUr(v: String) { nameUr = v.take(60) }
    @JvmName("updateServingQty") fun setServingQty(v: String) { servingQty = v.take(8); saveFailed = false }
    @JvmName("updateUnit") fun setUnit(u: ServingUnit) { unit = u }
    @JvmName("updateCalories") fun setCalories(v: String) { calories = v.take(8); saveFailed = false }
    @JvmName("updateProtein") fun setProtein(v: String) { protein = v.take(8) }
    @JvmName("updateCarbs") fun setCarbs(v: String) { carbs = v.take(8) }
    @JvmName("updateFat") fun setFat(v: String) { fat = v.take(8) }
    @JvmName("updateFiber") fun setFiber(v: String) { fiber = v.take(8) }

    // null = empty or invalid. Protein / carbs / fat / fibre are optional and count as 0 (fibre: no data) when empty.
    val servingQtyValue: Float? get() = NutritionInput.parseNonNegative(servingQty)?.takeIf { it > 0f }
    val caloriesValue: Float? get() = NutritionInput.parseNonNegative(calories)
    private fun optional(text: String): Float? = if (text.isBlank()) 0f else NutritionInput.parseNonNegative(text)
    val proteinValue: Float? get() = optional(protein)
    val carbsValue: Float? get() = optional(carbs)
    val fatValue: Float? get() = optional(fat)
    val fiberValue: Float? get() = if (fiber.isBlank()) null else NutritionInput.parseNonNegative(fiber)

    val nameError: Boolean get() = showErrors && name.isBlank()
    val servingError: Boolean get() = showErrors && servingQtyValue == null
    val caloriesError: Boolean get() = showErrors && caloriesValue == null
    fun optionalError(text: String): Boolean = showErrors && text.isNotBlank() && NutritionInput.parseNonNegative(text) == null

    fun save(onDone: () -> Unit) {
        val valid = name.isNotBlank() && servingQtyValue != null && caloriesValue != null &&
            proteinValue != null && carbsValue != null && fatValue != null &&
            (fiber.isBlank() || fiberValue != null)
        if (!valid) {
            showErrors = true
            return
        }
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            val result = runCatching {
                saveFood(
                    CustomFoodDraft(
                        id = foodId, name = name, nameUr = nameUr.ifBlank { null },
                        servingQuantity = servingQtyValue!!, servingUnit = unit,
                        calories = caloriesValue!!, protein = proteinValue!!, carbs = carbsValue!!, fat = fatValue!!,
                        fiber = fiberValue
                    )
                )
            }.getOrNull()
            isSaving = false
            if (result is SaveCustomFoodUseCase.Result.Saved) onDone() else { saveFailed = true; showErrors = true }
        }
    }

    fun delete(onDone: () -> Unit) {
        if (!isEditing) return
        viewModelScope.launch {
            runCatching { deleteFood(foodId) }
            onDone()
        }
    }
}

private val customUnits = listOf(
    ServingUnit.G, ServingUnit.ML, ServingUnit.PIECE, ServingUnit.CUP, ServingUnit.BOWL, ServingUnit.PLATE,
    ServingUnit.SLICE, ServingUnit.GLASS, ServingUnit.TBSP, ServingUnit.TSP, ServingUnit.HANDFUL, ServingUnit.SCOOP
)

@Composable
fun CustomFoodScreen(onBack: () -> Unit, vm: CustomFoodViewModel = hiltViewModel()) {
    var confirmDelete by remember { mutableStateOf(false) }
    val required = stringResource(R.string.error_required)
    val invalid = stringResource(R.string.error_number)

    Column(Modifier.fillMaxSize()) {
        GymTopBar(
            if (vm.isEditing) stringResource(R.string.custom_food_edit) else stringResource(R.string.custom_food_create),
            onBack = onBack
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CustomTextField(
                vm.name, vm::setName, stringResource(R.string.custom_food_name),
                errorText = if (vm.nameError) required else null
            )
            CustomTextField(vm.nameUr, vm::setNameUr, stringResource(R.string.custom_food_name_ur))

            SectionHeader(stringResource(R.string.custom_food_serving))
            Text(stringResource(R.string.custom_food_serving_hint), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                items(customUnits) { u -> ChoicePill(stringResource(u.labelRes()), vm.unit == u, { vm.setUnit(u) }) }
            }
            CustomTextField(
                vm.servingQty, vm::setServingQty, stringResource(R.string.custom_food_serving_qty),
                suffix = stringResource(vm.unit.labelRes()), keyboardType = KeyboardType.Decimal,
                errorText = if (vm.servingError) invalid else null
            )

            SectionHeader(stringResource(R.string.custom_food_nutrition))
            CustomTextField(
                vm.calories, vm::setCalories, stringResource(R.string.diet_calories),
                suffix = stringResource(R.string.unit_kcal), keyboardType = KeyboardType.Decimal,
                errorText = if (vm.caloriesError) invalid else null
            )
            CustomTextField(
                vm.protein, vm::setProtein, stringResource(R.string.macro_protein), suffix = stringResource(R.string.unit_g),
                keyboardType = KeyboardType.Decimal, errorText = if (vm.optionalError(vm.protein)) invalid else null
            )
            CustomTextField(
                vm.carbs, vm::setCarbs, stringResource(R.string.macro_carbs), suffix = stringResource(R.string.unit_g),
                keyboardType = KeyboardType.Decimal, errorText = if (vm.optionalError(vm.carbs)) invalid else null
            )
            CustomTextField(
                vm.fat, vm::setFat, stringResource(R.string.macro_fat), suffix = stringResource(R.string.unit_g),
                keyboardType = KeyboardType.Decimal, errorText = if (vm.optionalError(vm.fat)) invalid else null
            )
            CustomTextField(
                vm.fiber, vm::setFiber, stringResource(R.string.macro_fiber), suffix = stringResource(R.string.unit_g),
                keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done,
                errorText = if (vm.optionalError(vm.fiber)) invalid else null
            )
            Text(stringResource(R.string.custom_food_optional_hint), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)

            if (vm.saveFailed) {
                Text(stringResource(R.string.custom_food_save_failed), style = MaterialTheme.typography.bodyMedium, color = GymColors.Error)
            }
            Spacer(Modifier.height(4.dp))
            PrimaryButton(stringResource(R.string.action_save), onClick = { vm.save(onBack) }, loading = vm.isSaving, leadingIcon = Icons.Filled.Check)
            if (vm.isEditing) {
                SecondaryButton(stringResource(R.string.action_delete), onClick = { confirmDelete = true }, leadingIcon = Icons.Filled.Delete)
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.custom_food_delete_title),
            message = stringResource(R.string.custom_food_delete_message, vm.name),
            confirmText = stringResource(R.string.action_delete),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = { confirmDelete = false; vm.delete(onBack) },
            onDismiss = { confirmDelete = false }
        )
    }
}
