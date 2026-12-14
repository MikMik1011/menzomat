package st.misa.menzomat.card.presentation.card

import kotlin.test.Test
import kotlin.test.assertEquals

class DisplayNameTest {

    @Test
    fun `a name in capitals is shown in title case`() {
        assertEquals("Ana Anić", displayName("ANA ANIĆ"))
    }

    @Test
    fun `serbian digraphs keep only their first letter capital`() {
        assertEquals("Ljubica Džajić", displayName("LJUBICA DŽAJIĆ"))
    }

    @Test
    fun `every part of a hyphenated name starts with a capital`() {
        assertEquals("Ana Marković-Petrović", displayName("ANA MARKOVIĆ-PETROVIĆ"))
    }

    @Test
    fun `a name after an apostrophe starts with a capital`() {
        assertEquals("Ana O'Brien", displayName("ANA O'BRIEN"))
    }

    @Test
    fun `a name already in mixed case is left as written`() {
        assertEquals("Ana McDonald", displayName("Ana McDonald"))
    }

    @Test
    fun `extra spaces stay as they are`() {
        assertEquals("Ana  Anić", displayName("ANA  ANIĆ"))
    }
}
