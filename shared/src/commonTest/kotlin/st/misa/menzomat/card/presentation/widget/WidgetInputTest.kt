package st.misa.menzomat.card.presentation.widget

import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.card.domain.profile.StoredCardDecoder
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.AppDump
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.fake.FakeCardRepository
import st.misa.menzomat.fake.FakeSettingsRepository
import st.misa.menzomat.fake.StubProfile
import kotlin.test.Test
import kotlin.test.assertEquals

class WidgetInputTest {
    private val repository = FakeCardRepository()
    private val settings = FakeSettingsRepository()
    private val decoder = StoredCardDecoder(repository, settings, ProfileResolver(ProfileRegistry(listOf(StubProfile("a", 80)))))

    @Test
    fun `the widget is redrawn when the card the theme or wallpaper colors change`() = runTest {
        val seen = mutableListOf<WidgetInput>()
        widgetInputs(decoder, settings).onEach { seen += it }.launchIn(backgroundScope)
        testScheduler.runCurrent()
        repository.dump.value = CardDump("04AA", 0, listOf(AppDump(Aid(13))))
        testScheduler.runCurrent()
        settings.setThemeMode(ThemeMode.Dark)
        testScheduler.runCurrent()
        settings.setUseDynamicColor(true)
        testScheduler.runCurrent()

        assertEquals(4, seen.size)
        assertEquals(ThemeMode.Dark, seen.last().themeMode)
        assertEquals(true, seen.last().useDynamicColor)
    }

    @Test
    fun `the same card stored again does not redraw the widget`() = runTest {
        val dump = CardDump("04AA", 0, listOf(AppDump(Aid(13))))
        repository.dump.value = dump
        val seen = mutableListOf<WidgetInput>()
        widgetInputs(decoder, settings).onEach { seen += it }.launchIn(backgroundScope)
        testScheduler.runCurrent()
        repository.dump.value = dump.copy()
        testScheduler.runCurrent()
        settings.setThemeMode(ThemeMode.System)
        testScheduler.runCurrent()

        assertEquals(1, seen.size)
    }
}
