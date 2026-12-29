package st.misa.menzomat.card.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.card.presentation.profileName
import st.misa.menzomat.card.presentation.rememberBugReportDraft
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.about_report
import st.misa.menzomat.shared.resources.about_source
import st.misa.menzomat.shared.resources.about_tip
import st.misa.menzomat.shared.resources.about_version
import st.misa.menzomat.shared.resources.legal_license
import st.misa.menzomat.shared.resources.legal_privacy
import st.misa.menzomat.shared.resources.legal_terms
import st.misa.menzomat.shared.resources.report_failed
import st.misa.menzomat.shared.resources.settings_about_section
import st.misa.menzomat.shared.resources.settings_back
import st.misa.menzomat.shared.resources.settings_dynamic_color
import st.misa.menzomat.shared.resources.settings_legal_section
import st.misa.menzomat.shared.resources.settings_open_on_tap
import st.misa.menzomat.shared.resources.settings_profile_auto
import st.misa.menzomat.shared.resources.settings_profile_section
import st.misa.menzomat.shared.resources.settings_quick_access_section
import st.misa.menzomat.shared.resources.settings_theme_dark
import st.misa.menzomat.shared.resources.settings_theme_light
import st.misa.menzomat.shared.resources.settings_theme_section
import st.misa.menzomat.shared.resources.settings_theme_system
import st.misa.menzomat.shared.resources.settings_title
import st.misa.menzomat.shared.resources.settings_widget_add
import st.misa.menzomat.shared.resources.settings_widget_failed
import st.misa.menzomat.ui.components.ButtonLabel
import st.misa.menzomat.ui.components.ChoiceRow
import st.misa.menzomat.ui.components.InfoCard
import st.misa.menzomat.ui.components.InfoRow
import st.misa.menzomat.ui.components.LinkRow
import st.misa.menzomat.ui.components.MenuRow
import st.misa.menzomat.ui.components.SectionHeader
import st.misa.menzomat.ui.components.SwitchRow
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.ScreenInsets
import st.misa.menzomat.ui.theme.centeredContentInset
import st.misa.menzomat.ui.theme.contentMaxWidth
import st.misa.menzomat.ui.theme.screenMargin
import st.misa.menzomat.ui.theme.spacing
import st.misa.menzomat.ui.theme.titleAfterIconStartingAt
import st.misa.menzomat.ui.theme.withoutBottom

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reportDraft = rememberBugReportDraft()
    val failedMessage = stringResource(Res.string.report_failed)

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is SettingsEffect.ReportBug ->
                        if (!reportDraft.open(effect.attachment)) snackbarHostState.showSnackbar(failedMessage)
                }
            }
        }
    }

    SettingsScreen(state, viewModel, onBack, modifier, snackbarHostState)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    // Material's colors, not the hero's teal, so the bar never merges with the hero; it tints once content scrolls under it.
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val title = stringResource(Res.string.settings_title)
    val margin = screenMargin()
    // Measured, so the title lines up with the centered body at the width the screen really has. It opens on top of
    // another screen, so a screen reader is told its name.
    BoxWithConstraints(modifier.semantics { paneTitle = title }) {
        val titleInset = centeredContentInset(maxWidth)
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            contentWindowInsets = ScreenInsets.scaffold,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(title, Modifier.titleAfterIconStartingAt(titleInset + margin + MaterialTheme.spacing.medium).semantics { heading() })
                    },
                    windowInsets = ScreenInsets.topBar,
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.settings_back))
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { innerPadding ->
            // As wide as the page, so the margins beside a centered body scroll it too.
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding.withoutBottom()).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .contentMaxWidth()
                        .fillMaxWidth()
                        .padding(horizontal = margin)
                        .padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.medium + innerPadding.calculateBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                ) {
                    ProfileSection(state, actions)
                    QuickAccessSection(snackbarHostState)
                    ThemeSection(state, actions)
                    AboutSection(actions)
                    LegalSection()
                }
            }
        }
    }
}

@Composable
private fun ProfileSection(state: SettingsUiState, actions: SettingsActions) {
    val selection = state.settings.selection
    SectionTitle(stringResource(Res.string.settings_profile_section))
    InfoCard {
        ChoiceRow(
            title = stringResource(Res.string.settings_profile_auto),
            selected = selection is ProfileSelection.Auto,
            onClick = { actions.onSelectProfile(ProfileSelection.Auto) },
        )
        state.profiles.forEach { profile ->
            ChoiceRow(
                title = profileName(profile.id, profile.name),
                selected = (selection as? ProfileSelection.Manual)?.profileId == profile.id,
                onClick = { actions.onSelectProfile(ProfileSelection.Manual(profile.id)) },
            )
        }
    }
}

