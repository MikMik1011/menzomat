package st.misa.menzomat.card.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import st.misa.menzomat.card.data.local.LastDumpStore
import st.misa.menzomat.card.domain.model.CardReadError
import st.misa.menzomat.card.domain.model.ScanEvent
import st.misa.menzomat.card.domain.nfc.TagLostException
import st.misa.menzomat.card.domain.nfc.UnsupportedTagException
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.core.domain.desfire.DesfireError
import st.misa.menzomat.fake.FakeDesfireCard
import st.misa.menzomat.fake.FakeNfcReader
import st.misa.menzomat.fake.FakeTag
import st.misa.menzomat.fake.StubProfile
import st.misa.menzomat.fake.tempFilePath
import st.misa.menzomat.fake.canteenAid
import st.misa.menzomat.fake.canteenCard
import okio.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultCardRepositoryTest {

    private class Harness(private val scope: TestScope, isListening: Boolean = true) {
        val reader = FakeNfcReader()
        val store = LastDumpStore(
            PreferenceDataStoreFactory.createWithPath(
                scope = scope.backgroundScope,
                produceFile = { tempFilePath("last.preferences_pb") },
            ),
        )

        /** Every card passed on, with the one stored at that moment. */
        val passedOn = mutableListOf<Pair<CardDump, CardDump?>>()
        var onCardRead: suspend (CardDump) -> Unit = { passedOn += it to store.dump.first() }
        val repository = DefaultCardRepository(
            reader,
            store,
            ProfileRegistry(listOf(StubProfile("ns", score = 100))),
            UnconfinedTestDispatcher(scope.testScheduler),
            { onCardRead(it) },
        )
        val events = mutableListOf<ScanEvent>()

        init {
            if (isListening) listen()
        }

        fun listen() {
            scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) {
                repository.scans.collect { events += it }
            }
        }

        /** DataStore touches real files, so wait in wall-clock time for the two events a read produces. */
        suspend fun tap(tag: FakeTag) {
            val expected = events.size + 2
            reader.tagFlow.emit(tag)
            awaitEvents(expected)
        }

        suspend fun awaitEvents(expected: Int) {
            withContext(Dispatchers.Default) {
                withTimeout(5.seconds) {
                    while (events.size < expected) {
                        scope.testScheduler.advanceUntilIdle()
                        delay(10)
                    }
                }
            }
        }
    }

    @Test
    fun `a good card emits started then completed and is stored`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.withCard(canteenCard()))

        assertEquals(ScanEvent.Started, h.events[0])
        val completed = assertIs<ScanEvent.Completed>(h.events[1])
        assertEquals("04AABBCC", completed.dump.uid)
        assertEquals(1, completed.dump.app(canteenAid)?.files?.size)
        assertEquals(completed.dump, h.repository.lastDump.first())
    }

    @Test
    fun `a completed read is passed on after it is stored`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.withCard(canteenCard()))

        val dump = assertIs<ScanEvent.Completed>(h.events[1]).dump
        assertEquals(listOf<Pair<CardDump, CardDump?>>(dump to dump), h.passedOn)
    }

    @Test
    fun `a completed read of a tapped card is passed on after it is stored`() = runTest {
        val h = Harness(this)
        h.repository.readTapped(FakeTag.withCard(canteenCard())) {}

        val dump = assertNotNull(h.repository.lastDump.first())
        assertEquals(listOf<Pair<CardDump, CardDump?>>(dump to dump), h.passedOn)
    }

    @Test
    fun `a failed read is not passed on`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.failing(TagLostException("gone")))
        h.tap(FakeTag.withCard(FakeDesfireCard(mapOf(Aid.PICC to emptyMap()))))

        assertTrue(h.passedOn.isEmpty())
    }

    @Test
    fun `a card is there to show while passing it on takes long`() = runTest {
        val h = Harness(this)
        h.onCardRead = { awaitCancellation() }
        h.reader.tagFlow.emit(FakeTag.withCard(canteenCard()))

        val shown = withContext(Dispatchers.Default) {
            withTimeout(5.seconds) { h.repository.lastDump.filterNotNull().first() }
        }
        assertEquals("04AABBCC", shown.uid)
    }

    @Test
    fun `showing a card stores it without an event or passing it on`() = runTest {
        val h = Harness(this)
        val dump = CardDump("04DDEEFF", readAtEpochMillis = 1_000, apps = emptyList())
        h.repository.show(dump)
        testScheduler.advanceUntilIdle()

        assertEquals(dump, h.repository.lastDump.first())
        assertTrue(h.events.isEmpty())
        assertTrue(h.passedOn.isEmpty())
    }

    @Test
    fun `clearing the last dump leaves no card to show`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.withCard(canteenCard()))
        assertNotNull(h.repository.lastDump.first())

        h.repository.clearLastDump()

        assertNull(h.repository.lastDump.first())
    }

    @Test
    fun `a tag that is not iso dep is reported as not desfire`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.failing(UnsupportedTagException()))
        assertEquals(ScanEvent.Failed(CardReadError.NotDesfire), h.events.last())
        assertNull(h.repository.lastDump.first())
    }

    @Test
    fun `a non desfire answer is reported as not desfire`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.withCard { byteArrayOf(0x6A, 0x82.toByte()) })
        assertEquals(ScanEvent.Failed(CardReadError.NotDesfire), h.events.last())
    }

    @Test
    fun `losing the card mid read is reported as tag lost and keeps the previous dump`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.withCard(canteenCard()))
        val previous = h.repository.lastDump.first()
        assertNotNull(previous)

        h.tap(FakeTag.failing(TagLostException("gone")))
        assertEquals(ScanEvent.Failed(CardReadError.TagLost), h.events.last())
        assertEquals(previous, h.repository.lastDump.first())
    }

    @Test
    fun `other io failures carry their message`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.failing(IOException("timeout")))
        assertEquals(ScanEvent.Failed(CardReadError.Communication("timeout")), h.events.last())
    }

    @Test
    fun `a card with no applications is reported`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.withCard(FakeDesfireCard(mapOf(Aid.PICC to emptyMap()))))
        assertEquals(ScanEvent.Failed(CardReadError.NoApplications), h.events.last())
    }

    @Test
    fun `a desfire status error aborts the read with a communication error`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.failing(DesfireError.Status(0x1C)))
        assertIs<ScanEvent.Failed>(h.events.last())
        assertIs<CardReadError.Communication>((h.events.last() as ScanEvent.Failed).error)
    }

    @Test
    fun `a canteen card tapped while the app is closed is read before anyone listens`() = runTest {
        val h = Harness(this, isListening = false)
        var recognized = 0

        h.repository.readTapped(FakeTag.withCard(canteenCard())) { recognized++ }

        assertEquals(1, recognized)
        assertEquals("04AABBCC", h.repository.lastDump.first()?.uid)
        h.listen()
        h.awaitEvents(2)
        assertEquals(ScanEvent.Started, h.events[0])
        assertIs<ScanEvent.Completed>(h.events[1])
    }

    @Test
    fun `another desfire card tapped while the app is closed changes nothing`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.withCard(canteenCard()))
        val stored = h.repository.lastDump.first()
        h.events.clear()
        val busPass = FakeDesfireCard(mapOf(Aid.PICC to emptyMap(), Aid(0x123456) to emptyMap()))
        var recognized = 0

        h.repository.readTapped(FakeTag(uid = "04DDEEFF") { run -> run(busPass) }) { recognized++ }
        testScheduler.advanceUntilIdle()

        assertEquals(0, recognized)
        assertTrue(h.events.isEmpty())
        assertEquals(stored, h.repository.lastDump.first())
        // Only the list of applications was asked for.
        assertEquals(listOf("906a000000"), busPass.sent)
    }

    @Test
    fun `the stored card is known by its uid even when it was lifted too soon to read`() = runTest {
        val h = Harness(this)
        h.tap(FakeTag.withCard(canteenCard()))
        val stored = h.repository.lastDump.first()
        h.events.clear()
        var recognized = 0

        h.repository.readTapped(FakeTag.failing(TagLostException("gone"))) { recognized++ }
        h.awaitEvents(2)

        assertEquals(1, recognized)
        assertEquals(listOf(ScanEvent.Started, ScanEvent.Failed(CardReadError.TagLost)), h.events)
        assertEquals(stored, h.repository.lastDump.first())
    }

    @Test
    fun `a stored card of another kind does not open the app`() = runTest {
        val h = Harness(this)
        val busPass = FakeDesfireCard(mapOf(Aid.PICC to emptyMap(), Aid(0x123456) to emptyMap()))
        h.tap(FakeTag.withCard(busPass))
        assertNotNull(h.repository.lastDump.first())
        h.events.clear()
        var recognized = 0

        h.repository.readTapped(FakeTag.withCard(busPass)) { recognized++ }
        testScheduler.advanceUntilIdle()

        assertEquals(0, recognized)
        assertTrue(h.events.isEmpty())
    }

    @Test
    fun `a tapped card lifted before it is recognized says nothing`() = runTest {
        val h = Harness(this)
        var recognized = 0

        h.repository.readTapped(FakeTag.failing(TagLostException("gone"))) { recognized++ }
        testScheduler.advanceUntilIdle()

        assertEquals(0, recognized)
        assertTrue(h.events.isEmpty())
    }

    @Test
    fun `a tapped card lifted after it is recognized is reported as tag lost`() = runTest {
        val h = Harness(this)
        val card = canteenCard()
        var recognized = 0

        h.repository.readTapped(
            FakeTag.withCard { apdu -> if (recognized > 0) throw TagLostException("gone") else card.transceive(apdu) },
        ) { recognized++ }
        h.awaitEvents(2)

        assertEquals(1, recognized)
        assertEquals(listOf(ScanEvent.Started, ScanEvent.Failed(CardReadError.TagLost)), h.events)
        assertNull(h.repository.lastDump.first())
    }

    @Test
    fun `a card recognized too late to open the app leaves nothing behind`() = runTest {
        val h = Harness(this)

        assertFailsWith<CancellationException> {
            h.repository.readTapped(FakeTag.withCard(canteenCard())) { throw CancellationException("too late") }
        }
        testScheduler.advanceUntilIdle()

        assertTrue(h.events.isEmpty())
        assertNull(h.repository.lastDump.first())
    }

    @Test
    fun `a tapped read that fails after a newer card came says nothing`() = runTest {
        val h = Harness(this)
        val isLifted = CompletableDeferred<Unit>()
        val card = canteenCard()
        var recognized = 0
        val tapped = launch(UnconfinedTestDispatcher(testScheduler)) {
            h.repository.readTapped(
                FakeTag.withCard { apdu ->
                    if (recognized == 0) {
                        card.transceive(apdu)
                    } else {
                        isLifted.await()
                        throw TagLostException("gone")
                    }
                },
            ) { recognized++ }
        }
        h.awaitEvents(1)

        h.tap(FakeTag.withCard(canteenCard()))
        isLifted.complete(Unit)
        tapped.join()
        testScheduler.advanceUntilIdle()

        assertEquals(3, h.events.size)
        assertEquals(listOf<ScanEvent>(ScanEvent.Started, ScanEvent.Started), h.events.take(2))
        assertIs<ScanEvent.Completed>(h.events.last())
    }
}
