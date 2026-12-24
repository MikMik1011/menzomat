package st.misa.menzomat.ui.theme

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/** The 8dp spacing system. */
@Immutable
data class Spacing(
    val extraSmall: Dp = 4.dp,
    val small: Dp = 8.dp,
    val medium: Dp = 16.dp,
    val large: Dp = 24.dp,
    val extraLarge: Dp = 32.dp,
    /** Body content stops growing here on large windows. */
    val contentMaxWidth: Dp = 840.dp,
)

val LocalSpacing = compositionLocalOf { Spacing() }

val MaterialTheme.spacing: Spacing
    @Composable
    @ReadOnlyComposable
    get() = LocalSpacing.current

val MaterialTheme.brand: BrandColors
    @Composable
    @ReadOnlyComposable
    get() = LocalBrandColors.current

fun Modifier.contentMaxWidth(max: Dp = Spacing().contentMaxWidth): Modifier = widthIn(max = max)

/** The page's side margin: 16dp on a phone, 24dp from a medium window up, as Material's layout guidance sets it. */
@Composable
fun screenMargin(): Dp {
    val isMediumOrWider = currentWindowAdaptiveInfo().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    return if (isMediumOrWider) MaterialTheme.spacing.large else MaterialTheme.spacing.medium
}

/**
 * How far a body capped at [Spacing.contentMaxWidth] and centered sits in from the scaffold's side insets, on a
 * screen [screenWidth] wide: nothing on a phone, half the spare width on a wide window.
 */
@Composable
fun centeredContentInset(screenWidth: Dp): Dp {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val insets = ScreenInsets.scaffold
    val sideInsets = with(density) { (insets.getLeft(this, layoutDirection) + insets.getRight(this, layoutDirection)).toDp() }
    return ((screenWidth - sideInsets - MaterialTheme.spacing.contentMaxWidth) / 2).coerceAtLeast(0.dp)
}

/**
 * Moves a top app bar's title so it starts [textStart] from the window edge, on the same line as the page's text.
 * The bar already insets a title without a navigation icon by 16dp.
 */
@Composable
fun Modifier.titleStartingAt(textStart: Dp): Modifier = padding(start = (textStart - TITLE_INSET).coerceAtLeast(0.dp))

/**
 * The same for a title after a navigation icon, which the bar insets by 56dp. Where the text starts just before that, as on a
 * phone on its side, the title moves back to it; where the text starts under the icon, the title stays.
 */
@Composable
fun Modifier.titleAfterIconStartingAt(textStart: Dp): Modifier {
    val distance = textStart - TITLE_AFTER_ICON_INSET
    return when {
        textStart < CLOSEST_TO_ICON -> this
        distance < 0.dp -> offset(x = distance)
        else -> padding(start = distance)
    }
}

private val TITLE_INSET = 16.dp
private val TITLE_AFTER_ICON_INSET = 56.dp
/** 8dp after the icon as it is drawn. */
private val CLOSEST_TO_ICON = 48.dp
