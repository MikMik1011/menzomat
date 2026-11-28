package st.misa.menzomat.card.data.preferences

import st.misa.menzomat.card.domain.model.ProfileSelection
import kotlin.test.Test
import kotlin.test.assertEquals

class SelectionCodecTest {
    @Test
    fun `a saved choice of the old novi sad id still means novi sad`() {
        assertEquals(ProfileSelection.Manual("ns"), decodeSelection("manual:uns"))
    }

    @Test
    fun `a saved choice of a current id is read as it is`() {
        assertEquals(ProfileSelection.Manual("ns"), decodeSelection("manual:ns"))
        assertEquals(ProfileSelection.Manual("bg"), decodeSelection("manual:bg"))
    }
}
