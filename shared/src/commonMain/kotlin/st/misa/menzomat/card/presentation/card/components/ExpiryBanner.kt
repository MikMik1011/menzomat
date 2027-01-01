package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Validity
import st.misa.menzomat.card.presentation.card.ExpiryWarning
import st.misa.menzomat.card.presentation.card.expiryWarning
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.expiry_ago_one
import st.misa.menzomat.shared.resources.expiry_ago_other
import st.misa.menzomat.shared.resources.expiry_soon_one
import st.misa.menzomat.shared.resources.expiry_soon_other
import st.misa.menzomat.shared.resources.expiry_today
import st.misa.menzomat.shared.resources.expiry_yesterday
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTone
import st.misa.menzomat.ui.components.countedText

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
                countedText(Res.string.expiry_ago_one, Res.string.expiry_ago_other, expiry.daysAgo, expiry.daysAgo)
            }
        is ExpiryWarning.ExpiresSoon ->
            if (expiry.daysLeft == 0) {
                stringResource(Res.string.expiry_today)
            } else {
                countedText(Res.string.expiry_soon_one, Res.string.expiry_soon_other, expiry.daysLeft, expiry.daysLeft)
            }
    }
    Notice(text = text, icon = icon, tone = NoticeTone.Warning)
}
