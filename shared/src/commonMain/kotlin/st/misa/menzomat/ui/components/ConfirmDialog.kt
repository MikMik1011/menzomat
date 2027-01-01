package st.misa.menzomat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import st.misa.menzomat.ui.theme.errorTint
import st.misa.menzomat.ui.theme.spacing

/** Fixed, so the dialog is the same size in every language instead of shrinking around its text. */
private val DIALOG_WIDTH = 312.dp

/**
 * A question with two answers. The icon says what it is about and the question is centered under it, so there is
 * no body text; [content] is for what the user fills in before answering, and the icon makes way for it on a phone on its
 * side. The two answers share the width under it, the one that acts filled. [destructive] turns the icon's badge and that
 * button red, so a question that throws something away cannot be mistaken for any other.
 */
@Composable
fun ConfirmDialog(
    icon: ImageVector,
    title: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val spacing = MaterialTheme.spacing
    val badgeColors = if (destructive) {
        MaterialTheme.errorTint.let { it.container to it.icon }
    } else {
        colors.secondaryContainer to colors.onSecondaryContainer
    }
    val isLow = !currentWindowAdaptiveInfo().windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    DialogFrame(icon.takeUnless { content != null && isLow }, title, badgeColors, onDismiss, modifier, content) {
        Row(Modifier.fillMaxWidth().padding(top = spacing.large), horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
            OutlinedButton(onClick = onDismiss, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                ButtonLabel(dismissText)
            }
            Button(
                onClick = onConfirm,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors = if (destructive) {
                    ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError)
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) { ButtonLabel(confirmText) }
        }
    }
}

/** Something to read, with one button. Closing it any way is [onDismiss]. */
@Composable
fun MessageDialog(icon: ImageVector, title: String, text: String, buttonText: String, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val spacing = MaterialTheme.spacing
    val badgeColors = colors.secondaryContainer to colors.onSecondaryContainer
    DialogFrame(
        icon, title, badgeColors, onDismiss,
        content = {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = AlertDialogDefaults.textContentColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = spacing.small),
            )
        },
    ) {
        Button(onClick = onDismiss, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().padding(top = spacing.large).heightIn(min = 48.dp)) {
            ButtonLabel(buttonText)
        }
    }
}

/**
 * What the dialogs share: the icon in its badge, the title and the [content] centered under it and, below them, [buttons].
 * Where all that does not fit, such as large text on a phone on its side, the buttons stay and the rest scrolls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogFrame(
    icon: ImageVector?,
    title: String,
    badgeColors: Pair<Color, Color>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: (@Composable () -> Unit)?,
    buttons: @Composable () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    BasicAlertDialog(onDismissRequest = onDismiss, modifier = modifier.width(DIALOG_WIDTH)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column(
                modifier = Modifier
                    .padding(start = spacing.large, end = spacing.large, top = spacing.large + spacing.small, bottom = spacing.large)
                    .semantics { paneTitle = title },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (icon != null) {
                        IconBadge(icon, containerColor = badgeColors.first, contentColor = badgeColors.second, size = 64.dp, glyphSize = 32.dp)
                        Spacer(Modifier.height(spacing.medium))
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        color = AlertDialogDefaults.titleContentColor,
                        textAlign = TextAlign.Center,
                    )
                    content?.invoke()
                }
                buttons()
            }
        }
    }
}
