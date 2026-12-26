package st.misa.menzomat.history.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import st.misa.menzomat.card.domain.model.Meal

/**
 * The saved cards and the scans of the meal history. On Android this runs on the phone's own SQLite, which is 3.18 on
 * Android 8, while the tests use a newer one: no `ON CONFLICT DO UPDATE`, `RETURNING` or window functions here.
 */
@Dao
internal interface HistoryDao {
    /** The students with a saved card, the one read last first. */
    @Query("SELECT students.* FROM students JOIN saved_cards ON student_id = id ORDER BY read_at DESC")
    fun studentsWithCard(): Flow<List<StudentEntity>>

    /** The students with a history, the one scanned last first. */
    @Query(
        "SELECT * FROM students WHERE id IN (SELECT student_id FROM scans) " +
            "ORDER BY (SELECT MAX(last_seen) FROM scans WHERE student_id = students.id) DESC",
    )
    fun studentsWithScans(): Flow<List<StudentEntity>>

    /**
     * The scans in the order they were made, whatever the phone's clock said, and what the student entered, by month or
     * day. All empty for a student who is gone. Read in one transaction, since a delete changes them together.
     */
    fun history(studentId: Long): Flow<StudentHistoryRow> = historyRow(studentId).map { row ->
        StudentHistoryRow(
            studentId,
            row?.scans.orEmpty().sortedBy { it.id },
            row?.answers.orEmpty().sortedBy { it.month },
            row?.dayMeals.orEmpty().sortedWith(compareBy({ it.date }, { mealOrder(it.meal) })),
            row?.undatedAnswers.orEmpty().sortedWith(compareBy({ it.firstDay }, { it.lastDay })),
            row?.notes.orEmpty().sortedWith(compareBy({ it.date }, { mealOrder(it.meal) })),
        )
    }

    /** Replaces an earlier answer for the same month. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMonthAnswer(answer: MonthAnswerEntity)

    /** Replaces an earlier number for the same meal of the day. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putDayMeal(dayMeal: DayMealEntity)

    @Query("DELETE FROM day_meals WHERE student_id = :studentId AND date = :date AND meal = :meal")
    suspend fun deleteDayMeal(studentId: Long, date: String, meal: String)

    /** Sets a number, or deletes it when [count] is null, and changes the answers, but only those still there. */
    @Transaction
    suspend fun setDayMeal(
        studentId: Long,
        date: String,
        meal: String,
        count: Int?,
        answers: List<MonthAnswerEntity>,
        undatedAnswers: List<UndatedAnswerEntity>,
    ) {
        if (count == null) deleteDayMeal(studentId, date, meal) else putDayMeal(DayMealEntity(studentId, date, meal, count))
        updateMonthAnswers(answers)
        updateUndatedAnswers(undatedAnswers)
    }

    /** Replaces an earlier answer for the same days. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putUndatedAnswer(answer: UndatedAnswerEntity)

    @Query("DELETE FROM undated_answers WHERE student_id = :studentId AND first_day = :firstDay AND last_day = :lastDay")
    suspend fun deleteUndatedAnswer(studentId: Long, firstDay: String, lastDay: String)

    /** Replaces an earlier note for the same meal of the day. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putNote(note: MealNoteEntity)

    @Query("DELETE FROM meal_notes WHERE student_id = :studentId AND date = :date AND meal = :meal")
    suspend fun deleteNote(studentId: Long, date: String, meal: String)

    @Query("SELECT * FROM saved_cards")
    suspend fun savedCards(): List<SavedCardEntity>

    /** The one read last first. */
    @Query("SELECT * FROM saved_cards ORDER BY read_at DESC")
    fun savedCardsLastReadFirst(): Flow<List<SavedCardEntity>>

    @Query("SELECT * FROM saved_cards WHERE student_id = :studentId")
    suspend fun savedCard(studentId: Long): SavedCardEntity?

    /**
     * Refreshes the student and their card, and adds [scan], which is null while history is off. Fills in the student
     * id of both. Does nothing and returns null for a student without a saved card, unless [addCard].
     */
    @Transaction
    suspend fun record(student: StudentEntity, card: SavedCardEntity, scan: ScanEntity?, addCard: Boolean): Long? {
        val known = findStudent(student.profileId, student.facultyId, student.studentIndex)
        val isSaved = known != null && savedCard(known.id) != null
        if (!isSaved && !addCard) return null

        val studentId = if (known == null) {
            insertStudent(student)
        } else {
            updateStudent(student.fillingGapsFrom(known))
            known.id
        }
        putCard(card.copy(studentId = studentId))
        if (scan != null) addScan(scan.copy(studentId = studentId))
        return studentId
    }

    /** Records a card the user saves, and forgets that its notice was closed, so it comes back once the card is deleted. */
    @Transaction
    suspend fun save(student: StudentEntity, card: SavedCardEntity, scan: ScanEntity?, cardUid: String) {
        record(student, card, scan, addCard = true)
        undismiss(cardUid)
    }

    /** Keeps the student's scans; a student without any is removed. */
    @Transaction
    suspend fun deleteCard(studentId: Long) {
        deleteCardRow(studentId)
        deleteStudentLeftWithNothing(studentId)
    }

