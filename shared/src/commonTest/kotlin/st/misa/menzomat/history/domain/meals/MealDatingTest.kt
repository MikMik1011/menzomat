package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.toLocalDateTime
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.history.domain.model.ScanNumbers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Instant

class MealDatingTest {
    private fun date(
        seen: LocalDate,
        before: ScanNumbers,
        after: ScanNumbers,
        meals: NewMeals,
        counted: Map<LocalDate, MealBalance> = emptyMap(),
    ) = dateMeals(meals, scanOn(seen, before), scanOn(after.lastTransactionDate!!, after)) { counted[it] ?: MealBalance.NONE }

    private fun meals(
        shown: MealBalance = MealBalance.NONE,
        hidden: MealBalance = MealBalance.NONE,
        hadTopUp: Boolean = false,
        isComplete: Boolean = true,
    ) = NewMeals(shown, hidden, hadTopUp, isComplete)

    /** The meals the later last transaction shows. */
    private fun shown(day: Int, meals: MealBalance) =
        MealRecord(december(day)..december(day), meals, MealSource.LastTransaction)

    private fun on(day: Int, meals: MealBalance) = on(day..day, meals)

    private fun on(days: IntRange, meals: MealBalance) = MealRecord(december(days.first)..december(days.last), meals)

    private fun possible(meal: Meal, days: IntRange) = PossibleMeal(meal, december(days.first)..december(days.last))

