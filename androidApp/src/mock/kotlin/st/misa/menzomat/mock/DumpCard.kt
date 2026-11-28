package st.misa.menzomat.mock

import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.AppDump
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.core.domain.desfire.RawFile
import st.misa.menzomat.core.domain.desfire.Transceiver

/**
 * A DESFire card made from a [CardDump]: answers the native-wrapped commands `CardDumper` sends with the
 * dump's file settings and data, and refuses what the real card refused, with the status it gave.
 */
internal class DumpCard(private val dump: CardDump) : Transceiver {
    private var selected: AppDump? = null
    private var pending: ArrayDeque<ByteArray>? = null

    override suspend fun transceive(apdu: ByteArray): ByteArray {
        val ins = apdu[1].toInt() and 0xFF
        if (ins == ADDITIONAL_FRAME) return nextChunk()
        val lc = if (apdu.size > 5) apdu[4].toInt() and 0xFF else 0
        val data = apdu.copyOfRange(5, 5 + lc)
        return when (ins) {
            GET_APPLICATION_IDS -> respond(dump.apps.flatMap { it.aid.toWireBytes().toList() }.toByteArray())
            SELECT_APPLICATION -> {
                val app = dump.app(Aid.fromWireBytes(data)) ?: return status(APPLICATION_NOT_FOUND)
                selected = app
                app.error?.let { status(statusOf(it)) } ?: ok()
            }
            GET_FILE_IDS -> respond(app().files.map { it.id.toByte() }.toByteArray())
            GET_FILE_SETTINGS -> file(data)?.settingsHex?.let { respond(it.hexToByteArray()) } ?: status(PERMISSION_DENIED)
            READ_DATA, GET_VALUE, READ_RECORDS -> {
                val file = file(data) ?: return status(FILE_NOT_FOUND)
                file.error?.let { status(statusOf(it)) } ?: respond(file.data ?: ByteArray(0))
            }
            else -> status(ILLEGAL_COMMAND)
        }
    }

    private fun app(): AppDump = checkNotNull(selected) { "no application selected" }

    private fun file(data: ByteArray): RawFile? = app().file(data[0].toInt() and 0xFF)

    /** The status the card gave, from the error text the dump kept ("Permission denied (0x9D)", "DESFire status 0x7E"). */
    private fun statusOf(error: String): Int =
        STATUS_IN_TEXT.findAll(error).lastOrNull()?.groupValues?.get(1)?.toInt(16) ?: PERMISSION_DENIED

    private fun ok() = byteArrayOf(0x91.toByte(), 0x00)

    private fun status(code: Int) = byteArrayOf(0x91.toByte(), code.toByte())

    private fun respond(payload: ByteArray): ByteArray {
        if (payload.isEmpty()) return ok()
        pending = ArrayDeque(payload.toList().chunked(CHUNK).map { it.toByteArray() })
        return nextChunk()
    }

    private fun nextChunk(): ByteArray {
        val queue = pending ?: return status(ILLEGAL_COMMAND)
        val chunk = queue.removeFirst()
        return chunk + byteArrayOf(0x91.toByte(), if (queue.isEmpty()) 0x00 else ADDITIONAL_FRAME.toByte())
    }

    private companion object {
        const val GET_APPLICATION_IDS = 0x6A
        const val SELECT_APPLICATION = 0x5A
        const val GET_FILE_IDS = 0x6F
        const val GET_FILE_SETTINGS = 0xF5
        const val READ_DATA = 0xBD
        const val GET_VALUE = 0x6C
        const val READ_RECORDS = 0xBB
        const val ADDITIONAL_FRAME = 0xAF

        const val PERMISSION_DENIED = 0x9D
        const val FILE_NOT_FOUND = 0xF0
        const val APPLICATION_NOT_FOUND = 0xA0
        const val ILLEGAL_COMMAND = 0x1C

        /** Real cards send at most 59 bytes per frame. */
        const val CHUNK = 59

        val STATUS_IN_TEXT = Regex("""0x([0-9A-Fa-f]{2})\b""")
    }
}
