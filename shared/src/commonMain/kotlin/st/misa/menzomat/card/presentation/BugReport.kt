package st.misa.menzomat.card.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.presentation.card.dumpFileName
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.core.domain.desfire.toJson
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.report_description
import st.misa.menzomat.shared.resources.report_faculty
import st.misa.menzomat.shared.resources.report_subject
import st.misa.menzomat.shared.resources.report_university
import st.misa.menzomat.ui.platform.BugReporter
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.platform.TextAttachment

internal const val BUG_REPORT_ADDRESS = "contact@misa.st"

internal data class BugReportLabels(val university: String, val faculty: String, val description: String)

/** The body of a report. A faculty the app has no name for goes in by number, with brackets for the user to name it in. */
internal fun bugReportForm(labels: BugReportLabels, university: String? = null, facultyId: Int? = null): String {
    val faculty = facultyId?.let { "$it ()" }.orEmpty()
    return "${labels.university}: ${university.orEmpty()}\n${labels.faculty}: $faculty\n${labels.description}:\n"
}

/** The card as read, as the JSON file a report carries. */
internal fun CardDump.toAttachment() = TextAttachment(dumpFileName(this), toJson(), "application/json")

/** Opens the same email draft from every screen that can report a bug. */
internal class BugReportDraft(
    private val reporter: BugReporter,
    private val subject: String,
    private val labels: BugReportLabels,
) {
    /** Returns false when no email app could be opened. */
    suspend fun open(attachment: TextAttachment?, university: String? = null, facultyId: Int? = null): Boolean =
        reporter.compose(BUG_REPORT_ADDRESS, subject, bugReportForm(labels, university, facultyId), attachment)
}

@Composable
internal fun rememberBugReportDraft(): BugReportDraft {
    val platform = LocalPlatformServices.current
    val subject = stringResource(Res.string.report_subject, platform.appInfo.versionName)
    val labels = BugReportLabels(
        university = stringResource(Res.string.report_university),
        faculty = stringResource(Res.string.report_faculty),
        description = stringResource(Res.string.report_description),
    )
    return remember(platform, subject, labels) { BugReportDraft(platform.bugReporter, subject, labels) }
}
