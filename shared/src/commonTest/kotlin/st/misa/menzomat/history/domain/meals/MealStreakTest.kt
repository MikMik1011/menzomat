package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.model.SavedScan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MealStreakTest {
    private val thursday = december(24)
    private fun historyOf(vararg records: MealRecord) =
        MealHistory(records.toList(), emptyList(), december(1), thursday)
    private fun days(december: IntRange) = december(december.first)..december(december.last)
    private fun lunchOn(day: LocalDate) = MealRecord(day..day, m(0, 1, 0))
    private fun lunchesOn(vararg days: Int) = historyOf(*days.map { lunchOn(december(it)) }.toTypedArray())

    @Test fun `a run that ends today is the current streak`() =
        assertEquals(MealStreak(days(21..24), days(21..24)), lunchesOn(21, 22, 23, 24).streakOn(thursday))

    @Test fun `today without a meal yet breaks nothing`() =
        assertEquals(MealStreak(days(21..23), days(21..23)), lunchesOn(21, 22, 23).streakOn(thursday))

    @Test fun `a whole day without a meal ends the streak`() =
        assertEquals(MealStreak(null, days(21..22)), lunchesOn(21, 22).streakOn(thursday))

    @Test fun `the best streak can be an older one`() =
        assertEquals(MealStreak(days(23..24), days(14..16)), lunchesOn(14, 15, 16, 23, 24).streakOn(thursday))

    @Test fun `of equally long streaks the latest is the best`() =
        assertEquals(MealStreak(null, days(18..19)), lunchesOn(14, 15, 18, 19, 21).streakOn(thursday))

    @Test fun `a streak is as long as its days`() =
        assertEquals(4, lunchesOn(21, 22, 23, 24).streakOn(thursday)?.best?.size)

    @Test fun `a single day is a streak of one`() =
        assertEquals(MealStreak(days(24..24), days(24..24)), lunchesOn(24).streakOn(thursday))

    @Test fun `an undated meal fills no day`() {
        val dinner = MealRecord(december(22)..december(23), m(0, 0, 1))
        val history = historyOf(lunchOn(december(21)), lunchOn(december(22)), dinner, lunchOn(thursday))
        assertEquals(MealStreak(days(24..24), days(21..22)), history.streakOn(thursday))
        assertNull(historyOf(dinner).streakOn(thursday))
    }

    @Test fun `a day counts once however many meals it has`() =
        assertEquals(MealStreak(days(24..24), days(24..24)), historyOf(MealRecord(thursday..thursday, m(1, 2, 1))).streakOn(thursday))

    @Test fun `a day without meals does not count`() {
        val nothing = MealRecord(december(23)..december(23), MealBalance.NONE)
        assertEquals(MealStreak(null, days(22..22)), historyOf(lunchOn(december(22)), nothing).streakOn(thursday))
    }

    @Test fun `there is no streak without meals`() = assertNull(historyOf().streakOn(thursday))

    @Test fun `a streak goes on over the end of a month and of a year`() {
        val newYear = arrayOf(LocalDate(2027, 1, 1), LocalDate(2027, 1, 2))
        val days = listOf(LocalDate(2026, 11, 30), december(1), december(31), *newYear)
        val streak = december(31)..LocalDate(2027, 1, 2)
        assertEquals(MealStreak(streak, streak), historyOf(*days.map(::lunchOn).toTypedArray()).streakOn(LocalDate(2027, 1, 2)))
    }

    @Test fun `a run after today is current since the date is from the card`() =
        assertEquals(MealStreak(days(23..24), days(23..24)), lunchesOn(23, 24).streakOn(december(20)))

    private val monday = scanOn(december(21), numbers(21, m(0, 1, 0), counter = 100, balance = m(10, 20, 15)))
    private val tuesday = scanOn(december(22), numbers(22, m(0, 1, 0), counter = 103, balance = m(10, 19, 15)))

    private fun streakOf(vararg scans: SavedScan, today: LocalDate = thursday) =
        assertNotNull(mealHistory(scans.toList(), carriesOver = true, hasTenDayPeriods = false)).streakOn(today)

    @Test fun `a late scan brings the streak back`() {
        assertEquals(MealStreak(null, days(21..22)), streakOf(monday, tuesday))
        val late = scanOn(thursday, numbers(23, m(0, 1, 0), counter = 106, balance = m(10, 18, 15)))
        assertEquals(MealStreak(days(21..23), days(21..23)), streakOf(monday, tuesday, late))
    }

    @Test fun `a day that was not scanned breaks the streak`() {
        val wednesday = scanOn(december(23), numbers(23, m(0, 1, 0), counter = 106, balance = m(10, 18, 15)))
        assertEquals(MealStreak(days(23..23), days(23..23)), streakOf(monday, wednesday, today = december(23)))
    }

    @Test fun `a replacement card carries the streak on`() {
        val replacement = scanOn(december(23), numbers(23, m(0, 1, 0), counter = 3).copy(cardUid = "04BB"))
        assertEquals(MealStreak(days(21..23), days(21..23)), streakOf(monday, tuesday, replacement, today = december(23)))
    }

    @Test fun `a day with only a purchase does not count`() {
        val bought = numbers(23, m(0, 0, 0), counter = 105, balance = m(10, 24, 15), left = m(5, 0, 5))
        val purchase = scanOn(december(23), bought)
        assertEquals(MealStreak(days(21..22), days(21..22)), streakOf(monday, tuesday, purchase, today = december(23)))
    }
}
