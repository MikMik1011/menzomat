package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.presentation.mealsText
import st.misa.menzomat.history.domain.meals.CountedStart
import st.misa.menzomat.history.domain.meals.MealRecord
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_start_change
import st.misa.menzomat.shared.resources.history_start_enter
import st.misa.menzomat.shared.resources.history_start_notice
import st.misa.menzomat.shared.resources.history_undated
import st.misa.menzomat.ui.theme.spacing

private val TOUCH_ROOM = 6.dp

/** Of the piece of band and the icon, so the texts beside them start on one line. */
private val MARK_WIDTH = 22.dp

/**
 * The meals of a month that have no day, under its calendar: a line, then each range of [ranges] beside a piece of
 * its band. The card around it leaves the gap above the line. The range of a [start] opens its question again. Without
 * such a range, because the question was closed or no meals were entered, a row of its own does, so neither is final.
 * Draws nothing when there is no row.
 */
@Composable
internal fun UndatedMeals(ranges: List<MealRecord>, start: CountedStart?, onAskAgain: () -> Unit, modifier: Modifier = Modifier) {
    val known = start?.takeUnless { it.isOpen }
    val hasRowOfItsOwn = known != null && known.hasChoice && ranges.none { it.days == known.start.days }
    if (ranges.isEmpty() && !hasRowOfItsOwn) return

    val spacing = MaterialTheme.spacing
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        // With the column's own gap this leaves spacing.medium under the line, as there is above it.
        HorizontalDivider(Modifier.padding(bottom = spacing.medium - spacing.small), color = MaterialTheme.colorScheme.outlineVariant)
        if (known != null && hasRowOfItsOwn) {
            DaysRow(
                title = stringResource(Res.string.history_start_notice, daysText(known.start.days)),
                meals = null,
                onClick = onAskAgain,
                clickLabel = stringResource(Res.string.history_start_enter),
            ) {
                Icon(
                    Icons.Rounded.EditCalendar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(MARK_WIDTH),
                )
            }
        }
        ranges.forEach { range ->
            DaysRow(
                // A range over a year's end comes with its years, and can then wrap here.
                title = stringResource(Res.string.history_undated, daysText(range.days)),
                meals = mealsText(range.meals),
                onClick = onAskAgain.takeIf { range.days == known?.start?.days },
                clickLabel = stringResource(Res.string.history_start_change),
            ) {
                Box(Modifier.size(width = MARK_WIDTH, height = 12.dp).background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small))
            }
        }
    }
}

/** A [mark], [title] and [meals], which can be tapped when there is an [onClick]. */
@Composable
private fun DaysRow(title: String, meals: String?, onClick: (() -> Unit)?, clickLabel: String, mark: @Composable () -> Unit) {
    val spacing = MaterialTheme.spacing
    Row(
        modifier = if (onClick != null) {
            // The room a touch needs reaches into the gaps around the row, so its text stays where it is.
            Modifier
                .overlapping(top = TOUCH_ROOM, bottom = TOUCH_ROOM, sides = spacing.small)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = spacing.small, vertical = TOUCH_ROOM)
        } else {
            Modifier.semantics(mergeDescendants = true) {}
        },
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mark()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (meals != null) Text(meals, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
