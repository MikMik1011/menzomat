package st.misa.menzomat.ui.components

/** Lets a line end after a hyphen, as in a double surname, which Android otherwise breaks at any letter. */
internal fun String.breakAfterHyphens(): String = replace("-", "-$ZERO_WIDTH_SPACE")

internal const val ZERO_WIDTH_SPACE = '\u200B'
