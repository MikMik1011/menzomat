package st.misa.menzomat.card.presentation.card.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.presentation.card.CardActions
import st.misa.menzomat.card.presentation.card.CardContent
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.unrecognized_pick
import st.misa.menzomat.shared.resources.unrecognized_title
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTextAction
import st.misa.menzomat.ui.components.NoticeTone
import st.misa.menzomat.ui.theme.spacing

@Composable
internal fun UnrecognizedCard(content: CardContent.Unrecognized, actions: CardActions, onPickProfile: () -> Unit) {
    val spacing = MaterialTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.medium)) {
        Notice(
            text = stringResource(Res.string.unrecognized_title),
            icon = Icons.AutoMirrored.Rounded.HelpOutline,
            tone = NoticeTone.Warning,
            action = { NoticeTextAction(stringResource(Res.string.unrecognized_pick), onPickProfile) },
            // It heads the raw data under it, as the title it replaced did.
            isHeading = true,
        )
        RawSection(content.dump, actions, initiallyExpanded = true)
    }
}
