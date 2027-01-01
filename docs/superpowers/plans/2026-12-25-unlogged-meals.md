# Unlogged Meals Implementation Plan

25 December 2026

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** At a month’s first scan, History adds the meals eaten before it as undated, and asks the student where the card can’t give the exact number.

**Architecture:** A pure function reads one scan’s numbers and returns the totals that fit the card. `mealHistory` uses it at the first scan of a month, together with the student’s saved answer. Answers live in a new database table, apart from the scans. History shows a notice on the month, and a dialog with − and +.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform (Material 3), Room 3.0.3, kotlinx-datetime.

**Spec:** [Unlogged meals in History](../specs/2026-12-25-unlogged-meals-design.md)

| Task | Result |
| --- | --- |
| 1. The totals that fit | The rule for both cities, tested |
| 2. Counting | History adds the meals, or marks the month as open |
| 3. Saved answers | Answers survive a restart and an app update |
| 4. From answer to screen | The History screen’s data and actions |
| 5. Notice and dialog | What the student sees |
| 6. Documents and full check | Privacy policy, `AGENTS.md`, all checks |

## Global Constraints

- Work on `feat/unlogged-meals`, the branch that is checked out. It holds `feat/history` and PR 27.
- `AGENTS.md` applies in full: tests first, texts in both string files, `internal` implementation classes, test names in `commonTest` without punctuation.
- History never adds a meal that neither the card shows nor the student entered.
- The logic never reads the clock. Days are in `CARD_TIME_ZONE`.
- SQL runs on SQLite 3.18: no `ON CONFLICT DO UPDATE`, `RETURNING` or window functions.
- Never commit real card data. The numbers below are made up or already in the spec.
- Gradle needs JDK 17 and runs one build at a time.

`MAIN` is `shared/src/commonMain/kotlin/st/misa/menzomat`, `TEST` is `shared/src/commonTest/kotlin/st/misa/menzomat` and `HOST` is `shared/src/androidHostTest/kotlin/st/misa/menzomat`. “Run `X`” means `./gradlew :shared:testAndroidHostTest --tests '*X*'`. `m(b, l, d)` is breakfasts, lunches and dinners, as in `MealScans.kt`.

## Review Focus

1. **A student who only gets lunch, with 0 breakfasts left:** they can bring the suggestion down to 0. (Task 1)
2. **Another card is scanned while the question is open:** the answer never lands on the other student. (Task 5)
3. **The first scan is on the 1st:** the meals get that day, not a range of one day marked undated. (Task 2)
4. **An old card scanned after its replacement in the same month:** nothing is counted twice. (Task 2)
5. **A history is deleted and started again:** the old answer doesn’t come back. (Task 3)

## Task 1: The totals that fit the card

**Files:** create `MAIN/history/domain/meals/MonthStart.kt`, test `TEST/history/domain/meals/MonthStartTest.kt`.

**Produces:**

```kotlin
/** What one scan says was eaten in its month, up to its last transaction on [upTo]. */
data class MonthStart(
    val month: YearMonth,
    val upTo: LocalDate,
    /** What the last transaction shows, counted on [upTo] already. */
    val shown: MealBalance,
    /** The totals the student can pick for each meal, lowest first, [shown] always among them. */
    val choices: Map<Meal, List<Int>>,
    /** The lowest total that fits the card. */
    val suggested: MealBalance,
    /** False when another total could be right too. */
    val isCertain: Boolean,
)

internal fun monthStart(numbers: ScanNumbers, carriesOver: Boolean, hasTenDayPeriods: Boolean): MonthStart?
```

The rule, for each meal:

- `all = days in the month - left to buy - balance`, and `most = 2 * upTo.day`.
- The totals that fit are `all - 10 * k` for `k` from 0 to the periods already over, kept only from `shown` to `most`. Periods over: 0 until the 10th, 1 until the 20th, then 2. Always 0 without ten-day periods.
- `suggested` is the lowest that fits, or `shown` when none does.
- `choices` are `shown` and the totals that fit, without repeats. Where meals carry over, they are every number from `shown` to `most`.
- `isCertain` is true when meals don’t carry over, no meal has more than one total that fits, and no meal with 0 left to buy and 0 on the card has a total above `shown`: that can be a student who doesn’t get that meal, so only they can say.
- Null when the balance month, left to buy or the last transaction can’t be read, or the last transaction is from another month.

