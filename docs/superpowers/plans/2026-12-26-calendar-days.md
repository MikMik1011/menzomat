# Tappable Calendar Days Implementation Plan

26 December 2026

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Tapping a day in History opens it, so the student can write a note for each meal, add or take off meals, and see where each meal’s day comes from.

**Architecture:** `mealHistory` still counts the scans, and now keeps where each meal’s day comes from. A second pure function, `withEntries`, lays the student’s own numbers and notes over that and returns a `MealDiary`, which the calendar, the totals, the streak and the day sheet all read. What the student enters lives in three new tables, apart from the scans.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform (Material 3), Room 3, kotlinx-datetime.

**Spec:** [Tappable calendar days in History](../specs/2026-12-26-calendar-days-design.md), with its [prototype](../specs/2026-12-26-calendar-days-prototype.html)

| Task | Result |
| --- | --- |
| 1. Where a meal’s day comes from | Counting keeps “last transaction” and “calculated” apart |
| 2. The student’s numbers | Added, removed and undated meals, all in one tested function |
| 3. Calendar and streak from the diary | Empty circles and the streak follow the new rules |
| 4. Storage | Three tables, and database version 3 |
| 5. View model | The actions behind the sheet and the question |
| 6. Calendar and streak card | Days can be tapped, a tapped streak shows its days |
| 7. The day sheet | Counts and notes |
| 8. Undated lines | Every line opens the question |
| 9. Documents and full check | Privacy policy, `AGENTS.md`, all checks |

## Global Constraints

- Branch `feat/calendar-days` starts from `feat/unlogged-meals` (PR 28) with `feat/streaks` (PR 18, with 23 and 24) merged in, since it needs both and neither is in `feat/history` yet. Names below are the ones in those PRs: if one has changed since, follow the code.
- `AGENTS.md` applies in full: tests first, texts in both string files, colors only in `Color.kt`, `internal` implementation classes, test names in `commonTest` without punctuation, everything in `commonMain`.
- A day without a scan never adds to the streak, a meal is never counted twice, and the text of a note is never lost unless the student clears it or deletes the history.
- The student’s numbers never change a scan, and meals of the last transaction are never taken off.
- The counting logic never reads the clock. Days are in `CARD_TIME_ZONE`.
- SQL runs on SQLite 3.18: no `ON CONFLICT DO UPDATE`, `RETURNING` or window functions.
- At most two of a meal a day with +, notes up to 200 characters, every day at least 48dp tall.
- Never commit real card data. The numbers below are made up.
- It ships in the same release as the streak.

`MAIN` is `shared/src/commonMain/kotlin/st/misa/menzomat`, `TEST` is `shared/src/commonTest/kotlin/st/misa/menzomat`, `HOST` is `shared/src/androidHostTest/kotlin/st/misa/menzomat` and `UITEST` is `androidApp/src/androidTest/kotlin/st/misa/menzomat`. “Run `X`” means `./gradlew :shared:testAndroidHostTest --tests '*X*'`. “Compile the UI tests” means `./gradlew :androidApp:assembleDebugAndroidTest`; they are never run on a phone that holds a card. `m(b, l, d)` is breakfasts, lunches and dinners, as in `MealScans.kt`, and all test dates are in December 2026 unless they say otherwise.

## Decided in This Plan

The spec leaves these open, or the code makes another way simpler:

- **A month without meals shows its calendar too,** under “No meals”. Today it shows only that text, so there would be no day to tap.
- **The 1st of a month:** − and + there are kept as that day’s own number, not inside the answer to the question. The student sees what the spec describes: the meals change, and the question goes away.
- **Dates of a streak:** it starts on a scanned day, as in the prototype. It can end on one that wasn’t scanned.
- **Which line a meal comes from** goes by the days written on the line, also for a meal the usual order of meals would put on fewer of them. So “1 undated” is always what + takes.
- **“Not known”** is only for meals beyond the counted ones. Once an undated meal is on a day, the other days of its line say nothing about it.

## Review Focus

1. **The arrow is tapped while a note is being written:** the note stays on the day it was written for. (Task 7)
2. **The app is left while a note is being written, and the system closes it:** the text is there afterwards. (Task 7)
3. **+ is tapped twice quickly:** two meals, not one. (Task 7)
4. **Nothing was eaten this month yet:** the days still open, and a meal can be added. (Tasks 6 and 7)
5. **Another student’s card is scanned while a day or a question is open:** nothing lands on the other student. (Tasks 7 and 8)

---

## Task 1: Where a meal’s day comes from

**Files:** modify `MAIN/history/domain/meals/MealsBetween.kt` and `MealHistory.kt`; test `TEST/history/domain/meals/MealHistoryTest.kt`, `MealDatingTest.kt`, `FirstScanTest.kt`.

**Produces:**

```kotlin
/** Where the day of a meal comes from. */
enum class MealSource { LastTransaction, Calculated, Entered }

/** Of an undated record the [source] says nothing, and is always [MealSource.Calculated]. */
data class MealRecord(val days: LocalDateRange, val meals: MealBalance, val source: MealSource = MealSource.Calculated)

data class CountedStart(val start: MonthStart, val total: MealBalance?, val isClosed: Boolean = false, val isAnswered: Boolean = false)
```

The rules:

- `NewMeals.shown` and `mealsAtFirstScan` are `LastTransaction`. Hidden meals are `Calculated`, also on the date of the last transaction, where `dateMeals` now returns a record of their own.
- `mealHistory` counts by days and source. `countedOn(day)` adds up all sources.
- The meals before a month’s first scan are `Entered` when the student answered and they can only be from one day, else `Calculated`.
- `MealHistory.possible` now means “may have been eaten besides the meals in `records`”: `dateMeals`’ own list goes in only when `NewMeals.isComplete` is false, and the meals before a month’s first scan no longer go in. `dateMeals` itself keeps returning both.

