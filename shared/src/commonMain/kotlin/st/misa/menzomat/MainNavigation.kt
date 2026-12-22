package st.misa.menzomat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.window.core.layout.WindowSizeClass
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.nav_card
import st.misa.menzomat.shared.resources.nav_history
import st.misa.menzomat.ui.theme.ScreenInsets

enum class MainTab(val label: StringResource, val icon: ImageVector) {
    Card(Res.string.nav_card, Icons.Rounded.CreditCard),
    History(Res.string.nav_history, Icons.Rounded.History),
}

/**
 * The selected tab's [content] with the way to the others: a bar under it, or a rail at its start on a wide window.
 * The bar or rail keeps clear of the system's own bars on its side, so [content] is told that side is taken care of.
 * What a tab saves, its scroll position too, is kept while another one is shown.
 */
@Composable
fun MainNavigation(selected: MainTab, onSelect: (MainTab) -> Unit, content: @Composable (MainTab) -> Unit) {
    val isWide = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val insets = ScreenInsets.navigation
    val savedStates = rememberSaveableStateHolder()
    // One layout for both, so turning the phone never moves the content to another place, which would start it anew.
    Row(Modifier.fillMaxSize()) {
        if (isWide) {
            NavigationRail(windowInsets = insets.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)) {
                MainTab.entries.forEach { tab ->
                    NavigationRailItem(
                        selected = tab == selected,
                        onClick = { onSelect(tab) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        }
        Column(Modifier.weight(1f)) {
            val takenSide = if (isWide) WindowInsetsSides.Start else WindowInsetsSides.Bottom
            Box(Modifier.weight(1f).fillMaxWidth().consumeWindowInsets(insets.only(takenSide))) {
                savedStates.SaveableStateProvider(selected) { content(selected) }
            }
            if (!isWide) {
                NavigationBar(windowInsets = insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)) {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == selected,
                            onClick = { onSelect(tab) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        }
    }
}