* [x] **Step 1: Write the failing tests.** December has 31 days. Rows marked “lunch” give lunch numbers only.

| Test name | Scan | Expected |
| --- | --- | --- |
| `the total is what was bought and is not on the card` | Novi Sad, 24th, last `m(0,1,0)`, balance `m(0,0,1)`, left `m(31,26,15)` | suggested `m(0,5,15)`, shown `m(0,1,0)`, not certain, lunch choices 1..48 |
| `until the tenth one total fits in Belgrade` | 10th, last `m(0,1,0)`, balance `m(0,2,10)`, left `m(31,21,21)` | suggested `m(0,8,0)`, certain |
| `ten meals nobody bought may have expired` | Belgrade, 16th, lunch: last 1, balance 5, left 11 | choices 1, 5, 15, suggested 5 |
| `a total below zero does not fit` | Belgrade, 15th, last `m(1,1,1)`, balance `m(2,2,2)`, left `m(21,21,21)` | suggested `m(8,8,8)`, certain |
| `two periods can have expired from the twenty first` | Belgrade, lunch: last 0, balance 0, left 11, on the 20th and on the 21st | choices 0, 10, 20 on both; on the 20th 0 is there only because it is shown, and suggested is 10; on the 21st suggested is 0 |
| `on the eleventh the first ten can have expired` | Belgrade, lunch: last 0, balance 0, left 21, on the 10th and on the 11th | suggested 10, then 0 |
| `more than two a day does not fit` | Belgrade, 3rd, last `m(0,1,0)`, balance `m(0,9,0)`, left `m(0,21,31)` | breakfast choices 0, suggested `m(0,1,0)`, certain |
| `someone who only gets lunch can go down to none` | Belgrade, 25th, breakfast: last 0, balance 0, left 0 | choices 0, 11, 21, 31, suggested 11 |
| `a meal the student may not get is never certain` | Belgrade, 12th, last `m(0,1,0)`, balance `m(0,5,10)`, left `m(0,21,21)` | breakfast choices 0 and 21, suggested `m(21,5,0)`, not certain |
| `the days of the month count` | Belgrade, 5 November, lunch: last 1, balance 6, left 20 | suggested 4 |
| `numbers that cannot be read say nothing` | balance month, left to buy, last transaction or its date missing; last transaction on 30 November with balance month December | null each time |

Add `every way of buying in tens leaves the real total among the choices`: for months of 28, 30 and 31 days, go through every purchase of 0, 10, 20 or 30 in the first two periods and 0 to all single meals from the 21st. Left to buy falls to at most `days - 10` on the 11th and `days - 20` on the 21st. For every number eaten up to two a day, scanned on the 10th, 20th and 28th, the number eaten is in `choices`, and `suggested` is never above it.

- [x] **Step 2: Run `MonthStartTest`.** Expected: it doesn’t compile, `monthStart` is missing.
- [x] **Step 3: Implement `monthStart`.** Move `PERIOD_STARTS` in `MealsBetween.kt` from private to internal and use it for the periods over.
- [x] **Step 4: Run `MonthStartTest`.** Expected: PASS.
- [x] **Step 5: Commit** `feat(history): work out the meals before a first scan`.

## Task 2: Counting them in History

**Files:** modify `MAIN/history/domain/model/SavedHistory.kt` and `MAIN/history/domain/meals/MealHistory.kt`, test `TEST/history/domain/meals/MealHistoryTest.kt`.

**Consumes:** `monthStart` and `MonthStart` from Task 1.

**Produces:**

```kotlin
/** What the student said was eaten in [month] up to its first scan. [eaten] is null when they closed the question. */
data class MonthAnswer(val month: YearMonth, val eaten: MealBalance?)        // SavedHistory.kt

/** [total] is null while the student has not answered. */
data class CountedStart(val start: MonthStart, val total: MealBalance?)      // MealHistory.kt

data class MealHistory(/* as now */, val starts: List<CountedStart> = emptyList())

internal fun mealHistory(
    scans: List<SavedScan>, carriesOver: Boolean, hasTenDayPeriods: Boolean,
    answers: List<MonthAnswer> = emptyList(), zone: TimeZone = CARD_TIME_ZONE,
): MealHistory?
```

