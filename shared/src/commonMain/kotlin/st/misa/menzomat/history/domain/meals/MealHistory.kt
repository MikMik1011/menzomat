package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.plusMonth
import kotlinx.datetime.toLocalDateTime
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedScan
import kotlin.time.Instant

data class MealHistory(
    /** In the order of their last days. */
    val records: List<MealRecord>,
    /** Everything that may have been eaten besides the meals in [records]. */
    val possible: List<PossibleMeal>,
    /** The first scan, or the last transaction it shows if that is older. */
    val firstDay: LocalDate,
    /** The latest scan. */
    val lastDay: LocalDate,
    /** The months whose meals before their first scan are counted or asked about, in the order they were scanned. */
    val starts: List<CountedStart> = emptyList(),
)

/**
 * [total] is the student's answer ([isAnswered]) or one that needs none. It is null while they are asked, and once they
 * closed the question ([isClosed]).
 */
data class CountedStart(
    val start: MonthStart,
    val total: MealBalance?,
    val isClosed: Boolean = false,
    val isAnswered: Boolean = false,
) {
    /** Whether the student is still to be asked. */
    val isOpen: Boolean get() = total == null && !isClosed

    /** Whether the student can pick another total than the one the last transaction shows. */
    val hasChoice: Boolean get() = start.choices.values.any { it.size > 1 }
}

/**
 * The history of one student, from their [scans] in the order they were saved. Null without scans. [carriesOver] and
 * [hasTenDayPeriods] are their city's, as in [newMeals]. [answers] are the student's, about the meals before a month's
 * first scan.
 */
internal fun mealHistory(
    scans: List<SavedScan>,
    carriesOver: Boolean,
    hasTenDayPeriods: Boolean,
    answers: List<MonthAnswer> = emptyList(),
    zone: TimeZone = CARD_TIME_ZONE,
): MealHistory? {
    if (scans.isEmpty()) return null

    /** The day of [instant], or of the last transaction if the phone's clock was behind it. */
    fun SavedScan.dayOf(instant: Instant): LocalDate {
        val day = instant.toLocalDateTime(zone).date
        return maxOf(day, numbers.lastTransactionDate ?: day)
    }

    val counted = mutableMapOf<LocalDateRange, MutableMap<MealSource, MealBalance>>()
    val possible = mutableListOf<PossibleMeal>()
    val starts = mutableListOf<CountedStart>()

    fun countedOn(day: LocalDate): MealBalance =
        counted[day..day]?.values?.fold(MealBalance.NONE, MealBalance::plus) ?: MealBalance.NONE

    fun count(record: MealRecord) {
        val bySource = counted.getOrPut(record.days) { mutableMapOf() }
        bySource[record.source] = (bySource[record.source] ?: MealBalance.NONE) + record.meals
    }

    /** No scan tells what was eaten from the last meal known on [from] until [to]. */
    fun leaveOpen(from: LocalDate, to: LocalDate) {
        val lastMeal = Meal.entries.lastOrNull { countedOn(from)[it] > 0 }
        for (meal in Meal.entries) {
            val start = if (lastMeal != null && meal < lastMeal) from.plus(1, DateTimeUnit.DAY) else from
            if (start <= to) possible += PossibleMeal(meal, start..to)
        }
    }

    // A scan whose last transaction cannot be read is left out, so the ones around it are compared with each other.
    val readable = scans.filter { it.numbers.lastTransactionDate != null && it.numbers.lastTransactionMeals != null }
    val latestOfCard = mutableMapOf<String, SavedScan>()
    for ((index, scan) in readable.withIndex()) {
        val before = latestOfCard.put(scan.numbers.cardUid, scan)
        if (before != null) {
            val meals = newMeals(before.numbers, scan.numbers, carriesOver, hasTenDayPeriods) ?: continue
            val dated = dateMeals(meals, before, scan, zone, ::countedOn)
            dated.records.forEach(::count)
            // Where all could be told, these are only the days of the undated meals, which are in the records.
            if (!meals.isComplete) possible += dated.possible
        } else {
            val firstSeen = scan.dayOf(scan.firstSeen)
            // An old card seen again since then had not changed, so its first scan with these numbers has all its meals.
            // When even that one is on a later day, the clock was wrong, and only the date on the old card is known.
            val previousCardLastSeen = readable.take(index).maxOfOrNull { old ->
                val lastSeen = old.dayOf(if (old.lastSeen > scan.firstSeen) old.firstSeen else old.lastSeen)
                if (lastSeen > firstSeen) old.numbers.lastTransactionDate ?: lastSeen else lastSeen
            }
            // This card can have been in use since the last transaction of the old one, even if that was seen again later.
            readable.take(index).mapNotNull { it.numbers.lastTransactionDate }.maxOrNull()?.let { leaveOpen(it, firstSeen) }
            val record = mealsAtFirstScan(scan, previousCardLastSeen)
            if (record != null) count(record) else possible += scan.mealsNotCounted()
        }

        val start = countedStart(scan, readable.take(index), before, carriesOver, hasTenDayPeriods, answers) ?: continue
        starts += start
        start.mealsBeforeShown()?.let(::count)
    }

    val lastDay = scans.maxOf { it.dayOf(it.lastSeen) }
    // The card used last is the one that goes on, also when an older card was scanned after it.
    latestOfCard.values.sortedBy { it.numbers.lastTransactionDate }.lastOrNull()?.let { leaveOpen(it.dayOf(it.lastSeen), lastDay) }

    return MealHistory(
        records = counted
            .flatMap { (days, bySource) -> bySource.map { (source, meals) -> MealRecord(days, meals, source) } }
            .sortedBy { it.days.endInclusive },
        possible = possible,
        firstDay = listOfNotNull(
            scans.first().let { it.dayOf(it.firstSeen) },
            readable.firstOrNull()?.numbers?.lastTransactionDate,
        ).min(),
        lastDay = lastDay,
        starts = starts,
    )
}

