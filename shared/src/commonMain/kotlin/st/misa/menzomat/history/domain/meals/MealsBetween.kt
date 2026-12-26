package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.plusMonth
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.yearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.ScanNumbers

val CARD_TIME_ZONE: TimeZone = TimeZone.of("Europe/Belgrade")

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

/** Where the day of a meal comes from. */
enum class MealSource { LastTransaction, Calculated, Entered }

/**
 * Meals eaten on one of [days]; dated when that is a single day. Of an undated record the [source] says nothing, and is
 * always [MealSource.Calculated].
 */
data class MealRecord(val days: LocalDateRange, val meals: MealBalance, val source: MealSource = MealSource.Calculated) {
    val isDated: Boolean get() = days.isSingleDay
}

/** A meal that may have been eaten on any of [days] without being known for that day. */
data class PossibleMeal(val meal: Meal, val days: LocalDateRange)

internal data class DatedMeals(
    /** Undated meals share one record. A day can have one of shown meals and one of hidden ones. */
    val records: List<MealRecord>,
    /** Each undated meal over the days it could be from, and every meal when some could not be told. */
    val possible: List<PossibleMeal>,
)

/**
 * Null when a last transaction or its date is missing: such a scan is left out. [carriesOver] is the city's
 * `CardProfile.carriesMealsOver`: there the balance goes on in a new month, so it still tells what was eaten.
 * [hasTenDayPeriods] is its `CardProfile.hasTenDayPeriods`: there left to buy also falls without a purchase.
 * Meals carried over into the month of [before] expire when it ends, so they may fall off the card without being eaten.
 *
 * The transaction counter only says whether the card was used, never how much: two dinners paid at once raise it as
 * much as one.
 */
internal fun newMeals(
    before: ScanNumbers,
    after: ScanNumbers,
    carriesOver: Boolean,
    hasTenDayPeriods: Boolean,
): NewMeals? {
    val dateBefore = before.lastTransactionDate ?: return null
    val mealsBefore = before.lastTransactionMeals ?: return null
    val date = after.lastTransactionDate ?: return null
    val meals = after.lastTransactionMeals ?: return null
    if (after.counter == before.counter) return onlyShown(MealBalance.NONE, isComplete = true)

    val growth = meals - mealsBefore
    val proven = if (date == dateBefore && Meal.entries.all { growth[it] >= 0 }) growth else meals
    val left = after.leftToBuy ?: return onlyShown(proven, isComplete = false)
    fun boughtFrom(start: MealBalance) = start - left
    fun eatenFrom(start: MealBalance) = before.balance - after.balance + boughtFrom(start)

    // Buying a meal raises the balance and lowers left to buy.
    val start = leftToBuyAtStart(before, after, carriesOver, hasTenDayPeriods).firstOrNull { start ->
        Meal.entries.all { boughtFrom(start)[it] >= 0 && eatenFrom(start)[it] >= proven[it] }
    } ?: return onlyShown(proven, isComplete = false)
    val bought = boughtFrom(start)
    val expired = mayHaveExpired(before, after, carriesOver)
    val eaten = mealBalance { maxOf(eatenFrom(start)[it] - expired[it], proven[it]) }

    val shown = mealBalance { minOf(eaten[it], meals[it]) }
    return NewMeals(
        shown = shown,
        hidden = eaten - shown,
        // One that bought nothing for this month shows in the cash, in the next month's meals, or in having no meals after it.
        hadTopUp = !bought.isEmpty || after.cashRsd != before.cashRsd || after.nextMonth != before.nextMonth || meals.isEmpty,
        // Meals bought and eaten before left to buy started over leave no trace in the balances.
        isComplete = before.balanceMonth == after.balanceMonth && start == before.leftToBuy,
    )
}

private fun onlyShown(shown: MealBalance, isComplete: Boolean) =
    NewMeals(shown, hidden = MealBalance.NONE, hadTopUp = false, isComplete = isComplete)

/**
 * The most of each meal on the card at [before] that can have expired by [after] where meals carry over: in a new month,
 * those carried into the month of [before] already. A month has one of each meal a day to buy, so what was on the card
 * and left to buy above that was carried. Without left to buy, everything on the card may have been.
 */
private fun mayHaveExpired(before: ScanNumbers, after: ScanNumbers, carriesOver: Boolean): MealBalance {
    val month = before.balanceMonth
    if (!carriesOver || month == null || month == after.balanceMonth) return MealBalance.NONE
    val left = before.leftToBuy ?: return before.balance
    return mealBalance { maxOf(before.balance[it] + left[it] - month.numberOfDays, 0) }
}

/**
 * What left to buy can have been before anything was bought that still shows in [after], the least first. Empty when the
 * two scans cannot be compared that way: it starts over with every month, at one of each meal a day.
 */
private fun leftToBuyAtStart(
    before: ScanNumbers,
    after: ScanNumbers,
    carriesOver: Boolean,
    hasTenDayPeriods: Boolean,
): List<MealBalance> {
    val monthBefore = before.balanceMonth ?: return emptyList()
    val month = after.balanceMonth ?: return emptyList()
    val left = when {
        month == monthBefore -> before.leftToBuy
        carriesOver && month == monthBefore.plusMonth() -> mealBalance { month.numberOfDays }
        else -> null
    } ?: return emptyList()
    if (!hasTenDayPeriods) return listOf(left)

    // Each period leaves at most its own days and those after it. A real card had the numbers of the next one two days
    // early, so a later period is possible too, and comes first: that never counts a meal that may only have expired.
    val day = after.lastTransactionDate?.takeIf { it.yearMonth == month }?.day ?: 1
    val current = PERIOD_STARTS.last { it <= day }
    return PERIOD_STARTS.filter { it >= current }.sortedDescending().map { start ->
        val most = month.numberOfDays - start + 1
        mealBalance { minOf(left[it], most) }
    }
}

/** The days on which a ten-day period starts. The last one goes on to the end of the month. */
internal val PERIOD_STARTS = listOf(1, 11, 21)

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
        add(MealRecord(date..date, meals.shown, MealSource.LastTransaction))
        hiddenByDay[date]?.let { add(MealRecord(date..date, hiddenMeals(it))) }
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
    if (first.startsEmpty || meals.isEmpty || isRepeated) return null
    return MealRecord(date..date, meals, MealSource.LastTransaction)
}

private val LocalDateRange.isSingleDay: Boolean get() = start == endInclusive

internal fun mealBalance(count: (Meal) -> Int) =
    MealBalance(count(Meal.Breakfast), count(Meal.Lunch), count(Meal.Dinner))

internal operator fun MealBalance.minus(other: MealBalance) = mealBalance { this[it] - other[it] }
