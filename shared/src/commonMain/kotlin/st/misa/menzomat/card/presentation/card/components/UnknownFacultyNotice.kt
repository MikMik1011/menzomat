package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.faculty_report
import st.misa.menzomat.shared.resources.faculty_unknown
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTextAction
import st.misa.menzomat.ui.components.NoticeTone

/** The app has no name for this card's faculty, so the user can send it. Nothing is wrong with the card. */
@Composable
internal fun UnknownFacultyNotice(onReport: () -> Unit) {
    Notice(
        text = stringResource(Res.string.faculty_unknown),
        icon = Icons.Rounded.QuestionMark,
        tone = NoticeTone.Neutral,
        action = { NoticeTextAction(stringResource(Res.string.faculty_report), onReport) },
    )
}
