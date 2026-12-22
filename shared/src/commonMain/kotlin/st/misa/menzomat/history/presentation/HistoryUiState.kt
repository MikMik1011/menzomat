package st.misa.menzomat.history.presentation

import st.misa.menzomat.history.domain.meals.PeriodSummary

enum class PeriodMode { Month, Year }

data class UnsavedCard(val name: String?)

data class ShownPeriod(
    val summary: PeriodSummary,
    val canGoEarlier: Boolean,
    val canGoLater: Boolean,
    /** Whether any meal was ever counted for this student. */
    val hasMealsEver: Boolean,
)

data class HistoryUiState(
    val isLoaded: Boolean = false,
    val isOn: Boolean = false,
    /** The last card read, while history is on and it is not saved; a closed notice does not matter here. */
    val unsavedCard: UnsavedCard? = null,
    val students: List<StudentOption> = emptyList(),
    val selected: StudentOption? = null,
    /** Null exactly when nobody is selected. */
    val period: ShownPeriod? = null,
)
