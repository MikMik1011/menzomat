package st.misa.menzomat.card.presentation

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.profile_bg
import st.misa.menzomat.shared.resources.profile_ns

/** The name of a profile the app words itself, in the user's script. Any other profile shows under the name it gives. */
internal fun knownProfileName(id: String): StringResource? = when (id) {
    "bg" -> Res.string.profile_bg
    "ns" -> Res.string.profile_ns
    else -> null
}

@Composable
internal fun profileName(id: String, fallback: String): String = knownProfileName(id)?.let { stringResource(it) } ?: fallback

/** The same name outside a composition. */
internal suspend fun getProfileName(id: String, fallback: String): String = knownProfileName(id)?.let { getString(it) } ?: fallback
