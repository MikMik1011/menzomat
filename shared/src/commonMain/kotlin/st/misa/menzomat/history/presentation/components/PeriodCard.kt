package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.PeriodSummary
import st.misa.menzomat.history.domain.meals.YearSummary
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_meals_one
import st.misa.menzomat.shared.resources.history_meals_other
import st.misa.menzomat.shared.resources.history_no_meals
import st.misa.menzomat.shared.resources.history_scan_every_meal
import st.misa.menzomat.ui.components.countedText
import st.misa.menzomat.ui.theme.mealColors
import st.misa.menzomat.ui.theme.spacing

/**
 * The meals of a month or a year: how many, and its [calendar] or table. An empty period says so, and one of a student
 * without any meal yet asks for the scans; a month then still has its days. [start] is the month's, whose question
 * [onAskAgain] opens again.
 */
@Composable
internal fun PeriodCard(
    summary: PeriodSummary,
    hasMealsEver: Boolean,
    calendar: @Composable (MonthSummary) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
    start: CountedStart?,
    onAskAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(spacing.medium), verticalArrangement = Arrangement.spacedBy(spacing.medium)) {
            if (summary.isEmpty) {
                Text(
                    stringResource(if (hasMealsEver) Res.string.history_no_meals else Res.string.history_scan_every_meal),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = spacing.medium),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                    Total(summary.total.total)
                    MealTotals(summary.total, withColors = summary is MonthSummary)
                }
            }
            when (summary) {
                is MonthSummary -> calendar(summary)
                is YearSummary -> if (!summary.isEmpty) YearTable(summary, onOpenMonth)
            }
            if (summary is MonthSummary) {
                UndatedMeals(summary.undated.filterNot { it.left.isEmpty }, start, onAskAgain)
            }
        }
    }
}

@Composable
private fun Total(count: Int) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        Text(count.toString(), style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
        Text(
            countedText(Res.string.history_meals_one, Res.string.history_meals_other, count),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/** How many of each meal, and [withColors] also which color is which meal in the calendar. */
@Composable
private fun MealTotals(total: MealBalance, withColors: Boolean) {
    val spacing = MaterialTheme.spacing
    val colors = mealColors(MaterialTheme.colorScheme)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Meal.entries.forEach { meal ->
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(spacing.extraSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (withColors) Box(Modifier.size(10.dp).background(colors[meal], CircleShape))
                Text("${mealName(meal)} ${total[meal]}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
