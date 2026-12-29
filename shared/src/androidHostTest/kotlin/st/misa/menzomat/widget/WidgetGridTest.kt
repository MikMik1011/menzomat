package st.misa.menzomat.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WidgetGridTest {
    // A launcher like Launcher3 on a phone: columns 96dp apart, rows 114dp apart, 12dp between cells.
    private val columns = GridAxis.Known(pitch = 96f, gap = 12f)
    private val rows = GridAxis.Known(pitch = 114f, gap = 12f)
    private val maxSize = DpSize(312.dp, 270.dp)

    private fun realSize(cellsX: Int, cellsY: Int) = DpSize(columns.size(cellsX).dp, rows.size(cellsY).dp)

    private fun placed(cellsX: Int, cellsY: Int, grid: WidgetGrid = WidgetGrid(null, null)) =
        learn(grid, seen = null, size = realSize(cellsX, cellsY), placedCells = cellsX to cellsY)

    @Test
    fun `a placed widget gives a rough grid that never makes a span bigger than it is`() {
        val grid = placed(2, 1).grid
        for (cells in 1..4) assertTrue(grid.x!!.size(cells) <= columns.size(cells) + 0.01f, "$cells columns")
        for (cells in 1..3) assertTrue(grid.y!!.size(cells) <= rows.size(cells) + 0.01f, "$cells rows")
    }

    @Test
    fun `a resize to another span makes the grid exact`() {
        val first = placed(2, 1)
        val resized = learn(first.grid, first.widget, realSize(3, 2), placedCells = 2 to 1)
        assertEquals(columns, resized.grid.x)
        assertEquals(rows, resized.grid.y)
        assertEquals(3, resized.widget.cellsX)
        assertEquals(2, resized.widget.cellsY)
    }

    @Test
    fun `a resize of several cells at once is still read right`() {
        val first = placed(1, 1)
        val resized = learn(first.grid, first.widget, realSize(4, 3), placedCells = 1 to 1)
        assertEquals(columns, resized.grid.x)
        assertEquals(rows, resized.grid.y)
    }

    @Test
    fun `with the grid known each span from one cell to four by three gets its own size`() {
        val breakpoints = WidgetGrid(columns, rows).breakpoints(maxSize)!!
        assertEquals(12 + WidgetSizes.compact.size, breakpoints.size)
        for (cellsX in 1..4) {
            for (cellsY in 1..3) {
                assertEquals(realSize(cellsX, cellsY), breakpointShownAt(realSize(cellsX, cellsY), breakpoints), "$cellsX by $cellsY")
            }
        }
    }

    @Test
    fun `with the grid rough each span still gets the layout made for it`() {
        val breakpoints = placed(2, 1).grid.breakpoints(maxSize)!!
        for (cellsX in 1..4) {
            for (cellsY in 1..3) {
                val breakpoint = breakpointShownAt(realSize(cellsX, cellsY), breakpoints)
                assertEquals(layoutFor(realSize(cellsX, cellsY)), layoutFor(breakpoint), "$cellsX by $cellsY")
            }
        }
    }

    @Test
    fun `a span of a known grid is drawn for itself though a landscape size shows it too`() {
        val breakpoints = WidgetGrid(columns, rows).breakpoints(maxSize)!!
        val exact = breakpoints - WidgetSizes.compact
        val landscape = DpSize(190.dp, 260.dp)
        assertEquals(realSize(2, 2), breakpointShownAt(landscape, breakpoints))
        val realSizeByBreakpoint = mergeRealSizes(emptyMap(), listOf(realSize(1, 3), landscape), breakpoints, exact)
        assertEquals(realSize(2, 2), designSize(realSize(2, 2), realSizeByBreakpoint))
    }

    @Test
    fun `on the lock screen a span of a known grid is drawn for the real size`() {
        val breakpoints = WidgetGrid(columns, rows).breakpoints(maxSize)!!
        val exact = breakpoints - WidgetSizes.compact
        val lockScreen = DpSize(379.dp, 253.dp)
        assertEquals(realSize(4, 2), breakpointShownAt(lockScreen, breakpoints))
        val realSizeByBreakpoint = mergeRealSizes(emptyMap(), listOf(lockScreen), breakpoints, exact, isOnLockScreen = true)
        assertEquals(lockScreen, designSize(realSize(4, 2), realSizeByBreakpoint))
    }

    @Test
    fun `a launcher with small cells gets no more than sixteen sizes and keeps the tiny one`() {
        val breakpoints = WidgetGrid(GridAxis.Known(60f, 8f), GridAxis.Known(60f, 8f)).breakpoints(maxSize)!!
        assertTrue(breakpoints.size <= 16)
        assertTrue(WidgetSizes.Tiny in breakpoints)
    }

    @Test
    fun `without a grid there are no sizes of its own`() {
        assertNull(WidgetGrid(null, null).breakpoints(maxSize))
        assertNull(WidgetGrid(columns, null).breakpoints(maxSize))
    }

    @Test
    fun `a widget elsewhere that does not fit a known grid changes nothing`() {
        val grid = WidgetGrid(columns, rows)
        val elsewhere = learn(grid, seen = null, size = DpSize(150.dp, 150.dp), placedCells = 4 to 1)
        assertEquals(grid, elsewhere.grid)
        assertNull(elsewhere.widget.cellsX)
        val resized = learn(elsewhere.grid, elsewhere.widget, DpSize(230.dp, 150.dp), placedCells = 4 to 1)
        assertEquals(grid, resized.grid)
    }

    @Test
    fun `a widget that fit the grid and stops fitting starts it over`() {
        val grid = WidgetGrid(columns, rows)
        val seen = SeenWidget(cellsX = 2, cellsY = 1, size = realSize(2, 1))
        val changed = learn(grid, seen, DpSize(160.dp, realSize(2, 1).height), placedCells = 2 to 1)
        assertEquals(GridAxis.Estimated(cells = 2, measured = 160f), changed.grid.x)
        assertEquals(rows, changed.grid.y)
        assertEquals(2, changed.widget.cellsX)
    }

    @Test
    fun `a widget placed smaller than its cells is not trusted`() {
        val learned = learn(WidgetGrid(null, null), seen = null, size = realSize(1, 1), placedCells = 2 to 1)
        assertNull(learned.grid.x)
        assertIs<GridAxis.Estimated>(learned.grid.y)
    }

    @Test
    fun `a widget placed like the first leaves a rough grid as it is`() {
        val first = placed(2, 1)
        assertEquals(first.grid, placed(2, 1, first.grid).grid)
    }

    @Test
    fun `a newer placement replaces a rough grid it contradicts`() {
        val first = placed(2, 1)
        val second = learn(first.grid, seen = null, size = DpSize(170.dp, 102.dp), placedCells = 2 to 1)
        assertEquals(GridAxis.Estimated(cells = 2, measured = 170f), second.grid.x)
        assertEquals(first.grid.y, second.grid.y)
    }

    @Test
    fun `a widget placed before the grid was learned teaches nothing`() {
        val before = SeenWidget(cellsX = null, cellsY = null, size = realSize(4, 3))
        val resized = learn(WidgetGrid(null, null), before, realSize(2, 1), placedCells = 1 to 1)
        assertEquals(WidgetGrid(null, null), resized.grid)
        assertNull(resized.widget.cellsX)
    }

    @Test
    fun `a widget placed before can still be read against a grid learned since`() {
        val grid = placed(2, 1).grid
        val before = SeenWidget(cellsX = null, cellsY = null, size = realSize(4, 3))
        val resized = learn(grid, before, realSize(3, 2), placedCells = 1 to 1)
        assertEquals(columns, resized.grid.x)
        assertEquals(rows, resized.grid.y)
    }

    @Test
    fun `the grid and a widget survive being saved`() {
        val grid = WidgetGrid(columns, GridAxis.Estimated(cells = 1, measured = 102f))
        assertEquals(grid, decodeGrid(encodeGrid(grid)))
        val seen = SeenWidget(cellsX = 2, cellsY = null, size = DpSize(180.dp, 102.dp))
        assertEquals(seen, decodeSeen(encodeSeen(seen)))
        assertEquals(WidgetGrid(null, null), decodeGrid("garbage"))
        assertNull(decodeSeen("garbage"))
    }
}
