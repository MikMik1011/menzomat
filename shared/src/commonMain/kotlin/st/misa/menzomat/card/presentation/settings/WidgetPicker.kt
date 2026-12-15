package st.misa.menzomat.card.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.settings_widget_add
import st.misa.menzomat.shared.resources.settings_widget_meals
import st.misa.menzomat.shared.resources.settings_widget_next_meal
import st.misa.menzomat.shared.resources.settings_widget_size
import st.misa.menzomat.shared.resources.settings_widget_size_description
import st.misa.menzomat.ui.components.BadgeSize
import st.misa.menzomat.ui.components.DetailRow
import st.misa.menzomat.ui.components.PickerSheet
import st.misa.menzomat.ui.platform.PinnableWidget
import st.misa.menzomat.ui.theme.spacing

/** The widgets of the system's picker, each with the cells it takes. Picking one closes this; the system asks the rest. */
@Composable
internal fun WidgetPicker(onPick: (PinnableWidget) -> Unit, onDismiss: () -> Unit) {
    PickerSheet(stringResource(Res.string.settings_widget_add), onDismiss) {
        PinnableWidget.entries.forEach { widget ->
            DetailRow(
                label = stringResource(if (widget == PinnableWidget.NextMeal) Res.string.settings_widget_next_meal else Res.string.settings_widget_meals),
                detail = stringResource(Res.string.settings_widget_size, widget.columns, widget.rows),
                detailDescription = stringResource(Res.string.settings_widget_size_description, widget.columns, widget.rows),
                leading = { WidgetCells(widget) },
                onClick = {
                    onPick(widget)
                    onDismiss()
                },
            )
        }
    }
}

/** The widget's shape in home-screen cells, which tells apart the entries that share a name. */
@Composable
private fun WidgetCells(widget: PinnableWidget) {
    val gap = MaterialTheme.spacing.extraSmall
    Box(Modifier.size(BadgeSize), contentAlignment = Alignment.Center) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(widget.rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(widget.columns) {
                        Box(Modifier.size(CellSize).background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall))
                    }
                }
            }
        }
    }
}

/** Three cells a side fit the space of a row's icon. */
private val CellSize = 9.dp
