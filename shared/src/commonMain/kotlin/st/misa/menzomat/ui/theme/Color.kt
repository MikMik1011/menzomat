package st.misa.menzomat.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import st.misa.menzomat.card.domain.model.Meal

/**
 * ISIC brand palette (brandguide.isic.cz/color). This is the only file that contains color literals.
 * Brand Black is left out: it is a violet black that clashes with the green, so text and surfaces use [Neutral].
 */
private object Isic {
    val White = Color(0xFFFFFFFF)

    val Sea = Color(0xFF40B8B8)
    val Sea50 = Color(0xFFE3F5F5)
    val Sea300 = Color(0xFFA0DCDC)
    val Sea600 = Color(0xFF2D8181)
    val Sea800 = Color(0xFF006666)

    val Tomato300 = Color(0xFFFAA39E)
    val Tomato50 = Color(0xFFFEF0EF)
    val Tomato600 = Color(0xFFAC4741)
    val Tomato900 = Color(0xFF622925)

    val Khaki = Color(0xFFFFE66D)
    val KhakiTint = Color(0xFFFFF6C8)
    val KhakiDeep = Color(0xFF92864E)
}

/**
 * Near-neutral grays with a faint Light Sea Green tint, the tones Material derives for a teal seed (as with
 * wallpaper colors). Named by tone: 0 is black, 100 white. Variant tones carry a little more of the tint.
 */
private object Neutral {
    val T4 = Color(0xFF090F10)
    val T6 = Color(0xFF0E1415)
    val T10 = Color(0xFF161D1E)
    val T12 = Color(0xFF1A2122)
    val T17 = Color(0xFF252B2C)
    val T20 = Color(0xFF2B3132)
    val T22 = Color(0xFF2F3637)
    val T24 = Color(0xFF343A3B)
    val T90 = Color(0xFFDEE4E4)
    val Variant30 = Color(0xFF3F4949)
    val Variant50 = Color(0xFF6F7979)
    val Variant60 = Color(0xFF899392)
    val Variant80 = Color(0xFFBEC8C8)
    val Variant90 = Color(0xFFDAE4E4)
}

/** Standard Material error roles; ISIC has no error color and Tomato must not read as one. */
private object MaterialError {
    val Light = Color(0xFFB3261E)
    val LightContainer = Color(0xFFF9DEDC)
    val OnLightContainer = Color(0xFF410E0B)
    val Dark = Color(0xFFF2B8B5)
    val OnDark = Color(0xFF601410)
    val DarkContainer = Color(0xFF8C1D18)
}

/**
 * The light primary: Sea600 moved a little towards Sea800. Sea600 itself reads on the white page but not on the
 * tinted containers, where primary is text too (headings in cards, text buttons in dialogs).
 */
private val LightPrimary = lerp(Isic.Sea600, Isic.Sea800, 0.35f)

/** Light: the Light Sea Green fills the hero surfaces and always carries near-black text. */
internal val MenzomatLightColors: ColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Isic.White,
    primaryContainer = Isic.Sea,
    onPrimaryContainer = Neutral.T6,
    inversePrimary = Isic.Sea300,
    secondary = Isic.Sea800,
    onSecondary = Isic.White,
    secondaryContainer = lerp(Isic.Sea50, Isic.Sea300, 0.5f),
    onSecondaryContainer = Neutral.T10,
    tertiary = Isic.Tomato600,
    onTertiary = Isic.White,
    tertiaryContainer = Isic.Tomato50,
    onTertiaryContainer = Isic.Tomato900,
    error = MaterialError.Light,
    onError = Isic.White,
    errorContainer = MaterialError.LightContainer,
    onErrorContainer = MaterialError.OnLightContainer,
    background = Isic.White,
    onBackground = Neutral.T10,
    surface = Isic.White,
    onSurface = Neutral.T10,
    surfaceVariant = Neutral.Variant90,
    onSurfaceVariant = Neutral.Variant30,
    surfaceTint = LightPrimary,
    inverseSurface = Neutral.T20,
    inverseOnSurface = Isic.Sea50,
    outline = Neutral.Variant50,
    outlineVariant = Neutral.Variant80,
    scrim = Color.Black,
    surfaceBright = Isic.White,
    surfaceDim = lerp(Isic.Sea50, Neutral.Variant90, 0.5f),
    surfaceContainerLowest = Isic.White,
    surfaceContainerLow = lerp(Isic.White, Isic.Sea50, 0.5f),
    surfaceContainer = lerp(Isic.White, Isic.Sea50, 0.8f),
    surfaceContainerHigh = Isic.Sea50,
    surfaceContainerHighest = lerp(Isic.Sea50, Isic.Sea300, 0.25f),
)

