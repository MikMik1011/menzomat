package st.misa.menzomat.history.presentation

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.card_save_confirm
import st.misa.menzomat.shared.resources.card_save_question
import st.misa.menzomat.shared.resources.card_save_question_meals
import st.misa.menzomat.shared.resources.error_dismiss
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTextAction
import st.misa.menzomat.ui.components.NoticeTone

/** Asks whether to keep the card on screen. [withMeals] says that its meals are then counted too. */
@Composable
internal fun SaveCardNotice(withMeals: Boolean, onSave: () -> Unit, onDismiss: () -> Unit) {
    Notice(
        text = stringResource(if (withMeals) Res.string.card_save_question_meals else Res.string.card_save_question),
        icon = Icons.Rounded.BookmarkBorder,
        tone = NoticeTone.Neutral,
        action = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NoticeTextAction(stringResource(Res.string.card_save_confirm), onSave)
                IconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.error_dismiss))
                }
            }
        },
    )
}
