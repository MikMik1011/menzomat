package st.misa.menzomat.history.domain.repository

import kotlinx.coroutines.flow.Flow
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.SavedStudent

/** The scans of saved cards, added while history is on. */
interface HistoryRepository {
    /** Those with at least one scan, the one scanned last first. */
    val students: Flow<List<SavedStudent>>

    /** In the order they were made. */
    fun scans(studentId: Long): Flow<List<SavedScan>>

    /** What the student said about months of their history, by month. */
    fun answers(studentId: Long): Flow<List<MonthAnswer>>

    /** Replaces an earlier answer for the same month. Does nothing for a student who is gone. */
    suspend fun answer(studentId: Long, answer: MonthAnswer)

    /** Turning on starts a history for every saved card, from its copy. The only caller of [SettingsRepository.setHistoryOn]. */
    suspend fun setOn(isOn: Boolean)

    /** The card stays saved; while history is on, a new history starts from its copy, with [SavedScan.startsEmpty]. */
    suspend fun deleteHistory(studentId: Long)
}
