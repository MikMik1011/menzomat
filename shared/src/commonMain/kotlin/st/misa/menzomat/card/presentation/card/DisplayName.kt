package st.misa.menzomat.card.presentation.card

/**
 * The holder's name as people write it. Cards store it in capitals ("ANA ANIĆ"), which shouts as the largest text
 * on the screen, so a name with no lowercase letter is shown in title case: every part starts with a capital, after
 * a space, a hyphen or an apostrophe. A name the card already stores in mixed case is left as written, since only
 * its writer knows where its capitals go.
 */
internal fun displayName(name: String): String {
    if (name.any { it.isLowerCase() }) return name
    val lowercaseName = name.lowercase()
    return buildString(lowercaseName.length) {
        lowercaseName.forEachIndexed { index, char ->
            val startsPart = index == 0 || lowercaseName[index - 1] in NAME_PART_SEPARATORS
            append(if (startsPart) char.uppercaseChar() else char)
        }
    }
}

/** The whole name for the screen, or null when the card holds neither part. */
internal fun displayName(firstName: String?, lastName: String?): String? =
    displayName(listOfNotNull(firstName, lastName).joinToString(" ")).ifBlank { null }

private val NAME_PART_SEPARATORS = setOf(' ', '-', '\'', '’')
