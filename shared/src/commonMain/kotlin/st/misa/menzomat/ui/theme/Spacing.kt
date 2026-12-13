package st.misa.menzomat.ui.theme

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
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
 * Moves a top app bar's title so it starts [textStart] from the window edge, on the same line as the page's text.
 * The bar already insets a title without a navigation icon by 16dp.
 */
@Composable
fun Modifier.titleStartingAt(textStart: Dp): Modifier = padding(start = (textStart - TITLE_INSET).coerceAtLeast(0.dp))

private val TITLE_INSET = 16.dp