internal val MenzomatDarkColors: ColorScheme = darkColorScheme(
    primary = Isic.Sea,
    onPrimary = Neutral.T6,
    primaryContainer = Isic.Sea800,
    onPrimaryContainer = Isic.Sea50,
    inversePrimary = Isic.Sea600,
    secondary = Isic.Sea300,
    onSecondary = Neutral.T6,
    secondaryContainer = lerp(Neutral.Variant30, Isic.Sea800, 0.25f),
    onSecondaryContainer = Isic.Sea50,
    tertiary = Isic.Tomato300,
    onTertiary = Neutral.T6,
    tertiaryContainer = Isic.Tomato900,
    onTertiaryContainer = Isic.Tomato50,
    error = MaterialError.Dark,
    onError = MaterialError.OnDark,
    errorContainer = MaterialError.DarkContainer,
    onErrorContainer = MaterialError.LightContainer,
    background = Neutral.T6,
    onBackground = Neutral.T90,
    surface = Neutral.T6,
    onSurface = Neutral.T90,
    surfaceVariant = Neutral.Variant30,
    onSurfaceVariant = Neutral.Variant80,
    surfaceTint = Isic.Sea,
    inverseSurface = Neutral.T90,
    inverseOnSurface = Neutral.T20,
    outline = Neutral.Variant60,
    outlineVariant = Neutral.Variant30,
    scrim = Color.Black,
    surfaceBright = Neutral.T24,
    surfaceDim = Neutral.T6,
    surfaceContainerLowest = Neutral.T4,
    surfaceContainerLow = Neutral.T10,
    surfaceContainer = Neutral.T12,
    surfaceContainerHigh = Neutral.T17,
    surfaceContainerHighest = Neutral.T22,
)

/** How much contrast the user asked the system for: Material's three levels. */
enum class ContrastLevel { Standard, Medium, High }

/** The level for a system contrast value (Android: -1 to 1, with 0 standard, 0.5 medium and 1 high). */
internal fun contrastLevelOf(value: Float): ContrastLevel = when {
    value >= 0.75f -> ContrastLevel.High
    value >= 0.25f -> ContrastLevel.Medium
    else -> ContrastLevel.Standard
}

/**
 * The brand scheme at a contrast level. Medium and high move everything that is read on a fill (text, accents,
 * outlines) towards the scheme's ink, near-black in light and white in dark, and leave the surfaces and fills as they
 * are (but one, below), so the app keeps its look and only reads more firmly. `ContrastTest` holds each level to its minimums.
 */
internal fun brandColorScheme(isDark: Boolean, contrast: ContrastLevel): ColorScheme {
    val base = if (isDark) MenzomatDarkColors else MenzomatLightColors
    val (inkShare, variantShare) = when (contrast) {
        ContrastLevel.Standard -> return base
        ContrastLevel.Medium -> MEDIUM_INK_SHARE to MEDIUM_VARIANT_SHARE
        ContrastLevel.High -> HIGH_INK_SHARE to HIGH_VARIANT_SHARE
    }
    val ink = if (isDark) Isic.White else Neutral.T4
    val inverseInk = if (isDark) Neutral.T4 else Isic.White
    fun Color.towardsInk() = lerp(this, ink, inkShare)
    val onSurface = base.onSurface.towardsInk()
    val primary = base.primary.towardsInk()
    // White on the deep teal stops short of 7:1, so dark high contrast fills the hero with the light Sea Green and
    // dark text, as Material's own high-contrast dark schemes light up their containers.
    val useLightHero = isDark && contrast == ContrastLevel.High
    return base.copy(
        primaryContainer = if (useLightHero) Isic.Sea else base.primaryContainer,
        onPrimaryContainer = if (useLightHero) Neutral.T6 else base.onPrimaryContainer.towardsInk(),
        primary = primary,
        surfaceTint = primary,
        secondary = base.secondary.towardsInk(),
        tertiary = base.tertiary.towardsInk(),
        error = base.error.towardsInk(),
        onSecondaryContainer = base.onSecondaryContainer.towardsInk(),
        onTertiaryContainer = base.onTertiaryContainer.towardsInk(),
        onErrorContainer = base.onErrorContainer.towardsInk(),
        onBackground = onSurface,
        onSurface = onSurface,
        onSurfaceVariant = lerp(base.onSurfaceVariant, onSurface, variantShare),
        outline = lerp(base.outline, onSurface, variantShare * OUTLINE_SHARE),
        outlineVariant = lerp(base.outlineVariant, base.outline, variantShare),
        inverseOnSurface = lerp(base.inverseOnSurface, inverseInk, inkShare),
        inversePrimary = lerp(base.inversePrimary, inverseInk, inkShare),
    )
}

