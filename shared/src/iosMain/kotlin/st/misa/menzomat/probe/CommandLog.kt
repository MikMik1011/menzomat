package st.misa.menzomat.probe

import st.misa.menzomat.core.domain.desfire.Transceiver
import st.misa.menzomat.core.domain.util.hex
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.TimeSource

/**
 * One line per command: what was asked, the status, how many bytes came back and how long it took. Never the bytes
 * themselves, so a screenshot of the log holds nothing personal.
 */
internal class CommandLog {
    private val lines = mutableListOf<String>()

    val text: String get() = lines.joinToString("\n")

    fun add(line: String) {
        lines += line
    }

    fun wrap(transceiver: Transceiver) = Transceiver { apdu ->
        val start = TimeSource.Monotonic.markNow()
        val command = describe(apdu)
        val response = try {
            transceiver.transceive(apdu)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            add("$command -> ${e.message} (${start.elapsedNow().inWholeMilliseconds} ms)")
            throw e
        }
        val status = response.takeLast(2).joinToString("") { (it.toInt() and 0xFF).hex(2) }
        add("$command -> $status, ${(response.size - 2).coerceAtLeast(0)} B (${start.elapsedNow().inWholeMilliseconds} ms)")
        response
    }

    /** The instruction and, for the commands that name one, the application or file (`90 INS 00 00 Lc data 00`). */
    private fun describe(apdu: ByteArray): String {
        val instruction = apdu[1].toInt() and 0xFF
        val name = NAMES[instruction] ?: instruction.hex(2)
        val target = when {
            apdu.size <= DATA_START -> ""
            instruction == SELECT_APPLICATION -> " " + apdu.copyOfRange(DATA_START, DATA_START + 3).toHexString(HexFormat.UpperCase)
            else -> " " + (apdu[DATA_START].toInt() and 0xFF).hex(2)
        }
        return name + target
    }

    private companion object {
        const val DATA_START = 5
        const val SELECT_APPLICATION = 0x5A
        val NAMES = mapOf(
            0x6A to "GetApplicationIDs",
            SELECT_APPLICATION to "SelectApplication",
            0x6F to "GetFileIDs",
            0xF5 to "GetFileSettings",
            0xBD to "ReadData",
            0x6C to "GetValue",
            0xBB to "ReadRecords",
            0xAF to "AdditionalFrame",
        )
    }
}
