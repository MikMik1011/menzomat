package st.misa.menzomat.history.domain

import st.misa.menzomat.card.data.profile.studentcenter.StudentCenterLayout
import st.misa.menzomat.card.data.profile.studentcenter.StudentCenterProfile
import st.misa.menzomat.card.data.profile.studentcenter.StudentCenters
import st.misa.menzomat.card.data.profile.studentcenter.cardDump
import st.misa.menzomat.card.data.profile.studentcenter.currentCard
import st.misa.menzomat.card.data.profile.studentcenter.padded
import st.misa.menzomat.card.data.profile.studentcenter.text
import st.misa.menzomat.card.data.profile.studentcenter.with
import st.misa.menzomat.card.data.profile.studentcenter.withCity
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.StudyLevel
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.AppDump
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.core.domain.desfire.toJson
import st.misa.menzomat.history.domain.model.StudentDetails
import st.misa.menzomat.history.domain.model.StudentKey
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class CardSnapshotReaderTest {
    private val ns = StudentCenterProfile(StudentCenters.NoviSad)
    private val reader = CardSnapshotReader(
        ProfileResolver(ProfileRegistry(StudentCenters.all.map(::StudentCenterProfile))),
    )

    /** Made up. */
    private val id = "0101990123456"

    private fun cardWithNames(file: String) = cardDump(currentCard.with(0 to padded(file, 256)))

    private fun CardDump.nameFile(): ByteArray = assertNotNull(apps.single().file(StudentCenterLayout.HOLDER)?.data)

    @Test
    fun `a readable card gives its student and numbers`() {
        val dump = cardDump(currentCard)
        val snapshot = assertNotNull(reader.snapshotOf(dump))

        assertEquals(StudentKey("ns", 4, "209/22"), snapshot.key)
        assertEquals(StudentDetails("ANA", "ANIC", 4, StudyLevel.Undergraduate), snapshot.details)
        assertEquals(Instant.fromEpochMilliseconds(dump.readAtEpochMillis), snapshot.readAt)
        assertEquals(dump.uid, snapshot.numbers.cardUid)
        assertEquals(YearMonth(2026, 10), snapshot.numbers.balanceMonth)
        assertEquals(MealBalance(1, 0, 0), snapshot.numbers.balance)
        assertEquals(MealBalance(30, 31, 29), snapshot.numbers.leftToBuy)
        assertEquals(MealBalance.NONE, snapshot.numbers.nextMonth)
        assertEquals(991, snapshot.numbers.counter)
        assertEquals(LocalDate(2026, 10, 1), snapshot.numbers.lastTransactionDate)
        assertEquals(MealBalance(0, 0, 2), snapshot.numbers.lastTransactionMeals)
        assertEquals(48, snapshot.numbers.cashRsd)
    }

    @Test
    fun `a card without a readable index faculty meals or counter is not eligible`() {
        for (file in listOf(7, 2, 3)) {
            assertNull(reader.snapshotOf(cardDump(currentCard.with(file to null))), "file $file")
        }
        assertNull(reader.snapshotOf(cardDump(currentCard.with(7 to padded("040300", 22)))), "empty index")
    }

    @Test
    fun `a card of a faculty the app has no name for is eligible`() {
        val snapshot = assertNotNull(reader.snapshotOf(cardDump(currentCard.with(7 to padded("630306 3230392f3232", 22)))))
        assertEquals(StudentKey("ns", 99, "209/22"), snapshot.key)
    }

    @Test
    fun `a card of an unknown city is not eligible`() {
        assertNull(reader.snapshotOf(cardDump(currentCard.withCity(0x09))))
        assertNull(reader.snapshotOf(cardDump(currentCard.with(1 to null))), "unreadable city")
    }

    @Test
    fun `an unrecognized card is not eligible`() {
        assertNull(reader.snapshotOf(CardDump("04AA", 0, listOf(AppDump(Aid(0x123456))))))
    }

    @Test
    fun `a missing last transaction still leaves a card eligible`() {
        val snapshot = assertNotNull(reader.snapshotOf(cardDump(currentCard.with(4 to null))))
        assertNull(snapshot.numbers.lastTransactionDate)
        assertNull(snapshot.numbers.lastTransactionMeals)
    }

    @Test
    fun `the card kept has no national id and decodes the same`() {
        val dump = cardWithNames(text("ANA") + text("ANIC") + text(id))
        val kept = assertNotNull(reader.snapshotOf(dump)).card

        assertFalse(id.encodeToByteArray().toHexString() in kept.toJson())
        assertEquals(padded(text("ANA") + text("ANIC"), 256), kept.nameFile().toHexString())
        assertEquals(ns.decode(dump), ns.decode(kept))
        assertEquals(ns.score(dump), ns.score(kept))
    }

    @Test
    fun `the national id is blanked under either application id`() {
        for (aid in listOf(Aid(0x00000D), Aid(0x0D0000))) {
            val files = currentCard.with(0 to padded(text("ANA") + text("ANIC") + text(id), 256))
            val kept = ns.withoutNationalId(cardDump(files, aid = aid))
            assertEquals(padded(text("ANA") + text("ANIC"), 256), kept.nameFile().toHexString())
        }
    }

    @Test
    fun `an empty name keeps the other one and no national id`() {
        for ((first, last) in listOf("" to "ANIC", "ANA" to "", "" to "")) {
            val dump = cardWithNames(text(first) + text(last) + text(id))
            val snapshot = assertNotNull(reader.snapshotOf(dump))

            assertEquals(first.ifEmpty { null }, snapshot.details.firstName)
            assertEquals(last.ifEmpty { null }, snapshot.details.lastName)
            assertEquals(padded(text(first) + text(last), 256), snapshot.card.nameFile().toHexString())
        }
    }

    @Test
    fun `a name file that cannot be read is blanked whole`() {
        val files = listOf(
            // The second name runs past the end of the file, so only the first one can be read.
            text("ANA") + "ff" + id.encodeToByteArray().toHexString(),
            // The first name runs past the end of the file.
            "ff" + id.encodeToByteArray().toHexString(),
            // The last name is not there at all, and the national id stands in its place.
            text("ANA") + text(id),
        )
        for (file in files) {
            val kept = ns.withoutNationalId(cardWithNames(file))
            assertEquals("00".repeat(256), kept.nameFile().toHexString(), file)
        }
    }

    @Test
    fun `a missing last name does not let the national id stand in for it`() {
        val snapshot = assertNotNull(reader.snapshotOf(cardWithNames(text("ANA") + text(id))))

        assertEquals(StudentDetails(null, null, 4, StudyLevel.Undergraduate), snapshot.details)
    }

    @Test
    fun `no damaged name length leaves a byte of the national id`() {
        val intact = padded(text("ANA") + text("ANIC") + text(id), 256)
        val lengthPositions = listOf(0, 4)
        for (position in lengthPositions) {
            for (length in 0..255) {
                val damaged = intact.replaceRange(position * 2, position * 2 + 2, length.toString(16).padStart(2, '0'))
                val dump = cardWithNames(damaged)
                val kept = ns.withoutNationalId(dump).nameFile()
                val details = assertNotNull(reader.snapshotOf(dump)).details
                val names = listOfNotNull(details.firstName, details.lastName)

                assertEquals(256, kept.size)
                assertTrue(kept.none { it.toInt().toChar() in '0'..'9' }, "length $length at $position")
                assertTrue(names.none { name -> name.any { it in '0'..'9' } }, "length $length at $position in a name")
            }
        }
    }
}