    @Test
    fun `a second scan on the same day`() {
        val meals = meals(shown = m(0, 0, 1))
        val dated = date(december(22), numbers(22, m(0, 1, 0)), numbers(22, m(0, 1, 1)), meals)
        assertEquals(listOf(shown(22, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `a forgotten scan counts for its own day`() {
        val meals = meals(shown = m(0, 1, 1))
        val dated = date(december(20), numbers(20, m(0, 1, 0)), numbers(21, m(0, 1, 1)), meals)
        assertEquals(listOf(shown(21, m(0, 1, 1))), dated.records)
    }

    @Test
    fun `a dinner forgotten yesterday`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 0, 1))
        val dated = date(december(21), numbers(21, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(21, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `a dinner forgotten yesterday and a top-up today`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 0, 1), hadTopUp = true)
        val dated = date(december(21), numbers(21, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(21, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `breakfast and lunch hidden by a top-up`() {
        val meals = meals(shown = m(0, 0, 1), hidden = m(1, 1, 0), hadTopUp = true)
        val dated = date(december(21), numbers(21, m(0, 1, 1)), numbers(22, m(0, 0, 1)), meals)
        assertEquals(listOf(shown(22, m(0, 0, 1)), on(22, m(1, 1, 0))), dated.records)
    }

    @Test
    fun `hidden by a top-up on the day of the scan before`() {
        val meals = meals(shown = m(0, 0, 1), hidden = m(0, 1, 0), hadTopUp = true)
        val dated = date(december(22), numbers(22, m(1, 0, 0)), numbers(22, m(0, 0, 1)), meals)
        assertEquals(listOf(shown(22, m(0, 0, 1)), on(22, m(0, 1, 0))), dated.records)
    }

    @Test
    fun `a top-up after the meals`() {
        val meals = meals(hidden = m(1, 1, 0), hadTopUp = true)
        val dated = date(december(21), numbers(21, m(0, 0, 1)), numbers(22, m(0, 0, 0)), meals)
        assertEquals(listOf(on(22, m(1, 1, 0))), dated.records)
    }

    @Test
    fun `a day forgotten after a scan at dinner`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 1, 1))
        val dated = date(december(20), numbers(20, m(0, 1, 1)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(21, m(0, 1, 0)), on(20..21, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `a day forgotten after a scan at lunch`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 1, 1))
        val dated = date(december(20), numbers(20, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(20..21, m(0, 1, 1))), dated.records)
    }

    @Test
    fun `as many meals as days are not one a day`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 2, 0))
        val dated = date(december(14), numbers(14, m(0, 1, 0)), numbers(17, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(17, m(0, 1, 0)), on(14..16, m(0, 2, 0))), dated.records)
    }

    @Test
    fun `the same before a day with only a top-up`() {
        val meals = meals(hidden = m(3, 3, 3), hadTopUp = true)
        val dated = date(december(22), numbers(21, m(0, 1, 1)), numbers(25, m(0, 0, 0)), meals)
        assertEquals(listOf(on(22..25, m(3, 3, 3))), dated.records)
    }

    @Test
    fun `an earlier meal than the last one counted`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(1, 0, 0))
        val dated = date(december(14), numbers(14, m(0, 1, 0)), numbers(17, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(17, m(0, 1, 0)), on(15..16, m(1, 0, 0))), dated.records)
    }

    @Test
    fun `two types share one range`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(1, 0, 1))
        val dated = date(december(14), numbers(14, m(0, 1, 0)), numbers(17, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(17, m(0, 1, 0)), on(14..16, m(1, 0, 1))), dated.records)
    }

    @Test
    fun `several days and a top-up`() {
        val meals = meals(shown = m(0, 0, 1), hidden = m(0, 2, 0), hadTopUp = true)
        val dated = date(december(14), numbers(14, m(0, 1, 1)), numbers(17, m(0, 0, 1)), meals)
        assertEquals(listOf(shown(17, m(0, 0, 1)), on(15..17, m(0, 2, 0))), dated.records)
    }

    @Test
    fun `yesterday or today with a meal after the top-up`() {
        val meals = meals(shown = m(0, 0, 1), hidden = m(0, 1, 0), hadTopUp = true)
        val dated = date(december(21), numbers(20, m(0, 1, 0)), numbers(22, m(0, 0, 1)), meals)
        assertEquals(listOf(shown(22, m(0, 0, 1)), on(21..22, m(0, 1, 0))), dated.records)
    }

    @Test
    fun `yesterday or today with only a top-up`() {
        val meals = meals(hidden = m(1, 1, 2), hadTopUp = true)
        val dated = date(december(21), numbers(20, m(0, 1, 1)), numbers(22, m(0, 0, 0)), meals)
        assertEquals(listOf(on(21..22, m(1, 1, 2))), dated.records)
    }

    @Test
    fun `that and a lunch after the top-up`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(1, 1, 2), hadTopUp = true)
        val dated = date(december(21), numbers(20, m(0, 1, 1)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(21, m(0, 0, 2)), on(21..22, m(1, 1, 0))), dated.records)
    }

    @Test
    fun `only a top-up and a breakfast that must be from that day`() {
        val meals = meals(hidden = m(1, 1, 0), hadTopUp = true)
        val dated = date(december(21), numbers(21, m(0, 1, 0)), numbers(22, m(0, 0, 0)), meals)
        assertEquals(listOf(on(22, m(1, 0, 0)), on(21..22, m(0, 1, 0))), dated.records)
    }

    @Test
    fun `a second helping after the scan`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 1, 0))
        val dated = date(december(21), numbers(21, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(21, m(0, 1, 0))), dated.records)
    }

    @Test
    fun `a second helping and a top-up`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 1, 0), hadTopUp = true)
        val dated = date(december(21), numbers(21, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(21..22, m(0, 1, 0))), dated.records)
    }

    @Test
    fun `a top-up between two dinners`() {
        val meals = meals(shown = m(0, 0, 1), hidden = m(1, 1, 1), hadTopUp = true)
        val dated = date(december(21), numbers(21, m(0, 1, 1)), numbers(22, m(0, 0, 1)), meals)
        assertEquals(listOf(shown(22, m(0, 0, 1)), on(22, m(1, 1, 0)), on(21..22, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `a lunch after the dinner`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 1, 0))
        val dated = date(december(21), numbers(21, m(0, 0, 1)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(21, m(0, 1, 0))), dated.records)
    }

    @Test
    fun `that and a top-up before a breakfast`() {
        val meals = meals(shown = m(1, 0, 0), hidden = m(0, 1, 0), hadTopUp = true)
        val dated = date(december(21), numbers(21, m(0, 0, 1)), numbers(22, m(1, 0, 0)), meals)
        assertEquals(listOf(shown(22, m(1, 0, 0)), on(21..22, m(0, 1, 0))), dated.records)
    }

    @Test
    fun `the phone clock was behind`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 0, 1))
        val dated = date(december(3), numbers(20, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(20..21, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `the phone clock is ahead`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 0, 1))
        val dated = date(december(25), numbers(21, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(21, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `the phone clock was ahead by just the days until the next scan`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 0, 1))
        val dated = date(december(22), numbers(21, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(22, m(0, 1, 0)), on(21, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `with the phone clock ahead by just that the meals counted are those of the last transaction`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 1, 0))
        fun recordsWith(day: Int) = date(
            seen = december(23),
            before = numbers(21, m(0, 0, 0)),
            after = numbers(23, m(0, 1, 0)),
            meals = meals,
            counted = mapOf(december(day) to m(0, 0, 1)),
        ).records
        assertEquals(listOf(shown(23, m(0, 1, 0)), on(22, m(0, 1, 0))), recordsWith(day = 21))
        assertEquals(listOf(shown(23, m(0, 1, 0)), on(21..22, m(0, 1, 0))), recordsWith(day = 23))
    }

    @Test
    fun `a scan on the day of the next one with a top-up in between`() {
        val meals = meals(hidden = m(0, 1, 0), hadTopUp = true)
        val dated = date(december(22), numbers(21, m(0, 1, 0)), numbers(22, m(0, 0, 0)), meals)
        assertEquals(listOf(on(22, m(0, 1, 0))), dated.records)
    }

    @Test
    fun `the phone clock was ahead and several days were forgotten`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(1, 3, 0))
        val dated = date(december(21), numbers(14, m(0, 1, 0)), numbers(18, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(18, m(0, 1, 0)), on(14..17, m(1, 3, 0))), dated.records)
        assertEquals(listOf(possible(Meal.Breakfast, 15..17), possible(Meal.Lunch, 14..17)), dated.possible)
    }

    @Test
    fun `with the phone clock ahead the meals counted are those of the last transaction`() {
        val meals = meals(hidden = m(0, 1, 0), hadTopUp = true)
        fun recordsWith(day: Int) = date(
            seen = december(25),
            before = numbers(21, m(0, 0, 0)),
            after = numbers(22, m(0, 0, 0)),
            meals = meals,
            counted = mapOf(december(day) to m(0, 0, 1)),
        ).records
        assertEquals(listOf(on(22, m(0, 1, 0))), recordsWith(day = 21))
        assertEquals(listOf(on(21..22, m(0, 1, 0))), recordsWith(day = 25))
    }

    @Test
    fun `the date on the card went back`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 0, 1))
        val dated = date(december(22), numbers(22, m(0, 1, 0)), numbers(21, m(0, 1, 0)), meals)
        assertEquals(listOf(shown(21, m(0, 1, 0)), on(21, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `nothing eaten`() {
        val meals = meals()
        val dated = date(december(17), numbers(14, m(0, 1, 0)), numbers(14, m(0, 1, 0)), meals)
        assertEquals(emptyList(), dated.records)
    }

    @Test
    fun `meals counted from earlier scans matter too`() {
        fun recordsWith(counted: MealBalance) = date(
            seen = december(21),
            before = numbers(21, m(0, 0, 0)),
            after = numbers(22, m(0, 0, 0)),
            meals = meals(hidden = m(0, 1, 0), hadTopUp = true),
            counted = mapOf(december(21) to counted),
        ).records
        assertEquals(listOf(on(21..22, m(0, 1, 0))), recordsWith(counted = m(0, 0, 0)))
        assertEquals(listOf(on(22, m(0, 1, 0))), recordsWith(counted = m(0, 0, 1)))
    }

    @Test
    fun `a range can run over the end of a month`() {
        val november = LocalDate(2026, 11, 29)
        val before = numbers(1, m(0, 1, 0), month = YearMonth(2026, 11)).copy(lastTransactionDate = november)
        val dated = date(november, before, numbers(3, m(0, 1, 0)), meals(shown = m(0, 1, 0), hidden = m(0, 1, 0)))
        assertEquals(listOf(shown(3, m(0, 1, 0)), MealRecord(november..december(2), m(0, 1, 0))), dated.records)
    }

    @Test
    fun `the day a scan was seen is the one in Belgrade`() {
        val before = scanOn(december(21), numbers(20, m(0, 1, 0))).copy(lastSeen = Instant.parse("2026-12-21T23:30:00Z"))
        val after = scanOn(december(23), numbers(23, m(0, 0, 0)))
        val dated = dateMeals(meals(hidden = m(0, 0, 1)), before, after, countedOn = { MealBalance.NONE })
        assertEquals(listOf(on(22, m(0, 0, 1))), dated.records)
    }

    @Test
    fun `a dated meal is not possible elsewhere`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 0, 1))
        val dated = date(december(21), numbers(21, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(emptyList(), dated.possible)
    }

    @Test
    fun `an undated dinner`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(0, 1, 1))
        val dated = date(december(20), numbers(20, m(0, 1, 1)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(
            listOf(
                possible(Meal.Dinner, 20..21),
            ),
            dated.possible,
        )
    }

    @Test
    fun `each undated meal has its own days`() {
        val meals = meals(shown = m(0, 1, 0), hidden = m(1, 0, 1))
        val dated = date(december(14), numbers(14, m(0, 1, 0)), numbers(17, m(0, 1, 0)), meals)
        assertEquals(
            listOf(
                possible(Meal.Breakfast, 15..16),
                possible(Meal.Dinner, 14..16),
            ),
            dated.possible,
        )
    }

    @Test
    fun `some meals could not be told`() {
        val meals = meals(shown = m(0, 0, 1), isComplete = false)
        val dated = date(december(20), numbers(20, m(0, 1, 0)), numbers(22, m(0, 0, 1)), meals)
        assertEquals(
            listOf(
                possible(Meal.Breakfast, 21..22),
                possible(Meal.Lunch, 20..22),
                possible(Meal.Dinner, 20..22),
            ),
            dated.possible,
        )
    }

    @Test
    fun `some could not be told before an earlier meal`() {
        val meals = meals(shown = m(0, 1, 0), isComplete = false)
        val dated = date(december(20), numbers(20, m(0, 0, 1)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(
            listOf(
                possible(Meal.Breakfast, 21..22),
                possible(Meal.Lunch, 21..22),
                possible(Meal.Dinner, 20..21),
            ),
            dated.possible,
        )
    }

    @Test
    fun `some could not be told on one day`() {
        val meals = meals(shown = m(0, 0, 1), isComplete = false)
        val dated = date(december(22), numbers(22, m(0, 1, 0)), numbers(22, m(0, 0, 1)), meals)
        assertEquals(
            listOf(
                possible(Meal.Lunch, 22..22),
                possible(Meal.Dinner, 22..22),
            ),
            dated.possible,
        )
    }

    @Test
    fun `some could not be told and the phone clock is ahead`() {
        val meals = meals(shown = m(0, 1, 0), isComplete = false)
        val dated = date(december(25), numbers(21, m(0, 1, 0)), numbers(22, m(0, 1, 0)), meals)
        assertEquals(
            listOf(
                possible(Meal.Breakfast, 22..22),
                possible(Meal.Lunch, 21..22),
                possible(Meal.Dinner, 21..21),
            ),
            dated.possible,
        )
    }

    @Test
    fun `every order of meals and top-ups and scans is dated right`() {
        val orders = MealOrders(december(14), lastDay = december(16), topUps = 2)
        assertEquals(400_107, orders.forEach(::assertCountedAndDated))
    }

    @Test
    fun `second helpings are dated right too`() {
        val orders = MealOrders(december(14), lastDay = december(15), topUps = 2, helpings = 2)
        assertEquals(623_381, orders.forEach(::assertCountedAndDated))
    }

    @Test
    fun `every order is dated right too when the phone clock was ahead at the first scan`() {
        val once = MealOrders(december(14), lastDay = december(16), topUps = 2, daysAhead = 7)
        val twice = MealOrders(december(14), lastDay = december(15), topUps = 2, helpings = 2, daysAhead = 7)
        assertEquals(400_107, once.forEach(::assertCountedAndDated))
        assertEquals(623_381, twice.forEach(::assertCountedAndDated))
    }

    @Test
    fun `with the phone clock a few days ahead every order is dated right where the card can tell`() {
        val once = MealOrders(december(14), lastDay = december(17), topUps = 1)
        val twice = MealOrders(december(14), lastDay = december(15), topUps = 2, helpings = 2)
        assertEquals(744_617 to mapOf(1 to 457_803, 2 to 668_061, 3 to 499_913), once.untoldByDaysAhead(1..3))
        assertEquals(623_381 to mapOf(1 to 490_515), twice.untoldByDaysAhead(1..1))
    }

    /** How many orders there are, and of how many the card cannot tell the days, for each number of [days] the clock was ahead. */
    private fun MealOrders.untoldByDaysAhead(days: IntRange): Pair<Int, Map<Int, Int>> {
        val untold = days.associateWith { 0 }.toMutableMap()
        val tried = forEach { order ->
            for (ahead in days) {
                val shifted = MealOrder(scanOn(december(14 + ahead), order.before.numbers), order.after, order.eaten)
                val dated = assertCounted(shifted)
                if (shifted.canTellDays(isComplete = true)) assertDated(shifted, dated) else untold[ahead] = untold.getValue(ahead) + 1
            }
        }
        return tried to untold
    }

    /**
     * Whether the days have to come out right although the clock may have been ahead at the first scan. The card cannot
     * tell when the clock said a day before the next scan's, or that very day with a top-up or something unknown in
     * between: it looks the same as after a first scan really made that day, so meals eaten before it can get a wrong day.
     */
    private fun MealOrder.canTellDays(isComplete: Boolean): Boolean {
        val seen = before.lastSeen.toLocalDateTime(CARD_TIME_ZONE).date
        val date = after.numbers.lastTransactionDate!!
        val hadTopUp = after.numbers.counter - before.numbers.counter > 3 * eaten.size
        return seen > date || (seen == date && isComplete && !hadTopUp) || eaten.none { it.day < seen }
    }

    @Test
    fun `every order over a new month is counted right or not at all`() = assertCountedRightOverANewMonth(daysAhead = 0)

    @Test
    fun `the same when the phone clock was ahead at the first scan`() = assertCountedRightOverANewMonth(daysAhead = 7)

    @Test
    fun `the same when the phone clock was a day ahead and the card can tell`() = assertCountedRightOverANewMonth(daysAhead = 1)

    private fun assertCountedRightOverANewMonth(daysAhead: Int) {
        val newYear = LocalDate(2027, 1, 1)
        var complete = 0
        val tried = listOf(0, 1, 3).flatMap { bought ->
            listOf(
                MealOrders(december(31), lastDay = newYear, topUps = 2, bought = bought, daysAhead = daysAhead),
                MealOrders(december(31), lastDay = LocalDate(2027, 1, 2), topUps = 1, bought = bought, daysAhead = daysAhead),
                MealOrders(december(30), lastDay = newYear, topUps = 1, bought = bought, daysAhead = daysAhead),
            )
        }.sumOf { orders ->
            orders.forEach { order ->
                val meals = order.newMeals()
                val dated = if (meals.isComplete) {
                    complete++
                    assertCounted(order)
                } else {
                    val eaten = order.eaten.sum()
                    val counted = meals.shown + meals.hidden
                    if (Meal.entries.any { counted[it] > eaten[it] }) order.failWith(meals)
                    order.date(meals)
                }
                if (daysAhead == 0 || order.canTellDays(meals.isComplete)) assertDated(order, dated)
            }
        }
        assertEquals(467_319, tried)
        assertTrue(complete in 1..<tried, "$complete of $tried are complete")
    }

    /** Left to buy starts at 31, 21 and 11, so a new period lowers one, two or none of them. */
    @Test
    fun `every order over a new ten-day period is counted right or not at all`() {
        var complete = 0
        val tried = listOf(10, 20).flatMap { lastOfPeriod ->
            listOf(0, 1, 10).map { bought ->
                MealOrders(
                    december(lastOfPeriod),
                    lastDay = december(lastOfPeriod + 1),
                    topUps = 2,
                    bought = bought,
                    hasTenDayPeriods = true,
                )
            }
        }.sumOf { orders ->
            orders.forEach { order ->
                val meals = newMeals(order.before.numbers, order.after.numbers, carriesOver = false, hasTenDayPeriods = true)!!
                val counted = meals.shown + meals.hidden
                val eaten = order.eaten.sum()
                if (meals.isComplete) complete++
                if (if (meals.isComplete) counted != eaten else Meal.entries.any { counted[it] > eaten[it] }) order.failWith(meals)
                assertDated(order, order.date(meals))
            }
        }
        assertTrue(complete in 1..<tried, "$complete of $tried are complete")
    }

    /** The meals are exactly those eaten, each on its day or in a range that holds it. */
    private fun assertCountedAndDated(order: MealOrder) = assertDated(order, assertCounted(order))

    /** Every meal is on its day or in a range that holds it, and none is called skipped. */
    private fun assertDated(order: MealOrder, dated: DatedMeals) {
        assertEatenThen(order, dated)
        assertNothingEatenIsCalledSkipped(order, dated)
    }

    /** The meals are exactly those eaten, on whichever days. */
    private fun assertCounted(order: MealOrder): DatedMeals {
        val meals = order.newMeals()
        val eaten = order.eaten.sum()
        if (!meals.isComplete || meals.shown + meals.hidden != eaten) order.failWith(meals)
        val dated = order.date(meals)
        if (dated.records.fold(MealBalance.NONE) { sum, record -> sum + record.meals } != eaten) order.failWith(dated)
        return dated
    }

    /** The meals of every record were eaten on its day, or on the days of its range. */
    private fun assertEatenThen(order: MealOrder, dated: DatedMeals) {
        for ((days, records) in dated.records.groupBy { it.days }) {
            val eatenThen = order.eaten.filter { it.day in days }.sum()
            val counted = records.fold(MealBalance.NONE) { sum, record -> sum + record.meals }
            if (Meal.entries.any { counted[it] > eatenThen[it] }) order.failWith(dated)
        }
    }

    /** Every meal eaten is in the record of its day or possible on it. */
    private fun assertNothingEatenIsCalledSkipped(order: MealOrder, dated: DatedMeals) {
        for ((meal, day) in order.eaten) {
            val isDated = dated.records.any { it.isDated && day in it.days && it.meals[meal] > 0 }
            if (!isDated && dated.possible.none { it.meal == meal && day in it.days }) order.failWith(dated)
        }
    }

    private fun MealOrder.newMeals() = newMeals(before.numbers, after.numbers, carriesOver = true, hasTenDayPeriods = false)!!

    private fun MealOrder.date(meals: NewMeals) = dateMeals(meals, before, after, countedOn = { MealBalance.NONE })

    private fun MealOrder.failWith(result: Any): Nothing =
        fail("From ${before.numbers} to ${after.numbers}, eaten $eaten: $result")
}
