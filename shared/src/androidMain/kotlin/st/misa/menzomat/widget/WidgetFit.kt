package st.misa.menzomat.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import androidx.annotation.RequiresApi
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The sizes sent to the launcher until its grid is learned ([WidgetGrid]), one per layout at the smallest size it
 * starts from. While the widget is resized the launcher switches between them at once; each is drawn for the real
 * size it is or was last shown at ([designSize]), and a redraw fits a size shown for the first time. [TallRows] and
 * [TallLarge] add no layout of their own: they keep a 2×3 or a 4×3 from snapping to [TallColumn] until then, and
 * [Large] keeps a 4×2 from snapping to [Wide].
 */
internal object WidgetSizes {
    val Tiny = DpSize(40.dp, 40.dp)
    val Column = DpSize(60.dp, 160.dp)
    val TallColumn = DpSize(70.dp, 260.dp)
    val SmallCompact = DpSize(110.dp, 40.dp)
    val Small = DpSize(110.dp, 70.dp)
    val Rows = DpSize(110.dp, 150.dp)
    val TallRows = DpSize(140.dp, 260.dp)
    val WideCompact = DpSize(250.dp, 40.dp)
    val Wide = DpSize(250.dp, 70.dp)

    /**
     * Where the large layout starts: narrower than three cells measure on a 360dp wide phone with 4 columns (238dp) or
     * a wider one with 5 (220dp), and wider than two do with 4 (about 180dp), so a 3×2 is drawn as its preview shows.
     */
    val NarrowLarge = DpSize(210.dp, 110.dp)
    val Large = DpSize(250.dp, 110.dp)
    val TallLarge = DpSize(250.dp, 260.dp)

    val fallback = setOf(Tiny, Column, TallColumn, SmallCompact, Small, Rows, TallRows, WideCompact, Wide, NarrowLarge, Large, TallLarge)

    /**
     * Sent along with the spans of a learned grid: a row on a landscape home screen is shorter than any span, and
     * [Tiny] is what the launcher shows a widget smaller than every size.
     */
    val compact = setOf(Tiny, SmallCompact, WideCompact)
}

internal enum class Layout { Tiny, Column, TallColumn, Small, Rows, Wide, Large }

internal fun layoutFor(size: DpSize): Layout = when {
    WidgetSizes.NarrowLarge.fitsIn(size) -> Layout.Large
    size.width >= WidgetSizes.Wide.width -> Layout.Wide
    WidgetSizes.Rows.fitsIn(size) -> Layout.Rows
    size.width >= WidgetSizes.Small.width -> Layout.Small
    WidgetSizes.TallColumn.fitsIn(size) -> Layout.TallColumn
    WidgetSizes.Column.fitsIn(size) -> Layout.Column
    else -> Layout.Tiny
}

/**
 * Whether a large widget is about as wide as a phone's screen: a 4×2 or a 4×3 on the home screen, or a slot on the lock
 * screen, which measures about the same and is drawn the same. The extra rows show wherever they fit in it, and the
 * counters are [fittingCounters].
 */
internal fun isFullWidth(size: DpSize): Boolean = size.width >= FullWidth

/** On a launcher with 4 columns, all four measure more than this from a 360dp wide screen on, and three less on any phone. */
private val FullWidth = 320.dp

/**
 * Whether a large widget may show the meals left to buy and for next month: always at full width ([isFullWidth]), and
 * otherwise only from 3 rows of the launcher's grid ([rows]), so a 3×2 never does, however tall its rows. Until the rows
 * are learned, from the height of three on a phone.
 */
internal fun showsExtraRows(size: DpSize, rows: GridAxis?): Boolean =
    isFullWidth(size) || rows?.cellsOf(size.height.value)?.let { it >= 3 } ?: (size.height >= WidgetSizes.TallLarge.height)

/**
 * The one of [breakpoints] the launcher shows for a widget of [widgetSize]: of those that fit, the closest, or the smallest
 * when none does. RemoteViews picks so from Android 12 on, and Glance the same way before.
 */
internal fun breakpointShownAt(widgetSize: DpSize, breakpoints: Collection<DpSize>): DpSize =
    breakpoints.filter { it.fitsIn(widgetSize) }.minByOrNull { it.squareDistanceTo(widgetSize) }
        ?: breakpoints.minBy { it.width.value * it.height.value }

/**
 * The real size each of [breakpoints] was shown at, with the sizes the launcher shows now ([realSizes]) in place of those
 * [remembered] from before. Portrait and landscape can show the same one, so it is made to fit both. A remembered size
 * the launcher would not show there (after the sizes change in an update) is dropped. A size that is already a real
 * one ([exact], the spans of a learned grid) stays drawn for itself, though a landscape size may show it as well. The
 * lock screen has none of those spans, so there every size is drawn for the real one.
 */
internal fun mergeRealSizes(
    remembered: Map<DpSize, DpSize>,
    realSizes: List<DpSize>,
    breakpoints: Collection<DpSize>,
    exact: Set<DpSize> = emptySet(),
    isOnLockScreen: Boolean = false,
): Map<DpSize, DpSize> {
    val shownNow = realSizes.groupBy { breakpointShownAt(it, breakpoints) }
        .mapValues { (_, real) -> DpSize(real.minOf { it.width }, real.minOf { it.height }) }
    return (remembered.filter { (breakpoint, real) -> breakpoint in breakpoints && breakpointShownAt(real, breakpoints) == breakpoint } + shownNow)
        .filterKeys { isOnLockScreen || it !in exact }
}

/**
 * The size [breakpoint]'s layout is made for: the real size it is or was last shown at, or its own when it never was. That
 * one is on screen only for a moment, the first time the widget is resized to it, until the redraw.
 */