/** How far text and accents move towards the ink, and how far the variant roles move towards the main ones. */
private const val MEDIUM_INK_SHARE = 0.35f
private const val MEDIUM_VARIANT_SHARE = 0.5f
private const val HIGH_INK_SHARE = 0.6f
private const val HIGH_VARIANT_SHARE = 1f
private const val OUTLINE_SHARE = 0.7f

/** Brand colors that have no Material role. Khaki is an accent: used sparingly, per the guide's proportions. */
@Immutable
class BrandColors(
    val highlight: Color,
    val onHighlight: Color,
)

internal val MenzomatBrandColors = BrandColors(highlight = Isic.Khaki, onHighlight = Neutral.T6)

/**
 * A number that no longer counts, on a [ColorScheme.primaryContainer] fill: the meals once they have expired, in the
 * app and the widget. Only for the counts, which are large; their names are small and stay in the normal color. Its text color mixed into the fill, which stays readable (3:1 in the brand schemes) and follows wallpaper
 * colors; the widget cannot dim with alpha. `primary` would be the obvious role, but on this fill it drops below 2:1.
 */
internal fun mutedOnPrimaryContainer(scheme: ColorScheme): Color =
    lerp(scheme.onPrimaryContainer, scheme.primaryContainer, MUTED_FILL_SHARE)

private const val MUTED_FILL_SHARE = 0.4f

/**
 * A warning in a calm tint, with the text in the normal text color. Dark: the brand Khaki mixed into the surface,
 * and Khaki itself for the icon. Light: the brand's pale Khaki tint (mixing yellow into a teal-gray surface turns
 * it green) and its deep shade for the icon. A full Khaki banner is too loud for something shown on every visit.
 */
@Immutable
class TintColors(val container: Color, val content: Color, val icon: Color)

internal fun warningColors(scheme: ColorScheme, contrast: ContrastLevel = ContrastLevel.Standard): TintColors {
    val isDark = scheme.surface.luminance() < 0.5f
    // The pale tint is fixed, so in light the deep icon moves towards the ink at the higher levels, as the scheme does.
    val lightIconInkShare = when (contrast) {
        ContrastLevel.Standard -> 0f
        ContrastLevel.Medium -> MEDIUM_INK_SHARE
        ContrastLevel.High -> HIGH_INK_SHARE
    }
    return TintColors(
        container = if (isDark) lerp(scheme.surfaceContainerHigh, Isic.Khaki, 0.16f) else Isic.KhakiTint,
        content = scheme.onSurface,
        icon = if (isDark) Isic.Khaki else lerp(Isic.KhakiDeep, scheme.onSurface, lightIconInkShare),
    )
}

/** The contrast level the brand scheme was built at; Standard for wallpaper colors, which follow it on their own. */
val LocalContrastLevel = staticCompositionLocalOf { ContrastLevel.Standard }

/** The warning colors of the current theme, so they follow wallpaper colors and the contrast level too. */
val MaterialTheme.warning: TintColors
    @Composable @ReadOnlyComposable get() = warningColors(colorScheme, LocalContrastLevel.current)

/**
 * A read error in the same calm form as a warning. Dark: Material's error container is a loud brick red next to the
 * warnings, so the error color is mixed into the surface instead and kept at full strength for the icon. Light: the
 * pale error container already is that tint.
 */
internal fun errorTintColors(scheme: ColorScheme): TintColors {
    val isDark = scheme.surface.luminance() < 0.5f
    return TintColors(
        container = if (isDark) lerp(scheme.surfaceContainerHigh, scheme.error, 0.16f) else scheme.errorContainer,
        content = if (isDark) scheme.onSurface else scheme.onErrorContainer,
        icon = scheme.error,
    )
}

/** The error colors of the current theme for notices, so they follow wallpaper colors too. */
val MaterialTheme.errorTint: TintColors
    @Composable @ReadOnlyComposable get() = errorTintColors(colorScheme)

/** The dots of the history calendar: one color for each meal, and one for a meal that is not logged. */
@Immutable
class MealColors(val breakfast: Color, val lunch: Color, val dinner: Color, val notLogged: Color) {
    operator fun get(meal: Meal): Color = when (meal) {
        Meal.Breakfast -> breakfast
        Meal.Lunch -> lunch
        Meal.Dinner -> dinner
    }
}

