package st.misa.menzomat

import android.app.Activity
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import androidx.core.content.IntentCompat
import org.koin.android.ext.android.inject
import st.misa.menzomat.card.data.nfc.CardTapReader

/**
 * Where Android sends a card tapped while the app is closed. A card the app knows opens the app, which finds the
 * read already going on, and any other card leaves the user where they were.
 *
 * It decides and finishes inside [onCreate], so it never has a window (`Theme.NoDisplay` requires that). Even an
 * invisible window is not invisible: Android animates it opening and closing over the home screen.
 *
 * Disabled until the user turns on opening on a card tap in Settings. `res/xml/card_tap_tech.xml` keeps bank cards out.
 */
class CardTapActivity : Activity() {
    private val reader: CardTapReader by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tag = IntentCompat.getParcelableExtra(intent, NfcAdapter.EXTRA_TAG, Tag::class.java)
        if (savedInstanceState == null && intent.action == NfcAdapter.ACTION_TECH_DISCOVERED && tag != null) {
            if (reader.startReading(tag)) openApp()
        }
        finish()
    }

    /**
     * Always on the card screen and never as a second copy: an app already running drops what was open on top of it,
     * a file picker included. Not the launcher's intent, because for that one Android first shows a picture of the
     * app as it was left, so Settings would flash by. It skips the picture only for another intent that has extras.
     */
    private fun openApp() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_CARD_TAP, true),
        )
    }
}
