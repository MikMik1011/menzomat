package st.misa.menzomat.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A launcher's grid along one side. Launchers lay their cells out evenly, so a widget spanning `cells` measures
 * `cells × pitch − gap`: the cells and the gaps between them, less any padding. The launcher only ever reports the
 * size a widget has now, so the grid is learned from those reports, and from it the size of every other span.
 */
internal sealed interface GridAxis {
    /** What a widget spanning [cells] measures, in dp; where that is not known yet, the least it can be. */
    fun size(cells: Int): Float

    /** How many cells a widget measuring [size] spans, when this can tell. */
    fun cellsOf(size: Float): Int?

    /** Learned from widgets of two different spans. */
    data class Known(val pitch: Float, val gap: Float) : GridAxis {
        override fun size(cells: Int) = cells * pitch - gap

        override fun cellsOf(size: Float): Int? {
            val cells = ((size + gap) / pitch).roundToInt()
            return cells.takeIf { it >= 1 && abs(size(it) - size) <= SizeTolerance }
        }
    }

    /**
     * Learned from one widget, spanning [cells] and measuring [measured]. The gap is unknown but at least nothing and
     * at most [MaxGapShare] of the pitch, so every other span is given the least it can measure: a layout made for it
     * then never needs more room than the launcher gives.
     */
    data class Estimated(val cells: Int, val measured: Float) : GridAxis {
        override fun size(cells: Int): Float = when {
            cells >= this.cells -> measured * cells / this.cells
            else -> measured - (this.cells - cells) * measured / (this.cells - MaxGapShare)
        }

        /** The one span a widget of [size] can have next to this one; null when none or more than one fit. */
        override fun cellsOf(size: Float): Int? {
            if (abs(size - measured) <= SizeTolerance) return cells
            return (1..MaxCells).filter { fit(it, size) != null }.singleOrNull()
        }

        /** The grid that makes [cells] measure [size] as well, if that is a grid a launcher would draw. */
        fun fit(cells: Int, size: Float): Known? {
            if (cells == this.cells) return null
            val pitch = (size - measured) / (cells - this.cells)
            val gap = this.cells * pitch - measured
            return Known(pitch, gap).takeIf { pitch >= MinPitch && gap >= -SizeTolerance && gap <= MaxGapShare * pitch }
        }
    }
}

/** A launcher's grid, as far as it is known; null sides are not known at all. */
internal data class WidgetGrid(val x: GridAxis?, val y: GridAxis?) {
    /** Both sides learned exactly: every span's size is its real one. */
    val isKnown: Boolean get() = x is GridAxis.Known && y is GridAxis.Known
}

/** A placed widget as last reported: its size and, when known, the cells it spans. */
internal data class SeenWidget(val cellsX: Int?, val cellsY: Int?, val size: DpSize)

internal class Learned(val grid: WidgetGrid, val widget: SeenWidget)

/**
 * What one report of a widget's [size] teaches. A widget reported for the first time spans the cells its picker entry
 * asks for ([placedCells]), as launchers place it; one reported before is matched against the grid. A widget that
 * does not fit a known grid (on the lock screen, or a second launcher) teaches nothing, but one that fit and then
 * stops fitting means the grid changed, as when the launcher's grid setting does.
 */
internal fun learn(grid: WidgetGrid, seen: SeenWidget?, size: DpSize, placedCells: Pair<Int, Int>?): Learned {
    val x = learnAxis(grid.x, seen?.cellsX, seen?.size?.width?.value, size.width.value, placedCells?.first)
    val y = learnAxis(grid.y, seen?.cellsY, seen?.size?.height?.value, size.height.value, placedCells?.second)
    return Learned(WidgetGrid(x.axis, y.axis), SeenWidget(x.cells, y.cells, size))
}

private class AxisLearned(val axis: GridAxis?, val cells: Int?)

