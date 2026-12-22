package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.plusMonth
import kotlinx.datetime.toLocalDateTime
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.ScanNumbers

val CARD_TIME_ZONE: TimeZone = TimeZone.of("Europe/Belgrade")

/** What the transaction counter rises by for a meal. A top-up adds 2. */
private const val COUNTER_PER_MEAL = 3

/**
 * What is left of the counter's rise when it can only be top-ups: none, one or two. From 5 on it can also be
 * a meal with its top-up.
 */
private val ONLY_TOP_UPS = setOf(0, 2, 4)

/** What was eaten between two scans. */
internal data class NewMeals(
    /** Shown by the later scan's last transaction, so eaten on its date. */
    val shown: MealBalance,
    /** No longer shown there, because a new day or a top-up started it over. */
    val hidden: MealBalance,
    /** A top-up in between, so [hidden] can be from the transaction's own date too. */
    val hadTopUp: Boolean,
    /** False when more may have been eaten. */
    val isComplete: Boolean,
)

/** Meals eaten on one of [days]; dated when that is a single day. */
data class MealRecord(val days: LocalDateRange, val meals: MealBalance) {
    val isDated: Boolean get() = days.isSingleDay
}

/** A meal that may have been eaten on any of [days] without being known for that day. */
data class PossibleMeal(val meal: Meal, val days: LocalDateRange)

internal data class DatedMeals(
    /** Undated meals share one record. */
    val records: List<MealRecord>,
    /** Each undated meal over the days it could be from, and every meal when some could not be told. */
    val possible: List<PossibleMeal>,
)

/**
 * Null when a last transaction or its date is missing: such a scan is left out. [carriesOver] is the city's
 * `CardProfile.carriesMealsOver`: there the balance goes on in a new month, so it still tells what was eaten.
 */
internal fun newMeals(before: ScanNumbers, after: ScanNumbers, carriesOver: Boolean): NewMeals? {
    val dateBefore = before.lastTransactionDate ?: return null
    val mealsBefore = before.lastTransactionMeals ?: return null
    val date = after.lastTransactionDate ?: return null
    val meals = after.lastTransactionMeals ?: return null

    val growth = meals - mealsBefore
    val proven = if (date == dateBefore && Meal.entries.all { growth[it] >= 0 }) growth else meals
    val rise = after.counter - before.counter
    if (rise == COUNTER_PER_MEAL * proven.total) return countedMeals(proven, isComplete = true)

    val eaten = eatenByBalances(before, after, carriesOver)
    if (eaten != null && Meal.entries.all { eaten[it] >= proven[it] }) {
        val rest = rise - COUNTER_PER_MEAL * eaten.total
        // Meals bought and eaten before a new month leave no trace in the balances, only in the counter.
        val isExplained = if (before.balanceMonth == after.balanceMonth) rest >= 0 && rest % 2 == 0 else rest in ONLY_TOP_UPS
        if (isExplained) {
            val shown = mealBalance { minOf(eaten[it], meals[it]) }
            return NewMeals(shown, hidden = eaten - shown, hadTopUp = rest > 0, isComplete = true)
        }
    }

    val rest = rise - COUNTER_PER_MEAL * meals.total
    return when {
        rest >= 0 -> countedMeals(meals, isComplete = rest in ONLY_TOP_UPS)
        rise > COUNTER_PER_MEAL * proven.total -> countedMeals(proven, isComplete = false)
        else -> countedMeals(MealBalance.NONE, isComplete = false)
    }
}

private fun countedMeals(shown: MealBalance, isComplete: Boolean) =
    NewMeals(shown, hidden = MealBalance.NONE, hadTopUp = false, isComplete = isComplete)

/**
 * A meal lowers the balance, and buying one raises it and lowers left to buy. Null when the two scans cannot
 * be compared that way: left to buy starts over with every month, at one of each meal a day.
 */
private fun eatenByBalances(before: ScanNumbers, after: ScanNumbers, carriesOver: Boolean): MealBalance? {
    val monthBefore = before.balanceMonth ?: return null
    val month = after.balanceMonth ?: return null
    val leftBefore = when {
        month == monthBefore -> before.leftToBuy
        carriesOver && month == monthBefore.plusMonth() -> mealBalance { month.numberOfDays }
        else -> null
    } ?: return null
    val bought = leftBefore - (after.leftToBuy ?: return null)
    if (Meal.entries.any { bought[it] < 0 }) return null
    return before.balance - after.balance + bought
}

