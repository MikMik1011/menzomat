package st.misa.menzomat.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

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

    /** The library throws for a phone in a language it has no plural rules for, whatever language the text is in. */
    @Test
    fun `no text uses the plurals of the library`() {
        listOf("values", "values-en").forEach { locale ->
            val xml = File(resources, "$locale/strings.xml").readText()
            assertFalse("<plurals" in xml, locale)
            val rule = if (locale == "values") "sr" else "en"
            assertTrue("""<string name="plural_rule">$rule</string>""" in xml, locale)
        }
    }

    /** The year table takes them apart at the spaces, and has room for three letters. */
    @Test
    fun `the months of the year are twelve different names of three letters`() {
        listOf("values", "values-en").forEach { locale ->
            val xml = File(resources, "$locale/strings.xml").readText()
            val names = assertNotNull(Regex("""<string name="history_months">(.*?)</string>""").find(xml)).groupValues[1].split(" ")
            assertEquals(12, names.toSet().size, "$names in $locale")
            assertTrue(names.all { it.length == 3 }, "$names in $locale")
        }
    }

    @Test
    fun `settings names the widgets as the widget picker does`() {
        fun text(folder: File, locale: String, name: String) =
            Regex("""<string name="$name">(.*?)</string>""").find(File(folder, "$locale/strings.xml").readText())?.groupValues?.get(1)
        listOf("values", "values-en").forEach { locale ->
            listOf("widget_next_meal", "widget_meals").forEach { name ->
                val pickerName = assertNotNull(text(appResources, locale, name), "$name in $locale")
                assertEquals(pickerName, text(resources, locale, "settings_$name"), "$name in $locale")
            }
        }
    }

    @Test
    fun `the app strings exist in serbian and english`() {
        val serbian = entries("values", appResources)
        val english = entries("values-en", appResources)
        assertEquals(serbian.keys.sorted(), english.keys.sorted())
        serbian.forEach { (name, placeholders) -> assertEquals(placeholders, english[name], "placeholders of $name") }
    }
}
