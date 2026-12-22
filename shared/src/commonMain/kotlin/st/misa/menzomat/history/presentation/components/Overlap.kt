package st.misa.menzomat.history.presentation.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Takes up [top] and [bottom] less than it draws, so it reaches into the gaps around it. */
internal fun Modifier.overlapping(top: Dp = 0.dp, bottom: Dp = 0.dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val above = top.roundToPx()
    layout(placeable.width, placeable.height - above - bottom.roundToPx()) { placeable.place(0, -above) }
}
