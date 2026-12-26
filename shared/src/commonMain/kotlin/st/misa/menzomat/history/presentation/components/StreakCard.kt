package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.history.domain.meals.MealStreak
import st.misa.menzomat.history.domain.meals.StreakDays
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_days_one
import st.misa.menzomat.shared.resources.history_days_other
import st.misa.menzomat.shared.resources.history_streak
import st.misa.menzomat.shared.resources.history_streak_best
import st.misa.menzomat.ui.components.IconBadge
import st.misa.menzomat.ui.components.countedText
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.spacing

/** The current and the best streak of the student, whichever month or year is shown. Another year than [today]'s is said. */
@Composable
internal fun StreakCard(streak: MealStreak, today: LocalDate, modifier: Modifier = Modifier) {
    val spacing = MaterialTheme.spacing
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Halves(gap = spacing.medium, modifier = Modifier.padding(spacing.medium)) {
            Half(stringResource(Res.string.history_streak), streak.current, today) { FlameBadge(isLit = streak.current != null) }
            Half(stringResource(Res.string.history_streak_best), streak.best, today) { IconBadge(Icons.Rounded.MilitaryTech) }
        }
    }
}

/** A badge, and a label above a number of scanned days and the dates of the streak; read out as one phrase. */
@Composable
private fun Half(label: String, streak: StreakDays?, today: LocalDate, badge: @Composable () -> Unit) {
    val spacing = MaterialTheme.spacing
    val count = streak?.scanned ?: 0
    val formatter = LocalPlatformServices.current.dateFormatter
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(spacing.small + spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        badge()
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                countedText(Res.string.history_days_one, Res.string.history_days_other, count, count),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                // An empty line where there are no dates keeps the two halves level.
                streak?.days?.let { formatter.dayRange(it.start, it.endInclusive, withYear = it.endInclusive.year != today.year) }.orEmpty(),
                style = MaterialTheme.typography.bodySmall.copy(lineBreak = LineBreak.Heading),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // As wide as there is room, while it asks only for its longest word: long dates wrap, and do not push
                // the halves under each other.
                modifier = Modifier.fillMaxWidth().width(IntrinsicSize.Min),
            )
        }
    }
}

/**
 * Two halves next to each other, equally wide, or under each other when one of them does not fit in half the width on
 * one line, as with large text.
 */
@Composable
private fun Halves(gap: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val gapWidth = gap.roundToPx()
        val widest = measurables.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        // Without a limit, as when asked how wide it would like to be, both get what the wider one needs.
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else widest * 2 + gapWidth
        val halfWidth = ((width - gapWidth) / 2).coerceAtLeast(0)
        val isSideBySide = widest <= halfWidth
        val placeables = measurables.map { it.measure(Constraints.fixedWidth(if (isSideBySide) halfWidth else width)) }
        val height = if (isSideBySide) placeables.maxOf { it.height } else placeables.sumOf { it.height } + gapWidth
        layout(width, height) {
            var y = 0
            placeables.forEachIndexed { index, placeable ->
                if (isSideBySide) {
                    placeable.placeRelative(index * (halfWidth + gapWidth), 0)
                } else {
                    placeable.placeRelative(0, y)
                    y += placeable.height + gapWidth
                }
            }
        }
    }
}
