package st.misa.menzomat.history.data

import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.data.profile.studentcenter.StudentCenterProfile
import st.misa.menzomat.card.data.profile.studentcenter.StudentCenters
import st.misa.menzomat.card.data.profile.studentcenter.cardDump
import st.misa.menzomat.card.data.profile.studentcenter.currentCard
import st.misa.menzomat.card.data.profile.studentcenter.padded
import st.misa.menzomat.card.data.profile.studentcenter.text
import st.misa.menzomat.card.data.profile.studentcenter.with
import st.misa.menzomat.card.domain.model.AppSettings
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.StudyLevel
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.fake.FakeSettingsRepository
import st.misa.menzomat.history.data.local.DayMealEntity
import st.misa.menzomat.history.data.local.DismissedCardEntity
import st.misa.menzomat.history.data.local.HistoryDao
import st.misa.menzomat.history.data.local.HistoryDatabase
import st.misa.menzomat.history.data.local.MealNoteEntity
import st.misa.menzomat.history.data.local.SavedCardEntity
import st.misa.menzomat.history.domain.CardSnapshotReader
import st.misa.menzomat.history.domain.model.DayMeal
import st.misa.menzomat.history.domain.model.MealNote
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedHistory
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.StudentDetails
import st.misa.menzomat.history.domain.model.StudentKey
import st.misa.menzomat.history.domain.model.UndatedAnswer
import st.misa.menzomat.history.domain.repository.CardStatus
import java.lang.reflect.Proxy
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class DefaultHistoryRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder<HistoryDatabase>().setDriver(BundledSQLiteDriver()).build()
    private val dao = database.historyDao()
    private val settings = FakeSettingsRepository()
    private val snapshots = CardSnapshotReader(
        ProfileResolver(ProfileRegistry(StudentCenters.all.map(::StudentCenterProfile))),
    )
    private val repository = repository(dao)

    /** Made up. */
    private val nationalId = "0101990123456"
    private val anasKey = StudentKey("ns", 4, "209/22")
    private val ana = StudentDetails("ANA", "ANIC", 4, StudyLevel.Undergraduate)

    @AfterTest
    fun tearDown() = database.close()

    private fun repository(dao: HistoryDao) = DefaultHistoryRepository(dao, snapshots, settings)

    /** A Novi Sad card; [counter] tells its scans apart. */
    private fun card(
        uid: String = "04AA",
        index: String = "209/22",
        facultyId: Int = 4,
        counter: Int? = 991,
        readAt: Long = 1_000,
    ): CardDump {
        val files = currentCard.with(
            0 to padded(text("ANA") + text("ANIC") + text(nationalId), 256),
            3 to counter?.let { byteArrayOf(it.toByte(), (it shr 8).toByte(), 0, 0).toHexString() },
            7 to padded(byteArrayOf(facultyId.toByte(), 3, 6).toHexString() + index.encodeToByteArray().toHexString(), 22),
        )
        return cardDump(files).copy(uid = uid, readAtEpochMillis = readAt)
    }

    private fun withoutNationalId(card: CardDump): CardDump = assertNotNull(snapshots.snapshotOf(card)).card

    private suspend fun savedIds(): List<Long> = repository.cards.first().map { it.id }

    private suspend fun scansOf(studentId: Long): List<SavedScan> = repository.history(studentId).first().scans

    private suspend fun answersOf(studentId: Long): List<MonthAnswer> = repository.history(studentId).first().answers

    private suspend fun countersOf(studentId: Long): List<Int> = scansOf(studentId).map { it.numbers.counter }

    private suspend fun saveNew(card: CardDump): Long {
        repository.save(card)
        return assertIs<CardStatus.Saved>(repository.statusOf(card).first()).studentId
    }

    // Saved cards, with history off.

    @Test
    fun `a card is not saved until asked`() = runTest {
        repository.onCardRead(card())
        assertEquals(emptyList(), repository.cards.first())
        assertEquals(CardStatus.NotSaved(anasKey, ana, isNoticeDismissed = false), repository.statusOf(card()).first())

        repository.save(card())
        val saved = repository.cards.first().single()
        assertEquals(anasKey, saved.key)
        assertEquals(ana, saved.details)
        assertEquals(CardStatus.Saved(saved.id), repository.statusOf(card()).first())
    }

    @Test
    fun `a saved card is replaced by its next scan and adds no history`() = runTest {
        val id = saveNew(card())
        val next = card(counter = 994, readAt = 2_000)
        repository.onCardRead(next)

        assertEquals(withoutNationalId(next), repository.cardOf(id))
        assertEquals(listOf(id), savedIds())
        assertEquals(emptyList(), repository.students.first())
        assertEquals(emptyList(), scansOf(id))
    }

    /** Doctoral years share the label of master's years since, and the level was renamed with that. */
    @Test
    fun `a student stored under the old name of the postgraduate level is still shown`() = runTest {
        saveNew(card())
        database.useWriterConnection { it.executeSQL("UPDATE students SET study_level = 'Master'") }

        assertEquals(StudyLevel.Postgraduate, repository.cards.first().single().details.studyLevel)
    }

    @Test
    fun `the saved card read last comes first`() = runTest {
        val first = saveNew(card(uid = "04AA", index = "1/22", readAt = 1_000))
        val second = saveNew(card(uid = "04BB", index = "2/22", readAt = 2_000))
        assertEquals(listOf(second, first), savedIds())

        repository.onCardRead(card(uid = "04AA", index = "1/22", readAt = 3_000))
        assertEquals(listOf(first, second), savedIds())
    }

    @Test
    fun `the saved card read last is followed with its latest copy`() = runTest {
        assertNull(repository.lastRead.first())
        val own = card(uid = "04AA", index = "1/22", readAt = 1_000)
        val friends = card(uid = "04BB", index = "2/22", readAt = 2_000)
        repository.save(own)
        repository.onCardRead(friends)
        assertEquals(withoutNationalId(own), repository.lastRead.first())

        repository.save(friends)
        assertEquals(withoutNationalId(friends), repository.lastRead.first())

        val ownAgain = card(uid = "04AA", index = "1/22", counter = 994, readAt = 3_000)
        repository.onCardRead(ownAgain)
        assertEquals(withoutNationalId(ownAgain), repository.lastRead.first())

        repository.deleteCard(ownAgain)
        assertEquals(withoutNationalId(friends), repository.lastRead.first())
    }

    @Test
    fun `a saved card has no national id`() = runTest {
        val written = nationalId.encodeToByteArray().toHexString()
        assertTrue(written in card().toString())

        val id = saveNew(card())
        assertFalse(written in assertNotNull(dao.savedCard(id)).dump)
        repository.onCardRead(card(readAt = 2_000))
        assertFalse(written in assertNotNull(dao.savedCard(id)).dump)
    }

    @Test
    fun `a new card of the same student replaces the old one`() = runTest {
        val id = saveNew(card(uid = "04AA"))
        val replacement = card(uid = "04BB", readAt = 2_000)
        assertEquals(CardStatus.Saved(id), repository.statusOf(replacement).first())

        repository.onCardRead(replacement)
        assertEquals(listOf(id), savedIds())
        assertEquals("04BB", repository.cardOf(id)?.uid)
    }

    @Test
    fun `the same index at two faculties is two cards`() = runTest {
        val first = saveNew(card(uid = "04AA", facultyId = 4))
        val second = saveNew(card(uid = "04BB", facultyId = 3))

        assertEquals(setOf(first, second), savedIds().toSet())
        assertEquals(listOf("04AA", "04BB"), listOf(first, second).map { repository.cardOf(it)?.uid })
    }

    @Test
    fun `a forced profile does not change whose card it is`() = runTest {
        settings.state.value = AppSettings(selection = ProfileSelection.Manual("bg"))
        repository.save(card())

        assertEquals("ns", repository.cards.first().single().key.profileId)
    }

    @Test
    fun `a scan that is not eligible leaves the copy as it was`() = runTest {
        val id = saveNew(card())
        val unreadable = card(counter = null, readAt = 2_000)
        assertEquals(CardStatus.NotEligible, repository.statusOf(unreadable).first())

        repository.onCardRead(unreadable)
        repository.save(unreadable)
        assertEquals(withoutNationalId(card()), repository.cardOf(id))
    }

    @Test
    fun `a closed notice is remembered for that card only`() = runTest {
        repository.dismissNotice("04AA")

        assertEquals(CardStatus.NotSaved(anasKey, ana, true), repository.statusOf(card(uid = "04AA")).first())
        assertEquals(CardStatus.NotSaved(anasKey, ana, false), repository.statusOf(card(uid = "04BB")).first())
    }

    @Test
    fun `saving a card forgets that its notice was closed`() = runTest {
        repository.dismissNotice("04AA")
        repository.save(card())
        repository.deleteCard(card())

        assertEquals(CardStatus.NotSaved(anasKey, ana, false), repository.statusOf(card()).first())
    }

    /** Saving also forgets that the notice was closed, which must not bring it back for a moment. */
    @Test
    fun `saving a card whose notice was closed never offers it anew`() = runTest {
        repeat(30) { number ->
            val card = card(uid = "04A$number", index = "$number/22")
            repository.dismissNotice(card.uid)
            val seen = mutableListOf<CardStatus>()
            val isWatching = CompletableDeferred<Unit>()
            val watching = launch(Dispatchers.Default) {
                repository.statusOf(card).onEach { seen += it; isWatching.complete(Unit) }.first { it is CardStatus.Saved }
            }
            isWatching.await()
            repository.save(card)
            watching.join()

            assertFalse(CardStatus.NotSaved(anasKey.copy(index = card.indexNumber()), ana, false) in seen, "seen $seen")
        }
    }

    private fun CardDump.indexNumber() = assertNotNull(snapshots.snapshotOf(this)).key.index

    @Test
    fun `a card is not saved when its closed notice cannot be forgotten`() = runTest {
        repository.dismissNotice("04AA")
        database.useWriterConnection {
            it.executeSQL("CREATE TRIGGER full_disk BEFORE DELETE ON dismissed_cards BEGIN SELECT RAISE(ABORT, 'The disk is full'); END")
        }
        repository.save(card())

        assertEquals(CardStatus.NotSaved(anasKey, ana, true), repository.statusOf(card()).first())
    }

    @Test
    fun `deleting a card leaves the other saved ones`() = runTest {
        val kept = saveNew(card(uid = "04AA", index = "1/22"))
        val deleted = saveNew(card(uid = "04BB", index = "2/22"))
        repository.deleteCard(card(uid = "04BB", index = "2/22"))

        assertEquals(listOf(kept), savedIds())
        assertNull(repository.cardOf(deleted))
    }

    @Test
    fun `a card that was not read whole is deleted with its copy all the same`() = runTest {
        val others = saveNew(card(uid = "04BB", index = "15/23"))
        saveNew(card())

        repository.deleteCard(card(counter = null, readAt = 2_000))

        assertEquals(listOf(others), savedIds())
    }

    /** A card that was given another index is another student, so two copies can have the same uid. */
    @Test
    fun `a card that was not read whole is deleted with its latest copy only`() = runTest {
        val before = saveNew(card(index = "1/20"))
        saveNew(card(readAt = 2_000))

        repository.deleteCard(card(counter = null, readAt = 3_000))

        assertEquals(listOf(before), savedIds())
    }

    @Test
    fun `deleting an incomplete read of a card that is not saved deletes nothing`() = runTest {
        val id = saveNew(card())

        repository.deleteCard(card(uid = "04BB", counter = null))

        assertEquals(listOf(id), savedIds())
    }

    @Test
    fun `a damaged copy is not offered as a card`() = runTest {
        val id = saveNew(card())
        dao.putCard(SavedCardEntity(id, readAt = 1_000, dump = "{ this is not json"))

        assertNull(repository.cardOf(id))
    }

    @Test
    fun `a damaged copy is passed over for the saved card read before it`() = runTest {
        val before = card(uid = "04AA", index = "1/22", readAt = 1_000)
        saveNew(before)
        val damaged = saveNew(card(uid = "04BB", index = "2/22", readAt = 2_000))
        dao.putCard(SavedCardEntity(damaged, readAt = 2_000, dump = "{ this is not json"))

        assertEquals(withoutNationalId(before), repository.lastRead.first())
    }

    // Saved cards and history together.

    @Test
    fun `turning history on starts from every saved card`() = runTest {
        val first = saveNew(card(uid = "04AA", index = "1/22", counter = 10, readAt = 1_000))
        val second = saveNew(card(uid = "04BB", index = "2/22", counter = 20, readAt = 2_000))
        repository.setOn(true)

        assertTrue(settings.state.value.isHistoryOn)
        assertEquals(listOf(second, first), repository.students.first().map { it.id })
        for ((id, readAt) in listOf(first to 1_000L, second to 2_000L)) {
            val scan = scansOf(id).single()
            assertEquals(Instant.fromEpochMilliseconds(readAt), scan.firstSeen)
            assertEquals(Instant.fromEpochMilliseconds(readAt), scan.lastSeen)
            assertFalse(scan.startsEmpty)
        }

        repository.onCardRead(card(uid = "04AA", index = "1/22", counter = 13, readAt = 3_000))
        repository.onCardRead(card(uid = "04BB", index = "2/22", counter = 23, readAt = 4_000))
        assertEquals(listOf(10, 13), countersOf(first))
        assertEquals(listOf(20, 23), countersOf(second))
    }

    @Test
    fun `a scan is read back with the numbers of its card`() = runTest {
        settings.setHistoryOn(true)
        val full = card()
        val withoutTransaction = cardDump(currentCard.with(4 to null)).copy(uid = "04AA", readAtEpochMillis = 2_000)
        val id = saveNew(full)
        repository.onCardRead(withoutTransaction)

        val expected = listOf(full, withoutTransaction).map { assertNotNull(snapshots.snapshotOf(it)).numbers }
        assertNull(expected[1].lastTransactionMeals)
        assertEquals(expected, scansOf(id).map { it.numbers })
    }

    @Test
    fun `a damaged copy does not keep the other cards from starting`() = runTest {
        val damaged = saveNew(card(uid = "04AA", index = "1/22"))
        val good = saveNew(card(uid = "04BB", index = "2/22"))
        dao.putCard(SavedCardEntity(damaged, readAt = 1_000, dump = "{ this is not json"))
        repository.setOn(true)

        assertEquals(listOf(good), repository.students.first().map { it.id })
        assertTrue(settings.state.value.isHistoryOn)
    }

    @Test
    fun `with history on saving a card starts its history`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())

        assertEquals(listOf(id), repository.students.first().map { it.id })
        assertEquals(listOf(991), countersOf(id))
    }

    @Test
    fun `a card that is not saved gets no history`() = runTest {
        repository.setOn(true)
        repository.onCardRead(card())

        assertEquals(emptyList(), repository.students.first())
        assertIs<CardStatus.NotSaved>(repository.statusOf(card()).first())
    }

    @Test
    fun `turning history off keeps updating the copy and adds no scans`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        repository.setOn(false)
        val next = card(counter = 994, readAt = 2_000)
        repository.onCardRead(next)

        assertFalse(settings.state.value.isHistoryOn)
        assertEquals(withoutNationalId(next), repository.cardOf(id))
        assertEquals(listOf(991), countersOf(id))
    }

    @Test
    fun `turned on again it goes on from the scans it has`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        repository.setOn(false)
        repository.onCardRead(card(counter = 994, readAt = 2_000))
        repository.setOn(true)
        repository.onCardRead(card(counter = 997, readAt = 3_000))

        assertEquals(listOf(991, 994, 997), countersOf(id))
    }

    @Test
    fun `turning history on twice adds nothing`() = runTest {
        val id = saveNew(card())
        repository.setOn(true)
        val scans = scansOf(id)
        repository.setOn(true)

        assertEquals(1, scans.size)
        assertEquals(scans, scansOf(id))
    }

    @Test
    fun `a scan while history is being turned on is kept`() = runTest {
        val id = saveNew(card())
        val copiesRead = CompletableDeferred<Unit>()
        val goOn = CompletableDeferred<Unit>()
        val waiting = repository(
            object : HistoryDao by dao {
                override suspend fun savedCards(): List<SavedCardEntity> {
                    val cards = dao.savedCards()
                    copiesRead.complete(Unit)
                    goOn.await()
                    return cards
                }
            },
        )
        val newer = card(counter = 994, readAt = 2_000)

        val turningOn = launch { waiting.setOn(true) }
        copiesRead.await()
        val scanning = launch { waiting.onCardRead(newer) }
        // Time enough for the scan to be saved first, if nothing held it back. The database runs in real time.
        withContext(Dispatchers.Default) { withTimeoutOrNull(300.milliseconds) { scanning.join() } }
        goOn.complete(Unit)
        joinAll(turningOn, scanning)

        assertEquals(withoutNationalId(newer), repository.cardOf(id))
        assertEquals(listOf(991, 994), countersOf(id))
    }

    @Test
    fun `a deleted card keeps its history and gets no new scans`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        repository.deleteCard(card())
        repository.onCardRead(card(counter = 994, readAt = 2_000))

        assertEquals(emptyList(), repository.cards.first())
        assertNull(repository.cardOf(id))
        assertEquals(listOf(id), repository.students.first().map { it.id })
        assertEquals(listOf(991), countersOf(id))
        // How the history of a card that is not saved any more is found when it is scanned again.
        val status = assertIs<CardStatus.NotSaved>(repository.statusOf(card()).first())
        assertEquals(repository.students.first().single().key, status.key)
    }

    @Test
    fun `saved again it carries on`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        repository.deleteCard(card())

        assertEquals(id, saveNew(card(counter = 997, readAt = 3_000)))
        assertEquals(listOf(991, 997), countersOf(id))
    }

    @Test
    fun `a deleted history keeps the card and starts anew`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        repository.onCardRead(card(counter = 994, readAt = 2_000))
        repository.deleteHistory(id)

        assertEquals(listOf(id), savedIds())
        val scan = scansOf(id).single()
        assertEquals(994, scan.numbers.counter)
        assertEquals(Instant.fromEpochMilliseconds(2_000), scan.firstSeen)
        assertTrue(scan.startsEmpty)
    }

    /** The database is stuck in a write that never ends. */
    @Test
    fun `history is turned off while a write hangs`() = runTest {
        saveNew(card())
        repository.setOn(true)
        val isStuck = CompletableDeferred<Unit>()
        val stuck = repository(
            object : HistoryDao by dao {
                override suspend fun dismiss(card: DismissedCardEntity) {
                    isStuck.complete(Unit)
                    awaitCancellation()
                }
            },
        )
        val write = launch { stuck.dismissNotice("04BB") }
        isStuck.await()

        withContext(Dispatchers.Default) { withTimeoutOrNull(2.seconds) { stuck.setOn(false) } }

        assertFalse(settings.state.value.isHistoryOn)
        write.cancelAndJoin()
    }

    @Test
    fun `history turned off while it is being turned on stays off`() = runTest {
        saveNew(card())
        val isStarting = CompletableDeferred<Unit>()
        val goOn = CompletableDeferred<Unit>()
        val waiting = repository(
            object : HistoryDao by dao {
                override suspend fun savedCards(): List<SavedCardEntity> {
                    isStarting.complete(Unit)
                    goOn.await()
                    return dao.savedCards()
                }
            },
        )

        val turningOn = launch { waiting.setOn(true) }
        isStarting.await()
        val turningOff = launch { waiting.setOn(false) }
        runCurrent()
        goOn.complete(Unit)
        joinAll(turningOn, turningOff)
        assertFalse(settings.state.value.isHistoryOn)

        waiting.setOn(true)
        assertTrue(settings.state.value.isHistoryOn)
    }

    @Test
    fun `a student whose history starts anew is never missing in between`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        val seen = mutableListOf<List<Long>>()
        val isWatching = CompletableDeferred<Unit>()
        val watching = launch(Dispatchers.Default) {
            repository.students.collect { students ->
                seen += students.map { it.id }
                isWatching.complete(Unit)
            }
        }
        isWatching.await()

        repeat(100) { repository.deleteHistory(id) }
        watching.cancelAndJoin()

        assertEquals(setOf(listOf(id)), seen.toSet())
    }

    @Test
    fun `a history that cannot start anew keeps the scans it had`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        repository.onCardRead(card(counter = 994, readAt = 2_000))
        database.useWriterConnection {
            it.executeSQL("CREATE TRIGGER full_disk BEFORE INSERT ON scans BEGIN SELECT RAISE(ABORT, 'The disk is full'); END")
        }
        repository.deleteHistory(id)

        assertEquals(listOf(991, 994), countersOf(id))
    }

    @Test
    fun `a history is deleted even when the copy is damaged`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        dao.putCard(SavedCardEntity(id, readAt = 1_000, dump = "{ this is not json"))
        repository.deleteHistory(id)

        assertEquals(emptyList(), scansOf(id))
        assertEquals(listOf(id), savedIds())
    }

    @Test
    fun `a history deleted while off leaves no scan and starts later as for any saved card`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        repository.setOn(false)
        repository.deleteHistory(id)

        assertEquals(listOf(id), savedIds())
        assertEquals(emptyList(), repository.students.first())
        assertEquals(emptyList(), scansOf(id))

        repository.setOn(true)
        assertFalse(scansOf(id).single().startsEmpty)
    }

    @Test
    fun `an answer is read back`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        val closed = MonthAnswer(YearMonth(2026, 11), eaten = null)
        val answered = MonthAnswer(YearMonth(2026, 12), MealBalance(breakfast = 1, lunch = 2, dinner = 3))
        repository.answer(id, closed)
        repository.answer(id, answered.copy(eaten = null))
        repository.answer(id, answered)

        assertEquals(listOf(closed, answered), answersOf(id))
    }

    @Test
    fun `a deleted history does not bring its answers back`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        repository.answer(id, MonthAnswer(YearMonth(2026, 12), MealBalance(1, 2, 3)))
        repository.deleteHistory(id)

        assertEquals(1, scansOf(id).size)
        assertEquals(emptyList(), answersOf(id))
    }

    @Test
    fun `an answer for a student who is gone does nothing`() = runTest {
        repository.setOn(true)
        val kept = saveNew(card(uid = "04AA", index = "1/22"))
        val gone = saveNew(card(uid = "04BB", index = "2/22"))
        val answer = MonthAnswer(YearMonth(2026, 12), MealBalance(1, 2, 3))
        repository.answer(kept, answer)
        repository.deleteCard(card(uid = "04BB", index = "2/22"))
        repository.deleteHistory(gone)

        repository.answer(gone, answer)

        assertEquals(emptyList(), answersOf(gone))
        assertEquals(listOf(answer), answersOf(kept))
    }

    private val day = LocalDate(2026, 12, 22)
    private val days = LocalDate(2026, 12, 14)..LocalDate(2026, 12, 17)

    private suspend fun enter(studentId: Long) {
        repository.setDayMeal(studentId, day, Meal.Lunch, 2)
        repository.answerUndated(studentId, days, MealBalance(1, 2, 3))
        repository.setNote(studentId, day, Meal.Lunch, "Soup")
    }

    private suspend fun assertHasEntries(studentId: Long) {
        val history = repository.history(studentId).first()
        assertEquals(listOf(DayMeal(day, Meal.Lunch, 2)), history.dayMeals)
        assertEquals(listOf(UndatedAnswer(days, MealBalance(1, 2, 3))), history.undatedAnswers)
        assertEquals(listOf(MealNote(day, Meal.Lunch, "Soup")), history.notes)
    }

    private suspend fun assertHasNoEntries(studentId: Long) {
        val history = repository.history(studentId).first()
        assertEquals(emptyList(), history.dayMeals)
        assertEquals(emptyList(), history.undatedAnswers)
        assertEquals(emptyList(), history.notes)
    }

    @Test
    fun `what the student enters is read back`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        repository.setDayMeal(id, day, Meal.Lunch, 1)
        repository.answerUndated(id, days, MealBalance.NONE)
        repository.setNote(id, day, Meal.Lunch, "Beans")
        enter(id)

        assertHasEntries(id)
    }

    @Test
    fun `a number changes the answers in the same step but only those still there`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        val eaten = MealBalance(1, 2, 3)
        val december = MonthAnswer(YearMonth(2026, 12), eaten, onLastDay = MealBalance(0, 0, 2))
        val undated = UndatedAnswer(days, eaten, onLastDay = MealBalance(0, 1, 0))
        repository.answer(id, december.copy(onLastDay = null))
        repository.answerUndated(id, days, eaten)
        assertNull(repository.history(id).first().undatedAnswers.single().onLastDay)

        val gone = MonthAnswer(YearMonth(2026, 11), eaten)
        repository.setDayMeal(id, day, Meal.Lunch, 1, listOf(december, gone), listOf(undated))

        val history = repository.history(id).first()
        assertEquals(listOf(DayMeal(day, Meal.Lunch, 1)), history.dayMeals)
        assertEquals(listOf(december), history.answers)
        assertEquals(listOf(undated), history.undatedAnswers)
    }

    @Test
    fun `entering nothing removes what was entered`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        enter(id)

        repository.setDayMeal(id, day, Meal.Lunch, null)
        repository.answerUndated(id, days, null)
        repository.setNote(id, day, Meal.Lunch, null)

        assertHasNoEntries(id)
    }

    @Test
    fun `a meal the app does not know is left out`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        enter(id)
        dao.putDayMeal(DayMealEntity(id, day.toString(), "Supper", 1))
        dao.putNote(MealNoteEntity(id, day.toString(), "Supper", "Bread"))

        assertHasEntries(id)
    }

    @Test
    fun `entries for a student who is gone do nothing`() = runTest {
        repository.setOn(true)
        val kept = saveNew(card(uid = "04AA", index = "1/22"))
        val gone = saveNew(card(uid = "04BB", index = "2/22"))
        enter(kept)
        repository.deleteCard(card(uid = "04BB", index = "2/22"))
        repository.deleteHistory(gone)

        enter(gone)
        repository.setDayMeal(gone, day, Meal.Lunch, null)
        repository.answerUndated(gone, days, null)
        repository.setNote(gone, day, Meal.Lunch, null)

        assertHasNoEntries(gone)
        assertHasEntries(kept)
    }

    @Test
    fun `a deleted history does not bring back what was entered`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())
        enter(id)
        repository.deleteHistory(id)

        assertEquals(1, scansOf(id).size)
        assertHasNoEntries(id)
    }

    /** As when the field with the note closes just before the history is deleted. */
    @Test
    fun `a note still being saved goes with its history`() = runTest {
        repository.setOn(true)
        val id = saveNew(card())

        val note = launch(start = CoroutineStart.UNDISPATCHED) { repository.setNote(id, day, Meal.Lunch, "Soup") }
        val delete = launch(start = CoroutineStart.UNDISPATCHED) { repository.deleteHistory(id) }
        joinAll(note, delete)

        assertEquals(1, scansOf(id).size)
        assertHasNoEntries(id)
    }

    @Test
    fun `storage that fails reads as nothing saved`() = runTest { assertReadsAsNothingSaved(failingDao()) }

    @Test
    fun `a database that cannot be opened reads as nothing saved`() = runTest {
        val driver = object : SQLiteDriver {
            override fun open(fileName: String): SQLiteConnection = throw SQLiteException("The disk is full")
        }
        val broken = Room.inMemoryDatabaseBuilder<HistoryDatabase>().setDriver(driver).build()
        assertReadsAsNothingSaved(broken.historyDao())
        broken.close()
    }

    private suspend fun assertReadsAsNothingSaved(dao: HistoryDao) {
        val failing = repository(dao)

        failing.save(card())
        failing.onCardRead(card())
        failing.dismissNotice("04AA")
        failing.deleteCard(card())
        failing.setOn(true)
        assertTrue(settings.state.value.isHistoryOn)
        failing.deleteHistory(1)
        failing.answer(1, MonthAnswer(YearMonth(2026, 12), eaten = null))
        failing.setDayMeal(1, LocalDate(2026, 12, 22), Meal.Lunch, 1)
        failing.setDayMeal(1, LocalDate(2026, 12, 22), Meal.Lunch, null)
        failing.answerUndated(1, days, MealBalance.NONE)
        failing.answerUndated(1, days, null)
        failing.setNote(1, LocalDate(2026, 12, 22), Meal.Lunch, "Soup")
        failing.setNote(1, LocalDate(2026, 12, 22), Meal.Lunch, null)

        assertNull(failing.cardOf(1))
        assertEquals(emptyList(), failing.cards.first())
        assertNull(failing.lastRead.first())
        assertEquals(emptyList(), failing.students.first())
        assertEquals(SavedHistory(emptyList(), emptyList()), failing.history(1).first())
        assertEquals(CardStatus.NotSaved(anasKey, ana, false), failing.statusOf(card()).first())
    }

    /** Each query fails the first [failures] times it is collected, after [first] of its answers. */
    private fun shakyDao(failures: Int, first: Int): HistoryDao = object : HistoryDao by dao {
        private fun <T> shaky(query: Flow<T>): Flow<T> {
            var collected = 0
            return flow {
                if (collected++ < failures) {
                    if (first > 0) emitAll(query.take(first))
                    error("The disk is busy")
                }
                emitAll(query)
            }
        }

        override fun studentsWithCard() = shaky(dao.studentsWithCard())
        override fun savedCardsLastReadFirst() = shaky(dao.savedCardsLastReadFirst())
        override fun studentsWithScans() = shaky(dao.studentsWithScans())
        override fun history(studentId: Long) = shaky(dao.history(studentId))
        override fun cardStatus(profileId: String, facultyId: Int, studentIndex: String, cardUid: String) =
            shaky(dao.cardStatus(profileId, facultyId, studentIndex, cardUid))
    }

    @Test
    fun `reads that fail for a while are made again`() = runTest {
        settings.setHistoryOn(true)
        val id = saveNew(card())
        val friend = card(uid = "04BB", index = "15/23")
        repository.dismissNotice("04BB")
        val answer = MonthAnswer(YearMonth(2026, 12), eaten = null)
        repository.answer(id, answer)
        val shaky = repository(shakyDao(failures = 3, first = 0))

        assertEquals(listOf(id), shaky.cards.first { it.isNotEmpty() }.map { it.id })
        assertEquals(withoutNationalId(card()), shaky.lastRead.first { it != null })
        assertEquals(listOf(id), shaky.students.first { it.isNotEmpty() }.map { it.id })
        val history = shaky.history(id).first { it.scans.isNotEmpty() }
        assertEquals(1, history.scans.size)
        assertEquals(listOf(answer), history.answers)
        assertEquals(CardStatus.Saved(id), shaky.statusOf(card()).first { it is CardStatus.Saved })
        shaky.statusOf(friend).first { it is CardStatus.NotSaved && it.isNoticeDismissed }
    }

    @Test
    fun `a failed read keeps what was shown and later changes still arrive`() = runTest {
        val id = saveNew(card())
        val seen = mutableListOf<Int>()
        val shaky = repository(shakyDao(failures = 1, first = 1))

        shaky.cards.onEach { cards ->
            seen += cards.size
            // The second answer comes from the query made anew.
            if (seen.size == 2) repository.save(card(uid = "04BB", index = "15/23"))
        }.first { it.size == 2 }

        assertFalse(0 in seen, "seen $seen")
        assertEquals(id, shaky.cards.first().first { it.key == anasKey }.id)
    }

    @Test
    fun `a cancelled write is not taken for a failed one`() = runTest {
        val cancelled = repository(
            object : HistoryDao by dao {
                override suspend fun savedCard(studentId: Long): SavedCardEntity? = throw CancellationException("The app moved on")
                override suspend fun dismiss(card: DismissedCardEntity) = throw CancellationException("The app moved on")
            },
        )

        assertFailsWith<CancellationException> { cancelled.dismissNotice("04AA") }
        assertFailsWith<CancellationException> { cancelled.cardOf(1) }
    }

    /** Fails in every function, those added later too. Like Room, a flow fails once it is collected. */
    private fun failingDao(): HistoryDao = Proxy.newProxyInstance(
        HistoryDao::class.java.classLoader,
        arrayOf(HistoryDao::class.java),
    ) { _, method, _ ->
        if (method.returnType == Flow::class.java) flow<Nothing> { error("The disk is full") } else error("The disk is full")
    } as HistoryDao
}