private object MealInk {
    val BreakfastLight = Color(0xFFB08400)
    val LunchLight = Color(0xFF009090)
    val DinnerLight = Color(0xFFB8433C)
    val BreakfastDark = Color(0xFFC2951A)
    val LunchDark = Color(0xFF1FA3A3)
    val DinnerDark = Color(0xFFD9675F)
}

/** Picked by the scheme's luminance, so wallpaper colors get the right set too. */
internal fun mealColors(scheme: ColorScheme): MealColors =
    if (scheme.surface.luminance() < 0.5f) {
        MealColors(MealInk.BreakfastDark, MealInk.LunchDark, MealInk.DinnerDark, notLogged = scheme.outline)
    } else {
        MealColors(MealInk.BreakfastLight, MealInk.LunchLight, MealInk.DinnerLight, notLogged = scheme.outline)
    }

/** The streak's flame, two colors on a round badge: the one two-color icon of the app. */
@Immutable
class FlameColors(val badge: Color, val outer: Color, val inner: Color)

/**
 * Brand colors, picked by the scheme's luminance like [mealColors], so the flame keeps them with wallpaper colors too.
 * A streak of nothing is not lit: gray from the scheme, its inner flame gone into the badge.
 */
internal fun flameColors(scheme: ColorScheme, isLit: Boolean): FlameColors = when {
    !isLit -> FlameColors(
        badge = scheme.surfaceContainerHighest,
        outer = scheme.onSurfaceVariant,
        inner = scheme.surfaceContainerHighest,
    )
    scheme.surface.luminance() < 0.5f -> FlameColors(badge = Isic.Tomato900, outer = Color(0xFFD9675F), inner = Isic.Khaki)
    else -> FlameColors(badge = Isic.Tomato50, outer = Isic.Tomato600, inner = Isic.Khaki)
}

/** The highlight over a streak, and the circle of a scanned day in it. */
@Immutable
class StreakColors(val band: Color, val day: Color, val onDay: Color)

/** On the flame's badge color, so a shown streak looks like its half of the card. */
internal fun streakColors(scheme: ColorScheme): StreakColors {
    val band = flameColors(scheme, isLit = true).badge
    return if (scheme.surface.luminance() < 0.5f) {
        StreakColors(band, day = Isic.Tomato300, onDay = Neutral.T6)
    } else {
        StreakColors(band, day = Color(0xFFB8433C), onDay = Isic.White)
    }
}

/** A cell of the year table: its fill and the number on it. */
@Immutable
class CellShade(val container: Color, val content: Color)

private val LightYearShades = listOf(
    CellShade(Color(0xFFCDEBEB), Neutral.T6),
    CellShade(Isic.Sea300, Neutral.T6),
    CellShade(Color(0xFF6CC5C5), Neutral.T6),
    CellShade(Color(0xFF237878), Isic.White),
    CellShade(Color(0xFF005555), Isic.White),
)

private val DarkYearShades = listOf(
    CellShade(Color(0xFF1E3B3B), Isic.White),
    CellShade(Color(0xFF235252), Isic.White),
    CellShade(Color(0xFF2A6B6B), Isic.White),
    CellShade(Isic.Sea, Neutral.T6),
    CellShade(Isic.Sea300, Neutral.T6),
)

/** The one shade of each list whose number is too faint for the stronger contrast levels, moved towards a neighbor. */
private const val FAINT_LIGHT_SHADE = 3
private val LightShadeAtMedium = Color(0xFF186B6B)
private val LightShadeAtHigh = Color(0xFF106363)
private const val FAINT_DARK_SHADE = 2
private val DarkShadeAtHigh = Color(0xFF275E5E)

/** Five shades, fewest meals first. */
internal fun yearShades(scheme: ColorScheme, contrast: ContrastLevel = ContrastLevel.Standard): List<CellShade> {
    val isDark = scheme.surface.luminance() < 0.5f
    val shades = if (isDark) DarkYearShades else LightYearShades
    val clearer = when (contrast) {
        ContrastLevel.Standard -> null
        ContrastLevel.Medium -> if (isDark) null else LightShadeAtMedium
        ContrastLevel.High -> if (isDark) DarkShadeAtHigh else LightShadeAtHigh
    } ?: return shades
    val faint = if (isDark) FAINT_DARK_SHADE else FAINT_LIGHT_SHADE
    return shades.mapIndexed { index, shade -> if (index == faint) CellShade(clearer, shade.content) else shade }
}

/** Which of the five shades a month's [count] gets when the busiest month of any meal has [highest]. */
internal fun yearShadeIndex(count: Int, highest: Int): Int =
    ((count * YEAR_SHADES + highest - 1) / highest - 1).coerceIn(0, YEAR_SHADES - 1)

private const val YEAR_SHADES = 5
