package st.misa.menzomat.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import st.misa.menzomat.ui.theme.spacing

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
    leading: (@Composable () -> Unit)? = icon?.let { { IconBadge(it) } },
    headlineColor: Color = Color.Unspecified,
    supporting: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    // The badge sits outside the ListItem because ListItem top-aligns its leading content once a row has three
    // lines; here it stays centered on every row. The ListItem brings 16dp of start padding, and the negative
    // spacing takes 4dp of it back: the badge and the text are 12dp apart, as in a Notice. A row without a badge
    // has nothing to space, so its text keeps the 16dp.
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(-MaterialTheme.spacing.extraSmall),
    ) {
        if (leading != null) Box(Modifier.padding(start = MaterialTheme.spacing.medium)) { leading() }
        ListItem(
            modifier = Modifier.weight(1f),
            overlineContent = overline?.let { { Text(it) } },
            headlineContent = { Text(headline) },
            supportingContent = supporting,
            trailingContent = trailing,
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                headlineColor = headlineColor.takeOrElse { MaterialTheme.colorScheme.onSurface },
            ),
        )
    }
}

/**
 * Makes a row that does something one item, with [name] for everything in it. A ListItem is an item of its own to a
 * screen reader, so what the row around it does would otherwise be read without a name: a switch that is just "off".
 */
private fun Modifier.named(name: String): Modifier = clearAndSetSemantics { text = AnnotatedString(name) }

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
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick).named(title),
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
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).named(label),
        trailing = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
    )
}

/** A row that opens a choice in the app, as the chevron says. */
@Composable
fun MenuRow(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PlainRow(
        headline = label,
        icon = icon,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).named(label),
        trailing = {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
    )
}

/**
 * One of several things to pick, with what sets it apart at the end, which a screen reader gets in words
 * ([detailDescription]); [leading] takes the place of the icon.
 */
@Composable
fun DetailRow(
    label: String,
    detail: String,
    detailDescription: String,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlainRow(
        headline = label,
        leading = leading,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).clearAndSetSemantics {
            this[SemanticsProperties.Text] = listOf(AnnotatedString(label), AnnotatedString(detail))
            // Read instead of the text.
            contentDescription = "$label, $detailDescription"
        },
        trailing = { Text(detail, style = MaterialTheme.typography.bodyMedium) },
    )
}

/** An on or off setting; the whole row toggles it. */
@Composable
fun SwitchRow(label: String, icon: ImageVector, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    PlainRow(
        headline = label,
        icon = icon,
        modifier = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange).named(label),
        trailing = { Switch(checked = checked, onCheckedChange = null) },
    )
}