- [ ] **Step 1: Write the failing tests** in `MealHistoryTest`, whose helper becomes `on(date, meals, source = MealSource.LastTransaction)`:

| Test | Scans | Expected |
| --- | --- | --- |
| `a meal only the balance shows is calculated` | `scan(december(21), m(0, 1, 0))`, `scan(december(22), m(0, 1, 0), counter = 106, balance = m(10, 19, 14))` | records: lunch on 21 `LastTransaction`, dinner on 21 `Calculated`, lunch on 22 `LastTransaction` |
| `a lunch hidden by a top up the same day is calculated` | `scan(december(21), m(0, 1, 0), lastSeen = december(22))`, `scan(december(22), m(0, 0, 0), counter = 105, balance = m(10, 23, 15), left = m(5, 1, 5))` | records: lunch on 21 `LastTransaction`, lunch on 22 `Calculated` |
| `undated meals are not possible besides` | `scan(december(14), m(0, 1, 0))`, `scan(december(18), m(0, 1, 0), counter = 106, balance = m(10, 18, 15))` | `possibleOn(december(15))` is empty, and one lunch is undated over 14–17 |
| `meals before a first scan on the first are from that day` (changed) | as it is, answered `m(0, 2, 0)` | records: `on(december(1), m(0, 1, 0))` and `on(december(1), m(0, 1, 0), Entered)`; `starts.single().isAnswered` |

- [ ] **Step 2: Run them.** Run `MealHistoryTest`. Expected: it doesn’t compile, `MealSource` is missing.
- [ ] **Step 3: Implement the rules above.**
- [ ] **Step 4: Bring the older tests along.** Where one expects a shown and a hidden meal of a day in one record, it now expects two. A hidden meal with a day is `Calculated`. Where one expects a counted undated meal to be in `MealHistory.possible`, it now expects it not to be. No other expectation changes: if one fails for another reason, the code is wrong.
- [ ] **Step 5: Run `history.domain`.** Expected: all pass.
- [ ] **Step 6: Commit** `refactor(history): keep where the day of each meal comes from`

## Task 2: The student’s numbers

**Files:** modify `MAIN/history/domain/model/SavedHistory.kt`; create `MAIN/history/domain/meals/MealDiary.kt`; test `TEST/history/domain/meals/MealDiaryTest.kt`.

**Consumes:** `MealHistory`, `MealRecord`, `MealSource`, `CountedStart` from Task 1.

**Produces:**

```kotlin
// SavedHistory.kt
/** How many of [meal] the student says [date] had, 0 included. */
data class DayMeal(val date: LocalDate, val meal: Meal, val count: Int)
/** How many meals the student says are from [days] in all, with the ones on a day. */
data class UndatedAnswer(val days: LocalDateRange, val eaten: MealBalance)
data class MealNote(val date: LocalDate, val meal: Meal, val text: String)
data class SavedHistory(
    val scans: List<SavedScan>,
    val answers: List<MonthAnswer>,
    val dayMeals: List<DayMeal> = emptyList(),
    val undatedAnswers: List<UndatedAnswer> = emptyList(),
    val notes: List<MealNote> = emptyList(),
)

// MealDiary.kt
/** The meals of one day, by where the day comes from. */
data class DayMeals(
    val scanned: MealBalance = MealBalance.NONE,
    val calculated: MealBalance = MealBalance.NONE,
    val entered: MealBalance = MealBalance.NONE,
    /** What the app counts without the student’s numbers. */
    val counted: MealBalance = scanned + calculated + entered,
    /** The meals whose number the student set. */
    val changed: Set<Meal> = emptySet(),
) {
    val total: MealBalance
}

/** Meals that are from one of [days], without saying which. */
data class UndatedLine(
    val days: LocalDateRange,
    /** The last day its meals can be from: the first logged day for the ones before a month’s first scan. */
    val until: LocalDate = days.endInclusive,
    /** What is left without a day. */
    val left: MealBalance,
    /** The meals the student added on its days, which its number includes. */
    val onDays: MealBalance = MealBalance.NONE,
    /** What the app would leave without a day. */
    val suggested: MealBalance = left,
    /** The most that can be left: two of a meal a day, less what those days have. */
    val most: MealBalance,
    val start: CountedStart? = null,
    val isAnswered: Boolean = false,
) {
    val isShown: Boolean
    operator fun contains(date: LocalDate): Boolean   // days.start..until
    /** The number to keep so that [left] stays without a day, or null when it is what the app counts. */
    fun numberToKeep(left: MealBalance): MealBalance?
}

data class MealDiary(
    /** The days with a meal or a number of the student’s. */
    val days: Map<LocalDate, DayMeals>,
    val lines: List<UndatedLine>,
    val possible: List<PossibleMeal>,
    val notes: Map<LocalDate, Map<Meal, String>>,
    val firstDay: LocalDate,
    val lastDay: LocalDate,
)

internal fun MealHistory.withEntries(
    dayMeals: List<DayMeal> = emptyList(),
    undatedAnswers: List<UndatedAnswer> = emptyList(),
    notes: List<MealNote> = emptyList(),
): MealDiary
```

The rules, in this order:

1. **Lines.** Every undated record is a line, and so is every `CountedStart`, with `until = start.upTo`, also when it adds no meals. Its record, when there is one, is the one with the same days. A line’s number is the student’s for exactly those days, else the record’s. For a `CountedStart` it is the record’s, or nothing without one, and `isAnswered` is its own. An answer for days that no line has is ignored.
2. **Days, from the first to the last.** For each number of the student’s, the day gets `maxOf(scanned, count)`.
   - Above what the app counts, the rest is `entered`. Each such meal counts in `onDays` of at most one line that covers the day, and which one never depends on the student’s answers: of the lines between two scans the first to end that still has the meal by the app’s own number, else the month’s start, else the first to end. What is left of a line is its number less `onDays`, never below 0, so a meal beyond that number, or on a day without a line, is one more.
   - Below it, `entered` meals go first, then `calculated` ones. They don’t go back to a line.