A readable scan starts a month when no earlier readable scan of any card has the same balance month, and one of these holds:

- It is the very first readable scan and not `startsEmpty`. This one needs an answer unless every meal has a single choice.
- It has an earlier scan of the same card from an older balance month, except the month right before where meals carry over. This one needs an answer only when it isn’t certain.

The total is the answer, or `suggested` when no answer is needed. A closed question keeps the month in `starts`, with `isClosed` and no total, so it can still be answered. The total minus `shown`, never below 0, becomes a `MealRecord` from the 1st to `upTo`. Each meal in it also becomes a `PossibleMeal` over those days, so the calendar doesn’t call it skipped.

- [x] **Step 1: Write the failing tests.** The first three share three Novi Sad scans in December: on the 22nd (last `m(0,0,1)`, balance `m(0,0,1)`, left `m(31,27,17)`), the 23rd (last `m(0,0,2)`, balance `m(0,0,1)`, left `m(31,27,15)`) and the 24th (last `m(0,1,0)`, balance `m(0,0,1)`, left `m(31,26,15)`), with a rising counter.
  - `a first scan asks about its month`: one start with a null total and suggested `m(0,4,13)`; the records are only the dated ones, 4 meals.
  - `an answer adds the rest without a day`: answer `m(0,4,13)`; a record for 1 to 21 December with `m(0,4,12)`, and `summaryOf` December gives `m(0,5,15)`.
  - `a closed question adds nothing and can still be answered`: `eaten = null`; the start is not open, 4 meals.
  - `an answer below the meals shown adds nothing`: answer `m(0,0,0)`; 4 meals.
  - `a new month in Belgrade is counted without a question until the tenth`: a scan on 28 November, then one on 5 December (last `m(0,1,0)`, balance `m(0,6,0)`, left `m(31,21,31)`); a record for 1 to 4 December with `m(0,3,0)` and total `m(0,4,0)`.
  - `a new month in Belgrade asks after the tenth`: the second scan is on 16 December (last `m(0,1,0)`, balance `m(0,5,0)`, left `m(21,11,21)`); null total.
  - `a month after one that was scanned asks nothing where meals carry over`: Novi Sad, 28 November and 3 December; no start in December.
  - `a month after a gap asks where meals carry over`: Novi Sad, 28 October and 3 December; a start in December.
  - `a replacement card and a history started anew ask nothing`: no starts.
  - `an old card scanned after its replacement counts nothing twice`: Belgrade, the old card on 28 November, its replacement and then the old card in December; no starts in December.
  - `meals before a first scan on the first are from that day`: first scan on 1 December, last `m(0,1,0)`, balance `m(0,8,0)`, left `m(31,21,31)`, answer `m(0,2,0)`; one record, 1 December, `m(0,2,0)`.
- [x] **Step 2: Run `MealHistoryTest`.** Expected: it doesn’t compile, `answers` is missing.
- [x] **Step 3: Implement it.** Add the month’s record after the dated ones of the same scan.
- [x] **Step 4: Run `MealHistoryTest`, then `history.domain`.** Expected: PASS, with no existing test changed.
- [x] **Step 5: Commit** `feat(history): count the meals before a month's first scan`.

## Task 3: Saved answers

**Files:** modify `HistoryEntities.kt`, `HistoryDao.kt`, `HistoryDatabase.kt` and `HistoryMappers.kt` in `MAIN/history/data/local/`, `MAIN/history/domain/repository/HistoryRepository.kt`, `MAIN/history/data/DefaultHistoryRepository.kt` and `TEST/fake/FakeHistoryRepository.kt`. Create `shared/schemas/st.misa.menzomat.history.data.local.HistoryDatabase/2.json` (generated) and `HOST/history/data/local/HistoryMigrationTest.kt`. Test `HistoryDaoTest` and `DefaultHistoryRepositoryTest`.

**Consumes:** `MonthAnswer` from Task 2.

**Produces:**

