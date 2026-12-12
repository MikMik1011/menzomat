package st.misa.menzomat.ui.platform

import java.time.YearMonth
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class MonthYearTextTest {
    private val serbian = Locale.forLanguageTag("sr-Latn-RS")

    @Test
    fun `serbian month names start with a capital letter`() {
        assertEquals("Oktobar 2026", monthYearText(YearMonth.of(2026, 10), serbian))
        assertEquals("Novembar 2026", monthYearText(YearMonth.of(2026, 11), serbian))
    }

    @Test
    fun `english month names are unchanged`() {
        assertEquals("October 2026", monthYearText(YearMonth.of(2026, 10), Locale.US))
    }

    @Test
    fun `short month and year start with a capital letter`() {
        assertEquals("Dec 2026", shortMonthText(YearMonth.of(2026, 12), serbian, ShortYear.Full))
        assertEquals("Dec 2026", shortMonthText(YearMonth.of(2026, 12), Locale.US, ShortYear.Full))
    }

    @Test
    fun `the narrower form keeps the last two digits of the year`() {
        assertEquals("Dec '26", shortMonthText(YearMonth.of(2026, 12), serbian, ShortYear.TwoDigits))
        assertEquals("Jan '07", shortMonthText(YearMonth.of(2007, 1), Locale.US, ShortYear.TwoDigits))
    }

    @Test
    fun `the narrowest form is the month alone`() {
        assertEquals("Dec", shortMonthText(YearMonth.of(2026, 12), serbian, ShortYear.None))
        assertEquals("Dec", shortMonthText(YearMonth.of(2026, 12), Locale.US, ShortYear.None))
    }
}
