package st.misa.menzomat.history.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.card.presentation.card.displayName
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.history.domain.meals.MealHistory
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.YearSummary
import st.misa.menzomat.history.domain.meals.mealHistory
import st.misa.menzomat.history.domain.meals.summaryOf
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.model.StudentDetails
import st.misa.menzomat.history.domain.repository.CardStatus
import st.misa.menzomat.history.domain.repository.HistoryRepository
import st.misa.menzomat.history.domain.repository.SavedCardRepository

/** Never collects [CardRepository.scans]: a second collector would start a second NFC read. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val history: HistoryRepository,
    private val savedCards: SavedCardRepository,
    settings: SettingsRepository,
    cards: CardRepository,
    private val profiles: ProfileRegistry,
) : ViewModel(), HistoryActions {

    private val today = MutableStateFlow<LocalDate?>(null)
    private val mode = MutableStateFlow(PeriodMode.Month)
    private val picked = MutableStateFlow(Picked())

    /**
     * Followed all the time, not only while the tab is shown: a card that was replaced and then opened again
     * gets a new turn, so what was picked before it was replaced does not come back.
     */
    private val lastCard: StateFlow<LastCard?> = cards.lastDump
        .distinctUntilChangedBy { it?.readAtEpochMillis }
        .withIndex()
        .map { (turn, dump) -> LastCard(turn, dump) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val selection: Flow<Selection> = combine(
        lastCard.filterNotNull().flatMapLatest { card -> statusOf(card).map { card to it } }.distinctUntilChanged(),
        history.students.distinctUntilChanged(),
        picked,
    ) { (card, status), students, picked ->
        val current = picked.during(card)
        fun student(id: Long?) = students.firstOrNull { it.id == id }
        Selection(
            status = status,
            students = students,
            student = student(current.studentId)
                ?: student((status as? CardStatus.Saved)?.studentId)
                ?: students.firstOrNull(),
            month = current.month,
        )
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(), replay = 1)

    /** Worked out again only when the student or their scans change, not for every month shown. */
    private val meals: Flow<StudentMeals> = selection
        .map { it.student?.run { id to carriesMealsOver() } }
        .distinctUntilChanged()
        .flatMapLatest { student -> student?.let { (id, carriesOver) -> mealsOf(id, carriesOver) } ?: flowOf(StudentMeals()) }

    val uiState: StateFlow<HistoryUiState> = combine(
        selection,
        meals,
        settings.settings.map { it.isHistoryOn }.distinctUntilChanged(),
        today.filterNotNull(),
        mode,
    ) { selection, meals, isOn, today, mode ->
        // The meals of a student just selected come a moment later.
        if (meals.studentId == selection.student?.id) stateOf(selection, meals.history, isOn, today, mode) else null
    }
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HistoryUiState())

    /** Nothing is loaded until the first call. */
    fun onToday(today: LocalDate) {
        this.today.value = today
    }

    override fun onTurnOn() {
        viewModelScope.launch { history.setOn(true) }
    }

    override fun onSaveCard() {
        val dump = lastCard.value?.dump ?: return
        viewModelScope.launch { savedCards.save(dump) }
    }

    override fun onSelectStudent(id: Long) = pick { Picked(it.turn, studentId = id) }

    override fun onDeleteStudent(id: Long) {
        viewModelScope.launch { history.deleteHistory(id) }
    }

    override fun onSelectMode(mode: PeriodMode) {
        this.mode.value = mode
    }

    override fun onEarlier() {
        if (uiState.value.period?.canGoEarlier == true) move(-1)
    }

    override fun onLater() {
        if (uiState.value.period?.canGoLater == true) move(1)
    }

    override fun onOpenMonth(month: YearMonth) {
        pick { it.copy(month = month) }
        mode.value = PeriodMode.Month
    }

    private fun move(by: Int) {
        val today = today.value ?: return
        val summary = uiState.value.period?.summary ?: return
        pick { current ->
            val month = when (summary) {
                is MonthSummary -> summary.month.plus(by, DateTimeUnit.MONTH)
                is YearSummary -> YearMonth(summary.year + by, (current.month ?: today.yearMonth).month)
            }
            current.copy(month = month)
        }
    }

    private fun pick(change: (Picked) -> Picked) {
        val card = lastCard.value ?: return
        picked.value = change(picked.value.during(card))
    }

    private fun statusOf(card: LastCard): Flow<CardStatus?> = card.dump?.let(savedCards::statusOf) ?: flowOf(null)

    private fun mealsOf(studentId: Long, carriesOver: Boolean): Flow<StudentMeals> = history.scans(studentId)
        .distinctUntilChanged()
        .withIndex()
        // When a history is deleted, its scans can be gone a moment before its student.
        .filter { (index, scans) -> index == 0 || scans.isNotEmpty() }
        .map { (_, scans) -> StudentMeals(studentId, mealHistory(scans, carriesOver)) }

    private fun stateOf(
        selection: Selection,
        history: MealHistory?,
        isOn: Boolean,
        today: LocalDate,
        mode: PeriodMode,
    ) = HistoryUiState(
        isLoaded = true,
        isOn = isOn,
        unsavedCard = (selection.status as? CardStatus.NotSaved)?.takeIf { isOn }?.let { UnsavedCard(it.details.name()) },
        students = selection.students.map { it.toOption() },
        selected = selection.student?.takeIf { history != null }?.toOption(),
        period = history?.shown(selection.month, today.yearMonth, mode),
    )

    private fun MealHistory.shown(picked: YearMonth?, current: YearMonth, mode: PeriodMode): ShownPeriod {
        // The phone's clock can be behind the first scan.
        val first = minOf(firstDay.yearMonth, current)
        val month = (picked ?: current).coerceIn(first, current)
        val hasMealsEver = records.isNotEmpty()
        return when (mode) {
            PeriodMode.Month -> ShownPeriod(summaryOf(month), month > first, month < current, hasMealsEver)
            PeriodMode.Year -> ShownPeriod(
                summary = summaryOf(month.year),
                canGoEarlier = month.year > first.year,
                canGoLater = month.year < current.year,
                hasMealsEver = hasMealsEver,
            )
        }
    }

    private fun SavedStudent.toOption() =
        StudentOption(id, details.name(), key.index, city = profiles.byId(key.profileId)?.displayName.orEmpty())

    private fun SavedStudent.carriesMealsOver() = profiles.byId(key.profileId)?.carriesMealsOver ?: false

    private fun StudentDetails.name(): String? = displayName(firstName, lastName)

    /** The last card read and how many came before it. */
    private data class LastCard(val turn: Int, val dump: CardDump?)

    /** What the user picked while the card of that [turn] was the last one. */
    private data class Picked(val turn: Int = 0, val studentId: Long? = null, val month: YearMonth? = null) {
        fun during(card: LastCard) = if (turn == card.turn) this else Picked(card.turn)
    }

    private data class Selection(
        val status: CardStatus?,
        val students: List<SavedStudent>,
        val student: SavedStudent?,
        val month: YearMonth?,
    )

    private data class StudentMeals(val studentId: Long? = null, val history: MealHistory? = null)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
