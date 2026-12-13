package st.misa.menzomat.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/** True when the user turned animations off. Provided by [MenzomatTheme] from the platform. */
val LocalReducedMotion = compositionLocalOf { false }

/** For things that move or change size: the theme's motion scheme, or an instant change when animations are off. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> spatialSpec(): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else MaterialTheme.motionScheme.defaultSpatialSpec()

/** For fades and color changes: the theme's motion scheme, or an instant change when animations are off. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> effectsSpec(): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else MaterialTheme.motionScheme.defaultEffectsSpec()
