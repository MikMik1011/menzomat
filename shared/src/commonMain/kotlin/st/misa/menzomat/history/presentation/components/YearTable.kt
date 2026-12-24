package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.card.presentation.mealName
import st.misa.menzomat.card.presentation.mealsText
import st.misa.menzomat.history.domain.meals.YearSummary
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_description
import st.misa.menzomat.shared.resources.history_months
import st.misa.menzomat.shared.resources.history_total
import st.misa.menzomat.ui.components.ButtonLabel
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.LocalContrastLevel
import st.misa.menzomat.ui.theme.spacing
import st.misa.menzomat.ui.theme.yearShadeIndex
import st.misa.menzomat.ui.theme.yearShades

/** Half a year next to each other: with all twelve, a month is half as wide as a finger needs. */
private const val MONTHS_IN_A_ROW = 6

private val LABEL_WIDTH = 56.dp
private val NAME_ROW = 16.dp
private val MEAL_ROW = 28.dp
private val TOTAL_ROW = 26.dp
/** Less than any of the theme's gaps, which leaves the months as wide as they can be. */
private val COLUMN_GAP = 2.dp
private val LINE = 1.dp

/** The labels share a narrow column, so that the months keep their room; at large font sizes they shrink to fit it. */
private const val SMALLEST_LABEL_SHARE = 0.4f

/** Kept free on each side of a month's total: without cells around them, two totals would read as one number. */
private val TOTAL_INSET = 1.5.dp

/** Kept free on each side of a month's name, so that in large text the names do not run into each other. */
private val NAME_INSET = 3.dp

/** Small enough that a month's name and numbers fit its column at the largest font sizes. */
private val SMALLEST_TEXT = 4.sp

/**
 * A year as two halves under each other, without one that has no meals. Each has a row for each meal and one for all of
 * them, and a column for each month. A cell is darker the closer it is to the busiest month of any meal. A month with
 * meals is one button, which calls [onOpenMonth].
 */
@Composable
internal fun YearTable(summary: YearSummary, onOpenMonth: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    val highest = summary.months.maxOf { month -> Meal.entries.maxOf { month[it] } }
    val months = summary.months.mapIndexed { index, meals -> YearMonth(summary.year, Month.entries[index]) to meals }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
        months.chunked(MONTHS_IN_A_ROW).forEach { half ->
            if (half.any { (_, meals) -> meals.total > 0 }) MonthsInARow(half, highest, onOpenMonth)
        }
    }
}

/**
 * Built by columns, so that each month is one thing to tap. The rows have fixed heights to line up with the labels;
 * they grow with the font size.
 */
@Composable
private fun MonthsInARow(months: List<Pair<YearMonth, MealBalance>>, highest: Int, onOpenMonth: (YearMonth) -> Unit) {
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val nameRow = NAME_ROW * scale
    val mealRow = MEAL_ROW * scale
    val totalRow = TOTAL_ROW * scale
    val names = stringResource(Res.string.history_months).split(" ")
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val rowGap = MaterialTheme.spacing.small
    Row(
        // One line above the totals, across the gaps between the columns, where each column leaves room for it.
        Modifier.fillMaxWidth().drawBehind {
            val y = (nameRow + rowGap + (mealRow + rowGap) * Meal.entries.size + LINE / 2).toPx()
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), LINE.toPx())
        },
        horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP),
    ) {
        Labels(nameRow, mealRow, totalRow, Modifier.width(LABEL_WIDTH))
        months.forEach { (month, meals) ->
            MonthColumn(month, meals, highest, names[month.month.ordinal], nameRow, mealRow, totalRow, onOpenMonth, Modifier.weight(1f))
        }
    }
}

/** Not read out: every month says its meals itself. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Labels(nameRow: Dp, mealRow: Dp, totalRow: Dp, modifier: Modifier) {
    Column(modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        Spacer(Modifier.height(nameRow))
        Meal.entries.forEach { meal ->
            Box(Modifier.height(mealRow), contentAlignment = Alignment.CenterStart) {
                ProvideTextStyle(MaterialTheme.typography.labelMedium) {
                    ButtonLabel(mealName(meal), smallestShare = SMALLEST_LABEL_SHARE)
                }
            }
        }
        Spacer(Modifier.height(LINE))
        Box(Modifier.height(totalRow), contentAlignment = Alignment.CenterStart) {
            ProvideTextStyle(MaterialTheme.typography.labelMediumEmphasized) {
                ButtonLabel(stringResource(Res.string.history_total), smallestShare = SMALLEST_LABEL_SHARE)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonthColumn(
    month: YearMonth,
    meals: MealBalance,
    highest: Int,
    name: String,
    nameRow: Dp,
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
        // Nothing to say or open, so the month's name is not read out on its own.
        Modifier.clearAndSetSemantics {}
    }
    val shades = yearShades(MaterialTheme.colorScheme, LocalContrastLevel.current)
    Column(
        modifier.then(button),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Above the meals, as the days of the week are above the days, or it would seem to belong to the half under it.
        Box(Modifier.height(nameRow), contentAlignment = Alignment.Center) {
            MonthText(
                name,
                MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                Modifier.padding(horizontal = NAME_INSET),
            )
        }
        Meal.entries.forEach { meal ->
            val count = meals[meal]
            val cell = Modifier.fillMaxWidth().height(mealRow)
            if (count == 0) {
                Box(cell)
            } else {
                val shade = shades[yearShadeIndex(count, highest)]
                Box(cell.background(shade.container, MaterialTheme.shapes.extraSmall), contentAlignment = Alignment.Center) {
                    MonthText(count.toString(), MaterialTheme.typography.labelSmall.copy(color = shade.content))
                }
            }
        }
        Spacer(Modifier.height(LINE))
        Box(Modifier.height(totalRow), contentAlignment = Alignment.Center) {
            if (meals.total > 0) {
                MonthText(
                    meals.total.toString(),
                    // The space between the digits is the same at every size, which leaves less for the digits.
                    MaterialTheme.typography.labelMediumEmphasized.copy(letterSpacing = 0.sp),
                    Modifier.padding(horizontal = TOTAL_INSET),
                )
            }
        }
    }
}

/** A name or a number in a month's narrow column. It shrinks rather than wrap or be cut, which would show another number. */
@Composable
private fun MonthText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = style,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = SMALLEST_TEXT, maxFontSize = style.fontSize),
    )
}
