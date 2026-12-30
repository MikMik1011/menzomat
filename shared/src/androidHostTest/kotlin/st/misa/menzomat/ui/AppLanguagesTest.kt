package st.misa.menzomat.ui

import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import st.misa.menzomat.ui.platform.mediumDateFormatter
import st.misa.menzomat.ui.platform.monthYearText

/** The languages Android offers for the app alone (Android 13 and later) come from the app's XML, which nothing else checks. */
class AppLanguagesTest {
    private val main = File("../androidApp/src/main")
    private val config = File(main, "res/xml/app_languages.xml").readText()
    private val offered = Regex("""<locale android:name="([^"]+)"""").findAll(config).map { it.groupValues[1] }.toList()

    @Test
    fun `the phone settings offer every language the app has strings in`() {
        val translations = File("src/commonMain/composeResources").listFiles().orEmpty()
            .map { it.name }
            .filter { it == "values" || it.startsWith("values-") }
            // The default strings are Serbian in Latin script.
            .map { if (it == "values") "sr-Latn" else it.removePrefix("values-").removePrefix("b+").replace('+', '-') }
        assertEquals(translations.sorted(), offered.map { it.substringBeforeLast('-') }.sorted())
        assertTrue("""android:localeConfig="@xml/app_languages"""" in File(main, "AndroidManifest.xml").readText())
    }

    @Test
    fun `dates are written in the chosen language`() {
        val months = offered.associateWith { monthYearText(YearMonth.of(2026, 10), Locale.forLanguageTag(it)) }
        assertEquals(mapOf("sr-Latn-RS" to "Oktobar 2026", "sr-Cyrl-RS" to "Октобар 2026", "en-US" to "October 2026"), months)
        val dates = offered.associateWith { mediumDateFormatter(Locale.forLanguageTag(it)).format(LocalDate.of(2026, 10, 5)) }
        assertEquals(mapOf("sr-Latn-RS" to "5.10.2026.", "sr-Cyrl-RS" to "5.10.2026.", "en-US" to "Oct 5, 2026"), dates)
    }
}
