package st.misa.menzomat.history.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.history.domain.meals.CARD_TIME_ZONE
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.platform.rememberToday

@Composable
fun HistoryRoute(
    onOpenSettings: () -> Unit,
    isReading: Boolean,
    nfcStatus: NfcStatus,
    isArriving: () -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = koinViewModel(),
) {
    val platform = LocalPlatformServices.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val today = rememberToday(CARD_TIME_ZONE).date
    LaunchedEffect(viewModel, today) { viewModel.onToday(today) }
    HistoryScreen(
        state = state,
        actions = viewModel,
        today = today,
        isReading = isReading,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        isArriving = isArriving,
        nfcStatus = nfcStatus,
        onOpenNfcSettings = platform.nfcSettings::open,
    )
}