3. **What a line says.** `suggested` is the app’s number less `onDays`, never below 0. For a `CountedStart` that is `start.suggested - start.shown - onDays`. `most` adds up `2 - total` over `days.start..until`, never below 0 for a day.
4. **`isShown`:** when something is left, when its question is closed, or when it is answered and `onDays` is empty. A question still to be asked is not shown, since the notice asks it.
5. **`numberToKeep(left)`:** null when `left == suggested`, else `left + onDays`. With a `CountedStart` never null, and with `start.shown` on top, since that answer is the month’s total.
6. **A `CountedStart` whose days are one day:** its meals are on that day already, so `left` is empty and `onDays` is what the answer added. When the student has a number for that day, there is no such line.

- [ ] **Step 1: Write the failing tests** in `MealDiaryTest`, on histories built by hand (`firstDay` 1, `lastDay` 24 December). `undated(14..17, m)` is a record, `dinners(15, 1)` a `DayMeal`.

| Test | Given | Expected |
| --- | --- | --- |
| `an added meal comes from the undated ones` | `undated(14..17, m(1, 2, 2))`, `dinners(15, 1)` | day 15 `entered m(0, 0, 1)`; `left m(1, 2, 1)`, `onDays m(0, 0, 1)` |
| `an added meal that was not undated is one more` | lunch scanned on 14, `lunches(16, 1)` | day 16 `entered m(0, 1, 0)`, no lines |
| `of two lines the one that ends first gives the meal` | `undated(14..18, m(0, 0, 1))`, `undated(18..21, m(0, 0, 1))`, `dinners(18, 1)` | the first has nothing left, the second `m(0, 0, 1)` |
| `the next line gives the next meal` | the same with `dinners(18, 2)` | nothing left in both, day 18 `total m(0, 0, 2)` |
| `a meal added and then scanned is one meal` | dinner scanned on 15, `dinners(15, 1)` | `scanned m(0, 0, 1)`, `entered` empty |
| `the last transaction counts when it shows more` | two dinners scanned on 15, `dinners(15, 1)` | `total m(0, 0, 2)` |
| `a calculated meal can be taken off` | lunch scanned and dinner calculated on 21, `dinners(21, 0)` | `total m(0, 1, 0)`, `counted m(0, 1, 1)`, `changed` has dinner |
| `a scanned meal can not be taken off` | lunch scanned on 21, `lunches(21, 0)` | `total m(0, 1, 0)` |
| `an entered meal goes before a calculated one` | one lunch `Calculated` and one `Entered` on 1, `lunches(1, 1)` | `calculated m(0, 1, 0)`, `entered` empty |
| `a changed number counts` | `undated(14..17, m(1, 2, 2))`, answer `m(0, 2, 3)` | `left m(0, 2, 3)`, `suggested m(1, 2, 2)`, shown |
| `an answer leaves other lines alone` | the same with `undated(18..20, m(0, 1, 0))`, and an answer for 14–18 too | the second line is unchanged, and the answer for 14–18 does nothing |
| `the number includes the meals on days` | `undated(14..17, m(0, 0, 2))`, `dinners(15, 1)`, answer `m(0, 0, 4)` | `left m(0, 0, 3)`, `suggested m(0, 0, 1)`; `numberToKeep(m(0, 0, 5))` is `m(0, 0, 6)`, `numberToKeep(m(0, 0, 1))` is null |
| `a meal beyond the number stays one more` | `undated(14..17, m(0, 0, 1))`, `dinners(15, 1)`, `dinners(16, 1)` | nothing left, `onDays m(0, 0, 2)`; with `numberToKeep(m(0, 0, 1))` as the answer, `left m(0, 0, 1)` |
| `a line is gone once its meals are on days` | `undated(14..17, m(0, 0, 1))` with and without `dinners(15, 1)` | not shown, shown |
| `a line down to nothing stays` | `undated(14..17, m(1, 2, 2))`, answer `NONE` | nothing left, shown; not shown with `dinners(15, 1)` |
| `two of a meal a day is the most` | lunch scanned on 14, `undated(14..17, m(1, 2, 2))` | `most m(8, 7, 8)` |
| `the first logged day takes from the line before it` | start of December up to 22, `shown m(0, 0, 1)`, answered `m(0, 4, 13)`: dinner scanned on 22, `undated(1..21, m(0, 4, 12))`, `lunches(22, 1)` | `left m(0, 3, 12)`, `most m(44, 43, 43)`, `numberToKeep(left)` is `m(0, 4, 13)` |
| `an open question has a line that is not shown` | the same start with `total = null` | nothing left, `suggested m(0, 4, 12)`, not shown; shown when closed, also with `lunches(10, 1)` |
| `the first of the month can be changed` | start up to 1, `shown m(0, 1, 0)`, answered `m(0, 2, 0)` | day 1 `scanned` and `entered m(0, 1, 0)`, line not shown; with `lunches(1, 1)` nothing `entered` and no line |

- [ ] **Step 2: Run `MealDiaryTest`.** Expected: it doesn’t compile.
- [ ] **Step 3: Implement `withEntries` and the types,** by the rules above.
- [ ] **Step 4: Run `MealDiaryTest`.** Expected: all pass.
- [ ] **Step 5: Commit** `feat(history): lay the numbers a student enters over the counted meals`

## Task 3: Calendar and streak from the diary

