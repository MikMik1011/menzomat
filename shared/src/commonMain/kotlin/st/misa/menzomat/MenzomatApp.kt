package st.misa.menzomat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import st.misa.menzomat.card.domain.model.AppSettings
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.card.presentation.card.CardRoute
import st.misa.menzomat.card.presentation.settings.SettingsRoute
import st.misa.menzomat.history.presentation.ScanEveryMealDialog
import st.misa.menzomat.ui.platform.PlatformServices
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.LocalReducedMotion
import st.misa.menzomat.ui.theme.MenzomatTheme
import st.misa.menzomat.ui.theme.effectsSpec
import st.misa.menzomat.ui.theme.isDarkTheme
import st.misa.menzomat.ui.theme.spatialSpec

/**
 * The whole UI, shared by every platform app. The app supplies [platform] and, if it cares,
 * learns the resolved dark mode through [onDarkTheme] (Android uses it for the system bars).
 * A new value of [cardTaps] starts the UI afresh on the card screen, whatever was open: a card tap opened the app.
 */
@Composable
fun MenzomatApp(
    platform: PlatformServices,
    cardTaps: Int = 0,
    onDarkTheme: (Boolean) -> Unit = {},
) {
    val settingsRepository = koinInject<SettingsRepository>()
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val dark = isDarkTheme(settings.themeMode)
    LaunchedEffect(dark) { onDarkTheme(dark) }
    val scope = rememberCoroutineScope()

    CompositionLocalProvider(LocalPlatformServices provides platform) {
        MenzomatTheme(
            themeMode = settings.themeMode,
            useDynamicColor = settings.useDynamicColor,
            platform = platform.theme,
        ) {
            key(cardTaps) { MenzomatNavHost() }
            // Over everything, since history is turned on in Settings and on the History tab.
            if (settings.isHistoryReminderDue) {
                ScanEveryMealDialog(onDismiss = { scope.launch { settingsRepository.dismissHistoryReminder() } })
            }
        }
    }
}

/**
 * Two destinations, so the "back stack" is one flag. The ViewModels live as long as the app, so state survives the trip.
 * Settings is a child of the card screen: it opens on top of it, and the card screen stays composed underneath (hidden
 * from screen readers and keyboard focus, still, and holding back its dialogs), so a predictive back gesture can show it. The gesture shrinks Settings and rounds its corners
 * as Material's back preview does; letting go slides it away from where the finger left it, and cancelling eases it back.
 */
@Composable
private fun MenzomatNavHost() {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val backNavigation = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(state = backNavigation, isBackEnabled = showSettings, onBackCompleted = { showSettings = false })

    // Bounded, so a settling spring never overshoots into a negative corner or a screen larger than the window.
    val backPreviewProgress = remember { Animatable(0f).apply { updateBounds(lowerBound = 0f, upperBound = 1f) } }
    // A completed gesture leaves the progress where it was, so the card screen's dimming fades out on its own.
    val previewDimming = remember { Animatable(0f) }
    var isSwipeFromRight by remember { mutableStateOf(false) }
    val backGesture = backNavigation.transitionState
    val settleSpec = spatialSpec<Float>()
    val fadeSpec = effectsSpec<Float>()
    LaunchedEffect(backGesture) {
        when {
            backGesture is NavigationEventTransitionState.InProgress -> {
                isSwipeFromRight = backGesture.latestEvent.swipeEdge == NavigationEvent.EDGE_RIGHT
                backPreviewProgress.snapTo(backGesture.latestEvent.progress)
            }
            // A cancelled gesture eases back; after a completed one Settings leaves from where it is.
            showSettings -> backPreviewProgress.animateTo(0f, settleSpec)
        }
    }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(showSettings) {
        if (showSettings) {
            // Focus left on the card screen's Settings button would stay on the covered screen.
            focusManager.clearFocus()
            backPreviewProgress.snapTo(0f)
            previewDimming.snapTo(1f)
        } else {
            previewDimming.animateTo(0f, fadeSpec)
        }
    }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val settingsShiftPx = with(LocalDensity.current) { SETTINGS_SHIFT.roundToPx() }.let { if (isRtl) -it else it }
    val slideSpec = spatialSpec<IntOffset>()
    // The covered card screen holds still, unless a back gesture shows it.
    val holdCardStill = LocalReducedMotion.current || (showSettings && backGesture !is NavigationEventTransitionState.InProgress)
    Box(Modifier.fillMaxSize()) {
        // Underneath a back preview the card screen is dimmed, so the shrinking Settings stands out from it.
        val scrim = MaterialTheme.colorScheme.scrim
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (showSettings) {
                        // Hidden from screen readers and from keyboard focus, as if it were not there.
                        Modifier.clearAndSetSemantics {}.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()
                    } else {
                        Modifier
                    },
                )
                .drawWithContent {
                    drawContent()
                    val dimming = PREVIEW_SCRIM * backPreviewProgress.value * previewDimming.value
                    if (dimming > 0f) drawRect(scrim, alpha = dimming)
                },
        ) {
            CompositionLocalProvider(LocalReducedMotion provides holdCardStill) {
                CardRoute(onOpenSettings = { showSettings = true }, isCovered = showSettings)
            }
        }
        AnimatedVisibility(
            visible = showSettings,
            enter = slideInHorizontally(slideSpec) { settingsShiftPx } + fadeIn(fadeSpec),
            exit = slideOutHorizontally(slideSpec) { settingsShiftPx } + fadeOut(fadeSpec),
        ) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val progress = backPreviewProgress.value
                    val scale = 1f - PREVIEW_SHRINK * progress
                    scaleX = scale
                    scaleY = scale
                    // The screen leans away from the edge the gesture started at.
                    translationX = (if (isSwipeFromRight) -1 else 1) * PREVIEW_SHIFT.toPx() * progress
                    shape = RoundedCornerShape(PREVIEW_CORNER * progress)
                    clip = progress > 0f
                },
            ) {
                SettingsRoute(onBack = { showSettings = false })
            }
        }
    }
}

private val SETTINGS_SHIFT = 30.dp

/** Material's back preview: the screen shrinks to 90%, moves a little and takes the extra-large corner. */
private const val PREVIEW_SHRINK = 0.1f
private val PREVIEW_SHIFT = 24.dp
private val PREVIEW_CORNER = 28.dp
private const val PREVIEW_SCRIM = 0.32f
