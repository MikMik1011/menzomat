package st.misa.menzomat.card.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.intl.Locale
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.card.presentation.card.cyrillicName
import st.misa.menzomat.card.presentation.card.isSerbianCyrillic
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.holder_unknown

/** The student's [name] in the app's script, or what stands in for one the card does not say. */
@Composable
internal fun holderName(name: String?): String {
    if (name == null) return stringResource(Res.string.holder_unknown)
    val locale = Locale.current
    return if (isSerbianCyrillic(locale.language, locale.script)) cyrillicName(name) else name
}
