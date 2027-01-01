package st.misa.menzomat.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import st.misa.menzomat.ui.theme.LocalReducedMotion
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** How a page comes to rest after a swipe: without a bounce, which would show what is beside it, or at once. */
@Composable
fun pageSettleSpec(): AnimationSpec<Float> =
    if (LocalReducedMotion.current) snap() else spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 1f)

/**
 * Sideways swipes anywhere on this element turn the pages of [pages], which take up only a part of it and do not listen
 * themselves. At the first and the last page a swipe goes on to the pages this element is on, if there are any.
 */
@Composable
fun Modifier.swipesTurn(pages: PagerState, enabled: Boolean): Modifier {
    val settle = pageSettleSpec()
    val minVelocity = with(LocalDensity.current) { MIN_FLING_VELOCITY.toPx() }
    return scrollable(
        state = pages,
        orientation = Orientation.Horizontal,
        enabled = enabled,
        reverseDirection = ScrollableDefaults.reverseDirection(LocalLayoutDirection.current, Orientation.Horizontal, reverseScrolling = false),
        flingBehavior = remember(pages, settle, minVelocity) { SettleOnAPage(pages, settle, minVelocity) },
    )
}

/**
 * For a pager with others inside it: a flick that the inner ones pass on turns the page, as a flick on the pager itself
 * does. By default a pager drops that speed and goes by the distance alone. A line of text that is flung to its end
 * still does not turn the page, which is then at rest.
 *
 * A drag inside also stops a pager that is still on its way to a page. By default it goes on under the finger, for a
 * distance that the drag has made wrong, and stays between two pages.
 */
@Composable
fun rememberFlicksFromInside(pages: PagerState): NestedScrollConnection {
    val default = PagerDefaults.pageNestedScrollConnection(pages, Orientation.Horizontal)
    val scope = rememberCoroutineScope()
    return remember(pages, default, scope) {
        object : NestedScrollConnection by default {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.x != 0f && pages.isScrollInProgress) {
                    // At once: the pager ignores a flick that is passed on to it while it is still on its way.
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { pages.stopScroll() }
                }
                return default.onPreScroll(available, source)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity.Zero
        }
    }
}

/** The pager's own fling behavior goes by the touches on the pager alone, so it cannot be used for a larger element. */
private class SettleOnAPage(
    private val pages: PagerState,
    private val settle: AnimationSpec<Float>,
    private val minVelocity: Float,
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        val position = pages.currentPage + pages.currentPageOffsetFraction
        val pageSize = pages.layoutInfo.pageSize + pages.layoutInfo.pageSpacing
        // Not moved by a single pixel, so the swipe was not for these pages.
        if (abs(pages.currentPageOffsetFraction) * pageSize < 0.5f) return initialVelocity
        val target = when {
            initialVelocity > minVelocity -> ceil(position)
            initialVelocity < -minVelocity -> floor(position)
            else -> pages.currentPage.toFloat()
        }
        var moved = 0f
        animate(0f, (target - position) * pageSize, initialVelocity, settle) { value, _ -> moved += scrollBy(value - moved) }
        return 0f
    }
}

private val MIN_FLING_VELOCITY = 400.dp
