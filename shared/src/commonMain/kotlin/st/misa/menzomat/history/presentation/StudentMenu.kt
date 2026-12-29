package st.misa.menzomat.history.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.presentation.card.ProfileInfo
import st.misa.menzomat.card.presentation.card.displayName
import st.misa.menzomat.card.presentation.card.toInfo
import st.misa.menzomat.card.presentation.profileName
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.holder_unknown
import st.misa.menzomat.ui.theme.ScreenInsets
import st.misa.menzomat.ui.theme.spacing

/** [id] is [UNSAVED] for the card on screen when it is not saved. */
data class StudentOption(val id: Long, val name: String?, val faculty: Faculty?, val index: String, val city: ProfileInfo?) {
    /** "index · city". */
    @Composable
    internal fun details(): String =
        listOf(index, city?.let { profileName(it.id, it.name) }.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")

    companion object {
        /** The database counts from 1. */
        const val UNSAVED = 0L
    }
}

/** [profiles] names the city and knows its faculties. */
internal fun SavedStudent.toOption(profiles: ProfileRegistry): StudentOption {
    val profile = profiles.byId(key.profileId)
    return StudentOption(
        id = id,
        name = displayName(details.firstName, details.lastName),
        faculty = profile?.faculty(key.facultyId) ?: Faculty(key.facultyId),
        index = key.index,
        city = profile?.toInfo(),
    )
}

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
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        DropdownMenuPopup(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(maxWidth),
            popupPositionProvider = rememberMenuPosition(),
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MenuDefaults.containerColor,
                tonalElevation = MenuDefaults.TonalElevation,
                shadowElevation = MenuDefaults.ShadowElevation,
            ) {
                Column(Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.small).verticalScroll(rememberScrollState())) {
                    options.forEach { option ->
                        StudentRow(option, selected = option.id == selectedId, onClick = { onSelect(option.id) })
                    }
                }
            }
        }
    }
}

/**
 * [menuPosition] in the window as it is. Material's own menu takes the size of the window without its bars and cutouts
 * for the whole window, so on a phone on its side it finds no room at the field and opens at the window's edge instead.
 */
@Composable
private fun rememberMenuPosition(): DropdownMenuPopupPositionProvider {
    val density = LocalDensity.current
    val insets = ScreenInsets.scaffold
    val window = LocalWindowInfo.current
    val margin = with(density) { MaterialTheme.spacing.small.roundToPx() }
    return remember(density, insets, window, margin) {
        object : DropdownMenuPopupPositionProvider {
            override var transformOrigin by mutableStateOf(TransformOrigin.Center)
                private set

            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val visible = IntRect(
                    left = insets.getLeft(density, layoutDirection),
                    top = insets.getTop(density),
                    right = window.containerSize.width - insets.getRight(density, layoutDirection),
                    bottom = window.containerSize.height - insets.getBottom(density),
                )
                val position = menuPosition(anchorBounds, popupContentSize, visible, margin)
                // It grows out of the edge of its field.
                val fieldEdge = (anchorBounds.bottom - position.y).toFloat() / popupContentSize.height.coerceAtLeast(1)
                transformOrigin = TransformOrigin(0.5f, fieldEdge.coerceIn(0f, 1f))
                return position
            }
        }
    }
}

/**
 * Where a [menu] opens under its [anchor]: at the anchor's start and right under it, or as much higher as it takes to
 * stay [margin] above the end of the [visible] part of the window. All in the window's own coordinates.
 */
internal fun menuPosition(anchor: IntRect, menu: IntSize, visible: IntRect, margin: Int): IntOffset {
    val lastX = (visible.right - menu.width).coerceAtLeast(visible.left)
    val lastY = (visible.bottom - margin - menu.height).coerceAtLeast(visible.top)
    return IntOffset(anchor.left.coerceIn(visible.left, lastX), anchor.bottom.coerceIn(visible.top, lastY))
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
        val details = option.details()
        if (details.isNotEmpty()) {
            Text(
                details,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            )
        }
    }
}
