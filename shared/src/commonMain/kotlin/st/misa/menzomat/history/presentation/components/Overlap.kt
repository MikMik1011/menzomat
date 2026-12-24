package st.misa.menzomat.history.presentation.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/** Takes up [top], [bottom] and [sides] on each side less than it draws, so it reaches into the gaps around it. */
internal fun Modifier.overlapping(top: Dp = 0.dp, bottom: Dp = 0.dp, sides: Dp = 0.dp): Modifier = layout { measurable, constraints ->
    val side = sides.roundToPx()
    val above = top.roundToPx()
    val below = bottom.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = 2 * side, vertical = above + below))
    layout(placeable.width - 2 * side, placeable.height - above - below) { placeable.place(-side, -above) }
}
