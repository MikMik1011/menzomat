# Tappable calendar days in History

26 December 2026. Approved the same day.

## What it does

Tapping a day in the History calendar opens it. There the student can write a note for each meal, add or remove meals, and see where each meal’s day comes from.

- **Why:** the days already look tappable, but a tap does nothing. With this, the calendar becomes a food diary that is also right for days without a scan.
- **Not included:** removing a meal of the last transaction, notes on undated meals, a list or search of notes, a mark in the calendar for days with a note, and backup or export.
- **Must not happen:** a day without a scan adds to the streak, a meal is counted twice, or the text of a note is lost without the student deleting it.

Items marked **(my call)** were proposed in this document and approved with it. The rest was decided in the conversation. This builds on [saved cards and meal history](2026-12-22-meal-history-design.md).

History is left out of phone backups, so notes are lost with a new phone or a reinstall. A scan can’t bring them back.

## The day sheet

A sheet slides up over the calendar, with a row for each meal and how many the student ate that day. The [prototype](2026-12-26-calendar-days-prototype.html) shows it working.

```
 <        Monday, 14 December         >

 ○  Breakfast                  -  0  +
    1 undated

 ●  Lunch                      -  2  +
    Scanned · Entered by you
    Bean soup, bread, cabbage salad

 ●  Dinner                     -  1  +
    Calculated
    Add note
```

- **Days that open:** every day up to today, also one without meals, so no day only looks tappable. Days after today stay dimmed and do nothing. **(my call)**
- **Arrows:** one day back or forward, from the first day of the earliest month History shows until today. The month behind the sheet follows. **(my call)**
- **Rows:** breakfast, lunch and dinner are always there, each with its count between − and +, as in the question about unlogged meals. Two of a meal share one row and one note, and show both sources. **(my call)**
- **− takes off:** one meal, added by hand or calculated. Only meals of the last transaction are locked, since everything else could be mistaken (decided with the user). It replaces an × at the end of the row, which the user didn’t find.
- **A meal at 0:** under its name stands how many undated ones could be from that day, as “2 undated”, or “Not known” when the scans don’t rule one out. When they do, there is no text. A 0 set by the student says “Entered by you”. All of them have the empty circle of the calendar. **(my call)**
- **Notes:** “Add note”, or the note itself, turns into a text field right there, up to 200 characters. There is no pencil, and at 0 neither shows (decided with the user). A Save button in the same box saves and closes it (decided with the user), in the main color, since a paler one looked disabled. It is also saved when the student taps beside the field, changes the day or closes the sheet. Clearing the text deletes the note. **(my call)**
- **Size of a day:** each week becomes at least 48dp tall, so days are easy to hit. The calendar gets slightly taller. **(my call)**

## Where a day comes from

Each meal in the sheet has one of three labels. The app already tells the first two apart while counting, so they also work for old scans. “Scanned” was “Last transaction” at first (changed at the user’s request on 28 December).

| Label | When | Streak |
| --- | --- | --- |
| Scanned | The last transaction of a scan shows the meal | The day counts |
| Calculated | Balance and left to buy show it was eaten, and only one day is possible | The day doesn’t count, but keeps the streak going |
| Entered by you | The student added it to that day | The day doesn’t count, but keeps the streak going |

