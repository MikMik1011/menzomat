package st.misa.menzomat.history.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedHistory
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.model.UndatedAnswer

/** The scans of saved cards, added while history is on. */
interface HistoryRepository {
    /** Those with at least one scan, the one scanned last first. */
    val students: Flow<List<SavedStudent>>

    /** The scans and what the student entered about them, as one, since a delete changes both. */
    fun history(studentId: Long): Flow<SavedHistory>

    /** Replaces an earlier answer for the same month. Does nothing for a student who is gone. */
    suspend fun answer(studentId: Long, answer: MonthAnswer)

    // Like [answer], each of these replaces what was kept before and does nothing for a student who is gone.

    /** A null [count] goes back to what the app counts. In the same step, [answers] and [undatedAnswers] replace theirs. */
    suspend fun setDayMeal(
        studentId: Long,
        date: LocalDate,
        meal: Meal,
        count: Int?,
        answers: List<MonthAnswer> = emptyList(),
        undatedAnswers: List<UndatedAnswer> = emptyList(),
    )

    /** A null [eaten] goes back to what the app counts. [onLastDay] as in [UndatedAnswer]. */
    suspend fun answerUndated(studentId: Long, days: LocalDateRange, eaten: MealBalance?, onLastDay: MealBalance? = null)

    /** A null [text] deletes the note. */
    suspend fun setNote(studentId: Long, date: LocalDate, meal: Meal, text: String?)

    /** Turning on starts a history for every saved card, from its copy. The only caller of [SettingsRepository.setHistoryOn]. */
    suspend fun setOn(isOn: Boolean)

    /** The card stays saved; while history is on, a new history starts from its copy, with [SavedScan.startsEmpty]. */
    suspend fun deleteHistory(studentId: Long)
}
