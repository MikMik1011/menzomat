package st.misa.menzomat.history.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Relation
import st.misa.menzomat.card.domain.model.Meal

internal data class MealColumns(val breakfast: Int, val lunch: Int, val dinner: Int)

/** Anyone with a saved card, scans or both. The index alone is not unique: two faculties can give out the same one. */
@Entity(tableName = "students", indices = [Index("profile_id", "faculty_id", "student_index", unique = true)])
internal data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("profile_id") val profileId: String,
    @ColumnInfo("faculty_id") val facultyId: Int,
    @ColumnInfo("student_index") val studentIndex: String,
    @ColumnInfo("first_name") val firstName: String?,
    @ColumnInfo("last_name") val lastName: String?,
    @ColumnInfo("study_year") val studyYear: Int?,
    @ColumnInfo("study_level") val studyLevel: String,
)

/** What a card showed when it was scanned while history was on. Scans in a row that show the same share one row. */
@Entity(
    tableName = "scans",
    foreignKeys = [ForeignKey(StudentEntity::class, ["id"], ["student_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("student_id")],
)
internal data class ScanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("student_id") val studentId: Long,
    @ColumnInfo("card_uid") val cardUid: String,
    /** Epoch milliseconds, like [lastSeen]. */
    @ColumnInfo("first_seen") val firstSeen: Long,
    @ColumnInfo("last_seen") val lastSeen: Long,
    /** `2026-12`. */
    @ColumnInfo("balance_month") val balanceMonth: String?,
    /** `2026-12-22`. */
    @ColumnInfo("last_transaction_date") val lastTransactionDate: String?,
    val counter: Int,
    @ColumnInfo("cash_rsd") val cashRsd: Int?,
    @Embedded("balance_") val balance: MealColumns,
    @Embedded("left_") val leftToBuy: MealColumns?,
    @Embedded("next_") val nextMonth: MealColumns?,
    @Embedded("transaction_") val lastTransaction: MealColumns?,
    /** The first scan after a deleted history: the meals it already shows are not counted. */
    @ColumnInfo("starts_empty") val startsEmpty: Boolean = false,
)

/**
 * What a student said about a month of their history, apart from the scans: the card does not show it. No [eaten] means
 * they closed the question.
 */
@Entity(
    tableName = "month_answers",
    primaryKeys = ["student_id", "month"],
    foreignKeys = [ForeignKey(StudentEntity::class, ["id"], ["student_id"], onDelete = ForeignKey.CASCADE)],
)
internal data class MonthAnswerEntity(
    @ColumnInfo("student_id") val studentId: Long,
    /** `2026-12`. */
    val month: String,
    @Embedded("eaten_") val eaten: MealColumns?,
    @Embedded("on_last_day_") val onLastDay: MealColumns? = null,
)

/** How many of a meal the student says a day had, apart from the scans like [MonthAnswerEntity]. */
@Entity(
    tableName = "day_meals",
    primaryKeys = ["student_id", "date", "meal"],
    foreignKeys = [ForeignKey(StudentEntity::class, ["id"], ["student_id"], onDelete = ForeignKey.CASCADE)],
)
internal data class DayMealEntity(
    @ColumnInfo("student_id") val studentId: Long,
    /** `2026-12-22`. */
    val date: String,
    /** The name of the [Meal]. */
    val meal: String,
    val count: Int,
)

/** How many meals the student says are from the days [firstDay] to [lastDay]. */
@Entity(
    tableName = "undated_answers",
    primaryKeys = ["student_id", "first_day", "last_day"],
    foreignKeys = [ForeignKey(StudentEntity::class, ["id"], ["student_id"], onDelete = ForeignKey.CASCADE)],
)
internal data class UndatedAnswerEntity(
    @ColumnInfo("student_id") val studentId: Long,
    /** `2026-12-22`, like [lastDay]. */
    @ColumnInfo("first_day") val firstDay: String,
    @ColumnInfo("last_day") val lastDay: String,
    @Embedded("eaten_") val eaten: MealColumns,
    @Embedded("on_last_day_") val onLastDay: MealColumns? = null,
)

@Entity(
    tableName = "meal_notes",
    primaryKeys = ["student_id", "date", "meal"],
    foreignKeys = [ForeignKey(StudentEntity::class, ["id"], ["student_id"], onDelete = ForeignKey.CASCADE)],
)
internal data class MealNoteEntity(
    @ColumnInfo("student_id") val studentId: Long,
    /** `2026-12-22`. */
    val date: String,
    /** The name of the [Meal]. */
    val meal: String,
    val text: String,
)

/** The scans of the student [id] and what they entered, read together. */
internal data class StudentHistoryRow(
    val id: Long,
    @Relation(parentColumns = ["id"], entityColumns = ["student_id"]) val scans: List<ScanEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["student_id"]) val answers: List<MonthAnswerEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["student_id"]) val dayMeals: List<DayMealEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["student_id"]) val undatedAnswers: List<UndatedAnswerEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["student_id"]) val notes: List<MealNoteEntity>,
)

/** [savedId] is the student whose card is saved, null when it is not; [isDismissed] that its notice was closed. */
internal data class CardStatusRow(
    @ColumnInfo("saved_id") val savedId: Long?,
    @ColumnInfo("is_dismissed") val isDismissed: Boolean,
)

/** A card whose offer to save it was closed. */
@Entity(tableName = "dismissed_cards")
internal data class DismissedCardEntity(@PrimaryKey @ColumnInfo("card_uid") val cardUid: String)

/** The student's latest card, as JSON. Having one is what makes a card saved. */
@Entity(
    tableName = "saved_cards",
    foreignKeys = [ForeignKey(StudentEntity::class, ["id"], ["student_id"], onDelete = ForeignKey.CASCADE)],
)
internal data class SavedCardEntity(
    @PrimaryKey @ColumnInfo("student_id") val studentId: Long,
    /** Epoch milliseconds. */
    @ColumnInfo("read_at") val readAt: Long,
    val dump: String,
)
