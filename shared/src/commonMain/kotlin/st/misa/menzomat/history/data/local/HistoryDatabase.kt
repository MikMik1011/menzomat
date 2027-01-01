package st.misa.menzomat.history.data.local

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor

/** The schema of every version is in `shared/schemas`; a change needs a new version and a migration. */
@Database(
    entities = [StudentEntity::class, ScanEntity::class, DismissedCardEntity::class, SavedCardEntity::class],
    version = 1,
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
