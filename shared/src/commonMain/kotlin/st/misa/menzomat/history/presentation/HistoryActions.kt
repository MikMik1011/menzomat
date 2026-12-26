package st.misa.menzomat.history.presentation

import androidx.compose.runtime.Stable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.UndatedLine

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
    /** [day] had [count] of [meal]. */
    fun onSetMeals(studentId: Long, day: CalendarDay, meal: Meal, count: Int)
    fun onNote(studentId: Long, date: LocalDate, meal: Meal, text: String)
    /** [left] meals of [line] have no day. */
    fun onAnswerUndated(studentId: Long, line: UndatedLine, left: MealBalance)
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
    override fun onSetMeals(studentId: Long, day: CalendarDay, meal: Meal, count: Int) = Unit
    override fun onNote(studentId: Long, date: LocalDate, meal: Meal, text: String) = Unit
    override fun onAnswerUndated(studentId: Long, line: UndatedLine, left: MealBalance) = Unit
}
