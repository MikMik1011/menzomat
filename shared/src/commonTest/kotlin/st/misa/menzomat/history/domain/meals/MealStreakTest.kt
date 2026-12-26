package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.model.DayMeal
import st.misa.menzomat.history.domain.model.SavedScan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MealStreakTest {
    private val thursday = december(24)

    private fun diaryOf(vararg records: MealRecord, entries: List<DayMeal> = emptyList()) =
        MealHistory(records.toList(), emptyList(), december(1), thursday).withEntries(entries)

    private fun days(december: IntRange) = december(december.first)..december(december.last)

    /** A streak with every day scanned. */
    private fun streak(range: LocalDateRange) = StreakDays(range, range.size)
    private fun streak(december: IntRange) = streak(days(december))

    private fun lunchOn(day: LocalDate) = MealRecord(day..day, m(0, 1, 0), MealSource.LastTransaction)
    private fun scannedOn(vararg days: Int) = days.map { lunchOn(december(it)) }.toTypedArray()
    private fun lunchesOn(vararg days: Int) = diaryOf(*scannedOn(*days))
    private fun calculatedOn(day: Int) = MealRecord(days(day..day), m(0, 1, 0), MealSource.Calculated)
    private fun lunches(day: Int, count: Int) = DayMeal(december(day), Meal.Lunch, count)

    @Test fun `a run that ends today is the current streak`() =
        assertEquals(MealStreak(streak(21..24), streak(21..24)), lunchesOn(21, 22, 23, 24).streakOn(thursday))

    @Test fun `today without a meal yet breaks nothing`() =
        assertEquals(MealStreak(streak(21..23), streak(21..23)), lunchesOn(21, 22, 23).streakOn(thursday))

    @Test fun `a whole day without a meal ends the streak`() =
        assertEquals(MealStreak(null, streak(21..22)), lunchesOn(21, 22).streakOn(thursday))

    @Test fun `the best streak can be an older one`() =
        assertEquals(MealStreak(streak(23..24), streak(14..16)), lunchesOn(14, 15, 16, 23, 24).streakOn(thursday))

    @Test fun `of equally long streaks the latest is the best`() =
        assertEquals(MealStreak(null, streak(18..19)), lunchesOn(14, 15, 18, 19, 21).streakOn(thursday))

    @Test fun `a streak counts its scanned days`() =
        assertEquals(4, lunchesOn(21, 22, 23, 24).streakOn(thursday)?.best?.scanned)

    @Test fun `a single day is a streak of one`() =
        assertEquals(MealStreak(streak(24..24), streak(24..24)), lunchesOn(24).streakOn(thursday))

    @Test fun `an undated meal fills no day`() {
        val dinner = MealRecord(december(22)..december(23), m(0, 0, 1))
        val diary = diaryOf(lunchOn(december(21)), lunchOn(december(22)), dinner, lunchOn(thursday))
        assertEquals(MealStreak(streak(24..24), streak(21..22)), diary.streakOn(thursday))
        assertNull(diaryOf(dinner).streakOn(thursday))
    }

    @Test fun `a day counts once however many meals it has`() {
        val meals = MealRecord(thursday..thursday, m(1, 2, 1), MealSource.LastTransaction)
        assertEquals(MealStreak(streak(24..24), streak(24..24)), diaryOf(meals).streakOn(thursday))
    }

    @Test fun `a day without meals does not count`() {
        val nothing = MealRecord(december(23)..december(23), MealBalance.NONE, MealSource.LastTransaction)
        assertEquals(MealStreak(null, streak(22..22)), diaryOf(lunchOn(december(22)), nothing).streakOn(thursday))
    }

    @Test fun `there is no streak without meals`() = assertNull(diaryOf().streakOn(thursday))

    @Test fun `a streak goes on over the end of a month and of a year`() {
        val newYear = arrayOf(LocalDate(2027, 1, 1), LocalDate(2027, 1, 2))
        val days = listOf(LocalDate(2026, 11, 30), december(1), december(31), *newYear)
        val expected = streak(december(31)..LocalDate(2027, 1, 2))
        val diary = diaryOf(*days.map(::lunchOn).toTypedArray())
        assertEquals(MealStreak(expected, expected), diary.streakOn(LocalDate(2027, 1, 2)))
    }

    @Test fun `a run after today is current since the date is from the card`() =
        assertEquals(MealStreak(streak(23..24), streak(23..24)), lunchesOn(23, 24).streakOn(december(20)))

    private val aroundMonday = scannedOn(18, 19, 20, 22, 23, 24, 25)

    @Test fun `a calculated day keeps the streak but adds nothing`() {
        val whole = StreakDays(days(18..25), 7)
        val diary = diaryOf(*aroundMonday, calculatedOn(21))
        assertEquals(MealStreak(whole, whole), diary.streakOn(december(25)))
    }

    @Test fun `an added day joins two streaks`() {
        val joined = StreakDays(days(21..23), 2)
        val diary = diaryOf(*scannedOn(21, 23), entries = listOf(lunches(22, 1)))
        assertEquals(MealStreak(joined, joined), diary.streakOn(thursday))
    }

    @Test fun `a day whose last meal is taken off ends the streak`() {
        val diary = diaryOf(*aroundMonday, calculatedOn(21), entries = listOf(lunches(21, 0)))
        assertEquals(MealStreak(streak(22..25), streak(22..25)), diary.streakOn(december(25)))
    }

    @Test fun `a streak starts on a scanned day`() {
        val diary = diaryOf(*scannedOn(21, 22), entries = listOf(lunches(20, 1)))
        assertEquals(MealStreak(streak(21..22), streak(21..22)), diary.streakOn(december(22)))
    }

    @Test fun `an added day after the last scan keeps the streak`() {
        val diary = diaryOf(*scannedOn(21, 22), entries = listOf(lunches(23, 1)))
        assertEquals(StreakDays(days(21..23), 2), diary.streakOn(thursday)?.current)
    }

    @Test fun `added days alone are no streak`() =
        assertNull(diaryOf(entries = listOf(lunches(21, 1), lunches(22, 1))).streakOn(thursday))

    @Test fun `more scanned days are better than more days`() {
        val diary = diaryOf(*scannedOn(1, 7, 8), entries = listOf(lunches(2, 1), lunches(3, 1), lunches(4, 1)))
        assertEquals(streak(7..8), diary.streakOn(thursday)?.best)
    }

    private val monday = scanOn(december(21), numbers(21, m(0, 1, 0), counter = 100, balance = m(10, 20, 15)))
    private val tuesday = scanOn(december(22), numbers(22, m(0, 1, 0), counter = 103, balance = m(10, 19, 15)))

    private fun streakOf(vararg scans: SavedScan, today: LocalDate = thursday) =
        assertNotNull(mealHistory(scans.toList(), carriesOver = true, hasTenDayPeriods = false)).withEntries().streakOn(today)

    @Test fun `a late scan brings the streak back`() {
        assertEquals(MealStreak(null, streak(21..22)), streakOf(monday, tuesday))
        val late = scanOn(thursday, numbers(23, m(0, 1, 0), counter = 106, balance = m(10, 18, 15)))
        assertEquals(MealStreak(streak(21..23), streak(21..23)), streakOf(monday, tuesday, late))
    }

    @Test fun `a day that was not scanned breaks the streak`() {
        val wednesday = scanOn(december(23), numbers(23, m(0, 1, 0), counter = 106, balance = m(10, 18, 15)))
        assertEquals(MealStreak(streak(23..23), streak(23..23)), streakOf(monday, wednesday, today = december(23)))
    }

    @Test fun `a replacement card carries the streak on`() {
        val replacement = scanOn(december(23), numbers(23, m(0, 1, 0), counter = 3).copy(cardUid = "04BB"))
        assertEquals(MealStreak(streak(21..23), streak(21..23)), streakOf(monday, tuesday, replacement, today = december(23)))
    }

    @Test fun `a day with only a purchase does not count`() {
        val bought = numbers(23, m(0, 0, 0), counter = 105, balance = m(10, 24, 15), left = m(5, 0, 5))
        val purchase = scanOn(december(23), bought)
        assertEquals(MealStreak(streak(21..22), streak(21..22)), streakOf(monday, tuesday, purchase, today = december(23)))
    }

    @Test fun `a day before a top up is not scanned`() {
        val bought = numbers(22, m(0, 0, 0), counter = 105, balance = m(10, 23, 15), left = m(5, 1, 5))
        val first = monday.copy(lastSeen = scanOn(december(22), bought).lastSeen)
        val best = streakOf(first, scanOn(december(22), bought))?.best
        assertEquals(StreakDays(days(21..22), 1), best)
    }

    @Test fun `a scan the next morning is in time`() {
        val first = scanOn(december(22), monday.numbers)
        val second = scanOn(december(23), tuesday.numbers)
        val both = streak(21..22)
        assertEquals(MealStreak(both, both), streakOf(first, second, today = december(23)))
    }
}
