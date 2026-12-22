package st.misa.menzomat.history.presentation

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

class MenuPositionTest {
    /** A phone on its side: a cutout and a rail on the left, the status bar above, the navigation bar below. */
    private val landscape = IntRect(left = 160, top = 130, right = 2990, bottom = 1270)

    @Test
    fun `a menu opens right under its field`() {
        val portrait = IntRect(left = 0, top = 130, right = 1080, bottom = 2300)

        assertEquals(IntOffset(40, 560), menuPosition(IntRect(40, 560, 1040, 560), IntSize(1000, 590), portrait, margin = 20))
    }

    @Test
    fun `a side the window keeps clear of does not move the menu from its field`() {
        assertEquals(IntOffset(510, 580), menuPosition(IntRect(510, 580, 2890, 580), IntSize(2380, 590), landscape, margin = 20))
    }

    @Test
    fun `a menu without room under its field ends above the bottom edge`() {
        assertEquals(IntOffset(510, 450), menuPosition(IntRect(510, 580, 2890, 580), IntSize(2380, 800), landscape, margin = 20))
    }

    @Test
    fun `a menu as tall as the window starts at its top`() {
        assertEquals(IntOffset(510, 130), menuPosition(IntRect(510, 580, 2890, 580), IntSize(2380, 1140), landscape, margin = 20))
    }
}
