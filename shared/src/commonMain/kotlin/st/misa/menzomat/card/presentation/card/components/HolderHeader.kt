package st.misa.menzomat.card.presentation.card.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.StudyLevel
import st.misa.menzomat.card.presentation.card.CardChoices
import st.misa.menzomat.card.presentation.card.displayName
import st.misa.menzomat.history.presentation.StudentHeader
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.card_choices_show
import st.misa.menzomat.shared.resources.faculty_bg_arh
import st.misa.menzomat.shared.resources.faculty_bg_bio
import st.misa.menzomat.shared.resources.faculty_bg_ekof
import st.misa.menzomat.shared.resources.faculty_bg_etf
import st.misa.menzomat.shared.resources.faculty_bg_farm
import st.misa.menzomat.shared.resources.faculty_bg_fb
import st.misa.menzomat.shared.resources.faculty_bg_fiz
import st.misa.menzomat.shared.resources.faculty_bg_fmu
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
import st.misa.menzomat.shared.resources.faculty_bg_uf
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
import st.misa.menzomat.shared.resources.study_year
import st.misa.menzomat.shared.resources.study_year_postgraduate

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
    "bg-fmu" -> Res.string.faculty_bg_fmu
    "bg-sum" -> Res.string.faculty_bg_sum
    "bg-uf" -> Res.string.faculty_bg_uf
    "bg-fiz" -> Res.string.faculty_bg_fiz
    "bg-matf" -> Res.string.faculty_bg_matf
    "bg-viser" -> Res.string.faculty_bg_viser
    "bg-bio" -> Res.string.faculty_bg_bio
    else -> null
}

/** Whose card it is, with a menu of the saved cards when there is another one to go to. */
@Composable
internal fun HolderHeader(card: StudentCard, choices: CardChoices, onOpenCard: (Long) -> Unit) {
    val institution = card.institution
    val faculty = institution?.faculty?.let { facultyName(it) }
    val studies = listOfNotNull(
        institution?.studyYear?.let {
            val words = if (institution.studyLevel == StudyLevel.Postgraduate) Res.string.study_year_postgraduate else Res.string.study_year
            stringResource(words, it)
        },
        institution?.studentId,
    ).joinToString(" · ")
    StudentHeader(
        name = displayName(card.holder?.firstName, card.holder?.lastName),
        lines = listOfNotNull(faculty, studies.ifBlank { null }),
        options = choices.options,
        selectedId = choices.shownId,
        onSelect = onOpenCard,
        openLabel = stringResource(Res.string.card_choices_show),
    )
}

@Composable
internal fun facultyName(faculty: Faculty): String =
    faculty.key?.let(::knownFacultyName)?.let { stringResource(it) } ?: stringResource(Res.string.faculty_number, faculty.id)
