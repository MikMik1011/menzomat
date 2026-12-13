package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.nfc_unavailable_title
import st.misa.menzomat.ui.components.NfcOffPrompt
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTone

/** The device has no NFC: the hero when no card is stored, or one line above the stored card. */
@Composable
internal fun NfcUnavailableCard(hasCard: Boolean) {
    val title = stringResource(Res.string.nfc_unavailable_title)
    if (hasCard) {
        Notice(text = title, icon = Icons.Rounded.Nfc, iconCrossedOut = true, tone = NoticeTone.Neutral)
    } else {
        NfcOffPrompt(title)
    }
}