**Files:** modify `PeriodSummary.kt` and `MealStreak.kt` in `MAIN/history/domain/meals/`, `HistoryViewModel.kt`, and in `presentation/components/` `MonthCalendar.kt`, `UndatedMeals.kt`, `PeriodCard.kt` and `StreakCard.kt`, `MAIN/ui/theme/Color.kt`, both `strings.xml`; test `PeriodSummaryTest.kt`, `MealStreakTest.kt`, `HistoryViewModelTest.kt`, `UITEST/history/presentation/HistoryScreenTest.kt`.

**Consumes:** `MealDiary`, `DayMeals`, `UndatedLine`, `withEntries` from Task 2.

**Produces:**

```kotlin
data class CalendarDay(
    val date: LocalDate,
    val sources: DayMeals = DayMeals(),
    /** Undated meals that can be from this day. */
    val undated: MealBalance = MealBalance.NONE,
    /** The meals that may have been eaten this day without the app knowing. */
    val notKnown: Set<Meal> = emptySet(),
    val notes: Map<Meal, String> = emptyMap(),
) {
    val meals: MealBalance          // sources.total
    val notLogged: Set<Meal>        // every meal at 0, empty on a day without meals
    val isNotScanned: Boolean       // has meals, none of them scanned
    /** Null when it is what the app counts anyway. */
    fun numberToKeep(meal: Meal, count: Int): Int?
}

data class MonthSummary(
    val month: YearMonth,
    val days: List<CalendarDay>,
    /** The lines to show that have a day in the month. */
    val undated: List<UndatedLine>,
    /** The one still to be asked about, for this month. */
    val asked: UndatedLine? = null,
    override val total: MealBalance,
) : PeriodSummary

/** Days in a row with a meal. [scanned] of them have one from a last transaction, and that is the streak’s number. */
data class StreakDays(val days: LocalDateRange, val scanned: Int)
data class MealStreak(val current: StreakDays?, val best: StreakDays)

fun MealDiary.summaryOf(month: YearMonth): MonthSummary
fun MealDiary.summaryOf(year: Int): YearSummary
internal fun MealDiary.streakOn(today: LocalDate): MealStreak?
```

The rules:

- **Totals:** the meals on days in their own month, and what a line has left in the month its days end in.
- **`undated` of a day:** what is `left` in every line that covers it.
- **`notKnown`:** the meals `possible` that day. All three before `firstDay` and after `lastDay`. None on the `days` of a line whose number is known: `isAnswered`, or a `CountedStart` with a `total`.
- **Streak:** a run starts on a scanned day and goes on while the next day has any meal, wherever that comes from. Its number is its scanned days. The highest number is the best, the latest of equal ones. The last run is the current one when it ends yesterday or later. Null without a scanned day.

- [ ] **Step 1: Write the failing tests.** `MealStreakTest` gets `streak(21..24)`, which is `StreakDays` with every day scanned, and its records become `LastTransaction`. New in it:

| Test | Given | Expected |
| --- | --- | --- |
| `a calculated day keeps the streak but adds nothing` | scanned 18, 19, 20, 22, 23, 24, 25, calculated 21, today 25 | current and best `18..25` with 7 |
| `an added day joins two streaks` | scanned 21 and 23, `lunches(22, 1)` | `21..23` with 2 |
| `a day whose last meal is taken off ends the streak` | the first case with `lunches(21, 0)` | current and best `22..25` with 4 |
| `a streak starts on a scanned day` | `lunches(20, 1)`, scanned 21 and 22, today 22 | `21..22` with 2 |
| `an added day after the last scan keeps the streak` | scanned 21 and 22, `lunches(23, 1)`, today 24 | current `21..23` with 2 |
| `added days alone are no streak` | `lunches(21, 1)`, `lunches(22, 1)` | null |
| `more scanned days are better than more days` | scanned 1, added 2, 3 and 4; scanned 7 and 8 | best `7..8` with 2 |
| `a day before a top up is not scanned` | the second scans of Task 1 | best `21..22` with 1 |
| `a scan the next morning is in time` | lunch on 21 and on 22, each scanned at noon the next day, `counter` 100 and 103, `balance` `m(10, 20, 15)` and `m(10, 19, 15)`, today 23 | current `21..22` with 2 |

In `PeriodSummaryTest`:

| Test | Given | Expected |
| --- | --- | --- |
| `every day with a meal has all three places` | lunch on 17, `undated(16..18, m(0, 0, 1))` | day 17 `notLogged` breakfast and dinner, `undated m(0, 0, 1)`; day 16 `notLogged` empty |
| `a meal put on a day of the month before moves there` | `undated` 27 November to 2 December `m(0, 2, 1)`, `lunches` on 29 November | November total `m(0, 1, 0)`, December `m(0, 1, 1)`, the line in both |
| `a day without a scan is marked` | dinner calculated on 20, `lunches(21, 1)`, lunch scanned on 22 with `dinners(22, 1)` | `isNotScanned` on 20 and 21 only |
| `not known until the student says` | `possible` breakfast 14–17, `undated(14..17, m(0, 1, 0))`, with and without an answer `m(0, 2, 0)` | day 15 `notKnown` breakfast without it, empty with it |
| `nothing is known around the scans` | `firstDay` 9, `lastDay` 22, start of the month up to 9, `total = null` and answered | days 5 and 23 `notKnown` all three; day 5 empty once answered |
| `what the app counts is not kept` | dinner calculated on 21 | `numberToKeep(Dinner, 1)` null, `(Dinner, 0)` is 0, `(Lunch, 1)` is 1 |

