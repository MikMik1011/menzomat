package st.misa.menzomat

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.window.core.layout.WindowSizeClass
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.nav_card
import st.misa.menzomat.shared.resources.nav_history
import st.misa.menzomat.ui.components.pageSettleSpec
import st.misa.menzomat.ui.components.rememberFlicksFromInside
import st.misa.menzomat.ui.theme.LocalReducedMotion
import st.misa.menzomat.ui.theme.ScreenInsets
import st.misa.menzomat.ui.theme.effectsSpec
import kotlin.math.abs

enum class MainTab(val label: StringResource, val icon: ImageVector) {
    Card(Res.string.nav_card, Icons.Rounded.CreditCard),
    History(Res.string.nav_history, Icons.Rounded.History),
}

/** The tab on screen, with what the others saved when they were left, such as their scroll position. */
@Stable
class MainTabs(first: MainTab, internal val savedStates: SaveableStateHolder) {
    internal val pages = PagerState(first.ordinal) { MainTab.entries.size }

    /** During a swipe, the one that takes up more of the screen. */
    val shown: MainTab get() = MainTab.entries[pages.currentPage]

    /**
     * While a swipe shows two tabs, until one of them came to rest. The place counts too, because the pager does not call
     * it a scroll while something inside passes a drag on.
     */
    val isMoving: Boolean by derivedStateOf { pages.isScrollInProgress || abs(pages.currentPageOffsetFraction) > AT_REST }

    /** How many times another tab was put on screen without a swipe: each one fades in. */
    internal var jumps by mutableIntStateOf(0)
        private set

    /** The user goes to [tab], which is still as they left it. */
    fun select(tab: MainTab) {
        if (tab != shown) jumps++
        pages.requestScrollToPage(tab.ordinal)
    }

    /** Something new on [tab] has to be seen, so it starts at the top. A tab that is on screen already stays as it is. */
    fun showFromTop(tab: MainTab) {
        // On a tab that is on screen this would not start it anew, only keep it from being saved the next time.
        if (tab != shown && !isMoving) savedStates.removeState(tab)
        select(tab)
    }
}

/** Far less than a pixel: the pager can be off by a rounding error. */
private const val AT_REST = 1e-6f

@Composable
fun rememberMainTabs(): MainTabs {
    val savedStates = rememberSaveableStateHolder()
    return rememberSaveable(saver = Saver({ it.shown }, { MainTabs(it, savedStates) })) { MainTabs(MainTab.Card, savedStates) }
}

/**
 * The shown tab's [content] with the way to the others: a swipe, and a bar under it, or a rail at its start on a wide
 * window. Only a swipe slides; a tab picked in the bar fades in where it is.
 * The bar or rail keeps clear of the system's own bars on its side, so [content] is told that side is taken care of.
 */
@Composable
fun MainNavigation(tabs: MainTabs, content: @Composable (MainTab) -> Unit) {
    val isWide = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val insets = ScreenInsets.navigation
    // One layout for both, so turning the phone never moves the content to another place, which would start it anew.
    Row(Modifier.fillMaxSize()) {
        if (isWide) {
            WideNavigationRail(windowInsets = insets.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)) {
                MainTab.entries.forEach { tab ->
                    WideNavigationRailItem(
                        railExpanded = false,
                        selected = tab == tabs.shown,
                        onClick = { tabs.select(tab) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        }
        Column(Modifier.weight(1f)) {
            val takenSide = if (isWide) WindowInsetsSides.Start else WindowInsetsSides.Bottom
            HorizontalPager(
                state = tabs.pages,
                modifier = Modifier.weight(1f).fillMaxWidth().consumeWindowInsets(insets.only(takenSide)).fadesInAfterAJump(tabs),
                flingBehavior = PagerDefaults.flingBehavior(tabs.pages, snapAnimationSpec = pageSettleSpec()),
                pageNestedScrollConnection = rememberFlicksFromInside(tabs.pages),
            ) { page ->
                val tab = MainTab.entries[page]
                // The pager keeps the other page after a swipe that was let go early. Out of sight it would still open its
                // dialogs, and could not start at the top.
                if (tab == tabs.shown || tabs.isMoving) {
                    tabs.savedStates.SaveableStateProvider(tab) { Box(Modifier.fillMaxSize()) { content(tab) } }
                }
            }
            if (!isWide) {
                ShortNavigationBar(windowInsets = insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)) {
                    MainTab.entries.forEach { tab ->
                        ShortNavigationBarItem(
                            selected = tab == tabs.shown,
                            onClick = { tabs.select(tab) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        }
    }
}

/** As Material moves between top-level screens. A swipe is a move of its own and does not fade. */
@Composable
private fun Modifier.fadesInAfterAJump(tabs: MainTabs): Modifier {
    val alpha = remember { Animatable(1f) }
    // Read once: a jump during the effect starts the next one, which has to see that this fade is still due.
    val jumps = tabs.jumps
    var faded by remember { mutableIntStateOf(jumps) }
    val spec = effectsSpec<Float>()
    LaunchedEffect(jumps) {
        if (faded != jumps) {
            alpha.snapTo(0f)
            faded = jumps
            alpha.animateTo(1f, spec)
        }
    }
    val isInstant = LocalReducedMotion.current
    // The pager can draw the other tab before the fade starts, and that tab would flash.
    return graphicsLayer { this.alpha = if (isInstant) 1f else if (faded != tabs.jumps) 0f else alpha.value }
}
