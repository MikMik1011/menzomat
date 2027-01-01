package st.misa.menzomat.history.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.repository.CardReadListener
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.history.data.local.CardStatusRow
import st.misa.menzomat.history.data.local.DismissedCardEntity
import st.misa.menzomat.history.data.local.HistoryDao
import st.misa.menzomat.history.data.local.SavedCardEntity
import st.misa.menzomat.history.data.local.ScanEntity
import st.misa.menzomat.history.data.local.StudentEntity
import st.misa.menzomat.history.data.local.toCardDump
import st.misa.menzomat.history.data.local.toDayMeal
import st.misa.menzomat.history.data.local.toEntity
import st.misa.menzomat.history.data.local.toMealNote
import st.misa.menzomat.history.data.local.toMonthAnswer
import st.misa.menzomat.history.data.local.toSavedCardEntity
import st.misa.menzomat.history.data.local.toSavedScan
import st.misa.menzomat.history.data.local.toSavedStudent
import st.misa.menzomat.history.data.local.toScanEntity
import st.misa.menzomat.history.data.local.toStudentEntity
import st.misa.menzomat.history.data.local.toUndatedAnswer
import st.misa.menzomat.history.domain.CardSnapshotReader
import st.misa.menzomat.history.domain.model.CardSnapshot
import st.misa.menzomat.history.domain.model.DayMeal
import st.misa.menzomat.history.domain.model.MealNote
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedHistory
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.model.UndatedAnswer
import st.misa.menzomat.history.domain.repository.CardStatus
import st.misa.menzomat.history.domain.repository.HistoryRepository
import st.misa.menzomat.history.domain.repository.SavedCardRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/**
 * Saved cards and their scans in one class, because one read writes both in one transaction. The error boundary of
 * that storage: while it cannot be read or written, the app goes on as if nothing was saved.
 */