```kotlin
// SavedHistory.kt
data class SavedHistory(val scans: List<SavedScan>, val answers: List<MonthAnswer>)

// HistoryRepository, in place of scans(studentId): a delete changes both, so they are read as one
fun history(studentId: Long): Flow<SavedHistory>
/** Replaces an earlier answer for the same month. */
suspend fun answer(studentId: Long, answer: MonthAnswer)

// Entity, table month_answers, primary key (student_id, month), foreign key to students with CASCADE
internal data class MonthAnswerEntity(val studentId: Long, val month: String /* 2026-12 */,
    @Embedded("eaten_") val eaten: MealColumns?)

// HistoryDao
fun history(studentId: Long): Flow<StudentHistoryRow>      // the scans and the answers, in one transaction
suspend fun putMonthAnswer(answer: MonthAnswerEntity)      // @Insert, OnConflictStrategy.REPLACE
suspend fun deleteMonthAnswers(studentId: Long)
```

- [x] **Step 1: Write the failing tests.**
  - `HistoryDaoTest`: `an answer replaces the one before`; `a closed question is kept without numbers`; `deleting the scans deletes the answers`; `starting the scans anew deletes the answers`; `deleting the card keeps the answers of a history`.
  - `DefaultHistoryRepositoryTest`: `an answer is read back`; `a deleted history does not bring its answers back` with history on; `an answer for a student who is gone does nothing`.
  - `HistoryMigrationTest`, with `BundledSQLiteDriver` and without Room’s own test helper, which doesn’t run in the Android host tests: `version two keeps the students cards and scans`. Create version 1 from the committed `1.json`, insert one row in each table, let Room open the file, which migrates and validates it, and read the rows back.
- [x] **Step 2: Run the three classes.** Expected: they don’t compile.
- [x] **Step 3: Implement it.** `version = 2` with `AutoMigration(from = 1, to = 2)`. `deleteScans` and `startScansAnew` also delete the answers, in the same transaction. The repository reads through `readAgainAfterFailure` and writes through `write`, like the rest.
- [x] **Step 4: Run the three classes.** Expected: PASS, and `2.json` exists. `1.json` is unchanged.
- [x] **Step 5: Commit** `feat(history): save what the student answers about a month`, with `2.json`.

## Task 4: From the answer to the screen

**Files:** modify `HistoryUiState.kt`, `HistoryActions.kt` and `HistoryViewModel.kt` in `MAIN/history/presentation/`, test `TEST/history/presentation/HistoryViewModelTest.kt`.

**Consumes:** `CountedStart` from Task 2, `history` and `answer` from Task 3.

**Produces:**

```kotlin
data class ShownPeriod(/* as now */, /** Only in a month whose meals before the first scan are known or asked for. */
    val start: CountedStart? = null)

// HistoryActions
/** [eaten] is null when the question is closed for good. */
fun onAnswerMonth(studentId: Long, month: YearMonth, eaten: MealBalance?)
```

- [x] **Step 1: Write the failing tests.**
  - `a month that needs an answer carries the question`: `monthPeriod.start` has a null total, and `yearPeriod.start` is null.
  - `an answer adds its meals to the month and the year`: both totals grow by the same number.
  - `a closed question can still be answered`: `start` is not open, and an answer then adds its meals.
  - `an answer goes to the student it was about`: Ana’s question is answered after Petar was selected; Petar’s months don’t change.
- [x] **Step 2: Run `HistoryViewModelTest`.** Expected: it doesn’t compile.
- [x] **Step 3: Implement it.** `mealsOf` passes the answers on with the scans, filtered as now. `periodOf` picks the start of the shown month.
- [x] **Step 4: Run `HistoryViewModelTest`.** Expected: PASS.
- [x] **Step 5: Commit** `feat(history): pass a month's question to the screen`.

## Task 5: The notice and the dialog

**Files:** create `MonthStartDialog.kt` and `components/DaysText.kt` in `MAIN/history/presentation/`. Modify `MAIN/ui/components/ConfirmDialog.kt`, `HistoryScreen.kt`, `components/PeriodCard.kt`, `components/UndatedMeals.kt`, `components/RememberUnlessLeft.kt`, and both `strings.xml`. Test `HistoryScreenTest.kt` and `ConfirmDialogTest.kt` in `androidApp/src/androidTest`.

**Consumes:** `ShownPeriod.start` and `onAnswerMonth` from Task 4.

**Produces:** `ConfirmDialog` takes `content: (@Composable () -> Unit)? = null`, shown between the title and the buttons, inside the part that scrolls. On a low window, such as a phone on its side, a dialog with content leaves out its icon, so that the rows fit.

