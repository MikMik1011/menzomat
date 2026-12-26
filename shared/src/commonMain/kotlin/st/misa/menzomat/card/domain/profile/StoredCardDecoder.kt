package st.misa.menzomat.card.domain.profile

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.core.domain.desfire.CardDump

/** A dump run through the profile selection. */
sealed interface DecodedDump {
    val dump: CardDump

    data class Recognized(override val dump: CardDump, val resolution: Resolution.Resolved, val card: StudentCard) : DecodedDump

    data class Unrecognized(override val dump: CardDump, val resolution: Resolution.Unrecognized) : DecodedDump
}

/** The stored card as the app shows it; [decoded] is null until a card has been read. */
data class StoredCard(val selection: ProfileSelection, val decoded: DecodedDump?)

/**
 * Decodes [card] with the user's profile selection. The app and the home-screen widget both use it, so a card looks the
 * same in both.
 */
class StoredCardDecoder(
    card: Flow<CardDump?>,
    settings: SettingsRepository,
    private val resolver: ProfileResolver,
) {
    val storedCard: Flow<StoredCard> = combine(
        // The last card read and the settings share one store, so every settings write sends the same dump again.
        card.distinctUntilChanged(),
        settings.settings.map { it.selection }.distinctUntilChanged(),
    ) { dump, selection -> StoredCard(selection, dump?.let { decode(it, selection) }) }

    fun decode(dump: CardDump, selection: ProfileSelection): DecodedDump =
        when (val resolution = resolver.resolve(dump, selection)) {
            is Resolution.Resolved -> DecodedDump.Recognized(dump, resolution, resolution.profile.decode(dump))
            is Resolution.Unrecognized -> DecodedDump.Unrecognized(dump, resolution)
        }
}
