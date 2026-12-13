package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.profile_low_confidence
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTone

@Composable
internal fun LowConfidenceNote(profileName: String) {
    Notice(
        text = stringResource(Res.string.profile_low_confidence, profileName),
        icon = Icons.Rounded.QuestionMark,
        tone = NoticeTone.Warning,
    )
}
