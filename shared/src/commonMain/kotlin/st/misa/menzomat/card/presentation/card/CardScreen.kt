package st.misa.menzomat.card.presentation.card

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.presentation.card.components.BetterMatchDialog
import st.misa.menzomat.card.presentation.card.components.DecodedCard
import st.misa.menzomat.card.presentation.card.components.DeleteDataDialog
import st.misa.menzomat.card.presentation.card.components.ErrorCard
import st.misa.menzomat.card.presentation.card.components.IdlePrompt
import st.misa.menzomat.card.presentation.card.components.NfcDisabledCard
import st.misa.menzomat.card.presentation.card.components.NfcUnavailableCard
import st.misa.menzomat.card.presentation.card.components.ProfilePicker
import st.misa.menzomat.card.presentation.card.components.UnrecognizedCard
import st.misa.menzomat.card.presentation.profileName
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.action_delete_data
import st.misa.menzomat.shared.resources.action_settings
import st.misa.menzomat.shared.resources.card_save
import st.misa.menzomat.shared.resources.card_title
import st.misa.menzomat.ui.components.FollowScroll
import st.misa.menzomat.ui.theme.MeasuredPage
import st.misa.menzomat.ui.theme.ScreenInsets
import st.misa.menzomat.ui.theme.centeredContentInset
import st.misa.menzomat.ui.theme.contentMaxWidth
import st.misa.menzomat.ui.theme.hasTwoColumns
import st.misa.menzomat.ui.theme.screenMargin
import st.misa.menzomat.ui.theme.spacing
import st.misa.menzomat.ui.theme.spatialSpec
import st.misa.menzomat.ui.theme.titleStartingAt
import st.misa.menzomat.ui.theme.withoutBottom

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardScreen(
    state: CardUiState,
    actions: CardActions,
    onOpenSettings: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    isCovered: Boolean = false,
) {
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    // The uid of the card the delete question is about: another card can be read while it is open.
    var askedToDelete by rememberSaveable { mutableStateOf<String?>(null) }
    val shownUid = state.content.dump?.uid
    val scrollState = rememberScrollState()
    TopWhenThereIsNews(state, scrollState)
    val margin = screenMargin()
    // Material's colors, not the hero's teal, so the bar never merges with the hero; it tints once content scrolls under it.
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    scrollBehavior.state.FollowScroll(scrollState)

    // Measured, so the title lines up with the centered body, and the columns fit, at the width the page really has.
    MeasuredPage(modifier) { pageWidth ->
        val titleInset = centeredContentInset(pageWidth)
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            contentWindowInsets = ScreenInsets.scaffold,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(Res.string.card_title),
                            Modifier.titleStartingAt(titleInset + margin + MaterialTheme.spacing.small).semantics { heading() },
                        )
                    },
                    windowInsets = ScreenInsets.topBar,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        if (shownUid != null && state.saveOffer == SaveOffer.Icon) {
                            IconButton(onClick = { actions.onSaveCard(shownUid) }, shapes = IconButtonDefaults.shapes()) {
                                Icon(Icons.Rounded.BookmarkBorder, contentDescription = stringResource(Res.string.card_save))
                            }
                        }
                        if (shownUid != null) {
                            IconButton(onClick = { askedToDelete = shownUid }, shapes = IconButtonDefaults.shapes()) {
                                Icon(Icons.Rounded.Delete, contentDescription = stringResource(Res.string.action_delete_data))
                            }
                        }
                        IconButton(onClick = onOpenSettings, shapes = IconButtonDefaults.shapes()) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(Res.string.action_settings))
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding.withoutBottom()),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (state.isLoaded) {
                    Body(
                        state, actions, isWide = hasTwoColumns(pageWidth), margin, scrollState,
                        bottomInset = innerPadding.calculateBottomPadding(),
                        onPickProfile = { pickerOpen = true },
                    )
                    // Over the page, so it neither scrolls away nor moves what is under it.
                    if (state.isReading && state.content != CardContent.Empty) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }
    }

    // Closed for good by another card, so it does not come back with the first one. Before loading there is no card yet.
    LaunchedEffect(state.isLoaded, shownUid) {
        if (state.isLoaded && askedToDelete != shownUid) askedToDelete = null
    }
    askedToDelete?.takeIf { it == shownUid }?.let { uid ->
        DeleteDataDialog(
            onConfirm = {
                askedToDelete = null
                actions.onDeleteData(uid)
            },
            onDismiss = { askedToDelete = null },
        )
    }

    // Settings, open on top, is where the profile is changed, and a swipe can still go back: the question waits.
    (state.content as? CardContent.Decoded)?.betterMatch?.takeUnless { isCovered }?.let { match ->
        BetterMatchDialog(
            profileName = profileName(match.profile.id, match.profile.name),
            onSwitch = { actions.onSelectProfile(ProfileSelection.Auto) },
            onKeep = actions::onKeepProfile,
        )
    }

    if (pickerOpen) {
        val candidates = when (val content = state.content) {
            is CardContent.Decoded -> content.candidates
            is CardContent.Unrecognized -> content.candidates
            CardContent.Empty -> emptyList()
        }
        ProfilePicker(
            candidates = candidates,
            selection = state.selection,
            onSelect = actions::onSelectProfile,
            onDismiss = { pickerOpen = false },
        )
    }
}

/**
 * Takes the page to its top for a read error or a card other than the one shown, whose name and save notice are there.
 * The same card read again leaves the page where it is, and so does turning the phone or coming back to the tab.
 */
@Composable
private fun TopWhenThereIsNews(state: CardUiState, scrollState: ScrollState) {
    val uid = state.content.dump?.uid
    val hasError = state.error != null
    var seenUid by rememberSaveable { mutableStateOf<String?>(null) }
    var hasSeenError by rememberSaveable { mutableStateOf(false) }
    val scrollSpec = spatialSpec<Float>()
    LaunchedEffect(state.isLoaded, uid, hasError) {
        if (!state.isLoaded) return@LaunchedEffect
        val isNews = uid != seenUid || (hasError && !hasSeenError)
        seenUid = uid
        hasSeenError = hasError
        if (isNews) scrollState.animateScrollTo(0, scrollSpec)
    }
}

@Composable
private fun Body(
    state: CardUiState,
    actions: CardActions,
    isWide: Boolean,
    margin: Dp,
    scrollState: ScrollState,
    bottomInset: Dp,
    onPickProfile: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.contentMaxWidth().fillMaxWidth()
                .padding(start = margin, top = spacing.medium, end = margin, bottom = spacing.medium + bottomInset),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
        ) {
            state.error?.let { ErrorCard(it, actions::onDismissError) }
            val hasCard = state.content != CardContent.Empty
            when (state.nfcStatus) {
                NfcStatus.Unavailable -> NfcUnavailableCard(hasCard)
                NfcStatus.Disabled -> NfcDisabledCard(hasCard, actions::onOpenNfcSettings)
                NfcStatus.Ready -> Unit
            }
            when (val content = state.content) {
                CardContent.Empty -> if (state.nfcStatus == NfcStatus.Ready) IdlePrompt(state.isReading)
                is CardContent.Decoded -> DecodedCard(content, state, actions, isWide)
                is CardContent.Unrecognized -> UnrecognizedCard(content, state.cardChoices, actions, onPickProfile)
            }
        }
    }
}
