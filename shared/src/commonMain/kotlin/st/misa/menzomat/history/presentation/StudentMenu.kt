package st.misa.menzomat.history.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.presentation.card.displayName
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.holder_unknown
import st.misa.menzomat.ui.theme.spacing

/** [id] is [UNSAVED] for the card on screen when it is not saved. */
data class StudentOption(val id: Long, val name: String?, val index: String, val city: String) {
    companion object {
        /** The database counts from 1. */
        const val UNSAVED = 0L
    }
}

/** [profiles] names the city. */
internal fun SavedStudent.toOption(profiles: ProfileRegistry) = StudentOption(
    id = id,
    name = displayName(details.firstName, details.lastName),
    index = key.index,
    city = profiles.byId(key.profileId)?.displayName.orEmpty(),
)

/**
 * A dropdown with one item per student, the name over "index · city", the selected one marked. It is as wide as the
 * space it is placed in and opens right there, so place it under what opens it.
 */
@Composable
internal fun StudentMenu(
    expanded: Boolean,
    options: List<StudentOption>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    BoxWithConstraints {
        val width = maxWidth
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(width),
            shape = MaterialTheme.shapes.large,
        ) {
            options.forEach { option ->
                StudentRow(option, selected = option.id == selectedId, onClick = { onSelect(option.id) })
            }
        }
    }
}

@Composable
private fun StudentRow(option: StudentOption, selected: Boolean, onClick: () -> Unit) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.small)
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = spacing.medium, vertical = spacing.small),
    ) {
        Text(
            option.name ?: stringResource(Res.string.holder_unknown),
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) colors.onSecondaryContainer else colors.onSurface,
        )
        Text(
            listOf(option.index, option.city).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
        )
    }
}
