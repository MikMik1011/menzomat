package st.misa.menzomat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * An icon in a filled circle: what leads a [Notice] and every row of an [InfoCard] or a settings group. Teal by
 * default; a notice passes its tone. The icon is decoration, the text next to it says the same, so it has no
 * content description. [crossedOut] strikes it through for an "off" state.
 */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    crossedOut: Boolean = false,
    size: Dp = BadgeSize,
    glyphSize: Dp = GlyphSize,
) {
    Box(
        modifier = modifier.size(size).background(containerColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(glyphSize).then(if (crossedOut) Modifier.crossedOut(contentColor, containerColor) else Modifier),
        )
    }
}

/** The badge's diameter, for lining up text that sits under a row's text. */
internal val BadgeSize = 36.dp
private val GlyphSize = 20.dp
