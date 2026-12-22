package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.history.presentation.StudentMenu
import st.misa.menzomat.history.presentation.StudentOption
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.holder_unknown
import st.misa.menzomat.ui.components.ZERO_WIDTH_SPACE
import st.misa.menzomat.ui.components.breakAfterHyphens
import st.misa.menzomat.ui.theme.spacing

/** Whose history is shown. With more than one student it opens a menu of them; with one there is nothing to choose. */
@Composable
internal fun StudentPicker(
    students: List<StudentOption>,
    selected: StudentOption,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberUnlessLeft(false)
    val spacing = MaterialTheme.spacing
    val hasChoice = students.size > 1
    Column(modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            val open = if (hasChoice) {
                Modifier.clickable(role = Role.DropdownList) { expanded = true }
            } else {
                Modifier.semantics(mergeDescendants = true) {}
            }
            Row(
                modifier = Modifier.fillMaxWidth().then(open).padding(horizontal = spacing.medium, vertical = spacing.small),
                horizontalArrangement = Arrangement.spacedBy(spacing.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Name(selected.name ?: stringResource(Res.string.holder_unknown))
                    Text(
                        listOf(selected.index, selected.city).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (hasChoice) Icon(Icons.Rounded.ExpandMore, contentDescription = null)
            }
        }
        if (hasChoice) {
            StudentMenu(
                expanded = expanded,
                options = students,
                selectedId = selected.id,
                onSelect = {
                    expanded = false
                    onSelect(it)
                },
                onDismiss = { expanded = false },
            )
        }
    }
}

/**
 * A name that goes on to a new line between its words only. Where one of them is longer than a line, as at large fonts,
 * each word gets a line of its own and that one ends with an ellipsis.
 */
@Composable
private fun Name(name: String) {
    val style = MaterialTheme.typography.titleMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val breakable = name.breakAfterHyphens()
    BoxWithConstraints {
        val longestWord = remember(breakable, style, density, measurer) {
            measurer.measure(breakable, style, density = density).multiParagraph.minIntrinsicWidth
        }
        if (longestWord <= constraints.maxWidth) {
            Text(breakable, style = style)
        } else {
            Column {
                breakable.split(' ', ZERO_WIDTH_SPACE).forEach { Text(it, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}
