package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.history.domain.model.DayMeal
import st.misa.menzomat.history.domain.model.MealNote
import st.misa.menzomat.history.domain.model.SavedHistory
import st.misa.menzomat.history.domain.model.UndatedAnswer

/** The meals of one day, by where the day comes from. */
data class DayMeals(
    val scanned: MealBalance = MealBalance.NONE,
    val calculated: MealBalance = MealBalance.NONE,
    val entered: MealBalance = MealBalance.NONE,
    /** What the app counts without the student's numbers. */
    val counted: MealBalance = scanned + calculated + entered,
    /** The meals whose number the student set. */
    val changed: Set<Meal> = emptySet(),
) {
    val total: MealBalance get() = scanned + calculated + entered
}

/** Meals that are from one of [days], without saying which. */
data class UndatedLine(
    val days: LocalDateRange,
    /** The last day its meals can be from: the first logged day for the ones before a month's first scan. */
    val until: LocalDate = days.endInclusive,
    /** What is left without a day. */
    val left: MealBalance,
    /** The meals the student added on its days, which its number includes. */
    val onDays: MealBalance = MealBalance.NONE,
    /** What the app would leave without a day. */
    val suggested: MealBalance = left,
    /** The student's number, or else the app's, before the meals [onDays] come out of it. None while neither counts. */
    val number: MealBalance = left + onDays,
    /** The app's number, before the meals [onDays] come out of it. */
    val app: MealBalance = suggested + onDays,
    /** The most that can be left: two of a meal a day, less what those days have. */
    val most: MealBalance,
    val start: CountedStart? = null,
    val isAnswered: Boolean = false,
    /** Those of [onDays] on the last day, where a later scan can still show them. Kept with [numberToKeep]. */
    val onLastDay: MealBalance = MealBalance.NONE,
) {
    /** A question still to be asked has no line, since the notice asks it. */
    val isShown: Boolean get() = !left.isEmpty || start?.isClosed == true || (isAnswered && onDays.isEmpty)

    private val hasNumber: Boolean get() = start == null || start.total != null

    /** What its question starts from: the suggestion while nobody gave a number. */
    val asked: MealBalance get() = if (hasNumber) left else suggested

    operator fun contains(date: LocalDate): Boolean = date in days.start..until

    /**
     * The number to keep so that [left] stays without a day, or null when it is what the app counts. A meal that was not
     * changed keeps its number: [onDays] can have more of it, and a later scan can take those off the line. The
     * suggestion as a whole brings back the app's numbers.
     */
    fun numberToKeep(left: MealBalance): MealBalance? {
        val kept = if (left == suggested) app else mealBalance {
            when (left[it]) {
                asked[it] -> if (hasNumber) number[it] else app[it]
                suggested[it] -> app[it]
                else -> left[it] + onDays[it]
            }
        }
        return when {
            // The answer to a month's start is its total, so it has the meals the last transaction shows too.
            start != null -> kept + start.start.shown
            kept == app -> null
            else -> kept
        }
    }
}

data class MealDiary(
    /** The days with a meal or a number of the student's. */
    val days: Map<LocalDate, DayMeals>,
    val lines: List<UndatedLine>,
    val possible: List<PossibleMeal>,
    val notes: Map<LocalDate, Map<Meal, String>>,
    val firstDay: LocalDate,
    val lastDay: LocalDate,
)

/** Lays the student's own numbers and notes over the counted meals. */
internal fun MealHistory.withEntries(
    dayMeals: List<DayMeal> = emptyList(),
    undatedAnswers: List<UndatedAnswer> = emptyList(),
    notes: List<MealNote> = emptyList(),
): MealDiary {
    val numbers = dayMeals.groupBy { it.date }
    val lines = openLines(undatedAnswers, numbers.keys)
    val days = records.filter { it.isDated }.groupBy { it.days.start }.mapValues { dayOf(it.value) }.toMutableMap()

    for (date in numbers.keys.sorted()) {
        var day = days[date] ?: DayMeals()
        for (number in numbers.getValue(date).sortedBy { it.meal }) {
            val meal = number.meal
            val more = maxOf(day.scanned[meal], number.count) - day.total[meal]
            if (more > 0) {
                repeat(more) { lines.give(date, meal) }
                day = day.copy(entered = day.entered + one(meal, more))
            } else {
                val fromEntered = minOf(day.entered[meal], -more)
                day = day.copy(
                    entered = day.entered - one(meal, fromEntered),
                    calculated = day.calculated - one(meal, -more - fromEntered),
                )
            }
            day = day.copy(changed = day.changed + meal)
        }
        days[date] = day
    }

    return MealDiary(
        days = days,
        lines = lines.map { it.toUndatedLine(days) },
        possible = possible,
        notes = notes.groupBy { it.date }.mapValues { (_, those) -> those.associate { it.meal to it.text } },
        firstDay = firstDay,
        lastDay = lastDay,
    )
}

/**
 * With the student's number for one [meal] of [date], or without one when [count] is null. The answers follow the meals
 * that this moves to or from the last day of their lines, by [diaryOf], so that what a line has left never depends on a
 * later scan.
 */
