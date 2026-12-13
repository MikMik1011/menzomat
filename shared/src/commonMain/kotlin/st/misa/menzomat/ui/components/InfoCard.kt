package st.misa.menzomat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import st.misa.menzomat.ui.theme.spacing

/**
 * A group of [InfoRow]s on a low tonal surface. The rows carry their own labels, so the card has no title.
 * [rowGap] spaces out rows that are each tapped, so they do not read as one block.
 */
@Composable
fun InfoCard(
    modifier: Modifier = Modifier,
    rowGap: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(vertical = MaterialTheme.spacing.small),
            verticalArrangement = Arrangement.spacedBy(rowGap),
            content = content,
        )
    }
}
