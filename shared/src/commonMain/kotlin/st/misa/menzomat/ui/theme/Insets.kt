package st.misa.menzomat.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection

/**
 * What a screen keeps clear of when it draws edge to edge: the system bars, display cutouts and the
 * keyboard. Material's defaults leave out display cutouts, so in landscape a side cutout would cover
 * the content.
 */
object ScreenInsets {
    /** For `Scaffold(contentWindowInsets = …)`: every side, so the snackbar also clears the navigation bar. */
    val scaffold: WindowInsets
        @Composable get() = WindowInsets.safeDrawing

    /** For `TopAppBar(windowInsets = …)`: the bar fills the status bar and runs past a side cutout. */
    val topBar: WindowInsets
        @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)

    /** For the bottom bar or the rail, which takes its own sides of it: without the keyboard, which covers the bar. */
    val navigation: WindowInsets
        @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)
}

/**
 * The scaffold's padding without the bottom, for a scrolling body that runs behind the navigation bar.
 * The body adds [PaddingValues.calculateBottomPadding] itself, inside the scroll, so the last item
 * ends clear of the bar and everything else shows through it.
 */
@Composable
fun PaddingValues.withoutBottom(): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues.Absolute(
        left = calculateLeftPadding(direction),
        top = calculateTopPadding(),
        right = calculateRightPadding(direction),
    )
}
