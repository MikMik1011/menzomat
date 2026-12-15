package st.misa.menzomat.card.domain.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * The validity as it stands on [today]. Where renewals are not written on the card ([Validity.renewedUntil]), each
 * time its date passes the card is taken as renewed for another year, until the day it is replaced.
 */
fun Validity.asOf(today: LocalDate): Validity {
    val written = validUntil ?: return this
    val replacedOn = renewedUntil ?: return this
    val renewed = generateSequence(1) { it + 1 }.map { written.plus(DatePeriod(years = it)) }.takeWhile { it <= replacedOn }
    val current = (sequenceOf(written) + renewed).run { firstOrNull { today <= it } ?: last() }
    return copy(validUntil = current)
}
