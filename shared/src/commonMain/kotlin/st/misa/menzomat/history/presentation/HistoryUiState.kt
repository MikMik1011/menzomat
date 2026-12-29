package st.misa.menzomat.history.presentation

import st.misa.menzomat.history.domain.meals.CountedStart
import st.misa.menzomat.history.domain.meals.MealStreak
import st.misa.menzomat.history.domain.meals.PeriodSummary

enum class PeriodMode { Month, Year }

data class UnsavedCard(val uid: String, val name: String?)

data class ShownPeriod(
    val summary: PeriodSummary,
    val canGoEarlier: Boolean,
    val canGoLater: Boolean,
    /** Whether any meal was ever counted for this student. */
    val hasMealsEver: Boolean,
    /** Only in a month whose meals before the first scan are known or asked for. */
    val start: CountedStart? = null,
)

data class HistoryUiState(
    val isLoaded: Boolean = false,
    val isOn: Boolean = false,
    /** The last card read, while history is on and it is not saved; a closed notice does not matter here. */
    val unsavedCard: UnsavedCard? = null,
    val students: List<StudentOption> = emptyList(),
    val selected: StudentOption? = null,
    val mode: PeriodMode = PeriodMode.Month,
    /** The month and its year, both at hand since a swipe shows the two side by side. Null exactly when nobody is selected. */
    val monthPeriod: ShownPeriod? = null,
    val yearPeriod: ShownPeriod? = null,
    /** The same for every period, since it belongs to the student. */
    val streak: MealStreak? = null,
) {
    val period: ShownPeriod? get() = periodIn(mode)

    fun periodIn(mode: PeriodMode): ShownPeriod? = when (mode) {
        PeriodMode.Month -> monthPeriod
        PeriodMode.Year -> yearPeriod
    }
}
