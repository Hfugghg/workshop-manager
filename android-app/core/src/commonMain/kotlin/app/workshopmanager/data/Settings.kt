package app.workshopmanager.data

data class Settings(
    val proxy: String,
    val hideMature: Boolean,
    val dynamicColor: Boolean,
    val appId: Int,
    val appName: String,
    val noticeAccepted: Boolean,
    val wifiOnly: Boolean,
    /** Shows still pictures where an animated one would cost more traffic. */
    val dataSaver: Boolean = false,
    /** Chunks fetched from Steam's content servers at once. */
    val downloadThreads: Int = 8,
    /** Steam cell ID whose content servers to download from, 0 to let Steam choose. */
    val downloadCell: Int = 0,
    /** Tags the user never wants to see while browsing, per game. */
    val blockedTags: Map<Int, Set<String>> = emptyMap(),
    /** UI language tag, empty to follow the system (see AppLanguage). */
    val language: String = "",
    /** Checks GitHub Releases in the background and prompts when a newer version exists. */
    val autoUpdateCheck: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.System,
)

enum class ThemeMode(val preferenceValue: String) {
    System("system"),
    Light("light"),
    Dark("dark");

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }
}