- **Streak:** the number counts only days when a scan shows a meal as the last transaction. A day with only calculated or added meals adds nothing, but doesn’t break the streak. A day without meals ends it (decided with the user). An undated meal helps only once the student puts it on a day.
- **What follows from that:** 18–25 December can be a streak of 7, when the 21st wasn’t scanned. Adding a meal by hand can join two streaks into one, but only scanned days are in its number. A day also counts as not scanned when the card is used again before the scan, for example eating, topping up, and only then scanning. A scan the next morning, before the card is used, is still in time.
- **Streak card:** the calendar has no outline. Tapping the current or the best streak highlights its days in red, with a circle around each scanned one, and shows “A streak grows only on days you scan. Other days with a meal don’t break it.” Tapping again hides both (decided with the user). Each half opens the month of its streak. **(my call)** There is no info icon, so the two stay evenly split (decided with the user).
- **Days not scanned:** a day whose meals are all calculated or added by hand has the soft background that undated days had (the user’s idea). A small “Not scanned” key under the calendar explains it, only in months with such a day. **(my call)** A meal added to a scanned day shows as added only in the sheet.
- **One shape:** every meal is a round dot in its color, wherever its day comes from (the user’s idea, instead of diamonds for added meals).
- **No band for undated meals:** the calendar loses the band over the days they could be from (decided with the user). The list under the calendar still gives the dates and meals, and an open day shows “2 undated”. The list loses its small band too. A day in such a range without meals now looks like a day when nothing was eaten, until it is opened.
- **Empty circles:** a day with at least one meal always shows all three places, with a gray empty circle for each meal that isn’t logged (decided with the user). It no longer says the meal was certainly not eaten: the open day tells whether one is undated, not known, or ruled out by the scans. Days without any meal stay empty.
- **The 1st of a month:** when the question about unlogged meals can only mean that one day, its meals are also “Entered by you”. There − and + are kept as that day’s own number, and the question goes away, so they aren’t locked either. **(my call)**

## Changing the meals of a day

The student can add a breakfast, lunch or dinner to any day up to today, also when the scans show none, and take off every meal the last transaction doesn’t show (decided with the user). So for each meal of a day **the last transaction comes first, then the student’s number, then what the app calculates**. How it counts is my call:

