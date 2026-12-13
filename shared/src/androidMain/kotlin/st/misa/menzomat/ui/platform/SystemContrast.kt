package st.misa.menzomat.ui.platform

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import st.misa.menzomat.ui.theme.ContrastLevel
import st.misa.menzomat.ui.theme.contrastLevelOf

/** The contrast the user set in the system settings, read once. Android 13 and earlier have no such setting. */
internal fun systemContrastLevel(context: Context): ContrastLevel =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        contrastLevelOf(context.getSystemService(UiModeManager::class.java).contrast)
    } else {
        ContrastLevel.Standard
    }

/** The system contrast, followed while the app is open. */
@Composable
internal fun rememberSystemContrastLevel(): ContrastLevel =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) followContrast() else ContrastLevel.Standard

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun followContrast(): ContrastLevel {
    val context = LocalContext.current
    val uiMode = remember(context) { context.getSystemService(UiModeManager::class.java) }
    var contrast by remember(uiMode) { mutableFloatStateOf(uiMode.contrast) }
    DisposableEffect(uiMode) {
        val listener = UiModeManager.ContrastChangeListener { contrast = it }
        uiMode.addContrastChangeListener(context.mainExecutor, listener)
        onDispose { uiMode.removeContrastChangeListener(listener) }
    }
    return contrastLevelOf(contrast)
}
