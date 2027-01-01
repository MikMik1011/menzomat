package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_earlier
import st.misa.menzomat.shared.resources.history_later
import st.misa.menzomat.shared.resources.history_month
import st.misa.menzomat.shared.resources.history_year
import st.misa.menzomat.ui.components.ChoiceGroup
import st.misa.menzomat.ui.theme.spacing

/** The space an arrow's touch target has around its icon; the gaps next to the arrows are counted to the icon. */
private val ARROW_INSET = 12.dp

/** Month or year. */
@Composable
internal fun ModeSwitch(isYear: Boolean, onSelectYear: (Boolean) -> Unit) {
    // As tall as it is drawn, so the gaps around it are the ones between the cards. The touch target stays 48dp: it
    // reaches into them.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        ChoiceGroup(
            choices = listOf(false to stringResource(Res.string.history_month), true to stringResource(Res.string.history_year)),
            selected = isYear,
            onSelect = onSelectYear,
        )
    }
}

/**
 * Which month or year: [label], with an arrow on each side that stops at the history's limits. It has more room above and
 * below than the cards have between them.
 */
@Composable
internal fun PeriodBar(label: String, hasEarlier: Boolean, hasLater: Boolean, onEarlier: () -> Unit, onLater: () -> Unit) {
    val arrow = Modifier.overlapping(top = ARROW_INSET, bottom = ARROW_INSET)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onEarlier, shapes = IconButtonDefaults.shapes(), modifier = arrow, enabled = hasEarlier) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(Res.string.history_earlier))
        }
        Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton(onClick = onLater, shapes = IconButtonDefaults.shapes(), modifier = arrow, enabled = hasLater) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(Res.string.history_later))
        }
    }
}
