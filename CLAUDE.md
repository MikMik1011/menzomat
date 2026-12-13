# Menzomat: guide for agents

Kotlin Multiplatform app (Compose Multiplatform, Material 3 Expressive) that reads a MIFARE DESFire EV3 student canteen card over NFC. Android only for now, iOS targets declared. One app for every university: a card is read once into a generic `CardDump`, and a per-university `CardProfile` decodes it. Novi Sad and Belgrade exist; they share one card format and one profile class. Human-facing overview: [README.md](README.md). The card was reverse engineered in this gist (read it with `gh gist view 0a923f203c2ce98c4b5bf1537de42fe7`): https://gist.github.com/MikMik1011/0a923f203c2ce98c4b5bf1537de42fe7

Package and application id: `st.misa.menzomat`.

## Commands

Gradle needs JDK 17 (set `JAVA_HOME` if it is not the default).

| Task | Command |
|---|---|
| Unit tests | `./gradlew :shared:testAndroidHostTest` (one class: `--tests '*ClassName*'`) |
| Compile the UI tests | `./gradlew :androidApp:assembleDebugAndroidTest` |
| Check commonMain uses only common APIs | `./gradlew :shared:compileCommonMainKotlinMetadata` |
| Install, debug | `./gradlew :androidApp:installDebug` |
| Install, release-like (for judging smoothness) | `./gradlew :androidApp:installBenchmark` |
| Install the mock build (replays dumps, next to the real app) | `./gradlew :androidApp:installMock` |
| Release (see Releases) | `gh workflow run android-release.yml -f version=<version>` (`-f track=none` skips Google Play), then `tools/sign-release.sh <version> <keystore>` |
| Signed APK, local only | `./gradlew :androidApp:assembleRelease` with `keys/keystore.properties`, output `androidApp/build/outputs/apk/release/menzomat-<versionName>-release.apk` |

Before saying a change is done: unit tests pass, the UI tests compile, and for UI work look at it on the phone. `.github/workflows/ci.yml` runs the unit tests, the commonMain check and the UI-test and mock builds on every push to main and every pull request, except one that changes only files the checks never read: Markdown, `docs/`, `fastlane/`, `tools/`, `LICENSE`, `.gitignore`, `keystore.properties.example`, `FUNDING.yml` and `android-release.yml` (`paths-ignore`; no branch protection waits for the check). It restores the Gradle cache with a fallback to the latest entry and saves it from main; `android-release.yml` uses the same key, so change both together.

## Releases

Versions: `0.1.0-alpha`, `0.1.1-alpha` for a fix, `0.2.0-alpha` for a big change, `-beta` as the stage changes; `1.0.0` is the full release, once every university and faculty is tested and everything is reviewed. `versionName` is shown in Settings. A shared build is always a release made by `.github/workflows/android-release.yml`, never one built by hand:

1. Write the release notes for the next `versionCode` (the current one + 1) in every locale folder of `fastlane/metadata/android/`, as `<locale>/changelogs/<versionCode>.txt`, at most 500 characters. Google Play and F-Droid show them, and the English one heads the GitHub release. Commit and push.
2. `gh workflow run android-release.yml -f version=0.2.0-alpha`. Its first job (read-only) checks the version and the notes, bumps `versionCode` and `versionName` in `androidApp/build.gradle.kts`, runs the checks and builds the release APK and the Google Play bundle unsigned. Its second job (no build code) attests the APK, the bundle and the gzipped mapping file, pushes `chore(release): <version>` as github-actions[bot] with the tag `v<version>`, and leaves a draft release with all three. Its third job (`Sign and upload to Google Play`, no build code, runs in the `google-play` environment) signs the bundle with the upload key (`jarsigner`), checks the certificate, and uploads the bundle with the release notes to the Google Play track given by the `track` input through the Play Developer API: `alpha` (closed testing, the default), `internal`, `production` (a completed release, so every user gets it at once: only for a version that has finished testing) or `none` to skip it. The bundle carries the mapping file, so Play deobfuscates crashes without a separate upload. If that job fails once the tag exists, re-run the failed job (the unsigned bundle stays for 7 days).
3. `git pull`, then `tools/sign-release.sh <version> <keystore>`. It checks the attestation, signs the APK with the release key (`apksigner`; asks for its password), checks the certificate, and publishes the release with the APK and the mapping file. Published releases are immutable.
4. Only for a release made with `-f track=none`: add the upload keystore, `tools/sign-release.sh <version> <keystore> keys/menzomat-upload.jks`. The script then also signs the bundle with the upload key, keeps it in `build/release/` and prints the release notes in Play Console's `<locale>` format, to upload by hand.

