# Saved Cards and Meal History Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let the user save a card and go back to it on the Card tab after scanning another one; and, when they turn meal history on, count the meals of every saved card and show them by month and by year in a new History tab.

**Architecture:** A new `history/` feature next to `card/`. A saved card is the base: a student with a copy of their latest card, in a Room database. History is one switch on top, which adds one small row per changed scan of a saved card; pure functions in `history/domain` work out the meals each time they are shown. `DefaultCardRepository` passes on each completed read through a small interface, and the UI gets a bottom bar with Card and History. Tasks 1 to 4 deliver saved cards on their own; history follows.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform (Material 3), Koin, DataStore, Room 3.0.3 (`androidx.room3`) with KSP 2.3.16, kotlinx-datetime.

**Spec:** [2026-12-22-meal-history-design.md](../specs/2026-12-22-meal-history-design.md), with a clickable mockup of every screen, `docs/superpowers/specs/2026-12-22-meal-history-mockup.html` on the branch `feat/history-mockup` (`git show` reads it without switching). Read both before starting.

## Global Constraints

- `AGENTS.md` (`CLAUDE.md` is a symlink to it) applies in full: tests first, all user-visible text in both string files, colors only in `ui/theme/Color.kt`, `internal` implementation classes, `domain` never imports `data` or `presentation`, `commonTest` names are plain words without punctuation.
- Everything goes in `commonMain` except opening the database file and formatting dates.
- The only raw card data kept for a saved student is one copy of their latest card, with the national id (JMBG) blanked. Never commit real card data; fixtures are made up.
- Saving a card must work with history off, and history never asks about a card that is already saved.
- A failure to save must never turn a good card read into a failed one.
- SQL must run on SQLite 3.18 (Android 8, `minSdk` 26): no `ON CONFLICT DO UPDATE`, `RETURNING` or window functions. The host tests use a newer SQLite and will not catch this.
- Days use the `Europe/Belgrade` time zone. Logic takes `today` as a parameter and never reads the clock.
- No chart library, no new permission, no change to the home-screen widget.
- Gradle needs JDK 17 and runs one build at a time.
- Work on the branch `feat/history`. The mockup has its own branch on top of it, `feat/history-mockup`, for trying things out. Do not push, open a pull request or merge unless asked. Leave the uncommitted `.gitignore` alone: it is not part of this work.

Paths below shorten `shared/src/commonMain/kotlin/st/misa/menzomat` to `MAIN`, `shared/src/commonTest/kotlin/st/misa/menzomat` to `TEST`, and `shared/src/androidHostTest/kotlin/st/misa/menzomat` to `HOST`. "Run `X`" means `./gradlew :shared:testAndroidHostTest --tests '*X*'`.

## Review Focus

1. **Android restarts the app on the History tab** after closing it in the background: a card must still be read. Reading is driven by `CardViewModel`, which today only exists once the card screen is shown. (Task 10)
2. **The phone's clock is behind the first saved scan:** History opens on the clock's month with both arrows off, and does not crash. (Task 8)
3. **The database cannot be opened or read** (full or damaged storage): the card is read as usual and the app behaves as if nothing was saved. (Task 3)
4. **A card is scanned while history is being turned on,** when the saved copies are being read: the newer scan is kept and counted, not overwritten by the older copy. (Task 3)
5. **A saved card is deleted whose notice was closed long ago:** the notice must come back at its next scan, not only the icon in the top bar. (Task 3)

---

### Task 1: The database, proven in this build

If Room cannot be made to work here, stop after this task and bring back alternatives.

**Files:**
- Modify: `gradle/libs.versions.toml`, `build.gradle.kts`, `shared/build.gradle.kts`, `MAIN/di/SharedModule.kt`, `shared/src/androidMain/kotlin/st/misa/menzomat/di/AndroidModule.kt`
- Create: `MAIN/history/data/local/HistoryEntities.kt`, `HistoryDao.kt`, `HistoryDatabase.kt`; `shared/schemas/` (generated, committed)
- Move: `TEST/di/SharedModuleTest.kt` to `HOST/di/SharedModuleTest.kt`
- Test: `HOST/history/data/local/HistoryDaoTest.kt`

**Interfaces:**
- Produces (all `internal`, package `st.misa.menzomat.history.data.local`; `val` and most annotations left out here):

```kotlin
data class MealColumns(val breakfast: Int, val lunch: Int, val dinner: Int)

@Entity(tableName = "students", indices = [Index("profile_id", "faculty_id", "student_index", unique = true)])
data class StudentEntity(id: Long = 0 /* auto */, profileId: String, facultyId: Int, studentIndex: String,
    firstName: String?, lastName: String?, studyYear: Int?, studyLevel: String)

@Entity(tableName = "scans") // foreign key to students, onDelete = CASCADE, indexed
data class ScanEntity(id: Long = 0 /* auto */, studentId: Long, cardUid: String, firstSeen: Long, lastSeen: Long, // epoch millis
    balanceMonth: String? /* "2026-12" */, lastTransactionDate: String? /* ISO */, counter: Int, cashRsd: Int?,
    @Embedded("balance_") balance: MealColumns, @Embedded("left_") leftToBuy: MealColumns?,
    @Embedded("next_") nextMonth: MealColumns?, @Embedded("transaction_") lastTransaction: MealColumns?,
    /** The first scan after a deleted history: the meals it already shows are not counted. */
    startsEmpty: Boolean = false)

@Entity(tableName = "dismissed_cards") data class DismissedCardEntity(@PrimaryKey cardUid: String)

/** The student's latest card, as JSON. Having one is what makes a card saved. */
@Entity(tableName = "saved_cards") // foreign key to students, onDelete = CASCADE
data class SavedCardEntity(@PrimaryKey studentId: Long, readAt: Long /* epoch millis */, dump: String)

interface HistoryDao {
    fun studentsWithCard(): Flow<List<StudentEntity>>         // largest read_at of their card first
    fun studentsWithScans(): Flow<List<StudentEntity>>        // largest last_seen of their scans first
    fun scans(studentId: Long): Flow<List<ScanEntity>>        // by id
    suspend fun savedCards(): List<SavedCardEntity>
    suspend fun savedCard(studentId: Long): SavedCardEntity?
    /**
     * Refreshes the student and their card, and adds [scan], which is null while history is off. Fills in the student id
     * of both. Does nothing and returns null for a student without a saved card, unless [addCard].
     */
    @Transaction suspend fun record(student: StudentEntity, card: SavedCardEntity, scan: ScanEntity?, addCard: Boolean): Long?
    @Transaction suspend fun deleteCard(studentId: Long)      // both also remove a student
    @Transaction suspend fun deleteScans(studentId: Long)     // left with neither a card nor scans
    fun dismissedCards(): Flow<List<String>>
    suspend fun dismiss(card: DismissedCardEntity)            // a second time does nothing
    suspend fun undismiss(cardUid: String)
}
```

`HistoryDatabase` (version 1, `exportSchema = true`, `@ConstructedBy(HistoryDatabaseConstructor::class)`) exposes `historyDao()`. Columns are snake_case.

- [ ] **Step 1: Add the build setup.** Versions `room3 = "3.0.3"`, `sqlite = "2.7.1"`, `ksp = "2.3.16"`; libraries `androidx.room3:room3-runtime`, `androidx.room3:room3-compiler`, `androidx.sqlite:sqlite-bundled-jvm`; plugins `com.google.devtools.ksp` and `androidx.room3`, both `apply false` in the root. In `shared/build.gradle.kts`: apply both plugins, add the runtime to `commonMain` and the bundled SQLite to `androidHostTest` only, `room3 { schemaDirectory("$projectDir/schemas") }`, and the compiler to `kspAndroid`, `kspIosArm64` and `kspIosSimulatorArm64`.

- [ ] **Step 2: Write the failing tests** in `HistoryDaoTest`, on `Room.inMemoryDatabaseBuilder<HistoryDatabase>().setDriver(BundledSQLiteDriver()).build()` (Room 3 needs no `Context` for it), closed after each test. Helpers `student(profile = "ns", faculty = 6, index = "123/24")`, `card(dump = "{}", readAt = 1_000L)` and `scan(uid = "04AA", counter = 100, seen = 1_000L)`.

```kotlin
@Test fun `a card is only saved when asked`() = runTest {
    assertNull(dao.record(student(), card(), scan(), addCard = false))
    assertEquals(emptyList(), dao.studentsWithScans().first())
    assertNotNull(dao.record(student(), card(), scan = null, addCard = true))
    assertEquals(1, dao.studentsWithCard().first().size)
    assertEquals(emptyList(), dao.studentsWithScans().first()) // a saved card needs no history
}
@Test fun `a scan with the same numbers only moves when it was last seen`() = runTest {
    val id = dao.record(student(), card("old"), scan(seen = 1_000), addCard = true)!!
    dao.record(student(), card("new"), scan(seen = 9_000), addCard = false)
    val row = dao.scans(id).first().single()
    assertEquals(1_000L to 9_000L, row.firstSeen to row.lastSeen)
    assertEquals("new", dao.savedCard(id)?.dump) // the copy is replaced even when no number changed
}
@Test fun `the same numbers on another card are a new scan`()      // uid "04BB": two rows
@Test fun `any changed number is a new scan`()                      // change each column in turn: two rows every time
@Test fun `the same index at two faculties is two students`()
@Test fun `a later scan refreshes the name but keeps one that was not read`() // "ANA" then null stays "ANA"; then "ANJA" replaces it
@Test fun `the student scanned last comes first even without a new row`()     // in both lists
@Test fun `deleting a card keeps the scans and stops new ones`()    // record with addCard = false returns null, with true it carries on with the same id
@Test fun `deleting scans keeps the card`()
@Test fun `a student left with nothing is removed`()                // both orders; another student is untouched
@Test fun `a dismissed card can be dismissed twice and taken back`()
```

