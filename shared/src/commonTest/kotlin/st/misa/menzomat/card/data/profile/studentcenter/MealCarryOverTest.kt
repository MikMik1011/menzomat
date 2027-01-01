package st.misa.menzomat.card.data.profile.studentcenter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MealCarryOverTest {
    @Test
    fun `novi sad carries meals over into the next month`() {
        assertTrue(StudentCenterProfile(StudentCenters.NoviSad).carriesMealsOver)
    }

    @Test
    fun `belgrade meals expire with their month`() {
        assertFalse(StudentCenterProfile(StudentCenters.Belgrade).carriesMealsOver)
    }

    @Test
    fun `only belgrade sells meals for ten days at a time`() {
        assertTrue(StudentCenterProfile(StudentCenters.Belgrade).hasTenDayPeriods)
        assertFalse(StudentCenterProfile(StudentCenters.NoviSad).hasTenDayPeriods)
    }

    @Test
    fun `belgrade sells the next month from the 27th`() {
        assertEquals(27, StudentCenterProfile(StudentCenters.Belgrade).nextMonthOnSaleFrom)
    }

    @Test
    fun `novi sad does not write the next month on the card`() {
        assertNull(StudentCenterProfile(StudentCenters.NoviSad).nextMonthOnSaleFrom)
    }
}
