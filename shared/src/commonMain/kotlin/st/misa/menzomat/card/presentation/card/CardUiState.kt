package st.misa.menzomat.card.presentation.card

import st.misa.menzomat.card.domain.model.CardReadError
import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.profile.CardProfile
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.history.presentation.StudentOption
import st.misa.menzomat.ui.platform.TextAttachment

data class ProfileInfo(val id: String, val name: String, val shortName: String)

internal fun CardProfile.toInfo() = ProfileInfo(id, displayName, shortName)

data class ProfileCandidate(val profile: ProfileInfo, val score: Int)

sealed interface CardContent {
    /** The card on screen as read; null when there is none. */
    val dump: CardDump?

    data object Empty : CardContent {
        override val dump: CardDump? = null
    }

    data class Decoded(
        val card: StudentCard,
        override val dump: CardDump,
        val profile: ProfileInfo,
        val isAuto: Boolean,
        /** The user forced a profile this card does not look like. */
        val isLowConfidence: Boolean,
        val candidates: List<ProfileCandidate>,
        /** A profile that fits this card better than the one in use; null when the best one is in use or the user declined. */
        val betterMatch: ProfileCandidate? = null,
        /** Whether this card's meals still count through the month after their own. */
        val carriesMealsOver: Boolean = false,
        /** The day of the month from which this card can hold next month's meals; null when unknown. */
        val nextMonthOnSaleFrom: Int? = null,
    ) : CardContent {
        /**
         * The card's faculty when the app has no name for it. Null under a forced profile that another one beats:
         * the number then belongs to a different list, so it says nothing about a missing name.
         */
        val unknownFaculty: Faculty?
            get() = card.institution?.faculty?.takeIf { it.key == null && candidates.firstOrNull()?.profile?.id == profile.id }
    }

    data class Unrecognized(
        override val dump: CardDump,
        val candidates: List<ProfileCandidate>,
    ) : CardContent
}

/** How the card on screen can be saved: [Icon] is the one in the top bar, left once its notice was closed. */
enum class SaveOffer { None, Notice, Icon }

/** What the name on the card screen offers. [options] is empty when there is no other card to go to. */
data class CardChoices(val options: List<StudentOption> = emptyList(), val shownId: Long? = null)

data class CardUiState(
    val isLoaded: Boolean = false,
    val nfcStatus: NfcStatus = NfcStatus.Ready,
    val isReading: Boolean = false,
    val error: CardReadError? = null,
    val selection: ProfileSelection = ProfileSelection.Auto,
    val content: CardContent = CardContent.Empty,
    val saveOffer: SaveOffer = SaveOffer.None,
    /** Saving a card also counts its meals, so the notice says so. */
    val isHistoryOn: Boolean = false,
    val cardChoices: CardChoices = CardChoices(),
)

sealed interface CardEffect {
    data object OpenNfcSettings : CardEffect
    data class ShareText(val text: String) : CardEffect
    data class CopyText(val text: String) : CardEffect
    data class SaveText(val fileName: String, val text: String) : CardEffect
    data class ReportUnknownFaculty(val profile: ProfileInfo, val facultyId: Int, val attachment: TextAttachment) : CardEffect
}