The Google Play job needs a one-time setup. The `google-play` environment (Settings, Environments) is limited to the main branch and holds the secrets `UPLOAD_KEYSTORE_BASE64` (`base64 -w0 keys/menzomat-upload.jks`) and `UPLOAD_KEYSTORE_PASSWORD`, and the variables `GCP_WORKLOAD_IDENTITY_PROVIDER` and `GCP_SERVICE_ACCOUNT`. GitHub reaches Google through workload identity federation, so no Google key is stored: the service account must be invited in Play Console with the rights to release to testing tracks and to production (and to view app information), and the Google Play Android Developer API enabled in its Google Cloud project. The job pins the SHA-256 of the upload certificate (`0ba3b9e7…1d5f`, as the script does), so a wrong secret fails before anything is uploaded.

The signing key never goes to GitHub: it lives outside the repo and must never be lost, since an update installs only over the same key (certificate SHA-256 `cbea01c8…2c0d`, in the script and the README). The published APK is the CI build plus the signature and nothing else, so F-Droid can copy the signature onto its own build: never rebuild or realign it locally, and keep the script's `apksigner` options (no v1 files, alignment preserved). `keys/keystore.properties` (copy `keystore.properties.example`) only signs a local `assembleRelease`; a local `bundleRelease` would be signed with the release key, which Play no longer accepts for uploads, so bundles for Play come only from the release workflow (or the script, given the upload keystore). Google Play signs what it installs with this same release key (Play App Signing); uploads to Play are signed with a separate upload key, `keys/menzomat-upload.jks` (alias `upload`, accepted by Play from 1 December 2026), which is the only key CI may ever get, as secrets of the `google-play` environment. `keys/` is gitignored, so `git clean -x` deletes it and git keeps no copy: back it up. The mapping file is on every release, since the release is minified and its crash traces are unreadable without it. A release-signed APK cannot replace a debug- or benchmark-signed install of the same app id; uninstalling first wipes the stored last dump.

The release workflow started as Matija Kljajić's in FreeAir Radio (GPL-3.0): keep the credit at its top and in the README. Actions are pinned to commit SHAs with the version in a comment.

## Working environment

- The test device is a real phone over adb. There is no emulator (no NFC). Check `adb devices` first. If the phone is locked, ask the user to unlock it.
- Never run `connectedAndroidTest` on a phone that holds a card you want to keep: it uninstalls the app and wipes its stored data. The UI tests are compiled, not run.
- To try a card you do not have, use the mock build (`androidApp/src/mock`, app id `st.misa.menzomat.mock`, installed next to the real app, whose stored card it never touches). It replaces only the NFC reader: copy an exported dump into its files folder with `adb exec-in run-as st.misa.menzomat.mock sh -c 'cat > files/card.json' < card.json`, then present it with `adb shell am broadcast -a st.misa.menzomat.mock.REPLAY -p st.misa.menzomat.mock --es file card.json`. `DumpCard` answers the real DESFire client from the dump, so everything but the radio runs. A real dump holds personal data: delete it from the phone afterwards (`run-as … rm`) and replay a made-up one so the stored copy is overwritten.
- Debug builds are several times slower than release. Measure scrolling on `installBenchmark` (`adb shell dumpsys gfxinfo st.misa.menzomat reset`, swipe, then dump again).
- Try a widget change on a minified build too, not only debug: R8 once removed what Glance needs, and a debug build takes about four times as long to draw a new widget. `installBenchmark` is the real app, whose widget shows the stored card; for made-up dumps, base the mock on `benchmark` for the occasion (`initWith(getByName("benchmark"))`, `matchingFallbacks += "release"`) and do not commit that. Place widgets from the picker and remove only the ones you placed.
- Run Gradle one build at a time, and not next to a busy Android Studio: two together can run out of memory (exit 137).
- Commit and push only when asked. Conventional commit prefixes (`feat`, `fix`, `refactor`, `build`, `chore`, optional scope), one logical change per commit.

## Layout

