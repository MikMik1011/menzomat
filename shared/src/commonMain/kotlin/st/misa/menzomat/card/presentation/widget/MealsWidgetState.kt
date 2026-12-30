package st.misa.menzomat.card.presentation.widget

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.withIndex
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atTime
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.MealsToday
import st.misa.menzomat.card.domain.model.mealsLeftToBuy
import st.misa.menzomat.card.domain.model.mealsToday
import st.misa.menzomat.card.domain.model.nextMonthMeals
import st.misa.menzomat.card.domain.model.MealSchedule
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.card.domain.model.UpcomingMeal
import st.misa.menzomat.card.domain.model.nextMeal
import st.misa.menzomat.card.domain.profile.DecodedDump
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.card.domain.profile.StoredCard
import st.misa.menzomat.card.domain.profile.StoredCardDecoder
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.history.domain.repository.SavedCardRepository

/** What the home-screen widget shows. Never anything personal: a home screen is visible to anyone. */
sealed interface MealsWidgetState {
    data object NoCard : MealsWidgetState

    data object Unrecognized : MealsWidgetState

    data class Meals(
        /** The month the meals count for: the card's own, or this one when they carried over or were bought ahead. */
        val balanceMonth: YearMonth?,
        val meals: MealBalance,
        val cashRsd: Int?,
        /** The meals no longer count. Cash is a balance, so it stays. */
        val isExpired: Boolean,
        val nextMeal: UpcomingMeal?,
        /** Null outside the card's own month, as in the app. */
        val mealsLeftToBuy: MealBalance? = null,
        /** Null when there is nothing to show, as in the app. */
        val nextMonthMeals: MealBalance? = null,
        /** When [nextMonthMeals] appears later this month without the card changing; null when it does not. */
        val nextMonthShownAt: LocalDateTime? = null,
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
            fun nextMonthOn(day: LocalDate) = nextMonthMeals(card, meals, profile.nextMonthOnSaleFrom, day)
            val nextMonth = nextMonthOn(now.date)
            MealsWidgetState.Meals(
                balanceMonth = meals.month,
                meals = meals.meals,
                cashRsd = card.cashBalanceRsd,
                isExpired = meals is MealsToday.Expired,
                nextMeal = nextMeal(profile.mealSchedule ?: MealSchedule.DEFAULT, now),
                mealsLeftToBuy = mealsLeftToBuy(card, meals),
                nextMonthMeals = nextMonth,
                // A short month may not have the day at all.
                nextMonthShownAt = now.date.yearMonth.days.firstOrNull { it.day == profile.nextMonthOnSaleFrom }
                    ?.takeIf { nextMonth == null && it > now.date && nextMonthOn(it) != null }
                    ?.atTime(LocalTime(0, 0)),
            )
        }
    }
}

/**
 * When the widget changes with nothing else changing: the shown meal is no longer served, next month's meals go on
 * sale, or a new month starts and the meals may carry over or expire. Null when nothing on it depends on the clock.
 */
fun MealsWidgetState.refreshAt(now: LocalDateTime): LocalDateTime? = when (this) {
    is MealsWidgetState.Meals -> {
        val nextMonthStart = now.date.yearMonth.plusMonth().firstDay.atTime(LocalTime(0, 0))
        listOfNotNull(nextMeal?.endsAt, nextMonthShownAt, nextMonthStart).min()
    }
    MealsWidgetState.NoCard, MealsWidgetState.Unrecognized -> null
}

/** Everything the widget is drawn from apart from the clock. A new value means the widget must be redrawn. */
data class WidgetInput(val stored: StoredCard, val themeMode: ThemeMode, val useDynamicColor: Boolean)

/**
 * The widget shows the saved card read last: neither a card that is not saved nor opening another saved one takes its
 * place. While no card is saved, it shows the last one read, as the app does. Until the saved cards answer there is no
 * input, since that card may not be saved: a placed widget stays as it is. Never collects [CardRepository.scans], which
 * would start the NFC reader.
 */
fun widgetInputs(
    cards: CardRepository,
    savedCards: SavedCardRepository,
    settings: SettingsRepository,
    resolver: ProfileResolver,
): Flow<WidgetInput> {
    val card = combine(cards.lastDump, savedCards.lastRead) { last, lastSaved -> lastSaved ?: last }
    return combine(
        StoredCardDecoder(card, settings, resolver).storedCard,
        settings.settings.map { it.themeMode to it.useDynamicColor }.distinctUntilChanged(),
    ) { stored, (themeMode, useDynamicColor) -> WidgetInput(stored, themeMode, useDynamicColor) }
        .distinctUntilChanged()
}

/**
 * The inputs that placed widgets still have to be redrawn for, when the app started at [startedAtEpochMillis]. They
 * already show the first one, unless its card was read since: a tapped card starts the app, and can be read before the
 * saved cards answer.
 */
fun Flow<WidgetInput>.notShownYet(startedAtEpochMillis: Long): Flow<WidgetInput> = withIndex()
    .filter { (index, input) ->
        val card = input.stored.decoded?.dump
        index > 0 || (card != null && card.readAtEpochMillis >= startedAtEpochMillis)
    }
    .map { (_, input) -> input }
