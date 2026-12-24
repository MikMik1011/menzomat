package st.misa.menzomat.widget

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.glance.unit.ColorProvider
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.ui.platform.systemContrastLevel
import st.misa.menzomat.ui.theme.MenzomatBrandColors
import st.misa.menzomat.ui.theme.brandColorScheme
import st.misa.menzomat.ui.theme.mutedOnPrimaryContainer
import androidx.glance.color.ColorProvider as DayNightColorProvider

/** The widget's colors, from the same schemes and settings as the app. */
internal class WidgetColors(
    val background: ColorProvider,
    val content: ColorProvider,
    /** The counts of a month that is over; what is written small stays in [content]. */
    val muted: ColorProvider,
    /** The cash pill: brand Khaki in every theme, as in the app. */
    val highlight: ColorProvider,
    val onHighlight: ColorProvider,
)

/**
 * Wallpaper colors when the user turned them on (Android 12+), the brand colors at the system contrast otherwise. System follows the
 * launcher's light or dark mode by itself; Light and Dark use that one scheme for both.
 */
internal fun widgetColors(context: Context, themeMode: ThemeMode, useDynamicColor: Boolean): WidgetColors {
    val useWallpaperColors = useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val contrast = systemContrastLevel(context)
    val light = if (useWallpaperColors) dynamicLightColorScheme(context) else brandColorScheme(isDark = false, contrast)
    val dark = if (useWallpaperColors) dynamicDarkColorScheme(context) else brandColorScheme(isDark = true, contrast)

    fun role(pick: (ColorScheme) -> Color): ColorProvider = when (themeMode) {
        ThemeMode.System -> DayNightColorProvider(day = pick(light), night = pick(dark))
        ThemeMode.Light -> ColorProvider(pick(light))
        ThemeMode.Dark -> ColorProvider(pick(dark))
    }

    return WidgetColors(
        background = role { it.primaryContainer },
        content = role { it.onPrimaryContainer },
        muted = role(::mutedOnPrimaryContainer),
        highlight = ColorProvider(MenzomatBrandColors.highlight),
        onHighlight = ColorProvider(MenzomatBrandColors.onHighlight),
    )
}
