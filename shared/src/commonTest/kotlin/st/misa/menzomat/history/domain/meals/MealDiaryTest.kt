package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.model.DayMeal
import st.misa.menzomat.history.domain.model.MealNote
import st.misa.menzomat.history.domain.model.UndatedAnswer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MealDiaryTest {
    private fun history(vararg records: MealRecord, starts: List<CountedStart> = emptyList()) = MealHistory(
        records = records.toList(),
        possible = emptyList(),
        firstDay = december(1),
        lastDay = december(24),
        starts = starts,
    )

    private fun days(range: IntRange) = december(range.first)..december(range.last)

    private fun undated(range: IntRange, meals: MealBalance) = MealRecord(days(range), meals)

    private fun scanned(day: Int, meals: MealBalance) = MealRecord(days(day..day), meals, MealSource.LastTransaction)

    private fun calculated(day: Int, meals: MealBalance) = MealRecord(days(day..day), meals, MealSource.Calculated)

    private fun entered(day: Int, meals: MealBalance) = MealRecord(days(day..day), meals, MealSource.Entered)

    private fun lunches(day: Int, count: Int) = DayMeal(december(day), Meal.Lunch, count)

    private fun dinners(day: Int, count: Int) = DayMeal(december(day), Meal.Dinner, count)

    private fun answer(range: IntRange, meals: MealBalance) = UndatedAnswer(days(range), meals)

    /** December up to its first scan on [upTo]. The student answered when there is a [total]. */
    private fun start(upTo: Int, shown: MealBalance, suggested: MealBalance, total: MealBalance?, isClosed: Boolean = false) =
        CountedStart(
            MonthStart(YearMonth(2026, 12), december(upTo), shown, emptyMap(), suggested, isCertain = false),
            total,
            isClosed = isClosed,
            isAnswered = total != null,
        )

    private fun MealDiary.on(day: Int) = days.getValue(december(day))

    private val MealDiary.line get() = lines.single()

    @Test
    fun `an added meal comes from the undated ones`() {
        val diary = history(undated(14..17, m(1, 2, 2))).withEntries(listOf(dinners(15, 1)))

        assertEquals(m(0, 0, 1), diary.on(15).entered)
        assertEquals(m(1, 2, 1), diary.line.left)
        assertEquals(m(0, 0, 1), diary.line.onDays)
    }

    @Test
    fun `an added meal that was not undated is one more`() {
        val diary = history(scanned(14, m(0, 1, 0))).withEntries(listOf(lunches(16, 1)))

        assertEquals(m(0, 1, 0), diary.on(16).entered)
        assertTrue(diary.lines.isEmpty())
    }

    @Test
    fun `of two lines the one that ends first gives the meal`() {
        val diary = history(undated(14..18, m(0, 0, 1)), undated(18..21, m(0, 0, 1))).withEntries(listOf(dinners(18, 1)))

        assertEquals(listOf(MealBalance.NONE, m(0, 0, 1)), diary.lines.map { it.left })
    }

    @Test
    fun `the next line gives the next meal`() {
        val diary = history(undated(14..18, m(0, 0, 1)), undated(18..21, m(0, 0, 1))).withEntries(listOf(dinners(18, 2)))

        assertEquals(listOf(MealBalance.NONE, MealBalance.NONE), diary.lines.map { it.left })
        assertEquals(m(0, 0, 2), diary.on(18).total)
    }

    @Test
    fun `a meal added and then scanned is one meal`() {
        val diary = history(scanned(15, m(0, 0, 1))).withEntries(listOf(dinners(15, 1)))

        assertEquals(m(0, 0, 1), diary.on(15).scanned)
        assertEquals(MealBalance.NONE, diary.on(15).entered)
    }

    @Test
    fun `the last transaction counts when it shows more`() {
        val diary = history(scanned(15, m(0, 0, 2))).withEntries(listOf(dinners(15, 1)))

        assertEquals(m(0, 0, 2), diary.on(15).total)
    }

    @Test
    fun `a calculated meal can be taken off`() {
        val diary = history(scanned(21, m(0, 1, 0)), calculated(21, m(0, 0, 1))).withEntries(listOf(dinners(21, 0)))

        assertEquals(m(0, 1, 0), diary.on(21).total)
        assertEquals(m(0, 1, 1), diary.on(21).counted)
        assertEquals(setOf(Meal.Dinner), diary.on(21).changed)
    }

    @Test
    fun `a scanned meal can not be taken off`() {
        val diary = history(scanned(21, m(0, 1, 0))).withEntries(listOf(lunches(21, 0)))

        assertEquals(m(0, 1, 0), diary.on(21).total)
    }

    @Test
    fun `an entered meal goes before a calculated one`() {
        val diary = history(calculated(1, m(0, 1, 0)), entered(1, m(0, 1, 0))).withEntries(listOf(lunches(1, 1)))

        assertEquals(m(0, 1, 0), diary.on(1).calculated)
        assertEquals(MealBalance.NONE, diary.on(1).entered)
    }

    @Test
    fun `a changed number counts`() {
        val diary = history(undated(14..17, m(1, 2, 2))).withEntries(undatedAnswers = listOf(answer(14..17, m(0, 2, 3))))

        assertEquals(m(0, 2, 3), diary.line.left)
        assertEquals(m(1, 2, 2), diary.line.suggested)
        assertTrue(diary.line.isShown)
    }

    @Test
    fun `an answer leaves other lines alone`() {
        val diary = history(undated(14..17, m(1, 2, 2)), undated(18..20, m(0, 1, 0)))
            .withEntries(undatedAnswers = listOf(answer(14..17, m(0, 2, 3)), answer(14..18, m(5, 5, 5))))

        assertEquals(listOf(m(0, 2, 3), m(0, 1, 0)), diary.lines.map { it.left })
        assertEquals(listOf(true, false), diary.lines.map { it.isAnswered })
    }

    @Test
    fun `the number includes the meals on days`() {
        val diary = history(undated(14..17, m(0, 0, 2)))
            .withEntries(listOf(dinners(15, 1)), listOf(answer(14..17, m(0, 0, 4))))

        assertEquals(m(0, 0, 3), diary.line.left)
        assertEquals(m(0, 0, 1), diary.line.suggested)
        assertEquals(m(0, 0, 6), diary.line.numberToKeep(m(0, 0, 5)))
        assertNull(diary.line.numberToKeep(m(0, 0, 1)))
    }

    @Test
    fun `a meal beyond the number stays one more`() {
        val history = history(undated(14..17, m(0, 0, 1)))
        val added = listOf(dinners(15, 1), dinners(16, 1))

        val diary = history.withEntries(added)

        assertEquals(MealBalance.NONE, diary.line.left)
        assertEquals(m(0, 0, 2), diary.line.onDays)

        val kept = assertNotNull(diary.line.numberToKeep(m(0, 0, 1)))
        assertEquals(m(0, 0, 1), history.withEntries(added, listOf(answer(14..17, kept))).line.left)
    }

    @Test
    fun `a line is gone once its meals are on days`() {
        val history = history(undated(14..17, m(0, 0, 1)))

        assertFalse(history.withEntries(listOf(dinners(15, 1))).line.isShown)
        assertTrue(history.withEntries().line.isShown)
    }

    @Test
    fun `a line down to nothing stays`() {
        val history = history(undated(14..17, m(1, 2, 2)))
        val none = listOf(answer(14..17, MealBalance.NONE))

        val diary = history.withEntries(undatedAnswers = none)

        assertEquals(MealBalance.NONE, diary.line.left)
        assertTrue(diary.line.isShown)
        assertFalse(history.withEntries(listOf(dinners(15, 1)), none).line.isShown)
    }

    @Test
    fun `two of a meal a day is the most`() {
        val diary = history(scanned(14, m(0, 1, 0)), undated(14..17, m(1, 2, 2))).withEntries()

        assertEquals(m(8, 7, 8), diary.line.most)
    }

    @Test
    fun `the first logged day takes from the line before it`() {
        val start = start(22, shown = m(0, 0, 1), suggested = m(0, 4, 13), total = m(0, 4, 13))
        val history = history(undated(1..21, m(0, 4, 12)), scanned(22, m(0, 0, 1)), starts = listOf(start))

        val line = history.withEntries(listOf(lunches(22, 1))).line

        assertEquals(m(0, 3, 12), line.left)
        assertEquals(m(44, 43, 43), line.most)
        assertEquals(m(0, 4, 13), line.numberToKeep(line.left))
        assertTrue(december(22) in line)
    }

    @Test
    fun `an open question has a line that is not shown`() {
        val open = start(22, shown = m(0, 0, 1), suggested = m(0, 4, 13), total = null)
        val history = history(scanned(22, m(0, 0, 1)), starts = listOf(open))

        val line = history.withEntries().line

        assertEquals(MealBalance.NONE, line.left)
        assertEquals(m(0, 4, 12), line.suggested)
        assertFalse(line.isShown)

        val closed = history.copy(starts = listOf(open.copy(isClosed = true)))
        assertTrue(closed.withEntries().line.isShown)
        assertTrue(closed.withEntries(listOf(lunches(10, 1))).line.isShown)
    }

    @Test
    fun `the first of the month can be changed`() {
        val start = start(1, shown = m(0, 1, 0), suggested = m(0, 2, 0), total = m(0, 2, 0))
        val history = history(scanned(1, m(0, 1, 0)), entered(1, m(0, 1, 0)), starts = listOf(start))

        val diary = history.withEntries()

        assertEquals(m(0, 1, 0), diary.on(1).scanned)
        assertEquals(m(0, 1, 0), diary.on(1).entered)
        assertFalse(diary.line.isShown)

        val changed = history.withEntries(listOf(lunches(1, 1)))
        assertEquals(MealBalance.NONE, changed.on(1).entered)
        assertTrue(changed.lines.isEmpty())
    }

    @Test
    fun `notes are kept by day and meal`() {
        val notes = listOf(
            MealNote(december(14), Meal.Lunch, "Soup"),
            MealNote(december(14), Meal.Dinner, "Beans"),
        )

        val diary = history().withEntries(notes = notes)

        assertEquals(mapOf(december(14) to mapOf(Meal.Lunch to "Soup", Meal.Dinner to "Beans")), diary.notes)
    }
}
