package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * − [count] + for something read as [name], with each new count read out. [fewer] and [more] are what the buttons are read
 * as; they are off at the ends of [range], outside which [count] may be.
 */
@Composable
internal fun CountStepper(name: String, count: Int, range: IntRange, fewer: String, more: String, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton(Icons.Rounded.Remove, fewer, isOn = count > range.first) { onChange(count - 1) }
        // Two digits wide, so the buttons are under each other whatever the numbers are.
        val width = with(LocalDensity.current) { (LocalTextStyle.current.fontSize * 1.5f).toDp() }
        Text(
            count.toString(),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(width).semantics {
                contentDescription = "$name: $count"
                liveRegion = LiveRegionMode.Polite
            },
        )
        StepButton(Icons.Rounded.Add, more, isOn = count < range.last) { onChange(count + 1) }
    }
}

@Composable
private fun StepButton(icon: ImageVector, description: String, isOn: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp), enabled = isOn) {
        Icon(icon, contentDescription = description)
    }
}
