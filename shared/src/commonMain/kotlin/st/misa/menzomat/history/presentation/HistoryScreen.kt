package st.misa.menzomat.history.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.presentation.card.components.NfcDisabledCard
import st.misa.menzomat.card.presentation.card.components.NfcUnavailableCard
import st.misa.menzomat.card.presentation.card.components.facultyName
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.UndatedLine
import st.misa.menzomat.history.domain.meals.YearSummary
import st.misa.menzomat.history.presentation.components.DaySheet
import st.misa.menzomat.history.presentation.components.ModeSwitch
import st.misa.menzomat.history.presentation.components.MonthCalendar
import st.misa.menzomat.history.presentation.components.PeriodBar
import st.misa.menzomat.history.presentation.components.PeriodCard
import st.misa.menzomat.history.presentation.components.StreakCard
import st.misa.menzomat.history.presentation.components.StreakHalf
import st.misa.menzomat.history.presentation.components.get
import st.misa.menzomat.history.presentation.components.overlapping
import st.misa.menzomat.history.presentation.components.rememberUnlessLeft
import st.misa.menzomat.history.presentation.components.streakName
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.action_settings
import st.misa.menzomat.shared.resources.card_save
import st.misa.menzomat.shared.resources.card_save_confirm
import st.misa.menzomat.shared.resources.delete_data_cancel
import st.misa.menzomat.shared.resources.delete_data_confirm
import st.misa.menzomat.shared.resources.history_about
import st.misa.menzomat.shared.resources.history_delete
import st.misa.menzomat.shared.resources.history_delete_title
import st.misa.menzomat.shared.resources.history_off
import st.misa.menzomat.shared.resources.history_privacy
import st.misa.menzomat.shared.resources.history_save_name
import st.misa.menzomat.shared.resources.history_title
import st.misa.menzomat.shared.resources.history_turn_on
import st.misa.menzomat.shared.resources.holder_unknown
import st.misa.menzomat.shared.resources.nav_history
import st.misa.menzomat.shared.resources.prompt_title
import st.misa.menzomat.ui.components.ConfirmDialog
import st.misa.menzomat.ui.components.FollowScroll
import st.misa.menzomat.ui.components.IconBadge
import st.misa.menzomat.ui.components.Notice
import st.misa.menzomat.ui.components.NoticeTextAction
import st.misa.menzomat.ui.components.NoticeTone
import st.misa.menzomat.ui.components.swipesTurn
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.MeasuredPage
import st.misa.menzomat.ui.theme.ScreenInsets
import st.misa.menzomat.ui.theme.centeredContentInset
import st.misa.menzomat.ui.theme.contentMaxWidth
import st.misa.menzomat.ui.theme.screenMargin
import st.misa.menzomat.ui.theme.spacing
import st.misa.menzomat.ui.theme.titleStartingAt
import st.misa.menzomat.ui.theme.withoutBottom
import kotlin.time.Duration.Companion.milliseconds

