package app.workshopmanager.workshop

/** A Workshop item as returned by the PublishedFile service. */
data class WorkshopItem(
    val id: Long,
    val appId: Int,
    val title: String,
    val previewUrl: String,
    val description: String = "",
    val fileSize: Long = 0,
    val subscriptions: Int = 0,
    val favorited: Int = 0,
    val views: Int = 0,
    val timeUpdated: Long = 0,
    /** 0..1, Steam's vote score; 0 when unrated. */
    val score: Float = 0f,
    val tags: List<String> = emptyList(),
    val screenshots: List<String> = emptyList(),
    /** False for subscriptions whose item was removed or hidden. */
    val available: Boolean = true,
    /** Only filled for the account's subscriptions. */
    val timeSubscribed: Long = 0,
    /** The author's SteamID; 0 when unknown. */
    val creator: Long = 0,
    val timeCreated: Long = 0,
)
