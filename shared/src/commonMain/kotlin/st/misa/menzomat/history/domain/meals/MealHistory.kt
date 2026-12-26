package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.history.domain.model.SavedScan
import kotlin.time.Instant

data class MealHistory(
    /** In the order of their last days. */
    val records: List<MealRecord>,
    /** Everything that may have been eaten without the app knowing the day. */
    val possible: List<PossibleMeal>,
    /** The first scan, or the last transaction it shows if that is older. */
    val firstDay: LocalDate,
    /** The latest scan. */
    val lastDay: LocalDate,
)

/**
 * The history of one student, from their [scans] in the order they were saved. Null without scans. [carriesOver] and
 * [hasTenDayPeriods] are their city's, as in [newMeals].
 */
internal fun mealHistory(
    scans: List<SavedScan>,
    carriesOver: Boolean,
    hasTenDayPeriods: Boolean,
    zone: TimeZone = CARD_TIME_ZONE,
): MealHistory? {
    if (scans.isEmpty()) return null

    /** The day of [instant], or of the last transaction if the phone's clock was behind it. */
    fun SavedScan.dayOf(instant: Instant): LocalDate {
        val day = instant.toLocalDateTime(zone).date
        return maxOf(day, numbers.lastTransactionDate ?: day)
    }

    val counted = mutableMapOf<LocalDateRange, MealBalance>()
    val possible = mutableListOf<PossibleMeal>()

    fun countedOn(day: LocalDate): MealBalance = counted[day..day] ?: MealBalance.NONE

    fun count(record: MealRecord) {
        counted[record.days] = (counted[record.days] ?: MealBalance.NONE) + record.meals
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
            possible += dated.possible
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
    }

    val lastDay = scans.maxOf { it.dayOf(it.lastSeen) }
    // The card used last is the one that goes on, also when an older card was scanned after it.
    latestOfCard.values.sortedBy { it.numbers.lastTransactionDate }.lastOrNull()?.let { leaveOpen(it.dayOf(it.lastSeen), lastDay) }

    return MealHistory(
        records = counted.map { (days, meals) -> MealRecord(days, meals) }.sortedBy { it.days.endInclusive },
        possible = possible,
        firstDay = listOfNotNull(
            scans.first().let { it.dayOf(it.firstSeen) },
            readable.firstOrNull()?.numbers?.lastTransactionDate,
        ).min(),
        lastDay = lastDay,
    )
}

/** Meals a first scan shows without counting them: known to be eaten that day, so they must not look skipped. */
private fun SavedScan.mealsNotCounted(): List<PossibleMeal> {
    val date = numbers.lastTransactionDate ?: return emptyList()
    val meals = numbers.lastTransactionMeals ?: return emptyList()
    return Meal.entries.filter { meals[it] > 0 }.map { PossibleMeal(it, date..date) }
}
