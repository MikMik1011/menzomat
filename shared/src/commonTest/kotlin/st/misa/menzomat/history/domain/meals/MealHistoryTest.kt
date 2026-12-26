package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.yearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.ScanNumbers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class MealHistoryTest {
    private val full = m(10, 20, 15)

    private fun m(breakfast: Int, lunch: Int, dinner: Int) = MealBalance(breakfast, lunch, dinner)

    private fun december(day: Int) = LocalDate(2026, 12, day)

    private fun noon(date: LocalDate): Instant = date.atTime(12, 0).toInstant(CARD_TIME_ZONE)

    /** A scan on [seen] of a card whose last transaction was on [date]. */
    private fun scan(
        date: LocalDate?,
        last: MealBalance,
        counter: Int = 100,
        balance: MealBalance = full,
        left: MealBalance = m(5, 5, 5),
        seen: LocalDate = checkNotNull(date),
        lastSeen: LocalDate = seen,
        uid: String = "A",
        month: YearMonth = seen.yearMonth,
        startsEmpty: Boolean = false,
    ) = SavedScan(
        id = 0,
        firstSeen = noon(seen),
        lastSeen = noon(lastSeen),
        numbers = ScanNumbers(
            cardUid = uid,
            balanceMonth = month,
            balance = balance,
            leftToBuy = left,
            nextMonth = null,
            counter = counter,
            lastTransactionDate = date,
            lastTransactionMeals = last,
            cashRsd = null,
        ),
        startsEmpty = startsEmpty,
    )

    private fun historyOf(vararg scans: SavedScan, carriesOver: Boolean = true, hasTenDayPeriods: Boolean = false) =
        assertNotNull(mealHistory(scans.toList(), carriesOver, hasTenDayPeriods))

    private fun on(date: LocalDate, meals: MealBalance, source: MealSource = MealSource.LastTransaction) =
        MealRecord(date..date, meals, source)

    private fun MealHistory.possibleOn(date: LocalDate): Set<Meal> =
        possible.filter { date in it.days }.map { it.meal }.toSet()

    private val everyMeal = Meal.entries.toSet()

    @Test
    fun `there is no history without scans`() {
        assertNull(mealHistory(emptyList(), carriesOver = true, hasTenDayPeriods = false))
    }

    @Test
    fun `one scan has the meals it shows`() {
        val history = historyOf(scan(december(21), m(0, 2, 1), seen = december(22)))

        assertEquals(listOf(on(december(21), m(0, 2, 1))), history.records)
        assertEquals(december(21), history.firstDay)
        assertEquals(december(22), history.lastDay)
        assertEquals(Meal.entries.map { PossibleMeal(it, december(22)..december(22)) }, history.possible)
    }

    @Test
    fun `one scan after a purchase has no meals`() {
        val history = historyOf(scan(december(21), MealBalance.NONE))

        assertEquals(emptyList(), history.records)
        assertEquals(december(21), history.firstDay)
        assertEquals(december(21), history.lastDay)
    }

    @Test
    fun `days are those where the card is used`() {
        val lateEvening = Instant.parse("2026-12-21T23:30:00Z") // half past midnight in Belgrade
        val scan = scan(december(22), MealBalance.NONE).copy(firstSeen = lateEvening, lastSeen = lateEvening)

        assertEquals(december(22), historyOf(scan).firstDay)
    }

    @Test
    fun `later scans add to the first one and count nothing twice`() {
        val history = historyOf(
            scan(december(21), m(0, 2, 1), seen = december(22)),
            scan(december(22), m(0, 1, 0), counter = 103, balance = m(10, 19, 15)),
        )

        assertEquals(listOf(on(december(21), m(0, 2, 1)), on(december(22), m(0, 1, 0))), history.records)
        assertEquals(4, history.records.sumOf { it.meals.total })
    }

    @Test
    fun `a meal only the balance shows is calculated`() {
        val history = historyOf(
            scan(december(21), m(0, 1, 0)),
            scan(december(22), m(0, 1, 0), counter = 106, balance = m(10, 19, 14)),
        )

        assertEquals(
            listOf(
                on(december(21), m(0, 1, 0)),
                on(december(21), m(0, 0, 1), MealSource.Calculated),
                on(december(22), m(0, 1, 0)),
            ),
            history.records,
        )
    }

    @Test
    fun `a lunch hidden by a top up the same day is calculated`() {
        val history = historyOf(
            scan(december(21), m(0, 1, 0), lastSeen = december(22)),
            scan(december(22), m(0, 0, 0), counter = 105, balance = m(10, 23, 15), left = m(5, 1, 5)),
        )

        assertEquals(
            listOf(on(december(21), m(0, 1, 0)), on(december(22), m(0, 1, 0), MealSource.Calculated)),
            history.records,
        )
    }

    @Test
    fun `undated meals are not possible besides`() {
        val history = historyOf(
            scan(december(14), m(0, 1, 0)),
            scan(december(18), m(0, 1, 0), counter = 106, balance = m(10, 18, 15)),
        )

        assertEquals(emptySet(), history.possibleOn(december(15)))
        assertEquals(
            listOf(MealRecord(december(14)..december(17), m(0, 1, 0))),
            history.records.filterNot { it.isDated },
        )
    }

    @Test
    fun `an unreadable scan is left out`() {
        val history = historyOf(
            scan(december(14), m(0, 1, 0)),
            scan(null, m(0, 1, 0), counter = 103, balance = m(10, 19, 15), seen = december(15)),
            scan(december(15), m(0, 1, 1), counter = 106, balance = m(10, 19, 14)),
        )

        assertEquals(listOf(on(december(14), m(0, 1, 0)), on(december(15), m(0, 1, 1))), history.records)
    }

    @Test
    fun `any meal is possible after the last scan that could be read`() {
        val history = historyOf(
            scan(december(14), m(0, 1, 0)),
            scan(null, m(0, 1, 0), counter = 103, balance = m(10, 19, 15), seen = december(16)),
        )

        assertEquals(december(16), history.lastDay)
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(14)))
        assertEquals(everyMeal, history.possibleOn(december(15)))
        assertEquals(everyMeal, history.possibleOn(december(16)))
    }

    @Test
    fun `a history with only unreadable scans has its days and no meals`() {
        val history = historyOf(scan(null, m(0, 1, 0), seen = december(14), lastSeen = december(16)))

        assertEquals(MealHistory(emptyList(), emptyList(), december(14), december(16)), history)
    }

    @Test
    fun `meals on the same day are added up`() {
        val history = historyOf(
            scan(december(14), MealBalance.NONE),
            scan(december(15), m(0, 1, 0), counter = 103, balance = m(10, 19, 15)),
            scan(december(15), m(0, 1, 1), counter = 106, balance = m(10, 19, 14)),
        )

        assertEquals(listOf(on(december(15), m(0, 1, 1))), history.records)
    }

    @Test
    fun `a replacement card starts from its own first scan`() {
        val history = historyOf(
            scan(december(18), m(0, 1, 0)),
            scan(december(21), MealBalance.NONE, counter = 400, balance = m(3, 4, 5), uid = "B"),
        )

        assertEquals(listOf(on(december(18), m(0, 1, 0))), history.records)
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(18)))
        for (day in 19..21) assertEquals(everyMeal, history.possibleOn(december(day)), "$day December")
    }

    @Test
    fun `a meal only the replacement card shows is not called skipped`() {
        val history = historyOf(
            scan(december(18), m(0, 1, 0)),
            scan(december(18), m(1, 0, 0), counter = 400, uid = "B"),
        )

        assertEquals(listOf(on(december(18), m(0, 1, 0))), history.records)
        assertEquals(everyMeal, history.possibleOn(december(18)))
    }

    @Test
    fun `a clock that went back does not move the first day`() {
        val history = historyOf(
            scan(december(14), m(0, 1, 0)),
            scan(
                december(15), m(0, 1, 0), counter = 103, balance = m(10, 19, 15),
                seen = LocalDate(2020, 1, 1), month = YearMonth(2026, 12),
            ),
            scan(december(16), m(0, 1, 0), counter = 106, balance = m(10, 18, 15)),
        )

        assertEquals((14..16).map { on(december(it), m(0, 1, 0)) }, history.records)
        assertEquals(december(14), history.firstDay)
        assertEquals(december(16), history.lastDay)
    }

    @Test
    fun `a first scan with the clock behind is on the day of its last transaction`() {
        val history = historyOf(scan(december(14), m(0, 1, 0), seen = LocalDate(2020, 1, 1)))

        assertEquals(december(14), history.firstDay)
        assertEquals(december(14), history.lastDay)
    }

    @Test
    fun `a clock that was ahead changes no meals and leaves the latest day open`() {
        val history = historyOf(
            scan(december(14), MealBalance.NONE),
            scan(december(15), m(0, 1, 0), counter = 103, balance = m(10, 19, 15), seen = december(25)),
            scan(december(16), m(0, 1, 0), counter = 106, balance = m(10, 18, 15)),
        )

        assertEquals(listOf(on(december(15), m(0, 1, 0)), on(december(16), m(0, 1, 0))), history.records)
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(16)))
    }

    @Test
    fun `meals forgotten after a scan with the clock ahead are not put on the day of the next one`() {
        // Monday's lunch, scanned with the clock a week ahead, and then a lunch a day, scanned on Friday.
        val history = historyOf(
            scan(december(14), m(0, 1, 0), seen = december(21)),
            scan(december(18), m(0, 1, 0), counter = 112, balance = m(10, 16, 15)),
        )

        assertEquals(
            listOf(
                on(december(14), m(0, 1, 0)),
                MealRecord(december(14)..december(17), m(0, 3, 0)),
                on(december(18), m(0, 1, 0)),
            ),
            history.records,
        )
        assertEquals(emptySet(), history.possibleOn(december(14)))
    }

    @Test
    fun `any meal is possible where some could not be told after a scan with the clock ahead`() {
        val history = historyOf(
            scan(december(14), m(0, 1, 0), seen = december(21)),
            scan(december(18), m(0, 1, 0), counter = 111, left = m(6, 6, 6)),
        )

        assertEquals(listOf(on(december(14), m(0, 1, 0)), on(december(18), m(0, 1, 0))), history.records)
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(14)))
        for (day in 15..17) assertEquals(everyMeal, history.possibleOn(december(day)), "$day December")
    }

    @Test
    fun `any meal is possible where some could not be told`() {
        val history = historyOf(
            scan(december(20), m(0, 1, 0)),
            scan(december(22), m(0, 0, 1), counter = 111, left = m(6, 6, 6)),
        )

        assertEquals(listOf(on(december(20), m(0, 1, 0)), on(december(22), m(0, 0, 1))), history.records)
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(20)))
        assertEquals(everyMeal, history.possibleOn(december(21)))
        assertEquals(everyMeal, history.possibleOn(december(22)))
    }

    @Test
    fun `a replacement card adds the later meals its first scan shows`() {
        val history = historyOf(
            scan(december(18), m(0, 1, 0)),
            scan(december(21), m(0, 1, 1), counter = 400, uid = "B"),
        )

        assertEquals(listOf(on(december(18), m(0, 1, 0)), on(december(21), m(0, 1, 1))), history.records)
    }

    @Test
    fun `a replacement card adds its meals after a scan of the old one with the clock ahead`() {
        val history = historyOf(
            scan(december(18), m(0, 1, 0), seen = december(28)),
            scan(december(21), m(0, 1, 1), counter = 400, uid = "B"),
        )

        assertEquals(listOf(on(december(18), m(0, 1, 0)), on(december(21), m(0, 1, 1))), history.records)
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(18)))
        for (day in 19..21) assertEquals(everyMeal, history.possibleOn(december(day)), "$day December")
    }

    @Test
    fun `a replacement card repeats no meals after a scan of the old one with the clock ahead`() {
        val history = historyOf(
            scan(december(18), m(0, 1, 0), seen = december(28)),
            scan(december(18), m(0, 1, 0), counter = 400, seen = december(21), uid = "B"),
        )

        assertEquals(listOf(on(december(18), m(0, 1, 0))), history.records)
    }

    @Test
    fun `an old card tapped again takes no meals from its replacement`() {
        val history = historyOf(
            scan(december(14), m(0, 1, 0), lastSeen = december(20)),
            scan(december(15), m(0, 1, 0), counter = 400, uid = "B"),
        )

        assertEquals(listOf(on(december(14), m(0, 1, 0)), on(december(15), m(0, 1, 0))), history.records)
        assertEquals(everyMeal, history.possibleOn(december(15)))
    }

    @Test
    fun `an old card tapped again does not make its meals count twice`() {
        val history = historyOf(
            scan(december(14), m(0, 1, 0), lastSeen = december(20)),
            scan(december(14), m(0, 1, 0), counter = 400, seen = december(15), uid = "B"),
        )

        assertEquals(listOf(on(december(14), m(0, 1, 0))), history.records)
    }

    @Test
    fun `two cards scanned in turn are each compared with themselves`() {
        val history = historyOf(
            scan(december(14), MealBalance.NONE),
            scan(december(15), MealBalance.NONE, counter = 400, balance = m(3, 4, 5), uid = "B"),
            scan(december(16), m(0, 1, 0), counter = 103, balance = m(10, 19, 15)),
        )

        assertEquals(listOf(on(december(16), m(0, 1, 0))), history.records)
    }

    @Test
    fun `a meal forgotten before a new month counts only where meals carry over`() {
        val scans = arrayOf(
            scan(december(30), m(0, 1, 0)),
            scan(LocalDate(2027, 1, 2), m(0, 1, 0), counter = 106, balance = m(10, 19, 14), left = m(31, 31, 31)),
        )
        val before = on(december(30), m(0, 1, 0))
        val after = on(LocalDate(2027, 1, 2), m(0, 1, 0))
        val forgotten = MealRecord(december(30)..LocalDate(2027, 1, 1), m(0, 0, 1))

        assertEquals(listOf(before, forgotten, after), historyOf(*scans, carriesOver = true).records)
        assertEquals(listOf(before, after), historyOf(*scans, carriesOver = false).records)
    }

    /** Someone in Belgrade who buys ten lunches in each ten-day period, eats one a day and scans every one. */
    @Test
    fun `a month of lunches in ten-day periods has only lunches`() {
        val scans = (1..31).map { day ->
            val period = minOf((day - 1) / 10, 2)
            val start = 31 - 10 * period
            scan(
                december(day),
                m(0, 1, 0),
                counter = 100 + 2 * day + 3 * period,
                balance = m(0, 10 * (period + 1) + (if (day == 31) 1 else 0) - day, 0),
                left = m(start, start - 10 - (if (day == 31) 1 else 0), start),
            )
        }
        val history = historyOf(*scans.toTypedArray(), carriesOver = false, hasTenDayPeriods = true)

        assertEquals((1..31).map { on(december(it), m(0, 1, 0)) }, history.records)
    }

    @Test
    fun `meals of earlier scans tell which day a hidden one is from`() {
        val history = historyOf(
            scan(december(21), m(0, 0, 1)),
            scan(december(21), MealBalance.NONE, counter = 102, balance = m(10, 21, 15), left = m(5, 4, 5)),
            scan(december(22), MealBalance.NONE, counter = 107, balance = m(10, 21, 15), left = m(5, 3, 5)),
        )

        assertEquals(
            listOf(on(december(21), m(0, 0, 1)), on(december(22), m(0, 1, 0), MealSource.Calculated)),
            history.records,
        )
    }

    @Test
    fun `a meal shown but not counted tells which day a hidden one is from too`() {
        // After the dinner a lunch and a top-up, and a breakfast: the lunch is a late one of the 21st or an early one of the 22nd.
        val history = historyOf(
            scan(december(21), m(0, 0, 1), startsEmpty = true),
            scan(december(22), m(1, 0, 0), counter = 108, balance = m(9, 20, 15), left = m(5, 4, 5)),
        )

        assertEquals(
            listOf(on(december(22), m(1, 0, 0)), MealRecord(december(21)..december(22), m(0, 1, 0))),
            history.records,
        )
    }

    @Test
    fun `the day of the latest scan goes on after its last meal`() {
        val history = historyOf(
            scan(december(14), MealBalance.NONE),
            scan(december(15), m(0, 1, 0), counter = 103, balance = m(10, 19, 15)),
            scan(december(17), m(0, 1, 0), counter = 106, balance = m(10, 18, 15)),
        )

        val latest = december(17)..december(17)
        assertEquals(listOf(PossibleMeal(Meal.Lunch, latest), PossibleMeal(Meal.Dinner, latest)), history.possible)
    }

    @Test
    fun `a deleted history does not call its meals skipped`() {
        val history = historyOf(
            scan(december(22), m(0, 1, 0), startsEmpty = true),
            scan(december(22), m(0, 1, 1), counter = 103, balance = m(10, 20, 14)),
        )

        assertEquals(listOf(on(december(22), m(0, 0, 1))), history.records)
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(22)))
    }

    @Test
    fun `a replacement card can have been used since the last meal with the old one`() {
        val history = historyOf(
            scan(december(10), m(0, 1, 0)),
            scan(december(11), m(0, 1, 0), counter = 103, balance = m(10, 19, 15), seen = december(12)),
            scan(december(13), m(1, 0, 0), counter = 400, uid = "B"),
        )

        assertEquals(
            listOf(on(december(10), m(0, 1, 0)), on(december(11), m(0, 1, 0)), on(december(13), m(1, 0, 0))),
            history.records,
        )
        assertEquals(emptySet(), history.possibleOn(december(10)))
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(11)))
        for (day in 12..13) assertEquals(everyMeal, history.possibleOn(december(day)), "$day December")
    }

    /** Whether the replacement was in use on that day already, no scan says. */
    @Test
    fun `the last day of an old card that was seen again later stays open`() {
        val history = historyOf(
            scan(december(10), m(0, 1, 0), lastSeen = december(12)),
            scan(december(15), m(0, 1, 0), counter = 400, uid = "B"),
        )

        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(10)))
    }

    @Test
    fun `an old card scanned last leaves the day of its replacement open`() {
        val history = historyOf(
            scan(december(10), m(0, 1, 0)),
            scan(december(13), m(0, 1, 0), counter = 400, uid = "B"),
            scan(december(15), m(0, 1, 0), counter = 403, balance = m(10, 19, 15), uid = "B"),
            scan(december(12), m(0, 1, 0), counter = 103, balance = m(10, 19, 15), seen = december(16)),
        )

        assertEquals(listOf(10, 12, 13, 15).map { on(december(it), m(0, 1, 0)) }, history.records)
        assertEquals(emptySet(), history.possibleOn(december(14)))
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(15)))
        assertEquals(everyMeal, history.possibleOn(december(16)))
    }

    @Test
    fun `an old card first scanned after its replacement leaves no later days open`() {
        val history = historyOf(
            scan(december(15), m(0, 1, 0), counter = 400, uid = "B"),
            scan(december(5), m(0, 1, 0), seen = december(16)),
            scan(december(17), m(0, 1, 0), counter = 403, balance = m(10, 19, 15), uid = "B"),
            scan(december(18), m(0, 1, 0), counter = 406, balance = m(10, 18, 15), uid = "B"),
        )

        assertEquals(listOf(15, 17, 18).map { on(december(it), m(0, 1, 0)) }, history.records)
        assertEquals(emptySet(), history.possibleOn(december(17)))
        assertEquals(setOf(Meal.Lunch, Meal.Dinner), history.possibleOn(december(18)))
    }

    /** Three scans in Novi Sad whose dated meals are two dinners, one more and a lunch. */
    private val decemberScans = listOf(
        scan(december(22), m(0, 0, 1), balance = m(0, 0, 1), left = m(31, 27, 17)),
        scan(december(23), m(0, 0, 2), counter = 103, balance = m(0, 0, 1), left = m(31, 27, 15)),
        scan(december(24), m(0, 1, 0), counter = 106, balance = m(0, 0, 1), left = m(31, 26, 15)),
    )

    private val decemberMonth = YearMonth(2026, 12)

    private val novemberMonth = YearMonth(2026, 11)

    private fun answered(eaten: MealBalance?) = listOf(MonthAnswer(decemberMonth, eaten))

    private fun noviSad(scans: List<SavedScan>, answers: List<MonthAnswer> = emptyList()) =
        assertNotNull(mealHistory(scans, carriesOver = true, hasTenDayPeriods = false, answers = answers))

    private fun belgrade(vararg scans: SavedScan, answers: List<MonthAnswer> = emptyList()) =
        assertNotNull(mealHistory(scans.toList(), carriesOver = false, hasTenDayPeriods = true, answers = answers))

    private fun MealHistory.mealCount(): Int = records.sumOf { it.meals.total }

    private fun MealHistory.startMonths(): List<YearMonth> = starts.map { it.start.month }

    private fun november(day: Int) = LocalDate(2026, 11, day)

    @Test
    fun `a first scan asks about its month`() {
        val history = noviSad(decemberScans)

        val start = history.starts.single()
        assertNull(start.total)
        assertFalse(start.isAnswered)
        assertEquals(m(0, 4, 13), start.start.suggested)
        assertEquals(4, history.mealCount())
        assertEquals((22..24).map { december(it)..december(it) }, history.records.map { it.days })
    }

    @Test
    fun `a first month that leaves no choice asks nothing`() {
        val history = belgrade(scan(december(5), m(0, 1, 0), balance = m(0, 9, 0), left = m(31, 21, 31)))

        assertEquals(m(0, 1, 0), history.starts.single().total)
        assertEquals(1, history.mealCount())
    }

    @Test
    fun `an answer adds the rest without a day`() {
        val history = noviSad(decemberScans, answered(m(0, 4, 13)))

        assertEquals(m(0, 4, 13), history.starts.single().total)
        assertEquals(
            listOf(MealRecord(december(1)..december(21), m(0, 4, 12))),
            history.records.filterNot { it.isDated },
        )
        assertEquals(m(0, 5, 15), history.withEntries().summaryOf(decemberMonth).total)
        assertEquals(emptySet(), history.possibleOn(december(1)))
    }

    @Test
    fun `a closed question adds nothing and can still be answered`() {
        val asked = noviSad(decemberScans).starts.single()
        val history = noviSad(decemberScans, answered(null))

        val closed = history.starts.single()
        assertTrue(asked.isOpen)
        assertFalse(closed.isOpen)
        assertEquals(asked.start, closed.start)
        assertNull(closed.total)
        assertEquals(4, history.mealCount())
    }

    @Test
    fun `an answer below the meals shown adds nothing`() {
        val history = noviSad(decemberScans, answered(MealBalance.NONE))

        assertEquals(4, history.mealCount())
    }

    @Test
    fun `a new month in Belgrade is counted without a question until the tenth`() {
        val history = belgrade(
            scan(november(28), m(0, 1, 0)),
            scan(december(5), m(0, 1, 0), counter = 103, balance = m(0, 6, 0), left = m(31, 21, 31)),
        )

        assertEquals(m(0, 4, 0), history.starts.last().total)
        assertEquals(
            listOf(MealRecord(december(1)..december(4), m(0, 3, 0))),
            history.records.filterNot { it.isDated },
        )
        assertEquals(m(0, 4, 0), history.withEntries().summaryOf(decemberMonth).total)
    }

    @Test
    fun `an answer also wins where no question is needed`() {
        val scans = arrayOf(
            scan(november(28), m(0, 1, 0)),
            scan(december(5), m(0, 1, 0), counter = 103, balance = m(0, 6, 0), left = m(31, 21, 31)),
        )

        val answered = belgrade(*scans, answers = answered(m(0, 2, 0)))
        val closed = belgrade(*scans, answers = answered(null))

        assertEquals(m(0, 2, 0), answered.withEntries().summaryOf(decemberMonth).total)
        assertFalse(closed.starts.last().isOpen)
        assertEquals(m(0, 1, 0), closed.withEntries().summaryOf(decemberMonth).total)
    }

    @Test
    fun `a new month in Belgrade asks after the tenth`() {
        val history = belgrade(
            scan(november(28), m(0, 1, 0)),
            scan(december(16), m(0, 1, 0), counter = 103, balance = m(0, 5, 0), left = m(21, 11, 21)),
        )

        assertEquals(listOf(novemberMonth, decemberMonth), history.startMonths())
        assertNull(history.starts.last().total)
        assertEquals(m(0, 1, 0), history.withEntries().summaryOf(decemberMonth).total)
    }

    @Test
    fun `a month after one that was scanned asks nothing where meals carry over`() {
        val history = noviSad(listOf(scan(november(28), m(0, 1, 0)), scan(december(3), m(0, 1, 0), counter = 103)))

        assertEquals(listOf(novemberMonth), history.startMonths())
    }

    @Test
    fun `a month after a gap asks where meals carry over`() {
        val october = LocalDate(2026, 10, 28)

        val history = noviSad(listOf(scan(october, m(0, 1, 0)), scan(december(3), m(0, 1, 0), counter = 103)))

        assertEquals(listOf(YearMonth(2026, 10), decemberMonth), history.startMonths())
        assertNull(history.starts.last().total)
    }

    @Test
    fun `a replacement card and a history started anew ask nothing`() {
        val history = noviSad(
            listOf(
                scan(november(28), m(0, 1, 0), startsEmpty = true),
                scan(december(3), m(0, 1, 0), counter = 400, uid = "B"),
            ),
        )

        assertEquals(emptyList(), history.starts)
    }

    @Test
    fun `an old card scanned after its replacement counts nothing twice`() {
        val history = belgrade(
            scan(november(28), m(0, 1, 0)),
            scan(december(5), m(0, 1, 0), counter = 400, balance = m(0, 6, 0), left = m(31, 21, 31), uid = "B"),
            scan(december(7), m(0, 1, 0), counter = 103, balance = m(0, 6, 0), left = m(31, 21, 31)),
        )

        assertEquals(listOf(novemberMonth), history.startMonths())
        assertEquals(m(0, 2, 0), history.withEntries().summaryOf(decemberMonth).total)
    }

    @Test
    fun `meals before a first scan on the first are from that day`() {
        val history = belgrade(
            scan(december(1), m(0, 1, 0), balance = m(0, 8, 0), left = m(31, 21, 31)),
            answers = answered(m(0, 2, 0)),
        )

        assertEquals(
            listOf(on(december(1), m(0, 1, 0)), on(december(1), m(0, 1, 0), MealSource.Entered)),
            history.records,
        )
        assertTrue(history.starts.single().isAnswered)
    }

    @Test
    fun `meals counted without an answer are calculated also on the first`() {
        val history = belgrade(
            scan(november(28), m(0, 1, 0)),
            scan(december(1), m(0, 1, 0), counter = 103, balance = m(0, 8, 0), left = m(31, 21, 31)),
        )

        assertEquals(
            listOf(on(december(1), m(0, 1, 0)), on(december(1), m(0, 1, 0), MealSource.Calculated)),
            history.records.filter { it.days.start >= december(1) },
        )
        assertFalse(history.starts.last().isAnswered)
    }

    /** On the 2nd too they can be hidden by a top-up, so they must not get the 1st as their day. */
    @Test
    fun `meals before a first scan on the second have no day`() {
        val history = noviSad(listOf(scan(december(2), m(0, 0, 1), balance = m(0, 0, 8), left = m(31, 31, 20))), answered(m(0, 0, 3)))

        assertEquals(listOf(MealRecord(december(1)..december(2), m(0, 0, 2))), history.records.filterNot { it.isDated })
    }

    @Test
    fun `meals before a first scan after a purchase can be from its day too`() {
        val history = noviSad(listOf(scan(december(22), m(0, 0, 0), balance = m(0, 0, 9), left = m(31, 27, 9))), answered(m(0, 4, 13)))

        assertEquals(listOf(MealRecord(december(1)..december(22), m(0, 4, 13))), history.records)
        assertTrue(Meal.Lunch in history.possibleOn(december(22)))
    }

    @Test
    fun `an answer leaves the first logged day as it was`() {
        val asked = noviSad(decemberScans)
        val history = noviSad(decemberScans, answered(m(0, 4, 13)))

        assertFalse(Meal.Lunch in history.possibleOn(december(21)))
        assertFalse(Meal.Lunch in history.possibleOn(december(22)))
        assertEquals(asked.possibleOn(december(22)), history.possibleOn(december(22)))
    }

    /** Ten lunches carried into December and one of them eaten. */
    private val carriedOverScan = scan(december(3), m(0, 1, 0), balance = m(0, 9, 0), left = m(31, 31, 31))

    /** Ten lunches still on the card at the end of November. */
    private val lateNovemberScan = scan(november(28), m(0, 1, 0), balance = m(0, 10, 0), left = m(30, 20, 30))

    @Test
    fun `a first scan with meals carried over asks and adds nothing`() {
        val asked = noviSad(listOf(carriedOverScan))
        val answered = noviSad(listOf(carriedOverScan), answered(m(0, 3, 0)))

        assertNull(asked.starts.single().total)
        assertEquals(1, asked.mealCount())
        assertEquals(
            listOf(MealRecord(december(1)..december(2), m(0, 2, 0))),
            answered.records.filterNot { it.isDated },
        )
    }

    @Test
    fun `meals carried over from a scanned month are counted when eaten`() {
        val history = noviSad(
            listOf(
                lateNovemberScan,
                scan(december(3), m(0, 1, 0), counter = 103, balance = m(0, 9, 0), left = m(31, 31, 31)),
            ),
        )

        assertEquals(listOf(novemberMonth), history.startMonths())
        assertEquals(m(0, 1, 0), history.withEntries().summaryOf(decemberMonth).total)
    }

    @Test
    fun `meals carried over and bought are both counted when eaten`() {
        val history = noviSad(
            listOf(
                lateNovemberScan,
                scan(december(10), m(0, 1, 0), counter = 130, balance = m(0, 5, 0), left = m(31, 21, 31)),
            ),
        )

        val since = history.records.filter { it.days.endInclusive > november(28) }
        assertEquals(m(0, 15, 0), since.fold(MealBalance.NONE) { sum, record -> sum + record.meals })
        assertEquals(listOf(on(december(10), m(0, 1, 0))), since.filter { it.days == december(10)..december(10) })
    }
}
