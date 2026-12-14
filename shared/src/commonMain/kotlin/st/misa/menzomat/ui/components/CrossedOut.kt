package st.misa.menzomat.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap

/**
 * Strikes an icon through with a slash, the way Material draws its "off" icons, for icons that have no "off"
 * version (NFC). The slash is [color], and a wider stroke of [background] cuts it free from the glyph under it.
 */
internal fun Modifier.crossedOut(color: Color, background: Color): Modifier = drawWithContent {
    drawContent()
    val inset = size.minDimension * 0.12f
    val start = Offset(inset, inset)
    val end = Offset(size.width - inset, size.height - inset)
    val strokeWidth = size.minDimension * 0.09f
    drawLine(background, start, end, strokeWidth = strokeWidth * 2.6f, cap = StrokeCap.Round)
    drawLine(color, start, end, strokeWidth = strokeWidth, cap = StrokeCap.Round)
}
