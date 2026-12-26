package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.card.presentation.mealName
import st.misa.menzomat.card.presentation.mealsText
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.calendarWeeks
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_description
import st.misa.menzomat.shared.resources.history_entered
import st.misa.menzomat.shared.resources.history_no_meals
import st.misa.menzomat.shared.resources.history_not_known
import st.misa.menzomat.shared.resources.history_not_logged
import st.misa.menzomat.shared.resources.history_not_scanned
import st.misa.menzomat.shared.resources.history_weekdays
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.mealColors
import st.misa.menzomat.ui.theme.spacing
import st.misa.menzomat.ui.theme.streakColors

/** Around a number for its circle, or for the ring of the open day, whatever the size of the text. */
private val CIRCLE_ROOM = 16.dp
private val RING_WIDTH = 2.dp

/** Of the circle of a scanned day in the shown streak, and of any circle inside the ring, which it does not touch. */
private val CIRCLE_INSET = 2.dp
private val CIRCLE_INSET_IN_RING = 3.dp

/** The background of a day that was not scanned, which stays apart from the days beside it and in a streak from its edge. */
private val NOT_SCANNED_SIDES = 3.dp
private val NOT_SCANNED_ENDS = 1.dp

/** A dot, its column (the dot with the ring it has on a background) and the most that are stacked in one. */
private val DOT_SIZE = 6.dp
private val DOT_COLUMN = 8.dp
private const val MOST_DOTS = 3

/** The line of the hollow dot for a meal that is not logged. */
private val HOLLOW_LINE = 1.5.dp

/**
 * A month as weeks from Monday, each day with a column of dots for every meal. A day up to [today] is a button, and
 * [openDay] has a ring. Days that were not scanned have a background of their own, which a key under the weeks explains.
 * [highlight] is the streak shown, [names] what it is called: both names when the current one is the best.
 */
@Composable
internal fun MonthCalendar(
    month: MonthSummary,
    today: LocalDate,
    openDay: LocalDate?,
    highlight: LocalDateRange?,
    names: List<String>,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val weeks = remember(month.month) { calendarWeeks(month.month) }
    val days = month.days.associateBy { it.date }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.extraSmall)) {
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
            // As tall as its tallest day, which every background then fills.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                week.forEach { date ->
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    val day = date?.let(days::get)
                    if (day == null) {
                        Box(cell)
                    } else {
                        Day(day, today, isOpen = date == openDay, highlight?.takeIf { date in it }, names, { onOpenDay(date) }, cell)
                    }
                }
            }
        }
        if (month.days.any { it.isNotScanned }) NotScannedKey(Modifier.padding(top = spacing.extraSmall))
    }
}

/** [streak] is the one shown, when it goes over this day. */
@Composable
private fun Day(
    day: CalendarDay,
    today: LocalDate,
    isOpen: Boolean,
    streak: LocalDateRange?,
    names: List<String>,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    val shape = MaterialTheme.shapes.large
    val isLater = day.date > today
    // A day after today with nothing to say is not read out as a bare number.
    val words = if (isLater && day.meals.isEmpty) {
        null
    } else {
        stringResource(
            Res.string.history_description,
            LocalPlatformServices.current.dateFormatter.mediumDate(day.date),
            dayText(day, names.takeIf { streak != null }.orEmpty()),
        )
    }
    Box(
        modifier = modifier
            .then(if (streak != null) Modifier.band(day.date, streak) else Modifier)
            .then(if (isLater) Modifier else Modifier.clip(shape).clickable(role = Role.Button, onClick = onOpen))
            .clearAndSetSemantics { if (words != null) contentDescription = words }
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (day.isNotScanned) {
            Box(
                Modifier.matchParentSize()
                    .padding(horizontal = NOT_SCANNED_SIDES, vertical = NOT_SCANNED_ENDS)
                    .background(MaterialTheme.colorScheme.secondaryContainer, shape),
            )
        }
        Column(
            Modifier.padding(top = RING_WIDTH, bottom = MaterialTheme.spacing.extraSmall),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DayNumber(day, isToday = day.date == today, isLater, isOpen, isCounted = streak != null && !day.sources.scanned.isEmpty)
            if (!day.meals.isEmpty) Dots(day)
        }
    }
}

/** Joined with the days beside it, and round only where [streak] starts and ends. */
@Composable
private fun Modifier.band(date: LocalDate, streak: LocalDateRange): Modifier {
    val (begins, ends) = bandEnds(date, streak)
    var shape = MaterialTheme.shapes.large
    if (!begins) shape = shape.copy(topStart = ZeroCornerSize, bottomStart = ZeroCornerSize)
    if (!ends) shape = shape.copy(topEnd = ZeroCornerSize, bottomEnd = ZeroCornerSize)
    return background(streakColors(MaterialTheme.colorScheme).band, shape)
}

/** The day of the month, in a circle today and when it [isCounted] in the shown streak. */
@Composable
private fun DayNumber(day: CalendarDay, isToday: Boolean, isLater: Boolean, isOpen: Boolean, isCounted: Boolean) {
    val colors = MaterialTheme.colorScheme
    val streak = streakColors(colors)
    val style = MaterialTheme.typography.bodySmall
    Box(
        modifier = Modifier.size(with(LocalDensity.current) { style.fontSize.toDp() } + CIRCLE_ROOM)
            .then(if (isOpen) Modifier.border(RING_WIDTH, colors.primary, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (isToday || isCounted) {
            val inset = if (isOpen) CIRCLE_INSET_IN_RING else if (isToday) 0.dp else CIRCLE_INSET
            Box(Modifier.matchParentSize().padding(inset).background(if (isToday) colors.primary else streak.day, CircleShape))
        }
        Text(
            day.date.day.toString(),
            style = style,
            color = when {
                isToday -> colors.onPrimary
                isCounted -> streak.onDay
                isLater -> colors.outline
                else -> Color.Unspecified
            },
        )
    }
}

/**
 * "Lunch ×1 · Dinner ×1 · Entered by you: Dinner · Not logged: Breakfast · Not scanned · Current streak": all that is
 * seen of the day, and what the student entered. [streaks] are the names of the shown streak it is in.
 */
@Composable
private fun dayText(day: CalendarDay, streaks: List<String>): String {
    val entered = Meal.entries.filter { day.sources.entered[it] > 0 }
    val parts = when {
        !day.meals.isEmpty -> listOfNotNull(
            mealsText(day.meals),
            if (entered.isEmpty()) null else stringResource(Res.string.history_description, stringResource(Res.string.history_entered), mealNames(entered)),
            if (day.notLogged.isEmpty()) null else stringResource(Res.string.history_not_logged, mealNames(day.notLogged)),
            if (day.isNotScanned) stringResource(Res.string.history_not_scanned) else null,
        )
        day.undated.isEmpty && day.notKnown.isEmpty() -> listOf(stringResource(Res.string.history_no_meals))
        else -> listOf(stringResource(Res.string.history_not_known))
    }
    return (parts + streaks).joinToString(" · ")
}

@Composable
private fun mealNames(meals: Collection<Meal>): String = Meal.entries.filter { it in meals }.map { mealName(it) }.joinToString(", ")

@Composable
private fun Dots(day: CalendarDay) {
    val colors = mealColors(MaterialTheme.colorScheme)
    // The colors alone do not stand out enough on the background of a day that was not scanned.
    val ring = if (day.isNotScanned) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent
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

/** A small piece of the background of the days that were not scanned, and what it means. */
@Composable
private fun NotScannedKey(modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 22.dp, height = 14.dp).background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.extraSmall))
        Text(
            stringResource(Res.string.history_not_scanned),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
