package app.workshopmanager.data

import app.workshopmanager.platform.Preferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Non-sensitive preferences. */
class SettingsStore(private val prefs: Preferences, defaultThreads: Int = 8) {
    private val _settings = MutableStateFlow(
        Settings(
            proxy = prefs.getString("proxy").orEmpty(),
            hideMature = prefs.getBoolean("hideMature", true),
            dynamicColor = prefs.getBoolean("dynamicColor", false),
            // 0 means no game has been picked yet.
            appId = prefs.getString("appId")?.toIntOrNull() ?: 0,
            appName = prefs.getString("appName").orEmpty(),
            noticeAccepted = prefs.getBoolean("noticeAccepted", false),
            wifiOnly = prefs.getBoolean("wifiOnly", false),
            dataSaver = prefs.getBoolean("dataSaver", false),
            downloadThreads = prefs.getString("downloadThreads")?.toIntOrNull()?.coerceIn(1, 32) ?: defaultThreads,
            downloadCell = prefs.getString("downloadCell")?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
            // Stored as "appId:tag". A hand-edited or older entry that does not parse is skipped
            // instead of throwing inside the AppStore constructor, which no UI could recover from.
            blockedTags = prefs.getStringSet("blockedTags").mapNotNull { entry ->
                val appId = entry.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
                val tag = entry.substringAfter(':', "")
                if (tag.isEmpty()) null else appId to tag
            }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() },
            language = prefs.getString("language").orEmpty(),
            autoUpdateCheck = prefs.getBoolean("autoUpdateCheck", true),
            themeMode = prefs.getString("themeMode").let { saved ->
                ThemeMode.entries.firstOrNull { it.preferenceValue == saved } ?: ThemeMode.System
            },
        )
    )
    val settings = _settings.asStateFlow()

    /** The last release the user declined; it is not offered again on every check. */
    // Older builds also saved installer launches as dismissals, so ask once again.
    var ignoredUpdateVersion: String
        get() = prefs.getString("dismissedUpdateVersion").orEmpty()
        set(value) {
            prefs.put(mapOf("dismissedUpdateVersion" to value))
        }

    fun update(change: (Settings) -> Settings) {
        val new = change(_settings.value)
        _settings.value = new
        prefs.put(
            mapOf(
                "proxy" to new.proxy,
                "hideMature" to new.hideMature,
                "dynamicColor" to new.dynamicColor,
                "appId" to new.appId.toString(),
                "appName" to new.appName,
                "noticeAccepted" to new.noticeAccepted,
                "wifiOnly" to new.wifiOnly,
                "dataSaver" to new.dataSaver,
                "downloadThreads" to new.downloadThreads.toString(),
                "downloadCell" to new.downloadCell.toString(),
                "blockedTags" to
                    new.blockedTags.flatMap { (appId, tags) -> tags.map { "$appId:$it" } }.toSet(),
                "language" to new.language,
                "autoUpdateCheck" to new.autoUpdateCheck,
                "themeMode" to new.themeMode.preferenceValue,
            )
        )
    }
}
