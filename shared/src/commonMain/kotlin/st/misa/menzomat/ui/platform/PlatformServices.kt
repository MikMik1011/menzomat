package st.misa.menzomat.ui.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import st.misa.menzomat.ui.theme.ContrastLevel

/** Launches the system share sheet. Returns once the sheet is presented, not when the user finishes with it. */
interface ShareSheet {
    suspend fun shareText(text: String)
}

/** Puts plain text on the system clipboard. */
interface TextClipboard {
    suspend fun copyText(text: String)
}

/** Lets the user choose where to save a text file and what to call it. */
interface FileSaver {
    /**
     * Asks the user where to save [text], offering [suggestedName]; the user may rename it.
     * Returns true once the file is written and false when the user backs out.
     *
     * @throws okio.IOException if the file cannot be written.
     */
    suspend fun saveText(suggestedName: String, text: String): Boolean
}

data class TextAttachment(val fileName: String, val text: String, val mimeType: String)

/** Opens a draft in the user's email app; nothing is sent until the user sends it. Returns false when none could be opened. */
interface BugReporter {
    suspend fun compose(address: String, subject: String, body: String, attachment: TextAttachment?): Boolean
}

/** Takes the user to wherever NFC can be switched on. Platforms without such a switch do nothing. */
interface NfcSettings {
    fun open()
}

/** Opening the app by tapping a card while it is closed. Off until the user turns it on. */
interface CardTapOpening {
    /** False when the platform cannot open an app for a card. */
    val isSupported: Boolean

    /** Asked each time: the user can also forbid it in the system settings. */
    val isEnabled: Boolean

    /** Turning it on may take the user to the system settings, if they forbade it there. */
    fun setEnabled(enabled: Boolean)
}

/**
 * The widgets offered in Settings: the entries of the system's widget picker, with the cells each starts at. The
 * launcher goes by androidApp's `res/xml/widget_*.xml`, so the two must agree (`PinnableWidgetTest` checks).
 */
enum class PinnableWidget(val columns: Int, val rows: Int) {
    NextMeal(1, 1),
    MealsWide(3, 1),
    MealsLarge(3, 2),
    MealsRows(2, 3),
}

/** Puts a widget on the home screen. The system asks the user first, and placed widgets are resized there. */
interface WidgetPinner {
    /** False when the home screen cannot take a widget from an app, or the platform has no such request. */
    val isSupported: Boolean

    /** False when the home screen did not take the request; true says nothing about what the user then answers. */
    fun pin(widget: PinnableWidget): Boolean
}

/** Dates and times the way the app's language and region write them. */
interface DateFormatter {
    /** Hours and minutes, on the 12 or 24 hour clock the phone is set to: "17:55" or "5:55 PM". */
    fun time(time: LocalTime): String

    fun mediumDate(date: LocalDate): String

    /** "Monday, 14 December", without the year. */
    fun weekdayDate(date: LocalDate): String
    fun monthAndYear(month: YearMonth): String

    /** The month abbreviated, with as much of its year as [yearForm] asks for: "Dec 2026", "Dec '26" or "Dec". */
    fun shortMonth(month: YearMonth, yearForm: YearForm): String

    /**
     * The days from [first] to [last]: "14–17 Dec", "30 Nov – 2 Dec". Their years come only [withYear] or with a range
     * over a year's end: "30 Dec 2026 – 2 Jan 2027".
     */
    fun dayRange(first: LocalDate, last: LocalDate, withYear: Boolean = false): String
}

/** How much of the year a short month carries, for the space there is. */
enum class YearForm { Full, TwoDigits, None }

/** Theme inputs that only the platform can answer. */
interface ThemePlatform {
    val supportsDynamicColor: Boolean

    /** The wallpaper-derived scheme. Only called when [supportsDynamicColor] is true. */
    @Composable
    fun dynamicColorScheme(dark: Boolean): ColorScheme

    /** True when the user turned animations off in the system settings. */
    @Composable
    fun prefersReducedMotion(): Boolean

    /** The contrast the user set in the system settings; the brand colors follow it. */
    @Composable
    fun contrastLevel(): ContrastLevel
}

/** What the running app says about itself, for the About section. */
class AppInfo(val versionName: String)

/** What the shared UI needs from the platform, provided once at the root by each app. */
class PlatformServices(
    val shareSheet: ShareSheet,
    val clipboard: TextClipboard,
    val fileSaver: FileSaver,
    val bugReporter: BugReporter,
    val nfcSettings: NfcSettings,
    val cardTapOpening: CardTapOpening,
    val widgetPinner: WidgetPinner,
    val dateFormatter: DateFormatter,
    val theme: ThemePlatform,
    val appInfo: AppInfo,
)

val LocalPlatformServices = staticCompositionLocalOf<PlatformServices> {
    error("PlatformServices not provided; wrap the UI in MenzomatApp or provide LocalPlatformServices")
}

/** For previews and tests: no wallpaper colors, animations on, ISO dates, nothing to open or share. */
object NoPlatformTheme : ThemePlatform {
    override val supportsDynamicColor = false

    @Composable
    override fun dynamicColorScheme(dark: Boolean): ColorScheme = error("no dynamic color")

    @Composable
    override fun prefersReducedMotion(): Boolean = false

    @Composable
    override fun contrastLevel(): ContrastLevel = ContrastLevel.Standard
}