```
shared/                              KMP library: nearly everything
  src/commonMain/kotlin/st/misa/menzomat/
    MenzomatApp.kt                   UI entry point; an app passes in PlatformServices
    card/                            the one feature
      domain/    model/ nfc/ profile/ repository/      interfaces and models, no framework
      data/      DefaultCardRepository, local/ (last dump), preferences/ (settings), profile/studentcenter/
      presentation/card/             CardScreen, CardViewModel, CardUiState, CardActions, components/
      presentation/settings/         SettingsScreen, SettingsViewModel
      presentation/widget/           MealsWidgetState: what the home-screen widget shows, from the decoded card and a passed-in time
    core/                            generic DESFire code
      domain/desfire/                Aid, CardDump, DesfireClient, Transceiver, DesfireError
      domain/util/                   ByteCursor, dates, Hex, Windows-1250
      data/desfire/                  IsoDesfireClient (APDU framing), CardDumper
    di/SharedModule.kt               Koin module and the profile list
    ui/theme/ ui/components/ ui/platform/
  src/commonMain/composeResources/   values (Serbian Latin, default) and values-en
  src/androidMain/                   AndroidNfcReader, IsoDepConnection, Android platform services, androidPlatformModule, widget/ (the Glance widget)
  src/commonTest/                    unit tests; fakes in fake/
  src/androidHostTest/               JVM-only tests
androidApp/                          MainActivity, MenzomatApplication (starts Koin and the widget), manifest, widget/ (one receiver per picker entry) and the widget's res/ (provider XML, previews, placeholders); src/androidTest has the UI tests
.github/workflows/                   android-release.yml (the release), ci.yml (checks on every code push and pull request)
fastlane/metadata/android/           per locale: changelogs/<versionCode>.txt, the release notes
tools/                               sign-release.sh (signs and publishes a release), read_dump.py (shows a dump as hex), decode_dump.py (shows what the app shows for a dump; a Python port of StudentCenterProfile, so change both together)
keys/                                gitignored: keystore.properties and the Google Play upload key
```

Dependencies point inwards: `presentation → domain ← data`; anything may use `core` and `ui`. `domain` and `core/domain` never import `data` or `presentation`. Keep implementation classes `internal` (concrete profiles, repositories); only interfaces and screens are public.

Platform differences sit behind small interfaces, provided once by each app through `PlatformServices` (`ui/platform/PlatformServices.kt`): `NfcReader`/`NfcTag` (domain/nfc), `ShareSheet`, `TextClipboard`, `FileSaver`, `BugReporter`, `NfcSettings`, `DateFormatter`, `ThemePlatform`, `AppInfo`, plus `PreferencesPath` and the `named("io")` dispatcher in the platform Koin module. To add a capability: interface in `PlatformServices.kt`, Android binding in `androidPlatformServices`, and the fake in `androidApp/src/androidTest/.../TestPlatform.kt`. "Report a bug" (Settings, About) hands the last stored dump to `BugReporter`, which opens an email draft to `BUG_REPORT_ADDRESS` with the dump attached as a JSON file (Android: cache folder plus the `FileProvider` and the email-app `<queries>` declared in the app manifest; the email app choice is built by hand, see `AndroidBugReporter`). The address is public, it ships in the app, and nothing is sent until the user sends the draft.

## How a read flows

`AndroidNfcReader.tags` → `DefaultCardRepository.scans` (`transformLatest`, so a new tag cancels the read in progress) → `CardDumper` over `IsoDesfireClient` → `CardDump`, stored by `LastDumpStore`. Platform exceptions become `CardReadError` at the repository, so nothing Android-specific reaches a ViewModel. `CardViewModel` combines NFC status, the stored card, `isReading` and `error`. `StoredCardDecoder`, shared with the home-screen widget, decodes the stored dump with the profile selection through `ProfileResolver` (auto picks the best `score`, manual forces a profile, a forced profile with score 0 is `isLowConfidence`). A forced profile that another profile beats gets `betterMatch`, which shows `BetterMatchDialog` (Switch goes back to Auto; Keep is remembered per card uid until the app restarts). The profile is changed in Settings, or from the picker on an unrecognized card. Changing the profile re-decodes the stored dump; no new tap.

`IsoDepConnection.kt` (`withIsoDep`): one lock for all NFC I/O, and if Android still marks a `Tag` as connected (`Only one TagTechnology can be connected at a time`) the connection is used as it is. Do not replace it with a plain `connect()`.

## Home-screen widget

