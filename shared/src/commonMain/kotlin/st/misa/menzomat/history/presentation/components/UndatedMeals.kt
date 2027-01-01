package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.presentation.mealsText
import st.misa.menzomat.history.domain.meals.UndatedLine
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_start_change
import st.misa.menzomat.shared.resources.history_start_enter
import st.misa.menzomat.shared.resources.history_start_notice
import st.misa.menzomat.shared.resources.history_undated
import st.misa.menzomat.ui.components.OpenRow
import st.misa.menzomat.ui.theme.spacing

/**
 * The meals of a month that have no day, under its calendar: a line, then a row for each of [lines], which opens its
 * question. One with nothing left says only its days, beside the icon of the question. Draws nothing without lines.
 */
@Composable
internal fun UndatedMeals(lines: List<UndatedLine>, onAsk: (UndatedLine) -> Unit, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return

    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(Modifier.padding(bottom = MaterialTheme.spacing.small), color = MaterialTheme.colorScheme.outlineVariant)
        lines.forEach { line ->
            val isEmpty = line.left.isEmpty
            OpenRow(
                // A range over a year's end comes with its years, and can then wrap here.
                label = stringResource(if (isEmpty) Res.string.history_start_notice else Res.string.history_undated, daysText(line.days)),
                detail = if (isEmpty) null else mealsText(line.left),
                onClickLabel = stringResource(if (isEmpty) Res.string.history_start_enter else Res.string.history_start_change),
                onClick = { onAsk(line) },
                // The row has a margin of its own, so its text starts with the rest of the card.
                modifier = Modifier.overlapping(sides = MaterialTheme.spacing.medium),
                icon = if (isEmpty) Icons.Rounded.EditCalendar else null,
            )
        }
    }
}
