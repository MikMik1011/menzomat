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
import st.misa.menzomat.card.domain.model.MealsToday
import st.misa.menzomat.card.domain.model.mealsToday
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
        /** The month the meals count for: the card's own, or this one when they carried over. */
        val balanceMonth: YearMonth?,
        val meals: MealBalance,
        val cashRsd: Int?,
        /** The meals no longer count. Cash is a balance, so it stays. */
        val isExpired: Boolean,
        val nextMeal: UpcomingMeal?,
        /** Null outside the card's own month, as in the app. */
        val mealsLeftToBuy: MealBalance? = null,
        /** Null when there are none or outside the card's own month, as in the app. */
        val nextMonthMeals: MealBalance? = null,
    ) : MealsWidgetState
}

/** The widget for the stored card at [now]. A recognized card without meal balances has nothing to show, like an unrecognized one. */
fun mealsWidgetState(decoded: DecodedDump?, now: LocalDateTime): MealsWidgetState = when (decoded) {
    null -> MealsWidgetState.NoCard
    is DecodedDump.Unrecognized -> MealsWidgetState.Unrecognized
    is DecodedDump.Recognized -> {
        val card = decoded.card
        val profile = decoded.resolution.profile
        val meals = mealsToday(card, profile.carriesMealsOver, now.date)
        if (meals == null) {
            MealsWidgetState.Unrecognized
        } else {
            val isCurrent = meals is MealsToday.Current
            MealsWidgetState.Meals(
                balanceMonth = if (meals is MealsToday.CarriedOver) meals.from.plusMonth() else card.balanceMonth,
                meals = meals.meals,
                cashRsd = card.cashBalanceRsd,
                isExpired = meals is MealsToday.Expired,
                nextMeal = nextMeal(profile.mealSchedule ?: MealSchedule.DEFAULT, now),
                mealsLeftToBuy = card.mealsLeftToBuy?.takeIf { isCurrent },
                nextMonthMeals = card.nextMonthMeals?.takeIf { isCurrent && !it.isEmpty },
            )
        }
    }
}

/**
 * When the widget changes with nothing else changing: the shown meal is no longer served, or a new month starts and
 * the meals may carry over or expire. Null when nothing on it depends on the clock.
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