internal fun SavedHistory.withDayMeal(
    date: LocalDate,
    meal: Meal,
    count: Int?,
    diaryOf: (SavedHistory) -> MealDiary?,
): SavedHistory {
    val others = dayMeals.filterNot { it.date == date && it.meal == meal }
    val changed = copy(dayMeals = others + listOfNotNull(count?.let { DayMeal(date, meal, it) }))
    if (undatedAnswers.isEmpty() && answers.all { it.eaten == null }) return changed

    val before = diaryOf(this)?.lines.orEmpty()
    val after = diaryOf(changed)?.lines.orEmpty()
    fun moved(kept: MealBalance?, isLine: (UndatedLine) -> Boolean): MealBalance? {
        val old = before.firstOrNull(isLine) ?: return kept
        val new = after.firstOrNull(isLine) ?: return kept
        return (kept ?: old.onLastDay) + (new.onLastDay - old.onLastDay)
    }
    return changed.copy(
        answers = answers.map { answer ->
            answer.copy(onLastDay = moved(answer.onLastDay) { it.start?.start?.month == answer.month })
        },
        undatedAnswers = undatedAnswers.map { answer ->
            answer.copy(onLastDay = moved(answer.onLastDay) { it.start == null && it.days == answer.days })
        },
    )
}

private fun dayOf(records: List<MealRecord>): DayMeals {
    fun from(source: MealSource) =
        records.filter { it.source == source }.fold(MealBalance.NONE) { sum, record -> sum + record.meals }
    return DayMeals(from(MealSource.LastTransaction), from(MealSource.Calculated), from(MealSource.Entered))
}

/** A line while the days take meals from it. [app] is its number without the student's. */
private class OpenLine(
    val days: LocalDateRange,
    val until: LocalDate,
    /** The student's number, or else the app's. */
    val number: MealBalance,
    val app: MealBalance,
    val start: CountedStart?,
    val isAnswered: Boolean,
    /** How many of [number] were on the last day, by the student's answer. */
    val numberOnLastDay: MealBalance? = null,
    var onDays: MealBalance = MealBalance.NONE,
) {
    var onLastDay: MealBalance = MealBalance.NONE

    fun toUndatedLine(counted: Map<LocalDate, DayMeals>): UndatedLine {
        // The app's number never has the meals that a later scan shows, so only the student's lets go of them.
        val number = mealBalance {
            if (numberOnLastDay == null || number[it] == app[it]) number[it]
            else maxOf(number[it] - numberOnLastDay[it] + onLastDay[it], 0)
        }
        return UndatedLine(
            days = days,
            until = until,
            left = mealBalance { maxOf(number[it] - onDays[it], 0) },
            onDays = onDays,
            suggested = mealBalance { maxOf(app[it] - onDays[it], 0) },
            number = number,
            app = app,
            most = mealBalance { meal -> (days.start..until).sumOf { maxOf(2 - (counted[it]?.total?.get(meal) ?: 0), 0) } },
            start = start,
            isAnswered = isAnswered,
            onLastDay = onLastDay,
        )
    }
}

/** Every undated record and every month's start, in the order they end. [changedDays] have a number of the student's. */
private fun MealHistory.openLines(answers: List<UndatedAnswer>, changedDays: Set<LocalDate>): List<OpenLine> {
    val undated = records.filterNot { it.isDated }.associate { it.days to it.meals }
    val startsByDays = starts.associateBy { it.start.days }
    val answered = answers.associateBy { it.days }

    return (undated.keys + startsByDays.keys).mapNotNull { days ->
        val start = startsByDays[days]
        if (start == null) {
            val meals = undated.getValue(days)
            val answer = answered[days]
            val number = answer?.eaten ?: meals
            return@mapNotNull OpenLine(days, days.endInclusive, number, meals, null, answer != null, answer?.onLastDay)
        }
        val until = start.start.upTo
        val shown = start.start.shown
        val app = start.start.suggested - shown
        if (days.start != days.endInclusive) {
            OpenLine(days, until, undated[days] ?: MealBalance.NONE, app, start, start.isAnswered, start.onLastDay)
        } else if (days.start in changedDays) {
            // The student's numbers for that day say it all.
            null
        } else {
            // With one day to be from, the meals of the total are on it already.
            val onDay = mealBalance { maxOf((start.total?.get(it) ?: 0) - shown[it], 0) }
            OpenLine(days, until, onDay, app, start, start.isAnswered, onDays = onDay)
        }
    }.sortedBy { it.days.endInclusive }
}

/**
 * Puts one [meal] on [date] in at most one of the lines, which are in the order they end. It goes by the app's numbers
 * alone, so changing the student's never moves a meal to another line.
 */
private fun List<OpenLine>.give(date: LocalDate, meal: Meal) {
    val covering = filter { date in it.days.start..it.until }
    val line = covering.firstOrNull { it.start == null && it.app[meal] > it.onDays[meal] }
        ?: covering.firstOrNull { it.start != null }
        ?: covering.firstOrNull()
    if (line == null) return
    line.onDays += one(meal)
    if (date == line.until) line.onLastDay += one(meal)
}

private fun one(meal: Meal, count: Int = 1) = mealBalance { if (it == meal) count else 0 }
