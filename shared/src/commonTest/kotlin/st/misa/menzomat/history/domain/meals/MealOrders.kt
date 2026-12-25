package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.ScanNumbers

internal data class EatenMeal(val meal: Meal, val day: LocalDate)

/** Two scans of a card and what was really eaten in between. */
internal class MealOrder(val before: SavedScan, val after: SavedScan, val eaten: List<EatenMeal>)

/**
 * Every way to use a card from a scan on [firstDay] to a scan up to [lastDay]: each meal eaten up to [helpings]
 * times or skipped, up to [topUps] top-ups at any point, each buying [bought] of one meal or adding cash, and both scans at
 * any point of their day. Meals carry over, as in Novi Sad. The phone's clock is [daysAhead] at the first scan. With
 * [hasTenDayPeriods], as in Belgrade, left to buy starts at the days of the month and falls with every new period.
 */
internal class MealOrders(
    private val firstDay: LocalDate,
    private val lastDay: LocalDate,
    private val topUps: Int,
    private val helpings: Int = 1,
    private val bought: Int = 1,
    private val daysAhead: Int = 0,
    private val hasTenDayPeriods: Boolean = false,
) {
    /** Points of a day, one before each helping of each meal and one after the last. */
    private val endOfDay = Meal.entries.size * helpings
    private var tried = 0

    /** Returns how many orders there were. */
    fun forEach(check: (MealOrder) -> Unit): Int {
        tried = 0
        val left = if (hasTenDayPeriods) m(31, 21, 11) else m(9, 9, 9)
        val morning = numbers(1, MealBalance.NONE, balance = m(30, 30, 30), left = left)
        val dayBefore = firstDay.plus(-1, DateTimeUnit.DAY)
        fun startAt(point: Int, meals: MealBalance) {
            val last = if (meals.isEmpty) dayBefore to m(0, 1, 0) else firstDay to meals
            goOnFrom(point, morning.copy(lastTransactionDate = last.first, lastTransactionMeals = last.second), check)
            if (point == endOfDay) return
            startAt(point + 1, meals + one(mealAt(point)))
            startAt(nextMeal(point), meals)
        }
        startAt(0, MealBalance.NONE)
        for (point in 0..endOfDay step helpings) {
            goOnFrom(point, morning.copy(lastTransactionDate = firstDay), check)
        }
        return tried
    }

    private fun goOnFrom(start: Int, numbers: ScanNumbers, check: (MealOrder) -> Unit) {
        val before = scanOn(firstDay.plus(daysAhead, DateTimeUnit.DAY), numbers)
        fun goOn(day: LocalDate, point: Int, card: ScanNumbers, eaten: List<EatenMeal>, topUpsLeft: Int) {
            tried++
            check(MealOrder(before, before.copy(numbers = card), eaten))
            if (topUpsLeft > 0) {
                val meal = Meal.entries[(point + topUpsLeft) % Meal.entries.size]
                goOn(day, point, card.toppedUp(meal, day), eaten, topUpsLeft - 1)
            }
            if (point < endOfDay) {
                val meal = mealAt(point)
                goOn(day, point + 1, card.eaten(meal, day), eaten + EatenMeal(meal, day), topUpsLeft)
                goOn(day, nextMeal(point), card, eaten, topUpsLeft)
            } else if (day < lastDay) {
                goOn(day.plus(1, DateTimeUnit.DAY), 0, card, eaten, topUpsLeft)
            }
        }
        goOn(firstDay, start, numbers, emptyList(), topUps)
    }

    private fun mealAt(point: Int) = Meal.entries[point / helpings]

    /** Skipping a helping skips the rest of that meal. */
    private fun nextMeal(point: Int) = (point / helpings + 1) * helpings

    private fun ScanNumbers.eaten(meal: Meal, day: LocalDate): ScanNumbers {
        val soFar = lastTransactionMeals!!.takeIf { lastTransactionDate == day } ?: MealBalance.NONE
        return usedOn(day).copy(
            balance = balance + one(meal, -1),
            counter = counter + 3,
            lastTransactionMeals = soFar + one(meal),
        )
    }

    private fun ScanNumbers.toppedUp(meal: Meal, day: LocalDate): ScanNumbers {
        val card = usedOn(day)
        return card.copy(
            balance = balance + one(meal, bought),
            leftToBuy = card.leftToBuy!! + one(meal, -bought),
            counter = counter + 2,
            cashRsd = if (bought == 0) (cashRsd ?: 0) + 100 else cashRsd,
            lastTransactionMeals = MealBalance.NONE,
        )
    }

    /** The first use in a new month starts left to buy over, and one in a new ten-day period lowers it. */
    private fun ScanNumbers.usedOn(day: LocalDate): ScanNumbers {
        val month = day.yearMonth
        val started = if (month == balanceMonth) leftToBuy!! else month.numberOfDays.let { m(it, it, it) }
        val most = month.numberOfDays - minOf((day.day - 1) / 10, 2) * 10
        val left = if (hasTenDayPeriods) started.run { m(minOf(breakfast, most), minOf(lunch, most), minOf(dinner, most)) } else started
        return copy(balanceMonth = month, leftToBuy = left, lastTransactionDate = day)
    }
}

internal fun List<EatenMeal>.sum() = fold(MealBalance.NONE) { sum, eaten -> sum + one(eaten.meal) }

private fun one(meal: Meal, count: Int = 1) = when (meal) {
    Meal.Breakfast -> m(count, 0, 0)
    Meal.Lunch -> m(0, count, 0)
    Meal.Dinner -> m(0, 0, count)
}