/**
 * [countedOn] is what the history already has for a day. Asked for the day from which [before] was last seen, it can
 * have more than [before] shows, from scans before that, or less, when [before] shows meals that were not counted.
 */
internal fun dateMeals(
    meals: NewMeals,
    before: SavedScan,
    after: SavedScan,
    zone: TimeZone = CARD_TIME_ZONE,
    countedOn: (LocalDate) -> MealBalance,
): DatedMeals {
    val dateBefore = requireNotNull(before.numbers.lastTransactionDate) { "newMeals leaves such a scan out" }
    val mealsBefore = requireNotNull(before.numbers.lastTransactionMeals) { "newMeals leaves such a scan out" }
    val date = requireNotNull(after.numbers.lastTransactionDate) { "newMeals leaves such a scan out" }
    val mealsAfter = requireNotNull(after.numbers.lastTransactionMeals) { "newMeals leaves such a scan out" }
    val dayBefore = date.minus(1, DateTimeUnit.DAY)

    // Without a top-up only a new day hides a meal, so it was eaten, and [before] seen, before that day.
    val end = if (meals.hadTopUp || !meals.isComplete) date else dayBefore

    // A day outside these two is from a clock that was wrong, so only the card's own date is known.
    val seen = before.lastSeen.toLocalDateTime(zone).date.takeIf { it in dateBefore..end } ?: minOf(dateBefore, date)
    val counted = countedOn(seen)
    val shownBefore = if (seen == dateBefore) mealsBefore else MealBalance.NONE
    val latestKnown = Meal.entries.lastOrNull { maxOf(counted[it], shownBefore[it]) > 0 }
    val firstShown = Meal.entries.firstOrNull { mealsAfter[it] > 0 }

    /** The days the usual order of meals leaves for one that is not shown; empty when it leaves none. */
    fun daysInOrder(meal: Meal): LocalDateRange {
        val first = if (latestKnown != null && meal < latestKnown) seen.plus(1, DateTimeUnit.DAY) else seen
        val last = if (firstShown != null && meal > firstShown) dayBefore else end
        return first..last
    }

    fun daysOfHidden(meal: Meal): LocalDateRange =
        if (seen == date) date..date else daysInOrder(meal).takeUnless { it.isEmpty() } ?: seen..end

    val hidden = Meal.entries.filter { meals.hidden[it] > 0 }.map { PossibleMeal(it, daysOfHidden(it)) }
    val (dated, undated) = hidden.partition { it.days.isSingleDay }

    fun hiddenMeals(of: List<PossibleMeal>) = mealBalance { meal ->
        if (of.any { it.meal == meal }) meals.hidden[meal] else 0
    }

    val hiddenByDay = dated.groupBy { it.days.start }
    val records = buildList {
        add(MealRecord(date..date, meals.shown + hiddenMeals(hiddenByDay[date].orEmpty())))
        for ((day, those) in hiddenByDay) if (day != date) add(MealRecord(day..day, hiddenMeals(those)))
        if (undated.isNotEmpty()) {
            val days = undated.minOf { it.days.start }..undated.maxOf { it.days.endInclusive }
            add(MealRecord(days, hiddenMeals(undated)))
        }
    }.filterNot { it.meals.isEmpty }
    val possible = if (meals.isComplete) {
        undated
    } else {
        Meal.entries.map { PossibleMeal(it, daysInOrder(it)) }.filterNot { it.days.isEmpty() }
    }
    return DatedMeals(records, possible)
}

/**
 * The meals a card shows at its first scan, on their date. [previousCardLastSeen] is set for a replacement card,
 * whose meals count only when they are dated after that day.
 */
internal fun mealsAtFirstScan(first: SavedScan, previousCardLastSeen: LocalDate? = null): MealRecord? {
    val date = first.numbers.lastTransactionDate ?: return null
    val meals = first.numbers.lastTransactionMeals ?: return null
    val isRepeated = previousCardLastSeen != null && date <= previousCardLastSeen
    return if (first.startsEmpty || meals.isEmpty || isRepeated) null else MealRecord(date..date, meals)
}

private val LocalDateRange.isSingleDay: Boolean get() = start == endInclusive

private fun mealBalance(count: (Meal) -> Int) =
    MealBalance(count(Meal.Breakfast), count(Meal.Lunch), count(Meal.Dinner))

private operator fun MealBalance.minus(other: MealBalance) = mealBalance { this[it] - other[it] }
