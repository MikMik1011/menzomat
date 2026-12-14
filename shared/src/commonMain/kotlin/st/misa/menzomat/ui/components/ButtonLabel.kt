package st.misa.menzomat.ui.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A button's label on one line. Where a large font would cut it, as in buttons that share a fixed width, it is made
 * smaller until it fits; never larger than the button's own text style.
 */
@Composable
fun ButtonLabel(text: String, modifier: Modifier = Modifier) {
    val fontSize = LocalTextStyle.current.fontSize
    Text(
        text,
        modifier = modifier,
        maxLines = 1,
        autoSize = if (fontSize.isSp) TextAutoSize.StepBased(minFontSize = fontSize * SMALLEST_SHARE, maxFontSize = fontSize) else null,
    )
}

/** How small a label may get, as a share of its style's size. */
private const val SMALLEST_SHARE = 0.6f
