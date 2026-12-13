package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NoMeals
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.MealsToday
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.meals_carried_over
import st.misa.menzomat.shared.resources.meals_expired
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTone

/** Meals carried over from last month, or expired; nothing for the current month's or when there are none. */
@Composable
internal fun MealsNotice(meals: MealsToday) {
    if (meals.meals.isEmpty) return
    when (meals) {
        is MealsToday.Current, is MealsToday.BoughtAhead -> Unit
        is MealsToday.CarriedOver ->
            Notice(stringResource(Res.string.meals_carried_over), Icons.Rounded.EventRepeat, NoticeTone.Neutral)
        is MealsToday.Expired ->
            Notice(stringResource(Res.string.meals_expired), Icons.Rounded.NoMeals, NoticeTone.Warning)
    }
}
