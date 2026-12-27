package st.misa.menzomat.card.presentation.card

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import st.misa.menzomat.card.domain.model.CardReadError
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.ScanEvent
import st.misa.menzomat.card.domain.profile.CardProfile
import st.misa.menzomat.card.domain.profile.DecodedDump
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.card.domain.profile.Scored
import st.misa.menzomat.card.domain.profile.StoredCardDecoder
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.card.presentation.toAttachment
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.core.domain.desfire.toJson

class CardViewModel(
    private val repository: CardRepository,
    private val settings: SettingsRepository,
    private val resolver: ProfileResolver,
) : ViewModel(), CardActions {

    /** Suggestions the user declined, as card uid to suggested profile id. Forgotten when the app restarts. */
    private val keptProfiles = MutableStateFlow<Set<Pair<String, String>>>(emptySet())

    private val isReading = MutableStateFlow(false)
    private val error = MutableStateFlow<CardReadError?>(null)

    private val _effects = Channel<CardEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val decoder = StoredCardDecoder(repository, settings, resolver)

    /** Switching the profile re-decodes the stored dump without another tap. */
    val uiState: StateFlow<CardUiState> = combine(
        combine(
            repository.nfcStatus,
            decoder.storedCard,
            isReading,
            error,
        ) { nfcStatus, storedCard, isReading, readError ->
            CardUiState(
                isLoaded = true,
                nfcStatus = nfcStatus,
                isReading = isReading,
                error = readError,
                selection = storedCard.selection,
                content = storedCard.decoded?.toContent() ?: CardContent.Empty,
            )
        },
        keptProfiles,
    ) { state, kept -> state.withoutKeptSuggestion(kept) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CardUiState())

    init {
        viewModelScope.launch {
            repository.scans.collect { event ->
                when (event) {
                    ScanEvent.Started -> {
                        isReading.value = true
                        error.value = null
                    }
                    is ScanEvent.Completed -> {
                        isReading.value = false
                        // Two reads can overlap when a tap opens the app: a failed first one no longer matters.
                        error.value = null
                    }
                    is ScanEvent.Failed -> {
                        isReading.value = false
                        error.value = event.error
                    }
                }
            }
        }
    }

    override fun onSelectProfile(selection: ProfileSelection) {
        viewModelScope.launch { settings.setSelection(selection) }
    }

    override fun onOpenNfcSettings() {
        _effects.trySend(CardEffect.OpenNfcSettings)
    }

    override fun onShareDump() {
        currentDump()?.let { _effects.trySend(CardEffect.ShareText(it.toJson())) }
    }

    override fun onCopyDump() {
        currentDump()?.let { _effects.trySend(CardEffect.CopyText(it.toJson())) }
    }

    override fun onSaveDump() {
        currentDump()?.let { _effects.trySend(CardEffect.SaveText(dumpFileName(it), it.toJson())) }
    }

    override fun onKeepProfile() {
        val decoded = uiState.value.content as? CardContent.Decoded ?: return
        val match = decoded.betterMatch ?: return
        keptProfiles.update { it + (decoded.dump.uid to match.profile.id) }
    }

    override fun onDeleteData() {
        viewModelScope.launch { repository.clearLastDump() }
        keptProfiles.value = emptySet()
        error.value = null
    }

    override fun onDismissError() {
        error.update { null }
    }

    override fun onReportUnknownFaculty() {
        val decoded = uiState.value.content as? CardContent.Decoded ?: return
        val faculty = decoded.unknownFaculty ?: return
        _effects.trySend(CardEffect.ReportUnknownFaculty(decoded.profile.name, faculty.id, decoded.dump.toAttachment()))
    }

    private fun currentDump(): CardDump? = when (val content = uiState.value.content) {
        is CardContent.Decoded -> content.dump
        is CardContent.Unrecognized -> content.dump
        CardContent.Empty -> null
    }

    private fun DecodedDump.toContent(): CardContent = when (this) {
        is DecodedDump.Recognized -> CardContent.Decoded(
            card = card,
            dump = dump,
            profile = resolution.profile.toInfo(),
            isAuto = resolution.isAuto,
            isLowConfidence = resolution.isLowConfidence,
            candidates = resolution.candidates.map { it.toCandidate() },
            betterMatch = resolution.candidates.firstOrNull()
                ?.takeIf { it.profile.id != resolution.profile.id && it.score > resolution.score }
                ?.toCandidate(),
            carriesMealsOver = resolution.profile.carriesMealsOver,
            nextMonthOnSaleFrom = resolution.profile.nextMonthOnSaleFrom,
        )
        is DecodedDump.Unrecognized -> CardContent.Unrecognized(dump, resolution.candidates.map { it.toCandidate() })
    }

    private fun CardUiState.withoutKeptSuggestion(kept: Set<Pair<String, String>>): CardUiState {
        val decoded = content as? CardContent.Decoded ?: return this
        val match = decoded.betterMatch ?: return this
        return if (decoded.dump.uid to match.profile.id in kept) copy(content = decoded.copy(betterMatch = null)) else this
    }

    private fun Scored.toCandidate() = ProfileCandidate(profile.toInfo(), score)

    private fun CardProfile.toInfo() = ProfileInfo(id, displayName, shortName)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
