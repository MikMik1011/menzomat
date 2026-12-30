package st.misa.menzomat.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize

/**
 * The real size each placed widget was last shown at for each size sent to the launcher, saved so it outlives the
 * app's process. Where the launcher's grid is learned, every sent size is already a real one; this covers the rest:
 * before it is learned, on the lock screen, in landscape and on launchers with uneven cells. Kept per widget, because
 * a widget always stays on one launcher (or the lock screen), and sizes differ between them. Each sent size drawn for
 * the size it was shown at before, the launcher's instant switch on a resize is already right instead of being
 * redrawn a moment later.
 */
internal class WidgetSizeMemory(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    /**
     * Remembers [realSizes], what the launcher (or the lock screen, [isOnLockScreen]) reports for [appWidgetId] now, and
     * returns the real size of each breakpoint.
     */
    fun rememberRealSizes(appWidgetId: Int, realSizes: List<DpSize>, isOnLockScreen: Boolean): Map<DpSize, DpSize> {
        val key = key(appWidgetId)
        val saved = preferences.getString(key, null)
        val realSizeByBreakpoint =
            mergeRealSizes(decodeSizes(saved.orEmpty()), realSizes, WidgetBreakpoints.toSet(), WidgetBreakpoints.exact, isOnLockScreen)
        val encoded = encodeSizes(realSizeByBreakpoint)
        if (encoded != saved) preferences.edit().putString(key, encoded).apply()
        return realSizeByBreakpoint
    }

    fun forget(appWidgetIds: IntArray) {
        val editor = preferences.edit()
        appWidgetIds.forEach { editor.remove(key(it)) }
        editor.apply()
    }

    private fun key(appWidgetId: Int) = "$PREFIX$appWidgetId"

    companion object {
        private const val PREFERENCES = "widget_sizes"
        private const val PREFIX = "widget_"

        /** The widgets whose sizes are remembered: every widget that has been drawn and not removed since. */
        fun placedWidgets(context: Context): List<Int> =
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).all.keys
                .filter { it.startsWith(PREFIX) }
                .mapNotNull { it.removePrefix(PREFIX).toIntOrNull() }
    }
}
