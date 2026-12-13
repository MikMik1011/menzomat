package st.misa.menzomat.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role

/**
 * Every row of the app: an optional [IconBadge], the text, and something at the end, on no background of its own
 * (the [InfoCard] or the sheet it sits in has one). The public rows below only say what a tap does.
 */
@Composable
private fun PlainRow(
    headline: String,
    modifier: Modifier = Modifier,
    overline: String? = null,
    icon: ImageVector? = null,
    headlineColor: Color = Color.Unspecified,
    supporting: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    ListItem(
        modifier = modifier,
        overlineContent = overline?.let { { Text(it) } },
        headlineContent = { Text(headline) },
        supportingContent = supporting,
        leadingContent = icon?.let { { IconBadge(it) } },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            headlineColor = headlineColor.takeOrElse { MaterialTheme.colorScheme.onSurface },
        ),
    )
}

/** A label above a value, with optional [supporting] content under it; the whole row is announced as one item. */
@Composable
fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    supporting: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    PlainRow(headline = value, overline = label, icon = icon, supporting = supporting, trailing = trailing, modifier = modifier)
}

/** One option of a single choice list. [dimmed] marks an option that is available but unlikely to be right. */
@Composable
fun ChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
) {
    PlainRow(
        headline = title,
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        headlineColor = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
        trailing = { RadioButton(selected = selected, onClick = null) },
    )
}

/** A row that leaves the app when tapped; the trailing icon says so. */
@Composable
fun LinkRow(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PlainRow(
        headline = label,
        icon = icon,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
        trailing = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
    )
}

/** An on or off setting; the whole row toggles it. */
@Composable
fun SwitchRow(label: String, icon: ImageVector, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    PlainRow(
        headline = label,
        icon = icon,
        modifier = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        trailing = { Switch(checked = checked, onCheckedChange = null) },
    )
}
