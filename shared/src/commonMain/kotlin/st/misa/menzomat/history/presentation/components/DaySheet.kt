package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.card.presentation.mealName
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_calculated
import st.misa.menzomat.shared.resources.history_day_add
import st.misa.menzomat.shared.resources.history_day_not_known
import st.misa.menzomat.shared.resources.history_day_remove
import st.misa.menzomat.shared.resources.history_earlier
import st.misa.menzomat.shared.resources.history_entered
import st.misa.menzomat.shared.resources.history_later
import st.misa.menzomat.shared.resources.history_undated_count
import st.misa.menzomat.shared.resources.last_transaction_label
import st.misa.menzomat.ui.components.SheetOrDialog
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.mealColors
import st.misa.menzomat.ui.theme.spacing

/** The most of a meal a student can get in a day, so the most that can be added. */
private const val MOST_A_DAY = 2

private val DOT_SIZE = 12.dp
private val DOT_GAP = 12.dp
private val HOLLOW_LINE = 1.5.dp

/** The space around an arrow's icon, which reaches past the edge of the title. */
private val ARROW_INSET = 12.dp

/**
 * One day of the calendar: how many of each meal, where each one's day comes from, and a note for each. [onStep] goes a
 * day back (-1) or on (1). What is being written is saved for the day it was opened on, whatever is shown next.
 */
@Composable
internal fun DaySheet(
    day: CalendarDay,
    canGoEarlier: Boolean,
    canGoLater: Boolean,
    onStep: (Int) -> Unit,
    onSetMeals: (Meal, Int) -> Unit,
    onNote: (Meal, String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Above the sheet, which turning the phone can make a dialog.
    val drafts = key(day.date) { Meal.entries.map { key(it) { rememberUnlessLeft(null, DraftSaver) } } }
    SheetOrDialog(title = { DayBar(day, canGoEarlier, canGoLater, onStep) }, onDismiss) {
        val focusManager = LocalFocusManager.current
        // Nothing else in the sheet takes the focus from a field, so a tap beside it does.
        Column(Modifier.pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } }) {
            Meal.entries.forEach { meal ->
                key(day.date, meal) {
                    MealRow(day, meal, drafts[meal.ordinal], onSetCount = { onSetMeals(meal, it) }, onNote = { onNote(meal, it) })
                }
            }
        }
    }
}

/** The day, between the arrows to the ones beside it. */
@Composable
private fun DayBar(day: CalendarDay, canGoEarlier: Boolean, canGoLater: Boolean, onStep: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().overlapping(sides = ARROW_INSET), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onStep(-1) }, shapes = IconButtonDefaults.shapes(), enabled = canGoEarlier) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(Res.string.history_earlier))
        }
        Text(
            LocalPlatformServices.current.dateFormatter.weekdayDate(day.date),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
        IconButton(onClick = { onStep(1) }, shapes = IconButtonDefaults.shapes(), enabled = canGoLater) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(Res.string.history_later))
        }
    }
}

/** A meal with its count, and under it the note, which is only there with a meal. */
@Composable
private fun MealRow(
    day: CalendarDay,
    meal: Meal,
    draft: MutableState<TextFieldValue?>,
    onSetCount: (Int) -> Unit,
    onNote: (String) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val name = mealName(meal)
    val eaten = day.meals[meal]
    val scanned = day.sources.scanned[meal]
    // Goes on from what was tapped, without waiting for it to be stored.
    var tapped by remember(eaten) { mutableIntStateOf(eaten) }
    val count = tapped
    Column(Modifier.fillMaxWidth().padding(start = spacing.medium + spacing.extraSmall, end = spacing.extraSmall, bottom = spacing.small)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MealDot(meal, isHollow = eaten == 0)
            Spacer(Modifier.width(DOT_GAP))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                sourceText(day, meal)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ProvideTextStyle(MaterialTheme.typography.titleMedium) {
                CountStepper(
                    name,
                    count,
                    range = scanned..MOST_A_DAY,
                    fewer = stringResource(Res.string.history_day_remove, name),
                    more = stringResource(Res.string.history_day_add, name),
                    onChange = {
                        // A second tap can come before the first one is drawn.
                        val next = tapped + (it - count)
                        if (next in scanned..maxOf(count, MOST_A_DAY)) {
                            tapped = next
                            onSetCount(next)
                        }
                    },
                )
            }
        }
        if (eaten > 0) {
            Box(Modifier.padding(start = DOT_SIZE + DOT_GAP, end = spacing.medium)) {
                NoteField(day.notes[meal], name, draft, onNote)
            }
        }
    }
}

/** As in the calendar: hollow when the meal is not logged. */
@Composable
private fun MealDot(meal: Meal, isHollow: Boolean) {
    val colors = mealColors(MaterialTheme.colorScheme)
    val look = if (isHollow) Modifier.border(HOLLOW_LINE, colors.notLogged, CircleShape) else Modifier.background(colors[meal], CircleShape)
    Box(Modifier.size(DOT_SIZE).then(look))
}

/**
 * Where the day of the meals comes from: "Last transaction · Entered by you". Without any, whether the student said so,
 * and else how many undated ones can be from this day or that one may have been eaten; null when the scans rule it out.
 */
@Composable
private fun sourceText(day: CalendarDay, meal: Meal): String? {
    val sources = day.sources
    val undated = day.undated[meal]
    return when {
        day.meals[meal] > 0 -> listOf(
            Res.string.last_transaction_label to sources.scanned,
            Res.string.history_calculated to sources.calculated,
            Res.string.history_entered to sources.entered,
        ).filter { (_, meals) -> meals[meal] > 0 }.map { (label, _) -> stringResource(label) }.joinToString(" · ")
        meal in sources.changed -> stringResource(Res.string.history_entered)
        undated > 0 -> stringResource(Res.string.history_undated_count, undated)
        meal in day.notKnown -> stringResource(Res.string.history_day_not_known)
        else -> null
    }
}
