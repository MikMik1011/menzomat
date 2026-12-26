# Saved cards, meal history and statistics: design

Date: 2026-12-22. Status: meal history and saved cards approved on 2026-12-22. The meals before a month's first scan were added on 2026-12-25, in [a design of their own](2026-12-25-unlogged-meals-design.md).

Items marked **(my call)** were not discussed and are proposals. Everything else was decided in the conversation.

## Intent

Two things that work alone and better together:

- **Saved cards.** People scan their friends' cards, and each scan replaces the card before it, on the Card tab and in the widget. Saving a card keeps that person's latest card, so it can be opened again without scanning it.
- **Meal history.** Students want to follow their canteen use by day and by month. While history is on, every scan of a saved card also saves its numbers, and the app works out what was eaten between scans.

Saving a card is the only thing asked per card. History is one switch on top of it: on or off for all saved cards. Nothing is saved for a card until the user says so for that card.

| | History off | History on |
|---|---|---|
| **Card not saved** | shown until the next scan, as today | the same |
| **Card saved** | its latest copy can be opened again | the same, and its meals are counted |

## Goals

- Saving a card, chosen per card, and going back to it on the Card tab. Works without history.
- Opt-in history for the saved cards.
- Meals eaten, by type: a calendar for a month and a row per meal for a year.
- Several students, each with their own history.
- A bottom bar that later features can join.

## Non-goals

- A list of past meals, or a line that spells out a tapped day: both tried in the mockups and dropped, since they repeated the calendar. Days are not tappable. **(changed on 2026-12-26: [they open](2026-12-26-calendar-days-design.md), to change their meals and write notes)**
- Showing top-ups, forecasts, export or import, sync, leaderboards.
- Anything that needs the internet.
- Changes to the home-screen widget, other than which card it shows.

## What would make it a failure

- Showing a day or a meal type that the card did not prove. What it did not prove is shown as undated.
- Saving a friend's card without a clear yes.
- Storing the national id (JMBG) with a saved student, or more raw card data than their latest card.
- Needing history to save a card, or saving a card again to get its history.
- Breaking a card read because something could not be saved.

## Constraints

- The app sees the card only when it is scanned. The card holds one dated record, its last transaction, so when several days pass between scans, the days of the earlier meals are unknown.
- Data, rules and UI go in `commonMain`, so iOS gets them later.
- Release builds stay minified and reproducible (F-Droid).
- The conventions in `AGENTS.md` apply. The History tab while history is off, and the popup after turning it on, have body text: a deliberate exception to "labels only".

## Approaches

1. **Save the card's numbers and work out meals when shown. Chosen.** A corrected rule also corrects old history. It costs a calculation on each view, over roughly 1,000 small rows a year for a few scans a day.
2. **Save the worked-out meals.** Simplest to chart, but a wrong rule would write wrong history for good.
3. **Save the full raw card on every scan.** Keeps the most, but also stores the JMBG each time. Ruled out.

Storage is a Room 3 database (`androidx.room3`). It has its own package, so it can sit next to the old Room that Glance's WorkManager brings in. DataStore, used for settings, rewrites its whole file on every save and has no queries.

## Saving a card

**A card on screen that is not saved** has a neutral `Notice` above the meals, with "Save" and a close button. It asks "Save card?", or "Save card and meals?" while history is on, because saving then also counts its meals.

- "Save" adds the student with a copy of the card. While history is on, that scan is also the starting point of their history.
- Close hides the notice for that card for good. Only its chip number (uid) is remembered. A bookmark icon in the top bar then still saves the card. **(my call)**
- An ignored notice stays, and shows again on the next scan. Nothing is saved.
- There is no switch for saving cards in Settings, since each card is asked about. **(my call)**

**Every later scan** of a saved card replaces its copy. Only the latest one is kept.

**Without the national id.** Everything after the two names in file 0x00 is blanked before the copy is stored. Decoding does not need it, and the copies can belong to other people and stay for years. **(my call)** The last card read is stored in full, as today.

