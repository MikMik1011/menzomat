package st.misa.menzomat.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import st.misa.menzomat.card.domain.model.AppSettings
import st.misa.menzomat.card.domain.model.MealSchedule
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.ScanEvent
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.card.domain.profile.CardProfile
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.card.domain.nfc.NfcReader
import st.misa.menzomat.card.domain.nfc.NfcTag
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.Transceiver

class FakeNfcReader : NfcReader {
    override val status: StateFlow<NfcStatus> = MutableStateFlow(NfcStatus.Ready)
    val tagFlow = MutableSharedFlow<NfcTag>()
    override val tags: Flow<NfcTag> = tagFlow
}

class FakeTag(
    override val uid: String = "04AABBCC",
    private val behaviour: suspend (suspend (Transceiver) -> Any?) -> Any?,
) : NfcTag {
    @Suppress("UNCHECKED_CAST")
    override suspend fun <T> useTransceiver(block: suspend (Transceiver) -> T): T =
        behaviour { block(it) } as T

    companion object {
        fun withCard(card: Transceiver) = FakeTag { run -> run(card) }
        fun failing(error: Throwable) = FakeTag { throw error }
    }
}

val canteenAid = Aid(0x00000D)

fun canteenCard(): FakeDesfireCard = FakeDesfireCard(
    mapOf(
        Aid.PICC to emptyMap(),
        canteenAid to mapOf(1 to FakeDesfireCard.FakeFile.Data(type = 1, bytes = byteArrayOf(2, 1, 0x1F))),
    ),
)

class FakeCardRepository(dump: CardDump? = null) : CardRepository {
    override val nfcStatus: StateFlow<NfcStatus> = MutableStateFlow(NfcStatus.Ready)
    override val scans: Flow<ScanEvent> = emptyFlow()
    val dump = MutableStateFlow(dump)
    private val writes = MutableStateFlow(0)

    /** Like the real store on any write to it, settings included: the same dump is sent again. */
    override val lastDump: Flow<CardDump?> = combine(this.dump, writes) { dump, _ -> dump }
    override suspend fun readTapped(tag: NfcTag, onRecognized: () -> Unit) = Unit
    override suspend fun replaceLastDump(shown: CardDump?, by: CardDump?): Boolean = dump.compareAndSet(shown, by)

    fun show(dump: CardDump) { this.dump.value = dump }
    fun storeAgain() = writes.update { it + 1 }
}

class FakeSettingsRepository(settings: AppSettings = AppSettings()) : SettingsRepository {
    val state = MutableStateFlow(settings)
    private val writes = MutableStateFlow(0)

    /** Like the real store, a write sends the settings again even when they did not change ([writeAgain]). */
    override val settings: Flow<AppSettings> = combine(state, writes) { settings, _ -> settings }

    fun writeAgain() = writes.update { it + 1 }
    override suspend fun setSelection(selection: ProfileSelection) = state.update { it.copy(selection = selection) }
    override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
    override suspend fun setUseDynamicColor(enabled: Boolean) = state.update { it.copy(useDynamicColor = enabled) }
    override suspend fun setHistoryOn(isOn: Boolean) =
        state.update { it.copy(isHistoryOn = isOn, isHistoryReminderDue = isOn) }
    override suspend fun dismissHistoryReminder() = state.update { it.copy(isHistoryReminderDue = false) }
}

/** A profile that decodes every dump to a card numbered after itself. */
class StubProfile(
    override val id: String,
    private val score: Int,
    override val mealSchedule: MealSchedule? = null,
    private val card: StudentCard = StudentCard(cardNumber = "decoded-by-$id"),
    override val carriesMealsOver: Boolean = false,
    override val hasTenDayPeriods: Boolean = false,
    override val nextMonthOnSaleFrom: Int? = null,
) : CardProfile {
    override val displayName = "University $id"
    override val shortName = id.uppercase()
    override val applicationIds = setOf(canteenAid)
    override fun score(dump: CardDump) = score
    override fun decode(dump: CardDump) = card
    override fun withoutNationalId(dump: CardDump) = dump
}
