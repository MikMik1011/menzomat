package st.misa.menzomat

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.koin.android.ext.android.inject
import st.misa.menzomat.card.data.nfc.AndroidNfcReader
import st.misa.menzomat.ui.platform.PlatformServices
import st.misa.menzomat.ui.platform.androidPlatformServices
import st.misa.menzomat.widget.receiverOf

class MainActivity : ComponentActivity() {
    private val nfcReader: AndroidNfcReader by inject()

    private lateinit var platform: PlatformServices

    /** How many card taps brought this activity back; each one returns the UI to the card screen. */
    private var cardTaps by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After a card tap or a widget opened the app, Android takes the launcher icon for something new and would put
        // a second copy on top of an open file picker. Without it the app comes back as it was left.
        if (!isTaskRoot && intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            finish()
            return
        }
        enableEdgeToEdge()
        cardTaps = savedInstanceState?.getInt(CARD_TAPS) ?: 0
        platform = androidPlatformServices(this, CardTapActivity::class.java, ::receiverOf)
        setContent {
            MenzomatApp(
                platform = platform,
                cardTaps = cardTaps,
                onDarkTheme = { dark ->
                    // The system bars follow the app's own theme setting, not just the system's.
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                        navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    )
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_CARD_TAP, false)) cardTaps++
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(CARD_TAPS, cardTaps)
    }

    // Reader mode only works while this activity is in the foreground.
    override fun onResume() {
        super.onResume()
        nfcReader.enable(this)
    }

    override fun onPause() {
        nfcReader.disable(this, opensOnTap = platform.cardTapOpening.isEnabled)
        super.onPause()
    }

    companion object {
        /** Set by [CardTapActivity] on the intent that opens the app. */
        const val EXTRA_CARD_TAP = "st.misa.menzomat.CARD_TAP"
        private const val CARD_TAPS = "cardTaps"
    }
}
