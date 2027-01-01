package st.misa.menzomat.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Every string must exist in both languages, and in both scripts of Serbian, with the same placeholders, so none shows
 * up untranslated. That covers the app's Android strings too (the widget picker names), which the manifest needs because
 * it cannot read Compose resources.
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

    /** Element by element, so a plural's forms are compared too. */
    private fun texts(locale: String, folder: File): List<Pair<String, String>> =
        Regex("""<(?:string name|item quantity)="([^"]+)"([^>]*)>(.*?)</(?:string|item)>""")
            .findAll(File(folder, "$locale/strings.xml").readText())
            .filterNot { it.groupValues[2].contains("""translatable="false"""") }
            .map { it.groupValues[1] to it.groupValues[3] }
            .toList()

    @Test
    fun `every language defines the same strings`() {
        listOf(resources, appResources).forEach { folder ->
            val serbian = entries("values", folder)
            translations.forEach { assertEquals(serbian.keys.sorted(), entries(it, folder).keys.sorted(), "$it in $folder") }
        }
    }

    @Test
    fun `every language uses the same placeholders`() {
        listOf(resources, appResources).forEach { folder ->
            val serbian = entries("values", folder)
            translations.forEach { locale ->
                val translated = entries(locale, folder)
                serbian.forEach { (name, placeholders) -> assertEquals(placeholders, translated[name], "placeholders of $name in $locale") }
            }
        }
    }

    // Cyrillic to Latin is one letter to one sound, so the Latin text can be worked out from the Cyrillic one. The other
    // way it cannot: "nj" may be one letter or two.
    @Test
    fun `serbian says the same in cyrillic as in latin`() {
        listOf(resources, appResources).forEach { folder ->
            val cyrillic = texts(CYRILLIC, folder)
            assertEquals(texts("values", folder), cyrillic.map { (name, text) -> name to latin(text) })
        }
    }

    // Also finds a Latin letter inside a Cyrillic word, where it only looks right.
    @Test
    fun `cyrillic keeps only technical names in latin letters`() {
        listOf(resources, appResources).flatMap { texts(CYRILLIC, it) }.filterNot { it.first == PLURAL_RULE }.forEach { (name, text) ->
            val words = Regex("""\p{IsLatin}+""").findAll(text.replace(Regex("""%\d+\$[sd]|0x"""), "")).map { it.value }
            assertEquals(emptyList(), words.filterNot { it in LATIN_NAMES }.toList(), "$name: $text")
        }
    }

    /** The library throws for a phone in a language it has no plural rules for, whatever language the text is in. */
    @Test
    fun `no text uses the plurals of the library`() {
        (translations + "values").forEach { locale ->
            val xml = File(resources, "$locale/strings.xml").readText()
            assertFalse("<plurals" in xml, locale)
            val rule = if (locale == "values-en") "en" else "sr"
            assertTrue("""<string name="$PLURAL_RULE">$rule</string>""" in xml, locale)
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
        (translations + "values").forEach { locale ->
            listOf("widget_next_meal", "widget_meals").forEach { name ->
                val pickerName = assertNotNull(text(appResources, locale, name), "$name in $locale")
                assertEquals(pickerName, text(resources, locale, "settings_$name"), "$name in $locale")
            }
        }
    }

    private fun latin(cyrillic: String): String = cyrillic.map { letter ->
        val latin = LATIN[letter.lowercaseChar()]
        if (latin != null && letter.isUpperCase()) latin.replaceFirstChar { it.uppercaseChar() } else latin ?: letter
    }.joinToString("")

    private companion object {
        const val CYRILLIC = "values-b+sr+Cyrl"
        val translations = listOf(CYRILLIC, "values-en")

        /** Read by the app, not by the user: the language whose rules pick the text for a count. */
        const val PLURAL_RULE = "plural_rule"

        /** Phone makers write NFC like this in Cyrillic too; B is bytes, in the raw data. "Menza XP" is Latin as a whole. */
        val LATIN_NAMES = setOf("NFC", "MIFARE", "DESFire", "Menza", "XP", "B")

        val LATIN = "абвгдђежзијклљмнњопрстћуфхцчџш".toList()
            .zip("a b v g d đ e ž z i j k l lj m n nj o p r s t ć u f h c č dž š".split(' '))
            .toMap()
    }
}
