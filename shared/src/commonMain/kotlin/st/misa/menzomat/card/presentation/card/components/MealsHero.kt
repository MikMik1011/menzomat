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
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.MealsToday
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.mealsLeftToBuy
import st.misa.menzomat.card.presentation.card.ScanTime
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.cash_label
import st.misa.menzomat.shared.resources.cash_value
import st.misa.menzomat.shared.resources.meals_breakfast
import st.misa.menzomat.shared.resources.meals_dinner
import st.misa.menzomat.shared.resources.meals_left_to_buy
import st.misa.menzomat.shared.resources.meals_line
import st.misa.menzomat.shared.resources.meals_lunch
import st.misa.menzomat.shared.resources.meals_next_month
import st.misa.menzomat.shared.resources.scanned_earlier
import st.misa.menzomat.shared.resources.scanned_today
import st.misa.menzomat.shared.resources.scanned_yesterday
import st.misa.menzomat.ui.components.HeroSurface
import st.misa.menzomat.ui.components.MealCounter
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.brand
import st.misa.menzomat.ui.theme.mutedOnPrimaryContainer
import st.misa.menzomat.ui.theme.spacing

@Composable
internal fun MealsHero(card: StudentCard, mealsToday: MealsToday?, nextMonth: MealBalance?, scanTime: ScanTime) {
    if (mealsToday == null && card.cashBalanceRsd == null) return
    val dates = LocalPlatformServices.current.dateFormatter
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.colorScheme
    HeroSurface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer, padding = spacing.large) {
        // The month the meals count for: this one once they carried over or were bought ahead for it.
        val balanceMonth = mealsToday?.month ?: card.balanceMonth
        val cashRsd = card.cashBalanceRsd
        if (balanceMonth != null || cashRsd != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (balanceMonth != null) {
                    Text(
                        dates.monthAndYear(balanceMonth),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                cashRsd?.let { CashPill(it) }
            }
        }
        if (mealsToday != null) {
            val meals = mealsToday.meals
            val countColor = if (mealsToday is MealsToday.Expired) mutedOnPrimaryContainer(colors) else colors.onPrimaryContainer
            // The gap keeps two wide numbers from reading as one; the rows under them have the same.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
                MealCounter(stringResource(Res.string.meals_breakfast), meals.breakfast, Modifier.weight(1f), countColor)
                MealCounter(stringResource(Res.string.meals_lunch), meals.lunch, Modifier.weight(1f), countColor)
                MealCounter(stringResource(Res.string.meals_dinner), meals.dinner, Modifier.weight(1f), countColor)
            }
        }
        mealsLeftToBuy(card, mealsToday)?.let {
            MealRow(Icons.Rounded.AddShoppingCart, stringResource(Res.string.meals_left_to_buy, it.summary()), it)
        }
        nextMonth?.let {
            MealRow(Icons.Rounded.CalendarMonth, stringResource(Res.string.meals_next_month, it.summary()), it)
        }
        ScanTimeLine(scanTime)
    }
}

/** How fresh everything above it is. Small, so the counts stay the main thing; its icon is in line with theirs. */
@Composable
private fun ScanTimeLine(scanTime: ScanTime) {
    val dates = LocalPlatformServices.current.dateFormatter
    var time by remember(dates, scanTime) { mutableStateOf(dates.time(scanTime.time)) }
    // The phone's 12 or 24 hour setting can change while the app is in the background.
    LifecycleResumeEffect(dates, scanTime) {
        time = dates.time(scanTime.time)
        onPauseOrDispose {}
    }
    val text = when (scanTime) {
        is ScanTime.Today -> stringResource(Res.string.scanned_today, time)
        is ScanTime.Yesterday -> stringResource(Res.string.scanned_yesterday, time)
        is ScanTime.Earlier -> stringResource(Res.string.scanned_earlier, dates.mediumDate(scanTime.date), time)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Nfc, contentDescription = null, modifier = Modifier.size(RowIconSize))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

private val RowIconSize = 20.dp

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
        Icon(icon, contentDescription = null, modifier = Modifier.size(RowIconSize))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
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
