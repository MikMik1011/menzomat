package st.misa.menzomat.card.presentation.widget

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atTime
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.MealSchedule
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.card.domain.model.UpcomingMeal
import st.misa.menzomat.card.domain.model.nextMeal
import st.misa.menzomat.card.domain.profile.DecodedDump
import st.misa.menzomat.card.domain.profile.StoredCard
import st.misa.menzomat.card.domain.profile.StoredCardDecoder
import st.misa.menzomat.card.domain.repository.SettingsRepository

/** What the home-screen widget shows. Never anything personal: a home screen is visible to anyone. */
sealed interface MealsWidgetState {
    data object NoCard : MealsWidgetState

    data object Unrecognized : MealsWidgetState

    data class Meals(
        val balanceMonth: YearMonth?,
        val meals: MealBalance,
        val cashRsd: Int?,
        /** The card's month is over, so its meals no longer count. Cash is a balance and stays. */
        val isMonthOver: Boolean,
        val nextMeal: UpcomingMeal?,
        val mealsLeftToBuy: MealBalance? = null,
        /** Null when there are none, as the app leaves the row out. */
        val nextMonthMeals: MealBalance? = null,
    ) : MealsWidgetState
}

/** The widget for the stored card at [now]. A recognized card without meal balances has nothing to show, like an unrecognized one. */
fun mealsWidgetState(decoded: DecodedDump?, now: LocalDateTime): MealsWidgetState = when (decoded) {
    null -> MealsWidgetState.NoCard
    is DecodedDump.Unrecognized -> MealsWidgetState.Unrecognized
    is DecodedDump.Recognized -> {
        val card = decoded.card
        val meals = card.meals
        if (meals == null) {
            MealsWidgetState.Unrecognized
        } else {
            val schedule = decoded.resolution.profile.mealSchedule ?: MealSchedule.DEFAULT
            MealsWidgetState.Meals(
                balanceMonth = card.balanceMonth,
                meals = meals,
                cashRsd = card.cashBalanceRsd,
                isMonthOver = card.balanceMonth?.let { it < now.date.yearMonth } ?: false,
                nextMeal = nextMeal(schedule, now),
                mealsLeftToBuy = card.mealsLeftToBuy,
                nextMonthMeals = card.nextMonthMeals?.takeIf { !it.isEmpty },
            )
        }
    }
}

/**
 * When the widget changes with nothing else changing: the shown meal is no longer served, or a new month starts and
 * the card's month may be over. Null when nothing on it depends on the clock.
 */
fun MealsWidgetState.refreshAt(now: LocalDateTime): LocalDateTime? = when (this) {
    is MealsWidgetState.Meals -> {
        val nextMonthStart = now.date.yearMonth.plusMonth().firstDay.atTime(LocalTime(0, 0))
        listOfNotNull(nextMeal?.endsAt, nextMonthStart).min()
    }
    MealsWidgetState.NoCard, MealsWidgetState.Unrecognized -> null
}

/** Everything the widget is drawn from apart from the clock. A new value means the widget must be redrawn. */
data class WidgetInput(val stored: StoredCard, val themeMode: ThemeMode, val useDynamicColor: Boolean)

fun widgetInputs(decoder: StoredCardDecoder, settings: SettingsRepository): Flow<WidgetInput> = combine(
    decoder.storedCard,
    settings.settings.map { it.themeMode to it.useDynamicColor }.distinctUntilChanged(),
) { stored, (themeMode, useDynamicColor) -> WidgetInput(stored, themeMode, useDynamicColor) }
    .distinctUntilChanged()