**Eligible** means recognized, with a readable index, faculty, meals and transaction counter. Otherwise nothing is asked or saved, and an existing copy stays as it was. The rule is the same with history on or off, so every saved card can have a history. **(my call)** The student is always read with the detected profile, never a forced one, because the city is part of the key. A card whose city code matches no known city is not eligible. **(my call)**

### Going back to a saved card

- **From the name** on the Card tab: with another saved card to go to, the name has an arrow, and the whole header (name, faculty, year and index) opens a dropdown with the saved cards and the card on screen. The rest of the card screen stays as it is. A card the app does not recognize has no name, so with a saved card to go to it gets the same header, as "Unknown cardholder". **(my call)**
- **Opening one makes it the current card,** exactly as if it had just been read, but without a scan: nothing is added to history, and History's selection and "Report a bug" follow it. The numbers are those of its last scan. **(my call)**
- A card that is not saved is not kept: after switching away, it has to be scanned again.
- **The widget shows the saved card read last.** A card that is not saved, such as a friend's, does not change it. **(decided with the user)** Opening another saved card is not a scan, so it does not change it either, and while no card is saved, the widget shows the last card read, as today. **(my call)**

### Deleting a saved card

The trash icon on the Card tab deletes only the card on screen, with its copy if it was saved. It asks first, with "Delete this card?" instead of today's "Delete the saved card?", since a saved card now means something else.

- **Another saved card takes its place,** the one read last, opened as above. A friend's card that was never saved can be put away the same way. The tab is empty, with "Tap your card", only when no saved card is left. **(my call)**
- Other saved cards are not touched.
- **History stays,** and saving the card again carries it on. **(my call)**

## Turning history on

**The History tab, while history is off** and nobody has a history yet, says what it does. Nothing about history pops up on the Card tab.

> **Meal history**
> See what you eat by day and month.
> Everything stays on this phone. You can change this anytime.
> [Turn on]

**On/off** is that button and a switch in Settings.

- **Turning it on** starts a history for every saved card at once, with its copy as the starting point. The meals its last transaction shows are in it from the start, and a meal eaten after that is added with the very next scan.
- It does not save a card that was not saved: the notice, the bookmark and the History tab offer that.
- **Turning it off** stops adding scans and keeps existing history and all saved cards, whose copies are still updated. It works also while the database hangs.
- Turned on again, it compares with the last scan it has, so meals eaten while it was off are counted, usually without a date. **(my call)**

**Right after history is turned on**, from the History tab or Settings: a popup, because history depends on scanning after every meal.

> **Scan your card after every meal**
> Otherwise meals can be missing or have no date.
> [Got it]

- History is already on by then; the popup only has to be read, and closing it any way is the same as "Got it".
- It comes back each time history is turned on, not once per install. **(my call)**
- A history with no meals yet says the same, as a reminder.

## Who a history belongs to

The same key is used for saved cards and history: **city (profile id) + faculty id + index**. The index alone is not unique: cards store it like `123/24`, so two faculties can share one.

- A replacement card with the same key is the same saved card and continues the history without asking.
- A new index, faculty or city, such as a master's student's new index, is a new student. Merging is not offered. **(my call)**
- Name and year of study are refreshed on every scan of a saved card; one that could not be read keeps its saved value.

## What is saved

`students`, anyone with a saved card, a history or both: id, profile id, faculty id, index (these three unique together), first name, last name, study year, study level.

`scans`, only while history is on: id, student id, card uid, first seen, last seen, balance month, last transaction date, transaction counter, cash balance, breakfast/lunch/dinner for each of: balance, left to buy, bought for next month, last transaction, and whether the history starts empty here (see "The first scan").

`month_answers`, what a student said about the meals before a month's first scan: student id, month, and the breakfasts, lunches and dinners they entered, all empty when they closed the question.

`dismissed_cards`: card uid.

`saved_cards`: student id, when the card was read, and that latest card as JSON.

