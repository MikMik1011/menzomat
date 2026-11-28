package st.misa.menzomat.mock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.Json
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.domain.nfc.NfcReader
import st.misa.menzomat.card.domain.nfc.NfcTag
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.core.domain.desfire.Transceiver

/**
 * Stands in for the NFC reader: a broadcast presents a dump (the JSON the app exports) from the app's
 * files folder, and the app reads it through the real DESFire client as if the card were tapped.
 *
 *     adb exec-in run-as st.misa.menzomat.mock sh -c 'cat > files/card.json' < card.json
 *     adb shell am broadcast -a st.misa.menzomat.mock.REPLAY -p st.misa.menzomat.mock --es file card.json
 */
internal class ReplayNfcReader(private val context: Context) : NfcReader {
    override val status: StateFlow<NfcStatus> = MutableStateFlow(NfcStatus.Ready)

    private val _tags = MutableSharedFlow<NfcTag>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val tags: Flow<NfcTag> = _tags.asSharedFlow()

    private val json = Json { ignoreUnknownKeys = true }

    init {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                present(intent.getStringExtra(EXTRA_FILE) ?: DEFAULT_FILE)
            }
        }
        // Exported so `adb shell am broadcast` can reach it; only the mock build has this receiver.
        ContextCompat.registerReceiver(context, receiver, IntentFilter(ACTION_REPLAY), ContextCompat.RECEIVER_EXPORTED)
    }

    private fun present(name: String) {
        val file = File(context.filesDir, name)
        if (file.parentFile != context.filesDir || !file.isFile) {
            Log.w(TAG, "no dump named $name in the files folder")
            return
        }
        val dump = try {
            json.decodeFromString(CardDump.serializer(), file.readText())
        } catch (e: Exception) {
            Log.w(TAG, "$name is not a card dump", e)
            return
        }
        Log.i(TAG, "presenting $name")
        _tags.tryEmit(ReplayTag(dump))
    }

    private class ReplayTag(private val dump: CardDump) : NfcTag {
        override val uid: String = dump.uid
        override suspend fun <T> useTransceiver(block: suspend (Transceiver) -> T): T = block(DumpCard(dump))
    }

    private companion object {
        const val TAG = "MenzomatReplay"
        const val ACTION_REPLAY = "st.misa.menzomat.mock.REPLAY"
        const val EXTRA_FILE = "file"
        const val DEFAULT_FILE = "card.json"
    }
}
