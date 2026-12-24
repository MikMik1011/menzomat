package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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

private val LABEL_WIDTH = 62.dp
private val MEAL_ROW = 36.dp
private val TOTAL_ROW = 26.dp
/** Less than any of the theme's gaps, since twelve months share the width. */
private val COLUMN_GAP = 2.dp
private val LINE = 1.dp

/** The labels share a narrow column, so that the months keep their room; at large font sizes they shrink to fit it. */
private const val SMALLEST_LABEL_SHARE = 0.4f

/** Kept free on each side of a month's total: without cells around them, two totals would read as one number. */
private val TOTAL_INSET = 1.5.dp

/** Small enough that a month's numbers fit its column at the largest font sizes. */
private val SMALLEST_NUMBER = 4.sp

/**
 * A year as a row for each meal and one for all of them, a column for each month. A cell is darker the closer it is
 * to the busiest month of any meal. A month with meals is one button, which calls [onOpenMonth].
 *
 * Built by columns, so that each month is one thing to tap. The rows have fixed heights to line up with the labels;
 * they grow with the font size, and those of the meals share what a taller table leaves.
 */
@Composable
internal fun YearTable(summary: YearSummary, onOpenMonth: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val totalRow = TOTAL_ROW * scale
        val rowGap = MaterialTheme.spacing.small
        // Measured, since line heights do not grow evenly with the font size.
        val initial = rememberTextMeasurer().measure("M", MaterialTheme.typography.labelSmall).size.height
        val mealRow = with(LocalDensity.current) {
            val rest = rowGap.roundToPx() * 5 + LINE.roundToPx() + totalRow.roundToPx() + initial
            // Whole pixels, rounded down: a table that is a pixel too tall would move what is under its card.
            ((constraints.minHeight - rest) / Meal.entries.size).toDp()
        }
        Rows(summary, mealRow.coerceAtLeast(MEAL_ROW * scale), totalRow, onOpenMonth)
    }
}

@Composable
private fun Rows(summary: YearSummary, mealRow: Dp, totalRow: Dp, onOpenMonth: (YearMonth) -> Unit) {
    val highest = summary.months.maxOf { month -> Meal.entries.maxOf { month[it] } }
    val initials = stringResource(Res.string.history_months).split(" ")
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val rowGap = MaterialTheme.spacing.small
    Row(
        // One line above the totals, across the gaps between the columns, where each column leaves room for it.
        Modifier.fillMaxWidth().drawBehind {
            val y = ((mealRow + rowGap) * Meal.entries.size + LINE / 2).toPx()
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), LINE.toPx())
        },
        horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP),
    ) {
        Labels(summary.total, mealRow, totalRow, Modifier.width(LABEL_WIDTH))
        summary.months.forEachIndexed { index, meals ->
            val month = YearMonth(summary.year, Month.entries[index])
            MonthColumn(month, meals, highest, initials[index], mealRow, totalRow, onOpenMonth, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Labels(total: MealBalance, mealRow: Dp, totalRow: Dp, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        Meal.entries.forEach { meal ->
            Column(
                Modifier.height(mealRow).semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.Center,
            ) {
                ProvideTextStyle(MaterialTheme.typography.labelMedium) {
                    ButtonLabel(mealName(meal), smallestShare = SMALLEST_LABEL_SHARE)
                }
                Text(total[meal].toString(), style = MaterialTheme.typography.titleSmall, maxLines = 1)
            }
        }
        Spacer(Modifier.height(LINE))
        Box(Modifier.height(totalRow), contentAlignment = Alignment.CenterStart) {
            ProvideTextStyle(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)) {
                ButtonLabel(stringResource(Res.string.history_total), smallestShare = SMALLEST_LABEL_SHARE)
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
        // Nothing to say or open, so the month's initial is not read out on its own.
        Modifier.clearAndSetSemantics {}
    }
    val shades = yearShades(MaterialTheme.colorScheme, LocalContrastLevel.current)
    Column(
        modifier.then(button),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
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
                    MonthNumber(count, MaterialTheme.typography.labelSmall.copy(color = shade.content))
                }
            }
        }
        Spacer(Modifier.height(LINE))
        Box(Modifier.height(totalRow), contentAlignment = Alignment.Center) {
            if (meals.total > 0) {
                MonthNumber(
                    meals.total,
                    // The space between the digits is the same at every size, which leaves less for the digits.
                    MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
                    Modifier.padding(horizontal = TOTAL_INSET),
                )
            }
        }
        Text(initial, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A number in a month's narrow column. It shrinks rather than wrap or be cut, which would show another number. */
@Composable
private fun MonthNumber(number: Int, style: TextStyle, modifier: Modifier = Modifier) {
    Text(
        number.toString(),
        modifier = modifier,
        style = style,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = SMALLEST_NUMBER, maxFontSize = style.fontSize),
    )
}