- A scan whose numbers all equal the student's latest row for the same card adds no row; it only moves that row's "last seen". This keeps later date ranges short.
- Rows are ordered by id, not by clock time, since the phone's clock can change.
- Deleting a history deletes that student's scans and answers, not the saved card. **(my call)** While history is on and the card is saved, a new history starts from its copy, but without the meals the copy already shows: they were just deleted.
- A student with neither a saved card nor scans is removed.
- Nothing expires. **(my call)**

Saving happens in the data layer after the last card is stored, for every completed read, including one that opened the app by a tap. The copy, the student and the scan are written together. A storage error is swallowed there and never turns a good read into a failed one.

The transaction counter is only a text extra on `StudentCard` today. It becomes a typed, nullable field, and its "Menza XP" row stays as it is.

## Working out what was eaten

A pure function takes two neighbouring scans, `a` then `b`, and returns the meals eaten, each dated or with a range of days.

What the card does **(from the user)**:

- **The last transaction** holds one day: its date and the meals eaten that day. The first meal of a new day starts it over, and so does a top-up. So every meal it shows was eaten on its date.
- **The transaction counter** (XP) rises with every use of the card and never starts over. By how much is not a count of meals: two dinners paid at once raised it by 3, like one. So it only tells whether the card was used.
- **The balance and left to buy** tell what that was. A meal lowers the balance by one. Buying one raises the balance by one and lowers left to buy by one.
- **A new month** starts left to buy over, at the card's first use in it. In Novi Sad the balance goes on, since meals carry over one month. In Belgrade it starts over too.
- **A new ten-day period in Belgrade** (from the 11th and the 21st) lowers left to buy to at most the days from its start to the end of the month, at the card's next use: what was not bought until then has expired. **(from real cards, added on 2026-12-25)**

That left to buy starts at one of each meal for every day of the month is not from the user. It is taken from the cards in the app's tests, which fit 31 in October, December and January.

Canteen hours are not used. **(decided with the user)**

**The first scan**

A history starts with the meals of the card's last transaction, on their date, and every later scan adds to them. The meals eaten earlier in that month are worked out from the same scan and added without a date, once the student has said how many. A later month can start the same way, in Belgrade often without a question. [The newer design](2026-12-25-unlogged-meals-design.md) has the rule and says when the app asks. **(changed on 2026-12-25)**

- A last transaction without meals (a top-up) adds nothing by itself.
- **A replacement card** adds the meals its own first scan shows only if they are dated after the old card's last scan. Otherwise they could be counted twice. If the old card's scan is on a later day than the new card's, the phone's clock was wrong, and the date of the old card's last transaction counts instead. **(my call)**
- **After a history was deleted** while history is on, the new one starts empty. With history off nothing is started, so turning it on again starts from the copy, meals included.
- A scan whose last transaction or its date cannot be read is left out, and its neighbours are compared with each other.

**1. How many**

First, the meals `b`'s last transaction shows that `a` did not: on the same date, what its counts grew by; on a later date, or when a count fell, all of them.

1. **The counter did not change:** the card was not used, so nothing was eaten.
2. **It changed:** those meals were eaten. How much it changed is not used. **(decided with the user)** More can be hidden, by a new day or by a top-up. For each type, eaten is `(a.balance - b.balance) + (a.leftToBuy - b.leftToBuy)`. Buying one and eating one leaves the balance as it was and lowers left to buy by one, so one was eaten. It is used only when it holds up:
   - both scans are from the same balance month and left to buy is readable in both, since a new month starts left to buy over;
   - left to buy did not go up, and no type is lower than what the last transaction already proves.

   In Belgrade `a.leftToBuy` is first lowered to the most that the ten-day period of `b`'s date leaves. If that changes it, meals bought and eaten in the old period after `a` leave no trace, so more may have been eaten. A real card showed the numbers of the next period two days early, so where those hold up too, they are used: a meal that may only have expired is never counted.