- [ ] **Step 2: Run `MealStreakTest` and `PeriodSummaryTest`.** Expected: they don’t compile.
- [ ] **Step 3: Implement the domain part,** moving `summaryOf` and `streakOn` from `MealHistory` to `MealDiary`.
- [ ] **Step 4: Connect it.** `HistoryViewModel` calls `withEntries` with what `SavedHistory` holds, and keeps the `MealDiary`. `hasMealsEver` is whether any day has a meal or any line has something left, and `ShownPeriod.start` comes from the lines until Task 8. `StreakCard` shows `scanned` as the number and `days` as the dates. `MonthCalendar` draws a gray circle for every `notLogged` meal, so `MealColors.notEaten` becomes `notLogged`, and `history_not_eaten` becomes `history_not_logged`: “Not logged: %1$s”, in Serbian “Nije upisano: %1$s”. `UndatedMeals` gets only the lines with something left until Task 8, so it looks as before.
- [ ] **Step 5: Bring the older tests along.** `PeriodSummaryTest`’s blank places become gray ones, and `HistoryViewModelTest` and `HistoryScreenTest` build the new types.
- [ ] **Step 6: Run `history`, then compile the UI tests.** Expected: all pass.
- [ ] **Step 7: Commit** `feat(history): count streaks by scanned days and show every meal not logged`

## Task 4: Storage

**Files:** modify `HistoryEntities.kt`, `HistoryDao.kt`, `HistoryDatabase.kt` and `HistoryMappers.kt` in `MAIN/history/data/local/`, `MAIN/history/data/DefaultHistoryRepository.kt`, `MAIN/history/domain/repository/HistoryRepository.kt`, `TEST/fake/FakeHistoryRepository.kt`; create `shared/schemas/…HistoryDatabase/3.json` (Room writes it); test `HistoryDaoTest.kt`, `HistoryMigrationTest.kt` and `DefaultHistoryRepositoryTest.kt` in `HOST/history/data/`.

**Consumes:** `DayMeal`, `UndatedAnswer`, `MealNote`, `SavedHistory` from Task 2.

**Produces:**

```kotlin
// HistoryRepository. Each replaces what was kept before, and does nothing for a student who is gone.
/** A null [count] goes back to what the app counts. */
suspend fun setDayMeal(studentId: Long, date: LocalDate, meal: Meal, count: Int?)
/** A null [eaten] goes back to what the app counts. */
suspend fun answerUndated(studentId: Long, days: LocalDateRange, eaten: MealBalance?)
/** A null [text] deletes the note. */
suspend fun setNote(studentId: Long, date: LocalDate, meal: Meal, text: String?)
```

| Table | Columns | Primary key |
| --- | --- | --- |
| `day_meals` | `student_id`, `date`, `meal`, `count` | `student_id`, `date`, `meal` |
| `undated_answers` | `student_id`, `first_day`, `last_day`, `eaten_breakfast`, `eaten_lunch`, `eaten_dinner` | `student_id`, `first_day`, `last_day` |
| `meal_notes` | `student_id`, `date`, `meal`, `text` | `student_id`, `date`, `meal` |

Dates are text like `2026-12-22`, `meal` is the name of the enum value, and every `student_id` cascades like the one of `month_answers`. A row with a meal name the app doesn’t know is left out when reading. `StudentHistoryRow` gets the three as `@Relation`s, so they are read in the same transaction as the scans. One `@Transaction` function deletes the month answers and all three, and `deleteScans` and `startScansAnew` call it.

- [ ] **Step 1: Write the failing tests:**
  - `HistoryDaoTest`: each table keeps one row for its key and the later one wins; deleting one leaves the others; `deleteScans` and `startScansAnew` delete all three for that student and none of another’s, and never show the scans without them (the pattern of the tests for answers); `deleteCard` keeps them.
  - `HistoryMigrationTest`: `version three keeps everything from version two`, with a `month_answers` row added to the made-up rows, and the test from version 1 kept. `createVersionOne()` becomes `createVersion(version: Int)`. After each, one row of every new table can be written and read.
  - `DefaultHistoryRepositoryTest`: what is set comes back in `history(id)`; null removes it; a student who is gone changes nothing; after `deleteHistory` with a saved card and history on, the new history has none of it.
- [ ] **Step 2: Run `HistoryDaoTest`, `HistoryMigrationTest` and `DefaultHistoryRepositoryTest`.** Expected: they don’t compile.
- [ ] **Step 3: Implement,** with database version 3 and `AutoMigration(from = 2, to = 3)`. The fake keeps the three in memory and drops them with the history.
- [ ] **Step 4: Run them again.** Expected: all pass, and `3.json` is new while `1.json` and `2.json` are unchanged.
- [ ] **Step 5: Commit** `feat(history): store added meals and notes apart from the scans`, with `3.json`

## Task 5: View model

**Files:** modify `HistoryActions.kt` and `HistoryViewModel.kt` in `MAIN/history/presentation/`; create `MAIN/history/domain/model/NoteText.kt`; test `TEST/history/domain/model/NoteTextTest.kt`, `HistoryViewModelTest.kt`.

**Consumes:** `CalendarDay.numberToKeep`, `UndatedLine.numberToKeep`, the repository functions of Task 4.

**Produces:**

```kotlin
// HistoryActions, and in NoHistoryActions
/** [day] had [count] of [meal]. */
fun onSetMeals(studentId: Long, day: CalendarDay, meal: Meal, count: Int)
fun onNote(studentId: Long, date: LocalDate, meal: Meal, text: String)
/** [left] meals of [line] have no day. */
fun onAnswerUndated(studentId: Long, line: UndatedLine, left: MealBalance)

// NoteText.kt
const val NOTE_LENGTH = 200
/** The start of [text] that fits, never with half an emoji at its end. */
fun cutToNote(text: String): String
/** [text] without spaces around it, or null when nothing is left. */
fun noteToKeep(text: String): String?
```

