package st.misa.menzomat.history.presentation

import androidx.compose.runtime.Stable
import kotlinx.datetime.YearMonth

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
}
