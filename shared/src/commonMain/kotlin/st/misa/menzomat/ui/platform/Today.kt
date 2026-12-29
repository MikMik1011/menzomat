package st.misa.menzomat.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** Today's [date], in the time [zone] it was read in. */
internal data class Today(val date: LocalDate, val zone: TimeZone)

/**
 * Today, read again each time the screen resumes, since it stays composed while the app is in the background, and at
 * midnight while it is open. For any screen that shows something by the day.
 *
 * @param zone the zone whose day it is; null for the one the phone is in, which can change in the background too.
 */
@Composable
internal fun rememberToday(zone: TimeZone? = null): Today {
    var today by remember(zone) { mutableStateOf(readToday(zone)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, zone) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                today = readToday(zone)
                val tomorrow = today.date.plus(DatePeriod(days = 1)).atStartOfDayIn(today.zone)
                delay(tomorrow - Clock.System.now())
            }
        }
    }
    return today
}

private fun readToday(zone: TimeZone?): Today {
    val usedZone = zone ?: TimeZone.currentSystemDefault()
    return Today(Clock.System.todayIn(usedZone), usedZone)
}
