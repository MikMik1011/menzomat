package st.misa.menzomat.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import st.misa.menzomat.ui.theme.ContrastLevel
import st.misa.menzomat.ui.theme.LocalContrastLevel
import st.misa.menzomat.ui.theme.errorTintColors
import st.misa.menzomat.ui.theme.spacing
import st.misa.menzomat.ui.theme.spatialSpec
import st.misa.menzomat.ui.theme.warningColors

/** How serious a [Notice] is: something went wrong, something to keep an eye on, or plain information. */
enum class NoticeTone { Error, Warning, Neutral }

@Immutable
internal class NoticeColors(val container: Color, val content: Color, val badge: Color, val onBadge: Color)

internal fun noticeColors(tone: NoticeTone, scheme: ColorScheme, contrast: ContrastLevel = ContrastLevel.Standard): NoticeColors = when (tone) {
    NoticeTone.Error -> errorTintColors(scheme).let { NoticeColors(it.container, it.content, it.icon, it.container) }
    NoticeTone.Warning -> warningColors(scheme, contrast).let { NoticeColors(it.container, it.content, it.icon, it.container) }
    NoticeTone.Neutral -> NoticeColors(scheme.surfaceContainerHigh, scheme.onSurface, scheme.primary, scheme.onPrimary)
}

/**
 * Every message about the card or the reader looks the same: an icon in a round badge colored by [tone], one
 * line of text, and an optional [action] at the end (a [NoticeTextAction], or an icon). [details], when given,
 * sit under that line; a notice that folds them away passes [onClick] with an [onClickLabel] that says what a tap does.
 * [isHeading] marks the line as a heading, for a notice that heads what follows it.
 */
@Composable
fun Notice(
    text: String,
    icon: ImageVector,
    tone: NoticeTone,
    modifier: Modifier = Modifier,
    iconCrossedOut: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    action: (@Composable () -> Unit)? = null,
    details: (@Composable ColumnScope.() -> Unit)? = null,
    isHeading: Boolean = false,
) {
    val colors = noticeColors(tone, MaterialTheme.colorScheme, LocalContrastLevel.current)
    val spacing = MaterialTheme.spacing
    // Between the badge and the text, and around the line: a little more than small, so the badge breathes.
    val gap = spacing.small + spacing.extraSmall
    Surface(
        modifier = modifier.fillMaxWidth().animateContentSize(spatialSpec()),
        shape = MaterialTheme.shapes.large,
        color = colors.container,
        contentColor = colors.content,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick) else Modifier)
                    .padding(gap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                IconBadge(icon, containerColor = colors.badge, contentColor = colors.onBadge, crossedOut = iconCrossedOut)
                Text(
                    text,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f).then(if (isHeading) Modifier.semantics { heading() } else Modifier),
                )
                if (action != null) {
                    CompositionLocalProvider(LocalContentColor provides colors.content) { action() }
                }
            }
            if (details != null) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        // Lined up with the text, under the badge's column.
                        .padding(start = gap + BadgeSize + gap, end = spacing.medium, bottom = gap),
                    verticalArrangement = Arrangement.spacedBy(spacing.extraSmall),
                    content = details,
                )
            }
        }
    }
}

/**
 * A text button at the end of a [Notice], in the notice's text color. Material's text button is in the primary
 * color, which is not readable on every tone's fill; the notice's text color always is (`ContrastTest`).
 */
@Composable
fun NoticeTextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
    ) { Text(text) }
}
