# Meal Streaks Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show a student's current and best streak of days with a meal in the History tab, under the month and under the year.

**Architecture:** A pure function works the streak out from the `MealHistory` that already exists, each time it is shown. `HistoryViewModel` puts it in `HistoryUiState`, and one new card shows it under `PeriodCard` in both pages. Nothing new is stored.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform (Material 3), kotlinx-datetime.

**Spec:** [2026-12-24-meal-streaks-design.md](../specs/2026-12-24-meal-streaks-design.md). Read it before starting.

## Global Constraints

- `AGENTS.md` (`CLAUDE.md` is a symlink to it) applies in full: tests first, all user-visible text in both string files, colors only in `ui/theme/Color.kt`, labels only, `commonTest` names in plain words without punctuation.
- Everything is in `commonMain`. No new storage, database version, permission or dependency.
- Only dated records count. `MealHistory.possible` and undated records never fill a day.
- The logic takes `today` as a parameter and never reads the clock.
- No streak on the Card tab or in the widget, no sharing, no notifications.
- Gradle needs JDK 17 (`JAVA_HOME`) and runs one build at a time.
- Work on `feat/streaks`, a branch on top of `feat/history`, which gets a pull request of its own stacked on the one of `feat/history` (decided with the user). The whole feature is one commit. Commit, push and open the pull request only once the user has seen it and says so. Never merge.

Paths below shorten `shared/src/commonMain/kotlin/st/misa/menzomat` to `MAIN` and `shared/src/commonTest/kotlin/st/misa/menzomat` to `TEST`. "Run `X`" means `./gradlew :shared:testAndroidHostTest --tests '*X*'`.

## Review Focus

1. **Midnight passes while History is open:** the streak holds through the new day and drops to 0 the day after, without a new scan. (Task 1)
2. **A forgotten scan:** a day whose meal is only undated breaks the streak, although the calendar shades it. (Task 1)
3. **A day with only a top-up:** the card was used but nothing was eaten, so the day does not count. (Task 1)
4. **A month without meals:** the streak card still shows under "No meals", since it belongs to the student. (Task 2)
5. **Large text:** the two halves go under each other and no word is cut. (Task 2)

---

### Task 1: The streak in the History state

**Files:**
- Create: `MAIN/history/domain/meals/MealStreak.kt`
- Modify: `MAIN/history/presentation/HistoryUiState.kt`, `MAIN/history/presentation/HistoryViewModel.kt` (in `shown()`)
- Test: `TEST/history/domain/meals/MealStreakTest.kt` (new), `TEST/history/presentation/HistoryViewModelTest.kt`

**Interfaces:**
- Consumes: `MealHistory.records`, `MealRecord.isDated`, `MealBalance.isEmpty`; the test helpers `m`, `december`, `numbers`, `scanOn` in `TEST/history/domain/meals/MealScans.kt`.
- Produces:

```kotlin
/** Days in a row with at least one meal known to be from that day. */
data class MealStreak(val current: Int, val best: Int)

/** Null without any dated meal. */
internal fun MealHistory.streakOn(today: LocalDate): MealStreak?

// HistoryUiState, last parameter. The same for every period, since it belongs to the student.
val streak: MealStreak? = null
```

- [ ] **Step 1: Write the failing tests of the function**

In `MealStreakTest`, with these helpers. 24 December 2026 is a Thursday.

```kotlin
private val thursday = december(24)
private fun historyOf(vararg records: MealRecord) = MealHistory(records.toList(), emptyList(), december(1), thursday)
private fun lunchOn(day: LocalDate) = MealRecord(day..day, m(0, 1, 0))
private fun lunchesOn(vararg days: Int) = historyOf(*days.map { lunchOn(december(it)) }.toTypedArray())
```

