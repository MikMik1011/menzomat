package st.misa.menzomat.card.presentation.card.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.WarningReason
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.warning_invalid
import st.misa.menzomat.shared.resources.warning_line
import st.misa.menzomat.shared.resources.warning_missing
import st.misa.menzomat.shared.resources.warning_truncated
import st.misa.menzomat.shared.resources.warning_unreadable
import st.misa.menzomat.shared.resources.warning_unreadable_unknown
import st.misa.menzomat.shared.resources.warnings_collapse
import st.misa.menzomat.shared.resources.warnings_expand
import st.misa.menzomat.shared.resources.warnings_title
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTone

/** Fields the profile could not decode, folded into one warning line; a tap lists them. */
@Composable
internal fun WarningsSection(card: StudentCard) {
    if (card.warnings.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "warnings chevron")
    Notice(
        text = stringResource(Res.string.warnings_title),
        icon = Icons.Rounded.WarningAmber,
        tone = NoticeTone.Warning,
        onClick = { expanded = !expanded },
        onClickLabel = stringResource(if (expanded) Res.string.warnings_collapse else Res.string.warnings_expand),
        action = { Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.rotate(rotation)) },
        details = if (expanded) {
            {
                card.warnings.forEach {
                    Text(stringResource(Res.string.warning_line, it.field, reasonText(it.reason)), style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun reasonText(reason: WarningReason): String = when (reason) {
    WarningReason.Truncated -> stringResource(Res.string.warning_truncated)
    WarningReason.Missing -> stringResource(Res.string.warning_missing)
    is WarningReason.Invalid -> stringResource(Res.string.warning_invalid, reason.detail)
    is WarningReason.Unreadable ->
        reason.detail?.let { stringResource(Res.string.warning_unreadable, it) } ?: stringResource(Res.string.warning_unreadable_unknown)
}