private fun learnAxis(axis: GridAxis?, lastCells: Int?, lastSize: Float?, size: Float, placedCells: Int?): AxisLearned {
    if (lastSize == null) {
        if (axis is GridAxis.Known) return AxisLearned(axis, axis.cellsOf(size))
        val estimated = axis as? GridAxis.Estimated
        // Placed too small for its cells (no room on the screen): the launcher gave it fewer.
        val placed = placedCells?.takeIf { size / it >= MinCell } ?: return AxisLearned(axis, estimated?.cellsOf(size))
        if (estimated != null && estimated.cells == placed && abs(estimated.measured - size) <= SizeTolerance) {
            return AxisLearned(axis, placed)
        }
        // A second span makes the grid known; a placement that contradicts a rough grid replaces it, being newer.
        return AxisLearned(estimated?.fit(placed, size) ?: GridAxis.Estimated(placed, size), placed)
    }
    if (abs(size - lastSize) <= SizeTolerance) return AxisLearned(axis, lastCells)
    if (axis is GridAxis.Known) {
        val cells = axis.cellsOf(size)
        return when {
            cells != null -> AxisLearned(axis, cells)
            lastCells != null && axis.cellsOf(lastSize) == lastCells -> AxisLearned(GridAxis.Estimated(lastCells, size), lastCells)
            else -> AxisLearned(axis, null)
        }
    }
    // The widget's own size before is the surest second point: it is on the same launcher.
    val before = lastCells?.let { GridAxis.Estimated(it, lastSize) } ?: axis as? GridAxis.Estimated ?: return AxisLearned(axis, null)
    val cells = before.cellsOf(size)
    return AxisLearned(cells?.let { before.fit(it, size) } ?: axis, cells)
}

/**
 * The sizes to send the launcher: one per span, from one cell to the most the widget can grow to ([maxSize]), each
 * its real size, and the compact ones a row on a landscape home screen needs. Null until both sides are known, at
 * least roughly.
 */
internal fun WidgetGrid.breakpoints(maxSize: DpSize): Set<DpSize>? {
    val x = x ?: return null
    val y = y ?: return null
    var columns = x.cellsReaching(maxSize.width.value)
    var rows = y.cellsReaching(maxSize.height.value)
    while (columns * rows + WidgetSizes.compact.size > MaxSizes) {
        if (columns >= rows) columns-- else rows--
    }
    val spans = (1..columns).flatMap { cellsX -> (1..rows).map { cellsY -> DpSize(x.size(cellsX).dp, y.size(cellsY).dp) } }
    return spans.filter { it.width >= MinCell.dp && it.height >= MinCell.dp }.toSet() + WidgetSizes.compact
}

/** Launchers round the most a widget can grow to up to whole cells. */
private fun GridAxis.cellsReaching(max: Float): Int = (1..MaxCells).firstOrNull { size(it) >= max - SizeTolerance } ?: MaxCells

internal fun encodeGrid(grid: WidgetGrid): String = "${grid.x.encode()};${grid.y.encode()}"

/** Anything unreadable is left out: the grid is learned again. */
internal fun decodeGrid(text: String?): WidgetGrid {
    val parts = text?.split(';')
    if (parts?.size != 2) return WidgetGrid(null, null)
    return WidgetGrid(parts[0].decodeAxis(), parts[1].decodeAxis())
}

internal fun encodeSeen(seen: SeenWidget): String =
    "${seen.cellsX ?: "-"},${seen.cellsY ?: "-"},${seen.size.width.value},${seen.size.height.value}"

internal fun decodeSeen(text: String?): SeenWidget? {
    val parts = text?.split(',')
    if (parts?.size != 4) return null
    val width = parts[2].toFloatOrNull() ?: return null
    val height = parts[3].toFloatOrNull() ?: return null
    return SeenWidget(parts[0].toIntOrNull(), parts[1].toIntOrNull(), DpSize(width.dp, height.dp))
}

private fun GridAxis?.encode(): String = when (this) {
    null -> "-"
    is GridAxis.Known -> "K,$pitch,$gap"
    is GridAxis.Estimated -> "E,$cells,$measured"
}

private fun String.decodeAxis(): GridAxis? {
    val parts = split(',')
    if (parts.size != 3) return null
    return when (parts[0]) {
        "K" -> GridAxis.Known(parts[1].toFloatOrNull() ?: return null, parts[2].toFloatOrNull() ?: return null)
        "E" -> GridAxis.Estimated(parts[1].toIntOrNull() ?: return null, parts[2].toFloatOrNull() ?: return null)
        else -> null
    }
}

/** Launchers report sizes rounded from pixels. */
private const val SizeTolerance = 1.5f

/** No launcher draws cells narrower than a finger. */
private const val MinCell = 48f
private const val MinPitch = 56f

/** Launchers leave less between cells than this share of a cell and its gap. */
private const val MaxGapShare = 0.3f

private const val MaxCells = 8

/** RemoteViews take at most 16 sizes. */
private const val MaxSizes = 16