- [ ] **Step 3: Run them** (`HistoryDaoTest`). Expected: does not compile, the classes are missing.
- [ ] **Step 4: Implement** the three files. "Unchanged" compares the new row with the student's latest row **of the same `card_uid`**, ignoring `id`, `student_id`, `first_seen`, `last_seen` and `starts_empty`. In `androidPlatformModule` add `single { Room.databaseBuilder<HistoryDatabase>(androidContext(), "history.db").build() }` (Android's own SQLite is the default driver there, so the app carries no extra native library) and in `sharedModule` `single { get<HistoryDatabase>().historyDao() }`. If KSP rejects `internal` on the database or its constructor object, make only those public.
- [ ] **Step 5: Run `HistoryDaoTest`.** Expected: PASS.
- [ ] **Step 6: Move `SharedModuleTest`** and give its `fakePlatform` an in-memory `HistoryDatabase`; add `koin.get<HistoryDao>()` to the first test. Run `SharedModuleTest`. Expected: PASS.
- [ ] **Step 7: Check the common code and the other builds:** `./gradlew :shared:compileCommonMainKotlinMetadata :androidApp:assembleDebugAndroidTest :androidApp:assembleMock`. Expected: BUILD SUCCESSFUL, on Linux, with the Apple targets skipped.
- [ ] **Step 8: Prove it minified, on an emulator** (never the phone: `installBenchmark` is the real app). Temporarily, at the end of `MenzomatWidgets.install`, launch a coroutine that dismisses a card `"TEST"` through the DAO, reads `dismissedCards()` and logs the result. With `ANDROID_SERIAL` set to the emulator, run `./gradlew :androidApp:installBenchmark` and start the app. Expected: `[TEST]` in logcat, no crash, and a Meals widget placed from the picker is drawn and not stuck on its placeholder (its WorkManager runs the old Room on the newer `androidx.sqlite`). Then remove the temporary code and check `git diff` shows none of it.
- [ ] **Step 9: Commit:** `build: add a Room database for saved cards`.

### Task 2: What a card says about its student

**Files:**
- Create: `MAIN/history/domain/model/SavedHistory.kt`, `MAIN/history/domain/CardSnapshotReader.kt`
- Modify: `MAIN/card/domain/model/StudentCard.kt`, `MAIN/card/domain/profile/CardProfile.kt`, `TEST/fake/Fakes.kt` and the other test profiles (they return the dump as it is), `MAIN/card/data/profile/studentcenter/StudentCenterProfile.kt`, `MAIN/card/presentation/card/components/AccountSection.kt`, `ExtrasSection.kt`
- Test: `TEST/history/domain/CardSnapshotReaderTest.kt`; update `StudentCenterProfileTest.kt`, `ExtraLabelsTest.kt`

**Interfaces:**
- Produces:

```kotlin
// StudentCard gains, and the "transaction-counter" extra goes away:
val transactionCounter: Int? = null

// history/domain/model
data class StudentKey(val profileId: String, val facultyId: Int, val index: String)
data class StudentDetails(val firstName: String?, val lastName: String?, val studyYear: Int?, val studyLevel: StudyLevel)
data class SavedStudent(val id: Long, val key: StudentKey, val details: StudentDetails)
data class ScanNumbers(
    val cardUid: String, val balanceMonth: YearMonth?, val balance: MealBalance, val leftToBuy: MealBalance?,
    val nextMonth: MealBalance?, val counter: Int, val lastTransactionDate: LocalDate?,
    val lastTransactionMeals: MealBalance?, val cashRsd: Int?,
)
data class SavedScan(
    val id: Long, val firstSeen: Instant, val lastSeen: Instant, val numbers: ScanNumbers,
    /** A history that was deleted starts anew here, without the meals this scan already shows. */
    val startsEmpty: Boolean = false,
)
data class CardSnapshot(
    val key: StudentKey, val details: StudentDetails, val readAt: Instant, val numbers: ScanNumbers,
    /** The card as read, without the national id: what may be kept for a saved student. */
    val card: CardDump,
)

// CardProfile gains, without a default, so that every new profile has to decide
/** [dump] with the holder's national id blanked; everything [decode] reads stays as it was. */
fun withoutNationalId(dump: CardDump): CardDump

// history/domain
class CardSnapshotReader(private val resolver: ProfileResolver) {
    /** Null for a card that is not eligible: it can be neither saved nor have a history. */
    fun snapshotOf(dump: CardDump): CardSnapshot?
}
```

- [ ] **Step 1: Write the failing tests,** using the real `StudentCenters` profiles and `Fixtures.kt`:

```kotlin
@Test fun `a readable card gives its student and numbers`() {
    val snapshot = assertNotNull(reader.snapshotOf(cardDump(currentCard)))
    assertEquals(StudentKey("ns", 4, "209/22"), snapshot.key)
    assertEquals(MealBalance(30, 31, 29), snapshot.numbers.leftToBuy)
    assertEquals(991, snapshot.numbers.counter)
    assertEquals(YearMonth(2026, 10), snapshot.numbers.balanceMonth)
}
@Test fun `a card without a readable index faculty meals or counter is not eligible`() // null for files 7, 2 and 3 in turn, and for an empty index
@Test fun `a card of an unknown city is not eligible`()      // currentCard.withCity(0x09)
@Test fun `an unrecognized card is not eligible`()           // CardDump with no known application
@Test fun `a missing last transaction still leaves a card eligible`() // file 4 null
@Test fun `the card kept has no national id and decodes the same`() {
    val id = "0101990123456" // made up
    val dump = cardDump(currentCard.with(0 to padded(text("ANA") + text("ANIC") + text(id), 256)))
    val kept = assertNotNull(reader.snapshotOf(dump)).card
    assertFalse(id.encodeToByteArray().toHexString() in kept.toJson())
    assertEquals(ns.decode(dump), ns.decode(kept))
    assertEquals(ns.score(dump), ns.score(kept))
}
@Test fun `a name file that cannot be read is blanked whole`()
```

The index in the first test is the one the fixture already holds. In `StudentCenterProfileTest` replace the two checks on the extra with `card.transactionCounter` (`991`, and `null` when the file cannot be read); in `ExtraLabelsTest` expect only `medical-check`.

- [ ] **Step 2: Run `CardSnapshotReaderTest`.** Expected: does not compile.
- [ ] **Step 3: Implement.** Always resolve with `ProfileSelection.Auto`. Every city scores an unknown city code the same, so a card is of a known city only when the best candidate scores strictly more than the second (or is the only one). `StudentCenterProfile.withoutNationalId` zeroes file 0x00 after its second length-prefixed text (the national id is the third), or all of it when the two names cannot be read, and keeps the file's size, which the score uses. `AccountSection` shows the same "Menza XP" row, with the same icon and position, from `transactionCounter`; delete `MENZA_XP_KEY`.
- [ ] **Step 4: Run** `CardSnapshotReaderTest`, `StudentCenterProfileTest`, `ExtraLabelsTest`. Expected: PASS.
- [ ] **Step 5: Commit:** `feat(history): read a student and their numbers from a card`.

### Task 3: Saving cards and scans

**Files:**
- Create: `MAIN/card/domain/repository/CardReadListener.kt`, `MAIN/history/domain/repository/SavedCardRepository.kt`, `HistoryRepository.kt`, `MAIN/history/data/DefaultHistoryRepository.kt`, `MAIN/history/data/local/HistoryMappers.kt`, `TEST/fake/FakeSavedCardRepository.kt`, `FakeHistoryRepository.kt`
- Modify: `MAIN/card/data/DefaultCardRepository.kt`, `MAIN/card/domain/repository/CardRepository.kt`, `MAIN/card/domain/model/Settings.kt`, `MAIN/card/domain/repository/SettingsRepository.kt`, `MAIN/card/data/preferences/DataStoreSettingsRepository.kt`, `MAIN/di/SharedModule.kt`, `TEST/fake/Fakes.kt` and the private settings fakes in `CardViewModelTest` and `SettingsViewModelTest`
- Test: `HOST/history/data/DefaultHistoryRepositoryTest.kt`; extend `DefaultCardRepositoryTest.kt`, `StoresTest.kt`

**Interfaces:**
- Consumes: `HistoryDao` (Task 1), `CardSnapshotReader` and models (Task 2).
- Produces:

