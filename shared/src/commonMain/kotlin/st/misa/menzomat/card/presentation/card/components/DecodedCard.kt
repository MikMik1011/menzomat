package st.misa.menzomat.card.presentation.card.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import st.misa.menzomat.card.domain.model.asOf
import st.misa.menzomat.card.domain.model.mealsToday
import st.misa.menzomat.card.domain.model.nextMonthMeals
import st.misa.menzomat.card.presentation.card.CardActions
import st.misa.menzomat.card.presentation.card.CardContent
import st.misa.menzomat.card.presentation.card.CardUiState
import st.misa.menzomat.card.presentation.card.SaveOffer
import st.misa.menzomat.card.presentation.card.scanTime
import st.misa.menzomat.card.presentation.profileName
import st.misa.menzomat.history.presentation.SaveCardNotice
import st.misa.menzomat.ui.components.PairRow
import st.misa.menzomat.ui.platform.rememberToday
import st.misa.menzomat.ui.theme.spacing

@Composable
internal fun DecodedCard(content: CardContent.Decoded, state: CardUiState, actions: CardActions, isWide: Boolean) {
    val spacing = MaterialTheme.spacing
    val (today, zone) = rememberToday()
    val card = remember(content.card, today) { content.card.copy(validity = content.card.validity?.asOf(today)) }
    val meals = mealsToday(card, content.carriesMealsOver, today)
    val nextMonth = nextMonthMeals(card, meals, content.nextMonthOnSaleFrom, today)
    val scanTime = remember(content.dump, today, zone) { scanTime(content.dump.readAtEpochMillis, today, zone) }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.medium)) {
        HolderHeader(card, state.cardChoices, actions::onOpenSavedCard)
        if (content.unknownFaculty != null) UnknownFacultyNotice(actions::onReportUnknownFaculty)
        if (state.saveOffer == SaveOffer.Notice) {
            val uid = content.dump.uid
            SaveCardNotice(
                withMeals = state.isHistoryOn,
                onSave = { actions.onSaveCard(uid) },
                onDismiss = { actions.onDismissSaveNotice(uid) },
            )
        }
        ExpiryBanner(card.validity, today)
        meals?.let { MealsNotice(it) }
        if (isWide) {
            if (content.isLowConfidence) LowConfidenceNote(profileName(content.profile.id, content.profile.name))
            PairRow(spacing.medium) {
                MealsHero(card, meals, nextMonth, scanTime)
                DetailsSection(card)
            }
            PairRow(spacing.medium) {
                AccountSection(card)
                ExtrasSection(card)
            }
        } else {
            MealsHero(card, meals, nextMonth, scanTime)
            AccountSection(card)
            if (content.isLowConfidence) LowConfidenceNote(profileName(content.profile.id, content.profile.name))
            DetailsSection(card)
            ExtrasSection(card)
        }
        WarningsSection(card)
        RawSection(content.dump, actions, initiallyExpanded = false)
    }
}
