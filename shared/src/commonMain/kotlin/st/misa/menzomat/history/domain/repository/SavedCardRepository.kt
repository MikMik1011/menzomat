package st.misa.menzomat.history.domain.repository

import kotlinx.coroutines.flow.Flow
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.model.StudentDetails
import st.misa.menzomat.history.domain.model.StudentKey

/** Cards the user chose to keep, each with its latest copy. Works the same with history on or off. */
interface SavedCardRepository {
    /** The one read last first. */
    val cards: Flow<List<SavedStudent>>

    /**
     * The latest copy of the saved card read last, without the national id; opening a saved card is not a read. A copy
     * that is damaged is passed over. Null when there is none.
     */
    val lastRead: Flow<CardDump?>

    fun statusOf(dump: CardDump): Flow<CardStatus>

    /** Saves the card; while history is on, this scan also starts its history. Does nothing for a card that is not eligible. */
    suspend fun save(dump: CardDump)

    suspend fun dismissNotice(cardUid: String)

    /** The latest copy of a saved card, without the national id. Null when there is none, or it cannot be read. */
    suspend fun cardOf(studentId: Long): CardDump?

    /** This card's student is not saved any more; their history stays. */
    suspend fun deleteCard(dump: CardDump)
}

sealed interface CardStatus {
    data object NotEligible : CardStatus
    /** The student can still have a history from when the card was saved; [key] finds it. */
    data class NotSaved(val key: StudentKey, val details: StudentDetails, val isNoticeDismissed: Boolean) : CardStatus
    data class Saved(val studentId: Long) : CardStatus
}
