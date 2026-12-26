package st.misa.menzomat.card.domain.profile

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest
import st.misa.menzomat.card.domain.model.AppSettings
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.AppDump
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.fake.FakeCardRepository
import st.misa.menzomat.fake.FakeSettingsRepository
import st.misa.menzomat.fake.StubProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class StoredCardDecoderTest {
    private val dump = CardDump("04AA", 0, listOf(AppDump(Aid(13))))
    private val repository = FakeCardRepository()
    private val settings = FakeSettingsRepository()

    private fun decoder(vararg profiles: CardProfile) =
        StoredCardDecoder(repository.lastDump, settings, ProfileResolver(ProfileRegistry(profiles.toList())))

    @Test
    fun `nothing is decoded before a card is stored`() = runTest {
        val stored = decoder(StubProfile("a", 80)).storedCard.first()
        assertNull(stored.decoded)
        assertEquals(ProfileSelection.Auto, stored.selection)
    }

    @Test
    fun `the stored card is decoded by the best profile`() = runTest {
        repository.dump.value = dump
        val decoded = assertIs<DecodedDump.Recognized>(decoder(StubProfile("a", 30), StubProfile("b", 80)).storedCard.first().decoded)
        assertEquals("b", decoded.resolution.profile.id)
        assertEquals("decoded-by-b", decoded.card.cardNumber)
        assertEquals(dump, decoded.dump)
    }

    @Test
    fun `a forced profile decodes the stored card`() = runTest {
        repository.dump.value = dump
        settings.state.value = AppSettings(selection = ProfileSelection.Manual("a"))
        val stored = decoder(StubProfile("a", 30), StubProfile("b", 80)).storedCard.first()
        assertEquals(ProfileSelection.Manual("a"), stored.selection)
        assertEquals("decoded-by-a", assertIs<DecodedDump.Recognized>(stored.decoded).card.cardNumber)
    }

    @Test
    fun `a card no profile recognizes stays unrecognized`() = runTest {
        repository.dump.value = dump
        assertIs<DecodedDump.Unrecognized>(decoder(StubProfile("a", 0)).storedCard.first().decoded)
    }

    @Test
    fun `changing the theme does not decode the card again`() = runTest {
        repository.dump.value = dump
        val seen = mutableListOf<StoredCard>()
        decoder(StubProfile("a", 80)).storedCard.onEach { seen += it }.launchIn(backgroundScope)
        testScheduler.runCurrent()
        settings.setThemeMode(ThemeMode.Dark)
        repository.storeAgain()
        testScheduler.runCurrent()
        settings.setSelection(ProfileSelection.Manual("a"))
        testScheduler.runCurrent()
        assertEquals(listOf(ProfileSelection.Auto, ProfileSelection.Manual("a")), seen.map { it.selection })
    }
}