One Glance widget, `MenzomatWidget` (`shared/src/androidMain/.../widget/`), offered four times in the picker (`WidgetPickerEntry`: next meal 1×1, meals 3×1, 2×3 and 4×2), each through its own receiver in `androidApp` with its own `res/xml/widget_*.xml`. A placed widget resizes from 1×1 to 4×3 and the layout follows the size: `layoutFor` in `WidgetFit.kt`, a per-widget size memory, and exact spans once the launcher's grid is learned (`WidgetGrid.kt`). It shows exactly what the app shows: the same stored dump, profile selection and theme settings, decoded by the same `StoredCardDecoder`. It never collects `CardRepository.scans`, which starts NFC, and never shows personal data (name, card number, faculty): a home screen is visible to anyone. The 1×1 shows the next meal from `CardProfile.mealSchedule`, set per city in `StudentCenters` (Novi Sad's hours from the user, Belgrade's from an old university page; `MealSchedule.DEFAULT` for a profile without one). `MenzomatWidgets.install`, called from `MenzomatApplication`, redraws placed widgets when that input changes; `WidgetRefreshReceiver` redraws them when a meal stops being served or a month begins (one inexact alarm) and when the clock or time zone changes. What a widget shows is decided in common, tested code (`MealsWidgetState`, with the time passed in).

- Previews on Android 15 and later are drawn from the real layout, at one size per entry: with every size the preview was ten times larger and the launcher sometimes kept its smallest layout. The system takes two per entry an hour, so they are sent once per installed version. Launcher3 on phones has no 1×3 preview box and crops one, which is why the third entry is 2×3. Android 12 to 14 show a static `previewLayout` (`layout-v31`), and every entry shows a placeholder (`layout/widget_loading_*`) until it is first drawn. Neither can run code, so they repeat the brand colors in `values/widget_preview_colors.xml`, the one place outside `Color.kt`.
- The picker names are Android strings (`androidApp/src/main/res`, Serbian default and `values-en`) because the manifest cannot read Compose resources; `StringResourcesParityTest` checks them too. Text inside the widget comes from the Compose resources.
- Glance brings WorkManager and Room, whose keep rules miss constructors that R8's full mode then removes, and Glance finds placed widgets by class name: `proguard-rules.pro` keeps both.
- Decided with the user, do not bring back: a 1×1 with all three meals, a 2×2 picker entry, left-to-buy rows on a 4×2, dashes as placeholders in the no-card state, dimmed zero rows, a separate widget class for the next meal.

## The card (Serbian student centers)

Every city's student center writes the same card. Byte 0 of file 0x01 is the city (`0x01` Belgrade, `0x02` Novi Sad) and byte 5 repeats it; nothing else differs. So one class, `StudentCenterProfile`, decodes every city, built once per `StudentCenter` (in `StudentCenters`: city code, profile id, names, faculty ids). A profile keeps its full layout score on its own city code and half on any other, so detection picks the city written on the card, and forcing another city offers the better match instead of `isLowConfidence`. An unknown or unreadable code scores every city at half, and the tie goes to the first by display name (`ProfileRegistry` sorts by it), Belgrade today. Two different city bytes are a decode warning; byte 0 decides. Profile ids `ns` and `bg` are persisted in settings, so renaming one needs an entry in `RENAMED_PROFILE_IDS` (`DataStoreSettingsRepository.kt`), as `uns` → `ns` has. The names shown are the city's (`Novi Sad`, `Beograd`).

AID `0D 00 00` on the wire (the profile accepts `0x00000D` and `0x0D0000`), files `0x00`-`0x0A`, all readable without a key, including value file `0x03`. The byte layout of every file is in `StudentCenterLayout.kt` and `StudentCenterProfile.kt`, and in the gist with the reverse-engineering notes; it is not repeated here. In short the card holds: the holder's name (and national id), the card number and its validity date, the monthly meal balances, the transaction counter (a value file), the last transaction, the issue and validation dates, faculty, study year and index, the cash balance and the medical check date.