internal fun designSize(breakpoint: DpSize, realSizeByBreakpoint: Map<DpSize, DpSize>): DpSize =
    realSizeByBreakpoint[breakpoint] ?: breakpoint

internal fun encodeSizes(sizes: Map<DpSize, DpSize>): String =
    sizes.entries.joinToString(";") { (breakpoint, real) -> "${breakpoint.encode()}=${real.encode()}" }

/** Anything unreadable is left out: at worst a layout is redrawn once more after a resize. */
internal fun decodeSizes(text: String): Map<DpSize, DpSize> = text.split(';').mapNotNull { entry ->
    val parts = entry.split('=')
    if (parts.size != 2) return@mapNotNull null
    val breakpoint = parts[0].decodeSize() ?: return@mapNotNull null
    val real = parts[1].decodeSize() ?: return@mapNotNull null
    breakpoint to real
}.toMap()

internal fun DpSize.encode() = "${width.value}x${height.value}"

internal fun String.decodeSize(): DpSize? {
    val parts = split('x')
    if (parts.size != 2) return null
    val width = parts[0].toFloatOrNull() ?: return null
    val height = parts[1].toFloatOrNull() ?: return null
    return DpSize(width.dp, height.dp)
}

/** The first of [candidates], longest first, no wider than [width]; null when none is. */
internal fun firstFitting(candidates: List<String>, width: Dp, widthOf: (String) -> Dp): String? =
    candidates.firstOrNull { widthOf(it) <= width }

/** Whether [items] stacked in [height] leave at least [gap] between each two. */
internal fun stackFits(height: Dp, items: List<Dp>, gap: Dp): Boolean =
    items.fold(0.dp) { sum, item -> sum + item } + gap * (items.size - 1) <= height

private fun DpSize.fitsIn(other: DpSize): Boolean =
    width.value <= other.width.value + 0.5f && height.value <= other.height.value + 0.5f

private fun DpSize.squareDistanceTo(other: DpSize): Float {
    val dx = width.value - other.width.value
    val dy = height.value - other.height.value
    return dx * dx + dy * dy
}

/** How large the large layout writes the counts and the names under them. [Regular] is the one size of a widget that is not full width. */
internal enum class CounterStyle(val numberTextSize: TextUnit, val labelTextSize: TextUnit) {
    Largest(56.sp, 14.sp),
    Large(48.sp, 13.sp),
    Regular(40.sp, 12.sp),
}

/** The least space between two counts or names, and above and below the counters, for more than [CounterStyle.Regular]. */
private val CounterColumnGap = 12.dp
private val CounterStackGap = 16.dp

/**
 * The largest counters that fit [room], the space under the header of a full-width widget, over extra rows
 * [extraRowsHeight] tall (null when there are none). Over extra rows they stay a step smaller than on their own.
 */
internal fun TextMeasure.fittingCounters(room: DpSize, counts: List<String>, labels: List<String>, extraRowsHeight: Dp?): CounterStyle {
    val columnWidth = room.width / counts.size - CounterColumnGap
    return CounterStyle.entries.filter { extraRowsHeight == null || it != CounterStyle.Largest }.firstOrNull { style ->
        val height = height(style.numberTextSize) + height(style.labelTextSize)
        counts.all { width(it, style.numberTextSize, mediumWeight = true) <= columnWidth } &&
            labels.all { width(it, style.labelTextSize, mediumWeight = false) <= columnWidth } &&
            stackFits(room.height, listOf(0.dp, height, extraRowsHeight ?: 0.dp), CounterStackGap)
    } ?: CounterStyle.Regular
}

/** How wide and tall the launcher draws a line of text, at the user's font size. */
internal interface TextMeasure {
    fun width(text: String, size: TextUnit, mediumWeight: Boolean): Dp
    fun height(size: TextUnit): Dp
}

/** Measures with the system font, as the launcher's text views draw it. */
internal class PaintTextMeasure(context: Context) : TextMeasure {
    private val metrics = context.resources.displayMetrics
    private val regularTypeface = Typeface.create("sans-serif", Typeface.NORMAL)
    private val mediumTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    override fun width(text: String, size: TextUnit, mediumWeight: Boolean): Dp =
        (paintFor(size, mediumWeight).measureText(text) / metrics.density).dp

    override fun height(size: TextUnit): Dp {
        // Text views keep the font's padding, so a line is as tall as its top to its bottom.
        val fontMetrics = paintFor(size, mediumWeight = false).fontMetrics
        return ((fontMetrics.bottom - fontMetrics.top) / metrics.density).dp
    }

    // From Android 14 on, large font sizes grow less than small ones: applyDimension knows by how much.
    private fun paintFor(size: TextUnit, mediumWeight: Boolean) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size.value, metrics)
        typeface = if (mediumWeight) mediumTypeface else regularTypeface
    }
}

/** Where the widget is: a home screen, also when the host has not said, or the lock screen. */
internal val Bundle.hostCategory: Int
    get() = getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)

internal val Bundle.isOnLockScreen: Boolean get() = hostCategory == AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD

/** The sizes the launcher shows the widget at, one per orientation (or per screen); empty when it has not said. */
internal fun Bundle.realWidgetSizes(): List<DpSize> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val sizes = sizeList()
        if (!sizes.isNullOrEmpty()) return sizes.map { DpSize(it.width.dp, it.height.dp) }
    }
    val minWidth = getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val maxWidth = getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
    val minHeight = getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    val maxHeight = getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
    if (minWidth == 0 || minHeight == 0) return emptyList()
    return listOf(DpSize(minWidth.dp, maxHeight.dp), DpSize(maxWidth.dp, minHeight.dp))
}

@RequiresApi(Build.VERSION_CODES.S)
private fun Bundle.sizeList(): List<SizeF>? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
    }
