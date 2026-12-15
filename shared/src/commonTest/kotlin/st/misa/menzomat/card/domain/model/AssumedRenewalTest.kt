package st.misa.menzomat.card.domain.model

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class AssumedRenewalTest {
    private val validity = Validity(
        issuedOn = LocalDate(2026, 3, 27),
        validUntil = LocalDate(2026, 11, 1),
        renewedUntil = LocalDate(2028, 11, 1),
    )

    private fun validUntil(today: LocalDate) = validity.asOf(today).validUntil

    @Test
    fun `the written date counts through its last day`() {
        assertEquals(LocalDate(2026, 11, 1), validUntil(today = LocalDate(2026, 11, 1)))
    }

    @Test
    fun `each time the date passes the card counts as renewed for a year`() {
        assertEquals(LocalDate(2027, 11, 1), validUntil(today = LocalDate(2026, 11, 2)))
        assertEquals(LocalDate(2027, 11, 1), validUntil(today = LocalDate(2027, 11, 1)))
        assertEquals(LocalDate(2028, 11, 1), validUntil(today = LocalDate(2027, 11, 2)))
    }

    @Test
    fun `a replaced card is not renewed any more`() {
        assertEquals(LocalDate(2028, 11, 1), validUntil(today = LocalDate(2028, 11, 2)))
        assertEquals(LocalDate(2028, 11, 1), validUntil(today = LocalDate(2031, 1, 1)))
    }

    @Test
    fun `a card whose renewals are written keeps its date`() {
        val written = validity.copy(renewedUntil = null)
        assertEquals(written, written.asOf(LocalDate(2027, 1, 1)))
    }

    @Test
    fun `a card without a date stays without one`() {
        val undated = validity.copy(validUntil = null)
        assertEquals(undated, undated.asOf(LocalDate(2027, 1, 1)))
    }
}
