package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.history.domain.meals.YearSummary
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_description
import st.misa.menzomat.shared.resources.history_months
import st.misa.menzomat.shared.resources.history_total
import st.misa.menzomat.ui.components.ButtonLabel
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.yearShadeIndex
import st.misa.menzomat.ui.theme.yearShades

private val LABEL_WIDTH = 62.dp
private val MEAL_ROW = 36.dp
private val TOTAL_ROW = 26.dp
private val COLUMN_GAP = 2.dp
private val ROW_GAP = 8.dp

/**
 * A year as a row for each meal and one for all of them, a column for each month. A cell is darker the closer it is
 * to the busiest month of any meal. A month with meals is one button, which calls [onOpenMonth].
 *
 * Built by columns, so that each month is one thing to tap. The rows have fixed heights to line up with the labels;
 * they grow with the font size.
 */
@Composable
internal fun YearTable(summary: YearSummary, onOpenMonth: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val mealRow = MEAL_ROW * scale
    val totalRow = TOTAL_ROW * scale
    val highest = summary.months.maxOf { month -> Meal.entries.maxOf { month[it] } }
    val initials = stringResource(Res.string.history_months).split(" ")
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP)) {
        Labels(summary.total, mealRow, totalRow, Modifier.width(LABEL_WIDTH))
        summary.months.forEachIndexed { index, meals ->
            val month = YearMonth(summary.year, Month.entries[index])
            MonthColumn(month, meals, highest, initials[index], mealRow, totalRow, onOpenMonth, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Labels(total: MealBalance, mealRow: Dp, totalRow: Dp, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        Meal.entries.forEach { meal ->
            Column(Modifier.height(mealRow), verticalArrangement = Arrangement.Center) {
                ProvideTextStyle(MaterialTheme.typography.labelMedium) { ButtonLabel(mealName(meal)) }
                Text(total[meal].toString(), style = MaterialTheme.typography.titleSmall, maxLines = 1)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.height(totalRow), contentAlignment = Alignment.CenterStart) {
            ProvideTextStyle(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)) {
                ButtonLabel(stringResource(Res.string.history_total))
            }
        }
    }
}

@Composable
private fun MonthColumn(
    month: YearMonth,
    meals: MealBalance,
    highest: Int,
    initial: String,
    mealRow: Dp,
    totalRow: Dp,
    onOpenMonth: (YearMonth) -> Unit,
    modifier: Modifier,
) {
    val button = if (meals.total > 0) {
        val words = stringResource(
            Res.string.history_description,
            LocalPlatformServices.current.dateFormatter.monthAndYear(month),
            mealsText(meals),
        )
        Modifier
            .clickable { onOpenMonth(month) }
            .clearAndSetSemantics {
                contentDescription = words
                role = Role.Button
                onClick {
                    onOpenMonth(month)
                    true
                }
            }
    } else {
        Modifier
    }
    val shades = yearShades(MaterialTheme.colorScheme)
    Column(
        modifier.then(button),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Meal.entries.forEach { meal ->
            val count = meals[meal]
            val cell = Modifier.fillMaxWidth().height(mealRow)
            if (count == 0) {
                Box(cell)
            } else {
                val shade = shades[yearShadeIndex(count, highest)]
                Box(cell.background(shade.container, MaterialTheme.shapes.extraSmall), contentAlignment = Alignment.Center) {
                    ProvideTextStyle(MaterialTheme.typography.labelSmall.copy(color = shade.content)) { ButtonLabel(count.toString()) }
                }
            }
        }
        // The same line as under the labels, broken only by the gaps between the columns.
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.height(totalRow), contentAlignment = Alignment.Center) {
            if (meals.total > 0) {
                ProvideTextStyle(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)) {
                    ButtonLabel(meals.total.toString())
                }
            }
        }
        Text(initial, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
