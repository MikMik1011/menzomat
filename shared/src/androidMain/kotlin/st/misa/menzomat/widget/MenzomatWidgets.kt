package st.misa.menzomat.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import org.koin.mp.KoinPlatform
import st.misa.menzomat.card.presentation.widget.widgetInputs
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * What the app wires up for the home-screen widget. Its receivers live in the app; they call these.
 */
object MenzomatWidgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Call once per process, after Koin has started. Redraws placed widgets whenever the stored card, the profile
     * selection or the theme settings change, and on Android 15 and later gives the picker previews drawn from
     * the real layout.
     *
     * @param refreshReceiver declared in the manifest; its `onReceive` calls [refresh].
     * @param pickerReceivers the widget's receivers, one per picker entry.
     */
    fun install(
        context: Context,
        refreshReceiver: Class<out BroadcastReceiver>,
        pickerReceivers: List<Class<out GlanceAppWidgetReceiver>>,
    ) {
        val app = context.applicationContext
        WidgetRefresh.receiverClass = refreshReceiver
        val koin = KoinPlatform.getKoin()
        scope.launch {
            val inputs = widgetInputs(koin.get(), koin.get())
            // Placed widgets show the first value already, unless this version has not drawn them yet. Redrawing them
            // anyway would hold up a widget just placed from the picker, which is often what started this process.
            val version = InstalledVersion(app)
            (if (version.isDone(DRAWN)) inputs.drop(1) else inputs).collect {
                MenzomatWidget().updateAll(app)
                version.markDone(DRAWN)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            scope.launch { WidgetPreviews.publish(app, pickerReceivers) }
        }
    }

    /**
     * A meal stopped being served or a month began, or the phone's clock or time zone changed: redraws every placed
     * widget for the time now. For the refresh receiver.
     */
    fun refresh(receiver: BroadcastReceiver, context: Context) {
        WidgetClock.changes.update { it + 1 }
        val pending = receiver.goAsync()
        scope.launch {
            try {
                MenzomatWidget().updateAll(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    /**
     * For each picker entry's `onAppWidgetOptionsChanged` on Android 12 and later, in place of Glance's, which leaves
     * a resize to the launcher there. The widget's session learns the launcher's grid from the new size, so later
     * resizes are drawn ahead ([WidgetBreakpoints]), and redraws the widget wherever its new size is not one of those.
     */
    fun onResized(receiver: BroadcastReceiver, context: Context, appWidgetId: Int) {
        WidgetResizes.count.update { it + 1 }
        val pending = receiver.goAsync()
        scope.launch {
            try {
                val app = context.applicationContext
                MenzomatWidget().update(app, GlanceAppWidgetManager(app).getGlanceIdBy(appWidgetId))
            } finally {
                pending.finish()
            }
        }
    }

    /** For each picker entry's `onDeleted`: forgets the sizes the removed widgets were shown at. */
    fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetSizeMemory(context).forget(appWidgetIds)
        WidgetGridStore.forget(context, appWidgetIds)
    }

    /** Redraws every placed widget, as when the sizes sent to the launcher change. */
    internal fun redrawAll(context: Context) {
        val app = context.applicationContext
        scope.launch { MenzomatWidget().updateAll(app) }
    }

    /** For each picker entry's `onDisabled`: once no widget of any entry is left, nothing needs redrawing on time. */
    fun onDisabled(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val placed = manager.getInstalledProvidersForPackage(context.packageName, null)
            .any { manager.getAppWidgetIds(it.provider).isNotEmpty() }
        if (!placed) WidgetRefresh.schedule(context, null)
    }
}

/**
 * Counts resizes. Glance reads a widget's size only when its session starts, so a running session reads it again
 * when this changes; [MenzomatWidgets.onResized] starts one when none runs.
 */
internal object WidgetResizes {
    val count = MutableStateFlow(0)
}

/**
 * Counts redraws for a new time. A running session keeps the time it read until its own timer; it reads the time
 * again when this changes, so a clock or time zone change shows at once. [MenzomatWidgets.refresh] starts a session
 * when none runs.
 */
internal object WidgetClock {
    val changes = MutableStateFlow(0)
}

/**
 * One inexact alarm for the next time the widget changes on its own. Not a wakeup alarm, and inexact, so it needs
 * no permission and may come a few minutes late. Alarms do not survive a reboot; the widget's next update sets it again.
 */
internal object WidgetRefresh {
    var receiverClass: Class<out BroadcastReceiver>? = null

    private val ALARM_WINDOW = 10.minutes

    fun schedule(context: Context, at: LocalDateTime?) {
        val receiver = receiverClass ?: return
        val alarms = context.getSystemService(AlarmManager::class.java)
        val alarmIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, receiver),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (at == null) {
            alarms.cancel(alarmIntent)
        } else {
            alarms.setWindow(AlarmManager.RTC, at.toEpochMillis(), ALARM_WINDOW.inWholeMilliseconds, alarmIntent)
        }
    }
}

private const val DRAWN = "drawn"

/** What has been done for the installed version of the app; an update does it again. */
private class InstalledVersion(context: Context) {
    val preferences: SharedPreferences = context.getSharedPreferences("widget_version", Context.MODE_PRIVATE)
    private val installedAt = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime

    fun isDone(key: String): Boolean = preferences.getLong(key, 0) == installedAt

    fun markDone(key: String) = preferences.edit().putLong(key, installedAt).apply()
}

/**
 * The system keeps the generated previews, so each entry's is sent once per installed version. It takes two per entry
 * an hour and refuses the rest, so one refused is sent again an hour later. Drawing them takes a moment, so they wait
 * until a widget placed from the picker, which may be what started the process, has been drawn.
 */
private object WidgetPreviews {
    private const val RETRY_AT = "previews_retry_at"
    private const val TAG = "MenzomatWidgets"
    private val START_DELAY = 10.seconds
    private val RETRY_DELAY = 1.hours

    suspend fun publish(context: Context, receivers: List<Class<out GlanceAppWidgetReceiver>>) {
        val version = InstalledVersion(context)
        val unsent = receivers.filterNot { version.isDone(previewKey(it)) }
        if (unsent.isEmpty() || System.currentTimeMillis() < version.preferences.getLong(RETRY_AT, 0)) return
        delay(START_DELAY)
        val manager = GlanceAppWidgetManager(context)
        val refused = unsent.filterNot { receiver ->
            val result = runCatching { manager.setWidgetPreviews(receiver.kotlin) }.getOrNull()
            (result == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS).also { if (it) version.markDone(previewKey(receiver)) }
        }
        if (refused.isNotEmpty()) {
            val retryAt = System.currentTimeMillis() + RETRY_DELAY.inWholeMilliseconds
            version.preferences.edit().putLong(RETRY_AT, retryAt).apply()
            Log.i(TAG, "widget previews refused, sent again in an hour: ${refused.map { it.simpleName }}")
        }
    }

    private fun previewKey(receiver: Class<*>) = "preview_${receiver.name}"
}
