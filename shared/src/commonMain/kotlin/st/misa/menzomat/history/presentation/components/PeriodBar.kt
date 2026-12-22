package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_earlier
import st.misa.menzomat.shared.resources.history_later
import st.misa.menzomat.shared.resources.history_month
import st.misa.menzomat.shared.resources.history_year
import st.misa.menzomat.ui.components.ButtonLabel
import st.misa.menzomat.ui.theme.spacing

/** The space an arrow's touch target has around its icon; the gaps next to the arrows are counted to the icon. */
private val ARROW_INSET = 12.dp

/** Month or year, and which one: [label], with an arrow on each side that stops at the history's limits. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PeriodBar(
    isYear: Boolean,
    label: String,
    hasEarlier: Boolean,
    hasLater: Boolean,
    onSelectYear: (Boolean) -> Unit,
    onEarlier: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            listOf(false to Res.string.history_month, true to Res.string.history_year).forEach { (year, resource) ->
                val text = stringResource(resource)
                val isSelected = isYear == year
                ToggleButton(
                    checked = isSelected,
                    onCheckedChange = { onSelectYear(year) },
                    // One choice of two, read as selected rather than as a checked toggle.
                    modifier = Modifier.weight(1f).clearAndSetSemantics {
                        role = Role.RadioButton
                        selected = isSelected
                        contentDescription = text
                        onClick {
                            onSelectYear(year)
                            true
                        }
                    },
                    shapes = if (year) ButtonGroupDefaults.connectedTrailingButtonShapes() else ButtonGroupDefaults.connectedLeadingButtonShapes(),
                ) { ButtonLabel(text) }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().overlapping(top = ARROW_INSET, bottom = ARROW_INSET),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onEarlier, enabled = hasEarlier) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(Res.string.history_earlier))
            }
            Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = onLater, enabled = hasLater) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(Res.string.history_later))
            }
        }
    }
}