/**
 * The month and the year are two pages under the student, or beside them on a wide page. [isArriving] says that a swipe is still bringing the screen in:
 * it then opens on the month whichever was left, and takes that for the user's choice only once it has arrived.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    actions: HistoryActions,
    today: LocalDate,
    isReading: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isArriving: () -> Boolean = { false },
    nfcStatus: NfcStatus = NfcStatus.Ready,
    onOpenNfcSettings: () -> Unit = {},
) {
    // The student the question is about, so a scan that selects another one does not change what gets deleted.
    var studentToDelete by rememberUnlessLeft<Long?>(null)
    // Its name too, so the question stays while the state loads anew and has no students.
    var nameToDelete by rememberUnlessLeft<String?>(null)
    // With what was picked, so that stays too.
    var undatedQuestion by rememberUnlessLeft(null, UndatedQuestion.Saver)
    // Above the student and the periods, which both show it.
    var shownStreak by rememberUnlessLeft(null, ShownStreak.Saver)
    var openDay by rememberUnlessLeft(null, OpenDay.Saver)
    val studentId = state.selected?.id
    val streakHalf = shownStreak?.takeIf { it.studentId == studentId }?.half?.takeIf { state.streak?.get(it) != null }
    if (state.isLoaded && shownStreak != null && streakHalf == null) {
        // Another student is shown now or the streak has ended, and the next one must not be shown unasked.
        LaunchedEffect(Unit) { shownStreak = null }
    }
    // Above the content, which is gone for that moment, so the page does not jump to the top.
    val scrollState = rememberScrollState()
    val margin = screenMargin()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    scrollBehavior.state.FollowScroll(scrollState)
    val hasPeriods = state.period != null
    val pages = rememberPeriodPages(hasPeriods, state.mode, isArriving, actions::onSelectMode)
    val openMonth = rememberMonthOpener(state, actions, pages)

    // Measured, so the title lines up with the centered body at the width the page really has.
    MeasuredPage(modifier) { pageWidth ->
        val titleInset = centeredContentInset(pageWidth)
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection).swipesTurn(pages, enabled = hasPeriods),
            contentWindowInsets = ScreenInsets.scaffold,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(Res.string.nav_history),
                            Modifier.titleStartingAt(titleInset + margin + MaterialTheme.spacing.small).semantics { heading() },
                        )
                    },
                    windowInsets = ScreenInsets.topBar,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        state.selected?.let { student ->
                            IconButton(
                                onClick = {
                                    // A note still being written is saved now, and not after the history is deleted.
                                    openDay = null
                                    studentToDelete = student.id
                                    nameToDelete = student.name
                                },
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = stringResource(Res.string.history_delete))
                            }
                        }
                        IconButton(onClick = onOpenSettings, shapes = IconButtonDefaults.shapes()) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(Res.string.action_settings))
                        }
                    },
                )
            },
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().padding(innerPadding.withoutBottom()),
                contentAlignment = Alignment.TopCenter,
            ) {
                val pageHeight = maxHeight
                if (state.isLoaded) {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(scrollState),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            modifier = Modifier.contentMaxWidth().fillMaxWidth().heightIn(min = pageHeight).padding(
                                start = margin,
                                top = MaterialTheme.spacing.medium,
                                end = margin,
                                bottom = MaterialTheme.spacing.medium + innerPadding.calculateBottomPadding(),
                            ),
                            // What stands in for a history is in the middle of the page.
                            verticalArrangement = Arrangement.spacedBy(
                                MaterialTheme.spacing.medium,
                                if (hasPeriods) Alignment.Top else Alignment.CenterVertically,
                            ),
                        ) {
                            Body(
                                state, actions, today, pages, hasRoomBesideAPeriod(pageWidth), nfcStatus, onOpenNfcSettings,
                                streakHalf = streakHalf,
                                onShowStreak = { half -> shownStreak = if (studentId != null && half != null) ShownStreak(studentId, half) else null },
                                onOpenMonth = openMonth,
                                onAsk = { line -> if (studentId != null) undatedQuestion = UndatedQuestion(studentId, line.days) },
                            ) { month ->
                                val highlight = streakHalf?.let { state.streak?.get(it) }
                                MonthCalendar(
                                    month,
                                    today,
                                    openDay = openDay?.takeIf { it.studentId == studentId }?.date,
                                    highlight = highlight?.days,
                                    names = StreakHalf.entries.filter { highlight != null && state.streak?.get(it) == highlight }.map { streakName(it) },
                                    onOpenDay = { date -> if (studentId != null) openDay = OpenDay(studentId, date) },
                                )
                            }
                        }
                    }
                    // Over the page, so it neither scrolls away nor moves what is under it.
                    if (isReading) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }
    }

    openDay?.let { open ->
        key(open.studentId) {
            OpenDaySheet(open, state, today, actions, openMonth, onStep = { openDay = open.copy(date = it) }, onDismiss = { openDay = null })
        }
    }

    studentToDelete?.takeIf { id -> !state.isLoaded || state.students.any { it.id == id } }?.let { id ->
        ConfirmDialog(
            icon = Icons.Rounded.Delete,
            title = stringResource(Res.string.history_delete_title, nameToDelete ?: stringResource(Res.string.holder_unknown)),
            confirmText = stringResource(Res.string.delete_data_confirm),
            dismissText = stringResource(Res.string.delete_data_cancel),
            onConfirm = {
                studentToDelete = null
                actions.onDeleteStudent(id)
            },
            onDismiss = { studentToDelete = null },
            destructive = true,
        )
    }

    undatedQuestion?.let { question ->
        val month = (state.monthPeriod?.summary as? MonthSummary)?.takeIf { studentId == question.studentId }
        val line = month?.let(question::lineIn)
        if (line != null) {
            val left = question.leftOf(line)
            UndatedDialog(
                line = line,
                left = left,
                onChange = { undatedQuestion = question.picking(line, it) },
                onSave = {
                    undatedQuestion = null
                    actions.onAnswerUndated(question.studentId, line, left)
                },
                onDismiss = { undatedQuestion = null },
            )
        } else if (state.isLoaded) {
            // Another student or month is shown now, or the line is gone, and the question must not be back with this one.
            LaunchedEffect(Unit) { undatedQuestion = null }
        }
    }
}

/** The streak shown in the calendar, and whose it is. */
private data class ShownStreak(val studentId: Long, val half: StreakHalf) {
    companion object {
        val Saver: Saver<ShownStreak?, Any> = listSaver(
            save = { shown -> shown?.run { listOf(studentId, half.name) }.orEmpty() },
            restore = { (studentId, half) -> ShownStreak(studentId as Long, StreakHalf.valueOf(half as String)) },
        )
    }
}

