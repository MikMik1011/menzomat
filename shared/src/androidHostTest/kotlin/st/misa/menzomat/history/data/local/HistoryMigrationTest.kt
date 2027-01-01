package st.misa.menzomat.history.data.local

import androidx.room3.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** People's saved cards and histories are in the database an update finds, so every row has to come through. */
class HistoryMigrationTest {
    private val file = File.createTempFile("history", ".db")

    @AfterTest
    fun tearDown() {
        file.delete()
    }

    /** Made up. A value for every column of version 1, so that none can be lost unnoticed. */
    private val rows = mapOf(
        "students" to mapOf(
            "id" to "7", "profile_id" to "ns", "faculty_id" to "6", "student_index" to "123/24",
            "first_name" to "PETAR", "last_name" to "PETROVIĆ", "study_year" to "2", "study_level" to "Undergraduate",
        ),
        "scans" to mapOf(
            "id" to "3", "student_id" to "7", "card_uid" to "04AA", "first_seen" to "1000", "last_seen" to "2000",
            "balance_month" to "2026-12", "last_transaction_date" to "2026-12-21", "counter" to "100", "cash_rsd" to "250",
            "starts_empty" to "1",
            "balance_breakfast" to "3", "balance_lunch" to "14", "balance_dinner" to "9",
            "left_breakfast" to "28", "left_lunch" to "17", "left_dinner" to "22",
            "next_breakfast" to null, "next_lunch" to null, "next_dinner" to null,
            "transaction_breakfast" to "0", "transaction_lunch" to "1", "transaction_dinner" to "2",
        ),
        "saved_cards" to mapOf("student_id" to "7", "read_at" to "5000", "dump" to "{}"),
        "dismissed_cards" to mapOf("card_uid" to "04BB"),
    )

    @Test
    fun `version two keeps the students cards and scans`() = runTest {
        open().use { database ->
            database.createVersionOne()
            for ((table, row) in rows) {
                val values = row.values.joinToString { value -> value?.let { "'$it'" } ?: "NULL" }
                database.execSQL("INSERT INTO $table (${row.keys.joinToString()}) VALUES ($values)")
            }
        }

        // Room migrates the file when it opens it, and throws unless the result is the schema of the new version.
        val migrated = Room.databaseBuilder<HistoryDatabase>(file.absolutePath).setDriver(BundledSQLiteDriver()).build()
        val answer = MonthAnswerEntity(studentId = 7, month = "2026-12", eaten = MealColumns(1, 2, 3))
        migrated.historyDao().putMonthAnswer(answer)
        assertEquals(listOf(answer), migrated.historyDao().history(7).first().answers)
        migrated.close()

        open().use { database ->
            for ((table, row) in rows) assertEquals(listOf(row), database.rowsOf(table), table)
        }
    }

    private fun open(): SQLiteConnection = BundledSQLiteDriver().open(file.absolutePath)

    /** As Room made it for the people who have version one, from the committed schema. */
    private fun SQLiteConnection.createVersionOne() {
        val schema = File("schemas/${HistoryDatabase::class.qualifiedName}/1.json").readText()
        val database = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
        fun JsonElement.text(key: String) = jsonObject.getValue(key).jsonPrimitive.content
        for (entity in database.getValue("entities").jsonArray) {
            val table = entity.text("tableName")
            val indices = entity.jsonObject["indices"]?.jsonArray.orEmpty()
            for (sql in listOf(entity) + indices) execSQL(sql.text("createSql").replace("\${TABLE_NAME}", table))
        }
        for (query in database.getValue("setupQueries").jsonArray) execSQL(query.jsonPrimitive.content)
        execSQL("PRAGMA user_version = 1")
    }

    private fun SQLiteConnection.rowsOf(table: String): List<Map<String, String?>> = prepare("SELECT * FROM $table").use { query ->
        buildList {
            while (query.step()) {
                val columns = 0 until query.getColumnCount()
                add(columns.associate { query.getColumnName(it) to if (query.isNull(it)) null else query.getText(it) })
            }
        }
    }
}
