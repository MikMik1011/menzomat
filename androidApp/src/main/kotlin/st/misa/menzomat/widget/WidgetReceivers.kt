package st.misa.menzomat.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import st.misa.menzomat.ui.platform.PinnableWidget

/**
 * The widget picker lists one entry per receiver, so the user picks the size a widget starts at. Every entry shows
 * the same [MenzomatWidget], which can then be resized from one cell to four by three.
 */
abstract class MealsWidgetReceiver(entry: WidgetPickerEntry) : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MenzomatWidget(entry)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MenzomatWidgets.onResized(this, context, appWidgetId)
        } else {
            MenzomatWidgets.beforeGlanceResize()
            super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        MenzomatWidgets.onDeleted(context, appWidgetIds)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        MenzomatWidgets.onEnabled(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        MenzomatWidgets.onDisabled(context)
    }
}

/** "Next meal", 1×1. */
class NextMealWidgetReceiver : MealsWidgetReceiver(WidgetPickerEntry.NextMeal)

/** "Meals", 3×1. */
class MealsWideWidgetReceiver : MealsWidgetReceiver(WidgetPickerEntry.MealsWide)

/** "Meals", 2×3. */
class MealsRowsWidgetReceiver : MealsWidgetReceiver(WidgetPickerEntry.MealsRows)

/** "Meals", 3×2. */
class MealsLargeWidgetReceiver : MealsWidgetReceiver(WidgetPickerEntry.MealsLarge)

val widgetPickerReceivers = listOf(
    NextMealWidgetReceiver::class.java,
    MealsWideWidgetReceiver::class.java,
    MealsRowsWidgetReceiver::class.java,
    MealsLargeWidgetReceiver::class.java,
)

/** The picker entry Settings adds for [widget]. */
fun receiverOf(widget: PinnableWidget): Class<out MealsWidgetReceiver> = when (widget) {
    PinnableWidget.NextMeal -> NextMealWidgetReceiver::class.java
    PinnableWidget.MealsWide -> MealsWideWidgetReceiver::class.java
    PinnableWidget.MealsLarge -> MealsLargeWidgetReceiver::class.java
    PinnableWidget.MealsRows -> MealsRowsWidgetReceiver::class.java
}

/**
 * The alarm set for when a meal stops being served, next month's meals go on sale or a month begins, and the phone's
 * clock, time zone or language changing.
 */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = MenzomatWidgets.refresh(this, context)
}
