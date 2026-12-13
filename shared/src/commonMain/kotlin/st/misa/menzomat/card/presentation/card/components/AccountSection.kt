package st.misa.menzomat.card.presentation.card.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.Transaction
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.last_transaction_label
import st.misa.menzomat.shared.resources.meal_times
import st.misa.menzomat.shared.resources.meals_breakfast
import st.misa.menzomat.shared.resources.meals_dinner
import st.misa.menzomat.shared.resources.meals_lunch
import st.misa.menzomat.shared.resources.transaction_purchase
import st.misa.menzomat.shared.resources.transaction_with_date
import st.misa.menzomat.ui.components.InfoCard
import st.misa.menzomat.ui.components.InfoRow
import st.misa.menzomat.ui.platform.LocalPlatformServices

@Composable
internal fun AccountSection(card: StudentCard) {
    val menzaXp = card.extras.firstOrNull { it.key == MENZA_XP_KEY }
    val lastTransaction = card.lastTransaction
    if (menzaXp == null && lastTransaction == null) return
    InfoCard {
        if (menzaXp != null) ExtraRow(menzaXp)
        if (lastTransaction != null) LastTransactionRow(lastTransaction)
    }
}

@Composable
private fun LastTransactionRow(transaction: Transaction) {
    val dates = LocalPlatformServices.current.dateFormatter
    val mealsEaten = buildList {
        if (transaction.mealsEaten.breakfast > 0) add(stringResource(Res.string.meal_times, stringResource(Res.string.meals_breakfast), transaction.mealsEaten.breakfast))
        if (transaction.mealsEaten.lunch > 0) add(stringResource(Res.string.meal_times, stringResource(Res.string.meals_lunch), transaction.mealsEaten.lunch))
        if (transaction.mealsEaten.dinner > 0) add(stringResource(Res.string.meal_times, stringResource(Res.string.meals_dinner), transaction.mealsEaten.dinner))
    }.joinToString(", ").ifEmpty { stringResource(Res.string.transaction_purchase) }
    val value = transaction.date?.let { stringResource(Res.string.transaction_with_date, dates.mediumDate(it), mealsEaten) } ?: mealsEaten
    InfoRow(label = stringResource(Res.string.last_transaction_label), value = value, icon = Icons.AutoMirrored.Rounded.ReceiptLong)
}
