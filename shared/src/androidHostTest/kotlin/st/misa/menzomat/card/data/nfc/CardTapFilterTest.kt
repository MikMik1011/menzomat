package st.misa.menzomat.card.data.nfc

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which cards may open the app is decided by the app's XML alone, so a careless edit there would let bank cards in. */
class CardTapFilterTest {
    private val main = File("../androidApp/src/main")

    @Test
    fun `only cards that answer as desfire may open the app`() {
        val xml = File(main, "res/xml/card_tap_tech.xml").readText()
        val lists = Regex("<tech-list>(.*?)</tech-list>", RegexOption.DOT_MATCHES_ALL).findAll(xml).toList()
        // A card needs every technology of one list, so a second list could only let more cards in.
        assertEquals(1, lists.size)
        val techs = Regex("<tech>(.*?)</tech>").findAll(lists.single().value).map { it.groupValues[1].substringAfterLast('.') }.toSet()
        assertEquals(setOf("IsoDep", "NfcA", "NdefFormatable"), techs)
    }

    @Test
    fun `opening on a tap is off until the user turns it on`() {
        val manifest = File(main, "AndroidManifest.xml").readText()
        val activity = Regex("""<activity[^>]*\.CardTapActivity"[^>]*>""").find(manifest)
        assertTrue(activity != null && "android:enabled=\"false\"" in activity.value)
        assertTrue("android.nfc.action.TAG_DISCOVERED" !in manifest)
    }
}
