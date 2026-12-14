package st.misa.menzomat.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * The sizes sent to the launcher: one per span of its learned grid, or [WidgetSizes.fallback] until it is learned.
 * Glance reads the sizes while it draws, so a session draws the newly learned ones as soon as they change, without
 * waiting for a new session. The launcher then switches between them at once on a resize, each already drawn for its
 * real size.
 */
internal object WidgetBreakpoints : AbstractSet<DpSize>() {
    private var current by mutableStateOf(WidgetSizes.fallback)

    override val size: Int get() = current.size

    override fun iterator(): Iterator<DpSize> = current.iterator()

    /** The sizes that are real ones, spans of a grid learned exactly; each is drawn for itself. */
    @Volatile
    var exact: Set<DpSize> = emptySet()
        private set

    /** The rows of the learned grid, as far as they are known. */
    var rows: GridAxis? by mutableStateOf(null)
        private set

    /** Sends the sizes of [grid], or the fallback ones; true when they changed. */
    fun use(grid: WidgetGrid, maxSize: DpSize): Boolean {
        rows = grid.y
        val next = grid.breakpoints(maxSize) ?: WidgetSizes.fallback
        exact = if (grid.isKnown) next - WidgetSizes.compact else emptySet()
        if (next == current) return false
        current = next
        return true
    }
}

/**
 * The launcher's grid as learned so far, and the last report of each placed widget it is learned from, saved so they
 * outlive the app's process. Learned on Android 12 and later, where launchers place a widget at the cells its picker
 * entry asks for, and only from the home screen.
 */
internal object WidgetGridStore {
    private const val PREFERENCES = "widget_grid"
    private const val GRID = "grid"
    private const val MAX_SIZE = "max_size"
    private const val SEEDED = "seeded"

    @Volatile
    private var loaded = false

    /** Sends the saved grid's sizes from the first session of the process on. */
    fun load(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val preferences = preferences(context)
            if (!preferences.getBoolean(SEEDED, false)) markEarlierWidgetsSeen(context, preferences)
            val maxSize = preferences.getString(MAX_SIZE, null)?.decodeSize()
            if (maxSize != null) WidgetBreakpoints.use(decodeGrid(preferences.getString(GRID, null)), maxSize)
            loaded = true
        }
    }

    /** Learns from what the launcher reports for [appWidgetId] now; true when the sizes sent to it changed. */
    @Synchronized
    fun learn(context: Context, appWidgetId: Int, options: Bundle): Boolean {
        load(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val category = options.getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        if (category != AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) return false
        // The launcher reports a size per orientation; the grid is learned for the upright one, the tallest.
        val uprightSize = options.realWidgetSizes().minByOrNull { it.width.value / it.height.value } ?: return false
        val providerInfo = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId) ?: return false
        val density = context.resources.displayMetrics.density
        val maxSize = DpSize((providerInfo.maxResizeWidth / density).dp, (providerInfo.maxResizeHeight / density).dp)
        val placedCells = (providerInfo.targetCellWidth to providerInfo.targetCellHeight).takeIf { it.first > 0 && it.second > 0 }

        val preferences = preferences(context)
        val savedGrid = preferences.getString(GRID, null)
        val savedWidget = preferences.getString(key(appWidgetId), null)
        val learned = learn(decodeGrid(savedGrid), decodeSeen(savedWidget), uprightSize, placedCells)
        val encodedGrid = encodeGrid(learned.grid)
        val encodedWidget = encodeSeen(learned.widget)
        val encodedMaxSize = maxSize.encode()
        if (encodedGrid != savedGrid || encodedWidget != savedWidget || encodedMaxSize != preferences.getString(MAX_SIZE, null)) {
            preferences.edit().putString(GRID, encodedGrid).putString(key(appWidgetId), encodedWidget).putString(MAX_SIZE, encodedMaxSize).apply()
        }
        return WidgetBreakpoints.use(learned.grid, maxSize)
    }

    /**
     * Widgets placed before the grid was learned may have been resized since, so the cells their picker entry asks for
     * say nothing about them: they are kept as seen, with their cells unknown. They are the ones whose sizes were
     * remembered before ([WidgetSizeMemory]); on a new install there are none.
     */
    private fun markEarlierWidgetsSeen(context: Context, preferences: SharedPreferences) {
        val manager = AppWidgetManager.getInstance(context)
        val editor = preferences.edit()
        WidgetSizeMemory.placedWidgets(context).filterNot { preferences.contains(key(it)) }.forEach { appWidgetId ->
            val uprightSize = manager.getAppWidgetOptions(appWidgetId).realWidgetSizes().minByOrNull { it.width.value / it.height.value }
            editor.putString(key(appWidgetId), encodeSeen(SeenWidget(null, null, uprightSize ?: DpSize.Zero)))
        }
        editor.putBoolean(SEEDED, true).apply()
    }

    fun forget(context: Context, appWidgetIds: IntArray) {
        val editor = preferences(context).edit()
        appWidgetIds.forEach { editor.remove(key(it)) }
        editor.apply()
    }

    private fun preferences(context: Context) = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    private fun key(appWidgetId: Int) = "widget_$appWidgetId"
}
