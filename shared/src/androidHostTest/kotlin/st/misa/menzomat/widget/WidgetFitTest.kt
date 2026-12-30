package st.misa.menzomat.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WidgetFitTest {
    private val breakpoints = WidgetSizes.fallback

    private fun mergedRealSizes(real: List<DpSize>, before: Map<DpSize, DpSize> = emptyMap()) = mergeRealSizes(before, real, breakpoints)

    private fun shownAs(width: Int, height: Int): Layout {
        val real = DpSize(width.dp, height.dp)
        return layoutFor(designSize(breakpointShownAt(real, breakpoints), mergedRealSizes(listOf(real))))
    }

    @Test
    fun `the launcher shows the closest size that fits`() {
        assertEquals(WidgetSizes.Small, breakpointShownAt(DpSize(181.dp, 103.dp), breakpoints))
        assertEquals(WidgetSizes.Rows, breakpointShownAt(DpSize(181.dp, 217.dp), breakpoints))
        assertEquals(WidgetSizes.Column, breakpointShownAt(DpSize(85.dp, 217.dp), breakpoints))
        assertEquals(WidgetSizes.TallColumn, breakpointShownAt(DpSize(85.dp, 329.dp), breakpoints))
        assertEquals(WidgetSizes.TallRows, breakpointShownAt(DpSize(181.dp, 329.dp), breakpoints))
        assertEquals(WidgetSizes.TallLarge, breakpointShownAt(DpSize(276.dp, 329.dp), breakpoints))
    }

    @Test
    fun `a widget smaller than every size is shown the smallest`() {
        assertEquals(WidgetSizes.Tiny, breakpointShownAt(DpSize(30.dp, 30.dp), breakpoints))
    }

    @Test
    fun `a narrow two by three snaps to the tall column but is drawn as rows`() {
        val real = DpSize(130.dp, 329.dp)
        assertEquals(WidgetSizes.TallColumn, breakpointShownAt(real, breakpoints))
        assertEquals(real, designSize(WidgetSizes.TallColumn, mergedRealSizes(listOf(real))))
        assertEquals(Layout.Rows, shownAs(130, 329))
    }

    @Test
    fun `a size no real size ever picked keeps its own`() {
        assertEquals(WidgetSizes.Wide, designSize(WidgetSizes.Wide, mergedRealSizes(listOf(DpSize(181.dp, 103.dp)))))
        assertEquals(WidgetSizes.Small, designSize(WidgetSizes.Small, emptyMap()))
    }

    @Test
    fun `a size the widget was shown at before is drawn for that size again`() {
        val twoByOne = DpSize(181.dp, 103.dp)
        val oneByOne = DpSize(85.dp, 103.dp)
        val afterResize = mergedRealSizes(listOf(oneByOne), before = mergedRealSizes(listOf(twoByOne)))
        assertEquals(oneByOne, designSize(WidgetSizes.Tiny, afterResize))
        assertEquals(twoByOne, designSize(WidgetSizes.Small, afterResize))
    }

    @Test
    fun `the size shown now replaces the one remembered for the same layout`() {
        val before = mergedRealSizes(listOf(DpSize(181.dp, 103.dp)))
        assertEquals(DpSize(150.dp, 100.dp), designSize(WidgetSizes.Small, mergedRealSizes(listOf(DpSize(150.dp, 100.dp)), before = before)))
    }

    @Test
    fun `a remembered size the launcher would not show there is dropped`() {
        val wide = DpSize(300.dp, 103.dp)
        assertEquals(emptyMap(), mergedRealSizes(emptyList(), before = mapOf(WidgetSizes.Small to wide)))
    }

    @Test
    fun `remembered sizes survive being saved`() {
        val remembered = mergedRealSizes(listOf(DpSize(181.43.dp, 102.48.dp), DpSize(393.14.dp, 47.62.dp)))
        assertEquals(remembered, decodeSizes(encodeSizes(remembered)))
        assertEquals(emptyMap(), decodeSizes(""))
        assertEquals(emptyMap(), decodeSizes("110x70=oops;garbage"))
    }

    @Test
    fun `portrait and landscape on one size are drawn to fit both`() {
        val portrait = DpSize(181.dp, 103.dp)
        val landscape = DpSize(190.dp, 95.dp)
        assertEquals(DpSize(181.dp, 95.dp), designSize(WidgetSizes.Small, mergedRealSizes(listOf(portrait, landscape))))
    }

    @Test
    fun `every size on its own is drawn as its own layout`() {
        val expected = mapOf(
            WidgetSizes.Tiny to Layout.Tiny,
            WidgetSizes.Column to Layout.Column,
            WidgetSizes.TallColumn to Layout.TallColumn,
            WidgetSizes.SmallCompact to Layout.Small,
            WidgetSizes.Small to Layout.Small,
            WidgetSizes.Rows to Layout.Rows,
            WidgetSizes.TallRows to Layout.Rows,
            WidgetSizes.WideCompact to Layout.Wide,
            WidgetSizes.Wide to Layout.Wide,
            WidgetSizes.NarrowLarge to Layout.Large,
            WidgetSizes.Large to Layout.Large,
            WidgetSizes.TallLarge to Layout.Large,
        )
        assertEquals(breakpoints, expected.keys)
        expected.forEach { (size, layout) -> assertEquals(layout, layoutFor(designSize(size, emptyMap())), "$size") }
    }

    @Test
    fun `widgets resized on a four column launcher get their layouts`() {
        assertEquals(Layout.Tiny, shownAs(85, 103))
        assertEquals(Layout.Small, shownAs(181, 103))
        assertEquals(Layout.Wide, shownAs(372, 103))
        assertEquals(Layout.Column, shownAs(85, 217))
        assertEquals(Layout.Rows, shownAs(181, 217))
        assertEquals(Layout.Large, shownAs(372, 217))
        assertEquals(Layout.TallColumn, shownAs(85, 329))
        assertEquals(Layout.Rows, shownAs(181, 329))
        assertEquals(Layout.Large, shownAs(276, 329))
    }

    @Test
    fun `a three by two is drawn large on narrow phones and five column launchers too`() {
        assertEquals(Layout.Large, shownAs(276, 223))
        assertEquals(Layout.Large, shownAs(238, 195))
        assertEquals(Layout.Large, shownAs(219, 223))
        // Two cells stay rows, also on the widest phones.
        assertEquals(Layout.Rows, shownAs(200, 223))
        assertEquals(Layout.Rows, shownAs(200, 340))
    }

    @Test
    fun `the month gets as much of its year as fits`() {
        val months = listOf("Dec 2026", "Dec '26", "Dec")
        val widthOf = { text: String -> (text.length * 6).dp }
        assertEquals("Dec 2026", firstFitting(months, 48.dp, widthOf))
        assertEquals("Dec '26", firstFitting(months, 47.dp, widthOf))
        assertEquals("Dec", firstFitting(months, 18.dp, widthOf))
        assertNull(firstFitting(months, 17.dp, widthOf))
    }

    @Test
    fun `a stack fits only while every gap keeps its minimum`() {
        val items = listOf(36.dp, 44.dp, 44.dp, 44.dp)
        assertTrue(stackFits(186.dp, items, gap = 6.dp))
        assertFalse(stackFits(185.dp, items, gap = 6.dp))
    }

    /** Two sizes a phone shows about alike: a 4×2 on its home screen, and a slot on its lock screen. */
    private val fourByTwo = DpSize(374.dp, 224.dp)
    private val lockScreen = DpSize(379.dp, 253.dp)

    @Test
    fun `a three by two on a launcher with tall rows shows no extra rows`() {
        val rows = GridAxis.Known(pitch = 150f, gap = 16f)
        assertFalse(showsExtraRows(DpSize(277.dp, rows.size(2).dp), rows))
        assertTrue(showsExtraRows(DpSize(277.dp, rows.size(3).dp), rows))
    }

    @Test
    fun `before the grid is learned the height decides the extra rows`() {
        assertFalse(showsExtraRows(WidgetSizes.Large, null))
        assertTrue(showsExtraRows(WidgetSizes.TallLarge, null))
    }

    @Test
    fun `a widget as wide as the screen may show the extra rows however tall it is`() {
        val rows = GridAxis.Known(pitch = 118f, gap = 12f)
        assertEquals(2, rows.cellsOf(fourByTwo.height.value))
        for (size in listOf(fourByTwo, lockScreen)) {
            assertTrue(showsExtraRows(size, rows), "$size")
            assertTrue(showsExtraRows(size, null), "$size")
        }
    }

    /** The room a widget of this size leaves under the header, and the height of one row under the counters and of two. */
    private fun DpSize.underHeader() = DpSize(width - 32.dp, height - 50.dp)
    private val oneRow = 32.dp
    private val twoRows = 72.dp

    private fun counters(size: DpSize, count: String, extraRows: Dp?, fontScale: Float = 1f) =
        RobotoMeasure(fontScale).fittingCounters(size.underHeader(), counts = listOf("0", count, "1"), labels = listOf("Breakfast", "Lunch", "Dinner"), extraRows)

    @Test
    fun `a four by two and the lock screen get the same counters`() {
        for (size in listOf(fourByTwo, lockScreen)) {
            assertEquals(CounterStyle.Largest, counters(size, "24", extraRows = null), "$size")
            assertEquals(CounterStyle.Large, counters(size, "24", oneRow), "$size")
        }
    }

    @Test
    fun `counters over two rows shrink where the widget is short`() {
        assertEquals(CounterStyle.Large, counters(lockScreen, "24", twoRows))
        assertEquals(CounterStyle.Regular, counters(fourByTwo, "24", twoRows))
    }

    @Test
    fun `counters keep clear of each other`() {
        assertEquals(CounterStyle.Large, counters(DpSize(332.dp, 253.dp), "124", extraRows = null))
        assertEquals(CounterStyle.Regular, counters(DpSize(300.dp, 253.dp), "124", extraRows = null))
    }

    @Test
    fun `counters on a short widget are the regular ones`() {
        assertEquals(CounterStyle.Regular, counters(DpSize(374.dp, 130.dp), "24", extraRows = null))
    }

    @Test
    fun `counters leave room for a large font size`() {
        assertEquals(CounterStyle.Regular, counters(lockScreen, "24", oneRow, fontScale = 1.8f))
    }

    /** About what Roboto measures: a digit is 0.57 of the text size wide, a line 1.33 tall. */
    private class RobotoMeasure(private val fontScale: Float) : TextMeasure {
        override fun width(text: String, size: TextUnit, mediumWeight: Boolean) = (text.length * 0.57f * size.value * fontScale).dp
        override fun height(size: TextUnit) = (1.33f * size.value * fontScale).dp
    }
}