```kotlin
@Test fun `a run that ends today is the current streak`() =
    assertEquals(MealStreak(4, 4), lunchesOn(21, 22, 23, 24).streakOn(thursday))

@Test fun `today without a meal yet breaks nothing`() =
    assertEquals(MealStreak(3, 3), lunchesOn(21, 22, 23).streakOn(thursday))

@Test fun `a whole day without a meal ends the streak`() =
    assertEquals(MealStreak(0, 2), lunchesOn(21, 22).streakOn(thursday))

@Test fun `the best streak can be an older one`() =
    assertEquals(MealStreak(2, 3), lunchesOn(14, 15, 16, 23, 24).streakOn(thursday))

@Test fun `a single day is a streak of one`() =
    assertEquals(MealStreak(1, 1), lunchesOn(24).streakOn(thursday))

@Test fun `an undated meal fills no day`() {
    val dinner = MealRecord(december(22)..december(23), m(0, 0, 1))
    assertEquals(MealStreak(1, 2), historyOf(lunchOn(december(21)), lunchOn(december(22)), dinner, lunchOn(thursday)).streakOn(thursday))
    assertNull(historyOf(dinner).streakOn(thursday))
}

@Test fun `a day counts once however many meals it has`() =
    assertEquals(MealStreak(1, 1), historyOf(MealRecord(thursday..thursday, m(1, 2, 1))).streakOn(thursday))

@Test fun `a day without meals does not count`() =
    assertEquals(MealStreak(0, 1), historyOf(lunchOn(december(22)), MealRecord(december(23)..december(23), MealBalance.NONE)).streakOn(thursday))

@Test fun `there is no streak without meals`() = assertNull(historyOf().streakOn(thursday))

@Test fun `a streak goes on over the end of a month and of a year`() {
    val days = listOf(LocalDate(2026, 11, 30), december(1), december(31), LocalDate(2027, 1, 1), LocalDate(2027, 1, 2))
    assertEquals(MealStreak(3, 3), historyOf(*days.map(::lunchOn).toTypedArray()).streakOn(LocalDate(2027, 1, 2)))
}

@Test fun `a run after today is current since the date is from the card`() =
    assertEquals(MealStreak(2, 2), lunchesOn(23, 24).streakOn(december(20)))
```

And with real scans, through `mealHistory(scans, carriesOver = true)`:

```kotlin
private val monday = scanOn(december(21), numbers(21, m(0, 1, 0), counter = 100, balance = m(10, 20, 15)))
private val tuesday = scanOn(december(22), numbers(22, m(0, 1, 0), counter = 103, balance = m(10, 19, 15)))

private fun streakOf(vararg scans: SavedScan, today: LocalDate = thursday) =
    assertNotNull(mealHistory(scans.toList(), carriesOver = true)).streakOn(today)

@Test fun `a late scan brings the streak back`() {
    assertEquals(MealStreak(0, 2), streakOf(monday, tuesday))
    val late = scanOn(thursday, numbers(23, m(0, 1, 0), counter = 106, balance = m(10, 18, 15)))
    assertEquals(MealStreak(3, 3), streakOf(monday, tuesday, late))
}

@Test fun `a day that was not scanned breaks the streak`() {
    val wednesday = scanOn(december(23), numbers(23, m(0, 1, 0), counter = 106, balance = m(10, 18, 15)))
    assertEquals(MealStreak(1, 1), streakOf(monday, wednesday, today = december(23)))
}

@Test fun `a replacement card carries the streak on`() {
    val replacement = scanOn(december(23), numbers(23, m(0, 1, 0), counter = 3).copy(cardUid = "04BB"))
    assertEquals(MealStreak(3, 3), streakOf(monday, tuesday, replacement, today = december(23)))
}

@Test fun `a day with only a purchase does not count`() {
    val purchase = scanOn(december(23), numbers(23, m(0, 0, 0), counter = 105, balance = m(10, 24, 15), left = m(5, 0, 5)))
    assertEquals(MealStreak(2, 2), streakOf(monday, tuesday, purchase, today = december(23)))
}
```

