package app.workshopmanager.data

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