Rules that came from real cards and from the user:
- Months in files 0x01 and 0x04 are 0-based on old terminal software and 1-based on newer; 0x02, 0x06, 0x09 are always 1-based. `resolveTransactionDate` and `resolveCardDate` decide per card.
- The validated-until date (0x06) exists only once the card is renewed. The app does not show it; its presence adds 1 to the study year stored in 0x07.
- Master's years are stored from 10 (`StudentCenterLayout.FIRST_MASTER_YEAR`): a first-year master's card holds 10, and the second year is that card renewed (10 + 1), shown as "master's year 2" (`StudyLevel.Master`).
- Belgrade leaves the medical check-up date (0x09) empty, so for a center with `writesMedicalCheck = false` an empty date hides the row instead of showing "not done"; a date that is there is still shown.
- The transaction counter (value file 0x03) is shown as "Menza XP", in the account card above the last transaction.
- The holder's national id (JMBG) is deliberately never decoded, shown or masked. Do not add it back. It stays in the raw data, which is the card as read.
- A card expires on the later of its two dates (`Validity.expiresOn`), so a renewed card is never flagged. `expiryWarning(validity, today)` returns `Expired` once that day has passed and `ExpiresSoon` from `EXPIRES_SOON_DAYS` (30) before it; `ExpiryBanner` shows it above the meals. Pass `today` in tests, never read the clock inside the logic.
- Faculty ids (decimal; the byte on the card is hex) are per city: 6 is Agriculture in Novi Sad and Electrical Engineering in Belgrade. Novi Sad knows 1, 2, 3, 4, 5, 6, 8, 9, 15 and 21 (Technical Sciences, Philosophy, Medicine, Sciences, Law, Agriculture, Technology, the Academy of Arts, Economics, and the Higher Education Technical School of Professional Studies, which is not part of the university); Belgrade knows 1, 5, 6, 7, 8, 12, 17, 32, 42 and 58 (Architecture, Economics and Business, Electrical Engineering, Mechanical Engineering, Medicine, Transport and Traffic Engineering, Organizational Sciences, Mathematics, VIŠER at the Academy of Technical and Art Applied Studies, which is not part of the university, and Biology). They are listed in each `StudentCenter.facultyKeys`, each key starting with the profile id (`ns-ftn`, `bg-etf`; a test checks); any other id shows "Faculty N". A new faculty needs a key there, its name in both string files and a line in `knownFacultyName` (`FacultyNamesTest` checks).

## Conventions

