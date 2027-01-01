package st.misa.menzomat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import st.misa.menzomat.ui.theme.spacing

/** On no background of its own, selected or not: the [InfoCard] or the sheet a row sits in has one. */
@Composable
private fun rowColors(content: Color = MaterialTheme.colorScheme.onSurface): ListItemColors = ListItemDefaults.colors(
    containerColor = Color.Transparent,
    contentColor = content,
    selectedContainerColor = Color.Transparent,
    selectedContentColor = content,
    selectedTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** An icon without a badge: at the end of a row it says where a tap leads. */
@Composable
private fun RowIcon(icon: ImageVector) = Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)

/**
 * A label above a value, with optional [supporting] content under it and an optional [IconBadge]; the whole row is
 * announced as one item, and does nothing.
 */
@Composable
fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    supporting: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    // The badge sits outside the ListItem because this kind of it top-aligns its leading content once a row has three
    // lines; here it stays centered on every row. The ListItem brings 16dp of start padding, and the negative
    // spacing takes 4dp of it back: the badge and the text are 12dp apart, as in the rows below and in a Notice. A row
    // without a badge has nothing to space, so its text keeps the 16dp.
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(-MaterialTheme.spacing.extraSmall),
    ) {
        if (icon != null) Box(Modifier.padding(start = MaterialTheme.spacing.medium)) { IconBadge(icon) }
        ListItem(
            modifier = Modifier.weight(1f),
            overlineContent = { Text(label) },
            headlineContent = { Text(value) },
            supportingContent = supporting,
            trailingContent = trailing,
            colors = rowColors(),
        )
    }
}

/** One option of a single choice list. [dimmed] marks an option that is available but unlikely to be right. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
) {
    ListItem(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        trailingContent = { RadioButton(selected = selected, onClick = null) },
        verticalAlignment = Alignment.CenterVertically,
        colors = rowColors(if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface),
    ) { Text(title) }
}

/** A row that leaves the app when tapped; the trailing icon says so. */
@Composable
fun LinkRow(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ButtonRow(label, onClick, modifier, leading = { IconBadge(icon) }, trailing = { RowIcon(Icons.AutoMirrored.Rounded.OpenInNew) })
}

/** A row that opens a choice in the app, as the chevron says. */
@Composable
fun MenuRow(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ButtonRow(label, onClick, modifier, leading = { IconBadge(icon) }, trailing = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) })
}

/**
 * A row that opens a question about its [label], with a [detail] under it. Lower and in smaller text than the others,
 * for a card with more than rows in it. A screen reader is told what a tap does ([onClickLabel]).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OpenRow(
    label: String,
    detail: String?,
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    ListItem(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).semantics {
            role = Role.Button
            onClick(onClickLabel, action = null)
        },
        leadingContent = icon?.let { { RowIcon(it) } },
        trailingContent = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) },
        supportingContent = detail?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        verticalAlignment = Alignment.CenterVertically,
        colors = rowColors(),
        contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.extraSmall),
    ) { Text(label, style = MaterialTheme.typography.titleSmall) }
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
    ButtonRow(
        label,
        onClick,
        // Read instead of the text.
        modifier.semantics { contentDescription = "$label, $detailDescription" },
        leading = leading,
        trailing = { Text(detail, style = MaterialTheme.typography.bodyMedium) },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ButtonRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    ListItem(
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button },
        leadingContent = leading,
        trailingContent = trailing,
        verticalAlignment = Alignment.CenterVertically,
        colors = rowColors(),
    ) { Text(label) }
}

/** An on or off setting; the whole row toggles it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SwitchRow(label: String, icon: ImageVector, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    ListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        // Material reads such a row out as a checkbox.
        modifier = modifier.semantics { role = Role.Switch },
        leadingContent = { IconBadge(icon) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        verticalAlignment = Alignment.CenterVertically,
        colors = rowColors(),
    ) { Text(label) }
}
