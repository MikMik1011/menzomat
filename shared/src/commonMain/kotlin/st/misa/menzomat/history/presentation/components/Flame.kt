package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import st.misa.menzomat.ui.components.BadgeSize
import st.misa.menzomat.ui.theme.FlameColors
import st.misa.menzomat.ui.theme.flameColors

/**
 * The streak's flame on its badge, gray when not [isLit]. An `IconBadge` cannot show it, since an icon is tinted in one
 * color. Decoration only: the text next to it says the same.
 */
@Composable
internal fun FlameBadge(isLit: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val colors = remember(scheme, isLit) { flameColors(scheme, isLit) }
    val flame = remember(colors) { flame(colors) }
    Box(
        modifier = modifier.size(BadgeSize).background(colors.badge, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(flame, contentDescription = null)
    }
}

private fun flame(colors: FlameColors): ImageVector =
    ImageVector.Builder(name = "Flame", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(addPathNodes(OUTER_FLAME), fill = SolidColor(colors.outer))
        .addPath(addPathNodes(INNER_FLAME), fill = SolidColor(colors.inner))
        .build()

private const val OUTER_FLAME =
    "M12.6 2C13 5.6 18.5 8.4 18.5 14.5A6.5 6.5 0 0 1 5.5 14.5C5.5 11.6 6.9 9.4 8.2 8C8.4 9.5 9 10.4 9.9 10.8C9.6 7.4 10.4 4.2 12.6 2Z"
private const val INNER_FLAME = "M12.2 12.6C12.6 14.3 15 15.2 15 17.4A3 3 0 0 1 9 17.4C9 15.4 11.4 14.6 12.2 12.6Z"
