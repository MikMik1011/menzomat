package st.misa.menzomat.history.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.autoSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * For what was asked or opened: kept over a rotation, as [rememberSaveable] keeps it, but not once the tab is left,
 * or it would come up again unasked on the next visit. State is saved both times, and only when the tab is left is
 * the screen still resumed. The exception is a tab left by a card that was still being read when the screen was paused
 * but stayed visible, as under another app's dialog: that counts as a rotation, and what was open is there on the next
 * visit. [T] must be a type that can be saved as it is, unless [saver] says how.
 */
@Composable
internal fun <T> rememberUnlessLeft(initial: T, saver: Saver<T, Any> = autoSaver()): MutableState<T> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return rememberSaveable(
        saver = Saver<MutableState<T>, Any>(
            save = { if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) null else with(saver) { save(it.value) } },
            restore = {
                @Suppress("UNCHECKED_CAST")
                mutableStateOf(saver.restore(it) as T)
            },
        ),
    ) { mutableStateOf(initial) }
}
