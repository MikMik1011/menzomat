package st.misa.menzomat.card.presentation.card

/**
 * The holder's name as people write it. Cards store it in capitals ("ANA ANIĆ"), which shouts as the largest text
 * on the screen, so a name with no lowercase letter is shown in title case: every part starts with a capital, after
 * a space, a hyphen or an apostrophe. A name the card already stores in mixed case is left as written, since only
 * its writer knows where its capitals go.
 */
internal fun displayName(name: String): String {
    if (name.any { it.isLowerCase() }) return name
    val lower = name.lowercase()
    return buildString(lower.length) {
        lower.forEachIndexed { index, char ->
            val startsPart = index == 0 || lower[index - 1] in PART_BREAKS
            append(if (startsPart) char.uppercaseChar() else char)
        }
    }
}

private val PART_BREAKS = setOf(' ', '-', '\'', '’')
