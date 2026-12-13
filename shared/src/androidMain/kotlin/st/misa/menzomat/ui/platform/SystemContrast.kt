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
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) followSystemContrastLevel() else ContrastLevel.Standard

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun followSystemContrastLevel(): ContrastLevel {
    val context = LocalContext.current
    val uiModeManager = remember(context) { context.getSystemService(UiModeManager::class.java) }
    var contrastValue by remember(uiModeManager) { mutableFloatStateOf(uiModeManager.contrast) }
    DisposableEffect(uiModeManager) {
        val listener = UiModeManager.ContrastChangeListener { contrastValue = it }
        uiModeManager.addContrastChangeListener(context.mainExecutor, listener)
        onDispose { uiModeManager.removeContrastChangeListener(listener) }
    }
    return contrastLevelOf(contrastValue)
}
