package st.misa.menzomat.ui.platform

import android.content.ActivityNotFoundException
import okio.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SaveErrorsTest {
    @Test
    fun `a phone without a file picker cannot save`() {
        assertFailsWith<IOException> { translatingSaveErrors { throw ActivityNotFoundException() } }
    }

    @Test
    fun `a storage app that refuses the file cannot save`() {
        assertFailsWith<IOException> { translatingSaveErrors { throw SecurityException("Permission Denial") } }
    }

    @Test
    fun `an io error is kept and a success passes through`() {
        assertEquals("full", assertFailsWith<IOException> { translatingSaveErrors { throw IOException("full") } }.message)
        assertEquals(1, translatingSaveErrors { 1 })
    }
}
