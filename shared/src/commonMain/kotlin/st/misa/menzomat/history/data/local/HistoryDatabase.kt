package st.misa.menzomat.history.data.local

import androidx.room3.AutoMigration
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor

/** The schema of every version is in `shared/schemas`; a change needs a new version and a migration. */
@Database(
    entities = [
        StudentEntity::class,
        ScanEntity::class,
        DismissedCardEntity::class,
        SavedCardEntity::class,
        MonthAnswerEntity::class,
        DayMealEntity::class,
        UndatedAnswerEntity::class,
        MealNoteEntity::class,
    ],
    version = 4,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
    exportSchema = true,
)
@ConstructedBy(HistoryDatabaseConstructor::class)
internal abstract class HistoryDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
}

/** Room generates the platform's side of it. */
@Suppress("KotlinNoActualForExpect")
internal expect object HistoryDatabaseConstructor : RoomDatabaseConstructor<HistoryDatabase> {
    override fun initialize(): HistoryDatabase
}
