# Unlogged meals in History

25 December 2026

## What it does

At a month’s first scan, History works out how many meals were already eaten that month. It takes off the ones it logged with a day and shows the rest as undated. Where the card can’t give the exact number, the app suggests one and the student can change it.

- **Goal:** a month doesn’t look almost empty because logging started late.
- **Not included:** months before the first scan, and days for these meals.
- **Must not happen:** a meal added that neither the card shows nor the student entered.

With three scans in Novi Sad on 22, 23 and 24 December, the month goes from 4 meals to 20:

```
20 meals
Breakfast 0 · Lunch 5 · Dinner 15

Undated, 1–21 Dec
4 lunches, 12 dinners
```

## The suggested number

For each meal, the suggestion is the lowest number that fits the card, up to the first scan’s last transaction. **All** below means days in the month − left to buy − on the card.

| City | First scan | Numbers that fit |
| --- | --- | --- |
| Novi Sad | Any day | All, or more if meals were carried over |
| Belgrade | 1st to 10th | All |
| Belgrade | 11th to 20th | All, or up to 10 fewer |
| Belgrade | From the 21st | All, or up to 20 fewer |

Belgrade sells meals in tens until the 20th, one by one from the 21st, and next month’s from the 27th. That is from the user, and unofficial guides agree ([November 2026](https://youthvibes.rs/vodic-za-brucose-u-beogradu/), [May 2026](https://sbu-poslovi.rs/studentske-menze/)). Buying doesn’t change the total. What nobody bought in time expires: ten meals a period, or fewer when some were bought ahead in the month before. It is not known whether those are sold one by one, so every number in between fits too. The suggestion is the lowest number for someone who buys in tens. Examples for a 31-day month:

| What happened | On the card | Left to buy | Numbers that fit when buying in tens |
| --- | --- | --- | --- |
| Bought 10 on the 1st, ate 8, scanned on the 15th | 2 | 21 | 8 |
| Then bought 10 more | 12 | 11 | 8 |
| Then ate 7 more | 5 | 11 | 5 or 15 |
| Bought 3 single meals on the 22nd, ate 4 more | 4 | 8 | 9 or 19 |

- A number below zero, or below what the last transaction shows, doesn’t fit.
- A number above two of a meal per day doesn’t fit, since [two a day is the limit](https://www.uns.ac.rs/index.php/studije/stud-servisi/stud-centar). Only when no number fits are the last transaction’s meals suggested.

## Meals carried over in Novi Sad

Meals carry over one month only, and left to buy starts every month at one of each meal per day, whatever was carried over (from the user). The cases are for lunch, with made-up numbers, in November and December. The numbers include the lunch that has a day, which the question leaves out.

| Scans | What happened | What the student sees |
| --- | --- | --- |
| First scan on 3 December | 10 carried over, 1 eaten | A question, with 1 suggested and up to 6 to pick |
| First scan on 10 December | 10 carried over, 10 bought, 15 eaten | A question, with 5 suggested and up to 20 to pick |
| 28 November, 3 December | 10 bought in November carried over, 1 eaten | 1 lunch in December, no question |
| 28 November, 10 December | 10 bought in November carried over, 10 bought, 15 eaten | 15 more lunches: 1 on 10 December, 14 undated from 28 November to 10 December |
| 28 November, 3 December | The 10 on the card were carried into November and expired with it, 5 bought, 1 eaten | 1 lunch in December |

Carried meals only ever make a suggestion too low. Between two scans, meals that may have expired are never counted, so carried ones eaten after the last scan of their month are missed. If a real card shows that expired meals stay on it, as many eaten in the new month are missed too, and the rule has to go.

## The question

A notice on that month in History opens it, so nothing pops up during a scan.

```
[ Meals, 1–21 Dec                  Enter   x ]

    How many unlogged meals, 1–21 Dec?

      Breakfast      -    0   +
      Lunch          -    4   +
      Dinner         -   12   +

             Cancel       Save
```

- **Only unlogged meals:** 13 dinners fit the card, and the one on 22 December is logged, so the question starts at 12. That is also what the undated line shows after saving.
- **Days:** the range ends the day before the first logged day. It includes that day when the last transaction shows no meal, since a top-up can have hidden some, and when it is the 2nd, so the meals aren’t all put on the 1st. If a lunch, a top-up and a dinner were all on the 22nd, the lunch is listed under 1–21 December, and the calendar shows none on the 22nd. The total is right either way.
- **Limits:** each number starts at 0, and with the logged meals it goes up to two per day. In Belgrade − and + move between that lowest number and the numbers that fit.
- **Save:** the entered numbers become the undated line. Tapping that line opens the question again. An answer that adds no meals leaves a “Meals, 1–21 Dec” line under the calendar instead, which does the same.
- **Cancel:** the notice stays.
- **Closing the notice:** nothing is added, and the notice doesn’t come back. The same “Meals, 1–21 Dec” line stays under the calendar, so closing it by accident loses nothing.

## When it asks

| First scan of the month | What happens |
| --- | --- |
| The first month of a history | Asks once, unless there is nothing to choose; also for histories already started |
| Novi Sad, the month before was scanned too | Counts as today, no question |
| Novi Sad, after a month without scans | Asks |
| Belgrade, by the 10th | Adds the number as undated, no question |
| Belgrade, after the 10th, only one number fits | Adds the number as undated, no question, except as below |
| A replacement card | No question, counts as today |
| A history deleted while history is on, which starts again | No question, counts as today |

There is nothing to choose when every meal has a single number, the one the last transaction shows. A history deleted while history is off starts as a new one when history is turned on again, so it asks.

In Belgrade after the 10th, the app asks when more than one number fits. It also asks when a meal has 0 left to buy and 0 on the card, and the number is above what the last transaction shows: that can be a meal the student doesn’t get, so only they can say.

## Approaches

Decided with the user: the third.

1. **Count only the minimum, without asking.** Simplest, but Belgrade would often miss meals after the 10th.
2. **Ask what the card hides:** meals left over from last month in Novi Sad, meals bought in Belgrade. Easier to remember, but each city needs its own question.
3. **Ask how many were eaten, starting from a suggestion.** One question for both cities, and the student can correct a wrong suggestion. Some answers will be guesses.

## Check on real cards before release

The Belgrade part can be built now. After the 10th − and + move by one, in case meals are sold one by one ahead. If they only go in tens, they can move by 10, and one number is certain more often.

- [ ] Belgrade: a real card fits the rule of tens until the 20th. Nothing official was found.
- [ ] Belgrade: left to buy starts the month at one of each meal per day.
- [ ] Belgrade: whether next month’s meals are sold one by one from the 27th.
- [ ] Belgrade: whether meals bought ahead for the next month lower that month’s left to buy. If they don’t, the number by the 10th is only a minimum: the app has to ask there too, and the choices also need higher numbers.
- [ ] Belgrade: the day left to buy falls around the 11th and the 21st.
- [ ] A card with lunch only: what it holds for breakfast and dinner. If it holds 0 left, the suggestion can be too high late in the month. One real card kept both at one a day, as the rule expects; none from Belgrade yet.

## For the builder

- Work on a branch from `feat/history`, after PR 27, which adds Belgrade’s ten-day periods.
- Keep the student’s answers apart from the scans, in a table of their own. That needs database version 2 and a migration.
- Deleting a student’s history deletes their answers.
- Work the suggestion out each time from the saved scans, so a corrected rule also corrects it. A saved answer stays as entered.
- The undated range runs from the 1st to the day before the first scan’s last transaction, with the exceptions above. When that is the 1st, the meals get that day.
- Write the counting tests first. Include the cards above, a suggestion over two a day, and first scans on the 10th, 11th, 20th and 21st.
- Add the texts in both languages, and mention the entered numbers in the privacy policy.
