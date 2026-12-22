package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.history.presentation.StudentMenu
import st.misa.menzomat.history.presentation.StudentOption
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.holder_unknown
import st.misa.menzomat.ui.theme.spacing

/** Whose history is shown. With more than one student it opens a menu of them; with one there is nothing to choose. */
@Composable
internal fun StudentPicker(
    students: List<StudentOption>,
    selected: StudentOption,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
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
                    Text(selected.name ?: stringResource(Res.string.holder_unknown), style = MaterialTheme.typography.titleMedium)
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
