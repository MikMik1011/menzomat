package st.misa.menzomat.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.window.core.layout.WindowSizeClass
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.profile_close
import st.misa.menzomat.ui.theme.spacing

/** A few rows to pick one of under a [title]. */
@Composable
fun PickerSheet(title: String, onDismiss: () -> Unit, rows: @Composable ColumnScope.() -> Unit) =
    SheetOrDialog(title = { Text(title) }, onDismiss, rows)

/**
 * A bottom sheet, fully open and above the keyboard, or a dialog with a Close button in a wide window. Turning the phone
 * can make one the other, so what [content] has to keep over that belongs above it. A tap beside a text field leaves it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetOrDialog(title: @Composable () -> Unit, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val isWide = currentWindowAdaptiveInfo().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    if (isWide) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Box(Modifier.fillMaxWidth().leavesFieldOnTap()) { title() } },
            text = { Column(Modifier.leavesFieldOnTap().verticalScroll(rememberScrollState()), content = content) },
            confirmButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.profile_close)) } },
        )
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
        ) {
            Column(
                Modifier.fillMaxWidth().leavesFieldOnTap()
                    .verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = MaterialTheme.spacing.medium),
            ) {
                Box(Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)) {
                    ProvideTextStyle(MaterialTheme.typography.titleLarge, title)
                }
                content()
            }
        }
    }
}

/** Nothing else in a sheet takes the focus from a text field. */
@Composable
private fun Modifier.leavesFieldOnTap(): Modifier {
    val focusManager = LocalFocusManager.current
    return pointerInput(focusManager) { detectTapGestures { focusManager.clearFocus() } }
}
