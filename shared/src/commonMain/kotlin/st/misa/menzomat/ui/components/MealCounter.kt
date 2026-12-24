package st.misa.menzomat.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import st.misa.menzomat.ui.theme.LocalReducedMotion
import st.misa.menzomat.ui.theme.effectsSpec
import st.misa.menzomat.ui.theme.spatialSpec

/**
 * One big number with a caption. Reads as a single unit: "Ručak: 2". In a space too narrow for them, both are made
 * smaller instead of breaking. [countColor] dims the number alone: the small caption would not be readable in a fainter
 * color.
 */
@Composable
fun MealCounter(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
    countColor: Color = LocalContentColor.current,
) {
    val reducedMotion = LocalReducedMotion.current
    val slideSpec = spatialSpec<IntOffset>()
    val fadeSpec = effectsSpec<Float>()
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = "$label: $count" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (slideInVertically(slideSpec) { it / 2 } + fadeIn(fadeSpec)) togetherWith (slideOutVertically(slideSpec) { -it / 2 } + fadeOut(fadeSpec))
                }
            },
            label = "meal count",
        ) { value ->
            CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.displayLarge.copy(color = countColor)) {
                ButtonLabel(value.toString(), smallestShare = 0.3f)
            }
        }
        CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.labelLarge) {
            ButtonLabel(label)
        }
    }
}
