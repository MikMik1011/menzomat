package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.history.domain.model.DayMeal
import st.misa.menzomat.history.domain.model.MealNote
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedHistory
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.UndatedAnswer
import kotlin.random.Random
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
    fun `a dinner put on the first logged day stays with its line when the month is answered`() {
        val shown = m(0, 1, 0)
        val suggested = m(0, 1, 7)
        val added = listOf(dinners(22, 1))
        val open = history(
            scanned(22, shown),
            undated(22..24, m(0, 0, 1)),
            starts = listOf(start(22, shown, suggested, total = null)),
        )
        val answered = history(
            undated(1..21, m(0, 0, 7)),
            scanned(22, shown),
            undated(22..24, m(0, 0, 1)),
            starts = listOf(start(22, shown, suggested, total = suggested)),
        )

        assertEquals(listOf(MealBalance.NONE, MealBalance.NONE), open.withEntries(added).lines.map { it.left })
        val diary = answered.withEntries(added)

        assertEquals(listOf(m(0, 0, 7), MealBalance.NONE), diary.lines.map { it.left })
        assertEquals(suggested, diary.lines.first().numberToKeep(m(0, 0, 7)))
        assertEquals(m(0, 1, 1), diary.on(22).total)
    }

    @Test
    fun `answering the month does not take the meals added from another line`() {
        val added = listOf(dinners(7, 1), dinners(9, 2))
        val open = history(
            undated(7..12, m(0, 0, 1)),
            starts = listOf(start(7, MealBalance.NONE, suggested = m(0, 0, 1), total = null)),
        )
        val answered = history(
            undated(1..7, m(0, 0, 1)),
            undated(7..12, m(0, 0, 1)),
            starts = listOf(start(7, MealBalance.NONE, suggested = m(0, 0, 1), total = m(0, 0, 1))),
        )

        assertEquals(m(0, 0, 3), open.withEntries(added).lines.last().onDays)
        val diary = answered.withEntries(added)

        assertEquals(listOf(m(0, 0, 1), MealBalance.NONE), diary.lines.map { it.left })
        assertEquals(listOf(MealBalance.NONE, m(0, 0, 3)), diary.lines.map { it.onDays })
        assertTrue(diary.lines.first().isShown)
    }

    @Test
    fun `a calculated meal taken off does not go back to the line`() {
        val diary = history(calculated(15, m(0, 0, 1)), undated(14..17, m(0, 0, 1))).withEntries(listOf(dinners(15, 0)))

        assertEquals(MealBalance.NONE, diary.on(15).total)
        assertEquals(m(0, 0, 1), diary.line.left)
        assertEquals(MealBalance.NONE, diary.line.onDays)
    }

    @Test
    fun `a day can have meals from all three sources`() {
        val diary = history(scanned(15, m(1, 0, 0)), calculated(15, m(0, 1, 0))).withEntries(listOf(dinners(15, 1)))

        val expected = DayMeals(m(1, 0, 0), m(0, 1, 0), m(0, 0, 1), counted = m(1, 1, 0), changed = setOf(Meal.Dinner))
        assertEquals(expected, diary.on(15))
        assertEquals(m(1, 1, 1), diary.on(15).total)
    }

    @Test
    fun `a line of one day has its meals on that day`() {
        val open = start(1, shown = m(0, 1, 0), suggested = m(0, 2, 0), total = null)

        val asked = history(scanned(1, m(0, 1, 0)), starts = listOf(open)).withEntries()
        val closed = history(scanned(1, m(0, 1, 0)), starts = listOf(open.copy(isClosed = true))).withEntries()

        assertFalse(asked.line.isShown)
        assertTrue(closed.line.isShown)
        assertEquals(MealBalance.NONE, closed.line.left)
        assertEquals(MealBalance.NONE, closed.line.onDays)
        assertEquals(m(2, 1, 2), closed.line.most)
    }

    @Test
    fun `the number kept for a line leaves it that much and the others as they were`() {
        val random = Random(1)
        repeat(3000) {
            val case = random.case()
            val lines = case.diary().lines
            for (line in lines) {
                val lefts = listOf(MealBalance.NONE, line.most, random.upTo(line.most), random.upTo(line.most))
                for (left in lefts) {
                    val kept = case.keeping(line, left)
                    val diary = kept.diary()
                    val after = diary.lines.associateBy { it.days }
                    // A month's start of one day has nowhere to leave meals, so they all land on that day.
                    val isOnItsDay = line.start != null && line.days.start == line.days.endInclusive

                    if (isOnItsDay) {
                        // The suggestion brings back the app's number, also when the student had put more on the day.
                        val onDay = if (left == line.suggested) line.app else line.onDays + left
                        assertEquals(onDay + line.start.start.shown, line.numberToKeep(left), "$case $line $left")
                        assertEquals(onDay, diary.days[line.days.start]?.entered ?: MealBalance.NONE, "$case $line $left")
                        assertEquals(onDay, after[line.days]?.onDays, "$case $line $left")
                    }
                    assertEquals(if (isOnItsDay) MealBalance.NONE else left, after[line.days]?.left, "$case $line $left")
                    for (other in lines.filter { it.days != line.days }) {
                        val now = after.getValue(other.days)
                        // The meals that land on a day leave less room on it for the lines that cover it.
                        assertEquals(if (isOnItsDay) other.copy(most = now.most) else other, now, "$case $line $left")
                    }
                }
            }
        }
    }

    /** A history with what the student entered, so that one of its numbers can be changed. */
    private inner class Case(
        val records: List<MealRecord>,
        val start: CountedStart?,
        val added: List<DayMeal>,
        val answers: List<UndatedAnswer>,
    ) {
        fun diary(): MealDiary {
            val all = records + listOfNotNull(start?.record())
            return history(*all.toTypedArray(), starts = listOfNotNull(start)).withEntries(added, answers)
        }

        /** The meals a month's total adds, as the history counts them. */
        private fun CountedStart.record(): MealRecord? {
            val total = total ?: return null
            val meals = mealBalance { maxOf(total[it] - start.shown[it], 0) }
            val isOnOneDay = start.days.start == start.days.endInclusive
            val source = if (isAnswered && isOnOneDay) MealSource.Entered else MealSource.Calculated
            return if (meals.isEmpty) null else MealRecord(start.days, meals, source)
        }

        fun keeping(line: UndatedLine, left: MealBalance): Case {
            val number = line.numberToKeep(left)
            if (line.start != null) {
                return Case(records, line.start.copy(total = number, isClosed = false, isAnswered = true), added, answers)
            }
            val others = answers.filter { it.days != line.days }
            return Case(records, start, added, others + listOfNotNull(number?.let { UndatedAnswer(line.days, it) }))
        }

        override fun toString() = "$records $start $added $answers"
    }

    private fun Random.upTo(most: MealBalance) = mealBalance { nextInt(most[it] + 1) }

    /** Lines that overlap, most of the time with a month's start among them. */
    private fun Random.case(): Case {
        fun meals(most: Int) = upTo(m(most, most, most))
        val upTo = 1 + nextInt(10)
        val shown = meals(1)
        val total = if (nextBoolean()) shown + meals(3) else null
        val start = start(upTo, shown, shown + meals(3), total, isClosed = total == null && nextBoolean())
            .takeIf { nextInt(3) > 0 }
        val ranges = List(nextInt(4)) {
            val from = 1 + nextInt(9)
            from..from + 1 + nextInt(10 - from)
        }.distinct().filter { days(it) != start?.start?.days }
        val dated = List(nextInt(4)) {
            val day = 1 + nextInt(10)
            if (nextBoolean()) scanned(day, meals(1)) else calculated(day, meals(1))
        }.distinctBy { it.days to it.source }
        val added = List(nextInt(6)) { DayMeal(december(1 + nextInt(10)), Meal.entries[nextInt(3)], nextInt(4)) }
            .distinctBy { it.date to it.meal }
        val answers = ranges.filter { nextBoolean() }.map { answer(it, meals(3)) }
        return Case(ranges.map { undated(it, meals(2)) } + dated, start, added, answers)
    }

    /** A scan on the 14th, and one on the 17th after two hidden lunches, a top-up and another lunch. */
    private val lunchScans = listOf(
        scanOn(december(14), numbers(14, m(0, 1, 0), counter = 100, balance = m(10, 10, 10), left = m(5, 10, 5))),
        scanOn(december(17), numbers(17, m(0, 1, 0), counter = 111, balance = m(10, 12, 10), left = m(5, 5, 5))),
    )

    @Test
    fun `a meal of a line that was not changed is not kept with it`() {
        val card = Scans(lunchScans)
        val added = Entries(listOf(dinners(17, 1)), months = listOf(MonthAnswer(december, eaten = null)))
        val line = card.diary(added).lines.single { it.start == null }
        assertEquals(m(0, 2, 0), line.left)
        assertEquals(m(0, 0, 1), line.onDays)

        val changed = added.with(line, m(0, 1, 0))

        assertEquals(m(0, 3, 1), card.totalOf(changed))
        assertEquals(m(0, 3, 0), card.totalOf(changed.copy(dayMeals = emptyList())))
        val withDinner = numbers(17, m(0, 1, 1), counter = 114, balance = m(10, 12, 9), left = m(5, 5, 5))
        assertEquals(m(0, 3, 1), Scans(lunchScans + scanOn(december(18), withDinner)).totalOf(changed))
    }

    @Test
    fun `a meal set back to the suggestion is not kept`() {
        val card = Scans(lunchScans)
        val added = Entries(listOf(dinners(17, 1)), months = listOf(MonthAnswer(december, eaten = null)))
        fun line(entries: Entries) = card.diary(entries).lines.single { it.start == null }
        val raised = added.with(line(added), m(0, 1, 1))
        assertEquals(m(0, 1, 1), line(raised).left)

        val lowered = raised.with(line(raised), m(0, 1, 0))

        assertEquals(listOf(m(0, 1, 0)), lowered.undated.map { it.eaten })
        assertEquals(emptyList(), lowered.with(line(lowered), m(0, 2, 0)).undated)
    }

    @Test
    fun `a number of the student stays when another meal is set back to the suggestion`() {
        val card = Scans(lunchScans)
        fun line(entries: Entries) = card.diary(entries).lines.single { it.start == null }
        val added = Entries(listOf(dinners(17, 1)), months = listOf(MonthAnswer(december, eaten = null)))
        // Two dinners with the one on the 17th, where the second is put too. Breakfast is not the suggestion.
        val both = added.with(line(added), m(1, 1, 1)).set(card, 17, 2)
        assertEquals(m(1, 1, 0), line(both).left)

        val changed = both.with(line(both), m(1, 2, 0))

        assertEquals(m(1, 2, 1), line(changed.set(card, 17, 1)).left)
    }

    @Test
    fun `a meal of the days before the first scan that was not changed is not kept with them`() {
        // Six lunches are gone from the card, and no other meal.
        val first = scanOn(december(22), numbers(22, m(0, 1, 0), balance = m(26, 20, 26)))
        val withDinner = numbers(22, m(0, 1, 1), counter = 103, balance = m(26, 20, 25))
        val card = Scans(listOf(first))
        val later = Scans(listOf(first, scanOn(december(23), withDinner)))
        val answers = mapOf(
            "open" to emptyList(),
            "closed" to listOf(MonthAnswer(december, eaten = null)),
            "answered" to listOf(MonthAnswer(december, m(0, 4, 0))),
        )

        for ((case, months) in answers) {
            val added = Entries(listOf(dinners(22, 1)), months = months)
            val line = card.diary(added).lines.single()
            assertEquals(m(0, 0, 1), line.onDays, case)

            val changed = added.with(line, m(0, 2, 0))

            assertEquals(listOf(MonthAnswer(december, m(0, 3, 0), line.onLastDay)), changed.months, case)
            assertEquals(m(0, 3, 1), card.totalOf(changed), case)
            assertEquals(m(0, 3, 0), card.totalOf(changed.copy(dayMeals = emptyList())), case)
            assertEquals(m(0, 3, 1), later.totalOf(changed), case)
        }
    }

    @Test
    fun `an added meal that its line was changed with stays one when it is scanned`() {
        val added = Entries(listOf(dinners(17, 1)), months = listOf(MonthAnswer(december, eaten = null)))
        val line = Scans(lunchScans).diary(added).lines.single { it.start == null }
        val withDinner = numbers(17, m(0, 1, 1), counter = 114, balance = m(10, 12, 9), left = m(5, 5, 5))
        val later = Scans(lunchScans + scanOn(december(18), withDinner))

        // Two more dinners, besides the one on the 17th.
        val changed = added.with(line, m(0, 2, 2))
        assertEquals(m(0, 4, 3), Scans(lunchScans).totalOf(changed))
        assertEquals(m(0, 4, 3), later.totalOf(changed))

        // Saved again after the scan, with another meal changed.
        val again = changed.with(later.diary(changed).lines.single { it.start == null }, m(0, 1, 2))
        assertEquals(m(0, 3, 3), later.totalOf(again))
    }

    @Test
    fun `a meal added on the first logged day stays one when it is scanned after the month was answered`() {
        // Six lunches and ten dinners are gone from the card.
        val first = scanOn(december(22), numbers(22, m(0, 1, 0), balance = m(26, 20, 16)))
        val added = Entries(listOf(dinners(22, 1)))
        val line = Scans(listOf(first)).diary(added).lines.single()
        val changed = added.with(line, line.suggested - m(0, 0, 1))
        val total = Scans(listOf(first)).totalOf(changed)
        val withDinner = numbers(22, m(0, 1, 1), counter = 103, balance = m(26, 20, 15))
        val later = Scans(listOf(first, scanOn(december(23), withDinner)))

        assertEquals(total, later.totalOf(changed))
        // A second one, which nobody had added, is one more.
        val withTwo = numbers(22, m(0, 1, 2), counter = 106, balance = m(26, 20, 14))
        assertEquals(total + m(0, 0, 1), Scans(later.scans + scanOn(december(24), withTwo)).totalOf(changed))
    }

    @Test
    fun `a meal taken off the last day after its line was changed goes back to the line`() {
        val card = Scans(lunchScans)
        val changed = closed.set(card, 17, 1).let { it.with(card.line(it), m(0, 2, 2)) }

        assertEquals(m(0, 2, 3), card.line(changed.set(card, 17, null)).left)
    }

    @Test
    fun `a meal added on the last day after its line was changed stays one when it is scanned`() {
        val card = Scans(lunchScans)
        val later = card.withDinnerOnThe17th()
        val changed = closed.with(card.line(closed), m(0, 2, 2)).set(card, 17, 1)
        assertEquals(m(0, 2, 1), card.line(changed).left)
        assertEquals(card.totalOf(changed), later.totalOf(changed))

        // A second one after the scan still comes out of the line.
        val second = changed.set(later, 17, 2)
        assertEquals(m(0, 2, 0), later.line(second).left)
        assertEquals(later.totalOf(changed), later.totalOf(second))
    }

    @Test
    fun `a meal moved off the last day leaves a later one there to count`() {
        val card = Scans(lunchScans)
        val changed = closed.set(card, 17, 1).let { it.with(card.line(it), m(0, 2, 2)) }
        val moved = changed.set(card, 17, null).set(card, 16, 1)

        assertEquals(card.totalOf(changed), card.totalOf(moved))
        assertEquals(card.totalOf(moved) + m(0, 0, 1), card.withDinnerOnThe17th().totalOf(moved))
    }

    @Test
    fun `an answer from before the last day was kept follows the days from the next change on`() {
        val card = Scans(lunchScans)
        val added = closed.set(card, 17, 1)
        val old = added.with(card.line(added), m(0, 2, 2)).run { copy(undated = undated.map { it.copy(onLastDay = null) }) }
        val changed = old.set(card, 17, 2)

        assertEquals(m(0, 2, 1), card.line(changed).left)
        assertEquals(card.totalOf(changed), card.withDinnerOnThe17th().totalOf(changed))
    }

    /** A question about the days before the first scan that nobody answers. */
    private val closed = Entries(emptyList(), months = listOf(MonthAnswer(YearMonth(2026, 12), eaten = null)))

    private fun Scans.line(entries: Entries) = diary(entries).lines.single { it.start == null }

    private fun Scans.withDinnerOnThe17th() =
        Scans(scans + scanOn(december(18), numbers(17, m(0, 1, 1), counter = 114, balance = m(10, 12, 9), left = m(5, 5, 5))))

    private fun Entries.set(card: Scans, day: Int, dinners: Int?) = set(card, december(day), Meal.Dinner, dinners)

    @Test
    fun `saving the suggestion of a line drops the number of a meal that was put on a day`() {
        val card = Scans(lunchScans)
        fun line(entries: Entries) = card.diary(entries).lines.single { it.start == null }
        val closed = Entries(emptyList(), months = listOf(MonthAnswer(december, eaten = null)))
        val raised = closed.with(line(closed), m(0, 3, 1)).set(card, 17, 1)
        assertEquals(m(0, 3, 0), line(raised).left)
        assertEquals(m(0, 2, 0), line(raised).suggested)

        val saved = raised.with(line(raised), line(raised).suggested)

        assertEquals(emptyList(), saved.undated)
        val withDinner = numbers(17, m(0, 1, 1), counter = 114, balance = m(10, 12, 9), left = m(5, 5, 5))
        assertEquals(1, Scans(lunchScans + scanOn(december(18), withDinner)).totalOf(saved).dinner)
    }

    @Test
    fun `saving the suggestion for the days before the first scan brings back the whole of it`() {
        val first = scanOn(december(22), numbers(22, m(0, 1, 0), balance = m(26, 20, 26)))
        val card = Scans(listOf(first))
        val open = Entries(emptyList())
        val start = assertNotNull(card.diary(open).lines.single().start).start
        val answered = open.copy(months = listOf(MonthAnswer(december, start.suggested + m(0, 1, 1), m(0, 0, 0))))
            .set(card, 22, 1)
        val line = card.diary(answered).lines.single()
        assertEquals(line.suggested + m(0, 1, 0), line.left)

        val saved = answered.with(line, line.suggested)

        assertEquals(listOf(start.suggested), saved.months.map { it.eaten })
        val withDinner = numbers(22, m(0, 1, 1), counter = 103, balance = m(26, 20, 25))
        assertEquals(1, Scans(listOf(first, scanOn(december(23), withDinner))).totalOf(saved).dinner)
    }

    @Test
    fun `a changed line leaves the other meals as they were also after another scan`() {
        val random = Random(1)
        var changes = 0
        repeat(4000) {
            val card = random.card()
            var entries = random.entries()
            if (random.nextBoolean()) {
                card.diary(entries).lines.randomOrNull(random)?.let { entries = entries.with(it, random.changed(it).second) }
            }
            // The meals of a one-day line are on that day, which also narrows the days of the ones after them.
            val line = card.diary(entries).lines.filter { it.days.start < it.days.endInclusive }.randomOrNull(random) ?: return@repeat
            val (meal, left) = random.changed(line)
            val changed = entries.with(line, left)
            // A question starts from the suggestion, so that is what saving it without a change gives.
            val same = if (line.hasNumber) entries else entries.copy(months = listOf(MonthAnswer(december, line.start!!.start.suggested)))
            changes++

            fun check(card: Scans, dayMeals: List<DayMeal>) {
                val before = card.totalOf(same.copy(dayMeals = dayMeals))
                val after = card.totalOf(changed.copy(dayMeals = dayMeals))
                for (other in Meal.entries - meal) {
                    assertEquals(before[other], after[other], "$other after $line got $left\n$entries $dayMeals\n${card.scans}")
                }
            }

            val later = random.scannedAgain(card)
            for (dayMeals in listOf(entries.dayMeals, entries.dayMeals.drop(1), random.entries().dayMeals)) {
                check(card, dayMeals)
                check(later, dayMeals)
            }
        }
        assertTrue(changes > 3000, "$changes")
    }

    @Test
    fun `no scan changes what the student left on a line and no tap changes the total by more than its meal`() {
        val random = Random(1)
        var letGo = 0
        repeat(12000) {
            var card = random.card()
            var entries = Entries(emptyList(), months = random.entries().months)
            repeat(8) {
                val diary = card.diary(entries)
                when (random.nextInt(4)) {
                    0 -> diary.lines.randomOrNull(random)?.let { entries = entries.with(it, random.changed(it).second) }

                    1 -> {
                        val later = random.scannedAgain(card)
                        for (line in diary.lines.filter { it.isAnswered && it.days.start < it.days.endInclusive }) {
                            val after = later.diary(entries).lines.single { it.days == line.days }
                            for (meal in Meal.entries.filter { line.number[it] != line.app[it] }) {
                                assertEquals(line.left[meal], after.left[meal], "$meal of $line\n$entries\n${later.scans}")
                                if (after.onLastDay[meal] < line.onLastDay[meal]) letGo++
                            }
                        }
                        card = later
                    }

                    else -> {
                        // Half of them on the last day of a line, where a later scan can show the meal.
                        val date = diary.lines.randomOrNull(random)?.until?.takeIf { random.nextBoolean() }
                            ?: december(1 + random.nextInt(card.scans.last().numbers.lastTransactionDate!!.day))
                        // With one day to be from, its line goes away with the first number of that day.
                        if (diary.lines.any { it.days.start == it.days.endInclusive && date in it }) return@repeat
                        val meal = Meal.entries.random(random)
                        val day = diary.days[date] ?: DayMeals()
                        val isMore = random.nextBoolean()
                        val count = day.total[meal] + if (isMore) 1 else -1
                        if (count < day.scanned[meal]) return@repeat
                        val before = card.totalOf(entries)
                        val changed = entries.set(card, date, meal, count.takeIf { it != day.counted[meal] })
                        val more = card.totalOf(changed) - before
                        assertEquals(mealBalance { if (it == meal) more[it] else 0 }, more)
                        assertTrue(more[meal] in if (isMore) 0..1 else -1..0, "$more for $meal on $date\n$entries\n${card.scans}")
                        entries = changed
                    }
                }
            }
        }
        assertTrue(letGo > 100, "$letGo")
    }

    private val december = YearMonth(2026, 12)

    private val UndatedLine.hasNumber get() = start == null || start.total != null

    /** What the student entered, kept as the app does. */
    private data class Entries(
        val dayMeals: List<DayMeal>,
        val undated: List<UndatedAnswer> = emptyList(),
        val months: List<MonthAnswer> = emptyList(),
    ) {
        fun with(line: UndatedLine, left: MealBalance): Entries {
            val number = line.numberToKeep(left)
            if (line.start != null) return copy(months = listOf(MonthAnswer(line.start.start.month, number, line.onLastDay)))
            return copy(undated = undated.filter { it.days != line.days } + listOfNotNull(number?.let { UndatedAnswer(line.days, it, line.onLastDay) }))
        }

        fun set(card: Scans, date: LocalDate, meal: Meal, count: Int?): Entries =
            SavedHistory(card.scans, months, dayMeals, undated)
                .withDayMeal(date, meal, count) { card.diary(Entries(it.dayMeals, it.undatedAnswers, it.answers)) }
                .let { Entries(it.dayMeals, it.undatedAnswers, it.answers) }
    }

    private data class Scans(val scans: List<SavedScan>, val carriesOver: Boolean = true) {
        fun diary(entries: Entries): MealDiary =
            assertNotNull(mealHistory(scans, carriesOver, hasTenDayPeriods = !carriesOver, answers = entries.months))
                .withEntries(entries.dayMeals, entries.undated)

        fun totalOf(entries: Entries): MealBalance = diary(entries).summaryOf(YearMonth(2026, 12)).total
    }

    /** The left of [line] with one meal changed, and which one. */
    private fun Random.changed(line: UndatedLine): Pair<Meal, MealBalance> {
        val meal = Meal.entries.random(this)
        val left = if (line.hasNumber) line.left else line.suggested
        return meal to mealBalance { if (it == meal) nextInt(line.most[it] + 1) else left[it] }
    }

    private fun Random.entries() = Entries(
        dayMeals = List(nextInt(6)) { DayMeal(december(1 + nextInt(10)), Meal.entries.random(this), nextInt(3)) }
            .distinctBy { it.date to it.meal },
        months = if (nextBoolean()) listOf(MonthAnswer(december, eaten = null)) else emptyList(),
    )

    /** One to four scans in the first ten days of December. */
    private fun Random.card(): Scans {
        val start = numbers(1, MealBalance.NONE, balance = m(9, 9, 9), left = m(22, 22, 22))
        val days = List(1 + nextInt(4)) { 1 + nextInt(8) }.distinct().sorted()
        val scans = days.runningFold(scanOn(december(1), start)) { before, day -> scanAfter(before, day) }
        return Scans(scans.drop(1), carriesOver = nextBoolean())
    }

    private fun Random.scannedAgain(card: Scans): Scans {
        val last = card.scans.last()
        val day = last.numbers.lastTransactionDate!!.day
        return card.copy(scans = card.scans + scanAfter(last, maxOf(day, 8) + nextInt(3)))
    }

    /** A scan on [day], after what was eaten and bought since [before]. */
    private fun Random.scanAfter(before: SavedScan, day: Int): SavedScan {
        var numbers = before.numbers
        for (today in numbers.lastTransactionDate!!.day..day) {
            for (meal in Meal.entries) {
                fun one(count: Int) = mealBalance { if (it == meal) count else 0 }
                if (nextInt(8) == 0) {
                    numbers = numbers.copy(
                        balance = numbers.balance + one(2),
                        leftToBuy = numbers.leftToBuy!! - one(2),
                        counter = numbers.counter + 2,
                        lastTransactionDate = december(today),
                        lastTransactionMeals = MealBalance.NONE,
                    )
                }
                if (nextInt(4) == 0 && numbers.balance[meal] > 0) {
                    val eatenToday = numbers.lastTransactionMeals!!.takeIf { numbers.lastTransactionDate == december(today) }
                    numbers = numbers.copy(
                        balance = numbers.balance - one(1),
                        counter = numbers.counter + 3,
                        lastTransactionDate = december(today),
                        lastTransactionMeals = (eatenToday ?: MealBalance.NONE) + one(1),
                    )
                }
            }
        }
        return scanOn(december(day), numbers)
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
