package st.misa.menzomat.ui.platform

import android.app.Activity
import android.appwidget.AppWidgetProvider
import kotlin.test.Test
import kotlin.test.assertFalse

class AndroidWidgetPinnerTest {
    /** The stubbed Android of these tests has no widget manager, like a phone without home-screen widgets. */
    private val pinner = AndroidWidgetPinner(Activity()) { AppWidgetProvider::class.java }

    @Test
    fun `a phone without widgets offers none`() {
        assertFalse(pinner.isSupported)
        assertFalse(pinner.pin(PinnableWidget.NextMeal))
    }
}
