package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.nfc_disabled_action
import st.misa.menzomat.shared.resources.nfc_disabled_title
import st.misa.menzomat.ui.components.NfcOffPrompt
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTextAction
import st.misa.menzomat.ui.components.NoticeTone

/** NFC is off: the hero in place of "tap your card" when no card is stored, or one line above the stored card. */
@Composable
internal fun NfcDisabledCard(hasCard: Boolean, onTurnOn: () -> Unit) {
    val title = stringResource(Res.string.nfc_disabled_title)
    val action = stringResource(Res.string.nfc_disabled_action)
    if (hasCard) {
        Notice(
            text = title,
            icon = Icons.Rounded.Nfc,
            iconCrossedOut = true,
            tone = NoticeTone.Neutral,
            action = { NoticeTextAction(action, onTurnOn) },
        )
    } else {
        NfcOffPrompt(title) { Button(onClick = onTurnOn, shapes = ButtonDefaults.shapes()) { Text(action) } }
    }
}
