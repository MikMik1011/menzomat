package st.misa.menzomat.history.data.local

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.json.Json
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.StudyLevel
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.history.domain.model.CardSnapshot
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.model.ScanNumbers
import st.misa.menzomat.history.domain.model.StudentDetails
import st.misa.menzomat.history.domain.model.StudentKey
import kotlin.time.Instant

/** The student id of a new row, which [HistoryDao.record] fills in. */
private const val NOT_KNOWN_YET = 0L

/** Study levels that were renamed: a student stored under the old name still has the same level. */
private val RENAMED_STUDY_LEVELS = mapOf("Master" to StudyLevel.Postgraduate)

private val json = Json { ignoreUnknownKeys = true }

internal fun CardSnapshot.toStudentEntity() = StudentEntity(
    profileId = key.profileId,
    facultyId = key.facultyId,
    studentIndex = key.index,
    firstName = details.firstName,
    lastName = details.lastName,
    studyYear = details.studyYear,
    studyLevel = details.studyLevel.name,
)

internal fun CardSnapshot.toSavedCardEntity() = SavedCardEntity(
    studentId = NOT_KNOWN_YET,
    readAt = readAt.toEpochMilliseconds(),
    dump = json.encodeToString(CardDump.serializer(), card),
)

internal fun CardSnapshot.toScanEntity(startsEmpty: Boolean = false) = ScanEntity(
    studentId = NOT_KNOWN_YET,
    cardUid = numbers.cardUid,
    firstSeen = readAt.toEpochMilliseconds(),
    lastSeen = readAt.toEpochMilliseconds(),
    balanceMonth = numbers.balanceMonth?.toString(),
    lastTransactionDate = numbers.lastTransactionDate?.toString(),
    counter = numbers.counter,
    cashRsd = numbers.cashRsd,
    balance = numbers.balance.toColumns(),
    leftToBuy = numbers.leftToBuy?.toColumns(),
    nextMonth = numbers.nextMonth?.toColumns(),
    lastTransaction = numbers.lastTransactionMeals?.toColumns(),
    startsEmpty = startsEmpty,
)

internal fun MonthAnswer.toEntity(studentId: Long) = MonthAnswerEntity(studentId, month.toString(), eaten?.toColumns())

internal fun MonthAnswerEntity.toMonthAnswer() = MonthAnswer(YearMonth.parse(month), eaten?.toMealBalance())

internal fun StudentEntity.toSavedStudent() = SavedStudent(
    id = id,
    key = StudentKey(profileId, facultyId, studentIndex),
    details = StudentDetails(firstName, lastName, studyYear, RENAMED_STUDY_LEVELS[studyLevel] ?: StudyLevel.valueOf(studyLevel)),
)

internal fun ScanEntity.toSavedScan() = SavedScan(
    id = id,
    firstSeen = Instant.fromEpochMilliseconds(firstSeen),
    lastSeen = Instant.fromEpochMilliseconds(lastSeen),
    numbers = ScanNumbers(
        cardUid = cardUid,
        balanceMonth = balanceMonth?.let { YearMonth.parse(it) },
        balance = balance.toMealBalance(),
        leftToBuy = leftToBuy?.toMealBalance(),
        nextMonth = nextMonth?.toMealBalance(),
        counter = counter,
        lastTransactionDate = lastTransactionDate?.let { LocalDate.parse(it) },
        lastTransactionMeals = lastTransaction?.toMealBalance(),
        cashRsd = cashRsd,
    ),
    startsEmpty = startsEmpty,
)

/** Throws when the copy is damaged. */
internal fun SavedCardEntity.toCardDump(): CardDump = json.decodeFromString(CardDump.serializer(), dump)

private fun MealBalance.toColumns() = MealColumns(breakfast, lunch, dinner)

private fun MealColumns.toMealBalance() = MealBalance(breakfast, lunch, dinner)
