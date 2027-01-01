package st.misa.menzomat.history.data.local

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HistoryDaoTest {
    private val database = Room.inMemoryDatabaseBuilder<HistoryDatabase>().setDriver(BundledSQLiteDriver()).build()
    private val dao = database.historyDao()

    @AfterTest
    fun tearDown() = database.close()

    @Test
    fun `a card is only saved when asked`() = runTest {
        assertNull(dao.record(student(), card(), scan(), addCard = false))
        assertEquals(emptyList(), dao.studentsWithScans().first())

        assertNotNull(dao.record(student(), card(), scan = null, addCard = true))
        assertEquals(1, dao.studentsWithCard().first().size)
        assertEquals(emptyList(), dao.studentsWithScans().first()) // a saved card needs no history
    }

    @Test
    fun `everything saved is read back as it was`() = runTest {
        val student = student()
        val card = card("dump", readAt = 5_000)
        val full = scan()
        val sparse = scan(counter = 101).copy(
            balanceMonth = null,
            lastTransactionDate = null,
            cashRsd = null,
            leftToBuy = null,
            nextMonth = null,
            lastTransaction = null,
            startsEmpty = true,
        )

        val id = assertNotNull(dao.record(student, card, full, addCard = true))
        dao.record(student, card, sparse, addCard = false)

        assertEquals(listOf(student.copy(id = id)), dao.studentsWithCard().first())
        assertEquals(listOf(card.copy(studentId = id)), dao.savedCards())
        assertEquals(listOf(full, sparse).map { it.copy(studentId = id) }, scansOf(id).map { it.copy(id = 0) })
    }

    @Test
    fun `a scan with the same numbers only moves when it was last seen`() = runTest {
        val id = dao.record(student(), card("old"), scan(seen = 1_000), addCard = true)!!
        dao.record(student(), card("new"), scan(seen = 9_000), addCard = false)

        val row = scansOf(id).single()
        assertEquals(1_000L to 9_000L, row.firstSeen to row.lastSeen)
        assertEquals("new", dao.savedCard(id)?.dump) // the copy is replaced even when no number changed
    }

    @Test
    fun `an unchanged scan does not change whether the history starts empty`() = runTest {
        val id = dao.record(student(), card(), scan().copy(startsEmpty = true), addCard = true)!!
        dao.record(student(), card(), scan(seen = 9_000), addCard = false)

        assertEquals(listOf(true), scansOf(id).map { it.startsEmpty })
    }

    @Test
    fun `the same numbers on another card are a new scan`() = runTest {
        val id = dao.record(student(), card(), scan(uid = "04AA"), addCard = true)!!
        dao.record(student(), card(), scan(uid = "04BB"), addCard = false)

        assertEquals(listOf("04AA", "04BB"), scansOf(id).map { it.cardUid })
    }

    @Test
    fun `a scan is compared with the latest one of the same card`() = runTest {
        val id = dao.record(student(), card(), scan(uid = "04AA", seen = 1_000), addCard = true)!!
        dao.record(student(), card(), scan(uid = "04BB", seen = 2_000), addCard = false)
        dao.record(student(), card(), scan(uid = "04AA", seen = 3_000), addCard = false)
        assertEquals(listOf(3_000L, 2_000L), scansOf(id).map { it.lastSeen })

        dao.record(student(), card(), scan(uid = "04AA", counter = 103), addCard = false)
        dao.record(student(), card(), scan(uid = "04AA", counter = 100), addCard = false)
        assertEquals(listOf(100, 100, 103, 100), scansOf(id).map { it.counter })
    }

    @Test
    fun `any changed number is a new scan`() = runTest {
        val changes = listOf<(ScanEntity) -> ScanEntity>(
            { it.copy(balanceMonth = "2027-01") },
            { it.copy(balanceMonth = null) },
            { it.copy(lastTransactionDate = "2026-12-22") },
            { it.copy(lastTransactionDate = null) },
            { it.copy(counter = it.counter + 1) },
            { it.copy(cashRsd = 1) },
            { it.copy(cashRsd = null) },
            { it.copy(leftToBuy = null) },
            { it.copy(nextMonth = null) },
            { it.copy(lastTransaction = null) },
        ) + eachMeal.flatMap { raise ->
            listOf<(ScanEntity) -> ScanEntity>(
                { it.copy(balance = raise(it.balance)) },
                { it.copy(leftToBuy = raise(it.leftToBuy!!)) },
                { it.copy(nextMonth = raise(it.nextMonth!!)) },
                { it.copy(lastTransaction = raise(it.lastTransaction!!)) },
            )
        }

        changes.forEachIndexed { number, change ->
            val student = student(index = "$number/24")
            val id = dao.record(student, card(), scan(), addCard = true)!!
            dao.record(student, card(), change(scan()), addCard = false)
            assertEquals(2, scansOf(id).size, "change $number")
        }
    }

    @Test
    fun `the same index at two faculties is two students`() = runTest {
        val agriculture = dao.record(student(faculty = 6), card("agriculture"), scan(), addCard = true)!!
        val law = dao.record(student(faculty = 5), card("law"), scan(), addCard = true)!!
        val belgrade = dao.record(student(profile = "bg", faculty = 6), card("belgrade"), scan(), addCard = true)!!

        assertEquals(3, setOf(agriculture, law, belgrade).size)
        assertEquals(listOf("agriculture", "law", "belgrade"), listOf(agriculture, law, belgrade).map { dao.savedCard(it)?.dump })
    }

    @Test
    fun `a later scan refreshes the name but keeps one that was not read`() = runTest {
        suspend fun nameAfter(firstName: String?): String? {
            dao.record(student().copy(firstName = firstName), card(), scan = null, addCard = true)
            return dao.studentsWithCard().first().single().firstName
        }

        assertEquals("ANA", nameAfter("ANA"))
        assertEquals("ANA", nameAfter(null))
        assertEquals("ANJA", nameAfter("ANJA"))
    }

    @Test
    fun `a later scan refreshes the year of study but keeps one that was not read`() = runTest {
        suspend fun yearAfter(year: Int?, level: String): Pair<Int?, String> {
            dao.record(student().copy(studyYear = year, studyLevel = level), card(), scan = null, addCard = true)
            return dao.studentsWithCard().first().single().let { it.studyYear to it.studyLevel }
        }

        assertEquals(1 to "Postgraduate", yearAfter(1, "Postgraduate"))
        assertEquals(1 to "Postgraduate", yearAfter(null, "Undergraduate")) // the level is only known with the year
        assertEquals(2 to "Undergraduate", yearAfter(2, "Undergraduate"))
    }

    @Test
    fun `the student scanned last comes first even without a new row`() = runTest {
        val first = student(index = "1/24")
        val second = student(index = "2/24")
        suspend fun indexes() = listOf(dao.studentsWithCard(), dao.studentsWithScans()).map { list -> list.first().map { it.studentIndex } }

        dao.record(first, card(readAt = 1_000), scan(seen = 1_000), addCard = true)
        dao.record(second, card(readAt = 2_000), scan(seen = 2_000), addCard = true)
        assertEquals(listOf(listOf("2/24", "1/24"), listOf("2/24", "1/24")), indexes())

        dao.record(first, card(readAt = 3_000), scan(seen = 3_000), addCard = false)
        assertEquals(listOf(listOf("1/24", "2/24"), listOf("1/24", "2/24")), indexes())
    }

    @Test
    fun `deleting a card keeps the scans and stops new ones`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        dao.deleteCard(id)

        assertNull(dao.savedCard(id))
        assertEquals(emptyList(), dao.studentsWithCard().first())
        assertNull(dao.record(student(), card(), scan(counter = 103), addCard = false))
        assertEquals(1, scansOf(id).size)
        assertNull(dao.savedCard(id))

        assertEquals(id, dao.record(student(), card(), scan(counter = 103), addCard = true))
        assertEquals(2, scansOf(id).size)
    }

    @Test
    fun `deleting scans keeps the card`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        dao.deleteScans(id)

        assertEquals(emptyList(), scansOf(id))
        assertEquals(emptyList(), dao.studentsWithScans().first())
        assertEquals(listOf(id), dao.studentsWithCard().first().map { it.id })
        assertNotNull(dao.savedCard(id))
    }

    @Test
    fun `scans started anew replace only those of that student`() = runTest {
        val id = dao.record(student(index = "1/24"), card(), scan(), addCard = true)!!
        dao.record(student(index = "1/24"), card(), scan(counter = 103), addCard = false)
        val other = dao.record(student(index = "2/24"), card(), scan(), addCard = true)!!
        val first = scan(counter = 103).copy(startsEmpty = true)
        dao.startScansAnew(id, first)

        assertEquals(listOf(first.copy(studentId = id)), scansOf(id).map { it.copy(id = 0) })
        assertEquals(1, scansOf(other).size)
        assertNotNull(dao.savedCard(id))
    }

    @Test
    fun `a student left with nothing is removed`() = runTest {
        val other = dao.record(student(index = "2/24"), card("other"), scan(), addCard = true)!!
        val deletes = listOf<suspend (Long) -> Unit>({ dao.deleteCard(it) }, { dao.deleteScans(it) })

        for (order in listOf(deletes, deletes.reversed())) {
            val id = dao.record(student().copy(firstName = "ANA"), card(), scan(), addCard = true)!!
            order.forEach { delete -> delete(id) }

            // A student that was only hidden would come back here with the name it had.
            val again = dao.record(student().copy(firstName = null), card(), scan = null, addCard = true)!!
            assertNull(dao.studentsWithCard().first().single { it.id == again }.firstName)
            dao.deleteCard(again)
        }

        assertEquals(listOf(other), dao.studentsWithCard().first().map { it.id })
        assertEquals(1, scansOf(other).size)
        assertEquals("other", dao.savedCard(other)?.dump)
    }

    @Test
    fun `a dismissed card can be dismissed twice and taken back`() = runTest {
        dao.dismiss(DismissedCardEntity("04AA"))
        dao.dismiss(DismissedCardEntity("04AA"))
        dao.dismiss(DismissedCardEntity("04BB"))
        assertEquals(listOf(true, true, false), listOf("04AA", "04BB", "04CC").map { isDismissed(it) })

        dao.undismiss("04AA")
        assertEquals(listOf(false, true, false), listOf("04AA", "04BB", "04CC").map { isDismissed(it) })
    }

    @Test
    fun `an answer replaces the one before`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        dao.putMonthAnswer(answer(id, month = "2026-11"))
        dao.putMonthAnswer(answer(id, lunch = 4))
        dao.putMonthAnswer(answer(id, lunch = 6))

        assertEquals(listOf(answer(id, month = "2026-11"), answer(id, lunch = 6)), answersOf(id))
    }

    @Test
    fun `a closed question is kept without numbers`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        val closed = answer(id).copy(eaten = null)
        dao.putMonthAnswer(closed)

        assertEquals(listOf(closed), answersOf(id))
    }

    @Test
    fun `deleting the scans deletes the answers`() = runTest {
        val id = dao.record(student(index = "1/24"), card(), scan(), addCard = true)!!
        val other = dao.record(student(index = "2/24"), card(), scan(), addCard = true)!!
        dao.putMonthAnswer(answer(id))
        dao.putMonthAnswer(answer(other))
        dao.deleteScans(id)

        assertEquals(emptyList(), answersOf(id))
        assertEquals(listOf(answer(other)), answersOf(other))
    }

    @Test
    fun `starting the scans anew deletes the answers`() = runTest {
        val id = dao.record(student(index = "1/24"), card(), scan(), addCard = true)!!
        val other = dao.record(student(index = "2/24"), card(), scan(), addCard = true)!!
        dao.putMonthAnswer(answer(id))
        dao.putMonthAnswer(answer(other))
        dao.startScansAnew(id, scan().copy(startsEmpty = true))

        assertEquals(emptyList(), answersOf(id))
        assertEquals(listOf(answer(other)), answersOf(other))
    }

    @Test
    fun `deleting the card keeps the answers of a history`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        dao.putMonthAnswer(answer(id))
        dao.deleteCard(id)

        assertEquals(listOf(answer(id)), answersOf(id))
    }

    @Test
    fun `a day has one number for each meal and the later one wins`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        dao.putDayMeal(dayMeal(id, date = "2026-12-23"))
        dao.putDayMeal(dayMeal(id, meal = "Dinner"))
        dao.putDayMeal(dayMeal(id, count = 2))
        dao.putDayMeal(dayMeal(id, count = 0))

        assertEquals(
            listOf(dayMeal(id, count = 0), dayMeal(id, meal = "Dinner"), dayMeal(id, date = "2026-12-23")),
            entriesOf(id).dayMeals,
        )

        dao.deleteDayMeal(id, "2026-12-22", "Lunch")
        assertEquals(listOf(dayMeal(id, meal = "Dinner"), dayMeal(id, date = "2026-12-23")), entriesOf(id).dayMeals)
    }

    @Test
    fun `undated days have one answer and the later one wins`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        dao.putUndatedAnswer(undatedAnswer(id, lastDay = "2026-12-18"))
        dao.putUndatedAnswer(undatedAnswer(id, firstDay = "2026-12-15"))
        dao.putUndatedAnswer(undatedAnswer(id, lunch = 1))
        dao.putUndatedAnswer(undatedAnswer(id, lunch = 2))

        assertEquals(
            listOf(undatedAnswer(id, lunch = 2), undatedAnswer(id, lastDay = "2026-12-18"), undatedAnswer(id, firstDay = "2026-12-15")),
            entriesOf(id).undatedAnswers,
        )

        dao.deleteUndatedAnswer(id, "2026-12-14", "2026-12-17")
        assertEquals(
            listOf(undatedAnswer(id, lastDay = "2026-12-18"), undatedAnswer(id, firstDay = "2026-12-15")),
            entriesOf(id).undatedAnswers,
        )
    }

    @Test
    fun `a meal of a day has one note and the later one wins`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        dao.putNote(note(id, date = "2026-12-23"))
        dao.putNote(note(id, meal = "Dinner"))
        dao.putNote(note(id, text = "Beans"))
        dao.putNote(note(id, text = "Fish"))

        assertEquals(
            listOf(note(id, text = "Fish"), note(id, meal = "Dinner"), note(id, date = "2026-12-23")),
            entriesOf(id).notes,
        )

        dao.deleteNote(id, "2026-12-22", "Lunch")
        assertEquals(listOf(note(id, meal = "Dinner"), note(id, date = "2026-12-23")), entriesOf(id).notes)
    }

    @Test
    fun `recording a scan and saving the card again keep what the student entered`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        enter(id)

        dao.record(student().copy(firstName = "ANJA"), card("new"), scan(counter = 103), addCard = false)
        dao.save(student(), card("newer"), scan(counter = 106), cardUid = "04AA")

        assertEquals(3, scansOf(id).size)
        assertEquals(Entries(listOf(dayMeal(id)), listOf(undatedAnswer(id)), listOf(note(id))), entriesOf(id))
    }

    @Test
    fun `deleting the scans deletes what the student entered`() = runTest {
        val id = dao.record(student(index = "1/24"), card(), scan(), addCard = true)!!
        val other = dao.record(student(index = "2/24"), card(), scan(), addCard = true)!!
        enter(id)
        enter(other)
        val others = entriesOf(other)
        dao.deleteScans(id)

        assertEquals(Entries(emptyList(), emptyList(), emptyList()), entriesOf(id))
        assertEquals(others, entriesOf(other))
    }

    @Test
    fun `starting the scans anew deletes what the student entered`() = runTest {
        val id = dao.record(student(index = "1/24"), card(), scan(), addCard = true)!!
        val other = dao.record(student(index = "2/24"), card(), scan(), addCard = true)!!
        enter(id)
        enter(other)
        val others = entriesOf(other)
        dao.startScansAnew(id, scan().copy(startsEmpty = true))

        assertEquals(Entries(emptyList(), emptyList(), emptyList()), entriesOf(id))
        assertEquals(others, entriesOf(other))
    }

    @Test
    fun `deleting the card keeps what the student entered`() = runTest {
        val id = dao.record(student(), card(), scan(), addCard = true)!!
        enter(id)
        dao.deleteCard(id)

        assertEquals(Entries(listOf(dayMeal(id)), listOf(undatedAnswer(id)), listOf(note(id))), entriesOf(id))
    }

    @Test
    fun `deleting the scans never shows them without their answers`() = runTest {
        assertReadWhole { dao.deleteScans(it) }
    }

    @Test
    fun `starting the scans anew never shows the old ones without their answers`() = runTest {
        assertReadWhole { dao.startScansAnew(it, scan().copy(startsEmpty = true)) }
    }

    /**
     * Collects a history while [write] changes it: it is read as it was before or as it is after, nothing between.
     * Tried many times, since two queries would show the half written only when they answer far enough apart.
     */
    private suspend fun assertReadWhole(write: suspend (Long) -> Unit) = repeat(100) { number ->
        val id = dao.record(student(index = "$number/24"), card(), scan(), addCard = true)!!
        dao.putMonthAnswer(answer(id))
        enter(id)
        val before = dao.history(id).first()
        val seen = mutableListOf<StudentHistoryRow>()
        dao.history(id)
            .onEach {
                seen += it
                if (seen.size == 1) write(id)
            }
            .first {
                it.scans != before.scans && it.answers != before.answers && it.dayMeals != before.dayMeals &&
                    it.undatedAnswers != before.undatedAnswers && it.notes != before.notes
            }

        assertEquals(listOf(before, dao.history(id).first()), seen.distinct())
    }

    private suspend fun scansOf(studentId: Long) = dao.history(studentId).first().scans

    private suspend fun answersOf(studentId: Long) = dao.history(studentId).first().answers

    private suspend fun entriesOf(studentId: Long) =
        dao.history(studentId).first().let { Entries(it.dayMeals, it.undatedAnswers, it.notes) }

    /** One row in each of the tables for what a student enters. */
    private suspend fun enter(studentId: Long) {
        dao.putDayMeal(dayMeal(studentId))
        dao.putUndatedAnswer(undatedAnswer(studentId))
        dao.putNote(note(studentId))
    }

    private suspend fun isDismissed(cardUid: String) = dao.cardStatus("ns", 1, "1/22", cardUid).first().isDismissed

    /** Each raises one meal, so every meal column is tried on its own. */
    private val eachMeal = listOf<(MealColumns) -> MealColumns>(
        { it.copy(breakfast = it.breakfast + 1) },
        { it.copy(lunch = it.lunch + 1) },
        { it.copy(dinner = it.dinner + 1) },
    )

    private fun student(profile: String = "ns", faculty: Int = 6, index: String = "123/24") = StudentEntity(
        profileId = profile,
        facultyId = faculty,
        studentIndex = index,
        firstName = "PETAR",
        lastName = "PETROVIĆ",
        studyYear = 2,
        studyLevel = "Undergraduate",
    )

    private fun answer(studentId: Long, month: String = "2026-12", lunch: Int = 5) =
        MonthAnswerEntity(studentId, month, MealColumns(breakfast = 0, lunch = lunch, dinner = 2))

    private fun dayMeal(studentId: Long, date: String = "2026-12-22", meal: String = "Lunch", count: Int = 1) =
        DayMealEntity(studentId, date, meal, count)

    private fun undatedAnswer(studentId: Long, firstDay: String = "2026-12-14", lastDay: String = "2026-12-17", lunch: Int = 5) =
        UndatedAnswerEntity(studentId, firstDay, lastDay, MealColumns(breakfast = 0, lunch = lunch, dinner = 2))

    private fun note(studentId: Long, date: String = "2026-12-22", meal: String = "Lunch", text: String = "Soup") =
        MealNoteEntity(studentId, date, meal, text)

    private data class Entries(
        val dayMeals: List<DayMealEntity>,
        val undatedAnswers: List<UndatedAnswerEntity>,
        val notes: List<MealNoteEntity>,
    )

    /** The student id is filled in by [HistoryDao.record]. */
    private fun card(dump: String = "{}", readAt: Long = 1_000L) = SavedCardEntity(studentId = 0, readAt = readAt, dump = dump)

    private fun scan(uid: String = "04AA", counter: Int = 100, seen: Long = 1_000L) = ScanEntity(
        studentId = 0,
        cardUid = uid,
        firstSeen = seen,
        lastSeen = seen,
        balanceMonth = "2026-12",
        lastTransactionDate = "2026-12-21",
        counter = counter,
        cashRsd = 250,
        balance = MealColumns(breakfast = 3, lunch = 14, dinner = 9),
        leftToBuy = MealColumns(breakfast = 28, lunch = 17, dinner = 22),
        nextMonth = MealColumns(breakfast = 1, lunch = 2, dinner = 3),
        lastTransaction = MealColumns(breakfast = 0, lunch = 1, dinner = 1),
    )
}
