package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.toInstant
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.ScanNumbers

/** Breakfasts, lunches and dinners. */
internal fun m(breakfast: Int, lunch: Int, dinner: Int) = MealBalance(breakfast, lunch, dinner)

/** The 14th is a Monday. */
internal fun december(day: Int) = LocalDate(2026, 12, day)

/** A made-up card whose last transaction was on [day] in December 2026. */
internal fun numbers(
    day: Int,
    last: MealBalance?,
    counter: Int = 100,
    balance: MealBalance = m(10, 20, 15),
    left: MealBalance? = m(5, 5, 5),
    month: YearMonth = YearMonth(2026, 12),
) = ScanNumbers(
    cardUid = "04A1B2C3D4E5F6",
    balanceMonth = month,
    balance = balance,
    leftToBuy = left,
    nextMonth = null,
    counter = counter,
    lastTransactionDate = december(day),
    lastTransactionMeals = last,
    cashRsd = null,
)

/** A scan at noon in Belgrade. */
internal fun scanOn(day: LocalDate, numbers: ScanNumbers): SavedScan {
    val noon = LocalDateTime(day, LocalTime(12, 0)).toInstant(CARD_TIME_ZONE)
    return SavedScan(id = 1, firstSeen = noon, lastSeen = noon, numbers = numbers)
}
