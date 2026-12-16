package st.misa.menzomat.card.data.nfc

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The caller is blocked for real, so these run in wall-clock time. */
class CardTapReaderTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @AfterTest
    fun stop() = scope.cancel()

    @Test
    fun `a recognized card is read on after the answer`() = runBlocking {
        val mayFinish = CompletableDeferred<Unit>()
        val isFinished = CompletableDeferred<Unit>()

        val isRecognized = scope.startWhenRecognized(5.seconds) { onRecognized ->
            onRecognized()
            mayFinish.await()
            isFinished.complete(Unit)
        }

        assertTrue(isRecognized)
        mayFinish.complete(Unit)
        withTimeout(5.seconds) { isFinished.await() }
    }

    @Test
    fun `a card that is not recognized is answered as soon as that is known`() {
        assertFalse(scope.startWhenRecognized(1_000.seconds) { })
    }

    @Test
    fun `a card that takes too long is given up on`() = runBlocking {
        val isCancelled = CompletableDeferred<Unit>()

        val isRecognized = scope.startWhenRecognized(50.milliseconds) {
            try {
                awaitCancellation()
            } finally {
                isCancelled.complete(Unit)
            }
        }

        assertFalse(isRecognized)
        withTimeout(5.seconds) { isCancelled.await() }
    }
}
