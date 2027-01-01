package st.misa.menzomat.card.domain.model

enum class ThemeMode { System, Light, Dark }

data class AppSettings(
    val selection: ProfileSelection = ProfileSelection.Auto,
    val themeMode: ThemeMode = ThemeMode.System,
    /** Off by default so the ISIC brand colors are used. */
    val useDynamicColor: Boolean = false,
    /** Whether the scans of saved cards are kept, to count their meals. */
    val isHistoryOn: Boolean = false,
    /** "Scan your card after every meal" still has to be read. */
    val isHistoryReminderDue: Boolean = false,
)
