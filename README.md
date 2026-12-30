# Menzomat

Read your student canteen card with your phone. Hold the card against the back of an NFC phone and see how many breakfasts, lunches and dinners you have left, your cash balance, your last transaction, when the card was issued and the rest of what is stored on it.

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=st.misa.menzomat"><img src="docs/badges/google-play.png" alt="Get it on Google Play" width="200"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522st.misa.menzomat%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252FMikMik1011%252Fmenzomat%2522%252C%2522author%2522%253A%2522MikMik1011%2522%252C%2522name%2522%253A%2522Menzomat%2522%252C%2522preferredApkIndex%2522%253A0%252C%2522additionalSettings%2522%253A%2522%257B%255C%2522includePrereleases%255C%2522%253Atrue%257D%2522%257D"><img src="docs/badges/obtainium.png" alt="Get it on Obtainium" width="200"></a>
</p>

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="The card screen" width="250">
</p>

It runs on Android today. It is built with Kotlin Multiplatform and Compose Multiplatform (Material 3 Expressive, in the ISIC brand colors), so an iOS app can follow. The **Novi Sad** and **Belgrade** student center cards are supported (they share one format; only some faculties have names so far, any other shows its number), and the app is built so other universities can be added.

You can read more about the app, the card and the development process at **[misa.st/blog/menzomat](https://misa.st/blog/menzomat)**.

## What it shows

- Meals left this month, how many can still be bought, and meals already bought for next month
- Cash balance and the last transaction
- Name, faculty, year of study, index number, card number, the issue date and the date the card must be renewed by
- A warning when that date has passed or is within 30 days
- A few extras, such as the last medical check-up and the transaction counter (shown as Menza XP)
- The raw data exactly as read from the card (except in a saved copy, which leaves out the national id), to copy or share (useful for adding a new kind of card)
- Saved cards, yours or a friend's, to open again after another card was read
- Meal history by month and year for the saved cards, with the current and the best streak, days you can open to correct their meals and write notes, off until you turn it on

Home screen widgets show the next meal, the meals left and the cash balance, and never your name or card number. The app can also open by itself when you tap your card; that is off until you turn it on in the settings.

Serbian, in Latin or Cyrillic, and English (from Android 13 you can choose the language for this app alone in the phone's settings), light and dark theme, and optionally the colors of your wallpaper.

## How it works

1. **One tap reads everything.** The card is a MIFARE DESFire EV3, and the canteen data on it is readable without a key. The phone reads every application and file the card allows into a generic dump.
2. **A profile decodes it.** Each university has a *profile* that knows how that university lays out its card. A profile scores a dump (does this look like my card?) and decodes it into meals, balances and dates. The app picks the best match by itself, you can force a profile in the settings at any time, and the app asks if another profile fits the card better than the one you forced. The stored dump is decoded again, so you do not have to tap the card again.
3. **The screen shows the result.** The last card you read is kept on the phone, and any card you save, so you can look at them without the card.

## The card

How the Novi Sad card is laid out, and how it was reverse engineered, is written up in this gist: **[Reverse engineered UNS ISIC cards data](https://gist.github.com/MikMik1011/0a923f203c2ce98c4b5bf1537de42fe7)**.

The short version: DESFire application `0x0D0000` with files `0x00` to `0x0A`, all free to read. Meals, balances and dates are plain binary and one terminal-software quirk (months counted from 0 on older terminals, from 1 on newer) is handled per card.

File `0x00` also holds the holder's national id (JMBG). The app deliberately leaves it out and never decodes or shows it, though it is still in the raw data, which is the card exactly as read, except in a saved copy.

## Privacy

The full [privacy policy](docs/privacy-policy.md) is in the repo, in English and Serbian. In short: nothing leaves your phone. NFC is the only Android permission the app asks for. It has no internet permission, so it cannot reach the internet. The last card read is stored on the phone, and any other card only once you save it, with one copy of its latest read without the national id; meal history, off until you turn it on, adds the meal, cash and transaction numbers of each scan of the saved cards, and what you enter there yourself: numbers of meals, notes, or that you closed a question. All of it stays on the phone, out of backups and device transfers: the trash icon on the Card tab deletes the card on screen and its saved copy, the one in History deletes that student's history with what you entered, turning history off deletes nothing, and uninstalling deletes everything. Sharing, copying or saving the raw data is something you do yourself; saving uses the system "save as" dialog, so the app needs no storage permission. "Report a bug" in the settings only opens a draft in your email app, with the card on the Card tab attached; nothing is sent until you send it.

## Terms of service

The [terms of service](docs/terms-of-service.md) are in the repo too, in English and Serbian. In short: the app is free and unofficial, it only reads the card and never writes to it, and what it shows is the card as last read, not the student center's official record. If the app and the canteen disagree, the canteen is right.

## Build and run

You need JDK 17, the Android SDK (`local.properties` with `sdk.dir`), and a phone with NFC. Emulators have no NFC.

```sh
./gradlew :shared:testAndroidHostTest      # unit tests
./gradlew :androidApp:installDebug         # install on a connected phone
./gradlew :androidApp:installBenchmark     # release build signed with the debug key
```

Judge scrolling and animation on the benchmark build: debug builds run Compose several times slower.

## Adding a university

Another Serbian city on the same card is one entry in the list of student centers. A different card is one profile class and one line in the dependency setup; the app then detects it and offers it in the profile picker. [AGENTS.md](AGENTS.md) has the checklist, the project layout and the conventions.

## Download

Menzomat is on [Google Play](https://play.google.com/store/apps/details?id=st.misa.menzomat). Signed APKs are on the [releases page](https://github.com/MikMik1011/menzomat/releases). The Obtainium button at the top follows that page. Each release is built by GitHub Actions from its tag and signed with the same key, outside GitHub. The SHA-256 fingerprint of its certificate:

```
CB:EA:01:C8:4D:14:BB:EF:C9:69:BD:39:FB:75:B5:FF:AA:D5:9D:88:17:FB:EB:C5:EC:08:EB:EB:9E:AE:2C:0D
```

## Credits

The release workflow is based on the one in [FreeAir Radio](https://github.com/matijakljajic/freeair-radio) by Matija Kljajić.

## License

[GNU AGPL-3.0](LICENSE)
