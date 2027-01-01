package st.misa.menzomat.card.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.domain.model.ScanEvent
import st.misa.menzomat.card.domain.nfc.NfcTag
import st.misa.menzomat.core.domain.desfire.CardDump

/**
 * Error boundary of the data layer: NFC, DESFire and storage exceptions are turned into
 * [ScanEvent.Failed] here and never reach a ViewModel.
 */
interface CardRepository {
    val nfcStatus: StateFlow<NfcStatus>

    /** One [ScanEvent.Started] then a [ScanEvent.Completed] or [ScanEvent.Failed] per card presented. */
    val scans: Flow<ScanEvent>

    /** The last successfully read card, kept for the offline view. Null if none yet. */
    val lastDump: Flow<CardDump?>

    /**
     * Reads a card the system found while the app was not listening, if it is one the app knows. [onRecognized] is
     * called once that is certain, with the read still going on, so the app can open meanwhile; the events wait in
     * [scans] until something collects them. The stored card is known by its [NfcTag.uid] before anything is asked
     * of it, so a tap too short to read still opens the app, which says so. Any other card, or a new one lifted too
     * soon to tell, changes nothing. [onRecognized] may throw a cancellation if it is too late to open the app; the
     * read then stops without a word. A newer card in [scans] takes over, and this read's result is only stored.
     */
    suspend fun readTapped(tag: NfcTag, onRecognized: () -> Unit)

    /**
     * Puts [by], or nothing, in the place of [shown] as the last card read, without a scan: no event, nothing for a
     * [CardReadListener]. False when [shown] is not that card any more, not even an earlier read of it: a card read
     * meanwhile stays. False too when the phone cannot store the change, as when its storage is full: [shown] stays.
     */
    suspend fun replaceLastDump(shown: CardDump?, by: CardDump?): Boolean
}