- [ ] **Step 2: Run `MealStreakTest`.** Expected: it does not compile, `streakOn` is unresolved.

- [ ] **Step 3: Implement `MealStreak` and `streakOn` in `MealStreak.kt`**

Take the distinct days of the records that are dated and not empty, sorted, and split them into runs of days that follow each other. `best` is the longest run. `current` is the length of the last run if it ends on the day before `today` or later, else 0. The KDoc says that undated meals never fill a day, and why (days are never guessed).

- [ ] **Step 4: Run `MealStreakTest`.** Expected: PASS.

- [ ] **Step 5: Write the failing tests in `HistoryViewModelTest`**

```kotlin
// The streak

@Test
fun `the streak is the same for every period`() = runTest {
    histories(ana, firstDay = LocalDate(2026, 11, 30))
    history.histories.update { (own) -> listOf(own.copy(scans = own.scans + scan(today, today, id = 2, counter = 103))) }
    val viewModel = viewModel()
    assertEquals(MealStreak(1, 1), state(viewModel).streak)

    viewModel.onEarlier()
    assertEquals(MealStreak(1, 1), state(viewModel).streak)

    viewModel.onSelectMode(PeriodMode.Year)
    assertEquals(MealStreak(1, 1), state(viewModel).streak)
}

@Test
fun `each student has their own streak`() = runTest {
    val monday = LocalDate(2026, 12, 21)
    history.histories.value = listOf(
        History(ana, listOf(scan(today, today))),
        History(petar, listOf(scan(monday, monday), scan(today, today, id = 2, counter = 103))),
    )
    val viewModel = viewModel()
    assertEquals(MealStreak(1, 1), state(viewModel).streak)

    viewModel.onSelectStudent(petar.id)
    assertEquals(MealStreak(2, 2), state(viewModel).streak)
}

@Test
fun `the streak holds through the next day and ends after it`() = runTest {
    histories(ana)
    val viewModel = viewModel()

    viewModel.onToday(LocalDate(2026, 12, 23))
    assertEquals(MealStreak(1, 1), state(viewModel).streak)

    viewModel.onToday(LocalDate(2026, 12, 24))
    assertEquals(MealStreak(0, 1), state(viewModel).streak)
}

@Test
fun `a history that starts anew has no streak`() = runTest {
    history.histories.value = listOf(History(ana, listOf(scan(today, today, startsEmpty = true))))

    val state = state(viewModel())

    assertNotNull(state.period)
    assertNull(state.streak)
}
```

`a deleted history selects another student` already checks that nothing is left once the last history is deleted, since it compares the whole state.

- [ ] **Step 6: Run `HistoryViewModelTest`.** Expected: it does not compile, `streak` is unresolved.

- [ ] **Step 7: Add `streak` to `HistoryUiState`, and set it in `HistoryViewModel.shown()` to `history?.streakOn(today)`.** That runs on `io` already, and again for each new `today`.

- [ ] **Step 8: Run `HistoryViewModelTest` and `MealStreakTest`.** Expected: PASS.

---

### Task 2: The streak card

**Files:**
- Create: `MAIN/history/presentation/components/StreakCard.kt`, `MAIN/history/presentation/components/Flame.kt`
- Modify: `MAIN/ui/theme/Color.kt` (after `mealColors`), `MAIN/history/presentation/HistoryScreen.kt` (`Body`, `Period`), `shared/src/commonMain/composeResources/values/strings.xml` and `values-en/strings.xml`, `AGENTS.md`, `README.md`
- Test: `TEST/ui/theme/ContrastTest.kt`, `androidApp/src/androidTest/kotlin/st/misa/menzomat/history/presentation/HistoryScreenTest.kt` (compiled, not run)

**Interfaces:**
- Consumes: `MealStreak(current, best)` and `HistoryUiState.streak` from Task 1; `IconBadge` and `BadgeSize`, `countedText`.
- Produces:

