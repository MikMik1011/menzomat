package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.presentation.mealsText
import st.misa.menzomat.history.domain.meals.MealRecord
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_undated
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.spacing

/**
 * The meals of a month that have no day, under its calendar: a line, then each range of [ranges] beside a piece of
 * its band. The card around it leaves the gap above the line. Call it only with ranges: an empty list still
 * draws the line.
 */
@Composable
internal fun UndatedMeals(ranges: List<MealRecord>, modifier: Modifier = Modifier) {
    val spacing = MaterialTheme.spacing
    val dates = LocalPlatformServices.current.dateFormatter
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        // With the column's own gap this leaves spacing.medium under the line, as there is above it.
        HorizontalDivider(Modifier.padding(bottom = spacing.medium - spacing.small), color = MaterialTheme.colorScheme.outlineVariant)
        ranges.forEach { range ->
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(width = 22.dp, height = 12.dp).background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small))
                // A range over a year's end comes with its years, and can then wrap here.
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.history_undated, dates.dayRange(range.days.start, range.days.endInclusive)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        mealsText(range.meals),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
