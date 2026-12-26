package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.yearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.history.domain.model.ScanNumbers

/** What one scan says was eaten in its month, up to its last transaction on [upTo]. */
data class MonthStart(
    val month: YearMonth,
    val upTo: LocalDate,
    /** What the last transaction shows, counted on [upTo] already. */
    val shown: MealBalance,
    /** The totals the student can pick for each meal, lowest first, [shown] always among them. */
    val choices: Map<Meal, List<Int>>,
    /** The lowest total that fits the card, in Belgrade for meals bought in tens. */
    val suggested: MealBalance,
    /** False when another total could be right too. */
    val isCertain: Boolean,
) {
    /**
     * The days the meals that are not [shown] are from. A top-up on [upTo] can have hidden meals of that day, but only
     * without a [shown] one is the day itself among these: then nothing is counted on it yet. The 2nd is among them too,
     * or the meals would all be put on the 1st.
     */
    val days: LocalDateRange
        get() = month.firstDay..(if (shown.isEmpty || upTo.day <= 2) upTo else upTo.minus(1, DateTimeUnit.DAY))
}

/**
 * Null when the balance month, left to buy or the last transaction cannot be read, or that transaction is from another
 * month. [carriesOver] and [hasTenDayPeriods] are the city's, as in [newMeals].
 */
internal fun monthStart(numbers: ScanNumbers, carriesOver: Boolean, hasTenDayPeriods: Boolean): MonthStart? {
    val month = numbers.balanceMonth ?: return null
    val left = numbers.leftToBuy ?: return null
    val upTo = numbers.lastTransactionDate?.takeIf { it.yearMonth == month } ?: return null
    val shown = numbers.lastTransactionMeals ?: return null

    // Every day of the month can be bought, so what is neither left to buy nor on the card was eaten or has expired.
    val gone = mealBalance { month.numberOfDays } - left - numbers.balance
    val most = 2 * upTo.day
    val periodsOver = if (hasTenDayPeriods) PERIOD_STARTS.count { it <= upTo.day } - 1 else 0

    // Each period that is over can have expired ten meals that were never bought, or fewer when some were bought ahead in
    // the month before: those are not always tens.
    val fitting = Meal.entries.associateWith { meal ->
        (maxOf(gone[meal] - 10 * periodsOver, shown[meal])..minOf(gone[meal], most)).toList()
    }
    val suggested = mealBalance { meal ->
        val inTens = (periodsOver downTo 0).map { gone[meal] - 10 * it }
        inTens.firstOrNull { it in fitting.getValue(meal) } ?: shown[meal]
    }

    // A meal with nothing left to buy and nothing on the card can be one the student does not get.
    val isCertain = !carriesOver && Meal.entries.all { meal ->
        val totals = fitting.getValue(meal)
        totals.size <= 1 && (left[meal] != 0 || numbers.balance[meal] != 0 || totals.all { it == shown[meal] })
    }

    val choices = Meal.entries.associateWith { meal ->
        // A balance carried over hides how much was eaten, so any total can be picked.
        if (carriesOver) {
            (shown[meal]..maxOf(most, shown[meal])).toList()
        } else {
            (listOf(shown[meal]) + fitting.getValue(meal)).distinct()
        }
    }
    return MonthStart(month, upTo, shown, choices, suggested, isCertain)
}
