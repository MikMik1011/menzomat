package st.misa.menzomat.card.presentation.card

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CyrillicNameTest {
    @Test
    fun `every serbian letter has its cyrillic one`() {
        assertEquals("Абвгдђежзијклмнопрстћуфхцчш", cyrillicName("Abvgdđežzijklmnoprstćufhcčš"))
    }

    @Test
    fun `lj nj and dž become one letter`() {
        assertEquals("Љиљана Његош-Џајић", cyrillicName("Ljiljana Njegoš-Džajić"))
        assertEquals("Сања Хаџић", cyrillicName("Sanja Hadžić"))
        assertEquals("Љубица ЊЕГОШ", cyrillicName("LJubica NJEGOŠ"))
    }

    @Test
    fun `spaces hyphens and dots stay as they are`() {
        assertEquals("Ана М. Марковић-Петровић", cyrillicName("Ana M. Marković-Petrović"))
    }

    @Test
    fun `a name with a letter serbian does not have stays in latin`() {
        listOf("Alex Petrović", "László Kovač", "Ana Schwarz").forEach { assertEquals(it, cyrillicName(it)) }
    }

    @Test
    fun `a name spelled in a foreign way stays in latin`() {
        listOf("Anna Kovač", "Csaba Varga", "Khalid Said", "Mahmoud Said", "Mirko Smith").forEach { assertEquals(it, cyrillicName(it)) }
    }

    @Test
    fun `a name written without its accents stays in latin`() {
        listOf("Djordje Marković", "Milos Jovanovic").forEach { assertEquals(it, cyrillicName(it)) }
    }

    @Test
    fun `letters that only look foreign are converted`() {
        assertEquals("Вук Бацковић", cyrillicName("Vuk Backović"))
        assertEquals("Мидхат Ивањицки", cyrillicName("Midhat Ivanjicki"))
    }

    @Test
    fun `a name already in cyrillic is left as written`() {
        assertEquals("Ана Анић", cyrillicName("Ана Анић"))
    }

    @Test
    fun `serbian is cyrillic unless its tag says latin`() {
        assertTrue(isSerbianCyrillic(language = "sr", script = "Cyrl"))
        assertTrue(isSerbianCyrillic(language = "sr", script = ""))
        assertFalse(isSerbianCyrillic(language = "sr", script = "Latn"))
        assertFalse(isSerbianCyrillic(language = "en", script = ""))
    }
}