| Key | Serbian | English |
| --- | --- | --- |
| `history_start_notice` | Obroci, %1$s | Meals, %1$s |
| `history_start_enter` | Unesi | Enter |
| `history_start_question` | Koliko neupisanih obroka, %1$s? | How many unlogged meals, %1$s? |
| `history_start_change` | Izmeni | Change |
| `history_fewer` | Manje, %1$s | Fewer, %1$s |
| `history_more` | Više, %1$s | More, %1$s |

The range comes from `daysText`, so all three places read alike: “1–21 Dec”, or the date when it is one day. The last two are the descriptions of − and +, with the meal’s name. Save, Cancel and the notice’s close button reuse `card_save_confirm`, `delete_data_cancel` and `error_dismiss`.

- **Notice:** neutral `Notice` between the month’s arrows and its card, only while `total` is null. “Enter” opens the dialog. The x calls `onAnswerMonth(..., null)`.
- **Dialog:** `ConfirmDialog` with one row per meal: name, −, number, +. It starts at `total`, or `suggested` without one. − and + step through `choices` and are off at the ends. Buttons are at least 48 dp.
- **Undated line:** the range of a known `start` can be tapped to open the dialog again, with `history_start_change` as its click label.
- **Its subject:** the dialog remembers the student’s id and the month with `rememberUnlessLeft`, and shows only while that student’s month is on screen.

* [x] **Step 1: Write the UI tests.**
  - `aMonthWithAQuestionOffersToEnterIt`, `closingTheQuestionSaysSo` (calls `answer 1 2026-12 null`).
  - `savingSendsTheSuggestedMeals` and `plusGoesToTheNextTotalThatFits`: with choices 1, 5 and 15 and suggested 5, + shows 15 and is then off.
  - `cancellingKeepsTheNotice`, `theUndatedLineOpensTheQuestionAgain`.
  - `anotherStudentClosesTheQuestion`: the state changes to Marko while the dialog is open; the dialog is gone and nothing was sent.
  - `theQuestionFitsWithLargeText`: at font scale 2 both buttons are on screen and no word is broken.
* [x] **Step 2: Build them:** `./gradlew :androidApp:assembleDebugAndroidTest`. Expected: it doesn’t compile.
* [x] **Step 3: Implement the texts, the dialog, the notice and the tap.**
* [x] **Step 4: Run the UI tests** without a phone on Robolectric plus `StringResourcesParityTest`. Expected: PASS, except the known `flingingALineToItsEndDoesNotLeaveTheTab`.
* [x] **Step 5: Commit** `feat(history): ask for the meals before a month's first scan`.

## Task 6: Documents and the full check

**Files:** modify `AGENTS.md`, `README.md`, `docs/privacy-policy.md` and `docs/superpowers/specs/2026-12-22-meal-history-design.md`. Create copies of the design and this plan in `docs/superpowers/specs/` and `docs/superpowers/plans/`.

- [x] **Step 1: Privacy policy,** in both languages, with a new date: History also keeps the number of meals the student enters for a month. The trash icon in History deletes it. Say the same in the README’s Privacy part.
- [x] **Step 2: `AGENTS.md`:** the counting rule and when it asks, the `month_answers` table and database version 2, the `content` slot of `ConfirmDialog`, and the open checks below next to “Not yet proven on real cards”. Correct “The first scan” in the old design.
- [x] **Step 3: Run the full checks:** `./gradlew :shared:testAndroidHostTest :shared:compileCommonMainKotlinMetadata :androidApp:assembleDebugAndroidTest :androidApp:assembleMock`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Look at it** in the mock build with made-up dumps: both cities, light and dark, Serbian and English, largest text, phone on its side, TalkBack on the dialog. Install it over the build from before, so the database update runs on a phone too.
- [x] **Step 5: Commit** `docs: describe unlogged meals`.

## Before the release

- [ ] One Belgrade card in early January: left to buy starts at 31, and meals bought ahead after the 27th lower January’s left to buy. If they don’t, ask by the 10th too.
- [ ] One Belgrade card just after the 11th or 21st: the day left to buy falls.
- [ ] One card of a student who only gets lunch: what it holds for breakfast and dinner.
