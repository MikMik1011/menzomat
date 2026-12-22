package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.Transaction
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.extra_transaction_counter
import st.misa.menzomat.shared.resources.last_transaction_label
import st.misa.menzomat.shared.resources.meal_times
import st.misa.menzomat.shared.resources.meals_breakfast
import st.misa.menzomat.shared.resources.meals_dinner
import st.misa.menzomat.shared.resources.meals_lunch
import st.misa.menzomat.shared.resources.transaction_purchase
import st.misa.menzomat.ui.components.InfoCard
import st.misa.menzomat.ui.components.InfoRow
import st.misa.menzomat.ui.platform.LocalPlatformServices

@Composable
internal fun AccountSection(card: StudentCard) {
    val counter = card.transactionCounter
    val lastTransaction = card.lastTransaction
    if (counter == null && lastTransaction == null) return
    InfoCard {
        if (counter != null) {
            InfoRow(stringResource(Res.string.extra_transaction_counter), counter.toString(), icon = Icons.Rounded.EmojiEvents)
        }
        if (lastTransaction != null) LastTransactionRow(lastTransaction)
    }
}

@Composable
private fun LastTransactionRow(transaction: Transaction) {
    val dates = LocalPlatformServices.current.dateFormatter
    val eaten = transaction.mealsEaten
    val meals = buildList {
        if (eaten.breakfast > 0) add(stringResource(Res.string.meal_times, stringResource(Res.string.meals_breakfast), eaten.breakfast))
        if (eaten.lunch > 0) add(stringResource(Res.string.meal_times, stringResource(Res.string.meals_lunch), eaten.lunch))
        if (eaten.dinner > 0) add(stringResource(Res.string.meal_times, stringResource(Res.string.meals_dinner), eaten.dinner))
    }.joinToString(" · ").ifEmpty { stringResource(Res.string.transaction_purchase) }
    val label = stringResource(Res.string.last_transaction_label)
    val icon = Icons.AutoMirrored.Rounded.ReceiptLong
    when (val date = transaction.date) {
        null -> InfoRow(label = label, value = meals, icon = icon)
        else -> InfoRow(label = label, value = dates.mediumDate(date), icon = icon, supporting = { Text(meals) })
    }
}
