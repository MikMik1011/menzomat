package st.misa.menzomat.history.domain

import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.card.domain.profile.Resolution
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.history.domain.model.CardSnapshot
import st.misa.menzomat.history.domain.model.ScanNumbers
import st.misa.menzomat.history.domain.model.StudentDetails
import st.misa.menzomat.history.domain.model.StudentKey
import kotlin.time.Instant

/** Reads who a card belongs to and its numbers, with the detected profile, never a forced one. */
class CardSnapshotReader(private val resolver: ProfileResolver) {
    /** Null for a card that is not eligible: it can be neither saved nor have a history. */
    fun snapshotOf(dump: CardDump): CardSnapshot? {
        val resolution = resolver.resolve(dump, ProfileSelection.Auto) as? Resolution.Resolved ?: return null
        // Every city scores an unknown city code the same, and the city is part of the key, so a tie is not eligible.
        val runnerUp = resolution.candidates.getOrNull(1)
        if (runnerUp != null && runnerUp.score >= resolution.score) return null

        // Read from the blanked copy, so a damaged name file cannot put the national id into the details.
        val kept = resolution.profile.withoutNationalId(dump)
        val card = resolution.profile.decode(kept)
        val institution = card.institution ?: return null
        val facultyId = institution.faculty?.id ?: return null
        val index = institution.studentId ?: return null
        val balance = card.meals ?: return null
        val counter = card.transactionCounter ?: return null

        return CardSnapshot(
            key = StudentKey(resolution.profile.id, facultyId, index),
            details = StudentDetails(
                // An empty name counts as not read, so it never replaces a saved one.
                firstName = card.holder?.firstName?.ifEmpty { null },
                lastName = card.holder?.lastName?.ifEmpty { null },
                studyYear = institution.studyYear,
                studyLevel = institution.studyLevel,
            ),
            readAt = Instant.fromEpochMilliseconds(dump.readAtEpochMillis),
            numbers = ScanNumbers(
                cardUid = dump.uid,
                balanceMonth = card.balanceMonth,
                balance = balance,
                leftToBuy = card.mealsLeftToBuy,
                nextMonth = card.nextMonthMeals,
                counter = counter,
                lastTransactionDate = card.lastTransaction?.date,
                lastTransactionMeals = card.lastTransaction?.mealsEaten,
                cashRsd = card.cashBalanceRsd,
            ),
            card = kept,
        )
    }
}
