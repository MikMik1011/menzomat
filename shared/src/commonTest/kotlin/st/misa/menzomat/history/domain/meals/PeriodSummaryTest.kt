package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.model.DayMeal
import st.misa.menzomat.history.domain.model.UndatedAnswer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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
        starts: List<CountedStart> = emptyList(),
    ) = MealHistory(records.toList(), possible, firstDay, lastDay, starts)

    /** One lunch that could be from any of [days]. */
    private fun undatedLunch(days: LocalDateRange) =
        history(MealRecord(days, lunch), possible = listOf(PossibleMeal(Meal.Lunch, days))).withEntries()

    private fun MonthSummary.day(day: Int): CalendarDay = days[day - 1]

    /** The days of the month that carry the band. */
    private val MonthSummary.shaded: List<Int> get() = days.filterNot { it.undated.isEmpty }.map { it.date.day }

    /** December up to its first scan on the 9th, which shows one lunch. The student answered when there is a [total]. */
    private fun start(total: MealBalance? = null) = CountedStart(
        MonthStart(december, december(9), lunch, emptyMap(), MealBalance(0, 4, 0), isCertain = false),
        total,
        isAnswered = total != null,
    )

    private val MonthSummary.lines get() = undated.map { it.days to it.left }

    @Test
    fun `a month has every day with its meals`() {
        val summary = history(on(december(3), MealBalance(1, 1, 0)), on(december(31), lunch)).withEntries().summaryOf(december)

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
        ).withEntries().summaryOf(2026)

        assertEquals(List(10) { MealBalance.NONE } + lunch + MealBalance(0, 1, 1), summary.months)
        assertEquals(MealBalance(0, 2, 1), summary.total)
    }

    @Test
    fun `undated meals count in their month and year`() {
        val days = december(15)..december(16)
        val history = undatedLunch(days)

        val month = history.summaryOf(december)
        assertEquals(lunch, month.total)
        assertEquals(listOf(days to lunch), month.lines)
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
        ).withEntries().summaryOf(december)

        val day = summary.day(17)
        assertEquals(lunch, day.meals)
        assertEquals(setOf(Meal.Breakfast, Meal.Dinner), day.notLogged)
        assertEquals(MealBalance(1, 0, 0), day.undated)
        assertEquals(setOf(Meal.Breakfast), day.notKnown)
    }

    @Test
    fun `a meal that may have been eaten is gray too`() {
        fun notLogged(meals: MealBalance, vararg possible: Meal): Set<Meal> {
            val day = december(17)
            return history(on(day, meals), possible = possible.map { PossibleMeal(it, day..day) }, lastDay = day)
                .withEntries().summaryOf(december).day(17).notLogged
        }

        assertEquals(setOf(Meal.Breakfast, Meal.Lunch), notLogged(MealBalance(0, 0, 1), Meal.Dinner))
        assertEquals(setOf(Meal.Breakfast, Meal.Dinner), notLogged(lunch, Meal.Lunch, Meal.Dinner))
    }

    @Test
    fun `a day without meals has no gray dots`() {
        val summary = history(on(december(17), lunch)).withEntries().summaryOf(december)

        assertEquals(emptySet(), summary.day(16).notLogged)
    }

    @Test
    fun `every day with a meal has all three places`() {
        val summary = history(on(december(17), lunch), MealRecord(december(16)..december(18), MealBalance(0, 0, 1)))
            .withEntries().summaryOf(december)

        assertEquals(setOf(Meal.Breakfast, Meal.Dinner), summary.day(17).notLogged)
        assertEquals(MealBalance(0, 0, 1), summary.day(17).undated)
        assertEquals(emptySet(), summary.day(16).notLogged)
    }

    @Test
    fun `a meal put on a day of the month before moves there`() {
        val days = LocalDate(2026, 11, 27)..december(2)
        val diary = history(MealRecord(days, MealBalance(0, 2, 1)))
            .withEntries(listOf(DayMeal(LocalDate(2026, 11, 29), Meal.Lunch, 1)))

        val before = diary.summaryOf(november)
        val after = diary.summaryOf(december)
        assertEquals(lunch, before.total)
        assertEquals(MealBalance(0, 1, 1), after.total)
        assertEquals(listOf(days to MealBalance(0, 1, 1)), before.lines)
        assertEquals(before.undated, after.undated)
    }

    @Test
    fun `a day without a scan is marked`() {
        val summary = history(
            on(december(20), MealBalance(0, 0, 1)),
            MealRecord(december(22)..december(22), lunch, MealSource.LastTransaction),
        ).withEntries(
            listOf(DayMeal(december(21), Meal.Lunch, 1), DayMeal(december(22), Meal.Dinner, 1)),
        ).summaryOf(december)

        assertEquals(listOf(20, 21), summary.days.filter { it.isNotScanned }.map { it.date.day })
    }

    @Test
    fun `not known until the student says`() {
        val days = december(14)..december(17)
        val history = history(MealRecord(days, lunch), possible = listOf(PossibleMeal(Meal.Breakfast, days)))
        val answered = history.withEntries(undatedAnswers = listOf(UndatedAnswer(days, MealBalance(0, 2, 0))))

        assertEquals(setOf(Meal.Breakfast), history.withEntries().summaryOf(december).day(15).notKnown)
        assertEquals(emptySet(), answered.summaryOf(december).day(15).notKnown)
    }

    @Test
    fun `nothing is known around the scans`() {
        fun summary(start: CountedStart) =
            history(firstDay = december(9), lastDay = december(22), starts = listOf(start))
                .withEntries().summaryOf(december)

        val asked = summary(start())
        assertEquals(Meal.entries.toSet(), asked.day(5).notKnown)
        assertEquals(Meal.entries.toSet(), asked.day(23).notKnown)
        assertEquals(emptySet(), asked.day(15).notKnown)

        val answered = summary(start(total = MealBalance(0, 4, 0)))
        assertEquals(emptySet(), answered.day(5).notKnown)
        assertEquals(Meal.entries.toSet(), answered.day(23).notKnown)
    }

    @Test
    fun `the open question of a month is the one to ask`() {
        fun asked(start: CountedStart) =
            history(starts = listOf(start)).withEntries().summaryOf(december).asked?.start

        assertEquals(start(), asked(start()))
        assertNull(asked(start(total = MealBalance(0, 4, 0))))
        assertNull(history(starts = listOf(start())).withEntries().summaryOf(november).asked)
    }

    @Test
    fun `what the app counts is not kept`() {
        val day = history(on(december(21), MealBalance(0, 0, 1))).withEntries().summaryOf(december).day(21)

        assertNull(day.numberToKeep(Meal.Dinner, 1))
        assertEquals(0, day.numberToKeep(Meal.Dinner, 0))
        assertEquals(1, day.numberToKeep(Meal.Lunch, 1))
    }

    @Test
    fun `a range over the end of a month counts in the month it ends in`() {
        val days = LocalDate(2026, 11, 30)..december(2)
        val history = undatedLunch(days)

        val before = history.summaryOf(november)
        val after = history.summaryOf(december)
        assertEquals(MealBalance.NONE, before.total)
        assertEquals(lunch, after.total)
        assertEquals(listOf(days to lunch), before.lines)
        assertEquals(listOf(days to lunch), after.lines)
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
