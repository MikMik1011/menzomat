package st.misa.menzomat.history.presentation.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.history.domain.meals.MealStreak
import st.misa.menzomat.history.domain.meals.StreakDays
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_days_one
import st.misa.menzomat.shared.resources.history_days_other
import st.misa.menzomat.shared.resources.history_streak
import st.misa.menzomat.shared.resources.history_streak_best
import st.misa.menzomat.shared.resources.history_streak_rule
import st.misa.menzomat.ui.components.IconBadge
import st.misa.menzomat.ui.components.countedText
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.spacing
import st.misa.menzomat.ui.theme.spatialSpec

/** One of the two streaks on the card. */
internal enum class StreakHalf { Current, Best }

internal operator fun MealStreak.get(half: StreakHalf): StreakDays? = when (half) {
    StreakHalf.Current -> current
    StreakHalf.Best -> best
}

@Composable
internal fun streakName(half: StreakHalf): String = stringResource(
    when (half) {
        StreakHalf.Current -> Res.string.history_streak
        StreakHalf.Best -> Res.string.history_streak_best
    },
)

/**
 * The current and the best streak of the student, whichever month or year is shown. Another year than [today]'s is said.
 * A tap on a half shows its streak in the calendar and another one hides it; [onShow] gets which of them is to be shown.
 */
@Composable
internal fun StreakCard(
    streak: MealStreak,
    today: LocalDate,
    shown: StreakHalf?,
    onShow: (StreakHalf?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Card(
        modifier = modifier.fillMaxWidth().animateContentSize(spatialSpec()),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(spacing.small)) {
            Halves {
                StreakHalf.entries.forEach { half ->
                    val isShown = half == shown
                    Half(streakName(half), streak[half], today, isShown, onClick = { onShow(half.takeUnless { isShown }) }) {
                        when (half) {
                            StreakHalf.Current -> FlameBadge(isLit = streak.current != null)
                            StreakHalf.Best -> IconBadge(Icons.Rounded.MilitaryTech)
                        }
                    }
                }
            }
            if (shown != null) {
                Text(
                    stringResource(Res.string.history_streak_rule),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(spacing.small).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

/**
 * A badge, and a label above a number of scanned days and the dates of the streak; read out as one phrase. A button, off
 * without a streak.
 */
@Composable
private fun Half(
    label: String,
    streak: StreakDays?,
    today: LocalDate,
    isShown: Boolean,
    onClick: () -> Unit,
    badge: @Composable () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val count = streak?.scanned ?: 0
    val formatter = LocalPlatformServices.current.dateFormatter
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(if (isShown) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .selectable(isShown, enabled = streak != null, role = Role.Button, onClick = onClick)
            // Keeps the texts of both halves at the top when the other one is taller.
            .wrapContentHeight(Alignment.Top)
            .padding(spacing.small),
        horizontalArrangement = Arrangement.spacedBy(spacing.small + spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        badge()
        // Its weight has the half asked for its height at the width the texts get, not at the least they ask for.
        Column(Modifier.weight(1f)) {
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
 * Two halves next to each other, equally wide and tall, or under each other when one of them does not fit in half the
 * width on one line, as with large text.
 */
@Composable
private fun Halves(content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val widest = measurables.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        // Without a limit, as when asked how wide it would like to be, both get what the wider one needs.
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else widest * 2
        val halfWidth = width / 2
        val isSideBySide = widest <= halfWidth
        val placeables = if (isSideBySide) {
            val tallest = measurables.maxOf { it.minIntrinsicHeight(halfWidth) }
            measurables.map { it.measure(Constraints(halfWidth, halfWidth, minHeight = tallest)) }
        } else {
            measurables.map { it.measure(Constraints.fixedWidth(width)) }
        }
        val height = if (isSideBySide) placeables.maxOf { it.height } else placeables.sumOf { it.height }
        layout(width, height) {
            var y = 0
            placeables.forEachIndexed { index, placeable ->
                if (isSideBySide) {
                    placeable.placeRelative(index * halfWidth, 0)
                } else {
                    placeable.placeRelative(0, y)
                    y += placeable.height
                }
            }
        }
    }
}
