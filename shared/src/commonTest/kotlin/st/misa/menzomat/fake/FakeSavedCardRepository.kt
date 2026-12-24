package st.misa.menzomat.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.repository.CardStatus
import st.misa.menzomat.history.domain.repository.SavedCardRepository

class FakeSavedCardRepository : SavedCardRepository {
    /** Who a card belongs to, by its uid. A card that is not in here is not eligible. */
    val owners = mutableMapOf<String, SavedStudent>()

    /** The copy of every saved card, by student id. */
    val copies = MutableStateFlow<Map<Long, CardDump>>(emptyMap())
    val dismissed = MutableStateFlow<Set<String>>(emptySet())

    /** Reads that miss something, so nobody knows whose card it is. */
    val notEligible = mutableSetOf<CardDump>()

    /** Students whose copy cannot be read. */
    val damaged = mutableSetOf<Long>()

    override val cards: Flow<List<SavedStudent>> = copies.map { copies ->
        copies.values.sortedByDescending { it.readAtEpochMillis }.map { owners.getValue(it.uid) }
    }

    override val lastRead: Flow<CardDump?> = copies.map { copies ->
        copies.filterKeys { it !in damaged }.values.maxByOrNull { it.readAtEpochMillis }
    }

    override fun statusOf(dump: CardDump): Flow<CardStatus> = combine(copies, dismissed) { copies, dismissed ->
        val owner = owners[dump.uid].takeIf { dump !in notEligible }
        when {
            owner == null -> CardStatus.NotEligible
            owner.id in copies -> CardStatus.Saved(owner.id)
            else -> CardStatus.NotSaved(owner.key, owner.details, isNoticeDismissed = dump.uid in dismissed)
        }
    }

    override suspend fun save(dump: CardDump) {
        val owner = owners[dump.uid]?.takeIf { dump !in notEligible } ?: return
        copies.update { it + (owner.id to dump) }
        dismissed.update { it - dump.uid }
    }

    override suspend fun dismissNotice(cardUid: String) = dismissed.update { it + cardUid }

    override suspend fun cardOf(studentId: Long): CardDump? = copies.value[studentId]?.takeIf { studentId !in damaged }

    override suspend fun deleteCard(dump: CardDump) {
        val owner = owners[dump.uid] ?: return
        copies.update { it - owner.id }
    }
}