- [ ] **Step 1: Write the failing tests:**
  - `NoteTextTest`: 201 letters become 200; 199 letters and an emoji (two `Char`s) become the 199 letters; `"  Bean soup \n"` becomes `"Bean soup"`; `" \n "` becomes null.
  - `HistoryViewModelTest`, on the fake: a dinner added through `onSetMeals` is in the month and in the year total; the same call with what the app counts leaves no row; an added dinner is in `streak.current.days` and not in `scanned`; `onNote` shows in `CalendarDay.notes`, survives `onSetMeals(…, 0)`, and is deleted by a blank text; `onAnswerUndated` on an ordinary line writes an `UndatedAnswer`, on one with a `start` a `MonthAnswer` with the month’s total, and with `suggested` on an ordinary line removes the row; each of the three with Ana’s id while Petar is shown changes only Ana.
- [ ] **Step 2: Run `NoteTextTest` and `HistoryViewModelTest`.** Expected: they don’t compile.
- [ ] **Step 3: Implement.** Each action launches one repository call, with `numberToKeep` and `noteToKeep` deciding what is stored. They work with history off too.
- [ ] **Step 4: Run them again.** Expected: all pass.
- [ ] **Step 5: Commit** `feat(history): add the actions for changing a day`

## Task 6: Calendar and streak card

**Files:** modify `MonthCalendar.kt`, `CalendarBand.kt`, `PeriodCard.kt` and `StreakCard.kt` in `MAIN/history/presentation/components/`, `HistoryScreen.kt`, `Color.kt`, both `strings.xml`; test `CalendarBandTest.kt`, `ContrastTest.kt`, `HistoryScreenTest.kt`.

**Consumes:** `CalendarDay`, `StreakDays`, `MealStreak` from Task 3.

**Produces:**

```kotlin
/** One of the two streaks on the card. */
internal enum class StreakHalf { Current, Best }

@Composable internal fun StreakCard(streak: MealStreak, today: LocalDate, shown: StreakHalf?, onShow: (StreakHalf?) -> Unit, modifier: Modifier = Modifier)
/** [highlight] is the streak shown, [names] what it is called: both names when the current one is the best. */
@Composable internal fun MonthCalendar(month: MonthSummary, today: LocalDate, openDay: LocalDate?, highlight: LocalDateRange?, names: List<String>, onOpenDay: (LocalDate) -> Unit, modifier: Modifier = Modifier)
internal fun bandEnds(date: LocalDate, days: LocalDateRange): Pair<Boolean, Boolean>
/** The highlight over a streak, and the circle of a scanned day in it. */
class StreakColors(val band: Color, val day: Color, val onDay: Color)
internal fun streakColors(scheme: ColorScheme): StreakColors
```

| String | English | Serbian |
| --- | --- | --- |
| `history_entered` | Entered by you | Uneto ručno |
| `history_not_scanned` | Not scanned | Nije očitano |
| `history_streak_rule` | A streak grows only on days you scan. Other days with a meal don’t break it. | Niz raste samo danima kada prisloniš karticu. Ostali dani sa obrokom ga ne prekidaju. |

What it looks like, as in the prototype:

- **A day** up to today is a button at least 48dp tall, without a band for undated meals. Put `clickable(role = Role.Button)` before `clearAndSetSemantics`, or the action is cleared too. A day after today is dimmed, not a button, and not read out. The open day has a 2dp ring in `primary` around its number.
- **Not scanned:** `isNotScanned` days have the old band’s color (`secondaryContainer`) as a rounded background of their own, 3dp in from the sides, with the ring around the dots that the band needed. Under the calendar, a small piece of that color and “Not scanned”, only in a month with such a day.
- **Highlight:** the streak’s days have `streakColors.band` behind them, joined within a week, rounded only where the streak starts and ends. A scanned day has a circle in `day` with its number in `onDay`; today keeps its own circle. A day not scanned keeps its background on top. The band is `flameColors(scheme, isLit = true).badge`, the circle is `0xFFB8433C` with white in light, `Tomato300` with `Neutral.T6` in dark.
- **Streak card:** each half is a button with its selected state, off without a streak. A tap shows that streak and opens the month it ends in, another tap hides it. While one is shown, the rule is under the two halves as plain text and a polite live region. It is kept like the questions (`rememberUnlessLeft`), with its student: another student starts without one.
- **A month without meals:** the text that stands there today, and the calendar under it instead of the number and the legend.

A day is read as “2026-12-15: Lunch ×1 · Dinner ×1 · Entered by you: Dinner · Not logged: Breakfast · Not scanned · Current streak”, each part only when it applies. Without meals it is “No meals”, or “not known” when it has `undated` or `notKnown` meals.

- [ ] **Step 1: Write the failing tests:**
  - `CalendarBandTest`: for a streak from 30 November to 9 December, it starts on 30 November and ends on 9 December; 1, 6 and 7 December neither start nor end it; a streak of one day does both.
  - `ContrastTest`: in both schemes `day` on `band` is at least `COMPONENT`, and `onDay` on `day` and `onSurface` on `band` at least `TEXT`.
  - `HistoryScreenTest`: `aDayUpToTodayIsAButton` (it has a click action; a day after today has none and isn’t read out), `aDayIsReadOutWithWhatTheStudentEntered` and `aDayIsReadOutAsNotScanned` (the parts above), `aDayWithoutMealsSaysSo`, `anUndatedDayIsReadOutAsNotKnown`, `theKeyIsOnlyInAMonthWithADayNotScanned`, `anEmptyMonthStillShowsItsDays` (“No meals”, and its days are buttons), `aTappedStreakShowsItsRuleAndOpensItsMonth` (then hidden by a second tap), `theOtherStudentStartsWithoutAStreakShown`.
