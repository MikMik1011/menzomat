package st.misa.menzomat.card.presentation.card.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.presentation.card.ProfileCandidate
import st.misa.menzomat.card.presentation.profileName
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.profile_auto
import st.misa.menzomat.shared.resources.profile_picker_title
import st.misa.menzomat.ui.components.ChoiceRow
import st.misa.menzomat.ui.components.PickerSheet

/** Picking a profile applies and closes at once. */
@Composable
fun ProfilePicker(
    candidates: List<ProfileCandidate>,
    selection: ProfileSelection,
    onSelect: (ProfileSelection) -> Unit,
    onDismiss: () -> Unit,
) {
    val choose = { choice: ProfileSelection ->
        onSelect(choice)
        onDismiss()
    }
    PickerSheet(stringResource(Res.string.profile_picker_title), onDismiss) {
        ChoiceRow(
            title = stringResource(Res.string.profile_auto),
            selected = selection is ProfileSelection.Auto,
            onClick = { choose(ProfileSelection.Auto) },
        )
        // Best match first; a profile the card does not look like is dimmed rather than explained.
        candidates.forEach { candidate ->
            ChoiceRow(
                title = profileName(candidate.profile.id, candidate.profile.name),
                selected = (selection as? ProfileSelection.Manual)?.profileId == candidate.profile.id,
                onClick = { choose(ProfileSelection.Manual(candidate.profile.id)) },
                dimmed = candidate.score == 0,
            )
        }
    }
}
