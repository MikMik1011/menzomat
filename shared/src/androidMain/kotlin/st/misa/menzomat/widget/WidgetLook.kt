package st.misa.menzomat.widget

import android.app.UiModeManager
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.toArgb
import st.misa.menzomat.ui.platform.systemContrastLevel

/**
 * What the widget's look comes from besides the app's settings: the system contrast, the wallpaper colors, the font
 * size (the launcher draws the text larger itself, but in a layout made for the size before) and, before Android 12
 * (where the launcher does not switch the colors itself), light or dark mode. Android tells an app that is not running
 * about none of these, so the look the widgets were drawn in is saved and compared when the app starts; while it runs,
 * it is followed as it changes.
 */
internal object WidgetLook {
    private const val PREFERENCES = "widget_look"
    private const val DRAWN_IN = "drawn_in"

    /** Notes the look now; true when it differs from the one noted before, so the widgets need redrawing. */
    fun changedSinceDrawn(context: Context): Boolean {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val now = current(context)
        val before = preferences.getString(DRAWN_IN, null)
        if (now == before) return false
        preferences.edit().putString(DRAWN_IN, now).apply()
        return before != null
    }

    /** Calls [onChange] whenever the look changes while the app runs. Call once, on the main thread. */
    fun follow(context: Context, onChange: () -> Unit) {
        fun check() {
            if (changedSinceDrawn(context)) onChange()
        }
        // Wallpaper colors, the font size and light or dark mode reach the app as a configuration change.
        context.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) = check()

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = Unit
        })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            context.getSystemService(UiModeManager::class.java).addContrastChangeListener(context.mainExecutor) { check() }
        }
    }

    private fun current(context: Context): String = buildList {
        add(systemContrastLevel(context).name)
        add(context.resources.configuration.fontScale.toString())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(dynamicLightColorScheme(context).primaryContainer.toArgb().toString())
            add(dynamicDarkColorScheme(context).primaryContainer.toArgb().toString())
        } else {
            add((context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK).toString())
        }
    }.joinToString(",")
}