```kotlin
/** Told of every card read in full, once it is stored. */
fun interface CardReadListener { suspend fun onCardRead(dump: CardDump) }

/** Cards the user chose to keep, each with its latest copy. Works the same with history on or off. */
interface SavedCardRepository {
    val cards: Flow<List<SavedStudent>>                  // the one read last first
    fun statusOf(dump: CardDump): Flow<CardStatus>
    /** Saves the card; while history is on, this scan also starts its history. Does nothing for a card that is not eligible. */
    suspend fun save(dump: CardDump)
    suspend fun dismissNotice(cardUid: String)
    suspend fun cardOf(studentId: Long): CardDump?
    /** This card's student is not saved any more; their history stays. */
    suspend fun deleteCard(dump: CardDump)
}
sealed interface CardStatus {
    data object NotEligible : CardStatus
    data class NotSaved(val details: StudentDetails, val isNoticeDismissed: Boolean) : CardStatus
    data class Saved(val studentId: Long) : CardStatus
}

/** The scans of saved cards, added while history is on. */
interface HistoryRepository {
    val students: Flow<List<SavedStudent>>               // with at least one scan, the one scanned last first
    fun scans(studentId: Long): Flow<List<SavedScan>>
    /** Turning on starts a history for every saved card, from its copy. The only caller of [SettingsRepository.setHistoryOn]. */
    suspend fun setOn(isOn: Boolean)
    /** The card stays saved; while history is on, a new history starts from its copy, with [SavedScan.startsEmpty]. */
    suspend fun deleteHistory(studentId: Long)
}

// CardRepository gains
/** Makes [dump] the last card read, without a scan: no event, nothing for a [CardReadListener]. */
suspend fun show(dump: CardDump)

// AppSettings gains
val isHistoryOn: Boolean = false
val isHistoryReminderDue: Boolean = false   // "Scan your card after every meal" still has to be read
// SettingsRepository gains
suspend fun setHistoryOn(isOn: Boolean)     // the reminder is due exactly when turned on
suspend fun dismissHistoryReminder()
```

- [ ] **Step 1: Write the failing tests** in `DefaultHistoryRepositoryTest` (in-memory database, `FakeSettingsRepository`). Saved cards, all with history off:
  - `a card is not saved until asked`, `a saved card is replaced by its next scan and adds no history`, `a saved card has no national id`.
  - `a new card of the same student replaces the old one`: other uid, same key, `statusOf` is `Saved`.
  - `the same index at two faculties is two cards`.
  - `a forced profile does not change whose card it is`: selection Manual `bg`, a Novi Sad card is saved under `ns`.
  - `a scan that is not eligible leaves the copy as it was`.
  - `a closed notice is remembered for that card only`.
  - `saving a card forgets that its notice was closed`: dismiss, save, delete the card; `isNoticeDismissed` is false. (Review Focus 5)
  - `a damaged copy is not offered as a card`: `cardOf` is null.

  Both together:
  - `turning history on starts from every saved card`: two saved, one scan each, dated by when the copy was read; the next scan of either adds a second.
  - `with history on saving a card starts its history` and `a card that is not saved gets no history`.
  - `turning history off keeps updating the copy and adds no scans`; `turned on again it goes on from the scans it has`.
  - `turning history on twice adds nothing`; `a scan while history is being turned on is kept`: a `HistoryDao` that waits in `savedCards()` while a newer scan comes in; afterwards the copy and the last scan are the newer one. (Review Focus 4)
  - `a deleted card keeps its history and gets no new scans`; `saved again it carries on`.
  - `a deleted history keeps the card and starts anew`: one scan with `startsEmpty`; with history off, no scan is left, and turning it on later starts as for any saved card.
  - `storage that fails reads as nothing saved`: a `HistoryDao` whose every call throws `IllegalStateException`; every suspend function returns normally, `setOn` still changes the setting, both lists are empty, `statusOf(...).first()` is `NotSaved`. (Review Focus 3)
- [ ] **Step 2: Extend the existing tests.** `DefaultCardRepositoryTest`: `a completed read is passed on after it is stored`, the same for `readTapped`, `a failed read is not passed on`, `showing a card stores it without an event or passing it on`. `StoresTest`: both settings default to false, `setHistoryOn` sets both to what it is given, `dismissHistoryReminder` changes only its own.
- [ ] **Step 3: Run** the three classes. Expected: do not compile.
- [ ] **Step 4: Implement.** `DefaultHistoryRepository(dao, snapshots, settings)` implements all three interfaces, because one read writes the copy and the scan in one transaction, and is bound to each in Koin. It is the error boundary: it rethrows `CancellationException`, swallows any other `Exception` (one bad copy does not stop the others), and ends each flow with `catch { emit(emptyList()) }`. All writes, `setOn` with its setting included, run under one `Mutex`, so a scan during `setOn` is neither missed nor overwritten by the older copy. `DefaultCardRepository` takes the listener as its last parameter and calls it in `read`, right after `lastDumpStore.save(card)`, so both ways of reading are covered. Preference keys: `history_on`, `history_reminder_due`.
- [ ] **Step 5: Run** the three classes and `SharedModuleTest` (add both repositories to it). Expected: PASS.
- [ ] **Step 6: Commit:** `feat(card): store the cards the user saves`.

### Task 4: Saving a card and going back to it

After this task saved cards are complete, without any history on screen.

**Files:**
- Create: `MAIN/history/presentation/StudentMenu.kt`, `MAIN/history/presentation/SaveCardNotice.kt`
- Modify: both `strings.xml`, `MAIN/card/presentation/card/CardViewModel.kt`, `CardUiState.kt`, `CardActions.kt`, `CardScreen.kt`, `components/HolderHeader.kt`, `components/DecodedCard.kt`, `MAIN/di/SharedModule.kt`
- Test: `CardViewModelTest.kt`, UI test `CardScreenTest.kt`

**Interfaces:**
- Consumes: `SavedCardRepository`, `CardStatus`, `CardRepository.show`, `AppSettings.isHistoryOn` (Task 3).
- Produces:

```kotlin
/** [id] is [UNSAVED] for the card on screen when it is not saved. */
data class StudentOption(val id: Long, val name: String?, val index: String, val city: String) { // name cased by displayName()
    companion object { const val UNSAVED = 0L } // the database counts from 1
}
/** A dropdown with one item per student, the name over "index · city", the selected one marked. */
@Composable internal fun StudentMenu(expanded: Boolean, options: List<StudentOption>, selectedId: Long?,
    onSelect: (Long) -> Unit, onDismiss: () -> Unit)
@Composable internal fun SaveCardNotice(withMeals: Boolean, onSave: () -> Unit, onDismiss: () -> Unit)

/** How the card on screen can be saved: [Icon] is the one in the top bar, left once its notice was closed. */
enum class SaveOffer { None, Notice, Icon }
/** What the name on the card screen offers. [options] is empty when there is no other card to go to. */
data class CardChoices(val options: List<StudentOption> = emptyList(), val shownId: Long? = null)
// CardUiState gains
val saveOffer: SaveOffer = SaveOffer.None
val isHistoryOn: Boolean = false            // saving also counts meals, so the notice says so
val cardChoices: CardChoices = CardChoices()
// CardActions gains
fun onSaveCard(); fun onDismissSaveNotice(); fun onOpenSavedCard(studentId: Long)
// CardViewModel(repository, settings, resolver, savedCards: SavedCardRepository, profiles: ProfileRegistry); profiles names the city
```

- [ ] **Step 1: Add the strings.** The last two change existing ones, since "the saved card" now means something else.

| Name | English | Serbian |
|---|---|---|
| `card_save` | Save card | Sačuvaj karticu |
| `card_save_question` | Save card? | Sačuvati karticu? |
| `card_save_question_meals` | Save card and meals? | Sačuvati karticu i obroke? |
| `card_save_confirm` | Save | Sačuvaj |
| `action_delete_data` | Delete card | Obriši karticu |
| `delete_data_title` | Delete this card? | Obrisati ovu karticu? |

- [ ] **Step 2: Write the failing `CardViewModelTest` cases** (with `FakeSavedCardRepository`), with history off unless said:
  - `a card that is not saved offers to be saved`: `Notice`; after `onSaveCard`, `None` and the dump on screen is saved.
  - `a closed notice leaves the icon for that card only`; `a card that is not eligible offers nothing`.
  - `with history on the state says that meals are saved too`.
  - `a saved card can be opened after a friend was scanned`: own card saved, a friend's scanned; the options are the friend (`UNSAVED`, shown) and the own; after `onOpenSavedCard` the own card is on screen.
  - `opening a saved card is not a scan`: nothing is saved, and an old read error is gone.
  - `with only the shown card saved there is nothing to choose`.
  - `deleting a card shows the saved card read last`: three saved, the one on screen deleted; its copy is gone, the other two are still saved, and nothing counts as a scan.
  - `deleting a card that was never saved goes back to a saved one`.
  - `deleting the last card leaves none on screen`.
  - `a damaged copy is passed over when a card is deleted`: `cardOf` is null for the first, so the second is shown.
  - `a card that is gone by the time it is picked changes nothing`: `cardOf` returns null.
