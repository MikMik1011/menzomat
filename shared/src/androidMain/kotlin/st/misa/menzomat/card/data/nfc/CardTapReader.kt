package st.misa.menzomat.card.data.nfc

import android.nfc.Tag
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import st.misa.menzomat.card.domain.repository.CardRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Reads a card the system found while the app was closed and handed over in an intent. The read outlives the
 * activity that received it, so it goes on while the app opens.
 */
class CardTapReader(private val nfcReader: AndroidNfcReader, private val repository: CardRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Whether [tag] is a card the app knows; if so, it is being read. Blocks the caller until that is known, which
     * takes a few tens of milliseconds, and never for longer than [RECOGNIZE_TIMEOUT].
     */
    fun startReading(tag: Tag): Boolean =
        scope.startWhenRecognized(RECOGNIZE_TIMEOUT) { onRecognized ->
            repository.readTapped(nfcReader.foundBySystem(tag), onRecognized)
        }

    private companion object {
        /** A card already lifted takes Android over a second to give up on, and nothing is shown meanwhile. */
        val RECOGNIZE_TIMEOUT = 500.milliseconds
    }
}

/**
 * Starts [read] and waits until it recognizes its card, ends or runs out of time. Only a recognized card is read on:
 * recognizing one after the time ran out throws a [CancellationException], so [read] stops there.
 */
internal fun CoroutineScope.startWhenRecognized(
    timeout: Duration,
    read: suspend (onRecognized: () -> Unit) -> Unit,
): Boolean {
    val isRecognized = CompletableDeferred<Boolean>()
    val reading = launch {
        try {
            read { if (!isRecognized.complete(true)) throw CancellationException("Recognized too late") }
        } finally {
            isRecognized.complete(false)
        }
    }
    return runBlocking {
        withTimeoutOrNull(timeout) { isRecognized.await() }
        // Out of time, unless it was recognized at the very last moment.
        if (isRecognized.complete(false)) reading.cancel()
        isRecognized.await()
    }
}
