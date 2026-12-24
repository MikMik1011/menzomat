package st.misa.menzomat.probe

import kotlinx.coroutines.test.runTest
import st.misa.menzomat.core.data.desfire.IsoDesfireClient
import st.misa.menzomat.core.domain.desfire.Aid
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class CommandLogTest {
    private val log = CommandLog()

    @Test
    fun `names each command and its target and status`() = runTest {
        val client = IsoDesfireClient(log.wrap { byteArrayOf(0x91.toByte(), 0x00) })
        client.selectApplication(Aid(0x00000D))
        client.readData(4)
        assertContains(log.text, "SelectApplication 0D0000 -> 9100, 0 B")
        assertContains(log.text, "ReadData 04 -> 9100, 0 B")
    }

    @Test
    fun `never shows what the card answered`() = runTest {
        val client = IsoDesfireClient(log.wrap { "PERA".encodeToByteArray() + byteArrayOf(0x91.toByte(), 0x00) })
        client.readData(1)
        assertContains(log.text, "ReadData 01 -> 9100, 4 B")
        assertFalse("PERA" in log.text || "50455241" in log.text)
    }
}
