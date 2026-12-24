package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.card.presentation.mealName
import st.misa.menzomat.history.domain.meals.MealRecord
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
 * The meals of a month or a year: how many, and its calendar or table, which fills the card up to [minHeight]. An empty
 * period says so, and one of a student without any meal yet asks for the scans.
 */
@Composable
internal fun PeriodCard(
    summary: PeriodSummary,
    hasMealsEver: Boolean,
    today: LocalDate,
    minHeight: Dp,
    onOpenMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        if (summary.isEmpty) {
            Box(Modifier.fillMaxWidth().heightIn(min = minHeight).padding(spacing.medium), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(if (hasMealsEver) Res.string.history_no_meals else Res.string.history_scan_every_meal),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = spacing.medium),
                )
            }
        } else {
            FilledColumn(Modifier.heightIn(min = minHeight)) {
                when (summary) {
                    is MonthSummary -> {
                        MonthTotals(summary.total)
                        MonthCalendar(summary, today, Modifier.layoutId(Filling))
                        if (summary.undated.isNotEmpty()) UndatedMeals(summary.undated)
                    }
                    is YearSummary -> {
                        Total(summary.total.total)
                        YearTable(summary, onOpenMonth, Modifier.layoutId(Filling))
                    }
                }
            }
        }
    }
}

/**
 * Gives [content] the height for its [PeriodCard]s: that of a month of six weeks, or of [month] where it needs more, as
 * with undated meals. So the month and the year are equally tall, and what is under them stays where it is. The height
 * depends on the width and the font size, so stand-ins for the two months are measured, and never placed.
 */
@Composable
internal fun WithPeriodCardHeight(month: MonthSummary, content: @Composable (height: Dp) -> Unit) {
    SubcomposeLayout { constraints ->
        val templates = subcompose("templates") {
            MonthTemplate(month.total, FULL_MONTH, undated = emptyList())
            if (!month.isEmpty) MonthTemplate(month.total, mostDots(month), month.undated)
        }
        val height = templates.maxOf { it.measure(Constraints(maxWidth = constraints.maxWidth)).height }
        val placeables = subcompose("content") { content(height.toDp()) }.map { it.measure(constraints) }
        layout(placeables.maxOf { it.width }, placeables.maxOf { it.height }) { placeables.forEach { it.place(0, 0) } }
    }
}

/** Six weeks, the most a month can have, with a row of dots in each. */
private val FULL_MONTH = List(6) { 1 }

@Composable
private fun MonthTemplate(total: MealBalance, dots: List<Int>, undated: List<MealRecord>) {
    FilledColumn(Modifier.clearAndSetSemantics {}) {
        MonthTotals(total)
        MonthCalendarTemplate(dots)
        if (undated.isNotEmpty()) UndatedMeals(undated)
    }
}

/** Marks the child of a [FilledColumn] that takes the height the others leave. */
private object Filling

/** What is in a card, under each other. A column's weight would also make a child lower than it needs. */
@Composable
private fun FilledColumn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val spacing = MaterialTheme.spacing
    Layout(content, modifier.fillMaxWidth().padding(spacing.medium)) { measurables, constraints ->
        val gap = spacing.medium.roundToPx()
        val loose = constraints.copy(minHeight = 0)
        val others = measurables.filter { it.layoutId != Filling }.associateWith { it.measure(loose) }
        val left = constraints.minHeight - others.values.sumOf { it.height } - gap * (measurables.size - 1)
        val placeables = measurables.map { others[it] ?: it.measure(loose.copy(minHeight = left.coerceAtLeast(0))) }
        layout(constraints.maxWidth, placeables.sumOf { it.height } + gap * (placeables.size - 1)) {
            var y = 0
            placeables.forEach {
                it.placeRelative(0, y)
                y += it.height + gap
            }
        }
    }
}

@Composable
private fun MonthTotals(total: MealBalance) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        Total(total.total)
        Legend(total)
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

/** Which color is which meal in the calendar, each with its total. */
@Composable
private fun Legend(total: MealBalance) {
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
                Box(Modifier.size(10.dp).background(colors[meal], CircleShape))
                Text("${mealName(meal)} ${total[meal]}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