3. **A new month started, in a city that carries meals over (Novi Sad):** the balance goes on, so for each type eaten is `(a.balance - b.balance) + (days in b's month - b.leftToBuy)`. It is used only when it holds up: **(decided with the user)**
   - `b`'s balance month is the one right after `a`'s, and left to buy is readable in `b` and at most the days of the month;
   - no type is lower than what the last transaction already proves.

   Meals carried into `a`'s month expire when it ends, and may leave the balance without being eaten. So for each type `a.balance + a.leftToBuy - days in a's month`, when above 0, is taken off (all of `a.balance` when left to buy is not readable in `a`), but never below what the last transaction proves.

   Meals bought and eaten in the old month after `a` leave no trace, because left to buy started over. So more may always have been eaten.
4. **The balances cannot be used:** only the meals the last transaction proves are counted, and more may have been eaten.

There was a top-up in between when left to buy fell, when the cash or the meals for the next month changed, or when `b`'s last transaction shows no meals.

**2. When**

- **Shown by `b`'s last transaction:** on its date, which can be before the day of the scan. Meals that were not scanned today still count for today when the card is scanned tomorrow before eating.
- **Hidden:** on a day only when no other day is possible. Otherwise the meal is undated, over the days it could be from. The app never guesses, for example that three lunches within three days were one a day. **(decided with the user)** The order of meals (breakfast, lunch, dinner) gives the possible days, for each type on its own:
  - The first is the day `a` was last seen, or the next day if a later meal is already known for that day, counted or only shown by `a`: no lunch follows a dinner.
  - The last is the day before `b`'s date, since a new day hid the meal. After a top-up it is `b`'s own date, unless `b` shows an earlier meal: a dinner hidden behind today's lunch is from an earlier day.
  - If that leaves no day, the meals were not eaten in the usual order. The order is then ignored: every day from the one `a` was last seen on is possible, up to `b`'s date after a top-up and up to the day before without one.
- The undated meals of one gap share a single range.
- If `a` was last seen on `b`'s date and there was a top-up since, everything is from `b`'s date.
- Where the card shows that the phone's clock was wrong when `a` was scanned, `a` counts as seen on the date of its last transaction. That date is on the card, so it is all that is known. The clock was behind when it said a day before that date. It was ahead when it said a day after `b`'s date, or `b`'s date itself while a meal is hidden without a top-up, since only a new day can have hidden it.
- A clock that was ahead by less cannot be told from the card: one that said a day before `b`'s date, or `b`'s date itself with a top-up in between or with meals that could not be told. The card looks the same after a scan really made on that day. The dating relies on the phone's clock there, and meals eaten before that day can get a wrong day or range. Their number is still right.

Examples:

- Scanned Monday after lunch, then Tuesday after lunch, with Monday's dinner forgotten: the dinner is on Monday.
- Scanned Monday after dinner, nothing on Tuesday, then Wednesday after lunch: Tuesday's lunch is on Tuesday. Tuesday's dinner is undated, "Mon–Tue", since it could be a second one from Monday.
- Scanned Monday after dinner, then on Tuesday breakfast and lunch, a top-up and a dinner, scanned once: all three are on Tuesday.
- Scanned Monday before eating, then breakfast, lunch and two dinners. On Tuesday only a top-up, then scanned: all four are undated, "Mon–Tue". The card looks the same if they were eaten on Tuesday before the top-up.
- Scanned Monday before eating, then nine meals until Thursday, three of each, and on Friday a top-up and a scan: all nine are undated, "Mon–Fri".
- Scanned Monday after the first of two lunches, then Tuesday after lunch: the second lunch is on Monday. With a top-up in between it could be from either day, so it is undated, "Mon–Tue".
- Scanned Monday after lunch with the phone's clock a week ahead, then a lunch a day and a scan on Friday after lunch: Friday's lunch is on Friday. The other three are undated, "Mon–Thu", since the first could be a second one from Monday.
- Scanned Monday after lunch with the phone's clock a day ahead, then a dinner, and a lunch on Tuesday before the next scan: the dinner is on Monday, although the clock said Tuesday at the first scan.
- Scanned on 30 November after lunch, then a dinner, and a lunch on 1 December before the next scan. In Novi Sad the dinner is on 30 November. In Belgrade only the lunch is counted.

**What can go wrong:** a meal eaten out of the usual order, such as a lunch after a dinner, can land on a wrong day when it was not scanned. So can meals eaten after a scan made with the phone's clock ahead by a few days, as said above. The number of meals is still right.

**Over a month's end** meals that were not scanned can be missing. In Belgrade those are all from the old month that the last transaction no longer shows; the ones from the new month are counted as before a first scan. In Novi Sad that happens when meals were bought and eaten after the last scan and before the month ended, when meals carried into the old month were still on the card at its last scan and were eaten after it, and when more than one month passed between the scans. The calendar leaves those places blank. The same goes for a new ten-day period in Belgrade, for someone who had not bought everything it took away.

These rules were tried on every order of meals, top-ups and scans: about 870,000 over up to four days with at most one of each meal a day, and about 1.5 million over up to three days with up to two of each. Within a month the number of meals was always right, no meal was on a wrong day, and every range held the real day. The same held for the about 1 million of these that the app's tests repeat with the phone's clock a week ahead at the first scan, and for those they repeat with it 1, 2 and 3 days ahead, except on the days that cannot be told from the card.

The price is more undated meals. In made-up months of scans they were about 2% for people who scan 9 of 10 meals, 10% for 7 of 10, and 15% for one scan a day. Putting them on the likeliest day left 1%, 5% and 7%, but up to 1.5% of all meals were then on a wrong day.

Over a month's end in Novi Sad, about 500,000 more orders never gave more meals than were eaten. If left to buy started at another number than assumed, the balance would give a wrong number there, and nothing else would show it.

**3. Totals**

Undated meals are part of their month's total, of that month's count in the year view, and of the year's total. The month view lists them under "Undated" and shades their days, never as dots. The year view does not list them.

In Novi Sad an undated range can run over a month's end. It counts in the month it ends in, so every meal is in exactly one month and one year. Both months shade their days and list it. **(my call)**

Days use the Europe/Belgrade time zone, as the card decoder does.

### Not yet proven

How the card behaves, as listed above, comes from the user. **Before release, compare real scans taken before and after a meal, before and after a top-up, on two days in a row, and across a month change.** The month change also has to show what left to buy starts at, and that Novi Sad's balance goes on. Adding only cash is taken to be a top-up without meals **(from the user)**, which needs a check too.

## Screens

Clickable mockup of every screen, in light and dark: `docs/superpowers/specs/2026-12-22-meal-history-mockup.html` on the branch `feat/history-mockup`. Where it and this document differ, this document wins.

### Bottom bar

Two destinations, **Card** and **History**, always shown. On wide windows it is a navigation rail.

- Swiping sideways goes from Card to the month to the year and back, one at a time. Coming from Card a swipe always lands on the month, while the bar goes back to the one that was left. **(my call)** A swipe slides; the bar and the Month and Year buttons switch at once.
- In History a swipe works anywhere on the screen, also on the name and the top bar. Only the period slides, the rest stays in place. Without a history to show, it goes back to Card.
- Each has its own top bar with the Settings icon. Settings still opens on top of everything, bar included.
- Back from History goes to Card. **(my call)**
- Opening the app by tapping a card always lands on Card.
- A scan while on History updates in place if history is on and the card is saved, and selects that student. Any other card, or a read error, switches to Card.
- Reading must keep working on both tabs.

### History

```
 History             [delete] [settings]
 [ Student name                  v ]
 [ 123/24 · Novi Sad               ]
 [ Month | Year ]
 [<]        December 2026        [>]

 28 meals
 Breakfast 4 · Lunch 16 · Dinner 8

  M   T   W   T   F   S   S
      1   2   3   4   5   6
     ○●● ●●○ ○●● ○●○
  7   8   9  10  11  12  13
 ○●● ●●● ○●○ ○●● ●●○
  ●            ●
  ●
 14 [15  16] 17  18  19  20       band: undated
  ●           ●  ●●●

 Undated, 15–16 Dec
 Lunch ×1
