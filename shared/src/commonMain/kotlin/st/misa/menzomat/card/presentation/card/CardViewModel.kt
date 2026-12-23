package st.misa.menzomat.card.presentation.card

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okio.IOException
import st.misa.menzomat.card.domain.model.CardReadError
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.ScanEvent
import st.misa.menzomat.card.domain.profile.CardProfile
import st.misa.menzomat.card.domain.profile.DecodedDump
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.card.domain.profile.Scored
import st.misa.menzomat.card.domain.profile.StoredCardDecoder
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.card.presentation.toAttachment
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.core.domain.desfire.toJson
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.repository.CardStatus
import st.misa.menzomat.history.domain.repository.SavedCardRepository
import st.misa.menzomat.history.presentation.StudentOption
import st.misa.menzomat.history.presentation.toOption
import kotlin.time.Duration.Companion.seconds

class CardViewModel(
    private val repository: CardRepository,
    private val settings: SettingsRepository,
    private val resolver: ProfileResolver,
    private val savedCards: SavedCardRepository,
    private val profiles: ProfileRegistry,
) : ViewModel(), CardActions {

    /** Suggestions the user declined, as card uid to suggested profile id. Forgotten when the app restarts. */
    private val keptProfiles = MutableStateFlow<Set<Pair<String, String>>>(emptySet())

    private val isReading = MutableStateFlow(false)
    private val error = MutableStateFlow<CardReadError?>(null)

    private val _effects = Channel<CardEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val _needsCardScreen = Channel<Unit>(Channel.CONFLATED)

    /** A scan ended that the History tab cannot show: an error, a card that is not saved, or any card while history is off. */
    val needsCardScreen: Flow<Unit> = _needsCardScreen.receiveAsFlow()
    private var checkingHistory: Job? = null

    private val decoder = StoredCardDecoder(repository, settings, resolver)

    /** The card being deleted. It is not saved any more, but must not ask to be saved until the next card is on screen. */
    private val deletedDump = MutableStateFlow<CardDump?>(null)
    private var deleting: Job? = null
    private var opening: Job? = null

    /**
     * Whether the stored card is saved, with the uid of the card it is about. Null until the saved cards answer: they
     * may be slow or never do, and the card is shown without waiting for them.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val savedStatus: StateFlow<Pair<String, CardStatus>?> = repository.lastDump.distinctUntilChanged()
        .flatMapLatest { dump -> if (dump == null) flowOf(null) else savedCards.statusOf(dump).map { dump.uid to it } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    // Both keep their last answer while the app is in the background, so the screen does not jump on coming back.
    private val saved: StateFlow<List<SavedStudent>> =
        savedCards.cards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val cardState: Flow<CardUiState> = combine(
        decoder.storedCard,
        savedStatus,
        saved,
        deletedDump,
    ) { storedCard, savedStatus, saved, deleted ->
        val dump = storedCard.decoded?.dump
        val content = storedCard.decoded?.toContent() ?: CardContent.Empty
        // Only what is known of this very card: the one before it may have been saved, or not.
        val status = savedStatus?.takeIf { (uid, _) -> uid == dump?.uid }?.second
        CardUiState(
            selection = storedCard.selection,
            content = content,
            saveOffer = if (status == null || dump == deleted) SaveOffer.None else status.toOffer(),
            cardChoices = if (status == null) CardChoices() else choicesFor(content, status, saved),
        )
    }

    /** Switching the profile re-decodes the stored dump without another tap. */
    val uiState: StateFlow<CardUiState> = combine(
        combine(
            repository.nfcStatus,
            cardState,
            isReading,
            error,
            settings.settings.map { it.isHistoryOn }.distinctUntilChanged(),
        ) { nfcStatus, cardState, isReading, readError, isHistoryOn ->
            cardState.copy(
                isLoaded = true,
                nfcStatus = nfcStatus,
                isReading = isReading,
                error = readError,
                isHistoryOn = isHistoryOn,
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
                        // Only the last card decides which screen is needed.
                        checkingHistory?.cancel()
                        isReading.value = true
                        error.value = null
                    }
                    is ScanEvent.Completed -> {
                        isReading.value = false
                        // Two reads can overlap when a tap opens the app: a failed first one no longer matters.
                        error.value = null
                        // On its own, so the next card never waits for the database.
                        checkingHistory = launch { if (!isShownInHistory(event.dump)) _needsCardScreen.trySend(Unit) }
                    }
                    is ScanEvent.Failed -> {
                        isReading.value = false
                        error.value = event.error
                        _needsCardScreen.trySend(Unit)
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

    override fun onDeleteData(cardUid: String) {
        val dump = currentDump()?.takeIf { it.uid == cardUid } ?: return
        opening?.cancel()
        deletedDump.value = dump
        deleting = viewModelScope.launch {
            // On its own, so that it still goes through when it takes longer than the screen waits for it.
            val deletion = viewModelScope.launch { savedCards.deleteCard(dump) }
            withTimeoutOrNull(SAVED_CARDS_TIMEOUT) { deletion.join() }
            val isDone = replaceStoredCard(dump, by = answerOrNull { nextCardAfter(dump) })
            // Unless another card is being deleted by now.
            if (!isDone) deletedDump.compareAndSet(dump, null)
        }
        error.value = null
    }

    /** The saved card read last, except the student of [deleted], who is still there when the delete failed. */
    private suspend fun nextCardAfter(deleted: CardDump): CardDump? {
        val status = savedCards.statusOf(deleted).first()
        val notDeleted = status as? CardStatus.Saved
        return savedCards.cards.first()
            .filter { it.id != notDeleted?.studentId }
            // A copy that cannot be read is passed over, and so is one of the deleted card when only its uid is known.
            .firstNotNullOfOrNull { student ->
                savedCards.cardOf(student.id)?.takeUnless { status == CardStatus.NotEligible && it.uid == deleted.uid }
            }
    }

    /** [CardRepository.replaceLastDump], and false also when [by] cannot be stored; the stored card is then left as it is. */
    private suspend fun replaceStoredCard(shown: CardDump?, by: CardDump?): Boolean = try {
        repository.replaceLastDump(shown, by)
    } catch (_: IOException) {
        false
    }

    /**
     * What [question] to the saved cards returns, or null when they take too long. It is asked on its own, because
     * a thread that is stuck in the database cannot be cancelled, only left behind.
     */
    private suspend fun <T> answerOrNull(question: suspend () -> T?): T? {
        val answer = viewModelScope.async { question() }
        return try {
            withTimeoutOrNull(SAVED_CARDS_TIMEOUT) { answer.await() }
        } finally {
            // Also when whoever asked is cancelled, as the check after a scan is by the next card.
            answer.cancel()
        }
    }

    override fun onSaveCard(cardUid: String) {
        val dump = currentDump()?.takeIf { it.uid == cardUid } ?: return
        viewModelScope.launch { savedCards.save(dump) }
    }

    override fun onDismissSaveNotice(cardUid: String) {
        viewModelScope.launch { savedCards.dismissNotice(cardUid) }
    }

    override fun onOpenSavedCard(studentId: Long) {
        if (studentId == uiState.value.cardChoices.shownId || deleting?.isActive == true) return
        val shown = currentDump()
        opening?.cancel()
        opening = viewModelScope.launch {
            val card = answerOrNull { savedCards.cardOf(studentId) } ?: return@launch
            if (replaceStoredCard(shown, by = card)) error.value = null
        }
    }

    override fun onDismissError() {
        error.update { null }
    }

    override fun onReportUnknownFaculty() {
        val decoded = uiState.value.content as? CardContent.Decoded ?: return
        val faculty = decoded.unknownFaculty ?: return
        _effects.trySend(CardEffect.ReportUnknownFaculty(decoded.profile.name, faculty.id, decoded.dump.toAttachment()))
    }

    /** False also when the saved cards take too long: History would then have nothing new to show. */
    private suspend fun isShownInHistory(dump: CardDump): Boolean =
        settings.settings.first().isHistoryOn && answerOrNull { savedCards.statusOf(dump).first() } is CardStatus.Saved

    private fun currentDump(): CardDump? = uiState.value.content.dump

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
        )
        is DecodedDump.Unrecognized -> CardContent.Unrecognized(dump, resolution.candidates.map { it.toCandidate() })
    }

    private fun CardStatus.toOffer(): SaveOffer = when (this) {
        CardStatus.NotEligible, is CardStatus.Saved -> SaveOffer.None
        is CardStatus.NotSaved -> if (isNoticeDismissed) SaveOffer.Icon else SaveOffer.Notice
    }

    /** The card on screen first, then the other saved ones, the one read last first. */
    private fun choicesFor(content: CardContent, status: CardStatus, saved: List<SavedStudent>): CardChoices {
        if (content == CardContent.Empty) return CardChoices()
        val shownId = (status as? CardStatus.Saved)?.studentId ?: StudentOption.UNSAVED
        val (shown, notShown) = saved.partition { it.id == shownId }
        // Right after a save the list can be ahead of the status: this student is the one on screen too.
        val others = notShown.filter { it.key != (status as? CardStatus.NotSaved)?.key }
        if (others.isEmpty()) return CardChoices()
        val shownOption = shown.firstOrNull()?.toOption(profiles) ?: (content as? CardContent.Decoded)?.toOption(shownId) ?: unknownOption(shownId)
        return CardChoices(listOf(shownOption) + others.map { it.toOption(profiles) }, shownId)
    }

    /** The city is the detected one, as it is for a saved card, not that of a forced profile. */
    private fun CardContent.Decoded.toOption(id: Long) = StudentOption(
        id = id,
        name = displayName(card.holder?.firstName, card.holder?.lastName),
        faculty = card.institution?.faculty,
        index = card.institution?.studentId.orEmpty(),
        city = (candidates.firstOrNull()?.profile ?: profile).name,
    )

    /** A card no profile recognizes says nothing of whose it is. */
    private fun unknownOption(id: Long) = StudentOption(id, name = null, faculty = null, index = "", city = "")

    private fun CardUiState.withoutKeptSuggestion(kept: Set<Pair<String, String>>): CardUiState {
        val decoded = content as? CardContent.Decoded ?: return this
        val match = decoded.betterMatch ?: return this
        return if (decoded.dump.uid to match.profile.id in kept) copy(content = decoded.copy(betterMatch = null)) else this
    }

    private fun Scored.toCandidate() = ProfileCandidate(profile.toInfo(), score)

    private fun CardProfile.toInfo() = ProfileInfo(id, displayName, shortName)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L

        /** How long a delete, opening a saved card or the check after a scan waits for each answer; it normally takes milliseconds. */
        val SAVED_CARDS_TIMEOUT = 2.seconds
    }
}
