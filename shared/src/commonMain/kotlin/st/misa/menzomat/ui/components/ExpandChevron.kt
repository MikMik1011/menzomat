package st.misa.menzomat.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import st.misa.menzomat.ui.theme.spatialSpec

/**
 * The chevron of everything that folds open: it turns over as the section opens. Decoration only; the row it sits
 * in says what a tap does.
 */
@Composable
fun ExpandChevron(expanded: Boolean, modifier: Modifier = Modifier) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, spatialSpec(), label = "chevron")
    Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = modifier.rotate(rotation))
}
