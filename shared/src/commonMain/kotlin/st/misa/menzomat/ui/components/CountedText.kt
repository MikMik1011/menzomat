package st.misa.menzomat.ui.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.plural_rule

/**
 * [one] or [other], as [count] needs it, with [args] filled in. Not `pluralStringResource`: that goes by the phone's
 * language, also when the text is in another one, and throws for languages it does not know.
 */
@Composable
internal fun countedText(one: StringResource, other: StringResource, count: Int, vararg args: Any): String =
    stringResource(if (takesOne(stringResource(Res.string.plural_rule), count)) one else other, *args)

/** The forms for a few and for many are the same in every Serbian text here. */
internal fun takesOne(pluralRule: String, count: Int): Boolean = when (pluralRule) {
    "sr" -> count % 10 == 1 && count % 100 != 11
    else -> count == 1
}
