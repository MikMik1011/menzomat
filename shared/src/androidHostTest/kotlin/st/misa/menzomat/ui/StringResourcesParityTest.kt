package st.misa.menzomat.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every string must exist in both languages with the same placeholders, so none shows up untranslated. That covers the
 * app's Android strings too (the widget picker names), which the manifest needs because it cannot read Compose resources.
 */
class StringResourcesParityTest {
    private val resources = File("src/commonMain/composeResources")
    private val appResources = File("../androidApp/src/main/res")

    private fun entries(locale: String, folder: File = resources): Map<String, Set<String>> {
        val xml = File(folder, "$locale/strings.xml").readText()
        return Regex("""<(string|plurals) name="([^"]+)"([^>]*)>(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml)
            .filterNot { it.groupValues[3].contains("""translatable="false"""") }
            .associate { match ->
                val placeholders = Regex("""%\d+\$[sd]""").findAll(match.groupValues[4]).map { it.value }.toSet()
                match.groupValues[2] to placeholders
            }
    }

    @Test
    fun `serbian and english define the same strings`() {
        val serbian = entries("values")
        val english = entries("values-en")
        assertEquals(serbian.keys.sorted(), english.keys.sorted())
    }

    @Test
    fun `serbian and english use the same placeholders`() {
        val serbian = entries("values")
        val english = entries("values-en")
        serbian.forEach { (name, placeholders) -> assertEquals(placeholders, english[name], "placeholders of $name") }
    }

    @Test
    fun `the app strings exist in serbian and english`() {
        val serbian = entries("values", appResources)
        val english = entries("values-en", appResources)
        assertEquals(serbian.keys.sorted(), english.keys.sorted())
        serbian.forEach { (name, placeholders) -> assertEquals(placeholders, english[name], "placeholders of $name") }
    }
}