/** The tapped day, and whose it is. */
private data class OpenDay(val studentId: Long, val date: LocalDate) {
    companion object {
        val Saver: Saver<OpenDay?, Any> = listSaver(
            save = { open -> open?.run { listOf(studentId, date.toString()) }.orEmpty() },
            restore = { (studentId, date) -> OpenDay(studentId as Long, LocalDate.parse(date as String)) },
        )
    }
}

/** The sheet of the [open] day. The month shown follows it, and until that month is there, the day from before stays. */
@Composable
private fun OpenDaySheet(
    open: OpenDay,
    state: HistoryUiState,
    today: LocalDate,
    actions: HistoryActions,
    onOpenMonth: (YearMonth) -> Unit,
    onStep: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    if (state.isLoaded && state.selected?.id != open.studentId) {
        // Another student is shown now, and the day must not be back with this one.
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val month = state.monthPeriod?.summary as? MonthSummary
    var last by remember { mutableStateOf<CalendarDay?>(null) }
    val day = month?.days?.firstOrNull { it.date == open.date } ?: last
    SideEffect { last = day }
    val openMonth = open.date.yearMonth
    if (month != null && month.month != openMonth) {
        // After a step over its end, and after a scan, which goes back to the current month.
        LaunchedEffect(month.month, openMonth) { onOpenMonth(openMonth) }
    }
    if (day != null) {
        DaySheet(
            day = day,
            canGoEarlier = open.date.day > 1 || state.monthPeriod?.canGoEarlier == true,
            canGoLater = open.date < today,
            onStep = { onStep(open.date.plus(it, DateTimeUnit.DAY)) },
            onSetMeals = { meal, count -> actions.onSetMeals(open.studentId, day, meal, count) },
            onNote = { meal, text -> actions.onNote(open.studentId, day.date, meal, text) },
            onDismiss = onDismiss,
        )
    }
}

/**
 * One page for each [PeriodMode], which are what the screen goes by: what they came to rest on is reported to
 * [onSelectMode], and [mode] only says where they start.
 */
@Composable
private fun rememberPeriodPages(
    hasPeriods: Boolean,
    mode: PeriodMode,
    isArriving: () -> Boolean,
    onSelectMode: (PeriodMode) -> Unit,
): PagerState {
    // Only the first time: when the page loads anew, it is where the user left it.
    var isMonthDue by remember { mutableStateOf(isArriving()) }
    val pages = remember(hasPeriods) {
        PagerState(if (isMonthDue) PeriodMode.Month.ordinal else mode.ordinal) { PeriodMode.entries.size }
    }
    val report by rememberUpdatedState(onSelectMode)
    val hasArrived by rememberUpdatedState { !isArriving() }
    if (hasPeriods) {
        LaunchedEffect(pages) {
            // A swipe that is let go too early never arrives, and must not change what was left.
            snapshotFlow { hasArrived() }.first { it }
            isMonthDue = false
            var reported = mode
            snapshotFlow { PeriodMode.entries[pages.settledPage] }.collect {
                if (it != reported) report(it)
                reported = it
            }
        }
    }
    return pages
}

private val MONTH_TIMEOUT = 300.milliseconds

/** What a period has on a narrow phone. With less, its days and months would be too small. */
private val NARROWEST_PERIOD = 328.dp

/** Room for the student and the period next to each other. It takes a wider page than the cards of the Card tab. */
@Composable
private fun hasRoomBesideAPeriod(pageWidth: Dp): Boolean =
    pageWidth - screenMargin() * 2 - MaterialTheme.spacing.medium >= NARROWEST_PERIOD * 2

@Composable
private fun Body(
    state: HistoryUiState,
    actions: HistoryActions,
    today: LocalDate,
    pages: PagerState,
    isWide: Boolean,
    nfcStatus: NfcStatus,
    onOpenNfcSettings: () -> Unit,
    streakHalf: StreakHalf?,
    onShowStreak: (StreakHalf?) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
    onAsk: (UndatedLine) -> Unit,
    calendar: @Composable (MonthSummary) -> Unit,
) {
    val selected = state.selected
    if (selected == null || state.period == null) {
        NoHistory(state, actions, nfcStatus, onOpenNfcSettings)
        return
    }
    val unsaved = state.unsavedCard
    if (!state.isOn) {
        Notice(
            text = stringResource(Res.string.history_off),
            icon = Icons.Rounded.History,
            tone = NoticeTone.Neutral,
            action = { NoticeTextAction(stringResource(Res.string.history_turn_on), actions::onTurnOn) },
        )
    } else if (unsaved != null) {
        Notice(
            text = stringResource(Res.string.history_save_name, unsaved.name ?: stringResource(Res.string.holder_unknown)),
            icon = Icons.Rounded.History,
            tone = NoticeTone.Neutral,
            action = { NoticeTextAction(stringResource(Res.string.card_save_confirm), onClick = { actions.onSaveCard(unsaved.uid) }) },
        )
    }
    val showStreak = { half: StreakHalf? ->
        onShowStreak(half)
        half?.let { state.streak?.get(it) }?.let { onOpenMonth(it.days.endInclusive.yearMonth) }
        Unit
    }
    if (isWide) {
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                Student(state, selected, actions, today, pages, streakHalf, showStreak)
            }
            // Slides out in the gap, not over the student.
            Periods(state, selected.id, actions, pages, sides = MaterialTheme.spacing.medium, onOpenMonth, onAsk, calendar, Modifier.weight(1f))
        }
    } else {
        Student(state, selected, actions, today, pages, streakHalf, showStreak)
        // As wide as the page, so a period slides out at its edge and not at the margin.
        Periods(state, selected.id, actions, pages, sides = screenMargin(), onOpenMonth, onAsk, calendar)
    }
}

