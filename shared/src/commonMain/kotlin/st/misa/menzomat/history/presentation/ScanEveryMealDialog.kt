package st.misa.menzomat.history.presentation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.history_got_it
import st.misa.menzomat.shared.resources.history_scan_every_meal
import st.misa.menzomat.shared.resources.history_scan_every_meal_why
import st.misa.menzomat.ui.components.MessageDialog

/** Shown once history is turned on: its meals are only as complete as the scans. */
@Composable
internal fun ScanEveryMealDialog(onDismiss: () -> Unit) {
    MessageDialog(
        icon = Icons.Rounded.Nfc,
        title = stringResource(Res.string.history_scan_every_meal),
        text = stringResource(Res.string.history_scan_every_meal_why),
        buttonText = stringResource(Res.string.history_got_it),
        onDismiss = onDismiss,
    )
}
