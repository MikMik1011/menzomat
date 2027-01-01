package st.misa.menzomat.ui.platform

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LabeledIntent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.icu.text.DateFormat
import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Parcelable
import android.provider.Settings
import android.text.format.DateFormat as ClockFormat
import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalTime
import java.io.File
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale
import st.misa.menzomat.ui.theme.ContrastLevel

/**
 * The Android bindings of the shared UI's platform needs. Activity-owned: the share sheet and settings are launched from it.
 *
 * @param cardTapActivity the activity Android opens for a card tapped while the app is closed; it lives in the app.
 * @param widgetReceiver the receiver behind each widget Settings offers; the receivers live in the app.
 */
fun androidPlatformServices(
    activity: ComponentActivity,
    cardTapActivity: Class<out Activity>,
    widgetReceiver: (PinnableWidget) -> Class<out AppWidgetProvider>,
): PlatformServices = PlatformServices(
    shareSheet = AndroidShareSheet(activity),
    clipboard = AndroidTextClipboard(activity),
    fileSaver = AndroidFileSaver(activity),
    bugReporter = AndroidBugReporter(activity),
    nfcSettings = AndroidNfcSettings(activity),
    cardTapOpening = AndroidCardTapOpening(activity, cardTapActivity),
    widgetPinner = AndroidWidgetPinner(activity, widgetReceiver),
    dateFormatter = AndroidDateFormatter(activity),
    theme = AndroidThemePlatform(),
    appInfo = AppInfo(activity.appVersionName()),
)

private fun Activity.appVersionName(): String = runCatching {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0)
    }
    info.versionName
}.getOrNull().orEmpty()

private class AndroidShareSheet(private val activity: Activity) : ShareSheet {
    override suspend fun shareText(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        activity.startActivity(Intent.createChooser(send, null))
    }
}

private class AndroidTextClipboard(private val activity: Activity) : TextClipboard {
    override suspend fun copyText(text: String) {
        val clipboard = activity.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("card", text))
    }
}

/**
 * The email apps are listed by hand: a send intent alone would offer every chat app, and a `mailto:` selector on it
 * makes the system's chooser show just one.
 */
private class AndroidBugReporter(private val activity: Activity) : BugReporter {
    override suspend fun compose(address: String, subject: String, body: String, attachment: TextAttachment?): Boolean {
        val uri = attachment?.let { cacheAndShare(it) ?: return false }
        val mimeType = attachment?.mimeType ?: "text/plain"
        val mail = Intent(Intent.ACTION_SEND)
            .setType(mimeType)
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, body)
        if (attachment != null && uri != null) {
            mail.putExtra(Intent.EXTRA_STREAM, uri)
            mail.clipData = ClipData(ClipDescription(attachment.fileName, arrayOf(attachment.mimeType)), ClipData.Item(uri))
            mail.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val apps = emailApps(mimeType)
        if (apps.isEmpty()) return false
        val intents = apps.map { Intent(mail).setClassName(it.activityInfo.packageName, it.activityInfo.name) }
        val launch = if (intents.size == 1) {
            intents.single()
        } else {
            val others = apps.zip(intents).dropLast(1).map { (app, intent) ->
                LabeledIntent(intent, app.activityInfo.packageName, app.loadLabel(activity.packageManager), app.iconResource)
            }
            Intent.createChooser(intents.last(), null).putExtra(Intent.EXTRA_INITIAL_INTENTS, others.toTypedArray<Parcelable>())
        }
        return try {
            activity.startActivity(launch)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    private fun emailApps(mimeType: String): List<ResolveInfo> {
        val packageManager = activity.packageManager
        val sharing = packageManager.handlersOf(Intent(Intent.ACTION_SEND).setType(mimeType))
            .mapTo(HashSet()) { it.activityInfo.packageName to it.activityInfo.name }
        return packageManager.handlersOf(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")))
            .filter { (it.activityInfo.packageName to it.activityInfo.name) in sharing }
    }

    /** Only the latest report is kept: it holds personal data. */
    private suspend fun cacheAndShare(attachment: TextAttachment): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val folder = File(activity.cacheDir, REPORT_FOLDER).apply { mkdirs() }
            folder.listFiles()?.forEach { it.delete() }
            val file = File(folder, attachment.fileName).apply { writeText(attachment.text) }
            FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
        }.getOrNull()
    }

    private companion object {
        const val REPORT_FOLDER = "reports"
    }
}

private fun PackageManager.handlersOf(intent: Intent): List<ResolveInfo> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        queryIntentActivities(intent, 0)
    }

private class AndroidNfcSettings(private val activity: Activity) : NfcSettings {
    override fun open() {
        runCatching { activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
    }
}

/**
 * The switch is the entry activity itself, disabled in the manifest: while it is off, Android does not know the app
 * wants cards at all. From Android 16 the user can also forbid it in the system's "Launch via NFC" list.
 */
private class AndroidCardTapOpening(private val activity: Activity, cardTapActivity: Class<out Activity>) : CardTapOpening {
    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(activity)
    private val component = ComponentName(activity, cardTapActivity)

    override val isSupported: Boolean get() = adapter != null

    override val isEnabled: Boolean
        get() = activity.packageManager.getComponentEnabledSetting(component) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED &&
            isAllowedBySystem()

