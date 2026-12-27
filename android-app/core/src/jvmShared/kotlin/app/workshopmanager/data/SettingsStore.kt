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
            // Stored as "appId:tag".
            blockedTags = prefs.getStringSet("blockedTags")
                .groupBy({ it.substringBefore(':').toInt() }, { it.substringAfter(':') })
                .mapValues { it.value.toSet() },
        )
    )
    val settings = _settings.asStateFlow()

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
                "blockedTags" to
                    new.blockedTags.flatMap { (appId, tags) -> tags.map { "$appId:$it" } }.toSet(),
            )
        )
    }
}
