package st.misa.menzomat.widget

import st.misa.menzomat.ui.platform.PinnableWidget
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Settings shows each widget's cells, but the launcher places it by the app's provider XML, which common code cannot read. */
class PinnableWidgetTest {
    private val providers = mapOf(
        PinnableWidget.NextMeal to "widget_next_meal",
        PinnableWidget.MealsWide to "widget_meals_wide",
        PinnableWidget.MealsLarge to "widget_meals_large",
        PinnableWidget.MealsRows to "widget_meals_rows",
    )

    private fun attribute(xml: String, name: String) =
        Regex("""android:$name="(\d+)(dp)?"""").find(xml)?.groupValues?.get(1)?.toInt()

    @Test
    fun `settings shows the cells each widget starts at`() {
        PinnableWidget.entries.forEach { widget ->
            val xml = File("../androidApp/src/main/res/xml/${providers.getValue(widget)}.xml").readText()
            assertEquals(widget.columns, attribute(xml, "targetCellWidth"), "columns of $widget")
            assertEquals(widget.rows, attribute(xml, "targetCellHeight"), "rows of $widget")
            // Before Android 12 the cells come from the least size: 70dp a cell, less 30dp.
            assertEquals(widget.columns * 70 - 30, attribute(xml, "minWidth"), "least width of $widget")
            assertEquals(widget.rows * 70 - 30, attribute(xml, "minHeight"), "least height of $widget")
        }
    }
}