    override fun setEnabled(enabled: Boolean) {
        val state = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        activity.packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        if (enabled && !isAllowedBySystem() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            runCatching { activity.startActivity(Intent(NfcAdapter.ACTION_CHANGE_TAG_INTENT_PREFERENCE)) }
        }
    }

    /** True when the phone has no such list, or cannot say. */
    private fun isAllowedBySystem(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA || runCatching { adapter?.isTagIntentAllowed }.getOrNull() ?: true
}

internal class AndroidWidgetPinner(
    private val activity: Activity,
    private val receiver: (PinnableWidget) -> Class<out AppWidgetProvider>,
) : WidgetPinner {
    /** Android has none on a phone without home-screen widgets. */
    private val manager: AppWidgetManager? = AppWidgetManager.getInstance(activity)

    // Asked each time: it is the current launcher that answers, and the user can change it.
    override val isSupported: Boolean get() = manager?.isRequestPinAppWidgetSupported == true

    override fun pin(widget: PinnableWidget): Boolean = try {
        manager?.requestPinAppWidget(ComponentName(activity, receiver(widget)), null, null) == true
    } catch (e: IllegalStateException) {
        // The app has just left the foreground, as when the tap lands while it is being closed.
        false
    }
}

/**
 * The phone's medium date style, except in Serbian: the standard pattern there is "10. 11. 2003." with a
 * space after each dot, while Serbian documents and cards write "10.11.2003.".
 */
internal fun mediumDateFormatter(locale: Locale): DateTimeFormatter =
    if (locale.language == "sr") {
        DateTimeFormatter.ofPattern("d.M.yyyy.", locale)
    } else {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    }

/** "October 2026" in the locale's own words, always starting with a capital: Serbian writes its months in lower case. */
internal fun monthYearText(month: java.time.YearMonth, locale: Locale): String =
    DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(month).replaceFirstChar { it.titlecase(locale) }

/** "Dec 2026", "Dec '26" or "Dec", capitalized for the same reason as [monthYearText]. */
internal fun shortMonthText(month: java.time.YearMonth, locale: Locale, yearForm: YearForm): String {
    val pattern = when (yearForm) {
        YearForm.Full -> "LLL yyyy"
        YearForm.TwoDigits -> "LLL ''yy"
        YearForm.None -> "LLL"
    }
    return DateTimeFormatter.ofPattern(pattern, locale).format(month).replaceFirstChar { it.titlecase(locale) }
}

/** ICU knows how each language shortens a range of days. The days are read as midnights in UTC, and written in it. */
private fun dayRangeText(first: java.time.LocalDate, last: java.time.LocalDate, withYear: Boolean, locale: Locale): String {
    val format = DateIntervalFormat.getInstance(if (withYear) "yMMMd" else "dMMM", locale)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return withoutLeadingZeros(format.format(DateInterval(first.utcMillis(), last.utcMillis())), locale)
}

/** Serbian ranges come out as "06.–26. nov", while the app writes every other Serbian date without the zeros. */
internal fun withoutLeadingZeros(days: String, locale: Locale): String =
    if (locale.language == "sr") days.replace(LEADING_ZERO, "") else days

private val LEADING_ZERO = Regex("""\b0(?=\d)""")

/** ICU knows the order and the punctuation of each language. Capitalized for the same reason as [monthYearText]. */
private fun weekdayDateText(date: java.time.LocalDate, locale: Locale): String {
    val format = DateFormat.getInstanceForSkeleton("EEEEMMMMd", locale)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(date.utcMillis())).replaceFirstChar { it.titlecase(locale) }
}

private fun java.time.LocalDate.utcMillis() = toEpochDay() * MILLIS_PER_DAY

private const val MILLIS_PER_DAY = 86_400_000L

/** Reads the app's locale when created, so create one per screen or widget update. */
internal class AndroidDateFormatter(private val context: Context) : DateFormatter {
    private val locale = Locale.getDefault()
    private val medium = mediumDateFormatter(locale)

    override fun time(time: LocalTime): String {
        val skeleton = if (ClockFormat.is24HourFormat(context)) "Hm" else "hm"
        return DateTimeFormatter.ofPattern(ClockFormat.getBestDateTimePattern(locale, skeleton), locale).format(time.toJavaLocalTime())
    }

    override fun mediumDate(date: LocalDate): String = medium.format(date.toJavaLocalDate())

    override fun weekdayDate(date: LocalDate): String = weekdayDateText(date.toJavaLocalDate(), locale)

    override fun monthAndYear(month: YearMonth): String = monthYearText(month.toJava(), locale)

    override fun shortMonth(month: YearMonth, yearForm: YearForm): String = shortMonthText(month.toJava(), locale, yearForm)

    override fun dayRange(first: LocalDate, last: LocalDate, withYear: Boolean): String =
        dayRangeText(first.toJavaLocalDate(), last.toJavaLocalDate(), withYear, locale)

    private fun YearMonth.toJava() = java.time.YearMonth.of(year, month.ordinal + 1)
}

private class AndroidThemePlatform : ThemePlatform {
    override val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    @Composable
    override fun dynamicColorScheme(dark: Boolean): ColorScheme {
        val context = LocalContext.current
        return if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }

    @Composable
    override fun prefersReducedMotion(): Boolean {
        val context = LocalContext.current
        return remember(context) {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }
    }
    @Composable
    override fun contrastLevel(): ContrastLevel = rememberSystemContrastLevel()
}