/** Opens a month on its page, also from the year. */
@Composable
private fun rememberMonthOpener(state: HistoryUiState, actions: HistoryActions, pages: PagerState): (YearMonth) -> Unit {
    var monthToOpen by remember { mutableStateOf<YearMonth?>(null) }
    val monthAtHand by rememberUpdatedState((state.monthPeriod?.summary as? MonthSummary)?.month)
    LaunchedEffect(monthToOpen) {
        val month = monthToOpen ?: return@LaunchedEffect
        // The state comes a moment after the tap, and the page would show the month from before until then. A month
        // the phone's clock puts in the future never comes: the current one is shown for it.
        withTimeoutOrNull(MONTH_TIMEOUT) { snapshotFlow { monthAtHand }.first { it == month } }
        pages.requestScrollToPage(PeriodMode.Month.ordinal)
        monthToOpen = null
    }
    return {
        actions.onOpenMonth(it)
        monthToOpen = it
    }
}

/** What stays while the periods are turned: who it is, their streak, and the switch between month and year. */
@Composable
private fun Student(
    state: HistoryUiState,
    selected: StudentOption,
    actions: HistoryActions,
    today: LocalDate,
    pages: PagerState,
    streakHalf: StreakHalf?,
    onShowStreak: (StreakHalf?) -> Unit,
) {
    StudentHeader(
        name = selected.name,
        lines = listOfNotNull(selected.faculty?.let { facultyName(it) }, selected.details()),
        options = state.students.takeIf { it.size > 1 }.orEmpty(),
        selectedId = selected.id,
        onSelect = actions::onSelectStudent,
    )
    // The student's, not the period's: never under the periods, whose heights differ, so it stays where it is.
    state.streak?.let { StreakCard(it, today, streakHalf, onShowStreak) }
    ModeSwitch(
        isYear = pages.currentPage == PeriodMode.Year.ordinal,
        onSelectYear = { pages.requestScrollToPage((if (it) PeriodMode.Year else PeriodMode.Month).ordinal) },
    )
}

