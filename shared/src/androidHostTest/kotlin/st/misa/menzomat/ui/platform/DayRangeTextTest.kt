package st.misa.menzomat.ui.platform

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/** What Android's ICU writes, which the host has no copy of, and what the app makes of it. */
class DayRangeTextTest {
    private val serbian = Locale.forLanguageTag("sr-Latn-RS")

    @Test
    fun `serbian ranges have no leading zeros`() {
        assertEquals("6.–26. nov", withoutLeadingZeros("06.–26. nov", serbian))
        assertEquals("1.–2. dec", withoutLeadingZeros("01.–02. dec", serbian))
        assertEquals("30. nov – 2. dec", withoutLeadingZeros("30. nov – 02. dec", serbian))
        assertEquals("30. dec 2026. – 2. jan 2027.", withoutLeadingZeros("30. dec 2026. – 02. jan 2027.", serbian))
    }

    @Test
    fun `zeros inside a number stay`() {
        assertEquals("10.–20. nov", withoutLeadingZeros("10.–20. nov", serbian))
        assertEquals("30. dec 2100. – 3. jan 2101.", withoutLeadingZeros("30. dec 2100. – 03. jan 2101.", serbian))
    }

    @Test
    fun `other languages keep their own style`() {
        assertEquals("06.–26. nov", withoutLeadingZeros("06.–26. nov", Locale.forLanguageTag("hr-HR")))
        assertEquals("Nov 6 – 26", withoutLeadingZeros("Nov 6 – 26", Locale.US))
    }
}
