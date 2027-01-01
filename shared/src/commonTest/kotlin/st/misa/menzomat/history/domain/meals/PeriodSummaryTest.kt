package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PeriodSummaryTest {
    private val november = YearMonth(2026, 11)
    private val december = YearMonth(2026, 12)
    private val lunch = MealBalance(0, 1, 0)

    private fun december(day: Int) = LocalDate(2026, 12, day)

    private fun on(day: LocalDate, meals: MealBalance) = MealRecord(day..day, meals)

    private fun history(
        vararg records: MealRecord,
        possible: List<PossibleMeal> = emptyList(),
        firstDay: LocalDate = LocalDate(2026, 11, 1),
        lastDay: LocalDate = LocalDate(2027, 1, 31),
    ) = MealHistory(records.toList(), possible, firstDay, lastDay)

    /** One lunch that could be from any of [days]. */
    private fun undatedLunch(days: LocalDateRange) =
        history(MealRecord(days, lunch), possible = listOf(PossibleMeal(Meal.Lunch, days)))

    private fun MonthSummary.day(day: Int): CalendarDay = days[day - 1]

    /** The days of the month that carry the band. */
    private val MonthSummary.shaded: List<Int> get() = days.filter { it.isUndated }.map { it.date.day }

    @Test
    fun `a month has every day with its meals`() {
        val summary = history(on(december(3), MealBalance(1, 1, 0)), on(december(31), lunch)).summaryOf(december)

        assertEquals((1..31).map(::december), summary.days.map { it.date })
        assertEquals(MealBalance(1, 1, 0), summary.day(3).meals)
        assertEquals(lunch, summary.day(31).meals)
        assertEquals(MealBalance(1, 2, 0), summary.total)
    }

    @Test
    fun `a year has a count for each of its months`() {
        val summary = history(
            on(LocalDate(2026, 11, 30), lunch),
            on(december(1), MealBalance(0, 1, 1)),
            on(LocalDate(2027, 1, 1), lunch),
        ).summaryOf(2026)

        assertEquals(List(10) { MealBalance.NONE } + lunch + MealBalance(0, 1, 1), summary.months)
        assertEquals(MealBalance(0, 2, 1), summary.total)
    }

    @Test
    fun `undated meals count in their month and year`() {
        val days = december(15)..december(16)
        val history = undatedLunch(days)

        val month = history.summaryOf(december)
        assertEquals(lunch, month.total)
        assertEquals(listOf(MealRecord(days, lunch)), month.undated)
        assertEquals(listOf(15, 16), month.shaded)
        assertTrue(month.days.all { it.meals.isEmpty })

        val year = history.summaryOf(2026)
        assertEquals(lunch, year.months[11])
        assertEquals(lunch, year.total)
    }

    @Test
    fun `a day inside a band keeps its dated meals`() {
        val band = december(14)..december(17)
        val summary = history(
            on(december(17), lunch),
            MealRecord(band, MealBalance(1, 0, 0)),
            possible = listOf(PossibleMeal(Meal.Breakfast, band)),
        ).summaryOf(december)

        assertEquals(CalendarDay(december(17), lunch, notEaten = setOf(Meal.Dinner), isUndated = true), summary.day(17))
    }

    @Test
    fun `meals before the last one of the day are not eaten`() {
        fun notEaten(meals: MealBalance, vararg possible: Meal): Set<Meal> {
            val day = december(17)
            return history(on(day, meals), possible = possible.map { PossibleMeal(it, day..day) }, lastDay = day)
                .summaryOf(december).day(17).notEaten
        }

        assertEquals(setOf(Meal.Breakfast, Meal.Lunch), notEaten(MealBalance(0, 0, 1), Meal.Dinner))
        assertEquals(setOf(Meal.Breakfast), notEaten(lunch, Meal.Lunch, Meal.Dinner))
    }

    @Test
    fun `a day without meals has no gray dots`() {
        val summary = history(on(december(17), lunch)).summaryOf(december)

        assertEquals(emptySet(), summary.day(16).notEaten)
    }

    @Test
    fun `a range over the end of a month counts in the month it ends in`() {
        val days = LocalDate(2026, 11, 30)..december(2)
        val history = undatedLunch(days)

        val before = history.summaryOf(november)
        val after = history.summaryOf(december)
        assertEquals(MealBalance.NONE, before.total)
        assertEquals(lunch, after.total)
        assertEquals(listOf(MealRecord(days, lunch)), before.undated)
        assertEquals(listOf(MealRecord(days, lunch)), after.undated)
        assertEquals(listOf(30), before.shaded)
        assertEquals(listOf(1, 2), after.shaded)

        val year = history.summaryOf(2026)
        assertEquals(MealBalance.NONE, year.months[10])
        assertEquals(lunch, year.months[11])
    }

    @Test
    fun `a range over new year counts in the new year`() {
        val history = undatedLunch(december(31)..LocalDate(2027, 1, 1))

        assertEquals(MealBalance.NONE, history.summaryOf(2026).total)
        assertEquals(lunch, history.summaryOf(2027).total)
    }

    @Test
    fun `a period is empty only without any meals`() {
        val history = undatedLunch(LocalDate(2026, 11, 30)..december(2))

        assertTrue(history.summaryOf(YearMonth(2026, 10)).isEmpty)
        assertFalse(history.summaryOf(november).isEmpty)
        assertFalse(history.summaryOf(december).isEmpty)
        assertFalse(history.summaryOf(2026).isEmpty)
        assertTrue(history.summaryOf(2027).isEmpty)
    }

    @Test
    fun `weeks start on Monday and are filled up with nulls`() {
        val weeks = calendarWeeks(december)

        assertEquals(5, weeks.size)
        assertTrue(weeks.all { it.size == 7 })
        assertEquals(listOf(null) + (1..6).map(::december), weeks.first())
        assertEquals((28..31).map(::december) + List(3) { null }, weeks.last())
    }

    @Test
    fun `a month can fill its weeks exactly`() {
        val weeks = calendarWeeks(YearMonth(2027, 2))

        assertEquals((1..28).map { LocalDate(2027, 2, it) }.chunked(7), weeks)
    }

    @Test
    fun `a leap year has its last day of February`() {
        assertEquals(LocalDate(2028, 2, 29), calendarWeeks(YearMonth(2028, 2)).last().last { it != null })
    }
}
