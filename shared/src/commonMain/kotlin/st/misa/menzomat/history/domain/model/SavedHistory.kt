package st.misa.menzomat.history.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.Meal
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

/**
 * What the student said was eaten in [month] up to its first scan. [eaten] is null when they closed the question.
 * [onLastDay] is how many of it were meals they put on the last day it can be about. It changes only when they answer
 * again or change a day: when a later scan shows those meals, the rest of [eaten] stays without a day, and none is counted twice. Null
 * from versions that did not keep it.
 */
data class MonthAnswer(val month: YearMonth, val eaten: MealBalance?, val onLastDay: MealBalance? = null)

/** How many of [meal] the student says [date] had, 0 included. */
data class DayMeal(val date: LocalDate, val meal: Meal, val count: Int)

/** How many meals the student says are from [days] in all, with the ones on a day. [onLastDay] as in [MonthAnswer]. */
data class UndatedAnswer(val days: LocalDateRange, val eaten: MealBalance, val onLastDay: MealBalance? = null)

data class MealNote(val date: LocalDate, val meal: Meal, val text: String)

/** One student's history as of one moment: the scans in the order they were made, the answers by month. */
data class SavedHistory(
    val scans: List<SavedScan>,
    val answers: List<MonthAnswer>,
    val dayMeals: List<DayMeal> = emptyList(),
    val undatedAnswers: List<UndatedAnswer> = emptyList(),
    val notes: List<MealNote> = emptyList(),
)

data class CardSnapshot(
    val key: StudentKey,
    val details: StudentDetails,
    val readAt: Instant,
    val numbers: ScanNumbers,
    /** The card as read, without the national id: what may be kept for a saved student. */
    val card: CardDump,
)
