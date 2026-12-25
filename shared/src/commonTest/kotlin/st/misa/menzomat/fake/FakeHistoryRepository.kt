package st.misa.menzomat.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.repository.HistoryRepository

/** Like the real one, [setOn] changes [settings]; the histories are only what a test puts in. */
class FakeHistoryRepository(private val settings: SettingsRepository = FakeSettingsRepository()) : HistoryRepository {
    data class History(val student: SavedStudent, val scans: List<SavedScan>, val answers: List<MonthAnswer> = emptyList())

    /** The one scanned last first. */
    val histories = MutableStateFlow<List<History>>(emptyList())

    /** What [setOn] was called with. */
    val switches = mutableListOf<Boolean>()

    override val students: Flow<List<SavedStudent>> = histories.map { all -> all.map { it.student } }

    override fun scans(studentId: Long): Flow<List<SavedScan>> =
        histories.map { all -> all.firstOrNull { it.student.id == studentId }?.scans.orEmpty() }

    override fun answers(studentId: Long): Flow<List<MonthAnswer>> =
        histories.map { all -> all.firstOrNull { it.student.id == studentId }?.answers.orEmpty() }

    override suspend fun answer(studentId: Long, answer: MonthAnswer) = histories.update { all ->
        all.map { history ->
            if (history.student.id != studentId) return@map history
            val others = history.answers.filterNot { it.month == answer.month }
            history.copy(answers = (others + answer).sortedBy { it.month })
        }
    }

    override suspend fun setOn(isOn: Boolean) {
        switches += isOn
        settings.setHistoryOn(isOn)
    }

    override suspend fun deleteHistory(studentId: Long) =
        histories.update { all -> all.filterNot { it.student.id == studentId } }
}
