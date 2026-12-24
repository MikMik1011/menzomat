package st.misa.menzomat.card.data.nfc

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import okio.IOException
import platform.CoreNFC.NFCISO7816APDU
import platform.CoreNFC.NFCMiFareTagProtocol
import platform.CoreNFC.NFCReaderSessionInvalidationErrorSessionTimeout
import platform.CoreNFC.NFCReaderTransceiveErrorSessionInvalidated
import platform.CoreNFC.NFCReaderTransceiveErrorTagConnectionLost
import platform.CoreNFC.NFCReaderTransceiveErrorTagNotConnected
import platform.CoreNFC.NFCTagProtocol
import platform.CoreNFC.NFCTagReaderSession
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.create
import platform.posix.memcpy
import st.misa.menzomat.card.domain.nfc.NfcTag
import st.misa.menzomat.card.domain.nfc.TagLostException
import st.misa.menzomat.core.domain.desfire.Transceiver
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * A DESFire card found by [session]. Core NFC hands it over as a MIFARE tag only while the NDEF application
 * (`D2760000850101`) is not listed in Info.plist, and then takes the same ISO 7816 wrapped commands Android does.
 */
internal class MiFareTag(
    private val session: NFCTagReaderSession,
    private val tag: NFCTagProtocol,
    private val miFare: NFCMiFareTagProtocol,
) : NfcTag {
    override val uid: String = miFare.identifier.toByteArray().toHexString(HexFormat.UpperCase)

    /** Leaves the connection open: Core NFC has no disconnect, it ends with the session. */
    override suspend fun <T> useTransceiver(block: suspend (Transceiver) -> T): T {
        suspendCancellableCoroutine { continuation ->
            session.connectToTag(tag) { error -> continuation.finish(error) { } }
        }
        return block { apdu -> transceive(apdu) }
    }

    private suspend fun transceive(apdu: ByteArray): ByteArray = suspendCancellableCoroutine { continuation ->
        miFare.sendMiFareISO7816Command(NFCISO7816APDU(data = apdu.toNSData())) { data, sw1, sw2, error ->
            continuation.finish(error) {
                (data?.toByteArray() ?: ByteArray(0)) + byteArrayOf(sw1.toByte(), sw2.toByte())
            }
        }
    }
}

private inline fun <T> CancellableContinuation<T>.finish(error: NSError?, value: () -> T) {
    if (error == null) resume(value()) else resumeWithException(error.toNfcException())
}

private fun NSError.toNfcException(): IOException = when (code) {
    NFCReaderTransceiveErrorTagConnectionLost,
    NFCReaderTransceiveErrorTagNotConnected,
    NFCReaderTransceiveErrorSessionInvalidated,
    NFCReaderSessionInvalidationErrorSessionTimeout,
    -> TagLostException(describe())
    else -> IOException(describe())
}

internal fun NSError.describe(): String = "$localizedDescription ($domain $code)"

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData = usePinned { pinned ->
    NSData.create(bytes = if (isEmpty()) null else pinned.addressOf(0), length = size.toULong())
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val result = ByteArray(length.toInt())
    if (result.isNotEmpty()) result.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return result
}
