package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.card.presentation.mealsText
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.MealRecord
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.calendarWeeks
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_description
import st.misa.menzomat.shared.resources.history_not_known
import st.misa.menzomat.shared.resources.history_weekdays
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.mealColors
import st.misa.menzomat.ui.theme.spacing

/** A dot, its column (the dot with the ring it has on a band) and the most that are stacked in one. */
private val DOT_SIZE = 6.dp
private val DOT_COLUMN = 8.dp
private const val MOST_DOTS = 3

/**
 * A month as weeks from Monday, each day with a column of dots for every meal. The days of an undated range carry a
 * band. Where it has to be taller than it needs, its weeks are further apart.
 */
@Composable
internal fun MonthCalendar(month: MonthSummary, today: LocalDate, modifier: Modifier = Modifier) {
    val weeks = remember(month.month) { calendarWeeks(month.month) }
    val days = month.days.associateBy { it.date }
    Weeks(modifier) {
        Row(Modifier.fillMaxWidth()) {
            stringResource(Res.string.history_weekdays).split(" ").forEach { Weekday(it, Modifier.weight(1f)) }
        }
        weeks.forEach { week ->
            // As tall as its tallest day, which every band then fills.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                week.forEach { date ->
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    val day = date?.let(days::get)
                    if (day == null) Box(cell) else Day(day, month.undated, today, cell)
                }
            }
        }
    }
}

/** As tall as the calendar of a month with a week for each of [dots], the most that are stacked in it; to be measured only. */
@Composable
internal fun MonthCalendarTemplate(dots: List<Int>) {
    Weeks {
        Weekday("")
        dots.forEach { count ->
            Column(Modifier.padding(bottom = MaterialTheme.spacing.extraSmall)) {
                DayNumber(1, isToday = false, color = Color.Unspecified)
                repeat(count) { Dot(Color.Unspecified, Color.Unspecified) }
            }
        }
    }
}

/** For each week, the most dots that are stacked in it. A gray dot is only ever beside a colored one. */
internal fun mostDots(month: MonthSummary): List<Int> {
    val days = month.days.associateBy { it.date }
    return calendarWeeks(month.month).map { week ->
        week.maxOf { date -> days[date]?.let { day -> Meal.entries.maxOf { day.meals[it] } } ?: 0 }.coerceAtMost(MOST_DOTS)
    }
}

/** The last week's space under its dots is part of the gap under the calendar. */
@Composable
private fun Weeks(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier.fillMaxWidth().overlapping(bottom = spacing.extraSmall),
        verticalArrangement = SpaceBetweenAtLeast(spacing.extraSmall),
        content = content,
    )
}

private data class SpaceBetweenAtLeast(override val spacing: Dp) : Arrangement.Vertical by Arrangement.SpaceBetween

@Composable
private fun Weekday(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier.clearAndSetSemantics {},
    )
}

@Composable
private fun Day(day: CalendarDay, ranges: List<MealRecord>, today: LocalDate, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val dates = LocalPlatformServices.current.dateFormatter
    val band = if (day.isUndated) {
        val (begins, ends) = bandEnds(day.date, ranges)
        var shape = MaterialTheme.shapes.large
        if (!begins) shape = shape.copy(topStart = ZeroCornerSize, bottomStart = ZeroCornerSize)
        if (!ends) shape = shape.copy(topEnd = ZeroCornerSize, bottomEnd = ZeroCornerSize)
        Modifier.background(colors.secondaryContainer, shape)
    } else {
        Modifier
    }
    val hasMeals = day.meals.total > 0
    val words = if (hasMeals || day.isUndated) {
        stringResource(
            Res.string.history_description,
            dates.mediumDate(day.date),
            if (hasMeals) mealsText(day.meals) else stringResource(Res.string.history_not_known),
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
        DayNumber(
            day.date.day,
            isToday,
            color = when {
                isToday -> colors.onPrimary
                day.date > today -> colors.outline
                else -> Color.Unspecified
            },
        )
        if (hasMeals) Dots(day)
    }
}

@Composable
private fun DayNumber(day: Int, isToday: Boolean, color: Color) {
    Box(
        modifier = Modifier.defaultMinSize(minWidth = 26.dp, minHeight = 26.dp)
            .then(if (isToday) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(day.toString(), style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
private fun Dots(day: CalendarDay) {
    val colors = mealColors(MaterialTheme.colorScheme)
    // The colors alone do not stand out enough on the band.
    val ring = if (day.isUndated) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent
    Row {
        Meal.entries.forEach { meal ->
            val eaten = day.meals[meal].coerceAtMost(MOST_DOTS)
            Column(Modifier.width(DOT_COLUMN)) {
                repeat(eaten) { Dot(colors[meal], ring) }
                if (eaten == 0 && meal in day.notEaten) Dot(colors.notEaten, ring)
            }
        }
    }
}

@Composable
private fun Dot(color: Color, ring: Color) {
    Box(Modifier.size(DOT_COLUMN).background(ring, CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(DOT_SIZE).background(color, CircleShape))
    }
}