- [ ] **Step 2: Run `CalendarBandTest` and `ContrastTest`.** Expected: they don’t compile.
- [ ] **Step 3: Implement.** Until Task 7, `HistoryScreen` only keeps the tapped day.
- [ ] **Step 4: Run them again and compile the UI tests.** Expected: all pass.
- [ ] **Step 5: Look at it** on the mock build, light and dark, in both languages: a month with a scanned, a calculated and an added day, and each streak shown.
- [ ] **Step 6: Commit** `feat(history): make the days of the calendar tappable and show a streak on them`

## Task 7: The day sheet

**Files:** create `DaySheet.kt`, `NoteField.kt` and `CountStepper.kt` in `MAIN/history/presentation/components/`; modify `HistoryScreen.kt`, `MonthStartDialog.kt` (its private stepper moves to `CountStepper.kt`), `MAIN/ui/components/PickerSheet.kt`, `MAIN/ui/platform/PlatformServices.kt`, `AndroidPlatformServices.kt`, `UITEST/TestPlatform.kt`, both `strings.xml`; test `HistoryScreenTest.kt`.

**Consumes:** `CalendarDay` (Task 3), `onSetMeals`, `onNote` and `cutToNote` (Task 5), the tapped day (Task 6).

**Produces:**

```kotlin
/** A bottom sheet, or a dialog with a Close button in a wide window. [PickerSheet] is one with a plain title. */
@Composable internal fun SheetOrDialog(title: @Composable () -> Unit, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit)

/** − [count] + for something read as [name], with each new count read out. The buttons are off at the ends of [range]. */
@Composable internal fun CountStepper(name: String, count: Int, range: IntRange, fewer: String, more: String, onChange: (Int) -> Unit)

@Composable internal fun NoteField(note: String?, mealName: String, onSave: (String) -> Unit)

@Composable internal fun DaySheet(day: CalendarDay, canGoEarlier: Boolean, canGoLater: Boolean, onStep: (Int) -> Unit, onSetMeals: (Meal, Int) -> Unit, onNote: (Meal, String) -> Unit, onDismiss: () -> Unit)

// DateFormatter: "Monday, 14 December", "Ponedeljak, 14. decembar"
fun weekdayDate(date: LocalDate): String
```

| String | English | Serbian |
| --- | --- | --- |
| `history_calculated` | Calculated | Izračunato |
| `history_undated_count` | %1$d undated | %1$d bez datuma |
| `history_day_not_known` | Not known | Nije poznato |
| `history_note_add` | Add note | Dodaj belešku |
| `history_note_edit` | Edit note: %1$s | Izmeni belešku: %1$s |
| `history_day_add` | Add to this day: %1$s | Dodaj na ovaj dan: %1$s |
| `history_day_remove` | Remove from this day: %1$s | Skloni sa ovog dana: %1$s |

How it behaves:

- **Open day:** the student’s id and the date, kept like `MonthQuestion`. It closes when another student is shown. The day comes from the month shown; while the arrow brings another month in, the last day stays until it is there.
- **Arrows:** `history_earlier` and `history_later`. Back is off on the first day of the earliest month (`canGoEarlier` of the month is false), forward is off today.
- **Under a meal’s name:** with meals, its sources in the order last transaction, calculated, entered, joined with “ · ”. At 0, the first that applies: “Entered by you” when the student set it, “2 undated”, “Not known”, else nothing.
- **Count:** from `sources.scanned` to 2. It goes on from what was tapped, without waiting for the database, until the day’s number changes.
- **Note:** only at 1 or more. A tap on it or on “Add note” turns it into a text field with the keyboard open, cut with `cutToNote`. What is being written survives a rotation. It is saved when it loses focus, when it leaves the screen for any reason, and when the app is left (`ON_STOP`), only if it changed. Key each field by student, date and meal, so what it saves goes to the day it was opened for.
- **Sheet:** opens fully (`skipPartiallyExpanded`) and stays above the keyboard. The day’s name is a heading and a polite live region.
- **`weekdayDate`** on Android: ICU’s `EEEEMMMMd` skeleton in UTC, with a capital first letter, like `monthYearText`. In `testPlatform` it is `"${date.dayOfWeek} $date"`.

- [ ] **Step 1: Write the failing tests** in `HistoryScreenTest`, with a December where 14 has two lunches (one scanned, one added) and a calculated dinner, 15 one undated breakfast, and 16 a dinner the student set to 0:

| Test | Checks |
| --- | --- |
| `aTapOpensTheDay` | its `weekdayDate` is the title; also in a month without any meal, where + reports 1 |
| `aDaySaysWhereItsMealsComeFrom` | “Last transaction · Entered by you”, “Calculated”; “1 undated” on 15, “Entered by you” on 16 |
| `scannedMealsCanNotBeTakenOff` | on 14, lunch has + off, and − works once and is then off |
| `twoQuickTapsAddTwo` | with a state that doesn’t change, + twice on 16 reports 1 and 2 |
| `aNoteIsOnlyThereWithAMeal` | “Add note” on 14, none on 16, and a stored note of 16 isn’t shown |
| `aNoteStaysOnItsDay` | a note is written on 14, then the arrow is tapped: reported once, for 14 |
| `aNoteIsSavedWhenTheSheetCloses` | back, and also leaving the tab |
| `aNoteIsSavedWhenTheAppIsLeft` | the lifecycle goes to `CREATED`: reported, and the field is still open after coming back |
| `theArrowsStopAtTheEnds` | off on the first day of the earliest month and today; across a month the month is opened |
| `anotherStudentClosesTheDay` | the sheet is gone, and the note goes to the first student |
| `anOpenDaySurvivesARotation`, `anOpenDayIsGoneAfterTheTabWasLeft` | as the questions do |

