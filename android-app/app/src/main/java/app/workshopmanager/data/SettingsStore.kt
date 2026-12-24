package app.workshopmanager.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Settings(
    val proxy: String,
    val hideMature: Boolean,
    val dynamicColor: Boolean,
    val appId: Int,
    val appName: String,
    val noticeAccepted: Boolean,
    val wifiOnly: Boolean,
    /** Tags the user never wants to see while browsing, per game. */
    val blockedTags: Map<Int, Set<String>> = emptyMap(),
)

/** Non-sensitive preferences. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        Settings(
            proxy = prefs.getString("proxy", "").orEmpty(),
            hideMature = prefs.getBoolean("hideMature", true),
            dynamicColor = prefs.getBoolean("dynamicColor", false),
            // 0 means no game has been picked yet.
            appId = prefs.getString("appId", null)?.toIntOrNull() ?: 0,
            appName = prefs.getString("appName", null).orEmpty(),
            noticeAccepted = prefs.getBoolean("noticeAccepted", false),
            wifiOnly = prefs.getBoolean("wifiOnly", false),
            // Stored as "appId:tag".
            blockedTags = prefs.getStringSet("blockedTags", null).orEmpty()
                .groupBy({ it.substringBefore(':').toInt() }, { it.substringAfter(':') })
                .mapValues { it.value.toSet() },
        )
    )
    val settings = _settings.asStateFlow()

    fun update(change: (Settings) -> Settings) {
        val new = change(_settings.value)
        _settings.value = new
        prefs.edit {
            putString("proxy", new.proxy)
            putBoolean("hideMature", new.hideMature)
            putBoolean("dynamicColor", new.dynamicColor)
            putString("appId", new.appId.toString())
            putString("appName", new.appName)
            putBoolean("noticeAccepted", new.noticeAccepted)
            putBoolean("wifiOnly", new.wifiOnly)
            putStringSet(
                "blockedTags",
                new.blockedTags.flatMap { (appId, tags) -> tags.map { "$appId:$it" } }.toSet(),
            )
        }
    }
}
