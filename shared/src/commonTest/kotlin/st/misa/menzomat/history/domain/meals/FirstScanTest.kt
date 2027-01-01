package st.misa.menzomat.history.domain.meals

import st.misa.menzomat.history.domain.model.ScanNumbers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FirstScanTest {
    private fun firstScan(numbers: ScanNumbers) = scanOn(december(22), numbers)

    @Test
    fun `the meals shown are on their date`() {
        assertEquals(
            MealRecord(december(21)..december(21), m(0, 2, 1), MealSource.LastTransaction),
            mealsAtFirstScan(firstScan(numbers(21, m(0, 2, 1)))),
        )
    }

    @Test
    fun `a top-up adds nothing`() {
        assertNull(mealsAtFirstScan(firstScan(numbers(21, m(0, 0, 0)))))
    }

    @Test
    fun `an unreadable last transaction adds nothing`() {
        assertNull(mealsAtFirstScan(firstScan(numbers(21, null))))
        assertNull(mealsAtFirstScan(firstScan(numbers(21, m(0, 1, 0)).copy(lastTransactionDate = null))))
    }

    @Test
    fun `a replacement card adds its later meals`() {
        assertEquals(
            MealRecord(december(21)..december(21), m(0, 1, 1), MealSource.LastTransaction),
            mealsAtFirstScan(firstScan(numbers(21, m(0, 1, 1))), previousCardLastSeen = december(18)),
        )
    }

    @Test
    fun `a replacement card repeats nothing`() {
        assertNull(mealsAtFirstScan(firstScan(numbers(18, m(0, 1, 1))), previousCardLastSeen = december(18)))
    }

    @Test
    fun `a history that starts empty adds nothing`() {
        assertNull(mealsAtFirstScan(firstScan(numbers(22, m(0, 2, 1))).copy(startsEmpty = true)))
    }
}