- [ ] **Step 2: Compile the UI tests.** Expected: they fail to compile.
- [ ] **Step 3: Implement,** `SheetOrDialog` and `CountStepper` first, so the profile picker and the question use them too.
- [ ] **Step 4: Compile the UI tests, and run them on an emulator** or another device without a card. Expected: all pass.
- [ ] **Step 5: Look at it** on the mock build: the keyboard over the sheet, the largest text size, a phone on its side, and TalkBack through one whole day.
- [ ] **Step 6: Commit** `feat(history): open a day to change its meals and write notes`

## Task 8: Undated lines

**Files:** rename `MonthStartDialog.kt` to `UndatedQuestion.kt`; modify `UndatedMeals.kt`, `PeriodCard.kt`, `HistoryScreen.kt`, `HistoryUiState.kt`, `HistoryActions.kt`, `HistoryViewModel.kt`, `MealHistory.kt`, both `strings.xml`; test `HistoryScreenTest.kt`, `HistoryViewModelTest.kt`, `MealHistoryTest.kt`.

**Consumes:** `UndatedLine`, `MonthSummary.undated` and `asked`, `onAnswerUndated`, `CountStepper`.

**Produces:**

```kotlin
/** The open question about a line: whose it is, its days, and what was picked so far. */
internal data class UndatedQuestion(val studentId: Long, val days: LocalDateRange, val left: MealBalance)   // with a Saver
@Composable internal fun UndatedMeals(lines: List<UndatedLine>, onAsk: (UndatedLine) -> Unit, modifier: Modifier = Modifier)
@Composable internal fun UndatedDialog(line: UndatedLine, left: MealBalance, onChange: (MealBalance) -> Unit, onSave: () -> Unit, onDismiss: () -> Unit)
// HistoryActions: replaces onAnswerMonth
fun onCloseQuestion(studentId: Long, month: YearMonth)
```

- **Lines:** every one in `MonthSummary.undated` is a button with an arrow and no piece of band. With something left it is “Undated, 14–17 Dec” with its meals, else “Meals, 14–17 Dec” with the calendar icon.
- **Question:** “How many unlogged meals, 14–17 Dec?” for every line, one meal at a time from 0 to `line.most`, starting at `line.left`. The notice opens the one in `asked`, starting at `line.suggested`.
- **“Use suggestion”** (`history_use_suggestion`, in Serbian “Vrati predlog”) is a text button with an undo icon under the three rows. It sets `line.suggested`, and is off when that is what stands there.
- **Saving** calls `onAnswerUndated(question.studentId, line, left)`. The question closes when another student or month is shown, or when no line has its days any more.
- **What goes:** `ShownPeriod.start`, `CountedStart.hasChoice`, `onAnswerMonth`, `MonthStartNotice`’s `MonthStart` parameter in favor of the line. `MonthStart.choices` stays, since it decides whether to ask.

- [ ] **Step 1: Write the failing tests:**
  - `HistoryScreenTest`: `everyUndatedLineOpensItsQuestion` (reports the line and the picked number); `theQuestionGoesOneByOneUpToTheMost` (with `most m(0, 2, 0)`, lunch stops at 2 and the others are off); `theSuggestionCanBeBroughtBack`; `aLineWithNothingLeftCanBeOpened`; `theNoticeStartsFromTheSuggestion`; `anotherStudentClosesTheQuestion`; and the tests of PR 28 for closing, saving and rotation, on the new action names.
  - `HistoryViewModelTest`: the tests of PR 28 through `onAnswerUndated` and `onCloseQuestion`. In Belgrade, a certain first line of a month (`scan` on 28 November and 5 December, as in `a new month in Belgrade is counted without a question until the tenth`) can be set to two lunches and to none, and stays in `undated` at none. In Novi Sad, an ordinary line keeps the student’s number after a later scan.
- [ ] **Step 2: Run `HistoryViewModelTest` and compile the UI tests.** Expected: they fail to compile.
- [ ] **Step 3: Implement, and remove what goes.**
- [ ] **Step 4: Run `history`, compile the UI tests and run them** as in Task 7. Expected: all pass.
- [ ] **Step 5: Commit** `feat(history): let every undated line be changed`

## Task 9: Documents and full check

**Files:** `docs/privacy-policy.md`, `AGENTS.md`, `README.md`, and in `docs/superpowers/specs/` `2026-12-22-meal-history-design.md`, `2026-12-24-meal-streaks-design.md` and `2026-12-25-unlogged-meals-design.md`.

- [ ] **Step 1: Privacy policy,** in both languages, with a new date. History keeps the meals the student adds or takes off and the notes they write, only on the phone. The trash in History deletes them with the history, and the one on the Card tab doesn’t. Notes can hold anything the student types.
- [ ] **Step 2: `AGENTS.md`.** In the layout and in “Saved cards and meal history”: `MealDiary` and the order last transaction, student’s number, calculated; the three tables and what deletes them; the calendar’s circles, the “Not scanned” background and the days that open; the streak’s number; every undated line opens. “A question keeps its subject” covers the open day and its note. The exceptions to “labels only” get the streak rule. Remove what is no longer true: blank places, the band, “any day with a dated meal” for streaks, and the row only “unless there is nothing to choose”.
- [ ] **Step 3: README and older designs.** The README’s line about history mentions notes. Each older design gets one line at the place that changed, with a link to the new one: days are not tappable and the band (history), what counts (streak), the numbers that can be picked (unlogged meals).
- [ ] **Step 4: Run all checks:** `./gradlew :shared:testAndroidHostTest :shared:compileCommonMainKotlinMetadata :androidApp:assembleDebugAndroidTest :androidApp:assembleMock`. Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 5: Commit** `docs(history): describe tappable days and notes`

## Before the Release

- On a phone with a real history: the update from the version before keeps the card, the scans and the answers.
- Add a meal by hand, eat it, scan it: it stays one meal and starts to count for the streak.
- A minified build with a placed widget, since the database changed.
- TalkBack, the largest text, light and dark, both languages.
