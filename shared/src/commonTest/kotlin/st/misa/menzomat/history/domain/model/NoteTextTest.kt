package st.misa.menzomat.history.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NoteTextTest {
    @Test
    fun `a note holds 200 characters`() {
        assertEquals("a".repeat(200), cutToNote("a".repeat(201)))
        assertEquals("Bean soup", cutToNote("Bean soup"))
    }

    @Test
    fun `an emoji that does not fit is left out whole`() {
        assertEquals("a".repeat(199), cutToNote("a".repeat(199) + "\uD83C\uDF72"))
    }

    @Test
    fun `a note is kept without the spaces around it`() {
        assertEquals("Bean soup", noteToKeep("  Bean soup \n"))
    }

    @Test
    fun `a note with only spaces is not kept`() {
        assertNull(noteToKeep(" \n "))
    }
}