- **UI copy: labels only.** No taglines, helper text or secondary descriptions; fix the layout instead (alignment, icons, grouping, dimming). Icon-only or number-only elements keep a content description. Kept on purpose: the personal-data warning next to Share/Copy and the detail in "Error talking to the card".
- **Questions use `ConfirmDialog`** (`ui/components`): an icon that says what it is about, the question centered under it, two buttons, a fixed width, and no body text. Do not build a new `AlertDialog` by hand.
- **Messages use `Notice`** (`ui/components`): an icon in a round badge, one line of text, an optional action at the end, in one of three tones (error, warning, neutral). A text action is `NoticeTextAction`, in the notice's text color: a plain `TextButton` is primary, which is not readable on every tone. Read errors, NFC off above a stored card, expiry, low confidence, unreadable fields and an unrecognized card all use it. With no card stored, NFC off or missing takes the hero's place instead (`NfcOffPrompt`). Do not build a new tinted `Card` for a message.
- **Text the user reads lives in the string resources**, in both languages. Models carry data and keys (`ExtraField.key`, `WarningReason`, `Faculty.id`), the UI words them. `StringResourcesParityTest` fails if the two files drift (names and placeholders).
- **Edge to edge.** `MainActivity` calls `enableEdgeToEdge()` (the only place that touches the deprecated bar-color APIs Play Console lists: they sit inside `androidx.activity`, guarded by SDK level, and there is no newer stable release). A screen's `Scaffold` takes `ScreenInsets.scaffold` and its `TopAppBar` `ScreenInsets.topBar` (`ui/theme/Insets.kt`), because Material's defaults leave out display cutouts. The scrolling body pads with `innerPadding.withoutBottom()` and adds the bottom padding inside the scroll, so content runs behind the navigation bar. Top bars keep Material's colors (the page color, tinted gray once content scrolls under them through `pinnedScrollBehavior`), so the teal hero never merges with them. The side margin is `screenMargin()` (16dp, 24dp from a medium window), and a title without a navigation icon takes `titleStartingAt`, so it starts on the same line as the page's text (the holder's name, set in from the cards by `spacing.small`).
- **Navigation and motion.** Settings opens on top of the card screen, which stays composed underneath. A predictive back gesture shrinks Settings and rounds its corners over the dimmed card screen, as Material's back preview does (`NavigationBackHandler` in `MenzomatApp.kt`); do not go back to scrubbing a cross-fade, which showed a near-black gap mid gesture. Animations take `spatialSpec()` or `effectsSpec()` (`ui/theme/Motion.kt`): the theme's motion scheme, or an instant change when the user turned animations off. Folding sections use `ExpandChevron`.
- **Colors only in `ui/theme/Color.kt`** (ISIC palette: Light Sea Green `#40B8B8` is the hero with near-black text on it; brand Black `#120B29` reads violet, so text and surfaces use the teal-tinted `Neutral` tones). No raw colors or hard-coded corner shapes in components: use `MaterialTheme` roles and shapes, and `MaterialTheme.spacing` for gaps. `ContrastTest` checks the pairs, also at the medium and high contrast levels that `brandColorScheme` builds from the system setting (`ThemePlatform.contrastLevel`; text at 6:1 and 7:1). Warnings use `MaterialTheme.warning` (the brand Khaki mixed into the surface, Khaki itself only on the icon) and errors `MaterialTheme.errorTint` (the same calm form, since Material's dark error container is loud); a solid Khaki fill is for small accents such as the cash badge.
- **Tests first** for logic. Profiles are tested against fixtures built from made-up values (`studentcenter/Fixtures.kt`); never commit real card data.
- **Test names** in `commonTest` are backticked plain-word sentences: no punctuation at all (Kotlin/Native rejects `. , : ; ( ) / \ < > [ ]` and more).
- Compose Multiplatform resources only substitute `%1$s` and `%1$d`: pass formatted values as arguments, never `%02X` or `%%`. Accessors are imported one by one from `st.misa.menzomat.shared.resources`.
- `Dispatchers.IO` is not common: each platform module provides `named("io")`. Copying to the clipboard goes through `TextClipboard`; saving a file goes through `FileSaver`, whose Android binding must be created in `onCreate` (it registers a result launcher) and whose result must not be awaited inside `repeatOnLifecycle`, because the save dialog stops the activity.
- Koin: bind lists with the type spelled out (`get<List<CardProfile>>()`); `SharedModuleTest` resolves the whole graph.
- Tests touching DataStore use real files, so wait in wall-clock time, not virtual time (see `DefaultCardRepositoryTest`).
- Versions are pinned in `gradle/libs.versions.toml`. AGP stays at 9.3.0 (Android Studio's maximum). Material3 is an alpha because the stable release lacks the Expressive APIs.
- The launcher icon has two drawables on purpose: `ic_launcher_foreground.xml` (dark card, light waves) and `ic_launcher_monochrome.xml` for themed icons. The system tints the monochrome layer as one flat shape, so the waves there are cut out of the card; reusing the colored drawable makes them vanish.
- There is no `iosMain` yet, and `kotlin.native.ignoreDisabledTargets=true` skips the Apple targets off macOS.

## Adding a university

Another Serbian city on the same card is one `StudentCenter` in `StudentCenters` (its code from byte 0 of file 0x01, a new profile id, names, faculties) plus its faculty names; tests in `StudentCenterProfileTest` (`withCity` builds its card). A different card is a profile of its own:

1. `card/data/profile/<name>/<Name>Profile.kt` in `shared/src/commonMain` (`studentcenter/` shows the shape): an `internal class … : CardProfile` with a `<Name>Layout` object for file ids and sizes. `score(dump)`: how much a dump looks like this card (0 means not at all, 100 is certain). `decode(dump)`: fills a `StudentCard`, never throws; anything specific goes into `extras` (give each a stable key and a label string) and unreadable fields become `DecodeWarning`s.
2. Add it to the profile list in `di/SharedModule.kt`. Detection and the picker pick it up.
3. Test it with fixtures from real dumps (the app's Raw data section exports JSON), with personal data replaced. Add the extras' labels in both languages (`ExtraLabelsTest` shows the pattern).

## Adding iOS later

Targets `iosArm64` and `iosSimulatorArm64` are declared. Needed: an `IosNfcReader` (Core NFC `NFCTagReaderSession`; iOS scans only on request, so `NfcReader` will need a way to start a scan from a button), an `iosPlatformModule` (IO dispatcher, `PreferencesPath`, the reader), iOS versions of `ShareSheet`, `TextClipboard`, `FileSaver` (a document picker), `NfcSettings`, `DateFormatter`, `ThemePlatform`, `AppInfo`, a `MainViewController()` returning `ComposeUIViewController { MenzomatApp(platform) }`, and an `iosApp/` Xcode project with `NFCReaderUsageDescription` and the NFC tag-reading entitlement. First check on a real iPhone that Core NFC can send the DESFire commands used here.