```kotlin
// Color.kt
@Immutable
class FlameColors(val badge: Color, val outer: Color, val inner: Color)
internal fun flameColors(scheme: ColorScheme, isLit: Boolean): FlameColors

// Flame.kt: a circle of BadgeSize with the 24dp flame in it, decoration only
@Composable internal fun FlameBadge(isLit: Boolean, modifier: Modifier = Modifier)

// StreakCard.kt
@Composable internal fun StreakCard(streak: MealStreak, modifier: Modifier = Modifier)
```

- [ ] **Step 1: Write the failing color test in `ContrastTest`**

```kotlin
@Test
fun `the flame stands out on its badge in both schemes`() {
    listOf("light" to MenzomatLightColors, "dark" to MenzomatDarkColors).forEach { (name, scheme) ->
        val lit = flameColors(scheme, isLit = true)
        assertTrue(contrast(lit.badge, lit.outer) >= COMPONENT, "$name flame")
        assertTrue(contrast(lit.outer, lit.inner) >= 2.5, "$name inner flame")
        val out = flameColors(scheme, isLit = false)
        assertTrue(contrast(out.badge, out.outer) >= COMPONENT, "$name flame at zero")
    }
}
```

- [ ] **Step 2: Run `ContrastTest`.** Expected: it does not compile, `flameColors` is unresolved.

- [ ] **Step 3: Add `FlameColors` and `flameColors`.** Dark or light is told by the surface's luminance, as in `mealColors`, so the flame keeps its colors with wallpaper colors on.

| | badge | outer | inner |
|---|---|---|---|
| lit, light | `Isic.Tomato50` | `Isic.Tomato600` | `Isic.Khaki` |
| lit, dark | `Isic.Tomato900` | `Color(0xFFD9675F)` | `Isic.Khaki` |
| at 0, both | `scheme.surfaceContainerHighest` | `scheme.onSurfaceVariant` | the badge's color |

- [ ] **Step 4: Run `ContrastTest`.** Expected: PASS.

- [ ] **Step 5: Add the texts**

| Name | `values` | `values-en` |
|---|---|---|
| `history_streak` | `Niz` | `Streak` |
| `history_streak_best` | `Najduži niz` | `Best streak` |
| `history_days_one` | `%1$d dan` | `%1$d day` |
| `history_days_other` | `%1$d dana` | `%1$d days` |

- [ ] **Step 6: Write the UI tests in `HistoryScreenTest`**

Give the `state(...)` helper a last parameter `streak: MealStreak? = null` that it passes on.

```kotlin
@Test
fun theStreakIsUnderTheMonth() {
    show(state(streak = MealStreak(1, 23)))
    rule.onNodeWithText(string(Res.string.history_days_one, 1)).performScrollTo().assertIsDisplayed()
    rule.onNodeWithText(string(Res.string.history_days_other, 23)).performScrollTo().assertIsDisplayed()
}

@Test
fun theStreakIsUnderTheYear() {
    show(state(summary = year, streak = MealStreak(0, 23)))
    rule.onNodeWithText(string(Res.string.history_days_other, 0)).performScrollTo().assertIsDisplayed()
}

@Test
fun theStreakStaysInAMonthWithoutMeals() {
    show(state(summary = month(meals = emptyMap()), streak = MealStreak(0, 23)))
    rule.onNodeWithText(string(Res.string.history_streak_best)).performScrollTo().assertIsDisplayed()
}

@Test
fun thereIsNoStreakCardWithoutAStreak() {
    show(state(streak = null))
    rule.onNodeWithText(string(Res.string.history_streak)).assertDoesNotExist()
}
```

- [ ] **Step 7: Draw the flame in `Flame.kt`**

One `ImageVector` on a 24 by 24 grid with two filled paths, outer then inner, built with `ImageVector.Builder` and `addPathNodes`, remembered for its `FlameColors` and drawn with `Image` (an `Icon` would tint it in one color). The paths:

```
outer  M12.6 2C13 5.6 18.5 8.4 18.5 14.5A6.5 6.5 0 0 1 5.5 14.5C5.5 11.6 6.9 9.4 8.2 8C8.4 9.5 9 10.4 9.9 10.8C9.6 7.4 10.4 4.2 12.6 2Z
inner  M12.2 12.6C12.6 14.3 15 15.2 15 17.4A3 3 0 0 1 9 17.4C9 15.4 11.4 14.6 12.2 12.6Z
```

- [ ] **Step 8: Build `StreakCard`**

- The same `Card` as `PeriodCard`: `shapes.medium`, `surfaceContainerLow`, full width, `spacing.medium` inside.
- Two halves. Each is a badge, 12dp, then the label (`labelSmall`, `onSurfaceVariant`) above the days (`bodyLarge`), as in the app's `InfoRow`. Each half merges its semantics into one phrase.
- First half: `FlameBadge(isLit = streak.current > 0)`, `history_streak`, the current days. Second: `IconBadge(Icons.Rounded.MilitaryTech)`, `history_streak_best`, the best days. The days go through `countedText` with the number as its argument.
- A small `Layout` places the halves: next to each other at equal widths when the `maxIntrinsicWidth` of both fits in half the width less the gap, else under each other at full width. The gap is `spacing.medium`.

- [ ] **Step 9: Show it in `HistoryScreen`.** `Body` passes `state.streak` to `Period`, which puts `StreakCard` under `PeriodCard` in the same column when it is not null. So it is part of both pages and slides with them.

- [ ] **Step 10: Update the docs**

In `AGENTS.md`, a bullet after **Calendar** in "Saved cards and meal history":

> - **Streaks** (`MealStreak`, [the design](docs/superpowers/specs/2026-12-24-meal-streaks-design.md)): days in a row with at least one dated meal, worked out from the history each time and never stored, so a late scan or a corrected rule repairs them. A day known only through an undated meal breaks a streak, and so do weekends and holidays (decided with the user). The current one ends today or yesterday, else it is 0. It shows under the month and the year only: not on the Card tab or in the widget, and without sharing or rankings for now (decided with the user). The flame is the one two-color icon in the app, on purpose.

In `README.md`, the history line of the feature list becomes:

> - Meal history by month and year for the saved cards, with the current and the best streak, off until you turn it on

- [ ] **Step 11: Run the full checks, one at a time**

```bash
./gradlew :shared:testAndroidHostTest
./gradlew :shared:compileCommonMainKotlinMetadata
./gradlew :androidApp:assembleDebugAndroidTest
```

Expected: `BUILD SUCCESSFUL` for each. `StringResourcesParityTest` is part of the first.

- [ ] **Step 12: Look at it on a device**

Use the mock build (`AGENTS.md`, Working environment) with made-up cards only: turn history on, save the card, and replay it with last transactions on days in a row that end today, the counter going up each time. Check:

- the month and the year in light and dark, in Serbian and in English;
- the flame lit, and gray at 0 (a card whose last meal is three days old);
- font scale 2: the halves under each other, no word cut;
- a small screen: the page scrolls to the whole card, above the bottom bar;
- a swipe from month to year: the card slides with the page and does not jump.

Then delete the made-up card in the app, then its history, then its files.

- [ ] **Step 13: Show the user the screenshots and ask whether to commit and open the pull request.** Only on their yes, as one commit with the design and this plan:

```bash
git add AGENTS.md README.md docs/superpowers/specs/2026-12-24-meal-streaks-design.md docs/superpowers/plans/2026-12-24-meal-streaks.md shared/src androidApp/src/androidTest
git commit -m "feat(history): show the current and the best meal streak"
```

End the message with the session's attribution line. Then push `feat/streaks` and stack its pull request on the one of `feat/history`, titled like the commit.