```

The year view replaces the calendar with one row per meal:

```
            J  F  M  A  M  J  J  A  S  O  N  D
 Breakfast
 32         2  3  4  3  4  2        1  5  4  4
 Lunch
 144       14 15 17 14 16 11        6 18 17 16
 Dinner
 69         6  8  7  6  9  5        3  9  8  8
 ---------------------------------------------
 Total     22 26 28 23 29 18       10 32 29 28
```

The page scrolls when the screen is short.

- **Student picker:** the same header as on the Card tab, with the faculty under the name and "index · city" under that, opening a dropdown with everyone who has a history. With only one there is nothing to choose, so the name has no arrow and is not tappable. **(my call)** The student of the last card read is selected first, otherwise the one scanned most recently. **(my call)**
- **Deleting:** a trash icon in the top bar, as on the card screen, deletes the history of the student shown, confirmed with a destructive `ConfirmDialog`. The saved card stays. **(my call)**
- **Period:** opens on the current month. The arrows stop at the first saved scan, or at the last transaction it shows if that is older, and at today. **(my call)**
- **Month: a calendar**, weeks from Monday. Stacked bars were tried and dropped, since most days have 0 to 3 meals. **(changed on 2026-12-26: no band and no blank places, a gray dot only means not logged, and days that were not scanned have a background, see [the newer design](2026-12-26-calendar-days-design.md))**
  - A day with at least one meal shows three fixed places: breakfast left, lunch middle, dinner right. A gray dot means that meal was not eaten and a blank place that it is not known, so the row stays centered and the position names the meal without relying on color.
  - More of the same meal stacks downwards: one lunch and two dinners is gray, one dot, two dots. The stack stops at three dots. Four or more of one meal in a day is rare, and the total above the calendar still counts them all. The calendar holds no text besides the day numbers.
  - A day without meals is empty.
  - A week is only as tall as its tallest stack of dots, so a week without meals takes no more room than its day numbers, and the calendar ends right under its last week.
  - **When a place is gray:** the meals before the last one of a day are over, since after a dinner there is no breakfast or lunch. **(decided with the user)** So on the day of the latest scan, which may not be over, only the places after its last meal are blank.
  - **When a place is blank:** that meal could have been eaten that day without the app knowing. It is undated over that day, or some meals between two scans could not be told. This is decided for each meal, on the days it could be from: inside a range of undated dinners a breakfast can still be gray.
  - On the first day of a history, a top-up before the first scan can have hidden an earlier meal. It is not counted unless the student enters it with the meals before the first scan, and its place is gray either way. **(my call)**
  - A replacement card can have been in use since the old card's last transaction, so the days from that one to the new card's first scan are not known. The card with the latest transaction is the one that goes on, also when an older one was scanned after it. **(my call)**
  - The legend carries each meal's total. Today is marked. Days after today are dimmed.
  - An undated range is a shaded band over its days. Ranges that overlap share one band. Under the calendar each range is written out with its meals. **(my call)**
- **Year: a row per meal and a total row**, with a count for each month in a cell shaded by that count, on one teal scale shared by all three rows. The year is two halves under each other, so that a month is wide enough to tap, and a half without meals is left out. Each meal's total is under the year's, as in the month. A month without that meal is blank. A last row, under a thin line, gives each month's total in bold and without shading, since totals would not fit the meals' scale. Its label has no number, because the year's total already stands on top. Tapping a month opens it in the month view. **(my call)**
- **Spacing** is even: 16dp between the parts of the page and between the sections inside a card, 8dp between things that belong together. Only the month's or year's name has more, 24dp above and below it (decided with the user). It is measured to what is seen, so the arrows' larger touch area does not widen the gaps around the month's name.
- A screen reader gets each day or month as one sentence with its date and meals.
- **"Undated"** is hidden at zero.

| State | Shows |
|---|---|
| Off, no history yet | icon, "Meal history", what it does, "Turn on" |
| Off, history exists | the history, with a "Turn on" notice above it **(my call)** |
| On, no history yet | icon and "Tap your card" (or, as on the Card tab, that NFC is off or missing), or "Save card" if one is on screen, also after its notice was closed **(my call)** |
| On, the card on screen is not saved | the history of someone else, with a "Save (name)?" notice above it |
| No meals counted yet | the period header and "Scan your card after every meal" |
| Period without meals | the period header and "No meals" **(my call)** |

### Colors

Three meal colors and a gray for meals not eaten are added to `Color.kt`. Breakfast, lunch and dinner are `#B08400`, `#009090` and `#B8433C` in light mode, and `#C2951A`, `#1FA3A3` and `#D9675F` in dark mode. Both sets passed the color-blind and contrast checks on the app's card surface. They stay the same with wallpaper colors on. **(my call)** The year's cells go from a light to a dark teal, and each cell's number must stay readable on its shade (`ContrastTest`).

