package st.misa.menzomat.card.presentation.card

import androidx.compose.runtime.Stable
import st.misa.menzomat.card.domain.model.ProfileSelection

@Stable
interface CardActions {
    fun onSelectProfile(selection: ProfileSelection)
    fun onOpenNfcSettings()
    fun onShareDump()
    fun onCopyDump()
    fun onSaveDump()
    fun onKeepProfile()
    /** Deletes the card the user was asked about, if it is still the one on screen. */
    fun onDeleteData(cardUid: String)
    fun onDismissError()
    fun onReportUnknownFaculty()
    /** Only while the card with [cardUid], the one the question was about, is still on screen. */
    fun onSaveCard(cardUid: String)
    fun onDismissSaveNotice(cardUid: String)
    fun onOpenSavedCard(studentId: Long)
}

/** For previews and tests. */
object NoCardActions : CardActions {
    override fun onSelectProfile(selection: ProfileSelection) = Unit
    override fun onOpenNfcSettings() = Unit
    override fun onShareDump() = Unit
    override fun onCopyDump() = Unit
    override fun onSaveDump() = Unit
    override fun onKeepProfile() = Unit
    override fun onDeleteData(cardUid: String) = Unit
    override fun onDismissError() = Unit
    override fun onReportUnknownFaculty() = Unit
    override fun onSaveCard(cardUid: String) = Unit
    override fun onDismissSaveNotice(cardUid: String) = Unit
    override fun onOpenSavedCard(studentId: Long) = Unit
}
