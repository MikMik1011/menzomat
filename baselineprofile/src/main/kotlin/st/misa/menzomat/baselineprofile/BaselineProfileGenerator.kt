package st.misa.menzomat.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the code the app runs as it starts, on the card screen and in Settings, for the baseline profile. Runs
 * against `st.misa.menzomat.profile`, a separate app with no card stored, so it needs no card and no NFC. Generate with
 * `./gradlew :androidApp:generateReleaseBaselineProfile` while the phone is unlocked.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = InstrumentationRegistry.getArguments().getString("targetAppId") ?: "st.misa.menzomat.profile",
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait()

        val settings = By.desc(Pattern.compile("Podešavanja|Settings"))
        device.wait(Until.hasObject(settings), TIMEOUT_MS)
        device.findObject(settings)?.click() ?: return@collect
        device.waitForIdle()
        // Settings scrolls; fling down and back to run its list and the top bar's scroll tint.
        device.findObject(By.scrollable(true))?.let { list ->
            list.fling(Direction.DOWN)
            list.fling(Direction.UP)
        }
        device.pressBack()
        device.wait(Until.hasObject(settings), TIMEOUT_MS)
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
