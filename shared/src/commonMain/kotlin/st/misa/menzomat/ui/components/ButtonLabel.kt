package st.misa.menzomat.ui.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A label on one line, such as a button's. Where a large font would cut it, as in buttons that share a fixed width, it is made
 * smaller until it fits, down to [smallestShare] of the text style it is given, and never larger than it.
 */
@Composable
fun ButtonLabel(text: String, modifier: Modifier = Modifier, smallestShare: Float = SMALLEST_SHARE) {
    val fontSize = LocalTextStyle.current.fontSize
    Text(
        text,
        modifier = modifier,
        maxLines = 1,
        autoSize = if (fontSize.isSp) TextAutoSize.StepBased(minFontSize = fontSize * smallestShare, maxFontSize = fontSize) else null,
    )
}

/** How small a label may get unless told otherwise, as a share of its style's size. */
private const val SMALLEST_SHARE = 0.6f
