package st.misa.menzomat.card.presentation.card.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.StudyLevel
import st.misa.menzomat.card.presentation.card.CardChoices
import st.misa.menzomat.card.presentation.card.displayName
import st.misa.menzomat.history.presentation.StudentMenu
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.card_choices_show
import st.misa.menzomat.shared.resources.faculty_bg_arh
import st.misa.menzomat.shared.resources.faculty_bg_bio
import st.misa.menzomat.shared.resources.faculty_bg_ekof
import st.misa.menzomat.shared.resources.faculty_bg_etf
import st.misa.menzomat.shared.resources.faculty_bg_farm
import st.misa.menzomat.shared.resources.faculty_bg_fb
import st.misa.menzomat.shared.resources.faculty_bg_fon
import st.misa.menzomat.shared.resources.faculty_bg_grf
import st.misa.menzomat.shared.resources.faculty_bg_mas
import st.misa.menzomat.shared.resources.faculty_bg_matf
import st.misa.menzomat.shared.resources.faculty_bg_mf
import st.misa.menzomat.shared.resources.faculty_bg_polj
import st.misa.menzomat.shared.resources.faculty_bg_sf
import st.misa.menzomat.shared.resources.faculty_bg_stom
import st.misa.menzomat.shared.resources.faculty_bg_sum
import st.misa.menzomat.shared.resources.faculty_bg_tmf
import st.misa.menzomat.shared.resources.faculty_bg_viser
import st.misa.menzomat.shared.resources.faculty_ns_auns
import st.misa.menzomat.shared.resources.faculty_ns_ef
import st.misa.menzomat.shared.resources.faculty_ns_ff
import st.misa.menzomat.shared.resources.faculty_ns_fsfv
import st.misa.menzomat.shared.resources.faculty_ns_ftn
import st.misa.menzomat.shared.resources.faculty_ns_mf
import st.misa.menzomat.shared.resources.faculty_ns_pf
import st.misa.menzomat.shared.resources.faculty_ns_pmf
import st.misa.menzomat.shared.resources.faculty_ns_polj
import st.misa.menzomat.shared.resources.faculty_ns_tf
import st.misa.menzomat.shared.resources.faculty_ns_vts
import st.misa.menzomat.shared.resources.faculty_number
import st.misa.menzomat.shared.resources.holder_unknown
import st.misa.menzomat.shared.resources.study_year
import st.misa.menzomat.shared.resources.study_year_master
import st.misa.menzomat.ui.components.ExpandChevron
import st.misa.menzomat.ui.theme.spacing

/** The name of a faculty the app knows, in the user's language. Any other faculty shows as "Faculty N". */
internal fun knownFacultyName(key: String): StringResource? = when (key) {
    "ns-ftn" -> Res.string.faculty_ns_ftn
    "ns-ff" -> Res.string.faculty_ns_ff
    "ns-mf" -> Res.string.faculty_ns_mf
    "ns-pmf" -> Res.string.faculty_ns_pmf
    "ns-pf" -> Res.string.faculty_ns_pf
    "ns-polj" -> Res.string.faculty_ns_polj
    "ns-tf" -> Res.string.faculty_ns_tf
    "ns-auns" -> Res.string.faculty_ns_auns
    "ns-ef" -> Res.string.faculty_ns_ef
    "ns-vts" -> Res.string.faculty_ns_vts
    "ns-fsfv" -> Res.string.faculty_ns_fsfv
    "bg-arh" -> Res.string.faculty_bg_arh
    "bg-grf" -> Res.string.faculty_bg_grf
    "bg-ekof" -> Res.string.faculty_bg_ekof
    "bg-etf" -> Res.string.faculty_bg_etf
    "bg-mas" -> Res.string.faculty_bg_mas
    "bg-mf" -> Res.string.faculty_bg_mf
    "bg-polj" -> Res.string.faculty_bg_polj
    "bg-sf" -> Res.string.faculty_bg_sf
    "bg-stom" -> Res.string.faculty_bg_stom
    "bg-tmf" -> Res.string.faculty_bg_tmf
    "bg-fb" -> Res.string.faculty_bg_fb
    "bg-fon" -> Res.string.faculty_bg_fon
    "bg-farm" -> Res.string.faculty_bg_farm
    "bg-sum" -> Res.string.faculty_bg_sum
    "bg-matf" -> Res.string.faculty_bg_matf
    "bg-viser" -> Res.string.faculty_bg_viser
    "bg-bio" -> Res.string.faculty_bg_bio
    else -> null
}

/** With another saved card to go to, the whole header is a button that opens a menu of them. */
@Composable
internal fun HolderHeader(card: StudentCard, choices: CardChoices, onOpenCard: (Long) -> Unit) {
    // Set in from the cards, as the top bar's title is, so the page's text starts on one line.
    val inset = Modifier.padding(horizontal = MaterialTheme.spacing.small)
    if (choices.options.isEmpty()) {
        Column(inset) { HolderLines(card) }
        return
    }
    var menuOpen by remember { mutableStateOf(false) }
    Column {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.DropdownList, onClickLabel = stringResource(Res.string.card_choices_show)) { menuOpen = true }
                .then(inset),
        ) {
            HolderLines(card) { ExpandChevron(menuOpen) }
        }
        StudentMenu(
            expanded = menuOpen,
            options = choices.options,
            selectedId = choices.shownId,
            onSelect = {
                menuOpen = false
                onOpenCard(it)
            },
            onDismiss = { menuOpen = false },
        )
    }
}

@Composable
private fun HolderLines(card: StudentCard, nameEnd: (@Composable () -> Unit)? = null) {
    val name = displayName(card.holder?.firstName, card.holder?.lastName) ?: stringResource(Res.string.holder_unknown)
    val institution = card.institution
    val faculty = institution?.faculty?.let { facultyName(it) }
    val studies = listOfNotNull(
        institution?.studyYear?.let {
            val words = if (institution.studyLevel == StudyLevel.Master) Res.string.study_year_master else Res.string.study_year
            stringResource(words, it)
        },
        institution?.studentId,
    ).joinToString(" · ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
        Text(
            name,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        )
        nameEnd?.invoke()
    }
    if (faculty != null) Text(faculty, style = MaterialTheme.typography.titleMedium)
    if (studies.isNotBlank()) Text(studies, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun facultyName(faculty: Faculty): String =
    faculty.key?.let(::knownFacultyName)?.let { stringResource(it) } ?: stringResource(Res.string.faculty_number, faculty.id)
