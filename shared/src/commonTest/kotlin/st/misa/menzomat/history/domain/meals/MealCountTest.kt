package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.model.ScanNumbers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MealCountTest {
    /** The same in every city: carrying meals over matters only in a new month, ten-day periods only when one began. */
    private fun assertMeals(expected: NewMeals, before: ScanNumbers, after: ScanNumbers) {
        for (carriesOver in listOf(true, false)) for (hasTenDayPeriods in listOf(true, false)) {
            assertEquals(
                expected,
                newMeals(before, after, carriesOver, hasTenDayPeriods),
                "carriesOver = $carriesOver, hasTenDayPeriods = $hasTenDayPeriods",
            )
        }
    }

    private fun result(
        shown: MealBalance = MealBalance.NONE,
        hidden: MealBalance = MealBalance.NONE,
        hadTopUp: Boolean = false,
        isComplete: Boolean = true,
    ) = NewMeals(shown, hidden, hadTopUp, isComplete)

    @Test
    fun `nothing new`() {
        assertMeals(
            result(),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(21, m(0, 1, 0)),
        )
    }

    @Test
    fun `a second meal on the same day`() {
        assertMeals(
            result(shown = m(0, 0, 1)),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(21, m(0, 1, 1), counter = 103, balance = m(10, 20, 14)),
        )
    }

    @Test
    fun `two dinners paid at once`() {
        assertMeals(
            result(shown = m(0, 0, 2)),
            before = numbers(21, m(0, 0, 0)),
            after = numbers(21, m(0, 0, 2), counter = 103, balance = m(10, 20, 13)),
        )
    }

    @Test
    fun `two top-ups and then two dinners paid at once`() {
        assertMeals(
            result(shown = m(0, 0, 2), hadTopUp = true),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(21, m(0, 0, 2), counter = 107, left = m(5, 5, 3)),
        )
    }

    @Test
    fun `nothing is counted while the counter stands still`() {
        assertMeals(
            result(),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 0, 1), balance = m(10, 20, 14)),
        )
    }

    @Test
    fun `how much the counter rose does not matter`() {
        for (rise in 1..12) {
            assertMeals(
                result(shown = m(0, 1, 0), hidden = m(0, 0, 1)),
                before = numbers(21, m(0, 1, 0)),
                after = numbers(22, m(0, 1, 0), counter = 100 + rise, balance = m(10, 19, 14)),
            )
        }
    }

    @Test
    fun `a last transaction without meals is a top-up`() {
        assertMeals(
            result(hidden = m(0, 1, 0), hadTopUp = true),
            before = numbers(21, m(0, 0, 0)),
            after = numbers(22, m(0, 0, 0), counter = 105, balance = m(10, 19, 15)),
        )
    }

    @Test
    fun `a lunch hidden by adding cash`() {
        assertMeals(
            result(shown = m(0, 0, 1), hidden = m(0, 1, 0), hadTopUp = true),
            before = numbers(21, m(0, 0, 0)).copy(cashRsd = 100),
            after = numbers(22, m(0, 0, 1), counter = 108, balance = m(10, 19, 14)).copy(cashRsd = 600),
        )
    }

    @Test
    fun `the first meal of a new day starts over`() {
        assertMeals(
            result(shown = m(0, 1, 0)),
            before = numbers(21, m(0, 1, 1)),
            after = numbers(22, m(0, 1, 0), counter = 103, balance = m(10, 19, 15)),
        )
    }

    @Test
    fun `lunch and dinner in one scan`() {
        assertMeals(
            result(shown = m(0, 1, 1)),
            before = numbers(21, m(0, 1, 1)),
            after = numbers(22, m(0, 1, 1), counter = 106, balance = m(10, 19, 14)),
        )
    }

    @Test
    fun `dinner forgotten the day before`() {
        assertMeals(
            result(shown = m(0, 1, 0), hidden = m(0, 0, 1)),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 1, 0), counter = 106, balance = m(10, 19, 14)),
        )
    }

    @Test
    fun `three days with a lunch each`() {
        assertMeals(
            result(shown = m(0, 1, 0), hidden = m(0, 2, 0)),
            before = numbers(14, m(0, 1, 0)),
            after = numbers(17, m(0, 1, 0), counter = 109, balance = m(10, 17, 15)),
        )
    }

    @Test
    fun `a top-up and then dinner`() {
        assertMeals(
            result(shown = m(0, 0, 1), hadTopUp = true),
            before = numbers(21, m(1, 1, 0)),
            after = numbers(21, m(0, 0, 1), counter = 105, left = m(5, 5, 4)),
        )
    }

    @Test
    fun `the second of two lunches seen the next day`() {
        assertMeals(
            result(shown = m(0, 1, 0), hidden = m(0, 1, 0)),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 1, 0), counter = 106, balance = m(10, 18, 15)),
        )
    }

    @Test
    fun `a top-up and then four meals in one scan`() {
        assertMeals(
            result(shown = m(1, 1, 2), hadTopUp = true),
            before = numbers(21, m(0, 1, 1)),
            after = numbers(22, m(1, 1, 2), counter = 114, balance = m(9, 19, 14), left = m(5, 5, 4)),
        )
    }

    @Test
    fun `the same meal again after a top-up`() {
        assertMeals(
            result(shown = m(0, 1, 0), hadTopUp = true),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(21, m(0, 1, 0), counter = 105, left = m(5, 4, 5)),
        )
    }

    @Test
    fun `breakfast and lunch hidden by a top-up`() {
        assertMeals(
            result(shown = m(0, 0, 1), hidden = m(1, 1, 0), hadTopUp = true),
            before = numbers(21, m(0, 1, 1)),
            after = numbers(22, m(0, 0, 1), counter = 111, balance = m(9, 19, 15), left = m(5, 5, 4)),
        )
    }

    @Test
    fun `only a top-up`() {
        assertMeals(
            result(hadTopUp = true),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 0, 0), counter = 102, balance = m(10, 21, 15), left = m(5, 4, 5)),
        )
    }

    @Test
    fun `one type bought and another eaten`() {
        assertMeals(
            result(shown = m(0, 1, 0), hadTopUp = true),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 1, 0), counter = 105, balance = m(12, 19, 15), left = m(3, 5, 5)),
        )
    }

    @Test
    fun `left to buy missing`() {
        assertMeals(
            result(shown = m(0, 0, 1), isComplete = false),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 0, 1), counter = 111, balance = m(9, 19, 15), left = null),
        )
    }

    @Test
    fun `balances the counter would not cover are still used`() {
        assertMeals(
            result(shown = m(0, 0, 1), hidden = m(1, 1, 0), hadTopUp = true),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 0, 1), counter = 108, balance = m(9, 19, 15), left = m(5, 5, 4)),
        )
    }

    @Test
    fun `the counter moved for another reason`() {
        assertMeals(
            result(shown = m(0, 1, 0)),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(21, m(0, 2, 0), counter = 105, balance = m(10, 19, 15)),
        )
    }

    @Test
    fun `that and left to buy missing`() {
        assertMeals(
            result(shown = m(0, 1, 0), isComplete = false),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(21, m(0, 2, 0), counter = 105, balance = m(10, 19, 15), left = null),
        )
    }

    @Test
    fun `two lunches of a new day paid at once`() {
        assertMeals(
            result(shown = m(0, 2, 0)),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 2, 0), counter = 103, balance = m(10, 18, 15)),
        )
    }

    @Test
    fun `a counter that went down has changed too`() {
        assertMeals(
            result(shown = m(0, 1, 0), isComplete = false),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 1, 0), counter = 5),
        )
    }

    @Test
    fun `without left to buy more may have been eaten`() {
        assertMeals(
            result(shown = m(0, 1, 0), isComplete = false),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 1, 0), counter = 109, left = null),
        )
    }

    @Test
    fun `left to buy that went up is not used`() {
        assertMeals(
            result(shown = m(0, 1, 0), isComplete = false),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 1, 0), counter = 106, balance = m(9, 19, 14), left = m(6, 5, 5)),
        )
    }

    @Test
    fun `balances that miss a meal shown are not used`() {
        assertMeals(
            result(shown = m(0, 1, 0), isComplete = false),
            before = numbers(21, m(0, 1, 0)),
            after = numbers(22, m(0, 1, 0), counter = 106, balance = m(10, 20, 13)),
        )
    }

    private fun mealsInBelgrade(before: ScanNumbers, after: ScanNumbers) =
        newMeals(before, after, carriesOver = false, hasTenDayPeriods = true)

    /** What was not bought in the first ten days cannot be bought any more, so left to buy fell without a purchase. */
    @Test
    fun `left to buy that expired with a ten-day period was not eaten`() {
        val before = numbers(9, m(0, 1, 0), balance = m(0, 6, 0), left = m(31, 21, 31))
        val after = numbers(12, m(0, 1, 0), counter = 102, balance = m(0, 5, 0), left = m(21, 21, 21))

        assertEquals(result(shown = m(0, 1, 0), isComplete = false), mealsInBelgrade(before, after))
    }

    @Test
    fun `where left to buy does not expire the same fall was bought and eaten`() {
        val before = numbers(9, m(0, 1, 0), balance = m(0, 6, 0), left = m(31, 21, 31))
        val after = numbers(12, m(0, 1, 0), counter = 102, balance = m(0, 5, 0), left = m(21, 21, 21))

        assertEquals(
            result(shown = m(0, 1, 0), hidden = m(10, 0, 10), hadTopUp = true),
            newMeals(before, after, carriesOver = true, hasTenDayPeriods = false),
        )
    }

    @Test
    fun `meals bought and forgotten in a new ten-day period`() {
        val before = numbers(9, m(0, 1, 0), balance = m(0, 6, 0), left = m(31, 21, 31))
        val after = numbers(12, m(0, 1, 0), counter = 109, balance = m(0, 14, 0), left = m(21, 11, 21))

        assertEquals(
            result(shown = m(0, 1, 0), hidden = m(0, 1, 0), hadTopUp = true, isComplete = false),
            mealsInBelgrade(before, after),
        )
    }

    @Test
    fun `the last ten-day period starts at the days left from the 21st`() {
        val before = numbers(18, m(0, 1, 0), balance = m(0, 1, 3), left = m(21, 21, 21))
        val after = numbers(21, m(0, 1, 0), counter = 107, balance = m(0, 4, 3), left = m(11, 7, 11))

        assertEquals(
            result(shown = m(0, 1, 0), hadTopUp = true, isComplete = false),
            mealsInBelgrade(before, after),
        )
    }

    /** Left to buy was low enough to stay, so nothing expired and everything can be told. */
    @Test
    fun `a whole month bought at once loses nothing with a new ten-day period`() {
        val before = numbers(9, m(0, 1, 0), balance = m(20, 21, 22), left = m(1, 1, 1))
        val after = numbers(12, m(0, 1, 0), counter = 108, balance = m(20, 19, 21), left = m(1, 1, 1))

        assertEquals(result(shown = m(0, 1, 0), hidden = m(0, 1, 1)), mealsInBelgrade(before, after))
    }

    /** A real card showed the next period's numbers with a last transaction on the 9th. */
    @Test
    fun `a ten-day period that began before its first day`() {
        val before = numbers(8, m(0, 1, 0), balance = m(0, 7, 0), left = m(31, 21, 31))
        val after = numbers(9, m(0, 1, 0), counter = 102, balance = m(0, 6, 0), left = m(21, 21, 21))

        assertEquals(result(shown = m(0, 1, 0), isComplete = false), mealsInBelgrade(before, after))
    }

    @Test
    fun `ten of each meal bought at once are not taken for expired ones`() {
        val before = numbers(1, MealBalance.NONE, balance = MealBalance.NONE, left = m(31, 31, 31))
        val after = numbers(3, m(0, 1, 0), counter = 107, balance = m(9, 9, 10), left = m(21, 21, 21))

        assertEquals(result(shown = m(0, 1, 0), hidden = m(1, 0, 0), hadTopUp = true), mealsInBelgrade(before, after))
    }

    @Test
    fun `more left to buy than a ten-day period has is not used`() {
        val before = numbers(9, m(0, 1, 0), balance = m(0, 6, 0), left = m(31, 21, 31))
        val after = numbers(12, m(0, 1, 0), counter = 102, balance = m(0, 5, 0), left = m(31, 21, 31))

        assertEquals(result(shown = m(0, 1, 0), isComplete = false), mealsInBelgrade(before, after))
    }

    /** From a scan on 30 December to one that shows a lunch on the 2nd of [month]. */
    private fun mealsUpTo(
        month: YearMonth,
        carriesOver: Boolean,
        counter: Int,
        balance: MealBalance,
        left: MealBalance?,
    ) = newMeals(
        before = numbers(30, m(0, 1, 0)),
        after = numbers(2, m(0, 1, 0), counter, balance, left, month)
            .copy(lastTransactionDate = LocalDate(month.year, month.month, 2)),
        carriesOver = carriesOver,
        hasTenDayPeriods = !carriesOver,
    )

    @Test
    fun `a dinner forgotten before a new month`() {
        val meals = mealsUpTo(
            YearMonth(2027, 1),
            carriesOver = true,
            counter = 106,
            balance = m(10, 19, 14),
            left = m(31, 31, 31),
        )
        assertEquals(result(shown = m(0, 1, 0), hidden = m(0, 0, 1), isComplete = false), meals)
    }

    @Test
    fun `the same where meals expire with their month`() {
        val meals = mealsUpTo(
            YearMonth(2027, 1),
            carriesOver = false,
            counter = 106,
            balance = m(10, 19, 14),
            left = m(31, 31, 31),
        )
        assertEquals(result(shown = m(0, 1, 0), isComplete = false), meals)
    }

    @Test
    fun `that and three lunches bought in the new month`() {
        val meals = mealsUpTo(
            YearMonth(2027, 1),
            carriesOver = true,
            counter = 108,
            balance = m(10, 22, 14),
            left = m(31, 28, 31),
        )
        assertEquals(result(shown = m(0, 1, 0), hidden = m(0, 0, 1), hadTopUp = true, isComplete = false), meals)
    }

    /** The card looks as if there had been no breakfast, so only the rest is known. */
    @Test
    fun `a breakfast bought and eaten before the new month`() {
        val meals = mealsUpTo(
            YearMonth(2027, 1),
            carriesOver = true,
            counter = 111,
            balance = m(10, 19, 14),
            left = m(31, 31, 31),
        )
        assertEquals(result(shown = m(0, 1, 0), hidden = m(0, 0, 1), isComplete = false), meals)
    }

    @Test
    fun `two months later`() {
        val meals = mealsUpTo(
            YearMonth(2027, 2),
            carriesOver = true,
            counter = 106,
            balance = m(10, 19, 14),
            left = m(28, 28, 28),
        )
        assertEquals(result(shown = m(0, 1, 0), isComplete = false), meals)
    }

    @Test
    fun `more left to buy than the month has days`() {
        val meals = mealsUpTo(
            YearMonth(2027, 1),
            carriesOver = true,
            counter = 106,
            balance = m(10, 19, 14),
            left = m(32, 32, 32),
        )
        assertEquals(result(shown = m(0, 1, 0), isComplete = false), meals)
    }

    @Test
    fun `left to buy missing in a new month`() {
        val meals = mealsUpTo(
            YearMonth(2027, 1),
            carriesOver = true,
            counter = 106,
            balance = m(10, 19, 14),
            left = null,
        )
        assertEquals(result(shown = m(0, 1, 0), isComplete = false), meals)
    }

    /** From a scan on 28 November with ten lunches on the card to one that shows a lunch on 3 December. */
    private fun mealsAfterCarryOver(balance: MealBalance, leftBefore: MealBalance?): NewMeals? {
        val before = numbers(28, m(0, 1, 0), balance = m(0, 10, 0), left = leftBefore, month = YearMonth(2026, 11))
        val after = numbers(3, m(0, 1, 0), counter = 113, balance = balance, left = m(31, 26, 31))
        return newMeals(
            before = before.copy(lastTransactionDate = LocalDate(2026, 11, 28)),
            after = after,
            carriesOver = true,
            hasTenDayPeriods = false,
        )
    }

    private val oneLunchAfterCarryOver = result(shown = m(0, 1, 0), hadTopUp = true, isComplete = false)

    /** Nothing was bought in November, so all ten are from October and expire with November. */
    @Test
    fun `meals that expire after being carried over are not counted as eaten`() {
        val meals = mealsAfterCarryOver(balance = m(0, 4, 0), leftBefore = m(30, 30, 30))

        assertEquals(oneLunchAfterCarryOver, meals)
    }

    @Test
    fun `a lunch the last transaction shows counts also when expired meals stay on the card`() {
        val meals = mealsAfterCarryOver(balance = m(0, 14, 0), leftBefore = m(30, 30, 30))

        assertEquals(oneLunchAfterCarryOver, meals)
    }

    /** Of the ten lunches four are from October, and none of the three dinners. */
    @Test
    fun `only as many as may have expired are taken off and only from that meal`() {
        val before = numbers(28, m(0, 1, 0), balance = m(0, 10, 3), left = m(30, 24, 27), month = YearMonth(2026, 11))
        val meals = newMeals(
            before = before.copy(lastTransactionDate = LocalDate(2026, 11, 28)),
            after = numbers(3, m(0, 1, 0), counter = 113, balance = m(0, 2, 1), left = m(31, 31, 31)),
            carriesOver = true,
            hasTenDayPeriods = false,
        )

        assertEquals(result(shown = m(0, 1, 0), hidden = m(0, 3, 2), isComplete = false), meals)
    }

    @Test
    fun `without left to buy everything on the card may have expired`() {
        val meals = mealsAfterCarryOver(balance = m(0, 4, 0), leftBefore = null)

        assertEquals(oneLunchAfterCarryOver, meals)
    }

    @Test
    fun `an unreadable last transaction gives nothing to compare`() {
        val readable = numbers(21, m(0, 1, 0))
        for (unreadable in listOf(readable.copy(lastTransactionMeals = null), readable.copy(lastTransactionDate = null))) {
            assertNull(newMeals(unreadable, readable, carriesOver = true, hasTenDayPeriods = false))
            assertNull(newMeals(readable, unreadable, carriesOver = true, hasTenDayPeriods = false))
        }
    }
}