/** The ways to the meals that skip finding the app: each is left out where the platform or the home screen has no such thing. */
@Composable
private fun QuickAccessSection(snackbarHostState: SnackbarHostState) {
    val opening = LocalPlatformServices.current.cardTapOpening
    val pinner = LocalPlatformServices.current.widgetPinner
    var isOpeningEnabled by remember(opening) { mutableStateOf(opening.isEnabled) }
    var canAddWidget by remember(pinner) { mutableStateOf(pinner.isSupported) }
    // The user may come back from the system settings, which have a say in opening too, or with another launcher.
    LifecycleResumeEffect(opening, pinner) {
        isOpeningEnabled = opening.isEnabled
        canAddWidget = pinner.isSupported
        onPauseOrDispose {}
    }
    if (!opening.isSupported && !canAddWidget) return
    var isPicking by rememberSaveable { mutableStateOf(false) }
    SectionTitle(stringResource(Res.string.settings_quick_access_section))
    InfoCard(rowGap = MaterialTheme.spacing.small) {
        if (opening.isSupported) {
            SwitchRow(
                label = stringResource(Res.string.settings_open_on_tap),
                icon = Icons.Rounded.Contactless,
                checked = isOpeningEnabled,
                onCheckedChange = {
                    opening.setEnabled(it)
                    isOpeningEnabled = opening.isEnabled
                },
            )
        }
        if (canAddWidget) {
            MenuRow(stringResource(Res.string.settings_widget_add), Icons.Rounded.Widgets, onClick = { isPicking = true })
        }
    }
    val scope = rememberCoroutineScope()
    val failedMessage = stringResource(Res.string.settings_widget_failed)
    if (isPicking && canAddWidget) {
        WidgetPicker(
            onPick = { widget -> if (!pinner.pin(widget)) scope.launch { snackbarHostState.showSnackbar(failedMessage) } },
            onDismiss = { isPicking = false },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeSection(state: SettingsUiState, actions: SettingsActions) {
    SectionTitle(stringResource(Res.string.settings_theme_section))
    val modes = listOf(
        ThemeMode.System to Res.string.settings_theme_system,
        ThemeMode.Light to Res.string.settings_theme_light,
        ThemeMode.Dark to Res.string.settings_theme_dark,
    )
    InfoCard(rowGap = MaterialTheme.spacing.small) {
        // A connected button group, which replaces segmented buttons in Material 3 Expressive.
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            modes.forEachIndexed { index, (mode, label) ->
                val text = stringResource(label)
                val isSelected = state.settings.themeMode == mode
                ToggleButton(
                    checked = isSelected,
                    onCheckedChange = { actions.onSelectTheme(mode) },
                    // One choice of three, read as selected rather than as a checked toggle.
                    modifier = Modifier.weight(1f).clearAndSetSemantics {
                        role = Role.RadioButton
                        selected = isSelected
                        contentDescription = text
                        onClick {
                            actions.onSelectTheme(mode)
                            true
                        }
                    },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                ) { ButtonLabel(text) }
            }
        }
        if (LocalPlatformServices.current.theme.supportsDynamicColor) {
            SwitchRow(
                label = stringResource(Res.string.settings_dynamic_color),
                icon = Icons.Rounded.Wallpaper,
                checked = state.settings.useDynamicColor,
                onCheckedChange = actions::onToggleDynamicColor,
            )
        }
    }
}

@Composable
private fun AboutSection(actions: SettingsActions) {
    SectionTitle(stringResource(Res.string.settings_about_section))
    val version = LocalPlatformServices.current.appInfo.versionName
    val openUrl = urlOpener()
    InfoCard(rowGap = MaterialTheme.spacing.small) {
        if (version.isNotBlank()) InfoRow(stringResource(Res.string.about_version), version, icon = Icons.Rounded.Info)
        LinkRow(stringResource(Res.string.about_source), Icons.Rounded.Code, openUrl(SOURCE_URL))
        LinkRow(stringResource(Res.string.about_tip), Icons.Rounded.LunchDining, openUrl(TIP_URL))
        LinkRow(stringResource(Res.string.about_report), Icons.Rounded.BugReport, actions::onReportBug)
    }
}

@Composable
private fun LegalSection() {
    SectionTitle(stringResource(Res.string.settings_legal_section))
    val openUrl = urlOpener()
    InfoCard(rowGap = MaterialTheme.spacing.small) {
        LinkRow(stringResource(Res.string.legal_privacy), Icons.Rounded.PrivacyTip, openUrl(PRIVACY_URL))
        LinkRow(stringResource(Res.string.legal_terms), Icons.Rounded.Description, openUrl(TERMS_URL))
        LinkRow(stringResource(Res.string.legal_license), Icons.Rounded.Gavel, openUrl(LICENSE_URL))
    }
}

/** What a row does to open its link; nothing happens on a phone without a browser. */
@Composable
private fun urlOpener(): (String) -> () -> Unit {
    val uriHandler = LocalUriHandler.current
    return { url -> { runCatching { uriHandler.openUri(url) } } }
}

private const val SOURCE_URL = "https://github.com/MikMik1011/menzomat"
private const val LICENSE_URL = "$SOURCE_URL/blob/main/LICENSE"
private const val PRIVACY_URL = "$SOURCE_URL/blob/main/docs/privacy-policy.md"
private const val TERMS_URL = "$SOURCE_URL/blob/main/docs/terms-of-service.md"
private const val TIP_URL = "https://misa.st/support"

@Composable
private fun SectionTitle(text: String) {
    SectionHeader(text, Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small))
}
