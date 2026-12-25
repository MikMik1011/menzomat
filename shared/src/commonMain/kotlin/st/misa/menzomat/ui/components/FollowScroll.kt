package st.misa.menzomat.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow

/**
 * Tints the top bar by where the page really is. On its own the bar only adds up the user's swipes, so it would stay
 * tinted after a scrolled page is replaced by one too short to scroll, or is taken to its top by the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TopAppBarState.FollowScroll(scrollState: ScrollState) {
    LaunchedEffect(this, scrollState) {
        snapshotFlow { scrollState.value }.collect { contentOffset = -it.toFloat() }
    }
}
