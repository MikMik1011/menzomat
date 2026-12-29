package st.misa.menzomat.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.action.Action
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.yearMonth
import org.koin.mp.KoinPlatform
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.UpcomingMeal
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.card.presentation.widget.MealsWidgetState
import st.misa.menzomat.card.presentation.widget.WidgetInput
import st.misa.menzomat.card.presentation.widget.mealsWidgetState
import st.misa.menzomat.card.presentation.widget.refreshAt
import st.misa.menzomat.card.presentation.widget.widgetInputs
import st.misa.menzomat.ui.platform.AndroidDateFormatter
import st.misa.menzomat.ui.platform.DateFormatter
import kotlin.time.Clock

/** The widget picker's entries, one receiver each: the span a widget starts at, and the size its preview is drawn for. */
enum class WidgetPickerEntry(internal val previewSize: DpSize) {
    /** 1×1. */
    NextMeal(WidgetSizes.Tiny),

    /** 3×1. */
    MealsWide(WidgetSizes.Wide),

    /** 2×3, tall enough for the meals left to buy. Launcher3 has no preview box for a 1×3 on phones and crops one. */
    MealsRows(DpSize(150.dp, 280.dp)),

    /** 3×2, as wide as the 3×1 and short of the extra rows a 4×3 has. */
    MealsLarge(DpSize(WidgetSizes.Large.width, 180.dp)),
}

/**
 * The home-screen widget: the stored card's meals and cash, laid out for its real size, one layout per span of the
 * launcher's grid once it is learned. Every picker entry shows this
 * one widget, so any placed widget can be resized from one cell to four by three.
 *
 * @param entry the picker entry whose preview this draws; updating placed widgets needs none.
 */
class MenzomatWidget(entry: WidgetPickerEntry = WidgetPickerEntry.MealsLarge) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetBreakpoints)

    /**
     * One layout per preview. The launcher draws a preview with several twice, first the smallest and then the one
     * for its box, and may keep the first; each extra layout also adds to what it loads for every entry.
     */
    override val previewSizeMode = SizeMode.Responsive(setOf(entry.previewSize))

    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val koin = KoinPlatform.getKoin()
        val inputs = widgetInputs(koin.get(), koin.get())
        val openApp = openAppAction(context)
        val textMeasure = PaintTextMeasure(context)
        val manager = AppWidgetManager.getInstance(context)
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val sizeMemory = WidgetSizeMemory(context)
        WidgetGridStore.load(context)
        val placementUpdates = WidgetResizes.count
            .map {
                val options = manager.getAppWidgetOptions(appWidgetId)
                // A running session draws the new sizes by itself; the other widgets may need a session for them.
                if (WidgetGridStore.learn(context, appWidgetId, options)) MenzomatWidgets.redrawAll(context)
                val isOnLockScreen = options.isOnLockScreen
                Placement(sizeMemory.rememberRealSizes(appWidgetId, options.realWidgetSizes(), isOnLockScreen), isOnLockScreen)
            }
            .flowOn(Dispatchers.IO)
        // The words are loaded again when the time is read again, which a language change also asks for.
        val inputsAndWords = combine(inputs, WidgetClock.changes.map { WidgetStrings.load() }, ::Pair)
        val shownUpdates = inputsAndWords.transformLatest { (input, strings) ->
            // Made together with the words, since it reads the language only then.
            val dates = AndroidDateFormatter(context)
            while (true) {
                val now = localNow()
                val state = mealsWidgetState(input.stored.decoded, now)
                emit(Shown(input, state, strings, dates))
                val refreshAt = state.refreshAt(now)
                // The alarm redraws the widget once this session is over; while it lasts, so does this.
                WidgetRefresh.schedule(context, refreshAt)
                if (refreshAt == null) break
                delay(refreshAt.toEpochMillis() - System.currentTimeMillis())
            }
        }
        coroutineScope {
            // Shared by the composition for every size, which Glance composes once per size: the card is decoded, the
            // time read and the launcher's report read once for all of them.
            val placements = placementUpdates.stateIn(this)
            val shown = shownUpdates.stateIn(this)
            provideContent {
                val current by shown.collectAsState()
                val placement by placements.collectAsState()
                val input = current.input
                WidgetContent(
                    current.state, widgetColors(context, input.themeMode, input.useDynamicColor), current.strings, current.dates, textMeasure,
                    placement, openApp,
                )
            }
        }
    }

    /** The picker's preview on Android 15 and later, drawn from the real layout with made-up numbers. */
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val settings = KoinPlatform.getKoin().get<SettingsRepository>().settings.first()
        val strings = WidgetStrings.load()
        val dates = AndroidDateFormatter(context)
        val now = localNow()
        val sample = MealsWidgetState.Meals(
            balanceMonth = now.date.yearMonth,
            meals = MealBalance(breakfast = 12, lunch = 18, dinner = 9),
            cashRsd = 1250,
            isExpired = false,
            nextMeal = UpcomingMeal(Meal.Lunch, now),
            mealsLeftToBuy = MealBalance(breakfast = 3, lunch = 4, dinner = 6),
        )
        val colors = widgetColors(context, settings.themeMode, settings.useDynamicColor)
        val textMeasure = PaintTextMeasure(context)
        provideContent { WidgetContent(sample, colors, strings, dates, textMeasure, Placement.Preview, openApp = null) }
    }
}

/** What a session shows, for every size: worked out from [input] at the time read last, in the words loaded last. */
private class Shown(val input: WidgetInput, val state: MealsWidgetState, val strings: WidgetStrings, val dates: DateFormatter)

/** Where a widget is and the real size it was last shown at for each size sent to the launcher. */
internal data class Placement(val realSizeByBreakpoint: Map<DpSize, DpSize>, val isOnLockScreen: Boolean) {
    companion object {
        /** In the picker: drawn as on a home screen, at the preview's own size. */
        val Preview = Placement(emptyMap(), isOnLockScreen = false)
    }
}

/** Like the launcher icon: brings an open app to the front. The app reads a card only while it is open. */
private fun openAppAction(context: Context): Action? =
    context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { actionStartActivity(it) }

internal fun localNow(): LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

internal fun LocalDateTime.toEpochMillis(): Long = toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