internal class DefaultHistoryRepository(
    private val dao: HistoryDao,
    private val snapshots: CardSnapshotReader,
    private val settings: SettingsRepository,
) : SavedCardRepository, HistoryRepository, CardReadListener {

    /** One write at a time, so a card read while history is being turned on is not overwritten by its older copy. */
    private val writes = Mutex()

    /** Guards [lastTurn] together with the setting. Never held while the database is asked. */
    private val switching = Mutex()

    /** Counts how often history was turned on or off, so the last one wins. */
    private var lastTurn = 0

    override val cards: Flow<List<SavedStudent>> = dao.studentsWithCard().toSavedStudents()

    override val lastRead: Flow<CardDump?> = dao.savedCardsLastReadFirst()
        .map { cards -> cards.firstNotNullOfOrNull { card -> orNull { card.toCardDump() } } }
        .readAgainAfterFailure(untilThen = null)

    override val students: Flow<List<SavedStudent>> = dao.studentsWithScans().toSavedStudents()

    override fun history(studentId: Long): Flow<SavedHistory> = dao.history(studentId)
        .map { row ->
            SavedHistory(
                row.scans.map { it.toSavedScan() },
                row.answers.map { it.toMonthAnswer() },
                row.dayMeals.mapNotNull { it.toDayMeal() },
                row.undatedAnswers.map { it.toUndatedAnswer() },
                row.notes.mapNotNull { it.toMealNote() },
            )
        }
        .readAgainAfterFailure(untilThen = SavedHistory(emptyList(), emptyList()))

    // For a student who is gone the database refuses the row, which `write` takes as any failed write.
    override suspend fun answer(studentId: Long, answer: MonthAnswer) =
        write { dao.putMonthAnswer(answer.toEntity(studentId)) }

    override suspend fun setDayMeal(
        studentId: Long,
        date: LocalDate,
        meal: Meal,
        count: Int?,
        answers: List<MonthAnswer>,
        undatedAnswers: List<UndatedAnswer>,
    ) = write {
        dao.setDayMeal(
            studentId, date.toString(), meal.name, count,
            answers.map { it.toEntity(studentId) },
            undatedAnswers.map { it.toEntity(studentId) },
        )
    }

    override suspend fun answerUndated(studentId: Long, days: LocalDateRange, eaten: MealBalance?, onLastDay: MealBalance?) = write {
        if (eaten == null) {
            dao.deleteUndatedAnswer(studentId, days.start.toString(), days.endInclusive.toString())
        } else {
            dao.putUndatedAnswer(UndatedAnswer(days, eaten, onLastDay).toEntity(studentId))
        }
    }

    override suspend fun setNote(studentId: Long, date: LocalDate, meal: Meal, text: String?) = write {
        if (text == null) {
            dao.deleteNote(studentId, date.toString(), meal.name)
        } else {
            dao.putNote(MealNote(date, meal, text).toEntity(studentId))
        }
    }

    override fun statusOf(dump: CardDump): Flow<CardStatus> {
        val snapshot = snapshots.snapshotOf(dump) ?: return flowOf(CardStatus.NotEligible)
        val key = snapshot.key
        return dao.cardStatus(key.profileId, key.facultyId, key.index, dump.uid)
            .readAgainAfterFailure(untilThen = CardStatusRow(savedId = null, isDismissed = false))
            .map { row ->
                row.savedId?.let(CardStatus::Saved) ?: CardStatus.NotSaved(key, snapshot.details, row.isDismissed)
            }
    }

    override suspend fun onCardRead(dump: CardDump) = write {
        val snapshot = snapshots.snapshotOf(dump) ?: return@write
        dao.record(snapshot.toStudentEntity(), snapshot.toSavedCardEntity(), scanToAdd(snapshot), addCard = false)
    }

    override suspend fun save(dump: CardDump) = write {
        val snapshot = snapshots.snapshotOf(dump) ?: return@write
        dao.save(snapshot.toStudentEntity(), snapshot.toSavedCardEntity(), scanToAdd(snapshot), dump.uid)
    }

    override suspend fun dismissNotice(cardUid: String) = write { dao.dismiss(DismissedCardEntity(cardUid)) }

    override suspend fun cardOf(studentId: Long): CardDump? = orNull { dao.savedCard(studentId)?.toCardDump() }

    override suspend fun deleteCard(dump: CardDump) = write {
        val key = snapshots.snapshotOf(dump)?.key
        val studentId = if (key != null) cards.first().firstOrNull { it.key == key }?.id else studentWithCopyOf(dump.uid)
        studentId?.let { dao.deleteCard(it) }
    }

    /** For a card that does not say whose it is. Two copies can be of one card, which was then given a new index. */
    private suspend fun studentWithCopyOf(cardUid: String): Long? = dao.savedCards()
        .filter { card -> orNull { card.toCardDump() }?.uid == cardUid }
        .maxByOrNull { it.readAt }?.studentId

    override suspend fun setOn(isOn: Boolean) {
        val turn = switching.withLock {
            // Nothing in the database changes, so a write that hangs there does not hold this up.
            if (!isOn) orNull { settings.setHistoryOn(false) }
            ++lastTurn
        }
        if (isOn) turnOn(turn)
    }

    // The setting comes last: if the app is closed halfway, history is still off and can be turned on again.
    private suspend fun turnOn(turn: Int) = write {
        for (card in orNull { dao.savedCards() }.orEmpty()) orNull { startHistory(card) }
        // Unless it was turned off meanwhile.
        switching.withLock { if (turn == lastTurn) settings.setHistoryOn(true) }
    }

    override suspend fun deleteHistory(studentId: Long) = write {
        val copy = if (isHistoryOn()) dao.savedCard(studentId) else null
        // A damaged copy cannot start a new history, but the old one goes all the same.
        val snapshot = copy?.let { orNull { snapshots.snapshotOf(it.toCardDump()) } }
        if (snapshot != null) {
            dao.startScansAnew(studentId, snapshot.toScanEntity(startsEmpty = true))
        } else {
            dao.deleteScans(studentId)
        }
    }

    /** Adds the scan that [card] was copied from. */
    private suspend fun startHistory(card: SavedCardEntity) {
        val snapshot = snapshots.snapshotOf(card.toCardDump()) ?: return
        dao.record(snapshot.toStudentEntity(), snapshot.toSavedCardEntity(), snapshot.toScanEntity(), addCard = false)
    }

    private suspend fun scanToAdd(snapshot: CardSnapshot): ScanEntity? =
        if (isHistoryOn()) snapshot.toScanEntity() else null

    private suspend fun isHistoryOn(): Boolean = settings.settings.first().isHistoryOn

    private suspend fun write(block: suspend () -> Unit) {
        writes.withLock { orNull(block) }
    }

    /** What [block] returns, or null when it fails. */
    private suspend fun <T> orNull(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun Flow<List<StudentEntity>>.toSavedStudents(): Flow<List<SavedStudent>> =
        map { students -> students.map { it.toSavedStudent() } }.readAgainAfterFailure(untilThen = emptyList())

    /**
     * A failure ends a query for good, so it is made again after a while, for as long as someone collects it. Until it
     * works, what was read last stays, or [untilThen] when it never worked.
     */
    private fun <T> Flow<T>.readAgainAfterFailure(untilThen: T): Flow<T> = flow {
        var hasAnswer = false
        val query = onEach { hasAnswer = true }.retryWhen { _, _ ->
            if (!hasAnswer) emit(untilThen)
            hasAnswer = true
            delay(READ_AGAIN_AFTER)
            true
        }
        emitAll(query)
    }

    private companion object {
        val READ_AGAIN_AFTER = 2.seconds
    }
}
