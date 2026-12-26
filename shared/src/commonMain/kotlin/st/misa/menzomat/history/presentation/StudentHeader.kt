package st.misa.menzomat.history.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.history.presentation.components.rememberUnlessLeft
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.holder_unknown
import st.misa.menzomat.ui.components.ExpandChevron
import st.misa.menzomat.ui.components.ZERO_WIDTH_SPACE
import st.misa.menzomat.ui.components.breakAfterHyphens
import st.misa.menzomat.ui.theme.spacing

/**
 * Whose card or history the page shows, the same on both tabs: the name over [lines]. With [options] to choose from,
 * the whole header is a button that opens a menu of them; without, there is nothing to tap.
 */
@Composable
internal fun StudentHeader(
    name: String?,
    lines: List<String>,
    options: List<StudentOption>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    openLabel: String? = null,
) {
    // Set in from the cards, as the top bar's title is, so the page's text starts on one line.
    val inset = Modifier.padding(horizontal = MaterialTheme.spacing.small)
    if (options.isEmpty()) {
        Column(inset.semantics(mergeDescendants = true) {}) { HeaderLines(name, lines) }
        return
    }
    var menuOpen by rememberUnlessLeft(false)
    Column {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.DropdownList, onClickLabel = openLabel) { menuOpen = true }
                .then(inset),
        ) {
            HeaderLines(name, lines) { ExpandChevron(menuOpen) }
        }
        StudentMenu(
            expanded = menuOpen,
            options = options,
            selectedId = selectedId,
            onSelect = {
                menuOpen = false
                onSelect(it)
            },
            onDismiss = { menuOpen = false },
        )
    }
}

@Composable
private fun HeaderLines(name: String?, lines: List<String>, nameEnd: (@Composable () -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
        Name(name ?: stringResource(Res.string.holder_unknown), Modifier.weight(1f, fill = false))
        nameEnd?.invoke()
    }
    lines.forEach { Text(it, style = MaterialTheme.typography.titleMedium) }
}

/**
 * A name that goes on to a new line between its words only. Where one of them is longer than a line, as at large fonts,
 * each word gets a line of its own and that one ends with an ellipsis.
 */
@Composable
private fun Name(name: String, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.headlineMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val breakable = name.breakAfterHyphens()
    BoxWithConstraints(modifier.semantics { heading() }) {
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
