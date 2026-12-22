package st.misa.menzomat.history.presentation.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.meal_times
import st.misa.menzomat.shared.resources.meals_breakfast
import st.misa.menzomat.shared.resources.meals_dinner
import st.misa.menzomat.shared.resources.meals_lunch

@Composable
internal fun mealName(meal: Meal): String = stringResource(
    when (meal) {
        Meal.Breakfast -> Res.string.meals_breakfast
        Meal.Lunch -> Res.string.meals_lunch
        Meal.Dinner -> Res.string.meals_dinner
    },
)

/** "Lunch ×1 · Dinner ×2", without the meals there are none of. */
@Composable
internal fun mealsText(meals: MealBalance): String =
    Meal.entries.filter { meals[it] > 0 }
        .map { stringResource(Res.string.meal_times, mealName(it), meals[it]) }
        .joinToString(" · ")
