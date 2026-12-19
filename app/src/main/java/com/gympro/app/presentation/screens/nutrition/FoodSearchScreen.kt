package com.gympro.app.presentation.screens.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.model.Food
import com.gympro.app.domain.model.FoodCategory
import com.gympro.app.domain.usecase.DeleteCustomFoodUseCase
import com.gympro.app.domain.usecase.ObserveFoodsUseCase
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.CustomTextField
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.presentation.screens.MealType
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Search over the offline food database (English or Urdu names), filtered by category. null list = loading. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FoodSearchViewModel @Inject constructor(
    private val handle: SavedStateHandle,
    observeFoods: ObserveFoodsUseCase,
    private val deleteCustomFood: DeleteCustomFoodUseCase
) : ViewModel() {
    val mealKey: String? = handle.get<String>(Routes.ARG_MEAL)?.takeIf { it.isNotBlank() }
    val epochDay: Long = handle.get<Long>(Routes.ARG_DATE) ?: Routes.NO_DATE

    val query: StateFlow<String> = handle.getStateFlow(KEY_QUERY, "")
    val category: StateFlow<String?> = handle.getStateFlow<String?>(KEY_CATEGORY, null)

    val foods: StateFlow<List<Food>?> = combine(query, category) { q, c -> q to c }
        .flatMapLatest { (q, c) ->
            observeFoods(q, c).map<List<Food>, List<Food>?> { it }.catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setQuery(q: String) { handle[KEY_QUERY] = q }
    fun selectCategory(key: String?) { handle[KEY_CATEGORY] = key }

    fun delete(foodId: Long) {
        viewModelScope.launch { runCatching { deleteCustomFood(foodId) } }
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_CATEGORY = "category"
    }
}

private val filterCategories = listOf(
    FoodCategory.CUSTOM, FoodCategory.DISHES, FoodCategory.GRAINS, FoodCategory.PROTEIN, FoodCategory.DAIRY,
    FoodCategory.LEGUMES, FoodCategory.VEGETABLES, FoodCategory.FRUITS, FoodCategory.NUTS, FoodCategory.SNACKS,
    FoodCategory.BEVERAGES, FoodCategory.FATS
)

@Composable
fun FoodSearchScreen(
    onBack: () -> Unit,
    onOpenFood: (foodId: Long, mealKey: String?, epochDay: Long) -> Unit,
    onCreateCustom: () -> Unit,
    onEditCustom: (foodId: Long) -> Unit,
    vm: FoodSearchViewModel = hiltViewModel()
) {
    val query by vm.query.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val foods by vm.foods.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<Food?>(null) }
    val urdu = isUrdu()
    val meal = MealType.fromKey(vm.mealKey)

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.qa_add_food), onBack = onBack)
        if (meal != null) {
            Text(
                stringResource(R.string.food_adding_to, stringResource(meal.labelRes)),
                style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        CustomTextField(
            value = query, onValueChange = vm::setQuery, label = stringResource(R.string.food_search_hint),
            modifier = Modifier.padding(horizontal = 20.dp), leadingIcon = Icons.Filled.Search, imeAction = ImeAction.Search
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
            item { ChoicePill(stringResource(R.string.filter_all), category == null, { vm.selectCategory(null) }) }
            items(filterCategories) { c ->
                ChoicePill(stringResource(c.labelRes()), category == c.name, { vm.selectCategory(c.name) })
            }
        }
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            stringResource(R.string.custom_food_create), onClick = onCreateCustom, leadingIcon = Icons.Filled.Add,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(12.dp))
        val rows = foods
        when {
            rows == null -> LoadingState()
            rows.isEmpty() -> EmptyState(
                title = stringResource(R.string.food_empty_title), body = stringResource(R.string.food_empty_body),
                icon = Icons.Filled.Restaurant
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(rows, key = { it.id }) { food ->
                    FoodRow(
                        food = food, urdu = urdu,
                        onClick = { onOpenFood(food.id, vm.mealKey, vm.epochDay) },
                        onEdit = { onEditCustom(food.id) },
                        onDelete = { pendingDelete = food }
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    pendingDelete?.let { food ->
        ConfirmationDialog(
            title = stringResource(R.string.custom_food_delete_title),
            message = stringResource(R.string.custom_food_delete_message, food.displayName(urdu)),
            confirmText = stringResource(R.string.action_delete),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = { vm.delete(food.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun FoodRow(food: Food, urdu: Boolean, onClick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val serving = food.defaultServing()
    GymSurfaceCard(onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(food.displayName(urdu), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                // Show the other language underneath so a search in either language is recognisable.
                val other = if (urdu) food.name else food.nameUr
                if (!other.isNullOrBlank()) {
                    Text(other, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    stringResource(
                        R.string.food_row_line, formatKcal(serving.kcal), formatQuantity(food.servingSize), stringResource(food.servingUnit.labelRes())
                    ),
                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                )
            }
            if (food.isApproximate) ApproxBadge()
            if (food.isCustom) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit), tint = GymColors.TextSecondary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = GymColors.TextSecondary)
                }
            }
        }
    }
}
