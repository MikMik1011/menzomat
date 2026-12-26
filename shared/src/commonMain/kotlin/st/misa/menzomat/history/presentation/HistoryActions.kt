package st.misa.menzomat.history.presentation

import androidx.compose.runtime.Stable
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.MealBalance

@Stable
interface HistoryActions {
    fun onTurnOn()
    /** Only while the card with [cardUid], the one the question was about, is still the last one read. */
    fun onSaveCard(cardUid: String)
    fun onSelectStudent(id: Long)
    fun onDeleteStudent(id: Long)
    fun onSelectMode(mode: PeriodMode)
    fun onEarlier()
    fun onLater()
    fun onOpenMonth(month: YearMonth)
    /** [eaten] is null when the notice is closed without an answer. */
    fun onAnswerMonth(studentId: Long, month: YearMonth, eaten: MealBalance?)
}

/** For previews and tests. */
object NoHistoryActions : HistoryActions {
    override fun onTurnOn() = Unit
    override fun onSaveCard(cardUid: String) = Unit
    override fun onSelectStudent(id: Long) = Unit
    override fun onDeleteStudent(id: Long) = Unit
    override fun onSelectMode(mode: PeriodMode) = Unit
    override fun onEarlier() = Unit
    override fun onLater() = Unit
    override fun onOpenMonth(month: YearMonth) = Unit
    override fun onAnswerMonth(studentId: Long, month: YearMonth, eaten: MealBalance?) = Unit
}
