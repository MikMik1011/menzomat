package st.misa.menzomat.history.domain.model

const val NOTE_LENGTH = 200

/** The start of [text] that fits, never ending in half of a surrogate pair. An emoji made of several of them can be cut. */
fun cutToNote(text: String): String {
    val cut = text.take(NOTE_LENGTH)
    return if (cut.lastOrNull()?.isHighSurrogate() == true) cut.dropLast(1) else cut
}

/** [text] without spaces around it, or null when nothing is left. */
fun noteToKeep(text: String): String? = text.trim().ifEmpty { null }
