package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Schedule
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
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Validity
import st.misa.menzomat.card.presentation.card.ExpiryWarning
import st.misa.menzomat.card.presentation.card.expiryWarning
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.expiry_ago
import st.misa.menzomat.shared.resources.expiry_soon
import st.misa.menzomat.shared.resources.expiry_today
import st.misa.menzomat.shared.resources.expiry_yesterday
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTone
import kotlin.time.Clock

/** A card that has expired, or soon will, says how long ago or how soon, in a calm warning tint. Nothing is shown for a valid card. */
@Composable
internal fun ExpiryBanner(validity: Validity?, today: LocalDate) {
    val expiry = expiryWarning(validity, today) ?: return
    val icon = if (expiry is ExpiryWarning.Expired) Icons.Rounded.EventBusy else Icons.Rounded.Schedule
    val text = when (expiry) {
        is ExpiryWarning.Expired ->
            if (expiry.daysAgo == 1) {
                stringResource(Res.string.expiry_yesterday)
            } else {
                pluralStringResource(Res.plurals.expiry_ago, expiry.daysAgo, expiry.daysAgo)
            }
        is ExpiryWarning.ExpiresSoon ->
            if (expiry.daysLeft == 0) {
                stringResource(Res.string.expiry_today)
            } else {
                pluralStringResource(Res.plurals.expiry_soon, expiry.daysLeft, expiry.daysLeft)
            }
    }
    Notice(text = text, icon = icon, tone = NoticeTone.Warning)
}

/** Today's [date], in the time [zone] the phone is in. */
internal data class Today(val date: LocalDate, val zone: TimeZone)

/**
 * Today, read again each time the screen resumes, since it stays composed while the app is in the background, and at
 * midnight while it is open.
 */
@Composable
internal fun rememberToday(): Today {
    var today by remember { mutableStateOf(readToday()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                today = readToday()
                val tomorrow = today.date.plus(DatePeriod(days = 1)).atStartOfDayIn(today.zone)
                delay(tomorrow - Clock.System.now())
            }
        }
    }
    return today
}

private fun readToday(): Today {
    val zone = TimeZone.currentSystemDefault()
    return Today(Clock.System.todayIn(zone), zone)
}