- [ ] **Step 3: Run `CardViewModelTest`.** Expected: does not compile.
- [ ] **Step 4: Implement.** The shown student comes from `statusOf` the last dump. `onDeleteData` calls `deleteCard` for the dump on screen, then `show` with the first of `cards` whose `cardOf` is not null, or `clearLastDump` when there is none.
- [ ] **Step 5: Run it.** Expected: PASS.
- [ ] **Step 6: Build the UI** as in the mockup's "Saved cards". `DecodedCard` puts `SaveCardNotice` between `UnknownFacultyNotice` and `ExpiryBanner`; closing it reuses `error_dismiss`. The top bar gets a bookmark icon (`card_save`) before the trash for `SaveOffer.Icon`. With options, the name in `HolderHeader` gets an arrow and the whole header, faculty and studies lines included, becomes one button that opens a `StudentMenu` under it; the name stays a heading. Without options the header stays as it is today.
- [ ] **Step 7: Extend `CardScreenTest`:** the notice saves and closes, in both wordings; the bookmark saves; the menu opens from the name and reports the choice; without options the name is not clickable; the trash asks before reporting. Run `./gradlew :androidApp:assembleDebugAndroidTest` and `StringResourcesParityTest`. Expected: BUILD SUCCESSFUL, PASS.
- [ ] **Step 8: Check in the mock build** on an emulator (`./gradlew :androidApp:installMock`), with made-up dumps built from `Fixtures.kt` values, kept outside the repo and replayed as `AGENTS.md` describes: save a card, scan another one, go back; scan the other again and delete it, and the saved one is back; a placed Meals widget follows; the raw data of the opened copy shows zeros after the names in file 0x00.
- [ ] **Step 9: Commit:** `feat(card): save cards and go back to them`.

### Task 5: Counting and dating meals

**Files:**
- Create: `MAIN/history/domain/meals/MealsBetween.kt`
- Test: `TEST/history/domain/meals/MealCountTest.kt`, `MealDatingTest.kt`, `FirstScanTest.kt`

**Interfaces:**
- Consumes: `ScanNumbers`, `SavedScan` (Task 2). Counting uses `lastTransactionDate`, `lastTransactionMeals` and `counter`, and when the counter says more happened also `balanceMonth`, `balance` and `leftToBuy`.
- Produces:

```kotlin
/** What was eaten between two scans. */
data class NewMeals(
    /** Shown by the later scan's last transaction, so eaten on its date. */
    val shown: MealBalance,
    /** No longer shown there, because a new day or a top-up started it over. */
    val hidden: MealBalance,
    /** A top-up in between, so [hidden] can be from the transaction's own date too. */
    val hadTopUp: Boolean,
    /** False when more may have been eaten. */
    val isComplete: Boolean,
)
/**
 * Null when a last transaction or its date is missing: such a scan is left out. [carriesOver] is the city's
 * `CardProfile.carriesMealsOver`: there the balance goes on in a new month, so it still tells what was eaten.
 */
fun newMeals(before: ScanNumbers, after: ScanNumbers, carriesOver: Boolean): NewMeals?

/** Meals eaten on one of [days]; dated when that is a single day. */
data class MealRecord(val days: LocalDateRange, val meals: MealBalance) { val isDated: Boolean }
/** A meal that may have been eaten on any of [days] without being known for that day. */
data class PossibleMeal(val meal: Meal, val days: LocalDateRange)
data class DatedMeals(
    /** Undated meals share one record. */
    val records: List<MealRecord>,
    /** Each undated meal over the days it could be from, and every meal when some could not be told. */
    val possible: List<PossibleMeal>,
)
/** [counted] is what the history already has for the day [before] was last seen, which can be more than [before] shows. */
fun dateMeals(meals: NewMeals, before: SavedScan, after: SavedScan, counted: MealBalance, zone: TimeZone = CARD_TIME_ZONE): DatedMeals

/**
 * The meals a card shows at its first scan, on their date. [previousCardLastSeen] is set for a replacement card,
 * whose meals count only when they are dated after that day.
 */
fun mealsAtFirstScan(first: SavedScan, previousCardLastSeen: LocalDate? = null): MealRecord?

val CARD_TIME_ZONE: TimeZone // Europe/Belgrade
```

- [ ] **Step 1: Write the failing counting tests.** Helper `numbers(day: Int, last: MealBalance?, counter = 100, balance = m(10, 20, 15), left: MealBalance? = m(5, 5, 5), month = YearMonth(2026, 12))`, where `m(b, l, d)` is a `MealBalance` and `day` is in December 2026. Each row is one named test. The scan before has the default counter, balance and left to buy; the columns are those of the scan after. Within a month `carriesOver` makes no difference, so each row runs with both.

| Test | Before: day, meals | After: day, meals | Counter | Balance | Left to buy | Shown | Hidden | Top-up | Complete |
|---|---|---|---|---|---|---|---|---|---|
| nothing new | 21, 0/1/0 | 21, 0/1/0 | 100 | 10/20/15 | 5/5/5 | 0/0/0 | 0/0/0 | no | yes |
| a second meal on the same day | 21, 0/1/0 | 21, 0/1/1 | 103 | 10/20/14 | 5/5/5 | 0/0/1 | 0/0/0 | no | yes |
| the first meal of a new day starts over | 21, 0/1/1 | 22, 0/1/0 | 103 | 10/19/15 | 5/5/5 | 0/1/0 | 0/0/0 | no | yes |
| lunch and dinner in one scan | 21, 0/1/1 | 22, 0/1/1 | 106 | 10/19/14 | 5/5/5 | 0/1/1 | 0/0/0 | no | yes |
| dinner forgotten the day before | 21, 0/1/0 | 22, 0/1/0 | 106 | 10/19/14 | 5/5/5 | 0/1/0 | 0/0/1 | no | yes |
| three days with a lunch each | 14, 0/1/0 | 17, 0/1/0 | 109 | 10/17/15 | 5/5/5 | 0/1/0 | 0/2/0 | no | yes |
| a top-up and then dinner | 21, 1/1/0 | 21, 0/0/1 | 105 | 10/20/15 | 5/5/4 | 0/0/1 | 0/0/0 | yes | yes |
| the second of two lunches, seen the next day | 21, 0/1/0 | 22, 0/1/0 | 106 | 10/18/15 | 5/5/5 | 0/1/0 | 0/1/0 | no | yes |
| a top-up and then four meals in one scan | 21, 0/1/1 | 22, 1/1/2 | 114 | 9/19/14 | 5/5/4 | 1/1/2 | 0/0/0 | yes | yes |
| the same meal again after a top-up | 21, 0/1/0 | 21, 0/1/0 | 105 | 10/20/15 | 5/4/5 | 0/1/0 | 0/0/0 | yes | yes |
| breakfast and lunch hidden by a top-up | 21, 0/1/1 | 22, 0/0/1 | 111 | 9/19/15 | 5/5/4 | 0/0/1 | 1/1/0 | yes | yes |
| only a top-up | 21, 0/1/0 | 22, 0/0/0 | 102 | 10/21/15 | 5/4/5 | 0/0/0 | 0/0/0 | yes | yes |
| one type bought and another eaten | 21, 0/1/0 | 22, 0/1/0 | 105 | 12/19/15 | 3/5/5 | 0/1/0 | 0/0/0 | yes | yes |
| left to buy missing | 21, 0/1/0 | 22, 0/0/1 | 111 | 9/19/15 | null | 0/0/1 | 0/0/0 | no | no |
| balances against the counter are not used | 21, 0/1/0 | 22, 0/0/1 | 108 | 9/19/15 | 5/5/4 | 0/0/1 | 0/0/0 | no | no |
| the counter moved for another reason | 21, 0/1/0 | 21, 0/2/0 | 105 | 10/19/15 | 5/5/5 | 0/1/0 | 0/0/0 | yes | yes |
| that and left to buy missing | 21, 0/1/0 | 21, 0/2/0 | 105 | 10/19/15 | null | 0/1/0 | 0/0/0 | no | no |
| counts the counter does not cover | 21, 0/1/0 | 22, 0/2/0 | 103 | 10/18/15 | 5/5/5 | 0/0/0 | 0/0/0 | no | no |
| the counter went down | 21, 0/1/0 | 22, 0/1/0 | 5 | 10/20/15 | 5/5/5 | 0/0/0 | 0/0/0 | no | no |

  Over a month's end. The scan before is the default one on 30 December, last transaction 0/1/0; the scan after has the last transaction 0/1/0 on the 2nd of the month given. January has 31 days, February 28.

| Test | Carries over | After: month | Counter | Balance | Left to buy | Shown | Hidden | Top-up | Complete |
|---|---|---|---|---|---|---|---|---|---|
| a dinner forgotten before a new month | yes | 2027-01 | 106 | 10/19/14 | 31/31/31 | 0/1/0 | 0/0/1 | no | yes |
| the same where meals expire with their month | no | 2027-01 | 106 | 10/19/14 | 31/31/31 | 0/1/0 | 0/0/0 | no | no |
| that and three lunches bought in the new month | yes | 2027-01 | 108 | 10/22/14 | 31/28/31 | 0/1/0 | 0/0/1 | yes | yes |
| a breakfast bought and eaten before the new month | yes | 2027-01 | 111 | 10/19/14 | 31/31/31 | 0/1/0 | 0/0/0 | no | no |
| two meals bought and eaten before the new month | yes | 2027-01 | 114 | 10/19/14 | 31/31/31 | 0/1/0 | 0/0/0 | no | no |
| two months later | yes | 2027-02 | 106 | 10/19/14 | 28/28/28 | 0/1/0 | 0/0/0 | no | no |
| more left to buy than the month has days | yes | 2027-01 | 106 | 10/19/14 | 32/32/32 | 0/1/0 | 0/0/0 | no | no |
| left to buy missing in a new month | yes | 2027-01 | 106 | 10/19/14 | null | 0/1/0 | 0/0/0 | no | no |

  And `an unreadable last transaction gives nothing to compare`: null when either scan has no meals or no date.