/** The month and the year, one of them at a time. They slide out over [sides], the free space next to them. */
@Composable
private fun Periods(
    state: HistoryUiState,
    studentId: Long,
    actions: HistoryActions,
    pages: PagerState,
    sides: Dp,
    onOpenMonth: (YearMonth) -> Unit,
    onAsk: (UndatedLine) -> Unit,
    calendar: @Composable (MonthSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(
        state = pages,
        modifier = modifier.overlapping(sides = sides),
        verticalAlignment = Alignment.Top,
        // The whole screen turns them, not only this part.
        userScrollEnabled = false,
    ) { page ->
        state.periodIn(PeriodMode.entries[page])?.let { period ->
            Period(
                period,
                studentId,
                actions,
                onAsk = onAsk,
                onOpenMonth = onOpenMonth,
                calendar = calendar,
                // Not the pager's own padding, with which it keeps the page before the last one at hand, out of sight.
                modifier = Modifier.padding(horizontal = sides),
            )
        }
    }
}

@Composable
private fun Period(
    period: ShownPeriod,
    studentId: Long,
    actions: HistoryActions,
    onAsk: (UndatedLine) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
    calendar: @Composable (MonthSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = period.summary
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
        PeriodBar(
            label = when (summary) {
                is MonthSummary -> LocalPlatformServices.current.dateFormatter.monthAndYear(summary.month)
                is YearSummary -> summary.year.toString()
            },
            hasEarlier = period.canGoEarlier,
            hasLater = period.canGoLater,
            onEarlier = actions::onEarlier,
            onLater = actions::onLater,
        )
        if (summary is MonthSummary && summary.asked != null) {
            MonthStartNotice(
                summary.asked,
                onEnter = { onAsk(summary.asked) },
                onDismiss = { actions.onCloseQuestion(studentId, summary.month) },
            )
        }
        PeriodCard(summary, period.hasMealsEver, calendar, onOpenMonth = onOpenMonth, onAsk = onAsk)
    }
}

/** What stands in for a history there is none of yet: how to start one. */
@Composable
private fun NoHistory(state: HistoryUiState, actions: HistoryActions, nfcStatus: NfcStatus, onOpenNfcSettings: () -> Unit) {
    val spacing = MaterialTheme.spacing
    val card = state.unsavedCard
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            !state.isOn -> {
                Badge(Icons.Rounded.History)
                Title(stringResource(Res.string.history_title))
                Line(stringResource(Res.string.history_about))
                Line(stringResource(Res.string.history_privacy))
                Button(onClick = actions::onTurnOn, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.history_turn_on)) }
            }
            card != null -> {
                Badge(Icons.Rounded.History)
                Title(card.name ?: stringResource(Res.string.holder_unknown))
                Button(onClick = { actions.onSaveCard(card.uid) }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.card_save)) }
            }
            // As on the card screen, where a card cannot be tapped either.
            nfcStatus == NfcStatus.Disabled -> NfcDisabledCard(hasCard = false, onTurnOn = onOpenNfcSettings)
            nfcStatus == NfcStatus.Unavailable -> NfcUnavailableCard(hasCard = false)
            else -> {
                Badge(Icons.Rounded.Nfc)
                Title(stringResource(Res.string.prompt_title))
            }
        }
    }
}

@Composable
private fun Badge(icon: ImageVector) {
    IconBadge(
        icon,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        size = 88.dp,
        glyphSize = 44.dp,
    )
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
}

@Composable
private fun Line(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
