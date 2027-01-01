package st.misa.menzomat.history.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.StudyLevel
import st.misa.menzomat.core.domain.desfire.CardDump
import kotlin.time.Instant

/** Who a saved card and a history belong to. The index alone is not unique: two faculties can share one. */
data class StudentKey(val profileId: String, val facultyId: Int, val index: String)

data class StudentDetails(val firstName: String?, val lastName: String?, val studyYear: Int?, val studyLevel: StudyLevel)

data class SavedStudent(val id: Long, val key: StudentKey, val details: StudentDetails)

/** The numbers of one scan of a card, as written on it. */
data class ScanNumbers(
    val cardUid: String,
    val balanceMonth: YearMonth?,
    val balance: MealBalance,
    val leftToBuy: MealBalance?,
    val nextMonth: MealBalance?,
    val counter: Int,
    val lastTransactionDate: LocalDate?,
    val lastTransactionMeals: MealBalance?,
    val cashRsd: Int?,
)

data class SavedScan(
    val id: Long,
    val firstSeen: Instant,
    val lastSeen: Instant,
    val numbers: ScanNumbers,
    /** A history that was deleted starts anew here, without the meals this scan already shows. */
    val startsEmpty: Boolean = false,
)

/** What the student said was eaten in [month] up to its first scan. [eaten] is null when they closed the question. */
data class MonthAnswer(val month: YearMonth, val eaten: MealBalance?)

/** One student's history as of one moment: the scans in the order they were made, the answers by month. */
data class SavedHistory(val scans: List<SavedScan>, val answers: List<MonthAnswer>)

data class CardSnapshot(
    val key: StudentKey,
    val details: StudentDetails,
    val readAt: Instant,
    val numbers: ScanNumbers,
    /** The card as read, without the national id: what may be kept for a saved student. */
    val card: CardDump,
)
