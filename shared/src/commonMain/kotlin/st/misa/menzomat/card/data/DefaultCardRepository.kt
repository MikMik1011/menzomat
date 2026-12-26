package st.misa.menzomat.card.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import st.misa.menzomat.card.data.local.LastDumpStore
import st.misa.menzomat.card.domain.model.CardReadError
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.domain.model.ScanEvent
import st.misa.menzomat.card.domain.nfc.NfcReader
import st.misa.menzomat.card.domain.nfc.NfcTag
import st.misa.menzomat.card.domain.nfc.TagLostException
import st.misa.menzomat.card.domain.nfc.UnsupportedTagException
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.repository.CardReadListener
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.core.data.desfire.CardDumper
import st.misa.menzomat.core.data.desfire.IsoDesfireClient
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.core.domain.desfire.DesfireError
import okio.IOException
import kotlin.coroutines.cancellation.CancellationException

internal class DefaultCardRepository(
    private val nfcReader: NfcReader,
    private val lastDumpStore: LastDumpStore,
    profiles: ProfileRegistry,
    private val io: CoroutineDispatcher,
    private val storageScope: CoroutineScope,
    private val readListener: CardReadListener,
) : CardRepository {

    private val knownApplications: Set<Aid> = profiles.all().flatMap { it.applicationIds }.toSet()

    /** What [readTapped] has to say. Buffered, because it reads while the app is still opening. */
    private val tappedEvents = Channel<ScanEvent>(Channel.BUFFERED)

    /** How many cards came through [NfcReader.tags], so [readTapped] can tell that a newer one took its place. */
    private val readerCards = MutableStateFlow(0)

    override val nfcStatus: StateFlow<NfcStatus> = nfcReader.status

    override val lastDump: Flow<CardDump?> = lastDumpStore.dump

    // A new card cancels a read still in progress for the previous one.
    @OptIn(ExperimentalCoroutinesApi::class)
    override val scans: Flow<ScanEvent> = merge(
        nfcReader.tags.transformLatest { tag ->
            readerCards.update { it + 1 }
            emit(ScanEvent.Started)
            val result = read { withContext(io) { tag.useTransceiver { CardDumper(IsoDesfireClient(it)).dump(tag.uid) } } }
            if (result != null) emit(result)
        },
        tappedEvents.receiveAsFlow(),
    )

    override suspend fun readTapped(tag: NfcTag, onRecognized: () -> Unit) {
        val cardsBefore = readerCards.value
        var isRecognized = false
        suspend fun recognize() {
            // First, because it throws if whoever asked has stopped waiting; then nothing may wait in [scans] for later.
            onRecognized()
            isRecognized = true
            tappedEvents.send(ScanEvent.Started)
        }
        if (isStoredCard(tag.uid)) recognize()
        val result = read {
            withContext(io) {
                tag.useTransceiver { transceiver ->
                    val client = IsoDesfireClient(transceiver)
                    if (!isRecognized) {
                        if (client.getApplicationIds().none { it in knownApplications }) return@useTransceiver null
                        recognize()
                    }
                    CardDumper(client).dump(tag.uid)
                }
            }
        }
        // A newer card has its own events by now, and the end of this read would pass for the end of that one.
        val isReplaced = readerCards.value != cardsBefore
        if (isRecognized && result != null && !isReplaced) tappedEvents.send(result)
    }

    /** Any card read in the app is stored, a bus pass too, so the stored one must also be of a kind the app knows. */
    private suspend fun isStoredCard(uid: String): Boolean {
        val stored = lastDumpStore.dump.first() ?: return false
        return stored.uid == uid && stored.apps.any { it.aid in knownApplications }
    }

    override suspend fun replaceLastDump(shown: CardDump?, by: CardDump?): Boolean = try {
        lastDumpStore.replace(shown, by)
    } catch (_: IOException) {
        // The card is still stored, so it stays on screen.
        false
    }

    /**
     * Apart from the read: a slow or stuck listener must not keep the next card from being read, and the next card must
     * not cancel this. Undispatched, so that listeners start in the order the cards were read.
     */
    private fun passOn(card: CardDump) {
        storageScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                readListener.onCardRead(card)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The card was read and stored, which is all this class promises.
            }
        }
    }

    /** Stores what [dump] read and says how it went; null when it left the card alone. */
    private suspend fun read(dump: suspend () -> CardDump?): ScanEvent? = try {
        val card = dump()
        when {
            card == null -> null
            card.apps.isEmpty() -> ScanEvent.Failed(CardReadError.NoApplications)
            else -> store(card)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: UnsupportedTagException) {
        ScanEvent.Failed(CardReadError.NotDesfire)
    } catch (e: TagLostException) {
        ScanEvent.Failed(CardReadError.TagLost)
    } catch (e: DesfireError.Malformed) {
        ScanEvent.Failed(CardReadError.NotDesfire)
    } catch (e: DesfireError) {
        ScanEvent.Failed(CardReadError.Communication(e.message))
    } catch (e: IOException) {
        ScanEvent.Failed(CardReadError.Communication(e.message))
    }

    /** Apart from the read, whose [IOException] means the card and not the phone's storage. */
    private suspend fun store(card: CardDump): ScanEvent = try {
        lastDumpStore.save(card)
        passOn(card)
        ScanEvent.Completed(card)
    } catch (e: IOException) {
        ScanEvent.Failed(CardReadError.NotStored)
    }
}
