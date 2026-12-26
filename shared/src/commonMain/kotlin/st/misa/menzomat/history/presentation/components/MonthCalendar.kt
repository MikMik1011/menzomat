package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.card.presentation.mealName
import st.misa.menzomat.card.presentation.mealsText
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.UndatedLine
import st.misa.menzomat.history.domain.meals.calendarWeeks
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_description
import st.misa.menzomat.shared.resources.history_not_known
import st.misa.menzomat.shared.resources.history_not_logged
import st.misa.menzomat.shared.resources.history_weekdays
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.mealColors
import st.misa.menzomat.ui.theme.spacing

/** A dot, its column (the dot with the ring it has on a band) and the most that are stacked in one. */
private val DOT_SIZE = 6.dp
private val DOT_COLUMN = 8.dp
private const val MOST_DOTS = 3

/** The line of the hollow dot for a meal that is not logged. */
private val HOLLOW_LINE = 1.5.dp

/**
 * A month as weeks from Monday, each day with a column of dots for every meal. The days undated meals can be from
 * carry a band. The last week's space under its dots is part of the gap under the calendar.
 */
@Composable
internal fun MonthCalendar(month: MonthSummary, today: LocalDate, modifier: Modifier = Modifier) {
    val spacing = MaterialTheme.spacing
    val weeks = remember(month.month) { calendarWeeks(month.month) }
    val days = month.days.associateBy { it.date }
    val undated = month.undated.filterNot { it.left.isEmpty }
    Column(
        modifier.fillMaxWidth().overlapping(bottom = spacing.extraSmall),
        verticalArrangement = Arrangement.spacedBy(spacing.extraSmall),
    ) {
        Row(Modifier.fillMaxWidth()) {
            stringResource(Res.string.history_weekdays).split(" ").forEach { weekday ->
                Text(
                    weekday,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clearAndSetSemantics {},
                )
            }
        }
        weeks.forEach { week ->
            // As tall as its tallest day, which every band then fills.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                week.forEach { date ->
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    val day = date?.let(days::get)
                    if (day == null) Box(cell) else Day(day, undated, today, cell)
                }
            }
        }
    }
}

@Composable
private fun Day(day: CalendarDay, lines: List<UndatedLine>, today: LocalDate, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val dates = LocalPlatformServices.current.dateFormatter
    val isUndated = !day.undated.isEmpty
    val band = if (isUndated) {
        val (begins, ends) = bandEnds(day.date, lines)
        var shape = MaterialTheme.shapes.large
        if (!begins) shape = shape.copy(topStart = ZeroCornerSize, bottomStart = ZeroCornerSize)
        if (!ends) shape = shape.copy(topEnd = ZeroCornerSize, bottomEnd = ZeroCornerSize)
        Modifier.background(colors.secondaryContainer, shape)
    } else {
        Modifier
    }
    val hasMeals = day.meals.total > 0
    val words = if (hasMeals || isUndated) {
        stringResource(
            Res.string.history_description,
            dates.mediumDate(day.date),
            if (hasMeals) dayText(day) else stringResource(Res.string.history_not_known),
        )
    } else {
        null
    }
    Column(
        modifier = modifier
            // A day with nothing to say is not read out as a bare number.
            .clearAndSetSemantics { if (words != null) contentDescription = words }
            .then(band)
            .padding(bottom = MaterialTheme.spacing.extraSmall),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val isToday = day.date == today
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 26.dp, minHeight = 26.dp)
                .then(if (isToday) Modifier.background(colors.primary, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.date.day.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    isToday -> colors.onPrimary
                    day.date > today -> colors.onSurfaceVariant
                    else -> Color.Unspecified
                },
            )
        }
        if (hasMeals) Dots(day)
    }
}

/** "Lunch ×1 · Dinner ×2 · Not logged: Breakfast": all that the day's dots say. */
@Composable
private fun dayText(day: CalendarDay): String {
    val eaten = mealsText(day.meals)
    if (day.notLogged.isEmpty()) return eaten
    val notLogged = Meal.entries.filter { it in day.notLogged }.map { mealName(it) }.joinToString(", ")
    return "$eaten · ${stringResource(Res.string.history_not_logged, notLogged)}"
}

@Composable
private fun Dots(day: CalendarDay) {
    val colors = mealColors(MaterialTheme.colorScheme)
    // The colors alone do not stand out enough on the band.
    val ring = if (!day.undated.isEmpty) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent
    Row {
        Meal.entries.forEach { meal ->
            val eaten = day.meals[meal].coerceAtMost(MOST_DOTS)
            Column(Modifier.width(DOT_COLUMN)) {
                repeat(eaten) { Dot(Modifier.background(colors[meal], CircleShape), ring) }
                if (eaten == 0 && meal in day.notLogged) Dot(Modifier.border(HOLLOW_LINE, colors.notLogged, CircleShape), ring)
            }
        }
    }
}

@Composable
private fun Dot(look: Modifier, ring: Color) {
    Box(Modifier.size(DOT_COLUMN).background(ring, CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(DOT_SIZE).then(look))
    }
}
