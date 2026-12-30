package st.misa.menzomat.card.presentation.card

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** When the shown card was scanned, as the card screen words it: the day only as far as it is needed. */
sealed interface ScanTime {
    val time: LocalTime

    data class Today(override val time: LocalTime) : ScanTime
    data class Yesterday(override val time: LocalTime) : ScanTime

    /** Any other day, also one after today, which a clock that was moved back leaves behind. */
    data class Earlier(val date: LocalDate, override val time: LocalTime) : ScanTime
}

fun scanTime(readAtEpochMillis: Long, today: LocalDate, zone: TimeZone): ScanTime {
    val readAt = Instant.fromEpochMilliseconds(readAtEpochMillis).toLocalDateTime(zone)
    return when (readAt.date.daysUntil(today)) {
        0 -> ScanTime.Today(readAt.time)
        1 -> ScanTime.Yesterday(readAt.time)
        else -> ScanTime.Earlier(readAt.date, readAt.time)
    }
}
