package st.misa.menzomat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import st.misa.menzomat.ui.theme.spacing

/**
 * The large rounded block at the top of the card screen: the meals, "tap your card", or NFC off. One shape for all
 * of them, so the screen's main thing always looks the same whatever it is.
 */
@Composable
fun HeroSurface(
    color: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    padding: Dp = MaterialTheme.spacing.extraLarge,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = color,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(padding),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            content = content,
        )
    }
}