- **Undated first:** when the day is in an undated range that still has that meal, one is taken from there and the total stays the same. If several ranges cover the day, a range between two scans that still has the meal by the app’s own number (of two, the first to end) goes before the one from before a month’s first scan, and the student’s answers never change which one it is.
- **Otherwise one more:** the totals of that month and year go up by one.
- **No meal twice:** the app keeps how many of a meal the student says the day had. A lunch added by hand and then read from the card stays one lunch. It changes to “Scanned” and counts for the streak. When a later scan finds undated meals over that day, the added one is taken from those.
- **− on an added meal:** it becomes undated again, or the total goes down.
- **− on a calculated meal:** it leaves the day and the totals. It doesn’t become undated, since the app saw no other day it could be from. If it was eaten on another day, the student adds it there with +.
- **Undoing −:** + right after brings the calculated meal back as “Calculated”. When the student’s number is what the app counts anyway, nothing is kept.
- **Limit:** + stops at two of the same meal on a day, with those from the card, since [two a day is the most a student can get](https://www.uns.ac.rs/index.php/studije/stud-servisi/stud-centar).
- **First logged day:** undated meals from before a month’s first scan can be from that day too, although their line ends the day before. A top-up can have hidden them there.
- **Undated line:** it counts down. Once all its meals are on days, the line disappears, also when the student changed its number, and − on one of those days brings it back (decided with the user).
- **Over a month’s end:** an undated range counts in the month it ends in, so a meal taken from it for an earlier day moves to its own month.
- **Other meals of that day:** an empty circle each, as on any day.

## Changing undated meals

Every undated line opens the same way as the one from before a month’s first scan (decided with the user): “How many unlogged meals, 14–17 Dec?”, with − and + from the app’s number. How it counts is my call:

- **Suggestion:** it opens with the student’s number, or with the app’s when they haven’t changed it. “Use suggestion” brings the app’s number back. When that is saved, nothing is kept, so a corrected counting rule applies again. Only the line from before a month’s first scan keeps its answer even then, as in PR 28.
- **Later scans:** a line covers the days between two scans, so a later scan makes a line of its own and leaves this one alone. The student’s number is kept by the line’s first and last day, apart from the scans. The app still works out its own number each time, but only as the suggestion. If an app update gives the line other days, the app’s number counts again.
- **Meals already on a day:** the question leaves them out, but the kept number includes them. So a meal put on a day comes out of the line, and goes back to it with −. A meal added to a day beyond that number stays one more, whatever is entered here later.
- **Down to nothing:** at 0, and with none of its meals on a day, the line stays as “Meals, 14–17 Dec”, as in PR 28, so it can be opened again. So does the line from before a month’s first scan after its question is closed. When some meals are already on days and the rest is set to 0, the line disappears too, since nothing is undated. − on one of those days brings it back, with “Use suggestion”.
- **Limits:** from 0 to two of a meal a day, less the ones already on those days.
- **Belgrade:** PR 28 offers only numbers that fit the card, often ten apart, and opens nothing when only one fits. Here − and + go one by one and every line opens, since that number can be mistaken too. The suggestion is still the one that fits.

## When something changes

The text of a note is kept until the student clears it or deletes the history, and shows only while its meal is at 1 or more. All of these are **my call**.

| What happens | Result |
| --- | --- |
| A later scan shows a meal the student already added | It is one meal, now from the card |
| The last transaction of a later scan shows more of a meal than the student said | The last transaction counts |
| − on a meal with a note | The meal is taken back. At 0 its note is hidden, and at 1 or more it is back with the same text (decided with the user) |
| A later scan or an app update calculates another number | The student’s number stays, so a meal taken off doesn’t come back. A note whose meal is gone is hidden as above |
| The same student’s card is scanned while the sheet is open | The sheet updates in place |
| Another student is shown, or the app goes to the Card tab | The sheet closes, and the note being written is saved |
| History is turned off | Notes and added meals can still be changed |
| The history is deleted | Its notes and added meals are deleted too, with the same question as today |
| The saved card is deleted, or replaced by a new one | Notes and added meals stay |

## Approaches

**Where a day opens.** Decided with the user: the first.

1. **A sheet over the calendar.** Opens right where the student is, on every screen size. Filling in many dinners is + and the arrow, again and again. It covers most of the calendar.
2. **A card under the calendar.** The calendar stays in sight, but with the streak card on top it starts below the screen on most phones, so a tap would seem to do nothing until the page scrolls.
3. **A page of its own.** More room than a few short notes need, and the calendar is gone. Not offered. **(my call)**

**How it is kept.** **(my call)**

1. **Apart from the scans, and added after the meals are counted. Chosen.** A corrected counting rule still corrects old months, and nothing the student enters changes what the card said.
2. **Save the counted meals and let the student edit them.** Simpler to edit, but a wrong rule would stay in old months for good. The history design ruled this out.

**How the streak counts.** Decided with the user after trying all three: the first.

1. **Scanned days count, other days with a meal don’t break it.** The number stays honest and rewards scanning, and one missed scan doesn’t wipe the streak. It can be smaller than its dates suggest.
2. **Every day with a meal counts.** Simplest to explain, but adding meals by hand raises it, so there is less reason to scan.
3. **Only scanned days.** Strictest. One missed scan ends the streak, even when the card shows a meal that day.

## For the builder

- **Where to start:** from PR [28](https://github.com/MikMik1011/menzomat/pull/28) with PR [18](https://github.com/MikMik1011/menzomat/pull/18) merged in. This needs the question about unlogged meals (28), the streak (18) and the hollow dots (23).
- **Storage:** three tables, all by student: how many of each meal the student says a day had (0 included), their numbers for undated lines (by first and last day), and the notes (by date). That is database version 3, with a migration. Version 4 adds to an answer how many of its meals the student put on the last day of its line, so that one of them that is scanned later is counted once. `month_answers` from PR 28 stays for the lines from before a month’s first scan. Read them in the same query as the scans and answers, and delete them in the same step.
- **Counting:** a counted meal has to keep its source, which is merged away today. The student’s numbers are applied by a function of their own after `mealHistory`: first the undated lines, then the days in order. It doesn’t read the clock.
- **Streak:** `streakOn` from PR 18 counts every day with a dated meal, calculated ones too. Those days now only keep the streak going, and its number is the days among them with a meal from the last transaction: `NewMeals.shown` and `mealsAtFirstScan`. `dateMeals` adds calculated meals of the same date to that record, so the two have to stay apart there. `MealStreak` needs that number beside its dates, since they can differ now. It is worked out after the student’s numbers are applied. It should reach students in the same release as the streak, or their streaks change later.
- **Empty circles:** this replaces a rule from `feat/history` that PR 23 also follows: a place stays blank when the meal could have been eaten without the app knowing. `CalendarDay.notEaten` becomes every meal missing on a day with meals, and `possible` is needed only for “Not known” in the sheet. It fits PR 28, where the first logged day already has empty circles for meals not logged.
- **The open day:** it survives a rotation but not leaving the tab, and belongs to its student, like the other questions in History.
- **Screen readers:** each day is a button, read with its date, its meals, which of them the student entered, the ones not logged, whether it wasn’t scanned, and the streak it is in while that is highlighted. − and + name their meal, and the new count is read out.
- **Backgrounds:** the band leaves the undated days in `MonthCalendar` and the lines in `UndatedMeals`. Its color goes on each day not scanned, one day at a time, also inside a highlighted streak. `bandEnds` can find the ends of that highlight. A screen reader still hears “not known” on a day in an undated range.
- **Everything in `commonMain`,** for iOS later. The sheet is Material’s, as in `PickerSheet`.
- **Also update:** the privacy policy (notes and added meals are kept on the phone and deleted with the history), `AGENTS.md`, the README, and the designs of the history (days are not tappable, undated ones have a band), the streak and the unlogged meals.

### Texts

| English | Serbian |
| --- | --- |
| Scanned | Očitano |
| Calculated | Izračunato |
| Entered by you | Uneto ručno |
| Add note | Dodaj belešku |
| 2 undated | 2 bez datuma |
| Not scanned | Nije očitano |
| Use suggestion | Vrati predlog |
| A streak grows only on days you scan. Other days with a meal don’t break it. | Niz raste samo danima kada prisloniš karticu. Ostali dani sa obrokom ga ne prekidaju. |
| Add to this day: Lunch (screen reader) | Dodaj na ovaj dan: Ručak |
| Remove from this day: Dinner (screen reader) | Skloni sa ovog dana: Večera |

“Undated”, “No meals” and “not known” exist already. A screen reader’s “Not eaten: Breakfast” becomes “Not logged: Breakfast”, in Serbian “Nije upisano: Doručak”.

### Tests, written first

- Adding a meal: from the undated ones first, one more otherwise, a range over a month’s end, overlapping ranges, the limit of two, and the first logged day.
- No meal twice: one added by hand and then scanned, found undated by a later scan, or answered in the question.
- Sources: each label, a day with several, and the 1st of a month.
- Streak: a day with only calculated or added meals adds nothing and doesn’t end it, a day whose last meal is taken off does, an added meal that joins two, a lunch before a top-up, and a scan the next morning. The highlight over a week’s and a month’s end.
- Empty circles: all three places on every day with a meal, also with undated or possible meals over it, and none on a day without.
- Undated lines: changed, back to the suggestion, with meals already on days, gone once all of them are and back with −, down to nothing, one more on a day after that, and unchanged by later scans. In both cities, and for the line from before a month’s first scan.
- Taking off: one of two added by hand, a calculated one that stays off after more scans, never one of the last transaction, and + right after leaves nothing behind.
- Notes: saving, clearing, hidden at 0 and back with the same text at 1, after − and after a scan or an app update takes the meal away.
- Storage: the migration from version 2, and deleting a history with and without a saved card.
- On a phone: light and dark, both languages, large text, TalkBack, and the keyboard over the sheet.
