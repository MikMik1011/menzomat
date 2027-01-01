package st.misa.menzomat.history.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.card.presentation.mealName
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.UndatedLine
import st.misa.menzomat.history.domain.meals.mealBalance
import st.misa.menzomat.history.presentation.components.CountStepper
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
import st.misa.menzomat.shared.resources.history_use_suggestion
import st.misa.menzomat.ui.components.ButtonLabel
import st.misa.menzomat.ui.components.ConfirmDialog
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTextAction
import st.misa.menzomat.ui.components.NoticeTone
import st.misa.menzomat.ui.theme.spacing

/** The open question about a line: whose it is, its [days], and the numbers [picked] so far. */
internal data class UndatedQuestion(val studentId: Long, val days: LocalDateRange, val picked: Map<Meal, Int> = emptyMap()) {
    /** The line it is about, or null once [month] has none with these days. */
    fun lineIn(month: MonthSummary): UndatedLine? = (month.undated + listOfNotNull(month.asked)).firstOrNull { it.days == days }

    /**
     * What was picked, without what [line] has no room for since a scan. A meal that nobody picked here goes with the
     * line, or saving would change it too. Its number can be over the most, as for someone who paid for others too.
     */
    fun leftOf(line: UndatedLine): MealBalance = mealBalance { meal ->
        picked[meal]?.let { minOf(it, maxOf(line.most[meal], line.left[meal], line.suggested[meal])) } ?: line.asked[meal]
    }

    /** With the meals of [left] that differ from what is shown for [line]. */
    fun picking(line: UndatedLine, left: MealBalance): UndatedQuestion {
        val shown = leftOf(line)
        return copy(picked = picked + Meal.entries.filter { left[it] != shown[it] }.associateWith { left[it] })
    }

    companion object {
        val Saver: Saver<UndatedQuestion?, Any> = listSaver(
            save = { question ->
                question?.run {
                    listOf(studentId, days.start.toString(), days.endInclusive.toString()) + Meal.entries.map { picked[it] }
                }.orEmpty()
            },
            restore = { saved ->
                val (first, last) = saved.subList(1, 3).map { LocalDate.parse(it as String) }
                val picked = Meal.entries.zip(saved.drop(3)).mapNotNull { (meal, count) -> (count as Int?)?.let { meal to it } }
                UndatedQuestion(saved[0] as Long, first..last, picked.toMap())
            },
        )
    }
}

/** Offers to enter the meals of [line], which were eaten before the month's first scan. */
@Composable
internal fun MonthStartNotice(line: UndatedLine, onEnter: () -> Unit, onDismiss: () -> Unit) {
    Notice(
        text = stringResource(Res.string.history_start_notice, daysText(line.days)),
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

/** Asks how many meals of [line] have no day. The ones that are on its days already are left out. */
@Composable
internal fun UndatedDialog(
    line: UndatedLine,
    left: MealBalance,
    onChange: (MealBalance) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        icon = Icons.Rounded.EditCalendar,
        title = stringResource(Res.string.history_start_question, daysText(line.days)),
        confirmText = stringResource(Res.string.card_save_confirm),
        dismissText = stringResource(Res.string.delete_data_cancel),
        onConfirm = onSave,
        onDismiss = onDismiss,
    ) {
        Column(Modifier.padding(top = MaterialTheme.spacing.medium), horizontalAlignment = Alignment.CenterHorizontally) {
            Meal.entries.forEach { meal ->
                MealStepper(mealName(meal), left[meal], line.most[meal]) { count ->
                    onChange(mealBalance { if (it == meal) count else left[it] })
                }
            }
            TextButton(
                onClick = { onChange(line.suggested) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.padding(top = MaterialTheme.spacing.small).heightIn(min = 48.dp),
                enabled = left != line.suggested,
                contentPadding = ButtonDefaults.TextButtonWithIconContentPadding,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                ButtonLabel(stringResource(Res.string.history_use_suggestion))
            }
        }
    }
}

@Composable
private fun MealStepper(name: String, count: Int, most: Int, onChange: (Int) -> Unit) {
    // One item to a screen reader, apart from the buttons.
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        ButtonLabel(name, Modifier.weight(1f))
        CountStepper(
            name,
            count,
            range = 0..most,
            fewer = stringResource(Res.string.history_fewer, name),
            more = stringResource(Res.string.history_more, name),
            onChange = onChange,
        )
    }
}
