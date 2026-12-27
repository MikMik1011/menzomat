package st.misa.menzomat.history.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.profile.CardProfile
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.card.presentation.card.displayName
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.MealDiary
import st.misa.menzomat.history.domain.meals.UndatedLine
import st.misa.menzomat.history.domain.meals.mealHistory
import st.misa.menzomat.history.domain.meals.streakOn
import st.misa.menzomat.history.domain.meals.summaryOf
import st.misa.menzomat.history.domain.meals.withDayMeal
import st.misa.menzomat.history.domain.meals.withEntries
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedHistory
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.model.noteToKeep
import st.misa.menzomat.history.domain.repository.CardStatus
import st.misa.menzomat.history.domain.repository.HistoryRepository
import st.misa.menzomat.history.domain.repository.SavedCardRepository
import kotlin.time.Duration.Companion.seconds

/**
 * Never collects [CardRepository.scans]: a second collector would start a second NFC read. [io] is where the meals
 * are worked out.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val history: HistoryRepository,
    private val savedCards: SavedCardRepository,
    settings: SettingsRepository,
    cards: CardRepository,
    private val profiles: ProfileRegistry,
    private val io: CoroutineDispatcher,
) : ViewModel(), HistoryActions {

    private val today = MutableStateFlow<LocalDate?>(null)
    private val mode = MutableStateFlow(PeriodMode.Month)
    private val picked = MutableStateFlow(Picked())

    /** One change of a day or a line at a time, since a day goes on from the answers that the one before left. */
    private val entering = Mutex()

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
        Selection(
            cardUid = card.dump?.uid,
            status = status,
            students = students,
            student = students.firstOrNull { it.id == current.studentId }
                ?: students.firstOrNull { status.isOf(it) }
                ?: students.firstOrNull(),
            month = current.month,
        )
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), replay = 1)

    /** Worked out again only when the student, their scans or their answers change, not for every month shown. */
    private val meals: Flow<StudentMeals> = selection
        .map { it.student?.run { id to profiles.byId(key.profileId) } }
        .distinctUntilChanged()
        .flatMapLatest { student -> student?.let { (id, profile) -> mealsOf(id, profile) } ?: flowOf(StudentMeals()) }

    /** The histories are there before history is on, and would show as off for a moment, so the screen stays as it was. */
    private val isTurningOn = MutableStateFlow(false)

    /** Null while it is being turned on, and followed anew afterwards, so it never goes on from the answer before. */
    private val isOn: Flow<Boolean?> = isTurningOn
        .flatMapLatest { isTurningOn -> if (isTurningOn) flowOf(null) else settings.settings.map { it.isHistoryOn } }
        .distinctUntilChanged()

    /** Off the main thread, which would otherwise go through every scan. */
    private val shown: StateFlow<Shown?> = combine(
        selection,
        meals,
        isOn,
        today.filterNotNull(),
        mode,
    ) { selection, meals, isOn, today, mode ->
        // The meals of a student just selected come a moment later.
        val isReady = !isTurningOn.value && meals.studentId == selection.student?.id
        if (isOn != null && isReady) shown(selection, meals.diary, isOn, today, mode) else null
    }
        .filterNotNull()
        .flowOn(io)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

    /** Loads anew after a while away, so that the tab does not start from what it showed before. */
    val uiState: StateFlow<HistoryUiState> = shown
        .filterNotNull()
        .map { it.state }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS, replayExpirationMillis = 0),
            HistoryUiState(),
        )

    /** Nothing is loaded until the first call. */
    fun onToday(today: LocalDate) {
        this.today.value = today
    }

    override fun onTurnOn() {
        isTurningOn.value = true
        viewModelScope.launch {
            // On its own, so that it still goes through when it takes longer than the screen waits for it.
            val turningOn = viewModelScope.launch { history.setOn(true) }
            withTimeoutOrNull(TURNING_ON_TIMEOUT) { turningOn.join() }
            isTurningOn.value = false
        }
    }

    override fun onSaveCard(cardUid: String) {
        // Another card can have been read since the question was asked.
        val dump = lastCard.value?.dump?.takeIf { it.uid == cardUid } ?: return
        viewModelScope.launch {
            savedCards.save(dump)
            // Its student is shown now, whoever was picked before.
            pick { Picked(it.turn) }
        }
    }

    override fun onSelectStudent(id: Long) = pick { Picked(it.turn, studentId = id) }

    override fun onDeleteStudent(id: Long) {
        // Whoever is shown next starts on the current month.
        pick { it.copy(month = null) }
        // After what is still being entered, which would otherwise end up in the history that starts anew.
        viewModelScope.launch { entering.withLock { history.deleteHistory(id) } }
    }

    override fun onSelectMode(mode: PeriodMode) {
        this.mode.value = mode
    }

    override fun onEarlier() {
        if (shown.value?.state?.period?.canGoEarlier == true) move(-1)
    }

    override fun onLater() {
        if (shown.value?.state?.period?.canGoLater == true) move(1)
    }

    override fun onOpenMonth(month: YearMonth) {
        pick { it.copy(month = month) }
        mode.value = PeriodMode.Month
    }

    override fun onCloseQuestion(studentId: Long, month: YearMonth) {
        viewModelScope.launch { entering.withLock { history.answer(studentId, MonthAnswer(month, eaten = null)) } }
    }

    override fun onSetMeals(studentId: Long, day: CalendarDay, meal: Meal, count: Int) {
        viewModelScope.launch {
            entering.withLock {
                val saved = history.history(studentId).first()
                val student = history.students.first().firstOrNull { it.id == studentId }
                // Deleted meanwhile, or a database that fails, which reads as empty.
                if (student == null || saved.scans.isEmpty()) return@withLock
                val number = day.numberToKeep(meal, count)
                val profile = profiles.byId(student.key.profileId)
                val changed = withContext(io) { saved.withDayMeal(day.date, meal, number) { diaryOf(it, profile) } }
                history.setDayMeal(
                    studentId, day.date, meal, number,
                    changed.answers - saved.answers.toSet(),
                    changed.undatedAnswers - saved.undatedAnswers.toSet(),
                )
            }
        }
    }

    override fun onNote(studentId: Long, date: LocalDate, meal: Meal, text: String) {
        viewModelScope.launch {
            // It can come from a screen that is being closed for good, and a written note must not be lost with it.
            withContext(NonCancellable) { history.setNote(studentId, date, meal, noteToKeep(text)) }
        }
    }

    override fun onAnswerUndated(studentId: Long, line: UndatedLine, left: MealBalance) {
        val start = line.start?.start
        val eaten = line.numberToKeep(left)
        viewModelScope.launch {
            // The meals before a month's first scan are kept by their month, whose days move with what is known.
            entering.withLock {
                if (start != null) {
                    history.answer(studentId, MonthAnswer(start.month, eaten, line.onLastDay))
                } else {
                    history.answerUndated(studentId, line.days, eaten, line.onLastDay)
                }
            }
        }
    }

    private fun move(by: Int) {
        val month = shown.value?.month ?: return
        val unit = if (mode.value == PeriodMode.Month) DateTimeUnit.MONTH else DateTimeUnit.YEAR
        pick { it.copy(month = month.plus(by, unit)) }
    }

    private fun pick(change: (Picked) -> Picked) {
        val card = lastCard.value ?: return
        picked.value = change(picked.value.during(card))
    }

    private fun statusOf(card: LastCard): Flow<CardStatus?> = card.dump?.let(savedCards::statusOf) ?: flowOf(null)

    private fun mealsOf(studentId: Long, profile: CardProfile?): Flow<StudentMeals> = history.history(studentId)
        .distinctUntilChanged()
        .withIndex()
        // When a history is deleted, its scans can be gone a moment before its student.
        .filter { (index, saved) -> index == 0 || saved.scans.isNotEmpty() }
        .map { (_, saved) ->
            StudentMeals(studentId, diaryOf(saved, profile))
        }

    private fun diaryOf(saved: SavedHistory, profile: CardProfile?): MealDiary? = mealHistory(
        saved.scans,
        carriesOver = profile?.carriesMealsOver ?: false,
        hasTenDayPeriods = profile?.hasTenDayPeriods ?: false,
        answers = saved.answers,
    )?.withEntries(saved.dayMeals, saved.undatedAnswers, saved.notes)

    private fun shown(
        selection: Selection,
        diary: MealDiary?,
        isOn: Boolean,
        today: LocalDate,
        mode: PeriodMode,
    ): Shown {
        val current = today.yearMonth
        // The phone's clock can be behind the first scan.
        val first = minOf(diary?.firstDay?.yearMonth ?: current, current)
        val month = (selection.month ?: current).coerceIn(first, current)
        val state = HistoryUiState(
            isLoaded = true,
            isOn = isOn,
            unsavedCard = selection.unsavedCard?.takeIf { isOn },
            students = selection.students.map { it.toOption(profiles) },
            selected = selection.student?.takeIf { diary != null }?.toOption(profiles),
            mode = mode,
            monthPeriod = diary?.periodOf(month, PeriodMode.Month, first, current),
            yearPeriod = diary?.periodOf(month, PeriodMode.Year, first, current),
            streak = diary?.streakOn(today),
        )
        return Shown(state, month)
    }

    private fun MealDiary.periodOf(month: YearMonth, mode: PeriodMode, first: YearMonth, last: YearMonth): ShownPeriod {
        val hasMealsEver = days.values.any { !it.total.isEmpty } || lines.any { !it.left.isEmpty }
        return when (mode) {
            PeriodMode.Month -> ShownPeriod(
                summaryOf(month),
                canGoEarlier = month > first,
                canGoLater = month < last,
                hasMealsEver = hasMealsEver,
            )
            PeriodMode.Year ->
                ShownPeriod(summaryOf(month.year), month.year > first.year, month.year < last.year, hasMealsEver)
        }
    }

    /** A card that is not saved any more can still have a history. */
    private fun CardStatus?.isOf(student: SavedStudent): Boolean = when (this) {
        is CardStatus.Saved -> student.id == studentId
        is CardStatus.NotSaved -> student.key == key
        CardStatus.NotEligible, null -> false
    }

    /** The last card read and how many came before it. */
    private data class LastCard(val turn: Int, val dump: CardDump?)

    /** What the user picked while the card of that [turn] was the last one. */
    private data class Picked(val turn: Int = 0, val studentId: Long? = null, val month: YearMonth? = null) {
        fun during(card: LastCard) = if (turn == card.turn) this else Picked(card.turn)
    }

    /** [status] is that of the card with [cardUid]. */
    private data class Selection(
        val cardUid: String?,
        val status: CardStatus?,
        val students: List<SavedStudent>,
        val student: SavedStudent?,
        val month: YearMonth?,
    ) {
        val unsavedCard: UnsavedCard?
            get() {
                val details = (status as? CardStatus.NotSaved)?.details ?: return null
                return cardUid?.let { UnsavedCard(it, displayName(details.firstName, details.lastName)) }
            }
    }

    /** [month] is the place in both modes: the month shown, or the one the year goes back to. */
    private data class Shown(val state: HistoryUiState, val month: YearMonth)

    private data class StudentMeals(val studentId: Long? = null, val diary: MealDiary? = null)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        val TURNING_ON_TIMEOUT = 2.seconds
    }
}