- [ ] **Step 2: Write the failing dating tests.** Days are in December 2026; the 14th is a Monday. Meals and days of the scans are those of their last transactions. `counted` is what the scan before shows for the day it was last seen.

| Test | Before last seen | Before: day, meals | After: day, meals | Shown | Hidden | Top-up | Expected |
|---|---|---|---|---|---|---|---|
| a second scan on the same day | 22 | 22, 0/1/0 | 22, 0/1/1 | 0/0/1 | 0/0/0 | no | 22: 0/0/1 |
| a forgotten scan counts for its own day | 20 | 20, 0/1/0 | 21, 0/1/1 | 0/1/1 | 0/0/0 | no | 21: 0/1/1 |
| a dinner forgotten yesterday | 21 | 21, 0/1/0 | 22, 0/1/0 | 0/1/0 | 0/0/1 | no | 22: 0/1/0; 21: 0/0/1 |
| a dinner forgotten yesterday and a top-up today | 21 | 21, 0/1/0 | 22, 0/1/0 | 0/1/0 | 0/0/1 | yes | 22: 0/1/0; 21: 0/0/1 |
| breakfast and lunch hidden by a top-up | 21 | 21, 0/1/1 | 22, 0/0/1 | 0/0/1 | 1/1/0 | yes | 22: 1/1/1 |
| hidden by a top-up on the day of the scan before | 22 | 22, 1/0/0 | 22, 0/0/1 | 0/0/1 | 0/1/0 | yes | 22: 0/1/1 |
| a top-up after the meals | 21 | 21, 0/0/1 | 22, 0/0/0 | 0/0/0 | 1/1/0 | yes | 22: 1/1/0 |
| a day forgotten after a scan at dinner | 20 | 20, 0/1/1 | 22, 0/1/0 | 0/1/0 | 0/1/1 | no | 22: 0/1/0; 21: 0/1/0; 20–21: 0/0/1 |
| a day forgotten after a scan at lunch | 20 | 20, 0/1/0 | 22, 0/1/0 | 0/1/0 | 0/1/1 | no | 22: 0/1/0; 20–21: 0/1/1 |
| as many meals as days are not one a day | 14 | 14, 0/1/0 | 17, 0/1/0 | 0/1/0 | 0/2/0 | no | 17: 0/1/0; 14–16: 0/2/0 |
| the same before a day with only a top-up | 22 | 21, 0/1/1 | 25, 0/0/0 | 0/0/0 | 3/3/3 | yes | 22–25: 3/3/3 |
| an earlier meal than the last one counted | 14 | 14, 0/1/0 | 17, 0/1/0 | 0/1/0 | 1/0/0 | no | 17: 0/1/0; 15–16: 1/0/0 |
| two types share one range | 14 | 14, 0/1/0 | 17, 0/1/0 | 0/1/0 | 1/0/1 | no | 17: 0/1/0; 14–16: 1/0/1 |
| several days and a top-up | 14 | 14, 0/1/1 | 17, 0/0/1 | 0/0/1 | 0/2/0 | yes | 17: 0/0/1; 15–17: 0/2/0 |
| yesterday or today with a meal after the top-up | 21 | 20, 0/1/0 | 22, 0/0/1 | 0/0/1 | 0/1/0 | yes | 22: 0/0/1; 21–22: 0/1/0 |
| yesterday or today with only a top-up | 21 | 20, 0/1/1 | 22, 0/0/0 | 0/0/0 | 1/1/2 | yes | 21–22: 1/1/2 |
| that and a lunch after the top-up | 21 | 20, 0/1/1 | 22, 0/1/0 | 0/1/0 | 1/1/2 | yes | 22: 0/1/0; 21: 0/0/2; 21–22: 1/1/0 |
| only a top-up and a breakfast that must be from that day | 21 | 21, 0/1/0 | 22, 0/0/0 | 0/0/0 | 1/1/0 | yes | 22: 1/0/0; 21–22: 0/1/0 |
| a second helping after the scan | 21 | 21, 0/1/0 | 22, 0/1/0 | 0/1/0 | 0/1/0 | no | 22: 0/1/0; 21: 0/1/0 |
| a second helping and a top-up | 21 | 21, 0/1/0 | 22, 0/1/0 | 0/1/0 | 0/1/0 | yes | 22: 0/1/0; 21–22: 0/1/0 |
| a top-up between two dinners | 21 | 21, 0/1/1 | 22, 0/0/1 | 0/0/1 | 1/1/1 | yes | 22: 1/1/1; 21–22: 0/0/1 |
| a lunch after the dinner | 21 | 21, 0/0/1 | 22, 0/1/0 | 0/1/0 | 0/1/0 | no | 22: 0/1/0; 21: 0/1/0 |
| that and a top-up before a breakfast | 21 | 21, 0/0/1 | 22, 1/0/0 | 1/0/0 | 0/1/0 | yes | 22: 1/0/0; 21–22: 0/1/0 |
| the phone clock was behind | 3 | 20, 0/1/0 | 22, 0/1/0 | 0/1/0 | 0/0/1 | no | 22: 0/1/0; 20–21: 0/0/1 |
| the phone clock is ahead | 25 | 21, 0/1/0 | 22, 0/1/0 | 0/1/0 | 0/0/1 | no | 22: 0/1/0; 21: 0/0/1 |
| the phone clock is ahead by just the days until the next scan | 22 | 21, 0/1/0 | 22, 0/1/0 | 0/1/0 | 0/0/1 | no | 22: 0/1/0; 21: 0/0/1 |
| nothing eaten | 17 | 14, 0/1/0 | 14, 0/1/0 | 0/0/0 | 0/0/0 | no | empty |

  And `meals counted from earlier scans matter too`: last seen on the 21st showing only a top-up, after the 22nd showing only a top-up, one lunch hidden. With nothing counted for the 21st it is undated, 21–22; with a dinner counted it is on the 22nd.

  And `a range can run over a month's end`: last seen on 29 November showing 0/1/0, after 3 December showing 0/1/0, one lunch hidden, no top-up. It is undated, 29 November to 2 December.

  `possible` has each undated meal over its own days. When some meals could not be told (`isComplete` is false, so nothing is hidden), it has every meal over the days the order allows:

| Test | Before last seen | Before: day, meals | After: day, meals | Hidden | Complete | Possible |
|---|---|---|---|---|---|---|
| a dated meal is not possible elsewhere | 21 | 21, 0/1/0 | 22, 0/1/0 | 0/0/1 | yes | none |
| an undated dinner | 20 | 20, 0/1/1 | 22, 0/1/0 | 0/1/1 | yes | dinner 20–21 |
| each undated meal has its own days | 14 | 14, 0/1/0 | 17, 0/1/0 | 1/0/1 | yes | breakfast 15–16, dinner 14–16 |
| some meals could not be told | 20 | 20, 0/1/0 | 22, 0/0/1 | 0/0/0 | no | breakfast 21–22, lunch 20–22, dinner 20–22 |
| some could not be told before an earlier meal | 20 | 20, 0/0/1 | 22, 0/1/0 | 0/0/0 | no | breakfast 21–22, lunch 21–22, dinner 20–21 |
| some could not be told on one day | 22 | 22, 0/1/0 | 22, 0/0/1 | 0/0/0 | no | lunch 22–22, dinner 22–22 |

  And three tests over all of them. From a scan at any point of a day (the last transaction before it: any of that day's meals so far, a top-up, or an older day) up to a scan at any point of the same day or of a later one, eat or skip every meal in between, with none, one or two top-ups anywhere, each buying one meal. `newMeals` always gives exactly the meals eaten and `isComplete`.
  - `every order of meals, top-ups and scans is dated right`: at most one of each meal a day, up to two days later, 276,596 sequences. Every dated meal was eaten on that day, and every undated range holds the real day.
  - `second helpings are dated right too`: up to two of each meal a day, up to one day later, 228,420 sequences, with the same checks.
  - `every order over a new month is counted right or not at all`: at most one of each meal a day and `carriesOver`, up to the next day with up to two top-ups, or up to two days later with one. The new month starts on the first or the second of those days, left to buy starts at its 31 days, and each top-up buys none, one or three of a meal: 351,753 sequences. Where `isComplete`, the meals are exactly those eaten and dated right; elsewhere never more. In all three tests every meal eaten is in the record of its day or `possible` on it, so the calendar never calls it skipped.
- [ ] **Step 3: Write the failing first-scan tests** in `FirstScanTest`. The scan is on 22 December 2026.

| Test | Last transaction | Previous card last seen | Expected |
|---|---|---|---|
| the meals shown are on their date | 21 Dec 0/2/1 | | 21 Dec: 0/2/1 |
| a top-up adds nothing | 21 Dec 0/0/0 | | null |
| an unreadable last transaction adds nothing | 21 Dec null, and null 0/1/0 | | null |
| a replacement card adds its later meals | 21 Dec 0/1/1 | 18 Dec | 21 Dec: 0/1/1 |
| a replacement card repeats nothing | 18 Dec 0/1/1 | 18 Dec | null |
| a history that starts empty adds nothing | 22 Dec 0/2/1, `startsEmpty` | | null |

  Run all three classes. Expected: do not compile.
- [ ] **Step 4: Implement** the rules of the spec's "Working out what was eaten":

```kotlin
// proven = same date and no count fell: the growth; otherwise everything `after` shows
// 1. rise == 3 * proven:                    proven, complete
// 2. eaten by the balances holds up:        shown = min(eaten, after's meals) per type, hidden = the rest,
//                                           hadTopUp = rise > 3 * eaten, complete
//    in the same month:                     bought = before.leftToBuy - after.leftToBuy
//    in the next one, with carriesOver:     bought = days of after's month - after.leftToBuy, and rise - 3 * eaten <= 4
//    eaten = before.balance - after.balance + bought
// 3. rise >= 3 * everything `after` shows:  all of it, nothing hidden; `rest` is the rise minus 3 for each
val isComplete = rest in setOf(0, 2, 4) // only top-ups; more can also be a top-up and a meal before it
// 4. rise > 3 * proven:                     proven, not complete
// 5. otherwise:                             nothing, not complete
```

  In 3 to 5 `hadTopUp` is false, since nothing hidden is counted.

  Dating the hidden meals of one type:

```kotlin
// date is the date of `after`'s last transaction
val lastSeen = // the day `before` was last seen
val end = if (hadTopUp || !isComplete) date else date - 1 day // without a top-up only a new day hides a meal
val seen = if (lastSeen in before.date..end) lastSeen else before.date // otherwise the clock was behind or ahead
// seen == date: all of it on date
val latest = // the latest meal `counted` for seen or shown by `before` on it, or null
val firstShown = // the earliest meal `after` shows, or null when it shows only a top-up
var first = if (latest != null && type < latest) seen + 1 day else seen
var last = if (firstShown != null && type > firstShown) date - 1 day else end
if (first > last) { first = seen; last = end } // not in the usual order, so the order is ignored
// first == last: on that day; otherwise undated over first..last, however many there are
// The undated meals of all types join into one record, earliest first to latest last; `possible` keeps each one's own.
// !isComplete: `possible` has first..last of every type, without the types the order leaves no day
```
- [ ] **Step 5: Run** all three. Expected: PASS.
- [ ] **Step 6: Commit:** `feat(history): work out the meals a card shows`.

### Task 6: A student's history by month and by year

**Files:**
- Create: `MAIN/history/domain/meals/MealHistory.kt`, `MAIN/history/domain/meals/PeriodSummary.kt`
- Test: `TEST/history/domain/meals/MealHistoryTest.kt`, `PeriodSummaryTest.kt`

**Interfaces:**
- Consumes: Task 5.
- Produces:

```kotlin
data class MealHistory(
    val records: List<MealRecord>,
    /** Everything that may have been eaten without the app knowing the day. */
    val possible: List<PossibleMeal>,
    val firstDay: LocalDate, // the first scan, or the last transaction it shows if that is older
    val lastDay: LocalDate,  // the latest scan
)
/** Null without scans. */
fun mealHistory(scans: List<SavedScan>, carriesOver: Boolean, zone: TimeZone = CARD_TIME_ZONE): MealHistory?

sealed interface PeriodSummary { val total: MealBalance; val isEmpty: Boolean } // undated meals are in the total of the month their days end in
data class CalendarDay(
    val date: LocalDate, val meals: MealBalance,
    /** Shown as gray dots: missing from [meals] and not possible that day. Empty on a day without meals. */
    val notEaten: Set<Meal>,
    /** Part of an undated range, so it carries the band. */
    val isUndated: Boolean,
)
data class MonthSummary(val month: YearMonth, val days: List<CalendarDay> /* every day */, val undated: List<MealRecord> /* every range with a day in it */, …) : PeriodSummary
data class YearSummary(val year: Int, val months: List<MealBalance> /* twelve */, …) : PeriodSummary
fun MealHistory.summaryOf(month: YearMonth): MonthSummary
fun MealHistory.summaryOf(year: Int): YearSummary

/** Rows of seven from Monday, null outside the month. */
fun calendarWeeks(month: YearMonth): List<List<LocalDate?>>
```

- [ ] **Step 1: Write the failing `MealHistoryTest`:**
  - `one scan has the meals it shows`: last transaction 21 December 0/2/1, scanned on the 22nd: 0/2/1 on 21 December; `firstDay` is the 21st, `lastDay` the 22nd, and every meal is possible on the 22nd only.
  - `one scan after a purchase has no meals`: no records; `firstDay == lastDay`.
  - `later scans add to the first one and count nothing twice`: the scan above, then one lunch on 22 December (counter +3, last transaction 22 December 0/1/0): 4 meals in all, and 0/1/0 on 22 December.
  - `an unreadable scan is left out`: the scans before and after it are compared with each other.
  - `meals on the same day are added up`: lunch and then dinner scanned on 15 December give one dated record 0/1/1.
  - `a replacement card starts from its own first scan`: uid changes with a higher counter and other balances, last transaction a purchase; no records from that step, and every meal is possible from the old card's last scan to the new card's first, on that first day only from its last known meal on.
  - `two cards scanned in turn are each compared with themselves`: A, B, A with one lunch on A gives that lunch.
  - `a meal forgotten before a new month counts only where meals carry over`: the first two rows of Task 5's table over a month's end, as scans.
  - `the day of the latest scan goes on after its last meal`: scans on 14, 15 and 17 December, one lunch dated 15 and one dated 17. Only a lunch and a dinner on the 17th are possible.
  - `a deleted history does not call its meals skipped`: `startsEmpty` with the last transaction 22 December 0/1/0, then a dinner that day. The record is 0/0/1, and a lunch is possible on the 22nd.
- [ ] **Step 2: Write the failing `PeriodSummaryTest`,** building `MealHistory` by hand:
  - `undated meals count in their month and year`: one undated lunch, 15–16 December, is in December's total and its `undated`, in December's count in the year and in the year's total. Both days are `isUndated` and have no meals of their own.
  - `a day inside a band keeps its dated meals`: a dated lunch on 17 December and an undated breakfast, 14–17 December. The 17th has `meals = 0/1/0`, `isUndated`, and only the dinner is `notEaten`.
  - `meals before the last one of the day are not eaten`: on the day of the latest scan a dinner leaves breakfast and lunch `notEaten`, a lunch only the breakfast.
  - `a day without meals has no gray dots`: `notEaten` is empty.
  - `a range over a month's end counts in the month it ends in`: one undated lunch, 30 November to 2 December, is in December's total and count in the year, not in November's. Both months have it in `undated`, and their days in it are `isUndated`. From 31 December to 1 January it is in the new year's total, not in the old one's.
  - `isEmpty` is false for a month whose only meals are undated, and for one that such a range only starts in.
  - `calendarWeeks`: December 2026 starts on a Tuesday (one null first) and has five rows; February 2027 has exactly four full rows; February 2028 ends on the 29th.
- [ ] **Step 3: Run both.** Expected: do not compile.
- [ ] **Step 4: Implement.** Group scans by `cardUid`, compare neighbours within each group, and sort records by their last day. `possible` joins those of every step, and the meals from the last known one on for the day of the latest scan. Each step passes `dateMeals` the meals counted so far for the day `before` was last seen. The first scan of the student goes through `mealsAtFirstScan`, and so does the first scan of each later card, with the day any earlier card was last seen.
- [ ] **Step 5: Run both.** Expected: PASS.
- [ ] **Step 6: Commit:** `feat(history): add up meals by month and year`.

### Task 7: Turning history on

**Files:**
- Create: `MAIN/history/presentation/ScanEveryMealDialog.kt`
- Modify: both `strings.xml`, `MAIN/ui/components/ConfirmDialog.kt`, `MAIN/card/presentation/settings/SettingsViewModel.kt`, `SettingsScreen.kt`, `MAIN/MenzomatApp.kt`, `MAIN/di/SharedModule.kt`
- Test: `SettingsViewModelTest.kt`, UI test `SettingsScreenTest.kt`

**Interfaces:**
- Consumes: `HistoryRepository.setOn` and the settings (Task 3).
- Produces:

```kotlin
// SettingsViewModel takes history: HistoryRepository as its last parameter; SettingsActions gains
fun onToggleHistory(isOn: Boolean)

@Composable internal fun ScanEveryMealDialog(onDismiss: () -> Unit)
// ui/components
/** Something to read, with one button. Closing it any way is [onDismiss]. */
@Composable fun MessageDialog(icon: ImageVector, title: String, text: String, buttonText: String, onDismiss: () -> Unit)
```

- [ ] **Step 1: Add the strings** (all of history's, so later tasks only use them):

| Name | English | Serbian |
|---|---|---|
| `nav_card` | Card | Kartica |
| `nav_history` | History | Istorija |
| `history_title` | Meal history | Istorija obroka |
| `history_about` | See what you eat by day and month. | Vidi šta jedeš po danima i mesecima. |
| `history_privacy` | Everything stays on this phone. You can change this anytime. | Sve ostaje na ovom telefonu. Ovo možeš da promeniš u svakom trenutku. |
| `history_turn_on` | Turn on | Uključi |
| `history_scan_every_meal` | Scan your card after every meal | Prisloni karticu posle svakog obroka |
| `history_scan_every_meal_why` | Otherwise meals can be missing or have no date. | Inače neki obroci mogu da nedostaju ili da budu bez datuma. |
| `history_got_it` | Got it | Razumem |
| `history_save_name` | Save %1$s? | Sačuvati: %1$s? |
| `history_off` | History is off | Istorija je isključena |
| `history_month` / `history_year` | Month / Year | Mesec / Godina |
| `history_earlier` / `history_later` | Earlier / Later | Ranije / Kasnije |
| `history_meals` (plurals, the word only) | meal, meals | obrok, obroka, obroka |
| `history_total` | Total | Ukupno |
| `history_no_meals` | No meals | Nema obroka |
| `history_undated` | Undated, %1$s | Bez datuma, %1$s |
| `history_not_known` | not known | nije poznato |
| `history_description` | %1$s: %2$s | %1$s: %2$s |
| `history_weekdays` | M T W T F S S | P U S Č P S N |
| `history_months` | J F M A M J J A S O N D | J F M A M J J A S O N D |
| `history_delete` | Delete history | Obriši istoriju |
| `history_delete_title` | Delete the history of %1$s? | Obrisati istoriju (%1$s)? |

The delete dialog reuses `delete_data_confirm` and `delete_data_cancel`.

- [ ] **Step 2: Write the failing `SettingsViewModelTest` case** (with `FakeHistoryRepository`): `the history switch turns history on and off`, through `setOn`.
- [ ] **Step 3: Run `SettingsViewModelTest`.** Expected: does not compile.
- [ ] **Step 4: Implement** `onToggleHistory`, and run it again. Expected: PASS.
- [ ] **Step 5: Build the UI.** Share the frame of `ConfirmDialog` with the new `MessageDialog`, keeping `ConfirmDialog`'s look and signature. Settings gets a section `nav_history` with one `SwitchRow` (`history_title`), above Quick access. `MenzomatApp` shows `ScanEveryMealDialog` over everything while `isHistoryReminderDue`, whichever place turned history on; closing it calls `dismissHistoryReminder`.
- [ ] **Step 6: Extend `SettingsScreenTest`:** the switch reports. Run `./gradlew :androidApp:assembleDebugAndroidTest` and `StringResourcesParityTest`. Expected: BUILD SUCCESSFUL, PASS.
- [ ] **Step 7: Commit:** `feat(history): turn meal history on in Settings`.

### Task 8: The History tab's state

**Files:**
- Create: `MAIN/history/presentation/HistoryUiState.kt`, `HistoryActions.kt`, `HistoryViewModel.kt`
- Modify: `MAIN/di/SharedModule.kt`
- Test: `TEST/history/presentation/HistoryViewModelTest.kt`

**Interfaces:**
- Consumes: Tasks 3 and 6, `StudentOption` (Task 4).
- Produces:

```kotlin
enum class PeriodMode { Month, Year }
data class UnsavedCard(val name: String?)
data class ShownPeriod(
    val summary: PeriodSummary, val canGoEarlier: Boolean, val canGoLater: Boolean,
    /** Whether any meal was ever counted for this student. */
    val hasMealsEver: Boolean,
)
data class HistoryUiState(
    val isLoaded: Boolean = false, val isOn: Boolean = false,
    /** The last card read, while history is on and it is not saved; a closed notice does not matter here. */
    val unsavedCard: UnsavedCard? = null,
    val students: List<StudentOption> = emptyList(), val selected: StudentOption? = null,
    val period: ShownPeriod? = null, // null exactly when nobody is selected
)
@Stable interface HistoryActions {
    fun onTurnOn(); fun onSaveCard(); fun onSelectStudent(id: Long); fun onDeleteStudent(id: Long)
    fun onSelectMode(mode: PeriodMode); fun onEarlier(); fun onLater(); fun onOpenMonth(month: YearMonth)
}
object NoHistoryActions : HistoryActions
class HistoryViewModel(history: HistoryRepository, savedCards: SavedCardRepository, settings: SettingsRepository, cards: CardRepository, profiles: ProfileRegistry)
    : ViewModel(), HistoryActions {
    val uiState: StateFlow<HistoryUiState>
    fun onToday(today: LocalDate) // not loaded until the first call
}
```

- [ ] **Step 1: Write the failing tests:**
  - `the student of the last card read is selected`; `otherwise the one scanned last`; `a chosen student stays until the next scan`; `a deleted history selects another student`, and `a student who starts anew stays selected`.
  - `opens on the current month`; `the arrows stop at the first day and at today`, in both modes, also when that day is a last transaction months before the first scan; `tapping a month in the year opens it`; `switching between month and year keeps the place`; `a scan returns to the current month and keeps the mode`.
  - `a clock behind the first scan shows its own month with both arrows off`: first scan 14 December 2026, today 3 November 2026. (Review Focus 2; `coerceIn` throws when the limits are swapped)
  - `a card that is not saved is offered even after its notice was closed`; `nothing is offered while history is off`; `history stays readable while off`.
  - `turning on here does not save the card on screen`: only `setOn(true)` is called.
- [ ] **Step 2: Run `HistoryViewModelTest`.** Expected: does not compile.
- [ ] **Step 3: Implement.** Keep what the user picked (student, month) together with the `readAtEpochMillis` of the last dump, and ignore it once another dump takes its place, scanned or opened from the saved cards; the mode is kept apart. Never collect `CardRepository.scans`: a second collector would start a second NFC read. Recompute `mealHistory` only when the scans change; its `carriesOver` is `profiles.byId(key.profileId)?.carriesMealsOver ?: false`.
- [ ] **Step 4: Run** it and `SharedModuleTest`. Expected: PASS.
- [ ] **Step 5: Commit:** `feat(history): decide what the History tab shows`.

### Task 9: The History screen

**Files:**
- Create: `MAIN/history/presentation/HistoryRoute.kt`, `HistoryScreen.kt`, `StudentHeader.kt`, `components/PeriodBar.kt`, `components/MonthCalendar.kt`, `components/YearTable.kt`, `components/UndatedMeals.kt`
- Modify: `MAIN/ui/theme/Color.kt`, `MAIN/ui/platform/PlatformServices.kt`, `shared/src/androidMain/kotlin/st/misa/menzomat/ui/platform/AndroidPlatformServices.kt`, `androidApp/src/androidTest/kotlin/st/misa/menzomat/TestPlatform.kt`
- Test: `ContrastTest.kt`, `TEST/history/presentation/YearShadeTest.kt`, UI test `androidApp/src/androidTest/kotlin/st/misa/menzomat/history/presentation/HistoryScreenTest.kt`

**Interfaces:**
- Consumes: Task 8, `StudentMenu` (Task 4), strings from Tasks 4 and 7.
- Produces:

```kotlin
@Composable fun HistoryRoute(onOpenSettings: () -> Unit, isReading: Boolean, modifier: Modifier = Modifier)
@Composable fun HistoryScreen(state: HistoryUiState, actions: HistoryActions, today: LocalDate, isReading: Boolean,
    onOpenSettings: () -> Unit, modifier: Modifier = Modifier)

// Color.kt
class MealColors(val breakfast: Color, val lunch: Color, val dinner: Color, val notEaten: Color)
internal fun mealColors(scheme: ColorScheme): MealColors        // by the scheme's luminance, so also with wallpaper colors
class CellShade(val container: Color, val content: Color)
internal fun yearShades(scheme: ColorScheme): List<CellShade>   // five, fewest meals first
/** Which of the five shades a month's [count] gets when the busiest month of any meal has [highest]. */
internal fun yearShadeIndex(count: Int, highest: Int): Int

// DateFormatter gains
fun dayRange(first: LocalDate, last: LocalDate): String // "14–17 Dec", "30 Nov – 2 Dec"
```

- [ ] **Step 1: Write the failing tests.** `ContrastTest`: in both schemes every meal color reaches 3:1 on `surfaceContainerLow`, and every `CellShade` 4.5:1 between its two colors. `YearShadeTest`: `(1, 20)` is 0, `(4, 20)` is 0, `(5, 20)` is 1, `(20, 20)` is 4, `(1, 1)` is 4.
- [ ] **Step 2: Run** both. Expected: do not compile.
- [ ] **Step 3: Add the colors.** Text on the year cells is `Neutral.T6` or white, as given; those pairs were computed at 5.2:1 or more, and the meal colors at 3.2:1 or more on the card.

| | Light | Dark |
|---|---|---|
| Breakfast, lunch, dinner | `#B08400` `#009090` `#B8433C` | `#C2951A` `#1FA3A3` `#D9675F` |
| Not eaten | the scheme's `outlineVariant` | the same |
| Year cells 1 to 5 | `#CDEBEB` `#A0DCDC` `#6CC5C5` (T6 text), `#237878` `#005555` (white) | `#1E3B3B` `#235252` `#2A6B6B` (white), `#40B8B8` `#A0DCDC` (T6 text) |

- [ ] **Step 4: Run** both. Expected: PASS.
- [ ] **Step 5: Build the screen** as in the mockup and the spec's "History" section, with these decisions:
  - Top bar like the card screen's (`ScreenInsets`, `pinnedScrollBehavior`, `titleStartingAt`): title `nav_history`, a trash icon (`history_delete`) while a student is selected, Settings. The trash opens a destructive `ConfirmDialog`; a student without a name uses `holder_unknown`.
  - `StudentHeader`, shared with the Card tab's `HolderHeader`: the name over "index · city", without a background, opening a `StudentMenu` as wide as the page's cards. With one student: no arrow, not clickable.
  - `PeriodBar`: Month and Year as the connected button group from Settings' theme row; arrows are `IconButton`s, disabled at the limits; the label is `monthAndYear` or the year.
  - Cards have the shape and color of `InfoCard`, as on the card screen.
  - Spacing: `spacing.medium` between the page's parts, inside the card, between its sections (totals, calendar or table, a month's undated ranges) and on both sides of the line above the undated ranges; `spacing.small` between the big number and its legend and between two undated ranges, which share one line above them. The period bar's 48dp buttons overlap the gaps by 12dp, so the 24dp arrows sit 16dp from their neighbours.
  - `MonthCalendar`: seven equal columns; each week as tall as its tallest day (`IntrinsicSize.Min`, so the band fills it) with 4dp under the dots and 4dp between weeks, never a fixed height, and the last week's 4dp counted into the gap below it; the day number over three fixed columns (breakfast, lunch, dinner) of 6dp dots, stacked downwards and capped at three. `notEaten` meals show a gray dot; other missing places stay empty. The band is `secondaryContainer`, rounded where the range begins and ends and square where it wraps to the next row or goes on in another month; overlapping ranges share one band. A dot on the band has a 1dp ring in `surfaceContainerLow`, since the colors alone are below 3:1 there. Days after today are dimmed and today's number sits in a `primary` circle.
  - `YearTable`: a label column and twelve equal columns; the meal rows' labels carry their totals; blank cells for zero; then a thin line and the bold, unshaded total row, whose label has no number. Every month with meals is one button that opens it.
  - Totals use `history_meals`; undated ranges are written under the calendar as `history_undated` with `dayRange` and the meals in the `meal_times` style.
  - `dayRange` on Android uses `android.icu.text.DateIntervalFormat` with skeleton `dMMM`, in UTC; the test platform returns `"$first/$last"`.
  - A day with meals or in a band, and a month with meals, is one semantics node worded with `history_description`: the date and its meals, or `history_not_known`.
  - `isReading` shows the same `LinearProgressIndicator` as the card screen.
  - The states of the spec's table: off and no history yet (`history_title`, `history_about`, `history_privacy`, `history_turn_on`); off with history (`history_off` notice with `history_turn_on`); on and no history yet (the card screen's `prompt_title`, or the card's name with a `card_save` button); an unsaved card above a shown history (`history_save_name` notice with `card_save_confirm`); no meals ever (`history_scan_every_meal`); an empty period (`history_no_meals`).
- [ ] **Step 6: Write `HistoryScreenTest`:** each of those states shows its text and reports its action; one lunch and two dinners on a day is read out with both meals; the dropdown lists two students and reports the choice; with one student there is nothing to open; the trash asks before reporting; tapping a month in the year reports it; the arrows are disabled at the limits.
- [ ] **Step 7: Run** `./gradlew :androidApp:assembleDebugAndroidTest`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 8: Commit:** `feat(history): show meals by month and year`.

### Task 10: The bottom bar

**Files:**
- Create: `MAIN/MainNavigation.kt`
- Modify: `MAIN/MenzomatApp.kt`, `MAIN/card/presentation/card/CardViewModel.kt`
- Test: `CardViewModelTest.kt`, UI test `androidApp/src/androidTest/kotlin/st/misa/menzomat/MainNavigationTest.kt`, and by hand below

**Interfaces:**
- Consumes: `HistoryRoute` (Task 9), `CardStatus` (Task 3).
- Produces:

```kotlin
// CardViewModel gains
/** A scan ended that the History tab cannot show: an error, a card that is not saved, or any card while history is off. */
val needsCardScreen: Flow<Unit>

internal enum class MainTab { Card, History }
@Composable internal fun MainNavigation(selected: MainTab, onSelect: (MainTab) -> Unit, content: @Composable (MainTab) -> Unit)
```

- [ ] **Step 1: Write the failing tests.** `CardViewModelTest`: `a scan of a saved card needs the card screen only while history is off`; `a card that is not saved, not eligible or not read needs it always`; `opening a saved card does not`. `MainNavigationTest`: both destinations are shown with the right one selected, and selecting reports the other.
- [ ] **Step 2: Implement** `needsCardScreen`, and `MainNavigation`: a `NavigationBar` under the content, or a `NavigationRail` at the start from `WIDTH_DP_MEDIUM_LOWER_BOUND`. Each takes the system-bar inset on its own side and the content consumes it, so the screens' `ScreenInsets` do not add it again. Keep each tab's scroll position with a `SaveableStateHolder`.
- [ ] **Step 3: Wire it into `MenzomatNavHost`,** where the card screen is now, so Settings and the back preview cover the bar too:
  - The tab is `rememberSaveable`, inside `key(cardTaps)`, so a card tap lands on Card.
  - Get `CardViewModel` here with `koinViewModel()`, not only in `CardRoute`: it reads the cards, and after a restart on History `CardRoute` is never shown. (Review Focus 1)
  - `needsCardScreen` switches to Card. Another scan needs no code here, since `HistoryViewModel` selects the student itself.
  - Back on History goes to Card, unless Settings is open.
- [ ] **Step 4: Build and install the mock** on an emulator: `./gradlew :shared:testAndroidHostTest --tests '*CardViewModelTest*' :androidApp:assembleDebugAndroidTest :androidApp:installMock`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Walk through it** with the made-up dumps of Task 4:
  1. First card: the notice, "Save"; History says what it does, "Turn on", the reminder, "Got it"; then it shows the meals of the card's last transaction, the same number as on the Card tab, or says to scan after every meal if that was a purchase.
  2. The same card one lunch later (balance −1, counter +3, last transaction lunch 1, today's date): the lunch appears, also when scanned while on History.
  3. Another student's card while on History: switches to Card with the notice; close it, and History still offers that card.
  4. Save a card with history off, turn history on in Settings, then scan it one lunch later: the lunch counts. Delete that card on the Card tab and scan it again: its history is still there, and nothing is added until it is saved again.
  5. A top-up and then a dinner on the same day (counter +5, last transaction dinner 1): the dinner is added to the day's lunch. A lunch three days later and one on a day in between, scanned only after the later one (counter +6, balance −2): the later one on its date, and a band over the two days between with the other under "Undated". A breakfast, a lunch and two dinners that were not scanned, and the next day only a top-up (counter +14, last transaction a purchase): all four under "Undated", up to the day of the top-up. On a Novi Sad card, a dinner on the last day of a month that was not scanned and a lunch on the 1st (counter +6, lunch and dinner −1, left to buy at the days of the new month): the dinner on its own day.
  6. Review Focus 1: on History, press Home, `adb shell am kill st.misa.menzomat.mock`, reopen from Recents, replay a card. Expected: it is read.
  7. Light and dark, Serbian and English, largest font, landscape (rail), TalkBack on one day and one month; the date range reads well in both languages.
- [ ] **Step 6: Commit:** `feat: add a bottom bar with Card and History`.

### Task 11: Documents and the full check

**Files:**
- Modify: `docs/privacy-policy.md`, `README.md`, `AGENTS.md`

- [ ] **Step 1: Privacy policy,** in both languages, under what is handled, where it is stored and how to delete it, with a new date: the last card read is kept as before, and any other only once the user saves it; a saved card keeps name, faculty, index, year of study, and one copy of the latest card, with its chip number and without the national id; meal history is off by default and, once on, adds the meal, cash and transaction numbers of each scan of the saved cards; a closed notice remembers only the card's chip number; it stays on the phone and out of backups; the trash icon on the Card tab deletes the card on screen and, if it was saved, its copy, the one in History deletes that student's history, turning history off deletes nothing, uninstalling deletes everything. The policy calls the last card read "the saved card" today: reword those places. Do the same in the README's Privacy part, in two sentences.
- [ ] **Step 2: `AGENTS.md`:** the `history/` folder in Layout; a "Saved cards and meal history" section with how the two relate (a saved card is the base, history adds scans to it, turning on starts from the copies), the key, the counting and dating rules with what is still unproven, and a correction where the last transaction is described: it starts over every day, not only with a top-up (from the user); when a place in the calendar is gray and when it is blank, and that `scans` has one collector; Room (3.x next to Glance's 2.x, the SQLite 3.18 limit, committed schemas, a migration for every change); the bottom bar in "Navigation and motion"; `MessageDialog` and the History tab while off as the exceptions to labels only; the counter now being `StudentCard.transactionCounter`; how `withoutNationalId` keeps the national id out of the copies, and that opening one goes through `CardRepository.show`, so the widget follows.
- [ ] **Step 3: Run the full checks:** `./gradlew :shared:testAndroidHostTest :shared:compileCommonMainKotlinMetadata :androidApp:assembleDebugAndroidTest :androidApp:assembleMock`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Look at it on the phone** with `installMock`, and check scrolling on the calendar and the year table.
- [ ] **Step 5: Commit:** `docs: describe saved cards and meal history`.

## Before the release, with the user

These need real cards or a release decision, so they are not part of the tasks above.

- **Prove the counting rules** on real scans, first of all that a new day starts the last transaction over: before and after one meal; one scan in the evening after lunch and dinner; before and after a top-up; one scan after a lunch, a top-up and a dinner; before and after adding only cash; the first scan of a day after eating the day before; and across the month change (31 December, then the first use in January), which must also show left to buy starting at 31 of each meal and Novi Sad's balance going on. Each pair that disagrees becomes a test in `MealCountTest` and a fix. Do not release before this.
- Release notes for `versionCode` 10 in both `fastlane` locales, and the baseline profile recorded again, as `AGENTS.md` describes for a feature release.
