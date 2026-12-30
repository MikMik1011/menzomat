package st.misa.menzomat.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import org.koin.mp.KoinPlatform
import st.misa.menzomat.card.presentation.widget.notShownYet
import st.misa.menzomat.card.presentation.widget.widgetInputs
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * What the app wires up for the home-screen widget. Its receivers live in the app; they call these.
 */
object MenzomatWidgets {
    private const val TAG = "MenzomatWidgets"

    // A widget removed while its redraw waits makes Glance throw; that must not take the app down with it.
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> Log.w(TAG, "widget redraw failed", e) },
    )

    /**
     * Call once per process, on the main thread, after Koin has started. Redraws placed widgets whenever their card,
     * the profile selection, the theme settings or the system's look ([WidgetLook]) change, and on Android 15 and later
     * gives the picker previews drawn from the real layout.
     *
     * @param refreshReceiver declared in the manifest; its `onReceive` calls [refresh].
     * @param pickerReceivers the widget's receivers, one per picker entry.
     */
    fun install(
        context: Context,
        refreshReceiver: Class<out BroadcastReceiver>,
        pickerReceivers: List<Class<out GlanceAppWidgetReceiver>>,
    ) {
        val startedAt = System.currentTimeMillis()
        val app = context.applicationContext
        WidgetRefresh.receiverClass = refreshReceiver
        val koin = KoinPlatform.getKoin()
        // Widgets placed before an update that disabled the receiver until one is placed still need it.
        scope.launch { WidgetRefresh.setReceiverEnabled(app, anyPlaced(app)) }
        scope.launch {
            val inputs = widgetInputs(koin.get(), koin.get(), koin.get(), koin.get())
            // Placed widgets show the first value already, unless this version has not drawn them yet or a redraw was
            // missed. Redrawing them anyway would hold up a widget just placed from the picker, which is often what
            // started this process.
            val version = InstalledVersion(app)
            val missedRefresh = WidgetRefresh.restore(app)
            val lookChanged = WidgetLook.changedSinceDrawn(app)
            (if (version.isDone(DRAWN) && !missedRefresh && !lookChanged) inputs.notShownYet(startedAt) else inputs).collect {
                // A failed redraw is logged; the next change still redraws.
                if (redrawLogged(app)) version.markDone(DRAWN)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            scope.launch { WidgetPreviews.publish(app, pickerReceivers) }
        }
        // A running session reads its colors again with the time, so this redraws those too.
        WidgetLook.follow(app) {
            WidgetClock.changes.update { it + 1 }
            scope.launch { redrawLogged(app) }
        }
    }

    /**
     * A meal stopped being served, next month's meals went on sale or a month began, or the phone's clock, time zone or
     * language changed: redraws every placed widget for the time now, in the language now. For the refresh receiver.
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

    /**
     * For each picker entry's `onAppWidgetOptionsChanged` before Android 12, ahead of Glance's, which redraws a running
     * session for the new size: the session reads the launcher's report of it again too.
     */
    fun beforeGlanceResize() {
        WidgetResizes.count.update { it + 1 }
    }

    /** For each picker entry's `onDeleted`: forgets the sizes the removed widgets were shown at. */
    fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetSizeMemory(context).forget(appWidgetIds)
        WidgetGridStore.forget(context, appWidgetIds)
    }

    /**
     * Redraws every placed widget after the sizes sent to the launcher changed. A running session also reads its
     * widget's real size again, which it knows only by the sizes sent before.
     */
    internal fun redrawAll(context: Context) {
        WidgetResizes.count.update { it + 1 }
        val app = context.applicationContext
        scope.launch { MenzomatWidget().updateAll(app) }
    }

    private suspend fun redrawLogged(app: Context): Boolean = try {
        MenzomatWidget().updateAll(app)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "widget redraw failed", e)
        false
    }

    /** For each picker entry's `onEnabled`: a widget is placed, so the time, zone and language changes matter. */
    fun onEnabled(context: Context) {
        WidgetRefresh.setReceiverEnabled(context, true)
    }

    /**
     * For each picker entry's `onDisabled`: once no widget of any entry is left, nothing needs redrawing on time, and
     * the clock, zone and language changes no longer need to start the app.
     */
    fun onDisabled(context: Context) {
        if (!anyPlaced(context)) {
            WidgetRefresh.schedule(context, null)
            WidgetRefresh.setReceiverEnabled(context, false)
        }
    }

    private fun anyPlaced(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return manager.getInstalledProvidersForPackage(context.packageName, null).any { manager.getAppWidgetIds(it.provider).isNotEmpty() }
    }
}

/**
 * Counts resizes, and changes of the sizes sent to the launcher. Glance reads a widget's size only when its session
 * starts, so a running session reads it again when this changes; [MenzomatWidgets.onResized] and
 * [MenzomatWidgets.redrawAll] start one when none runs.
 */
internal object WidgetResizes {
    val count = MutableStateFlow(0)
}

/**
 * Counts redraws for a new time, language or look. A running session keeps the time it read until its own timer, and
 * the words and colors it loaded; it reads them again when this changes, so such a change shows at once.
 * [MenzomatWidgets.refresh] starts a session when none runs.
 */
internal object WidgetClock {
    val changes = MutableStateFlow(0)
}

/**
 * One inexact alarm for the next time the widget changes on its own. Not a wakeup alarm, and inexact, so it needs
 * no permission and may come a few minutes late. Alarms do not survive a reboot or a force-stop, so the time is saved
 * and [restore] sets it again when the app starts; after a reboot the widget's update sets it too.
 */
internal object WidgetRefresh {
    var receiverClass: Class<out BroadcastReceiver>? = null

    private val ALARM_WINDOW = 10.minutes
    private const val PREFERENCES = "widget_refresh"
    private const val DUE_AT = "due_at"

    fun schedule(context: Context, at: LocalDateTime?) {
        val receiver = receiverClass ?: return
        val dueAt = at?.toEpochMillis()
        val editor = preferences(context).edit()
        (if (dueAt == null) editor.remove(DUE_AT) else editor.putLong(DUE_AT, dueAt)).apply()
        setAlarm(context, receiver, dueAt)
    }

    /** Sets the saved alarm again; true when its time has already passed, so the widgets need redrawing now. */
    fun restore(context: Context): Boolean {
        val receiver = receiverClass ?: return false
        val dueAt = preferences(context).getLong(DUE_AT, 0).takeIf { it > 0 } ?: return false
        if (dueAt <= System.currentTimeMillis()) return true
        setAlarm(context, receiver, dueAt)
        return false
    }

    private fun setAlarm(context: Context, receiver: Class<out BroadcastReceiver>, dueAt: Long?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val alarmIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, receiver),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (dueAt == null) {
            alarms.cancel(alarmIntent)
        } else {
            alarms.setWindow(AlarmManager.RTC, dueAt, ALARM_WINDOW.inWholeMilliseconds, alarmIntent)
        }
    }

    private fun preferences(context: Context): SharedPreferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    /** The receiver is disabled in the manifest, so the system starts the app for it only while a widget is placed. */
    fun setReceiverEnabled(context: Context, enabled: Boolean) {
        val receiver = receiverClass ?: return
        val state = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val component = ComponentName(context, receiver)
        if (context.packageManager.getComponentEnabledSetting(component) != state) {
            context.packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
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