/**
 * The start of the month that [scan] is the first to show, with the total the student answered or one that needs no
 * answer, or none while that is asked and once the question was closed. Null when there is nothing to add or ask: the
 * month was scanned before, the app has nothing to start from, or the scan before it counts those meals. [earlier] are
 * the scans before it, [before] the latest of them of the same card.
 */
private fun countedStart(
    scan: SavedScan,
    earlier: List<SavedScan>,
    before: SavedScan?,
    carriesOver: Boolean,
    hasTenDayPeriods: Boolean,
    answers: List<MonthAnswer>,
): CountedStart? {
    val start = monthStart(scan.numbers, carriesOver, hasTenDayPeriods) ?: return null
    if (earlier.any { it.numbers.balanceMonth == start.month }) return null

    val needsAnswer = if (earlier.isEmpty()) {
        if (scan.startsEmpty) return null
        // The first month of a history is asked about also when only one total fits, unless there is nothing to pick.
        start.choices.values.any { it.size > 1 }
    } else {
        val monthBefore = before?.numbers?.balanceMonth ?: return null
        // A balance carried into the next month is compared with the scan before it, which counts those meals.
        if (monthBefore >= start.month || (carriesOver && monthBefore.plusMonth() == start.month)) return null
        !start.isCertain
    }

    val answer = answers.firstOrNull { it.month == start.month }
    if (answer != null && answer.eaten == null) return CountedStart(start, total = null, isClosed = true)
    val total = answer?.eaten ?: start.suggested.takeUnless { needsAnswer }
    return CountedStart(start, total, isAnswered = answer != null)
}

/** The meals of the total that the last transaction does not show, on the days up to it. */
private fun CountedStart.mealsBeforeShown(): MealRecord? {
    val total = total ?: return null
    val meals = mealBalance { maxOf(total[it] - start.shown[it], 0) }
    if (meals.isEmpty) return null
    // An answer says how many, so it says the day only when there is just one they can be from.
    val isEntered = isAnswered && start.days.start == start.days.endInclusive
    return MealRecord(start.days, meals, if (isEntered) MealSource.Entered else MealSource.Calculated)
}

/** Each of these meals as one that may have been eaten on any of [days]. */
private fun MealBalance.possibleOn(days: LocalDateRange): List<PossibleMeal> =
    Meal.entries.filter { this[it] > 0 }.map { PossibleMeal(it, days) }

/** Meals a first scan shows without counting them: known to be eaten that day, so they must not look skipped. */
private fun SavedScan.mealsNotCounted(): List<PossibleMeal> {
    val date = numbers.lastTransactionDate ?: return emptyList()
    val meals = numbers.lastTransactionMeals ?: return emptyList()
    return meals.possibleOn(date..date)
}
