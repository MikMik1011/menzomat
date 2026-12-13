package st.misa.menzomat.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import st.misa.menzomat.ui.theme.errorTint
import st.misa.menzomat.ui.theme.spacing
import st.misa.menzomat.ui.theme.warning

/** How serious a [Notice] is: something went wrong, something to keep an eye on, or plain information. */
enum class NoticeTone { Error, Warning, Neutral }

@Immutable
private class NoticeColors(val container: Color, val content: Color, val badge: Color, val onBadge: Color)

@Composable
private fun noticeColors(tone: NoticeTone): NoticeColors {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        NoticeTone.Error -> MaterialTheme.errorTint.let { NoticeColors(it.container, it.content, it.icon, it.container) }
        NoticeTone.Warning -> MaterialTheme.warning.let { NoticeColors(it.container, it.content, it.icon, it.container) }
        NoticeTone.Neutral -> NoticeColors(scheme.surfaceContainerHigh, scheme.onSurface, scheme.primary, scheme.onPrimary)
    }
}

/**
 * Every message about the card or the reader looks the same: an icon in a round badge colored by [tone], one
 * line of text, and an optional [action] at the end. [details], when given, sit under that line; a notice that
 * folds them away passes [onClick] with an [onClickLabel] that says what a tap does.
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
) {
    val colors = noticeColors(tone)
    val spacing = MaterialTheme.spacing
    // Between the badge and the text, and around the line: a little more than small, so the badge breathes.
    val gap = spacing.small + spacing.extraSmall
    Surface(
        modifier = modifier.fillMaxWidth().animateContentSize(),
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
                Box(
                    modifier = Modifier.size(BadgeSize).background(colors.badge, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.onBadge,
                        modifier = Modifier.size(GlyphSize)
                            .then(if (iconCrossedOut) Modifier.crossedOut(colors.onBadge, colors.badge) else Modifier),
                    )
                }
                Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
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

private val BadgeSize = 36.dp
private val GlyphSize = 20.dp
