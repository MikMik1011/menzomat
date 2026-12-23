package st.misa.menzomat.history.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.datetime.todayIn
import org.koin.compose.viewmodel.koinViewModel
import st.misa.menzomat.history.domain.meals.CARD_TIME_ZONE
import kotlin.time.Clock

@Composable
fun HistoryRoute(
    onOpenSettings: () -> Unit,
    isReading: Boolean,
    startsAtMonth: Boolean,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(Clock.System.todayIn(CARD_TIME_ZONE)) }
    // Asked again each time the app comes back, since it can stay open over midnight.
    LifecycleResumeEffect(viewModel) {
        today = Clock.System.todayIn(CARD_TIME_ZONE)
        viewModel.onToday(today)
        onPauseOrDispose {}
    }
    HistoryScreen(
        state = state,
        actions = viewModel,
        today = today,
        isReading = isReading,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        startsAtMonth = startsAtMonth,
    )
}
