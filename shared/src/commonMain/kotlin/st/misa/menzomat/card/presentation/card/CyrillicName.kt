package st.misa.menzomat.card.presentation.card

/**
 * The holder's name in Cyrillic, or as it is when that would be a guess: cards store names in Latin, and a name in Latin
 * is never wrong. So a name stays whole in Latin when any part of it
 * - has a letter Serbian does not, or is spelled as Serbian never is ("Alex", "Anna", "Khalid");
 * - seems to have lost its accents: "ic" at the end may be "ić", "ič" or "ic", and "dj" may be "đ" or two letters.
 *
 * "lj", "nj" and "dž" always become one letter. In a few words they are two ("injekcija"), but no Serbian name was
 * found among them in a dictionary of four million word forms.
 */
internal fun cyrillicName(name: String): String {
    val latin = name.lowercase()
    if (latin.any { it.isLetter() && it.toString() !in CYRILLIC } || NOT_SERBIAN.containsMatchIn(latin)) return name
    return LETTER.replace(name) { match ->
        val cyrillic = CYRILLIC.getValue(match.value.lowercase())
        if (match.value.first().isUpperCase()) cyrillic.uppercase() else cyrillic
    }
}

/** Whether the app's texts are the Cyrillic ones, by the rule their resources follow: Serbian without a script is Cyrillic. */
internal fun isSerbianCyrillic(language: String, script: String): Boolean = language == "sr" && script != "Latn"

private val CYRILLIC = "a b v g d đ e ž z i j k l lj m n nj o p r s t ć u f h c č dž š".split(' ')
    .zip("а б в г д ђ е ж з и ј к л љ м н њ о п р с т ћ у ф х ц ч џ ш".split(' '))
    .toMap()
private val LETTER = Regex("""lj|nj|dž|\p{L}""", RegexOption.IGNORE_CASE)
private val NOT_SERBIAN = Regex("""(\p{L})\1|sh|ch|kh|ph|gh|th|cs|sz|zs|tz|ou|dj|ic(?!\p{L})""")
