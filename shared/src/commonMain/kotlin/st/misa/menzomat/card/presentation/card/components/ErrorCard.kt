package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCardOff
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.SdCardAlert
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.CardReadError
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.error_communication
import st.misa.menzomat.shared.resources.error_communication_unknown
import st.misa.menzomat.shared.resources.error_dismiss
import st.misa.menzomat.shared.resources.error_no_apps
import st.misa.menzomat.shared.resources.error_not_desfire
import st.misa.menzomat.shared.resources.error_not_stored
import st.misa.menzomat.shared.resources.error_tag_lost
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTone

@Composable
internal fun ErrorCard(error: CardReadError, onDismiss: () -> Unit) {
    val message = when (error) {
        CardReadError.TagLost -> stringResource(Res.string.error_tag_lost)
        CardReadError.NotDesfire -> stringResource(Res.string.error_not_desfire)
        CardReadError.NoApplications -> stringResource(Res.string.error_no_apps)
        CardReadError.NotStored -> stringResource(Res.string.error_not_stored)
        is CardReadError.Communication ->
            error.detail?.let { stringResource(Res.string.error_communication, it) }
                ?: stringResource(Res.string.error_communication_unknown)
    }
    val icon = when (error) {
        CardReadError.TagLost -> Icons.Rounded.LinkOff
        CardReadError.NotDesfire -> Icons.Rounded.CreditCardOff
        CardReadError.NoApplications -> Icons.Rounded.SearchOff
        CardReadError.NotStored -> Icons.Rounded.SdCardAlert
        is CardReadError.Communication -> Icons.Rounded.SyncProblem
    }
    Notice(
        text = message,
        icon = icon,
        tone = NoticeTone.Error,
        // It appears after a tap, with the focus elsewhere, so a screen reader says it on its own.
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            IconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.error_dismiss))
            }
        },
    )
}
