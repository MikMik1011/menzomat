package st.misa.menzomat.history.presentation

import androidx.compose.runtime.Stable
import kotlinx.datetime.YearMonth

@Stable
interface HistoryActions {
    fun onTurnOn()
    fun onSaveCard()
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
    override fun onSaveCard() = Unit
    override fun onSelectStudent(id: Long) = Unit
    override fun onDeleteStudent(id: Long) = Unit
    override fun onSelectMode(mode: PeriodMode) = Unit
    override fun onEarlier() = Unit
    override fun onLater() = Unit
    override fun onOpenMonth(month: YearMonth) = Unit
}
