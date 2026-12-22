package st.misa.menzomat.history.data

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The privacy policy says that nothing leaves the phone in a backup or a transfer to a new one. Only the app's XML decides that. */
class NoBackupTest {
    private val main = File("../androidApp/src/main")

    @Test
    fun `nothing is backed up to the cloud or transferred to another phone`() {
        val rules = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(main, "res/xml/data_extraction_rules.xml")).documentElement
        val everything = setOf(
            "root", "file", "database", "sharedpref", "external",
            "device_root", "device_file", "device_database", "device_sharedpref",
        )
        // A section that is left out allows everything.
        for (section in listOf("cloud-backup", "device-transfer")) {
            val excluded = rules.children(section).single().children("exclude")
            assertTrue(excluded.none { it.hasAttribute("path") }, "$section leaves out only a part")
            assertEquals(everything, excluded.map { it.getAttribute("domain") }.toSet(), section)
        }
        assertEquals(0, rules.getElementsByTagName("include").length)
    }

    @Test
    fun `the manifest uses these rules and allows no backup before them`() {
        val manifest = File(main, "AndroidManifest.xml").readText()
        assertTrue("android:allowBackup=\"false\"" in manifest)
        assertTrue("android:dataExtractionRules=\"@xml/data_extraction_rules\"" in manifest)
    }

    private fun Element.children(name: String): List<Element> =
        getElementsByTagName(name).let { found -> List(found.length) { found.item(it) as Element } }
}