## Tests

Written first, with made-up cards:

- First scan: its meals on their date, a top-up, a date in an older month, a replacement card, after a deleted history, an unreadable transaction; a later scan adds to it without counting anything twice.
- Counting: a meal, several in one scan, the first meal of a new day, a top-up then a meal, the same meal again after a top-up, only a top-up, meals hidden by a new day and by a top-up, one bought and eaten, balances that cannot be used (a new month in Belgrade, left to buy missing), two meals paid at once, a counter that did not change, a new month in Novi Sad (a forgotten meal, meals bought in it, meals bought before it started, two months later), a counter that rose by any amount or went down.
- Dating: a forgotten scan made up for the next day, yesterday's dinner seen today with and without a top-up, a whole day forgotten, as many meals as days, several days with a top-up, yesterday or today after a top-up (nothing eaten since, a meal since, a meal that cannot be from today or from yesterday), a second helping with and without a top-up, meals out of order, a clock that was ahead and one that was behind. And every order of meals, top-ups and scans over up to three days, with and without second helpings, and with the clock ahead at the first scan, by a week and by 1, 2 and 3 days: every day and every range has to match what was really eaten.
- Totals: undated meals count in their month, in its count in the year and in the year's total; a range over a month's end and over a year's end.
- Calendar: first weekday, leap February, one lunch and two dinners, two of each, four of one, an empty day, a day inside an undated range, the day of the latest scan after a lunch and after a dinner, a band across weeks and over a month's end.
- Saved cards, all with history off: not saved until asked, replaced by a newer scan, without the national id but decoded the same, opened without a scan, deleted with another saved card taking its place and with none left, a closed notice, same index at two faculties, new uid with the same key, forced profile, storage failure.
- Both together: turning on starts from every copy, off keeps updating copies but adds no scans, off and on again, an unchanged scan, a deleted card keeps its history and carries it on once saved again, a deleted history keeps the card and starts anew, a student with neither is removed.
- Existing guards: string parity, contrast, the Koin graph. The UI tests must compile.

## Also changes

- `docs/privacy-policy.md` in both languages, and the README's privacy part: that a saved card keeps a copy of the latest card without the national id, what history adds to it, that nothing is saved until asked and history is off by default, how to delete each, and that a closed notice remembers the card's chip number. The date is updated.
- `AGENTS.md`: rules for saved cards and history, bottom bar and layout.
- `tools/decode_dump.py` only if decoding changes.
- Release notes, and the baseline profile recorded again, since this is a feature release.

## Left to the builder

- **First step:** prove that Room works here, before anything depends on it: KSP with the Android KMP library plugin, a minified build, and Glance's old WorkManager running on the newer `androidx.sqlite` that Room 3 brings. If it does not, stop and come back with alternatives.
- Class and file names, database file location (app-private, not backed up), chart drawing (plain Compose, no chart library), animations and exact spacing.
- Serbian wording, following the existing strings.

## Size

This is a project, not a small change: storage, saved cards, calculation, opt-in, navigation and a new screen, each able to land as its own commit. Saved cards come first and are complete without the rest.