    /** Deletes the history: the scans and what the student entered. A student without a saved card is removed. */
    @Transaction
    suspend fun deleteScans(studentId: Long) {
        deleteScanRows(studentId)
        deleteEntries(studentId)
        deleteStudentLeftWithNothing(studentId)
    }

    /**
     * Replaces the student's scans with [first], in one step so that the student is never without any. What the student
     * entered belonged to the old scans, so it goes too.
     */
    @Transaction
    suspend fun startScansAnew(studentId: Long, first: ScanEntity) {
        deleteScanRows(studentId)
        deleteEntries(studentId)
        insertScan(first.copy(studentId = studentId))
    }

    /**
     * What is known of a student's card, always one row. One query and not two, whose answers come one after the other:
     * a [save] changes both, and half of it would offer the card anew for a moment.
     */
    @Query(
        "SELECT (SELECT id FROM students JOIN saved_cards ON student_id = id " +
            "WHERE profile_id = :profileId AND faculty_id = :facultyId AND student_index = :studentIndex) AS saved_id, " +
            "EXISTS (SELECT 1 FROM dismissed_cards WHERE card_uid = :cardUid) AS is_dismissed",
    )
    fun cardStatus(profileId: String, facultyId: Int, studentIndex: String, cardUid: String): Flow<CardStatusRow>

    /** A second time does nothing. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun dismiss(card: DismissedCardEntity)

    @Query("DELETE FROM dismissed_cards WHERE card_uid = :cardUid")
    suspend fun undismiss(cardUid: String)

    // The steps of the functions above, not for use on their own.

    @Update
    suspend fun updateMonthAnswers(answers: List<MonthAnswerEntity>)

    @Update
    suspend fun updateUndatedAnswers(answers: List<UndatedAnswerEntity>)

    @Transaction
    @Query("SELECT id FROM students WHERE id = :studentId")
    fun historyRow(studentId: Long): Flow<StudentHistoryRow?>

    @Query("SELECT * FROM students WHERE profile_id = :profileId AND faculty_id = :facultyId AND student_index = :studentIndex")
    suspend fun findStudent(profileId: String, facultyId: Int, studentIndex: String): StudentEntity?

    @Insert
    suspend fun insertStudent(student: StudentEntity): Long

    /** Never replace a student instead: deleting the old row would take their card and scans along. */
    @Update
    suspend fun updateStudent(student: StudentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putCard(card: SavedCardEntity)

    /** Adds a row only when a number changed since the last scan of the same card, so date ranges stay short. */
    @Transaction
    suspend fun addScan(scan: ScanEntity) {
        val latest = latestScan(scan.studentId, scan.cardUid)
        if (latest != null && scan.showsSameAs(latest)) moveLastSeen(latest.id, scan.lastSeen) else insertScan(scan)
    }

    @Query("SELECT * FROM scans WHERE student_id = :studentId AND card_uid = :cardUid ORDER BY id DESC LIMIT 1")
    suspend fun latestScan(studentId: Long, cardUid: String): ScanEntity?

    @Insert
    suspend fun insertScan(scan: ScanEntity)

    @Query("UPDATE scans SET last_seen = :lastSeen WHERE id = :scanId")
    suspend fun moveLastSeen(scanId: Long, lastSeen: Long)

    @Query("DELETE FROM saved_cards WHERE student_id = :studentId")
    suspend fun deleteCardRow(studentId: Long)

    @Query("DELETE FROM scans WHERE student_id = :studentId")
    suspend fun deleteScanRows(studentId: Long)

    /** Everything the student entered. */
    @Transaction
    suspend fun deleteEntries(studentId: Long) {
        deleteMonthAnswers(studentId)
        deleteDayMeals(studentId)
        deleteUndatedAnswers(studentId)
        deleteNotes(studentId)
    }

    @Query("DELETE FROM month_answers WHERE student_id = :studentId")
    suspend fun deleteMonthAnswers(studentId: Long)

    @Query("DELETE FROM day_meals WHERE student_id = :studentId")
    suspend fun deleteDayMeals(studentId: Long)

    @Query("DELETE FROM undated_answers WHERE student_id = :studentId")
    suspend fun deleteUndatedAnswers(studentId: Long)

    @Query("DELETE FROM meal_notes WHERE student_id = :studentId")
    suspend fun deleteNotes(studentId: Long)

    @Query(
        "DELETE FROM students WHERE id = :studentId " +
            "AND id NOT IN (SELECT student_id FROM saved_cards) AND id NOT IN (SELECT student_id FROM scans)",
    )
    suspend fun deleteStudentLeftWithNothing(studentId: Long)
}

/** The meals are kept by their name, which does not sort as they are eaten. */
private fun mealOrder(name: String) = Meal.entries.indexOfFirst { it.name == name }

/** What was not read this time stays as [known] has it. The level is only known together with the year. */
private fun StudentEntity.fillingGapsFrom(known: StudentEntity) = copy(
    id = known.id,
    firstName = firstName ?: known.firstName,
    lastName = lastName ?: known.lastName,
    studyYear = studyYear ?: known.studyYear,
    studyLevel = if (studyYear == null) known.studyLevel else studyLevel,
)

private fun ScanEntity.showsSameAs(other: ScanEntity) = other == copy(
    id = other.id,
    studentId = other.studentId,
    firstSeen = other.firstSeen,
    lastSeen = other.lastSeen,
    startsEmpty = other.startsEmpty,
)
