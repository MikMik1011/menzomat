package st.misa.menzomat.card.presentation.card.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.cash_label
import st.misa.menzomat.shared.resources.cash_value
import st.misa.menzomat.shared.resources.meals_breakfast
import st.misa.menzomat.shared.resources.meals_dinner
import st.misa.menzomat.shared.resources.meals_left_to_buy
import st.misa.menzomat.shared.resources.meals_line
import st.misa.menzomat.shared.resources.meals_lunch
import st.misa.menzomat.shared.resources.meals_next_month
import st.misa.menzomat.ui.components.MealCounter
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.brand
import st.misa.menzomat.ui.theme.spacing

@Composable
internal fun MealsHero(card: StudentCard) {
    val meals = card.meals
    if (meals == null && card.cashBalanceRsd == null) return
    val dates = LocalPlatformServices.current.dateFormatter
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer),
    ) {
        Column(Modifier.padding(spacing.large), verticalArrangement = Arrangement.spacedBy(spacing.medium)) {
            val month = card.balanceMonth
            val cash = card.cashBalanceRsd
            if (month != null || cash != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (month != null) {
                        Text(
                            dates.monthAndYear(month),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    cash?.let { CashPill(it) }
                }
            }
            if (meals != null) {
                Row(Modifier.fillMaxWidth()) {
                    MealCounter(stringResource(Res.string.meals_breakfast), meals.breakfast, Modifier.weight(1f), colors.onPrimaryContainer)
                    MealCounter(stringResource(Res.string.meals_lunch), meals.lunch, Modifier.weight(1f), colors.onPrimaryContainer)
                    MealCounter(stringResource(Res.string.meals_dinner), meals.dinner, Modifier.weight(1f), colors.onPrimaryContainer)
                }
            }
            card.mealsLeftToBuy?.let {
                MealRow(Icons.Rounded.AddShoppingCart, stringResource(Res.string.meals_left_to_buy, it.summary()), it)
            }
            card.nextMonthMeals?.takeIf { !it.isEmpty }?.let {
                MealRow(Icons.Rounded.CalendarMonth, stringResource(Res.string.meals_next_month, it.summary()), it)
            }
        }
    }
}

/** The cash balance in the brand Khaki, the same in every theme. Cash is a balance, so it has no month. */
@Composable
private fun CashPill(rsd: Int) {
    val spacing = MaterialTheme.spacing
    val value = stringResource(Res.string.cash_value, rsd)
    val description = "${stringResource(Res.string.cash_label)}: $value"
    Surface(
        shape = CircleShape,
        color = MaterialTheme.brand.highlight,
        contentColor = MaterialTheme.brand.onHighlight,
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.small, top = spacing.extraSmall, end = spacing.small + spacing.extraSmall, bottom = spacing.extraSmall),
            horizontalArrangement = Arrangement.spacedBy(spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(value, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Three numbers under the three counters, marked by an icon at the start instead of a sentence.
 * Screen readers get the sentence through [description].
 */
@Composable
private fun MealRow(icon: ImageVector, description: String, meals: MealBalance) {
    Box(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.CenterStart,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf(meals.breakfast, meals.lunch, meals.dinner).forEach {
                Text(
                    it.toString(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun MealBalance.summary(): String = stringResource(Res.string.meals_line, breakfast, lunch, dinner)
