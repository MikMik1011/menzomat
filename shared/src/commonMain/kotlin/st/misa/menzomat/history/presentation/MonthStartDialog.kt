package st.misa.menzomat.history.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.card.presentation.mealName
import st.misa.menzomat.history.domain.meals.CountedStart
import st.misa.menzomat.history.domain.meals.MonthStart
import st.misa.menzomat.history.domain.meals.mealBalance
import st.misa.menzomat.history.presentation.components.daysText
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.card_save_confirm
import st.misa.menzomat.shared.resources.delete_data_cancel
import st.misa.menzomat.shared.resources.error_dismiss
import st.misa.menzomat.shared.resources.history_fewer
import st.misa.menzomat.shared.resources.history_more
import st.misa.menzomat.shared.resources.history_start_enter
import st.misa.menzomat.shared.resources.history_start_notice
import st.misa.menzomat.shared.resources.history_start_question
import st.misa.menzomat.ui.components.ButtonLabel
import st.misa.menzomat.ui.components.ConfirmDialog
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTextAction
import st.misa.menzomat.ui.components.NoticeTone
import st.misa.menzomat.ui.theme.spacing

/** The open question about the start of a [month]: whose it is, and the totals picked so far, with the meals that have a day. */
internal data class MonthQuestion(val studentId: Long, val month: YearMonth, val eaten: MealBalance) {
    companion object {
        val Saver: Saver<MonthQuestion?, Any> = listSaver(
            save = { question ->
                question?.run { listOf(studentId, month.toString(), eaten.breakfast, eaten.lunch, eaten.dinner) }.orEmpty()
            },
            restore = { (studentId, month, breakfast, lunch, dinner) ->
                MonthQuestion(studentId as Long, YearMonth.parse(month as String), MealBalance(breakfast as Int, lunch as Int, dinner as Int))
            },
        )
    }
}

/** The question for the student with [studentId], from what they answered before or else from what the card suggests. */
internal fun CountedStart.questionFor(studentId: Long) = MonthQuestion(studentId, start.month, total ?: start.suggested)

/** Offers to enter the meals that were eaten before the month's first scan. */
@Composable
internal fun MonthStartNotice(start: MonthStart, onEnter: () -> Unit, onDismiss: () -> Unit) {
    Notice(
        text = stringResource(Res.string.history_start_notice, daysText(start.days)),
        icon = Icons.Rounded.EditCalendar,
        tone = NoticeTone.Neutral,
        action = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NoticeTextAction(stringResource(Res.string.history_start_enter), onEnter)
                IconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.error_dismiss))
                }
            }
        },
    )
}

/**
 * Asks how many of each meal were eaten up to the first scan of the month, besides those that scan gives a day: they are
 * in the month already. [eaten] has them too, and goes through the totals that fit the card.
 */
@Composable
internal fun MonthStartDialog(
    start: MonthStart,
    eaten: MealBalance,
    onChange: (MealBalance) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        icon = Icons.Rounded.EditCalendar,
        title = stringResource(Res.string.history_start_question, daysText(start.days)),
        confirmText = stringResource(Res.string.card_save_confirm),
        dismissText = stringResource(Res.string.delete_data_cancel),
        onConfirm = onSave,
        onDismiss = onDismiss,
    ) {
        Column(Modifier.padding(top = MaterialTheme.spacing.medium)) {
            Meal.entries.forEach { meal ->
                val dated = start.shown[meal]
                MealStepper(
                    name = mealName(meal),
                    count = maxOf(eaten[meal] - dated, 0),
                    choices = start.choices[meal].orEmpty().map { it - dated },
                    onPick = { picked -> onChange(mealBalance { if (it == meal) picked + dated else eaten[it] }) },
                )
            }
        }
    }
}

/** A meal and its [count], with a button on each side of it for the nearest of the [choices]: [count] itself may not be one. */
@Composable
private fun MealStepper(name: String, count: Int, choices: List<Int>, onPick: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "$name: $count"
            liveRegion = LiveRegionMode.Polite
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ButtonLabel(name, Modifier.weight(1f))
        StepButton(Icons.Rounded.Remove, stringResource(Res.string.history_fewer, name), choices.lastOrNull { it < count }, onPick)
        // Two digits wide, so the buttons are under each other whatever the numbers are.
        val width = with(LocalDensity.current) { (LocalTextStyle.current.fontSize * 1.5f).toDp() }
        Text(count.toString(), textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.width(width))
        StepButton(Icons.Rounded.Add, stringResource(Res.string.history_more, name), choices.firstOrNull { it > count }, onPick)
    }
}

/** Off when there is nothing to go [to]. */
@Composable
private fun StepButton(icon: ImageVector, description: String, to: Int?, onPick: (Int) -> Unit) {
    IconButton(onClick = { to?.let(onPick) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp), enabled = to != null) {
        Icon(icon, contentDescription = description)
    }
}
