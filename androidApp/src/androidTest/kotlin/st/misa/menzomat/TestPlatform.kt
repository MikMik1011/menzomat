package st.misa.menzomat

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import st.misa.menzomat.ui.platform.AppInfo
import st.misa.menzomat.ui.platform.BugReporter
import st.misa.menzomat.ui.platform.CardTapOpening
import st.misa.menzomat.ui.platform.DateFormatter
import st.misa.menzomat.ui.platform.FileSaver
import st.misa.menzomat.ui.platform.NfcSettings
import st.misa.menzomat.ui.platform.NoPlatformTheme
import st.misa.menzomat.ui.platform.PinnableWidget
import st.misa.menzomat.ui.platform.PlatformServices
import st.misa.menzomat.ui.platform.ShareSheet
import st.misa.menzomat.ui.platform.YearForm
import st.misa.menzomat.ui.platform.TextAttachment
import st.misa.menzomat.ui.platform.TextClipboard
import st.misa.menzomat.ui.platform.WidgetPinner

/** Platform services for UI tests: ISO dates, ranges like "1–22 DEC", a fixed version, nothing to share, copy, save, report or open. */
val testPlatform = testPlatform()

/** The same, with the [widgetPinner] or [cardTapOpening] a test looks into. */
fun testPlatform(
    widgetPinner: WidgetPinner = FakeWidgetPinner(),
    cardTapOpening: CardTapOpening = FakeCardTapOpening(),
) = PlatformServices(
    shareSheet = object : ShareSheet { override suspend fun shareText(text: String) = Unit },
    clipboard = object : TextClipboard { override suspend fun copyText(text: String) = Unit },
    fileSaver = object : FileSaver { override suspend fun saveText(suggestedName: String, text: String) = true },
    bugReporter = object : BugReporter {
        override suspend fun compose(address: String, subject: String, body: String, attachment: TextAttachment?) = true
    },
    nfcSettings = object : NfcSettings { override fun open() = Unit },
    cardTapOpening = cardTapOpening,
    widgetPinner = widgetPinner,
    dateFormatter = object : DateFormatter {
        override fun time(time: LocalTime) = time.toString()
        override fun mediumDate(date: LocalDate) = date.toString()
        override fun weekdayDate(date: LocalDate) = "${date.dayOfWeek} $date"
        override fun monthAndYear(month: YearMonth) = month.toString()
        override fun shortMonth(month: YearMonth, yearForm: YearForm) = month.toString()
        override fun dayRange(first: LocalDate, last: LocalDate, withYear: Boolean) =
            (if (first.yearMonth == last.yearMonth) "${first.day}–${last.day} ${last.month.name.take(3)}" else "$first – $last") +
                if (withYear) " ${last.year}" else ""
    },
    theme = NoPlatformTheme,
    appInfo = AppInfo(versionName = "1.2.3"),
)

/** Off until turned on; without [isAllowedBySystem] it stays off, as when the system settings forbid it. */
class FakeCardTapOpening(override val isSupported: Boolean = true, private val isAllowedBySystem: Boolean = true) : CardTapOpening {
    override var isEnabled = false
        private set

    override fun setEnabled(enabled: Boolean) {
        isEnabled = enabled && isAllowedBySystem
    }
}

/** Remembers the widgets it was asked to add; without [takesRequests] the home screen refuses them. */
class FakeWidgetPinner(override val isSupported: Boolean = true, private val takesRequests: Boolean = true) : WidgetPinner {
    val pinned = mutableListOf<PinnableWidget>()

    override fun pin(widget: PinnableWidget): Boolean {
        pinned += widget
        return takesRequests
    }
}
