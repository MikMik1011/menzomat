package st.misa.menzomat.card.presentation.card

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class ScanTimeTest {
    private val belgrade = TimeZone.of("Europe/Belgrade")
    private val today = LocalDate(2027, 1, 1)

    private fun scannedAt(year: Int, month: Int, day: Int, hour: Int, minute: Int, zone: TimeZone = belgrade): ScanTime {
        val readAt = LocalDateTime(year, month, day, hour, minute).toInstant(belgrade)
        return scanTime(readAt.toEpochMilliseconds(), today, zone)
    }

    @Test
    fun `a scan from today has only its time`() {
        assertEquals(ScanTime.Today(LocalTime(0, 5)), scannedAt(2027, 1, 1, 0, 5))
    }

    @Test
    fun `a scan from the day before is from yesterday also over new year`() {
        assertEquals(ScanTime.Yesterday(LocalTime(23, 55)), scannedAt(2026, 12, 31, 23, 55))
    }

    @Test
    fun `an earlier scan has its date`() {
        assertEquals(ScanTime.Earlier(LocalDate(2026, 12, 30), LocalTime(12, 31)), scannedAt(2026, 12, 30, 12, 31))
    }

    @Test
    fun `the day is the one where the phone is`() {
        assertEquals(ScanTime.Yesterday(LocalTime(23, 5)), scannedAt(2027, 1, 1, 0, 5, zone = TimeZone.of("Europe/London")))
    }

    @Test
    fun `a scan from after today as when the clock was moved back has its date`() {
        assertEquals(ScanTime.Earlier(LocalDate(2027, 1, 2), LocalTime(8, 0)), scannedAt(2027, 1, 2, 8, 0))
    }
}
