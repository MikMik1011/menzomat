# Meal streaks: design

Date: 2026-12-24. Status: approved on 2026-12-24.

Items marked **(my call)** were proposed in this document and approved with it. Everything else was decided in the conversation. This builds on [saved cards and meal history](2026-12-22-meal-history-design.md).

## Intent

A streak in the History tab: how many days in a row a student has eaten in the canteen, and their best run so far. It should give students a reason to scan and open the app every day, be fun, and be something to compare with friends next to Menza XP.

## Goals

- The current streak and the best streak, above both the calendar and the year table.
- A number that only real meals can raise.

## Non-goals

- Sharing, rankings and leaderboards. Students compare by word of mouth for now; the rest comes later.
- The streak on the Card tab or in the home-screen widget.
- Notifications, streak freezes, and exceptions for weekends or holidays. A weekend at home breaks a streak, which is fine for a fun feature.

## What would make it a failure

- Counting a day the card did not prove.
- A streak that differs from what the calendar below it shows.

## Rules

- **A streak day** is a day with at least one dated meal, so a day with a colored dot in the calendar. How many meals does not matter. Opening the app, or scanning again without having eaten, adds nothing. **(my call)** **(changed on 2026-12-26: only days with a meal from a last transaction are in the number, and other days with a dated meal keep the streak going, see [the newer design](2026-12-26-calendar-days-design.md))**
- **A day that is not known breaks the streak**, just like a day without a meal. Undated meals never fill a day, also when their range covers it. **(my call)** This is harsh on someone who ate but did not scan, but it rewards scanning every day and keeps the rule that days are never guessed.
- **The current streak** is the run that ends today or yesterday. Today never breaks it, since the day is not over. If the last streak day is before yesterday, the current streak is 0. **(my call)**
- **A late scan can bring it back.** If it dates yesterday's meals, the days join up again. **(my call)**
- **The best streak** is the longest run in the whole history, the current one included. Of equally long ones it is the latest. **(my call)**
- **Whose it is:** the student's, like the history. A replacement card carries it on, and deleting the history deletes both numbers. Past months already in the history count from the start.
- **History turned off:** the numbers stay on show with the rest of the history. **(my call)**
- **A phone clock that is behind:** a run that ends after today counts as current, because the date comes from the card. **(my call)**

Examples, with today a Thursday:

| Days with a dated meal | Current | Best |
|---|---|---|
| Mon, Tue, Wed, Thu | 4 | 4 |
| Mon, Tue, Wed | 3 | 3 |
| Mon, Tue | 0 | 2 |
| Mon, Tue, Thu, with a dinner undated over Tue–Wed | 1 | 2 |
| Mon to Wed, then a week later Wed, Thu | 2 | 3 |

## Screen

A card of its own between the student and the switch between month and year, with two halves:

```
 (flame) Current streak  (medal) Best streak
         12 days                 23 days
         13–24 Dec               2–24 Mar
```

- It is the same in both views and for every month and year, since it belongs to the student and not to the period. **(my call)**
- It stays where it is, whatever is shown below it, and a swipe moves only the month and the year. **(decided with the user)**
- The calendar and the year table are as tall as they need. Under them the streak moved up and down with their height, and one height for both stretched the year next to a month with undated meals and pushed the streak off the screen.
- Under each number are the dates of the streak. **(decided with the user)** The year comes with them when it is not this year's, there are none without a current streak, and long dates wrap. **(my call)**
- The flame is a drawing of our own in two colors, chosen over Material's `LocalFireDepartment` and `Whatshot`: a Tomato flame with a Khaki one inside, on a light Tomato badge. At 0 the flame is gray, on a badge in the theme's surface tone (a pale teal in the light theme). It is the only two-color icon in the app, on purpose. The colors come from `Color.kt`, also in dark mode.
- The best streak has a medal, since Menza XP already uses the trophy. **(my call)**
- A history without any dated meal has no streak card. **(my call)**
- Labels only, with no motivating text. The Serbian texts are "Trenutni niz", "Najduži niz", "dan" and "dana". **(my call)**
- A screen reader reads each half as one phrase. The halves go under each other when large text does not fit side by side.

The flame, on a 24 by 24 grid:

```
outer  M12.6 2C13 5.6 18.5 8.4 18.5 14.5A6.5 6.5 0 0 1 5.5 14.5C5.5 11.6 6.9 9.4 8.2 8C8.4 9.5 9 10.4 9.9 10.8C9.6 7.4 10.4 4.2 12.6 2Z
inner  M12.2 12.6C12.6 14.3 15 15.2 15 17.4A3 3 0 0 1 9 17.4C9 15.4 11.4 14.6 12.2 12.6Z
```

## Approaches

Where it shows:

1. **Only in History. Chosen.** The smallest change, and it fills the space. A scan normally shows the Card tab, so students see their streak only when they open History.
2. **Also a flame beside the name on the Card tab.** Seen after every scan, but it takes width from the name. This was my recommendation.
3. **Also in the widget.** The strongest daily pull, but there is no room at small sizes and the layouts are settled.

How it is kept:

1. **Worked out from the meal history each time it is shown. Chosen (my call).** A late scan repairs it, a corrected counting rule also corrects old streaks, and deleting a history needs nothing extra. No new storage and no database migration.
2. **A saved counter, raised at each scan.** Cheap to read, but it could do none of that.

## Architecture

- A pure function in `history/domain/meals` takes a `MealHistory` and `today` and returns the first and the last day of the current and the best streak. It reads only dated records, never the clock and never `possible`.
- `HistoryViewModel` puts the result in `HistoryUiState`, next to the two periods. It is worked out where they are, off the main thread. A new day recalculates it, as `today` already comes in through `onToday`.
- A small composable in `history/presentation/components` shows it, using `IconBadge` for the medal, a badge of the same size for the flame, and colors from the theme. `HistoryScreen` places it above `ModeSwitch`, outside the pager.
- Everything is in `commonMain`, so iOS gets it too. A later Card tab, widget or shared picture can use the same function.

## Tests

Written first:

- The function: every row of the table above, one day, several meals in a day, an empty history, only undated meals, a run over a month's and a year's end, a run that ends after today, a replacement card.
- With scans: a late scan that dates yesterday's meal brings the streak back.
- `HistoryViewModel`: the same streak in both views and in an older month, it follows the selected student, it changes when the day does, and it is gone after the history is deleted.
- String parity, and the UI tests must compile. On a phone: light and dark, both languages, large text, 0 days and a small screen that scrolls.

## Also changes

- `CLAUDE.md`: the streak rules, in the section on saved cards and history.
- `README.md`: the feature list.

## Left to the builder

Names, which medal icon, the flame's dark-mode shades, spacing, and how the two halves go under each other.

## Size

A small change: one function, one card, four texts, and no storage. It is one commit on its own branch, `feat/streaks`, with a pull request stacked on the one of `feat/history`.
