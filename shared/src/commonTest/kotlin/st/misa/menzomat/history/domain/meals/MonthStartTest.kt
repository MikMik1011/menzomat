package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.model.ScanNumbers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MonthStartTest {
    private fun belgrade(numbers: ScanNumbers) =
        assertNotNull(monthStart(numbers, carriesOver = false, hasTenDayPeriods = true))

    private fun noviSad(numbers: ScanNumbers) =
        assertNotNull(monthStart(numbers, carriesOver = true, hasTenDayPeriods = false))

    /** Only lunch matters: the others have nothing bought and nothing eaten. */
    private fun lunch(day: Int, last: Int, balance: Int, left: Int) =
        belgrade(numbers(day, m(0, last, 0), balance = m(0, balance, 0), left = m(31, left, 31)))

    @Test
    fun `the total is what was bought and is not on the card`() {
        val start = noviSad(numbers(24, m(0, 1, 0), balance = m(0, 0, 1), left = m(31, 26, 15)))

        assertEquals(YearMonth(2026, 12), start.month)
        assertEquals(december(24), start.upTo)
        assertEquals(m(0, 5, 15), start.suggested)
        assertEquals(m(0, 1, 0), start.shown)
        assertFalse(start.isCertain)
        assertEquals((1..48).toList(), start.choices[Meal.Lunch])
    }

    /** Ten lunches carried over and one of them eaten. */
    @Test
    fun `meals carried over are not taken for eaten ones`() {
        val start = noviSad(numbers(3, m(0, 1, 0), balance = m(0, 9, 0), left = m(31, 31, 31)))

        assertEquals(m(0, 1, 0), start.suggested)
        assertEquals((1..6).toList(), start.choices[Meal.Lunch])
        assertFalse(start.isCertain)
    }

    /** Ten lunches carried over, ten bought and fifteen eaten. */
    @Test
    fun `meals carried over hide as many that were eaten`() {
        val start = noviSad(numbers(10, m(0, 1, 0), balance = m(0, 5, 0), left = m(31, 21, 31)))

        assertEquals(m(0, 5, 0), start.suggested)
        assertTrue(15 in start.choices.getValue(Meal.Lunch))
        assertFalse(start.isCertain)
    }

    @Test
    fun `until the tenth one total fits in Belgrade`() {
        val start = belgrade(numbers(10, m(0, 1, 0), balance = m(0, 2, 10), left = m(31, 21, 21)))

        assertEquals(m(0, 8, 0), start.suggested)
        assertTrue(start.isCertain)
    }

    @Test
    fun `ten meals nobody bought may have expired`() {
        val start = lunch(16, last = 1, balance = 5, left = 11)

        assertEquals(listOf(1) + (5..15), start.choices[Meal.Lunch])
        assertEquals(5, start.suggested.lunch)
        assertFalse(start.isCertain)
    }

    @Test
    fun `a total below zero does not fit`() {
        val start = belgrade(numbers(15, m(1, 1, 1), balance = m(2, 2, 2), left = m(21, 21, 21)))

        assertEquals(m(8, 8, 8), start.suggested)
        assertEquals((1..8).toList(), start.choices[Meal.Lunch])
    }

    /** Three of each bought ahead in November, one at a time, and one of each eaten. The other seven of each expired. */
    @Test
    fun `after the tenth meals bought ahead leave no total certain`() {
        val onThe10th = belgrade(numbers(10, m(1, 1, 1), balance = m(2, 2, 2), left = m(28, 28, 28)))
        val onThe12th = belgrade(numbers(12, m(1, 1, 1), balance = m(2, 2, 2), left = m(21, 21, 21)))

        assertEquals(m(1, 1, 1), onThe10th.suggested)
        assertTrue(onThe10th.isCertain)
        assertTrue(1 in onThe12th.choices.getValue(Meal.Lunch))
        assertFalse(onThe12th.isCertain)
    }

    @Test
    fun `after the tenth a total is certain when only the meals shown fit`() {
        val start = belgrade(numbers(12, m(1, 1, 1), balance = m(9, 9, 9), left = m(21, 21, 21)))

        assertEquals(m(1, 1, 1), start.suggested)
        assertTrue(start.isCertain)
    }

    @Test
    fun `two periods can have expired from the twenty first`() {
        val onThe20th = lunch(20, last = 0, balance = 0, left = 11)
        val onThe21st = lunch(21, last = 0, balance = 0, left = 11)

        assertEquals(listOf(0) + (10..20), onThe20th.choices[Meal.Lunch])
        assertEquals((0..20).toList(), onThe21st.choices[Meal.Lunch])
        assertEquals(10, onThe20th.suggested.lunch)
        assertEquals(0, onThe21st.suggested.lunch)
    }

    @Test
    fun `on the eleventh the first ten can have expired`() {
        assertEquals(10, lunch(10, last = 0, balance = 0, left = 21).suggested.lunch)
        assertEquals(0, lunch(11, last = 0, balance = 0, left = 21).suggested.lunch)
    }

    @Test
    fun `more than two a day does not fit`() {
        val start = belgrade(numbers(3, m(0, 1, 0), balance = m(0, 9, 0), left = m(0, 21, 31)))

        assertEquals(listOf(0), start.choices[Meal.Breakfast])
        assertEquals(m(0, 1, 0), start.suggested)
        assertTrue(start.isCertain)
    }

    @Test
    fun `someone who only gets lunch can go down to none`() {
        val start = belgrade(numbers(25, m(0, 0, 0), balance = m(0, 0, 0), left = m(0, 31, 31)))

        assertEquals(listOf(0) + (11..31), start.choices[Meal.Breakfast])
        assertEquals(11, start.suggested.breakfast)
        assertFalse(start.isCertain)
    }

    @Test
    fun `a meal the student may not get is never certain`() {
        val start = belgrade(numbers(12, m(0, 1, 0), balance = m(0, 5, 10), left = m(0, 21, 21)))

        assertEquals(listOf(0) + (21..24), start.choices[Meal.Breakfast])
        assertEquals(m(21, 5, 0), start.suggested)
        assertFalse(start.isCertain)
    }

    @Test
    fun `the days of the month count`() {
        val numbers = numbers(5, m(0, 1, 0), balance = m(0, 6, 0), left = m(30, 20, 30), month = YearMonth(2026, 11))

        val start = belgrade(numbers.copy(lastTransactionDate = LocalDate(2026, 11, 5)))

        assertEquals(4, start.suggested.lunch)
    }

    @Test
    fun `more than two a day where meals carry over leaves only the number shown`() {
        val start = noviSad(numbers(1, m(0, 3, 0), balance = m(0, 0, 0), left = m(31, 28, 31)))

        assertEquals(listOf(3), start.choices[Meal.Lunch])
        assertEquals(3, start.suggested.lunch)
    }

    @Test
    fun `numbers that cannot be read say nothing`() {
        val readable = numbers(5, m(0, 1, 0))
        val unreadable = listOf(
            readable.copy(balanceMonth = null),
            readable.copy(leftToBuy = null),
            readable.copy(lastTransactionMeals = null),
            readable.copy(lastTransactionDate = null),
            readable.copy(lastTransactionDate = LocalDate(2026, 11, 30)),
        )

        for (numbers in unreadable) {
            assertNull(monthStart(numbers, carriesOver = false, hasTenDayPeriods = true), "$numbers")
        }
    }

    @Test
    fun `every way of buying in tens leaves the real total among the choices`() =
        assertRealTotalFits(boughtAhead = listOf(0, 10, 20), isSuggestionNeverTooHigh = true)

    @Test
    fun `every number of meals bought ahead leaves the real total among the choices`() =
        assertRealTotalFits(boughtAhead = 1..9, isSuggestionNeverTooHigh = false)

    /** Meals [boughtAhead] in the month before, then tens until the 20th and single ones from the 21st. */
    private fun assertRealTotalFits(boughtAhead: Iterable<Int>, isSuggestionNeverTooHigh: Boolean) {
        val months = listOf(YearMonth(2027, 2), YearMonth(2026, 11), YearMonth(2026, 12))
        val scanDays = listOf(10, 20, 28)
        val tens = listOf(0, 10, 20, 30)
        val casesOnDay = mutableMapOf<Int, Int>()

        fun check(month: YearMonth, day: Int, bought: Int, left: Int) {
            for (eaten in 0..minOf(bought, 2 * day)) {
                for (shown in 0..minOf(eaten, 2)) {
                    val numbers = numbers(
                        day = 1,
                        last = same(shown),
                        balance = same(bought - eaten),
                        left = same(left),
                        month = month,
                    ).copy(lastTransactionDate = LocalDate(month.year, month.month, day))
                    val start = belgrade(numbers)
                    val case = "${month.numberOfDays} days, day $day, bought $bought, eaten $eaten, left $left"
                    assertTrue(eaten in start.choices.getValue(Meal.Lunch), case)
                    if (isSuggestionNeverTooHigh) assertTrue(start.suggested.lunch <= eaten, case)
                    if (start.isCertain) assertEquals(eaten, start.suggested.lunch, case)
                    casesOnDay[day] = (casesOnDay[day] ?: 0) + 1
                }
            }
        }

        for (month in months) for (ahead in boughtAhead) {
            val atStart = month.numberOfDays - ahead
            for (first in tens.filter { it <= atStart }) {
                check(month, scanDays[0], bought = ahead + first, left = atStart - first)
                val leftOnThe11th = minOf(atStart - first, month.numberOfDays - 10)
                for (second in tens.filter { it <= leftOnThe11th }) {
                    check(month, scanDays[1], bought = ahead + first + second, left = leftOnThe11th - second)
                    val leftOnThe21st = minOf(leftOnThe11th - second, month.numberOfDays - 20)
                    for (third in 0..leftOnThe21st) {
                        check(month, scanDays[2], bought = ahead + first + second + third, left = leftOnThe21st - third)
                    }
                }
            }
        }

        assertEquals(scanDays.toSet(), casesOnDay.keys)
    }

    private fun same(count: Int) = MealBalance(count, count, count)
}
